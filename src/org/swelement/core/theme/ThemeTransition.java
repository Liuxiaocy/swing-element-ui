package org.swelement.core.theme;

import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * 主题切换交叉淡化：切换前对每个可见窗口的 JLayeredPane 截 VolatileImage 快照并覆盖顶层，
 * 切换后 160ms 淡出旧快照露出新 UI（FlatLaf FlatAnimatedLafChange 平移，spec §3.1）。
 * <p>
 * 淡化进行中再有切换请求时直接执行（新 UI 在旧快照淡出覆盖之下重绘即可，无需叠第二层快照）；
 * 无可见窗口或动画被禁用时退化为直接执行。
 * <p>
 * 被覆盖/中途清理的覆盖层没有收尾回调：switcher 抛异常走兜底 dispose 时，覆盖层从未
 * 完成淡出即被移除，不触发任何 onClose 类回调（淡出 onComplete 是唯一收尾路径）。
 * <p>
 * 不在 EDT 上调用时不截图，直接执行切换：快照要画活着的组件树、往里加覆盖层，只能在 EDT 上做。
 * 有窗口显示时 {@code ThemeManager.setCurrent} 的线程契约保证切换在 EDT 上执行。
 */
final class ThemeTransition {

    private static volatile boolean active;

    private ThemeTransition() { }

    /** 在交叉淡化掩护下执行 switcher。 */
    static void crossFade(Runnable switcher) {
        if (switcher == null) throw new IllegalArgumentException("switcher must not be null");
        if (active || !org.swelement.core.Animator.isAnimationsEnabled()
                || !javax.swing.SwingUtilities.isEventDispatchThread()) {   // 不在 EDT 上不截图
            switcher.run();
            return;
        }
        java.util.List<SnapshotOverlay> overlays = captureWindows();
        if (overlays.isEmpty()) {
            switcher.run();
            return;
        }
        active = true;
        boolean ok = false;
        try {
            switcher.run();
            ok = true;
        } finally {
            if (!ok) {
                for (SnapshotOverlay o : overlays) o.disposeOverlay();
                active = false;
            }
        }
        // 新 UI 先完成一轮重绘再开始淡出（覆盖层之下重绘）
        java.awt.Toolkit.getDefaultToolkit().sync();
        fadeOut(overlays);
    }

