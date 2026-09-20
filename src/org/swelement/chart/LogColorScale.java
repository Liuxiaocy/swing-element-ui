package org.swelement.chart;

import java.awt.Color;

/**
 * 对数感知色标（V6 spec §3.1）：low→high 两段插值，但对归一化 t 先做 log 感知重映射——
 * <pre>t' = log(1 + (base−1)·t) / log(base)</pre>
 * 再 {@code lerp(low, high, t')}。
 *
 * <p>语义说明：本类是<b>感知重映射</b>（对已归一化的 t 做 log 变换），<b>非「值域取对数」</b>——
 * 热力图消费方仍先做 {@code (v−min)/(max−min)} 归一。适用数据分布右偏（少数大值主导
 * 线性色标分辨率）的场景：base&gt;1 时 t' ≥ t，中点色偏 high 侧，低值区获得更多色阶分辨率。
 * 仅适用正值域数据（归一后 t∈[0,1] 与值域符号无关）。
 *
 * <p>数学性质：端点精确（t=0→t'=0→low、t=1→t'=1→high）、单调不减；base→1 极限时 t'=t（线性退化）。
 * <p>V1 spec §3.1 纯数学件，selfCheck headless。
 */
public final class LogColorScale implements ColorScale {

    private final Color low;
    private final Color high;
    private final double base;

    /** base 默认 10。 */
    public LogColorScale(Color low, Color high) {
        this(low, high, 10d);
    }

    /** base ≥ 2（IAE）；null 色 IAE。 */
    public LogColorScale(Color low, Color high, double base) {
        if (low == null || high == null) {
            throw new IllegalArgumentException("colors cannot be null");
        }
        if (!(base >= 2d) || Double.isInfinite(base)) {
            throw new IllegalArgumentException("base must be finite and >= 2, got " + base);
        }
        this.low = low;
        this.high = high;
        this.base = base;
    }

    @Override
    public Color colorFor(double normalized) {
        if (Double.isNaN(normalized)) return low;
        double t = Math.max(0d, Math.min(1d, normalized));
        // 感知重映射：t' = log(1 + (base−1)·t) / log(base)，t=0→0、t=1→1、单调不减
        double tp = Math.log(1d + (base - 1d) * t) / Math.log(base);
        return lerp(low, high, tp);
    }

    private static Color lerp(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        LogColorScale s = new LogColorScale(new Color(0x000000), new Color(0xFFFFFF), 10d);
        assert s.colorFor(0d).getRed() == 0 : "端点精确 low";
        assert s.colorFor(1d).getRed() == 255 : "端点精确 high";
        // 单调 + log 感知（中点偏 high：t'=log(1+9×0.5)/log(10)=log(5.5)/log(10)≈0.740）
        double half = s.colorFor(0.5d).getRed();
        assert half > 128 + 20 : "log 感知中点应偏 high 侧, got " + half;
        assert Math.abs(half - 255.0 * 0.740) <= 1.5 : "中点重映射数值精确, got " + half;
        double prev = -1;
        for (int i = 0; i <= 20; i++) {
            double v = s.colorFor(i / 20d).getRed();
            assert v >= prev : "单调";
            prev = v;
        }
        assert s.colorFor(Double.NaN).getRed() == 0 : "NaN 走 low";
        // 越界钳制
        assert s.colorFor(-1d).getRed() == 0 && s.colorFor(2d).getRed() == 255 : "越界钳制";
        // base=2：最接近线性的合法 base（中点 t'=log(1.5)/log(2)≈0.585），端点仍精确
        LogColorScale s2 = new LogColorScale(new Color(0x000000), new Color(0xFFFFFF), 2d);
        assert s2.colorFor(0d).getRed() == 0 && s2.colorFor(1d).getRed() == 255 : "base=2 端点精确";
        double half2 = s2.colorFor(0.5d).getRed();
        assert Math.abs(half2 - 255.0 * (Math.log(1.5d) / Math.log(2d))) <= 1.5
                : "base=2 中点数值精确, got " + half2;
        // 默认构造 base=10 与显式 10 一致
        LogColorScale dflt = new LogColorScale(new Color(0x000000), new Color(0xFFFFFF));
        assert dflt.colorFor(0.5d).equals(s.colorFor(0.5d)) : "默认 base=10";
        // 三通道一致性（灰阶 low→high 全通道同值）
        Color c = s.colorFor(0.25d);
        assert c.getRed() == c.getGreen() && c.getGreen() == c.getBlue() : "灰阶三通道一致";
        // null 色 IAE
        boolean threw = false;
        try { new LogColorScale(null, Color.WHITE, 10d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null low 应抛 IAE";
        threw = false;
        try { new LogColorScale(Color.BLACK, null, 10d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null high 应抛 IAE";
        // base < 2 应抛 IAE（含 NaN/∞ 非有限拒绝）
        threw = false;
        try { new LogColorScale(Color.BLACK, Color.WHITE, 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "base < 2 应抛 IAE";
        threw = false;
        try { new LogColorScale(Color.BLACK, Color.WHITE, 1.999d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "base=1.999 应抛 IAE";
        threw = false;
        try { new LogColorScale(Color.BLACK, Color.WHITE, Double.NaN); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "base=NaN 应抛 IAE";
        threw = false;
        try { new LogColorScale(Color.BLACK, Color.WHITE, Double.POSITIVE_INFINITY); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "base=+∞ 应抛 IAE";

        System.out.println("LogColorScale self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
