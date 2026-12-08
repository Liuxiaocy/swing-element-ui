package org.swelement.framework.util;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import javax.swing.ButtonModel;
import javax.swing.JFrame;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import org.swelement.core.Animator;
import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.GlassPane;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

/**
 * 打印工具：将任意 {@link Component}（travel card、晶圆图、描述列表等整页面板均可）转为
 * 适宽缩放 + 纵向分页切片的 {@link Printable}，并提供 PrinterJob 便捷入口。
 * <p>
 * 与 {@link ChartExportUtil}/{@link TableExportUtil} 同包同风格：全静态、final 类、私有构造。
 * 零第三方依赖（{@code java.awt.print} 为 JDK 自带）。
 * </p>
 * <p>
 * 分页模型（可无头自检的核心数学）：
 * <ul>
 *   <li>适宽缩放 {@code scale = min(1.0, 可打印宽 / 组件全宽)}——只缩小不放大，
 *       窄组件按原尺寸水平居中；</li>
 *   <li>页高（组件坐标）{@code sliceH = 可打印高 / scale}；页数
 *       {@code = ⌈组件全高 / sliceH⌉}；</li>
 *   <li>第 i 页绘制：{@code translate(可打印原点)} → {@code scale} → 水平居中偏移 →
 *       {@code translate(0, -i×sliceH)} → <b>clip 本页切片</b>后 {@code c.print(g2)}
 *       ——正确性优先：每页整绘 + 裁剪；超大表格（数百页）的性能优化 V2 再做。</li>
 * </ul>
 * </p>
 * <p>
 * 尺寸管理约定：{@link #componentPrintable(Component)} 创建时即将组件临时置为 preferred
 * 尺寸且<b>不恢复</b>——调用方拥有尺寸管理；{@link #printComponent}/{@link #printTable}
 * 则在 {@code finally} 中恢复组件原尺寸。表格（{@link PrintableTable} 实现，如 AstTable）
 * 的 preferred 尺寸即全表（当前排序 + 过滤视图，与导出口径一致），故 printTable = 全表跨页打印。
 * </p>
 * <p>
 * 线程约定：公开入口须在 <b>EDT（Event Dispatch Thread）</b>上调用（内部走 {@code c.print}，
 * 与 Swing 组件渲染同一线程约束）。唯一例外是<b>预览的页图渲染</b>：由会话后台 worker
 * 驱动（图像分配/页几何在 worker 线程，实际 {@code c.print} 按横向条带经
 * {@code SwingUtilities.invokeAndWait} 分片回 EDT——{@code JComponent} 的 paint 族非线程安全，
 * 这是渲染移出 EDT 长占的硬约束，见 {@link PrintPreviewPane}）。
 * </p>
 * <p>
 * 打印预览（P2-F 续，复审 P2 卡顿修复）：{@link #previewComponent(Component, String)}/{@link #previewTable(PrintableTable, String)}
 * 在组件所在窗口弹出模态预览卡片（自绘圆角卡 + GlassPane 遮罩；Esc/×/关闭按钮三路均可关闭）——
 * 既有 Printable 在离屏 BufferedImage 上逐页渲染（页几何与打印入口同源 {@code PrinterJob.defaultPage()}），
 * 适区缩放保持纵横比 + 1px 页边框线；底部工具条 = 上一页 /「第 x / n 页」/ 下一页 / 打印
 * （打印复用 {@code printComponent}/{@code printTable} 同 jobName 路径，预览不关闭可反复打印）；
 * 只渲染当前页 ±1 邻接页（访问序 LRU 缓存上限 3 页，不预渲染全部），页数上限 500 防呆。
 * 渲染时序（复审 P2）：翻页/打开<b>不再在 EDT 同步整绘 3 页</b>（万行表 preferred 全高，
 * 一次翻页连绘 3 整页曾致明显卡顿）——请求入队由单 daemon worker 逐页渲染，当前页优先；
 * 每页拆横向条带，条带内 {@code c.print} 经 invokeAndWait 回 EDT、条带间让出 EDT（排队
 * 输入/重绘事件可交错处理）；未就绪页画轻量占位（白纸底 + 边框，无新依赖），就绪后回填
 * 缓存并重绘；翻页快于渲染时过时请求（非当前 ±1）被丢弃防积压；关闭（×/Esc/被新会话取代）
 * 停止 worker、清缓存（daemon 线程不拖住自检 JVM 退出）。
 * 分层说明（P2 备案兑现，2026-09-28 依赖反转）：本类对 ui 包 import 清零——表格打印经
 * framework 侧 {@link PrintableTable} 接口反转（AstTable 实现之，既有调用向上兼容）；预览 UI
 * 不再复用 ui 包组件，改为 core 风格自绘外壳（GlassPane 既有通道 + 圆角卡 + 轻量自绘按钮，
 * token 全走 ThemeManager，见 {@link PreviewCardPanel}——core 包零新增依赖）。
 * </p>
 * <p>
 * V1 边界：页眉/页脚定制、横向便捷 API（接受 PageFormat 参数即可）、PDF 导出、
 * AstTable 冻结带打印特殊处理（打印为全表普通渲染）均不在 V1 范围（打印预览 UI 已兑现，见上节）。
 * 自检口径：分页数学与绘制以 BufferedImage + 自构 Paper（已知可打印区）无头驱动；
 * 真实 PrinterJob（需 OS 打印机）不在自检范围，便捷入口仅冒烟参数校验；预览相含
 * 页数数学/离屏渲染/headless ISE（分支防御）与 UI 交互相（有显示器环境：
 * 卡片出现/翻页/缓存/边界禁用/尺寸恢复/EDT marshal）。
 * </p>
 */
public final class PrintUtil {

    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(PrintUtil.class);

    /** ceil 容差：切片页数比值贴着整数（浮点噪声如 3.0000000000000004）时不虚增一页。 */
    private static final double CEIL_EPS = 1e-9;

    private PrintUtil() {
    }

    /**
     * 将组件转为适宽缩放 + 纵向分页切片的 {@link Printable}。
     * <p>
     * 创建时即把组件临时置为 preferred 尺寸（且不恢复）——<b>尺寸管理归调用方</b>。
     * 分页按传入的 {@link PageFormat} 现算：同一 Printable 可用于不同纸张。
     * 组件窄于可打印区时按原尺寸水平居中（不放大）。
     * </p>
     *
     * @param c 待打印组件（preferred 宽高须 &gt; 0；须已在 EDT 上）
     * @return Printable（每页整绘 + 切片裁剪；index ≥ 页数返回 {@code NO_SUCH_PAGE}）
     * @throws IllegalArgumentException c 为 null，或 preferred 宽/高 ≤ 0（附值）
     */
    public static Printable componentPrintable(Component c) {
        Dimension pref = validate(c);
        c.setSize(pref);   // 尺寸管理归调用方：此处置 preferred 且不恢复（javadoc 声明）
        final double fullW = pref.width;
        final double fullH = pref.height;
        return new Printable() {
            @Override public int print(Graphics graphics, PageFormat fmt, int index) throws PrinterException {
                if (!(graphics instanceof Graphics2D))
                    throw new PrinterException("print requires a Graphics2D, got "
                            + graphics.getClass().getName());
                double iw = fmt.getImageableWidth();
                double ih = fmt.getImageableHeight();
                if (iw <= 0 || ih <= 0) return Printable.NO_SUCH_PAGE;   // 退化纸张防御
                double scale = Math.min(1.0, iw / fullW);
                double sliceH = ih / scale;                    // 页高（组件坐标）
                if (index < 0 || index >= pageCount(fullW, fullH, iw, ih))   // 分页数学单源（与预览共用）
                    return Printable.NO_SUCH_PAGE;

                Graphics2D g2 = (Graphics2D) graphics.create();
                try {
                    g2.translate(fmt.getImageableX(), fmt.getImageableY());
                    g2.scale(scale, scale);
                    // 水平居中偏移（组件坐标；须在 clip 前做——Java2D 的 clip 按调用时变换固化在设备空间）
                    double centerX = Math.max(0.0, (iw / scale - fullW) / 2.0);
                    g2.translate(centerX, 0.0);
                    g2.translate(0.0, -index * sliceH);
                    g2.clip(new Rectangle2D.Double(0.0, index * sliceH, fullW, sliceH));
                    c.print(g2);   // 每页整绘 + 裁剪（正确性优先；大表性能 V2）
                } finally {
                    g2.dispose();
                }
                return Printable.PAGE_EXISTS;
            }
        };
    }

    /**
     * 便捷打印组件：PrinterJob + 可选系统打印对话框。
     * <p>
     * 打印前把组件临时置为 preferred 尺寸，打印结束（含取消/异常）在 {@code finally}
     * 中恢复原尺寸。作业名显示在系统打印队列。
     * </p>
     *
     * @param c          待打印组件（非 null，preferred 宽高 &gt; 0；须已在 EDT 上）
     * @param jobName    打印作业名（非 null）
     * @param showDialog true = 先弹系统打印对话框（用户取消则不打印）
     * @throws PrinterException       打印失败
     * @throws IllegalArgumentException c / jobName 为 null，或 preferred 宽/高 ≤ 0（附值）
     */
    public static void printComponent(Component c, String jobName, boolean showDialog) throws PrinterException {
        validate(c);
        if (jobName == null) throw new IllegalArgumentException("jobName must not be null");
        doPrint(c, jobName, showDialog);
    }

    /**
     * 便捷打印表格全表：{@link PrintableTable} 实现（如 {@code AstTable}）的 preferred 尺寸
     * 即全表（<b>当前排序 + 过滤视图</b>的全表，与 {@code exportCsv}/剪贴板导出口径一致），
     * 跨页分片由 {@link #componentPrintable(Component)} 完成。尺寸 {@code finally} 恢复。
     * <p>
     * 参数类型为 framework 侧接口 {@link PrintableTable}（分层反转，P2 备案兑现）——
     * {@code AstTable} 实现该接口，既有 {@code printTable(astTable, ...)} 调用零改动编译
     * 通过；接口无法约束基类，非 {@code java.awt.Component} 的实现运行期抛 IAE 附类名。
     * </p>
     *
     * @param table      待打印表格（非 null 且须为 java.awt.Component；打印为全表普通渲染——冻结带按普通列）
     * @param jobName    打印作业名（非 null）
     * @param showDialog true = 先弹系统打印对话框（用户取消则不打印）
     * @throws PrinterException       打印失败
     * @throws IllegalArgumentException table / jobName 为 null，table 不是 Component，或全表尺寸 ≤ 0（附值）
     */
    public static void printTable(PrintableTable table, String jobName, boolean showDialog) throws PrinterException {
        printComponent(asComponent(table), jobName, showDialog);
    }

