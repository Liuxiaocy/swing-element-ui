package org.swelement.core.theme;

import java.awt.Color;
import java.awt.Font;

/**
 * 主题接口，定义 Swing 组件库的视觉样式规范。
 * <p>
 * 所有主题必须实现此接口，提供语义色、文字色、边框色、填充色、圆角和字体等设计 token。
 * 组件通过 {@link ThemeManager} 获取当前主题实例来应用样式。
 * </p>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * Theme theme = ThemeManager.getCurrent();
 * Color primaryColor = theme.getPrimary();
 * int radius = theme.getRadiusBase();
 * }</pre>
 *
 * <h3>设计要点</h3>
 * <ul>
 *   <li>语义色（Primary/Success/Warning/Danger/Info）用于组件状态和反馈</li>
 *   <li>文字色分五个层级：Primary、Regular、Secondary、Placeholder、Disabled</li>
 *   <li>边框色和填充色提供视觉层次</li>
 *   <li>扩展方法支持动态查询非预定义的设计 token</li>
 *   <li>派生 token 的 default 实现是语义源与自定义主题回退；两个内置主题以
 *       {@code static final} 字段覆写（构造期一次派生，paint 期取值零分配，perf 2026-09-29，
 *       值与 default 公式逐位一致，ThemeManager.selfCheck 双锚定）</li>
 * </ul>
 */
public interface Theme {

    /**
     * 获取主题名称，用于主题注册和切换。
     *
     * @return 主题唯一标识名称
     */
    String getName();

    // 语义色

    /**
     * 获取主色调，用于主要按钮、链接、聚焦状态等。
     *
     * @return 主色
     */
    Color getPrimary();

    /**
     * 获取成功色，用于成功状态提示、完成操作等。
     *
     * @return 成功色
     */
    Color getSuccess();

    /**
     * 获取警告色，用于警告状态提示、需注意操作等。
     *
     * @return 警告色
     */
    Color getWarning();

    /**
     * 获取危险色，用于错误状态、删除操作、危险提示等。
     *
     * @return 危险色
     */
    Color getDanger();

    /**
     * 获取危险文字色（"红字文本"语义）：以 danger 色系直接作正文文字时的专用 token，
     * 用于表单校验错误提示等场景。
     * <p>
     * 默认实现按 WCAG AA（≥4.5:1）对当前底色自动派生：
     * {@code ElementTheme.ensureContrast(getDanger(), getFillBlank(), 4.5f)}。浅色语义下
     * danger {@code #F56C6C} 对白底仅约 2.90:1，作正文不达 AA，故向黑混合至派生网格
     * （每步 2.5%）最浅合格值 {@code #BE5454}（实测 4.58:1，视觉变化已记录 CHANGELOG）；
     * 暗色主题 danger 对 {@code #141414} 已 6.36:1 达标，
     * 故 {@link ElementDarkTheme} 覆写为直接返回 {@link #getDanger()}。
     * <p>
     * 注意：danger 作底色（按钮/徽章）或边框（无效标记）等非"红字文本"用途
     * 仍用 {@link #getDanger()}，不受本 token 影响。
     *
     * @return 危险文字色（默认按 AA 对 fillBlank 派生的深化 danger）
     */
    default Color getDangerText() {
        return org.swelement.core.ElementTheme.ensureContrast(getDanger(), getFillBlank(), 4.5f);
    }

    /**
     * 主色淡染填充面（map token，AntD primary-light-9 对应物）。
     * <p>light = 历史字面值 #ECF5FF（组件迁移渲染逐位不变）；dark = α18 主色半透明
     * （调用方叠加在自身底色上，与既有 dark 渲染一致）。AstButton 文字按钮
     * hover 淡染/对比参照面、AstMenu active 填充 light 分支共用。
     *
     * @return 主色淡染填充
     */
    default Color getPrimaryFillTint() {
        if (isDark()) {
            Color p = getPrimary();
            return new Color(p.getRed(), p.getGreen(), p.getBlue(), 18);
        }
        return new Color(0xEC, 0xF5, 0xFF);
    }

