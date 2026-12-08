package org.swelement.core.theme;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.swelement.core.GlobalSwitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * ThemeManager 的线程契约（开发规范 §6.2）：有窗口显示时三个切换入口投递到 EDT，否则同步；校验留在调用线程；
 * 多线程首访只注册一轮内置主题。不开窗口：GlobalSwitch 的「有窗口显示」判定是包私有字段，经反射换掉，用完复原。
 */
public class ThemeManagerTest {

    private static final String GATE_FIELD = "windowsShowing";

    private final CountDownLatch edtGate = new CountDownLatch(1);
    private Field gateField;
    private Object originalGate;

    @Before
    public void ensureBuiltInThemes() {
        ThemeManager.getCurrent();   // setCurrent 按名查表校验：先把两个内置主题注册进来
    }

    @After
    public void restore() throws Exception {
        try {
            edtGate.countDown();
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
        } finally {
            // 恢复优先于传播：drainEdt 抛异常也不把判定字段和主题现场泄漏给后续用例
            if (gateField != null) {
                gateField.set(null, originalGate);
            }
            ThemeManager.setDensity(Density.DEFAULT);
            ThemeManager.setCurrent("element-light");
        }
    }

    private void windowsShowing(boolean showing) throws Exception {
        if (gateField == null) {
            gateField = GlobalSwitch.class.getDeclaredField(GATE_FIELD);
            gateField.setAccessible(true);
            originalGate = gateField.get(null);
        }
        final boolean value = showing;
        gateField.set(null, new BooleanSupplier() {
            public boolean getAsBoolean() {
                return value;
            }
        });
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

    @Test
    public void validationStaysOnTheCallingThread() throws Exception {
        windowsShowing(false);
        ThemeManager.setCurrent("element-light");
        blockEdt();
        windowsShowing(true);
        try {
            ThemeManager.setCurrent("no-such-theme");
            fail("未注册的主题应在调用线程上抛 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        try {
            ThemeManager.setCurrent(null);
            fail("null 主题名应在调用线程上抛 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        try {
            ThemeManager.setDensity(null);
            fail("null 密度应在调用线程上抛 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        try {
            org.swelement.framework.util.AstMessages.setLocale(null);
            fail("null 语言应在调用线程上抛 IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        edtGate.countDown();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
        assertEquals("校验失败的调用不该投递任何东西", "element-light", ThemeManager.getCurrent().getName());
    }

    @Test
    public void aBackgroundSwitchIsPostedWhenWindowsAreShowing() throws Exception {
        windowsShowing(false);
        ThemeManager.setCurrent("element-light");
        ThemeManager.setDensity(Density.DEFAULT);
        blockEdt();
        windowsShowing(true);
        final java.io.ByteArrayOutputStream warnBuf = new java.io.ByteArrayOutputStream();
        final java.io.PrintStream originalErr = System.err;
        try {
            System.setErr(new java.io.PrintStream(warnBuf, true, "UTF-8"));   // 演练「后台投递」的告警自己接住（门禁见 GlobalSwitch 行即红）
            ThemeManager.setCurrent("element-dark");
            ThemeManager.setDensity(Density.COMPACT);
        } finally {
            System.setErr(originalErr);
        }
        String warns = new String(warnBuf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(warns, warns.contains("[WARN] GlobalSwitch: ThemeManager.setCurrent was called off the EDT"));
        assertTrue(warns, warns.contains("[WARN] GlobalSwitch: ThemeManager.setDensity was called off the EDT"));
        assertEquals("投递之后读到的还是旧主题", "element-light", ThemeManager.getCurrent().getName());
        assertEquals("投递之后读到的还是旧密度", Density.DEFAULT, ThemeManager.getDensity());
        edtGate.countDown();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
        assertEquals("放行之后切换生效", "element-dark", ThemeManager.getCurrent().getName());
        assertEquals(Density.COMPACT, ThemeManager.getDensity());
    }

    @Test
    public void onTheEdtTheSwitchIsSynchronous() throws Exception {
        windowsShowing(true);
        SwingUtilities.invokeAndWait(new Runnable() {
            public void run() {
                ThemeManager.setCurrent("element-dark");
                assertTrue("EDT 上的切换立即生效", ThemeManager.getCurrent().isDark());
            }
        });
    }

    @Test
    public void withoutWindowsASwitchOnAnyThreadIsSynchronous() throws Exception {
        windowsShowing(false);
        final AtomicReference<String> seen = new AtomicReference<String>();
        Thread worker = new Thread(new Runnable() {
            public void run() {
                ThemeManager.setCurrent("element-dark");
                seen.set(ThemeManager.getCurrent().getName());
            }
        });
        worker.start();
        worker.join(TimeUnit.SECONDS.toMillis(10));
        assertFalse(worker.isAlive());
        assertEquals("没有窗口时切换在调用线程上立即生效", "element-dark", seen.get());
    }

    /**
     * 并发首访：清空主题表和当前主题后 8 线程同抢 ensureDefaultTheme/getCurrent/getAvailableThemes，
     * 三轮重置增加交错。任何线程经 getCurrent() 拿到非 null，就必须同时看到两个内置主题都已注册
     * （current 的发布晚于注册完成——ensureDefaultTheme 的顺序契约）。@Before 已把状态备好，
     * 所以这里必须先重置，否则测不到首访路径。
     */
    @Test
    public void concurrentFirstAccessRegistersEachBuiltInThemeOnce() throws Exception {
        final java.lang.reflect.Field themesField = ThemeManager.class.getDeclaredField("themes");
        themesField.setAccessible(true);
        final java.lang.reflect.Field currentField = ThemeManager.class.getDeclaredField("current");
        currentField.setAccessible(true);
        @SuppressWarnings("unchecked")
        final java.util.Map<String, Theme> liveThemes = (java.util.Map<String, Theme>) themesField.get(null);   // final 字段：清内容、不换对象
        final java.util.Map<String, Theme> savedThemes = new java.util.LinkedHashMap<String, Theme>(liveThemes);
        final Object savedCurrent = currentField.get(null);
        final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
        try {
            for (int round = 0; round < 3; round++) {
                liveThemes.clear();
                currentField.set(null, null);
                final CountDownLatch start = new CountDownLatch(1);
                List<Thread> workers = new ArrayList<Thread>();
                for (int i = 0; i < 8; i++) {
                    Thread t = new Thread(new Runnable() {
                        public void run() {
                            try {
                                start.await();
                                for (int k = 0; k < 200; k++) {
                                    ThemeManager.ensureDefaultTheme();
                                    if (ThemeManager.getCurrent() != null) {
                                        List<String> names = ThemeManager.getAvailableThemes();
                                        assertTrue("getCurrent() 非 null 时两个内置主题都应已注册: " + names,
                                                names.contains("element-light") && names.contains("element-dark"));
                                    }
                                }
                            } catch (Throwable e) {
                                failure.compareAndSet(null, e);
                            }
                        }
                    });
                    t.start();
                    workers.add(t);
                }
                start.countDown();
                for (Thread t : workers) {
                    t.join(TimeUnit.SECONDS.toMillis(30));
                    assertFalse("并发首访不应卡住", t.isAlive());
                }
                if (failure.get() != null) {
                    throw new AssertionError("并发首访抛了异常", failure.get());
                }
                List<String> names = ThemeManager.getAvailableThemes();
                assertEquals(1, Collections.frequency(names, "element-light"));
                assertEquals(1, Collections.frequency(names, "element-dark"));
            }
        } finally {
            liveThemes.clear();
            liveThemes.putAll(savedThemes);
            currentField.set(null, savedCurrent);
        }
    }
}
