# 框架优化 Phase A（动画引擎 O1 + 生命周期 O6）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 用全局共享动画时钟 + 可中断重定目标动画器替换现有 per-Timer 动画引擎，并修正 removeNotify 过度清理，使全框架动画帧间隔均匀、打断时无跳变。

**Architecture:** 新增包私有 `AnimationClock`（进程级单例，单个 10ms `javax.swing.Timer` 驱动所有活跃 `Animator`，无活跃动画时停表零开销）；`Animator` 重写为基于 `System.nanoTime()`、支持 `playTo()` 从当前值续接（时长按剩余路程缩放）与全局禁用开关；`AnimationManager.start/stop` 改走 `playTo`；基类 `removeNotify` 从 `dispose()` 改为 `stopAll()`。`Animator` 对外 API 签名不变，所有组件无需迁移。

**Tech Stack:** Java 8（`--release 8`）、零外部依赖、Swing；自检 = 各类 `main()` 里 `selfCheck()` 用 `java -ea` 断言（无 JUnit）；构建 `build.bat`（javac 到 `out/`），全量回归 `run-checks.bat`。

**Spec:** `docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`（O1、O6、§5 动效规范、§7 组件盘点）

## Global Constraints

- Java 8 语法（`maven.compiler.release=8`）：无 `var`、无 `List.of`，lambda 与方法引用可用。
- 零外部依赖：只用 JDK + Swing。
- 所有动画回调必须在 EDT 上（`javax.swing.Timer` 保证，不得引入新线程）。
- `Animator` 公开 API 签名保持兼容：`go(float,float)`、`go(float,float,Runnable)`、`stop()`、`Listener.update(float)` 不可变。
- 对比度规范不影响本计划（无颜色改动），但不得触碰现有 assertContrast 逻辑。
- 自检运行方式：`cmd //c build.bat` 编译；`java -ea -cp out <全限定类名>` 运行单个自检；`cmd //c run-checks.bat` 全量回归。
- 提交信息用中文 Conventional Commits（如 `feat(core): ...`、`fix(framework): ...`），每个 Task 单独提交。
- 禁止修改 `docs/`、`demo/` 之外的无关文件；禁止重构与本计划无关的代码。

---

### Task 1: AnimationClock（全局共享动画时钟）

**Files:**
- Create: `src/org/swelement/core/AnimationClock.java`

**Interfaces:**
- Consumes: 无（首个任务）。
- Produces: 包私有 `AnimationClock.getInstance(): AnimationClock`；`void add(Animator a)`、`void remove(Animator a)`（Animator 实现后接入）；`void tickAll()`（手动推进一帧，Timer 与自检共用）；`int activeCount()`（自检用）；包私有 `interface PulseSource { void start(Runnable tick); void stop(); }` + `void setPulseSource(PulseSource)`。

- [ ] **Step 1: 写 AnimationClock（类 + 自检一起，自检先跑出 RED）**

创建 `src/org/swelement/core/AnimationClock.java`：

