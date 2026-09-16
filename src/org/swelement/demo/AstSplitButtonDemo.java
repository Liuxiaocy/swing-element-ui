package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstSplitButton;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/**
 * AstSplitButton 综合 Demo — 分体按钮（主动作区 + 次级下拉区）。
 *
 * 交互提示：
 *  - 点击左侧主动作区触发保存动作（echo 区计数）；
 *  - 点击右侧 ▾ 区弹出次级菜单（AstMenu 动画弹层 / JPopupMenu 原生弹出两种示例），
 *    再次点击收起；
 *  - 键盘：Space / Enter 触发主动作，↓ 打开 / 收起次级菜单。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstSplitButtonDemo --selfcheck}
 * 会程序化驱动主区回调（Runnable + ActionListener 计数）、次级区弹出 / 收起
 * （AstMenu → AnimatedPopup、JPopupMenu → 原生、无供给器静默、禁用不触发）、
 * doClick 键盘路径，逐条断言后离屏绘制并打印 OK。
 */
public class AstSplitButtonDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstSplitButton Demo — 分体按钮");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 例 1：主动作计数 + AstMenu 次级菜单（AnimatedPopup 动画弹层）
        final JLabel counter = new JLabel("保存次数：0");
        counter.setForeground(new Color(0x303133));
        AstSplitButton save = new AstSplitButton("保存");
        // 用可变计数（数组绕 final）
        final int[] n = { 0 };
        save.setAction(new Runnable() { public void run() { n[0]++; counter.setText("保存次数：" + n[0]); }});
        AstMenu menu = new AstMenu();
        menu.setMode(AstMenu.MODE_VERTICAL);
        menu.addMenuItem("另存为...", new Runnable() { public void run() { System.out.println("[AstSplitButtonDemo] 另存为..."); }});
        menu.addMenuItem("导出为 PDF", new Runnable() { public void run() { System.out.println("[AstSplitButtonDemo] 导出为 PDF"); }});
        menu.addMenuItem("重命名", new Runnable() { public void run() { System.out.println("[AstSplitButtonDemo] 重命名"); }});
        save.setMenuSupplier(new java.util.function.Supplier<JComponent>() {
            public JComponent get() { return menu; }
        });

        // 例 2：JPopupMenu 原生弹出
        AstSplitButton export = new AstSplitButton("导出");
        JPopupMenu pm = new JPopupMenu();
        pm.add(new JMenuItem("Word 文档"));
        pm.add(new JMenuItem("Markdown"));
        export.setMenuSupplier(new java.util.function.Supplier<JComponent>() {
            public JComponent get() { return pm; }
        });
        export.setAction(new Runnable() { public void run() { System.out.println("[AstSplitButtonDemo] 快速导出"); }});

        // 例 3：禁用态
        AstSplitButton disabled = new AstSplitButton("已禁用");
        disabled.setEnabled(false);

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("AstMenu 弹层：", save, counter), gc);
        gc.gridy = 2; root.add(row("JPopupMenu：", export, new JLabel("点击 ▾ 弹出原生菜单")), gc);
        gc.gridy = 3; root.add(row("禁用态：", disabled, new JLabel("两区均不可点")), gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击左区触发主动作（计数回显）；"
            + "点击右区 <b>▾</b> 弹出次级菜单，再次点击收起。键盘 <b>Space / Enter</b> 触发主动作，"
            + "<b>↓</b> 打开 / 收起菜单。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 4; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(720, 340);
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
     * 程序化驱动分体按钮交互并逐条断言（公开 API + 合成鼠标事件）：
     * ① 构造与文字 API；② 主区按下并释放 → Runnable + ActionListener 各通知一次；
     * ③ 次级区按下 → AstMenu 经 AnimatedPopup 弹出（isMenuOpen），再次按下收起；
     * ④ JPopupMenu 原生弹出 / 收起；⑤ 无供给器次级区静默且不误触主区；
     * ⑥ 禁用两区均不触发；⑦ doClick 键盘路径触发主动作；⑧ 离屏绘制不抛异常
     * （默认主题 + element-mac 分支）。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            // ---- ① 构造与文字 API ----
            AstSplitButton sb = new AstSplitButton("保存");
            assert "保存".equals(sb.getText()) : "构造文字应可读回";
            sb.setText("提交");
            assert "提交".equals(sb.getText()) : "setText 应生效";
            sb.setText("保存");
            assert sb.getPreferredSize().height == 28 : "首选高应为 28（mac 密度）, got " + sb.getPreferredSize().height;
            assert sb.getPreferredSize().width > 26 : "首选宽应含主区 + 次级区(26)";

            // ---- ② 主区回调（Runnable + ActionListener 计数）----
            final int[] runnable = { 0 };
            final int[] listener = { 0 };
            sb.setAction(new Runnable() { public void run() { runnable[0]++; }});
            sb.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { listener[0]++; }
            });
            sb.setSize(sb.getPreferredSize().width, 28);
            // 主区在次级区（最右 26px）之外：x=5 必命中主区
            pressAndRelease(sb, 5);
            assert runnable[0] == 1 && listener[0] == 1
                    : "主区点击应触发 Runnable 与 ActionListener, runnable=" + runnable[0] + " listener=" + listener[0];

            // ---- ⑤a 无供给器次级区静默（先于弹层测试，不误触主区）----
            pressAndRelease(sb, sb.getWidth() - 13);
            assert !sb.isMenuOpen() : "无供给器次级区按下应静默";
            assert runnable[0] == 1 && listener[0] == 1 : "次级区点击不得触发主区回调";

            // ---- ③④ 次级区弹层（需在已显示窗口内：AnimatedPopup / JPopupMenu 约束）----
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        JFrame jf = new JFrame("AstSplitButtonDemo SC");
                        try {
                            jf.getContentPane().setLayout(new FlowLayout());
                            jf.getContentPane().add(sb);
                            jf.setSize(400, 300);
                            jf.setLocation(-3000, -3000);
                            jf.setVisible(true);

                            int secX = sb.getWidth() - 13; // 次级区中心

                            // ③ AstMenu → AnimatedPopup 弹出 / 收起
                            AstMenu menu = new AstMenu();
                            menu.setMode(AstMenu.MODE_VERTICAL);
                            menu.addMenuItem("另存为...", null);
                            menu.addMenuItem("导出为 PDF", null);
                            sb.setMenuSupplier(new java.util.function.Supplier<JComponent>() {
                                public JComponent get() { return menu; }
                            });
                            pressAndRelease(sb, secX);
                            assert sb.isMenuOpen() : "次级区按下应展开 AstMenu 弹层";
                            sleep(260); // 等弹出动画落定
                            pressAndRelease(sb, secX);
                            assert !sb.isMenuOpen() : "再次按下次级区应收起弹层";
                            sleep(260); // 等收起动画完成

                            // ④ JPopupMenu 原生弹出 / 收起
                            final JPopupMenu jpm = new JPopupMenu();
                            jpm.add(new JMenuItem("Word 文档"));
                            sb.setMenuSupplier(new java.util.function.Supplier<JComponent>() {
                                public JComponent get() { return jpm; }
                            });
                            pressAndRelease(sb, secX);
                            assert jpm.isVisible() : "JPopupMenu 应原生弹出";
                            pressAndRelease(sb, secX);
                            assert !jpm.isVisible() : "再次按下应收起 JPopupMenu";
                        } finally {
                            jf.getContentPane().remove(sb);
                            jf.dispose();
                        }
                    } catch (Throwable t) { err[0] = t; }
                }
            });
            if (err[0] != null) throw new RuntimeException(err[0]);

            // ---- ⑥ 禁用两区均不触发 ----
            sb.setEnabled(false);
            pressAndRelease(sb, 5);
            pressAndRelease(sb, sb.getWidth() - 13);
            assert runnable[0] == 1 && listener[0] == 1 && !sb.isMenuOpen() : "禁用时两区均不得触发";
            sb.setEnabled(true);

            // ---- ⑦ doClick 键盘路径触发主动作 ----
            sb.doClick();
            assert runnable[0] == 2 && listener[0] == 2
                    : "doClick 应触发主区动作, runnable=" + runnable[0] + " listener=" + listener[0];

            // ---- ⑧ 离屏绘制不抛异常（默认主题 + element-mac 分支）----
            paint(sb);
            String saved = ThemeManager.getCurrent().getName();
            try {
                ThemeManager.setCurrent("element-mac");
                paint(sb);
                ThemeManager.setCurrent("element-mac-dark");
                paint(sb);
            } finally {
                if (!ThemeManager.getCurrent().getName().equals(saved)) {
                    ThemeManager.setCurrent(saved);
                }
            }
            assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";
        } catch (Throwable t) {
            if (t instanceof RuntimeException) throw (RuntimeException) t;
            throw new RuntimeException(t);
        }
        System.out.println("AstSplitButtonDemo self-check OK");
    }

    /** 按下并释放（左键），模拟一次完整点击。 */
    private static void pressAndRelease(AstSplitButton sb, int x) {
        sb.dispatchEvent(new MouseEvent(sb, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, sb.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
        sb.dispatchEvent(new MouseEvent(sb, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, sb.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    /** 离屏绘制（断言渲染不抛异常）。 */
    private static void paint(JComponent c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
    }
}
