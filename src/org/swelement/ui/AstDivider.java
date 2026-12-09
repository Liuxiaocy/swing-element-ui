package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;

/**
 * 分割线组件 — Element UI Divider 的 Java 实现。
 * 支持水平/垂直方向、带文字（左/中/右对齐）、虚线模式。
 *
 * 用法：
 *   AstDivider h = new AstDivider(AstDivider.HORIZONTAL, "标题", AstDivider.ALIGN_LEFT);
 *   AstDivider v = new AstDivider(AstDivider.VERTICAL);
 *   v.setDashed(true);
 *
 * 设计：水平方向画一条 BORDER_BASE 细线，文字打断线并带左右内边距；
 * 垂直方向占满高度画竖线。文字色 TEXT_REGULAR，线色 BORDER_BASE，
 * 对比度由 assertContrast 校验（仅水平带文字模式）。
 */
public class AstDivider extends AstDisplayComponent {
    /**
     * 分割线方向（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致——注意本类
     * 值序 {@code HORIZONTAL=0 / VERTICAL=1}，与 AstContainer.Direction 相反
     * （各按本文件旧值定义，不跨组件对齐）；旧 int 调用经 deprecated 构造通道继续
     * 可用；一致性由 selfCheck 逐值断言守护（int 常量须保持字面值：绘制分支与
     * switch-case 依赖编译期常量，不能取 ordinal()）。
     */
    public enum Direction { HORIZONTAL, VERTICAL }

    /**
     * 文字对齐方式（M3-12 常量体系统一）：枚举序数与旧 ALIGN_* 常量严格一致
     * （{@code Alignment.LEFT.ordinal() == ALIGN_LEFT == 0}）。
     */
    public enum Alignment { LEFT, CENTER, RIGHT }

    /** 水平方向常量。@deprecated 用 {@link Direction#HORIZONTAL}。 */
    @Deprecated
    public static final int HORIZONTAL = 0;
    /** 垂直方向常量。@deprecated 用 {@link Direction#VERTICAL}。 */
    @Deprecated
    public static final int VERTICAL = 1;
    /** 左对齐常量。@deprecated 用 {@link Alignment#LEFT}。 */
    @Deprecated
    public static final int ALIGN_LEFT = 0;
    /** 居中对齐常量。@deprecated 用 {@link Alignment#CENTER}。 */
    @Deprecated
    public static final int ALIGN_CENTER = 1;
    /** 右对齐常量。@deprecated 用 {@link Alignment#RIGHT}。 */
    @Deprecated
    public static final int ALIGN_RIGHT = 2;

    /** 分割线方向（HORIZONTAL 或 VERTICAL）。 */
    private final int direction;
    /** 分割线上的文字（仅水平方向有效）。 */
    private String text;
    /** 文字对齐方式（ALIGN_LEFT / ALIGN_CENTER / ALIGN_RIGHT）。 */
    private int align;
    /** 是否使用虚线模式。 */
    private boolean dashed;
    /** 线条颜色。 */
    private Color lineColor;
    /** 文字颜色。 */
    private Color textColor;

    /**
     * 创建水平或垂直方向的分割线（推荐入口），无文字，居中对齐。
     *
     * @param direction 方向枚举（null 按 {@link Direction#HORIZONTAL} 处理）
     */
    public AstDivider(Direction direction) { this(direction, null, Alignment.CENTER); }

    /**
     * 创建带文字的水平分割线（推荐入口），居中对齐。
     *
     * @param direction 方向枚举
     * @param text      分割线上的文字
     */
    public AstDivider(Direction direction, String text) { this(direction, text, Alignment.CENTER); }

    /**
     * 创建指定方向、文字和对齐方式的分割线（推荐入口：类型安全的枚举通道）。
     *
     * @param direction 方向枚举（null 按 {@link Direction#HORIZONTAL} 处理）
     * @param text      分割线上的文字（可为 null，表示纯线条无文字）
     * @param align     对齐枚举（null 按 {@link Alignment#CENTER} 处理）
     */
    public AstDivider(Direction direction, String text, Alignment align) {
        this(direction == null ? Direction.HORIZONTAL.ordinal() : direction.ordinal(),
                text,
                align == null ? Alignment.CENTER.ordinal() : align.ordinal());
    }

