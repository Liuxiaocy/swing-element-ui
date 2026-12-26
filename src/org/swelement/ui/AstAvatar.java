package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 头像组件 — Element UI Avatar 的 Java Swing 实现。
 *
 * <p>用于展示用户头像、首字母或自定义图标，支持圆形和方形两种形状。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>三种尺寸：小号（32px）、默认（40px）、大号（64px）</li>
 *   <li>两种形状：圆形（CIRCLE）和圆角方形（SQUARE）</li>
 *   <li>三种内容模式：单字符首字母（自动分配背景色）、双字符文本、图片图标</li>
 *   <li>右上角支持角标（Badge），可显示未读数量或红点</li>
 *   <li>鼠标悬停时带边框高亮动画</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 单字符首字母头像（自动分配背景色）
 * AstAvatar avatar1 = new AstAvatar('张', AstAvatar.SIZE_DEFAULT, AstAvatar.CIRCLE);
 *
 * // 双字符文本头像（自定义背景色）
 * AstAvatar avatar2 = new AstAvatar(new Color(0x409EFF), "AB", AstAvatar.SIZE_DEFAULT, AstAvatar.SQUARE);
 *
 * // 图片图标头像
 * AstAvatar avatar3 = new AstAvatar(new ImageIcon("photo.png"), AstAvatar.SIZE_LARGE, AstAvatar.CIRCLE);
 *
 * // 带未读角标
 * avatar1.setBadgeCount(5);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>继承自 {@link AstDisplayComponent}，组件边界比头像大 {@value #BADGE_PAD}px，为角标预留绘制空间</li>
 *   <li>文本最多显示 2 个字符，居中绘制</li>
 *   <li>悬停动画通过 hover 进度插值背景亮度和边框透明度</li>
 *   <li>文字颜色自动选择（深底白字/浅底深字），并通过 {@code assertContrast} 确保对比度达标</li>
 * </ul>
 */
public class AstAvatar extends AstDisplayComponent {
    /**
     * 头像形状（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code AvatarShape.SQUARE.ordinal() == SQUARE == 1}），旧 int 调用经
     * {@link #AstAvatar(char, int, int)} 等 deprecated 通道继续可用；一致性由
     * selfCheck 逐值断言守护。命名避开 Shape：本类绘制代码以简单名使用
     * {@link java.awt.Shape}，嵌套同名枚举会遮蔽 java.awt.* 的 on-demand 导入。
     */
    public enum AvatarShape { CIRCLE, SQUARE }

    /**
     * 图片适配模式（W14-T1，Element UI avatar fit 语义）：仅作用于图标模式（text 模式不适用）。
     * <ul>
     *   <li>{@link #CONTAIN} — 既有口径：图标原样居中绘制、不缩放填充（默认值，
     *       构造路径行为零变化）；</li>
     *   <li>{@link #COVER} — 等比放大至铺满头像（scale = max(size/w, size/h)），
     *       超出部分沿头像形状路径裁剪（圆形/方形同一裁剪路径）。</li>
     * </ul>
     */
    public enum Fit { CONTAIN, COVER }

    /** 圆形头像。@deprecated 用 {@link AvatarShape#CIRCLE}。 */
    @Deprecated
    public static final int CIRCLE = 0, /** 圆角方形头像。@deprecated 用 {@link AvatarShape#SQUARE}。 */ SQUARE = 1;
    /** 小号尺寸（32px）。 */
    public static final int SIZE_SMALL = 32,
        /** 默认尺寸（40px）。 */ SIZE_DEFAULT = 40,
        /** 大号尺寸（64px）。 */ SIZE_LARGE = 64;
    /**
     * 角标外扩边距：组件边界比头像大一圈，给右上角角标完整的绘制空间。
     * <p>否则角标上半部超出组件 bounds 被 Swing 裁剪（只显示下半圆）。
     * 间距 S3/R5：外扩 12→16 = getSpaceMd() 尺码档（与 {@link AstBadge#PAD} 同值双文件联动）。</p>
     */
    public static final int BADGE_PAD = 16;

    /** 头像尺寸（像素）。 */
    private final int size;
    /** 头像形状（CIRCLE 或 SQUARE）。 */
    private final int shape;
    /** 背景填充色；null = 主题占位底（fillBase，paint 期解析，随主题运行时切换）。 */
    private final Color bg;
    /** 文本内容（首字母或双字符）。W14-T1 解封：{@link #setText(String)} 运行时可改。 */
    private String text;
    /** 图标（可为 null，表示使用文本模式）。W14-T1 解封：{@link #setIcon(ImageIcon)} 运行时可换。 */
    private ImageIcon icon;
    /**
     * 图片适配模式（默认 {@link Fit#CONTAIN} = 既有口径零变化）。
     * W14-T1：{@link #setFit(Fit)} 运行时可切。
     */
    private Fit fit = Fit.CONTAIN;
    /** 右上角角标组件。 */
    private final AstBadge badge;

    /**
     * 使用单字符构造头像（推荐入口：类型安全的 {@link AvatarShape} 枚举），
     * 自动根据字符分配背景色。
     *
     * @param c     用于显示的单个字符（取首字母）
     * @param size  尺寸，使用 {@link #SIZE_SMALL}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_LARGE}
     * @param shape 形状枚举（null 按 {@link AvatarShape#CIRCLE} 处理）
     */
    public AstAvatar(char c, int size, AvatarShape shape) {
        this(c, size, (shape == null ? AvatarShape.CIRCLE : shape).ordinal());
    }

    /**
     * 使用单字符构造头像，自动根据字符分配背景色。
     *
     * @param c     用于显示的单个字符（取首字母）
     * @param size  尺寸，使用 {@link #SIZE_SMALL}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_LARGE}
     * @param shape 形状，使用 {@link #CIRCLE} 或 {@link #SQUARE}
     * @deprecated 用 {@link #AstAvatar(char, int, AvatarShape)}（M3-12 常量枚举统一；
     *             int 值 = AvatarShape 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstAvatar(char c, int size, int shape) {
        this(ColorFactory.pick(c), String.valueOf(c), null, size, shape);
    }

    /**
     * 使用自定义文本和背景色构造头像（推荐入口：类型安全的 {@link AvatarShape} 枚举）。
     *
     * @param bg    背景填充色
     * @param text  显示文本（最多取前 2 个字符）
     * @param size  尺寸
     * @param shape 形状枚举（null 按 {@link AvatarShape#CIRCLE} 处理）
     */
    public AstAvatar(Color bg, String text, int size, AvatarShape shape) {
        this(bg, text, size, (shape == null ? AvatarShape.CIRCLE : shape).ordinal());
    }

    /**
     * 使用自定义文本和背景色构造头像。
     *
     * @param bg    背景填充色
     * @param text  显示文本（最多取前 2 个字符）
     * @param size  尺寸
     * @param shape 形状
     * @deprecated 用 {@link #AstAvatar(Color, String, int, AvatarShape)}（M3-12 常量枚举统一；
     *             int 值 = AvatarShape 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstAvatar(Color bg, String text, int size, int shape) {
        this(bg, text, null, size, shape);
    }

    /**
     * 使用图片图标构造头像（推荐入口：类型安全的 {@link AvatarShape} 枚举）。
     * <p>背景填充色取主题占位底（{@code fillBase}）：图片完整覆盖时底色不可见，
     * 只在图片缺失/透明像素处露出（无图占位态）；dark 下不再使用旧硬编码白底。</p>
     *
     * @param icon  图片图标
     * @param size  尺寸
     * @param shape 形状枚举（null 按 {@link AvatarShape#CIRCLE} 处理）
     */
    public AstAvatar(ImageIcon icon, int size, AvatarShape shape) {
        this(icon, size, (shape == null ? AvatarShape.CIRCLE : shape).ordinal());
    }

    /**
     * 使用图片图标构造头像。
     * <p>背景填充色取主题占位底（{@code fillBase}）：图片完整覆盖时底色不可见，
     * 只在图片缺失/透明像素处露出（无图占位态）；dark 下不再使用旧硬编码白底。</p>
     *
     * @param icon  图片图标
     * @param size  尺寸
     * @param shape 形状
     * @deprecated 用 {@link #AstAvatar(ImageIcon, int, AvatarShape)}（M3-12 常量枚举统一；
     *             int 值 = AvatarShape 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstAvatar(ImageIcon icon, int size, int shape) {
        this(null, "", icon, size, shape); // null bg = 主题占位底，paint 期解析（随主题切换）
    }

    /**
     * 内部统一构造方法，初始化所有字段并配置角标组件。
     *
     * @param bg    背景填充色
     * @param text  显示文本
     * @param icon  图片图标（可为 null）
     * @param size  尺寸
     * @param shape 形状
     */
    private AstAvatar(Color bg, String text, ImageIcon icon, int size, int shape) {
        this.bg = bg; this.text = text == null ? "" : text; this.icon = icon;
        this.size = size; this.shape = shape;
        this.badge = new AstBadge();
        setLayout(null);
        add(badge);
        JLabel ph = new JLabel();
        ph.setPreferredSize(new Dimension(Math.max(1,size-28), Math.max(1,size-28)));
        badge.setContent(ph);
        badge.setDot(false);
        badge.setCount(0);
    }

    /**
     * 初始化组件，注册悬停动画并添加鼠标事件监听。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
        addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    anim.goTo("hover", 1f);
                }
            }
            public void mouseExited(MouseEvent e) {
                anim.goTo("hover", 0f);
            }
        });
    }

    /**
     * 设置角标显示的未读数量。
     *
     * @param n 未读数量，0 表示隐藏角标
     */
    public void setBadgeCount(int n)    { badge.setCount(n); }

    /**
     * 设置角标是否显示为红点模式（无数字）。
     *
     * @param b {@code true} 显示红点，{@code false} 显示数字
     */
    public void setBadgeDot(boolean b)  { badge.setDot(b); }

    /**
     * 运行时改文本（W14-T1 解封——不可变契约破，行为变化随 W14-T7 CHANGELOG）。
     * <p>null 归一为空串（构造器同口径）；绘取前 2 字符的口径不变；重绘即时生效。</p>
     *
     * @param text 新文本（null 视同空串）
     */
    public void setText(String text) {
        this.text = text == null ? "" : text;
        repaint();
    }

    /** @return 当前文本（构造器/setText 归一后的非 null 值） */
    public String getText() { return text; }

    /**
     * 运行时换图标（W14-T1 解封——不可变契约破，行为变化随 W14-T7 CHANGELOG）。
     * <p>null 切回文本模式（构造器 icon=null 同语义）；icon 非空时压过 text 绘制；
     * 重绘即时生效。icon 模式绘制口径由 {@link #setFit(Fit)} 决定。</p>
     *
     * @param icon 新图标（null = 文本模式）
     */
    public void setIcon(ImageIcon icon) {
        this.icon = icon;
        repaint();
    }

    /** @return 当前图标（null = 文本模式） */
    public ImageIcon getIcon() { return icon; }

    /**
     * 设置图片适配模式（W14-T1）：{@link Fit#CONTAIN}（默认，既有口径零变化）/
     * {@link Fit#COVER}（等比放大铺满、沿形状路径裁剪）。
     *
     * @param fit 适配模式，null 抛 IllegalArgumentException（库内惯例）
     */
    public void setFit(Fit fit) {
        if (fit == null) throw new IllegalArgumentException("fit must not be null");
        if (fit == this.fit) return;
        this.fit = fit;
        repaint();
    }

    /** @return 当前图片适配模式（默认 {@link Fit#CONTAIN}） */
    public Fit getFit() { return fit; }

    /**
     * 方形头像圆角直径：radiusBase=4（评审批 D：原 radiusBase×2=8，EP 惯例 4）。
     * 包私有供 selfCheck 断言。
     */
    int squareArc() { return radius(); }

    /** hover 满进度时的实际提亮底色（评审批 D 自检断言用）。 */
    Color bgLiftedColor() {
        Color bgBase = bg != null ? bg : theme().getFillBase();
        return new Color(lerp(bgBase, lerp(bgBase, Color.WHITE, 0.15f), 1f * 0.5f).getRGB());
    }

    /** W14-T1 自检渲染助手：hover=0 离屏绘制整组件，返回 (size+2×BADGE_PAD)² ARGB 图。 */
    private static java.awt.image.BufferedImage renderPinned(AstAvatar c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                c.getPreferredSize().width, c.getPreferredSize().height,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.anim.setProgress("hover", 0f); c.paintComponent(g); } finally { g.dispose(); }
        return img;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        g2.translate(BADGE_PAD, BADGE_PAD);
        float hover = anim.getProgress("hover");
        // 占位底解析：显式 bg 优先；null（图像头像默认）= 主题 fillBase。
        // 旧值 Color.WHITE 硬编码在 dark 下突兀；fillBase 的"次级背景"语义即占位
        // （light 两主题为 #F5F7FA/#F5F5F7 浅灰，仅无图占位态可见，真实图片不受影响）。
        // hover 提亮沿用旧 lerp 相对端点（对实际底提亮 15% 再按 hover 半程），相对关系不变。
        Color bgBase = bg != null ? bg : theme().getFillBase();
        Color bgLift = lerp(bgBase, lerp(bgBase, Color.WHITE, 0.15f), hover * 0.5f);
        Color bgPaint = new Color(bgLift.getRGB());
        Shape s;
        int rad = squareArc();
        if (shape == CIRCLE) {
            s = new Ellipse2D.Float(0.5f, 0.5f, size - 1f, size - 1f);
        } else {
            s = new RoundRectangle2D.Float(0.5f, 0.5f, size - 1.5f, size - 1.5f, rad, rad);
        }
        g2.setColor(bgPaint);
        g2.fill(s);
        // 评审批 D：hover primary 2px 描边移除（EP 无 hover 描边，属过度装饰；
        // hover 反馈保留背景提亮 bgLift）
        Color fg = pickTextColorForBg(bgPaint);
        assertContrast(fg, bgPaint, "AstAvatar shape=" + shape + " lum=" + String.format("%.2f", luminance(bgPaint)));
        if (icon != null) {
            if (fit == Fit.COVER) {
                // W14-T1 COVER：等比放大铺满（scale = max(size/w, size/h)），超出部分沿
                // 头像形状路径 s 裁剪（圆形/方形同一路径）；setClip(null) 为文档化清除口径
                int iw = icon.getIconWidth(), ih = icon.getIconHeight();
                if (iw > 0 && ih > 0) {
                    double scale = Math.max((double) size / iw, (double) size / ih);
                    int dw = (int) Math.round(iw * scale), dh = (int) Math.round(ih * scale);
                    java.awt.Shape oldClip = g2.getClip();
                    g2.clip(s);
                    g2.drawImage(icon.getImage(), (size - dw) / 2, (size - dh) / 2, dw, dh, this);
                    g2.setClip(oldClip);
                }
            } else {
                // CONTAIN（默认）：既有口径逐字保留（图标原样居中绘制、不缩放填充——零变化）
                int iw = Math.min(icon.getIconWidth(), Math.max(4, size - 8));
                int ih = Math.min(icon.getIconHeight(), Math.max(4, size - 8));
                icon.paintIcon(this, g2, (size - iw) / 2, (size - ih) / 2);
            }
        } else if (text.length() > 0) {
            g2.setColor(fg);
            Font f = theme().getFontSmall().deriveFont(Font.BOLD, Math.max(theme().getFontSmall().getSize2D() * 0.7f, size * 0.4f));
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics(f);
            String txt = text.length() > 2 ? text.substring(0, 2) : text;
            float x = (size - fm.stringWidth(txt)) / 2f;
            float y = (size - fm.getHeight()) / 2f + fm.getAscent();
            g2.drawString(txt, x, y);
        }
        g2.dispose();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(size + 2*BADGE_PAD, size + 2*BADGE_PAD); }
    @Override public Dimension getMinimumSize()   { return new Dimension(size + 2*BADGE_PAD, size + 2*BADGE_PAD); }
    @Override public Dimension getMaximumSize()   { return new Dimension(size + 2*BADGE_PAD, size + 2*BADGE_PAD); }

    /**
     * 布局子组件：定位角标到头像右上角，并触发角标内部布局。
     */
    @Override public void doLayout() {
        // AstBadge 内容 insets (top/right = AstBadge.PAD=16)，paintBadge 圆心 = (w-PAD, PAD)（badge 坐标系）。
        // 目标：圆心落在头像右上角内侧 (BADGE_PAD + size - AstBadge.PAD, BADGE_PAD + AstBadge.PAD)（组件坐标系）。
        // 由 bx + w - AstBadge.PAD = BADGE_PAD + size - AstBadge.PAD 且 by + AstBadge.PAD = BADGE_PAD + AstBadge.PAD 解得：
        badge.setBounds(0, BADGE_PAD, size + BADGE_PAD, size + BADGE_PAD);
        // 离屏/无显示场景下 Swing 不会自动 validate，联动布局 badge 内部
        // （FillLayout 需执行一次才能给 overlay 正确 bounds，否则角标画在 0 尺寸区域）
        badge.doLayout();
    }

    /**
     * 背景色工厂：根据字符哈希值从 8 槽调色板中选取颜色。
     * <p>色值全部下沉到 {@link org.swelement.core.ElementTheme} 的类型色 token：槽 0..4 =
     * {@code typeColor(0..4)}（primary/success/warning/danger/info，主题切换即时跟随）；
     * 槽 5..7 = 图表扩展序列色（主题显式定义 {@code chartSeries6/7/8} 时优先取主题色，
     * 未定义（element 系主题）回退 {@code ElementTheme.chartSeriesFallback}）。</p>
     * <p>评审批 D 的「非 token 三色并入 chartSeries 通道」结论保持不变，只是回退值也集中到 token。</p>
     */
    private static final class ColorFactory {
        static Color pick(char c) {
            Color[] pool = palette();
            return pool[(c & 0x7fffffff) % pool.length];
        }

        /** 当前主题下的 8 槽调色板（自检遍历用；口径与 {@link #pick(char)} 完全一致）。 */
        static Color[] palette() {
            int types = org.swelement.core.ElementTheme.TYPE_SLOTS;
            Color[] out = new Color[types + 3];
            for (int i = 0; i < out.length; i++) {
                if (i < types) {
                    out[i] = org.swelement.core.ElementTheme.typeColor(i);
                } else {
                    Color themed = org.swelement.core.theme.ThemeManager.getCurrent()
                            .getColor("chartSeries" + (i + 1));
                    out[i] = themed != null ? themed
                            : org.swelement.core.ElementTheme.chartSeriesFallback(i - types);
                }
            }
            return out;
        }
    }

    /**
     * 自检方法：验证不同尺寸/形状的绘制、角标可见性、对比度检查和首选尺寸。
     */
    @Override protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量供 if 分派，漂移在此拦截）
        assert AvatarShape.values().length == 2 && AvatarShape.CIRCLE.ordinal() == CIRCLE
                && AvatarShape.SQUARE.ordinal() == SQUARE : "AvatarShape 枚举序数须与旧 int 常量一致";
        // ---- 评审批 D：方形 arc=radiusBase（4），hover 不再绘 primary 描边 ----
        assert squareArc() == theme().getRadiusBase()
                : "方形头像圆角应 = radiusBase（EP 4）, got " + squareArc();
        {
            AstAvatar hov = new AstAvatar(theme().getFillBase(), "H", 40, SQUARE);
            hov.setBounds(0, 0, 40, 40); hov.doLayout();
            hov.anim.setProgress("hover", 1f);
            java.awt.image.BufferedImage himg = new java.awt.image.BufferedImage(
                    40, 40, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D hg = himg.createGraphics();
            try { hov.paintComponent(hg); } finally { hg.dispose(); }
            Color bgL = hov.bgLiftedColor();
            int epx = himg.getRGB(BADGE_PAD + 2, BADGE_PAD + 20); // 左缘内侧（paint 平移 BADGE_PAD）：旧实现被 2px primary 描边覆盖
            Color egot = new Color((epx >> 16) & 0xFF, (epx >> 8) & 0xFF, epx & 0xFF);
            assert Math.abs(egot.getRed() - bgL.getRed()) <= 6
                    && Math.abs(egot.getGreen() - bgL.getGreen()) <= 6
                    && Math.abs(egot.getBlue() - bgL.getBlue()) <= 6
                    : "hover 左缘应为提亮底而非 primary 描边, expect " + bgL + " got " + egot;
        }
        // ColorFactory 调色板 token 化（2026-12-26 B1）：槽 0..4 = 类型色 token；
        // 槽 5..7 = 主题 chartSeriesN 优先、缺失回退 ElementTheme.chartSeriesFallback
        {
            Color[] pool = ColorFactory.palette();
            assert pool.length == 8 : "调色板应为 8 槽, got " + pool.length;
            for (int i = 0; i < org.swelement.core.ElementTheme.TYPE_SLOTS; i++) {
                assert pool[i].getRGB() == org.swelement.core.ElementTheme.typeColor(i).getRGB()
                        : "调色板槽 " + i + " 应取类型色 token, got " + pool[i];
            }
        }
        AstAvatar dark = new AstAvatar(new Color(0x111111), "X", 40, CIRCLE);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(80, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            dark.setBounds(0, 0, 40, 40);
            dark.doLayout();
            dark.paintComponent(gg);
        } finally { gg.dispose(); }
        AstAvatar light = new AstAvatar(new Color(0xE8F2FE), "AB", SIZE_DEFAULT, SQUARE);
        img = new java.awt.image.BufferedImage(80, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        gg = img.createGraphics();
        try {
            light.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            light.doLayout();
            light.paintComponent(gg);
        } finally { gg.dispose(); }
        AstAvatar a1 = new AstAvatar('Z', SIZE_DEFAULT, CIRCLE);
        AstAvatar a2 = new AstAvatar(new Color(0xFFFFFF), "U", SIZE_LARGE, SQUARE);
        a1.setBadgeDot(true); a2.setBadgeCount(99);
        assert a1.getPreferredSize().width == SIZE_DEFAULT + 2*BADGE_PAD;
        assert a2.getPreferredSize().height == SIZE_LARGE + 2*BADGE_PAD;
        // 回归：角标上半部必须完整绘制（旧缺陷：badge 圆心 y<0 被组件 bounds 裁掉上半圆）。
        // a2 头像白底、角标红底：采样圆心上方 8px 处应为角标红色而非透明白底。
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                a2.getPreferredSize().width, a2.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D bg2 = bi.createGraphics();
        try { a2.setSize(a2.getPreferredSize()); a2.doLayout(); a2.paint(bg2); } finally { bg2.dispose(); }
        int cx = BADGE_PAD + SIZE_LARGE - AstBadge.PAD, cy = BADGE_PAD + AstBadge.PAD;
        // 距圆心 4px（而非 8px）：setCount 触发的 pop 动画可能停在 0.6 缩放（半径 5.4px），
        // 离屏绘制不走 EDT 泵，采样点必须落在缩放后的圆内。旧缺陷下圆心在 y=0，y=20 必在圆外。
        int px = bi.getRGB(cx, cy - 4);
        int pr = (px >>> 16) & 0xFF, pg = (px >>> 8) & 0xFF, pa = (px >>> 24) & 0xFF;
        assert pa > 200 && pr > 180 && pg < 160 : "badge upper half visible; got a="+pa+" r="+pr+" g="+pg;
        boolean caughtContrast = false;
        try {
            AstAvatar bad = new AstAvatar(new Color(0x888888), "A", 40, CIRCLE) {
    /**
     * 绘制头像，包括背景形状、悬停边框、文本/图标内容。
     */
    /**
     * 方形头像圆角直径：radiusBase=4（评审批 D：原 radiusBase×2=8，EP 惯例 4）。
     * 包私有供 selfCheck 断言。
     */
    int squareArc() { return radius(); }

    /** hover 满进度时的实际提亮底色（评审批 D 自检断言用）。 */
    Color bgLiftedColor() {
        Color bgBase = bg != null ? bg : theme().getFillBase();
        return new Color(lerp(bgBase, lerp(bgBase, Color.WHITE, 0.15f), 1f * 0.5f).getRGB());
    }

    @Override protected void paintComponent(Graphics g) {
                    Color same = new Color(0x888888);
                    assertContrast(same, same, "AstAvatar.sameColorTest");
                }
            };
            bad.paintComponent(null);
        } catch (AssertionError expected) {
            caughtContrast = true;
        }
        assert caughtContrast : "same-fg-bg contrast should throw via assertContrast";
        // ---- pickTextColorForBg 策略统一（视觉轮 2026-09-28）：断言口径 = 统一后 ----
        // 基类版已委托 ElementTheme.pickTextColorForBg（白/textPrimary/黑三候选单源）。
        // 委托契约 + AA 双钉：对头像全调色板的实际绘制底（含 hover 提亮半程）逐色断言
        // fg 与 ElementTheme 版逐位一致且对比度 ≥4.5。全 2^24 色域 × 双主题扫描已证
        // 两版逐位等价（textPrimary 分支在两内置主题下不可达），统一不产生像素变化，
        // 此处钉契约防未来漂移。
        {
            String savedPickTheme = theme().getName();
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    for (Color base : ColorFactory.palette()) {
                        for (float hov : new float[]{0f, 0.5f, 1f}) {
                            // 复刻 paintComponent 实际绘制底：提亮 15% 再按 hover 半程混合
                            Color bgPaint = new Color(lerp(base, lerp(base, Color.WHITE, 0.15f), hov * 0.5f).getRGB());
                            Color fg = pickTextColorForBg(bgPaint);
                            assert fg.getRGB() == org.swelement.core.ElementTheme.pickTextColorForBg(bgPaint).getRGB()
                                    : tn + " pickTextColorForBg 统一委托契约破裂: bg=0x"
                                    + Integer.toHexString(bgPaint.getRGB());
                            assertContrast(fg, bgPaint, tn + " AstAvatar(pool) hover=" + hov, 4.5f);
                        }
                    }
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedPickTheme);
            }
        }
        for (int sz : new int[]{SIZE_SMALL, SIZE_DEFAULT, SIZE_LARGE}) {
            AstAvatar ch = new AstAvatar('P', sz, CIRCLE);
            assert ch.getPreferredSize().width == sz + 2*BADGE_PAD;
        }
        // 停掉 setBadgeCount 触发的 badge pop 动画 Timer，否则自检 JVM 无法退出
        a2.removeNotify();
        // ---- dark 白底回归（C 类裁定）：图像头像默认占位底随主题 fillBase，不再硬编码白 ----
        // 无图占位态用 null-icon 构造（不落图片/文字 → 纯占位底块）；hover 提亮沿旧 lerp
        // 相对端点：任何底色上 hover 后都应相对提亮（light/dark 相对关系不变）。
        String savedAvTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color fillB = theme().getFillBase();
                AstAvatar ph = new AstAvatar((ImageIcon) null, 40, CIRCLE);
                ph.setSize(ph.getPreferredSize());
                ph.doLayout();
                int cxA = BADGE_PAD + 20, cyA = BADGE_PAD + 20; // 头像圆心（组件坐标系）
                java.awt.image.BufferedImage idle = new java.awt.image.BufferedImage(
                        ph.getWidth(), ph.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D ag1 = idle.createGraphics();
                try { ph.anim.setProgress("hover", 0f); ph.paintComponent(ag1); } finally { ag1.dispose(); }
                java.awt.image.BufferedImage hov = new java.awt.image.BufferedImage(
                        ph.getWidth(), ph.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D ag2 = hov.createGraphics();
                try { ph.anim.setProgress("hover", 1f); ph.paintComponent(ag2); } finally { ag2.dispose(); }
                ph.anim.setProgress("hover", 0f);
                int pIdle = idle.getRGB(cxA, cyA), pHov = hov.getRGB(cxA, cyA);
                int dS = Math.abs(((pIdle >> 16) & 0xFF) - fillB.getRed())
                        + Math.abs(((pIdle >> 8) & 0xFF) - fillB.getGreen())
                        + Math.abs((pIdle & 0xFF) - fillB.getBlue());
                assert (pIdle >>> 24) > 200 && dS <= 6 : tn + " 图像头像占位底应为 fillBase, px="
                        + Integer.toHexString(pIdle) + " fillBase=" + fillB;
                assert luminance(new Color(pHov)) > luminance(new Color(pIdle))
                        : tn + " hover 应保持相对提亮, idle=" + Integer.toHexString(pIdle)
                        + " hover=" + Integer.toHexString(pHov);
                if (theme().isDark()) {
                    assert (pIdle & 0xFFFFFF) != 0xFFFFFF : tn + " 占位底不应残留纯白";
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedAvTheme);
        }
        assert savedAvTheme.equals(theme().getName()) : "AstAvatar dark 回归后主题现场应恢复";
        // ---- W14-T1：text/icon 解封（setText/setIcon）+ Fit 枚举（CONTAIN 默认零变化 / COVER 裁剪铺满）----
        {
            // 默认 Fit = CONTAIN（零变化锚）；setFit(null) IAE（库内惯例）
            AstAvatar fdef = new AstAvatar('A', SIZE_DEFAULT, CIRCLE);
            assert fdef.getFit() == AstAvatar.Fit.CONTAIN : "默认 Fit 应为 CONTAIN, got " + fdef.getFit();
            boolean fitThrew = false;
            try { fdef.setFit(null); } catch (IllegalArgumentException e) { fitThrew = true; }
            assert fitThrew : "setFit(null) 应 IAE（库内惯例）";
        }
        {
            // setText 钉：渲染文本变化（像素 diff）+ setter 调度 repaint（变异靶：删 setText
            // 重绘 → 此断言红，md5 与 green 互异）
            final int[] repaints = {0};
            AstAvatar tx = new AstAvatar(new Color(0x111111), "AB", SIZE_DEFAULT, CIRCLE) {
                @Override public void repaint() { repaints[0]++; super.repaint(); }
            };
            tx.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            tx.doLayout();
            java.awt.image.BufferedImage t1 = renderPinned(tx);
            repaints[0] = 0;   // 隔离计数：renderPinned 内 anim.setProgress 触发组件 repaint
                               // （AnimationManager M3#16 通道重绘），清零后专测 setText 重绘
            tx.setText("CD");
            assert "CD".equals(tx.getText()) : "setText 后 getText 应为新文本";
            assert repaints[0] > 0 : "setText 应调度 repaint（重绘即时生效）";
            java.awt.image.BufferedImage t2 = renderPinned(tx);
            int diff = 0;
            for (int y = 0; y < t1.getHeight(); y++) {
                for (int x = 0; x < t1.getWidth(); x++) {
                    if (t1.getRGB(x, y) != t2.getRGB(x, y)) diff++;
                }
            }
            assert diff > 50 : "setText 后渲染文本应变化（AB→CD）, diff=" + diff;
            tx.setText(null);
            assert tx.getText().isEmpty() : "setText(null) 应归一空串（构造器同口径）";
        }
        {
            // setIcon 钉：像素换图（红→蓝）+ 引用换图 + icon/text 模式优先级
            // （icon 非空压过 text；setIcon(null) 切回文本模式——构造器 icon=null 同语义）
            java.awt.image.BufferedImage red = new java.awt.image.BufferedImage(
                    24, 24, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D rg = red.createGraphics();
            rg.setColor(Color.RED); rg.fillRect(0, 0, 24, 24); rg.dispose();
            java.awt.image.BufferedImage blue = new java.awt.image.BufferedImage(
                    24, 24, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D blug = blue.createGraphics();
            blug.setColor(new Color(0x2244CC)); blug.fillRect(0, 0, 24, 24); blug.dispose();
            ImageIcon ri = new ImageIcon(red);
            AstAvatar ic = new AstAvatar(ri, SIZE_DEFAULT, CIRCLE);
            assert ic.getIcon() == ri : "构造后 getIcon 应为原引用";
            ic.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            ic.doLayout();
            int cpx = renderPinned(ic).getRGB(BADGE_PAD + 20, BADGE_PAD + 20);
            assert ((cpx >> 16) & 0xFF) > 200 && ((cpx >> 8) & 0xFF) < 80 && (cpx & 0xFF) < 80
                    : "图标头像圆心应呈红, px=" + Integer.toHexString(cpx);
            ImageIcon biBlue = new ImageIcon(blue);
            ic.setIcon(biBlue);
            assert ic.getIcon() == biBlue : "setIcon 后 getIcon 应为新引用";
            int bpx = renderPinned(ic).getRGB(BADGE_PAD + 20, BADGE_PAD + 20);
            assert ((bpx >> 16) & 0xFF) < 80 && (bpx & 0xFF) > 150
                    : "setIcon 后圆心应呈新图（蓝）, px=" + Integer.toHexString(bpx);
            // 模式优先级：text+icon 同设 → icon 胜；setIcon(null) → 文本模式回归
            AstAvatar mixed = new AstAvatar(new Color(0x111111), "XY", SIZE_DEFAULT, CIRCLE);
            mixed.setIcon(ri);
            mixed.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            mixed.doLayout();
            int mpx = renderPinned(mixed).getRGB(BADGE_PAD + 20, BADGE_PAD + 20);
            assert ((mpx >> 16) & 0xFF) > 200 : "icon 非空时应压过 text 绘图标, px=" + Integer.toHexString(mpx);
            mixed.setIcon(null);
            assert mixed.getIcon() == null : "setIcon(null) 应切回文本模式";
            java.awt.image.BufferedImage m2 = renderPinned(mixed);
            int ink = 0;
            for (int y = BADGE_PAD + 6; y < BADGE_PAD + 34; y++) {
                for (int x = BADGE_PAD + 6; x < BADGE_PAD + 34; x++) {
                    int p = m2.getRGB(x, y);
                    if (((p >> 16) & 0xFF) > 180 && ((p >> 8) & 0xFF) > 180 && (p & 0xFF) > 180) ink++;
                }
            }
            assert ink > 10 : "setIcon(null) 后应回归文本模式（白字墨迹）, ink=" + ink;
        }
        {
            // Fit 钉：40×20 双色图（左红右蓝）。CONTAIN = 既有口径（图标原样绘于 (4,10)，
            // 圆内上带 y<10 露占位底）；COVER scale = max(40/40, 40/20) = 2 → 绘于 (-20,0)
            // 铺满圆、沿形状路径裁剪（圆形/方形同一路径）
            java.awt.image.BufferedImage duo = new java.awt.image.BufferedImage(
                    40, 20, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D dg = duo.createGraphics();
            dg.setColor(Color.RED); dg.fillRect(0, 0, 20, 20);
            dg.setColor(new Color(0x2244CC)); dg.fillRect(20, 0, 20, 20);
            dg.dispose();
            AstAvatar cz = new AstAvatar(new ImageIcon(duo), SIZE_DEFAULT, CIRCLE);
            cz.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            cz.doLayout();
            // 默认零变化锚：显式 setFit(CONTAIN) 后渲染与默认逐位一致
            java.awt.image.BufferedImage c1 = renderPinned(cz);
            cz.setFit(AstAvatar.Fit.CONTAIN);
            java.awt.image.BufferedImage c2 = renderPinned(cz);
            int sameCnt = 0, tot = c1.getWidth() * c1.getHeight();
            for (int y = 0; y < c1.getHeight(); y++) {
                for (int x = 0; x < c1.getWidth(); x++) {
                    if (c1.getRGB(x, y) == c2.getRGB(x, y)) sameCnt++;
                }
            }
            assert sameCnt == tot : "显式 CONTAIN 应与默认渲染逐位一致（零变化）, same="
                    + sameCnt + "/" + tot;
            // CONTAIN 基线几何：图标原尺寸绘于 (4,10) → 采样 (14,5) 在圆内、图标外 → 露占位底
            int cp = c2.getRGB(BADGE_PAD + 14, BADGE_PAD + 5);
            boolean redLike = ((cp >> 16) & 0xFF) > 200 && ((cp >> 8) & 0xFF) < 80 && (cp & 0xFF) < 80;
            boolean blueLike = ((cp >> 16) & 0xFF) < 80 && (cp & 0xFF) > 150;
            assert !redLike && !blueLike : "CONTAIN 应保持既有不缩放口径（(14,5) 露占位底）, px="
                    + Integer.toHexString(cp);
            // COVER：铺满 + 沿圆形裁剪
            cz.setFit(AstAvatar.Fit.COVER);
            assert cz.getFit() == AstAvatar.Fit.COVER : "setFit(COVER) 后 getFit 应为 COVER";
            java.awt.image.BufferedImage c3 = renderPinned(cz);
            int lp = c3.getRGB(BADGE_PAD + 14, BADGE_PAD + 5);   // 图像系 (17,2)：左半 → 红
            assert ((lp >> 16) & 0xFF) > 200 && ((lp >> 8) & 0xFF) < 80 && (lp & 0xFF) < 80
                    : "COVER 左半应呈红（等比放大铺满）, px=" + Integer.toHexString(lp);
            int rp = c3.getRGB(BADGE_PAD + 26, BADGE_PAD + 5);   // 图像系 (23,2)：右半 → 蓝
            assert ((rp >> 16) & 0xFF) < 80 && (rp & 0xFF) > 150
                    : "COVER 右半应呈蓝, px=" + Integer.toHexString(rp);
            int corner = c3.getRGB(BADGE_PAD + 2, BADGE_PAD + 2); // 圆外角点 → 裁剪透明
            assert (corner >>> 24) < 120 : "COVER 应沿圆形路径裁剪（圆外透明）, px="
                    + Integer.toHexString(corner);
            // 方形同一路径：COVER 在 SQUARE 形态同样铺满裁剪（采样点在圆角矩形内）
            AstAvatar sq = new AstAvatar(new ImageIcon(duo), SIZE_DEFAULT, AstAvatar.AvatarShape.SQUARE);
            sq.setFit(AstAvatar.Fit.COVER);
            sq.setBounds(0, 0, SIZE_DEFAULT, SIZE_DEFAULT);
            sq.doLayout();
            java.awt.image.BufferedImage s3 = renderPinned(sq);
            int slp = s3.getRGB(BADGE_PAD + 14, BADGE_PAD + 5);
            int srp = s3.getRGB(BADGE_PAD + 26, BADGE_PAD + 5);
            assert ((slp >> 16) & 0xFF) > 200 && ((slp >> 8) & 0xFF) < 80
                    : "方形 COVER 左半应呈红, px=" + Integer.toHexString(slp);
            assert ((srp >> 16) & 0xFF) < 80 && (srp & 0xFF) > 150
                    : "方形 COVER 右半应呈蓝, px=" + Integer.toHexString(srp);
        }
        System.out.println("AstAvatar self-check OK");
    }
    /**
     * 自检入口：对默认尺寸圆形头像样例执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstAvatar('A', SIZE_DEFAULT, CIRCLE).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：图标。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.ICON;
    }
}
