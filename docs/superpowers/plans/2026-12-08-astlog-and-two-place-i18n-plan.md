# 日志门面 AstLog 与文案两处同步（批次二 · 4）实施计划

> **Goal**：产品代码的全部控制台直写改走零依赖的日志门面 `org.swelement.core.AstLog`，文案从四处同步
> 收敛到两处（删除代码内嵌的 `DEFAULTS` 表和 `messages_zh_CN.properties`），并加一道静态门禁防止回潮。
>
> **Architecture**：`AstLog` 放在最底层的 `core` 包，默认输出端每次现取 `System.err`，行格式
> `[级别] 来源: 消息`；每个类一个静态记录器字段。`AstMessages` 的取值链收成两级（当前语言包的父链通到
> 基础包 → 键名）。`tools/LogDirectWriteCheck` 照 `RuntimeAssertCheck` 的口径扫产品代码。
>
> **Tech Stack**：Java 8（JDK 8/11/17/21 都要过）、JUnit 4、Python 3 门禁脚本、批处理。
>
> **Spec**：`docs/superpowers/specs/2026-12-08-astlog-and-two-place-i18n-design.md`。
> 用户 2026-12-08 裁定：计划写好后直接开工，不单独等过目。

## 全局约束

- 在工作树 `D:\Program Files\code\swing-element-ui-wt`（分支 `feat/batch-2-astlog-threading-disabled`）里做，
  实现者不提交；全量门禁绿了之后一次提交，快进 `main`。推送只在用户要求时做。
- 编译、自检串行：动手前确认没有别的编译或自检在跑。不碰 `McpServer`（主仓 PID 25748）。
- 新增 Java 文件、`docs/superpowers/**/*.md` 用 CRLF；`tools/*.py` 保持 LF；`.bat` 是 CRLF。
  换行用字节计数核对（`python tmp-scratch/eol-check.py <repo>`）。
- 存量 `selfCheck` 只改已有断言，不加新检查；新检查写 JUnit（`test/java/org/swelement/<包>/<类名>Test.java`，
  `org.junit.Assert`，不开窗口，不依赖机器的默认语言和默认字符集）。
- 产品代码不写运行期 `assert`。注释里不写 `\uXXXX` 这种会被当成 Unicode 转义的东西。
- 文档里不写死门禁项数（“以 `run-checks.bat` 为准”）；`run-checks.bat` 自己的编号和尾行除外，它要改准。
- 改规则先记 `docs/decision-log.md`，再改规范正文。
- 临时脚本一律用 Write 工具写到主仓 `tmp-scratch/`（不进版本库），不在 Bash 里内联带反斜杠转义的 Python。
- 每条命令后面跟 `echo "… exit=$?"`；用 `python`，不用 `python3`；不在复合命令里 `cd` 到别的目录。
- 1.16.0 的发布底稿不动：`CHANGELOG.md` 的 `[未发布]` 只追加本批的条目。

## 任务 1：`AstLog`（TDD）

**文件**：
- 新建 `src/org/swelement/core/AstLog.java`
- 新建 `test/java/org/swelement/core/AstLogTest.java`
- 新建 `test/java/org/swelement/core/LogLevelPropertyProbe.java`（子进程探针，不是测试类）

### 步骤

1. 用 `tmp-scratch/plan-extract.py` 从本计划抽出三个文件（两个测试文件先抽，`AstLog.java` 第 3 步再抽）。
   新文件转 CRLF：`python tmp-scratch/to-crlf.py <文件>`。
2. **红**：`AstLog` 还不存在，`AstLogTest` 编译不过。
   `python tmp-scratch/run-test-full.py "<工作树>" test/java/org/swelement/core/AstLogTest.java org.swelement.core.AstLogTest <输出文件>`
   期望：输出里有 `cannot find symbol`、指向 `AstLog`。把结论记进本文“执行记录”。
3. 抽出 `AstLog.java`，转 CRLF，编译进 `out/`：
   `"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -J-Dfile.encoding=UTF-8 -encoding UTF-8 -nowarn -cp out -d out src/org/swelement/core/AstLog.java`
4. **绿**：再跑第 2 步的命令，期望 `OK (N tests)`。
5. 核对：`grep-u.py` 查 `src/org/swelement/core/AstLog.java` 里没有 `\u` 字样（防注释里的 Unicode 转义）。

### 验证

- `AstLogTest` 先红后绿的输出留档 `tmp-scratch/astlog-red.txt`、`astlog-green.txt`。

<!-- file: test/java/org/swelement/core/LogLevelPropertyProbe.java -->
```java
package org.swelement.core;

/** {@code AstLogTest.thresholdPropertyIsReadAtStartup} 的子进程探针：各打一条 debug 和一条 warn，原样留在标准错误上。 */
public final class LogLevelPropertyProbe {

    private LogLevelPropertyProbe() {
    }

    public static void main(String[] args) {
        AstLog.Logger log = AstLog.get(LogLevelPropertyProbe.class);
        log.debug("d");
        log.warn("w");
    }
}
```

<!-- file: test/java/org/swelement/core/AstLogTest.java -->
```java
package org.swelement.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * AstLog 的 JUnit 检查（开发规范 §12.1）：行格式、阈值、输出端替换、编码转义、启动阈值属性。
 * 每个用例自己截获 {@code System.err} 并在 finally 里恢复；阈值、输出端和编码属性在
 * {@link #restoreGlobalState()} 里复原，不把状态泄漏给后续用例。断言不依赖机器的默认字符集和默认语言。
 */
public class AstLogTest {

    private static final String NL = System.lineSeparator();

    private static final AstLog.Logger LOG = AstLog.get(AstLogTest.class);

    private final PrintStream originalErr = System.err;
    private final AstLog.Level originalLevel = AstLog.getLevel();
    private final String originalEncoding = System.getProperty(AstLog.ENCODING_PROPERTY);

    @After
    public void restoreGlobalState() {
        AstLog.setSink(null);
        AstLog.setLevel(originalLevel);
        if (originalEncoding == null) {
            System.clearProperty(AstLog.ENCODING_PROPERTY);
        } else {
            System.setProperty(AstLog.ENCODING_PROPERTY, originalEncoding);
        }
        System.setErr(originalErr);
    }

    /** 开始截获 System.err（UTF-8），返回缓冲区；调用方负责在 finally 里恢复。 */
    private static ByteArrayOutputStream startCapture() throws UnsupportedEncodingException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        System.setErr(new PrintStream(buf, true, "UTF-8"));
        return buf;
    }

    private static String captured(ByteArrayOutputStream buf) {
        return new String(buf.toByteArray(), StandardCharsets.UTF_8);
    }

    @Test
    public void lineCarriesLevelLoggerAndMessage() throws Exception {
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.warn("remote fetch failed for 'abc'");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: remote fetch failed for 'abc'" + NL, captured(buf));
    }

    @Test
    public void nullMessageIsWrittenAsNull() throws Exception {
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.warn(null);
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: null" + NL, captured(buf));
    }

    @Test
    public void throwableStackTraceFollowsTheLine() throws Exception {
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.error("background task failed", new IllegalStateException("kaboom"));
        } finally {
            System.setErr(originalErr);
        }
        String out = captured(buf);
        assertTrue(out, out.startsWith("[ERROR] AstLogTest: background task failed" + NL));
        assertTrue(out, out.contains("java.lang.IllegalStateException: kaboom" + NL));
        assertTrue(out, out.contains(NL + "\tat org.swelement.core.AstLogTest.throwableStackTraceFollowsTheLine("));
    }

    @Test
    public void levelsBelowTheThresholdAreNotWritten() throws Exception {
        AstLog.setLevel(AstLog.Level.INFO);
        assertFalse(AstLog.enabled(AstLog.Level.DEBUG));
        assertTrue(AstLog.enabled(AstLog.Level.INFO));
        ByteArrayOutputStream info = startCapture();
        try {
            LOG.debug("d");
            LOG.info("i");
            LOG.warn("w");
            LOG.error("e");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[INFO] AstLogTest: i" + NL + "[WARN] AstLogTest: w" + NL + "[ERROR] AstLogTest: e" + NL,
                captured(info));

        AstLog.setLevel(AstLog.Level.WARN);
        ByteArrayOutputStream warn = startCapture();
        try {
            LOG.debug("d");
            LOG.info("i");
            LOG.warn("w");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: w" + NL, captured(warn));
        assertFalse(LOG.isDebugEnabled());

        AstLog.setLevel(AstLog.Level.DEBUG);
        ByteArrayOutputStream debug = startCapture();
        try {
            LOG.debug("d");
        } finally {
            System.setErr(originalErr);
        }
        assertTrue(LOG.isDebugEnabled());
        assertEquals("[DEBUG] AstLogTest: d" + NL, captured(debug));
    }

    @Test(expected = IllegalArgumentException.class)
    public void setLevelRejectsNull() {
        AstLog.setLevel(null);
    }

    @Test
    public void customSinkReceivesStructuredEvents() throws Exception {
        AstLog.setLevel(AstLog.Level.INFO);     // 阈值显式定下：下面假设 debug 不送达，不看 JVM 启动时的属性
        final List<String> events = new ArrayList<String>();
        AstLog.setSink(new AstLog.Sink() {
            @Override
            public void log(AstLog.Level level, String logger, String message, Throwable thrown) {
                events.add(level + "|" + logger + "|" + message + "|" + thrown);
            }
        });
        LOG.debug("below the default threshold, not delivered");
        LOG.warn("w");
        LOG.error("e", new RuntimeException("boom"));
        AstLog.get("AstCheckbox.Group").warn("g");
        assertEquals(Arrays.asList(
                "WARN|AstLogTest|w|null",
                "ERROR|AstLogTest|e|java.lang.RuntimeException: boom",
                "WARN|AstCheckbox.Group|g|null"), events);

        // 自定义输出端在位时，默认输出端一个字都不写
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.warn("still to the sink");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("", captured(buf));
    }

    @Test
    public void nullSinkRestoresTheDefaultOutput() throws Exception {
        AstLog.setSink(new AstLog.Sink() {
            @Override
            public void log(AstLog.Level level, String logger, String message, Throwable thrown) {
                // 丢弃
            }
        });
        ByteArrayOutputStream swallowed = startCapture();
        try {
            LOG.warn("to the sink");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("", captured(swallowed));

        AstLog.setSink(null);
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.warn("back to default");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: back to default" + NL, captured(buf));
    }

    @Test
    public void everyWriteGoesToTheCurrentSystemErr() throws Exception {
        ByteArrayOutputStream first = startCapture();
        try {
            LOG.warn("one");
        } finally {
            System.setErr(originalErr);
        }
        ByteArrayOutputStream second = startCapture();
        try {
            LOG.warn("two");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: one" + NL, captured(first));
        assertEquals("[WARN] AstLogTest: two" + NL, captured(second));
    }

    @Test
    public void encodableTextIsHandedToSystemErrAsIs() throws Exception {
        System.setProperty(AstLog.ENCODING_PROPERTY, "UTF-8");
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.warn("\u7F3A\u5C11\u6587\u6848\u952E\uFF0C\u754C\u9762\u663E\u793A\u952E\u540D: demo.a");
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("[WARN] AstLogTest: \u7F3A\u5C11\u6587\u6848\u952E\uFF0C\u754C\u9762\u663E\u793A\u952E\u540D: demo.a" + NL,
                captured(buf));
    }

    @Test
    public void unencodableCharactersBecomeEscapesNotQuestionMarks() throws Exception {
        System.setProperty(AstLog.ENCODING_PROPERTY, "US-ASCII");
        ByteArrayOutputStream buf = startCapture();
        try {
            LOG.error("\u7F3A\u5C11\u6587\u6848\u952E: demo.a", new RuntimeException("\u539F\u56E0"));
        } finally {
            System.setErr(originalErr);
        }
        String out = captured(buf);
        assertTrue(out, out.contains("[ERROR] AstLogTest: \\u7F3A\\u5C11\\u6587\\u6848\\u952E: demo.a" + NL));
        assertTrue(out, out.contains("java.lang.RuntimeException: \\u539F\\u56E0" + NL));
        assertFalse(out, out.contains("?"));
    }

    @Test
    public void wrongEncodingPropertyFallsBackToTheDefaultTarget() {
        System.setProperty(AstLog.ENCODING_PROPERTY, "no-such-charset");
        java.nio.charset.Charset withBadProperty = AstLog.targetCharset(System.err);
        System.clearProperty(AstLog.ENCODING_PROPERTY);
        java.nio.charset.Charset withoutProperty = AstLog.targetCharset(System.err);
        assertSame(withoutProperty, withBadProperty);
    }

    @Test
    public void encodeLeavesEncodableTextUntouched() {
        String ascii = "plain key: demo.a";
        assertSame(ascii, AstLog.encode(ascii, StandardCharsets.US_ASCII));
        String latin = "caf\u00E9";
        assertSame(latin, AstLog.encode(latin, StandardCharsets.ISO_8859_1));
        String chinese = "\u7F3A\u5C11";
        assertSame(chinese, AstLog.encode(chinese, StandardCharsets.UTF_8));
        assertEquals("", AstLog.encode("", StandardCharsets.US_ASCII));
    }

    @Test
    public void encodeEscapesWhatTheTargetCharsetCannotRepresent() {
        // 基本平面字符、增补平面字符（代理对各自转义）、落单的代理项
        assertEquals("a\\u4E2Db", AstLog.encode("a\u4E2Db", StandardCharsets.ISO_8859_1));
        assertEquals("\\u7F3A\\u5C11", AstLog.encode("\u7F3A\u5C11", StandardCharsets.US_ASCII));
        assertEquals("a\\uD834\\uDD1Eb", AstLog.encode("a\uD834\uDD1Eb", StandardCharsets.US_ASCII));
        assertEquals("\\uD800", AstLog.encode("\uD800", StandardCharsets.US_ASCII));
        // 前后的可编字符原样保留
        assertEquals("x\\u4E2Dy", AstLog.encode("x\u4E2Dy", StandardCharsets.US_ASCII));
    }

    @Test
    public void loggerNameIsTheGivenNameOrTheSimpleClassName() {
        assertEquals("AstCheckbox.Group", AstLog.get("AstCheckbox.Group").getName());
        assertEquals("AstLog", AstLog.get(AstLog.class).getName());
    }

    @Test
    public void parseLevelIsCaseInsensitiveAndFallsBack() {
        assertEquals(AstLog.Level.WARN, AstLog.parseLevel(" warn ", AstLog.Level.INFO));
        assertEquals(AstLog.Level.DEBUG, AstLog.parseLevel("DEBUG", AstLog.Level.INFO));
        assertEquals(AstLog.Level.WARN, AstLog.parseLevel("nope", AstLog.Level.WARN));
        assertEquals(AstLog.Level.WARN, AstLog.parseLevel("", AstLog.Level.WARN));
        assertEquals(AstLog.Level.WARN, AstLog.parseLevel(null, AstLog.Level.WARN));
    }

    /**
     * 启动阈值属性在类初始化时读一次：子进程里各打一条 debug 和一条 warn，看得到几条——
     * 阈值是 debug 时两条都有，缺省和写错了都只有 warn，阈值是 error（不分大小写）时一条都没有。
     */
    @Test
    public void thresholdPropertyIsReadAtStartup() throws Exception {
        assertEquals("[DEBUG] LogLevelPropertyProbe: d" + NL + "[WARN] LogLevelPropertyProbe: w" + NL, runProbe("debug"));
        assertEquals("[WARN] LogLevelPropertyProbe: w" + NL, runProbe(null));
        assertEquals("[WARN] LogLevelPropertyProbe: w" + NL, runProbe("not-a-level"));
        assertEquals("", runProbe("ERROR"));
    }

    private static String runProbe(String level) throws Exception {
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(System.getProperty("java.home"), "bin" + File.separator + "java").getPath());
        if (level != null) {
            cmd.add("-D" + AstLog.LEVEL_PROPERTY + "=" + level);
        }
        cmd.add("-cp");
        cmd.add(System.getProperty("java.class.path"));
        cmd.add(LogLevelPropertyProbe.class.getName());
        Process probe = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        InputStream in = probe.getInputStream();
        try {
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) {
                out.write(chunk, 0, n);
            }
        } finally {
            in.close();
        }
        assertEquals("probe exit code", 0, probe.waitFor());
        return out.toString("UTF-8");
    }
}
```

