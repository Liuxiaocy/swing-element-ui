package org.swelement.core;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * GlobalSwitch 的线程契约（开发规范 §6.2）：三条路径、告警一次、投递后抛异常留痕。
 * 不开窗口：「有窗口显示」用包私有的 {@code windowsShowing} 接缝演练。要让投递出去的切换停在半路，
 * 先往 EDT 排一个等闸的 Runnable 把它挡住。截获流显式 UTF-8，断言不依赖机器的默认字符集。
 * 告警去重是进程级的，每个用例用自己的入口名。
 */
public class GlobalSwitchTest {

    private final CountDownLatch edtGate = new CountDownLatch(1);
    private final BooleanSupplier originalPredicate = GlobalSwitch.windowsShowing;
    private final PrintStream originalErr = System.err;
    private final ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
    private final PrintStream capture = utf8Stream(errBuf);

    private static PrintStream utf8Stream(ByteArrayOutputStream buf) {
        try {
            return new PrintStream(buf, true, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    @After
    public void restore() throws Exception {
        try {
            edtGate.countDown();
            drainEdt();
        } finally {
            // 恢复优先于传播：drainEdt 抛异常也不把全局状态泄漏给后续用例
            GlobalSwitch.windowsShowing = originalPredicate;
            System.setErr(originalErr);
        }
    }

    /** 把 EDT 挡在闸前：之后投递出去的切换都要等到放行。 */
    private void blockEdt() {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                try {
                    edtGate.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    /** 等 EDT 把排着的事做完。 */
    private static void drainEdt() throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
    }

    private String captured() {
        return new String(errBuf.toByteArray(), StandardCharsets.UTF_8);
    }

    private static int linesContaining(String text, String part) {
        int n = 0;
        for (String line : text.split("\n")) {
            if (line.contains(part)) {
                n++;
            }
        }
        return n;
    }

    private static BooleanSupplier showing(final boolean showing) {
        return new BooleanSupplier() {
            public boolean getAsBoolean() {
                return showing;
            }
        };
    }

    @Test
    public void onTheEdtTheSwitchRunsBeforeTheCallReturns() throws Exception {
        GlobalSwitch.windowsShowing = showing(true);
        System.setErr(capture);
        final AtomicBoolean ran = new AtomicBoolean();
        SwingUtilities.invokeAndWait(new Runnable() {
            public void run() {
                GlobalSwitch.run("GlobalSwitchTest.onEdt", new Runnable() {
                    public void run() {
                        ran.set(true);
                    }
                });
                assertTrue("EDT 上的切换应在调用返回之前执行", ran.get());
            }
        });
        assertEquals("EDT 上的合法调用不告警", "", captured());
    }

    @Test
    public void withoutWindowsTheSwitchRunsOnTheCallingThread() {
        GlobalSwitch.windowsShowing = showing(false);
        System.setErr(capture);
        final AtomicBoolean ran = new AtomicBoolean();
        final AtomicReference<Thread> ranOn = new AtomicReference<Thread>();
        GlobalSwitch.run("GlobalSwitchTest.noWindows", new Runnable() {
            public void run() {
                ran.set(true);
                ranOn.set(Thread.currentThread());
            }
        });
        assertTrue("没有窗口时切换应在调用返回之前执行", ran.get());
        assertSame("没有窗口时切换在调用线程上执行", Thread.currentThread(), ranOn.get());
        assertEquals("没有窗口的调用不告警", "", captured());
    }

    @Test
    public void withWindowsABackgroundCallReturnsBeforeTheSwitchRuns() throws Exception {
        blockEdt();
        GlobalSwitch.windowsShowing = showing(true);
        System.setErr(capture);
        final AtomicBoolean ran = new AtomicBoolean();
        final AtomicBoolean onEdt = new AtomicBoolean();
        final AtomicBoolean returnedFirst = new AtomicBoolean();
        Thread worker = new Thread(new Runnable() {
            public void run() {
                GlobalSwitch.run("GlobalSwitchTest.posted", new Runnable() {
                    public void run() {
                        ran.set(true);
                        onEdt.set(SwingUtilities.isEventDispatchThread());
                    }
                });
                returnedFirst.set(!ran.get());
            }
        }, "contract-worker");
        worker.start();
        worker.join(TimeUnit.SECONDS.toMillis(10));
        assertFalse("后台调用应立即返回，不等 EDT", worker.isAlive());
        assertTrue("调用应在切换执行之前返回", returnedFirst.get());
        assertFalse("EDT 被挡住时切换不得执行", ran.get());
        edtGate.countDown();
        drainEdt();
        assertTrue("放行之后切换应执行", ran.get());
        assertTrue("投递出去的切换在 EDT 上执行", onEdt.get());
    }

    @Test
    public void theViolationIsWarnedOnceWithTheCallSite() throws Exception {
        blockEdt();
        GlobalSwitch.windowsShowing = showing(true);
        System.setErr(capture);
        Runnable nothing = new Runnable() {
            public void run() {
            }
        };
        GlobalSwitch.run("GlobalSwitchTest.warnOnce", nothing);
        GlobalSwitch.run("GlobalSwitchTest.warnOnce", nothing);
        assertEquals("同一个入口每个进程只告警一次", 1,
                linesContaining(captured(), "[WARN] GlobalSwitch: "));
        String out = captured();
        assertTrue(out, out.contains("[WARN] GlobalSwitch: GlobalSwitchTest.warnOnce was called off the EDT"
                + " while windows are showing (thread "));
        assertTrue("告警要带调用位置", out.contains(
                " at org.swelement.core.GlobalSwitchTest.theViolationIsWarnedOnceWithTheCallSite("));
        assertTrue(out, out.contains("); the switch is posted to the EDT and completes later"));
    }

    @Test
    public void aPostedSwitchThatThrowsIsLoggedNotLost() throws Exception {
        blockEdt();
        GlobalSwitch.windowsShowing = showing(true);
        System.setErr(capture);
        GlobalSwitch.run("GlobalSwitchTest.throws", new Runnable() {
            public void run() {
                throw new IllegalStateException("boom");
            }
        });
        edtGate.countDown();
        drainEdt();
        String out = captured();
        assertTrue(out, out.contains("[ERROR] GlobalSwitch: GlobalSwitchTest.throws failed on the EDT"
                + " after being posted from another thread"));
        assertTrue("异常要跟着栈轨迹", out.contains("java.lang.IllegalStateException: boom"));
    }

    @Test
    public void nullSwitcherIsRejected() {
        try {
            GlobalSwitch.run("GlobalSwitchTest.null", null);
            fail("switcher 为 null 应抛 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
    }
}
