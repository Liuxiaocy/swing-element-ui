package org.swelement.framework.util;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.EventQueue;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/**
 * selfCheck 条件等待工具（W0-3 确定性同步改造）：以「等到条件成立」替代 {@code Thread.sleep(固定毫秒)}。
 * sleep 的两宗罪：慢（按最坏情况等）+ flaky（机器慢时等不够）——本工具条件满足即返回、超时必抛
 * {@link AssertionError}，把「等不够的偶发挂」变成「确定性的超时失败」。
 *
 * <p>线程模型（两条路径按调用线程自动选择）：</p>
 * <ul>
 *   <li><b>非 EDT 调用</b>（selfCheck 主线程常态）：裸轮询 + sleep——EDT 空闲，
 *       生产者（Swing Timer / invokeLater）正常派发推进条件。纯逻辑路径，无 AWT 依赖。</li>
 *   <li><b>EDT 调用</b>（invokeAndWait 块内等待）：{@link SecondaryLoop} 嵌套泵 +
 *       Swing Timer 轮询退出——不阻塞事件队列，条件生产者照常派发（EDT 内 sleep 会死等，
 *       这正是「等待必须放调用线程」历史教训的根治）。</li>
 * </ul>
 *
 * <p>用法：</p>
 * <pre>
 * AwaitUtil.edtAwait(new BooleanSupplier() {
 *     public boolean getAsBoolean() { return table.getRowCount() == 3; }
 * }, 2000, "3 rows loaded");
 * </pre>
 *
 * <p>维护口径（CONTRIBUTING「触碰即改」规则）：selfCheck 禁<b>新增</b> {@code Thread.sleep}，
 * 条件同步一律用本工具；存量 sleep 逢触碰批次就地替换。</p>
 */
public final class AwaitUtil {
    /** 轮询周期（ms）：15ms 对人无感、对断言足够细。 */
    private static final int POLL_MS = 15;

    private AwaitUtil() {
    }

    /**
     * 等待条件成立（条件满足即返回；超时抛 {@link AssertionError}）。
     * <p>条件在调用线程上求值（EDT 内调用即在 EDT 求值）；两侧路径均不阻塞事件派发。</p>
     *
     * @param condition 条件谓词
     * @param timeoutMs 超时毫秒数（超时即失败，不静默返回）
     * @param what      失败消息描述（用于断言消息定位）
     * @throws IllegalArgumentException condition 为 null 或 timeoutMs &lt; 0
     * @throws AssertionError          超时未满足（消息含 what 与超时值）或等待线程被中断
     */
    public static void edtAwait(BooleanSupplier condition, long timeoutMs, String what) {
        if (condition == null) throw new IllegalArgumentException("condition must not be null");
        if (timeoutMs < 0) throw new IllegalArgumentException("timeoutMs must be >= 0, got " + timeoutMs);
        final long deadline = System.currentTimeMillis() + Math.max(1L, timeoutMs);
        if (SwingUtilities.isEventDispatchThread()) {
            awaitOnEdt(condition, deadline, what);
        } else {
            awaitOffEdt(condition, deadline, what);
        }
        if (!condition.getAsBoolean()) {
            throw new AssertionError("edtAwait timeout (" + timeoutMs + " ms): " + what);
        }
    }