<!-- file: src/org/swelement/core/AstLog.java -->
```java
package org.swelement.core;

import java.io.CharArrayWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;

/**
 * 日志门面（开发规范 §10）：产品代码只经它输出日志，不直接写控制台。
 * <p>
 * 零依赖，只用 JDK。每个类取一个记录器当静态字段，按级别输出：
 * <pre>{@code
 * private static final AstLog.Logger LOG = AstLog.get(AstSelect.class);
 * ...
 * LOG.warn("selection callback failed; keeping selection flow", e);
 * }</pre>
 * 默认输出端每次写都现取 {@code System.err}，不缓存：自检和 JUnit 会临时换掉它来截获输出。
 * 每条日志一行，{@code [级别] 来源: 消息}；带异常时后面跟异常的栈轨迹，和 {@code printStackTrace} 打出来的一样：
 * <pre>
 * [WARN] AstSelect: remote fetch failed for 'abc': java.lang.RuntimeException: boom
 * [ERROR] AsyncTasks: background task failed
 * java.lang.RuntimeException: boom
 *     at org.swelement.framework.AsyncTasks$1.onFailure(AsyncTasks.java:44)
 * </pre>
 * 要接到自己的日志框架：实现 {@link Sink}，调一次 {@link #setSink(Sink)}，行格式由使用方定。
 * <p>
 * 阈值：类初始化时读一次系统属性 {@value #LEVEL_PROPERTY}（{@code debug}、{@code info}、{@code warn}、
 * {@code error}，不分大小写），缺省或写错了用 {@code info}；{@link #setLevel(Level)} 可以在运行期改。
 * 低于阈值的级别不输出，也不交给输出端。
 * <p>
 * 编码：目标编码取 {@code System.err} 自己的编码（JDK 18 起有 {@code PrintStream.charset()}，更早的 JDK
 * 取平台默认字符集），系统属性 {@value #ENCODING_PROPERTY} 可以指定。目标编码编不了的字符换成
 * 「反斜杠、u、四位十六进制」的转义再写，不变问号；都能编就原样交给 {@code System.err}。
 * <p>
 * 线程：阈值和输出端是 volatile 字段，任何线程可读可换；{@link Logger} 没有可变状态，可以静态共享。
 */
public final class AstLog {

    /** 阈值的系统属性名，类初始化时读一次。 */
    public static final String LEVEL_PROPERTY = "swing.element.log.level";

    /** 输出编码的系统属性名，每次输出时读。 */
    public static final String ENCODING_PROPERTY = "swing.element.log.encoding";

    /** 级别，由低到高。 */
    public enum Level { DEBUG, INFO, WARN, ERROR }

    /** 输出端。收到的是结构化的一条日志，格式由实现方定。 */
    public interface Sink {
        /**
         * 接住一条日志。
         *
         * @param level 级别
         * @param logger 来源名，即记录器的名字
         * @param message 消息，可能为 null
         * @param thrown 附带的异常，没有则为 null
         */
        void log(Level level, String logger, String message, Throwable thrown);
    }

    private static volatile Sink sink = new StderrSink();
    private static volatile Level threshold = parseLevel(System.getProperty(LEVEL_PROPERTY), Level.INFO);

    /** {@code PrintStream.charset()}，JDK 18 起才有；更早的 JDK 上为 null。 */
    private static final Method PRINTSTREAM_CHARSET = lookupPrintStreamCharset();

    /** 转义用的十六进制数字，大写。 */
    private static final String HEX = "0123456789ABCDEF";

    private AstLog() {
    }

    /**
     * 取一个记录器。
     *
     * @param name 来源名，出现在每行日志里
     * @return 记录器
     */
    public static Logger get(String name) {
        return new Logger(name);
    }

    /**
     * 取一个记录器，来源名取 {@code owner} 的简单类名。
     *
     * @param owner 用日志的类
     * @return 记录器
     */
    public static Logger get(Class<?> owner) {
        return new Logger(owner.getSimpleName());
    }

    /**
     * 换输出端。
     *
     * @param s 新输出端；null 恢复默认的（写到 {@code System.err}）
     */
    public static void setSink(Sink s) {
        sink = s == null ? new StderrSink() : s;
    }

    /**
     * 改阈值，低于它的级别不输出。
     *
     * @param level 阈值
     * @throws IllegalArgumentException level 为 null
     */
    public static void setLevel(Level level) {
        if (level == null) {
            throw new IllegalArgumentException("level must not be null");
        }
        threshold = level;
    }

    /**
     * 当前阈值。
     *
     * @return 阈值
     */
    public static Level getLevel() {
        return threshold;
    }

    /**
     * 这个级别现在输不输出。拼消息本身有代价时（现算尺寸、遍历集合），先问它再拼。
     *
     * @param level 级别，不能为 null
     * @return 不低于阈值时为 true
     * @throws NullPointerException level 为 null
     */
    public static boolean enabled(Level level) {
        return threshold.ordinal() <= level.ordinal();
    }

    /** 级别文字转枚举：不分大小写、去首尾空白；null、空白、不认识的值回落到 {@code fallback}。 */
    static Level parseLevel(String text, Level fallback) {
        if (text == null) {
            return fallback;
        }
        try {
            return Level.valueOf(text.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    /**
     * 目标编码：系统属性指定了就用它（写错了按没设处理）；否则取 {@code target}（输出端现取的 System.err）
     * 自己的编码，JDK 18 之前没有 {@code PrintStream.charset()} 这个方法，取平台默认字符集。
     * 包私有，供检查直接验证；读 System.err 的只有默认输出端。
     */
    static Charset targetCharset(PrintStream target) {
        String name = System.getProperty(ENCODING_PROPERTY);
        if (name != null && !name.trim().isEmpty()) {
            try {
                return Charset.forName(name.trim());
            } catch (java.nio.charset.IllegalCharsetNameException
                    | java.nio.charset.UnsupportedCharsetException e) {
                // 写错了按没设处理，落到下面的默认
            }
        }
        if (PRINTSTREAM_CHARSET != null) {
            try {
                Charset cs = (Charset) PRINTSTREAM_CHARSET.invoke(target);
                if (cs != null) {
                    return cs;
                }
            } catch (java.lang.ReflectiveOperationException e) {
                // 取不到就用平台默认
            }
        }
        return Charset.defaultCharset();
    }

    private static Method lookupPrintStreamCharset() {
        try {
            return PrintStream.class.getMethod("charset");
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * 目标编码编不了的字符（含落单的代理项）换成转义；都能编就原样返回。包私有，供检查直接验证。
     */
    static String encode(String text, Charset cs) {
        CharsetEncoder enc = cs.newEncoder();
        if (enc.canEncode(text)) {
            return text;
        }
        StringBuilder b = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int width = Character.charCount(cp);
            if (enc.canEncode(CharBuffer.wrap(text, i, i + width))) {
                b.append(text, i, i + width);
            } else {
                appendEscaped(b, cp);
            }
            i += width;
        }
        return b.toString();
    }

    private static void appendEscaped(StringBuilder b, int cp) {
        if (cp <= 0xFFFF) {
            b.append("\\u");
            for (int shift = 12; shift >= 0; shift -= 4) {
                b.append(HEX.charAt((cp >>> shift) & 0xF));
            }
            return;
        }
        appendEscaped(b, Character.highSurrogate(cp));
        appendEscaped(b, Character.lowSurrogate(cp));
    }

    /** 异常的栈轨迹，和 {@code printStackTrace} 打出来的一样。 */
    private static String stackTrace(Throwable thrown) {
        CharArrayWriter w = new CharArrayWriter();
        PrintWriter pw = new PrintWriter(w);
        thrown.printStackTrace(pw);
        pw.flush();
        return w.toString();
    }

    /**
     * 默认输出端：写到当前的 {@code System.err}。全库只有这个类体直接读它
     * （门禁 LogDirectWriteCheck 登记的唯一豁免，改了类名要同步门禁）。
     */
    private static final class StderrSink implements Sink {
        @Override
        public void log(Level level, String logger, String message, Throwable thrown) {
            PrintStream err = System.err;
            Charset cs = targetCharset(err);
            err.println("[" + level + "] " + logger + ": " + encode(String.valueOf(message), cs));
            if (thrown != null) {
                err.print(encode(stackTrace(thrown), cs));
            }
        }
    }

    /** 记录器：只带来源名，没有可变状态。 */
    public static final class Logger {
        private final String name;

        Logger(String name) {
            this.name = name;
        }

        /**
         * 来源名。
         *
         * @return 记录器的名字
         */
        public String getName() {
            return name;
        }

        /** debug 级别现在输不输出；低于阈值就不必拼消息。 */
        public boolean isDebugEnabled() {
            return enabled(Level.DEBUG);
        }

        /** 输出一条 debug。 */
        public void debug(String message) {
            log(Level.DEBUG, message, null);
        }

        /** 输出一条 debug，后面跟异常的栈轨迹。 */
        public void debug(String message, Throwable thrown) {
            log(Level.DEBUG, message, thrown);
        }

        /** 输出一条 info。 */
        public void info(String message) {
            log(Level.INFO, message, null);
        }

        /** 输出一条 info，后面跟异常的栈轨迹。 */
        public void info(String message, Throwable thrown) {
            log(Level.INFO, message, thrown);
        }

        /** 输出一条 warn。 */
        public void warn(String message) {
            log(Level.WARN, message, null);
        }

        /** 输出一条 warn，后面跟异常的栈轨迹。 */
        public void warn(String message, Throwable thrown) {
            log(Level.WARN, message, thrown);
        }

        /** 输出一条 error。 */
        public void error(String message) {
            log(Level.ERROR, message, null);
        }

        /** 输出一条 error，后面跟异常的栈轨迹。 */
        public void error(String message, Throwable thrown) {
            log(Level.ERROR, message, thrown);
        }

        private void log(Level level, String message, Throwable thrown) {
            if (enabled(level)) {
                sink.log(level, name, message, thrown);
            }
        }
    }
}
```