    /**
     * 主色淡染描边（map token，AntD primary-light-5 对应物）。
     * <p>light = 历史字面值 #C6E2FF；dark = α60 主色对 fillBase 合成的<b>不透明</b>
     * 淡染（旧实现 dark 下直用 light 字面值成刺眼浅蓝；不透明保证可作 lerp 终点不消失）。
     *
     * @return 主色淡染描边
     */
    default Color getPrimaryBorderTint() {
        if (isDark()) {
            Color p = getPrimary();
            return org.swelement.core.ElementTheme.composite(
                    new Color(p.getRed(), p.getGreen(), p.getBlue(), 60), getFillBase());
        }
        return new Color(0xC6, 0xE2, 0xFF);
    }

    /**
     * 主色深文字变体（map token）：原生 primary 在 light 白底仅 2.78:1，文字场景需深化。
     * <p>light = 历史字面值 #1D6FB5；dark = {@code ensureContrast(primary, fillBlank, 4.5)}
     * （dark primary 本达标则原样返回）。AstCloseButton hover 墨共用。
     *
     * @return 主色深文字变体
     */
    default Color getPrimaryTextDeep() {
        if (isDark()) {
            return org.swelement.core.ElementTheme.ensureContrast(getPrimary(), getFillBlank(), 4.5f);
        }
        return new Color(0x1D, 0x6F, 0xB5);
    }

    /**
     * 常态阴影基础 alpha（阴影 token，sm 档：AntD boxShadow 第一级对应物）。
     * <p>历史字面值 30——AstCard ALWAYS 自绘阴影 baseAlpha 原值入 token（视觉轮
     * 2026-09-28 单源化，渲染逐位不变）。档位规范见
     * {@code docs/superpowers/specs/component-design-guidelines.md}「阴影现状与目标档位」节：
     * sm=卡片常态（AstCard ALWAYS）、md=悬浮（AstCard HOVER）、lg=弹层（PopupShadow
     * 分层烘焙参数，实现独立、不经本 token）。全主题统一值，主题不应覆写；
     * ThemeManager.selfCheck 双主题回归钉锚定字面值。
     *
     * @return 常态阴影基础 alpha（30）
     */
    default int getShadowAlphaSm() { return 30; }

    /**
     * 悬浮阴影基础 alpha（阴影 token，md 档：AntD boxShadow 第二级对应物）。
     * <p>历史字面值 52——AstCard HOVER 自绘阴影 baseAlpha 原值入 token（视觉轮
     * 2026-09-28 单源化，渲染逐位不变）。档位说明见 {@link #getShadowAlphaSm()}。
     * 全主题统一值，主题不应覆写；ThemeManager.selfCheck 双主题回归钉锚定字面值。
     *
     * @return 悬浮阴影基础 alpha（52）
     */
    default int getShadowAlphaMd() { return 52; }

    /**
     * 深色 tooltip 表面（Effect.DARK 专用）：明暗主题同取深底——AntD dark tooltip 惯例
     * （light 主题下用深底是有意的样式选择而非主题跟随）。light=#303133 历史字面值。
     *
     * @return 深色 tooltip 表面
     */
    default Color getTooltipDarkBg() { return new Color(0x30, 0x31, 0x33); }

    /**
     * 深色 tooltip 文字：白对 #303133 ≈ 12.6:1（AA 富余）。
     *
     * @return 深色 tooltip 文字
     */
    default Color getTooltipDarkFg() { return Color.WHITE; }

    /**
     * 链接色（AntD colorLink 对应物，审核 §三.2 补缺）：默认 primary（Element 惯例
     * 链接与主色同源），主题可覆写为独立链接色。文字场景使用，对比度须达 AA
     * （light primary 对白底 2.78:1 不达标——链接文字应配 {@link #getLinkHover()}
     * 场景或经 ensureContrast 派生，参照 textStyleFg 口径；dark primary 6.63:1 已达标）。
     *
     * @return 链接色
     */
    default Color getLink() { return getPrimary(); }

    /**
     * 链接 hover 色：默认 primaryTextDeep（light=#1d6fb5，白底 5.0:1）。
     *
     * @return 链接 hover 色
     */
    default Color getLinkHover() { return getPrimaryTextDeep(); }

    /**
     * 获取信息色，用于信息提示、中性状态等。
     *
     * @return 信息色
     
     * 适用面：浅色下该值针对 fillBlank 底校准 AA；若绘制在 fillBase 等更亮底上需另行校验。
*/
    Color getInfo();

    // 文字色

    /**
     * 获取主文字色，用于标题、重要信息等。
     *
     * @return 主文字色
     */
    Color getTextPrimary();

