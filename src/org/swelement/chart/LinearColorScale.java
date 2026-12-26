package org.swelement.chart;

import java.awt.Color;

/**
 * 线性色标（V3 spec §4）：low→mid→high 三段（或 low→high 两段）线性插值。
 * 颜色由调用方按主题传入（本类无主题感知）；V1 spec §3.1 纯数学件，selfCheck headless。
 */
public final class LinearColorScale implements ColorScale {

    private final Color low;
    private final Color mid;
    private final Color high;
    private final boolean threeStop;

    /**
     * 三段色标：low→mid→high（t≤0.5 走 low→mid 段、t&gt;0.5 走 mid→high 段，各段内线性）。
     *
     * @param low  低端色
     * @param mid  中点色（t=0.5 精确落此）
     * @param high 高端色
     * @throws IllegalArgumentException 任一色为 null
     */
    public LinearColorScale(Color low, Color mid, Color high) {
        if (low == null || mid == null || high == null) {
            throw new IllegalArgumentException("colors cannot be null");
        }
        this.low = low;
        this.mid = mid;
        this.high = high;
        this.threeStop = true;
    }

    /**
     * 两段色标：low→high 全程线性（中点无驻色）。
     *
     * @param low  低端色
     * @param high 高端色
     * @throws IllegalArgumentException 任一色为 null
     */
    public LinearColorScale(Color low, Color high) {
        if (low == null || high == null) {
            throw new IllegalArgumentException("colors cannot be null");
        }
        this.low = low;
        this.mid = null;
        this.high = high;
        this.threeStop = false;
    }

    /** 预设：Element 语义色系（primary → success → danger）。
     *  <p>色值取 {@link org.swelement.core.ElementTheme#typeColor(int)} 类型色 token（槽 0/1/3），
     *  不再持有字面量：element 系主题逐位不变（#409EFF → #67C23A → #F56C6C），
     *  品牌主题下随类型色单源联动。</p> */
    public static LinearColorScale blueGreenRed() {
        return new LinearColorScale(
                org.swelement.core.ElementTheme.typeColor(0),
                org.swelement.core.ElementTheme.typeColor(1),
                org.swelement.core.ElementTheme.typeColor(3));
    }

    /**
     * 归一值 t → 插值色。t 先钳制到 [0,1]（NaN 落 low）；三段色标按半程切分
     * （t≤0.5 用 2t 于 low→mid、t&gt;0.5 用 2(t−0.5) 于 mid→high），两段直接 lerp。
     *
     * @param normalized 归一值（域外值合法，钳制处理；NaN → low）
     * @return 插值色
     */
    @Override
    public Color colorFor(double normalized) {
        if (Double.isNaN(normalized)) return low;
        double t = Math.max(0d, Math.min(1d, normalized));
        if (!threeStop) return lerp(low, high, t);
        return t <= 0.5d ? lerp(low, mid, t * 2d) : lerp(mid, high, (t - 0.5d) * 2d);
    }

    /** 色标家族共享插值辅助（V8 收敛）：Linear/Log/Quantile 三类共用同一份 RGB 线性插值。 */
    static Color lerp(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        Color l = new Color(0x000000), m = new Color(0x808080), h = new Color(0xFFFFFF);
        LinearColorScale three = new LinearColorScale(l, m, h);
        assert three.colorFor(0d).equals(l) : "0 → low";
        assert three.colorFor(1d).equals(h) : "1 → high";
        Color midC = three.colorFor(0.5d);
        assert Math.abs(midC.getRed() - 128) <= 1 && Math.abs(midC.getGreen() - 128) <= 1
                && Math.abs(midC.getBlue() - 128) <= 1 : "三段 0.5 → mid 附近, got " + midC;
        // 单调性（红通道）
        double prev = -1;
        for (int i = 0; i <= 10; i++) {
            double v = three.colorFor(i / 10d).getRed();
            assert v >= prev : "红通道应单调不减";
            prev = v;
        }
        // 越界钳制 + NaN
        assert three.colorFor(-1d).equals(l) && three.colorFor(2d).equals(h) : "越界钳制";
        assert three.colorFor(Double.NaN).equals(l) : "NaN 走 low";
        // 两段
        LinearColorScale two = new LinearColorScale(l, h);
        Color half = two.colorFor(0.5d);
        assert Math.abs(half.getRed() - 128) <= 1 : "两段 0.5 中点";
        // null 参数
        boolean threw = false;
        try { new LinearColorScale(null, m, h); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 色应抛 IllegalArgumentException";
        // 预设端点（与类型色 token 同源，主题无关断言）
        LinearColorScale p = blueGreenRed();
        assert p.colorFor(0d).equals(org.swelement.core.ElementTheme.typeColor(0)) : "预设 low";
        assert p.colorFor(1d).equals(org.swelement.core.ElementTheme.typeColor(3)) : "预设 high";

        System.out.println("LinearColorScale self-check OK");
    }

    /** 自检入口：端点精确/中点驻色/单调性/越界钳制/NaN 口径等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