## 任务 2：门禁 `LogDirectWriteCheck`

**文件**：新建 `tools/LogDirectWriteCheck.java`（default 包，和 `RuntimeAssertCheck` 并列）。

### 步骤

1. 抽出文件，转 CRLF，编译：`javac -encoding UTF-8 -cp out -d out tools/SourceScan.java tools/LogDirectWriteCheck.java`。
2. **自测**（工具本身对不对）：`python tmp-scratch/ldw-selftest.py` 在 `tmp-scratch/ldw-selftest` 下五个临时根上各跑一次。
   期望：ok 根退出码 0、输出 `LogDirectWriteCheck OK`；bad 根退出码 1、每个违规各报一行 `FAIL`，注释和字符串字面量里的
   `System.err`、`selfCheck` 之后的写、`demo`/`agent` 包里的写都不报；empty 根退出码 2。
   豁免的两个方向也各测一个根：`core/AstLog.java` 里 `StderrSink` 类体内的 `System.err` 不报，同类里豁免范围之外的写照报
   （sink 根）；`StderrSink` 的类声明找不到时报「豁免点失效」（sinkrenamed 根）。
3. **迁移前跑真树是红的**：`"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -Dfile.encoding=UTF-8 -cp out LogDirectWriteCheck .`
   期望：退出码 1，报出的行数等于取证口径（以工具输出为准，记进执行记录）。

**内置用例**：门禁每次运行先过一遍内存里的源码用例（干净文件、五种写法、嵌套类型里的 `selfCheck`、空方法体的
三种写法、Tab 缩进、豁免点的两个方向，共九条），再扫真树。分界规则是三个门禁共用的，改坏了会一起变瞎，所以让门禁
自己先红。临时树上的文件级自测（`demo`/`agent` 包跳过、退出码 0/1/2）留在 `tmp-scratch/ldw-selftest.py`。

**豁免**：`AstLog` 自己的默认输出端必须写 `System.err`。全库唯一的豁免是 `core/AstLog.java` 里内部类 `StderrSink` 的类体；
门禁钉着这个类声明，它改名或挪位置时报「豁免点失效」，不让豁免落空。（第一次扫真树时发现：75 处里有 2 处在刚写的
`AstLog.java` 里。设计文档 §3.5 已补上这一条。）

**分界收紧**（执行中发现）：门禁共用的 `tools/SourceScan.productCodeCut` 原来把「第一个 `selfCheck`/`main` 声明」
当作分界。`AstDialog` 的卡片内部类在文件中部重写了实例方法 `selfCheck()`（做对比度断言），真正的测试入口
`static void selfCheck()` 在五百行之后，中间的确认回调、关闭守卫都是产品代码，却落在分界之外——取证脚本
按同一口径数，也没数到那两处直写。全库排查：首个 `selfCheck` 是实例方法的有 120 个文件，后面都另有
静态的测试入口；分界落在嵌套类型里的只有 `AstDialog`、`AstSelect`、`AstKpiBoard`、`AstCollapse`、
`AstNotification` 五个，藏有产品直写的只有 `AstDialog`。规则收紧为：

- 分界只认**顶层**（缩进不超过 4 个空格）的 `selfCheck`/`main` 声明；嵌套类型里的不是测试入口，它的方法体
  是测试代码，由新加的 `SourceScan.nestedTestBodies` 给出范围，三个门禁扫描时跳过（`SourceScan.covers`）。
- 方法体为空的声明不算分界，花括号分两行写的也算——原来文档里记的「已知限制」一并关掉。
- 花括号配对靠 `SourceScan.strip` 先去掉注释和字面量；全库产品源码没有用 Tab 缩进的行（实测 0 行）。

`RuntimeAssertCheck`、`LayerBoundaryCheck` 的扫描循环各加一句跳过，其余不动；两个门禁在新规则下仍须是绿的
（`AstKpiBoard` 嵌套类 `DeltaBadge` 的 `selfCheck` 方法体里有 `assert`，不跳过就会被误报——实验室里验证过）。
`LogDirectWriteCheck` 在新规则下多报出的必须恰好是 `AstDialog` 的两处。

