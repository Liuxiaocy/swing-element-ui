package org.swelement.framework;

import org.swelement.core.AnimationManager;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.Toolkit;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Swing Element UI 组件顶层基类。
 * <p>
 * 所有组件均继承自此类，提供以下基础能力：
 * <ul>
 *   <li>动画管理器（AnimationManager）的持有与生命周期管理</li>
 *   <li>主题系统的自动接入与变更监听（构造期注册 + addNotify 幂等重挂，remove/re-add 循环后不丢通知）；
 *       语言通道（AstMessages）同款对称——出层期间错过的切换在重新入层时补发一次（W8-T1 ①）</li>
 *   <li>抗锯齿 Graphics2D 创建</li>
 *   <li>颜色插值、圆角矩形绘制、居中文本绘制等通用绘制辅助</li>
 *   <li>移出显示层级时停止动画（removeNotify→stopAll，保留注册与进度）；明确销毁由调用方显式调用 dispose</li>
 * </ul>
 * <p>
 * 子类必须实现 {@link #selfCheck()} 自检方法。
 */
public abstract class AstAbstractComponent extends JComponent
        implements ThemeManager.ThemeChangeListener,
        org.swelement.framework.util.AstMessages.LocaleChangeListener {

    /** 动画管理器，管理本组件的所有命名动画 */
    protected final AnimationManager anim;

    /**
     * 获取动画通道进度（公共访问器——跨包测试/组合件访问 anim 用。
     * IDEA 编译器对 protected 跨实例访问比 javac 严格，公共访问器根治病灶）。
     *
     * @param channel 通道名
     * @return 进度（0..1；未注册通道返回 0）
     */
    public float getAnimationProgress(String channel) {
        return anim.getProgress(channel);
    }

    /**
     * 构造方法：初始化动画管理器、设置不透明、注册主题监听、调用初始化钩子。
     * <p>
     * 构造期注册保证"尚未入层的组件"也跟随主题切换（AstTable 等缓存 Swing 子组件
     * 底色的组件依赖此通知刷新缓存）；addNotify 再次注册由 ThemeManager 去重幂等。
     */
    protected AstAbstractComponent() {
        this.anim = new AnimationManager(this);
        setOpaque(false);
        ThemeManager.ensureDefaultTheme();
        // 2026-11-30 间距/暗色审计（用户实测：暗色滚动条背景仍白底）——库初始化即全局安装
        // 主题化滚动条 UI（开箱即用；demo 的开关按钮仍可 restore 回退）。只影响之后新建的滚动条。
        AstScrollBarUI.installGlobally();
        this.lastThemeSeen = ThemeManager.getCurrent();
        ThemeManager.addThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.addLocaleChangeListener(this);   // 批二十四 V2：语言切换自动刷新广播
        this.lastLocaleSeen = org.swelement.framework.util.AstMessages.getLocale();   // W8-T1 ①：补发判据锚定（lastThemeSeen 同款）
        initComponent();
    }

    /**
     * 构造器里的参数校验失败时用它抛（规范 §9.2）：先把自己从主题、语言两个进程级注册表里摘掉，
     * 再返回要抛的异常。基类构造器先登记监听、后跑子类构造体，直接 {@code throw new IllegalArgumentException}
     * 会让构造了一半的对象留在注册表里，继续接收广播。
     * <p>只摘监听，不调 {@link #dispose()}——那会触发子类钩子 {@link #onDispose()}，而子类字段还没初始化完。
     * 调用点保持 {@code throw failConstruction(message)} 的写法：编译器据此知道后面的代码不会执行。
     *
     * @param message 异常消息
     * @return 待抛出的 IllegalArgumentException
     */
    protected final IllegalArgumentException failConstruction(String message) {
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        return new IllegalArgumentException(message);
    }

    /**
     * 校验写在别的方法里时用它：构造器把参数交给会校验的 setter 或辅助方法，调用处写成
     * {@code try { ... } catch (RuntimeException e) { throw failConstruction(e); }}——先摘监听，
     * 再把那个异常原样抛出，类型和消息都不变。
     *
     * @param e 构造期间抛出的异常
     * @return 同一个异常
     */
    protected final RuntimeException failConstruction(RuntimeException e) {
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        return e;
    }

    // ==================== 语义无障碍（规范 §3.8，批次三 · 3a） ====================

    /**
     * 无障碍上下文（覆写 java.awt.Component 的字段直返默认——JDK 8 的 JComponent 并未覆写，
     * 未覆写的自定义组件返回 null，读屏完全不可见；本覆写把全库组件一次性拉到有语义）。
     * 惰性创建，写回 JComponent 自带的 {@code accessibleContext} 字段（既有 38 处组件覆写同模式）。
     */
    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleAstComponent();
        return accessibleContext;
    }

    /**
     * 组件声明无障碍角色（子类覆写；默认 {@link AccessibleRole#PANEL}——展示/容器件在批次三 · 3b
     * 逐个声明具体角色前的保底）。交互件在 {@link org.swelement.framework.AstInteractiveComponent}
     * 之上还应给出具体控件角色（按钮/复选框/开关等，设计文档 §4 映射表）。
     *
     * @return 当前组件的无障碍角色
     */
    protected AccessibleRole accessibleRole() {
        return AccessibleRole.PANEL;
    }

    /**
     * 名称钩子（子类覆写返回派生名称；默认 null=无名）。显式 {@code setAccessibleName} 设置的
     * 名称优先于本钩子（见 {@link AccessibleAstComponent#getAccessibleName()}）。
     *
     * @return 派生无障碍名称，null 表示未提供
     */
    protected String accessibleName() {
        return null;
    }

    /**
     * 基类无障碍上下文：角色经 {@link #accessibleRole()} 钩子声明；名称先取显式设置的
     * {@code accessibleName} 属性，未设时回落 {@link #accessibleName()} 钩子。
     * protected 非 static：供交互基类的 {@code AccessibleAstInteractive} 继承扩展。
     */
    protected class AccessibleAstComponent extends JComponent.AccessibleJComponent {
        /** 角色来自组件钩子（设计文档 §3）。 */
        @Override
        public AccessibleRole getAccessibleRole() {
            return accessibleRole();
        }

        /** 显式名称优先，否则走组件的派生名称钩子。 */
        @Override
        public String getAccessibleName() {
            String explicit = super.getAccessibleName();
            return explicit != null ? explicit : AstAbstractComponent.this.accessibleName();
        }
    }

    // ==================== 主题 ====================

    /**
     * 获取当前主题。
     *
     * @return 当前主题实例
     */
    protected Theme theme() {
        return ThemeManager.getCurrent();
    }

    /**
     * 主题变更钩子，子类可重写以响应主题变化。
     * 默认行为为重绘组件。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        repaint();
    }

    /**
     * 主题变更回调（ThemeChangeListener 接口实现）。
     * final 方法，禁止重写；子类应重写 {@link #onThemeUpdated(Theme, Theme)}。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override
    public final void onThemeChanged(Theme oldTheme, Theme newTheme) {
        lastThemeSeen = newTheme;
        onThemeUpdated(oldTheme, newTheme);
    }

    /**
     * 语言变更钩子（批二十四 V2），子类可重写以响应 {@link AstMessages#setLocale}。
     * 默认行为 revalidate + repaint：paint 期取文案的组件（图表轴/标注/自绘标签）
     * 白得刷新；构造期缓存文案到子组件的组件应重写本钩重建文本（如重灌标签/重建行区）。
     *
     * @param oldLocale 旧语言
     * @param newLocale 新语言
     */
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        revalidate();
        repaint();
    }

    /** 语言变更回调（LocaleChangeListener 接口实现；final——子类重写 {@link #onLocaleUpdated}）。 */
    @Override
    public final void onLocaleChanged(java.util.Locale oldLocale, java.util.Locale newLocale) {
        lastLocaleSeen = newLocale;   // W8-T1 ①：补发判据随回调刷新（onThemeChanged 同款）
        onLocaleUpdated(oldLocale, newLocale);
    }

    // ==================== 初始化钩子 ====================

    /**
     * 组件初始化钩子，在构造函数末尾调用。
     * 子类可重写以执行初始化逻辑（如注册动画、安装监听器等）。
     */
    protected void initComponent() { }

    // ==================== 绘制辅助 ====================

    // ==================== 桌面 AA 提示静态缓存（perf 2026-09-29） ====================
    // 原实现每组件每 paint 查一次 Toolkit.getDesktopProperty("awt.font.desktophints")
    // （Toolkit 内部含属性查找与 Map 构造），整窗重绘时每帧重复数百次；该属性只在
    // 系统显示设置变化时改变，故静态缓存一次读取的快照，并经 Toolkit 属性变更钩子
    // 即时失效——显示设置热切换（ClearType 开关/DPI 变化）后下次 paint 自动取新值。

    /** 缓存的桌面文字 AA 提示快照（防御性拷贝）；null=尚未读取，空表=无可用提示。 */
    private static volatile Map<RenderingHints.Key, Object> desktopHintsCache;

    static {
        Toolkit.getDefaultToolkit().addPropertyChangeListener("awt.font.desktophints",
                new PropertyChangeListener() {
                    @Override
                    public void propertyChange(PropertyChangeEvent evt) {
                        desktopHintsCache = null;   // 失效：下次 paint 重读新值
                    }
                });
    }

    /** 一次性读取桌面 AA 提示并快照；缺失或类型异常时返回空表（调用方回落 LCD_HRGB）。 */
    private static Map<RenderingHints.Key, Object> readDesktopHints() {
        Object raw = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (raw instanceof Map) {
            try {
                @SuppressWarnings("unchecked")
                Map<RenderingHints.Key, Object> hints = (Map<RenderingHints.Key, Object>) raw;
                return new HashMap<RenderingHints.Key, Object>(hints);   // 快照：与 Toolkit 内部 Map 解耦
            } catch (ClassCastException ignored) {
                // 非 JDK 期望的 map 类型，保持默认
            }
        }
        return Collections.emptyMap();
    }

    /**
     * 创建带抗锯齿设置的 Graphics2D 副本。
     * <p>
     * 设置以下 RenderingHint：
     * <ul>
     *   <li>KEY_ANTIALIASING → VALUE_ANTIALIAS_ON（几何抗锯齿）</li>
     *   <li>KEY_TEXT_ANTIALIASING → VALUE_TEXT_ANTIALIAS_ON（文字抗锯齿）</li>
     *   <li>KEY_STROKE_CONTROL → VALUE_STROKE_PURE（描边精度控制）</li>
     * </ul>
     * <p>
     * 文字抗锯齿优先级：若系统桌面提供了 {@code awt.font.desktophints}
     * （如 Windows 的 LCD 亚像素渲染），则以系统提示覆盖上述灰度默认值；
     * 桌面提示不可用（headless 等）时静默保持灰度 AA 默认值。
     * <p>
     * perf 2026-09-29：桌面提示经静态缓存读取（原为每组件每 paint 实时查询），
     * 渲染结果逐位不变；缓存经 Toolkit 属性变更钩子失效。
     * <p>
     * 调用者使用完毕后必须调用 dispose() 释放资源。
     *
     * @param g 原始 Graphics 对象
     * @return 配置好抗锯齿的 Graphics2D 副本
     */
    protected Graphics2D createGraphics(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        // 文字抗锯齿：优先系统桌面提示（Windows ClearType 亚像素）；缺失时回落 LCD_HRGB，
        // 避免灰度 VALUE_TEXT_ANTIALIAS_ON 在小字号下锯齿明显。
        Map<RenderingHints.Key, Object> hints = desktopHintsCache;
        if (hints == null) {
            hints = readDesktopHints();
            desktopHintsCache = hints;
        }
        boolean hasTextAA = false;
        if (!hints.isEmpty()) {
            g2.addRenderingHints(hints);
            hasTextAA = hints.containsKey(RenderingHints.KEY_TEXT_ANTIALIASING);
        }
        if (!hasTextAA) {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        }
        return g2;
    }

    /**
     * 颜色插值（RGBA 四通道线性插值）。
     * <p>
     * 对红、绿、蓝、alpha 四个通道分别进行线性插值，返回新的 Color 对象。
     *
     * @param a 起始颜色
     * @param b 结束颜色
     * @param t 插值因子 [0, 1]，0 返回 a，1 返回 b
     * @return 插值后的颜色
     */
    protected Color lerp(Color a, Color b, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int r = (int) (a.getRed() + (b.getRed() - a.getRed()) * clamped + 0.5f);
        int g = (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * clamped + 0.5f);
        int bl = (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * clamped + 0.5f);
        int alpha = (int) (a.getAlpha() + (b.getAlpha() - a.getAlpha()) * clamped + 0.5f);
        return new Color(
                Math.max(0, Math.min(255, r)),
                Math.max(0, Math.min(255, g)),
                Math.max(0, Math.min(255, bl)),
                Math.max(0, Math.min(255, alpha))
        );
    }

    /**
     * 填充圆角矩形。
     * <p>
     * 使用 RoundRectangle2D.Float 绘制，arcWidth 和 arcHeight 均为 radius * 2
     * （Swing 圆角矩形参数为直径，传入 radius 语义更直观）。
     *
     * @param g2     Graphics2D 对象
     * @param x      左上角 x 坐标
     * @param y      左上角 y 坐标
     * @param w      宽度
     * @param h      高度
     * @param radius 圆角半径
     */
    protected void fillRoundRect(Graphics2D g2, int x, int y, int w, int h, int radius) {
        float arc = radius * 2f;
        g2.fill(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
    }

    /**
     * 绘制圆角矩形边框。
     * <p>
     * 使用 RoundRectangle2D.Float 绘制，arcWidth 和 arcHeight 均为 radius * 2
     * （Swing 圆角矩形参数为直径，传入 radius 语义更直观）。
     *
     * @param g2     Graphics2D 对象
     * @param x      左上角 x 坐标
     * @param y      左上角 y 坐标
     * @param w      宽度
     * @param h      高度
     * @param radius 圆角半径
     */
    protected void drawRoundRect(Graphics2D g2, int x, int y, int w, int h, int radius) {
        float arc = radius * 2f;
        g2.draw(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
    }

    /**
     * 水平居中文本绘制。
     * <p>
     * 以 (x, baselineY) 为参考点，在指定宽度内水平居中绘制文本。
     * 文本基线位于 baselineY。
     *
     * @param g2        Graphics2D 对象
     * @param text      要绘制的文本
     * @param x         区域左边界 x 坐标
     * @param width     区域宽度
     * @param baselineY 文本基线 y 坐标
     */
    protected void drawCenteredText(Graphics2D g2, String text, int x, int width, float baselineY) {
        FontMetrics fm = g2.getFontMetrics();
        int textWidth = fm.stringWidth(text);
        float textX = x + (width - textWidth) / 2f;
        g2.drawString(text, textX, baselineY);
    }

    /**
     * 获取主题基础圆角半径。
     *
     * @return 基础圆角半径（像素）
     */
    protected int radius() {
        return theme().getRadiusBase();
    }

    // ==================== 自检工具 ====================

    /**
     * 计算 WCAG 相对亮度。
     *
     * @param c 颜色
     * @return 相对亮度值 [0, 1]
     */
    protected float luminance(Color c) {
        return ElementTheme.luminance(c);   // WCAG 数学单源（审核：双实现合并）
    }

    /**
     * 计算两个颜色的对比度。
     *
     * @param a 颜色 a
     * @param b 颜色 b
     * @return 对比度值
     */
    protected float contrastRatio(Color a, Color b) {
        return ElementTheme.contrastRatio(a, b);   // WCAG 数学单源（审核：双实现合并）
    }

    /**
     * 对比度断言（WCAG AA 4.5:1）。
     * 实现收敛于 ElementTheme（2026-10-30 R9）：唯一数学实现见
     * {@link ElementTheme#assertContrast(Color, Color, String)}。
     *
     * @param fg    前景色
     * @param bg    背景色
     * @param where 位置描述
     */
    protected void assertContrast(Color fg, Color bg, String where) {
        assertContrast(fg, bg, where, 4.5f);
    }

    /**
     * 指定最小比例的对比度断言。
     * <p>
     * 实现收敛于 ElementTheme（2026-10-30 R9）——本方法为单行委托，唯一数学实现见
     * {@link ElementTheme#assertContrast(Color, Color, String, float)}（判定口径与失败消息
     * 逐字一致）。perf 性质随委托保留：被委托方将对比度计算内联进 assert 表达式，
     * 非 {@code -ea} 时零计算（原实现无条件先算 2×6 次 pow，全库每帧数百次调用属纯浪费）。
     *
     * @param fg       前景色
     * @param bg       背景色
     * @param where    位置描述
     * @param minRatio 最小对比度比例
     */
    protected void assertContrast(Color fg, Color bg, String where, float minRatio) {
        ElementTheme.assertContrast(fg, bg, where, minRatio);
    }

    /**
     * 根据背景色自动选择文字颜色（白/textPrimary/黑三候选，WCAG AA ≥4.5）。
     * <p>
     * 策略已统一（视觉轮 2026-09-28）：委托 {@link ElementTheme#pickTextColorForBg(Color)}
     * 单源实现（WHITE → textPrimary → BLACK 择优），旧白/黑二候选版删除。经全 2^24 色域 ×
     * 双主题扫描证明两版逐位等价（textPrimary 分支在两内置主题的 textPrimary 亮度下不可达），
     * 统一不产生任何渲染像素变化。
     *
     * @param bg 背景色
     * @return 最合适的文字色
     */
    protected Color pickTextColorForBg(Color bg) {
        return ElementTheme.pickTextColorForBg(bg);
    }

    // （srgb 私有实现已删除：WCAG 数学合并到 ElementTheme 单源，见 luminance/contrastRatio）


    // ==================== 生命周期 ====================

    /**
     * 组件加入显示层级时调用：重新注册主题变更监听（幂等，ThemeManager 按 identity 去重）。
     * <p>
     * 修复缺陷：旧实现只在构造期注册、removeNotify 摘除后无处重挂——组件经
     * JTabbedPane 切页、动态表单重挂一次后，切主题永久不再重绘。现构造期注册
     * （覆盖未入层组件的缓存刷新契约，见 AstTable）+ 本方法重挂，配合 ThemeManager
     * 去重保证 remove/re-add 循环后监听恰好一条。
     * 子类重写此方法时必须调用 {@code super.addNotify()}。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        if (disposed) return;   // A1：dispose 终态不重挂全局广播（防死而复生半僵态）
        ThemeManager.addThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.addLocaleChangeListener(this);
        Theme cur = ThemeManager.getCurrent();
        if (cur != lastThemeSeen) {          // 出层期间主题确实变了（身份比较：同名同实例）
            Theme missed = lastThemeSeen;
            lastThemeSeen = cur;
            onThemeUpdated(missed, cur);     // 补发一次（old≠new 保证）
        }
        // W8-T1 ①：语言通道对称补发（镜像主题通道 Wave5 ④）——出层期间 missed 的语言切换
        // 重新入层时补发一次，根治 onLocaleUpdated 派生缓存件的陈旧窗口（dispose 早退守卫
        // 已在方法首覆盖）
        java.util.Locale curL = org.swelement.framework.util.AstMessages.getLocale();
        if (curL != lastLocaleSeen) {        // 出层期间语言确实变了（身份比较——主题通道同款）
            java.util.Locale missedL = lastLocaleSeen;
            lastLocaleSeen = curL;
            onLocaleUpdated(missedL, curL);  // 补发一次（old≠new 保证）
        }
    }

    /**
     * 组件从 UI 层次结构中移除时调用。
     * <p>
     * 负责清理本组件注册的全局资源，包括：
     * <ul>
     *   <li>取消主题变更监听，避免内存泄漏</li>
     *   <li>停止所有进行中的动画，并复位瞬态状态（hover/active/press/focus）进度，
     *       持久状态（selected 等）保留；移出再加回后可继续播放，且无半程底色残留；
     *       明确销毁由调用方显式调用 dispose</li>
     * </ul>
     * 子类重写此方法时必须调用 {@code super.removeNotify()}。
     */
    @Override
    public void removeNotify() {
        super.removeNotify();
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        anim.stopAll();
        // 瞬态指针/焦点状态复位：re-add 后不得残留半程底色（SELECTED 等持久状态保留）
        anim.setProgress(AnimationManager.HOVER, 0f);
        anim.setProgress(AnimationManager.ACTIVE, 0f);
        anim.setProgress(AnimationManager.PRESS, 0f);
        anim.setProgress(AnimationManager.FOCUS, 0f);
    }

    // ==================== 显式销毁（A1 · 2026-10-26，spec 2026-10-26-dispose-lifecycle） ====================

    /** dispose 终态标记（addNotify 重挂拦截）。 */
    private boolean disposed;

    /** 最近一次经主题回调看到的主题实例（Wave5 ④补发判据）。出层期间（removeNotify
     *  已摘除广播）的主题切换收不到 onThemeUpdated；重新入层时据此补发一次，
     *  根治子类 onThemeUpdated 派生缓存（29 件）的陈旧窗口。 */
    private Theme lastThemeSeen;

    /** 最近一次经语言回调看到的语言实例（W8-T1 ①补发判据——镜像 lastThemeSeen）。出层期间
     *  （removeNotify 已摘除广播）的语言切换收不到 onLocaleUpdated；重新入层时据此补发一次，
     *  根治子类 onLocaleUpdated 派生缓存（构造期缓存文案/重灌行区）的陈旧窗口。 */
    private java.util.Locale lastLocaleSeen;

    /**
     * 明确销毁（业务终局，幂等）：注销全局广播监听（主题/语言）+ 停全部动画 + 置终态，
     * 最后调用子类钩 {@link #onDispose()}。
     * <p>与 {@link #removeNotify()} 分工：removeNotify 是<b>出树瞬态停摆</b>（可复活——重挂后
     * 广播与动画恢复）；dispose 是<b>终态</b>——此后 addNotify 不再重挂全局广播（防死而复生
     * 半僵态），但 Swing 本地操作（add/repaint/validate 等）照常不抛——资源收口而非对象失效，
     * V1 不引入 use-after-dispose 异常（决策见 spec §4）。</p>
     * <p>双轨口径：显式 dispose 是确定性第一道；全局广播注册表已弱引用化（防呆兜底），
     * 除注册表外无强引用的离屏组件随 GC 自动出表。</p>
     */
    public final void dispose() {
        if (disposed) return;
        disposed = true;
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        anim.stopAll();
        onDispose();
    }

    /**
     * 子类销毁钩（dispose 尾部调用）：释放自持资源——周期 Timer、弹层全局注册、在途 worker
     * 句柄等。实现<b>必须调用 {@code super.onDispose()}</b>。默认空实现。
     */
    protected void onDispose() { }

    /**
     * 是否已销毁（终态；入树/出树不改变）。
     *
     * @return true 表示已 dispose
     */
    public final boolean isDisposed() { return disposed; }

    // ==================== 自检 ====================

    /**
     * 自检方法，每个具体组件必须实现。
     * <p>
     * 用于验证组件在各种状态下的正确性（如对比度、布局等）。
     * 仅在 -ea（开启断言）时生效。
     */
    protected abstract void selfCheck();

    // ==================== 生命周期自检 ====================

    /**
     * 自检：removeNotify 后动画注册保留（stopAll 语义），re-add 后 hover 仍可播放。
     * 背景：曾用 anim.dispose() 清空注册，组件移出显示层级再加回（JTabbedPane 切换、
     * 动态表单重挂）后所有动画永久失效（见设计文档 §7.1）。
     */
    static void selfCheckRemoveNotify() throws Exception {
        final java.util.concurrent.atomic.AtomicReference<AstInteractiveComponent> compRef =
                new java.util.concurrent.atomic.AtomicReference<AstInteractiveComponent>();
        final javax.swing.JFrame[] frameHolder = new javax.swing.JFrame[1];
        final java.util.List<String> themeLog = new java.util.ArrayList<>();
        final java.util.List<String> localeLog = new java.util.ArrayList<>();   // W8-T1 ①：语言通道补发契约可观测
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInteractiveComponent comp = new AstInteractiveComponent() {
                @Override protected void selfCheck() { }
                /** 记录每次主题回调的 old->new 对（Wave5 ④：补发契约可观测）。 */
                @Override protected void onThemeUpdated(org.swelement.core.theme.Theme o,
                                                       org.swelement.core.theme.Theme n) {
                    themeLog.add(o.getName() + "->" + n.getName());
                }
                /** 记录每次语言回调的 old->new 对（W8-T1 ①：补发契约可观测）。 */
                @Override protected void onLocaleUpdated(java.util.Locale o, java.util.Locale n) {
                    localeLog.add(o + "->" + n);
                }
            };
            javax.swing.JFrame frame = new javax.swing.JFrame("removeNotify self-check");
            frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            frame.getContentPane().add(comp);
            frame.setSize(200, 100);
            frame.setVisible(true);
            compRef.set(comp);
            frameHolder[0] = frame;
        }});

        AstInteractiveComponent comp = compRef.get();
        assert comp.anim.has(AnimationManager.HOVER) : "add 后基类应已注册 HOVER";
        // perf2-lazy 通用锚：纯交互组件构造期仅 HOVER 一个通道（ACTIVE/FOCUS/SELECTED 首驱点注册）
        assert AstInteractiveComponent.registeredAnimators(comp.anim) == 1
                : "perf2-lazy：交互组件构造期应仅注册 HOVER, got "
                  + AstInteractiveComponent.registeredAnimators(comp.anim);

        // 语言现场锚点（W8-T1 ①）：全程 try/finally 恢复——断言失败也不污染后续自检的语言现场。
        final java.util.Locale savedLocale = org.swelement.framework.util.AstMessages.getLocale();
        final java.util.Locale initialLocale = savedLocale;
        final java.util.Locale otherLocale = java.util.Locale.ENGLISH.equals(initialLocale)
                ? java.util.Locale.JAPANESE : java.util.Locale.ENGLISH;
        try {
            // 主题监听对称性：入层收通知 → 出层停通知 → 重入层恢复。旧实现构造期一次性
            // 注册、removeNotify 摘除后无处重挂——JTabbedPane 切页/动态表单重挂一次后，
            // 切主题该组件永久不再重绘。
            final String initialTheme = ThemeManager.getCurrent().getName();
            final String otherTheme = "element-light".equals(initialTheme) ? "element-dark" : "element-light";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ThemeManager.setCurrent(otherTheme);
                org.swelement.framework.util.AstMessages.setLocale(otherLocale);
            }});
            assert themeLog.size() == 1 : "入层后应收到主题变更通知, got " + themeLog.size();
            assert localeLog.size() == 1 : "入层后应收到语言变更通知, got " + localeLog.size();

            // remove：注册必须保留（原 dispose 语义会清空）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameHolder[0].getContentPane().remove(compRef.get());
            }});
            assert comp.anim.has(AnimationManager.HOVER) : "removeNotify 后动画注册不应被清空";
            assert !comp.anim.get(AnimationManager.HOVER).isRunning() : "removeNotify 后动画应已停止";

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ThemeManager.setCurrent(initialTheme);
                org.swelement.framework.util.AstMessages.setLocale(initialLocale);   // 出层期间 missed
            }});
            assert themeLog.size() == 1 : "出层后不得再收主题变更通知（removeNotify 摘除生效）, got " + themeLog.size();
            assert localeLog.size() == 1 : "出层后不得再收语言变更通知（removeNotify 摘除生效）, got " + localeLog.size();

            // re-add：hover 仍可播放
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameHolder[0].getContentPane().add(compRef.get());
                frameHolder[0].revalidate();
            }});
            // Wave5 ④：出层期间 missed 的主题切换，重新入层时补发一次（old=dark→new=light，
            // old≠new 保证）——修复 29 件 onThemeUpdated 派生缓存件的陈旧窗口
            assert themeLog.size() == 2 : "re-add 应补发出层期间错过的主题切换, got " + themeLog.size();
            assert themeLog.get(1).equals(otherTheme + "->" + initialTheme)
                    : "补发参数应为 (missed, current), got " + themeLog.get(1);
            // W8-T1 ①：出层期间 missed 的语言切换，重新入层时对称补发一次（old=other→new=initial，
            // equals 均异保证 old≠new）——镜像主题通道 Wave5 ④补发，根治 onLocaleUpdated 派生缓存
            // （构造期缓存文案/重灌行区件）的陈旧窗口
            assert localeLog.size() == 2 : "re-add 应补发出层期间错过的语言切换, got " + localeLog.size();
            assert localeLog.get(1).equals(otherLocale + "->" + initialLocale)
                    : "语言补发参数应为 (missed, current), got " + localeLog.get(1);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ThemeManager.setCurrent(otherTheme);
                org.swelement.framework.util.AstMessages.setLocale(otherLocale);
            }});
            assert themeLog.size() == 3 : "re-add 后主题通知必须恢复（JTabbedPane 切页/动态表单重挂场景）, got " + themeLog.size();
            assert localeLog.size() == 3 : "re-add 后语言通知必须恢复（JTabbedPane 切页/动态表单重挂场景）, got " + localeLog.size();
            comp.anim.start(AnimationManager.HOVER);
            assert comp.anim.get(AnimationManager.HOVER).isRunning() : "re-add 后 hover 动画应可播放";
            comp.anim.stopAll();

            // removeNotify 复位瞬态状态：hover 进行中移除 → 进度归零（SELECTED 保留）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                compRef.get().anim.setProgress(AnimationManager.SELECTED, 1f);
                compRef.get().anim.setProgress(AnimationManager.HOVER, 0.5f); // 模拟 hover 已进行到半程
                compRef.get().anim.start(AnimationManager.HOVER);
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameHolder[0].getContentPane().remove(compRef.get());
            }});
            assert comp.anim.getProgress(AnimationManager.HOVER) == 0f : "移除后 hover 进度应复位为 0";
            assert comp.anim.getProgress(AnimationManager.SELECTED) == 1f : "持久状态 SELECTED 不得复位";

            // W8-T1 ① 反钉：出层期间语言未变（missed 不存在）→ re-add 不得补发（判据=确实错过）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameHolder[0].getContentPane().add(compRef.get());
                frameHolder[0].revalidate();
            }});
            assert localeLog.size() == 3 : "无语言变化时 re-add 不得补发语言切换, got " + localeLog.size();

            // ---- A1（2026-10-26）：dispose 终态契约（幂等 / 钩子恰一次 / 入树不复活）----
            final int[] disposeHooks = {0};
            AstAbstractComponent dead = new AstAbstractComponent() {
                @Override protected void selfCheck() { }
                /** 记录钩子调用次数。 */
                @Override protected void onDispose() { disposeHooks[0]++; }
            };
            assert !dead.isDisposed() : "构造后非终态";
            dead.dispose();
            assert dead.isDisposed() : "dispose 后进入终态";
            assert disposeHooks[0] == 1 : "onDispose 钩子应恰调用一次";
            dead.dispose();   // 幂等
            assert disposeHooks[0] == 1 : "重复 dispose 不得重复回调钩子";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                frameHolder[0].getContentPane().add(dead);
                frameHolder[0].revalidate();
            }});
            assert dead.isDisposed() : "终态后入树不得复活（addNotify 重挂被终态拦截）";

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ThemeManager.setCurrent(initialTheme);   // 恢复主题现场（comp 已回层，仅复位全局）
                frameHolder[0].dispose();
            }});
        } finally {
            // W8-T1 ①：语言现场恢复（无论断言成败；锚点取于任何 setLocale 之前——selfCheck 既有恢复纪律）
            org.swelement.framework.util.AstMessages.setLocale(savedLocale);
        }
        System.out.println("AstAbstractComponent self-check OK");
    }

    /**
     * 自检：createGraphics 应用系统桌面文字 AA 提示（LCD 亚像素），无则回落灰度 AA。
     */
    static void selfCheckGraphics() {
        AstInteractiveComponent comp = new AstInteractiveComponent() {
            @Override protected void selfCheck() { }
        };
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2 = comp.createGraphics(img.getGraphics());
        try {
            Object hints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            Object actual = g2.getRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING);
            if (hints instanceof java.util.Map) {
                @SuppressWarnings("unchecked")
                java.util.Map<java.awt.RenderingHints.Key, Object> map = (java.util.Map<java.awt.RenderingHints.Key, Object>) hints;
                Object expected = map.get(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING);
                if (expected != null) {
                    assert expected.equals(actual) : "desktophints 存在时文字 AA 应取系统值, expected=" + expected + " actual=" + actual;
                } else {
                    assert java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB.equals(actual) : "无 TEXT 键时回落 LCD_HRGB";
                }
            } else {
                assert java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB.equals(actual) : "无 desktophints 时回落 LCD_HRGB";
            }
        } finally {
            g2.dispose();
        }
        // perf 2026-09-29：桌面提示静态缓存——首用后已填充，且与即时读取逐键一致
        //（防缓存错值/陈值；热切换正确性由 Toolkit 属性变更钩子失效保证）
        Map<RenderingHints.Key, Object> cachedHints = desktopHintsCache;
        assert cachedHints != null : "createGraphics 首用后桌面 AA 提示缓存应已填充";
        Object liveHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (liveHints instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<RenderingHints.Key, Object> liveMap = (Map<RenderingHints.Key, Object>) liveHints;
            assert cachedHints.keySet().equals(liveMap.keySet())
                    : "缓存键集应与即时读取一致, cached=" + cachedHints.keySet() + " live=" + liveMap.keySet();
            for (Map.Entry<RenderingHints.Key, Object> e : cachedHints.entrySet()) {
                Object liveVal = liveMap.get(e.getKey());
                assert e.getValue() == null ? liveVal == null : e.getValue().equals(liveVal)
                        : "缓存值应与即时读取一致, key=" + e.getKey();
            }
        } else {
            assert cachedHints.isEmpty() : "无桌面提示时缓存应为空表";
        }
        System.out.println("AstAbstractComponent graphics self-check OK");
    }

    /**
     * 自检入口：先跑图形环境缓存自检（{@code selfCheckGraphics}：缓存表与即时读取
     * 一致性、无桌面时空表），再跑 removeNotify 生命周期自检（{@code selfCheckRemoveNotify}）。
     *
     * @param args 命令行参数（未使用）
     * @throws Exception 自检断言失败或等待中断时
     */
    public static void main(String[] args) throws Exception {
        selfCheckGraphics();
        selfCheckRemoveNotify();
    }
}
