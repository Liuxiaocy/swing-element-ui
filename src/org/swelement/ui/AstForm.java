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
    public static final int POS_LEFT = 0, POS_TOP = 1, POS_RIGHT = 2;
    private int labelPosition = POS_LEFT;
    private int labelWidth = 100;

    /** 尺寸档位（0=large 1=default 2=small），仅下发到已实现 setSize(int) 的字段组件。 */
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private int sizeTier = SIZE_DEFAULT;

    // --- Validation rules ---
    public interface ValidationRule {
        String validate(String value, String fieldLabel);
        // Return null if valid, error message string if invalid
    }

    public static class RequiredRule implements ValidationRule {
        public String validate(String value, String fieldLabel) {
            if (value == null || value.trim().isEmpty()) return fieldLabel + "不能为空";
            return null;
        }
    }

    public static class MinLengthRule implements ValidationRule {
        private final int min;
        public MinLengthRule(int min) { this.min = min; }
        public String validate(String value, String fieldLabel) {
            if (value == null) return fieldLabel + "不能为空";
            if (value.length() < min) return fieldLabel + "至少" + min + "个字符";
            return null;
        }
    }

    public static class MaxLengthRule implements ValidationRule {
        private final int max;
        public MaxLengthRule(int max) { this.max = max; }
        public String validate(String value, String fieldLabel) {
            if (value != null && value.length() > max) return fieldLabel + "不超过" + max + "个字符";
            return null;
        }
    }

    public static class RegexRule implements ValidationRule {
        private final java.util.regex.Pattern pattern;
        private final String message;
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

    public static class EmailRule extends RegexRule {
        public EmailRule() { super("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", "邮箱格式不正确"); }
    }

    public static class PhoneRule extends RegexRule {
        public PhoneRule() { super("^1[3-9]\\d{9}$", "手机号格式不正确"); }
    }

    public static class TypeRule implements ValidationRule {
        public enum Kind { NUMBER, DATE }
        private final Kind kind;
        public TypeRule(Kind k) { this.kind = k; }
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
    private final List<FormField> fields = new ArrayList<FormField>();
    private final Map<String, String> errors = new LinkedHashMap<String, String>();

    public AstForm() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
    }

    public void setLabelPosition(int p) {
        if (p < POS_LEFT || p > POS_RIGHT) throw new IllegalArgumentException("label position");
        this.labelPosition = p;
    }

    public void setLabelWidth(int w) {
        if (w < 0) throw new IllegalArgumentException("label width");
        this.labelWidth = w;
    }

    /** 设置整表尺寸档位：反射调用每个字段组件的 setSize(int)（AstInput/AstSelect 等已实现）。
     *  未实现该方法的组件（如原生 JTextField）静默跳过；之后新增的字段也自动套用当前档位。 */
    public void setSize(int tier) {
        if (tier < SIZE_LARGE || tier > SIZE_SMALL) throw new IllegalArgumentException("size tier: " + tier);
        this.sizeTier = tier;
        for (FormField f : fields) applySizeTier(f.input, tier);
        revalidate();
        repaint();
    }

    public int getSizeTier() { return sizeTier; }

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

    public void addField(String label, JComponent input, ValidationRule... rules) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        if (input == null) throw new IllegalArgumentException("input must not be null");
        applySizeTier(input, sizeTier); // 新增字段跟随表单当前档位
        FormField field = new FormField(label, input, rules);
        fields.add(field);
        add(field);
        add(Box.createVerticalStrut(8));
    }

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

    public Map<String, String> getErrors() { return new LinkedHashMap<String, String>(errors); }

    public void clearAllErrors() {
        errors.clear();
        for (FormField f : fields) f.clearError();
    }

    public void reset() {
        clearAllErrors();
        for (FormField f : fields) f.resetField();
    }

    private String extractValue(JComponent input) {
        return extractValueStatic(input);
    }

    // --- FormField: one row with label + input + error ---
    private final class FormField extends AstInteractiveComponent {
        final String label;
        final JComponent input;
        final ValidationRule[] rules;
        final JLabel errorLabel;
        int xOffset = 0;
        /** 上次已据其布局过的 error 进度。只在进度变化时 revalidate，避免每帧重复重排。 */
        float laidOutErrorProgress = -1f;
        String initialValue;
        final JPanel labelCell;
        final JLabel lbl;
        final JLabel star;

        FormField(String label, JComponent input, ValidationRule[] rules) {
            this.label = label;
            this.input = input;
            this.rules = rules == null ? new ValidationRule[0] : rules;
            setLayout(new BorderLayout(12, 4));
            setFont(UIManager.getFont("Label.font"));

            anim.register("error", 200, Easing::easeOut);
            anim.register("shake", 300, Easing::easeInOut);

            boolean required = false;
            for (ValidationRule r : rules) if (r instanceof RequiredRule) { required = true; break; }
            int pos = AstForm.this.labelPosition;
            String suffix = (pos == POS_TOP) ? "" : "：";

            JLabel s = null;
            if (required) {
                s = new JLabel("*");
                s.setForeground(theme().getDanger());
                s.setFont(getFont().deriveFont(14f));
            }
            star = s;
            lbl = new JLabel(label + suffix);
            lbl.setFont(getFont().deriveFont(14f));
            lbl.setForeground(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), Color.WHITE, "AstForm label");
            labelCell = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            labelCell.setOpaque(false);
            if (star != null) labelCell.add(star);
            labelCell.add(lbl);
            if (pos == POS_LEFT) labelCell.setPreferredSize(new Dimension(AstForm.this.labelWidth, 28));

            // Control: CENTER
            add(input, BorderLayout.CENTER);
            // Error label: SOUTH, hidden initially
            errorLabel = new JLabel(" ");
            errorLabel.setFont(getFont().deriveFont(12f));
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

        void clearError() {
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 0f);
            if (input instanceof FormInvalidMarker) ((FormInvalidMarker) input).setInvalid(false);
            if (input instanceof JTextField) {
                ((JTextField) input).setBorder(BorderFactory.createLineBorder(theme().getBorderBase(), 1));
            }
        }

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
            // --- 尺寸档位下发：AstInput 高度随档位（40/32/28），原生 JTextField 静默跳过 ---
            AstInput tierInput = new AstInput("");
            form.addField("档位", tierInput); // 三个原生 JTextField 字段同时验证"跳过不炸"
            assert tierInput.getPreferredSize().height == 32 : "default input h=" + tierInput.getPreferredSize().height;
            form.setSize(SIZE_LARGE);
            assert form.getSizeTier() == SIZE_LARGE : "form tier";
            assert tierInput.getPreferredSize().height == 40 : "large input h=" + tierInput.getPreferredSize().height;
            AstInput laterInput = new AstInput(""); // set 后新增字段自动套用当前档位
            form.addField("后加", laterInput);
            assert laterInput.getPreferredSize().height == 40 : "later field inherits tier, h=" + laterInput.getPreferredSize().height;
            form.setSize(SIZE_SMALL);
            assert tierInput.getPreferredSize().height == 28 : "small input h=" + tierInput.getPreferredSize().height;
            boolean tierThrew = false;
            try { form.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
            assert tierThrew : "invalid tier must throw";
            // Off-screen paint form to trigger assertContrast for label
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(400, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { form.paint(gg); } finally { gg.dispose(); }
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

    /** 自检辅助：暴露 extractValue 供静态自检调用。 */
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