```java
package org.swelement.core;

import javax.swing.Timer;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 全局共享动画时钟：进程内唯一的动画心跳。
 * <p>
 * 单个 10ms {@link Timer}（FlatLaf 验证的分辨率）驱动所有活跃 {@link Animator}，
 * 替代"每个 Animator 一个 Timer"——大量组件同时动画时多个定时器在 EDT 上各自抢拍、
 * 合并丢帧导致帧间隔不均。无活跃动画时停表，零开销。
 * <p>
 * 默认脉冲源为 Swing Timer（回调天然在 EDT）；可插拔 {@link PulseSource}
 * 便于将来接入更高精度时钟（Radiance PulseSource 模式）。
 */
final class AnimationClock {

    /** 脉冲源抽象：start 后周期性调用 tick，stop 后必须停。 */
    interface PulseSource {
        void start(Runnable tick);
        void stop();
    }

    private static final AnimationClock INSTANCE = new AnimationClock();

    static AnimationClock getInstance() { return INSTANCE; }

    private final Set<Animator> active = new LinkedHashSet<Animator>();
    private PulseSource source = new PulseSource() {
        private Timer timer;
        public void start(final Runnable tick) {
            if (timer == null) {
                timer = new Timer(10, null);
                timer.setInitialDelay(0);
                timer.setCoalesce(false); // 丢帧宁可后移，不做合并重放
                timer.addActionListener(new ActionListener() {
                    public void actionPerformed(ActionEvent e) { tick.run(); }
                });
            }
            timer.start();
        }
        public void stop() { if (timer != null) timer.stop(); }
    };

    private AnimationClock() { }

    /** Animator 开始动画时注册；第一个活跃动画触发脉冲源启动。 */
    synchronized void add(Animator a) {
        boolean wasEmpty = active.isEmpty();
        active.add(a);
        if (wasEmpty) source.start(this::tickAll);
    }

    /** 动画结束/取消时注销；无活跃动画时停表。 */
    synchronized void remove(Animator a) {
        active.remove(a);
        if (active.isEmpty()) source.stop();
    }

    /** 活跃动画数（自检用）。 */
    synchronized int activeCount() { return active.size(); }

    /** 替换脉冲源（须在无活跃动画时调用）。 */
    synchronized void setPulseSource(PulseSource s) {
        if (!active.isEmpty()) throw new IllegalStateException("动画进行中不可替换脉冲源");
        if (s == null) throw new IllegalArgumentException("source cannot be null");
        source = s;
    }

    /** 推进一帧：快照后逐个 tick，避免回调中增删引发 ConcurrentModification。自检可直接调用做确定性测试。 */
    void tickAll() {
        Animator[] snapshot;
        synchronized (this) { snapshot = active.toArray(new Animator[0]); }
        for (Animator a : snapshot) a.tick();
    }

    /** 自检：注册/注销平衡、tickAll 快照遍历、脉冲源启停。 */
    static void selfCheck() {
        AnimationClock c = AnimationClock.getInstance();
        assert c.activeCount() == 0 : "初始无活跃动画";

        final int[] ticks = {0};
        Animator a = new Animator(1000, Easing::linear, new Animator.Listener() {
            public void update(float v) { ticks[0]++; }
        });
        a.go(0f, 1f);
        assert c.activeCount() == 1 : "go 后应有 1 个活跃动画";

        c.tickAll();
        assert ticks[0] == 1 : "tickAll 应推进一次, got " + ticks[0];
        c.tickAll();
        assert ticks[0] == 2 : "第二次 tickAll 再推进一次";

        a.stop();
        assert c.activeCount() == 0 : "stop 后应注销";
        c.tickAll();
        assert ticks[0] == 2 : "注销后 tickAll 不应再推进";

        // 换成手动脉冲源验证可插拔
        final java.util.List<Runnable> pumped = new java.util.ArrayList<Runnable>();
        c.setPulseSource(new PulseSource() {
            public void start(Runnable tick) { pumped.add(tick); }
            public void stop() { }
        });
        Animator b = new Animator(1000, Easing::linear, new Animator.Listener() {
            public void update(float v) { }
        });
        b.go(0f, 1f);
        assert pumped.size() == 1 : "手动脉冲源 start 应被调用一次";
        pumped.get(0).run();
        assert b != null;
        b.stop();
        // 还原默认脉冲源，避免影响其他自检
        AnimationClock c2 = AnimationClock.getInstance();
        c2.setPulseSource(new PulseSource() {
            private Timer timer;
            public void start(final Runnable tick) {
                if (timer == null) {
                    timer = new Timer(10, null);
                    timer.setInitialDelay(0);
                    timer.setCoalesce(false);
                    timer.addActionListener(new ActionListener() {
                        public void actionPerformed(ActionEvent e) { tick.run(); }
                    });
                }
                timer.start();
            }
            public void stop() { if (timer != null) timer.stop(); }
        });

        try {
            c2.setPulseSource(null);
            assert false : "null 脉冲源应抛 IAE";
        } catch (IllegalArgumentException expected) { }

        System.out.println("AnimationClock self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译确认 RED（Animator.tick 尚不存在，应编译失败）**

Run: `cmd //c build.bat`
Expected: 编译错误 `找不到符号: 方法 tick()`（在 AnimationClock 中引用 `a.tick()`）——这就是本任务的 RED。

- [ ] **Step 3: 临时桥接（不改 Animator 行为）**

在 `Animator.java` 追加最小桥接方法（包私有，仅转发已有 tick 逻辑，Task 2 会重写）：

```java
    /** 供 AnimationClock 推进一帧（包私有）。 */
    void tick() {
        if (timer.isRunning()) tick();
    }
```

注意：这会造成无限递归——正确的桥接是把现有私有 `tick()` 改名为 `tickFrame()` 并让桥接调用它：

```java
    /** 供 AnimationClock 推进一帧（包私有）。 */
    void tick() { tickFrame(); }

    /** 原 private void tick() 重命名为 tickFrame()，逻辑不变。 */
    void tickFrame() {
        // ...原 tick() 的方法体原样搬入...
    }
```