<!-- file: tools/LogDirectWriteCheck.java -->
```java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 控制台直写门禁（开发规范 §10）：产品代码只经 AstLog 输出日志。
 *
 * <p>扫描 src/org/swelement 下（demo、agent 包不进产品 jar，跳过）的每个 .java：
 * 第一个顶层 {@code void selfCheck(} 或 {@code void main(} 之前的代码是产品代码（嵌套类型里重写的
 * {@code selfCheck()} 的方法体除外），其中不得出现 {@code System.err}、{@code System.out}，
 * 也不得出现不带参数的 {@code printStackTrace()}（它直写 System.err）。注释和字符串字面量不算。
 * 自检代码里截获 System.err 做断言、往控制台打诊断，是允许的。分界的认定规则见 {@link SourceScan#productCodeCut}。</p>
 *
 * <p>唯一的豁免是 AstLog 的默认输出端：{@code AstLog.java} 里内部类 {@code StderrSink} 的类体，
 * 它就是往 System.err 写的那一处。这个声明找不到了（改名、挪位置），这里报「豁免点失效」，不让豁免落空。</p>
 *
 * <p>每次运行先过一遍内置用例（{@link #selftest}），再扫真树：分界规则和豁免点被改坏时，门禁自己先红。</p>
 *
 * <p>已知盲区：测试入口之后才定义的类型和方法不在扫描范围内（例如 {@code PrintUtil} 的打印预览面板，
 * 排在它的 {@code selfCheck()} 之后），靠评审把关。</p>
 *
 * <p>用法：java -cp out LogDirectWriteCheck [项目根目录]。退出码：0 通过；1 存在违规或内置用例失败；2 环境错误。</p>
 */
public class LogDirectWriteCheck {

    private static final Pattern DIRECT = Pattern.compile(
            "\\bSystem\\s*\\.\\s*(err|out)\\b|\\.\\s*printStackTrace\\s*\\(\\s*\\)");

    /** 全库唯一允许直写控制台的文件：AstLog 的默认输出端在它里面。 */
    private static final Path LOG_SINK_OWNER = Paths.get("org", "swelement", "core", "AstLog.java");

    private static final Pattern LOG_SINK_DECL =
            Pattern.compile("^\\s*private static final class StderrSink implements Sink \\{");

    public static void main(String[] args) throws IOException {
        selftest();
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        final Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }
        final List<Path> files = new ArrayList<Path>();
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                return dir.endsWith("demo") || dir.endsWith("agent")
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });

        int violations = 0;
        for (Path f : files) {
            List<String> raw = Files.readAllLines(f, StandardCharsets.UTF_8);
            for (int i : directWrites(raw, f.endsWith(LOG_SINK_OWNER))) {
                violations++;
                if (i < 0) {
                    System.err.println("FAIL " + src.relativize(f) + " 豁免点失效：没找到 AstLog 默认输出端的类声明"
                            + " private static final class StderrSink implements Sink——它改名或挪了位置，要同步本门禁");
                } else {
                    System.err.println("FAIL " + src.relativize(f) + ":" + (i + 1)
                            + " 产品代码不得直接写控制台（开发规范 §10）：改用 AstLog，"
                            + "private static final AstLog.Logger LOG = AstLog.get(本类.class);: " + raw.get(i).trim());
                }
            }
        }

        if (violations > 0) {
            System.err.println("LogDirectWriteCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("LogDirectWriteCheck OK");
    }

    /**
     * 一个文件里的违规行下标（升序）。{@code sinkOwner} 为 true 时豁免 AstLog 默认输出端的类体，
     * 豁免点找不到时结果末尾带一个 -1。
     */
    static List<Integer> directWrites(List<String> raw, boolean sinkOwner) {
        List<String> lines = SourceScan.strip(raw, false);
        int cut = SourceScan.productCodeCut(lines);
        List<int[]> testBodies = SourceScan.nestedTestBodies(lines);
        int[] exempt = sinkOwner ? sinkBody(lines) : null;      // 默认输出端的类体范围（行下标，含头不含尾）
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < cut; i++) {
            if (exempt != null && i >= exempt[0] && i < exempt[1]) {
                continue;
            }
            if (SourceScan.covers(testBodies, i)) {
                continue;       // 嵌套类型里 selfCheck 的方法体是测试代码
            }
            if (DIRECT.matcher(lines.get(i)).find()) {
                out.add(i);
            }
        }
        if (sinkOwner && exempt == null) {
            out.add(-1);
        }
        return out;
    }

    /** AstLog 默认输出端的类体范围（行下标，含头不含尾）；找不到类声明时返回 null。 */
    static int[] sinkBody(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (LOG_SINK_DECL.matcher(lines.get(i)).find()) {
                for (int j = i + 1; j < lines.size(); j++) {
                    if (lines.get(j).trim().equals("}")
                            && SourceScan.indentOf(lines.get(j)) == SourceScan.indentOf(lines.get(i))) {
                        return new int[] {i + 1, j};
                    }
                }
            }
        }
        return null;
    }

    /**
     * 内置用例，源码放在内存里（不依赖真树）：干净文件、五种写法、嵌套类型里的 selfCheck、空方法体的三种写法
     * （同一行写完、分两行、左花括号写在签名的下一行）、Tab 缩进、豁免点的两个方向。任何一条与期望不符，
     * 退出码 1。
     */
    static void selftest() {
        int failed = 0;
        failed += expect("干净文件：AstLog、注释和字面量里的提及、分界之后的写、一行写完的空方法体", Arrays.asList(
                "package org.swelement.sample;",
                "import org.swelement.core.AstLog;",
                "/** Doc comment that mentions System.err and System.out: not code. */",
                "public class Clean {",
                "    private static final AstLog.Logger LOG = AstLog.get(Clean.class);",
                "    private static final String NOTE = \"literal System.err.println(\\\"x\\\") e.printStackTrace();\";",
                "",
                "    static final class Inner {",
                "        public void selfCheck() {}",
                "    }",
                "",
                "    public void run() {",
                "        // System.err.println(\"commented out\"); e.printStackTrace();",
                "        LOG.warn(\"via the facade\");",
                "    }",
                "",
                "    public static void selfCheck(String[] args) {",
                "        System.err.println(\"diagnostic from self-check code is fine\");",
                "        new RuntimeException(\"probe\").printStackTrace();",
                "        System.out.println(\"ok here too\");",
                "    }",
                "}"), false, new int[0]);
        failed += expect("五种写法各报一行，分界之后的不报", Arrays.asList(
                "package org.swelement.sample;",
                "public class Bad {",
                "    static final class Inner {",
                "        public void selfCheck() {}",
                "    }",
                "",
                "    void a() {",
                "        System.err.println(\"one\");",
                "    }",
                "    void b() {",
                "        System . out . println(\"two\");",
                "    }",
                "    void c() {",
                "        e.printStackTrace();",
                "    }",
                "    void d() {",
                "        ex.printStackTrace( System.err );",
                "    }",
                "    void e() {",
                "        java.io.PrintStream p = System.err;",
                "    }",
                "",
                "    public static void selfCheck(String[] args) {",
                "        System.err.println(\"after the boundary: not scanned\");",
                "    }",
                "}"), false, new int[] {7, 10, 13, 16, 19});
        failed += expect("嵌套类型里的 selfCheck 不是分界：它的方法体不报，它后面的产品代码照报", Arrays.asList(
                "public class Card extends AstDialog.Card {",
                "    static final class Inner {",
                "        public void selfCheck() {",
                "            System.err.println(\"diagnostic inside a nested selfCheck body\");",
                "            assert width > 0;",
                "        }",
                "        void confirm() {",
                "            System.err.println(\"product code after the nested selfCheck\");",
                "        }",
                "    }",
                "    static void selfCheck() {",
                "        System.out.println(\"after the boundary\");",
                "    }",
                "}"), false, new int[] {7});
        failed += expect("顶层的空方法体（同一行写完）不算分界", Arrays.asList(
                "public class One {",
                "    public void selfCheck() {}",
                "    void go() {",
                "        System.out.println(\"leak after an empty one-line selfCheck\");",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {3});
        failed += expect("分两行写的空方法体不算分界", Arrays.asList(
                "public class Two {",
                "    public void selfCheck() {",
                "    }",
                "    void go() {",
                "        e.printStackTrace();",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {4});
        failed += expect("豁免：AstLog 默认输出端类体里的不报，同类里豁免范围之外的照报", Arrays.asList(
                "package org.swelement.core;",
                "",
                "public final class AstLog {",
                "    interface Sink { void log(String line); }",
                "",
                "    static Charset targetCharset(Object probe) {",
                "        Charset cs = (Charset) probe;      // System.err is read by the caller",
                "        return cs;",
                "    }",
                "",
                "    private static void helper() {",
                "        System.err.println(\"leak outside the default sink\");",
                "    }",
                "",
                "    private static final class StderrSink implements Sink {",
                "        public void log(String line) {",
                "            java.io.PrintStream err = System.err;",
                "            err.println(line);",
                "        }",
                "    }",
                "}"), true, new int[] {11});
        failed += expect("豁免点失效：找不到 StderrSink 的类声明时报 -1，直写照报", Arrays.asList(
                "package org.swelement.core;",
                "",
                "public final class AstLog {",
                "    interface Sink { void log(String line); }",
                "",
                "    private static final class ConsoleSink implements Sink {",
                "        public void log(String line) {",
                "            System.err.println(line);",
                "        }",
                "    }",
                "}"), true, new int[] {7, -1});
        failed += expect("左花括号写在签名下一行的空方法体不算分界", Arrays.asList(
                "public class Three {",
                "    public void selfCheck()",
                "    {",
                "    }",
                "    void go() {",
                "        System.out.println(\"leak after an empty selfCheck whose brace is on the next line\");",
                "    }",
                "    public static void main(String[] args) {",
                "        System.err.println(\"ok here\");",
                "    }",
                "}"), false, new int[] {5});
        failed += expect("Tab 缩进：嵌套类型里的 selfCheck 仍不是分界，顶层的仍是", Arrays.asList(
                "public class Tabs {",
                "\tstatic final class Inner {",
                "\t\tpublic void selfCheck() {",
                "\t\t\tSystem.err.println(\"diagnostic inside a nested selfCheck body\");",
                "\t\t}",
                "\t\tvoid confirm() {",
                "\t\t\tSystem.err.println(\"product code after the nested selfCheck\");",
                "\t}",
                "\tstatic void selfCheck() {",
                "\t\tSystem.out.println(\"after the boundary\");",
                "\t}",
                "}"), false, new int[] {6});
        if (failed > 0) {
            System.err.println("LogDirectWriteCheck selftest FAILED, " + failed + " 条用例不符");
            System.exit(1);
        }
        System.out.println("LogDirectWriteCheck selftest OK (9 条)");
    }

    private static int expect(String name, List<String> raw, boolean sinkOwner, int[] want) {
        List<Integer> got = directWrites(raw, sinkOwner);
        List<Integer> expected = new ArrayList<Integer>();
        for (int w : want) {
            expected.add(w);
        }
        if (!got.equals(expected)) {
            System.err.println("LogDirectWriteCheck selftest FAILED: " + name + "; got " + got
                    + ", want " + Arrays.toString(want));
            return 1;
        }
        return 0;
    }
}
```

## 任务 3：迁移 75 处直写

口径：产品代码（第一个顶层 `selfCheck`/`main` 之前，不含 `demo`、`agent`）里的控制台写操作共 75 处、41 个文件
（2026-12-08 取证）。其中 73 处是取证脚本按原分界口径数出来的；另外 2 处在 `AstDialog`，藏在卡片内部类
重写的 `selfCheck()` 之后，分界收紧后才被门禁看到（任务 2「分界收紧」）。

### 3.1 脚本改写（`tmp-scratch/migrate-logs.py`，59 处，37 个文件）

规则，逐处：
- `System.err.println("AstXxx: 消息…")`、`"[AstXxx] 消息…"` → `LOG.warn("消息…")`；`"[AstXxx] " + expr` → `LOG.warn(expr)`。
  前缀变成记录器名。`[AstCheckbox.Group]`、`[AstRadio.Group]` → `AstLog.get("AstCheckbox.Group")`，字段放在 `Group` 里。
  `[FOCUSRING]` 不是类名，留在消息里。
- 紧跟的 `e.printStackTrace(System.err);` 或不带参数的 `printStackTrace();` 并进同一次调用：`LOG.warn("…", e)`。
- 级别：消息里是丢了工作的（`background task failed`、`callback threw`、`entry not recorded`、
  `animator listener threw, detached`）打 `error`，其余 `warn`。`AnimationClock` 原来就只有一行，不加栈轨迹。
- 续行原来对齐到 `println` 左括号的，整体左移，继续对齐到新的左括号；其余续行不动。
- 每个类在类声明之后加字段，类声明跨行的跟在 `{` 那一行后面：
  `/** 日志记录器（开发规范 §10）。 */` + `private static final AstLog.Logger LOG = AstLog.get(本类.class);`
- `import org.swelement.core.AstLog;` 按 `org.swelement` 组内的字典序插入；`core` 包里的类不加 import。
- 保留原来的 CRLF。空跑：`python tmp-scratch/migrate-logs.py "<工作树>"`；落盘加 `--apply`。

逐处对照见附表 A。

### 3.2 手工改四个文件

**`src/org/swelement/core/AnimatedPopup.java`**（`hidePopup`）：

```java
// 前
        if (Boolean.getBoolean("ac.debug") && getParent() != null) {
            new Exception("[AC-UNMOUNT] hidePopup called while mounted").printStackTrace();
        }
// 后
        if (LOG.isDebugEnabled() && getParent() != null) {
            LOG.debug("[AC-UNMOUNT] hidePopup called while mounted", new Exception());
        }
```
字段 `LOG` 加在类声明后（同包，不加 import）。

**`src/org/swelement/ui/AstAutoComplete.java`**（弹层重新定位之后）：

```java
// 前
        if (Boolean.getBoolean("ac.debug")) {
            System.out.println("[AC-repos] pref=" + ps + " setBounds=" + popup.getBounds() + " spPref="
                    + ((javax.swing.JScrollPane) popup.getContent().getComponent(0)).getViewport().getView().getPreferredSize());
        }
// 后
        if (LOG.isDebugEnabled()) {
            LOG.debug("[AC-repos] pref=" + ps + " setBounds=" + popup.getBounds() + " spPref="
                    + ((javax.swing.JScrollPane) popup.getContent().getComponent(0)).getViewport().getView().getPreferredSize());
        }
```
保留判断：这条消息要现算尺寸，不该无条件拼。字段和 import 同上。

**`src/org/swelement/ui/AstDialog.java`**（卡片内部类里，分界收紧后才看到的两处）：

```java
// 前
                    System.err.println("AstDialog: ConfirmHandler threw (kept open): "
                            + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));
// 后
                    LOG.warn("ConfirmHandler threw (kept open): "
                            + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));
```

`beforeCloseHandler threw (kept open)` 同样改法。记录器字段放在顶层类上（内部类直接用）。

**`src/org/swelement/framework/util/AstMessages.java`**：两处 `System.err.println("[AstMessages] …")` 改
`LOG.warn("…")`，字段 `private static final AstLog.Logger LOG = AstLog.get(AstMessages.class);`。其余改动在任务 4。

