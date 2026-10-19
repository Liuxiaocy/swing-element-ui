package org.swelement.core.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Space/SizeTier 间距与档位 token 数据层单测（基础组件校验批，2026-10-05）。
 * Space 六档：XS=4 SM=8 MD=16 LG=24 XL=32 XXL=48（不随主题变）；SizeTier 高度
 * 由 Theme.getControlHeight 决定（light 主题 40/32/28）。手算基准。
 */
public class SpaceSizeTierTest {

    static Theme theme;

    @BeforeClass public static void setup() {
        ThemeManager.ensureDefaultTheme();
        theme = ThemeManager.getCurrent();
    }

    @Test public void spaceSixTiersFixedValues() {
        assertEquals(4,  Space.XS.resolve(theme));
        assertEquals(8,  Space.SM.resolve(theme));
        assertEquals(16, Space.MD.resolve(theme));
        assertEquals(24, Space.LG.resolve(theme));
        assertEquals(32, Space.XL.resolve(theme));
        assertEquals(48, Space.XXL.resolve(theme));
    }

    @Test public void spaceEnumOrder() {
        assertEquals(6, Space.values().length);
        assertEquals(Space.XS, Space.values()[0]);
        assertEquals(Space.XXL, Space.values()[5]);
    }

    @Test public void sizeTierHeights4032_28() {
        assertEquals(40, theme.getControlHeight(SizeTier.LARGE));
        assertEquals(32, theme.getControlHeight(SizeTier.DEFAULT));
        assertEquals(28, theme.getControlHeight(SizeTier.SMALL));
    }

    @Test public void sizeTierEnumOrder() {
        assertEquals(3, SizeTier.values().length);
    }

    @Test public void spaceResolveAgreesWithThemeGetter() {
        // resolve 即转发 Theme getter（单源）
        assertEquals(theme.getSpaceXs(), Space.XS.resolve(theme));
        assertEquals(theme.getSpaceMd(), Space.MD.resolve(theme));
        assertEquals(theme.getSpaceXxl(), Space.XXL.resolve(theme));
        assertTrue(theme.getSpaceLg() >= theme.getSpaceSm());   // 单调不减
    }
}
