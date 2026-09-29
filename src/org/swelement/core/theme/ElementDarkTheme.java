package org.swelement.core.theme;

import java.awt.Color;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

import org.swelement.core.ElementTheme;

/**
 * Element 深色主题实现。
 * <p>
 * 基于 Element Plus dark 设计规范的深色主题，提供完整的颜色、字体和尺寸定义。
 * 由 {@link ThemeManager#ensureDefaultTheme()} 与 {@link ElementLightTheme} 一并注册，
 * 可通过 {@code ThemeManager.setCurrent("element-dark")} 切换。
 * </p>
 *
 * <h3>设计规范（Element Plus dark）</h3>
 * <ul>
 *   <li>语义色：沿用浅色主题值（primary #409EFF / success #67C23A / warning #E6A23C /
 *       danger #F56C6C / info #909399），保证品牌一致性</li>
 *   <li>窗口底（fillBlank）：#141414；填充（fillBase #303030 / fillLight #262727）；
 *       浮层/卡片表面（overlaySurface）：#262727（提亮一级分层）</li>
 *   <li>文字：#E5EAF3 / #CFD3DC / #B0B4BC / #8D9095（textSecondary 由 EP dark 的
 *       #A3A6AD 提亮至 #B0B4BC，以满足 hover 派生面 WCAG AA ≥ 4.5:1）</li>
 *   <li>边框：#4C4D4F / #414243 / #363637</li>
 * </ul>
 *
 * <h3>状态派生</h3>
 * <p>
 * {@code hoverSurface}/{@code pressSurface} 公式与浅色主题一致（hover 向亮 20%、
 * press 向暗 10%，即 Radiance dark 的 surfaceBright/Dim 叠加语义），全状态对比度
 * 矩阵断言通过；perf 2026-09-29 起以值键 LRU 缓存覆写（同面重复派生免分配，值逐位不变）。
 * </p>
 *
 * @see ThemeManager
 * @see ElementLightTheme
 */
public class ElementDarkTheme implements Theme {
    // ==================== 常量定义 ====================

    // 语义色常量（沿用浅色主题值，保持品牌一致）
    /** 主色 #409EFF */
    private static final Color PRIMARY = new Color(0x409EFF);

    /** 成功色 #67C23A */
    private static final Color SUCCESS = new Color(0x67C23A);

    /** 警告色 #E6A23C */
    private static final Color WARNING = new Color(0xE6A23C);

    /** 危险色 #F56C6C */
    private static final Color DANGER = new Color(0xF56C6C);

    /** 信息色 #909399 */
    private static final Color INFO = new Color(0x909399);

    // 文字色常量
    /** 主文字色 #E5EAF3 */
    private static final Color TEXT_PRIMARY = new Color(0xE5EAF3);

    /** 常规文字色 #CFD3DC */
    private static final Color TEXT_REGULAR = new Color(0xCFD3DC);

    /**
     * 次要文字色 #B0B4BC。
     * <p>EP dark 原值 #A3A6AD，在 hoverSurface(fillBlank)（= #434343）派生面上
     * 对比度仅 4.06:1，按规范提亮至 #B0B4BC（该面对比度 4.76:1）。</p>
     */
    private static final Color TEXT_SECONDARY = new Color(0xB0B4BC);

    /** 占位文字色 #8D9095 */
    private static final Color TEXT_PLACEHOLDER = new Color(0x8D9095);

    /** 禁用文字色 #8D9095（与占位同档，口径同浅色主题） */
    private static final Color TEXT_DISABLED = new Color(0x8D9095);

    // 边框色常量
    /** 基础边框色 #4C4D4F */
    private static final Color BORDER_BASE = new Color(0x4C4D4F);

    /** 浅色边框色 #414243 */
    private static final Color BORDER_LIGHT = new Color(0x414243);

    /** 更浅边框色 #363637 */
    private static final Color BORDER_LIGHTER = new Color(0x363637);

    // 填充色常量
    /** 空白填充色（窗口底）#141414 */
    private static final Color FILL_BLANK = new Color(0x141414);

    /** 基础填充色 #303030 */
    private static final Color FILL_BASE = new Color(0x303030);

    /** 浅色填充色 #262727 */
    private static final Color FILL_LIGHT = new Color(0x262727);

    /** 浮层/卡片表面色 #262727（与 fillLight 同源、Element Plus 暗色弹层标准色） */
    private static final Color OVERLAY_SURFACE = new Color(0x262727);

    // 圆角常量（与浅色主题一致）
    /** 小圆角 2px */
    private static final int RADIUS_SMALL = 2;

