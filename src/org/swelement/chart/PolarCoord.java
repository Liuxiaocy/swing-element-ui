package org.swelement.chart;

/**
 * 极坐标数学（V2 spec §4）：N 轴等角 + 图表角→屏幕坐标。
 * <p>图表角约定：12 点钟 = 0°，顺时针为正（与 AstPieChart 起弧方向一致）。
 * 纯数学类，无 Swing 依赖，selfCheck 可 headless 运行。
 */
public final class PolarCoord {

    private final int axisCount;

    /**
     * 创建 N 轴极坐标。
     *
     * @param axisCount 轴数，&ge; 1（违者 IllegalArgumentException 附值）
     */
    public PolarCoord(int axisCount) {
        if (axisCount < 1) throw new IllegalArgumentException("axisCount must be >= 1: " + axisCount);
        this.axisCount = axisCount;
    }

    /** 轴数。 */
    public int getAxisCount() { return axisCount; }

    /** 第 i 轴（0-based）的图表角（度）：12 点钟起始顺时针均分。 */
    public double axisAngle(int axisIndex) {
        if (axisIndex < 0 || axisIndex >= axisCount) throw new IndexOutOfBoundsException("axis index: " + axisIndex);
        return axisIndex * 360.0 / axisCount;
    }

    /** 图表角→屏幕坐标（屏幕 y 向下，故 cos 取负）：x = cx + r·sin(θ)，y = cy − r·cos(θ)。 */
    public static double[] toCartesian(double cx, double cy, double r, double angleDeg) {
        double rad = Math.toRadians(angleDeg);
        return new double[]{cx + r * Math.sin(rad), cy - r * Math.cos(rad)};
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        PolarCoord p6 = new PolarCoord(6);
        assert p6.getAxisCount() == 6 : "axisCount 读写";
        assert p6.axisAngle(0) == 0d : "首轴 12 点钟 0°";
        assert Math.abs(p6.axisAngle(1) - 60d) < 1e-9 : "六轴步进 60°";
        assert Math.abs(p6.axisAngle(5) - 300d) < 1e-9 : "末轴 300°";
        for (int i = 1; i < 6; i++) assert p6.axisAngle(i - 1) < p6.axisAngle(i) : "角度单调递增";
        PolarCoord p1 = new PolarCoord(1);
        assert p1.axisAngle(0) == 0d : "单轴 0°";
        PolarCoord p12 = new PolarCoord(12);
        assert Math.abs(p12.axisAngle(11) - 330d) < 1e-9 : "十二轴末轴 330°";

        // 三角恒等：任意角下 |点 − 圆心| = r
        double[] xy = toCartesian(100, 80, 50, 37.5);
        double dist = Math.hypot(xy[0] - 100, xy[1] - 80);
        assert Math.abs(dist - 50) < 1e-9 : "半径恒等, got " + dist;
        // 已知方向：0° 正上、90° 正右、180° 正下、270° 正左
        double[] up = toCartesian(0, 0, 10, 0);
        assert Math.abs(up[0]) < 1e-9 && Math.abs(up[1] + 10) < 1e-9 : "0° 正上";
        double[] right = toCartesian(0, 0, 10, 90);
        assert Math.abs(right[0] - 10) < 1e-9 && Math.abs(right[1]) < 1e-9 : "90° 正右";
        double[] down = toCartesian(0, 0, 10, 180);
        assert Math.abs(down[0]) < 1e-9 && Math.abs(down[1] - 10) < 1e-9 : "180° 正下";
        double[] left = toCartesian(0, 0, 10, 270);
        assert Math.abs(left[0] + 10) < 1e-9 && Math.abs(left[1]) < 1e-9 : "270° 正左";

        boolean threw = false;
        try { new PolarCoord(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "axisCount<1 应抛 IllegalArgumentException";
        threw = false;
        try { p6.axisAngle(6); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "axisAngle 越界应抛异常";

        System.out.println("PolarCoord self-check OK");
    }

    /** 自检入口：轴角均分/四方向直角坐标恒等式/构造与越界校验等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
