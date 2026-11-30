package org.swelement.core;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * 玻璃面板组件，用于在 Swing 应用中显示半透明遮罩层。
 * 支持淡入淡出动画，常用于模态对话框或抽屉组件的背景遮罩。
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * GlassPane gp = GlassPane.install(frame);
 * gp.setActive(true);  // 显示遮罩
 * gp.setActive(false); // 隐藏遮罩
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>使用 Animator 实现平滑的 alpha 动画</li>
 *   <li>自动处理鼠标和键盘事件，防止用户与底层组件交互</li>
 *   <li>支持快速开关，通过 hideTimer 避免状态冲突</li>
 * </ul>
 */
public class GlassPane extends JPanel {
    /** 模态遮罩终态 alpha（S-11 遮罩统一）：80→128（50%，EP rgba(0,0,0,0.5) 惯例）。
     *  Dialog/Drawer/MessageBox 共用本 GlassPane，一处收敛。 */
    static final int MASK_ALPHA = 128;

    private final Animator.Listener fadeListener = new Animator.Listener() {
        /** 淡入淡出帧回调：按方向换算 alpha（淡出从 startAlpha 起衰减、淡入升至 MASK_ALPHA）并重绘。 */
        public void update(float v) {
            alpha = fadeDirectionOut ? Math.round((1f - v) * startAlpha) : Math.round(v * MASK_ALPHA);
            repaint();
        }
    };
    // S-10：遮罩淡入淡出时长走主题 base 档（原 200）
    private final Animator alphaAnim = new Animator(
            org.swelement.core.theme.ThemeManager.getCurrent().getAnimBase(),
            new org.swelement.core.Easing() {
                /** 遮罩缓动：委托三次方缓出（淡入起步快、收尾平滑）。 */
                public float apply(float t) { return org.swelement.core.Easing.easeOut(t); }
            }, fadeListener);
    private int startAlpha = 0;
    private boolean fadeDirectionOut = false;
    private int alpha;
    /** 淡出结束后把面板藏掉的一次性定时器（时长 = 主题 animBase，与 alphaAnim 同源）。
     *  重激活时必须取消，否则陈旧的隐藏动作会在淡出时长后关闭刚重新打开的抽屉
     *  （快速开关失效的根因）。 */
    private Timer hideTimer;
    /** Esc 动作（模态期窗口级生效）：AstDialog 等设置，null=无。 */
    private Runnable escapeAction;
    /** 激活前的焦点属主：遮罩关闭后归还（审核 F13——抢焦点的归还半边）。 */
    private Component previousFocusOwner;
    /** Esc 全局键监听：仅在设有 escapeAction 的激活期挂载，失活即摘（与弹层惰性
     *  AWT 监听同款生命周期——Toolkit 级监听是合成按键测试与真实键盘共同可达的
     *  唯一路径；InputMap 的 WHEN_IN_FOCUSED_WINDOW 注册在 gp 抢焦点结构下不可靠）。 */
    private final java.awt.event.AWTEventListener escKeyListener = new java.awt.event.AWTEventListener() {
        /** Esc 全局键监听：激活期窗口按 Esc → 触发 escapeAction；未设动作/未显示时直返。 */
        public void eventDispatched(AWTEvent event) {
            if (escapeAction == null || !isVisible()) return;
            if (event.getID() != java.awt.event.KeyEvent.KEY_PRESSED
                    || ((java.awt.event.KeyEvent) event).getKeyCode() != java.awt.event.KeyEvent.VK_ESCAPE) return;
            // 窗口归属过滤（2026-10-05 全面审查修复）：Toolkit 级监听在组件 InputMap
            // 消费之前收到事件——不过滤窗口则 A 窗按 Esc 会触发 B 窗对话框 cancel（双窗齐关）；
            // 弹层（AnimatedPopup 同款口径）先消费 Esc 时同帧仍触发（对话框内弹层场景
            // 丢输入）。按键窗口须属于本 GlassPane 的宿主窗口才响应。
            java.awt.Component src2 = ((java.awt.event.KeyEvent) event).getComponent();
            if (src2 != null) {
                // 源组件本身是 Window 时直接用（getWindowAncestor 从 getParent() 起遍历，
                // 对 JFrame 等顶层组件返回 null——2026-10-05 修复发现并修正）
                java.awt.Window keyWin = src2 instanceof java.awt.Window
                        ? (java.awt.Window) src2 : javax.swing.SwingUtilities.getWindowAncestor(src2);
                java.awt.Window myWin = javax.swing.SwingUtilities.getWindowAncestor(GlassPane.this);
                if (keyWin != null && keyWin != myWin) return;
            }
            escapeAction.run();
        }
    };
    private boolean escListenerAttached;

    /** 自检访问器：macOS 等平台向无焦点窗口 post 的 KeyEvent 不经 Toolkit 监听器分发，
     *  自检在投递超时后直接向监听器喂同一 KeyEvent——真分支逻辑（激活守卫/键码判定/
     *  escapeAction）全量受测，仅绕过 Toolkit 布线（AstGantt.escListenerForTest 同款）。 */
    public java.awt.event.AWTEventListener escKeyListenerForTest() { return escKeyListener; }

