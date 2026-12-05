package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * 结果页（批四十五，Element/AntD 对齐）——流程收口的标准反馈页：大状态图标（圆环字形，
 * {@link AstIcon} 复用）+ 标题 + 副标题 + 操作钮区（居中横排）。报工完成 / 提交失败 /
 * 维护中等业务终态的整页反馈。
 * <p>
 * <b>四型</b>：SUCCESS=success 色 CIRCLE_CHECK / WARNING=warning 色 CIRCLE_WARNING /
 * ERROR=danger 色 CIRCLE_CLOSE / INFO=primary 色 CIRCLE_INFO。标题 textPrimary、
 * 副标题 textSecondary（AA 随主题 token 既有保证）；图标 56px 状态色（字形非文字，
 * 对比度由主题语义色对 fillBlank 的既有口径承担）。
 * <p>
 * 用法：
 * <pre>
 *   AstResult result = new AstResult(AstResult.Type.SUCCESS, "报工完成");
 *   result.setSubtitle("工单 WO-2601-001 已提交 · 产量 500 件");
 *   result.addAction(new AstButton("打印工单", AstButton.Type.PRIMARY, false));
 *   result.addAction(new AstButton("返回列表", AstButton.Type.DEFAULT, false));
 *   panel.add(result, BorderLayout.CENTER);
 * </pre>
 * <p>
 * V1 边界：四型固定映射（自定义图标走 {@link #setIcon(AstIcon.Type, Color)}）；无
 * 404/403/500 预设文案（业务标题即语义）；无返回顶部长流程动效。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstResult extends AstContainerComponent {

    /** 结果四型（图标与语义色固定映射）。 */
    public enum Type { SUCCESS, WARNING, ERROR, INFO }

    /** 当前型。 */
    private Type type;
    /** 标题。 */
    private String title;
    /** 副标题（可空）。 */
    private String subtitle;
    /** 自定义图标（null = 按型映射）。 */
    private AstIcon.Type iconOverride;
    /** 自定义图标色（null = 按型映射）。 */
    private Color iconColorOverride;
    /** 图标面板。 */
    private final IconPanel iconPanel = new IconPanel();

    /** 图标画入进度（1=完成；setType 触发一次性 0→1，批六十九二期）。 */
    private float iconDrawT = 1f;
    /** 图标画入一次性动画（animBase 档；go ≤ 时长自释放——非循环无空闲负担）。 */
    private final Animator iconDrawIn = new Animator(
            ThemeManager.getCurrent().getAnimDrawIn(), Easing::easeInOut, new Animator.Listener() {
        public void update(float v) {
            iconDrawT = v;
            iconPanel.repaint();
        }
    });
    /** 标题标签。 */
    private final javax.swing.JLabel titleLabel = new javax.swing.JLabel();
    /** 副标题标签。 */
    private final javax.swing.JLabel subtitleLabel = new javax.swing.JLabel();
    /** 操作钮宿主。 */
    private final JPanel actionsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));

    /**
     * 构造结果页。
     *
     * @param type  型，null 抛 IllegalArgumentException
     * @param title 标题，null 或空白抛 IllegalArgumentException
     */
    public AstResult(Type type, String title) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        this.type = type;
        this.title = title;
        setLayout(new BorderLayout());
        JPanel center = new JPanel();
        center.setLayout(new javax.swing.BoxLayout(center, javax.swing.BoxLayout.Y_AXIS));
        center.setOpaque(false);
        JPanel iconWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        iconWrap.setOpaque(false);
        iconWrap.add(iconPanel);
        // 2026-11-30 间距审计修复：原 pref 下限 280 > 自然高 ~150，BoxLayout 把全部余量
        // 塞进 icon→title 之间（实测 71px）而 title→副文仅 7px——节奏失衡。现以固定 gap
        // 定元素间节奏（icon→title 24 / title→sub 8 / sub→actions 20），余量交给首尾 glue
        // 均分（容器拉伸时整体垂直居中，不再挤压单侧）
        center.add(javax.swing.Box.createVerticalGlue());
        center.add(iconWrap);
        center.add(javax.swing.Box.createVerticalStrut(24));
        titleLabel.setFont(theme().getFontTitle());
        titleLabel.setForeground(theme().getTextPrimary());
        titleLabel.setAlignmentX(0.5f);
        center.add(titleLabel);
        center.add(javax.swing.Box.createVerticalStrut(8));
        subtitleLabel.setFont(theme().getFontBase());
        subtitleLabel.setForeground(theme().getTextSecondary());
        subtitleLabel.setAlignmentX(0.5f);
        center.add(subtitleLabel);
        center.add(javax.swing.Box.createVerticalStrut(20));
        actionsPanel.setOpaque(false);
        actionsPanel.setAlignmentX(0.5f);
        center.add(actionsPanel);
        center.add(javax.swing.Box.createVerticalGlue());
        add(center, BorderLayout.CENTER);
        syncView();
    }

    // ==================== 属性 API ====================

    /**
     * 换型（图标与色重映射）。
     *
     * @param t 型，null 抛 IllegalArgumentException
     */
    public void setType(Type t) {
        if (t == null) throw new IllegalArgumentException("type must not be null");
        if (t == type) return;
        this.type = t;
        iconDrawIn.go(0f, 1f);   // 图标画入（批六十九二期）：√/× 圆环扫入 + 符号画入
        syncView();
    }

    /** @return 型 */
    public Type getType() { return type; }

    /**
     * 换标题。
     *
     * @param t 标题，null/空白抛 IllegalArgumentException
     */
    public void setTitle(String t) {
        if (t == null || t.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        if (t.equals(title)) return;
        this.title = t;
        syncView();
    }

    /** @return 标题 */
    public String getTitle() { return title; }

    /**
     * 副标题（null/空清除）。
     *
     * @param s 副标题
     */
    public void setSubtitle(String s) {
        this.subtitle = s == null || s.trim().isEmpty() ? null : s;
        syncView();
    }

    /** @return 副标题（null = 无） */
    public String getSubtitle() { return subtitle; }

    /**
     * 自定义图标与色（清空映射回按型）。
     *
     * @param icon 图标型，null 恢复按型映射
     * @param color 图标色，null 时随 icon 一并恢复
     */
    public void setIcon(AstIcon.Type icon, Color color) {
        this.iconOverride = icon;
        this.iconColorOverride = icon == null ? null : color;
        iconPanel.repaint();
    }

    /** @return 图标尺寸（px，方） */
    public int getIconSize() { return IconPanel.SIZE; }

    /**
     * 追加操作钮（居中横排，溢出折行）。
     *
     * @param b 钮，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstResult addAction(AstButton b) {
        if (b == null) throw new IllegalArgumentException("button must not be null");
        actionsPanel.add(b);
        revalidate();
        repaint();
        return this;
    }

    /** 清空操作钮。 */
    public void clearActions() {
        actionsPanel.removeAll();
        revalidate();
        repaint();
    }

    /** @return 操作钮数 */
    public int getActionCount() { return actionsPanel.getComponentCount(); }

    // ==================== 视图同步 ====================

    /** 标题/副标题/图标刷新。 */
    private void syncView() {
        titleLabel.setText(title);
        subtitleLabel.setText(subtitle == null ? " " : subtitle);
        subtitleLabel.setVisible(subtitle != null);
        iconPanel.repaint();
        revalidate();
        repaint();
    }

    /** 当前图标型（包私有供自检）。 */
    AstIcon.Type currentIcon() {
        if (iconOverride != null) return iconOverride;
        switch (type) {
            case SUCCESS: return AstIcon.Type.CIRCLE_CHECK;
            case WARNING: return AstIcon.Type.CIRCLE_WARNING;
            case ERROR: return AstIcon.Type.CIRCLE_CLOSE;
            case INFO:
            default: return AstIcon.Type.CIRCLE_INFO;
        }
    }

    /**
     * 当前图标色（包私有供自检）。Wave3 ⑥ B3（用户裁定适用，1.4.11 ≥3:1）：图标主导
     * 风格下状态图标是图形载体——语义色派生到对 fillBlank ≥3:1（light 下 warning 2.19 /
     * success 2.24 / danger 2.90 / primary 2.78 不达标；dark 原色达标派生原样返回）。
     * iconColorOverride 为调用方显式指定色，不派生（调用方自担对比责任）。
     */
    Color currentIconColor() {
        if (iconColorOverride != null) return iconColorOverride;
        Color c;
        switch (type) {
            case SUCCESS: c = theme().getSuccess(); break;
            case WARNING: c = theme().getWarning(); break;
            case ERROR: c = theme().getDanger(); break;
            case INFO:
            default: c = theme().getPrimary(); break;
        }
        return org.swelement.core.ElementTheme.ensureContrastMemo(c, theme().getFillBlank(), 3.0f);
    }

    /** 图标面板（自绘状态字形）。 */
    private class IconPanel extends JComponent {
        /** 图标边长（px）。 */
        static final int SIZE = 56;

        IconPanel() {
            setPreferredSize(new Dimension(SIZE, SIZE));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                AstIcon.paintIcon(g2, currentIcon(), currentIconColor(), SIZE, 0f, iconDrawT);
            } finally {
                g2.dispose();
            }
        }
    }

    /** 首选尺寸：内容驱动的最小框（360×280 起步）。 */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(Math.max(360, d.width), Math.max(280, d.height));
    }

    // ==================== 自检 ====================

    /**
     * 自检（批四十五）：构造 IAE / 型→图标色映射四型 / 副标题显隐 / 自定义图标 /
     * 操作钮增删与点击回调 / 首选尺寸下限 / 双主题渲染烟雾（四型字形像素各存在）/
     * 图标画入（批六十九二期：setType 触发 animBase 一次性 0→1，禁用直落完成态）。
     * EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstResult self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造 IAE ----
        threw = false;
        try { new AstResult(null, "t"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 型应 IAE";
        threw = false;
        try { new AstResult(Type.SUCCESS, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 标题应 IAE";
        threw = false;
        try { new AstResult(Type.SUCCESS, " "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白标题应 IAE";

        // ---- ② 型映射 + 换型/换标题 ----
        AstResult r = new AstResult(Type.SUCCESS, "报工完成");
        assert r.currentIcon() == AstIcon.Type.CIRCLE_CHECK : "SUCCESS→CIRCLE_CHECK";
        assert r.getType() == Type.SUCCESS && "报工完成".equals(r.getTitle()) : "基础访问器";
        r.setType(Type.ERROR);
        assert r.currentIcon() == AstIcon.Type.CIRCLE_CLOSE : "ERROR→CIRCLE_CLOSE";
        r.setType(Type.WARNING);
        assert r.currentIcon() == AstIcon.Type.CIRCLE_WARNING : "WARNING→CIRCLE_WARNING";
        r.setType(Type.INFO);
        assert r.currentIcon() == AstIcon.Type.CIRCLE_INFO : "INFO→CIRCLE_INFO";
        r.setType(Type.SUCCESS);
        r.setTitle("提交失败");
        assert "提交失败".equals(r.getTitle()) : "换标题";
        threw = false;
        try { r.setType(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setType(null) 应 IAE";

        // ---- ②b 图标画入（批六十九二期）：禁用直落完成态 / 开启起步首帧 0 ----
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        AstResult dr = new AstResult(Type.SUCCESS, "画入");
        dr.setType(Type.ERROR);   // 禁用动画 → go 直落 1（渲染确定性：字形即完整）
        assert dr.iconDrawT == 1f : "禁用动画 setType 直落完成态";
        org.swelement.core.Animator.setAnimationsEnabled(true);
        dr.setType(Type.WARNING);   // 开启 → 首帧 0（画入起步；≤220ms 一次性自释放）
        assert dr.iconDrawT == 0f : "setType 画入首帧 0";
        org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        threw = false;
        try { r.setTitle(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空标题应 IAE";

        // ---- ③ 副标题 / 自定义图标 ----
        assert r.getSubtitle() == null : "默认无副标题";
        r.setSubtitle("工单 WO-2601-001 · 产量 500 件");
        assert "工单 WO-2601-001 · 产量 500 件".equals(r.getSubtitle()) : "副标题";
        r.setSubtitle("  ");
        assert r.getSubtitle() == null : "空白副标题清除";
        r.setIcon(AstIcon.Type.REFRESH, theme().getPrimary());
        assert r.currentIcon() == AstIcon.Type.REFRESH : "自定义图标";
        r.setIcon(null, null);
        assert r.currentIcon() == AstIcon.Type.CIRCLE_CHECK : "清自定义恢复映射";
        assert r.getIconSize() == 56 : "图标 56px";

        // ---- ④ 操作钮 ----
        assert r.getActionCount() == 0 : "默认无钮";
        final int[] clicked = {0};
        AstButton print = new AstButton("打印", AstButton.Type.PRIMARY, false);
        print.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { clicked[0]++; }
        });
        r.addAction(print).addAction(new AstButton("返回", AstButton.Type.DEFAULT, false));
        assert r.getActionCount() == 2 : "两钮";
        threw = false;
        try { r.addAction(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 钮应 IAE";
        print.doClick();
        assert clicked[0] == 1 : "钮可点（回调）";
        r.clearActions();
        assert r.getActionCount() == 0 : "清空";

        // ---- ⑤ 首选尺寸 + 双主题渲染烟雾 ----
        Dimension pref = r.getPreferredSize();
        assert pref.width >= 360 && pref.height >= 280 : "首选尺寸下限, got " + pref;
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (Type ty : Type.values()) {
                    AstResult probe = new AstResult(ty, "烟雾");
                    probe.setSize(probe.getPreferredSize());
                    deepLayout(probe);   // 嵌套容器递归布局（单层 doLayout 不下渗子层）
                    java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                            probe.getWidth(), probe.getHeight(),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = bi.createGraphics();
                    try { probe.paint(g); } finally { g.dispose(); }
                    Color expect = probe.currentIconColor();
                    int glyphPx = 0;
                    int cx = probe.getWidth() / 2, cy = 28 + 8;   // 图标带中心近似
                    for (int y = Math.max(0, cy - 30); y < Math.min(cy + 30, bi.getHeight()); y++) {
                        for (int x = Math.max(0, cx - 40); x < Math.min(cx + 40, bi.getWidth()); x++) {
                            int px = bi.getRGB(x, y);
                            if (((px >>> 24) & 0xFF) > 200
                                    && Math.abs(((px >> 16) & 0xFF) - expect.getRed()) < 16
                                    && Math.abs(((px >> 8) & 0xFF) - expect.getGreen()) < 16
                                    && Math.abs((px & 0xFF) - expect.getBlue()) < 16) glyphPx++;
                        }
                    }
                    assert glyphPx > 40 : tn + " " + ty + " 字形像素, got " + glyphPx;
                    // Wave3 ⑥ B3（1.4.11）：状态图标墨对 fillBlank ≥3:1（dark 原色达标原样返回）
                    assertContrast(probe.currentIconColor(), theme().getFillBlank(),
                            tn + " AstResult " + ty + " 图标墨 (1.4.11)", 3.0f);
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /** 自检辅助：递归布局（离屏无 peer，validate 跳过——逐层 doLayout）。 */
    private static void deepLayout(java.awt.Component c) {
        c.doLayout();
        if (c instanceof java.awt.Container) {
            for (java.awt.Component child : ((java.awt.Container) c).getComponents()) {
                deepLayout(child);
            }
        }
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstResult host = new AstResult(Type.INFO, "自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
