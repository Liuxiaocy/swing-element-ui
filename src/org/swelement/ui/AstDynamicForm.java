package org.swelement.ui;

import org.swelement.framework.util.AstMessages;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 动态表单（阶段三收尾 B3）——{@link AstForm} 子类：用 {@link FieldSpec} 声明式字段规格
 * 描述表单，{@link #build()} 时一次性展开为 {@link AstForm#addField} 调用，校验完全复用
 * {@link AstForm#validateForm()}（继承，不重写）。MES specs JSON 驱动录入的落地基础；
 * JSON 解析不做——业务侧供 spec 列表，保持零依赖。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstDynamicForm form = new AstDynamicForm();
 *   form.addFieldSpec(new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT).required(true));
 *   form.addFieldSpec(new AstDynamicForm.FieldSpec("年龄", AstDynamicForm.InputType.NUMBER));
 *   form.addFieldSpec(new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
 *           .options("生产部", "质检部"));
 *   form.build();                       // 构建期一次性展开（二次调用 IAE）
 *   if (form.validateForm()) { ... }    // 继承自 AstForm
 * </pre>
 *
 * <p><b>展开规则</b>（{@link InputType} → 字段组件 + 内建规则）：
 * <ul>
 *   <li>TEXT → {@link AstInput}；</li>
 *   <li>NUMBER → {@link AstInputNumber}（范围 [-1e12, 1e12]，步进 1）+ {@link AstForm.TypeRule}（NUMBER）；</li>
 *   <li>DATE → {@link AstDatePicker}（单值模式）+ {@link AstForm.TypeRule}（DATE）；</li>
 *   <li>SELECT → {@link AstSelect}（单选、不可筛选，标签即值；options 必填）；</li>
 *   <li>CHECKBOX → 值适配的 {@link AstCheckbox}（表单值 "true"/"false"；
 *       {@link AstCheckbox} 本身不实现 FormValueProvider，由私有 ValueCheckbox 包装）。</li>
 * </ul>
 * 规格附加：required → {@link AstForm.RequiredRule}（CHECKBOX 为必勾规则，"false" 不通过）；
 * regex → {@link AstForm.RegexRule}（错误文案 = 标签 + " 格式不正确"）；defaultValue →
 * 构建时写入组件初始值（NUMBER 须可解析数值、DATE 须 yyyy-MM-dd、CHECKBOX 须 true/false，
 * 违反即 {@link IllegalArgumentException} 且消息附值）。
 *
 * <p>文案（regex 错误提示等）本轮中文直写（既定 Ruling，i18n 迁移随后续批次）。
 */
public class AstDynamicForm extends AstForm {

    // ==================== 公共类型 ====================

    /** 字段输入类型（B3）：TEXT/NUMBER/DATE/SELECT/CHECKBOX。 */
    public enum InputType { TEXT, NUMBER, DATE, SELECT, CHECKBOX }

    /**
     * 字段规格：label + inputType（SELECT 需 options）+ required + regex + defaultValue。
     * setter 为链式（返回 this），便于声明式组装。
     */
    public static final class FieldSpec {
        private final String label;
        private final InputType inputType;
        private final List<String> options = new ArrayList<String>();
        private boolean required;
        private String regex;
        private String defaultValue;

        /**
         * 创建字段规格。
         *
         * @param label     字段标签（非 null）
         * @param inputType 输入类型（非 null）
         * @throws IllegalArgumentException label 或 inputType 为 null
         */
        public FieldSpec(String label, InputType inputType) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            if (inputType == null) throw new IllegalArgumentException("inputType must not be null");
            this.label = label;
            this.inputType = inputType;
        }

        /** 设置必填（默认 false）。 */
        public FieldSpec required(boolean b) { this.required = b; return this; }

        /**
         * 设置正则校验（RegexRule：空值跳过，由 required 负责）。
         *
         * @param r 正则表达式（非空）
         * @throws IllegalArgumentException r 为 null 或空串
         */
        public FieldSpec regex(String r) {
            if (r == null || r.isEmpty()) throw new IllegalArgumentException("regex must not be empty");
            this.regex = r;
            return this;
        }

        /** 设置默认值（构建时写入组件；语义见类注释展开规则）。 */
        public FieldSpec defaultValue(String v) { this.defaultValue = v; return this; }

        /**
         * 设置 SELECT 选项（标签即值）。
         *
         * @param opts 选项标签（非空、不含 null）
         * @throws IllegalArgumentException opts 为空或含 null
         */
        public FieldSpec options(String... opts) {
            if (opts == null || opts.length == 0) throw new IllegalArgumentException("options must not be empty");
            for (String o : opts) if (o == null) throw new IllegalArgumentException("option must not be null");
            options.clear();
            for (String o : opts) options.add(o);
            return this;
        }

        /** 字段标签。 */
        public String getLabel() { return label; }
        /** 输入类型。 */
        public InputType getInputType() { return inputType; }
        /** SELECT 选项（防御性拷贝）。 */
        public List<String> getOptions() { return new ArrayList<String>(options); }
        /** 是否必填。 */
        public boolean isRequired() { return required; }
        /** 正则（未设置为 null）。 */
        public String getRegex() { return regex; }
        /** 默认值（未设置为 null）。 */
        public String getDefaultValue() { return defaultValue; }
    }

    /** CHECKBOX 必勾规则："false"/"" 均不通过（RequiredRule 只挡空串，"false" 会漏过）。 */
    private static final class RequiredCheckedRule implements ValidationRule {
        private final String label;
        RequiredCheckedRule(String label) { this.label = label; }
        public String validate(String value, String fieldLabel) {
            return "true".equals(value) ? null : AstMessages.getFmt("dynamicform.rule.must-check", label);
        }
    }

    /** CHECKBOX 字段值适配：包装出 "true"/"false" 表单值（AstForm.extractValueStatic 识别 FormValueProvider）。 */
    private static final class ValueCheckbox extends AstCheckbox implements FormValueProvider {
        ValueCheckbox(String text) { super(text); }
        @Override public String getFormValue() { return isSelected() ? "true" : "false"; }
        @Override public void setFormValue(String v) { setSelected("true".equals(v)); }
    }

    // ==================== 状态 ====================

    /** 字段规格列表（保持添加顺序；build 后冻结）。 */
    private final List<FieldSpec> specs = new ArrayList<FieldSpec>();
    /** 是否已构建（一次性展开守卫）。 */
    private boolean built = false;

    /** 创建动态表单（未构建；字段规格经 {@link #addFieldSpec} 添加，{@link #build()} 展开）。 */
    public AstDynamicForm() {
        super();
    }

    // ==================== 规格 API ====================

    /**
     * 添加字段规格（build 前有效）。
     *
     * @param spec 字段规格（非 null）
     * @throws IllegalArgumentException spec 为 null，或表单已构建
     */
    public void addFieldSpec(FieldSpec spec) {
        if (spec == null) throw new IllegalArgumentException("spec must not be null");
        if (built) throw new IllegalArgumentException("form already built");
        specs.add(spec);
    }

    /**
     * 清空全部字段规格（build 前有效）。
     *
     * @throws IllegalArgumentException 表单已构建
     */
    public void clearFieldSpecs() {
        if (built) throw new IllegalArgumentException("form already built");
        specs.clear();
    }

    /** 当前规格数量。 */
    public int getSpecCount() { return specs.size(); }

    /** 是否已构建（{@link #build()} 后为 true）。 */
    public boolean isBuilt() { return built; }

    /**
     * 构建期一次性展开：按添加顺序把每个规格映射为具体字段组件 + 规则，逐个
     * {@link AstForm#addField}（含 required/regex/type 内建规则）。构建后规格冻结
     * （addFieldSpec/clearFieldSpecs/再次 build 均 {@link IllegalArgumentException}）。
     *
     * <p><b>失败语义</b>：构建开始即置位已构建标志——任一规格非法（SELECT 缺 options、
     * defaultValue 与类型不符）抛 {@link IllegalArgumentException} 时表单处于<b>半构建且
     * 永久冻结</b>状态：已展开的字段保留、无重试；重新组装规格需新建实例。
     *
     * @throws IllegalArgumentException 表单已构建，或规格不合法（消息附标签与值）
     */
    public void build() {
        if (built) throw new IllegalArgumentException("build() must be called once");
        built = true;
        for (FieldSpec spec : specs) {
            List<ValidationRule> rules = new ArrayList<ValidationRule>();
            if (spec.required) {
                rules.add(spec.inputType == InputType.CHECKBOX
                        ? new RequiredCheckedRule(spec.label) : new RequiredRule());
            }
            if (spec.regex != null) rules.add(new RegexRule(spec.regex,
                    AstMessages.getFmt("dynamicform.rule.invalid-format", spec.label)));
            if (spec.inputType == InputType.NUMBER) rules.add(new TypeRule(TypeRule.Kind.NUMBER));
            if (spec.inputType == InputType.DATE) rules.add(new TypeRule(TypeRule.Kind.DATE));
            addField(spec.label, createInput(spec), rules.toArray(new ValidationRule[0]));
        }
    }

    /**
     * 获取指定标签的字段输入组件（首个同名规格；业务侧读取/写入字段值入口）。
     * 依赖「构建顺序即字段区添加顺序」约定（AstGrid 行优先与规格列表同序）。
     *
     * @param label 字段标签
     * @return 输入组件；无该标签字段返回 null
     */
    public JComponent getField(String label) {
        int idx = -1;
        for (int i = 0; i < specs.size(); i++) {
            if (specs.get(i).label.equals(label)) { idx = i; break; }
        }
        return idx < 0 ? null : fieldAt(idx);
    }

    // ==================== 展开 ====================

    /** 按规格创建字段输入组件并应用默认值（规则见类注释展开规则）。 */
    private JComponent createInput(FieldSpec spec) {
        switch (spec.inputType) {
            case TEXT: {
                AstInput in = new AstInput("");
                if (spec.defaultValue != null) in.setText(spec.defaultValue);
                return in;
            }
            case NUMBER: {
                AstInputNumber in = new AstInputNumber(-1e12, 1e12, 1, 0);
                if (spec.defaultValue != null) {
                    try {
                        in.setValue(Double.parseDouble(spec.defaultValue.trim()));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "NUMBER defaultValue must be numeric: " + spec.defaultValue);
                    }
                }
                return in;
            }
            case DATE: {
                AstDatePicker in = new AstDatePicker();
                if (spec.defaultValue != null) {
                    java.time.LocalDate d;
                    try {
                        d = java.time.LocalDate.parse(spec.defaultValue.trim());
                    } catch (Exception e) {
                        throw new IllegalArgumentException(
                                "DATE defaultValue must be yyyy-MM-dd: " + spec.defaultValue);
                    }
                    in.setDate(d);
                }
                return in;
            }
            case SELECT: {
                if (spec.options.isEmpty()) {
                    throw new IllegalArgumentException("SELECT spec needs options: " + spec.label);
                }
                AstSelect in = new AstSelect(spec.options.toArray(new String[0]));
                if (spec.defaultValue != null) in.setFormValue(spec.defaultValue);
                return in;
            }
            case CHECKBOX: {
                ValueCheckbox in = new ValueCheckbox(spec.label);
                if (spec.defaultValue != null) {
                    if ("true".equals(spec.defaultValue)) in.setSelected(true);
                    else if ("false".equals(spec.defaultValue)) in.setSelected(false);
                    else throw new IllegalArgumentException(
                            "CHECKBOX defaultValue must be true/false: " + spec.defaultValue);
                }
                return in;
            }
            default: throw new IllegalStateException("unreachable input type: " + spec.inputType);
        }
    }

    /**
     * 按构建顺序定位第 idx 个字段的输入组件：字段区（fieldsGrid，BorderLayout.CENTER）
     * 的第 idx 个子组件即 FormField（AstForm 私有行组件，BorderLayout 布局），
     * 其 CENTER 约束组件即输入组件。
     */
    private JComponent fieldAt(int idx) {
        java.awt.Container fieldsGrid = null;
        for (java.awt.Component c : getComponents()) {
            if (c instanceof AstGrid) { fieldsGrid = (java.awt.Container) c; break; }
        }
        if (fieldsGrid == null || idx >= fieldsGrid.getComponentCount()) return null;
        // getLayout() 定义在 java.awt.Container（任何 JDK 均如此）——字段行（FormField，Container
        // 谱系）经 Container 强转后取其 BorderLayout 的 CENTER 输入组件，属标准写法。
        java.awt.Component cell = fieldsGrid.getComponent(idx);
        if (!(cell instanceof java.awt.Container)) return null;
        if (!(((java.awt.Container) cell).getLayout() instanceof BorderLayout)) return null;
        return (JComponent) ((BorderLayout) ((java.awt.Container) cell).getLayout())
                .getLayoutComponent(BorderLayout.CENTER);
    }

    // ==================== 自检 ====================

    /** 自检入口：规格守卫（IAE 附值）、一次性展开守卫、五类型展开 + 默认值、
     *  validateForm 继承行为、getField 定位、双主题离屏绘制烟雾。 */
    public static void main(String[] args) {
        // ---- ⑴ addFieldSpec / FieldSpec 守卫 ----
        AstDynamicForm g = new AstDynamicForm();
        boolean threw = false;
        try { g.addFieldSpec(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null spec";
        threw = false;
        try { new FieldSpec(null, InputType.TEXT); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null label";
        threw = false;
        try { new FieldSpec("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null inputType";
        threw = false;
        try { new FieldSpec("x", InputType.TEXT).regex(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "empty regex";
        threw = false;
        try { new FieldSpec("x", InputType.SELECT).options((String[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null options";
        threw = false;
        try { new FieldSpec("x", InputType.SELECT).options("a", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null option";

        // ---- ⑵ 构建：五类型展开 + 默认值 ----
        final AstDynamicForm f = new AstDynamicForm();
        f.addFieldSpec(new FieldSpec("姓名", InputType.TEXT).required(true).defaultValue("张三"));
        f.addFieldSpec(new FieldSpec("年龄", InputType.NUMBER).required(true).defaultValue("30"));
        f.addFieldSpec(new FieldSpec("入职日期", InputType.DATE).defaultValue("2026-01-15"));
        f.addFieldSpec(new FieldSpec("部门", InputType.SELECT).options("生产部", "质检部", "仓储部").defaultValue("质检部"));
        f.addFieldSpec(new FieldSpec("同意协议", InputType.CHECKBOX).required(true).defaultValue("false"));
        f.addFieldSpec(new FieldSpec("工号", InputType.TEXT).regex("^W\\d{6}$"));
        assert f.getSpecCount() == 6 : "6 specs, got " + f.getSpecCount();
        assert !f.isBuilt() : "未构建";
        f.build();
        assert f.isBuilt() : "已构建";

        // 一次性守卫：二次 build / built 后 addFieldSpec / clearFieldSpecs → IAE
        threw = false;
        try { f.build(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "二次 build 应 IAE";
        threw = false;
        try { f.addFieldSpec(new FieldSpec("x", InputType.TEXT)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "built 后 addFieldSpec 应 IAE";
        threw = false;
        try { f.clearFieldSpecs(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "built 后 clearFieldSpecs 应 IAE";

        // 默认值落位（getField 定位）
        AstInput name = (AstInput) f.getField("姓名");
        assert name != null : "getField 姓名";
        assert "张三".equals(name.getText()) : "TEXT 默认值, got '" + name.getText() + "'";
        AstInputNumber age = (AstInputNumber) f.getField("年龄");
        assert "30".equals(age.getFormValue()) : "NUMBER 默认值, got '" + age.getFormValue() + "'";
        AstDatePicker hired = (AstDatePicker) f.getField("入职日期");
        assert "2026-01-15".equals(hired.getFormValue()) : "DATE 默认值, got '" + hired.getFormValue() + "'";
        AstSelect dept = (AstSelect) f.getField("部门");
        assert "质检部".equals(dept.getFormValue()) : "SELECT 默认值, got '" + dept.getFormValue() + "'";
        ValueCheckbox agree = (ValueCheckbox) f.getField("同意协议");
        assert !agree.isSelected() && "false".equals(agree.getFormValue()) : "CHECKBOX 默认 false";
        assert f.getField("不存在") == null : "未知标签返回 null";

        // ---- ⑶ validateForm 继承：协议未勾 + 工号格式错误 → 2 处失败 ----
        ((AstInput) f.getField("工号")).setText("ABC");
        boolean ok = f.validateForm();
        assert !ok : "未勾协议 + 坏工号应失败";
        Map<String, String> errs = f.getErrors();
        assert errs.containsKey("同意协议") : "CHECKBOX 必勾应失败";
        assert errs.containsKey("工号") : "regex 应失败";
        assert errs.size() == 2 : "错误集合=协议+工号, got " + errs;

        // ---- ⑷ 修复后全部通过 ----
        agree.setSelected(true);
        ((AstInput) f.getField("工号")).setText("W123456");
        ok = f.validateForm();
        assert ok : "勾选协议 + 合法工号后应通过, errs=" + f.getErrors();
        assert f.getErrors().isEmpty() : "无错误";

        // ---- ⑸ 构建期默认值不合法 → IAE 附值 ----
        threw = false;
        try {
            AstDynamicForm bad = new AstDynamicForm();
            bad.addFieldSpec(new FieldSpec("数量", InputType.NUMBER).defaultValue("abc"));
            bad.build();
        } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("abc"); }
        assert threw : "NUMBER 坏默认值应 IAE 附值";
        threw = false;
        try {
            AstDynamicForm bad = new AstDynamicForm();
            bad.addFieldSpec(new FieldSpec("日期", InputType.DATE).defaultValue("2026/01/15"));
            bad.build();
        } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("2026/01/15"); }
        assert threw : "DATE 坏默认值应 IAE 附值";
        threw = false;
        try {
            AstDynamicForm bad = new AstDynamicForm();
            bad.addFieldSpec(new FieldSpec("勾选", InputType.CHECKBOX).defaultValue("yes"));
            bad.build();
        } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("yes"); }
        assert threw : "CHECKBOX 坏默认值应 IAE 附值";
        threw = false;
        try {
            AstDynamicForm bad = new AstDynamicForm();
            bad.addFieldSpec(new FieldSpec("选项", InputType.SELECT));
            bad.build();
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "SELECT 缺 options 应 IAE";

        // ---- ⑹ clearFieldSpecs（build 前）有效 ----
        AstDynamicForm c = new AstDynamicForm();
        c.addFieldSpec(new FieldSpec("a", InputType.TEXT));
        c.clearFieldSpecs();
        assert c.getSpecCount() == 0 : "clear 后 0 规格";

        // ---- ⑺ 离屏绘制烟雾（触发 AstForm 布局/对比度断言路径）----
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDynamicForm p = new AstDynamicForm();
            p.addFieldSpec(new FieldSpec("姓名", InputType.TEXT).required(true));
            p.addFieldSpec(new FieldSpec("部门", InputType.SELECT).options("甲", "乙"));
            p.build();
            p.setSize(400, 300);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    400, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { p.paint(gg); } finally { gg.dispose(); }
            // 继承尺寸档位下发：SELECT/NUMBER 字段随表单档位（AstForm.setSize 反射路径）
            AstDynamicForm tierForm = new AstDynamicForm();
            tierForm.addFieldSpec(new FieldSpec("数量", InputType.NUMBER));
            tierForm.addFieldSpec(new FieldSpec("类别", InputType.SELECT).options("甲", "乙"));
            tierForm.build();
            tierForm.setSize(SIZE_LARGE);
            AstInputNumber n = (AstInputNumber) tierForm.getField("数量");
            assert n.getPreferredSize().height == 40
                    : "档位下发后 NUMBER 字段高应 40, got " + n.getPreferredSize().height;
            AstSelect s = (AstSelect) tierForm.getField("类别");
            assert s.getPreferredSize().height == 40
                    : "档位下发后 SELECT 字段高应 40, got " + s.getPreferredSize().height;
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstDynamicForm self-check OK");
    }
}
