package org.swelement.framework;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import org.junit.Assert;
import org.junit.Test;
import org.swelement.composite.AstChecklistCard;
import org.swelement.composite.AstIqcCard;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstSplit;

/**
 * 基类孤儿监听器回归（2026-12-07 冒烟分诊修复②③④）：{@link AstAbstractComponent}
 * 构造器先注册主题/语言双监听器（弱引用注册表）再跑子类构造体，子类构造抛出后
 * 孤儿残留；孤儿在主题/语言切换时不得抛告警。对应三个守卫：
 * AstSplit.applyDividerTheme、AstChecklistCard.syncResultBar、AstIqcCard.syncVerdictBar。
 * <p>
 * (a) 三个守卫都是普通 {@code if}（规范 §12.1：产品代码不得出现 assert），JUnit 入口
 * 不带 {@code -ea} 也照常生效。
 * <p>
 * (b) 已知「空过」窗口：孤儿经弱引用注册表持有，构造失败与切换之间理论上可能已被
 * GC 回收，那时测试会空过；两次操作紧邻、中间几乎不分配对象，实际可忽略。不要试图
 * 用「子类构造体里先保存 {@code this} 再抛」的强引用变体消除它——那样所有父类字段
 * 都已赋值（super 正常返回），守卫本就不触发，测不到目标状态。
 */
public class AstAbstractComponentTest {

    @Test
    public void splitOrphanSurvivesThemeAndLocaleSwitch() throws Exception {
        pokeOrphanAndAssertNoWarning(new Runnable() { public void run() {
            new AstSplit(null, null);   // 非法实参：基类已注册 this，构造体抛 IAE
        }});
    }

    @Test
    public void checklistCardOrphanSurvivesThemeAndLocaleSwitch() throws Exception {
        pokeOrphanAndAssertNoWarning(new Runnable() { public void run() {
            new AstChecklistCard("");   // 空 title：构造体校验即抛 IAE
        }});
    }

    @Test
    public void iqcCardOrphanSurvivesThemeAndLocaleSwitch() throws Exception {
        pokeOrphanAndAssertNoWarning(new Runnable() { public void run() {
            new AstIqcCard("");   // 空 title：构造体校验即抛 IAE
        }});
    }

    /** 共用骨架：构造失败后捕获 stderr，切一个与当前不同的主题、再切一个与当前
     *  不同的语言，断言捕获内容里没有同时含 listener 与 threw 的行；finally 里恢复
     *  语言、主题与 System.err。 */
    private static void pokeOrphanAndAssertNoWarning(Runnable failingConstruction) throws Exception {
        try {
            failingConstruction.run();
            Assert.fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // 即目的：构造失败残留孤儿监听器
        }

        PrintStream origErr = System.err;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        System.setErr(new PrintStream(buf, true, "UTF-8"));
        String savedTheme = ThemeManager.getCurrent().getName();
        Locale savedLocale = AstMessages.getLocale();
        try {
            String target = null;
            List<String> themes = ThemeManager.getAvailableThemes();
            for (String t : themes) {
                if (!t.equals(savedTheme)) { target = t; break; }   // 挑第一个异名主题，保证真的切换
            }
            Assert.assertNotNull("没有可与当前区分的已注册主题", target);
            ThemeManager.setCurrent(target);
            // 语言必须真切换：目标与当前相同则 setLocale 不广播（!old.equals(l) 才
            // fire），孤儿监听器探不到——守卫缺失的回归会在「当前恰为英文」时空过。
            // 当前是英文就切简体中文，否则切英文。
            Locale switchTo = Locale.ENGLISH.equals(savedLocale)
                    ? Locale.SIMPLIFIED_CHINESE : Locale.ENGLISH;
            AstMessages.setLocale(switchTo);
            for (String line : buf.toString().split("\r?\n")) {
                Assert.assertFalse("孤儿监听器告警泄漏：" + line,
                        line.contains("listener") && line.contains("threw"));
            }
        } finally {
            AstMessages.setLocale(savedLocale);
            ThemeManager.setCurrent(savedTheme);
            System.setErr(origErr);
        }
    }
}
