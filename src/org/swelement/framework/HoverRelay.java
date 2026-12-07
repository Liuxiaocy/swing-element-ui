package org.swelement.framework;

import java.awt.AWTEvent;
import java.awt.Component;
import javax.swing.JPanel;
import javax.swing.JButton;
import javax.swing.JComponent;
import java.awt.Container;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * 叶子悬停接力：宿主容器在光标移到任意「鼠标敏感」子孙上时仍保持悬停态。
 * <p>
 * <b>根因</b>（2026-11-28 用户实测：输入框清空钮移入即消失）：JDK 8 的轻量派发器
 * （{@code Container.retargetMouseEnterExit}）把 {@code MOUSE_EXITED} 只发给<b>上一个叶子</b>、
 * {@code MOUSE_ENTERED} 只发给<b>新叶子</b>，祖先不收 enter/exit。宿主只在自己与部分子组件上挂
 * mouseEntered/mouseExited 时，光标一移到未挂监听的敏感子孙（清空钮 / 眼睛钮 / 用户插槽组件 /
 * 文本域）上，宿主的悬停态即被上一个叶子的 EXITED 清掉——AstInput 未聚焦时清空钮因此淡出并失效。
 * 「鼠标敏感」= 带鼠标类监听或启用鼠标事件掩码的组件（JTextField、JButton、带 tooltip 的组件、
 * 本库交互组件）；无监听的组件（如纯 JLabel）不会成为叶子，事件落到最近的敏感祖先。
 * <p>
 * <b>做法</b>：Toolkit 级全局监听（{@code AnimatedPopup} 关闭监听同机制；{@code Component.dispatchEventImpl}
 * 第 2 步无条件通知 Toolkit 监听，合成 {@code dispatchEvent} 亦触发，无头自检可用）。任何叶子的
 * enter/exit，按「该叶子是否为已登记宿主的子孙」把悬停进出转交给宿主回调：
 * <ul>
 *   <li>ENTERED：叶子是某宿主的子孙 → 记为该宿主的最近叶子并回调进入；</li>
 *   <li>EXITED：叶子正是某宿主的最近叶子 → 回调离开（不要求仍在宿主层级内——悬停中被摘除的
 *       子组件随后收到的 EXITED 同样要收口，否则宿主悬停态卡死）。</li>
 * </ul>
 * 宿主自身作为叶子（光标在宿主自己的区域上）不经本回调，由宿主自己的监听器负责。
 * 登记表对宿主、回调都只留弱引用：不延长宿主生命周期，宿主回收后条目在下一次事件到来时顺手清理。
 * 回调的强引用由宿主持有——{@link #track} 把它挂到宿主的 client property 上，匿名回调可以直接传入，
 * 垃圾回收之后仍然有效。不能反过来让登记表强持回调：回调通常捕获宿主，登记表强持回调就等于钉住宿主。
 * <p>
 * 叶子间移动的瞬时序为「旧叶子 EXITED → 新叶子 ENTERED」（同一次原生事件内同步成对），宿主回调
 * 先退后进；宿主侧的悬停动画应按目标续接（{@code goTo}），不依赖该瞬时序。
 *
 * @see HoverFadeBehavior
 */
public final class HoverRelay implements AWTEventListener {

    /** 宿主回调：光标进入 / 离开宿主的子孙叶子。 */
    public interface Host {
        /** 光标进入宿主的某个子孙叶子。 */
        void descendantEntered();

        /** 光标离开宿主的最近子孙叶子（且未移入另一个子孙叶子）。 */
        void descendantExited();
    }

    /**
     * 一条登记：宿主 + 该宿主的回调列表 + 最近进入的子孙叶子（EXITED 归属判定用）。
     * <p>回调为列表（评审 Important-2）：同一容器可同时登记多个行为（如 AstCard 的悬停投影
     * 与 AstTooltip 的气泡、AstRichTooltipManager 的富提示、AstPopover 的复合触发器）——
     * 单回调槽会静默顶掉先登记者，组合用法下悬停接力失效。叶子归属按宿主一份记录，回调遍历。</p>
     */
    private static final class Entry {
        final WeakReference<Container> owner;
        final List<WeakReference<Host>> hosts = new ArrayList<WeakReference<Host>>();
        WeakReference<Component> last;

        Entry(Container owner, Host host) {
            this.owner = new WeakReference<Container>(owner);
            hosts.add(new WeakReference<Host>(host));
        }

        /** 回调列表是否已空（可淘汰）。 */
        boolean isEmpty() {
            for (int i = hosts.size() - 1; i >= 0; i--) {
                if (hosts.get(i).get() == null) hosts.remove(i);   // 回调已 GC：顺手清理
            }
            return hosts.isEmpty();
        }
    }

    /** 全局单监听：登记表为进程内唯一，监听器挂各 AppContext 的 Toolkit（track 时幂等重挂）。 */
    private static final HoverRelay RELAY = new HoverRelay();
    private static final List<Entry> ENTRIES = new ArrayList<Entry>();

    /** 宿主上保存「本宿主登记的回调」所用的 client property 键（值为 {@code List<Host>}）。 */
    private static final String HELD_HOSTS = HoverRelay.class.getName() + ".hosts";

    private HoverRelay() { }

    /**
     * 登记宿主：其后代叶子的悬停进出经 {@code host} 回调。同一宿主可登记多个回调（共存，
     * 见 Entry 说明）；同 (宿主, 回调) 对重复登记幂等，在 EDT 上调用。
     *
     * @param owner 宿主容器（非 null）
     * @param host  回调（非 null；通常即宿主自身）。由宿主持有强引用；宿主不是 JComponent 时
     *               无法代为持有，调用方须自己保持回调的引用
     */
    public static void track(Container owner, Host host) {
        if (owner == null || host == null) throw new IllegalArgumentException("owner/host must not be null");
        synchronized (ENTRIES) {
            Entry en = null;
            for (int i = ENTRIES.size() - 1; i >= 0; i--) {
                Entry e = ENTRIES.get(i);
                Container o = e.owner.get();
                if (o == null) { ENTRIES.remove(i); continue; }   // 宿主已回收：顺手清理
                if (o == owner) { en = e; break; }
            }
            if (en == null) {
                ENTRIES.add(new Entry(owner, host));
            } else {
                boolean dup = false;
                for (WeakReference<Host> r : en.hosts) if (r.get() == host) { dup = true; break; }
                if (!dup) en.hosts.add(new WeakReference<Host>(host));
            }
        }
        hold(owner, host);
        // 幂等重挂（AnimatedPopup ensureDismissListenerRegistered 同式）：按调用线程所在 AppContext 的
        // Toolkit 登记；只订 MOUSE_EVENT_MASK（不含 MOTION——移动事件量大且本接力不消费）
        Toolkit tk = Toolkit.getDefaultToolkit();
        tk.removeAWTEventListener(RELAY);
        tk.addAWTEventListener(RELAY, AWTEvent.MOUSE_EVENT_MASK);
    }

    /**
     * 摘除宿主上的单个回调（行为拆卸时调用，重复调用幂等）——不影响同宿主上其余回调
     * （评审 Important-2：多行为共存时互不误杀）。回调清空后条目淘汰。
     *
     * @param owner 宿主容器
     * @param host  要摘除的回调
     */
    public static void untrack(Container owner, Host host) {
        if (owner == null || host == null) return;
        synchronized (ENTRIES) {
            for (int i = ENTRIES.size() - 1; i >= 0; i--) {
                Entry e = ENTRIES.get(i);
                Container o = e.owner.get();
                if (o == null) { ENTRIES.remove(i); continue; }
                if (o != owner) continue;
                for (int j = e.hosts.size() - 1; j >= 0; j--) {
                    if (e.hosts.get(j).get() == host) e.hosts.remove(j);
                }
                if (e.hosts.isEmpty()) ENTRIES.remove(i);
            }
        }
        release(owner, host);
    }

    /**
     * 注销宿主的全部登记（宿主销毁时调用，重复调用幂等）。全局监听器不随条目卸载：
     * 无登记条目时每次鼠标事件只付一次 id 判断的代价。
     *
     * @param owner 宿主容器
     */
    public static void untrack(Container owner) {
        synchronized (ENTRIES) {
            for (int i = ENTRIES.size() - 1; i >= 0; i--) {
                Container o = ENTRIES.get(i).owner.get();
                if (o == owner || o == null) ENTRIES.remove(i);
            }
        }
        releaseAll(owner);
    }

    /**
     * 让宿主持有回调的强引用（挂在宿主的 client property 上；同一回调重复登记幂等）。
     * 回调随宿主一起回收，登记表里的弱引用随之清出，不延长任何生命周期。
     * 非 {@code JComponent} 的容器没有 client property，这时无法代为持有。
     */
    private static void hold(Container owner, Host host) {
        if (!(owner instanceof JComponent)) return;
        JComponent jc = (JComponent) owner;
        @SuppressWarnings("unchecked")
        List<Host> held = (List<Host>) jc.getClientProperty(HELD_HOSTS);
        if (held == null) {
            held = new ArrayList<Host>();
            jc.putClientProperty(HELD_HOSTS, held);
        }
        for (Host h : held) {
            if (h == host) return;
        }
        held.add(host);
    }

    /** 撤回 {@link #hold} 持有的单个回调（按实例比较，重复调用幂等）。 */
    private static void release(Container owner, Host host) {
        if (!(owner instanceof JComponent)) return;
        JComponent jc = (JComponent) owner;
        @SuppressWarnings("unchecked")
        List<Host> held = (List<Host>) jc.getClientProperty(HELD_HOSTS);
        if (held == null) return;
        for (int i = held.size() - 1; i >= 0; i--) {
            if (held.get(i) == host) held.remove(i);
        }
    }

    /** 撤回宿主持有的全部回调（{@link #untrack(Container)} 时调用）。 */
    private static void releaseAll(Container owner) {
        if (!(owner instanceof JComponent)) return;
        ((JComponent) owner).putClientProperty(HELD_HOSTS, null);
    }

    /**
     * 自检入口（门禁 [23/223]）：登记 → 子孙叶子 ENTERED 触发宿主进入、EXITED 无后继触发离开、
     * 非子孙叶子不触发、同宿主多回调共存（评审 Important-2）、单回调摘除不影响其余、
     * untrack(宿主) 全摘、重复登记幂等。合成 dispatchEvent（Toolkit 通知对合成事件同样生效，无头可用）。
     *
     * @param args 未使用
     */
    public static void main(String[] args) {
        final int[] calls = {0};
        JPanel host = new JPanel();
        JButton inner = new JButton("inner");
        host.add(inner);
        JButton alien = new JButton("alien");
        HoverRelay.Host h = new HoverRelay.Host() {
            @Override public void descendantEntered() { calls[0]++; }
            @Override public void descendantExited()  { calls[0]--; }
        };
        HoverRelay.track(host, h);
        long t = System.currentTimeMillis();
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls[0] == 1 : "子孙叶子 ENTERED 应触发宿主进入, calls=" + calls[0];
        alien.dispatchEvent(new java.awt.event.MouseEvent(alien, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls[0] == 1 : "非子孙叶子不得触发, calls=" + calls[0];
        host.dispatchEvent(new java.awt.event.MouseEvent(host, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls[0] == 1 : "宿主自身是叶子时不经接力（自有监听负责）, calls=" + calls[0];
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_EXITED, t, 0, 1, 1, 0, false));
        assert calls[0] == 0 : "叶子 EXITED 无后继应触发离开, calls=" + calls[0];
        // 同宿主多回调共存（评审 Important-2）：第二个回调登记后两者都被驱动；同对重复登记幂等
        final int[] calls2 = {0};
        HoverRelay.Host h2 = new HoverRelay.Host() {
            @Override public void descendantEntered() { calls2[0]++; }
            @Override public void descendantExited()  { calls2[0]--; }
        };
        HoverRelay.track(host, h2);
        HoverRelay.track(host, h2);   // 同对幂等
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls2[0] == 1 && calls[0] == 1
                : "多回调应共存驱动: h1=" + calls[0] + " h2=" + calls2[0];
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_EXITED, t, 0, 1, 1, 0, false));
        assert calls[0] == 0 && calls2[0] == 0 : "多回调离开同收口";
        // 单回调摘除：h2 摘除后 h1 照常驱动（不受影响）
        HoverRelay.untrack(host, h2);
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls[0] == 1 && calls2[0] == 0
                : "摘除单回调不影响其余: h1=" + calls[0] + " h2=" + calls2[0];
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_EXITED, t, 0, 1, 1, 0, false));
        HoverRelay.untrack(host);   // 全摘
        inner.dispatchEvent(new java.awt.event.MouseEvent(inner, java.awt.event.MouseEvent.MOUSE_ENTERED, t, 0, 1, 1, 0, false));
        assert calls[0] == 0 : "untrack(宿主) 后不再驱动, calls=" + calls[0];
        HoverRelay.untrack(host);   // 幂等
        System.out.println("HoverRelay self-check OK");
    }

    @Override public void eventDispatched(AWTEvent event) {
        int id = event.getID();
        if (id != MouseEvent.MOUSE_ENTERED && id != MouseEvent.MOUSE_EXITED) return;
        Object src = event.getSource();
        if (!(src instanceof Component)) return;
        Component leaf = (Component) src;
        Entry[] snapshot;
        synchronized (ENTRIES) { snapshot = ENTRIES.toArray(new Entry[ENTRIES.size()]); }
        boolean entered = id == MouseEvent.MOUSE_ENTERED;
        for (Entry en : snapshot) {
            Container owner = en.owner.get();
            if (owner == null) {
                synchronized (ENTRIES) { ENTRIES.remove(en); }
                continue;
            }
            if (leaf == owner) continue;   // 宿主自身是叶子：宿主自己的监听器负责
            if (entered) {
                if (owner.isAncestorOf(leaf)) {
                    en.last = new WeakReference<Component>(leaf);
                    notifyHosts(en, true);
                }
            } else if (en.last != null && en.last.get() == leaf) {
                en.last = null;
                notifyHosts(en, false);
            } else if (en.last != null && en.last.get() == null) {
                en.last = null;   // 悬停中被摘除且已 GC 的叶子：引用顺手清（评审 Nit-6）
            }
        }
    }

    /** 通知该宿主的全部回调（弱引用已回收的顺手剔除；空条目淘汰）。 */
    private static void notifyHosts(Entry en, boolean entered) {
        List<Host> live = new ArrayList<Host>(en.hosts.size());
        synchronized (ENTRIES) {
            for (int i = en.hosts.size() - 1; i >= 0; i--) {
                Host h = en.hosts.get(i).get();
                if (h == null) en.hosts.remove(i);
                else live.add(h);
            }
            if (en.hosts.isEmpty()) ENTRIES.remove(en);
        }
        for (int i = live.size() - 1; i >= 0; i--) {
            if (entered) live.get(i).descendantEntered();
            else live.get(i).descendantExited();
        }
    }
}
