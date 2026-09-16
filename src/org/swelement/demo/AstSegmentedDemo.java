package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstSegmented;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.IntConsumer;

/**
 * AstSegmented 综合 Demo — macOS NSSegmentedControl 风格分段控制器。
 *
 * 交互提示：
 *  - 点击任意段即选中（选中段呈「下沉」深色底白字），再次程序化说明见下方 echo 区。
 *  - 第二组含纯图标段与「图标 + 文字」混合段。
 *  - 键盘：← / → 切换选中段（两端钳制），Space / Enter 重发当前选中。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）观察 mac 语境下的配色。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstSegmentedDemo --selfcheck}
 * 会程序化驱动选中交互（setSelectedIndex 往返 / 监听器通知 / 同值去重 / 越界忽略 /
 * 鼠标按下命中 / doClick 重发），逐条断言后离屏绘制并打印 OK。
 */
public class AstSegmentedDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstSegmented Demo — 分段控制器");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 组 1：纯文字段 + 选择监听回显
        final JLabel echo1 = new JLabel("当前选中：日（index 0）");
        echo1.setForeground(new Color(0x606266));
        final AstSegmented segText = new AstSegmented();
        segText.addItem("日").addItem("周").addItem("月");
        segText.setSelectedIndex(0);
        segText.addSelectionListener(new IntConsumer() {
            public void accept(int index) {
                String[] names = { "日", "周", "月" };
                echo1.setText("当前选中：" + (index >= 0 && index < names.length ? names[index] : "无")
                        + "（index " + index + "）");
                System.out.println("[AstSegmentedDemo] 文字段选中变化 → index=" + index);
            }
        });

        // 组 2：图标段（纯图标 + 图标 + 文字混合）
        final JLabel echo2 = new JLabel("图标段选中：—");
        echo2.setForeground(new Color(0x606266));
        AstSegmented segIcon = new AstSegmented();
        segIcon.addItem(new AstIcon(AstIcon.Type.CHECK))
               .addItem("新建", new AstIcon(AstIcon.Type.PLUS))
               .addItem("查找", new AstIcon(AstIcon.Type.SEARCH));
        segIcon.setSelectedIndex(1);
        segIcon.addSelectionListener(new IntConsumer() {
            public void accept(int index) {
                echo2.setText("图标段选中：index " + index);
                System.out.println("[AstSegmentedDemo] 图标段选中变化 → index=" + index);
            }
        });

        // 组 3：禁用态
        AstSegmented segDisabled = new AstSegmented();
        segDisabled.addItem("列表").addItem("看板").addItem("日历");
        segDisabled.setSelectedIndex(2);
        segDisabled.setEnabled(false);

        // 主题切换（展示 element-mac 语境）
        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("视图切换：", segText, echo1), gc);
        gc.gridy = 2; root.add(row("图标混合：", segIcon, echo2), gc);
        gc.gridy = 3; root.add(row("禁用态：", segDisabled, new JLabel("点击无响应")), gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击段选中（选中段「下沉」深底白字）；"
            + "键盘 <b>← / →</b> 切换段（两端钳制），<b>Space / Enter</b> 重发当前选中；"
            + "hover 未选中段有淡灰底。顶部按钮切换主题观察 mac 配色。</body></html>");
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
     * 程序化驱动选中交互并逐条断言（公开 API + 合成鼠标事件 + 离屏绘制）：
     * ① 段数量与首选尺寸；② setSelectedIndex/getSelectedIndex 往返与监听器通知；
     * ③ 同值去重 / 越界忽略 / -1 取消；④ 鼠标按下命中段 0；⑤ doClick 重发当前选中；
     * ⑥ 纯图标段可添加；⑦ 离屏绘制不抛异常（默认主题 + element-mac 分支）。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ---- ① 段数量与首选尺寸 ----
                        AstSegmented seg = new AstSegmented();
                        seg.addItem("日").addItem("周").addItem("月");
                        assert seg.getItemCount() == 3 : "addItem 应累计 3 段, got " + seg.getItemCount();
                        Dimension pd = seg.getPreferredSize();
                        assert pd.height == 24 : "首选高应为 24（mac 密度）, got " + pd.height;
                        assert pd.width > 3 * 24 : "首选宽应含 3 段（每段 ≥ 24px）, got " + pd.width;

                        // ---- ② 选中往返与监听器通知 ----
                        final int[] fired = { Integer.MIN_VALUE };
                        IntConsumer listener = new IntConsumer() { public void accept(int v) { fired[0] = v; }};
                        seg.addSelectionListener(listener);
                        seg.setSelectedIndex(1);
                        assert seg.getSelectedIndex() == 1 : "setSelectedIndex(1) 后应读回 1";
                        assert fired[0] == 1 : "选中变化应通知监听器, fired=" + fired[0];
                        seg.setSelectedIndex(2);
                        assert seg.getSelectedIndex() == 2 && fired[0] == 2 : "切换到段 2 应通知 index=2";

                        // ---- ③ 同值去重 / 越界忽略 / -1 取消 ----
                        fired[0] = Integer.MIN_VALUE;
                        seg.setSelectedIndex(2);
                        assert fired[0] == Integer.MIN_VALUE : "同值 setSelectedIndex 不得重复通知";
                        seg.setSelectedIndex(99);
                        assert seg.getSelectedIndex() == 2 : "越界下标应被忽略";
                        seg.setSelectedIndex(-1);
                        assert seg.getSelectedIndex() == -1 && fired[0] == -1 : "setSelectedIndex(-1) 应取消选中并通知";

                        // ---- ④ 鼠标按下命中段 0（段 0 宽 ≥ 2*PAD_X=24，x=5 必命中）----
                        seg.dispatchEvent(new MouseEvent(seg, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                                5, 12, 1, false, MouseEvent.BUTTON1));
                        assert seg.getSelectedIndex() == 0 && fired[0] == 0
                                : "按下段 0 应选中并通知, got index=" + seg.getSelectedIndex();

                        // ---- ⑤ doClick 重发当前选中（键盘 Space / Enter 路径）----
                        fired[0] = Integer.MIN_VALUE;
                        seg.doClick();
                        assert fired[0] == 0 : "doClick 应重发当前选中 index=0, fired=" + fired[0];

                        // ---- ⑥ 纯图标段可添加 ----
                        AstSegmented iconSeg = new AstSegmented();
                        iconSeg.addItem(new AstIcon(AstIcon.Type.CHECK))
                               .addItem("新建", new AstIcon(AstIcon.Type.PLUS));
                        assert iconSeg.getItemCount() == 2 : "图标段应可添加, got " + iconSeg.getItemCount();
                        iconSeg.setSelectedIndex(1);
                        assert iconSeg.getSelectedIndex() == 1 : "图标段选中应生效";

                        // ---- ⑦ 离屏绘制不抛异常（默认主题）----
                        seg.setSize(seg.getPreferredSize().width, 24);
                        paint(seg);
                        iconSeg.setSize(iconSeg.getPreferredSize().width, 24);
                        paint(iconSeg);

                        // element-mac 主题分支：切换后绘制不抛异常（finally 恢复现场）
                        String saved = ThemeManager.getCurrent().getName();
                        try {
                            ThemeManager.setCurrent("element-mac");
                            paint(seg);
                            ThemeManager.setCurrent("element-mac-dark");
                            paint(seg);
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
        System.out.println("AstSegmentedDemo self-check OK");
    }

    /** 离屏绘制（断言渲染不抛异常）。 */
    private static void paint(JComponent c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
    }
}
