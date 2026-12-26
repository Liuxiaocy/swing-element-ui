package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;

/**
 * 页面容器组件 — 提供标准的页头、侧边栏、主内容区、页脚布局。
 * 支持水平（侧边栏在左/右）和垂直（侧边栏在上）两种布局方向。
 *
 * 用法：
 *   AstContainer c = new AstContainer(AstContainer.HORIZONTAL);
 *   c.setHeader(myHeader);
 *   c.setAside(mySidebar);
 *   c.setMain(myContent);
 *   c.setFooter(myFooter);
 *
 * 设计要点：
 *  - 页头/页脚高度、侧边栏宽度有默认值（64/220/48），并可经
 *    setHeaderHeight/setAsideWidth/setFooterHeight 在下限约束内调整
 *  - 各区域自动设置边框和背景色，与主题保持一致
 *  - 使用 BorderLayout 组合各区域，主内容区自动填充剩余空间
 */
public class AstContainer extends AstContainerComponent {
    /**
     * 布局方向（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code Direction.VERTICAL.ordinal() == VERTICAL == 0}），旧 int 调用经
     * {@link #AstContainer(int)} deprecated 通道继续可用；一致性由 selfCheck 逐值断言守护
     * （int 常量须保持字面值：switch-case 依赖编译期常量，不能取 ordinal()）。
     */
    public enum Direction { VERTICAL, HORIZONTAL }

    /** 垂直布局方向（侧边栏在上方）。@deprecated 用 {@link Direction#VERTICAL}。 */
    @Deprecated
    public static final int VERTICAL = 0;
    /**
     * 水平布局方向（侧边栏在左侧）。
     * @deprecated 用 {@link Direction#HORIZONTAL}。
     */
    @Deprecated
    public static final int HORIZONTAL = 1;
    /** 页头默认高度（像素），下限 {@value #MIN_HEADER_H}，可经 {@link #setHeaderHeight(int)} 调整。 */
    public static final int HEADER_H = 64;
    /** 侧边栏默认宽度（像素），下限 {@value #MIN_ASIDE_W}，可经 {@link #setAsideWidth(int)} 调整。 */
    public static final int ASIDE_W = 220;
    /** 页脚默认高度（像素），下限 {@value #MIN_FOOTER_H}，可经 {@link #setFooterHeight(int)} 调整。 */
    public static final int FOOTER_H = 48;
    /** 页头高度下限（像素）。 */
    public static final int MIN_HEADER_H = 40;
    /** 侧边栏宽度下限（像素）。 */
    public static final int MIN_ASIDE_W = 160;
    /** 页脚高度下限（像素）。 */
    public static final int MIN_FOOTER_H = 32;

    /** 当前页头高度（默认 {@link #HEADER_H}）。 */
    private int headerHeight = HEADER_H;
    /** 当前侧边栏宽度（默认 {@link #ASIDE_W}）。 */
    private int asideWidth = ASIDE_W;
    /** 当前页脚高度（默认 {@link #FOOTER_H}）。 */
    private int footerHeight = FOOTER_H;
    /** 侧边栏折叠态（W15-T3）：true 时侧边栏槽隐藏（宽/高归零，内容区扩展占满）。 */
    private boolean asideCollapsed;

    private final int direction;
    private JComponent header, aside, mainComp, footer;
    private final JPanel north, south, west, center;
    private final JPanel centerStack;

    /**
     * 构造页面容器（推荐入口：类型安全的方向枚举）。
     *
     * @param direction 布局方向枚举（null 按 {@link Direction#HORIZONTAL} 处理）
     */
    public AstContainer(Direction direction) {
        this(direction == null ? Direction.HORIZONTAL.ordinal() : direction.ordinal());
    }

