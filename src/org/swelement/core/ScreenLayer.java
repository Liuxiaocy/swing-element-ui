package org.swelement.core;

import javax.swing.JComponent;
import javax.swing.JWindow;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * 屏幕级浮层宿主：用一个无边框、不可聚焦的 {@link JWindow} 承载浮层，
 * 位置与尺寸一律用**屏幕坐标**，因此不受 owner 窗口边界裁剪 —— 即使 owner 面板缩到很小，
 * 通知 / 消息依然出现在屏幕上。
 * <p>
 * 背景：{@code AstNotification} / {@code AstMessage} 原先挂在 owner 的
 * {@code JLayeredPane} 上（并把屏幕坐标换算回层面板坐标），于是被窗口边界裁掉，
 * 表现为「面板不放大就无法看到通知」。本类即为该问题的修法。
 * <p>
 * 用法：{@link #forOwner(Window)} → {@link #setContent(Component, int, int)}
 * → {@link #setScreenLocation(int, int)} → {@link #show()}；用毕 {@link #dispose()}。
 */
public final class ScreenLayer {

    private final Window owner;
    private final JWindow window;
    private final WindowAdapter ownerListener;
    private boolean disposed;

    private ScreenLayer(Window owner) {
        this.owner = owner;
        this.window = new JWindow(owner);
        window.setFocusableWindowState(false);
        window.getContentPane().setLayout(null);
        if (supportsPerPixelTransparency()) {
            // 逐像素透明：圆角 / 阴影不会被一层底色糊住
            window.setBackground(new Color(0, 0, 0, 0));
            JComponent cp = (JComponent) window.getContentPane();
            cp.setOpaque(false);
            cp.setBackground(new Color(0, 0, 0, 0));
        } else {
            // 不支持时退回不透明白底（圆角外会是白色，可接受）
            window.setBackground(Color.WHITE);
        }
        ownerListener = new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { dispose(); }
        };
        if (owner != null) {
            try { owner.addWindowListener(ownerListener); } catch (Throwable ignore) { }
        }
    }

    /**
     * 为宿主窗口创建屏幕级浮层（每窗口一个 ScreenLayer，由调用方持有）。
     *
     * @param owner 宿主窗口（浮层随其关闭自动 dispose；可为 null = 无主独立浮层）
     * @return 新建的浮层宿主实例
     */
    public static ScreenLayer forOwner(Window owner) { return new ScreenLayer(owner); }

    /** 当前设备是否支持逐像素透明（不支持时本类退回不透明白底）。
     * @return true 表示当前设备支持逐像素透明 */
    public static boolean supportsPerPixelTransparency() {
        try {
            return GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice()
                    .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 获取所有者窗口。
     * @return 所有者窗口，可能为 null */
    public Window getOwner() { return owner; }

    /** 获取底层的 JWindow 实例。
     * @return 底层的 JWindow 实例 */
    public JWindow getWindow() { return window; }

    /** 放入内容并给定尺寸（窗口与该内容等大）。
     *  <p>已显示窗口的原位换内容必须 revalidate + repaint——removeAll/add 不会自动触发
     *  重绘，AstChart tooltip 原位换内容（tooltip 跟随）曾因此一直显示旧数据像素。
     * @param c 要放入的内容组件
     * @param w 窗口宽度
     * @param h 窗口高度 */
    public void setContent(Component c, int w, int h) {
        window.getContentPane().removeAll();
        c.setBounds(0, 0, w, h);
        window.getContentPane().add(c);
        window.setSize(w, h);
        window.getContentPane().revalidate();
        window.getContentPane().repaint();
    }

    /** 屏幕坐标定位（内部**不做**任何坐标换算 —— 这正是它不被裁剪的原因）。
     * @param x 屏幕横坐标
     * @param y 屏幕纵坐标 */
    public void setScreenLocation(int x, int y) { window.setLocation(x, y); }

    /** 获取窗口在屏幕上的位置。
     * @return 窗口的屏幕坐标 */
    public Point getScreenLocation() { return window.getLocationOnScreen(); }

    /** 获取窗口的尺寸。
     * @return 窗口的尺寸 */
    public Dimension getSize() { return window.getSize(); }

    /** 显示窗口，并将其置于最前。 */
    public void show() {
        if (disposed) return;
        window.setVisible(true);
        try { window.toFront(); } catch (Throwable ignore) { }
    }

    /** 检查窗口是否正在显示。
     * @return true 表示窗口正在显示 */
    public boolean isShowing() { return !disposed && window.isShowing(); }

    /** 检查窗口是否已释放。
     * @return true 表示窗口已释放 */
    public boolean isDisposed() { return disposed; }

    /** 释放窗口并摘掉 owner 上的监听（必须调用，否则 AWT 线程会让它一直存活）。 */
    public void dispose() {
        if (disposed) return;
        disposed = true;
        try { window.setVisible(false); } catch (Throwable ignore) { }
        try { window.dispose(); } catch (Throwable ignore) { }
        if (owner != null) {
            try { owner.removeWindowListener(ownerListener); } catch (Throwable ignore) { }
        }
    }
}
