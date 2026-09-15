package org.swelement.core.theme;

import java.awt.Color;
import java.awt.Font;

import org.swelement.core.ElementTheme;

/**
 * macOS 风格深色主题实现。
 * <p>
 * 采用 macOS 深色（Dark Mode）系统色板：语义色用 dark 变体
 * （systemBlue #0A84FF 等），文字为带 alpha 的半透明白（label 分层），
 * 面板 #282828、窗口底 #1E1E1E，字体/圆角与 {@link ElementMacTheme} 一致。
 * 可通过 {@code ThemeManager.setCurrent("element-mac-dark")} 切换。
 * </p>
 *
 * <h3>设计规范（macOS Dark 系统色）</h3>
 * <ul>
 *   <li>语义色：primary #0A84FF / success #30D158 / warning #FF9F0A /
 *       danger #FF453A / info #98989D</li>
 *   <li>文字：白色按 85%/65%/55%/35%/30% alpha 分层（label 层级）</li>
 *   <li>边框：白色按 12%/9%/6% alpha 分层</li>
 *   <li>填充：面板 #282828、窗口底 #1E1E1E、浅填充 #353537</li>
 * </ul>
 *
 * <h3>状态派生</h3>
 * <p>
 * {@code hoverSurface}/{@code pressSurface} <b>不覆写</b>：默认公式（hover 向亮 20%、
 * press 向暗 10%）在 dark 表面上即 Radiance dark 的 surfaceBright/Dim 叠加语义，
 * 且全状态对比度矩阵断言通过。
 * </p>
 *
 * @see ThemeManager
 * @see ElementMacTheme
 * @see ElementDarkTheme
 */
public class ElementMacDarkTheme implements Theme {
    // ==================== 常量定义 ====================

    // 语义色常量（macOS Dark 系统色）
    /** 主色 #0A84FF（systemBlue dark） */
    private static final Color PRIMARY = new Color(0x0A84FF);

    /** 成功色 #30D158（systemGreen dark） */
    private static final Color SUCCESS = new Color(0x30D158);

    /** 警告色 #FF9F0A（systemOrange dark） */
    private static final Color WARNING = new Color(0xFF9F0A);

    /** 危险色 #FF453A（systemRed dark） */
    private static final Color DANGER = new Color(0xFF453A);

    /** 信息色 #98989D（systemGray dark） */
    private static final Color INFO = new Color(0x98989D);

    // 文字色常量（label 分层：白按 alpha）
    /** 主文字色 label 85% */
    private static final Color TEXT_PRIMARY = new Color(255, 255, 255, 217);

    /** 常规文字色 label 65% */
    private static final Color TEXT_REGULAR = new Color(255, 255, 255, 166);

    /** 次要文字色 label 55% */
    private static final Color TEXT_SECONDARY = new Color(255, 255, 255, 140);

    /** 占位文字色 label 35% */
    private static final Color TEXT_PLACEHOLDER = new Color(255, 255, 255, 90);

    /** 禁用文字色 label 30% */
    private static final Color TEXT_DISABLED = new Color(255, 255, 255, 77);

    // 边框色常量（separator 分层：白按 alpha）
    /** 基础边框色 separator 12% */
    private static final Color BORDER_BASE = new Color(255, 255, 255, 31);

    /** 浅色边框色 separator 9% */
    private static final Color BORDER_LIGHT = new Color(255, 255, 255, 23);

    /** 更浅边框色 separator 6% */
    private static final Color BORDER_LIGHTER = new Color(255, 255, 255, 15);

    // 填充色常量
    /** 空白填充色（面板）#282828 */
    private static final Color FILL_BLANK = new Color(0x282828);

    /** 基础填充色（窗口底）#1E1E1E */
    private static final Color FILL_BASE = new Color(0x1E1E1E);

    /** 浅色填充色 #353537 */
    private static final Color FILL_LIGHT = new Color(0x353537);

    // 圆角常量（与 mac 浅色主题一致）
    /** 小圆角 6px */
    private static final int RADIUS_SMALL = 6;

    /** 基础圆角 6px */
    private static final int RADIUS_BASE = 6;

    /** 大圆角 12px */
    private static final int RADIUS_LARGE = 12;

    // 字体常量（与 mac 浅色主题一致：13/14/17）
    /** 小号字体 13px */
    private static final Font FONT_SMALL = new Font("Microsoft YaHei", Font.PLAIN, 13);

    /** 基础字体 14px */
    private static final Font FONT_BASE = new Font("Microsoft YaHei", Font.PLAIN, 14);

    /** 大号字体 17px 加粗 */
    private static final Font FONT_LARGE = new Font("Microsoft YaHei", Font.BOLD, 17);