    /**
     * 获取常规文字色，用于正文内容。
     *
     * @return 常规文字色
     */
    Color getTextRegular();

    /**
     * 获取次要文字色，用于辅助说明、时间戳等。
     *
     * @return 次要文字色
     */
    Color getTextSecondary();

    /**
     * 获取占位文字色，用于输入框占位文本等。
     *
     * @return 占位文字色
     */
    Color getTextPlaceholder();

    /**
     * 获取禁用文字色，用于禁用状态的文本。
     *
     * @return 禁用文字色
     */
    Color getTextDisabled();

    // 边框色

    /**
     * 获取基础边框色，用于常规边框。
     *
     * @return 基础边框色
     */
    Color getBorderBase();

    /**
     * 获取浅色边框色，用于分割线、次级边框等。
     *
     * @return 浅色边框色
     */
    Color getBorderLight();

    /**
     * 获取更浅边框色，用于极淡分割线、背景边框等。
     *
     * @return 更浅边框色
     */
    Color getBorderLighter();

    // 填充色

    /**
     * 获取空白填充色，用于卡片、弹窗等背景。
     *
     * @return 空白填充色
     */
    Color getFillBlank();

    /**
     * 获取基础填充色，用于表格斑马纹、次级背景等。
     *
     * @return 基础填充色
     */
    Color getFillBase();

    /**
     * 获取浅色填充色，用于悬停状态、选中状态等。
     *
     * @return 浅色填充色
     */
    Color getFillLight();

    /**
     * 浮层/卡片表面色：浮在页面之上的表面（对话框、抽屉、气泡、下拉弹层、暗色卡片）。
     * <p>light = 0xFFFFFF（与浅色 fillBlank 等值，零视觉变化）；dark = 0x262727（提亮一级，
     * Element Plus 暗色弹层标准色，与 {@link #getFillLight()} 同源）。
     *
     * @return 浮层/卡片表面色
     */
    default Color getOverlaySurface() { return new Color(0xFFFFFF); }

    // 圆角

    /**
     * 获取小圆角值，用于小尺寸组件如标签、徽章等。
     *
     * @return 小圆角像素值
     */
    int getRadiusSmall();

    /**
     * 获取基础圆角值，用于常规按钮、输入框等。
     *
     * @return 基础圆角像素值
     */
    int getRadiusBase();

    /**
     * 获取大圆角值，用于卡片、弹窗等大尺寸组件。
     *
     * @return 大圆角像素值
     */
    int getRadiusLarge();

    // 字体

    /**
     * 获取小号字体，用于辅助文字、说明文字等。
     *
     * @return 小号字体
     */
    Font getFontSmall();

    /**
     * 获取基础字体，用于正文内容。
     *
     * @return 基础字体
     */
    Font getFontBase();

    /**
     * 获取大号字体，用于标题、强调文字等。
     *
     * @return 大号字体
     */
    Font getFontLarge();

    // 排版预设（default 派生方法，基于三档字体的语义组合；主题可覆写）

    /**
     * 主标题字体：页面主标题、弹窗标题。
     * <p>
     * 默认派生自 {@link #getFontLarge()}（18px 档），字号来源唯一，
     * 跟随 large 档本色（PLAIN），不在此层二次加粗。
     *
     * @return 主标题字体
     */
    default Font getFontTitle() { return getFontLarge(); }

    /**
     * 副标题字体：区块标题、卡片标题、表单分组标题。
     * <p>
     * 默认派生自 {@link #getFontBase()} 加粗（{@code deriveFont(Font.BOLD)}，16px 档），
     * 与正文同字号、靠字重区分层级。字重约定：BOLD。
     *
     * @return 副标题字体（基础字号 + 加粗）
     */
    default Font getFontSubtitle() { return getFontBase().deriveFont(Font.BOLD); }

    /**
     * 正文字体：主体内容、输入控件文字、列表行。
     * <p>
     * 默认等于 {@link #getFontBase()}（16px 档）。字重约定：PLAIN，
     * 需要强调时改用 {@link #getFontSubtitle()} 而非就地加粗。
     *
     * @return 正文字体
     */
    default Font getFontBody() { return getFontBase(); }