    /** 创建透明玻璃面板（默认不透明度 0，配合 {@link #setActive(boolean)} 使用）。 */
    public GlassPane() {
        setOpaque(false);
        // 2026-11-30 用户实测缺陷修复（模态穿透）：AWT 轻量派发器只把鼠标事件派给「有监听或
        // enableEvents」的最深组件——玻璃面板此前零监听零掩码，派发器直接跳过它点到背后组件，
        // processMouseEvent/processMouseMotionEvent 里的 consume() 从未被调用（死代码），模态只剩
        // 键盘半边。启用三掩码使本面板成为事件目标（子件更深仍优先命中，弹层/按钮不受影响）。
        enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK
                | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
    }

    /**
     * 设置 Esc 动作（模态遮罩激活期窗口级生效，按一次触发一次 run）；null=清除。
     * 首次设置非 null 时挂载全局键监听；清除（null）时同步摘除监听器
     * （{@code removeAWTEventListener}），{@link #setActive(boolean)} 置 false 时经本方法清除。
     * <p>
     * 泄漏修复（perf-idle ①）：旧实现只置空动作、Toolkit 监听器常驻——每个 Dialog/
     * Drawer/PrintPreview 实例化过的窗口都把监听器（连同 this 与宿主窗口的强引用链）
     * 留在 Toolkit 里，开关联动越多泄漏越大（MB 级）。
     * <p>
     * 行为不变论证：监听器首行 {@code escapeAction == null || !isVisible()} 即 return，
     * 「挂着空转」与「不挂」对外零差别——null 期不响应任何按键；下次设置非 null 时
     * 复用幂等标志重挂，激活期按键行为与旧实现逐键一致。
     *
     * @param r Esc 按下时执行的动作，可为 null
     */
    public void setEscapeAction(Runnable r) {
        escapeAction = r;
        if (r != null && !escListenerAttached) {
            java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(escKeyListener, AWTEvent.KEY_EVENT_MASK);
            escListenerAttached = true;
        } else if (r == null && escListenerAttached) {
            java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(escKeyListener);
            escListenerAttached = false;
        }
    }

    /**
     * 本面板当前是否为「模态宿主」——弹层（AnimatedPopup 族）的挂载面决策依据
     * （2026-11-04 反馈修复：dialog 内颜色面板被遮挡的根因是 glass pane 整体盖在
     * layered pane 之上，挂 layered pane 的弹层全部被压）。
     * <p>判据 = 可见 <b>且其上挂有模态卡</b>（{@code getComponentCount() > 0}）——
     * 精确区分两种 glass pane 用途：AstDialog/AstDrawer/AstMessageBox 的模态卡
     * （卡上交互产生的弹层应浮在卡之上 → 升挂本面板）与 AstLoading 的纯遮罩
     * （遮罩语义就是压住一切内容 → 弹层不升、继续被遮是正确行为）。</p>
     *
     * @return true 表示模态宿主（弹层应挂载到本面板以获得正确 z 序）
     */
    public boolean isHostForModal() {
        return isVisible() && getComponentCount() > 0;
    }

