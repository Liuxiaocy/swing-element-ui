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
