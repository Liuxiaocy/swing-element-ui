package org.swelement.demo;

import org.swelement.core.Animator;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstCircularProgress;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * AstCircularProgress 综合 Demo — 环形进度（确定态角度插值 + 不确定态旋转弧）。
 *
 * 交互提示：
 *  - 静态排展示确定态 0 / 25 / 50 / 75 / 100 与不确定态（goLoop 旋转弧段）对比。
 *  - 「动态环」：+10 / −10 / 重置 按钮驱动 300ms 角度插值动画（可中断续接）；
 *    「不确定态」按钮在确定/不确定间切换（关闭后弧段从当前相位续接回目标进度）。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）观察弧段/轨道配色。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstCircularProgressDemo --selfcheck}
 * 会程序化断言值语义（钳制 / 尺寸 API / 参数校验异常）、确定态角度（禁动画同步落值后
 * 离屏渲染主色像素量随值单调）、不确定态开关与绘制分支、element-mac 跨主题，
 * 逐条断言后打印 OK。
 */
public class AstCircularProgressDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstCircularProgress Demo — 环形进度");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 静态排：确定态各值 + 不确定态对比
        JPanel staticRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        staticRow.setOpaque(false);
        int[] values = { 0, 25, 50, 75, 100 };
        for (final int v : values) {
            AstCircularProgress cp = new AstCircularProgress();
            cp.setValue(v);
            JLabel lb = new JLabel(String.valueOf(v));
            lb.setForeground(new Color(0x606266));
            JPanel cell = new JPanel(new BorderLayout(0, 2));
            cell.setOpaque(false);
            cell.add(cp, BorderLayout.CENTER);
            lb.setHorizontalAlignment(SwingConstants.CENTER);
            cell.add(lb, BorderLayout.SOUTH);
            staticRow.add(cell);
        }
        JPanel indCell = new JPanel(new BorderLayout(0, 2));
        indCell.setOpaque(false);
        AstCircularProgress ind = new AstCircularProgress();
        ind.setIndeterminate(true);
        indCell.add(ind, BorderLayout.CENTER);
        JLabel indLb = new JLabel("indeterminate");
        indLb.setHorizontalAlignment(SwingConstants.CENTER);
        indLb.setForeground(new Color(0x606266));
        indCell.add(indLb, BorderLayout.SOUTH);
        staticRow.add(indCell);

        // 动态环：+10 / −10 / 重置 / 不确定态切换
        final AstCircularProgress dyn = new AstCircularProgress();
        dyn.setDiameter(64);
        dyn.setStroke(6);
        final JLabel echo = new JLabel("当前进度：0%");
        echo.setForeground(new Color(0x606266));
        final AstCircularProgress indDyn = ind; // 复用静态排的不确定环做切换演示
        JButton plus = new JButton("+10");
        JButton minus = new JButton("−10");
        JButton reset = new JButton("重置");
        final JButton toggleInd = new JButton("切换不确定态");
        java.awt.event.ActionListener act = new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Object src = e.getSource();
                if (src == plus) dyn.setValue(Math.min(100, dyn.getValue() + 10));
                else if (src == minus) dyn.setValue(Math.max(0, dyn.getValue() - 10));
                else if (src == reset) dyn.setValue(0);
                else if (src == toggleInd) indDyn.setIndeterminate(!indDyn.isIndeterminate());
                echo.setText("当前进度：" + dyn.getValue() + "%"
                        + (indDyn.isIndeterminate() ? "（不确定环运行中）" : ""));
                System.out.println("[AstCircularProgressDemo] dyn.value=" + dyn.getValue()
                        + " indeterminate=" + indDyn.isIndeterminate());
            }
        };
        plus.addActionListener(act);
        minus.addActionListener(act);
        reset.addActionListener(act);
        toggleInd.addActionListener(act);

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(staticRow, gc);
        JPanel dynRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        dynRow.setOpaque(false);
        dynRow.add(new JLabel("动态环："));
        dynRow.add(dyn);
        dynRow.add(plus);
        dynRow.add(minus);
        dynRow.add(reset);
        dynRow.add(toggleInd);
        dynRow.add(echo);
        gc.gridy = 2; root.add(dynRow, gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>说明：确定态弧段从 12 点钟方向顺时针"
            + "按角度插值（300ms easeOut，可中断续接）；不确定态以 goLoop 循环旋转一段固定弧。"
            + "弧段取主题 primary、轨道取 borderLight。顶部按钮切换主题观察配色。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 3; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(720, 320);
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
     * 程序化断言（公开 API + 离屏绘制）：
     * ① 值语义：初始 0 / 确定态、超范围钳制、首选尺寸跟随直径；
     * ② 确定态角度（禁动画同步落值）+ 绘制级：value=25 的主色像素量显著少于 value=100，
     *    value=0 无主色像素；
     * ③ 不确定态：setIndeterminate 开关语义（isIndeterminate 往返、关闭后回确定态），
     *    开启态离屏渲染存在主色弧段；
     * ④ 参数校验：setDiameter(<16) / setStroke 越界抛 IllegalArgumentException，
     *    合法值生效（getDiameter / getStroke 读回）；
     * ⑤ element-mac / element-mac-dark 跨主题绘制分支 + 现场恢复 + 收尾停环。
     */
    static void selfCheck() {
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        AstCircularProgress cp = new AstCircularProgress();

                        // ---- ① 值语义 ----
                        assert cp.getValue() == 0 : "初始值应为 0";
                        assert !cp.isIndeterminate() : "初始应为确定态";
                        assert cp.getPreferredSize().width == 44 : "默认首选 44×44, got "
                                + cp.getPreferredSize();
                        cp.setValue(150);
                        assert cp.getValue() == 100 : "超上限应钳制为 100";
                        cp.setValue(-5);
                        assert cp.getValue() == 0 : "负值应钳制为 0";

                        // ---- ② 确定态角度 + 绘制级 ----
                        boolean prevAnim = Animator.isAnimationsEnabled();
                        Color primary;
                        int p0, p25, p100;
                        try {
                            Animator.setAnimationsEnabled(false); // goTo 同步落终值，像素确定性
                            cp.setSize(cp.getPreferredSize());
                            cp.setValue(0);
                            BufferedImage b0 = render(cp);
                            p0 = countPrimary(b0);
                            cp.setValue(25);
                            BufferedImage b25 = render(cp);
                            p25 = countPrimary(b25);
                            cp.setValue(100);
                            BufferedImage b100 = render(cp);
                            p100 = countPrimary(b100);
                            primary = ThemeManager.getCurrent().getPrimary();
                        } finally {
                            Animator.setAnimationsEnabled(prevAnim);
                        }
                        assert p0 == 0 : "value=0 不应出现主色弧段像素, got " + p0;
                        assert p25 > 0 : "value=25 应有主色弧段";
                        assert p100 > p25 * 2 : "value=100 主色像素应显著多于 25, p25=" + p25
                                + " p100=" + p100;

                        // ---- ③ 不确定态 ----
                        cp.setValue(60);
                        cp.setIndeterminate(true);
                        assert cp.isIndeterminate() : "isIndeterminate 应为 true";
                        BufferedImage bInd = render(cp);
                        assert countPrimary(bInd) > 0 : "不确定态应绘制旋转弧段";
                        cp.setIndeterminate(true); // 幂等
                        assert cp.isIndeterminate() : "重复开启不改变状态";
                        cp.setIndeterminate(false);
                        assert !cp.isIndeterminate() : "关闭后应回确定态";
                        assert cp.getValue() == 60 : "关闭后目标值应保留";

                        // ---- ④ 参数校验 ----
                        boolean threw = false;
                        try { cp.setDiameter(15); } catch (IllegalArgumentException iae) { threw = true; }
                        assert threw : "setDiameter(<16) 应抛异常";
                        cp.setDiameter(64);
                        assert cp.getDiameter() == 64
                                && cp.getPreferredSize().width == 68 : "setDiameter(64) 生效";
                        threw = false;
                        try { cp.setStroke(0); } catch (IllegalArgumentException iae) { threw = true; }
                        assert threw : "setStroke(0) 应抛异常";
                        threw = false;
                        try { cp.setStroke(33); } catch (IllegalArgumentException iae) { threw = true; }
                        assert threw : "setStroke(>diameter/2) 应抛异常";
                        cp.setStroke(6);
                        assert cp.getStroke() == 6 : "setStroke(6) 生效";

                        // ---- ⑤ 跨主题绘制分支 + 现场恢复 ----
                        String saved = ThemeManager.getCurrent().getName();
                        try {
                            cp.setDiameter(40); // 恢复默认
                            ThemeManager.setCurrent("element-mac");
                            cp.setValue(70);
                            paintQuiet(cp);
                            ThemeManager.setCurrent("element-mac-dark");
                            paintQuiet(cp);
                        } finally {
                            cp.setIndeterminate(false); // 收尾停环，Swing Timer 不滞留
                            if (!ThemeManager.getCurrent().getName().equals(saved)) {
                                ThemeManager.setCurrent(saved);
                            }
                        }
                        assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";
                        assert primary != null : "primary 取样成功";
                    } catch (Throwable t) { err[0] = t; }
                }
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstCircularProgressDemo self-check OK");
    }

    /** 离屏渲染。 */
    private static BufferedImage render(AstCircularProgress cp) {
        BufferedImage bi = new BufferedImage(Math.max(1, cp.getWidth()),
                Math.max(1, cp.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { cp.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 只断言渲染不抛异常的绘制（跨主题分支）。 */
    private static void paintQuiet(AstCircularProgress cp) {
        render(cp);
    }

    /** 统计接近当前主题主色且不透明的像素数（弧段，抗锯齿按容差计入）。 */
    private static int countPrimary(BufferedImage img) {
        // 弧段实际绘制色为 arcInk 派生色（WCAG 1.4.11 非文字 ≥3.0），匹配同步派生公式
        Color arcRef = ElementTheme.composite(ThemeManager.getCurrent().getBorderLight(),
                ThemeManager.getCurrent().getFillBlank());
        Color p = ElementTheme.ensureContrast(ThemeManager.getCurrent().getPrimary(), arcRef, 3.0f);
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - p.getRed()) <= 30 && Math.abs(g - p.getGreen()) <= 30
                        && Math.abs(b - p.getBlue()) <= 30) n++;
            }
        return n;
    }
}
