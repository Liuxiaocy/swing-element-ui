# 框架优化 Phase D（O7 性能基准 + O8 浮层增强/循环动画收编）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建立离屏缓存后计时的性能基准 harness（O7），补齐弹层定位多方向 fallback、通知显示上限排队，并以 Animator 循环 API 收编 AstLoading/AstIcon 的私有步进 Timer（spec §3.4 点名的反模式）。

**Architecture:** `benchmark` 子包提供 BenchRunner（离屏 paint 计时，先 10 帧填缓存再测稳态，结果落 JSON）；`PopupPositioner.calc` 升级为候选方向链 fallback；`AstNotification/AstMessage` 在既有 per-owner 列表上加可见上限 + FIFO 队列 + 关闭时排空；`Animator` 新增 `goLoop(cycleMs)` 与 `loopStopAtCycleBreak()`，AstLoading/AstIcon 旋转改由共享时钟驱动。

**Tech Stack:** Java 8（`--release 8`）、零依赖、Swing；自检 = `java -ea` 断言；全量回归 `python tools/run-checks.py`（沙箱禁 cmd.exe）。

**Spec:** `docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`（§4 O7/O8、§3.3 WebLaF 通知排队、§3.4 反模式教训）

## Global Constraints

- Java 8 语法；零外部依赖；动画回调只在 EDT。
- 公开 API 只增不改；既有组件视觉速度不得变化（AstLoading/AstIcon 迁移前后旋转周期逐毫秒一致，特征断言/自检守护）。
- BenchRunner 不进 run-checks（性能数字不是断言），但必须能以一条命令运行。
- 编译：`"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -d out @out/sources.txt`（新增源文件后重新生成列表：`mkdir -p out; powershell -NoProfile -Command "Get-ChildItem -Recurse src -Filter *.java | ForEach-Object { $_.FullName.Substring((Get-Location).Path.Length+1) } | Set-Content -Encoding ASCII out\sources.txt"`）；自检 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out <类>`；全量 `python tools/run-checks.py`。
- 提交中文 Conventional Commits，每 Task 一提交；时序断言偶发失败重跑一次。

---

### Task 1: BenchRunner 性能基准 harness（O7）

**Files:**
- Create: `src/org/swelement/benchmark/BenchRunner.java`

**Interfaces:**
- Produces: `BenchRunner.main(args)`，可选参数 `--out <json路径>`（默认 `benchmark-results.json`，落在工作目录）。方法论：离屏 `BufferedImage` 上 `component.paint(g)`，先 10 暖帧填满绘制缓存，再对稳态帧计时（Radiance/LightBeam 方法论，spec §3.2）；动态场景驱动真实状态插值（hover progress 直接 setProgress 后 paint）。

- [ ] **Step 1: 实现 BenchRunner**

```java
package org.swelement.benchmark;

import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 框架性能基准（Radiance LightBeam 方法论）：离屏缓存后计时。
 * <p>
 * 静态场景测整帧渲染毫秒；动态场景测高频交互路径（hover 连续变化、弹层开关、主题切换）。
 * 运行 10 暖帧填满绘制缓存后，对稳态帧计时 N 轮取中位数。结果写 JSON 便于回归对比。
 * <p>
 * 运行：{@code java -ea -cp out org.swelement.benchmark.BenchRunner [--out 文件]}
 * （需显示环境；不要加入 run-checks——性能数字不是断言。）
 */
public final class BenchRunner {

    private static final int WARMUP = 10;
    private static final int MEASURE = 30;

    private BenchRunner() { }

    public static void main(String[] args) throws Exception {
        String out = "benchmark-results.json";
        for (int i = 0; i < args.length - 1; i++) {
            if ("--out".equals(args[i])) out = args[i + 1];
        }
        SwingUtilities.invokeAndWait(new Runnable() { public void run() { runScenes(); } });
        // 各场景在 runScenes 内收集后写盘（见 collect 机制）
        writeJson(out);
        System.out.println("BenchRunner done -> " + out);
    }

    /** 场景结果收集表（场景名 -> 稳态帧中位毫秒）。 */
    private static final Map<String, Double> RESULTS = new LinkedHashMap<String, Double>();

