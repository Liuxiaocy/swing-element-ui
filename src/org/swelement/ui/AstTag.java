package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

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
 * - 三种样式：DARK(类型色实底白字)、LIGHT(浅色底深色字+浅色边框；dark 下派生深底浅字：
 *   底 lerp(类型色,fillBlank,0.85)、边 lerp(类型色,fillBlank,0.7)、字 ensureContrast(类型色,底,4.5)，
 *   light 主题三组仍为历史硬编码零变化)、PLAIN(页面底色芯片+类型色字/边框；
 *   light 下页面底色即白，与历史白底逐像素一致；dark 下芯片底随 fillBlank，文字派生类型色亮变体保可读)。
 * - 三种尺寸：LARGE(14px)、DEFAULT(12px)、SMALL(12px)，高度依次递减。
 * - 可关闭模式：右侧渲染 AstCloseButton，点击触发关闭收缩动画后回调 onClosed。
 * - 对比度：light/plain 模式下文字使用 DEEP_FG 深色变体，与对应背景对比度 &gt;= 4.5:1（WCAG AA）。
 */
public class AstTag extends AstDisplayComponent {
    /**
     * 标签类型（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code Type.PRIMARY.ordinal() == PRIMARY == 0}），旧 int 调用经
     * {@link #AstTag(String, int, boolean)} deprecated 通道继续可用；一致性由 selfCheck
     * 逐值断言守护（int 常量须保持字面值：switch-case 依赖编译期常量，不能取 ordinal()）。
     */
    public enum Type { PRIMARY, SUCCESS, WARNING, DANGER, INFO }

    /**
     * 标签样式（M3-12 常量体系统一）：枚举序数与旧 EFFECT_* 常量严格一致
     * （{@code Effect.PLAIN.ordinal() == EFFECT_PLAIN == 2}），旧 int 调用经
     * {@link #setEffect(int)} deprecated 通道继续可用；一致性由 selfCheck 逐值断言守护。
     */
    public enum Effect { DARK, LIGHT, PLAIN }

    /** 主题类型：蓝色。@deprecated 用 {@link Type#PRIMARY}。 */
    @Deprecated
    public static final int PRIMARY = 0;
    /** 主题类型：绿色。@deprecated 用 {@link Type#SUCCESS}。 */
    @Deprecated
    public static final int SUCCESS = 1;
    /** 主题类型：橙色。@deprecated 用 {@link Type#WARNING}。 */
    @Deprecated
    public static final int WARNING = 2;
    /** 主题类型：红色。@deprecated 用 {@link Type#DANGER}。 */
    @Deprecated
    public static final int DANGER = 3;
    /** 主题类型：灰色。@deprecated 用 {@link Type#INFO}。 */
    @Deprecated
    public static final int INFO = 4;

    /** 样式：深色实底白字。@deprecated 用 {@link Effect#DARK}。 */
    @Deprecated
    public static final int EFFECT_DARK = 0;
    /** 样式：浅色背景 + 深色文字 + 浅色边框（默认）。@deprecated 用 {@link Effect#LIGHT}。 */
    @Deprecated
    public static final int EFFECT_LIGHT = 1;
    /** 样式：页面底色芯片（light=白，dark=fillBlank）+ 类型色文字/边框。@deprecated 用 {@link Effect#PLAIN}。 */
    @Deprecated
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
    /** 各尺寸对应垂直内边距。
     * <p>间距 S3 裁定「SMALL VPAD 2→4」经核与自检「default > small height」断言冲突：
     * DEFAULT/SMALL 同用 fontSmall(14)（fm 高 19），DEFAULT=4*2+19=27、SMALL 现 2*2+19→
     * 由 CLOSE_SIZE+8=26 地板取 26；若 SMALL VPAD→4 则 SMALL=27 与 DEFAULT 档高并列，
     * 断言（档位高度递减，禁放宽）必挂——按红线（档位高度不动/断言禁放宽）优先，
     * SMALL VPAD 维持 2 待裁定（NEEDS_CONTEXT 已上报）。DEFAULT VPAD 4 维持（防超按钮档高）。 */
    private static final int[] SIZE_VPAD = {8, 4, 2};
    /** 各尺寸对应水平内边距 */
    private static final int[] SIZE_HPAD = {16, 10, 8};
    /** 各尺寸对应关闭按钮尺寸（评审批 D S-14：关闭钮热区偏小，下限统一 18） */
    private static final int[] CLOSE_SIZE = {18, 18, 18};
    /** 文字与关闭按钮间距（间距 S3/R5：4→8 = getSpaceSm() 尺码档，静态常量直取）。 */
    private static final int CLOSE_GAP = 8;
    /** 关闭按钮右侧安全距离（间距 S3/R5：6→8 = getSpaceSm() 尺码档，静态常量直取）。 */
    private static final int CLOSE_RIGHT = 8;