    /**
     * 辅助/说明字体：辅助说明文字、时间戳、占位提示、脚注。
     * <p>
     * 默认等于 {@link #getFontSmall()}（14px 档）。字重约定：PLAIN。
     *
     * @return 辅助/说明字体
     */
    default Font getFontCaption() { return getFontSmall(); }

    // 动画时长 token（与排版/间距预设同构：语义档聚合具体毫秒值，全主题统一、不随明暗变化）：
    //   fast 150ms —— hover/微反馈（hover 高亮、按下、勾选填充、箭头/清空淡入等瞬时交互反馈）；
    //   base 220ms —— 展开/入场/状态切换（弹层开关、指示器滑动、焦点描边、内容切换、抽屉推入）；
    //   slow 300ms —— 页面级滑移/大幅过渡（轮播滑动、开关滑块、告警入场、数字滚动、进度填充）。
    // 缓动约定在组件注册处声明（hover/状态类 easeInOut，入场类 easeOut）；
    // 例外保留：spinner/循环类动画为周期（spin/load），不是过渡时长，不归档。

    /**
     * 动画快档 150ms：hover/微反馈类过渡。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getAnimFast()}（语义）→ 150ms。
     *
     * @return 快档时长（毫秒）
     */
    default int getAnimFast() { return 150; }

    /**
     * 动画基准档 220ms：展开/入场/状态切换类过渡。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getAnimBase()}（语义）→ 220ms。
     *
     * @return 基准档时长（毫秒）
     */
    default int getAnimBase() { return 220; }

    /**
     * 动画慢档 300ms：页面级滑移/大幅过渡。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getAnimSlow()}（语义）→ 300ms。
     * <p>弹层等「从容感」节奏（300ms 级）即落在本档。
     *
     * @return 慢档时长（毫秒）
     */
    default int getAnimSlow() { return 300; }

    /**
     * 动画画入档 600ms：√/× 状态图标的两段式形变（圆环扫入 + 符号画入）。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getAnimDrawIn()}（语义）→ 600ms。
     * <p>两段式形变在 500..650ms 才具可读性（220ms 一闪而过——批六十九二期用户反馈）。
     *
     * @return 画入档时长（毫秒）
     */
    default int getAnimDrawIn() { return 600; }

    /**
     * 行变更闪示时长（N2-2 · 2026-10-26）：监控看板 setRows 差异行渐隐闪示的窗口期。
     * default method——两内置主题零改动继承（getAnimDrawIn 同款先例）。
     */
    default int getRowFlashMs() { return 2000; }

    // 交互延迟 token 族（2026-10-23 高级交互 I4）：延迟不是动画——进出场「等一会再出现」的
    // 等待期，与过渡时长（getAnim* 档）正交，独立成族。全主题统一、不随明暗变化。
    // 组件级覆盖走各组件 setDelay API（如 AstTooltip.setShowDelay），token 是默认口径。

    /**
     * Tooltip 显示延迟 300ms：悬停后等一会再出现，避免扫过即闪。
     * <p>语义层 token（用途命名，全主题统一）。三层映射：{@code getDelayTooltipShow()}（语义）→ 300ms。
     *
     * @return Tooltip 显示延迟（毫秒）
     */
    default int getDelayTooltipShow() { return 300; }

    /**
     * Popover hover 显示延迟 200ms：hover 触发模式的显示等待期。
     * <p>三层映射：{@code getDelayPopoverShow()}（语义）→ 200ms。
     *
     * @return Popover 显示延迟（毫秒）
     */
    default int getDelayPopoverShow() { return 200; }

    /**
     * Popover hover 隐藏延迟 120ms：移出后的 grace 期（弹层内重入顺延）。
     * <p>三层映射：{@code getDelayPopoverHide()}（语义）→ 120ms。
     *
     * @return Popover 隐藏延迟（毫秒）
     */
    default int getDelayPopoverHide() { return 120; }

    /**
     * 子菜单 hover 展开延迟 300ms：横向菜单子级不即点即开，防扫过误开。
     * <p>三层映射：{@code getDelayMenuOpen()}（语义）→ 300ms。
     *
     * @return 子菜单展开延迟（毫秒）
     */
    default int getDelayMenuOpen() { return 300; }

    /**
     * 搜索类输入统一去抖 200ms：连续键入只在停顿后触发一次过滤。
     * <p>三层映射：{@code getDelayDebounce()}（语义）→ 200ms。
     *
     * @return 去抖窗口（毫秒）
     */
    default int getDelayDebounce() { return 200; }