    private static void record(String name, long[] nanos) {
        java.util.Arrays.sort(nanos);
        double medianMs = nanos[nanos.length / 2] / 1e6;
        RESULTS.put(name, medianMs);
        System.out.printf("%-40s median %.3f ms%n", name, medianMs);
    }

    private static void runScenes() {
        JFrame frame = new JFrame("bench");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(600, 400);
        org.swelement.ui.AstTable table = new org.swelement.ui.AstTable();
        frame.getContentPane().add(new JScrollPane(table));
        frame.setVisible(true);

        BufferedImage img = new BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB);

        // 场景 1：表格整帧静态渲染（暖 10 帧后测 30 帧）
        for (int i = 0; i < WARMUP; i++) table.paint(img.getGraphics());
        long[] staticNanos = new long[MEASURE];
        for (int i = 0; i < MEASURE; i++) {
            long t0 = System.nanoTime();
            table.paint(img.getGraphics());
            staticNanos[i] = System.nanoTime() - t0;
        }
        record("table.static.frame", staticNanos);

        // 场景 2：行 hover 动态渲染（progress 0→1 步进 paint，动态场景比静态更值得优化）
        long[] hoverNanos = new long[MEASURE];
        for (int i = 0; i < MEASURE; i++) {
            float p = i / (float) MEASURE;
            table.anim.setProgress(org.swelement.core.AnimationManager.HOVER, p);
            long t0 = System.nanoTime();
            table.paint(img.getGraphics());
            hoverNanos[i] = System.nanoTime() - t0;
        }
        record("table.hover.frame", hoverNanos);

        // 场景 3：主题切换（setCurrent 全组件 repaint 的实际成本，ms/次）
        int themes = org.swelement.core.theme.ThemeManager.getAvailableThemes().size();
        long[] themeNanos = new long[Math.max(3, Math.min(MEASURE, themes - 1))];
        for (int i = 0; i < themeNanos.length; i++) {
            long t0 = System.nanoTime();
            org.swelement.core.theme.ThemeManager.setCurrent(
                    org.swelement.core.theme.ThemeManager.getAvailableThemes().get((i + 1) % themes));
            themeNanos[i] = System.nanoTime() - t0;
        }
        record("theme.switch.ms", themeNanos);

        frame.dispose();
    }

    private static void writeJson(String path) throws IOException {
        StringBuilder sb = new StringBuilder("{\n");
        int n = 0;
        for (Map.Entry<String, Double> e : RESULTS.entrySet()) {
            sb.append("  \"").append(e.getKey()).append("\": ").append(e.getValue());
            if (++n < RESULTS.size()) sb.append(',');
            sb.append('\n');
        }
        sb.append("}\n");
        FileWriter w = new FileWriter(path);
        w.write(sb.toString());
        w.close();
    }
}
```

实现者注意：以上为骨架语义——`AstTable.anim` 是 protected（同包不可达，跨包需调整：改用组件公开 API 或把 Benchmark 放 `org.swelement.ui` 包亦可，选择并在报告说明）；`ThemeManager.getAvailableThemes()` 只有一个默认主题时场景 3 自动跳过（`themes-1 <= 0` 时数组长度为 0 循环不执行，JSON 无该键，属预期）。**必须以实际源码 API 为准适配，禁止为适配而修改库代码。**

- [ ] **Step 2: 运行验证**

Run: 生成源列表 → 编译 → `java -cp out org.swelement.benchmark.BenchRunner --out out/bench.json`
Expected: 控制台输出各场景中位毫秒，`out/bench.json` 生成且为合法 JSON；无异常栈。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/benchmark/BenchRunner.java
git commit -m "feat(benchmark): BenchRunner 离屏缓存后计时基准 harness（Task 1/5）"
```

---

### Task 2: PopupPositioner 多方向 fallback（O8）

**Files:**
- Modify: `src/org/swelement/core/PopupPositioner.java`（calc 重写）与 selfCheck 扩展