### 3.3 自检断言随行格式改（只改已有断言里的文字）

| 文件 | 原 | 新 |
| --- | --- | --- |
| `composite/AstCrudPage.java` | `errAText.contains("[AstCrudPage]")`、`errBText.contains("[AstCrudPage]")` | `contains("AstCrudPage:")` |
| `composite/AstMasterDetailView.java` | `mdErrText.contains("[AstMasterDetailView]")` | `contains("AstMasterDetailView:")` |
| `composite/AstWorkOrderReportPage.java` | `woErrText.contains("[AstWorkOrderReportPage]")` | `contains("AstWorkOrderReportPage:")` |

`AstInputNumber`、`AstTable` 的 `!noise.contains("theme listener")` 是反向断言，新行里还是这几个字，不用改。

### 3.4 注释里说 `System.err` 的地方

迁移后 `grep-u.py "<工作树>" src/org/swelement "System\.err|System\.out|printStackTrace"`，产品代码和 javadoc 里
描述旧行为的（“回调异常 System.err 留痕”“默认失败处理 = System.err 打印堆栈”等）改成 `AstLog` 的说法；
自检代码里的 `System.setErr`、`System.err` 不动。逐条看上下文再改。

### 验证

1. `LogDirectWriteCheck .` 退出码 0。
2. 增量编译全部改动的类（`quick-checks.py` 会做）：零错误。
3. 迁移前后各跑一遍取证脚本 `python tmp-scratch/log-sites-dump.py`：产品代码里的写操作归零，`demo` 包的演示输出还在。
4. 抽三个类跑自身自检，看真实输出：`AsyncTasks`（`error` 带栈轨迹）、`ThemeManager`（`theme listener` 一行）、
   `AstMessages`（缺键告警一行）。行格式是 `[级别] 来源: 消息`。
5. 突变检查（在临时副本上做，不动工作树）：把某一处改回 `System.err.println`，`LogDirectWriteCheck` 报出那一行。

## 任务 4：文案两处同步

**文件**：`src/org/swelement/framework/util/AstMessages.java`、`test/java/org/swelement/framework/util/AstMessagesTest.java`、
删除 `src/org/swelement/resources/messages_zh_CN.properties`。

### 步骤

1. **先写检查**（`AstMessagesTest`）：
   - 已有两个用例里的标记 `"[AstMessages]"` 改成行的开头 `"[WARN] AstMessages: "`；类注释同步。
   - 新增 `simplifiedChineseReadsTheBaseBundle`：类路径上没有 `messages_zh_CN.properties`；逐键比对 zh_CN 与 ROOT 取值相同。
   - 新增 `missingBundlesShowKeysAndExplainOnce`：把取包的类加载器换成找不到任何资源的，`get` 返回键名，
     输出里恰有一条 `[ERROR] AstMessages: `、没有 `[WARN] AstMessages: `，那条 error 带资源基名；再切一次语言也不重复。
   代码见下方。
2. **红**：`AstMessages.loader` 不存在，编译不过。留档 `tmp-scratch/i18n-red.txt`。
3. **改 `AstMessages`**：
   - 删第 66–3399 行（“代码级中文默认表”一节：注释、`DEFAULTS` 字段、整个静态初始化块）。
   - 类注释：四级取值链 → 两级。
   - 字段：加 `LOG`；加包私有的 `static volatile ClassLoader loader = AstMessages.class.getClassLoader();`
     和 `private static volatile Locale loadFailedFor;`；加 `private static final java.util.concurrent.atomic.AtomicBoolean BUNDLE_MISSING_REPORTED`。
   - `warnMissingKey`、`fireLocaleChanged` 改走 `LOG.warn`。
   - `setLocale`：`bundle = null;` 之前加 `loadFailedFor = null;`。
   - `get`、新增 `loadBundle` 换成下面的代码。
   - 自检 ⑥：删掉 `DEFAULTS` ⇄ 基础包的断言和 `zh6` 的四行（加载、真身校验、键集相等），
     `baseKeys`/`onlyDef`/`onlyBase` 三个局部变量一并删；保留英文包真身校验、基础包 ⇄ 英文包键集相等、
     批键清单、英文值非空。断言消息和注释里的“三包”改“两包”。自检 ③ 的注释“三缺”“第 3 级”改成两级取值链的说法。
   - `diffKeys` 辅助方法保留（英文包那条断言还在用）。
4. `git rm src/org/swelement/resources/messages_zh_CN.properties`，并把 `out/org/swelement/resources/` 里的同名文件删掉
   （`out/` 不进版本库；不删的话本地自检仍能加载到它）。
5. **绿**：`AstMessagesTest` 全部通过；`java -ea -cp out org.swelement.framework.util.AstMessages` 自检通过。
6. 本机两份 JDK 8 和 JDK 26 上各跑一遍 `AstMessagesTest`（`run-test-full.py`，环境变量 `RUN_JDK_BIN`）。

`get` 与 `loadBundle`：

```java
    /** 取文案：当前语言包（父链通到基础包）→ key 本身（永不抛；缺键告警一次）。 */
    public static String get(String key) {
        if (key == null || key.isEmpty()) throw new IllegalArgumentException("key must not be null or empty: " + key);
        // 并发不变量：synchronized 段之后不得再读 volatile bundle——并发 setLocale 置 null
        // 会让复评 NPE（违背"永不抛"契约）；全程用局部变量 b 承载。
        ResourceBundle b = bundle;
        if (b == null) {
            synchronized (AstMessages.class) {
                b = bundle;
                if (b == null) {
                    Locale target = locale;
                    if (!target.equals(loadFailedFor)) {
                        b = loadBundle(target);
                        if (b == null) loadFailedFor = target;
                        else bundle = b;
                    }
                }
            }
        }
        if (b == null) {
            // 资源包整个不在类路径上：已每进程告警一次（见 loadBundle），这里只显示键名
            return key;
        }
        try {
            return b.getString(key);
        } catch (java.util.MissingResourceException e) {
            // 取值链的终点：返回键名并告警一次。不用 assert（开发规范 §12.1）——
            // -da 下静默、-ea 下抛错，行为随启动参数变，也违背本方法「永不抛」的约定。
            // 键名笔误由门禁的 I18nKeyCheck 静态发现。
            warnMissingKey(key);
            return key;
        }
    }

    /**
     * 按语言加载资源包。类路径上一份都没有时返回 null，并每个进程只打一条 error 说明原因（带资源基名）——
     * 原先这种打包或部署的错误被代码内嵌的默认表盖住，界面上看不出来。
     */
    private static ResourceBundle loadBundle(Locale target) {
        try {
            return ResourceBundle.getBundle(BUNDLE_BASE, target, loader, UTF8_CONTROL);
        } catch (java.util.MissingResourceException e) {
            if (BUNDLE_MISSING_REPORTED.compareAndSet(false, true)) {
                LOG.error("文案资源包不在类路径上，界面显示键名：找不到 " + BUNDLE_BASE + ".properties");
            }
            return null;
        }
    }
```

`AstMessagesTest` 的改动（已有用例只改标记；两个新用例加在类末尾）：

```java
// missingKeyFallsBackToTheKeyItself 里
            if (line.startsWith("[WARN] AstMessages: ") && line.contains("zz.no-such-key")) {
// 类注释里
 * 出现 AstLog 的缺键告警行（[WARN] AstMessages: …）判失败，所以这里自捕 System.err（finally 恢复，不泄漏到后续用例）。
```

```java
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
            // （包名、语言、类加载器）区分，不区分 Control。默认 Control 在 JDK 8 上按 ISO-8859-1 读，
            // 它加载过的基础包会被 AstMessages 的 UTF-8 Control 命中，中文变成乱码。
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
```
（`import static org.junit.Assert.assertFalse`、`assertNotNull`、`assertNull` 加到文件头。）

执行中踩到的一个坑（已写进用例注释）：第一版用默认 `ResourceBundle.getBundle` 读基础包来枚举键，结果原有的
`unsupportedLocaleFallsBackToBaseBundleRegardlessOfSystemLocale` 变红——`ResourceBundle` 的缓存键只含
（包名、语言、类加载器），不含 `Control`（JDK 8 源码 `CacheKey.equals` 核对过）。默认 `Control` 在 JDK 8 上按
ISO-8859-1 读的那份基础包进了缓存，`AstMessages` 的 UTF-8 `Control` 查同一键时命中了它。这同时是一个既有的隐患：
应用若抢在库之前用默认 API 读过本库的文案包，库里的中文在 JDK 8 上会变乱码。本批不修（与本次改动无关），
记进决策日志的待办。

## 任务 5：门禁接线

**文件**：`run-checks.bat`、`tools/run-checks.py`、`tools/quick-checks.py`、规范 §12.4。

1. `run-checks.bat`：
   - 头部注释第 9 行 `ALL 228 CHECKS PASSED` → `ALL 229 CHECKS PASSED`；尾行同样的字样一起改。
   - 编译行加 `tools\LogDirectWriteCheck.java`，提示文字同步。
   - `RuntimeAssertCheck` 之后插入一项，后面的编号和总号 `N/228` → `(N+1)/229`：
     ```bat
     echo [95/229] Checking direct console writes (LogDirectWriteCheck)...
     "%JRUN%" -cp out LogDirectWriteCheck . || set /a FAILED+=1
     set /a TOTAL+=1
     ```
   - 改完数字节：`echo [N/229]` 恰 229 行、`set /a TOTAL+=1` 恰 229 行。
2. `tools/run-checks.py` 第 69 行：`MISSING_KEY_MARK = "AstMessages:"`，注释写明是 `[WARN] AstMessages: …` / `[ERROR] AstMessages: …` 的来源段。
3. `tools/quick-checks.py`：两处清单（识别静态门禁的那组、产品源码有变更就补跑的那组）都加 `"LogDirectWriteCheck"`；
   模块注释“三个静态门禁”改“四个”并补名字。
4. 规范 §12.4 的静态门禁清单加 `LogDirectWriteCheck`（产品代码零控制台直写），缺键告警那一条的 `[AstMessages]` 前缀改 `AstMessages:`。
5. 验证：`python tools/run-checks.py --single LogDirectWriteCheck` 通过；
   `python tools/quick-checks.py` 能圈到它（迁移未提交期间随便改一个产品文件试）；
   `python tools/run-checks.py` 的尾行与 bat 同数（全量门禁时看）。

## 任务 6：文档

先决策日志，后规范。

1. `docs/decision-log.md` 末尾加一段“日志门面 `AstLog` 与文案两处同步（2026-12-08）”：为什么删 `DEFAULTS`（打包已拷全部资源并在验收里断言，
   资源缺失是打包或部署的错误，应当暴露；取代早先“任何情况下不出现裸键”的裁定）、级别怎么定、
   行格式作为行为变更、编码取舍（取 `System.err` 的编码，编不了的转义而不是固定 UTF-8）、`ac.debug` 由阈值取代。
