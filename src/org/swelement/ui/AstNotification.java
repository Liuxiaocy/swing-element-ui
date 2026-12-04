package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.util.AwaitUtil;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import java.awt.geom.RoundRectangle2D;

import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * 通知 Notification — 出现在页面四角的轻量通知（不阻断后台操作），常用于异步结果反馈。
 *
 * 用法：
 *   AstNotification.show(frame, AstNotification.NotificationType.SUCCESS, "成功", "保存成功");
 *   AstNotification.show(frame, AstNotification.NotificationType.WARNING, "警告", "请注意", 0, AstNotification.Position.BOTTOM_RIGHT, null);
 *
 * 特性：
 *  - 默认位置 TOP_RIGHT（右上角），支持 TOP_LEFT / BOTTOM_RIGHT / BOTTOM_LEFT。
 *  - 类型：INFO / SUCCESS / WARNING / ERROR（左侧圆点图标 + 卡片左侧强调色）。
 *  - 标题 + 描述；右上角 × 手动关闭；默认 4.5s 自动关闭（可在 show 中指定时长）。
 *  - 同位置多条自动向下/向上堆叠，关闭后其余自动补齐位置。
 *  - 复用 AnimatedPopup（TOOL 层，不响应外部点击关闭，避免误触刚弹出的通知）。
 */
public class AstNotification {
    public enum NotificationType { INFO, SUCCESS, WARNING, ERROR }
    public enum Position { TOP_RIGHT, TOP_LEFT, BOTTOM_RIGHT, BOTTOM_LEFT }

    /**
     * 每个 owner 窗口当前打开的通知。
     * <p>
     * <b>挂在屏幕级 {@link ScreenLayer} 上，而不再是 owner 的 JLayeredPane</b> ——
     * 原先挂在 JLayeredPane 上会被 owner 窗口边界裁剪，表现为「面板不放大就看不到通知」。
     */
    private static final IdentityHashMap<Window, List<Entry>> openPerOwner =
            new IdentityHashMap<Window, List<Entry>>();
    /** 每 owner 可见上限（O8.1）：超出的 show 进入 FIFO 队列，任一可见项关闭后弹出队首。 */
    private static int maxVisible = 4;
    /** per-owner 待显示队列（与 openPerOwner 平行，键为同一 Window 实例）。 */
    private static final IdentityHashMap<Window, ArrayDeque<Pending>> pendingPerOwner =
            new IdentityHashMap<Window, ArrayDeque<Pending>>();
    /** 已挂 owner 关闭清理钩子的窗口（防重复挂）。 */
    private static final IdentityHashMap<Window, Boolean> closeHookAttached =
            new IdentityHashMap<Window, Boolean>();

    /**
     * 活动窗口解析（全局挂载用，审核 F10 尾巴——AntD notification 无 owner 全局用法）：
     * 活动窗口优先，退焦点窗口；均无返回 null（门面侧以 IAE 语义拒绝）。
     */
    private static Window activeWindow() {
        java.awt.KeyboardFocusManager kfm = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Window w = kfm.getActiveWindow();
        return w != null ? w : kfm.getFocusedWindow();
    }

    /** AntD {@code notification.info} 全局用法：自动解析活动窗口为宿主。 */
    public static void info(String title, String message) { show(activeWindow(), NotificationType.INFO, title, message); }
    /** AntD {@code notification.success} 全局用法。 */
    public static void success(String title, String message) { show(activeWindow(), NotificationType.SUCCESS, title, message); }
    /** AntD {@code notification.warning} 全局用法。 */
    public static void warning(String title, String message) { show(activeWindow(), NotificationType.WARNING, title, message); }
    /** AntD {@code notification.error} 全局用法。 */
    public static void error(String title, String message) { show(activeWindow(), NotificationType.ERROR, title, message); }

