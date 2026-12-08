package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.AstLog;
import org.swelement.core.PopupPositioner;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.geom.RoundRectangle2D;

/**
 * Popover 气泡卡片 — 点击触发器（或 hover）后弹出一个带标题的卡片浮层。
 * 与 Tooltip 的区别：Popover 容纳富内容（任意 JComponent），且默认点击触发、不随鼠标移开消失。
 *
 * 用法：
 *   AstPopover pop = new AstPopover("标题", bodyPanel, AnimatedPopup.Direction.BELOW);
 *   pop.setTriggerText("点我");
 *   frame.add(pop);
 *
 *   // 或将一个既有按钮作为触发器：
 *   AstPopover pop = AstPopover.wrap(myButton, "标题", bodyPanel, AnimatedPopup.Direction.RIGHT);
 *
 * 设计：
 *  - 触发器：默认使用 Button（PRIMARY 风格），可替换为任意 JComponent（wrap 静态方法）。
 *  - 内容卡片：白底、BORDER_BASE 边框、RADIUS 圆角，标题栏 36px（TEXT_MAIN 粗体，白底），
 *    下接 1px 分隔线，body 区域 padding 16。
 *  - 触发方式：CLICK（默认）/ HOVER。HOVER 模式参考 Tooltip 延时 200ms 显示，离开后 120ms 隐藏
 *    （hide 超时时鼠标已移入弹层则保持打开——富内容可交互；离开弹层再启动新一轮 120ms 隐藏延时）。
 *  - 关闭：再次点击触发器、点击卡片外部（AnimatedPopup 内置 AWT dismiss）、或调用 hidePopover()。
 */