    /**
     * 焦点环颜色：键盘焦点可见性指示（focus-visible）的唯一取色口。
     * <p>语义层 token（用途命名）——默认委托 {@link #getPrimaryTextDeep()}（主色深文字变体，
     * light=#1d6fb5 对白底约 5.3:1，满足非文字部件 WCAG 1.4.11 的 3:1 且从严）。
     * 组件禁止直写字面值或绕过本 token 取 primary 原色（#409EFF 对白底 ≈2.77:1 不达 1.4.11）。
     *
     * @return 焦点环颜色
     */
    default Color getFocusRing() { return getPrimaryTextDeep(); }

    /**
     * 控件边框墨（语义层 token，用途命名，Wave3 ⑥ 2026-11-10）：交互控件默认边框的
     * 唯一取色口——输入族/选择器族默认边框、复选/单选（含按钮样式）未选环、色块描边等
     * WCAG 1.4.11「适用面」的控件边界图形（AstSegmented 分段外框参照面为 fillLight，
     * 不归本 token——各组件按实际相邻面派生）。
     * <p>
     * 默认公式 {@code ElementTheme.ensureContrast(getBorderBase(), getFillBlank(), 3f)}
     * （AstRate.emptyStarInk / AstWaferMap 网格同款派生先例）：light 下 borderBase
     * {@code #DCDFE6} 对白底仅 1.33:1，向黑派生至 ≈{@code #8F9196}（3.15:1，仍是
     * "浅灰描边"观感）；dark 下 borderBase {@code #4C4D4F} 对 {@code #141414} 仅 2.18:1，
     * 向亮派生至 ≈{@code #626365} 达标。装饰性边框（浮层描边、容器装饰边等）仍直用
     * borderBase/Light/Lighter，不受本 token 影响。
     * <p>
     * 派生 token：两个内置主题以 static final 字段覆写（构造期一次派生，paint 期取值
     * 零分配，值与默认公式逐位一致，ThemeManager.selfCheck 双锚定）。
     *
     * @return 控件边框墨（对 fillBlank ≥3:1，1.4.11 非文字对比）
     */
    default Color getControlBorder() {
        return org.swelement.core.ElementTheme.ensureContrast(getBorderBase(), getFillBlank(), 3f);
    }

    /**
     * 轨道/底槽墨（语义层 token，用途命名，Wave3 ⑥ 2026-11-10）：滑轨未选段、进度条
     * 底槽、环形进度轨道等「量程图形载体」的唯一取色口——交互范围的图形边界，
     * WCAG 1.4.11 适用面。
     * <p>
     * 默认公式 {@code ElementTheme.ensureContrast(getBorderLighter(), getFillBlank(), 3f)}：
     * light 下 borderLighter {@code #EBEEF5} 对白底仅 1.16:1，向黑派生至 ≈{@code #939599}
     * （3.00:1，仍是"浅灰底槽"观感）；dark 下 borderLighter {@code #363637} 对
     * {@code #141414} 仅 1.53:1，向亮派生至 ≈{@code #636364}（3.07:1）。
     * 轨道族消费方（Slider 未选轨/Progress 底槽/Circular 轨道/箱线图须线/SPC 副图轴线）
     * 直取本 token；滑块/滚动条把手等对 fillBase 参照的件不归本 token（各组件按实际
     * 相邻面派生）。
     * <p>
     * 派生 token：两个内置主题以 static final 字段覆写（ThemeManager.selfCheck 双锚定）。
     *
     * @return 轨道/底槽墨（对 fillBlank ≥3:1，1.4.11 非文字对比）
     */
    default Color getTrackBg() {
        return org.swelement.core.ElementTheme.ensureContrast(getBorderLighter(), getFillBlank(), 3f);
    }

    /**
     * 进度族轨道（2026-11-28 用户裁定「统一提亮」）：进度条/进度环/滑块未选轨的底槽浅灰。
     * <p>与 {@link #getTrackBg()} 分离：后者同时供箱线图须值线/SPC 副图轴线等<b>线图形</b>取色，
     * 需要对页面底 ≥3:1；进度族换浅灰底槽（Element 同款观感）后填充用 primary 原色，
     * fill-vs-track 契约为 ≥2:1（guidelines §对比度「进度填充对轨道」豁免）。
     * 默认实现给中性浅灰（light ≈ #EBEEF5 / dark 取 fillBase 同系深灰）。</p>
     *
     * @return 进度族轨道底槽色
     */
    default Color getProgressTrack() {
        return isDark() ? new Color(0x41, 0x42, 0x43) : new Color(0xEB, 0xEE, 0xF5);
    }