    /**
     * 构造页面容器。
     *
     * @param direction 布局方向，{@link #VERTICAL} 或 {@link #HORIZONTAL}
     * @deprecated 用 {@link #AstContainer(Direction)}（M3-12 常量枚举统一；
     *             int 值 = Direction 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstContainer(int direction) {
        this.direction = direction;
        setBackground(theme().getFillBlank());
        north = new JPanel(new BorderLayout()); north.setOpaque(false);
        south = new JPanel(new BorderLayout()); south.setOpaque(false);
        west  = new JPanel(new BorderLayout()); west.setOpaque(false);
        center = new JPanel(new BorderLayout()); center.setOpaque(false);
        centerStack = new JPanel(new BorderLayout()); centerStack.setOpaque(false);
        super.setLayout(new BorderLayout());
        super.add(north, BorderLayout.NORTH);
        super.add(south, BorderLayout.SOUTH);
        super.add(centerStack, BorderLayout.CENTER);
        if (direction == HORIZONTAL) {
            centerStack.add(west,   BorderLayout.WEST);
            centerStack.add(center, BorderLayout.CENTER);
        } else {
            centerStack.add(west,   BorderLayout.NORTH);
            centerStack.add(center, BorderLayout.CENTER);
        }
    }

    /**
     * 设置页头高度（默认 {@link #HEADER_H}）。已设置页头时立即生效。
     *
     * @param h 页头高度（像素），不能小于 {@link #MIN_HEADER_H}
     * @throws IllegalArgumentException 如果 h 小于 {@link #MIN_HEADER_H}
     */
    public void setHeaderHeight(int h) {
        if (h < MIN_HEADER_H) throw new IllegalArgumentException("headerHeight must be >= " + MIN_HEADER_H + ": " + h);
        headerHeight = h;
        if (header != null) {
            header.setPreferredSize(new Dimension(header.getPreferredSize().width, headerHeight));
            revalidate();
        }
    }

    /**
     * 设置侧边栏宽度（默认 {@link #ASIDE_W}，水平模式）。已设置侧边栏时立即生效。
     *
     * @param w 侧边栏宽度（像素），不能小于 {@link #MIN_ASIDE_W}
     * @throws IllegalArgumentException 如果 w 小于 {@link #MIN_ASIDE_W}
     */
    public void setAsideWidth(int w) {
        if (w < MIN_ASIDE_W) throw new IllegalArgumentException("asideWidth must be >= " + MIN_ASIDE_W + ": " + w);
        asideWidth = w;
        if (aside != null && direction == HORIZONTAL) {
            aside.setPreferredSize(new Dimension(asideWidth, aside.getPreferredSize().height));
            revalidate();
        }
    }

    /**
     * 设置页脚高度（默认 {@link #FOOTER_H}）。已设置页脚时立即生效。
     *
     * @param h 页脚高度（像素），不能小于 {@link #MIN_FOOTER_H}
     * @throws IllegalArgumentException 如果 h 小于 {@link #MIN_FOOTER_H}
     */
    public void setFooterHeight(int h) {
        if (h < MIN_FOOTER_H) throw new IllegalArgumentException("footerHeight must be >= " + MIN_FOOTER_H + ": " + h);
        footerHeight = h;
        if (footer != null) {
            footer.setPreferredSize(new Dimension(footer.getPreferredSize().width, footerHeight));
            revalidate();
        }
    }