2. 规范 §10 改“生效”，正文：
   ```markdown
   ## 10. 日志（2026-12-07 新增，2026-12-08 生效）

   - 产品代码只经 `org.swelement.core.AstLog` 输出日志，不直接调用 `System.out`、`System.err`，也不调用不带参数的 `printStackTrace()`。门禁 `tools/LogDirectWriteCheck.java` 检查第一个 `selfCheck` 或 `main` 之前的产品代码（§12.4）。自检代码不受此限：截获 `System.err` 做断言、往控制台打诊断都可以。
   - `AstLog` 零依赖。每个类取一个记录器当静态字段：`private static final AstLog.Logger LOG = AstLog.get(本类.class);`，嵌套类用带点号的名字（`AstLog.get("AstCheckbox.Group")`）。
   - 级别：库兜住了一个异常、替使用方做了降级决定的，打 `warn`；工作丢了（后台任务失败、上报的条目没有入列）打 `error` 并带上异常。被隔离的单个监听器异常只打一行，不带栈轨迹。调试输出走 `debug`，拼消息有代价时先问 `LOG.isDebugEnabled()`。
   - 默认输出到 `System.err`，每条一行：`[级别] 来源: 消息`，带异常时后面跟栈轨迹。使用方要接到自己的日志框架，实现 `AstLog.Sink` 并调一次 `AstLog.setSink`。默认输出端每次都现取 `System.err`，自检和 JUnit 截获它的做法照旧有效。
   - 阈值在 `AstLog` 类初始化时读系统属性 `swing.element.log.level`（四个级别名，不分大小写），缺省 `info`；`AstLog.setLevel` 可以在运行期改。
   - 目标编码编不了的字符转义输出，不变问号。编码取 `System.err` 自己的编码，系统属性 `swing.element.log.encoding` 可以指定。
   - 绘制路径里不打日志。
   ```
3. 规范 §11：“语言包同步”那条改成两处同步（`messages.properties` + `messages_en.properties`），删“迁移中：…四处同步”那条；
   “字面量键必须有定义”那条末尾补一句：资源包整个不在类路径上时显示键名，并打一条 `error` 说明原因。
4. `CHANGELOG.md` `[未发布]` 最上面加一条“行为变更 · feat(core,framework,ui,composite): 日志门面 `AstLog`，文案两处同步”。
5. 其余文档按 `tmp-scratch/grep-u.py "<工作树>" . "DEFAULTS|zh_CN|四处同步|四源|四份同源|\[AstMessages\]|四级取值|三级回落|直写 System\.err"` 逐条改：
   `CONTRIBUTING.md`、`docs/deep-dive/i18n.md`、`docs/deep-dive/theme.md`、`docs/deep-dive/listener-lifecycle.md`、
   `docs/deep-dive/selfcheck-system.md`、`docs/migration-guide.md`、`docs/framework/i18n.md`、`docs/components/modelstatus.md`、
   `README.md`（如有）、`docs/offline.html`（深链接页里引用的文档正文）、源码注释（`AstWorkOrderReportPage`、`ShowcaseKit`、
   `AstModelStatus`）、`messages.properties` 文件头和历史注释、`setup-idea.bat` 的提示语、`docs/framework/messages_ja.properties` 的注释。
   历史存档（`docs/superpowers/` 下的旧计划、`progress.md`、CHANGELOG 的已发布版本）不改。

## 任务 7：审查、全量门禁、提交

1. 两个只读审查者（正确性与完整性 / 质量与规范），不让编译、不让改文件、不让碰 git；发现按严重程度报。
2. 处理审查发现；涉及行为变化的回写设计和决策日志。
3. 全量门禁（后台，约 20 分钟；期间不动跟踪文件）：`build.bat` → `python tools/run-checks.py` → `--junit` → `run-tests.bat`，
   四个阶段退出码都是 0。`python tmp-scratch/gate-summary.py "tmp-scratch/gate-log"` 汇总。
4. `python tmp-scratch/eol-check.py "<工作树>"`。
5. 一次提交：`feat(core,framework,ui,composite): 日志门面 AstLog，产品代码不再直接写控制台，文案两处同步`。
6. 快进 `main`，删工作树和分支。不推送。

## 附表 A：逐处对照（由 `migrate-logs.py --md` 生成）

| 文件:行 | 记录器 | 级别 | 原写法 | 新写法 |
| --- | --- | --- | --- | --- |
| `AstBomExplorerView.java:391` | `AstBomExplorerView` | warn，带异常 | `System.err.println("AstBomExplorerView: select callback failed; keeping selection flow");` | `            LOG.warn("select callback failed; keeping selection flow", e);` |
| `AstBomExplorerView.java:478` | `AstBomExplorerView` | warn，单行 | `System.err.println("AstBomExplorerView: detail renderer returned null for "` | `                LOG.warn("detail renderer returned null for "                         + node.getMaterial() + "; keeping previous detail");` |
| `AstBomExplorerView.java:487` | `AstBomExplorerView` | warn，带异常 | `System.err.println("AstBomExplorerView: detail renderer failed for "` | `            LOG.warn("detail renderer failed for "                     + node.getMaterial() + "; keeping previous detail", e);` |
| `AstChecklistCard.java:463` | `AstChecklistCard` | warn，单行 | `System.err.println("[AstChecklistCard] onItemChanged listener threw: " + e);` | `            LOG.warn("onItemChanged listener threw: " + e);` |
| `AstCrudPage.java:706` | `AstCrudPage` | warn，单行 | `System.err.println("[AstCrudPage] onLoaded 回调异常已留痕: " + e);` | `            LOG.warn("onLoaded 回调异常已留痕: " + e);` |
| `AstCrudPage.java:715` | `AstCrudPage` | warn，单行 | `System.err.println("[AstCrudPage] onLoadError 回调异常已留痕: " + e);` | `            LOG.warn("onLoadError 回调异常已留痕: " + e);` |
| `AstCrudPage.java:1134` | `AstCrudPage` | warn，单行 | `System.err.println("[AstCrudPage] removeMemoryRows 已忽略：表格行与本页切片不一致（内存模式表格行"` | `            LOG.warn("removeMemoryRows 已忽略：表格行与本页切片不一致（内存模式表格行"                     + "由本页切片灌入，勿直改 getTable() 行）；已按当前内存全量重切当前页");` |
| `AstCrudPage.java:1350` | `AstCrudPage` | warn，单行 | `System.err.println("[AstCrudPage] 行操作回调异常已留痕: " + ex);` | `                            LOG.warn("行操作回调异常已留痕: " + ex);` |
| `AstCrudPage.java:1530` | `AstCrudPage` | warn，单行 | `System.err.println("[AstCrudPage] " + title + ": " + message);` | `        LOG.warn(title + ": " + message);` |
| `AstDescCard.java:336` | `AstDescCard` | warn，单行 | `System.err.println("[AstDescCard] onBeforeSave guard threw: " + e);` | `                LOG.warn("onBeforeSave guard threw: " + e);` |
| `AstFormDialog.java:395` | `AstFormDialog` | warn，单行 | `System.err.println("AstFormDialog: onCancel threw: "` | `                            LOG.warn("onCancel threw: "                                     + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));` |
| `AstFormDialog.java:482` | `AstFormDialog` | warn，单行 | `System.err.println("AstFormDialog: SubmitListener threw (dialog kept open): "` | `                    LOG.warn("SubmitListener threw (dialog kept open): "                             + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));` |
| `AstFormDrawer.java:383` | `AstFormDrawer` | warn，单行 | `System.err.println("AstFormDrawer: onCancel threw: "` | `                    LOG.warn("onCancel threw: "                             + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));` |
| `AstFormDrawer.java:457` | `AstFormDrawer` | warn，单行 | `System.err.println("AstFormDrawer: SubmitListener threw (drawer kept open): "` | `            LOG.warn("SubmitListener threw (drawer kept open): "                     + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));` |
| `AstIqcCard.java:515` | `AstIqcCard` | warn，单行 | `System.err.println("[AstIqcCard] onItemJudged listener threw: " + e);` | `            LOG.warn("onItemJudged listener threw: " + e);` |
| `AstKpiBoard.java:363` | `AstKpiBoard` | warn，单行 | `System.err.println("AstKpiBoard live tick failed for '" + title + "': " + ex);` | `                LOG.warn("live tick failed for '" + title + "': " + ex);` |
| `AstMasterDetailView.java:447` | `AstMasterDetailView` | warn，单行 | `System.err.println("[AstMasterDetailView] " + title + ": " + message);` | `        LOG.warn(title + ": " + message);` |
| `AstMasterDetailView.java:635` | `AstMasterDetailView` | warn，单行 | `System.err.println("AstMasterDetailView: detail renderer returned null for row "` | `                LOG.warn("detail renderer returned null for row "                         + row + "; keeping previous detail");` |
| `AstMasterDetailView.java:644` | `AstMasterDetailView` | warn，带异常 | `System.err.println("AstMasterDetailView: detail renderer failed for row "` | `            LOG.warn("detail renderer failed for row "                     + row + "; keeping previous detail", e);` |
| `AstMasterDetailView.java:665` | `AstMasterDetailView` | warn，带异常 | `System.err.println("AstMasterDetailView: selection callback failed; keeping selection flow");` | `            LOG.warn("selection callback failed; keeping selection flow", e);` |
| `AstRecordList.java:427` | `AstRecordList` | warn，单行 | `System.err.println("[AstRecordList] " + title + ": " + message);` | `            LOG.warn(title + ": " + message);` |
| `AstRecordList.java:611` | `AstRecordList` | warn，单行 | `System.err.println("[AstRecordList] onRecordClick listener threw: " + ex);` | `            LOG.warn("onRecordClick listener threw: " + ex);` |
| `AstRecordList.java:623` | `AstRecordList` | warn，单行 | `System.err.println("[AstRecordList] onCheckedChanged listener threw: " + ex);` | `            LOG.warn("onCheckedChanged listener threw: " + ex);` |
| `AstSectionCard.java:502` | `AstSectionCard` | warn，单行 | `System.err.println("[AstSectionCard] onTabChanged listener threw: " + e);` | `            LOG.warn("onTabChanged listener threw: " + e);` |
| `AstSectionCard.java:514` | `AstSectionCard` | warn，单行 | `System.err.println("[AstSectionCard] onCollapsedChanged listener threw: " + e);` | `            LOG.warn("onCollapsedChanged listener threw: " + e);` |
| `AstSpcAnalysisPage.java:393` | `AstSpcAnalysisPage` | warn，带异常 | `System.err.println("AstSpcAnalysisPage: violation click callback failed; keeping list flow");` | `            LOG.warn("violation click callback failed; keeping list flow", e);` |
| `AstSpcAnalysisPage.java:494` | `AstSpcAnalysisPage` | warn，带异常 | `System.err.println("AstSpcAnalysisPage: mode changed callback failed; keeping mode flow");` | `            LOG.warn("mode changed callback failed; keeping mode flow", e);` |
| `AstToolLifeView.java:385` | `AstToolLifeView` | warn，单行 | `System.err.println("[AstToolLifeView] replaceGuard threw: " + ex);` | `                LOG.warn("replaceGuard threw: " + ex);` |
| `AstToolLifeView.java:485` | `AstToolLifeView` | warn，单行 | `System.err.println("[AstToolLifeView] onToolClick listener threw: " + ex);` | `            LOG.warn("onToolClick listener threw: " + ex);` |
| `AstWorkOrderReportPage.java:629` | `AstWorkOrderReportPage` | error，带异常 | `System.err.println("AstWorkOrderReportPage: onReport async threw (entry not recorded)");` | `                LOG.error("onReport async threw (entry not recorded)", ex);` |
| `AstWorkOrderReportPage.java:642` | `AstWorkOrderReportPage` | error，带异常 | `System.err.println("AstWorkOrderReportPage: ReportListener threw (entry not recorded)");` | `                LOG.error("ReportListener threw (entry not recorded)", ex);` |
| `AstWorkOrderReportPage.java:828` | `AstWorkOrderReportPage` | warn，单行 | `System.err.println("[AstWorkOrderReportPage] " + text);` | `            LOG.warn(text);` |
| `AnimationClock.java:106` | `AnimationClock` | error，单行 | `System.err.println("[AnimationClock] animator listener threw, detached: "` | `                LOG.error("animator listener threw, detached: "                         + a + " -> " + ex);` |
| `ThemeManager.java:231` | `ThemeManager` | warn，单行 | `System.err.println("[ThemeManager] theme listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("theme listener " + l.getClass().getName() + " threw: " + e);` |
| `AstInteractiveComponent.java:766` | `AstInteractiveComponent` | warn，单行 | `System.err.println("[FOCUSRING] " + where + " 真实焦点分支降级（平台未授予焦点）；①②已覆盖绘制与判定逻辑");` | `                LOG.warn("[FOCUSRING] " + where + " 真实焦点分支降级（平台未授予焦点）；①②已覆盖绘制与判定逻辑");` |
| `AsyncTasks.java:44` | `AsyncTasks` | error，带异常 | `System.err.println("AsyncTasks: background task failed");` | `            LOG.error("background task failed", e);` |
| `AsyncTasks.java:103` | `AsyncTasks` | error，带异常 | `System.err.println("AsyncTasks: callback threw");` | `            LOG.error("callback threw", e);` |
| `AstMessages.java:35` | `(手工)` | 手工 | `System.err.println("[AstMessages] 缺少文案键，界面显示键名: " + key);` | `` |
| `AstMessages.java:3449` | `(手工)` | 手工 | `System.err.println("[AstMessages] locale listener threw: " + e);` | `` |
| `AstAlert.java:249` | `AstAlert` | warn，单行 | `System.err.println("[AstAlert] close listener threw: " + e);` | `                LOG.warn("close listener threw: " + e);` |
| `AstCalendar.java:293` | `AstCalendar` | warn，单行 | `System.err.println("[AstCalendar] month change listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("month change listener " + l.getClass().getName() + " threw: " + e);` |
| `AstChatList.java:404` | `AstChatList` | warn，单行 | `System.err.println("[AstChatList] link listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("link listener " + l.getClass().getName() + " threw: " + e);` |
| `AstCheckbox.java:460` | `AstCheckbox.Group` | warn，单行 | `System.err.println("[AstCheckbox.Group] change listener " + l.getClass().getName() + " threw: " + e);` | `                    LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);` |
| `AstControlChart.java:479` | `AstControlChart` | warn，单行 | `System.err.println("[AstControlChart] violation listener threw: " + e);` | `                LOG.warn("violation listener threw: " + e);` |
| `AstDrawer.java:522` | `AstDrawer` | warn，单行 | `System.err.println("AstDrawer: beforeCloseHandler threw (kept open): "` | `                LOG.warn("beforeCloseHandler threw (kept open): "                         + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));` |
| `AstForm.java:877` | `AstForm` | warn，单行 | `System.err.println("[AstForm] field change listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("field change listener " + l.getClass().getName() + " threw: " + e);` |
| `AstImage.java:280` | `AstImage` | warn，单行 | `System.err.println("[AstImage] load listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("load listener " + l.getClass().getName() + " threw: " + e);` |
| `AstMarkdown.java:1010` | `AstMarkdown` | warn，单行 | `System.err.println("[AstMarkdown] link listener " + l.getClass().getName() + " threw: " + ex);` | `                LOG.warn("link listener " + l.getClass().getName() + " threw: " + ex);` |
| `AstPagination.java:253` | `AstPagination` | warn，单行 | `System.err.println("[AstPagination] page size listener " + l.getClass().getName()` | `                LOG.warn("page size listener " + l.getClass().getName()                         + " threw: " + e);` |
| `AstPopover.java:334` | `AstPopover` | warn，单行 | `System.err.println("[AstPopover] open change listener threw: " + ex);` | `                LOG.warn("open change listener threw: " + ex);` |
| `AstRadio.java:238` | `AstRadio.Group` | warn，单行 | `System.err.println("[AstRadio.Group] change listener " + l.getClass().getName() + " threw: " + e);` | `                    LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);` |
| `AstSelect.java:893` | `AstSelect` | warn，单行 | `System.err.println("[AstSelect] remote fetch failed for '" + keyword + "': " + e);` | `                        LOG.warn("remote fetch failed for '" + keyword + "': " + e);` |
| `AstSelect.java:977` | `AstSelect` | warn，单行 | `System.err.println("AstSelect: SelectionListener threw (ignored): "` | `                LOG.warn("SelectionListener threw (ignored): "                         + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));` |
| `AstStatistic.java:162` | `AstStatistic` | warn，单行 | `System.err.println("[AstStatistic] countdown finish listener "` | `                LOG.warn("countdown finish listener "                         + l.getClass().getName() + " threw: " + e);` |
| `AstSteps.java:367` | `AstSteps` | warn，单行 | `System.err.println("[AstSteps] change listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);` |
| `AstTable.java:905` | `AstTable` | warn，单行 | `System.err.println("[AstTable] setDragSortable(true) 已忽略：排序激活中，数据重排无意义"` | `            LOG.warn("setDragSortable(true) 已忽略：排序激活中，数据重排无意义"                 + "（先 setSort(" + model.getSortLeaf() + ", SortDir.NONE) 清除排序再开启）");` |
| `AstTable.java:911` | `AstTable` | warn，单行 | `System.err.println("[AstTable] setDragSortable(true) 已忽略：树模式不支持行拖拽排序（V1 边界）");` | `            LOG.warn("setDragSortable(true) 已忽略：树模式不支持行拖拽排序（V1 边界）");` |
| `AstTreemap.java:164` | `AstTreemap` | warn，单行 | `System.err.println("[AstTreemap] drill listener threw: " + e);` | `                LOG.warn("drill listener threw: " + e);` |
| `AstUpload.java:885` | `AstUpload` | warn，单行 | `System.err.println("[AstUpload] remove listener "` | `                LOG.warn("remove listener "                         + l.getClass().getName() + " threw: " + e);` |
| `AstUpload.java:901` | `AstUpload` | warn，单行 | `System.err.println("[AstUpload] reject listener "` | `                LOG.warn("reject listener "                         + l.getClass().getName() + " threw: " + e);` |
| `AstWizard.java:326` | `AstWizard` | warn，单行 | `System.err.println("[AstWizard] step change listener " + l.getClass().getName() + " threw: " + e);` | `                LOG.warn("step change listener " + l.getClass().getName() + " threw: " + e);` |

