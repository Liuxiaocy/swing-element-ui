package org.swelement.core.theme;

import java.awt.Color;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

import org.swelement.core.ElementTheme;

/**
 * Element 浅色主题实现。
 * <p>
 * 基于 Element UI 设计规范的浅色主题，提供完整的颜色、字体和尺寸定义。
 * 这是系统的默认主题，当没有其他主题注册时自动使用。
 * </p>
 *
 * <h3>设计规范</h3>
 * <ul>
 *   <li>主色：#409EFF（Element 蓝）</li>
 *   <li>成功色：#67C23A</li>
 *   <li>警告色：#E6A23C</li>
 *   <li>危险色：#F56C6C</li>
 *   <li>信息色：#909399</li>
 * </ul>
 *
 * @see ThemeManager
 */
public class ElementLightTheme implements Theme {
    // ==================== 常量定义 ====================

    // 语义色常量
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
    /** 主文字色 #303133 */
    private static final Color TEXT_PRIMARY = new Color(0x303133);

    /** 常规文字色 #606266 */
    private static final Color TEXT_REGULAR = new Color(0x606266);

    /** 次要文字色 #909399 */
    private static final Color TEXT_SECONDARY = new Color(0x909399);

    /** 占位文字色 #C0C4CC */
    private static final Color TEXT_PLACEHOLDER = new Color(0xC0C4CC);

    // 边框色常量
    /** 基础边框色 #DCDFE6 */
    private static final Color BORDER_BASE = new Color(0xDCDFE6);

    /** 浅色边框色 #E4E7ED */
    private static final Color BORDER_LIGHT = new Color(0xE4E7ED);

    /** 更浅边框色 #EBEEF5 */
    private static final Color BORDER_LIGHTER = new Color(0xEBEEF5);

    // 填充色常量
    /** 空白填充色 #FFFFFF */
    private static final Color FILL_BLANK = new Color(0xFFFFFF);

    /** 基础填充色 #F5F7FA */
    private static final Color FILL_BASE = new Color(0xF5F7FA);

    /** 浅色填充色 #FAFAFA */
    private static final Color FILL_LIGHT = new Color(0xFAFAFA);

    // 圆角常量
    /** 小圆角 2px */
    private static final int RADIUS_SMALL = 2;

    /** 基础圆角 4px */
    private static final int RADIUS_BASE = 4;

    /** 大圆角 8px */
    private static final int RADIUS_LARGE = 8;

    // 字体常量（三档统一 14/16/18）
    /** 小号字体 14px */
    private static final Font FONT_SMALL = ElementTheme.familyFont(Font.PLAIN, 14);   // 字体族回退栈（YaHei 可用时逐位不变）

    /** 基础字体 16px */
    private static final Font FONT_BASE = ElementTheme.familyFont(Font.PLAIN, 16);

    /** 大号字体 18px */
    private static final Font FONT_LARGE = ElementTheme.familyFont(Font.PLAIN, 18);

    // ==================== 派生 token（static final 字段，perf 2026-09-29） ====================
    // 原为 Theme 接口 default 方法：每次调用现算（getDangerText 每次跑 ensureContrast
    // 完整迭代）/现 new（getPrimaryFillTint 等），paint 期高频取用是每帧分配热点。
    // 落构造期一次算好的静态字段，值=原公式结果逐位不变（ThemeManager.selfCheck
    // 以「同实例 + 值与旧公式逐位相等」双锚定）；接口 default 保留作自定义主题回退。

    /** 危险文字色：默认公式 ensureContrast(DANGER, FILL_BLANK, 4.5) 构造期算一次（#BE5454）。 */
    private static final Color DANGER_TEXT = ElementTheme.ensureContrast(DANGER, FILL_BLANK, 4.5f);

    /** 禁用文字色（2026-12-07 裁定 ≥3:1，批次二 · 6 收口）：原浅灰 #C0C4CC 向黑派生至对白底 ≥ 3.3:1（#86898F，覆盖全部浅色禁用底面 ≥ 3:1）。 */
    private static final Color TEXT_DISABLED = ElementTheme.ensureContrast(new Color(0xC0C4CC), FILL_BLANK, 3.3f);

    /** 主色淡染填充面：默认公式 light 分支历史字面值 #ECF5FF。 */
    private static final Color PRIMARY_FILL_TINT = new Color(0xEC, 0xF5, 0xFF);

    /** 主色淡染描边：默认公式 light 分支历史字面值 #C6E2FF。 */
    private static final Color PRIMARY_BORDER_TINT = new Color(0xC6, 0xE2, 0xFF);

