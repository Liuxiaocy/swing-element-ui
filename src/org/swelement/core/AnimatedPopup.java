package org.swelement.core;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * 带动画效果的弹出浮层组件。
 * <p>
 * 支持淡入/淡出动画，可相对于宿主组件在指定坐标或方向上弹出。
 * 当宿主移动、祖先 JScrollPane 滚动或窗口缩放时自动关闭弹层（与 Element Plus 行为一致），
 * 避免浮层与宿主脱钩。
 * <p>
 * 浮层通过 {@link JLayeredPane} 管理层级，支持 {@link PopupLayer} 分层：
 * POPUP（默认）、TOOL（工具层）、MODAL（模态层）。
 * <p>
 * 典型用法：
 * <pre>{@code
 * AnimatedPopup popup = new AnimatedPopup();
 * popup.getContent().add(new JLabel("内容"));
 * popup.show(invokerButton, 0, invokerButton.getHeight());
 * }</pre>
 *
 * @see PopupLayer
 * @see Direction
 */
public class AnimatedPopup extends JComponent {

    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AnimatedPopup.class);

    /** 弹出方向枚举 */
    public enum Direction { ABOVE, BELOW, LEFT, RIGHT, TOP_CENTER, BOTTOM_RIGHT_CORNER }
    /** 弹层层级枚举，决定 z-order 叠放顺序 */
    public enum PopupLayer { POPUP, TOOL, MODAL }
    /** 全局弹层栈，用于管理所有存活的弹层实例 */
    private static final java.util.List<AnimatedPopup> globalStack =
            java.util.Collections.synchronizedList(new java.util.ArrayList<AnimatedPopup>());
    /** 各 PopupLayer 对应的**真实层值**（审核 F8：原 0/100/200 被当层内 position 用，
     *  三种模式 z-order 语义未落地；现 TOOL/MODAL 浮于 POPUL_LAYER(300) 之上）。 */
    private static final java.util.IdentityHashMap<PopupLayer,Integer> layerZ =
            new java.util.IdentityHashMap<PopupLayer,Integer>() {{
                put(PopupLayer.POPUP, javax.swing.JLayeredPane.POPUP_LAYER);
                put(PopupLayer.TOOL, 350);
                put(PopupLayer.MODAL, 400);
            }};

    /** 关闭动画器：控制淡出效果（S-10：时长走主题 base 档 220）。 */
    private final Animator closeAnim = new Animator(
            org.swelement.core.theme.ThemeManager.getCurrent().getAnimBase(),
            new org.swelement.core.Easing() {
                /** 关闭缓动：委托三次方缓入（淡出起步慢、收尾快）。 */
                public float apply(float t) { return org.swelement.core.Easing.easeIn(t); }
            }, new Animator.Listener() {
                /** 淡出帧回调：透明度随进度反向（alpha = 1−v）并请求重绘。 */
                public void update(float v) { alpha = 1f - v; repaint(); }
            });

    /** 打开动画器：控制淡入效果 */
    private final Animator openAnim;
    /** 当前透明度，0=完全透明，1=完全不透明 */
    private float alpha;
    /** 内容面板，承载弹层的实际内容 */
    private final JPanel content;
    /** 弹层的宿主组件 */
    private Component invoker;
    /** 弹层关闭后的回调 */
    private Runnable dismissListener;
    /** hideWithAnimation 暂存的 afterHidden：淡出被 hidePopup 打断时由兜底路径执行。 */
    private Runnable pendingAfterHidden;
    /** 当前弹层：分配的层级 */
    private PopupLayer assignedLayer = PopupLayer.POPUP;
    /** 是否经 registerGlobal 登记：存活期保持在 globalStack（重 show 再入栈，见 beginOpen）。 */
    private boolean globalRegistered;
    /** 是否在点击弹层外部时自动关闭，默认 true */
    private boolean dismissOnOutsideClick = true;
    /** 内容快照：开/关动画期间的离屏渲染，动画结束置 null（包私有供自检与 PopupShadow 集成）。 */
    BufferedImage snapshot;
    /** 快照缩放原点（朝宿主方向），取值 [0,1]，由实际弹出方向决定。 */
    float originX = 0.5f, originY = 0f;
    /** 阴影外扩量（四边）。 */
    private static final int SHADOW_PAD = PopupShadow.pad();

    /** 最近一次 show 的定位规格：坐标模式记 {@link #anchorX}/{@link #anchorY}，方向模式记 {@link #anchorDir}。 */
    private boolean anchorByDirection;
    private int anchorX, anchorY;
    private Direction anchorDir;

    /** 外部承载窗口：宿主窗口比弹层还小时的独立无框窗口（非 null = 外部承载模式）。 */
    private JWindow externalWindow;
    /** 外部承载窗口的 owner（teardown 时精确摘除其上的移动/缩放监听）。 */
    private Window externalOwner;
    /** 外部承载模式下挂在 owner 窗口上的监听：移动/缩放 → 关闭弹层（独立窗口不随宿主联动）。 */
    private ComponentListener externalOwnerListener;

    /**
     * 阴影四边外扩像素（弹层窗口尺寸需比内容大 2×此值）。
     * <p>
     * ScreenLayer 一类自行设置弹层窗口 bounds 的调用方，须把窗口尺寸放大
     * 2×此值，内容才不被阴影边框压缩；PopupPositioner 路径已在 show 内补偿。
     *
     * @return 阴影四边外扩像素数
     */
    public static int shadowPad() { return SHADOW_PAD; }

    /**
     * 宿主/祖先滚动/缩放监听。
     * <p>
     * 浮层是一组相对宿主的绝对坐标，一旦宿主被移出原位、宿主所在 JScrollPane 滚动、
     * 宿主祖先容器发生改变，浮层就与宿主脱钩 — 企业表单只要塞进 JScrollPane 一滚就出问题。
     * 与 Element Plus 行为一致：发生上述事件时直接关闭弹层，而非重新计算。
     */
    private ComponentListener invokerMoveListener;
    /** invoker 良性 resize 豁免截止时刻（epoch ms；0 = 无豁免）。见 suppressNextInvokerResizeRelocate。 */
    private long invokerResizeSuppressUntil;
    private ChangeListener viewportChangeListener;
    private HierarchyListener invokerHierarchyListener;
    /** 这些监听挂在哪些对象上，hidePopup 时按引用精确摘除，避免误摘宿主原有监听 */
    private JViewport watchedViewport;
    private final AWTEventListener awtDismissListener = new AWTEventListener() {
        /**
         * 全局关闭通道：按下点在弹层与宿主之外（且不在弹层 bounds 壳内）→ 关闭并回调
         * dismissListener；同窗口内 Esc 且本弹层为存活栈顶 → 同通道关闭。
         * Toast 类（dismissOnOutsideClick=false）不响应。
         */
        public void eventDispatched(AWTEvent event) {
            if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                if (!dismissOnOutsideClick) return;
                MouseEvent me = (MouseEvent) event;
                Component src = me.getComponent();
                if (AnimatedPopup.this.getParent() == null) return;
                if (AnimatedPopup.this.isAncestorOf(src)) return;
                if (invoker != null && (src == invoker || (invoker instanceof Container && ((Container)invoker).isAncestorOf(src)))) return;
                // 点击点落在弹层 bounds 内的一律不算外部点击（无论快照状态）。
                // 开场快照动画期间 content 不可见，Swing 命中测试跳过不可见组件，
                // 弹层范围内的按下会命中最外层壳或弹层下面的组件（isAncestorOf 拦不住），
                // 曾把「点弹层」误判为外部点击导致弹层被误关、首击被吞；
                // 该几何判定同时覆盖任何时刻按在弹层边缘壳上的情况。
                if (isPointInsidePopup(me)) return;
                hidePopup();
                if (dismissListener != null) dismissListener.run();
            } else if (event.getID() == KeyEvent.KEY_PRESSED
                    && ((KeyEvent) event).getKeyCode() == KeyEvent.VK_ESCAPE) {
                // Esc 关闭（AntD 对齐）：与外部点击同一用户主动关闭通道——Toast 类
                // （dismissOnOutsideClick=false）不响应；多弹层并存只关存活栈顶；
                // 仅当按键发生在弹层所在窗口内（跨窗口 Esc 与本弹层无关）。
                if (!dismissOnOutsideClick) return;
                if (AnimatedPopup.this.getParent() == null) return;
                // 栈顶查找跳过非交互弹层（二审归档修复）：Toast 类（dismissOnOutsideClick=false）
                // 常驻栈顶数秒期间 Esc 永远关不掉任何弹层——向下找最近的交互弹层作 Esc 目标
                AnimatedPopup top;
                synchronized (globalStack) {
                    top = null;
                    for (int i = globalStack.size() - 1; i >= 0; i--) {
                        AnimatedPopup candidate = globalStack.get(i);
                        if (candidate.dismissOnOutsideClick && candidate.getParent() != null) {
                            top = candidate; break;
                        }
                    }
                }
                if (top != AnimatedPopup.this) return;
                Component ksrc = ((KeyEvent) event).getComponent();
                Window pw = ksrc == null ? null : SwingUtilities.getWindowAncestor(ksrc);
                if (pw == null || pw != SwingUtilities.getWindowAncestor(AnimatedPopup.this)) return;
                hidePopup();
                if (dismissListener != null) dismissListener.run();
            }
        }
    };

    /**
     * 点击点（屏幕坐标）是否落在弹层 bounds 内（含阴影壳边缘）。
     * 弹层未显示时返回 false；按下点在弹层外则坐标转换后不在 [0,w)×[0,h) 内。
     */
    private boolean isPointInsidePopup(MouseEvent me) {
        if (!isShowing()) return false;
        Point p = new Point(me.getXOnScreen(), me.getYOnScreen());
        SwingUtilities.convertPointFromScreen(p, AnimatedPopup.this);
        return p.x >= 0 && p.y >= 0 && p.x < getWidth() && p.y < getHeight();
    }

    /**
     * 创建弹出浮层，初始化内容面板和打开/关闭动画。
     * <p>
     * 构造时会注册全局 AWT 事件监听器，用于处理点击弹层外部时的自动关闭。
     */
    public AnimatedPopup() {
        setOpaque(false);
        // 阴影外扩：内容经由边框内缩 PAD，bounds 随之放大，位置补偿保证内容对位不变
        setBorder(new EmptyBorder(SHADOW_PAD, SHADOW_PAD, SHADOW_PAD, SHADOW_PAD));
        setLayout(new BorderLayout());
        content = new JPanel() {
            /** 弹层壳绘制：主题 overlaySurface 圆角填充 + popupBorderColor 描边，整体乘以当前 alpha。 */
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int a = Math.round(255 * alpha);
                // 弹层面板底色 = 主题 overlaySurface（浮层表面 token：light 0xFFFFFF=浅色 fillBlank
                // 零视觉变化；dark 0x262727 提亮一级，与窗口底 fillBlank 分层）
                Color fb = org.swelement.core.theme.ThemeManager.getCurrent().getOverlaySurface();
                g2.setColor(new Color(fb.getRed(), fb.getGreen(), fb.getBlue(), a));
                // S-6 圆角语义统一：弹层壳圆角走主题 token（arc=直径语义 radiusBase*2——
                // light/dark arc 8 与旧硬编码 8 逐像素零变化）
                int arc = org.swelement.core.theme.ThemeManager.getCurrent().getRadiusBase() * 2;
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                // 描边 = popupBorderColor()（light 浅灰历史值零变化；dark 由 borderBase 派生）。
                // token 自带 alpha 时须与弹层透明度 a 相乘，不能丢弃
                Color bd = popupBorderColor();
                g2.setColor(new Color(bd.getRed(), bd.getGreen(), bd.getBlue(),
                        Math.round(a * bd.getAlpha() / 255f)));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
                g2.dispose();
            }
        };
        content.setOpaque(false);
        content.setLayout(new BorderLayout());
        add(content);
        openAnim = new Animator(org.swelement.core.theme.ThemeManager.getCurrent().getAnimSlow(),
                Easing::easeOut, v -> {
            alpha = v;
            repaint();
        });
        // 快照期点击/hover 命中透传的前提：壳必须接收鼠标事件。覆写 processMouseEvent 本身不会
        // 启用事件分发——没有监听器且不 enableEvents 时 newEventsOnly=false，
        // LightweightDispatcher 派发给壳的鼠标事件在进入 processEvent 之前就被丢弃。
        // MOUSE_MOVED/DRAGGED 走 MOUSE_MOTION_EVENT_MASK（另一条 processMouseMotionEvent
        // 通路），只开 MOUSE_EVENT_MASK 时 motion 事件同样在 processEvent 前被丢弃，
        // 故两个 mask 都要 enable。
        // 全局 AWT 监听不在构造期挂：构造而未 show 的弹层若挂上，Toolkit 强引用
        // awtDismissListener → 整棵弹层子树无法 GC。改为 show 成功路径惰性挂
        // （ensureDismissListenerRegistered），hidePopup 各路径统一摘除。
        // Esc 关闭同样走该监听（KEY_EVENT_MASK 并入，见 awtDismissListener）——
        // 不用 content 的 WHEN_IN_FOCUSED_WINDOW InputMap：焦点常驻触发器（弹层
        // 子树之外），InputMap 预分发机制覆盖不到；Toolkit 级监听与外部点击同
        // 生命周期（show 挂 / hide 摘），多弹层并存时只关存活栈顶。
        enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    /**
     * 获取内容面板，用于向弹层中添加自定义组件。
     *
     * @return 弹层的内容面板
     */
    public JPanel getContent() { return content; }

    /**
     * 弹层描边色：light 取 {@code getBorderLight()}（= #E4E7ED，历史值逐位不变，两主题零变化）；
     * dark 从 borderBase 派生（dark 下浅灰描边成为刺眼亮边框）。
     * 包私有供自检用同一公式断言，避免绘制与断言两套算法漂移。
     *
     * @return 当前主题的弹层描边色
     */
    static Color popupBorderColor() {
        org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
        return t.isDark() ? t.getBorderBase() : t.getBorderLight();
    }

    /** 方向 → 快照缩放原点（内容坐标系 [0,1]，指向宿主一侧）。 */
    private static float[] originFor(Direction d) {
        if (d == null) return new float[]{0.5f, 0f};
        switch (d) {
            case ABOVE:  return new float[]{0.5f, 1f};
            case BELOW:  return new float[]{0.5f, 0f};
            case LEFT:   return new float[]{1f, 0.5f};
            case RIGHT:  return new float[]{0f, 0.5f};
            case TOP_CENTER: return new float[]{0.5f, 0f};
            case BOTTOM_RIGHT_CORNER: return new float[]{1f, 1f};
            default: return new float[]{0.5f, 0f};
        }
    }

    /** 把 content 离屏渲染成快照（要求已完成布局）。快照 = 内容区，不含阴影。 */
    private void captureSnapshot() {
        int w = content.getWidth(), h = content.getHeight();
        if (w <= 0 || h <= 0) return;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        content.paint(g);
        g.dispose();
        snapshot = img;
    }

    /** 退出快照模式：丢弃快照、恢复内容可见、复位快照期 hover 目标。 */
    private void endSnapshotMode() {
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        lastSnapshotHoverTarget = null;
        content.setVisible(true);
        repaint();
    }

    /**
     * 是否处于快照动画期（开/关动画进行中，content 被临时隐藏）。
     * <p>
     * 运行时是点击命中透传的开关条件；公开供弹层组件自检断言快照窗口。
     *
     * @return true 表示快照动画仍在进行
     */
    public boolean isSnapshotAnimating() { return snapshot != null && !content.isVisible(); }

    /**
     * 快照动画期间鼠标事件命中透传。
     * <p>
     * 开/关快照动画期间 {@code content} 被临时隐藏（{@link #beginOpen}/{@link #hideWithAnimation}），
     * 而 Swing 命中测试（{@code SwingUtilities.getDeepestComponentAt} / LightweightDispatcher）
     * 跳过不可见组件——弹层范围内的鼠标事件全部派发给最深层"可见"组件，
     * 即弹层壳自身；content 子树里的日期格/菜单项/列表项收不到任何事件，首击被吞
     * （AstDatePicker 区间模式"点 2-3 次才选中"的剩余一半根因），hover 反馈同样失效
     * （快照期菜单项不随指针高亮）。
     * <p>
     * 这里把壳收到的鼠标事件按坐标透传给 content 子树中"假如 content 可见"的最深组件：
     * 只有 content 本身豁免可见性检查（快照期唯一被隐藏的就是它），其子孙按真实可见性参与命中；
     * 事件坐标经 {@link SwingUtilities#convertMouseEvent} 换算后直达目标，与正常派发路径完全同构。
     * <p>
     * 无重入/递归风险：{@code dispatchEvent} 直达目标组件，不经 Toolkit 级 AWTEventListener
     * （外部点击判定不会重复处理），事件也不会冒泡回弹层壳再次进入本方法。
     */
    /** 快照期按压序列的透传目标（PRESSED 定靶 → RELEASED/CLICKED 粘性跟随：
     *  PRESSED 完成动画后快照态已结束，后续事件需继续发到同一目标才能凑齐
     *  press→release→click 序列——首击动画跳终态修复的配套簿记）。 */
    private Component snapshotPressTarget;

    /** 快照态方向（2026-11-07）：true = 开动画（PRESSED 跳终态——视觉/命中一致）；
     *  false = 关动画（保持纯透传不终止——点击正在消失的弹层不应阻断关闭回调，
     *  stop 掉 closeAnim 会让 hideWithAnimation 的收尾（从父容器移除）永不执行）。 */
    private boolean snapshotOpening;

    /** 壳鼠标事件入口：快照动画期先透传给 content 子树的真实命中组件，再走默认派发。 */
    @Override
    protected void processMouseEvent(MouseEvent e) {
        int id = e.getID();
        if (id == MouseEvent.MOUSE_PRESSED) {
            if (isSnapshotAnimating() && snapshotOpening) {
                // 用户实证（2026-11-07 DatePicker 首击无效）：开场缩放动画期间视觉位置随进度
                // 漂移（缩放原点朝宿主），用户按「当时视觉位置」瞄准点击 → 换算到最终布局后
                // 落在格间空隙 → handleClick 无动作（「第一次没效果、第二次才选中」）。按下 =
                // 明确交互意图：立即完成开动画（视觉跳终态，与命中坐标系一致），再透传本
                // 事件——首击即稳定布局，无需等第二次。关动画不适用（终止会阻断关闭收尾）。
                openAnim.stop();
                closeAnim.stop();
                alpha = 1f;
                endSnapshotMode();
                Component t = snapshotForwardTarget(e);
                if (t != null) {
                    snapshotPressTarget = t;
                    t.dispatchEvent(SwingUtilities.convertMouseEvent(this, e, t));
                    return;   // 已直达目标，不再走壳默认派发
                }
            }
            snapshotPressTarget = null;
        } else if (id == MouseEvent.MOUSE_RELEASED || id == MouseEvent.MOUSE_CLICKED) {
            if (snapshotPressTarget != null) {
                // 粘性跟随：同一按压序列的 release/click 发到 press 的目标（凑齐序列）
                snapshotPressTarget.dispatchEvent(
                        SwingUtilities.convertMouseEvent(this, e, snapshotPressTarget));
                if (id == MouseEvent.MOUSE_CLICKED) snapshotPressTarget = null;
                return;
            }
        }
        if (isSnapshotAnimating()) forwardSnapshotMouse(e);
        super.processMouseEvent(e);
    }

    /** 快照期事件透传目标解析（坐标 → content 子树最深可见组件；null = 落在阴影壳上）。 */
    private Component snapshotForwardTarget(MouseEvent e) {
        int x = e.getX() - content.getX(), y = e.getY() - content.getY();
        if (x < 0 || y < 0 || x >= content.getWidth() || y >= content.getHeight()) return null;
        return deepestVisibleEquivalent(content, x, y);
    }

    /** 快照动画期间鼠标拖动/移动事件命中透传（MOUSE_MOTION_EVENT_MASK 通路，见 processMouseEvent）。 */
    @Override
    protected void processMouseMotionEvent(MouseEvent e) {
        if (isSnapshotAnimating()) forwardSnapshotMouse(e);
        super.processMouseMotionEvent(e);
    }

    /**
     * 快照期鼠标事件转发：PRESSED/RELEASED/CLICKED（与正常派发序列一致——同目标
     * press/release 后系统会合成 CLICKED，三个都转发才对齐语义且不会双触发）+
     * ENTERED/EXITED/MOVED/DRAGGED（快照期 hover 反馈：菜单项高亮、滑块跟手等）；
     * 落在阴影壳上（content 区域之外）的按下类事件不转发；EXITED 落在 content 外、
     * 或 MOVED/DRAGGED 切到新目标时，向旧目标补发合成 EXITED，
     * 避免 hover 高亮粘滞在最后一个菜单项上。
     */
    private void forwardSnapshotMouse(MouseEvent e) {
        int id = e.getID();
        if (id != MouseEvent.MOUSE_PRESSED && id != MouseEvent.MOUSE_RELEASED
                && id != MouseEvent.MOUSE_CLICKED
                && id != MouseEvent.MOUSE_ENTERED && id != MouseEvent.MOUSE_EXITED
                && id != MouseEvent.MOUSE_MOVED && id != MouseEvent.MOUSE_DRAGGED) return;
        int x = e.getX() - content.getX(), y = e.getY() - content.getY();
        boolean insideContent = x >= 0 && y >= 0 && x < content.getWidth() && y < content.getHeight();
        if (!insideContent) {
            // 指针离开 content 区域：给最近透传过的目标补一个 EXITED，复位其 hover 态
            if (id == MouseEvent.MOUSE_EXITED && lastSnapshotHoverTarget != null) {
                lastSnapshotHoverTarget.dispatchEvent(
                        SwingUtilities.convertMouseEvent(this, e, lastSnapshotHoverTarget));
                lastSnapshotHoverTarget = null;
            }
            return;
        }
        Component target = deepestVisibleEquivalent(content, x, y);
        if (target == null) return;
        if (id == MouseEvent.MOUSE_ENTERED || id == MouseEvent.MOUSE_MOVED
                || id == MouseEvent.MOUSE_DRAGGED) {
            // 指针移到新目标：给旧目标补一个合成 EXITED，复位其 hover 态
            if (lastSnapshotHoverTarget != null && lastSnapshotHoverTarget != target) {
                MouseEvent exit = new MouseEvent(this, MouseEvent.MOUSE_EXITED, e.getWhen(),
                        e.getModifiers(), e.getX(), e.getY(), e.getClickCount(), e.isPopupTrigger());
                lastSnapshotHoverTarget.dispatchEvent(
                        SwingUtilities.convertMouseEvent(this, exit, lastSnapshotHoverTarget));
            }
            lastSnapshotHoverTarget = target;
        } else if (id == MouseEvent.MOUSE_EXITED) {
            lastSnapshotHoverTarget = null;
        }
        target.dispatchEvent(SwingUtilities.convertMouseEvent(this, e, target));
    }

    /** 快照期最近一次收到 ENTERED/MOVED/DRAGGED 透传的 content 子组件（hover 复位用）。 */
    private Component lastSnapshotHoverTarget;

    /**
     * 在 comp 子树内按"comp 可见"的假设找最深命中组件，comp 的子孙按真实可见性参与命中。
     * <p>
     * 遍历顺序（前向、首个 contains 即下钻）镜像 {@code SwingUtilities.getDeepestComponentAt}，
     * 仅去掉对 comp 自身的可见性检查——快照期唯一被隐藏的就是 content，其子孙的真实
     * 可见性保持原样，普通命中语义仍然成立（本来就隐藏的悬浮层不会被误命中）。
     */
    private static Component deepestVisibleEquivalent(Component comp, int x, int y) {
        if (!comp.contains(x, y)) return null;
        if (comp instanceof Container) {
            Component[] children = ((Container) comp).getComponents();
            for (int i = 0; i < children.length; i++) {
                Component child = children[i];
                if (child == null || !child.isVisible()) continue;
                Point loc = child.getLocation();
                Component hit = deepestVisibleEquivalent(child, x - loc.x, y - loc.y);
                if (hit != null) return hit;
            }
        }
        return comp;
    }

    /** 开动画启动：布局 → 截快照 → 内容不可见 → 纯合成淡入（原点朝宿主）。 */
    private void beginOpen(Direction d) {
        mountGen++;   // hide→show 竞态守卫：新挂载使此前 hide 的收尾回调失效
        snapshotOpening = true;   // 快照态方向=开（PRESSED 跳终态的适用域，见字段注释）
        // registerGlobal 过的弹层重新展示时再入栈：hidePopup/show 前置关闭会把条目
        // 摘掉，不重入栈则「栈=存活弹层」失真。三条 show 路径（坐标/方向/外部承载）
        // 均经此处，收口一点。
        if (globalRegistered && !globalStack.contains(this)) globalStack.add(this);
        Runnable after = afterOpen;
        afterOpen = null;   // 单次消费：动画被关闭打断则不触发
        float[] o = originFor(d);
        originX = o[0]; originY = o[1];
        validate();
        alpha = 1f; // 快照必须烘焙满透明度背景（content 背景按当时 alpha 绘制）
        captureSnapshot();
        if (snapshot == null) {
            content.setVisible(true); alpha = 1f; repaint();
            if (after != null) after.run();   // 动画禁用/快照缺失：同步触发
            return;
        }
        content.setVisible(false);
        alpha = 0f;
        repaint();
        openAnim.go(0f, 1f, new Runnable() { public void run() { endSnapshotMode(); if (after != null) after.run(); } });
    }

    /** 展开完成回调（单次消费，见 {@link #setAfterOpen}）。 */
    private Runnable afterOpen;

    /**
     * 撤销进行中的关闭淡出（2026-11-30 用户实测修复）：hide→show 竞态的第二形态——
     * 调用方（如自动补全的删旧+插新事件对）在关闭淡出未完成时又刷新出非空候选，
     * 若放任 closeAnim 走完，收尾回调会把弹层整体摘除（弹层闪断）。挂载未拆除时停掉
     * closeAnim 并恢复 alpha/内容可见；已摘除（getParent()==null）则无操作——真重开走 show。
     */
    public void cancelClose() {
        if (getParent() == null) return;
        closeAnim.stop();
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        content.setVisible(true);
        alpha = 1f;
        repaint();
    }

    /** 挂载代际（2026-11-30 用户实测修复）：每次 show/beginOpen 递增——hide 的收尾回调
     *  比对代际，代际已变（hide→show 竞态中新 show 已重挂）则跳过旧挂载点的摘除/清理，
     *  防止陈旧回调拆掉新挂载。 */
    private int mountGen;

    /**
     * 登记展开完成回调（2026-11-28）：入场快照期 content 被临时置为不可见——其间对内容里的组件
     * {@code requestFocusInWindow()} 会被 JDK 以「递归不可见」拒绝。需要弹层展开后把焦点送进内容的
     * 调用方（如树形选择可筛选模式）应在 {@code show} 之前登记本回调。单次消费：动画被关闭打断
     * 不触发；动画禁用或未产生快照时在 {@code show} 内同步触发。
     *
     * @param r 展开完成后的回调（null = 取消已登记回调）
     */
    public void setAfterOpen(Runnable r) { afterOpen = r; }

    /** 壳绘制：阴影贴图 + 快照期纯淡入（恒定原尺寸，2026-11-30 裁定去缩放）；正常期 content 自绘。 */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 2 * SHADOW_PAD, h = getHeight() - 2 * SHADOW_PAD;
        if (w <= 0 || h <= 0) { g2.dispose(); return; }
        g2.drawImage(PopupShadow.get(w, h, 8), 0, 0, null);
        if (snapshot != null) {
            // 2026-11-30 用户裁定（D5）：文字弹层文字应直接呈现终态——原快照从 96% 长到 100%
            //（dw/dh = w*s），含文字的弹层（tooltip/菜单/下拉等）每帧都在缩放/形变文字（实测
            // 文字 bbox 从 203 涨到 208、左缘漂移），改为恒定原尺寸纯淡入（Element Plus 同款
            // el-fade-in-linear 观感；开/关两向统一、快照命中透传等机制不变）
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha))));
            g2.drawImage(snapshot, SHADOW_PAD, SHADOW_PAD, w, h, null);
        }
        g2.dispose();
    }

    /**
     * 设置弹层关闭后的回调。
     *
     * @param r 关闭回调，可为 null
     */
    public void setDismissListener(Runnable r) { dismissListener = r; }

    /**
     * 是否在弹层外部按下时自动关闭。默认 true。
     * Toast 一类靠计时器自行消失的浮层应设为 false，否则任何一次点击都会把它打掉，
     * 且绕过 hideWithAnimation 的簿记回调，导致调用方的开启列表出现僵尸条目。
     *
     * @param b true 表示在弹层外部按下时自动关闭，false 表示关闭该行为
     */
    public void setDismissOnOutsideClick(boolean b) { dismissOnOutsideClick = b; }

    /**
     * 幂等地挂回全局按下监听。
     * hidePopup 会摘掉监听，若不在每次展示时重挂，弹层第二次展示后就再也无法点击外部关闭。
     * 先摘再挂，避免重复注册导致回调多次触发。
     */
    private void ensureDismissListenerRegistered() {
        Toolkit tk = Toolkit.getDefaultToolkit();
        tk.removeAWTEventListener(awtDismissListener);
        // Esc 关闭并入同一监听生命周期：KEY_EVENT_MASK 与 MOUSE 同挂同摘（惰性注册）
        tk.addAWTEventListener(awtDismissListener, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
    }

    /**
     * 可见性入口路由：false → hidePopup()（含淡出）；true 抛 {@link UnsupportedOperationException}——
     * 弹层显示需要锚点与定位参数，请使用 {@code show(invoker, x, y)} / {@code show(invoker, dir)}。
     */
    @Override
    public void setVisible(boolean v) {
        if (!v) { hidePopup(); return; }
        throw new UnsupportedOperationException(
                "AnimatedPopup.setVisible(true) 不受支持——弹层显示需要锚点与定位参数，请使用 show(...)");
    }

    /**
     * 豁免「上下文变化 dismiss」（expiryMs 毫秒时间窗，窗内全部放行非单次），触发时把弹层
     * 重锚到宿主正下方 (0, 新高)。用于内容驱动的良性增高——如多选 AstSelect 用户在弹层上
     * 点选、标签换行撑高选择框：弹层应跟随下移而非关闭。增高引发的重排链条包含组件自身
     * resize、祖先 resize 与滚动视口 extent 变化，故豁免在 dismiss 公共出口统一拦截（2026-10-04
     * 修正：此前只拦 componentResized，真实滚动页面经 viewport 事件仍会关闭——固定窗口自检
     * 场景走不到该路径而漏测）。过期后移动/滚动/窗口缩放等照常关闭。
     *
     * @param expiryMs 豁免有效期（毫秒），从调用时刻起算
     */
    public void suppressNextInvokerResizeRelocate(long expiryMs) {
        invokerResizeSuppressUntil = System.currentTimeMillis() + expiryMs;
    }

    /**
     * 在指定坐标位置显示弹层（完整参数语义见上方「在指定坐标位置显示弹层」注释块）：
     * 先静默关闭已有实例，坐标换算到窗口分层窗格（含阴影外扩补偿）后按 assignedLayer
     * 入层，挂全局关闭监听并播放入场动画；宿主窗口非 RootPaneContainer 时静默忽略。
     *
     * @param invoker 宿主组件
     * @param x       相对于宿主的 x 坐标
     * @param y       相对于宿主的 y 坐标
     */
    /**
     * 在指定坐标位置显示弹层。
     * <p>
     * 坐标相对于宿主组件，会自动转换为分层面板坐标。
     * 显示前会先关闭已有弹层，并安装上下文监听器。
     *
     * @param invoker 宿主组件
     * @param x       相对于宿主的 x 坐标
     * @param y       相对于宿主的 y 坐标
     */
    public void show(Component invoker, int x, int y) {
        // 先 hide 再覆盖 invoker（2026-10-05 全面审查修复）：hidePopup 内的
        // uninstallContextWatchers 用 this.invoker 摘监听——先覆盖再 hide 会用
        // 新 invoker 去 remove 旧 invoker 上的监听器（永远摘不掉，泄漏 +
        // 旧 invoker 一动就误关新弹层）
        hidePopup();
        this.invoker = invoker;
        anchorByDirection = false;
        anchorX = x;
        anchorY = y;
        Window w = SwingUtilities.getWindowAncestor(invoker);
        if (!(w instanceof RootPaneContainer)) return;
        // 模态宿主感知（2026-11-04 反馈修复）：模态 glass pane 激活时 layered pane
        // 整体被压——弹层改挂 glass pane（详见 mountHost）
        Container host = mountHost((RootPaneContainer) w);
        Point p = SwingUtilities.convertPoint(invoker, x, y, host);
        Dimension size = getPreferredSize();
        setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, size.width, size.height);
        if (host instanceof JLayeredPane) {
            ((JLayeredPane) host).add(this, layerZ.get(assignedLayer));   // 真实层值（assignedLayer 默认 POPUP=POPUP_LAYER，行为不变）
        } else {
            host.add(this);   // glass pane（null 布局模态卡容器）：后加者在模态卡之上
        }
        if (host instanceof JComponent) ((JComponent) host).repaint(getBounds());
        ensureDismissListenerRegistered();
        installContextWatchers();
        beginOpen(null);
    }

    /**
     * 更新坐标锚点（2026-11-28，坐标模式专用）：已展示时按新锚点立即重定位——换算口径与
     * {@link #relayout()} 的坐标分支一致（宿主→挂载面相对换算，重算首选尺寸），不重播入场动画；
     * 未展示时只记录，下次 {@link #show(Component, int, int)} 仍以调用方传入坐标为准。
     * <p>用途：锚点需跟随输入位置的弹层（提及输入候选层贴光标行）在已展开时随每次按键重锚。
     * 方向模式的锚点由宿主矩形推导，本调用对其无效果。
     *
     * @param x 相对宿主的 x 坐标（弹层可见内容区左上角）
     * @param y 相对宿主的 y 坐标（弹层可见内容区左上角）
     */
    public void setAnchor(int x, int y) {
        anchorX = x;
        anchorY = y;
        if (anchorByDirection || getParent() == null) return;
        relayout();
    }

    /**
     * 测量弹层当前首选尺寸（含阴影外扩，与 {@link #show(Component, int, int)} 固化 bounds、
     * {@link #relayout()} 重排同一口径）：快照动画期内容被临时隐藏，Swing 的首选尺寸计算会跳过
     * 不可见子组件、只量到 2×SHADOW_PAD 的空壳——这里先临时恢复可见再测量，量完还原隐藏态。
     * 调用方在弹层已展开期间按内容尺寸做定位决策（如提及输入候选层的翻转 / 水平夹取）时使用。
     *
     * @return 弹层首选尺寸
     */
    public Dimension measuredPreferredSize() {
        boolean snapshotHidesContent = snapshot != null && !content.isVisible();
        if (snapshotHidesContent) content.setVisible(true);
        try {
            return getPreferredSize();
        } finally {
            if (snapshotHidesContent) content.setVisible(false);
        }
    }

    /**
     * 弹层挂载面决策（2026-11-04 反馈修复）：宿主 root pane 的 glass pane 是库内
     * {@link GlassPane} 且为模态宿主（{@link GlassPane#isHostForModal()}——可见且
     * 挂有模态卡）→ 返回 glass pane——glass pane 结构上整体盖在 layered pane 之上，
     * 挂 layered pane 的弹层在 Dialog/Drawer/MessageBox 内会被模态卡遮挡（用户实证：
     * dialog 内颜色面板被压），改挂 glass pane 后卡之后加入即更高 z；AstLoading 纯
     * 遮罩无卡（isHostForModal 判「有卡」排除）不升——遮罩语义就是压住一切。
     * 否则返回 layered pane（非模态场景零改动）。坐标/宿主矩形按本容器口径换算
     * （glass pane 与 layered pane 同为整窗覆盖，几何等价）。
     */
    static Container mountHost(RootPaneContainer rpc) {
        Component gp = rpc.getRootPane().getGlassPane();
        if (gp instanceof GlassPane && ((GlassPane) gp).isHostForModal()) {
            return (Container) gp;
        }
        return rpc.getLayeredPane();
    }

    /**
     * 内容尺寸变化后按原锚点重新定界（重算首选尺寸 + 重新定位，不重播入场动画）。
     * <p>
     * 为什么需要：{@link #show} 只在展示那一刻把 {@code getPreferredSize()} 固化成窗口 bounds
     * （弹层是分层窗格里的绝对定位组件，不参与上层布局），之后调用方（如级联选择器新增一列）
     * 即使改了内容首选尺寸，窗口 bounds 也不会变，新增内容被压缩/截断。
     * <p>
     * 语义边界：
     * <ul>
     *   <li>锚点沿用最近一次 show 的规格 —— 坐标模式用 (x, y) 做宿主→分层窗格的相对换算
     *       （宿主是否在屏上不影响）；方向模式用原方向重跑 {@link PopupPositioner}
     *       （屏幕边界约束随之重算），宿主已不可见时无法取屏幕坐标，直接忽略本次重排；</li>
     *   <li>不碰开/关动画：不在快照模式（动画已结束）时只做布局与重绘；在动画进行中
     *       （快照驱动）时按新尺寸重焙快照，并把快照缩放原点更新为新方向，避免用旧尺寸的
     *       画面被拉伸；</li>
     *   <li>未展示（{@link #getParent()} 为 null）或已不在原分层窗格时静默返回。</li>
     * </ul>
     *
     * @see #show(Component, int, int)
     * @see #show(Component, Direction)
     */
    public void relayout() {
        if (invoker == null || getParent() == null) return;
        boolean snapshotHidesContent = snapshot != null && !content.isVisible();
        if (snapshotHidesContent) content.setVisible(true);
        Dimension size = getPreferredSize();
        if (externalWindow != null) {
            // 外部承载模式：没有宿主分层窗格坐标基准，屏幕约束重定位 + 独立窗口跟随
            if (anchorByDirection) {
                if (!invoker.isShowing()) { restoreSnapshotHide(snapshotHidesContent); return; }
                Rectangle inv = new Rectangle(invoker.getLocationOnScreen(), invoker.getSize());
                PopupPositioner.Result r = new PopupPositioner(size, screenBoundsFor(invoker)).calc(inv, anchorDir);
                externalWindow.setBounds(r.location.x - SHADOW_PAD, r.location.y - SHADOW_PAD,
                        size.width, size.height);
                if (snapshot != null) { // 动画进行中：缩放原点跟随实际方向
                    float[] o = originFor(r.actualDirection);
                    originX = o[0];
                    originY = o[1];
                }
            } else {
                externalWindow.setSize(size);
            }
            setBounds(0, 0, size.width, size.height);
            if (snapshot != null) {
                float keep = alpha;
                alpha = 1f;
                validate();
                captureSnapshot();
                alpha = keep;
            } else {
                validate();
            }
            restoreSnapshotHide(snapshotHidesContent);
            externalWindow.repaint();
            return;
        }
        Window w = SwingUtilities.getWindowAncestor(invoker);
        if (!(w instanceof RootPaneContainer)) { restoreSnapshotHide(snapshotHidesContent); return; }
        // 挂载面泛化（2026-11-04 模态宿主）：与 show 同口径取承载面（模态 glass pane
        // 或 layered pane）——重排的坐标基准须与挂载时一致
        Container hostPane = mountHost((RootPaneContainer) w);
        if (hostPane != getParent()) { restoreSnapshotHide(snapshotHidesContent); return; } // 已不在原挂载面：坐标基准不再成立，宁可不重排
        // 快照动画期间 content 被临时置为不可见，而 Swing 的首选尺寸计算与布局（BorderLayout）
        // 都会跳过不可见子组件 —— 不临时恢复可见，测量只会得到 2×SHADOW_PAD 的空壳（曾把动画中
        // 的级联弹层缩成 16x16），布局也不会把 content 铺到新 bounds。整个重排区间保持可见，
        // 结束再还原隐藏；期间在 EDT 上同步执行，无中间重绘，动画画的是快照而非 content，视觉不受影响。
        Point p;
        if (anchorByDirection) {
            if (!invoker.isShowing()) { restoreSnapshotHide(snapshotHidesContent); return; } // 方向模式要取屏幕坐标，宿主不可见时无从计算
            // 与 show(方向) 同约束面（挂载面）：重排后的位置不越窗口边缘，不被窗口裁剪
            Rectangle inv = new Rectangle(invoker.getLocationOnScreen(), invoker.getSize());
            PopupPositioner.Result r = positionWithin(size, inv, anchorDir, hostBounds(hostPane));
            p = new Point(r.location);
            SwingUtilities.convertPointFromScreen(p, hostPane);
            if (snapshot != null) { // 动画进行中：缩放原点跟随实际方向
                float[] o = originFor(r.actualDirection);
                originX = o[0];
                originY = o[1];
            }
        } else {
            // 坐标模式只用到宿主-挂载面的相对换算，宿主是否在屏上不影响结果
            p = SwingUtilities.convertPoint(invoker, anchorX, anchorY, hostPane);
        }
        Rectangle old = getBounds();
        setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, size.width, size.height);
        if (snapshot != null) {
            // 快照必须烘满脸不透明度背景（content 背景按当时 alpha 绘制），否则 paintComponent
            // 的合成会再乘一次 alpha 导致弹层发灰；烘完恢复当前进度，动画视觉不中断。
            // （content 在方法开头已临时恢复可见，validate 才能把它布局到新 bounds。）
            float keep = alpha;
            alpha = 1f;
            validate();
            captureSnapshot();
            alpha = keep;
        } else {
            validate();
        }
        restoreSnapshotHide(snapshotHidesContent); // 还原快照模式的隐藏态
        Rectangle dirty = old.union(getBounds());
        if (hostPane instanceof JComponent) {
            ((JComponent) hostPane).repaint(dirty.x, dirty.y, dirty.width, dirty.height);
        }
    }

    /** relayout 的快照隐藏态还原（批 C 修复）：方法开头为测量/布局临时恢复可见的
     *  content，在<b>所有</b>出口（含四条早退路径）前必须还原隐藏，否则快照动画
     *  结束后 content 仍可见、与快照叠加绘制出现重影。非快照模式（入参 false）无操作。 */
    private void restoreSnapshotHide(boolean snapshotHidesContent) {
        if (snapshotHidesContent) content.setVisible(false);
    }

    /** 宿主所在屏幕的边界（位置计算用）。多显示器：按组件屏幕坐标命中屏幕取；
     *  组件未知或未显示时退回主屏（单屏环境与旧行为逐位一致）。
     *  公开给需要自行做「下方放不下翻上方」判断的坐标模式调用方（如提及输入候选层）。 */
    public static Rectangle screenBoundsFor(Component host) {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Point p = (host != null && host.isShowing()) ? host.getLocationOnScreen() : null;
        for (GraphicsDevice gd : ge.getScreenDevices()) {
            Rectangle b = gd.getDefaultConfiguration().getBounds();
            if (p != null && b.contains(p)) return b;
        }
        return ge.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
    }

    /** 立即关闭弹层：停止所有动画和定时器，从父容器移除，卸载上下文监听。 */
    private void hidePopup() {
        // 调试输出由日志阈值控制（-Dswing.element.log.level=debug）；这条要现取调用栈，低于阈值就不构造
        if (LOG.isDebugEnabled() && getParent() != null) {
            LOG.debug("[AC-UNMOUNT] hidePopup called while mounted", new Exception());
        }

        unregisterGlobal();   // 关闭路径统一出栈：不残留僵尸条目（globalRegistered 标志保留）
        openAnim.stop();
        closeAnim.stop();
        alpha = 1f; // 复位透明度，避免残留中间值影响下次 show 的快照烘焙
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        lastSnapshotHoverTarget = null;
        if (!content.isVisible()) content.setVisible(true);
        if (getParent() == null) {
            // 惰性注册配套：未展示过则监听本就不在（remove 未注册者是无害 no-op）；
            // 外部窗口已被他处拆除等早退路径在此兜底摘除，Toolkit 不残留强引用。
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
            teardownExternalWindow();
            return;
        }
        uninstallContextWatchers();
        Container parent = getParent();
        Rectangle r = getBounds();
        parent.remove(this);
        parent.repaint(r.x, r.y, r.width, r.height);
        Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
        teardownExternalWindow();
        // 淡出动画被本次 hidePopup 打断（closeAnim 已被上方 stop 清掉 onComplete）时，
        // hideWithAnimation 暂存的 afterHidden 在此兜底执行，避免回调永久丢失
        Runnable cb = pendingAfterHidden;
        pendingAfterHidden = null;
        if (cb != null) cb.run();
    }

    /**
     * 挂上"宿主移动/缩放"和"祖先 JScrollPane 滚动"监听。
     * <p>
     * 触发时一律关闭弹层（与 Element Plus 行为一致），不做复杂重定位 —
     * 重定位在多层滚动/窗口缩放下极易出现抖动，且方向键导航时体验割裂。
     */
    private void installContextWatchers() {
        if (invoker == null) return;
        invokerMoveListener = new ComponentListener() {
            /** 宿主缩放 → 上下文关闭（良性豁免期外）。 */
            public void componentResized(ComponentEvent e) { dismissForContextChange(); }
            /** 宿主移动 → 上下文关闭。 */
            public void componentMoved(ComponentEvent e)   { dismissForContextChange(); }
            /** 宿主重显：与弹层联动无意义，忽略（避免误关）。 */
            public void componentShown(ComponentEvent e)   { }
            /** 宿主隐藏 → 上下文关闭（弹层失去参照）。 */
            public void componentHidden(ComponentEvent e)   { dismissForContextChange(); }
        };
        invoker.addComponentListener(invokerMoveListener);

        // 沿祖先链找到最近的 JScrollPane，挂 viewport ChangeListener
        JScrollPane sp = findAncestorScrollPane(invoker);
        if (sp != null) {
            JViewport vp = sp.getViewport();
            if (vp != null) {
                watchedViewport = vp;
                viewportChangeListener = new ChangeListener() {
                    /** 所在滚动窗格 viewport 滚动/变化 → 上下文关闭（弹层随滚动脱钩）。 */
                    public void stateChanged(javax.swing.event.ChangeEvent e) {
                        dismissForContextChange();
                    }
                };
                vp.addChangeListener(viewportChangeListener);
            }
        }

        // 祖先容器变化（如被重新布局）也可能拖动弹层
        invokerHierarchyListener = new HierarchyListener() {
            /** 宿祖先链变化（父换/祖先移动/缩放）→ 上下文关闭（原 viewport 可能已失效）。 */
            public void hierarchyChanged(HierarchyEvent e) {
                long flags = HierarchyEvent.PARENT_CHANGED | HierarchyEvent.ANCESTOR_MOVED
                        | HierarchyEvent.ANCESTOR_RESIZED;
                if ((e.getChangeFlags() & flags) != 0) {
                    // 祖先变了，原 viewport 可能失效，不重挂监听，直接关闭
                    dismissForContextChange();
                }
            }
        };
        invoker.addHierarchyListener(invokerHierarchyListener);
    }

    /** 上下文变化时（宿主移动/滚动/缩放）关闭弹层并触发 dismissListener。 */
    private void dismissForContextChange() {
        if (getParent() == null) return;
        // 良性豁免统一出口：宿主内容增高引发的重排链条上，除组件自身 componentResized 外
        // 还会派生 viewport extent 变化与 ANCESTOR_RESIZED（真实滚动页面场景实测——固定
        // 窗口无 scroll 的场景只走前者，故此前仅拦 componentResized 在自检里通过而实机
        // 关闭）。豁免期内一律视为良性：吞掉本次关闭并重锚到宿主正下方。
        if (System.currentTimeMillis() < invokerResizeSuppressUntil) {
            // 不做一次性消费：宿主内容增高引发的重排链条派生「一连串」上下文事件
            // （invoker 自身 resize → 所在页面 view resize → viewport extent/state →
            // ANCESTOR_RESIZED…），单次消费会被链首吃掉、链尾仍关闭（demo 实测栈：
            // JViewport$ViewListener.componentResized → fireStateChanged → 本方法）。
            // 时间窗内全部放行并按宿主最新 bounds 重锚；窗过期自然恢复「一律关闭」。
            if (invoker != null && !anchorByDirection) {
                anchorX = 0;
                anchorY = invoker.getHeight();
                relayout();
            }
            return;
        }
        if (insideAwtTeardown()) {
            // D13 修复（2026-10-26）：宿主窗口 dispose 等 removeNotify 级联中，父容器正迭代
            // children——此刻同步 parent.remove 会打断该迭代（实测 Container.removeNotify 抛
            // IndexOutOfBounds: Index 1, Size 1，弹层开着直接关窗即触发）。随宿主拆除的弹层
            // 无需视觉收尾与 dismissListener 副作用：仅静默清理全局监听（防 Toolkit 强引用
            // 残留），不动组件树（窗口整体消亡）；上下文监听随 invoker 一并拆除前的最后一次
            // 摘除为幂等 no-op 保障。
            hidePopupOnTeardown();
            return;
        }
        hidePopup();
        if (dismissListener != null) dismissListener.run();
    }

    /**
     * 当前调用栈是否处于 AWT/Swing 的 removeNotify 拆除级联中（窗口 dispose / 容器整树拆除）。
     * <p>D13 判别器：级联中的特征是栈上存在 {@code java.awt.*}/{@code javax.swing.*} 的
     * removeNotify 帧；运行期 dismiss（滚动/移动/缩放/重挂——ComponentEvent 或层次事件直调）
     * 的栈上没有它，行为逐字不变（整体推迟一拍的方案会挂 AnimatedPopup 自检的同步时序，
     * 已试验并放弃——见 decision-log D13）。仅 dismiss 路径调用（用户交互级频度），栈遍历
     * 开销可忽略。</p>
     *
     * @return true 表示处于拆除级联中
     */
    /** M7：removeNotify 级联中快速标志（栈遍历只在标志未定时执行一次）。 */
    private static boolean inTeardownCascade = false;

    private static boolean insideAwtTeardown() {
        if (inTeardownCascade) return true;   // M7 快速路径：已在级联中，跳过栈遍历
        StackTraceElement[] st = Thread.currentThread().getStackTrace();
        for (int i = 2; i < st.length; i++) {
            StackTraceElement e = st[i];
            if ("removeNotify".equals(e.getMethodName())) {
                String c = e.getClassName();
                if (c.startsWith("java.awt.") || c.startsWith("javax.swing.")) return true;
            }
        }
        return false;
    }

    /** 拆除级联中的静默收尾（D13）：停动画/清快照、全局监听出栈、摘上下文监听——不做任何组件树变更。 */
    private void hidePopupOnTeardown() {
        unregisterGlobal();
        openAnim.stop();
        closeAnim.stop();
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        lastSnapshotHoverTarget = null;
        Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
        uninstallContextWatchers();
    }

    /** 卸载宿主和 viewport 上的上下文监听器，避免内存泄漏。 */
    private void uninstallContextWatchers() {
        if (invoker != null) {
            if (invokerMoveListener != null) {
                invoker.removeComponentListener(invokerMoveListener);
                invokerMoveListener = null;
            }
            if (invokerHierarchyListener != null) {
                invoker.removeHierarchyListener(invokerHierarchyListener);
                invokerHierarchyListener = null;
            }
        }
        if (watchedViewport != null && viewportChangeListener != null) {
            watchedViewport.removeChangeListener(viewportChangeListener);
            watchedViewport = null;
            viewportChangeListener = null;
        }
    }

    /**
     * 沿祖先链查找最近的 JScrollPane。
     *
     * @param c 起始组件
     * @return 最近的 JScrollPane 祖先，未找到返回 null
     */
    private static JScrollPane findAncestorScrollPane(Component c) {
        Container p = c.getParent();
        while (p != null) {
            if (p instanceof JScrollPane) return (JScrollPane) p;
            p = p.getParent();
        }
        return null;
    }

    /**
     * 相对于宿主组件按指定方向显示弹层。
     * <p>
     * 使用 {@link PopupPositioner} 计算弹层位置，自动处理边界约束。约束面分两级：
     * <ul>
     *   <li>宿主窗口放得下弹层：约束面 = 宿主 {@link JLayeredPane} 的屏幕矩形 ——
     *       弹层挂在该分层窗格内，越出其 bounds 即被窗口边缘裁剪（「窗口缩小后日历
     *       被裁掉」的根因），故定位一律约束在窗口内：首选方向放不下按既有回退链
     *       （对侧 → 垂直方向）翻转，仍放不下则贴边钳制，硬保证弹层 bounds ⊆ 窗口
     *       bounds（弹层含阴影整体完整可见）；</li>
     *   <li>宿主窗口比弹层还小：窗口内任何位置都无法完整显示，回退为独立无框
     *       {@link JWindow} 承载（屏幕坐标定位，不受宿主边界裁剪；宿主移动/缩放时
     *       自动关闭弹层并释放回退窗口）。</li>
     * </ul>
     *
     * @param invoker 宿主组件
     * @param dir     弹出方向
     */
    public void show(Component invoker, Direction dir) {
        // 先 hide 再覆盖 invoker（同 show(x,y) 二审修复：show(dir) 上轮漏改——旧序摘错宿主监听器）
        hidePopup();
        this.invoker = invoker;
        anchorByDirection = true;
        anchorDir = dir;
        Window w = SwingUtilities.getWindowAncestor(invoker);
        if (!(w instanceof RootPaneContainer)) return;
        // 模态宿主感知（2026-11-04 反馈修复）：模态 glass pane 激活时 layered pane
        // 整体被压——弹层改挂 glass pane（详见 mountHost）
        Container hostPane = mountHost((RootPaneContainer) w);
        Dimension size = getPreferredSize();
        Rectangle inv = new Rectangle(invoker.getLocationOnScreen(), invoker.getSize());
        Rectangle host = hostBounds(hostPane);
        if (host.width <= 0 || host.height <= 0) host = screenBoundsFor(invoker); // 宿主面未定界的极端兜底，退回屏幕约束
        if (size.width <= host.width && size.height <= host.height) {
            // 窗口内放得下：约束在窗口内定位（不越窗口边缘 ⇒ 不被裁剪）
            PopupPositioner.Result r = positionWithin(size, inv, dir, host);
            Point p = new Point(r.location);
            SwingUtilities.convertPointFromScreen(p, hostPane);
            setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, size.width, size.height);
            if (hostPane instanceof JLayeredPane) {
                ((JLayeredPane) hostPane).add(this, layerZ.get(assignedLayer));   // 真实层值（审核 F8：原当层内 position 用）
            } else {
                hostPane.add(this);   // glass pane（null 布局模态卡容器）：后加者在模态卡之上
            }
            if (hostPane instanceof JComponent) ((JComponent) hostPane).repaint(getBounds());
            ensureDismissListenerRegistered();
            installContextWatchers();
            beginOpen(r.actualDirection);
            return;
        }
        // 窗口比弹层还小：独立无框窗口承载，屏幕约束定位（弹层完整可见的最后保障）
        showExternal(w, size, inv, dir);
    }

    /** 宿主挂载面的屏幕矩形：弹层（挂在该面内）不被窗口裁剪的约束面。
     *  （2026-11-04：layered pane → 泛化为挂载面 Container——glass pane 与其同为整窗覆盖） */
    private static Rectangle hostBounds(Container host) {
        Point p = host.getLocationOnScreen();
        return new Rectangle(p, host.getSize());
    }

    /**
     * 窗口内定位：以宿主分层窗格屏幕矩形为约束面跑 {@link PopupPositioner}
     * （翻转/回退链与屏幕语义一致），再做最终安全钳制 —— MARGIN 在窗口内放不下时
     * 宁可贴边也不越过窗口边缘，硬保证弹层整体落在窗口内（「日历主体可见」的保证方式：
     * 弹层含阴影 pad 整体 ⊆ 分层窗格 bounds，弹层内容是日历主体，故日历主体必然完整可见）。
     */
    private static PopupPositioner.Result positionWithin(Dimension size, Rectangle invokerRect,
                                                         Direction dir, Rectangle host) {
        PopupPositioner.Result r = new PopupPositioner(size, host).calc(invokerRect, dir);
        int x = Math.max(host.x, Math.min(r.location.x, host.x + host.width - size.width));
        int y = Math.max(host.y, Math.min(r.location.y, host.y + host.height - size.height));
        return new PopupPositioner.Result(new Point(x, y), r.actualDirection);
    }

    /**
     * 以独立无框窗口承载弹层（宿主窗口放不下弹层时的回退路径）。
     * <p>
     * 位置用屏幕坐标（PopupPositioner 屏幕约束），不受宿主窗口边界裁剪；窗口不可聚焦
     * （不抢宿主焦点），支持逐像素透明时阴影圆角不留白底（同 {@link ScreenLayer} 惯例）。
     * 宿主窗口移动/缩放即关闭弹层并释放本窗口——独立窗口不随宿主联动，停留即脱钩，
     * 与「宿主变化即关」语义一致。
     */
    private void showExternal(Window owner, Dimension size, Rectangle invokerRect, Direction dir) {
        PopupPositioner.Result r = new PopupPositioner(size, screenBoundsFor(owner)).calc(invokerRect, dir);
        final JWindow win = new JWindow(owner);
        win.setFocusableWindowState(false);
        win.getContentPane().setLayout(null);
        if (ScreenLayer.supportsPerPixelTransparency()) {
            win.setBackground(new Color(0, 0, 0, 0));
            JComponent cp = (JComponent) win.getContentPane();
            cp.setOpaque(false);
            cp.setBackground(new Color(0, 0, 0, 0));
        } else {
            win.setBackground(Color.WHITE);
        }
        externalWindow = win;
        externalOwner = owner;
        win.getContentPane().add(this);
        setBounds(0, 0, size.width, size.height);
        win.setBounds(r.location.x - SHADOW_PAD, r.location.y - SHADOW_PAD, size.width, size.height);
        externalOwnerListener = new ComponentAdapter() {
            @Override public void componentMoved(ComponentEvent e) { dismissForContextChange(); }
            @Override public void componentResized(ComponentEvent e) { dismissForContextChange(); }
        };
        owner.addComponentListener(externalOwnerListener);
        win.setVisible(true);
        try { win.toFront(); } catch (Throwable ignore) { }
        ensureDismissListenerRegistered();
        installContextWatchers();
        beginOpen(r.actualDirection);
    }

    /**
     * 释放外部承载窗口（幂等）：摘 owner 上的移动/缩放监听、把弹层从窗口移除、dispose 窗口。
     * 所有关闭路径（{@link #hidePopup} / {@link #hideWithAnimation} 完成回调）都必须经过这里，
     * 否则残留的 owned window 会让 AWT 线程挂住 JVM。
     */
    private void teardownExternalWindow() {
        if (externalOwner != null && externalOwnerListener != null) {
            externalOwner.removeComponentListener(externalOwnerListener);
        }
        externalOwnerListener = null;
        externalOwner = null;
        JWindow win = externalWindow;
        externalWindow = null;
        if (win == null) return;
        win.getContentPane().remove(this);
        win.setVisible(false);
        win.dispose();
    }

    /**
     * 带淡出动画关闭弹层。
     * <p>
     * 动画结束后从父容器移除弹层，并执行 {@code afterHidden} 回调。
     * 如果弹层当前未显示，则直接执行回调。
     * 淡出被外部关闭（hidePopup）打断时回调仍会执行（兜底）。
     *
     * @param afterHidden 弹层完全隐藏后的回调，可为 null
     */
    public void hideWithAnimation(final Runnable afterHidden) {
        afterOpen = null;   // 评审 Nit-7：未消费的展开完成回调随显式关闭作废，不挂到下一次无关 show（hidePopup 是 show 的前置步骤，不能在此清）
        if (getParent() == null) { if (afterHidden != null) afterHidden.run(); return; }
        snapshotOpening = false;   // 快照态方向=关（PRESSED 不终止——见字段注释）
        unregisterGlobal();
        openAnim.stop();
        closeAnim.stop();
        alpha = 1f;
        final Container parent = getParent();
        final Rectangle r = getBounds();
        final int gen = mountGen;   // 挂载代际捕获（hide→show 竞态守卫）
        validate();
        captureSnapshot();
        content.setVisible(false);
        // 双触发防覆盖（审核 F7）：连续两次 hideWithAnimation 的回调链式执行，
        // 第二次不再吞掉第一次的 afterHidden（与 hidePopup 的取后置空兜底语义一致）
        final Runnable prevPending = pendingAfterHidden;
        pendingAfterHidden = (prevPending == null || prevPending == afterHidden) ? afterHidden
                : new Runnable() { public void run() {
                    prevPending.run();
                    if (afterHidden != null) afterHidden.run();
                }};
        repaint();
        closeAnim.go(0f, 1f, new Runnable() { public void run() {
            // 2026-11-30 用户实测守卫：hide 期间 show 重挂（mountGen 已变）→ 本回调整体作废：
            // 不冲快照/不摘除/不卸监听（那会拆掉新挂载），仅作废旧回调
            if (gen != mountGen) { Runnable cb = pendingAfterHidden; pendingAfterHidden = null;
                if (cb != null) cb.run(); return; }
            if (snapshot != null) { snapshot.flush(); snapshot = null; }
            lastSnapshotHoverTarget = null;
            content.setVisible(true);
            parent.remove(AnimatedPopup.this);
            parent.repaint(r.x, r.y, r.width, r.height);
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
            uninstallContextWatchers();
            teardownExternalWindow();
            // 先取局部引用再置空，防重入导致回调执行两次
            Runnable cb = pendingAfterHidden;
            pendingAfterHidden = null;
            if (cb != null) cb.run();
        }});
    }

    /**
     * 将弹层注册到全局栈并分配层级。
     * <p>
     * 注册后的弹层在显示时会使用指定层级的 z-order。
     *
     * @param p     弹层实例
     * @param layer 弹层层级
     */
    public static void registerGlobal(AnimatedPopup p, PopupLayer layer) {
        p.assignedLayer = layer;
        p.globalRegistered = true;
        // 懒入栈（批二十一复审）：构造期即入静态强引用栈会把从未展开过的实例连同宿主 UI 树
        // 永久钉死不可 GC（DatePicker/Cascader/TreeSelect/Dropdown/ContextMenu/Notification/Gantt
        // 均构造期注册——AstPopover 早已自证此坑改懒注册）。首次真正 show 时经 beginOpen 的
        // 再入栈逻辑落栈，hide 关闭路径照旧出栈，「栈=存活弹层」语义不变。
    }

    /**
     * 从全局栈摘除（hidePopup / hideWithAnimation 所有关闭路径统一收口，幂等）。
     * {@code globalRegistered} 标志保留——重新 show 时经 {@link #beginOpen} 再入栈。
     */
    private void unregisterGlobal() {
        globalStack.remove(this);
    }

    /**
     * 自检：验证弹层在宿主移动、viewport 滚动、窗口缩放时自动关闭，且监听器无泄漏；
     * 另覆盖 {@link #relayout()} 的两种锚点模式（bounds 跟随首选尺寸、位置不漂移、
     * 不重播入场动画、幂等、未展示时空操作），以及快照动画期间按在弹层 bounds 内
     * 不误关、按在弹层外正常关闭（外部点击判定）。
     * 仅在 -ea 开启时生效。
     */
    /** 自检辅助：直设快照期 alpha（D5 几何钉用——绕过真实时钟推进的不确定性）。 */
    void setAlphaForTest(float v) { alpha = v; }

    /** 自检辅助：停开动画（保留快照态；D5 钉用）。 */
    void stopOpenAnimForTest() { openAnim.stop(); }

    /** 自检辅助：手动结束快照模式（content 恢复可见、快照清空；D5 钉终帧用）。 */
    void endSnapshotForTest() { if (snapshot != null) { snapshot.flush(); snapshot = null; } content.setVisible(true); }

    static void selfCheck() {
        final JFrame[] frameHolder = {null};
        final JButton[] invokerHolder = {null};
        final AnimatedPopup[] popupHolder = {null};
        final JViewport[] vpHolder = {null};
        final boolean[] dismissed = {false};
        // 监听器基线：{invoker 的 ComponentListener, invoker 的 HierarchyListener, viewport 的 ChangeListener}
        final int[] baseline = {0, 0, 0};

        // Phase 1: 搭 UI + 首次 show
        onEDT(new Runnable() { public void run() {
            JFrame frame = new JFrame("AnimatedPopup self-check");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setSize(300, 300);
            JPanel big = new JPanel(null);
            big.setPreferredSize(new Dimension(800, 800));
            JButton invoker = new JButton("invoker");
            invoker.setBounds(50, 50, 100, 30);
            big.add(invoker);
            JScrollPane scroll = new JScrollPane(big);
            frame.add(scroll, BorderLayout.CENTER);

            // 回归钉：构造不注册全局 AWT 监听（惰性注册）；未展示 hidePopup 也不残留。
            // 泄漏机制：Toolkit 强引用 awtDismissListener → 弹层整棵子树无法 GC。
            final int baseAwl = Toolkit.getDefaultToolkit()
                    .getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length;
            AnimatedPopup neverShown = new AnimatedPopup();
            assert Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length == baseAwl
                : "构造不得注册全局 AWT 监听（惰性注册）";
            neverShown.hidePopup();
            assert Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length == baseAwl
                : "未展示路径 hidePopup 不得残留全局监听";

            final AnimatedPopup popup = new AnimatedPopup();
            popup.getContent().add(new JLabel("content"));
            popup.setSize(120, 80);
            popup.setDismissListener(new Runnable() { public void run() { dismissed[0] = true; } });
            registerGlobal(popup, PopupLayer.POPUP);

            frame.setVisible(true);
            JViewport vp = scroll.getViewport();
            baseline[0] = invoker.getComponentListeners().length;
            baseline[1] = invoker.getHierarchyListeners().length;
            baseline[2] = vp.getChangeListeners().length;
            popup.show(invoker, 0, invoker.getHeight());
            assert popup.getParent() != null : "popup 未挂到 layered pane";
            assert globalStack.contains(popup) : "已注册弹层 show 后应在全局栈（存活期保持在栈）";
            assert popup.snapshot != null : "show 后应已生成内容快照";
            assert !popup.getContent().isVisible() : "快照动画期间内容应不可见";

            frameHolder[0] = frame; invokerHolder[0] = invoker;
            popupHolder[0] = popup; vpHolder[0] = vp;
        }});

        // Phase 2: viewport 滚动（ChangeEvent 同步派发，本阶段内即可断言）
        onEDT(new Runnable() { public void run() {
            vpHolder[0].setViewPosition(new Point(0, 100));
            assert dismissed[0] : "viewport 滚动后弹层未自动关闭";
            assert popupHolder[0].getParent() == null : "viewport 滚动后弹层仍挂在 layered pane";
            assert !globalStack.contains(popupHolder[0]) : "上下文关闭后不得残留全局栈僵尸条目";
            assertNoWatcherLeak(invokerHolder[0], vpHolder[0], baseline, "viewport 滚动");
        }});

        // Phase 3.5: Esc 关闭（AntD 对齐）——awtDismissListener 并入 KEY_EVENT_MASK，
        // 按键经事件队列系统级分发即命中（与真实键盘同路径），焦点位置无关
        onEDT(new Runnable() { public void run() {
            popupHolder[0].show(invokerHolder[0], 0, invokerHolder[0].getHeight());
            assert popupHolder[0].getParent() != null : "Esc 相 show 失败";
        }});
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new KeyEvent(frameHolder[0], KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, (char) KeyEvent.VK_ESCAPE));
            Thread.sleep(150);   // 队列分发 + hidePopup 同步完成余量
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
        } catch (Exception e) { throw new RuntimeException(e); }
        assert popupHolder[0].getParent() == null : "Esc 应回收弹层（统一键绑定）";

        // Phase 3.6: 真实层值（审核 F8 回归钉）——默认 POPUP → POPUP_LAYER(300)；
        // registerGlobal(TOOL) → 350。原实现 0/100/200 被当层内 position，语义未落地。
        onEDT(new Runnable() { public void run() {
            popupHolder[0].show(invokerHolder[0], 0, invokerHolder[0].getHeight());
            assert javax.swing.JLayeredPane.getLayer(popupHolder[0]) == javax.swing.JLayeredPane.POPUP_LAYER
                : "默认 POPUP 应落 POPUP_LAYER, got " + javax.swing.JLayeredPane.getLayer(popupHolder[0]);
            AnimatedPopup tp = new AnimatedPopup();
            tp.getContent().add(new JLabel("tool"));
            tp.setSize(80, 40);
            registerGlobal(tp, PopupLayer.TOOL);
            tp.show(invokerHolder[0], 10, 10);
            assert javax.swing.JLayeredPane.getLayer(tp) == 350
                : "TOOL 应落真实层 350, got " + javax.swing.JLayeredPane.getLayer(tp);
            tp.hidePopup();
        }});

        // 模态宿主挂载面（2026-11-04 反馈修复：dialog 内颜色面板被遮挡的根因钉）：
        // ① 无模态 → layered pane（现状回归）；② GlassPane 模态卡激活 → 挂 glass pane
        //（其上后加者更高 z=浮在卡上）；③ 纯遮罩（可见无卡，AstLoading 语义）→ 不升
        //（遮罩就是要压住一切）；④ 卡撤+失活 → 回落 layered pane。
        onEDT(new Runnable() { public void run() {
            javax.swing.JFrame mf = new javax.swing.JFrame();
            mf.setSize(500, 400);
            mf.setLocationRelativeTo(null);
            javax.swing.JButton inv = new javax.swing.JButton("invoker");
            mf.getContentPane().add(inv);
            mf.setVisible(true);
            try {
                AnimatedPopup mp = new AnimatedPopup();
                mp.getContent().add(new JLabel("modal-host"));
                mp.setSize(120, 60);
                mp.show(inv, AnimatedPopup.Direction.BELOW);   // ① 非模态：layered pane
                assert mp.getParent() instanceof javax.swing.JLayeredPane
                        : "① 非模态应挂 layered pane, got " + mp.getParent();
                mp.hidePopup();
                GlassPane gp = GlassPane.install(mf);
                gp.setLayout(null);
                javax.swing.JLabel card = new javax.swing.JLabel("card");
                card.setBounds(200, 150, 100, 40);
                gp.add(card);
                gp.setActive(true);
                try {
                    mp.show(inv, AnimatedPopup.Direction.BELOW);    // ② 模态卡：glass pane
                    assert mp.getParent() == gp
                            : "② 模态卡激活应挂 glass pane, got " + mp.getParent();
                    mp.hidePopup();
                    gp.removeAll();                                  // ③ 纯遮罩（无卡）
                    mp.show(inv, AnimatedPopup.Direction.BELOW);
                    assert mp.getParent() instanceof javax.swing.JLayeredPane
                            : "③ 纯遮罩不应升挂（AstLoading 语义）, got " + mp.getParent();
                    mp.hidePopup();
                } finally {
                    gp.setActive(false);
                }
                mp.show(inv, AnimatedPopup.Direction.BELOW);        // ④ 失活回落
                assert mp.getParent() instanceof javax.swing.JLayeredPane
                        : "④ 失活后应回落 layered pane, got " + mp.getParent();
                mp.hidePopup();
            } finally {
                mf.dispose();
            }
        }});

        // Phase 3: 再次 show（首次关闭时监听器应已卸载，这里重装一套全新的）
        onEDT(new Runnable() { public void run() {
            dismissed[0] = false;
            JButton invoker = invokerHolder[0];
            popupHolder[0].show(invoker, 0, invoker.getHeight());
            assert popupHolder[0].getParent() != null : "二次 show 未挂到 layered pane";
        }});

        // Phase 4: 移动宿主。COMPONENT_MOVED 经 EventQueue.postEvent 异步派发，
        // 本阶段只发事件不断言 —— 在 EDT 上同步等待注定看不到结果。
        onEDT(new Runnable() { public void run() {
            invokerHolder[0].setLocation(70, 70);
        }});

        // Phase 5: 上一阶段 post 的事件已先于本 runnable 派发完毕
        onEDT(new Runnable() { public void run() {
            assert dismissed[0] : "宿主移动后弹层未自动关闭";
            assert popupHolder[0].getParent() == null : "宿主移动后弹层仍挂在 layered pane";
            assertNoWatcherLeak(invokerHolder[0], vpHolder[0], baseline, "宿主移动");
        }});

        // Phase 6: 三次 show + 缩放窗口（ANCESTOR_RESIZED 层级事件同为异步 post）
        onEDT(new Runnable() { public void run() {
            dismissed[0] = false;
            JButton invoker = invokerHolder[0];
            popupHolder[0].show(invoker, 0, invoker.getHeight());
            frameHolder[0].setSize(400, 350);
        }});

        // Phase 7: 断言窗口缩放也触发了关闭，然后清理
        onEDT(new Runnable() { public void run() {
            assert dismissed[0] : "窗口缩放后弹层未自动关闭";
            assert popupHolder[0].getParent() == null : "窗口缩放后弹层仍挂在 layered pane";
            assertNoWatcherLeak(invokerHolder[0], vpHolder[0], baseline, "窗口缩放");
            AnimatedPopup p = popupHolder[0];
            p.openAnim.stop();
            p.closeAnim.stop();
            frameHolder[0].dispose();
        }});

        // Phase 8: 快照生命周期——动画结束后快照置 null、内容恢复可见、border 无逐帧突变
        onEDT(new Runnable() { public void run() {
            AnimatedPopup p = popupHolder[0];
            p.show(invokerHolder[0], 0, invokerHolder[0].getHeight());
            Object before = p.getContent().getBorder();
            try { Thread.sleep(60); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.getContent().getBorder() == before : "动画期间不得逐帧改 border";
            // 开动画 300ms：睡眠须 ≥ 动画时长，tickAll 才能推进到 onComplete
            try { Thread.sleep(450); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null : "开动画结束后快照应置 null";
            assert p.getContent().isVisible() : "动画结束后内容应恢复可见";
            p.hideWithAnimation(new Runnable() { public void run() { } });
            try { Thread.sleep(60); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.getContent().getBorder() == before : "关动画期间同样不得改 border";
            // 关动画 250ms：睡眠相应加长，保证 onComplete（快照置 null / 移除父容器）已执行
            try { Thread.sleep(450); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null : "关动画结束后快照应置 null";
            assert p.getParent() == null : "关动画结束后应从父容器移除";
        }});
        // Phase 9: relayout —— 坐标模式：内容变大后按原 show 锚点重定界
        //          （bounds 随首选尺寸更新、位置不变、不重播入场动画）
        onEDT(new Runnable() { public void run() {
            AnimatedPopup p = popupHolder[0];
            JButton invoker = invokerHolder[0];
            p.show(invoker, 0, invoker.getHeight());
            try { Thread.sleep(450); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null && p.getContent().isVisible()
                    : "relayout 断言前提：入场动画已结束（快照置 null、内容可见）";
            Rectangle before = new Rectangle(p.getBounds());

            JLabel wide = new JLabel("内容变宽变高");
            wide.setPreferredSize(new Dimension(300, 160));
            p.getContent().removeAll();
            p.getContent().add(wide);
            p.relayout();

            Rectangle after = new Rectangle(p.getBounds());
            assert p.getContent().getPreferredSize().equals(new Dimension(300, 160))
                    : "内容首选尺寸应已更新, got " + p.getContent().getPreferredSize();
            assert after.width == 300 + 2 * SHADOW_PAD && after.height == 160 + 2 * SHADOW_PAD
                    : "relayout 后 bounds 未跟随首选尺寸: " + after + " (旧 " + before + ")";
            assert after.x == before.x && after.y == before.y
                    : "坐标模式的锚点不得漂移: before=" + before + " after=" + after;
            assert p.snapshot == null && p.getContent().isVisible()
                    : "relayout 不得重播入场动画（不应重新进入快照模式）";
            // 幂等：再调一次不应继续变化
            p.relayout();
            assert p.getBounds().width == after.width && p.getBounds().height == after.height
                    : "relayout 应幂等, got " + p.getBounds();
        }});

        // Phase 10: relayout —— 方向模式：与"用同样内容重新 show 一次"的结果逐点等价。
        //          方向定位要取宿主屏幕坐标，故单起一个可见窗口（前序窗口已在 Phase 7 释放）。
        //          窗口须放得下放大后的弹层（360+2×pad 宽）：窗口内约束定位的前提是放得下，
        //          放不下会回退独立窗口，与本 phase 的"分层窗格内逐点等价"断言前提不符。
        onEDT(new Runnable() { public void run() {
            JFrame jf = new JFrame("AnimatedPopup relayout-direction");
            JButton inv = new JButton("dir-invoker");
            JPanel holder = new JPanel(null);
            holder.setPreferredSize(new Dimension(560, 480));
            inv.setBounds(40, 40, 120, 30);
            holder.add(inv);
            jf.add(holder);
            jf.pack();
            jf.setVisible(true);

            AnimatedPopup p = popupHolder[0];
            JLabel small = new JLabel("小内容");
            small.setPreferredSize(new Dimension(200, 60));
            p.getContent().removeAll();
            p.getContent().add(small);
            p.show(inv, AnimatedPopup.Direction.BELOW);
            try { Thread.sleep(450); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null : "方向模式：入场动画应已结束";

            JLabel bigger = new JLabel("放大后的内容");
            bigger.setPreferredSize(new Dimension(360, 200));
            p.getContent().removeAll();
            p.getContent().add(bigger);
            p.relayout();
            Rectangle got = new Rectangle(p.getBounds());
            assert got.width == 360 + 2 * SHADOW_PAD && got.height == 200 + 2 * SHADOW_PAD
                    : "方向模式 relayout 后 bounds 未跟随首选尺寸: " + got;
            assert p.snapshot == null && p.getContent().isVisible()
                    : "方向模式 relayout 不得重播入场动画";

            AnimatedPopup ref = new AnimatedPopup();
            JLabel mirror = new JLabel(bigger.getText());
            mirror.setPreferredSize(bigger.getPreferredSize());
            ref.getContent().add(mirror);
            ref.show(inv, AnimatedPopup.Direction.BELOW);
            assert got.equals(ref.getBounds())
                    : "方向模式 relayout 应等价于按新尺寸重新 show: got=" + got + " fresh=" + ref.getBounds();
            ref.hideWithAnimation(new Runnable() { public void run() { } });

            p.hideWithAnimation(new Runnable() { public void run() { } });
            try { Thread.sleep(450); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            // 未展示（已关闭）时 relayout 为空操作：不得把自己重新挂回分层窗格
            p.relayout();
            assert p.getParent() == null : "未展示的弹层 relayout 不应重新挂载";
            jf.dispose();
        }});

        // Phase 11: 快照期误关——show 后立即（快照动画进行中）按在弹层 bounds 内不得关闭
        //          （事件目标是弹层下面的组件，复现快照期 content 不可见时的真实命中路径）；
        //          按在弹层外才正常关闭。锚定「开场动画首击被吞」的修复。
        onEDT(new Runnable() { public void run() {
            JFrame jf = new JFrame("AnimatedPopup snapshot-click");
            JPanel holder = new JPanel(null);
            holder.setPreferredSize(new Dimension(400, 300));
            JButton inv = new JButton("snap-invoker");
            inv.setBounds(10, 10, 100, 30);
            holder.add(inv);
            jf.add(holder);
            jf.pack();
            jf.setVisible(true);

            AnimatedPopup p = popupHolder[0];
            final boolean[] dismissed = {false};
            p.setDismissListener(new Runnable() { public void run() { dismissed[0] = true; } });
            p.show(inv, 10, inv.getHeight());
            assert p.snapshot != null && !p.getContent().isVisible() : "前提：show 后仍在快照动画期";
            // 弹层内按下：快照期 content 不可见，真实命中目标是弹层下面的分层窗格；
            // 事件坐标取弹层中心（必然落在弹层 bounds 内，含阴影壳）
            JLayeredPane lp = jf.getLayeredPane();
            Point inside = new Point(p.getWidth() / 2, p.getHeight() / 2);
            SwingUtilities.convertPointToScreen(inside, p);
            SwingUtilities.convertPointFromScreen(inside, lp);
            assert p.getBounds().contains(inside) : "前提：采样点应在弹层 bounds 内";
            p.awtDismissListener.eventDispatched(new MouseEvent(lp, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, inside.x, inside.y, 1, false));
            assert p.getParent() != null : "快照期按在弹层内不得关闭弹层";
            assert !dismissed[0] : "快照期按在弹层内不得触发 dismiss 回调";
            // 弹层外按下：分层窗格左上角（弹层锚在 invoker 下方，不会盖到这里）→ 照常关闭
            Point outside = new Point(1, 1);
            assert !p.getBounds().contains(outside) : "前提：采样点应在弹层 bounds 外";
            p.awtDismissListener.eventDispatched(new MouseEvent(lp, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, outside.x, outside.y, 1, false));
            assert p.getParent() == null : "弹层外按下应正常关闭弹层";
            assert dismissed[0] : "弹层外按下应触发 dismiss 回调";
            jf.dispose();
        }});

        // Phase 12: 快照期点击命中透传——开/关动画期间 content 被临时隐藏，Swing 命中测试
        //          跳过不可见组件，事件全部派发给最深层"可见"组件=弹层壳本身，content 子树
        //          （日期格/菜单项/列表项）收不到任何事件，首击被吞。壳上收到的
        //          PRESSED/RELEASED/CLICKED 必须按坐标透传给 content 子树中
        //          "假如 content 可见"的最深组件（关闭动画期间同样透传）。
        onEDT(new Runnable() { public void run() {
            final JFrame jf = new JFrame("AnimatedPopup passthrough");
            // 断言失败也要释放窗口，否则 AWT 线程挂住 JVM，失败信息看不到
            try {
                JPanel holder = new JPanel(null);
                holder.setPreferredSize(new Dimension(400, 300));
                JButton inv = new JButton("pass-invoker");
                inv.setBounds(10, 10, 100, 30);
                holder.add(inv);
                jf.add(holder);
                jf.pack();
                jf.setVisible(true);

                AnimatedPopup p = popupHolder[0];
                p.getContent().removeAll();
                final int[] fired = {0};
                JButton btn = new JButton("click-me");
                btn.addActionListener(new java.awt.event.ActionListener() {
                    /** 自检监听：按钮点击计数（快照期点击透传探针）。 */
                    public void actionPerformed(java.awt.event.ActionEvent e) { fired[0]++; }
                });
                p.getContent().add(btn);
                p.show(inv, 10, inv.getHeight());
                assert p.snapshot != null && !p.getContent().isVisible() : "前提：show 后仍在开动画快照期";
                // 模拟 LightweightDispatcher：快照期最深层可见组件是弹层壳，事件直接派发给壳；
                // 按钮中心坐标经纯几何换算到弹层坐标系
                Point at = SwingUtilities.convertPoint(btn, btn.getWidth() / 2, btn.getHeight() / 2, p);
                // at 已是弹层坐标系（getBounds() 是父容器坐标系，不能直接 contains）
                assert at.x >= 0 && at.y >= 0 && at.x < p.getWidth() && at.y < p.getHeight() : "前提：采样点应在弹层内";
                long when = System.currentTimeMillis();
                // 快照期 hover 透传：ENTERED/MOVED/EXITED 按坐标透传给 content 子树最深组件
                // （菜单项高亮等 hover 反馈的前提）。MOVED 走 processMouseMotionEvent 通路，
                // 只有同时 enable MOUSE_MOTION_EVENT_MASK 才收得到——此断言同时守住该前提。
                // （2026-11-07 顺序调整：hover 断言先于点击断言——点击的 PRESSED 现在会
                //  立即完成开动画终止快照态，hover 透传的前提「仍在快照期」在其后不成立）
                final int[] entered = {0}, moved = {0}, exited = {0};
                java.awt.event.MouseAdapter hoverL = new java.awt.event.MouseAdapter() {
                    /** 自检监听：ENTERED 计数（快照期 hover 透传探针）。 */
                    public void mouseEntered(MouseEvent e) { entered[0]++; }
                    /** 自检监听：EXITED 计数（快照期 hover 透传探针）。 */
                    public void mouseExited(MouseEvent e) { exited[0]++; }
                };
                btn.addMouseListener(hoverL);
                btn.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                    /** 自检监听：MOVED 计数（MOUSE_MOTION_EVENT_MASK 通路探针）。 */
                    public void mouseMoved(MouseEvent e) { moved[0]++; }
                });
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_ENTERED, when, 0, at.x, at.y, 0, false));
                assert entered[0] == 1 : "开动画快照期 ENTERED 必须透传到弹层内按钮, got " + entered[0];
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_MOVED, when, 0, at.x, at.y, 0, false));
                assert moved[0] == 1 : "开动画快照期 MOVED 必须透传到弹层内按钮, got " + moved[0];
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_EXITED, when, 0, at.x, at.y, 0, false));
                assert exited[0] == 1 : "快照期 EXITED（content 内）必须透传到弹层内按钮, got " + exited[0];
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                // 2026-11-07 修复钉：快照期 PRESSED 立即完成动画（视觉跳终态——首击视觉/命中一致）
                assert !p.isSnapshotAnimating() && p.getContent().isVisible()
                        : "快照期 PRESSED 应立即完成动画（视觉/命中一致）";
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_RELEASED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                assert fired[0] == 1 : "开动画快照期点击必须透传到弹层内按钮且只触发一次（粘性序列凑齐）, got " + fired[0];
                // 关闭动画期间同样透传
                p.hideWithAnimation(new Runnable() { public void run() { } });
                assert p.snapshot != null && !p.getContent().isVisible() : "前提：关闭动画进行中";
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_RELEASED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, when, 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
                assert fired[0] == 2 : "关动画快照期点击同样必须透传, got " + fired[0];
                // 收尾：让关动画走完（快照置 null、从父容器移除），不留悬挂动画
                try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                org.swelement.core.AnimationClock.getInstance().tickAll();
                assert p.getParent() == null : "关动画结束后应从父容器移除";
            } finally {
                AnimatedPopup p = popupHolder[0];
                if (p != null) { p.openAnim.stop(); p.closeAnim.stop(); }
                jf.dispose();
            }
        }});
        // Phase 13: 弹层描边 token 化——light 浅灰 228,231,237 历史值零变化（light 像素必亮）；
        //          dark 由 borderBase 派生（dark 像素不亮；旧硬编码亮灰在 dark 必不达标）。
        //          采样点 (0, h/2)：左缘直线段中点，1px 描边约 50% 覆盖，混合像素亮度仍可分辨。
        onEDT(new Runnable() { public void run() {
            final JFrame jf = new JFrame("AnimatedPopup border theme");
            try {
                JPanel holder = new JPanel(null);
                holder.setPreferredSize(new Dimension(400, 300));
                JButton inv = new JButton("border-invoker");
                inv.setBounds(10, 10, 100, 30);
                holder.add(inv);
                jf.add(holder);
                jf.pack();
                jf.setVisible(true);
                AnimatedPopup p = popupHolder[0];
                // 内容须不落笔（空透明面板）：采样点只含面板底与描边，不被文字像素污染
                JPanel spacer = new JPanel();
                spacer.setOpaque(false);
                p.getContent().removeAll();
                p.getContent().add(spacer);
                String savedBorderTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                try {
                    for (final String tn : new String[]{"element-light",
                            "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        org.swelement.core.theme.Theme cur = org.swelement.core.theme.ThemeManager.getCurrent();
                        Color token = popupBorderColor();
                        if (cur.isDark()) {
                            assert token.equals(cur.getBorderBase()) : tn + " dark 描边应= borderBase";
                        } else {
                            assert token.getRed() == 228 && token.getGreen() == 231 && token.getBlue() == 237
                                    : tn + " light 描边应保持 228,231,237（零变化）";
                        }
                        p.show(inv, 10, inv.getHeight());
                        try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                        org.swelement.core.AnimationClock.getInstance().tickAll();
                        assert p.snapshot == null && p.getContent().isVisible() : "前提：入场动画已结束";
                        int w = p.getContent().getWidth(), h = p.getContent().getHeight();
                        java.awt.image.BufferedImage img =
                                new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        try { p.getContent().paint(gg); } finally { gg.dispose(); }
                        int px = img.getRGB(0, h / 2);
                        float lum = org.swelement.core.ElementTheme.luminance(new Color(
                                (px >>> 16) & 0xFF, (px >>> 8) & 0xFF, px & 0xFF));
                        if (cur.isDark()) {
                            assert lum < 0.12f : tn + " dark 描边像素不应亮（旧亮灰必不达标）, px="
                                    + Integer.toHexString(px) + " lum=" + lum;
                        } else {
                            assert lum > 0.5f : tn + " light 描边像素应为浅色历史值, px=" + Integer.toHexString(px);
                        }
                        // 浮层底锚定（暗色分层）：壳底主导色必须为 overlaySurface
                        //（dark 0x262727 / light 0xFFFFFF）——回退 fillBlank（dark 0x141414）即
                        //「弹层与页面背景同色」旧缺陷，网格采样对文字/悬停鲁棒
                        Color wantSurface = cur.getOverlaySurface();
                        int surfaceHits = 0, samples = 0;
                        for (int sy = 2; sy < h - 2; sy += 4) {
                            for (int sx = 4; sx < w - 4; sx += 8) {
                                samples++;
                                if (img.getRGB(sx, sy) == wantSurface.getRGB()) surfaceHits++;
                            }
                        }
                        assert surfaceHits * 2 > samples
                                : tn + " 弹层底主导色应为 overlaySurface=" + Integer.toHexString(wantSurface.getRGB())
                                  + ", surfaceHits=" + surfaceHits + "/" + samples;
                        p.hideWithAnimation(new Runnable() { public void run() { } });
                        try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                        org.swelement.core.AnimationClock.getInstance().tickAll();
                        assert p.getParent() == null : tn + " 关闭动画应已走完";
                    }
                } finally {
                    org.swelement.core.theme.ThemeManager.setCurrent(savedBorderTheme);
                    AnimatedPopup pp = popupHolder[0];
                    if (pp != null) { pp.openAnim.stop(); pp.closeAnim.stop(); }
                }
            } finally {
                jf.dispose();
            }
        }});
        // Phase 14: 方向模式窗口内约束（弹层不因窗口缩小被窗口边缘裁剪）——宿主窗口放得下
        //          弹层时，无论首选方向在窗口内是否放得下，弹层 bounds 必须 ⊆ 分层窗格 bounds
        //          （方向翻转由 PopupPositioner 回退链完成、贴边由安全钳制完成）。
        //          触发框放在窗口底部：BELOW 在窗口内放不下，必须翻到 ABOVE 或钳制，
        //          旧实现按屏幕定位会把弹层放到窗口外被裁剪。
        onEDT(new Runnable() { public void run() {
            final JFrame jf = new JFrame("AnimatedPopup in-window constraint");
            try {
                JPanel holder = new JPanel(null);
                holder.setPreferredSize(new Dimension(400, 350));
                JButton inv = new JButton("constraint-invoker");
                inv.setBounds(150, 260, 100, 30);
                holder.add(inv);
                jf.add(holder);
                jf.pack();
                jf.setVisible(true);
                AnimatedPopup p = popupHolder[0];
                JLabel body = new JLabel("主体");
                body.setPreferredSize(new Dimension(300, 200));
                p.getContent().removeAll();
                p.getContent().add(body);
                p.show(inv, Direction.BELOW);
                try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                org.swelement.core.AnimationClock.getInstance().tickAll();
                assert p.snapshot == null && p.getContent().isVisible() : "前提：入场动画已结束";
                JLayeredPane lp = jf.getLayeredPane();
                assert p.getParent() == lp : "窗口放得下弹层时应挂分层窗格（而非独立窗口）";
                Rectangle pb = p.getBounds(), lb = lp.getBounds();
                assert lb.contains(pb) : "弹层 bounds 必须完整落在分层窗格内（不被窗口裁剪）: popup="
                        + pb + " lp=" + lb;
                p.hideWithAnimation(new Runnable() { public void run() { } });
                try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                org.swelement.core.AnimationClock.getInstance().tickAll();
                assert p.getParent() == null : "关闭后应从分层窗格移除";
            } finally {
                AnimatedPopup pp = popupHolder[0];
                if (pp != null) { pp.openAnim.stop(); pp.closeAnim.stop(); }
                jf.dispose();
            }
        }});

        // Phase 15: 宿主窗口比弹层还小 → 回退独立无框 JWindow 承载（弹层完整可见的最后保障，
        //          同 ScreenLayer 先例：不可聚焦、逐像素透明、屏幕坐标定位），关闭后必须 dispose
        //          释放（否则 owned window 残留会让 AWT 挂住 JVM）。
        onEDT(new Runnable() { public void run() {
            final JFrame jf = new JFrame("AnimatedPopup external-window fallback");
            try {
                JPanel holder = new JPanel(null);
                holder.setPreferredSize(new Dimension(280, 200));
                JButton inv = new JButton("ext-invoker");
                inv.setBounds(20, 20, 100, 30);
                holder.add(inv);
                jf.add(holder);
                jf.pack();
                jf.setVisible(true);
                AnimatedPopup p = popupHolder[0];
                JLabel body = new JLabel("超大主体");
                body.setPreferredSize(new Dimension(400, 320)); // 弹层 416×336 > 窗口内容区
                p.getContent().removeAll();
                p.getContent().add(body);
                p.show(inv, Direction.BELOW);
                try { Thread.sleep(450); } catch (InterruptedException ignored) { }
                org.swelement.core.AnimationClock.getInstance().tickAll();
                assert p.snapshot == null && p.getContent().isVisible() : "前提：入场动画已结束";
                JLayeredPane lp = jf.getLayeredPane();
                assert p.getParent() != lp : "窗口放不下弹层时不得挂分层窗格（会被窗口裁剪）";
                Window ext = SwingUtilities.getWindowAncestor(p);
                assert ext != null && ext != jf : "应由独立无框窗口承载";
                assert ext instanceof JWindow : "外部承载窗口应为 JWindow";
                assert ext.isVisible() && p.isShowing() : "独立窗口与弹层应可见";
                Rectangle scr = GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
                assert scr.contains(ext.getBounds()) : "独立窗口应整体在屏幕内: " + ext.getBounds();
                assert p.getWidth() == 400 + 2 * SHADOW_PAD && p.getHeight() == 320 + 2 * SHADOW_PAD
                        : "弹层应保持完整首选尺寸（不因承载方式改变）: " + p.getSize();
                p.hidePopup();
                assert p.getParent() == null : "hidePopup 后弹层应脱离承载窗口";
                assert !ext.isDisplayable() : "独立承载窗口应已 dispose（残留会挂住 AWT）";
            } finally {
                AnimatedPopup pp = popupHolder[0];
                if (pp != null) { pp.openAnim.stop(); pp.closeAnim.stop(); }
                jf.dispose();
            }
        }});
        popupHolder[0] = null; // Phase 8 已自行清理
        selfCheckD5(frameHolder[0], invokerHolder[0]);
        System.out.println("AnimatedPopup self-check OK");
    }

    /** 自检辅助：断言上下文监听器在弹层关闭后已正确卸载，无泄漏。 */
    private static void assertNoWatcherLeak(JButton invoker, JViewport vp, int[] baseline, String where) {
        assert invoker.getComponentListeners().length == baseline[0]
                : where + "关闭后 ComponentListener 未卸载（泄漏）";
        assert invoker.getHierarchyListeners().length == baseline[1]
                : where + "关闭后 HierarchyListener 未卸载（泄漏）";
        assert vp.getChangeListeners().length == baseline[2]
                : where + "关闭后 viewport ChangeListener 未卸载（泄漏）";
    }

    /** 在 EDT 上同步执行 Runnable，异常时包装为 RuntimeException 抛出。 */
    private static void onEDT(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new RuntimeException(cause);
        }
    }

    /** 自检入口：显示/关闭动画、快照期事件透传、外部点击与 Esc 关闭等全量断言。 */
    // ---- 2026-11-30 用户裁定（D5）钉：快照期恒定原尺寸（中帧 bbox = 终帧 bbox ±1px） ----
    // 修复前快照从 96%→100% 缩放：文字 bbox 在动画中帧比终帧窄（形变）。纯淡入后中帧与终帧
    // 几何相同、亮度不同。若回潮加回缩放，中帧 bbox 必窄而断言失败。
    private static void selfCheckD5(JFrame frame, JButton invoker) {
        // 2026-11-30 用户裁定（D5）钉：快照 drawImage 恒定 (w, h) 不缩放——
        // 同一弹层在 α=0.5 和 α=1.0 两次快照 paint，归一化后面积应相同（纯淡入几何不变）；
        // 恢复 0.96→1.0 缩放时 α=0.5 帧面积 ≈ 0.98² ≈ 96%（差 > 1% 断言失败）
        final JFrame[] fh = {null};
        final JButton[] ih = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame f = new JFrame("AnimatedPopup D5 SC");
                f.setLocation(-4000, -4000);
                JButton b = new JButton("invoker");
                JPanel cp = new JPanel(new java.awt.FlowLayout());
                cp.add(b);
                f.setContentPane(cp);
                f.setSize(500, 300);
                f.setVisible(true);
                fh[0] = f; ih[0] = b;
            }});
            Thread.sleep(200);
        } catch (Exception e) { throw new RuntimeException(e); }
        frame = fh[0]; invoker = ih[0];
        AnimatedPopup p = new AnimatedPopup();
        p.getContent().setLayout(new java.awt.BorderLayout());
        JPanel bigPanel = new JPanel();
        bigPanel.setPreferredSize(new java.awt.Dimension(400, 120));
        bigPanel.setOpaque(true);
        bigPanel.setBackground(java.awt.Color.BLUE);
        p.getContent().add(bigPanel, java.awt.BorderLayout.CENTER);
        p.show(invoker, 10, 40);
        p.stopOpenAnimForTest();
        // 帧 A：α=0.5
        p.setAlphaForTest(0.5f);
        java.awt.image.BufferedImage half = new java.awt.image.BufferedImage(
                p.getWidth(), p.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gh = half.createGraphics();
        try { p.paint(gh); } finally { gh.dispose(); }
        // 帧 B：α=1（仍快照态——同代码路径，只是 alpha 满）
        p.setAlphaForTest(1f);
        java.awt.image.BufferedImage full = new java.awt.image.BufferedImage(
                p.getWidth(), p.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = full.createGraphics();
        try { p.paint(gg); } finally { gg.dispose(); }
        p.endSnapshotForTest();
        p.hideWithAnimation(null);
        try {
            final JFrame f = frame;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); } });
        } catch (Exception ignored) { }
        // 归一化 α=0.5 帧 → α=1（除以 0.5）
        java.awt.image.BufferedImage norm = normalizeAlpha(half, 0.5f);
        long halfInk = countInk(norm, SHADOW_PAD + 1);
        long fullInk = countInk(full, SHADOW_PAD + 1);
        assert fullInk > 0 : "D5 前置：α=1 帧应有墨迹";
        double ratio = (double) halfInk / (double) fullInk;
        assert ratio > 0.99 : "D5 快照面积应恒定（纯淡入不缩放）: ratio=" + String.format("%.4f", ratio)
                + " half=" + halfInk + " full=" + fullInk;
    }

    /** 把 α=partial 的帧归一化到 α=1（除以当前 alpha——只调亮度不改几何）。 */
    private static java.awt.image.BufferedImage normalizeAlpha(java.awt.image.BufferedImage img, float alpha) {
        if (alpha <= 0f || alpha >= 1f) return img;
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(
                img.getWidth(), img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        float inv = 1f / alpha;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgba = img.getRGB(x, y);
                int a = (rgba >>> 24) & 0xFF;
                if (a == 0) continue;
                int na = Math.min(255, Math.round(a * inv));
                out.setRGB(x, y, (na << 24) | (rgba & 0x00FFFFFF));
            }
        }
        return out;
    }

    /** 内容区墨迹像素数（α>200——归一化后只留实体墨迹）。 */
    private static long countInk(java.awt.image.BufferedImage img, int pad) {
        long n = 0;
        for (int y = pad; y < img.getHeight() - pad; y++)
            for (int x = pad; x < img.getWidth() - pad; x++)
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 200) n++;
        return n;
    }

    public static void main(String[] args) { selfCheck(); }
}