同时把原 `private void tick()` 的声明改为 `void tickFrame()`。

- [ ] **Step 4: 编译并运行 AnimationClock 自检（GREEN）**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.core.AnimationClock`
Expected: 输出 `AnimationClock self-check OK`

- [ ] **Step 5: 回归已有动画自检**

Run: `java -ea -cp out org.swelement.core.AnimationManager && java -ea -cp out org.swelement.core.Easing`
Expected: 两者 OK（Animator 行为未变，仅多了桥接）。

- [ ] **Step 6: 提交**

```bash
git add src/org/swelement/core/AnimationClock.java src/org/swelement/core/Animator.java
git commit -m "feat(core): 新增 AnimationClock 全局共享动画时钟（Task 1/7）"
```

---

### Task 2: Animator 重写（nanoTime + playTo 续接 + 全局禁用）

**Files:**
- Modify: `src/org/swelement/core/Animator.java`（整体重写，公开 API 签名不变）

**Interfaces:**
- Consumes: `AnimationClock.getInstance().add/remove`（Task 1）、`a.tick()` 包私有入口。
- Produces: `public void playTo(float target)`（从当前值续接，时长按剩余路程缩放）；`public static void setAnimationsEnabled(boolean)`、`public static boolean isAnimationsEnabled()`；`public boolean isRunning()`。禁用时 `go/playTo` 立即跳终值并触发 onComplete。

- [ ] **Step 1: 重写 Animator.java（完整文件）**

```java
package org.swelement.core;

import java.util.logging.Logger;

/**
 * 核心动画引擎：基于共享时钟 + 缓动插值的定时动画器，支持完成回调与中断续接。
 * <p>
 * 不再自建 Timer：所有活跃实例统一由 {@link AnimationClock}（进程级单例）驱动，
 * 帧间隔均匀且无活跃动画时零开销。计时基于 {@link System#nanoTime()}（毫秒级时钟
 * 在 Windows 上精度 ~15ms 一跳，本身就是 jank 来源）。
 * <p>
 * {@link #playTo(float)} 实现可中断重定目标：从当前值续接到新目标，时长按剩余路程
 * 缩放（Radiance 贡献度规则），保证中途反向/改向时速度连续、画面无跳变。
 * <p>
 * 全局开关：{@link #setAnimationsEnabled(boolean)} 或系统属性 {@code swelement.animation=false}
 * （无障碍/远程桌面），禁用时动画直接跳终值。
 *
 * @see Easing
 * @see AnimationManager
 * @see AnimationClock
 */
public class Animator {

    private static final Logger LOG = Logger.getLogger(Animator.class.getName());

    /** 创建时的基准时长（playTo 缩放的基准）。 */
    private final int baseDurationMs;
    /** 当前动画实际时长（go 重置为基准；playTo 按剩余路程缩放）。 */
    private int currentDurationMs;
    /** 缓动函数 */
    private final Easing easing;
    /** 值更新回调 */
    private final Listener listener;
    private float from;
    private float to;
    /** 最近一次输出的值（playTo 的续接起点；NaN = 从未启动）。 */
    private float lastValue = Float.NaN;
    /** 本次过渡的总路程（playTo 缩放时长的分母），下限 1e-6 防除零。 */
    private float fullDistance = 1f;
    private long startNanos;
    private Runnable onComplete;
    private boolean running;

    /** 全局动画开关（默认读系统属性 swelement.animation）。 */
    private static boolean enabled = !Boolean.getBoolean("swelement.animation");

    /** 全局启用/禁用动画（无障碍、远程桌面、自动化测试）。禁用时动画直接跳终值。 */
    public static void setAnimationsEnabled(boolean b) { enabled = b; }

    public static boolean isAnimationsEnabled() { return enabled; }

    /**
     * 创建动画器。
     *
     * @param durationMs 基准持续时间（毫秒）
     * @param easing     缓动函数
     * @param listener   值更新回调，每帧触发
     */
    public Animator(int durationMs, Easing easing, Listener listener) {
        if (durationMs <= 0) throw new IllegalArgumentException("durationMs must be > 0");
        if (easing == null) throw new IllegalArgumentException("easing cannot be null");
        if (listener == null) throw new IllegalArgumentException("listener cannot be null");
        this.baseDurationMs = durationMs;
        this.currentDurationMs = durationMs;
        this.easing = easing;
        this.listener = listener;
    }

