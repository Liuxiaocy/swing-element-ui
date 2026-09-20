package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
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
 * 注意：JPanel 继承自 java.awt.Container，已存在 void validate() 方法，
 * 故表单校验方法命名为 validateForm() 以避免返回类型冲突。
 */
public class AstForm extends AstContainerComponent {
    /** 标签位于字段左侧。 */
    public static final int POS_LEFT = 0;
    /** 标签位于字段上方。 */
    public static final int POS_TOP = 1;
    /** 标签位于字段右侧。 */
    public static final int POS_RIGHT = 2;
    /** 标签位置（POS_LEFT / POS_TOP / POS_RIGHT）。 */
    private int labelPosition = POS_LEFT;
    /** 标签固定宽度（仅 POS_LEFT 时生效）。 */
    private int labelWidth = 100;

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
     *  注：与 AstInput/AstSelect 的 TIER_HEIGHT 数值同源，轻微-14（ControlMetrics 收敛）落地后合并。 */
    private static final int[] TIER_CELL_H = {40, 32, 28};

    // --- Validation rules ---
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
            if (value == null || value.trim().isEmpty()) return fieldLabel + "不能为空";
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
            if (value == null) return fieldLabel + "不能为空";
            if (value.length() < min) return fieldLabel + "至少" + min + "个字符";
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
            if (value != null && value.length() > max) return fieldLabel + "不超过" + max + "个字符";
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
        public EmailRule() { super("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", "邮箱格式不正确"); }
    }

    /**
     * 中国大陆手机号格式校验规则。
     * <p>
     * 匹配 1 开头的 11 位数字。
     */
    public static class PhoneRule extends RegexRule {
        /** 构造手机号校验规则。 */
        public PhoneRule() { super("^1[3-9]\\d{9}$", "手机号格式不正确"); }
    }

    /**
     * 类型校验规则：校验值是否为指定类型（数字或日期）。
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
                try { Double.parseDouble(value); return null; }
                catch (NumberFormatException e) { return label + "必须是数字"; }
            }
            try { java.time.LocalDate.parse(value, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE); return null; }
            catch (Exception e) { return label + "日期格式应为 yyyy-MM-dd"; }
        }
    }

    // --- Form fields ---
    /** 表单字段列表（保持添加顺序）。 */
    private final List<FormField> fields = new ArrayList<FormField>();
    /** 校验错误映射（字段标签 → 错误提示）。 */
    private final Map<String, String> errors = new LinkedHashMap<String, String>();

    /** 创建表单，使用纵向 BoxLayout 布局，背景透明。 */
    public AstForm() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
    }

    /**
     * 设置标签位置。
     *
     * @param p 位置常量，接受 {@link #POS_LEFT}、{@link #POS_TOP} 或 {@link #POS_RIGHT}
     * @throws IllegalArgumentException 当 p 不合法时
     */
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
     * 获取当前尺寸档位。
     *
     * @return 尺寸档位常量
     */
    public int getSizeTier() { return sizeTier; }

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
     * 新增字段会自动套用表单当前的尺寸档位。
     *
     * @param label 字段标签文字
     * @param input 输入组件（如 JTextField、AstInput 等）
     * @param rules 校验规则数组（可变参数，按顺序执行，遇到第一个失败即停止）
     * @throws IllegalArgumentException 当 label 或 input 为 null 时
     */
    public void addField(String label, JComponent input, ValidationRule... rules) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        if (input == null) throw new IllegalArgumentException("input must not be null");
        applySizeTier(input, sizeTier); // 新增字段跟随表单当前档位
        FormField field = new FormField(label, input, rules);
        fields.add(field);
        add(field);
        // 邻近法则（间距语义层）：字段与字段之间是「组间」间距，取语义 token getSpaceGroup()
        //（三层映射：group → 尺码层 lg 档 → 24px），保证 组间 ≥ 2 × 组内（标签-输入框
        // getSpaceInline()，→ sm 档 8px），让间距差异本身承载分组信息。
        add(Box.createVerticalStrut(theme().getSpaceGroup()));
    }

    /**
     * 校验整个表单。
     * <p>
     * 遍历所有字段，依次执行其校验规则。第一个失败的规则会触发错误动画并记录到 errors 映射中。
     *
     * @return true 表示全部通过，false 表示存在校验失败的字段
     */
    public boolean validateForm() {
        errors.clear();
        boolean allValid = true;
        for (FormField f : fields) {
            String value = extractValue(f.input);
            String firstError = null;
            for (ValidationRule rule : f.rules) {
                String err = rule.validate(value, f.label);
                if (err != null) { firstError = err; break; }
            }
            if (firstError != null) {
                errors.put(f.label, firstError);
                f.showError(firstError);
                allValid = false;
            } else {
                f.clearError();
            }
        }
        return allValid;
    }

    /**
     * 获取当前所有校验错误（防御性拷贝）。
     *
     * @return 字段标签 → 错误提示的有序映射
     */
    public Map<String, String> getErrors() { return new LinkedHashMap<String, String>(errors); }

    /** 清除所有字段的错误状态和错误提示。 */
    public void clearAllErrors() {
        errors.clear();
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

    // --- FormField: one row with label + input + error ---
    /**
     * 表单字段行组件：包含标签、输入组件和错误提示。
     * <p>
     * 支持校验错误动画（错误行展开/收起 + 抖动效果）。
     */
    private final class FormField extends AstInteractiveComponent {
        /** 字段标签文字。 */
        final String label;
        /** 输入组件。 */
        final JComponent input;
        /** 校验规则数组。 */
        final ValidationRule[] rules;
        /** 错误提示标签。 */
        final JLabel errorLabel;
        /** 抖动动画的水平偏移量。 */
        int xOffset = 0;
        /** 上次已据其布局过的 error 进度。只在进度变化时 revalidate，避免每帧重复重排。 */
        float laidOutErrorProgress = -1f;
        /** 字段初始值（用于 reset）。 */
        String initialValue;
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
                        AstForm.this.labelWidth, TIER_CELL_H[AstForm.this.sizeTier]));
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
            //   组间（字段-字段）= getSpaceGroup()：见 addField 的 strut。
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
                s.setForeground(theme().getDanger());
                s.setFont(theme().getFontBase());
            }
            star = s;
            lbl = new JLabel(label + suffix);
            lbl.setFont(theme().getFontBase());
            lbl.setForeground(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), Color.WHITE, "AstForm label");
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
            errorLabel.setForeground(theme().getDanger());
            errorLabel.setPreferredSize(new Dimension(0, 0)); // collapsed
            errorLabel.setVisible(false);
            add(errorLabel, BorderLayout.SOUTH);
            // Place label according to position
            if (pos == POS_LEFT) add(labelCell, BorderLayout.WEST);
            else if (pos == POS_TOP) add(labelCell, BorderLayout.NORTH);
            else add(labelCell, BorderLayout.EAST);

            initialValue = AstForm.this.extractValue(input);
        }

        @Override protected void paintChildren(Graphics g) {
            if (xOffset != 0) g.translate(xOffset, 0);
            super.paintChildren(g);
            if (xOffset != 0) g.translate(-xOffset, 0);
        }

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
                Color d = theme().getDanger();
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

        @Override
        protected void selfCheck() { }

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
                ((JTextField) input).setBorder(BorderFactory.createLineBorder(theme().getDanger(), 1));
            }
        }

        /** 清除校验错误：触发展开收起动画，恢复输入组件边框。 */
        void clearError() {
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 0f);
            if (input instanceof FormInvalidMarker) ((FormInvalidMarker) input).setInvalid(false);
            if (input instanceof JTextField) {
                ((JTextField) input).setBorder(BorderFactory.createLineBorder(theme().getBorderBase(), 1));
            }
        }

        /** 将字段值重置为初始值。支持 FormValueProvider 和 JTextField。 */
        void resetField() {
            if (input instanceof FormValueProvider) ((FormValueProvider) input).setFormValue(initialValue);
            else if (input instanceof JTextField) ((JTextField) input).setText(initialValue);
        }
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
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
            // --- T3-1 邻近法则间距层级（间距 token 化样板）：组内 sm / 组间 lg / 错误行 xs ---
            // 组间：字段与字段之间的 strut 必须取 lg 档
            for (int i = 1; i < form.getComponentCount(); i += 2) {
                int strutH = ((JComponent) form.getComponent(i)).getPreferredSize().height;
                assert strutH == theme().getSpaceLg()
                        : "字段间距(组间)应为 getSpaceLg()=" + theme().getSpaceLg() + ", got " + strutH;
            }
            // 组内：标签-输入框 hgap = sm；错误行-输入框 vgap = xs
            BorderLayout fieldLayout = (BorderLayout) ((JComponent) form.getComponent(0)).getLayout();
            assert fieldLayout.getHgap() == theme().getSpaceSm()
                    : "标签-输入框间距(组内)应为 getSpaceSm()=" + theme().getSpaceSm()
                      + ", got " + fieldLayout.getHgap();
            assert fieldLayout.getVgap() == theme().getSpaceXs()
                    : "错误行-输入框间距应为 getSpaceXs()=" + theme().getSpaceXs()
                      + ", got " + fieldLayout.getVgap();
            // 邻近法则 50% 规则：组间距 ≥ 2 × 组内间距
            assert theme().getSpaceLg() >= 2 * theme().getSpaceSm()
                    : "邻近法则：组间(getSpaceLg())应 ≥ 2×组内(getSpaceSm())";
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
            FormField tierRow = (FormField) form.getComponent(0);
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
            FormField topRow = (FormField) topForm.getComponent(0);
            int labelBottomAbs = topRow.labelCell.getY() + topRow.lbl.getY() + topRow.lbl.getHeight();
            int topGap = topField.getY() - labelBottomAbs;
            assert topGap == theme().getSpaceSm()
                    : "POS_TOP 标签-输入框几何间距应为 getSpaceSm()=" + theme().getSpaceSm()
                      + ", got " + topGap;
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
        try { Thread.sleep(500); } catch (Throwable ignore) {}   // 主线程 sleep：让 200ms 动画跑完
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                FormField f0 = null;
                for (Component c : fr[0].getComponents()) {
                    if (c instanceof FormField) { f0 = (FormField) c; break; }
                }
                assert f0 != null : "应能定位到字段行";
                assert f0.errorLabel.isVisible() : "校验失败后错误标签应可见";
                assert !f0.errorLabel.getText().trim().isEmpty() : "错误标签应有文案";
                assert f0.errorLabel.getHeight() > 8
                        : "错误行必须立即有高度（不得等用户改变窗口大小才显示），实际高度="
                          + f0.errorLabel.getHeight();
                assert f0.errorLabel.getWidth() > 20
                        : "错误行必须有宽度，实际=" + f0.errorLabel.getWidth();
                f0.clearError();   // 收起，别留下运行中的动画
            } catch (Throwable t) { e2[0] = t; }
        }}); } catch (Throwable t) { e2[0] = t; }
        // 无论断言成败都必须 dispose：留下可见窗口会让 AWT 事件线程（非 daemon）一直存活，
        // 自检 JVM 就永不退出（批量自检表现为超时挂死），断言失败的原因反而看不到。
        try { Thread.sleep(400); } catch (Throwable ignore) {}
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (fw[0] != null) fw[0].dispose();
        }}); } catch (Throwable t) { if (e2[0] == null) e2[0] = t; }
        if (e2[0] != null) throw new RuntimeException(e2[0]);

        System.out.println("AstForm self-check OK");
    }

    /**
     * 从输入组件中提取当前值（静态方法，支持多种组件类型）。
     * <p>
     * 支持的类型：FormValueProvider、JTextField、JTextArea、JComboBox。
     * 不支持的类型返回空字符串。
     *
     * @param input 输入组件
     * @return 字符串值
     */
    static String extractValueStatic(JComponent input) {
        if (input instanceof FormValueProvider) return ((FormValueProvider) input).getFormValue();
        if (input instanceof JTextField) return ((JTextField) input).getText();
        if (input instanceof JTextArea) return ((JTextArea) input).getText();
        if (input instanceof JComboBox) {
            Object sel = ((JComboBox<?>) input).getSelectedItem();
            return sel == null ? "" : sel.toString();
        }
        return "";
    }

    public static void main(String[] args) {
        new AstForm().selfCheck();
    }
}
