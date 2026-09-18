package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.MacTrafficLights;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/**
 * MacTrafficLights 综合 Demo — macOS 窗口交通灯（红黄绿三灯）。
 *
 * 交互提示：
 *  - 三灯语义：红 = 关闭（×）、黄 = 最小化（−）、绿 = 全屏（⤢）；
 *  - hover 灯组时显示语义符号；灰点模式模拟 macOS 非聚焦窗口 —— 非 hover 时三灯均为
 *    灰点 #D0D0D0，hover 时恢复彩色并显符号；
 *  - 点击各灯触发对应回调（echo 区显示各灯回调计数）；键盘 Space / Enter 触发红灯（关闭）。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.MacTrafficLightsDemo --selfcheck}
 * 会断言首选尺寸与逐灯隐藏联动、各灯回调计数（合成鼠标按下）、禁用不触发、
 * doClick 键盘走红灯、灰点模式像素（灰点 / hover 恢复彩色）、隐藏灯槽位不命中，
 * 最后离屏绘制（默认主题 + element-mac 分支）并打印 OK。
 */
public class MacTrafficLightsDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("MacTrafficLights Demo — macOS 交通灯");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 组 1：彩色三灯 + 各灯回调计数回显
        final JLabel counts = new JLabel("关闭 0 次 · 最小化 0 次 · 全屏 0 次");
        counts.setForeground(new Color(0x303133));
        final int[] red = { 0 }, yellow = { 0 }, green = { 0 };
        MacTrafficLights colored = new MacTrafficLights();
        colored.setLampAction(MacTrafficLights.Lamp.RED, new Runnable() {
            public void run() {
                red[0]++;
                counts.setText("关闭 " + red[0] + " 次 · 最小化 " + yellow[0] + " 次 · 全屏 " + green[0] + " 次");
            }
        });
        colored.setLampAction(MacTrafficLights.Lamp.YELLOW, new Runnable() {
            public void run() {
                yellow[0]++;
                counts.setText("关闭 " + red[0] + " 次 · 最小化 " + yellow[0] + " 次 · 全屏 " + green[0] + " 次");
            }
        });
        colored.setLampAction(MacTrafficLights.Lamp.GREEN, new Runnable() {
            public void run() {
                green[0]++;
                counts.setText("关闭 " + red[0] + " 次 · 最小化 " + yellow[0] + " 次 · 全屏 " + green[0] + " 次");
            }
        });

        // 组 2：灰点模式（非聚焦窗口风格）
        MacTrafficLights gray = new MacTrafficLights();
        gray.setInactiveGray(true);
        gray.setLampAction(MacTrafficLights.Lamp.RED, new Runnable() {
            public void run() { System.out.println("[MacTrafficLightsDemo] 灰点组：关闭"); }
        });

        // 组 3：隐藏绿灯（如只读窗口）
        MacTrafficLights noGreen = new MacTrafficLights();
        noGreen.setLampVisible(MacTrafficLights.Lamp.GREEN, false);

        // 模拟窗口头（灯组放左侧、标题随后）
        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("彩色三灯：", colored, counts), gc);
        gc.gridy = 2; root.add(row("灰点模式：", gray, new JLabel("hover 恢复彩色并显符号")), gc);
        gc.gridy = 3; root.add(row("隐藏绿灯：", noGreen, new JLabel("setLampVisible(GREEN,false)")), gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击灯触发回调（计数回显）；"
            + "<b>hover</b> 灯组显示语义符号 —— 红 = ×（关闭）、黄 = −（最小化）、绿 = ⤢（全屏）；"
            + "灰点组非 hover 时为 #D0D0D0 灰点，hover 恢复彩色。键盘 <b>Space / Enter</b> 触发红灯。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 4; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(720, 320);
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
     * 程序化驱动并逐条断言（公开 API + 合成鼠标事件 + 离屏像素）：
     * ① 首选尺寸 60×12 与逐灯隐藏联动；② 各灯回调计数（鼠标按下命中 RED/YELLOW/GREEN）、
     * 禁用不触发、doClick 键盘走红灯；③ 灰点模式（非 hover 灰点像素、hover 恢复彩色、
     * 退出回灰点）；④ 隐藏灯槽位不命中；⑤ 离屏绘制不抛异常（默认主题 + element-mac 分支）。
     */
    static void selfCheck() {
        MacTrafficLights tl = new MacTrafficLights();

        // ---- ① 首选尺寸与逐灯隐藏联动 ----
        Dimension pd = tl.getPreferredSize();
        // 评审批 D S-14：每灯命中槽 20px（末灯透明垫补足），首选宽 = n×20
        assert pd.width == 3 * 20 && pd.height == 12
                : "默认首选尺寸应为 60x12, got " + pd.width + "x" + pd.height;
        tl.setSize(pd.width, pd.height);
        tl.setLampVisible(MacTrafficLights.Lamp.YELLOW, false);
        assert tl.getPreferredSize().width == 2 * 20 : "隐藏 YELLOW 后宽度应为 40, got " + tl.getPreferredSize().width;
        assert !tl.isLampVisible(MacTrafficLights.Lamp.YELLOW) : "isLampVisible(YELLOW) 应为 false";
        tl.setLampVisible(MacTrafficLights.Lamp.YELLOW, true);
        assert tl.getPreferredSize().width == 60 && tl.isLampVisible(MacTrafficLights.Lamp.YELLOW) : "恢复 YELLOW 后宽度应回到 60";

        // ---- ② 各灯回调计数 ----
        final int[] red = { 0 }, yellow = { 0 }, green = { 0 };
        tl.setLampAction(MacTrafficLights.Lamp.RED, new Runnable() { public void run() { red[0]++; }});
        tl.setLampAction(MacTrafficLights.Lamp.YELLOW, new Runnable() { public void run() { yellow[0]++; }});
        tl.setLampAction(MacTrafficLights.Lamp.GREEN, new Runnable() { public void run() { green[0]++; }});
        press(tl, 6);   // RED 灯心
        assert red[0] == 1 : "按下 RED 灯应触发回调, red=" + red[0];
        press(tl, 26);  // YELLOW 灯心
        assert yellow[0] == 1 : "按下 YELLOW 灯应触发回调, yellow=" + yellow[0];
        press(tl, 46);  // GREEN 灯心
        assert green[0] == 1 : "按下 GREEN 灯应触发回调, green=" + green[0];

        // 禁用：不触发
        tl.setEnabled(false);
        press(tl, 6);
        assert red[0] == 1 : "禁用时按下不得触发";
        tl.setEnabled(true);

        // 键盘路径：doClick 触发红灯（关闭语义）
        tl.doClick();
        assert red[0] == 2 : "doClick 应触发 RED 回调, red=" + red[0];

        // ---- ③ 灰点模式 ----
        tl.setInactiveGray(true);
        assert tl.isInactiveGray() : "isInactiveGray 应回读 true";
        assert isGrayAt(tl, 6, 6) && isGrayAt(tl, 26, 6) && isGrayAt(tl, 46, 6)
                : "灰点模式非 hover 三灯均应为 #D0D0D0";
        // hover：恢复彩色 + 显符号（符号覆盖灯心，故采样灯顶部 y=1 避开符号笔画）
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_ENTERED,
                System.currentTimeMillis(), 0, 6, 6, 0, false));
        assert !isGrayAt(tl, 6, 1) : "灰点模式 hover 应恢复彩色（RED）";
        assert isColored(tl, 26, 1, 254, 188, 46) : "灰点模式 hover YELLOW 应为彩色";
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, -1, -1, 0, false));
        assert isGrayAt(tl, 6, 6) : "退出 hover 应回到灰点";
        tl.setInactiveGray(false);
        assert isColored(tl, 6, 6, 255, 95, 87) : "关闭灰点模式后 RED 应为标准灯色 #FF5F57";

        // ---- ④ 隐藏灯槽位不命中 ----
        tl.setLampVisible(MacTrafficLights.Lamp.GREEN, false);
        int gBefore = green[0];
        press(tl, 46); // GREEN 槽位已隐藏
        assert green[0] == gBefore : "点击隐藏灯槽位不得触发";
        tl.setLampVisible(MacTrafficLights.Lamp.GREEN, true);
        assert tl.getPreferredSize().width == 60 : "恢复 GREEN 后宽度应回 60";

        // ---- ⑤ 离屏绘制不抛异常（默认主题 + element-mac 分支）----
        paint(tl);
        String saved = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-mac");
            paint(tl);
            ThemeManager.setCurrent("element-mac-dark");
            paint(tl);
        } finally {
            if (!ThemeManager.getCurrent().getName().equals(saved)) {
                ThemeManager.setCurrent(saved);
            }
        }
        assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";

        System.out.println("MacTrafficLightsDemo self-check OK");
    }

    // ===================== 自检辅助 =====================

    /** 合成左键按下（x 为组件坐标）。 */
    private static void press(MacTrafficLights tl, int x) {
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, 6, 1, false, MouseEvent.BUTTON1));
    }

    /** 离屏绘制并断言 (lampCenterX, y) 处像素为灰点 #D0D0D0。 */
    private static boolean isGrayAt(MacTrafficLights tl, int lampCenterX, int y) {
        int[] c = centerPixel(tl, lampCenterX, y);
        return Math.abs(c[0] - 208) <= 10 && Math.abs(c[1] - 208) <= 10 && Math.abs(c[2] - 208) <= 10;
    }

    /** 离屏绘制并断言 (lampCenterX, y) 处像素为期望灯色。 */
    private static boolean isColored(MacTrafficLights tl, int lampCenterX, int y, int r, int g, int b) {
        int[] c = centerPixel(tl, lampCenterX, y);
        return Math.abs(c[0] - r) <= 14 && Math.abs(c[1] - g) <= 14 && Math.abs(c[2] - b) <= 14;
    }

    /** 离屏绘制，返回 (x, y) 处像素。 */
    private static int[] centerPixel(MacTrafficLights tl, int x, int y) {
        BufferedImage bi = new BufferedImage(Math.max(1, tl.getWidth()), Math.max(1, tl.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { tl.paint(g); } finally { g.dispose(); }
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    /** 离屏绘制（断言渲染不抛异常）。 */
    private static void paint(MacTrafficLights tl) {
        BufferedImage bi = new BufferedImage(Math.max(1, tl.getWidth()), Math.max(1, tl.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { tl.paint(g); } finally { g.dispose(); }
    }
}
