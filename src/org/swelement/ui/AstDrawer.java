package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.GlassPane;
import org.swelement.core.ModalFocusTrap;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.AstInteractiveComponent;

import org.swelement.framework.util.AwaitUtil;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.BooleanSupplier;

/**
 * Drawer 抽屉 — 从屏幕一侧（左/右/上/下）滑出的模态面板，常用于详情、设置、表单等。
 *
 * 用法：
 *   AstDrawer.show(frame, AstDrawer.Direction.RIGHT, "详情", bodyPanel, 360, new Runnable() { public void run() {
 *       // 关闭后回调（可选）
 *   }});
 *
 * 设计：
 *  - 基于 GlassPane 全屏遮罩 + 一张抽屉卡片（白底、BORDER_BASE 边框，方向侧圆角）。
 *  - 标题栏 48px：TEXT_MAIN 粗体 16，BORDER_BASE 下分隔线，右上角 ×（AstIcon CLOSE）。
 *  - body 区域 padding 24，可滚动（&gt;视口高度自动 JScrollPane）。
 *  - 滑入/滑出动画：直持 Animator，时长 = 主题 animBase 档 easeInOut，translateX/translateY 从全宽偏移到 0。
 *  - 关闭：点 ×、点击遮罩外区域、Esc、或调用 close()。
 *  - 宽度/高度可配置：水平方向传 width（默认 360，钳制 [240, ownerW*0.6]）；
 *    垂直方向传 height（默认 280，钳制 [160, ownerH*0.6]）。
 */