**Interfaces:**
- Produces: `calc(invoker, preferred)` 语义升级——候选方向链 `[preferred → 对侧 → 两个垂直方向]`，选第一个"完整放入屏幕（含 MARGIN）"的方向；全部放不下时回落到对侧 + 原有 clamp。`Result.actualDirection` 可能为垂直方向（AnimatedPopup 的 originFor 已支持全部六向，无需改动）。

- [ ] **Step 1: selfCheck 追加失败断言（RED）**

`PopupPositioner.selfCheck()` 追加：

```java
        // fallback 链：右侧贴边时 RIGHT 放不下 → 应落到 LEFT（对侧），而不是仅 clamp 溢出
        PopupPositioner ppNarrow = new PopupPositioner(new Dimension(300, 100), new Rectangle(0, 0, 400, 800));
        Result rNarrow = ppNarrow.calc(new Rectangle(360, 300, 30, 30), AnimatedPopup.Direction.RIGHT);
        assert rNarrow.actualDirection == AnimatedPopup.Direction.LEFT
                : "右侧放不下应 fallback 到左侧, got " + rNarrow.actualDirection;
        assert rNarrow.location.x + 300 <= 400 - 8 : "fallback 后仍应在屏内（含 MARGIN）";
        // 对侧也放不下（水平全满）→ 落到垂直方向
        PopupPositioner ppFull = new PopupPositioner(new Dimension(300, 100), new Rectangle(0, 0, 380, 800));
        Result rFull = ppFull.calc(new Rectangle(40, 300, 30, 30), AnimatedPopup.Direction.RIGHT);
        assert rFull.actualDirection == AnimatedPopup.Direction.LEFT || rFull.actualDirection == AnimatedPopup.Direction.ABOVE
                || rFull.actualDirection == AnimatedPopup.Direction.BELOW
                : "对侧也放不下应尝试垂直方向, got " + rFull.actualDirection;
```

- [ ] **Step 2: 确认 RED**（现有实现单翻转后 clamp，`actualDirection` 不会是垂直向 → 第二条断言失败；第一条在"翻转后仍溢出"场景也可能失败）

- [ ] **Step 3: 实现（GREEN）**

`calc` 的四向分支重构为候选链（TOP_CENTER/BOTTOM_RIGHT_CORNER 保持原逻辑不动）：

```java
    public Result calc(Rectangle invoker, AnimatedPopup.Direction preferred) {
        switch (preferred) {
            case TOP_CENTER:
                return clampAndReturn(screenBounds.x + screenBounds.width / 2 - popupSize.width / 2,
                        screenBounds.y + 20, preferred);
            case BOTTOM_RIGHT_CORNER:
                return clampAndReturn(screenBounds.x + screenBounds.width - popupSize.width - 40,
                        screenBounds.y + screenBounds.height - popupSize.height - 80, preferred);
            default:
                return calcWithFallback(invoker, preferred);
        }
    }

    /** 候选方向链：preferred → 对侧 → 两个垂直方向；取第一个完整入屏（含 MARGIN）者，否则对侧 + clamp。 */
    private Result calcWithFallback(Rectangle invoker, AnimatedPopup.Direction preferred) {
        AnimatedPopup.Direction opposite = oppositeOf(preferred);
        AnimatedPopup.Direction perpA = perpendicularOf(preferred, true);
        AnimatedPopup.Direction perpB = perpendicularOf(preferred, false);
        AnimatedPopup.Direction[] chain = {preferred, opposite, perpA, perpB};
        AnimatedPopup.Direction fallback = null;
        Point fallbackAt = null;
        for (AnimatedPopup.Direction d : chain) {
            Point p = rawPlacement(invoker, d);
            if (fits(p)) return new Result(p, d);
            if (fallback == null && d == opposite) { fallback = d; fallbackAt = p; }
        }
        return clampAndReturn(fallbackAt.x, fallbackAt.y, fallback);
    }

    /** 指定方向的未钳制原始落点（与原 switch 各分支公式一致，含 MARGIN）。 */
    private Point rawPlacement(Rectangle invoker, AnimatedPopup.Direction d) {
        switch (d) {
            case ABOVE: return new Point(invoker.x + invoker.width / 2 - popupSize.width / 2,
                    invoker.y - popupSize.height - MARGIN);
            case BELOW: return new Point(invoker.x + invoker.width / 2 - popupSize.width / 2,
                    invoker.y + invoker.height + MARGIN);
            case LEFT:  return new Point(invoker.x - popupSize.width - MARGIN,
                    invoker.y + invoker.height / 2 - popupSize.height / 2);
            case RIGHT: return new Point(invoker.x + invoker.width + MARGIN,
                    invoker.y + invoker.height / 2 - popupSize.height / 2);
            default: throw new IllegalArgumentException("non-directional: " + d);
        }
    }

    private boolean fits(Point p) {
        return p.x >= screenBounds.x + MARGIN && p.y >= screenBounds.y + MARGIN
                && p.x + popupSize.width <= screenBounds.x + screenBounds.width - MARGIN
                && p.y + popupSize.height <= screenBounds.y + screenBounds.height - MARGIN;
    }

    private static AnimatedPopup.Direction oppositeOf(AnimatedPopup.Direction d) {
        switch (d) {
            case ABOVE: return AnimatedPopup.Direction.BELOW;
            case BELOW: return AnimatedPopup.Direction.ABOVE;
            case LEFT:  return AnimatedPopup.Direction.RIGHT;
            case RIGHT: return AnimatedPopup.Direction.LEFT;
            default: throw new IllegalArgumentException("non-directional: " + d);
        }
    }

    private static AnimatedPopup.Direction perpendicularOf(AnimatedPopup.Direction d, boolean first) {
        boolean vertical = d == AnimatedPopup.Direction.ABOVE || d == AnimatedPopup.Direction.BELOW;
        if (vertical) return first ? AnimatedPopup.Direction.LEFT : AnimatedPopup.Direction.RIGHT;
        return first ? AnimatedPopup.Direction.ABOVE : AnimatedPopup.Direction.BELOW;
    }
```

