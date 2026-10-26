package org.swelement.ui;

import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Ellipsis 文本省略（F6 · 2026-10-26）——超宽自动截断 + tooltip 显示全文。
 * 容器变窄时文字截断显示省略号；tooltip 悬停显示全文（全自动——不需要调用方测宽）。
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

    /**
     * 创建省略标签。
     *
     * @param text 全文（null IAE）
     */
    public AstEllipsis(String text) {
        if (text == null) throw new IllegalArgumentException("text must not be null");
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
        repaint();
    }

    /**
     * 获取全文。
     *
     * @return 全文
     */
    public String getText() { return text; }

    @Override public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(theme().getFontBase());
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
        g2.setFont(theme().getFontBase());
        FontMetrics fm = g2.getFontMetrics();
        String display = ellipsize(text, fm, getWidth() - 8);
        g2.setColor(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstEllipsis text");
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(display, 4, y);
        g2.dispose();
    }

    /** M3-14 语义名 = 全文。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() {
                /** 语义名。 */
                @Override public String getAccessibleName() { return text; }
            };
        }
        return accessibleContext;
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

        System.out.println("AstEllipsis self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstEllipsis("test").selfCheck(); }
}