    /**
     * 设置页头组件。会自动设置高度、边框和背景色。
     *
     * @param h 页头组件，不能为 null
     * @throws IllegalArgumentException 如果 h 为 null
     */
    public void setHeader(JComponent h) {
        if (h == null) throw new IllegalArgumentException("header must not be null");
        if (header != null) north.remove(header);
        header = h;
        h.setBorder(new MatteBorder(0, 0, 1, 0, theme().getBorderBase()));
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, headerHeight));
        if (h.getBackground() == null || theme().getFillBlank().equals(h.getBackground()) || Color.WHITE.equals(h.getBackground())) {
            h.setBackground(theme().getFillBase());
        }
        if (h.isOpaque() == false) h.setOpaque(true);
        north.add(h, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 设置侧边栏组件。会自动设置宽度/高度、边框和背景色。
     * 水平模式下宽度为当前 asideWidth（默认 {@link #ASIDE_W}，可经 {@link #setAsideWidth(int)} 调整），
     * 垂直模式下高度为 40px。若当前处于折叠态（{@link #setAsideCollapsed(true)} 先于
     * 本调用），侧边栏槽保持隐藏。
     *
     * @param a 侧边栏组件，不能为 null
     * @throws IllegalArgumentException 如果 a 为 null
     */
    public void setAside(JComponent a) {
        if (a == null) throw new IllegalArgumentException("aside must not be null");
        if (aside != null) west.remove(aside);
        aside = a;
        if (direction == HORIZONTAL) {
            a.setPreferredSize(new Dimension(asideWidth, Math.max(a.getPreferredSize().height, 400)));
            a.setBorder(new MatteBorder(0, 0, 0, 1, theme().getBorderBase()));
        } else {
            a.setPreferredSize(new Dimension(Math.max(a.getPreferredSize().width, 400), 40));
            a.setBorder(new MatteBorder(0, 0, 1, 0, theme().getBorderBase()));
        }
        if (a.isOpaque() == false) a.setOpaque(true);
        if (a.getBackground() == null || theme().getFillBlank().equals(a.getBackground()) || Color.WHITE.equals(a.getBackground())) {
            a.setBackground(theme().getFillBase());
        }
        west.add(a, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 折叠/展开侧边栏（W15-T3）：折叠即隐藏侧边栏槽（水平 WEST / 垂直 NORTH 收起，
     * 内容区扩展占满）；展开恢复 {@link #setAsideWidth(int)} 定宽。同值调用无操作；
     * 折叠状态先于 {@link #setAside} 落位同样生效（挂载后保持隐藏）。
     *
     * @param collapsed true 折叠，false 展开
     */
    public void setAsideCollapsed(boolean collapsed) {
        if (this.asideCollapsed == collapsed) return;
        this.asideCollapsed = collapsed;
        west.setVisible(!collapsed);
        revalidate();
        repaint();
    }

    /** @return 侧边栏是否处于折叠态（默认 false，W15-T3） */
    public boolean isAsideCollapsed() { return asideCollapsed; }

    /**
     * 设置主内容区组件。会自动设置内边距：四边统一 {@code getSpaceElement()}=16
     * （评审批 D 间距项：原上下 16/左右 20 混用，与 AstCard 统一 16 的决策矛盾）。
     *
     * @param m 主内容组件，不能为 null
     * @throws IllegalArgumentException 如果 m 为 null
     */
    public void setMain(JComponent m) {
        if (m == null) throw new IllegalArgumentException("main must not be null");
        if (mainComp != null) center.remove(mainComp);
        mainComp = m;
        int pad = theme().getSpaceElement();
        m.setBorder(new EmptyBorder(pad, pad, pad, pad));
        center.add(m, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 设置页脚组件。会自动设置高度、边框和背景色。
     *
     * @param f 页脚组件，不能为 null
     * @throws IllegalArgumentException 如果 f 为 null
     */
    public void setFooter(JComponent f) {
        if (f == null) throw new IllegalArgumentException("footer must not be null");
        if (footer != null) south.remove(footer);
        footer = f;
        f.setPreferredSize(new Dimension(f.getPreferredSize().width, footerHeight));
        if (f.isOpaque() == false) f.setOpaque(true);
        if (f.getBackground() == null || theme().getFillBlank().equals(f.getBackground()) || Color.WHITE.equals(f.getBackground())) {
            f.setBackground(theme().getFillBase());
        }
        f.setBorder(new MatteBorder(1, 0, 0, 0, theme().getBorderBase()));
        south.add(f, BorderLayout.CENTER);
        revalidate();
    }

    /**
     * 获取当前布局方向。
     *
     * @return {@link #VERTICAL} 或 {@link #HORIZONTAL}
     */
    public int getDirection() { return direction; }

    /**
     * 自检方法：验证容器的布局方向、各区域尺寸、组件层级关系等功能。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量，漂移在此拦截）
        assert Direction.values().length == 2 && Direction.VERTICAL.ordinal() == VERTICAL
                && Direction.HORIZONTAL.ordinal() == HORIZONTAL
                : "Direction 枚举序数须与旧 int 常量一致（VERTICAL=0/HORIZONTAL=1）";
        final AstContainer c = this;
        // 默认值钉住：未经任何 setter 前，三尺寸字段必须等于公开默认常量（布局 P3 T7）
        assert c.headerHeight == HEADER_H && c.asideWidth == ASIDE_W && c.footerHeight == FOOTER_H
                : "默认尺寸应钉在 HEADER_H/ASIDE_W/FOOTER_H=" + HEADER_H + "/" + ASIDE_W + "/" + FOOTER_H
                  + ", got " + c.headerHeight + "/" + c.asideWidth + "/" + c.footerHeight;
        // EDT 纪律（遗留清理 2026-09-23）：首块组件创建与四个区域 setter 一并包进 invokeAndWait
        // （对齐下方 c2/T10a 块与 VERTICAL 块口径）——setHeader 等会 add/remove + revalidate，
        // 属 Swing 状态变更，必须在 EDT 上执行；仅字段读取/局部快照的断言留在 EDT 外。
        final JPanel[] firstPanels = new JPanel[4];
        final boolean[] setupErr = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                firstPanels[0] = new JPanel(); firstPanels[0].setBackground(Color.white);
                firstPanels[1] = new JPanel(); firstPanels[1].setBackground(Color.white);
                firstPanels[2] = new JPanel(); firstPanels[2].setBackground(Color.white);
                firstPanels[3] = new JPanel(); firstPanels[3].setBackground(Color.white);
                c.setHeader(firstPanels[0]); c.setAside(firstPanels[1]);
                c.setMain(firstPanels[2]); c.setFooter(firstPanels[3]);
            }});
        } catch (Exception e) { setupErr[0] = true; }
        assert !setupErr[0] : "EDT invokeAndWait failed for first-block setters";
        final JPanel h = firstPanels[0];
        final JPanel a = firstPanels[1];
        final JPanel m = firstPanels[2];
        final JPanel f = firstPanels[3];
        final int[] dims = new int[4];
        final boolean[] err = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame();
                jf.setContentPane(c);
                jf.setSize(900, 600);
                jf.pack();
                dims[0] = h.getHeight();
                dims[1] = a.getWidth();
                dims[2] = f.getHeight();
                dims[3] = c.getComponentCount();
                jf.dispose();
            }});
        } catch (Exception e) { err[0] = true; }
        assert !err[0] : "EDT invokeAndWait failed";
        assert dims[0] == c.headerHeight : "header height, got "+dims[0]+" expected "+c.headerHeight;
        assert dims[1] == c.asideWidth : "aside width, got "+dims[1]+" expected "+c.asideWidth;
        assert dims[2] == c.footerHeight : "footer height, got "+dims[2]+" expected "+c.footerHeight;
        assert dims[3] == 3 : "top-level should have 3 regions (north/south/centerStack)";

        // 主内容区内边距四边统一 getSpaceElement()（评审批 D：间距 token 化，不再 16/20 混用）
        java.awt.Insets mi = m.getInsets();
        int pad = theme().getSpaceElement();
        assert mi.top == pad && mi.left == pad && mi.bottom == pad && mi.right == pad
                : "main 内边距应四边统一 " + pad + ", got " + mi;

        final boolean[] vertOk = {false};
        final int[] vertHeights = new int[2];
        final int[] vertHeaderH = {0};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstContainer cv = new AstContainer(VERTICAL);
                JPanel hv = new JPanel(); hv.setBackground(Color.white);
                JPanel av = new JPanel(); av.setBackground(Color.WHITE);
                JPanel mv = new JPanel(); mv.setBackground(Color.WHITE);
                JPanel fv = new JPanel(); fv.setBackground(Color.WHITE);
                cv.setHeader(hv); cv.setAside(av); cv.setMain(mv); cv.setFooter(fv);
                JFrame jfv = new JFrame();
                jfv.setContentPane(cv);
                jfv.setSize(900, 600);
                jfv.pack();
                vertHeights[0] = hv.getHeight();
                vertHeights[1] = av.getHeight();
                vertHeaderH[0] = cv.headerHeight;
                vertOk[0] = (cv.isAncestorOf(hv) && cv.isAncestorOf(av) && cv.isAncestorOf(mv) && cv.isAncestorOf(fv));
                jfv.dispose();
                assert cv.getDirection() == VERTICAL : "direction";
            }});
        } catch (Exception e) { err[0] = true; }
        assert !err[0] : "EDT invokeAndWait failed for VERTICAL";
        assert vertOk[0] : "VERTICAL: header+aside+main+footer must ALL be descendants of AstContainer (header was orphaned by overlap bug)";
        assert vertHeights[0] == vertHeaderH[0] : "VERTICAL header height, got "+vertHeights[0];
        assert vertHeights[1] >= 40 : "VERTICAL aside height >= 40, got "+vertHeights[1];

        // —— 尺寸可配：三 setter 正常值生效 + 边界值合法 + 越界 IAE（布局 T10a）——
        // EDT 纪律：本块组件创建与 setter 调用统一包进 invokeAndWait（对齐 VERTICAL 块口径）；
        // 仅读字段/局部快照的断言留在 EDT 外。首块 setter 已同步收进 EDT（遗留清理 2026-09-23）。
        final AstContainer[] c2h = new AstContainer[1];
        final int[] dims2 = new int[3];
        final boolean[] err2 = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstContainer c2 = new AstContainer(HORIZONTAL);
                JPanel h2 = new JPanel(); h2.setBackground(Color.white);
                JPanel a2 = new JPanel(); a2.setBackground(Color.white);
                JPanel m2 = new JPanel(); m2.setBackground(Color.white);
                JPanel f2 = new JPanel(); f2.setBackground(Color.white);
                c2.setHeader(h2); c2.setAside(a2); c2.setMain(m2); c2.setFooter(f2);
                // 正常值：已设置的区域立即生效（preferred 重应用）
                c2.setHeaderHeight(80); c2.setAsideWidth(300); c2.setFooterHeight(56);
                JFrame jf2 = new JFrame();
                try {
                    jf2.setContentPane(c2);
                    jf2.setSize(900, 600);
                    jf2.pack();
                    dims2[0] = h2.getHeight();
                    dims2[1] = a2.getWidth();
                    dims2[2] = f2.getHeight();
                } finally { jf2.dispose(); }
                c2h[0] = c2;
            }});
        } catch (Exception e) { err2[0] = true; }
        assert !err2[0] : "EDT invokeAndWait failed for configurable sizes";
        final AstContainer c2 = c2h[0];
        assert c2.headerHeight == 80 && c2.asideWidth == 300 && c2.footerHeight == 56
                : "setter 后字段值应为 80/300/56, got "
                  + c2.headerHeight + "/" + c2.asideWidth + "/" + c2.footerHeight;
        assert dims2[0] == 80 : "自定义页头高应为 80, got " + dims2[0];
        assert dims2[1] == 300 : "自定义侧栏宽应为 300, got " + dims2[1];
        assert dims2[2] == 56 : "自定义页脚高应为 56, got " + dims2[2];
        // 边界值（下限本身合法，不得抛 IAE）——已挂组件的 setter 会 revalidate，同样在 EDT 上执行
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                c2.setHeaderHeight(40); c2.setAsideWidth(160); c2.setFooterHeight(32);
            }});
        } catch (Exception e) { err2[0] = true; }
        assert !err2[0] : "EDT invokeAndWait failed for boundary setters";
        // 越界 IAE：低于下限一律拒绝（入参校验先于任何 Swing 状态变更，EDT 外断言安全）
        boolean threw = false;
        try { c2.setHeaderHeight(39); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setHeaderHeight(39) 应 IAE"; threw = false;
        try { c2.setAsideWidth(159); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setAsideWidth(159) 应 IAE"; threw = false;
        try { c2.setFooterHeight(31); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setFooterHeight(31) 应 IAE";

        // —— W15-T3：aside 折叠开关（setAsideCollapsed/isAsideCollapsed）——
        // 几何断言取「主区扩展 + 收起态可见性」（aside 收起后其 bounds 由父布局跳过而滞留
        // 旧值，Component.isVisible() 随父链翻转为收起态的确定性判据）；revalidate 异步，
        // 测试内手动重跑布局链（c3 → centerStack → [west] → center）验证几何同步
        // （AstCard.setShadow 自检同款先例「revalidate 异步，测试内手动重跑布局」）。
        final int[] asideW15 = {-1, -1, -1, -1};   // [折叠后主宽, 展开后主宽, 展开后 aside 宽, 先折叠后挂 aside 宽]
        final Throwable[] w15err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstContainer c3 = new AstContainer(HORIZONTAL);
                JPanel a3 = new JPanel(); a3.setBackground(Color.white);
                JPanel m3 = new JPanel(); m3.setBackground(Color.white);
                c3.setAside(a3); c3.setMain(m3);
                JFrame jf3 = new JFrame();
                try {
                    jf3.setContentPane(c3);
                    jf3.setSize(900, 600);
                    jf3.pack();   // pack 顺带 addNotify 建 peer（既有块同款）
                    assert !c3.isAsideCollapsed() : "默认不折叠";
                    assert a3.getWidth() == ASIDE_W : "前置：aside 可见宽应为 ASIDE_W, got " + a3.getWidth();
                    asideW15[1] = m3.getWidth();   // 展开态主区宽（基准）
                    c3.setAsideCollapsed(true);
                    c3.doLayout(); c3.centerStack.doLayout(); c3.center.doLayout();
                    assert c3.isAsideCollapsed() : "isAsideCollapsed 读回";
                    // 收起态判据：west 槽隐藏（BorderLayout 跳过不可见子项的区域分配——
                    // 内容区扩展占满，aside 随 0 宽隐藏槽整体收起；其自身 bounds 滞留旧值
                    // 无布局意义）
                    assert !c3.west.isVisible() : "折叠后侧边栏槽应隐藏";
                    asideW15[0] = m3.getWidth();   // 折叠后主区宽
                    c3.setAsideCollapsed(false);
                    c3.doLayout(); c3.centerStack.doLayout(); c3.west.doLayout(); c3.center.doLayout();
                    assert c3.west.isVisible() : "展开后侧边栏槽恢复可见";
                    asideW15[2] = a3.getWidth();
                } finally { jf3.dispose(); }
                // 先折叠后挂 aside（状态先于组件落位同样生效：aside 从未被布局 → 宽 0）
                AstContainer c4 = new AstContainer(HORIZONTAL);
                c4.setAsideCollapsed(true);
                JPanel a4 = new JPanel(); a4.setBackground(Color.white);
                JPanel m4 = new JPanel(); m4.setBackground(Color.white);
                c4.setAside(a4); c4.setMain(m4);
                JFrame jf4 = new JFrame();
                try {
                    jf4.setContentPane(c4);
                    jf4.setSize(900, 600);
                    jf4.pack();
                    assert c4.isAsideCollapsed() : "先折叠后挂 aside 状态保持";
                    assert !c4.west.isVisible() : "先折叠后挂 aside 应保持收起";
                    asideW15[3] = a4.getWidth();
                } finally { jf4.dispose(); }
            }});
        } catch (Throwable t) { w15err[0] = t; }
        if (w15err[0] != null) throw new RuntimeException("aside collapse EDT block failed", w15err[0]);
        assert asideW15[0] == asideW15[1] + ASIDE_W
                : "折叠后主区应扩展 ASIDE_W=" + ASIDE_W + ", " + asideW15[0] + " vs " + asideW15[1];
        assert asideW15[2] == ASIDE_W : "展开应恢复 aside 宽 ASIDE_W=" + ASIDE_W + ", got " + asideW15[2];
        assert asideW15[3] == 0 : "先折叠后挂 aside 宽应为 0, got " + asideW15[3];

        // ---- 对比度（AGENTS 规范：承载文字的每个面都须 ≥4.5:1）----
        // 容器自身给正文提供三种底面：主内容区 fillBlank、页头/侧栏/页脚 fillBase；
        // 正文墨取 token（textPrimary / textRegular），两两断言防换主题后出现浅字浅底。
        org.swelement.core.ElementTheme.assertContrast(
                theme().getTextPrimary(), theme().getFillBlank(), "AstContainer 正文 on 主内容区");
        org.swelement.core.ElementTheme.assertContrast(
                theme().getTextPrimary(), theme().getFillBase(), "AstContainer 正文 on 页头/侧栏");
        org.swelement.core.ElementTheme.assertContrast(
                theme().getTextRegular(), theme().getFillBase(), "AstContainer 说明文字 on 页头/侧栏");
        org.swelement.core.ElementTheme.assertContrast(
                theme().getTextRegular(), theme().getFillBlank(), "AstContainer 说明文字 on 主内容区");
        System.out.println("AstContainer self-check OK");
    }
    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstContainer(HORIZONTAL).selfCheck();
    }
}
