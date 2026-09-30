# FormDialog 弹窗表单

组合层（`org.swelement.composite` 包）聚合组件：**Spec 驱动弹窗表单**——
`AstDynamicForm.FieldSpec` 列表 + `AstDialog` 卡片承载，表单 + 弹窗场景的
一行级收敛。表单构建 / 校验 / 取值全权委托 [AstDynamicForm](dynamicform.md)
（继承 `AstForm` 校验族：Required / Regex / Type / CrossField 规则与 touched
语义白得），本类只做「**校验闸 + 提交回调 + 弹层生命周期**」。

## 快速开始

`AstFormDialog.show` 静态门面——新增场景一行接完：

```java
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.ui.AstDynamicForm;

JFrame frame = new JFrame();                  // 任一 RootPaneContainer 宿主窗口
AstFormDialog.show(frame, "新增物料",
        new AstDynamicForm.FieldSpec[]{
                new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
                new AstDynamicForm.FieldSpec("类型", AstDynamicForm.InputType.SELECT).options("原材料", "标准件"),
                new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER).defaultValue("18")},
        values -> {                            // SubmitListener：校验通过后收到全部字段值
            // save(values);                   业务持久化
            return true;                       // true 关窗；false / 抛异常保窗
        });
```

## 实例配置（链式 API）

编辑回填 / 自定义按钮 / 异步提交等场景走实例配置：

| 方法 | 说明 |
|------|------|
| `AstFormDialog(String title, AstDynamicForm.FieldSpec... specs)` | 构造期即按 specs 构建 AstDynamicForm（弹层在 `show` 时创建；重复 `show` 复用同一表单实例，用户输入保留）。IAE：title / specs 为 null |
| `setInitialValues(Map<String, String> values)` | 回填初始值（对已构建表单立即生效，构造后、show 前调用）；未知标签静默忽略，null 值条目跳过。IAE：null |
| `setOkText(String t)` | 确定按钮文字（默认「提交」= `formdialog.submit`）。IAE：null / 空串 |
| `setCancelText(String t)` | 取消按钮文字（默认复用 `messagebox.button.cancel`）；**传空串隐藏取消按钮**（Esc / × 仍可取消）。IAE：null |
| `setWidth(int w)` | 卡片首选宽（实际宽度 = max(480, w)，上限 720）。IAE：w ≤ 0 |
| `setAsync(boolean async)` | 异步提交模式（默认 false），见下文 |
| `show(Window owner, SubmitListener listener)` | 显示弹窗（任意线程可调：非 EDT 自动 invokeLater）。IAE：owner / listener 为 null，owner 非 RootPaneContainer |
| `AstFormDialog.show(Window, String, FieldSpec[], SubmitListener)` | 静态门面 = `new AstFormDialog(title, specs).show(owner, l)` |

```java
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.ui.AstDynamicForm;

Map<String, String> rowValues = new LinkedHashMap<String, String>();
rowValues.put("名称", "轴承座");
rowValues.put("类型", "标准件");
rowValues.put("数量", "18");
new AstFormDialog("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
        new AstDynamicForm.FieldSpec("类型", AstDynamicForm.InputType.SELECT).options("原材料", "标准件"),
        new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER))
        .setInitialValues(rowValues)          // 回填三字段
        .setOkText("保存")
        .setWidth(560)
        .show(new JFrame(), values -> { /* dao.update(values); */ return true; });
```

## SubmitListener 契约

`AstFormDialog.SubmitListener` 单方法 `boolean onSubmit(Map<String, String> values)`
（函数式接口，lambda 直赋）：校验通过后在 **EDT** 上收到全部字段值
（标签 → 表单值串，FieldSpec 构造序）；返回 `true` 关窗，`false` 保窗
（含异步场景：先返回 false，完成后自行重新提交/关闭），抛 `RuntimeException`
等价返回 false（保窗，堆栈打印 System.err）。

| 路径 | 行为 |
|------|------|
| 确定 / Enter，校验通过，listener 返回 `true` | 走 `AstDialog.RESULT_OK` 关窗（淡出） |
| 确定 / Enter，listener 返回 `false` | **保窗**（弹层不动） |
| 确定 / Enter，listener 抛异常 | **保窗** + 堆栈打印 System.err（`setAsync` 下同时退出 loading 恢复按钮） |
| 取消按钮 / Esc / × | `RESULT_CANCEL` 直接关，**不回调** onSubmit |
| 确定 / Enter，校验失败 | **不关窗**（卡片留在 GlassPane，首个错误字段请求焦点，错误文案 / 抖动由 AstForm 既有机制呈现） |

