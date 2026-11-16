# Dialog 对话框

模态对话框：`AstDialog` 是纯静态门面，在 owner 窗口的 GlassPane 上铺全屏遮罩并居中
显示圆角卡片（标题栏 + 内容区 + 按钮栏），模态激活期拦截 owner 的全部交互。它不是
`JDialog`——无独立窗口句柄、不进任务栏，随 owner 窗口存在。结果经 `ResultCallback`
异步回调；非 EDT 调用自动转发到事件线程。AstMessageBox 即构建于其上。

## 基本用法

四参 `show`：默认按钮文字（i18n 确定 / 取消），内容区可传任意 JComponent。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame("工单");
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("确认暂停批次 LOT-2601？"));

AstDialog.show(frame, "暂停确认", body, code -> {
    if (code == AstDialog.RESULT_OK) {
        // 确定按钮 / Enter
    }
    // 取消按钮 / 标题栏 × / Esc 均为 RESULT_CANCEL
});
```

## 自定义按钮文字

六参 `show` 定制按钮文字；cancelText 传 null 或空串则不显示取消按钮（单确认按钮
形态）。参数守卫：owner / title / okText 为 null，或 owner 不是 RootPaneContainer
（JFrame / JDialog 等）时抛 IllegalArgumentException。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("配方已修改，是否保存？"));

AstDialog.show(frame, "保存配方", "保存并关闭", "仅保存", body, new AstDialog.ResultCallback() { public void onResult(int code) { /* RESULT_OK = 保存并关闭 */ } });
```

## 键盘与关闭路径

- Esc = 取消：GlassPane 内置 Toolkit 级 Esc 通道，模态期窗口级生效，遮罩解除时自动清除；
- Enter = 确认：装在卡片层（WHEN_ANCESTOR），焦点在卡片内任一组件时命中，刻意不装
  窗口级，避免劫持正文输入框的 Enter；
- 防重入：Esc / Enter / 按钮 / × 多通道并发触发只结算一次（首个结果生效）；
- 无取消按钮时 Esc 退化为确认（单按钮形态的合理语义）；带确认通道（A3 `ConfirmHandler`）
  时改按取消结算，Esc 不会意外提交；
- 二次 show 清算：同一 owner 未关闭再次 `show`，前卡被同步清算——立即回调
  RESULT_CANCEL 并执行关闭收尾（不走异步淡出），GlassPane 上同一时间只有一张卡。

## 自定义卡片复用

`makeCard` 返回卡片组件（标题栏 + 内容区 + 按钮栏），供需要自管挂载的场合复用；
onClosed 在关闭动画完成后执行。卡片宽度随内容自适应（首选宽 480–720px、高度上限
640px、最小尺寸 320×260）。

```java
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JPanel body = new JPanel();
body.add(new JLabel("第一步：选择产线"));

JComponent card = AstDialog.makeCard("向导", "下一步", null, body, null, null);
card.setSize(card.getPreferredSize());
```

## Dialog 属性

show 参数族（AstDialog 无实例状态，全部经静态方法传入）：

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| owner | 宿主父窗口 | Window | 须为 RootPaneContainer（JFrame / JDialog 等） | — |
| title | 标题栏文字 | String | 非空 | — |
| okText | 确定按钮文字 | String | 非空 | 确定（i18n） |
| cancelText | 取消按钮文字 | String | null / 空串 = 不显示取消按钮 | 取消（i18n） |
| body | 内容区组件 | JComponent | null = 空面板 | — |
| cb | 结果回调 | ResultCallback | 可为 null | null |
| onConfirm | 确认通道回调（A3，七参 show；EDT 上调用） | ConfirmHandler | null = 直连关窗（六参版行为） | null |

结果码常量：`RESULT_OK = 1`（确定 / Enter）、`RESULT_CANCEL = 2`（取消 / × / Esc /
二次 show 清算）。

## Dialog 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| show | 显示模态对话框（默认按钮文字） | Window owner, String title, JComponent body, ResultCallback cb | void |
| show | 显示模态对话框（自定义按钮文字） | Window owner, String title, String okText, String cancelText, JComponent body, ResultCallback cb | void |
| show | 显示模态对话框并接管确认通道（A3，onConfirm 传 null 时与六参版一致） | Window owner, String title, String okText, String cancelText, JComponent body, ResultCallback cb, ConfirmHandler onConfirm | void |
| makeCard | 构建卡片组件（自管挂载复用） | String title, String okText, String cancelText, JComponent body, ResultCallback cb, Runnable onClosed | JComponent |
| onResult | 结果回调方法（ResultCallback 接口） | int resultCode | void |
| close | 关闭当前对话框（默认按取消结算） | Window owner | void |
| close | 以指定结果码关闭 | Window owner, int resultCode（RESULT_OK / RESULT_CANCEL） | void |
| isShowing | 是否有对话框正在显示（须在 EDT 调用） | Window owner | boolean |
| setUserCloseEnabled / isUserCloseEnabled | 禁止/允许用户关闭（取消/×/Esc/遮罩；程序 close 不受限；随卡片生命周期；isUserCloseEnabled 须在 EDT 调用） | Window owner, boolean / Window owner | void / boolean |

