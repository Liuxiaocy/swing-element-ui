package org.swelement.ui;

import org.swelement.core.ElementTheme;
import org.swelement.framework.util.AstMessages;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics2D;
import java.io.File;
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
 *   <li>CHECKBOX → {@link AstCheckbox}（自身实现 FormValueProvider，表单值 "true"/"false"；
 *       历史上曾用私有 ValueCheckbox 包装，组件清偿接口后已删除）；</li>
 *   <li>TEXTAREA → {@link AstTextArea}（多行文本，表单值 = 全文含换行）；</li>
 *   <li>SWITCH → {@link AstSwitch}（表单值 "true"/"false"）；</li>
 *   <li>RATE → {@link AstRate}（默认 5 星不允许半星；表单值数字串 "0".."5"，
 *       setFormValue 越界钳制并按步进对齐）；</li>
 *   <li>UPLOAD → {@link AstUpload}（表单值 = 已入队文件名分号连接；defaultValue
 *       作预置文件名——因 addFiles 须真实文件，预置名仅记录用于表单回显，
 *       见 {@link AstUpload#setFormValue(String)}）。字段下方以<b>错误行同位</b>渲染
 *       队列摘要行「N 个文件 / N 个文件，M 个失败」（failed&gt;0 时 dangerText 色，
 *       AstUpload listener 刷新，空队列不渲染——见 UploadFieldCell）；
 *       {@link #getField(String)} 对 UPLOAD 字段返回 AstUpload 本体（摘要行属装配内部）。</li>
 * </ul>
 * 规格附加：required → {@link AstForm.RequiredRule}（CHECKBOX/SWITCH 为必勾规则，
 * "false" 不通过）；regex → {@link AstForm.RegexRule}（错误文案 = 标签 + " 格式不正确"）；
 * defaultValue → 构建时写入组件初始值（NUMBER 须可解析数值、DATE 须 yyyy-MM-dd、
 * CHECKBOX/SWITCH 须 true/false、RATE 须可解析数值（越界钳制到 [0,5]、步进对齐）、
 * TEXT/TEXTAREA/UPLOAD 任意串，违反即 {@link IllegalArgumentException} 且消息附值）。
 *
 * <p><b>W13-T1 继承面（2026-11-15）</b>：字段规则整体替换 {@link AstForm#setFieldRules(String, ValidationRule[])}
 * 与字段值变更监听 {@link AstForm#addFieldChangeListener(java.util.function.BiConsumer)} 自
 * {@link AstForm} 继承可用——build/rebuild 展开的字段经 addField 自动挂值变更适配器
 * （规格展开件中 TEXT/TEXTAREA/SWITCH/CHECKBOX/RATE 已适配；NUMBER/DATE/SELECT/UPLOAD
 * 暂未适配不触发，适配表与不触发口径见 {@link AstForm#addFieldChangeListener} javadoc）。
 *
 * <p>文案（regex 错误提示等）本轮中文直写（既定 Ruling，i18n 迁移随后续批次）。
 */
public class AstDynamicForm extends AstForm {

    // ==================== 公共类型 ====================

    /** 字段输入类型：TEXT/NUMBER/DATE/SELECT/CHECKBOX/TEXTAREA/SWITCH/RATE/UPLOAD
     *  （展开映射见类注释「展开规则」）。 */
    public enum InputType { TEXT, NUMBER, DATE, SELECT, CHECKBOX, TEXTAREA, SWITCH, RATE, UPLOAD }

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
        /** 分步标记（V2-4）：字段归属的分步标题；null = 无标记（分步模式归首步）。 */
        private String step;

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
         * 设置分步标记（V2-4，批五追加）：声明本字段归属的分步<b>标题</b>——
         * {@code AstFormDialog.setSteps(List<String>)} 启用分步模式时按标题等值匹配归位
         * （标记不在 titles 内由 setSteps 构造期 IAE 拦截）；<b>无标记（默认 null）归首步</b>。
         * 单页模式（未 setSteps）下标记无效果、零行为变化。
         *
         * @param title 步骤标题（非 null、非空；须与 setSteps 某标题等值）
         * @return this（链式）
         * @throws IllegalArgumentException title 为 null 或空串
         */
        public FieldSpec step(String title) {
            if (title == null || title.isEmpty()) throw new IllegalArgumentException("step title must not be null or empty");
            this.step = title;
            return this;
        }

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
        /** 分步标记（未设置为 null = 分步模式归首步；见 {@link #step(String)}）。 */
        public String getStep() { return step; }
    }

    /** CHECKBOX/SWITCH 必勾规则："false"/"" 均不通过（RequiredRule 只挡空串，"false" 会漏过）。 */
    private static final class RequiredCheckedRule implements ValidationRule {
        private final String label;
        RequiredCheckedRule(String label) { this.label = label; }
        /**
         * 必勾校验：勾选框值字符串为 "true" 才通过，否则返回「必须勾选 ××」消息。
         *
         * @param value       复选框当前值（"true"/"false" 字符串语义）
         * @param fieldLabel  字段标签（消息占位用）
         * @return null = 通过；非 null = 失败消息文本
         */
        public String validate(String value, String fieldLabel) {
            return "true".equals(value) ? null : AstMessages.getFmt("dynamicform.rule.must-check", label);
        }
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
     * 构建期展开：按添加顺序把每个规格映射为具体字段组件 + 规则，逐个
     * {@link AstForm#addField}（含 required/regex/type 内建规则）。构建成功后规格冻结
     * （addFieldSpec/clearFieldSpecs/再次 build 均 {@link IllegalArgumentException}）。
     *
     * <p><b>失败可重试</b>：展开分两阶段——阶段一先整体构造全部输入组件与规则
     * （可失败段：SELECT 缺 options、defaultValue 与类型不符在此抛出），全部成功后
     * 阶段二才统一落字段（装配段无现实失败路径：label 已由 FieldSpec 构造器保证非空、
     * 输入组件已由阶段一保证非空）。因此任一规格非法抛 {@link IllegalArgumentException}
     * 时<b>无半构建字段残留</b>，且抛出前已复位为未构建态——调用方可修正规格
     * （{@link #clearFieldSpecs}/{@link #addFieldSpec} 在此之后重新可用）后再次 build。
     * （旧行为：构建开始即置位冻结标志、失败后永久半构建——已废除。）
     *
     * @throws IllegalArgumentException 表单已构建（成功后），或规格不合法（消息附标签与值）
     */
    public void build() {
        if (built) throw new IllegalArgumentException("build() must be called once");
        built = true;
        try {
            // 阶段一：逐规格构造输入组件与规则（可失败段——此阶段结束前不向表单落入任何字段）
            int n = specs.size();
            JComponent[] inputs = new JComponent[n];
            ValidationRule[][] rulesAll = new ValidationRule[n][];
            for (int i = 0; i < n; i++) {
                FieldSpec spec = specs.get(i);
                List<ValidationRule> rules = new ArrayList<ValidationRule>();
                if (spec.required) {
                    rules.add(spec.inputType == InputType.CHECKBOX || spec.inputType == InputType.SWITCH
                            ? new RequiredCheckedRule(spec.label) : new RequiredRule());
                }
                if (spec.regex != null) rules.add(new RegexRule(spec.regex,
                        AstMessages.getFmt("dynamicform.rule.invalid-format", spec.label)));
                if (spec.inputType == InputType.NUMBER) rules.add(new TypeRule(TypeRule.Kind.NUMBER));
                if (spec.inputType == InputType.DATE) rules.add(new TypeRule(TypeRule.Kind.DATE));
                rulesAll[i] = rules.toArray(new ValidationRule[0]);
                inputs[i] = createInput(spec);
            }
            // 阶段二：装配（按规格顺序落字段；addField 的 null 守卫输入已被上游排除）
            for (int i = 0; i < n; i++) {
                addField(specs.get(i).label, inputs[i], rulesAll[i]);
            }
        } catch (RuntimeException e) {
            built = false;   // 失败复位：回到可再 build 状态（无字段落入或全量未启动）
            throw e;
        }
    }

    /**
     * 获取指定标签的字段输入组件（首个同名规格；业务侧读取/写入字段值入口）。
     * 依赖「构建顺序即字段区添加顺序」约定（AstGrid 行优先与规格列表同序）。
     * <p>UPLOAD 字段解包：该类型装配了摘要行单元格（UploadFieldCell），本方法返回
     * 其内的 {@link AstUpload} 本体——业务侧增删文件/挂 handler/AstFormDialog 回填
     * 取值的既有入口不变，摘要行属装配内部不透出。
     *
     * @param label 字段标签
     * @return 输入组件；无该标签字段返回 null
     */
    public JComponent getField(String label) {
        int idx = -1;
        for (int i = 0; i < specs.size(); i++) {
            if (specs.get(i).label.equals(label)) { idx = i; break; }
        }
        JComponent c = idx < 0 ? null : fieldAt(idx);
        return c instanceof UploadFieldCell ? ((UploadFieldCell) c).upload : c;
    }

    // ==================== 运行时规格增删与重建（W9 批次 C） ====================

    /**
     * 运行时移除字段规格（W9 批次 C）：从规格列表摘除 label 命中的规格（重名取
     * <b>先登记者</b>，getField/indexOfSpec 同口径），<b>不自动重建</b>——已构建表单的
     * 字段行/校验面在 {@link #rebuild()} 前保持原样（规格与字段区的短暂不一致是调用方
     * 显式重建前的过渡态，{@link #getField(String)} 即时按剩余规格定位）。
     * <p>build 前后均可用（build 前与 addFieldSpec/clearFieldSpecs 同属规格编辑窗口；
     * build 后两者仍 IAE，运行时增删规格的唯一通道即本口）。未命中（含 null）no-op
     * 不抛——{@code AstForm.removeField} 同宽容先例。
     * <p>批量取值回填 {@code getValues()}/{@code setValues(Map)} 自 {@link AstForm}
     * 继承（同签名同 Map 口径，按 label 经内部字段值通道——规格展开的全部输入件均实现
     * FormValueProvider，含 UPLOAD 经摘要单元格委托）。
     *
     * @param label 字段标签（未命中 no-op）
     */
    public void removeFieldSpec(String label) {
        int idx = indexOfSpec(label);
        if (idx >= 0) specs.remove(idx);
    }

    /**
     * 显式解锁重建（W9 批次 C）：清空全部已展开字段（走 {@code AstForm.clearFields()}
     * 同一内部路径——字段行/错误态同步清除）后复用既有 {@link #build()} 路径按<b>当前
     * 剩余规格</b>原样重建。既有 build 锁定语义零变化——addFieldSpec/clearFieldSpecs/
     * 重复 build 在构建后仍 {@link IllegalArgumentException}，运行时增删规格的唯一通道
     * 即 {@link #removeFieldSpec(String)} + 本口。
     * <p>重建语义：从规格原样重展开——运行时改动过的字段值/可见性/错误态不保留（新
     * 组件实例按 defaultValue 预置，step 分步标记随规格保留）。重建中任一剩余规格非法
     * 抛 {@link IllegalArgumentException} 时表单停在「空字段+未构建」态（与 build 失败
     * 可重试同语义：修正规格后可再 build）。
     *
     * @throws IllegalArgumentException 表单未构建（rebuild 的对象是已展开字段面）
     */
    public void rebuild() {
        if (!built) throw new IllegalArgumentException("rebuild() requires a built form");
        clearFields();
        built = false;   // 清规格锁（build 自带一次性守卫与失败复位）
        build();
    }

    // ==================== 字段子集校验与字段行显隐（V2-4 分步表单通道） ====================

    /**
     * 校验字段子集（V2-4，批五追加；分步表单「下一步=当前步字段校验」的通道，
     * 消费方 {@code org.swelement.composite.AstFormDialog} 跨包故为 public）：
     * <b>判定只看 {@code labels} 子集</b>——子集内全部字段通过即 true，子集外字段失败
     * 不影响判定。
     *
     * <p><b>实现机制申报（读源裁定）</b>：AstForm 校验族按全量表单闭合（{@code FormField}
     * 行组件与 {@code validateField} 均为 AstForm 私有，无字段子集公开通道），本方法复用
     * 继承的 {@link #validateForm()} 全量机制执行——错误行呈现（展开/抖动/dangerText）与
     * touched 语义均由既有机制白得；<b>子集外字段的连带错误行也会被点亮</b>（对分步消费方
     * 不可见——非当前步字段行已隐藏），分步推进路径在判定通过后经 {@link #clearAllErrors()}
     * 净场（见 AstFormDialog「下一步」路径），单页业务侧如需精准子集错误面请自行清理。</p>
     *
     * @param labels 字段标签集合（非 null；元素须为已登记标签——未知标签构造期 IAE 拦截；
     *               空集合恒过〔无字段须校验〕）
     * @return true = 子集内全部字段校验通过
     * @throws IllegalArgumentException labels 为 null，或含未知字段标签
     */
    public boolean validateFields(java.util.Collection<String> labels) {
        if (labels == null) throw new IllegalArgumentException("labels must not be null");
        for (String label : labels) {
            if (indexOfSpec(label) < 0) {
                throw new IllegalArgumentException("unknown field label: " + label);
            }
        }
        validateForm();                       // 全量机制执行（错误行/touched 由既有机制呈现）
        Map<String, String> errs = getErrors();
        for (String label : labels) {
            if (errs.containsKey(label)) return false;
        }
        return true;
    }

    /**
     * 设置字段行可见性（V2-4 分步表单分组显隐通道）：隐藏/显示「标签 + 输入组件 +
     * 错误行」的整字段行（经 {@link #fieldAt} 定位行内单元格后上行到 FormField 行，
     * UPLOAD 字段的摘要行随行隐藏——{@code getField} 解包路径不受影响）。
     * 分步消费方（AstFormDialog）按步整体应用；不影响校验（隐藏字段仍参与
     * {@link #validateForm()}/{@link #validateFields}——全量机制不看可见性）。
     *
     * @param label   字段标签（非 null；须为已登记标签）
     * @param visible true 显示 / false 隐藏
     * @throws IllegalArgumentException label 为 null 或未知标签
     */
    public void setFieldVisible(String label, boolean visible) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        int idx = indexOfSpec(label);
        if (idx < 0) throw new IllegalArgumentException("unknown field label: " + label);
        JComponent cell = fieldAt(idx);       // 未构建时无行可隐（build 后由调用方重应用）
        if (cell == null) return;
        java.awt.Container row = cell.getParent();
        if (row != null) row.setVisible(visible);
        revalidate();
        repaint();
    }

    /** 按标签定位规格序（首个同名匹配；与 getField 同口径）。 */
    private int indexOfSpec(String label) {
        for (int i = 0; i < specs.size(); i++) {
            if (specs.get(i).label.equals(label)) return i;
        }
        return -1;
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
                AstCheckbox in = new AstCheckbox(spec.label);
                if (spec.defaultValue != null) {
                    if (!"true".equals(spec.defaultValue) && !"false".equals(spec.defaultValue)) {
                        throw new IllegalArgumentException(
                                "CHECKBOX defaultValue must be true/false: " + spec.defaultValue);
                    }
                    in.setFormValue(spec.defaultValue);
                }
                return in;
            }
            case SWITCH: {
                AstSwitch in = new AstSwitch();
                if (spec.defaultValue != null) {
                    if (!"true".equals(spec.defaultValue) && !"false".equals(spec.defaultValue)) {
                        throw new IllegalArgumentException(
                                "SWITCH defaultValue must be true/false: " + spec.defaultValue);
                    }
                    in.setFormValue(spec.defaultValue);
                }
                return in;
            }
            case TEXTAREA: {
                AstTextArea in = new AstTextArea("", 3, 20);
                if (spec.defaultValue != null) in.setText(spec.defaultValue);
                return in;
            }
            case RATE: {
                AstRate in = new AstRate();
                if (spec.defaultValue != null) {
                    try {
                        Float.parseFloat(spec.defaultValue.trim());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "RATE defaultValue must be numeric: " + spec.defaultValue);
                    }
                    in.setFormValue(spec.defaultValue);   // 越界钳制 + 步进对齐见 AstRate#setFormValue
                }
                return in;
            }
            case UPLOAD: {
                AstUpload in = new AstUpload();
                if (spec.defaultValue != null) in.setFormValue(spec.defaultValue);   // 预置文件名（分号串）
                return new UploadFieldCell(in);   // 摘要行单元格（错误行同位；getField 解包返回本体）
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

    // ==================== UPLOAD 字段摘要行（错误行同位的轻量队列反馈） ====================

    /**
     * UPLOAD 字段单元格（装配内部件）：CENTER = {@link AstUpload} 本体，SOUTH = 队列
     * 摘要行（错误行同位——与 FormField 错误行同样的字段下方槽位；间距取 xs 同距）。
     * 摘要行随 AstUpload {@link AstUpload.Listener}（登记/状态转移/进度/移除——同一
     * 监听实例经 addListener + addRemoveListener 双口注册）刷新
     * 「N 个文件」/「N 个文件，M 个失败」（M&gt;0 时 dangerText 色）；空队列不渲染
     * （不占位）。文案经 i18n 键 {@code form.field.upload-summary} / {@code form.field.upload-failed}。
     * <p>实现 {@link FormValueProvider} 全量委托 AstUpload——AstForm 的取值/校验/
     * reset/初值口径与裸 AstUpload 字段逐位一致；{@link #getField(String)} 对 UPLOAD
     * 字段解包返回 AstUpload 本体。
     * <p><b>刷新触发边界</b>（AstUpload Listener 契约，W13-T4 推翻「移除不触发」、
     * W13-T6 修复轮对齐双注册口事实）：本单元格以<b>同一监听实例双口注册</b>——
     * {@code addListener} 收 {@code onChanged}（登记/状态转移/进度；主列表只广播
     * onChanged），{@code addRemoveListener} 收 {@code onRemoved}（条目移除——行内 ×
     * 与程序 {@link AstUpload#remove(Item)} 双路同源，{@code fireRemoved} 只广播
     * removeListeners 注册口），摘要行两路即时跟随；{@code clearFinished}/
     * {@code setFormValue} 依旧不通知（列表成员整批变化/值级复位）——摘要行滞后至
     * 下一次监听触发；表单值与队列摘要 API（getFileCount/getFailedCount/
     * getFileNames）为拉取口径，恒即时正确。
     */
    private final class UploadFieldCell extends JPanel implements FormValueProvider {
        /** 上传组件本体（字段的实际输入组件）。 */
        final AstUpload upload;
        /** 队列摘要行标签（空队列不可见——不占位）。 */
        final JLabel summaryLabel;
        /**
         * 队列监听（字段行强持有——{@code removeListeners} 为弱引用表，匿名实例无外部
         * 强引用会被 GC 后静默出表，A5 纪律）。同一实例<b>双口注册</b>：
         * {@link AstUpload#addListener}（onChanged：登记/状态转移/进度——主列表只广播
         * onChanged）+ {@link AstUpload#addRemoveListener}（onRemoved：条目移除——
         * {@code fireRemoved} 只广播 removeListeners 注册口，W13-T6 修复轮对照
         * AstUpload.Listener javadoc「需要移除通知请覆写并经 addRemoveListener 注册」）。
         */
        final AstUpload.Listener queueListener = new AstUpload.Listener() {
            public void onChanged(AstUpload.Item item) { syncSummary(); }
            public void onRemoved(AstUpload.Item item) { syncSummary(); }
        };

        UploadFieldCell(AstUpload upload) {
            super(new BorderLayout(0, theme().getSpaceXs()));   // 摘要行-上传框间距 = xs（错误行同位同距）
            setOpaque(false);
            this.upload = upload;
            summaryLabel = new JLabel();
            summaryLabel.setFont(theme().getFontSmall());
            summaryLabel.setVisible(false);   // 空队列不渲染（不占位）
            add(upload, BorderLayout.CENTER);
            add(summaryLabel, BorderLayout.SOUTH);
            upload.addListener(queueListener);          // onChanged 路（主列表强表）
            upload.addRemoveListener(queueListener);    // onRemoved 路（W13-T4 弱表——字段强持）
            syncSummary();   // defaultValue 预置名不产生队列条目 → 初态不渲染；真实入队由监听刷新
        }

        /** 摘要常态墨：textSecondary 派生 AA 4.5（AstUpload caption 同口径）。 */
        private Color summaryInk() {
            return ElementTheme.ensureContrast(theme().getTextSecondary(), theme().getFillBlank(), 4.5f);
        }

        /** 按队列摘要刷新标签：N 个文件 / N 个文件，M 个失败（M&gt;0 dangerText）。 */
        private void syncSummary() {
            int n = upload.getFileCount();
            if (n == 0) {
                if (summaryLabel.isVisible()) {
                    summaryLabel.setVisible(false);
                    revalidate();
                }
                return;
            }
            int failed = upload.getFailedCount();
            summaryLabel.setText(failed > 0
                    ? AstMessages.getFmt("form.field.upload-failed", String.valueOf(n), String.valueOf(failed))
                    : AstMessages.getFmt("form.field.upload-summary", String.valueOf(n)));
            summaryLabel.setForeground(failed > 0 ? theme().getDangerText() : summaryInk());
            if (!summaryLabel.isVisible()) {
                summaryLabel.setVisible(true);
                revalidate();
            }
            repaint();
        }

        @Override public String getFormValue() { return upload.getFormValue(); }

        @Override public void setFormValue(String value) {
            upload.setFormValue(value);
            syncSummary();   // setFormValue 不触发 Listener（AstUpload 契约）——单元格侧自刷（表单 reset 路径）
        }
    }

    // ==================== 自检 ====================

    /** ⑸d 自检辅助：创建清理挂号的临时文件（按后缀区分 handler 行为分支）。 */
    private static File tmp(String suffix) {
        try {
            File f = File.createTempFile("astform-selfcheck-", suffix);
            f.deleteOnExit();
            return f;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** ⑸d 探针：定位 UPLOAD 字段单元格的队列摘要行标签（错误行同位的 SOUTH 槽）。
     *  非该字段形态（裸输入组件/无 SOUTH 标签）返回 null——摘要行未装配即红。 */
    private static JLabel summaryProbe(AstDynamicForm form, String label) {
        int idx = -1;
        for (int i = 0; i < form.specs.size(); i++) {
            if (form.specs.get(i).label.equals(label)) { idx = i; break; }
        }
        if (idx < 0) return null;
        JComponent cell = form.fieldAt(idx);
        if (!(cell instanceof java.awt.Container)) return null;
        java.awt.Container c = (java.awt.Container) cell;
        if (!(c.getLayout() instanceof BorderLayout)) return null;
        java.awt.Component south = ((BorderLayout) c.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
        return south instanceof JLabel ? (JLabel) south : null;
    }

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
        AstCheckbox agree = (AstCheckbox) f.getField("同意协议");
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

        // ---- ⑸b 五类型扩展值往返（TEXTAREA/SWITCH/RATE/UPLOAD + CHECKBOX 真组件）----
        final AstDynamicForm fx = new AstDynamicForm();
        fx.addFieldSpec(new FieldSpec("备注", InputType.TEXTAREA).required(true).defaultValue("首行\n第二行"));
        fx.addFieldSpec(new FieldSpec("启用", InputType.SWITCH).required(true).defaultValue("false"));
        fx.addFieldSpec(new FieldSpec("评分", InputType.RATE).defaultValue("3"));
        fx.addFieldSpec(new FieldSpec("附件", InputType.UPLOAD).defaultValue("a.pdf;b.csv"));
        fx.addFieldSpec(new FieldSpec("已读", InputType.CHECKBOX).defaultValue("true"));
        fx.build();
        // TEXTAREA：多行含换行往返
        AstTextArea memo = (AstTextArea) fx.getField("备注");
        assert memo != null && "首行\n第二行".equals(memo.getFormValue())
                : "TEXTAREA 默认值多行往返, got '" + (memo == null ? "null" : memo.getFormValue()) + "'";
        memo.setText("a\nb\nc");
        assert "a\nb\nc".equals(memo.getFormValue()) : "TEXTAREA 换行往返";
        // SWITCH：必开规则（"false" 不通过）+ "true" 串往返
        AstSwitch en = (AstSwitch) fx.getField("启用");
        assert en != null && "false".equals(en.getFormValue()) : "SWITCH 默认 false";
        assert !fx.validateForm() : "必填 SWITCH=false 应失败";
        assert fx.getErrors().containsKey("启用") : "SWITCH 必开应报错";
        en.setFormValue("true");
        assert en.isSelected() && "true".equals(en.getFormValue()) : "SWITCH setFormValue(true)";
        // RATE：数字串默认 + 越界钳制
        AstRate score = (AstRate) fx.getField("评分");
        assert score != null && "3".equals(score.getFormValue()) : "RATE 默认 3";
        score.setFormValue("9");
        assert "5".equals(score.getFormValue()) : "RATE 越界 clamp 到 max, got " + score.getFormValue();
        // UPLOAD：分号串预置（队列空、值回显）
        AstUpload att = (AstUpload) fx.getField("附件");
        assert att != null && att.getItems().isEmpty() : "UPLOAD defaultValue 不入队";
        assert "a.pdf;b.csv".equals(att.getFormValue()) : "UPLOAD 预置文件名回显";
        // CHECKBOX：真组件（AstCheckbox）值口径不变
        AstCheckbox read = (AstCheckbox) fx.getField("已读");
        assert read != null && read.isSelected() && "true".equals(read.getFormValue())
                : "CHECKBOX 真组件 true";
        assert fx.validateForm() : "补值后应通过, errs=" + fx.getErrors();

        // ---- ⑸d UPLOAD 字段队列摘要行（错误行同位：出现/刷新/failed 变色 + AA 双主题）----
        final Throwable[] errD = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDynamicForm fs = new AstDynamicForm();
            fs.addFieldSpec(new FieldSpec("上传", InputType.UPLOAD));
            fs.build();
            // getField 解包：UPLOAD 字段返回 AstUpload 本体（AstFormDialog 回填/取值、业务增删入口不变）
            AstUpload att = (AstUpload) fs.getField("上传");
            assert att != null : "⑸d getField(UPLOAD) 应返回 AstUpload 本体";
            JLabel sum = summaryProbe(fs, "上传");
            assert sum != null : "⑸d UPLOAD 字段应装配队列摘要行（错误行同位）";
            assert !sum.isVisible() : "⑸d 空队列不渲染摘要行";
            // 入队 1（成功）→「1 个文件」常态色（textSecondary 派生 AA）
            att.setUploadHandler(new AstUpload.UploadHandler() {
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    if (item.getName().endsWith(".bad")) cb.failure("x"); else cb.success();
                }
            });
            att.addFiles(tmp("sum-a.pdf"));
            assert sum.isVisible() : "⑸d 入队后摘要行出现";
            assert AstMessages.getFmt("form.field.upload-summary", "1").equals(sum.getText())
                    : "⑸d 摘要文案「1 个文件」, got '" + sum.getText() + "'";
            Color inkNormal = ElementTheme.ensureContrast(
                    fs.theme().getTextSecondary(), fs.theme().getFillBlank(), 4.5f);
            assert sum.getForeground().equals(inkNormal)
                    : "⑸d 常态摘要墨 = textSecondary 派生 AA, got " + sum.getForeground();
            // 再入队 1（失败）→「2 个文件，1 个失败」dangerText
            att.addFiles(tmp("sum-b.bad"));
            assert AstMessages.getFmt("form.field.upload-failed", "2", "1").equals(sum.getText())
                    : "⑸d failed>0 文案切换, got '" + sum.getText() + "'";
            assert fs.theme().getDangerText().equals(sum.getForeground())
                    : "⑅d failed>0 摘要墨 = dangerText, got " + sum.getForeground();
            // 离屏渲染烟雾（摘要行可见态整表绘制不炸）
            fs.setSize(460, 400);
            java.awt.image.BufferedImage imgD = new java.awt.image.BufferedImage(
                    460, 400, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gd = imgD.createGraphics();
            try { fs.paint(gd); } finally { gd.dispose(); }
            // W13-T6 修复轮钉：程序 remove 经 onRemoved 即时刷新摘要（同一实例双口注册：
            // onChanged 走 addListener 主列表、onRemoved 走 addRemoveListener 注册口——
            // fireRemoved 只广播 removeListeners，仅 addListener 注册时覆写 onRemoved 为死代码）
            att.remove(att.getItems().get(0));   // 移除 1 条（sum-a SUCCESS）→「1 个文件，1 个失败」
            assert AstMessages.getFmt("form.field.upload-failed", "1", "1").equals(sum.getText())
                    : "⑸d-remove 摘要应经 onRemoved 即时刷新, got '" + sum.getText() + "'";
            att.remove(att.getItems().get(0));   // 清空 → 摘要隐藏（onRemoved 同步）
            assert att.getItems().isEmpty() && !sum.isVisible()
                    : "⑸d-remove 清空后摘要行应隐藏（onRemoved 同步）";
            // 表单 reset 路径：值级复位（setFormValue 经单元格委托，不触发 Listener）→ 队列清空 → 摘要隐藏
            fs.reset();
            assert att.getItems().isEmpty() : "⑸d 前置：reset 清空队列";
            assert !sum.isVisible() : "⑅d 表单 reset 后摘要行应隐藏（单元格自刷）";
            // 对比度 AA：常态/失败两态墨色对 fillBlank ≥4.5（light/dark 双主题构造）
            String savedD = fs.theme().getName();
            try {
                for (final String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    AstDynamicForm fn = new AstDynamicForm();
                    fn.addFieldSpec(new FieldSpec("附件" + tn, InputType.UPLOAD));
                    fn.build();
                    AstUpload au = (AstUpload) fn.getField("附件" + tn);
                    au.setUploadHandler(new AstUpload.UploadHandler() {
                        public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                            if (item.getName().endsWith(".bad")) cb.failure("x"); else cb.success();
                        }
                    });
                    au.addFiles(tmp("sum-ok.pdf"));
                    JLabel sn = summaryProbe(fn, "附件" + tn);
                    assert sn != null && sn.isVisible() : tn + " 常态摘要行在位";
                    ElementTheme.assertContrast(sn.getForeground(), fn.theme().getFillBlank(),
                            tn + " UPLOAD 摘要常态墨");
                    au.addFiles(tmp("sum-no.bad"));
                    ElementTheme.assertContrast(sn.getForeground(), fn.theme().getFillBlank(),
                            tn + " UPLOAD 摘要失败墨");
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedD);
            }
        }}); } catch (Throwable t) { errD[0] = t; }
        if (errD[0] != null) throw new RuntimeException(errD[0]);

        // ---- ⑸c build 可重试：失败复位到可再 build，无半构建字段残留 ----
        AstDynamicForm rb = new AstDynamicForm();
        rb.addFieldSpec(new FieldSpec("好", InputType.TEXT));
        rb.addFieldSpec(new FieldSpec("坏", InputType.SWITCH).defaultValue("yes"));
        threw = false;
        try { rb.build(); } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("yes"); }
        assert threw : "SWITCH 坏默认值应 IAE 附值";
        assert !rb.isBuilt() : "build 失败后应复位为可再 build（旧：永久冻结）";
        rb.clearFieldSpecs();   // 复位后规格可再改
        rb.addFieldSpec(new FieldSpec("好", InputType.TEXT).defaultValue("v"));
        rb.addFieldSpec(new FieldSpec("坏", InputType.RATE).defaultValue("x"));
        threw = false;
        try { rb.build(); } catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("x"); }
        assert threw : "RATE 坏默认值应 IAE 附值";
        assert !rb.isBuilt() : "二次失败同样复位";
        rb.clearFieldSpecs();
        rb.addFieldSpec(new FieldSpec("唯一", InputType.TEXT));
        rb.build();
        assert rb.isBuilt() : "修复规格后二次 build 应成功";
        assert rb.getField("唯一") != null && rb.getField("好") == null
                : "失败尝试的字段不得残留（无半构建）";
        assert rb.validateForm() : "重建后可正常校验";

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

        // ---- ⑻ V2-4：FieldSpec.step 标记 + validateFields 子集校验 + setFieldVisible 字段行显隐 ----
        // step 标记：默认 null（归首步）；null/空串 IAE；链式往返
        threw = false;
        try { new FieldSpec("x", InputType.TEXT).step(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "step(null) 应 IAE"; threw = false;
        try { new FieldSpec("x", InputType.TEXT).step(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "step(空串) 应 IAE";
        assert new FieldSpec("x", InputType.TEXT).getStep() == null
                : "默认 step 应为 null（无标记归首步）";
        assert "基本".equals(new FieldSpec("x", InputType.TEXT).step("基本").getStep())
                : "step 标记应链式往返";

        // validateFields 子集校验：判定只看子集，全量机制执行（错误行由既有机制呈现）
        AstDynamicForm vf = new AstDynamicForm();
        vf.addFieldSpec(new FieldSpec("甲", InputType.TEXT).required(true));
        vf.addFieldSpec(new FieldSpec("乙", InputType.TEXT));
        vf.build();
        threw = false;
        try { vf.validateFields(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "validateFields(null) 应 IAE"; threw = false;
        try { vf.validateFields(java.util.Collections.singleton("不存在")); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "validateFields(未知标签) 应 IAE";
        assert vf.validateFields(new ArrayList<String>()) : "空集合应恒过（无字段须校验）";
        ((AstInput) vf.getField("乙")).setText("值");
        assert !vf.validateFields(java.util.Collections.singleton("甲"))
                : "子集内字段失败应 false";
        assert vf.validateFields(java.util.Collections.singleton("乙"))
                : "子集外字段失败不得影响子集判定";
        assert vf.getErrors().containsKey("甲")
                : "全量机制应已执行（连带错误行由既有机制呈现，调用方按场景清理）";
        ((AstInput) vf.getField("甲")).setText("a");
        assert vf.validateFields(java.util.Arrays.asList("甲", "乙"))
                : "子集全通过应 true";
        assert vf.validateForm() : "与全量通道一致（全通过）";

        // setFieldVisible 字段行显隐（分步表单分组显隐通道；隐藏整行=标签+输入+错误行）
        AstDynamicForm hf = new AstDynamicForm();
        hf.addFieldSpec(new FieldSpec("丙", InputType.TEXT));
        hf.addFieldSpec(new FieldSpec("附件", InputType.UPLOAD));
        hf.build();
        assert hf.getField("丙").getParent().isVisible() : "默认字段行可见";
        hf.setFieldVisible("丙", false);
        assert !hf.getField("丙").getParent().isVisible() : "setFieldVisible(false) 应隐藏字段行";
        hf.setFieldVisible("丙", true);
        assert hf.getField("丙").getParent().isVisible() : "恢复可见";
        hf.setFieldVisible("附件", false);
        assert !hf.getField("附件").getParent().getParent().isVisible()
                : "UPLOAD 字段行应隐藏（getField 解包两层到字段行）";
        threw = false;
        try { hf.setFieldVisible(null, true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setFieldVisible(null) 应 IAE"; threw = false;
        try { hf.setFieldVisible("不存在", true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setFieldVisible(未知标签) 应 IAE";

        // ---- ⑼ W9 批次 C 两口：getValues/setValues（继承同 Map 口径）+ removeFieldSpec·rebuild ----
        AstDynamicForm w9d = new AstDynamicForm();
        w9d.addFieldSpec(new FieldSpec("姓名", InputType.TEXT).required(true).defaultValue("张三"));
        w9d.addFieldSpec(new FieldSpec("年龄", InputType.NUMBER).defaultValue("30"));
        w9d.addFieldSpec(new FieldSpec("启用", InputType.SWITCH).defaultValue("false"));
        w9d.build();
        // getValues：按 label 聚合内部字段值（AstForm 同 Map 口径；规格字段全为 provider 件）
        Map<String, String> dv0 = w9d.getValues();
        assert dv0.size() == 3 : "getValues 应含全部规格字段, got " + dv0;
        assert "张三".equals(dv0.get("姓名")) && "30".equals(dv0.get("年龄"))
                && "false".equals(dv0.get("启用")) : "getValues 默认值应落位, got " + dv0;
        // setValues 回填 + 未命中忽略
        Map<String, String> dm = new java.util.LinkedHashMap<String, String>();
        dm.put("姓名", "李四");
        dm.put("年龄", "31");
        dm.put("启用", "true");
        dm.put("不存在", "忽略");
        w9d.setValues(dm);
        assert "李四".equals(w9d.getValues().get("姓名")) : "setValues 回填 TEXT, got " + w9d.getValues().get("姓名");
        assert "31".equals(w9d.getValues().get("年龄")) : "setValues 回填 NUMBER, got " + w9d.getValues().get("年龄");
        assert "true".equals(w9d.getValues().get("启用")) : "setValues 回填 SWITCH, got " + w9d.getValues().get("启用");
        // removeFieldSpec + rebuild：规格摘除 → 显式重建 → 字段行消失/校验面收窄/值复位 defaultValue
        w9d.removeFieldSpec("年龄");
        assert w9d.getSpecCount() == 2 : "removeFieldSpec 后规格数应为 2, got " + w9d.getSpecCount();
        w9d.rebuild();
        assert w9d.isBuilt() : "rebuild 后应保持已构建";
        assert w9d.getField("年龄") == null : "rebuild 后移除规格的字段应消失";
        assert w9d.getField("姓名") != null && w9d.getField("启用") != null : "保留规格字段应重建";
        assert w9d.getValues().size() == 2 && "张三".equals(w9d.getValues().get("姓名"))
                : "rebuild 从规格原样重建（运行时值复位 defaultValue）, got " + w9d.getValues();
        // 摘除字段不再参与校验
        ((AstInput) w9d.getField("姓名")).setText("");
        assert !w9d.validateForm() : "姓名清空应失败";
        assert w9d.getErrors().size() == 1 && w9d.getErrors().containsKey("姓名")
                : "只有姓名应报错（年龄已摘除）, got " + w9d.getErrors();
        // 未命中 no-op（含 null）
        w9d.removeFieldSpec("不存在");
        w9d.removeFieldSpec(null);
        assert w9d.getSpecCount() == 2 : "未命中（含 null）removeFieldSpec 应 no-op";
        // 未构建 rebuild IAE + 构建前 removeFieldSpec 可用（规格编辑窗口同 addFieldSpec）
        AstDynamicForm w9u = new AstDynamicForm();
        boolean w9Threw = false;
        try { w9u.rebuild(); } catch (IllegalArgumentException e) { w9Threw = true; }
        assert w9Threw : "未构建 rebuild 应 IAE";
        w9u.addFieldSpec(new FieldSpec("甲", InputType.TEXT));
        w9u.removeFieldSpec("甲");
        assert w9u.getSpecCount() == 0 : "构建前 removeFieldSpec 应可用";
        w9u.build();
        assert w9u.isBuilt() : "空规格 build 应成功";
        // 过渡态钉：removeFieldSpec 不自动重建——rebuild 前既有字段仍在校验面（调用方显式重建）
        AstDynamicForm w9t = new AstDynamicForm();
        w9t.addFieldSpec(new FieldSpec("甲", InputType.TEXT).required(true));
        w9t.addFieldSpec(new FieldSpec("乙", InputType.TEXT).required(true));
        w9t.build();
        w9t.removeFieldSpec("乙");
        assert w9t.getSpecCount() == 1 : "规格已摘";
        assert !w9t.validateForm() && w9t.getErrors().containsKey("乙")
                : "rebuild 前既有字段仍参与校验（过渡态——显式重建语义）";
        w9t.rebuild();
        assert !w9t.validateForm() : "甲仍空应失败";
        assert w9t.getErrors().size() == 1 && w9t.getErrors().containsKey("甲")
                : "rebuild 后乙应退出校验面, got " + w9t.getErrors();

        // ---- ⑽ W13-T1 继承钉（2026-11-15）：addFieldChangeListener / setFieldRules 自
        //      AstForm 继承可用——build 展开的字段经 addField 自动挂适配器（TEXT/SWITCH 钉）----
        AstDynamicForm w13 = new AstDynamicForm();
        w13.addFieldSpec(new FieldSpec("姓名", InputType.TEXT).required(true).defaultValue("张三"));
        w13.addFieldSpec(new FieldSpec("启用", InputType.SWITCH).defaultValue("false"));
        w13.build();
        final java.util.List<String> dgot = new ArrayList<String>();
        final java.util.function.BiConsumer<String, String> dprobe =
                new java.util.function.BiConsumer<String, String>() {
                    public void accept(String label, String value) { dgot.add(label + "=" + value); }
                };
        w13.addFieldChangeListener(dprobe);   // 弱引用表：先存强引用再注册
        ((AstInput) w13.getField("姓名")).setText("李四");
        ((AstSwitch) w13.getField("启用")).setFormValue("true");
        assert dgot.contains("姓名=李四") && dgot.contains("启用=true")
                : "DynamicForm 继承监听应触发（build 展开的 provider 件）, got " + dgot;
        // setFieldRules 继承：整体替换 TEXT 字段规则（Required → MinLength(10)）
        w13.setFieldRules("姓名", new MinLengthRule(10));
        ((AstInput) w13.getField("姓名")).setText("ab");
        assert !w13.validateForm() : "替换后应按 MinLength(10) 判定";
        assert AstMessages.getFmt("form.validation.minlength", "姓名", 10)
                .equals(w13.getErrors().get("姓名"))
                : "错误文案应按替换后规则, got " + w13.getErrors().get("姓名");
        ((AstInput) w13.getField("姓名")).setText("a-long-name-here");
        assert w13.validateForm() && w13.getErrors().isEmpty() : "满足替换规则后应通过";

        System.out.println("AstDynamicForm self-check OK");
    }
}
