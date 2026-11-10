package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.event.EventListenerList;

/**
 * 按钮组件 — Element UI Button 的 Java Swing 实现。
 *
 * <p>提供多种类型、尺寸和样式的按钮，支持图标、加载状态和文本样式。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>6 种类型：DEFAULT、PRIMARY、SUCCESS、WARNING、DANGER、INFO</li>
 *   <li>3 种尺寸：大号（SIZE_LARGE）、默认（SIZE_DEFAULT）、小号（SIZE_SMALL）</li>
 *   <li>4 种外观模式：实心（默认）、朴素（plain）、文本（textStyle）、链接（link）</li>
 *   <li>支持圆形（circle）和圆角（round）按钮</li>
 *   <li>支持图标（左/右位置）和加载状态（loading）</li>
 *   <li>支持 ActionListener 事件注册和键盘快捷键（Space/Enter）</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 基础按钮
 * AstButton btn = new AstButton("点击");
 * btn.addActionListener(e -> System.out.println("点击了"));
 *
 * // 主题色按钮
 * AstButton primary = new AstButton("确定", AstButton.PRIMARY, false);
 *
 * // 朴素按钮
 * AstButton plain = new AstButton("取消", AstButton.DEFAULT, true);
 *
 * // 带图标的按钮
 * AstButton iconBtn = new AstButton("上传");
 * iconBtn.setIcon(new AstIcon(AstIcon.Type.CHECK, Color.WHITE, 16));
 *
 * // 加载状态
 * btn.setLoading(true);
 * btn.setLoadingText("提交中...");
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>继承自 {@link AstInteractiveComponent}，自动获得焦点和键盘支持</li>
 *   <li>颜色计算通过多种私有方法（typeColor、baseBg、hoverBg 等）实现状态渐变</li>
 *   <li>加载状态通过 {@code load} 动画器实现旋转弧线效果</li>
 *   <li>首选尺寸根据文字、图标和加载图标的宽度动态计算</li>
 *   <li>所有状态组合通过对比度断言确保可访问性</li>
 * </ul>
 */
public class AstButton extends AstInteractiveComponent {
    /**
     * 按钮类型（M3-12 常量体系统一，2026-10-05）：枚举序数与旧 int 常量严格一致
     * （{@code Type.PRIMARY.ordinal() == PRIMARY == 1}），旧 int 调用经
     * {@link #AstButton(String, int, boolean)} deprecated 通道继续可用；一致性由 selfCheck
     * 逐值断言守护（int 常量须保持字面值：switch-case 依赖编译期常量，不能取 ordinal()）。
     */
    public enum Type { DEFAULT, PRIMARY, SUCCESS, WARNING, DANGER, INFO }

    /** 尺寸档（枚举序数与旧 SIZE_* 常量一致）。 */
    public enum Size { LARGE, DEFAULT, SMALL }

    /** 图标侧（枚举序数与旧 ICON_* 常量一致）。 */
    public enum IconSide { LEFT, RIGHT }

    /** 默认类型（灰色）。@deprecated 用 {@link Type#DEFAULT}。 */
    @Deprecated
    public static final int DEFAULT = 0,
        /** 主题色类型（蓝色）。@deprecated 用 {@link Type#PRIMARY}。 */ PRIMARY = 1,
        /** 成功类型（绿色）。@deprecated 用 {@link Type#SUCCESS}。 */ SUCCESS = 2,
        /** 警告类型（橙色）。@deprecated 用 {@link Type#WARNING}。 */ WARNING = 3,
        /** 危险类型（红色）。@deprecated 用 {@link Type#DANGER}。 */ DANGER = 4,
        /** 信息类型（灰色）。@deprecated 用 {@link Type#INFO}。 */ INFO = 5;
    /** 大号尺寸。@deprecated 用 {@link Size#LARGE}。 */
    @Deprecated
    public static final int SIZE_LARGE = 0,
        /** 默认尺寸。@deprecated 用 {@link Size#DEFAULT}。 */ SIZE_DEFAULT = 1,
        /** 小号尺寸。@deprecated 用 {@link Size#SMALL}。 */ SIZE_SMALL = 2;
    /** 图标在文字左侧。@deprecated 用 {@link IconSide#LEFT}。 */
    @Deprecated
    public static final int ICON_LEFT = 0, /** 图标在文字右侧。@deprecated 用 {@link IconSide#RIGHT}。 */ ICON_RIGHT = 1;

    /** 各尺寸对应的主题字体：大号 large(18)；默认/小号统一 fontSmall(14)（评审 AstButton
     *  排版项：default 档原 fontBase 16 比同表单输入框（S-5 后 32 档 AstInput=14）大 2px，
     *  统一 14 后按钮与输入框同档位字号一致）。 */
    private Font sizeFont(int size) {
        if (size == SIZE_LARGE) return theme().getFontLarge();
        return theme().getFontSmall();
    }

    /** 各尺寸对应的水平内边距（像素）。
     * <p>间距 S3（R5）：DEFAULT 20→24、SMALL 14→16（LARGE 24 不变），三档收编
     * getSpaceLg()/getSpaceMd() 尺码档（静态常量直取）；纵向档位高不动（红线）。</p> */
    private static final int[] SIZE_HPAD = {24, 24, 16};
    /** 各尺寸对应的图标与文字间距（像素）。
     * <p>间距 S3（R5）：SMALL 6→8 = getSpaceSm() 尺码档（LARGE 10/DEFAULT 8 维持）；
     * loading 弧线宽度公式 {@code 16 + SIZE_ICON_GAP[size]} 自动联动。</p> */
    private static final int[] SIZE_ICON_GAP = {10, 8, 8};

