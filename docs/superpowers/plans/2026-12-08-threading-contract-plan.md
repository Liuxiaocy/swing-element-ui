# 全局切换的线程契约（批次二 · 5）实施计划

> **Goal**：`ThemeManager.setCurrent`、`setDensity`、`AstMessages.setLocale` 有窗口显示时整个切换在 EDT 上执行；
> 静态状态线程安全；违规调用告警一次；自检里依赖「主线程切换立即生效」的写法改到 EDT 上。
>
> **Architecture**：新增零依赖的 `org.swelement.core.GlobalSwitch`，三个入口经它分发（EDT / 没有窗口 → 同步；
> 有窗口的后台调用 → 投递到 EDT 并告警一次）。「有没有窗口显示」是包私有的接缝，检查不开窗口。
>
> **Tech Stack**：Java 8（JDK 8/11/17/21）、JUnit 4、Python 3 门禁脚本。
>
> **Spec**：`docs/superpowers/specs/2026-12-08-threading-contract-design.md`。

## 全局约束

- 在工作树 `D:\Program Files\code\swing-element-ui-wt`（分支 `feat/batch-2-thread-contract`）里做，实现者不提交；
  全量门禁绿了之后一次提交，快进 `main`。推送只在用户要求时做。
- 编译、自检串行：动手前确认没有别的编译或自检在跑。不碰 `McpServer`（主仓 PID 25748，从主仓 12-07 的 `out/` 运行）。
- 新增 Java 文件、`docs/superpowers/**/*.md` 用 CRLF；`tools/*.py` 保持 LF；`.bat` 是 CRLF。
- 存量 `selfCheck` 只改已有断言、只把「切换 + 断言」挪到 EDT 上，不加新检查；新检查写 JUnit，不开窗口。
- Java 注释里不写反斜杠加 u 的 Unicode 转义。文档里不写死门禁项数。
- 改规则先记 `docs/decision-log.md`，再改规范正文。
- 临时脚本用 Write 工具写到主仓 `tmp-scratch/`；每条命令后跟 `echo "… exit=$?"`。

## 任务 1：`GlobalSwitch`（TDD）

**文件**：
- 新建 `src/org/swelement/core/GlobalSwitch.java`
- 新建 `test/java/org/swelement/core/GlobalSwitchTest.java`

### 步骤

1. 从本计划抽出 `GlobalSwitchTest.java`，转 CRLF，`out/` 里还没有 `GlobalSwitch`，编译不过——**红**。
   `python tmp-scratch/run-test-full.py "<工作树>" test/java/org/swelement/core/GlobalSwitchTest.java org.swelement.core.GlobalSwitchTest <输出文件>`
2. 抽出 `GlobalSwitch.java`，转 CRLF，编译进 `out/`，再跑第 1 步的命令——**绿**，`OK (6 tests)`。

<!-- file: test/java/org/swelement/core/GlobalSwitchTest.java -->
```java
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
```

