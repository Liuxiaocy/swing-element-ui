package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstProgressOverlay;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * AstProgressOverlay 综合 Demo — 任意组件加载遮罩（install / remove）。
 *
 * 交互提示：
 *  - 点击「开始加载」对下方演示内容面板 {@code install} 一层半透明遮罩 +
 *    12 段旋转指示器（遮罩覆盖面板并拦截鼠标事件）。
 *  - 再次点击（按钮变为「完成加载」）执行 {@code remove}，遮罩 200ms 淡出后摘除，
 *    可反复 install / remove（remove 完成后可重装）。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）观察遮罩底色
 *    （浅色主题白底 / 深色主题暗表面）与指示器主色的变化。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstProgressOverlayDemo --selfcheck}
 * 会程序化驱动安装/摘除生命周期（install(null) 校验 / 真实窗口内 install 后
 * JLayeredPane 出现遮罩且覆盖 target / 幂等重装返回同一句柄 / 淡入完成后遮罩底
 * alpha 与指示器像素离屏采样 / remove 后摘除并可重装 / element-mac 主题绘制分支），
 * 逐条断言后打印 OK。
 */
public class AstProgressOverlayDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstProgressOverlay Demo — 加载遮罩");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 演示内容面板（被遮罩的目标）
        final JPanel content = new JPanel(new GridLayout(0, 1, 0, 6));
        content.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("演示内容面板（遮罩目标）"),
                BorderFactory.createEmptyBorder(8, 12, 12, 12)));
        String[] items = { "订单 #1001 — 已发货", "订单 #1002 — 待付款", "订单 #1003 — 已完成",
                "订单 #1004 — 已取消", "订单 #1005 — 配送中" };
        for (String it : items) {
            JLabel lb = new JLabel(it);
            lb.setForeground(new Color(0x303133));
            content.add(lb);
        }

        // install / remove 切换按钮 + 状态回显
        final JLabel status = new JLabel("遮罩未安装");
        status.setForeground(new Color(0x606266));
        final AstProgressOverlay.Handle[] handle = { null };
        final boolean[] overlayOn = { false };
        final JButton toggle = new JButton("开始加载（install）");
        toggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!overlayOn[0]) {
                    handle[0] = AstProgressOverlay.install(content);
                    overlayOn[0] = true;
                    toggle.setText("完成加载（remove）");
                    status.setText("遮罩已安装（旋转指示器运行中，鼠标事件被拦截）");
                    System.out.println("[AstProgressOverlayDemo] install → isInstalled="
                            + handle[0].isInstalled());
                } else {
                    handle[0].remove();
                    overlayOn[0] = false;
                    toggle.setText("开始加载（install）");
                    status.setText("遮罩移除中（200ms 淡出后摘除，可重新安装）");
                    System.out.println("[AstProgressOverlayDemo] remove 请求已发出");
                }
            }
        });

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("控制：", toggle, status), gc);
        gc.gridy = 2; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1.0;
        root.add(content, gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击「开始加载」对内容面板 "
            + "install 遮罩（半透明底 + 旋转指示器，拦截鼠标）；再点「完成加载」remove，"
            + "淡出后摘除且无泄漏。遮罩随面板移动/缩放自动同步。顶部按钮切换主题观察遮罩底色。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 3; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(640, 420);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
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
     * 程序化驱动 install / remove 生命周期并逐条断言（公开 API + 离屏绘制）：
     * ① install(null) 抛 IllegalArgumentException；
     * ② 真实窗口内 install：isInstalled=true、幂等重装返回同一句柄、
     *    JLayeredPane 中出现遮罩（非 contentPane 的唯一新组件）且覆盖 target 边界；
     * ③ 淡入完成后（fade=1）遮罩离屏渲染：底 alpha 显著 + 中心扫描线存在指示器像素；
     * ④ remove 淡出后 isInstalled=false、遮罩离开层级；
     * ⑤ element-mac 主题下重装 + 离屏绘制分支 + 现场恢复。
     */
    static void selfCheck() {
        // ---- ① 参数校验 ----
        boolean threw = false;
        try { AstProgressOverlay.install(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "install(null) 应抛 IllegalArgumentException";

        final Throwable[] err = { null };
        final javax.swing.JFrame[] frameRef = new javax.swing.JFrame[1];
        final JPanel[] targetRef = new JPanel[1];
        final AstProgressOverlay.Handle[] handleRef = new AstProgressOverlay.Handle[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame frame = new JFrame("AstProgressOverlayDemo self-check");
                    JPanel target = new JPanel();
                    target.add(new JLabel("content"));
                    target.setPreferredSize(new Dimension(240, 140));
                    frame.getContentPane().setLayout(new BorderLayout());
                    frame.getContentPane().add(target, BorderLayout.CENTER);
                    frame.setSize(360, 260);
                    frame.setVisible(true);
                    frameRef[0] = frame;
                    targetRef[0] = target;

                    // ---- ② install ----
                    AstProgressOverlay.Handle h = AstProgressOverlay.install(target);
                    handleRef[0] = h;
                    assert h.isInstalled() : "install 后 isInstalled 应为 true";
                    assert AstProgressOverlay.install(target) == h : "重复 install 应幂等返回同一句柄";
                    // 遮罩 = layered pane 中除 contentPane / 菜单栏外的新增组件
                    JComponent overlay = findOverlay(frame);
                    assert overlay != null : "install 后 JLayeredPane 应出现遮罩组件";
                    assert overlay.getWidth() == target.getWidth()
                            && overlay.getHeight() == target.getHeight()
                            : "遮罩应覆盖 target 边界, overlay=" + overlay.getBounds()
                            + " target=" + target.getBounds();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t == null ? null : t; }
        if (err[0] == null) {
            // ---- ③ 等淡入完成后离屏采样（fade 动画 200ms，留余量）----
            sleep(500);
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JComponent overlay = findOverlay(frameRef[0]);
                        assert overlay != null : "采样时遮罩应仍在层级中";
                        BufferedImage img = new BufferedImage(
                                Math.max(1, overlay.getWidth()), Math.max(1, overlay.getHeight()),
                                BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = img.createGraphics();
                        try { overlay.paint(g); } finally { g.dispose(); }
                        int maskAlpha = (img.getRGB(2, 2) >>> 24) & 0xFF;
                        assert maskAlpha > 120
                                : "遮罩底 alpha 应显著（fade=1 时约 178）, got " + maskAlpha;
                        int cx = overlay.getWidth() / 2, cy = overlay.getHeight() / 2;
                        int spinnerPx = 0;
                        for (int dx = -overlay.getWidth() / 2 + 2;
                             dx < overlay.getWidth() / 2 - 2; dx++) {
                            int a = (img.getRGB(cx + dx, cy) >>> 24) & 0xFF;
                            if (a > maskAlpha + 20) spinnerPx++;
                        }
                        assert spinnerPx > 0 : "中心扫描线应存在指示器像素, got " + spinnerPx;
                    } catch (Throwable t) { err[0] = t; }
                }});
            } catch (Throwable t) { err[0] = t == null ? null : t; }
        }
        if (err[0] == null) {
            // ---- ④ remove 收口 ----
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    handleRef[0].remove();
                }});
                sleep(500); // 等待 200ms 淡出 + detach 回调（EDT）
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert !handleRef[0].isInstalled() : "remove 后 isInstalled 应为 false";
                        assert findOverlay(frameRef[0]) == null : "remove 后遮罩应离开层级";
                    } catch (Throwable t) { err[0] = t; }
                }});
            } catch (Throwable t) { err[0] = t == null ? null : t; }
        }
        if (err[0] == null) {
            // ---- ⑤ element-mac 主题下重装 + 绘制分支（finally 恢复现场）----
            final AstProgressOverlay.Handle[] h2Ref = new AstProgressOverlay.Handle[1];
            final String[] origTheme = new String[1];
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        origTheme[0] = ThemeManager.getCurrent().getName();
                        ThemeManager.setCurrent("element-mac");
                        AstProgressOverlay.Handle h2 = AstProgressOverlay.install(targetRef[0]);
                        h2Ref[0] = h2;
                        assert h2 != handleRef[0] && h2.isInstalled() : "remove 后应可重新 install";
                    } catch (Throwable t) { err[0] = t; }
                }});
            } catch (Throwable t) { err[0] = t == null ? null : t; }
            if (err[0] == null) {
                sleep(400); // 淡入完成
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            JComponent overlay = findOverlay(frameRef[0]);
                            assert overlay != null : "mac 主题分支遮罩应在层级中";
                            BufferedImage img = new BufferedImage(
                                    Math.max(1, overlay.getWidth()), Math.max(1, overlay.getHeight()),
                                    BufferedImage.TYPE_INT_ARGB);
                            Graphics2D g = img.createGraphics();
                            try { overlay.paint(g); } finally { g.dispose(); }
                        } catch (Throwable t) { err[0] = t; }
                    }});
                } catch (Throwable t) { err[0] = t == null ? null : t; }
            }
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        if (h2Ref[0] != null) h2Ref[0].remove();
                        if (origTheme[0] != null
                                && !ThemeManager.getCurrent().getName().equals(origTheme[0])) {
                            ThemeManager.setCurrent(origTheme[0]);
                        }
                        assert origTheme[0] == null
                                || origTheme[0].equals(ThemeManager.getCurrent().getName())
                                : "主题现场应恢复";
                        frameRef[0].dispose();
                    } catch (Throwable t) { err[0] = t; }
                }});
            } catch (Throwable t) { err[0] = t == null ? null : t; }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstProgressOverlayDemo self-check OK");
    }

    /** 在窗口 JLayeredPane 中定位遮罩：除 contentPane / 菜单栏外的唯一附加组件。 */
    private static JComponent findOverlay(JFrame frame) {
        for (Component c : frame.getLayeredPane().getComponents()) {
            if (c == frame.getContentPane() || c instanceof JMenuBar) continue;
            if (c instanceof JComponent) return (JComponent) c;
        }
        return null;
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignore) { }
    }
}
