package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * AstFloatField 综合 Demo — 浮动 label 单行输入框。
 *
 * 交互提示：
 *  - 三例对比：正常态 / 错误态（红描边 + 底部红字）/ 带前导图标。
 *  - 空且未聚焦时 label 垂直居中占位；获得焦点或已有内容时 label 上浮到顶部并缩小字号
 *    （150ms 动画）；点击组件任意区域聚焦输入框。
 *  - 「错误态切换」按钮切换邮箱示例字段的错误态（setError ↔ clearError，首选高度随之
 *    44 ↔ 60）。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstFloatFieldDemo --selfcheck}
 * 会断言文本 / 占位 / 图标 API 往返、错误态高度与像素（红描边 + 红字）、
 * 错误态往返（setError 显示 → setError(null) 消失 → 再 setError 再显示）、
 * demo 切换逻辑（toggleErrorState）往返、
 * setText 后 label 浮起态（离屏像素：顶部 label 行出现、回落消失）、
 * clearError 复原，最后离屏绘制（默认主题 + element-mac 分支）并打印 OK。
 */
public class AstFloatFieldDemo {

    /** 邮箱示例字段的演示文本。 */
    private static final String DEMO_EMAIL_TEXT = "not-an-email";
    /** 邮箱示例字段的错误文案。 */
    private static final String DEMO_ERROR_TEXT = "邮箱格式不正确";
    /** 示例字段宽度。 */
    private static final int DEMO_W = 260;
    /** 无错误态高度（组件首选高）。 */
    private static final int DEMO_H = 44;
    /** 错误态高度（组件首选高 + 错误行 16）。 */
    private static final int DEMO_H_ERROR = 60;

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstFloatField Demo — 浮动 label 输入框");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 例 1：正常态
        final AstFloatField normal = new AstFloatField("用户名");
        normal.setPreferredSize(new Dimension(DEMO_W, DEMO_H));

        // 例 2：错误态（初始即展示；「切换错误态」按钮切换本字段的错误态）
        final AstFloatField error = new AstFloatField("邮箱");
        error.setText(DEMO_EMAIL_TEXT);
        error.setError(DEMO_ERROR_TEXT);
        error.setPreferredSize(new Dimension(DEMO_W, DEMO_H_ERROR));

        // 例 3：带前导图标
        AstFloatField withIcon = new AstFloatField("搜索");
        withIcon.setLeadingIcon(AstIcon.Type.SEARCH);
        withIcon.setPreferredSize(new Dimension(DEMO_W, DEMO_H));