    /**
     * 获取主题名称。
     *
     * @return 主题名称 "element-mac-dark"
     */
    public String getName() {
        return "element-mac-dark";
    }

    // 语义色
    public Color getPrimary() { return PRIMARY; }
    public Color getSuccess() { return SUCCESS; }
    public Color getWarning() { return WARNING; }
    public Color getDanger() { return DANGER; }
    public Color getInfo() { return INFO; }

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

    // 圆角
    public int getRadiusSmall() { return RADIUS_SMALL; }
    public int getRadiusBase() { return RADIUS_BASE; }
    public int getRadiusLarge() { return RADIUS_LARGE; }

    // 字体
    public Font getFontSmall() { return FONT_SMALL; }
    public Font getFontBase() { return FONT_BASE; }
    public Font getFontLarge() { return FONT_LARGE; }

    /** mac 风格标记（组件据此微调绘制：交通灯、细线关闭、密度）。 */
    public boolean isMacStyle() { return true; }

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

    /**
     * 根据键名获取尺寸值。
     * <p>
     * 支持的键名：radiusSmall、radiusBase、radiusLarge
     * </p>
     *
     * @param key 尺寸键名
     * @return 对应的尺寸值，未命中时返回 -1
     */
    public int getSize(String key) {
        if (key == null) return -1;
        if ("radiusSmall".equals(key)) return RADIUS_SMALL;
        if ("radiusBase".equals(key)) return RADIUS_BASE;
        if ("radiusLarge".equals(key)) return RADIUS_LARGE;
        return -1;
    }

    // ==================== 自检 ====================

