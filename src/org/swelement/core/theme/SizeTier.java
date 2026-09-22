package org.swelement.core.theme;

/**
 * 控件尺寸档位枚举 —— 控件高度的唯一表达（确定性律 2：尺寸唯一定义）。
 * <p>序数 0/1/2 与全部既有组件的 SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2 int 常量对齐；
 * 高度取值经 {@link Theme#getControlHeight(SizeTier)}（40/32/28，全主题唯一）。
 */
public enum SizeTier {
    /** 大号（高度 40px）。 */
    LARGE,
    /** 默认（高度 32px）。 */
    DEFAULT,
    /** 小号（高度 28px）。 */
    SMALL;

    /** 旧 int 档位（0/1/2）桥接；非法值抛 IllegalArgumentException（与各组件 setSize(int) 行为一致）。 */
    public static SizeTier of(int legacy) {
        if (legacy < 0 || legacy > 2) throw new IllegalArgumentException("size tier: " + legacy);
        return values()[legacy];
    }

    /** 自检：序数桥接、非法值、三档高度。 */
    public static void main(String[] args) {
        assert of(0) == LARGE && of(1) == DEFAULT && of(2) == SMALL : "桥接 0/1/2";
        assert LARGE.ordinal() == 0 && DEFAULT.ordinal() == 1 && SMALL.ordinal() == 2
                : "序数必须与 SIZE_* int 常量对齐";
        boolean threw = false;
        try { of(3); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法档位必须抛 IAE";
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        assert t.getControlHeight(LARGE) == 40 : "LARGE=40, got " + t.getControlHeight(LARGE);
        assert t.getControlHeight(DEFAULT) == 32 : "DEFAULT=32, got " + t.getControlHeight(DEFAULT);
        assert t.getControlHeight(SMALL) == 28 : "SMALL=28, got " + t.getControlHeight(SMALL);
        // 终审 M-6：getControlHeight 入参防御 —— null 必须抛 NullPointerException
        boolean npe = false;
        try { t.getControlHeight(null); } catch (NullPointerException e) { npe = true; }
        assert npe : "getControlHeight(null) 必须抛 NullPointerException";
        System.out.println("SizeTier self-check OK");
    }
}
