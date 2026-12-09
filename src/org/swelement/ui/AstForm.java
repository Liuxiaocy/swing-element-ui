package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * 表单组件 — 支持字段校验规则和错误提示动画。
 *
 * 用法：
 *   AstForm form = new AstForm();
 *   JTextField nameField = new JTextField(20);
 *   form.addField("姓名", nameField, new AstForm.RequiredRule());
 *   JTextField emailField = new JTextField(20);
 *   form.addField("邮箱", emailField, new AstForm.RequiredRule(), new AstForm.EmailRule());
 *   if (form.validateForm()) { System.out.println("校验通过"); }
 *
 * 运行时规则替换与值变更监听（W13-T1）：setFieldRules(label, rules...) 整体替换字段规则
 * 并联动清除旧错误；addFieldChangeListener((label, value) -> ...) 监听 provider 字段件
 * 值变化（适配表见该方法 javadoc；裸 JTextField/JComboBox 等非 provider 裸件不触发）。
 *
 * 注意：JPanel 继承自 java.awt.Container，已存在 void validate() 方法，
 * 故表单校验方法命名为 validateForm() 以避免返回类型冲突。
 */
public class AstForm extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstForm.class);

    /**
     * 标签位置（M3-12 常量体系统一）：枚举序数与旧 POS_* 常量严格一致
     * （{@code LabelPosition.LEFT.ordinal() == POS_LEFT == 0}），旧 int 调用经
     * {@link #setLabelPosition(int)} deprecated 通道继续可用；一致性由 selfCheck 逐值
     * 断言守护（int 常量须保持字面值：布局分支依赖编译期常量，不能取 ordinal()）。
     */
    public enum LabelPosition { LEFT, TOP, RIGHT }

    /** 标签位于字段左侧。@deprecated 用 {@link LabelPosition#LEFT}。 */
    @Deprecated
    public static final int POS_LEFT = 0;
    /** 标签位于字段上方。@deprecated 用 {@link LabelPosition#TOP}。 */
    @Deprecated
    public static final int POS_TOP = 1;
    /** 标签位于字段右侧。@deprecated 用 {@link LabelPosition#RIGHT}。 */
    @Deprecated
    public static final int POS_RIGHT = 2;
    /** 标签位置（POS_LEFT / POS_TOP / POS_RIGHT）。 */
    private int labelPosition = POS_LEFT;
    /** 标签固定宽度（仅 POS_LEFT 时生效）。 */
    private int labelWidth = 100;
    /** 字段区栅格：columns 列，列距 ELEMENT(16)，行距 XL(32)——间距 S1：GROUP(24)→XL(32) 行距拔高。 */
    private AstGrid fieldsGrid;
    /** 列数（1..4）。 */
    private int columns = 1;
    /** 标签宽度自适应开关。 */
    private boolean labelWidthAuto = false;
    /** 按钮区行（setActions 后非 null）：AstRow 承载——真左对齐且按钮间恰为 SM 档
     *  （JDK 8 FlowLayout LEFT 模式 moveComponents 会 x+=hgap，首组件落在
     *  insets.left+hgap 而非 0，无法像素断言，弃用）。 */
    private AstRow actionsPanel;

    /**
     * 尺寸档位常量。
     * <ul>
     *   <li>{@link #SIZE_LARGE} = 0（大号，高度 40px）</li>
     *   <li>{@link #SIZE_DEFAULT} = 1（默认，高度 32px）</li>
     *   <li>{@link #SIZE_SMALL} = 2（小号，高度 28px）</li>
     * </ul>
     * 仅下发到已实现 {@code setSize(int)} 的字段组件（如 AstInput / AstSelect）。
     */
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    /** 当前尺寸档位。 */
    private int sizeTier = SIZE_DEFAULT;
    /** POS_LEFT 标签单元格高度随档位（评审中-6）：40/32/28，与字段控件档位同高——
     *  原固定 28 使标签在 large 档 40px 字段旁顶对齐基准不一致。
     *  布局 T11 数组源迁移：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))（原注：与
     *  AstInput/AstSelect 的 TIER_HEIGHT 数值同源，轻微-14（ControlMetrics 收敛）落地后合并）。 */
    private int tierCellH(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }

    // --- Validation rules ---
    /**
     * 异步校验规则（2026-10-04 M2-8 补齐）：慢速/远程校验（用户名查重、唯一性检查等）
     * 在后台线程执行，不阻塞 EDT 与同步校验流。
     * <p>口径：本规则的 {@link #validate} 同步路径<b>恒返回 null</b>（通过）——异步规则
     * 不参与 {@link #validateForm()} 的同步判定，由 {@link #validateFormAsync} 统一调度：
     * 同步规则全部通过后，字段值在 EDT 上快照、全部 AsyncRule 的 {@link Checker} 在后台
     * 线程执行（<b>不得触碰任何 Swing 组件</b>），结果回 EDT 置错（与同步错误同一展示位）。
     * <p>Checker 抛异常按「后台校验执行异常」置错（i18n form.validation.async-error），
     * 不让异常在 EDT 外裸抛。
     */
    public static class AsyncRule implements ValidationRule {
        /** 后台校验函数：值 → 错误提示（null 通过）。在非 EDT 线程执行。 */
        public interface Checker { String check(String value, String fieldLabel); }

        private final Checker checker;

        /**
         * 构造异步规则。
         *
         * @param checker 后台校验函数（非 null）
         * @throws IllegalArgumentException checker 为 null
         */
        public AsyncRule(Checker checker) {
            if (checker == null) throw new IllegalArgumentException("checker must not be null");
            this.checker = checker;
        }

        /** 同步口径恒通过（见类注释）；真实校验经 {@link AstForm#validateFormAsync} 调度。 */
        @Override public String validate(String value, String fieldLabel) { return null; }

        /** 后台校验函数（包私有：validateFormAsync 调度取用）。 */
        Checker checker() { return checker; }
    }

    /**
     * 字段校验规则接口。
     * <p>
     * 实现此接口定义校验逻辑，返回 null 表示校验通过，返回非 null 字符串表示错误提示。
     */
    public interface ValidationRule {
        /**
         * 校验字段值。
         *
         * @param value      字段当前值
         * @param fieldLabel 字段标签文字（用于生成错误提示）
         * @return null 表示通过，错误提示字符串表示不通过
         */
        String validate(String value, String fieldLabel);
        // Return null if valid, error message string if invalid
    }

    /**
     * 必填校验规则：值不能为 null、空字符串或纯空白。
     */
    public static class RequiredRule implements ValidationRule {
        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel) {
            if (value == null || value.trim().isEmpty()) return AstMessages.getFmt("form.validation.required", fieldLabel);
            return null;
        }
    }

    /**
     * 最小长度校验规则。
     */
    public static class MinLengthRule implements ValidationRule {
        /** 最小字符数。 */
        private final int min;

        /**
         * 构造最小长度规则。
         *
         * @param min 最小字符数
         */
        public MinLengthRule(int min) { this.min = min; }

        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel) {
            if (value == null) return AstMessages.getFmt("form.validation.required", fieldLabel);
            if (value.length() < min) return AstMessages.getFmt("form.validation.minlength", fieldLabel, min);
            return null;
        }
    }

    /**
     * 最大长度校验规则。
     */
    public static class MaxLengthRule implements ValidationRule {
        /** 最大字符数。 */
        private final int max;

        /**
         * 构造最大长度规则。
         *
         * @param max 最大字符数
         */
        public MaxLengthRule(int max) { this.max = max; }

        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel) {
            if (value != null && value.length() > max) return AstMessages.getFmt("form.validation.maxlength", fieldLabel, max);
            return null;
        }
    }

    /**
     * 正则表达式校验规则。
     * <p>
     * 空值不校验（由 RequiredRule 负责），仅对非空值匹配正则。
     */
    public static class RegexRule implements ValidationRule {
        /** 编译后的正则表达式。 */
        private final java.util.regex.Pattern pattern;
        /** 校验失败时的错误提示。 */
        private final String message;

        /**
         * 构造正则校验规则。
         *
         * @param regex   正则表达式
         * @param message 校验失败时的错误提示
         */
        public RegexRule(String regex, String message) {
            this.pattern = java.util.regex.Pattern.compile(regex);
            this.message = message;
        }
        /**
         * 正则校验：空/纯空白放行（空值交由 RequiredRule 负责），非空但不匹配正则返回
         * 失败消息。
         *
         * @param value       待校验值
         * @param fieldLabel  字段标签（消息占位用）
         * @return null = 通过；非 null = 失败消息文本
         */
        public String validate(String value, String fieldLabel) {
            if (value == null || value.trim().isEmpty()) return null; // Let RequiredRule handle empty
            if (!pattern.matcher(value).matches()) return message;
            return null;
        }
    }

    /**
     * 邮箱格式校验规则。
     * <p>
     * 匹配 {@code xxx@xxx.xxx} 格式。
     */
    public static class EmailRule extends RegexRule {
        /** 构造邮箱校验规则。 */
        public EmailRule() { super("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", AstMessages.get("form.validation.email")); }
    }

    /**
     * 中国大陆手机号格式校验规则。
     * <p>
     * 匹配 1 开头的 11 位数字。
     */
    public static class PhoneRule extends RegexRule {
        /** 构造手机号校验规则。 */
        public PhoneRule() { super("^1[3-9]\\d{9}$", AstMessages.get("form.validation.phone")); }
    }

    /**
     * 类型校验规则：校验值是否为指定类型（数字或日期）。
     * <p>
     * 数字口径：解析前 trim（与空判定同口径，{@code " 5"} 不误报）；须为<strong>有限数</strong>——
     * {@code NaN}/{@code Infinity} 可被 {@code Double.parseDouble} 接受，但按非数值口径拒绝
     * （复审 P1：NaN 与任何数比较均为 false，放行会连带绕过 RangeRule 的范围比较）。
     */
    public static class TypeRule implements ValidationRule {
        /** 支持的类型枚举。 */
        public enum Kind { NUMBER, DATE }
        /** 校验类型。 */
        private final Kind kind;

        /**
         * 构造类型校验规则。
         *
         * @param k 要校验的类型
         */
        public TypeRule(Kind k) { this.kind = k; }

        /** {@inheritDoc} */
        public String validate(String value, String label) {
            if (value == null || value.trim().isEmpty()) return null;
            if (kind == Kind.NUMBER) {
                try {
                    double d = Double.parseDouble(value.trim());
                    if (Double.isNaN(d) || Double.isInfinite(d)) {
                        return AstMessages.getFmt("form.validation.number", label);
                    }
                    return null;
                } catch (NumberFormatException e) { return AstMessages.getFmt("form.validation.number", label); }
            }
            try { java.time.LocalDate.parse(value.trim(), java.time.format.DateTimeFormatter.ISO_LOCAL_DATE); return null; }   // trim 口径与 NUMBER 同源（二轮检验 P3）
            catch (Exception e) { return AstMessages.getFmt("form.validation.date", label); }
        }
    }

    /**
     * 数值范围校验规则：值须落在 [min, max]（双侧含边界）。
     * <p>
     * 空值（null/空白）视为通过——必填由 {@link RequiredRule} 负责；非数值串沿用
     * {@link TypeRule}（{@code Kind.NUMBER}）口径报「必须是数字」，{@code NaN}/
     * {@code Infinity} 同此口径（可被 parseDouble 接受但非有限数——NaN 与任何数比较
     * 均 false，会绕过范围比较，复审 P1）；解析前 trim——与空判定同口径，{@code " 5"}
     * 走范围判定而非误报「必须是数字」（复审 P3）。典型组合：
     * <pre>{@code
     * form.addField("数量", input,
     *         new TypeRule(TypeRule.Kind.NUMBER), new RangeRule(1, 100));
     * }</pre>
     */
    public static class RangeRule implements ValidationRule {
        /** 下界（含）。 */
        private final double min;
        /** 上界（含）。 */
        private final double max;

        /**
         * 构造数值范围规则。
         *
         * @param min 下界（含）
         * @param max 上界（含）
         * @throws IllegalArgumentException 当 min &gt; max 时
         */
        public RangeRule(double min, double max) {
            if (min > max) throw new IllegalArgumentException("min must be <= max: " + min + " > " + max);
            this.min = min;
            this.max = max;
        }

        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel) {
            if (value == null || value.trim().isEmpty()) return null;
            value = value.trim(); // 解析与空判定同口径（局部重绑定，不动调用方原值语义）
            double d;
            try {
                d = Double.parseDouble(value);
            } catch (NumberFormatException e) {
                return AstMessages.getFmt("form.validation.number", fieldLabel);
            }
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                // 非有限数：NaN 与任何数比较均 false 会直接放行，按数字错误口径拒绝（复审 P1）
                return AstMessages.getFmt("form.validation.number", fieldLabel);
            }
            if (d < min || d > max) {
                // 边界渲染为 String：MessageFormat 数值槽会千位分组（1000 → "1,000"），
                // 整数值同时去小数点（18.0 → "18"）
                return AstMessages.getFmt("form.validation.range", fieldLabel, fmtNum(min), fmtNum(max));
            }
            return null;
        }
    }

    /**
     * 日期范围校验规则：值（yyyy-MM-dd，与 {@link TypeRule} {@code Kind.DATE} 同格式口径）
     * 不早于 min、不晚于 max（双侧含边界；null 边界跳过该侧）。
     * <p>
     * 空值视为通过——必填由 {@link RequiredRule} 负责；非 yyyy-MM-dd 串沿用
     * TypeRule.DATE 口径报格式错误。
     */
    public static class DateRangeRule implements ValidationRule {
        /** 最早日期（含；null 跳过该侧）。 */
        private final java.time.LocalDate min;
        /** 最晚日期（含；null 跳过该侧）。 */
        private final java.time.LocalDate max;

        /**
         * 构造日期范围规则。
         *
         * @param min 最早日期（含；null 表示不设下界）
         * @param max 最晚日期（含；null 表示不设上界）
         * @throws IllegalArgumentException 双侧均为 null，或 min 晚于 max
         */
        public DateRangeRule(java.time.LocalDate min, java.time.LocalDate max) {
            if (min == null && max == null) {
                throw new IllegalArgumentException("at least one bound (min/max) must be non-null");
            }
            if (min != null && max != null && min.isAfter(max)) {
                throw new IllegalArgumentException("min must not be after max: " + min + " > " + max);
            }
            this.min = min;
            this.max = max;
        }

        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel) {
            if (value == null || value.trim().isEmpty()) return null;
            java.time.LocalDate d;
            try {
                d = java.time.LocalDate.parse(value.trim(), java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);   // trim 口径统一（二轮检验 P3）
            } catch (Exception e) {
                return AstMessages.getFmt("form.validation.date", fieldLabel);
            }
            if ((min != null && d.isBefore(min)) || (max != null && d.isAfter(max))) {
                return AstMessages.getFmt("form.validation.date-range", fieldLabel);
            }
            return null;
        }
    }

    /** 数值渲染（校验消息用）：整数值去小数点（18.0 → "18"），其余按 {@code Double.toString}。 */
    private static String fmtNum(double d) {
        if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    /**
     * 跨字段规则接口：校验需要读取其他字段当前值时实现（包级——查找函数由
     * {@link AstForm} 校验入口注入；业务侧开箱即用的跨字段比较请用 {@link CrossFieldRule}，
     * 或在 org.swelement.ui 包内实现本接口写自定义逻辑）。
     * <p>
     * {@link ValidationRule#validate(String, String)} 的默认实现返回 null（跳过）：
     * 无上下文时无法判定，AstForm 校验入口对 ContextualRule 总走三参分支，二参签名
     * 仅在表单外直接调用时兜底（不误报）。
     */
    interface ContextualRule extends ValidationRule {
        /**
         * 带上下文校验：可按字段标签读其他字段当前值参与判定。
         *
         * @param value        本字段当前值
         * @param fieldLabel   本字段标签文字（用于生成错误提示）
         * @param valueOfLabel 按标签取另一字段当前值（无该标签字段返回 null）
         * @return null 表示通过，错误提示字符串表示不通过
         */
        String validate(String value, String fieldLabel, java.util.function.Function<String, String> valueOfLabel);

        /** {@inheritDoc} 无上下文调用时跳过（返回 null，不误报）。 */
        @Override
        default String validate(String value, String fieldLabel) { return null; }

        /**
         * 本规则引用的对侧字段标签（依赖联动依据，AntD dependencies 联动语义的轻量版，
         * 见 {@code AstForm#validateFieldWithDependents}）：实时校验入口复检某字段后，
         * 按此把引用了该字段的其他字段一并复检——被引用方变更后，引用方的跨字段错误
         * 即时清除或浮现，不再陈旧滞留。默认 null（不声明依赖，不参与联动）。
         *
         * @return 依赖的字段标签；null 表示未声明
         */
        default String dependsOnLabel() { return null; }
    }

    /**
     * 跨字段校验规则（便捷构造，比较种类内置）：
     * <ul>
     *   <li>{@link #dateAfter(String)}——本字段日期须<strong>严格晚于</strong>指定字段日期
     *       （yyyy-MM-dd，与 {@link TypeRule} {@code Kind.DATE} 同格式口径；两侧任一为空
     *       或非该格式时跳过，格式问题归 TypeRule.DATE）；</li>
     *   <li>{@link #equalsField(String)}——本字段值须与指定字段值相等（null 视同空串；
     *       指定标签不存在时对侧按空串——本字段非空即报「不一致」，标签配置笔误尽早暴露）。</li>
     * </ul>
     * 两类规则均声明 {@link #dependsOnLabel()}（对侧标签）——对侧字段实时复检时本字段
     * 一并联动复检（复审 P2，AntD dependencies 轻量版）。
     * 典型用法（结束日期晚于开始日期 / 两次密码一致）：
     * <pre>{@code
     * form.addField("开始日期", start, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE));
     * form.addField("结束日期", end, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE),
     *         CrossFieldRule.dateAfter("开始日期"));
     * form.addField("确认密码", confirm, new RequiredRule(), CrossFieldRule.equalsField("密码"));
     * }</pre>
     * <p>构造形态说明：本类用<b>私有构造 + 静态工厂</b>而非库内其他规则的公有构造——
     * Kind 枚举决定比较语义，静态工厂是防非法组合（直接构造无法保证 kind 与参数语义
     * 匹配）的类型安全入口；自定义跨字段规则请实现 {@link ContextualRule}。</p>
     * <p>寻址口径：按 label 字符串寻址对侧字段，<b>重名 label 取先登记者</b>（与
     * getErrors 聚合口径一致）——依赖方变更触发的联动复检会命中所有含同义
     * ContextualRule 的字段。需要精确寻址时请保证字段 label 唯一。</p>
     */
    public static class CrossFieldRule implements ContextualRule {
        /** 比较种类。 */
        private enum Kind { DATE_AFTER, EQUALS }
        /** 比较种类。 */
        private final Kind kind;
        /** 对侧字段标签。 */
        private final String otherLabel;

        private CrossFieldRule(Kind kind, String otherLabel) {
            if (otherLabel == null || otherLabel.isEmpty()) {
                throw new IllegalArgumentException("otherLabel must not be null or empty");
            }
            this.kind = kind;
            this.otherLabel = otherLabel;
        }

        /**
         * 本字段日期须晚于 otherLabel 字段日期（严格晚于；两侧任一为空/非 yyyy-MM-dd 跳过）。
         *
         * @param otherLabel 对侧字段标签（非 null/非空）
         * @return 跨字段规则实例
         * @throws IllegalArgumentException otherLabel 为 null 或空串
         */
        public static CrossFieldRule dateAfter(String otherLabel) {
            return new CrossFieldRule(Kind.DATE_AFTER, otherLabel);
        }

        /**
         * 本字段值须与 otherLabel 字段值相等（null 视同空串）。
         *
         * @param otherLabel 对侧字段标签（非 null/非空）
         * @return 跨字段规则实例
         * @throws IllegalArgumentException otherLabel 为 null 或空串
         */
        public static CrossFieldRule equalsField(String otherLabel) {
            return new CrossFieldRule(Kind.EQUALS, otherLabel);
        }

        /** {@inheritDoc} 跨字段比较的对侧标签——被引用字段复检时本字段一并联动复检。 */
        @Override
        public String dependsOnLabel() { return otherLabel; }

        /** {@inheritDoc} */
        public String validate(String value, String fieldLabel, java.util.function.Function<String, String> valueOfLabel) {
            String other = valueOfLabel.apply(otherLabel);
            if (kind == Kind.EQUALS) {
                String a = value == null ? "" : value;
                String b = other == null ? "" : other;
                return a.equals(b) ? null
                        : AstMessages.getFmt("form.validation.cross.equals", fieldLabel, otherLabel);
            }
            // DATE_AFTER：空值/不可解析任一侧跳过（必填与格式归 RequiredRule/TypeRule.DATE）
            if (value == null || value.trim().isEmpty() || other == null || other.trim().isEmpty()) return null;
            java.time.LocalDate a, b;
            try {
                a = java.time.LocalDate.parse(value.trim(), java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);   // trim 口径统一（二轮检验 P3）
                b = java.time.LocalDate.parse(other.trim(), java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (Exception e) {
                return null;
            }
            return a.isAfter(b) ? null
                    : AstMessages.getFmt("form.validation.cross.date-after", fieldLabel, otherLabel);
        }
    }

    // --- Form fields ---
    /** 表单字段列表（保持添加顺序）。 */
    private final List<FormField> fields = new ArrayList<FormField>();
    /** 校验错误映射（按字段身份存储——审核 F15：重名 label 不再互相覆盖；
     *  对外聚合口径见 {@link #getErrors()}）。 */
    private final IdentityHashMap<FormField, String> fieldErrors =
            new IdentityHashMap<FormField, String>();

    /** 创建表单：字段区为单列 AstGrid（行为与旧版 BoxLayout+strut 逐像素一致），背景透明。 */
    public AstForm() {
        setLayout(new BorderLayout());
        setOpaque(false);
        fieldsGrid = new AstGrid(1, Space.MD, Space.XL); // 间距 S1：行距 lg(24)→xl(32)
        add(fieldsGrid, BorderLayout.CENTER);
    }

    /**
     * 设置标签位置（推荐入口：类型安全的标签位置枚举）。
     *
     * @param p 标签位置枚举（null 按 {@link LabelPosition#LEFT} 处理）
     */
    public void setLabelPosition(LabelPosition p) {
        setLabelPosition(p == null ? LabelPosition.LEFT.ordinal() : p.ordinal());
    }

    /**
     * 设置标签位置。
     *
     * @param p 位置常量，接受 {@link #POS_LEFT}、{@link #POS_TOP} 或 {@link #POS_RIGHT}
     * @throws IllegalArgumentException 当 p 不合法时
     * @deprecated 用 {@link #setLabelPosition(LabelPosition)}（M3-12 常量枚举统一；
     *             int 值 = LabelPosition 序数，两通道行为逐位一致）
     */
    @Deprecated
    public void setLabelPosition(int p) {
        if (p < POS_LEFT || p > POS_RIGHT) throw new IllegalArgumentException("label position");
        this.labelPosition = p;
    }

    /**
     * 设置标签固定宽度（仅 POS_LEFT 模式下生效）。
     *
     * @param w 标签宽度（像素）
     * @throws IllegalArgumentException 当 w 为负数时
     */
    public void setLabelWidth(int w) {
        if (w < 0) throw new IllegalArgumentException("label width");
        this.labelWidthAuto = false;
        this.labelWidth = w;
    }

    /** 设置整表尺寸档位：反射调用每个字段组件的 setSize(int)（AstInput/AstSelect 等已实现）。
     *  未实现该方法的组件（如原生 JTextField）静默跳过；之后新增的字段也自动套用当前档位。
     * @param tier 尺寸档位（见 {@code SIZE_SMALL}/{@code SIZE_LARGE}），不在合法范围时抛出异常 */
    public void setSize(int tier) {
        if (tier < SIZE_LARGE || tier > SIZE_SMALL) throw new IllegalArgumentException("size tier: " + tier);
        this.sizeTier = tier;
        for (FormField f : fields) {
            applySizeTier(f.input, tier);
            f.updateLabelCellHeight(); // 标签单元格高随档位（评审中-6）
        }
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

    /**
     * 获取当前尺寸档位。
     *
     * @return 尺寸档位常量
     */
    public int getSizeTier() { return sizeTier; }

    /**
     * 设置表单列数（1..4，默认 1）。字段按行优先顺序填充；
     * 列间距 ELEMENT(16)，行间距 XL(32)（间距 S1 拔高，与单列行为一致）。
     *
     * @param columns 列数
     * @throws IllegalArgumentException columns 越界时
     */
    public void setColumns(int columns) {
        if (columns < 1 || columns > 4) throw new IllegalArgumentException("columns: " + columns);
        this.columns = columns;
        remove(fieldsGrid);
        fieldsGrid = new AstGrid(columns, Space.MD, Space.XL); // 间距 S1：行距 lg(24)→xl(32)
        for (FormField f : fields) fieldsGrid.add(f);
        add(fieldsGrid, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** 获取当前列数。 */
    public int getColumns() { return columns; }

    /**
     * 首选尺寸补回尾随行距：AstGrid 行距只在行间生效，末字段后无行距计入首选高——
     * 此处补回一档行距（间距 S1：随行距 lg→xl），保持非空表单 pack() 语义与旧版一致。
     * 设有按钮区（setActions）时不补：按钮区自身上边距即区距，叠加会变 xl+section。
     */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        if (!fields.isEmpty() && actionsPanel == null) d.height += theme().getSpaceXl();
        return d;
    }

    /**
     * 标签宽度自适应：按最宽标签（含必填星号）测量。显式 setLabelWidth 优先级更高。
     */
    public void setLabelWidthAuto() {
        this.labelWidthAuto = true;
        applyAutoLabelWidth();
    }

    /**
     * 表单按钮区：左对齐（页面表单习惯）、按钮间 INLINE(8)、与字段区间距 SECTION(48)
     * （间距 S1：GROUP(24)→SECTION(48) 拔高；层级 8≤32&lt;48 ✓）。
     *
     * @param buttons 按钮组件（至少一个，不能含 null）
     * @throws IllegalArgumentException 参数为空或含 null
     */
    public void setActions(Component... buttons) {
        if (buttons == null || buttons.length == 0) {
            throw new IllegalArgumentException("buttons must not be empty");
        }
        for (Component b : buttons) {
            if (b == null) throw new IllegalArgumentException("button must not be null");
        }
        if (actionsPanel != null) remove(actionsPanel);
        actionsPanel = new AstRow(Space.SM); // 按钮间 INLINE(8)；无 FlowLayout 前导 hgap 偏差，首按钮 x=0
        for (Component b : buttons) {
            actionsPanel.add(b);
        }
        actionsPanel.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceSection(), 0, 0, 0)); // S1：上距 group→section(48)
        add(actionsPanel, BorderLayout.SOUTH);
        revalidate();
        repaint();
    }

    /** 测量所有标签（含星号）的最大自然宽度并应用。 */
    private void applyAutoLabelWidth() {
        int max = 0;
        for (FormField f : fields) {
            int w = f.lbl.getPreferredSize().width
                    + (f.star != null ? f.star.getPreferredSize().width : 0);
            max = Math.max(max, w);
        }
        if (max > 0) {
            labelWidth = max;
            for (FormField f : fields) f.updateLabelCellHeight();
        }
        revalidate();
        repaint();
    }

    /**
     * 通过反射调用字段组件的 {@code setSize(int)} 方法下发尺寸档位。
     * 不支持该方法的组件（如原生 JTextField）会被静默跳过。
     *
     * @param input 字段组件
     * @param tier  尺寸档位
     */
    private static void applySizeTier(JComponent input, int tier) {
        try {
            java.lang.reflect.Method m = input.getClass().getMethod("setSize", int.class);
            m.invoke(input, Integer.valueOf(tier));
        } catch (NoSuchMethodException ignored) {
            // 组件不支持尺寸档位（原生 Swing 组件等），跳过
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("setSize(int) 下发失败: " + input.getClass().getName(), e);
        }
    }

    /**
     * 添加表单字段（标签 + 输入组件 + 校验规则）。
     * <p>
     * 新增字段会自动套用表单当前的尺寸档位；provider 件另按类型自动挂载值变更适配器
     * （{@link #addFieldChangeListener} 的广播源，裸件不挂）。
     *
     * @param label 字段标签文字
     * @param input 输入组件（如 JTextField、AstInput 等）
     * @param rules 校验规则数组（可变参数，按顺序执行，遇到第一个失败即停止；
     *              事后可用 {@link #setFieldRules(String, ValidationRule...)} 整体替换）
     * @throws IllegalArgumentException 当 label 或 input 为 null 时
     */
    public void addField(String label, JComponent input, ValidationRule... rules) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        if (input == null) throw new IllegalArgumentException("input must not be null");
        applySizeTier(input, sizeTier); // 新增字段跟随表单当前档位
        FormField field = new FormField(label, input, rules);
        fields.add(field);
        fieldsGrid.add(field);
        mountFieldChangeAdapters(field); // W13-T1：值变更适配器按件类型挂载（未适配类型不挂）
        if (labelWidthAuto) applyAutoLabelWidth();
    }

    // ===================== 字段动态显隐/禁用（2026-11-05 批二） =====================

    /** 按 label 找字段（批二）。 */
    private FormField fieldByLabel(String label) {
        for (FormField f : fields) {
            if (f.label.equals(label)) return f;
        }
        return null;
    }

    /**
     * 设置字段可见性（2026-11-05 批二）：纯视觉显隐——<b>隐藏字段仍参与全量校验</b>
     * （与 AstDynamicForm 既有语义一致：分步表单非当前步字段隐藏，末步全量校验须能
     * 抓住其错误并跳回该步）。联动场景需要「隐藏即免校验」请用 validateFields
     * 子集校验或联动时增删规则。
     *
     * @param label   字段标签（addField 时的 label；无此字段抛 IllegalArgumentException）
     * @param visible 是否可见
     */
    public void setFieldVisible(String label, boolean visible) {
        FormField f = requireField(label, "setFieldVisible");
        f.setVisible(visible);
        revalidate();
        repaint();
    }

    /**
     * 设置字段输入件启停（2026-11-05 批二；禁用字段仍参与校验——禁用=只读展示，
     * 与可见性语义不同：隐藏=不存在）。
     *
     * @param label   字段标签
     * @param enabled 是否启用
     */
    public void setFieldEnabled(String label, boolean enabled) {
        FormField f = requireField(label, "setFieldEnabled");
        f.input.setEnabled(enabled);
    }

    /** 字段存在性守卫（批二）。 */
    private FormField requireField(String label, String what) {
        if (label == null) throw new IllegalArgumentException(what + ": label must not be null");
        FormField f = fieldByLabel(label);
        if (f == null) throw new IllegalArgumentException(what + ": no such field: " + label);
        return f;
    }

    // ===================== 字段规则整体替换与值变更监听（W13-T1，2026-11-15） =====================

    /**
     * 字段值变更监听器表（强引用：null 忽略 + identity 去重幂等 + 全操作 synchronized；匿名 lambda 可以直接传入）。
     */
    private final org.swelement.core.ListenerList<java.util.function.BiConsumer<String, String>>
            fieldChangeListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<String, String>>();

    /**
     * 整体替换字段校验规则（W13-T1）：以给定规则数组<b>整体替换</b>该字段在
     * {@link #addField} 时登记的规则（非追加——旧规则自此全部退场），复用 addField 的
     * 同一规则存储路径（字段行内规则数组），后续 {@link #validateForm()} /
     * {@link #validateField(String...)}/失焦与变更复检均按新规则判定。
     * <p>错误显示联动：替换时同步清除该字段既有错误态（错误行收起/红框撤除/
     * {@link #getErrors()} 聚合项消失）——旧规则产生的错误在新规则下语义不明，一律不
     * 保留；新规则下的错误在下一次校验（失焦/变更复检/显式 validate 族）按既有通道浮现。
     * <p>口径：
     * <ul>
     *   <li>label 未命中（含 null）抛 {@link IllegalArgumentException}——与
     *       setFieldVisible/setFieldError/focusField 等 requireField 族同一先例；</li>
     *   <li>重名 label 取先登记者（fieldByLabel 口径——与 getErrors 聚合/valueByLabel
     *       取值同口径）；</li>
     *   <li>rules 为 null 与 {@code addField} 同宽容口径（视为空规则数组）；</li>
     *   <li>清除面覆盖该字段全部错误态：规则校验错误与服务端注入错误
     *       （{@link #setFieldError(String, String)}）同存于字段错误态，替换时一并清除；</li>
     *   <li>必填星号按 addField 时的规则渲染，本方法不重渲——替换后需要星号联动的场景
     *       请重新 addField（或 AstDynamicForm rebuild）。</li>
     * </ul>
     *
     * @param label 字段标签（addField 时的 label）
     * @param rules 新校验规则数组（可变参数，整体替换）
     * @throws IllegalArgumentException label 为 null 或无此字段
     */
    public void setFieldRules(String label, ValidationRule... rules) {
        FormField f = requireField(label, "setFieldRules");
        f.rules = rules == null ? new ValidationRule[0] : rules;
        fieldErrors.remove(f);
        f.clearError();
    }

    /**
     * 注册字段值变更监听器（W13-T1）：任一<b>已适配 provider 字段件</b>的值变化时回调
     * {@code accept(label, 新值)}——label 为字段标签（addField 时的 label），新值与
     * {@link #getValues()} 值面同源（{@link FormValueProvider#getFormValue()} 口径：
     * AstInput/AstTextArea/AstAutoComplete 为全文文本，AstSwitch/AstCheckbox 为
     * "true"/"false"，AstTriStateCheckBox 为 "true"/"false"/"null"，AstRate 为数字串）。
     * <p><b>适配器挂载表</b>（{@link #addField} 时按字段件类型自动挂载，键入与程序赋值
     * 均触发；{@link AstDynamicForm} 继承同口径——build/rebuild 展开字段同样挂载）：
     * <ul>
     *   <li>{@link AstInput} → {@code addChangeListener(Consumer<String>)}（TextFieldSupport）</li>
     *   <li>{@link AstTextArea} → {@code addChangeListener(Consumer<String>)}（TextFieldSupport）</li>
     *   <li>{@link AstAutoComplete} → 内嵌 AstInput 通道（{@code getInput().addChangeListener}）</li>
     *   <li>{@link AstSwitch} → {@code addChangeListener(Consumer<Boolean>)}</li>
     *   <li>{@link AstCheckbox} → {@code addChangeListener(Consumer<Boolean>)}</li>
     *   <li>{@link AstTriStateCheckBox} → {@code addItemListener}（无 Consumer 口，事件时读值）</li>
     *   <li>{@link AstRate} → {@code addValueListener(Consumer<Float>)}</li>
     * </ul>
     * <p><b>不触发的组件（口径写死）</b>：非 provider 裸件（裸 {@link JTextField}/
     * {@link JComboBox} 等）不挂适配器，其值变化不产生本回调；其余 provider 件
     * （AstSelect/AstInputNumber/AstDatePicker/AstCascader/AstTimePicker/AstFloatField/
     * AstColorPicker/AstTreeSelect/AstUpload）暂未适配，同样不触发——后续批次按各件既有
     * 监听口扩充适配表。
     * <p>语义与生命周期：
     * <ul>
     *   <li>监听器经 {@link org.swelement.core.ListenerList} 强引用持有（null 忽略、identity 去重幂等）——匿名 lambda 可以直接传入，由表单持有；</li>
     *   <li>回调线程跟随值变化源线程（组件交互路径为 EDT，程序赋值请按 Swing 惯例在 EDT）；</li>
     *   <li>单监听器异常隔离（修复轮 1，ThemeManager.fireThemeChanged 同款）：监听器抛
     *       RuntimeException 被捕获并 AstLog 留痕（附监听器类名）——不影响其余监听器、
     *       不窜出值变化调用链；</li>
     *   <li>同值赋值是否触发随各件监听口既有语义（AstInput/AstTextArea 同值也发事件；
     *       AstSwitch/AstCheckbox/AstRate/AstTriStateCheckBox 同值早退不触发）；</li>
     *   <li>重名 label 的字段行各自独立触发（事件 label 相同，值取各自行的当前值）；
     *       {@link #removeField(String)}/{@link #clearFields()} 摘除字段时注销其适配器
     *       ——摘除后调用方即使仍持有输入组件并改值，也不再触发本回调；</li>
     *   <li>表单级 {@link #reset()} 经 setFormValue 回填初值同样视为值变化（触发回调）。</li>
     * </ul>
     *
     * @param listener 监听器（入参 label, 新值）；null 忽略
     */
    public void addFieldChangeListener(java.util.function.BiConsumer<String, String> listener) {
        fieldChangeListeners.add(listener);
    }

    /**
     * 广播字段值变化（适配器落点）：新值经既有取值通道（FormValueProvider 优先）读取，
     * 与 {@link #getValues()} 值面同源。
     * <p>单监听器异常隔离（修复轮 1，存量口径）：照 {@code ThemeManager.fireThemeChanged} 先例
     * 逐监听器 try/catch + AstLog 留痕附监听器类名——业务监听器抛 RuntimeException 不得吞掉
     * 其余监听器，也不得窜入 Swing 文本事件分发链（AstInput/AstTextArea 的 fire 在
     * DocumentListener 钩内）。
     */
    private void fireFieldChange(FormField f) {
        if (fieldChangeListeners.liveCount() == 0) return;
        String value = extractValue(f.input);
        for (java.util.function.BiConsumer<String, String> l : fieldChangeListeners.snapshot()) {
            try {
                l.accept(f.label, value);
            } catch (RuntimeException e) {
                // 单个监听器异常不影响其他——但留痕（ThemeManager 批二十一复审同款：
                // 空 catch 零日志禁止；B7 附监听器类名，半构造僵尸/真缺陷一眼定位）
                LOG.warn("field change listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * addField 时按字段件类型挂载值变更适配器（W13-T1 适配表，表面见
     * {@link #addFieldChangeListener} javadoc）。未命中适配表的类型不挂（裸件/未适配件
     * 不触发——javadoc 口径）。适配器由输入组件强引用持有；字段行记下注销动作，
     * 摘除字段时经 {@link #unmountFieldChangeAdapters} 逐一注销——调用方在摘除后
     * 仍持有输入组件并改值，不会再触发已摘除字段的回调。
     *
     * @param f 字段行（非 null）
     */
    private void mountFieldChangeAdapters(final FormField f) {
        JComponent in = f.input;
        if (in instanceof AstInput) {
            final AstInput src = (AstInput) in;
            java.util.function.Consumer<String> a = new java.util.function.Consumer<String>() {
                public void accept(String v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstTextArea) {
            final AstTextArea src = (AstTextArea) in;
            java.util.function.Consumer<String> a = new java.util.function.Consumer<String>() {
                public void accept(String v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstAutoComplete) {
            final AstInput src = ((AstAutoComplete) in).getInput();
            java.util.function.Consumer<String> a = new java.util.function.Consumer<String>() {
                public void accept(String v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstSwitch) {
            final AstSwitch src = (AstSwitch) in;
            java.util.function.Consumer<Boolean> a = new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstCheckbox) {
            final AstCheckbox src = (AstCheckbox) in;
            java.util.function.Consumer<Boolean> a = new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstTriStateCheckBox) {
            final AstTriStateCheckBox src = (AstTriStateCheckBox) in;
            java.awt.event.ItemListener a = new java.awt.event.ItemListener() {
                public void itemStateChanged(java.awt.event.ItemEvent e) { fireFieldChange(f); }
            };
            src.addItemListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeItemListener(a); } });
        } else if (in instanceof AstRate) {
            final AstRate src = (AstRate) in;
            java.util.function.Consumer<Float> a = new java.util.function.Consumer<Float>() {
                public void accept(Float v) { fireFieldChange(f); }
            };
            src.addValueListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeValueListener(a); } });
        }
        // 其余类型（裸 JTextField/JComboBox 等非 provider 裸件与未适配 provider 件）不挂——
        // addFieldChangeListener javadoc「不触发的组件」口径（javadoc 写死）
    }

    /** 摘除字段时注销其值变更适配器（与 {@link #mountFieldChangeAdapters} 登记的注销动作一一对应）。 */
    private static void unmountFieldChangeAdapters(FormField f) {
        for (Runnable r : f.changeAdapterRemovers) r.run();
        f.changeAdapterRemovers.clear();
    }

    // ===================== 运行时字段面（W9 批次 C：增删/服务端错误/定位/批量值） =====================

    /**
     * 运行时移除字段（W9 批次 C）：按 label 摘除字段——fields 列表与字段区栅格行同步移除，
     * 该字段的校验规则自此不再参与 {@link #validateForm()} 与 {@link #validateField(String...)}，
     * 错误态（错误行/红框/getErrors 聚合项）随行一并清除。
     * <p>口径：重名 label 摘除<b>先登记者</b>（{@code fieldByLabel} 取首，与 getErrors
     * 聚合/valueByLabel 同口径）；<b>未命中（含 null）no-op 不抛</b>——库内宽容先例
     * （getField 未知标签返回 null），调用方无需预检存在性。规格驱动的表单请用
     * {@code AstDynamicForm.removeFieldSpec} + {@code rebuild}（specs 与字段区同步重建）。
     *
     * @param label 字段标签（addField 时的 label；未命中 no-op）
     */
    public void removeField(String label) {
        FormField f = fieldByLabel(label);
        if (f != null) removeFormField(f);
    }

    /**
     * 移除全部字段（W9 批次 C）：逐字段走 {@link #removeField(String)} 同一内部路径——
     * fields 列表、字段区行、错误态三面同步清空。清空后 {@link #getValues()} 为空 Map、
     * {@link #validateForm()} 恒过；按钮区（setActions）不受影响。
     */
    public void clearFields() {
        for (FormField f : new ArrayList<FormField>(fields)) removeFormField(f);
    }

    /** 摘除单个字段的内部路径：注销适配器 + fields 列表 + fieldsGrid 行 + 错误态；自适应标签宽重算。 */
    private void removeFormField(FormField f) {
        unmountFieldChangeAdapters(f);
        fields.remove(f);
        fieldsGrid.remove(f);
        fieldErrors.remove(f);
        if (labelWidthAuto) applyAutoLabelWidth();
        revalidate();
        repaint();
    }

    /**
     * 注入/清除字段错误（W9 批次 C，服务端错误显示——el-form-item error 对应）：
     * message 非 null → 写入该字段错误态并经既有规则错误显示通道呈现（错误行展开 +
     * 抖动 + 红框），{@link #getErrors()} 即含该消息；message 为 null → 清除该字段
     * 错误（撤错误行、恢复边框）——未标错时清错为 no-op。
     * <p>与实时校验的关系：注入错误后用户编辑该字段会触发既有复检通道（已标错字段的
     * 变更即时复检）——编辑后规则通过则服务端错误随之消除，与规则错误同生命周期。
     *
     * @param label   字段标签
     * @param message 错误消息；null 表示清除该字段错误
     * @throws IllegalArgumentException label 为 null 或无此字段
     *                                  （setFieldVisible/setFieldEnabled 同口径）
     */
    public void setFieldError(String label, String message) {
        FormField f = requireField(label, "setFieldError");
        if (message != null) {
            fieldErrors.put(f, message);
            f.showError(message);
        } else if (fieldErrors.remove(f) != null) {
            f.clearError();
        }
    }

    /**
     * 聚焦字段（W9 批次 C，校验失败定位）：对字段输入组件 {@code requestFocusInWindow}——
     * provider 件经组件转发直达<b>内层</b>可聚焦件（AstInput/AstFloatField/AstAutoComplete
     * 的 A1 焦点转发链路），无内层文本框的组件（AstTimePicker/AstTriStateCheckBox 等）
     * 聚焦组件自身，裸件（JTextField）直接聚焦。组件须在已显示窗口内（Swing
     * requestFocusInWindow 前提），焦点授予异步到达。
     *
     * @param label 字段标签
     * @throws IllegalArgumentException label 为 null 或无此字段
     */
    public void focusField(String label) {
        requireField(label, "focusField").input.requestFocusInWindow();
    }

    /**
     * 滚动字段行进入可视区（W9 批次 C，校验失败定位）：字段行
     * {@code scrollRectToVisible(bounds)}——表单在 JScrollPane（或任意滚动容器）内时
     * 视口滚动至该字段行可见；不在任何滚动容器内时 no-op（scrollRectToVisible 沿父链
     * 上溯至最近可滚动祖先，均无则静默）。与 {@link #focusField(String)} 独立，可组合使用。
     *
     * @param label 字段标签
     * @throws IllegalArgumentException label 为 null 或无此字段
     */
    public void scrollToField(String label) {
        FormField f = requireField(label, "scrollToField");
        f.scrollRectToVisible(f.getBounds());
    }

    /**
     * 批量取值（W9 批次 C，v-model 对应）：按字段标签聚合当前值（保持字段添加顺序的
     * 有序 Map）。值面收口在 {@link FormValueProvider}——<b>非 provider 字段（裸
     * JTextField/JTextArea/JComboBox 及仅注册 extractor 的类型）跳过</b>，与
     * {@link #setValues(Map)} 回填面同一口径（「读得进而写不回」的非对称面比显式跳过
     * 更危险；注册表只读面 registerValueExtractor 同理不进值 Map）。
     * <p>重名 label 取<b>先登记者</b>（getErrors/valueByLabel 同口径）；返回防御性拷贝。
     *
     * @return 字段标签 → 当前值（仅 FormValueProvider 字段；无字段为空 Map）
     */
    public Map<String, String> getValues() {
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (FormField f : fields) {
            if (f.input instanceof FormValueProvider && !out.containsKey(f.label)) {
                out.put(f.label, ((FormValueProvider) f.input).getFormValue());
            }
        }
        return out;
    }

    /**
     * 批量回填（W9 批次 C）：按 label 逐字段 {@code setFormValue} 写回
     * （{@link FormValueProvider} 字段）。未命中 label <b>忽略</b>（宽容口径，与
     * {@link #removeField(String)} 未命中 no-op 同先例）；命中但非 provider 的字段
     * 跳过（与 {@link #getValues()} 值面同口径）；value 为 null 按各组件 setFormValue
     * 的宽容契约处理（如复位初值/置空串）。
     *
     * @param values 字段标签 → 目标值（非 null）
     * @throws IllegalArgumentException values 为 null
     */
    public void setValues(Map<String, String> values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        for (Map.Entry<String, String> e : values.entrySet()) {
            FormField f = e.getKey() == null ? null : fieldByLabel(e.getKey());
            if (f != null && f.input instanceof FormValueProvider) {
                ((FormValueProvider) f.input).setFormValue(e.getValue());
            }
        }
    }

    /**
     * 校验整个表单。
     * <p>
     * 遍历所有字段，依次执行其校验规则。第一个失败的规则会触发错误动画并记录到 errors 映射中。
     *
     * @return true 表示全部通过，false 表示存在校验失败的字段
     */
    public boolean validateForm() {
        fieldErrors.clear();
        boolean allValid = true;
        for (FormField f : fields) {
            f.touched = true;   // 全量提交后视为已触碰：后续依赖方变更的联动复检可亮其错（隐藏字段仍参与——AstDynamicForm 分步依赖）
            if (!validateField(f)) allValid = false;
        }
        return allValid;
    }

    /**
     * 部分字段校验（W9 批次 C）：只校验 labels 命中的字段——<b>范围外字段的错误不写入
     * 错误态</b>（错误行/红框/getErrors 聚合均不出现），范围外字段的<b>既有</b>错误也
     * 保持不动（「不写入」而非「校验后清除」——与全量 {@link #validateForm()} 的差别
     * 仅在评估范围，不复位任何范围外状态；全量的先清后验语义不变）。范围内字段复用
     * 单字段校验内部通道（跨字段规则三参分支、错误显示动画、修复即撤错均与失焦校验/
     * 全量校验同一口径），并视为已触碰（touched——后续依赖联动复检可亮其错）。
     * <p>口径：范围按 label 等值匹配全部命中字段（重名 label 全部入范围）；未知 label
     * 与 null 元素宽容跳过不抛（removeField 未命中 no-op 同先例）；空 labels（或 null
     * 数组）无字段须校验恒过。返回口径与 {@link #getErrors()} 聚合一致：范围内任一
     * 字段失败即 false。联动复检（validateFieldWithDependents）不在此通道——部分校验
     * 只评估显式圈定字段，不外溢依赖方。
     *
     * @param labels 待校验字段标签（可变参数）
     * @return true = 范围内全部字段通过
     */
    public boolean validateField(String... labels) {
        if (labels == null || labels.length == 0) return true;
        Set<String> scope = new HashSet<String>(Arrays.asList(labels));
        boolean allValid = true;
        for (FormField f : fields) {
            if (!scope.contains(f.label)) continue;   // 范围外：错误不写入（既有错误保持不动）
            f.touched = true;   // 与 validateForm 同口径：校验过即已触碰（联动复检守卫前提）
            if (!validateField(f)) allValid = false;
        }
        return allValid;
    }

    /**
     * 异步整体校验（2026-10-04 M2-8）：同步规则先行（失败即回调 false，错误已按同步口径展示），
     * 通过后把含 {@link AsyncRule} 字段的当前值在 EDT 快照，全部 Checker 在后台线程执行
     * （AsyncTasks，值快照传递——后台不得触碰 Swing 组件），结果回 EDT：任一失败置该字段
     * 错误并回调 false，全过回调 true。无异步规则的表单等价于 validateForm() 后立即回调。
     * <p>线程与重入：onDone 恒在 EDT 回调；连续调用不排队——后完成者覆盖先完成者的
     * 错误状态（第二次调用的同步段会先清空全部错误）。
     *
     * @param onDone 完成回调（EDT；true = 全部通过）
     */
    public void validateFormAsync(final java.util.function.Consumer<Boolean> onDone) {
        if (!validateForm()) {
            javax.swing.SwingUtilities.invokeLater(new Runnable() {
                public void run() { onDone.accept(Boolean.FALSE); }
            });
            return;
        }
        // EDT 快照：字段 × 当前值 × 异步规则（后台线程只拿不可变快照；隐藏字段仍参与——与 validateForm 同口径）
        final java.util.List<Object[]> jobs = new java.util.ArrayList<Object[]>();
        for (final FormField f : fields) {
            String value = extractValue(f.input);
            for (ValidationRule rule : f.rules) {
                if (rule instanceof AsyncRule) jobs.add(new Object[]{f, value, (AsyncRule) rule});
            }
        }
        if (jobs.isEmpty()) {
            javax.swing.SwingUtilities.invokeLater(new Runnable() {
                public void run() { onDone.accept(Boolean.TRUE); }
            });
            return;
        }
        org.swelement.framework.AsyncTasks.run(
            new org.swelement.framework.AsyncTasks.BackgroundTask<java.util.List<String>>() {
                public java.util.List<String> run() {
                    java.util.List<String> errs = new java.util.ArrayList<String>();
                    for (Object[] job : jobs) {
                        AsyncRule r = (AsyncRule) job[2];
                        try {
                            errs.add(r.checker().check((String) job[1], ((FormField) job[0]).label));
                        } catch (RuntimeException ex) {
                            errs.add(AstMessages.get("form.validation.async-error"));
                        }
                    }
                    return errs;
                }
            },
            new org.swelement.framework.AsyncTasks.SuccessCallback<java.util.List<String>>() {
                public void onSuccess(java.util.List<String> errs) {   // AsyncTasks 回调已在 EDT
                    boolean allValid = true;
                    for (int i = 0; i < jobs.size(); i++) {
                        String err = errs.get(i);
                        FormField f = (FormField) jobs.get(i)[0];
                        if (err != null) {
                            fieldErrors.put(f, err);
                            f.showError(err);
                            allValid = false;
                        }
                    }
                    onDone.accept(allValid);
                }
            });
    }

    /**
     * 单字段校验（失焦/变更触发与 {@link #validateForm()} 共用同一口径）：
     * 只评估该字段规则，并同步 errors 映射与错误行展示。实时校验入口经
     * {@link #validateFieldWithDependents(FormField)} 包裹（追加跨字段联动复检）。
     *
     * @param f 目标字段
     * @return true 表示该字段通过
     */
    private boolean validateField(FormField f) {
        String value = extractValue(f.input);
        String firstError = null;
        for (ValidationRule rule : f.rules) {
            // ContextualRule 走三参分支：注入 label→字段当前值 查找（跨字段规则）
            String err = rule instanceof ContextualRule
                    ? ((ContextualRule) rule).validate(value, f.label, new java.util.function.Function<String, String>() {
                        public String apply(String label) { return valueByLabel(label); }
                    })
                    : rule.validate(value, f.label);
            if (err != null) { firstError = err; break; }
        }
        if (firstError != null) {
            fieldErrors.put(f, firstError);
            f.showError(firstError);
            return false;
        }
        fieldErrors.remove(f);
        f.clearError();
        return true;
    }

    /**
     * 单字段校验 + 依赖联动（AntD Form dependencies 联动语义的轻量版，复审 P2）：
     * {@link #validateField(FormField)} 执行后（无论通过与否），对所有含
     * {@link ContextualRule} 且其 {@link ContextualRule#dependsOnLabel()} 等于
     * {@code f.label} 的其他字段追加 validateField——被引用字段（如「开始日期」）变更后，
     * 引用它的字段（如带 {@code CrossFieldRule.dateAfter("开始日期")} 的「结束日期」）
     * 的跨字段错误即时清除或浮现，不再陈旧滞留。
     * <p>
     * 防环：只做<strong>一级联动</strong>——联动引发的复检不再级联。dependsOn 互指
     * （A↔B）时，任一方的变更都已在本次调用中把对侧复检一遍，各自变更场景均已覆盖。
     * {@link #validateForm()} 逐字段全量校验不经此入口（行为不变）；无跨字段规则的
     * 表单无联动命中字段，零追加复检（行为零变化）。
     *
     * @param f 目标字段
     * @return true 表示该字段本身（不含联动字段）通过
     */
    private boolean validateFieldWithDependents(FormField f) {
        boolean pass = validateField(f);
        for (FormField dep : fields) {
            if (dep == f) continue;
            for (ValidationRule rule : dep.rules) {
                if (rule instanceof ContextualRule
                        && f.label.equals(((ContextualRule) rule).dependsOnLabel())) {
                    // 一级联动 touched 守卫（二轮检验 P2 修复）：只复检已触碰或已标错的
                    // 依赖字段——未触碰字段不得被依赖方变更提前亮错（与 touched 语义一致；
                    // AntD dependencies 会全量触发，本项目以自我声明的 touched 语义为准）。
                    // 复检不再级联（一级）。
                    if (dep.touched || fieldErrors.containsKey(dep)) validateField(dep);
                    break;
                }
            }
        }
        return pass;
    }

    /**
     * 校验时机接线（AntD Form 对齐，touched 语义）：
     * <ul>
     *   <li>失焦且值较获焦时变化（或已标错）→ 全规则校验；未触碰的字段不主动报错；</li>
     *   <li>已标错字段的文本变更 → 即时复检撤错（错误一旦出现，修复输入立刻消除）；</li>
     *   <li>复检均含跨字段联动（复审 P2）：被引用字段复检后，引用它的字段一并复检
     *       （见 {@link #validateFieldWithDependents}）。</li>
     * </ul>
     * 监听递归装到 input 子树——AstInput 等容器组件的内嵌原生文本框才是焦点/文档事件
     * 的实际源。 AbstractButton（复选/开关类）走 ItemListener 变更复检。
     */
    private void installLiveValidation(final FormField f) {
        final java.awt.event.FocusListener blur = new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                f.focusBaseline = extractValue(f.input);
            }
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                onFocusLost(f);
            }
        };
        final javax.swing.event.DocumentListener doc = new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
        };
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(f.input);
        while (!q.isEmpty()) {
            Component c = q.poll();
            c.addFocusListener(blur);
            if (c instanceof javax.swing.text.JTextComponent) {
                ((javax.swing.text.JTextComponent) c).getDocument().addDocumentListener(doc);
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        if (f.input instanceof AbstractButton) {
            ((AbstractButton) f.input).addItemListener(new java.awt.event.ItemListener() {
                public void itemStateChanged(java.awt.event.ItemEvent e) { revalidateIfErrored(f); }
            });
        }
    }

    /** 失焦判定（真实焦点监听与自检共用）：值较获焦基线变化（或已标错）才校验——untouched
     * 语义；校验含跨字段联动（复审 P2，见 {@link #validateFieldWithDependents}）。 */
    void onFocusLost(FormField f) {
        String now = extractValue(f.input);
        if (fieldErrors.containsKey(f)
                || (f.focusBaseline != null && !now.equals(f.focusBaseline))) {
            f.touched = true;   // 失焦校验过即已触碰（联动复检的守卫前提）
            validateFieldWithDependents(f);
        }
    }

    /** 已标错字段的变更复检：错误消除即撤错（未标错的字段不因变更主动报错）；
     *  复检含跨字段联动（复审 P2，见 {@link #validateFieldWithDependents}）。 */
    private void revalidateIfErrored(FormField f) {
        if (fieldErrors.containsKey(f)) validateFieldWithDependents(f);
    }

    /**
     * 获取当前所有校验错误（防御性拷贝）。
     *
     * @return 字段标签 → 错误提示的有序映射
     */
    public Map<String, String> getErrors() {
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (FormField f : fields) {
            String err = fieldErrors.get(f);
            if (err != null && !out.containsKey(f.label)) out.put(f.label, err);   // 重名 label 保留先出现字段
        }
        return out;
    }

    /** 清除所有字段的错误状态和错误提示。 */
    public void clearAllErrors() {
        fieldErrors.clear();
        for (FormField f : fields) f.clearError();
    }

    /**
     * 重置表单：清除所有错误状态，并将每个字段的值恢复到初始值。
     */
    public void reset() {
        clearAllErrors();
        for (FormField f : fields) f.resetField();
    }

    /**
     * 从输入组件中提取当前值（委托给静态方法）。
     *
     * @param input 输入组件
     * @return 字符串值
     */
    private String extractValue(JComponent input) {
        return extractValueStatic(input);
    }

    /**
     * 按标签取字段当前值（跨字段规则查找函数的实现）。
     * <p>
     * 重名标签取首个添加的字段——与 {@link #getErrors()} 的对外聚合口径一致；
     * 无该标签字段返回 null。
     *
     * @param label 字段标签
     * @return 字段当前值；无该标签字段为 null
     */
    private String valueByLabel(String label) {
        for (FormField f : fields) {
            if (f.label.equals(label)) return extractValue(f.input);
        }
        return null;
    }

    // --- FormField: one row with label + input + error ---
    /**
     * 表单字段行组件：包含标签、输入组件和错误提示。
     * <p>
     * 支持校验错误动画（错误行展开/收起 + 抖动效果）。
     */
    private final class FormField extends AstInteractiveComponent {
        /** 字段标签文字。 */
        final String label;

        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：字段容器（聚焦语义由内层输入组件承担）。
         * 语义名 = 字段标签。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.PANEL;
        }

        @Override
        protected String accessibleName() {
            return label;
        }

        /** 输入组件。 */
        final JComponent input;
        /** 校验规则数组（W13-T1 起 {@link AstForm#setFieldRules} 可整体替换）。 */
        ValidationRule[] rules;
        /** 值变更适配器的注销动作（addField 时登记，字段摘除时执行；见 {@link #mountFieldChangeAdapters}）。 */
        final List<Runnable> changeAdapterRemovers = new ArrayList<Runnable>();
        /** 错误提示标签。 */
        final JLabel errorLabel;
        /** 抖动动画的水平偏移量。 */
        int xOffset = 0;
        /** 上次已据其布局过的 error 进度。只在进度变化时 revalidate，避免每帧重复重排。 */
        float laidOutErrorProgress = -1f;
        /** 字段初始值（用于 reset）。 */
        String initialValue;
        /** 获焦基线（失焦校验的 untouched 判定用，见 installLiveValidation/onFocusLost）。 */
        String focusBaseline;
        /** 已触碰标记（二轮检验 P2 修复）：失焦校验过或随 validateForm 全量校验过即为 true——
         *  联动复检只对 touched 或已标错的字段执行，未触碰字段不被依赖方变更提前亮错。 */
        boolean touched;
        /** 标签单元格面板。 */
        final JPanel labelCell;
        /** 标签文字。 */
        final JLabel lbl;
        /** 必填标记星号（可为 null）。 */
        final JLabel star;

        /** POS_LEFT 下标签单元格高 = 当前档位控件高（评审中-6），文字由 FlowLayout 垂直居中。 */
        void updateLabelCellHeight() {
            if (AstForm.this.labelPosition == POS_LEFT) {
                labelCell.setPreferredSize(new Dimension(
                        AstForm.this.labelWidth, tierCellH(AstForm.this.sizeTier)));
            }
        }

        /**
         * 构造表单字段行。
         *
         * @param label 标签文字
         * @param input 输入组件
         * @param rules 校验规则数组
         */
        FormField(String label, JComponent input, ValidationRule[] rules) {
            this.label = label;
            this.input = input;
            this.rules = rules == null ? new ValidationRule[0] : rules;
            // 邻近法则（间距语义层）三档层级：
            //   组内（标签-输入框）= getSpaceInline()：hgap 承载 POS_LEFT/RIGHT 的标签与输入框间距
            //       （三层映射：inline → 尺码层 sm 档 → 8px）；
            //   错误行-输入框 = getSpaceXs()：vgap 承载 SOUTH 错误行与输入框的间距——语义是
            //       「紧凑提示间距」，语义层暂无对应 token，按规范保留尺码层 xs 档并在此说明
            //       （改用 inline 会使 4→8 破坏数值零变化，已在报告备案）；
            //   行距（字段-字段）= getSpaceXl()：见字段区 AstGrid 行距（间距 S1：group→xl）。
            // POS_TOP 模式下 NORTH 标签与 CENTER 输入框共用 vgap(xs)，不足组内档的差值
            // 由标签单元格底部空边框 (inline-xs) 补足，保持「组内 = inline」的层级不变。
            setLayout(new BorderLayout(theme().getSpaceInline(), theme().getSpaceXs()));
            // 容器字体走主题 token（评审中-6/轻微-13）：子项均有显式主题字体，
            // 此处原 LAF UIManager 字体为残留兜底，统一后杜绝绕开主题的路径
            setFont(theme().getFontBase());

            anim.register("error", theme().getAnimBase(), Easing::easeOut);
            anim.register("shake", theme().getAnimSlow(), Easing::easeInOut);

            boolean required = false;
            for (ValidationRule r : rules) if (r instanceof RequiredRule) { required = true; break; }
            int pos = AstForm.this.labelPosition;
            String suffix = (pos == POS_TOP) ? "" : "：";

            JLabel s = null;
            if (required) {
                s = new JLabel("*");
                // 必填星号是文本字形，须达文本 AA 4.5:1（对比度收尾 2026-09-23）：
                // danger #F56C6C 对白底仅 2.90:1（连非文本 3.0 线都不达），改用
                // dangerText #BE5454（4.58:1）；暗色主题 dangerText == danger，视觉零变化
                s.setForeground(theme().getDangerText());
                s.setFont(theme().getFontBase());
                assertContrast(theme().getDangerText(), theme().getFillBlank(), "AstForm required star");
            }
            star = s;
            lbl = new JLabel(label + suffix);
            lbl.setFont(theme().getFontBase());
            lbl.setForeground(theme().getTextRegular());
            // 标签底色 = 页面 fillBlank（浅色 0xFFFFFF 与旧字面量 Color.WHITE 逐像素等价；
            // 深色主题下按 token 校验，否则暗色构建误报——demo 收敛 T2 快照首次暴露）
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstForm label");
            labelCell = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            labelCell.setOpaque(false);
            if (pos == POS_TOP) {
                // vgap 只有 xs 档（错误行用），POS_TOP 标签-输入框要凑足组内档（inline）：
                // 差值 (inline-xs) 放在标签单元格底部空边框，实际视觉间距 = xs + (inline-xs) = inline。
                labelCell.setBorder(BorderFactory.createEmptyBorder(
                        0, 0, theme().getSpaceInline() - theme().getSpaceXs(), 0));
            }
            if (star != null) labelCell.add(star);
            labelCell.add(lbl);
            updateLabelCellHeight();

            // Control: CENTER
            add(input, BorderLayout.CENTER);
            // Error label: SOUTH, hidden initially
            errorLabel = new JLabel(" ");
            errorLabel.setFont(theme().getFontSmall());
            // 红字文本走 dangerText 语义 token（红字文本 AA 修复，遗留清理 2026-09-23）：
            // 浅色 danger #F56C6C 对白底仅 2.90:1，深化为派生 dangerText #BE5454（4.58:1）；
            // 暗色主题 dangerText == danger（已达标），视觉零变化
            errorLabel.setForeground(theme().getDangerText());
            assertContrast(theme().getDangerText(), theme().getFillBlank(), "AstForm error text");
            errorLabel.setPreferredSize(new Dimension(0, 0)); // collapsed
            errorLabel.setVisible(false);
            add(errorLabel, BorderLayout.SOUTH);
            // Place label according to position
            if (pos == POS_LEFT) add(labelCell, BorderLayout.WEST);
            else if (pos == POS_TOP) add(labelCell, BorderLayout.NORTH);
            else add(labelCell, BorderLayout.EAST);

            initialValue = AstForm.this.extractValue(input);
            // 校验时机接线（AntD Form 对齐）：失焦/变更触发单字段校验
            installLiveValidation(this);
        }

        @Override protected void paintChildren(Graphics g) {
            if (xOffset != 0) g.translate(xOffset, 0);
            super.paintChildren(g);
            if (xOffset != 0) g.translate(-xOffset, 0);
        }

        /**
         * 每帧动画收尾：按 shake 进度更新抖动 x 偏移、按 error 进度展开/收起错误行
         * （高度与文字 alpha 随进度），进度变化时触发一次 revalidate 使错误行占位生效。
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            // 更新 shake 动画的 xOffset
            float shakeProgress = anim.getProgress("shake");
            if (shakeProgress > 0) {
                double t = shakeProgress * Math.PI * 4;
                xOffset = (int) (3 * (1 - shakeProgress) * Math.sin(t));
            } else {
                xOffset = 0;
            }
            // 错误行高度 = 20 * 进度（0 时收起为 0 高）
            float errorProgress = anim.getProgress("error");
            if (errorProgress > 0) {
                errorLabel.setPreferredSize(new Dimension(0, Math.round(20 * errorProgress)));
                // 基准色同 errorLabel 构造处：dangerText（浅色深化 danger），按进度叠 alpha
                Color d = theme().getDangerText();
                errorLabel.setForeground(new Color(d.getRed(), d.getGreen(), d.getBlue(), Math.round(255 * errorProgress)));
            } else if (errorLabel.isVisible()) {
                errorLabel.setPreferredSize(new Dimension(0, 0)); // 动画归零：收起错误行
            }
            // 关键：错误行高度是按动画进度算出来的，而 setPreferredSize **不会**触发布局。
            // 不显式 revalidate，BorderLayout 的 SOUTH 高度会一直停在 0 —— 红字要等用户
            // 改变窗口大小（AWT 触发整树 validate）才显示出来。
            // 用「进度变化」做守卫，只在变化时重排，避免每帧重排。
            if (errorProgress != laidOutErrorProgress) {
                laidOutErrorProgress = errorProgress;
                revalidate();
            }
        }

        /**
         * 字段卡无独立自检（表单级 selfCheck 覆盖；空实现防基类断言重复执行）。
         */
        @Override
        protected void selfCheck() { }

        /** 主题切换：错误行与必填星号前景色同步刷新为当前主题 dangerText，并重跑对比度断言。 */
        @Override
        protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                      org.swelement.core.theme.Theme newTheme) {
            super.onThemeUpdated(oldTheme, newTheme);
            errorLabel.setForeground(newTheme.getDangerText());
            assertContrast(newTheme.getDangerText(), newTheme.getFillBlank(), "AstForm error text");
            // 必填星号同刷（漏刷会跨主题残留旧色）；仅 required 字段才有星号子组件
            if (star != null) {
                star.setForeground(newTheme.getDangerText());
                assertContrast(newTheme.getDangerText(), newTheme.getFillBlank(), "AstForm required star");
            }
        }

        /**
         * 显示校验错误：设置错误文字、触发展开动画和抖动动画。
         *
         * @param msg 错误提示信息
         */
        void showError(String msg) {
            errorLabel.setText(msg);
            errorLabel.setVisible(true);
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 1f);
            anim.go("shake", 0f, 1f);
            if (input instanceof FormInvalidMarker) ((FormInvalidMarker) input).setInvalid(true);
            if (input instanceof JTextField) {
                // Wave4 E4a（T3 评审裁定=修）：错显线框随输入族 invalidInk 口径（AstDatePicker
                // 先例）——原生 danger 对 fillBlank 2.90:1 临界不达 1.4.11 ≥3:1，派生墨达标
                ((JTextField) input).setBorder(BorderFactory.createLineBorder(invalidInk(), 1));
            }
        }

        /**
         * 错显边框 ink（Wave4 E4a，输入族 invalidInk 同口径——AstDatePicker 先例）：danger
         * 派生到对 fillBlank ≥3.0:1（原生 danger light 2.90:1 临界不达标；dark 原色达标原样返回）。
         */
        private Color invalidInk() {
            return org.swelement.core.ElementTheme.ensureContrastMemo(
                    theme().getDanger(), theme().getFillBlank(), 3.0f);
        }

        /** 清除校验错误：触发展开收起动画，恢复输入组件边框。 */
        void clearError() {
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 0f);
            if (input instanceof FormInvalidMarker) ((FormInvalidMarker) input).setInvalid(false);
            if (input instanceof JTextField) {
                // Wave4 C3（现场核查：路径可达——validateForm 失败即 showError 置线框，
                // 撤错/清错/reset 经此恢复，自检 3.6 节即走此路）：裸 JTextField 兜底恢复
                // 边框随族——borderBase（对白底 1.33:1 不达）→ controlBorder 控件边框墨
                // （1.4.11 ≥3:1，与输入族同取色口）。错显态仍 danger 系派生墨（E4a，错误信号语义）。
                ((JTextField) input).setBorder(BorderFactory.createLineBorder(theme().getControlBorder(), 1));
            }
        }

        /** 将字段值重置为初始值。支持 FormValueProvider 和 JTextField。 */
        void resetField() {
            if (input instanceof FormValueProvider) ((FormValueProvider) input).setFormValue(initialValue);
            else if (input instanceof JTextField) ((JTextField) input).setText(initialValue);
        }
    }

    // --- Self-check ---
    /**
     * 断言自检：addField null 参数 IAE、各校验规则（必填/长度上下限/邮箱/手机号/
     * 类型）通过与拒绝路径、表单结构契约。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量，布局分支依赖编译期常量，漂移在此拦截）
        assert LabelPosition.values().length == 3 && LabelPosition.LEFT.ordinal() == POS_LEFT
                && LabelPosition.TOP.ordinal() == POS_TOP
                && LabelPosition.RIGHT.ordinal() == POS_RIGHT
                : "LabelPosition 枚举序数须与旧 int 常量一致";
        // Null guards
        boolean threw = false;
        AstForm f0 = this;
        try { f0.addField(null, new JTextField(), new RequiredRule()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null label"; threw = false;
        try { f0.addField("x", null, new RequiredRule()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null input";

        // Rule tests
        RequiredRule rr = new RequiredRule();
        assert rr.validate(null, "姓名") != null : "required null fails";
        assert rr.validate("", "姓名") != null : "required empty fails";
        assert rr.validate("  ", "姓名") != null : "required blank fails";
        assert rr.validate("abc", "姓名") == null : "required non-empty passes";

        MinLengthRule ml = new MinLengthRule(3);
        assert ml.validate("ab", "f") != null : "min length 3 fails for 2 chars";
        assert ml.validate("abc", "f") == null : "min length 3 passes for 3 chars";

        MaxLengthRule xl = new MaxLengthRule(5);
        assert xl.validate("abcdef", "f") != null : "max length 5 fails for 6 chars";
        assert xl.validate("abcde", "f") == null : "max length 5 passes for 5 chars";

        EmailRule er = new EmailRule();
        assert er.validate("not-an-email", "f") != null : "invalid email fails";
        assert er.validate("test@example.com", "f") == null : "valid email passes";
        assert er.validate("", "f") == null : "empty email passes (let Required handle)";

        PhoneRule pr = new PhoneRule();
        assert pr.validate("12345", "f") != null : "invalid phone fails";
        assert pr.validate("13800138000", "f") == null : "valid phone passes";

        AstForm.TypeRule tn = new AstForm.TypeRule(AstForm.TypeRule.Kind.NUMBER);
        assert tn.validate("12.5", "f") == null : "type number ok";
        assert tn.validate("abc", "f") != null : "type number fail";
        AstForm.TypeRule td = new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE);
        assert td.validate("2026-08-24", "f") == null : "type date ok";
        assert td.validate("2026/08/24", "f") != null : "type date fail";

        // ---- 校验规则补齐（路线图批次 A）：RangeRule / DateRangeRule ----
        RangeRule range = new RangeRule(1, 100);
        assert range.validate(null, "数量") == null : "range null 视为通过（必填归 RequiredRule）";
        assert range.validate("", "数量") == null : "range 空串视为通过";
        assert AstMessages.getFmt("form.validation.number", "数量")
                .equals(range.validate("abc", "数量")) : "range 非数值沿用 TypeRule.NUMBER 口径";
        assert range.validate("0", "数量") != null : "range 低于下界失败";
        assert range.validate("1", "数量") == null : "range 恰在下界通过（含边界）";
        assert range.validate("50.5", "数量") == null : "range 界内通过";
        assert range.validate("100", "数量") == null : "range 恰在上界通过（含边界）";
        assert range.validate("100.5", "数量") != null : "range 超上界失败";
        boolean rangeThrew = false;
        try { new RangeRule(10, 1); } catch (IllegalArgumentException e) { rangeThrew = true; }
        assert rangeThrew : "min > max 必须 IAE";
        // 边界渲染：整数值无小数点、无千位分组（MessageFormat 数值槽分组规避——传 String）
        String rangeMsg = new RangeRule(1000, 2000).validate("9999", "金额");
        assert rangeMsg != null && rangeMsg.contains("1000") && rangeMsg.contains("2000")
                : "range 消息边界应渲染 1000/2000, got " + rangeMsg;
        String rangeFrac = new RangeRule(0.25, 0.75).validate("2", "偏差");
        assert rangeFrac != null && rangeFrac.contains("0.25") && rangeFrac.contains("0.75")
                : "range 小数边界渲染, got " + rangeFrac;

        // ---- 复审修复（P1）：NaN/Infinity 不得绕过数字校验 ----
        // Double.parseDouble("NaN") 成功且 NaN 与任何数比较均 false → d<min || d>max 双双不成立直接放行
        RangeRule nanRange = new RangeRule(0, 100);
        assert nanRange.validate("NaN", "数量") != null : "NaN 与任何数比较均 false，不得绕过范围校验";
        assert nanRange.validate("Infinity", "数量") != null : "Infinity 不得绕过范围校验";
        assert nanRange.validate("-Infinity", "数量") != null : "-Infinity 不得绕过范围校验";
        assert AstMessages.getFmt("form.validation.number", "数量").equals(nanRange.validate("NaN", "数量"))
                : "NaN 应报既有数字错误键（不新增键）";
        assert AstMessages.getFmt("form.validation.number", "数量").equals(nanRange.validate("Infinity", "数量"))
                : "Infinity 应报数字错误键而非范围键";
        assert new TypeRule(TypeRule.Kind.NUMBER).validate("NaN", "年龄") != null : "TypeRule.NUMBER 不得放行 NaN";
        assert AstMessages.getFmt("form.validation.number", "年龄")
                .equals(new TypeRule(TypeRule.Kind.NUMBER).validate("Infinity", "年龄"))
                : "TypeRule.NUMBER 对 Infinity 应报既有数字错误键";
        // 正常值不受影响（既有 "50.5"/"12.5" 通过断言覆盖；此处补科学计数法与负数）
        assert nanRange.validate("5e1", "数量") == null : "科学计数法界内应通过";
        assert new RangeRule(-100, 100).validate("-50", "温度") == null : "负数界内应通过";

        // ---- 复审修复（P3）：trim 口径统一——空判定用 trim 后、解析也须 trim ----
        assert new TypeRule(TypeRule.Kind.NUMBER).validate(" 5", "年龄") == null : "带空白数字应通过类型校验（解析前 trim）";
        assert new RangeRule(0, 100).validate(" 50 ", "数量") == null : "带空白数字应 trim 后参与范围判定";
        String trimRangeMsg = new RangeRule(0, 100).validate(" -1 ", "数量");
        assert trimRangeMsg != null && !AstMessages.getFmt("form.validation.number", "数量").equals(trimRangeMsg)
                : "空白数字越界应报范围错误而非「必须是数字」";

        DateRangeRule drBoth = new DateRangeRule(java.time.LocalDate.of(2026, 1, 1), java.time.LocalDate.of(2026, 12, 31));
        assert drBoth.validate(null, "日期") == null : "date-range null 视为通过";
        assert drBoth.validate("", "日期") == null : "date-range 空串视为通过";
        assert AstMessages.getFmt("form.validation.date", "日期")
                .equals(drBoth.validate("2026/01/01", "日期")) : "date-range 非 yyyy-MM-dd 沿用 TypeRule.DATE 口径";
        assert drBoth.validate("2025-12-31", "日期") != null : "date-range 早于下界失败";
        assert drBoth.validate("2026-01-01", "日期") == null : "date-range 恰在下界通过（含边界）";
        assert drBoth.validate("2026-12-31", "日期") == null : "date-range 恰在上界通过（含边界）";
        assert drBoth.validate("2027-01-01", "日期") != null : "date-range 晚于上界失败";
        DateRangeRule drMinOnly = new DateRangeRule(java.time.LocalDate.of(2026, 1, 1), null);
        assert drMinOnly.validate("2027-06-01", "日期") == null : "null max 跳过上界";
        assert drMinOnly.validate("2025-06-01", "日期") != null : "仅 min 时下界仍生效";
        DateRangeRule drMaxOnly = new DateRangeRule(null, java.time.LocalDate.of(2026, 12, 31));
        assert drMaxOnly.validate("2020-06-01", "日期") == null : "null min 跳过下界";
        assert drMaxOnly.validate("2027-06-01", "日期") != null : "仅 max 时上界仍生效";
        boolean drThrew = false;
        try { new DateRangeRule(null, null); } catch (IllegalArgumentException e) { drThrew = true; }
        assert drThrew : "双侧均 null 必须 IAE";
        drThrew = false;
        try { new DateRangeRule(java.time.LocalDate.of(2026, 2, 1), java.time.LocalDate.of(2026, 1, 1)); }
        catch (IllegalArgumentException e) { drThrew = true; }
        assert drThrew : "min 晚于 max 必须 IAE";

        // ---- 跨字段规则（ContextualRule / CrossFieldRule，路线图批次 A）----
        java.util.function.Function<String, String> startLookup =
                new java.util.function.Function<String, String>() {
                    public String apply(String label) { return "开始日期".equals(label) ? "2026-09-01" : null; }
                };
        java.util.function.Function<String, String> nullLookup =
                new java.util.function.Function<String, String>() {
                    public String apply(String label) { return null; }
                };
        CrossFieldRule after = CrossFieldRule.dateAfter("开始日期");
        assert after.validate("2026-09-02", "结束日期", startLookup) == null : "dateAfter 晚于通过";
        assert AstMessages.getFmt("form.validation.cross.date-after", "结束日期", "开始日期")
                .equals(after.validate("2026-09-01", "结束日期", startLookup)) : "dateAfter 等于须失败（严格晚于）且文案键正确";
        assert after.validate("2026-08-31", "结束日期", startLookup) != null : "dateAfter 早于失败";
        assert after.validate(null, "结束日期", startLookup) == null : "dateAfter 本字段空跳过";
        assert after.validate("2026/09/02", "结束日期", startLookup) == null : "dateAfter 非 ISO 跳过（格式归 TypeRule.DATE）";
        assert after.validate("2026-09-02", "结束日期", nullLookup) == null : "dateAfter 对侧缺失跳过";
        assert after.validate("2026-08-31", "结束日期") == null : "无上下文二参调用跳过（不误报）";

        java.util.function.Function<String, String> pwLookup =
                new java.util.function.Function<String, String>() {
                    public String apply(String label) { return "确认密码".equals(label) ? "abc" : null; }
                };
        CrossFieldRule eq = CrossFieldRule.equalsField("确认密码");
        assert eq.validate("abc", "密码", pwLookup) == null : "equals 相等通过";
        assert AstMessages.getFmt("form.validation.cross.equals", "密码", "确认密码")
                .equals(eq.validate("abd", "密码", pwLookup)) : "equals 不等失败且文案键正确";
        assert eq.validate(null, "密码", nullLookup) == null : "equals 两侧均空（null 视同空串）通过";
        assert eq.validate("x", "密码", nullLookup) != null : "equals 对侧缺失按空串——本字段非空应报不一致";
        boolean cfThrew = false;
        try { CrossFieldRule.dateAfter(null); } catch (IllegalArgumentException e) { cfThrew = true; }
        assert cfThrew : "dateAfter(null) 必须 IAE";
        cfThrew = false;
        try { CrossFieldRule.equalsField(""); } catch (IllegalArgumentException e) { cfThrew = true; }
        assert cfThrew : "equalsField(空串) 必须 IAE";

        // extractValue via FormValueProvider
        AstInput ai = new AstInput("");
        ai.setText("abc");
        assert AstForm.extractValueStatic(ai).equals("abc") : "extractValue AstInput";
        ai.setFormValue("xyz");
        assert AstForm.extractValueStatic(ai).equals("xyz") : "extractValue AstInput after setFormValue";

        // Form validate() test
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Form SC"); jf.setSize(600, 500); jf.setVisible(true);
            AstForm form = new AstForm();
            JTextField nameField = new JTextField("", 20);
            form.addField("姓名", nameField, new RequiredRule(), new MinLengthRule(2));
            JTextField emailField = new JTextField("bad-email", 20);
            form.addField("邮箱", emailField, new RequiredRule(), new EmailRule());
            JTextField phoneField = new JTextField("13800138000", 20);
            form.addField("手机", phoneField, new RequiredRule(), new PhoneRule());
            jf.getContentPane().setLayout(new BorderLayout()); jf.getContentPane().add(form, BorderLayout.CENTER);
            jf.pack();
            // Validate — should fail (name empty, email invalid)
            boolean ok = form.validateForm();
            assert !ok : "validate fails with empty name + bad email";
            Map<String, String> errs = form.getErrors();
            assert errs.size() == 2 : "2 errors expected; actual=" + errs.size();
            assert errs.containsKey("姓名") : "has name error";
            assert errs.containsKey("邮箱") : "has email error";
            assert !errs.containsKey("手机") : "phone should pass";
            // Fix name + email → validate again
            nameField.setText("张三");
            emailField.setText("zhangsan@example.com");
            boolean ok2 = form.validateForm();
            assert ok2 : "validate passes after fixes";
            assert form.getErrors().isEmpty() : "no errors after fix";
            // --- T3-1 邻近法则间距层级（间距 token 化样板）：组内 sm / 行距 xl（间距 S1 拔高）/ 错误行 xs ---
            // 行距（字段-字段）= xl：栅格行距取代 strut，几何断言覆盖每对相邻字段（布局 T5）
            for (int i = 1; i < form.fields.size(); i++) {
                FormField prev = form.fields.get(i - 1), cur = form.fields.get(i);
                int fieldGap = cur.getY() - (prev.getY() + prev.getHeight());
                assert fieldGap == theme().getSpaceXl()
                        : "字段间距(行距)应为 getSpaceXl()=" + theme().getSpaceXl() + ", got " + fieldGap;
            }
            // 组内：标签-输入框 hgap = sm；错误行-输入框 vgap = xs
            BorderLayout fieldLayout = (BorderLayout) form.fields.get(0).getLayout();
            assert fieldLayout.getHgap() == theme().getSpaceSm()
                    : "标签-输入框间距(组内)应为 getSpaceSm()=" + theme().getSpaceSm()
                      + ", got " + fieldLayout.getHgap();
            assert fieldLayout.getVgap() == theme().getSpaceXs()
                    : "错误行-输入框间距应为 getSpaceXs()=" + theme().getSpaceXs()
                      + ", got " + fieldLayout.getVgap();
            // 邻近法则 50% 规则（间距 S1 行距拔高后随 xl 重述）：行距 ≥ 2 × 组内间距，
            // 且层级 8 ≤ 行距 < 按钮区 section（间距慷慨化裁定 R3 的层级论证）
            assert theme().getSpaceXl() >= 2 * theme().getSpaceSm()
                    : "邻近法则：行距(getSpaceXl())应 ≥ 2×组内(getSpaceSm())";
            assert theme().getSpaceXl() < theme().getSpaceSection()
                    : "层级：行距(xl)应 < 按钮区上距(section)";
            // --- 尺寸档位下发：AstInput 高度随档位（40/32/28，S-5 档位统一：Input 默认/小档由
            //     34/30 收敛为 Select/InputNumber 同款 32/28，类注释「40/32/28」自此与实现一致），
            //     原生 JTextField 静默跳过 ---
            AstInput tierInput = new AstInput("");
            form.addField("档位", tierInput); // 三个原生 JTextField 字段同时验证"跳过不炸"
            assert tierInput.getPreferredSize().height == 32 : "default input h=" + tierInput.getPreferredSize().height; // S-5 档位统一：默认档 34→32
            form.setSize(SIZE_LARGE);
            assert form.getSizeTier() == SIZE_LARGE : "form tier";
            assert tierInput.getPreferredSize().height == 40 : "large input h=" + tierInput.getPreferredSize().height;
            // 评审中-6 回归：POS_LEFT 标签单元格高随档位（large=40），不再固定 28
            FormField tierRow = form.fields.get(0);
            assert tierRow.labelCell.getPreferredSize().height == 40
                    : "large 档标签单元格高应=40, got " + tierRow.labelCell.getPreferredSize().height;
            AstInput laterInput = new AstInput(""); // set 后新增字段自动套用当前档位
            form.addField("后加", laterInput);
            assert laterInput.getPreferredSize().height == 40 : "later field inherits tier, h=" + laterInput.getPreferredSize().height;
            // 最小高度不压缩（缺陷修复回归）：新增字段不得挤压既有字段——
            // 输入组件最小高钉在首选高，布局管理器（FormLayout 挤压路径）压不动
            assert tierInput.getPreferredSize().height == 40
                    : "加字段后既有字段首选高度不变, h=" + tierInput.getPreferredSize().height;
            assert tierInput.getMinimumSize().height == tierInput.getPreferredSize().height
                    : "字段最小高应等于首选高(不压缩), got " + tierInput.getMinimumSize()
                      + " vs " + tierInput.getPreferredSize();
            form.setSize(SIZE_SMALL);
            assert tierInput.getPreferredSize().height == 28 : "small input h=" + tierInput.getPreferredSize().height; // S-5 档位统一：小档 30→28
            assert tierRow.labelCell.getPreferredSize().height == 28
                    : "small 档标签单元格高应=28, got " + tierRow.labelCell.getPreferredSize().height;
            boolean tierThrew = false;
            try { form.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
            assert tierThrew : "invalid tier must throw";
            // Off-screen paint form to trigger assertContrast for label
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(400, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { form.paint(gg); } finally { gg.dispose(); }
            // --- T3-1 POS_TOP 组内间距几何断言：标签文字底 → 输入框顶的实际间距 = sm ---
            AstForm topForm = new AstForm();
            topForm.setLabelPosition(POS_TOP);
            JTextField topField = new JTextField("", 10);
            topForm.addField("顶部标签", topField, new RequiredRule());
            jf.getContentPane().add(topForm, BorderLayout.CENTER); // 顶替 form 占位
            jf.pack();
            FormField topRow = topForm.fields.get(0);
            int labelBottomAbs = topRow.labelCell.getY() + topRow.lbl.getY() + topRow.lbl.getHeight();
            int topGap = topField.getY() - labelBottomAbs;
            assert topGap == theme().getSpaceSm()
                    : "POS_TOP 标签-输入框几何间距应为 getSpaceSm()=" + theme().getSpaceSm()
                      + ", got " + topGap;
            // --- 布局体系 T5：多列 / 自适应标签宽 / 按钮区 ---
            AstForm f2 = new AstForm();
            f2.setColumns(2);
            JTextField a1 = new JTextField("", 10), a2 = new JTextField("", 10);
            f2.addField("字段一", a1); f2.addField("字段二", a2);
            FormField fa = f2.fields.get(0), fb = f2.fields.get(1);
            JFrame jf2b = new JFrame();
            jf2b.getContentPane().setLayout(new BorderLayout());
            jf2b.getContentPane().add(f2, BorderLayout.CENTER);
            jf2b.setSize(416, 300);
            // 用 setVisible 而非 addNotify+validate：从未显示过的窗口即使 dispose 也不会
            // 触发 AWT 退出逻辑，EDT（非 daemon）不退场 → 自检 JVM 永不退出（批量挂死）。
            // 显示-销毁是本类下方 jf/jf2 已验证可干净退出的模式。
            jf2b.setVisible(true);
            jf2b.validate();
            int expectedCol = (f2.getWidth() - theme().getSpaceMd()) / 2;
            assert fa.getY() == fb.getY() : "行优先：前两字段同行";
            assert Math.abs(fb.getX() - (fa.getX() + expectedCol + theme().getSpaceMd())) <= 1
                    : "列距应为 md=16, fa.x=" + fa.getX() + " fb.x=" + fb.getX();
            assert Math.abs(fa.getWidth() - expectedCol) <= 1
                    : "字段行应拉伸填满格宽 " + expectedCol + "±1, got " + fa.getWidth();
            jf2b.dispose();
            // 自适应标签宽：按最宽标签（含星号）测量
            AstForm f3 = new AstForm();
            f3.addField("姓名", new JTextField("", 10));
            f3.addField("电子邮箱地址", new JTextField("", 10), new RequiredRule());
            f3.setLabelWidthAuto();
            int expectW = Math.max(
                    f3.fields.get(0).lbl.getPreferredSize().width,
                    f3.fields.get(1).lbl.getPreferredSize().width
                            + f3.fields.get(1).star.getPreferredSize().width);
            assert f3.labelWidth == expectW
                    : "auto 标签宽应为 " + expectW + ", got " + f3.labelWidth;
            // 按钮区：左对齐、按钮间 INLINE(8)、与字段区上边距 SECTION(48)（间距 S1：group→section）
            AstForm f4 = new AstForm();
            f4.addField("姓名", new JTextField("", 10));
            AstButton okB = new AstButton("保存"), cancelB = new AstButton("取消");
            f4.setActions(okB, cancelB);
            JFrame jf4 = new JFrame();
            jf4.setContentPane(f4);
            jf4.pack();
            jf4.setVisible(true); // 同 jf2b：显示-销毁模式，dispose 后 EDT 才退场
            int btnGap = cancelB.getX() - (okB.getX() + okB.getWidth());
            assert btnGap == theme().getSpaceSm() : "按钮间距应为 sm=8, got " + btnGap;
            assert okB.getX() == 0 : "按钮区应左对齐 x=" + okB.getX();
            assert f4.actionsPanel.getInsets().top == theme().getSpaceSection()
                    : "按钮区与字段区间距(上边距)应为 section=48";
            // 几何断言（防元数据失效）：按钮必须真实位于上边距之下（RowLayout 尊重 insets）
            assert okB.getY() == f4.actionsPanel.getInsets().top
                    : "按钮应位于上边距之下, okB.y=" + okB.getY();
            // 跨区几何断言：字段区底 → 按钮区顶之间不得有额外空带（尾随补回与按钮区上边距不叠加）
            assert f4.actionsPanel.getY() == f4.fieldsGrid.getY() + f4.fieldsGrid.getHeight()
                    : "字段→按钮真实间距应恰为按钮区上边距, ap.y=" + f4.actionsPanel.getY()
                      + " gridBottom=" + (f4.fieldsGrid.getY() + f4.fieldsGrid.getHeight());
            jf4.dispose();
            jf.dispose();
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 回归（2026-09-11）：校验失败的红字必须"立即"显示，不能等用户改变窗口大小。
        //   成因：错误行高度由 error 动画进度在 paintComponent 里 setPreferredSize 决定，
        //   而 setPreferredSize 不触发布局 → BorderLayout 的 SOUTH 高度恒为 0（JLabel 被压成 0 高）。
        //   用户手动拉窗口 → AWT 触发整树 validate，红字才显示。
        //   本用例建好窗口后**不再改动窗口尺寸**，只等动画跑完，然后断言错误行确有高度。
        final AstForm[] fr = {null};
        final JFrame[] fw = {null};
        final Throwable[] e2 = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame jf2 = new JFrame("AstForm 错误行回归");
                jf2.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                AstForm fm = new AstForm();
                fm.addField("姓名", new JTextField("", 20), new RequiredRule());
                jf2.getContentPane().setLayout(new BorderLayout());
                jf2.getContentPane().add(fm, BorderLayout.CENTER);
                jf2.setSize(480, 260);   // 固定尺寸：此后不再改窗口大小
                jf2.setVisible(true);
                fm.validateForm();       // 必失败（姓名为空）
                fr[0] = fm; fw[0] = jf2;
            } catch (Throwable t) { e2[0] = t; }
        }}); } catch (Throwable t) { e2[0] = t; }
        if (e2[0] != null) {
            if (fw[0] != null) fw[0].dispose();
            throw new RuntimeException(e2[0]);
        }
        AwaitUtil.edtAwait(() -> !fr[0].fields.isEmpty() && fr[0].fields.get(0).errorLabel.isVisible() && fr[0].fields.get(0).errorLabel.getHeight() > 8, 3000, "form error row visible with height");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // 字段区已迁入 fieldsGrid（AstGrid）：直接子组件不再含 FormField，改按 fields 列表定位
                FormField f0 = fr[0].fields.isEmpty() ? null : fr[0].fields.get(0);
                assert f0 != null : "应能定位到字段行";
                assert f0.errorLabel.isVisible() : "校验失败后错误标签应可见";
                assert !f0.errorLabel.getText().trim().isEmpty() : "错误标签应有文案";
                assert f0.errorLabel.getHeight() > 8
                        : "错误行必须立即有高度（不得等用户改变窗口大小才显示），实际高度="
                          + f0.errorLabel.getHeight();
                assert f0.errorLabel.getWidth() > 20
                        : "错误行必须有宽度，实际=" + f0.errorLabel.getWidth();
                // Wave4 C3 钉：裸 JTextField 兜底边框对（错显 invalidInk 派生墨 → 撤错恢复 controlBorder）
                {
                    JTextField tf = (JTextField) f0.input;
                    Border eb = tf.getBorder();
                    assert eb instanceof LineBorder
                            && f0.invalidInk().equals(((LineBorder) eb).getLineColor())
                            : "裸 JTextField 错显兜底边框应为 invalidInk 派生墨线框（E4a 随族）, got " + eb;
                    assertContrast(f0.invalidInk(), theme().getFillBlank(),
                            "裸 JTextField 错显线框 on fillBlank (1.4.11)", 3.0f);
                    f0.clearError();   // 收起，别留下运行中的动画
                    Border rb = tf.getBorder();
                    assert rb instanceof LineBorder
                            && theme().getControlBorder().equals(((LineBorder) rb).getLineColor())
                            : "裸 JTextField 撤错兜底边框应为 controlBorder（C3 随族）, got " + rb;
                }
            } catch (Throwable t) { e2[0] = t; }
        }}); } catch (Throwable t) { e2[0] = t; }
        // 无论断言成败都必须 dispose：留下可见窗口会让 AWT 事件线程（非 daemon）一直存活，
        // 自检 JVM 就永不退出（批量自检表现为超时挂死），断言失败的原因反而看不到。
        try { Thread.sleep(400); } catch (Throwable ignore) {}
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (fw[0] != null) fw[0].dispose();
        }}); } catch (Throwable t) { if (e2[0] == null) e2[0] = t; }
        if (e2[0] != null) throw new RuntimeException(e2[0]);

        // ---- P1-E i18n 探针：校验默认文案走资源包（V1 语义：新取值生效）----
        // RequiredRule/TypeRule 每次校验现取 getFmt；EmailRule 等正则族构造时取值，
        // 故 EN 探针用新构造实例（业务侧同理：切换 Locale 后新构造的规则才带新语言文案）。
        java.util.Locale savedLoc = AstMessages.getLocale();
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "姓名 is required".equals(new RequiredRule().validate("", "姓名"))
                    : "EN required=" + new RequiredRule().validate("", "姓名");
            assert "Invalid email format".equals(new EmailRule().validate("bad", "邮箱"))
                    : "EN email=" + new EmailRule().validate("bad", "邮箱");
            assert "年龄 must be a number".equals(new TypeRule(TypeRule.Kind.NUMBER).validate("abc", "年龄"))
                    : "EN number=" + new TypeRule(TypeRule.Kind.NUMBER).validate("abc", "年龄");
            assert "数量 must be between 1 and 100".equals(new RangeRule(1, 100).validate("0", "数量"))
                    : "EN range=" + new RangeRule(1, 100).validate("0", "数量");
            assert "日期 is outside the allowed date range".equals(
                    new DateRangeRule(java.time.LocalDate.of(2026, 1, 1), null).validate("2025-06-01", "日期"))
                    : "EN date-range=" + new DateRangeRule(java.time.LocalDate.of(2026, 1, 1), null).validate("2025-06-01", "日期");
        } finally {
            AstMessages.setLocale(savedLoc);
        }
        assert "姓名不能为空".equals(new RequiredRule().validate("", "姓名"))
                : "恢复 zh 后 required=" + new RequiredRule().validate("", "姓名");
        assert "数量 必须在 1 与 100 之间".equals(new RangeRule(1, 100).validate("0", "数量"))
                : "恢复 zh 后 range=" + new RangeRule(1, 100).validate("0", "数量");

        // ---- 校验时机（AntD Form 对齐，touched 语义）：未触碰不报错；失焦值较获焦基线
        //      变化才校验；已标错字段变更即时复检撤错。焦点/文档事件的离层限制：
        //      无 peer 组件树不投递 FOCUS 事件（DebugProbe2 实证 gained=0/lost=0），
        //      故直接驱动 onFocusLost 与文档监听器路径（生产环境组件在窗口内正常投递）。----
        AstForm lf = new AstForm();
        AstInput lfInput = new AstInput("占位");
        lf.addField("名称", lfInput, new RequiredRule());
        FormField lfField = lf.fields.get(0);
        // 接线验证：内嵌原生文本组件已挂实时校验 DocumentListener
        javax.swing.text.Document lfDoc = null;
        Queue<Component> bfsL = new LinkedList<Component>(); bfsL.add(lfInput);
        while (!bfsL.isEmpty() && lfDoc == null) {
            Component cur = bfsL.poll();
            if (cur instanceof javax.swing.text.JTextComponent) {
                lfDoc = ((javax.swing.text.JTextComponent) cur).getDocument();
            } else if (cur instanceof Container) {
                for (Component ch : ((Container) cur).getComponents()) bfsL.add(ch);
            }
        }
        assert lfDoc != null : "输入子树应含原生文本组件";
        assert ((javax.swing.text.AbstractDocument) lfDoc).getDocumentListeners().length >= 1 : "内嵌文本组件应挂实时校验 DocumentListener";

        assert lf.getErrors().isEmpty() : "未触碰字段不得报错";
        lfInput.setText("abc");
        lfField.focusBaseline = "abc";          // 获焦基线 "abc"（获焦时值为 abc）
        lf.onFocusLost(lfField);                // 失焦值 "abc" 未变 → 不校验
        assert lf.getErrors().isEmpty() : "值未变的失焦不得报错（untouched 语义）";
        lf.onFocusLost(lfField);                // 值 "abc" 合法 → 校验通过仍无错误
        assert lf.getErrors().isEmpty() : "值有变化且合法的失焦不得报错";
        lfInput.setText("");                    // 文档变更：未标错 → 不触发
        assert lf.getErrors().isEmpty() : "未标错字段的变更不主动报错";
        lf.onFocusLost(lfField);                // 失焦值 "" 非法 → RequiredRule 报错
        assert lf.getErrors().containsKey("名称") : "值有变化且非法的失焦应报错";
        lfInput.setText("ok");                  // 已标错 + 文档变更 → 即时复检撤错
        assert !lf.getErrors().containsKey("名称") : "已标错字段变更应即时复检撤错";

        // 重名 label（审核 F15）：错误按字段身份存储——A 空 B 填，只 A 报错且聚合仅一条
        AstInput dupA = new AstInput("A 占位");
        AstInput dupB = new AstInput("B 占位");
        AstForm df = new AstForm();
        df.addField("名称", dupA, new RequiredRule());
        df.addField("名称", dupB, new RequiredRule());
        dupB.setText("已填");
        assert df.validateForm() == false : "重名场景 A 空应校验失败";
        assert df.getErrors().size() == 1
                : "重名 label 的错误应聚合一（不互相覆盖）, got " + df.getErrors();
        assert df.fieldErrors.containsKey(df.fields.get(0)) && df.fieldErrors.size() == 1
                : "错误应挂在 A 字段（身份存储）";
        dupA.setText("已补");
        assert df.validateForm() : "A 补齐后应整体通过";

        // ---- 跨字段规则表单级接线：validateField 注入 label→字段当前值 查找 ----
        AstForm cf = new AstForm();
        AstInput cfStart = new AstInput("");
        AstInput cfEnd = new AstInput("");
        cf.addField("开始日期", cfStart, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE));
        cf.addField("结束日期", cfEnd, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE),
                CrossFieldRule.dateAfter("开始日期"));
        cfStart.setText("2026-09-01");
        cfEnd.setText("2026-08-31");
        assert !cf.validateForm() : "结束早于开始应失败";
        assert cf.getErrors().containsKey("结束日期") : "dateAfter 错误应挂在结束日期字段";
        cfEnd.setText("2026-09-01");
        assert !cf.validateForm() : "结束等于开始仍应失败（严格晚于）";
        cfEnd.setText("2026-09-02");
        assert cf.validateForm() : "结束晚于开始应通过";

        AstForm pwf = new AstForm();
        AstInput pw1 = new AstInput("");
        AstInput pw2 = new AstInput("");
        pwf.addField("密码", pw1, new RequiredRule());
        pwf.addField("确认密码", pw2, new RequiredRule(), CrossFieldRule.equalsField("密码"));
        pw1.setText("abc");
        pw2.setText("abd");
        assert !pwf.validateForm() : "两次输入不一致应失败";
        assert pwf.getErrors().containsKey("确认密码") : "equals 错误应挂在确认字段";
        pw2.setText("abc");
        assert pwf.validateForm() : "两次输入一致应通过";

        // ---- 复审修复（P2）：跨字段错误陈旧滞留——被引用字段变更须联动复检引用方 ----
        // 场景零（二轮检验 P2：touched 守卫）：A 未触碰且空（带 RequiredRule + dateAfter(B)），
        // 只填 B 并失焦 → 联动不得对未触碰的 A 提前亮 Required 错（touched 语义不被联动击穿）
        AstForm lk0 = new AstForm();
        AstInput lk0Start = new AstInput(""), lk0End = new AstInput("");
        lk0.addField("开始日期", lk0Start, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE));
        lk0.addField("结束日期", lk0End, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE),
                CrossFieldRule.dateAfter("开始日期"));
        lk0Start.setText("2026-09-01");
        FormField lk0StartField = lk0.fields.get(0);
        lk0StartField.focusBaseline = "";
        lk0.onFocusLost(lk0StartField);   // B 失焦校验 + 联动：A 从未触碰
        assert lk0.getErrors().isEmpty()
                : "未触碰的依赖字段不得被联动提前亮错（touched 守卫）, got " + lk0.getErrors();
        // A 填合法值并失焦（真实触碰：值有变化）→ 后续 B 变更触发联动即可亮 A 的错
        FormField lk0EndField = lk0.fields.get(1);
        lk0EndField.focusBaseline = "";
        lk0End.setText("2026-09-05");      // 晚于 B 当前值，A 合法通过
        lk0.onFocusLost(lk0EndField);
        assert lk0.getErrors().isEmpty() : "A 合法失焦应无错（前置）";
        lk0Start.setText("2026-10-01");    // B 改晚——已触碰的 A 现在违反 dateAfter
        FormField lk0StartField2 = lk0.fields.get(0);
        lk0StartField2.focusBaseline = "2026-09-01";
        lk0.onFocusLost(lk0StartField2);   // B 失焦：联动复检已触碰的 A → 应亮
        assert lk0.getErrors().containsKey("结束日期")
                : "已触碰依赖字段应被联动复检亮错, got " + lk0.getErrors();
        // validateForm 后全字段 touched——后续联动对空依赖字段同样可亮
        lk0.clearAllErrors();
        lk0.validateForm();
        lk0.clearAllErrors();
        lk0Start.setText("2026-11-01");
        lk0StartField2.focusBaseline = "2026-10-01";
        lk0.onFocusLost(lk0StartField2);
        assert lk0.getErrors().containsKey("结束日期")
                : "validateForm 后依赖字段视为已触碰，联动可亮, got " + lk0.getErrors();

        // ---- 二轮检验 P3：DATE 族 trim 口径统一 ----
        assert new TypeRule(TypeRule.Kind.DATE).validate(" 2026-09-01 ", "日期") == null
                : "带空白的合法日期应通过（trim 口径统一）";
        assert new DateRangeRule(java.time.LocalDate.parse("2026-01-01"), null)
                .validate("  2026-06-01", "日期") == null : "DateRangeRule 应 trim 后解析";
        assert CrossFieldRule.dateAfter("对侧").validate(" 2026-09-02 ", "本侧", l -> "2026-09-01") == null
                : "dateAfter 应 trim 后解析（两侧）";

        // 场景一：A(dateAfter B) 报错后，只改 B 的值（建基线→setText→失焦）→ A 的错误应被清除
        AstForm lk = new AstForm();
        AstInput lkStart = new AstInput("");
        AstInput lkEnd = new AstInput("");
        lk.addField("开始日期", lkStart, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE));
        lk.addField("结束日期", lkEnd, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE),
                CrossFieldRule.dateAfter("开始日期"));
        lkStart.setText("2026-09-01");
        FormField lkEndField = lk.fields.get(1);
        lkEndField.focusBaseline = "";           // 获焦基线：空
        lkEnd.setText("2026-08-31");             // 结束早于开始 → A 失焦报错挂 A
        lk.onFocusLost(lkEndField);
        assert lk.getErrors().containsKey("结束日期") : "联动前置：A 的 dateAfter 错误应挂 A";
        FormField lkStartField = lk.fields.get(0);
        lkStartField.focusBaseline = "2026-09-01"; // 只对 B 建获焦基线
        lkStart.setText("2026-08-01");             // 只改 B——修复对 A 的约束
        lk.onFocusLost(lkStartField);              // B 失焦：B 通过 + 联动复检 A
        assert !lk.getErrors().containsKey("结束日期") : "B 修复后 A 的跨字段错误应被联动清除";

        // 场景二（反向）：A 先通过，B 改成违反约束的值 → 联动应让 A 即时浮现错误（而非陈旧无错）
        AstForm lk2 = new AstForm();
        AstInput lk2Start = new AstInput(""), lk2End = new AstInput("");
        lk2.addField("开始日期", lk2Start, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE));
        lk2.addField("结束日期", lk2End, new RequiredRule(), new TypeRule(TypeRule.Kind.DATE),
                CrossFieldRule.dateAfter("开始日期"));
        lk2Start.setText("2026-09-01");
        FormField lk2EndField = lk2.fields.get(1);
        lk2EndField.focusBaseline = "";
        lk2End.setText("2026-09-02");
        lk2.onFocusLost(lk2EndField);          // A 晚于 B → 通过
        assert lk2.getErrors().isEmpty() : "联动前置：A 晚于 B 应无错误";
        FormField lk2StartField = lk2.fields.get(0);
        lk2StartField.focusBaseline = "2026-09-01";
        lk2Start.setText("2026-12-31");        // B 后移 → A(09-02) 不再晚于 B(12-31)
        lk2.onFocusLost(lk2StartField);        // B 失焦 + 联动复检 A
        assert lk2.getErrors().containsKey("结束日期") : "B 违反约束后 A 应联动浮现跨字段错误";

        // 场景三（互指 dependsOn A↔B）：一级联动双向覆盖——只修 B 应同时清 A 与 B 自身
        AstForm pw = new AstForm();
        AstInput m1 = new AstInput(""), m2 = new AstInput("");
        pw.addField("密码", m1, new RequiredRule(), CrossFieldRule.equalsField("确认密码"));
        pw.addField("确认密码", m2, new RequiredRule(), CrossFieldRule.equalsField("密码"));
        m1.setText("a"); m2.setText("b");
        assert !pw.validateForm() : "互指前置：不一致应双失败";
        FormField m2f = pw.fields.get(1);
        m2f.focusBaseline = "b";
        m2.setText("a");                        // 只修 B（确认侧）
        pw.onFocusLost(m2f);                    // B 自身复检 + 联动复检 A（不再级联回 B）
        assert pw.getErrors().isEmpty() : "互指场景只修 B 应同时清 A 与 B 的错误";
        // 无跨字段规则的表单行为零变化：上方 lf（名称）/df（重名 label）既有断言即回归证据
        //（联动扫描找不到 dependsOnLabel 命中字段时零追加复检）。

        // ---- 取值静默失败显式化（企业就绪评估 4.3）：注册表 / 未知类型 IAE / 既有类型零回归 ----
        // ① 注册表命中（精确类）：JPanel 非内建类型，注册后可取值
        AstForm.registerValueExtractor(javax.swing.JPanel.class,
                new java.util.function.Function<JComponent, String>() {
                    public String apply(JComponent c) { return "REG:" + c.getClass().getSimpleName(); }
                });
        assert "REG:JPanel".equals(AstForm.extractValueStatic(new JPanel())) : "注册表精确类命中";
        // 精确匹配语义：注册的 JPanel 子类不回退到父类注册项
        boolean subThrew = false;
        try { AstForm.extractValueStatic(new javax.swing.JPanel() { }); }
        catch (IllegalArgumentException e) { subThrew = true; }
        assert subThrew : "注册表精确类匹配，未注册子类不沿父类回退（应 IAE）";
        // ② 未注册未知类型：IAE 且消息附类名与注册指引（静默空串废止）
        boolean unkThrew = false;
        try { AstForm.extractValueStatic(new JLabel("x")); }
        catch (IllegalArgumentException e) {
            unkThrew = true;
            assert e.getMessage().contains("javax.swing.JLabel") : "IAE 消息应附组件类名: " + e.getMessage();
            assert e.getMessage().contains("registerValueExtractor") : "IAE 消息应附注册指引: " + e.getMessage();
        }
        assert unkThrew : "未注册未知组件类型必须 IAE（不再静默返回空串）";
        // addField 同口径：FormField 构造即取初值，未知类型在加字段时立即暴露
        boolean addThrew = false;
        try { f0.addField("未知类型", new JLabel("x")); } catch (IllegalArgumentException e) { addThrew = true; }
        assert addThrew : "addField 未知组件类型应 IAE";
        // 注册守卫
        boolean regThrew = false;
        try { AstForm.registerValueExtractor(null, new java.util.function.Function<JComponent, String>() {
                    public String apply(JComponent c) { return ""; } }); }
        catch (IllegalArgumentException e) { regThrew = true; }
        assert regThrew : "registerValueExtractor(null, ...) 必须 IAE";
        regThrew = false;
        try { AstForm.registerValueExtractor(javax.swing.JPanel.class, null); }
        catch (IllegalArgumentException e) { regThrew = true; }
        assert regThrew : "registerValueExtractor(type, null) 必须 IAE";
        // ③ 既有类型零回归
        assert "abc".equals(AstForm.extractValueStatic(new JTextField("abc"))) : "JTextField 取值零回归";
        assert "两行\n文本".equals(AstForm.extractValueStatic(new JTextArea("两行\n文本"))) : "JTextArea 取值零回归";
        JComboBox<String> regCombo = new JComboBox<String>(new String[]{"甲", "乙"});
        assert "甲".equals(AstForm.extractValueStatic(regCombo)) : "JComboBox 默认选中取值零回归";
        regCombo.setSelectedIndex(1);
        assert "乙".equals(AstForm.extractValueStatic(regCombo)) : "JComboBox 换选后取值零回归";
        assert "".equals(AstForm.extractValueStatic(new JComboBox<String>())) : "JComboBox 空选返回空串零回归";
        // FormValueProvider 优先于注册表：AstInput 即 provider（上方既有断言覆盖其取值口径）

        // ---- 批次A清理③ 3.6：reset() 端到端——addField 初值 → 改值 → reset → 初值恢复 ----
        // 四类输入族字段（AstInput×2/AstSelect/AstCascader/AstDatePicker——后两者 A2/A4
        // setFormValue 真回填）；另钉 reset 的 clearAllErrors 半边（见备注字段）。
        // 判别力口径：先断言改值确实生效（防「改值未落、恢复断言恒真」），再 reset 断四字段
        // 逐个恢复 addField 时初值——resetField 丢初值（如改为 setFormValue("")）时四断言红。
        AstForm rf = new AstForm();
        AstInput rfName = new AstInput("");
        rfName.setText("原值");
        rf.addField("名称", rfName, new RequiredRule());
        // 备注：初值快照本身非法的必填字段——专挂 clearAllErrors。名称回写 "原值" 发 Document 事件，
        // 经实时复验 revalidateIfErrored 自行撤错（删 clearAllErrors 照样绿，挂不住）；备注回写空串
        // 不发事件（AbstractDocument.replace 空→空早退）且仍非法，错误残留只能靠 clearAllErrors 清
        AstInput rfMemo = new AstInput("");
        rf.addField("备注", rfMemo, new RequiredRule());
        AstSelect rfDept = new AstSelect(new String[]{"甲", "乙"});
        rfDept.setSelectedValue("甲");
        rf.addField("部门", rfDept);
        AstCascader.Option rfRoot = new AstCascader.Option("广东");
        AstCascader.Option rfGz = new AstCascader.Option("广州");
        rfGz.addChild(new AstCascader.Option("天河区"));
        rfRoot.addChild(rfGz);
        rfRoot.addChild(new AstCascader.Option("深圳"));
        AstCascader rfCas = new AstCascader(java.util.Arrays.asList(rfRoot), 2);
        rfCas.setSelectedPath(java.util.Arrays.asList("广东", "广州"));
        rf.addField("区域", rfCas);
        AstDatePicker rfDate = new AstDatePicker(java.time.LocalDate.of(2026, 1, 15));
        rf.addField("日期", rfDate);
        // 改值（全走 FormValueProvider.setFormValue 回填通道）+ 确实生效断言
        rfName.setFormValue("新名");
        rfDept.setFormValue("乙");
        rfCas.setFormValue("广东 / 深圳");
        rfDate.setFormValue("2027-08-20");
        assert "新名".equals(extractValueStatic(rfName)) && "乙".equals(extractValueStatic(rfDept))
                && "广东 / 深圳".equals(extractValueStatic(rfCas)) && "2027-08-20".equals(extractValueStatic(rfDate))
                : "3.6 前置：改值应生效, got " + extractValueStatic(rfName) + "/" + extractValueStatic(rfDept)
                  + "/" + extractValueStatic(rfCas) + "/" + extractValueStatic(rfDate);
        // 必填空 → 校验失败（reset 的 clearAllErrors 半边前置：名称 + 备注两键均标错）
        rfName.setFormValue("");
        assert !rf.validateForm() && rf.getErrors().containsKey("名称") && rf.getErrors().containsKey("备注")
                : "3.6 前置：名称空 + 备注初值空均应校验失败并呈现错误, got " + rf.getErrors().keySet();
        rf.reset();
        assert "原值".equals(extractValueStatic(rfName)) : "3.6 reset 后恢复初值（AstInput）, got " + extractValueStatic(rfName);
        assert "甲".equals(extractValueStatic(rfDept)) : "3.6 reset 后恢复初值（AstSelect）, got " + extractValueStatic(rfDept);
        assert "广东 / 广州".equals(extractValueStatic(rfCas)) : "3.6 reset 后恢复初值（AstCascader）, got " + extractValueStatic(rfCas);
        assert "2026-01-15".equals(extractValueStatic(rfDate)) : "3.6 reset 后恢复初值（AstDatePicker）, got " + extractValueStatic(rfDate);
        assert rf.getErrors().isEmpty()
                : "3.6 reset 应清除全部校验错误（备注回写空串无文档事件——残留只能靠 clearAllErrors 清）, got "
                  + rf.getErrors().keySet();

        // ---- W9 批次 C 六口（1/2）：validateField 范围隔离 / removeField·clearFields /
        //      setFieldError / getValues·setValues（字段件直接用 T1 provider 四件）----
        // ① validateField：核心判别钉——范围外**有错**字段错误不亮（不写入），且范围外
        //    既有错误不被清除（「不写入」而非「校验后清除」）
        AstForm w9 = new AstForm();
        AstInput w9Name = new AstInput("");
        AstInput w9Mail = new AstInput("");
        w9Mail.setText("bad-mail");   // 占位符构造参非文本——值经 setText 落位，钉 EmailRule 坏格式路径
        w9.addField("名称", w9Name, new RequiredRule());
        w9.addField("邮箱", w9Mail, new RequiredRule(), new EmailRule());
        assert !w9.validateField("名称") : "validateField(名称)：空值应失败";
        assert w9.getErrors().size() == 1 && w9.getErrors().containsKey("名称")
                : "只有范围内字段错误应亮（范围外邮箱实际有错不得亮）, got " + w9.getErrors();
        // 返回口径与 getErrors 聚合一致：邮箱转范围内 → false ⟺ getErrors 含邮箱
        assert !w9.validateField("邮箱") : "validateField(邮箱)：坏格式应失败";
        assert w9.getErrors().containsKey("邮箱") : "错误应随字段进入范围而亮";
        // 范围外既有错误保留：修名称后只复检名称——邮箱错不动
        w9Name.setText("张三");
        assert w9.validateField("名称") : "范围内字段修复后部分校验应过";
        assert !w9.getErrors().containsKey("名称") : "范围内字段修复后错误应撤";
        assert w9.getErrors().containsKey("邮箱") : "范围外字段既有错误不得被部分校验清除";
        // 空 labels 恒过 + 未知 label 宽容 no-op（不亮不错）
        assert w9.validateField() : "空 labels（无字段须校验）应恒过";
        assert w9.validateField("不存在") : "未知 label 宽容 no-op 应恒过";
        assert w9.getErrors().size() == 1 : "未知 label 不得增删错误态, got " + w9.getErrors();

        // ② removeField / clearFields：字段摘除（列表+布局行+错误态）+ 未命中 no-op
        AstForm w9r = new AstForm();
        AstInput rA = new AstInput("");
        AstInput rB = new AstInput("");
        AstInput rC = new AstInput("");
        w9r.addField("甲", rA, new RequiredRule());
        w9r.addField("乙", rB, new RequiredRule());
        w9r.addField("丙", rC);
        assert !w9r.validateForm() : "前置：甲乙均空应失败";
        assert w9r.getErrors().size() == 2 : "前置两错";
        w9r.removeField("甲");
        assert w9r.fields.size() == 2 : "removeField 后 fields 列表应摘除";
        assert w9r.fieldsGrid.getComponentCount() == 2
                : "removeField 后字段行应从布局消失, got " + w9r.fieldsGrid.getComponentCount();
        assert !w9r.getErrors().containsKey("甲") : "removeField 应清该字段错误态";
        assert !w9r.validateForm() && w9r.getErrors().size() == 1
                : "摘除字段不得参与校验, got " + w9r.getErrors();
        w9r.removeField("不存在");
        w9r.removeField(null);
        assert w9r.fields.size() == 2 : "未命中（含 null）removeField 应 no-op";
        w9r.clearFields();
        assert w9r.fields.isEmpty() && w9r.fieldsGrid.getComponentCount() == 0
                : "clearFields 应清空全部字段行";
        assert w9r.getErrors().isEmpty() : "clearFields 应清全部错误态";
        assert w9r.getValues().isEmpty() : "clearFields 后 getValues 应为空 Map";
        assert w9r.validateForm() : "无字段应恒过";

        // ③ setFieldError：服务端错误——注入走规则错误显示通道（错误行+红框），null 清错
        AstForm w9e = new AstForm();
        JTextField svc = new JTextField("admin", 10);
        w9e.addField("账号", svc);
        w9e.setFieldError("账号", "账号已被占用");
        FormField svcRow = w9e.fields.get(0);
        assert "账号已被占用".equals(w9e.getErrors().get("账号")) : "getErrors 应含注入消息";
        assert svcRow.errorLabel.isVisible() : "setFieldError 应走规则错误显示通道（错误行可见）";
        assert "账号已被占用".equals(svcRow.errorLabel.getText()) : "错误行文案应为注入消息";
        Border svcBorder = svc.getBorder();
        assert svcBorder instanceof LineBorder && svcRow.invalidInk().equals(((LineBorder) svcBorder).getLineColor())
                : "setFieldError 红框应为 invalidInk 派生墨, got " + svcBorder;
        w9e.setFieldError("账号", null);
        assert !w9e.getErrors().containsKey("账号") : "setFieldError(label,null) 应清错";
        Border svcRb = svc.getBorder();
        assert svcRb instanceof LineBorder && theme().getControlBorder().equals(((LineBorder) svcRb).getLineColor())
                : "清错应恢复 controlBorder 边框, got " + svcRb;
        boolean seThrew = false;
        try { w9e.setFieldError("不存在", "x"); } catch (IllegalArgumentException e) { seThrew = true; }
        assert seThrew : "setFieldError 未知字段应 IAE（setFieldXxx 族同口径）";

        // ④ getValues / setValues：provider 值面往返（Map 按 label）+ 未命中忽略 + 非 provider 跳过
        AstForm w9v = new AstForm();
        AstInput vName = new AstInput("");
        AstTimePicker vTime = new AstTimePicker();               // 单值含秒：初值 00:00:00
        AstTriStateCheckBox vTri = new AstTriStateCheckBox();    // 初值 UNSELECTED → "false"
        AstAutoComplete vAc = new AstAutoComplete(new AstInput("框架"));
        vAc.setSuggestions("swing", "swt", "javafx");
        vAc.setFormValue("框架");   // AstInput(String) 构造参是占位符——值经 setFormValue 落位（T1 先例）
        JTextField vBare = new JTextField("裸框值", 10);
        w9v.addField("名称", vName);
        w9v.addField("时间", vTime);
        w9v.addField("三态", vTri);
        w9v.addField("框架", vAc);
        w9v.addField("裸框", vBare);   // 非 provider：getValues/setValues 跳过（javadoc 口径）
        vName.setText("值甲");
        Map<String, String> vals = w9v.getValues();
        assert vals.size() == 4 : "getValues 应只含 provider 字段（裸 JTextField 跳过）, got " + vals;
        assert "值甲".equals(vals.get("名称")) : "AstInput 值";
        assert "00:00:00".equals(vals.get("时间")) : "TimePicker 机器格式值, got " + vals.get("时间");
        assert "false".equals(vals.get("三态")) : "TriState 默认态值, got " + vals.get("三态");
        assert "框架".equals(vals.get("框架")) : "AutoComplete 输入文本值, got " + vals.get("框架");
        Map<String, String> back = new LinkedHashMap<String, String>();
        back.put("名称", "新名");
        back.put("时间", "09:30:15");
        back.put("三态", "null");
        back.put("框架", "swing");
        back.put("不存在", "忽略");
        w9v.setValues(back);
        assert "新名".equals(vName.getText()) : "setValues 应回填 AstInput";
        assert "09:30:15".equals(vTime.getFormValue()) : "setValues 应回填 TimePicker, got " + vTime.getFormValue();
        assert "null".equals(vTri.getFormValue()) : "setValues 应回填 TriState（INDETERMINATE）, got " + vTri.getFormValue();
        assert "swing".equals(vAc.getFormValue()) : "setValues 应回填 AutoComplete, got " + vAc.getFormValue();
        assert "裸框值".equals(vBare.getText()) : "非 provider 字段不应被 setValues 写";
        assert "新名".equals(w9v.getValues().get("名称")) : "回填后 getValues 往返一致";
        // 重名 label：取先登记者（getErrors/valueByLabel 同口径）
        AstForm w9dup = new AstForm();
        AstInput d1 = new AstInput(""); d1.setText("先");
        AstInput d2 = new AstInput(""); d2.setText("后");
        w9dup.addField("同名", d1);
        w9dup.addField("同名", d2);
        assert "先".equals(w9dup.getValues().get("同名")) : "重名 label 取先登记者";
        w9dup.setValues(java.util.Collections.singletonMap("同名", "改"));
        assert "改".equals(d1.getText()) && "后".equals(d2.getText()) : "setValues 只写先登记者";
        boolean svThrew = false;
        try { w9v.setValues(null); } catch (IllegalArgumentException e) { svThrew = true; }
        assert svThrew : "setValues(null) 应 IAE";
        // focusField/scrollToField 未知字段 IAE（setFieldXxx 族同口径；组件无需在窗口内即可判 IAE）
        AstForm w9g = new AstForm();
        w9g.addField("名", new AstInput(""));
        boolean gfThrew = false;
        try { w9g.focusField("不存在"); } catch (IllegalArgumentException e) { gfThrew = true; }
        assert gfThrew : "focusField 未知字段应 IAE";
        gfThrew = false;
        try { w9g.scrollToField(null); } catch (IllegalArgumentException e) { gfThrew = true; }
        assert gfThrew : "scrollToField(null) 应 IAE";

        // ---- W9 批次 C 六口（2/2）：focusField（A1 转发落内层可聚焦件）/scrollToField
        //      （视口滚动断言）——需真实窗口与已布局滚动视口 ----
        final AstForm[] w9sf = {null};
        final JFrame[] w9fw = {null};
        final AstFloatField[] w9Flt = {null};
        final AstTriStateCheckBox[] w9Tri = {null};
        final javax.swing.text.JTextComponent[] w9Inner = {null};
        final Throwable[] e9 = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame jf9 = new JFrame("W9 focus/scroll SC");
                jf9.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                AstForm sf = new AstForm();
                AstFloatField sflt = new AstFloatField("浮动");
                AstTriStateCheckBox stri = new AstTriStateCheckBox();
                for (int i = 0; i < 12; i++) sf.addField("字段" + i, new AstInput(""));
                sf.addField("浮动", sflt, new RequiredRule());
                sf.addField("三态", stri);
                JScrollPane sp = new JScrollPane(sf);
                jf9.getContentPane().setLayout(new BorderLayout());
                jf9.getContentPane().add(sp, BorderLayout.CENTER);
                jf9.setSize(360, 220);
                jf9.setVisible(true);
                jf9.validate();
                w9sf[0] = sf; w9fw[0] = jf9; w9Flt[0] = sflt; w9Tri[0] = stri;
                // scrollToField：末字段行初始在视口外 → 滚动后与视口相交
                JViewport vp = sp.getViewport();
                assert vp.getViewPosition().y == 0 : "前置：初始视口应在顶, y=" + vp.getViewPosition().y;
                FormField lastRow = sf.fields.get(sf.fields.size() - 1);
                java.awt.Rectangle lastRect = SwingUtilities.convertRectangle(
                        lastRow, new java.awt.Rectangle(lastRow.getSize()), vp.getView());
                assert !vp.getViewRect().intersects(lastRect)
                        : "前置：末字段行应在视口外, rect=" + lastRect + " view=" + vp.getViewRect();
                sf.scrollToField("三态");
                java.awt.Rectangle afterRect = SwingUtilities.convertRectangle(
                        lastRow, new java.awt.Rectangle(lastRow.getSize()), vp.getView());
                assert vp.getViewRect().intersects(afterRect)
                        : "scrollToField 后字段行应与视口相交, rect=" + afterRect + " view=" + vp.getViewRect();
                assert vp.getViewPosition().y > 0 : "视口应已下滚, y=" + vp.getViewPosition().y;
                // focusField：FloatField（有内层文本框）经 A1 转发落内层
                sf.focusField("浮动");
                java.util.ArrayDeque<Component> fq = new java.util.ArrayDeque<Component>();
                fq.add(sflt);
                javax.swing.text.JTextComponent inner = null;
                while (!fq.isEmpty() && inner == null) {
                    Component fc = fq.poll();
                    if (fc instanceof javax.swing.text.JTextComponent) {
                        inner = (javax.swing.text.JTextComponent) fc;
                    } else if (fc instanceof Container) {
                        for (Component fch : ((Container) fc).getComponents()) fq.add(fch);
                    }
                }
                w9Inner[0] = inner;
                assert inner != null : "FloatField 应含内层文本框";
            } catch (Throwable t) { e9[0] = t; }
        }}); } catch (Throwable t) { e9[0] = t; }
        try {
            // 焦点授予异步（原生窗口获焦事件排队）：EDT 条件等待至内层文本框获焦
            AwaitUtil.edtAwait(() -> w9Inner[0] != null && w9Inner[0].isFocusOwner(),
                    3000, "W9 focusField 应经 A1 转发落 FloatField 内层文本框");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert w9Inner[0].isFocusOwner() : "focusField 后内层文本框应持焦";
                    // FloatField 覆写 isFocusOwner 镜像内层——真实宿主经 KeyboardFocusManager 判
                    assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager()
                            .getFocusOwner() == w9Inner[0]
                            : "真实焦点宿主应为 FloatField 内层文本框（A1 转发），外层容器非停靠点";
                    w9sf[0].focusField("三态");   // 无内层文本框件：focus 组件自身
                } catch (Throwable t) { e9[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> w9Tri[0] != null && w9Tri[0].isFocusOwner(),
                    3000, "W9 focusField 无内层文本框件应 focus 组件自身（TriState）");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert w9Tri[0].isFocusOwner() : "TriState 自身应持焦（无内层文本框口径）";
                } catch (Throwable t) { e9[0] = t; }
            }});
        } catch (Throwable t) {
            if (e9[0] == null) e9[0] = t;   // invokeAndWait 的 InterruptedException 等调度异常
        } finally {
            // 无论断言成败都必须 dispose（可见窗口挂住 EDT 非守护线程 → 自检 JVM 挂死）
            try { Thread.sleep(200); } catch (Throwable ignore) {}
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (w9fw[0] != null) w9fw[0].dispose();
            }}); } catch (Throwable t) { if (e9[0] == null) e9[0] = t; }
        }
        if (e9[0] != null) throw new RuntimeException(e9[0]);

        // ---- W13-T1（2026-11-15）①：setFieldRules 规则整体替换——替换后 validate 按新
        //      规则判定、旧错误在替换时清除、label 未命中 IAE（requireField 族先例）----
        AstForm srf = new AstForm();
        AstInput srMail = new AstInput("");
        srMail.setText("bad-mail");
        srf.addField("邮箱", srMail, new EmailRule());
        assert !srf.validateForm() && srf.getErrors().containsKey("邮箱")
                : "前置：坏邮箱应按 EmailRule 报错, got " + srf.getErrors();
        srf.setFieldRules("邮箱");   // 整体替换为空规则
        assert !srf.getErrors().containsKey("邮箱") : "setFieldRules 应清除该字段旧错误";
        assert !srf.fieldErrors.containsKey(srf.fields.get(0)) : "错误态应按字段身份清除";
        assert srf.validateForm() : "替换为空规则后坏值不再报错（旧规则整体退场）";
        srf.setFieldRules("邮箱", new RequiredRule(), new MinLengthRule(20));
        srMail.setText("ab");        // 非空但短于 20——文档事件时未标错，不触发复检
        assert !srf.validateForm() : "新规则 MinLength(20) 应对 ab 报错";
        assert AstMessages.getFmt("form.validation.minlength", "邮箱", 20)
                .equals(srf.getErrors().get("邮箱"))
                : "错误文案应按新规则（minlength）而非旧 EmailRule, got " + srf.getErrors().get("邮箱");
        FormField srRow = srf.fields.get(0);
        assert srRow.errorLabel.isVisible()
                && srf.getErrors().get("邮箱").equals(srRow.errorLabel.getText())
                : "新规则失败应走既有错误显示通道（错误行=新规则文案）";
        srMail.setText("a-very-long-email-address@example.com");
        assert srf.validateForm() && srf.getErrors().isEmpty() : "满足新规则后应通过";
        boolean srThrew = false;
        try { srf.setFieldRules("不存在", new RequiredRule()); } catch (IllegalArgumentException e) { srThrew = true; }
        assert srThrew : "setFieldRules 未知 label 应 IAE（requireField 族先例）";
        srThrew = false;
        try { srf.setFieldRules(null); } catch (IllegalArgumentException e) { srThrew = true; }
        assert srThrew : "setFieldRules(null) 应 IAE";
        // 服务端注入错误（setFieldError）随规则替换一并清除（修复轮 1 javadoc 口径钉）：
        // 规则错误与服务端错误同存于字段错误态，替换时一并清除
        srf.setFieldError("邮箱", "服务端占用");
        assert srf.getErrors().containsKey("邮箱") : "前置：setFieldError 注入错误应入态";
        srf.setFieldRules("邮箱", new RequiredRule());
        assert !srf.getErrors().containsKey("邮箱") : "规则替换应连同服务端注入错误一并清除";

        // ---- W13-T1（2026-11-15）②：addFieldChangeListener 异构 provider 件适配——
        //      provider 件值变化 → 回调 (label, 新值=getFormValue 口径)；非 provider 裸件
        //      （裸 JTextField/JComboBox）不挂适配器不触发（javadoc 口径钉）----
        AstForm lc = new AstForm();
        AstInput lcName = new AstInput("");
        JTextField lcBare = new JTextField("", 10);
        JComboBox<String> lcCombo = new JComboBox<String>(new String[]{"甲", "乙"});
        AstSwitch lcSw = new AstSwitch();
        AstCheckbox lcAgree = new AstCheckbox("同意");
        AstTriStateCheckBox lcTri = new AstTriStateCheckBox();
        AstRate lcRate = new AstRate();
        AstTextArea lcMemo = new AstTextArea("", 2, 12);
        AstAutoComplete lcAc = new AstAutoComplete(new AstInput("框架"));
        lc.addField("名称", lcName);
        lc.addField("裸框", lcBare);
        lc.addField("下拉", lcCombo);
        lc.addField("开关", lcSw);
        lc.addField("同意", lcAgree);
        lc.addField("三态", lcTri);
        lc.addField("评分", lcRate);
        lc.addField("备注", lcMemo);
        lc.addField("框架", lcAc);
        final java.util.List<String> got = new ArrayList<String>();
        final java.util.function.BiConsumer<String, String> lcProbe =
                new java.util.function.BiConsumer<String, String>() {
                    public void accept(String label, String value) { got.add(label + "=" + value); }
                };
        lc.addFieldChangeListener(lcProbe);
        // 注册晚于 addField：addField 时已挂的适配器对后注册监听器照常广播
        lcName.setText("张三");
        assert got.contains("名称=张三") : "AstInput setText 应回调 (label,新值), got " + got;
        int bareCount = got.size();
        lcBare.setText("裸件值");
        lcCombo.setSelectedIndex(1);
        assert got.size() == bareCount && !got.toString().contains("裸框") && !got.toString().contains("下拉=")
                : "非 provider 裸件 setText/换选不得触发回调（javadoc 口径钉）, got " + got;
        lcSw.setSelected(true);
        assert got.contains("开关=true") : "AstSwitch setSelected 应回调（getFormValue 口径）, got " + got;
        lcAgree.setSelected(true);
        assert got.contains("同意=true") : "AstCheckbox setSelected 应回调, got " + got;
        lcTri.setFormValue("true");
        assert got.contains("三态=true") : "AstTriStateCheckBox setFormValue 应回调（ItemListener 口）, got " + got;
        lcRate.setValue(4f);
        assert got.contains("评分=4") : "AstRate setValue 应回调（整数无小数点口径）, got " + got;
        lcMemo.setText("多行");
        assert got.contains("备注=多行") : "AstTextArea setText 应回调, got " + got;
        lcAc.setFormValue("swing");
        assert got.contains("框架=swing") : "AstAutoComplete setFormValue 应经内嵌 AstInput 通道回调, got " + got;
        // null 宽容（存量口径：ListenerList.add 忽略 null）
        lc.addFieldChangeListener(null);

        // ---- W13-T1 修复轮 1（2026-11-16）③：单监听器异常隔离钉（照 ThemeManager
        //      fireThemeChanged 先例）——监听器一抛 RuntimeException：不得吞掉其余监听器，
        //      也不得窜出 setText 调用链（AstInput/AstTextArea 的 fire 在 DocumentListener
        //      钩内，异常窜入会打断 Swing 文本事件分发）----
        final java.util.List<String> iso = new ArrayList<String>();
        final java.util.function.BiConsumer<String, String> isoBoom =
                new java.util.function.BiConsumer<String, String>() {
                    public void accept(String label, String value) {
                        iso.add("boom");
                        throw new RuntimeException("listener-boom");
                    }
                };
        final java.util.function.BiConsumer<String, String> isoNext =
                new java.util.function.BiConsumer<String, String>() {
                    public void accept(String label, String value) { iso.add("next:" + label); }
                };
        lc.addFieldChangeListener(isoBoom);
        lc.addFieldChangeListener(isoNext);
        try {
            lcName.setText("隔离值");
        } catch (RuntimeException e) {
            throw new AssertionError("监听器异常应被隔离，不得窜出 setText 调用链", e);
        }
        assert iso.contains("boom") && iso.contains("next:名称")
                : "第一监听器抛异常后第二监听器仍应收到回调, got " + iso;

        System.out.println("AstForm self-check OK");
    }


    // --- 取值能力注册表（企业就绪评估 4.3：静默失败显式化）---
    /** 自定义组件类型取值函数注册表（精确类匹配；静态全局；ConcurrentHashMap 线程安全）。 */
    private static final java.util.Map<Class<? extends JComponent>, java.util.function.Function<JComponent, String>>
            VALUE_EXTRACTORS = new java.util.concurrent.ConcurrentHashMap<Class<? extends JComponent>, java.util.function.Function<JComponent, String>>();

    /**
     * 注册自定义组件类型的取值函数（静态全局注册表，进程级生效）。
     * <p>
     * 匹配为<strong>精确类</strong>：仅 {@code input.getClass()} 与注册类型相等才命中，
     * 不沿父类/接口回退（简单可预期——需要族级取值请逐类注册，或让组件实现
     * {@link FormValueProvider}）。查找顺序：FormValueProvider 实现最优先，其次本注册表
     * （可覆盖 JTextField/JTextArea/JComboBox 的内建取值），再次内建分支；全部未命中时
     * 取值入口抛 {@link IllegalArgumentException}。重复注册同一类型覆盖旧函数。
     *
     * @param type      组件类型（精确匹配 {@code input.getClass()}）
     * @param extractor 取值函数（入参保证是该类型实例；返回当前值的字符串表示）
     * @throws IllegalArgumentException type 或 extractor 为 null
     */
    public static void registerValueExtractor(Class<? extends JComponent> type,
            java.util.function.Function<JComponent, String> extractor) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (extractor == null) throw new IllegalArgumentException("extractor must not be null");
        VALUE_EXTRACTORS.put(type, extractor);
    }

    /**
     * 从输入组件中提取当前值（静态方法）。
     * <p>
     * 查找顺序：① {@link FormValueProvider} 实现（AstInput/AstSelect/AstInputNumber/
     * AstDatePicker/AstCascader 等自绘组件）；② {@link #registerValueExtractor} 注册表
     * （精确类匹配，可覆盖内建取值）；③ 内建支持 JTextField/JTextArea/JComboBox。
     * <p>
     * 全部未命中的未知组件类型抛 {@link IllegalArgumentException}（消息附组件类名与
     * 注册指引）——静默返回空串的行为已废止（企业就绪评估 4.3：自定义容器组件套进
     * 表单时校验永远按空串跑且用户无感知；{@link #addField} 在取初值时即刻暴露）。
     *
     * @param input 输入组件
     * @return 字符串值
     * @throws IllegalArgumentException 组件类型未注册取值能力（开发者面向，英文消息）
     */
    static String extractValueStatic(JComponent input) {
        if (input instanceof FormValueProvider) return ((FormValueProvider) input).getFormValue();
        java.util.function.Function<JComponent, String> registered = VALUE_EXTRACTORS.get(input.getClass());
        if (registered != null) return registered.apply(input);
        if (input instanceof JTextField) return ((JTextField) input).getText();
        if (input instanceof JTextArea) return ((JTextArea) input).getText();
        if (input instanceof JComboBox) {
            Object sel = ((JComboBox<?>) input).getSelectedItem();
            return sel == null ? "" : sel.toString();
        }
        throw new IllegalArgumentException("no value extractor registered for "
                + input.getClass().getName()
                + " — register via AstForm.registerValueExtractor(...) or implement FormValueProvider");
    }

    /**
     * 自检入口：同步规则断言（selfCheckRules）+ EDT 异步校验集成断言
     * （asyncSelfCheck）。
     *
     * @param args 命令行参数（未使用）
     * @throws Exception EDT 调度异常透传
     */
    public static void main(String[] args) throws Exception {
        new AstForm().selfCheckRules();
        asyncSelfCheck();
    }

    /** 规则与结构断言（原 selfCheck 主体，无 EDT 依赖部分维持原样）。 */
    private void selfCheckRules() { selfCheck(); }

    /**
     * 异步校验集成断言（2026-10-04 M2-8）：须真实 EDT（快取值与错误置位都在 EDT）。
     * 四路：通过回调 true / 拒绝置错回调 false / 同步失败先行短路（后台不执行）/
     * Checker 异常包装为 async-error（不裸抛）。结果经静态数组跨 EDT 回调，
     * 主线程轮询收敛后统一断言。
     */
    static final boolean[] A_OK = {false};
    static final boolean[] A_BAD_DONE = {true};
    static final String[] A_BAD_ERR = {null};
    static final boolean[] A_SYNC_DONE = {true};
    static final int[] A_SYNC_RAN = {0};
    static final boolean[] A_EX_DONE = {true};
    static final String[] A_EX_ERR = {null};
    static final int[] A_SETTLED = {0};   // 已完成回调路数（4 = 全收敛）

    static void asyncSelfCheck() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
            // ① 通过路径
            AstForm f1 = new AstForm();
            javax.swing.JTextField u1 = new javax.swing.JTextField("bob");
            f1.addField("用户名", u1, new RequiredRule(), new AsyncRule(new AsyncRule.Checker() {
                public String check(String value, String fieldLabel) {
                    return "admin".equals(value) ? "occupied" : null;
                }
            }));
            f1.validateFormAsync(new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean ok) { A_OK[0] = ok; A_SETTLED[0]++; }
            });
            // ② 拒绝路径
            final AstForm f2 = new AstForm();
            javax.swing.JTextField u2 = new javax.swing.JTextField("admin");
            f2.addField("用户名", u2, new RequiredRule(), new AsyncRule(new AsyncRule.Checker() {
                public String check(String value, String fieldLabel) { return "occupied-msg"; }
            }));
            f2.validateFormAsync(new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean ok) {
                    A_BAD_DONE[0] = ok;
                    A_BAD_ERR[0] = f2.getErrors().get("用户名");
                    A_SETTLED[0]++;
                }
            });
            // ③ 同步失败先行短路（后台哨兵不得执行）
            AstForm f3 = new AstForm();
            javax.swing.JTextField u3 = new javax.swing.JTextField("");
            f3.addField("用户名", u3, new RequiredRule(), new AsyncRule(new AsyncRule.Checker() {
                public String check(String value, String fieldLabel) { A_SYNC_RAN[0]++; return null; }
            }));
            f3.validateFormAsync(new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean ok) { A_SYNC_DONE[0] = ok; A_SETTLED[0]++; }
            });
            // ④ Checker 异常包装
            final AstForm f4 = new AstForm();
            javax.swing.JTextField u4 = new javax.swing.JTextField("x");
            f4.addField("用户名", u4, new RequiredRule(), new AsyncRule(new AsyncRule.Checker() {
                public String check(String value, String fieldLabel) { throw new IllegalStateException("boom"); }
            }));
            f4.validateFormAsync(new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean ok) {
                    A_EX_DONE[0] = ok;
                    A_EX_ERR[0] = f4.getErrors().get("用户名");
                    A_SETTLED[0]++;
                }
            });
        }});
        // 主线程收敛：①③④ 各一次回调 + ② 一次（同步短路路径 ③ 的回调经 invokeLater 同样到达）
        for (int i = 0; i < 200 && A_SETTLED[0] < 4; i++) Thread.sleep(30);
        assert A_SETTLED[0] == 4 : "四路回调应全部收敛, got " + A_SETTLED[0];
        assert A_OK[0] : "① 可用用户名应回调 true";
        assert !A_BAD_DONE[0] && "occupied-msg".equals(A_BAD_ERR[0])
                : "② admin 应回调 false 且置错, done=" + A_BAD_DONE[0] + " err=" + A_BAD_ERR[0];
        assert !A_SYNC_DONE[0] && A_SYNC_RAN[0] == 0
                : "③ 同步失败应短路（后台不执行）, ran=" + A_SYNC_RAN[0];
        assert !A_EX_DONE[0] && A_EX_ERR[0] != null
                : "④ Checker 异常应包装置错而非裸抛, err=" + A_EX_ERR[0];

        // 批二（2026-11-05）：setFieldVisible / setFieldEnabled——显隐纯视觉（隐藏仍参与
        // 全量校验——AstDynamicForm 分步向导依赖此语义，末步校验须能抓非当前步首错）
        {
            AstForm vf = new AstForm();
            javax.swing.JTextField req = new javax.swing.JTextField("");   // 空值必填
            javax.swing.JTextField opt = new javax.swing.JTextField("x");
            vf.addField("必填", req, new RequiredRule());
            vf.addField("可选", opt);
            assert !vf.validateForm() : "前置：必填空值应阻校验";
            vf.setFieldVisible("必填", false);
            assert !vf.validateForm() : "隐藏字段仍参与全量校验（AstDynamicForm 分步同语义）";
            vf.setFieldVisible("必填", true);
            assert !vf.validateForm() : "恢复后仍阻校验";
            vf.setFieldEnabled("可选", false);
            assert !opt.isEnabled() : "字段应禁用";
            vf.setFieldEnabled("可选", true);
            assert opt.isEnabled() : "字段应恢复启用";
            boolean fvT = false;
            try { vf.setFieldVisible("不存在", true); } catch (IllegalArgumentException e) { fvT = true; }
            assert fvT : "未知字段应 IAE";
            fvT = false;
            try { vf.setFieldEnabled(null, true); } catch (IllegalArgumentException e) { fvT = true; }
            assert fvT : "null label 应 IAE";
        }
        System.out.println("AstForm async self-check OK");
    }

}