    /** LIGHT 样式的浅底/浅边/深墨一律取自 {@link org.swelement.core.ElementTheme} 的类型色 token
     *  （typeFill / typeBorder / typeTextDeep；light 语义为 Element light-9 / light-8 / 手调深墨，
     *  dark 主题由下方 lightBg()/lightBorder()/lightFg() 自行派生）。 */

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

    /** 标签类型。W10-T1 去 final：运行时 {@link #setType(Type)} 换色系（内部存 Type 序数）。 */
    private int type;
    /** 是否可关闭（构造后不可变） */
    private final boolean closable;
    /** 标签显示文本 */
    private String text;

    /**
     * 构造一个标签（推荐入口：类型安全的 {@link Type} 枚举）。
     *
     * @param text     标签文本
     * @param type     类型枚举（null 按 {@link Type#PRIMARY} 处理）
     * @param closable 是否可关闭
     */
    public AstTag(String text, Type type, boolean closable) {
        this(text, (type == null ? Type.PRIMARY : type).ordinal(), closable);
    }

    /**
     * 构造一个标签。
     *
     * @param text     标签文本
     * @param type     类型，{@link #PRIMARY} / {@link #SUCCESS} / {@link #WARNING} / {@link #DANGER} / {@link #INFO}
     * @param closable 是否可关闭
     * @deprecated 用 {@link #AstTag(String, Type, boolean)}（M3-12 常量枚举统一；
     *             int 值 = Type 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstTag(String text, int type, boolean closable) {
        if (type < 0 || type >= 5) // 批 C 范围校验：5 = Type.values().length，防 LIGHT_BG[type] 等 AIOOBE
            throw failConstruction("type must be 0-4: " + type);
        this.text = text == null ? "" : text;   // 2026-11-30 审计：null 文本曾致 getPreferredSize/paint NPE（AstCheckbox 同款归一）

        this.type = type;
        this.closable = closable;
        setLayout(null); // AstCloseButton 绝对定位，doLayout 摆放
    }

    /** 初始化动画寄存器：关闭收缩动画。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("close", theme().getAnimBase(), Easing::easeInOut);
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
     * plain 样式文字/关闭钮墨（绘制与自检共用同一公式，避免两套算法漂移）。
     * <p>plain 语义 = 页面底色芯片：light 下芯片底即白（fillBlank=#FFFFFF，与历史硬编码
     * 白底逐像素一致），沿用深色文字变体（历史值零变化）；dark 下芯片底随 fillBlank 变深，
     * DEEP_FG 深色变体对深底不可读，改从类型色沿"远离芯片底"方向派生亮变体（≥4.5:1）。</p>
     *
     * @return 当前主题下 plain 芯片的前景墨
     */
    Color plainFg() {
        if (!theme().isDark()) return org.swelement.core.ElementTheme.typeTextDeep(type);
        return org.swelement.core.ElementTheme.ensureContrast(
                darkBg(type), theme().getFillBlank(), 4.5f);
    }