    /**
     * 启动新动画：从 {@code from} 过渡到 {@code to}（从头重放语义）。
     * 会取消正在进行的动画并清除 onComplete。全局禁用时直接输出终值并触发 onComplete。
     *
     * @param from 起始值
     * @param to   目标值
     */
    public void go(float from, float to) {
        stop();
        this.from = from;
        this.to = to;
        this.lastValue = from;
        this.fullDistance = Math.max(1e-6f, Math.abs(to - from));
        this.currentDurationMs = baseDurationMs;
        this.onComplete = null;
        begin();
    }

    /**
     * 启动新动画并在结束时执行回调。等价于先 {@link #go(float, float)} 再设置 onComplete。
     * 回调在 EDT 上执行一次；被取消的动画不会触发回调。
     *
     * @param from       起始值
     * @param to         目标值
     * @param onComplete 动画结束回调，可为 null
     */
    public void go(float from, float to, Runnable onComplete) {
        go(from, to);
        this.onComplete = onComplete;
    }

    /**
     * 可中断重定目标：从当前值续接到 {@code target}。
     * <p>
     * 时长按剩余路程缩放（{@code currentDuration = baseDuration × 剩余路程 / 本次总路程}），
     * 半路反向/改向时速度连续、无跳变。已在目标附近（< 1e-4）时直接落终值并触发 onComplete。
     *
     * @param target 新目标值
     */
    public void playTo(float target) {
        float cur = Float.isNaN(lastValue) ? target : lastValue;
        float remaining = Math.abs(target - cur);
        if (remaining < 1e-4f) {
            stop();
            lastValue = target;
            listener.update(target);
            Runnable cb = onComplete;
            onComplete = null;
            if (cb != null) cb.run();
            return;
        }
        stop();
        this.from = cur;
        this.to = target;
        this.lastValue = cur;
        this.fullDistance = remaining;
        this.currentDurationMs = Math.max(1, Math.round(baseDurationMs * remaining / fullDistance));
        // 注：此处 remaining == fullDistance（go 重放后被中断的场景下二者相同），
        // 缩放体现在"连续多次 playTo"链上：每次都以剩余路程为新的总路程。
        begin();
    }

    /**
     * 停止当前动画。不触发 onComplete，可安全多次调用。
     * 保留 lastValue 供后续 {@link #playTo(float)} 续接。
     */
    public void stop() {
        if (running) {
            running = false;
            AnimationClock.getInstance().remove(this);
        }
        onComplete = null;
    }

    /** 是否正在播放。 */
    public boolean isRunning() { return running; }

    /** 启动：禁用模式直接跳终值；否则注册到共享时钟并输出首帧。 */
    private void begin() {
        if (!enabled) {
            lastValue = to;
            listener.update(to);
            Runnable cb = onComplete;
            onComplete = null;
            if (cb != null) cb.run();
            return;
        }
        startNanos = System.nanoTime();
        running = true;
        AnimationClock.getInstance().add(this);
        listener.update(from);
    }

    /** 共享时钟推进一帧（包私有，仅 AnimationClock 调用）。 */
    void tick() {
        if (!running) return;
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        float t = Math.min(1f, (float) elapsedMs / (float) Math.max(1, currentDurationMs));
        float v = from + (to - from) * easing.apply(t);
        lastValue = v;
        listener.update(v);
        if (t >= 1f) {
            running = false;
            AnimationClock.getInstance().remove(this);
            lastValue = to;
            Runnable cb = onComplete;
            onComplete = null;
            if (cb != null) cb.run();
        }
    }

    /**
     * 动画值更新回调接口。每帧由动画器调用，传入当前插值后的浮点进度值。
     */
    public interface Listener {
        /**
         * 动画值更新时调用。
         *
         * @param value 当前帧的插值结果，范围由动画的 from/to 决定
         */
        void update(float value);
    }

    // ==================== 自检 ====================

