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

    /** 控件边框墨：默认公式 ensureContrast(BORDER_BASE, FILL_BLANK, 3f)——
     *  dark 派生值（borderBase #4C4D4F 对 #141414 仅 2.18:1，向亮派生至 ≈#626365 达标）。 */
    private static final Color CONTROL_BORDER = ElementTheme.ensureContrast(BORDER_BASE, FILL_BLANK, 3f);

    /** 轨道/底槽墨：默认公式 ensureContrast(BORDER_LIGHTER, FILL_BLANK, 3f)——
     *  dark 派生值 ≈#636364（borderLighter #363637 对 #141414 仅 1.53:1）。 */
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
     * @return 主题名称 "element-dark"
     */
    public String getName() {
        return "element-dark";
    }

    // 语义色
    /**
     * 主色 #409EFF（Element 蓝）：主要按钮、链接、聚焦状态的语义色源；
     * 暗色主题沿用浅色值（品牌一致，对窗口底 #141414 已 6.63:1 达 AA）。
     *
     * @return 主色常量（浅暗主题同值）
     */
    public Color getPrimary() { return PRIMARY; }
    /**
     * 成功色 #67C23A：成功提示、完成操作的语义色（沿用浅色值）。
     *
     * @return 成功色常量（浅暗主题同值）
     */
    public Color getSuccess() { return SUCCESS; }
    /**
     * 警告色 #E6A23C：警告提示、需注意操作的语义色（沿用浅色值）。
     *
     * @return 警告色常量（浅暗主题同值）
     */
    public Color getWarning() { return WARNING; }
    /**
     * 危险色 #F56C6C：错误状态、删除等危险操作的语义色（沿用浅色值）；
     * 暗色下红字文本直接用本值（对 #141414 已 6.36:1 达 AA）。
     *
     * @return 危险色常量（浅暗主题同值）
     */
    public Color getDanger() { return DANGER; }
    /**
     * 信息色 #909399：中性信息提示（沿用浅色值）。
     *
     * @return 信息色常量
     */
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
    /**
     * 主文字色 #E5EAF3：标题、重要信息文字（暗色主题最亮层文字）。
     *
     * @return 主文字色常量
     */
    public Color getTextPrimary() { return TEXT_PRIMARY; }
    /**
     * 常规文字色 #CFD3DC：正文内容文字。
     *
     * @return 常规文字色常量
     */
    public Color getTextRegular() { return TEXT_REGULAR; }
    /**
     * 次要文字色 #B0B4BC：辅助说明、时间戳等次要文字；由 EP dark 原值 #A3A6AD
     * 提亮而来（原值在 hoverSurface(fillBlank) 派生面上仅 4.06:1，提亮后 4.76:1 达 AA）。
     *
     * @return 次要文字色常量
     */
    public Color getTextSecondary() { return TEXT_SECONDARY; }
    /**
     * 占位文字色 #8D9095：输入框占位文本（弱化文字，不承担正文对比度义务）。
     *
     * @return 占位文字色常量
     */
    public Color getTextPlaceholder() { return TEXT_PLACEHOLDER; }
    /**
     * 禁用文字色 #8D9095：禁用状态文字（与占位同档弱化，口径同浅色主题）。
     *
     * @return 禁用文字色常量
     */
    public Color getTextDisabled() { return TEXT_DISABLED; }

    // 边框色
    /**
     * 基础边框色 #4C4D4F：输入框、卡片等常规描边（暗色下比窗口底亮一档）。
     *
     * @return 基础边框色常量
     */
    public Color getBorderBase() { return BORDER_BASE; }
    /**
     * 浅色边框 #414243：分割线、次级边框。
     *
     * @return 浅色边框色常量
     */
    public Color getBorderLight() { return BORDER_LIGHT; }
    /**
     * 更浅边框 #363637：极淡分割线、背景性描边。
     *
     * @return 更浅边框色常量
     */
    public Color getBorderLighter() { return BORDER_LIGHTER; }

    // 填充色
    /**
     * 空白填充（窗口底）#141414：页面背景，也是暗色对比度校准基准底。
     *
     * @return 空白填充色常量
     */
    public Color getFillBlank() { return FILL_BLANK; }
    /**
     * 基础填充 #303030：表格斑马纹、次级背景。
     *
     * @return 基础填充色常量
     */
    public Color getFillBase() { return FILL_BASE; }
    /**
     * 浅色填充 #262727：悬停、选中状态的弱化底色（暗色语义下为「提亮」而非变白）。
     *
     * @return 浅色填充色常量
     */
    public Color getFillLight() { return FILL_LIGHT; }

    /**
     * 浮层/卡片表面色：覆写提亮一级（#262727）。
     * <p>与 {@link #getFillLight()} 同源——Element Plus 暗色弹层标准色，
     * 使浮层（对话框/抽屉/气泡/下拉弹层/暗色卡片）与窗口底（#141414）分层可辨。
     */
    public Color getOverlaySurface() { return OVERLAY_SURFACE; }

    // 圆角
    /**
     * 小圆角 2px：标签、徽章等小尺寸组件（与浅色主题一致，圆角不随明暗变化）。
     *
     * @return 2（px）
     */
    public int getRadiusSmall() { return RADIUS_SMALL; }
    /**
     * 基础圆角 4px：按钮、输入框等常规组件（与浅色主题一致）。
     *
     * @return 4（px）
     */
    public int getRadiusBase() { return RADIUS_BASE; }
    /**
     * 大圆角 8px：卡片、弹窗等大尺寸组件（与浅色主题一致）。
     *
     * @return 8（px）
     */
    public int getRadiusLarge() { return RADIUS_LARGE; }

    // 字体
    /**
     * 小号字体 14px PLAIN：辅助/说明文字（与浅色主题一致，字号不随明暗变化）。
     *
     * @return 小号字体常量（CJK 回退族）
     */
    public Font getFontSmall() { return FONT_SMALL; }
    /**
     * 基础字体 16px PLAIN：正文文字（与浅色主题一致）。
     *
     * @return 基础字体常量（CJK 回退族）
     */
    public Font getFontBase() { return FONT_BASE; }
    /**
     * 大号字体 18px PLAIN：标题文字（与浅色主题一致）。
     *
     * @return 大号字体常量（CJK 回退族）
     */
    public Font getFontLarge() { return FONT_LARGE; }

    // 派生 token 覆写（static final 字段；值与接口默认公式逐位一致，ThemeManager.selfCheck 锚定）
    /**
     * 主色淡染填充面（map token）：dark 分支——α18 主色半透明（调用方叠加在自身
     * 底色上）；static final 覆写，值与接口默认公式逐位一致。
     *
     * @return 主色淡染填充常量（α18 半透明主色）
     */
    @Override
    public Color getPrimaryFillTint() { return PRIMARY_FILL_TINT; }
    /**
     * 主色淡染描边（map token）：dark 分支——α60 主色对 fillBase 合成的不透明
     * 淡染（不透明保证可作 lerp 终点不消失）；static final 覆写，值逐位一致。
     *
     * @return 主色淡染描边常量（不透明合成色）
     */
    @Override
    public Color getPrimaryBorderTint() { return PRIMARY_BORDER_TINT; }
    /**
     * 主色深文字变体（map token）：dark 分支——ensureContrast(primary, fillBlank, 4.5)
     * 派生；dark primary 对 #141414 已 6.63:1 达标故原样返回。
     *
     * @return 主色深文字常量（= primary）
     */
    @Override
    public Color getPrimaryTextDeep() { return PRIMARY_TEXT_DEEP; }
    /**
     * 深色 tooltip 表面 #303133：明暗主题同取深底（Element 惯例，非主题跟随）。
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
     * 控件边框墨（Wave3 ⑥）：默认公式派生值——borderBase {@code #4C4D4F} 对
     * fillBlank {@code #141414} 仅 2.18:1 不达 1.4.11（≥3:1），向亮派生至 ≈{@code #626365}
     * 达标；static final 覆写，值与接口默认公式逐位一致。
     *
     * @return 控件边框墨常量（对 fillBlank ≥3:1）
     */
    @Override
    public Color getControlBorder() { return CONTROL_BORDER; }
    /**
     * 轨道/底槽墨（Wave3 ⑥）：默认公式派生值——borderLighter {@code #363637} 对
     * fillBlank {@code #141414} 仅 1.53:1 不达 1.4.11（≥3:1），向亮派生至 ≈{@code #636364}
     * （3.07:1）；static final 覆写，值与接口默认公式逐位一致。
     *
     * @return 轨道/底槽墨常量（对 fillBlank ≥3:1）
     */
    @Override
    public Color getTrackBg() { return TRACK_BG; }

    // hover/press 表面派生（值键 LRU 缓存，公式同接口默认：hover=lighten 20%、press=darken 90%）
    /**
     * 悬停态表面派生：lighten(surface, 0.2f) 向亮 20%——dark 语义即 Radiance 的
     * surfaceBright 叠加（暗底上「提亮」体块感）；按 ARGB 值键 LRU 缓存
     * （上限 32，paint 期同面重复派生免分配），结果与接口默认公式逐位一致。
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
     * 按下态表面派生：darken(surface, 0.9f) 等比压暗 10%（Radiance surfaceDim
     * 叠加语义）；值键 LRU 缓存机制同 {@link #hoverSurface}，结果逐位一致。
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
        // B2 修复：改走实例 getter——子类覆写 getter 后 getColor 同步生效（反馈 B2 脱钩问题根治）
        if ("primary".equals(key)) return getPrimary();
        if ("success".equals(key)) return getSuccess();
        if ("warning".equals(key)) return getWarning();
        if ("danger".equals(key)) return getDanger();
        if ("info".equals(key)) return getInfo();
        if ("textPrimary".equals(key)) return getTextPrimary();
        if ("textRegular".equals(key)) return getTextRegular();
        if ("textSecondary".equals(key)) return getTextSecondary();
        if ("textPlaceholder".equals(key)) return getTextPlaceholder();
        if ("textDisabled".equals(key)) return getTextDisabled();
        if ("borderBase".equals(key)) return getBorderBase();
        if ("borderLight".equals(key)) return getBorderLight();
        if ("borderLighter".equals(key)) return getBorderLighter();
        if ("fillBlank".equals(key)) return getFillBlank();
        if ("fillBase".equals(key)) return getFillBase();
        if ("fillLight".equals(key)) return getFillLight();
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
        // 控件边框墨（Wave3 ⑥ 1.4.11 修复）：值=默认公式派生（常量锚定与派生互证）+
        // 对 fillBlank ≥3:1 断言；borderBase 原值 2.18:1 是本 token 存在的理由
        assert theme.getControlBorder().getRGB() == ElementTheme.ensureContrast(
                theme.getBorderBase(), theme.getFillBlank(), 3f).getRGB()
                : "dark controlBorder 应等于 ensureContrast 派生值";
        assert theme.getControlBorder().getRGB() != theme.getBorderBase().getRGB()
                : "dark controlBorder 必须亮于 borderBase（borderBase 对 #141414 2.18:1 不达标）";
        ElementTheme.assertContrast(theme.getControlBorder(), theme.getFillBlank(),
                "dark controlBorder vs fillBlank", 3f);
        // 轨道/底槽墨（Wave3 ⑥ N5/N6）：值=默认公式派生 + 对 fillBlank ≥3:1
        assert theme.getTrackBg().getRGB() == ElementTheme.ensureContrast(
                theme.getBorderLighter(), theme.getFillBlank(), 3f).getRGB()
                : "dark trackBg 应等于 ensureContrast 派生值";
        ElementTheme.assertContrast(theme.getTrackBg(), theme.getFillBlank(),
                "dark trackBg vs fillBlank", 3f);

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

    /**
     * 自检入口：执行 {@code selfCheck()} 断言全部 token 值与
     * 全状态对比度矩阵（用法：{@code java -ea org.swelement.core.theme.ElementDarkTheme}）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
