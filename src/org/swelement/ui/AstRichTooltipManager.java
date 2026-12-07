package org.swelement.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.IdentityHashMap;
import java.util.WeakHashMap;
import org.swelement.framework.HoverRelay;

/**
 * 富文本 Tooltip 全局鼠标跟踪单例 — Swing {@code ToolTipManager} 模式 +
 * WebLaF {@code HotkeyManager} 式 WeakHashMap 防泄漏注册。
 *
 * <p>为任意 {@link Component} 注册 {@link AstRichTooltip}：鼠标悬停 500ms 后弹出、
 * 离开（或按下）立即消失。注册表使用 {@link WeakHashMap}，宿主组件失去强引用后
 * 自动从注册表清理，不阻止 GC。</p>
 *
 * <h3>防泄漏要点</h3>
 * <ul>
 *   <li>注册表：{@code WeakHashMap<Component, AstRichTooltip>}，值（标题/描述字符串）
 *       不反向持有键</li>
 *   <li>鼠标监听器：所有组件共用一个无状态监听器实例（通过事件 source 定位组件），
 *       监听器不持有任何组件引用，不破坏 WeakHashMap 回收</li>
 * </ul>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * AstRichTooltipManager.getInstance().register(btn,
 *         new AstRichTooltip("删除", "该操作不可撤销。\n确认后立即生效。"));
 * AstRichTooltipManager.getInstance().unregister(btn);
 * }</pre>
 *
 * @see AstRichTooltip
 */
public final class AstRichTooltipManager {

    /** 悬停弹出延迟（毫秒）。 */
    static final int SHOW_DELAY_MS = 500;

    /** 全局单例。 */
    private static final AstRichTooltipManager INSTANCE = new AstRichTooltipManager();

    /** 注册表：WeakHashMap 键为宿主组件，无强引用后自动清理（值不反向持有键）。 */
    private final WeakHashMap<Component, AstRichTooltip> tooltips = new WeakHashMap<Component, AstRichTooltip>();

    /**
     * 所有注册组件共用的无状态监听器：只通过事件 source 定位宿主，
     * 不捕获任何组件引用（保证 WeakHashMap 键可回收）。
     * 注意：AWT 的 addMouseListener 对同一实例重复 add **不去重**（自检实证），
     * 故 {@link #register} 以「首次注册才挂载」保证幂等，与 unregister 成对。
     */
    private final MouseAdapter sharedListener = new MouseAdapter() {
        @Override public void mouseEntered(MouseEvent e) { scheduleShow(e.getComponent()); }
        @Override public void mouseExited(MouseEvent e)  { cancelAndHide(e.getComponent()); }
        @Override public void mousePressed(MouseEvent e) { cancelAndHide(e.getComponent()); }
    };

    /** 待弹出的延迟定时器（同一时刻至多一个）。 */
    private Timer pendingTimer;
    /** 待弹出的宿主组件。 */
    private Component pendingComponent;
    /** 当前弹层对应的宿主组件（null = 未显示）。 */
    private Component shownInvoker;

    private AstRichTooltipManager() { }

    /** 获取全局单例。 */
    public static AstRichTooltipManager getInstance() { return INSTANCE; }