    /**
     * owner 关闭即清算注册表与屏幕级窗口（审核 F09 强引用泄漏修复：注册表持 Window
     * 强引用，原先仅在下次 show 时惰性 purge——owner 关闭后不再 show 则通知/定时器
     * 永久滞留）。windowClosed 在 dispose 时触发。
     */
    private static void attachOwnerCloseCleanup(final Window owner) {
        if (closeHookAttached.containsKey(owner)) return;
        closeHookAttached.put(owner, Boolean.TRUE);
        owner.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) {
                List<Entry> open = openPerOwner.remove(owner);
                if (open != null) {
                    for (Entry en : open) {
                        if (en.timer != null) en.timer.stop();
                        try { en.popup.setVisible(false); } catch (Throwable ignore) { }
                        try { en.layer.dispose(); } catch (Throwable ignore) { }
                    }
                }
                pendingPerOwner.remove(owner);
                closeHookAttached.remove(owner);
            }
        });
    }
    private static final int OFFSET = 16;       // 同位置相邻通知的间距
    private static final int MARGIN = 20;       // 距屏幕边缘
    private static final int DEFAULT_DURATION = 4500;

    static final class Entry {
        AnimatedPopup popup;
        NotificationCard card;
        Position pos;
        ScreenLayer layer;
        Window owner;
        /** W14-T5：合并/关闭 key（show 九参入参关联；null = 无键，dismiss(owner,key) 不可达）。 */
        String key;
        /** 自动关闭定时器：关闭时必须 stop，否则会在自检进程里继续跑并拖住 AWT 线程。 */
        Timer timer;
        Entry(AnimatedPopup p, NotificationCard c, Position pos, ScreenLayer layer, Window owner, String key) {
            this.popup = p; this.card = c; this.pos = pos; this.layer = layer; this.owner = owner;
            this.key = key;
        }
    }

    /**
     * 显示通知（全默认参数：默认时长、右上角、无关闭回调）。
     *
     * @param owner   宿主窗口（须为 RootPaneContainer）
     * @param type    通知类型（图标/主题色）
     * @param title   标题
     * @param message 正文
     */
    public static void show(Window owner, NotificationType type, String title, String message) {
        show(owner, type, title, message, DEFAULT_DURATION, Position.TOP_RIGHT, null);
    }
    /**
     * 显示通知（默认右上角、无关闭回调）。
     *
     * @param owner      宿主窗口（须为 RootPaneContainer）
     * @param type       通知类型
     * @param title      标题
     * @param message    正文
     * @param durationMs 停留时长（ms；≤0 取默认，实际下限 500）
     */
    public static void show(Window owner, NotificationType type, String title, String message, int durationMs) {
        show(owner, type, title, message, durationMs, Position.TOP_RIGHT, null);
    }
    /**
     * 显示通知（无关闭回调）。
     *
     * @param owner      宿主窗口（须为 RootPaneContainer）
     * @param type       通知类型
     * @param title      标题
     * @param message    正文
     * @param durationMs 停留时长（ms；≤0 取默认，实际下限 500）
     * @param pos        出现角位
     */
    public static void show(Window owner, NotificationType type, String title, String message, int durationMs, Position pos) {
        show(owner, type, title, message, durationMs, pos, null);
    }
    /**
     * 显示通知（7 参——onClose 关闭回调版；W6 批次 B 起委托 8 参全参实现）。
     *
     * @param owner      宿主窗口（null / 非 RootPaneContainer 抛 IAE）
     * @param type       通知类型（null 抛 IAE）
     * @param title      标题
     * @param message    正文
     * @param durationMs 停留时长（ms；≤0 取默认，实际下限 500）
     * @param pos        出现角位
     * @param onClose    关闭开始回调（淡出动画启动前同步触发；owner 被 dispose 的清算路径不触发）（null = 无）
     * @throws IllegalArgumentException owner/type 为 null 或 owner 不实现 RootPaneContainer
     */
    public static void show(final Window owner, final NotificationType type, final String title, final String message,
                            final int durationMs, final Position pos, final Runnable onClose) {
        show(owner, type, title, message, durationMs, pos, onClose, null);
    }

    /**
     * 显示通知（W6 批次 B 追加 onClick 参；W14-T5 起委托九参 key 版）。
     *
     * @param owner      宿主窗口（null / 非 RootPaneContainer 抛 IAE）
     * @param type       通知类型（null 抛 IAE）
     * @param title      标题
     * @param message    正文
     * @param durationMs 停留时长（ms；≤0 取默认，实际下限 500）
     * @param pos        出现角位
     * @param onClose    关闭开始回调（淡出动画启动前同步触发；owner 被 dispose 的清算路径不触发）（null = 无）
     * @param onClick    正文点击回调（null = 无；见九参版 javadoc 语义）
     * @throws IllegalArgumentException owner/type 为 null 或 owner 不实现 RootPaneContainer
     */
    public static void show(final Window owner, final NotificationType type, final String title, final String message,
                            final int durationMs, final Position pos, final Runnable onClose, final Runnable onClick) {
        show(owner, type, title, message, durationMs, pos, onClose, onClick, null);
    }

    /**
     * 显示通知（W14-T5 追加 key 参——全参入口，其余重载经 8 参版委托至此）：
     * 非 EDT 自动转 EDT；同 owner 可见数达上限（O8.1）时入 per-owner FIFO 队列，任一
     * 可见项关闭后弹出队首（key 随队列透传）；owner 关闭即清算全部关联通知（强引用泄漏修复）。
     * <p>key 语义：非空时与 {@link #dismiss(Window, String)} 关联——按 key 单条编程关闭；
     * Notification 无 Message 式 key 合并（同 key 多次 show 各自成条，dismiss 同 key 全关）。
     * 排队未显示项不受 dismiss 影响（FIFO 语义保持，显示后仍可按 key 关闭）。</p>
     * <p>onClick 语义（ElNotification.onClick）：mouseReleased 左键、无拖拽（&lt;4px）
     * 且点击卡片正文（关闭按钮区除外）→ 回调并关闭卡片；关闭按钮 × / 自动超时 /
     * dismissAll / dismiss / owner 清算路径<b>不触发</b> onClick（onClose 照常）。</p>
     * <p>注：brief/spec 字面「追加 7 参 overload」与既有 7 参 onClose 版（第 7 参同为
     * {@code Runnable}）同签名冲突——Java 不允许；按审计 :701 两选项中的「show 增加
     * onClick 参数」落位为第 8 参（既有 4/5/6/7 参签名零改动），W14-T5 key 落位为第 9 参。</p>
     *
     * @param owner      宿主窗口（null / 非 RootPaneContainer 抛 IAE）
     * @param type       通知类型（null 抛 IAE）
     * @param title      标题
     * @param message    正文
     * @param durationMs 停留时长（ms；≤0 取默认，实际下限 500）
     * @param pos        出现角位
     * @param onClose    关闭开始回调（淡出动画启动前同步触发；owner 被 dispose 的清算路径不触发）（null = 无）
     * @param onClick    正文点击回调（null = 无；见方法 javadoc 语义）
     * @param key        合并/关闭 key（null = 无键；见方法 javadoc key 语义）
     * @throws IllegalArgumentException owner/type 为 null 或 owner 不实现 RootPaneContainer
     */
    public static void show(final Window owner, final NotificationType type, final String title, final String message,
                            final int durationMs, final Position pos, final Runnable onClose, final Runnable onClick,
                            final String key) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (!(owner instanceof RootPaneContainer)) throw new IllegalArgumentException("owner must be RootPaneContainer");
        final int dur = durationMs <= 0 ? DEFAULT_DURATION : Math.max(500, durationMs);
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                show(owner, type, title, message, dur, pos, onClose, onClick, key);
            }});
            return;
        }
        attachOwnerCloseCleanup(owner);   // owner 关闭即清算（强引用泄漏修复）
        final RootPaneContainer rpc = (RootPaneContainer) owner;
        // 上限排队（O8.1）：可见数已达 maxVisible 时把入参打包进 per-owner FIFO 队列，
        // 直接返回不显示；任一可见项关闭的动画收尾处 drain() 弹出队首一个。
        List<Entry> cur = openPerOwner.get(owner);
        if (cur != null) purgeDisposed(cur, owner);
        if (cur != null && cur.size() >= maxVisible) {
            ArrayDeque<Pending> q = pendingPerOwner.get(owner);
            if (q == null) { q = new ArrayDeque<Pending>(); pendingPerOwner.put(owner, q); }
            q.addLast(new Pending(owner, type, title, message, dur, pos, onClose, onClick, key));
            return;
        }
        final NotificationCard card = new NotificationCard(type, pos, title, message);
        final AnimatedPopup popup = new AnimatedPopup();
        popup.setDismissOnOutsideClick(false); // 避免触发按钮的 MOUSE_PRESSED 立刻打掉刚弹出的通知
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.TOOL);
        popup.getContent().setLayout(new BorderLayout());
        popup.getContent().add(card, BorderLayout.CENTER);
        popup.setPreferredSize(card.getPreferredSize());
        card.onClose = onClose;
        card.onClick = onClick;

        List<Entry> open = openPerOwner.get(owner);
        if (open == null) { open = new ArrayList<Entry>(); openPerOwner.put(owner, open); }
        final List<Entry> openList = open;
        purgeDisposed(openList, owner);
        final int idx = sideCount(openList, pos);
        final ScreenLayer layer = ScreenLayer.forOwner(owner);
        final Entry entry = new Entry(popup, card, pos, layer, owner, key);
        openList.add(entry);

        Rectangle avail = usableOf(owner);
        Dimension size = card.getPreferredSize();
        // 阴影补偿：AnimatedPopup 自带 shadowPad 外扩边框，窗口须比卡片大 2×shadowPad()，
        // 卡片才以其完整 preferred size 渲染（与无阴影边框时逐像素一致）；
        // 定位以含阴影的窗口为基准，与 reposition 使用的 layer.getSize() 保持一致。
        int pad = AnimatedPopup.shadowPad();
        Dimension winSize = new Dimension(size.width + 2 * pad, size.height + 2 * pad);
        Point pt = cornerPoint(avail, winSize, pos, idx);
        layer.setContent(popup, winSize.width, winSize.height);
        layer.setScreenLocation(pt.x, pt.y);     // 屏幕坐标：不再换算进 owner 的 JLayeredPane
        layer.show();
        card.startIn();

        final Timer closeT = new Timer(dur, null);
        closeT.setRepeats(false);
        entry.timer = closeT;                    // 关闭时统一 stop，避免残留定时器拖住 AWT 线程
        final ActionListener doHide = new ActionListener() { public void actionPerformed(ActionEvent e) {
            closeT.stop();
            hide(card, openList);
        }};
        closeT.addActionListener(doHide);
        closeT.start();
    }

    /** 每 owner 可见通知上限（默认 4）。仅对之后的 show 生效，已在队列中的项不受影响。 */
    public static void setMaxVisible(int max) {
        if (max <= 0) throw new IllegalArgumentException("max must be > 0");
        maxVisible = max;
    }

    /** 当前该 owner 上可见（仍在 openPerOwner 中）的通知数。 */
    public static int getVisibleCount(Window owner) {
        List<Entry> l = openPerOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    /** 自检用：该 owner 待显示队列深度。 */
    static int pendingCount(Window owner) {
        ArrayDeque<Pending> q = pendingPerOwner.get(owner);
        return q == null ? 0 : q.size();
    }

    /**
     * 可见项移除动画收尾处调用（hideFrom 的 hideWithAnimation 回调，自动到期/手动 × 共用）：
     * 弹出该 owner 队列队首一个待显示项，按入队时的参数走既有 show 路径正常显示（含动画）；
     * owner 已不可见（disposed/隐藏）则清空其队列，避免残留引用。
     */
    private static void drain(Window owner) {
        if (owner == null) return;
        ArrayDeque<Pending> q = pendingPerOwner.get(owner);
        if (q == null || q.isEmpty()) return;
        if (!owner.isShowing()) {
            pendingPerOwner.remove(owner);
            List<Entry> stale = openPerOwner.get(owner);
            if (stale != null) purgeDisposed(stale, owner);   // 顺带清掉 openPerOwner 里的死条目（幂等）
            return;
        }
        List<Entry> open = openPerOwner.get(owner);
        int visible = open == null ? 0 : open.size();
        if (visible >= maxVisible) return;   // 如 maxVisible 被调小：队首留在队列，等下次移除
        Pending next = q.poll();
        if (q.isEmpty()) pendingPerOwner.remove(owner);
        next.showNow();
    }

    /** 队列项：入队时的 show 参数快照（duration 已钳位），drain 时按原参数重建显示。 */
    private static final class Pending {
        final Window owner;
        final NotificationType type;
        final String title;
        final String message;
        final int durationMs;
        final Position pos;
        final Runnable onClose;
        final Runnable onClick;   // W6 批次 B：正文点击回调随队列快照透传
        final String key;         // W14-T5：key 随队列透传（drain 后 dismiss(owner,key) 仍可达）
        Pending(Window owner, NotificationType type, String title, String message,
                int durationMs, Position pos, Runnable onClose, Runnable onClick, String key) {
            this.owner = owner; this.type = type; this.title = title; this.message = message;
            this.durationMs = durationMs; this.pos = pos; this.onClose = onClose; this.onClick = onClick;
            this.key = key;
        }
        void showNow() {
            AstNotification.show(owner, type, title, message, durationMs, pos, onClose, onClick, key);
        }
    }

    /**
     * 供文档截图/预览使用：返回一个已渲染（完全显示态）的通知卡片，不挂载到任何窗口。
     *
     * @param type    通知类型（info / success / warning / error）
     * @param title   标题
     * @param message 正文内容
     * @return 已渲染的通知卡片组件
     */
    public static JComponent preview(NotificationType type, String title, String message) {
        ThemeManager.ensureDefaultTheme();
        NotificationCard card = new NotificationCard(type, Position.TOP_RIGHT, title, message);
        card.setInProgress(1f);
        card.setSize(card.getPreferredSize());
        return card;
    }

    /** × 手动关闭时调用：从对应 owner 的列表中移除并播放退出动画。 */
    static void hideCard(NotificationCard card) {
        for (List<Entry> list : openPerOwner.values()) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).card == card) {
                    hideFrom(list, i);
                    return;
                }
            }
        }
    }

    /**
     * 一键关闭指定宿主窗口的全部通知卡（2026-11-06 批三）：逐张走既有退出动画
     * （hideFrom——计时器停 + onClose 回调 + 收尾重排/出队）。该宿主无通知时 no-op。
     *
     * @param owner 宿主窗口（null 抛 IllegalArgumentException）
     */
    public static void dismissAll(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        List<Entry> list = openPerOwner.get(owner);
        if (list == null) return;
        while (!list.isEmpty()) hideFrom(list, list.size() - 1);
    }

    /**
     * 一键关闭当前活动窗口的全部通知卡（2026-11-06 批三；宿主同 {@code info()} 系
     * 便捷口径）。
     */
    public static void dismissAll() { dismissAll(activeWindow()); }

    /**
     * W14-T5：按 key 单条编程关闭——关闭该宿主上 key 匹配的可见通知（show 九参 key 入参
     * 关联；同 key 多条可见时全部关闭，「下载完成」收掉进度通知等主动收单场景）。
     * 经 {@code hideFrom} 走既有退出动画与收尾（计时器停 + onClose 照常 + 重排/drain）；
     * 未知 key / 无可见匹配时 no-op（幂等）；排队未显示项不受影响（FIFO 语义保持，
     * 显示后仍可按 key 关闭）。非 EDT 自动转 EDT。
     *
     * @param owner 宿主窗口（null 抛 IllegalArgumentException）
     * @param key   show 时关联的 key（null 抛 IllegalArgumentException）
     * @throws IllegalArgumentException owner 或 key 为 null
     */
    public static void dismiss(final Window owner, final String key) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (key == null) throw new IllegalArgumentException("key must not be null");
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { dismiss(owner, key); }});
            return;
        }
        List<Entry> list = openPerOwner.get(owner);
        if (list == null) return;
        purgeDisposed(list, owner);
        // 逆序按索引关闭（hideFrom 内部 remove(i)——倒行不受索引位移影响；先 purge 清死条目防误关陈旧项）
        for (int i = list.size() - 1; i >= 0; i--) {
            Entry en = list.get(i);
            if (key.equals(en.key)) hideFrom(list, i);
        }
    }

    private static void hideFrom(List<Entry> list, int i) {
        final Entry en = list.remove(i);
        if (en.timer != null) { try { en.timer.stop(); } catch (Throwable ignore) { } }
        if (en.card.onClose != null) { try { en.card.onClose.run(); } catch (Throwable ignore) { } }
        en.popup.hideWithAnimation(new Runnable() { public void run() {
            try { en.layer.dispose(); } catch (Throwable ignore) { }
            reposition(en.owner, list);
            drain(en.owner);   // 移除收尾（自动/手动路径共用）：弹出该 owner 队首待显示项
        }});
        // 兜底：hideWithAnimation 的回调在 180ms 关闭动画的 onComplete（或淡出被打断时的
        // 兜底路径）执行；若浮层从未挂载（getParent()==null）则同步回调。这里再兜一次，
        // 保证屏幕级窗口一定被释放，否则 AWT 事件线程（非 daemon）会让自检进程永不退出。
        if (en.popup.getParent() == null) { try { en.layer.dispose(); } catch (Throwable ignore) { } }
    }

    static void hide(NotificationCard card, List<Entry> openList) {
        for (int i = 0; i < openList.size(); i++) {
            if (openList.get(i).card == card) { hideFrom(openList, i); return; }
        }
    }

    /** 关闭后同位置其余通知重新贴边/补位（全部按屏幕坐标，不受 owner 边界影响；行号按角独立）。 */
    private static void reposition(Window owner, List<Entry> list) {
        if (owner == null) return;
        try {
            if (!owner.isShowing()) return;
            Rectangle avail = usableOf(owner);
            // 行号按 Position 独立：每个角各自计数，与 sideCount 的口径一致
            int[] idxByPos = new int[Position.values().length];
            for (Entry en : list) {
                if (en.layer == null || en.layer.isDisposed()) continue;
                int idx = idxByPos[en.pos.ordinal()]++;
                Point pt = cornerPoint(avail, en.layer.getSize(), en.pos, idx);
                en.layer.setScreenLocation(pt.x, pt.y);
            }
        } catch (Throwable ignore) { }
    }

    /**
     * 清掉已释放/宿主已关的陈旧条目，避免计数与堆叠位置被它们占住。
     * <p>
     * 处理完死条目后同步推进/清理该 owner 的待显示队列：可见项经其它路径死亡
     * （如宿主移动触发 AnimatedPopup 自动关闭、ScreenLayer 被 dispose）时不会走
     * hideFrom 的 drain 收尾，若不在 purge 时补一次 drain，FIFO 队列会永久滞留，
     * pendingPerOwner 对已 dispose Window 的强引用也永不释放。
     * <p>
     * <b>必须先收集死条目再统一移除、队列只处理一次</b>：drain 的 showNow → show
     * 会嵌套调用 purgeDisposed 收缩同一 list，边遍历边移除会让外层索引失效
     * （IndexOutOfBoundsException）；先收集后移除则嵌套 show 看到的 list 已干净
     * （无死条目直接返回），从根上消除重入。
     */
    private static void purgeDisposed(List<Entry> list, Window owner) {
        List<Entry> dead = new ArrayList<Entry>();
        for (Entry en : list) {
            if (en.layer == null || en.layer.isDisposed()
                    || en.owner == null || !en.owner.isShowing()) {
                dead.add(en);
            }
        }
        if (dead.isEmpty()) return;
        for (Entry en : dead) {
            if (en.timer != null) { try { en.timer.stop(); } catch (Throwable ignore) { } }
            if (en.layer != null) { try { en.layer.dispose(); } catch (Throwable ignore) { } }
            list.remove(en);
        }
        if (owner != null && pendingPerOwner.containsKey(owner)) {
            if (!owner.isShowing()) pendingPerOwner.remove(owner);
            else drain(owner);   // 一次性弹出队首一个（FIFO，语义与关闭收尾一致）
        }
    }

    /** 仅供自检使用：强制关闭并释放全部通知（否则屏幕级窗口会让 AWT 线程常驻）。 */
    static void disposeAllForTest() {
        for (List<Entry> list : openPerOwner.values()) {
            for (Entry en : list) {
                if (en.timer != null) { try { en.timer.stop(); } catch (Throwable ignore) { } }
                if (en.layer != null) { try { en.layer.dispose(); } catch (Throwable ignore) { } }
            }
            list.clear();
        }
        openPerOwner.clear();
        pendingPerOwner.clear();
    }

    /** 自检用：当前该 owner 上仍未释放的通知数。 */
    static int openCount(Window owner) {
        List<Entry> l = openPerOwner.get(owner);
        return l == null ? 0 : l.size();
    }

    /**
     * 行号按 (owner, Position) 维度独立计数：四个角（TOP_LEFT/TOP_RIGHT/BOTTOM_LEFT/
     * BOTTOM_RIGHT）各自从 0 起算，互不影响。owner 维度由 openPerOwner 的 per-owner
     * 列表天然保证，这里只需按精确 Position 统计。
     * <p>
     * 旧实现把四个角折叠成 top/bottom 两类计数（TOP_LEFT 与 TOP_RIGHT 共用一个行号
     * 序列），导致左上角有通知时右上角首条被排到第二行。
     */
    private static int sideCount(List<Entry> list, Position pos) {
        int n = 0;
        for (Entry e : list) {
            if (e.pos == pos) n++;
        }
        return n;
    }

    /**
     * 在可用区 {@code avail}（已扣除任务栏等屏幕 insets，见 {@link #usableOf}）内计算
     * 第 {@code idx} 条通知（含阴影的窗口尺寸 {@code size}）的屏幕坐标。
     */
    static Point cornerPoint(Rectangle avail, Dimension size, Position pos, int idx) {
        int x = (pos == Position.TOP_LEFT || pos == Position.BOTTOM_LEFT)
                ? avail.x + MARGIN
                : avail.x + avail.width - MARGIN - size.width;
        int y;
        if (pos == Position.TOP_RIGHT || pos == Position.TOP_LEFT) {
            y = avail.y + MARGIN + idx * (size.height + OFFSET);
        } else {
            y = avail.y + avail.height - MARGIN - size.height - idx * (size.height + OFFSET);
        }
        return new Point(x, y);
    }

    /** 在离屏图里找「类型色墨迹」的包围盒 {minX, minY, maxX, maxY}；一个像素都没有则返回 null。
     *  只扫左侧 120px（图标在那儿），避免把右上角的关闭 × 也算进来。 */
    private static int[] typeColorInkBox(BufferedImage img, int w, int h, Color c) {
        int cr = c.getRed(), cg = c.getGreen(), cb = c.getBlue();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < Math.min(w, 120); x++) {
                int rgb = img.getRGB(x, y);
                if ((rgb >>> 24 & 0xFF) < 160) continue;   // 半透明/未绘制区域不算
                int d = Math.abs(((rgb >> 16) & 0xFF) - cr)
                      + Math.abs(((rgb >> 8) & 0xFF) - cg)
                      + Math.abs((rgb & 0xFF) - cb);
                if (d <= 90) {                              // 90 已能把文字灰(≈147)与白底(≈410)排除
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        return maxX < 0 ? null : new int[] {minX, minY, maxX, maxY};
    }

    /**
     * 通知可用的屏幕区域：以 owner 所在 GraphicsConfiguration 的 bounds 为准（多显示器下
     * 通知就落在这个屏内），扣除任务栏等系统保留区 insets。行内断言与自检直接用该纯函数。
     */
    static Rectangle usableOf(GraphicsConfiguration gc) {
        if (gc == null) gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets si = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(b.x + si.left, b.y + si.top,
                b.width - si.left - si.right, b.height - si.top - si.bottom);
    }

    /** {@link #usableOf(GraphicsConfiguration)} 的 owner 便捷重载。 */
    static Rectangle usableOf(Window owner) {
        return usableOf(owner.getGraphicsConfiguration());
    }

    // ---------------- NotificationCard ----------------
    static final class NotificationCard extends AstAbstractComponent {
        final NotificationType type;
        final Position pos;
        final String title;
        final String message;
        Runnable onClose;
        /** 正文点击回调（W6 批次 B，show 8 参注入；null = 无——release 左键无拖拽且非关闭按钮区触发+关卡）。 */
        Runnable onClick;
        /** 正文点击起点（拖拽判据，W6 批次 B）。 */
        private java.awt.Point clickPress;
        private boolean hoverClose;
        private Rectangle closeRect;
        /** 头部关闭件（评审批 D：自绘 × → 统一 AstCloseButton 20px）。
         *  不能做成字段初始化器：initComponent 在 super 构造期间被调，此时字段初始化器
         *  尚未执行（会 NPE）——在 initComponent 内创建。 */
        private AstCloseButton closeBtn;
        /** 卡片内边距：图标 / 标题 / 描述统一以此为左边距与上边距。
         * 间距 S2：16→24（token 尺码层 lg=24；定位常量 MARGIN/OFFSET 不动）。 */
        static final int PAD = 24;
        /** 左侧类型图标尺寸。 */
        static final int ICON_SIZE = 20;
        /** 图标与文字的水平间距。 */
        static final int ICON_GAP = 8;

        NotificationCard(NotificationType t, Position pos, String title, String message) {
            this.type = t; this.pos = pos; this.title = title; this.message = message;
        }

        /**
         * 卡片初始化：注册 in 入场通道、安装关闭 × 命中/hover 监听并挂 AstCloseButton
         * （点击/× 触发 hideCard 收尾动画）。
         */
        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("in", theme().getAnimBase(), Easing::easeOut);
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (closeRect != null && closeRect.contains(e.getPoint())) { hideCard(NotificationCard.this); return; }
                    if (e.getButton() == MouseEvent.BUTTON1) clickPress = e.getPoint();   // 正文点击起点（拖拽判据，W6 批次 B）
                }
                // W6 批次 B：正文点击回调——mouseReleased 左键、无拖拽（<4px）、非关闭按钮区
                //（AstCloseButton 子组件槽位）→ onClick.run() + 关卡；关闭按钮/超时不经此路径。
                @Override public void mouseReleased(MouseEvent e) {
                    boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                            && clickPress != null
                            && clickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                    clickPress = null;
                    if (!plainClick || onClick == null) return;
                    if (closeBtn != null && closeBtn.getBounds().contains(e.getPoint())) return;   // × 区不回调
                    onClick.run();
                    hideCard(NotificationCard.this);   // 点击后关卡
                }
                @Override public void mouseMoved(MouseEvent e) {
                    boolean h = closeRect != null && closeRect.contains(e.getPoint());
                    if (h != hoverClose) { hoverClose = h; repaint(); }
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (hoverClose) { hoverClose = false; repaint(); }
                }
            });

            // 评审批 D：关闭件统一 AstCloseButton（自绘 × 移除）；closeBtn 在此创建
            //（initComponent 由 super 构造调用，字段初始化器尚未执行）
            closeBtn = new AstCloseButton(20);
            closeBtn.setOnClose(new Runnable() { public void run() { hideCard(NotificationCard.this); }});
            add(closeBtn);
        }

        /** 关闭 × 槽位（右缘对齐，垂直居中 y=20）。 */
        @Override public void doLayout() {
            super.doLayout();
            if (closeBtn != null) {
                closeBtn.setBounds(getWidth() - 12 - 20, 10, 20, 20); // 原自绘 × 槽位
            }
        }

        /**
         * 入场滑动期间子组件与卡片自绘内容同步平移：paintComponent 的 translate
         * 只作用于卡片自身绘制，不作用于 paintChildren，故这里按同一公式补平移。
         * 稳态（进度=1）直接透传。
         */
        @Override protected void paintChildren(Graphics g) {
            float p = anim.getProgress("in");
            int slide = (int) (16f * (1f - p));
            if (slide == 0) { super.paintChildren(g); return; }
            int dy = (pos == Position.TOP_RIGHT || pos == Position.TOP_LEFT) ? -slide : slide;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(0, dy);
            try { super.paintChildren(g2); } finally { g2.dispose(); }
        }

        void startIn() { anim.go("in", 0f, 1f); }
        void setInProgress(float v) { anim.setProgress("in", v); }
        float getInProgress() { return anim.getProgress("in"); }

        @Override public Dimension getPreferredSize() {
            int w = 330; // 评审批 D：340→330（EP 惯例 330）
            int h = PAD + 22; // padding + title line
            if (message != null && !message.isEmpty()) {
                // 2026-11-30 审计修复（Critical：原按「每字符 14px」估宽，120 字消息只绘出 57 字
                // 且无省略号——内容静默丢失）：行数与绘制同源（wrapMessageLines，FontMetrics 逐字
                // 折行 + 末行省略号），封顶仍 3 行
                h += 8 + wrappedMessageLines().length * 18;
            }
            h += PAD;
            return new Dimension(w, h);
        }

        /** 消息折行（FontMetrics 逐字折行 + 封顶 3 行 + 末行省略号）——pref 与绘制共用同一结果。 */
        private String[] wrappedMessageLines() {
            FontMetrics mfm = getFontMetrics(theme().getFontSmall());
            int avail = Math.max(40, 330 - (PAD + ICON_SIZE + ICON_GAP) - 12);   // 与 paintComponent 同宽口径（tx 起点至右留 12）
            return wrapLines(mfm, message == null ? "" : message, avail, 3);
        }

        /** FontMetrics 逐字折行，超 maxLines 时末行省略号截断（AstAlert.wrapLines 同式）。 */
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

        /** 省略号截断（AstAlert.truncate 同式）。 */
        private static String truncate(FontMetrics fm, String s, int maxW) {
            if (s == null) return "";
            if (fm.stringWidth(s) <= maxW) return s;
            String ell = "…";
            int ellW = fm.stringWidth(ell);
            while (s.length() > 0 && fm.stringWidth(s) + ellW > maxW) s = s.substring(0, s.length() - 1);
            return s + ell;
        }
        @Override public Dimension getMinimumSize() { return new Dimension(280, 64); }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override protected void selfCheck() {
            assertCardContrast();
        }

        /** 自检辅助：断言当前主题下标题/正文文字与卡片底（overlaySurface token）对比度达标。 */
        void assertCardContrast() {
            Color fb = theme().getOverlaySurface();
            assertContrast(theme().getTextPrimary(), fb, "AstNotification title on card bg");
            assertContrast(theme().getTextRegular(), fb, "AstNotification message on card bg");
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float p = anim.getProgress("in");
            int a = Math.min(255, Math.max(0, Math.round(255f * p)));
            int slide = (int) (16f * (1f - p));
            int dy = (pos == Position.TOP_RIGHT || pos == Position.TOP_LEFT) ? -slide : slide;
            g2.translate(0, dy);

            // 卡片底走 overlaySurface token：light 下=白色（与浅色 fillBlank 等值，逐像素不变），
            // dark 下 0x262727 提亮一级（与窗口底分层）
            Color overlaySurface = theme().getOverlaySurface();
            Color bg = new Color(overlaySurface.getRed(), overlaySurface.getGreen(), overlaySurface.getBlue(), a);
            Color borderBase = theme().getBorderBase();
            Color border = new Color(borderBase.getRed(), borderBase.getGreen(), borderBase.getBlue(), a);
            // 评审批 D：圆角 4→8（EP Notification 浮层卡片档；arc=直径语义 radiusBase*4=16）
            int r = theme().getRadiusBase() * 4;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f, getHeight() - 1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(border); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);

            // 标题字体先算出来：图标要与标题行垂直居中，标题文字紧随图标右侧
            Font tf = theme().getFontBase().deriveFont(Font.BOLD);
            FontMetrics tfm = g2.getFontMetrics(tf);
            int tx = PAD + ICON_SIZE + ICON_GAP;
            int ty = PAD + tfm.getAscent();

            // 左侧类型图标
            // 注意：AstIcon.paintIcon 的坐标原点就是「图标左上角」，它**不会**自己定位 ——
            // 必须先把画布平移到 (PAD, iconY)。早先这里只算了 iconX/iconY 却没用上，
            // 结果图标被画在卡片 (0,0)，也就是紧贴左上角边缘。
            int iconY = Math.max(PAD, PAD + (tfm.getHeight() - ICON_SIZE) / 2);
            Color typeC = colorFor(type);
            Graphics2D ig = (Graphics2D) g2.create();
            ig.translate(PAD, iconY);
            AstIcon.paintIcon(ig, iconTypeFor(type),
                    new Color(typeC.getRed(), typeC.getGreen(), typeC.getBlue(), a), ICON_SIZE, 0f);
            ig.dispose();

            // 标题（卡片底为 overlaySurface token：light=白 / dark=0x262727 提亮一级）
            assertContrast(theme().getTextPrimary(), overlaySurface, "AstNotification title");
            g2.setColor(new Color(theme().getTextPrimary().getRed(), theme().getTextPrimary().getGreen(), theme().getTextPrimary().getBlue(), a));
            g2.setFont(tf);
            // 2026-11-30 审计（D-16）：超长标题原样 drawString 画穿右缘压到 × 钮——按可用宽截断加省略号
            int titleAvail = getWidth() - tx - 12 - 24;   // 右留 12 + 关闭钮带 24
            g2.drawString(truncate(tfm, title != null ? title : "", Math.max(40, titleAvail)), tx, ty);

            // 描述
            if (message != null && !message.isEmpty()) {
                assertContrast(theme().getTextRegular(), overlaySurface, "AstNotification message");
                g2.setColor(new Color(theme().getTextRegular().getRed(), theme().getTextRegular().getGreen(), theme().getTextRegular().getBlue(), a));
                Font mf = theme().getFontSmall();
                g2.setFont(mf);
                FontMetrics mfm = g2.getFontMetrics(mf);
                int my = ty + 8 + mfm.getAscent();
                String[] lines = wrappedMessageLines();   // 与 pref 同源（FontMetrics 折行 + 末行省略号）
                for (int line = 0; line < lines.length; line++) {
                    g2.drawString(lines[line], tx, my + line * 18);
                }
            }

            // 关闭件（评审批 D）：由子组件 AstCloseButton 接管（见 initComponent/doLayout），不再自绘 ×
            closeRect = null;
            g2.dispose();
        }

        Color colorFor(NotificationType t) {
            switch (t) {
                case SUCCESS: return theme().getSuccess();
                case WARNING: return theme().getWarning();
                case ERROR:   return theme().getDanger();
                case INFO:                                // S-7：INFO 语义色统一 info 灰（与 AstAlert/AstMessage 同语）
                default:      return theme().getInfo();
            }
        }
        AstIcon.Type iconTypeFor(NotificationType t) {
            switch (t) {
                case SUCCESS: return AstIcon.Type.CIRCLE_CHECK;
                case WARNING: return AstIcon.Type.CIRCLE_WARNING;
                case ERROR:   return AstIcon.Type.CIRCLE_CLOSE;
                case INFO:
                default:      return AstIcon.Type.CIRCLE_INFO;
            }
        }
    }

    // ---------------- self-check ----------------
    static void selfCheck() {
        // ---- 长消息折行/省略（2026-11-30 审计 Critical：原按每字符 14px 估宽，120 字消息
        // 只绘出 57 字且无省略号——内容静默丢失）契约：120 字消息折行结果 ≤3 行、末行以省略号
        // 收尾（全部非空行前缀可拼接覆盖原文前缀）；标题超长截断到卡宽内。----
        {
            NotificationCard mc = new NotificationCard(
                    NotificationType.INFO, Position.TOP_RIGHT, "标题",
                    "这是一条很长很长的通知消息用于验证折行与省略号截断逻辑修复后的行为是否正确"
                            + "包括中文字符逐字折行不丢字以及末行省略号标记内容被截断共一百二十个字符左右");
            mc.setSize(330, mc.getPreferredSize().height);
            mc.doLayout();
            String[] lines = mc.wrappedMessageLines();
            assert lines.length <= 3 : "折行应 ≤3 行, got " + lines.length;
            StringBuilder joined = new StringBuilder();
            for (String l : lines) joined.append(l.replace("…", ""));
            assert joined.length() >= 40 : "折行应保留大部分内容（修复前 57/120）, got " + joined.length();
            assert lines[lines.length - 1].contains("…") : "超长消息末行应以省略号收尾: " + lines[lines.length - 1];
            // 标题截断：200 字标题离屏绘制，墨迹不得越过卡右缘
            NotificationCard tc = new NotificationCard(
                    NotificationType.INFO, Position.TOP_RIGHT,
                    new String(new char[200]).replace(" ", "超"), null);
            tc.setSize(330, 80);
            tc.doLayout();
            java.awt.image.BufferedImage timg = new java.awt.image.BufferedImage(
                    330, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D tg = timg.createGraphics();
            try { tc.paint(tg); } finally { tg.dispose(); }
            int maxX = -1;
            for (int y = 0; y < 80; y++) {
                for (int x = 320; x < 330; x++) {
                    if (((timg.getRGB(x, y) >>> 24) & 0xFF) > 60) { maxX = Math.max(maxX, x); break; }
                }
            }
            assert maxX < 0 : "D-16 超长标题墨迹不得越过 x=320（× 钮区）, got " + maxX;
        }

        ThemeManager.ensureDefaultTheme();
        boolean threw = false;
        try { AstNotification.show(null, NotificationType.INFO, "t", "m"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null owner"; threw = false;
        try { AstNotification.show(new JFrame(), null, "t", "m"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null type"; threw = false;
        try { AstNotification.show(new Window((Frame) null) { }, NotificationType.INFO, "t", "m"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "non-RPC owner";

        // ---- Bug 8 回归 · 纯计算部分（headless 也可跑）：cornerPoint 以「扣除 insets 后的
        //      可用区」为基准，四个角的行号按 Position 独立互不影响 ----
        Rectangle fakeAvail = new Rectangle(100, 200, 1200, 700);   // 模拟已扣除 insets 的可用区
        Dimension csz = new Dimension(340, 80);
        Point pTL0 = cornerPoint(fakeAvail, csz, Position.TOP_LEFT, 0);
        Point pTR0 = cornerPoint(fakeAvail, csz, Position.TOP_RIGHT, 0);
        assert pTL0.y == pTR0.y : "纯计算：TOP_LEFT/TOP_RIGHT 首条 y 应相同，实际 "
                + pTL0.y + " vs " + pTR0.y;
        assert pTL0.x == fakeAvail.x + MARGIN
                : "纯计算：TOP_LEFT 应贴可用区左边+" + MARGIN + "，实际 x=" + pTL0.x;
        assert pTR0.x + csz.width == fakeAvail.x + fakeAvail.width - MARGIN
                : "纯计算：TOP_RIGHT 应贴可用区右边缘-" + MARGIN + "，实际右=" + (pTR0.x + csz.width);
        Point pBR0 = cornerPoint(fakeAvail, csz, Position.BOTTOM_RIGHT, 0);
        assert pBR0.y + csz.height == fakeAvail.y + fakeAvail.height - MARGIN
                : "纯计算：BOTTOM_RIGHT 首条底边应贴可用区底-" + MARGIN + "，实际底=" + (pBR0.y + csz.height);
        assert pBR0.x + csz.width == fakeAvail.x + fakeAvail.width - MARGIN
                : "纯计算：BOTTOM_RIGHT 应贴可用区右边缘，实际右=" + (pBR0.x + csz.width);
        // 行号按 Position 独立：TOP_LEFT 的第 2 条只相对自己下移，不受 TOP_RIGHT 计数影响
        assert cornerPoint(fakeAvail, csz, Position.TOP_LEFT, 1).y - pTL0.y == csz.height + OFFSET
                : "纯计算：TOP_LEFT 第 2 条应相对首条下移卡片高+" + OFFSET;
        assert cornerPoint(fakeAvail, csz, Position.TOP_LEFT, 1).y
                == cornerPoint(fakeAvail, csz, Position.TOP_RIGHT, 1).y
                : "纯计算：两个 TOP 角同序号 y 应一致（行号按角独立）";

        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("AstNotification self-check OK (headless：跳过窗口定位断言)");
            return;
        }

        final Throwable[] err = {null};
        final boolean[] asserted = {false};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = null;
            try {
                jf = new JFrame("Notification SC");
                // 关键：刻意把面板缩到很小 —— 这正是用户报的场景「面板不放大就无法看到通知」
                jf.setSize(240, 160);
                jf.setLocation(80, 80);
                jf.setVisible(true);

                AstNotification.show(jf, NotificationType.SUCCESS, "成功", "数据已保存");
                final JFrame fjd = jf;
                AwaitUtil.edtAwait(() -> openPerOwner.get(fjd) != null && openPerOwner.get(fjd).size() == 1, 3000, "notification 1 entry shown");

                // (1) 不得再挂进 owner 的 JLayeredPane —— 那里会被窗口边界裁剪
                JLayeredPane lp = jf.getLayeredPane();
                int inLp = 0;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    if (lp.getComponent(i) instanceof AnimatedPopup) inLp++;
                }
                assert inLp == 0 : "通知不得挂在 owner 的 JLayeredPane 上（会被边界裁剪），实际=" + inLp;

                List<Entry> list = openPerOwner.get(jf);
                assert list != null && list.size() == 1 : "应有 1 条通知，实际 " + (list == null ? 0 : list.size());
                final Entry e0 = list.get(0);
                ScreenLayer sl = e0.layer;
                assert !sl.isDisposed() : "屏幕层不应已释放";
                assert sl.isShowing() : "屏幕层窗口应可见";

                // (2) 位置在屏幕角上，且**超出**这个很小的 owner —— 旧实现在这里会被整块裁掉
                Point loc = sl.getScreenLocation();
                Dimension sz = sl.getSize();
                Rectangle scr = usableOf(jf);   // 与 show 的落点计算同一可用区口径
                int expectX = scr.x + scr.width - MARGIN - sz.width;
                assert Math.abs(loc.x - expectX) <= 2
                        : "右上角通知 x 应为 " + expectX + "，实际 " + loc.x;
                int ownerRight = jf.getX() + jf.getWidth();
                assert loc.x + sz.width > ownerRight
                        : "通知必须能超出 owner 右边界（否则等于被裁剪）：通知右="
                          + (loc.x + sz.width) + "，owner 右=" + ownerRight;

                // (3) 离屏绘制：先强制到完全显示态，再画并采样背景不透明度
                e0.card.setInProgress(1f);
                Rectangle oldB = e0.popup.getBounds();
                BufferedImage img = new BufferedImage(sz.width, sz.height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try {
                    e0.popup.setBounds(0, 0, sz.width, sz.height);
                    e0.popup.paint(gg);
                } finally { gg.dispose(); }
                e0.popup.setBounds(oldB);
                int px = img.getRGB(sz.width / 2, sz.height / 2);
                assert (px >>> 24 & 0xFF) > 120 : "notification bg opaque; alpha=" + (px >>> 24 & 0xFF);

                // (3b) 图标位置：不得贴在卡片左上角 —— 墨迹必须整体落在内边距之内
                // （AstIcon.paintIcon 的坐标原点就是图标左上角，忘记平移画布会画到 (0,0)）
                int[] ink = typeColorInkBox(img, sz.width, sz.height,
                        e0.card.colorFor(NotificationType.SUCCESS));
                assert ink != null : "卡片里找不到类型色墨迹（图标可能根本没画出来）";
                assert ink[0] >= 12
                        : "图标左边距应 ≥12px，不得紧贴容器左边缘，实际 x=" + ink[0];
                assert ink[1] >= 12
                        : "图标上边距应 ≥12px，不得紧贴容器上边缘，实际 y=" + ink[1];
                assert ink[2] <= 60 && ink[3] <= 60
                        : "图标应留在卡片左上区域内，实际右下角=(" + ink[2] + "," + ink[3] + ")";

                // (4) 第二条：验证堆叠位置仍在屏幕上（旧实现在小窗口里会被压到不可见）
                AstNotification.show(jf, NotificationType.INFO, "提示", "第二条通知", 800);
                AwaitUtil.edtAwait(() -> openCount(fjd) == 2, 3000, "notification 2 entries shown");
                assert openCount(jf) == 2 : "应有 2 条通知，实际 " + openCount(jf);
                // 注意：期望值不能用 OFFSET 常量自己算（改常量会照样通过），用字面下限；
                // 且必须扣掉卡片自身高度，否则 OFFSET=0 时「下移了一个卡片高」也会误判为有间距。
                Entry e1 = openPerOwner.get(jf).get(1);
                int y1 = e1.layer.getScreenLocation().y;
                assert y1 - loc.y - sz.height >= 16
                        : "第二条与第一条的净间距应 ≥16px：dy=" + (y1 - loc.y) + "，卡片高=" + sz.height;

                // ---- S-7 INFO 语义色统一：INFO 通知类型墨 == info token（公式级 + 渲染级），
                //      且不再出现 primary 墨（回归守卫）。 ----
                assert e1.card.colorFor(NotificationType.INFO).getRGB()
                        == ThemeManager.getCurrent().getInfo().getRGB()
                        : "S-7 INFO colorFor 应为 info token, got " + e1.card.colorFor(NotificationType.INFO);
                e1.card.setInProgress(1f);
                Dimension nsz = e1.card.getPreferredSize();
                e1.card.setSize(nsz);
                BufferedImage nimg = new BufferedImage(nsz.width, nsz.height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D ng = nimg.createGraphics();
                try { e1.card.paint(ng); } finally { ng.dispose(); }
                Color infoTok = ThemeManager.getCurrent().getInfo();
                int[] iink = typeColorInkBox(nimg, nsz.width, nsz.height, infoTok);
                assert iink != null
                        : "S-7 INFO 通知应以 info token 渲染类型图标（未找到 info 色墨迹）";
                int primaryHits = 0;
                Color npr = ThemeManager.getCurrent().getPrimary();
                for (int yy = 0; yy < nsz.height; yy++) for (int xx = 0; xx < nsz.width; xx++) {
                    Color p = new Color(nimg.getRGB(xx, yy), true);
                    if (((p.getRGB() >>> 24) & 0xFF) < 200) continue;
                    int dp = Math.abs(p.getRed()-npr.getRed()) + Math.abs(p.getGreen()-npr.getGreen())
                            + Math.abs(p.getBlue()-npr.getBlue());
                    if (dp <= 60) primaryHits++;
                }
                assert primaryHits == 0
                        : "S-7 INFO 通知不得残留 primary 墨（回归守卫）, hits=" + primaryHits;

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

        // ---- 上限排队（O8.1）：MAX=2 时第 3/4 个 show 入队不显示；可见项关闭（自动到期/手动 ×）
        //      后队首按 FIFO 弹出；全部关闭后可见数与队列都清空。 ----
        setMaxVisible(2);
        final Throwable[] qerr = {null};
        final int[] qphase = {0};
        final Window[] qfHolder = {null};
        // 确定性：n1 用 durationMs=1（钳到 500ms）走自动到期路径，n2/n3 走手动关闭路径
        //（× 的同一入口 hideCard），n4 由 drain 弹出后手动关闭。各断言相位之间在主线程
        // sleep，EDT 空闲处理自动关闭定时器与 180ms 关闭动画回调（动画回调只在 EDT），
        // 再用 invokeAndWait 屏障同步后断言。
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame qf = new JFrame("queue-bench");
                qf.setSize(300, 300);
                qf.setLocation(60, 60);
                qf.setVisible(true);
                qfHolder[0] = qf;
                AstNotification.show(qf, NotificationType.INFO, "n1", "m", 1);
                AstNotification.show(qf, NotificationType.INFO, "n2", "m", 5000);
                AstNotification.show(qf, NotificationType.INFO, "n3", "m", 5000);
                AstNotification.show(qf, NotificationType.INFO, "n4", "m", 5000);
                // 断言①：超限不显示 —— 可见数 == max，多出的按 FIFO 入队
                assert getVisibleCount(qf) == 2
                        : "超出上限的 show 应排队不显示，实际可见=" + getVisibleCount(qf);
                assert pendingCount(qf) == 2 : "应入队 2 条待显示，实际=" + pendingCount(qf);
                qphase[0] = 1;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        // 等 n1 自动到期（500ms）并走完 180ms 关闭动画收尾 → drain 弹出队首
        AwaitUtil.edtAwait(() -> openPerOwner.get(qfHolder[0]) != null && openPerOwner.get(qfHolder[0]).size() == 2 && "n2".equals(openPerOwner.get(qfHolder[0]).get(0).card.title) && pendingCount(qfHolder[0]) == 1, 3000, "n1 auto-expired and n3 drained per FIFO");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window qf = qfHolder[0];
                // 断言②：可见项（n1 自动到期）关闭后队首 n3 弹出，n4 仍在队列（FIFO 次序）
                List<Entry> vis = openPerOwner.get(qf);
                assert vis != null && vis.size() == 2
                        : "n1 自动到期后队首应弹出，实际可见=" + getVisibleCount(qf);
                assert "n2".equals(vis.get(0).card.title) && "n3".equals(vis.get(1).card.title)
                        : "弹出的应是队首 n3（FIFO），实际可见="
                          + vis.get(0).card.title + "," + vis.get(1).card.title;
                assert pendingCount(qf) == 1 : "n4 应仍在队列，实际=" + pendingCount(qf);
                // 手动关闭路径：关掉 n2、n3 → 两次移除收尾 drain 弹出 n4
                Entry c2 = vis.get(0), c3 = vis.get(1);
                hideCard(c2.card);
                hideCard(c3.card);
                qphase[0] = 2;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        AwaitUtil.edtAwait(() -> openPerOwner.get(qfHolder[0]) != null && openPerOwner.get(qfHolder[0]).size() == 1 && "n4".equals(openPerOwner.get(qfHolder[0]).get(0).card.title), 3000, "n2/n3 closed, n4 drained");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window qf = qfHolder[0];
                Entry c4 = openPerOwner.get(qf).get(0);
                assert getVisibleCount(qf) == 1 && "n4".equals(c4.card.title)
                        : "n2/n3 关闭后应弹出队首 n4，实际可见=" + getVisibleCount(qf);
                assert pendingCount(qf) == 0 : "n4 弹出后队列应清空，实际=" + pendingCount(qf);
                hideCard(c4.card);   // 关掉最后一个可见项
                qphase[0] = 3;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        AwaitUtil.edtAwait(() -> getVisibleCount(qfHolder[0]) == 0 && pendingCount(qfHolder[0]) == 0, 3000, "all notifications closed and queue drained");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window qf = qfHolder[0];
                // 断言③：全部关闭后可见数与队列都清空
                assert getVisibleCount(qf) == 0
                        : "全部关闭后可见数应为 0，实际=" + getVisibleCount(qf);
                assert pendingCount(qf) == 0 : "全部关闭后队列应清空，实际=" + pendingCount(qf);
                disposeAllForTest();
                if (qf != null) { try { qf.dispose(); } catch (Throwable ignore) { } }
                qphase[0] = 4;
            } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        }}); } catch (Throwable t) { if (qerr[0] == null) qerr[0] = t; }
        if (qerr[0] != null) throw new RuntimeException(qerr[0]);
        assert qphase[0] == 4 : "排队断言未全部执行（不应发生）";

        // ---- owner 关闭清理（审核 F09 强引用泄漏修复）：dispose 后注册表/队列即清空 ----
        final Throwable[] oerr = {null};
        final Window[] ofHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame cf = new JFrame("close-cleanup");
                cf.setSize(300, 300);
                cf.setLocation(60, 60);
                cf.setVisible(true);
                ofHolder[0] = cf;
                AstNotification.show(cf, NotificationType.INFO, "随宿主关闭而清", "m", 5000);
                assert getVisibleCount(cf) == 1 : "close 相初始应 1 条可见";
            } catch (Throwable t) { oerr[0] = t; }
        }}); } catch (Throwable t) { if (oerr[0] == null) oerr[0] = t; }
        try { Thread.sleep(300); } catch (InterruptedException ignore) { }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                if (ofHolder[0] != null) ofHolder[0].dispose();   // windowClosed → 清算钩子
            } catch (Throwable t) { oerr[0] = t; }
        }}); } catch (Throwable t) { if (oerr[0] == null) oerr[0] = t; }
        AwaitUtil.edtAwait(() -> getVisibleCount(ofHolder[0]) == 0 && pendingCount(ofHolder[0]) == 0, 3000, "owner dispose cleared notifications");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                Window cf = ofHolder[0];
                assert getVisibleCount(cf) == 0
                        : "owner dispose 后可见数应清零, got " + getVisibleCount(cf);
                assert pendingCount(cf) == 0 : "owner dispose 后队列应清空";
            } catch (Throwable t) { oerr[0] = t; }
        }}); } catch (Throwable t) { if (oerr[0] == null) oerr[0] = t; }
        if (oerr[0] != null) throw new RuntimeException(oerr[0]);
        disposeAllForTest();

        // ---- 全局挂载（AntD notification 全局用法）：无 owner 自动解析活动窗口为宿主 ----
        final Throwable[] nerr = {null};
        final Window[] nfHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame nf = new JFrame("global-mount");
                nf.setSize(300, 300);
                nf.setLocation(60, 60);
                nf.setVisible(true);
                nfHolder[0] = nf;
                nf.requestFocusInWindow();
            } catch (Throwable t) { nerr[0] = t; }
        }}); } catch (Throwable t) { if (nerr[0] == null) nerr[0] = t; }
        try { Thread.sleep(400); } catch (InterruptedException ignore) { }   // 等活动窗口生效
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                java.awt.Window active = java.awt.KeyboardFocusManager
                        .getCurrentKeyboardFocusManager().getActiveWindow();
                if (active != nfHolder[0]) {
                    // 宿主 JFrame 已 setVisible 且已等 400ms 仍未成为活动窗口：后台进程窗口
                    // 在 macOS 窗口管理器下常被拒（无用户手势）——此时 info() 的 owner 解析
                    // 必为 null → IAE 属环境性行为，降级跳过全局挂载断言而非误报回归；
                    // 窗口激活可达的平台（Windows）仍走全量断言
                    System.err.println("[AstNotification] 自检降级：宿主窗口未成为活动窗口（active="
                            + active + "），跳过全局挂载断言");
                    return;
                }
                AstNotification.info("全局标题", "全局内容");
                assert getVisibleCount(nfHolder[0]) == 1
                        : "全局 info 应落在活动窗口, visible=" + getVisibleCount(nfHolder[0]);
            } catch (Throwable t) { nerr[0] = t; }
            finally {
                disposeAllForTest();
                if (nfHolder[0] != null) { try { nfHolder[0].dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { if (nerr[0] == null) nerr[0] = t; }
        try { Thread.sleep(200); } catch (InterruptedException ignore) { }
        if (nerr[0] != null) throw new RuntimeException(nerr[0]);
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
                AstNotification.show(rf, NotificationType.INFO, "r1", "m", 5000);
                AstNotification.show(rf, NotificationType.INFO, "r2", "m", 5000);
                AstNotification.show(rf, NotificationType.INFO, "r3", "m", 5000);
                AstNotification.show(rf, NotificationType.INFO, "r4", "m", 5000);
                AstNotification.show(rf, NotificationType.INFO, "r5", "m", 5000);   // 第 5 个入队
                assert getVisibleCount(rf) == 4 && pendingCount(rf) == 1
                        : "前置：应 4 可见 + 1 排队，实际 visible=" + getVisibleCount(rf)
                          + " pending=" + pendingCount(rf);
                List<Entry> vis = openPerOwner.get(rf);
                for (Entry en : vis) en.layer.dispose();   // 模拟宿主移动批量死亡
                AstNotification.show(rf, NotificationType.INFO, "r6", "m", 5000);   // 触发 purge→drain
                assert getVisibleCount(rf) == 2
                        : "批量死亡后再 show 不应抛异常，可见数应为 2（r5+r6），实际=" + getVisibleCount(rf);
                assert pendingCount(rf) == 0
                        : "排队项 r5 应在 purge→drain 中弹出，实际=" + pendingCount(rf);
                disposeAllForTest();
                rf.dispose();
            } catch (Throwable t) { rerr[0] = t; }
        }}); } catch (Throwable t) { rerr[0] = t; }
        if (rerr[0] != null) throw new RuntimeException(rerr[0]);
        setMaxVisible(4);   // 恢复默认
        disposeAllForTest();

        // ---- Bug 8 回归 · 窗口部分：四角行号按 (owner, Position) 独立 + BOTTOM_* 避让任务栏 ----
        setMaxVisible(8);   // 本阶段要同屏 5 条（默认上限 4 会把第 5 条排队），结束恢复
        final Throwable[] cerr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame cf = null;
            try {
                cf = new JFrame("corner-bench");
                cf.setSize(300, 300);
                cf.setLocation(60, 60);
                cf.setVisible(true);

                // (a) TOP_LEFT 与 TOP_RIGHT 各放一条：y 必须相同（旧实现共用 topIdx，第二条会掉到第二行）
                AstNotification.show(cf, NotificationType.INFO, "L1", "m", 5000, Position.TOP_LEFT);
                AstNotification.show(cf, NotificationType.INFO, "R1", "m", 5000, Position.TOP_RIGHT);
                List<Entry> cl = openPerOwner.get(cf);
                assert cl != null && cl.size() == 2 : "应有 2 条通知，实际 " + (cl == null ? 0 : cl.size());
                Entry el = cl.get(0), er = cl.get(1);
                int yl = el.layer.getScreenLocation().y;
                int yr = er.layer.getScreenLocation().y;
                assert yl == yr : "TOP_LEFT 与 TOP_RIGHT 首条 y 应相同（行号按角独立），实际 TL="
                        + yl + " TR=" + yr;

                // (b) TOP_LEFT 放第二条：相对自己下移一个卡片高+间距，x 不变，且不受对角影响
                AstNotification.show(cf, NotificationType.INFO, "L2", "m", 5000, Position.TOP_LEFT);
                Entry el2 = openPerOwner.get(cf).get(2);
                int yl2 = el2.layer.getScreenLocation().y;
                int h2 = el2.layer.getSize().height;
                assert yl2 - yl - h2 >= 16
                        : "TOP_LEFT 第二条应相对首条下移卡片高+" + OFFSET + "：dy=" + (yl2 - yl)
                          + "，卡片高=" + h2;
                assert el2.layer.getScreenLocation().x == el.layer.getScreenLocation().x
                        : "TOP_LEFT 两条应同 x（同角同列）";

                // (c) BOTTOM_* 首条不落入任务栏 insets 区域（以通知落点所在 gc 的可用区为准）
                AstNotification.show(cf, NotificationType.INFO, "B1", "m", 5000, Position.BOTTOM_LEFT);
                Entry eb = openPerOwner.get(cf).get(3);
                Point bp = eb.layer.getScreenLocation();
                Dimension bs = eb.layer.getSize();
                Rectangle avail = usableOf(cf);
                assert bp.y + bs.height <= avail.y + avail.height
                        : "BOTTOM_LEFT 首条底边不应落入任务栏 insets：bottom=" + (bp.y + bs.height)
                          + "，可用区底=" + (avail.y + avail.height);
                assert bp.x >= avail.x : "BOTTOM_LEFT 首条 x 不应落入左侧 insets，x=" + bp.x;

                // (d) BOTTOM_RIGHT 与 BOTTOM_LEFT 行号独立（互不共用 botIdx）
                AstNotification.show(cf, NotificationType.INFO, "B2", "m", 5000, Position.BOTTOM_RIGHT);
                Entry eb2 = openPerOwner.get(cf).get(4);
                assert eb2.layer.getScreenLocation().y == eb.layer.getScreenLocation().y
                        : "BOTTOM_LEFT 与 BOTTOM_RIGHT 首条 y 应相同（行号按角独立），实际 BL="
                          + eb.layer.getScreenLocation().y + " BR=" + eb2.layer.getScreenLocation().y;
            } catch (Throwable t) { cerr[0] = t; }
            finally {
                disposeAllForTest();
                if (cf != null) { try { cf.dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { cerr[0] = t; }
        if (cerr[0] != null) throw new RuntimeException(cerr[0]);
        setMaxVisible(4);   // 恢复默认
        disposeAllForTest();

        disposeAllForTest();

        // ---- W14-T5 dismiss(owner,key)：key 维度（show 九参入参）——单条编程关闭。
        //      只关 key 匹配的可见条目（不误伤无键/异键条目）；幂等与未知 key 均 no-op；
        //      排队未显示项不受影响。长时长（20s）防测试中途自动到期。----
        final Throwable[] disErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame dsf = new JFrame("dismiss-key");
                dsf.setSize(300, 300);
                dsf.setLocation(60, 60);
                dsf.setVisible(true);
                AstNotification.show(dsf, NotificationType.INFO, "有键通知", "m", 20000, Position.TOP_RIGHT, null, null, "dk1");
                AstNotification.show(dsf, NotificationType.INFO, "无键通知", "m", 20000);
                AwaitUtil.edtAwait(() -> getVisibleCount(dsf) == 2, 3000, "dismiss-key: 2 entries shown");
                AstNotification.dismiss(dsf, "dk1");
                AwaitUtil.edtAwait(() -> {
                    List<Entry> l = openPerOwner.get(dsf);
                    return l != null && l.size() == 1 && "无键通知".equals(l.get(0).card.title);
                }, 6000, "dismiss(owner,key) removed keyed entry (hide anim drained)");
                AstNotification.dismiss(dsf, "dk1");       // 幂等：已关 key 再关为 no-op
                AstNotification.dismiss(dsf, "no-such");   // 未知 key：no-op
                assert getVisibleCount(dsf) == 1 : "dismiss no-op 路径不得误伤, got " + getVisibleCount(dsf);
                disposeAllForTest();
                dsf.dispose();
            } catch (Throwable t) { disErr[0] = t; }
        }}); } catch (Throwable t) { disErr[0] = t; }
        if (disErr[0] != null) throw new RuntimeException(disErr[0]);
        boolean dsthrew = false;
        try { AstNotification.dismiss(null, "k"); } catch (IllegalArgumentException iae) { dsthrew = true; }
        assert dsthrew : "dismiss(null owner) IAE"; dsthrew = false;
        try { AstNotification.dismiss(new JFrame(), null); } catch (IllegalArgumentException iae) { dsthrew = true; }
        assert dsthrew : "dismiss(null key) IAE";
        disposeAllForTest();

        // ---- dark 分支（回归：卡片底/标题/正文曾硬编码白色，深色主题下白字白底不可见）----
        // 修复后卡片底 = theme().getOverlaySurface()（dark 下 0x262727 提亮一级，与窗口底分层）、
        // 文字 = textPrimary/Regular：断言当前主题 token 对比度达标，
        // 并离屏绘制采样卡片中心像素 == overlaySurface。
        final String savedDarkTheme = ThemeManager.getCurrent().getName();
        final Throwable[] derr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                ThemeManager.setCurrent("element-dark");
                NotificationCard dcard = (NotificationCard) AstNotification.preview(
                        NotificationType.SUCCESS, "深色通知", "dark 卡片可见性");
                // 对比度断言（dark：文字 token 对 overlaySurface 卡片底）
                dcard.assertCardContrast();
                // 离屏绘制（同时触发 paint 路径内的 assertContrast）并采样：卡片中心应为 overlaySurface
                Dimension dsz = dcard.getPreferredSize();
                dcard.setSize(dsz);
                BufferedImage dimg = new BufferedImage(dsz.width, dsz.height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D dgg = dimg.createGraphics();
                try { dcard.paint(dgg); } finally { dgg.dispose(); }
                Color fb = ThemeManager.getCurrent().getOverlaySurface();
                int px = dimg.getRGB(dsz.width / 2, dsz.height / 2);
                int dSample = Math.abs(((px >> 16) & 0xFF) - fb.getRed())
                        + Math.abs(((px >> 8) & 0xFF) - fb.getGreen())
                        + Math.abs((px & 0xFF) - fb.getBlue());
                assert ((px >>> 24) & 0xFF) > 200 : "dark notification bg painted, alpha=" + ((px >>> 24) & 0xFF);
                assert dSample <= 6 : "dark notification bg should equal overlaySurface, px=" + px
                        + " overlaySurface=" + fb.getRGB();
            } catch (Throwable t) { derr[0] = t; }
            finally { disposeAllForTest(); }
        }}); } catch (Throwable t) { derr[0] = t; }
        // finally 恢复原主题（无论成败）
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedDarkTheme.equals(ThemeManager.getCurrent().getName())) ThemeManager.setCurrent(savedDarkTheme);
        }}); } catch (Throwable ignore) { }
        if (derr[0] != null) throw new RuntimeException(derr[0]);
        disposeAllForTest();

        // ---- W6 批次 B onClick 钉（T4）：正文点击回调（show 追加 onClick 参——既有
        //      4/5/6/7 参签名零改动）。正钉：show 带 onClick → Robot 点击卡片正文 →
        //      断言 run 且卡片已关；关闭按钮反钉：点 × → 不 run（关闭语义照旧）；
        //      超时反钉：durationMs 钳 500 自然到期 → 不 run；拖拽反钉：正文 press 后
        //      拖 40px release → 不 run 且卡片仍在。卡片为短暂存续窗体——durationMs 取
        //      8000 防超时先于点击；Robot helper 含 waitForIdle，须在主线程调用（EDT 内
        //      调用死锁）——EDT 操作走 invokeAndWait、点击/轮询留主线程。
        //      headless / Robot 不可用环境跳过（打印说明）。----
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot9 = null;
            try {
                robot9 = new java.awt.Robot();
            } catch (java.awt.AWTException ex) {
                System.out.println("AstNotification click pin skipped: Robot unavailable (" + ex + ")");
            }
            if (robot9 != null) {
                final java.awt.Robot rb9 = robot9;
                robot9.setAutoDelay(40);
                final javax.swing.JFrame[] of9 = {null};
                final int[] runs9 = {0, 0, 0, 0};
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        javax.swing.JFrame f = new JFrame("onClick-bench");
                        f.setSize(300, 300);
                        f.setLocation(60, 60);
                        f.setVisible(true);
                        of9[0] = f;
                    }});
                    final Window fw9 = of9[0];
                    // 正钉：8 参 show 带 onClick（durationMs=8000 防超时先于点击）
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        AstNotification.show(fw9, NotificationType.SUCCESS, "点击正钉", "正文点击回调", 8000,
                                Position.TOP_RIGHT, null, new Runnable() { public void run() { runs9[0]++; }});
                    }});
                    AwaitUtil.edtAwait(() -> openCount(fw9) == 1, 3000, "onClick pin card shown");
                    final NotificationCard card9 = openPerOwner.get(fw9).get(0).card;
                    Dimension csz9 = card9.getSize();
                    assert AstHeatmap.selfCheckMatrixRobotClick(rb9, card9, csz9.width / 2, csz9.height / 2 + 8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "正钉 Robot 点击应执行";
                    AwaitUtil.edtAwait(() -> runs9[0] == 1 && openCount(fw9) == 0, 3000, "onClick fired and card closed");
                    assert runs9[0] == 1 : "正钉：正文点击应 run 一次, got " + runs9[0];
                    assert openCount(fw9) == 0 : "正钉：点击后卡片应关闭, got " + openCount(fw9);
                    // 关闭按钮反钉：点 × 子组件中心 → onClick 不 run（关闭语义照旧）
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        AstNotification.show(fw9, NotificationType.INFO, "关闭反钉", "m", 8000,
                                Position.TOP_RIGHT, null, new Runnable() { public void run() { runs9[1]++; }});
                    }});
                    AwaitUtil.edtAwait(() -> openCount(fw9) == 1, 3000, "close-pin card shown");
                    final NotificationCard card9b = openPerOwner.get(fw9).get(0).card;
                    Rectangle cb9 = card9b.closeBtn.getBounds();   // × 子组件槽位（doLayout 定位）
                    assert AstHeatmap.selfCheckMatrixRobotClick(rb9, card9b,
                            cb9.x + cb9.width / 2, cb9.y + cb9.height / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "关闭按钮反钉 Robot 点击应执行";
                    AwaitUtil.edtAwait(() -> openCount(fw9) == 0, 3000, "close-pin card closed via ×");
                    assert runs9[1] == 0 : "关闭按钮反钉：点 × 不得触发 onClick, got " + runs9[1];
                    // 超时反钉：durationMs=1（钳 500）自然到期 → onClick 不 run
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        AstNotification.show(fw9, NotificationType.INFO, "超时反钉", "m", 1,
                                Position.TOP_RIGHT, null, new Runnable() { public void run() { runs9[2]++; }});
                    }});
                    AwaitUtil.edtAwait(() -> openCount(fw9) == 0, 3000, "timeout-pin card auto-closed");
                    for (int i = 0; i < 15; i++) { AstChart.pumpEdt(); AstChart.nap(20); }   // 关闭动画余量（禁裸 sleep，pump+nap 先例）
                    assert runs9[2] == 0 : "超时反钉：自然到期不得触发 onClick, got " + runs9[2];
                    // 拖拽反钉：正文 press 后拖出 40px release → 不 run 且卡片仍在
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        AstNotification.show(fw9, NotificationType.INFO, "拖拽反钉", "m", 8000,
                                Position.TOP_RIGHT, null, new Runnable() { public void run() { runs9[3]++; }});
                    }});
                    AwaitUtil.edtAwait(() -> openCount(fw9) == 1, 3000, "drag-pin card shown");
                    final NotificationCard card9d = openPerOwner.get(fw9).get(0).card;
                    Dimension dsz9 = card9d.getSize();
                    assert AstHeatmap.selfCheckMatrixRobotClick(rb9, card9d, dsz9.width / 2, dsz9.height / 2 + 8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 40, 0)
                            : "拖拽反钉 Robot 拖拽应执行";
                    for (int i = 0; i < 15; i++) { AstChart.pumpEdt(); AstChart.nap(20); }   // 事件沉降
                    assert runs9[3] == 0 : "拖拽反钉：拖拽释放不得触发 onClick, got " + runs9[3];
                    assert openCount(fw9) == 1 : "拖拽反钉：拖拽后卡片应仍在, got " + openCount(fw9);
                } catch (Throwable t) {
                    throw new RuntimeException(t);
                } finally {
                    try { AstChart.selfCheckParkCursor(rb9, of9[0]); } catch (Throwable ignore) { }   // 停泊纪律（AstChart ⑬）
                    try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        disposeAllForTest();
                        if (of9[0] != null) { try { of9[0].dispose(); } catch (Throwable ignore) { } }
                    }}); } catch (Throwable ignore) { }
                    disposeAllForTest();
                }
            }
        }

        System.out.println("AstNotification self-check OK");
    }
    /**
     * 自检入口：执行类级 {@code selfCheck}。
     */
    public static void main(String[] args) { selfCheck(); }
}
