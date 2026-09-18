package org.swelement.demo;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstStyledLabel;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * AstStyledLabel 综合 Demo — 富文本标签（区间样式：前景/背景/粗体/下划线）。
 *
 * 展示用例：
 *  - 搜索命中高亮：「大小写」加粗 + 「敏感」反白背景（textPrimary 底 + fillBlank 文字）；
 *  - 版本日志：「v2.3.0」加粗、「12」主色加粗（主色按当前主题自动加深/提亮至 WCAG AA）；
 *  - 超链接：「查看帮助文档」主色 + 下划线；
 *  - 反白徽标：「New」圆角语义的反白粗体段。
 *
 * 所有区间样式都基于当前主题 token 派生，并经 {@link #readable} 调整前景色保证
 * 与背景对比度 ≥ 4.5:1（WCAG 2.1 AA）；主题切换时标签重建样式区间，
 * 因此四种主题（含 element-mac / element-mac-dark）下对比度恒达标。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstStyledLabelDemo --selfcheck}
 * 断言 API 契约（addStyleRange 负 start / 零 length / null style 抛异常、
 * clearStyleRanges、setText null → 空串）、单行声明（长文本首选高不变）、
 * 四主题下样式配色的对比度（自算 WCAG 对比度 ≥ 4.5）、逐主题离屏渲染不抛异常，
 * 逐条断言后打印 OK。
 */
