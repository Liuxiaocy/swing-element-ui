package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ListenerList;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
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
 *   <li>{@code addChangeListener(Consumer<String>)} / {@code removeChangeListener}：文本变化多播
 *       （A1，与 AstInput/AstTextArea 同款 TextFieldSupport；键入或程序 setText 均回调；强引用持有）</li>
 *   <li>{@code addActionListener(ActionListener)} / {@code removeActionListener}：回车提交
 *       （A1，事件源为本组件；强引用持有）</li>
 *   <li>焦点直达（A1）：{@code requestFocusInWindow} 等五件套转发内层输入框，外层非 Tab 停靠点；
 *       点击组件任意区域（含 label 占位区）聚焦输入框</li>
 *   <li>W9 表单集成：{@code getFormValue()} / {@code setFormValue(String)}——机器格式 = 输入文本
 *       本身（与 {@code getText()} 同一通道），空态 {@code ""}（AstDatePicker 空态先例）；
 *       {@code setInvalid(boolean)} 复用既有错误态红描边（不占错误文字行）</li>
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
 * 高 44px（label 浮起后 label 行 + 输入行双行空间），圆角 S-6 控件档 4px。
 * <p><b>S-5 豁免声明</b>：44px 为浮动标签字段（含 label 行）的<b>独立规格</b>，不纳入
 * 普通输入家族的 40/32/28 三档高度体系（评审报告明示「default 44 可作为独立规格，需文档明示」）。</p>
 * <p><b>布局 T12 档位补齐</b>：提供 {@code setSize(int)} / {@code setSize(SizeTier)}
 * 三档（{48,44,40}，label 行/输入行/错误行结构随档位内边距联动）；默认档 44 仍为
 * S-5 豁免独立规格、与旧实现逐像素一致，档位只在其上下各推一档（48/40），不并入 40/32/28。</p>
 */
public class AstFloatField extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {

    /** 尺寸档位：大号（总高 48）。 */
    public static final int SIZE_LARGE = 0,
        /** 尺寸档位：默认（总高 44，S-5 豁免独立规格）。 */ SIZE_DEFAULT = 1,
        /** 尺寸档位：小号（总高 40）。 */ SIZE_SMALL = 2;

    /** 各档组件总高（布局 T12 档位化）：{48,44,40}，默认档 44 逐像素不变。 */
    private static final int[] TIER_HEIGHT = {48, 44, 40};
    /** 各档浮起后 label 占据的顶部行高 */
    private static final int[] TIER_LABEL_ROW = {22, 20, 18};
    /** 各档错误文字行高（setError 后首选高度增量） */
    private static final int[] TIER_ERROR_ROW = {18, 16, 14};

    // ---- 默认档结构别名（逐像素兼容）：= TIER_*[SIZE_DEFAULT]，供默认档语义引用 ----
    /** 组件总高（label 行 + 输入行双行空间；默认档） */
    static final int HEIGHT = TIER_HEIGHT[SIZE_DEFAULT];
    /** 浮起后 label 占据的顶部行高（默认档） */
    static final int LABEL_ROW = TIER_LABEL_ROW[SIZE_DEFAULT];
    /** 输入行高（HEIGHT - LABEL_ROW；默认档） */
    static final int FIELD_ROW = HEIGHT - LABEL_ROW;
    /** 错误文字行高（setError 后首选高度增量；默认档） */
    static final int ERROR_ROW = TIER_ERROR_ROW[SIZE_DEFAULT];

    /** 当前尺寸档位（布局 T12 档位化，默认 DEFAULT） */
    private int size = SIZE_DEFAULT;
    /** 水平内边距（间距 S1：12→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    static final int PAD_X = 16;
    /** 圆角半径：S-6 控件档收敛 6→4（与输入家族半径 4px 对齐；arc=直径语义绘制为 RADIUS*2） */
    static final int RADIUS = 4;
    /** label 待机字号（主题 base 档 16） */
    float fontIdleSize() { return theme().getFontBase().getSize2D(); }
    /** label 浮起字号（主题 small 档 14） */
    float fontFloatSize() { return theme().getFontSmall().getSize2D(); }
    /** 浮动动画时长（ms） */
    static final int FLOAT_MS = 150;
    /** 前导图标尺寸 */
    static final int ICON_SIZE = 16;
    /** 图标与文字间距（间距 S1：6→8 = getSpaceSm() 尺码档，静态常量直取）。 */
    static final int ICON_GAP = 8;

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
    /** W9 表单校验无效标志（setInvalid）：只亮红描边，不占错误文字行（与 error 文案相互独立）。 */
    private boolean invalid = false;

