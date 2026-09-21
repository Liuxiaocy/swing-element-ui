package org.swelement.core.theme;

/**
 * 间距档位枚举 —— 布局 API 的唯一间距参数形态（确定性律 1：间距唯一定义）。
 * <p>六档与 Theme 尺码层一一对应：XS=4 SM=8 MD=16 LG=24 XL=32 XXL=48（间距不随主题变化）。
 * <p>语义层（inline/element/group/section）不进枚举：语义是各布局组件**默认值**的选择
 * （如 AstRow 默认 SM），由构造器表达；API 面只暴露 6 档尺码，参数空间最小化。
 */
public enum Space {
    /** 尺码层 xs：4px。 */
    XS { @Override public int resolve(Theme t) { return t.getSpaceXs(); } },
    /** 尺码层 sm：8px，语义 inline 档。 */
    SM { @Override public int resolve(Theme t) { return t.getSpaceSm(); } },
    /** 尺码层 md：16px，语义 element 档。 */
    MD { @Override public int resolve(Theme t) { return t.getSpaceMd(); } },
    /** 尺码层 lg：24px，语义 group 档。 */
    LG { @Override public int resolve(Theme t) { return t.getSpaceLg(); } },
    /** 尺码层 xl：32px。 */
    XL { @Override public int resolve(Theme t) { return t.getSpaceXl(); } },
    /** 尺码层 xxl：48px，语义 section 档。 */
    XXL { @Override public int resolve(Theme t) { return t.getSpaceXxl(); } };

    /** 解析为当前主题像素值（只委托尺码层 getter，不新增数值来源）。 */
    public abstract int resolve(Theme t);

    /** 自检：六档解析值与尺码层 getter 恒等，且等于 4/8/16/24/32/48（全主题一致）。 */
    public static void main(String[] args) {
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        int[] expected = {4, 8, 16, 24, 32, 48};
        Space[] tiers = {XS, SM, MD, LG, XL, XXL};
        for (int i = 0; i < tiers.length; i++) {
            assert tiers[i].resolve(t) == expected[i]
                    : tiers[i] + " 应解析为 " + expected[i] + ", got " + tiers[i].resolve(t);
        }
        assert XS.resolve(t) == t.getSpaceXs() && SM.resolve(t) == t.getSpaceSm()
                && MD.resolve(t) == t.getSpaceMd() && LG.resolve(t) == t.getSpaceLg()
                && XL.resolve(t) == t.getSpaceXl() && XXL.resolve(t) == t.getSpaceXxl()
                : "resolve 必须与尺码层 getter 恒等";
        System.out.println("Space self-check OK");
    }
}
