package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstTree;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * AstCheckBoxTree 综合 Demo — 树复选模式（{@code setCheckable(true)}）的三态传播。
 *
 * 展示内容（本仓库首个 Tree demo）：
 *  - 每行前三态复选框：勾父全选子、子全勾父自动勾、部分子勾 = 父半选（短横线），
 *    半选父节点不计入 {@code getCheckedRows()}。
 *  - 「勾选根节点 / 清空」按钮演示编程式批量勾选（setCheckedRows 替换语义）；
 *    「展开全部 / 折叠全部」演示勾选状态独立于可见行（折叠后 getCheckedRows 只含可见行）。
 *  - 回显区实时显示已勾选行数与最近一次勾选触发的节点。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstCheckBoxTreeDemo --selfcheck}
 * 对固定结构（R &gt; CA(CA1,CA2) + CB(CB1)）断言三态传播矩阵（公开 API getCheckedRows）：
 * 勾父 → 子全勾 + 根半选（不计入）、子部分勾 → 父半选、全子取消 → 父清空、唯一子勾 →
 * 父自动勾、全树勾 → 根自动勾、清根 → 全清；监听器触发次数与触发节点；
 * setCheckedRows 替换语义与越界异常；关闭复选后 getCheckedRows 恒空；
 * 勾选态离屏渲染（含 element-mac / element-dark / element-mac-dark 分支 + 现场恢复）。逐条断言后打印 OK。
 */
