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

    public static ScreenLayer forOwner(Window owner) { return new ScreenLayer(owner); }

    /** 当前设备是否支持逐像素透明（不支持时本类退回不透明白底）。 */
    public static boolean supportsPerPixelTransparency() {
        try {
            return GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice()
                    .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
        } catch (Throwable t) {
            return false;
        }
    }

    public Window getOwner() { return owner; }

    public JWindow getWindow() { return window; }

    /** 放入内容并给定尺寸（窗口与该内容等大）。 */
    public void setContent(Component c, int w, int h) {
        window.getContentPane().removeAll();
        c.setBounds(0, 0, w, h);
        window.getContentPane().add(c);
        window.setSize(w, h);
    }

    /** 屏幕坐标定位（内部**不做**任何坐标换算 —— 这正是它不被裁剪的原因）。 */
    public void setScreenLocation(int x, int y) { window.setLocation(x, y); }

    public Point getScreenLocation() { return window.getLocationOnScreen(); }

    public Dimension getSize() { return window.getSize(); }

    public void show() {
        if (disposed) return;
        window.setVisible(true);
        try { window.toFront(); } catch (Throwable ignore) { }
    }

    public boolean isShowing() { return !disposed && window.isShowing(); }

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