    /** 基础圆角 4px */
    private static final int RADIUS_BASE = 4;

    /** 大圆角 8px */
    private static final int RADIUS_LARGE = 8;

    // 字体常量（与浅色主题一致：14/16/18）
    /** 小号字体 14px */
    private static final Font FONT_SMALL = ElementTheme.familyFont(Font.PLAIN, 14);   // 字体族回退栈（YaHei 可用时逐位不变）

    /** 基础字体 16px */
    private static final Font FONT_BASE = ElementTheme.familyFont(Font.PLAIN, 16);

    /** 大号字体 18px */
    private static final Font FONT_LARGE = ElementTheme.familyFont(Font.PLAIN, 18);

    // ==================== 派生 token（static final 字段，perf 2026-09-29） ====================
    // 原为 Theme 接口 default 方法：每次调用现算（getDangerText 走默认公式、
    // getPrimaryTextDeep 跑 ensureContrast、getPrimaryBorderTint 跑 composite），
    // paint 期高频取用是每帧分配热点。落构造期一次算好的静态字段，值=原公式结果
    // 逐位不变（ThemeManager.selfCheck 以「同实例 + 值与旧公式逐位相等」双锚定）；
    // 接口 default 保留作自定义主题回退。

    /** 危险文字色：暗色语义别名 danger（对 fillBlank #141414 已 6.36:1 达标）。 */
    private static final Color DANGER_TEXT = DANGER;

    /** 主色淡染填充面：默认公式 dark 分支——α18 主色半透明（调用方叠加在自身底色上）。 */
    private static final Color PRIMARY_FILL_TINT =
            new Color(PRIMARY.getRed(), PRIMARY.getGreen(), PRIMARY.getBlue(), 18);

    /** 主色淡染描边：默认公式 dark 分支——α60 主色对 fillBase 合成的不透明淡染。 */
    private static final Color PRIMARY_BORDER_TINT = ElementTheme.composite(
            new Color(PRIMARY.getRed(), PRIMARY.getGreen(), PRIMARY.getBlue(), 60), FILL_BASE);

    /** 主色深文字变体：默认公式 dark 分支——ensureContrast(PRIMARY, FILL_BLANK, 4.5)
     *  派生（dark primary 对 fillBlank 6.63:1 本达标，原样返回）。 */
    private static final Color PRIMARY_TEXT_DEEP =
            ElementTheme.ensureContrast(PRIMARY, FILL_BLANK, 4.5f);

    /** 深色 tooltip 表面：默认公式历史字面值 #303133。 */
    private static final Color TOOLTIP_DARK_BG = new Color(0x30, 0x31, 0x33);

    /** 深色 tooltip 文字：默认公式白色。 */
    private static final Color TOOLTIP_DARK_FG = Color.WHITE;

    // hover/press 表面派生缓存（perf 2026-09-29）：surface 入参是有限 token 集
    //（fillBlank/fillBase/派生底等），按 ARGB 值键 LRU 缓存 lighten/darken 结果，
    // 同面重复派生免分配；值与接口默认公式逐位一致（selfCheck equals 断言锚定）。
    /** 单方向表面派生缓存上限（hover 与 press 各一张表）。 */
    private static final int SURFACE_MEMO_MAX = 32;

