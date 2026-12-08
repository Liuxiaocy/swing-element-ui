package org.swelement.framework.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Scanner;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * AstMessages 取文案的 JUnit 检查（开发规范 §12.1）。缺键回落键名本身并告警一次
 * 是预期行为，但告警不该漏进 JUnit 通道的输出——tools/run-checks.py 对自检输出里
 * 出现 AstLog 的缺键告警行（[WARN] AstMessages: …）判失败，所以这里自捕 System.err（finally 恢复，不泄漏到后续用例）。
 */
public class AstMessagesTest {

    @Test
    public void missingKeyFallsBackToTheKeyItself() {
        // javadoc 约定「永不抛」：开不开 -ea 都一样，缺键只回落
        PrintStream originalErr = System.err;
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        System.setErr(new PrintStream(first, true));
        String value;
        try {
            value = AstMessages.get("zz.no-such-key");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("缺键应返回键名本身", "zz.no-such-key", value);
        String[] lines = new String(first.toByteArray(), StandardCharsets.UTF_8).split("\r?\n");
        int marked = 0;
        for (String line : lines) {
            if (line.startsWith("[WARN] AstMessages: ") && line.contains("zz.no-such-key")) {
                marked++;
            }
        }
        assertEquals("第一次调用后应恰有一条缺键告警（含来源与键名）", 1, marked);

        // 第二次调用同样的键：每键每进程只告警一次，捕获内容不再增加
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        System.setErr(new PrintStream(second, true));
        try {
            assertEquals("zz.no-such-key", AstMessages.get("zz.no-such-key"));
        } finally {
            System.setErr(originalErr);
        }
        assertTrue("第二次调用不应再产生告警输出",
                second.toByteArray().length == 0);
    }

    /**
     * 没有语言包的 locale 回落到基础包（zh-CN 内容）——类注释与自检③写明的取值链。
     * 缺陷：ResourceBundle 找不到目标语言包时会先按 JVM 默认语言再找一轮，所以英文系统上
     * {@code ja} 拿到的是英文，行为随运行机器的系统语言而变（GitHub windows-latest 的系统语言
     * 是 en-US，CI 上 AstMessages 自检因此失败）。这里临时把默认语言改成英文来复现。
     */
    @Test
    public void unsupportedLocaleFallsBackToBaseBundleRegardlessOfSystemLocale() {
        Locale originalDefault = Locale.getDefault();
        Locale original = AstMessages.getLocale();
        try {
            Locale.setDefault(Locale.ENGLISH);
            AstMessages.setLocale(Locale.JAPANESE);
            assertEquals("没有语言包的 locale 应取基础包的值", "信息", AstMessages.get("common.title.info"));
        } finally {
            Locale.setDefault(originalDefault);
            AstMessages.setLocale(original);
        }
    }

    /**
     * zh_CN 语言包删除后（2026-12-08 两处同步：基础包 + en 包），zh_CN 取的就是基础包：
     * 先断言类路径上确实没有 zh_CN 包了，再逐键比对 zh_CN 与 ROOT 的取值相同。
     */
    @Test
    public void simplifiedChineseReadsTheBaseBundle() throws Exception {
        assertNull("messages_zh_CN.properties 应已删除（文案两处同步）", AstMessages.class.getClassLoader()
                .getResource("org/swelement/resources/messages_zh_CN.properties"));
        Locale original = AstMessages.getLocale();
        try {
            // 键集直接读文件，不走 ResourceBundle.getBundle 的默认 Control：ResourceBundle 的缓存只按
            // （包名、语言、类加载器）区分，不区分 Control，默认 Control 在 JDK 8 上按 ISO-8859-1 读。
            // 直读文件还避免往应用类加载器的缓存槽里塞条目——AstMessages 自身经垫片加载器取包、键已
            // 隔离（见 aDefaultControlLoadBeforehandDoesNotPoisonTheLookups），这里不再依赖那层保护。
            java.util.ResourceBundle base;
            try (java.io.InputStream in = AstMessages.class.getClassLoader()
                    .getResourceAsStream("org/swelement/resources/messages.properties")) {
                assertNotNull("基础包应能在类路径上取到", in);
                base = new java.util.PropertyResourceBundle(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            }
            java.util.Set<String> keys = base.keySet();
            AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
            java.util.Map<String, String> zhValues = new java.util.HashMap<String, String>();
            for (String k : keys) {
                zhValues.put(k, AstMessages.get(k));
            }
            AstMessages.setLocale(Locale.ROOT);
            for (String k : keys) {
                assertEquals("zh_CN 应回落基础包，与 ROOT 取同值: " + k, AstMessages.get(k), zhValues.get(k));
            }
        } finally {
            AstMessages.setLocale(original);
        }
    }

    /**
     * 资源包整个不在类路径上（打包或部署的错误）：界面显示键名，只打一条 error 说明原因。
     * 原先这种情况被代码内嵌的默认表悄悄盖住，界面上看不出任何异常。换一个找不到任何资源的类加载器来演练。
     */
    @Test
    public void missingBundlesShowKeysAndExplainOnce() throws Exception {
        ClassLoader realLoader = AstMessages.loader;
        Locale original = AstMessages.getLocale();
        PrintStream originalErr = System.err;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setErr(new PrintStream(captured, true, "UTF-8"));
        try {
            AstMessages.loader = new ClassLoader(null) { };
            AstMessages.setLocale(Locale.ENGLISH);          // 清掉缓存，下一次取值重新加载
            assertEquals("zz.gone-1", AstMessages.get("zz.gone-1"));
            assertEquals("zz.gone-2", AstMessages.get("zz.gone-2"));
            AstMessages.setLocale(Locale.FRENCH);           // 再切一次语言：说明不重复打
            assertEquals("zz.gone-3", AstMessages.get("zz.gone-3"));
        } finally {
            AstMessages.loader = realLoader;
            AstMessages.setLocale(original);
            System.setErr(originalErr);
        }
        java.util.List<String> errors = new java.util.ArrayList<String>();
        for (String line : new String(captured.toByteArray(), StandardCharsets.UTF_8).split("\r?\n")) {
            if (line.startsWith("[ERROR] AstMessages: ")) {
                errors.add(line);
            }
            assertFalse("资源包缺失时不逐键告警: " + line, line.startsWith("[WARN] AstMessages: "));
        }
        assertEquals("说明资源包缺失的 error 应只有一条", 1, errors.size());
        assertTrue(errors.get(0), errors.get(0).contains(AstMessages.BUNDLE_BASE));
    }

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
    /**
     * 缓存键串味的防御（决策日志其六）：应用若抢在库之前用默认 Control 读过同一资源包，
     * JDK 8 上那份按 ISO-8859-1 解码的基础包进了缓存；ResourceBundle 的缓存键只含
     * （包名、语言、类加载器）不含 Control，库随后的 UTF-8 Control 查找会命中它，中文变乱码。
     * 修复后库经私有垫片加载器取包（键按加载器隔离），不再串味。
     * 演示放在独立 JVM（{@link CachePoisonProbe}，AstLogTest 的探针同款）：基础包的缓存槽
     * （包名 + ROOT + 加载器）全语言共享、先到先得，本套件的其他用例会先把干净的那份装进去，
     * 同 JVM 里污染演示不了；全新 JVM 里污染必先占槽。JDK 9 起默认编码就是 UTF-8（JEP 226），
     * 本用例在那些版本上无论修不修都绿——红只出现在 JDK 8 上。
     */
    @Test
    public void aDefaultControlLoadBeforehandDoesNotPoisonTheLookups() throws Exception {
        String javaBin = new File(System.getProperty("java.home"), "bin" + File.separator + "java").getPath();
        Process process = new ProcessBuilder(javaBin, "-Dfile.encoding=UTF-8",
                "-cp", System.getProperty("java.class.path"),
                CachePoisonProbe.class.getName())   // 先例（AstLogTest）同款：不写死字符串，改名时跟得住
                .redirectErrorStream(true).start();
        String out;
        try (Scanner scanner = new Scanner(process.getInputStream(), "UTF-8").useDelimiter("\\A")) {
            out = scanner.hasNext() ? scanner.next() : "";
            assertTrue("探针应在 30s 内退出（stdout: " + out + "）",
                    process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();   // 超时/中断路径不留孤儿进程
            }
        }
        assertTrue("探针应正常退出（stdout: " + out + "）", process.exitValue() == 0);
        assertTrue("应用先用默认 Control 读过之后，库里取到的仍应是干净的中文（stdout: " + out + "）",
                out.contains("RESULT=CLEAN"));
        assertFalse("缓存被污染了（stdout: " + out + "）", out.contains("RESULT=POISONED"));
    }
}
