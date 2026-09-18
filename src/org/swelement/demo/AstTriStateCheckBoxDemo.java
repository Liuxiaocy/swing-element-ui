package org.swelement.demo;

import org.swelement.core.Animator;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstTriStateCheckBox;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.image.BufferedImage;

/**
 * AstTriStateCheckBox 综合 Demo — 三态复选框（未选 / 半选 / 选中）。
 *
 * 交互提示：
 *  - 点击（鼠标 / Space / Enter）按 UNSELECTED → INDETERMINATE → SELECTED 循环。
 *  - 半选态填充「加深 primary」底 + 白色短横线，选中态为白色对勾（macOS 混选语义）。
 *  - 第二行的静态示例直接 setState 展示三种状态与禁用态外观。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）观察 mac 语境下的配色。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstTriStateCheckBoxDemo --selfcheck}
 * 会程序化驱动三态循环（doClick 往返 / setState 直设 / ItemListener 通知 / setSelected
 * 二值映射 / null 忽略），并做绘制级断言（离屏渲染：选中白对勾、半选白横线、
 * 填充底为加深 primary）+ element-mac 跨主题分支，逐条断言后打印 OK。
 */
public class AstTriStateCheckBoxDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstTriStateCheckBox Demo — 三态复选框");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 组 1：交互循环 + 状态回显
        final JLabel echo = new JLabel("当前状态：UNSELECTED");
        echo.setForeground(new Color(0x606266));
        final AstTriStateCheckBox cbLive = new AstTriStateCheckBox();
        cbLive.addItemListener(new ItemListener() {
            public void itemStateChanged(ItemEvent e) {
                AstTriStateCheckBox src = (AstTriStateCheckBox) e.getItem();
                echo.setText("当前状态：" + src.getState()
                        + (src.isSelected() ? "（isSelected=true）" : "")
                        + (src.isIndeterminate() ? "（isIndeterminate=true）" : ""));
                System.out.println("[AstTriStateCheckBoxDemo] 状态变化 → " + src.getState());
            }
        });

        // 组 2：三种静态状态 + 禁用态
        AstTriStateCheckBox cbUn = new AstTriStateCheckBox();
        AstTriStateCheckBox cbInd = new AstTriStateCheckBox();
        cbInd.setState(AstTriStateCheckBox.State.INDETERMINATE);
        AstTriStateCheckBox cbSel = new AstTriStateCheckBox();
        cbSel.setState(AstTriStateCheckBox.State.SELECTED);
        AstTriStateCheckBox cbDis = new AstTriStateCheckBox();
        cbDis.setState(AstTriStateCheckBox.State.SELECTED);
        cbDis.setEnabled(false);

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("点击循环：", cbLive, echo), gc);
        gc.gridy = 2; root.add(row("未选：", cbUn, new JLabel("空框")),
                copy(gc));
        gc.gridy = 3; root.add(row("半选：", cbInd, new JLabel("部分子项勾选（indeterminate）")), copy(gc));
        gc.gridy = 4; root.add(row("选中：", cbSel, new JLabel("全部勾选")), copy(gc));
        gc.gridy = 5; root.add(row("禁用：", cbDis, new JLabel("灰化不画符号")), copy(gc));
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击（或 <b>Space / Enter</b>）按 "
            + "未选 → 半选 → 选中 → 未选 循环；半选为「加深 primary」底 + 白色短横线，"
            + "选中为白色对勾，符号带 180ms alpha 过渡。顶部按钮切换主题观察 mac 配色。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 6; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(680, 380);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    private static GridBagConstraints copy(GridBagConstraints gc) {
        return (GridBagConstraints) gc.clone();
    }

    private static JPanel row(String title, JComponent comp, JComponent echo) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setForeground(new Color(0x303133));
        p.add(t);
        p.add(comp);
        p.add(echo);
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

    // ===================== 自检 =====================

    /**
     * 程序化驱动三态交互并逐条断言（公开 API + 离屏绘制）：
     * ① 点击循环顺序 UNSELECTED → INDETERMINATE → SELECTED → UNSELECTED（doClick）；
     * ② setState 直设 / 幂等 / null 忽略 / setSelected 二值映射 / isSelected / isIndeterminate；
     * ③ ItemListener 通知计数（SELECTED 映射 SELECTED 事件，其余 DESELECTED）；
     * ④ 绘制级（禁动画确定性离屏渲染：选中白对勾 ≥ 6px、半选白横线 ≥ 6px、
     *    填充底为「加深 primary」≥ 60px）；
     * ⑤ 首选尺寸 20×20；⑥ element-mac / element-mac-dark 跨主题绘制分支 + 现场恢复。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        AstTriStateCheckBox cb = new AstTriStateCheckBox();

                        // ---- ① 点击循环 ----
                        assert cb.getState() == AstTriStateCheckBox.State.UNSELECTED : "初始应为 UNSELECTED";
                        cb.doClick();
                        assert cb.getState() == AstTriStateCheckBox.State.INDETERMINATE
                                : "第 1 次点击应为 INDETERMINATE, got " + cb.getState();
                        cb.doClick();
                        assert cb.getState() == AstTriStateCheckBox.State.SELECTED
                                : "第 2 次点击应为 SELECTED";
                        cb.doClick();
                        assert cb.getState() == AstTriStateCheckBox.State.UNSELECTED
                                : "第 3 次点击应回到 UNSELECTED";

                        // ---- ② setState 直设与布尔语义 ----
                        cb.setState(AstTriStateCheckBox.State.INDETERMINATE);
                        assert cb.isIndeterminate() && !cb.isSelected() : "INDETERMINATE 布尔语义";
                        cb.setState(AstTriStateCheckBox.State.SELECTED);
                        assert cb.isSelected() && !cb.isIndeterminate() : "SELECTED 布尔语义";
                        cb.setState(AstTriStateCheckBox.State.SELECTED);
                        assert cb.getState() == AstTriStateCheckBox.State.SELECTED : "setState 幂等";
                        cb.setState(null);
                        assert cb.getState() == AstTriStateCheckBox.State.SELECTED : "setState(null) 应忽略";
                        cb.setSelected(false);
                        assert cb.getState() == AstTriStateCheckBox.State.UNSELECTED : "setSelected(false) → UNSELECTED";
                        cb.setSelected(true);
                        assert cb.isSelected() : "setSelected(true) → SELECTED";

                        // ---- ③ ItemListener 通知计数 ----
                        cb.setState(AstTriStateCheckBox.State.UNSELECTED);
                        final int[] selectedEvents = { 0 }, deselectedEvents = { 0 };
                        ItemListener il = new ItemListener() {
                            public void itemStateChanged(ItemEvent e) {
                                if (e.getStateChange() == ItemEvent.SELECTED) selectedEvents[0]++;
                                else deselectedEvents[0]++;
                            }
                        };
                        cb.addItemListener(il);
                        cb.setState(AstTriStateCheckBox.State.SELECTED);
                        cb.setState(AstTriStateCheckBox.State.INDETERMINATE);
                        cb.setState(AstTriStateCheckBox.State.UNSELECTED);
                        assert selectedEvents[0] == 1 && deselectedEvents[0] == 2
                                : "ItemListener 计数不符, sel=" + selectedEvents[0]
                                + " desel=" + deselectedEvents[0];
                        cb.removeItemListener(il);

                        // ---- ⑤ 首选尺寸（评审批 D S-14：24×24 = 框 16 + 透明垫 4）----
                        Dimension ps = cb.getPreferredSize();
                        assert ps.width == 24 && ps.height == 24 : "首选应为 24×24, got " + ps;

                        // ---- ④ 绘制级断言（禁动画 → 符号 alpha 同步落终值）----
                        BufferedImage bi = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
                        boolean prevAnim = Animator.isAnimationsEnabled();
                        try {
                            Animator.setAnimationsEnabled(false); // goTo 同步落终值，像素确定性
                            cb.setSize(ps);

                            // SELECTED：白对勾 + 加深 primary 填充
                            cb.setState(AstTriStateCheckBox.State.SELECTED);
                            paint(cb, bi);
                            assert countPureWhite(bi) >= 6
                                    : "SELECTED 应绘制白对勾, white px=" + countPureWhite(bi);
                            assert countNear(bi, checkedFill(), 10) >= 60
                                    : "SELECTED 底应为加深 primary 填充, near=" + countNear(bi, checkedFill(), 10);

                            // INDETERMINATE：白横线
                            cb.setState(AstTriStateCheckBox.State.INDETERMINATE);
                            paint(cb, bi);
                            assert countPureWhite(bi) >= 6
                                    : "INDETERMINATE 应绘制白横线, white px=" + countPureWhite(bi);

                            // 禁用态离屏绘制不抛异常（灰化无符号由组件自检覆盖）
                            cb.setState(AstTriStateCheckBox.State.SELECTED);
                            cb.setEnabled(false);
                            paint(cb, bi);
                            cb.setEnabled(true);
                        } finally {
                            Animator.setAnimationsEnabled(prevAnim);
                        }
                        assert prevAnim == Animator.isAnimationsEnabled() : "动画开关现场应恢复";

                        // ---- ⑥ element-mac 跨主题绘制分支（finally 恢复现场）----
                        String saved = ThemeManager.getCurrent().getName();
                        try {
                            ThemeManager.setCurrent("element-mac");
                            paint(cb, bi);
                            ThemeManager.setCurrent("element-mac-dark");
                            paint(cb, bi);
                        } finally {
                            if (!ThemeManager.getCurrent().getName().equals(saved)) {
                                ThemeManager.setCurrent(saved);
                            }
                        }
                        assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";
                    } catch (Throwable t) { err[0] = t; }
                }
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstTriStateCheckBoxDemo self-check OK");
    }

    /** 复刻组件「加深 primary 直至白符号 ≥ 4.5:1」的填充底色计算（demo 侧断言基准）。 */
    private static Color checkedFill() {
        Color c = ThemeManager.getCurrent().getPrimary();
        int guard = 0;
        while (contrastRatio(Color.WHITE, c) < 4.5f && guard++ < 12) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        return c;
    }

    /** WCAG 2.1 相对亮度对比度。 */
    private static float contrastRatio(Color a, Color b) {
        float la = luminance(a), lb = luminance(b);
        float hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05f) / (lo + 0.05f);
    }

    private static float luminance(Color c) {
        double r = gamma(c.getRed() / 255.0), g = gamma(c.getGreen() / 255.0), b = gamma(c.getBlue() / 255.0);
        return (float) (0.2126 * r + 0.7152 * g + 0.0722 * b);
    }

    private static double gamma(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /** 离屏绘制（断言渲染不抛异常 + 像素采样）。 */
    private static void paint(JComponent c, BufferedImage bi) {
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
    }

    /** 统计近纯白像素数（对勾/横线笔画核心）。 */
    private static int countPureWhite(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (((px >>> 24) & 0xFF) > 200 && r >= 250 && g >= 250 && b >= 250) n++;
            }
        return n;
    }

    /** 统计与目标色接近（通道容差内）且不透明像素数。 */
    private static int countNear(BufferedImage img, Color c, int tol) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                        && Math.abs(b - c.getBlue()) <= tol) n++;
            }
        return n;
    }
}
