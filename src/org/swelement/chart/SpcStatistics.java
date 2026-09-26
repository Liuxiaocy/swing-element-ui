package org.swelement.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * SPC 统计工具（I-MR）：均值/移动极差/σ̂/控制限（I 图 3σ 限、MR 图 D3/D4 限）/Cp/Cpk
 * 与 Nelson 1-4 判异。
 * 全静态 final + 私有构造；零 UI 依赖（ui 层消费）。σ̂ = MR̄/D2（D2=1.128，n=2 移动极差组常数）。
 * 判异口径（spec §2）：R1 |x−cl|&gt;3σ；R2 连续≥9 同侧（=cl 断链）；R3 连续≥6 单调升/降（相等断链）；
 * R4 连续≥14 交替上下（相等断链）。违规标注 = 整段 run 全部点（操作员视角直观）；
 * 多规则命中合并升序去重（boolean 标记数组结构性保证）。
 * 校验：NaN/±∞ → IAE "values must be finite"（附越界下标与值）；n&lt;2 → IAE（消息附 n）；
 * usl≤lsl → IAE（消息附值）；nelsonViolations 的 sigma 须有限且 &gt;0
 * （σ̂=0 的平线在判异入口拒绝——消费方对合法的零变异输入应先行降级，
 * 见 ui.AstControlChart.rebuild；限值入口 imrLimits 则容忍 σ̂=0 塌缩为 {CL,CL,CL}）。
 */
public final class SpcStatistics {

    /** 移动极差 σ 估计系数 d2（子组 n=2）。 */
    public static final double D2 = 1.128;
    /** 移动极差控制限系数（子组 n=2）：下限 D3（n=2 时为 0——极差非负，下限无信息）。 */
    public static final double D3 = 0.0;
    /** 移动极差控制限系数（子组 n=2）：上限 D4。 */
    public static final double D4 = 3.267;

    private SpcStatistics() {
    }

    /** 算术均值。空数组抛 IAE。 */
    public static double mean(double[] v) {
        checkFinite(v);
        if (v.length == 0) throw new IllegalArgumentException("values must not be empty");
        double s = 0;
        for (double x : v) s += x;
        return s / v.length;
    }

    /** 移动极差 MR_i=|x_i−x_{i−1}|，长度 n−1。 */
    public static double[] movingRanges(double[] v) {
        checkFinite(v);
        if (v.length < 2)
            throw new IllegalArgumentException("at least 2 finite values required: n=" + v.length);
        double[] mr = new double[v.length - 1];
        for (int i = 1; i < v.length; i++) mr[i - 1] = Math.abs(v[i] - v[i - 1]);
        return mr;
    }

    /** 平均移动极差 MR̄。 */
    public static double meanMovingRange(double[] v) {
        return mean(movingRanges(v));
    }

    /** σ̂ = MR̄/D2（D2=1.128，n=2 移动极差组常数）。 */
    public static double sigmaFromMR(double[] v) {
        return meanMovingRange(v) / D2;
    }

    /**
     * I-MR 控制限 {CL, UCL, LCL}，UCL=CL+3σ̂、LCL=CL−3σ̂。
     * 零变异（全等值，σ̂=0）不抛：三值塌缩为 {CL, CL, CL}（限值计算的合理退化；
     * 与判异入口 nelsonViolations 的 σ&gt;0 卫兵分工不同——无变异无从判异）。
     */
    public static double[] imrLimits(double[] v) {
        double cl = mean(v);
        double sigma = sigmaFromMR(v);
        return new double[]{cl, cl + 3 * sigma, cl - 3 * sigma};
    }

    /**
     * MR 图控制限 {LCL, UCL} = {D3×MR̄, D4×MR̄}（D3=0/D4=3.267，n=2 移动极差系数）。
     * 零变异（全等值，MR̄=0）不抛：两值塌缩为 {0, 0}（限值计算的合理退化，
     * 与 imrLimits 对 σ̂=0 的容忍口径一致——P3-④ 裁定）。校验复用同族：
     * 非有限值 → IAE "values must be finite"；n&lt;2 → IAE（消息附 n）。
     */
    public static double[] mrLimits(double[] v) {
        double mrBar = meanMovingRange(v);
        return new double[]{D3 * mrBar, D4 * mrBar};
    }

