# DynamicForm 动态表单

阶段三收尾新增：`AstDynamicForm` 继承 Form 表单（`AstForm`，见
[组件索引](../components.md) §7.15），用 **FieldSpec 声明式字段规格**描述表单，
`build()` 时一次性展开为 `addField` 调用——MES「specs JSON 驱动录入」的落地
基础（JSON 解析不做：业务侧供 spec 列表，保持零依赖）。

```java
import org.swelement.ui.AstDynamicForm;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT).required(true));
form.addFieldSpec(new AstDynamicForm.FieldSpec("年龄", AstDynamicForm.InputType.NUMBER).defaultValue("30"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("入职日期", AstDynamicForm.InputType.DATE).defaultValue("2026-01-15"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
        .options("生产部", "质检部", "仓储部").defaultValue("质检部"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("同意协议", AstDynamicForm.InputType.CHECKBOX)
        .required(true).defaultValue("false"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("工号", AstDynamicForm.InputType.TEXT).regex("^W\\d{6}$"));
form.build();                        // 构建期一次性展开（二次调用抛 IllegalArgumentException）
if (form.validateForm()) {           // 校验完全复用 AstForm.validateForm
    // 提交
}
```

## 展开规则

| InputType | 字段组件 | 内建规则 |
|---|---|---|
| TEXT | AstInput | — |
| NUMBER | AstInputNumber（范围 [-1e12, 1e12]，步进 1） | TypeRule（NUMBER） |
| DATE | AstDatePicker（单值模式） | TypeRule（DATE，yyyy-MM-dd） |
| SELECT | AstSelect（单选、不可筛选，标签即值） | — |
| CHECKBOX | AstCheckbox（表单值 "true"/"false"） | — |

规格附加：`required` → RequiredRule（CHECKBOX 为**必勾**规则，"false" 不通过）；
`regex` → RegexRule（错误文案 = 标签 + " 格式不正确"）；`defaultValue` → 构建时
写入组件初始值（NUMBER 须可解析数值、DATE 须 yyyy-MM-dd、CHECKBOX 须
true/false，违反即 IllegalArgumentException 且消息附值）。

## 一次性构建

`build()` 后规格冻结：`addFieldSpec` / `clearFieldSpecs` / 再次 `build()` 均抛
IllegalArgumentException。业务侧模式 = 页面初始化时按配置组装 spec 列表 →
`build()` → 常驻表单。

```java
import org.swelement.ui.AstDynamicForm;
import javax.swing.JComponent;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("批次号", AstDynamicForm.InputType.TEXT).required(true));
form.build();
JComponent batchField = form.getField("批次号");   // 业务侧读取/写入字段值入口（未知标签返回 null）
```

## 自检与门禁

`java -ea -cp out org.swelement.ui.AstDynamicForm`（build.bat / run-checks.bat
挂项）：规格守卫（IAE 附值）、一次性展开守卫、五类型展开与默认值落位、
validateForm 继承行为（必勾/正则失败集合）、尺寸档位继承下发（AstForm.setSize
反射路径）、离屏绘制烟雾。
