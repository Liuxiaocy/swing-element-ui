package org.swelement.framework.util;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;

/**
 * AwaitUtil 数据层单测（无 EDT / 无窗口——仅覆盖非 EDT 纯逻辑路径；
 * EDT 的 SecondaryLoop 嵌套泵路径由 {@code AwaitUtil.selfCheck}（run-checks 层）验证）。
 */
public class AwaitUtilTest {

    /** 立即成立的条件应零等待返回。 */
    @Test
    public void immediateTrueReturns() {
        long t0 = System.nanoTime();
        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
            public boolean getAsBoolean() { return true; }
        }, 5000, "immediate");
        long ms = (System.nanoTime() - t0) / 1_000_000;
        assertTrue("立即成立应零等待，耗时=" + ms + "ms", ms < 2000);
    }

    /** condition 为 null 抛 IAE。 */
    @Test
    public void nullConditionThrowsIae() {
        try {
            AwaitUtil.edtAwait(null, 100, "x");
            fail("null condition must throw IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** timeoutMs 为负抛 IAE。 */
    @Test
    public void negativeTimeoutThrowsIae() {
        try {
            AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                public boolean getAsBoolean() { return true; }
            }, -1, "x");
            fail("negative timeout must throw IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** 后台线程 80ms 后满足条件——等待应在其后不久返回（而非等满超时）。 */
    @Test
    public void producerThreadSatisfiesCondition() {
        final AtomicBoolean flag = new AtomicBoolean(false);
        Thread producer = new Thread(new Runnable() {
            public void run() {
                try { Thread.sleep(80); } catch (InterruptedException ignore) { }
                flag.set(true);
            }
        });
        producer.start();
        long t0 = System.currentTimeMillis();
        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
            public boolean getAsBoolean() { return flag.get(); }
        }, 10000, "flag set by producer");
        long elapsed = System.currentTimeMillis() - t0;
        assertTrue("条件满足即返回，耗时=" + elapsed + "ms（应远小于 10s 超时）", elapsed < 8000);
        assertTrue("条件应已成立", flag.get());
    }

    /** 永不成立的条件在超时后抛 AssertionError（确定性失败，不静默返回）。 */
    @Test
    public void timeoutThrowsAssertionError() {
        final AtomicBoolean never = new AtomicBoolean(false);
        try {
            AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                public boolean getAsBoolean() { return never.get(); }
            }, 50, "never true");
            fail("timeout must throw AssertionError");
        } catch (AssertionError expected) { }
    }
}