<!-- file: src/org/swelement/core/GlobalSwitch.java -->
```java
package org.swelement.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

/**
 * 全局切换的线程契约（开发规范 §6.2）：主题、密度、语言三个切换入口都经这里执行。库内部使用，应用不必调用。
 * <p>
 * 调用线程是 EDT，或者没有窗口正在显示（离屏自检、报表导出、渲染工具）：切换在调用线程上同步执行。
 * 有窗口正在显示而调用线程不是 EDT：整个切换投递到 EDT，调用立即返回，切换稍后才生效。这是违规调用，
 * 每个入口每个进程告警一次，带上调用位置。
 * <p>
 * 参数校验由入口在调用线程上先做完；「与当前值相同则不切换」和旧值的捕获放在 switcher 里，真正执行时才判断。
 */
public final class GlobalSwitch {

    private static final AstLog.Logger LOG = AstLog.get(GlobalSwitch.class);

    /** 已经告警过的入口（每个入口每个进程一次）。 */
    private static final Set<String> WARNED = Collections.synchronizedSet(new HashSet<String>());

    /** 是否有窗口正在显示。包私有：检查不开窗口，换一个可控的判定来演练「有窗口显示」。 */
    static volatile BooleanSupplier windowsShowing = new BooleanSupplier() {
        public boolean getAsBoolean() {
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                if (w.isShowing()) {
                    return true;
                }
            }
            return false;
        }
    };

    private GlobalSwitch() {
    }

    /**
     * 执行一次全局切换。
     *
     * @param entry 入口名，出现在告警里，如 ThemeManager.setCurrent
     * @param switcher 真正的切换；参数校验已由入口做完
     * @throws IllegalArgumentException switcher 为 null
     */
    public static void run(final String entry, final Runnable switcher) {
        if (switcher == null) {
            throw new IllegalArgumentException("switcher must not be null");
        }
        if (SwingUtilities.isEventDispatchThread() || !windowsShowing.getAsBoolean()) {
            switcher.run();
            return;
        }
        if (WARNED.add(entry)) {
            LOG.warn(entry + " was called off the EDT while windows are showing (" + caller()
                    + "); the switch is posted to the EDT and completes later");
        }
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                try {
                    switcher.run();
                } catch (RuntimeException e) {
                    LOG.error(entry + " failed on the EDT after being posted from another thread", e);
                }
            }
        });
    }

    /** 调用位置：栈上第一个不属于本类和承载入口的两个管理器类的帧。只在告警时算。 */
    private static String caller() {
        final String self = GlobalSwitch.class.getName();
        final String themeManager = "org.swelement.core.theme.ThemeManager";
        final String messages = "org.swelement.framework.util.AstMessages";
        for (StackTraceElement f : new Throwable().getStackTrace()) {
            String c = f.getClassName();
            // 精确匹配（含各自的匿名类）：endsWith 会误跳应用侧的同名类
            if (c.equals(self) || c.startsWith(self + "$") || c.startsWith(themeManager + "$")
                    || c.equals(themeManager) || c.startsWith(messages + "$") || c.equals(messages)) {
                continue;
            }
            return "thread " + Thread.currentThread().getName() + " at " + f;
        }
        return "thread " + Thread.currentThread().getName();
    }
}
```

## 任务 2：`ThemeManager`、`ThemeTransition` 接上契约（TDD）

**文件**：
- 新建 `test/java/org/swelement/core/theme/ThemeManagerTest.java`
- 修改 `src/org/swelement/core/theme/ThemeManager.java`、`src/org/swelement/core/theme/ThemeTransition.java`

### 步骤

1. 抽出 `ThemeManagerTest.java`，转 CRLF。**红**：`GlobalSwitch` 已有，但切换还是同步的——
   「投递之后读到的还是旧值」的断言失败。
   `python tmp-scratch/run-test-full.py "<工作树>" test/java/org/swelement/core/theme/ThemeManagerTest.java org.swelement.core.theme.ThemeManagerTest <输出文件>`
