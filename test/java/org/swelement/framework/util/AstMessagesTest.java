package org.swelement.framework.util;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * AstMessages 取文案回落的 JUnit 检查（开发规范 §12.1）。缺键回落键名本身并告警一次
 * 是预期行为，但告警不该漏进 JUnit 通道的输出——tools/run-checks.py 对自检输出里
 * 出现 [AstMessages] 前缀判失败，所以这里自捕 System.err（finally 恢复，不泄漏到后续用例）。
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
            if (line.contains("[AstMessages]") && line.contains("zz.no-such-key")) {
                marked++;
            }
        }
        assertEquals("第一次调用后应恰有一条缺键告警（含前缀与键名）", 1, marked);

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
}
