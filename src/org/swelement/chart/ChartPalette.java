package org.swelement.chart;

import java.awt.Color;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;

/**
 * 图表分类色板（设计文档 §6）：主题语义色优先 + Element 系扩展色，明暗主题两套。
 * <p>解析顺序（每槽位独立）：{@code theme.getColor("chartSeriesN")}（主题显式图表色）
 * → 前 5 槽位语义色（primary/success/warning/danger/info）→ 内置默认表；
 * 深色主题对扩展槽位（第 6-8）默认表提亮 20%。
 */
public final class ChartPalette {

    /** 色板槽数；seriesColor 超界按本值循环取模。 */
    public static final int SIZE = 8;

    /** 内置浅色默认表：前 5 = Element 语义色，后 3 = 扩展色（青/紫/粉）。 */
    private static final String[] LIGHT_DEFAULT = {
            "#409EFF", "#67C23A", "#E6A23C", "#F56C6C", "#909399", "#36B8CE", "#9D6FE8", "#EA7CCC"
    };

    private static final String[] SEMANTIC_KEYS = {"primary", "success", "warning", "danger", "info"};

    private final Color[] colors;

    private ChartPalette(Color[] colors) { this.colors = colors; }

    /**
     * 从主题解析 8 槽位色板（每槽位独立按四层回落：主题显式图表色 chartSeriesN →
     * 前 5 槽位语义色 → 内置浅色默认表 → 深色主题扩展槽位提亮 20%）。
     *
     * @param theme 主题（null → IllegalArgumentException）
     * @return 全槽位非 null 的色板实例
     */
    public static ChartPalette resolve(Theme theme) {
        if (theme == null) throw new IllegalArgumentException("theme cannot be null");
        Color[] cs = new Color[SIZE];
        for (int i = 0; i < SIZE; i++) {
            Color c = theme.getColor("chartSeries" + (i + 1)); // ① 主题显式图表色
            if (c == null && i < SEMANTIC_KEYS.length) c = theme.getColor(SEMANTIC_KEYS[i]); // ② 语义色
            if (c == null) c = Color.decode(LIGHT_DEFAULT[i]); // ③ 内置默认表
            if (theme.isDark() && i >= SEMANTIC_KEYS.length) c = ElementTheme.lighten(c, 0.2f); // ④ 深色扩展槽提亮
            cs[i] = c;
        }
        return new ChartPalette(cs);
    }

    /** 系列色（支持负数循环取模）。 */
    public Color seriesColor(int index) {
        return colors[Math.floorMod(index, colors.length)];
    }

    /** 色板槽数（恒 {@link #SIZE}）。 */
    public int colorCount() { return colors.length; }

    /**
     * 组件级色板覆写合成（可视化 V6 spec §5）：overrides 槽位优先，null 元素回落
     * {@code base} 对应槽；超槽位按 overrides 长度循环取模（同默认表语义）。
     * 返回全新实例，不改 {@code base}；{@code base} 或 overrides 为 null/空时原样返回。
     */
    public static ChartPalette overlay(ChartPalette base, Color[] overrides) {
        if (base == null) throw new IllegalArgumentException("base cannot be null");
        if (overrides == null || overrides.length == 0) return base;
        Color[] cs = new Color[SIZE];
        for (int i = 0; i < SIZE; i++) {
            Color o = overrides[Math.floorMod(i, overrides.length)];
            cs[i] = o != null ? o : base.colors[Math.floorMod(i, base.colors.length)];
        }
        return new ChartPalette(cs);
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        Theme light = org.swelement.core.theme.ThemeManager.getCurrent();
        ChartPalette p = resolve(light);

        // ① 槽数与空值
        assert p.colorCount() == SIZE : "色板恒 8 槽";
        for (int i = 0; i < SIZE; i++) assert p.seriesColor(i) != null : "槽位 " + i + " 不应为 null";

        // ② 前 5 槽位 = 主题语义色（主题未提供 getColor 通道时退化为内置表，仍非 null）
        Color[] semantic = {light.getPrimary(), light.getSuccess(), light.getWarning(),
                light.getDanger(), light.getInfo()};
        for (int i = 0; i < 5; i++) {
            Color expect = light.getColor(SEMANTIC_KEYS[i]) != null
                    ? light.getColor(SEMANTIC_KEYS[i]) : semantic[i];
            assert p.seriesColor(i).equals(expect)
                    : "槽位 " + i + " 应为语义色, got " + p.seriesColor(i);
        }

        // ③ 相邻系列色区分度：RGB 欧氏距离 ≥ 60（浅色）
        assertAdjacent(p, "light");

        // ④ 深色主题：扩展槽位提亮、区分度仍成立
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                ChartPalette pd = resolve(org.swelement.core.theme.ThemeManager.getCurrent());
                for (int i = 0; i < SIZE; i++)
                    assert pd.seriesColor(i) != null : tn + " 槽位 " + i + " 不应为 null";
                assertAdjacent(pd, tn);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved)
                : "自检应恢复主题现场";

