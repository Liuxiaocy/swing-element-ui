# P1-A 实时性基础设施实施计划（Debouncer / Throttler / AsyncTasks）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 库级统一三类 MES 高频基础设施：trailing 防抖、leading+trailing 节流、EDT 安全异步任务封装（SwingWorker），含框架使用文档。

**Architecture:** 三个小而完整的工具类——防抖/节流用单个非重复 `javax.swing.Timer` 状态机（非动画延时，AstTooltip 同类先例，不涉 AnimationClock），节流的冷却用纯状态标志表达（不用墙钟，免疫系统时钟回跳）；AsyncTasks 用 `SwingWorker.done()` 保证回调必在 EDT，异常解包为原始异常。全部 final 类 + 私有构造或工厂静态方法，javadoc 风格对齐 `ChartExportUtil`（中文、线程约定、用途）。

**Tech Stack:** Java 8 Swing（`javax.swing.Timer` / `SwingWorker`，均零依赖 JDK 自带）。

**Spec:** `docs/superpowers/specs/2026-09-23-realtime-infra-design.md`（§1-7；本计划的裁权来源）

## Global Constraints

- 零第三方依赖，JDK 8 语法；回调风格用 lambda（规范 §3.1 惯例）。
- 校验消息对齐 V5 数值契约（"delayMs must be >= 0 and <= Integer.MAX_VALUE" 等）。
- 新文件仅 3 个：`src/org/swelement/framework/util/Debouncer.java`、`.../Throttler.java`、`src/org/swelement/framework/AsyncTasks.java`（包路径勘正：现工具包即 `framework.util`）。
- build.bat **动态收集 src 全部 .java**（无需 SOURCES 清单），但两个脚本的自检列表硬编码——T1 建立脚本改法，T2/T3 各加自己的块。
- run-checks.bat 标签重编号用**字节安全 python 单命令**（bat 内含 GBK 中文，禁用文本模式重写）；若环境无 python → BLOCKED 上报。
- 自检等待全部为**有界轮询**（10ms 步进、2-5s 上限），禁止无界等待。
- 行号锚为 2026-09-23 快照（main@87ed974），执行以内容锚为准。
- 每任务一提交；门禁：任务内快速编译（`javac -encoding UTF-8` + JDK8 绝对路径，同前两计划）+ 提交前 `cmd //c build.bat`，T4 收尾 `cmd //c run-checks.bat`。

## File Structure

- Create: `src/org/swelement/framework/util/Debouncer.java`（T1）
- Create: `src/org/swelement/framework/util/Throttler.java`（T2）
- Create: `src/org/swelement/framework/AsyncTasks.java`（T3）
- Modify: `build.bat`（T1 插 3 个自检块）
- Modify: `run-checks.bat`（T1 插 3 项检查 + 标签 /121→/124 重编号；T2/T3 各插 1 块——注意 T1 一次性插入三个类的块会让 T2/T3 无脚本改动，**改为 T1 只插 Debouncer 块并重编号 /122；T2 插 Throttler 块重编号 /123；T3 插 AsyncTasks 块重编号 /124**——每任务脚本自洽、门禁数字逐步推进，与既有计数推进纪律同构）
- Modify: `docs/framework/async-and-throttle.md`（T4 新页）+ `docs/framework/README.md`（索引行）
- Modify: `CHANGELOG.md`（T4）

---

### Task 1: Debouncer + 脚本自检项（121→122）

**Files:**
- Create: `src/org/swelement/framework/util/Debouncer.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Consumes: `javax.swing.Timer`（线程安全文档化）。
- Produces（T4 文档消费）: `Debouncer(long delayMs)`；`void call(Runnable action)`；`void cancel()`；`boolean isPending()`。

- [ ] **Step 1: 写类与自检（RED = 编译失败"找不到符号 Debouncer"）**

`src/org/swelement/framework/util/Debouncer.java` 完整内容：

```java
package org.swelement.framework.util;

import javax.swing.Timer;

/**
 * 防抖器（trailing edge）：连续触发只执行最后一次——每次 {@link #call} 重置延时，
 * 安静 {@code delayMs} 后在 EDT 执行最后一个动作，此前未决动作被丢弃。
 * 典型用途：搜索框输入停顿后查询、窗口 resize 结束后重算、高频设备事件收敛后刷新。
 * <p>
 * 机制：单个非重复 {@link Timer} + {@code restart()}（非动画延时——不走 AnimationClock，
 * 与 AstTooltip 显示延时同类）。冷却语义不读墙钟。
 * </p>
 * <p>
 * 线程约定：在 <b>EDT</b> 上调用（Timer 回调天然在 EDT；{@code pending} 为 volatile，
 * 跨线程轮询 {@link #isPending()} 可见）。持有者销毁时务必 {@link #cancel()}（Timer 持有本类引用）。
 * </p>
 */
