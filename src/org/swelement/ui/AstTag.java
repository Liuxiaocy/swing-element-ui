package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;

/**
 * 标签展示组件 — Element UI Tag 移植，支持类型、样式、尺寸及可关闭功能。
 *
 * 用法示例：
 * <pre>{@code
 * AstTag tag = new AstTag("标记", AstTag.PRIMARY, true);
 * tag.setOnClosed(() -> parent.remove(tag));
 * tag.setEffect(AstTag.EFFECT_DARK);
 * tag.setSize(AstTag.SIZE_SMALL);
 * frame.add(tag);
 * }</pre>
 *
 * 设计要点：
 * - 五种类型：PRIMARY(蓝)、SUCCESS(绿)、WARNING(橙)、DANGER(红)、INFO(灰)。
 * - 三种样式：DARK(深色实底白字)、LIGHT(浅色底深色字+浅色边框)、PLAIN(白底深色字+深色边框)。
 * - 三种尺寸：LARGE(14px)、DEFAULT(12px)、SMALL(12px)，高度依次递减。
 * - 可关闭模式：右侧渲染 AstCloseButton，点击触发关闭收缩动画后回调 onClosed。
 * - 对比度：light/plain 模式下文字使用 DEEP_FG 深色变体，与对应背景对比度 &gt;= 4.5:1（WCAG AA）。
 */
public class AstTag extends AstDisplayComponent {
    /** 主题类型：蓝色 */
    public static final int PRIMARY = 0;
    /** 主题类型：绿色 */
    public static final int SUCCESS = 1;
    /** 主题类型：橙色 */
    public static final int WARNING = 2;
    /** 主题类型：红色 */
    public static final int DANGER = 3;
    /** 主题类型：灰色 */
    public static final int INFO = 4;

    /** 样式：深色实底白字 */
    public static final int EFFECT_DARK = 0;
    /** 样式：浅色背景 + 深色文字 + 浅色边框（默认） */
    public static final int EFFECT_LIGHT = 1;
    /** 样式：白色背景 + 深色文字 + 深色边框 */
    public static final int EFFECT_PLAIN = 2;

    /** 尺寸：大（主题 base 档 16） */
    public static final int SIZE_LARGE = 0;
    /** 尺寸：默认（主题 small 档 14） */
    public static final int SIZE_DEFAULT = 1;
    /** 尺寸：小（主题 small 档 14） */
    public static final int SIZE_SMALL = 2;

    /** 各尺寸对应主题字体：大号 base(16)，默认/小号 small(14) */
    private Font sizeFont(int size) {
        return size == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }
    /** 各尺寸对应垂直内边距 */
    private static final int[] SIZE_VPAD = {8, 4, 2};
    /** 各尺寸对应水平内边距 */
    private static final int[] SIZE_HPAD = {16, 10, 8};
    /** 各尺寸对应关闭按钮尺寸 */
    private static final int[] CLOSE_SIZE = {16, 14, 12};
    /** 文字与关闭按钮间距 */
    private static final int CLOSE_GAP = 4;
    /** 关闭按钮右侧安全距离 */
    private static final int CLOSE_RIGHT = 6;

    /** LIGHT 样式下各类型的浅色背景色 */
    private static final Color[] LIGHT_BG = {new Color(0xECF5FF), new Color(0xF0F9EB), new Color(0xFDF6EC), new Color(0xFEF0F0), new Color(0xF4F4F5)};
    /** LIGHT 样式下各类型的浅色边框色 */
    private static final Color[] LIGHT_BORDER = {new Color(0xD9ECFF), new Color(0xE1F3D8), new Color(0xFAECD8), new Color(0xFDE2E2), new Color(0xE9E9EB)};
    /** 深色文字变体，浅色/白底上对比度 >= 4.5:1（取值同 Button PLAIN_FG） */
    private static final Color[] DEEP_FG = {new Color(0x1d6fb5), new Color(0x2d6b18), new Color(0x955d12), new Color(0xb83232), new Color(0x606266)};

    /** 关闭回调回调函数 */
    private Runnable onClosed;
    /** 关闭动画开始时的原始宽度 */
    private int origW, origH;
    /** 当前样式：DARK / LIGHT / PLAIN */
    private int effect = EFFECT_LIGHT;
    /** 当前尺寸：LARGE / DEFAULT / SMALL */
    private int size = SIZE_DEFAULT;
    /** 关闭按钮（可关闭标签才会创建） */
    private AstCloseButton closeBtn;