    /** 对每个 showing 的 RootPaneContainer 截旧 UI 快照并挂覆盖层。 */
    private static java.util.List<SnapshotOverlay> captureWindows() {
        java.util.List<SnapshotOverlay> overlays = new java.util.ArrayList<SnapshotOverlay>();
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            if (!(w instanceof javax.swing.RootPaneContainer) || !w.isShowing()) continue;
            javax.swing.JLayeredPane lp = ((javax.swing.RootPaneContainer) w).getLayeredPane();
            if (lp.getWidth() <= 0 || lp.getHeight() <= 0) continue;
            java.awt.image.VolatileImage vi = lp.createVolatileImage(lp.getWidth(), lp.getHeight());
            if (vi == null) continue;
            Graphics2D g = vi.createGraphics();
            lp.paint(g);
            g.dispose();
            SnapshotOverlay o = new SnapshotOverlay(vi);
            o.setBounds(0, 0, lp.getWidth(), lp.getHeight());
            lp.add(o, javax.swing.JLayeredPane.DRAG_LAYER + 1);
            lp.repaint(o.getBounds());
            overlays.add(o);
        }
        return overlays;
    }

    /** 160ms 淡出全部快照覆盖层，结束后移除并 flush。 */
    private static void fadeOut(final java.util.List<SnapshotOverlay> overlays) {
        org.swelement.core.Animator anim = new org.swelement.core.Animator(160, org.swelement.core.Easing::easeOut,
                new org.swelement.core.Animator.Listener() {
                    public void update(float v) {
                        float alpha = 1f - v;
                        for (SnapshotOverlay o : overlays) o.setAlpha(alpha);
                    }
                });
        anim.go(0f, 1f, new Runnable() { public void run() {
            for (SnapshotOverlay o : overlays) o.disposeOverlay();
            active = false;
        }});
    }

    /** 全窗快照覆盖层：绘制 VolatileImage 于指定透明度，位于 DRAG_LAYER 之上。 */
    private static final class SnapshotOverlay extends javax.swing.JComponent {
        private final java.awt.image.VolatileImage image;
        private float alpha = 1f;

        SnapshotOverlay(java.awt.image.VolatileImage image) {
            this.image = image;
            setOpaque(false);
        }

        void setAlpha(float a) {
            this.alpha = a;
            repaint();
        }

        /**
         * 按当前 alpha 绘制全窗快照：SrcOver 合成（透明度裁剪到 [0,1]），
         * 独立画笔 create/dispose 不污染外层；淡出动画期间每帧调用一次。
         *
         * @param g 目标画笔
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(
                    Math.max(0f, Math.min(1f, alpha))));
            g2.drawImage(image, 0, 0, null);
            g2.dispose();
        }

        void disposeOverlay() {
            java.awt.Container p = getParent();
            java.awt.Rectangle r = getBounds();
            if (p != null) {
                p.remove(this);
                p.repaint(r.x, r.y, r.width, r.height);
            }
            image.flush();
        }
    }

    /** 自检：覆盖层添加/移除、active 标志、无窗口直执。 */
    static void selfCheck() throws Exception {
        // 场景 1：无可见窗口 → switcher 同步执行
        final int[] ran = {0};
        crossFade(new Runnable() { public void run() { ran[0]++; } });
        assert ran[0] == 1 : "无可见窗口应同步执行";
        assert !active : "执行完应 inactive";

        // 场景 2：有可见窗口 → 快照覆盖层出现，淡出后移除
        final javax.swing.JFrame[] f = new javax.swing.JFrame[1];
        final javax.swing.JLayeredPane[] lp = new javax.swing.JLayeredPane[1];
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame frame = new javax.swing.JFrame("ThemeTransition self-check");
            frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            frame.getContentPane().add(new javax.swing.JPanel());
            frame.setSize(220, 120);
            frame.setVisible(true);
            f[0] = frame;
            lp[0] = frame.getLayeredPane();
        }});
        final int overlaysBefore = countOverlays(lp[0]);
        final int[] ran2Box = {0};
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            crossFade(new Runnable() { public void run() { ran2Box[0]++; } });
        }});
        assert ran2Box[0] == 1 : "switcher 必须执行";
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "切换期间应有快照覆盖层";
        assert active : "淡化进行中 active 应为 true";
        try { Thread.sleep(60); } catch (InterruptedException ignored) { }
        edtBarrier();
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "淡出中途覆盖层仍在";
        try { Thread.sleep(250); } catch (InterruptedException ignored) { }
        edtBarrier();
        assert countOverlays(lp[0]) == overlaysBefore : "淡出结束后覆盖层应移除";
        assert !active : "结束后 active 应复位";

        // 场景 3：连续两次切换不叠第二层
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            crossFade(new Runnable() { public void run() { } });
        }});
        try { Thread.sleep(40); } catch (InterruptedException ignored) { }
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            crossFade(new Runnable() { public void run() { } });
        }});
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "进行中的第二次切换不得叠加覆盖层";
        try { Thread.sleep(300); } catch (InterruptedException ignored) { }
        edtBarrier();
        assert countOverlays(lp[0]) == overlaysBefore && !active : "最终清理完毕";

        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { f[0].dispose(); } });
        System.out.println("ThemeTransition self-check OK");
    }

    /** EDT 屏障：等待此前排入 EDT 的定时器帧/重绘/回调全部执行完（真实 Swing Timer 脉冲驱动动画）。 */
    private static void edtBarrier() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
    }

    private static int countOverlays(javax.swing.JLayeredPane lp) {
        int n = 0;
        for (java.awt.Component c : lp.getComponents()) {
            if (c instanceof SnapshotOverlay) n++;
        }
        return n;
    }

    /**
     * 自检入口：三场景断言——无可见窗口同步直执、覆盖层出现且淡出后
     * 移除、进行中的二次切换不叠加覆盖层。
     *
     * @param args 命令行参数（未使用）
     * @throws Exception EDT invokeAndWait 或线程等待被中断时
     */
    public static void main(String[] args) throws Exception { selfCheck(); }
}