    /**
     * 自检方法，验证主题常量、派生公式契约和全状态对比度矩阵的正确性。
     * <p>
     * 使用方式：java -ea org.swelement.core.theme.ElementMacDarkTheme
     * </p>
     */
    static void selfCheck() {
        ElementMacDarkTheme theme = new ElementMacDarkTheme();

        // 主题名称与风格标记
        assert "element-mac-dark".equals(theme.getName()) : "theme name should be element-mac-dark";
        assert theme.isDark() : "dark theme should report isDark() == true";
        assert theme.isMacStyle() : "mac theme should report isMacStyle() == true";

        // 关键颜色 RGB 值
        assert theme.getPrimary().getRGB() == new Color(0x0A84FF).getRGB() : "PRIMARY mismatch";
        assert theme.getSuccess().getRGB() == new Color(0x30D158).getRGB() : "SUCCESS mismatch";
        assert theme.getWarning().getRGB() == new Color(0xFF9F0A).getRGB() : "WARNING mismatch";
        assert theme.getDanger().getRGB() == new Color(0xFF453A).getRGB() : "DANGER mismatch";
        assert theme.getInfo().getRGB() == new Color(0x98989D).getRGB() : "INFO mismatch";

        assert theme.getTextPrimary().getRGB() == new Color(255, 255, 255, 217).getRGB() : "TEXT_PRIMARY mismatch";
        assert theme.getTextRegular().getRGB() == new Color(255, 255, 255, 166).getRGB() : "TEXT_REGULAR mismatch";
        assert theme.getTextSecondary().getRGB() == new Color(255, 255, 255, 140).getRGB() : "TEXT_SECONDARY mismatch";
        assert theme.getTextPlaceholder().getRGB() == new Color(255, 255, 255, 90).getRGB() : "TEXT_PLACEHOLDER mismatch";
        assert theme.getTextDisabled().getRGB() == new Color(255, 255, 255, 77).getRGB() : "TEXT_DISABLED mismatch";

        assert theme.getBorderBase().getRGB() == new Color(255, 255, 255, 31).getRGB() : "BORDER_BASE mismatch";
        assert theme.getBorderLight().getRGB() == new Color(255, 255, 255, 23).getRGB() : "BORDER_LIGHT mismatch";
        assert theme.getBorderLighter().getRGB() == new Color(255, 255, 255, 15).getRGB() : "BORDER_LIGHTER mismatch";

        assert theme.getFillBlank().getRGB() == new Color(0x282828).getRGB() : "FILL_BLANK mismatch";
        assert theme.getFillBase().getRGB() == new Color(0x1E1E1E).getRGB() : "FILL_BASE mismatch";
        assert theme.getFillLight().getRGB() == new Color(0x353537).getRGB() : "FILL_LIGHT mismatch";

        // 圆角尺寸
        assert theme.getRadiusSmall() == 6 : "radiusSmall should be 6";
        assert theme.getRadiusBase() == 6 : "radiusBase should be 6";
        assert theme.getRadiusLarge() == 12 : "radiusLarge should be 12";

        // 字体
        assert "Microsoft YaHei".equals(theme.getFontSmall().getName()) : "fontSmall name mismatch";
        assert theme.getFontSmall().getSize() == 13 : "fontSmall size should be 13";
        assert theme.getFontSmall().getStyle() == Font.PLAIN : "fontSmall style should be PLAIN";

        assert "Microsoft YaHei".equals(theme.getFontBase().getName()) : "fontBase name mismatch";
        assert theme.getFontBase().getSize() == 14 : "fontBase size should be 14";
        assert theme.getFontBase().getStyle() == Font.PLAIN : "fontBase style should be PLAIN";

        assert "Microsoft YaHei".equals(theme.getFontLarge().getName()) : "fontLarge name mismatch";
        assert theme.getFontLarge().getSize() == 17 : "fontLarge size should be 17";
        assert theme.getFontLarge().getStyle() == Font.BOLD : "fontLarge style should be BOLD";

        // 扩展方法 — 命中
        assert theme.getColor("primary") != null : "getColor(primary) should hit";
        assert theme.getColor("primary").equals(theme.getPrimary()) : "getColor(primary) should equal getPrimary";
        assert theme.getColor("fillBlank").equals(theme.getFillBlank()) : "getColor(fillBlank) should equal getFillBlank";
        assert theme.getFont("base") != null : "getFont(base) should hit";
        assert theme.getFont("base").equals(theme.getFontBase()) : "getFont(base) should equal getFontBase";
        assert theme.getSize("radiusBase") == 6 : "getSize(radiusBase) should be 6";

        // 扩展方法 — 未命中返回 null / -1
        assert theme.getColor("nonexistent") == null : "getColor(nonexistent) should return null";
        assert theme.getColor(null) == null : "getColor(null) should return null";
        assert theme.getFont("nonexistent") == null : "getFont(nonexistent) should return null";
        assert theme.getFont(null) == null : "getFont(null) should return null";
        assert theme.getSize("nonexistent") == -1 : "getSize(nonexistent) should return -1";
        assert theme.getSize(null) == -1 : "getSize(null) should return -1";

        // 派生公式契约：mac dark 主题不覆写 hover/press，沿用默认公式
        // （hover=20% 提亮、press=90% 压暗 —— Radiance dark 的 surfaceBright/Dim 叠加语义）
        Color probe = new Color(0x0A, 0x84, 0xFF);
        assert theme.hoverSurface(probe).equals(ElementTheme.lighten(probe, 0.2f)) : "hoverSurface 契约";
        assert theme.pressSurface(probe).equals(ElementTheme.darken(probe, 0.9f)) : "pressSurface 契约";
        // 体块感派生不得改变文字 token 的可用性：dark 表面的 hover/press 派生面
        // 与文字的对比度由下方全状态对比度矩阵覆盖（surfaces[3]/[4]）

        // ==================== 全状态对比度矩阵 ====================
        // 文字面集合：三个填充面 + fillBlank 的 hover/press 派生面（不覆写公式下的真实状态面）
        Color hoverBlank = theme.hoverSurface(theme.getFillBlank());
        Color pressBlank = theme.pressSurface(theme.getFillBlank());
        Color[] surfaces = {
                theme.getFillBlank(), theme.getFillBase(), theme.getFillLight(),
                hoverBlank, pressBlank };

        // 强文字三级（textPrimary/textRegular/textSecondary）× 全部状态面 ≥ 4.5:1（WCAG AA）
        Color[] strongTexts = {
                theme.getTextPrimary(), theme.getTextRegular(), theme.getTextSecondary() };
        for (int t = 0; t < strongTexts.length; t++) {
            for (int s = 0; s < surfaces.length; s++) {
                ElementTheme.assertContrast(strongTexts[t], surfaces[s],
                        "mac dark strong text[" + t + "] on surface[" + s + "]");
            }
        }
        // 弱文字两级（placeholder/disabled）：与 ElementLightTheme 同口径豁免 4.5 断言，
        // 改按 WCAG 非文本阈值 3.0f 兜底（仍覆盖全部状态面）
        Color[] weakTexts = { theme.getTextPlaceholder(), theme.getTextDisabled() };
        for (int t = 0; t < weakTexts.length; t++) {
            for (int s = 0; s < surfaces.length; s++) {
                ElementTheme.assertContrast(weakTexts[t], surfaces[s],
                        "mac dark weak text[" + t + "] on surface[" + s + "]", 3.0f);
            }
        }
        // 深底白字：白色文字在 mac dark 各填充面上必须高度可读（深底组件文字路径）
        for (int s = 0; s < surfaces.length; s++) {
            ElementTheme.assertContrast(Color.WHITE, surfaces[s], "mac dark white on surface[" + s + "]");
        }

        System.out.println("ElementMacDarkTheme self-check OK");
    }

    public static void main(String[] args) {
        selfCheck();
    }
}