    // 间距 token 体系（三层架构，见 .agents/skills/design-tokens-structure 与
    // component-design-guidelines「间距与排版 token」；默认实现，主题禁止覆写为栅格外取值）：
    //   尺码层（primitive 原始值族）—— getSpaceXs..Xxl：上下文无关的 4/8pt 栅格取值，
    //       Airbnb 式克制集（6 档），只被语义层引用或例外场景（须说明理由），组件不得直接消费；
    //   语义层（semantic 用途命名）—— getSpaceInline/Element/Group/Section：只引用尺码层
    //       （semantic → primitive，禁止语义引用语义），是组件消费间距的主入口，
    //       语义名不得泄露视觉信息（禁止 "24px" 式命名）；
    //   组件级（component）—— 暂不设 Theme 方法，以组件内常量 + 注释承载（引用语义层）。
    // 全主题统一值、不随明暗变化：4/8pt 栅格对齐。
    // 语义层级由小到大：inline < element < group < section，间距差异本身承载信息架构
    //（邻近法则：组内间距 ≤ 组间间距的 50%，见 component-design-guidelines「间距与排版 token」）。

    /**
     * 极小间距 4px：图标与文字间隙、紧凑元素微调。
     *
     * @return 4
     */
    default int getSpaceXs() { return 4; }

    /**
     * 小间距 8px：组内元素间距（标签与输入框、按钮组内部等同一语义组的元素之间）。
     *
     * @return 8
     */
    default int getSpaceSm() { return 8; }

    /**
     * 中间距 16px：组件内边距基准（卡片/弹窗/面板内边距的下限基准）。
     *
     * @return 16
     */
    default int getSpaceMd() { return 16; }

    /**
     * 大间距 24px：组间间距（表单两组之间、卡片与卡片之间）。
     *
     * @return 24
     */
    default int getSpaceLg() { return 24; }

    /**
     * 特大间距 32px：区块间距（页面内相邻大区块之间）。
     *
     * @return 32
     */
    default int getSpaceXl() { return 32; }

    /**
     * 超大间距 48px：区块分隔（表单区块、页面一级分区之间的分隔留白）。
     *
     * @return 48
     */
    default int getSpaceXxl() { return 48; }

    // 语义间距层（default 派生方法）：用途命名、只引用尺码层，组件消费间距的主入口。
    // 与排版预设（getFontTitle 等）同构：语义层聚合尺码层，调用方不再感知具体档位。

    /**
     * 行内间距：同一语义组内紧邻元素之间的留白——标签与输入框、图标与文字等
     * 「一眼读为一组」的元素间距。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getSpaceInline()}（语义）→ {@link #getSpaceSm()}（尺码层）→ 8px。
     *
     * @return 行内间距（px）
     */
    default int getSpaceInline() { return getSpaceSm(); }

    /**
     * 元素内边距基准：组件内容与自身边缘之间的留白——按钮、卡片、输入框等
     * 组件内边距的下限基准，组件级内边距常量应引用本 token 派生。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getSpaceElement()}（语义）→ {@link #getSpaceMd()}（尺码层）→ 16px。
     *
     * @return 元素内边距基准（px）
     */
    default int getSpaceElement() { return getSpaceMd(); }

    /**
     * 组间间距：语义组与语义组之间的留白——表单字段与字段、组与组之间。
     * <p>邻近法则：组间间距应 ≥ 2 × 组内间距（{@link #getSpaceInline()}），
     * 让间距差异本身承载「哪些信息是一起的」。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getSpaceGroup()}（语义）→ {@link #getSpaceLg()}（尺码层）→ 24px。
     *
     * @return 组间间距（px）
     */
    default int getSpaceGroup() { return getSpaceLg(); }

