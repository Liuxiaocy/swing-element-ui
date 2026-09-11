package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.image.BufferedImage;

public class AstEmptyDemo {
    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("AstEmpty Demo - 空状态 / 表格空状态");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(buildPanel());
            f.pack();
            f.setSize(Math.max(f.getWidth(), 900), Math.max(f.getHeight(), 700));
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }

    static JComponent buildPanel() {
        JPanel root = new JPanel(new GridLayout(2, 3, 16, 16));
        root.setBorder(new EmptyBorder(20, 24, 20, 24));
        root.setBackground(Color.WHITE);

        // 1. 默认插图（父容器被拉高 → 内容块整体垂直居中）
        JPanel p1 = titled("默认插图（拉高后仍整体居中）");
        p1.add(new AstEmpty("暂无数据"), BorderLayout.CENTER);

        // 2. AstIcon 插图 + 描述
        JPanel p2 = titled("AstIcon 插图 + 描述");
        AstEmpty e2 = new AstEmpty("没有找到相关内容");
        e2.setIconType(AstIcon.SEARCH);
        e2.setIconSize(72);            // 会被夹紧到 AstIcon 上限 64
        p2.add(e2, BorderLayout.CENTER);

        // 3. 带操作按钮（图标-文字-按钮 紧凑成组）
        JPanel p3 = titled("带操作按钮");
        AstEmpty e3 = new AstEmpty("网络异常，加载失败");
        e3.setIconType(AstIcon.WARNING);
        e3.setAction(new AstButton("重试", AstButton.PRIMARY, false));
        p3.add(e3, BorderLayout.CENTER);

        // 4. 表格空状态：数据 0 行时表体区域显示 AstEmpty
        JPanel p4 = titled("表格空状态（AstTable + setEmptyComponent）");
        AstTable t4 = new AstTable(new AstTable.Column[]{
                new AstTable.Column("姓名", 110), new AstTable.Column("城市", 110)});
        t4.setEmptyComponent(new AstEmpty("暂无数据"));
        p4.add(t4, BorderLayout.CENTER);

        // 5. 表格空状态（带按钮）+ 数据增删时自动切换
        JPanel p5 = titled("表格：清空数据后自动切换为空状态");
        final AstTable t5 = new AstTable(new AstTable.Column[]{
                new AstTable.Column("姓名", 100), new AstTable.Column("城市", 100)});
        t5.addRow("张三", "北京");
        t5.addRow("李四", "上海");
        AstEmpty empt5 = new AstEmpty("尚无记录");
        empt5.setIconType(AstIcon.Type.COLLECTION);
        empt5.setAction(new AstButton("新增记录", AstButton.PRIMARY, false));
        t5.setEmptyComponent(empt5);
        AstButton fillBtn = new AstButton("填充数据", AstButton.DEFAULT, true);
        AstButton clearBtn = new AstButton("清空数据", AstButton.DEFAULT, true);
        fillBtn.addActionListener(ev -> t5.setRows(java.util.Arrays.asList(
                new Object[]{"张三", "北京"}, new Object[]{"李四", "上海"})));
        clearBtn.addActionListener(ev -> t5.clearRows());
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.add(fillBtn); bar.add(clearBtn);
        p5.add(bar, BorderLayout.NORTH);
        p5.add(t5, BorderLayout.CENTER);

        // 6. 自定义插图（AstIcon）+ 多行描述 + 按钮
        JPanel p6 = titled("多行描述 + 按钮");
        AstEmpty e6 = new AstEmpty("这里是一段较长的描述文字，用来演示描述折行成多行时，"
                + "图标、文字与按钮之间依然保持紧凑且整体居中。");
        e6.setIconType(AstIcon.Type.MESSAGE);
        e6.setAction(new AstButton("返回", AstButton.DEFAULT, false));
        p6.add(e6, BorderLayout.CENTER);

        root.add(p1); root.add(p2); root.add(p3);
        root.add(p4); root.add(p5); root.add(p6);
        return root;
    }

    private static JPanel titled(String title) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new TitledBorder(title));
        p.setBackground(Color.WHITE);
        return p;
    }

    static void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        final JComponent[] panelRef = new JComponent[1];
        final Throwable[] err = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                @Override public void run() {
                    try {
                        JFrame f = new JFrame("AstEmptyDemo-selfcheck");
                        JComponent panel = buildPanel();
                        f.setContentPane(panel);
                        f.setSize(900, 760);
                        f.validate();
                        BufferedImage img = new BufferedImage(
                                Math.max(1, panel.getWidth()), Math.max(1, panel.getHeight()),
                                BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = img.createGraphics();
                        try { panel.paint(g); } finally { g.dispose(); }
                        panelRef[0] = panel;
                        f.dispose();
                    } catch (Throwable t) { err[0] = t; }
                }
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert panelRef[0] != null : "面板应已构建并绘制";

        // demo 必须真的包含「其他组件用空状态」的示例（表格），且表格确实挂了 emptyComponent
        int tables = 0, withEmpty = 0, empties = 0;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(panelRef[0]);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstTable) {
                tables++;
                if (((AstTable) c).getEmptyComponent() != null) withEmpty++;
            }
            if (c instanceof AstEmpty) empties++;
            if (c instanceof Container) {
                for (Component k : ((Container) c).getComponents()) q.add(k);
            }
        }
        assert tables >= 2 : "demo 应包含至少 2 个表格空状态示例，实际=" + tables;
        assert withEmpty >= 2 : "表格应设置 emptyComponent，实际=" + withEmpty;
        assert empties >= 1 : "demo 应包含独立使用的 AstEmpty，实际=" + empties;
        System.out.println("AstEmptyDemo self-check OK（表格 " + tables + " 个 / 已挂空状态 " + withEmpty + " 个）");
    }
}
