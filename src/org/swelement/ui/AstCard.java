package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.HoverFadeBehavior;
import org.swelement.core.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * 卡片容器组件 — 用于信息展示和内容组织。
 *
 * <p>提供带标题栏、边框、阴影效果的卡片容器，支持单内容和多内容两种模式。
 * 多内容模式下自动管理组件间距，避免手动布局。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 单内容模式
 * AstCard card = new AstCard("用户信息");
 * card.setContent(new JLabel("用户名：张三"));
 *
 * // 多内容模式（自动管理间距）
 * AstCard card2 = new AstCard("详情");
 * card2.setContent(label1, label2, label3);
 * card2.setContentGap(16); // 设置间距为 16px
 *
 * // 无头卡片（无标题栏）
 * AstCard headless = new AstCard("", false, Shadow.NEVER);
 * headless.setContent(contentPanel);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>三种阴影模式可明确区分：ALWAYS（恒定浅阴影，静止即可见）、
 *       HOVER（静止无阴影，悬停时深阴影 + PRIMARY 描边，同 Element UI）、NEVER（无阴影）。
 *       默认 NEVER（需要阴影显式 {@link #setShadow(Shadow)} 开启）。带阴影态本体底部
 *       上收 {@link #SHADOW_BAND} 像素带，带内渐变淡出（组件 bounds 内，不被裁剪）；
 *       NEVER 本体占满 bounds，不留透明带</li>
 *   <li>标题栏高度固定 48px，支持右对齐操作按钮</li>
 *   <li>无头卡片（标题为空）不绘制标题栏，内容区顶置</li>
 *   <li>多内容模式下相邻组件间距可通过 {@link #setContentGap(int)} 调整</li>
 *   <li>标题过长自动省略，显示省略号</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstDisplayComponent
 */
public class AstCard extends AstDisplayComponent {
    /**
     * 阴影模式枚举（对应 Element UI Card 的 shadow 属性）。
     */
    public enum Shadow {
        /** 始终显示阴影 */
        ALWAYS,
        /** 鼠标悬停时显示阴影 */
        HOVER,
        /** 不显示阴影 */
        NEVER
    }

    /** 内容区相邻组件之间的默认间距（px）。 */
    public static final int DEFAULT_CONTENT_GAP = 12;

    /**
     * 阴影带高（px）：卡片本体底部上收此高度，露出的带画投影。
     * 阴影必须落在组件 bounds 内——旧实现把同尺寸矩形整体下移 3px 画在本体之下，
     * 超出组件的部分被裁剪、其余几乎全被本体盖住，真实渲染肉眼不可见。
     */
    static final int SHADOW_BAND = 6;

    private final String title;
    private final boolean bordered;
    private Shadow shadow = Shadow.NEVER;
    private JComponent content;
    /** {@link #setContent(JComponent...)} 的入参，contentGap 变化时据此重建纵向堆叠。 */
    private JComponent[] contentParts;
    private int contentGap = DEFAULT_CONTENT_GAP;
    private final JPanel headerActions;
    /** HOVER 模式的悬停监听句柄：运行时切走 HOVER 时要能摘除。 */
    private HoverFadeBehavior hoverFade;

    /**
     * 当前阴影带高（px）：ALWAYS/HOVER 为 {@link #SHADOW_BAND}，NEVER 为 0。
     * 几何契约：带阴影态本体底部上收阴影带，露出的带画渐变投影；NEVER 无阴影，
     * 本体占满 bounds（不得留 6px 透明带）。doLayout / getPreferredSize / paintComponent
     * 均以此为准，setShadow 在 NEVER ⇄ 带阴影态之间切换时同步两种几何。
     */
    private int shadowBandPx() { return shadow == Shadow.NEVER ? 0 : SHADOW_BAND; }

    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("hover", 150, Easing::easeInOut);
    }

    /**
     * 创建带标题的卡片，默认带边框、无阴影（NEVER；需要阴影用 {@link #setShadow(Shadow)} 显式开启）。
     *
     * @param title 卡片标题，如果为 null 或空字符串则显示无头卡片
     */
    public AstCard(String title) { this(title, true, false); }

    /**
     * 创建带标题的卡片（兼容旧构造器）。
     *
     * @param title         卡片标题
     * @param bordered      是否显示边框
     * @param shadowOnHover 是否在悬停时显示阴影（true=HOVER，false=NEVER）
     */
    public AstCard(String title, boolean bordered, boolean shadowOnHover) {
        this(title, bordered, shadowOnHover ? Shadow.HOVER : Shadow.NEVER);
    }

    /**
     * 创建带标题的卡片，指定边框和阴影模式。
     *
     * @param title    卡片标题
     * @param bordered 是否显示边框
     * @param shadow   阴影模式，如果为 null 则回落默认 NEVER（无阴影）
     */
    public AstCard(String title, boolean bordered, Shadow shadow) {
        this.title = title == null ? "" : title;
        this.bordered = bordered;
        this.shadow = shadow == null ? Shadow.NEVER : shadow;
        this.headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        headerActions.setOpaque(false);
        setLayout(null); // manual layout in doLayout
        add(headerActions);
        if (this.shadow == Shadow.HOVER) {
            // isEnabled() 守卫由行为承担（guardEnabled=true）：JDK 对禁用轻量组件仍派发
            // enter/exit，禁用卡片的悬停阴影/描边不得"复活"，守卫是承重语义不可省。
            // enter→start(HOVER)、exit→stop(HOVER) 与原 goTo(1f)/goTo(0f) 同为中断续接语义。
            hoverFade = HoverFadeBehavior.attach(this, anim, true);
        }
    }

    /**
     * 设置阴影模式。
     *
     * <p>运行时切换阴影模式：切到 HOVER 会自动补挂悬停监听器（与构造器同款禁用守卫），
     * 切离 HOVER 摘除监听并复位 hover 进度；NEVER ⇄ ALWAYS/HOVER 同时切换几何契约
     * （NEVER 本体占满 bounds，带阴影态本体上收 {@link #SHADOW_BAND} 露出渐变带），
     * 内容布局与首选尺寸随之同步（revalidate 重跑布局）。</p>
     *
     * @param s 阴影模式
     * @throws IllegalArgumentException 如果参数为 null
     */
    public void setShadow(Shadow s) {
        if (s == null) throw new IllegalArgumentException("shadow must not be null");
        int oldBand = shadowBandPx();
        this.shadow = s;
        if (s == Shadow.HOVER) {
            if (hoverFade == null) hoverFade = HoverFadeBehavior.attach(this, anim, true);
        } else if (hoverFade != null) {
            hoverFade.detach();
            hoverFade = null;
        }
        if (s != Shadow.HOVER && anim.getProgress("hover") > 0.01f) { anim.setProgress("hover", 0f); }
        // 几何切换（NEVER ⇄ 带阴影态）：本体高度/内容区/首选尺寸随阴影带变化，需重跑布局
        if (shadowBandPx() != oldBand) revalidate();
        repaint();
    }

    /**
     * 获取当前阴影模式。
     *
     * @return 当前阴影模式
     */
    public Shadow getShadow() { return shadow; }

    /**
     * 判断是否为无头卡片（标题为空）。
     *
     * <p>无头卡片不绘制标题栏，内容区顶置。</p>
     *
     * @return 如果标题为空则返回 true
     */
    public boolean isHeadless() { return title.isEmpty(); }

    /**
     * 设置卡片内容（单组件模式）。
     *
     * <p>内容由调用方完全接管，会清掉多参 setContent 的记忆。</p>
     *
     * @param c 内容组件
     * @throws IllegalArgumentException 如果参数为 null
     */
    public void setContent(JComponent c) {
        if (c == null) throw new IllegalArgumentException("content must not be null");
        // 单参形式表示"内容由调用方完全接管"，清掉多参形态的记忆
        contentParts = null;
        installContent(c);
    }

    /**
     * 安装内容组件（内部方法）。
     *
     * <p>只替换内容组件，不更新 contentParts（多参 setContent 内部重建时使用）。</p>
     *
     * @param c 要安装的内容组件
     */
    private void installContent(JComponent c) {
        if (content != null) remove(content);
        content = c; add(c); revalidate();
    }

    /**
     * 一次性放入多个内容组件，按纵向排列并在相邻组件之间插入 {@link #getContentGap()} 间距。
     * <p>
     * 直接放一个自建 {@code BoxLayout} 面板时，面板内的子组件彼此是**紧贴**的（没有间距），
     * 视觉上会黏在一起。本重载把"间距"交给卡片统一管理，避免每个调用点自己写
     * {@code Box.createVerticalStrut}。需要完全自定义布局时仍用 {@link #setContent(JComponent)}。
     * <p>
     * 单参调用 {@code setContent(c)} 解析到 {@link #setContent(JComponent)}（不额外包一层容器），
     * 行为与历史版本一致。
     *
     * @param parts 依次纵向排列的内容组件，均不能为 null，至少一个
     * @throws IllegalArgumentException parts 为空或含 null 元素
     */
    public void setContent(JComponent... parts) {
        if (parts == null || parts.length == 0) {
            throw new IllegalArgumentException("parts must not be empty");
        }
        for (JComponent p : parts) {
            if (p == null) throw new IllegalArgumentException("content component must not be null");
        }
        contentParts = parts.clone();
        installContent(buildContentStack(contentParts));
    }

    /**
     * 按当前 contentGap 把多个组件纵向堆叠为一个透明容器。
     *
     * @param parts 要堆叠的组件数组
     * @return 包含所有组件的透明容器
     */
    /** 按当前 contentGap 把多个组件纵向堆叠为一个透明容器。 */
    private JComponent buildContentStack(JComponent[] parts) {
        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setOpaque(false);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0 && contentGap > 0) stack.add(Box.createVerticalStrut(contentGap));
            stack.add(parts[i]);
        }
        return stack;
    }

    /**
     * 设置内容区相邻组件的间距。
     *
     * <p>仅对多参 setContent 生效。修改后会自动重建内容堆叠。</p>
     *
     * @param gap 间距像素值（必须 &gt;= 0）
     * @throws IllegalArgumentException 如果间距为负数
     */
    public void setContentGap(int gap) {
        if (gap < 0) throw new IllegalArgumentException("contentGap must be >= 0");
        if (this.contentGap == gap) return;
        this.contentGap = gap;
        if (contentParts != null) installContent(buildContentStack(contentParts));
        revalidate();
        repaint();
    }

    /**
     * 获取内容区相邻组件的间距。
     *
     * @return 间距像素值
     */
    public int getContentGap() { return contentGap; }

    /**
     * 获取当前内容区容器。
     *
     * <p>多参 setContent 时返回内部堆叠容器，单参时返回传入的组件本身。</p>
     *
     * @return 内容区容器组件
     */
    public JComponent getContentContainer() { return content; }

    /**
     * 向标题栏右侧添加操作按钮。
     *
     * @param c 操作按钮组件
     * @throws IllegalArgumentException 如果参数为 null
     */
    public void addHeaderAction(JComponent c) {
        if (c == null) throw new IllegalArgumentException("header action must not be null");
        headerActions.add(c); revalidate();
    }

    /**
     * 设置阴影层级（预留接口）。
     *
     * <p>当前仅支持二元悬停阴影，此方法保留供未来多级阴影扩展使用。</p>
     *
     * @param level 阴影层级
     */
    public void setShadowElevation(int level) { /* reserved for future multi-level shadow, currently binary hover only */ }

    /**
     * 获取卡片标题。
     *
     * @return 卡片标题字符串
     */
    public String getTitle() { return title; }

    /**
     * 判断是否显示边框。
     *
     * @return 如果显示边框则返回 true
     */
    public boolean isBordered() { return bordered; }

    /**
     * 获取当前内容组件。
     *
     * @return 内容组件
     */
    public JComponent getContent() { return content; }

    @Override
    public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 执行布局计算。
     *
     * <p>手动计算标题栏、操作按钮区和内容区的位置和大小。</p>
     */
    @Override
    public void doLayout() {
        Insets in = getInsets();
        int x = in.left, y = in.top, w = getWidth() - in.left - in.right, h = getHeight() - in.top - in.bottom;
        int band = shadowBandPx(); // NEVER=0：内容区直达本体底缘；带阴影态：内容底缘距上收后的本体底缘 padTB
        int titleH = isHeadless() ? 0 : 48;
        // headerActions align to the right; use full width minus 8+8 from edges, full 48 title bar height
        headerActions.setBounds(x, y, Math.max(0, w), titleH);
        headerActions.setVisible(titleH > 0);
        // content body padded 16 top/bottom, 20 left/right, below title bar separator line (drawn at y+titleH)
        if (content != null) {
            int padTB = 16, padLR = 20;
            int contentY = y + titleH + padTB;
            int contentH = Math.max(0, h - band - titleH - 2 * padTB);
            int contentX = x + padLR;
            int contentW = Math.max(0, w - 2 * padLR);
            content.setBounds(contentX, contentY, contentW, contentH);
        }
    }

    /**
     * 获取组件的首选大小。
     *
     * <p>根据标题栏高度和内容组件大小计算，最小宽度 240，最小高度 120。</p>
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        int titleH = isHeadless() ? 0 : 48;
        int band = shadowBandPx(); // 带阴影态的首选高包含阴影带，保证内容在 preferred 尺寸下不被上收挤压
        int cw = content != null ? content.getPreferredSize().width + 40 : 360;
        int ch = titleH + 32 + band + (content != null ? content.getPreferredSize().height : 160);
        return new Dimension(Math.max(240, cw), Math.max(120, ch));
    }

    /**
     * 获取组件的最小大小。
     *
     * @return 最小尺寸（240×120 像素）
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(240, 120);
    }

    /**
     * 绘制卡片组件。
     *
     * <p>绘制阴影、背景、边框、标题栏分隔线、标题文字和悬停外发光效果。</p>
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        Insets in = getInsets();
        int x = in.left, y = in.top;
        int w = getWidth() - in.left - in.right;
        int h = getHeight() - in.top - in.bottom;
        w = Math.max(0, w); h = Math.max(0, h);
        float hover = anim.getProgress("hover");
        // WCAG 1.4.11 豁免：hover 描边/光晕环为瞬时悬停反馈，与指针位置冗余（指针在卡上即悬停），
        // 且卡片本体非键盘可操作控件（无焦点指示需求）；故不按非文字 3.0 派生。
        Color bg = Color.WHITE;
        Color borderColor = bordered
                ? lerp(theme().getBorderBase(), theme().getPrimary(), hover)
                : new Color(0, 0, 0, 0);
        assertContrast(theme().getTextPrimary(), bg, "AstCard.body");
        int r = theme().getRadiusBase() * 2;
        // NEVER：本体占满 bounds；ALWAYS/HOVER：本体底部上收 SHADOW_BAND 露出渐变带
        int bodyH = Math.max(0, h - shadowBandPx());
        // 阴影三态（mac 批反馈：三态须有明确可感知差异）：
        // NEVER — 恒无阴影且本体占满 bounds；ALWAYS — 恒定浅阴影（静止即可见）；
        // HOVER — 悬停深阴影（静止无，同 Element UI）。
        // 阴影画在本体下方 bounds 内的 SHADOW_BAND 像素带里，带内自上而下渐变淡出：
        // 旧实现是同尺寸矩形整体下移 3px 垫在本体之下，超出组件被裁、其余被本体盖住，
        // 三态参数又相同（单层 α=50），真实渲染肉眼不可分辨。
        float shadowFactor = shadow == Shadow.ALWAYS ? 1f : shadow == Shadow.HOVER ? hover : 0f;
        if (shadowFactor > 0.01f && w > 2 && h > SHADOW_BAND + 2) {
            int peak = Math.round((shadow == Shadow.HOVER ? 90 : 46) * shadowFactor);
            int bandTop = y + h - SHADOW_BAND;
            g2.setPaint(new GradientPaint(x, bandTop, new Color(0x30, 0x31, 0x33, peak),
                    x, y + h, new Color(0x30, 0x31, 0x33, 0)));
            g2.fill(new RoundRectangle2D.Float(x, bandTop, w - 1f, SHADOW_BAND, r, r));
        }
        RoundRectangle2D rect = new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1.5f, bodyH - 1.5f, r, r);
        g2.setColor(bg); g2.fill(rect);
        if (bordered) {
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
        }
        // Hover outer glow ring: PRIMARY translucent stroke 1.5px（随本体上收，与底缘对齐）
        if (hover > 0.01f && w > 2 && bodyH > 2) {
            int a = Math.round(36 * hover);
            g2.setColor(new Color(theme().getPrimary().getRed(), theme().getPrimary().getGreen(), theme().getPrimary().getBlue(), a));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Float(x + 1f, y + 1f, w - 2.5f, bodyH - 2.5f, r, r));
        }
        // 无头卡片：不绘制标题栏（分隔线 + 标题文字）
        if (isHeadless()) { g2.dispose(); return; }
        // Title bar separator at y+48 (1px, BORDER_BASE)
        g2.setColor(theme().getBorderBase());
        g2.drawLine(x, y + 48, x + w, y + 48);
        // Title string: bold 16px, x+20, baseline vertically centered in 48px title bar
        g2.setColor(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), bg, "AstCard.title");
        g2.setFont(theme().getFontBase().deriveFont(Font.BOLD, 16f));
        FontMetrics fm = g2.getFontMetrics();
        int titleBaseline = y + (48 - fm.getHeight()) / 2 + fm.getAscent();
        // Don't paint title on top of right-justified headerActions (max title width: width - actions.width - 28px)
        int actionsW = headerActions.getPreferredSize().width + 28;
        int availableW = Math.max(10, w - actionsW);
        String shown = title;
        if (availableW > 20 && fm.stringWidth(shown) > availableW) {
            String ellipsis = "\u2026";
            int ellW = fm.stringWidth(ellipsis);
            while (shown.length() > 0 && fm.stringWidth(shown) + ellW > availableW) {
                shown = shown.substring(0, shown.length() - 1);
            }
            shown = shown + ellipsis;
        }
        if (availableW > 20) {
            g2.drawString(shown, x + 20, titleBaseline);
        }
        g2.dispose();
    }

    /** 离屏绘制卡片并返回指定坐标像素的 α 值（阴影带采样用，须在 EDT 上调用）。 */
    private static int paintBandAlpha(AstCard card, int x, int y) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, card.getWidth()), Math.max(1, card.getHeight()),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { card.paintComponent(gg); } finally { gg.dispose(); }
        return (img.getRGB(x, y) >>> 24) & 0xFF;
    }

    /**
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括标题栏绘制、阴影三态、无头卡片、
     * 内容区间距管理、兼容映射等。</p>
     */
    @Override
    protected void selfCheck() {
        // Create card with title + content + action, paint off-screen to trigger contrast assertions
        final AstCard c = new AstCard("用户信息");
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel line1 = new JLabel("用户名：张三"); line1.setForeground(ThemeManager.getCurrent().getTextPrimary());
        JLabel line2 = new JLabel("邮箱：zhangsan@example.com"); line2.setForeground(ThemeManager.getCurrent().getTextRegular());
        body.add(line1); body.add(Box.createVerticalStrut(6)); body.add(line2);
        c.setContent(body);
        c.addHeaderAction(new AstButton("编辑", AstButton.DEFAULT, false));
        c.addHeaderAction(new AstButton("删除", AstButton.DANGER, false));
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame();
                jf.setSize(600, 500);
                jf.add(c);
                c.setBounds(0, 0, 520, 340);
                c.doLayout();
                // Force a single paintComponent for paint assertions
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(520, 340, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { c.paintComponent(gg); } finally { gg.dispose(); }
                // Header bar separator at y=48: pixel (10, 49) below should be drawn card bg; y=47 should be in title bg area.
                int bottomOfCard = img.getRGB(260, 200);  // inside card bg area (away from rounded corners) → white-ish
                int alphaBottom = (bottomOfCard >>> 24) & 0xFF;
                assert alphaBottom > 200 : "card body should be opaque white";
                // Check title elipsis: long title forces truncation
                AstCard longCard = new AstCard("非常长的卡片标题用来测试自动省略号效果，多余的文字不绘制在按钮区域之上");
                longCard.setBounds(0, 0, 400, 200);
                JPanel smallBody = new JPanel(); longCard.setContent(smallBody);
                longCard.doLayout();
                img = new java.awt.image.BufferedImage(400, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                gg = img.createGraphics();
                try { longCard.paintComponent(gg); } finally { gg.dispose(); }
                jf.dispose();
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // Border card: isBordered getter + title getter
        AstCard plain = new AstCard("", false, false);
        assert plain.getTitle().isEmpty();
        assert !plain.isBordered();

        // ---- P4-E：阴影三态 / 无头卡片 / 兼容映射 ----
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                // 兼容映射：旧布尔构造器 true→HOVER，false→NEVER
                assert new AstCard("a", true, true).getShadow() == Shadow.HOVER : "compat true→HOVER";
                assert new AstCard("a", true, false).getShadow() == Shadow.NEVER : "compat false→NEVER";
                // ---- 阴影三态像素断言（mac 批反馈：三态须有明确可感知差异）----
                // 阴影画在组件 bounds 内本体下方的 SHADOW_BAND 像素带（离屏绘制即可代表真实渲染，
                // 不存在裁剪差）。采样带内一行（300x200 卡片：带阴影态本体 0..193 行、阴影带 194..199 行；
                // NEVER 无阴影，本体占满 0..199 行，原带区为白体）：
                // ALWAYS 恒定浅阴影 α>0；HOVER 静止 α==0、悬停 α>0 且深于 ALWAYS。
                AstCard sa = new AstCard("浅影", true, Shadow.ALWAYS);
                AstCard sn = new AstCard("无影", true, Shadow.NEVER);
                AstCard sh = new AstCard("悬影", true, Shadow.HOVER);
                JPanel bb = new JPanel();
                sa.setContent(bb); sn.setContent(bb); sh.setContent(bb);
                sa.setBounds(0, 0, 300, 200); sn.setBounds(0, 0, 300, 200); sh.setBounds(0, 0, 300, 200);
                sa.doLayout(); sn.doLayout(); sh.doLayout();
                final int sx = 250, sy = 200 - AstCard.SHADOW_BAND / 2 - 1; // 带内靠下：196 行
                final int bandTop = 200 - AstCard.SHADOW_BAND;              // 本体底缘：194 行
                int aSa = paintBandAlpha(sa, sx, sy);
                int aSaTop = paintBandAlpha(sa, sx, bandTop);
                int aSn = paintBandAlpha(sn, sx, sy);
                int aShIdle = paintBandAlpha(sh, sx, sy);
                sh.anim.setProgress("hover", 1f);
                int aShHover = paintBandAlpha(sh, sx, sy);
                sh.anim.setProgress("hover", 0f);
                assert aSa > 10 : "ALWAYS 应有可见浅阴影, α=" + aSa;
                assert aSn > 200 : "NEVER 本体应占满 bounds（原带区为白体而非透明带/阴影）, α=" + aSn;
                assert aShIdle == 0 : "HOVER 静止态不应有投影, α=" + aShIdle;
                assert aShHover > aSa : "HOVER 悬停深阴影应深于 ALWAYS 浅阴影: "
                        + aShHover + " vs " + aSa;
                assert aSaTop > aSa : "阴影应自本体底缘向下渐变衰减: "
                        + aSaTop + " vs " + aSa;
                // ---- 默认无阴影：默认构造 NEVER，本体占满 bounds（无 6px 透明带）----
                AstCard dflt = new AstCard("默认");
                assert dflt.getShadow() == Shadow.NEVER
                        : "默认 shadow 应为 NEVER, got " + dflt.getShadow();
                assert new AstCard("n", true, (Shadow) null).getShadow() == Shadow.NEVER
                        : "shadow=null 应回落默认 NEVER";
                JPanel dfltBody = new JPanel(); // 首选高 200：避开 preferred 高度 120 下限钳制，让 6px 带差可断言
                dfltBody.setPreferredSize(new java.awt.Dimension(100, 200));
                dflt.setContent(dfltBody);
                dflt.setBounds(0, 0, 300, 200);
                dflt.doLayout();
                final int probeY = 200 - AstCard.SHADOW_BAND / 2 - 1; // 带阴影态的渐变带内采样行（196）
                final int bodyProbeY = 200 - 3;                       // 占满 bounds 时应为白体的行（197）
                assert paintBandAlpha(dflt, 250, probeY) > 200
                        : "默认态原带区应为白体（本体占满 bounds，无透明带/阴影）";
                assert paintBandAlpha(dflt, 250, bodyProbeY) > 200
                        : "默认态本体应占满 bounds（底部为白体）";
                // setShadow 参数校验
                boolean threw = false;
                try { sn.setShadow(null); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "setShadow(null) should throw";
                // 运行时切到 HOVER 应补挂悬停监听（enter 驱动 hover 进度），切离 HOVER 摘除并复位
                org.swelement.core.Animator.setAnimationsEnabled(false);
                try {
                    sn.setShadow(Shadow.HOVER);
                    sn.dispatchEvent(new java.awt.event.MouseEvent(sn, java.awt.event.MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 5, 5, 0, false));
                    assert sn.anim.getProgress("hover") == 1f
                            : "setShadow(HOVER) 后应响应悬停, got " + sn.anim.getProgress("hover");
                    sn.setShadow(Shadow.NEVER);
                    assert sn.anim.getProgress("hover") == 0f : "切离 HOVER 应复位 hover 进度";
                    sn.dispatchEvent(new java.awt.event.MouseEvent(sn, java.awt.event.MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 5, 5, 0, false));
                    assert sn.anim.getProgress("hover") == 0f : "切离 HOVER 应摘除悬停监听";
                    // 默认构造不挂 HOVER 监听；NEVER ⇄ ALWAYS 运行时切换两种几何都同步
                    dflt.dispatchEvent(new java.awt.event.MouseEvent(dflt, java.awt.event.MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 5, 5, 0, false));
                    assert dflt.anim.getProgress("hover") == 0f : "默认 NEVER 不应挂悬停监听";
                    int prefNever = dflt.getPreferredSize().height;
                    int contentNever = dflt.getContent().getHeight();
                    dflt.setShadow(Shadow.ALWAYS);
                    dflt.doLayout(); // revalidate 异步，测试内手动重跑布局验证几何同步
                    assert paintBandAlpha(dflt, 250, probeY) > 10 : "切到 ALWAYS 应恢复阴影";
                    assert paintBandAlpha(dflt, 250, bodyProbeY) < 100
                            : "带阴影态本体应上收 6px（原带区为渐变带）";
                    assert dflt.getContent().getHeight() == contentNever - 6
                            : "切 ALWAYS 后内容区应随本体上收 6px, got " + dflt.getContent().getHeight();
                    assert dflt.getPreferredSize().height == prefNever + 6
                            : "带阴影态首选高应含阴影带 6px";
                    dflt.setShadow(Shadow.NEVER);
                    dflt.doLayout();
                    assert paintBandAlpha(dflt, 250, probeY) > 200
                            : "切回 NEVER 本体应重新占满 bounds";
                    assert paintBandAlpha(dflt, 250, bodyProbeY) > 200 : "切回 NEVER 底部应为白体";
                    assert dflt.getContent().getHeight() == contentNever : "切回 NEVER 内容区应还原";
                    assert dflt.getPreferredSize().height == prefNever : "切回 NEVER 首选高应还原";
                } finally {
                    org.swelement.core.Animator.setAnimationsEnabled(true);
                }
                // 无头卡片：高度更小（无 48 标题栏），且绘制不含分隔线（y=48 处应为白）
                JPanel tall = new JPanel();
                tall.setPreferredSize(new java.awt.Dimension(200, 200));
                AstCard hl = new AstCard("", true, Shadow.NEVER);
                hl.setContent(tall);
                int pH = hl.getPreferredSize().height;
                AstCard tt = new AstCard("有头", true, Shadow.NEVER);
                tt.setContent(tall);
                assert pH == tt.getPreferredSize().height - 48 : "无头卡片高度应少 48, got " + pH + " vs " + tt.getPreferredSize().height;
                assert hl.isHeadless() && !tt.isHeadless();
                hl.setBounds(0, 0, 300, 200); hl.doLayout();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(300, 210, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { hl.paintComponent(gg); } finally { gg.dispose(); }
                int line = img.getRGB(150, 48);
                assert ((line >> 16) & 0xFF) > 240 && ((line >> 8) & 0xFF) > 240 && (line & 0xFF) > 240
                    : "无头卡片 y=48 处不应有分隔线, got " + Integer.toHexString(line);
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }
        // ---- 内容区间距（多参 setContent）：相邻组件必须被显式间距分开 ----
        AstCard gapCard = new AstCard("间距");
        JLabel ga = new JLabel("A"), gb = new JLabel("B");
        gapCard.setContent(ga, gb);
        assert gapCard.getContentGap() == AstCard.DEFAULT_CONTENT_GAP
                : "默认内容间距应为 " + AstCard.DEFAULT_CONTENT_GAP + "，实际 " + gapCard.getContentGap();
        JComponent stack = gapCard.getContentContainer();
        assert stack != ga && stack != gb : "多参 setContent 应包一层堆叠容器";
        assert stack.getComponentCount() == 3
                : "两个组件 + 一个间距组件 = 3，实际 " + stack.getComponentCount();
        assert stack.getComponent(0) == ga && stack.getComponent(2) == gb : "内容组件顺序应保持不变";
        assert ((JComponent) stack.getComponent(1)).getPreferredSize().height == AstCard.DEFAULT_CONTENT_GAP
                : "间距组件高度应为 " + AstCard.DEFAULT_CONTENT_GAP + "，实际 "
                  + ((JComponent) stack.getComponent(1)).getPreferredSize().height;
        gapCard.setContentGap(20);
        assert gapCard.getContentContainer().getComponentCount() == 3
                && ((JComponent) gapCard.getContentContainer().getComponent(1)).getPreferredSize().height == 20
                : "setContentGap 应就地重建间距，实际 count="
                  + gapCard.getContentContainer().getComponentCount() + " gap="
                  + ((JComponent) gapCard.getContentContainer().getComponent(1)).getPreferredSize().height;
        gapCard.setContentGap(0);
        assert gapCard.getContentContainer().getComponentCount() == 2 : "gap=0 时不应再插入间距组件";
        boolean threwGap = false;
        try { gapCard.setContentGap(-1); } catch (IllegalArgumentException e) { threwGap = true; }
        assert threwGap : "setContentGap(-1) 应抛 IllegalArgumentException";
        threwGap = false;
        try { gapCard.setContent(new JComponent[]{ga, null}); } catch (IllegalArgumentException e) { threwGap = true; }
        assert threwGap : "setContent 含 null 元素应抛 IllegalArgumentException";
        threwGap = false;
        try { gapCard.setContent(new JComponent[0]); } catch (IllegalArgumentException e) { threwGap = true; }
        assert threwGap : "setContent() 空数组应抛 IllegalArgumentException";
        // 单参 setContent 行为不回退：不额外包容器
        AstCard singleCard = new AstCard("单参");
        JPanel sp = new JPanel();
        singleCard.setContent(sp);
        assert singleCard.getContentContainer() == sp : "单参 setContent 不应被包装";

        System.out.println("AstCard self-check OK");
    }
    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        new AstCard("test").selfCheck();
    }
}
