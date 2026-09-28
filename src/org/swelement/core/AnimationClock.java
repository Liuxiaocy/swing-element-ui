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
        for (Animator a : snapshot) {
            try {
                a.tick();
            } catch (RuntimeException ex) {
                // fail-stop 单个：摘出时钟防每帧重复爆，同帧其余动画与后续帧不受影响。
                // 只接 RuntimeException（与 AsyncTasks.safely 同口径）；Error 必须传播。
                System.err.println("[AnimationClock] animator listener threw, detached: "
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
            public void start(Runnable tick) { pumped.add(tick); }
            public void stop() { }
        });
        Animator b = new Animator(1000, Easing::linear, new Animator.Listener() {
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
            public void update(float v) {
                badTicks[0]++;
                if (badTicks[0] >= 2) throw new IllegalStateException("boom");
            }
        });
        Animator goodA = new Animator(1000, Easing::linear, new Animator.Listener() {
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
