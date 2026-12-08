# 异步与节流（MES 实时场景）

MES 7×24 实时页面的三类高频需求，本库提供三件套统一解决：

- **高频事件收敛**（搜索输入、窗口 resize、设备秒级数据）→ `Debouncer` 防抖 / `Throttler` 节流；
- **后台取数 → EDT 回调**（轮询、查询、导出）→ `AsyncTasks`（`SwingWorker` 封装）。

三者的线程约定完全一致：**在 EDT 上调用，回调也保证在 EDT**，业务页无需各自发明线程写法。

## Debouncer：防抖（trailing 边沿）

连续触发只执行**最后一个**——每次 `call` 重置延时，安静 `delayMs` 后在 EDT 执行最后一个动作，此前未决动作被丢弃。典型用途：搜索框输入停顿后查询、窗口 resize 结束后重算、高频设备事件收敛后刷新。

### API

| 构造 / 方法 | 说明 |
|-------------|------|
| `Debouncer(long delayMs)` | 安静期毫秒数（`[0, Integer.MAX_VALUE]`；0 = 立即语义，仍异步在 EDT 执行） |
| `void call(Runnable action)` | 提交动作：重置计时，安静 `delayMs` 后在 EDT 执行（此前未决动作被丢弃） |
| `void cancel()` | 取消未决动作（无未决时为空操作）。持有者销毁时调用 |
| `boolean isPending()` | 是否有未决动作 |

### 示例

```java
import org.swelement.framework.util.Debouncer;

Debouncer searchDebouncer = new Debouncer(300);
searchDebouncer.call(() -> System.out.println("doSearch")); // 占位：实际为输入停顿后的查询
boolean pending = searchDebouncer.isPending();
searchDebouncer.cancel(); // 面板销毁时调用（Timer 持有本类引用，不 cancel 会滞留）
```

机制：单个非重复 `javax.swing.Timer` + `restart()`（非动画延时——不走 AnimationClock，与 AstTooltip 显示延时同类），冷却语义不读墙钟。

## Throttler：节流（leading + trailing）

首调**立即执行**（leading）并开启冷却窗；窗内后续调用被抑制，仅**最后一个**在窗末补执行（trailing，作为新的 leading 重开窗口）——持续事件流每 `minIntervalMs` 恰好执行一次，且最新值不丢。典型用途：设备秒级数据刷 UI、拖动实时预览。

### API

| 构造 / 方法 | 说明 |
|-------------|------|
| `Throttler(long minIntervalMs)` | 最小执行间隔毫秒数（`[0, Integer.MAX_VALUE]`；0 = 直通） |
| `void call(Runnable action)` | 冷却结束 → 立即执行；冷却期内 → 仅保留最后一个待窗末补执行 |
| `boolean isCooldown()` | 是否处于冷却窗内（true = 后续调用被抑制、仅保留最后一个） |
| `void cancel()` | 取消冷却与未决补执行 |

### 示例

```java
import org.swelement.framework.util.Throttler;

Throttler refreshThrottler = new Throttler(1000);
refreshThrottler.call(() -> System.out.println("refreshPanel")); // 占位：首调立即执行，窗内仅留最后一个
boolean cooling = refreshThrottler.isCooldown();
refreshThrottler.cancel(); // 面板销毁时调用
```

时间基：冷却由 Timer 状态机表达（`cooledDown` 标志 + 定长延时），**不读墙钟**，免疫系统时钟回跳。

## AsyncTasks：EDT 安全异步任务

后台线程执行 `BackgroundTask`，结果/异常统一回 EDT 调用回调。基于 `SwingWorker`，返回 worker 供调用方 `cancel(true)`（取消后回调被跳过）。典型用途：MES 页面后台取数/查询/导出。

### API

| 类型 / 方法 | 说明 |
|-------------|------|
| `static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess)` | 两参重载：默认失败处理 = 记 error 日志（`AstLog`，带栈轨迹） |
| `static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess, FailureCallback onFailure)` | 显式失败回调 |
| `interface BackgroundTask<T>` | `T run() throws Exception`——工作线程执行，可抛异常；**实现不得触碰 Swing 组件** |
| `interface SuccessCallback<T>` | `void onSuccess(T result)`——EDT 执行 |
| `interface FailureCallback` | `void onFailure(Exception e)`——EDT 执行，收原始异常 |

### 示例

```java
import org.swelement.framework.AsyncTasks;
import javax.swing.SwingWorker;

SwingWorker<Integer, Void> worker = AsyncTasks.run(
    () -> 42,                                  // BackgroundTask：工作线程执行（占位：实际为后台查询）
    result -> System.out.println(result),      // SuccessCallback：EDT（占位：实际为刷新表格模型）
    error  -> error.printStackTrace());        // FailureCallback：EDT，收解包后的原始异常
worker.cancel(true);                           // 页面关闭时可取消；取消后回调被跳过
```

保证：