    /** 标签类型（构造后不可变） */
    private final int type;
    /** 是否可关闭（构造后不可变） */
    private final boolean closable;
    /** 标签显示文本 */
    private String text;

    /**
     * 构造一个标签。
     *
     * @param text     标签文本
     * @param type     类型，{@link #PRIMARY} / {@link #SUCCESS} / {@link #WARNING} / {@link #DANGER} / {@link #INFO}
     * @param closable 是否可关闭
     */
    public AstTag(String text, int type, boolean closable) {
        this.text = text;
        this.type = type;
        this.closable = closable;
        setLayout(null); // AstCloseButton 绝对定位，doLayout 摆放
    }

    /** 初始化动画寄存器：关闭收缩动画。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("close", 200, Easing::easeInOut);
    }

    /**
     * 获取指定类型的深色背景色。
     *
     * @param type 类型常量
     * @return 对应类型的主题色
     */
    private Color darkBg(int type) {
        Theme t = theme();
        switch (type) {
            case PRIMARY: return t.getPrimary();
            case SUCCESS: return t.getSuccess();
            case WARNING: return t.getWarning();
            case DANGER: return t.getDanger();
            default: return t.getInfo();
        }
    }

    /**
     * 设置样式。
     *
     * @param effect 样式常量，{@link #EFFECT_DARK} / {@link #EFFECT_LIGHT} / {@link #EFFECT_PLAIN}
     */
    public void setEffect(int effect) {
        this.effect = effect;
        updateCloseColors();
        repaint();
    }

    /**
     * 设置启用状态。
     *
     * @param enabled 是否启用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (closeBtn != null) closeBtn.setEnabled(enabled); // 禁用态：关闭 × 灰化且不可点
    }

    /**
     * 设置尺寸。
     *
     * @param size 尺寸常量，{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     */
    public void setSize(int size) {
        this.size = size;
        revalidate();
        repaint();
    }

    /**
     * 设置关闭动画完成后的回调函数。
     *
     * @param r 关闭回调，通常用于从父容器中移除该标签
     */
    public void setOnClosed(Runnable r) { this.onClosed = r; }

    /**
     * 设置标签文本。
     *
     * @param t 新文本
     */
    public void setText(String t) {
        text = t;
        revalidate();
        repaint();
    }

    /**
     * 获取当前标签文本。
     *
     * @return 当前标签文本
     */
    public String getText() { return text; }

    /**
     * 触发关闭动画：标签宽度收缩至 1px，动画完成后执行回调。
     *
     * @param onClosed 关闭完成后的回调函数
     */
    public void close(Runnable onClosed) {
        this.onClosed = onClosed;
        origW = getPreferredSize().width;
        origH = getPreferredSize().height;
        if (closeBtn != null) {
            closeBtn.setInteractive(false);
            closeBtn.setVisible(false);
        }
        anim.get("close").go(0f, 1f, () -> {
            if (this.onClosed != null) {
                Runnable r = this.onClosed;
                this.onClosed = null;
                r.run();
            }
        });
    }

    /** 根据当前样式更新关闭按钮的文字颜色。 */
    private void updateCloseColors() {
        if (closeBtn == null) return;
        if (effect == EFFECT_DARK) {
            // 白色 × 在彩色实底上 —— Element 标准实心设计，对比度为例外（见 spec 标注）
            closeBtn.setColor(Color.WHITE);
            closeBtn.setHoverColor(Color.WHITE);
        } else {
            // light: 深色变体 × 对应浅色底；plain: 深色变体 × 白底。hover 统一 TEXT_PRIMARY
            closeBtn.setColor(DEEP_FG[type]);
            closeBtn.setHoverColor(theme().getTextPrimary());
        }
    }

    /** 组件入窗口时创建关闭按钮（如可关闭模式）。 */
    @Override
    public void addNotify() {
        super.addNotify();
        if (closable && closeBtn == null) {
            closeBtn = new AstCloseButton(CLOSE_SIZE[size]);
            // 挂载前就被禁用的标签（如先 setEnabled(false) 再入窗口）：此处才创建 ×，
            // 必须同步当前启用状态，否则禁用标签上会出现可点击的 ×
            closeBtn.setEnabled(isEnabled());
            closeBtn.addActionListener(e -> close(onClosed != null ? onClosed : (Runnable) () -> {}));
            add(closeBtn);
            updateCloseColors();
            revalidate();
        }
    }

