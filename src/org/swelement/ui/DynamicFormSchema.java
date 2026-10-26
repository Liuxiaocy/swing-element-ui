package org.swelement.ui;

import org.swelement.framework.util.MiniJson;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DynamicForm 的 JSON schema 桥 + LLM 返回校验器（W4-2/N3 · 2026-10-26）——
 * 「对话式建企业表单」的契约层：LLM 按 {@link #SCHEMA_DOC} 规范产出 JSON，
 * 本类校验（错误消息逐字段精确，可直接贴回模型修正）并转译为
 * {@link AstDynamicForm.FieldSpec} 列表渲染表单。
 *
 * <p>JSON 契约（顶层对象，键 {@code fields} 为数组）：</p>
 * <pre>
 * {"fields":[
 *   {"label":"设备编号","type":"TEXT","required":true,"regex":"^CNC-\\d+$"},
 *   {"label":"产线","type":"SELECT","options":["一线","二线"]},
 *   {"label":"点检结果","type":"RADIO","options":["正常","异常"]},
 *   {"label":"备注","type":"TEXTAREA"}
 * ]}
 * </pre>
 * <p>字段键：{@code label}(必填非空)、{@code type}(必填，见 {@link AstDynamicForm.InputType}——
 * 不区分大小写；RADIO 归一为 SELECT 同构)、{@code required}(默认 false)、
 * {@code regex}(可选，非法正则报错)、{@code defaultValue}(可选)、{@code step}(可选，标题)、
 * {@code options}(SELECT/RATE 数值语义可选——RATE 缺省 5)。未知键报错（严格契约，防模型漂移）。</p>
 *
 * <p>用法：</p>
 * <pre>
 * List&lt;String&gt; errs = DynamicFormSchema.validate(json);
 * if (errs.isEmpty()) {
 *     AstDynamicForm f = new AstDynamicForm();
 *     for (AstDynamicForm.FieldSpec s : DynamicFormSchema.fromJson(json)) f.addFieldSpec(s);
 *     f.build();
 * }
 * </pre>
 */
public final class DynamicFormSchema {
    private DynamicFormSchema() {
    }

    /** 给 LLM 的 schema 规范正文（prompt 模板内嵌；docs/framework/llm-form-schema.md 同源）。 */
    public static final String SCHEMA_DOC =
            "输出一个 JSON 对象，形如 {\"fields\":[...]}. 每个字段对象支持以下键：\n"
            + "label: string，必填，字段显示名（非空）；\n"
            + "type: string，必填，取值 TEXT/NUMBER/DATE/SELECT/CHECKBOX/TEXTAREA/SWITCH/RATE/UPLOAD（大写）；\n"
            + "required: boolean，可选，默认 false；\n"
            + "regex: string，可选，TEXT 校验正则（Java 语法）；\n"
            + "defaultValue: string，可选，初始值；\n"
            + "step: string，可选，字段说明标题；\n"
            + "options: string[]，type=SELECT 时建议提供（缺省为空）；type=RATE 可选传数值字符串表示满分。\n"
            + "不得输出任何上述之外的键。只输出 JSON 本体，不要包裹 markdown 代码块或解释文字。";

    /**
     * 校验 JSON（不抛出；错误消息列表可直接回喂 LLM）。
     *
     * @param json JSON 文本
     * @return 错误列表（空 = 合法）
     */
    public static List<String> validate(String json) {
        List<String> errs = new ArrayList<String>();
        Object root;
        try {
            root = MiniJson.parse(json);
        } catch (IllegalArgumentException e) {
            errs.add("JSON 语法错误: " + e.getMessage());
            return errs;
        }
        if (!(root instanceof Map)) {
            errs.add("顶层必须是 JSON 对象 {\"fields\":[...]}");
            return errs;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) root;
        for (String k : m.keySet()) {
            if (!"fields".equals(k)) errs.add("顶层未知键 \"" + k + "\"（仅允许 fields）");
        }
        Object fields = m.get("fields");
        if (!(fields instanceof List)) {
            errs.add("fields 必须是数组");
            return errs;
        }
        int i = 0;
        for (Object o : (List<?>) fields) {
            String at = "fields[" + i + "] ";
            if (!(o instanceof Map)) {
                errs.add(at + "必须是对象");
                i++;
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> f = (Map<String, Object>) o;
            for (String k : f.keySet()) {
                if (!k.equals("label") && !k.equals("type") && !k.equals("required")
                        && !k.equals("regex") && !k.equals("defaultValue") && !k.equals("step")
                        && !k.equals("options")) {
                    errs.add(at + "未知键 \"" + k + "\"");
                }
            }
            Object label = f.get("label");
            if (!(label instanceof String) || ((String) label).trim().isEmpty()) {
                errs.add(at + "label 必填且非空");
            }
            Object type = f.get("type");
            AstDynamicForm.InputType it = null;
            if (!(type instanceof String)) {
                errs.add(at + "type 必填（字符串）");
            } else {
                try {
                    it = parseType((String) type);
                } catch (IllegalArgumentException e) {
                    errs.add(at + e.getMessage());
                }
            }
            Object req = f.get("required");
            if (req != null && !(req instanceof Boolean)) errs.add(at + "required 必须是布尔");
            Object regex = f.get("regex");
            if (regex != null) {
                if (!(regex instanceof String)) errs.add(at + "regex 必须是字符串");
                else {
                    try {
                        java.util.regex.Pattern.compile((String) regex);
                    } catch (java.util.regex.PatternSyntaxException pse) {
                        errs.add(at + "regex 非法: " + pse.getDescription());
                    }
                }
            }
            Object opts = f.get("options");
            if (opts != null && !(opts instanceof List)) errs.add(at + "options 必须是数组");
            else if (opts instanceof List) {
                for (Object ov : (List<?>) opts) {
                    if (!(ov instanceof String)) {
                        errs.add(at + "options 元素必须是字符串");
                        break;
                    }
                }
            }
            i++;
        }
        return errs;
    }

    /**
     * 解析为 FieldSpec 列表（先 {@link #validate} 确认合法；此处残余问题直接 IAE）。
     *
     * @param json 合法 JSON 文本
     * @return FieldSpec 列表（保持 JSON 序）
     * @throws IllegalArgumentException 结构残余不合法
     */
    public static List<AstDynamicForm.FieldSpec> fromJson(String json) {
        List<String> errs = validate(json);
        if (!errs.isEmpty()) throw new IllegalArgumentException(errs.get(0));
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) MiniJson.parse(json);
        List<AstDynamicForm.FieldSpec> out = new ArrayList<AstDynamicForm.FieldSpec>();
        for (Object o : (List<?>) m.get("fields")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> f = (Map<String, Object>) o;
            AstDynamicForm.FieldSpec spec = new AstDynamicForm.FieldSpec(
                    (String) f.get("label"), parseType((String) f.get("type")));
            if (Boolean.TRUE.equals(f.get("required"))) spec.required(true);
            if (f.get("regex") instanceof String) spec.regex((String) f.get("regex"));
            if (f.get("defaultValue") instanceof String) spec.defaultValue((String) f.get("defaultValue"));
            if (f.get("step") instanceof String) spec.step((String) f.get("step"));
            if (f.get("options") instanceof List) {
                List<String> opts = new ArrayList<String>();
                for (Object ov : (List<?>) f.get("options")) opts.add((String) ov);
                spec.options(opts.toArray(new String[0]));
            }
            out.add(spec);
        }
        return out;
    }

    /**
     * FieldSpec 列表序列化为 JSON（导出/往返；MiniJson 写出端）。
     *
     * @param specs 列表
     * @return JSON 文本
     */
    public static String toJson(List<AstDynamicForm.FieldSpec> specs) {
        List<Object> fields = new ArrayList<Object>();
        for (AstDynamicForm.FieldSpec s : specs) {
            Map<String, Object> f = new LinkedHashMap<String, Object>();
            f.put("label", s.getLabel());
            f.put("type", s.getInputType().name());
            if (s.isRequired()) f.put("required", Boolean.TRUE);
            if (s.getRegex() != null) f.put("regex", s.getRegex());
            if (s.getDefaultValue() != null) f.put("defaultValue", s.getDefaultValue());
            if (s.getStep() != null) f.put("step", s.getStep());
            if (!s.getOptions().isEmpty()) f.put("options", s.getOptions());
            fields.add(f);
        }
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("fields", fields);
        return MiniJson.write(root);
    }

    /** type 解析（大小写不敏感；RADIO 归一 SELECT——LLM 常见别名）。 */
    private static AstDynamicForm.InputType parseType(String t) {
        String up = t.trim().toUpperCase(java.util.Locale.ROOT);
        if ("RADIO".equals(up)) up = "SELECT";
        try {
            return AstDynamicForm.InputType.valueOf(up);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("type 非法: \"" + t + "\"（合法: TEXT/NUMBER/DATE/SELECT/CHECKBOX/TEXTAREA/SWITCH/RATE/UPLOAD）");
        }
    }

    /**
     * 自检：合法全集往返 / 逐类错误消息（语法/顶层/未知键/label/type/regex/options/required）/
     * RADIO 别名归一 / validate-fromJson 双径一致。
     */
    public static void selfCheck() {
        String ok = "{\"fields\":[{\"label\":\"设备编号\",\"type\":\"text\",\"required\":true,\"regex\":\"^CNC-\\\\d+$\"},"
                + "{\"label\":\"产线\",\"type\":\"RADIO\",\"options\":[\"一线\",\"二线\"]},"
                + "{\"label\":\"班次\",\"type\":\"SELECT\",\"options\":[\"早\",\"中\",\"晚\"],\"step\":\"选择实际班次\"},"
                + "{\"label\":\"备注\",\"type\":\"TEXTAREA\",\"defaultValue\":\"无\"}]}";
        List<String> errs = validate(ok);
        assert errs.isEmpty() : "合法样例应零错误, got " + errs;
        List<AstDynamicForm.FieldSpec> specs = fromJson(ok);
        assert specs.size() == 4 : "四字段";
        assert specs.get(0).isRequired() && "^CNC-\\d+$".equals(specs.get(0).getRegex())
                : "required/regex 转译";
        assert specs.get(1).getInputType() == AstDynamicForm.InputType.SELECT
                && specs.get(1).getOptions().size() == 2 : "RADIO 别名归一 SELECT + options";
        assert "选择实际班次".equals(specs.get(2).getStep()) : "step 转译";
        assert "无".equals(specs.get(3).getDefaultValue()) : "defaultValue 转译";
        // 往返
        String back = toJson(specs);
        List<AstDynamicForm.FieldSpec> again = fromJson(back);
        assert again.size() == 4 && again.get(0).isRequired() && again.get(1).getOptions().size() == 2
                : "JSON → spec → JSON → spec 往返一致";
        // 逐类错误
        assert !validate("{oops").isEmpty() : "语法错误捕获";
        assert !validate("[1,2]").isEmpty() : "顶层非对象捕获";
        assert !validate("{\"fields\":[],\"extra\":1}").isEmpty() : "顶层未知键捕获";
        assert !validate("{\"fields\":[{\"type\":\"TEXT\"}]}").isEmpty() : "缺 label 捕获";
        assert !validate("{\"fields\":[{\"label\":\"x\",\"type\":\"BOGUS\"}]}").isEmpty() : "非法 type 捕获";
        assert !validate("{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\",\"unknown\":1}]}").isEmpty() : "字段未知键捕获";
        assert !validate("{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\",\"regex\":\"(\"}]}").isEmpty() : "非法 regex 捕获";
        assert !validate("{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\",\"required\":\"yes\"}]}").isEmpty() : "required 非布尔捕获";
        assert !validate("{\"fields\":[{\"label\":\"x\",\"type\":\"SELECT\",\"options\":[1]}]}").isEmpty() : "options 非字符串捕获";
        assert !validate("{\"fields\":\"nope\"}").isEmpty() : "fields 非数组捕获";
        boolean threw = false;
        try { fromJson("{\"fields\":\"nope\"}"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "fromJson 对非法输入抛 IAE";
        System.out.println("DynamicFormSchema self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
