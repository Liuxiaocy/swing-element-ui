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
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AnimationClock.class);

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
        /** 默认脉冲源启动：懒建 10ms Swing Timer（initialDelay=0、coalesce=true），可重入只 start。 */
        public void start(final Runnable tick) {
            if (timer == null) {
                timer = new Timer(10, null);
                timer.setInitialDelay(0);
                // 合并积压回调（perf-idle ③）：EDT 拥堵时 Timer 事件积压，coalesce=true 使
                // AWT 只投递一条、其余合并。帧值由 System.nanoTime 推导（Animator.tick 首行），
                // 不依赖帧增量——合并后单次 tick 直达最新相位，轨迹与终点逐像素一致。
                // 旧注释"丢帧宁可后移"的理由已不成立：低配机帧间隔 30-60ms 时，false 会
                // 排队 3-6 条冗余回调逐条重算同一相位（纯浪费的 EDT 占用）。
                timer.setCoalesce(true);
                timer.addActionListener(new ActionListener() {
                    /** Timer 到期即转发 tick（回调天然在 EDT）。 */
                    public void actionPerformed(ActionEvent e) { tick.run(); }
                });
            }
            timer.start();
        }
        /** 停表（Timer 惰性保留，下次 start 复用）。 */
        public void stop() { if (timer != null) timer.stop(); }
    };

    private AnimationClock() { }

    /** Animator 开始动画时注册；第一个活跃动画触发脉冲源启动。 */
    synchronized void add(Animator a) {
        boolean wasEmpty = active.isEmpty();
        active.add(a);
        if (wasEmpty) source.start(this::tickAll);
        // 起点锚定必须发生在 monitor 内（tickAll 快照同把锁）：首个动画触发脉冲源懒启动
        // （AWT/Swing Timer 首启在慢机上可达数百毫秒），该耗时不计入动画时长——否则
        // 冷启动动画在 go() 返回前就"走掉"大半甚至直达终值。注册期间 EDT tickAll
        // 阻塞在快照锁上，放行后必然读到锚定后的新值，无竞态。
        a.anchorStart();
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

    /**
     * 推进一帧：快照后逐个 tick，避免回调中增删引发 ConcurrentModification。自检可直接调用做确定性测试。
     * <p>
     * 可见性门控（perf-idle ④）：快照循环内对<b>循环模式</b>动画先问 {@code Animator.showingGate}，
     * 宿主组件不在显示中（隐藏 CardLayout 页 / 最小化窗口 / 打包未显示窗口等"隐藏但未
     * removeNotify"形态）则跳过该帧驱动。此前这类组件的循环动画（AstIcon/AstCircularProgress
     * 的 spin、呼吸类 goLoop 等）照跑不误，时钟永久常驻、每帧 update+repaint 打向不可见组件。
     * 一次性动画不门控（onComplete 携带可观察副作用且 ≤ 时长自释放，行为须逐位不变）——
     * 论证与 AstTag 反例见 {@link Animator#showingGate}。
     */
    void tickAll() {
        Animator[] snapshot;
        synchronized (this) { snapshot = active.toArray(new Animator[0]); }
        for (Animator a : snapshot) {
            if (a.showingGate != null && a.isLoopMode() && !a.showingGate.getAsBoolean()) continue;
            try {
                a.tick();
            } catch (RuntimeException ex) {
                // fail-stop 单个：摘出时钟防每帧重复爆，同帧其余动画与后续帧不受影响。
                // 只接 RuntimeException（与 AsyncTasks.safely 同口径）；Error 必须传播。
                LOG.error("animator listener threw, detached: "
                        + a + " -> " + ex);
                try { a.stop(); } catch (RuntimeException ignored) { }
            }
        }
    }

    /** 自检：注册/注销平衡、tickAll 快照遍历、脉冲源启停。 */
    static void selfCheck() {
        AnimationClock c = AnimationClock.getInstance();
        assert c.activeCount() == 0 : "初始无活跃动画";

        final int[] ticks = {0};
        Animator a = new Animator(1000, Easing::linear, new Animator.Listener() {
            /** 自检监听：帧计数（首帧 + 每 tickAll 一次）。 */
            public void update(float v) { ticks[0]++; }
        });
        a.go(0f, 1f);
        c.add(a); // 桥接期 go() 尚未自动注册，手动注册验证时钟（Task 2 起 go 自动注册，Set 幂等）
        assert c.activeCount() == 1 : "go 后应有 1 个活跃动画";
        assert ticks[0] == 1 : "go 应立即输出首帧, got " + ticks[0];

        c.tickAll();
        assert ticks[0] == 2 : "tickAll 应推进一次, got " + ticks[0];
        c.tickAll();
        assert ticks[0] == 3 : "第二次 tickAll 再推进一次";

        a.stop();
        c.remove(a);
        assert c.activeCount() == 0 : "stop 后应注销";
        c.tickAll();
        assert ticks[0] == 3 : "注销后 tickAll 不应再推进";

        // 换成手动脉冲源验证可插拔
        final java.util.List<Runnable> pumped = new java.util.ArrayList<Runnable>();
        c.setPulseSource(new PulseSource() {
            /** 手动脉冲源：记录 tick 回调供自检显式触发（不真正定时）。 */
            public void start(Runnable tick) { pumped.add(tick); }
            /** 手动脉冲源：无状态可停。 */
            public void stop() { }
        });
        Animator b = new Animator(1000, Easing::linear, new Animator.Listener() {
            /** 自检监听：本场景只验证脉冲源可插拔，帧值丢弃。 */
            public void update(float v) { }
        });
        b.go(0f, 1f);
        c.add(b);
        assert pumped.size() == 1 : "手动脉冲源 start 应被调用一次";
        pumped.get(0).run();
        b.stop();
        c.remove(b);

        // 异常隔离（手动脉冲源下完全确定）：坏监听器 fail-stop 单个（摘除+记日志），
        // 同帧后续动画不受影响。插入序 → badA 先 tick；无隔离时第二帧 boom 裸抛。
        final int[] goodTicks = {0};
        final int[] badTicks = {0};
        Animator badA = new Animator(1000, Easing::linear, new Animator.Listener() {
            /** 自检监听：第 2 帧起抛 IllegalStateException（fail-stop 隔离探针）。 */
            public void update(float v) {
                badTicks[0]++;
                if (badTicks[0] >= 2) throw new IllegalStateException("boom");
            }
        });
        Animator goodA = new Animator(1000, Easing::linear, new Animator.Listener() {
            /** 自检监听：帧计数（坏监听器不得冻结同帧后续动画）。 */
            public void update(float v) { goodTicks[0]++; }
        });
        badA.go(0f, 1f);
        goodA.go(0f, 1f);
        // go 自动注册但手动脉冲源不自动 tick：go 已各输出首帧（bad=1/good=1），此后全靠手动
        c.tickAll();   // bad=2 → 抛 → 摘除；good=2
        assert goodTicks[0] == 2 : "坏监听器不得冻结同帧后续动画, good=" + goodTicks[0];
        assert c.activeCount() == 1 : "抛异常的 animator 应被摘出时钟";
        c.tickAll();
        assert goodTicks[0] == 3 : "后续帧其余动画照常推进";
        goodA.stop();
        assert c.activeCount() == 0 : "隔离用例收尾后时钟清空";

        // 还原默认脉冲源，避免影响其他自检（与字段初始化的默认源同参数：10ms + coalesce=true，perf-idle ③）
        AnimationClock c2 = AnimationClock.getInstance();
        c2.setPulseSource(new PulseSource() {
            private Timer timer;
            /** 还原默认源启动：与字段初始化同参数（10ms + coalesce=true，perf-idle ③）。 */
            public void start(final Runnable tick) {
                if (timer == null) {
                    timer = new Timer(10, null);
                    timer.setInitialDelay(0);
                    timer.setCoalesce(true);
                    timer.addActionListener(new ActionListener() {
                        /** Timer 到期即转发 tick（回调天然在 EDT）。 */
                        public void actionPerformed(ActionEvent e) { tick.run(); }
                    });
                }
                timer.start();
            }
            /** 停表（Timer 惰性保留，下次 start 复用）。 */
            public void stop() { if (timer != null) timer.stop(); }
        });

        try {
            c2.setPulseSource(null);
            assert false : "null 脉冲源应抛 IAE";
        } catch (IllegalArgumentException expected) { }

        System.out.println("AnimationClock self-check OK");
    }

    /** 自检入口：注册/注销平衡、快照遍历、脉冲源可插拔、坏监听器隔离等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
