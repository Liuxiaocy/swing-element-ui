package org.swelement.core.theme;

/**
 * 全局密度档（W3-2/U2 · 2026-10-26）：一键重定全库控件高度梯——车间密集屏（COMPACT）与
 * 管理驾驶舱（LARGE）双场景。挂接点即 {@link Theme#getControlHeight(SizeTier)} 档位唯一来源
 * （布局体系 P1 收敛的红利兑现：主力表单件已全数经此取高，改一层全局生效）。
 *
 * <p>梯表（DEFAULT 与历史字面值逐位一致——零漂移保证）：</p>
 * <table border="1">
 *   <tr><th>档位</th><th>LARGE</th><th>DEFAULT</th><th>SMALL</th></tr>
 *   <tr><td>COMPACT</td><td>34</td><td>28</td><td>24</td></tr>
 *   <tr><td>DEFAULT</td><td>40</td><td>32</td><td>28</td></tr>
 *   <tr><td>LARGE</td><td>46</td><td>38</td><td>32</td></tr>
 * </table>
 *
 * <p>切换经 {@link ThemeManager#setDensity(Density)}：置位并复用主题变更广播
 * （old==new==当前主题——组件默认钩 revalidate+repaint 后按新梯重排）。字号不随密度
 * （V1 边界：字号四个排版预设独立，联动会波及全部手排文字位）。</p>
 *
 * <p>已知例外（有意）：AstFloatField 浮标签系保留独立梯 {48,44,40}（浮动标签空间语义），
 * 不随密度档。</p>
 */
public enum Density {
    /** 紧凑（34/28/24）——车间密集屏。 */
    COMPACT(34, 28, 24),
    /** 默认（40/32/28）——与历史字面值逐位一致。 */
    DEFAULT(40, 32, 28),
    /** 宽松（46/38/32）——管理驾驶舱。 */
    LARGE(46, 38, 32);

    private final int large;
    private final int standard;
    private final int small;

    Density(int large, int standard, int small) {
        this.large = large;
        this.standard = standard;
        this.small = small;
    }

    /**
     * 档位高度。
     *
     * @param tier 尺寸档位（null 抛 NPE——与 getControlHeight 口径一致）
     * @return 高度（px）
     */
    public int height(SizeTier tier) {
        java.util.Objects.requireNonNull(tier, "size tier must not be null");
        switch (tier) {
            case LARGE: return large;
            case DEFAULT: return standard;
            default: return small;
        }
    }

    /**
     * 自检：三档梯表 / DEFAULT 零漂移（40/32/28 逐位）/ getControlHeight 全档联动 /
     * setDensity 广播与同档 no-op / 组件级实效（AstButton 首选高随档变）/ 现场恢复。
     */
    public static void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        assert COMPACT.height(SizeTier.LARGE) == 34 && COMPACT.height(SizeTier.DEFAULT) == 28
                && COMPACT.height(SizeTier.SMALL) == 24 : "COMPACT 梯 34/28/24";
        assert LARGE.height(SizeTier.LARGE) == 46 && LARGE.height(SizeTier.DEFAULT) == 38
                && LARGE.height(SizeTier.SMALL) == 32 : "LARGE 梯 46/38/32";
        // DEFAULT 零漂移：与历史字面值逐位一致（既有全部门禁的前置不变量）
        assert DEFAULT.height(SizeTier.LARGE) == 40 && DEFAULT.height(SizeTier.DEFAULT) == 32
                && DEFAULT.height(SizeTier.SMALL) == 28 : "DEFAULT 梯 40/32/28（零漂移）";

        Theme t = ThemeManager.getCurrent();
        String savedTheme = t.getName();
        Density savedDensity = ThemeManager.getDensity();
        final int[] fired = {0};
        ThemeManager.ThemeChangeListener probe = new ThemeManager.ThemeChangeListener() {
            /** 计数。 */
            public void onThemeChanged(Theme o, Theme n) { fired[0]++; }
        };
        try {
            // getControlHeight 全档联动
            ThemeManager.setDensity(COMPACT);
            assert t.getControlHeight(SizeTier.LARGE) == 34 && t.getControlHeight(SizeTier.SMALL) == 24
                    : "COMPACT 下 getControlHeight 应联动";
            ThemeManager.setDensity(LARGE);
            assert t.getControlHeight(SizeTier.DEFAULT) == 38 : "LARGE 下 getControlHeight 应联动";
            // 广播：切档触发（old==new==当前主题）；同档 no-op
            ThemeManager.addThemeChangeListener(probe);
            fired[0] = 0;
            ThemeManager.setDensity(COMPACT);
            assert fired[0] >= 1 : "切档应复用主题广播（组件默认钩重排）";
            fired[0] = 0;
            ThemeManager.setDensity(COMPACT);
            assert fired[0] == 0 : "同档重设应 no-op 不广播";
            ThemeManager.removeThemeChangeListener(probe);
            // S3 解耦：用 framework 基类匿名子类测档位联动（不引用 ui 包——core 不应反向依赖 ui）
            org.swelement.framework.AstAbstractComponent probeC = new org.swelement.framework.AstAbstractComponent() {
                @Override protected void selfCheck() { }
                @Override public java.awt.Dimension getPreferredSize() {
                    return new java.awt.Dimension(100, ThemeManager.getCurrent().getControlHeight(SizeTier.DEFAULT));
                }
            };
            assert probeC.getPreferredSize().height == 28 : "COMPACT 默认档应 28, got " + probeC.getPreferredSize().height;
            ThemeManager.setDensity(LARGE);
            assert probeC.getPreferredSize().height == 38 : "LARGE 默认档应 38, got " + probeC.getPreferredSize().height;
        } finally {
            ThemeManager.setDensity(savedDensity);
            if (!savedTheme.equals(ThemeManager.getCurrent().getName())) {
                ThemeManager.setCurrent(savedTheme);
            }
        }
        assert ThemeManager.getDensity() == savedDensity : "自检后密度现场恢复";
        // 公开 API 冒烟（null IAE + 正常切档走广播）
        boolean threw = false;
        try { ThemeManager.setDensity(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDensity(null) 必须 IAE";
        System.out.println("Density self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
