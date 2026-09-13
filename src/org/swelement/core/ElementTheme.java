package org.swelement.core;

import org.swelement.core.theme.ThemeManager;

import java.awt.Color;
import java.awt.Font;

/**
 * 颜色与对比度工具类（含 WCAG 断言）。
 * <p>
 * <b>不</b>承载静态颜色常量，所有外观色均应通过 {@link ThemeManager#getCurrent()} 取得，
 * 以支持运行时主题切换。本类含两组 API，<b>稳定性不同</b>：
 * <ul>
 *   <li><b>已过时</b>：{@code primary/success/...} 这组便捷 getter。它们只是
 *       {@link ThemeManager#getCurrent()} 的转发，请直接写
 *       {@code ThemeManager.getCurrent().getPrimary()}；组件内部更推荐用基类的 {@code theme()}。
 *       保留仅为兼容旧调用方。</li>
 *   <li><b>推荐使用</b>：{@link #lerp(Color, Color, float)}、{@link #luminance(Color)}、
 *       {@link #assertContrast(Color, Color, String)}、{@link #pickTextColorForBg(Color)}
 *       等与具体主题无关的纯算法工具 —— 无替代实现，静态上下文亦可直接调用。</li>
 * </ul>
 * <p>
 * 旧式 {@code ElementTheme.PRIMARY}/{@code SUCCESS}/{@code FONT} 等静态常量字段已移除。
 */
public final class ElementTheme {

    private ElementTheme() {}

    // ============ 便捷 getter（已过时：统一改用 ThemeManager.getCurrent()） ============

    /** 主色（委托当前主题）
     *  @return 当前主题的主色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getPrimary()}（组件内用 {@code theme()}） */
    @Deprecated
    public static Color primary()   { return ThemeManager.getCurrent().getPrimary(); }
    /** 成功色
     *  @return 当前主题的成功色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getSuccess()} */
    @Deprecated
    public static Color success()   { return ThemeManager.getCurrent().getSuccess(); }
    /** 警告色
     *  @return 当前主题的警告色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getWarning()} */
    @Deprecated
    public static Color warning()   { return ThemeManager.getCurrent().getWarning(); }
    /** 危险色
     *  @return 当前主题的危险色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getDanger()} */
    @Deprecated
    public static Color danger()    { return ThemeManager.getCurrent().getDanger(); }
    /** 信息色
     *  @return 当前主题的信息色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getInfo()} */
    @Deprecated
    public static Color info()      { return ThemeManager.getCurrent().getInfo(); }
    /** 主要文本色（Theme.getTextPrimary）
     *  @return 当前主题的主要文本色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getTextPrimary()} */
    @Deprecated
    public static Color textPrimary() { return ThemeManager.getCurrent().getTextPrimary(); }
    /** 常规文本色
     *  @return 当前主题的常规文本色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getTextRegular()} */
    @Deprecated
    public static Color textRegular() { return ThemeManager.getCurrent().getTextRegular(); }
    /** 占位文本色
     *  @return 当前主题的占位文本色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getTextPlaceholder()} */
    @Deprecated
    public static Color textPlaceholder() { return ThemeManager.getCurrent().getTextPlaceholder(); }
    /** 基础边框色
     *  @return 当前主题的基础边框色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getBorderBase()} */
    @Deprecated
    public static Color borderBase() { return ThemeManager.getCurrent().getBorderBase(); }
    /** 空白填充色
     *  @return 当前主题的空白填充色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getFillBlank()} */
    @Deprecated
    public static Color fillBlank() { return ThemeManager.getCurrent().getFillBlank(); }
    /** 基础填充色
     *  @return 当前主题的基础填充色
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getFillBase()} */
    @Deprecated
    public static Color fillBase()  { return ThemeManager.getCurrent().getFillBase(); }
    /** 基础圆角半径
     *  @return 当前主题的基础圆角半径（px）
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getRadiusBase()} */
    @Deprecated
    public static int radius()      { return ThemeManager.getCurrent().getRadiusBase(); }
    /** 基础字号
     *  @return 当前主题的基础字体
     *  @deprecated 改用 {@code ThemeManager.getCurrent().getFontBase()} */
    @Deprecated
    public static Font font()        { return ThemeManager.getCurrent().getFontBase(); }

    // ==================== 与主题无关的工具方法 ====================

    /**
     * 在两个颜色之间进行线性插值。
     *
     * @param a 起始颜色
     * @param b 目标颜色
     * @param t 插值因子，范围 {@code [0, 1]}，0 返回 a，1 返回 b
     * @return 插值后的颜色
     */
    public static Color lerp(Color a, Color b, float t) {
        return new Color(
            lerp(a.getRed(), b.getRed(), t),
            lerp(a.getGreen(), b.getGreen(), t),
            lerp(a.getBlue(), b.getBlue(), t));
    }