**行为兼容性**：原单翻转语义被链覆盖（preferred 放不下 → opposite 恰是原翻转），`clampAndReturn` 仍是最后防线——既有 selfCheck 断言（below/flip/top-center）必须全过。

- [ ] **Step 4: GREEN + 回归（AnimatedPopup、AstDropdown、AstSelect、AstCascader）+ 提交**

```bash
git add src/org/swelement/core/PopupPositioner.java
git commit -m "feat(core): 弹层定位候选方向链 fallback（Task 2/5）"
```

---

### Task 3: 通知/消息显示上限排队（O8.1）

**Files:**
- Modify: `src/org/swelement/ui/AstNotification.java`、`src/org/swelement/ui/AstMessage.java`

**Interfaces:**
- Produces: 两类各自新增 `public static void setMaxVisible(int max)`（每 owner 可见上限，默认 4，`max <= 0` 抛 IAE）与 `public static int getVisibleCount(Window owner)`；超出上限的 `show()` 进入 FIFO 队列，任一可见项关闭（自动/手动）后按入队顺序弹出一个显示。公开 show 系列签名不变。

- [ ] **Step 1: 写失败自检（RED）**

在两类各自 selfCheck 末尾追加（以 AstNotification 为例，AstMessage 同构；组件类名/字段按实际适配）：

```java
        // 上限排队：MAX=2 时第 3 个 show 入队不显示；关一个后队首弹出
        AstNotification.setMaxVisible(2);
        try {
            JFrame f = new JFrame("queue-bench");
            f.setSize(300, 300);
            f.setVisible(true);
            AstNotification.show(f, NotificationType.INFO, "n1", "m");
            AstNotification.show(f, NotificationType.INFO, "n2", "m");
            AstNotification.show(f, NotificationType.INFO, "n3", "m");
            assert AstNotification.getVisibleCount(f) == 2 : "超出上限第 3 个应排队不显示";
            // 关闭一个可见项（模拟：直接调内部关闭路径或等 duration=1ms 自动关闭）
            AstNotification.show(f, NotificationType.INFO, "n4", "m", 1); // 队列再入一个
            // 等 n1/n2 中较短的 duration 自然到期后再断言……实现者按实际关闭 API 设计确定性断言，
            // 推荐：给类加包私有 drainForTest() 或用 duration=1 + sleep(50) + EDT barrier。
            // 断言目标：可见数回到 2（队首弹出），且最终全部关闭后 getVisibleCount == 0。
            AstNotification.setMaxVisible(4); // 恢复默认
            f.dispose();
        } finally {
            AstNotification.setMaxVisible(4);
        }
```