public final class Debouncer {
    private final long delayMs;
    private final Timer timer;
    private volatile Runnable pending;

    /**
     * 构造防抖器。
     *
     * @param delayMs 安静期毫秒数（[0, Integer.MAX_VALUE]；0 = 立即语义，仍异步在 EDT 执行）
     */
    public Debouncer(long delayMs) {
        if (delayMs < 0 || delayMs > Integer.MAX_VALUE)
            throw new IllegalArgumentException("delayMs must be >= 0 and <= Integer.MAX_VALUE");
        this.delayMs = delayMs;
        timer = new Timer((int) delayMs, e -> {
            Runnable r = pending;
            pending = null;
            if (r != null) r.run();
        });
        timer.setRepeats(false);
    }

    /** 提交动作：重置计时，安静 {@code delayMs} 后在 EDT 执行（此前未决动作被丢弃）。 */
    public void call(Runnable action) {
        if (action == null) throw new IllegalArgumentException("action must not be null");
        pending = action;
        timer.restart();
    }

    /** 取消未决动作（无未决时为空操作）。持有者销毁时调用。 */
    public void cancel() {
        pending = null;
        timer.stop();
    }

    /** 是否有未决动作。 */
    public boolean isPending() {
        return pending != null || timer.isRunning();
    }

    /** 自检：防抖收敛 / 取消 / 0ms 档 / 校验（有界真实等待，30ms 档）。 */
    static void selfCheck() {
        final int[] fired = {0};
        final String[] last = {null};
        Debouncer d = new Debouncer(30);
        d.call(() -> { fired[0]++; last[0] = "A"; });
        d.call(() -> { fired[0]++; last[0] = "B"; });
        d.call(() -> { fired[0]++; last[0] = "C"; });
        assert d.isPending() : "pending after call";
        awaitSettled(d);
        assert fired[0] == 1 && "C".equals(last[0])
                : "trailing edge: only last fires, fired=" + fired[0] + " last=" + last[0];

        Debouncer d2 = new Debouncer(30);
        d2.call(() -> fired[0]++);
        d2.cancel();
        assert !d2.isPending() : "cancel clears pending";

        Debouncer d3 = new Debouncer(0);
        d3.call(() -> fired[0]++);
        awaitSettled(d3);

        boolean threw = false;
        try { new Debouncer(-1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "negative delay rejected";
        threw = false;
        try { d3.call(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null action rejected";
        assert fired[0] == 2 : "cancel suppressed its action, total=" + fired[0];
        System.out.println("Debouncer self-check OK");
    }

    /** 有界等待未决清空（10ms 步进，2s 上限）。 */
    private static void awaitSettled(Debouncer d) {
        long deadline = System.currentTimeMillis() + 2000;
        while (d.isPending() && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        assert !d.isPending() : "settled within 2s";
    }

    /** main：跑自检。 */
    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 运行快速循环确认 RED→GREEN**

Run（首次类不存在，先确认 RED）:
`"/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.framework.util.Debouncer`
Expected: `ClassNotFoundException: ...Debouncer`（RED）
然后写入文件并编译运行:
`"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out src/org/swelement/framework/util/Debouncer.java && "/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.framework.util.Debouncer`
Expected: `Debouncer self-check OK`（GREEN；有界真实等待 ~120ms 属正常）

- [ ] **Step 3: build.bat 插自检块**

读 `build.bat` 中 PaintingHelper 块（约 L55：`echo --- PaintingHelper self-check ---` / `"%JRUN%" ...` / `if %ERRORLEVEL% NEQ 0 (...)`）确认现场三行式样，紧随其后插入同构三行（类名换 Debouncer、FQCN 为 `org.swelement.framework.util.Debouncer`）。

- [ ] **Step 4: run-checks.bat 插检查项并重编号 /121→/122**

在 `echo [17/121] Checking PaintingHelper...` 块（echo + `"%JRUN%" ... || set /a FAILED+=1` 两行式样）之后插入：

```bat
echo [18/122] Checking Debouncer...
"%JRUN%" -ea -cp out org.swelement.framework.util.Debouncer || set /a FAILED+=1
```

然后字节安全重编号（bat 含 GBK 中文，禁止文本模式重写）：

```bash
python -c "
import re
p = 'run-checks.bat'
data = open(p, 'rb').read()
c = [0]
def sub(m):
    c[0] += 1
    return b'[%d/122]' % c[0]
data = re.sub(rb'\[[0-9]+/121\]', sub, data)
open(p, 'wb').write(data)
print('renumbered:', c[0])
"
```

Expected: `renumbered: 122`；`grep -ac "/121]" run-checks.bat` → 0；`grep -ac "/122]" run-checks.bat` → 122。
若无 python → BLOCKED 上报。

- [ ] **Step 5: 门禁 + 提交**

Run: `cmd //c build.bat` → exit 0（日志含 Debouncer 块 OK）；`cmd //c run-checks.bat` → `ALL 122 CHECKS PASSED`

```bash
git add src/org/swelement/framework/util/Debouncer.java build.bat run-checks.bat
git commit -m "feat(infra): Debouncer 防抖器——trailing 边沿/EDT 回调/有界自检（P1-A）"
```

---

### Task 2: Throttler + 脚本自检项（122→123）

**Files:**
- Create: `src/org/swelement/framework/util/Throttler.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces: `Throttler(long minIntervalMs)`；`void call(Runnable action)`；`boolean isCooldown()`；`void cancel()`。

- [ ] **Step 1: RED**——同 T1 Step 2 首半（`ClassNotFoundException`）。

- [ ] **Step 2: 写类与自检（GREEN）**

`src/org/swelement/framework/util/Throttler.java` 完整内容：

```java
package org.swelement.framework.util;

import javax.swing.Timer;

/**
 * 节流器（leading + trailing）：首调立即执行并开启冷却窗；窗内后续调用被抑制，
 * 仅最后一个在窗末补执行（作为新的 leading 重开窗口）——持续事件流每 {@code minIntervalMs}
 * 恰好执行一次，且最新值不丢。典型用途：设备秒级数据刷 UI、拖动实时预览。
 * <p>
 * 时间基：冷却由 {@link Timer} 状态机表达（{@code cooledDown} 标志 + 定长延时），
 * 不读墙钟，免疫系统时钟回跳。0ms = 直通（无冷却窗）。
 * </p>
 * <p>
 * 线程约定：在 <b>EDT</b> 上调用；持有者销毁时务必 {@link #cancel()}。
 * </p>
 */
public final class Throttler {
    private final long minIntervalMs;
    private final Timer timer;
    private volatile boolean cooledDown = true;
    private volatile Runnable trailing;

    /**
     * 构造节流器。
     *
     * @param minIntervalMs 最小执行间隔毫秒数（[0, Integer.MAX_VALUE]；0 = 直通）
     */
    public Throttler(long minIntervalMs) {
        if (minIntervalMs < 0 || minIntervalMs > Integer.MAX_VALUE)
            throw new IllegalArgumentException("minIntervalMs must be >= 0 and <= Integer.MAX_VALUE");
        this.minIntervalMs = minIntervalMs;
        timer = new Timer(minIntervalMs == 0 ? 1 : (int) minIntervalMs, e -> fireTrailing());
        timer.setRepeats(false);
    }

    /** 提交动作：冷却结束 → 立即执行；冷却期内 → 仅保留最后一个待窗末补执行。 */
    public void call(Runnable action) {
        if (action == null) throw new IllegalArgumentException("action must not be null");
        if (cooledDown) {
            fireLeading(action);
        } else {
            trailing = action;
        }
    }

    /** 是否处于冷却窗内（true = 后续调用被抑制、仅保留最后一个）。 */
    public boolean isCooldown() {
        return !cooledDown;
    }

    /** 取消冷却与未决补执行。 */
    public void cancel() {
        trailing = null;
        cooledDown = true;
        timer.stop();
    }

    private void fireLeading(Runnable action) {
        action.run();
        if (minIntervalMs == 0) return; // 0 = 直通
        cooledDown = false;
        timer.setDelay((int) minIntervalMs);
        timer.restart();
    }

    private void fireTrailing() {
        cooledDown = true;
        Runnable r = trailing;
        trailing = null;
        if (r != null) call(r); // 补执行 = 新的 leading（窗口重开）
    }

    /** 自检：leading 立即 / trailing 只留最后一个并重开窗口 / 0ms 直通 / 校验（60ms 档，有界等待）。 */
    static void selfCheck() {
        final java.util.List<String> log = new java.util.ArrayList<String>();
        Throttler t = new Throttler(60);
        t.call(() -> log.add("A")); // leading：立即
        assert t.isCooldown() : "cooldown after leading";
        t.call(() -> log.add("B")); // 抑制，将被 C 覆盖
        t.call(() -> log.add("C")); // trailing 待补
        assert log.equals(java.util.Arrays.asList("A"))
                : "leading fired immediately, log=" + log;
        long deadline = System.currentTimeMillis() + 2000;
        while (t.isCooldown() && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        assert log.equals(java.util.Arrays.asList("A", "C"))
                : "trailing keeps last only, log=" + log;
        t.call(() -> log.add("D")); // trailing 窗口已重开并走完：此时应再次 leading
        assert log.equals(java.util.Arrays.asList("A", "C", "D"))
                : "settled state: next call is leading, log=" + log;
        t.cancel();
        assert !t.isCooldown() : "cancel ends cooldown";

        final int[] n = {0};
        Throttler t0 = new Throttler(0); // 0ms 直通
        t0.call(() -> n[0]++);
        t0.call(() -> n[0]++);
        assert n[0] == 2 && !t0.isCooldown() : "0ms pass-through";

        boolean threw = false;
        try { new Throttler(-1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "negative interval rejected";
        threw = false;
        try { t0.call(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null action rejected";
        System.out.println("Throttler self-check OK");
    }

    /** main：跑自检。 */
    public static void main(String[] args) { selfCheck(); }
}
```

⚠️ 时序备注（实现者须理解而非照抄）：trailing 补执行会**重开冷却窗**，首个轮询循环会等到第二个窗口走完（~120ms）才退出，此时断言 `[A, C]` 成立；紧接的 `call(D)` 是新窗口的 leading。若轮询在 EDT 瞬态（cooledDown 短暂 true）多转一圈，属正常，最终态断言不受影响。

- [ ] **Step 3: 脚本块 + 重编号 /122→/123**

build.bat：Debouncer 块后插 Throttler 三行式块。run-checks.bat：Debouncer 检查后插 `echo [NN/123] Checking Throttler...` + `"%JRUN%" ... || set /a FAILED+=1`，然后同 T1 的 python 命令（把 `/122`→`/123`、`b'[%d/123]'`），Expected `renumbered: 123`。

- [ ] **Step 4: 门禁 + 提交**

`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 123 CHECKS PASSED`

```bash
git add src/org/swelement/framework/util/Throttler.java build.bat run-checks.bat
git commit -m "feat(infra): Throttler 节流器——leading+trailing/状态机冷却（P1-A）"
```

---

### Task 3: AsyncTasks + 脚本自检项（123→124）

**Files:**
- Create: `src/org/swelement/framework/AsyncTasks.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T4 文档消费）:
  - `AsyncTasks.run(AsyncTasks.BackgroundTask<T>, AsyncTasks.SuccessCallback<T>)` → `SwingWorker<T, Void>`
  - `AsyncTasks.run(BackgroundTask<T>, SuccessCallback<T>, AsyncTasks.FailureCallback)` → `SwingWorker<T, Void>`
  - 接口：`BackgroundTask<T> { T run() throws Exception; }`、`SuccessCallback<T> { void onSuccess(T result); }`、`FailureCallback { void onFailure(Exception e); }`

- [ ] **Step 1: RED**——同前（ClassNotFoundException）。

- [ ] **Step 2: 写类与自检（GREEN）**

`src/org/swelement/framework/AsyncTasks.java` 完整内容：

```java
package org.swelement.framework;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingWorker;

/**
 * EDT 安全异步任务：后台线程执行 {@link BackgroundTask}，结果/异常统一回 EDT 调用回调。
 * 基于 {@link SwingWorker}；返回 worker 供调用方 {@code cancel(true)}（取消后回调被跳过）。
 * 典型用途：MES 页面后台取数/查询/导出——与 AstProgressOverlay/AstLoading 的对接模式见
 * {@code docs/framework/async-and-throttle.md}（文档约定，不做代码耦合）。
 * <p>
 * 保证：回调必在 <b>EDT</b>；异常解包为原始异常（去 {@code ExecutionException} 壳）；
 * {@code InterruptedException} 恢复中断标记；回调自身抛错仅记 System.err（不杀 EDT、不影响另一回调）。
 * 默认失败处理 = System.err 打印堆栈（库内无日志框架的既有口径）。
 * </p>
 */
public final class AsyncTasks {
    private AsyncTasks() {
    }

    /** 后台任务：在工作线程执行（可抛异常）；实现不得触碰 Swing 组件。 */
    public interface BackgroundTask<T> {
        /** 在工作线程执行。 */
        T run() throws Exception;
    }

    /** 成功回调：在 EDT 执行。 */
    public interface SuccessCallback<T> {
        /** 在 EDT 执行。 */
        void onSuccess(T result);
    }

    /** 失败回调：在 EDT 执行，收原始异常。 */
    public interface FailureCallback {
        /** 在 EDT 执行。 */
        void onFailure(Exception e);
    }

    private static final FailureCallback DEFAULT_FAILURE = new FailureCallback() {
        @Override
        public void onFailure(Exception e) {
            System.err.println("AsyncTasks: background task failed");
            e.printStackTrace();
        }
    };

    /**
     * 执行异步任务（默认失败处理 = System.err 打印堆栈）。
     *
     * @param task       后台任务（非 null）
     * @param onSuccess  成功回调（非 null，EDT）
     * @return 已启动的 worker（可 {@code cancel(true)}；取消后回调被跳过）
     */
    public static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess) {
        return run(task, onSuccess, DEFAULT_FAILURE);
    }

    /**
     * 执行异步任务（显式失败回调）。
     *
     * @param task       后台任务（非 null）
     * @param onSuccess  成功回调（非 null，EDT）
     * @param onFailure  失败回调（非 null，EDT，收原始异常）
     * @return 已启动的 worker
     */
    public static <T> SwingWorker<T, Void> run(BackgroundTask<T> task, SuccessCallback<T> onSuccess,
            FailureCallback onFailure) {
        if (task == null || onSuccess == null || onFailure == null)
            throw new IllegalArgumentException("task/callback must not be null");
        SwingWorker<T, Void> worker = new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.run();
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    T result = get();
                    safely(() -> onSuccess.onSuccess(result));
                } catch (ExecutionException e) {
                    Exception cause = e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
                    safely(() -> onFailure.onFailure(cause));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    safely(() -> onFailure.onFailure(e));
                } catch (java.util.concurrent.CancellationException e) {
                    // cancel 与 done 的竞态：静默跳过
                }
            }
        };
        worker.execute();
        return worker;
    }

    private static void safely(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            System.err.println("AsyncTasks: callback threw");
            e.printStackTrace();
        }
    }

    /** 自检：成功回值/EDT、异常解包、默认失败不崩、取消跳过回调、null 校验（CountDownLatch 5s 上限）。 */
    static void selfCheck() {
        // 成功路径：回值 + EDT 回调
        final CountDownLatch done1 = new CountDownLatch(1);
        final Integer[] got = {null};
        final boolean[] onEdt = {false};
        SwingWorker<Integer, Void> w = AsyncTasks.run(() -> 42, r -> {
            onEdt[0] = javax.swing.SwingUtilities.isEventDispatchThread();
            got[0] = r;
            done1.countDown();
        });
        assert w != null : "worker returned";
        await(done1);
        assert got[0] != null && got[0] == 42 : "success result, got " + got[0];
        assert onEdt[0] : "callback on EDT";

        // 失败路径：原始异常解包
        final CountDownLatch done2 = new CountDownLatch(1);
        final Exception[] err = {null};
        AsyncTasks.run(() -> {
            throw new IllegalStateException("boom");
        }, r -> done2.countDown(), e -> {
            err[0] = e;
            done2.countDown();
        });
        await(done2);
        assert err[0] instanceof IllegalStateException && "boom".equals(err[0].getMessage())
                : "unwrapped original exception, got " + err[0];

        // 默认失败路径（System.err）不崩、worker 完成
        SwingWorker<Integer, Void> w3 = AsyncTasks.run(() -> {
            throw new RuntimeException("silent");
        }, r -> {
        });
        awaitDone(w3);
        assert w3.isDone() : "default-failure worker settles";

        // 取消：回调被跳过
        final CountDownLatch never = new CountDownLatch(1);
        final boolean[] invoked = {false};
        SwingWorker<Integer, Void> w4 = AsyncTasks.run(() -> {
            Thread.sleep(200);
            return 1;
        }, r -> {
            invoked[0] = true;
            never.countDown();
        }, e -> {
            invoked[0] = true;
            never.countDown();
        });
        w4.cancel(true);
        awaitDone(w4);
        try {
            Thread.sleep(50); // 给潜在误回调留窗口
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        assert !invoked[0] : "cancelled task must not invoke callbacks";

        // null 校验
        boolean threw = false;
        try {
            AsyncTasks.run(null, r -> {
            });
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null task rejected";
        System.out.println("AsyncTasks self-check OK");
    }

    private static void await(CountDownLatch latch) {
        try {
            assert latch.await(5, TimeUnit.SECONDS) : "callback within 5s";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            assert false : "interrupted while awaiting callback";
        }
    }

    private static void awaitDone(SwingWorker<?, ?> w) {
        long deadline = System.currentTimeMillis() + 5000;
        while (!w.isDone() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** main：跑自检。 */
    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 3: 脚本块 + 重编号 /123→/124**

build.bat：Throttler 块后插 AsyncTasks 三行式块（FQCN `org.swelement.framework.AsyncTasks`）。run-checks.bat：Throttler 检查后插块，python 命令 `/123`→`/124`、`b'[%d/124]'`，Expected `renumbered: 124`。

- [ ] **Step 4: 门禁 + 提交**

`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 124 CHECKS PASSED`

```bash
git add src/org/swelement/framework/AsyncTasks.java build.bat run-checks.bat
git commit -m "feat(infra): AsyncTasks EDT 安全异步任务——SwingWorker 封装/异常解包（P1-A）"
```

---

### Task 4: 框架文档页 + README 索引 + CHANGELOG + 全量门禁

**Files:**
- Create: `docs/framework/async-and-throttle.md`
- Modify: `docs/framework/README.md`、`CHANGELOG.md`

- [ ] **Step 1: 新页 `docs/framework/async-and-throttle.md`**

先读 `docs/framework/custom-component.md` 与 `getting-started.md` 掌握现有页结构/片段约定（DocSnippetCheck 会真实编译片段、检查链接）。内容结构：
1. 标题"异步与节流（MES 实时场景）"；2. 三个类各一节：API 表 + 可编译示例（直接 new + call/run，类型签名与 T1-T3 逐字一致）；3. **与加载组件对接**（spec §5 的 AstProgressOverlay 模式 + AstLoading 同理——片段里出现的 Ast* API 必须真实存在，写前核对 AstLoading/AstProgressOverlay 当前签名）；4. 线程约定一节（EDT、回调保证、cancel 生命周期）。

- [ ] **Step 2: README.md 索引行**

在 `docs/framework/README.md` 的页面索引列表（L86-89 附近）追加一行，格式照抄既有行：

```markdown
- [异步与节流](async-and-throttle.md) - Debouncer 防抖、Throttler 节流、AsyncTasks 异步任务（MES 实时场景）
```

- [ ] **Step 3: CHANGELOG**

先读 CHANGELOG.md 确认 [未发布] 小节结构，追加：

```markdown
- 实时性基础设施（P1-A）：新增 framework.util.Debouncer（trailing 防抖）/ Throttler（leading+trailing 节流，状态机冷却不读墙钟）与 framework.AsyncTasks（SwingWorker 封装——后台执行、回调必在 EDT、异常解包、可取消）；docs/framework 新增《异步与节流》页（含 AstProgressOverlay/AstLoading 对接模式）。自检 121→124 项。
```

- [ ] **Step 4: 全量门禁**

Run: `cmd //c run-checks.bat` → `FAILED=0`（新页片段真实编译 + README 链接检查）

- [ ] **Step 5: 提交**

```bash
git add docs/framework/async-and-throttle.md docs/framework/README.md CHANGELOG.md
git commit -m "docs(framework): 异步与节流页——Debouncer/Throttler/AsyncTasks 用法与加载组件对接（P1-A）"
```

## 验收标准（整计划）

1. 三个新类 API 与 spec §2 逐字一致；校验（负数/超 int/null）全部 IAE。
2. 自检 121→124 逐步推进（每任务门禁数字与脚本一致）；全部有界等待（≤5s）。
3. run-checks.bat 全绿（含新文档页片段编译与链接检查）；build.bat 全绿（新类自检块在位）。
4. 文档页存在、被 README 索引、片段可编译；CHANGELOG 条目准确。
5. 每任务一提交，T1-T3 触及文件严格限定（类 + 两脚本），T4 触及三文档。
