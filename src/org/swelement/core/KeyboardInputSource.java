package org.swelement.core;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

/**
 * 最近输入源探测器（focus-visible 语义，2026-10-23 高级交互 I1）。
 * <p>
 * 进程级单例：记录最近一次用户输入来自<b>键盘</b>还是<b>鼠标</b>，供焦点环等
 * focus-visible 类反馈判定「该不该显示」。业界标准语义：
 * <ul>
 *   <li>任意 {@code KEY_PRESSED / KEY_TYPED} → 键盘模式</li>
 *   <li>任意鼠标 {@code PRESSED / RELEASED / CLICKED} 与滚轮 → 鼠标模式</li>
 *   <li>鼠标<b>移动/拖拽不算</b>输入源切换——键盘导航中掠过鼠标不应隐藏焦点环</li>
 *   <li>进程初始态 = 鼠标模式（false）：未发生任何输入前，程序化焦点不画环</li>
 * </ul>
 * <p>
 * 机制：单个 {@link AWTEventListener} 同时监听 KEY_EVENT_MASK | MOUSE_EVENT_MASK
 * | MOUSE_WHEEL_EVENT_MASK（三 mask 一监听器，GlassPane 式挂摘卫生），首次查询时惰性挂载、
 * 进程生命周期内常驻（全局单件无宿主窗口引用，无泄漏面）。
 * <p>
 * 线程：标记位 volatile，任意线程可查；监听回调在 EDT。
 */
public final class KeyboardInputSource {

    /** 最近输入是否来自键盘（false=鼠标/未输入）。 */
    private static volatile boolean lastInputKeyboard = false;
    /** 惰性挂载幂等标志。 */
    private static boolean attached;

    /** 三 mask 合一的事件监听：键→键盘模式，鼠标点击/滚轮→鼠标模式。 */
    private static final AWTEventListener LISTENER = new AWTEventListener() {
        /** 分发回调：按事件类别翻转输入源标记。 */
        public void eventDispatched(AWTEvent e) {
            if (e instanceof KeyEvent) {
                int id = e.getID();
                if (id == KeyEvent.KEY_PRESSED || id == KeyEvent.KEY_TYPED) {
                    lastInputKeyboard = true;
                }
            } else if (e instanceof MouseEvent) {
                int id = e.getID();
                if (id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED
                        || id == MouseEvent.MOUSE_CLICKED || id == MouseEvent.MOUSE_WHEEL) {
                    lastInputKeyboard = false;
                }
            }
        }
    };

    private KeyboardInputSource() { }

    /**
     * 最近一次用户输入是否来自键盘。
     * <p>首次调用惰性挂载全局监听；此后进程内常驻。
     *
     * @return true=键盘模式（focus-visible 反馈应显示），false=鼠标模式/未输入
     */
    public static boolean isLastInputKeyboard() {
        ensureAttached();
        return lastInputKeyboard;
    }

    /** 惰性挂载（幂等）。 */
    private static synchronized void ensureAttached() {
        if (attached) return;
        Toolkit tk = Toolkit.getDefaultToolkit();
        tk.addAWTEventListener(LISTENER, AWTEvent.KEY_EVENT_MASK
                | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
        attached = true;
    }

    // ---- 自检通道（GlassPane.escKeyListenerForTest 同款：绕过 Toolkit 布线直喂真分支逻辑）----

    /** 自检：标记为键盘输入源。 */
    public static void markKeyboardInputForTest() { lastInputKeyboard = true; }
    /** 自检：标记为鼠标输入源（=初始态）。 */
    public static void markMouseInputForTest() { lastInputKeyboard = false; }
    /** 自检：取内部监听器（macOS 等平台不向无焦点窗口派发合成键鼠事件时直喂）。 */
    public static AWTEventListener listenerForTest() { ensureAttached(); return LISTENER; }

    /** 自检：键鼠事件分类翻转 / 复位 / 真实事件队列投递。 */
    static void selfCheck() {
        markMouseInputForTest();
        assert !lastInputKeyboard : "初始态应为鼠标模式";

        // 直喂分支逻辑（不依赖平台派发）
        AWTEventListener l = listenerForTest();
        java.awt.Button probe = new java.awt.Button(); // 任意组件源即可
        l.eventDispatched(new KeyEvent(probe, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_A, 'a'));
        assert KeyboardInputSource.isLastInputKeyboard() : "KEY_PRESSED → 键盘模式";
        l.eventDispatched(new MouseEvent(probe, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 0, 0, 1, false));
        assert !KeyboardInputSource.isLastInputKeyboard() : "MOUSE_CLICKED → 鼠标模式";
        l.eventDispatched(new KeyEvent(probe, KeyEvent.KEY_TYPED,
                System.currentTimeMillis(), 0, 0, 'b'));
        assert KeyboardInputSource.isLastInputKeyboard() : "KEY_TYPED → 键盘模式";
        // 移动/拖拽不切换模式
        l.eventDispatched(new MouseEvent(probe, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 0, 0, 0, false));
        assert KeyboardInputSource.isLastInputKeyboard() : "MOUSE_MOVED 不得切换模式";
        l.eventDispatched(new java.awt.event.MouseWheelEvent(probe,
                MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0, 0, 0, 0, false,
                java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1));
        assert !KeyboardInputSource.isLastInputKeyboard() : "滚轮 → 鼠标模式";
        // KEY_RELEASED 单独不算（仅按下/输入触发）
        l.eventDispatched(new KeyEvent(probe, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_A, 'a'));
        assert !KeyboardInputSource.isLastInputKeyboard() : "KEY_RELEASED 不切换模式（保持鼠标）";

        // 真实事件队列路径（Windows 正常派发；无焦点窗口平台失败不视为断言失败——直喂已覆盖真分支）
        markMouseInputForTest();
        Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new KeyEvent(probe,
                KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_Z, 'z'));
        try { Thread.sleep(120); } catch (InterruptedException ignore) { }
        if (KeyboardInputSource.isLastInputKeyboard()) {
            // 真实路径可达——再投一个鼠标事件验证回落
            Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(probe,
                    MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 0, 0, 1, false));
            try { Thread.sleep(120); } catch (InterruptedException ignore) { }
            assert !KeyboardInputSource.isLastInputKeyboard() : "真实队列鼠标事件应回落鼠标模式";
        } else {
            System.err.println("[KeyboardInputSource] 自检降级：无焦点窗口平台不派发合成键事件（真分支已由直喂覆盖）");
        }

        markMouseInputForTest();   // 收尾复位，不污染后续自检
        // 挂载幂等性：二次查询不重复挂载
        int count = Toolkit.getDefaultToolkit().getAWTEventListeners(
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK).length;
        KeyboardInputSource.isLastInputKeyboard();
        assert Toolkit.getDefaultToolkit().getAWTEventListeners(
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK).length == count
                : "重复查询不得重复挂载监听器";
        System.out.println("KeyboardInputSource self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
