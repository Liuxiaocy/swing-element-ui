package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstAbstractComponent;

import org.swelement.framework.util.AwaitUtil;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * 富文本 Tooltip — Radiance {@code RichTooltip} 参考实现。
 *
 * <p>标题（加粗、主要文字色）+ 分隔线 + 多段描述（常规文字色）的自绘面板，
 * 描述可含 {@code \n} 分隔的多段文本。挂在 {@link AnimatedPopup} 弹层体系上
 * （show / hideWithAnimation 淡入淡出），与 {@link AstTooltip} 共用同一套全局
 * 单例弹层模式（避免每次 hover 创建 HeavyWeight Window）。</p>
 *
 * <h3>两种用法</h3>
 * <ul>
 *   <li>手动弹出：{@code AstRichTooltip.show(invoker, "标题", "描述\n第二段")} — 立即显示</li>
 *   <li>悬停跟踪：{@code AstRichTooltipManager.getInstance().register(comp, tooltip)} —
 *       hover 500ms 后弹出、离开消失（Swing ToolTipManager 模式）</li>
 * </ul>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * // 手动显示
 * AstRichTooltip.show(btn, "保存文档", "将所有未保存的更改写入磁盘。\n快捷键：⌘S");
 *
 * // 悬停跟踪（离开自动消失，WeakHashMap 防泄漏）
 * AstRichTooltipManager.getInstance().register(panel,
 *         new AstRichTooltip("网络", "当前连接：Wi-Fi\n信号强度：良好"));
 * }</pre>
 *
 * @see AstRichTooltipManager
 * @see AstTooltip
 */
public class AstRichTooltip {

    /** 气泡内边距：左右 16px / 上下 16px（间距 S3/R1：14/10→统一 getSpaceMd() 尺码档，浮层留白）。 */
    static final int PAD_X = 16, PAD_Y = 16;
    /** 标题区到分隔线、分隔线到首段描述的间距。 */
    static final int SECTION_GAP = 8;
    /** 描述段与段之间的额外间距（间距 S3/R5：6→8 = getSpaceSm() 尺码档）。 */
    static final int PARAGRAPH_GAP = 8;
    /** 分隔线相对文字左右边的内缩（间距 S3：2→4 = getSpaceXs() 尺码档）。 */
    static final int SEP_INSET = 4;

    /** 标题文本。 */
    private final String title;
    /** 描述段落（已按 \n 拆分、去掉空行）。 */
    private final String[] paragraphs;