    /** 摆放关闭按钮到右侧。 */
    @Override
    public void doLayout() {
        super.doLayout();
        if (closeBtn != null && closeBtn.isVisible()) {
            int s = CLOSE_SIZE[size];
            closeBtn.setBounds(getWidth() - CLOSE_RIGHT - s, (getHeight() - s) / 2, s, s);
        }
    }

    /** 自绘标签：圆角矩形背景 + 边框 + 文字，支持 DARK / PLAIN / LIGHT 三种样式。 */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        // 关闭动画：根据进度收缩 preferredSize
        float closeProgress = anim.getProgress("close");
        if (closeProgress > 0f && origW > 0) {
            float w = origW * (1 - closeProgress);
            setPreferredSize(new Dimension(Math.max(1, Math.round(w)), origH));
            revalidate();
        }
        Color bg, fg, border;
        switch (effect) {
            case EFFECT_DARK:
                bg = darkBg(type); fg = Color.WHITE; border = darkBg(type); // 白字彩底：Element 标准实心，对比度例外
                break;
            case EFFECT_PLAIN:
                bg = Color.WHITE; fg = DEEP_FG[type]; border = darkBg(type);
                break;
            default: // EFFECT_LIGHT（默认，向后兼容）
                bg = LIGHT_BG[type]; fg = DEEP_FG[type]; border = LIGHT_BORDER[type];
                break;
        }
        g2.setColor(bg);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 4, 4);
        g2.setColor(border);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 4, 4);
        g2.setColor(fg);
        Font f = sizeFont(size);
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics(f);
        int rightInset = closable ? CLOSE_GAP + CLOSE_SIZE[size] + CLOSE_RIGHT : SIZE_HPAD[size];
        Shape oldClip = g2.getClip();
        g2.clipRect(0, 0, getWidth() - rightInset, getHeight()); // 文字不与 AstCloseButton 重叠
        g2.drawString(text, SIZE_HPAD[size], (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
        g2.setClip(oldClip);
        g2.dispose();
    }

    /** 计算 preferred size：文本宽度 + 内边距 + 关闭按钮（如可关闭）。 */
    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        Font f = sizeFont(size);
        FontMetrics fm = getFontMetrics(f);
        int w = SIZE_HPAD[size] + fm.stringWidth(text)
                + (closable ? CLOSE_GAP + CLOSE_SIZE[size] + CLOSE_RIGHT : SIZE_HPAD[size]);
        int h = Math.max(SIZE_VPAD[size] * 2 + fm.getHeight(), CLOSE_SIZE[size] + 8);
        return new Dimension(w, h);
    }

    /** 自检：验证对比度、预禁用状态同步、preferredSize 尊重、尺寸三档、关闭按钮位置、点击关闭回调等。 */
    @Override
    protected void selfCheck() {
        // 对比度：light 与 plain 各 type 深色文字变体 vs 对应背景
        for (int t = 0; t < 5; t++) {
            assertContrast(DEEP_FG[t], LIGHT_BG[t], "tag light type=" + t);
            assertContrast(DEEP_FG[t], Color.WHITE, "tag plain type=" + t);
            assertContrast(theme().getTextPrimary(), LIGHT_BG[t], "tag hover-x on light type=" + t);
        }
        // 挂载前禁用：addNotify 创建的 × 必须同步禁用态（否则禁用标签上出现可点的 ×）
        // 场景：容器先 setEnabled(false) 再入窗口（AstSelect 禁用态多选即如此）
        final Throwable[] errPre = {null};
        final JFrame[] preHolder = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = new JFrame();
                preHolder[0] = f;
                JPanel p = new JPanel();
                AstTag c = new AstTag("预禁用", AstTag.INFO, true);
                c.setEnabled(false); // 关键：addNotify 之前禁用
                p.add(c);
                f.add(p);
                f.pack();
                assert c.getComponentCount() == 1 : "pre-disabled tag should still create its close button";
                assert !c.getComponent(0).isEnabled()
                        : "close button created in addNotify must inherit the pre-set disabled state";
            });
        } catch (Throwable t) { errPre[0] = t; }
        // finally 收尾：断言失败也要 dispose，否则 AWT 非 daemon 线程吊住 JVM，
        // 表现为「卡死到 timeout」，真实断言信息被掩盖
        finally {
            try {
                SwingUtilities.invokeAndWait(() -> {
                    if (preHolder[0] != null) { preHolder[0].dispose(); preHolder[0] = null; }
                });
            } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (errPre[0] != null) throw new RuntimeException(errPre[0]);
        // 显式 setPreferredSize 必须被尊重（close 收缩动画依赖此：Animator 通过 setPreferredSize 驱动）
        AstTag shrink = new AstTag("标签", AstTag.PRIMARY, false);
        shrink.setPreferredSize(new Dimension(1, 26));
        assert shrink.getPreferredSize().equals(new Dimension(1, 26))
                : "explicitly-set preferred size must be honored by getPreferredSize";
        // 可关闭 AstTag 更宽（为 AstCloseButton 预留）
        AstTag plain = new AstTag("标签", AstTag.PRIMARY, false);
        AstTag closable = new AstTag("标签", AstTag.PRIMARY, true);
        assert closable.getPreferredSize().width > plain.getPreferredSize().width
                : "closable tag must reserve width for close button";
        // effect 切换不抛异常
        closable.setEffect(AstTag.EFFECT_DARK);
        closable.setEffect(AstTag.EFFECT_PLAIN);
        closable.setEffect(AstTag.EFFECT_LIGHT);
        // 尺寸三档高度递减
        AstTag l = new AstTag("尺寸", AstTag.INFO, false); l.setSize(AstTag.SIZE_LARGE);
        AstTag d = new AstTag("尺寸", AstTag.INFO, false);
        AstTag s = new AstTag("尺寸", AstTag.INFO, false); s.setSize(AstTag.SIZE_SMALL);
        assert l.getPreferredSize().height > d.getPreferredSize().height : "large > default height";
        assert d.getPreferredSize().height > s.getPreferredSize().height : "default > small height";
        // 加入窗口后 AstCloseButton 子组件存在且位于右侧
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = new JFrame();
                JPanel p = new JPanel();
                AstTag c = new AstTag("可关闭", AstTag.SUCCESS, true);
                p.add(c);
                f.add(p);
                f.pack();
                assert c.getComponentCount() == 1 && c.getComponent(0) instanceof AstCloseButton
                        : "close button child present, count=" + c.getComponentCount();
                Component cb = c.getComponent(0);
                assert cb.getX() + cb.getWidth() <= c.getWidth() && cb.getX() > c.getWidth() / 2
                        : "close button on right side, x=" + cb.getX();
                // 禁用 AstTag → 关闭按钮灰化且不可点（setEnabled 联动）
                c.setEnabled(false);
                assert !cb.contains(cb.getWidth() / 2, cb.getHeight() / 2) : "disabled AstTag → close button not clickable";
                c.setEnabled(true);
                f.dispose();
            });
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // 点击 AstCloseButton 触发关闭动画并回调 onClosed（primary close 路径）
        // 注意：基类 removeNotify 现为 stopAll（保留注册），dispose 需显式调用；
        // 本组件关闭时仍需在动画完成后再 dispose 窗口
        final Throwable[] err2 = {null};
        final boolean[] closed = {false};
        final JFrame[] holder = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = new JFrame();
                holder[0] = f;
                JPanel p = new JPanel();
                AstTag c = new AstTag("可关闭", AstTag.SUCCESS, true);
                c.setOnClosed(() -> closed[0] = true);
                p.add(c);
                f.add(p);
                f.pack();
                Component cb = c.getComponent(0);
                cb.dispatchEvent(new MouseEvent(cb, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, cb.getWidth() / 2, cb.getHeight() / 2, 1, false));
            });
            Thread.sleep(400); // 等待 ~200ms 关闭动画完成
            if (holder[0] != null) holder[0].dispose();
        } catch (Throwable t) { err2[0] = t; }
        if (err2[0] != null) throw new RuntimeException(err2[0]);
        assert closed[0] : "clicking close button should fire onClosed after close animation";
        System.out.println("AstTag self-check OK");
    }

    public static void main(String[] args) {
        new AstTag("test", PRIMARY, false).selfCheck();
    }
}
