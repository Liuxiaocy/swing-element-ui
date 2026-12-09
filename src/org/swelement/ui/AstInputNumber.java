package org.swelement.ui;

import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.core.theme.Theme;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.event.*;
import java.util.function.Consumer;

/**
 * 数字输入框 — Element UI InputNumber 的 Java 实现。
 * 带 +/- 步进按钮，长按加速，支持 min/max/step、禁用、小数精度。
 *
 * 用法：
 *   AstInputNumber num = new AstInputNumber(0, 100, 1, 0);
 *   num.setValue(50);
 *   num.addValueListener(v -&gt; System.out.println("值: " + v));
 *
 * 设计：输入框居中，左右两侧 +/- 按钮。按钮 hover 动画（150ms easeInOut）。
 * 长按按钮 500ms 后每 100ms 自动步进（加速）。键盘上下箭头也可步进。
 * 数值越界 clamp；输入非法字符不更新。
 */
/**
 * 数字输入框 — Element UI InputNumber 的 Java 实现。
 * 带 +/- 步进按钮，长按加速，支持 min/max/step、禁用、小数精度。
 *
 * <p>用法：
 * <pre>
 *   AstInputNumber num = new AstInputNumber(0, 100, 1, 0);
 *   num.setValue(50);
 *   num.addValueListener(v -&gt; System.out.println("值: " + v));
 * </pre>
 *
 * <p>设计：输入框居中，左右两侧 +/- 按钮。按钮 hover 动画（150ms easeInOut）。
 * 长按按钮 500ms 后每 100ms 自动步进（加速）。键盘上下箭头也可步进。
 * 数值越界 clamp；输入非法字符不更新。
 * S-6 圆角语义统一：整体补 4px 圆角外框（arc=直径语义，radiusBase*2），
 * 步进按钮只保留内侧 1px 分隔线；内嵌 LAF JTextField 显式同步主题 token 底色（不透明度关闭，
 * 由外层圆角底透出，dark 下不再出现 LAF 白底黑字）。
 *
 * <p>实现 {@link FormValueProvider} / {@link FormInvalidMarker} 接口，支持表单集成。
 * 整数值提交时返回干净整数串（如 "50" 而非 "50.0"）。
 *
 * <p>可空语义（W12-T5 统一模式）：构造恒有值（既有调用方 getValue 恒非空零破坏）→
 * {@link #clear()} 显式进空态 → {@link #getFormValue()} 空态返回 ""、{@link #getValueOrNull()}
 * 返回 null → 输入区空态显示占位（{@link #setPlaceholder}，默认空白；textPlaceholder 墨）。
 * 两口径分离（javadoc 写死）：表单通道 {@code setFormValue("")} 进空态；数值通道
 * {@link #setValue(double)} 无空串概念——任何写值（setValue / 步进 / 键盘 / 滚轮 /
 * 失焦回车解析）恒解除空态。
 */