2. 改 `ThemeManager.java`：
   - `import org.swelement.core.GlobalSwitch;`
   - `themes` 字段改成 `private static final Map<String, Theme> themes = Collections.synchronizedMap(new LinkedHashMap<String, Theme>());`
   - `current`、`density` 字段加 `volatile`。
   - `setDensity`、`setCurrent`、`getCurrent`、`getAvailableThemes` 换成下面的写法；`registerTheme`、`ensureDefaultTheme` 加 `synchronized`。
   ```java
       public static void setDensity(final Density d) {
           if (d == null) throw new IllegalArgumentException("density must not be null");
           GlobalSwitch.run("ThemeManager.setDensity", new Runnable() { public void run() {
               if (d == density) return;
               density = d;
               Theme cur = getCurrent();
               fireThemeChanged(cur, cur);
           }});
       }

       public static Theme getCurrent() {
           Theme t = current;
           if (t == null) {
               ensureDefaultTheme();
               t = current;
           }
           return t;
       }

       public static void setCurrent(final String themeName) {
           if (themeName == null) {
               throw new IllegalArgumentException("themeName must not be null");
           }
           if (themes.get(themeName) == null) {
               throw new IllegalArgumentException("theme not found: " + themeName);
           }
           GlobalSwitch.run("ThemeManager.setCurrent", new Runnable() { public void run() {
               Theme newTheme = themes.get(themeName);
               Theme oldTheme = current;
               if (newTheme == null || (oldTheme != null && oldTheme.getName().equals(themeName))) {
                   return;   // 校验之后主题没了（本库没有注销接口，防御）；同名不触发通知
               }
               ThemeTransition.crossFade(new Runnable() { public void run() {
                   current = newTheme;
                   fireThemeChanged(oldTheme, newTheme);
               }});
           }});
       }

       public static List<String> getAvailableThemes() {
           synchronized (themes) {
               return new ArrayList<String>(themes.keySet());
           }
       }
   ```
   两个方法的 javadoc 各补一句线程契约（见设计文档 §2）。`setDensity` 注释里「组件默认钩 revalidate+repaint 后按新梯重排」
   与事实不符（基类默认只 `repaint()`），去掉这半句。
3. 改 `ThemeTransition.java`：`active` 加 `volatile`；`crossFade` 的直行条件加上
   `|| !javax.swing.SwingUtilities.isEventDispatchThread()`，注释「快照要画活着的组件树、往里加覆盖层，只能在 EDT 上做；
   不在 EDT 上就不截图，直接切换」；类注释最后一段改成「不在 EDT 上调用时不截图，直接执行切换
   （{@code ThemeManager.setCurrent} 的线程契约保证有窗口显示时切换在 EDT 上执行）」。
4. **绿**：`ThemeManagerTest` `OK (5 tests)`；`ThemeManager`、`ThemeTransition` 的自检退出码 0。

<!-- file: test/java/org/swelement/core/theme/ThemeManagerTest.java -->
```java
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
```

## 任务 3：`AstMessages` 接上契约，堵住旧包写回（TDD）

**文件**：
- 修改 `test/java/org/swelement/framework/util/AstMessagesTest.java`（增两个用例和一个辅助方法）
- 修改 `src/org/swelement/framework/util/AstMessages.java`

### 步骤

1. 在 `AstMessagesTest` 末尾加下面的两个用例和辅助方法。**红**：`aBackgroundLocaleSwitchIsPostedWhenWindowsAreShowing`
   里「投递之后读到的还是旧语言」失败；`aLoadStartedBeforeTheSwitchDoesNotOverrideTheNewLocale` 里切换之后取到的还是中文。
2. 改 `AstMessages.java`：
   - `import org.swelement.core.GlobalSwitch;`
   - `LocaleChangeListener` 的类注释里「须 EDT 注册/触发（setLocale 在 EDT 上调用，广播同步内联）」改成指向契约。
   - `setLocale`、`get` 换成下面的写法。
   ```java
       public static void setLocale(final Locale l) {
           if (l == null) throw new IllegalArgumentException("locale must not be null");
           GlobalSwitch.run("AstMessages.setLocale", new Runnable() { public void run() {
               Locale old;
               synchronized (AstMessages.class) {
                   // 与 get 的懒加载同一段临界区：清缓存和发布新语言之间，不夹着一次旧语言包的写回
                   old = locale;
                   bundle = null;
                   loadFailedFor = null;
                   locale = l;
               }
               if (!old.equals(l)) fireLocaleChanged(old, l);
           }});
       }

       // get(key) 的加载段
           ResourceBundle b = bundle;
           while (b == null) {
               synchronized (AstMessages.class) {
                   b = bundle;                               // 等锁期间别的线程可能已经加载好了
                   if (b != null) break;
                   Locale target = locale;
                   if (target.equals(loadFailedFor)) break;  // 这一语言已经试过：资源包整个不在类路径上（见 loadBundle）
                   ResourceBundle loaded = loadBundle(target);
                   if (target.equals(locale)) {             // 同锁不变量下的第二道防线：setLocale 与本段同一段临界区，
                                           // 加载期间语言本不会变；防线防的是将来把 setLocale 挪出临界区的回归
                       if (loaded == null) loadFailedFor = target;
                       b = bundle = loaded;
                       break;
                   }
               }
           }
   ```