## 执行记录

（2026-12-08。按任务记实际输出和偏差；证据文件在主仓 `tmp-scratch/`，不进版本库。）

### 任务 1：`AstLog`

- **红**：`AstLogTest` 编译不过，62 行错误，都是「程序包 `AstLog` 不存在」「找不到符号 `AstLog`」这一类，指向还不存在的
  `AstLog`（`astlog-red.txt`）。计划里写的是英文 `cannot find symbol`，实际跑出来是中文 JDK 的中文报错，意思相同。
- **绿**：`OK (16 tests)`，JDK 8u311、Temurin 8u514、JDK 26.0.2 各一遍（`astlog-green.txt`、`astlog-jdk8u514.txt`、
  `astlog-jdk26.txt`）。
- **偏差**：
  1. 从计划里抽出来的 `AstLog.java` 第一次编译有两处包名写错（`CharBuffer` 的 import 写成了 `java.nio.charset.CharBuffer`，
     `ReflectiveOperationException` 写成了 `java.lang.reflect.ReflectiveOperationException`）。先改计划里的代码块，删掉旧文件
     再重抽（抽取脚本不覆盖已有文件）。
  2. 转义出来的十六进制是小写的（`Character.forDigit`），用例按大写断言，转红。按用例改产品代码：换成 `HEX` 表。

### 任务 2：门禁 `LogDirectWriteCheck`

- 临时树自测五棵（`ok`、`bad`、`empty`、`sink`、`sinkrenamed`）通过（`ldw-selftest.py`）。
- 迁移前在真树上跑：退出码 1，`LogDirectWriteCheck: FAILED, 73 处违规`，分布在 40 个文件（`ldw-pre-migration.txt`）。
  比取证的 75 处少 2 处：`AstDialog` 的两处在当时的分界之外，任务 3 收紧分界之后才报出来。
- **偏差**：
  1. 第一次扫真树报的是 75 处，其中 2 处在刚写好的 `AstLog.java` 里（默认输出端之外读了 `System.err`）。把读 `System.err`
     收进默认输出端（`targetCharset` 改成带参数）；输出端 `StderrSink` 的类体登记为唯一豁免，豁免点找不到时报
     「豁免点失效」。处理之后剩 73 处，与取证一致。
  2. 内置用例抓到自己的一个错：`isBlankBody` 把声明行上的文字也算进了方法体，分两行写的空方法体被当成了分界。
     改成只看花括号之间的内容。

### 任务 3：分界收紧

- 起因：迁移脚本按原分界口径圈范围，`AstDialog` 的两处产品直写没圈到。它的卡片内部类在文件中部重写了实例方法
  `selfCheck()`，原规则把那一行当成了测试入口，后面五百多行的确认回调、关闭守卫都落在分界之外。
- 改法：`SourceScan.productCodeCut` 只认第一个顶层的 `selfCheck`/`main` 声明，方法体为空的不算（同一行写完的、
  花括号分两行写的都不算）；新增 `nestedTestBodies`、`covers`，给出分界之前嵌套类型里 `selfCheck`/`main` 的方法体范围；
  `RuntimeAssertCheck`、`LayerBoundaryCheck`、`LogDirectWriteCheck` 扫到这些行时跳过。
- 收紧后在真树上先看到 `RuntimeAssertCheck` 报 `AstKpiBoard:601`（`DeltaBadge` 内部类 `selfCheck()` 里的 `assert`），
  加上跳过之后四个静态门禁都是绿的。
- 新规则下多露出一段产品代码的五个文件：`AstDialog`、`AstSelect`、`AstKpiBoard`、`AstCollapse`、`AstNotification`
  （第一次普查报的是四个：普查脚本把匹配锚在行首，漏了 `@Override` 开头的声明，评审指出后重数）。

### 任务 4：迁移

- 门禁分界之内，迁移前写控制台的是 75 行、41 个文件（`ui` 25、`composite` 40、`framework` 7、`core` 3）：
  `System.err.println` 63 行，紧跟其后的 `printStackTrace(System.err)` 6 行，不带参数的 `printStackTrace()` 5 行，
  `System.out.println` 1 行。另有 `PrintUtil` 在门禁盲区里的 2 行（评审发现，见「审查」一节）。迁移后共 66 个
  记录器调用：11 行栈轨迹并进了它前面那条日志。
- 脚本 `migrate-logs.py` 改了 37 个文件里的 59 处（先空跑逐处核对，再 `--apply`）。其中 5 处定为 `error`：
  `AsyncTasks` 2 处、`AstWorkOrderReportPage` 2 处、`AnimationClock` 1 处（单行，不带栈轨迹）。
- 手工 7 处：`AstMessages` 2 处（随任务 4b 一起改）；`AnimatedPopup`、`AstAutoComplete` 原先挂在 `ac.debug` 下的两处调试
  打印改成 `LOG.debug`，放在 `LOG.isDebugEnabled()` 后面；`AstDialog` 2 处（脚本没圈到，见任务 3）；`PrintUtil` 1 处
  （在门禁盲区里，评审发现，见「审查」一节）。