    /**
     * 创建水平或垂直方向的分割线，无文字，居中对齐。
     *
     * @param direction 方向，仅接受 {@link #HORIZONTAL} 或 {@link #VERTICAL}
     * @deprecated 用 {@link #AstDivider(Direction)}（M3-12 常量枚举统一；
     *             int 值 = Direction/Alignment 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstDivider(int direction) { this(direction, null, ALIGN_CENTER); }

    /**
     * 创建带文字的水平分割线，居中对齐。
     *
     * @param direction 方向
     * @param text      分割线上的文字
     * @deprecated 用 {@link #AstDivider(Direction, String)}（M3-12 常量枚举统一；
     *             int 值 = Direction/Alignment 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstDivider(int direction, String text) { this(direction, text, ALIGN_CENTER); }

    /**
     * 创建指定方向、文字和对齐方式的分割线。
     *
     * @param direction 方向，仅接受 {@link #HORIZONTAL} 或 {@link #VERTICAL}
     * @param text      分割线上的文字（可为 null，表示纯线条无文字）
     * @param align     对齐方式，接受 {@link #ALIGN_LEFT}、{@link #ALIGN_CENTER} 或 {@link #ALIGN_RIGHT}
     * @throws IllegalArgumentException 当 direction 或 align 不合法时
     * @deprecated 用 {@link #AstDivider(Direction, String, Alignment)}（M3-12 常量枚举统一；
     *             int 值 = Direction/Alignment 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstDivider(int direction, String text, int align) {
        if (direction != HORIZONTAL && direction != VERTICAL)
            throw failConstruction("direction must be HORIZONTAL or VERTICAL");
        if (align != ALIGN_LEFT && align != ALIGN_CENTER && align != ALIGN_RIGHT)
            throw failConstruction("align must be ALIGN_LEFT/CENTER/RIGHT");
        this.direction = direction;
        this.text = text;
        this.align = align;
    }

    /** 初始化组件，从主题中加载线条颜色和文字颜色。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        lineColor = theme().getBorderBase();
        textColor = theme().getTextRegular();
    }

    /**
     * 设置分割线上的文字，设置后自动重绘。
     *
     * @param t 文字内容（可为 null，表示纯线条无文字）
     */
    public void setText(String t) { this.text = t; repaint(); }

    /**
     * 设置文字对齐方式（推荐入口：类型安全的对齐枚举）。
     *
     * @param a 对齐枚举（null 按 {@link Alignment#CENTER} 处理）
     */
    public void setAlign(Alignment a) {
        setAlign(a == null ? Alignment.CENTER.ordinal() : a.ordinal());
    }

    /**
     * 设置文字对齐方式。
     *
     * @param a 对齐方式，接受 {@link #ALIGN_LEFT}、{@link #ALIGN_CENTER} 或 {@link #ALIGN_RIGHT}
     * @throws IllegalArgumentException 当 a 不合法时
     * @deprecated 用 {@link #setAlign(Alignment)}（M3-12 常量枚举统一；
     *             int 值 = Alignment 序数，两通道行为逐位一致）
     */
    @Deprecated
    public void setAlign(int a) {
        if (a != ALIGN_LEFT && a != ALIGN_CENTER && a != ALIGN_RIGHT)
            throw new IllegalArgumentException("align must be ALIGN_LEFT/CENTER/RIGHT");
        this.align = a; repaint();
    }

    /**
     * 设置是否使用虚线模式。
     *
     * @param d true 为虚线，false 为实线
     */
    public void setDashed(boolean d) { this.dashed = d; repaint(); }

    /**
     * 设置线条颜色。
     *
     * @param c 线条颜色，不能为 null
     * @throws IllegalArgumentException 当 c 为 null 时
     */
    public void setLineColor(Color c) {
        if (c == null) throw new IllegalArgumentException("lineColor must not be null");
        this.lineColor = c; repaint();
    }

    /**
     * 设置文字颜色。
     *
     * @param c 文字颜色，不能为 null
     * @throws IllegalArgumentException 当 c 为 null 时
     */
    public void setTextColor(Color c) {
        if (c == null) throw new IllegalArgumentException("textColor must not be null");
        this.textColor = c; repaint();
    }