3. **绿**：`AstMessagesTest` `OK (6 tests)`；`AstMessages` 自检退出码 0。

   ```java
       /** 换掉 GlobalSwitch 的「有窗口显示」判定（包私有字段，经反射）。返回原值，用完复原。 */
       private static Object windowsShowing(boolean showing) throws Exception {
           java.lang.reflect.Field f = org.swelement.core.GlobalSwitch.class.getDeclaredField("windowsShowing");
           f.setAccessible(true);
           Object original = f.get(null);
           final boolean value = showing;
           f.set(null, new java.util.function.BooleanSupplier() {
               public boolean getAsBoolean() { return value; }
           });
           return original;
       }

       private static void restoreWindowsShowing(Object original) throws Exception {
           java.lang.reflect.Field f = org.swelement.core.GlobalSwitch.class.getDeclaredField("windowsShowing");
           f.setAccessible(true);
           f.set(null, original);
       }

       /** 等 EDT 把排着的事做完。 */
       private static void drainEdt() throws Exception {
           javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
       }

       /**
        * 线程契约（开发规范 §6.2）：有窗口显示时从别的线程切换语言，切换投递到 EDT、调用立即返回。
        * 不开窗口：判定经反射换成「有窗口」，并把 EDT 挡在闸前。演练产生的告警自己接住（门禁见
        * GlobalSwitch 行即红），并断言告警带入口名。
        */
       @Test
       public void aBackgroundLocaleSwitchIsPostedWhenWindowsAreShowing() throws Exception {
           AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
           final java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
           javax.swing.SwingUtilities.invokeLater(new Runnable() { public void run() {
               try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
           }});
           Object predicate = windowsShowing(true);
           try {
               final java.io.ByteArrayOutputStream warnBuf = new java.io.ByteArrayOutputStream();
               final java.io.PrintStream originalErr = System.err;
               try {
                   System.setErr(new java.io.PrintStream(warnBuf, true, "UTF-8"));   // 演练「后台投递」的告警自己接住（门禁见 GlobalSwitch 行即红）
                   AstMessages.setLocale(Locale.ENGLISH);
               } finally {
                   System.setErr(originalErr);
               }
               String warns = new String(warnBuf.toByteArray(), StandardCharsets.UTF_8);
               assertTrue(warns, warns.contains("[WARN] GlobalSwitch: AstMessages.setLocale was called off the EDT"));
               assertEquals("投递之后读到的还是旧语言", Locale.SIMPLIFIED_CHINESE, AstMessages.getLocale());
               assertEquals("报工", AstMessages.get("woreport.form.submit"));
               gate.countDown();
               drainEdt();
               assertEquals("放行之后切换生效", Locale.ENGLISH, AstMessages.getLocale());
               assertEquals("Report", AstMessages.get("woreport.form.submit"));
           } finally {
               gate.countDown();
               try { drainEdt(); } catch (Throwable ignore) { }   // 恢复优先于传播：断言失败也得放开 EDT、还原判定
               restoreWindowsShowing(predicate);
               AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
           }
       }

       /**
        * 切换之前开始的一次语言包加载，不得在切换之后把旧语言包写回缓存。读者停在加载基础包（中文）的半路，
        * 这时另一个线程切到英文：之后的取值必须是英文。用一个会停在半路的类加载器确定性地摆出这个交错。
        */
       @Test
       public void aLoadStartedBeforeTheSwitchDoesNotOverrideTheNewLocale() throws Exception {
           ClassLoader realLoader = AstMessages.loader;
           final java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
           try {
               AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);          // 基础包还没加载进缓存
               final java.util.concurrent.CountDownLatch entered = new java.util.concurrent.CountDownLatch(1);
               AstMessages.loader = new ClassLoader(realLoader) {
                   @Override public java.io.InputStream getResourceAsStream(String name) {
                       if (name.endsWith("messages.properties")) {       // 只有基础包（中文）会走到这里
                           entered.countDown();
                           try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                       }
                       return super.getResourceAsStream(name);
                   }
               };
               final String[] read = new String[1];
               final java.util.concurrent.atomic.AtomicReference<Throwable> failure =
                       new java.util.concurrent.atomic.AtomicReference<Throwable>();
               Thread reader = new Thread(new Runnable() { public void run() {
                   try { read[0] = AstMessages.get("woreport.form.submit"); } catch (Throwable t) { failure.set(t); }
               }});
               Thread switcher = new Thread(new Runnable() { public void run() {
                   try { AstMessages.setLocale(Locale.ENGLISH); } catch (Throwable t) { failure.set(t); }
               }});
               reader.start();
               assertTrue("读者应进入加载", entered.await(10, TimeUnit.SECONDS));
               switcher.start();
               // 切换线程要么已经返回（它不等读者），要么阻塞在临界区上（它排在读者后面）：两种情况到齐再放行读者
               long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
               while (switcher.isAlive() && switcher.getState() != Thread.State.BLOCKED
                       && System.nanoTime() < deadline) {
                   Thread.sleep(5);
               }
               gate.countDown();
               reader.join(TimeUnit.SECONDS.toMillis(10));
               switcher.join(TimeUnit.SECONDS.toMillis(10));
               assertFalse(reader.isAlive());
               assertFalse(switcher.isAlive());
               if (failure.get() != null) {
                   throw new AssertionError("读者或切换线程抛了异常", failure.get());
               }
               assertEquals("读者按它开始时的语言取值", "报工", read[0]);
               assertEquals(Locale.ENGLISH, AstMessages.getLocale());
               assertEquals("切换之后取的是新语言：切换前开始的那次加载不得把旧语言包写回缓存",
                       "Report", AstMessages.get("woreport.form.submit"));
           } finally {
               gate.countDown();                     // 先放行再恢复：读者可能还持着 AstMessages.class 的监视器
               AstMessages.loader = realLoader;
               AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
           }
       }
   ```
   两个用例用到的常量：`TimeUnit`（补 `import java.util.concurrent.TimeUnit;`）、`assertFalse`（已有）。
   读者/切换线程的 `getState() == BLOCKED` 依赖 `setLocale` 在 `AstMessages.class` 上等monitor，这是新代码的行为；
   旧代码里切换线程直接返回，同样能让循环结束。