需要 alert / confirm 快捷形态（类型图标 + 固定按钮）时用 AstMessageBox；不需要用户
响应的轻量反馈用 AstMessage。

自检：java -ea -cp out org.swelement.ui.AstDialog


## 编程式关闭与确认通道（A3）

- `AstDialog.close(owner)` / `close(owner, resultCode)`：异步保存完成后编程式关窗；
  无对话框时无操作，重复调用幂等。
- `AstDialog.setUserCloseEnabled(owner, false)`：锁住用户关闭（取消按钮与 × 显示为禁用），
  代码 close 不受影响；卡片关闭后失效。
- **确认通道**：`show(..., ConfirmHandler)` 重载——点确定/Enter 先回调 `onConfirm(done)`；
  返回时未结算则进入处理中（确定按钮 loading + 用户关闭锁定 + 忽略重复确认），
  后台 `done.success()` 关窗 / `done.fail(msg)` 保窗恢复并弹错误提示。结算只生效一次，
  弹窗已关闭后到达的结算静默忽略。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("确认导入批次 LOT-2601？"));

AstDialog.show(frame, "导入确认", "开始导入", "取消", body, null, new AstDialog.ConfirmHandler() {
    public void onConfirm(final AstDialog.Completion done) {   // EDT 上回调；自起线程做耗时导入
        AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
            public Boolean run() throws Exception { Thread.sleep(100); return Boolean.TRUE; }
        }, new AsyncTasks.SuccessCallback<Boolean>() {
            public void onSuccess(Boolean r) { done.success(); }
        }, new AsyncTasks.FailureCallback() {
            public void onFailure(Exception e) { done.fail(e.getMessage()); }
        });
    }   // 返回时未结算 → 处理中：按钮 loading、四路用户关闭锁定、重复确认忽略
});
```

## 高级交互（2026-10-23）

- **焦点陷阱**：对话框打开后 Tab/Shift-Tab 在卡片内循环（尾→首环绕），不再逃逸到遮罩下的底层控件；初始焦点=确认按钮（Enter 直接确认）。
- **点遮罩关闭**：`AstDialog.setDefaultDismissOnMaskClick(true)`（默认 false，模态保守）——点击卡片外遮罩区等价取消。
- **标题栏拖动**：`AstDialog.setDefaultDragEnabled(true)`（默认 false）——按住标题栏拖动卡片，clamp 在遮罩区内。

## 关闭前拦截 veto（W14-T5）

`setBeforeCloseHandler(Window owner, BooleanSupplier handler)` 统一 veto 契约（与 `AstDrawer.setBeforeCloseHandler` 同名 API 同语义，javadoc 互指；双参形态随 A3 静态家族——卡片存宿主 clientProperty 无实例句柄）：仅**用户关闭路径**征询——取消按钮 / × / Esc（GlassPane 通道）/ 点遮罩（含 alert 形态 Esc 退化确认）；确定按钮与 Enter 确认是主行动不征询。`getAsBoolean()` 返回 false 阻止本次关闭（弹窗保持显示），true 放行；handler 抛 RuntimeException 按阻止处理 + 单行留痕（A6 同口径）；**程序 `close(owner[, resultCode])` 不征询不受拦**（直达结算）；null 清除（默认）；拦截器**随卡片生命周期**——卡片关闭即失效，下次 show 默认无拦截（须对新卡重新设置，须在 show 后调用）。**恰一次征询**：Esc / 遮罩在带取消按钮形态下经委托分支只征询 1 次（评审修复轮 1 钉死——变异 F1 got 2 双红验证）。

```java
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
JPanel body = new JPanel();
AstDialog.show(frame, "编辑工单", body, null);   // 先 show（卡片挂宿主）再设拦截
AstDialog.setBeforeCloseHandler(frame, new java.util.function.BooleanSupplier() {
    public boolean getAsBoolean() { return false; }   // false = 阻止本次用户关闭（程序 close 不受拦）
});
AstDialog.setBeforeCloseHandler(frame, null);   // 清除拦截（默认）
```