    /** 主色深文字变体：默认公式 light 分支历史字面值 #1D6FB5。 */
    private static final Color PRIMARY_TEXT_DEEP = new Color(0x1D, 0x6F, 0xB5);

    /** 深色 tooltip 表面：默认公式历史字面值 #303133。 */
    private static final Color TOOLTIP_DARK_BG = new Color(0x30, 0x31, 0x33);

    /** 深色 tooltip 文字：默认公式白色。 */
    private static final Color TOOLTIP_DARK_FG = Color.WHITE;

    /** 控件边框墨：默认公式 ensureContrast(BORDER_BASE, FILL_BLANK, 3f)——
     *  light 派生值（borderBase #DCDFE6 对白 1.33:1 不达 1.4.11，向黑深化达标，
     *  与 AstRate.emptyStarInk 同值）。 */
    private static final Color CONTROL_BORDER = ElementTheme.ensureContrast(BORDER_BASE, FILL_BLANK, 3f);

    /** 轨道/底槽墨：默认公式 ensureContrast(BORDER_LIGHTER, FILL_BLANK, 3f)——
     *  light 派生值 ≈#939599（borderLighter #EBEEF5 对白 1.16:1 不达 1.4.11）。 */
    private static final Color TRACK_BG = ElementTheme.ensureContrast(BORDER_LIGHTER, FILL_BLANK, 3f);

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
     * @return 主题名称 "element-light"
     */
    public String getName() {
        return "element-light";
    }

    // 语义色
    /**
     * 主色 #409EFF（Element 蓝）：主要按钮、链接、聚焦状态的语义色源。
     *
     * @return 主色常量（浅暗主题同值，保证品牌一致）
     */
    public Color getPrimary() { return PRIMARY; }
    /**
     * 成功色 #67C23A：成功提示、完成操作的语义色。
     *
     * @return 成功色常量（浅暗主题同值）
     */
    public Color getSuccess() { return SUCCESS; }
    /**
     * 警告色 #E6A23C：警告提示、需注意操作的语义色。
     *
     * @return 警告色常量（浅暗主题同值）
     */
    public Color getWarning() { return WARNING; }
    /**
     * 危险色 #F56C6C：错误状态、删除等危险操作的语义色；作正文红字时须改用
     * {@link #getDangerText()}（本值对白底仅 2.90:1 不达 AA）。
     *
     * @return 危险色常量（浅暗主题同值）
     */
    public Color getDanger() { return DANGER; }
    /**
     * 信息色 #909399：中性信息提示；浅色下按 fillBlank（白底）校准 AA，
     * 绘制在更亮的底色上需另行校验对比度。
     *
     * @return 信息色常量
     */
    public Color getInfo() { return INFO; }

    // 文字色
    /**
     * 主文字色 #303133：标题、重要信息文字（浅色主题最深层文字）。
     *
     * @return 主文字色常量
     */
    public Color getTextPrimary() { return TEXT_PRIMARY; }
    /**
     * 常规文字色 #606266：正文内容文字。
     *
     * @return 常规文字色常量
     */
    public Color getTextRegular() { return TEXT_REGULAR; }
    /**
     * 次要文字色 #909399：辅助说明、时间戳等次要文字。
     *
     * @return 次要文字色常量
     */
    public Color getTextSecondary() { return TEXT_SECONDARY; }
    /**
     * 占位文字色 #C0C4CC：输入框占位文本（弱化文字，不承担正文对比度义务）。
     *
     * @return 占位文字色常量
     */
    public Color getTextPlaceholder() { return TEXT_PLACEHOLDER; }
    /**
     * 禁用文字色 #86898F：由 #C0C4CC 经 {@code ensureContrast(..., FILL_BLANK, 3.3f)} 派生，
     * 覆盖全部浅色禁用底面 >= 3:1（2026-12-07 裁定，批次二 · 6 收口）。
     *
     * @return 禁用文字色常量
     */
    public Color getTextDisabled() { return TEXT_DISABLED; }

    // 边框色
    /**
     * 基础边框色 #DCDFE6：输入框、卡片等常规描边。
     *
     * @return 基础边框色常量
     */
    public Color getBorderBase() { return BORDER_BASE; }
    /**
     * 浅色边框 #E4E7ED：分割线、次级边框。
     *
     * @return 浅色边框色常量
     */
    public Color getBorderLight() { return BORDER_LIGHT; }
    /**
     * 更浅边框 #EBEEF5：极淡分割线、背景性描边。
     *
     * @return 更浅边框色常量
     */
    public Color getBorderLighter() { return BORDER_LIGHTER; }