## 任务 4：门禁标记与文档

1. `tools/run-checks.py`：`LISTENER_TOLERATED` 下面加 `THREAD_CONTRACT_MARK = "GlobalSwitch: "`（注释：线程契约告警行，
   自检在非 EDT 上、有窗口显示时切换；合法的演练自己接住 `System.err`），`run_checked` 的判定扩成「含缺键标记且不含容错」
   或「含线程契约标记」。
2. 决策日志：新条目「全局切换的线程契约（2026-12-08）」——三条路径、为什么异步而不是 `invokeAndWait`、为什么整个切换而不只是广播、
   告警为什么带调用帧、`AstMessages` 的写回竞态、顺带发现的两条。
3. 规范 §6.2：删「迁移中」两条，换成契约正文（见设计文档 §2）；§15 清单加一条「切换主题、密度、语言放在 EDT 上，或在没有窗口显示时做（§6.2）」。
4. `CHANGELOG.md` `[未发布]` 顶部加「行为变更 · feat(core,framework): 全局切换的线程契约」。
5. 其余文档：`docs/framework/i18n.md`（线程一句）、`docs/deep-dive/listener-lifecycle.md`（广播线程那段）、
   `docs/deep-dive/theme.md`（补一段线程说明）、`CONTRIBUTING.md`（清单）。`docs/offline.html` 重新生成。

## 任务 5：全量门禁第一遍，改自检

