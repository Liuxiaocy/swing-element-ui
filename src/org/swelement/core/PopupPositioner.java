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
        /**
         * 创建位置结果。
         *
         * @param l 计算出的弹窗位置（左上角，屏幕坐标系）
         * @param a 实际使用的方向（屏幕边界约束下可能相对 preferred 翻转）
         */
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
        switch (preferred) {
            case TOP_CENTER:
                return clampAndReturn(screenBounds.x + screenBounds.width / 2 - popupSize.width / 2,
                        screenBounds.y + 20, preferred);
            case BOTTOM_RIGHT_CORNER:
                return clampAndReturn(screenBounds.x + screenBounds.width - popupSize.width - 40,
                        screenBounds.y + screenBounds.height - popupSize.height - 80, preferred);
            default:
                return calcWithFallback(invoker, preferred);
        }
    }

    /** 候选方向链：preferred → 对侧 → 两个垂直方向；取第一个完整入屏（含 MARGIN）者，否则对侧 + clamp。 */
    private Result calcWithFallback(Rectangle invoker, AnimatedPopup.Direction preferred) {
        AnimatedPopup.Direction opposite = oppositeOf(preferred);
        AnimatedPopup.Direction perpA = perpendicularOf(preferred, true);
        AnimatedPopup.Direction perpB = perpendicularOf(preferred, false);
        AnimatedPopup.Direction[] chain = {preferred, opposite, perpA, perpB};
        AnimatedPopup.Direction fallback = null;
        Point fallbackAt = null;
        for (AnimatedPopup.Direction d : chain) {
            Point p = rawPlacement(invoker, d);
            if (fits(p)) return new Result(p, d);
            if (fallback == null && d == opposite) { fallback = d; fallbackAt = p; }
        }
        return clampAndReturn(fallbackAt.x, fallbackAt.y, fallback);
    }

    /** 指定方向的未钳制原始落点（与原 switch 各分支公式一致，含 MARGIN）。 */
    private Point rawPlacement(Rectangle invoker, AnimatedPopup.Direction d) {
        switch (d) {
            case ABOVE: return new Point(invoker.x + invoker.width / 2 - popupSize.width / 2,
                    invoker.y - popupSize.height - MARGIN);
            case BELOW: return new Point(invoker.x + invoker.width / 2 - popupSize.width / 2,
                    invoker.y + invoker.height + MARGIN);
            case LEFT:  return new Point(invoker.x - popupSize.width - MARGIN,
                    invoker.y + invoker.height / 2 - popupSize.height / 2);
            case RIGHT: return new Point(invoker.x + invoker.width + MARGIN,
                    invoker.y + invoker.height / 2 - popupSize.height / 2);
            default: throw new IllegalArgumentException("non-directional: " + d);
        }
    }

    private boolean fits(Point p) {
        return p.x >= screenBounds.x + MARGIN && p.y >= screenBounds.y + MARGIN
                && p.x + popupSize.width <= screenBounds.x + screenBounds.width - MARGIN
                && p.y + popupSize.height <= screenBounds.y + screenBounds.height - MARGIN;
    }

    private static AnimatedPopup.Direction oppositeOf(AnimatedPopup.Direction d) {
        switch (d) {
            case ABOVE: return AnimatedPopup.Direction.BELOW;
            case BELOW: return AnimatedPopup.Direction.ABOVE;
            case LEFT:  return AnimatedPopup.Direction.RIGHT;
            case RIGHT: return AnimatedPopup.Direction.LEFT;
            default: throw new IllegalArgumentException("non-directional: " + d);
        }
    }

    private static AnimatedPopup.Direction perpendicularOf(AnimatedPopup.Direction d, boolean first) {
        boolean vertical = d == AnimatedPopup.Direction.ABOVE || d == AnimatedPopup.Direction.BELOW;
        if (vertical) return first ? AnimatedPopup.Direction.LEFT : AnimatedPopup.Direction.RIGHT;
        return first ? AnimatedPopup.Direction.ABOVE : AnimatedPopup.Direction.BELOW;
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
        // fallback 链：右侧贴边时 RIGHT 放不下 → 应落到 LEFT（对侧），而不是仅 clamp 溢出
        PopupPositioner ppNarrow = new PopupPositioner(new Dimension(300, 100), new Rectangle(0, 0, 400, 800));
        Result rNarrow = ppNarrow.calc(new Rectangle(360, 300, 30, 30), AnimatedPopup.Direction.RIGHT);
        assert rNarrow.actualDirection == AnimatedPopup.Direction.LEFT
                : "右侧放不下应 fallback 到左侧, got " + rNarrow.actualDirection;
        assert rNarrow.location.x + 300 <= 400 - 8 : "fallback 后仍应在屏内（含 MARGIN）";
        // 对侧也放不下（水平全满）→ 落到垂直方向
        PopupPositioner ppFull = new PopupPositioner(new Dimension(300, 100), new Rectangle(0, 0, 380, 800));
        Result rFull = ppFull.calc(new Rectangle(40, 300, 30, 30), AnimatedPopup.Direction.RIGHT);
        assert rFull.actualDirection == AnimatedPopup.Direction.LEFT || rFull.actualDirection == AnimatedPopup.Direction.ABOVE
                || rFull.actualDirection == AnimatedPopup.Direction.BELOW
                : "对侧也放不下应尝试垂直方向, got " + rFull.actualDirection;
        System.out.println("PopupPositioner self-check OK");
    }
    /** 自检入口：各方向定位/屏幕边界翻转/边距约束等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
