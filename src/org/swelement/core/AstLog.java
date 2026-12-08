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
