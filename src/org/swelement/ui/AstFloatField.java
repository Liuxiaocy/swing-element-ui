package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * 浮动 label 单行输入框 — Material 浮动 label 惯例的 mac 语境落地（mac 批 4 第二批）。
 *
 * <p>无焦点且无内容时，label 以正常字号垂直居中占位显示（灰色）；获得焦点或已有内容时，
 * label 上浮到顶部并缩小字号（y + 字号双通道插值，150ms，走 {@code anim.goTo} 中断续接，
 * 快速点击进出不闪回重播）。错误态 {@code setError(String)} 底部红字 + 红描边（danger 系）。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>{@code getText()} / {@code setText(String)}：文本读写</li>
 *   <li>{@code setPlaceholder(String)}：设置浮动 label 文字</li>
 *   <li>{@code setLeadingIcon(AstIcon.Type)}：前导图标（静态装饰，颜色随主题 token）</li>
 *   <li>{@code setError(String)} / {@code clearError()}：错误态（红描边 + 底部红字，
 *       组件首选高度自动增加一行错误文字空间）</li>
 *   <li>点击组件任意区域（含 label 占位区）聚焦输入框</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstFloatField f = new AstFloatField("用户名");
 * f.setLeadingIcon(AstIcon.Type.USER);
 * f.setError("用户名不能为空");
 * }</pre>
 *
 * <p>结构照库内模式：{@link AstAbstractComponent} 子类 + 内嵌 {@link JTextField} + 自绘
 * 边框/label 层 + theme() token 取色 + AnimationManager + selfCheck + main。
 * 高 44px（label 浮起后 label 行 + 输入行双行空间），mac 6px 圆角。
 * <p><b>S-5 豁免声明</b>：44px 为浮动标签字段（含 label 行）的<b>独立规格</b>，不纳入
 * 普通输入家族的 40/32/28 三档高度体系（评审报告明示「default 44 可作为独立规格，需文档明示」）。</p>
 */
public class AstFloatField extends AstAbstractComponent {

    /** 组件总高（label 行 + 输入行双行空间） */
    static final int HEIGHT = 44;
    /** 浮起后 label 占据的顶部行高 */
    static final int LABEL_ROW = 20;
    /** 输入行高（HEIGHT - LABEL_ROW） */
    static final int FIELD_ROW = HEIGHT - LABEL_ROW;
    /** 水平内边距 */
    static final int PAD_X = 12;
    /** 圆角半径：S-6 控件档收敛 6→4（与输入家族半径 4px 对齐；arc=直径语义绘制为 RADIUS*2） */
    static final int RADIUS = 4;
    /** 错误文字行高（setError 后首选高度增量） */
    static final int ERROR_ROW = 16;
    /** label 待机字号（主题 base 档 16） */
    float fontIdleSize() { return theme().getFontBase().getSize2D(); }
    /** label 浮起字号（主题 small 档 14） */
    float fontFloatSize() { return theme().getFontSmall().getSize2D(); }
    /** 浮动动画时长（ms） */
    static final int FLOAT_MS = 150;
    /** 前导图标尺寸 */
    static final int ICON_SIZE = 16;
    /** 图标与文字间距 */
    static final int ICON_GAP = 6;

    /** 浮动动画通道名 */
    private static final String FLOAT = "float";

    /** 内嵌输入框（占据下部输入行） */
    private final JTextField field;
    /** 浮动 label 文字 */
    private String placeholder;
    /** 前导图标类型，null = 无 */
    private AstIcon.Type leadingIcon;
    /** 错误文字，null = 无错误态 */
    private String error;
    /** 焦点标记（跟随 field 焦点） */
    private boolean focused;
    /** 鼠标悬停（评审批 D：hover 边框反馈，原无任何 hover 视觉）。 */
    private boolean hovering;

