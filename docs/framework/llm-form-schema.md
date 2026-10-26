# LLM × DynamicForm：对话式建企业表单（W4-2 · 2026-10-26）

让 LLM 按**稳定 JSON 契约**产出表单 schema，`DynamicFormSchema` 校验（错误消息可直接回喂
模型修正）后经 [AstDynamicForm](../components/dynamicform.md) 即时渲染——「一句话生成点检
表单/报工单」。库本身零 AI 依赖（LLM 在库外调用），本页是契约与工具层。

## 给 LLM 的 Prompt 模板（`DynamicFormSchema.SCHEMA_DOC` 同源）

```
你是表单生成助手。{这里放业务需求一句话，如"生成 CNC 设备班前点检表单，
含设备编号(必填,格式 CNC-数字)、产线选择、四项点检结论、异常备注"}。

输出一个 JSON 对象，形如 {"fields":[...]}. 每个字段对象支持以下键：
label: string，必填，字段显示名（非空）；
type: string，必填，取值 TEXT/NUMBER/DATE/SELECT/CHECKBOX/TEXTAREA/SWITCH/RATE/UPLOAD（大写）；
required: boolean，可选，默认 false；
regex: string，可选，TEXT 校验正则（Java 语法）；
defaultValue: string，可选，初始值；
step: string，可选，字段说明标题；
options: string[]，type=SELECT 时建议提供（缺省为空）；type=RATE 可选传数值字符串表示满分。
不得输出任何上述之外的键。只输出 JSON 本体，不要包裹 markdown 代码块或解释文字。
```

## 使用

```java
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.DynamicFormSchema;
import java.util.List;

String json = llmOutput;   // 模型返回
List<String> errs = DynamicFormSchema.validate(json);
if (errs.isEmpty()) {
    AstDynamicForm form = new AstDynamicForm();
    for (AstDynamicForm.FieldSpec s : DynamicFormSchema.fromJson(json)) form.addFieldSpec(s);
    form.build();
} else {
    // 错误消息列表拼回下一轮对话让模型自纠
}
```

- `validate(String)`：**不抛出**，返回错误列表（逐字段精确——`fields[2] type 非法: "BOGUS"`
  级别，直接可贴回模型）；`fromJson`：合法前提下的转译（残余问题 IAE）；`toJson`：导出/往返。
- JSON 解析由 `framework.util.MiniJson` 提供（零依赖手写递归下降，语法错误消息含 行:列 定位）。
- 宽容项：type 大小写不敏感；`RADIO` 归一 `SELECT`（LLM 常见别名）。严格项：未知键报错
  （防模型结构漂移）。
- Demo：Showcase「其他」分类的 **LLM 表单生成页**——左侧粘贴 JSON → 校验 → 右侧即时渲染
  表单（离线可玩，等价于接真模型后的回路）。

## 方法

| 方法 | 说明 |
|---|---|
| `validate(json)` | 校验（错误列表，空 = 合法） |
| `fromJson(json)` / `toJson(specs)` | JSON ↔ FieldSpec 双向 |
| `SCHEMA_DOC` | 契约正文常量（拼 prompt 用） |

自检：`java -ea -cp out org.swelement.ui.DynamicFormSchema`、
`java -ea -cp out org.swelement.framework.util.MiniJson`