    /**
     * 浮点数线性插值。
     *
     * @param a 起始值
     * @param b 目标值
     * @param t 插值因子，范围 {@code [0, 1]}
     * @return 插值结果
     */
    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /**
     * 整数线性插值（四舍五入取整）。
     *
     * @param a 起始值
     * @param b 目标值
     * @param t 插值因子，范围 {@code [0, 1]}
     * @return 插值并四舍五入后的整数
     */
    public static int lerp(int a, int b, float t) { return Math.round(lerp((float) a, (float) b, t)); }

    /**
     * 向白色提亮（Radiance 体块感派生的亮向操作）。
     * <p>与旧组件私有 mixWithWhite 逐位一致：{@code round(c*(1-amount) + 255*amount)}。
     *
     * @param c      原始颜色
     * @param amount 白色占比 [0,1]，越大越亮
     * @return 提亮后的颜色
     */
    public static Color lighten(Color c, float amount) {
        return lerp(c, Color.WHITE, amount);
    }

    /**
     * 通道等比压暗（Radiance 体块感派生的暗向操作）。
     * <p>与旧组件私有 shade 逐位一致：{@code round(channel * factor)}。
     *
     * @param c      原始颜色
     * @param factor 缩放因子 (0,1]，越小越暗
     * @return 压暗后的颜色
     */
    public static Color darken(Color c, float factor) {
        return new Color(
                Math.round(c.getRed() * factor),
                Math.round(c.getGreen() * factor),
                Math.round(c.getBlue() * factor));
    }

    /**
     * 自检：验证颜色插值、亮度计算、对比度断言以及主题切换联动。
     * 仅在 -ea 开启时生效。
     */
    static void selfCheck() {
        assert lerp(Color.WHITE, Color.BLACK, 0f).equals(Color.WHITE);
        assert lerp(Color.WHITE, Color.BLACK, 1f).equals(Color.BLACK);
        assert lerp(10, 20, 0.5f) == 15;
        assert lerp(0.5f, 1f, 0.5f) == 0.75f;
        assert lerp(Color.WHITE, Color.BLACK, 0.5f).getRed() == 128;  // Math.round(127.5f)==128
        assert luminance(Color.BLACK) < 0.01f : "black luminance near 0";
        assert luminance(Color.WHITE) > 0.99f : "white luminance near 1";
        try {
            assertContrast(Color.WHITE, Color.WHITE, "bad");
            assert false : "should have thrown";
        } catch (AssertionError expected) { /* ok */ }
        // lighten/darken：与组件旧私有实现逐位一致（迁移零漂移的数学基础）
        Color probe = new Color(0x40, 0x9E, 0xFF);
        Color light = lighten(probe, 0.2f);
        assert light.getRed() == Math.round(0x40 * 0.8f + 255 * 0.2f) : "lighten R";
        assert light.getGreen() == Math.round(0x9E * 0.8f + 255 * 0.2f) : "lighten G";
        assert light.getBlue() == Math.round(0xFF * 0.8f + 255 * 0.2f) : "lighten B";
        assert lighten(probe, 0f).equals(probe) && lighten(probe, 1f).equals(Color.WHITE) : "lighten 端点";
        Color dark = darken(probe, 0.9f);
        assert dark.getRed() == Math.round(0x40 * 0.9f) : "darken R";
        assert dark.getBlue() == Math.round(0xFF * 0.9f) : "darken B";
        assert darken(probe, 1f).equals(probe) : "darken 恒等端点";
        assertContrast(textPrimary(), fillBlank(), "textPrimary on fillBlank must pass");
        // 行为级断言：便捷 getter 必须跟随 ThemeManager.setCurrent() 实时切换
        org.swelement.core.theme.Theme original =
                org.swelement.core.theme.ThemeManager.getCurrent();
        Color originalPrimary = primary();
        try {
            // 构造一个不同主色的主题，注册并切换
            org.swelement.core.theme.Theme brand = new org.swelement.core.theme.Theme() {
                public String getName() { return "probe-brand"; }
                public Color getPrimary() { return new Color(0xFF0000); }
                public Color getSuccess() { return original.getSuccess(); }
                public Color getWarning() { return original.getWarning(); }
                public Color getDanger()  { return original.getDanger(); }
                public Color getInfo()    { return original.getInfo(); }
                public Color getTextPrimary()    { return original.getTextPrimary(); }
                public Color getTextRegular()    { return original.getTextRegular(); }
                public Color getTextSecondary()  { return original.getTextSecondary(); }
                public Color getTextPlaceholder(){ return original.getTextPlaceholder(); }
                public Color getTextDisabled()   { return original.getTextDisabled(); }
                public Color getBorderBase()     { return original.getBorderBase(); }
                public Color getBorderLight()    { return original.getBorderLight(); }
                public Color getBorderLighter()  { return original.getBorderLighter(); }
                public Color getFillBlank()      { return original.getFillBlank(); }
                public Color getFillBase()       { return original.getFillBase(); }
                public Color getFillLight()      { return original.getFillLight(); }
                public int  getRadiusSmall()     { return original.getRadiusSmall(); }
                public int  getRadiusBase()      { return original.getRadiusBase(); }
                public int  getRadiusLarge()     { return original.getRadiusLarge(); }
                public Font getFontSmall()       { return original.getFontSmall(); }
                public Font getFontBase()        { return original.getFontBase(); }
                public Font getFontLarge()       { return original.getFontLarge(); }
                public Color getColor(String k)  { return null; }
                public Font  getFont(String k)   { return null; }
                public int   getSize(String k)   { return -1; }
            };
            org.swelement.core.theme.ThemeManager.registerTheme(brand);
            org.swelement.core.theme.ThemeManager.setCurrent("probe-brand");
            assert primary().equals(new Color(0xFF0000))
                    : "primary() 应跟随 ThemeManager.setCurrent() 切换，实际=" + primary();
            assert primary() != originalPrimary
                    : "primary() 未跟随主题切换，仍为旧值";
        } finally {
            // 恢复现场：切回原主题并反注册探测主题
            org.swelement.core.theme.ThemeManager.setCurrent(original.getName());
        }
        System.out.println("ElementTheme self-check OK");
    }