- 回调必在 **EDT**；
- 异常经 `ExecutionException` 解包为**原始异常**（`InterruptedException` 恢复中断标记）；
- 已取消则跳过全部回调（含 `cancel` 与 `done` 的竞态窗口）；
- 回调自身抛错仅记 error 日志（`AstLog`），不杀 EDT、不影响另一回调。

## 与加载组件对接

对接是**文档约定的使用模式**，框架不做代码耦合——`AsyncTasks.run` 的回调里摘遮罩即可。

### AstProgressOverlay（面板级遮罩）

`AstProgressOverlay.install(JComponent)` 在目标组件所在 `JLayeredPane` 顶部叠加半透明加载遮罩，返回句柄 `AstProgressOverlay.Handle`，`remove()` 淡出后摘除（可安全多次调用）：

```java
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstProgressOverlay;

AstProgressOverlay.Handle handle = AstProgressOverlay.install(dataPanel);
AsyncTasks.run(() -> loadRows(),                          // 占位：实际为后台取数
    rows -> { tableModel.replaceRows(rows); handle.remove(); },
    e     -> { e.printStackTrace(); handle.remove(); });  // 占位：实际为 AstMessage 错误提示
```

### AstLoading（包裹 / 全屏）

`AstLoading` 两种模式：`Mode.WRAP` 包裹任意 `JComponent`（构造时目标组件被包入其中，把 `AstLoading` 放进容器即可），`Mode.FULLSCREEN` 作为 `JFrame` 的 GlassPane 全屏锁定。`showLoading(String)` / `hideLoading()` 显隐；`setDelay(int)` 可让短请求不闪烁：

```java
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstLoading;

AstLoading loader = new AstLoading(AstLoading.Mode.WRAP, contentPanel);
host.add(loader);           // loader 取代原组件占位（构造时已把 contentPanel 包入其中）
loader.setDelay(300);       // 可选：300ms 内完成的请求完全不显示遮罩
loader.showLoading("数据加载中…");
AsyncTasks.run(() -> loadRows(),
    rows -> { tableModel.replaceRows(rows); loader.hideLoading(); },
    e     -> { AstMessage.show(frame, AstMessage.MessageType.ERROR, "加载失败：" + e.getMessage());
               loader.hideLoading(); });
```

失败提示使用 `AstMessage.show(Window owner, MessageType type, String text)`（`MessageType.ERROR` Toast）。

## 线程约定与生命周期

三件套共用同一条规则，业务页照做即可：

1. **在 EDT 上调用** `call` / `run`：通常本就在事件回调（按钮点击、DocumentListener、Timer）里；`SwingUtilities.invokeLater` 兜底。Debouncer/Throttler 的回调天然在 EDT（Timer 回调）；AsyncTasks 的回调由 `SwingWorker.done()` 保证在 EDT。
2. **回调里才能碰 Swing**：`BackgroundTask` 在工作线程执行，只做取数/计算，不得触碰任何 Swing 组件；结果统一交 SuccessCallback 在 EDT 上刷 UI。
3. **cancel 生命周期**：持有者（面板/对话框）销毁时——
   - Debouncer / Throttler：调 `cancel()`（内部 Timer 持有本类引用，不取消会滞留直至触发）；
   - AsyncTasks：对 `run` 返回的 worker 调 `cancel(true)`，取消后全部回调被跳过。
4. **自检**（`java -ea`，有界真实等待）：

```bash
java -ea -cp out org.swelement.framework.util.Debouncer
java -ea -cp out org.swelement.framework.util.Throttler
java -ea -cp out org.swelement.framework.AsyncTasks
```

更多组件开发背景见[自定义组件开发](custom-component.md)与[入门指南](getting-started.md)。

## ProgressOverlay：文案槽与 run（W14-T6）

`AstProgressOverlay.install(JComponent target, String text)`：带文案安装（与 `install(target)` 同幂等口径——重复 install 返回同一句柄且文案更新）；`Handle.setText(String)` / `getText()` 文案热更新（指示器上移 14px〔AstLoading 同款几何〕、文案行超宽省略、目标过矮放弃绘制——javadoc 写死）。`AstProgressOverlay.run(JComponent target, String text, Runnable body)`：同步便捷门面——安装 → 执行任务体 → **finally 自动卸载**（任务体抛异常也卸载；null body 先校验后 install 无副作用）；任务体在**调用线程**执行（EDT 调用会短暂阻塞——异步任务请用 `install` + `Handle.remove()`）；null target/body 抛 IAE、无 JLayeredPane 祖先抛 ISE。文案对比度双主题 AA 自校验（textRegular 对白底/fillBase ≥4.5）。

```java
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstProgressOverlay;

JFrame frame = new JFrame();
JPanel target = new JPanel();
frame.setContentPane(target);
AstProgressOverlay.Handle handle = AstProgressOverlay.install(target, "拼命加载中");
handle.setText("文案热更新");   // Handle.setText 热更新（公开 getText() 配对）
handle.remove();               // 卸载（恢复原状）
AstProgressOverlay.run(target, "run 中", new Runnable() {
    public void run() { /* 同步任务体（调用线程执行） */ }
});   // finally 自动卸载（异常路径同样卸载）
```
