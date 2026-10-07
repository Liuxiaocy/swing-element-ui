package org.swelement.chart;

/**
 * 线性比例尺（连续轴）：[domainMin, domainMax] → [0,1]。
 * <p>退化 domain（两端差 &lt; 1e-12）时 normalize 恒返 0.5，不抛异常。
 * niceTicks 步长取 1/2/5×10^n，刻度从 floor(min/step)*step 覆盖到 ceil(max/step)*step。
 */
public class LinearScale implements Scale {

    private final double min;
    private final double max;

    /**
     * 创建线性比例尺（构造时自动整理两端口径）。
     *
     * @param domainMin 域下端（与 domainMax 反序传入时自动交换）
     * @param domainMax 域上端
     */
    public LinearScale(double domainMin, double domainMax) {
        this.min = Math.min(domainMin, domainMax);
        this.max = Math.max(domainMin, domainMax);
    }

    /** 域下端（构造整理后）。 */
    public double getDomainMin() { return min; }

    /** 域上端（构造整理后）。 */
    public double getDomainMax() { return max; }

    /**
     * 值 → [0,1] 归一：(v−min)/(max−min)，越界钳制到 [0,1]；
     * 退化域（两端差 &lt; 1e-12）恒返 0.5。
     *
     * @param v 待归一值（域外值合法，钳制处理）
     * @return 归一结果，t∈[0,1]
     */
    @Override
    public double normalize(double v) {
        if (Double.isNaN(v)) return 0.5;   // NaN→中点（批二十一复审，Log/Quantile 色标同款口径）
        if (max - min < 1e-12) return 0.5;
        return Math.max(0.0, Math.min(1.0, (v - min) / (max - min)));
    }

    /** nice 刻度：步长 1/2/5×10^n；±1e-9 防 FP 边界（如 1/0.2=5.000…01 被 ceil 顶爆）。 */
    public static double[] niceTicks(double min, double max, int targetCount) {
        if (max - min < 1e-12) return new double[]{min};
        if (targetCount < 1) targetCount = 1;
        double rough = (max - min) / targetCount;
        double mag = Math.pow(10, Math.floor(Math.log10(rough)));
        double norm = rough / mag;
        double step;
        if (norm < 1.5) step = 1 * mag;
        else if (norm < 3) step = 2 * mag;
        else if (norm < 7) step = 5 * mag;
        else step = 10 * mag;
        double first = Math.floor(min / step + 1e-9) * step;
        double last = Math.ceil(max / step - 1e-9) * step;
        int count = (int) Math.round((last - first) / step) + 1;
        double[] ticks = new double[count];
        for (int i = 0; i < count; i++) ticks[i] = first + i * step;
        return ticks;
    }

    /** 刻度值格式化：小数位由步长量级决定（步长只会是 1/2/5×10^n），去尾零。 */
    public static String formatTick(double v, double step) {
        int decimals = Math.max(0, -(int) Math.floor(Math.log10(step)));
        return new java.math.BigDecimal(v).setScale(decimals, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // ① normalize：单调、端点、钳制、退化
        LinearScale s = new LinearScale(0, 100);
        assert s.normalize(0) == 0d : "domain 下端应归一为 0";
        assert s.normalize(100) == 1d : "domain 上端应归一为 1";
        assert Math.abs(s.normalize(50) - 0.5d) < 1e-9 : "中点应归一为 0.5";
        assert s.normalize(-10) == 0d && s.normalize(110) == 1d : "越界应钳制";
        assert s.normalize(10) < s.normalize(20) : "normalize 应单调递增";
        LinearScale rev = new LinearScale(95, 0); // 参数反序自动整理
        assert rev.normalize(0) == 0d && rev.normalize(95) == 1d : "构造应整理 min/max";
        LinearScale deg = new LinearScale(5, 5);
        assert deg.normalize(0) == 0.5d && deg.normalize(100) == 0.5d : "退化 domain 恒返 0.5";

        // ② niceTicks：[0,95] → 步长 20，0..100 共 6 档
        double[] t1 = niceTicks(0, 95, 5);
        assert t1.length == 6 : "[0,95] 应 6 档, got " + t1.length;
        assert t1[0] == 0d && Math.abs(t1[5] - 100d) < 1e-9 : "首档 0 末档 100";
        assert Math.abs(t1[2] - 40d) < 1e-9 : "步长 20";

        // ③ niceTicks：[0,1] → 步长 0.2，0..1 共 6 档（FP 边界不破）
        double[] t2 = niceTicks(0, 1, 5);
        assert t2.length == 6 : "[0,1] 应 6 档, got " + t2.length;
        assert Math.abs(t2[1] - 0.2d) < 1e-9 : "步长 0.2";
        assert Math.abs(t2[5] - 1.0d) < 1e-9 : "末档 1.0";

        // ④ niceTicks：[-50,50] → 步长 20，-60..60 共 7 档，含 0
        double[] t3 = niceTicks(-50, 50, 5);
        assert t3.length == 7 : "[-50,50] 应 7 档, got " + t3.length;
        assert Math.abs(t3[0] + 60d) < 1e-9 && Math.abs(t3[3]) < 1e-9 : "首档 -60、中档 0";

        // ⑤ formatTick：整数步长无小数、0.2 步长一位小数
        assert formatTick(40, 20).equals("40") : "整数刻度无小数, got " + formatTick(40, 20);
        assert formatTick(0.2, 0.2).equals("0.2") : "一位小数, got " + formatTick(0.2, 0.2);
        assert formatTick(100, 20).equals("100") : "整百无小数";

        System.out.println("LinearScale self-check OK");
    }

    /** 自检入口：normalize 单调/端点/钳制/退化、niceTicks 档位、formatTick 小数位等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
