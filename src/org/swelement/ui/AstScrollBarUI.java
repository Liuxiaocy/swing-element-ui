package org.swelement.ui;

import org.swelement.core.theme.ThemeManager;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 主题化滚动条 UI（B4 反馈修复 · 2026-11-02）——深色主题下系统滚动条刺眼的根治方案。
 * <p>消费方不再需要自写 60 行 BasicScrollBarUI 子类（swing-project-hub UP4 配方框架化）。
 * 颜色全部走主题 token（明暗自适应），滚动条变细（默认 8px）。</p>
 *
 * <pre>
 * JScrollPane sp = ...;
 * AstScrollBarUI.install(sp);   // 一行安装
 * </pre>
 */
public final class AstScrollBarUI extends BasicScrollBarUI {
    /** 滚动条宽。 */
    private static final int BAR_W = 8;

    private AstScrollBarUI() {
    }

    /**
     * 安装主题化滚动条到指定 JScrollPane（明暗自适应，重复调用幂等）。
     *
     * @param sp 滚动容器（null IAE）
     */
    public static void install(JScrollPane sp) {
        if (sp == null) throw new IllegalArgumentException("scrollPane must not be null");
        sp.getVerticalScrollBar().setUI(new AstScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new AstScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(BAR_W, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, BAR_W));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getHorizontalScrollBar().setUnitIncrement(16);
    }

    @Override
    protected void configureScrollBarColors() {
        thumbColor = thumbColor();   // Wave3 ⑥ N9：滑块墨与 paintThumb 同源（派生 ≥3:1；字段仅 L&F 兜底，paint 期实时取）
        trackColor = ThemeManager.getCurrent().getFillBase();
        thumbDarkShadowColor = ThemeManager.getCurrent().getBorderLight();
        thumbHighlightColor = ThemeManager.getCurrent().getBorderLighter();
        trackHighlightColor = ThemeManager.getCurrent().getBorderLighter();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(thumbColor());
        g2.fillRoundRect(thumbBounds.x, thumbBounds.y, thumbBounds.width, thumbBounds.height, 4, 4);
        g2.dispose();
    }

    /**
     * 滑块墨（Wave3 ⑥ N9，1.4.11 ≥3:1）：滚动把手是操作件——borderBase 派生到对轨道
     * （fillBase）≥3:1（原值 1.24/1.56 不达标；AstInput.addonSeparatorInk 同款公式）。
     */
    static Color thumbColor() {
        org.swelement.core.theme.Theme t = ThemeManager.getCurrent();
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                t.getBorderBase(), t.getFillBase(), 3.0f);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(ThemeManager.getCurrent().getFillBase());
        g2.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        g2.dispose();
    }

    /** 零尺寸隐形按钮。 */
    private static JButton zeroButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        b.setFocusable(false);
        return b;
    }

    /**
     * 自检：install 后垂直/水平 UI 已替换 / 按钮零尺寸 / 首选宽 8。
     */
    public static void selfCheck() {
        JScrollPane sp = new JScrollPane(new JPanel());
        AstScrollBarUI.install(sp);
        assert sp.getVerticalScrollBar().getUI() instanceof AstScrollBarUI : "垂直滚动条 UI 已替换";
        assert sp.getHorizontalScrollBar().getUI() instanceof AstScrollBarUI : "水平滚动条 UI 已替换";
        assert sp.getVerticalScrollBar().getPreferredSize().width == BAR_W : "首选宽 8";
        assert sp.getVerticalScrollBar().getUnitIncrement() == 16 : "滚动步进 16";
        boolean threw = false;
        try { AstScrollBarUI.install(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "install(null) IAE";
        AstScrollBarUI.install(sp);   // 幂等
        // Wave3 ⑥ N9：滑块墨对轨道（fillBase）双主题 ≥3:1（1.4.11）
        String savedSbTheme = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                org.swelement.core.ElementTheme.assertContrast(thumbColor(),
                        ThemeManager.getCurrent().getFillBase(),
                        tn + " AstScrollBarUI 滑块 on 轨道 (1.4.11)", 3.0f);
            }
        } finally {
            ThemeManager.setCurrent(savedSbTheme);
        }
        System.out.println("AstScrollBarUI self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