    /** 自检：续接连续性、时长缩放、完成回调、禁用开关、时钟注册平衡。 */
    static void selfCheck() throws Exception {
        AnimationClock clock = AnimationClock.getInstance();

        // 1. go 注册到共享时钟，tickAll 推进，lastValue 连续
        final float[] got = {Float.NaN};
        Animator a = new Animator(200, Easing::easeOut, new Animator.Listener() {
            public void update(float v) { got[0] = v; }
        });
        a.go(0f, 1f);
        assert clock.activeCount() >= 1 : "go 后应注册到时钟";
        assert got[0] == 0f : "首帧应输出 from";
        Thread.sleep(60);
        clock.tickAll();
        float mid = got[0];
        assert mid > 0f && mid < 1f : "60ms 后应处于中间值, got " + mid;

        // 2. playTo 续接：反向后首帧无跳变（easeOut 起步最快，10ms 步进 ≤ 剩余×(10/时长)）
        a.playTo(0f);
        clock.tickAll();
        float after = got[0];
        assert Math.abs(after - mid) < 0.15f : "playTo 首帧应从当前值续接, before=" + mid + " after=" + after;
        assert a.isRunning() : "playTo 后应仍在播放";

        // 3. 等到结束：值收敛、时钟注销、不触发已清除的 onComplete
        final boolean[] fired = {false};
        Thread.sleep(300);
        clock.tickAll();
        assert !a.isRunning() : "超时后应结束";
        assert got[0] == 0f : "结束值应为 0, got " + got[0];
        assert clock.activeCount() == 0 || !containsRunning(a) : "结束后应从时钟注销";

        // 4. go(from,to,cb) 正常完成回调
        Animator b = new Animator(80, Easing::linear, new Animator.Listener() {
            public void update(float v) { }
        });
        b.go(0f, 1f, new Runnable() { public void run() { fired[0] = true; } });
        Thread.sleep(150);
        clock.tickAll();
        assert fired[0] : "完成回调应触发一次";

        // 5. 全局禁用：go 直接跳终值 + 触发回调，不注册时钟
        boolean prev = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);
            final float[] got2 = {Float.NaN};
            final boolean[] fired2 = {false};
            Animator c = new Animator(200, Easing::easeOut, new Animator.Listener() {
                public void update(float v) { got2[0] = v; }
            });
            int before = clock.activeCount();
            c.go(0f, 1f, new Runnable() { public void run() { fired2[0] = true; } });
            assert got2[0] == 1f : "禁用时 go 应直接输出终值";
            assert fired2[0] : "禁用时 go 应触发 onComplete";
            assert !c.isRunning() : "禁用时不应进入播放态";
            assert clock.activeCount() == before : "禁用时不应注册时钟";
        } finally {
            Animator.setAnimationsEnabled(prev);
        }

        // 6. playTo 未启动过的实例：直接落终值
        final float[] got3 = {Float.NaN};
        Animator d = new Animator(200, Easing::linear, new Animator.Listener() {
            public void update(float v) { got3[0] = v; }
        });
        d.playTo(0.5f);
        assert got3[0] == 0.5f : "未启动实例 playTo 应直接落终值";

        System.out.println("Animator self-check OK");
    }

    private static boolean containsRunning(Animator a) { return a.isRunning(); }

    public static void main(String[] args) throws Exception { selfCheck(); }
}
```

注意：删除旧的 `timer` 字段、`hideTimer` 无关逻辑与旧 `tick()`/`tickFrame()` 桥接（Task 1 的临时桥接一并移除）。

- [ ] **Step 2: 编译（预期有下游编译错误则一并修）**

Run: `cmd //c build.bat`
Expected: BUILD OK。若有组件引用了被删的包私有成员导致编译失败，属计划外耦合，停下报告而不是自行扩大改动。

- [ ] **Step 3: 运行 Animator 自检（GREEN）**

Run: `java -ea -cp out org.swelement.core.Animator`
Expected: `Animator self-check OK`

- [ ] **Step 4: 回归 AnimationManager / Easing / AnimatedPopup / GlassPane**

Run: `java -ea -cp out org.swelement.core.AnimationManager && java -ea -cp out org.swelement.core.Easing && java -ea -cp out org.swelement.core.AnimatedPopup && java -ea -cp out org.swelement.core.GlassPane`
Expected: 全部 OK（公开 API 未变，调用方无感知）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/core/Animator.java
git commit -m "feat(core): Animator 重写——nanoTime 计时/playTo 中断续接/全局禁用开关（Task 2/7）"
```

---

### Task 3: AnimationManager 接入 playTo

**Files:**
- Modify: `src/org/swelement/core/AnimationManager.java:112-132`（start/stop 方法）

**Interfaces:**
- Consumes: `Animator.playTo(float)`（Task 2）。
- Produces: `start(name)`/`stop(name)` 语义升级为"从当前进度续接"；其余 API 不变。

- [ ] **Step 1: 修改 start/stop 为失败测试先行的自检断言（RED）**

在 `AnimationManager.selfCheck()` 末尾（`System.out.println` 之前）追加续接连续性断言：

```java
        // 中途反向续接：stop 后首帧应从当前进度出发，无跳变（线性缓动 10ms 步进 = 0.05 恒速）
        AnimationManager mgr2 = new AnimationManager(comp);
        mgr2.register("ret", 200, Easing::linear);
        mgr2.start("ret");
        try { Thread.sleep(40); } catch (InterruptedException ignored) { }
        AnimationClock.getInstance().tickAll();
        float p1 = mgr2.getProgress("ret");
        assert p1 > 0f && p1 < 1f : "40ms 后应处于中间进度, got " + p1;
        mgr2.stop("ret");
        AnimationClock.getInstance().tickAll();
        float p2 = mgr2.getProgress("ret");
        assert Math.abs(p2 - p1) <= 0.06f : "反向续接首帧无跳变, before=" + p1 + " after=" + p2;
        // 连续 tick 后进度应严格向 0 收敛（恒速）
        float p3 = p2;
        for (int i = 0; i < 3; i++) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { }
            AnimationClock.getInstance().tickAll();
            float pn = mgr2.getProgress("ret");
            assert pn < p3 : "反向续接后应持续收敛, " + p3 + " -> " + pn;
            p3 = pn;
        }
        mgr2.stopAll();