    /** PrintableTable → Component 收口（接口层无法约束基类）：null / 非 Component 实现 → IAE 附类名。 */
    private static Component asComponent(PrintableTable table) {
        if (table == null) throw new IllegalArgumentException("table must not be null");
        if (!(table instanceof Component))
            throw new IllegalArgumentException("PrintableTable implementation must be a java.awt.Component, got "
                    + table.getClass().getName());
        return (Component) table;
    }

    // ==================== 打印预览（P2-F 续） ====================

    /** 预览页数上限（防呆：数百页大表预览渲染/内存不可控，超出按上限截断）。 */
    private static final int MAX_PREVIEW_PAGES = 500;

    /** 活动预览会话（按组件弱键：重开取代，旧会话回调不再恢复尺寸；EDT 单线程访问无需同步）。 */
    private static final Map<Component, PreviewSession> previewSessions =
            new WeakHashMap<Component, PreviewSession>();

    /** GlassPane 复用键（root pane client property）：预览自有遮罩，重开/关闭沿用同一实例。 */
    private static final String PREVIEW_GP_KEY = PrintUtil.class.getName() + ".previewGlass";

    /** 当前预览卡键（root pane client property）：重开取代时同步清算前卡用。 */
    private static final String PREVIEW_CARD_KEY = PrintUtil.class.getName() + ".previewCard";

    /**
     * 预览会话：关闭时要恢复的原尺寸（弱键表的 value；重开链上传递最早的原尺寸）+
     * 会话关联的预览面板（重开取代时停其渲染 worker 用——自绘预览卡二次打开对前卡走
     * 同步清算路径，前卡回调在「被取代」分支不再清资源，须在此显式停，防线程/图像泄漏）。
     * 仅 EDT 访问。
     */
    private static final class PreviewSession {
        final Dimension savedSize;
        /** 渲染面板弱引用（批二十一复审）：value 链 pane→printable→捕获弱键组件 c 的匿名类，
         *  强持 pane 会令 WeakHashMap 弱键语义完全失效（孤儿会话永不回收）——降为弱引用。 */
        volatile java.lang.ref.WeakReference<PrintPreviewPane> paneRef;

        PreviewSession(Dimension savedSize, PrintPreviewPane pane) {
            this.savedSize = new Dimension(savedSize);
            this.paneRef = new java.lang.ref.WeakReference<PrintPreviewPane>(pane);
        }

        /** 停会话面板的渲染 worker 并清缓存（幂等；重开取代/关闭共用路径）。 */
        void stopRenderer() {
            PrintPreviewPane p = paneRef.get();
            if (p != null) p.disposeCache();
        }
    }

    /**
     * 打印预览任意组件：在组件所在窗口上弹出模态预览卡片（自绘圆角卡 + GlassPane 遮罩，
     * Esc/×/关闭按钮三路均可关闭），逐页离屏渲染既有 {@link #componentPrintable(Component)} 分页。
     * <p>
     * 预览卡片：标题 = jobName；居中页面预览区（适区缩放、保持纵横比、1px 页边框线）；
     * 底部工具条 = 上一页 / 「第 x / n 页」/ 下一页 / 打印（打印走 {@link #printComponent(Component, String, boolean)}
     * 同 jobName 路径并弹系统打印对话框，预览不关闭可反复打印）。翻页到边界时按钮禁用；
     * 只渲染当前页 ±1 邻接页（LRU 缓存 3 页），不预渲染全部。
     * </p>
     * <p>
     * 尺寸管理与 {@code printComponent} 同口径：预览期组件临时置为 preferred 尺寸，
     * 关闭（任意路径）恢复原尺寸。页几何与打印入口同源（{@code PrinterJob.defaultPage()}）。
     * </p>
     *
     * @param c       待预览组件（非 null，preferred 宽高 &gt; 0，且已加入某窗口）
     * @param jobName 预览标题 / 打印作业名（非 null）
     * @throws IllegalArgumentException  c / jobName 为 null，preferred 宽高 ≤ 0（附值），或组件不在任何窗口中
     * @throws IllegalStateException     无头（headless）环境调用（预览需要屏幕与 GlassPane 宿主窗口）
     */
    public static void previewComponent(Component c, String jobName) {
        previewInternal(c, jobName, false);
    }

    /**
     * 打印预览表格全表：分页/渲染与 {@link #previewComponent(Component, String)} 完全一致
     * （{@link PrintableTable} 实现如 {@code AstTable} 的 preferred 尺寸即全表，当前排序 + 过滤视图），
     * 打印按钮走 {@link #printTable(PrintableTable, String, boolean)} 同 jobName 路径。
     *
     * @param table   待预览表格（非 null 且须为 java.awt.Component，全表尺寸 &gt; 0，且已加入某窗口）
     * @param jobName 预览标题 / 打印作业名（非 null）
     * @throws IllegalArgumentException  table / jobName 为 null，table 不是 Component，全表尺寸 ≤ 0（附值），或表格不在任何窗口中
     * @throws IllegalStateException     无头（headless）环境调用
     */
    public static void previewTable(PrintableTable table, String jobName) {
        previewInternal(asComponent(table), jobName, true);
    }

