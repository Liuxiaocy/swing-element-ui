package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.ListenerList;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * 警告提示组件 — Element UI Alert 的 Java Swing 实现。
 *
 * <p>用于页面中展示重要的提示信息，支持四种类型：成功（SUCCESS）、警告（WARNING）、信息（INFO）、错误（ERROR）。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>两种模式：精简模式（仅标题）和完整模式（标题 + 描述）</li>
 *   <li>支持可关闭按钮（closable），点击后触发淡出动画</li>
 *   <li>入场/退场淡入淡出动画，alpha 通道平滑过渡</li>
 *   <li>类型语义由左侧矢量图标色承载（评审批 D：竖条已移除，反馈家族统一）</li>
 *   <li>描述文字自动换行（CJK 友好），最多显示 2 行，超出以省略号截断</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 完整模式（带描述，可关闭）
 * AstAlert alert = new AstAlert(AstAlert.SUCCESS, "操作成功", "数据已保存到服务器", true);
 * panel.add(alert);
 *
 * // 精简模式（仅标题，无关闭按钮）
 * AstAlert info = new AstAlert(AstAlert.INFO, "提示", null, false);
 * panel.add(info);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>继承自 {@link AstContainerComponent}，使用绝对布局放置关闭按钮</li>
 *   <li>固定高度由内容派生（无描述 40px，有描述按行数计算），不随父容器拉伸</li>
 *   <li>关闭动画期间逐步缩小 preferredSize，复刻 Element UI 的回缩效果</li>
 *   <li>所有绘制通过 {@code paintComponent} 完成，包含反锯齿和 alpha 混合</li>
 * </ul>
 */
