package org.swelement.framework;

import org.swelement.core.AnimationManager;
import org.swelement.core.Animator;
import org.swelement.core.Easing;

import javax.swing.JPanel;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 悬停淡入淡出行为：封装"鼠标进入 → hover 动画启动、离开 → 停止"的样板
 * （WebLaF AnimationBehavior 模式，spec §3.3）。
 * <p>hover 动画名取 {@link AnimationManager#HOVER}；组件需先
 * {@code anim.register(AnimationManager.HOVER, ...)}。
 * <p><b>关于禁用守卫</b>：JDK 对禁用的轻量组件仍会派发鼠标 enter/exit——
 * {@code Container.getMouseEventTargetImpl}、{@code MouseEventTargetFilter.accept} 与
 * {@code Component.dispatchEventImpl}（JDK 8）均不检查 enabled。因此组件侧原来的
 * {@code isEnabled()} 守卫是承重语义，迁移时不能丢弃：需要保留"禁用不响应悬停"的组件
 * （如 AstCard）应使用 {@link #attach(java.awt.Component, AnimationManager, boolean)}
 * 传 {@code guardEnabled=true}；无禁用诉求的组件用无守卫重载即可。
 * <p><b>叶子悬停接力</b>（2026-11-28）：JDK 只把 mouse enter/exit 发给光标下最深的叶子、不发给祖先
 * （详见 {@link HoverRelay}）——宿主是容器时，光标移到其内部敏感子孙（卡片内容里的按钮、输入框、
 * 滚动区）上会先收 EXITED。宿主为 {@link java.awt.Container} 时 attach 同时登记接力：子孙叶子的
 * 悬停进出同样驱动 HOVER 动画，{@link #detach()} 一并注销。
 */
public final class HoverFadeBehavior extends MouseAdapter implements HoverRelay.Host {

    private final AnimationManager anim;
    /** attach 的宿主组件：禁用守卫查询与 {@link #detach()} 需要。 */
    private final java.awt.Component component;
    /** true 时 enter/exit 先查 {@code component.isEnabled()}，禁用直接忽略。 */
    private final boolean guardEnabled;
    private boolean attached;
    /** 宿主为容器且已登记叶子悬停接力：detach 时需注销。 */
    private boolean relayed;

    private HoverFadeBehavior(java.awt.Component component, AnimationManager anim, boolean guardEnabled) {
        this.component = component;
        this.anim = anim;
        this.guardEnabled = guardEnabled;
    }

    /** 无守卫安装：enter/exit 无条件驱动 hover 动画。返回行为句柄，重复 detach 幂等。 */
    public static HoverFadeBehavior attach(java.awt.Component component, AnimationManager anim) {
        return attach(component, anim, false);
    }

    /**
     * 带禁用守卫安装：{@code guardEnabled=true} 时 mouseEntered/mouseExited 先查
     * {@code component.isEnabled()}，禁用直接 return（不驱动动画）。
     * <p>用于原 listener 同时守卫 enter 与 exit 的组件——守卫语义由本行为承担，
     * 组件侧即可删除等价样板。宿主为容器时同时登记叶子悬停接力。返回行为句柄，重复 detach 幂等。
     */
    public static HoverFadeBehavior attach(java.awt.Component component, AnimationManager anim, boolean guardEnabled) {
        final HoverFadeBehavior b = new HoverFadeBehavior(component, anim, guardEnabled);
        component.addMouseListener(b);
        b.attached = true;
        if (component instanceof java.awt.Container) {
            HoverRelay.track((java.awt.Container) component, b);
            b.relayed = true;
        }
        return b;
    }

    /** 拆卸（组件从层级移除等场景），使用 attach 时记录的宿主组件引用；同时注销叶子悬停接力。 */
    public void detach() {
        if (attached) {
            component.removeMouseListener(this);
            attached = false;
        }
        if (relayed) {
            HoverRelay.untrack((java.awt.Container) component, this);   // 只摘本行为（多行为共存不误杀）
            relayed = false;
        }
    }

    /**
     * 叶子悬停接力回调（{@link HoverRelay.Host}）：光标进入宿主的子孙叶子，等价于宿主进入。
     */
    @Override
    public void descendantEntered() { mouseEntered(null); }

    /**
     * 叶子悬停接力回调（{@link HoverRelay.Host}）：光标离开宿主的最近子孙叶子，等价于宿主离开。
     */
    @Override
    public void descendantExited() { mouseExited(null); }

    /**
     * 鼠标进入：启动 hover 动画（{@code anim.start(HOVER)}）；未 attach，或禁用守卫
     * 命中（guardEnabled 且组件已禁用）时直接返回不驱动。
     *
     * @param e 鼠标事件（未使用）
     */
    @Override
    public void mouseEntered(MouseEvent e) {
        if (!attached) return;
        if (guardEnabled && !component.isEnabled()) return;
        anim.start(AnimationManager.HOVER);
    }

    /**
     * 鼠标离开：停止 hover 动画（{@code anim.stop(HOVER)}）；未 attach 或禁用守卫
     * 命中时直接返回。
     *
     * @param e 鼠标事件（未使用）
     */
    @Override
    public void mouseExited(MouseEvent e) {
        if (!attached) return;
        if (guardEnabled && !component.isEnabled()) return;
        anim.stop(AnimationManager.HOVER);
    }

    /**
     * 自检入口：enter → progress 朝 1；exit → 朝 0；detach 后事件不再驱动；
     * 守卫模式下禁用组件的 enter/exit 均不驱动。
     * <p>
     * 断言确定性：临时关闭全局动画（{@link Animator#setAnimationsEnabled(boolean)}），
     * go/playTo 直接跳终值，progress 断言无需等待时钟（与 Animator 自检同法）。
     * enter 用真实 {@code dispatchEvent} 验证 listener 接线，detach 后同时验证
     * 事件分发与直接调用两条路径均不再驱动。
     */
    public static void main(String[] args) {
        Animator.setAnimationsEnabled(false);
        try {
            JPanel panel = new JPanel();
            AnimationManager am = new AnimationManager(panel);
            am.register(AnimationManager.HOVER, 150, Easing::easeInOut);
            assert am.getProgress(AnimationManager.HOVER) == 0f : "初始 progress 应为 0";

            // ---- 无守卫模式 ----
            HoverFadeBehavior b = HoverFadeBehavior.attach(panel, am);
            assert panel.isEnabled() : "panel 默认启用";

            // enter：真实事件分发（验证 listener 已安装），progress 朝 1
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 5, 5, 0, false));
            assert am.getProgress(AnimationManager.HOVER) == 1f
                    : "enter 后 progress 应到 1，实际 " + am.getProgress(AnimationManager.HOVER);

            // exit：progress 朝 0
            b.mouseExited(null);
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "exit 后 progress 应到 0，实际 " + am.getProgress(AnimationManager.HOVER);

            // detach：重复 detach 幂等；之后事件分发与直接调用都不得驱动动画
            b.detach();
            b.detach();
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 5, 5, 0, false));
            b.mouseEntered(null);
            b.mouseExited(null);
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "detach 后 enter/exit 不应驱动动画，实际 " + am.getProgress(AnimationManager.HOVER);

            // ---- 守卫模式（guardEnabled=true）：禁用时 enter/exit 均被拦截 ----
            HoverFadeBehavior g = HoverFadeBehavior.attach(panel, am, true);

            panel.setEnabled(false);
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 5, 5, 0, false));
            g.mouseEntered(null);
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "禁用时 enter 不应驱动动画，实际 " + am.getProgress(AnimationManager.HOVER);

            panel.setEnabled(true);
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 5, 5, 0, false));
            assert am.getProgress(AnimationManager.HOVER) == 1f
                    : "重新启用后 enter 应驱动到 1，实际 " + am.getProgress(AnimationManager.HOVER);

            panel.setEnabled(false);
            g.mouseExited(null);
            assert am.getProgress(AnimationManager.HOVER) == 1f
                    : "禁用时 exit 应被守卫拦截（progress 保持），实际 " + am.getProgress(AnimationManager.HOVER);

            panel.setEnabled(true);
            g.mouseExited(null);
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "启用时 exit 应驱动回 0，实际 " + am.getProgress(AnimationManager.HOVER);

            // ---- 叶子悬停接力：宿主是容器时，光标移到其内部按钮上 HOVER 不回落 ----
            // JDK 只把 enter/exit 发给最深叶子（Container.retargetMouseEnterExit）：按真实派发语义
            // 「面板 EXITED + 子按钮 ENTERED」验证 progress 保持 1；离开子按钮且无后继进入才回 0。
            javax.swing.JPanel host = new javax.swing.JPanel();
            javax.swing.JButton inner = new javax.swing.JButton("inner");
            host.add(inner);
            HoverFadeBehavior r = HoverFadeBehavior.attach(host, am);
            long t = System.currentTimeMillis();
            host.dispatchEvent(new MouseEvent(host, MouseEvent.MOUSE_ENTERED, t, 0, 5, 5, 0, false));
            assert am.getProgress(AnimationManager.HOVER) == 1f : "容器宿主进入后应为 1";
            host.dispatchEvent(new MouseEvent(host, MouseEvent.MOUSE_EXITED, t, 0, 5, 5, 0, false));
            inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_ENTERED, t, 0, 5, 5, 0, false));
            assert am.getProgress(AnimationManager.HOVER) == 1f
                    : "光标移到容器内的子按钮上应保持 1，实际 " + am.getProgress(AnimationManager.HOVER);
            inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_EXITED, t, 0, 5, 5, 0, false));
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "离开子按钮且无后继进入应回 0，实际 " + am.getProgress(AnimationManager.HOVER);
            r.detach();
            r.detach();
            HoverRelay.untrack(host);   // 自检收尾：清掉本进程的接力登记
        } finally {
            Animator.setAnimationsEnabled(true);
        }
        System.out.println("HoverFadeBehavior self-check OK");
    }
}
