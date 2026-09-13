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
 * 禁用态由组件既有的 enabled 处理负责，本类只响应进入/离开。
 */
public final class HoverFadeBehavior extends MouseAdapter {

    private final AnimationManager anim;
    private boolean attached;

    private HoverFadeBehavior(AnimationManager anim) { this.anim = anim; }

    /** 安装到组件并返回行为句柄（重复 attach 同一返回值幂等）。 */
    public static HoverFadeBehavior attach(java.awt.Component component, AnimationManager anim) {
        final HoverFadeBehavior b = new HoverFadeBehavior(anim);
        component.addMouseListener(b);
        b.attached = true;
        return b;
    }

    /** 拆卸（组件从层级移除等场景）。 */
    public void detach(java.awt.Component component) {
        if (attached) {
            component.removeMouseListener(this);
            attached = false;
        }
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        if (attached) anim.start(AnimationManager.HOVER);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        if (attached) anim.stop(AnimationManager.HOVER);
    }

    /**
     * 自检入口：enter → progress 朝 1；exit → 朝 0；detach 后事件不再驱动。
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

            HoverFadeBehavior b = HoverFadeBehavior.attach(panel, am);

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
            b.detach(panel);
            b.detach(panel);
            panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 5, 5, 0, false));
            b.mouseEntered(null);
            b.mouseExited(null);
            assert am.getProgress(AnimationManager.HOVER) == 0f
                    : "detach 后 enter/exit 不应驱动动画，实际 " + am.getProgress(AnimationManager.HOVER);
        } finally {
            Animator.setAnimationsEnabled(true);
        }
        System.out.println("HoverFadeBehavior self-check OK");
    }
}