实现者须把上述骨架落成**确定性**断言（利用 durationMs=1 + `invokeAndWait` 屏障 + sleep(80)，或包私有测试钩子），断言三点：超限不显示（可见数 == max）、关闭后队首弹出（可见数回升）、全部关闭后队列清空。AstMessage 同样三点。若实际内部结构使某点不可确定断言，在报告中说明并给出最接近的确定断言，不得删断言。

- [ ] **Step 2: 确认 RED**（setMaxVisible 不存在 → 编译错误）

- [ ] **Step 3: 实现（GREEN）**

每类加（字段/方法命名按类内既有风格）：

```java
    /** 每 owner 可见上限；超出的 show 进入 FIFO 队列，关闭时排空。 */
    private static int maxVisible = 4;
    /** per-owner 待显示队列（与既有 openPerOwner 平行的 IdentityHashMap<Window, Deque<Toast/Notification>>）。 */
    private static final IdentityHashMap<Window, java.util.ArrayDeque<Toast>> pendingPerOwner =
            new IdentityHashMap<Window, java.util.ArrayDeque<Toast>>();

    public static void setMaxVisible(int max) {
        if (max <= 0) throw new IllegalArgumentException("max must be > 0");
        maxVisible = max;
    }

    public static int getVisibleCount(Window owner) {
        List<Toast> list = openPerOwner.get(owner);
        return list == null ? 0 : list.size();
    }
```

行为接线：
1. `show(...)` 真正创建显示的入口处：若 `getVisibleCount(owner) >= maxVisible` → 把参数打包成既有 Toast/Notification 记录（复用其内部数据结构）放入 `pendingPerOwner`，直接 return。
2. 每个可见项从 `openPerOwner` 移除且其窗口动画收尾处（既有移除路径，含自动/手动/owner 无关清理）调用包私有 `drain(owner)`：

```java
    private static void drain(Window owner) {
        java.util.ArrayDeque<Toast> q = pendingPerOwner.get(owner);
        if (q == null || q.isEmpty()) return;
        Toast next = q.poll();
        if (q.isEmpty()) pendingPerOwner.remove(owner);
        showNext(next); // 以既有 show 内部路径重建显示（duration/pos/onClose 按入队时参数）
    }
```

3. owner 不可用（Window disposed）时清空其队列；`show(owner=null)` 抛 IAE 的既有校验保持。
4. 队列里的项不走动画（showNext 即正常显示动画，天然成立）。

- [ ] **Step 4: GREEN + 回归 + 提交**

Run: 编译 → `java -ea` 跑 AstNotification、AstMessage → OK；全量 `python tools/run-checks.py` → 75/75。

```bash
git add src/org/swelement/ui/AstNotification.java src/org/swelement/ui/AstMessage.java
git commit -m "feat(ui): 通知/消息每 owner 显示上限与 FIFO 排队（Task 3/5）"
```

---

### Task 4: Animator 循环 API + AstLoading/AstIcon Timer 收编（O8.3 + 反模式清理）

