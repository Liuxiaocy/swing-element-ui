package org.swelement.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;
import java.awt.Color;

/**
 * ElementTheme 色彩数学数据层单测（基础组件校验批，2026-10-05）。
 * 手算基准：WCAG 相对亮度 L = 0.2126R'+0.7152G'+0.0722B'（通道经 gamma 展开），
 * 对比度 = (L亮+0.05)/(L暗+0.05)；黑白极限 21:1、同色 1:1。
 */
public class ElementThemeTest {

    private static final float EPS = 1e-4f;

    // ---- lerp：颜色插值 ----

    @Test public void lerpEndpoints() {
        Color a = new Color(10, 20, 30), b = new Color(200, 100, 0);
        assertEquals(a, ElementTheme.lerp(a, b, 0f));
        assertEquals(b, ElementTheme.lerp(a, b, 1f));
    }

    @Test public void lerpMidpoint() {
        Color a = new Color(0, 0, 0), b = new Color(100, 200, 60);
        Color m = ElementTheme.lerp(a, b, 0.5f);
        assertEquals(50, m.getRed());
        assertEquals(100, m.getGreen());
        assertEquals(30, m.getBlue());
    }

    // ---- contrastRatio：WCAG 对比度 ----

    @Test public void contrastRatioBlackWhite() {
        assertEquals(21f, ElementTheme.contrastRatio(Color.BLACK, Color.WHITE), 0.01f);
        assertEquals(21f, ElementTheme.contrastRatio(Color.WHITE, Color.BLACK), 0.01f);   // 对称
    }

    @Test public void contrastRatioSameColor() {
        assertEquals(1f, ElementTheme.contrastRatio(new Color(64, 128, 200), new Color(64, 128, 200)), EPS);
    }

    @Test public void contrastRatioElementPrimaryOnWhite() {
        // #409EFF 对白底 WCAG 手算：L = 0.2126×0.0513 + 0.7152×0.3415 + 0.0722×1.0 ≈ 0.3273
        // 对比度 = (1+0.05)/(0.3273+0.05) ≈ 2.782（AA 大字级 3:1 以下——正因如此库内
        // 文字用 ensureContrast 派生深色而非直接用 primary）
        float r = ElementTheme.contrastRatio(new Color(0x40, 0x9E, 0xFF), Color.WHITE);
        assertEquals(2.782f, r, 0.01f);
    }

    // ---- ensureContrast：满足阈值的派生色 ----

    @Test public void ensureContrastSatisfiesThreshold() {
        Color ref = Color.WHITE;
        Color out = ElementTheme.ensureContrast(new Color(0x40, 0x9E, 0xFF), ref, 4.5f);
        assertNotNull(out);
        float ratio = ElementTheme.contrastRatio(out, ref);
        assertTrue("派生色对比度应 ≥ 4.5, got " + ratio, ratio >= 4.45f);
    }

    @Test public void ensureContrastAlreadySufficientUnchanged() {
        // 黑字白底已是 21:1——直接返回（composite 不透明化后仍黑）
        Color out = ElementTheme.ensureContrast(Color.BLACK, Color.WHITE, 4.5f);
        assertEquals(0, out.getRed());
        assertEquals(0, out.getGreen());
        assertEquals(0, out.getBlue());
    }

    @Test public void ensureContrastMemoConsistentWithPlain() {
        Color c = new Color(0x90, 0x93, 0x99);   // textSecondary
        Color ref = new Color(0xF5, 0xF7, 0xFA); // fillLight
        Color plain = ElementTheme.ensureContrast(c, ref, 4.5f);
        Color memo1 = ElementTheme.ensureContrastMemo(c, ref, 4.5f);
        Color memo2 = ElementTheme.ensureContrastMemo(c, ref, 4.5f);   // 二次命中缓存
        assertEquals(plain, memo1);   // memo 与非 memo 同结果（纯函数）
        assertEquals(memo1, memo2);   // 缓存命中稳定
    }

    // ---- 契约 ----

    @Test public void nullColorRejected() {
        try { ElementTheme.lerp(null, Color.RED, 0.5f); fail("null 应抛 NPE"); }
        catch (NullPointerException expected) { }
        try { ElementTheme.contrastRatio(null, Color.WHITE); fail("null 应抛 NPE"); }
        catch (NullPointerException expected) { }
    }
}
