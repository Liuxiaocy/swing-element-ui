package org.swelement.core;

import java.util.function.BooleanSupplier;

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
 * <p>
 * 所有公开方法必须在 EDT 上调用（动画回调亦在 EDT）。
 *
 * @see Easing
 * @see AnimationManager
 * @see AnimationClock
 */
public class Animator {

    /** 创建时的基准时长（playTo 缩放的基准）。 */
    private final int baseDurationMs;
    /** 当前动画实际时长（go 重置为基准；playTo 按剩余路程缩放）。包私有便于同包自检断言。 */
    int currentDurationMs;
    /** 缓动函数 */
    private final Easing easing;

    /**
     * 基准时长（毫秒）：注册时传入的时长 token 值（S-10 三档收敛的断言入口；
     * playTo 缩放用的是内部 currentDurationMs，不影响本值）。
     *
     * @return 基准时长（毫秒）
     */
    public int getBaseDurationMs() { return baseDurationMs; }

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
    /** 循环模式周期（毫秒）；-1 = 非循环。 */
    private int loopCycleMs = -1;
    /** 循环中收到周期边界停止请求。 */
    private boolean stopAtCycleBreak;
    /** 上一帧的周期内相位（检测回绕）。 */
    private float lastPhase;

    /**
     * 可见性门控（perf-idle ④，包私有）：null = 无门控（默认，直持 Animator 不装）；
     * 非 null 时由 {@link AnimationClock#tickAll()} 在每帧快照循环里先询问——<b>仅对循环
     * 模式动画</b>（{@link #goLoop(int)}，{@link #isLoopMode()}）生效：宿主组件
     * {@code getAsBoolean()==false}（不在显示中）则跳过该帧驱动。
     * <p>
     * {@link AnimationManager#register} 创建的 Animator 统一装配 {@code owner::isShowing}。
     * <p>
     * <b>为什么只门控循环</b>：
     * <ul>
     *   <li><b>循环是空闲 CPU 的真实漏点</b>：spin/呼吸类 goLoop 永不自停、无完成回调——
     *       组件处于「隐藏但未 removeNotify」形态（CardLayout 隐藏页/最小化窗口/打包未显示
     *       窗口）时循环照跑，每帧 update+repaint 打向不可见组件，时钟永久常驻。</li>
     *   <li><b>一次性动画不可冻结</b>：其 onComplete 携带可观察副作用（组件移除、回调链——
     *       AstTag.close 的 onClosed 即实例，其自检就在打包未显示的窗口里跑关闭动画），
     *       门控会把完成时机推迟到宿主重显，行为可变；且一次性动画 ≤ 时长即自释放并注销
     *       时钟，不构成空闲负担。故 go/playTo 驱动的帧不门控（行为逐位不变）。</li>
     * </ul>
     * <b>行为不变论证</b>（循环门控）：被跳过的帧宿主 {@code isShowing()==false} 不参与
     * 绘制——跳帧等价于删除注定不可见的 update+repaint；循环相位由 {@code System.nanoTime()}
     * 推导的周期函数（不依赖帧增量），重显后的第一帧即当前墙钟相位，旋转/呼吸的绝对相位
     * 无视觉意义 → 与一直播放在任意时刻的画面逐像素等价。循环无 onComplete，无完成副作用
     * 可推迟。另：{@code removeNotify} 已 {@code stopAll} 的组件不在时钟活跃集合里，与门控无关。
     */
    BooleanSupplier showingGate;

    /** 当前是否处于 goLoop 循环模式（perf-idle ④ tick 门控的适用域；包私有）。 */
    boolean isLoopMode() { return loopCycleMs > 0; }

    /** 全局动画开关（默认读系统属性 swelement.animation）。volatile：后台线程（自动化测试）设置须对 EDT 可见。 */
    private static volatile boolean enabled = !Boolean.getBoolean("swelement.animation");

    /** 全局启用/禁用动画（无障碍、远程桌面、自动化测试）。禁用时动画直接跳终值。须在 EDT 上调用（非线程安全）。 */
    public static void setAnimationsEnabled(boolean b) { enabled = b; }

