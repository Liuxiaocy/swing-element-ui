package org.swelement.framework.util;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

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
}