- 三个自检迁移后先红——`AstCrudPage`、`AstMasterDetailView`、`AstWorkOrderReportPage` 原有的断言认的是旧前缀
  `[AstXxx]`——只把断言里的前缀改成 `AstXxx:` 后转绿（`red-cp-*.log`）。后来其中三个在英文 Windows 的默认
  字符集下又红了一次，见「审查」一节。
- 迁移后门禁在真树上：`LogDirectWriteCheck selftest OK (7 条)`、`LogDirectWriteCheck OK`，退出码 0
  （`ldw-post-migration.txt`）。
- 抽看真实输出（自检里制造异常，退出码都是 0）：`[ERROR] AsyncTasks: background task failed` 后面跟栈轨迹；
  `[WARN] ThemeManager: theme listener … threw: …`；`[ERROR] AnimationClock: animator listener threw, detached: …`。
- 编码探针（`log-probe.txt`，JDK 8 和 JDK 26 各跑几种控制台编码）：GBK 控制台中文原样；Cp1252 控制台上，对照用的直写是
  `?????`，经 `AstLog` 是 `\u7F3A\u5C11…`；JDK 26 配 ASCII 的 `stderr` 同样转义；加 `-Dswing.element.log.level=debug`
  后 debug 行出现。

### 任务 4b：文案两处同步

- 删掉 `DEFAULTS` 表（原文件 66–3399 行，共 3334 行）和 `messages_zh_CN.properties`；`AstMessages.java` 从 5082 行降到
  1756 行。
- **红**：`AstMessagesTest` 的新用例用到了还不存在的 `loader`，编译不过（在屏幕上看到的，没留档）。
  **绿**：`OK (4 tests)`，三个 JDK 各一遍（`i18n-green.txt`、`i18n-jdk8u514.txt`、`i18n-jdk26.txt`）。
  `AstMessages` 自检通过（`astmessages-selfcheck.txt`）。
- 偏差：`ResourceBundle` 缓存键不含 `Control` 的坑，已写在任务 4b 的末尾。
- `messages*.properties` 里带日期的批次注记提到「三包 + DEFAULTS 四源同步」的没有改：它们是当时的事实记录，保留原文，
  在文件头加了一句说明。

### 任务 5：门禁接线

- `run-checks.bat`：`echo [N/229]` 229 行，`set /a TOTAL+=1` 229 行；`tools/run-checks.py` 读到的清单是 229 项。
- `python tools/run-checks.py --single LogDirectWriteCheck`：`ALL 1 CHECKS PASSED`（`gate-single-ldw.log`）。
- `python tools/quick-checks.py --files …`（指定 `AstLog.java`、`LogDirectWriteCheck.java`、`SourceScan.java`、两个门禁脚本、
  `run-checks.bat`）：圈到四个静态门禁，`ALL 4 QUICK CHECKS PASSED`（`quick-wiring.txt`）。

### 突变检查

检查新写的用例和门禁的内置用例真能抓住回归（`mutation-log-2.py`，`mutation-log.txt`）：24 个突变体全部被杀，
没有存活的，也没有编不过的。

- `AstLog` 9 个（不转义、启动时不读阈值属性、阈值不生效、`setSink(null)` 不恢复默认输出端、记录器用全类名、
  不写栈轨迹、不读编码属性、十六进制小写、`setLevel(null)` 不拒绝），`AstMessages` 3 个（资源包缺失不报、缺包时逐键
  告警、缺包的 `error` 每次取文案都打）：都由对应的 JUnit 用例判红。
- 分界规则 5 个（改 `SourceScan`）：4 个由门禁的内置用例判红——嵌套 `selfCheck` 的方法体不跳过、把嵌套 `selfCheck`
  当分界、空方法体当分界、`main` 不再结束产品代码。第 5 个「所有方法体都当成空」内置用例看不到，只在真树上露出：
  它让扫描变严而不是变瞎，`LogDirectWriteCheck`、`RuntimeAssertCheck` 在真树上变红。
- 门禁自己 7 个：5 个由内置用例判红（不跳过嵌套方法体、豁免不生效、豁免点失效不报、匹配模式漏掉不带参数的
  `printStackTrace()`、匹配模式不容空白），2 个在临时树上的 `FAIL` 集合与基线不同（不再跳过 `demo`/`agent` 包、
  每个文件都去查豁免）。
- 偏差：第一版脚本只按退出码判杀，有三处假击杀——改 `SourceScan` 的突变体编译时没带上 `LogDirectWriteCheck`，运行时
  报找不到主类；临时树 `bad` 本来就退出 1；「匹配模式漏掉 `printStackTrace()`」那一个的锚点少一层转义没对上。
  重写成按输出判杀之后才是上面的结果。

### 任务 6：文档

按计划改完。设计文档里的数字（75 处、41 个文件）和「分界收紧」一段已回写；`docs/offline.html` 用
`python docs/generate-offline.py` 重新生成。

### 审查（任务 7 第 1–2 步）

两路只读审查（正确性与完整性 / 质量与规范）共报 1 个阻塞、6 条应改、8 条建议，都没有遗留。

**阻塞（正确性审查）**：三个自检在英文 Windows 的默认字符集下必红。`AstCrudPage`、`AstMasterDetailView`、
`AstWorkOrderReportPage` 的自检用显式 UTF-8 的流截获 `System.err`，再断言截获文本里有中文文案；迁移后日志行由
`AstLog` 编码，JDK 17 及更早的版本上它问不到流的编码，按平台默认字符集把中文转义了。本地用 JDK 8 加
`-Dfile.encoding=windows-1252` 复现，三个都是退出码 1（`red-cp1252-*.log`）。修法：截获期间把
`AstLog.ENCODING_PROPERTY` 设成 UTF-8、截获完复原，三个都是 0，默认字符集下也是 0（`green-cp1252-*.log`、
`green-default-*.log`）。这三处自检各加了三行截获前后的设置和复原，断言本身没动。随后把迁移过的 43 个组件的
自检在同一环境下各跑一遍（`cp1252-sweep.txt`）：全部退出码 0。决策日志其八，规范 §12.3。

**应改**：
1. `PrintUtil` 的打印预览面板里还有一处产品直写（渲染某页失败时写 `System.err` 再打栈轨迹）。它排在该文件的
   `selfCheck()` 之后，落在门禁的盲区里。已改成 `LOG.warn("预览页 … 渲染失败", cause)`；随后清点了全库测试入口
   之后的代码，产品直写只有这一处，其余是自检代码和基准工具的结果输出。合计迁移 77 行、42 个文件。
   决策日志其七，规范 §12.4 加了一条约定：新写的产品代码排在测试入口之前。
2. `out` 里残留的 `messages_zh_CN.properties` 不会被资源拷贝清掉。先在工作树的 `out` 里放一份旧的，
   `AstMessagesTest` 转红（`stale-red.txt`）；`build.bat`、`tools/run-checks.py` 的 `ensure_resources`、
   `tools/quick-checks.py` 改成先清掉 `src` 里已没有的 `messages*.properties` 之后，门禁运行器跑一次旧文件就没了，
   用例转绿（`stale-green.txt`）；快检这条路也验过（`stale-quick.log`）。决策日志其九。
3. `docs/components/paretochart.md` 还写着「中英三包」，已改。
4. `AstMasterDetailView` 的一处 javadoc 还在讲旧的「System.err 留痕」，已改。
5. i18n 深潜页改了标题，但 `docs/sidebar.md` 和 `docs/generate-offline.py` 里的导航标签还是「四级回落」，
   正文还写着「三级」。都已对齐，`docs/offline.html` 重新生成。
6. 「分界落在嵌套类型里的只有四个文件」少了 `AstNotification`，见下。

**我自己复核时查出来的**：
1. 上面的「四个文件」和决策日志里的「109 个文件」都是错的：普查脚本把匹配锚在行首，漏了
   `@Override protected void selfCheck() { … }` 这种写法。按门禁自己的匹配规则重数是五个文件和 120 个文件。
   决策日志、设计文档、本文已改。
2. `isBlankBody` 把声明文字也算进了方法体：左花括号写在签名下一行的空方法体被当成了分界，是变瞎的方向。
   内置用例加了第 8 条，用改之前的代码跑是红的（`ldw-red-cases.txt`）；改成从声明行起找左花括号之后转绿。
3. `indentOf` 只数空格：Tab 缩进的文件里，嵌套类型里的 `selfCheck` 会被当成顶层（审查的建议项）。内置用例加了
   第 9 条，同样先红后绿；门禁里自己那份 `indentOf` 删掉，改用 `SourceScan.indentOf`。

**建议里采纳的**：删掉 `LogDirectWriteCheck` 里没用到的 `import`；`AstLog.enabled` 的注释补上空值约定；
`AstMessages` 里的 `BUNDLE_MISSING_WARNED` 改名 `BUNDLE_MISSING_REPORTED`（它守的是一条 `error`）；
`AstLogTest.customSinkReceivesStructuredEvents` 开头显式定阈值；类注释里「断言只看 ASCII」与实际不符，已改。

**没采纳的**：审查建议对「没有方法体的声明」继续往后找测试入口。那样 `AstAbstractComponent` 的分界会挪到
文件末尾的 `main`，它后面的自检辅助方法全被当成产品代码，`RuntimeAssertCheck` 立刻变红。现状保持：这种声明
仍按分界算，全库只有这一处，它后面是自检辅助方法（`SourceScan.isBlankBody` 的注释里写明了）。

**改完之后的验证**：
- 门禁：`LogDirectWriteCheck selftest OK (9 条)`、`LogDirectWriteCheck OK`；`RuntimeAssertCheck`、`LayerBoundaryCheck`、
  `I18nKeyCheck` 在真树上都是退出码 0；临时树自测五棵通过（`ldw-selftest-2.txt`）。
- 突变检查重跑，补了上面两处修正对应的突变体：26 个全部被杀（`mutation-log.txt`）。分界规则 7 个里 6 个由
  内置用例判红，「所有方法体都当成空」仍只在真树上露出。
- JUnit：`AstLogTest` `OK (16 tests)`、`AstMessagesTest` `OK (4 tests)`，JDK 8u311、Temurin 8u514、JDK 26.0.2
  各一遍；快检在 JDK 8u311 上补跑整套，`JUnit: OK (204 tests)`。

### 任务 7：审查、全量门禁、提交

审查见上一节。全量门禁和提交：

全量门禁（2026-12-08，工作树，JDK 8u311；四个阶段的日志在 `tmp-scratch/gate-astlog-*.log`）：

- `build.bat`：`build exit=0`——编译、逐个自检、`DocSnippetCheck OK`、`CatalogGen verify OK`、`SampleCodeCheck OK`。
- `python tools/run-checks.py`：`ALL 229 CHECKS PASSED`，`LogDirectWriteCheck` 是第 95 项。
- `python tools/run-checks.py --junit`：`JUnit: OK (204 tests)`。
- `run-tests.bat`：`OK (204 tests)`，`ALL JUNIT TESTS PASSED`。

换行：83 个变更文件，79 个纯 CRLF，3 个 LF（`tools/run-checks.py`、`tools/quick-checks.py`、
`docs/generate-offline.py`，它们本来就是 LF），没有混用。门禁跑完之后只改过本节（纯文字），改完用快检重跑了
`DocSnippetCheck`。

一次提交，落在分支 `feat/batch-2-astlog-threading-disabled` 上，快进 `main`；没有推送。