public class AstDrawer {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstDrawer.class);

    /** 抽屉滑出方向枚举。 */
    public enum Direction { LEFT, RIGHT, TOP, BOTTOM }
    /** GlassPane 缓存键，用于复用宿主窗口的 GlassPane。 */
    private static final String GP_KEY = AstDrawer.class.getName() + ".gp";
    /** 当前抽屉卡片缓存键，存储在 RootPane 的 ClientProperty 中。 */
    private static final String CARD_KEY = AstDrawer.class.getName() + ".card";
    /** resize 重排监听器挂载键（复用 GlassPane 上成对摘除）。 */
    private static final String RESIZE_LISTENER_KEY = AstDrawer.class.getName() + ".resizeListener";
    /** II1 边缘拖宽全局开关（默认 false；AstDrawer 为静态 API 组件，配置亦静态）。 */
    private static boolean resizeEnabled = false;

    /**
     * 设置「边缘拖宽」全局开关（II1 弹层元能力）。开启后抽屉朝内容一侧的边缘 4px
     * 命中区可拖拽调整宽/高（钳制 [240/160, 宿主 60%]，与 placeIn 同口径）。
     * 默认 false。
     *
     * @param v true 开启
     */
    public static void setResizeEnabled(boolean v) { resizeEnabled = v; }

    /** 「边缘拖宽」当前全局开关。 */
    public static boolean isResizeEnabled() { return resizeEnabled; }

    // ==================== A3：编程式关闭与状态查询 ====================

    /** A3：关闭 owner 上当前抽屉（滑出动画 + onClosed 回调）。幂等；无抽屉时无操作。 */
    public static void close(final Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            closeOnEdt(owner);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { closeOnEdt(owner); }});
        }
    }

    private static void closeOnEdt(Window owner) {
        DrawerPanel card = currentDrawer(owner);
        if (card != null) card.close(false);
    }

    /**
     * A3：owner 上是否有抽屉正在显示（滑出动画开始即算不显示）。须在 EDT 调用（读宿主 RootPane 客户端属性，非线程安全）。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isShowing(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        return currentDrawer(owner) != null;
    }

    /**
     * A3：允许/禁止用户关闭当前抽屉（×、Esc、点遮罩）。程序 close 不受影响；随卡片生命周期。
     *
     * @param owner 宿主窗口（非 null；非 RootPaneContainer / 无抽屉时无操作）
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setUserCloseEnabled(final Window owner, final boolean enabled) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setUserCloseEnabledOnEdt(owner, enabled);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setUserCloseEnabledOnEdt(owner, enabled); }});
        }
    }

    private static void setUserCloseEnabledOnEdt(Window owner, boolean enabled) {
        DrawerPanel card = currentDrawer(owner);
        if (card != null) card.setUserClosable(enabled);
    }

    /**
     * A3：开发者锁当前值。无抽屉时返回 true。须在 EDT 调用。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isUserCloseEnabled(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        DrawerPanel card = currentDrawer(owner);
        return card == null || card.isUserClosable();
    }

    /**
     * W14-T5 统一 veto 契约：设置/清除当前抽屉的用户关闭前拦截器。
     * <p>
     * <b>统一 veto 契约</b>（与 {@link AstDialog#setBeforeCloseHandler} 同名 API 同语义，javadoc 写死）：
     * <ul>
     *   <li>仅<b>用户关闭路径</b>征询 handler——×、Esc、点遮罩（三者均汇入
     *       {@code DrawerPanel.close(true)} 用户路径）。</li>
     *   <li>{@code handler.getAsBoolean()} 返回 false 阻止本次关闭（抽屉保持显示），true 放行；
     *       handler 抛 RuntimeException 时按阻止处理并单行留痕（A6 同口径，不打断 EDT 监听链）。</li>
     *   <li><b>程序关闭不征询不受拦</b>——{@link #close(Window)} 走 {@code close(false)} 越锁直关。</li>
     *   <li>handler 传 null = 清除拦截（默认）；拦截器随卡片生命周期——卡片关闭即失效，
     *       下次 show 默认无拦截（须对新卡重新设置）。</li>
     * </ul>
     * 典型用途：表单未保存时阻止用户经 × /Esc/遮罩误关（Element el-drawer before-close 对应物）。
     *
     * @param owner   宿主窗口（非 null；非 RootPaneContainer / 无抽屉时无操作）
     * @param handler 拦截器（null = 清除，无拦截）
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setBeforeCloseHandler(final Window owner, final BooleanSupplier handler) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setBeforeCloseHandlerOnEdt(owner, handler);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setBeforeCloseHandlerOnEdt(owner, handler); }});
        }
    }

    private static void setBeforeCloseHandlerOnEdt(Window owner, BooleanSupplier handler) {
        DrawerPanel card = currentDrawer(owner);
        if (card != null) card.setBeforeCloseHandler(handler);
    }

    /** 按 CARD_KEY 定位当前抽屉卡片（EDT 调用；非 RPC / 无卡 / 卡已开始关闭返回 null）。 */
    static DrawerPanel currentDrawer(Window owner) {
        if (!(owner instanceof RootPaneContainer)) return null;
        Object card = ((RootPaneContainer) owner).getRootPane().getClientProperty(CARD_KEY);
        return card instanceof DrawerPanel && !((DrawerPanel) card).closing ? (DrawerPanel) card : null;
    }

    /**
     * 以默认尺寸显示抽屉（无关闭回调）。
     *
     * @param owner 宿主窗口
     * @param dir   滑出方向
     * @param title 标题栏文字
     * @param body  抽屉内容面板
     */
    public static void show(Window owner, Direction dir, String title, JComponent body) {
        show(owner, dir, title, body, -1, null);
    }

    /**
     * 显示抽屉，可指定尺寸和关闭回调。
     * <p>
     * 在宿主窗口的 GlassPane 上叠加半透明遮罩和抽屉卡片。
     * 如果已有抽屉打开，会立即关闭旧抽屉并触发其 onClosed 回调，然后打开新抽屉。
     *
     * @param owner    宿主窗口（必须实现 RootPaneContainer）
     * @param dir      滑出方向（LEFT / RIGHT / TOP / BOTTOM）
     * @param title    标题栏文字
     * @param body     抽屉内容面板
     * @param size     尺寸（水平方向为宽度，垂直方向为高度；传 -1 使用默认值）
     * @param onClosed 抽屉关闭后的回调（可为 null）
     * @throws IllegalArgumentException 当参数为 null 或 owner 不支持 RootPaneContainer 时
     */
    public static void show(final Window owner, final Direction dir, final String title, final JComponent body,
                            final int size, final Runnable onClosed) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (dir == null) throw new IllegalArgumentException("direction must not be null");
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (body == null) throw new IllegalArgumentException("body must not be null");
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be a RootPaneContainer");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                show(owner, dir, title, body, size, onClosed);
            }});
            return;
        }
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        GlassPane tempGp = (GlassPane) rpc.getRootPane().getClientProperty(GP_KEY);
        if (tempGp == null || rpc.getGlassPane() != tempGp) {
            tempGp = GlassPane.install(rpc);
            rpc.getRootPane().putClientProperty(GP_KEY, tempGp);
        }
        final GlassPane gp = tempGp;
        // 关闭既有抽屉：立即移除旧的（无滑出动画，避免时序竞态），触发其 onClosed，再开新抽屉
        Object existing = rpc.getRootPane().getClientProperty(CARD_KEY);
        if (existing instanceof DrawerPanel) {
            final DrawerPanel prev = (DrawerPanel) existing;
            prev.closing = true;   // A3：替换即视为开始关闭（isShowing 口径一致；此路径不走 close()）
            prev.stopSlide();
            if (prev.trap != null) { prev.trap.uninstall(); prev.trap = null; }   // 替换路径同步卸陷阱
            if (prev.maskCloser != null) { gp.removeMouseListener(prev.maskCloser); prev.maskCloser = null; }
            gp.remove(prev);
            gp.setActive(false);
            rpc.getRootPane().putClientProperty(CARD_KEY, null);
            gp.repaint();
            if (prev.userOnClosed != null) { try { prev.userOnClosed.run(); } catch (Throwable ignore) {} }
        }
        openNew(gp, rpc, owner, dir, title, body, size, onClosed);
    }

    /**
     * 创建并显示新的抽屉卡片。
     * <p>
     * 安装点击遮罩关闭监听器、Esc 键关闭快捷键，启动滑入动画。
     *
     * @param gp       宿主 GlassPane
     * @param rpc      宿主 RootPaneContainer
     * @param owner    宿主窗口
     * @param dir      滑出方向
     * @param title    标题栏文字
     * @param body     内容面板
     * @param size     尺寸
     * @param onClosed 关闭回调
     */
    private static void openNew(final GlassPane gp, final RootPaneContainer rpc, Window owner, final Direction dir,
                               final String title, final JComponent body, final int size, final Runnable onClosed) {
        final DrawerPanel[] holder = new DrawerPanel[1];
        final Runnable closeHandler = new Runnable() { public void run() {
            final DrawerPanel card = holder[0];
            if (card == null) return;
            card.startSlideOut(new Runnable() { public void run() {
                if (card.trap != null) { card.trap.uninstall(); card.trap = null; }   // I2 焦点陷阱卸载
                gp.remove(card);
                Object rl = gp.getClientProperty(RESIZE_LISTENER_KEY);
                if (rl instanceof java.awt.event.ComponentListener) {
                    gp.removeComponentListener((java.awt.event.ComponentListener) rl);
                    gp.putClientProperty(RESIZE_LISTENER_KEY, null);
                }
                if (card.maskCloser != null) { gp.removeMouseListener(card.maskCloser); card.maskCloser = null; }
                gp.setActive(false);
                rpc.getRootPane().putClientProperty(CARD_KEY, null);
                // Esc 绑定随收口摘除（批二十一复审）：残留时关后再按 Esc 会二次触发 onClosed
                gp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                        .remove(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0));
                gp.getActionMap().remove("ast-drawer-close");
                gp.repaint();
                if (onClosed != null) { try { onClosed.run(); } catch (Throwable ignore) {} }
            }});
        }};
        final DrawerPanel card = new DrawerPanel(dir, title, body, size, owner.getSize(), closeHandler, onClosed);
        holder[0] = card;
        // 点击遮罩（卡片之外的半透明黑区）关闭抽屉。
        // 关键：GlassPane 自身默认没有任何鼠标监听器，AWT 的 Component.eventEnabled() 会判定
        // 该组件未启用鼠标事件从而直接丢弃，所以不挂监听器时点击遮罩毫无反应（卡片内的 × 有效
        // 是因为它挂在卡片上，卡片自带监听器）。
        final MouseAdapter maskCloser = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                // 只有落在抽屉卡片之外的点击才算点遮罩；卡片内部交给卡片自己处理
                if (!card.getBounds().contains(e.getPoint())) card.close();
            }
        };
        card.maskCloser = maskCloser;
        gp.addMouseListener(maskCloser);
        rpc.getRootPane().putClientProperty(CARD_KEY, card);
        gp.removeAll();
        gp.setLayout(null);
        gp.add(card);
        gp.setActive(true);
        // 关键：先 setSize/Location 再启动滑入动画
        final java.awt.event.ComponentListener resizeRelayout = new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) {
                card.placeIn(gp.getSize());
                card.validate();
            }
        };
        gp.addComponentListener(resizeRelayout);
        // 成对摘除（批二十一复审）：gp 跨开关复用，每开挂一条永不摘——N 次开关泄漏 N 张卡树
        // 且 resize 时重排陈旧卡；经 clientProperty 传引用，closeHandler 收口摘除
        gp.putClientProperty(RESIZE_LISTENER_KEY, resizeRelayout);
        card.placeIn(gp.getSize());
        gp.validate(); // 首次打开：确保 body 子组件完成布局（否则第二次才显示）
        card.startSlideIn();
        // I2 焦点陷阱：Tab/Shift-Tab 循环限定抽屉卡片子树内（初始焦点=卡内首个可聚焦组件）
        card.trap = ModalFocusTrap.install(card, owner, null);
        // Esc 关闭
        gp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "ast-drawer-close");
        gp.getActionMap().put("ast-drawer-close", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { card.close(); }
        });
    }

    // --- DrawerPanel ---
    static final class DrawerPanel extends AstContainerComponent {
        private final Direction dir;
        private final String title;
        private final JComponent body;
        private final int size;
        private final Dimension ownerSize;
        private final Runnable onClose;
        final Runnable userOnClosed;
        private final Animator slide;
        private float progress;   // 0 = 完全隐藏（在屏外），1 = 完全显示
        private int offsetX, offsetY;
        private int placedX, placedY, placedW, placedH;
        /**
         * 挂在宿主 GlassPane 上、用于「点击遮罩关闭抽屉」的监听器。
         * <p>
         * GlassPane 是复用的（按 root pane 缓存在 {@link #GP_KEY}），因此抽屉关闭时必须把它卸载，
         * 否则旧监听器会残留：下一次打开抽屉时，点击遮罩会触发一个已被移除的卡片去 close()，
         * 表现为重复触发 onClosed 回调。
         */
        MouseListener maskCloser;
        /** A3 开发者锁：false = × / Esc / 遮罩不可关闭（close() 程序路径不受限）。新卡默认 true。 */
        private boolean userClosable = true;
        /** W14-T5 统一 veto：用户关闭前拦截器（null = 无拦截；随卡片生命周期，见 AstDrawer.setBeforeCloseHandler 契约）。 */
        private BooleanSupplier beforeCloseHandler;
        /** A3：已开始关闭（isShowing 即 false；二次 close 幂等闸）。 */
        boolean closing;
        /** buildLayout 创建的 × 引用（A3 锁状态刷新可用性用）。 */
        private AstCloseButton closeBtnRef;
        /** I2 模态焦点陷阱（开卡装/关卡卸/替换路径同步卸，见 openNew 与 show）。 */
        ModalFocusTrap trap;

        /**
         * 构造抽屉卡片面板。
         *
         * @param dir          滑出方向
         * @param title        标题文字
         * @param body         内容面板
         * @param size         尺寸（宽度或高度）
         * @param ownerSize    宿主窗口尺寸
         * @param onClose      内部关闭回调（执行滑出动画）
         * @param userOnClosed 用户关闭回调
         */
        DrawerPanel(Direction dir, String title, JComponent body, int size, Dimension ownerSize, Runnable onClose, Runnable userOnClosed) {
            this.dir = dir;
            this.title = title;
            this.body = body;
            this.size = size;
            this.ownerSize = ownerSize == null ? new Dimension(800, 600) : ownerSize;
            this.onClose = onClose;
            this.userOnClosed = userOnClosed;
            slide = new Animator(theme().getAnimBase(), new Easing() { public float apply(float t) { return Easing.easeInOut(t); }},
                new Animator.Listener() { public void update(float v) { progress = v; repositionOffscreen(); repaint(); }});
            buildLayout();
            installResizeEdge();
        }

        /**
         * II1 边缘拖宽：朝内容一侧的边缘 4px 命中区（resize 光标 + 拖拽改 placedW/H，
         * 钳制与 {@link #placeIn} 同口径；全程按玻璃区当前尺寸锚定贴边侧）。
         * 全局开关 {@link AstDrawer#isResizeEnabled()} 关闭时不安装任何监听（零行为变化）。
         */
        private void installResizeEdge() {
            if (!AstDrawer.isResizeEnabled()) return;
            final int EDGE = 4;
            final int[] startDim = {0};
            final int[] startPx = {0}, startPy = {0};
            addMouseListener(new MouseAdapter() {
                /** 按下：命中内缘条时记录起始尺寸与坐标。 */
                @Override public void mousePressed(MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return;
                    boolean horiz = (dir == Direction.LEFT || dir == Direction.RIGHT);
                    boolean onEdge = horiz
                            ? (dir == Direction.RIGHT ? e.getX() <= EDGE : e.getX() >= getWidth() - EDGE)
                            : (dir == Direction.BOTTOM ? e.getY() <= EDGE : e.getY() >= getHeight() - EDGE);
                    if (!onEdge) return;
                    startDim[0] = horiz ? placedW : placedH;
                    startPx[0] = e.getX();
                    startPy[0] = e.getY();
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                /** 移动：内缘条上换 resize 光标（离开恢复默认）。 */
                @Override public void mouseMoved(MouseEvent e) {
                    boolean horiz = (dir == Direction.LEFT || dir == Direction.RIGHT);
                    boolean onEdge = horiz
                            ? (dir == Direction.RIGHT ? e.getX() <= EDGE : e.getX() >= getWidth() - EDGE)
                            : (dir == Direction.BOTTOM ? e.getY() <= EDGE : e.getY() >= getHeight() - EDGE);
                    Cursor want = onEdge ? resizeCursor() : Cursor.getDefaultCursor();
                    if (getCursor() != want) setCursor(want);
                }
                /** 拖拽：按方向合成新尺寸并钳制，贴边侧锚点同步重算。 */
                @Override public void mouseDragged(MouseEvent e) {
                    boolean horiz = (dir == Direction.LEFT || dir == Direction.RIGHT);
                    Container glass = getParent();
                    if (glass == null) return;
                    int dim;
                    if (horiz) {
                        int raw = dir == Direction.RIGHT ? startDim[0] + (startPx[0] - e.getX())
                                                         : startDim[0] + (e.getX() - startPx[0]);
                        dim = Math.max(240, Math.min(raw, Math.round(glass.getWidth() * 0.6f)));
                        placedW = dim;
                        placedX = dir == Direction.RIGHT ? glass.getWidth() - placedW : 0;
                        placedH = glass.getHeight();
                    } else {
                        int raw = dir == Direction.BOTTOM ? startDim[0] + (startPy[0] - e.getY())
                                                           : startDim[0] + (e.getY() - startPy[0]);
                        dim = Math.max(160, Math.min(raw, Math.round(glass.getHeight() * 0.6f)));
                        placedH = dim;
                        placedY = dir == Direction.BOTTOM ? glass.getHeight() - placedH : 0;
                        placedW = glass.getWidth();
                    }
                    repositionOffscreen();
                    setSize(placedW, placedH);
                    revalidate();
                    repaint();
                }
            });
        }

        /** 拖宽光标（按内缘朝向）。 */
        private Cursor resizeCursor() {
            switch (dir) {
                case RIGHT: return Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR);
                case LEFT:  return Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR);
                case TOP:   return Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR);
                default:    return Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR);
            }
        }

        /**
         * 根据 GlassPane 尺寸计算抽屉卡片的位置和大小。
         * 宽度/高度会被钳制在合理范围内（最小值、最大值为宿主的 60%）。
         *
         * @param glassSize GlassPane 的当前尺寸
         */
        void placeIn(Dimension glassSize) {
            boolean horiz = (dir == Direction.LEFT || dir == Direction.RIGHT);
            int dim = size > 0 ? size : (horiz ? 360 : 280);
            if (horiz) {
                placedW = Math.max(240, Math.min(dim, Math.round(glassSize.width * 0.6f)));
                placedH = glassSize.height;
            } else {
                placedW = glassSize.width;
                placedH = Math.max(160, Math.min(dim, Math.round(glassSize.height * 0.6f)));
            }
            switch (dir) {
                case LEFT:   placedX = 0; placedY = 0; break;
                case RIGHT:  placedX = glassSize.width - placedW; placedY = 0; break;
                case TOP:    placedX = 0; placedY = 0; break;
                case BOTTOM: placedX = 0; placedY = glassSize.height - placedH; break;
            }
            setBounds(placedX, placedY, placedW, placedH);
            repositionOffscreen();
        }

        /** 根据动画进度将卡片偏移到屏外位置（progress=0 时完全隐藏，progress=1 时完全显示）。 */
        private void repositionOffscreen() {
            // progress 0 → 全部在屏外；1 → 在 placedX/placedY
            int dx = 0, dy = 0;
            switch (dir) {
                case LEFT:   dx = -(int) (placedW * (1f - progress)); break;
                case RIGHT:  dx =  (int) (placedW * (1f - progress)); break;
                case TOP:    dy = -(int) (placedH * (1f - progress)); break;
                case BOTTOM: dy =  (int) (placedH * (1f - progress)); break;
            }
            offsetX = dx; offsetY = dy;
            setLocation(placedX + offsetX, placedY + offsetY);
        }

        /** 启动滑入动画（从屏外滑入到目标位置）。 */
        void startSlideIn() {
            slide.stop();
            progress = 0f;
            slide.go(0f, 1f);
        }

        /**
         * 启动滑出动画，动画完成后执行 after 回调。
         *
         * @param after 滑出动画完成后的回调
         */
        void startSlideOut(final Runnable after) {
            slide.stop();
            slide.go(progress, 0f, new Runnable() { public void run() { if (after != null) after.run(); }});
        }

        /** 停止当前滑入/滑出动画。 */
        void stopSlide() { slide.stop(); }

        /** A3：设置开发者锁（EDT）。 */
        void setUserClosable(boolean v) { userClosable = v; updateCloseAffordances(); }

        /** A3：开发者锁当前值。 */
        boolean isUserClosable() { return userClosable; }

        /** A3：用户关闭是否可用（抽屉无处理中语义；签名与 DialogCardPanel 对齐，FormDrawer 复用）。 */
        boolean isCancelUsable() { return userClosable; }

        /** W14-T5 统一 veto：设置拦截器（EDT；随卡片生命周期，null = 清除）。 */
        void setBeforeCloseHandler(BooleanSupplier h) { beforeCloseHandler = h; }

        /**
         * W14-T5 统一 veto 征询点（仅 {@code close(true)} 用户路径调用；程序 {@code close(false)} 不经此）：
         * handler null = 放行；{@code getAsBoolean()} = false 阻止；抛 RuntimeException
         * 按阻止处理并单行留痕（A6 同口径：附消息不打栈，无消息用静态回退文案）。
         */
        boolean beforeCloseAllowed() {
            if (beforeCloseHandler == null) return true;
            try {
                return beforeCloseHandler.getAsBoolean();
            } catch (RuntimeException ex) {
                LOG.warn("beforeCloseHandler threw (kept open): "
                        + (ex.getMessage() != null ? ex.getMessage() : "(无消息异常)"));
                return false;
            }
        }

        /** A3：按锁状态刷新 × 可用性。 */
        void updateCloseAffordances() {
            if (closeBtnRef != null) closeBtnRef.setEnabled(userClosable);
        }

        /** 关闭抽屉（用户路径经锁闸；openNew 的 closeHandler/Esc/遮罩均属用户路径）。 */
        void close() {
            close(true);
        }

        /**
         * @param userInitiated true = 用户路径（× /Esc/遮罩/取消按钮），受开发者锁与 W14-T5 统一
         *                      veto（beforeCloseHandler）约束；false = 程序路径（AstDrawer.close
         *                      静态门面），越锁越 veto 直关
         */
        void close(boolean userInitiated) {
            if (closing) return;                       // 幂等
            if (userInitiated) {
                if (!isCancelUsable()) return;
                if (!beforeCloseAllowed()) return;     // W14-T5 统一 veto（× /Esc/遮罩汇入点）
            }
            closing = true;
            if (onClose != null) onClose.run();
        }

        /** 构建抽屉内部布局：标题栏（标题文字 + 关闭按钮）+ 内容区域（可滚动）。 */
        private void buildLayout() {
            setLayout(new BorderLayout());
            AstDisplayComponent titleBar = new AstDisplayComponent() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    // 标题栏底 = 主题 overlaySurface（浮层表面：light 0xFFFFFF=浅色 fillBlank
                    // 零视觉变化；dark 0x262727 提亮一级，不再白底浅字且与窗口底分层）
                    g2.setColor(theme().getOverlaySurface());
                    g2.fillRect(0, 0, getWidth(), getHeight()-1);
                    g2.setColor(theme().getBorderBase());
                    g2.drawLine(0, getHeight()-1, getWidth(), getHeight()-1);
                    g2.setColor(theme().getTextPrimary());
                    assertContrast(theme().getTextPrimary(), theme().getOverlaySurface(), "AstDrawer title");
                    g2.setFont(theme().getFontLarge().deriveFont(Font.BOLD));
                    FontMetrics fm = g2.getFontMetrics();
                    int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    String t = title; int maxW = getWidth() - 56;
                    if (fm.stringWidth(t) > maxW) {
                        String ell = "\u2026";
                        while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) t = t.substring(0, t.length()-1);
                        t = t + ell;
                    }
                    g2.drawString(t, theme().getSpaceGroup(), baseY);
                    g2.dispose();
                }
                @Override public Dimension getPreferredSize() { return new Dimension(120, 48); }
                @Override public Dimension getMinimumSize() { return new Dimension(80, 48); }
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
                @Override protected void selfCheck() { }
            };
            titleBar.setLayout(new BorderLayout());
            // 关闭件（评审批 D）：自绘 36×36 × → 统一 AstCloseButton 20px（Dialog 同款）
            AstCloseButton closeBtn = new AstCloseButton(20);
            closeBtn.setOnClose(new Runnable() { public void run() { close(); }});
            closeBtnRef = closeBtn;
            titleBar.add(closeBtn, BorderLayout.EAST);
            JPanel leftFill = new JPanel(); leftFill.setOpaque(false); leftFill.setPreferredSize(new Dimension(6, 36));
            titleBar.add(leftFill, BorderLayout.WEST);
            add(titleBar, BorderLayout.NORTH);

            // body 区域：自动滚动
            JScrollPane sp = new JScrollPane(body, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(null); sp.setOpaque(false); sp.getViewport().setOpaque(false);
            sp.setBorder(BorderFactory.createEmptyBorder()); // 归零内衬：非间距值，用标准空边框（spec §9.3 结构例外）
            JPanel bodyWrap = new JPanel(new BorderLayout());
            int pad = theme().getSpaceGroup(); // 与 AstDialog body 同源
            bodyWrap.setBorder(new EmptyBorder(pad, pad, pad, pad));
            bodyWrap.setOpaque(false);
            bodyWrap.add(sp, BorderLayout.CENTER);
            add(bodyWrap, BorderLayout.CENTER);
        }

        /**
         * 计算首选尺寸，基于布局时确定的 placedW / placedH。
         *
         * @return 首选尺寸
         */
        @Override public Dimension getPreferredSize() {
            return new Dimension(placedW > 0 ? placedW : 360, placedH > 0 ? placedH : 480);
        }
        @Override public Dimension getMinimumSize() { return new Dimension(240, 120); }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        /** 绘制抽屉卡片背景（overlaySurface 圆角矩形：light 0xFFFFFF=浅色 fillBlank 零视觉变化；
         *  dark 0x262727 提亮一级）和边框，透明度随动画进度变化。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float progress = this.progress;
            int a = Math.min(255, Math.max(0, Math.round(255f * progress)));
            Color fb = theme().getOverlaySurface();
            Color bg = new Color(fb.getRed(), fb.getGreen(), fb.getBlue(), a);
            // 贴边侧两角直角、朝内容一侧两角圆角（评审查报告：注释称仅外侧圆角、实际四角全圆，
            // 贴屏幕边的圆角露出背后页面破坏「抽屉从边缘滑出」隐喻）
            int r = theme().getRadiusBase() * 2;
            Shape shape = cardShape(0.5f, 0.5f, getWidth() - 1.5f, getHeight() - 1.5f, r, dir);
            g2.setColor(bg);
            g2.fill(shape);
            Color bb = theme().getBorderBase();
            g2.setColor(new Color(bb.getRed(), bb.getGreen(), bb.getBlue(), a));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
            g2.dispose();
        }

        /**
         * 抽屉卡片轮廓：贴屏幕边的两个角直角，另一侧两个角圆角（评审批 D）。
         * RIGHT=右缘贴边（左两角圆）、LEFT=左缘贴边（右两角圆）、TOP=顶缘贴边（下两角圆）、
         * BOTTOM=底缘贴边（上两角圆）。包私有供 selfCheck 像素断言。
         * 注：每个角由"该角朝内容侧"独立判定 —— 原实现把左上角挂在 topRound、右下角挂在
         * bottomRound 上，贴边 RIGHT 时左上角漏圆成直角（评审批 D 悬空项修复）。
         */
        static Shape cardShape(float x, float y, float w, float h, float r, Direction dir) {
            boolean leftRound = dir == Direction.RIGHT;   // 左缘朝内容 → 左两角圆
            boolean rightRound = dir == Direction.LEFT;   // 右缘朝内容 → 右两角圆
            boolean topRound = dir == Direction.BOTTOM;   // 顶缘朝内容 → 上两角圆
            boolean bottomRound = dir == Direction.TOP;   // 底缘朝内容 → 下两角圆
            boolean tl = leftRound || topRound;           // 左上角圆
            boolean tr = rightRound || topRound;          // 右上角圆
            boolean br = rightRound || bottomRound;       // 右下角圆
            boolean bl = leftRound || bottomRound;        // 左下角圆
            java.awt.geom.Path2D p = new java.awt.geom.Path2D.Float();
            p.moveTo(x + (tl ? r : 0), y);
            p.lineTo(x + w - (tr ? r : 0), y);
            if (tr) { p.quadTo(x + w, y, x + w, y + r); } else { p.lineTo(x + w, y); }
            p.lineTo(x + w, y + h - (br ? r : 0));
            if (br) { p.quadTo(x + w, y + h, x + w - r, y + h); } else { p.lineTo(x + w, y + h); }
            p.lineTo(x + (bl ? r : 0), y + h);
            if (bl) { p.quadTo(x, y + h, x, y + h - r); } else { p.lineTo(x, y + h); }
            p.lineTo(x, y + (tl ? r : 0));
            if (tl) { p.quadTo(x, y, x + r, y); } else { p.lineTo(x, y); }
            p.closePath();
            return p;
        }

        @Override protected void selfCheck() { }
    }

    /**
     * 在容器树中递归查找指定文字的 JLabel。
     *
     * @param c    起始容器
     * @param text 要匹配的文字
     * @return 找到的 JLabel，未找到返回 null
     */
    private static JLabel findLabel(Container c, String text) {
        if (c == null) return null;
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof JLabel && text.equals(((JLabel) ch).getText())) return (JLabel) ch;
            if (ch instanceof Container) { JLabel r = findLabel((Container) ch, text); if (r != null) return r; }
        }
        return null;
    }

    /**
     * 构造一个 MOUSE_PRESSED 事件，供 self-check 直接派发到 GlassPane 模拟「点击遮罩/卡片」。
     * <p>
     * 注意：坐标相对事件源（GlassPane）计算，与 {@code DrawerPanel.getBounds()}（相对其父 GlassPane）处于同一坐标系，
     * 因此可以在自检里直接断言「落点是否在卡片 bounds 内」。
     */
    private static MouseEvent mousePress(Component c, int x, int y) {
        return new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, x, y, 1, false, MouseEvent.BUTTON1);
    }

    /** A3 自检辅助：BFS 找抽屉卡片内的 ×。 */
    private static AstCloseButton findCloseButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstCloseButton) return (AstCloseButton) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    // --- self-check ---
    static void selfCheck() {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        boolean threw = false;
        try { AstDrawer.show(null, Direction.RIGHT, "x", new JPanel()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null owner"; threw = false;
        try { AstDrawer.show(new JFrame(), null, "x", new JPanel()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null dir"; threw = false;
        try { AstDrawer.show(new JFrame(), Direction.RIGHT, null, new JPanel()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title"; threw = false;
        try { AstDrawer.show(new JFrame(), Direction.RIGHT, "x", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null body"; threw = false;
        try { AstDrawer.show(new Window((Frame)null) {}, Direction.RIGHT, "x", new JPanel()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "non-RPC owner";
        // A3：编程式关闭三件套的 IAE 守卫（与 AstDialog 同口径）
        threw = false;
        try { AstDrawer.close(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer close(null) IAE"; threw = false;
        try { AstDrawer.isShowing(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer isShowing(null) IAE"; threw = false;
        try { AstDrawer.setUserCloseEnabled(null, false); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer setUserCloseEnabled(null) IAE";
        AstDrawer.close(new Window((Frame)null) {});                 // 非 RPC：无操作
        assert !AstDrawer.isShowing(new Window((Frame)null) {});     // 非 RPC：false

        // 评审批 D：贴边侧两角直角（几何断言：RIGHT 卡片右上角 (w-2,2) 在轮廓内、左上角圆角切角）
        // 注：quad 圆角在对角线方向只切到 (1.5,1.5)（r=4），(2,2) 仍在轮廓内，
        //     探针取 (1.2,1.2) —— 直角时在轮廓内、圆角时在轮廓外。
        {
            java.awt.geom.Rectangle2D bounds = new java.awt.geom.Rectangle2D.Float(0, 0, 100, 200);
            Shape rightCard = DrawerPanel.cardShape(0.5f, 0.5f, 99.5f, 199.5f, 4, Direction.RIGHT);
            assert rightCard.contains(97, 2) : "RIGHT 卡片右上角应直角（贴边侧）";
            assert !rightCard.contains(1.2, 1.2) : "RIGHT 卡片左上角应圆角（r=4 时 (1.2,1.2) 在轮廓外）";
            assert rightCard.contains(2, 2 + 4 + 1) : "RIGHT 卡片左缘圆角下方应覆盖";
        }

        final Throwable[] err = {null};
        final boolean[] closed = {false};
        final JFrame[] jfHolder = {null};
        final DrawerPanel[] cardHolder = {null};
        final java.awt.FocusTraversalPolicy[] savedPolicy = {null};
        try {
            // 1) EDT：创建窗体 + 显示抽屉
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    jfHolder[0] = new JFrame("AstDrawer SC"); jfHolder[0].setSize(800, 600); jfHolder[0].setVisible(true);
                    savedPolicy[0] = jfHolder[0].getFocusTraversalPolicy();   // I2：陷阱装前 policy 快照
                    JLabel info = new JLabel("抽屉正文"); info.setForeground(org.swelement.core.theme.ThemeManager.getCurrent().getTextRegular());
                    AstDrawer.show(jfHolder[0], Direction.RIGHT, "详情标题", info, 360, new Runnable() { public void run() { closed[0] = true; }});
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> { Component gp0 = jfHolder[0].getGlassPane(); if (gp0 == null || !(gp0 instanceof Container)) return false; for (int i = 0; i < ((Container) gp0).getComponentCount(); i++) { Component ch = ((Container) gp0).getComponent(i); if (ch instanceof DrawerPanel && ch.getWidth() > 0 && ch.getHeight() > 0) return true; } return false; }, 3000, "drawer card mounted and laid out");
            // 2) EDT：断言 glass pane + 找到 card + 点击卡片内部不关 + 焦点陷阱
            //    （原「点击遮罩关闭」用例后移：中间插 A3 编程式关闭用例，其会关掉首卡，遮罩用例重开新卡验证）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Component gp = jfHolder[0].getGlassPane();
                    assert gp != null && gp.isVisible() : "glass pane visible";
                    Container c = (Container) gp;
                    for (int i = 0; i < c.getComponentCount(); i++) {
                        Component ch = c.getComponent(i);
                        if (ch instanceof DrawerPanel) { cardHolder[0] = (DrawerPanel) ch; break; }
                    }
                    assert cardHolder[0] != null : "drawer card 已挂载到 glass pane";
                    // 首次打开：body 子组件应已被 validate，可见且有非零尺寸
                    JLabel bodyLbl = findLabel(cardHolder[0], "抽屉正文");
                    assert bodyLbl != null : "body 标签应已挂载到抽屉";
                    assert bodyLbl.getWidth() > 0 && bodyLbl.getHeight() > 0 : "首次打开 body 应已完成布局（宽高>0），实际="
                            + bodyLbl.getWidth() + "x" + bodyLbl.getHeight();
                    // 2a) 负向：点击卡片内部不应关闭
                    java.awt.Rectangle cb = cardHolder[0].getBounds();
                    int inX = cb.x + cb.width / 2, inY = cb.y + cb.height / 2;
                    gp.dispatchEvent(mousePress(gp, inX, inY));
                    boolean stillOpen = false;
                    for (int i = 0; i < c.getComponentCount(); i++) {
                        if (c.getComponent(i) instanceof DrawerPanel) { stillOpen = true; break; }
                    }
                    assert stillOpen : "点击抽屉卡片内部不应关闭抽屉";
                    // I2 焦点陷阱：开抽屉期宿主 policy 为陷阱、首个焦点组件在抽屉卡内
                    java.awt.FocusTraversalPolicy pol = jfHolder[0].getFocusTraversalPolicy();
                    assert pol != savedPolicy[0] : "开抽屉期 policy 应为焦点陷阱";
                    java.awt.Component firstFocus = pol.getFirstComponent(jfHolder[0]);
                    assert firstFocus != null && SwingUtilities.isDescendingFrom(firstFocus, cardHolder[0])
                            : "陷阱首焦点应落在抽屉卡内, got=" + firstFocus;
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);

            // ---- A3：编程式关闭 / isShowing / 用户关闭锁 ----
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert AstDrawer.isShowing(jfHolder[0]) : "抽屉打开后 isShowing=true";
                    AstDrawer.setUserCloseEnabled(jfHolder[0], false);
                    assert !AstDrawer.isUserCloseEnabled(jfHolder[0]) : "开发者锁已置位";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            // 锁定期：× 关不掉（找 × 并 doClick）；Esc 直喂同链路被锁
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstCloseButton x = findCloseButton(cardHolder[0]);
                    assert x != null : "找到抽屉 ×";
                    assert !x.isEnabled() : "锁定期抽屉 × 应禁用";
                    x.doClick();
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            AwaitUtil.edtAwait(() -> AstDrawer.isShowing(jfHolder[0]), 3000, "锁定期抽屉仍在（× 无效）");
            // Esc（gp WHEN_IN_FOCUSED_WINDOW action）锁定路径：直接调 action 验证（平台差异免疫）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.ActionMap am = ((javax.swing.JComponent) jfHolder[0].getGlassPane()).getActionMap();
                    javax.swing.Action a = am != null ? am.get("ast-drawer-close") : null;
                    if (a != null) a.actionPerformed(new ActionEvent(this, 0, "esc"));
                    assert AstDrawer.isShowing(jfHolder[0]) : "锁定期 Esc 不应关抽屉";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            // 解锁恢复（对齐 Dialog 侧「解锁后按钮恢复」断言），再锁回供下方越锁关闭用例
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDrawer.setUserCloseEnabled(jfHolder[0], true);
                    assert AstDrawer.isUserCloseEnabled(jfHolder[0]) : "解锁后 isUserCloseEnabled=true";
                    AstCloseButton xr = findCloseButton(cardHolder[0]);
                    assert xr != null && xr.isEnabled() : "解锁后抽屉 × 恢复可用";
                    AstDrawer.setUserCloseEnabled(jfHolder[0], false);
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            // 程序路径越锁：锁未解，代码 close 直关 → onClosed 回调（closed[0] 在首个用例已注册）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDrawer.close(jfHolder[0]);
            }});
            AwaitUtil.edtAwait(() -> !AstDrawer.isShowing(jfHolder[0]), 3000, "代码 close 越锁关闭抽屉");
            AwaitUtil.edtAwait(() -> closed[0], 3000, "代码 close 触发 onClosed");

            // 2b) 正向：解锁状态点遮罩（半透明黑区）仍可关（A3 用例已代码关掉首卡，这里重开一张未锁新卡）
            closed[0] = false;
            cardHolder[0] = null;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDrawer.show(jfHolder[0], Direction.RIGHT, "详情标题", new JLabel("抽屉正文"), 360,
                            new Runnable() { public void run() { closed[0] = true; }});
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> { Component gp0 = jfHolder[0].getGlassPane(); if (gp0 == null || !(gp0 instanceof Container)) return false; for (int i = 0; i < ((Container) gp0).getComponentCount(); i++) { Component ch = ((Container) gp0).getComponent(i); if (ch instanceof DrawerPanel && ch.getWidth() > 0 && ch.getHeight() > 0) return true; } return false; }, 3000, "drawer card mounted and laid out");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Component gp = jfHolder[0].getGlassPane();
                    Container c = (Container) gp;
                    for (int i = 0; i < c.getComponentCount(); i++) {
                        Component ch = c.getComponent(i);
                        if (ch instanceof DrawerPanel) { cardHolder[0] = (DrawerPanel) ch; break; }
                    }
                    assert cardHolder[0] != null : "遮罩用例抽屉卡应挂载到 glass pane";
                    java.awt.Rectangle cb = cardHolder[0].getBounds();
                    int maskX = Math.max(1, cb.x / 2), maskY = Math.max(1, cb.y + cb.height / 2);
                    assert !cb.contains(maskX, maskY) : "遮罩测试点必须落在卡片之外，实际 card=" + cb;
                    gp.dispatchEvent(mousePress(gp, maskX, maskY));
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> closed[0] && jfHolder[0].getFocusTraversalPolicy() == savedPolicy[0], 3000, "drawer closed and policy restored");
            if (err[0] == null) assert closed[0] : "点击遮罩应关闭抽屉并触发 onClosed 回调";
            // I2 焦点陷阱：关卡后 policy 应还原
            if (err[0] == null) SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert jfHolder[0].getFocusTraversalPolicy() == savedPolicy[0]
                        : "关抽屉后 policy 应还原安装前引用";
            }});
            // 2c) 重新打开，继续验证 close() 路径未被破坏
            closed[0] = false;
            cardHolder[0] = null;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JLabel info2 = new JLabel("抽屉正文2");
                    AstDrawer.show(jfHolder[0], Direction.RIGHT, "详情标题", info2, 360,
                            new Runnable() { public void run() { closed[0] = true; }});
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> { Component gp0 = jfHolder[0].getGlassPane(); if (gp0 == null || !(gp0 instanceof Container)) return false; for (int i = 0; i < ((Container) gp0).getComponentCount(); i++) { Component ch = ((Container) gp0).getComponent(i); if (ch instanceof DrawerPanel && ch.getWidth() > 0 && ch.getHeight() > 0) return true; } return false; }, 3000, "drawer card mounted and laid out");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Container c = (Container) jfHolder[0].getGlassPane();
                    for (int i = 0; i < c.getComponentCount(); i++) {
                        Component ch = c.getComponent(i);
                        if (ch instanceof DrawerPanel) { cardHolder[0] = (DrawerPanel) ch; break; }
                    }
                    assert cardHolder[0] != null : "重新打开的 drawer card 应挂载到 glass pane";
                    cardHolder[0].close(); // 触发 slide out → onClosed
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> closed[0] && jfHolder[0].getFocusTraversalPolicy() == savedPolicy[0], 3000, "drawer closed and policy restored");
            if (err[0] == null) assert closed[0] : "onClosed 回调执行";

            // ---- II1 边缘拖宽：默认关 → 开启后内缘拖拽 +100 拖宽并贴右缘锚定 ----
            assert !AstDrawer.isResizeEnabled() : "边缘拖宽默认关";
            AstDrawer.setResizeEnabled(true);
            closed[0] = false;
            cardHolder[0] = null;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDrawer.show(jfHolder[0], Direction.RIGHT, "拖宽", new JLabel("rw"), 360, null);
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> { Component gp0 = jfHolder[0].getGlassPane(); if (gp0 == null || !(gp0 instanceof Container)) return false; for (int i2 = 0; i2 < ((Container) gp0).getComponentCount(); i2++) { Component ch = ((Container) gp0).getComponent(i2); if (ch instanceof DrawerPanel) return ((DrawerPanel) ch).progress >= 0.999f; } return false; }, 3000, "resize-drawer slide-in finished (progress=1)");
            final Throwable[] rwErr = {null};
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Container c = (Container) jfHolder[0].getGlassPane();
                    DrawerPanel rw = null;
                    for (int i = 0; i < c.getComponentCount(); i++) {
                        if (c.getComponent(i) instanceof DrawerPanel) { rw = (DrawerPanel) c.getComponent(i); break; }
                    }
                    assert rw != null : "拖宽测试抽屉卡应挂载";
                    assert rw.placedW == 360 : "初始宽应为 360, got " + rw.placedW;
                    long now = System.currentTimeMillis();
                    int midY = Math.max(1, rw.getHeight() / 2);
                    rw.dispatchEvent(new MouseEvent(rw, MouseEvent.MOUSE_PRESSED, now,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 2, midY, 1, false, MouseEvent.BUTTON1));
                    rw.dispatchEvent(new MouseEvent(rw, MouseEvent.MOUSE_DRAGGED, now + 20,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, -98, midY, 0, false));
                    rw.dispatchEvent(new MouseEvent(rw, MouseEvent.MOUSE_RELEASED, now + 40, 0,
                            -98, midY, 1, false, MouseEvent.BUTTON1));
                    assert rw.placedW == 460 : "拖拽 +100 后宽应为 460, got " + rw.placedW;
                    assert rw.getWidth() == 460 : "bounds 宽应同步 460, got " + rw.getWidth();
                    assert rw.getX() == c.getWidth() - 460 : "右缘锚定应贴边, got x=" + rw.getX();
                } catch (Throwable t) { rwErr[0] = t; }
            }});
            if (rwErr[0] != null) throw new RuntimeException(rwErr[0]);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    for (int i = 0; i < ((Container) jfHolder[0].getGlassPane()).getComponentCount(); i++) {
                        Component ch = ((Container) jfHolder[0].getGlassPane()).getComponent(i);
                        if (ch instanceof DrawerPanel) { ((DrawerPanel) ch).close(); break; }
                    }
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) AwaitUtil.edtAwait(() -> { Component gp0 = jfHolder[0].getGlassPane(); if (!(gp0 instanceof Container)) return true; for (int i = 0; i < ((Container) gp0).getComponentCount(); i++) { if (((Container) gp0).getComponent(i) instanceof DrawerPanel) return false; } return true; }, 3000, "drawer card removed after close");
            AstDrawer.setResizeEnabled(false);   // 现场恢复
            // 3) 替换测试：先开 LEFT（带 onClosed），再用 TOP 替换 → LEFT 的 onClosed 应触发
            closed[0] = false;
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDrawer.show(jfHolder[0], Direction.LEFT, "左侧", new JLabel("左"), 280, new Runnable() { public void run() { closed[0] = true; }});
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) Thread.sleep(60);
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDrawer.show(jfHolder[0], Direction.TOP, "上", new JLabel("上"), 200, null);
                } catch (Throwable t) { err[0] = t; }
            }});
            // 替换路径同步触发旧抽屉 onClosed，无需等动画
            if (err[0] == null) assert closed[0] : "旧抽屉关闭后回调";
            SwingUtilities.invokeAndWait(new Runnable() { public void run() { jfHolder[0].dispose(); }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 离屏绘制 DrawerPanel 校验对比度断言
        DrawerPanel card = new DrawerPanel(Direction.RIGHT, "标题", new JLabel("body"), 360, new Dimension(800, 600), null, null);
        card.placeIn(new Dimension(800, 600));
        card.progress = 1f;
        card.setSize(card.placedW, card.placedH);
        card.setLocation(card.placedX, card.placedY);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, card.placedW), Math.max(1, card.placedH), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { card.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(10, 10); int a = (px >>> 24) & 0xFF;
        assert a > 120 : "DrawerPanel 绘制不透明 alpha=" + a;

        // ---- 暗色分层：卡片底 overlaySurface 化后，深色主题下抽屉卡片底应为 overlaySurface ----
        // （= 0x262727 提亮一级，与窗口底 fillBlank 0x141414 分层；离屏采样验证 → finally 恢复主题）
        String savedDrTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        final Throwable[] drDarkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = org.swelement.core.theme.ThemeManager.getCurrent().getOverlaySurface();
                    DrawerPanel dcard = new DrawerPanel(Direction.RIGHT, "标题", new JLabel("body"),
                            360, new Dimension(800, 600), null, null);
                    dcard.placeIn(new Dimension(800, 600));
                    dcard.progress = 1f;
                    dcard.setSize(dcard.placedW, dcard.placedH);
                    dcard.setLocation(dcard.placedX, dcard.placedY);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            Math.max(1, dcard.placedW), Math.max(1, dcard.placedH),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dcard.paint(dgg); } finally { dgg.dispose(); }
                    // 标题栏左缘底色区（标题文字自 x=24 起）采样 == overlaySurface
                    int dpx = dimg.getRGB(10, 10);
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 抽屉卡片底应为 overlaySurface, px=" + dpx;
                }
            } catch (Throwable t) { drDarkErr[0] = t; }
        }}); } catch (Throwable t) { drDarkErr[0] = t; }
        if (!savedDrTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
            org.swelement.core.theme.ThemeManager.setCurrent(savedDrTheme);
        }
        if (drDarkErr[0] != null) throw new RuntimeException(drDarkErr[0]);
        assert savedDrTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                : "Drawer dark 分支后主题现场应恢复";

        // ---- W14-T5 veto：beforeCloseHandler=false → ×/Esc/遮罩三路全拦（统一契约，与 AstDialog
        //      同名 API 同语义）；程序 close 不征询不受拦。三路独立实例逐一钉死（收集器汇总）。----
        final Throwable[] dverr = {null};
        final java.util.List<String> dvFails = new java.util.ArrayList<String>();
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                final JFrame vf = new JFrame("Drawer veto"); vf.setSize(800, 600); vf.setVisible(true);
                final boolean[] dclosed = {false};
                final int[] dconsults = {0};
                // 路径①：× —— handler false 拦截 + 必被征询
                AstDrawer.show(vf, Direction.RIGHT, "veto-x", new JLabel("body"), 360,
                        new Runnable() { public void run() { dclosed[0] = true; }});
                AwaitUtil.edtAwait(() -> AstDrawer.currentDrawer(vf) != null, 3000, "veto-x drawer mounted");
                AstDrawer.setBeforeCloseHandler(vf, () -> { dconsults[0]++; return false; });
                AstCloseButton vx = findCloseButton(AstDrawer.currentDrawer(vf));
                assert vx != null : "veto × present";
                vx.doClick();
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (dconsults[0] == 0) dvFails.add("×: handler 未被征询");
                if (!AstDrawer.isShowing(vf)) dvFails.add("×: handler=false 仍被关闭");
                AstDrawer.close(vf);   // 程序口：不受拦
                AwaitUtil.edtAwait(() -> !AstDrawer.isShowing(vf) && dclosed[0], 3000, "veto-x program close passes veto");
                // 路径②：Esc（gp WHEN_IN_FOCUSED_WINDOW action 直派——文件既有先例）
                dclosed[0] = false; dconsults[0] = 0;
                AstDrawer.show(vf, Direction.RIGHT, "veto-esc", new JLabel("body"), 360,
                        new Runnable() { public void run() { dclosed[0] = true; }});
                AwaitUtil.edtAwait(() -> AstDrawer.currentDrawer(vf) != null, 3000, "veto-esc drawer mounted");
                AstDrawer.setBeforeCloseHandler(vf, () -> { dconsults[0]++; return false; });
                javax.swing.ActionMap dam = ((javax.swing.JComponent) vf.getGlassPane()).getActionMap();
                javax.swing.Action da = dam != null ? dam.get("ast-drawer-close") : null;
                if (da != null) da.actionPerformed(new ActionEvent(this, 0, "esc"));
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (dconsults[0] == 0) dvFails.add("Esc: handler 未被征询");
                if (!AstDrawer.isShowing(vf)) dvFails.add("Esc: handler=false 仍被关闭");
                AstDrawer.close(vf);
                AwaitUtil.edtAwait(() -> !AstDrawer.isShowing(vf), 3000, "veto-esc cleanup");
                // 路径③：遮罩（卡外 dispatchEvent——文件既有 mousePress 口径）
                dclosed[0] = false; dconsults[0] = 0;
                AstDrawer.show(vf, Direction.RIGHT, "veto-mask", new JLabel("body"), 360,
                        new Runnable() { public void run() { dclosed[0] = true; }});
                AwaitUtil.edtAwait(() -> AstDrawer.currentDrawer(vf) != null, 3000, "veto-mask drawer mounted");
                AstDrawer.setBeforeCloseHandler(vf, () -> { dconsults[0]++; return false; });
                Component vgp = vf.getGlassPane();
                java.awt.Rectangle vcb = AstDrawer.currentDrawer(vf).getBounds();
                int vmx = Math.max(1, vcb.x / 2), vmy = Math.max(1, vcb.y + vcb.height / 2);
                assert !vcb.contains(vmx, vmy) : "遮罩测试点必须落在卡片之外";
                vgp.dispatchEvent(mousePress(vgp, vmx, vmy));
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                if (dconsults[0] == 0) dvFails.add("遮罩: handler 未被征询");
                if (!AstDrawer.isShowing(vf)) dvFails.add("遮罩: handler=false 仍被关闭");
                AstDrawer.close(vf);
                AwaitUtil.edtAwait(() -> !AstDrawer.isShowing(vf), 3000, "veto-mask cleanup");
                // 正钉：handler=true 放行（遮罩可关，且必被征询）
                dclosed[0] = false; dconsults[0] = 0;
                AstDrawer.show(vf, Direction.RIGHT, "veto-pass", new JLabel("body"), 360,
                        new Runnable() { public void run() { dclosed[0] = true; }});
                AwaitUtil.edtAwait(() -> AstDrawer.currentDrawer(vf) != null, 3000, "veto-pass drawer mounted");
                AstDrawer.setBeforeCloseHandler(vf, () -> { dconsults[0]++; return true; });
                Component pgp = vf.getGlassPane();
                java.awt.Rectangle pcb = AstDrawer.currentDrawer(vf).getBounds();
                int pmx = Math.max(1, pcb.x / 2), pmy = Math.max(1, pcb.y + pcb.height / 2);
                pgp.dispatchEvent(mousePress(pgp, pmx, pmy));
                AwaitUtil.edtAwait(() -> dclosed[0] && !AstDrawer.isShowing(vf), 3000, "handler=true mask closes");
                if (dconsults[0] == 0) dvFails.add("handler=true: 遮罩未征询 handler");
                // null = 清除拦截（Esc 直关，不再征询）
                dclosed[0] = false; dconsults[0] = 0;
                AstDrawer.show(vf, Direction.RIGHT, "veto-null", new JLabel("body"), 360,
                        new Runnable() { public void run() { dclosed[0] = true; }});
                AwaitUtil.edtAwait(() -> AstDrawer.currentDrawer(vf) != null, 3000, "veto-null drawer mounted");
                AstDrawer.setBeforeCloseHandler(vf, null);
                javax.swing.ActionMap nam = ((javax.swing.JComponent) vf.getGlassPane()).getActionMap();
                javax.swing.Action na = nam != null ? nam.get("ast-drawer-close") : null;
                if (na != null) na.actionPerformed(new ActionEvent(this, 0, "esc"));
                AwaitUtil.edtAwait(() -> dclosed[0] && !AstDrawer.isShowing(vf), 3000, "null handler clears veto");
                if (dconsults[0] != 0) dvFails.add("null handler: 不应再征询");
                // 守卫：null owner → IAE
                boolean vthrew = false;
                try { AstDrawer.setBeforeCloseHandler(null, () -> true); } catch (IllegalArgumentException iae) { vthrew = true; }
                if (!vthrew) dvFails.add("setBeforeCloseHandler(null owner) 应抛 IAE");
                vf.dispose();
            } catch (Throwable t) { dverr[0] = t; }
        }}); } catch (Throwable t) { dverr[0] = t; }
        if (dverr[0] != null) throw new RuntimeException(dverr[0]);
        assert dvFails.isEmpty() : "W14-T5 Drawer veto 三路拦截钉失败: " + dvFails;

        System.out.println("AstDrawer self-check OK");
    }
    /**
     * 自检入口：执行类级 {@code selfCheck}。
     */
    public static void main(String[] args) { selfCheck(); }
}