    /**
     * 区块间距：大区块与大区块之间的分隔留白——表单区块之间、页面一级分区之间。
     * <p>邻近法则：区块间距应 ≥ 2 × 组间间距（{@link #getSpaceGroup()}）。
     * <p>语义层 token（用途命名，全主题统一，不随明暗变化）。
     * 三层映射：{@code getSpaceSection()}（语义）→ {@link #getSpaceXxl()}（尺码层）→ 48px。
     *
     * @return 区块间距（px）
     */
    default int getSpaceSection() { return getSpaceXxl(); }

    // ==================== 控件高度（确定性律 2） ====================

    /**
     * 控件高度唯一来源：三档 40/32/28，全主题唯一，无任何主题覆写。
     * <p>组件档位数组（SIZE_HEIGHT 等）应逐步迁移为读本方法（spec T11）；
     * Mac 主题已确认退役（spec §12），不存在过渡期双轨。
     *
     * @param tier 尺寸档位，不能为 null（终审 M-6：入参防御）
     * @return 档位对应控件高度（px）
     * @throws NullPointerException 当 {@code tier} 为 null 时
     */
    default int getControlHeight(SizeTier tier) {
        java.util.Objects.requireNonNull(tier, "size tier must not be null");
        // W3-2 密度档挂接：DEFAULT 档 Density.height 返回 40/32/28——与历史字面值逐位一致（零漂移）
        return ThemeManager.getDensity().height(tier);
    }

    /**
     * 控件垂直内边距（按钮、输入框等上下留白），默认 8px。
     * <p>T3 备注：取值已与 {@link #getSpaceSm()} 一致（8），待后续按钮/输入框试点时一并
     * 正式迁移到间距 token 体系，此处暂保留独立语义名。</p>
     *
     * @return 控件垂直内边距（px）
     */
    default int getControlVPad() { return 8; }

    /**
     * 控件水平内边距（按钮、输入框等左右留白）。
     *
     * @return 控件水平内边距（px）
     * @deprecated 语义与 {@link #getSpaceMd()}（组件内边距基准）重叠，T3 起迁移到间距
     *             token 体系（14→16；全库无调用方，零视觉影响）。新代码请直接用 getSpaceMd()。
     */
    @Deprecated
    default int getControlHPad() { return getSpaceMd(); }

    /**
     * 图标与文字间距。
     *
     * @return 图标文字间距（px）
     * @deprecated 语义与 {@link #getSpaceXs()}（极小间距：图标与文字间隙）完全重叠，T3 起
     *             迁移到间距 token 体系（6→4；全库无调用方，零视觉影响）。新代码请直接用 getSpaceXs()。
     */
    @Deprecated
    default int getIconTextGap() { return getSpaceXs(); }

    // 扩展方法

    /**
     * 根据键名获取颜色值，支持动态查询非预定义的设计 token。
     *
     * @param key 颜色键名，如 "primary"、"textPrimary" 等
     * @return 对应的颜色值，未命中时返回 null
     */
    Color getColor(String key);

    /**
     * 根据键名获取字体，支持动态查询非预定义的设计 token。
     *
     * @param key 字体键名，如 "small"、"base"、"large" 等
     * @return 对应的字体，未命中时返回 null
     */
    Font getFont(String key);

    // 状态派生（体块感公式）

    /**
     * 是否为深色主题。
     * <p>
     * 组件内部的状态派生公式（如按钮 plain 系列的 hover/active 背景）在浅色主题下向白提亮、
     * 在深色主题下应向暗基面派生，通过本标记分支。默认 false（浅色语义）。
     *
     * @return 深色主题返回 true，浅色主题返回 false
     */
    default boolean isDark() {
        return false;
    }

    /**
     * 未选中表面色的悬停态：向亮提携 20%（Radiance 体块感模型）。
     * <p>仅改变"体块感"；文字（onContainer）与边框（outline）token 不参与派生，
     * 文字对比度不受 hover 影响。dark 主题可覆写为向暗插值。
     *
     * @param surface 表面基准色
     * @return 悬停态表面色
     */
    default Color hoverSurface(Color surface) {
        return org.swelement.core.ElementTheme.lighten(surface, 0.2f);
    }

    /**
     * 未选中表面色的按下态：等比压暗 10%（factor 0.9 = 保留 90% 通道值，即压暗 10%）。
     * <p>体块感公式的暗向操作；dark 主题可覆写。
     *
     * @param surface 表面基准色
     * @return 按下态表面色
     */
    default Color pressSurface(Color surface) {
        return org.swelement.core.ElementTheme.darken(surface, 0.9f);
    }
}
