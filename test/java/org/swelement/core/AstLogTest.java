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
