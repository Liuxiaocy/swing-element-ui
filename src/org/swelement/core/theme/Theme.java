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
     * 获取信息色，用于信息提示、中性状态等。
     *
     * @return 信息色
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
     * 默认派生自 {@link #getFontLarge()}（18px 档），字号来源唯一。
     * 字重约定：跟随 large 档本色（Element 系 PLAIN、Mac 系 BOLD），
     * 不在此层二次加粗，保证各风格主题的主标题气质一致。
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

    // 间距 token（语义间距体系，默认实现，主题禁止覆写为栅格外取值）
    // 全主题统一值、不随明暗变化：4/8pt 栅格对齐、Airbnb 式克制集（6 档）。
    // 语义层级由小到大：xs < sm < md < lg < xl < xxl，间距差异本身承载信息架构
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

    /**
     * 根据键名获取尺寸值，支持动态查询非预定义的设计 token。
     *
     * @param key 尺寸键名，如 "radiusSmall"、"radiusBase" 等
     * @return 对应的尺寸值，未命中时返回 -1
     */
    int getSize(String key);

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
     * 是否 mac 风格（组件据此微调绘制：交通灯、细线关闭、密度）。
     *
     * @return mac 风格主题返回 true，否则返回 false
     */
    default boolean isMacStyle() {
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
