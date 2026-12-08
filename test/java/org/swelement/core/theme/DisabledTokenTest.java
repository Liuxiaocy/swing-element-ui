package org.swelement.core.theme;

import org.junit.Test;
import org.swelement.core.ElementTheme;

import java.awt.Color;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 禁用文字色令牌契约（2026-12-07 裁定，批次二 · 6 收口）：
 * <ul>
 *   <li>浅色由 {@code #C0C4CC} 经 {@code ensureContrast(..., FILL_BLANK, 3.3f)} 派生为 {@code #86898F}，
 *       覆盖全库浅色禁用底面均 >= 3.0:1 且与常规文字有明显亮度分层；</li>
 *   <li>暗色保持 {@code #8D9095} 不动，覆盖暗色全部 6 个状态面及右键菜单 hover 底均 >= 3.0:1。</li>
 * </ul>
 */
public class DisabledTokenTest {

    @Test
    public void lightTextDisabledDerivedAndMeetsThreeToOneOnAllDisabledSurfaces() {
        ElementLightTheme light = new ElementLightTheme();
        Color dis = light.getTextDisabled();
        Color expected = ElementTheme.ensureContrast(new Color(0xC0C4CC), light.getFillBlank(), 3.3f);
        assertEquals("light textDisabled 应等于 ensureContrast(#C0C4CC, fillBlank, 3.3f)", expected, dis);
        assertEquals("light textDisabled 派生色值应为 #86898F", new Color(0x86898F), dis);

        Color menuHover = ElementTheme.lerp(light.getOverlaySurface(), light.getPrimary(), 0.08f);
        Color[] surfaces = {
                light.getFillBlank(),
                light.getFillLight(),
                light.getFillBase(),
                light.getOverlaySurface(),
                menuHover,
                light.getBorderLighter()
        };
        String[] names = { "fillBlank", "fillLight", "fillBase", "overlaySurface", "menuHover", "borderLighter" };
        for (int i = 0; i < surfaces.length; i++) {
            float r = ElementTheme.contrastRatio(dis, surfaces[i]);
            assertTrue("light textDisabled vs " + names[i] + " 应 >= 3.0:1, got " + r, r >= 3.0f);
        }
        float lumGap = Math.abs(ElementTheme.luminance(dis) - ElementTheme.luminance(light.getTextRegular()));
        assertTrue("light textDisabled 应与 textRegular 拉开亮度层次, gap=" + lumGap, lumGap > 0.02f);
        assertTrue("light checked-disabled 勾选框白对勾对 textDisabled 底应 >= 3.0:1",
                ElementTheme.contrastRatio(Color.WHITE, dis) >= 3.0f);
    }

    @Test
    public void darkTextDisabledUnchangedAndMeetsThreeToOneOnAllSurfaces() {
        ElementDarkTheme dark = new ElementDarkTheme();
        Color dis = dark.getTextDisabled();
        assertEquals("dark textDisabled 保持 #8D9095 不动", new Color(0x8D9095), dis);

        Color menuHover = ElementTheme.lerp(dark.getOverlaySurface(), dark.getPrimary(), 0.08f);
        Color[] surfaces = {
                dark.getFillBlank(),
                dark.getFillLight(),
                dark.getOverlaySurface(),
                dark.getFillBase(),
                dark.hoverSurface(dark.getFillBlank()),
                dark.pressSurface(dark.getFillBlank()),
                menuHover
        };
        String[] names = {
                "fillBlank", "fillLight", "overlaySurface", "fillBase",
                "hover(fillBlank)", "press(fillBlank)", "menuHover"
        };
        for (int i = 0; i < surfaces.length; i++) {
            float r = ElementTheme.contrastRatio(dis, surfaces[i]);
            assertTrue("dark textDisabled vs " + names[i] + " 应 >= 3.0:1, got " + r, r >= 3.0f);
        }
        float lumGap = Math.abs(ElementTheme.luminance(dis) - ElementTheme.luminance(dark.getTextRegular()));
        assertTrue("dark textDisabled 应与 textRegular 拉开亮度层次, gap=" + lumGap, lumGap > 0.02f);
    }
}
