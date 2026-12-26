package org.swelement.core;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

import java.awt.Color;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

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
     *       {@link #assertContrast(Color, Color, String)}、{@link #pickTextColorForBg(Color)}、
     *       {@link #composite(Color, Color)}、{@link #ensureContrast(Color, Color, float)}、
     *       {@link #ensureContrastMemo(Color, Color, float)}（paint 期/高频调用点优先）、
     *       {@link #fadeUntilContrast(Color, Color, float)}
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

    // ==================== 语义类型色 token（芯片族共用） ====================
    // 标签（AstTag）/头像（AstAvatar、AstAvatarGroup）等「类型色芯片族」的统一取色口：
    // 组件不再持有色值字面量——淡底/淡描边由类型色按 Element light-9 / light-8 比例派生，
    // 浅底深墨落下面的 token 表（手调值，light 系主题逐位不变）。

    /** 类型槽位数（0 primary / 1 success / 2 warning / 3 danger / 4 info）。 */
    public static final int TYPE_SLOTS = 5;

    /** 浅底深墨 token 表：各值对自身淡底 ≥ 4.5:1（selfCheck 断言），亦即 light 系历史字面值。 */
    private static final Color[] TYPE_TEXT_DEEP = {
            new Color(0x1D6FB5), new Color(0x2D6B18), new Color(0x955D12),
            new Color(0xB83232), new Color(0x606266)
    };

    /** 图表扩展序列色回退（槽 5..7：紫 / 青 / 橙；主题 chartSeriesN 未定义时使用）。 */
    private static final Color[] CHART_SERIES_EXTRA = {
            new Color(0x8E44AD), new Color(0x16A085), new Color(0xD35400)
    };

    /**
     * 芯片族色环补充槽（头像组第 6 档，紫）：身份色——成员色环不随主题改色，
     * 故此处是固定值而非主题派生；light 系历史字面值 #8E71D1，逐位不变。
     */
    private static final Color CHIP_RING_ACCENT = new Color(0x8E71D1);

    /**
     * 语义类型色（0 primary / 1 success / 2 warning / 3 danger / 4 info；越界按 primary）。
     *
     * @param type 类型槽位
     * @return 当前主题的类型色
     */
    public static Color typeColor(int type) {
        Theme t = ThemeManager.getCurrent();
        switch (type) {
            case 1: return t.getSuccess();
            case 2: return t.getWarning();
            case 3: return t.getDanger();
            case 4: return t.getInfo();
            default: return t.getPrimary();
        }
    }

    /**
     * 类型淡底（Element light-9：白 90% + 类型色 10%）。
     *
     * @param type 类型槽位
     * @return 淡底填充色
     */
    public static Color typeFill(int type) {
        return lerp(typeColor(type), Color.WHITE, 0.9f);
    }

    /**
     * 类型淡描边（Element light-8：白 80% + 类型色 20%）。
     *
     * @param type 类型槽位
     * @return 淡描边色
     */
    public static Color typeBorder(int type) {
        return lerp(typeColor(type), Color.WHITE, 0.8f);
    }

    /**
     * 浅底深墨（token 表，再按当前主题淡底做 ≥4.5:1 兜底——element 系主题逐位不变，
     * 换色主题下自动压深）。
     *
     * @param type 类型槽位
     * @return 淡底上的文字墨
     */
    public static Color typeTextDeep(int type) {
        int i = (type >= 0 && type < TYPE_SLOTS) ? type : 0;
        return ensureContrast(TYPE_TEXT_DEEP[i], typeFill(i), 4.5f);
    }

    /**
     * 图表扩展序列色回退（索引 0..2 对应序列槽 5..7；越界钳制到首/末位）。
     *
     * @param index 扩展槽索引（0..2）
     * @return 回退序列色
     */
    public static Color chartSeriesFallback(int index) {
        int i = Math.max(0, Math.min(CHART_SERIES_EXTRA.length - 1, index));
        return CHART_SERIES_EXTRA[i];
    }

    /**
     * 芯片族色环补充槽（头像组第 6 档，紫 #8E71D1）。身份色，与主题无关。
     *
     * @return 色环补充色
     */
    public static Color chipRingAccent() {
        return CHIP_RING_ACCENT;
    }

    // ==================== 与主题无关的工具方法 ====================

    /** 中文字体族偏好序列（跨平台回退栈，审核 §三.2）：Windows 微软雅黑 → macOS 苹方 →
     *  Linux Noto/思源 → 老系统黑体 → 逻辑字体 Dialog（保底可用）。 */
    private static final String[] FONT_FAMILY_STACK = {
            "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "Source Han Sans SC", "SimHei"
    };
    private static String resolvedFamily;

    /**
     * 解析首个可用的中文字体族（缓存）。
     * <p>修复缺陷：主题字体曾硬编码 "Microsoft YaHei" 单名——非 Windows 机器无该字体时
     * Java 静默回退 Dialog 逻辑字体，中文渲染质量不可控。YaHei 可用的机器上解析结果
     * 仍为 YaHei，渲染逐位不变。
     * <p>可用性判定用构造探针而非 getAvailableFontFamilyNames：后者随 locale 返回
     * 本地化族名（zh-CN 下是「微软雅黑」而非 "Microsoft YaHei"，2026-09-28 实证），
     * 对照会整表落空；Font 构造对未知名统一落 Dialog，可作可靠的未命中信号，
     * 另以 canDisplay('中') 兜底确保命中族具备 CJK 字形。
     *
     * @return 解析出的字体族名；headless 或均不可用时返回 "Dialog"
     */
    public static String resolveCjkFamily() {
        if (resolvedFamily != null) return resolvedFamily;
        try {
            for (String f : FONT_FAMILY_STACK) {
                Font probe = new Font(f, Font.PLAIN, 16);
                if (!"Dialog".equals(probe.getFamily()) && probe.canDisplay('中')) {
                    resolvedFamily = f;
                    return f;
                }
            }
        } catch (Throwable ignore) { /* headless 等极端环境走保底 */ }
        resolvedFamily = "Dialog";
        return resolvedFamily;
    }

    /** 按解析出的中文字体族创建字体（两内置主题的字体常量统一入口）。 */
    public static Font familyFont(int style, int size) {
        return new Font(resolveCjkFamily(), style, size);
    }

    /**
     * 在两个颜色之间进行线性插值（RGBA 四通道，批 C 修复）。
     * <p>alpha 通道同步插值（对齐 framework/AstAbstractComponent.lerp 的口径——
     * 旧实现丢 alpha，两枚带 alpha 的颜色插值结果会瞬间变为不透明）；插值因子
     * 钳制到 {@code [0, 1]}，越界输入不再外推出通道域外的非法颜色。</p>
     *
     * @param a 起始颜色
     * @param b 目标颜色
     * @param t 插值因子，钳制到 {@code [0, 1]}，0 返回 a，1 返回 b
     * @return 插值后的颜色（含插值后的 alpha）
     */
    public static Color lerp(Color a, Color b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return new Color(
            lerp(a.getRed(), b.getRed(), t),
            lerp(a.getGreen(), b.getGreen(), t),
            lerp(a.getBlue(), b.getBlue(), t),
            lerp(a.getAlpha(), b.getAlpha(), t));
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

        // ---- composite：alpha 合成（token 带 alpha 时，亮度计算前必须先合成）----
        Color halfWhite = new Color(255, 255, 255, 166);
        assert composite(halfWhite, new Color(0x141414)).equals(new Color(0xADADAD))
                : "composite 半透明合成, got " + composite(halfWhite, new Color(0x141414));
        assert composite(Color.BLACK, Color.WHITE).equals(Color.BLACK) : "composite 不透明叠加应恒等";

        // ---- ensureContrast：把色推进到 AA 下限（远离 reference 方向自动分支）----
        Color epBlue = new Color(0x409EFF);
        Color deepen = ensureContrast(epBlue, Color.WHITE, 4.5f);
        assertContrast(deepen, Color.WHITE, "ensureContrast(primary, white) 加深后白字");
        assert luminance(deepen) < luminance(epBlue)
                : "reference 为亮面时应向暗调整（浅色主题的主色底加深）";
        assert !deepen.equals(epBlue) : "2.78:1 未达标不得原样返回";
        assert ensureContrast(Color.WHITE, Color.BLACK, 4.5f).equals(Color.WHITE)
                : "已达标色原样返回";
        Color lighten = ensureContrast(new Color(0x909399), new Color(0x303030), 4.5f);
        assertContrast(lighten, new Color(0x303030), "ensureContrast(info, element-dark fillBase)");
        assert luminance(lighten) > luminance(new Color(0x909399))
                : "reference 为暗面时应向亮调整（深色主题的次级墨提亮）";
        assert ensureContrast(epBlue, Color.WHITE, 2.5f).equals(epBlue)
                : "阈值低于现有对比度（2.78）时原色即达标，不得调整";

        // ---- fadeUntilContrast：淡到刚好达标（禁用/次级态语义 + AA 双满足）----
        Color faded = fadeUntilContrast(new Color(0x606266), Color.WHITE, 4.5f);
        assertContrast(faded, Color.WHITE, "fadeUntilContrast(regular, white)");
        assert luminance(faded) > luminance(new Color(0x606266)) : "淡出应更浅";
        // 反证：浅灰 #C0C4CC（如 textPlaceholder）直接当 AA 墨必然不达标（对白底仅 1.75:1）
        // —— 这正是"淡到刚好达标"派生存在的理由（用于加载态等需淡出但仍须 >= 4.5:1 的场景）
        assert ratio(new Color(0xC0C4CC), Color.WHITE) < 4.5f
                : "浅灰 #C0C4CC 对白底应 < 4.5:1，got " + ratio(new Color(0xC0C4CC), Color.WHITE);
        assert fadeUntilContrast(new Color(0xC0C4CC), Color.WHITE, 4.5f).equals(new Color(0xC0C4CC))
                : "本就低于阈值的墨原样返回（不冒名顶替为达标色）";

        // ---- ensureContrastMemo（perf 2026-09-29）：纯函数值缓存，结果与原函数逐位一致 ----
        // 同参两次同实例：用两个新 new 的入参（值相等、引用不同）证明键按值编码
        Color m1 = ensureContrastMemo(new Color(0x409EFF), new Color(255, 255, 255), 4.5f);
        Color m2 = ensureContrastMemo(new Color(0x409EFF), new Color(255, 255, 255), 4.5f);
        assert m1 == m2 : "ensureContrastMemo 同参应命中缓存返回同一实例";
        assert m1.equals(ensureContrast(new Color(0x409EFF), new Color(255, 255, 255), 4.5f))
                : "ensureContrastMemo 结果必须与原函数逐位一致";
        assert m1.equals(deepen) : "memo 应与上方本体断言同源同值（primary 对白底 4.5 派生）";
        // alpha 参与键：同 RGB 不同 alpha 是不同键（composite 语义依赖 alpha），不得串味
        Color semi1 = ensureContrastMemo(new Color(0x40, 0x9E, 0xFF, 128), Color.WHITE, 4.5f);
        Color semi2 = ensureContrastMemo(new Color(0x40, 0x9E, 0xFF, 128), Color.WHITE, 4.5f);
        assert semi1 == semi2 : "带 alpha 入参同参应命中缓存";
        assert semi1 != m1 : "不同 alpha 必须是不同缓存条目（键含 alpha）";
        assert semi1.equals(ensureContrast(new Color(0x40, 0x9E, 0xFF, 128), Color.WHITE, 4.5f))
                : "带 alpha 的 memo 结果必须与原函数逐位一致";
        // LRU 上限：灌入远超容量的不同键后，缓存大小必须封顶在 MEMO_MAX
        for (int i = 0; i < ENSURE_CONTRAST_MEMO_MAX + 64; i++) {
            ensureContrastMemo(new Color((i << 8) & 0xFFFFFF), Color.WHITE, 4.5f);
        }
        assert ENSURE_CONTRAST_MEMO.size() == ENSURE_CONTRAST_MEMO_MAX
                : "LRU 应把缓存封顶在 " + ENSURE_CONTRAST_MEMO_MAX
                + "，实际=" + ENSURE_CONTRAST_MEMO.size();
        // 驱逐后正确性不受影响（新键照常计算，老键重算亦同值）
        Color afterEvict = ensureContrastMemo(new Color(0x409EFF), new Color(255, 255, 255), 4.5f);
        assert afterEvict.equals(ensureContrast(new Color(0x409EFF), Color.WHITE, 4.5f))
                : "LRU 驱逐后重算必须仍与原函数逐位一致";
        // 行为级断言：便捷 getter 必须跟随 ThemeManager.setCurrent() 实时切换
        org.swelement.core.theme.Theme original =
                org.swelement.core.theme.ThemeManager.getCurrent();
        Color originalPrimary = primary();
        try {
            // 构造一个不同主色的主题，注册并切换
            org.swelement.core.theme.Theme brand = new org.swelement.core.theme.Theme() {
                /** 探测主题名（注册/切换/恢复现场用）。 */
                public String getName() { return "probe-brand"; }
                /** 探测主题唯一特化项：主色改红色（便捷 getter 跟随切换的探针）。 */
                public Color getPrimary() { return new Color(0xFF0000); }
                /** 其余通道原样转发原主题。 */
                public Color getSuccess() { return original.getSuccess(); }
                /** 其余通道原样转发原主题。 */
                public Color getWarning() { return original.getWarning(); }
                /** 其余通道原样转发原主题。 */
                public Color getDanger()  { return original.getDanger(); }
                /** 其余通道原样转发原主题。 */
                public Color getInfo()    { return original.getInfo(); }
                /** 其余通道原样转发原主题。 */
                public Color getTextPrimary()    { return original.getTextPrimary(); }
                /** 其余通道原样转发原主题。 */
                public Color getTextRegular()    { return original.getTextRegular(); }
                /** 其余通道原样转发原主题。 */
                public Color getTextSecondary()  { return original.getTextSecondary(); }
                /** 其余通道原样转发原主题。 */
                public Color getTextPlaceholder(){ return original.getTextPlaceholder(); }
                /** 其余通道原样转发原主题。 */
                public Color getTextDisabled()   { return original.getTextDisabled(); }
                /** 其余通道原样转发原主题。 */
                public Color getBorderBase()     { return original.getBorderBase(); }
                /** 其余通道原样转发原主题。 */
                public Color getBorderLight()    { return original.getBorderLight(); }
                /** 其余通道原样转发原主题。 */
                public Color getBorderLighter()  { return original.getBorderLighter(); }
                /** 其余通道原样转发原主题。 */
                public Color getFillBlank()      { return original.getFillBlank(); }
                /** 其余通道原样转发原主题。 */
                public Color getFillBase()       { return original.getFillBase(); }
                /** 其余通道原样转发原主题。 */
                public Color getFillLight()      { return original.getFillLight(); }
                /** 其余通道原样转发原主题。 */
                public int  getRadiusSmall()     { return original.getRadiusSmall(); }
                /** 其余通道原样转发原主题。 */
                public int  getRadiusBase()      { return original.getRadiusBase(); }
                /** 其余通道原样转发原主题。 */
                public int  getRadiusLarge()     { return original.getRadiusLarge(); }
                /** 其余通道原样转发原主题。 */
                public Font getFontSmall()       { return original.getFontSmall(); }
                /** 其余通道原样转发原主题。 */
                public Font getFontBase()        { return original.getFontBase(); }
                /** 其余通道原样转发原主题。 */
                public Font getFontLarge()       { return original.getFontLarge(); }
                /** 探测主题无显式色通道。 */
                public Color getColor(String k)  { return null; }
                /** 探测主题无显式字体通道。 */
                public Font  getFont(String k)   { return null; }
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
        // ---- 语义类型色 token 契约（芯片族取色单一来源；浅底/描边由类型色派生）----
        for (int t = 0; t < TYPE_SLOTS; t++) {
            Color fill = typeFill(t);
            assertContrast(typeTextDeep(t), fill, "typeTextDeep[" + t + "] 对 typeFill");
            assertContrast(typeTextDeep(t), Color.WHITE, "typeTextDeep[" + t + "] 对白底");
        }
        assert typeColor(-1).equals(typeColor(0)) && typeColor(9).equals(typeColor(0))
                : "类型槽位越界应按 primary 处理";
        assert typeFill(0).getRGB() == new Color(0xECF5FF).getRGB()
                : "primary 淡底应为 Element light-9 #ECF5FF, got " + typeFill(0);
        assert typeBorder(0).getRGB() == new Color(0xD9ECFF).getRGB()
                : "primary 淡描边应为 Element light-8 #D9ECFF, got " + typeBorder(0);
        assert chartSeriesFallback(-5).equals(chartSeriesFallback(0))
                && chartSeriesFallback(99).equals(chartSeriesFallback(2))
                : "图表扩展序列回退应钳制到首/末位";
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
     * 计算两色的 WCAG 对比度（库内唯一数学实现；基类的同名 protected 方法委托到此）。
     *
     * @param a 颜色一
     * @param b 颜色二
     * @return 对比度，范围 [1, 21]
     */
    public static float contrastRatio(Color a, Color b) {
        return contrastRatio(luminance(a), luminance(b));
    }
    /**
     * 断言前景色与背景色的对比度 ≥ 4.5:1（WCAG AA 级正文对比度）。
     * <p>
     * 默认跟随 {@code java -ea}（检查开关，见 {@link #checksEnabled()}），不满足时抛出 {@link AssertionError}。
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
     * 开发期检查开关（开发规范 §12.1）。默认跟随 -ea；{@code -Dswing.element.checks=false}
     * 在自身需要开 -ea 的应用里强制关闭绘制路径上的检查。类加载后不再变化。
     */
    private static final boolean CHECKS = ElementTheme.class.desiredAssertionStatus()
            && !"false".equals(System.getProperty("swing.element.checks"));

    /** 开发期检查当前是否生效（默认跟随 -ea，见 CHECKS 的说明）。 */
    public static boolean checksEnabled() {
        return CHECKS;
    }

    /**
     * 开发期检查：检查开关打开且条件不成立时抛 {@link AssertionError}，否则什么也不做。
     * 用于绘制路径里守卫规则的断言（例如实心填充必须用类型色原色）。不用 assert 关键字，
     * 由 {@code swing.element.checks} 开关统一控制。条件表达式总会求值，只放廉价的条件。
     *
     * @param ok   条件
     * @param what 失败时的说明
     */
    public static void check(boolean ok, String what) {
        if (CHECKS && !ok) throw new AssertionError("[CHECK FAIL] " + what);
    }

    /**
     * 断言前景色与背景色的对比度 ≥ 指定最小值。
     * <p>
     * 与 {@link #assertContrast(Color, Color, String)} 类似，但允许自定义最小对比度。
     * 非文本 UI 元素（如必填字段星号、强调边框）使用 3.0f（WCAG 1.4.11 非文本对比度）。
     * <p>
     * 不用 assert 关键字，由 {@link #checksEnabled()} 的检查开关控制（开发规范 §12.1）：开关关闭时
     * 零计算（全库每帧数百次调用，perf 2026-09-29 的约定不变）。不满足时抛 {@link AssertionError}，
     * 消息以 {@code [CONTRAST FAIL } 开头——门禁工具按这个前缀识别，不要改。
     *
     * @param fg       前景色
     * @param bg       背景色
     * @param where    出错时用于定位调用点的标识串
     * @param minRatio 要求的最小对比度（正文 4.5f；非文本图形 3.0f）
     */
    public static void assertContrast(Color fg, Color bg, String where, float minRatio) {
        if (!CHECKS) return;
        float ratio = contrastRatio(fg, bg);
        if (ratio < minRatio) {
            throw new AssertionError("[CONTRAST FAIL " + where + "] ratio=" + String.format("%.2f", ratio)
                    + " (need >= " + String.format("%.2f", minRatio) + ")"
                    + " fg=RGB(" + fg.getRed() + "," + fg.getGreen() + "," + fg.getBlue() + ")"
                    + " bg=RGB(" + bg.getRed() + "," + bg.getGreen() + "," + bg.getBlue() + ")");
        }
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
        // 策略已统一（视觉轮 2026-09-28）：本方法是全库唯一 pickTextColorForBg 策略源——
        // 基类 AstAbstractComponent.pickTextColorForBg 已委托此处（旧白/黑二候选版删除）。
        // 全 2^24 色域 × 双主题扫描证明统一前后逐位等价（textPrimary 分支在两内置主题
        // textPrimary 亮度 #303133/#E5EAF3 下不可达），零像素变化。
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

    // ============ 达标色派生（把任意色推进到 AA 下限） ============

    /** 派生扫描步数：每步 1/40 = 2.5% 的插值粒度。 */
    private static final int STEPS = 40;

    /** 两色的 WCAG 对比度（{@link #assertContrast} 的判定口径）。 */
    private static float ratio(Color a, Color b) {
        return contrastRatio(luminance(a), luminance(b));
    }

    /** 去 alpha（派生结果一律返回不透明色，避免"墨再叠一层 alpha"导致双重淡化）。 */
    private static Color opaque(Color c) {
        return c.getAlpha() == 255 ? c : new Color(c.getRed(), c.getGreen(), c.getBlue());
    }

    /**
     * 把半透明色叠加在不透明底色上，得到"实际可见色"（alpha 合成）。
     * <p>
     * token 允许带 alpha（如半透明文字/边框 token {@code rgba(r,g,b,a)}），
     * 直接送 {@link #luminance(Color)} 会忽略 alpha，算出虚高的对比度
     * （半透明的禁用文字与主要文字曾因忽略 alpha 双双报 21.00:1）；要判断
     * "这枚墨落在该底色上实际多亮"，先经本方法合成。
     *
     * @param overlay 叠加色（可带 alpha）
     * @param base    不透明底色
     * @return 合成后的不透明色
     */
    public static Color composite(Color overlay, Color base) {
        float a = overlay.getAlpha() / 255f;
        return new Color(
                Math.round(overlay.getRed() * a + base.getRed() * (1 - a)),
                Math.round(overlay.getGreen() * a + base.getGreen() * (1 - a)),
                Math.round(overlay.getBlue() * a + base.getBlue() * (1 - a)));
    }

    /**
     * 把 {@code color} 沿"远离 {@code reference}"的方向逐级调整（每步 2.5%，至多 40 步），
     * 直到二者对比度 ≥ {@code minRatio}；已达标时原样返回（仅去 alpha）。
     * <p>
     * 同一公式覆盖两个方向，靠 {@code reference} 的明暗自动分支：
     * <ul>
     *   <li>作为"底"：{@code ensureContrast(primary, WHITE, 4.5f)} —— 主色加深到白字可读
     *       （Element UI 蓝 #409EFF 直接配白字仅 2.78:1）；</li>
     *   <li>作为"墨"：{@code ensureContrast(ink, fillBase, 4.5f)} —— 深色主题下改向亮派生
     *       （element-dark 的 info 灰 {@code #909399} 对 fillBase {@code #303030} 仅 4.29:1）。</li>
     * </ul>
     *
     * @param color     待调整色（可带 alpha，先按 reference 合成）
     * @param reference 对照面（底或墨，须不透明）
     * @param minRatio  要求的最小对比度（正文 4.5f；非文字图形 3.0f）
     * @return 调整后的不透明色；40 步内仍不达标时返回最后一步（最接近者）
     */
    public static Color ensureContrast(Color color, Color reference, float minRatio) {
        Color base = composite(color, reference);
        if (ratio(base, reference) >= minRatio) return opaque(base);
        Color target = luminance(reference) >= 0.5f ? Color.BLACK : Color.WHITE;
        Color out = opaque(base);
        for (int i = 1; i <= STEPS; i++) {
            out = opaque(lerp(base, target, i / (float) STEPS));
            if (ratio(out, reference) >= minRatio) return out;
        }
        return out;
    }

    // ==================== ensureContrast 结果缓存（perf 2026-09-29） ====================
    // 派生数学是纯函数：同 (color 值, reference 值, minRatio) 必得同结果。此前组件
    // paint 期每帧重跑整条迭代（每步 1-2 个 Color 分配 + 每次判比 2×3 次 Math.pow，
    // 最坏 40 步），是全库最广的每帧 CPU 热点；落静态 LRU 后每帧只余一次 map 查找。

    /** memo 容量上限：双主题 × 语义色 × 参照面 × 阈值的实际组合是有限小集，
     * 128 既完整覆盖又封顶内存（每项 ~40B，满载 < 6KB）。 */
    private static final int ENSURE_CONTRAST_MEMO_MAX = 128;

    /** ensureContrast 的值键（纯函数缓存键：两色的 ARGB 值 + 阈值的位模式）。
     *  按值编码而非 Color 引用——热点调用点的入参多为主题单例，但合成参照面
     *  （composite 产物）是每次 new 的，值键保证它们同样命中。 */
    private static final class ContrastKey {
        final int colorArgb;
        final int referenceArgb;
        final int ratioBits;

        ContrastKey(int colorArgb, int referenceArgb, int ratioBits) {
            this.colorArgb = colorArgb;
            this.referenceArgb = referenceArgb;
            this.ratioBits = ratioBits;
        }

        /** 值相等判定：三个键分量（两色 ARGB + 阈值位模式）全等。 */
        @Override
        public boolean equals(Object o) {
            if (!(o instanceof ContrastKey)) return false;
            ContrastKey k = (ContrastKey) o;
            return colorArgb == k.colorArgb && referenceArgb == k.referenceArgb
                    && ratioBits == k.ratioBits;
        }

        /** 标准混合哈希：31×(31×colorArgb + referenceArgb) + ratioBits。 */
        @Override
        public int hashCode() {
            return 31 * (31 * colorArgb + referenceArgb) + ratioBits;
        }
    }

    /** accessOrder=true 的 LinkedHashMap 即 LRU；paint 只发生在 EDT（单线程），
     *  synchronized 纯属保险（自定义主题可能在其它线程构造期派生），锁成本
     *  远低于被缓存掉的迭代计算本身。 */
    private static final LinkedHashMap<ContrastKey, Color> ENSURE_CONTRAST_MEMO =
            new LinkedHashMap<ContrastKey, Color>(64, 0.75f, true) {
                /** LRU 淘汰：访问序 LinkedHashMap 上限 {@code ENSURE_CONTRAST_MEMO_MAX}，超出淘汰最久未用条目。 */
                @Override
                protected boolean removeEldestEntry(Map.Entry<ContrastKey, Color> eldest) {
                    return size() > ENSURE_CONTRAST_MEMO_MAX;
                }
            };

    /**
     * {@link #ensureContrast(Color, Color, float)} 的 memo 包装：同参（按颜色值与阈值
     * 编码）重复调用直接返回缓存实例，首次计算委托原函数——结果逐位一致。
     * <p>
     * 供组件 paint 期/高频调用点使用（构造期一次性调用用原函数亦可）。
     * 返回的缓存 Color 实例在全库共享：{@code java.awt.Color} 不可变，共享天然安全；
     * 调用方不得对结果做身份语义比较（值相同即视为相同，同参必同实例、
     * 异参即使值同也不同实例）。
     *
     * @param color     待调整色（可带 alpha，先按 reference 合成——alpha 参与缓存键）
     * @param reference 对照面（底或墨，须不透明）
     * @param minRatio  要求的最小对比度（正文 4.5f；非文字图形 3.0f）
     * @return 调整后的不透明色（与 ensureContrast 逐位一致；同参返回同一实例）
     */
    public static Color ensureContrastMemo(Color color, Color reference, float minRatio) {
        ContrastKey key = new ContrastKey(color.getRGB(), reference.getRGB(),
                Float.floatToIntBits(minRatio));
        synchronized (ENSURE_CONTRAST_MEMO) {
            Color cached = ENSURE_CONTRAST_MEMO.get(key);
            if (cached != null) return cached;
            Color computed = ensureContrast(color, reference, minRatio);
            ENSURE_CONTRAST_MEMO.put(key, computed);
            return computed;
        }
    }

    /**
     * 把 {@code color} 向 {@code reference} 淡出"尽可能多"（每步 2.5%，至多 40 步），
     * 只要对比度仍 ≥ {@code minRatio}；返回最后一个达标色。
     * <p>
     * 用于加载态/次级态等需要"比常规文字更淡、但仍保持 ≥ 指定阈值"的场景
     * （禁用态文字按规范 §3.2 统一直接取 {@code theme().getTextDisabled()}，不再走本方法自派生）。
     *
     * @param color     待淡出的墨（可带 alpha，先按 reference 合成）
     * @param reference 底色（须不透明）
     * @param minRatio  要求的最小对比度
     * @return 淡出到对比度下限的不透明色；{@code color} 本已低于阈值时原样返回
     */
    public static Color fadeUntilContrast(Color color, Color reference, float minRatio) {
        Color base = composite(color, reference);
        Color out = opaque(base);
        for (int i = 1; i <= STEPS; i++) {
            Color c = opaque(lerp(base, reference, i / (float) STEPS));
            if (ratio(c, reference) < minRatio) break;
            out = c;
        }
        return out;
    }
}
