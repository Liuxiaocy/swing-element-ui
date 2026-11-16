package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.PopupPositioner;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * 全局消息 Toast（不拦截后台操作）。
 * 默认：顶部居中（TOP_CENTER），3s 自动关闭，淡出动画 + 下滑进入。
 *   AstMessage.show(frame, MessageType.SUCCESS, "保存成功");
 *   AstMessage.show(frame, MessageType.INFO, "自定义时长", 800);
 */
public class AstMessage {
    public enum MessageType { INFO, SUCCESS, WARNING, ERROR }

    /**
     * 同一条 Toast 的浮层 / 屏幕级宿主 / 自动关闭定时器。
     * <p>
     * <b>宿主是屏幕级 {@link ScreenLayer} 而不再是 owner 的 JLayeredPane</b> ——
     * 原先挂在 JLayeredPane 上会被 owner 窗口边界裁剪，表现为「面板不放大就看不到消息」。
     */
    static final class Toast {
        AnimatedPopup popup;
        ScreenLayer layer;
        Timer timer;
        /** key 合并语义（AntD message）：非空时同 owner 同 key 的 show 复位本条时长并置顶。 */
        String key;
        String text;
        Toast(AnimatedPopup p, ScreenLayer l) { popup = p; layer = l; }
    }

    // Track open toasts per owner → next Y position offset
    private static final IdentityHashMap<Window, List<Toast>> openPerOwner =
            new IdentityHashMap<Window, List<Toast>>();
    /** 每 owner 可见上限（O8.1）：超出的 show 进入 FIFO 队列，任一可见项关闭后弹出队首。 */
    private static int maxVisible = 4;
    /** per-owner 待显示队列（与 openPerOwner 平行，键为同一 Window 实例）。 */
    private static final IdentityHashMap<Window, ArrayDeque<Pending>> pendingPerOwner =
            new IdentityHashMap<Window, ArrayDeque<Pending>>();
    /** 已挂 owner 关闭清理钩子的窗口（防重复挂）。 */
    private static final IdentityHashMap<Window, Boolean> closeHookAttached =
            new IdentityHashMap<Window, Boolean>();