    /**
     * 各尺寸档位的固定高度（S-5 档位统一，像素）：40/32/28，与 AstInput/AstSelect/AstInputNumber
     * 同档位等高。内容仍按实际高度垂直居中绘制（文字基线 = (h−fm)/2 + ascent），水平内边距不受影响。
     * <p>布局 T11 数组源迁移：高度唯一来源 = {@code theme().getControlHeight(SizeTier.of(t))}，
     * 本类不再私有维护 {40,32,28} 字面量。</p>
     *
     * @param t 尺寸档位（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL）
     * @return 档位对应高度（px）
     */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }

    /** 按钮文字。 */
    private String text;
    /** 图标（可为 null）。 */
    private Icon icon;
    /** 图标位置（ICON_LEFT 或 ICON_RIGHT）。 */
    private int iconPosition = ICON_LEFT;
    /** 按钮类型。 */
    private int type;
    /** 尺寸档位。 */
    private int size = SIZE_DEFAULT;
    /** 是否为朴素样式（浅色背景 + 边框）。 */
    private boolean plain;
    /** 是否为文本样式（无背景/边框，hover 时显示浅色背景）。 */
    private boolean textStyle;
    /** 是否为链接样式（AntD link button：无边框无底色，语义色文字 + 下划线，hover 加深）。
     *  与 plain / textStyle 互斥（启用 link 强制两者 false，反向激活亦清除 link）。 */
    private boolean link = false;
    /** 是否为圆角按钮。 */
    private boolean round = false;
    /** 是否为圆形按钮（宽高相等）。 */
    private boolean circle = false;
    /** 是否处于加载状态。 */
    private boolean loading = false;
    /** 自定义加载状态文本（为 null 时使用默认 "加载中"）。 */
    private String loadingText = null;
    /** 加载状态前保存的启用状态。 */
    private boolean savedEnabled;
    /** 加载状态前保存的文字。 */
    private String savedText;
    /** ActionListener 事件监听器列表。 */
    private final EventListenerList actionListenerList = new EventListenerList();

    // ==================== 构造方法 ====================

    /**
     * 使用指定文字构造默认类型按钮。
     *
     * @param text 按钮文字
     */
    public AstButton(String text) {
        this(text, DEFAULT, false);
    }

    /**
     * 使用指定文字、类型枚举和朴素样式构造按钮（推荐入口）。
     *
     * @param text  按钮文字
     * @param type  按钮类型枚举（非 null）
     * @param plain 是否为朴素样式
     */
    public AstButton(String text, Type type, boolean plain) {
        this(text, type == null ? Type.DEFAULT : type, false, true);
    }

    private AstButton(String text, Type type, boolean plain, boolean byEnum) {
        this(text, type.ordinal(), plain);
    }

    /**
     * 使用指定文字、类型和朴素样式构造按钮。
     *
     * @param text  按钮文字
     * @param type  按钮类型，使用 {@link #DEFAULT}、{@link #PRIMARY} 等常量
     * @param plain 是否为朴素样式
     * @deprecated 用 {@link #AstButton(String, Type, boolean)}（M3-12 常量枚举统一；
     *             int 值 = Type 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstButton(String text, int type, boolean plain) {
        super();
        this.text = text;
        this.type = type;
        this.plain = plain;
        // 焦点由基类 AstInteractiveComponent.installKeyboardSupport() 统一设置
        updateAccessibleName();
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstWizard 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，本组件语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：AccessibleName = 按钮文字（构造与 {@link #setText} 联动；
     * 空文字不设，避免清空屏幕阅读器已有语义）。loading 态临时换文不联动（退出后经
     * setText/构造路径恢复，name 保持按钮常态语义）。
     */
    private void updateAccessibleName() {
        if (text == null || text.isEmpty()) return;
        getAccessibleContext().setAccessibleName(text);
    }

    // ==================== 初始化 ====================

    /**
     * 初始化组件，注册加载动画（线性 800ms 循环）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        anim.register("load", 800, Easing::linear);
    }

    // ==================== 模式 ====================

    /**
     * 按钮不是切换模式，始终返回 {@code false}。
     *
     * @return {@code false}
     */
    @Override
    protected boolean isToggleMode() {
        return false;
    }

    /**
     * 动作触发时的回调：禁用或加载状态下忽略，否则触发 ActionListener 事件。
     */
    @Override
    protected void onActionPerformed() {
        super.onActionPerformed();
        if (!isEnabled() || loading) return;
        fireActionPerformed();
    }

    // ==================== 属性访问 ====================

    /**
     * 获取按钮文字。
     *
     * @return 按钮文字
     */
    public String getText() {
        return text;
    }

    /**
     * 设置按钮文字并刷新显示。
     *
     * @param text 新的按钮文字
     */
    public void setText(String text) {
        this.text = text;
        updateAccessibleName();   // M3-14：文字变化联动 AccessibleName
        revalidate();
        repaint();
    }

    /**
     * 获取按钮类型。
     *
     * @return 按钮类型常量
     */
    public int getType() {
        return type;
    }

    /**
     * 设置按钮类型并刷新绘制。
     *
     * @param type 新的按钮类型
     */
    public void setType(int type) {
        this.type = type;
        repaint();
    }

    /**
     * 设置尺寸档位并刷新布局和绘制。
     *
     * @param size 尺寸档位，使用 {@link #SIZE_LARGE}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_SMALL}
     */
    public void setSize(int size) {
        if (size < 0 || size > 2) throw new IllegalArgumentException("size tier must be 0-2: " + size);
        this.size = size;
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 判断是否为朴素样式。
     *
     * @return {@code true} 表示朴素样式
     */
    public boolean isPlain() {
        return plain;
    }

    /**
     * 设置朴素样式并刷新绘制（激活时清除互斥的 link 变体）。
     *
     * @param plain {@code true} 启用朴素样式
     */
    public void setPlain(boolean plain) {
        if (plain) this.link = false;   // 互斥：plain 激活时清除 link
        this.plain = plain;
        repaint();
    }

    /**
     * 判断是否为文本样式。
     *
     * @return {@code true} 表示文本样式
     */
    public boolean isTextStyle() {
        return textStyle;
    }

    /**
     * 设置文本样式并刷新绘制（激活时清除互斥的 link 变体）。
     *
     * @param textStyle {@code true} 启用文本样式
     */
    public void setTextStyle(boolean textStyle) {
        if (textStyle) this.link = false;   // 互斥：textStyle 激活时清除 link
        this.textStyle = textStyle;
        repaint();
    }

    /**
     * 判断是否为链接样式。
     *
     * @return {@code true} 表示链接样式
     */
    public boolean isLinkStyle() {
        return link;
    }

    /**
     * 设置链接样式（AntD link button）：无边框无底色，文字 = {@code type} 对应语义色
     * （AA 派生，如 PRIMARY→蓝）+ 文字下方 1px 下划线；hover 文字色加深（lerp 10% 黑）。
     * <p>与 textStyle / plain 互斥——启用 link 时强制两者为 false。</p>
     *
     * @param link {@code true} 启用链接样式
     */
    public void setLinkStyle(boolean link) {
        if (link) {
            this.plain = false;       // 互斥：link 激活时强制 plain/textStyle = false
            this.textStyle = false;
        }
        this.link = link;
        repaint();
    }

    /**
     * 设置是否为圆角按钮。
     *
     * @param round {@code true} 启用圆角
     */
    public void setRound(boolean round) {
        this.round = round;
        repaint();
    }

    /**
     * 设置是否为圆形按钮（宽高相等，适合纯图标按钮）。
     *
     * @param circle {@code true} 启用圆形
     */
    public void setCircle(boolean circle) {
        this.circle = circle;
        revalidate();
        repaint();
    }

    /**
     * 设置按钮图标。
     *
     * @param icon 图标，支持 {@link AstIcon} 和标准 {@link Icon}
     */
    public void setIcon(Icon icon) {
        this.icon = icon;
        revalidate();
        repaint();
    }

    /**
     * 获取按钮图标。
     *
     * @return 图标，可能为 {@code null}
     */
    public Icon getIcon() {
        return icon;
    }

    /**
     * 设置图标位置（左/右，枚举入口）。
     *
     * @param side 图标侧（null 按 {@link IconSide#LEFT}）
     */
    public void setIconPosition(IconSide side) {
        setIconPosition(side == null ? ICON_LEFT : side.ordinal());
    }

    /**
     * 设置图标位置（左/右）。
     *
     * @param pos 图标位置，使用 {@link #ICON_LEFT} 或 {@link #ICON_RIGHT}
     * @deprecated 用 {@link #setIconPosition(IconSide)}（M3-12）
     */
    @Deprecated
    public void setIconPosition(int pos) {
        this.iconPosition = pos;
        repaint();
    }

    /**
     * 判断按钮是否处于加载状态。
     *
     * @return {@code true} 表示加载中
     */
    public boolean isLoading() {
        return loading;
    }

    /**
     * 设置加载状态。加载时按钮禁用、文字替换为加载文本、显示旋转弧线动画；
     * 取消加载时恢复原始状态。
     *
     * @param loading {@code true} 进入加载状态，{@code false} 退出
     */
    public void setLoading(boolean loading) {
        if (this.loading == loading) return;
        this.loading = loading;
        if (loading) {
            savedEnabled = isEnabled();
            savedText = text;
            setEnabled(false);
            text = loadingText != null ? loadingText : AstMessages.get("button.loading");
            anim.setProgress("load", 0f);
            anim.go("load", 0f, 1f);
        } else {
            anim.stop("load");
            setEnabled(savedEnabled);
            text = savedText;
        }
        revalidate();
        repaint();
    }

    /**
     * 设置自定义加载状态文本。为 {@code null} 时使用默认 "加载中"。
     *
     * @param text 加载状态显示文本
     */
    public void setLoadingText(String text) {
        this.loadingText = text;
        if (loading) {
            this.text = text != null ? text : AstMessages.get("button.loading");
            repaint();
        }
    }

    // ==================== ActionListener 支持 ====================

    /**
     * 添加动作事件监听器。按钮被点击时触发。
     *
     * @param l 动作监听器
     */
    public void addActionListener(ActionListener l) {
        actionListenerList.add(ActionListener.class, l);
    }

    /**
     * 移除动作事件监听器。
     *
     * @param l 动作监听器
     */
    public void removeActionListener(ActionListener l) {
        actionListenerList.remove(ActionListener.class, l);
    }

    /**
     * 触发动作事件，通知所有已注册的 ActionListener。
     */
    protected void fireActionPerformed() {
        ActionEvent e = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, text != null ? text : "");
        for (ActionListener l : actionListenerList.getListeners(ActionListener.class)) {
            l.actionPerformed(e);
        }
    }

    /**
     * 以编程方式触发点击，等效于用户点击。禁用或加载状态下忽略。
     */
    public void doClick() {
        if (!isEnabled() || loading) return;
        fireActionPerformed();
    }

    // ==================== 颜色计算方法 ====================

    /**
     * 根据按钮类型返回对应的强调色。
     *
     * @param type 按钮类型
     * @return 对应的主题强调色
     */
    private Color typeColor(int type) {
        Theme t = theme();
        switch (type) {
            case PRIMARY: return t.getPrimary();
            case SUCCESS: return t.getSuccess();
            case WARNING: return t.getWarning();
            case DANGER: return t.getDanger();
            case INFO: return t.getInfo();
            default: return t.getTextRegular(); // DEFAULT
        }
    }

    /**
     * 根据按钮类型返回默认背景色。
     * <p>实心类型按钮（非 DEFAULT）底色统一 {@code ensureContrast(typeColor, WHITE, 4.5)}
     * 派生（评审 AstButton 颜色项：类型按钮白字配生 primary 仅 2.78:1，底色加深到白字
     * ≥ 4.5:1；DEFAULT 保持 fillBlank）。</p>
     *
     * @param type 按钮类型
     * @return 默认背景色
     */
    private Color baseBg(int type) {
        Theme t = theme();
        switch (type) {
            case PRIMARY: return solidTypeBg(t.getPrimary());
            case SUCCESS: return solidTypeBg(t.getSuccess());
            case WARNING: return solidTypeBg(t.getWarning());
            case DANGER: return solidTypeBg(t.getDanger());
            case INFO: return solidTypeBg(t.getInfo());
            default: return t.getFillBlank(); // DEFAULT
        }
    }

    /**
     * 实心类型按钮底色：类型色加深到白字 ≥ 4.5:1（WCAG AA）。
     * <p>对应 hover/press 同步加深（见 {@link #hoverBg(int)} / {@link #activeBg(int)}），
     * 保证白字在 base/hover/active 三态全部达标。</p>
     */
    private Color solidTypeBg(Color typeColor) {
        return ElementTheme.ensureContrastMemo(typeColor, Color.WHITE, 4.5f);
    }

    /**
     * 根据按钮类型返回悬停背景色。
     * <p>实心类型按钮（非 DEFAULT）：hover/press 沿「加深」方向派生（Bootstrap 同款
     * 形态）——原 hoverSurface 提亮会破坏白字 ≥4.5:1（base 恰在 4.5 边界，提亮即跌破），
     * 故 hover = base×0.88、press = base×0.78，三态白字全部达标且层次递进。</p>
     *
     * @param type 按钮类型
     * @return 悬停背景色
     */
    private Color hoverBg(int type) {
        if (type == DEFAULT) {
            // 原 lighten(primary, 0.9)（#ECF5FF 淡染）不分主题：dark 下是"暗钮亮底浅字"倒挂
            // （textRegular #CFD3DC 对 #ECF5FF 仅 1.4:1）。与 AstPagination hoverFill 同口径：
            // dark 走主题 hover 面，light 保持 #ECF5FF 惯例（逐像素不变）。
            return theme().isDark()
                    ? theme().hoverSurface(baseBg(type))
                    : ElementTheme.lighten(theme().getPrimary(), 0.9f);
        }
        return ElementTheme.darken(baseBg(type), 0.88f);
    }

    /**
     * 根据按钮类型返回按下状态背景色。
     *
     * @param type 按钮类型
     * @return 按下状态背景色
     */
    private Color activeBg(int type) {
        if (type == DEFAULT) {
            // 同 hoverBg：dark 下原 lighten(primary, 0.8)（#D8ECFF）是亮斑按压态，改主题 press 面；
            // light 保持 #D8ECFF 惯例（逐像素不变）。
            return theme().isDark()
                    ? theme().pressSurface(baseBg(type))
                    : ElementTheme.lighten(theme().getPrimary(), 0.8f);
        }
        return ElementTheme.darken(baseBg(type), 0.78f);
    }

    /**
     * 根据按钮类型返回默认前景色（文字颜色）。
     *
     * @param type 按钮类型
     * @return 默认前景色
     */
    private Color baseFg(int type) {
        if (type == DEFAULT) {
            return theme().getTextRegular();
        }
        return Color.WHITE;
    }

    /**
     * 根据按钮类型返回悬停前景色。
     *
     * @param type 按钮类型
     * @return 悬停前景色
     */
    private Color hoverFg(int type) {
        if (type == DEFAULT) {
            return defaultInk();
        }
        return Color.WHITE;
    }

    /**
     * DEFAULT 型按钮 hover/按下共用墨：primary 作文字色沿"远离最不利面"方向派生到 ≥ 4.5:1。
     * <p>最不利面取更暗者（深墨对暗底对比更低）：light = 按下淡染面 #D8ECFF（hover 面 #ECF5FF
     * 更亮，达标即覆盖）；dark = hover 提亮面（press 面更暗，同理被覆盖）。原实现直接用生
     * primary：对 #ECF5FF 仅 2.53:1、对 #D8ECFF 2.15:1（light），dark 对 hover 面亦不达 AA。</p>
     */
    private Color defaultInk() {
        Color ref = theme().isDark() ? hoverBg(DEFAULT) : activeBg(DEFAULT);
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), ref, 4.5f);
    }

    /**
     * 根据按钮类型返回边框颜色。
     *
     * @param type 按钮类型
     * @return 边框颜色
     */
    private Color borderColor(int type) {
        Theme t = theme();
        switch (type) {
            case PRIMARY: return t.getPrimary();
            case SUCCESS: return t.getSuccess();
            case WARNING: return t.getWarning();
            case DANGER:  return t.getDanger();
            case INFO:    return t.getInfo();
            default: return t.getControlBorder(); // DEFAULT（Wave3 ⑥ N15：派生墨 ≥3:1）
        }
    }

    /**
     * 焦点描边 ink（S-3 焦点可见性）：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度——生 primary 对白底仅 2.78:1，不达标）。
     * <p>推广 AstInput 家族「聚焦时描边变 primary 派生」范式：聚焦按钮在原有边框之上
     * 加 2px 本墨描边（text 型按钮无底/无边框，描边即唯一焦点载体）。</p>
     */
    private Color focusInk() {
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 文字按钮 hover 淡染底：light = #ECF5FF（Element 惯例，α 随 hover 淡入）；
     * dark = α18 主色淡染（深色卡上的 hover 惯例，与 AstCascader/AstDropdown 行 hover 同语）。
     *
     * @param hover hover 动画进度 [0,1]
     * @return 淡染底色（带 alpha）
     */
    private Color textStyleFill(float hover) {
        Color base = theme().getPrimaryFillTint();   // light=#ECF5FF 字面值逐位 / dark=α18 主色
        return new Color(base.getRed(), base.getGreen(), base.getBlue(),
                Math.round(base.getAlpha() * hover));
    }

    /**
     * 文字按钮墨：primary 作文字色（链接语义）对满 hover 淡染合成面派生到 ≥ 4.5:1。
     * <p>light：对照面 = #ECF5FF（#409EFF→#2D6FB3，对白/淡染双达标；原生 primary 对白仅
     * 2.78:1）；dark：对照面 = α18 主色叠 fillBlank 的合成面（element-dark primary
     * 本达标 6.63:1 原样返回）。</p>
     */
    private Color textStyleFg() {
        Color tint = theme().getPrimaryFillTint();
        Color ref = theme().isDark()
                ? ElementTheme.composite(tint, theme().getFillBlank())
                : tint;
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), ref, 4.5f);
    }

    /**
     * 链接按钮墨：类型语义色对 fillBlank 派生到 ≥ 4.5:1（WCAG AA——生 primary
     * #409EFF 对白底仅 2.78:1，与 textStyleFg 同式派生保留色相）；
     * DEFAULT 用 textRegular（中性灰，本身达标）。
     *
     * @param type 按钮类型
     * @return 链接样式文字色
     */
    private Color linkFg(int type) {
        if (type == DEFAULT) return theme().getTextRegular();
        return ElementTheme.ensureContrastMemo(typeColor(type), theme().getFillBlank(), 4.5f);
    }

    /**
     * 链接按钮 hover 墨：文字色加深 10%（lerp 黑——AntD link hover 语义）；
     * 再经 ensureContrast 兜底（dark 下派生色可能贴近 4.5 边界，加深会越线时回调）。
     *
     * @param type 按钮类型
     * @return 链接样式 hover 文字色
     */
    private Color linkHoverFg(int type) {
        return ElementTheme.ensureContrastMemo(
                ElementTheme.lerp(linkFg(type), Color.BLACK, 0.1f),
                theme().getFillBlank(), 4.5f);
    }

    /**
     * 根据按钮类型返回朴素样式背景色。
     * <p>
     * dark 分支：向暗基面派生（fillBase 混入 15% 类型色做淡染面板底），
     * 避免 light 的 lighten 公式在深色主题下产生浅底浅字倒挂。
     * </p>
     *
     * @param type 按钮类型
     * @return 朴素样式背景色
     */
    private Color plainBg(int type) {
        if (type == DEFAULT) {
            return theme().getFillBlank();
        }
        if (theme().isDark()) {
            return ElementTheme.lerp(theme().getFillBase(), typeColor(type), 0.15f);
        }
        return ElementTheme.lighten(typeColor(type), 0.9f);
    }

    /**
     * 根据按钮类型返回朴素样式前景色。
     * <p>
     * dark 分支：非 DEFAULT 类型用 {@link ElementTheme#pickTextColorForBg} 在 dark
     * 染色底上选白（含 hover/press 派生面均 ≥4.5:1）；DEFAULT 保持 textRegular。
     * </p>
     *
     * @param type 按钮类型
     * @return 朴素样式前景色
     */
    private Color plainFg(int type) {
        if (theme().isDark()) {
            if (type == DEFAULT) {
                return theme().getTextRegular();
            }
            return ElementTheme.pickTextColorForBg(plainBg(type));
        }
        if (type == DEFAULT || type == INFO) {
            return theme().getTextRegular();
        }
        return ElementTheme.darken(typeColor(type), 0.65f);
    }

    /**
     * 根据按钮类型返回朴素样式悬停背景色。
     * <p>
     * dark 分支：hoverSurface 在暗底上向亮 20%（Radiance dark 语义）。
     * </p>
     *
     * @param type 按钮类型
     * @return 朴素样式悬停背景色
     */
    private Color plainHoverBg(int type) {
        if (theme().isDark()) {
            return theme().hoverSurface(plainBg(type));
        }
        return ElementTheme.darken(plainBg(type), 0.93f);
    }

    /**
     * 根据按钮类型返回朴素样式按下背景色。
     * <p>
     * dark 分支：pressSurface 在暗底上等比压暗 10%。
     * </p>
     *
     * @param type 按钮类型
     * @return 朴素样式按下背景色
     */
    private Color plainActiveBg(int type) {
        if (theme().isDark()) {
            return theme().pressSurface(plainBg(type));
        }
        return ElementTheme.darken(plainBg(type), 0.84f);
    }

    /**
     * 根据按钮类型返回朴素样式按下前景色。
     * <p>
     * dark 分支：亮色文字保持不变（白色已到上限），按压反馈由背景变暗承担。
     * </p>
     *
     * @param type 按钮类型
     * @return 朴素样式按下前景色
     */
    private Color plainActiveFg(int type) {
        if (theme().isDark()) {
            return plainFg(type);
        }
        return ElementTheme.darken(plainFg(type), 0.75f);
    }

    // ==================== 绘制 ====================

    /**
     * 绘制按钮，包括背景、边框、文字、图标和加载动画。
     * <p>根据状态（禁用、加载、悬停、按下）计算颜色插值，支持朴素/文本/实心等多种样式。</p>
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);

        float hover = hoverProgress();
        float active = activeProgress();

        // loading 动画循环
        if (loading) {
            float p = anim.getProgress("load");
            if (p >= 0.99f) {
                anim.setProgress("load", 0f);
                anim.go("load", 0f, 1f);
            }
        }

        Color bg, fg, border;
        if (link) {
            // link 变体（AntD link button）：无边框无底色，文字 = 类型语义色（AA 派生）
            // + 下划线；hover 文字加深 10%（lerp 黑）
            bg = new Color(0, 0, 0, 0);
            border = new Color(0, 0, 0, 0);
            fg = !isEnabled() ? theme().getTextRegular()
                    : lerp(linkFg(type), linkHoverFg(type), hover);
        } else if (textStyle) {
            if (!isEnabled()) {
                bg = new Color(0, 0, 0, 0);
                fg = theme().getTextRegular();
                border = new Color(0, 0, 0, 0);
            } else {
                // hover 淡染底：light 保持 #ECF5FF 惯例（逐像素不变）；dark 改 α18 主色淡染
                // （原 #ECF5FF 在深色卡上是亮斑，且生 primary 墨对它仅 2.53:1）
                bg = textStyleFill(hover);
                fg = textStyleFg();
                border = new Color(0, 0, 0, 0);
            }
        } else if (loading) {
            // loading: use normal colors with reduced opacity so text stays visible
            bg = lerp(lerp(baseBg(type), hoverBg(type), hover), activeBg(type), active);
            fg = lerp(baseFg(type), hoverFg(type), hover);
            border = plain ? borderColor(type)
                    : (type == DEFAULT ? theme().getControlBorder() : bg);
            if (plain) {
                bg = plainBg(type);
                fg = plainFg(type);
            }
            if (plain && type == DEFAULT) {
                border = lerp(theme().getControlBorder(), theme().getPrimaryBorderTint(), hover);
            }
            bg = new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), 200);
            fg = new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 230);
        } else if (!isEnabled()) {
            // 禁用底/边走令牌：light 与历史字面值逐位一致（FILL_BASE=#F5F7FA、BORDER_LIGHT=#E4E7ED），
            // dark 自动切深色（旧字面值在 dark 下 textRegular 对 #F5F7FA 仅 ~1.4:1 不可读）
            bg = plain ? theme().getFillBlank() : theme().getFillBase();
            fg = theme().getTextRegular();
            border = plain ? theme().getBorderBase() : theme().getBorderLight();
        } else {
            bg = lerp(lerp(baseBg(type), hoverBg(type), hover), activeBg(type), active);
            fg = lerp(baseFg(type), hoverFg(type), hover);
            // Wave3 ⑥ N15（缺陷修复，用户裁定）：DEFAULT 非纯色态补边框——原 border=bg
            // （bg=fillBlank）与底同色完全不可见，补 Element 惯例默认按钮描边
            // （controlBorder 派生墨 ≥3:1）；实心类型按钮维持 border=bg 同色描边惯例
            border = plain ? borderColor(type)
                    : (type == DEFAULT ? theme().getControlBorder() : bg);
            if (plain) {
                bg = lerp(plainBg(type), plainHoverBg(type), hover);
                bg = lerp(bg, plainActiveBg(type), active);
                fg = lerp(plainFg(type), plainActiveFg(type), Math.max(hover, active));
                border = lerp(borderColor(type), plainFg(type), Math.max(hover, active));
            }
            if (plain && type == DEFAULT) {
                border = lerp(theme().getControlBorder(), theme().getPrimaryBorderTint(), hover);
            }
        }

        float arc = borderArc();
        Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
        if (link) {
            // link：恒无底色（bg/border 均全透明，跳过填充与描边两路）
        } else if (!textStyle || hover > 0) {
            g2.setColor(bg);
            g2.fill(shape);
        }
        if (!textStyle && !link) {
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
        }
        // S-3 焦点可见性：聚焦时 1.5px primary 派生描边（仅描边变色，不画外环；禁用态豁免）。
        // 终审修复：描边路径内缩 0.75px（同 AstSwitch 式）——2px stroke 直接画外缘 shape 时
        // 外半 1px 超出组件被裁，观感只剩 1px；内缩后整条描边完整落在组件内。
        if (isEnabled() && focusProgress() > 0.01f) {
            g2.setColor(focusInk());
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Float(0.75f, 0.75f, getWidth() - 2.5f, getHeight() - 2.5f, arc, arc));
        }

        g2.setColor(fg);
        Font btnFont = sizeFont(size);
        g2.setFont(btnFont);
        FontMetrics fm = g2.getFontMetrics(btnFont);
        String displayText = text != null ? text : "";
        int textW = fm.stringWidth(displayText);
        int iconW = (!loading && icon != null) ? icon.getIconWidth() : 0;
        int loadW = loading ? 16 + SIZE_ICON_GAP[size] : 0;
        int gap = (iconW > 0 && textW > 0) ? SIZE_ICON_GAP[size] : 0;
        int contentW = textW + iconW + gap + loadW;
        float startX = (getWidth() - contentW) / 2f;
        float baseY = (getHeight() - fm.getHeight()) / 2f + fm.getAscent();
        float cursorX = startX;

        if (loading) {
            Graphics2D lg2 = (Graphics2D) g2.create();
            lg2.setColor(fg);
            lg2.setStroke(new BasicStroke(2f));
            int cx = Math.round(cursorX + 8);
            int cy = getHeight() / 2;
            double angle = anim.getProgress("load") * 2 * Math.PI;
            lg2.drawArc(cx - 7, cy - 7, 14, 14, (int) Math.toDegrees(angle), 270);
            lg2.dispose();
            cursorX += loadW;
        }

        float textX = cursorX;   // 文字起点（link 下划线跨度锚点）
        if (!loading && icon != null) {
            int iy = (getHeight() - icon.getIconHeight()) / 2;
            if (iconPosition == ICON_LEFT) {
                paintButtonIcon(g2, icon, fg, Math.round(cursorX), iy);
                cursorX += iconW + gap;
                textX = cursorX;
                g2.drawString(displayText, cursorX, baseY);
            } else {
                textX = cursorX;
                g2.drawString(displayText, cursorX, baseY);
                cursorX += textW + gap;
                paintButtonIcon(g2, icon, fg, Math.round(cursorX), iy);
            }
        } else {
            g2.drawString(displayText, cursorX, baseY);
        }
        if (link && textW > 0) {
            paintLinkUnderline(g2, textX, textX + textW, baseY, fm, fg);
        }
        g2.dispose();
    }

    /**
     * 链接按钮下划线：1px {@link BasicStroke} 画在文字下方（基线下 descent + 1px），
     * 墨色与文字同步（hover 加深联动）。
     *
     * @param g2    图形上下文
     * @param x0    文字左缘 x
     * @param x1    文字右缘 x
     * @param baseY 文字基线 y
     * @param fm    字体度量（descent 定位下划线）
     * @param c     下划线颜色（与文字同墨）
     */
    private void paintLinkUnderline(Graphics2D g2, float x0, float x1, float baseY, FontMetrics fm, Color c) {
        g2.setColor(c);
        g2.setStroke(new BasicStroke(1f));
        float uy = baseY + fm.getDescent() + 1f;
        g2.draw(new Line2D.Float(x0 + 0.5f, uy, x1 - 0.5f, uy));
    }

    /**
     * 边框圆角：圆形/圆角按钮取高度（全胶囊，评审 AstButton 圆角项：原 arc=h/2 视觉半径
     * 仅 h/4 不是胶囊，arc 参数=直径语义下半径应=h/2）；其余沿用主题基础圆角×2。
     *
     * @return 圆角直径（像素）
     */
    private float borderArc() {
        if (round || circle) return getHeight();
        return theme().getRadiusBase() * 2f;
    }

    /**
     * 绘制按钮图标。{@link AstIcon} 使用主题色绘制，其他图标使用标准 paintIcon 方法。
     *
     * @param g2  图形上下文
     * @param ic  图标
     * @param c   图标颜色（仅对 AstIcon 生效）
     * @param x   绘制 X 坐标
     * @param y   绘制 Y 坐标
     */
    private void paintButtonIcon(Graphics2D g2, Icon ic, Color c, int x, int y) {
        if (ic instanceof AstIcon) {
            AstIcon ai = (AstIcon) ic;
            Graphics2D tx = (Graphics2D) g2.create();
            tx.translate(x, y);
            AstIcon.paintIcon(tx, ai.getTypeEnum(), c, ai.getSizeValue(), ai.getSpinPhase());
            tx.dispose();
        } else {
            ic.paintIcon(this, g2, x, y);
        }
    }

    // ==================== 布局 ====================

    /**
     * 计算首选尺寸：根据文字、图标、加载图标的宽度和内边距动态计算。
     * <p>圆形按钮返回正方形尺寸（宽高中较大值）。</p>
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        Font font = sizeFont(size);
        FontMetrics fm = getFontMetrics(font);
        String displayText = text != null ? text : "";
        int textW = fm.stringWidth(displayText);
        int iconW = (!loading && icon != null) ? icon.getIconWidth() : 0;
        int loadW = loading ? 16 + SIZE_ICON_GAP[size] : 0;
        int gap = (iconW > 0 && textW > 0) ? SIZE_ICON_GAP[size] : 0;
        int w = SIZE_HPAD[size] * 2 + textW + iconW + gap + loadW;
        int h = tierHeight(size);
        if (circle) {
            int s = Math.max(w, h);
            return new Dimension(s, s);
        }
        return new Dimension(w, h);
    }

    // ==================== 自检 ====================

    /**
     * 自检方法：验证尺寸、圆形、图标、加载状态、文本样式、对比度和键盘可达性。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量供 switch-case，漂移在此拦截）
        assert Type.values().length == 6 && Type.DEFAULT.ordinal() == DEFAULT
                && Type.PRIMARY.ordinal() == PRIMARY && Type.SUCCESS.ordinal() == SUCCESS
                && Type.WARNING.ordinal() == WARNING && Type.DANGER.ordinal() == DANGER
                && Type.INFO.ordinal() == INFO : "Type 枚举序数须与旧 int 常量一致";
        assert Size.LARGE.ordinal() == SIZE_LARGE && Size.DEFAULT.ordinal() == SIZE_DEFAULT
                && Size.SMALL.ordinal() == SIZE_SMALL : "Size 枚举序数须与旧 int 常量一致";
        assert IconSide.LEFT.ordinal() == ICON_LEFT && IconSide.RIGHT.ordinal() == ICON_RIGHT
                : "IconSide 枚举序数须与旧 int 常量一致";
        // M3-14 无障碍基础：AccessibleName = 按钮文字，setText 联动更新
        AstButton a11yBtn = new AstButton("确认");
        assert "确认".equals(a11yBtn.getAccessibleContext().getAccessibleName())
                : "AstButton accessibleName 应为按钮文字, got " + a11yBtn.getAccessibleContext().getAccessibleName();
        a11yBtn.setText("取消");
        assert "取消".equals(a11yBtn.getAccessibleContext().getAccessibleName())
                : "AstButton setText 后 accessibleName 应联动更新, got " + a11yBtn.getAccessibleContext().getAccessibleName();
        AstButton b = new AstButton("测试");
        b.setSize(AstButton.SIZE_LARGE);
        assert b.getPreferredSize().height > new AstButton("测试").getPreferredSize().height
                : "SIZE_LARGE should be taller than SIZE_DEFAULT";
        b.setSize(AstButton.SIZE_SMALL);
        assert b.getPreferredSize().height < new AstButton("测试").getPreferredSize().height
                : "SIZE_SMALL should be shorter than SIZE_DEFAULT";

        // ---- perf2-lazy 内存口径：交互组件构造期仅注册基座通道，ACTIVE 等标准态通道首驱点注册 ----
        // AstButton 基座 = HOVER（基类）+ "load"（本类构造期自有加载通道）= 2；
        // 旧实现基座 = HOVER + ACTIVE + FOCUS + SELECTED + load = 5，每按钮省 3 个 Animator。
        AstButton[] lazyBtns = new AstButton[50];
        int lazyRegSum = 0;
        for (int i = 0; i < lazyBtns.length; i++) {
            lazyBtns[i] = new AstButton("lb" + i);
            lazyRegSum += registeredAnimators(lazyBtns[i].anim);
        }
        assert lazyRegSum == lazyBtns.length * 2
                : "perf2-lazy：50 个 AstButton 构造后 Animator 总数应为 " + (lazyBtns.length * 2)
                  + "（仅 HOVER+load）, got " + lazyRegSum;
        for (AstButton lb : lazyBtns) {
            // 首次按下 → 基类 mousePressed 首驱注册 ACTIVE。注：AstButton.doClick 覆写为
            // 直接 fireActionPerformed（不经基类 ACTIVE 驱动，旧实现亦然），故用真实
            // MOUSE_PRESSED 派发路径断言（合成鼠标事件可直达监听器，与焦点事件不同）。
            lb.dispatchEvent(new MouseEvent(lb, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), MouseEvent.BUTTON1_MASK, 5, 5, 1, false));
        }
        lazyRegSum = 0;
        for (AstButton lb : lazyBtns) lazyRegSum += registeredAnimators(lb.anim);
        assert lazyRegSum == lazyBtns.length * 3
                : "perf2-lazy：首次按下后应为 " + (lazyBtns.length * 3)
                  + "（HOVER+load+ACTIVE）, got " + lazyRegSum;
        for (AstButton lb : lazyBtns) lb.anim.stopAll();   // 收尾：不留活动动画

        // ---- S-5 高度档位统一：固定高度表 {40,32,28}（不再随字体度量浮动），
        //      文字更长的按钮同档位高度不变 ----
        int[] expHeights = {40, 32, 28};
        for (int t = 0; t < 3; t++) {
            AstButton hb = new AstButton("确");
            hb.setSize(t);
            AstButton hbLong = new AstButton("确认提交很长文字按钮");
            hbLong.setSize(t);
            assert hb.getPreferredSize().height == expHeights[t]
                    : "S-5 AstButton 档位 " + t + " 固定高应为 " + expHeights[t]
                      + ", got " + hb.getPreferredSize().height;
            assert hbLong.getPreferredSize().height == expHeights[t]
                    : "S-5 同档位高度不随文字长度变化, got " + hbLong.getPreferredSize().height;
        }

        // ---- 布局 T11：setSize(SizeTier) 统一入口（序数转发，与 int API 等价）----
        AstButton tierBtn = new AstButton("枚举");
        tierBtn.setSize(SizeTier.LARGE);
        assert tierBtn.getPreferredSize().height == 40 : "枚举 LARGE 档高应 40, got " + tierBtn.getPreferredSize().height;
        tierBtn.setSize(SizeTier.SMALL);
        assert tierBtn.getPreferredSize().height == 28 : "枚举 SMALL 档高应 28, got " + tierBtn.getPreferredSize().height;

        AstButton rc = new AstButton("圆");
        rc.setCircle(true);
        Dimension pd = rc.getPreferredSize();
        assert pd.width == pd.height : "circle button preferredSize must be square, got " + pd.width + "x" + pd.height;
        rc.setRound(true);
        assert pd.width == pd.height : "round+circle still square";

        Color iconColor = theme().getPrimary();
        AstButton ib = new AstButton("");
        ib.setIcon(new AstIcon(AstIcon.Type.CHECK, iconColor, 16));
        assert ib.getPreferredSize().width > 0 : "icon-only button should have positive width";
        AstButton ib2 = new AstButton("确定");
        ib2.setIcon(new AstIcon(AstIcon.Type.CHECK, iconColor, 16));
        assert ib2.getPreferredSize().width > new AstButton("确定").getPreferredSize().width
                : "button with icon should be wider than text-only";
        ib2.setIconPosition(AstButton.ICON_RIGHT);
        assert ib2.getPreferredSize().width > new AstButton("确定").getPreferredSize().width
                : "icon-right button should also be wider";

        // 原生 ImageIcon（Icon 接口路径）
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = bi.createGraphics();
        ig.setColor(java.awt.Color.RED);
        ig.fillRect(0, 0, 16, 16);
        ig.dispose();
        ImageIcon nativeIcon = new ImageIcon(bi);
        AstButton nb = new AstButton("原生");
        nb.setIcon(nativeIcon);
        assert nb.getPreferredSize().width > 0 : "native image icon button positive width";

        // 渲染均不抛异常（AstIcon 颜色跟随路径 + ImageIcon 路径）
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 60, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            ib.paint(g);   // AstIcon 图标
            nb.paint(g);   // ImageIcon 图标
        } finally {
            g.dispose();
        }

        AstButton lb = new AstButton("提交", AstButton.PRIMARY, false);
        assert lb.isEnabled() : "button should be enabled initially";
        lb.setLoading(true);
        assert !lb.isEnabled() : "loading button should be disabled";
        assert AstMessages.get("button.loading").equals(lb.getText())
                : "loading text should default to button.loading, got " + lb.getText();
        lb.setLoading(false);
        assert lb.isEnabled() : "button should restore enabled after loading";
        assert "提交".equals(lb.getText()) : "button should restore original text after loading, got " + lb.getText();
        AstButton lb2 = new AstButton("保存");
        lb2.setLoadingText("保存中...");
        lb2.setLoading(true);
        assert "保存中...".equals(lb2.getText()) : "custom loading text should be used, got " + lb2.getText();
        lb2.setLoading(false);

        // ---- Wave2 B1 光标随启用态切换（基类统一，交互件禁用态去手型）----
        AstButton cursorBtn = new AstButton("光标");
        assert cursorBtn.getCursor() == Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "B1 初始光标应为 HAND, got " + cursorBtn.getCursor();
        cursorBtn.setEnabled(false);
        assert cursorBtn.getCursor() == Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR)
                : "B1 禁用态光标应为 DEFAULT, got " + cursorBtn.getCursor();
        assert cursorBtn.getCursor() != Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "B1 禁用态不得显手型";
        cursorBtn.setEnabled(true);
        assert cursorBtn.getCursor() == Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "B1 启用恢复后光标应回 HAND, got " + cursorBtn.getCursor();

        AstButton tb = new AstButton("文本按钮");
        tb.setTextStyle(true);
        assert tb.getPreferredSize().width > 0 : "text button should have positive width";

        // 零漂移护栏：迁移后公式输出必须与派生公式逐位一致
        Color probe = new Color(0x40, 0x9E, 0xFF);
        // 类型按钮（评审批 D）：base = ensureContrast(typeColor, WHITE, 4.5)，hover/press 加深派生
        assert baseBg(PRIMARY).equals(ElementTheme.ensureContrast(typeColor(PRIMARY), Color.WHITE, 4.5f)) : "类型按钮底色派生漂移";
        assert hoverBg(PRIMARY).equals(ElementTheme.darken(baseBg(PRIMARY), 0.88f)) : "类型按钮 hover 派生漂移";
        assert activeBg(PRIMARY).equals(ElementTheme.darken(baseBg(PRIMARY), 0.78f)) : "类型按钮 active 派生漂移";
        assert plainBg(PRIMARY).equals(ElementTheme.lighten(typeColor(PRIMARY), 0.9f)) : "plainBg 公式漂移";
        assert ElementTheme.lighten(probe, 0.2f).equals(
                new Color(
                        Math.round(probe.getRed() * 0.8f + 255 * 0.2f),
                        Math.round(probe.getGreen() * 0.8f + 255 * 0.2f),
                        Math.round(probe.getBlue() * 0.8f + 255 * 0.2f))) : "lighten 求值顺序漂移";
        assert ElementTheme.darken(probe, 0.9f).equals(
                new Color(
                        Math.round(probe.getRed() * 0.9f),
                        Math.round(probe.getGreen() * 0.9f),
                        Math.round(probe.getBlue() * 0.9f))) : "darken 求值顺序漂移";

        // Contrast checks: text must be readable against background in all states
        for (int t = 0; t < 6; t++) {
            assertContrast(plainFg(t), plainBg(t), "plain type=" + t);
            assertContrast(plainActiveFg(t), plainHoverBg(t), "plain hover fg type=" + t);
            assertContrast(plainActiveFg(t), plainActiveBg(t), "plain active fg type=" + t);
        }
        // 类型按钮实心三态白字对比度矩阵（评审批 D：底色 ensureContrast 派生后
        // base/hover/active 三态对白字全部 ≥4.5:1；DEFAULT 实心档为灰底深字另计）
        for (int t = 1; t < 6; t++) {
            assertContrast(baseFg(t), baseBg(t), "solid type=" + t);
            assertContrast(hoverFg(t), hoverBg(t), "solid hover type=" + t);
            assertContrast(baseFg(t), activeBg(t), "solid active type=" + t);
        }
        assertContrast(new Color(0x606266), new Color(0xF5F7FA), "disabled on gray");
        assertContrast(new Color(0x606266), Color.WHITE, "disabled on white");

        // 排版（评审批 D）：default/small 档字号统一 fontSmall 14，large 保持 fontLarge 18
        assert sizeFont(SIZE_DEFAULT).equals(theme().getFontSmall()) : "default 档字号应为 fontSmall 14";
        assert sizeFont(SIZE_SMALL).equals(theme().getFontSmall()) : "small 档字号应为 fontSmall 14";
        assert sizeFont(SIZE_LARGE).equals(theme().getFontLarge()) : "large 档字号应为 fontLarge 18";

        // 全胶囊（评审批 D）：round=true 时 arc 直径 = 高度（视觉半径 h/2）
        AstButton cap = new AstButton("胶囊");
        cap.setRound(true);
        cap.setSize(90, 32);
        assert cap.borderArc() == 32f : "round 按钮 arc 应=高度（全胶囊）, got " + cap.borderArc();
        AstButton circ = new AstButton("圆");
        circ.setCircle(true);
        circ.setSize(40, 40);
        assert circ.borderArc() == 40f : "circle 按钮 arc 应=高度, got " + circ.borderArc();

        // ---- 四主题 primary 文字态矩阵：DEFAULT hover 文字 与 文字按钮墨 ----
        // （对绘制实际使用的色断言：现状 DEFAULT hover 文字/文字按钮均为生 primary）
        String savedBtnInkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(hoverFg(DEFAULT), hoverBg(DEFAULT), tn + " AstButton DEFAULT hover 文字 on hover 底");
                assertContrast(hoverFg(DEFAULT), activeBg(DEFAULT), tn + " AstButton DEFAULT 按下文字 on 按下底");
                assertContrast(textStyleFg(),
                        ElementTheme.composite(textStyleFill(1f), theme().getFillBlank()),
                        tn + " AstButton 文字按钮墨 on 满 hover 淡染底");
                // Wave3 ⑥ N15（缺陷修复）：DEFAULT 补边框（controlBorder 派生墨，1.4.11 ≥3:1；
                // 修复前非纯色态 border=bg=fillBlank 完全不可见）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstButton DEFAULT 边框 on 白底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedBtnInkTheme);
        }
        assert savedBtnInkTheme.equals(theme().getName()) : "Button 对比度矩阵后主题现场应恢复";

        // ---- Wave3 ⑥ N15 缺陷修复回归（绘制级）：默认按钮左缘中点应出现 controlBorder 描边 ----
        // 修复前 border=bg（fillBlank），1px 描边与底同色不可见（普查渲染实测确认）
        {
            AstButton dflt = new AstButton("默认");
            dflt.setSize(90, 32);
            java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                    90, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dg = dimg.createGraphics();
            try { dflt.paint(dg); } finally { dg.dispose(); }
            Color expect = theme().getControlBorder();
            int edge = dimg.getRGB(0, 16);   // 左缘中点（1px 描边落点）
            Color got = new Color((edge >> 16) & 0xFF, (edge >> 8) & 0xFF, edge & 0xFF);
            int dd = Math.abs(got.getRed() - expect.getRed())
                    + Math.abs(got.getGreen() - expect.getGreen())
                    + Math.abs(got.getBlue() - expect.getBlue());
            assert dd <= 40 : "默认按钮左缘应为 controlBorder 描边（N15 补边框）, got " + got
                    + " expect≈" + expect;
            assert !got.equals(new Color(theme().getFillBlank().getRGB()))
                    : "默认按钮边框不得与底色同色（N15 修复前缺陷形态）";
        }

        // 双主题护栏复验：切到 element-dark 复验零漂移护栏（默认 hover/press 公式在 dark 上不覆写、
        // 逐位一致），再切回原主题恢复现场（主题切换自检详见 ThemeManager.selfCheck）
        String savedThemeName = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assert "element-dark".equals(theme().getName()) : "should switch to element-dark";
            assert baseBg(PRIMARY).equals(ElementTheme.ensureContrast(typeColor(PRIMARY), Color.WHITE, 4.5f)) : "dark 下类型按钮底色派生漂移";
            assert hoverBg(PRIMARY).equals(ElementTheme.darken(baseBg(PRIMARY), 0.88f)) : "dark 下类型按钮 hover 派生漂移";
            // DEFAULT 档 dark 下仍走主题面公式：hoverSurface 与 lighten(0.2) 恒等、
            // pressSurface 与 darken(0.9) 恒等（主题函数恒等式护栏，跟随 DEFAULT 路径）
            assert hoverBg(DEFAULT).equals(ElementTheme.lighten(baseBg(DEFAULT), 0.2f)) : "dark 下 hoverSurface=lighten(0.2) 漂移";
            assert hoverBg(DEFAULT).equals(theme().hoverSurface(baseBg(DEFAULT))) : "dark 下 hoverSurface 漂移";
            assert activeBg(DEFAULT).equals(theme().pressSurface(baseBg(DEFAULT))) : "dark 下 pressSurface 漂移";
            assert activeBg(DEFAULT).equals(ElementTheme.darken(baseBg(DEFAULT), 0.9f)) : "dark 下 pressSurface=darken(0.9) 漂移";
            assert plainBg(PRIMARY).equals(ElementTheme.lerp(theme().getFillBase(), typeColor(PRIMARY), 0.15f)) : "dark 下 plainBg 公式漂移";
            // dark plain 全状态对比度：六类型 fg/bg / hover / active 均 ≥4.5:1
            // （修复 plain 系列 light-only 公式在 dark 下的浅底浅字倒挂）
            for (int t = 0; t < 6; t++) {
                assertContrast(plainFg(t), plainBg(t), "dark plain type=" + t);
                assertContrast(plainActiveFg(t), plainHoverBg(t), "dark plain hover fg type=" + t);
                assertContrast(plainActiveFg(t), plainActiveBg(t), "dark plain active fg type=" + t);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedThemeName);
        }
        assert savedThemeName.equals(theme().getName()) : "selfCheck 应恢复原主题现场";

        // 暗色禁用态矩阵（缺陷修复钉：禁用底/边曾硬编码 light 字面值 #F5F7FA/#E4E7ED，
        // dark textRegular 对 #F5F7FA 仅 ~1.4:1 不可读）。离屏绘制取真实渲染底色。
        String savedBtnDisTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            AstButton db = new AstButton("禁用");
            db.setEnabled(false);
            db.setSize(db.getPreferredSize());
            java.awt.image.BufferedImage di = new java.awt.image.BufferedImage(
                    db.getWidth(), db.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dgg = di.createGraphics();
            try { db.paint(dgg); } finally { dgg.dispose(); }
            Color gotBg = new Color(di.getRGB(12, 6));   // 边框内、文字上方，避开描边与文本墨
            assert gotBg.equals(db.theme().getFillBase())
                : "dark 禁用底应为 fillBase token, got " + gotBg;
            assertContrast(db.theme().getTextRegular(), db.theme().getFillBase(),
                    "dark AstButton 禁用文字 on 禁用底");
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedBtnDisTheme);
        }

        // ActionListener test
        final boolean[] fired = {false};
        AstButton ab = new AstButton("动作");
        ab.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                fired[0] = true;
            }
        });
        ab.onActionPerformed();
        assert fired[0] : "ActionListener should fire onActionPerformed";

        // 键盘可达性：Space/Enter 必须真正触发 ActionListener（行为级断言，
        // 只检查键绑定是否存在属于空转，必须验证动作路径被真实执行）
        final int[] kbFired = {0};
        AstButton kbBtn = new AstButton("键盘");
        kbBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { kbFired[0]++; }
        });
        assertDoClickFiresAction(kbBtn, "AstButton", kbFired);

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 边框焦点描边 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] btnFocusErr = {null};
        final JFrame[] btnFocusHolder = {null};
        final AstButton[] btnFocusTarget = {null};
        final int[] btnFocusRegBefore = {0};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstButton fb = new AstButton("聚焦"); btnFocusTarget[0] = fb;
                    fb.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    // perf2-lazy：setProgress(FOCUS, 0) 复位不注册——计数保持基座 2（HOVER+load）
                    assert registeredAnimators(fb.anim) == 2
                            : "perf2-lazy：setProgress(FOCUS,0) 不得触发 FOCUS 注册, got "
                              + registeredAnimators(fb.anim);
                    btnFocusRegBefore[0] = registeredAnimators(fb.anim);
                    JFrame jf = new JFrame("AstButton focus SC"); btnFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(fb); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { btnFocusErr[0] = t; }
            }});
            if (btnFocusErr[0] == null) {
                final java.awt.image.BufferedImage[] b0 = {null};
                final int[] my = {0};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        b0[0] = paintToImageBt(btnFocusTarget[0]);
                        my[0] = btnFocusTarget[0].getHeight() / 2;
                    } catch (Throwable t) { btnFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { btnFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { btnFocusErr[0] = t; }
                }});
                if (btnFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] gFocus = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            gFocus[0] = btnFocusTarget[0].isFocusedFlag();
                        }});
                        gained = gFocus[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstButton fb = btnFocusTarget[0];
                            if (!fb.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstButton] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            // perf2-lazy：focusGained 首驱注册 FOCUS（+1）
                            assert registeredAnimators(fb.anim) == btnFocusRegBefore[0] + 1
                                    : "perf2-lazy：真实聚焦后 FOCUS 应首驱注册（+1）, got "
                                      + registeredAnimators(fb.anim);
                            fb.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            java.awt.image.BufferedImage b1 = paintToImageBt(fb);
                            // 左边缘中点 (0, h/2)：聚焦前为 1px borderBase 系边框，聚焦后为 1.5px 焦点墨
                            assert b0[0].getRGB(0, my[0]) != b1.getRGB(0, my[0]) : "聚焦后按钮边框像素必须变化";
                            Color bp = new Color(b1.getRGB(0, my[0]));
                            Color bInk = focusInk();
                            int bd = Math.abs(bp.getRed() - bInk.getRed()) + Math.abs(bp.getGreen() - bInk.getGreen())
                                    + Math.abs(bp.getBlue() - bInk.getBlue());
                            assert bd <= 90 : "聚焦边框应为焦点墨系, px=" + bp + " ink=" + bInk;
                        } catch (Throwable t) { btnFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { btnFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (btnFocusHolder[0] != null) { btnFocusHolder[0].dispose(); btnFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (btnFocusErr[0] != null) throw new RuntimeException(btnFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）
        String savedBtnFocusTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " button 焦点描边", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedBtnFocusTheme);
        }
        assert savedBtnFocusTheme.equals(theme().getName()) : "button 焦点矩阵后主题现场应恢复";

        // ---- link 变体（AntD link button）：互斥 / 无底无边像素 / 语义墨 + 下划线 / hover 加深 ----
        AstButton lk = new AstButton("链接按钮");
        lk.setPlain(true);
        lk.setTextStyle(true);
        lk.setLinkStyle(true);
        assert lk.isLinkStyle() && !lk.isPlain() && !lk.isTextStyle()
                : "link=true 应强制 plain=false 且 textStyle=false";
        lk.setPlain(true);
        assert !lk.isLinkStyle() && lk.isPlain() : "setPlain(true) 应清除 link";
        lk.setLinkStyle(true);
        lk.setTextStyle(true);
        assert !lk.isLinkStyle() && lk.isTextStyle() : "setTextStyle(true) 应清除 link";

        // 墨色矩阵：类型语义色 + hover 加深 10%（lerp 黑）全类型 × 双主题 ≥4.5:1，且 hover 有色变
        String savedLinkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (int t = 0; t < 6; t++) {
                    assertContrast(linkFg(t), theme().getFillBlank(), tn + " link fg type=" + t);
                    assertContrast(linkHoverFg(t), theme().getFillBlank(), tn + " link hover fg type=" + t);
                    assert !linkFg(t).equals(linkHoverFg(t))
                            : tn + " link hover 墨应加深变化 type=" + t;
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedLinkTheme);
        }
        assert savedLinkTheme.equals(theme().getName()) : "link 墨色矩阵后主题现场应恢复";

        // 离屏渲染：无底色/无边框像素（白底保持）+ 文字有色 + 下划线（基线下 1px 带）+ hover 像素变化
        final Throwable[] linkErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstButton pr = new AstButton("链接", AstButton.PRIMARY, false);
                    pr.setLinkStyle(true);
                    Dimension ps = pr.getPreferredSize();
                    pr.setSize(ps);
                    java.awt.image.BufferedImage i0 = new java.awt.image.BufferedImage(
                            ps.width, ps.height, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    Graphics2D lg0 = i0.createGraphics();
                    lg0.setColor(java.awt.Color.WHITE);
                    lg0.fillRect(0, 0, ps.width, ps.height);
                    try { pr.paint(lg0); } finally { lg0.dispose(); }
                    // 无底色：文字带上方行中段保持纯白；无边框：左缘中点保持纯白
                    assert new Color(i0.getRGB(ps.width / 2, 2)).equals(java.awt.Color.WHITE)
                            : "link 模式不应有底色像素: " + new Color(i0.getRGB(ps.width / 2, 2));
                    assert new Color(i0.getRGB(0, ps.height / 2)).equals(java.awt.Color.WHITE)
                            : "link 模式不应有边框像素: " + new Color(i0.getRGB(0, ps.height / 2));
                    // 文字有色 + 下划线在文字下方 1px（同一公式定位下划线行）
                    Font bf = pr.sizeFont(pr.size);
                    FontMetrics fm = pr.getFontMetrics(bf);
                    float baseY = (ps.height - fm.getHeight()) / 2f + fm.getAscent();
                    // 半像素容错：下划线是 1px BasicStroke 画在 float y 上，栅格落 floor 行（baseY+descent+1=n.5 时 Math.round 取 n+1 扫错侧，微软雅黑 14/高 32 按钮必现；2026-10-05 批七合并修复）
                    int uy = (int) Math.floor(baseY + fm.getDescent() + 1f);
                    int textRow = Math.max(1, (int) Math.floor(baseY)) - 2;   // 同上 floor 口径（半像素不扫错侧）
                    int textHits = 0, ulHits = 0;
                    for (int x = 1; x < ps.width - 1; x++) {
                        if (!new Color(i0.getRGB(x, textRow)).equals(java.awt.Color.WHITE)) textHits++;
                        boolean ulHere = uy < ps.height && !new Color(i0.getRGB(x, uy)).equals(java.awt.Color.WHITE);
                        if (!ulHere && uy + 1 < ps.height
                                && !new Color(i0.getRGB(x, uy + 1)).equals(java.awt.Color.WHITE)) ulHere = true;
                        if (ulHere) ulHits++;
                    }
                    assert textHits > 2 : "link 文字应有有色像素, hits=" + textHits;
                    assert ulHits > 2 : "link 下划线应在文字下方 1px 绘制, hits=" + ulHits;
                    // hover 色变：hover 进度 0→1 后整幅像素变化（文字 + 下划线同步加深）
                    pr.anim.setProgress(org.swelement.core.AnimationManager.HOVER, 1f);
                    java.awt.image.BufferedImage i1 = new java.awt.image.BufferedImage(
                            ps.width, ps.height, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    Graphics2D lg1 = i1.createGraphics();
                    lg1.setColor(java.awt.Color.WHITE);
                    lg1.fillRect(0, 0, ps.width, ps.height);
                    try { pr.paint(lg1); } finally { lg1.dispose(); }
                    assert !java.util.Arrays.equals(
                            i0.getRGB(0, 0, ps.width, ps.height, null, 0, ps.width),
                            i1.getRGB(0, 0, ps.width, ps.height, null, 0, ps.width))
                            : "link hover 后像素应变化（文字/下划线加深）";
                } catch (Throwable t) { linkErr[0] = t; }
            }});
        } catch (Throwable t) { linkErr[0] = t; }
        if (linkErr[0] != null) throw new RuntimeException(linkErr[0]);

        System.out.println("Button self-check OK");
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImageBt(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstButton("测试").selfCheck();
    }
}