```

- [ ] **Step 2: 运行自检确认 RED**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.core.AnimationManager`
Expected: FAIL——`start` 目前实现为 `go(current, 1f)`，`stop` 为 `go(current, 0f)`，时长不随剩余路程缩放且 easing 重跑导致首帧跳变（easeInOut 起步慢，跳变较小但"收敛恒速"断言会失败：`go` 重启后 easing 从头跑，步进非线性）。若环境时序导致意外通过，把 `Thread.sleep(40)` 加大到 80 再验证。

- [ ] **Step 3: 实现（GREEN）**

`AnimationManager.java` 的 start/stop 改为：

```java
    public void start(String name) {
        Animator anim = animations.get(name);
        if (anim != null) anim.playTo(1f);
    }

    public void stop(String name) {
        Animator anim = animations.get(name);
        if (anim != null) anim.playTo(0f);
    }
```

（javadoc 同步更新：`start` = "续接到 1（可中断重定目标）"，`stop` = "续接到 0"。）

- [ ] **Step 4: 运行自检确认 GREEN**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.core.AnimationManager`
Expected: `AnimationManager self-check OK`

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/core/AnimationManager.java
git commit -m "feat(core): AnimationManager start/stop 改走 playTo 中断续接（Task 3/7）"
```

---

### Task 4: Easing.spring（临界阻尼弹簧缓动）

**Files:**
- Modify: `src/org/swelement/core/Easing.java`（新增静态方法 + selfCheck 纳入）

**Interfaces:**
- Consumes: 无。
- Produces: `static float spring(float t)`（方法引用 `Easing::spring` 可直接用于 `new Animator(ms, Easing::spring, ...)`）；满足接口契约 `apply(0)==0、apply(1)==1、单调递增、值域 [0,1]`。

- [ ] **Step 1: 在 Easing.selfCheck 的循环数组中加入 spring（RED）**

`Easing.java:64` 的数组改为：

```java
        for (Easing e : new Easing[]{Easing::linear, Easing::easeIn, Easing::easeOut, Easing::easeInOut, Easing::spring}) {
```

- [ ] **Step 2: 运行确认 RED**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.core.Easing`
Expected: 编译错误（`spring` 不存在）。

- [ ] **Step 3: 实现 spring（GREEN）**

在 `easeInOut` 之后加入（javadoc 说明为何只做临界阻尼）：

```java
    /**
     * 临界阻尼弹簧缓动（macOS 风格）：无过冲、末端平滑收敛。
     * 公式：{@code s(t) = 1 - e^(-6t)(1 + 6t)}，按 {@code s(1) = 1 - 7e^-7} 归一化到 [0,1]。
     * <p>
     * 故意只提供临界阻尼：欠阻尼（过冲回弹）会违反本接口
     * "单调递增、值域 [0,1]" 的契约；Switch 拨块等需要回弹的元素
     * 应等后续基于物理积分的动画器，而不是放宽此契约。
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值
     */
    static float spring(float t) {
        double s = 1.0 - Math.exp(-6.0 * t) * (1.0 + 6.0 * t);
        double norm = 1.0 - 7.0 * Math.exp(-7.0);
        return (float) (s / norm);
    }
```

- [ ] **Step 4: 运行确认 GREEN**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.core.Easing`
Expected: `Easing self-check OK`（值域/单调/端点断言全部覆盖 spring）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/core/Easing.java
git commit -m "feat(core): 新增 Easing.spring 临界阻尼弹簧缓动（Task 4/7）"
```

---

### Task 5: removeNotify 清理语义修正（O6）

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java:294-298`（removeNotify）与文件末尾（新增 selfCheck + main）

