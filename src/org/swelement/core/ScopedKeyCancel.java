package org.swelement.core;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

/**
 * 手势期 ESC 全局取消工具（实现合理性审查提取，2026-10-05）：封装「组件级手势进行中
 * 按 ESC 取消 + isShowing 自愈 + 幂等挂/摘」模式——此前 AstGantt/AstTableCore/GlassPane/
 * AnimatedPopup 各自实现同一模式（4 份近似拷贝、共享同一组生命周期陷阱）。
 *
 * <p>用法：手势开始时 {@code install(onCancel)}，手势结束/取消时 {@code uninstall()}。
 * install 幂等（重复 install 先摘旧再挂新）；组件不可见时自愈（触发取消而非静默忽略，
 * 与各组件的 removeNotify 双保险互补）。
 *
 * <p>约束：onCancel 在 EDT 上执行（Toolkit 监听器的回调线程）；组件的 removeNotify
 * 应调用 {@code uninstall()}（本工具不自动钩入组件生命周期）。
 */
public final class ScopedKeyCancel {

    private final Component owner;
    private final Runnable onCancel;
    private final java.awt.event.AWTEventListener listener;
    private boolean attached;

    /**
     * 构造。
     *
     * @param owner     宿主组件（用于 isShowing 自愈判定）
     * @param onCancel  ESC 按下时的取消动作（EDT 上执行；非 null）
     * @throws IllegalArgumentException onCancel 为 null
     */
    public ScopedKeyCancel(Component owner, Runnable onCancel) {
        if (onCancel == null) throw new IllegalArgumentException("onCancel must not be null");
        this.owner = owner;
        this.onCancel = onCancel;
        this.listener = new java.awt.event.AWTEventListener() {
            public void eventDispatched(AWTEvent event) {
                if (!attached) return;
                if (event.getID() != KeyEvent.KEY_PRESSED
                        || ((KeyEvent) event).getKeyCode() != KeyEvent.VK_ESCAPE) return;
                // 自愈：宿主已不可见时仍触发取消（收口而非静默忽略，防 Toolkit 强引用泄漏）
                if (ScopedKeyCancel.this.owner != null && !ScopedKeyCancel.this.owner.isShowing()) {
                    uninstall();
                    onCancel.run();
                    return;
                }
                onCancel.run();
            }
        };
    }

    /** 挂载（幂等：已挂时先摘再挂）。 */
    public void install() {
        Toolkit tk = Toolkit.getDefaultToolkit();
        tk.removeAWTEventListener(listener);
        tk.addAWTEventListener(listener, AWTEvent.KEY_EVENT_MASK);
        attached = true;
    }

    /** 摘除（幂等：未挂时无操作）。 */
    public void uninstall() {
        if (!attached) return;
        Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
        attached = false;
    }

    /** 是否已挂载。 */
    public boolean isAttached() { return attached; }
}