1. 后台跑全量门禁（`build.bat` → `run-checks.py` → `--junit` → `run-tests.bat`）。
2. 红的自检和 `GlobalSwitch: ` 告警行点名的自检，逐处看：把「切换 + 断言」包进 `SwingUtilities.invokeAndWait`，断言不动。
   改一处、单跑一处（`python tools/run-checks.py --single <FQCN>`）。清单和改法记进本文的执行记录。
3. 再跑全量门禁到绿。

## 任务 6：突变检查、三个 JDK、审查、提交

1. 突变检查（`tmp-scratch/mutation-tc.py`）：三条路径各一个、告警不去重、调用帧不跳过管理器、投递后抛异常不留痕、
   `get` 的写回守卫去掉、`setLocale` 不进临界区、`crossFade` 去掉 EDT 判断、`themes` 去掉同步。
2. `GlobalSwitchTest`、`ThemeManagerTest`、`AstMessagesTest` 在 JDK 8u311、Temurin 8u514、JDK 26 各跑一遍。
3. 两路只读审查（正确性 / 质量与规范），处理发现。
4. 全量门禁、`eol-check.py`、一次提交 `feat(core,framework): 全局切换的线程契约，有窗口显示时切换在 EDT 上执行`，
   快进 `main`，删工作树和分支。不推送。

## 执行记录

（2026-12-08。按任务记实际输出和偏差；证据文件在主仓 `tmp-scratch/`，不进版本库。）

### 任务 1：`GlobalSwitch`

- **红**：`GlobalSwitchTest` 编译不过，14 个「找不到符号 `GlobalSwitch`」。**绿**：第一版有一处失败——
  `caller()` 用 `startsWith(类名)` 跳自己的栈帧，测试类 `GlobalSwitchTest` 同前缀被误跳，告警里带的是 JUnit 的帧；
  改成精确匹配（同类或其 `$` 嵌套）后 `OK (6 tests)`。计划里写的 `OK (7 tests)` 是笔误，已改。
- JDK 8u311、Temurin 8u514、JDK 26.0.2 各一遍 `OK (6 tests)`（审查加固后的最终版再各跑一遍，同样绿）。

### 任务 2：`ThemeManager`、`ThemeTransition`

- 第一次红不是要抓的东西：JUnit 的 JVM 里没人注册过内置主题，`setCurrent("element-light")` 全部
  「theme not found」。给测试补 `@Before { ThemeManager.getCurrent(); }` 后，红剩下正确的一条：
  「投递之后读到的还是旧主题 expected:<element-[light]> but was:<element-[dark]>」。
- 接线后 `OK (5 tests)`；`ThemeManager`、`ThemeTransition` 自检退出码 0。`setDensity` javadoc 里
  「组件默认钩 revalidate+repaint 后按新梯重排」与事实不符（基类默认只 `repaint()`），这半句已删；
  `Density` 类注释里同一句保留，作为「顺带发现」的记录。

### 任务 3：`AstMessages`

- **红**两条都在点上：「切换之后取的是新语言 … expected:<[Report]> but was:<[报工]>」（旧包写回）、
  「投递之后读到的还是旧语言 expected:<zh_CN> but was:<en>」（未投递）。**绿**：`OK (6 tests)`，
  `AstMessages` 自检退出码 0。

### 任务 4：门禁标记与文档

- `python tools/run-checks.py --single LogDirectWriteCheck`：`ALL 1 CHECKS PASSED`（`--single` 不跑工具
  编译步，先手动把五个静态门禁编译进 `out`）。文档九处改完，`docs/offline.html` 重新生成
  （`theme.md` 的新线程段落确认在离线页里）。

### 任务 5：全量门禁第一遍与自检整改

第一遍（`tc-gate-1`）的失败清单，与门禁设计一致：

- **断言失败**（切换被投递、断言读到旧值）：`AstFormDialog:1180`、`AstCrudPage:2808`、
  `AstMasterDetailView:1143`，都是「`setLocale(EN)` + 立即断言英文文案」的 i18n 锚点块。