        // 错误态切换演示：切换邮箱示例字段的错误态
        // （缺陷修复：此前按钮接在「用户名」字段上，邮箱字段的错误红字成了常显摆设，
        //   按钮点了没有可见反馈；同时被切换字段的首选高度须随错误态 44↔60，
        //   否则错误行被固定首选高裁掉——红字"设了看不见"。）
        final JButton toggle = new JButton("切换错误态");
        toggle.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                toggleErrorState(error);
            }
        });

        JPanel themeBar = themeBar();

        JPanel fields = new JPanel();
        fields.setOpaque(false);
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        normal.setAlignmentX(Component.LEFT_ALIGNMENT);
        error.setAlignmentX(Component.LEFT_ALIGNMENT);
        withIcon.setAlignmentX(Component.LEFT_ALIGNMENT);
        fields.add(normal);
        fields.add(Box.createVerticalStrut(10));
        fields.add(error);
        fields.add(Box.createVerticalStrut(10));
        fields.add(withIcon);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(fields, gc);
        gc.gridy = 2; root.add(toggle, gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：点击输入框聚焦 —— 空字段时 label "
            + "居中占位，聚焦或输入内容后 label <b>上浮缩小</b>；错误态为红描边 + 底部红字。"
            + "「切换错误态」按钮演示 setError / clearError。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 3; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(720, 360);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    /**
     * 切换示例字段的错误态：无错误 → 设错误文案（首选高度 44→60，错误行可见）；
     * 有错误 → clearError（高度 60→44）。供「切换错误态」按钮与自检共用同一逻辑。
     *
     * @param field 目标示例字段
     */
    static void toggleErrorState(final AstFloatField field) {
        if (field.getError() == null) {
            field.setText(DEMO_EMAIL_TEXT);
            field.setError(DEMO_ERROR_TEXT);
            field.setPreferredSize(new Dimension(DEMO_W, DEMO_H_ERROR));
        } else {
            field.clearError();
            field.setPreferredSize(new Dimension(DEMO_W, DEMO_H));
        }
        // setPreferredSize 不触发上层重排，须显式 revalidate 让错误行高度生效/回缩
        field.revalidate();
        field.repaint();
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
     * 程序化驱动并逐条断言（公开 API + 离屏像素）。
     * <p>全部 Swing 操作在 EDT 上执行（{@link SwingUtilities#invokeAndWait}）；
     * ③ 的浮动动画以全局动画开关直落终值，无需等待时钟。</p>
     * <p>断言项：① 文本 / 占位 / 图标 API 往返；② 错误态（首选高度 +16、getError、红描边 + 底部红字
     * 像素、clearError 复原）；③ setText 后 label 浮起（顶部 label 行 y∈[3,10] 出现深色
     * 文字像素），setText("") 后回落（该带内无像素）；④ 离屏绘制不抛异常
     * （默认主题 + element-mac 分支）。</p>
     */
    static void selfCheck() {
        // Swing 单线程模型：组件创建/属性读写/离屏绘制/主题切换全部收在 EDT 上执行
        // （原先在 main 线程直接操作 Swing，属线程不安全用法）。
        // 动画用全局开关直落终值替代"等 150ms 落定"，断言确定性且无需阻塞 EDT。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() { selfCheckOnEdt(); }
            });
        } catch (Exception e) {
            throw new RuntimeException("AstFloatFieldDemo selfCheck 调度到 EDT 失败", e);
        }
        System.out.println("AstFloatFieldDemo self-check OK");
    }

    /** 自检主体，必须在 EDT 上执行。 */
    private static void selfCheckOnEdt() {
        // ---- ① API 往返 ----
        AstFloatField f = new AstFloatField("用户名");
        assert "用户名".equals(f.getPlaceholder()) : "getPlaceholder 应回读";
        assert f.getText().isEmpty() : "初始文本应为空";
        f.setText("hello");
        assert "hello".equals(f.getText()) : "setText/getText 应往返";
        f.setText(null);
        assert f.getText().isEmpty() : "setText(null) 应视为空串";
        f.setLeadingIcon(AstIcon.Type.USER);
        assert f.getLeadingIcon() == AstIcon.Type.USER : "setLeadingIcon/getLeadingIcon 应往返";
        f.setLeadingIcon(null);
        assert f.getLeadingIcon() == null : "移除图标后应读回 null";

        // ---- ② 错误态 ----
        assert f.getPreferredSize().height == 44 : "无错误首选高应为 44, got " + f.getPreferredSize().height;
        f.setError("必填项");
        assert "必填项".equals(f.getError()) : "getError 应回读错误文字";
        assert f.getPreferredSize().height == 60 : "错误态首选高应为 44+16=60, got " + f.getPreferredSize().height;
        f.setSize(240, 60);
        BufferedImage ei = snap(f);
        int[] top = rgb(ei, f.getWidth() / 2, 0);
        assert top[0] > top[1] + 40 && top[0] > top[2] + 40
                : "错误态边框应为红描边, got rgb=" + top[0] + "," + top[1] + "," + top[2];
        assert hasRedPixelInRow(ei, 44) : "错误态底部应有红字像素";
        f.clearError();
        assert f.getError() == null && f.getPreferredSize().height == 44 : "clearError 应复原高度与错误文字";

        // ---- ②b 错误态往返（缺陷修复回归）：setError 显示 → setError(null) 消失 → 再 setError 再显示 ----
        f.setSize(240, 60); // 固定 60 高画布：错误行区域存在，红字"消失"断言才非空转
        f.setError("bad");
        BufferedImage rt1 = snap(f);
        assert hasRedPixelInRow(rt1, 44) : "setError 后底部红字应显示";
        int[] rb1 = rgb(rt1, f.getWidth() / 2, 0);
        assert rb1[0] > rb1[1] + 40 && rb1[0] > rb1[2] + 40 : "setError 后描边应为红";
        f.setError(null); // 与 clearError 等价的清除路径
        assert f.getError() == null && f.getPreferredSize().height == 44 : "setError(null) 应清除错误态";
        BufferedImage rt2 = snap(f);
        assert !hasRedPixelInRow(rt2, 44) : "setError(null) 后底部红字应消失";
        int[] rb2 = rgb(rt2, f.getWidth() / 2, 0);
        assert !(rb2[0] > rb2[1] + 40 && rb2[0] > rb2[2] + 40) : "setError(null) 后描边不应为红";
        f.setError("bad2");
        BufferedImage rt3 = snap(f);
        assert hasRedPixelInRow(rt3, 44) : "再次 setError 后底部红字应再次显示";
        f.clearError();
        f.setSize(240, 44);

        // ---- ②c demo 切换逻辑往返（缺陷修复回归：切换按钮必须真正切换示例字段错误态）----
        AstFloatField demo = new AstFloatField("邮箱");
        demo.setText(DEMO_EMAIL_TEXT);
        demo.setError(DEMO_ERROR_TEXT);
        demo.setPreferredSize(new Dimension(DEMO_W, DEMO_H_ERROR));
        assert DEMO_ERROR_TEXT.equals(demo.getError()) : "前提：初始错误态";
        toggleErrorState(demo);
        assert demo.getError() == null && demo.getPreferredSize().height == DEMO_H
                : "第一次切换应清错并回缩 44, got " + demo.getError() + "/" + demo.getPreferredSize().height;
        toggleErrorState(demo);
        assert DEMO_ERROR_TEXT.equals(demo.getError()) && demo.getPreferredSize().height == DEMO_H_ERROR
                : "第二次切换应恢复错误与 60";

        // ---- ③ setText 后 label 浮起（禁用全局动画 → goTo 直落终值，像素断言无需等时钟）----
        f.setSize(240, 44);
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // 空且未聚焦：label 居中占位，顶部带 y∈[3,10] 不应有 label 文字像素
            BufferedImage idle = snap(f);
            assert !hasDarkPixelInBand(idle, 3, 10) : "空且未聚焦时顶部带不应有 label 像素（居中占位）";
            f.setText("abc"); // 有内容 → label 保持浮起
            BufferedImage floated = snap(f);
            assert hasDarkPixelInBand(floated, 3, 10) : "setText 后 label 应浮起（顶部带 y∈[3,10] 应有文字像素）";
            f.setText(""); // 清空（未聚焦）→ 回落
            BufferedImage collapsed = snap(f);
            assert !hasDarkPixelInBand(collapsed, 3, 10) : "清空且未聚焦后 label 应回落居中";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ④ 离屏绘制不抛异常（默认主题 + element-mac 分支）----
        paint(f);
        String saved = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-mac");
            paint(f);
            ThemeManager.setCurrent("element-mac-dark");
            paint(f);
        } finally {
            if (!ThemeManager.getCurrent().getName().equals(saved)) {
                ThemeManager.setCurrent(saved);
            }
        }
        assert saved.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";
    }

    // ===================== 自检辅助 =====================

    private static BufferedImage snap(JComponent c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private static void paint(JComponent c) {
        snap(c);
    }

    private static int[] rgb(BufferedImage bi, int x, int y) {
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    /** 错误文字行（y 从 ERROR 行起点到末尾）内是否存在红系像素。 */
    private static boolean hasRedPixelInRow(BufferedImage bi, int y0) {
        for (int x = 12; x < Math.min(bi.getWidth(), 12 + 80); x++) {
            for (int y = y0 + 2; y < Math.min(bi.getHeight(), y0 + 16); y++) {
                int[] c = rgb(bi, x, y);
                if (c[0] > c[1] + 40 && c[0] > c[2] + 40) return true;
            }
        }
        return false;
    }

    /** 横带 y∈[y0,y1) 内（x 从 PAD_X 起的 label 区域）是否存在深色文字像素。 */
    private static boolean hasDarkPixelInBand(BufferedImage bi, int y0, int y1) {
        for (int x = 12; x < Math.min(bi.getWidth(), 12 + 120); x++) {
            for (int y = y0; y < Math.min(y1, bi.getHeight()); y++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                if (a > 40 && r < 160 && g < 160 && b < 160) return true;
            }
        }
        return false;
    }
}
