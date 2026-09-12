package org.swelement.core;

import java.awt.*;

/**
 * 弹窗位置计算器，用于根据调用者位置和屏幕边界确定弹窗的最佳显示位置。
 * 支持多种方向（上、下、左、右、顶部居中、右下角），并能自动翻转以避免超出屏幕边界。
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * PopupPositioner pos = new PopupPositioner(popupSize, screenBounds);
 * Result result = pos.calc(invokerBounds, AnimatedPopup.Direction.BELOW);
 * popup.setLocation(result.location);
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>考虑屏幕边界，自动调整弹窗位置</li>
 *   <li>支持方向翻转，确保弹窗始终可见</li>
 *   <li>使用边距（MARGIN）避免弹窗紧贴屏幕边缘</li>
 * </ul>
 */
public final class PopupPositioner {
    /**
     * 位置计算结果，包含计算出的位置和实际使用的方向。
     */
    public static final class Result {
        public final Point location;
        public final AnimatedPopup.Direction actualDirection;
        public Result(Point l, AnimatedPopup.Direction a) { location = l; actualDirection = a; }
    }
    private final Dimension popupSize;
    private final Rectangle screenBounds;
    private static final int MARGIN = 8;

    /**
     * 创建弹窗位置计算器。
     *
     * @param popupSize    弹窗的尺寸
     * @param screenBounds 屏幕边界（通常为 GraphicsEnvironment 的最大窗口边界）
     */
    public PopupPositioner(Dimension popupSize, Rectangle screenBounds) {
        this.popupSize = popupSize;
        this.screenBounds = screenBounds;
    }

    /**
     * 计算弹窗的最佳位置。
     *
     * @param invoker   调用者组件的边界（通常是触发弹窗的按钮）
     * @param preferred 首选的弹窗方向
     * @return 计算结果，包含实际位置和方向（可能因翻转而改变）
     */
    public Result calc(Rectangle invoker, AnimatedPopup.Direction preferred) {
        int px = 0, py = 0;
        AnimatedPopup.Direction actual = preferred;
        switch (preferred) {
            case ABOVE:
                px = invoker.x + invoker.width / 2 - popupSize.width / 2;
                py = invoker.y - popupSize.height - MARGIN;
                break;
            case BELOW:
                px = invoker.x + invoker.width / 2 - popupSize.width / 2;
                py = invoker.y + invoker.height + MARGIN;
                break;
            case LEFT:
                px = invoker.x - popupSize.width - MARGIN;
                py = invoker.y + invoker.height / 2 - popupSize.height / 2;
                break;
            case RIGHT:
                px = invoker.x + invoker.width + MARGIN;
                py = invoker.y + invoker.height / 2 - popupSize.height / 2;
                break;
            case TOP_CENTER:
                px = screenBounds.x + screenBounds.width / 2 - popupSize.width / 2;
                py = screenBounds.y + 20;
                return clampAndReturn(px, py, actual);
            case BOTTOM_RIGHT_CORNER:
                px = screenBounds.x + screenBounds.width - popupSize.width - 40;
                py = screenBounds.y + screenBounds.height - popupSize.height - 80;
                return clampAndReturn(px, py, actual);
        }
        boolean flip = false;
        switch (preferred) {
            case ABOVE: if (py < screenBounds.y) flip = true; break;
            case BELOW: if (py + popupSize.height > screenBounds.y + screenBounds.height) flip = true; break;
            case LEFT:  if (px < screenBounds.x) flip = true; break;
            case RIGHT: if (px + popupSize.width > screenBounds.x + screenBounds.width) flip = true; break;
        }
        if (flip) {
            switch (preferred) {
                case ABOVE: actual = AnimatedPopup.Direction.BELOW;
                    py = invoker.y + invoker.height + MARGIN; break;
                case BELOW: actual = AnimatedPopup.Direction.ABOVE;
                    py = invoker.y - popupSize.height - MARGIN; break;
                case LEFT:  actual = AnimatedPopup.Direction.RIGHT;
                    px = invoker.x + invoker.width + MARGIN; break;
                case RIGHT: actual = AnimatedPopup.Direction.LEFT;
                    px = invoker.x - popupSize.width - MARGIN; break;
            }
        }
        return clampAndReturn(px, py, actual);
    }

    /** 将位置钳制到屏幕边界内，并返回结果。 */
    private Result clampAndReturn(int px, int py, AnimatedPopup.Direction actual) {
        px = Math.max(screenBounds.x + MARGIN, Math.min(px, screenBounds.x + screenBounds.width - popupSize.width - MARGIN));
        py = Math.max(screenBounds.y + MARGIN, Math.min(py, screenBounds.y + screenBounds.height - popupSize.height - MARGIN));
        return new Result(new Point(px, py), actual);
    }

    /** 自检方法，验证弹窗位置计算的基本逻辑。 */
    static void selfCheck() {
        Rectangle screen = new Rectangle(0, 0, 1920, 1080);
        PopupPositioner pp = new PopupPositioner(new Dimension(200, 100), screen);
        Result r = pp.calc(new Rectangle(1000, 10, 100, 30), AnimatedPopup.Direction.BELOW);
        assert r.location.y >= 10 + 30 : "below placement";
        r = pp.calc(new Rectangle(1000, 1070, 100, 30), AnimatedPopup.Direction.BELOW);
        assert r.actualDirection == AnimatedPopup.Direction.ABOVE : "overflow flip";
        assert r.location.y + 100 <= 1070 : "above placed above invoker bottom";
        r = pp.calc(new Rectangle(0,0,1,1), AnimatedPopup.Direction.TOP_CENTER);
        assert r.location.x == 1920/2 - 100 : "top center x";
        assert r.location.y == screen.y + 20 : "top center y";
        System.out.println("PopupPositioner self-check OK");
    }
    public static void main(String[] args) { selfCheck(); }
}