public class AstInputNumber extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /** 允许的最小值。 */
    private double min, /** 允许的最大值。 */ max, /** 步进值。 */ step;
    /** 小数位数，范围 [0, 6]。 */
    private int precision; // 小数位数
    /** 当前值（始终在 [min, max] 范围内；空态下为底层遗留值——判空用 {@link #getValueOrNull()}）。 */
    private double value;
    /** W12-T5 可空语义：空态标志——构造恒有值 false（零破坏）；clear()/setFormValue("") 置 true，
     *  任何写值通道（setValue 直达口）解除。 */
    private boolean empty = false;
    /** W12-T5：空态占位文本（null/空串 = 默认空白——输入区不显示占位）。 */
    private String placeholder;
    /** 是否禁用。 */
    private boolean disabled;

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3a 设计 §4 映射表）：数字微调器
     * （值语义经内嵌输入框名称暴露，步进按钮是内部 PUSH_BUTTON）。
     * 本类非交互基类（容器形态），仅声明角色；上下文由 AstAbstractComponent 提供。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.SPIN_BOX;
    }
    /** 值变化监听器。 */
    private Consumer<Double> valueListener;
    /** A5：值变化多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Double>> valueListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Double>>();

    /** 内嵌文本框，显示并编辑当前值。 */
    private final JTextField field;
    /** 减号步进按钮。 */
    private final StepButton minusBtn, /** 加号步进按钮。 */ plusBtn;
    /** 长按加速定时器（初始延迟 400ms，之后每 100ms 触发一次）。 */
    private final Timer holdTimer; // 长按加速
    /** 长按状态标记。 */
    private boolean holdingPlus, holdingMinus;
    /** 校验无效状态标记。 */
    private boolean invalid = false;
    /** II4 滚轮开关（默认 true；仅聚焦时响应）。 */
    private boolean wheelEnabled = true;

    /**
     * 设置滚轮步进开关（II4）：聚焦时上滚=+step、下滚=-step（钳制语义同步进按钮）。
     * 默认 true；未聚焦不响应（防误触）。
     *
     * @param enabled true 开启
     */
    public void setWheelEnabled(boolean enabled) { this.wheelEnabled = enabled; }

    /** 滚轮步进开关当前状态。 */
    public boolean isWheelEnabled() { return wheelEnabled; }

    /** 步进按钮宽度（px）。 */
    private static final int BTN_W = 32;
    /**
     * 量程上限（批 B）：min/max 绝对值不得超过 1e15（&lt; 2^53 ≈ 9.007e15，double 整数码
     * 与 long 域均精确），超出在构造器抛 IAE——否则 |value| ≥ 2^63 时 getFormValue/format
     * 的 long 强转饱和为 Long.MAX_VALUE，显示失真。
     */
    private static final double RANGE_LIMIT = 1e15;
    /** 大号尺寸档位常量。 */
    public static final int SIZE_LARGE = 0, /** 默认尺寸档位常量。 */ SIZE_DEFAULT = 1, /** 小号尺寸档位常量。 */ SIZE_SMALL = 2;
    /** 三档控件高度（布局 T11 数组源迁移）：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))，
     *  与 AstInput/AstSelect 同档位等高，本类不再私有维护 {40,32,28} 字面量。 */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }
    private int tier = SIZE_DEFAULT;

    /**
     * 构造数字输入框（整数精度）。
     *
     * @param min     最小值
     * @param max     最大值
     * @param step    步进值（必须 &gt; 0）
     * @param initial 初始值（超出范围将被 clamp）
     */
    public AstInputNumber(double min, double max, double step, int initial) {
        this(min, max, step, (double) initial, 0);
    }

    /**
     * 构造数字输入框，指定小数精度。
     *
     * @param min       最小值
     * @param max       最大值
     * @param step      步进值（必须 &gt; 0）
     * @param initial   初始值
     * @param precision 小数位数，范围 [0, 6]
     * @throws IllegalArgumentException 参数不合法时抛出
     */
    public AstInputNumber(double min, double max, double step, double initial, int precision) {
        if (min > max) throw failConstruction("min > max");
        // 批 B：量程守卫——|value| 超 2^53 后 double 无精确整数码，2^63 处 long 强转饱和截断
        // （getFormValue 的 Long.toString((long) v) 与 format 的 (long) Math.round(v) 均失真）
        if (min < -RANGE_LIMIT || max > RANGE_LIMIT)
            throw failConstruction("range too wide for precise integer display");
        if (step <= 0) throw failConstruction("step must be > 0");
        if (precision < 0 || precision > 6) throw failConstruction("precision in [0,6]");
        this.min = min; this.max = max; this.step = step; this.precision = precision;
        this.value = clamp(initial);
        this.field = new JTextField(format(value)) {
            /**
             * W12-T5：空态占位绘制（AstInput paintPlaceholder 同款配方）——空态且输入区无文本
             * 且未聚焦时叠画占位文本（textPlaceholder 墨，提示文字豁免对比度断言——AstInput
             * 同口径；聚焦即隐藏，Ghost 文本惯例）。水平居中（输入区为 CENTER 对齐）。
             */
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (empty && getText().isEmpty() && placeholder != null && !placeholder.isEmpty()
                        && !isFocusOwner()) {
                    Graphics2D pg = (Graphics2D) g.create();
                    pg.setColor(theme().getTextPlaceholder());
                    pg.setFont(getFont());
                    FontMetrics fm = pg.getFontMetrics();
                    pg.drawString(placeholder, (getWidth() - fm.stringWidth(placeholder)) / 2f,
                            (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
                    pg.dispose();
                }
            }
        };
        // A1（2026-11-08）：外层退出 Tab 停靠——焦点直达内层 field。
        // 须在 field 赋值后调用：AWT 内部可能查询覆写后的 isFocusOwner()，内层 null 即 NPE。
        setFocusable(false);
        this.field.setHorizontalAlignment(JTextField.CENTER);
        updateAccessibleName();
        this.field.setFont(tierFont(tier));
        this.field.setBorder(new EmptyBorder(0, theme().getSpaceSm(), 0, theme().getSpaceSm())); // 归档：4→spaceXs（spec §9.3）；间距 S1：步进 gap 4→8（spaceSm token 源）
        syncFieldLook();
        this.minusBtn = new StepButton(false);
        this.plusBtn = new StepButton(true);
        this.holdTimer = new Timer(100, e -> {
            if (holdingPlus) doStep(true);
            else if (holdingMinus) doStep(false);
        });
        setLayout(new BorderLayout());
        add(minusBtn, BorderLayout.WEST);
        add(field, BorderLayout.CENTER);
        add(plusBtn, BorderLayout.EAST);
        // II4 滚轮步进：聚焦时上滚+step/下滚-step
        addMouseWheelListener(new java.awt.event.MouseWheelListener() {
            /** 滚轮：聚焦 + 启用 + 开关开才响应。 */
            @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                if (!wheelEnabled || !isEnabled() || !isFocusOwner()) return;
                doStep(e.getWheelRotation() < 0);
                e.consume();
            }
        });
        // A1（2026-11-08）：点击外层装饰区 → 焦点直达内层 field。新挂独立小适配器
        //（StepButton 私有类内的 MouseAdapter 不动：按钮点击=步进语义，不在此转发）。
        addMouseListener(new MouseAdapter() {
            /** 点击外层空隙聚焦内层输入区。 */
            @Override public void mousePressed(MouseEvent e) { field.requestFocusInWindow(); }
        });
        applyTier();
        // 输入框校验：失焦/回车时解析
        field.addActionListener(e -> commitText());
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { commitText(); }
        });
        // 键盘上下箭头
        field.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (disabled || !isEnabled()) return; // 缺陷6：禁用即拒绝键盘步进
                if (e.getKeyCode() == KeyEvent.VK_UP) { doStep(true); e.consume(); }
                else if (e.getKeyCode() == KeyEvent.VK_DOWN) { doStep(false); e.consume(); }
            }
        });
    }

    /**
     * 设置尺寸档位（对齐 Element UI）：高度 40/32/28，档位联动字体与步进按钮尺寸。
     *
     * @param t 尺寸档位（large / default / small）
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        applyTier();
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    private void applyTier() {
        field.setFont(tierFont(tier));
        minusBtn.setPreferredSize(new Dimension(BTN_W, tierHeight(tier)));
        plusBtn.setPreferredSize(new Dimension(BTN_W, tierHeight(tier)));
    }

    /**
     * 显式同步内嵌 LAF JTextField 的 token 配色（S-6 组件节最小方案）：
     * 输入区不透明度关闭、由外层圆角底透出（dark 下不再出现 LAF 白底黑字），
     * 文字/光标走主题 token；主题切换与禁用切换时重新同步。
     */
    private void syncFieldLook() {
        field.setOpaque(false);
        field.setBackground(isEnabled() ? theme().getFillBlank() : theme().getFillBase());
        field.setForeground(isEnabled() ? theme().getTextPrimary() : theme().getTextDisabled());
        field.setDisabledTextColor(theme().getTextDisabled());
        field.setCaretColor(theme().getTextPrimary());
    }

    /**
     * 主题变更：重绘外框/圆角底并重新同步内嵌输入区 token 配色。
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (field == null) return;   // B7：构造中断保护——构造器 IAE 时基类已注册监听、字段未赋值
        syncFieldLook();
    }

    /**
     * 外框圆角（S-6 圆角语义统一，arc=直径语义）：{@code radiusBase*2}（半径 4px，
     * 与输入家族一致）。
     *
     * @return 圆角直径（像素，arc 语义）
     */
    private float borderRadius() {
        return theme().getRadiusBase() * 2f;
    }

    /** 外框底色：启用 fillBlank（light #FFFFFF 与旧白底一致）、禁用 fillBase。 */
    private Color shellBg() {
        return isEnabled() ? theme().getFillBlank() : theme().getFillBase();
    }

    /** 外框描边 ink：启用 controlBorder（Wave3 ⑥ N1，≥3:1）、禁用 borderLight；
     *  invalid 时 danger 派生到 ≥3.0:1。 */
    private Color borderInk() {
        if (invalid) {
            return org.swelement.core.ElementTheme.ensureContrastMemo(
                    theme().getDanger(), theme().getFillBlank(), 3.0f);
        }
        return isEnabled() ? theme().getControlBorder() : theme().getBorderLight();
    }

    /**
     * 绘制整体圆角底（步进按钮与输入区都透出该底色）。
     * 圆角外框在 {@link #paintChildren} 末尾叠画，避免被子组件底色覆盖。
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float arc = borderRadius();
        g2.setColor(shellBg());
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
        g2.dispose();
    }

    /**
     * 子组件（步进按钮/输入区）先裁剪进圆角轮廓再绘制，随后叠画 1px 圆角外框——
     * 外框画在子组件之上，步进按钮只保留内侧 1px 分隔线（S-6）。
     */
    @Override
    protected void paintChildren(Graphics g) {
        float arc = borderRadius();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.clip(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
        super.paintChildren(g2);
        g2.dispose();
        Graphics2D b = (Graphics2D) g.create();
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        b.setColor(borderInk());
        b.setStroke(new BasicStroke(1f));
        b.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc));
        b.dispose();
    }

    /**
     * 获取当前数值。空态下返回底层遗留值（不可依赖——判空请用 {@link #getValueOrNull()}）。
     *
     * @return 当前值
     */
    public double getValue() { return value; }

    /**
     * 获取当前数值（可空读口，W12-T5）：空态（{@link #clear()} / {@code setFormValue("")} 后）
     * 返回 null；其余与 {@link #getValue()} 同源（构造恒有值——既有调用方零破坏）。
     *
     * @return 当前值，空态为 null
     */
    public Double getValueOrNull() { return empty ? null : Double.valueOf(value); }

    /**
     * 清除数值（W12-T5 可空语义）：显式进空态——{@link #getValueOrNull()} 返回 null、
     * {@link #getFormValue()} 返回 ""、输入区文本清空（空态且有占位时显示占位）。
     * 空态下底层 value 保持遗留值（不归 0——0 可能越出 [min, max] 钳制不变量），
     * 步进/键盘/滚轮等写值通道基于该遗留值经 {@link #setValue(double)} 解除空态。
     * 不触发值监听器（数值未变化——监听器为值变化回调）。
     */
    public void clear() {
        this.empty = true;
        updateAccessibleName();
        field.setText("");
        field.repaint();
    }

    /**
     * 设置空态占位文本（W12-T5）：空态（{@link #clear()} / {@code setFormValue("")} 后）且
     * 输入区无文本且未聚焦时，输入区居中叠画占位——textPlaceholder 墨（提示文字豁免对比度
     * 断言，AstInput paintPlaceholder 同口径）。
     *
     * @param s 占位文本，不能为 null
     * @throws IllegalArgumentException 如果 s 为 null
     */
    public void setPlaceholder(String s) {
        if (s == null) throw new IllegalArgumentException("placeholder must not be null");
        this.placeholder = s;
        updateAccessibleName();
        field.repaint();
    }

    /**
     * 获取生效占位文本（W12-T5 配对 getter）：显式 {@link #setPlaceholder} 值优先，null 回落 ""。
     *
     * @return 当前生效占位文本（默认空串=不显示占位）
     */
    public String getPlaceholder() { return effectivePlaceholder(); }

    /** 生效占位文本单一来源（显示 + a11y 同源）：显式值优先，null 回落 ""（默认空白）。 */
    private String effectivePlaceholder() {
        return placeholder != null ? placeholder : "";
    }

    /**
     * 设置数值，自动按 precision 归一并 clamp 到 [min, max] 范围内。
     * 值变化时触发 {@link #setValueListener} 回调。
     * <p>
     * 精度归一保证「显示=取值」不变式：旧实现 commitText 直存 parse 值，
     * precision=0 时输入 50.123 显示 "50" 但 getValue()/getFormValue() 返回 50.123。
     * <p>
     * W12-T5 写值通道语义：任何写值（含与底层遗留值同值的短路路径）恒解除空态
     * （构造恒有值——程序写值后 getValueOrNull 恒非空）；解除空态时数值未变化
     * （同值短路）不触发监听器（监听器为值变化回调），数值变化路径照常触发。
     *
     * @param v 要设置的值
     */
    public void setValue(double v) {
        double factor = Math.pow(10, precision);
        double clamped = clamp(Math.round(v * factor) / factor);   // 先归一再 clamp，边界不越界
        if (clamped == value && !empty) { field.setText(format(value)); return; }   // W12-T5：空态下同值也须出空态
        double prev = value;   // W12-T5：先留原值——判「数值是否真变化」须用写前值（写后 value==clamped 恒真）
        this.value = clamped;
        this.empty = false;   // W12-T5：写值通道解除空态（setRange 重钳经本口同样解除）
        updateAccessibleName();   // M3-14：值变化联动 AccessibleName
        field.setText(format(value));
        if (clamped == prev) return;   // W12-T5：空态同值出空态——数值未变化不误触监听器
        if (valueListener != null) valueListener.accept(value);                       // legacy 槽先（原体）
        for (java.util.function.Consumer<Double> l : valueListeners.snapshot()) l.accept(value);   // A5 多播
    }

    // ===================== W12-T1（2026-11-15）：范围/步进 setter 组 + getters =====================

    /**
     * 设置取值范围（W12-T1）：字段 {@code min}/{@code max} 既有，纯补公开口子。
     * <p>校验随构造器先例口径：{@code min > max} 与量程超 ±{@link #RANGE_LIMIT} 均抛
     * {@link IllegalArgumentException}（消息同构造器）。</p>
     * <p>设置后经既有 {@link #setValue(double)} 通道重钳当前值：越界即回 [min, max] 边界
     * （监听器按 setValue 既有语义触发）；界内同值非空态走 setValue 短路、空态则解除空态
     * （两路径数值均未变化——不误触发监听器，W12-T5 写前留值判别）。</p>
     *
     * @param min 最小值
     * @param max 最大值
     * @throws IllegalArgumentException min &gt; max 或量程超 ±1e15
     */
    public void setRange(double min, double max) {
        if (min > max) throw new IllegalArgumentException("min > max");
        if (min < -RANGE_LIMIT || max > RANGE_LIMIT)
            throw new IllegalArgumentException("range too wide for precise integer display");
        this.min = min;
        this.max = max;
        setValue(this.value);   // 既有通道重钳：越界回边界；界内同值短路（不触发监听器）
    }

    /**
     * 获取允许的最小值（W12-T1）。
     *
     * @return 最小值
     */
    public double getMin() { return min; }

    /**
     * 获取允许的最大值（W12-T1）。
     *
     * @return 最大值
     */
    public double getMax() { return max; }

    /**
     * 设置步进值（W12-T1）：校验随构造器先例口径（&lt;=0 抛 {@link IllegalArgumentException}）。
     * 键盘上下箭头、+/− 步进按钮与滚轮（II4）共用本字段，下一次次步进即生效。
     *
     * @param s 步进值（必须 &gt; 0）
     * @throws IllegalArgumentException s &lt;= 0
     */
    public void setStep(double s) {
        if (s <= 0) throw new IllegalArgumentException("step must be > 0");
        this.step = s;
    }

    /**
     * 获取步进值（W12-T1）。
     *
     * @return 步进值
     */
    public double getStep() { return step; }

    /**
     * M3-14 无障碍基础：AccessibleName = a11y.value（当前值，格式与显示文本同源
     * {@link #format(double)}），构造与 setValue/clear/setPlaceholder 处联动更新。
     * <p>注：本组件构造器不收 placeholder（占位经 {@link #setPlaceholder} 后置），
     * 焦点目标（内层文本域）的语义名改用既有键 a11y.value 承载——与 AstSlider 同语义、
     * 未新增 i18n 键；W12-T5 空态 AccessibleName = 生效占位文本（AstInput「a11y=占位」
     * 同口径，未设占位为空串——无值时不再谎报遗留值）。</p>
     */
    private void updateAccessibleName() {
        this.field.getAccessibleContext().setAccessibleName(
                empty ? effectivePlaceholder() : AstMessages.getFmt("a11y.value", format(value)));
    }

    /**
     * 获取表单值。整数值返回干净整数串（如 "50"），小数返回浮点串；
     * 空态返回 ""（W12-T5 可空语义）。
     *
     * @return 表单字符串值，空态为 ""
     */
    @Override public String getFormValue() {
        if (empty) return "";   // W12-T5：空态分支
        double v = getValue();
        // 整数值返回干净的整数串（"50" 而非 "50.0"），更符合表单提交语义
        if (Double.isFinite(v) && v == Math.rint(v)) return Long.toString((long) v);
        return Double.toString(v);
    }
    /**
     * 设置表单值（表单/字符串通道，W12-T5 两口径分离——javadoc 写死）：空串（含全空白）
     * 显式进空态（{@link #clear()}——契约变化：原「空串→0」由可空语义替代，CHANGELOG 声明）；
     * null 口径不变（数值通道复位 0）；非空串解析为 double（解析失败设 0）。
     * 数值通道 {@link #setValue(double)} 无空串概念——任何写值恒解除空态。
     *
     * @param v 表单值字符串
     */
    @Override public void setFormValue(String v) {
        if (v != null && v.trim().isEmpty()) { clear(); return; }   // W12-T5：空串进空态（表单通道）
        try { setValue(v == null ? 0 : Double.parseDouble(v)); }
        catch (NumberFormatException e) { setValue(0); }
    }
    /**
     * 设置校验无效状态，无效时外框变为危险色（与 AstInput 同族：danger 派生到对 fillBlank ≥3.0:1）。
     *
     * @param inv true 表示校验不通过
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        repaint();
    }

    /** A5：注册值变化监听（多播，注册序触发）。null 抛 IAE。 */
    public void addValueListener(java.util.function.Consumer<Double> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        valueListeners.add(l);
    }

    /** A5：注销值变化监听。null/未注册无操作。 */
    public void removeValueListener(java.util.function.Consumer<Double> l) { valueListeners.remove(l); }

    /**
     * 设置值变化监听器。值变化时回调。
     *
     * @param l 监听器，不能为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addValueListener} /
     *     {@link #removeValueListener}。
     */
    @Deprecated
    public void setValueListener(Consumer<Double> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.valueListener = l;
    }

    /**
     * 设置禁用状态。禁用时文本框和步进按钮均不可交互。
     * <p>缺陷6修复：委托给标准 Swing 契约 {@link #setEnabled(boolean)}，
     * 保证 {@code setEnabled(false)} 与 {@code setDisabled(true)} 两条入口状态一致。</p>
     *
     * @param d true 禁用，false 启用
     */
    public void setDisabled(boolean d) {
        setEnabled(!d);
    }

    /**
     * 设置启用状态（缺陷6修复的根因入口）。
     * <p>原实现只重写了自家 {@code setDisabled(boolean)}，而调用方（如
     * ComponentShowcase）用标准 {@code setEnabled(false)} 时 disabled 标志与
     * 子组件完全不联动——外观灰化但步进按钮/输入区仍可交互。
     * 现以本方法为唯一真源，联动 disabled 标志、内嵌输入区与两侧步进按钮。</p>
     *
     * @param enabled true 启用，false 禁用
     */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        applyDisabledState(!enabled);
    }

    /**
     * 将禁用态应用到全部交互入口：disabled 标志、内嵌输入区（enabled + editable）、
     * 两侧步进按钮与主题配色（灰化）。
     *
     * @param d true 表示禁用
     */
    private void applyDisabledState(boolean d) {
        this.disabled = d;
        field.setEnabled(!d);
        field.setEditable(!d); // 禁用即拒绝编辑（缺陷6：原实现只断 enabled 未断 editable）
        minusBtn.setEnabled(!d);
        plusBtn.setEnabled(!d);
        syncFieldLook();
        repaint();
    }

    /**
     * 移出显示层级时停长按步进表（批 B，参照 AstIcon.removeNotify 停 spinLoop 先例）。
     * <p>
     * holdTimer 是本组件<b>直持</b>的 Swing Timer（不经 AnimationManager），基类 removeNotify
     * 的 {@code anim.stopAll()} 管不到它；且只在 StepButton 的 mouseReleased/mouseExited
     * 中停表——组件整体出层（切页/关窗/换页签）后按钮收不到任何鼠标事件，表将带着在途
     * 长按状态每 100ms 空转步进。此处一并复位 holding 标记（手势是瞬态，重挂后无按下态，
     * 不必在 addNotify 恢复）。
     */
    @Override
    public void removeNotify() {
        super.removeNotify();   // 先 super（库内纪律，AstAbstractComponent.removeNotify 同序）
        holdTimer.stop();
        holdingPlus = false;
        holdingMinus = false;
    }

    /**
     * 提交文本框内容：解析为 double 并 setValue，解析失败则恢复原值。
     * <p>缺陷6防御：禁用态下失焦/回车提交一律拒绝。</p>
     * <p>W12-T5：空态下提交失败（空白/垃圾串）维持空态空显示——显示空文本、
     * {@link #getFormValue()} 返回 ""、空态标志不解除（三态互恰，「显示=取值」不变式）；
     * 非空态提交失败维持原口径（恢复旧值文本）。</p>
     */
    private void commitText() {
        if (!isEnabled()) return;
        String t = field.getText().trim();
        if (t.isEmpty()) {
            if (empty) return;            // W12-T5：空态维持空态
            field.setText(format(value)); // 恢复（原口径）
            return;
        }
        try {
            double v = Double.parseDouble(t);
            setValue(v);
        } catch (NumberFormatException ex) {
            // W12-T5 修复轮 1：空态垃圾提交维持空态（回填遗留值文本会造出「显示 50 /
            // getFormValue "" / a11y 占位」三态互斥——破坏「显示=取值」不变式）
            field.setText(empty ? "" : format(value)); // 恢复
        }
    }

    /**
     * 执行一步步进：按 step 增加或减少，并按 precision 舍入。
     *
     * @param plus true 加步进，false 减步进
     */
    private void doStep(boolean plus) {
        if (disabled || !isEnabled()) return; // 缺陷6：所有交互入口判 isEnabled（禁用即拒绝）
        double v = value + (plus ? step : -step);
        // 处理浮点精度：用 precision 舍入
        double factor = Math.pow(10, precision);
        v = Math.round(v * factor) / factor;
        setValue(v);
    }

    /**
     * 将值限制在 [min, max] 范围内。
     *
     * @param v 原始值
     * @return clamp 后的值
     */
    private double clamp(double v) {
        if (Double.isNaN(v)) return min;   // NaN 穿透钳制（2026-10-05 审查修复）
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    /**
     * 格式化数值为字符串，精度为 0 时返回整数串。
     *
     * @param v 要格式化的值
     * @return 格式化后的字符串
     */
    private String format(double v) {
        if (precision == 0) return String.valueOf((long) Math.round(v));
        return String.format(java.util.Locale.ROOT, "%." + precision + "f", v);
    }

    @Override public Dimension getPreferredSize() { return new Dimension(140, tierHeight(tier)); }
    @Override public Dimension getMinimumSize() { return getPreferredSize(); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    // ===================== A1（2026-11-08）：焦点转发 ====================

    /** A1：焦点直达内层文本框（外层容器非停靠点）。 */
    @Override public boolean requestFocusInWindow() { return field.requestFocusInWindow(); }
    @Override public void requestFocus() { field.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return field.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return field.isFocusOwner(); }
    @Override public boolean hasFocus() { return field.hasFocus(); }

    /**
     * 步进按钮：AstIcon 加/减矢量符号，支持长按自动步进加速。
     * 按下时立即触发一次步进，400ms 后每 100ms 自动步进。
     */
    private final class StepButton extends AstInteractiveComponent {
        private final boolean plus;

        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：步进按钮（无文字图标控件，
         * 名称显式设置，规范 §3.8）。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.PUSH_BUTTON;
        }

        @Override
        protected String accessibleName() {
            return AstMessages.get(plus ? "inputnumber.step.increase" : "inputnumber.step.decrease");
        }

        StepButton(boolean plus) {
            this.plus = plus;
            setPreferredSize(new Dimension(BTN_W, tierHeight(tier)));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    doStep(plus);
                    if (plus) { holdingPlus = true; holdingMinus = false; }
                    else { holdingMinus = true; holdingPlus = false; }
                    holdTimer.setInitialDelay(400);
                    holdTimer.start();
                }
                @Override public void mouseReleased(MouseEvent e) {
                    holdingPlus = false; holdingMinus = false;
                    holdTimer.stop();
                }
                @Override public void mouseExited(MouseEvent e) {
                    holdTimer.stop();
                    holdingPlus = false; holdingMinus = false;
                }
            });
        }

        /**
         * 自绘步进按钮：fillBlank 底（hover 渐变到 fillBase、禁用 fillBase）、内侧
         * （加在左/减在右）1px 竖分隔线 + 居中加/减矢量符号（墨色随启用态，启用时断言
         * 对比度 >=4.5:1）。
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            float hover = hoverProgress();
            // 背景：fillBlank 底（light #FFFFFF 零变化；dark 下不再白底），hover 时渐变到 FILL_BASE
            Color bg = isEnabled()
                    ? (hover > 0.01f ? lerp(theme().getFillBlank(), theme().getFillBase(), hover)
                                     : theme().getFillBlank())
                    : theme().getFillBase();
            g2.setColor(bg);
            g2.fillRect(0, 0, w, h);
            // 左/右边框（内侧竖分隔线）：borderBase 对 fillBase 派生墨（Wave3 ⑥，与 B2 addon
            // 分隔线同公式同裁定——按钮/输入区交界是功能边界，最不利相邻面取 hover 侧 fillBase；
            // borderBase 原值 1.33:1 不达 1.4.11，controlBorder 对 fillBase 亦仅 2.94:1）
            g2.setColor(org.swelement.core.ElementTheme.ensureContrastMemo(
                    theme().getBorderBase(), theme().getFillBase(), 3.0f));
            if (plus) g2.drawLine(0, 0, 0, h);
            else g2.drawLine(w - 1, 0, w - 1, h);
            // 符号：AstIcon 加/减矢量绘制（替代原 +/− drawString 字形），
            // 12px 居中于 32px 宽步进按钮，墨色随启用态联动
            Color ink = isEnabled() ? theme().getTextPrimary() : theme().getTextDisabled();
            if (isEnabled()) assertContrast(theme().getTextPrimary(), bg, "AstInputNumber btn");
            int isz = 12;
            Graphics2D ig = (Graphics2D) g2.create();
            ig.translate((w - isz) / 2, (h - isz) / 2);
            AstIcon.paintIcon(ig, plus ? AstIcon.Type.PLUS : AstIcon.Type.MINUS, ink, isz, 0f);
            ig.dispose();
            g2.dispose();
        }

        /**
         * 步进按钮无独立自检（组件级 selfCheck 覆盖；空实现防基类断言重复执行）。
         */
        @Override
        protected void selfCheck() { }
    }

    // --- Self-check ---
    /**
     * 断言自检：步进按钮文字对比度、构造参数 IAE（min>max/step 0/precision 负/
     * null 监听器）、初值与 setValue 契约、步进/钳制与精度舍入。
     */
    @Override
    protected void selfCheck() {
        // 对比度：步进按钮文字 vs 按钮底（fillBlank，light #FFFFFF 与旧白底一致）
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "InputNumber btn text on fillBlank");
        // M3-14 无障碍基础：无 placeholder，AccessibleName = a11y.value（当前值），setValue 联动更新
        AstInputNumber a11yNum = new AstInputNumber(0, 100, 1, 50);
        assert AstMessages.getFmt("a11y.value", "50").equals(a11yNum.field.getAccessibleContext().getAccessibleName())
                : "AstInputNumber 初始 accessibleName 应为 当前值：50, got " + a11yNum.field.getAccessibleContext().getAccessibleName();
        a11yNum.setValue(8);
        assert AstMessages.getFmt("a11y.value", "8").equals(a11yNum.field.getAccessibleContext().getAccessibleName())
                : "AstInputNumber 改值后 accessibleName 应联动为 当前值：8, got " + a11yNum.field.getAccessibleContext().getAccessibleName();

        boolean threw = false;
        try { new AstInputNumber(10, 1, 1, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min > max"; threw = false;
        try { new AstInputNumber(0, 10, 0, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "step 0"; threw = false;
        try { new AstInputNumber(0, 10, 1, 0, -1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "precision -1"; threw = false;
        try { new AstInputNumber(0, 10, 1, 0).setValueListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

        // ---- W12-T1（2026-11-15）：setRange/setStep + getMin/getMax/getStep（字段 :54 纯补口子）----
        AstInputNumber rg = new AstInputNumber(0, 100, 1, 50);
        rg.setRange(0, 10);
        assert rg.getMin() == 0 && rg.getMax() == 10
                : "W12-T1 setRange 应可读回, got min=" + rg.getMin() + " max=" + rg.getMax();
        rg.setStep(2);
        assert rg.getStep() == 2 : "W12-T1 setStep 应可读回, got " + rg.getStep();
        // min>max IAE（消息随构造器先例口径）
        boolean rgThrew = false;
        try { rg.setRange(10, 1); } catch (IllegalArgumentException e) { rgThrew = true; }
        assert rgThrew : "W12-T1 setRange(10,1) 应抛 IAE";
        // step<=0 IAE（构造器同口径）
        boolean rgStepThrew = false;
        try { rg.setStep(0); } catch (IllegalArgumentException e) { rgStepThrew = true; }
        assert rgStepThrew : "W12-T1 setStep(0) 应抛 IAE";
        // 量程守卫（构造器同口径：±1e15）
        boolean rgWideThrew = false;
        try { rg.setRange(-1e16, 1e16); } catch (IllegalArgumentException e) { rgWideThrew = true; }
        assert rgWideThrew : "W12-T1 setRange 量程超 ±1e15 应抛 IAE";
        // setter 后经既有 setValue 通道重钳：值 50 → 新范围 [0,10] → 回边界 10
        AstInputNumber rgc = new AstInputNumber(0, 100, 1, 50);
        rgc.setRange(0, 10);
        assert rgc.getValue() == 10
                : "W12-T1 setRange 后应重钳越界值回边界, got " + rgc.getValue();
        // setStep 语义联动步进：doStep 通道（键盘/按钮/滚轮同源）走 step 字段——
        // 步进按钮 MOUSE_PRESSED/MOUSE_RELEASED 直派（既有缺陷6 钉同范式，离屏可断言；
        // KeyEvent 直派离屏无焦点宿主会被 DKFM 吞，不采用）
        rgc.setValue(0);
        rgc.setStep(2);
        long rgcTs = System.currentTimeMillis();
        rgc.plusBtn.dispatchEvent(new MouseEvent(rgc.plusBtn, MouseEvent.MOUSE_PRESSED,
                rgcTs, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
        rgc.plusBtn.dispatchEvent(new MouseEvent(rgc.plusBtn, MouseEvent.MOUSE_RELEASED,
                rgcTs + 10, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
        assert rgc.getValue() == 2
                : "W12-T1 setStep(2) 后步进应走新 step, got " + rgc.getValue();

        AstInputNumber n = new AstInputNumber(0, 100, 1, 50);
        assert n.getValue() == 50 : "initial 50";
        n.setValue(80);
        assert n.getValue() == 80 : "set 80";
        n.setValue(200); // clamp
        assert n.getValue() == 100 : "clamp to max 100";
        n.setValue(-10);
        assert n.getValue() == 0 : "clamp to min 0";
        // step
        n.setValue(50);
        // doStep via reflection not easy; test setValue precision
        AstInputNumber nf = new AstInputNumber(0, 10, 0.5, 0, 1);
        nf.setValue(2.5);
        assert nf.getValue() == 2.5 : "half value 2.5";
        assert nf.format(2.5).equals("2.5") : "format 2.5";

        // 精度归一回归：存储值恒按 precision 舍入，显示=取值
        //（旧缺陷：commitText 直存 parse 值，precision=0 时输入 50.123 显示 "50"
        //  但 getValue()/getFormValue() 返回 50.123）
        AstInputNumber ni = new AstInputNumber(0, 100, 1, 0, 0);
        ni.setValue(50.123);
        assert ni.getValue() == 50.0 : "precision=0 时存储值必须归一到整数, got " + ni.getValue();
        assert "50".equals(ni.getFormValue()) : "表单值与显示一致, got " + ni.getFormValue();
        AstInputNumber ni2 = new AstInputNumber(0, 10, 0.5, 0, 1);
        ni2.setValue(2.555);
        assert Math.abs(ni2.getValue() - 2.6) < 1e-9 : "precision=1 时按位舍入, got " + ni2.getValue();

        // listener
        final double[] got = {-1};
        n.setValueListener(v -> got[0] = v);
        n.setValue(30);
        assert got[0] == 30 : "listener fired";

        // ---- A5：监听器多播样板全套（T2-T4 逐字照抄此形态，Consumer 类型随组件）----
        AstInputNumber in = new AstInputNumber(0, 100, 1, 0);
        // ① 双监听按注册序都触发（② 后注册不覆盖 = ① 即证：l2 后注册、l1 仍收）
        final java.util.List<String> a5order = new java.util.ArrayList<String>();
        java.util.function.Consumer<Double> l1 = v -> a5order.add("一:" + v);
        java.util.function.Consumer<Double> l2 = v -> a5order.add("二:" + v);
        in.addValueListener(l1);
        in.addValueListener(l2);
        in.setValue(7d);   // 经 fire 点
        assert a5order.equals(java.util.Arrays.asList("一:7.0", "二:7.0"))
                : "① 双监听注册序触发: " + a5order;
        // ③ remove 幂等：remove(l1) 后仅 l2；二次 remove/remove(null)/remove(未注册) 无异常无效果
        a5order.clear();
        in.removeValueListener(l1);
        in.removeValueListener(l1);
        in.removeValueListener(null);
        in.removeValueListener(v -> {});
        in.setValue(8d);
        assert a5order.equals(java.util.Arrays.asList("二:8.0"))
                : "③ remove 幂等后仅 l2: " + a5order;
        // ④ add(null) IAE
        boolean a5threw = false;
        try { in.addValueListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "④ add(null) 应抛 IAE";
        // ⑤ 旧 setter 回归：原体逐字保留——null IAE 原样；legacy 槽先、多播后（顺序断言）
        java.util.function.Consumer<Double> l3 = v -> a5order.add("三:" + v);
        in.setValueListener(l3);
        a5threw = false;
        try { in.setValueListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "⑤ 旧 setter null 仍抛 IAE（原行为原样）";
        a5order.clear();
        in.setValue(9d);
        assert a5order.equals(java.util.Arrays.asList("三:9.0", "二:9.0"))
                : "⑤ legacy 先/多播后: " + a5order;
        // ⑥ 监听器强引用钉（全库样板一条，钉在本组件；实现见 strongListenerSelfCheck）
        strongListenerSelfCheck();

        // paint
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Num SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            try {
                AstInputNumber nn = new AstInputNumber(0, 100, 1, 50);
                nn.setBounds(0, 0, 140, 32);
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(140, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(Color.WHITE); gg.fillRect(0, 0, 140, 32);
                try { nn.paint(gg); } finally { gg.dispose(); }
                nn.setDisabled(true);
                Graphics2D gg2 = img.createGraphics();
                try { nn.paint(gg2); } finally { gg2.dispose(); }
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- S-6 圆角外框：边框走 arc=直径语义（radiusBase*2），边框画在子组件之上、四角圆润 ----
        final Throwable[] s6Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstInputNumber rn = new AstInputNumber(0, 100, 1, 50);
                rn.setBounds(0, 0, 140, 32);
                rn.doLayout();
                // 断言 1：圆角档 = radiusBase*2（arc 语义）
                assert rn.borderRadius() == theme().getRadiusBase() * 2f
                        : "InputNumber 外框圆角应为 radiusBase*2, got " + rn.borderRadius();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        140, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(Color.WHITE); gg.fillRect(0, 0, 140, 32);
                try { rn.paint(gg); } finally { gg.dispose(); }
                Color bb = theme().getControlBorder();
                // 断言 2：左缘中点应出现 1px controlBorder 外框（画在步进按钮底色之上；
                // Wave3 ⑥ N1 起外框墨=borderBase 派生 token，对 fillBlank ≥3:1）
                int edge = img.getRGB(0, 16);
                int dEdge = Math.abs(((edge >> 16) & 0xFF) - bb.getRed())
                        + Math.abs(((edge >> 8) & 0xFF) - bb.getGreen())
                        + Math.abs((edge & 0xFF) - bb.getBlue());
                assert dEdge <= 6 : "左缘中点应为 controlBorder 外框, px=" + Integer.toHexString(edge);
                // 断言 3：左上角 (0,0) 在圆角轮廓外，应为画布白（直角外框时代该点为按钮底/边界色）
                int corner = img.getRGB(0, 0);
                assert (corner & 0xFFFFFF) == 0xFFFFFF
                        : "外框四角应为圆角（角点落在轮廓外=画布色）, px=" + Integer.toHexString(corner);
                // 断言 4：invalid 外框 = danger 派生（≥3.0:1），且与常规 borderBase 不同
                rn.setInvalid(true);
                Graphics2D gi2 = img.createGraphics();
                gi2.setColor(Color.WHITE); gi2.fillRect(0, 0, 140, 32);
                try { rn.paint(gi2); } finally { gi2.dispose(); }
                int invEdge = img.getRGB(0, 16);
                assert invEdge != edge : "invalid 外框颜色应区别于常规 borderBase";
            } catch (Throwable t) { s6Err[0] = t; }
        }}); } catch (Throwable t) { s6Err[0] = t; }
        if (s6Err[0] != null) throw new RuntimeException(s6Err[0]);

        // ---- Wave3 ⑥ N1：外框/步进分隔线派生墨，双主题 ≥3:1（1.4.11）----
        String savedInbTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstInputNumber 外框墨 on 白底 (1.4.11)", 3.0f);
                // 步进分隔线：对最不利相邻面 fillBase（hover 侧按钮底）派生（B2 同公式）
                assertContrast(org.swelement.core.ElementTheme.ensureContrast(
                                theme().getBorderBase(), theme().getFillBase(), 3.0f),
                        theme().getFillBase(), tn + " AstInputNumber 步进分隔线 on fillBase (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedInbTheme);
        }
        // FormValueProvider 取值契约
        AstInputNumber fn2 = new AstInputNumber(0, 100, 1, 50);
        assert fn2.getFormValue().equals("50") : "AstInputNumber.getFormValue";
        fn2.setFormValue("75");
        assert fn2.getFormValue().equals("75") : "AstInputNumber.setFormValue";
        // W12-T5（2026-11-15）：setFormValue("") 进空态——原「empty→0」契约由可空语义替代（CHANGELOG 声明）
        fn2.setFormValue("");
        assert "".equals(fn2.getFormValue()) && fn2.getValueOrNull() == null
                : "W12-T5 setFormValue(\"\") 应进空态, got '" + fn2.getFormValue() + "'";
        // null 口径不变（数值通道复位 0——setValue 数值通道恒出空态）
        fn2.setFormValue(null);
        assert "0".equals(fn2.getFormValue()) && fn2.getValueOrNull() == 0d
                : "W12-T5 setFormValue(null) 口径不变（→0）, got '" + fn2.getFormValue() + "'";

        // ---- W12-T5（2026-11-15）可空语义钉：构造恒有值 + clear/getValueOrNull/占位 + 写值出空态 ----
        {
            // ① 构造恒有值零破坏钉（既有调用方 getValue 恒非空零破坏；初值 0 也是「有值」）
            AstInputNumber e5 = new AstInputNumber(0, 100, 1, 50);
            assert e5.getValueOrNull() != null && e5.getValueOrNull() == 50d
                    : "W12-T5 构造恒有值：getValueOrNull 应非空";
            AstInputNumber e5z = new AstInputNumber(0, 100, 1, 0);
            assert e5z.getValueOrNull() != null && e5z.getValueOrNull() == 0d
                    : "W12-T5 构造初值 0 也是「有值」（空态只经 clear/setFormValue(\"\") 进入）";
            // ② clear 钉：getValueOrNull null + 表单值空串 + field 文本空
            e5.clear();
            assert e5.getValueOrNull() == null : "W12-T5 clear 后 getValueOrNull 应 null";
            assert "".equals(e5.getFormValue())
                    : "W12-T5 clear 后 getFormValue 应空串, got '" + e5.getFormValue() + "'";
            assert e5.field.getText().isEmpty() : "W12-T5 clear 后显示文本应空";
            // ③ 写值通道解除空态（setValue 等价口后非空）
            e5.setValue(7);
            assert e5.getValueOrNull() != null && e5.getValueOrNull() == 7d
                    : "W12-T5 setValue 后非空";
            assert "7".equals(e5.getFormValue()) : "W12-T5 setValue 后表单值恢复";
            // ③-b 空态同值 setValue：短路路径也必须出空态，但不误触监听器（数值未变）
            AstInputNumber e5b = new AstInputNumber(0, 100, 1, 50);
            final int[] e5fired = {0};
            java.util.function.Consumer<Double> e5L = new java.util.function.Consumer<Double>() {
                /** 计数回调。 */
                public void accept(Double v) { e5fired[0]++; }
            };
            e5b.addValueListener(e5L);
            e5b.clear();
            e5b.setValue(50);   // 与底层遗留值同值——短路路径出空态
            assert e5b.getValueOrNull() == 50d : "W12-T5 空态下同值 setValue 应出空态";
            assert e5fired[0] == 0 : "W12-T5 出空态（数值未变）不应触发监听器, fired=" + e5fired[0];
            // ④ 占位双口径 + 空态显示（textPlaceholder 墨，未聚焦离屏绘制）
            AstInputNumber e5p = new AstInputNumber(0, 100, 1, 50);
            assert "".equals(e5p.getPlaceholder()) : "W12-T5 默认占位为空串（输入区空白）";
            e5p.setPlaceholder("请输入数量");
            assert "请输入数量".equals(e5p.getPlaceholder()) : "W12-T5 显式占位读回";
            boolean e5threw = false;
            try { e5p.setPlaceholder(null); } catch (IllegalArgumentException ex) { e5threw = true; }
            assert e5threw : "W12-T5 setPlaceholder(null) 应抛 IAE";
            e5p.clear();
            e5p.setSize(140, 32);
            e5p.doLayout();
            java.awt.image.BufferedImage e5img = new java.awt.image.BufferedImage(
                    140, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D e5g = e5img.createGraphics();
            e5g.setColor(Color.WHITE); e5g.fillRect(0, 0, 140, 32);
            try { e5p.paint(e5g); } finally { e5g.dispose(); }
            Color ph5 = theme().getTextPlaceholder();
            int phHits = 0, prHits = 0;
            for (int y = 8; y < 24; y++)
                for (int x = BTN_W + 4; x < 140 - BTN_W - 4; x++) {
                    Color p = new Color(e5img.getRGB(x, y));
                    int dPh = Math.abs(p.getRed() - ph5.getRed())
                            + Math.abs(p.getGreen() - ph5.getGreen())
                            + Math.abs(p.getBlue() - ph5.getBlue());
                    Color pr = theme().getTextPrimary();
                    int dPr = Math.abs(p.getRed() - pr.getRed())
                            + Math.abs(p.getGreen() - pr.getGreen())
                            + Math.abs(p.getBlue() - pr.getBlue());
                    if (dPh <= 60) phHits++;
                    if (dPr <= 30) prHits++;
                }
            assert phHits >= 2 : "W12-T5 空态输入区应以 textPlaceholder 绘制占位, hits=" + phHits;
            assert prHits == 0 : "W12-T5 空态输入区不应有值墨 textPrimary, hits=" + prHits;
            // ⑤-b（修复轮 1）空态垃圾提交三态一致钉：键入非法串提交（回车→postActionEvent→
            //     构造器 addActionListener→commitText→catch 路径）→ 维持空态——显示仍空 +
            //     getFormValue 仍 "" + getValueOrNull 仍 null + a11y 仍占位（三态互恰，
            //     「显示=取值」不变式——修复前 catch 回填遗留值文本与空态标志互斥）
            AstInputNumber e5c = new AstInputNumber(0, 100, 1, 50);
            e5c.setPlaceholder("请输入数量");
            e5c.clear();
            e5c.field.setText("abc");
            e5c.field.postActionEvent();   // 真实提交路径（同步触发 ActionEvent→commitText）
            assert e5c.field.getText().isEmpty()
                    : "W12-T5 修复轮1 空态垃圾提交后显示应仍空, got '" + e5c.field.getText() + "'";
            assert "".equals(e5c.getFormValue()) && e5c.getValueOrNull() == null
                    : "W12-T5 修复轮1 空态垃圾提交后 getFormValue 应仍空串";
            assert "请输入数量".equals(e5c.field.getAccessibleContext().getAccessibleName())
                    : "W12-T5 修复轮1 空态垃圾提交后 a11y 应仍占位, got "
                      + e5c.field.getAccessibleContext().getAccessibleName();
            // 对照：非空态垃圾提交维持原口径（恢复旧值文本、值不变）
            AstInputNumber e5d = new AstInputNumber(0, 100, 1, 50);
            e5d.field.setText("abc");
            e5d.field.postActionEvent();
            assert "50".equals(e5d.field.getText()) && e5d.getValueOrNull() == 50d
                    : "W12-T5 修复轮1 非空态垃圾提交应恢复旧值（原口径）, got '" + e5d.field.getText() + "'";
        }

        // 尺寸档位（R1）：高度 40/32/28
        AstInputNumber sz = new AstInputNumber(0, 100, 1, 50);
        assert sz.getPreferredSize().height == 32 : "InputNumber DEFAULT height 32, got " + sz.getPreferredSize().height;
        sz.setSize(AstInputNumber.SIZE_SMALL);
        assert sz.getPreferredSize().height == 28 : "InputNumber SMALL height 28, got " + sz.getPreferredSize().height;
        sz.setSize(AstInputNumber.SIZE_LARGE);
        assert sz.getPreferredSize().height == 40 : "InputNumber LARGE height 40, got " + sz.getPreferredSize().height;
        boolean t4 = false;
        try { sz.setSize(9); } catch (IllegalArgumentException e) { t4 = true; }
        assert t4 : "InputNumber invalid tier throws";

        // ---- dark 白底回归：步进按钮底 token 化后，深色主题下底色不再为纯白 ----
        // （按钮底曾硬编码 Color.WHITE，dark 下白底浅字；离屏绘制统计验证 → finally 恢复主题）
        String savedInDarkTheme = theme().getName();
        final Throwable[] inDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    assertContrast(theme().getTextPrimary(), dfb, "InputNumber btn text (" + dark + ")");
                    AstInputNumber dn = new AstInputNumber(0, 100, 1, 50);
                    dn.setSize(140, 32);
                    dn.doLayout();
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            140, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dn.paint(dgg); } finally { dgg.dispose(); }
                    // 只统计左右步进按钮列（中央 JTextField 底为 LAF 面，不在本治理范围）：
                    // 按钮底应大面积为 fillBlank 且不残留纯白底
                    int fbCount = 0, whiteCount = 0, total = 0;
                    for (int y = 0; y < 32; y++)
                        for (int x = 0; x < 140; x++) {
                            if (x >= BTN_W && x < 140 - BTN_W) continue;
                            int p = dimg.getRGB(x, y);
                            if ((p >>> 24) < 8) continue;
                            total++;
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (dS <= 6) fbCount++;
                            if ((p & 0xFFFFFF) == 0xFFFFFF) whiteCount++;
                        }
                    assert fbCount * 2 > total
                            : dark + " 步进按钮底应大面积为 fillBlank, fbCount=" + fbCount + "/" + total;
                    assert whiteCount < 50 : dark + " 步进按钮不应残留纯白底, whiteCount=" + whiteCount;
                }
            } catch (Throwable t) { inDarkErr[0] = t; }
        }}); } catch (Throwable t) { inDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedInDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedInDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (inDarkErr[0] != null) throw new RuntimeException(inDarkErr[0]);
        assert savedInDarkTheme.equals(theme().getName()) : "InputNumber dark 分支后主题现场应恢复";

        // ---- 缺陷6 回归：禁用后所有交互入口必须拒绝（标准 setEnabled 与自家 setDisabled 两路）----
        // 根因：原实现只重写了自家 setDisabled，标准 setEnabled(false)（showcase 实际用法）
        // 下 disabled 标志与子组件不联动——外观灰化但按钮/输入区仍可交互。
        final Throwable[] disErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // 入口 A：标准 Swing API setEnabled(false)
                AstInputNumber da = new AstInputNumber(0, 100, 1, 50);
                da.setBounds(0, 0, 140, 32);
                da.doLayout();
                da.setEnabled(false);
                assert !da.isEnabled() : "缺陷6: setEnabled(false) 后 isEnabled 应为 false";
                assert da.disabled : "缺陷6: disabled 标志应与 setEnabled 联动";
                assert !da.minusBtn.isEnabled() && !da.plusBtn.isEnabled()
                        : "缺陷6: 禁用后步进按钮应不可交互";
                assert !da.field.isEnabled() && !da.field.isEditable()
                        : "缺陷6: 禁用后输入区应不可交互且不可编辑";
                // 合成点击减号按钮 → value 必须不变
                long ts = System.currentTimeMillis();
                da.minusBtn.dispatchEvent(new MouseEvent(da.minusBtn, MouseEvent.MOUSE_PRESSED,
                        ts, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                da.minusBtn.dispatchEvent(new MouseEvent(da.minusBtn, MouseEvent.MOUSE_RELEASED,
                        ts + 10, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                assert da.getValue() == 50d : "缺陷6: 禁用后点击减号值不得变化, got " + da.getValue();
                // 禁用视觉（灰化）：减号钮内部底色应为 fillBase 而非启用态 fillBlank
                java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                        140, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D dg = dimg.createGraphics();
                dg.setColor(Color.WHITE); dg.fillRect(0, 0, 140, 32);
                try { da.paint(dg); } finally { dg.dispose(); }
                Color dpx = new Color(dimg.getRGB(5, 16), true);
                Color fbase = theme().getFillBase();
                int dsum = Math.abs(dpx.getRed() - fbase.getRed())
                        + Math.abs(dpx.getGreen() - fbase.getGreen())
                        + Math.abs(dpx.getBlue() - fbase.getBlue());
                assert dsum <= 6 : "缺陷6: 禁用步进钮底应为灰化 fillBase, px=" + dpx;
                // 重新启用 → 交互恢复
                da.setEnabled(true);
                assert da.isEnabled() && da.minusBtn.isEnabled() && da.field.isEditable()
                        : "缺陷6: 重新启用后交互应恢复";
                da.minusBtn.dispatchEvent(new MouseEvent(da.minusBtn, MouseEvent.MOUSE_PRESSED,
                        ts + 20, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                da.minusBtn.dispatchEvent(new MouseEvent(da.minusBtn, MouseEvent.MOUSE_RELEASED,
                        ts + 30, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                assert da.getValue() == 49d : "缺陷6: 重新启用后步进应生效, got " + da.getValue();
                // 入口 B：自家 API setDisabled(true) 与标准 API 状态一致
                AstInputNumber db = new AstInputNumber(0, 100, 1, 50);
                db.setDisabled(true);
                assert !db.isEnabled() && db.disabled && !db.field.isEditable()
                        : "缺陷6: setDisabled(true) 应与 setEnabled(false) 状态一致";
            } catch (Throwable t) { disErr[0] = t; }
        }}); } catch (Throwable t) { disErr[0] = t; }
        if (disErr[0] != null) throw new RuntimeException(disErr[0]);

        // ---- 批 B：量程守卫（±1e15）+ holdTimer removeNotify 收口 ----
        // ① |min|/|max| 超 ±1e15 → IAE（超 2^53 无精确整数码，2^63 处 long 强转饱和）
        threw = false;
        try { new AstInputNumber(-1e16, 1e16, 1, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "批B 双侧量程超 ±1e15 应抛 IAE"; threw = false;
        try { new AstInputNumber(0, 1e16, 1, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "批B max 超 +1e15 应抛 IAE"; threw = false;
        try { new AstInputNumber(-1e16, 0, 1, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "批B min 超 -1e15 应抛 IAE";
        AstInputNumber wide = new AstInputNumber(-1e15, 1e15, 1, 999999999999999d, 0);
        assert "999999999999999".equals(wide.getFormValue())
                : "批B 域内大整数应精确显示, got " + wide.getFormValue();
        assert wide.format(1e15).equals("1000000000000000")
                : "批B 域边界 format 应精确, got " + wide.format(1e15);

        // ② holdTimer：长按启动后 removeNotify 必须停表（出层后无 mouseReleased/mouseExited 可停）
        final Throwable[] holdErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstInputNumber hn = new AstInputNumber(0, 100, 1, 50);
                hn.minusBtn.dispatchEvent(new MouseEvent(hn.minusBtn, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                assert hn.holdTimer.isRunning() : "批B 前置：长按应启动 holdTimer";
                hn.removeNotify();
                assert !hn.holdTimer.isRunning() : "批B removeNotify 应停止 holdTimer";
                assert !hn.holdingPlus && !hn.holdingMinus : "批B removeNotify 应清长按标记";
            } catch (Throwable t) { holdErr[0] = t; }
        }}); } catch (Throwable t) { holdErr[0] = t; }
        if (holdErr[0] != null) throw new RuntimeException(holdErr[0]);

        // B7：构造中断实例（构造器 IAE 残留监听）不得在主题切换时冒监听器噪声
        try {
            java.io.PrintStream savedErr = System.err;
            java.io.ByteArrayOutputStream errBuf = new java.io.ByteArrayOutputStream();
            System.setErr(new java.io.PrintStream(errBuf, true, "UTF-8"));
            try {
                ThemeManager.setCurrent("element-dark");
                ThemeManager.setCurrent("element-light");
            } finally {
                System.setErr(savedErr);
            }
            String b7Noise = new String(errBuf.toByteArray(), "UTF-8");
            assert !b7Noise.contains("theme listener")
                    : "B7：主题切换冒监听器噪声: " + b7Noise;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }

        // ---- A1（2026-11-08）：焦点直达内层 + hasFocus 镜像 + Tab 停靠（T1 同配方直连）----
        final Throwable[] inA1Err = {null};
        final javax.swing.JFrame[] inA1f = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("A1 num");
                f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
                f.add(new AstInputNumber(0, 100, 1, 50)); f.setVisible(true);
                inA1f[0] = f;
                // ① 外层 requestFocusInWindow → 焦点应直达内层 field（外层自聚焦即失败）
                ((java.awt.Container) f.getContentPane()).getComponent(0).requestFocusInWindow();
            }}); } catch (Throwable t) { inA1Err[0] = t; }
            if (inA1Err[0] != null) throw new RuntimeException(inA1Err[0]);
            // 焦点授予是异步的（原生窗口获焦事件排队），非 EDT 条件等待至内层获焦（EDT 空闲可派发）
            AwaitUtil.edtAwait(() -> {
                javax.swing.text.JTextComponent inner = innerText((java.awt.Container)
                        ((java.awt.Container) inA1f[0].getContentPane()).getComponent(0));
                return inner != null && inner.isFocusOwner();
            }, 3000, "AstInputNumber 焦点直达内层 field");
            // ② hasFocus 镜像；真实焦点宿主经 KFM 查询（isFocusOwner 已覆写为镜像内层，T1 配方）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                java.awt.Container outer = (java.awt.Container) ((java.awt.Container) inA1f[0].getContentPane()).getComponent(0);
                javax.swing.text.JTextComponent inner = innerText(outer);
                assert inner.isFocusOwner() : "requestFocusInWindow 应直达内层 field";
                assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != outer
                        : "外层不应成为焦点宿主";
                assert outer.hasFocus() : "hasFocus() 应镜像内层";
            }}); } catch (Throwable t) { inA1Err[0] = t; }
            if (inA1Err[0] != null) throw new RuntimeException(inA1Err[0]);
            // ③ Tab 停靠点：外层不在循环、内层在（FocusTraversalPolicy 离屏推导；
            //    焦点循环根是窗体本身——contentPane 非循环根，其 getFocusTraversalPolicy() 为 null）
            {
                java.awt.Container cycleRoot = inA1f[0];
                java.awt.FocusTraversalPolicy p = cycleRoot.getFocusTraversalPolicy();
                java.util.Set<java.awt.Component> fwd = new java.util.HashSet<java.awt.Component>();
                java.awt.Component c = p.getDefaultComponent(cycleRoot);
                for (int i = 0; i < 24 && c != null; i++) {
                    fwd.add(c);
                    c = p.getComponentAfter(cycleRoot, c);
                }
                java.awt.Container outer = (java.awt.Container) ((java.awt.Container) inA1f[0].getContentPane()).getComponent(0);
                assert !fwd.contains(outer) : "AstInputNumber 外层容器不应是 Tab 停靠点";
                assert fwd.contains(innerText(outer)) : "AstInputNumber 内层 field 应是 Tab 停靠点";
            }
            // ④ 点击装饰区聚焦（批次A清理③ 3.2，AstInput A1 ④ 同款锚点模板）：外层空隙 mousePressed
            //    → field.requestFocusInWindow 转发。判别力前提：锚点按钮先夺焦、edtAwait 确认失焦后
            //    再投外层 MOUSE_PRESSED；转发不存在时焦点仍停在锚点（edtAwait 超时即红）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JButton btn = new javax.swing.JButton("锚");
                ((java.awt.Container) inA1f[0].getContentPane()).add(btn);
                ((java.awt.Container) inA1f[0].getContentPane()).revalidate();
                btn.requestFocusInWindow();
            }}); } catch (Throwable t) { inA1Err[0] = t; }
            if (inA1Err[0] != null) throw new RuntimeException(inA1Err[0]);
            {
                java.awt.Container outer = (java.awt.Container) ((java.awt.Container) inA1f[0].getContentPane()).getComponent(0);
                final javax.swing.text.JTextComponent inner = innerText(outer);
                assert inner != null : "④ 前置：内层 field 应在";
                AwaitUtil.edtAwait(() -> !inner.isFocusOwner(), 3000,
                        "④ 前置失败：锚点按钮未能取走焦点（field 仍持有）");
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    outer.dispatchEvent(new MouseEvent(outer, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 2, 2, 1, false, MouseEvent.BUTTON1));
                }}); } catch (Throwable t) { inA1Err[0] = t; }
                if (inA1Err[0] != null) throw new RuntimeException(inA1Err[0]);
                AwaitUtil.edtAwait(() -> inner.isFocusOwner(), 3000,
                        "④ 点击外层装饰区应聚焦内层 field");
                assert inner.isFocusOwner() : "④ 点击外层装饰区应聚焦内层 field";
            }
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { inA1f[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        System.out.println("AstInputNumber self-check OK");
    }

    // ==================== 监听器强引用钉（2026-12-07，取代 A5 的 GC 哨兵钉）====================

    /**
     * 监听器强引用钉（全库样板一条，钉在本组件）：组件级监听器由组件强引用持有——除注册表外
     * 无强引用的匿名监听器在 GC 之后仍然存活、仍然回调。
     * 判别力：WeakReference 直接指向监听器本体；先经 {@link SelfCheckBase#forceGc()} 确认 GC
     * 确实发生，再断言监听器未被回收且回调计数增加。
     * 注册放独立方法（{@link #registerAnonymousListener}），避免调用帧的栈槽驻留干扰判别。
     */
    private static void strongListenerSelfCheck() {
        AstInputNumber g = new AstInputNumber(0, 100, 1, 0);
        final int[] fired = {0};
        java.lang.ref.WeakReference<java.util.function.Consumer<Double>> kept = registerAnonymousListener(g, fired);
        g.setValue(1d);
        assert fired[0] == 1 : "强引用钉：注册后监听应正常触发";
        org.swelement.core.SelfCheckBase.forceGc();
        assert kept.get() != null : "强引用钉：组件持有监听器，GC 之后不得被回收";
        g.setValue(2d);
        assert fired[0] == 2 : "强引用钉：GC 之后 fire 仍应回调, got " + fired[0];
    }

    /**
     * 注册匿名监听并返回其弱引用哨兵（独立方法：帧返回后监听器没有栈槽强引用驻留，
     * 只剩组件的强引用）。
     */
    private static java.lang.ref.WeakReference<java.util.function.Consumer<Double>> registerAnonymousListener(
            AstInputNumber g, final int[] fired) {
        java.util.function.Consumer<Double> anon = new java.util.function.Consumer<Double>() {
            /** 计数回调。 */
            @Override public void accept(Double v) { fired[0]++; }
        };
        g.addValueListener(anon);
        return new java.lang.ref.WeakReference<java.util.function.Consumer<Double>>(anon);
    }

    /**
     * 自检入口：验证参数校验、值 clamp、精度格式化、监听器回调、
     * 尺寸档位及渲染。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstInputNumber(0, 100, 1, 50).selfCheck();
    }

    /** A1 自检辅助：容器内首个文本组件（一级寻径——field 是直接子级）。 */
    private static javax.swing.text.JTextComponent innerText(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents())
            if (ch instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) ch;
        return null;
    }
}
