package org.swelement.framework.util;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCloseButton;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstTable;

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
 * 则在 {@code finally} 中恢复组件原尺寸。AstTable 的 preferred 尺寸即全表
 * （当前排序 + 过滤视图，与导出口径一致），故 printTable = 全表跨页打印。
 * </p>
 * <p>
 * 线程约定：须在 <b>EDT（Event Dispatch Thread）</b>上调用（内部走 {@code c.print}，
 * 与 Swing 组件渲染同一线程约束）。
 * </p>
 * <p>
 * 打印预览（P2-F 续）：{@link #previewComponent(Component, String)}/{@link #previewTable(AstTable, String)}
 * 在组件所在窗口弹出模态预览卡片（AstDialog 卡片 + GlassPane 遮罩；Esc/×/关闭按钮均可关闭）——
 * 既有 Printable 在离屏 BufferedImage 上逐页渲染（页几何与打印入口同源 {@code PrinterJob.defaultPage()}），
 * 适区缩放保持纵横比 + 1px 页边框线；底部工具条 = 上一页 /「第 x / n 页」/ 下一页 / 打印
 * （打印复用 {@code printComponent}/{@code printTable} 同 jobName 路径，预览不关闭可反复打印）；
 * 只渲染当前页 ±1 邻接页（访问序 LRU 缓存上限 3 页，不预渲染全部），页数上限 500 防呆。
 * 分层说明：本类因表格打印历史上已依赖 ui 包（AstTable），预览 UI 复用 ui 包组件
 * （AstDialog/AstButton/AstMessageBox）不构成新增分层违规。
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
     * 便捷打印表格全表：{@link AstTable} 的 preferred 尺寸即全表
     * （<b>当前排序 + 过滤视图</b>的全表，与 {@code exportCsv}/剪贴板导出口径一致），
     * 跨页分片由 {@link #componentPrintable(Component)} 完成。尺寸 {@code finally} 恢复。
     *
     * @param table      待打印表格（非 null；打印为全表普通渲染——冻结带按普通列）
     * @param jobName    打印作业名（非 null）
     * @param showDialog true = 先弹系统打印对话框（用户取消则不打印）
     * @throws PrinterException       打印失败
     * @throws IllegalArgumentException table / jobName 为 null，或全表尺寸 ≤ 0（附值）
     */
    public static void printTable(AstTable table, String jobName, boolean showDialog) throws PrinterException {
        printComponent(table, jobName, showDialog);
    }

    // ==================== 打印预览（P2-F 续） ====================

    /** 预览页数上限（防呆：数百页大表预览渲染/内存不可控，超出按上限截断）。 */
    private static final int MAX_PREVIEW_PAGES = 500;

    /** 活动预览会话（按组件弱键：重开取代，旧会话回调不再恢复尺寸；EDT 单线程访问无需同步）。 */
    private static final Map<Component, PreviewSession> previewSessions =
            new WeakHashMap<Component, PreviewSession>();

    /** 预览会话：关闭时要恢复的原尺寸（弱键表的 value；重开链上传递最早的原尺寸）。 */
    private static final class PreviewSession {
        final Dimension savedSize;

        PreviewSession(Dimension savedSize) {
            this.savedSize = new Dimension(savedSize);
        }
    }

    /**
     * 打印预览任意组件：在组件所在窗口上弹出模态预览卡片（AstDialog 卡片 + GlassPane 遮罩，
     * Esc/×/关闭按钮均可关闭），逐页离屏渲染既有 {@link #componentPrintable(Component)} 分页。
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
     * （AstTable preferred 尺寸即全表，当前排序 + 过滤视图），打印按钮走
     * {@link #printTable(AstTable, String, boolean)} 同 jobName 路径。
     *
     * @param table   待预览表格（非 null，全表尺寸 &gt; 0，且已加入某窗口）
     * @param jobName 预览标题 / 打印作业名（非 null）
     * @throws IllegalArgumentException  table / jobName 为 null，全表尺寸 ≤ 0（附值），或表格不在任何窗口中
     * @throws IllegalStateException     无头（headless）环境调用
     */
    public static void previewTable(AstTable table, String jobName) {
        previewInternal(table, jobName, true);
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

    /** 预览装配（EDT 上）：尺寸会话管理 + Printable/页几何同源 + AstDialog 卡片承载。 */
    private static void openPreviewOnEDT(final Component c, final String jobName, Window owner, final boolean tableMode) {
        PreviewSession prevSession = previewSessions.get(c);
        final Dimension savedSize = prevSession != null
                ? prevSession.savedSize   // 重开链：保留最早的原尺寸（旧会话回调自此跳过恢复）
                : c.getSize();
        final PreviewSession session = new PreviewSession(savedSize);
        previewSessions.put(c, session);
        Dimension pref = validate(c);
        final Printable printable = componentPrintable(c);   // 置 preferred 尺寸（预览会话托管）
        PageFormat pf = PrinterJob.getPrinterJob().defaultPage();   // 页几何与 doPrint 同源
        int total = Math.min(MAX_PREVIEW_PAGES,
                pageCount(pref.width, pref.height, pf.getImageableWidth(), pf.getImageableHeight()));
        PrintPreviewPane.PrintAction action = new PrintPreviewPane.PrintAction() {
            public void run() throws PrinterException {
                if (tableMode) PrintUtil.printTable((AstTable) c, jobName, true);
                else PrintUtil.printComponent(c, jobName, true);
            }
        };
        final PrintPreviewPane pane = new PrintPreviewPane(printable, pf, Math.max(1, total), owner, action);
        AstDialog.show(owner, jobName, AstMessages.get("print.preview.close"), null, pane,
                new AstDialog.ResultCallback() {
                    public void onResult(int resultCode) {
                        if (previewSessions.get(c) == session) {
                            previewSessions.remove(c);
                            pane.disposeCache();
                            c.setSize(session.savedSize);   // 关闭恢复原尺寸（× / Esc / 关闭按钮同汇于此）
                        }
                        // 被新会话取代：尺寸归新会话管理（原尺寸已链上传递）
                    }
                });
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
     * 离屏渲染一页（白底整页，尺寸 = PageFormat 整页）：预览的逐页渲染入口。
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
            AstTable t = new AstTable(new AstTable.Column[] {
                    new AstTable.Column("列A", 120), new AstTable.Column("列B", 120) });
            PrintUtil.printTable(t, null, false);
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "printTable null jobName 应抛 IAE";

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
     * 预览 UI 自检：开预览 → 卡片/按钮/页码状态 → 翻页与 LRU 缓存 → 边界禁用 →
     * 二次打开防误恢复 → × 关闭恢复尺寸 → 非 EDT 调用 marshal。窗口 finally dispose（防挂住纪律）。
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
        try {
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
                    assert pane != null : "预览卡片应含 PrintPreviewPane";
                    int total = pane.totalPages();
                    assert total >= 2 : "400×6000 组件预览应 ≥ 2 页, got " + total;
                    assert tall.getWidth() == 400 && tall.getHeight() == 6000
                            : "预览期组件应保持 preferred 尺寸, got " + tall.getWidth() + "x" + tall.getHeight();
                    // 初始页态：第 1 / n 页；上一页禁用、下一页可用
                    assert pane.currentPageIndex() == 0 : "初始应为第 1 页";
                    assert !pane.prevButton().isEnabled() : "第 1 页上一页按钮应禁用";
                    assert pane.nextButton().isEnabled() : "非末页下一页按钮应可用";
                    assert pane.pageLabelText().equals(AstMessages.getFmt("print.preview.page-of", 1, total))
                            : "初始页码文案应为 第 1 / n 页, got " + pane.pageLabelText();
                    assert pane.isPageCached(0) : "当前页应在缓存";
                    // 翻页 + LRU-3 缓存（当前页 ±1 预取）
                    pane.goToPage(1);
                    assert pane.currentPageIndex() == 1 && pane.isPageCached(0) && pane.isPageCached(1)
                            : "goToPage(1) 后当前页与邻页应在缓存";
                    if (total >= 3) {
                        assert pane.isPageCached(2) : "相邻页（下一页）应预取缓存";
                        assert pane.cachedPageCount() == 3 : "缓存上限 3 页, got " + pane.cachedPageCount();
                    }
                    pane.goToPage(total - 1);
                    assert !pane.nextButton().isEnabled() : "末页下一页按钮应禁用";
                    assert pane.prevButton().isEnabled() : "末页上一页按钮应可用";
                    assert pane.pageLabelText().equals(AstMessages.getFmt("print.preview.page-of", total, total))
                            : "末页页码文案应为 第 n / n 页, got " + pane.pageLabelText();
                    assert pane.cachedPageCount() <= 3 : "任意时刻缓存 ≤ 3 页, got " + pane.cachedPageCount();
                    // 真实按钮点击路径（AstButton.doClick：编程触发，禁用态忽略）
                    pane.prevButton().doClick();
                    assert pane.currentPageIndex() == total - 2
                            : "点击上一页应回退一页, got 第 " + (pane.currentPageIndex() + 1) + " 页";
                    // 二次打开同组件：前会话回调不得误恢复尺寸（会话取代 + 原尺寸链上传递）
                    PrintUtil.previewComponent(tall, "预览自检2");
                    PrintPreviewPane pane2 = findPreviewPane(f);
                    assert pane2 != null && pane2 != pane : "二次预览应换新卡";
                    assert tall.getWidth() == 400 && tall.getHeight() == 6000
                            : "二次打开后组件应保持 preferred（前会话不得误恢复）";
                    // × 关闭 → 尺寸恢复原值
                    clickPreviewClose(f);
                    try { Thread.sleep(400); } catch (InterruptedException ignore) {}
                    assert tall.getSize().width == orig[0].width && tall.getSize().height == orig[0].height
                            : "关闭预览后组件尺寸应恢复原值, got " + tall.getSize() + " 期望 " + orig[0];
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);

            // EDT marshal：非 EDT 线程调用不抛异常，经 invokeLater 异步装配卡片
            PrintUtil.previewComponent(tall, "预览自检3");
            final PrintPreviewPane[] pane3 = { null };
            edtSync(new Runnable() { public void run() {
                pane3[0] = findPreviewPane(f);
            }});
            assert pane3[0] != null : "非 EDT 调用应经 invokeLater 装配卡片";
            edtSync(new Runnable() { public void run() { clickPreviewClose(f); }});
            try { Thread.sleep(400); } catch (InterruptedException ignore) {}
            assert tall.getSize().width == orig[0].width && tall.getSize().height == orig[0].height
                    : "关闭（marshal 路径）后尺寸应恢复, got " + tall.getSize();
        } finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); }}); } catch (Throwable ignore) {}
        }
    }

    /** invokeAndWait 包装：受检异常转 RuntimeException（自检不声明 throws）。 */
    private static void edtSync(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            throw new RuntimeException(e);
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

    /** 点击预览卡片标题栏的 × 关闭钮（合成鼠标事件，与 AstDialog 自检同款路径）。 */
    private static void clickPreviewClose(JFrame f) {
        Component gp = f.getGlassPane();
        if (!(gp instanceof Container)) return;
        Queue<Container> q = new LinkedList<Container>();
        q.add((Container) gp);
        AstCloseButton closeX = null;
        while (!q.isEmpty() && closeX == null) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof AstCloseButton) { closeX = (AstCloseButton) ch; break; }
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
     * 渲染策略：既有 Printable 在离屏 BufferedImage 上逐页渲染（页几何与打印入口同源）；
     * 只渲染当前页 ±1 邻接页（访问序 LRU 缓存上限 3 页），不预渲染全部——大页数（上限
     * {@code MAX_PREVIEW_PAGES=500} 防呆）下翻页成本恒定。翻页到边界时按钮禁用。
     * </p>
     */
    private static final class PrintPreviewPane extends JPanel {
        /** 邻接页缓存上限（当前页 ±1，LRU 3 页）。 */
        private static final int CACHE_PAGES = 3;

        private final Printable printable;
        private final PageFormat fmt;
        private final int totalPages;
        private final int pageW;
        private final int pageH;
        private final Window owner;
        private final PrintAction printAction;
        private final JPanel viewport;
        private final AstButton prevBtn;
        private final AstButton nextBtn;
        private final JLabel pageLabel;
        private int current;
        private final LinkedHashMap<Integer, BufferedImage> cache =
                new LinkedHashMap<Integer, BufferedImage>(16, 0.75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<Integer, BufferedImage> eldest) {
                        return size() > CACHE_PAGES;
                    }
                };

        /** 打印动作（预览打印按钮回调：复用既有 printComponent/printTable 路径）。 */
        interface PrintAction {
            /** 执行打印（弹系统打印对话框）。 */
            void run() throws PrinterException;
        }

        /**
         * 构造预览面板并渲染第 1 页（含邻页预取）。
         *
         * @param printable  分页 Printable（componentPrintable 产物）
         * @param fmt        页几何（与打印入口同源的 PageFormat）
         * @param totalPages 总页数（≥ 1，调用方已按上限截断）
         * @param owner      宿主窗口（打印失败提示框属主）
         * @param printAction 打印动作
         */
        PrintPreviewPane(Printable printable, PageFormat fmt, int totalPages, Window owner, PrintAction printAction) {
            super(new BorderLayout());
            this.printable = printable;
            this.fmt = fmt;
            this.totalPages = Math.max(1, totalPages);
            this.pageW = (int) Math.ceil(fmt.getWidth());
            this.pageH = (int) Math.ceil(fmt.getHeight());
            this.owner = owner;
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

            // 底部工具条：上一页 / 页码 / 下一页 / 打印（语义：按钮间隙 md、垂直 sm）
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, theme.getSpaceMd(), theme.getSpaceSm()));
            bar.setOpaque(false);
            prevBtn = new AstButton(AstMessages.get("print.preview.prev"), AstButton.DEFAULT, false);
            nextBtn = new AstButton(AstMessages.get("print.preview.next"), AstButton.DEFAULT, false);
            pageLabel = new JLabel();
            pageLabel.setFont(theme.getFontBase());
            pageLabel.setForeground(theme.getTextRegular());
            AstButton printBtn = new AstButton(AstMessages.get("print.preview.print"), AstButton.PRIMARY, false);
            printBtn.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    try {
                        printAction.run();   // 同 jobName 路径；预览不关闭，可反复打印
                    } catch (PrinterException ex) {
                        AstMessageBox.alert(owner, AstMessageBox.MessageBoxType.ERROR,
                                AstMessages.get("common.title.error") + ": " + ex.getMessage());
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
            add(bar, BorderLayout.SOUTH);
            goToPage(0);
        }

        /** 预览区绘制：fillBlank 底 + 当前页适区缩放居中（BILINEAR）+ 1px 页边框线。 */
        private void paintViewport(Graphics2D g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Theme theme = ThemeManager.getCurrent();
                ElementTheme.assertContrast(theme.getTextRegular(), theme.getOverlaySurface(),
                        "PrintUtil preview page label on card bg");
                g2.setColor(theme.getFillBlank());
                g2.fillRect(0, 0, getWidth(), getHeight());
                BufferedImage page = pageImage(current);
                if (page == null || pageW <= 0 || pageH <= 0) return;
                int m = theme.getSpaceSm() + theme.getSpaceXs();
                double scale = Math.min((getWidth() - 2.0 * m) / pageW, (getHeight() - 2.0 * m) / pageH);
                if (scale <= 0) return;
                int dw = (int) Math.round(pageW * scale);
                int dh = (int) Math.round(pageH * scale);
                int x = (getWidth() - dw) / 2;
                int y = (getHeight() - dh) / 2;
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(page, x, y, dw, dh, null);
                g2.setColor(theme.getBorderBase());
                g2.drawRect(x - 1, y - 1, dw + 1, dh + 1);   // 页边框线（1px；阴影禁自绘）
            } finally {
                g2.dispose();
            }
        }

        /** 翻页（0 基，钳制到 [0, totalPages-1]）：渲染当前页 ±1、更新页码与边界禁用态。 */
        void goToPage(int page) {
            int p = Math.max(0, Math.min(totalPages - 1, page));
            current = p;
            ensureCached(p - 1);
            ensureCached(p);
            ensureCached(p + 1);
            pageLabel.setText(AstMessages.getFmt("print.preview.page-of", Integer.valueOf(p + 1), Integer.valueOf(totalPages)));
            prevBtn.setEnabled(p > 0);
            nextBtn.setEnabled(p < totalPages - 1);
            viewport.repaint();
        }

        /** 渲染并缓存某页（越界跳过；访问序 LRU 超限逐出最旧）。 */
        private void ensureCached(int page) {
            if (page < 0 || page >= totalPages || cache.containsKey(Integer.valueOf(page))) return;
            cache.put(Integer.valueOf(page), renderPageOffscreen(printable, fmt, page));
        }

        /** 取当前显示页图像（缺失则补渲染）。 */
        private BufferedImage pageImage(int page) {
            ensureCached(page);
            return cache.get(Integer.valueOf(page));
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
        AstButton prevButton() { return prevBtn; }

        /** 下一页按钮。 */
        AstButton nextButton() { return nextBtn; }

        /** 当前页码文案（如「第 1 / 3 页」）。 */
        String pageLabelText() { return pageLabel.getText(); }

        /** 关闭时清空缓存（释放页面图像内存）。 */
        void disposeCache() { cache.clear(); }
    }

    /** main：跑自检。 */
    public static void main(String[] args) throws PrinterException {
        selfCheck();
    }
}
