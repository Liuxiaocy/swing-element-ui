# 实时性基础设施设计（P1-A）：Debouncer / Throttler / AsyncTasks

日期：2026-09-23
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-A（需求基线 spec §2.2：MES 7×24 实时场景零防抖/零异步封装）
更正：路线图所写 `org.swelement.util.*` 勘正为 `org.swelement.framework.util.*`（现有工具包实际位置，ChartExportUtil/PaintingHelper 同包）。

## 1. 目标

给 MES 业务页三类高频需求以库级统一直：
1. 高频事件收敛（搜索输入、resize、设备秒级数据）→ **Debouncer**（防抖）/ **Throttler**（节流）；
2. 后台取数 → EDT 回调（轮询/查询/导出）→ **AsyncTasks**（SwingWorker 封装）。
统一 EDT 线程约定，消除业务页各自发明线程写法。

## 2. API

### 2.1 Debouncer（trailing edge 防抖）

```java
Debouncer d = new Debouncer(300);      // ms，≥0
d.call(this::doSearch);                // 每次调用重置计时；安静 300ms 后在 EDT 执行最后一个
d.cancel();                            // 取消未决
boolean p = d.isPending();
```

- 语义：连续触发只执行**最后一个**（trailing edge），此前未决动作被丢弃。
- 机制：单个非重复 `javax.swing.Timer` + `restart()`（非动画延时，AstTooltip 300ms 显示延时的同类先例，不涉 AnimationClock）。
- 线程：EDT 调用（回调天然 EDT）。
- 生命周期：Timer 持有引用，持有者销毁时须 `cancel()`（javadoc 明示）。

### 2.2 Throttler（leading + trailing 节流）

```java
Throttler t = new Throttler(1000);     // 最小间隔 ms，≥0（0 = 直通）
t.call(this::refreshPanel);            // 冷却结束 → 立即执行；冷却期内 → 仅保留最后一个，冷却末尾补执行
t.isCooldown();
t.cancel();
```

- 语义：首调立即执行（leading）并开冷却窗；窗内后续调用被抑制，仅**最后一个**在窗末补执行（trailing，作为新的 leading 重开窗口）——持续事件流 → 每 interval 恰好一次，最新值不丢。
- 时间基：不用墙钟——冷却由 Timer 状态机表达（`cooledDown` 标志 + 定长延时），天然免疫系统时钟回跳。
- 线程：EDT（同上）。

### 2.3 AsyncTasks（EDT 安全异步任务）

```java
SwingWorker<T, Void> w = AsyncTasks.run(
    () -> queryBackend(),                       // BackgroundTask<T>：工作线程，可抛异常，禁触 Swing
    result -> tableModel.replace(result),       // SuccessCallback<T>：EDT
    e -> AstMessage.error("查询失败：" + e.getMessage()));  // FailureCallback：EDT，收原始异常
w.cancel(true);                                 // 调用方可取消
```

- 两参重载 `run(task, onSuccess)`：默认失败处理 = System.err 打印堆栈（库内无日志框架的既有口径）。
- 保证：回调必在 EDT；异常经 `ExecutionException` 解包为原始异常；`InterruptedException` 恢复中断标记；已取消则跳过全部回调；回调自身抛错仅记 System.err（不杀 EDT、不影响另一回调）。
- 不耦合 AstLoading/AstProgressOverlay——对接是文档约定的使用模式（见 §5）。

## 3. 校验与错误

- 构造参数 `< 0` 抛 IAE；`> Integer.MAX_VALUE`（Timer int 上限）抛 IAE；`call(null)` / `run(null, …)` 抛 IAE。
- 命名与消息风格对齐 V5 数值契约（如 "delayMs must be >= 0"）。

## 4. 自检方案（`java -ea`，有界真实等待）

- Debouncer：30ms 档——连发 3 次仅最后一次执行；`cancel()` 后不执行；`isPending()` 状态翻转。轮询等待上限 2s（10ms 步进）。
- Throttler：60ms 档——首调立即执行；冷却内 B、C 两调，B 永不执行、C 恰在窗末补执行一次；0ms 直通档。
- AsyncTasks：CountDownLatch（5s 上限）——成功回值、异常解包（原始类型+消息）、默认失败路径不崩、null IAE、取消后回调被跳过；回调内记录 EDT 断言。
- 等待均为有界轮询，不引入 Thread.sleep 硬等语义（轮询是自检的测量手段，非实现）。

## 5. 与加载组件的对接约定（文档，不做代码耦合）

```java
Handle h = AstProgressOverlay.install(panel);
AsyncTasks.run(() -> loadLots(),
    rows -> { tableModel.replace(rows); h.remove(); },
    e  -> { AstMessage.error("加载失败"); h.remove(); });
```

写入 `docs/framework/async-and-throttle.md`（新页，含 README.md 索引行），AstLoading.wrap 同理。

## 6. 构建集成

- build.bat **动态收集 src 全部 .java**（无需 SOURCES 清单），但自检列表硬编码——三个类各加一行 `%JRUN%` 检查（插在 PaintingHelper 附近，仿既有块式样）。
- run-checks.bat：同样插入 3 项检查，并把全部 `[N/121]` 标签重编号为 `[N/124]`（字节安全 python 单命令，计划给出；预期恰 124 个标签）。汇总 `TOTAL` 本就动态。

## 7. 明确不做（YAGNI）

线程池暴露/可插拔执行器、Rx 式组合、WeakReference 自动清理、节流 leading-only 模式、AsyncTasks 进度通知（`publish/process`）——出现真实需求再议。