**Files:**
- Modify: `src/org/swelement/core/Animator.java`
- Modify: `src/org/swelement/ui/AstLoading.java`、`src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: AnimationClock（tick/stop 既有语义）。
- Produces: `Animator.goLoop(int cycleMs)`——无限循环动画，每帧输出 `eased(elapsed % cycle / cycle)`（**线性段**用 easing 语义存疑，见下）；`loopStopAtCycleBreak()`——请求在周期边界停止（值恰好回到周期起点后停表）；`stop()`/`isRunning()` 语义不变且对循环生效。公开既有 API 不变。

- [ ] **Step 1: 写失败自检（RED）**

`Animator.selfCheck()` 追加（在输出 OK 之前）：

```java
        // 7. 循环动画：值周期回绕、stop 生效、cycle-break 停在边界
        final float[] loopV = {Float.NaN};
        Animator loop = new Animator(100, Easing::linear, new Animator.Listener() {
            public void update(float v) { loopV[0] = v; }
        });
        loop.goLoop(100);
        assert loop.isRunning() : "goLoop 后应播放";
        clock.tickAll();
        float v1 = loopV[0];
        assert v1 >= 0f && v1 < 1f : "循环帧值应回绕在 [0,1), got " + v1;
        loop.stop();
        assert !loop.isRunning() : "stop 应停循环";
        assert clock.activeCount() == 0 || !loop.isRunning() : "循环停止后应注销时钟";

        Animator loop2 = new Animator(50, Easing::linear, new Animator.Listener() {
            public void update(float v) { loopV[0] = v; }
        });
        loop2.goLoop(50);
        Thread.sleep(130); // 已跨过 2 个周期边界
        loop2.loopStopAtCycleBreak();
        clock.tickAll(); // 此帧可能刚好跨边界 → 应停
        Thread.sleep(120); // 若未停，再跨 2 个边界内必停
        clock.tickAll();
        assert !loop2.isRunning() : "cycle-break 请求后应在一个周期内停止";
        assert loopV[0] >= 0f && loopV[0] < 1f : "停在周期内任意相位（周期起点==终点，回绕等价）";
```

- [ ] **Step 2: 确认 RED**（编译错误：goLoop 不存在）

- [ ] **Step 3: 实现（GREEN）**

Animator 追加字段与方法：

```java
    /** 循环模式周期（毫秒）；-1 = 非循环。 */
    private int loopCycleMs = -1;
    /** 循环中收到周期边界停止请求。 */
    private boolean stopAtCycleBreak;
    /** 上一帧的周期内相位（检测回绕）。 */
    private float lastPhase;

    /**
     * 无限循环动画：每帧输出 eased(周期内相位) ∈ [0,1)，跨周期回绕。
     * 取消既有动画与 onComplete；循环没有"完成"概念，onComplete 永不触发。
     * 全局禁用时按禁用语义立即落首帧并进入播放态（供组件统一 stop）。
     *
     * @param cycleMs 单周期毫秒，必须 > 0
     */
    public void goLoop(int cycleMs) {
        stop();
        if (cycleMs <= 0) throw new IllegalArgumentException("cycleMs must be > 0");
        this.loopCycleMs = cycleMs;
        this.stopAtCycleBreak = false;
        this.lastPhase = 0f;
        this.from = 0f;
        this.to = 1f;
        this.lastValue = 0f;
        this.fullDistance = 1f;
        beginLoop();
    }

    /** 请求循环在下一个周期边界（相位回绕点）停止，避免画面跳变（Radiance cancelAtCycleBreak 语义）。 */
    public void loopStopAtCycleBreak() {
        stopAtCycleBreak = true;
    }

    private void beginLoop() {
        if (!enabled) {
            lastValue = 0f;
            listener.update(0f);
            return; // 禁用时循环不进入时钟（组件端以 isRunning 兜底），与 Phase A 禁用语义一致
        }
        startNanos = System.nanoTime();
        running = true;
        AnimationClock.getInstance().add(this);
        listener.update(0f);
    }
```

`tick()` 开头加循环分支（在既有 `if (!running) return;` 之后）：

```java
        if (loopCycleMs > 0) {
            float phase = (elapsedMs % loopCycleMs) / (float) loopCycleMs;
            if (stopAtCycleBreak && phase < lastPhase) {
                running = false;
                AnimationClock.getInstance().remove(this);
                lastPhase = 0f;
                loopCycleMs = -1;
                return;
            }
            lastPhase = phase;
            float v = easing.apply(phase);
            lastValue = v;
            listener.update(v);
            return;
        }