一次结算闸：淡出期内的二次点击不重复回调 onSubmit。

## setAsync（异步提交）

`setAsync(true)`：提交时确定按钮进入 loading（`AstButton` 公开
`setLoading` / `setLoadingText`，文案 `formdialog.saving`「保存中…」）；
listener 返回 true 后**loading 中直接淡出关窗**，返回 false / 抛异常则恢复按钮保窗。

```java
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.ui.AstDynamicForm;

JFrame frame = new JFrame();
new AstFormDialog("异步提交",
        new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER).required(true))
        .setAsync(true)
        .show(frame, values -> {
            boolean ok = Integer.parseInt(values.get("数量")) > 0;   // 模拟服务端校验
            if (!ok) throw new IllegalStateException("数量必须为正");  // 抛异常 = 保窗 + 按钮恢复，可再次提交
            return true;                                              // true = loading 中淡出关窗
        });
```

**长耗时的推荐姿势**（SubmitListener 契约的「先返回 false」路）：listener 内经
`AsyncTasks` 起后台任务并**立即返回 false**——EDT 不阻塞、loading 全程可见；
后台完成后在 EDT 上重新触发提交（返回 true 关窗）。完整实景见 Showcase
「聚合组件 → 弹窗表单」的「异步提交」演示（2 秒模拟延迟 + 一路故意抛异常保窗）。
注意 listener 若同步 `Thread.sleep` 会阻塞 EDT，loading 观感冻结——不要这样做。

## 校验失败行为

确定按钮 / Enter 先过 `validateForm()`（AstDynamicForm → AstForm 校验族）：

- **失败不关窗**：卡片留在宿主 GlassPane 上，onSubmit **不回调**；
- 首个错误字段自动 `requestFocusInWindow`（经 BFS 定位容器内嵌文本组件——
  AstInput 等复合组件的焦点目标在内层）；
- 错误文案 / 抖动由 AstForm 既有机制呈现（`getErrors()` 可查「标签 → 错误」）。

取消路径（取消按钮 / Esc / ×）不过校验、不回调，直接关窗。

## 字段类型（委托 AstDynamicForm）

`FieldSpec(label, InputType)` 全九型（后五型为 DynamicForm 五类型扩展批新增）：

| InputType | 字段组件 | 表单值 |
|---|---|---|
| TEXT | AstInput | 文本串 |
| NUMBER | AstInputNumber（[-1e12, 1e12]，步进 1） | 数字串（TypeRule NUMBER） |
| DATE | AstDatePicker（单值模式） | yyyy-MM-dd（TypeRule DATE） |
| SELECT | AstSelect（单选不可筛选，标签即值；options 必填） | 选中项 |
| **CHECKBOX**（扩展） | AstCheckbox | "true" / "false"（required = 必勾） |
| **TEXTAREA**（扩展） | AstTextArea | 全文含换行 |
| **SWITCH**（扩展） | AstSwitch | "true" / "false" |
| **RATE**（扩展） | AstRate（5 星不许半星） | "0".."5"（越界钳制、步进对齐） |
| **UPLOAD**（扩展） | AstUpload | 已入队文件名分号连接 |

规格附加：`required(true)` → RequiredRule；`regex(...)` → RegexRule；
`defaultValue(...)` 构建时写入（类型约束违反即 IAE 附值）。展开规则与一次性
`build()` 语义详见 [DynamicForm 文档](dynamicform.md)。

## V1 边界

- 无字段级禁用 / 隐藏 DSL（FieldSpec 未含 disabled/visible——按需经
  `form.getField(label)` 拿字段组件自行置位）；
- 无程序化关闭 API：异步「先返回 false」路完成后**只能重新触发提交关窗**
  （无 `close()`；展示层复用 `AstDialog.show` 全套，确认闸经单点反射挂接，
  AstDialog 内部结构变更会 fail-fast 抛 `IllegalStateException`）；
- `setInitialValues` 仅构造后 / show 前的回填入口（弹层未开时对表单立即生效；
  show 后再调等同改当前输入，语义一致但不复位 touched 状态）；
- 无嵌套弹窗管理（同宿主多弹层叠加行为继承 AstDialog 二次 show 防吞卡语义）。

自检：`java -ea -cp out org.swelement.composite.AstFormDialog`
（Showcase 演示：「聚合组件 → 弹窗表单」，同步 / 回填 / 异步三按钮）
