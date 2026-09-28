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
        public void update(float v) {
            alpha = fadeDirectionOut ? Math.round((1f - v) * startAlpha) : Math.round(v * MASK_ALPHA);
            repaint();
        }
    };
    // S-10：遮罩淡入淡出时长走主题 base 档（原 200）
    private final Animator alphaAnim = new Animator(
            org.swelement.core.theme.ThemeManager.getCurrent().getAnimBase(),
            new org.swelement.core.Easing() {
                public float apply(float t) { return org.swelement.core.Easing.easeOut(t); }
            }, fadeListener);
    private int startAlpha = 0;
    private boolean fadeDirectionOut = false;
    private int alpha;
    /** 淡出结束后把面板藏掉的一次性定时器。重激活时必须取消，否则陈旧的
     *  隐藏动作会在 ~220ms 后关闭刚重新打开的抽屉（快速开关失效的根因）。 */
    private Timer hideTimer;
    /** Esc 动作（模态期窗口级生效）：AstDialog 等设置，null=无。 */
    private Runnable escapeAction;
    /** 激活前的焦点属主：遮罩关闭后归还（审核 F13——抢焦点的归还半边）。 */
    private Component previousFocusOwner;
    /** Esc 全局键监听：仅在设有 escapeAction 的激活期挂载，失活即摘（与弹层惰性
     *  AWT 监听同款生命周期——Toolkit 级监听是合成按键测试与真实键盘共同可达的
     *  唯一路径；InputMap 的 WHEN_IN_FOCUSED_WINDOW 注册在 gp 抢焦点结构下不可靠）。 */
    private final java.awt.event.AWTEventListener escKeyListener = new java.awt.event.AWTEventListener() {
        public void eventDispatched(AWTEvent event) {
            if (escapeAction == null || !isVisible()) return;
            if (event.getID() == java.awt.event.KeyEvent.KEY_PRESSED
                    && ((java.awt.event.KeyEvent) event).getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) {
                escapeAction.run();
            }
        }
    };
    private boolean escListenerAttached;

    public GlassPane() {
        setOpaque(false);
    }

    /**
     * 设置 Esc 动作（模态遮罩激活期窗口级生效，按一次触发一次 run）；null=清除。
     * 首次设置时挂载全局键监听，{@link #setActive(boolean)} 置 false 时清除动作。
     *
     * @param r Esc 按下时执行的动作，可为 null
     */
    public void setEscapeAction(Runnable r) {
        escapeAction = r;
        if (r != null && !escListenerAttached) {
            java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(escKeyListener, AWTEvent.KEY_EVENT_MASK);
            escListenerAttached = true;
        }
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
            hideTimer = new Timer(220, new java.awt.event.ActionListener() {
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
        jf.dispose();
        System.out.println("GlassPane self-check OK");
    }
    public static void main(String[] args) { selfCheck(); }
}
