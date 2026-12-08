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
| `setAsync(boolean async)` | **已弃用**（兼容保留；新代码用 AsyncSubmitListener，见下） |
| `show(Window owner, SubmitListener listener)` | 显示弹窗（任意线程可调：非 EDT 自动 invokeLater）。IAE：owner / listener 为 null，owner 非 RootPaneContainer |
| `AstFormDialog.show(Window, String, FieldSpec[], SubmitListener)` | 静态门面 = `new AstFormDialog(title, specs).show(owner, l)` |
| `show(Window owner, AsyncSubmitListener listener)` | A3：异步提交显示（组件托管 loading/用户关闭锁/防重复，见下文）。守卫与线程语义同同步版 |
| `close()` | A3：编程式关闭本实例弹窗（按取消结算，触发 onCancel；已关/被顶替时无操作，不误关他人卡片）。非 EDT 自动 invokeLater |
| `isShowing()` | A3：本实例弹窗是否显示（EDT 上查询；卡片卸载/被顶替即 false） |
| `setOnCancel(Runnable r)` | A3：注册取消回调——未提交成功而关闭（取消/Esc/×/遮罩/`close()`/被顶替）时触发；提交成功关窗不触发；传 null 清除 |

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
（异步场景请用 AsyncSubmitListener，见下），抛 `RuntimeException`
等价返回 false（保窗，并记一条 warn 日志）。

| 路径 | 行为 |
|------|------|
| 确定 / Enter，校验通过，listener 返回 `true` | 走 `AstDialog.RESULT_OK` 关窗（淡出） |
| 确定 / Enter，listener 返回 `false` | **保窗**（弹层不动） |
| 确定 / Enter，listener 抛异常 | **保窗** + 记一条 warn 日志（`[WARN] AstFormDialog: SubmitListener threw (dialog kept open): …`；`setAsync`〔已弃用〕下同时退出 loading 恢复按钮） |
| 取消按钮 / Esc / × | `RESULT_CANCEL` 直接关，**不回调** onSubmit |
| 确定 / Enter，校验失败 | **不关窗**（卡片留在 GlassPane，首个错误字段请求焦点，错误文案 / 抖动由 AstForm 既有机制呈现） |

一次结算闸：淡出期内的二次点击不重复回调 onSubmit。

## 异步提交（AsyncSubmitListener，A3）

组件托管异步提交：提交校验通过后回调 `onSubmit(values, done)` 并进入处理中——确定按钮
loading（「保存中…」）、取消/×/Esc/遮罩四路用户关闭锁定、重复提交忽略；后台保存完成后
`done.success()` 关窗，`done.fail(msg)` 保窗恢复按钮并弹 `AstMessage.error`。开发者只需
关心保存本身。

```java
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDynamicForm;

JFrame frame = new JFrame();
new AstFormDialog("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true))
        .setOnCancel(new Runnable() { public void run() { /* 释放编辑锁 */ }})
        .show(frame, new AstFormDialog.AsyncSubmitListener() {
            public void onSubmit(java.util.Map<String, String> values, AstDialog.Completion done) {   // EDT 上回调
                AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
                    public Boolean run() throws Exception { Thread.sleep(1500); return Boolean.TRUE; }
                }, new AsyncTasks.SuccessCallback<Boolean>() {
                    public void onSuccess(Boolean r) { done.success(); }
                }, new AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) { done.fail(e.getMessage()); }
                });
            }
        });
```

`setAsync` 已弃用（同步监听在 EDT 上执行，loading 转不起来；行为兼容保留）。
`onCancel`：未提交成功而关闭（取消/Esc/×/遮罩/`close()`/被新弹窗顶替）时触发；
`close()` 只关本实例的卡片，被顶替后调用不会误关他人；`isShowing()` 查询本实例状态。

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
- 程序化关闭只作用于本实例（A3）：`close()` 按取消结算关本实例卡片（触发 onCancel），
  已关或被新弹窗顶替后调用为无操作、不误关他人；展示层复用 `AstDialog.show` 全套，
  确认闸经公开确认通道 `AstDialog.ConfirmHandler` 挂接——A3 起反射已删
  （`LayerBoundaryCheck` 规则③「组合层零 setAccessible」守护）；
- `setInitialValues` 仅构造后 / show 前的回填入口（弹层未开时对表单立即生效；
  show 后再调等同改当前输入，语义一致但不复位 touched 状态）；
- 无嵌套弹窗管理（同宿主多弹层叠加行为继承 AstDialog 二次 show 防吞卡语义）。

自检：`java -ea -cp out org.swelement.composite.AstFormDialog`
（Showcase 演示：「聚合组件 → 弹窗表单」，同步 / 回填 / 异步三按钮）