    /**
     * owner 关闭即清算注册表与屏幕级窗口（审核 F09 强引用泄漏修复：注册表持 Window
     * 强引用，原先仅在下次 show 时惰性 purge——owner 关闭后不再 show 则 Toast/定时器
     * 永久滞留）。windowClosed 在 dispose 时触发；清空注册表、停定时器、收起屏幕级窗口。
     */
    private static void attachOwnerCloseCleanup(final Window owner) {
        if (closeHookAttached.containsKey(owner)) return;
        closeHookAttached.put(owner, Boolean.TRUE);
        owner.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) {
                List<Toast> open = openPerOwner.remove(owner);
                if (open != null) {
                    for (Toast t : open) {
                        if (t.timer != null) t.timer.stop();
                        try { t.popup.setVisible(false); } catch (Throwable ignore) { }
                        try { t.layer.dispose(); } catch (Throwable ignore) { }
                    }
                }
                pendingPerOwner.remove(owner);
                closeHookAttached.remove(owner);
            }
        });
    }
    private static final int TOAST_OFFSET = 56; // vertical spacing per stacked toast
    private static final int DEFAULT_DURATION = 3000;

    /**
     * 显示 toast 消息（默认时长 3000ms、无合并 key）。
     *
     * @param owner 宿主窗口（须为 RootPaneContainer）
     * @param type  消息类型（图标/主题色）
     * @param text  正文
     */
    public static void show(Window owner, MessageType type, String text) {
        show(owner, type, text, DEFAULT_DURATION, null);
    }

    /**
     * 显示 toast 消息（无合并 key）。
     *
     * @param owner      宿主窗口（须为 RootPaneContainer）
     * @param type       消息类型
     * @param text       正文
     * @param durationMs 停留时长（ms；≤0 取默认 3000，实际下限 500）
     */
    public static void show(final Window owner, final MessageType type, final String text, int durationMs) {
        show(owner, type, text, durationMs, null);
    }

    /**
     * key 合并语义（AntD message 对齐）：key 非空且同 owner 同 key 已可见 → 更新文本、
     * 复位存活时长并置顶（不新增条目、不参与超限排队）；否则正常入列。
     * 注：超限后进入 FIFO 队列的同 key 项不合并（队列保持 FIFO 语义）。
     */
    public static void show(final Window owner, final MessageType type, final String text, int durationMs, final String key) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (text == null) throw new IllegalArgumentException("text must not be null");
        if (durationMs <= 0) durationMs = DEFAULT_DURATION;
        if (durationMs < 500) durationMs = 500;
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be RootPaneContainer");
        if (!SwingUtilities.isEventDispatchThread()) {
            final int dur = durationMs;
            SwingUtilities.invokeLater(new Runnable() { public void run() { show(owner, type, text, dur, key); }});
            return;
        }
        attachOwnerCloseCleanup(owner);   // owner 关闭即清算（强引用泄漏修复）
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        // 上限排队（O8.1）：可见数已达 maxVisible 时把入参打包进 per-owner FIFO 队列，
        // 直接返回不显示；任一可见项关闭的动画收尾处 drain() 弹出队首一个。
        List<Toast> cur = openPerOwner.get(owner);
        if (cur != null) purgeDisposed(cur, owner);
        // key 合并判定（purge 之后、超限判定之前）：同 key 复位时长并置顶，恒不新增
        if (key != null && cur != null) {
            for (Toast t : cur) {
                if (key.equals(t.key)) {
                    if (t.popup.getContent().getComponent(0) instanceof ToastCard) {
                        ToastCard tc = (ToastCard) t.popup.getContent().getComponent(0);
                        tc.setText(text);
                        // 新文本宽度可能不同：窗口尺寸随新首选尺寸重设（含阴影补偿），再置顶重排
                        Rectangle mscreen = screenOf(owner);
                        int mpad = AnimatedPopup.shadowPad();
                        Dimension mwin = new Dimension(tc.getPreferredSize().width + 2 * mpad,
                                                       tc.getPreferredSize().height + 2 * mpad);
                        t.popup.setPreferredSize(tc.getPreferredSize());
                        t.layer.setContent(t.popup, mwin.width, mwin.height);
                    }
                    if (t.timer != null) { t.timer.setDelay(durationMs); t.timer.restart(); }
                    cur.remove(t);
                    cur.add(0, t);
                    repositionUpward(owner, cur);
                    return;
                }
            }
        }
        if (cur != null && cur.size() >= maxVisible) {
            ArrayDeque<Pending> q = pendingPerOwner.get(owner);
            if (q == null) { q = new ArrayDeque<Pending>(); pendingPerOwner.put(owner, q); }
            q.addLast(new Pending(owner, type, text, durationMs, key));   // W14-T5：key 随队列透传（drain 后 close(owner,key) 仍可达）
            return;
        }
        final ToastCard card = new ToastCard(type, text);
        final AnimatedPopup popup = new AnimatedPopup();
        // Toast 靠计时器自行消失，不参与「外部点击关闭」，否则触发按钮的 MOUSE_PRESSED
        // 会立刻打掉刚弹出的 Toast（旧根因：多次点击只剩最后一个 Toast 且位置持续下移）。
        popup.setDismissOnOutsideClick(false);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.TOOL);
        popup.getContent().setLayout(new BorderLayout());
        popup.getContent().add(card, BorderLayout.CENTER);
        popup.setPreferredSize(card.getPreferredSize());
        // Compute Y offset: existing open count × 56
        List<Toast> open = openPerOwner.get(owner);
        if (open == null) { open = new ArrayList<Toast>(); openPerOwner.put(owner, open); }
        final List<Toast> openList = open;
        purgeDisposed(openList, owner);
        int idx = openList.size();
        // Positioning: 基于 owner 所在屏幕顶端居中，叠加 idx × TOAST_OFFSET
        // 阴影补偿：AnimatedPopup 自带 shadowPad 外扩边框，窗口须比卡片大 2×shadowPad()，
        // 卡片才以其完整 preferred size 渲染（与无阴影边框时逐像素一致）；
        // 定位以含阴影的窗口为基准，与 repositionUpward 使用的 layer.getSize() 保持一致。
        Rectangle screen = screenOf(owner);
        int pad = AnimatedPopup.shadowPad();
        Dimension winSize = new Dimension(card.getPreferredSize().width + 2 * pad,
                                          card.getPreferredSize().height + 2 * pad);
        PopupPositioner pp = new PopupPositioner(winSize, screen);
        Rectangle invokerBounds = new Rectangle(owner.getLocationOnScreen(), owner.getSize());
        PopupPositioner.Result r = pp.calc(invokerBounds, AnimatedPopup.Direction.TOP_CENTER);
        Point screenPt = new Point(r.location.x, r.location.y + idx * TOAST_OFFSET);
        final ScreenLayer layer = ScreenLayer.forOwner(owner);
        final Toast toast = new Toast(popup, layer);
        toast.key = key;
        toast.text = text;
        layer.setContent(popup, winSize.width, winSize.height);
        layer.setScreenLocation(screenPt.x, screenPt.y);   // 屏幕坐标：不再换算进 JLayeredPane
        layer.show();
        openList.add(toast);
        card.startIn();
        // Auto close timer
        Timer closeT = new Timer(durationMs, null);
        closeT.setRepeats(false);
        toast.timer = closeT;                              // 关闭时统一 stop，避免残留定时器拖住 AWT 线程
        final ActionListener doHide = new ActionListener() { public void actionPerformed(ActionEvent e) {
            hideToast(owner, openList, toast);
        }};
        closeT.addActionListener(doHide);
        closeT.start();
    }

    /**
     * W14-T5：单条 Toast 隐藏（自动到期 doHide 与 {@link #close(Window, String)} 手动关闭
     * 共用同一收口；EDT 调用）——计时器停 → 淡出动画 → 收尾（移表/dispose/重排/drain）。
     */
    private static void hideToast(final Window owner, final List<Toast> openList, final Toast toast) {
        if (toast.timer != null) { try { toast.timer.stop(); } catch (Throwable ignore) { } }
        toast.popup.hideWithAnimation(new Runnable() { public void run() {
            openList.remove(toast);
            try { toast.layer.dispose(); } catch (Throwable ignore) { }
            repositionUpward(owner, openList);
            drain(owner);   // 移除收尾（自动到期/手动关闭路径共用）：弹出该 owner 队首待显示项
        }});
        // 兜底：hideWithAnimation 的回调在 180ms 关闭动画的 onComplete（或淡出被
        // 打断时的兜底路径）里执行，这里保证屏幕级窗口一定被释放，
        // 否则 AWT 事件线程（非 daemon）会让自检进程永不退出。
        // 该形态（回调未执行、popup 已无父容器）产生的死 Toast 条目依赖
        // purgeDisposed 统一清理（openPerOwner 陈旧条目 + 定时器残留）。
        if (toast.popup.getParent() == null) { try { toast.layer.dispose(); } catch (Throwable ignore) { } }
    }

    /** 每 owner 可见 Toast 上限（默认 4）。仅对之后的 show 生效，已在队列中的项不受影响。 */
    public static void setMaxVisible(int max) {
        if (max <= 0) throw new IllegalArgumentException("max must be > 0");
        maxVisible = max;
    }

    /**
     * W14-T5：按 key 手动关闭单条 Toast（key 复用 {@link #show(Window, MessageType, String, int, String)}
     * 入参；长驻提示「同步中…」任务完成后主动收掉）。key 合并语义下同 key 至多一条可见，
     * 关闭第一条匹配即该 key 的全部；hide 走 {@code hideToast} 同一收口（计时器停+淡出动画+
     * 移表/dispose/重排/drain，与自动到期逐字一致）。已关/未知 key 时 no-op（幂等）。
     * 非 EDT 自动转 EDT。
     *
     * @param owner 宿主窗口（null 抛 IllegalArgumentException）
     * @param key   show 时关联的 key（null 抛 IllegalArgumentException）
     * @throws IllegalArgumentException owner 或 key 为 null
     */
    public static void close(final Window owner, final String key) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (key == null) throw new IllegalArgumentException("key must not be null");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { close(owner, key); }});
            return;
        }
        List<Toast> open = openPerOwner.get(owner);
        if (open == null) return;
        purgeDisposed(open, owner);
        Toast hit = null;   // 先定位后关闭（hideToast 可同步收尾——禁动画时回调内即移表，边遍历边关会 CME）
        for (Toast t : open) {
            if (key.equals(t.key)) { hit = t; break; }
        }
        if (hit != null) hideToast(owner, open, hit);
    }

    /**
     * W14-T5：一键关闭该宿主全部可见 Toast（ElMessage.closeAll 等价物，切视图清屏用）。
     * 逐条走 {@code hideToast} 既有退出动画与收尾；超限排队的待显示项不受影响
     * （FIFO 语义保持——槽位空出后仍按原参数弹出，AntD message.clear 不清队列的同构口径）。
     * 该宿主无可见 Toast 时 no-op。非 EDT 自动转 EDT。
     *
     * @param owner 宿主窗口（null 抛 IllegalArgumentException）
     * @throws IllegalArgumentException owner 为 null
     */
    public static void closeAll(final Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { closeAll(owner); }});
            return;
        }
        List<Toast> open = openPerOwner.get(owner);
        if (open == null) return;
        purgeDisposed(open, owner);
        List<Toast> snapshot = new ArrayList<Toast>(open);   // 快照后逐条关闭（禁动画时同步移表防 CME）
        for (Toast t : snapshot) hideToast(owner, open, t);
    }

    /**
     * W14-T5：一键关闭当前活动窗口的全部 Toast（宿主同全局 {@code info()} 系便捷口径；
     * 无活动窗口时以 IAE 语义拒绝——与 {@link org.swelement.ui.AstNotification#dismissAll()} 同款）。
     *
     * @throws IllegalArgumentException 无活动窗口（宿主解析为 null）
     */
    public static void closeAll() { closeAll(activeWindow()); }

    /** AntD {@code message.info} 对应（信息提示）。合并语义见五参 {@link #show}。 */
    public static void info(Window owner, String text) { show(owner, MessageType.INFO, text); }
    /** AntD {@code message.success} 对应（成功提示）。 */
    public static void success(Window owner, String text) { show(owner, MessageType.SUCCESS, text); }
    /** AntD {@code message.warning} 对应（警告提示）。 */
    public static void warning(Window owner, String text) { show(owner, MessageType.WARNING, text); }
    /** AntD {@code message.error} 对应（错误提示）。 */
    public static void error(Window owner, String text) { show(owner, MessageType.ERROR, text); }

    /**
     * 活动窗口解析（全局挂载用，审核 F10 尾巴——AntD message 无 owner 全局用法）：
     * 活动窗口优先，退焦点窗口；均无返回 null（门面侧以 IAE 语义拒绝）。
     */
    private static Window activeWindow() {
        java.awt.KeyboardFocusManager kfm = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Window w = kfm.getActiveWindow();
        return w != null ? w : kfm.getFocusedWindow();
    }

    /** AntD {@code message.info(content)} 全局用法：自动解析活动窗口为宿主。 */
    public static void info(String text) { show(activeWindow(), MessageType.INFO, text); }
    /** AntD {@code message.success(content)} 全局用法。 */
    public static void success(String text) { show(activeWindow(), MessageType.SUCCESS, text); }
    /** AntD {@code message.warning(content)} 全局用法。 */
    public static void warning(String text) { show(activeWindow(), MessageType.WARNING, text); }
    /** AntD {@code message.error(content)} 全局用法。 */
    public static void error(String text) { show(activeWindow(), MessageType.ERROR, text); }

    /** 当前该 owner 上可见（仍在 openPerOwner 中）的 Toast 数。 */
    public static int getVisibleCount(Window owner) {
        List<Toast> l = openPerOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    /** 自检用：该 owner 待显示队列深度。 */
    static int pendingCount(Window owner) {
        ArrayDeque<Pending> q = pendingPerOwner.get(owner);
        return q == null ? 0 : q.size();
    }

    /** 自检用：该 owner 第 i 个可见 Toast 的文本（越界返回 null）。 */
    static String toastTextAt(Window owner, int i) {
        List<Toast> l = openPerOwner.get(owner);
        if (l == null || i < 0 || i >= l.size()) return null;
        return ((ToastCard) l.get(i).popup.getContent().getComponent(0)).text;
    }

    /**
     * 可见项移除动画收尾处调用（自动到期 doHide 的 hideWithAnimation 回调）：
     * 弹出该 owner 队列队首一个待显示项，按入队时的参数走既有 show 路径正常显示（含动画）；
     * owner 已不可见（disposed/隐藏）则清空其队列，避免残留引用。
     */
    private static void drain(Window owner) {
        if (owner == null) return;
        ArrayDeque<Pending> q = pendingPerOwner.get(owner);
        if (q == null || q.isEmpty()) return;
        if (!owner.isShowing()) {
            pendingPerOwner.remove(owner);
            List<Toast> stale = openPerOwner.get(owner);
            if (stale != null) purgeDisposed(stale, owner);   // 顺带清掉 openPerOwner 里的死条目（幂等）
            return;
        }
        List<Toast> open = openPerOwner.get(owner);
        int visible = open == null ? 0 : open.size();
        if (visible >= maxVisible) return;   // 如 maxVisible 被调小：队首留在队列，等下次移除
        Pending next = q.poll();
        if (q.isEmpty()) pendingPerOwner.remove(owner);
        next.showNow();
    }

    /** 队列项：入队时的 show 参数快照（duration 已钳位），drain 时按原参数重建显示。 */
    private static final class Pending {
        final Window owner;
        final MessageType type;
        final String text;
        final int durationMs;
        /** W14-T5：合并/关闭 key 随队列透传（drain 后不丢合并与 close(owner,key) 语义）。 */
        final String key;
        Pending(Window owner, MessageType type, String text, int durationMs, String key) {
            this.owner = owner; this.type = type; this.text = text; this.durationMs = durationMs;
            this.key = key;
        }
        void showNow() { AstMessage.show(owner, type, text, durationMs, key); }
    }

    /**
     * 清掉已释放/宿主已关的陈旧条目，避免堆叠位置被它们占住。
     * <p>
     * 处理完死条目后同步推进/清理该 owner 的待显示队列：可见项经其它路径死亡
     * （如宿主移动触发 AnimatedPopup 自动关闭、ScreenLayer 被 dispose）时不会走
     * 自动到期 doHide 的 drain 收尾，若不在 purge 时补一次 drain，FIFO 队列会永久
     * 滞留，pendingPerOwner 对已 dispose Window 的强引用也永不释放。
     * <p>
     * <b>必须先收集死条目再统一移除、队列只处理一次</b>：drain 的 showNow → show
     * 会嵌套调用 purgeDisposed 收缩同一 list，边遍历边移除会让外层索引失效
     * （IndexOutOfBoundsException）；先收集后移除则嵌套 show 看到的 list 已干净
     * （无死条目直接返回），从根上消除重入。
     */
    private static void purgeDisposed(List<Toast> list, Window owner) {
        List<Toast> dead = new ArrayList<Toast>();
        for (Toast t : list) {
            if (t.layer == null || t.layer.isDisposed()) {
                dead.add(t);
            }
        }
        if (dead.isEmpty()) return;
        for (Toast t : dead) {
            if (t.timer != null) { try { t.timer.stop(); } catch (Throwable ignore) { } }
            if (t.layer != null) { try { t.layer.dispose(); } catch (Throwable ignore) { } }
            list.remove(t);
        }
        if (owner != null && pendingPerOwner.containsKey(owner)) {
            if (!owner.isShowing()) pendingPerOwner.remove(owner);
            else drain(owner);   // 一次性弹出队首一个（FIFO，语义与关闭收尾一致）
        }
    }

    /** 仅供自检：强制关闭并释放全部 Toast（否则屏幕级窗口会让 AWT 线程常驻）。 */
    static void disposeAllForTest() {
        for (List<Toast> list : openPerOwner.values()) {
            for (Toast t : list) {
                if (t.timer != null) { try { t.timer.stop(); } catch (Throwable ignore) { } }
                if (t.layer != null) { try { t.layer.dispose(); } catch (Throwable ignore) { } }
            }
            list.clear();
        }
        openPerOwner.clear();
        pendingPerOwner.clear();
    }

    /** 自检用：当前该 owner 上仍未释放的 Toast 数。 */
    static int openCount(Window owner) {
        List<Toast> l = openPerOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    /** owner 所在屏幕边界（多显示器时定位在窗口所在屏，而非仅主屏）。 */
    private static Rectangle screenOf(Window owner) {
        GraphicsConfiguration gc = owner.getGraphicsConfiguration();
        if (gc != null) return gc.getBounds();
        return java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
    }

    private static void repositionUpward(Window owner, List<Toast> open) {
        // For toast index i, its y should be (base TOP_CENTER y) + i*TOAST_OFFSET
        if (open.isEmpty()) return;
        if (owner == null || !owner.isShowing()) return;
        try {
            Rectangle screen = screenOf(owner);
            Dimension size = open.get(0).layer.getSize();
            int baseX = screen.x + screen.width / 2 - size.width / 2;
            int baseY = screen.y + 20;
            for (int i = 0; i < open.size(); i++) {
                Toast t = open.get(i);
                if (t.layer == null || t.layer.isDisposed()) continue;
                t.layer.setScreenLocation(baseX, baseY + i * TOAST_OFFSET);   // 屏幕坐标，不做换算
            }
        } catch (Throwable ignore) { }
    }

    // ---------- Internal ToastCard paint component ----------
    static final class ToastCard extends AstAbstractComponent {
        final MessageType type;
        String text;

        /**
         * 卡片初始化：注册 in 入场过渡通道。
         */
        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("in", theme().getAnimBase(), Easing::easeOut);
        }

        /**
         * 卡片无独立自检（类级 selfCheck 覆盖；空实现防基类断言重复执行）。
         */
        @Override
        protected void selfCheck() {}

        ToastCard(MessageType t, String s) {
            type = t; text = s;
        }

        /** key 合并（AntD message）：更新正文并重绘。首选尺寸随之变化，由调用方重设窗口尺寸。 */
        void setText(String s) { text = s; revalidate(); repaint(); }

        void startIn() { anim.go("in", 0f, 1f); }

        /** S-9：toast 正文字体（small 档 14，正文行文字）；绘制/度量与 selfCheck 共用同一公式。 */
        Font bodyFont() { return theme().getFontSmall(); }

        /** toast 类型图标边长（px）。 */
        static final int ICON_SIZE = 24;
        /** toast 水平内边距（S2 token 化：字面 20 → md=16）。 */
        int padX() { return theme().getSpaceMd(); }
        /** 图标↔文字间距（S2 token 化：8 → sm=8，值不变）。 */
        int iconGap() { return theme().getSpaceSm(); }
        /** 文字起点 x：padX + 图标 + iconGap（绘制与首选宽同一公式，S2 对齐）。 */
        int textX() { return padX() + ICON_SIZE + iconGap(); }

        void setInProgress(float v) { anim.setProgress("in", v); }
        float getInProgress() { return anim.getProgress("in"); }

        @Override public Dimension getPreferredSize() {
            Font f = bodyFont(); // S-9：toast 正文行文字 → small 档 14（与绘制同度量）
            FontMetrics fm = getFontMetrics(f);
            int textW = fm.stringWidth(text);
            // S2：首选宽公式与绘制公式对齐——padX(16) + icon 24 + iconGap(8) + textW + padX(16)
            // （旧 32+12+8+textW+32 为历史图标 32 口径的陈旧账，绘制早已是 24 图标 + 20 内距）
            int w = padX() + ICON_SIZE + iconGap() + textW + padX();
            w = Math.max(280, Math.min(640, w));
            return new Dimension(w, 48);
        }
        @Override public Dimension getMinimumSize() { return new Dimension(280, 48); }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            // Toast card: fillBlank bg with 8px corner（light #FFFFFF 零变化；dark 下不再白卡）;
            // light 1px BORDER_BASE; left accent stripe of type color 4px wide
            int a = Math.min(255, Math.max(0, Math.round(255 * anim.getProgress("in"))));
            Color fb = theme().getFillBlank();
            Color bg = new Color(fb.getRed(), fb.getGreen(), fb.getBlue(), a);
            Color borderBase = theme().getBorderBase();
            Color border = new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), a);
            assertContrast(theme().getTextPrimary(), fb, "AstMessage toast text");
            // S-6 圆角语义统一：浮层档 arc=直径语义 radiusBase*2（半径 4px，与 Dialog/Popover 一致）
            int r = theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth()-1.5f, getHeight()-1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(border); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);
            // Left accent stripe 4px: type color, alpha = a（S-6：裁剪进圆角轮廓，不穿出圆角外）
            // WCAG 1.4.11 豁免（装饰/冗余）：左侧强调条与类型徽章为同一信息的视觉重复，
            // toast 正文文字承载全部信息；徽章为实心语义色小徽章家族（AstBadge/AstTag 同族例外，
            // 徽章内白色 glyph 为文字态，另有既有断言）。
            // 评审批 D：左侧 4px 强调竖条移除——类型语义由矢量图标色承载（反馈家族统一无竖条）
            Color accent = colorFor(type);
            Color accentA = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), a);
            g2.setColor(accentA);
            // 类型图标 24x24, left=20, vertical center：AstIcon 矢量绘制（实心类型色圆底/
            // 三角 + 白色符号），替代原「实心圆 + √/!/×/i 字符串字形」；WARNING 为实心三角
            // （Element WarningFilled 同构）。图标随入场动画整体淡入淡出。
            // 对比度豁免（WCAG 1.4.11 装饰/冗余）：正文文字承载类型与内容语义，
            // 符号为图形非文字，不适用 ≥4.5:1 文字对比度。
            int iconX = padX(), iconY = (getHeight() - ICON_SIZE) / 2;   // S2：left 字面 20 → padX()=16
            Graphics2D ig = (Graphics2D) g2.create();
            ig.setComposite(java.awt.AlphaComposite.SrcOver.derive(a / 255f));
            ig.translate(iconX, iconY);
            AstIcon.paintIcon(ig, typeIcon(type), accent, ICON_SIZE, 0f);
            ig.dispose();
            // Text right of icon, at textX() = padX + icon + gap（S2：与首选宽同公式）
            int tx = textX();
            Color textMain = theme().getTextPrimary();
            Color tc = new Color(textMain.getRed(), textMain.getGreen(), textMain.getBlue(), a);
            g2.setColor(tc);
            Font tf = bodyFont(); // S-9：toast 正文行文字 → small 档 14
            g2.setFont(tf);
            FontMetrics tm = g2.getFontMetrics(tf);
            int ty = (getHeight() - tm.getHeight())/2 + tm.getAscent();
            String shown = text;
            int maxW = Math.max(20, getWidth() - tx - padX());   // S2：右内距字面 20 → padX()=16
            if (tm.stringWidth(shown) > maxW) {
                String ell = "\u2026"; int ellW = tm.stringWidth(ell);
                while (shown.length() > 0 && tm.stringWidth(shown) + ellW > maxW) shown = shown.substring(0, shown.length()-1);
                shown = shown + ell;
            }
            g2.drawString(shown, tx, ty);
            g2.dispose();
        }

        Color colorFor(MessageType t) {
            switch (t) {
                case INFO: return theme().getInfo();   // S-7：INFO 语义色统一 info 灰（不再借 primary 蓝，与 AstAlert 同语）
                case SUCCESS: return theme().getSuccess();
                case WARNING: return theme().getWarning();
                case ERROR: return theme().getDanger();
            }
            return theme().getInfo();
        }
        /**
         * 消息类型 → AstIcon 矢量图标（替代原 i/√/!/× 字符串字形）。
         *
         * @param t 消息类型
         * @return 对应的 {@link AstIcon.Type}
         */
        static AstIcon.Type typeIcon(MessageType t) {
            switch (t) {
                case INFO: return AstIcon.Type.INFO;
                case SUCCESS: return AstIcon.Type.SUCCESS;
                case WARNING: return AstIcon.Type.WARNING;
                case ERROR: return AstIcon.Type.ERROR;
            }
            return AstIcon.Type.INFO;
        }
    }

    static void selfCheck() {
        // Null guards
        boolean threw = false;
        try { AstMessage.show(null, MessageType.INFO, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new JFrame(), null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new JFrame(), MessageType.INFO, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw; threw = false;
        try { AstMessage.show(new Window((Frame)null) { }, MessageType.INFO, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "non-RPC";

        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("AstMessage self-check OK (headless：跳过窗口定位断言)");
            return;
        }

        // ---- S-7 INFO 语义色统一：INFO Toast 渲染主色采样 == info token（公式级 + 渲染级），
        //      且不再出现 primary 墨（回归守卫）。ToastCard 离屏绘制即可，无需真实窗口。 ----
        final Throwable[] s7err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                ToastCard info = new ToastCard(MessageType.INFO, "提示");
                org.swelement.core.theme.Theme cur = org.swelement.core.theme.ThemeManager.getCurrent();
                // S-9 字号映射：toast 正文 = small 档 14（与绘制/度量共用 bodyFont 公式）
                assert info.bodyFont().getSize2D() == 14f
                        : "toast 正文字体应为 small 档 14, got " + info.bodyFont().getSize2D();
                assert info.colorFor(MessageType.INFO).getRGB()
                        == cur.getInfo().getRGB()
                        : "S-7 INFO colorFor 应为 info token, got " + info.colorFor(MessageType.INFO);
                Dimension tsz = info.getPreferredSize();
                info.setSize(tsz);
                info.setInProgress(1f);   // 入场动画拉满：accent/图标/文字以全 alpha 绘制
                BufferedImage timg = new BufferedImage(tsz.width, tsz.height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D tg = timg.createGraphics();
                try { info.paint(tg); } finally { tg.dispose(); }
                Color infoTok = cur.getInfo();
                Color pr = cur.getPrimary();
                int infoHits = 0, primaryHits = 0;
                for (int y = 0; y < tsz.height; y++) for (int x = 0; x < tsz.width; x++) {
                    Color p = new Color(timg.getRGB(x, y), true);
                    if (((p.getRGB() >>> 24) & 0xFF) < 200) continue;
                    int di = Math.abs(p.getRed()-infoTok.getRed()) + Math.abs(p.getGreen()-infoTok.getGreen())
                            + Math.abs(p.getBlue()-infoTok.getBlue());
                    if (di <= 60) infoHits++;
                    int dp = Math.abs(p.getRed()-pr.getRed()) + Math.abs(p.getGreen()-pr.getGreen())
                            + Math.abs(p.getBlue()-pr.getBlue());
                    if (dp <= 60) primaryHits++;
                }
                assert infoHits > 100
                        : "S-7 INFO Toast 强调条/图标应以 info token 渲染, hits=" + infoHits;
                assert primaryHits == 0
                        : "S-7 INFO Toast 不得残留 primary 墨（回归守卫）, hits=" + primaryHits;
            } catch (Throwable t) { s7err[0] = t; }
        }}); } catch (Throwable t) { s7err[0] = t; }
        if (s7err[0] != null) throw new RuntimeException(s7err[0]);

        final Throwable[] err = {null};
        final boolean[] asserted = {false};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = null;
            try {
                jf = new JFrame("Toast SC");
                // 关键：面板刻意缩到很小 —— 用户报的场景「面板不放大就无法看到通知」
                jf.setSize(240, 160);
                jf.setLocation(80, 80);
                jf.setVisible(true);

                AstMessage.show(jf, MessageType.SUCCESS, "保存成功");
                final JFrame tjf = jf;
                AwaitUtil.edtAwait(() -> openPerOwner.get(tjf) != null && openPerOwner.get(tjf).size() == 1, 3000, "1 toast shown");

                // (1) 不得再挂进 owner 的 JLayeredPane —— 那里会被窗口边界裁剪
                JLayeredPane lp = jf.getLayeredPane();
                int inLp = 0;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    if (lp.getComponent(i) instanceof AnimatedPopup) inLp++;
                }
                assert inLp == 0 : "Toast 不得挂在 owner 的 JLayeredPane 上（会被边界裁剪），实际=" + inLp;

                List<Toast> list = openPerOwner.get(jf);
                assert list != null && list.size() == 1 : "应有 1 条 Toast，实际 " + (list == null ? 0 : list.size());
                Toast t0 = list.get(0);
                assert !t0.layer.isDisposed() : "屏幕层不应已释放";
                assert t0.layer.isShowing() : "屏幕层窗口应可见";

                // (2) 顶部居中，且**在**这个小 owner 之外可达的屏幕位置上（旧实现会被裁掉）
                Point loc = t0.layer.getScreenLocation();
                Dimension sz = t0.layer.getSize();
                Rectangle scr = screenOf(jf);
                int expectX = scr.x + scr.width / 2 - sz.width / 2;
                assert Math.abs(loc.x - expectX) <= 2 : "Toast 顶部居中 x 应为 " + expectX + "，实际 " + loc.x;
                assert loc.x < jf.getX() || loc.x + sz.width > jf.getX() + jf.getWidth()
                        : "Toast 水平方向应超出这个小 owner（否则等于被裁剪）：Toast=["
                          + loc.x + "," + (loc.x + sz.width) + "]，owner=["
                          + jf.getX() + "," + (jf.getX() + jf.getWidth()) + "]";

                // (3) 离屏绘制：强制完全显示态后采样背景不透明度
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        sz.width, sz.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Rectangle oldB = t0.popup.getBounds();
                Container content = t0.popup.getContent();
                for (int ci = 0; ci < content.getComponentCount(); ci++) {
                    Component cc = content.getComponent(ci);
                    if (cc instanceof ToastCard) { ((ToastCard) cc).setInProgress(1f); }
                }
                Graphics2D gg = img.createGraphics();
                try {
                    t0.popup.setBounds(0, 0, sz.width, sz.height);
                    t0.popup.paint(gg);
                } finally { gg.dispose(); }
                t0.popup.setBounds(oldB);
                int a = (img.getRGB(40, Math.min(24, sz.height - 1)) >>> 24) & 0xFF;
                assert a >= 120 : "toast bg opaque enough; alpha=" + a;

                // (4) 第二条：堆叠偏移仍在屏幕上 > 40px
                AstMessage.show(jf, MessageType.INFO, "第二条信息", 800);
                AwaitUtil.edtAwait(() -> openCount(tjf) == 2, 3000, "2 toasts shown");
                assert openCount(jf) == 2 : "应有 2 条 Toast，实际 " + openCount(jf);
                Toast t1 = openPerOwner.get(jf).get(1);
                int diff = Math.abs(t1.layer.getScreenLocation().y - loc.y);
                assert diff >= 40 : "toasts y-offset by ≥40px; diff=" + diff;
                asserted[0] = true;
            } catch (Throwable t) { err[0] = t; }
            finally {
                disposeAllForTest();
                if (jf != null) { try { jf.dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert asserted[0] : "窗口相关断言未执行（不应发生）";
        disposeAllForTest();

        // ---- 上限排队（O8.1）：MAX=2 时第 3/4 个 show 入队不显示；可见项关闭后队首按 FIFO
        //      弹出；全部关闭后可见数与队列都清空。 ----
        // 注：本段用例刻意不走手动关闭 API（W14-T5 close/closeAll 单独钉），移除路径只有
        // 自动到期定时器（与 purge 兜底），因此全部用 durationMs=1（钳到 500ms）走自动到期
        // 触发 drain，相位间主线程 sleep
        //（EDT 空闲处理定时器与 180ms 关闭动画回调），再 invokeAndWait 屏障同步后断言。
        try {   // 批二十一复审：cap 压低跨多段——finally 兜底还原，异常不污染同 JVM 后续自检
        setMaxVisible(2);
        final Throwable[] qerr = {null};
        final int[] qphase = {0};
        final Window[] qfHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame qf = new JFrame("queue-bench");
                qf.setSize(300, 300);
                qf.setLocation(60, 60);
                qf.setVisible(true);
                qfHolder[0] = qf;
                AstMessage.show(qf, MessageType.INFO, "m1", 1);
                AstMessage.show(qf, MessageType.INFO, "m2", 1);
                AstMessage.show(qf, MessageType.INFO, "m3", 1);
                AstMessage.show(qf, MessageType.INFO, "m4", 1);
                // 断言①：超限不显示 —— 可见数 == max，多出的按 FIFO 入队
                assert getVisibleCount(qf) == 2
                        : "超出上限的 show 应排队不显示，实际可见=" + getVisibleCount(qf);
                assert pendingCount(qf) == 2 : "应入队 2 条待显示，实际=" + pendingCount(qf);
                qphase[0] = 1;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        // 等 m1/m2 自动到期（500ms）并走完 180ms 关闭动画收尾 → 两次 drain 弹出 m3/m4
        AwaitUtil.edtAwait(() -> "m3".equals(toastTextAt(qfHolder[0], 0)) && "m4".equals(toastTextAt(qfHolder[0], 1)) && pendingCount(qfHolder[0]) == 0, 3000, "m1/m2 expired, m3/m4 drained per FIFO");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window qf = qfHolder[0];
                // 断言②：可见项关闭后队首 m3/m4 按 FIFO 依次弹出，队列清空
                assert getVisibleCount(qf) == 2
                        : "m1/m2 关闭后队首应弹出，实际可见=" + getVisibleCount(qf);
                assert "m3".equals(toastTextAt(qf, 0)) && "m4".equals(toastTextAt(qf, 1))
                        : "弹出的应是队首 m3/m4（FIFO），实际可见="
                          + toastTextAt(qf, 0) + "," + toastTextAt(qf, 1);
                assert pendingCount(qf) == 0 : "m3/m4 弹出后队列应清空，实际=" + pendingCount(qf);
                qphase[0] = 2;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        // 等 m3/m4 自动到期并走完关闭动画收尾
        AwaitUtil.edtAwait(() -> getVisibleCount(qfHolder[0]) == 0 && pendingCount(qfHolder[0]) == 0, 3000, "all toasts closed and queue drained");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window qf = qfHolder[0];
                // 断言③：全部关闭后可见数与队列都清空
                assert getVisibleCount(qf) == 0
                        : "全部关闭后可见数应为 0，实际=" + getVisibleCount(qf);
                assert pendingCount(qf) == 0 : "全部关闭后队列应清空，实际=" + pendingCount(qf);
                disposeAllForTest();
                if (qf != null) { try { qf.dispose(); } catch (Throwable ignore) { } }
                qphase[0] = 3;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        if (qerr[0] != null) throw new RuntimeException(qerr[0]);
        assert qphase[0] == 3 : "排队断言未全部执行（不应发生）";

        // ---- key 合并（AntD message 对齐）：同 owner 同 key 复位时长并置顶（不新增）；
        //      不同 key 正常新增。长时长（5s）防测试中途自动到期。----
        final Throwable[] kerr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame kf = new JFrame("key-merge");
                kf.setSize(300, 300);
                kf.setLocation(60, 60);
                kf.setVisible(true);
                AstMessage.show(kf, MessageType.INFO, "第一条", 5000, "dup-key");
                int before = getVisibleCount(kf);
                assert before == 1 : "key 合并相初始应 1 条可见, got " + before;
                AstMessage.show(kf, MessageType.INFO, "合并后的新文本", 5000, "dup-key");
                assert getVisibleCount(kf) == before
                        : "同 key 合并不新增条目, before=" + before + " after=" + getVisibleCount(kf);
                assert "合并后的新文本".equals(toastTextAt(kf, 0))
                        : "合并后文本应更新且置顶, got " + toastTextAt(kf, 0);
                AstMessage.show(kf, MessageType.INFO, "另一条", 5000, "other-key");
                assert getVisibleCount(kf) == before + 1 : "不同 key 应正常新增, got " + getVisibleCount(kf);
                disposeAllForTest();
                kf.dispose();
            } catch (Throwable t) { kerr[0] = t; }
        }}); } catch (Throwable t) { if (kerr[0] == null) kerr[0] = t; }
        if (kerr[0] != null) throw new RuntimeException(kerr[0]);
        disposeAllForTest();

        // ---- owner 关闭清理（审核 F09 强引用泄漏修复）：dispose 后注册表/队列即清空 ----
        final Throwable[] cerr = {null};
        final Window[] cfHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame cf = new JFrame("close-cleanup");
                cf.setSize(300, 300);
                cf.setLocation(60, 60);
                cf.setVisible(true);
                cfHolder[0] = cf;
                AstMessage.show(cf, MessageType.INFO, "随宿主关闭而清", 5000, "close-key");
                assert getVisibleCount(cf) == 1 : "close 相初始应 1 条可见";
            } catch (Throwable t) { cerr[0] = t; }
        }}); } catch (Throwable t) { if (cerr[0] == null) cerr[0] = t; }
        try { Thread.sleep(300); } catch (InterruptedException ignore) { }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                if (cfHolder[0] != null) cfHolder[0].dispose();   // windowClosed → 清算钩子
            } catch (Throwable t) { cerr[0] = t; }
        }}); } catch (Throwable t) { if (cerr[0] == null) cerr[0] = t; }
        AwaitUtil.edtAwait(() -> getVisibleCount(cfHolder[0]) == 0 && pendingCount(cfHolder[0]) == 0, 3000, "owner dispose cleared toasts");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window cf = cfHolder[0];
                assert getVisibleCount(cf) == 0
                        : "owner dispose 后可见数应清零, got " + getVisibleCount(cf);
                assert pendingCount(cf) == 0 : "owner dispose 后队列应清空";
            } catch (Throwable t) { cerr[0] = t; }
        }}); } catch (Throwable t) { if (cerr[0] == null) cerr[0] = t; }
        if (cerr[0] != null) throw new RuntimeException(cerr[0]);
        disposeAllForTest();

        // ---- 全局挂载（AntD message 全局用法）：无 owner 自动解析活动窗口为宿主 ----
        final Throwable[] gerr = {null};
        final Window[] gfhHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame gf = new JFrame("global-mount");
                gf.setSize(300, 300);
                gf.setLocation(60, 60);
                gf.setVisible(true);
                gfhHolder[0] = gf;
                gf.requestFocusInWindow();
            } catch (Throwable t) { gerr[0] = t; }
        }}); } catch (Throwable t) { if (gerr[0] == null) gerr[0] = t; }
        try { Thread.sleep(400); } catch (InterruptedException ignore) { }   // 等活动窗口生效
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window active = java.awt.KeyboardFocusManager
                        .getCurrentKeyboardFocusManager().getActiveWindow();
                if (active != gfhHolder[0]) {
                    // 宿主 JFrame 已 setVisible 且已等 400ms 仍未成为活动窗口：后台进程窗口
                    // 在 macOS 窗口管理器下常被拒（无用户手势）——此时 info() 的 owner 解析
                    // 必为 null → IAE 属环境性行为，降级跳过全局挂载断言而非误报回归；
                    // 窗口激活可达的平台（Windows）仍走全量断言（与 AstNotification 同款）
                    System.err.println("[AstMessage] 自检降级：宿主窗口未成为活动窗口（active="
                            + active + "），跳过全局挂载断言");
                    return;
                }
                AstMessage.info("全局挂载");
                assert getVisibleCount(gfhHolder[0]) == 1
                        : "全局 info 应落在活动窗口, visible=" + getVisibleCount(gfhHolder[0]);
                assert "全局挂载".equals(toastTextAt(gfhHolder[0], 0))
                        : "全局 info 文本应正确, got " + toastTextAt(gfhHolder[0], 0);
            } catch (Throwable t) { gerr[0] = t; }
            finally {
                disposeAllForTest();
                if (gfhHolder[0] != null) { try { gfhHolder[0].dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { if (gerr[0] == null) gerr[0] = t; }
        try { Thread.sleep(200); } catch (InterruptedException ignore) { }
        if (gerr[0] != null) throw new RuntimeException(gerr[0]);
        disposeAllForTest();

        // ---- 回归（purge 重入修复）：4 可见 + 1 排队，4 个可见 layer 批量 dispose
        //      （模拟宿主移动自动关闭导致 ScreenLayer 死亡）后再 show —— 旧实现 purge
        //      边遍历边 drain，嵌套 show 会收缩同一 list 使外层索引失效抛
        //      IndexOutOfBoundsException；修复后先收集后统一移除，不抛异常、可见数
        //      恢复、队列按预期弹出。 ----
        final Throwable[] rerr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                setMaxVisible(4);
                JFrame rf = new JFrame("purge-regression");
                rf.setSize(300, 300);
                rf.setLocation(60, 60);
                rf.setVisible(true);
                AstMessage.show(rf, MessageType.INFO, "r1", 5000);
                AstMessage.show(rf, MessageType.INFO, "r2", 5000);
                AstMessage.show(rf, MessageType.INFO, "r3", 5000);
                AstMessage.show(rf, MessageType.INFO, "r4", 5000);
                AstMessage.show(rf, MessageType.INFO, "r5", 5000);   // 第 5 个入队
                assert getVisibleCount(rf) == 4 && pendingCount(rf) == 1
                        : "前置：应 4 可见 + 1 排队，实际 visible=" + getVisibleCount(rf)
                          + " pending=" + pendingCount(rf);
                List<Toast> vis = openPerOwner.get(rf);
                for (Toast t : vis) t.layer.dispose();   // 模拟宿主移动批量死亡
                AstMessage.show(rf, MessageType.INFO, "r6", 5000);   // 触发 purge→drain
                assert getVisibleCount(rf) == 2
                        : "批量死亡后再 show 不应抛异常，可见数应为 2（r5+r6），实际=" + getVisibleCount(rf);
                assert pendingCount(rf) == 0
                        : "排队项 r5 应在 purge→drain 中弹出，实际=" + pendingCount(rf);
                disposeAllForTest();
                rf.dispose();
            } catch (Throwable t) { rerr[0] = t; }
        }}); } catch (Throwable t) { rerr[0] = t; }
        if (rerr[0] != null) throw new RuntimeException(rerr[0]);
        } finally {
        setMaxVisible(4);   // 恢复默认
            setMaxVisible(4);
        }
        disposeAllForTest();

        // ---- W14-T5 close(owner,key)/closeAll：key 复用 show 入参；hide 走 doHide 同一收口
        //      （计时器停+淡出动画+移表/dispose/重排/drain）。close 单条匹配不误伤；幂等与未知 key
        //      均为 no-op；closeAll 清空该宿主全部可见条目。长时长（20s）防测试中途自动到期。----
        final Throwable[] mcerr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame mf = new JFrame("close-key");
                mf.setSize(300, 300);
                mf.setLocation(60, 60);
                mf.setVisible(true);
                AstMessage.show(mf, MessageType.INFO, "带键消息", 20000, "mk1");
                AstMessage.show(mf, MessageType.INFO, "无键消息", 20000);
                AwaitUtil.edtAwait(() -> getVisibleCount(mf) == 2, 3000, "close-key: 2 toasts shown");
                AstMessage.close(mf, "mk1");
                AwaitUtil.edtAwait(() -> getVisibleCount(mf) == 1
                                && "无键消息".equals(toastTextAt(mf, 0)),
                        6000, "close(owner,key) removed keyed toast (hide anim drained)");
                AstMessage.close(mf, "mk1");       // 幂等：已关 key 再关为 no-op
                AstMessage.close(mf, "no-such");   // 未知 key：no-op
                assert getVisibleCount(mf) == 1 : "close no-op 路径不得误伤, got " + getVisibleCount(mf);
                AstMessage.show(mf, MessageType.INFO, "第三条", 20000, "mk3");
                AwaitUtil.edtAwait(() -> getVisibleCount(mf) == 2, 3000, "close-key: third shown");
                AstMessage.closeAll(mf);
                AwaitUtil.edtAwait(() -> getVisibleCount(mf) == 0, 6000, "closeAll(owner) cleared all");
                disposeAllForTest();
                mf.dispose();
            } catch (Throwable t) { mcerr[0] = t; }
        }}); } catch (Throwable t) { mcerr[0] = t; }
        if (mcerr[0] != null) throw new RuntimeException(mcerr[0]);
        boolean mcthrew = false;
        try { AstMessage.close(null, "k"); } catch (IllegalArgumentException iae) { mcthrew = true; }
        assert mcthrew : "close(null owner) IAE"; mcthrew = false;
        try { AstMessage.close(new JFrame(), null); } catch (IllegalArgumentException iae) { mcthrew = true; }
        assert mcthrew : "close(null key) IAE"; mcthrew = false;
        try { AstMessage.closeAll(null); } catch (IllegalArgumentException iae) { mcthrew = true; }
        assert mcthrew : "closeAll(null) IAE";
        disposeAllForTest();

        // ---- dark 白底回归：toast 卡底 token 化后，深色主题下卡底像素应为 fillBlank ----
        // （toast 卡底曾硬编码白色，dark 下白底浅字；离屏采样验证 → finally 恢复主题）
        String savedMsgTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        final Throwable[] msgDarkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = org.swelement.core.theme.ThemeManager.getCurrent().getFillBlank();
                    ToastCard dc = new ToastCard(MessageType.INFO, "dark 回归");
                    dc.setSize(dc.getPreferredSize());
                    dc.setInProgress(1f);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            dc.getWidth(), dc.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dc.paint(dgg); } finally { dgg.dispose(); }
                    // 右侧文字留白区（避开图标/强调条/正文）：x = 宽-16, y = 高/2
                    int dpx = dimg.getRGB(dc.getWidth() - 16, dc.getHeight() / 2);
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " toast 卡底应为 fillBlank, px=" + dpx;
                }
            } catch (Throwable t) { msgDarkErr[0] = t; }
        }}); } catch (Throwable t) { msgDarkErr[0] = t; }
        if (!savedMsgTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMsgTheme);
        }
        if (msgDarkErr[0] != null) throw new RuntimeException(msgDarkErr[0]);
        assert savedMsgTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                : "Message dark 分支后主题现场应恢复";

        System.out.println("AstMessage self-check OK");
    }
    /**
     * 自检入口：执行类级 {@code selfCheck}。
     */
    public static void main(String[] args) { selfCheck(); }
}
