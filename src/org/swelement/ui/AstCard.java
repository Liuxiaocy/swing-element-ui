package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Space;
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
 *   <li>标题栏区可整体替换为自定义头部（{@link #setHeader(JComponent)}，null 恢复默认）；
 *       正文内边距可按 {@link Space} 档位或 {@link Insets} 逐边设置
 *       （{@link #setBodyPadding(Space)}/{@link #setBodyPadding(Insets)}，null 回落主题
 *       {@code getSpaceGroup()} 默认——W15-T3）</li>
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

    /** 默认内容间距（= getSpaceElement()，尺码层 md=16；间距不随主题变化，常量直取 16）。 */
    public static final int DEFAULT_CONTENT_GAP = 16;

    /**
     * 阴影外边距（px）：带阴影态卡片本体四周内缩此值，留出的环带画柔和多层投影。
     * <p>重设计：旧底部单条渐变带（仅底缘有阴影、看起来像色条）改为环绕式软投影，
     * 多层圆角矩形由内向外 alpha 递减，模拟真实漫反射投影，视觉更轻盈大气。</p>
     */
    static final int SHADOW_PAD = 10;

    /** 卡片标题。W10-T1 去 final：运行时 {@link #setTitle(String)} 更新（审计定缺陷
     *  修复口径——此前改标题只能销毁重建）。 */
    private String title;
    private final boolean bordered;
    private Shadow shadow = Shadow.NEVER;
    private JComponent content;
    /** {@link #setContent(JComponent...)} 的入参，contentGap 变化时据此重建纵向堆叠。 */
    private JComponent[] contentParts;
    private int contentGap = DEFAULT_CONTENT_GAP;
    private final JPanel headerActions;
    /** 自定义头部组件（W15-T3；null = 默认标题栏——标题自绘 + 右沿操作区）。 */
    private JComponent customHeader;
    /** 正文内边距（W15-T3；null = 主题默认 {@code getSpaceGroup()}——token 回落）。 */
    private Insets bodyPadding;
    /** HOVER 模式的悬停监听句柄：运行时切走 HOVER 时要能摘除。 */
    private HoverFadeBehavior hoverFade;

    /**
     * 当前阴影外边距（px）：ALWAYS/HOVER 为 {@link #SHADOW_PAD}，NEVER 为 0。
     * 几何契约：带阴影态本体四周内缩此值留出环带画投影；NEVER 本体占满 bounds。
     * doLayout / getPreferredSize / paintComponent 均以此为准。
     */
    private int shadowPadPx() { return shadow == Shadow.NEVER ? 0 : SHADOW_PAD; }

    /**
     * 初始化：注册 hover 阴影过渡通道（fast 档）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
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
        int oldPad = shadowPadPx();
        this.shadow = s;
        if (s == Shadow.HOVER) {
            if (hoverFade == null) hoverFade = HoverFadeBehavior.attach(this, anim, true);
        } else if (hoverFade != null) {
            hoverFade.detach();
            hoverFade = null;
        }
        if (s != Shadow.HOVER && anim.getProgress("hover") > 0.01f) { anim.setProgress("hover", 0f); }
        // 几何切换（NEVER ⇄ 带阴影态）：本体内缩/首选尺寸随阴影外边距变化，需重跑布局
        if (shadowPadPx() != oldPad) revalidate();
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
     * 替换标题栏区为自定义头部组件（W15-T3）：头部占据整个 48px 标题栏区（无头卡片
     * 为 0 高区——不显示），内置标题文字不再绘制（分隔线保留——卡片家族观感连续），
     * 右沿操作区（{@link #addHeaderAction}）让位隐藏；头部样式（背景/边框等）由调用方
     * 自理。{@code null} 摘除恢复默认标题栏（对称口径，javadoc 写死）。
     *
     * @param h 自定义头部组件；null = 恢复默认标题栏
     */
    public void setHeader(JComponent h) {
        if (customHeader != null) remove(customHeader);
        customHeader = h;
        if (h != null) add(h);
        revalidate();
        repaint();
    }

    /**
     * 获取自定义头部组件。
     *
     * @return 自定义头部；null = 默认标题栏
     */
    public JComponent getHeader() { return customHeader; }

    /**
     * 设置正文内边距（W15-T3，档位口）：内容区四周统一按 {@link Space} 档位内缩。
     * {@code null} 清除恢复主题默认（{@code getSpaceGroup()}——token 回落对称口径，
     * javadoc 写死）。
     * <p>调用注意（W15-T7 补）：本口与 {@link #setBodyPadding(Insets)} 双 overload 并存，
     * 裸 {@code setBodyPadding(null)} 编译期无法消解目标（「引用不明确」）——清除请
     * <b>显式转型</b>：{@code setBodyPadding((Space) null)} 或
     * {@code setBodyPadding((Insets) null)}（两转型等效，均走清除回落）。</p>
     *
     * @param s 间距档位；null = 清除恢复主题默认
     */
    public void setBodyPadding(Space s) {
        if (s == null) {
            setBodyPadding((Insets) null);
            return;
        }
        int px = s.resolve(theme());
        setBodyPadding(new Insets(px, px, px, px));
    }

    /**
     * 设置正文内边距（W15-T3，逐边口）：内容区按 {@link Insets} 逐边内缩（支持非对称）。
     * {@code null} 清除恢复主题默认（{@code getSpaceGroup()}）。
     * <p>双 overload 下裸 {@code setBodyPadding(null)} 编译期歧义——清除请显式转型
     * {@code (Insets) null}（或 {@code (Space) null}，等效；详见档位口 javadoc）。</p>
     *
     * @param insets 内边距（防御性拷贝）；null = 清除恢复主题默认
     */
    public void setBodyPadding(Insets insets) {
        bodyPadding = insets == null ? null : (Insets) insets.clone();
        revalidate();
        repaint();
    }

    /** 当前生效的正文内边距四边值（bodyPadding 优先，未设置回落主题 getSpaceGroup()）。 */
    private int bodyPadTop() { return bodyPadding != null ? bodyPadding.top : theme().getSpaceGroup(); }

    private int bodyPadBottom() { return bodyPadding != null ? bodyPadding.bottom : theme().getSpaceGroup(); }

    private int bodyPadLeft() { return bodyPadding != null ? bodyPadding.left : theme().getSpaceGroup(); }

    private int bodyPadRight() { return bodyPadding != null ? bodyPadding.right : theme().getSpaceGroup(); }

    /**
     * 设置阴影层级（预留接口）。
     *
     * <p>当前仅支持二元悬停阴影，此方法保留供未来多级阴影扩展使用。</p>
     *
     * @param level 阴影层级
     */
    public void setShadowElevation(int level) { /* reserved for future multi-level shadow, currently binary hover only */ }

    /**
     * 运行时更新卡片标题（W10-T1：final 解封——审计定缺陷修复口径，此前改标题只能
     * 销毁重建；8+ 复合视图零改动收益面）。
     * <p>标题由 {@code paintComponent} 直接自绘（无标题子标签——审计稿"更新标题标签"
     * 的前提在本组件不成立，实作即改字段 + revalidate + repaint）；null 按空串处理
     * （对齐 Swing {@code setText} 惯例与构造器同口径）。空标题即无头卡片（不绘标题栏、
     * 内容区顶置），标题栏出现/消失改变布局几何，故 revalidate 必须。</p>
     *
     * @param title 新标题，null 落空串
     */
    public void setTitle(String title) {
        this.title = title == null ? "" : title;
        revalidate();
        repaint();
    }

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

    /**
     * 禁用 Swing 绘制优化：阴影环带与内容有重叠，须保证 Z 序绘制不被双缓冲优化跳过。
     */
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
        int pad = shadowPadPx(); // 带阴影态本体四周内缩，留出环带画投影
        int x = in.left + pad, y = in.top + pad;
        int w = getWidth() - in.left - in.right - 2 * pad;
        int h = getHeight() - in.top - in.bottom - 2 * pad;
        w = Math.max(0, w); h = Math.max(0, h);
        int titleH = isHeadless() ? 0 : 48;
        // W15-T3：自定义头部占据整个标题栏区（右沿操作区让位隐藏）；否则默认标题栏布局
        if (customHeader != null) {
            customHeader.setBounds(x, y, Math.max(0, w), titleH);
            customHeader.setVisible(titleH > 0);
            headerActions.setVisible(false);
        } else {
            // headerActions align to the right; use full width minus 8+8 from edges, full 48 title bar height
            headerActions.setBounds(x, y, Math.max(0, w), titleH);
            headerActions.setVisible(titleH > 0);
        }
        // content body padded：正文内边距（W15-T3 setBodyPadding 显式档优先；未设置走语义
        // token getSpaceGroup()——组件内边距基准，三层映射 group → 尺码层 lg 档 → 24px，
        // below title bar separator line (drawn at y+titleH)
        if (content != null) {
            int padT = bodyPadTop(), padB = bodyPadBottom();
            int padL = bodyPadLeft(), padR = bodyPadRight();
            int contentY = y + titleH + padT;
            int contentH = Math.max(0, h - titleH - padT - padB);
            int contentX = x + padL;
            int contentW = Math.max(0, w - padL - padR);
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
        int pad = shadowPadPx(); // 带阴影态首选尺寸含四周阴影外边距
        // 内容区内边距：setBodyPadding 显式档优先（W15-T3），未设置走语义 token
        // getSpaceGroup()（S2：element→group，左右 + 上下各一档 → lg=24）
        int padT = bodyPadTop(), padB = bodyPadBottom();
        int padL = bodyPadLeft(), padR = bodyPadRight();
        // 内容隐藏（如批十 AstSectionCard 折叠态）不贡献首选尺寸——隐藏即标题栏高度语义
        boolean showBody = content != null && content.isVisible();
        int cw = showBody ? content.getPreferredSize().width + padL + padR + 2 * pad : 360;
        int ch = titleH + padT + padB + (showBody ? content.getPreferredSize().height : 0) + 2 * pad;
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

    /** 卡片圆角直径（arc=直径口径，包私有供 selfCheck 断言，避免绘制与断言两套算法漂移）。 */
    int cardArc() { return theme().getRadiusBase() * 2; }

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
        // WCAG 1.4.11 豁免：卡片本体非键盘可操作控件（无焦点指示需求），悬停反馈由
        // 投影加深承载（评审中-8：EP 卡片 hover 惯例仅阴影加深；primary 描边变色 +
        // 半透明光晕环属视觉噪点，已移除）；故不按非文字 3.0 派生。
        // 卡片底 = 主题 overlaySurface（浮层/卡片表面 token：light 0xFFFFFF=浅色 fillBlank
        // 零视觉变化；dark 0x262727 提亮一级，达成「页面更暗、卡片提亮」的 Element 分层）
        Color bg = theme().getOverlaySurface();
        Color borderColor = bordered ? theme().getBorderBase() : new Color(0, 0, 0, 0);
        assertContrast(theme().getTextPrimary(), bg, "AstCard.body");
        // S-6 圆角语义：卡片档保持 arc=radiusBase*2（light/dark arc 8 → 半径 4px）。
        // 评审报告建议卡片改 EP 4——按 arc=直径口径本卡视觉半径已是 4px（报告把 arc 数值记作半径），
        // 故维持现状不采纳；selfCheck 有圆角几何断言兜底（cardArc()）。
        int r = cardArc();
        int pad = shadowPadPx();
        // 本体区域：NEVER 占满 bounds；ALWAYS/HOVER 四周内缩 SHADOW_PAD 留出环带画投影
        int bx = x + pad, by = y + pad, bw = w - 2 * pad, bh = h - 2 * pad;
        bw = Math.max(0, bw); bh = Math.max(0, bh);
        // 阴影三态：NEVER 无；ALWAYS 恒定浅投影；HOVER 悬停时投影加深。
        // 环绕式软投影：多层圆角矩形由内向外（每层外扩 2px），alpha 逐层递减，
        // 模拟漫反射投影，取代旧底部单条渐变带。
        float shadowFactor = shadow == Shadow.ALWAYS ? 1f : shadow == Shadow.HOVER ? hover : 0f;
        if (shadowFactor > 0.01f && bw > 4 && bh > 4) {
            // 阴影 token 单源（视觉轮 2026-09-28，值不变迁移）：HOVER=md 档 α52 / ALWAYS=sm 档 α30，
            // 历史字面值原值入 Theme token（见 Theme.getShadowAlphaSm/Md javadoc 引规范节）
            int baseAlpha = shadow == Shadow.HOVER ? theme().getShadowAlphaMd() : theme().getShadowAlphaSm();
            int layers = 6;   // 2026-11-30 间距审计：层数 4→6 逐层更薄，消除同心矩形 banding
            for (int i = layers; i >= 1; i--) {
                int grow = pad * i / layers;       // 外扩量
                int alpha = Math.round(baseAlpha * shadowFactor / i); // 外层更淡
                g2.setColor(new Color(0, 0, 0, Math.max(0, Math.min(255, alpha))));
                g2.fill(new RoundRectangle2D.Float(
                        bx - grow + 0.5f, by - grow + 0.5f,
                        bw + 2f * grow - 1f, bh + 2f * grow - 1f,
                        r + grow, r + grow));
            }
        }
        RoundRectangle2D rect = new RoundRectangle2D.Float(bx + 0.5f, by + 0.5f, bw - 1.5f, bh - 1.5f, r, r);
        g2.setColor(bg); g2.fill(rect);
        if (bordered) {
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
        }
        // 无头卡片：不绘制标题栏（分隔线 + 标题文字）
        if (isHeadless()) { g2.dispose(); return; }
        // Title bar separator at by+48 (1px, BORDER_BASE)
        g2.setColor(theme().getBorderBase());
        g2.drawLine(bx, by + 48, bx + bw, by + 48);
        // W15-T3：自定义头部接管标题栏区——内置标题文字不再绘制（分隔线保留）
        if (customHeader != null) { g2.dispose(); return; }
        // Title string: bold 16px, bx+20, baseline vertically centered in 48px title bar
        g2.setColor(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), bg, "AstCard.title");
        g2.setFont(theme().getFontLarge().deriveFont(Font.BOLD));
        FontMetrics fm = g2.getFontMetrics();
        int titleBaseline = by + (48 - fm.getHeight()) / 2 + fm.getAscent();
        // Don't paint title on top of right-justified headerActions (max title width: width - actions.width - 28px)
        int actionsW = headerActions.getPreferredSize().width + 28;
        int availableW = Math.max(10, bw - actionsW);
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
            g2.drawString(shown, bx + theme().getSpaceGroup(), titleBaseline); // 与内容区左缘同一档（S2：group → lg=24）对齐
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
        // S-6 圆角几何：卡片档 arc = radiusBase*2（直径语义；light/dark 8）
        assert new AstCard("圆角").cardArc() == theme().getRadiusBase() * 2
                : "卡片圆角应保持 radiusBase*2（arc 口径）";
        // Create card with title + content + action, paint off-screen to trigger contrast assertions
        final AstCard c = new AstCard("用户信息");
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel line1 = new JLabel("用户名：张三"); line1.setForeground(ThemeManager.getCurrent().getTextPrimary());
        JLabel line2 = new JLabel("邮箱：zhangsan@example.com"); line2.setForeground(ThemeManager.getCurrent().getTextRegular());
        body.add(line1); body.add(Box.createVerticalStrut(6)); body.add(line2);
        c.setContent(body);
        c.addHeaderAction(new AstButton("编辑", AstButton.Type.DEFAULT, false));
        c.addHeaderAction(new AstButton("删除", AstButton.Type.DANGER, false));
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame();
                jf.setSize(600, 500);
                jf.add(c);
                c.setBounds(0, 0, 520, 340);
                c.doLayout();
                // T3-2 间距 token 化：内容区四周内边距必须等于 getSpaceGroup() 档
                // （S2 容器慷慨化：element(md=16) → group(lg=24)，上下/左右统一 24）
                int md = ThemeManager.getCurrent().getSpaceGroup();
                assert c.getContent().getX() == md
                        : "内容区左内边距应为 getSpaceGroup()=" + md + ", got " + c.getContent().getX();
                assert c.getContent().getY() == 48 + md
                        : "内容区顶内边距应为 48+getSpaceGroup()=" + (48 + md) + ", got " + c.getContent().getY();
                assert c.getContent().getWidth() == 520 - 2 * md
                        : "内容区左右内边距应各 getSpaceGroup()=" + md + ", got 宽 " + c.getContent().getWidth();
                assert c.getContent().getHeight() == 340 - 48 - 2 * md
                        : "内容区高应扣标题栏48+上下各一档 getSpaceGroup(), got " + c.getContent().getHeight();
                // 首选尺寸同源：宽 = 内容宽 + 左右各一档 lg；高 = 标题栏48 + 上下各一档 lg + 内容高
                // （均为下限钳制前的理论值，最小 240×120 由 getPreferredSize 内部保证）
                assert c.getPreferredSize().width == Math.max(240, body.getPreferredSize().width + 2 * md)
                        : "首选宽应含左右各一档 getSpaceGroup(), got " + c.getPreferredSize().width;
                assert c.getPreferredSize().height == Math.max(120, 48 + 2 * md + body.getPreferredSize().height)
                        : "首选高应含标题栏48+上下各一档 getSpaceGroup(), got " + c.getPreferredSize().height;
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
                // ---- 阴影三态像素断言（重设计：环绕式软投影，本体四周内缩 SHADOW_PAD）----
                // 300x200 卡片：带阴影态本体位于 [10,10]-[290,190]，四周 10px 环带画多层投影。
                // 采样点 (5,5) 在左上阴影环带内：NEVER 为白体（本体占满），ALWAYS 有阴影 α>0。
                AstCard sa = new AstCard("浅影", true, Shadow.ALWAYS);
                AstCard sn = new AstCard("无影", true, Shadow.NEVER);
                AstCard sh = new AstCard("悬影", true, Shadow.HOVER);
                JPanel bb = new JPanel();
                sa.setContent(bb); sn.setContent(bb); sh.setContent(bb);
                sa.setBounds(0, 0, 300, 200); sn.setBounds(0, 0, 300, 200); sh.setBounds(0, 0, 300, 200);
                sa.doLayout(); sn.doLayout(); sh.doLayout();
                final int shadowX = 150, shadowY = 3;     // 顶边阴影环带中点（投影最集中处）
                final int bodyX = 150, bodyY = 100;       // 本体中心
                int aSa = paintBandAlpha(sa, shadowX, shadowY);
                int aSn = paintBandAlpha(sn, shadowX, shadowY);
                int aShIdle = paintBandAlpha(sh, shadowX, shadowY);
                sh.anim.setProgress("hover", 1f);
                int aShHover = paintBandAlpha(sh, shadowX, shadowY);
                sh.anim.setProgress("hover", 0f);
                assert aSa > 6 : "ALWAYS 应有可见浅阴影（调轻后阈值同步 10→6）, α=" + aSa;
                assert aSn > 200 : "NEVER 本体应占满 bounds（环带区为白体）, α=" + aSn;
                assert aShIdle == 0 : "HOVER 静止态不应有投影, α=" + aShIdle;
                assert aShHover > aSa : "HOVER 悬停深阴影应深于 ALWAYS 浅阴影: "
                        + aShHover + " vs " + aSa;
                // ---- 叶子悬停接力（2026-11-28）：光标移到卡片内容里的按钮上，HOVER 投影不得淡出 ----
                // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：悬停监听只挂在卡片自身时，
                // 光标一进入内容里的按钮/输入框/滚动区即 EXITED → stop(HOVER)，投影在光标仍悬在
                // 卡片上时淡出。契约：按真实派发语义（卡片 EXITED + 按钮 ENTERED）hover 进度保持 1；
                // 按钮 EXITED 且无后继进入才回落。
                AstCard rc = new AstCard("接力", true, Shadow.HOVER);
                javax.swing.JButton rb = new javax.swing.JButton("行内按钮");
                rc.setContent(rb);
                rc.setBounds(0, 0, 300, 200);
                rc.doLayout();
                org.swelement.core.Animator.setAnimationsEnabled(false);   // 直接落终值：断言确定性
                try {
                    long t = System.currentTimeMillis();
                    rc.dispatchEvent(new java.awt.event.MouseEvent(rc, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 150, 5, 0, false));
                    assert rc.anim.getProgress("hover") == 1f : "悬停卡片应出投影";
                    rc.dispatchEvent(new java.awt.event.MouseEvent(rc, java.awt.event.MouseEvent.MOUSE_EXITED, t, 0, 150, 5, 0, false));
                    rb.dispatchEvent(new java.awt.event.MouseEvent(rb, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 5, 5, 0, false));
                    assert rc.anim.getProgress("hover") == 1f
                            : "光标移到卡片内按钮上应保持悬停投影, progress=" + rc.anim.getProgress("hover");
                    rb.dispatchEvent(new java.awt.event.MouseEvent(rb, java.awt.event.MouseEvent.MOUSE_EXITED, t, 0, 5, 5, 0, false));
                    assert rc.anim.getProgress("hover") == 0f
                            : "离开卡片后投影应回落, progress=" + rc.anim.getProgress("hover");
                } finally { org.swelement.core.Animator.setAnimationsEnabled(true); }
                // 本体中心三态均应为不透明白体
                assert paintBandAlpha(sa, bodyX, bodyY) > 200 : "ALWAYS 本体中心应为白体";
                assert paintBandAlpha(sn, bodyX, bodyY) > 200 : "NEVER 本体中心应为白体";
                // ---- 默认无阴影：默认构造 NEVER，本体占满 bounds ----
                AstCard dflt = new AstCard("默认");
                assert dflt.getShadow() == Shadow.NEVER
                        : "默认 shadow 应为 NEVER, got " + dflt.getShadow();
                assert new AstCard("n", true, (Shadow) null).getShadow() == Shadow.NEVER
                        : "shadow=null 应回落默认 NEVER";
                JPanel dfltBody = new JPanel();
                dfltBody.setPreferredSize(new java.awt.Dimension(100, 200));
                dflt.setContent(dfltBody);
                dflt.setBounds(0, 0, 300, 200);
                dflt.doLayout();
                assert paintBandAlpha(dflt, shadowX, shadowY) > 200
                        : "默认态环带区应为白体（本体占满 bounds，无阴影）";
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
                    // 默认构造不挂 HOVER 监听；NEVER ⇄ ALWAYS 运行时切换几何同步
                    dflt.dispatchEvent(new java.awt.event.MouseEvent(dflt, java.awt.event.MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 5, 5, 0, false));
                    assert dflt.anim.getProgress("hover") == 0f : "默认 NEVER 不应挂悬停监听";
                    int prefNever = dflt.getPreferredSize().height;
                    int contentNever = dflt.getContent().getHeight();
                    dflt.setShadow(Shadow.ALWAYS);
                    dflt.doLayout(); // revalidate 异步，测试内手动重跑布局验证几何同步
                    assert paintBandAlpha(dflt, shadowX, shadowY) > 6 : "切到 ALWAYS 应恢复阴影（调轻后阈值 10→6）";
                    assert paintBandAlpha(dflt, bodyX, bodyY) > 200 : "带阴影态本体中心仍为白体";
                    // 带阴影态内容区高 = NEVER 内容高 - 2*SHADOW_PAD（上下各内缩 10）
                    assert dflt.getContent().getHeight() == contentNever - 2 * AstCard.SHADOW_PAD
                            : "切 ALWAYS 后内容区应随本体内缩 2*SHADOW_PAD, got " + dflt.getContent().getHeight();
                    // 带阴影态首选高 = NEVER 首选高 + 2*SHADOW_PAD
                    assert dflt.getPreferredSize().height == prefNever + 2 * AstCard.SHADOW_PAD
                            : "带阴影态首选高应含 2*SHADOW_PAD";
                    dflt.setShadow(Shadow.NEVER);
                    dflt.doLayout();
                    assert paintBandAlpha(dflt, shadowX, shadowY) > 200
                            : "切回 NEVER 本体应重新占满 bounds";
                    assert paintBandAlpha(dflt, bodyX, bodyY) > 200 : "切回 NEVER 本体中心应为白体";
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

        // ---- 暗色分层：卡片底 overlaySurface 化后，深色主题下本体像素应为 overlaySurface ----
        // （= 0x262727 提亮一级，与窗口底 fillBlank 0x141414 分层；参照 AstTree 修复模式：
        //   setCurrent 深色主题 → 离屏绘制采样本体中心 == overlaySurface + 对比度断言 → finally 恢复主题）
        String savedCardTheme = theme().getName();
        final Throwable[] cardDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getOverlaySurface();
                    assertContrast(theme().getTextPrimary(), dfb, "AstCard.body (" + dark + ")");
                    AstCard dc = new AstCard("暗色卡片");
                    dc.setContent(new JPanel());
                    dc.setBounds(0, 0, 300, 200);
                    dc.doLayout();
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dc.paintComponent(dgg); } finally { dgg.dispose(); }
                    int px = dimg.getRGB(150, 100); // NEVER 本体中心
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 卡片本体应为 overlaySurface, px=" + px;
                }
            } catch (Throwable t) { cardDarkErr[0] = t; }
        }}); } catch (Throwable t) { cardDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedCardTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedCardTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (cardDarkErr[0] != null) throw new RuntimeException(cardDarkErr[0]);
        assert savedCardTheme.equals(theme().getName()) : "Card dark 分支后主题现场应恢复";

        // ---- W10-T1：setTitle（final 解封——审计定缺陷修复口径）----
        {
            AstCard tc = new AstCard("用户信息");
            assert "用户信息".equals(tc.getTitle()) : "钉前提：初始标题";
            tc.setTitle("订单详情");
            assert "订单详情".equals(tc.getTitle()) : "setTitle 后 getTitle()==新值";
            tc.setTitle(null);
            assert tc.getTitle().isEmpty() : "setTitle(null) 应落空串（setText 惯例）";
            // paint 实读 title：空标题 → 无头（y=48 无分隔线）；设回标题 → 分隔线回来
            tc.setBounds(0, 0, 300, 200);
            tc.doLayout();
            java.awt.image.BufferedImage noImg = new java.awt.image.BufferedImage(
                    300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ng = noImg.createGraphics();
            try { tc.paintComponent(ng); } finally { ng.dispose(); }
            int pHeadless = noImg.getRGB(150, 48);
            tc.setTitle("回来");
            tc.doLayout();
            java.awt.image.BufferedImage yesImg = new java.awt.image.BufferedImage(
                    300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D yg = yesImg.createGraphics();
            try { tc.paintComponent(yg); } finally { yg.dispose(); }
            int pHeaded = yesImg.getRGB(150, 48);
            assert !tc.isHeadless() : "设回标题应退出无头态";
            assert pHeadless != pHeaded
                    : "标题栏分隔线应随 setTitle 出现（paint 实读 title）, headless="
                      + Integer.toHexString(pHeadless) + " headed=" + Integer.toHexString(pHeaded);
            // setTitle("") 显式空串 → 无头（与 null 同口径）
            tc.setTitle("");
            assert tc.isHeadless() : "置空标题应变无头";
        }

        // ---- W15-T3：setHeader 替换标题栏区 + setBodyPadding 正文内边距 ----
        {
            // setHeader(JComponent)：自定义头部占据 48px 标题栏区，内置标题让位、右沿操作区隐藏；
            // setHeader(null) 摘除恢复默认标题栏。
            AstCard hc = new AstCard("默认标题");
            JPanel bodyH = new JPanel();
            hc.setContent(bodyH);
            JPanel custom = new JPanel();
            custom.setPreferredSize(new java.awt.Dimension(100, 48));
            hc.setHeader(custom);
            assert hc.getHeader() == custom : "setHeader 读回";
            hc.setBounds(0, 0, 400, 300);
            hc.doLayout();
            assert custom.getParent() == hc : "自定义头部应挂到卡上";
            assert custom.getX() == 0 && custom.getY() == 0
                    && custom.getWidth() == 400 && custom.getHeight() == 48
                    : "自定义头部应占据标题栏区 (0,0,400,48), got " + custom.getBounds();
            assert !hc.headerActions.isVisible() : "自定义头部接管后右沿操作区应让位隐藏";
            // 离屏绘制烟测：自定义头部 + 卡体不抛（对比度断言走既有路径）
            java.awt.image.BufferedImage hImg = new java.awt.image.BufferedImage(
                    400, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D hG = hImg.createGraphics();
            try { hc.paintComponent(hG); } finally { hG.dispose(); }
            hc.setHeader(null);
            hc.doLayout();
            assert hc.getHeader() == null : "setHeader(null) 摘除读回";
            assert custom.getParent() == null : "setHeader(null) 应摘除自定义头部";
            assert hc.headerActions.isVisible() : "恢复默认标题栏后右沿操作区应可见";
            // setBodyPadding(Space)：正文内边距按档位生效
            AstCard pc = new AstCard("内边距");
            JPanel bodyP = new JPanel();
            pc.setContent(bodyP);
            pc.setBodyPadding(Space.MD);
            pc.setBounds(0, 0, 400, 300);
            pc.doLayout();
            int md15 = theme().getSpaceMd();
            assert bodyP.getX() == md15 : "setBodyPadding(Space.MD) 左内边距应为 " + md15
                    + ", got " + bodyP.getX();
            assert bodyP.getY() == 48 + md15 : "顶内边距应为 48+" + md15 + ", got " + bodyP.getY();
            assert bodyP.getWidth() == 400 - 2 * md15 : "左右内边距应各 " + md15
                    + ", got 宽 " + bodyP.getWidth();
            assert bodyP.getHeight() == 300 - 48 - 2 * md15 : "上下内边距应各 " + md15
                    + ", got 高 " + bodyP.getHeight();
            // setBodyPadding(Insets)：非对称内边距逐边生效
            pc.setBodyPadding(new Insets(5, 10, 15, 20));
            pc.doLayout();
            assert bodyP.getX() == 10 && bodyP.getY() == 48 + 5 : "Insets 左/顶内边距, got "
                    + bodyP.getX() + "/" + bodyP.getY();
            assert bodyP.getWidth() == 400 - 10 - 20 : "Insets 左右内边距独立, got 宽 " + bodyP.getWidth();
            assert bodyP.getHeight() == 300 - 48 - 5 - 15 : "Insets 上下内边距独立, got 高 " + bodyP.getHeight();
            // 首选尺寸同源（非对称档计入对应边）
            Dimension prefP = pc.getPreferredSize();
            assert prefP.height == Math.max(120, 48 + 5 + 15 + bodyP.getPreferredSize().height)
                    : "首选高应含标题栏48+上下独立内边距, got " + prefP.height;
            // null 清除恢复主题默认（token 回落对称口径；双 overload 下 null 需显式转型）
            pc.setBodyPadding((Insets) null);
            pc.doLayout();
            int gp15 = theme().getSpaceGroup();
            assert bodyP.getX() == gp15 && bodyP.getY() == 48 + gp15
                    : "setBodyPadding(null) 应回落 getSpaceGroup()=" + gp15 + ", got "
                      + bodyP.getX() + "/" + bodyP.getY();
        }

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