    // 填充色
    /**
     * 空白填充 #FFFFFF：页面、卡片、弹窗背景（浅色主题即纯白，也是对比度校准基准底）。
     *
     * @return 空白填充色常量
     */
    public Color getFillBlank() { return FILL_BLANK; }
    /**
     * 基础填充 #F5F7FA：表格斑马纹、次级背景。
     *
     * @return 基础填充色常量
     */
    public Color getFillBase() { return FILL_BASE; }
    /**
     * 浅色填充 #FAFAFA：悬停、选中状态的弱化底色。
     *
     * @return 浅色填充色常量
     */
    public Color getFillLight() { return FILL_LIGHT; }

    // 圆角
    /**
     * 小圆角 2px：标签、徽章等小尺寸组件。
     *
     * @return 2（px，浅暗主题一致）
     */
    public int getRadiusSmall() { return RADIUS_SMALL; }
    /**
     * 基础圆角 4px：按钮、输入框等常规组件。
     *
     * @return 4（px，浅暗主题一致）
     */
    public int getRadiusBase() { return RADIUS_BASE; }
    /**
     * 大圆角 8px：卡片、弹窗等大尺寸组件。
     *
     * @return 8（px，浅暗主题一致）
     */
    public int getRadiusLarge() { return RADIUS_LARGE; }

    // 字体
    /**
     * 小号字体 14px PLAIN：辅助/说明文字（caption 档的字号来源）。
     *
     * @return 小号字体常量（CJK 回退族）
     */
    public Font getFontSmall() { return FONT_SMALL; }
    /**
     * 基础字体 16px PLAIN：正文文字（body 档的字号来源）。
     *
     * @return 基础字体常量（CJK 回退族）
     */
    public Font getFontBase() { return FONT_BASE; }
    /**
     * 大号字体 18px PLAIN：标题文字（title 档的字号来源）。
     *
     * @return 大号字体常量（CJK 回退族）
     */
    public Font getFontLarge() { return FONT_LARGE; }

    // 派生 token 覆写（static final 字段；值与接口默认公式逐位一致，ThemeManager.selfCheck 锚定）
    /**
     * 危险文字色（红字文本）：浅色默认公式派生值 #BE5454——danger #F56C6C 对
     * 白底仅 2.90:1，向黑混合至派生网格最浅合格值（4.58:1 达 AA）；
     * 以 static final 字段构造期一次算好（perf 2026-09-29），值与接口默认公式逐位一致。
     *
     * @return 危险文字色常量（#BE5454）
     */
    @Override
    public Color getDangerText() { return DANGER_TEXT; }
    /**
     * 主色淡染填充面（map token）：light 分支历史字面值 #ECF5FF——文字按钮
     * hover 淡染、菜单 active 填充共用；static final 覆写，值与接口默认公式逐位一致。
     *
     * @return 主色淡染填充常量（#ECF5FF）
     */
    @Override
    public Color getPrimaryFillTint() { return PRIMARY_FILL_TINT; }
    /**
     * 主色淡染描边（map token）：light 分支历史字面值 #C6E2FF；static final 覆写，
     * 值与接口默认公式逐位一致。
     *
     * @return 主色淡染描边常量（#C6E2FF）
     */
    @Override
    public Color getPrimaryBorderTint() { return PRIMARY_BORDER_TINT; }
    /**
     * 主色深文字变体（map token）：light 分支历史字面值 #1D6FB5（白底 5.0:1），
     * primary 作文字时的 AA 替代（原生 primary 仅 2.78:1）。
     *
     * @return 主色深文字常量（#1D6FB5）
     */
    @Override
    public Color getPrimaryTextDeep() { return PRIMARY_TEXT_DEEP; }
    /**
     * 深色 tooltip 表面 #303133：Effect.DARK 专用，明暗主题同取深底
     * （light 下用深底是有意的样式选择而非主题跟随）。
     *
     * @return 深色 tooltip 表面常量（#303133）
     */
    @Override
    public Color getTooltipDarkBg() { return TOOLTIP_DARK_BG; }
    /**
     * 深色 tooltip 文字：白色，对 #303133 约 12.6:1（AA 富余）。
     *
     * @return 深色 tooltip 文字常量（WHITE）
     */
    @Override
    public Color getTooltipDarkFg() { return TOOLTIP_DARK_FG; }
    /**
     * 控件边框墨（Wave3 ⑥）：默认公式派生值——borderBase #DCDFE6 对白底 1.33:1
     * 不达 1.4.11（≥3:1），向黑派生至达标（AstRate.emptyStarInk 同款先例）；
     * static final 覆写，值与接口默认公式逐位一致。
     *
     * @return 控件边框墨常量（对 fillBlank ≥3:1）
     */
    @Override
    public Color getControlBorder() { return CONTROL_BORDER; }
    /**
     * 轨道/底槽墨（Wave3 ⑥）：默认公式派生值——borderLighter #EBEEF5 对白底 1.16:1
     * 不达 1.4.11（≥3:1），向黑派生至 ≈#939599（3.00:1）；static final 覆写，
     * 值与接口默认公式逐位一致。
     *
     * @return 轨道/底槽墨常量（对 fillBlank ≥3:1）
     */
    @Override
    public Color getTrackBg() { return TRACK_BG; }