    /** 预览公共入口：同步参数校验（IAE）→ headless 防御（ISE）→ 宿主窗口解析 → EDT marshal。 */
    private static void previewInternal(final Component c, final String jobName, final boolean tableMode) {
        validate(c);
        if (jobName == null) throw new IllegalArgumentException("jobName must not be null");
        if (GraphicsEnvironment.isHeadless())
            throw new IllegalStateException("无头（headless）环境不支持打印预览（需要屏幕与 GlassPane 宿主窗口）, jobName=" + jobName);
        final Window owner = SwingUtilities.getWindowAncestor(c);
        if (owner == null)
            throw new IllegalArgumentException("component must be attached to a Window for preview: " + c);
        if (!(owner instanceof RootPaneContainer))
            throw new IllegalArgumentException("preview owner must be a RootPaneContainer (JFrame/JDialog/...), got " + owner);
        if (SwingUtilities.isEventDispatchThread()) {
            openPreviewOnEDT(c, jobName, owner, tableMode);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { openPreviewOnEDT(c, jobName, owner, tableMode); }
            });
        }
    }

    /** 预览装配（EDT 上）：尺寸会话管理 + Printable/页几何同源 + GlassPane 遮罩与自绘卡片承载。 */
    private static void openPreviewOnEDT(final Component c, final String jobName, Window owner, final boolean tableMode) {
        PreviewSession prevSession = previewSessions.get(c);
        if (prevSession != null) prevSession.stopRenderer();   // 重开取代：旧卡 worker 立即停（旧卡回调走"被取代"分支不清资源）
        final Dimension savedSize = prevSession != null
                ? prevSession.savedSize   // 重开链：保留最早的原尺寸（旧会话回调自此跳过恢复）
                : c.getSize();
        final PreviewSession session = new PreviewSession(savedSize, null);   // paneRef 后置（弱引用语义见类注）
        previewSessions.put(c, session);
        // 兜底（复审 P3）：宿主窗口被程序化 dispose 时卡片结算回调可能不达，组件会滞留
        // preferred 尺寸——windowClosed 时若本会话仍活跃则恢复尺寸并清会话（与结算回调
        // 同款身份守卫，幂等；监听器触发即自摘，多次预览不累积）
        final WindowAdapter ownerClosed = new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                ((java.awt.Window) e.getSource()).removeWindowListener(this);
                if (previewSessions.get(c) == session) {
                    previewSessions.remove(c);
                    session.stopRenderer();
                    c.setSize(session.savedSize);
                }
            }
        };
        // HIDE_ON_CLOSE 长寿窗永不走 windowClosed——监听器须在会话结算回调同步摘除
        // （批二十一复审：每预览累积一条且强持 c/session，dispose 型才有自摘路径）
        owner.addWindowListener(ownerClosed);
        Dimension pref = validate(c);
        final Printable printable = componentPrintable(c);   // 置 preferred 尺寸（预览会话托管）
        PageFormat pf = PrinterJob.getPrinterJob().defaultPage();   // 页几何与 doPrint 同源
        int total = Math.min(MAX_PREVIEW_PAGES,
                pageCount(pref.width, pref.height, pf.getImageableWidth(), pf.getImageableHeight()));
        PrintPreviewPane.PrintAction action = new PrintPreviewPane.PrintAction() {
            public void run() throws PrinterException {
                if (tableMode) PrintUtil.printTable((PrintableTable) c, jobName, true);
                else PrintUtil.printComponent(c, jobName, true);
            }
        };
        final PrintPreviewPane pane = new PrintPreviewPane(printable, pf, Math.max(1, total), action);
        session.paneRef = new java.lang.ref.WeakReference<PrintPreviewPane>(pane);   // 供重开取代时停 worker

        // ---- 遮罩与卡片（自绘外壳，P2 备案兑现：GlassPane 既有通道 + PreviewCardPanel）----
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        GlassPane tempGp = (GlassPane) rpc.getRootPane().getClientProperty(PREVIEW_GP_KEY);
        if (tempGp == null || rpc.getGlassPane() != tempGp) {
            tempGp = GlassPane.install(rpc);   // 复用仍安装中的预览遮罩（他方装了新 GlassPane 则重装）
            rpc.getRootPane().putClientProperty(PREVIEW_GP_KEY, tempGp);
        }
        final GlassPane gp = tempGp;
        final PreviewCardPanel[] cardHolder = new PreviewCardPanel[1];
        final PreviewCardPanel card = new PreviewCardPanel(jobName, pane,
                new Runnable() {   // 会话结算（× / Esc / 关闭按钮 / 被取代 四路汇于此）
                    public void run() {
                        owner.removeWindowListener(ownerClosed);   // 会话终结即摘（含 HIDE_ON_CLOSE 长寿窗路径）
                        if (previewSessions.get(c) == session) {
                            previewSessions.remove(c);
                            pane.disposeCache();   // 停 worker + 清缓存
                            c.setSize(session.savedSize);   // 关闭恢复原尺寸（三路同汇于此）
                        }
                        // 被新会话取代：worker 已在重开时显式停（stopRenderer），尺寸归新会话管理（原尺寸已链上传递）
                    }
                },
                new Runnable() {   // 卡片离场收尾（淡出完成 / 被取代）：失活遮罩 + 摘卡 + 清 CARD_KEY
                    public void run() {
                        gp.setActive(false);
                        gp.remove(cardHolder[0]);
                        rpc.getRootPane().putClientProperty(PREVIEW_CARD_KEY, null);
                        gp.repaint();
                    }
                });
        cardHolder[0] = card;
        // 重开取代：前卡同步清算（立即回调 + 立即摘卡，不走淡出——异步收尾会误关新会话遮罩；AstDialog F03 同款语义）
        Component prevCard = (Component) rpc.getRootPane().getClientProperty(PREVIEW_CARD_KEY);
        if (prevCard instanceof PreviewCardPanel && prevCard != card)
            ((PreviewCardPanel) prevCard).supersede();
        rpc.getRootPane().putClientProperty(PREVIEW_CARD_KEY, card);
        gp.removeAll();   // 同一时刻仅一张卡
        gp.setLayout(null);   // 绝对定位：卡片居中摆放
        gp.add(card);
        gp.setActive(true);   // 加卡后再激活遮罩（首绘即见子件）
        Dimension rootSize = gp.getSize();
        if (rootSize.width <= 0 || rootSize.height <= 0) rootSize = owner.getSize();   // 遮罩未布局时回退窗口尺寸
        card.setSize(card.getPreferredSize());
        int cx = Math.max(0, (rootSize.width - card.getWidth()) / 2);
        int cy = Math.max(0, (rootSize.height - card.getHeight()) / 2);
        card.setLocation(cx, cy);
        card.startFadeIn();
        // Esc 关闭走 GlassPane 既有通道（Toolkit 级键监听，激活期窗口级生效，失活自动摘除）
        gp.setEscapeAction(new Runnable() { public void run() { card.userClose(); }});
    }

    /**
     * 分页数学单源：适宽缩放 + 纵向切片页数（componentPrintable 与预览共用）。
     *
     * @param fullW 组件全宽（&gt; 0）
     * @param fullH 组件全高（&gt; 0）
     * @param iw    可打印宽
     * @param ih    可打印高
     * @return 页数（≥ 1）；退化纸张（iw/ih ≤ 0）或非正尺寸返回 0
     */
    static int pageCount(double fullW, double fullH, double iw, double ih) {
        if (iw <= 0 || ih <= 0 || fullW <= 0 || fullH <= 0) return 0;
        double scale = Math.min(1.0, iw / fullW);
        double sliceH = ih / scale;
        return (int) Math.max(1L, (long) Math.ceil(fullH / sliceH - CEIL_EPS));
    }

    /**
     * 离屏渲染一页（白底整页，尺寸 = PageFormat 整页）：自检的同步基准（调用方须在 EDT——
     * {@code c.print} 线程约束）；预览运行时路径为条带化异步渲染（见
     * {@code PrintPreviewPane.renderPageStriped}，与本方法同源分页数学）。
     * {@code NO_SUCH_PAGE} 时保持纸底白（页数数学下不可达，纯防御）。
     */
    static BufferedImage renderPageOffscreen(Printable p, PageFormat fmt, int index) {
        BufferedImage img = new BufferedImage((int) Math.ceil(fmt.getWidth()), (int) Math.ceil(fmt.getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            try {
                p.print(g, fmt, index);
            } catch (PrinterException e) {
                throw new IllegalStateException("打印预览渲染失败: " + e.getMessage(), e);
            }
        } finally {
            g.dispose();
        }
        return img;
    }

    /** PrinterJob 主流程：可选对话框 → 置 preferred → setPrintable → print → finally 恢复原尺寸。 */
    private static void doPrint(Component c, String jobName, boolean showDialog) throws PrinterException {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);
        Dimension old = c.getSize();
        try {
            if (showDialog && !job.printDialog()) return;   // 用户取消 → finally 仍恢复尺寸
            c.setSize(c.getPreferredSize());
            job.setPrintable(componentPrintable(c), job.defaultPage());
            job.print();
        } finally {
            c.setSize(old);   // 恢复原尺寸（取消/异常路径同样恢复）
        }
    }

    /** 参数校验：c 非空且 preferred 宽高 &gt; 0（消息附值）；返回 preferred 尺寸。 */
    private static Dimension validate(Component c) {
        if (c == null) throw new IllegalArgumentException("component must not be null");
        Dimension pref = c.getPreferredSize();
        if (pref == null) throw new IllegalArgumentException("component getPreferredSize() returned null: " + c);
        if (pref.width <= 0 || pref.height <= 0)
            throw new IllegalArgumentException("component preferred size must be positive, got "
                    + pref.width + "x" + pref.height);
        return pref;
    }

    /**
     * 自检：分页数学与绘制以 BufferedImage + 自构 Paper 无头驱动
     * （页数/切片/适宽缩放/水平居中全断言 + IAE 全套 + 便捷入口参数冒烟）。
     * 真实 PrinterJob（需 OS 打印机）不在自检范围——便捷入口只走参数校验路径，
     * 校验先于 {@code PrinterJob.getPrinterJob()}，故无头/无打印机环境安全。
     * 预览相（渲染异步化后）：页缓存就绪改轮询等待（4s 上限，AstRichTooltip 先例）、
     * 非阻塞弱断言（EDT 持有期间 worker 不可能发布——未缓存页必不在缓存）、
     * 条带渲染与整页直渲逐像素一致、关闭/重开后 worker 终止、LRU-3 不回归。
     * 仅在 -ea 开启时生效。
     */
    static void selfCheck() throws PrinterException {
        // ---- 夹具：400×2000 面板，白底 + 顶/中/底三个特征黑块（墨迹判定用「非背景」）----
        JPanel panel = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, 400, 100);       // 顶部块：组件 y [0, 100]
                g.fillRect(0, 950, 400, 100);     // 中部块：组件 y [950, 1050]
                g.fillRect(0, 1900, 400, 100);    // 底部块：组件 y [1900, 2000]
            }
        };
        panel.setPreferredSize(new Dimension(400, 2000));
        Printable p = PrintUtil.componentPrintable(panel);
        assert panel.getWidth() == 400 && panel.getHeight() == 2000
                : "创建即置 preferred 尺寸, got " + panel.getWidth() + "x" + panel.getHeight();

        // ---- 自构 Paper：可打印区 300×500pt，边距 36（页 372×572）----
        PageFormat pf = pageFormat(300, 500, 36, 36);
        // 期望：scale = 300/400 = 0.75；sliceH = 500/0.75 ≈ 666.7（组件坐标）；
        // 页数 = ⌈2000/666.7⌉ = 3。（规格 §3 示例「⌈2000/500⌉=4」为算术笔误——
        // 页高须除以 scale，规范化公式 ⌈fullH/sliceH⌉ = 3。）
        BufferedImage[] pages = new BufferedImage[3];
        for (int i = 0; i < 3; i++) pages[i] = render(p, pf, i, Printable.PAGE_EXISTS);
        render(p, pf, 3, Printable.NO_SUCH_PAGE);

        // ② 切片正确：page0 只含顶部块；page1 只含中部块；末页只含底部块
        //    （组件→页 y：×0.75 + 36。顶块→page0 y[36,111]；中块→page1 y[248.5,323.5]；
        //     底块→page2 y[461,536]。断言带均避开块缘 ≥9px。）
        assert ink(pages[0], 50, 100, 40, 330) > 200 : "page0 应含顶部块墨迹";
        assert ink(pages[0], 130, 560, 0, 372) == 0 : "page0 顶块以下应无墨迹（无底部串页）";
        assert ink(pages[1], 260, 310, 40, 330) > 200 : "page1 应含中部块墨迹";
        assert ink(pages[1], 40, 230, 0, 372) == 0 && ink(pages[1], 340, 560, 0, 372) == 0
                : "page1 中块带外应无墨迹";
        assert ink(pages[2], 470, 525, 40, 330) > 200 : "末页应含底部块墨迹";
        assert ink(pages[2], 40, 440, 0, 372) == 0 : "末页底块以上应无墨迹（无顶部残留）";

        // ③ 适宽缩放 0.75：顶块横向 [0,400]→页 x[36,336)，落位 ±2px
        int[] span = inkSpanX(pages[0], 50, 100);
        assert span[0] >= 34 && span[0] <= 38 : "块左缘应在 36±2, got " + span[0];
        assert span[1] >= 333 && span[1] <= 337 : "块右缘应在 335±2, got " + span[1];

        // ④ 窄组件水平居中：150×120（scale=1 不放大），可打印宽 300 → 左右留白各 75
        JPanel narrow = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        narrow.setPreferredSize(new Dimension(150, 120));
        Printable pn = PrintUtil.componentPrintable(narrow);
        BufferedImage one = render(pn, pf, 0, Printable.PAGE_EXISTS);
        render(pn, pf, 1, Printable.NO_SUCH_PAGE);   // ⌈120/500⌉ = 1 页
        int[] ns = inkSpanX(one, 40, 80);
        int left = ns[0] - 36;
        int right = 335 - ns[1];
        assert left >= 73 && left <= 77 : "窄组件左留白应 75±2, got " + left;
        assert Math.abs(left - right) <= 2 : "左右留白应对称, got left=" + left + " right=" + right;

        // ⑤ IAE 全套（null c/jobName、零尺寸；便捷入口仅参数校验路径——不触真实打印）
        boolean threw = false;
        try { PrintUtil.componentPrintable(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 组件应抛 IAE";
        threw = false;
        try {
            JPanel z = new JPanel();
            z.setPreferredSize(new Dimension(0, 100));
            PrintUtil.componentPrintable(z);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "零宽 preferred 应抛 IAE";
        threw = false;
        try {
            JPanel z = new JPanel();
            z.setPreferredSize(new Dimension(400, 0));
            PrintUtil.componentPrintable(z);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "零高 preferred 应抛 IAE";
        // 零尺寸消息须附值（house rule）
        JPanel zero = new JPanel();
        zero.setPreferredSize(new Dimension(0, 100));
        try {
            PrintUtil.componentPrintable(zero);
            throw new AssertionError("zero preferred width must be rejected");
        } catch (IllegalArgumentException e) {
            assert e.getMessage().contains("0x100") : "IAE 消息须附尺寸值, got " + e.getMessage();
        }
        threw = false;
        try { PrintUtil.printComponent(null, "job", false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printComponent null 组件应抛 IAE";
        threw = false;
        try { PrintUtil.printComponent(panel, null, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printComponent null jobName 应抛 IAE";
        threw = false;
        try { PrintUtil.printTable(null, "job", false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printTable null 表格应抛 IAE";
        threw = false;
        try {
            PrintableTable t = new FakePrintableTable();
            PrintUtil.printTable(t, null, false);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printTable null jobName 应抛 IAE";
        // 接口反转防御：非 Component 的 PrintableTable 实现（接口层无法约束基类）→ IAE 附类名
        threw = false;
        try { PrintUtil.printTable(new PrintableTable() { }, "job", false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非 Component 的 PrintableTable 实现应抛 IAE";

        // ==================== 预览相（P2-F 续：previewComponent / previewTable） ====================
        // ⑥ 页数计算（纯数学、无头安全）：已知组件尺寸 × 页几何（与 Printable 同源公式）
        assert pageCount(400, 2000, 300, 500) == 3 : "400×2000 @300×500 可打印区应为 3 页";
        assert pageCount(400, 600, 300, 500) == 1 : "单页组件应为 1 页";
        assert pageCount(150, 120, 300, 500) == 1 : "窄组件（scale=1 不放大）单页";
        assert pageCount(400, 2000, 0, 500) == 0 : "退化纸张（可打印宽 0）应为 0 页";
        assert pageCount(400, 2000, 300, 0) == 0 : "退化纸张（可打印高 0）应为 0 页";

        // ⑦ 预览离屏渲染正确性：页图尺寸 = PageFormat 整页；第 1 页含顶块墨迹（非空白）
        BufferedImage pv0 = renderPageOffscreen(p, pf, 0);
        assert pv0.getWidth() == 372 && pv0.getHeight() == 572
                : "预览页图尺寸应等于 PageFormat 整页, got " + pv0.getWidth() + "x" + pv0.getHeight();
        assert ink(pv0, 50, 100, 40, 330) > 200 : "预览离屏渲染第 1 页应含顶块墨迹";

        // ⑧ 预览参数校验（同步路径，不触 UI/GlassPane）：null c / null jobName / null 表格
        threw = false;
        try { PrintUtil.previewComponent(null, "job"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "previewComponent null 组件应抛 IAE";
        threw = false;
        try { PrintUtil.previewComponent(panel, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "previewComponent null jobName 应抛 IAE";
        threw = false;
        try { PrintUtil.previewTable(null, "job"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "previewTable null 表格应抛 IAE";

        // ⑨ headless 防御 / UI 交互相（按环境二选一，与既有自检同款防御分支）
        if (GraphicsEnvironment.isHeadless()) {
            try {
                PrintUtil.previewComponent(panel, "job");
                throw new AssertionError("无头环境 preview 应抛 ISE");
            } catch (IllegalStateException e) {
                assert e.getMessage().contains("无头") : "ISE 消息应含语义说明, got " + e.getMessage();
            }
        } else {
            selfCheckPreviewUi();
        }
        System.out.println("PrintUtil self-check OK");
    }

    // ---- 自检辅助（仅 selfCheck 使用） ----

    /** 自构纵向 PageFormat：paper 尺寸 = 可打印区 + 2×边距。 */
    private static PageFormat pageFormat(int iw, int ih, int mx, int my) {
        Paper paper = new Paper();
        paper.setSize(iw + 2 * mx, ih + 2 * my);
        paper.setImageableArea(mx, my, iw, ih);
        PageFormat pf = new PageFormat();
        pf.setPaper(paper);
        return pf;
    }

    /** 白底整页渲染并断言返回码。 */
    private static BufferedImage render(Printable p, PageFormat pf, int index, int expected) throws PrinterException {
        BufferedImage img = new BufferedImage((int) Math.ceil(pf.getWidth()), (int) Math.ceil(pf.getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            int r = p.print(g, pf, index);
            assert r == expected : "print(" + index + ") 应返回 " + expected + ", got " + r;
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 统计区域非白像素数（墨迹 = 非背景判定，规避打印色域映射）。 */
    private static int ink(BufferedImage img, int y0, int y1, int x0, int x1) {
        int bg = Color.WHITE.getRGB();
        int n = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                if (img.getRGB(x, y) != bg) n++;
        return n;
    }

    /** 行带 [y0,y1) 内最左/最右墨迹像素 x（整页横扫）。 */
    private static int[] inkSpanX(BufferedImage img, int y0, int y1) {
        int bg = Color.WHITE.getRGB();
        int minX = -1;
        int maxX = -1;
        for (int x = 0; x < img.getWidth(); x++)
            for (int y = y0; y < y1; y++)
                if (img.getRGB(x, y) != bg) {
                    if (minX < 0) minX = x;
                    maxX = x;
                    break;
                }
        assert minX >= 0 : "行带内应有墨迹";
        return new int[] { minX, maxX };
    }

    // ---- 预览自检辅助（仅 selfCheck 使用；需显示器，headless 走 selfCheck 的 ISE 分支） ----

    /**
     * 预览 UI 自检（渲染异步化后）：开预览 → 初始页态 + 非阻塞断言（EDT 内未内联渲染）→
     * 轮询等待页缓存就绪 → 翻页/LRU-3 → 远跳（EDT 未长占弱断言）→ 边界禁用 → doClick 回退 →
     * 条带渲染像素一致性（vs 整页直渲基准）→ 二次打开（旧 worker 即停 + 防误恢复尺寸）→
     * × 关闭（尺寸恢复 + worker 终止）→ 非 EDT marshal。窗口 finally dispose（防挂住纪律）。
     */
    private static void selfCheckPreviewUi() {
        ThemeManager.ensureDefaultTheme();
        final JPanel tall = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, 400, 100);
                g.fillRect(0, 2950, 400, 100);
                g.fillRect(0, 5900, 400, 100);
            }
        };
        tall.setPreferredSize(new Dimension(400, 6000));
        final JFrame f = new JFrame("PrintUtil preview self-check");
        final Dimension[] orig = { null };
        final Throwable[] err = { null };
        final PrintPreviewPane[] paneRef = { null };
        final PrintPreviewPane[] pane2Ref = { null };
        try {
            // ---- ① 开预览 + 初始页态（同步部分）----
            edtSync(new Runnable() { public void run() {
                try {
                    f.setSize(900, 760);
                    f.add(tall, BorderLayout.CENTER);
                    f.setVisible(true);
                    orig[0] = new Dimension(tall.getSize());   // 布局后原尺寸（恢复断言基准，≠ preferred）
                    PrintUtil.previewComponent(tall, "预览自检");
                    // 卡片出现在 GlassPane 上，预览面板在其中
                    Component gp = f.getGlassPane();
                    assert gp != null && gp.isVisible() : "预览后 GlassPane 应可见";
                    PrintPreviewPane pane = findPreviewPane(f);
                    paneRef[0] = pane;
                    assert pane != null : "预览卡片应含 PrintPreviewPane";
                    assert pane.totalPages() >= 2 : "400×6000 组件预览应 ≥ 2 页, got " + pane.totalPages();
                    assert tall.getWidth() == 400 && tall.getHeight() == 6000
                            : "预览期组件应保持 preferred 尺寸, got " + tall.getWidth() + "x" + tall.getHeight();
                    // 初始页态：第 1 / n 页；上一页禁用、下一页可用
                    assert pane.currentPageIndex() == 0 : "初始应为第 1 页";
                    assert !pane.prevButton().isEnabled() : "第 1 页上一页按钮应禁用";
                    assert pane.nextButton().isEnabled() : "非末页下一页按钮应可用";
                    assert pane.pageLabelText().equals(AstMessages.getFmt("print.preview.page-of", 1, pane.totalPages()))
                            : "初始页码文案应为 第 1 / n 页, got " + pane.pageLabelText();
                    // 非阻塞断言（弱）：构造/翻页已不在 EDT 内联整页渲染——本 runnable 持有 EDT，
                    // worker 的条带绘制（invokeAndWait）与缓存发布（invokeLater）均不可能执行，
                    // 故首页此刻必未入缓存（若仍是同步渲染则此处必真——反向证伪）。
                    assert !pane.isPageCached(0)
                            : "预览构造不得在 EDT 内联整页渲染（渲染须移交后台 worker）";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            final PrintPreviewPane pane = paneRef[0];

            // ---- ② 轮询等待页缓存就绪（AstRichTooltip 4s 轮询先例，50ms 步进）----
            assert awaitPageCached(pane, 0, 4000) : "首页应在轮询窗口内由后台渲染入缓存";
            assert awaitPageCached(pane, 1, 4000) : "邻页（下一页）应预取入缓存";
            final int count0 = cachedCountOnEdt(pane);
            assert count0 == 2 : "首页打开后缓存应为 0/1 两页（p-1 无效）, got " + count0;

            // ---- ③ 翻页 + LRU-3 缓存（当前页 ±1 预取）----
            edtSync(new Runnable() { public void run() {
                try {
                    pane.goToPage(1);
                    assert pane.currentPageIndex() == 1 && pane.isPageCached(0) && pane.isPageCached(1)
                            : "goToPage(1) 后当前页与邻页应在缓存";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            if (pane.totalPages() >= 3) {
                assert awaitPageCached(pane, 2, 4000) : "相邻页（下一页）应预取缓存";
                assert cachedCountOnEdt(pane) == 3 : "缓存上限 3 页, got " + cachedCountOnEdt(pane);
            }
            final int total = pane.totalPages();

            // ---- ④ 远跳末页：EDT 未长占弱断言 + 边界禁用 ----
            edtSync(new Runnable() { public void run() {
                try {
                    pane.goToPage(total - 1);
                    assert pane.currentPageIndex() == total - 1 : "远跳后应到末页";
                    // 非阻塞断言（弱）：goToPage 调用返回即页码已更新、且未内联渲染未缓存页
                    // （本 runnable 持有 EDT——worker 不可能在此期间完成渲染并发布缓存）
                    if (total >= 4) {
                        assert !pane.isPageCached(total - 1)
                                : "goToPage 返回时 EDT 未被长占（未缓存页此际必未入缓存）";
                    }
                    assert !pane.nextButton().isEnabled() : "末页下一页按钮应禁用";
                    assert pane.prevButton().isEnabled() : "末页上一页按钮应可用";
                    assert pane.pageLabelText().equals(AstMessages.getFmt("print.preview.page-of", total, total))
                            : "末页页码文案应为 第 n / n 页, got " + pane.pageLabelText();
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            assert awaitPageCached(pane, total - 1, 4000) : "末页应在轮询窗口内渲染就绪";
            assert awaitPageCached(pane, total - 2, 4000) : "末页邻页应预取就绪";
            assert cachedCountOnEdt(pane) <= 3 : "任意时刻缓存 ≤ 3 页（LRU 不回归）, got " + cachedCountOnEdt(pane);

            // ---- ⑤ 真实按钮点击路径（PreviewButton.doClick：JButton 派生，禁用态忽略）----
            edtSync(new Runnable() { public void run() {
                try {
                    pane.prevButton().doClick();
                    assert pane.currentPageIndex() == total - 2
                            : "点击上一页应回退一页, got 第 " + (pane.currentPageIndex() + 1) + " 页";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);

            // ---- ⑥ 条带渲染正确性：异步页图与整页直渲基准逐像素一致 ----
            final PrintPreviewPane[] bandPane = { null };
            final Printable[] tp = { null };
            final PageFormat[] bpf = { null };
            edtSync(new Runnable() { public void run() {
                try {
                    bpf[0] = PrinterJob.getPrinterJob().defaultPage();
                    int bt = Math.min(MAX_PREVIEW_PAGES, pageCount(tall.getWidth(), tall.getHeight(),
                            bpf[0].getImageableWidth(), bpf[0].getImageableHeight()));
                    tp[0] = PrintUtil.componentPrintable(tall);
                    bandPane[0] = new PrintPreviewPane(tp[0], bpf[0], Math.max(1, bt),
                            new PrintPreviewPane.PrintAction() { public void run() {} });
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            final BufferedImage[] expect = { null };
            edtSync(new Runnable() { public void run() {
                expect[0] = renderPageOffscreen(tp[0], bpf[0], 0);   // 基准也在 EDT（c.print 线程约束）
            }});
            assert awaitPageCached(bandPane[0], 0, 4000) : "条带渲染页应在轮询窗口内入缓存";
            final BufferedImage[] actual = { null };
            edtSync(new Runnable() { public void run() { actual[0] = bandPane[0].cachedImage(0); }});
            assert actual[0] != null && actual[0].getWidth() == expect[0].getWidth()
                    && actual[0].getHeight() == expect[0].getHeight()
                    : "条带页图尺寸应等于整页直渲基准";
            int mismatch = -1;
            outer:
            for (int y = 0; y < expect[0].getHeight(); y++)
                for (int x = 0; x < expect[0].getWidth(); x++)
                    if (actual[0].getRGB(x, y) != expect[0].getRGB(x, y)) { mismatch = y * expect[0].getWidth() + x; break outer; }
            assert mismatch < 0 : "条带渲染页图应与整页直渲逐像素一致, 首个差异像素 idx=" + mismatch;
            edtSync(new Runnable() { public void run() { bandPane[0].disposeCache(); }});
            assert awaitRendererStopped(bandPane[0], 4000) : "独立条带 pane 的渲染线程应终止";

            // ---- ⑦ 二次打开同组件：前会话渲染器立即停 + 前回调不得误恢复尺寸 ----
            edtSync(new Runnable() { public void run() {
                try {
                    PrintUtil.previewComponent(tall, "预览自检2");
                    PrintPreviewPane pane2 = findPreviewPane(f);
                    pane2Ref[0] = pane2;
                    assert pane2 != null && pane2 != pane : "二次预览应换新卡";
                    assert pane.isRendererShutdown() : "重开后前卡渲染器应已停（closed 会话标记）";
                    assert tall.getWidth() == 400 && tall.getHeight() == 6000
                            : "二次打开后组件应保持 preferred（前会话不得误恢复）";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            assert awaitRendererStopped(pane, 4000) : "重开后前卡渲染线程应终止";
            // × 关闭 → 尺寸恢复原值 + worker 终止
            edtSync(new Runnable() { public void run() { clickPreviewClose(f); }});
            assert awaitSizeRestored(tall, orig[0], 4000)
                    : "关闭预览后组件尺寸应恢复原值, got " + tall.getSize() + " 期望 " + orig[0];
            assert pane2Ref[0] != null && awaitRendererStopped(pane2Ref[0], 4000)
                    : "关闭后渲染线程应终止";

            // ---- ⑧ EDT marshal：非 EDT 线程调用不抛异常，经 invokeLater 异步装配卡片 ----
            PrintUtil.previewComponent(tall, "预览自检3");
            final PrintPreviewPane[] pane3 = { null };
            edtSync(new Runnable() { public void run() {
                pane3[0] = findPreviewPane(f);
            }});
            assert pane3[0] != null : "非 EDT 调用应经 invokeLater 装配卡片";
            edtSync(new Runnable() { public void run() { clickPreviewClose(f); }});
            assert awaitSizeRestored(tall, orig[0], 4000)
                    : "关闭（marshal 路径）后尺寸应恢复, got " + tall.getSize();
            assert awaitRendererStopped(pane3[0], 4000) : "关闭（marshal 路径）后渲染线程应终止";

            // ---- ⑨ 宿主窗口 dispose 兜底：卡片结算回调不达时 windowClosed 恢复尺寸（复审 P3）----
            final JFrame f2 = new JFrame("PrintUtil dispose-bailout");
            final JPanel tall2 = new JPanel();
            tall2.setPreferredSize(new Dimension(300, 3000));
            final Dimension[] orig2 = { null };
            edtSync(new Runnable() { public void run() {
                try {
                    f2.setSize(700, 600);
                    f2.add(tall2, BorderLayout.CENTER);
                    f2.setVisible(true);
                    orig2[0] = new Dimension(tall2.getSize());
                    PrintUtil.previewComponent(tall2, "dispose 兜底");
                    assert tall2.getHeight() == 3000 : "预览期 preferred（前置）, got " + tall2.getHeight();
                    f2.dispose();   // 程序化关闭窗口：卡片回调可能不达
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            assert awaitSizeRestored(tall2, orig2[0], 4000)
                    : "宿主 dispose 后 windowClosed 兜底应恢复尺寸, got " + tall2.getSize() + " 期望 " + orig2[0];
        } finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                f.dispose();
                // tall2 的宿主已在 ⑨ 内 dispose；再 dispose 幂等无害
            }}); } catch (Throwable ignore) {}
        }
    }

    /** 轮询等待某页入缓存（EDT 读缓存；AstRichTooltip 4s 轮询先例，50ms 步进）。 */
    private static boolean awaitPageCached(final PrintPreviewPane pane, final int page, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            final boolean[] ok = { false };
            edtSync(new Runnable() { public void run() { ok[0] = pane.isPageCached(page); }});
            if (ok[0]) return true;
            try { Thread.sleep(50); } catch (InterruptedException ignore) {}
        }
        return false;
    }

    /** 轮询等待渲染 worker 终止（closed 标记已置 + 线程已亡）。 */
    private static boolean awaitRendererStopped(final PrintPreviewPane pane, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            final boolean[] ok = { false };
            edtSync(new Runnable() { public void run() {
                ok[0] = pane.isRendererShutdown() && !pane.isRendererThreadAlive();
            }});
            if (ok[0]) return true;
            try { Thread.sleep(50); } catch (InterruptedException ignore) {}
        }
        return false;
    }

    /** 轮询等待组件尺寸恢复期望值（关闭回调经淡出异步触发）。 */
    private static boolean awaitSizeRestored(final Component c, final Dimension expect, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            Dimension sz = c.getSize();
            if (sz.width == expect.width && sz.height == expect.height) return true;
            try { Thread.sleep(50); } catch (InterruptedException ignore) {}
        }
        return false;
    }

    /** EDT 上读缓存页数（缓存仅 EDT 访问——跨线程断言须经 EDT marshal）。 */
    private static int cachedCountOnEdt(final PrintPreviewPane pane) {
        final int[] n = { 0 };
        edtSync(new Runnable() { public void run() { n[0] = pane.cachedPageCount(); }});
        return n[0];
    }

    /** invokeAndWait 包装：受检异常转 RuntimeException（自检不声明 throws）。 */
    private static void edtSync(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 自检夹具：PrintableTable 的最小组件实现（接口反转后自检不再依赖 ui 包 AstTable）。 */
    private static final class FakePrintableTable extends JPanel implements PrintableTable {
        FakePrintableTable() {
            setPreferredSize(new Dimension(240, 120));
        }
    }

    /** 在窗口 GlassPane 子树中 BFS 查找预览面板。 */
    private static PrintPreviewPane findPreviewPane(JFrame f) {
        Component gp = f.getGlassPane();
        if (!(gp instanceof Container)) return null;
        Queue<Container> q = new LinkedList<Container>();
        q.add((Container) gp);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof PrintPreviewPane) return (PrintPreviewPane) ch;
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return null;
    }

    /** 点击预览卡片标题栏的 × 关闭钮（合成鼠标事件；自绘卡走 PreviewCloseButton 命中）。 */
    private static void clickPreviewClose(JFrame f) {
        Component gp = f.getGlassPane();
        if (!(gp instanceof Container)) return;
        Queue<Container> q = new LinkedList<Container>();
        q.add((Container) gp);
        PreviewCloseButton closeX = null;
        while (!q.isEmpty() && closeX == null) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof PreviewCloseButton) { closeX = (PreviewCloseButton) ch; break; }
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        if (closeX == null) return;
        int x = Math.max(1, closeX.getWidth() / 2);
        int y = Math.max(1, closeX.getHeight() / 2);
        closeX.dispatchEvent(new MouseEvent(closeX, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
        closeX.dispatchEvent(new MouseEvent(closeX, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(),
                0, x, y, 1, false, MouseEvent.BUTTON1));
        closeX.dispatchEvent(new MouseEvent(closeX, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                0, x, y, 1, false, MouseEvent.BUTTON1));
    }

    // ==================== 打印预览面板 ====================

    /**
     * 预览面板（{@link #previewComponent}/{@link #previewTable} 的卡片内容区）：
     * 居中页面预览区（适区缩放、保持纵横比、1px 页边框线——阴影禁自绘规范）+
     * 底部工具条（上一页 / 「第 x / n 页」/ 下一页 / 打印）。
     * <p>
     * 渲染策略（复审 P2：翻页/打开不再 EDT 同步整绘）：页图由<b>单后台 daemon worker</b>
     * 逐页渲染，当前页优先；每页拆横向条带——图像分配/白底/页几何在 worker 线程（图像未
     * 发布前无并发访问），实际 {@code c.print}（JComponent.paint 族<b>非线程安全</b>，硬约束）
     * 每条带一次经 {@code SwingUtilities.invokeAndWait} 回 EDT 执行，条带间让出 EDT——
     * 大组件（万行表 preferred 全高）一次翻页的 EDT 占用从「3 整页连绘」降为「逐条带可交错」。
     * 完成页经 {@code invokeLater} 回填缓存；当前页就绪触发重绘，未就绪画轻量占位
     * （白纸底 + 边框，无新依赖）。只渲染当前页 ±1 邻接页（访问序 LRU 缓存上限 3 页，
     * 不预渲染全部——大页数（上限 {@code MAX_PREVIEW_PAGES=500} 防呆）下翻页成本恒定）；
     * 翻页快于渲染时过时请求（非当前 ±1）丢弃防积压；{@link #disposeCache()}（关闭/被新
     * 会话取代，幂等）停 worker、清缓存。翻页到边界时按钮禁用。
     * </p>
     * <p>
     * 线程模型：缓存 {@code cache} 与 pending 队列的变更均收口 EDT / renderLock；
     * {@code current}/{@code closed}/{@code inFlight} 为 volatile（EDT 写 / worker 读）。
     * worker 持 renderLock 仅做取队，从不在持锁期间 invokeAndWait（防 EDT 取锁互等死锁）。
     * </p>
     */
    private static final class PrintPreviewPane extends JPanel {
        /** 邻接页缓存上限（当前页 ±1，LRU 3 页）。 */
        private static final int CACHE_PAGES = 3;

        /** 条带高（设备像素）：一页拆多条带，每条带一次 EDT print 调用——条带间 EDT 让出排队事件。 */
        private static final int BAND_HEIGHT_PX = 128;

        /** 页间歇（毫秒）：多页连渲时页间缓冲，进一步让出 EDT（防连续占满事件队列）。 */
        private static final int INTER_PAGE_PAUSE_MS = 10;

        private final Printable printable;
        private final PageFormat fmt;
        private final int totalPages;
        private final int pageW;
        private final int pageH;
        private final PrintAction printAction;
        private final JPanel viewport;
        private final PreviewButton prevBtn;
        private final PreviewButton nextBtn;
        private final JLabel pageLabel;
        /** 打印失败错误条（自绘，仅失败时可见；依赖反转前为 AstMessageBox.alert 弹窗）。 */
        private final JLabel errorLabel;
        private volatile int current;   // EDT 写（goToPage）、worker 读（过时判定）——volatile
        private final LinkedHashMap<Integer, BufferedImage> cache =
                new LinkedHashMap<Integer, BufferedImage>(16, 0.75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<Integer, BufferedImage> eldest) {
                        return size() > CACHE_PAGES;
                    }
                };

        // ---- 后台渲染 worker（复审 P2：EDT 长占修复） ----

        /** pending 守护锁：worker 取队 / EDT 入队与清算互斥（wait/notify 载体）。 */
        private final Object renderLock = new Object();

        /** 待渲染页（EDT 按 当前→下一→上一 优先级入队；worker 取队移除）。 */
        private final LinkedHashSet<Integer> pendingPages = new LinkedHashSet<Integer>();

        /** 会话关闭标记（关闭/被新会话取代；幂等 disposeCache 置位）。volatile——worker 条带间取消点读。 */
        private volatile boolean closed;

        /** 渲染中页号（-1 无）：入队去重用——与取队同锁赋值，发布/放弃时条件清。volatile。 */
        private volatile int inFlight = -1;

        /** 渲染线程（单 daemon——不拖住自检 JVM 退出，对齐库内后台线程纪律）。 */
        private final Thread rendererThread;

        /** 打印动作（预览打印按钮回调：复用既有 printComponent/printTable 路径）。 */
        interface PrintAction {
            /** 执行打印（弹系统打印对话框）。 */
            void run() throws PrinterException;
        }

        /**
         * 构造预览面板并渲染第 1 页（含邻页预取）。
         * <p>不持有宿主窗口引用（二轮检验 P3 修复）：预览会话表以组件为弱键，
         * pane 若强持 owner 会形成 值→键 强引用链，宿主 HIDE_ON_CLOSE 隐藏且
         * 永不 dispose 时钉住整窗组件树。属主语境经调用方（卡片装配层）管理。
         *
         * @param printable  分页 Printable（componentPrintable 产物）
         * @param fmt        页几何（与打印入口同源的 PageFormat）
         * @param totalPages 总页数（≥ 1，调用方已按上限截断）
         * @param printAction 打印动作
         */
        PrintPreviewPane(Printable printable, PageFormat fmt, int totalPages, PrintAction printAction) {
            super(new BorderLayout());
            this.printable = printable;
            this.fmt = fmt;
            this.totalPages = Math.max(1, totalPages);
            this.pageW = (int) Math.ceil(fmt.getWidth());
            this.pageH = (int) Math.ceil(fmt.getHeight());
            this.printAction = printAction;
            setOpaque(false);
            Theme theme = ThemeManager.getCurrent();

            viewport = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    paintViewport((Graphics2D) g);
                }

                @Override public Dimension getPreferredSize() { return new Dimension(520, 420); }
            };
            viewport.setOpaque(false);
            add(viewport, BorderLayout.CENTER);

            // 底部工具条：上一页 / 页码 / 下一页 / 打印（语义：按钮间隙 md、垂直 sm）+ 打印失败错误条
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, theme.getSpaceMd(), theme.getSpaceSm()));
            bar.setOpaque(false);
            prevBtn = new PreviewButton(AstMessages.get("print.preview.prev"), PreviewButton.DEFAULT);
            nextBtn = new PreviewButton(AstMessages.get("print.preview.next"), PreviewButton.DEFAULT);
            pageLabel = new JLabel();
            pageLabel.setFont(theme.getFontBase());
            pageLabel.setForeground(theme.getTextRegular());
            PreviewButton printBtn = new PreviewButton(AstMessages.get("print.preview.print"), PreviewButton.PRIMARY);
            printBtn.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    clearError();
                    try {
                        printAction.run();   // 同 jobName 路径；预览不关闭，可反复打印
                    } catch (PrinterException ex) {
                        // 打印失败提示：卡内自绘错误条承担（依赖反转前为 AstMessageBox.alert 弹窗）
                        showError(AstMessages.get("common.title.error") + ": " + ex.getMessage());
                    }
                }
            });
            prevBtn.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) { goToPage(current - 1); }
            });
            nextBtn.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) { goToPage(current + 1); }
            });
            bar.add(prevBtn);
            bar.add(pageLabel);
            bar.add(nextBtn);
            bar.add(printBtn);
            errorLabel = new JLabel();
            errorLabel.setFont(theme.getFontSmall());
            errorLabel.setBorder(new EmptyBorder(0, theme.getSpaceGroup(), theme.getSpaceSm(), theme.getSpaceGroup()));
            errorLabel.setVisible(false);   // 仅打印失败时出现（预览保持打开）
            JPanel south = new JPanel(new BorderLayout());
            south.setOpaque(false);
            south.add(errorLabel, BorderLayout.NORTH);
            south.add(bar, BorderLayout.SOUTH);
            add(south, BorderLayout.SOUTH);
            rendererThread = new Thread(new Runnable() {
                public void run() { renderLoop(); }
            }, "AstPrintPreviewRenderer");
            rendererThread.setDaemon(true);   // daemon 纪律：不拖住自检/应用 JVM 退出
            rendererThread.start();
            goToPage(0);   // 入队首页 + 邻页（worker 异步渲染，构造不再 EDT 整绘）
        }

        /** 预览区绘制：fillBlank 底 + 当前页适区缩放居中（BILINEAR）+ 1px 页边框线；未就绪画轻量占位（白纸底 + 边框）。 */
        private void paintViewport(Graphics2D g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Theme theme = ThemeManager.getCurrent();
                ElementTheme.assertContrast(theme.getTextRegular(), theme.getOverlaySurface(),
                        "PrintUtil preview page label on card bg");
                g2.setColor(theme.getFillBlank());
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (pageW <= 0 || pageH <= 0) return;
                int m = theme.getSpaceSm() + theme.getSpaceXs();
                double scale = Math.min((getWidth() - 2.0 * m) / pageW, (getHeight() - 2.0 * m) / pageH);
                if (scale <= 0) return;
                int dw = (int) Math.round(pageW * scale);
                int dh = (int) Math.round(pageH * scale);
                int x = (getWidth() - dw) / 2;
                int y = (getHeight() - dh) / 2;
                // 仅读缓存——渲染异步回填；缺失画占位（就绪时 EDT 发布块触发 repaint 换真图）
                BufferedImage page = cache.get(Integer.valueOf(current));
                if (page != null) {
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2.drawImage(page, x, y, dw, dh, null);
                } else {
                    g2.setColor(Color.WHITE);   // 占位 = 白纸底（保持页面框架稳定，无新依赖/无文字面）
                    g2.fillRect(x, y, dw, dh);
                }
                g2.setColor(theme.getBorderBase());
                g2.drawRect(x - 1, y - 1, dw + 1, dh + 1);   // 页边框线（1px；阴影禁自绘）
            } finally {
                g2.dispose();
            }
        }

        /**
         * 翻页（0 基，钳制到 [0, totalPages-1]，EDT）：同步更新页码/边界禁用态并重绘（未就绪页画占位），
         * 页图渲染请求按 当前页 → 下一页 → 上一页 优先级入队（过时 pending 一并取消）——
         * <b>不同步渲染</b>（复审 P2：整绘曾在 EDT 连跑 3 页致卡顿）。
         */
        void goToPage(int page) {
            int p = Math.max(0, Math.min(totalPages - 1, page));
            current = p;
            requestPages(p);
            pageLabel.setText(AstMessages.getFmt("print.preview.page-of", Integer.valueOf(p + 1), Integer.valueOf(totalPages)));
            prevBtn.setEnabled(p > 0);
            nextBtn.setEnabled(p < totalPages - 1);
            viewport.repaint();
        }

        /**
         * 重排渲染请求（EDT）：清旧 pending（翻页快于渲染时，非新当前 ±1 的过时请求取消——防积压），
         * 按 当前 → 下一 → 上一 优先级补缺。去重：已缓存页与渲染中页（inFlight）不入队。
         */
        private void requestPages(int p) {
            synchronized (renderLock) {
                pendingPages.clear();
                int[] order = { p, p + 1, p - 1 };
                for (int q : order) {
                    if (q < 0 || q >= totalPages || cache.containsKey(Integer.valueOf(q))) continue;
                    if (q == inFlight) continue;   // 渲染中——发布时自会入缓存
                    pendingPages.add(Integer.valueOf(q));
                }
                renderLock.notifyAll();   // 唤醒 worker
            }
        }

        /** 渲染 worker 主循环（后台 daemon 线程）：取队 → 条带渲染；空闲等待，关闭退出。 */
        private void renderLoop() {
            while (true) {
                int page;
                synchronized (renderLock) {
                    while (!closed && pendingPages.isEmpty()) {
                        try { renderLock.wait(); } catch (InterruptedException e) { return; }
                    }
                    if (closed) return;
                    page = pendingPages.iterator().next().intValue();
                    pendingPages.remove(Integer.valueOf(page));
                    inFlight = page;   // 与取队同锁：EDT 入队去重看不到空窗
                }
                // 持锁结束——此后不持锁 invokeAndWait（防与 EDT 取锁互等死锁）。
                // 过时页（翻页快于渲染，非当前 ±1）由 renderPageStriped 首个条带检查统一放弃。
                int outcome = renderPageStriped(page);
                if (closed) return;
                if (outcome == RENDER_ABANDONED) {
                    synchronized (renderLock) {
                        inFlight = -1;   // 先清——与 EDT 入队去重的互看窗口在锁内闭合
                        if (Math.abs(page - current) <= 1 && !pendingPages.contains(Integer.valueOf(page))) {
                            pendingPages.add(Integer.valueOf(page));   // 中途变热（翻回来）：回锅重排队
                            renderLock.notifyAll();
                        }
                    }
                }
                // RENDER_DELIVERED：inFlight 由 EDT 发布块条件清（避免与下一页赋值互踩）；
                // RENDER_FAILED：不回锅（防坏页无限重试刷屏），用户再翻页时自然重试。
                try { Thread.sleep(INTER_PAGE_PAUSE_MS); } catch (InterruptedException e) { return; }
            }
        }

        /** 渲染结果：已交付 EDT 发布 / 过时放弃（可回锅）/ 失败（不回锅）。 */
        private static final int RENDER_DELIVERED = 0;
        private static final int RENDER_ABANDONED = 1;
        private static final int RENDER_FAILED = 2;

        /**
         * 条带化渲染一页：图像分配/整页白底在 worker 线程（图像未发布，无并发访问——EDT 只绘
         * 已入缓存的图像）；实际 {@code printable.print}（内部 {@code c.print}，非线程安全）
         * 每条带一次经 {@code invokeAndWait} 回 EDT 执行（clip 相交自动限定绘制范围，与
         * {@code renderPageOffscreen} 整页渲染同源数学）。条带间检查取消（关闭/过时）。
         *
         * @return {@link #RENDER_DELIVERED} = 图像已交付 EDT 发布（缓存回填 + 当前页重绘）；
         *         {@link #RENDER_ABANDONED} = 过时/中断弃图；{@link #RENDER_FAILED} = 渲染失败
         */
        private int renderPageStriped(final int page) {
            final BufferedImage img = new BufferedImage(pageW, pageH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g0 = img.createGraphics();
            try {
                g0.setColor(Color.WHITE);
                g0.fillRect(0, 0, pageW, pageH);
            } finally {
                g0.dispose();
            }
            int bands = Math.max(1, (pageH + BAND_HEIGHT_PX - 1) / BAND_HEIGHT_PX);
            final int bandH = (pageH + bands - 1) / bands;
            for (int b = 0; b < bands; b++) {
                if (closed || Math.abs(page - current) > 1) return RENDER_ABANDONED;   // 条带间取消点（关闭/过时）
                final int y0 = b * bandH;
                final int y1 = Math.min(pageH, y0 + bandH);
                try {
                    SwingUtilities.invokeAndWait(new Runnable() {
                        public void run() {
                            if (closed) return;
                            Graphics2D bg = img.createGraphics();
                            try {
                                bg.clipRect(0, y0, pageW, y1 - y0);   // 条带裁剪（printable 页切片 clip 自动相交）
                                try {
                                    printable.print(bg, fmt, page);
                                } catch (PrinterException e) {
                                    throw new IllegalStateException("打印预览渲染失败: " + e.getMessage(), e);
                                }
                            } finally {
                                bg.dispose();
                            }
                        }
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return RENDER_ABANDONED;   // 关闭中断：弃图退出
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    LOG.warn("预览页 " + (page + 1) + " 渲染失败", cause);
                    return RENDER_FAILED;   // worker 存活：单页失败不杀渲染循环
                }
            }
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {   // EDT 回填：缓存 + 当前页重绘（占位换真图）
                    if (inFlight == page) inFlight = -1;
                    if (closed || cache.containsKey(Integer.valueOf(page))) return;
                    cache.put(Integer.valueOf(page), img);   // 访问序 LRU 超限逐出最旧
                    if (current == page) viewport.repaint();
                }
            });
            return RENDER_DELIVERED;
        }

        // ---- 包内访问器（自检断言用） ----

        /** 总页数。 */
        int totalPages() { return totalPages; }

        /** 当前页（0 基）。 */
        int currentPageIndex() { return current; }

        /** 缓存页数（≤ 3）。 */
        int cachedPageCount() { return cache.size(); }

        /** 某页是否已缓存。 */
        boolean isPageCached(int page) { return cache.containsKey(Integer.valueOf(page)); }

        /** 上一页按钮。 */
        PreviewButton prevButton() { return prevBtn; }

        /** 下一页按钮。 */
        PreviewButton nextButton() { return nextBtn; }

        /** 显示打印失败错误条（danger 对卡片底派生 ≥ 4.5:1，随绘断言）。 */
        void showError(String message) {
            Theme theme = ThemeManager.getCurrent();
            Color fg = ElementTheme.ensureContrast(theme.getDanger(), theme.getOverlaySurface(), 4.5f);
            ElementTheme.assertContrast(fg, theme.getOverlaySurface(), "PrintUtil preview error text on card bg");
            errorLabel.setForeground(fg);
            errorLabel.setText(message);
            errorLabel.setVisible(true);
            revalidate();
            repaint();
        }

        /** 清除错误条（每次打印尝试前）。 */
        void clearError() {
            if (!errorLabel.isVisible()) return;
            errorLabel.setVisible(false);
            errorLabel.setText(null);
            revalidate();
            repaint();
        }

        /** 当前页码文案（如「第 1 / 3 页」）。 */
        String pageLabelText() { return pageLabel.getText(); }

        /** 取已缓存页图（自检断言用；未缓存返回 null）。EDT。 */
        BufferedImage cachedImage(int page) { return cache.get(Integer.valueOf(page)); }

        /** 渲染器是否已停（关闭标记；disposeCache 后为 true——会话标志断言用）。 */
        boolean isRendererShutdown() { return closed; }

        /** 渲染线程是否仍存活（关闭后轮询线程终止用）。 */
        boolean isRendererThreadAlive() { return rendererThread != null && rendererThread.isAlive(); }

        /**
         * 关闭/被新会话取代：停渲染 worker（closed 标记 + 清 pending + 唤醒 + 中断）并清缓存
         * （释放页面图像内存）。幂等；EDT（× / Esc / 关闭按钮回调与重开取代两路汇于此）。
         */
        void disposeCache() {
            closed = true;
            synchronized (renderLock) {
                pendingPages.clear();
                renderLock.notifyAll();
            }
            rendererThread.interrupt();   // 唤醒 lock.wait / 页间 sleep；EDT 内已排队的条带块自见 closed 空转
            cache.clear();
        }
    }

    // ==================== 预览卡片外壳（自绘，core 风格） ====================

    /**
     * 预览卡片（自绘外壳，core 风格——P2 备案兑现：不再经 ui 包 AstDialog）：
     * GlassPane 遮罩上居中的圆角卡 = 标题栏（jobName + 自绘 ×）+ 预览面板（{@link PrintPreviewPane}）
     * + 页脚（关闭按钮）。
     * <p>
     * 绘制口径对齐 AstDialog.DialogCardPanel 先例：overlaySurface 圆角底（radius =
     * {@code radiusBase×2}）+ borderBase 1px 描边 + 主题字体——token 全走
     * {@link ThemeManager#getCurrent()}，零硬编码色；整卡经 core {@link Animator} 淡入淡出
     * （打开随遮罩淡入、关闭结算后淡出，子件同步消失）。
     * </p>
     * <p>
     * 关闭三路汇于 {@link #userClose()}（标题栏 × / Esc〔GlassPane.setEscapeAction 既有通道〕/
     * 页脚关闭按钮），{@code finished} 防重入闸；重开取代走 {@link #supersede()}（同步结算 +
     * 立即摘卡，不走淡出——异步收尾会误关新会话的遮罩，AstDialog 二次 show 同款语义）。
     * </p>
     */
    private static final class PreviewCardPanel extends JPanel {
        private final String title;
        private final JComponent body;
        private final Runnable onClose;     // 会话结算（停 worker / 恢复尺寸；「被取代」分支自判）
        private final Runnable onRemoved;   // 卡片离场收尾（失活遮罩 + 摘卡 + 清 CARD_KEY）
        /** 防重入结算闸：× / Esc / 关闭按钮 / 被取代多通道并发触发只结算一次。 */
        private boolean finished;
        /** 整卡透明度（Animator 驱动，EDT 写；整卡统一淡入淡出防子件消失不同步）。 */
        private float cardAlpha;
        private final Animator fadeAnim;

        PreviewCardPanel(String title, JComponent body, Runnable onClose, Runnable onRemoved) {
            setLayout(new BorderLayout());
            setOpaque(false);
            this.title = title;
            this.body = body;
            this.onClose = onClose;
            this.onRemoved = onRemoved;
            this.cardAlpha = 0f;
            this.fadeAnim = new Animator(ThemeManager.getCurrent().getAnimBase(),
                    new Easing() { public float apply(float t) { return Easing.easeOut(t); } },
                    new Animator.Listener() {
                        public void update(float v) { cardAlpha = v; repaint(); }
                    });
            buildLayout();
        }

        /** 标题栏（48px：overlaySurface 底 + borderBase 分隔线 + 主题大字 + 自绘 ×）+ 预览体 + 页脚（64px）。 */
        private void buildLayout() {
            final PreviewCloseButton closeX = new PreviewCloseButton();
            closeX.setOnClick(new Runnable() { public void run() { userClose(); }});
            final JPanel titleBar = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        Theme theme = ThemeManager.getCurrent();
                        g2.setColor(theme.getOverlaySurface());
                        g2.fillRect(0, 0, getWidth(), getHeight());
                        g2.setColor(theme.getBorderBase());
                        g2.drawLine(0, getHeight() - 1, getWidth() - 1, getHeight() - 1);
                        g2.setColor(theme.getTextPrimary());
                        ElementTheme.assertContrast(theme.getTextPrimary(), theme.getOverlaySurface(),
                                "PrintUtil preview card title");
                        g2.setFont(theme.getFontLarge().deriveFont(Font.BOLD));
                        FontMetrics fm = g2.getFontMetrics();
                        int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                        g2.drawString(title, theme.getSpaceGroup(), baseY);
                    } finally {
                        g2.dispose();
                    }
                }
                @Override public Dimension getPreferredSize() { return new Dimension(480, 48); }
                @Override public Dimension getMinimumSize() { return new Dimension(200, 48); }
                @Override public void doLayout() {
                    super.doLayout();
                    closeX.setBounds(getWidth() - 16 - 20, (getHeight() - 20) / 2, 20, 20);
                }
            };
            titleBar.setOpaque(false);
            titleBar.setLayout(null);   // closeX 绝对定位（AstDialog 标题栏同式）
            titleBar.add(closeX);
            add(titleBar, BorderLayout.NORTH);

            int pad = ThemeManager.getCurrent().getSpaceGroup();   // 语义 group → lg=24，与 AstDrawer 同源
            JPanel bodyWrap = new JPanel(new BorderLayout());
            bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
            bodyWrap.setOpaque(false);
            bodyWrap.add(body, BorderLayout.CENTER);
            add(bodyWrap, BorderLayout.CENTER);

            final JPanel footer = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setColor(ThemeManager.getCurrent().getBorderBase());
                        g2.drawLine(0, 0, getWidth() - 1, 0);
                    } finally {
                        g2.dispose();
                    }
                }
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
                @Override public Dimension getPreferredSize() { return new Dimension(480, 64); }
                @Override public Dimension getMinimumSize() { return new Dimension(200, 64); }
            };
            Theme theme = ThemeManager.getCurrent();
            // 语义：页脚垂直 lg=24（AstDialog 卡同式）
            footer.setLayout(new FlowLayout(FlowLayout.RIGHT, theme.getSpaceMd(), theme.getSpaceLg()));
            footer.setOpaque(false);
            PreviewButton closeBtn = new PreviewButton(AstMessages.get("print.preview.close"), PreviewButton.PRIMARY);
            closeBtn.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) { userClose(); }
            });
            footer.add(closeBtn);
            add(footer, BorderLayout.SOUTH);
        }

        /** 启动整卡淡入（随遮罩淡入）。 */
        void startFadeIn() { fadeAnim.go(0f, 1f); }

        /**
         * 用户关闭（标题栏 × / Esc / 页脚关闭按钮）：先同步结算（onClose——停 worker、恢复尺寸），
         * 再整卡淡出，淡出完成摘卡并失活遮罩。
         */
        void userClose() {
            if (finished) return;
            finished = true;
            if (onClose != null) { try { onClose.run(); } catch (Throwable ignore) {} }
            fadeAnim.go(cardAlpha, 0f, new Runnable() { public void run() { removeFromGlass(); }});
        }

        /** 重开取代：同步结算 + 立即摘卡（不走淡出——异步收尾会误关新会话的遮罩）。 */
        void supersede() {
            if (finished) return;
            finished = true;
            fadeAnim.stop();   // 同时清除未完成的摘卡回调（Animator.stop 契约）
            if (onClose != null) { try { onClose.run(); } catch (Throwable ignore) {} }
            removeFromGlass();
        }

        /** 摘卡 + 失活遮罩（淡出完成 / 被取代两路汇于此；重复进入由 finished 闸挡住）。 */
        private void removeFromGlass() {
            Container parent = getParent();
            if (parent != null) {
                parent.remove(PreviewCardPanel.this);
                parent.repaint();
            }
            if (onRemoved != null) { try { onRemoved.run(); } catch (Throwable ignore) {} }
        }

        /** 卡片首选尺寸（AstDialog 卡同式：宽 480..720、高上限 640；chrome 48+64 + 双侧 group 内衬）。 */
        @Override public Dimension getPreferredSize() {
            Dimension bp = body.getPreferredSize();
            Theme theme = ThemeManager.getCurrent();
            int pad = theme.getSpaceGroup();
            int w = Math.max(320, Math.max(480, bp.width + 2 * pad + 40));
            int h = 48 + 64 + 2 * pad + Math.max(100, bp.height);
            w = Math.min(w, 720);
            h = Math.min(h, 640);
            return new Dimension(w, h);
        }

        /**
         * 卡片最小尺寸 320×260（AstDialog 卡同款下限：body 首选过小时卡片仍保持可用）。
         *
         * @return 固定尺寸（320, 260）
         */
        @Override public Dimension getMinimumSize() { return new Dimension(320, 260); }

        /**
         * 恒关闭「兄弟互不重叠」绘制优化：卡内子件存在绝对定位/重叠布局
         * （标题栏 null-layout 关闭钮等），优化裁剪路径会漏绘重叠区。
         *
         * @return 恒 false
         */
        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        /** 圆角卡底（overlaySurface）+ 1px borderBase 描边；对比度随绘断言（AstDialog 卡先例照搬）。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Theme theme = ThemeManager.getCurrent();
                ElementTheme.assertContrast(theme.getTextRegular(), theme.getOverlaySurface(),
                        "PrintUtil preview card body");
                int r = theme.getRadiusBase() * 2;
                RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f,
                        getWidth() - 1.5f, getHeight() - 1.5f, r, r);
                g2.setColor(theme.getOverlaySurface());
                g2.fill(rect);
                g2.setColor(theme.getBorderBase());
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rect);
            } finally {
                g2.dispose();
            }
        }

        /** 整卡随 cardAlpha 统一淡入淡出（标题栏/体/页脚同步消失）。 */
        @Override public void paint(Graphics g) {
            if (cardAlpha >= 0.999f) { super.paint(g); return; }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, cardAlpha))));
            super.paint(g2);
            g2.dispose();
        }
    }

    /**
     * 预览卡标题栏自绘 × 关闭钮（core 风格轻量件，替代 ui 包 AstCloseButton）：20px 点击区 +
     * 矢量 ×（textRegular 常态 / hover 主墨对卡片底派生 ≥ 4.5:1，随绘断言）。无 hover 动画
     * （预览卡内反馈即时切换，保持轻量）；键盘关闭由 GlassPane Esc 通道承担（窗口级）。
     */
    private static final class PreviewCloseButton extends JComponent {
        private boolean hover;
        private Runnable onClick;

        PreviewCloseButton() {
            setPreferredSize(new Dimension(20, 20));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) {
                    if (onClick != null) onClick.run();
                }
            });
        }

        /** 设置点击动作（关闭卡）。 */
        void setOnClick(Runnable r) { this.onClick = r; }

        /**
         * 自绘矢量 ×：常态 textRegular、hover 主墨（primary 对卡片底 overlaySurface 派生
         * ≥ 4.5:1）；1.6f 圆头笔画两对角线（20px 点击区内 8px 字形，比例对齐
         * AstCloseButton 20px 档）；随绘断言对比度。
         *
         * @param g 目标画笔
         */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Theme theme = ThemeManager.getCurrent();
                Color ink = hover
                        ? ElementTheme.ensureContrast(theme.getPrimary(), theme.getOverlaySurface(), 4.5f)
                        : theme.getTextRegular();
                ElementTheme.assertContrast(ink, theme.getOverlaySurface(), "PrintUtil preview close x");
                g2.setColor(ink);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int m = 6;   // 20px 点击区内 × 字形边距（8px 字形，比例对齐 AstCloseButton 20px 档）
                g2.drawLine(m, m, getWidth() - m, getHeight() - m);
                g2.drawLine(getWidth() - m, m, m, getHeight() - m);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * 预览卡自绘按钮（core 风格轻量件，替代 ui 包 AstButton）。派生 {@link JButton} 保留
     * 焦点遍历 / 空格·Enter 键激活 / doClick 语义（「简单可靠且可聚焦可键盘激活」的取舍），
     * 绘制全自绘（contentAreaFilled/borderPainted/focusPainted 全关，paintComponent 整绘）。
     * <p>
     * 取色口径对齐 AstButton 同档派生：DEFAULT = fillBlank 底 + borderBase 描边 + textRegular
     * 墨（hover/press：light 主色淡染底 / dark 主题 hover/press 面，墨 = 主色对实效底派生
     * ≥ 4.5:1）；PRIMARY = 主色加深到白字 ≥ 4.5:1（hover ×0.88 / press ×0.78 沿加深方向）；
     * 禁用 = textSecondary 对 fillBlank 派生（构造即达标）。焦点 = 2px 主墨描边
     * （非文字对比 ≥ 3:1，AstButton S-3 范式）。全部状态随绘 assertContrast。
     * </p>
     */
    private static final class PreviewButton extends JButton {
        static final int DEFAULT = 0;
        static final int PRIMARY = 1;

        private final int type;

        PreviewButton(String text, int type) {
            super(text);
            this.type = type;
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setFont(ThemeManager.getCurrent().getFontBase());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        /** 编程点击（自检用）：禁用态忽略（对齐既有 AstButton.doClick 语义）。 */
        @Override public void doClick() {
            if (!getModel().isEnabled()) return;
            super.doClick();
        }

        /**
         * 首选尺寸：高 = 控件高度 DEFAULT 档，宽 = 文字宽 + 双侧 LG 内边距，
         * 且宽不低于高（空文字时退化为近方形）。
         *
         * @return 按当前主题与文字计算的首选尺寸
         */
        @Override public Dimension getPreferredSize() {
            Theme theme = ThemeManager.getCurrent();
            FontMetrics fm = getFontMetrics(getFont());
            int h = theme.getControlHeight(SizeTier.DEFAULT);
            String text = getText();
            int w = fm.stringWidth(text == null ? "" : text) + 2 * theme.getSpaceLg();
            return new Dimension(Math.max(w, h), h);
        }

        /**
         * 全自绘按钮面：按模型状态取色——PRIMARY = 主色原色 + 白字（实心填充白字豁免；
         * hover 提亮 0.2 / press 压暗 0.78）；DEFAULT = fillBlank 底 + 淡染 hover/press 面 +
         * 主墨对实效底派生；禁用 = fillBase 底 + borderLight 描边 + textDisabled 墨（>= 3:1）；
         * radiusBase 圆角，DEFAULT 档与禁用态描边 + 焦点 2px 主墨框。
         *
         * @param g 目标画笔
         */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Theme theme = ThemeManager.getCurrent();
                ButtonModel m = getModel();
                Color bg;
                Color fg;
                if (!m.isEnabled()) {
                    bg = theme.getFillBase();
                    fg = theme.getTextDisabled();
                } else if (type == PRIMARY) {
                    // 2026-11-28 提亮裁定（评审 Important-4：本处为全库最后一处白字压暗派生）：
                    // primary 原色 + 白字（实心填充白字豁免），hover 提亮 0.2 / 按下压暗 0.78（AstButton 同口径）
                    bg = theme.getPrimary();
                    fg = Color.WHITE;
                    if (m.isPressed()) bg = ElementTheme.darken(bg, 0.78f);
                    else if (m.isRollover()) bg = ElementTheme.lighten(bg, 0.2f);
                } else {
                    bg = theme.getFillBlank();
                    if (m.isPressed()) bg = theme.isDark()
                            ? theme.pressSurface(bg)
                            : ElementTheme.lighten(theme.getPrimary(), 0.8f);
                    else if (m.isRollover()) bg = theme.isDark()
                            ? theme.hoverSurface(bg)
                            : ElementTheme.lighten(theme.getPrimary(), 0.9f);
                    fg = (m.isRollover() || m.isPressed())
                            ? ElementTheme.ensureContrast(theme.getPrimary(), bg, 4.5f)
                            : theme.getTextRegular();
                }
                // 2026-11-30 提亮裁定（评审 Important-4）：PRIMARY 按钮底 = 原色 + 白字走
                // 「实心填充白字豁免」——等值断言防回潮（原 ≥4.5 对比断言随裁定撤销）
                if (!m.isEnabled()) {
                    ElementTheme.assertContrast(fg, bg, "PrintUtil preview button disabled (" + getText() + ")", 3.0f);
                } else if (type == PRIMARY) {
                    if (!m.isPressed() && !m.isRollover()) {
                        ElementTheme.check(bg.getRGB() == theme.getPrimary().getRGB(),
                                "PrintUtil PRIMARY 按钮底应为 primary 原色, got " + bg);
                    }
                } else {
                    ElementTheme.assertContrast(fg, bg, "PrintUtil preview button (" + getText() + ")");
                }
                int r = theme.getRadiusBase();
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), r, r);
                if (type == DEFAULT || !m.isEnabled()) {
                    g2.setColor(!m.isEnabled() ? theme.getBorderLight() : theme.getBorderBase());
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, r, r);
                }
                if (hasFocus()) {   // 焦点可见性：键盘激活反馈
                    g2.setColor(ElementTheme.ensureContrast(theme.getPrimary(), theme.getFillBlank(), 3.0f));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, r, r);
                }
                String text = getText();
                if (text != null) {
                    g2.setColor(fg);
                    g2.setFont(getFont());
                    FontMetrics fm = g2.getFontMetrics();
                    int tx = (getWidth() - fm.stringWidth(text)) / 2;
                    int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(text, Math.max(tx, 0), ty);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /** main：跑自检。 */
    public static void main(String[] args) throws PrinterException {
        selfCheck();
    }
}