    /** 过程能力指数 Cp=(USL−LSL)/(6σ̂)。 */
    public static double cp(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double sigma = sigmaFromMR(v);
        return (usl - lsl) / (6 * sigma);
    }

    /** 过程能力指数 Cpk=min((USL−μ),(μ−LSL))/(3σ̂)。 */
    public static double cpk(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double mu = mean(v);
        double sigma = sigmaFromMR(v);
        return Math.min((usl - mu) / (3 * sigma), (mu - lsl) / (3 * sigma));
    }

    /**
     * Nelson 1-4 判异：违规点索引合并升序去重（整段 run 全部点标注）。
     *
     * @param v     单值序列（全有限）
     * @param cl    中心线（调用方传入，通常 = mean(v)）
     * @param sigma 估计标准差（须有限且 &gt; 0，通常 = sigmaFromMR(v)）
     * @return 升序去重后的违规点下标列表（无违规为空列表）
     */
    public static List<Integer> nelsonViolations(double[] v, double cl, double sigma) {
        checkFinite(v);
        if (!(sigma > 0) || !Double.isFinite(sigma))
            throw new IllegalArgumentException("sigma must be finite and > 0: " + sigma);
        boolean[] mark = new boolean[v.length];
        markR1(v, cl, sigma, mark);
        markR2(v, cl, mark);
        markR3(v, mark);
        markR4(v, mark);
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < mark.length; i++) if (mark[i]) out.add(i);
        return out; // 下标序即升序；boolean 标记天然去重
    }

    // ==================== 判异四规则（整段 run 全标） ====================

    /** R1：单点越出 3σ（|x−cl| &gt; 3σ）。 */
    private static void markR1(double[] v, double cl, double sigma, boolean[] mark) {
        for (int i = 0; i < v.length; i++) {
            if (Math.abs(v[i] - cl) > 3 * sigma) mark[i] = true;
        }
    }

    /**
     * R2：连续 ≥9 点同侧（=cl 断链）。run 计满即回标整段
     * （后段计满时与先标段重叠无碍——boolean 幂等）。
     */
    private static void markR2(double[] v, double cl, boolean[] mark) {
        int run = 0;
        int side = 0; // +1 上侧 / -1 下侧 / 0 在线上（断链）
        for (int i = 0; i < v.length; i++) {
            double d = v[i] - cl;
            int s = d > 0 ? 1 : (d < 0 ? -1 : 0);
            if (s == 0) {
                run = 0;
                side = 0;
                continue;
            }
            if (s == side) run++; else { side = s; run = 1; }
            if (run >= 9) for (int k = i - run + 1; k <= i; k++) mark[k] = true;
        }
    }

    /** R3：连续 ≥6 点单调升或降（相邻相等断链）。 */
    private static void markR3(double[] v, boolean[] mark) {
        int run = 1;
        int dir = 0; // +1 升 / -1 降 / 0 无走向（段首或被打断）
        for (int i = 1; i < v.length; i++) {
            double d = v[i] - v[i - 1];
            int s = d > 0 ? 1 : (d < 0 ? -1 : 0);
            if (s == 0) {
                run = 1;
                dir = 0;
                continue;
            }
            if (s == dir) run++; else { dir = s; run = 2; } // 转向：前一点+当前点起新段
            if (run >= 6) for (int k = i - run + 1; k <= i; k++) mark[k] = true;
        }
    }

    /** R4：连续 ≥14 点交替上下（相邻相等断链；同向重复另起新段）。 */
    private static void markR4(double[] v, boolean[] mark) {
        int run = 1;
        int dir = 0; // 上一相邻走向：+1 升 / -1 降 / 0 无
        for (int i = 1; i < v.length; i++) {
            double d = v[i] - v[i - 1];
            int s = d > 0 ? 1 : (d < 0 ? -1 : 0);
            if (s == 0) {
                run = 1;
                dir = 0;
                continue;
            }
            if (s == -dir) run++; else run = 2; // 反向=交替延续；同向/段首=前一点+当前点起新段
            dir = s;
            if (run >= 14) for (int k = i - run + 1; k <= i; k++) mark[k] = true;
        }
    }

    // ==================== 校验 ====================

    private static void checkFinite(double[] v) {
        for (int i = 0; i < v.length; i++) {
            if (!Double.isFinite(v[i]))
                throw new IllegalArgumentException("values must be finite: v[" + i + "]=" + v[i]);
        }
    }

    private static void checkSpec(double usl, double lsl) {
        if (usl <= lsl)
            throw new IllegalArgumentException("usl must be > lsl: usl=" + usl + ", lsl=" + lsl);
    }

    // ==================== 自检 ====================

    private static void selfCheck() {
        assert D2 == 1.128 : "d2 常量";
        assert D3 == 0.0 : "d3 常量";
        assert D4 == 3.267 : "d4 常量";

        // ---- 手算样例：{10,11,12,10,11}（spec §4）----
        double[] s = {10, 11, 12, 10, 11};
        assert Math.abs(mean(s) - 10.8) < 1e-9 : "mean=10.8, got " + mean(s);
        double[] mr = movingRanges(s);
        assert mr.length == s.length - 1 : "movingRanges 应 n-1 长";
        assert Math.abs(mr[2] - 2) < 1e-9 && Math.abs(mr[0] - 1) < 1e-9 : "MR 逐项";
        assert Math.abs(meanMovingRange(s) - 1.25) < 1e-9 : "MR̄=1.25, got " + meanMovingRange(s);
        double sigma = sigmaFromMR(s);
        assert Math.abs(sigma - 1.25 / 1.128) < 1e-12 : "σ̂=MR̄/D2";
        double[] lim = imrLimits(s);
        assert Math.abs(lim[0] - 10.8) < 1e-9 && Math.abs(lim[1] - (10.8 + 3 * sigma)) < 1e-9
                && Math.abs(lim[2] - (10.8 - 3 * sigma)) < 1e-9 : "I-MR 限 {CL,UCL,LCL}";

        // ---- MR 图限（spec §2.1）：{LCL,UCL}={D3×MR̄, D4×MR̄}；手算 MR̄=1.25 → {0, 4.08375} ----
        double[] mlim = mrLimits(s);
        assert mlim.length == 2 : "mrLimits 应二值 {LCL,UCL}";
        assert Math.abs(mlim[0] - 0.0) < 1e-9 : "MR LCL=D3×MR̄=0, got " + mlim[0];
        assert Math.abs(mlim[1] - 1.25 * 3.267) < 1e-9
                : "MR UCL=D4×MR̄=4.08375, got " + mlim[1];
        double[] mzero = mrLimits(new double[]{5, 5, 5, 5});
        assert mzero[0] == 0.0 && mzero[1] == 0.0 : "零变异（MR̄=0）mrLimits 应塌缩 {0,0}";

        double usl = 14.0, lsl = 8.0;
        // Cp=(14−8)/(6σ̂)=1.128/1.25=0.9024（精确小数）；Cpk=min(3.2,2.8)/(3σ̂)=0.84224
        assert Math.abs(cp(s, usl, lsl) - (usl - lsl) / (6 * sigma)) < 1e-9 : "Cp 公式";
        assert Math.abs(cp(s, usl, lsl) - 0.9024) < 1e-12 : "Cp 手算 0.9024, got " + cp(s, usl, lsl);
        assert Math.abs(cpk(s, usl, lsl) - Math.min(usl - 10.8, 10.8 - lsl) / (3 * sigma)) < 1e-9 : "Cpk 公式";
        assert Math.abs(cpk(s, usl, lsl) - 0.84224) < 1e-12 : "Cpk 手算 0.84224, got " + cpk(s, usl, lsl);

        // ---- Nelson R1：单点越出 3σ → {2}（cl=0、σ=1 下 {0,−0.5,4} 仅第 3 点越限）----
        List<Integer> v1 = nelsonViolations(new double[]{0, -0.5, 4}, 0, 1);
        assert v1.equals(Arrays.asList(2)) : "R1 → {2}, got " + v1;

        // ---- Nelson R2：连续 ≥9 同侧 → 整段 run（0..8）；8 点不判；=cl 断链 ----
        double[] nine = new double[9];
        Arrays.fill(nine, 0.5);
        List<Integer> v2 = nelsonViolations(nine, 0, 1);
        assert v2.size() == 9 && v2.get(0) == 0 && v2.get(8) == 8 : "R2 → 0..8, got " + v2;
        double[] eight = new double[8];
        Arrays.fill(eight, 0.5);
        assert nelsonViolations(eight, 0, 1).isEmpty() : "8 同侧 <9 不判";
        double[] broken = {0.5, 0.5, 0.5, 0.5, 0, 0.5, 0.5, 0.5, 0.5};
        assert nelsonViolations(broken, 0, 1).isEmpty() : "=cl 断链后最长段 4 <9 不判";

        // ---- Nelson R3：连续 ≥6 单调 → 整段 run；相邻相等打断后不判 ----
        // cl 取段中点 12.5 使全部点距 cl ≤2.5<3σ——确保仅 R3 判异（序列纯净）
        List<Integer> v3 = nelsonViolations(new double[]{10, 11, 12, 13, 14, 15}, 12.5, 1);
        assert v3.equals(Arrays.asList(0, 1, 2, 3, 4, 5)) : "R3 → 0..5, got " + v3;
        // 第 3 点相等打断：段碎为 2+4 → 无 6 连
        double[] flat3 = {10, 11, 11, 12, 13, 14};
        assert nelsonViolations(flat3, 12.5, 1).isEmpty() : "相等打断后不判";

        // ---- Nelson R4：连续 ≥14 交替 → 整段 run（0..13）；13 点不判 ----
        double[] alt = new double[14];
        for (int i = 0; i < alt.length; i++) alt[i] = (i % 2 == 0) ? 1 : -1;
        List<Integer> v4 = nelsonViolations(alt, 0, 1);
        assert v4.size() == 14 && v4.get(0) == 0 && v4.get(13) == 13 : "R4 → 0..13, got " + v4;
        assert nelsonViolations(Arrays.copyOf(alt, 13), 0, 1).isEmpty() : "13 交替 <14 不判";

        // ---- 合并去重：R1 点（下标 4）落在 R2 run（0..9）内 → 升序唯一恰 10 个 ----
        double[] mix = new double[10];
        Arrays.fill(mix, 0.5);
        mix[4] = 4; // 同点双规则命中
        List<Integer> vm = nelsonViolations(mix, 0, 1);
        assert vm.size() == 10 : "合并去重应恰 10 个, got " + vm.size() + ": " + vm;
        for (int i = 0; i < 10; i++) {
            assert vm.get(i) == i : "合并应升序去重 0..9, got [" + i + "]=" + vm.get(i);
        }

        // ---- IAE 全套（消息含关键词 + 越界值）----
        double[] withNan = {1, Double.NaN, 3};
        double[] withPosInf = {1, Double.POSITIVE_INFINITY};
        double[] withNegInf = {1, Double.NEGATIVE_INFINITY};
        double[] single = {5};
        double[] empty = {};
        expectIae("values must be finite", () -> mean(withNan));
        expectIae("values must be finite", () -> mean(withPosInf));
        expectIae("values must be finite", () -> movingRanges(withNegInf));
        expectIae("values must be finite", () -> nelsonViolations(withNan, 0, 1));
        expectIae("values must not be empty", () -> mean(empty));
        expectIae("at least 2", () -> movingRanges(single));
        expectIae("at least 2", () -> sigmaFromMR(single));
        expectIae("at least 2", () -> imrLimits(single));
        expectIae("values must be finite", () -> mrLimits(withNan));
        expectIae("at least 2", () -> mrLimits(single));
        expectIae("at least 2", () -> cp(single, usl, lsl));
        expectIae("at least 2", () -> cpk(single, usl, lsl));
        expectIae("usl must be > lsl", () -> cp(s, 8, 8));
        expectIae("usl must be > lsl", () -> cpk(s, 7, 8));
        expectIae("sigma must be finite and > 0", () -> nelsonViolations(s, 0, 0));
        expectIae("sigma must be finite and > 0", () -> nelsonViolations(s, 0, Double.NaN));
    }

    private static void expectIae(String msgPart, Runnable r) {
        boolean threw = false;
        try {
            r.run();
        } catch (IllegalArgumentException e) {
            threw = e.getMessage() != null && e.getMessage().contains(msgPart);
        }
        assert threw : "应抛 IAE 且消息含 \"" + msgPart + "\"";
    }

    public static void main(String[] args) {
        selfCheck();
        System.out.println("SpcStatistics self-check OK");
    }
}