    private static final LinkedHashMap<Integer, Color> HOVER_SURFACE_MEMO =
            new LinkedHashMap<Integer, Color>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, Color> eldest) {
                    return size() > SURFACE_MEMO_MAX;
                }
            };

    private static final LinkedHashMap<Integer, Color> PRESS_SURFACE_MEMO =
            new LinkedHashMap<Integer, Color>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, Color> eldest) {
                    return size() > SURFACE_MEMO_MAX;
                }
            };

    /**
     * 获取主题名称。
     *
     * @return 主题名称 "element-dark"
     */
    public String getName() {
        return "element-dark";
    }

    // 语义色
    public Color getPrimary() { return PRIMARY; }
    public Color getSuccess() { return SUCCESS; }
    public Color getWarning() { return WARNING; }
    public Color getDanger() { return DANGER; }
    public Color getInfo() { return INFO; }

    /**
     * 危险文字色：暗色语义下不深化——danger {@code #F56C6C} 对 fillBlank
     * {@code #141414} 已 6.36:1（≥4.5 达标），红字文本直接用 {@link #getDanger()}。
     */
    @Override
    public Color getDangerText() { return DANGER_TEXT; }

    /** 深色主题标记（组件状态派生公式据此分支）。 */
    public boolean isDark() { return true; }

    // 文字色
    public Color getTextPrimary() { return TEXT_PRIMARY; }
    public Color getTextRegular() { return TEXT_REGULAR; }
    public Color getTextSecondary() { return TEXT_SECONDARY; }
    public Color getTextPlaceholder() { return TEXT_PLACEHOLDER; }
    public Color getTextDisabled() { return TEXT_DISABLED; }

    // 边框色
    public Color getBorderBase() { return BORDER_BASE; }
    public Color getBorderLight() { return BORDER_LIGHT; }
    public Color getBorderLighter() { return BORDER_LIGHTER; }

    // 填充色
    public Color getFillBlank() { return FILL_BLANK; }
    public Color getFillBase() { return FILL_BASE; }
    public Color getFillLight() { return FILL_LIGHT; }

    /**
     * 浮层/卡片表面色：覆写提亮一级（#262727）。
     * <p>与 {@link #getFillLight()} 同源——Element Plus 暗色弹层标准色，
     * 使浮层（对话框/抽屉/气泡/下拉弹层/暗色卡片）与窗口底（#141414）分层可辨。
     */
    public Color getOverlaySurface() { return OVERLAY_SURFACE; }

    // 圆角
    public int getRadiusSmall() { return RADIUS_SMALL; }
    public int getRadiusBase() { return RADIUS_BASE; }
    public int getRadiusLarge() { return RADIUS_LARGE; }

    // 字体
    public Font getFontSmall() { return FONT_SMALL; }
    public Font getFontBase() { return FONT_BASE; }
    public Font getFontLarge() { return FONT_LARGE; }

    // 派生 token 覆写（static final 字段；值与接口默认公式逐位一致，ThemeManager.selfCheck 锚定）
    @Override
    public Color getPrimaryFillTint() { return PRIMARY_FILL_TINT; }
    @Override
    public Color getPrimaryBorderTint() { return PRIMARY_BORDER_TINT; }
    @Override
    public Color getPrimaryTextDeep() { return PRIMARY_TEXT_DEEP; }
    @Override
    public Color getTooltipDarkBg() { return TOOLTIP_DARK_BG; }
    @Override
    public Color getTooltipDarkFg() { return TOOLTIP_DARK_FG; }

    // hover/press 表面派生（值键 LRU 缓存，公式同接口默认：hover=lighten 20%、press=darken 90%）
    @Override
    public Color hoverSurface(Color surface) {
        int key = surface.getRGB();
        synchronized (HOVER_SURFACE_MEMO) {
            Color cached = HOVER_SURFACE_MEMO.get(key);
            if (cached != null) return cached;
            Color computed = ElementTheme.lighten(surface, 0.2f);
            HOVER_SURFACE_MEMO.put(key, computed);
            return computed;
        }
    }

    @Override
    public Color pressSurface(Color surface) {
        int key = surface.getRGB();
        synchronized (PRESS_SURFACE_MEMO) {
            Color cached = PRESS_SURFACE_MEMO.get(key);
            if (cached != null) return cached;
            Color computed = ElementTheme.darken(surface, 0.9f);
            PRESS_SURFACE_MEMO.put(key, computed);
            return computed;
        }
    }

    /**
     * 根据键名获取颜色值。
     * <p>
     * 支持的键名：primary、success、warning、danger、info、
     * textPrimary、textRegular、textSecondary、textPlaceholder、textDisabled、
     * borderBase、borderLight、borderLighter、fillBlank、fillBase、fillLight
     * </p>
     *
     * @param key 颜色键名
     * @return 对应的颜色值，未命中时返回 null
     */
    public Color getColor(String key) {
        if (key == null) return null;
        if ("primary".equals(key)) return PRIMARY;
        if ("success".equals(key)) return SUCCESS;
        if ("warning".equals(key)) return WARNING;
        if ("danger".equals(key)) return DANGER;
        if ("info".equals(key)) return INFO;
        if ("textPrimary".equals(key)) return TEXT_PRIMARY;
        if ("textRegular".equals(key)) return TEXT_REGULAR;
        if ("textSecondary".equals(key)) return TEXT_SECONDARY;
        if ("textPlaceholder".equals(key)) return TEXT_PLACEHOLDER;
        if ("textDisabled".equals(key)) return TEXT_DISABLED;
        if ("borderBase".equals(key)) return BORDER_BASE;
        if ("borderLight".equals(key)) return BORDER_LIGHT;
        if ("borderLighter".equals(key)) return BORDER_LIGHTER;
        if ("fillBlank".equals(key)) return FILL_BLANK;
        if ("fillBase".equals(key)) return FILL_BASE;
        if ("fillLight".equals(key)) return FILL_LIGHT;
        return null;
    }

    /**
     * 根据键名获取字体。
     * <p>
     * 支持的键名：small、base、large
     * </p>
     *
     * @param key 字体键名
     * @return 对应的字体，未命中时返回 null
     */
    public Font getFont(String key) {
        if (key == null) return null;
        if ("small".equals(key)) return FONT_SMALL;
        if ("base".equals(key)) return FONT_BASE;
        if ("large".equals(key)) return FONT_LARGE;
        return null;
    }

    // ==================== 自检 ====================

    /**
     * 自检方法，验证主题常量、派生公式契约和全状态对比度矩阵的正确性。
     * <p>
     * 使用方式：java -ea org.swelement.core.theme.ElementDarkTheme
     * </p>
     */
    static void selfCheck() {
        ElementDarkTheme theme = new ElementDarkTheme();

        // 主题名称与深色标记
        assert "element-dark".equals(theme.getName()) : "theme name should be element-dark";
        assert theme.isDark() : "dark theme should report isDark() == true";

        // 关键颜色 RGB 值
        assert theme.getPrimary().getRGB() == new Color(0x409EFF).getRGB() : "PRIMARY mismatch";
        assert theme.getSuccess().getRGB() == new Color(0x67C23A).getRGB() : "SUCCESS mismatch";
        assert theme.getWarning().getRGB() == new Color(0xE6A23C).getRGB() : "WARNING mismatch";
        assert theme.getDanger().getRGB() == new Color(0xF56C6C).getRGB() : "DANGER mismatch";
        // 危险文字色：暗色 danger 对 fillBlank 0x141414 已 6.36:1（≥4.5），红字文本别名 getDanger
        assert theme.getDangerText().getRGB() == theme.getDanger().getRGB()
                : "dark dangerText should alias getDanger (already AA on dark fillBlank)";
        assert theme.getInfo().getRGB() == new Color(0x909399).getRGB() : "INFO mismatch";

        assert theme.getTextPrimary().getRGB() == new Color(0xE5EAF3).getRGB() : "TEXT_PRIMARY mismatch";
        assert theme.getTextRegular().getRGB() == new Color(0xCFD3DC).getRGB() : "TEXT_REGULAR mismatch";
        assert theme.getTextSecondary().getRGB() == new Color(0xB0B4BC).getRGB() : "TEXT_SECONDARY mismatch";
        assert theme.getTextPlaceholder().getRGB() == new Color(0x8D9095).getRGB() : "TEXT_PLACEHOLDER mismatch";
        assert theme.getTextDisabled().getRGB() == new Color(0x8D9095).getRGB() : "TEXT_DISABLED mismatch";

        assert theme.getBorderBase().getRGB() == new Color(0x4C4D4F).getRGB() : "BORDER_BASE mismatch";
        assert theme.getBorderLight().getRGB() == new Color(0x414243).getRGB() : "BORDER_LIGHT mismatch";
        assert theme.getBorderLighter().getRGB() == new Color(0x363637).getRGB() : "BORDER_LIGHTER mismatch";

        assert theme.getFillBlank().getRGB() == new Color(0x141414).getRGB() : "FILL_BLANK mismatch";
        assert theme.getFillBase().getRGB() == new Color(0x303030).getRGB() : "FILL_BASE mismatch";
        assert theme.getFillLight().getRGB() == new Color(0x262727).getRGB() : "FILL_LIGHT mismatch";
        assert theme.getOverlaySurface().getRGB() == new Color(0x262727).getRGB() : "OVERLAY_SURFACE mismatch";

        // 圆角尺寸
        assert theme.getRadiusSmall() == 2 : "radiusSmall should be 2";
        assert theme.getRadiusBase() == 4 : "radiusBase should be 4";
        assert theme.getRadiusLarge() == 8 : "radiusLarge should be 8";

        // 字体
        assert theme.getFontSmall().getName().equals(ElementTheme.resolveCjkFamily()) : "fontSmall 族名应等于解析结果（YaHei 可用时即 YaHei）, got " + theme.getFontSmall().getName();
        assert theme.getFontSmall().getSize() == 14 : "fontSmall size should be 14";
        assert theme.getFontSmall().getStyle() == Font.PLAIN : "fontSmall style should be PLAIN";

        assert theme.getFontBase().getName().equals(ElementTheme.resolveCjkFamily()) : "fontBase 族名应等于解析结果, got " + theme.getFontBase().getName();
        assert theme.getFontBase().getSize() == 16 : "fontBase size should be 16";
        assert theme.getFontBase().getStyle() == Font.PLAIN : "fontBase style should be PLAIN";

        assert theme.getFontLarge().getName().equals(ElementTheme.resolveCjkFamily()) : "fontLarge 族名应等于解析结果, got " + theme.getFontLarge().getName();
        assert theme.getFontLarge().getSize() == 18 : "fontLarge size should be 18";
        assert theme.getFontLarge().getStyle() == Font.PLAIN : "fontLarge style should be PLAIN";

        // 扩展方法 — 命中
        assert theme.getColor("primary") != null : "getColor(primary) should hit";
        assert theme.getColor("primary").equals(theme.getPrimary()) : "getColor(primary) should equal getPrimary";
        assert theme.getColor("fillBlank").equals(theme.getFillBlank()) : "getColor(fillBlank) should equal getFillBlank";
        assert theme.getFont("base") != null : "getFont(base) should hit";
        assert theme.getFont("base").equals(theme.getFontBase()) : "getFont(base) should equal getFontBase";

        // 扩展方法 — 未命中返回 null
        assert theme.getColor("nonexistent") == null : "getColor(nonexistent) should return null";
        assert theme.getColor(null) == null : "getColor(null) should return null";
        assert theme.getFont("nonexistent") == null : "getFont(nonexistent) should return null";
        assert theme.getFont(null) == null : "getFont(null) should return null";

        // 派生公式契约：dark 主题 hover/press 公式沿用接口默认（hover=20% 提亮、
        // press=90% 压暗 —— Radiance dark 的 surfaceBright/Dim 叠加语义），仅加值键缓存
        Color probe = new Color(0x40, 0x9E, 0xFF);
        assert theme.hoverSurface(probe).equals(ElementTheme.lighten(probe, 0.2f)) : "hoverSurface 契约";
        assert theme.pressSurface(probe).equals(ElementTheme.darken(probe, 0.9f)) : "pressSurface 契约";
        // 体块感派生不得改变文字 token 的可用性：dark 表面的 hover/press 派生面
        // 与文字的对比度由下方全状态对比度矩阵覆盖（surfaces[4]/[5]）

        // ==================== 全状态对比度矩阵 ====================
        // 文字面集合：三个填充面 + 浮层/卡片表面（overlaySurface，与 fillLight 同源）
        // + fillBlank 的 hover/press 派生面（不覆写公式下的真实状态面）
        Color hoverBlank = theme.hoverSurface(theme.getFillBlank());
        Color pressBlank = theme.pressSurface(theme.getFillBlank());
        Color[] surfaces = {
                theme.getFillBlank(), theme.getFillBase(), theme.getFillLight(),
                theme.getOverlaySurface(), hoverBlank, pressBlank };

        // 强文字三级（textPrimary/textRegular/textSecondary）× 全部状态面 ≥ 4.5:1（WCAG AA）
        Color[] strongTexts = {
                theme.getTextPrimary(), theme.getTextRegular(), theme.getTextSecondary() };
        for (int t = 0; t < strongTexts.length; t++) {
            for (int s = 0; s < surfaces.length; s++) {
                ElementTheme.assertContrast(strongTexts[t], surfaces[s],
                        "dark strong text[" + t + "] on surface[" + s + "]");
            }
        }
        // 弱文字两级（placeholder/disabled）：与 ElementLightTheme 同口径豁免 4.5 断言，
        // 改按 WCAG 非文本阈值 3.0f 兜底（仍覆盖全部状态面）
        Color[] weakTexts = { theme.getTextPlaceholder(), theme.getTextDisabled() };
        for (int t = 0; t < weakTexts.length; t++) {
            for (int s = 0; s < surfaces.length; s++) {
                ElementTheme.assertContrast(weakTexts[t], surfaces[s],
                        "dark weak text[" + t + "] on surface[" + s + "]", 3.0f);
            }
        }
        // 深底白字：白色文字在 dark 各填充面上必须高度可读（深底组件文字路径）
        for (int s = 0; s < surfaces.length; s++) {
            ElementTheme.assertContrast(Color.WHITE, surfaces[s], "dark white on surface[" + s + "]");
        }
        // 实心按钮语义：白色文字在五个语义色上的对比度与浅色主题逐位一致（同一套语义色常量），
        // 沿用浅色主题既有口径（plain 模式已由 AstButton selfCheck 断言，实心面不在 4.5 断言范围）
        assert theme.getPrimary().equals(new ElementLightTheme().getPrimary()) : "语义色应与浅色主题一致";

        System.out.println("ElementDarkTheme self-check OK");
    }

    public static void main(String[] args) {
        selfCheck();
    }
}
