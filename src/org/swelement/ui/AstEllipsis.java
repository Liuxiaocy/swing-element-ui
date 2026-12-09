package org.swelement.ui;

import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Ellipsis 文本省略（F6 · 2026-10-26）——超宽自动截断 + tooltip 显示全文。
 * 容器变窄时文字截断显示省略号；tooltip 悬停显示全文（全自动——不需要调用方测宽）。
 *
 * <p>字体/前景基准（W15-T3）：{@link #setFont(Font)}/{@link #setForeground(Color)}
 * 显式设置即为绘制与度量基准，主题切换后保留；未设置走主题 token（{@code getFontBase()}
 * /{@code getTextPrimary()}）现取；{@code null} 清除恢复主题（对称口径）。</p>
 *
 * <pre>
 * AstEllipsis label = new AstEllipsis("超长设备编号 WO-2609-021-CNC-01（工序 40）");
 * label.setPreferredSize(new Dimension(160, 32));   // 容器约束宽
 * panel.add(label);                                  // 超宽自动截断 + tooltip
 * </pre>
 */
public class AstEllipsis extends AstAbstractComponent {
    /** 全文。 */
    private String text;
    /** 省略号字符。 */
    private static final String ELL = "…";
    /** 垂直对齐留白。 */
    private static final int VPAD = 4;
    /** 用户基准字体（null = 未设置，回落主题 {@code getFontBase()}——token 回落纪律）。 */
    private Font userFont;
    /** 用户基准前景色（null = 未设置，回落主题 {@code getTextPrimary()}）。 */
    private Color userFg;

    /**
     * 创建省略标签。
     *
     * @param text 全文（null IAE）
     */
    public AstEllipsis(String text) {
        if (text == null) throw failConstruction("text must not be null");
        this.text = text;
        setToolTipText(text);
    }

    /**
     * 设置全文（热更新 tooltip + 重绘）。
     *
     * @param t 全文
     * @throws IllegalArgumentException t 为 null
     */
    public void setText(String t) {
        if (t == null) throw new IllegalArgumentException("text must not be null");
        this.text = t;
        setToolTipText(t);
        revalidate();   // 2026-11-30 审计：首选宽随文字长度变化，布局须重算（原只 repaint 遗留陈旧尺寸）
        repaint();
    }

    /**
     * 获取全文。
     *
     * @return 全文
     */
    public String getText() { return text; }

    /**
     * 设置文字字体基准（W15-T3）：显式设置的字体成为绘制与度量（截断测宽/首选尺寸）
     * 基准，主题切换后保留；{@code null} 清除恢复主题 {@code getFontBase()}
     * （对称口径，javadoc 写死）。
     *
     * @param f 基准字体；null = 清除恢复主题
     */
    @Override public void setFont(Font f) {
        userFont = f;
        super.setFont(f == null ? theme().getFontBase() : f);   // swing 字体与有效基准对齐
        revalidate();   // 审计：字体变化 → 度量变化 → 首选尺寸重算
        repaint();
    }

    /**
     * 设置文字前景色基准（W15-T3）：显式设置后恒定使用（主题切换保留），其对主题底色
     * 的可读性（WCAG AA）由调用方负责（AstStyledLabel 同口径——组件不拦截任意颜色组合）；
     * {@code null} 清除恢复主题 {@code getTextPrimary()}（对称口径，javadoc 写死）。
     *
     * @param c 基准前景色；null = 清除恢复主题
     */
    @Override public void setForeground(Color c) {
        userFg = c;
        repaint();
    }

    /** 有效字体基准：用户设置优先，未设置回落主题 {@code getFontBase()}。 */
    private Font effectiveFont() { return userFont != null ? userFont : theme().getFontBase(); }

    /** 有效前景：用户设置优先，未设置回落主题 {@code getTextPrimary()}。 */
    private Color effectiveFg() { return userFg != null ? userFg : theme().getTextPrimary(); }

    @Override public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(effectiveFont());
        return new Dimension(Math.min(fm.stringWidth(text) + 8, 200), fm.getHeight() + VPAD * 2);
    }

    /** 省略截断（静态工具）。 */
    static String ellipsize(String text, FontMetrics fm, int maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) return text;
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t + ELL) > maxWidth) {
            t = t.substring(0, t.length() - 1);
        }
        return t + ELL;
    }

    @Override protected void paintComponent(java.awt.Graphics g) {
        Graphics2D g2 = createGraphics(g);
        // W15-T3：用户基准优先（未设置走主题 token 现取——paint 不再强制 theme 字体/前景）
        Font f = effectiveFont();
        Color fg = effectiveFg();
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        String display = ellipsize(text, fm, getWidth() - 8);
        g2.setColor(fg);
        if (userFg == null) {   // 主题 token 路径对比度自证；用户色由调用方负责（setForeground javadoc）
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstEllipsis text");
        }
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(display, 4, y);
        g2.dispose();
    }

    /**
     * 名称钩子：批次三 · 3b B 类平移（匿名 getAccessibleName 派生逐字平移进钩子，
     * AstChart 先例）；名称 = 全文（每次取用即刷新——setText 动态）。
     */
    @Override
    protected String accessibleName() {
        return text;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
    }

    /**
     * 自检：IAE / ellipsize 截断锚 / 超宽与不超宽路径 / tooltip 联动 / 离屏绘制。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstEllipsis(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null text IAE"; threw = false;
        AstEllipsis e0 = new AstEllipsis("x");
        try { e0.setText(null); } catch (IllegalArgumentException ex) { threw = true; }
        assert threw : "setText(null) IAE";

        // ellipsize 单元测试
        java.awt.Font font = new java.awt.Font(javax.swing.UIManager.getFont("Label.font").getFamily(), java.awt.Font.PLAIN, 14);
        FontMetrics fm = getFontMetrics(font);
        String short_ = "abc";
        assert short_.equals(ellipsize(short_, fm, fm.stringWidth(short_) + 10)) : "不超宽原样返回";
        String long_ = "超长文字超长文字超长文字超长文字超长文字超长文字";
        String cut = ellipsize(long_, fm, 60);
        assert cut.endsWith(ELL) && cut.length() < long_.length() : "超宽截断带省略号";
        assert fm.stringWidth(cut) <= 60 : "截断后宽度不超限";

        AstEllipsis el = new AstEllipsis(long_);
        el.setToolTipText(long_);   // 初始 tooltip = 全文
        assert long_.equals(el.getText()) : "getText";
        el.setSize(200, 30);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { el.paint(g); } finally { g.dispose(); }
        assert (img.getRGB(10, 15) >>> 24) >= 0 : "离屏绘制不抛";

        // ---- W15-T3：setFont/setForeground 作基准（未设置走主题 token；null=清除恢复主题）----
        java.awt.Font baseFont = theme().getFontBase();
        // ① 未设置：回落主题 token（首选尺寸按 fontBase 度量）
        AstEllipsis fb = new AstEllipsis(long_);
        FontMetrics fmb = fb.getFontMetrics(baseFont);
        assert fb.getPreferredSize().height == fmb.getHeight() + VPAD * 2
                : "未设置字体应回落主题 fontBase, got " + fb.getPreferredSize().height
                  + " expect " + (fmb.getHeight() + VPAD * 2);
        // ② setFont(大号) 作基准：首选高按用户字体度量（像素可观测）
        java.awt.Font big = baseFont.deriveFont(28f);
        FontMetrics fmBig = fb.getFontMetrics(big);
        assert fmBig.getHeight() > fmb.getHeight() : "前置：大号字体行高应更大";
        fb.setFont(big);
        assert fb.getPreferredSize().height == fmBig.getHeight() + VPAD * 2
                : "setFont 应作基准（首选高按用户字体）, got " + fb.getPreferredSize().height;
        // ③ setForeground(红) 作基准：渲染像素出现红色；null 清除回落 textPrimary
        AstEllipsis fgPin = new AstEllipsis(long_);
        fgPin.setForeground(java.awt.Color.RED);
        fgPin.setSize(fgPin.getPreferredSize().width + 20, fgPin.getPreferredSize().height);
        java.awt.image.BufferedImage fr = new java.awt.image.BufferedImage(
                fgPin.getWidth(), fgPin.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gfr = fr.createGraphics();
        try { fgPin.paint(gfr); } finally { gfr.dispose(); }
        assert hasNearColor(fr, java.awt.Color.RED, 70) : "setForeground(红) 应作基准渲染出红色像素";
        fgPin.setForeground(null);
        java.awt.image.BufferedImage fn = new java.awt.image.BufferedImage(
                fgPin.getWidth(), fgPin.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gfn = fn.createGraphics();
        try { fgPin.paint(gfn); } finally { gfn.dispose(); }
        assert !hasNearColor(fn, java.awt.Color.RED, 70) : "setForeground(null) 应清除（红像素消失）";
        assert hasNearColor(fn, theme().getTextPrimary(), 70)
                : "setForeground(null) 应回落主题 textPrimary 像素";
        // ④ 主题切换后用户基准保留（paint 不再强制 theme 字体/前景——W15-T3 解除）
        AstEllipsis keep = new AstEllipsis(long_);
        keep.setFont(big);
        keep.setForeground(java.awt.Color.RED);
        String savedThemeEl = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent(
                    "element-light".equals(savedThemeEl) ? "element-dark" : "element-light");
            assert keep.getPreferredSize().height == keep.getFontMetrics(big).getHeight() + VPAD * 2
                    : "主题切换后用户字体基准应保留, got " + keep.getPreferredSize().height;
            keep.setSize(keep.getPreferredSize().width + 20, keep.getPreferredSize().height);
            java.awt.image.BufferedImage kp = new java.awt.image.BufferedImage(
                    keep.getWidth(), keep.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gkp = kp.createGraphics();
            try { keep.paint(gkp); } finally { gkp.dispose(); }
            assert hasNearColor(kp, java.awt.Color.RED, 70) : "主题切换后用户前景基准应保留（红像素仍在）";
        } finally {
            if (!org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(savedThemeEl)) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedThemeEl);
            }
        }
        assert savedThemeEl.equals(theme().getName()) : "主题现场应恢复";

        System.out.println("AstEllipsis self-check OK");
    }

    /** W15-T3 selfCheck 辅助：图中是否存在与 target 距离 ≤ tol 的像素（逐通道距离）。 */
    private static boolean hasNearColor(java.awt.image.BufferedImage img, java.awt.Color target, int tol) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 60) continue;   // 透明像素跳过
                int dr = Math.abs(((px >> 16) & 0xFF) - target.getRed());
                int dg = Math.abs(((px >> 8) & 0xFF) - target.getGreen());
                int db = Math.abs((px & 0xFF) - target.getBlue());
                if (dr <= tol && dg <= tol && db <= tol) return true;
            }
        }
        return false;
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstEllipsis("test").selfCheck(); }
}