    // hover/press 表面派生（值键 LRU 缓存，公式同接口默认：hover=lighten 20%、press=darken 90%）
    /**
     * 悬停态表面派生：lighten(surface, 0.2f) 向亮 20%（Radiance 体块感模型，
     * 文字/边框 token 不参与派生）；按 ARGB 值键 LRU 缓存（上限 32，
     * paint 期同面重复派生免分配），结果与接口默认公式逐位一致。
     *
     * @param surface 表面基准色（有限 token 集：fillBlank/fillBase/派生底等）
     * @return 悬停态表面色（命中缓存时返回同一实例）
     */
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

    /**
     * 按下态表面派生：darken(surface, 0.9f) 等比压暗 10%（体块感公式的暗向操作）；
     * 值键 LRU 缓存机制同 {@link #hoverSurface}，结果与接口默认公式逐位一致。
     *
     * @param surface 表面基准色（有限 token 集）
     * @return 按下态表面色（命中缓存时返回同一实例）
     */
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
     * 自检方法，验证主题常量和方法的正确性。
     * <p>
     * 通过断言验证所有颜色、字体、圆角值是否符合 Element UI 设计规范。
     * 使用方式：java -ea org.swelement.core.theme.ElementLightTheme
     * </p>
     */
    static void selfCheck() {
        ElementLightTheme theme = new ElementLightTheme();

        // 主题名称
        assert "element-light".equals(theme.getName()) : "theme name should be element-light";

        // 关键颜色 RGB 值 — 与 ElementTheme 常量对比
        assert theme.getPrimary().getRGB() == new Color(0x409EFF).getRGB() : "PRIMARY mismatch";
        assert theme.getSuccess().getRGB() == new Color(0x67C23A).getRGB() : "SUCCESS mismatch";
        assert theme.getWarning().getRGB() == new Color(0xE6A23C).getRGB() : "WARNING mismatch";
        assert theme.getDanger().getRGB() == new Color(0xF56C6C).getRGB() : "DANGER mismatch";
        // 危险文字色（红字文本 AA 修复，遗留清理 2026-09-23）：不覆写、走接口默认派生
        // ensureContrast(danger, fillBlank, 4.5)——danger #F56C6C 对白底仅 2.90:1，
        // 派生网格（每步 2.5% 向黑混合）最浅合格值 #BE5454，实测 4.58:1
        assert theme.getDangerText().getRGB() == new Color(0xBE5454).getRGB()
                : "DANGER_TEXT (deepened danger) mismatch, got " + theme.getDangerText();
        assert theme.getDangerText().getRGB() == ElementTheme.ensureContrast(
                theme.getDanger(), theme.getFillBlank(), 4.5f).getRGB()
                : "light dangerText 应等于 ensureContrast 派生值（常量锚定与派生互证）";
        assert theme.getInfo().getRGB() == new Color(0x909399).getRGB() : "INFO mismatch";

        assert theme.getTextPrimary().getRGB() == new Color(0x303133).getRGB() : "TEXT_PRIMARY mismatch";
        assert theme.getTextRegular().getRGB() == new Color(0x606266).getRGB() : "TEXT_REGULAR mismatch";
        assert theme.getTextSecondary().getRGB() == new Color(0x909399).getRGB() : "TEXT_SECONDARY mismatch";
        assert theme.getTextPlaceholder().getRGB() == new Color(0xC0C4CC).getRGB() : "TEXT_PLACEHOLDER mismatch";
        // 禁用文字色（批次二 · 6 收口）：#86898F（派生互证与全 6 面 3:1 矩阵见 JUnit DisabledTokenTest）
        assert theme.getTextDisabled().getRGB() == new Color(0x86898F).getRGB()
                : "TEXT_DISABLED mismatch, got " + theme.getTextDisabled();

        assert theme.getBorderBase().getRGB() == new Color(0xDCDFE6).getRGB() : "BORDER_BASE mismatch";
        assert theme.getBorderLight().getRGB() == new Color(0xE4E7ED).getRGB() : "BORDER_LIGHT mismatch";
        assert theme.getBorderLighter().getRGB() == new Color(0xEBEEF5).getRGB() : "BORDER_LIGHTER mismatch";
        // 控件边框墨（Wave3 ⑥ 1.4.11 修复）：值=默认公式派生（常量锚定与派生互证）+
        // 对 fillBlank ≥3:1 断言；borderBase 原值 1.33:1 是本 token 存在的理由
        assert theme.getControlBorder().getRGB() == ElementTheme.ensureContrast(
                theme.getBorderBase(), theme.getFillBlank(), 3f).getRGB()
                : "light controlBorder 应等于 ensureContrast 派生值";
        assert theme.getControlBorder().getRGB() != theme.getBorderBase().getRGB()
                : "light controlBorder 必须深于 borderBase（borderBase 对白 1.33:1 不达标）";
        ElementTheme.assertContrast(theme.getControlBorder(), theme.getFillBlank(),
                "light controlBorder vs fillBlank", 3f);
        // 轨道/底槽墨（Wave3 ⑥ N5/N6）：值=默认公式派生 + 对 fillBlank ≥3:1
        assert theme.getTrackBg().getRGB() == ElementTheme.ensureContrast(
                theme.getBorderLighter(), theme.getFillBlank(), 3f).getRGB()
                : "light trackBg 应等于 ensureContrast 派生值";
        ElementTheme.assertContrast(theme.getTrackBg(), theme.getFillBlank(),
                "light trackBg vs fillBlank", 3f);

        assert theme.getFillBlank().getRGB() == Color.WHITE.getRGB() : "FILL_BLANK should be white";
        assert theme.getFillBase().getRGB() == new Color(0xF5F7FA).getRGB() : "FILL_BASE mismatch";
        assert theme.getFillLight().getRGB() == new Color(0xFAFAFA).getRGB() : "FILL_LIGHT mismatch";
        // 浮层/卡片表面：浅色不覆写、走接口默认 0xFFFFFF（与浅色 fillBlank 等值，零视觉变化）
        assert theme.getOverlaySurface().getRGB() == new Color(0xFFFFFF).getRGB() : "OVERLAY_SURFACE should be white (default)";
        assert theme.getOverlaySurface().getRGB() == theme.getFillBlank().getRGB()
                : "light overlaySurface must equal fillBlank (zero visual change)";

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
        assert theme.getFont("base") != null : "getFont(base) should hit";
        assert theme.getFont("base").equals(theme.getFontBase()) : "getFont(base) should equal getFontBase";

        // 扩展方法 — 未命中返回 null
        assert theme.getColor("nonexistent") == null : "getColor(nonexistent) should return null";
        assert theme.getColor(null) == null : "getColor(null) should return null";
        assert theme.getFont("nonexistent") == null : "getFont(nonexistent) should return null";
        assert theme.getFont(null) == null : "getFont(null) should return null";

        // 派生公式契约：hover=20% 提亮、press=90% 压暗（Radiance 体块感模型，文字/边框 token 不参与）
        Color probe = new Color(0x40, 0x9E, 0xFF);
        assert theme.hoverSurface(probe).equals(ElementTheme.lighten(probe, 0.2f)) : "hoverSurface 契约";
        assert theme.pressSurface(probe).equals(ElementTheme.darken(probe, 0.9f)) : "pressSurface 契约";
        // 体块感派生不得改变文字 token 的可用性：派生后仍应与深色文字保持对比度
        ElementTheme.assertContrast(theme.getTextRegular(), theme.hoverSurface(Color.WHITE), "textRegular on hoverSurface");
        ElementTheme.assertContrast(theme.getTextRegular(), theme.pressSurface(Color.WHITE), "textRegular on pressSurface");

        System.out.println("ElementLightTheme self-check OK");
    }

    /**
     * 自检入口：执行 {@code selfCheck()} 断言全部 token 值与派生契约
     * （用法：{@code java -ea org.swelement.core.theme.ElementLightTheme}）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
