package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.PopupPositioner;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Tooltip 提示。通过 attach 静态方法为 JComponent 绑定文本和方向/主题。
 * 共享全局单例 AnimatedPopup（避免每次 hover 创建新 HeavyWeight Window）。
 * 用法：
 *   AstTooltip.attach(btn, "点此保存");
 *   AstTooltip.attach(btn, "编辑内容", AnimatedPopup.Direction.RIGHT, AstTooltip.Effect.LIGHT);
 *   AstTooltip.detach(btn);
 *
 * <p><b>manual 模式（W14-T6）</b>：{@link #show(JComponent, String)} / {@link #hide()} /
 * {@link #isShowing()}——程序化按需弹（不挂监听、不停驻延迟），与悬停驱动<b>互斥</b>：
 * manual 显示期间悬停不抢弹层，hide 后悬停驱动恢复（契约见 show javadoc）。</p>
 *
 * <p><b>动态文案（P2 增强，2026-09-27）</b>：悬停时才知晓文案的自绘组件（如
 * AstDescriptions 截断条目 tooltip——截断与否依赖当前宽度，只在悬停时计算）用
 * {@link #attachDynamic} 挂载 Provider：{@code AstTooltip.attachDynamic(target,
 * point -> point.x < 40 ? "左半区提示" : null)}。悬停停驻 主题延迟 token（默认 300ms，{@link #setShowDelay} 可覆盖）后
 * 按当前悬停点解析文案；null = 该点无提示内容（不弹，如未截断条目）；组件内移动即
 * 收起并按新悬停点重新停驻计时（ToolTipManager「移动即隐藏、停驻重显示」同语义），
 * 条目/尺寸变更天然免失效。动态文案气泡宽按文本放开（不受 320 默认上限钳制省略——
 * Provider 返回非 null 即「须完整显示」的内容显示硬规则语义）。
 */
public class AstTooltip {

    /**
     * Tooltip 显示主题效果枚举。
     * <ul>
     *   <li>DARK — 深色背景（#303133）+ 白色文字，适用于大多数场景</li>
     *   <li>LIGHT — 白色背景 + 主题主色文字 + 边框，适用于浅色容器内的 Tooltip</li>
     * </ul>
     */
    public enum Effect { DARK, LIGHT }

    private static final HashMap<JComponent, Attached> attached = new HashMap<JComponent, Attached>();
    private static final IdentityHashMap<JComponent, MouseAdapter> mouseAdapters = new IdentityHashMap<JComponent, MouseAdapter>();
    private static final IdentityHashMap<JComponent, Timer> pendingTimers = new IdentityHashMap<JComponent, Timer>();
    /**
     * 动态 Provider（{@link #attachDynamic}）：悬停点 → 文案，返回 null = 该点无提示内容
     * （不弹）。dynamicProviders 值为弱引用：文本 Provider 本身可随宿主回收（宿主组件条目
     * 仍由 attached 强持有，与既有 attach 生命周期口径一致——长生命周期控件应显式 detach）——构造器即挂载的
     * 组件无法像显式 attach 的长生命周期控件那样依赖调用方 detach（JComponent 不覆写
     * equals/hashCode，键等价即引用等价）。
     */
    private static final WeakHashMap<JComponent, Function<Point, String>> dynamicProviders =
            new WeakHashMap<JComponent, Function<Point, String>>();
    /**
     * 动态锚点（{@link #attachDynamic(JComponent, Function, AnimatedPopup.Direction, Effect, Function)}
     * 五参重载）：悬停点 → 锚定矩形（组件坐标；null = 该点无锚，回落整组件 bounds 定位）。
     * 弱键理由同 {@link #dynamicProviders}。
     */
    private static final WeakHashMap<JComponent, Function<Point, Rectangle>> dynamicAnchors =
            new WeakHashMap<JComponent, Function<Point, Rectangle>>();
    /** 各动态目标最近悬停点（组件坐标；弱键理由同 {@link #dynamicProviders}）。 */
    private static final WeakHashMap<JComponent, Point> lastMouse = new WeakHashMap<JComponent, Point>();
    /**
     * 气泡内边距：上下 8px / 左右 16px。
     * 间距 S3/R1：左右 12→16 = getSpaceMd() 尺码档；上下 6→8 = getSpaceSm() 尺码档
     * （文字↔边框慷慨化；静态常量直取）。文本不得贴气泡边（bug 回归：显示框与文本高度一样）。
     */
    private static final int PAD_X = 16, PAD_Y = 8;
    /**
     * 气泡首选宽上限默认档（px）：静态 {@link #attach} 文案恒 320（既有口径零变化，
     * 超宽气泡内省略号——静态文案本就来自调用方，可自行精简）。
     */
    private static final int DEFAULT_MAX_W = 320;
    /**
     * 当前气泡首选宽上限：静态展示恒 {@link #DEFAULT_MAX_W}；动态 Provider 文案在
     * {@link #showPopupFor} 显示时按「文本宽 + 2×PAD_X」放开（Provider 返回非 null 即
     * 「须完整显示」的内容显示硬规则语义，气泡内不再人工省略）。隐藏/解绑/静态展示复位。
     */
    private static int maxBalloonWidth = DEFAULT_MAX_W;
    private static final AnimatedPopup sharedPopup;
    private static final AstAbstractComponent balloon;
    private static String currentText;
    private static Effect currentEffect;
    private static JComponent currentInvoker;
    /**
     * manual 模式占用标志（{@link #show(JComponent, String)}..{@link #hide()}）：占用期间
     * 悬停驱动（{@link #scheduleShow}/{@link #showPopupFor}）一律守卫返回——manual 与悬停
     * <b>互斥</b>（共享弹层单例不被悬停抢占；manual hide 后悬停驱动自动恢复）。
     * 契约javadoc 写死于 {@link #show(JComponent, String)}。
     */
    private static boolean manualShowing;

    static {
        sharedPopup = new AnimatedPopup();
        balloon = new AstAbstractComponent() {
            @Override protected void selfCheck() {}
            @Override public boolean isOptimizedDrawingEnabled() { return false; }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = createGraphics(g);
                Effect eff = currentEffect;
                Color bg; Color fg; Color borderC;
                if (eff == Effect.DARK) {
                    // 深色 tooltip 走主题 token（明暗同取深底——AntD dark tooltip 惯例；
                    // light=#303133 历史字面值逐位不变），对比度钉见 selfCheck
                    bg = theme().getTooltipDarkBg();
                    fg = theme().getTooltipDarkFg();
                    borderC = null;
                } else {
                    // plain 气泡底 = 主题 overlaySurface（浮层表面：light 0xFFFFFF=浅色 fillBlank
                    // 零视觉变化；dark 0x262727 提亮一级，不再白底浅字且与窗口底分层）
                    bg = theme().getOverlaySurface();
                    fg = theme().getTextPrimary();
                    borderC = theme().getBorderBase();
                }
                assertContrast(fg, bg, "AstTooltip balloon text");
                // S-6 圆角语义统一：浮层档 arc=直径语义 radiusBase*2（半径 4px，与 Dialog/Popover 一致）
                int r = theme().getRadiusBase() * 2;
                RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
                g2.setColor(bg); g2.fill(rect);
                if (borderC != null) {
                    g2.setColor(borderC);
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(rect);
                }
                // Centered single-line text at x=PAD_X, y=height/2 baseline
                g2.setColor(fg);
                g2.setFont(theme().getFontSmall()); // S-9：tooltip 为辅助信息 → small 档 14
                FontMetrics fm = g2.getFontMetrics();
                int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                String t = currentText == null ? "" : currentText;
                if (fm.stringWidth(t) > getWidth() - 2 * PAD_X) {
                    // ellipsize
                    String ellipsis = "\u2026";
                    int ellW = fm.stringWidth(ellipsis);
                    while (t.length() > 0 && fm.stringWidth(t) + ellW > getWidth() - 2 * PAD_X) {
                        t = t.substring(0, t.length() - 1);
                    }
                    t = t + ellipsis;
                }
                g2.drawString(t, PAD_X, baseY);
                g2.dispose();
            }
            @Override public Dimension getPreferredSize() {
                Font f = theme().getFontSmall(); // S-9：与绘制同字体度量
                FontMetrics fm = getFontMetrics(f);
                int w = 2 * PAD_X + fm.stringWidth(currentText == null ? "" : currentText);
                int h = fm.getHeight() + 2 * PAD_Y;
                // 上限 = maxBalloonWidth（默认 320；动态文案显示时按文本宽放开——内容显示硬规则）
                w = Math.min(maxBalloonWidth, Math.max(48, w));
                return new Dimension(w, h);
            }
            @Override public Dimension getMinimumSize() { return getPreferredSize(); }
        };
        sharedPopup.getContent().setLayout(new BorderLayout());
        sharedPopup.getContent().add(balloon, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(sharedPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    /** 私有构造：工具类，禁止实例化。 */
    private AstTooltip() {}

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 使用默认方向（下方）和深色主题。
     *
     * @param target 要绑定 Tooltip 的组件，不能为 null
     * @param text   Tooltip 显示的文本内容，不能为 null
     * @throws IllegalArgumentException 如果 target 或 text 为 null
     */
    public static void attach(JComponent target, String text) {
        attach(target, text, AnimatedPopup.Direction.BELOW, Effect.DARK);
    }

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 使用指定方向和默认深色主题。
     *
     * @param target 要绑定 Tooltip 的组件，不能为 null
     * @param text   Tooltip 显示的文本内容，不能为 null
     * @param dir    Tooltip 弹出的方向，不能为 null
     * @throws IllegalArgumentException 如果 target、text 或 dir 为 null
     */
    public static void attach(JComponent target, String text, AnimatedPopup.Direction dir) {
        attach(target, text, dir, Effect.DARK);
    }

    /**
     * 为指定的 JComponent 绑定 Tooltip 提示。
     * 鼠标悬停时通过 300ms 延迟后显示弹出层（评审批 D 200→300），使用共享全局单例 AnimatedPopup 避免频繁创建 HeavyWeight Window。
     * 如果目标组件已绑定过 Tooltip，会先自动 detach 再重新绑定。
     *
     * @param target   要绑定 Tooltip 的组件，不能为 null
     * @param text     Tooltip 显示的文本内容，不能为 null
     * @param dir      Tooltip 弹出的方向，不能为 null
     * @param effect   Tooltip 的主题效果（DARK 深色 / LIGHT 浅色），不能为 null
     * @throws IllegalArgumentException 如果任意参数为 null
     */
    public static void attach(JComponent target, String text, AnimatedPopup.Direction dir, Effect effect) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        if (text == null) throw new IllegalArgumentException("tooltip text must not be null");
        if (dir == null) throw new IllegalArgumentException("direction must not be null");
        if (effect == null) throw new IllegalArgumentException("effect must not be null");
        purgeDetached();
        // Detach any previous for this target first
        detach(target);
        attached.put(target, new Attached(text, dir, effect));
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                scheduleShow(target);
            }
            @Override public void mouseExited(MouseEvent e) {
                cancelPendingAndHide(target);
            }
            @Override public void mousePressed(MouseEvent e) {
                cancelPendingAndHide(target);
            }
        };
        target.addMouseListener(ma);
        markEverDisplayableWhenShown(target);
        mouseAdapters.put(target, ma);
        trackDescendantHover(target);
    }

    /**
     * 叶子悬停接力（2026-11-28，容器型目标）：JDK 只把 mouse enter/exit 发给光标下最深的叶子、
     * 不发给祖先（详见 {@code HoverRelay}）——目标为容器时，光标移到其内部按钮/输入框上目标只收
     * EXITED，tooltip 立即收起且不再显示。接力让子孙叶子的进入重新调度显示；离开采取「延后一拍」：
     * 叶子间移动的 EXITED 后同一次原生事件内紧随新叶子的 ENTERED，一拍内已有新进入则不收，
     * 容器内子件间移动时 tooltip 不闪。动态文案（attachDynamic）按悬停点解析，不走本接力。
     *
     * @param target 挂了静态文案的目标组件
     */
    private static void trackDescendantHover(final JComponent target) {
        if (!(target instanceof java.awt.Container)) return;
        final boolean[] inside = {false};
        // 闭包经弱引用持 target：值不得强持弱键表的键（否则 WeakHashMap 条目永不清理——
        // AstRichTooltip 的宿主回收钉会失败，评审修复）
        final java.lang.ref.WeakReference<JComponent> targetRef =
                new java.lang.ref.WeakReference<JComponent>(target);
        HoverRelay.Host relayHost = new HoverRelay.Host() {
            @Override public void descendantEntered() {
                JComponent t = targetRef.get();
                if (t == null) return;
                inside[0] = true;
                scheduleShow(t);
            }
            @Override public void descendantExited() {
                inside[0] = false;
                SwingUtilities.invokeLater(new Runnable() {
                    @Override public void run() {
                        JComponent t = targetRef.get();
                        if (!inside[0] && t != null) cancelPendingAndHide(t);
                    }
                });
            }
        };
        relayHosts.put(target, relayHost);   // detach 时按对精确摘除（多行为共存不误杀）
        HoverRelay.track((java.awt.Container) target, relayHost);
    }

    /** 叶子悬停接力回调登记表（detach 精确摘除用）。弱键：宿主被 GC 后条目自动清理
     *  （评审修复：强键 IdentityHashMap 会钉住全部 tooltip 宿主，AstRichTooltip 的
     *  WeakHashMap 回收钉即刻失败——真泄漏）。 */
    private static final WeakHashMap<JComponent, HoverRelay.Host> relayHosts =
            new WeakHashMap<JComponent, HoverRelay.Host>();

    /** 惰性清理（审核 F18）：attach 时顺带摘除<b>曾入层后已脱离</b>组件的注册表条目——
     *  attached/mouseAdapters 为强引用表，原实现只在显式 detach 时移除。
     *  批二十一复审补全：只删表项时监听器残留，组件重新入层后 scheduleShow 因 attached
     *  无记录直接 return——tooltip 静默失效；摘监听 + 停 pending 定时器再删表。
     *  2026-11-07 修正：判定从「当前不可显示」收紧为「曾入层（everDisplayable）后不可显示」
     *  ——attach 常发生在组件 add 入容器之前（demo 页构建：连续 attach 多按钮），旧判定把
     *  还没入层的按钮全部误杀（页内只有最后一个 attach 存活，tooltip 整页失效）。 */
    private static void purgeDetached() {
        java.util.Iterator<JComponent> it = mouseAdapters.keySet().iterator();
        while (it.hasNext()) {
            JComponent c = it.next();
            if (isEverDisplayable(c) && !c.isDisplayable()) {
                java.awt.event.MouseAdapter ma = mouseAdapters.get(c);
                if (ma != null) c.removeMouseListener(ma);
                Timer pt = pendingTimers.remove(c);
                if (pt != null) pt.stop();
                it.remove();
            }
        }
        it = new java.util.ArrayList<JComponent>(attached.keySet()).iterator();
        while (it.hasNext()) {
            JComponent c = it.next();
            if (isEverDisplayable(c) && !c.isDisplayable()) it.remove();
        }
    }

    /** everDisplayable 标志读取（attached 条目上的标志；无条目按当前可显示态兜底）。 */
    private static boolean isEverDisplayable(JComponent c) {
        Attached at = attached.get(c);
        return at != null ? at.everDisplayable : c.isDisplayable();
    }

    /** 曾入层标志登记（2026-11-07）：HierarchyListener 在组件首次变为可显示时置位
     *  attached 条目的 everDisplayable——purge 据此区分「构造期未入层」与「入层后脱离」。
     *  监听器随组件生命期（弱语义：置位后自摘，一次性标志无需常驻）。 */
    private static void markEverDisplayableWhenShown(final JComponent target) {
        target.addHierarchyListener(new java.awt.event.HierarchyListener() {
            @Override public void hierarchyChanged(java.awt.event.HierarchyEvent e) {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
                        && target.isDisplayable()) {
                    Attached at = attached.get(target);
                    if (at != null) at.everDisplayable = true;
                    target.removeHierarchyListener(this);   // 一次性标志：置位即摘
                }
            }
        });
        // 已入层的组件（attach 晚于 add 的场景）无回调可等——直接置位
        if (target.isDisplayable()) {
            Attached at = attached.get(target);
            if (at != null) at.everDisplayable = true;
        }
    }

    /**
     * 为指定的 JComponent 绑定<b>动态</b> Tooltip 提示（悬停时按悬停点解析文案）。
     * 使用默认方向（下方）和深色主题。
     *
     * @param target   要绑定 Tooltip 的组件，不能为 null
     * @param provider 悬停点（组件坐标）→ 文案；返回 null = 该点无提示内容（不弹），不能为 null
     * @throws IllegalArgumentException 如果 target 或 provider 为 null
     */
    public static void attachDynamic(JComponent target, Function<Point, String> provider) {
        attachDynamic(target, provider, AnimatedPopup.Direction.BELOW, Effect.DARK);
    }

    /**
     * 为指定的 JComponent 绑定<b>动态</b> Tooltip 提示（P2 增强，向后兼容新增）。
     * 与 {@link #attach} 同一共享弹层与停驻计时（生效显示延迟（{@link #getShowDelay}）），区别仅在
     * 文案来源：计时到期显示时按当前悬停点调用 provider 解析（悬停语义 = 按当下组件
     * 宽度/内容计算，条目与尺寸变更天然免失效）。
     * <ul>
     *   <li>provider 返回 null = 当前悬停点无提示内容 → 不显示（如自绘组件的未截断条目）；</li>
     *   <li>组件内 mouseMoved 即收起现有弹层并重新停驻计时（ToolTipManager「移动即隐藏、
     *       停驻重显示」同语义，文案在停驻到期时重新解析）；</li>
     *   <li>非 null 文案按文本宽放开气泡宽上限（不气泡内省略——内容显示硬规则）；</li>
     *   <li>provider 存弱键映射，宿主组件丢弃后自动回收；再次 attach/attachDynamic/detach
     *       均会先解绑旧绑定（与 attach 同口径）。</li>
     * </ul>
     *
     * @param target   要绑定 Tooltip 的组件，不能为 null
     * @param provider 悬停点（组件坐标）→ 文案；返回 null = 该点无提示内容（不弹），不能为 null
     * @param dir      Tooltip 弹出的方向，不能为 null
     * @param effect   Tooltip 的主题效果（DARK 深色 / LIGHT 浅色），不能为 null
     * @throws IllegalArgumentException 如果任意参数为 null
     */
    public static void attachDynamic(JComponent target, Function<Point, String> provider,
                                     AnimatedPopup.Direction dir, Effect effect) {
        attachDynamic(target, provider, dir, effect, null);
    }

    /**
     * 带<b>锚定矩形解析器</b>的动态 tooltip（W14-T6 提为 public——自绘网格组件的格级锚定，
     * 如 AstDescriptions 省略条目 tooltip 锚定悬停格子，而非整组件 bounds）。
     * provider/停驻计时/移动即收起等语义与
     * {@link #attachDynamic(JComponent, Function, AnimatedPopup.Direction, Effect)} 完全一致，
     * 区别仅在显示定位：停驻到期显示时按当前悬停点调用 {@code anchor} 解析锚定矩形
     * （组件坐标；返回 null = 该点无锚，回落既有整组件 bounds 定位），弹层相对<b>该矩形</b>
     * 按方向弹出——BELOW 为主、放不下翻 ABOVE 的回退链与窗口内钳制语义同
     * AnimatedPopup 方向模式（PopupPositioner + 分层窗格约束面）。
     *
     * @param target   要绑定动态 Tooltip 的组件，不能为 null
     * @param provider 悬停点（组件坐标）→ 文案；返回 null = 该点无提示内容（不弹），不能为 null
     * @param dir      Tooltip 弹出的方向，不能为 null
     * @param effect   Tooltip 的主题效果（DARK 深色 / LIGHT 浅色），不能为 null
     * @param anchor   悬停点 → 锚定矩形（null 解析器 = 不锚定，同四参行为）
     * @throws IllegalArgumentException 如果 target/provider/dir/effect 为 null
     */
    public static void attachDynamic(JComponent target, Function<Point, String> provider,
                              AnimatedPopup.Direction dir, Effect effect,
                              Function<Point, Rectangle> anchor) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        if (provider == null) throw new IllegalArgumentException("tooltip text provider must not be null");
        if (dir == null) throw new IllegalArgumentException("direction must not be null");
        if (effect == null) throw new IllegalArgumentException("effect must not be null");
        detach(target);
        // 占位绑定：attached 条目让既有 scheduleShow/showPopupFor 机制照常触发，
        // 文案在显示时刻经 provider 按悬停点解析（见 showPopupFor 动态分支）
        attached.put(target, new Attached("", dir, effect));
        dynamicProviders.put(target, provider);
        if (anchor != null) {
            dynamicAnchors.put(target, anchor);
        }
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                lastMouse.put(target, e.getPoint());
                scheduleShow(target);
            }
            @Override public void mouseMoved(MouseEvent e) {
                // 移动即重解析：记录新悬停点 → 收起现有弹层/待触发计时 → 重新停驻计时
                // （文案在计时到期时按当前悬停点与当前宽度重新计算）
                lastMouse.put(target, e.getPoint());
                cancelPendingAndHide(target);
                scheduleShow(target);
            }
            @Override public void mouseExited(MouseEvent e) {
                cancelPendingAndHide(target);
            }
            @Override public void mousePressed(MouseEvent e) {
                cancelPendingAndHide(target);
            }
        };
        target.addMouseListener(ma);
        target.addMouseMotionListener(ma);
        markEverDisplayableWhenShown(target);
        mouseAdapters.put(target, ma);
    }

    /**
     * 解除目标组件上之前绑定的 Tooltip。
     * 停止待触发的显示定时器、移除鼠标监听器、隐藏弹出的 Tooltip。
     *
     * @param target 要解绑 Tooltip 的组件，不能为 null
     * @throws IllegalArgumentException 如果 target 为 null
     */
    public static void detach(JComponent target) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        MouseAdapter ma = mouseAdapters.remove(target);
        if (ma != null) {
            target.removeMouseListener(ma);
            // attachDynamic 把同一适配器挂为 mouse+motion 双监听（remove 对未注册者无操作）
            target.removeMouseMotionListener(ma);
        }
        HoverRelay.Host rh = relayHosts.remove(target);
        if (rh != null && target instanceof java.awt.Container) {
            HoverRelay.untrack((java.awt.Container) target, rh);   // 只摘本表回调（多行为共存不误杀）
        }
        Timer t = pendingTimers.remove(target);
        if (t != null) t.stop();
        attached.remove(target);
        dynamicProviders.remove(target);
        dynamicAnchors.remove(target);
        lastMouse.remove(target);
        if (currentInvoker == target) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
            maxBalloonWidth = DEFAULT_MAX_W;
            manualShowing = false;   // manual 目标被 detach：解除互斥占用（防悬停驱动被永久封锁）
        }
    }

    // ==================== manual 模式（W14-T6）：static show/hide/isShowing ====================

    /**
     * <b>manual 模式</b>：立即为指定组件显示 Tooltip（不挂监听、不停驻延迟——程序化按需弹）。
     * 使用默认方向（下方）与深色主题，复用 {@link #attach} 同一共享全局弹层单例。
     *
     * <p><b>manual 与悬停互斥（契约）</b>：manual 显示期间，悬停驱动（attach/attachDynamic
     * 的 mouseEntered→停驻计时）一律不触发、不抢占共享弹层（已在停驻计时中的也会在到期时
     * 被守卫拦下）；悬停<b>退出路径</b>（mouseExited/mousePressed）同样让位——不提前收起
     * manual 提示、不遗留互斥悬挂态；{@link #hide()} 之后悬停驱动自动恢复。对 manual 目标
     * 本调用<b>不挂任何鼠标监听</b>，提示生命周期完全由调用方控制（show → 业务窗口 → hide）。</p>
     *
     * @param target 锚定组件（须已在窗口层级中显示；未显示静默忽略），不能为 null
     * @param text   Tooltip 显示的文本内容，不能为 null
     * @throws IllegalArgumentException 如果 target 或 text 为 null
     */
    public static void show(JComponent target, String text) {
        if (target == null) throw new IllegalArgumentException("target JComponent must not be null");
        if (text == null) throw new IllegalArgumentException("tooltip text must not be null");
        if (!target.isShowing()) return;   // 离层目标无处锚定——静默忽略（showPopupFor 同口径）
        manualShowing = true;
        currentInvoker = target;
        currentText = text;
        currentEffect = Effect.DARK;
        maxBalloonWidth = DEFAULT_MAX_W;
        balloon.setSize(balloon.getPreferredSize());
        sharedPopup.show(target, AnimatedPopup.Direction.BELOW);
    }

    /**
     * 收起共享 Tooltip 弹层（manual 或悬停来源均可）并解除 manual 占用——此后悬停驱动恢复。
     * 未显示时为 no-op。注意弹层收起带淡出动画（从层级摘除异步完成），
     * {@link #isShowing()} 在淡出完成前仍为 true。
     */
    public static void hide() {
        manualShowing = false;
        if (currentInvoker != null) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
            maxBalloonWidth = DEFAULT_MAX_W;
        }
    }

    /**
     * 共享 Tooltip 弹层当前是否已挂载显示（manual 与悬停共用同一单例，含淡出动画期间）。
     *
     * @return true 表示弹层在显示层级中
     */
    public static boolean isShowing() {
        return sharedPopup.getParent() != null;
    }

    /** 内部类：保存 Tooltip 绑定信息。 */
    private static final class Attached {
        final String text;
        final AnimatedPopup.Direction dir;
        final Effect effect;
        /** 曾入显示层级（addNotify 后至少一次 isDisplayable=true）。purgeDetached 只清理
         *  「曾入层后脱离」的条目——构造期（attach 先于 add）尚未入层不算脱离（demo 实证
         *  2026-11-07：同页连续 attach 多按钮，每次 attach 触发的 purge 把前面还没 add 的
         *  按钮全部误杀，页内只有最后一个按钮的 tooltip 存活）。HierarchyListener 置位。 */
        boolean everDisplayable;
        Attached(String t, AnimatedPopup.Direction d, Effect e) { text=t; dir=d; effect=e; }
    }

    /** 显示延迟全局覆盖（ms）；-1=未覆盖走主题 token（I4 延迟 token 化，2026-10-23）。
     *  静态 attach 架构下延迟为全局口径（共享弹层单例），不按 invoker 区分。 */
    private static int showDelayOverride = -1;

    /** 生效显示延迟：全局覆盖优先，否则主题 {@code getDelayTooltipShow()}（默认 300）。 */
    static int effectiveShowDelay() {
        return showDelayOverride >= 0 ? showDelayOverride
                : org.swelement.core.theme.ThemeManager.getCurrent().getDelayTooltipShow();
    }

    /**
     * 全局覆盖 Tooltip 显示延迟（I4：延迟可配置）。
     *
     * @param ms 延迟毫秒数（0=立即显示）
     * @throws IllegalArgumentException ms &lt; 0
     */
    public static void setShowDelay(int ms) {
        if (ms < 0) throw new IllegalArgumentException("ms must be >= 0, got " + ms);
        showDelayOverride = ms;
    }

    /** 清除覆盖，回落主题 token（getDelayTooltipShow）。 */
    public static void resetShowDelay() { showDelayOverride = -1; }

    /** 当前生效显示延迟（覆盖值或 token）。 */
    public static int getShowDelay() { return effectiveShowDelay(); }

    /** 延迟指定时间后显示 Tooltip 弹出层。 */
    private static void scheduleShow(final JComponent target) {
        if (manualShowing) return;   // W14-T6 互斥：manual 占用期间悬停驱动不抢弹层（javadoc 契约）
        cancelPendingTimer(target);
        Timer tm = new Timer(effectiveShowDelay(), null); // I4：token 化延迟（默认 300）
        tm.setRepeats(false);
        final Attached at = attached.get(target);
        if (at == null) return;
        tm.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) {
            pendingTimers.remove(target);
            showPopupFor(target, at);
        }});
        pendingTimers.put(target, tm);
        tm.start();
    }

    /** 取消待触发的显示定时器。 */
    private static void cancelPendingTimer(JComponent target) {
        Timer old = pendingTimers.remove(target);
        if (old != null) old.stop();
    }

    /** 取消待触发定时器并立即隐藏当前目标组件的弹出层。 */
    private static void cancelPendingAndHide(JComponent target) {
        cancelPendingTimer(target);
        if (manualShowing) return;   // W14-T6 互斥（评审修复轮 1 出口缝）：manual 占用期悬停退出路径
                                     // （MOUSE_EXITED/mousePressed）让位——不提前收起 manual 提示
                                     // （show() javadoc 生命周期契约），也不遗留 manualShowing 悬挂态
        if (currentInvoker == target) {
            sharedPopup.hideWithAnimation(null);
            currentInvoker = null;
            maxBalloonWidth = DEFAULT_MAX_W;
        }
    }

    /** 为目标组件和绑定信息实际显示弹出层。 */
    private static void showPopupFor(JComponent target, Attached at) {
        if (manualShowing) return;   // W14-T6 互斥：manual show 前已排队的停驻计时到期也不得抢占
        if (!target.isShowing()) return;
        // 动态分支：文案在显示时刻按当前悬停点解析（null = 该点无提示内容 → 不显示）
        Function<Point, String> provider = dynamicProviders.get(target);
        Point p = lastMouse.get(target);
        String text;
        if (provider != null) {
            text = p == null ? null : provider.apply(p);
            if (text == null) return;
            maxBalloonWidth = relaxedMaxWidth(text);
        } else {
            text = at.text;
            maxBalloonWidth = DEFAULT_MAX_W;
        }
        currentInvoker = target;
        currentText = text;
        currentEffect = at.effect;
        // 注意：不得对 sharedPopup 调 setPreferredSize(balloon 首选尺寸) ——
        // AnimatedPopup.show 把弹层首选尺寸当作含 2×阴影外扩(8px)的总 bounds 使用，
        // 显式设置会把 balloon 每边压缩 8px（实测文本高 18px 时 balloon 只剩 15px，
        // 垂直留白 -3px，文本被裁、气泡框和文字一样高）。
        // 正确做法：不设置，弹层总尺寸由布局自动累加
        // （balloon 首选尺寸 fm.height+12 × 文本宽+24 + 2×阴影外扩），
        // 气泡实际留白即 getPreferredSize 里的 6px 上下 / 12px 左右。
        balloon.setSize(balloon.getPreferredSize());
        // 动态锚点（格级锚定）：悬停点解析锚定矩形 → 相对该矩形定向弹出；
        // 无锚解析器 / 该点无锚 → 既有整组件 bounds 定位（行为不变）
        Rectangle anchorRect = null;
        Function<Point, Rectangle> anchor = dynamicAnchors.get(target);
        if (anchor != null && p != null) {
            anchorRect = anchor.apply(p);
        }
        if (anchorRect != null) {
            showAnchored(target, anchorRect, at.dir);
        } else {
            sharedPopup.show(target, at.dir);
        }
    }

    /**
     * 锚定矩形定位显示（{@link #dynamicAnchors} 路径）：锚定矩形换算到屏幕后作为
     * invokerRect 跑 {@link PopupPositioner}（BELOW 主方向、放不下翻 ABOVE/对侧的
     * 回退链），约束面与最终钳制同 {@code AnimatedPopup.show(Component, Direction)}
     * 的窗口内定位（宿主分层窗格屏幕矩形——弹层不越窗口边缘即不被裁剪）；
     * 落点换回宿主坐标后经坐标模式 {@code show(invoker, x, y)} 挂载（r.location 即
     * 弹层内容顶缘，与方向模式的换算口径一致）。
     */
    private static void showAnchored(JComponent target, Rectangle anchor, AnimatedPopup.Direction dir) {
        Window w = SwingUtilities.getWindowAncestor(target);
        if (!(w instanceof RootPaneContainer)) return;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Dimension size = sharedPopup.getPreferredSize();
        Point anchorTopLeft = new Point(anchor.x, anchor.y);
        SwingUtilities.convertPointToScreen(anchorTopLeft, target);   // 原地换算（void 返回）
        Rectangle anchorScreen = new Rectangle(anchorTopLeft, anchor.getSize());
        Rectangle host = new Rectangle(lp.getLocationOnScreen(), lp.getSize());
        if (host.width <= 0 || host.height <= 0) {
            // 分层窗格未定界的极端兜底：退回默认屏约束（AnimatedPopup 同款退路）
            host = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        }
        PopupPositioner.Result r = new PopupPositioner(size, host).calc(anchorScreen, dir);
        int x = Math.max(host.x, Math.min(r.location.x, host.x + host.width - size.width));
        int y = Math.max(host.y, Math.min(r.location.y, host.y + host.height - size.height));
        Point p = new Point(x, y);
        SwingUtilities.convertPointFromScreen(p, target);
        sharedPopup.show(target, p.x, p.y);
    }

    /**
     * 动态文案的气泡首选宽上限：≥ 文本宽 + 2×PAD_X，即 balloon.paintComponent 的
     * 省略号分支不再触发（省略判据 = 文本宽 &gt; 宽 − 2×PAD_X，与绘制同口径）——
     * 动态文案是「须完整显示」的内容（内容显示硬规则），不在气泡内二次截断；
     * 下限仍 {@link #DEFAULT_MAX_W}（短文案维持既有视觉）。字体度量取当前主题
     * small 档（与 balloon 首选尺寸/绘制同一来源）。
     */
    private static int relaxedMaxWidth(String text) {
        FontMetrics fm = balloon.getFontMetrics(
                org.swelement.core.theme.ThemeManager.getCurrent().getFontSmall());
        return Math.max(DEFAULT_MAX_W, 2 * PAD_X + fm.stringWidth(text));
    }

    /** 递归遍历容器子组件，按类名包含的片段查找匹配组件，返回第 idx 个匹配项。用于测试场景。 */
    private static Component findChildByName(Container c, String namePart, int idx) {
        if (c == null) return null;
        java.util.ArrayList<Component> out = new java.util.ArrayList<Component>();
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch.getClass().getName().contains(namePart)) out.add(ch);
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return idx < out.size() ? out.get(idx) : null;
    }

    // ==================== 自检探针（包私有，宿主组件自检复用；非公共 API） ====================

    /**
     * 自检探针：目标组件动态 Provider 按悬停点解析的文案。
     * 未挂动态 Provider（含已 detach）返回 null——宿主组件（AstDescriptions）用它断言
     * 「挂载后 provider 按悬停点返回截断条目全文 / 非截断条目返回 null」语义。
     */
    static String resolveDynamicForTest(JComponent target, Point p) {
        Function<Point, String> f = dynamicProviders.get(target);
        return f == null ? null : f.apply(p);
    }

    /** 自检探针：当前共享弹层文案（宿主组件 hover 端到端探针断言完整文案用）。 */
    static String currentTextForTest() { return currentText; }

    /**
     * 自检探针：强制同步收起共享弹层（{@code setVisible(false)} → hidePopup 同步移除，
     * 与本类 selfCheck finally 收尾同口径）——宿主组件 hover 探针收尾防悬挂 Timer 拖住 JVM。
     */
    static void hideSharedForTest() { sharedPopup.setVisible(false); }

    /** 自检方法：校验参数校验逻辑、EDT 下 Tooltip 显示/隐藏流程、DARK/LIGHT 主题渲染等。 */
    static void selfCheck() {
        boolean threw = false;
        try { AstTooltip.attach(null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null target must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null text must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), "x", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir must throw IAE"; threw = false;
        try { AstTooltip.attach(new JLabel(), "x", AnimatedPopup.Direction.ABOVE, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null effect must throw IAE";
        try { AstTooltip.detach(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw;

        // P2 增强：attachDynamic 参数校验（与 attach 同口径）
        Function<Point, String> okProvider = new Function<Point, String>() {
            /**
             * 自检探针：动态 tooltip 提供器（恒返回占位文案）。
             *
             * @param p 指针位置（未使用）
             * @return 占位文案 "dyn"
             */
            public String apply(Point p) { return "dyn"; }
        };
        threw = false;
        try { AstTooltip.attachDynamic(null, okProvider); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null target must throw IAE (dynamic)"; threw = false;
        try { AstTooltip.attachDynamic(new JLabel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null provider must throw IAE"; threw = false;
        try { AstTooltip.attachDynamic(new JLabel(), okProvider, null, Effect.DARK); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir must throw IAE (dynamic)"; threw = false;
        try { AstTooltip.attachDynamic(new JLabel(), okProvider, AnimatedPopup.Direction.ABOVE, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null effect must throw IAE (dynamic)";

        // P2 增强：detach 清理动态 Provider（再 attach 静态文案不得串入旧 provider）
        JLabel dynTarget = new JLabel();
        AstTooltip.attachDynamic(dynTarget, okProvider);
        assert "dyn".equals(AstTooltip.resolveDynamicForTest(dynTarget, new Point(1, 1)))
                : "挂载后探针应返回 provider 解析文案";
        AstTooltip.detach(dynTarget);
        assert AstTooltip.resolveDynamicForTest(dynTarget, new Point(1, 1)) == null
                : "detach 应移除动态 Provider";

        final Throwable[] err = {null};
        final JFrame[] jfHolder = {null};
        final JButton[] btnHolder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                jfHolder[0] = new JFrame("Tooltip self-check");
                jfHolder[0].setSize(800, 600);
                jfHolder[0].setVisible(true);
                JButton b = new JButton("HOVER ME");
                b.setBounds(200, 200, 120, 36);
                jfHolder[0].getContentPane().setLayout(null);
                jfHolder[0].getContentPane().add(b);
                btnHolder[0] = b;
                AstTooltip.attach(b, "Hi tooltip!", AnimatedPopup.Direction.BELOW, AstTooltip.Effect.DARK);
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 2, 2, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 评审批 D：显示延迟 200→300 —— 等待必须覆盖新延迟（原 260ms < 300ms，弹层未加即断言失败）
        AwaitUtil.edtAwait(() -> { JLayeredPane lp0 = jfHolder[0].getLayeredPane(); for (int i = 0; i < lp0.getComponentCount(); i++) { if (lp0.getComponent(i) instanceof AnimatedPopup) return true; } return false; }, 3000, "tooltip popup mounted after show delay");

        final boolean[] foundHolder = {false};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                JLayeredPane lp = jfHolder[0].getLayeredPane();
                AnimatedPopup shown = null;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    Component c = lp.getComponent(i);
                    if (c instanceof AnimatedPopup) { foundHolder[0] = true; shown = (AnimatedPopup) c; break; }
                }
                assert foundHolder[0] : "tooltip popup not added after show delay";
                // --- 回归：气泡留白不被阴影外扩吞掉（bug：显示框与文本高度一样）---
                // 弹层总尺寸 = balloon 首选尺寸 + 2×阴影外扩；balloon 按首选尺寸完整布局，
                // 内边距（上下 6 / 左右 12）原样保留。
                int shadowPad = AnimatedPopup.shadowPad();
                assert shown.getHeight() == balloon.getPreferredSize().height + 2 * shadowPad
                        : "弹层高应为 balloon 首选高 + 2×阴影外扩，实际=" + shown.getHeight()
                          + " 期望=" + (balloon.getPreferredSize().height + 2 * shadowPad);
                assert balloon.getHeight() == balloon.getPreferredSize().height
                        : "balloon 应按首选高完整布局（留白不得被压缩），实际=" + balloon.getHeight()
                          + " 首选=" + balloon.getPreferredSize().height;
                JButton b = btnHolder[0];
                b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                AstTooltip.detach(b);
                currentText = "DARK effect 对比度测试"; currentEffect = Effect.DARK;
                balloon.setSize(balloon.getPreferredSize());
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { balloon.paint(gg); } finally { gg.dispose(); }
                int darkPx = img.getRGB(10, Math.max(1, balloon.getHeight()/2));
                int darkAlpha = (darkPx >>> 24) & 0xFF;
                assert darkAlpha > 120 : "dark balloon painted; alpha="+darkAlpha;
                currentText = "LIGHT effect 对比度测试"; currentEffect = Effect.LIGHT;
                balloon.setSize(balloon.getPreferredSize());
                img = new java.awt.image.BufferedImage(Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                gg = img.createGraphics();
                try { balloon.paint(gg); } finally { gg.dispose(); }
                int lightPx = img.getRGB(10, Math.max(1, balloon.getHeight()/2));
                int lightAlpha = (lightPx >>> 24) & 0xFF;
                assert lightAlpha > 120 : "light balloon painted; alpha="+lightAlpha;

                // --- 暗色分层：plain 气泡底 overlaySurface 化后，深色主题下气泡底应为 overlaySurface ---
                // （= 0x262727 提亮一级，与窗口底 fillBlank 0x141414 分层；离屏采样验证 → finally 恢复主题）
                String savedTipTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                try {
                    for (final String dark : new String[]{"element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(dark);
                        Color dfb = org.swelement.core.theme.ThemeManager.getCurrent().getOverlaySurface();
                        currentText = "plain 气泡 dark 回归"; currentEffect = Effect.LIGHT;
                        balloon.setSize(balloon.getPreferredSize());
                        java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                                Math.max(1, balloon.getWidth()), Math.max(1, balloon.getHeight()),
                                java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dgg = dimg.createGraphics();
                        try { balloon.paint(dgg); } finally { dgg.dispose(); }
                        int dpx = dimg.getRGB(10, Math.max(1, balloon.getHeight()/2));
                        int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                                + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                                + Math.abs((dpx & 0xFF) - dfb.getBlue());
                        assert dSample <= 6 : dark + " plain 气泡底应为 overlaySurface, px=" + dpx;
                    }
                } finally {
                    if (!savedTipTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedTipTheme);
                    }
                }

                // --- 回归（像素级）：文本上下留白 ≈ PAD_Y(8px)，不得与气泡边齐平 ---
                currentText = "Ag"; currentEffect = Effect.DARK;
                Dimension bp = balloon.getPreferredSize();
                balloon.setSize(bp);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        bp.width, bp.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D bg2 = bi.createGraphics();
                try { balloon.paint(bg2); } finally { bg2.dispose(); }
                int top = -1, bot = -1;
                for (int y = 0; y < bp.height; y++) {
                    boolean textRow = false;
                    for (int x = 0; x < bp.width; x++) {
                        int p = bi.getRGB(x, y);
                        if (((p >> 16) & 0xFF) > 200 && ((p >> 8) & 0xFF) > 200 && (p & 0xFF) > 200) { textRow = true; break; }
                    }
                    if (textRow) { if (top < 0) top = y; bot = y; }
                }
                assert top >= PAD_Y - 1 && bp.height - 1 - bot >= PAD_Y - 1
                        : "气泡文本上下留白应≈8px（bug 回归：显示框与文本高度一样）：top=" + top
                          + " bottom=" + (bp.height - 1 - bot) + " h=" + bp.height;
                currentText = "Hi tooltip!";

                } finally {
                    // 收尾：强制收起共享弹层（会停掉 openAnim/closeAnim 与待触发的 185ms 隐藏定时器）。
                    // 否则这些 Swing Timer 会让 AWT 事件线程一直存活（非 daemon），自检 JVM 无法退出，
                    // 在批量自检里表现为超时挂死（rc=124）。收尾放 finally：上面任何断言失败也必须
                    // dispose，否则可见窗口同样挂住 JVM（AstCollapse 同款教训）。
                    sharedPopup.setVisible(false);
                    assert sharedPopup.getParent() == null : "shared popup must be detached after self-check";
                    if (jfHolder[0] != null) jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // DARK 效果 token 化对比度钉（审核 F19）：文字对深底 AA（light=#303133 历史字面值）
        org.swelement.core.theme.Theme curT = org.swelement.core.theme.ThemeManager.getCurrent();
        org.swelement.core.ElementTheme.assertContrast(curT.getTooltipDarkFg(), curT.getTooltipDarkBg(),
                "AstTooltip dark 效果文字", 4.5f);

        // ---- I4 延迟 token 化：token 默认 + 全局覆盖 + 负数 IAE + 复位回落 ----
        assert AstTooltip.getShowDelay() == org.swelement.core.theme.ThemeManager.getCurrent().getDelayTooltipShow()
                : "默认应走主题 token";
        boolean delayThrew = false;
        try { AstTooltip.setShowDelay(-1); } catch (IllegalArgumentException e) { delayThrew = true; }
        assert delayThrew : "负数延迟应抛 IAE";
        AstTooltip.setShowDelay(120);
        assert AstTooltip.getShowDelay() == 120 : "覆盖值应生效";
        AstTooltip.resetShowDelay();
        assert AstTooltip.getShowDelay() == org.swelement.core.theme.ThemeManager.getCurrent().getDelayTooltipShow()
                : "复位后应回落 token";

        // ---- W14-T6：manual 模式（static show/hide/isShowing）+ 与悬停驱动互斥 ----
        // 0) 参数校验 + 离层目标静默忽略（无处锚定不弹——showPopupFor 同口径）
        threw = false;
        try { AstTooltip.show(null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "show null target must throw IAE"; threw = false;
        try { AstTooltip.show(new JLabel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "show null text must throw IAE";
        AstTooltip.show(new JLabel("离层"), "不弹");
        assert !AstTooltip.isShowing() : "离层目标 show 应静默忽略";

        final Throwable[] manualErr = {null};
        final JFrame[] manualFrame = {null};
        final JButton[] manualHost = {null};
        final JButton[] hoverHost = {null};
        final JButton[] manualAttachHost = {null};   // ⑤ 出口缝钉宿主：manual 目标自身挂 attach 悬停提示
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstTooltip.setShowDelay(60);   // 悬停路径提速（收尾复位）
                    JFrame f = new JFrame("Tooltip manual SC");
                    f.setSize(800, 600);
                    f.getContentPane().setLayout(null);
                    f.setVisible(true);
                    JButton mh = new JButton("manual host");
                    mh.setBounds(80, 80, 140, 36);
                    f.getContentPane().add(mh);
                    JButton hh = new JButton("hover host");
                    hh.setBounds(320, 80, 140, 36);
                    f.getContentPane().add(hh);
                    JButton ma = new JButton("manual+attach host");
                    ma.setBounds(520, 80, 160, 36);
                    f.getContentPane().add(ma);
                    manualFrame[0] = f; manualHost[0] = mh; hoverHost[0] = hh; manualAttachHost[0] = ma;
                    AstTooltip.attach(hh, "hover tip", AnimatedPopup.Direction.BELOW, Effect.DARK);
                    AstTooltip.attach(ma, "attach tip", AnimatedPopup.Direction.BELOW, Effect.DARK);
                    // ① manual show → 提示出现 + isShowing true
                    AstTooltip.show(mh, "手动提示");
                    assert AstTooltip.isShowing() : "manual show 后 isShowing 应为 true";
                    assert sharedPopup.getParent() != null : "manual show 后共享弹层应挂载";
                    assert "手动提示".equals(currentTextForTest()) : "manual 文案应渲染进共享弹层";
                    // ② 悬停互斥（变异删守卫在此红）：manual 显示期间悬停驱动不抢弹层
                    //    —— 派发后由调用线程等悬停延迟到期再断言（EDT 内 sleep 会堵死 Timer）
                    hoverHost[0].dispatchEvent(new MouseEvent(hoverHost[0],
                            MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                } catch (Throwable t) { manualErr[0] = t; }
            }});
            // 悬停延迟窗口流逝（条件化等待——禁新增 sleep 口径）：守卫在位 = 弹层不被抢。
            // 分阶段门控（manualErr 为空才进下一阶段）：首错保留原文直抵 rethrow，不被后续
            // 等待的超时覆写（变异红证直指互斥钉）。
            final long mutexWindowEnd = System.currentTimeMillis() + 60 + 180;
            if (manualErr[0] == null) {
                AwaitUtil.edtAwait(() -> System.currentTimeMillis() >= mutexWindowEnd, 3000, "悬停延迟窗口流逝");
            }
            if (manualErr[0] == null) {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert sharedPopup.getParent() != null : "manual 弹层应保持挂载";
                        assert "手动提示".equals(currentTextForTest())
                                : "manual 期间悬停不得抢弹层（互斥守卫）, got " + currentTextForTest();
                        // ③ manual hide → 逻辑隐藏（动画摘除由调用线程等待）
                        AstTooltip.hide();
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            if (manualErr[0] == null) {
                AwaitUtil.edtAwait(() -> sharedPopup.getParent() == null, 3000, "manual hide 后弹层摘除");
            }
            if (manualErr[0] == null) {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert !AstTooltip.isShowing() : "manual hide 后 isShowing 应为 false";
                        // ④ hide 后悬停驱动恢复（互斥解除）
                        hoverHost[0].dispatchEvent(new MouseEvent(hoverHost[0],
                                MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            if (manualErr[0] == null) {
                AwaitUtil.edtAwait(() -> sharedPopup.getParent() != null
                        && "hover tip".equals(currentTextForTest()), 3000, "manual hide 后悬停驱动恢复");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert sharedPopup.getParent() != null : "manual hide 后悬停驱动应恢复（弹层重现）";
                        assert "hover tip".equals(currentTextForTest())
                                : "manual hide 后悬停文案应回归, got " + currentTextForTest();
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            // ⑤ 出口缝互斥钉（评审修复轮 1）：manual 目标自身挂 attach 悬停提示——程序 show 后
            //    MOUSE_EXITED/mousePressed 不得提前收起 manual 提示（show() javadoc「生命周期完全
            //    由调用方控制」契约；出口守卫与 scheduleShow/showPopupFor 的 enter 路径对称）
            if (manualErr[0] == null) {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JButton ma = manualAttachHost[0];
                        AstTooltip.show(ma, "手动提示2");
                        assert AstTooltip.isShowing() : "出口缝钉: manual show 应生效";
                        ma.dispatchEvent(new MouseEvent(ma,
                                MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                        ma.dispatchEvent(new MouseEvent(ma, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                2, 2, 1, false, MouseEvent.BUTTON1));
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            if (manualErr[0] == null) {
                // 出口观察窗：撤守卫变异在此窗内收起 manual 弹层（淡出 220ms 完成后可判定）
                final long exitWindowEnd = System.currentTimeMillis() + 400;
                AwaitUtil.edtAwait(() -> System.currentTimeMillis() >= exitWindowEnd, 3000, "出口缝观察窗流逝");
            }
            if (manualErr[0] == null) {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert sharedPopup.getParent() != null
                                : "出口缝: MOUSE_EXITED/mousePressed 不得收起 manual 提示";
                        assert AstTooltip.isShowing() : "出口缝: manual isShowing 应保持 true";
                        assert "手动提示2".equals(currentTextForTest())
                                : "出口缝: manual 文案不得被出口路径扰动, got " + currentTextForTest();
                        // ⑥ 调用方 hide() 照常收口（生命周期归调用方）
                        AstTooltip.hide();
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            if (manualErr[0] == null) {
                AwaitUtil.edtAwait(() -> sharedPopup.getParent() == null, 3000, "出口缝后 hide 摘除");
            }
            if (manualErr[0] == null) {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert !AstTooltip.isShowing() : "出口缝后 hide 应摘除";
                        // ⑦ 出口路径不得遗留 manual 悬挂态：hide 后该目标悬停驱动照常恢复
                        manualAttachHost[0].dispatchEvent(new MouseEvent(manualAttachHost[0],
                                MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
            if (manualErr[0] == null) {
                AwaitUtil.edtAwait(() -> sharedPopup.getParent() != null
                        && "attach tip".equals(currentTextForTest()), 3000, "出口缝后 attach 悬停恢复");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert "attach tip".equals(currentTextForTest())
                                : "出口缝后 attach 悬停应恢复, got " + currentTextForTest();
                    } catch (Throwable t) { manualErr[0] = t; }
                }});
            }
        } catch (Throwable t) { manualErr[0] = t; }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstTooltip.resetShowDelay();
                // 收尾：强制收起共享弹层 + 解绑悬停目标（防悬挂 Timer 拖住 JVM——既有口径）
                if (hoverHost[0] != null) {
                    hoverHost[0].dispatchEvent(new MouseEvent(hoverHost[0],
                            MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                    AstTooltip.detach(hoverHost[0]);
                }
                if (manualAttachHost[0] != null) {
                    manualAttachHost[0].dispatchEvent(new MouseEvent(manualAttachHost[0],
                            MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 2, 2, 0, false));
                    AstTooltip.detach(manualAttachHost[0]);
                }
                sharedPopup.setVisible(false);
                assert sharedPopup.getParent() == null : "manual 钉收尾后共享弹层应摘除";
                if (manualFrame[0] != null) manualFrame[0].dispose();
            }});
        } catch (Throwable ignore) { }
        if (manualErr[0] != null) throw new RuntimeException(manualErr[0]);

        // ---- 叶子悬停接力（2026-11-28）：容器型目标的内部子件上 tooltip 不得收起 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：目标为容器时，光标移到其内部按钮上
        // 目标只收 EXITED → cancelPendingAndHide，tooltip 立即收起且不再显示。按真实派发语义
        //（容器 EXITED + 子按钮 ENTERED）验证待弹计时保持；真正离开容器（一拍后无新进入）才收起。
        {
            final JPanel tipHost = new JPanel();
            final JButton tipInner = new JButton("inner");
            tipHost.add(tipInner);
            AstTooltip.attach(tipHost, "容器提示");
            long ht = System.currentTimeMillis();
            tipHost.dispatchEvent(new MouseEvent(tipHost, MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
            assert pendingTimers.get(tipHost) != null : "进入容器目标应调度显示";
            tipHost.dispatchEvent(new MouseEvent(tipHost, MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
            tipInner.dispatchEvent(new MouseEvent(tipInner, MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { /* 冲刷延后的收起判定 */ } }); } catch (Exception ignore) { }
            assert pendingTimers.get(tipHost) != null : "光标在容器目标的子件上应保持待弹（不得收起）";
            tipInner.dispatchEvent(new MouseEvent(tipInner, MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { /* 冲刷延后的收起判定 */ } }); } catch (Exception ignore) { }
            assert pendingTimers.get(tipHost) == null : "离开容器目标后待弹计时应取消";
            AstTooltip.detach(tipHost);
        }

        System.out.println("AstTooltip self-check OK");
    }
    /**
     * 自检入口：执行类级 {@code selfCheck}。
     */
    public static void main(String[] args) { selfCheck(); }
}
