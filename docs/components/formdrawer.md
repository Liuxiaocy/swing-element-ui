# FormDrawer 抽屉表单

组合层（`org.swelement.composite` 包）聚合组件：**Spec 驱动抽屉表单**——
ProComponents `DrawerForm` 对应。与 [AstFormDialog](formdialog.md) **完全同构**的
Spec / 配置 / `SubmitListener` 契约，仅承载从 `AstDialog.show`（居中卡片弹窗）换为
[AstDrawer](drawer.md) 右侧滑出抽屉；校验闸、异步 loading、分步 setSteps、
取消-Esc 不回调等语义逐句同款（契约细节见 FormDialog 文档，本页不重复展开）。

## 快速开始

```java
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JFrame;
import org.swelement.composite.AstFormDrawer;
import org.swelement.ui.AstDynamicForm;

Map<String, String> row = new LinkedHashMap<String, String>();
row.put("名称", "轴承座");
row.put("数量", "18");
JFrame frame = new JFrame();                  // 任一 RootPaneContainer 宿主窗口（须已可作 owner）
new AstFormDrawer("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
        new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER))
        .setInitialValues(row)                // 回填（未知标签静默忽略）
        .setWidth(560)                        // 抽屉宽（钳制 [240, 宿主宽 × 0.6]，默认 480）
        .show(frame, values -> {
            // dao.update(values);           业务持久化
            return true;                      // true 关抽屉；false / 抛异常保抽屉
        });
```

## API（差异项；其余同 AstFormDialog）

| 方法 | 说明 |
|------|------|
| `AstFormDrawer(String title, AstDynamicForm.FieldSpec... specs)` | 构造期即按 specs 构建 AstDynamicForm（抽屉在 `show` 时创建；重复 `show` 复用同一表单实例，用户输入保留）。IAE：title / specs 为 null |
| `setInitialValues(Map<String, String> values)` | 回填初始值（构造后、show 前调用，对已构建表单立即生效）；与 FormDialog 同语义 |
| `setOkText(String t)` / `setCancelText(String t)` | 确定 / 取消按钮文字（默认「提交」`formdialog.submit` / 「取消」`messagebox.button.cancel`）；取消传空串**隐藏按钮**（Esc / × / 遮罩仍可关闭） |
| `setWidth(int w)` | 抽屉宽度（AstDrawer DrawerPanel 卡宽口径：钳制 [240, 宿主宽 × 0.6]，默认 480——FormDialog 的 480–720 居中卡钳制不同）；w ≤ 0 IAE |
| `setAsync(boolean async)` | **已弃用**（兼容保留；新代码用 AsyncSubmitListener，见文末异步提交） |
| `setSteps(List<String> titles)` | 分步表单模式（`FieldSpec.step(标题)` 归组 + AstSteps 迷你指示 + 上一步 + 每步独立校验），须 show 前调用，契约同 FormDialog |
| `show(Window owner, AstFormDialog.SubmitListener listener)` | 显示抽屉（任意线程可调：非 EDT 自动 invokeLater；方向固定 RIGHT）。IAE：owner / listener 为 null，owner 非 RootPaneContainer |
| `show(Window owner, AstFormDialog.AsyncSubmitListener listener)` | A3：异步提交显示（抽屉版处理中态自持，见文末）。守卫与线程语义同同步版 |
| `close()` | A3：编程式关闭本实例抽屉（按取消结算，触发 onCancel；已关/被顶替时无操作，不误关他人卡片）。非 EDT 自动 invokeLater |
| `isShowing()` | A3：本实例抽屉是否显示（EDT 上查询；卡片卸载/被顶替即 false） |
| `setOnCancel(Runnable r)` | A3：注册取消回调——未提交成功而关闭（取消/Esc/×/遮罩/`close()`/被顶替）时触发；提交成功关抽屉不触发；传 null 清除 |

## 与 AstFormDialog 的差异（仅承载层）

- 方向固定 `AstDrawer.Direction.RIGHT`，抽屉高度恒为宿主全高（AstDrawer 既有口径）；
- 按钮行随 body 组装（右对齐，按钮间距 Space token）——AstDrawer 无卡片页脚；
  AstDrawer 将整个 body 置入滚动视口，超长表单时按钮行随内容滚动（V1 申报，
  无固定页脚位）；
- Enter = 提交（body 窗口级按键绑定；非末步 = 下一步，两路语义与 FormDialog
  确认通道对齐；文本组件自身消费 Enter 时不受影响）；
- 取消按钮 / Esc / × / 点遮罩走 AstDrawer 既有关闭契约——**不回调 onSubmit**；
- 提交成功后的程序化关闭走 `AstDrawer.close` 公开门面（A3 起弃用单点反射）；抽屉版
  Completion 处理中态自持（按钮 loading + 关闭锁 + 取消按钮禁用），fail 恢复时保留
  开发者锁快照。

i18n 零新键——复用 `formdialog.*` 与 `messagebox.button.cancel`。

## V1 边界

- 薄变体：方向固定右侧（LEFT/TOP/BOTTOM 不做）；
- 程序化关闭只作用于本实例（A3）：`close()` 已提供（按取消结算，触发 onCancel；
  被顶替后调用不误关他人），异步提交用 `show(owner, AsyncSubmitListener)`；
- 分步模式 / 字段类型九型 / 校验失败行为（保抽屉 + 首错聚焦 + 错误行）全部
  见 [FormDialog 文档](formdialog.md)——两件行为一致。

## 异步提交（A3）

- 契约与 [FormDialog 异步提交](formdialog.md) 同构：提交校验通过后回调
  `onSubmit(values, done)` 进入处理中（确定按钮 loading + 用户关闭锁 + 取消按钮
  禁用 + 防重复），后台 `done.success()` 关抽屉、`done.fail(msg)` 保抽屉恢复并弹
  `AstMessage.error`；
- 差异：抽屉版处理中态**自持**（无 AstDialog 卡片托管），fail 恢复时保留开发者锁快照；
- `onCancel` / `close()` / `isShowing()` 语义与 FormDialog 一致（实例级判属，被顶替不误伤）。

```java
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.composite.AstFormDrawer;
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDynamicForm;

new AstFormDrawer("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true))
        .setOnCancel(new Runnable() { public void run() { /* 释放编辑锁 */ }})
        .show(new JFrame(), new AstFormDialog.AsyncSubmitListener() {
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

自检：`java -ea -cp out org.swelement.composite.AstFormDrawer`
（Showcase 演示：「聚合组件 → 抽屉表单」，提交 / 校验失败 / Esc 三路回显）