- **告警行点名**（断言与主题无关所以没炸，但违规行让门禁判红）：`AstProgressOverlay:641`、
  `AstShellPage:1227`，都是「双主题对比度循环 + 主线程 + 窗口开着」。
- **JUnit 通道**：217 个用例全过，但被我两个新演练用例漏到未截获 stderr 的告警行判红。

修法：五处把「切换 + 断言」原样包进 `SwingUtilities.invokeAndWait`（多 catch 重抛 `RuntimeException`；
`AstShellPage` 的 `savedTheme`/`shell` 本就 final），断言一字未动；两个演练用例补 `System.err` 截获，
并顺带断言告警带入口名。五个自检重跑退出码 0、无告警行；JUnit 通道恢复 `ALL 1 CHECKS PASSED`。
第二遍全量门禁 `GATE GREEN`（`ALL 229 CHECKS PASSED`、`JUnit: OK (217 tests)`、`ALL JUNIT TESTS PASSED`，
三阶段日志零条 `GlobalSwitch: `）。取证时预判会红的 `AstWorkOrderReportPage` 实际是绿的——它的自检
整体跑在 EDT 上。

### 任务 6：突变、三 JDK、审查

- 突变检查（`mutation-tc.py`）10 个突变体 9 个被杀（三条路径、告警去重、调用帧、投递异常留痕、
  同名跳过由 `ThemeManager` 自检杀、密度校验留在调用线程、`setLocale` 出临界区）。**M9 按设计存活**：
  「写回守卫去掉」杀不掉，因为 `setLocale` 挪进临界区后「加载期间语言变了」在同锁不变量下不可能发生，
  守卫是第二道防线（防将来把 `setLocale` 挪出临界区的回归——对应突变 M10 是被杀的）。守卫保留，
  注释已改诚实。
- 三个测试类在 8u311、8u514、JDK 26 各绿两遍（审查加固前后各一遍）。
- **两路只读审查**：质量路零阻塞零应改，一条建议（截获流显式 UTF-8）已采纳。正确性路零阻塞、
  四条应改全部修复：`ensureDefaultTheme` 注册第一个主题就发布 `current`，并发首访会吃「theme not found」
  ——改为先注册全、最后发布（借 `volatile` 的 happens-before）；并发首访用例其实没测到并发
  （`@Before` 已备好状态）——重写为反射清空主题表（`final` 字段清内容不换对象）、三轮 × 8 线程真抢首访，
  并在工作线程断言「`getCurrent()` 非 null 时两个内置主题都已注册」，连跑五轮绿；两个新用例的失败路径
  会锁死 EDT 或死锁在恢复上——外层 `try` 提前、`gate.countDown()` 挪进 `finally` 且排在恢复之前、
  工作线程失败改 `AtomicReference`。另采纳五条建议：`caller()` 全限定名精确匹配（含匿名类）、两个
  `@After` 恢复优先于传播、补 `setCurrent(null)`/`setLocale(null)` 调用线程校验用例、
  `AstProgressOverlay` 新 catch 补 `disposeTxFrame`、`run-checks.py` 模块注释补线程契约标记。
- 修复后：并发用例五轮绿、三 JDK 绿、突变 9/10 + M9 存活、`ThemeManager`/`AstProgressOverlay` 自检绿。

### 门禁与收尾

第三遍全量门禁（审查修复后）：`build exit=0`、`ALL 229 CHECKS PASSED`、`JUnit: OK (217 tests)`
（`--junit` 与 `run-tests.bat` 两入口一致）、`ALL JUNIT TESTS PASSED`，`GATE GREEN`。JUnit 套件从
204 增到 217（`GlobalSwitchTest` 6 + `ThemeManagerTest` 5 + `AstMessagesTest` 增 2）。换行：23 个变更
文件，22 个纯 CRLF，`tools/run-checks.py` 保持 LF，无混用。门禁跑完之后只改过本节（纯文字），
改完用快检重跑了 `DocSnippetCheck`。