    /**
     * LIGHT 样式芯片底（S-1 token 化；绘制与自检共用同一公式）。
     * <p>light 主题返回历史硬编码 LIGHT_BG[type]（零变化）；dark 派生
     * {@code lerp(类型色, fillBlank, 0.85)} —— 15% 类型色染入深底成深色 tint，
     * 不再是浮在深界面上的浅色块。</p>
     */
    Color lightBg() {
        if (!theme().isDark()) return org.swelement.core.ElementTheme.typeFill(type);
        return org.swelement.core.ElementTheme.lerp(darkBg(type), theme().getFillBlank(), 0.85f);
    }

    /**
     * LIGHT 样式芯片边（S-1 token 化）。
     * <p>light 主题返回历史硬编码 LIGHT_BORDER[type]（零变化）；dark 派生
     * {@code lerp(类型色, fillBlank, 0.7)} —— 比芯片底多一档类型色饱和度，与 EP
     * 「边比底更饱和」的层级关系一致。</p>
     */
    Color lightBorder() {
        if (!theme().isDark()) return org.swelement.core.ElementTheme.typeBorder(type);
        return org.swelement.core.ElementTheme.lerp(darkBg(type), theme().getFillBlank(), 0.7f);
    }

    /**
     * LIGHT 样式文字墨（S-1 token 化）。
     * <p>light 主题返回历史硬编码 DEEP_FG[type]（零变化）；dark 下浅色底深字不可读，
     * 派生 {@code ensureContrast(类型色, 芯片底, 4.5)} —— 深底上向亮派生的浅变体（深底浅字）。</p>
     */
    Color lightFg() {
        if (!theme().isDark()) return org.swelement.core.ElementTheme.typeTextDeep(type);
        return org.swelement.core.ElementTheme.ensureContrast(darkBg(type), lightBg(), 4.5f);
    }

    /**
     * 设置样式（推荐入口：类型安全的 {@link Effect} 枚举）。
     *
     * @param effect 样式枚举（null 按 {@link Effect#LIGHT} 处理）
     */
    public void setEffect(Effect effect) {
        setEffect((effect == null ? Effect.LIGHT : effect).ordinal());
    }

    /**
     * 设置样式。
     *
     * @param effect 样式常量，{@link #EFFECT_DARK} / {@link #EFFECT_LIGHT} / {@link #EFFECT_PLAIN}
     * @deprecated 用 {@link #setEffect(Effect)}（M3-12 常量枚举统一；int 值 = Effect 序数）
     */
    @Deprecated
    public void setEffect(int effect) {
        if (effect < 0 || effect >= 3) // 批 C 范围校验：3 = Effect.values().length
            throw new IllegalArgumentException("effect must be 0-2: " + effect);
        this.effect = effect;
        updateCloseColors();
        repaint();
    }