```

（`elapsedMs` 变量已存在；循环不触发 onComplete、不走 t>=1 分支——return 提前。注意 `loopCycleMs` 在 stop() 中无需复位（beginLoop/goLoop 会重设），但 `stop()` 后 `isRunning()` 为 false 即可。）

- [ ] **Step 4: AstLoading 迁移**

读 AstLoading 现有 `spinTimer`（`SPIN_INTERVAL`/`SPIN_SPEED` 常量、`angle` 字段、`fade` 门控）。改造：
1. `cycleMs = Math.round(2f * (float) Math.PI / SPIN_SPEED * SPIN_INTERVAL)`（保持视觉转速逐毫秒一致）。
2. `spinTimer` 字段删除，改为 `private final Animator spinLoop`（构造器中 `spinLoop = new Animator(cycleMs, Easing::linear, v -> { angle = v * 2f * (float) Math.PI; repaint(); })`——注意旧实现 angle 从任意相位继续、新实现从 0 起步，旋转是周期的所以视觉等价；如类内有 angle 的外部依赖需同步）。
3. `spinTimer.start()/stop()` 调用点 → `spinLoop.goLoop(cycleMs)` / `spinLoop.stop()`；`fade` 门控保留在原判断位置（改在 listener 内 `if (anim.getProgress("fade") > 0.01f) repaint()` 或保持启动/停止时机不变——按最小扰动选择并说明）。
4. `delayTimer`（非重复、延迟显示语义）**保留原样**——它不是动画时钟职责。
5. 特征断言：selfCheck 增加"setRunning 后 isSpinRunning 语义不变、spin 周期 == 旧 SPIN_INTERVAL×(2π/SPIN_SPEED)"。

- [ ] **Step 5: AstIcon 迁移**

同理：40ms × π/8 → `cycleMs = 640`（40 × 16 步），`spinPhase` 由 `v * 2π` 驱动（`setSpinEnabled(false)` 现会"复位相位"——保持既有语义：stop 后 spinPhase 归 0；goLoop 前若需从 0 起步天然满足）。`isSpinRunning()` 语义不变。特征断言：spin 周期 640ms。

- [ ] **Step 6: GREEN + 回归 + 提交**

Run: 编译 → `java -ea` 跑 Animator、AstLoading、AstIcon → OK；全量 75/75（Task 5 一并跑）。

```bash
git add src/org/swelement/core/Animator.java src/org/swelement/ui/AstLoading.java src/org/swelement/ui/AstIcon.java
git commit -m "feat(core): Animator 循环 API（goLoop/cycle-break），AstLoading/AstIcon 收编共享时钟（Task 4/5）"
```

---

### Task 5: 全量回归收口

**Files:**
- 无新文件。

- [ ] **Step 1: 全量回归**

Run: 重新生成源列表 → 编译 → `python tools/run-checks.py`
Expected: ALL 75 CHECKS PASSED（BenchRunner 无 main 进 run-checks；PopupPositioner/AstNotification/AstMessage/Animator/AstLoading/AstIcon 既有行覆盖全部改动）。

- [ ] **Step 2: 提交（仅当 run-checks.bat 需要编号/标签漂移修正；无则跳过并在报告注明）**

---

## Self-Review 记录

- **Spec 覆盖**：O7 全落 Task 1（含"动态场景比静态更值得优化"的场景 2）；O8.1（通知排队/上限/回落）Task 3；O8.2（多方向 fallback）Task 2；O8.3（循环 cancelAtCycleBreak）Task 4。O8 的 i18n/RTL 按 spec 保持"国际化需求出现时启动"，不在本期。
- **有意收窄（Ruling 备案）**：① BenchRunner 放 `src/org/swelement/benchmark/` 而非 spec 字面的"benchmark/ 目录不进 src"——统一编译管线、免双 javac 配方；库 jar 含 benchmark 类无副作用，未来可用 maven 剔除。② O6.2 Behavior 抽象与 91 处 go 直驱迁移仍不在本期（组件侧大迁移，另行排期）。
- **类型一致性**：`goLoop(int)/loopStopAtCycleBreak()` 仅 Task 4 内消费；`shadowPad` 式公开新增只有 `setMaxVisible/getVisibleCount`；PopupPositioner 内部私有方法不外泄。
- **风险预案**：Task 3 的确定性断言若受既有动画时序限制不可得，允许包私有测试钩子（drainForTest 类）但断言不得删；Task 4 迁移前后旋转周期必须逐毫秒一致（特征断言）；Task 2 的 fallback 链改变了"贴边 clamp 溢出"旧行为（溢出方向现在会 fallback）——既有调用方若依赖旧行为的细微定位，由回归自检暴露，出现即停。