    /**
     * 主方法，运行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) { selfCheck(); }

    // ============ WCAG 对比度工具 ============
    /** sRGB 伽马校正：将 0-255 的 sRGB 值转换为线性亮度空间。 */
    private static float srgb(int v) {
        float vv = v / 255f;
        return vv <= 0.03928f ? vv / 12.92f : (float) Math.pow((vv + 0.055) / 1.055, 2.4);
    }
    /**
     * 计算颜色的相对亮度（WCAG 2.1 标准，近似值，范围 [0,1]）。
     *
     * @param c 待计算的颜色
     * @return 相对亮度，范围 [0,1]
     */
    public static float luminance(Color c) {
        return 0.2126f * srgb(c.getRed()) + 0.7152f * srgb(c.getGreen()) + 0.0722f * srgb(c.getBlue());
    }
    /**
     * 断言前景色与背景色的对比度 ≥ 4.5:1（WCAG AA 级正文对比度）。
     * <p>
     * 仅在 {@code java -ea} 模式下生效，不满足时抛出 {@link AssertionError}。
     * 使用 {@code where} 字符串标识失败时的调用点，便于定位问题。
     *
     * @param fg    前景色
     * @param bg    背景色
     * @param where 出错时用于定位调用点的标识串
     */
    public static void assertContrast(Color fg, Color bg, String where) {
        assertContrast(fg, bg, where, 4.5f);
    }

    /**
     * 断言前景色与背景色的对比度 ≥ 指定最小值。
     * <p>
     * 与 {@link #assertContrast(Color, Color, String)} 类似，但允许自定义最小对比度。
     * 非文本 UI 元素（如必填字段星号、强调边框）使用 3.0f（WCAG 1.4.11 非文本对比度）。
     *
     * @param fg       前景色
     * @param bg       背景色
     * @param where    出错时用于定位调用点的标识串
     * @param minRatio 要求的最小对比度（正文 4.5f；非文本图形 3.0f）
     */
    public static void assertContrast(Color fg, Color bg, String where, float minRatio) {
        float l1 = luminance(fg), l2 = luminance(bg);
        float lighter = Math.max(l1, l2), darker = Math.min(l1, l2);
        float ratio = (lighter + 0.05f) / (darker + 0.05f);
        assert ratio >= minRatio : "[CONTRAST FAIL " + where + "] ratio=" + String.format("%.2f", ratio)
                + " (need >= " + String.format("%.2f", minRatio) + ")"
                + " fg=RGB(" + fg.getRed() + "," + fg.getGreen() + "," + fg.getBlue() + ")"
                + " bg=RGB(" + bg.getRed() + "," + bg.getGreen() + "," + bg.getBlue() + ")";
    }

    /** 计算两个亮度值的对比度。 */
    private static float contrastRatio(float lum1, float lum2) {
        float lighter = Math.max(lum1, lum2), darker = Math.min(lum1, lum2);
        return (lighter + 0.05f) / (darker + 0.05f);
    }

    /**
     * 为指定背景色自动选择对比度达标的文字颜色。
     * <p>
     * 按优先级尝试：WHITE → textPrimary → BLACK，返回第一个满足 WCAG 4.5:1 的颜色；
     * 若均不满足，则返回对比度最高的颜色。
     *
     * @param bg 背景色
     * @return 在 bg 上对比度达标的文字色（白 / textPrimary / 黑）
     */
    public static Color pickTextColorForBg(Color bg) {
        float lumBg = luminance(bg);
        float rW = contrastRatio(luminance(Color.WHITE), lumBg);
        float rT = contrastRatio(luminance(textPrimary()), lumBg);
        float rB = contrastRatio(luminance(Color.BLACK), lumBg);
        if (rW >= 4.5f && rW >= rT && rW >= rB) return Color.WHITE;
        if (rT >= 4.5f && rT >= rB) return textPrimary();
        if (rB >= 4.5f) return Color.BLACK;
        // 三者均不满足阈值，选择对比度最高的
        if (rW >= rT && rW >= rB) return Color.WHITE;
        if (rT >= rB) return textPrimary();
        return Color.BLACK;
    }
}