    /**
     * 设置玻璃面板的激活状态。
     *
     * @param active true 表示显示遮罩（淡入），false 表示隐藏遮罩（淡出）
     */
    public void setActive(boolean active) {
        alphaAnim.stop();
        if (hideTimer != null) { hideTimer.stop(); hideTimer = null; }
        fadeDirectionOut = !active;
        if (active) {
            previousFocusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            setVisible(true);
            requestFocusInWindow();
            startAlpha = 0;
            alpha = 0;
            alphaAnim.go(0f, 1f);
        } else {
            if (escapeAction != null) setEscapeAction(null);   // 失活即清除动作并摘监听
            startAlpha = Math.max(1, alpha);
            alpha = startAlpha;
            alphaAnim.go(0f, 1f);
            hideTimer = new Timer(
                    // 批 C 修复：隐藏延迟与 alphaAnim 淡出时长同源（主题 base 档）——
                    // 硬编码 220 在主题改档后会比淡出更晚收尾（或过早藏起未完成的淡出）
                    org.swelement.core.theme.ThemeManager.getCurrent().getAnimBase(),
                    new java.awt.event.ActionListener() {
                /** 一次性隐藏回调：淡出结束后藏面板并把焦点归还激活前属主（仍可聚焦时）。 */
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    ((Timer)e.getSource()).stop();
                    setVisible(false);
                    // 焦点归还激活前属主（审核 F13）：遮罩期 gp 抢焦点，关闭后不还原
                    // 会让调用方丢焦点上下文。隐藏后归还，且仅在归还目标仍可聚焦时。
                    Component back = previousFocusOwner;
                    previousFocusOwner = null;
                    if (back != null && back.isDisplayable() && back.isFocusable()) {
                        back.requestFocusInWindow();
                    }
                }
            });
            hideTimer.setRepeats(false);
            hideTimer.start();
        }
    }

    /**
     * 绘制玻璃面板的半透明遮罩。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, Math.max(0, Math.min(alpha, 255))));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    /** 处理鼠标事件，消费事件以防止与底层组件交互。 */
    @Override protected void processMouseEvent(MouseEvent e) { e.consume(); super.processMouseEvent(e); }
    /** 处理鼠标移动事件，消费事件以防止与底层组件交互。 */
    @Override protected void processMouseMotionEvent(MouseEvent e) { e.consume(); super.processMouseMotionEvent(e); }
    /** 处理键盘事件，消费事件以防止与底层组件交互。 */
    @Override protected void processKeyEvent(KeyEvent e) { e.consume(); super.processKeyEvent(e); }

    /**
     * 将玻璃面板安装到指定的根面板容器中。
     *
     * @param rpc 根面板容器（如 JFrame、JDialog）
     * @return 安装的玻璃面板实例
     */
    public static GlassPane install(RootPaneContainer rpc) {
        GlassPane gp = new GlassPane();
        rpc.getRootPane().setGlassPane(gp);
        return gp;
    }

    /** 自检方法，验证玻璃面板的基本功能。 */
    static void selfCheck() {
        // S-11 遮罩统一：模态遮罩终态 alpha = 128（50%），不再使用浅遮罩 80
        assert MASK_ALPHA == 128 : "模态遮罩 alpha 应为 128(50%), got " + MASK_ALPHA;
        JFrame jf = new JFrame();
        GlassPane gp = install(jf);
        gp.setActive(true);
        try { Thread.sleep(60); } catch (InterruptedException e) { }
        // paint off-screen
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            gp.setSize(200, 200);
            gp.paintComponent(gg);
        } finally { gg.dispose(); }
        int topLeft = img.getRGB(10, 10);
        int a = (topLeft >>> 24) & 0xFF;
        assert a >= 40 : "active glass alpha should be positive after anim setup, was="+a;
        // Test setActive(false) fade-out: after anim timer, alpha should be small / invisible
        gp.setActive(false);
        // sleep 300ms to allow Timer(220ms) + anim(200ms) complete
        try { Thread.sleep(300); } catch (InterruptedException ignored) {}
        img = new java.awt.image.BufferedImage(200, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        gg = img.createGraphics();
        try {
            gp.setSize(200, 200);
            gp.paintComponent(gg);
        } finally { gg.dispose(); }
        // After fade-out, either panel is not visible OR alpha value is small (<=20)
        int after = img.getRGB(10,10);
        int aa = (after >>> 24) & 0xFF;
        assert !gp.isVisible() || aa <= 20 : "after setActive(false) alpha should be small or not visible, was visible="+gp.isVisible()+" alpha="+aa;
        // 回归：deactivate 后立刻 re-activate，陈旧的隐藏定时器必须被取消，
        // 面板在超过原 220ms 隐藏窗口之后仍应可见（快速开关抽屉失效的根因复现）。
        gp.setActive(true);
        gp.setActive(false);
        gp.setActive(true);
        try { Thread.sleep(320); } catch (InterruptedException ignored) {}
        assert gp.isVisible() : "re-activated glass pane must stay visible after stale hide window";

        // ---- Esc 监听器对称性（perf-idle ①，AstGantt D12 范式）：挂载/清除/重挂/失活摘除 ----
        // 旧实现 setEscapeAction(null) 只置空动作，Toolkit 键监听器常驻（每个宿主窗口泄漏一条）。
        java.awt.Toolkit tk = java.awt.Toolkit.getDefaultToolkit();
        int escBefore = tk.getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).length;
        gp.setEscapeAction(new Runnable() { public void run() { } });
        assert tk.getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).length == escBefore + 1
                : "setEscapeAction(非null) 应挂载 Toolkit 键监听（+1）";
        gp.setEscapeAction(null);
        assert tk.getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).length == escBefore
                : "setEscapeAction(null) 应摘除键监听（显式清除路径）";
        gp.setEscapeAction(new Runnable() { public void run() { } });
        assert tk.getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).length == escBefore + 1
                : "重挂路径应复用幂等标志再挂载（+1，不双挂）";
        gp.setActive(false);   // 失活自动清除（AstDialog/AstMessageBox/PrintPreview 的实际通道）
        assert tk.getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).length == escBefore
                : "setActive(false) 应经 setEscapeAction(null) 摘除键监听（修复前常驻）";
        // 等失活路径的一次性 hideTimer（220ms）落定，不留悬挂定时器
        try { Thread.sleep(280); } catch (InterruptedException ignored) {}
        jf.dispose();
        System.out.println("GlassPane self-check OK");
    }
    /** 自检入口：遮罩 alpha 档位/淡出隐藏/快速开关回归/Esc 监听器对称性等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