        // ⑤ 循环取模（含负数）
        assert p.seriesColor(SIZE).equals(p.seriesColor(0)) : "超界循环";
        assert p.seriesColor(-1).equals(p.seriesColor(SIZE - 1)) : "负数循环取模";

        // ⑥ 主题显式覆写优先：匿名主题覆写 chartSeries1
        Theme custom = new Theme() {
            /** 自检夹具主题名。 */
            public String getName() { return "chart-palette-test"; }
            /** 夹具：语义色统一红（自检只关心 chartSeries1 显式覆写通道）。 */
            public Color getPrimary() { return Color.RED; }
            /** 夹具：语义色统一红。 */
            public Color getSuccess() { return Color.RED; }
            /** 夹具：语义色统一红。 */
            public Color getWarning() { return Color.RED; }
            /** 夹具：语义色统一红。 */
            public Color getDanger() { return Color.RED; }
            /** 夹具：语义色统一红。 */
            public Color getInfo() { return Color.RED; }
            /** 夹具：文本色占位。 */
            public Color getTextPrimary() { return Color.BLACK; }
            /** 夹具：文本色占位。 */
            public Color getTextRegular() { return Color.BLACK; }
            /** 夹具：文本色占位。 */
            public Color getTextSecondary() { return Color.DARK_GRAY; }
            /** 夹具：文本色占位。 */
            public Color getTextPlaceholder() { return Color.GRAY; }
            /** 夹具：文本色占位。 */
            public Color getTextDisabled() { return Color.LIGHT_GRAY; }
            /** 夹具：边框色占位。 */
            public Color getBorderBase() { return Color.GRAY; }
            /** 夹具：边框色占位。 */
            public Color getBorderLight() { return Color.LIGHT_GRAY; }
            /** 夹具：边框色占位。 */
            public Color getBorderLighter() { return Color.LIGHT_GRAY; }
            /** 夹具：填充色占位。 */
            public Color getFillBlank() { return Color.WHITE; }
            /** 夹具：填充色占位。 */
            public Color getFillBase() { return Color.WHITE; }
            /** 夹具：填充色占位。 */
            public Color getFillLight() { return Color.WHITE; }
            /** 夹具：圆角占位。 */
            public int getRadiusSmall() { return 2; }
            /** 夹具：圆角占位。 */
            public int getRadiusBase() { return 4; }
            /** 夹具：圆角占位。 */
            public int getRadiusLarge() { return 8; }
            /** 夹具：字体占位。 */
            public java.awt.Font getFontSmall() { return new java.awt.Font("Dialog", 0, 12); }
            /** 夹具：字体占位。 */
            public java.awt.Font getFontBase() { return new java.awt.Font("Dialog", 0, 14); }
            /** 夹具：字体占位。 */
            public java.awt.Font getFontLarge() { return new java.awt.Font("Dialog", 0, 16); }
            /** 夹具唯一有效通道：仅 chartSeries1 返回 MAGENTA（验证显式覆写最优先）。 */
            public Color getColor(String key) {
                return "chartSeries1".equals(key) ? Color.MAGENTA : null;
            }
            /** 夹具：无字体映射通道。 */
            public java.awt.Font getFont(String key) { return null; }
        };
        ChartPalette pc = resolve(custom);
        assert pc.seriesColor(0).equals(Color.MAGENTA) : "chartSeries1 显式覆写应最优先";

        // ⑦（可视化 V6 T3）overlay 合成：覆写槽优先、null 槽回落、循环取模、不改 base
        ChartPalette po = overlay(p, new Color[]{Color.BLUE, null});
        assert po.seriesColor(0).equals(Color.BLUE) : "覆写槽 0 应为自定义色";
        assert po.seriesColor(1).equals(p.seriesColor(1)) : "null 槽应回落 base 对应槽";
        assert po.seriesColor(2).equals(Color.BLUE) : "超槽位按 overrides 长度循环取模";
        assert po.colorCount() == SIZE : "overlay 槽数不变";
        ChartPalette pAllNull = overlay(p, new Color[]{null, null, null, null, null, null, null, null});
        assert pAllNull.seriesColor(0).equals(p.seriesColor(0))
                && pAllNull.seriesColor(7).equals(p.seriesColor(7)) : "全 null 覆写应等价 base";
        assert overlay(p, null) == p && overlay(p, new Color[0]) == p : "空覆写应原样返回";

        System.out.println("ChartPalette self-check OK");
    }

    /** 相邻系列色 RGB 欧氏距离 ≥ 60（spec §9 验收线）。 */
    private static void assertAdjacent(ChartPalette p, String tag) {
        for (int i = 0; i < SIZE - 1; i++) {
            double d = dist(p.seriesColor(i), p.seriesColor(i + 1));
            assert d >= 60d : tag + " 相邻槽位 " + i + "-" + (i + 1) + " 距离 " + d + " < 60";
        }
    }

    private static double dist(Color a, Color b) {
        int dr = a.getRed() - b.getRed(), dg = a.getGreen() - b.getGreen(),
                db = a.getBlue() - b.getBlue();
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /** 自检入口：槽位回落序/语义色/区分度/循环取模/显式覆写/overlay 合成等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