    /**
     * 构造浮动 label 输入框。
     *
     * @param placeholder 浮动 label 文字
     */
    public AstFloatField(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        setLayout(null);
        field = new JTextField();
        field.setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder());
        field.setFont(theme().getFontSmall());
        field.setForeground(theme().getTextPrimary());
        field.setCaretColor(theme().getTextPrimary());
        add(field);

        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateFloat(); }
            public void removeUpdate(DocumentEvent e) { updateFloat(); }
            public void changedUpdate(DocumentEvent e) { updateFloat(); }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { applyFocus(true); }
            @Override public void focusLost(FocusEvent e) { applyFocus(false); }
        });
        // 点击组件任意区域（label 占位 / 边框空白）聚焦输入框
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hovering = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hovering = false; repaint(); }
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled()) field.requestFocusInWindow();
            }
        });
    }

    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(FLOAT, FLOAT_MS, Easing::easeInOut);
    }

    // ==================== 公开 API ====================

    /**
     * 获取输入文本。
     *
     * @return 输入框中的文本
     */
    public String getText() { return field.getText(); }

    /**
     * 设置输入文本（有内容时 label 自动保持浮动）。
     *
     * @param t 要设置的文本，null 视为空串
     */
    public void setText(String t) { field.setText(t == null ? "" : t); }

    /**
     * 设置浮动 label 文字。
     *
     * @param placeholder label 文字，null 视为空串
     */
    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        repaint();
    }

    /**
     * 获取浮动 label 文字。
     *
     * @return label 文字
     */
    public String getPlaceholder() { return placeholder; }

    /**
     * 设置前导图标（输入行左侧静态装饰）。传 null 移除。
     *
     * @param iconType AstIcon 类型枚举，null 表示无图标
     */
    public void setLeadingIcon(AstIcon.Type iconType) {
        this.leadingIcon = iconType;
        layoutField();
        repaint();
    }

    /**
     * 获取前导图标类型。
     *
     * @return 图标类型，无图标时为 null
     */
    public AstIcon.Type getLeadingIcon() { return leadingIcon; }

    /**
     * 进入错误态：红描边 + 底部红字，首选高度增加 {@link #ERROR_ROW}。
     *
     * @param message 错误文字，null 或空串清除错误态
     */
    public void setError(String message) {
        this.error = (message == null || message.isEmpty()) ? null : message;
        revalidate();
        repaint();
    }

    /** 清除错误态。 */
    public void clearError() { setError(null); }

    /**
     * 获取当前错误文字。
     *
     * @return 错误文字，无错误态时为 null
     */
    public String getError() { return error; }

    /**
     * 设置启用/禁用状态。禁用时输入框不可编辑、文字/label 灰化（派生色，仍满足 AA）。
     *
     * @param enabled true 启用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        field.setEnabled(enabled);
        field.setForeground(enabled ? theme().getTextPrimary() : dimmedTextColor());
        field.setCaretColor(field.getForeground());
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int w = Math.max(super.getPreferredSize().width, 160);
        return new Dimension(w, HEIGHT + (error != null ? ERROR_ROW : 0));
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于首选高度（44，错误态 60，均不压缩）。
     * <p>本组件无布局管理器，默认最小尺寸为当前尺寸（0×0），父容器高度不足或新增组件时
     * 会被整体压扁（label 行/输入行/错误行全部错位）。这里钉住高度 = 首选高度，
     * 错误行出现/消失时最小高度随之增减。</p>
     * <p><b>实现约束</b>：高度必须直接按常量计算、不能调 {@link #getPreferredSize()} ——
     * 无 peer 且无布局管理器时 {@code java.awt.Component.preferredSize()} 会回退调用
     * <b>虚方法</b> {@code getMinimumSize()}，与任意一侧走 super 的覆盖方法互调成环
     * （StackOverflowError 实测）。{@code super.getMinimumSize()} 一侧经
     * {@code Component.minimumSize → size()} 终止，安全。</p>
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, HEIGHT + (error != null ? ERROR_ROW : 0));
    }

    // ==================== 布局与浮动状态 ====================

    @Override
    public void doLayout() {
        layoutField();
    }

    /** 摆放内嵌输入框：下部输入行，左内边距随前导图标让位。 */
    private void layoutField() {
        int left = PAD_X + (leadingIcon != null ? ICON_SIZE + ICON_GAP : 0);
        field.setBounds(left, LABEL_ROW, Math.max(0, getWidth() - left - PAD_X), FIELD_ROW);
    }

    /** 浮动目标：聚焦或有内容 → 1（浮起），否则 0（居中占位）。 */
    private void updateFloat() {
        float target = (focused || !field.getText().isEmpty()) ? 1f : 0f;
        anim.goTo(FLOAT, target);
    }

    /**
     * 应用焦点变化并驱动浮动动画。包私有：真实焦点事件由 field 监听器转入本方法；
     * 自检经此驱动浮动状态（合成 FocusEvent 不进入 AWT 分发管线，无法直接派发）。
     *
     * @param gained true = 获得焦点
     */
    void applyFocus(boolean gained) {
        focused = gained;
        updateFloat();
    }

    /** 浮动动画进度 [0,1]（0 = 居中占位，1 = 顶部浮起）。包私有：自检断言用。 */
    float floatProgress() { return anim.getProgress(FLOAT); }

    /** label 当前基线 y：y + 字号随浮动进度插值。包私有：自检「动画后位置断言」用。 */
    float labelBaselineY() {
        float p = floatProgress();
        Font idleF = theme().getFontBase();
        Font floatF = theme().getFontSmall();
        float idleBaseline = (HEIGHT - fmHeight(idleF)) / 2f + fmAscent(idleF);
        float floatBaseline = (LABEL_ROW - fmHeight(floatF)) / 2f + fmAscent(floatF);
        return idleBaseline + (floatBaseline - idleBaseline) * p;
    }

    /** label 当前字号：base 档 16 → small 档 14 插值。包私有：自检字号插值断言用。 */
    float labelFontSize() {
        return fontIdleSize() + (fontFloatSize() - fontIdleSize()) * floatProgress();
    }

    /** 输入框文本左缘 x（label 与之对齐）。包私有：自检几何断言用。 */
    int textLeftX() {
        return PAD_X + (leadingIcon != null ? ICON_SIZE + ICON_GAP : 0);
    }

    private static int fmHeight(Font f) {
        return new JLabel().getFontMetrics(f).getHeight();
    }

    private static int fmAscent(Font f) {
        return new JLabel().getFontMetrics(f).getAscent();
    }

    // ==================== 色彩派生 ====================

    /**
     * 不透明底色上叠加半透明色的合成结果（供绘制对照与对比度断言）。
     * 包私有：自检用同一公式断言，避免「绘制与断言两套算法」漂移。
     */
    static Color composite(Color overlay, Color base) {
        float a = overlay.getAlpha() / 255f;
        int r = Math.round(overlay.getRed() * a + base.getRed() * (1 - a));
        int g = Math.round(overlay.getGreen() * a + base.getGreen() * (1 - a));
        int b = Math.round(overlay.getBlue() * a + base.getBlue() * (1 - a));
        return new Color(r, g, b);
    }

    /**
     * label 占位灰：文字主色在 fillBlank 上的合成色向底色淡出 30% 派生。
     * 不直接用 getTextPlaceholder —— 该 token 对 fillBlank 远低于 WCAG AA
     * （light #C0C4CC 对白 ≈ 1.6:1），按规范任何状态文字须 ≥ 4.5:1，故按主题派生。
     */
    private Color dimmedTextColor() {
        Color bg = theme().getFillBlank();
        return lerp(composite(theme().getTextPrimary(), bg), bg, 0.30f);
    }

    /** 图标色：getTextRegular token（各主题对 fillBlank 均 ≥ 4.5:1）。 */
    private Color iconColor() { return theme().getTextRegular(); }

    /**
     * 错误文字色：danger token 对 fillBlank 不满足 AA（light #F56C6C 对白 ≈ 2.9:1，
     * mac-dark 对 #282828 ≈ 4.3:1），故按背景派生——「danger 向黑压暗 35%」与
     * 「danger 向白提亮 15%」两候选中取对比度更高者（各主题自检断言 ≥ 4.5:1）。
     */
    private Color errorTextColor() {
        Color bg = theme().getFillBlank();
        Color darker = lerp(theme().getDanger(), Color.BLACK, 0.35f);
        Color lighter = lerp(theme().getDanger(), Color.WHITE, 0.15f);
        return contrastRatio(darker, bg) >= contrastRatio(lighter, bg) ? darker : lighter;
    }

    /** 边框色：错误态 danger 派生红描边；否则 base→焦点 ink 随焦点插值，
     *  hover 未聚焦时插值到 focusInk 50%（评审批 D：补 hover 反馈，同 AstInput 家族边框变色语言）。 */
    private Color borderColor() {
        if (error != null) return errorInk();
        if (!isEnabled()) return theme().getBorderBase();
        float t = focusProgress();
        if (hovering && t < 0.5f) t = 0.5f;
        return lerp(theme().getBorderBase(), focusInk(), t);
    }

    /**
     * 焦点描边 ink：primary 派生到对白底 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>2px 描边是焦点状态图形载体；底面为 fillBlank。
     * 禁用描边 borderBase 豁免（WCAG 不要求禁用控件）。</p>
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /** 错误描边 ink：danger 派生到对白底 ≥3.0:1（light danger 对白仅 2.90）。 */
    private Color errorInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    /** 焦点进度（field 焦点 → 1）。 */
    private float focusProgress() { return focused ? 1f : 0f; }

    /** hover 边框插值目标：borderBase lerp 到 focusInk 50%（评审批 D，供 selfCheck 断言）。 */
    static float HOVER_LERP_T = 0.5f;

    // ==================== 绘制 ====================

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            // 底（fillBlank 圆角矩形，仅边框区高度，不含错误文字行）
            Shape shape = new RoundRectangle2D.Float(0, 0, w - 1, HEIGHT - 1, RADIUS * 2f, RADIUS * 2f);
            g2.setColor(theme().getFillBlank());
            g2.fill(shape);

            // 前导图标（输入行垂直居中）
            if (leadingIcon != null) {
                int iy = LABEL_ROW + (FIELD_ROW - ICON_SIZE) / 2;
                Graphics2D gi = (Graphics2D) g2.create();
                gi.translate(PAD_X, iy);
                AstIcon.paintIcon(gi, leadingIcon, isEnabled() ? iconColor() : dimmedTextColor(),
                        ICON_SIZE, 0f);
                gi.dispose();
            }

            // 浮动 label：y + 字号随进度插值；占位灰（任何状态 ≥ 4.5:1）
            float p = floatProgress();
            Font labelFont = theme().getFontBase().deriveFont(labelFontSize());
            g2.setFont(labelFont);
            g2.setColor(dimmedTextColor());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(placeholder, textLeftX(), labelBaselineY());

            // 边框：错误红描边；禁用 borderBase；否则 base→primary 随焦点
            g2.setColor(borderColor());
            g2.setStroke(new BasicStroke(focused && error == null ? 2f : 1f));
            g2.draw(shape);
            if (focused && error == null) {
                // 焦点淡环（primary 半透明外圈，AstInput 同款）
                Color pr = theme().getPrimary();
                g2.setColor(new Color(pr.getRed(), pr.getGreen(), pr.getBlue(), 50));
                g2.setStroke(new BasicStroke(4f));
                g2.draw(shape);
            }

            // 错误文字（底部红字，位于边框下方 ERROR_ROW 行内）
            if (error != null) {
                g2.setFont(theme().getFontSmall());
                g2.setColor(errorTextColor());
                FontMetrics efm = g2.getFontMetrics();
                g2.drawString(error, PAD_X, HEIGHT + (ERROR_ROW - efm.getHeight()) / 2f + efm.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    /** 主题切换：刷新输入框字体 token 并重绘。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        field.setFont(newTheme.getFontSmall());
        field.setForeground(isEnabled() ? newTheme.getTextPrimary() : dimmedTextColor());
        revalidate();
        repaint();
    }

    // ==================== 自检 ====================

    /**
     * 自检（六组断言 + 对比度矩阵 + 主题分支）：
     * ① API 契约（setText/getText、setPlaceholder、setLeadingIcon 让位）；
     * ② 空 + 未聚焦 label 居中（进度 0、基线 = 居中基线）；
     * ③ 聚焦上浮（FOCUS_GAINED 动画后进度 1、基线 = 浮起基线、字号缩小；失焦回落）；
     * ④ 有内容保持浮动（程序化 setText 上浮、清空回落、聚焦清空不回落）；
     * ⑤ 错误态（高度增加、红描边像素、底部红字、clearError 复原）；
     * ⑥ 对比度（label 占位灰 / 输入文字 / 图标 / 错误文字 / 禁用 × 默认主题 +
     *    element-mac-dark 分支）。
     */
    @Override
    protected void selfCheck() {
        // ---- 组①：API 契约 ----
        AstFloatField f = new AstFloatField("用户名");
        assert f.getPlaceholder().equals("用户名") : "getPlaceholder 应回读";
        assert f.getText().isEmpty() : "初始文本为空";
        f.setText("hello");
        assert "hello".equals(f.getText()) : "setText/getText 往返";
        f.setText(null);
        assert f.getText().isEmpty() : "setText(null) 视为空串";
        f.setPlaceholder("邮箱");
        assert f.getPlaceholder().equals("邮箱") : "setPlaceholder 生效";
        f.setLeadingIcon(AstIcon.Type.USER);
        assert f.getLeadingIcon() == AstIcon.Type.USER : "setLeadingIcon 生效";
        assert f.textLeftX() == PAD_X + ICON_SIZE + ICON_GAP : "前导图标应让位文本左缘";
        f.setLeadingIcon(null);
        assert f.textLeftX() == PAD_X : "移除图标后文本左缘复原";

        // ---- 评审批 D：hover 边框反馈（borderBase lerp 到 focusInk 50%）----
        f.hovering = true;
        f.focused = false;
        Color hoverB = f.borderColor();
        Color baseB = theme().getBorderBase();
        Color inkB = f.focusInk();
        Color expB = f.lerp(baseB, inkB, HOVER_LERP_T);
        assert hoverB.equals(expB)
                : "hover 边框应 = borderBase→focusInk 50%, expect " + expB + " got " + hoverB;
        assert !hoverB.equals(baseB) : "hover 边框必须区别于静态 borderBase";
        f.hovering = false;
        assert f.borderColor().equals(baseB) : "无 hover 无焦点时应回到 borderBase";

        // 首选尺寸：高 44（mac 双行空间），错误态 +16
        f.setSize(240, HEIGHT);
        assert f.getPreferredSize().height == HEIGHT
                : "无错误首选高 44, got " + f.getPreferredSize().height;
        f.setError("必填项");
        assert f.getPreferredSize().height == HEIGHT + ERROR_ROW
                : "错误态首选高 60, got " + f.getPreferredSize().height;
        // 最小高度不压缩（缺陷修复回归）：min.height == pref.height（错误行出现/消失同步增减）
        assert f.getMinimumSize().height == HEIGHT + ERROR_ROW
                : "错误态最小高 60, got " + f.getMinimumSize().height;
        f.clearError();
        assert f.getMinimumSize().height == HEIGHT
                : "无错误最小高 44, got " + f.getMinimumSize().height;
        sleep(300); // 组①的 setText 已驱动浮动动画，待其落定再断言位置

        // ---- 组②：空 + 未聚焦 label 居中 ----
        assert f.floatProgress() == 0f : "初始浮动进度应为 0";
        Font idleF = theme().getFontBase();
        float idleBaseline = (HEIGHT - fmHeight(idleF)) / 2f + fmAscent(idleF);
        assert Math.abs(f.labelBaselineY() - idleBaseline) < 0.01f
                : "空+未聚焦 label 应居中, got " + f.labelBaselineY() + " expect " + idleBaseline;

        // ---- 组⑤（前半）：错误态像素（居中态底上验证）----
        f.setText("");
        f.setError("必填项");
        f.setSize(240, HEIGHT + ERROR_ROW); // 错误行纳入绘制区域
        BufferedImage ei = snap(f);
        // 红描边：上边框中点像素应偏红（R 明显大于 G/B）
        int[] top = rgb(ei, f.getWidth() / 2, 0);
        assert top[0] > top[1] + 40 && top[0] > top[2] + 40
                : "错误态边框应为红描边, got " + hex(top);
        // 底部红字：错误行内应存在红系像素
        boolean redFound = false;
        for (int x = PAD_X; x < PAD_X + 60 && !redFound; x++) {
            for (int y = HEIGHT + 2; y < HEIGHT + ERROR_ROW; y++) {
                int[] px = rgb(ei, x, y);
                if (px[0] > px[1] + 40 && px[0] > px[2] + 40) { redFound = true; break; }
            }
        }
        assert redFound : "错误态底部应有红字像素";
        f.clearError();
        assert f.getError() == null && f.getPreferredSize().height == HEIGHT : "clearError 应复原高度";
        BufferedImage ci = snap(f);
        int[] topC = rgb(ci, f.getWidth() / 2, 0);
        assert !(topC[0] > topC[1] + 40 && topC[0] > topC[2] + 40) : "清除错误后描边不应为红";
        // 往返（setError 清除路径回归）：再设错误 → 红描边/底部红字恢复；setError(null) 同样清除
        f.setError("必填项");
        assert "必填项".equals(f.getError()) : "setError 应恢复错误文字";
        BufferedImage eiR = snap(f);
        int[] topR = rgb(eiR, f.getWidth() / 2, 0);
        assert topR[0] > topR[1] + 40 && topR[0] > topR[2] + 40 : "再设错误后描边应恢复红（往返）";
        boolean redTextR = false;
        for (int x = PAD_X; x < PAD_X + 60 && !redTextR; x++) {
            for (int y = HEIGHT + 2; y < HEIGHT + ERROR_ROW; y++) {
                int[] px = rgb(eiR, x, y);
                if (px[0] > px[1] + 40 && px[0] > px[2] + 40) { redTextR = true; break; }
            }
        }
        assert redTextR : "再设错误后底部红字应恢复（往返）";
        f.setError(null);
        assert f.getError() == null && f.getPreferredSize().height == HEIGHT : "setError(null) 应清除错误态";

        // ---- 组③：聚焦上浮（动画后位置断言）----
        // 合成 FocusEvent 不进入 AWT 分发管线（AWT 会过滤非真实焦点迁移），
        // 故经包私有 applyFocus 驱动与监听器相同的路径；真实焦点路径由下方窗口内点击聚焦验证。
        f.applyFocus(true);
        sleep(300); // 150ms 动画 + 余量
        assert f.floatProgress() == 1f : "聚焦后浮动进度应为 1, got " + f.floatProgress();
        Font floatF = theme().getFontSmall();
        float floatBaseline = (LABEL_ROW - fmHeight(floatF)) / 2f + fmAscent(floatF);
        assert Math.abs(f.labelBaselineY() - floatBaseline) < 0.01f
                : "聚焦后 label 基线应到顶部, got " + f.labelBaselineY() + " expect " + floatBaseline;
        assert Math.abs(f.labelFontSize() - f.fontFloatSize()) < 0.01f
                : "聚焦后 label 字号应缩小到 small 档, got " + f.labelFontSize();
        // 像素：浮起 label 顶部行有文字像素、输入行中部（居中位）无 label 像素
        BufferedImage fi = snap(f);
        assert hasDarkPixel(fi, textLeftX(), 1, LABEL_ROW - 1) : "浮起后 label 应在顶部行";
        assert !hasDarkPixel(fi, textLeftX() + 80, LABEL_ROW + 2, LABEL_ROW + 10)
                : "浮起后原居中区不应残留 label";

        // ---- 组④：有内容保持浮动 ----
        f.applyFocus(false);
        sleep(300);
        assert f.floatProgress() == 0f : "失焦且无内容应回落居中";
        f.setText("abc"); // 程序化设值（未聚焦）→ 保持浮动
        sleep(300);
        assert f.floatProgress() == 1f : "有内容 label 应保持浮动, got " + f.floatProgress();
        f.applyFocus(true);
        f.setText(""); // 聚焦中清空 → 不回落
        sleep(300);
        assert f.floatProgress() == 1f : "聚焦中清空 label 不应回落";
        f.applyFocus(false);
        sleep(300);
        assert f.floatProgress() == 0f : "失焦清空后应回落居中";

        // ---- 点击聚焦转发：需组件在已显示窗口内（requestFocusInWindow 约束）----
        final Throwable[] cerr = { null };
        try {
            final JFrame[] cfHolder = new JFrame[1];
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame cf = new JFrame("AstFloatField click SC");
                cf.getContentPane().setLayout(new FlowLayout());
                cf.getContentPane().add(f);
                cf.setSize(320, 100);
                cf.setLocation(-3000, -3000);
                cf.setVisible(true);
                cfHolder[0] = cf;
            }});
            Thread.sleep(200); // 等窗口完成显示（刚显示即点击的原生焦点请求会被拒绝）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                // 点击 label 占位区（顶部居中区）→ 焦点转入输入框
                f.dispatchEvent(new MouseEvent(f, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 30, 8, 1, false));
            }});
            // 原生焦点授予异步：轮询等待至多 1s（注意断言 f 的内嵌输入框，非外层自检实例的 field）
            JTextField fField = (JTextField) f.getComponent(0);
            boolean granted = false;
            for (int i = 0; i < 20 && !granted; i++) {
                Thread.sleep(50);
                final JTextField ff = fField;
                final boolean[] own = { false };
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    own[0] = ff.isFocusOwner();
                }});
                granted = own[0];
            }
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                cfHolder[0].getContentPane().remove(f);
                cfHolder[0].dispose();
            }});
            assert granted : "点击 label 占位区应聚焦输入框";
        } catch (Throwable t) { cerr[0] = t; }
        if (cerr[0] != null) throw new RuntimeException("点击聚焦自检异常", cerr[0]);

        // ---- 组⑥：对比度矩阵（默认主题）----
        Color bg = theme().getFillBlank();
        assertContrast(dimmedTextColor(), bg, "AstFloatField label/idle");
        assertContrast(theme().getTextPrimary(), bg, "AstFloatField input-text");
        assertContrast(iconColor(), bg, "AstFloatField icon");
        assertContrast(errorTextColor(), bg, "AstFloatField error-text");
        assertContrast(dimmedTextColor(), bg, "AstFloatField disabled-text");

        // mac-dark 主题分支：派生色在深色底上同样达标（切主题 + finally 恢复现场）
        String saved = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-mac-dark");
            Color dbg = theme().getFillBlank();
            assertContrast(dimmedTextColor(), dbg, "AstFloatField[mac-dark] label/idle");
            assertContrast(theme().getTextPrimary(), dbg, "AstFloatField[mac-dark] input-text");
            assertContrast(iconColor(), dbg, "AstFloatField[mac-dark] icon");
            assertContrast(errorTextColor(), dbg, "AstFloatField[mac-dark] error-text");
        } finally {
            if (!theme().getName().equals(saved)) {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        }
        assert saved.equals(theme().getName()) : "mac-dark 自检应恢复原主题现场";

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点/错误描边（对绘制实际使用的色断言）----
        // 底面为 fillBlank；禁用描边 borderBase：WCAG 1.4.11 豁免禁用控件，不断言。
        String savedFfBorderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " AstFloatField 焦点描边 on 白底", 3.0f);
                assertContrast(errorInk(), theme().getFillBlank(), tn + " AstFloatField 错误描边 on 白底", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedFfBorderTheme);
        }
        assert savedFfBorderTheme.equals(theme().getName()) : "AstFloatField 非文字矩阵后主题现场应恢复";

        System.out.println("AstFloatField self-check OK");
    }

    // ==================== 自检辅助 ====================

    private static BufferedImage snap(AstFloatField comp) {
        BufferedImage bi = new BufferedImage(Math.max(1, comp.getWidth()), Math.max(1, comp.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        comp.paint(gx);
        gx.dispose();
        return bi;
    }

    private static int[] rgb(BufferedImage bi, int x, int y) {
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    private static String hex(int[] c) {
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }

    /** 区域内是否存在「深色文字」像素（相对白底 alpha>0 且亮度低，用于 label 位置断言）。 */
    private static boolean hasDarkPixel(BufferedImage bi, int x0, int y0, int y1) {
        for (int x = x0; x < Math.min(bi.getWidth(), x0 + 120); x++) {
            for (int y = y0; y < Math.min(y1, bi.getHeight()); y++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                if (a > 40 && r < 160 && g < 160 && b < 160) return true;
            }
        }
        return false;
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstFloatField("自检").selfCheck();
    }
}