    /**
     * 运行时切换标签类型（W10-T1：final 解封——审计定缺陷修复口径，此前换色系只能
     * 销毁重建）。
     * <p>芯片底/边/字色全部在 paint 期按当前 type 从 token 派生
     * （{@code lightBg()/lightFg()/lightBorder()/plainFg()/darkBg()}），换 type 零特判
     * ——repaint 即生效（取法：paint 期派生已就位，setter 仅赋值，无构造期预计算可移）；
     * 可关闭标签的 × 墨是构建期快照（AstCloseButton），需 updateCloseColors 重刷
     * （与 {@link #setEffect(int)} 同口径）。</p>
     *
     * @param type 新类型，不可为 null
     * @throws IllegalArgumentException type 为 null
     */
    public void setType(Type type) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        this.type = type.ordinal();
        updateCloseColors();
        repaint();
    }

    /**
     * 获取当前标签类型（W10-T1 随 setType 配套的读口）。
     *
     * @return 类型枚举
     */
    public Type getType() { return Type.values()[type]; }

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
        text = t == null ? "" : t;   // 审计：null 归一空串（防度量/绘制 NPE）
        revalidate();
        repaint();
    }

    /**
     * 名称钩子：批次三 · 3b C 类写点改钩子（数据派生、每次取用即刷新——AstChart 先例；
     * 旧写点仅构造期执行一次，setText 不刷新缺陷随迁移天然修复）；名称 = 标签文本。
     */
    @Override
    protected String accessibleName() {
        return text;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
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
            // light: 深色变体 × 对应浅色底；plain: 与芯片文字同源墨（light 深变体/dark 亮变体）；
            // LIGHT: 与芯片文字同源（light 深变体/dark 浅变体）。hover 统一 TEXT_PRIMARY
            closeBtn.setColor(effect == EFFECT_PLAIN ? plainFg() : lightFg());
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

    /**
     * 主题运行时切换：重刷关闭钮墨（AstCloseButton 颜色是构建期快照属性，
     * 不随 paint 期读 token 的芯片本体自动跟随，参照 AstTransfer 对 JList 底色的处理）。
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (closeBtn != null) updateCloseColors();
        repaint();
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
                // 芯片底 = 页面底色 fillBlank（light=#FFFFFF 与旧硬编码白逐像素一致；dark 不再白芯片刺眼）
                bg = theme().getFillBlank(); fg = plainFg(); border = darkBg(type);
                break;
            default: // EFFECT_LIGHT（默认，向后兼容）
                // S-1：light 主题返回历史硬编码（零变化）；dark 派生深底浅字（lightBg/lightFg/lightBorder）
                bg = lightBg(); fg = lightFg(); border = lightBorder();
                break;
        }
        // 边框像素居中（2026-11-27 用户实测缺陷修复）：抗锯齿画笔下，整像素坐标的 1px 描边骑在
        // 像素边界上——左/上边缘一半落在组件外（单列半浓）、右/下摊成两列且末行/列半透明。
        // 形状取 .5 偏移（AstButton/AstInput 家族同款），描边恰落满 1 列/行、四边均匀。
        Shape chip = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 4, 4);
        g2.setColor(bg);
        g2.fill(chip);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(chip);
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
        // ---- null 文本归一（2026-11-30 审计：曾致 getPreferredSize/paint NPE）----
        {
            AstTag nt = new AstTag((String) null, AstTag.Type.PRIMARY, false);
            assert "".equals(nt.getText()) : "null 文本应归一空串, got " + nt.getText();
            nt.getPreferredSize();   // 不抛即过（修复前 FontDesignMetrics.stringWidth NPE）
            java.awt.image.BufferedImage nimg = new java.awt.image.BufferedImage(
                    60, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ng = nimg.createGraphics();
            try { nt.paint(ng); } finally { ng.dispose(); }   // 不抛即过（修复前 drawString NPE）
            nt.setText(null);
            assert "".equals(nt.getText()) : "setText(null) 应归一空串";
        }

        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量供 switch-case，漂移在此拦截）
        assert Type.values().length == 5 && Type.PRIMARY.ordinal() == PRIMARY
                && Type.SUCCESS.ordinal() == SUCCESS && Type.WARNING.ordinal() == WARNING
                && Type.DANGER.ordinal() == DANGER && Type.INFO.ordinal() == INFO
                : "Type 枚举序数须与旧 int 常量一致";
        assert Effect.values().length == 3 && Effect.DARK.ordinal() == EFFECT_DARK
                && Effect.LIGHT.ordinal() == EFFECT_LIGHT && Effect.PLAIN.ordinal() == EFFECT_PLAIN
                : "Effect 枚举序数须与旧 int 常量一致";
        // 对比度：light 与 plain 各 type 深色文字变体 vs 对应背景（墨/底均取 ElementTheme 类型色 token）
        for (int t = 0; t < 5; t++) {
            assertContrast(org.swelement.core.ElementTheme.typeTextDeep(t),
                    org.swelement.core.ElementTheme.typeFill(t), "tag light type=" + t);
            assertContrast(org.swelement.core.ElementTheme.typeTextDeep(t), Color.WHITE, "tag plain type=" + t);
            assertContrast(theme().getTextPrimary(),
                    org.swelement.core.ElementTheme.typeFill(t), "tag hover-x on light type=" + t);
        }
        // ---- plain 芯片底 token 化回归（dark 白底治理 C 类裁定）----
        // 芯片底随 fillBlank：light 两主题 fillBlank=#FFFFFF ⇒ 与旧硬编码白逐像素一致（零变化证据）；
        // dark 下芯片底=fillBlank 且不再纯白，前景经 plainFg() 派生（与绘制同一公式）对芯片底 ≥4.5:1。
        // 采样点 (3, h/2)：4px 圆角与 1px 描边之外、文字（SIZE_HPAD=10 起）之前，必为芯片填充底。
        String savedTagTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color fb = theme().getFillBlank();
                for (int t = 0; t < 5; t++) {
                    AstTag plainTag = new AstTag("标记", t, false);
                    plainTag.setEffect(AstTag.EFFECT_PLAIN);
                    Dimension pref = plainTag.getPreferredSize();
                    plainTag.setSize(pref); // 离屏绘制不走布局，须显式给 bounds
                    java.awt.image.BufferedImage timg = new java.awt.image.BufferedImage(
                            pref.width, pref.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D tg = timg.createGraphics();
                    try { plainTag.paintComponent(tg); } finally { tg.dispose(); }
                    int tp = timg.getRGB(3, timg.getHeight() / 2);
                    int dS = Math.abs(((tp >> 16) & 0xFF) - fb.getRed())
                            + Math.abs(((tp >> 8) & 0xFF) - fb.getGreen())
                            + Math.abs((tp & 0xFF) - fb.getBlue());
                    assert (tp >>> 24) > 200 && dS <= 6 : tn + " plain 芯片底应为 fillBlank, type=" + t
                            + " px=" + Integer.toHexString(tp) + " fb=" + fb;
                    if (theme().isDark()) {
                        assert (tp & 0xFFFFFF) != 0xFFFFFF : tn + " plain 芯片不应残留纯白底, type=" + t;
                        assertContrast(plainTag.plainFg(), fb, tn + " tag plain 亮变体 fg type=" + t);
                    }
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTagTheme);
        }
        assert savedTagTheme.equals(theme().getName()) : "AstTag plain 回归后主题现场应恢复";
        // ---- 边框像素居中（2026-11-27 用户实测缺陷修复）----
        // createGraphics 开抗锯齿 + STROKE_PURE：整像素坐标的 1px 描边骑在像素边界上——左/上边缘
        // 一半落在组件外（单列半浓）、右/下摊成两列（修复前 plain 实测：左/上 9FCEFF 半浓单列，
        // 右/下 409DFF+9FCEFF 两列）。像素居中（.5 偏移）描边后：四边中点处恰 1 列同色边框墨，
        // 内侧紧邻像素为芯片底。
        for (AstTag.Effect ef : new AstTag.Effect[]{AstTag.Effect.PLAIN, AstTag.Effect.LIGHT}) {
            for (AstTag.Type ty : AstTag.Type.values()) {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    try {
                        AstTag bt = new AstTag("标记", ty, false);
                        bt.setEffect(ef);
                        Dimension pref = bt.getPreferredSize();
                        bt.setSize(pref);
                        java.awt.image.BufferedImage bimg = new java.awt.image.BufferedImage(
                                pref.width, pref.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D bg2 = bimg.createGraphics();
                        try { bt.paintComponent(bg2); } finally { bg2.dispose(); }
                        int w = pref.width, h = pref.height, mx = w / 2, my = h / 2;
                        int left = bimg.getRGB(0, my), right = bimg.getRGB(w - 1, my);
                        int top = bimg.getRGB(mx, 0), bottom = bimg.getRGB(mx, h - 1);
                        Color chip = ef == AstTag.Effect.PLAIN ? theme().getFillBlank() : bt.lightBg();
                        String where = tn + " " + ef + " " + ty;
                        assert left == right && right == top && top == bottom
                                : where + " 边框四边中点应同色（均匀 1px）: L=" + Integer.toHexString(left)
                                + " R=" + Integer.toHexString(right) + " T=" + Integer.toHexString(top)
                                + " B=" + Integer.toHexString(bottom);
                        assert left != chip.getRGB() : where + " 边框墨不应与芯片底同色";
                        int[] inner = {bimg.getRGB(1, my), bimg.getRGB(w - 2, my),
                                bimg.getRGB(mx, 1), bimg.getRGB(mx, h - 2)};
                        for (int ip : inner)
                            assert ip == chip.getRGB() : where + " 边框内侧紧邻像素应为芯片底 " + chip
                                    + ", got " + Integer.toHexString(ip);
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedTagTheme);
                    }
                }
            }
        }
        assert savedTagTheme.equals(theme().getName()) : "AstTag 边框钉后主题现场应恢复";
        // ---- S-1 回归：LIGHT 效果底/边/字三组 token 化 ----
        // 1) light 主题零变化证据：lightBg/lightBorder/lightFg 必须与旧硬编码逐位一致
        //    （旧字面值改为断言侧锚点：token 表漂移在此拦下）
        String savedTagTheme2 = theme().getName();
        Color[] legacyBg = {new Color(0xECF5FF), new Color(0xF0F9EB), new Color(0xFDF6EC),
                new Color(0xFEF0F0), new Color(0xF4F4F5)};
        Color[] legacyBd = {new Color(0xD9ECFF), new Color(0xE1F3D8), new Color(0xFAECD8),
                new Color(0xFDE2E2), new Color(0xE9E9EB)};
        Color[] legacyFg = {new Color(0x1D6FB5), new Color(0x2D6B18), new Color(0x955D12),
                new Color(0xB83232), new Color(0x606266)};
        try {
            for (String tn : new String[]{"element-light"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (int t = 0; t < 5; t++) {
                    AstTag lt = new AstTag("标记", t, false);
                    lt.setEffect(AstTag.EFFECT_LIGHT);
                    assert lt.lightBg().getRGB() == legacyBg[t].getRGB()
                            : tn + " LIGHT 底零变化 type=" + t + " got=" + lt.lightBg();
                    assert lt.lightBorder().getRGB() == legacyBd[t].getRGB()
                            : tn + " LIGHT 边零变化 type=" + t + " got=" + lt.lightBorder();
                    assert lt.lightFg().getRGB() == legacyFg[t].getRGB()
                            : tn + " LIGHT 字零变化 type=" + t + " got=" + lt.lightFg();
                }
            }
            // 2) dark 主题：离屏渲染 LIGHT 标签，底像素 == 派生深底；字对底 ≥4.5:1；底不再是浅色
            for (String tn : new String[]{"element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (int t = 0; t < 5; t++) {
                    AstTag lt = new AstTag("标记", t, false);
                    lt.setEffect(AstTag.EFFECT_LIGHT);
                    Dimension pref = lt.getPreferredSize();
                    lt.setSize(pref);
                    java.awt.image.BufferedImage timg = new java.awt.image.BufferedImage(
                            pref.width, pref.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D tg = timg.createGraphics();
                    try { lt.paintComponent(tg); } finally { tg.dispose(); }
                    int tp = timg.getRGB(3, timg.getHeight() / 2);
                    Color bgExpect = lt.lightBg();
                    int dS = Math.abs(((tp >> 16) & 0xFF) - bgExpect.getRed())
                            + Math.abs(((tp >> 8) & 0xFF) - bgExpect.getGreen())
                            + Math.abs((tp & 0xFF) - bgExpect.getBlue());
                    assert (tp >>> 24) > 200 && dS <= 6 : tn + " LIGHT 芯片底应为派生深 tint, type=" + t
                            + " px=" + Integer.toHexString(tp) + " expect=" + bgExpect;
                    assert (tp & 0xFFFFFF) != (org.swelement.core.ElementTheme.typeFill(0).getRGB() & 0xFFFFFF)
                            : tn + " LIGHT 芯片不得残留浅色硬编码底, type=" + t;
                    assert org.swelement.core.ElementTheme.luminance(bgExpect) < 0.35f
                            : tn + " LIGHT 派生底应为深色面, type=" + t;
                    assertContrast(lt.lightFg(), bgExpect, tn + " tag LIGHT 派生字 type=" + t);
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTagTheme2);
        }
        assert savedTagTheme2.equals(theme().getName()) : "AstTag LIGHT 回归后主题现场应恢复";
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
        // 批 C：int 通道范围校验（防 LIGHT_BG[type]/effect 分支越界或静默漂移）
        boolean threwType = false;
        try { new AstTag("x", 5, false); } catch (IllegalArgumentException e) { threwType = true; }
        assert threwType : "type=5 必须抛 IllegalArgumentException";
        threwType = false;
        try { new AstTag("x", -1, false); } catch (IllegalArgumentException e) { threwType = true; }
        assert threwType : "type=-1 必须抛 IllegalArgumentException";
        boolean threwEffect = false;
        try { closable.setEffect(3); } catch (IllegalArgumentException e) { threwEffect = true; }
        assert threwEffect : "effect=3 必须抛 IllegalArgumentException";
        threwEffect = false;
        try { closable.setEffect(-1); } catch (IllegalArgumentException e) { threwEffect = true; }
        assert threwEffect : "effect=-1 必须抛 IllegalArgumentException";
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

        // ---- W10-T1：setType（final 解封——运行时换色系，paint 期 token 派生）----
        {
            String savedW10 = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-light");
                AstTag tt = new AstTag("运行时", AstTag.Type.PRIMARY, false);
                assert tt.getType() == AstTag.Type.PRIMARY : "钉前提：初始类型 PRIMARY";
                // 色等式先行（变异锚点：setType 不换 type / 不重派生时在此红）
                tt.setType(AstTag.Type.DANGER);
                int di = AstTag.Type.DANGER.ordinal();
                Color dangerFill = org.swelement.core.ElementTheme.typeFill(di);
                assert tt.lightBg().getRGB() == dangerFill.getRGB()
                        : "setType(DANGER) 后 LIGHT 底应按 DANGER 派生, got " + tt.lightBg();
                assert tt.lightFg().getRGB() == org.swelement.core.ElementTheme.typeTextDeep(di).getRGB()
                        : "setType(DANGER) 后 LIGHT 字应按 DANGER 派生, got " + tt.lightFg();
                assert tt.getType() == AstTag.Type.DANGER : "setType 后 getType()==DANGER";
                assertContrast(tt.lightFg(), tt.lightBg(), "tag runtime DANGER light");
                // 像素级：离屏 LIGHT 芯片底实绘 == DANGER 浅底（paint 确实重派生，非构造期快照）
                Dimension tpref = tt.getPreferredSize();
                tt.setSize(tpref);
                java.awt.image.BufferedImage tim = new java.awt.image.BufferedImage(
                        tpref.width, tpref.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D tg = tim.createGraphics();
                try { tt.paintComponent(tg); } finally { tg.dispose(); }
                int tp2 = tim.getRGB(3, tim.getHeight() / 2);
                int dS2 = Math.abs(((tp2 >> 16) & 0xFF) - dangerFill.getRed())
                        + Math.abs(((tp2 >> 8) & 0xFF) - dangerFill.getGreen())
                        + Math.abs((tp2 & 0xFF) - dangerFill.getBlue());
                assert (tp2 >>> 24) > 200 && dS2 <= 6
                        : "setType(DANGER) 后芯片底像素应按 DANGER 派生, px="
                          + Integer.toHexString(tp2) + " expect=" + dangerFill;
                // null IAE
                boolean ttThrew = false;
                try { tt.setType(null); } catch (IllegalArgumentException e) { ttThrew = true; }
                assert ttThrew : "setType(null) 应 IAE";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedW10);
            }
            assert savedW10.equals(theme().getName()) : "AstTag W10-T1 钉后主题现场应恢复";
        }

        System.out.println("AstTag self-check OK");
    }

    /**
     * 自检入口：对 PRIMARY 可关闭样例执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstTag("test", PRIMARY, false).selfCheck();
    }
}