public class AstCheckBoxTreeDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    /** 构建演示树：权限管理 &gt; 用户(管理员/普通用户) + 角色(运营/客服)。 */
    private static AstTree.TreeNode buildModel() {
        AstTree.TreeNode root = new AstTree.TreeNode("权限管理");
        AstTree.TreeNode users = new AstTree.TreeNode("用户");
        users.addChild(new AstTree.TreeNode("管理员"));
        users.addChild(new AstTree.TreeNode("普通用户"));
        AstTree.TreeNode roles = new AstTree.TreeNode("角色");
        roles.addChild(new AstTree.TreeNode("运营"));
        roles.addChild(new AstTree.TreeNode("客服"));
        root.addChild(users);
        root.addChild(roles);
        return root;
    }

    private static void start() {
        JFrame f = new JFrame("AstCheckBoxTree Demo — 树复选模式");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        final AstTree tree = new AstTree(buildModel());
        tree.expandAll();
        tree.setCheckable(true);

        final JLabel echo = new JLabel("已勾选 0 行；最近勾选：—");
        echo.setForeground(new Color(0x606266));
        Consumer<AstTree.TreeNode> checkListener = new Consumer<AstTree.TreeNode>() {
            public void accept(AstTree.TreeNode n) {
                echo.setText("已勾选 " + tree.getCheckedRows().length + " 行；最近勾选：" + n.label);
                System.out.println("[AstCheckBoxTreeDemo] 勾选变化 → " + n.label
                        + "，checkedRows=" + Arrays.toString(tree.getCheckedRows()));
            }
        };
        tree.addCheckListener(checkListener);

        JButton checkAll = new JButton("勾选根节点");
        checkAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tree.setNodeChecked(tree.getRoot(), true);
            }
        });
        JButton clearAll = new JButton("清空");
        clearAll.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                tree.setCheckedRows(new int[0]);
            }
        });
        JButton expand = new JButton("展开全部");
        expand.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { tree.expandAll(); }
        });
        JButton collapse = new JButton("折叠全部");
        collapse.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { tree.collapseAll(); }
        });

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        btnRow.setOpaque(false);
        btnRow.add(checkAll);
        btnRow.add(clearAll);
        btnRow.add(expand);
        btnRow.add(collapse);
        btnRow.add(echo);

        JScrollPane scroll = new JScrollPane(tree);
        scroll.setPreferredSize(new Dimension(360, 200));

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(btnRow, gc);
        gc.gridy = 2; root.add(scroll, gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击行前三态复选框——"
            + "勾选父节点会勾选全部子孙；子节点全部勾选后父节点自动勾选；部分子节点勾选时"
            + "父节点呈半选（短横线）。勾选状态与行选中（点击标签）相互独立。"
            + "顶部按钮切换主题观察配色。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 3; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(680, 400);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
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
     * 三态传播矩阵断言（公开 API）。固定结构 R(0) &gt; CA(1)(CA1(2), CA2(3)) + CB(4)(CB1(5))，
     * expandAll 后行号如下：
     * ① 勾父 CA → 可见勾选行 {1,2,3}，根 R 半选不计入；
     * ② 取消 CA1 → {3}（CA 半选）；再取消 CA2 → {}（CA 清空，R 回未选）；
     * ③ 勾 CB1 → {4,5}（唯一子勾 → CB 自动勾）；
     * ④ 子全勾 → {0,1,2,3,4,5}（R 自动勾）；勾根=false → 全清；
     * ⑤ 监听器：setNodeChecked / setCheckedRows 各触发一次且参数为触发节点，
     *    removeCheckListener 后不再回调；
     * ⑥ setCheckedRows 替换语义（旧勾选清空）与越界 / null 参数异常；
     * ⑦ setCheckable(false) 后 getCheckedRows 恒空，重开 + 离屏渲染
     *    （含 element-mac / element-dark / element-mac-dark 分支 + 现场恢复）。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        AstTree.TreeNode root = new AstTree.TreeNode("R");
                        AstTree.TreeNode ca = new AstTree.TreeNode("CA");
                        AstTree.TreeNode ca1 = new AstTree.TreeNode("CA1");
                        AstTree.TreeNode ca2 = new AstTree.TreeNode("CA2");
                        ca.addChild(ca1);
                        ca.addChild(ca2);
                        AstTree.TreeNode cb = new AstTree.TreeNode("CB");
                        AstTree.TreeNode cb1 = new AstTree.TreeNode("CB1");
                        cb.addChild(cb1);
                        root.addChild(ca);
                        root.addChild(cb);

                        AstTree tree = new AstTree(root);
                        tree.expandAll();
                        assert !tree.isCheckable() : "默认不开复选";
                        tree.setCheckable(true);
                        assert tree.isCheckable() : "setCheckable(true) 生效";
                        assert tree.getCheckedRows().length == 0 : "初始全未勾选";

                        // ---- ① 勾父 → 子全勾，根半选不计入 ----
                        tree.setNodeChecked(ca, true);
                        assertRows(tree, new int[] { 1, 2, 3 }, "勾父 CA 后");

                        // ---- ② 子取消 → 父半选；全子取消 → 父清空 ----
                        tree.setNodeChecked(ca1, false);
                        assertRows(tree, new int[] { 3 }, "取消 CA1 后（CA 半选）");
                        tree.setNodeChecked(ca2, false);
                        assertRows(tree, new int[] { }, "全子取消后 CA/R 清空");

                        // ---- ③ 唯一子勾 → 父自动勾 ----
                        tree.setNodeChecked(cb1, true);
                        assertRows(tree, new int[] { 4, 5 }, "勾 CB1 后 CB 自动勾");

                        // ---- ④ 子全勾 → 根自动勾；清根 → 全清 ----
                        tree.setNodeChecked(ca1, true);
                        tree.setNodeChecked(ca2, true);
                        assertRows(tree, new int[] { 0, 1, 2, 3, 4, 5 }, "全树勾选后 R 自动勾");
                        tree.setNodeChecked(root, false);
                        assertRows(tree, new int[] { }, "勾根=false 后全清");

                        // ---- ⑤ 监听器触发次数与触发节点 ----
                        final int[] fired = { 0 };
                        final AstTree.TreeNode[] last = { null };
                        Consumer<AstTree.TreeNode> cl = new Consumer<AstTree.TreeNode>() {
                            public void accept(AstTree.TreeNode n) { fired[0]++; last[0] = n; }
                        };
                        tree.addCheckListener(cl);
                        tree.setNodeChecked(ca1, true);
                        assert fired[0] == 1 && last[0] == ca1 : "setNodeChecked 应触发一次监听";
                        tree.setNodeChecked(ca1, false);
                        assert fired[0] == 2 && last[0] == ca1 : "取消勾选同样触发监听";
                        tree.setCheckedRows(new int[] { 2 });
                        assert fired[0] == 3 && last[0] == ca1 : "setCheckedRows 应触发一次监听";
                        assertRows(tree, new int[] { 2 }, "替换语义：仅保留行 2（CA 半选不计）");
                        tree.removeCheckListener(cl);
                        tree.setNodeChecked(ca2, true);
                        assert fired[0] == 3 : "removeCheckListener 后不再回调";

                        // ---- ⑥ setCheckedRows 替换语义与参数校验 ----
                        tree.setCheckedRows(new int[] { });
                        assertRows(tree, new int[] { }, "空数组清空不触发");
                        boolean threw = false;
                        try { tree.setCheckedRows(new int[] { 99 }); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "setCheckedRows 越界应抛 IAE";
                        threw = false;
                        try { tree.setNodeChecked(null, true); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "setNodeChecked(null) 应抛 IAE";
                        threw = false;
                        try { tree.addCheckListener(null); }
                        catch (IllegalArgumentException e) { threw = true; }
                        assert threw : "addCheckListener(null) 应抛 IAE";

                        // ---- ⑦ 关闭复选 + 离屏渲染 ----
                        tree.setCheckable(false);
                        assert tree.getCheckedRows().length == 0 : "关闭后 getCheckedRows 恒空";
                        tree.setCheckable(true);
                        tree.setNodeChecked(ca, true); // CA 勾、CB 空 → R 半选
                        assertRows(tree, new int[] { 1, 2, 3 }, "重开后勾父 CA");
                        // 离屏渲染（勾选/半选复选框绘制路径）
                        Dimension ps = tree.getPreferredSize();
                        tree.setSize(ps.width, ps.height);
                        BufferedImage bi = new BufferedImage(ps.width, ps.height,
                                BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = bi.createGraphics();
                        try { tree.paint(g); } finally { g.dispose(); }

                        // 跨主题绘制分支（element-mac / element-dark / element-mac-dark，finally 恢复现场）。
                        // AstTree 行背景/文字已 token 化（fillBlank/textPrimary）：深色主题下
                        // 离屏绘制应正常触发绘制路径内对比度断言且不抛异常（回归：曾硬编码白色）。
                        String saved = ThemeManager.getCurrent().getName();
                        try {
                            ThemeManager.setCurrent("element-mac");
                            paintQuiet(tree);
                            ThemeManager.setCurrent("element-dark");
                            paintQuiet(tree);
                            ThemeManager.setCurrent("element-mac-dark");
                            paintQuiet(tree);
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
        System.out.println("AstCheckBoxTreeDemo self-check OK");
    }

    /** 只断言渲染不抛异常的离屏绘制（跨主题分支）。 */
    private static void paintQuiet(AstTree tree) {
        BufferedImage bi = new BufferedImage(Math.max(1, tree.getWidth()),
                Math.max(1, tree.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { tree.paint(g); } finally { g.dispose(); }
    }

    /** 断言 getCheckedRows 与期望行号数组一致（真实断言，非打印）。 */
    private static void assertRows(AstTree tree, int[] expected, String where) {
        int[] actual = tree.getCheckedRows();
        assert Arrays.equals(expected, actual)
                : where + " getCheckedRows 应为 " + Arrays.toString(expected)
                + ", got " + Arrays.toString(actual);
    }
}