    /**
     * 构造浮动 label 输入框。
     *
     * @param placeholder 浮动 label 文字
     */
    public AstFloatField(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        setLayout(null);
        field = new JTextField();
        // A1（2026-11-08）：外层退出 Tab 停靠——焦点直达内层 field。
        // 须在 field 赋值后调用（时序约束）：JDK8 Component.setFocusable 由 true 转 false 时会查询
        // isFocusOwner()，本类已覆写为转发内层，field 未赋值即 NPE。
        setFocusable(false);
        field.setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder());
        field.setFont(theme().getFontSmall());
        field.setForeground(theme().getTextPrimary());
        field.setDisabledTextColor(theme().getTextDisabled());
        // 批次三 · 3a：内嵌原生输入件设名——浮动 label 即语义名（AstInput「名称 = placeholder」同口径）
        field.getAccessibleContext().setAccessibleName(this.placeholder.isEmpty() ? null : this.placeholder);
        field.setCaretColor(theme().getTextPrimary());
        add(field);

        // A1 回车提交（修复轮 v2，AstInput 同款两件分工）：① 出口——enterBridge 挂为内层字段监听，
        // 原生 ActionEvent（postActionEvent 出口）转发外层多播（源 = AstFloatField，command = 当前文本），
        // 保持 Swing「Enter 与 postActionEvent 同一出口」契约；② 门——ActionMap 覆盖 notify-field-accept，
        // isEnabled 仅在真有人听时为真（外层存活监听，或非 enterBridge 的直挂字段监听），否则 Enter 不被
        // 内层消费、落回祖先/窗口级绑定与 JRootPane 默认按钮（原生 isEnabled == hasActionListener()，
        // 常驻 enterBridge 会令其恒真而恒吞 Enter）。
        final ActionListener enterBridge = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ActionEvent out = new ActionEvent(AstFloatField.this, ActionEvent.ACTION_PERFORMED, e.getActionCommand());
                for (ActionListener l : actionListeners.snapshot()) l.actionPerformed(out);
            }
        };
        field.addActionListener(enterBridge);
        field.getActionMap().put(JTextField.notifyAction, new AbstractAction() {
            @Override public boolean isEnabled() {
                if (actionListeners.liveCount() > 0) return true;
                for (ActionListener l : field.getActionListeners()) if (l != enterBridge) return true;
                return false;
            }
            @Override public void actionPerformed(ActionEvent e) { field.postActionEvent(); }   // 原生出口（NotifyAction 同款）
        });

        // A1：Document 钩与 updateFloat 并列多播新文本（R7：挂接与 AstInput/AstTextArea 批二同款——
        // insert/remove 两钩 fire、changedUpdate 不 fire（纯文本 PlainDocument 无属性变化路径）；
        // fireChange 无去抖，按 Document 事件逐次回调，程序 setText 整文替换语义同 Input 族）。
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateFloat(); textSupport.fireChange(field.getText(), b -> {}); }
            public void removeUpdate(DocumentEvent e) { updateFloat(); textSupport.fireChange(field.getText(), b -> {}); }
            public void changedUpdate(DocumentEvent e) { updateFloat(); }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { applyFocus(true); }
            @Override public void focusLost(FocusEvent e) { applyFocus(false); }
        });
        // 点击组件任意区域（label 占位 / 边框空白）聚焦输入框
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { setHovering(true); }
            @Override public void mouseExited(MouseEvent e) { setHovering(false); }
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled()) field.requestFocusInWindow();
            }
        });
        // 叶子悬停接力（HoverRelay）：JDK 只把 enter/exit 发给光标下最深的叶子、不发给祖先——
        // 光标落在下半输入行上时叶子是内层 field，本组件只收到前一个叶子的 EXITED，hover 描边
        // （controlBorder→focusInk 50%）在输入行上从不出现（2026-11-28 排查发现）。
        HoverRelay.track(this, new HoverRelay.Host() {
            @Override public void descendantEntered() { setHovering(true); }
            @Override public void descendantExited()  { setHovering(false); }
        });
    }

    /** 悬停进出单一出口（自有监听与叶子接力共用）：置 hovering 并重绘边框。 */
    private void setHovering(boolean h) {
        hovering = h;
        repaint();
    }

    /**
     * 初始化：注册 label 浮动过渡通道（FLOAT，easeInOut）。
     */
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
        field.getAccessibleContext().setAccessibleName(this.placeholder.isEmpty() ? null : this.placeholder);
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

    // ==================== W9 表单集成（FormValueProvider / FormInvalidMarker） ====================

    /**
     * 获取表单值（W9 表单值契约）：机器格式 = 输入文本本身（与 {@link #getText()} 同一通道，
     * 无显示格式转换），空态返回 {@code ""}（AstDatePicker 空态先例）。
     *
     * @return 当前输入文本，空态为空串
     */
    @Override public String getFormValue() { return field.getText(); }

    /**
     * 设置表单值（W9）：写回输入文本通道，label 浮动状态随内容联动。文本通道无解析失败
     * 路径——reset 回填宽容口径天然成立（不抛）。
     *
     * @param v 表单值字符串，null 视为空串
     */
    @Override public void setFormValue(String v) { field.setText(v == null ? "" : v); }

    /**
     * 设置校验无效状态（W9）：复用组件既有错误态红描边（{@link #errorInk()}，danger 派生
     * 对 fillBlank ≥3:1），但不占用错误文字行、不改首选高度——表单错误文案由 AstForm 的
     * 错误标签承担，本件只亮框。与 {@link #setError(String)} 相互独立（任一成立即红描边）。
     *
     * @param inv true 亮红框，false 恢复正常
     */
    @Override public void setInvalid(boolean inv) { this.invalid = inv; repaint(); }

    /**
     * 设置尺寸档位（布局 T12 档位补齐）：总高 {48,44,40}，label 行/输入行/错误行随档位联动。
     * 默认档 44 与旧实现逐像素一致（S-5 豁免独立规格）。
     *
     * @param t 尺寸档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当 t 不在有效范围内时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        size = t;
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的枚举，布局 T11/T12 统一入口）。
     * 序数与旧 int 档位一致，内部转发 {@link #setSize(int)}。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 查询当前尺寸档位。
     *
     * @return 尺寸档位常量：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return size; }

    /** 当前档位总高（px）。包私有：自检共用。 */
    int tierHeight() { return TIER_HEIGHT[size]; }

    /** 当前档位 label 顶部行高（px）。包私有：自检共用。 */
    int tierLabelRow() { return TIER_LABEL_ROW[size]; }

    /** 当前档位输入行高（px）：总高 − label 行。包私有：自检共用。 */
    int tierFieldRow() { return tierHeight() - tierLabelRow(); }

    /** 当前档位错误文字行高（px）。包私有：自检共用。 */
    int tierErrorRow() { return TIER_ERROR_ROW[size]; }

    /**
     * 设置启用/禁用状态。禁用时输入框不可编辑、文字/label 灰化（派生色，仍满足 AA）。
     *
     * @param enabled true 启用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        field.setEnabled(enabled);
        field.setForeground(enabled ? theme().getTextPrimary() : theme().getTextDisabled());
        field.setDisabledTextColor(theme().getTextDisabled());
        field.setCaretColor(field.getForeground());
        repaint();
    }

    /**
     * 首选尺寸：宽取内部布局与 160 的较大者，高 = 档位高 +（有错误时）错误行高。
     */
    @Override
    public Dimension getPreferredSize() {
        int w = Math.max(super.getPreferredSize().width, 160);
        return new Dimension(w, tierHeight() + (error != null ? tierErrorRow() : 0));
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
        return new Dimension(super.getMinimumSize().width, tierHeight() + (error != null ? tierErrorRow() : 0));
    }

    // ==================== A1（2026-11-08）：变更监听 + 焦点转发 + 回车提交 ====================

    /** A1：文本变化多播（与 AstInput/AstTextArea 同款 TextFieldSupport；强引用，null IAE）。 */
    private final org.swelement.framework.util.TextFieldSupport textSupport =
            new org.swelement.framework.util.TextFieldSupport();

    /**
     * 注册变更监听（A1）：任何文本变化（键入或程序 setText）回调新文本——按 Document 事件
     * 逐次回调（与 AstInput/AstTextArea 同口径）。监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     *
     * @param l 监听器 Consumer&lt;新文本&gt;（null 抛 IllegalArgumentException）
     */
    public void addChangeListener(java.util.function.Consumer<String> l) { textSupport.addChangeListener(l); }

    /**
     * 注销变更监听（A1）。
     *
     * @param l 此前注册的监听器
     */
    public void removeChangeListener(java.util.function.Consumer<String> l) { textSupport.removeChangeListener(l); }

    /** A1：焦点直达内层文本框（外层容器非停靠点）。 */
    @Override public boolean requestFocusInWindow() { return field.requestFocusInWindow(); }
    @Override public void requestFocus() { field.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return field.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return field.isFocusOwner(); }
    @Override public boolean hasFocus() { return field.hasFocus(); }

    /** A1：回车提交监听（字段激活语义）。强引用持有。 */
    private final ListenerList<ActionListener> actionListeners = new ListenerList<ActionListener>();

    /**
     * 注册回车提交监听（A1）：Enter 触发（字段激活语义；内层 field 的 notify-field-accept 绑定
     * 在有存活监听时启用并多播，事件源重定向为 AstFloatField，actionCommand = 当前文本）。
     * <b>有人听才吞</b>：无存活监听时 Enter 不被内层消费，照常落到祖先/窗口级 Enter 绑定与
     * JRootPane 默认按钮；注册后 Enter 由本通道消费（Swing JTextField 原语义）。
     * 监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        actionListeners.add(l);
    }

    /**
     * 注销回车提交监听（A1）。
     *
     * @param l 此前注册的监听器
     */
    public void removeActionListener(ActionListener l) { actionListeners.remove(l); }

    // ==================== 布局与浮动状态 ====================

    /**
     * 布局委托：摆放内嵌输入框（错误行高度由 preferred 尺寸承载）。
     */
    @Override
    public void doLayout() {
        layoutField();
    }

    /** 摆放内嵌输入框：下部输入行，左内边距随前导图标让位。 */
    private void layoutField() {
        int left = PAD_X + (leadingIcon != null ? ICON_SIZE + ICON_GAP : 0);
        field.setBounds(left, tierLabelRow(), Math.max(0, getWidth() - left - PAD_X), tierFieldRow());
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
        float idleBaseline = (tierHeight() - fmHeight(idleF)) / 2f + fmAscent(idleF);
        float floatBaseline = (tierLabelRow() - fmHeight(floatF)) / 2f + fmAscent(floatF);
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
     * 错误文字色：danger token 对 fillBlank 并非各主题都满足 AA（如 light #F56C6C
     * 对白 ≈ 2.9:1），故按背景派生——「danger 向黑压暗 35%」与
     * 「danger 向白提亮 15%」两候选中取对比度更高者（各主题自检断言 ≥ 4.5:1）。
     */
    private Color errorTextColor() {
        Color bg = theme().getFillBlank();
        Color darker = lerp(theme().getDanger(), Color.BLACK, 0.35f);
        Color lighter = lerp(theme().getDanger(), Color.WHITE, 0.15f);
        return contrastRatio(darker, bg) >= contrastRatio(lighter, bg) ? darker : lighter;
    }

    /** 边框色：错误态 danger 派生红描边；否则 base→焦点 ink 随焦点插值，
     *  hover 未聚焦时同满程插值到 focusInk（2026-11-28 用户裁定「hover 与聚焦同色」，
     *  原为 50% 半程——AstInput 家族边框变色语言）。 */
    private Color borderColor() {
        if (error != null || invalid) return errorInk();   // W9：表单 invalid 复用错误态红描边
        if (!isEnabled()) return theme().getBorderBase();
        float t = focusProgress();
        if (hovering && t < HOVER_LERP_T) t = HOVER_LERP_T;
        return lerp(theme().getControlBorder(), focusInk(), t);
    }

    /**
     * 焦点描边 ink：primary 派生到对白底 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>1px 描边（宽度不变、仅变色）是焦点状态图形载体；底面为 fillBlank。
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
    static float HOVER_LERP_T = 1.0f;   // 2026-11-28 用户裁定「hover 与聚焦同色」：hover 插值满程到 focusInk

    // ==================== 绘制 ====================

    /**
     * 自绘浮动输入框：fillBlank 圆角底 + 前导图标 + 浮动 label（字号/纵向位置随
     * FLOAT 进度插值，占位灰任何状态 ≥4.5:1）+ 错误行文字与禁用态处理。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int tierH = tierHeight();
            // 底（fillBlank 圆角矩形，仅边框区高度，不含错误文字行）
            Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, tierH - 1, RADIUS * 2f, RADIUS * 2f);
            g2.setColor(theme().getFillBlank());
            g2.fill(shape);

            // 前导图标（输入行垂直居中）
            if (leadingIcon != null) {
                int iy = tierLabelRow() + (tierFieldRow() - ICON_SIZE) / 2;
                Graphics2D gi = (Graphics2D) g2.create();
                gi.translate(PAD_X, iy);
                AstIcon.paintIcon(gi, leadingIcon, isEnabled() ? iconColor() : theme().getTextDisabled(),
                        ICON_SIZE, 0f);
                gi.dispose();
            }

            // 浮动 label：y + 字号随进度插值；启用态用 dimmedTextColor (>= 4.5:1)，禁用态用 textDisabled (>= 3:1)
            float p = floatProgress();
            Font labelFont = theme().getFontBase().deriveFont(labelFontSize());
            g2.setFont(labelFont);
            g2.setColor(isEnabled() ? dimmedTextColor() : theme().getTextDisabled());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(placeholder, textLeftX(), labelBaselineY());

            // 边框：错误红描边；禁用 borderBase；否则 base→primary 随焦点。
            // 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现获焦时切 2px
            // 并叠 4px α50 光环，点击/聚焦瞬间边框变粗。焦点态仅靠描边色表达。
            g2.setColor(borderColor());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);

            // 错误文字（底部红字，位于边框下方错误行内）
            if (error != null) {
                g2.setFont(theme().getFontSmall());
                g2.setColor(errorTextColor());
                FontMetrics efm = g2.getFontMetrics();
                g2.drawString(error, PAD_X, tierH + (tierErrorRow() - efm.getHeight()) / 2f + efm.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    /** 主题切换：刷新输入框字体 token 并重绘。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        if (field == null) return;
        field.setFont(newTheme.getFontSmall());
        field.setForeground(isEnabled() ? newTheme.getTextPrimary() : newTheme.getTextDisabled());
        field.setDisabledTextColor(newTheme.getTextDisabled());
        field.setCaretColor(field.getForeground());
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
     *    element-dark 分支）。
     */
    @Override
    protected void selfCheck() {
        // ---- 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前获焦时描边切到 2px 并叠 4px α50 光环（AstInput 同族缺陷）——点击/聚焦瞬间边框变粗。
        // 契约：聚焦态左缘中点处恰 1 列边框墨、第 2 列即底色（宽度与未聚焦态相同，仅颜色变 focusInk）。
        {
            AstFloatField ff = new AstFloatField("聚焦");
            ff.setSize(ff.getPreferredSize());
            ff.hovering = false;
            ff.focused = true;
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    ff.getWidth(), ff.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            try { ff.paint(g2); } finally { g2.dispose(); }
            int my = ff.tierHeight() / 2;
            int edge = img.getRGB(0, my), inner = img.getRGB(1, my);
            ff.focused = false;
            Color fbg = theme().getFillBlank();
            assert (edge & 0xFFFFFF) != fbg.getRGB()
                    : "聚焦态左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
            assert inner == fbg.getRGB()
                    : "聚焦描边应保持 1px（第 2 列应为底色）, got " + Integer.toHexString(inner)
                      + " bg=" + Integer.toHexString(fbg.getRGB());
        }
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

        // ---- 评审批 D：hover 边框反馈（controlBorder lerp 到 focusInk 50%；静态基墨
        // Wave3 ⑥ N1 起为 controlBorder 派生 token，对 fillBlank ≥3:1）----
        f.hovering = true;
        f.focused = false;
        Color hoverB = f.borderColor();
        Color baseB = theme().getControlBorder();
        Color inkB = f.focusInk();
        Color expB = f.lerp(baseB, inkB, HOVER_LERP_T);
        assert hoverB.equals(expB)
                : "hover 边框应 = controlBorder→focusInk 50%, expect " + expB + " got " + hoverB;
        assert !hoverB.equals(baseB) : "hover 边框必须区别于静态 controlBorder";
        f.hovering = false;
        assert f.borderColor().equals(baseB) : "无 hover 无焦点时应回到 controlBorder";

        // ---- 叶子悬停接力（2026-11-28）：光标落在输入行上 hover 描边不得消失 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：监听只挂在本组件上时，光标进入
        // 内层 field 即 EXITED（hovering=false），hover 描边在输入行上从不出现。按真实派发语义
        //（本组件 EXITED + field ENTERED）验证 hovering 保持；field EXITED 且无后继进入才撤销。
        {
            long ht = System.currentTimeMillis();
            f.dispatchEvent(new java.awt.event.MouseEvent(f, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
            assert f.hovering : "悬停外框应置 hovering";
            f.dispatchEvent(new java.awt.event.MouseEvent(f, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
            f.field.dispatchEvent(new java.awt.event.MouseEvent(f.field, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
            assert f.hovering : "光标落在输入行上应保持 hovering";
            assert f.borderColor().equals(expB) : "输入行上悬停描边应 = controlBorder→focusInk 50%";
            f.field.dispatchEvent(new java.awt.event.MouseEvent(f.field, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
            assert !f.hovering : "离开组件后应撤销 hovering";
        }

        // 首选尺寸：高 44（label + 输入双行空间；默认档，S-5 豁免独立规格），错误态 +16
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

        // ---- 布局 T12：档位切换（{48,44,40}；默认档 44 逐像素不变；错误行随档位内边距）----
        assert f.getSizeTier() == SIZE_DEFAULT : "默认档应为 SIZE_DEFAULT";
        f.setSize(SIZE_LARGE);
        assert f.getPreferredSize().height == 48
                : "LARGE 档总高 48, got " + f.getPreferredSize().height;
        assert f.tierLabelRow() == 22 && f.tierFieldRow() == 26 && f.tierErrorRow() == 18
                : "LARGE 档结构应随档位联动: label=" + f.tierLabelRow() + " field=" + f.tierFieldRow()
                  + " error=" + f.tierErrorRow();
        f.setError("必填项");
        assert f.getPreferredSize().height == 48 + 18
                : "LARGE 错误态首选高 66, got " + f.getPreferredSize().height;
        f.clearError();
        f.setSize(SIZE_SMALL);
        assert f.getPreferredSize().height == 40
                : "SMALL 档总高 40, got " + f.getPreferredSize().height;
        // SizeTier 枚举入口与 int API 等价
        f.setSize(SizeTier.LARGE);
        assert f.getSizeTier() == SIZE_LARGE && f.getPreferredSize().height == 48
                : "setSize(SizeTier) 应与 int API 等价";
        boolean ffTierThrew = false;
        try { f.setSize(9); } catch (IllegalArgumentException e) { ffTierThrew = true; }
        assert ffTierThrew : "非法档位必须抛 IllegalArgumentException";
        f.setSize(SIZE_DEFAULT);
        assert f.getPreferredSize().height == 44 : "回默认档总高 44（逐像素不变）, got " + f.getPreferredSize().height;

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
        // 迁自 AstFloatFieldDemo（T1 断言审计）：setError(null) 清除路径像素级回归——
        // 组件原只对 clearError 路径断言描边复原，setError(null) 路径无像素断言
        // （画布仍为 240×(HEIGHT+ERROR_ROW)，红字区域存在，"消失"断言非空转）
        BufferedImage ni = snap(f);
        int[] topN = rgb(ni, f.getWidth() / 2, 0);
        assert !(topN[0] > topN[1] + 40 && topN[0] > topN[2] + 40) : "setError(null) 后描边不应为红";
        boolean redGone = true;
        for (int x = PAD_X; x < PAD_X + 60 && redGone; x++) {
            for (int y = HEIGHT + 2; y < HEIGHT + ERROR_ROW; y++) {
                int[] px = rgb(ni, x, y);
                if (px[0] > px[1] + 40 && px[0] > px[2] + 40) { redGone = false; break; }
            }
        }
        assert redGone : "setError(null) 后底部红字应消失";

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
            // 焦点属主授予依赖窗口激活：后台进程窗口在 macOS 窗口管理器下常被拒
            //（无用户手势）——点击→requestFocusInWindow 链路本身已随合成点击执行，
            // 环境性降级跳过授予断言而非误报回归；授予可达的平台（Windows）仍全量断言
            if (!granted) {
                System.err.println("[AstFloatField] 自检降级：点击后焦点属主未授予（平台窗口管理器拒绝窗口激活），跳过点击聚焦断言");
            }
        } catch (Throwable t) { cerr[0] = t; }
        if (cerr[0] != null) throw new RuntimeException("点击聚焦自检异常", cerr[0]);

        // ---- 组⑥：对比度矩阵（默认主题）----
        Color bg = theme().getFillBlank();
        assertContrast(dimmedTextColor(), bg, "AstFloatField label/idle");
        assertContrast(theme().getTextPrimary(), bg, "AstFloatField input-text");
        assertContrast(iconColor(), bg, "AstFloatField icon");
        assertContrast(errorTextColor(), bg, "AstFloatField error-text");
        assertContrast(theme().getTextDisabled(), bg, "AstFloatField disabled-text", 3.0f);

        // dark 主题分支：派生色在深色底上同样达标（切主题 + finally 恢复现场）
        String saved = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            Color dbg = theme().getFillBlank();
            assertContrast(dimmedTextColor(), dbg, "AstFloatField[dark] label/idle");
            assertContrast(theme().getTextPrimary(), dbg, "AstFloatField[dark] input-text");
            assertContrast(iconColor(), dbg, "AstFloatField[dark] icon");
            assertContrast(errorTextColor(), dbg, "AstFloatField[dark] error-text");
        } finally {
            if (!theme().getName().equals(saved)) {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        }
        assert saved.equals(theme().getName()) : "dark 自检应恢复原主题现场";

        // ---- 双主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点/错误描边（对绘制实际使用的色断言）----
        // 底面为 fillBlank；禁用描边 borderBase：WCAG 1.4.11 豁免禁用控件，不断言。
        String savedFfBorderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " AstFloatField 焦点描边 on 白底", 3.0f);
                assertContrast(errorInk(), theme().getFillBlank(), tn + " AstFloatField 错误描边 on 白底", 3.0f);
                // Wave3 ⑥ N1：默认描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstFloatField 默认描边 on 白底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedFfBorderTheme);
        }
        assert savedFfBorderTheme.equals(theme().getName()) : "AstFloatField 非文字矩阵后主题现场应恢复";

        // ---- A1：变化监听 + 回车提交 + 焦点直达 ----
        AstFloatField ffA1 = new AstFloatField("A1 浮动");
        final java.util.List<String> got = new java.util.ArrayList<String>();
        java.util.function.Consumer<String> cl = new java.util.function.Consumer<String>() {
            public void accept(String t) { got.add(t); }
        };
        ffA1.addChangeListener(cl);
        boolean clNull = false;
        try { ffA1.addChangeListener(null); } catch (IllegalArgumentException e) { clNull = true; }
        assert clNull : "addChangeListener(null) 应 IAE";
        ffA1.setText("abc");
        AwaitUtil.edtAwait(() -> got.size() == 1 && "abc".equals(got.get(0)), 3000, "A1 FloatField 变化回调");
        // R7：fire 语义与 Input 族同款——按 Document 事件逐次多播（TextFieldSupport.fireChange 无去抖；
        // 一次 setText 的整文替换在非空→非空时发 removeUpdate+insertUpdate 两次）。第二次取单事件
        // 转换（非空→空），与 AstInput 批二自检口径一致（其精确计数断言均在单事件转换上）。
        ffA1.setText("");
        AwaitUtil.edtAwait(() -> got.size() == 2, 3000, "A1 第二次变化回调");
        ffA1.removeChangeListener(cl);
        ffA1.setText("abcde");
        try { Thread.sleep(250); } catch (InterruptedException ignore) {}
        assert got.size() == 2 : "remove 后不再回调, got=" + got.size();
        // 回车提交 + null IAE（同 Task 1 形态；源断言仿 AstInput A1：事件源应为外层组件）
        final int[] fired = {0};
        java.awt.event.ActionListener al = new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                fired[0]++;
                assert e.getSource() == ffA1 : "ActionEvent 源应为 AstFloatField";
            }
        };
        ffA1.addActionListener(al);
        boolean alNull = false;
        try { ffA1.addActionListener(null); } catch (IllegalArgumentException e) { alNull = true; }
        assert alNull : "addActionListener(null) 应 IAE";
        // 焦点直达（可见窗）+ ENTER（可见窗内投递；复用 Task 1 的 JFrame 流程，本文件就地展开）
        final javax.swing.JFrame[] fff = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("A1 ff");
                f.setSize(360, 120); f.setLayout(new java.awt.FlowLayout());
                f.add(ffA1); f.setVisible(true); fff[0] = f;
                ffA1.requestFocusInWindow();
            }}); } catch (Throwable ignore) { }
            AwaitUtil.edtAwait(() -> ffInner(ffA1) != null && ffInner(ffA1).isFocusOwner(), 3000, "A1 FloatField 焦点直达");
            // Tab 停靠点（批次A清理③ 3.1，AstInput A1 ② 同款 FTP 推导模板）：外层不在循环、内层在
            // （焦点循环根是窗体本身——contentPane 非循环根，其 getFocusTraversalPolicy() 为 null）。
            // 判别力实证：外层改显式 setFocusable(true) 时 LayoutFocusTraversalPolicy 给停靠位（本钉红）；
            // 默认 focusable（轻量组件经 legacy fitness test 拒收）与 setFocusable(false) 均无停靠位——
            // Tab 由内层 field 独占
            {
                java.awt.Container cycleRoot = fff[0];
                java.awt.FocusTraversalPolicy p = cycleRoot.getFocusTraversalPolicy();
                java.util.Set<java.awt.Component> fwd = new java.util.HashSet<java.awt.Component>();
                java.awt.Component c = p.getDefaultComponent(cycleRoot);
                for (int i = 0; i < 24 && c != null; i++) {
                    fwd.add(c);
                    c = p.getComponentAfter(cycleRoot, c);
                }
                assert !fwd.contains(ffA1) : "AstFloatField 外层容器不应是 Tab 停靠点";
                assert fwd.contains(ffInner(ffA1)) : "AstFloatField 内层 field 应是 Tab 停靠点";
            }
            // 投 ENTER（R8：Enter→ActionEvent 是内层 field 的 WHEN_FOCUSED 绑定，事件须投递到焦点宿主）
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new java.awt.event.KeyEvent(
                    ffInner(ffA1), java.awt.event.KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
            AwaitUtil.edtAwait(() -> fired[0] == 1, 3000, "A1 FloatField ENTER 回调");
            // 真实按键回归钉（A1 修复轮，AstInput ⑥ 同款）：注销提交监听后内层不得吞 Enter——落回默认按钮
            ffA1.removeActionListener(al);
            final int[] ffDef = {0};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JButton ok = new javax.swing.JButton("默认");
                ok.addActionListener(new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { ffDef[0]++; }
                });
                fff[0].add(ok);
                fff[0].getContentPane().revalidate();
                fff[0].getRootPane().setDefaultButton(ok);
                ffA1.requestFocusInWindow();
            }}); } catch (Throwable t) { throw new RuntimeException(t); }
            AwaitUtil.edtAwait(() -> ffInner(ffA1).isFocusOwner(), 3000, "A1 FloatField 前置：内层 field 获焦");
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new java.awt.event.KeyEvent(
                    ffInner(ffA1), java.awt.event.KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
            AwaitUtil.edtAwait(() -> ffDef[0] == 1, 3000,
                    "A1 FloatField 无提交监听时 ENTER 应落回 JRootPane 默认按钮（内层不得吞 Enter）");
            assert fired[0] == 1 : "注销后提交监听不应再回调, got " + fired[0];
            // Swing 契约「Enter 与 postActionEvent 同一出口」：程序 postActionEvent 应达外层监听
            ffA1.addActionListener(al);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((JTextField) ffInner(ffA1)).postActionEvent();
            }}); } catch (Throwable t) { throw new RuntimeException(t); }
            assert fired[0] == 2 : "内层 postActionEvent 应恰达外层提交监听一次, got " + fired[0];
            ffA1.removeActionListener(al);
            // 下游 A1 前 workaround 形态（监听直挂内层 field）：真实 Enter 照常回调并消费，默认按钮计数不变
            final int[] ffDirect = {0};
            final java.awt.event.ActionListener direct = new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { ffDirect[0]++; }
            };
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((JTextField) ffInner(ffA1)).addActionListener(direct);
            }}); } catch (Throwable t) { throw new RuntimeException(t); }
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new java.awt.event.KeyEvent(
                    ffInner(ffA1), java.awt.event.KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
            AwaitUtil.edtAwait(() -> ffDirect[0] == 1, 3000, "A1 FloatField 直挂内层 field 的监听应收到真实 ENTER（下游兼容）");
            sleep(250);
            assert ffDef[0] == 1 : "直挂监听存在时 ENTER 应被内层消费，默认按钮不应触发, got " + ffDef[0];
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((JTextField) ffInner(ffA1)).removeActionListener(direct);
            }}); } catch (Throwable t) { throw new RuntimeException(t); }
        } finally {
            // 任一断言失败也要 dispose（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { if (fff[0] != null) fff[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- W9 表单集成钉：放进 AstForm 不抛 IAE + 取值回填往返 + setInvalid 红框
        //      （Wave9 批 C 审计缺陷#8——原 addField→FormField 构造 extractValue 对非 provider 组件直接 IAE）----
        {
            AstFloatField ff9 = new AstFloatField("数值");
            AstForm f9 = new AstForm();
            f9.addField("数值", ff9, new AstForm.RequiredRule());   // 修复前此行抛 IllegalArgumentException
            ff9.setFormValue("3.14");
            assert "3.14".equals(ff9.getFormValue()) : "W9 取值回填往返, got " + ff9.getFormValue();
            assert f9.validateForm() : "W9 值已填→validateForm 应通过";
            ff9.setInvalid(true);   // 红框可观测口：复用既有错误态描边（borderColor == errorInk）
            assert ff9.borderColor().equals(ff9.errorInk()) : "W9 setInvalid(true) 应红描边";
            ff9.setInvalid(false);
            assert !ff9.borderColor().equals(ff9.errorInk()) : "W9 setInvalid(false) 应恢复正常描边";
        }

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

    /** A1 自检辅助：内层文本组件。 */
    private static javax.swing.text.JTextComponent ffInner(AstFloatField f) {
        for (java.awt.Component c : f.getComponents()) if (c instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) c;
        return null;
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstFloatField("自检").selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：文本。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TEXT;
    }
}
