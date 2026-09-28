package org.swelement.framework;

import org.swelement.core.AnimationManager;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

import javax.swing.JComponent;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.Toolkit;
import java.util.Map;

/**
 * Swing Element UI 组件顶层基类。
 * <p>
 * 所有组件均继承自此类，提供以下基础能力：
 * <ul>
 *   <li>动画管理器（AnimationManager）的持有与生命周期管理</li>
 *   <li>主题系统的自动接入与变更监听（构造期注册 + addNotify 幂等重挂，remove/re-add 循环后不丢通知）</li>
 *   <li>抗锯齿 Graphics2D 创建</li>
 *   <li>颜色插值、圆角矩形绘制、居中文本绘制等通用绘制辅助</li>
 *   <li>移出显示层级时停止动画（removeNotify→stopAll，保留注册与进度）；明确销毁由调用方显式调用 dispose</li>
 * </ul>
 * <p>
 * 子类必须实现 {@link #selfCheck()} 自检方法。
 */
public abstract class AstAbstractComponent extends JComponent
        implements ThemeManager.ThemeChangeListener {

    /** 动画管理器，管理本组件的所有命名动画 */
    protected final AnimationManager anim;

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
        ThemeManager.addThemeChangeListener(this);
        initComponent();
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
        onThemeUpdated(oldTheme, newTheme);
    }

    // ==================== 初始化钩子 ====================

    /**
     * 组件初始化钩子，在构造函数末尾调用。
     * 子类可重写以执行初始化逻辑（如注册动画、安装监听器等）。
     */
    protected void initComponent() { }

    // ==================== 绘制辅助 ====================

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
        Object desktopHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        boolean hasTextAA = false;
        if (desktopHints instanceof Map) {
            try {
                @SuppressWarnings("unchecked")
                Map<RenderingHints.Key, Object> hints = (Map<RenderingHints.Key, Object>) desktopHints;
                g2.addRenderingHints(hints);
                hasTextAA = hints.containsKey(RenderingHints.KEY_TEXT_ANTIALIASING);
            } catch (ClassCastException ignored) {
                // 非 JDK 期望的 map 类型，保持默认
            }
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
        return 0.2126f * srgb(c.getRed())
                + 0.7152f * srgb(c.getGreen())
                + 0.0722f * srgb(c.getBlue());
    }

    /**
     * 计算两个颜色的对比度。
     *
     * @param a 颜色 a
     * @param b 颜色 b
     * @return 对比度值
     */
    protected float contrastRatio(Color a, Color b) {
        float l1 = luminance(a);
        float l2 = luminance(b);
        float lighter = Math.max(l1, l2);
        float darker = Math.min(l1, l2);
        return (lighter + 0.05f) / (darker + 0.05f);
    }

    /**
     * 对比度断言（WCAG AA 4.5:1）。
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
     *
     * @param fg       前景色
     * @param bg       背景色
     * @param where    位置描述
     * @param minRatio 最小对比度比例
     */
    protected void assertContrast(Color fg, Color bg, String where, float minRatio) {
        float ratio = contrastRatio(fg, bg);
        assert ratio >= minRatio : "[CONTRAST FAIL " + where + "] ratio="
                + String.format("%.2f", ratio) + " (need >= " + String.format("%.2f", minRatio) + ")"
                + " fg=RGB(" + fg.getRed() + "," + fg.getGreen() + "," + fg.getBlue() + ")"
                + " bg=RGB(" + bg.getRed() + "," + bg.getGreen() + "," + bg.getBlue() + ")";
    }

    /**
     * 根据背景色自动选择文字颜色（白/黑）。
     *
     * @param bg 背景色
     * @return 最合适的文字色
     */
    protected Color pickTextColorForBg(Color bg) {
        float rW = contrastRatio(Color.WHITE, bg);
        float rB = contrastRatio(Color.BLACK, bg);
        if (rW >= 4.5f && rW >= rB) return Color.WHITE;
        if (rB >= 4.5f) return Color.BLACK;
        return rW >= rB ? Color.WHITE : Color.BLACK;
    }

    /**
     * sRGB 线性化转换。
     * <p>
     * 将 8 位 sRGB 颜色分量值转换为线性空间值，用于 WCAG 2.1 相对亮度计算。
     * 低值区间使用线性近似，高值区间使用 gamma 2.4 幂函数。
     *
     * @param v 8 位颜色分量值 [0, 255]
     * @return 线性化后的分量值 [0, 1]
     */
    private static float srgb(int v) {
        float vv = v / 255f;
        return vv <= 0.03928f ? vv / 12.92f : (float) Math.pow((vv + 0.055) / 1.055, 2.4);
    }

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
        ThemeManager.addThemeChangeListener(this);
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
        anim.stopAll();
        // 瞬态指针/焦点状态复位：re-add 后不得残留半程底色（SELECTED 等持久状态保留）
        anim.setProgress(AnimationManager.HOVER, 0f);
        anim.setProgress(AnimationManager.ACTIVE, 0f);
        anim.setProgress(AnimationManager.PRESS, 0f);
        anim.setProgress(AnimationManager.FOCUS, 0f);
    }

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
        final int[] themeHits = {0};
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInteractiveComponent comp = new AstInteractiveComponent() {
                @Override protected void selfCheck() { }
                @Override protected void onThemeUpdated(org.swelement.core.theme.Theme o,
                                                       org.swelement.core.theme.Theme n) {
                    themeHits[0]++;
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

        // 主题监听对称性：入层收通知 → 出层停通知 → 重入层恢复。旧实现构造期一次性
        // 注册、removeNotify 摘除后无处重挂——JTabbedPane 切页/动态表单重挂一次后，
        // 切主题该组件永久不再重绘。
        final String initialTheme = ThemeManager.getCurrent().getName();
        final String otherTheme = "element-light".equals(initialTheme) ? "element-dark" : "element-light";
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            ThemeManager.setCurrent(otherTheme);
        }});
        assert themeHits[0] == 1 : "入层后应收到主题变更通知, got " + themeHits[0];

        // remove：注册必须保留（原 dispose 语义会清空）
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].getContentPane().remove(compRef.get());
        }});
        assert comp.anim.has(AnimationManager.HOVER) : "removeNotify 后动画注册不应被清空";
        assert !comp.anim.get(AnimationManager.HOVER).isRunning() : "removeNotify 后动画应已停止";

        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            ThemeManager.setCurrent(initialTheme);
        }});
        assert themeHits[0] == 1 : "出层后不得再收主题变更通知（removeNotify 摘除生效）, got " + themeHits[0];

        // re-add：hover 仍可播放
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].getContentPane().add(compRef.get());
            frameHolder[0].revalidate();
        }});
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            ThemeManager.setCurrent(otherTheme);
        }});
        assert themeHits[0] == 2 : "re-add 后主题通知必须恢复（JTabbedPane 切页/动态表单重挂场景）, got " + themeHits[0];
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

        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            ThemeManager.setCurrent(initialTheme);   // 恢复主题现场（此时组件已出层，仅复位全局）
            frameHolder[0].dispose();
        }});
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
        System.out.println("AstAbstractComponent graphics self-check OK");
    }

    public static void main(String[] args) throws Exception {
        selfCheckGraphics();
        selfCheckRemoveNotify();
    }
}