    /** 全局动画开关现状（默认读系统属性 swelement.animation；禁用时动画直接跳终值）。 */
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
        go(from, to, null);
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
        stop();
        this.from = from;
        this.to = to;
        this.lastValue = from;
        this.fullDistance = Math.max(1e-6f, Math.abs(to - from));
        this.currentDurationMs = baseDurationMs;
        // 注：onComplete 必须在 begin() 之前赋值——全局禁用时 begin() 会同步完成并触发回调，
        // 若沿用"先 begin 后赋值"的顺序，禁用模式下 3 参 go 的回调将永远丢失。
        this.onComplete = onComplete;
        this.loopCycleMs = -1; // 一次性动画：清除可能遗留的循环模式
        begin();
    }

    /**
     * 可中断重定目标：从当前值续接到 {@code target}。
     * <p>
     * 时长按剩余路程缩放并封顶基准时长（{@code currentDuration = baseDuration × 剩余路程 /
     * max(fullDistance, 剩余路程)}），其中 {@code fullDistance} 是本次旅程的全程距离（仅由
     * {@link #go(float, float)} 设定为 {@code |to - from|}，playTo 不重置）。链式 playTo 每次中断
     * 反向后（剩余 < 全程）时长按"剩余/全程"递减，保证速度连续、画面无跳变；分母取
     * {@code max(fullDistance, 剩余路程)} 使时长不会超过 base——退化 {@code go(x, x)}（fullDistance
     * 被钳到下限 1e-6）后续接退化为正常动画而非天文数字时长，目标超出原旅程时也不拉长。
     * 已在目标附近（< 1e-4）时直接落终值并触发 onComplete。
     * <p>
     * playTo 是"向最终状态的续接"而非重启：未触发的 onComplete 会被保留并结转，在本次续接
     * 完成时触发；只有 {@link #go(float, float, Runnable)}（显式重启）和 {@link #stop()}（显式取消）才清除回调。
     *
     * @param target 新目标值
     */
    public void playTo(float target) {
        Runnable pending = onComplete; // 结转：playTo 是续接而非重启，保留未触发的回调
        float cur = Float.isNaN(lastValue) ? target : lastValue;
        float remaining = Math.abs(target - cur);
        if (remaining < 1e-4f) {
            stop();
            lastValue = target;
            listener.update(target);
            onComplete = null;
            if (pending != null) pending.run();
            return;
        }
        stop();
        this.from = cur;
        this.to = target;
        this.lastValue = cur;
        this.currentDurationMs = Math.max(1, Math.round(baseDurationMs * remaining / Math.max(fullDistance, remaining)));
        this.onComplete = pending;
        this.loopCycleMs = -1; // 续接目标为终值：退出可能的循环模式
        begin();
    }

    /**
     * 无限循环动画：每帧输出 eased(周期内相位) ∈ [0,1)，跨周期回绕。
     * 取消既有动画与 onComplete；循环没有"完成"概念，onComplete 永不触发。
     * 全局禁用时按禁用语义立即落首帧（相位 0），不进入时钟；
     * 组件端以自身状态兜底调用 {@link #stop()} 统一收口。
     *
     * @param cycleMs 单周期毫秒，必须 &gt; 0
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
        running = true;
        AnimationClock.getInstance().add(this); // 起点由时钟在注册完成时锚定（anchorStart）
        listener.update(from);
    }

    /** 循环启动：禁用时落相位 0 首帧且不进入时钟（组件端以 isRunning 兜底），与 Phase A 禁用语义一致。 */
    private void beginLoop() {
        if (!enabled) {
            lastValue = 0f;
            listener.update(0f);
            return;
        }
        running = true;
        AnimationClock.getInstance().add(this); // 起点由时钟在注册完成时锚定（anchorStart）
        listener.update(0f);
    }

    /**
     * 时钟注册完成时锚定起点（仅 AnimationClock.add 在 monitor 内调用）。
     * 注册路径含脉冲源懒启动（首个动画时 AWT/Swing Timer 首启），起点后移到注册完成
     * 才能把这段开销排除在动画时长之外；已注册状态下的 playTo 再注册经此重新锚定，
     * 与旧版 begin 内联赋值语义等价。
     */
    void anchorStart() { startNanos = System.nanoTime(); }

    /** 共享时钟推进一帧（包私有，仅 AnimationClock 调用）。 */
    void tick() {
        if (!running) return;
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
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
        float t = Math.min(1f, (float) elapsedMs / (float) Math.max(1, currentDurationMs));
        float v = from + (to - from) * easing.apply(t);
        if (t >= 1f) v = to; // 末帧严格落终值（自定义缓动可能不精确到达 1）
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
            /** 自检监听：记录最近一帧插值（场景 1 连续性与场景 2 续接无跳变探针）。 */
            public void update(float v) { got[0] = v; }
        });
        a.go(0f, 1f);
        assert clock.activeCount() >= 1 : "go 后应注册到时钟";
        assert a.currentDurationMs == 200 : "go 应重置时长为基准, got " + a.currentDurationMs;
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
        // 时长缩放：剩余路程 = mid，全程 = 1 → duration = 200×mid < 200（杀死"分母被重置为剩余路程"的恒等式回归）
        assert a.currentDurationMs < 200 : "playTo 时长应按剩余/全程缩放, got " + a.currentDurationMs;

        // 3. 等到结束：值收敛、时钟注销
        final boolean[] fired = {false};
        Thread.sleep(300);
        clock.tickAll();
        assert !a.isRunning() : "超时后应结束";
        assert got[0] == 0f : "结束值应为 0, got " + got[0];
        assert clock.activeCount() == 0 || !a.isRunning() : "结束后应从时钟注销";

        // 4. go(from,to,cb) 正常完成回调
        Animator b = new Animator(80, Easing::linear, new Animator.Listener() {
            /** 自检监听：场景 4 只关心完成回调，帧值丢弃。 */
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
                /** 自检监听：场景 5 断言禁用模式直接落终值。 */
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
            /** 自检监听：场景 6 断言未启动实例 playTo 直接落终值。 */
            public void update(float v) { got3[0] = v; }
        });
        d.playTo(0.5f);
        assert got3[0] == 0.5f : "未启动实例 playTo 应直接落终值";

        // 7. playTo 结转 pending onComplete：中途反向续接，完成时回调仍触发
        final float[] got4 = {Float.NaN};
        final boolean[] fired3 = {false};
        Animator e = new Animator(200, Easing::easeOut, new Animator.Listener() {
            /** 自检监听：场景 7 断言 playTo 结转回调与终值。 */
            public void update(float v) { got4[0] = v; }
        });
        e.go(0f, 1f, new Runnable() { public void run() { fired3[0] = true; } });
        Thread.sleep(60);
        clock.tickAll();
        e.playTo(0f);
        Thread.sleep(400);
        clock.tickAll();
        assert fired3[0] : "playTo 续接应结转并在完成时触发 onComplete";
        assert got4[0] == 0f : "playTo 续接最终值应为 0, got " + got4[0];
        assert !e.isRunning() : "playTo 续接完成后应停止";

        // 8. 禁用模式下 playTo 触发结转的 pending：
        //    go 时仍启用（回调 pending 且已注册时钟），随后禁用并 playTo —— 跳终值并触发 pending。
        //    注：审查稿"先禁用再 go(cb)"的字面序列不可达 pending——禁用 go 的同步完成会立即
        //    消费并清空回调（fire-once，go 语义现状保持），playTo 时 pending 必为 null，见场景 9。
        final float[] got5 = {Float.NaN};
        final boolean[] fired4 = {false};
        Animator f = new Animator(200, Easing::linear, new Animator.Listener() {
            /** 自检监听：场景 8 断言禁用模式 playTo 触发结转回调。 */
            public void update(float v) { got5[0] = v; }
        });
        f.go(0f, 1f, new Runnable() { public void run() { fired4[0] = true; } });
        assert clock.activeCount() >= 1 : "启用的 go 应注册时钟";
        boolean prev2 = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);
            f.playTo(0.5f);
            assert fired4[0] : "禁用模式下 playTo 应触发结转的 pending onComplete";
            assert got5[0] == 0.5f : "禁用模式 playTo 应落终值, got " + got5[0];
            assert !f.isRunning() : "禁用模式 playTo 不应进入播放态";

            // 9. 完全禁用下的 playTo（审查 b 字面设置 + c）：
            //    先禁用再 go(cb)——回调被 go 的同步完成消费一次；随后的 playTo 不重复触发、不注册时钟。
            final int[] fired5 = {0};
            Animator g = new Animator(200, Easing::linear, new Animator.Listener() {
                /** 自检监听：场景 9 只断言 fire-once 回调计数，帧值丢弃。 */
                public void update(float v) { }
            });
            g.go(0f, 1f, new Runnable() { public void run() { fired5[0]++; } });
            assert fired5[0] == 1 : "禁用 go 应同步触发一次回调, got " + fired5[0];
            int before = clock.activeCount();
            g.playTo(0.5f);
            assert fired5[0] == 1 : "playTo 不应重复触发已被 go 消费的回调（fire-once）, got " + fired5[0];
            assert clock.activeCount() == before : "禁用 playTo 不应注册时钟";
            assert !g.isRunning() : "禁用 playTo 不应进入播放态";
        } finally {
            Animator.setAnimationsEnabled(prev2);
        }

        // 10. 退化 go(x,x) 后续接：fullDistance 被钳到 1e-6，时长必须封顶 base（而非 base×remaining/1e-6 天文数字）
        final float[] got6 = {Float.NaN};
        Animator h = new Animator(200, Easing::linear, new Animator.Listener() {
            /** 自检监听：场景 10 断言退化 fullDistance 后 playTo 时长封顶 base。 */
            public void update(float v) { got6[0] = v; }
        });
        h.go(0.5f, 0.5f);
        assert h.currentDurationMs == 200 : "go 应重置时长为基准, got " + h.currentDurationMs;
        h.playTo(1f);
        assert h.currentDurationMs == 200 : "退化 fullDistance 下 playTo 时长应封顶 base, got " + h.currentDurationMs;
        assert h.isRunning() : "退化后续接应正常播放";
        assert got6[0] == 0.5f : "续接首帧应从当前值起步, got " + got6[0];
        Thread.sleep(300);
        clock.tickAll();
        assert !h.isRunning() : "退化后续接应正常结束";
        assert got6[0] == 1f : "退化后续接终值应为 1, got " + got6[0];

        // 11. 循环动画：值周期回绕、stop 生效、cycle-break 停在边界
        final float[] loopV = {Float.NaN};
        Animator loop = new Animator(100, Easing::linear, new Animator.Listener() {
            /** 自检监听：场景 11 断言循环帧值回绕在 [0,1)。 */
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
            /** 自检监听：场景 11 后半断言 cycle-break 停在周期内相位。 */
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

        System.out.println("Animator self-check OK");
    }

    /** 自检入口：续接连续性/时长缩放/完成回调/禁用开关/时钟注册平衡等 11 组断言。 */
    public static void main(String[] args) throws Exception { selfCheck(); }
}