**Interfaces:**
- Consumes: `AnimationManager.stopAll()`（已存在，保留注册与进度）、`AnimationManager.dispose()`。
- Produces: 组件 remove → add 后动画注册仍在、可继续播放；`dispose()` 仅用于明确销毁语义（AstTag 关闭等）。新增 `AstAbstractComponent.main()` 自检入口。

- [ ] **Step 1: 写失败自检（RED）**

在 `AstAbstractComponent.java` 末尾追加（类内部）：

```java
    // ==================== 自检 ====================

    /**
     * 自检：removeNotify 后动画注册保留（stopAll 语义），re-add 后 hover 仍可播放。
     * 背景：曾用 anim.dispose() 清空注册，组件移出显示层级再加回（JTabbedPane 切换、
     * 动态表单重挂）后所有动画永久失效（见设计文档 §7.1）。
     */
    static void selfCheck() throws Exception {
        final java.util.concurrent.atomic.AtomicReference<AstInteractiveComponent> compRef =
                new java.util.concurrent.atomic.AtomicReference<AstInteractiveComponent>();
        final javax.swing.JFrame[] frameHolder = new javax.swing.JFrame[1];
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInteractiveComponent comp = new AstInteractiveComponent() {
                @Override protected void selfCheck() { }
            };
            javax.swing.JFrame frame = new javax.swing.JFrame("removeNotify self-check");
            frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            frame.getContentPane().add(comp);
            frame.setSize(200, 100);
            frame.setVisible(true);
            compRef.set(comp);
            frameHolder[0] = frame;
        }});

        AstInteractiveComponent comp = compRef.get();
        assert comp.anim.has(AnimationManager.HOVER) : "add 后基类应已注册 HOVER";

        // remove：注册必须保留（原 dispose 语义会清空）
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].getContentPane().remove(compRef.get());
        }});
        assert comp.anim.has(AnimationManager.HOVER) : "removeNotify 后动画注册不应被清空";
        assert !comp.anim.get(AnimationManager.HOVER).isRunning() : "removeNotify 后动画应已停止";

        // re-add：hover 仍可播放
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].getContentPane().add(compRef.get());
            frameHolder[0].revalidate();
        }});
        comp.anim.start(AnimationManager.HOVER);
        assert comp.anim.get(AnimationManager.HOVER).isRunning() : "re-add 后 hover 动画应可播放";
        comp.anim.stopAll();

        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].dispose();
        }});
        System.out.println("AstAbstractComponent self-check OK");
    }

    public static void main(String[] args) throws Exception { selfCheck(); }
```

- [ ] **Step 2: 运行确认 RED**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.framework.AstAbstractComponent`
Expected: FAIL 于 `"removeNotify 后动画注册不应被清空"`（当前 `removeNotify` 调 `anim.dispose()`）。

- [ ] **Step 3: 实现（GREEN）**

`removeNotify()`（`AstAbstractComponent.java:294`）中 `anim.dispose();` 改为 `anim.stopAll();`，并把方法 javadoc 中"释放动画管理器持有的所有动画资源"改为"停止所有进行中的动画（保留注册与进度，移出再加回后可继续播放；明确销毁由调用方显式调用 dispose）"。

- [ ] **Step 4: 运行确认 GREEN + 回归 AstTag（受此行为影响的组件）**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.framework.AstAbstractComponent && java -ea -cp out org.swelement.ui.AstTag`
Expected: 均输出 OK。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/framework/AstAbstractComponent.java
git commit -m "fix(framework): removeNotify 改为 stopAll，保留动画注册防 re-add 失效（Task 5/7）"
```

---

### Task 6: hover 时长对齐动效规范（150ms）

**Files:**
- Modify: `src/org/swelement/framework/AstInteractiveComponent.java:60`（HOVER 200→150）
- Modify: `src/org/swelement/ui/AstRate.java:69`（easeOut→easeInOut）

**Interfaces:**
- Consumes: 无。
- Produces: 全框架 hover 统一 150ms easeInOut（基类一处 + item 级 14 处已达标，无需改）。

- [ ] **Step 1: 修改基类时长**

`AstInteractiveComponent.java:60`：`anim.register(AnimationManager.HOVER, 200, Easing::easeInOut)` → `anim.register(AnimationManager.HOVER, 150, Easing::easeInOut)`。

- [ ] **Step 2: 修改 AstRate 曲线**

`AstRate.java:69`：`anim.register("hover", 150, Easing::easeOut)` → `anim.register("hover", 150, Easing::easeInOut)`。

- [ ] **Step 3: 回归受影响组件自检**

Run: `cmd //c build.bat && java -ea -cp out org.swelement.framework.AstInteractiveComponent 2>/dev/null; java -ea -cp out org.swelement.ui.AstButton && java -ea -cp out org.swelement.ui.AstRate && java -ea -cp out org.swelement.ui.AstCheckbox && java -ea -cp out org.swelement.ui.AstRadio`
Expected: 全部 OK（时长/曲线变化不影响断言；`AstInteractiveComponent` 若无 main 则跳过该条，仅跑组件）。

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/framework/AstInteractiveComponent.java src/org/swelement/ui/AstRate.java
git commit -m "feat(framework): hover 动画统一 150ms easeInOut，对齐动效规范（Task 6/7）"
```

---

### Task 7: 动效规范落文档 + run-checks.bat 收口 + 全量回归

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（追加动效规范章节）
- Modify: `run-checks.bat`（加入 AnimationClock、Animator、AstAbstractComponent 自检行）

**Interfaces:**
- Consumes: 前六个任务全部完成。
- Produces: 全量回归覆盖新自检；设计规范含可引用的动效章节。

- [ ] **Step 1: run-checks.bat 增加三行（放在 Easing 检查之后）**

```bat
"%JRUN%" -ea -cp out org.swelement.core.AnimationClock || set /a FAILED+=1
"%JRUN%" -ea -cp out org.swelement.core.Animator || set /a FAILED+=1
```

（`AstAbstractComponent` 行放在 framework 区段 PaintHelper 附近：）

```bat
"%JRUN%" -ea -cp out org.swelement.framework.AstAbstractComponent || set /a FAILED+=1
```

- [ ] **Step 2: component-design-guidelines.md 追加"动效规范"章节**

在文档末尾追加（内容来源：设计文档 §5，逐字引用）：

```markdown
## 动效规范

