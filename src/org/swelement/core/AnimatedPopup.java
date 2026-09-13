package org.swelement.core;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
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

    /** 弹出方向枚举 */
    public enum Direction { ABOVE, BELOW, LEFT, RIGHT, TOP_CENTER, BOTTOM_RIGHT_CORNER }
    /** 弹层层级枚举，决定 z-order 叠放顺序 */
    public enum PopupLayer { POPUP, TOOL, MODAL }
    /** 全局弹层栈，用于管理所有存活的弹层实例 */
    private static final java.util.List<AnimatedPopup> globalStack =
            java.util.Collections.synchronizedList(new java.util.ArrayList<AnimatedPopup>());
    /** 各 PopupLayer 对应的 z-order 偏移量 */
    private static final java.util.IdentityHashMap<PopupLayer,Integer> layerZ =
            new java.util.IdentityHashMap<PopupLayer,Integer>() {{
                put(PopupLayer.POPUP, 0);
                put(PopupLayer.TOOL, 100);
                put(PopupLayer.MODAL, 200);
            }};

    /** 关闭动画器：控制淡出效果（mac 调优：250ms，与弹层"从容感"节奏一致） */
    private final Animator closeAnim = new Animator(250, new org.swelement.core.Easing() {
        public float apply(float t) { return org.swelement.core.Easing.easeIn(t); }
    }, new Animator.Listener() {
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
    /** 当前分配的弹层层级 */
    private PopupLayer assignedLayer = PopupLayer.POPUP;
    /** 是否在点击弹层外部时自动关闭，默认 true */
    private boolean dismissOnOutsideClick = true;
    /** 内容快照：开/关动画期间的离屏渲染，动画结束置 null（包私有供自检与 PopupShadow 集成）。 */
    BufferedImage snapshot;
    /** 快照缩放原点（朝宿主方向），取值 [0,1]，由实际弹出方向决定。 */
    float originX = 0.5f, originY = 0f;
    /** 阴影外扩量（四边）。 */
    private static final int SHADOW_PAD = PopupShadow.pad();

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
    private ChangeListener viewportChangeListener;
    private HierarchyListener invokerHierarchyListener;
    /** 这些监听挂在哪些对象上，hidePopup 时按引用精确摘除，避免误摘宿主原有监听 */
    private JViewport watchedViewport;
    private final AWTEventListener awtDismissListener = new AWTEventListener() {
        public void eventDispatched(AWTEvent event) {
            if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                if (!dismissOnOutsideClick) return;
                MouseEvent me = (MouseEvent) event;
                Component src = me.getComponent();
                if (AnimatedPopup.this.getParent() == null) return;
                if (AnimatedPopup.this.isAncestorOf(src)) return;
                if (invoker != null && (src == invoker || (invoker instanceof Container && ((Container)invoker).isAncestorOf(src)))) return;
                hidePopup();
                if (dismissListener != null) dismissListener.run();
            }
        }
    };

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
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int a = Math.round(255 * alpha);
                g2.setColor(new Color(255, 255, 255, a));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                g2.setColor(new Color(228, 231, 237, a));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                g2.dispose();
            }
        };
        content.setOpaque(false);
        content.setLayout(new BorderLayout());
        add(content);
        openAnim = new Animator(300, Easing::easeOut, v -> {
            alpha = v;
            repaint();
        });
        Toolkit.getDefaultToolkit().addAWTEventListener(awtDismissListener, AWTEvent.MOUSE_EVENT_MASK);
    }

    /**
     * 获取内容面板，用于向弹层中添加自定义组件。
     *
     * @return 弹层的内容面板
     */
    public JPanel getContent() { return content; }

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

    /** 退出快照模式：丢弃快照、恢复内容可见。 */
    private void endSnapshotMode() {
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        content.setVisible(true);
        repaint();
    }

    /** 开动画启动：布局 → 截快照 → 内容不可见 → 纯合成淡入（原点朝宿主）。 */
    private void beginOpen(Direction d) {
        float[] o = originFor(d);
        originX = o[0]; originY = o[1];
        validate();
        alpha = 1f; // 快照必须烘焙满透明度背景（content 背景按当时 alpha 绘制）
        captureSnapshot();
        if (snapshot == null) { content.setVisible(true); alpha = 1f; repaint(); return; }
        content.setVisible(false);
        alpha = 0f;
        repaint();
        openAnim.go(0f, 1f, new Runnable() { public void run() { endSnapshotMode(); } });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 2 * SHADOW_PAD, h = getHeight() - 2 * SHADOW_PAD;
        if (w <= 0 || h <= 0) { g2.dispose(); return; }
        g2.drawImage(PopupShadow.get(w, h, 8), 0, 0, null);
        if (snapshot != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha))));
            float s = 0.96f + 0.04f * alpha;
            int dw = Math.max(1, Math.round(w * s)), dh = Math.max(1, Math.round(h * s));
            int tx = SHADOW_PAD + Math.round((w - dw) * originX);
            int ty = SHADOW_PAD + Math.round((h - dh) * originY);
            g2.drawImage(snapshot, tx, ty, dw, dh, null);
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
        tk.addAWTEventListener(awtDismissListener, AWTEvent.MOUSE_EVENT_MASK);
    }

    @Override
    public void setVisible(boolean v) {
        if (!v) hidePopup();
    }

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
        this.invoker = invoker;
        hidePopup();
        Window w = SwingUtilities.getWindowAncestor(invoker);
        if (!(w instanceof RootPaneContainer)) return;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Point p = SwingUtilities.convertPoint(invoker, x, y, lp);
        Dimension size = getPreferredSize();
        setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, size.width, size.height);
        lp.add(this, JLayeredPane.POPUP_LAYER, 0);
        lp.repaint(getBounds());
        ensureDismissListenerRegistered();
        installContextWatchers();
        beginOpen(null);
    }

    /** 立即关闭弹层：停止所有动画和定时器，从父容器移除，卸载上下文监听。 */
    private void hidePopup() {
        openAnim.stop();
        closeAnim.stop();
        alpha = 1f; // 复位透明度，避免残留中间值影响下次 show 的快照烘焙
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        if (!content.isVisible()) content.setVisible(true);
        if (getParent() == null) return;
        uninstallContextWatchers();
        Container parent = getParent();
        Rectangle r = getBounds();
        parent.remove(this);
        parent.repaint(r.x, r.y, r.width, r.height);
        Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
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
            public void componentResized(ComponentEvent e) { dismissForContextChange(); }
            public void componentMoved(ComponentEvent e)   { dismissForContextChange(); }
            public void componentShown(ComponentEvent e)   { }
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
                    public void stateChanged(javax.swing.event.ChangeEvent e) {
                        dismissForContextChange();
                    }
                };
                vp.addChangeListener(viewportChangeListener);
            }
        }

        // 祖先容器变化（如被重新布局）也可能拖动弹层
        invokerHierarchyListener = new HierarchyListener() {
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
        hidePopup();
        if (dismissListener != null) dismissListener.run();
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
     * 使用 {@link PopupPositioner} 计算弹层位置，自动处理屏幕边界约束。
     *
     * @param invoker 宿主组件
     * @param dir     弹出方向
     */
    public void show(Component invoker, Direction dir) {
        this.invoker = invoker;
        hidePopup();
        Window w = SwingUtilities.getWindowAncestor(invoker);
        if (!(w instanceof RootPaneContainer)) return;
        PopupPositioner pp = new PopupPositioner(getPreferredSize(),
                GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds());
        Rectangle inv = new Rectangle(invoker.getLocationOnScreen(), invoker.getSize());
        PopupPositioner.Result r = pp.calc(inv, dir);
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Point p = new Point(r.location);
        SwingUtilities.convertPointFromScreen(p, lp);
        setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, getPreferredSize().width, getPreferredSize().height);
        lp.add(this, JLayeredPane.POPUP_LAYER, layerZ.get(assignedLayer));
        lp.repaint(getBounds());
        ensureDismissListenerRegistered();
        installContextWatchers();
        beginOpen(r.actualDirection);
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
        if (getParent() == null) { if (afterHidden != null) afterHidden.run(); return; }
        globalStack.remove(this);
        openAnim.stop();
        closeAnim.stop();
        alpha = 1f;
        final Container parent = getParent();
        final Rectangle r = getBounds();
        validate();
        captureSnapshot();
        content.setVisible(false);
        pendingAfterHidden = afterHidden;
        repaint();
        closeAnim.go(0f, 1f, new Runnable() { public void run() {
            if (snapshot != null) { snapshot.flush(); snapshot = null; }
            content.setVisible(true);
            parent.remove(AnimatedPopup.this);
            parent.repaint(r.x, r.y, r.width, r.height);
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
            uninstallContextWatchers();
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
        globalStack.add(p);
    }

    /**
     * 自检：验证弹层在宿主移动、viewport 滚动、窗口缩放时自动关闭，且监听器无泄漏。
     * 仅在 -ea 开启时生效。
     */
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
            assertNoWatcherLeak(invokerHolder[0], vpHolder[0], baseline, "viewport 滚动");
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
        popupHolder[0] = null; // Phase 8 已自行清理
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

    public static void main(String[] args) { selfCheck(); }
}
