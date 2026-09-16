package org.swelement.demo;

import org.swelement.ui.AstButton;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstSteps;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import org.swelement.core.theme.ThemeManager;

/**
 * AstSteps 综合 Demo — 横向基础 / 含状态 / 带图标 / 简洁风格。
 *
 * 交互提示：
 *  - 「横向基础」支持点击步骤（setStepClickListener）。
 *  - 显式 setStepStatus 会覆盖由 setCurrent 推导出的状态（如已完成步骤标 ERROR）。
 *  - 「简洁风格」节点退化为彩色小圆点，不画数字/对勾/图标。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstStepsDemo --selfcheck}
 * 会离屏构建四种步骤条并绘制，验证状态/图标 API、简洁风格尺寸更小与渲染不抛异常。
 */
public class AstStepsDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstSteps Demo — 基础 / 含状态 / 带图标 / 简洁风格");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 1. 横向基础（可点击）
        AstSteps basic = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
        basic.setCurrent(2);
        basic.setStepClickListener(idx -> System.out.println("点击步骤: " + (idx + 1)));

        // 2. 含状态（显式 status 覆盖 current 推导）
        AstSteps status = new AstSteps(Arrays.asList("提交申请", "部门审批", "财务复核", "归档"));
        status.setCurrent(2);
        status.setStepStatus(0, AstSteps.Status.SUCCESS);
        status.setStepStatus(1, AstSteps.Status.ERROR);   // 覆盖"已完成"推导，显示红色叉
        status.setStepStatus(2, AstSteps.Status.PROCESS);

        // 3. 带图标
        AstSteps icon = new AstSteps(Arrays.asList("注册账号", "完善资料", "上传证件", "完成"));
        icon.setCurrent(1);
        icon.setStepIcon(0, AstIcon.Type.USER);
        icon.setStepIcon(1, AstIcon.Type.EDIT);
        icon.setStepIcon(2, AstIcon.Type.UPLOAD);
        icon.setStepIcon(3, AstIcon.Type.CHECK);

        // 4. 简洁风格
        AstSteps simple = new AstSteps(Arrays.asList("待处理", "处理中", "已完结"));
        simple.setCurrent(1);
        simple.setSimple(true);

        // 5. 步骤切换（上一步 / 下一步 + 切换动画）
        AstSteps[] navHolder = new AstSteps[1];
        JPanel navPanel = buildNav(navHolder);

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        root.add(section("步骤切换（上一步 / 下一步，变化带动画）", navPanel));
        root.add(Box.createVerticalStrut(14));
        root.add(section("横向基础（点击步骤）", basic));
        root.add(Box.createVerticalStrut(14));
        root.add(section("含状态（显式 status 覆盖 current：第 2 步 ERROR）", status));
        root.add(Box.createVerticalStrut(14));
        root.add(section("带图标", icon));
        root.add(Box.createVerticalStrut(14));
        root.add(section("简洁风格（小圆点）", simple));

        f.setContentPane(new JScrollPane(root));
        f.setSize(780, 620);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    /**
     * 「步骤切换」分组：上一步 / 下一步 按钮驱动 {@code next()} / {@code prev()}，
     * 步骤条自身在 {@code SWITCH_MS} 内把节点底色与连接线从旧状态过渡到新状态。
     *
     * @param holder 出参：{@code holder[0]} 返回被驱动的步骤条（自检据此断言）
     */
    static JPanel buildNav(AstSteps[] holder) {
        final AstSteps nav = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
        nav.setCurrent(0);
        if (holder != null) holder[0] = nav;

        final JLabel state = new JLabel("当前：第 1 步 / 共 4 步");
        state.setForeground(new Color(0x606266));

        final AstButton prev = new AstButton("上一步", AstButton.DEFAULT, false);
        final AstButton next = new AstButton("下一步", AstButton.PRIMARY, false);

        final Runnable sync = new Runnable() { public void run() {
            state.setText("当前：第 " + (nav.getCurrent() + 1) + " 步 / 共 " + nav.getStepCount() + " 步");
        }};
        prev.addActionListener(e -> { nav.prev(); sync.run(); });
        next.addActionListener(e -> { nav.next(); sync.run(); });
        // 点击步骤条也能跳转，同样走切换动画
        nav.setStepClickListener(idx -> { nav.setCurrent(idx); sync.run(); });

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btns.setOpaque(false);
        btns.setAlignmentX(Component.LEFT_ALIGNMENT);
        btns.add(prev);
        btns.add(next);
        btns.add(Box.createHorizontalStrut(8));
        btns.add(state);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(nav);
        p.add(Box.createVerticalStrut(10));
        p.add(btns);
        return p;
    }

    private static JPanel section(String title, JComponent body) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        // 每个分组与父容器、相互之间都留出边距，避免文字/节点贴到容器边缘
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        JLabel t = new JLabel(title);
        t.setFont(ThemeManager.getCurrent().getFontSmall().deriveFont(Font.BOLD));
        t.setForeground(new Color(0x303133));
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        t.setBorder(BorderFactory.createEmptyBorder(2, 0, 8, 0));
        body.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(t);
        p.add(body);
        return p;
    }

    private static JPanel section(String title, AstSteps steps) {
        return section(title, (JComponent) steps);
    }

    // ===================== 自检 =====================

    /** 离屏构建四种步骤条并绘制，验证 API 与渲染不抛异常。 */
    static void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        JFrame jf = new JFrame("AstStepsDemo SC");
                        jf.setSize(760, 520);
                        jf.setVisible(true);

                        AstSteps basic = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
                        basic.setCurrent(2);
                        assert basic.getCurrent() == 2 : "demo current 2, got " + basic.getCurrent();

                        AstSteps status = new AstSteps(Arrays.asList("a", "b", "c", "d"));
                        status.setCurrent(2);
                        status.setStepStatus(1, AstSteps.Status.ERROR);
                        status.setStepStatus(0, AstSteps.Status.SUCCESS);
                        assert status.getStepStatus(1) == AstSteps.Status.ERROR : "demo status ERROR";
                        assert status.getStepStatus(0) == AstSteps.Status.SUCCESS : "demo status SUCCESS";

                        AstSteps icon = new AstSteps(Arrays.asList("a", "b", "c", "d"));
                        icon.setStepIcon(0, AstIcon.Type.USER);
                        icon.setStepIcon(3, AstIcon.Type.CHECK);
                        assert icon.getStepIcon(0) == AstIcon.Type.USER : "demo icon USER";
                        assert icon.getStepIcon(1) == null : "demo icon unset is null";

                        AstSteps simple = new AstSteps(Arrays.asList("a", "b", "c"));
                        simple.setSimple(true);
                        assert simple.isSimple() : "demo simple on";
                        // 简洁风格更紧凑
                        int hSimple = simple.getPreferredSize().height;
                        int hNormal = new AstSteps(Arrays.asList("a", "b", "c")).getPreferredSize().height;
                        assert hSimple < hNormal : "demo simple height " + hSimple + " < normal " + hNormal;

                        // 「步骤切换」分组：必须真的挂了上一步 / 下一步按钮且能驱动 steps
                        // （避免 demo 号称有交互、实际没挂 —— 与 AstEmptyDemo 同款校验）
                        AstSteps[] holder = new AstSteps[1];
                        JPanel navPanel = buildNav(holder);
                        AstSteps nav = holder[0];
                        assert nav != null : "buildNav 应返回被驱动的步骤条";
                        assert nav.getCurrent() == 0 : "nav 初始在第 1 步, got " + nav.getCurrent();
                        int found = 0;
                        for (Component c : navPanel.getComponents()) {
                            if (!(c instanceof Container)) continue;
                            for (Component cc : ((Container) c).getComponents()) {
                                if (cc instanceof AstButton) {
                                    String txt = ((AstButton) cc).getText();
                                    if ("上一步".equals(txt) || "下一步".equals(txt)) found++;
                                }
                            }
                        }
                        assert found == 2 : "demo 应挂上「上一步」「下一步」两个按钮，实际 " + found;
                        // 真实点击「下一步」：current 必须前进
                        clickFirst(navPanel, "下一步");
                        assert nav.getCurrent() == 1 : "点击「下一步」后应为第 2 步, got " + nav.getCurrent();
                        clickFirst(navPanel, "下一步");
                        clickFirst(navPanel, "下一步");
                        assert nav.getCurrent() == 3 : "连点「下一步」应到第 4 步, got " + nav.getCurrent();
                        clickFirst(navPanel, "下一步");
                        assert nav.getCurrent() == 3 : "末步再点「下一步」不得越界, got " + nav.getCurrent();
                        clickFirst(navPanel, "上一步");
                        assert nav.getCurrent() == 2 : "点击「上一步」后应为第 3 步, got " + nav.getCurrent();

                        // 离屏绘制四种，验证不抛异常
                        paintTo(basic, 480, 60);
                        paintTo(status, 480, 60);
                        paintTo(icon, 480, 60);
                        paintTo(simple, 480, simple.getPreferredSize().height);
                        paintTo(nav, 480, nav.getPreferredSize().height);

                        jf.dispose();
                    } catch (Throwable t) { err[0] = t; }
                }
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstStepsDemo self-check OK");
    }

    /** 在容器树里找到文案匹配的第一个 AstButton 并触发一次点击。 */
    private static void clickFirst(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof AstButton && text.equals(((AstButton) c).getText())) {
                ((AstButton) c).doClick();
                return;
            }
            if (c instanceof Container) {
                clickFirst((Container) c, text);
            }
        }
    }

    private static void paintTo(AstSteps c, int w, int h) {
        c.setBounds(0, 0, w, h);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        try { c.paint(g); } finally { g.dispose(); }
    }
}
