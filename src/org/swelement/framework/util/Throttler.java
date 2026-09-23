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
