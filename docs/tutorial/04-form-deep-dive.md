# 第 4 章：表单族实战

> ⏱ 30 分钟 · 先修：第 3 章

## 这章你将学到

- AstForm 校验规则（同步 + 异步 + 跨字段）
- DynamicForm JSON Schema 动态表单
- LLM 一句话生成企业表单

---

## 4.1 AstForm 基础

```java
AstForm form = new AstForm();
form.addField("设备编号", new AstInput("WO-2609-021"),
        new AstForm.RequiredRule(),
        new AstForm.RegexRule("WO-\\d{4}-\\d{3}", "格式：WO-XXXX-XXX"));
form.addField("产线", new AstSelect<>());
```

## 4.2 异步校验

```java
form.addField("设备编号", new AstInput("WO-2609-021"), new AstForm.AsyncRule(
        new AstForm.AsyncRule.Checker() {
            public String check(String value, String fieldLabel) {
                // 后台线程——查数据库 / 调 API
                return dao.exists(value) ? "编号已存在" : null;   // null = 校验通过
            }
        }));
form.validateFormAsync(result -> {
    if (result) submit();
});
```

## 4.3 DynamicForm JSON Schema

```java
String json = "{\"fields\":[{\"label\":\"设备编号\",\"type\":\"TEXT\",\"required\":true},"
    + "{\"label\":\"产线\",\"type\":\"SELECT\",\"options\":[\"一线\",\"二线\"]}]}";

List<String> errs = DynamicFormSchema.validate(json);
if (errs.isEmpty()) {
    AstDynamicForm form = new AstDynamicForm();
    for (FieldSpec s : DynamicFormSchema.fromJson(json)) form.addFieldSpec(s);
    form.build();
}
```

## 4.4 LLM 生成表单

给 LLM 发 `DynamicFormSchema.SCHEMA_DOC` 作为 prompt 模板，模型返回 JSON → 校验 → 渲染。

```java
String llmOutput = callYourLLM("生成 CNC 设备班前点检表单...");
List<String> errs = DynamicFormSchema.validate(llmOutput);
if (errs.isEmpty()) {
    // 渲染表单
}
// else 把 errs 回喂给 LLM 让它自纠
```

## 输入族与选项增补（2026-11 三批）

**AstInput / AstTextArea 功能三件**（批二/批三）：

```java
import org.swelement.ui.AstInput;
import java.util.function.Consumer;

AstInput input = new AstInput("用户名");
Consumer<String> onChange = v -> System.out.println("输入: " + v);   // 监听器由组件强引用持有，匿名 lambda 可直接传入
input.addChangeListener(onChange);       // 任何文本变化（键入或程序 setText）
input.setValidator(s -> s.isEmpty() ? "不能为空" : null);            // 失焦校验；红时改字即时复验消红
if (!input.validateNow()) {              // 程序即时校验（false 时 getValidationError() 带消息）
    System.out.println(input.getValidationError());
}
input.setInputFilter(Character::isDigit); // 批三：键入粒度拦截（只放行数字；粘贴归 validator）
```

**AstForm 字段动态显隐/禁用**（批二）——`setFieldVisible` 为纯视觉（**隐藏字段仍参与全量校验**，分步表单依赖此语义）：

```java
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
javax.swing.JTextField other = new javax.swing.JTextField();
form.addField("其他原因", other, new AstForm.RequiredRule());
form.setFieldVisible("其他原因", false);   // 隐藏（联动：选"其他"时再 true）
form.setFieldEnabled("其他原因", false);   // 禁用（只读展示，仍校验）
```

**AstSelect 选项动态管理**（批二/批三）：

```java
import org.swelement.ui.AstSelect;

AstSelect select = new AstSelect(false, false);
select.addOption(new AstSelect.Option("甲", "a"));
select.removeOption("a");                  // 删除已选项：选中态同失并广播
select.setOptionDisabled("a", true);       // 灰显不可点（已选中态保留）
AstSelect.Option hit = select.findOption("甲");   // 按显示文本查
```

---


---

## 下一章

→ [第 5 章：表格与数据](05-data-table.md)