    /**
     * 非 EDT 路径：裸轮询——EDT 空闲派发，条件生产者正常推进。
     *
     * @param condition 条件谓词
     * @param deadline  截止时刻（System.currentTimeMillis 口径）
     * @param what      失败描述（中断消息用）
     */
    private static void awaitOffEdt(BooleanSupplier condition, long deadline, String what) {
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() >= deadline) return;   // 超时路径：由 edtAwait 统一抛
            try { Thread.sleep(POLL_MS); } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new AssertionError("edtAwait interrupted: " + what, ie);
            }
        }
    }

    /**
     * EDT 路径：SecondaryLoop 嵌套泵 + Swing Timer 轮询退出——事件队列继续派发，不死等。
     *
     * @param condition 条件谓词
     * @param deadline  截止时刻（System.currentTimeMillis 口径）
     * @param what      失败描述（异常消息用）
     */
    private static void awaitOnEdt(final BooleanSupplier condition, final long deadline, String what) {
        EventQueue queue = Toolkit.getDefaultToolkit().getSystemEventQueue();
        final SecondaryLoop loop = queue.createSecondaryLoop();
        if (loop == null) throw new IllegalStateException("SecondaryLoop unavailable");
        final boolean[] done = {false};
        Timer poll = new Timer(POLL_MS, new ActionListener() {
            /** 轮询：条件成立或超时即退出嵌套泵（幂等守卫防重复 exit）。 */
            public void actionPerformed(ActionEvent e) {
                if (done[0]) return;
                if (condition.getAsBoolean() || System.currentTimeMillis() >= deadline) {
                    done[0] = true;
                    loop.exit();
                }
            }
        });
        poll.start();
        try {
            loop.enter();
        } finally {
            poll.stop();
        }
    }

    /**
     * 自检：IAE 家族 / 非 EDT 三态（立即成立 / 异步成立 / 超时抛）/
     * EDT 路径（嵌套泵内 Timer 推进条件 + 超时非阻塞退出）。
     */
    public static void selfCheck() {
        // ---- IAE ----
        boolean threw = false;
        try { edtAwait(null, 100, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null condition must throw"; threw = false;
        try { edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return true; } }, -1, "x"); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "negative timeout must throw";

        // ---- 非 EDT：立即成立（零等待返回）----
        long t0 = System.currentTimeMillis();
        edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return true; } }, 5000, "immediate");
        assert System.currentTimeMillis() - t0 < 2000 : "立即成立应零等待";

        // ---- 非 EDT：异步成立（后台线程 80ms 后翻转；EDT 不被本调用阻塞）----
        final AtomicBoolean flag = new AtomicBoolean(false);
        Thread producer = new Thread(new Runnable() {
            /** 生产者：80ms 后满足条件。 */
            public void run() {
                try { Thread.sleep(80); } catch (InterruptedException ignore) { }
                flag.set(true);
            }
        });
        producer.start();
        edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return flag.get(); } }, 5000, "flag set by producer");
        assert flag.get() : "异步条件应已成立";

        // ---- 非 EDT：超时必抛 AssertionError ----
        final AtomicBoolean never = new AtomicBoolean(false);
        threw = false;
        try { edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return never.get(); } }, 60, "never true"); }
        catch (AssertionError ae) { threw = true; }
        assert threw : "timeout must throw AssertionError";

        // ---- EDT：嵌套泵内条件被 Swing Timer 推进（证明队列未死等）----
        final Throwable[] edtErr = {null};
        final AtomicBoolean edtFlag = new AtomicBoolean(false);
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Timer driver = new Timer(60, new ActionListener() {
                        /** 条件生产者：60ms 后置位（依赖事件队列派发——死等则永不触发）。 */
                        public void actionPerformed(ActionEvent e) { edtFlag.set(true); }
                    });
                    driver.setRepeats(false);
                    driver.start();
                    edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return edtFlag.get(); } },
                            5000, "edt flag driven by Timer");
                    assert edtFlag.get() : "EDT 路径条件应被 Timer 推进";
                    // EDT 超时：非阻塞退出并抛错
                    boolean timedOut = false;
                    try {
                        edtAwait(new BooleanSupplier() { public boolean getAsBoolean() { return false; } }, 40, "edt timeout");
                    } catch (AssertionError ae) { timedOut = true; }
                    assert timedOut : "EDT 超时应抛 AssertionError";
                } catch (Throwable t) { edtErr[0] = t; }
            }});
        } catch (Throwable t) { edtErr[0] = t; }
        if (edtErr[0] != null) throw new RuntimeException(edtErr[0]);

        System.out.println("AwaitUtil self-check OK");
    }

    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