public class AstPopover extends AstAbstractComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstPopover.class);

    public enum Trigger { CLICK, HOVER }

    private String title;
    private JComponent body;
    private final AnimatedPopup.Direction dir;
    private final AnimatedPopup popup;
    /** 弹层是否已懒注册到全局栈（首次 show 时）。 */
    private boolean popupRegistered;
    private Trigger trigger = Trigger.CLICK;
    private boolean open;
    private JComponent invokerComp;      // 真正的触发组件（按钮或 wrap 进来的 JComponent）
    private Timer hoverShowTimer;
    private Timer hoverHideTimer;
    /** hover 显示/隐藏延迟覆盖（-1=未覆盖走主题 token，I4 延迟 token 化 2026-10-23）。 */
    private int hoverShowDelayOverride = -1;
    private int hoverHideDelayOverride = -1;
    /**
     * open 状态变化监听（W14-T6）：payload = 打开 true / 关闭 false。所有 open 真实翻转
     * 路径（编程 show/hidePopover、CLICK/HOVER 触发、外部点击/Esc dismiss）汇入
     * {@link #fireOpenChange} 集中 fire 各恰一次。
     */
    private final java.util.List<java.util.function.Consumer<Boolean>> openChangeListeners =
            new java.util.ArrayList<java.util.function.Consumer<Boolean>>();
    /** 打开回调（每次 open 翻转为 true 触发；null 无回调）。 */
    private Runnable onShow;
    /** 关闭回调（每次 open 翻转为 false 触发，含 dismiss 路径；null 无回调）。 */
    private Runnable onHide;

    /** 生效 hover 显示延迟：覆盖优先，否则主题 {@code getDelayPopoverShow()}（默认 200）。 */
    private int effectiveShowDelay() {
        return hoverShowDelayOverride >= 0 ? hoverShowDelayOverride
                : org.swelement.core.theme.ThemeManager.getCurrent().getDelayPopoverShow();
    }

    /** 生效 hover 隐藏延迟：覆盖优先，否则主题 {@code getDelayPopoverHide()}（默认 120）。 */
    private int effectiveHideDelay() {
        return hoverHideDelayOverride >= 0 ? hoverHideDelayOverride
                : org.swelement.core.theme.ThemeManager.getCurrent().getDelayPopoverHide();
    }

    /**
     * 覆盖 hover 触发的显示延迟（I4：延迟可配置）。
     *
     * @param ms 延迟毫秒数（0=立即）
     * @throws IllegalArgumentException ms &lt; 0
     */
    public void setShowDelay(int ms) {
        if (ms < 0) throw new IllegalArgumentException("ms must be >= 0, got " + ms);
        hoverShowDelayOverride = ms;
    }

    /**
     * 覆盖 hover 触发的隐藏延迟（grace 期）。
     *
     * @param ms 延迟毫秒数（0=立即）
     * @throws IllegalArgumentException ms &lt; 0
     */
    public void setHideDelay(int ms) {
        if (ms < 0) throw new IllegalArgumentException("ms must be >= 0, got " + ms);
        hoverHideDelayOverride = ms;
    }

    /** 当前生效显示延迟（覆盖值或 token）。 */
    public int getShowDelay() { return effectiveShowDelay(); }

    /** 当前生效隐藏延迟（覆盖值或 token）。 */
    public int getHideDelay() { return effectiveHideDelay(); }

    /**
     * 构造气泡卡片（默认触发按钮文案取 {@code popover.default-trigger} 键，zh「弹出框」/ en「Popover」）。
     *
     * @param title 卡片标题
     * @param body  卡片内容组件
     * @param dir   弹出方向
     */
    public AstPopover(String title, JComponent body, AnimatedPopup.Direction dir) {
        this(title, body, dir, null);
    }

    /**
     * 构造气泡卡片：注册全局弹出层并以自建 AstButton 为触发器（hover/click 触发）。
     *
     * @param title       卡片标题（null 抛 IAE）
     * @param body        卡片内容组件（null 抛 IAE）
     * @param dir         弹出方向（null 抛 IAE）
     * @param triggerText 触发按钮文案（null 回落 {@code popover.default-trigger} 键文案）
     * @throws IllegalArgumentException title/body/dir 为 null
     */
    public AstPopover(String title, JComponent body, AnimatedPopup.Direction dir, String triggerText) {
        if (title == null) throw failConstruction("title must not be null");
        if (body == null) throw failConstruction("body must not be null");
        if (dir == null) throw failConstruction("direction must not be null");
        this.title = title;
        this.body = body;
        this.dir = dir;
        this.popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() {
            /** 外部点击 / Esc 关闭：同步 open 态并集中 fire hide（W14-T6 三口同源）。 */
            public void run() {
                if (open) { open = false; fireOpenChange(false); }
            }
        });
        installPopupHoverBridge();
        // 懒注册（限制批修复）：构造期 registerGlobal 使从未打开的实例永久滞留静态栈（强引用钉住
        // 整棵组件树不可回收）——改为首次 showPopover 时注册
        // AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        AstButton invokerBtn = new AstButton(triggerText == null ? AstMessages.get("popover.default-trigger") : triggerText, AstButton.Type.DEFAULT, false);
        this.invokerComp = invokerBtn;
        installInvoker(invokerBtn, true);
        setLayout(new BorderLayout());
        add(invokerBtn, BorderLayout.CENTER);
    }

    /**
     * 使用已有 JComponent 作为触发器。
     * <p>将自动接管传入组件的 mouse/keypress 事件以实现 hover/click 触发。</p>
     *
     * @param invoker 触发器组件
     * @param title   气泡卡片标题
     * @param body    气泡卡片内容
     * @param dir     弹出方向
     * @return 配置好的 AstPopover 实例
     * @throws IllegalArgumentException 当 invoker 为 null 时抛出
     */
    public static AstPopover wrap(JComponent invoker, String title, JComponent body, AnimatedPopup.Direction dir) {
        if (invoker == null) throw new IllegalArgumentException("invoker must not be null");
        AstPopover p = new AstPopover(title, body, dir);
        // 移除默认按钮，替换为传入的 invoker
        p.remove(p.invokerComp);
        p.invokerComp = invoker;
        p.installInvoker(invoker, false);
        p.add(invoker, BorderLayout.CENTER);
        return p;
    }

    /**
     * 安装触发器组件的事件监听器。
     * <p>根据 trigger 类型分别注册 CLICK（mousePressed/ActionListener）和 HOVER（mouseEntered/Exited + Timer）监听。</p>
     *
     * @param c         触发器组件
     * @param isButton  是否为 AstButton 类型（用于区分事件注册方式）
     */
    private void installInvoker(final JComponent c, boolean isButton) {
        // CLICK 模式
        if (isButton && c instanceof AstButton) {
            ((AstButton) c).addActionListener(new ActionListener() {
                /**
                 * AstButton 宿主 CLICK 触发：切换气泡显隐。
                 *
                 * @param e 动作事件（未使用）
                 */
                public void actionPerformed(ActionEvent e) {
                    if (trigger == Trigger.CLICK) toggle();
                }
            });
        } else {
            c.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (trigger == Trigger.CLICK) toggle();
                }
            });
        }
        // HOVER 模式（无论是否是 Button，都加 mouseEntered/Exited）
        c.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { invokerHover(true); }
            @Override public void mouseExited(MouseEvent e) { invokerHover(false); }
        });
        // 叶子悬停接力（HoverRelay，2026-11-28）：JDK 只把 enter/exit 发给光标下最深的叶子、不发给
        // 祖先——复合触发器（wrap 传入的容器）内部移到子件上时，触发器只收 EXITED、收不到后续
        // ENTERED，scheduleHoverHide 会在指针仍悬在触发器内时把气泡关掉。容器触发器补登记接力。
        if (c instanceof java.awt.Container) {
            HoverRelay.track((java.awt.Container) c, new HoverRelay.Host() {
                @Override public void descendantEntered() { invokerHover(true); }
                @Override public void descendantExited()  { invokerHover(false); }
            });
        }
    }

    /** HOVER 触发的悬停进出单一出口（触发器自身监听与叶子接力共用）：进入调度显示，离开调度隐藏。 */
    private void invokerHover(boolean entered) {
        if (trigger != Trigger.HOVER) return;
        if (entered) {
            cancelHoverHide();
            scheduleHoverShow();
        } else {
            cancelHoverShow();
            scheduleHoverHide();
        }
    }

    /**
     * 设置触发方式。
     *
     * @param t 触发类型：CLICK（点击触发）或 HOVER（悬停触发）
     * @throws IllegalArgumentException 当 t 为 null 时抛出
     */
    public void setTrigger(Trigger t) {
        if (t == null) throw new IllegalArgumentException("trigger must not be null");
        this.trigger = t;
    }

    /**
     * 获取当前触发方式。
     *
     * @return 触发类型
     */
    public Trigger getTrigger() { return trigger; }

    /**
     * 设置气泡卡片标题。
     *
     * @param t 标题文本
     * @throws IllegalArgumentException 当 t 为 null 时抛出
     */
    public void setTitle(String t) {
        if (t == null) throw new IllegalArgumentException("title must not be null");
        this.title = t;
        if (open) updatePopupContent();
    }

    /**
     * 获取气泡卡片标题。
     *
     * @return 标题文本
     */
    public String getTitle() { return title; }

    /**
     * 设置气泡卡片内容。
     *
     * @param b 内容组件
     * @throws IllegalArgumentException 当 b 为 null 时抛出
     */
    public void setBody(JComponent b) {
        if (b == null) throw new IllegalArgumentException("body must not be null");
        this.body = b;
        if (open) updatePopupContent();
    }

    /**
     * 获取气泡卡片内容。
     *
     * @return 内容组件
     */
    public JComponent getBody() { return body; }

    // ==================== open 事件三口（W14-T6） ====================

    /**
     * 注册 open 状态变化监听（payload = 打开 true / 关闭 false）。所有 open 真实翻转路径
     * （编程 {@link #showPopover()}/{@link #hidePopover()}、CLICK/HOVER 触发、外部点击/Esc
     * dismiss、虚拟锚 {@link #showPopover(JComponent, Rectangle)}）集中 fire 各恰一次；
     * 重复 show/hide（无翻转）不 fire。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException l 为 null
     */
    public void addOpenChangeListener(java.util.function.Consumer<Boolean> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        openChangeListeners.add(l);
    }

    /**
     * 移除 open 状态变化监听（未注册过为 no-op）。
     *
     * @param l 监听器
     */
    public void removeOpenChangeListener(java.util.function.Consumer<Boolean> l) {
        if (l != null) openChangeListeners.remove(l);
    }

    /**
     * 设置打开回调（每次 open 翻转为 true 触发；null 清除）。
     *
     * @param r 回调
     */
    public void setOnShow(Runnable r) { this.onShow = r; }

    /**
     * 设置关闭回调（每次 open 翻转为 false 触发，含外部点击/Esc dismiss 路径；null 清除）。
     *
     * @param r 回调
     */
    public void setOnHide(Runnable r) { this.onHide = r; }

    /** open 事件集中 fire（A5 纪律：快照广播逐监听器隔离，单监听异常不阻断其余）。 */
    private void fireOpenChange(boolean opened) {
        java.util.List<java.util.function.Consumer<Boolean>> snapshot =
                new java.util.ArrayList<java.util.function.Consumer<Boolean>>(openChangeListeners);
        for (java.util.function.Consumer<Boolean> l : snapshot) {
            try {
                l.accept(opened);
            } catch (RuntimeException ex) {
                LOG.warn("open change listener threw: " + ex);
            }
        }
        Runnable r = opened ? onShow : onHide;
        if (r != null) r.run();
    }

    // ==================== 显示（含虚拟锚 SPI，W14-T6） ====================

    /**
     * 显示气泡卡片（锚定内部触发器——既有口径零变化）。
     * <p>如果已打开则不重复显示。调用后 open 状态变为 true 并 fire open 事件。</p>
     */
    public void showPopover() {
        if (!popupRegistered) {   // 懒注册：首次展示时入全局栈（限制批修复）
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        if (open) return;
        open = true;
        updatePopupContent();
        popup.show(this, dir);
        fireOpenChange(true);
    }

    /**
     * <b>虚拟锚</b>显示气泡卡片（W14-T6，与 {@link AstPopconfirm#showPopconfirm(JComponent, Rectangle)}
     * 统一 SPI）：程序化把卡片弹到指定锚定区——{@code anchor} 为逻辑锚（定位基准与上下文
     * 监听宿主，如表格行内组件）、{@code area} 为命中区（anchor 坐标系的锚定矩形，<b>覆盖</b>
     * anchor 自身 bounds 作为弹出基准）。已打开时 no-op；锚不在窗口层级时回落
     * {@link #showPopover()} 的内部触发器锚定。open 事件与普通路径同源。
     *
     * @param anchor 逻辑锚组件（须已入窗口层级以取屏幕坐标），不能为 null
     * @param area   锚定区（anchor 坐标系），不能为 null
     * @throws IllegalArgumentException anchor 或 area 为 null
     */
    public void showPopover(JComponent anchor, Rectangle area) {
        if (anchor == null) throw new IllegalArgumentException("anchor must not be null");
        if (area == null) throw new IllegalArgumentException("area must not be null");
        if (!popupRegistered) {   // 懒注册：首次展示时入全局栈（限制批修复）
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        if (open) return;
        open = true;
        updatePopupContent();
        if (!showAnchoredToArea(popup, dir, anchor, area)) popup.show(this, dir);   // 锚离层：回落内部触发器锚定
        fireOpenChange(true);
    }

    /**
     * 面积锚定定位（虚拟锚路径，W14-T7 收敛：与 {@link AstPopconfirm} 的同构实现逐字合并为
     * 包私有静态助手——两件共用，行为零变化）：area 换算屏幕矩形后跑 {@link PopupPositioner}
     * （方向回退链与窗口内钳制同方向模式），落点换回 anchor 坐标系后经坐标模式
     * {@code popup.show(anchor, x, y)} 挂载（上下文监听宿主 = anchor）。
     *
     * @param popup  目标弹层（调用方各自持有）
     * @param dir    弹出方向（Popover/Popconfirm 各自的 dir 字段）
     * @param anchor 逻辑锚组件
     * @param area   锚定区（anchor 坐标系）
     * @return false = anchor 不在窗口层级（无法取屏幕坐标），调用方回落
     */
    static boolean showAnchoredToArea(AnimatedPopup popup, AnimatedPopup.Direction dir,
                                      JComponent anchor, Rectangle area) {
        Window w = SwingUtilities.getWindowAncestor(anchor);
        if (!(w instanceof RootPaneContainer)) return false;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Dimension size = popup.getPreferredSize();
        Point anchorTopLeft = new Point(area.x, area.y);
        SwingUtilities.convertPointToScreen(anchorTopLeft, anchor);   // 原地换算（void 返回）
        Rectangle areaScreen = new Rectangle(anchorTopLeft, area.getSize());
        Rectangle host = new Rectangle(lp.getLocationOnScreen(), lp.getSize());
        if (host.width <= 0 || host.height <= 0) {
            // 分层窗格未定界的极端兜底：退回默认屏约束（AstTooltip.showAnchored 同款退路）
            host = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        }
        PopupPositioner.Result r = new PopupPositioner(size, host).calc(areaScreen, dir);
        int x = Math.max(host.x, Math.min(r.location.x, host.x + host.width - size.width));
        int y = Math.max(host.y, Math.min(r.location.y, host.y + host.height - size.height));
        Point p = new Point(x, y);
        SwingUtilities.convertPointFromScreen(p, anchor);
        popup.show(anchor, p.x, p.y);
        return true;
    }

    /**
     * 隐藏气泡卡片（带动画）。
     * <p>调用后 open 状态变为 false 并 fire close 事件。</p>
     */
    public void hidePopover() {
        hidePopover(null);
    }

    /**
     * 隐藏气泡卡片，淡出完成后回调（2026-11-28 表格筛选残留缺陷修复配套）。
     * <p><b>为什么需要</b>：弹层的关闭是 220ms 淡出动画，摘壳（从分层窗格移除）发生在动画
     * 完成回调里。调用方若在启动淡出的同时把锚点组件从它的容器移除（如表格筛选把 0×0 锚点
     * 从表头摘除），锚点的 removeNotify 会让核心侧的层级监听进入「宿主树拆除」守卫分支——
     * 淡出动画被停、摘壳回调被取消，弹层壳（含全强度阴影贴图）永久残留在原地。锚点移除
     * 这类清理应推迟到本回调里做。</p>
     *
     * @param afterHidden 淡出完成（弹层已摘除）后的回调；null = 无回调（与 {@link #hidePopover()} 等价）
     */
    public void hidePopover(final Runnable afterHidden) {
        if (!open) {
            if (afterHidden != null) afterHidden.run();   // 未打开：无淡出可等，直接回调
            return;
        }
        open = false;
        popup.hideWithAnimation(afterHidden);
        fireOpenChange(false);
    }

    /**
     * 切换气泡卡片的显示/隐藏状态。
     * <p>如果已打开则隐藏，否则显示。</p>
     */
    public void toggle() { if (open) hidePopover(); else showPopover(); }

    /**
     * 获取气泡卡片打开状态。
     *
     * @return true 表示已打开，false 表示已关闭
     */
    public boolean isOpen() { return open; }

    @Override public Dimension getPreferredSize() { return invokerComp.getPreferredSize(); }
    @Override public Dimension getMinimumSize() { return invokerComp.getMinimumSize(); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 更新弹出卡片的显示内容。
     * <p>重建 CardPanel（标题栏 + 分隔线 + body 区域）并设置到 popup 中。</p>
     * <p>
     * <b>注意</b>：不得对 popup 调 {@code setPreferredSize(card 首选尺寸)} ——
     * {@link AnimatedPopup#show} 把弹层首选尺寸当作含 2×阴影外扩（8px）的总 bounds 使用，
     * 显式设置会把卡片每边压缩 8px（实测 body 高 18px 被压成 2px，正文截断）。
     * 弹层总尺寸由布局自动累加：卡片首选尺寸 + 2×阴影外扩。
     * </p>
     */
    private void updatePopupContent() {
        Container cc = popup.getContent();
        cc.removeAll();
        CardPanel card = new CardPanel(title, body);
        cc.add(card, BorderLayout.CENTER);
    }

    /**
     * 调度悬停显示定时器。
     * <p>延迟 getShowDelay()（默认 200ms，token 化）后显示气泡卡片，期间重复调用会取消前一次调度。</p>
     */
    private void scheduleHoverShow() {
        cancelHoverShow();
        hoverShowTimer = new Timer(effectiveShowDelay(), new ActionListener() {
            /**
             * 悬停显示定时到期：宿主仍在层级且未打开时弹出气泡（移出 / 隐藏场景不开）。
             *
             * @param e 动作事件（未使用）
             */
            public void actionPerformed(ActionEvent e) {
                hoverShowTimer = null;
                // 计时到期时宿主可能已被移出层级/隐藏（审核 F11）——此时 show 会把弹层
                // 弹到陈旧锚点；程序化锚定（表格筛选锚点等零尺寸在屏场景）不受此限——
                // W14-T6 起走 {@link #showPopover(JComponent, Rectangle)} 虚拟锚 SPI
                if (!open && isShowing()) showPopover();
            }
        });
        hoverShowTimer.setRepeats(false);
        hoverShowTimer.start();
    }

    /**
     * 取消悬停显示定时器。
     */
    private void cancelHoverShow() {
        if (hoverShowTimer != null) { hoverShowTimer.stop(); hoverShowTimer = null; }
    }

    /**
     * 调度悬停隐藏定时器。
     * <p>延迟 getHideDelay()（默认 120ms，token 化）后隐藏气泡卡片（到期时鼠标若已移入弹层范围则顺延重查），
     * 期间重复调用会取消前一次调度。</p>
     */
    private void scheduleHoverHide() {
        cancelHoverHide();
        hoverHideTimer = new Timer(effectiveHideDelay(), new ActionListener() {
            /**
             * 悬停隐藏定时到期：打开状态且鼠标不在弹层范围内才收起气泡。
             * <p>富内容交互修复：鼠标已从触发器移入弹层（移动途中 120ms 已到）时取消本次
             * 隐藏并重启下一轮检查——卡片与弹层边界间的阴影外扩带不触发 content 的
             * enter/exit 事件，只有持续检查才能在鼠标真正离开弹层后收起；
             * 交互期间由弹层 mouseEntered 取消整条检查链。</p>
             *
             * @param e 动作事件（未使用）
             */
            public void actionPerformed(ActionEvent e) {
                hoverHideTimer = null;
                if (!open) return;
                if (mouseInsidePopup()) { scheduleHoverHide(); return; }
                hidePopover();
            }
        });
        hoverHideTimer.setRepeats(false);
        hoverHideTimer.start();
    }

    /**
     * 取消悬停隐藏定时器。
     */
    private void cancelHoverHide() {
        if (hoverHideTimer != null) { hoverHideTimer.stop(); hoverHideTimer = null; }
    }

    /**
     * HOVER 模式弹层桥接：鼠标进入弹层取消隐藏延时（富内容获得交互时间），离开弹层启动新一轮隐藏延时。
     * <p>挂在 {@code popup.getContent()} 而非 CardPanel——setTitle/setBody 热更新会重建 CardPanel，
     * content 面板随弹层实例长存，监听不会丢失。CLICK 模式下监听器内直接跳过（不产生任何副作用）。</p>
     */
    private void installPopupHoverBridge() {
        popup.getContent().addMouseListener(new MouseAdapter() {
            /** 鼠标进入弹层：取消挂起的 hide 延时，交互窗口开启。 */
            @Override public void mouseEntered(MouseEvent e) {
                if (trigger != Trigger.HOVER) return;
                cancelHoverHide();
            }
            /** 鼠标离开弹层：启动新一轮 120ms hide 延时。 */
            @Override public void mouseExited(MouseEvent e) {
                if (trigger != Trigger.HOVER) return;
                scheduleHoverHide();
            }
        });
    }

    /**
     * 当前鼠标位置是否在弹层屏幕范围内（含 2×阴影外扩带，宽松判定利于触发器→弹层的移动衔接）。
     * <p>归属判定参考 AstSelect.installFocusDismiss 的 isWithin 先例——弹层在独立窗口层级，
     * 须按屏幕坐标而非组件树判断。包可见而非 private：selfCheck 以匿名子类覆写注入结果
     * （MouseInfo 读的是真实全局鼠标，自检环境无法控制其位置）。</p>
     *
     * @return 鼠标在弹层范围内返回 true；弹层未显示或取不到位置信息返回 false
     */
    boolean mouseInsidePopup() {
        if (!popup.isShowing()) return false;
        PointerInfo pi = MouseInfo.getPointerInfo();
        if (pi == null) return false;
        Point o;
        try { o = popup.getLocationOnScreen(); }
        catch (IllegalComponentStateException ex) { return false; }
        return new Rectangle(o.x, o.y, popup.getWidth(), popup.getHeight()).contains(pi.getLocation());
    }

    // --- 卡片面板：标题 + 分隔线 + body ---
    /**
     * 气泡卡片面板内部类。
     * <p>由标题栏（TitleBar）、分隔线、内容区域（body + padding）组成，白底圆角边框。</p>
     */
    private static final class CardPanel extends AstAbstractComponent {
        private final String title;
        private final JComponent body;

        /**
         * 创建卡片面板。
         *
         * @param title 标题文本
         * @param body  内容组件
         */
        CardPanel(String title, JComponent body) {
            this.title = title;
            this.body = body;
            setLayout(new BorderLayout());
            add(new TitleBar(title), BorderLayout.NORTH);
            JPanel bodyWrap = new JPanel(new BorderLayout());
            bodyWrap.setBorder(new EmptyBorder(theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd())); // 归档：16→spaceMd（spec §9.3）
            bodyWrap.setOpaque(false);
            // 2026-11-30 审计修复（与 AstDialog 同族）：超 520×480 钳制的正文原被静默裁剪——包滚动兜底
            JScrollPane bodyScroll = new JScrollPane(body,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            bodyScroll.setBorder(null);
            bodyScroll.setOpaque(false);
            bodyScroll.getViewport().setOpaque(false);
            bodyWrap.add(bodyScroll, BorderLayout.CENTER);
            add(bodyWrap, BorderLayout.CENTER);
        }

        @Override protected void selfCheck() {}

        /** 获取首选尺寸，宽度基于 body 宽度计算（最小 240，最大 520），高度基于 body 高度（最大 480）。 */
        @Override public Dimension getPreferredSize() {
            Dimension bp = body.getPreferredSize();
            int w = Math.max(240, bp.width + 32 + 4);
            int h = 36 + bp.height + 32;
            return new Dimension(Math.min(w, 520), Math.min(h, 480));
        }

        /** 获取最小尺寸（240x96）。 */
        @Override public Dimension getMinimumSize() { return new Dimension(240, 96); }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        /** 自定义绘制：overlaySurface 底圆角矩形（light 0xFFFFFF=浅色 fillBlank 零视觉变化；
         *  dark 0x262727 提亮一级，与窗口底分层）+ BORDER_BASE 边框。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int r = theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
            g2.setColor(theme().getOverlaySurface());
            g2.fill(rect);
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rect);
            g2.dispose();
        }

        /**
         * 标题栏内部类。
         * <p>白底，底部 1px 分隔线，TITLE_MAIN 粗体文字，支持超长文本省略号截断。</p>
         */
        private static final class TitleBar extends AstAbstractComponent {
            private final String title;

            /**
             * 创建标题栏。
             *
             * @param title 标题文本
             */
            TitleBar(String title) { this.title = title; }
            @Override protected void selfCheck() {}
            @Override public Dimension getPreferredSize() { return new Dimension(240, 36); }
            @Override public Dimension getMinimumSize() { return new Dimension(120, 36); }
            @Override public boolean isOptimizedDrawingEnabled() { return false; }

            /** 自定义绘制：overlaySurface 底（light 0xFFFFFF=浅色 fillBlank 零视觉变化；
             *  dark 0x262727 提亮一级）+ 分隔线 + 粗体标题（支持省略号截断）。 */
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = createGraphics(g);
                g2.setColor(theme().getOverlaySurface());
                g2.fillRect(0, 0, getWidth(), getHeight()-1);
                g2.setColor(theme().getBorderBase());
                g2.drawLine(0, getHeight()-1, getWidth(), getHeight()-1);
                g2.setColor(theme().getTextPrimary());
                assertContrast(theme().getTextPrimary(), theme().getOverlaySurface(), "AstPopover title");
                g2.setFont(theme().getFontBase().deriveFont(Font.BOLD));
                FontMetrics fm = g2.getFontMetrics();
                int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                String t = title; int maxW = getWidth() - 24;
                if (fm.stringWidth(t) > maxW) {
                    String ell = "\u2026";
                    while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) t = t.substring(0, t.length()-1);
                    t = t + ell;
                }
                g2.drawString(t, 16, baseY);
                g2.dispose();
            }
        }
    }

    /**
     * 断言自检：构造/setTitle/setBody/setTrigger/wrap 的 null IAE、标题内容热更新、
     * EDT 实窗弹出与关闭刷新。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstPopover(null, new JPanel(), AnimatedPopup.Direction.BELOW); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title must throw"; threw = false;
        try { new AstPopover("x", null, AnimatedPopup.Direction.BELOW); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null body must throw"; threw = false;
        try { new AstPopover("x", new JPanel(), null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir must throw"; threw = false;
        try { new AstPopover("x", new JPanel(), AnimatedPopup.Direction.BELOW).setTrigger(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null trigger must throw"; threw = false;
        try { AstPopover.wrap(null, "x", new JPanel(), AnimatedPopup.Direction.BELOW); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "wrap null invoker must throw"; threw = false;
        try { new AstPopover("x", new JPanel(), AnimatedPopup.Direction.BELOW).setTitle(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setTitle null must throw"; threw = false;
        try { new AstPopover("x", new JPanel(), AnimatedPopup.Direction.BELOW).setBody(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setBody null must throw";

        // Title/body 修改后 isOpen 时刷新
        AstPopover p0 = new AstPopover("标题", new JPanel(), AnimatedPopup.Direction.BELOW);
        assert "标题".equals(p0.getTitle());
        p0.setTitle("新标题"); p0.setBody(new JLabel("内容"));
        assert "新标题".equals(p0.getTitle());

        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame("AstPopover SC"); jf.setSize(800, 600); jf.setVisible(true);
                JLabel info = new JLabel("卡片正文"); info.setForeground(theme().getTextRegular());
                AstPopover pop = new AstPopover("提示标题", info, AnimatedPopup.Direction.BELOW, "点我");
                JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(pop); jf.validate(); // 不 pack：保留 800×600，弹层须能在窗口内承载
                pop.showPopover();
                assert pop.isOpen() : "showPopover 应打开";
                try { Thread.sleep(60); } catch (Throwable ignore) {}
                JLayeredPane lp = jf.getLayeredPane();
                AnimatedPopup found = null;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    Component c = lp.getComponent(i);
                    if (c instanceof AnimatedPopup) { found = (AnimatedPopup) c; break; }
                }
                assert found != null : "popup 已挂载到 layered pane";
                // --- 回归：卡片按首选尺寸完整布局（阴影外扩不得压缩内容区，正文不截断）---
                int shadowPad = AnimatedPopup.shadowPad();
                Container cardShown = (Container) ((Container) found.getComponent(0)).getComponent(0);
                Dimension cardPref = cardShown.getPreferredSize();
                assert found.getWidth() == cardPref.width + 2 * shadowPad && found.getHeight() == cardPref.height + 2 * shadowPad
                        : "弹层尺寸应为 卡片首选 + 2×阴影外扩，实际=" + found.getWidth() + "x" + found.getHeight()
                          + " 期望=" + (cardPref.width + 2 * shadowPad) + "x" + (cardPref.height + 2 * shadowPad);
                assert cardShown.getWidth() == cardPref.width && cardShown.getHeight() == cardPref.height
                        : "卡片应按首选尺寸完整布局（正文不得被截断），实际=" + cardShown.getWidth() + "x" + cardShown.getHeight()
                          + " 首选=" + cardPref.width + "x" + cardPref.height;
                // bodyWrap padding 16（popover 内容与弹层边缘留白，Element Plus popover padding 12px 级别）
                Insets bin = ((Container) cardShown.getComponent(1)).getInsets();
                assert bin.top == 16 && bin.left == 16
                        : "popover body 留白应为 16px，实际 top=" + bin.top + " left=" + bin.left;
                // 卡片应含标题"提示标题"
                boolean hasTitle = false;
                if (found != null) {
                    java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(found);
                    while (!q.isEmpty() && !hasTitle) {
                        Container cur = q.poll();
                        for (int i = 0; i < cur.getComponentCount(); i++) {
                            Component ch = cur.getComponent(i);
                            if (ch instanceof CardPanel) hasTitle = true;
                            if (ch instanceof Container) q.add((Container) ch);
                        }
                    }
                }
                assert hasTitle : "popup 内含 CardPanel";
                // 再次调用 showPopover 不重复打开
                pop.showPopover();
                int popups = 0;
                for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) popups++;
                assert popups == 1 : "重复 showPopover 不应创建第二个 popup，实际=" + popups;
                // 关闭
                pop.hidePopover();
                try { Thread.sleep(200); } catch (Throwable ignore) {}
                assert !pop.isOpen() : "hidePopover 后 open=false";
                // toggle 测试
                pop.toggle();
                assert pop.isOpen();
                pop.toggle();
                assert !pop.isOpen();
                jf.dispose();
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 叶子悬停接力（2026-11-28）：复合触发器内部移到子件上气泡不得开始隐藏 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：HOVER 触发器是容器（wrap 传入）时，
        // 光标移到其内部按钮上 → 触发器只收 EXITED → scheduleHoverHide 把气泡关掉。按真实派发语义
        //（容器 EXITED + 内层按钮 ENTERED）验证 show 延时重启、hide 延时未调度。
        {
            JPanel compositeInvoker = new JPanel();
            final AstPopover wpop = AstPopover.wrap(compositeInvoker, "复合", new JLabel("body"), AnimatedPopup.Direction.BELOW);
            wpop.setTrigger(Trigger.HOVER);
            JButton inner = new JButton("inner");
            compositeInvoker.add(inner);
            long ht = System.currentTimeMillis();
            wpop.invokerComp.dispatchEvent(new MouseEvent(wpop.invokerComp, MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
            assert wpop.hoverShowTimer != null : "进入复合触发器应调度 show";
            wpop.invokerComp.dispatchEvent(new MouseEvent(wpop.invokerComp, MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
            inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
            assert wpop.hoverShowTimer != null && wpop.hoverHideTimer == null
                    : "光标在复合触发器内部按钮上不得启动隐藏（接力缺席时 hide 延时已挂）";
            wpop.cancelHoverShow();
            wpop.cancelHoverHide();
        }

        // ---- 回归：HOVER 富内容交互——hide 超时遇「鼠标在弹层内」不得关闭 ----
        // 注意：等待必须放在调用线程——EDT runnable 内 sleep 会阻塞事件队列，Swing Timer
        // 回调无法派发，断言会退化为恒真/恒假。mouseInsidePopup 以匿名子类覆写注入
        // （MouseInfo 是真实全局鼠标，自检不可控其位置）。
        final boolean[] inside = {false};
        final AstPopover hpop = new AstPopover("悬停标题", new JLabel("富内容"), AnimatedPopup.Direction.BELOW) {
            /** 注入式鼠标位置判定结果。 */
            @Override boolean mouseInsidePopup() { return inside[0]; }
        };
        hpop.setTrigger(Trigger.HOVER);
        final JFrame[] hframe = {null};
        final Throwable[] herr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    hframe[0] = new JFrame("AstPopover HOVER SC"); hframe[0].setSize(800, 600); hframe[0].setVisible(true);
                    JPanel cp2 = (JPanel) hframe[0].getContentPane(); cp2.setLayout(new FlowLayout()); cp2.add(hpop); hframe[0].validate();
                    hpop.showPopover();
                    assert hpop.isOpen() : "hpop showPopover 应打开";
                } catch (Throwable t) { herr[0] = t; }
            }});
            if (herr[0] == null) Thread.sleep(250); // 等展开动画（调用线程）
            // 场景1：鼠标在弹层内，hide 超时不得关闭（120ms 后仍在轮询保持打开）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                inside[0] = true;           // 模拟鼠标移入弹层范围
                hpop.scheduleHoverHide();   // 模拟触发器 mouseExited 引发的隐藏调度
            }});
            Thread.sleep(300);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert hpop.isOpen() : "hide 超时时鼠标在弹层内：不得关闭（富内容交互窗口）";
            }});
            // 场景2：事件通路——弹层 mouseEntered 取消挂起 hide / mouseExited 启动新一轮
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Container hcontent = hpop.popup.getContent();
                    MouseListener[] hls = hcontent.getMouseListeners();
                    assert hls.length > 0 : "弹层内容面板应挂 mouse 监听（hover 桥接）";
                    hpop.scheduleHoverHide();
                    assert hpop.hoverHideTimer != null : "hide 延时应已调度";
                    MouseEvent enterEv = new MouseEvent(hcontent, MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 5, 5, 0, false);
                    for (MouseListener ml : hls) ml.mouseEntered(enterEv);
                    assert hpop.hoverHideTimer == null : "弹层 mouseEntered 应取消 hide 延时";
                    MouseEvent exitEv = new MouseEvent(hcontent, MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, -5, -5, 0, false);
                    for (MouseListener ml : hls) ml.mouseExited(exitEv);
                    assert hpop.hoverHideTimer != null : "弹层 mouseExited 应启动新一轮 hide 延时";
                    inside[0] = false;      // 鼠标离开弹层范围（此后调用线程等该轮 hide 到期）
                } catch (Throwable t) { herr[0] = t; }
            }});
            if (herr[0] == null) Thread.sleep(300);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert !hpop.isOpen() : "鼠标离开弹层后 hide 超时应关闭";
            }});
        } catch (Throwable t) { herr[0] = t; }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (hframe[0] != null) hframe[0].dispose();
            }});
        } catch (Throwable ignore) {}
        if (herr[0] != null) throw new RuntimeException(herr[0]);

        // 离屏绘制 CardPanel 校验对比度断言
        JLabel info = new JLabel("正文"); info.setForeground(theme().getTextRegular());
        CardPanel card = new CardPanel("标题", info);
        card.setSize(card.getPreferredSize());
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, card.getWidth()), Math.max(1, card.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { card.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(10, 10); int a = (px >>> 24) & 0xFF;
        assert a > 120 : "CardPanel 绘制不透明 alpha=" + a;

        // ---- 暗色分层：卡片底 overlaySurface 化后，深色主题下卡片底像素应为 overlaySurface ----
        // （= 0x262727 提亮一级，与窗口底 fillBlank 0x141414 分层；离屏采样验证 → finally 恢复主题）
        String savedPopTheme = theme().getName();
        final Throwable[] popDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getOverlaySurface();
                    assertContrast(theme().getTextPrimary(), dfb, "AstPopover title (" + dark + ")");
                    JLabel dbody = new JLabel("正文"); dbody.setForeground(theme().getTextRegular());
                    CardPanel dcard = new CardPanel("标题", dbody);
                    dcard.setSize(dcard.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            Math.max(1, dcard.getWidth()), Math.max(1, dcard.getHeight()),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dcard.paint(dgg); } finally { dgg.dispose(); }
                    int dpx = dimg.getRGB(10, 10); // 标题栏左侧底色区（避开文字）
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 卡片底应为 overlaySurface, px=" + dpx;
                }
            } catch (Throwable t) { popDarkErr[0] = t; }
        }}); } catch (Throwable t) { popDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedPopTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedPopTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (popDarkErr[0] != null) throw new RuntimeException(popDarkErr[0]);
        assert savedPopTheme.equals(theme().getName()) : "Popover dark 分支后主题现场应恢复";

        // ---- I4 延迟 token 化：token 默认 + 实例覆盖 + 负数 IAE ----
        AstPopover dp = new AstPopover("t", new javax.swing.JPanel(), AnimatedPopup.Direction.BELOW);
        assert dp.getShowDelay() == theme().getDelayPopoverShow() : "默认显示延迟应走 token";
        assert dp.getHideDelay() == theme().getDelayPopoverHide() : "默认隐藏延迟应走 token";
        boolean popDelayThrew = false;
        try { dp.setShowDelay(-1); } catch (IllegalArgumentException e) { popDelayThrew = true; }
        assert popDelayThrew : "负数显示延迟应抛 IAE";
        popDelayThrew = false;
        try { dp.setHideDelay(-5); } catch (IllegalArgumentException e) { popDelayThrew = true; }
        assert popDelayThrew : "负数隐藏延迟应抛 IAE";
        dp.setShowDelay(90);
        dp.setHideDelay(45);
        assert dp.getShowDelay() == 90 && dp.getHideDelay() == 45 : "覆盖值应生效";

        // ---- W14-T6：open 事件三口（addOpenChangeListener/setOnShow/setOnHide）+ 虚拟锚 showPopover(anchor,area) ----
        final Throwable[] evErr = {null};
        final JFrame[] evFrame = {null};
        final AstPopover[] evPop = {null};
        final JLabel[] evAnchor = {null};
        final java.util.List<Boolean> evOpens = new java.util.ArrayList<Boolean>();
        final int[] evShown = {0};
        final int[] evHidden = {0};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame f = new JFrame("AstPopover T6 SC");
                    f.setSize(800, 600);
                    f.getContentPane().setLayout(null);
                    f.setVisible(true);
                    JLabel anchor = new JLabel("锚点");
                    anchor.setBounds(300, 200, 100, 30);
                    f.getContentPane().add(anchor);
                    evFrame[0] = f; evAnchor[0] = anchor;
                    AstPopover p = new AstPopover("事件标题", new JLabel("正文"), AnimatedPopup.Direction.BELOW);
                    evPop[0] = p;
                    p.addOpenChangeListener(new java.util.function.Consumer<Boolean>() {
                        public void accept(Boolean opened) { evOpens.add(opened); }
                    });
                    p.setOnShow(new Runnable() { public void run() { evShown[0]++; } });
                    p.setOnHide(new Runnable() { public void run() { evHidden[0]++; } });
                    // ① 虚拟锚 show：area（锚坐标系命中区）为定位基准（BELOW → 弹层内容顶缘 = area 底缘 + MARGIN(8)）
                    p.showPopover(anchor, new Rectangle(0, 0, 100, 30));
                    assert p.isOpen() : "虚拟锚 showPopover 应打开";
                    assert evOpens.size() == 1 && Boolean.TRUE.equals(evOpens.get(0)) : "open 监听应收到 true";
                    assert evShown[0] == 1 : "setOnShow 应触发一次";
                    final JLayeredPane lp = f.getLayeredPane();
                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                        public boolean getAsBoolean() {
                            for (int i = 0; i < lp.getComponentCount(); i++) {
                                Component c = lp.getComponent(i);
                                if (c instanceof AnimatedPopup && c.getWidth() > 0) return true;
                            }
                            return false;
                        }
                    }, 3000, "虚拟锚弹层挂载且定界");
                    AnimatedPopup found = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        Component c = lp.getComponent(i);
                        if (c instanceof AnimatedPopup) { found = (AnimatedPopup) c; break; }
                    }
                    assert found != null : "虚拟锚路径弹层应挂载 layeredPane";
                    Point areaTopLeft = new Point(0, 0);
                    SwingUtilities.convertPointToScreen(areaTopLeft, anchor);
                    // 期望：内容顶缘 = area 底缘 + MARGIN(8)（PopupPositioner 既有口径）
                    int expectTop = areaTopLeft.y + 30 + 8;
                    assert found.getLocationOnScreen().y + AnimatedPopup.shadowPad() == expectTop
                            : "虚拟锚 BELOW 定位钉: 弹层内容顶缘应= area 底缘+MARGIN, got "
                              + (found.getLocationOnScreen().y + AnimatedPopup.shadowPad())
                              + " expect " + expectTop;
                    // ② 重复虚拟锚 show 幂等（不重复开/不重复 fire）
                    p.showPopover(anchor, new Rectangle(0, 0, 100, 30));
                    int popups = 0;
                    for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) popups++;
                    assert popups == 1 && evOpens.size() == 1 : "重复 showPopover 幂等（弹层与事件各一）";
                    // ③ 外部点击关闭（dismiss 路径集中 fire hide）——(5,5) 远离弹层（锚 y=200 起）
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                            new MouseEvent(f, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                                    java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 5, 5, 1, false, MouseEvent.BUTTON1));
                } catch (Throwable t) { evErr[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> !evPop[0].isOpen(), 3000, "外部点击关闭虚拟锚弹层");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert evOpens.size() == 2 && Boolean.FALSE.equals(evOpens.get(1)) : "dismiss 关闭路径应 fire false";
                assert evHidden[0] == 1 : "setOnHide 应经 dismiss 路径触发一次";
                // ④ 编程 show/hidePopover 路径同样 fire（三口同源）
                evPop[0].showPopover(evAnchor[0], new Rectangle(0, 0, 100, 30));
                assert evShown[0] == 2 && evOpens.size() == 3 : "第二次 show 应再 fire true";
                evPop[0].hidePopover();
                assert evHidden[0] == 2 && evOpens.size() == 4 : "编程 hidePopover 应 fire false";
                assert Boolean.FALSE.equals(evOpens.get(3)) : "第四拍应为 false";
            }});
        } catch (Throwable t) { evErr[0] = t; }
        boolean evThrew = false;
        try { evPop[0].showPopover(null, new Rectangle(0, 0, 1, 1)); } catch (IllegalArgumentException iae) { evThrew = true; }
        assert evThrew : "虚拟锚 null anchor 应 IAE";
        evThrew = false;
        try { evPop[0].showPopover(evAnchor[0], null); } catch (IllegalArgumentException iae) { evThrew = true; }
        assert evThrew : "虚拟锚 null area 应 IAE";
        evThrew = false;
        try { evPop[0].addOpenChangeListener(null); } catch (IllegalArgumentException iae) { evThrew = true; }
        assert evThrew : "addOpenChangeListener null 应 IAE";
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (evFrame[0] != null) evFrame[0].dispose();   // 失败路径也先拆窗（防自检 JVM 挂死）
            }});
        } catch (Throwable ignore) { }
        if (evErr[0] != null) throw new RuntimeException(evErr[0]);

        System.out.println("AstPopover self-check OK");
    }
    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstPopover("test", new JLabel("body"), AnimatedPopup.Direction.BELOW).selfCheck();
    }
}