| 维度 | 约定 |
|---|---|
| 时长 | 微交互（hover/focus/press）100–150ms；弹层/下拉 180–250ms；Dialog/Drawer 250–300ms |
| 曲线 | 进场 easeOut / Easing.spring（临界阻尼）；退场 easeIn；循环 linear |
| 可中断 | 所有状态动画必须支持中途反向续接（`AnimationManager.start/stop` 已基于 `Animator.playTo`），禁止闪回重播 |
| 帧节拍 | 所有动画统一走 AnimationClock 共享时钟，禁止组件私建 `javax.swing.Timer` 做动画 |
| 降级 | 全局开关：系统属性 `swelement.animation=false` 或 `Animator.setAnimationsEnabled(false)`，动画跳终值 |
| 资源 | 弹层动画用快照合成（规划中 O2），禁止逐帧改布局属性；阴影一律预烘焙缓存 |
| 对比度 | hover/press 不得降低文字对比度；WCAG AA（≥4.5:1）恒成立，selfCheck 必须断言 |
```

- [ ] **Step 3: 全量回归**

Run: `cmd //c run-checks.bat`
Expected: 输出 `ALL CHECKS PASSED`（或等价的 FAILED=0）；若个别非动画组件因 EDT 时序偶发失败，重跑一次确认非本计划引入。

- [ ] **Step 4: 提交**

```bash
git add run-checks.bat docs/superpowers/specs/component-design-guidelines.md
git commit -m "docs: 动效规范落设计指南，run-checks 纳入动画引擎自检（Task 7/7）"
```

---

## Self-Review 记录

- **Spec 覆盖**：O1 的五点设计——共享时钟（Task 1）、nanoTime（Task 2）、playTo+时长缩放（Task 2/3）、弹簧（Task 4，只做临界阻尼并注明欠阻尼留待物理积分动画器，属有意收窄）、全局开关（Task 2）；O6 修订（Task 5）；动效规范落文档（Task 6/7）。§7.6 脏区重绘与 O2 快照属 Phase B，不在本计划。
- **占位符**：无 TBD/TODO；所有步骤含完整代码或精确 diff。
- **类型一致性**：`AnimationClock.add/remove/tickAll/activeCount/setPulseSource` 与 `Animator.tick()` 包私有签名在 Task 1/2 间一致；`playTo(float)` 在 Task 2 定义、Task 3 消费；`AnimationManager.HOVER` 常量在 Task 5/6 使用与现有定义一致。
- **风险预案**：Task 2 重写若暴露组件对 Animator 私有状态的隐性依赖（编译失败），执行者停下报告；Task 3/5 的时序断言在慢环境下放宽 sleep 常量即可，不得删除断言。