public class AstStyledLabelDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    // ===================== 主题自适应样式标签 =====================

    /** 主题切换时自动重建样式区间的标签（保证任意主题下配色对比度达标）。 */
    private abstract static class ThemedStyledLabel extends AstStyledLabel {
        ThemedStyledLabel(String text) { super(text); applyStyles(ThemeManager.getCurrent()); }

        /** 按主题 token 重建样式区间（GUI 展示与自检共用）。 */
        abstract void applyStyles(Theme t);

        @Override
        protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
            super.onThemeUpdated(oldTheme, newTheme);
            clearStyleRanges();
            applyStyles(newTheme);
        }
    }

    private static void start() {
        JFrame f = new JFrame("AstStyledLabel Demo — 富文本标签");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setContentPane(buildContent());
        // 内容完整可见：此前写死 setSize(680, 320)，而内容首选高 ~288px 高于窗口可用高，
        // GridBagLayout 会把每行面板压到首选高以下（实测 37px→26px），行内 FlowLayout 垂直居中
        // 的富文本标签上下被裁、与相邻行交叠 —— 窗口手动拉高后才恢复。
        // pack() 按内容首选尺寸开窗并设为最小尺寸，任何字体/DPI 环境下都不压缩行高。
        f.pack();
        f.setMinimumSize(f.getSize());
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    /**
     * 构建 demo 内容面板。GUI 展示与自检共用同一构建路径，保证自检测到的就是用户看到的。
     *
     * @return demo 根面板（GridBagLayout，每行一条用例）
     */
    static JPanel buildContent() {

        // 用例 1：搜索命中高亮（bold + 反白背景段）
        ThemedStyledLabel search = new ThemedStyledLabel("大小写敏感匹配") {
            @Override void applyStyles(Theme t) {
                addStyleRange(0, 3, AstStyledLabel.StyleRange.builder().bold().build());
                addStyleRange(3, 2, AstStyledLabel.StyleRange.builder()
                        .bg(t.getTextPrimary()).fg(t.getFillBlank()).bold().build());
            }
        };
        // 用例 2：版本日志（bold + 主色强调）
        ThemedStyledLabel changelog = new ThemedStyledLabel("v2.3.0 发布：修复 12 处问题") {
            @Override void applyStyles(Theme t) {
                addStyleRange(0, 6, AstStyledLabel.StyleRange.builder().bold().build());
                addStyleRange(14, 2, AstStyledLabel.StyleRange.builder()
                        .fg(readable(t.getPrimary(), t.getFillBlank())).bold().build());
            }
        };
        // 用例 3：超链接（主色 + 下划线）
        ThemedStyledLabel link = new ThemedStyledLabel("查看帮助文档") {
            @Override void applyStyles(Theme t) {
                addStyleRange(0, 6, AstStyledLabel.StyleRange.builder()
                        .fg(readable(t.getPrimary(), t.getFillBlank())).underline().build());
            }
        };
        // 用例 4：反白徽标 + 默认文字混排
        ThemedStyledLabel badge = new ThemedStyledLabel(" New  AstStyledLabel 已可用") {
            @Override void applyStyles(Theme t) {
                addStyleRange(0, 5, AstStyledLabel.StyleRange.builder()
                        .bg(t.getTextPrimary()).fg(t.getFillBlank()).bold().build());
                addStyleRange(6, 14, AstStyledLabel.StyleRange.builder().bold().build());
            }
        };

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("搜索高亮：", search), gc);
        gc.gridy = 2; root.add(row("版本日志：", changelog), gc);
        gc.gridy = 3; root.add(row("超链接：", link), gc);
        gc.gridy = 4; root.add(row("徽标混排：", badge), gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>说明：addStyleRange(start, length, "
            + "StyleRange) 对区间应用前景/背景/粗体/下划线，重叠区间后添加者胜出；"
            + "单行组件不折行。本 demo 的样式色均由主题 token 派生并保证 AA 对比度，"
            + "切换主题时区间自动重建。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 5; root.add(hint, gc);

        return root;
    }

    private static JPanel row(String title, JComponent comp) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setForeground(new Color(0x303133));
        p.add(t);
        p.add(comp);
        return p;
    }

    /** 主题切换按钮条（light / dark / mac / mac-dark）。 */
    private static JPanel themeBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        bar.setOpaque(false);
        String[] themes = { "element-light", "element-dark", "element-mac", "element-mac-dark" };
        for (final String name : themes) {
            JButton b = new JButton(name);
            b.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    ThemeManager.setCurrent(name);
                }
            });
            bar.add(b);
        }
        return bar;
    }

    // ===================== 对比度辅助（demo 侧 WCAG AA 调色） =====================

    /** 调整前景色直至与背景对比度 ≥ 4.5:1：背景偏亮则加深，否则提亮。 */
    static Color readable(Color fg, Color bg) {
        int guard = 0;
        while (contrastRatio(fg, bg) < 4.5f && guard++ < 48) {
            fg = luminance(bg) > 0.5f ? scale(fg, 0.9f) : scaleToward(fg, 255, 0.12f);
        }
        return fg;
    }

    private static Color scale(Color c, float k) {
        return new Color(Math.max(0, Math.round(c.getRed() * k)),
                Math.max(0, Math.round(c.getGreen() * k)),
                Math.max(0, Math.round(c.getBlue() * k)));
    }

    private static Color scaleToward(Color c, int to, float k) {
        return new Color(Math.round(c.getRed() + (to - c.getRed()) * k),
                Math.round(c.getGreen() + (to - c.getGreen()) * k),
                Math.round(c.getBlue() + (to - c.getBlue()) * k));
    }

    private static float contrastRatio(Color a, Color b) {
        float la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05f) / (Math.min(la, lb) + 0.05f);
    }

    private static float luminance(Color c) {
        double r = gamma(c.getRed() / 255.0), g = gamma(c.getGreen() / 255.0), b = gamma(c.getBlue() / 255.0);
        return (float) (0.2126 * r + 0.7152 * g + 0.0722 * b);
    }

    private static double gamma(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    // ===================== 自检 =====================

    /**
     * 程序化断言（公开 API + 离屏绘制）：
     * ① API 契约：setText/getText 往返、setText(null) → 空串、addStyleRange 记录与
     *    clearStyleRanges 清空、负 start / 零 length / null style 抛 IllegalArgumentException；
     * ② 单行声明：长文本首选高仍为一行（字体高 + 8px 内边距，PAD_Y=4×2），窄容器内不折行；
     * ③ 对比度矩阵：反白徽标对（fillBlank on textPrimary）与 readable(primary) 强调色
     *    在四种主题（light/dark/mac/mac-dark）下与 fillBlank 的对比度均 ≥ 4.5:1；
     * ④ 四主题下重建样式后离屏渲染不抛异常 + 现场恢复。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ---- ① API 契约 ----
                        AstStyledLabel l = new AstStyledLabel("大小写敏感匹配");
                        assert "大小写敏感匹配".equals(l.getText()) : "构造文本应读回";
                        l.setText(null);
                        assert l.getText().isEmpty() : "setText(null) 应视为空串";
                        l.setText("Hello World");
                        boolean threw = false;
                        try { l.addStyleRange(-1, 2, AstStyledLabel.StyleRange.builder().build()); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "负 start 应抛 IAE";
                        threw = false;
                        try { l.addStyleRange(0, 0, AstStyledLabel.StyleRange.builder().build()); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "length=0 应抛 IAE";
                        threw = false;
                        try { l.addStyleRange(0, 1, null); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "null style 应抛 IAE";
                        l.addStyleRange(0, 5, AstStyledLabel.StyleRange.builder().bold().build());
                        l.addStyleRange(5, 6, AstStyledLabel.StyleRange.builder().underline().build());
                        assert l.getStyleRangeCount() == 2 : "addStyleRange 应记录 2 个区间";
                        l.clearStyleRanges();
                        assert l.getStyleRangeCount() == 0 : "clearStyleRanges 应清空";

                        // ---- ② 单行声明 ----
                        AstStyledLabel longLabel = new AstStyledLabel(
                                "这是一段非常长的文本用于验证不折行单行声明 ABCDEFG 0123456789");
                        int singleH = longLabel.getPreferredSize().height;
                        FontMetrics fm = longLabel.getFontMetrics(longLabel.getFont());
                        // 评审批 D：PAD_Y 5→4（4/8 栅格），单行高 = 字体高 + 2×PAD_Y(8)
                        assert singleH == fm.getHeight() + 8
                                : "长文本首选高应仍为一行, got " + singleH;
                        longLabel.setSize(50, singleH);
                        assert longLabel.getPreferredSize().height == singleH
                                : "窄容器内不折行（首选高不变）";

                        // ---- ③④ 四主题对比度矩阵 + 离屏渲染 ----
                        String saved = ThemeManager.getCurrent().getName();
                        try {
                            for (String theme : new String[] {
                                    "element-light", "element-dark", "element-mac", "element-mac-dark" }) {
                                ThemeManager.setCurrent(theme);
                                Theme t = ThemeManager.getCurrent();
                                // 反白徽标对：fillBlank 文字 on textPrimary 底
                                assert contrastRatio(t.getFillBlank(), t.getTextPrimary()) >= 4.5f
                                        : "[" + theme + "] 反白徽标对比度应 ≥ 4.5, got "
                                        + contrastRatio(t.getFillBlank(), t.getTextPrimary());
                                // readable(primary) 强调色：与 fillBlank ≥ 4.5
                                Color accent = readable(t.getPrimary(), t.getFillBlank());
                                assert contrastRatio(accent, t.getFillBlank()) >= 4.5f
                                        : "[" + theme + "] 强调色对比度应 ≥ 4.5, got "
                                        + contrastRatio(accent, t.getFillBlank());
                                // 按该主题重建样式并离屏渲染（含 bold 派生 / 下划线 / bg 段）
                                AstStyledLabel demo = new AstStyledLabel("v2.3.0 发布：修复 12 处问题");
                                demo.addStyleRange(0, 6,
                                        AstStyledLabel.StyleRange.builder().bold().build());
                                demo.addStyleRange(14, 2, AstStyledLabel.StyleRange.builder()
                                        .fg(accent).bold().build());
                                demo.addStyleRange(18, 2, AstStyledLabel.StyleRange.builder()
                                        .bg(t.getTextPrimary()).fg(t.getFillBlank()).build());
                                Dimension ps = demo.getPreferredSize();
                                demo.setSize(ps.width, ps.height);
                                BufferedImage bi = new BufferedImage(ps.width, ps.height,
                                        BufferedImage.TYPE_INT_ARGB);
                                Graphics2D g = bi.createGraphics();
                                try { demo.paint(g); } finally { g.dispose(); }
                            }
                        } finally {
                            if (!ThemeManager.getCurrent().getName().equals(saved)) {
                                ThemeManager.setCurrent(saved);
                            }
                        }
                        assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";

                        // ---- ⑤ 回归（2026-09-13）：每行必须拿到至少首选高（内容完整可见）----
                        // 成因：旧 demo 写死 setSize(680, 320)，内容首选高 ~288px 高于窗口可用高，
                        // GridBagLayout 把每行面板从 37px 压到 26px，行内 FlowLayout 垂直居中的
                        // 富文本标签上下被裁、与相邻行交叠 —— 窗口手动拉高后才恢复正常。
                        // 修复：start() 用 pack()。此处沿 buildContent 同一构建路径守卫。
                        JFrame vf = new JFrame("AstStyledLabelDemo SC pack");
                        JPanel contentRoot = buildContent();
                        vf.setContentPane(contentRoot);
                        vf.pack();
                        vf.setVisible(true);
                        for (int i = 0; i < contentRoot.getComponentCount(); i++) {
                            Component rowComp = contentRoot.getComponent(i);
                            assert rowComp.getHeight() >= rowComp.getPreferredSize().height
                                    : "demo 第 " + i + " 行被压缩: 实际 " + rowComp.getHeight()
                                      + " < 首选 " + rowComp.getPreferredSize().height;
                            if (rowComp instanceof Container) {
                                for (Component child : ((Container) rowComp).getComponents()) {
                                    if (child instanceof AstStyledLabel) {
                                        int prefH = child.getPreferredSize().height;
                                        assert child.getHeight() >= prefH
                                                : "富文本标签被压缩（文字将被裁）: 实际 " + child.getHeight()
                                                  + " < 首选 " + prefH;
                                    }
                                }
                            }
                        }
                        vf.dispose();
                    } catch (Throwable t) { err[0] = t; }
                }
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstStyledLabelDemo self-check OK");
    }
}
