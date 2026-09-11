package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

public class AstSlider extends AstInteractiveComponent {
    private float lastTarget = Float.NaN;
    private int min, max, value;
    private boolean dragging;

    public AstSlider(int min, int max, int value) {
        this.min = min; this.max = max; this.value = value;
        anim.register("thumb", 200, Easing::easeOut);
        anim.register("hover", 150, Easing::easeInOut);
        MouseAdapter m = new MouseAdapter() {
            public void mousePressed(MouseEvent e)  { if (!isEnabled()) return; dragging = true; setValueFrom(e.getX()); }
            public void mouseDragged(MouseEvent e)  { if (!isEnabled()) return; setValueFrom(e.getX()); }
            public void mouseReleased(MouseEvent e) { dragging = false; }
            public void mouseEntered(MouseEvent e)  { if (isEnabled()) anim.go("hover", anim.getProgress("hover"), 1f); }
            public void mouseExited(MouseEvent e)   { anim.go("hover", anim.getProgress("hover"), 0f); }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    /** 用户直接操作（按下 / 拖动）改值：圆点立即落位，不走动画。 */
    private void setValueFrom(int x) {
        int left = 6, right = getWidth() - 16;
        float t = (x - left) / (float) (right - left);
        setValue(min + Math.round(t * (max - min)));
        snapThumb();
    }

    /** 当前值对应的圆点像素 x 坐标。 */
    private int thumbTargetX() {
        int left = 6, right = getWidth() - 16;
        float t = (max == min) ? 0f : (value - min) / (float) (max - min);
        return left + Math.round(t * (right - left));
    }

    /**
     * 把 "thumb" 通道立即拉到当前值对应的位置，并同步 {@code lastTarget}。
     * <p>
     * 用于「用户主动改值」（按下 / 拖动）：值已被用户确定，圆点必须严格跟手、不再播放动画。
     * 否则松手后 {@code dragging} 变 false，paint 里会以「拖动前的旧进度」为起点再动画一次
     * —— 视觉上就是圆点先跳回旧位置、再滑到新位置。
     * <p>
     * 不能用 {@code anim.setProgress}：它会把值钳制到 [0,1]，而本通道承载的是**像素坐标**
     * （约 6..224），会被压成 1。改用 {@code go(x, x)}：{@code Animator.go} 一进来就
     * {@code listener.update(from)}，既立刻写入目标值，又能取消在飞的动画。
     */
    private void snapThumb() {
        int tx = thumbTargetX();
        lastTarget = tx;
        anim.go("thumb", tx, tx);
    }

    public int getValue() { return value; }

    public void setValue(int v) {
        int nv = Math.max(min, Math.min(max, v));
        if (nv != value) {
            value = nv;
            fire();
        }
        repaint();
    }

    /**
     * 滑块不是切换型控件：selected 状态对滑块无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    public void addChangeListener(ChangeListener l) { listenerList.add(ChangeListener.class, l); }
    public void removeChangeListener(ChangeListener l) { listenerList.remove(ChangeListener.class, l); }

    private void fire() {
        ChangeEvent e = new ChangeEvent(this);
        for (ChangeListener l : listenerList.getListeners(ChangeListener.class)) l.stateChanged(e);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int cy = getHeight() / 2;
        int trackY = cy - 3, trackH = 6;
        int left = 6, right = getWidth() - 16;
        int thumbTarget = thumbTargetX();
        float thumbProgress = anim.getProgress("thumb");
        float hover = anim.getProgress("hover");
        // thumbX 初始为 -1（未初始化），迁移后用 thumbProgress < 0.001 且 lastTarget 为 NaN 表示首次
        int cx;
        if (Float.isNaN(lastTarget)) {
            cx = thumbTarget;
            lastTarget = thumbTarget;
            anim.go("thumb", thumbTarget, thumbTarget); // 初始化到目标位置
        } else if (dragging) {
            cx = thumbTarget; // 拖动中严格跟手（通道已由 snapThumb 落位，松手后不会补播动画）
        } else if (thumbTarget != lastTarget) {
            // 程序改值 / 自动演示：从当前进度平滑过渡到目标（用户按拖已由 snapThumb 拦截）
            anim.go("thumb", anim.getProgress("thumb"), thumbTarget);
            lastTarget = thumbTarget;
            cx = Math.round(thumbProgress);
        } else {
            cx = Math.round(thumbProgress);
        }

        Color trackColor = isEnabled() ? theme().getPrimary() : new Color(0xC0C4CC);
        g2.setColor(new Color(0xE4E7ED));
        g2.fill(new RoundRectangle2D.Float(left, trackY, right - left, trackH, trackH, trackH));
        int fillW = Math.max(0, Math.min(right - left, cx - left));
        g2.setColor(trackColor);
        g2.fill(new RoundRectangle2D.Float(left, trackY, fillW, trackH, trackH, trackH));

        float r = 6f * (1f + 0.25f * hover);
        g2.setColor(Color.WHITE);
        g2.fillOval(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r));
        g2.setColor(trackColor);
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r));
        g2.dispose();
    }

    @Override
    public Dimension getPreferredSize() { return new Dimension(240, 32); }

    @Override
    protected void selfCheck() {
        // 1. 构造函数边界测试
        AstSlider s0 = this;
        assert s0.getValue() == 50 : "initial value 50, got " + s0.getValue();

        // 2. setValue 边界
        s0.setValue(0);
        assert s0.getValue() == 0 : "min value 0";
        s0.setValue(100);
        assert s0.getValue() == 100 : "max value 100";
        s0.setValue(-10);
        assert s0.getValue() == 0 : "clamp to min, got " + s0.getValue();
        s0.setValue(200);
        assert s0.getValue() == 100 : "clamp to max, got " + s0.getValue();

        // 3. ChangeListener
        final int[] fired = {0};
        final int[] lastVal = {-1};
        s0.addChangeListener(e -> { fired[0]++; lastVal[0] = s0.getValue(); });
        s0.setValue(30);
        assert fired[0] == 1 : "listener fired once, got " + fired[0];
        assert lastVal[0] == 30 : "last value 30, got " + lastVal[0];

        // 4. 相同值不触发
        s0.setValue(30);
        assert fired[0] == 1 : "same value should not fire again";

        // 5. removeChangeListener（移除不存在的不报错）
        s0.removeChangeListener(e -> {});
        assert true;

        // 6. 首选尺寸
        Dimension pd = s0.getPreferredSize();
        assert pd.width == 240 && pd.height == 32 : "preferred size 240x32, got " + pd;

        // 7. 渲染不抛异常
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(240, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { s0.paint(g); } finally { g.dispose(); }

        // 8. 禁用态渲染不抛异常
        s0.setEnabled(false);
        java.awt.image.BufferedImage img2 = new java.awt.image.BufferedImage(240, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img2.createGraphics();
        try { s0.paint(g2); } finally { g2.dispose(); }
        s0.setEnabled(true);

        // 9. 渲染 + 主题色验证（图形元素，非文字，不需要 4.5:1 对比度）
        assert theme().getPrimary() != null : "primary color not null";

        // 10. 回归（2026-09-11）：用户拖动/点击（主动改值）不得从旧值播放动画。
        //     现象：圆点先跳回"修改之前的位置"，再动画到点击/拖动位置。
        //     成因：拖动分支只落点、既不推进 "thumb" 通道也不同步 lastTarget，
        //           松手后 paint 以"拖动前的旧进度"为起点再 anim.go 一次。
        final AstSlider sd = new AstSlider(0, 100, 0);
        sd.setSize(240, 32);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(240, 32,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }   // 先绘制一次以初始化 lastTarget

        int sLeft = 6, sRight = sd.getWidth() - 16;
        int x80 = sLeft + Math.round(0.8f * (sRight - sLeft));
        long now = System.currentTimeMillis();
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_PRESSED, now, 0, x80, 16, 1, false, MouseEvent.BUTTON1));
        assert sd.getValue() >= 75 && sd.getValue() <= 85
                : "按下到 80% 位置后值应接近 80，实际=" + sd.getValue();
        int expectX = sd.thumbTargetX();
        assert Math.abs(sd.anim.getProgress("thumb") - expectX) <= 1.0f
                : "用户按下/拖动必须让圆点立即落位（thumb 通道=" + sd.anim.getProgress("thumb")
                  + "，期望=" + expectX + "）—— 否则会先跳回旧位置再播放动画";

        // 松手后不得补播动画（lastTarget 已同步 → paint 不再进入 anim.go 分支）
        sd.dispatchEvent(new MouseEvent(sd, MouseEvent.MOUSE_RELEASED, now, 0, x80, 16, 1, false, MouseEvent.BUTTON1));
        gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }
        assert Math.abs(sd.anim.getProgress("thumb") - expectX) <= 1.0f
                : "松手后圆点不得再播放动画（实际通道=" + sd.anim.getProgress("thumb")
                  + "，期望停在=" + expectX + "）";

        // 另一半契约：程序改值 / 自动演示仍应是「动画过渡」（立即读取时起点≈改动前进度，而非瞬移）
        float beforeAnim = sd.anim.getProgress("thumb");
        sd.setValue(0);
        gg = bi.createGraphics();
        try { sd.paint(gg); } finally { gg.dispose(); }
        assert Math.abs(sd.anim.getProgress("thumb") - beforeAnim) <= 1.0f
                : "程序改值应从当前进度平滑过渡（起点=" + beforeAnim
                  + "，实际=" + sd.anim.getProgress("thumb") + "）";

        assertKeyboardAccessible(this, "AstSlider");
        System.out.println("AstSlider self-check OK");
    }

    public static void main(String[] args) {
        new AstSlider(0, 100, 50).selfCheck();
    }
}
