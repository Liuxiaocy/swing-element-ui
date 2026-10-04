package org.swelement.chart;

/**
 * K 线单根不可变值对象（可视化 V4 spec）：开/高/低/收。
 * <p>校验：open/high/low/close 逐一拒绝 NaN/±∞（IllegalArgumentException，消息含
 * "must be finite"，V5 T1 统一口径）；high ≥ max(open, close) 且 low ≤ min(open, close)，违者
 * IllegalArgumentException（阴影可以为零，即 high == max(open,close)、low == min(open,close)）。
 * {@code isBull()} = close >= open，开=收的十字星（doji）按阳线处理。
 * <p>不携带颜色——组件侧按 {@link ColorMode} 经主题 token 解析涨跌色。
 */
public final class Candle {

    private final double open;
    private final double high;
    private final double low;
    private final double close;

    /**
     * 创建一根 K 线（不可变值对象）。
     *
     * @param open  开盘价
     * @param high  最高价（须 ≥ max(open, close)）
     * @param low   最低价（须 ≤ min(open, close)）
     * @param close 收盘价
     * @throws IllegalArgumentException 任一参数 NaN/±∞，或 high/low 越出实体区间（消息附值）
     */
    public Candle(double open, double high, double low, double close) {
        // V5 T1：四参逐一拒绝 NaN/±∞（必须在最前——NaN 会让下面的比较恒 false 静默漏过）
        if (Double.isNaN(open) || Double.isInfinite(open)) throw new IllegalArgumentException(
                "open must be finite: " + open);
        if (Double.isNaN(high) || Double.isInfinite(high)) throw new IllegalArgumentException(
                "high must be finite: " + high);
        if (Double.isNaN(low) || Double.isInfinite(low)) throw new IllegalArgumentException(
                "low must be finite: " + low);
        if (Double.isNaN(close) || Double.isInfinite(close)) throw new IllegalArgumentException(
                "close must be finite: " + close);
        double bodyHigh = Math.max(open, close);
        double bodyLow = Math.min(open, close);
        if (high < bodyHigh) throw new IllegalArgumentException(
                "high (" + high + ") must be >= max(open, close) (" + bodyHigh + ")");
        if (low > bodyLow) throw new IllegalArgumentException(
                "low (" + low + ") must be <= min(open, close) (" + bodyLow + ")");
        this.open = open;
        this.high = high;
        this.low = low;
        this.close = close;
    }

    /** 开盘价。 */
    public double getOpen() { return open; }

    /** 最高价（上影线顶点）。 */
    public double getHigh() { return high; }

    /** 最低价（下影线底点）。 */
    public double getLow() { return low; }

    /** 收盘价。 */
    public double getClose() { return close; }

    /** 阳线 = close >= open（开=收的十字星按阳线）。 */
    public boolean isBull() { return close >= open; }

    // ==================== 自检 ====================

    static void selfCheck() {
        // Candle：校验/不可变语义/isBull
        Candle up = new Candle(10, 15, 9, 14);
        assert up.isBull() : "close>open 应为阳线";
        assert up.getOpen() == 10d && up.getHigh() == 15d && up.getLow() == 9d
                && up.getClose() == 14d : "getter ×4";
        assert !new Candle(14, 15, 9, 10).isBull() : "close<open 阴线";
        assert new Candle(10, 15, 9, 10).isBull() : "doji（开=收）按阳线";
        boolean threw = false;
        try { new Candle(10, 8, 9, 7); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "high < max(open,close) 应抛 IAE";
        threw = false;
        try { new Candle(10, 15, 11, 14); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "low > min(open,close) 应抛 IAE";
        // 边界合法：阴影为零（high == max(open,close)，low == min(open,close)）
        new Candle(10, 14, 10, 14);
        // 阴线同样校验（实体高点为 open）
        threw = false;
        try { new Candle(14, 13, 9, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "阴线 high < open 应抛 IAE";
        threw = false;
        try { new Candle(10, 15, 11, 9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "阴线 low > close 应抛 IAE";
        // V5 T1：NaN/∞ 统一拒绝（四参逐一，消息含 must be finite）
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        String[] names = {"open", "high", "low", "close"};
        for (double bad : bads) {
            for (int p = 0; p < 4; p++) {
                threw = false;
                try {
                    if (p == 0) new Candle(bad, 15, 9, 14);
                    else if (p == 1) new Candle(10, bad, 9, 14);
                    else if (p == 2) new Candle(10, 15, bad, 14);
                    else new Candle(10, 15, 9, bad);
                } catch (IllegalArgumentException e) {
                    threw = e.getMessage().contains("must be finite");
                }
                assert threw : names[p] + " 非有限值应抛 must be finite, got " + bad;
            }
        }
        System.out.println("Candle self-check OK");
    }

    /** 自检入口：OHLC 读回/isBull 口径/阴影区间校验/NaN 拒绝等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