    /**
     * 创建富文本 Tooltip 内容。
     *
     * @param title       标题文本，不能为 null
     * @param description 描述文本，可含 {@code \n} 表示多段，不能为 null
     * @throws IllegalArgumentException title 或 description 为 null
     */
    public AstRichTooltip(String title, String description) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (description == null) throw new IllegalArgumentException("description must not be null");
        this.title = title;
        this.paragraphs = parseParagraphs(description);
    }

    /** 获取标题文本。 */
    public String getTitle() { return title; }

    /** 获取描述段落数组（已按 {@code \n} 拆分）。 */
    public String[] getParagraphs() { return paragraphs.clone(); }

    /** 把描述文本按 {@code \n} 拆分为段落，过滤空行。 */
    private static String[] parseParagraphs(String description) {
        String[] raw = description.split("\n");
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        for (String s : raw) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out.toArray(new String[0]);
    }

    // ==================== 全局共享弹层（单例 AnimatedPopup 体系） ====================

    /** 全局共享弹层（与 AstTooltip 各自独立实例，均挂 TOOL 层）。 */
    static final AnimatedPopup sharedPopup = new AnimatedPopup();
    /** 自绘内容面板。 */
    private static final TooltipPanel panel = new TooltipPanel();
    /** 当前弹层对应的宿主组件（null = 未显示）。 */
    private static Component currentInvoker;

    static {
        sharedPopup.getContent().setLayout(new BorderLayout());
        sharedPopup.getContent().add(panel, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(sharedPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    /**
     * 在宿主组件下方立即显示富文本 Tooltip（无悬停延迟）。
     *
     * @param invoker     宿主组件（须已在窗口层级中显示）
     * @param title       标题文本
     * @param description 描述文本，可含 {@code \n} 多段
     * @throws IllegalArgumentException invoker 为 null
     */
    public static void show(Component invoker, String title, String description) {
        if (invoker == null) throw new IllegalArgumentException("invoker must not be null");
        showNow(invoker, new AstRichTooltip(title, description));
    }

    /**
     * 隐藏当前显示的富文本 Tooltip（带淡出动画）。
     */
    public static void hide() {
        if (currentInvoker != null) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
        }
    }

    /** 实际显示：填充面板内容并弹出（由 {@link AstRichTooltipManager} 与手动 show 共用）。 */
    static void showNow(Component invoker, AstRichTooltip tip) {
        if (!invoker.isShowing()) return;
        currentInvoker = invoker;
        panel.setContent(tip.title, tip.paragraphs);
        // 与 AstTooltip 同理：不得对 sharedPopup 调 setPreferredSize（会压缩阴影内边距），
        // 弹层总尺寸由布局按面板首选尺寸 + 2×阴影外扩自动累加。
        panel.setSize(panel.getPreferredSize());
        sharedPopup.show(invoker, AnimatedPopup.Direction.BELOW);
    }

    // ==================== 自绘内容面板 ====================

    /**
     * 富文本 Tooltip 内容面板：标题（BOLD / textPrimary）+ 分隔线（borderLight）
     * + 多段描述（textRegular），背景 fillBlank + borderBase 圆角边框。
     */
    static final class TooltipPanel extends AstAbstractComponent {
        private String title = "";
        private String[] paragraphs = new String[0];

        void setContent(String title, String[] paragraphs) {
            this.title = title;
            this.paragraphs = paragraphs;
        }

        String currentTitle() { return title; }

        String[] currentParagraphs() { return paragraphs; }

        /**
         * 自绘富提示面板：fillBlank 圆角底 + borderBase 描边、粗体标题、分隔线与多段
         * 描述（对比度断言 >=4.5:1）。
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            Color bg = theme().getFillBlank();
            Color borderC = theme().getBorderBase();
            Color titleFg = theme().getTextPrimary();
            Color descFg = theme().getTextRegular();
            // 对比度硬约束：任何状态下文字与背景 ≥ 4.5:1（WCAG 2.1 AA）
            assertContrast(titleFg, bg, "AstRichTooltip title");
            if (paragraphs.length > 0) assertContrast(descFg, bg, "AstRichTooltip description");
            // S-6 圆角语义统一：浮层档 arc=直径语义 radiusBase*2（半径 4px，与 Dialog/Popover 一致）
            int r = theme().getRadiusBase() * 2;
            RoundRectangle2D.Float rect =
                    new RoundRectangle2D.Float(0.5f, 0.5f, w - 1.5f, h - 1.5f, r, r);
            g2.setColor(bg);
            g2.fill(rect);
            g2.setColor(borderC);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
            // 标题
            Font titleFont = theme().getFontBase().deriveFont(Font.BOLD);
            g2.setFont(titleFont);
            g2.setColor(titleFg);
            FontMetrics tfm = g2.getFontMetrics();
            int y = PAD_Y + tfm.getAscent();
            g2.drawString(title, PAD_X, y);
            y += tfm.getDescent();
            // 分隔线 + 多段描述
            if (paragraphs.length > 0) {
                y += SECTION_GAP;
                g2.setColor(theme().getBorderLight());
                g2.drawLine(PAD_X + SEP_INSET, y, w - PAD_X - SEP_INSET, y);
                y += 1 + SECTION_GAP;
                Font descFont = theme().getFontSmall();
                g2.setFont(descFont);
                g2.setColor(descFg);
                FontMetrics dfm = g2.getFontMetrics();
                for (int i = 0; i < paragraphs.length; i++) {
                    y += dfm.getAscent();
                    g2.drawString(paragraphs[i], PAD_X, y);
                    y += dfm.getDescent();
                    if (i < paragraphs.length - 1) y += PARAGRAPH_GAP;
                }
            }
            g2.dispose();
        }

        /**
         * 首选尺寸：宽 = 标题与各段描述最宽者 + 左右内距，高 = 标题行 +（有描述时）
         * 分隔线区 + 各段行高与段距 + 上下内距。
         */
        @Override
        public Dimension getPreferredSize() {
            Font titleFont = theme().getFontBase().deriveFont(Font.BOLD);
            Font descFont = theme().getFontSmall();
            FontMetrics tfm = getFontMetrics(titleFont);
            FontMetrics dfm = getFontMetrics(descFont);
            int textW = tfm.stringWidth(title);
            for (String p : paragraphs) textW = Math.max(textW, dfm.stringWidth(p));
            int w = 2 * PAD_X + textW;
            int h = 2 * PAD_Y + tfm.getHeight();
            if (paragraphs.length > 0) {
                h += SECTION_GAP + 1 + SECTION_GAP
                        + paragraphs.length * dfm.getHeight()
                        + (paragraphs.length - 1) * PARAGRAPH_GAP;
            }
            return new Dimension(w, h);
        }

        /**
         * 最小尺寸 = 首选尺寸（面板不压缩）。
         */
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        /**
         * 面板无独立自检（类级 selfCheck 覆盖；空实现防基类断言重复执行）。
         */
        @Override
        protected void selfCheck() { }
    }

    // ==================== 自检 ====================

    /** EDT 同步执行辅助：包装 invokeAndWait，把 Throwable 转为 RuntimeException 抛出。 */
    private static void onEDT(Runnable r) {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try { r.run(); } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
    }

    private static MouseEvent mouseEvent(Component c, int id) {
        return new MouseEvent(c, id, System.currentTimeMillis(), 0, 4, 4, 0, false);
    }

    /**
     * 自检：参数校验、管理器注册/注销、悬停延迟弹出与内容面板、离开移除、
     * 注销后不再弹出、WeakHashMap 泄漏防护、手动 show/hide。
     */
    static void selfCheck() {
        // 0) 内容模型（demo 迁移）：getTitle 读回、拆段/空行过滤、段落顺序、克隆数组
        AstRichTooltip model = new AstRichTooltip("保存文档", "第一段\n\n第二段\n第三段\n");
        assert "保存文档".equals(model.getTitle()) : "getTitle 应读回标题";
        assert model.getParagraphs().length == 3
                : "\\n 拆段且空行过滤后应剩 3 段, got " + model.getParagraphs().length;
        assert "第一段".equals(model.getParagraphs()[0]) : "段落顺序应保留";
        String[] mutated = model.getParagraphs();
        mutated[0] = "X";
        assert !"X".equals(model.getParagraphs()[0]) : "getParagraphs 应返回克隆数组";

        // 1) 参数校验
        boolean threw = false;
        try { new AstRichTooltip(null, "d"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title must throw IAE"; threw = false;
        try { new AstRichTooltip("t", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null description must throw IAE"; threw = false;
        try { AstRichTooltip.show(null, "t", "d"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null invoker must throw IAE"; threw = false;
        try { AstRichTooltipManager.getInstance().register(null, new AstRichTooltip("t", "d")); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "register null component must throw IAE"; threw = false;
        try { AstRichTooltipManager.getInstance().register(new JLabel(), null); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "register null tooltip must throw IAE"; threw = false;
        try { AstRichTooltipManager.getInstance().unregister(null); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "unregister null must throw IAE";

        final AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        final JFrame[] jf = {null};
        final JButton[] btn = {null};
        onEDT(new Runnable() { public void run() {
            jf[0] = new JFrame("AstRichTooltip self-check");
            jf[0].getContentPane().setLayout(null);
            jf[0].setSize(800, 600);
            JButton b = new JButton("RICH HOVER");
            b.setBounds(200, 200, 140, 36);
            jf[0].getContentPane().add(b);
            jf[0].setVisible(true);
            btn[0] = b;
            mgr.register(b, new AstRichTooltip("保存文档",
                    "将所有未保存的更改写入磁盘。\n快捷键：⌘S\n上次保存：今天 14:32"));
            // 模拟悬停进入（Swing ToolTipManager 模式：500ms 延迟后弹出）
            b.dispatchEvent(mouseEvent(b, MouseEvent.MOUSE_ENTERED));
        }});

        // 2) 注册计数
        assert mgr.registeredCount() == 1 : "register 后应为 1, got " + mgr.registeredCount();

        // 3) hover 延迟 500ms 后弹出：内容面板存在、段落正确、挂在 AnimatedPopup 体系。
        // 轮询等待（固定 sleep 在门禁持续负载下偶发超时——2026-09-28 实证）；
        // 上限 4s 覆盖 500ms 延迟 + 300ms 动画 + 负载余量
        long rtDeadline = System.currentTimeMillis() + 4000;
        while (System.currentTimeMillis() < rtDeadline) {
            final boolean[] rtReady = {false};
            onEDT(new Runnable() { public void run() {
                rtReady[0] = mgr.shownInvoker() == btn[0] && panel.isShowing()
                        && sharedPopup.getContent().isVisible();
            }});
            if (rtReady[0]) break;
            try { Thread.sleep(50); } catch (InterruptedException ignore) {}
        }
        onEDT(new Runnable() { public void run() {
            assert mgr.shownInvoker() == btn[0] : "悬停 500ms 后应弹出, shownInvoker=" + mgr.shownInvoker();
            assert panel.isShowing() && panel.getWidth() > 0
                    : "弹出内容面板应已显示并可测量 panel.isShowing=" + panel.isShowing()
                      + " w=" + panel.getWidth() + " panel.isVisible=" + panel.isVisible()
                      + " content.isVisible=" + sharedPopup.getContent().isVisible()
                      + " popup.isVisible=" + sharedPopup.isVisible()
                      + " popup.parent=" + sharedPopup.getParent();
            assert "保存文档".equals(panel.currentTitle()) : "面板标题内容应与注册一致";
            assert panel.currentParagraphs().length == 3
                    : "\\n 应拆成 3 段, got " + panel.currentParagraphs().length;
            // 段落内容一致（demo 迁移：组件原只断段数）
            assert "将所有未保存的更改写入磁盘。".equals(panel.currentParagraphs()[0])
                    : "面板段落内容应与注册一致";
            boolean found = false;
            JLayeredPane lp = jf[0].getLayeredPane();
            for (int i = 0; i < lp.getComponentCount(); i++) {
                if (lp.getComponent(i) == sharedPopup) { found = true; break; }
            }
            assert found : "弹层应挂载到宿主窗口的 layeredPane";
            // 离开消失
            btn[0].dispatchEvent(mouseEvent(btn[0], MouseEvent.MOUSE_EXITED));
            assert mgr.shownInvoker() == null : "离开后 shownInvoker 应清空";
        }});
        AwaitUtil.edtAwait(() -> sharedPopup.getParent() == null, 3000, "rich tooltip detached after fade-out");
        onEDT(new Runnable() { public void run() {
            // hideWithAnimation 完成后弹层脱离宿主层级（不翻转 visible 标志）
            assert sharedPopup.getParent() == null : "淡出动画结束后弹层应脱离宿主层级";
        }});

        // 4) 延迟窗口内离开：不弹出
        onEDT(new Runnable() { public void run() {
            btn[0].dispatchEvent(mouseEvent(btn[0], MouseEvent.MOUSE_ENTERED));
            btn[0].dispatchEvent(mouseEvent(btn[0], MouseEvent.MOUSE_EXITED));
        }});
        try { Thread.sleep(700); } catch (InterruptedException ignore) {}
        onEDT(new Runnable() { public void run() {
            assert mgr.shownInvoker() == null : "500ms 延迟内离开不应弹出";
        }});

        // 5) 注销：计数归零、再悬停不弹出
        onEDT(new Runnable() { public void run() {
            mgr.unregister(btn[0]);
            btn[0].dispatchEvent(mouseEvent(btn[0], MouseEvent.MOUSE_ENTERED));
        }});
        assert mgr.registeredCount() == 0 : "unregister 后应为 0, got " + mgr.registeredCount();
        try { Thread.sleep(700); } catch (InterruptedException ignore) {}
        onEDT(new Runnable() { public void run() {
            assert mgr.shownInvoker() == null : "注销后悬停不应弹出";
        }});

        // 6) WeakHashMap 泄漏防护：组件失去强引用后注册表随之清理
        final Object[] holder = {new JLabel("ghost")};
        onEDT(new Runnable() { public void run() {
            mgr.register((java.awt.Component) holder[0],
                    new AstRichTooltip("T", "D"));
        }});
        assert mgr.registeredCount() == 1 : "临时注册后应为 1";
        holder[0] = null; // 释放唯一强引用
        System.gc();
        try { Thread.sleep(200); } catch (InterruptedException ignore) {}
        assert mgr.registeredCount() == 0
                : "WeakHashMap 应随组件回收自动清理, got " + mgr.registeredCount();

        // 7) 手动 show/hide API
        onEDT(new Runnable() { public void run() {
            AstRichTooltip.show(btn[0], "手动标题", "手动描述");
        }});
        // 等开启动画（200ms 快照合成）结束后再断言内容面板可见
        AwaitUtil.edtAwait(() -> panel.isShowing() && panel.getWidth() > 0, 3000, "manual-show panel visible and measurable");
        onEDT(new Runnable() { public void run() {
            assert panel.isShowing() && "手动标题".equals(panel.currentTitle())
                    : "手动 show 后内容面板应显示且标题正确";
            assert panel.currentParagraphs().length == 1 : "手动 show 段落数应为 1";
            // 段落内容一致（demo 迁移）
            assert "手动描述".equals(panel.currentParagraphs()[0]) : "手动 show 段落内容应一致";
            AstRichTooltip.hide();
        }});
        AwaitUtil.edtAwait(() -> sharedPopup.getParent() == null, 3000, "manual-hide popup detached");
        onEDT(new Runnable() { public void run() {
            assert sharedPopup.getParent() == null : "手动 hide 后弹层应脱离宿主层级";
        }});

        // 8) 面板渲染 + 对比度（paint 内已有 assertContrast，这里补充离屏渲染不抛异常）
        onEDT(new Runnable() { public void run() {
            AstRichTooltip multi = new AstRichTooltip("渲染", "第一段\n第二段");
            panel.setContent(multi.getTitle(), multi.getParagraphs());
            panel.setSize(panel.getPreferredSize());
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    Math.max(1, panel.getWidth()), Math.max(1, panel.getHeight()),
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { panel.paint(gg); } finally { gg.dispose(); }
        }});

        // 收尾：强制收起共享弹层（停掉 openAnim/closeAnim），否则 Swing Timer
        // 会让非 daemon 线程存活，批量自检 JVM 无法退出（AstTooltip 同款收尾）。
        onEDT(new Runnable() { public void run() {
            mgr.unregister(btn[0]);
            sharedPopup.setVisible(false);
            assert sharedPopup.getParent() == null : "共享弹层自检后必须脱离层级";
            jf[0].dispose();
        }});
        System.out.println("AstRichTooltip self-check OK");
    }

    /**
     * 入口方法：运行 selfCheck 自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) { selfCheck(); }
}