    /**
     * 计算组件首选尺寸。水平方向无文字时高 1px，有文字时高 24px；垂直方向宽 1px。
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        if (direction == HORIZONTAL) {
            int h = (text == null || text.isEmpty()) ? 1 : 24;
            return new Dimension(100, h);
        } else {
            int w = 1;
            return new Dimension(w, 100);
        }
    }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 带文字分隔线文字字体：fontSmall 14（评审批 D 排版项：原 fontBase 16，EP 惯例 14）。
     * 包私有供 selfCheck 断言。
     */
    Font textFont() { return theme().getFontSmall(); }

    /** 绘制分割线。水平方向：无文字画横线，有文字时文字打断线并按对齐方式排列；垂直方向画竖线。 */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        g2.setColor(lineColor);
        if (direction == HORIZONTAL) {
            if (text == null || text.isEmpty()) {
                drawLine(g2, 0, h / 2, w, h / 2);
            } else {
                g2.setFont(textFont());
                FontMetrics fm = g2.getFontMetrics();
                String clipped = clipText(g2, text, w - 32);
                int tw = fm.stringWidth(clipped);
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                // 文字挖底：显式背景优先，否则主题 fillBlank（light #FFFFFF 零变化；
                // dark 下不再白底挖空），避免线条穿过文字
                Color knockout = getBackground() != null ? getBackground() : theme().getFillBlank();
                g2.setColor(knockout);
                int padX = 20;
                int textX;
                if (align == ALIGN_LEFT) {
                    textX = padX;
                    g2.setColor(knockout); g2.fillRect(textX - 4, 0, tw + 8, h);
                    g2.setColor(lineColor); drawLine(g2, textX + tw + 4, h / 2, w, h / 2);
                } else if (align == ALIGN_RIGHT) {
                    textX = w - padX - tw;
                    g2.setColor(knockout); g2.fillRect(textX - 4, 0, tw + 8, h);
                    g2.setColor(lineColor); drawLine(g2, 0, h / 2, textX - 4, h / 2);
                } else {
                    textX = (w - tw) / 2;
                    g2.setColor(knockout); g2.fillRect(textX - 4, 0, tw + 8, h);
                    g2.setColor(lineColor);
                    drawLine(g2, 0, h / 2, textX - 4, h / 2);
                    drawLine(g2, textX + tw + 4, h / 2, w, h / 2);
                }
                // 文字
                assertContrast(textColor, knockout, "AstDivider text");
                g2.setColor(textColor);
                g2.drawString(clipped, textX, ty);
            }
        } else {
            // VERTICAL
            drawLine(g2, w / 2, 0, w / 2, h);
        }
        g2.dispose();
    }

    /**
     * 绘制线段，根据 dashed 属性决定使用虚线或实线。
     *
     * @param g2  图形上下文
     * @param x1  起点 x
     * @param y1  起点 y
     * @param x2  终点 x
     * @param y2  终点 y
     */
    private void drawLine(Graphics2D g2, int x1, int y1, int x2, int y2) {
        if (dashed) {
            Stroke old = g2.getStroke();
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
            g2.drawLine(x1, y1, x2, y2);
            g2.setStroke(old);
        } else {
            g2.drawLine(x1, y1, x2, y2);
        }
    }

    /**
     * 将文字裁剪到指定宽度，超出部分以省略号（…）替代。
     *
     * @param g2    图形上下文（用于获取 FontMetrics）
     * @param text  原始文字
     * @param maxW  最大宽度（像素）
     * @return 裁剪后的文字
     */
    private static String clipText(Graphics2D g2, String text, int maxW) {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return ell;
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    // --- Self-check ---
    /**
     * 断言自检：非法方向/对齐枚举与 null 线色的 IAE、水平/垂直与带文案模式的渲染
     * 像素。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量，绘制分支依赖编译期常量，漂移在此拦截）
        assert Direction.values().length == 2 && Direction.HORIZONTAL.ordinal() == HORIZONTAL
                && Direction.VERTICAL.ordinal() == VERTICAL
                : "Direction 枚举序数须与旧 int 常量一致（本类 HORIZONTAL=0/VERTICAL=1，勿与 AstContainer 跨组件对齐）";
        assert Alignment.values().length == 3 && Alignment.LEFT.ordinal() == ALIGN_LEFT
                && Alignment.CENTER.ordinal() == ALIGN_CENTER
                && Alignment.RIGHT.ordinal() == ALIGN_RIGHT : "Alignment 枚举序数须与旧 int 常量一致";
        boolean threw = false;
        try { new AstDivider(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bad direction"; threw = false;
        try { new AstDivider(HORIZONTAL, "x", 9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bad align"; threw = false;
        try { new AstDivider(HORIZONTAL).setLineColor(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null lineColor"; threw = false;
        try { new AstDivider(HORIZONTAL).setTextColor(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null textColor"; threw = false;
        try { new AstDivider(HORIZONTAL).setAlign(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bad setAlign";

        // 排版（评审批 D）：带文字分隔线文字统一 fontSmall 14
        assert textFont().equals(theme().getFontSmall()) : "分隔线文字应为 fontSmall 14";

        // Paint tests on EDT
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDivider h0 = new AstDivider(HORIZONTAL);
            h0.setBounds(0, 0, 200, 1);
            paintTo(h0, 200, 1);
            AstDivider h1 = new AstDivider(HORIZONTAL, "标题文字", ALIGN_CENTER);
            h1.setBounds(0, 0, 200, 24);
            paintTo(h1, 200, 24);
            AstDivider h2 = new AstDivider(HORIZONTAL, "左对齐", ALIGN_LEFT);
            h2.setBounds(0, 0, 200, 24); paintTo(h2, 200, 24);
            AstDivider h3 = new AstDivider(HORIZONTAL, "右对齐", ALIGN_RIGHT);
            h3.setBounds(0, 0, 200, 24); paintTo(h3, 200, 24);
            AstDivider h4 = new AstDivider(HORIZONTAL, "很长很长的标题文字内容测试省略号功能");
            h4.setBounds(0, 0, 100, 24); paintTo(h4, 100, 24);
            h4.setDashed(true); paintTo(h4, 100, 24);
            AstDivider v0 = new AstDivider(VERTICAL);
            v0.setBounds(0, 0, 1, 200); paintTo(v0, 1, 200);
            v0.setDashed(true); paintTo(v0, 1, 200);
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- dark 白底回归：文字挖底 token 化后，深色主题下挖底应为 fillBlank ----
        // （挖底曾硬编码 Color.WHITE，dark 下白底挖空带；离屏绘制统计 fillBlank 像素验证 → finally 恢复主题）
        String savedDivTheme = theme().getName();
        final Throwable[] divDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    AstDivider dh = new AstDivider(HORIZONTAL, "标题文字", ALIGN_CENTER);
                    dh.setBounds(0, 0, 200, 24);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            200, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dh.paint(dgg); } finally { dgg.dispose(); }
                    // 挖底带（约 (tw+8)*24）应大面积为 fillBlank（画在白画布上可精确区分）
                    int fbCount = 0;
                    for (int y = 0; y < dimg.getHeight(); y++)
                        for (int x = 0; x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (((p >>> 24) & 0xFF) > 200 && dS <= 6) fbCount++;
                        }
                    assert fbCount > 300 : dark + " 文字挖底应为 fillBlank, fbCount=" + fbCount;
                }
            } catch (Throwable t) { divDarkErr[0] = t; }
        }}); } catch (Throwable t) { divDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedDivTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedDivTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (divDarkErr[0] != null) throw new RuntimeException(divDarkErr[0]);
        assert savedDivTheme.equals(theme().getName()) : "Divider dark 分支后主题现场应恢复";

        System.out.println("AstDivider self-check OK");
    }

    /**
     * 自检辅助：将组件绘制到离屏 BufferedImage，用于校验绘制逻辑。
     *
     * @param c 待绘制的组件
     * @param w 图像宽度
     * @param h 图像高度
     */
    private static void paintTo(JComponent c, int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        gg.setColor(Color.WHITE); gg.fillRect(0, 0, w, h);
        try { c.paint(gg); } finally { gg.dispose(); }
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstDivider(HORIZONTAL).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：分隔条。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.SEPARATOR;
    }
}