public class AstAlert extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstAlert.class);

    /**
     * 告警类型（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code Type.ERROR.ordinal() == ERROR == 3}），旧 int 调用经
     * {@link #AstAlert(int, String, String, boolean)} deprecated 通道继续可用；
     * 一致性由 selfCheck 逐值断言守护（int 常量须保持字面值：switch-case 依赖
     * 编译期常量，不能取 ordinal()）。
     */
    public enum Type { SUCCESS, WARNING, INFO, ERROR }

    /** 告警类型常量：成功。@deprecated 用 {@link Type#SUCCESS}。 */
    @Deprecated
    public static final int SUCCESS = 0, /** 告警类型常量：警告。@deprecated 用 {@link Type#WARNING}。 */ WARNING = 1,
        /** 告警类型常量：信息。@deprecated 用 {@link Type#INFO}。 */ INFO = 2, /** 告警类型常量：错误。@deprecated 用 {@link Type#ERROR}。 */ ERROR = 3;

    /**
     * 四种告警类型的背景 tint（S-1 token 化）：{@code lerp(类型语义色, fillBlank, 0.9)} 派生。
     * <p>light 下与旧硬编码逐位一致：success→#F0F9EB、warning→#FDF6EC、info→#F4F4F5、
     * danger→#FEF0F0（selfCheck 有零变化断言）；dark 下随主题语义色/fillBlank 派生为深色 tint。</p>
     */
    private Color bgTint(int t) { return ElementTheme.lerp(typeColor(t), theme().getFillBlank(), 0.9f); }

    /** 类型图标尺寸（px）：位于左侧 16px 处，占位宽度 < LEFT_PAD(40)。
     *  评审批 D：16→20（与 14px BOLD 标题同行，精简模式更醒目）。 */
    private static final int ICON_SIZE = 20;

    /** S-9：告警标题字体 = small 档 14 + BOLD（行内强调；绘制与 selfCheck 共用同一公式）。 */
    Font alertTitleFont() { return theme().getFontSmall().deriveFont(Font.BOLD); }

    /** 内边距（标题/描述区域的上下留白）。间距 S2：12 系→16；首选高公式（computeFixedH）与绘制公式同步。 */
    private static final int PAD = 16;
    /** 标题行高度（像素）。 */
    private static final int TITLE_LINE_H = 20;
    /** 描述行高度（像素）。 */
    private static final int DESC_LINE_H = 18;
    /** 标题↔描述垂直间距（computeFixedH 高度公式与 paint 描述行 y 同源）。间距 S2：4→8（sm 档，R5 小 gap 上靠）。 */
    private static final int TITLE_DESC_GAP = 8;
    /** 左侧内容区起始偏移（预留图标 + 间距）。 */
    private static final int LEFT_PAD = 40;

    /** 右侧内容区内边距（S2 token 化：字面 16 → spaceMd 尺码层，值不变）。 */
    private int rightPad() { return theme().getSpaceMd(); }

    /**
     * 用户关闭监听注册表（W14-T5，强引用多播，开发规范 §8.1）。
     * <p>仅 <b>× 用户关闭路径</b>广播；程序 {@link #close(Runnable)} 不广播（完成回调走
     * onClosed 参数，两通路独立）。</p>
     */
    private final ListenerList<Runnable> closeListeners = new ListenerList<Runnable>();
    /** 已进入关闭流程（closeInternal 启动退场动画后置位；× 重复触发守卫）。 */
    private boolean closing;
    /** 关闭动画完成后的回调。 */
    private Runnable onClosed;
    /** 关闭动画前保存的原始宽度和高度。 */
    private int origW, origH;
    /** 告警类型（SUCCESS/WARNING/INFO/ERROR）。 */
    private final int type;
    /** 标题文本。 */
    private final String title;
    /** 描述文本（可为 null，表示精简模式）。 */
    private final String desc;
    /** 是否显示关闭按钮。 */
    private final boolean closable;
    /** 关闭按钮（仅 closable 时创建）。 */
    private AstCloseButton closeBtn;

    /**
     * 初始化组件，注册入场和退场动画。
     * <p>入场动画 300ms（easeOut），退场动画 250ms（easeIn）。</p>
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("in", theme().getAnimSlow(), Easing::easeOut);
        anim.register("out", theme().getAnimBase(), Easing::easeIn);
    }

    /**
     * 根据告警类型返回对应的强调色（主题色）。
     *
     * @param t 告警类型常量
     * @return 对应类型的主题强调色
     */
    private Color typeColor(int t) {
        Theme theme = theme();
        switch (t) {
            case SUCCESS: return theme.getSuccess();
            case WARNING: return theme.getWarning();
            case INFO: return theme.getInfo();
            default: return theme.getDanger();
        }
    }

    /**
     * 根据告警类型返回对应的 AstIcon 矢量图标类型（替代原 √/!/i/× 字符串字形）。
     *
     * @param t 告警类型常量
     * @return 对应的 {@link AstIcon.Type}（SUCCESS/WARNING/INFO/ERROR）
     */
    private static AstIcon.Type typeIcon(int t) {
        switch (t) {
            case SUCCESS: return AstIcon.Type.SUCCESS;
            case WARNING: return AstIcon.Type.WARNING;
            case INFO: return AstIcon.Type.INFO;
            default: return AstIcon.Type.ERROR;
        }
    }

    /**
     * 绘制左侧类型图标（AstIcon 矢量：实心类型色圆底/三角 + 白色符号）。
     * <p>图标随入场/退场动画整体淡入淡出（AlphaComposite 与组件 alpha 联动）。
     * 对比度豁免（WCAG 1.4.11）：图标为类型信息的冗余视觉——标题/正文
     * 文字已承载全部语义；圆内白色符号为图形非文字，不适用 ≥4.5:1 文字对比度。</p>
     *
     * @param g2  目标画布
     * @param y   图标左上角 y（按精简/完整模式分别对齐内容垂直中线）
     * @param a   当前动画 alpha（0-255）
     */
    private void paintTypeIcon(Graphics2D g2, int y, int a) {
        Graphics2D ig = (Graphics2D) g2.create();
        ig.setComposite(java.awt.AlphaComposite.SrcOver.derive(a / 255f));
        ig.translate(16, y);
        AstIcon.paintIcon(ig, typeIcon(type), typeColor(type), ICON_SIZE, 0f);
        ig.dispose();
    }

    /**
     * 构造告警提示组件（推荐入口：类型安全的 {@link Type} 枚举）。
     *
     * @param type    告警类型枚举（null 按 {@link Type#SUCCESS} 处理）
     * @param title   标题文本
     * @param desc    描述文本，传入 {@code null} 时使用精简模式（仅显示标题，高度 36px）
     * @param closable 是否显示关闭按钮，点击关闭按钮后可触发退场动画
     */
    public AstAlert(Type type, String title, String desc, boolean closable) {
        this((type == null ? Type.SUCCESS : type).ordinal(), title, desc, closable);
    }

    /**
     * 构造告警提示组件。
     *
     * @param type    告警类型，使用 {@link #SUCCESS}、{@link #WARNING}、{@link #INFO}、{@link #ERROR} 常量
     * @param title   标题文本
     * @param desc    描述文本，传入 {@code null} 时使用精简模式（仅显示标题，高度 36px）
     * @param closable 是否显示关闭按钮，点击关闭按钮后可触发退场动画
     * @deprecated 用 {@link #AstAlert(Type, String, String, boolean)}（M3-12 常量枚举统一；
     *             int 值 = Type 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstAlert(int type, String title, String desc, boolean closable) {
        this.type = type;
        this.title = title;
        this.desc = desc;
        this.closable = closable;
        // 不预置显式 preferredSize：getter 已尊重显式值（close 回缩动画通路），预置的
        // 36/56 粗略值会钉死布局并屏蔽 computeFixedH 自动计算（完整模式多行时高度不足）
        setLayout(null); // AstCloseButton 绝对定位
        if (closable) {
            closeBtn = new AstCloseButton(20);
            // W14-T5：× 用户关闭独立通知通路——先广播 closeListeners 再走 closeInternal。
            // 旧实现 close(() -> {}) 会把 this.onClosed 覆盖清成空回调（普查陷阱⑧：程序
            // close(myCb) 退场动画进行中点 × → myCb 丢失）；closing 守卫使已在关闭流程
            // （程序或首次 ×）时的 × 为 no-op（不重复通知/不重启退场动画/不清 onClosed）。
            closeBtn.addActionListener(e -> {
                if (closing) return;
                fireCloseListeners();
                closeInternal();
            });
            add(closeBtn);
        }
        anim.go("in", 0f, 1f);
    }

    /**
     * 注册用户关闭监听（W14-T5）：用户点击 × 关闭时回调（多监听器按注册序
     * 全部通知；单监听器异常留痕不阻断）。el-alert @close 等价物——旧实现 × 硬编码空回调，
     * 用户手关后调用方不知情。
     * <p>通路独立：程序 {@link #close(Runnable)} 不广播本监听（其完成回调走 onClosed 参数）。
     * 监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。</p>
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addCloseListener(Runnable l) {
        if (l == null) throw new IllegalArgumentException("close listener must not be null");
        closeListeners.add(l);
    }

    /**
     * 移除用户关闭监听（未注册时无操作；null 忽略）。
     *
     * @param l 监听器
     */
    public void removeCloseListener(Runnable l) { closeListeners.remove(l); }

    /** 广播用户关闭通知（× 路径专用；活监听器快照；单监听器 RuntimeException 留痕不阻断——W13-T1 先例）。 */
    private void fireCloseListeners() {
        for (Runnable l : closeListeners.snapshot()) {
            try {
                l.run();
            } catch (RuntimeException e) {
                LOG.warn("close listener threw: " + e);
            }
        }
    }

    /**
     * 名称钩子：批次三 · 3b C 类写点改钩子（数据派生、每次取用即刷新——AstChart 先例；
     * 旧写点仅构造期执行一次，「改名不刷新」缺陷随迁移天然修复）；名称 = 标题。
     */
    @Override
    protected String accessibleName() {
        return title;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：预警。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.ALERT;
    }

    /**
     * 布局子组件，将关闭按钮定位到右上角。
     */
    @Override
    public void doLayout() {
        super.doLayout();
        if (closeBtn != null) {
            int boxH = Math.min(getHeight(), computeFixedH(getWidth()));
            closeBtn.setBounds(getWidth() - rightPad() - 20, (boxH - 20) / 2, 20, 20); // S2：右内距字面 16 → rightPad() token
        }
    }

    /**
     * 根据可用宽度计算组件的固定高度。
     * <p>无描述时固定 36px（评审批 D 40→36）；有描述时按换行行数计算，最多 2 行。</p>
     *
     * @param availW 可用宽度（像素）
     * @return 计算后的固定高度
     */
    private int computeFixedH(int availW) {
        if (desc == null) return 36; // 评审批 D：精简高 40→36
        int descW = Math.max(20, availW - LEFT_PAD - rightPad());
        int lines = wrapLines(getFontMetrics(theme().getFontSmall()), desc, descW, 2).length;
        return Math.max(36, PAD + TITLE_LINE_H + TITLE_DESC_GAP + lines * DESC_LINE_H + PAD);
    }

    /**
     * 首选尺寸：显式 setPreferredSize 过的值优先，否则按内容自动计算（360 宽 + computeFixedH）。
     * <p>回缩动画通路修复：close 动画期间 paintComponent 逐帧 {@code setPreferredSize(origW, h)}
     * 收缩，而布局管理器只读本 getter——恒返回自动计算值会把显式值忽略掉，回缩沦为死代码。
     * 动画结束回调 {@code setPreferredSize(null)} 后恢复自动计算。</p>
     */
    @Override public Dimension getPreferredSize() {
        return isPreferredSizeSet() ? new Dimension(super.getPreferredSize())
                                    : new Dimension(360, computeFixedH(360));
    }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, computeFixedH(360)); }

    /**
     * 同步关闭按钮的透明度和可交互性，与淡入淡出动画进度联动。
     */
    private void syncClose() {
        if (closeBtn == null) return;
        float a = anim.getProgress("in") * (1 - anim.getProgress("out"));
        closeBtn.setAlpha(a);
        closeBtn.setInteractive(a > 0.5f && isEnabled());
    }

    /**
     * 关闭告警提示，播放退场动画（高度缩小 + 淡出），动画完成后触发回调。
     * <p>W14-T5：程序口零变化（仍设置 onClosed → 退场动画 → 完成回调）；× 用户路径经
     * 独立通知通路（{@link #addCloseListener}）走同一退场收口，不再覆盖本回调
     * （普查陷阱⑧修复——行为变化随 T7 CHANGELOG 声明）。</p>
     *
     * @param onClosed 退场动画完成后的回调，可为 {@code null}
     */
    public void close(Runnable onClosed) {
        this.onClosed = onClosed;
        closeInternal();
    }

    /**
     * 退场动画通路（程序 close(Runnable) 与 × 用户关闭共用）：记录回缩基准 → 播放退场动画
     * → 完成收口（清显式 preferredSize、触发 onClosed 后清引用）。置位 {@code closing}
     * （× 重复触发守卫）。
     */
    private void closeInternal() {
        closing = true;
        origW = getPreferredSize().width;
        origH = getPreferredSize().height;
        anim.get("out").go(0f, 1f, () -> {
            // 回缩动画结束：清除逐帧写入的显式 preferredSize，恢复 getter 自动计算
            setPreferredSize(null);
            revalidate();
            if (this.onClosed != null) {
                Runnable r = this.onClosed;
                this.onClosed = null;
                r.run();
            }
        });
    }

    /**
     * 设置组件启用/禁用状态。
     * <p>禁用时关闭按钮灰化且不可点击，同时刷新关闭按钮的可交互性。</p>
     *
     * @param b {@code true} 启用，{@code false} 禁用
     */
    @Override
    public void setEnabled(boolean b) {
        super.setEnabled(b);
        if (closeBtn != null) closeBtn.setEnabled(b); // 禁用态：关闭 × 灰化且不可点
        syncClose(); // 无动画 tick 时也要刷新 × 的可交互性（如淡入完成后才启用）
    }

    /**
     * 绘制组件，包括背景色、类型图标、标题和描述文字（评审批 D：无竖条）。
     * <p>支持入场（alpha 渐增）和退场（高度缩小 + alpha 渐减）动画效果。</p>
     */
    @Override
    protected void paintComponent(Graphics g) {
        // 关闭动画期间缩小 preferredSize（复刻原始 outAnim 回调行为）
        float outProgress = anim.getProgress("out");
        if (outProgress > 0f && origH > 0) {
            int h = Math.max(1, Math.round(origH * (1 - outProgress)));
            setPreferredSize(new Dimension(origW, h));
            revalidate();
        }
        syncClose();
        int a = Math.round(255 * anim.getProgress("in") * (1 - outProgress));
        if (a <= 0) return;
        Graphics2D g2 = createGraphics(g);
        int w = getWidth();
        int boxH = Math.min(getHeight(), computeFixedH(w));
        // S-6 圆角语义统一：告警条整体 4px 圆角（arc=直径语义 radiusBase*2）
        float arc = theme().getRadiusBase() * 2f;
        RoundRectangle2D shell = new RoundRectangle2D.Float(0, 0, w, boxH, arc, arc);
        Shape oldClip = g2.getClip();
        g2.clip(shell);
        g2.setColor(new Color(bgTint(type).getRed(), bgTint(type).getGreen(), bgTint(type).getBlue(), a));
        g2.fillRoundRect(0, 0, w, boxH, Math.round(arc), Math.round(arc));
        // 评审批 D：左侧 4px 类型竖条移除——语义由图标色承载（反馈家族统一无竖条），
        // EP Alert 为 4px 圆角无竖条
        g2.setClip(oldClip);

        int availW = Math.max(20, w - LEFT_PAD - rightPad());
        // 缺陷7修复：标题必须显式设色。历史实现标题色继承「竖条」的 setColor(typeColor)，
        // 评审批 D 移除竖条时把 setColor 一并删除——标题沿用画底的 bgTint 浅色，浅底浅字不可见。
        // 现按 EP Alert 语义（标题=textPrimary、描述=textRegular）显式设色，并断言 AA 对比度。
        Color titleColor = theme().getTextPrimary();
        AstAlert.this.assertContrast(titleColor, bgTint(type), "AstAlert 标题 on 类型 tint 底");
        g2.setColor(new Color(titleColor.getRed(), titleColor.getGreen(), titleColor.getBlue(), a));
        // S-9 字号映射：Alert 标题为告警行内强调文字 → small 档 14（BOLD 字重保留）；描述字本就走 small 档
        if (desc == null) {
            // 精简模式（高40）：图标与标题垂直居中
            paintTypeIcon(g2, (boxH - ICON_SIZE) / 2, a);
            g2.setFont(alertTitleFont());
            FontMetrics tfm = g2.getFontMetrics();
            g2.drawString(truncate(tfm, title, availW), LEFT_PAD, (boxH - tfm.getHeight()) / 2f + tfm.getAscent());
        } else {
            // 完整模式：标题上、描述下（描述最多 2 行，超出省略号截断）
            paintTypeIcon(g2, PAD + (TITLE_LINE_H - ICON_SIZE) / 2, a);
            g2.setFont(alertTitleFont());
            FontMetrics tfm = g2.getFontMetrics();
            g2.drawString(truncate(tfm, title, availW), LEFT_PAD, PAD + (TITLE_LINE_H - tfm.getHeight()) / 2f + tfm.getAscent());
            g2.setFont(theme().getFontSmall());
            FontMetrics dfm = g2.getFontMetrics();
            // S-1 token 化：描述字 textRegular（light=#606266 与旧硬编码一致；dark 随主题）
            Color descColor = theme().getTextRegular();
            AstAlert.this.assertContrast(descColor, bgTint(type), "AstAlert 描述字 on 类型 tint 底");
            g2.setColor(new Color(descColor.getRed(), descColor.getGreen(), descColor.getBlue(), a));
            String[] lines = wrapLines(dfm, desc, availW, 2);
            int y = PAD + TITLE_LINE_H + TITLE_DESC_GAP;
            for (String ln : lines) {
                g2.drawString(ln, LEFT_PAD, y + dfm.getAscent());
                y += DESC_LINE_H;
            }
        }
        g2.dispose();
    }

    /**
     * 按宽度自动折行（CJK 友好），返回最多 {@code maxLines} 行的字符串数组。
     * <p>超出时末行以省略号截断。支持换行符 {@code \n} 强制分行。</p>
     *
     * @param fm       字体度量信息
     * @param text     待折行文本
     * @param maxW     最大行宽（像素）
     * @param maxLines 最大行数
     * @return 折行后的字符串数组，长度不超过 {@code maxLines}
     */
    private static String[] wrapLines(FontMetrics fm, String text, int maxW, int maxLines) {
        if (text == null || text.isEmpty()) return new String[]{""};
        java.util.List<String> raw = new java.util.ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n') { raw.add(cur.toString()); cur.setLength(0); continue; }
            String t = cur.toString() + ch;
            if (fm.stringWidth(t) > maxW && cur.length() > 0) { raw.add(cur.toString()); cur = new StringBuilder(String.valueOf(ch)); }
            else cur.append(ch);
        }
        if (cur.length() > 0) raw.add(cur.toString());
        if (raw.size() <= maxLines) return raw.toArray(new String[0]);
        String[] out = new String[maxLines];
        for (int i = 0; i < maxLines - 1; i++) out[i] = raw.get(i);
        StringBuilder sb = new StringBuilder(raw.get(maxLines - 1));
        for (int i = maxLines; i < raw.size(); i++) sb.append(raw.get(i));
        out[maxLines - 1] = truncate(fm, sb.toString(), maxW);
        return out;
    }

    /**
     * 截断字符串，超出宽度时以省略号（…）结尾。
     *
     * @param fm   字体度量信息
     * @param s    原始字符串
     * @param maxW 最大宽度（像素）
     * @return 截断后的字符串，带省略号
     */
    private static String truncate(FontMetrics fm, String s, int maxW) {
        if (s == null) return "";
        if (fm.stringWidth(s) <= maxW) return s;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        while (s.length() > 0 && fm.stringWidth(s) + ellW > maxW) s = s.substring(0, s.length() - 1);
        return s + ell;
    }

    /** 两颜色 RGB 欧氏距离平方（自检判定像素属于图标墨还是盒体底色用）。 */
    private static double dist2(Color a, Color b) {
        int dr = a.getRed() - b.getRed(), dg = a.getGreen() - b.getGreen(), db = a.getBlue() - b.getBlue();
        return (double) dr * dr + (double) dg * dg + (double) db * db;
    }

    /**
     * 自检方法：验证组件子组件、关闭回调、长描述截断和绘制效果。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量供 switch-case，漂移在此拦截）
        assert Type.values().length == 4 && Type.SUCCESS.ordinal() == SUCCESS
                && Type.WARNING.ordinal() == WARNING && Type.INFO.ordinal() == INFO
                && Type.ERROR.ordinal() == ERROR : "Type 枚举序数须与旧 int 常量一致";
        // S-10 时长 token：入场 = slow 档、退场 = base 档
        assert anim.get("in").getBaseDurationMs() == theme().getAnimSlow()
                : "Alert in 时长应为 slow 档, got " + anim.get("in").getBaseDurationMs();
        assert anim.get("out").getBaseDurationMs() == theme().getAnimBase()
                : "Alert out 时长应为 base 档, got " + anim.get("out").getBaseDurationMs();
        // S-9 字号映射：Alert 标题字体 = small 档 14 + BOLD（与绘制共用 alertTitleFont 公式）
        assert alertTitleFont().getSize2D() == 14f && alertTitleFont().isBold()
                : "Alert 标题字体应为 small 14 BOLD, got " + alertTitleFont().getSize2D();
        AstAlert a = new AstAlert(AstAlert.INFO, "标题", "描述文字", true);
        assert a.getComponentCount() == 1 && a.getComponent(0) instanceof AstCloseButton
                : "closable alert has AstCloseButton child, count=" + a.getComponentCount();
        AstAlert b = new AstAlert(AstAlert.INFO, "标题", null, false);
        assert b.getComponentCount() == 0 : "non-closable alert has no child";

        // ===== 回缩动画 preferredSize 通路回归（原为死代码：getter 覆写忽略显式值）=====
        // 1) getter 语义：未显式设置 → 自动计算；显式设置 → 优先；清除 → 恢复自动
        AstAlert ps = new AstAlert(AstAlert.Type.INFO, "标题", null, false);
        assert !ps.isPreferredSizeSet() : "构造后不应预置显式 preferredSize（会屏蔽自动计算）";
        assert ps.getPreferredSize().height == 36 : "精简模式自动高 36, got " + ps.getPreferredSize().height;
        ps.setPreferredSize(new Dimension(300, 20));
        assert ps.getPreferredSize().width == 300 && ps.getPreferredSize().height == 20
                : "显式 setPreferredSize 应被 getter 尊重, got " + ps.getPreferredSize();
        ps.setPreferredSize(null);
        assert !ps.isPreferredSizeSet() && ps.getPreferredSize().height == 36
                : "清除显式值后应恢复自动计算, got " + ps.getPreferredSize();

        // 2) 动画中段：out 进度 0.5 时 paint 写入收缩中的显式 preferredSize（布局管理器可见）
        final AstAlert mid = new AstAlert(AstAlert.Type.INFO, "标题", "描述文字", true);
        final int midFullH = mid.getPreferredSize().height;
        assert midFullH > 36 : "完整模式自动高应 > 36, got " + midFullH;
        final Throwable[] errMid = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    mid.close(null);                    // 记录 origW/origH（自动计算值）
                    mid.anim.setProgress("out", 0.5f);   // 硬重置采样到动画中段（停掉计时，无 tick 时序依赖）
                    mid.setSize(360, midFullH);
                    java.awt.image.BufferedImage mimg = new java.awt.image.BufferedImage(
                            360, midFullH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D mg = mimg.createGraphics();
                    try { mid.paint(mg); } finally { mg.dispose(); }
                    assert mid.isPreferredSizeSet() : "回缩中 paint 应写入显式 preferredSize";
                    Dimension mp = mid.getPreferredSize();
                    assert mp.width == 360 && mp.height >= 1 && mp.height < midFullH
                            : "回缩中高度应收缩, got " + mp.height + " full=" + midFullH;
                } catch (Throwable t) { errMid[0] = t; }
            }});
        } catch (Throwable t) { errMid[0] = t; }
        if (errMid[0] != null) throw new RuntimeException(errMid[0]);

        // 3) 完成回调恢复：禁用动画使 go() 同步落终值并触发 onComplete（Animator 语义），
        //    验证 close 结束时 setPreferredSize(null) 恢复自动计算
        final Throwable[] errFin = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    boolean prevEnabled = Animator.isAnimationsEnabled();
                    Animator.setAnimationsEnabled(false);
                    try {
                        final boolean[] finDone = {false};
                        AstAlert fin = new AstAlert(AstAlert.Type.INFO, "标题", null, true);
                        fin.setPreferredSize(new Dimension(360, 24)); // 模拟动画中写入的收缩值
                        fin.close(() -> finDone[0] = true);
                        assert finDone[0] : "禁用动画时 close 完成回调应同步触发";
                        assert !fin.isPreferredSizeSet() : "完成回调应 setPreferredSize(null) 恢复自动计算";
                        assert fin.getPreferredSize().height == 36 : "恢复后应回到自动计算高度, got "
                                + fin.getPreferredSize().height;
                    } finally { Animator.setAnimationsEnabled(prevEnabled); }
                } catch (Throwable t) { errFin[0] = t; }
            }});
        } catch (Throwable t) { errFin[0] = t; }
        if (errFin[0] != null) throw new RuntimeException(errFin[0]);
        // close() 动画完成后回调触发（Animator 走 EDT）
        final Throwable[] err = {null};
        final boolean[] closed = {false};
        try {
            SwingUtilities.invokeAndWait(() -> {
                a.setSize(360, 56);
                a.close(() -> closed[0] = true);
            });
            AwaitUtil.edtAwait(() -> closed[0], 3000, "alert onClosed fired after close animation");
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert closed[0] : "onClosed callback should fire after close animation";
        assert !a.isPreferredSizeSet() : "close 完成后不应残留显式 preferredSize";
        assert a.getPreferredSize().height == a.origH : "完成后应恢复自动计算高度, got "
                + a.getPreferredSize().height + " origH=" + a.origH;

        // ===== W14-T5 addCloseListener（强引用多播）：× 独立通知通路 + 既有 onClosed
        //      不被 × 覆盖清（普查陷阱⑧修复实证）。①禁动画同步钉：多播、remove、程序口
        //      独立、IAE；②真动画钉：程序 close(onClosed) 动画进行中点 × → onClosed 照常触发
        //      （修复后 × 为 no-op；变异回 close(() -> {}) 时本钉与①同轮双钉红——①失败不阻断②）。=====
        final boolean[] progDone2 = {false};
        final Throwable[] clErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                // ① × 通知钉（禁动画：closeInternal 同步落终值，无时序依赖；失败记入 clErr，不阻断 ②）
                boolean prevClAnim = Animator.isAnimationsEnabled();
                Animator.setAnimationsEnabled(false);
                try {
                    try {
                        AstAlert xa = new AstAlert(AstAlert.Type.INFO, "标题", null, true);
                        final int[] fired1 = {0}, fired2 = {0};
                        xa.addCloseListener(new Runnable() { public void run() { fired1[0]++; }});
                        xa.addCloseListener(new Runnable() { public void run() { fired2[0]++; }});
                        xa.setSize(360, 56);
                        ((AstCloseButton) xa.getComponent(0)).doClick();   // × 用户路径
                        assert fired1[0] == 1 && fired2[0] == 1
                                : "× 应通知全部 closeListener（多播）, got " + fired1[0] + "/" + fired2[0];
                        // removeCloseListener：摘除后不再通知
                        AstAlert xr = new AstAlert(AstAlert.Type.INFO, "标题", null, true);
                        final int[] firedR = {0};
                        Runnable rl = new Runnable() { public void run() { firedR[0]++; }};
                        xr.addCloseListener(rl);
                        xr.removeCloseListener(rl);
                        ((AstCloseButton) xr.getComponent(0)).doClick();
                        assert firedR[0] == 0 : "removeCloseListener 后不应再通知, got " + firedR[0];
                        // 程序 close(Runnable) 不发 closeListener 通知（两通路独立；onClosed 走参数）
                        AstAlert xp = new AstAlert(AstAlert.Type.INFO, "标题", null, true);
                        final int[] firedP = {0};
                        final boolean[] progDone1 = {false};
                        xp.addCloseListener(new Runnable() { public void run() { firedP[0]++; }});
                        xp.close(new Runnable() { public void run() { progDone1[0] = true; }});
                        assert progDone1[0] : "程序 close 完成回调应触发（同步，动画禁用）";
                        assert firedP[0] == 0 : "程序 close 不得发 × 通知（通路独立）, got " + firedP[0];
                        // null → IAE（addTabCloseListener 同款先例）
                        boolean cthrew = false;
                        try { xp.addCloseListener(null); } catch (IllegalArgumentException iae) { cthrew = true; }
                        assert cthrew : "addCloseListener(null) 应抛 IAE";
                    } catch (Throwable t) { clErr[0] = t; }
                } finally { Animator.setAnimationsEnabled(prevClAnim); }
                // ② 陷阱⑧修复实证：程序 close(onClosed) 动画进行中点 × → onClosed 不被覆盖清
                try {
                    AstAlert yb = new AstAlert(AstAlert.Type.INFO, "标题", null, true);
                    yb.setSize(360, 56);
                    yb.close(new Runnable() { public void run() { progDone2[0] = true; }});   // 退场动画启动（base 档 220ms 量级）
                    ((AstCloseButton) yb.getComponent(0)).doClick();   // 动画中 ×：修复后 no-op（closing 守卫），不清 onClosed
                } catch (Throwable t) { if (clErr[0] == null) clErr[0] = t; }
            }});
            String trap8 = null;
            try {
                AwaitUtil.edtAwait(() -> progDone2[0], 3000, "陷阱⑧: 程序 onClosed 应照常触发");
            } catch (Throwable t) {
                trap8 = "onClosed 被 × 覆盖清（回归钉红）: " + t;
            }
            java.util.List<String> clFails = new java.util.ArrayList<String>();
            if (clErr[0] != null) clFails.add(String.valueOf(clErr[0]));
            if (trap8 != null) clFails.add(trap8);
            assert clFails.isEmpty() : "W14-T5 Alert × 通路钉失败: " + clFails;
        } catch (Throwable t) { clErr[0] = t; }
        if (clErr[0] != null) throw new RuntimeException(clErr[0]);

        // 长描述 wrap + 截断：固定高度=2 行，绘制不抛异常且盒体不透明
        final AstAlert longA = new AstAlert(AstAlert.INFO, "标题",
                "这是一段非常长的描述文字，用于测试自动换行与省略号截断功能是否正常生效，内容应当被限制在最多两行并以省略号结尾。", true);
        // S2 公式化：长描述 2 行固定高度 = PAD + 标题行 + 标题↔描述 gap + 2×描述行 + PAD（探针随常量走）
        assert longA.getPreferredSize().height >= PAD + TITLE_LINE_H + TITLE_DESC_GAP + 2 * DESC_LINE_H + PAD
                : "长描述应为 2 行固定高度, 实际=" + longA.getPreferredSize().height;
        final Throwable[] err2 = {null};
        try {
            AwaitUtil.edtAwait(() -> longA.anim.getProgress("in") > 0.99f, 3000, "long alert entrance animation done");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                longA.setSize(longA.getPreferredSize());
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(longA.getWidth(), longA.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { longA.paint(gg); } finally { gg.dispose(); }
                int aa = (img.getRGB(20, longA.getHeight() / 2) >>> 24) & 0xFF;
                assert aa > 120 : "long desc alert box painted, alpha=" + aa;
                // 类型图标（AstIcon.Type.INFO 矢量绘制）应出现在左侧图标位（完整模式 y 起 PAD，S2 探针公式化跟随）：
                // 图标中心像素应为主题 info 色系（非盒体浅底 tint），且图标区非底色像素足够多
                java.awt.Color infoInk = AstAlert.this.theme().getInfo();
                java.awt.Color bgTint = AstAlert.this.bgTint(AstAlert.INFO);
                int iconHits = 0;
                for (int x = 16; x < 32; x++)
                    for (int y = PAD + 2; y < PAD + 18; y++) {
                        java.awt.Color p = new java.awt.Color(img.getRGB(x, y), true);
                        if (dist2(p, infoInk) < dist2(p, bgTint)) iconHits++;
                    }
                assert iconHits > 30 : "INFO 图标应为类型色圆底（AstIcon 绘制），iconHits=" + iconHits;
            }});
        } catch (Throwable t) { err2[0] = t; }
        if (err2[0] != null) throw new RuntimeException(err2[0]);

        // ===== 缺陷7 回归：传标题的 AstAlert 标题墨迹必须可见且位于图标右侧预期区 =====
        // 根因：60f429a 移除左侧竖条时连带删除 setColor，标题 drawString 沿用画底的
        // bgTint 浅色 → 浅底浅字（几乎不可见）。修复后标题显式 textPrimary。
        // 判定口径：像素离 textPrimary 比离 bgTint 更近 → 记为标题墨迹（同 iconHits 模式）。
        final Throwable[] errTitle = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Color tInk = AstAlert.this.theme().getTextPrimary();
                    Color iTint = AstAlert.this.bgTint(AstAlert.INFO);
                    // 1) 精简模式（仅标题）：标题墨迹存在 + 首墨起点在图标右侧
                    AstAlert sa = new AstAlert(AstAlert.INFO, "提示标题", null, false);
                    sa.anim.setProgress("in", 1f); // 消除入场 alpha 影响
                    Dimension sp = sa.getPreferredSize();
                    sa.setSize(sp);
                    java.awt.image.BufferedImage simg = new java.awt.image.BufferedImage(
                            sp.width, sp.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D sg = simg.createGraphics();
                    try { sa.paint(sg); } finally { sg.dispose(); }
                    int titleHits = 0, firstInkX = -1;
                    for (int x = LEFT_PAD; x < sp.width; x++)
                        for (int y = 0; y < sp.height; y++) {
                            Color p = new Color(simg.getRGB(x, y), true);
                            if (dist2(p, tInk) < dist2(p, iTint)) {
                                titleHits++;
                                if (firstInkX < 0) firstInkX = x;
                            }
                        }
                    assert titleHits > 30
                            : "缺陷7: 精简模式标题墨迹应存在于图标右侧区, titleHits=" + titleHits;
                    assert firstInkX >= LEFT_PAD && firstInkX <= LEFT_PAD + 120
                            : "缺陷7: 标题应起于图标右侧 LEFT_PAD 附近, firstInkX=" + firstInkX;
                    // 图标区（x∈[16,36)）应有类型色墨迹（左图标、右标题的版式次序）
                    Color iInk = AstAlert.this.typeColor(AstAlert.INFO);
                    int sIconHits = 0;
                    for (int x = 16; x < 36; x++)
                        for (int y = 0; y < sp.height; y++) {
                            Color p = new Color(simg.getRGB(x, y), true);
                            if (dist2(p, iInk) < dist2(p, iTint)) sIconHits++;
                        }
                    assert sIconHits > 30
                            : "缺陷7: 图标区应为类型色墨迹（标题在图标右侧的次序）, sIconHits=" + sIconHits;
                    // 2) 完整模式：标题行带 [PAD, PAD+TITLE_LINE_H) 应有墨迹（描述行在其下方，不越带）
                    AstAlert fa = new AstAlert(AstAlert.INFO, "完整模式标题", "描述行", false);
                    fa.anim.setProgress("in", 1f);
                    Dimension fp = fa.getPreferredSize();
                    fa.setSize(fp);
                    java.awt.image.BufferedImage fimg = new java.awt.image.BufferedImage(
                            fp.width, fp.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D fg = fimg.createGraphics();
                    try { fa.paint(fg); } finally { fg.dispose(); }
                    int fullTitleHits = 0;
                    for (int x = LEFT_PAD; x < fp.width; x++)
                        for (int y = PAD; y < PAD + TITLE_LINE_H; y++) {
                            Color p = new Color(fimg.getRGB(x, y), true);
                            if (dist2(p, tInk) < dist2(p, iTint)) fullTitleHits++;
                        }
                    assert fullTitleHits > 30
                            : "缺陷7: 完整模式标题行带应有标题墨迹, fullTitleHits=" + fullTitleHits;
                } catch (Throwable t) { errTitle[0] = t; }
            }});
        } catch (Throwable t) { errTitle[0] = t; }
        if (errTitle[0] != null) throw new RuntimeException(errTitle[0]);

        // ===== S-1 回归：四类型 tint 底 token 派生 =====
        // 1) light 零变化证据：element-light 下派生值必须与旧硬编码逐位一致
        String savedAlertTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            Color[] legacy = {new Color(0xF0F9EB), new Color(0xFDF6EC), new Color(0xF4F4F5), new Color(0xFEF0F0)};
            for (int t = 0; t < 4; t++) {
                Color d = bgTint(t);
                assert d.getRGB() == legacy[t].getRGB()
                        : "light tint 必须与旧硬编码逐位一致 type=" + t + " got=" + d + " legacy=" + legacy[t];
            }
            // 2) 全主题对比度矩阵：标题 textPrimary / 描述字 textRegular on 类型 tint ≥ 4.5:1
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (int t = 0; t < 4; t++) {
                    assertContrast(theme().getTextPrimary(), bgTint(t),
                            tn + " AstAlert 标题 on tint type=" + t); // 缺陷7：标题色入矩阵
                    assertContrast(theme().getTextRegular(), bgTint(t),
                            tn + " AstAlert 描述字 on tint type=" + t);
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedAlertTheme);
        }
        assert savedAlertTheme.equals(theme().getName()) : "Alert 对比度矩阵后主题现场应恢复";
        // 3) dark 离屏渲染：盒底像素 == 派生 tint（不再是浅色硬编码）
        final Throwable[] err3 = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDark = AstAlert.this.theme().getName();
                    try {
                        org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                        AstAlert da = new AstAlert(AstAlert.ERROR, "错误", "深色模式描述", false);
                        da.anim.setProgress("in", 1f); // 消除入场 alpha 影响（a=255 全不透明）
                        da.setSize(da.getPreferredSize());
                        java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                                da.getWidth(), da.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dgg = dimg.createGraphics();
                        try { da.paint(dgg); } finally { dgg.dispose(); }
                        Color expect = da.bgTint(AstAlert.ERROR); // 在 dark 主题下取派生值
                        // 采样点避开左侧竖条(x<4)、图标位(16..32)与文字（右侧留白区）
                        int sx = da.getWidth() - 8, sy = da.getHeight() / 2;
                        Color got = new Color(dimg.getRGB(sx, sy));
                        int dd = Math.abs(got.getRed() - expect.getRed())
                                + Math.abs(got.getGreen() - expect.getGreen())
                                + Math.abs(got.getBlue() - expect.getBlue());
                        assert dd <= 6 : "dark 盒底应为派生 tint, got=" + got + " expect=" + expect;
                        // dark 下 tint 不应为浅色（旧硬编码 #FEF0F0 亮度极高）
                        assert ElementTheme.luminance(got) < 0.35f
                                : "dark tint 应为深色面, luminance=" + ElementTheme.luminance(got);
                        // S-6 圆角：角点 (0,0) 落在圆角轮廓外（无像素着色），顶边中点在轮廓内
                        int cornerA = (dimg.getRGB(0, 0) >>> 24) & 0xFF;
                        assert cornerA < 8 : "告警条四角应为圆角（角点无像素）, alpha=" + cornerA;
                        int topMidA = (dimg.getRGB(da.getWidth() / 2, 0) >>> 24) & 0xFF;
                        assert topMidA > 200 : "顶边中点应在圆角轮廓内, alpha=" + topMidA;
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDark);
                    }
                } catch (Throwable t) { err3[0] = t; }
            }});
        } catch (Throwable t) { err3[0] = t; }
        if (err3[0] != null) throw new RuntimeException(err3[0]);

        System.out.println("AstAlert self-check OK");
    }

    /**
     * 自检入口：对 INFO 样例执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstAlert(INFO, "title", "desc", true).selfCheck();
    }
}