    /**
     * 为宿主组件注册富文本 Tooltip：悬停 500ms 后弹出、离开消失。
     * 重复注册覆盖旧 Tooltip；监听器按 AWT 语义去重，重复注册安全。
     *
     * @param component 宿主组件，不能为 null
     * @param tooltip   Tooltip 内容，不能为 null
     * @throws IllegalArgumentException component 或 tooltip 为 null
     */
    public synchronized void register(Component component, AstRichTooltip tooltip) {
        if (component == null) throw new IllegalArgumentException("component must not be null");
        if (tooltip == null) throw new IllegalArgumentException("tooltip must not be null");
        boolean alreadyRegistered = tooltips.containsKey(component);
        tooltips.put(component, tooltip);
        if (!alreadyRegistered) component.addMouseListener(sharedListener);   // AWT 不去重：首挂才加
        // 叶子悬停接力（2026-11-28，容器型宿主）：JDK 只把 enter/exit 发给最深叶子、不发给祖先——
        // 宿主为容器时光标移到其内部子件上只收 EXITED，Tooltip 立即收起且不再显示。进入重新调度；
        // 离开延后一拍（叶子间移动的 EXITED 后同一次原生事件内紧随新叶子 ENTERED，一拍内已有新进入则不收）。
        if (component instanceof Container) {
            // 重复注册是覆盖语义：先摘上一份接力回调。HoverRelay.track 把回调挂在宿主上持有，
            // 旧回调不会再被 GC 清走，不摘的话它会一直被驱动，unregister 也摘不到它。
            HoverRelay.Host previous = relayHosts.remove(component);
            if (previous != null) {
                HoverRelay.untrack((Container) component, previous);
            }
            final boolean[] inside = {false};
            // 闭包经弱引用持 component：值不得强持弱键表的键（同 AstTooltip 口径）
            final java.lang.ref.WeakReference<Component> compRef =
                    new java.lang.ref.WeakReference<Component>(component);
            HoverRelay.Host relayHost = new HoverRelay.Host() {
                @Override public void descendantEntered() {
                    Component c = compRef.get();
                    if (c == null) return;
                    inside[0] = true;
                    scheduleShow(c);
                }
                @Override public void descendantExited() {
                    inside[0] = false;
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override public void run() {
                            Component c = compRef.get();
                            if (!inside[0] && c != null) cancelAndHide(c);
                        }
                    });
                }
            };
            relayHosts.put(component, relayHost);   // unregister 时按对精确摘除（多行为共存不误杀）
            HoverRelay.track((Container) component, relayHost);
        }
    }

    /** 叶子悬停接力回调登记表（unregister 精确摘除用）。弱键与 tooltips 同口径：宿主
     *  被 GC 后条目自动清理（强键会钉住宿主造成泄漏）。 */
    private final WeakHashMap<Component, HoverRelay.Host> relayHosts =
            new WeakHashMap<Component, HoverRelay.Host>();

    /**
     * 注销宿主组件的富文本 Tooltip：移除监听、取消待弹定时器、
     * 若该组件的 Tooltip 正在显示则立即隐藏。
     *
     * @param component 宿主组件，不能为 null
     * @throws IllegalArgumentException component 为 null
     */
    public synchronized void unregister(Component component) {
        if (component == null) throw new IllegalArgumentException("component must not be null");
        tooltips.remove(component);
        component.removeMouseListener(sharedListener);
        HoverRelay.Host rh = relayHosts.remove(component);
        if (rh != null && component instanceof Container) {
            HoverRelay.untrack((Container) component, rh);   // 只摘本管理器回调（多行为共存不误杀）
        }
        if (pendingComponent == component) cancelPendingTimer();
        if (shownInvoker == component) {
            AstRichTooltip.hide();
            shownInvoker = null;
        }
    }

    /** 当前注册表条数（WeakHashMap.size() 会先清理失效条目；自检用）。 */
    synchronized int registeredCount() { return tooltips.size(); }

    /** 当前正在显示 Tooltip 的宿主组件（自检用）。 */
    synchronized Component shownInvoker() { return shownInvoker; }

    /** 当前是否正在为该宿主计时待弹（自检与 JUnit 用）。 */
    synchronized boolean isPendingFor(Component c) { return pendingComponent == c && pendingTimer != null; }

    /** 悬停进入：调度 500ms 延迟弹出。 */
    private synchronized void scheduleShow(final Component component) {
        cancelPendingTimer();
        pendingComponent = component;
        Timer tm = new Timer(SHOW_DELAY_MS, null);
        tm.setRepeats(false);
        tm.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            synchronized (AstRichTooltipManager.this) {
                pendingTimer = null;
                pendingComponent = null;
            }
            showFor(component);
        }});
        pendingTimer = tm;
        tm.start();
    }

    /** 实际弹出：宿主仍注册且正在显示时，通过共享弹层显示。 */
    private void showFor(Component component) {
        AstRichTooltip tip;
        synchronized (this) {
            tip = tooltips.get(component); // WeakHashMap.get 同时清理失效条目
            if (tip == null) return;
            shownInvoker = component;
        }
        AstRichTooltip.showNow(component, tip);
    }

    /** 离开/按下：取消待弹定时器，若该组件正在显示则隐藏。 */
    private synchronized void cancelAndHide(Component component) {
        if (pendingComponent == component) cancelPendingTimer();
        if (shownInvoker == component) {
            AstRichTooltip.hide();
            shownInvoker = null;
        }
    }

    /** 停止并清空待弹定时器。 */
    private void cancelPendingTimer() {
        if (pendingTimer != null) {
            pendingTimer.stop();
            pendingTimer = null;
        }
        pendingComponent = null;
    }

    // === 自检（i18n 收尾批补：原管理器无任何断言） ===

    /**
     * 最小自检：IAE 守卫、注册/注销计数与幂等、监听器随注册挂载随注销摘除。
     * 弹出/隐藏全链路由 AstRichTooltip.selfCheck 覆盖（共享本单例），此处不重复。
     * 仅在 -ea 下生效。
     */
    static void selfCheck() {
        AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        boolean threw = false;
        try { mgr.register(null, new AstRichTooltip("t", "d")); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "register(null,..) 应抛 IAE"; threw = false;
        try { mgr.register(new JButton(), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "register(..,null) 应抛 IAE"; threw = false;
        try { mgr.unregister(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "unregister(null) 应抛 IAE";

        int base = mgr.registeredCount();
        JButton host = new JButton();
        int listenersBefore = host.getMouseListeners().length;
        mgr.register(host, new AstRichTooltip("标题", "描述"));
        assert mgr.registeredCount() == base + 1 : "注册后计数 +1";
        assert host.getMouseListeners().length == listenersBefore + 1 : "共享监听器应挂载";
        mgr.register(host, new AstRichTooltip("覆盖", "重复注册覆盖旧值"));
        assert mgr.registeredCount() == base + 1 : "重复注册覆盖（计数不增）";
        assert host.getMouseListeners().length == listenersBefore + 1 : "AWT 监听器去重（不重复挂载）";
        mgr.unregister(host);
        assert mgr.registeredCount() == base : "注销后计数还原";
        assert host.getMouseListeners().length == listenersBefore : "注销应摘除监听器";
        mgr.unregister(host);   // 幂等：不抛
        assert mgr.registeredCount() == base : "重复注销幂等";

        // ---- 叶子悬停接力（2026-11-28）：容器型宿主的内部子件上 Tooltip 不得收起 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：宿主为容器时光标移到其内部按钮上
        // 只收 EXITED → cancelAndHide，Tooltip 立即收起且不再显示。按真实派发语义（容器 EXITED +
        // 子按钮 ENTERED）验证待弹计时保持；真正离开容器（一拍后无新进入）才取消。
        {
            JPanel panelHost = new JPanel();
            JButton panelInner = new JButton("inner");
            panelHost.add(panelInner);
            mgr.register(panelHost, new AstRichTooltip("标题", "描述"));
            long ht = System.currentTimeMillis();
            panelHost.dispatchEvent(new MouseEvent(panelHost, MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
            assert mgr.pendingTimer != null : "进入容器宿主应调度显示";
            panelHost.dispatchEvent(new MouseEvent(panelHost, MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
            panelInner.dispatchEvent(new MouseEvent(panelInner, MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { /* 冲刷延后的收起判定 */ } }); } catch (Exception ignore) { }
            assert mgr.pendingTimer != null && mgr.pendingComponent == panelHost
                    : "光标在容器宿主的子件上应保持待弹（不得收起）";
            panelInner.dispatchEvent(new MouseEvent(panelInner, MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { /* 冲刷延后的收起判定 */ } }); } catch (Exception ignore) { }
            assert mgr.pendingTimer == null : "离开容器宿主后待弹计时应取消";
            mgr.unregister(panelHost);
        }

        System.out.println("AstRichTooltipManager self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { selfCheck(); }
}
