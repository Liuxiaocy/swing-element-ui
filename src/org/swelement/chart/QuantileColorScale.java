package org.swelement.chart;

import java.awt.Color;

/**
 * 分位色标（V6 spec §3.2）：断点分段线性。锚点为 {@code colors[0]}@t=0、
 * {@code colors[i+1]}@breakpoints[i]（因此 {@code colors.length == breakpoints.length + 1}）：
 * t 落 {@code [bᵢ₋₁, bᵢ]}（b₋₁=0）→ {@code lerp(colors[i], colors[i+1], (t−bᵢ₋₁)/(bᵢ−bᵢ₋₁))}；
 * t &gt; 末断点 → colors[last]；NaN → colors[0]；越界钳制。
 * 颜色由调用方按主题/数据分布传入；V1 spec §3.1 纯数学件，selfCheck headless。
 */
public final class QuantileColorScale implements ColorScale {

    private final double[] breakpoints;
    private final Color[] colors;

    /**
     * 分位色标：断点严格递增（IAE），colors.length == breakpoints.length + 1（分段线性），
     * null 断点数组/色数组/色元素 IAE，断点须有限（IAE）。
     */
    public QuantileColorScale(double[] breakpoints, Color[] colors) {
        if (breakpoints == null || colors == null) {
            throw new IllegalArgumentException("breakpoints and colors cannot be null");
        }
        if (colors.length != breakpoints.length + 1) {
            throw new IllegalArgumentException(
                    "colors.length must be breakpoints.length + 1, got colors="
                            + colors.length + " breakpoints=" + breakpoints.length);
        }
        for (double b : breakpoints) {
            if (Double.isNaN(b) || Double.isInfinite(b)) {
                throw new IllegalArgumentException("breakpoints must be finite, got " + b);
            }
        }
        for (int i = 1; i < breakpoints.length; i++) {
            if (breakpoints[i] <= breakpoints[i - 1]) {
                throw new IllegalArgumentException(
                        "breakpoints must be strictly increasing, got " + breakpoints[i - 1]
                                + " then " + breakpoints[i]);
            }
        }
        for (Color c : colors) {
            if (c == null) {
                throw new IllegalArgumentException("colors cannot contain null");
            }
        }
        this.breakpoints = breakpoints.clone();
        this.colors = colors.clone();
    }

    /**
     * <p>断点域建议 (0, 1]：b₀ ≤ 0 时 t=0 落入首段退化分支直接返回 colors[1]，
     * colors[0] 仅在 b₀ > 0 时于 t=0 精确呈现。</p>
     */
    @Override
    public Color colorFor(double normalized) {
        if (Double.isNaN(normalized)) return colors[0];
        double t = Math.max(0d, Math.min(1d, normalized));
        // 锚点：colors[0]@0、colors[i+1]@breakpoints[i]；t 落 [bᵢ₋₁, bᵢ] → lerp(colors[i], colors[i+1])
        double prevB = 0d;
        for (int i = 0; i < breakpoints.length; i++) {
            double b = breakpoints[i];
            if (t <= b) {
                double span = b - prevB;
                if (span <= 0d) return colors[i + 1]; // 退化段（断点 ≤ 0）：取段终点色
                return lerp(colors[i], colors[i + 1], (t - prevB) / span);
            }
            prevB = b;
        }
        return colors[colors.length - 1]; // t > 末断点
    }

    private static Color lerp(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        QuantileColorScale q = new QuantileColorScale(
                new double[]{0.25, 0.75},
                new Color[]{new Color(0x000000), new Color(0x808080), new Color(0xFFFFFF)});
        assert q.colorFor(0d).getRed() == 0 : "首段起点";
        assert Math.abs(q.colorFor(0.125d).getRed() - 64) <= 1 : "首段中点";
        assert Math.abs(q.colorFor(0.25d).getRed() - 128) <= 1 : "断点边界精确（段终点色）";
        // 0.25–0.75 段中点 = lerp(0x808080, 0xFFFFFF, 0.5) = 191.5 → 192。
        // 注：brief/plan 原断言期望 128，与同组断言（0.125→64、0.25→128，锚定 colors[0]@0）
        // 及分段线性定义数学上不相容，此处按锚点语义取正确值 192（报告已记录 spec 笔误）。
        assert Math.abs(q.colorFor(0.5d).getRed() - 192) <= 1 : "段内（0.25-0.75 中点）";
        assert q.colorFor(1d).getRed() == 255 : "末段终点";
        assert q.colorFor(-1d).getRed() == 0 && q.colorFor(2d).getRed() == 255 : "越界钳制";
        assert q.colorFor(Double.NaN).getRed() == 0 : "NaN 走首段 low";
        // 三通道一致性（灰阶全通道同值）
        Color c = q.colorFor(0.5d);
        assert c.getRed() == c.getGreen() && c.getGreen() == c.getBlue() : "灰阶三通道一致";
        // 单调性（灰阶阶梯）
        double prev = -1;
        for (int i = 0; i <= 20; i++) {
            double v = q.colorFor(i / 20d).getRed();
            assert v >= prev : "灰阶单调不减";
            prev = v;
        }
        // 无断点：常量色标（colors.length == 1）
        QuantileColorScale flat = new QuantileColorScale(
                new double[0], new Color[]{new Color(0x409EFF)});
        assert flat.colorFor(0d).getRed() == 0x40 && flat.colorFor(1d).getRed() == 0x40
                && flat.colorFor(Double.NaN).getRed() == 0x40 : "无断点常量色";
        // 断点逆序应抛 IAE
        boolean threw = false;
        try { new QuantileColorScale(new double[]{0.5, 0.25}, new Color[]{Color.BLACK, Color.GRAY, Color.WHITE}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "断点逆序应抛 IAE";
        // 断点相等（非严格递增）应抛 IAE
        threw = false;
        try { new QuantileColorScale(new double[]{0.5, 0.5}, new Color[]{Color.BLACK, Color.GRAY, Color.WHITE}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "断点相等应抛 IAE";
        // colors 数量不匹配应抛 IAE
        threw = false;
        try { new QuantileColorScale(new double[]{0.5}, new Color[]{Color.BLACK, Color.WHITE, Color.GRAY}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "colors 数量不匹配应抛 IAE";
        // null 数组应抛 IAE
        threw = false;
        try { new QuantileColorScale(null, new Color[]{Color.BLACK}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null breakpoints 应抛 IAE";
        threw = false;
        try { new QuantileColorScale(new double[]{0.5}, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null colors 应抛 IAE";
        // null 色元素应抛 IAE
        threw = false;
        try { new QuantileColorScale(new double[]{0.5}, new Color[]{Color.BLACK, null}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 色元素应抛 IAE";
        // 非有限断点应抛 IAE
        threw = false;
        try { new QuantileColorScale(new double[]{Double.NaN}, new Color[]{Color.BLACK, Color.WHITE}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "断点 NaN 应抛 IAE";

        System.out.println("QuantileColorScale self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
