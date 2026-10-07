package org.swelement.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;

/**
 * SPC 统计工具（I-MR + X̄-R）：均值/移动极差/σ̂/控制限（I 图 3σ 限、MR 图 D3/D4 限）/Cp/Cpk
 * 与 Nelson 1-4 判异；X̄-R 子组变体（SPC V2+ 清单兑现）= {@link #xbarChart}（可变 n 系数表
 * A2/D3/D4，n=2..10；末组不足 n 丢弃——SPC 惯例；X̄ 图限 X̄̄±A2·R̄、R 图限 D3·R̄..D4·R̄）。
 * 全静态 final + 私有构造；零 UI 依赖（ui 层消费）。σ̂ = MR̄/D2（D2=1.128，n=2 移动极差组常数；
 * X̄-R 个体口径 σ̂ = R̄/d2(n)，见 {@link XbarRStats#sigma}）。
 * 判异口径（spec §2）：R1 |x−cl|&gt;3σ；R2 连续≥9 同侧（=cl 断链）；R3 连续≥6 单调升/降（相等断链）；
 * R4 连续≥14 交替上下（相等断链）。违规标注 = 整段 run 全部点（操作员视角直观）；
 * 多规则命中合并升序去重（boolean 标记数组结构性保证）。
 * V2 规则集可配置（spec §2.1）：SpcRule 枚举任选非空子集（nelsonViolations 四参重载；
 * 既有三参 = 全四委托，零行为变化）+ violatedRulesAt 单点归因单源
 * （「点属于启用规则违规 run 即标注该规则号」——ui.AstControlChart hover 归因复刻收编，
 * markR* 与单点成员判定共用同一 run 长度 helper，杜绝两套口径漂移）。
 * 校验：NaN/±∞ → IAE "values must be finite"（附越界下标与值）；n&lt;2 → IAE（消息附 n）；
 * usl≤lsl → IAE（消息附值）；nelsonViolations/violatedRulesAt 的 sigma 须有限且 &gt;0
 * （σ̂=0 的平线在判异入口拒绝——消费方对合法的零变异输入应先行降级，
 * 见 ui.AstControlChart.rebuild；限值入口 imrLimits/xbarChart 则容忍 σ̂=0 塌缩）；
 * 规则集 null/空/含 null → IAE（消息附值）；xbarChart 的 n 不在 2..10 / 样本 &lt;n →
 * IAE（消息附值）。
 */
public final class SpcStatistics {

    /**
     * Nelson 判异规则（SPC V2 可配置子集，spec §2.1）：R1-R4 任选非空组合。
     * 口径与 {@link #nelsonViolations(double[], double, double)} 注释一致。
     */
    public enum SpcRule {
        /** R1：单点越出 3σ（|x−cl| &gt; 3σ）。 */
        R1,
        /** R2：连续 ≥9 点同侧（=cl 断链）。 */
        R2,
        /** R3：连续 ≥6 点单调升/降（相邻相等断链）。 */
        R3,
        /** R4：连续 ≥14 点交替上下（相邻相等断链）。 */
        R4
    }

    /** 移动极差 σ 估计系数 d2（子组 n=2）。 */
    public static final double D2 = 1.128;
    /** 移动极差控制限系数（子组 n=2）：下限 D3（n=2 时为 0——极差非负，下限无信息）。 */
    public static final double D3 = 0.0;
    /** 移动极差控制限系数（子组 n=2）：上限 D4。 */
    public static final double D4 = 3.267;

    /**
     * X̄-R 可变 n 系数表（n=2..10，下标 n−2，SPC V2+ 清单兑现——标准控制图常数）：
     * d2（极差法 σ̂ 衰减）、A2（X̄ 图限宽系数，= 3/(d2·√n) 取整）、D3/D4（R 图下/上限系数，
     * n&lt;7 时 D3=0——极差非负，下限无信息）。n=2 行与上方 D2/D3/D4 常量同源同值
     * （自检经 xbarChart 公开面抽样互证）。私有：消费方经 {@link #xbarChart} 取限值，
     * 不直接暴露系数（避免表口径外泄成第二套真相）。
     */
    private static final double[] D2_TABLE = {
            1.128, 1.693, 2.059, 2.326, 2.534, 2.704, 2.847, 2.970, 3.078};
    private static final double[] A2_TABLE = {
            1.880, 1.023, 0.729, 0.577, 0.483, 0.419, 0.373, 0.337, 0.308};
    private static final double[] D3_TABLE = {
            0d, 0d, 0d, 0d, 0d, 0.076, 0.136, 0.184, 0.223};
    private static final double[] D4_TABLE = {
            3.267, 2.574, 2.282, 2.114, 2.004, 1.924, 1.864, 1.808, 1.752};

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

    /**
     * X̄-R 子组统计（SPC V2+ 清单兑现）：按子组大小 n（2..10）把单值样本序列切成
     * k=⌊N/n⌋ 个满组（末组不足 n 丢弃——SPC 惯例，系数按固定 n 口径），产出
     * X̄-R 双图统计（见 {@link XbarRStats}）。限值系数取可变 n 系数表
     * （A2/D3/D4，n=2..10 标准值）。零变异（R̄=0）不抛：双图限值塌缩、
     * σ̂ 两口径为 0（消费方判异先行降级——imrLimits/mrLimits 同款容忍口径）。
     * 校验：非有限值 → IAE "values must be finite"；n 不在 2..10 → IAE（消息附 n）；
     * 样本不足以成一个满组（N&lt;n）→ IAE（消息附 n 与 N，构造期防御）。
     *
     * @param samples 单值样本（全有限；按序每 n 个为一组）
     * @param n       子组大小（2..10）
     * @return X̄-R 统计（means/ranges 长度 k=⌊N/n⌋）
     */
    public static XbarRStats xbarChart(double[] samples, int n) {
        checkFinite(samples);
        if (n < 2 || n > 10)
            throw new IllegalArgumentException("subgroup size must be in 2..10: n=" + n);
        int k = samples.length / n; // 满组数（末组不足 n 丢弃——SPC 惯例）
        if (k < 1)
            throw new IllegalArgumentException(
                "at least " + n + " samples required for subgroup size " + n
                + ": got " + samples.length);
        double[] means = new double[k];
        double[] ranges = new double[k];
        for (int g = 0; g < k; g++) {
            double mn = samples[g * n], mx = mn, sum = 0d;
            for (int j = 0; j < n; j++) {
                double v = samples[g * n + j];
                mn = Math.min(mn, v);
                mx = Math.max(mx, v);
                sum += v;
            }
            means[g] = sum / n;
            ranges[g] = mx - mn;
        }
        double xbarBar = mean(means); // X̄̄
        double rBar = mean(ranges);   // R̄
        double a2 = A2_TABLE[n - 2], d3 = D3_TABLE[n - 2], d4 = D4_TABLE[n - 2];
        return new XbarRStats(means, ranges,
                xbarBar, xbarBar + a2 * rBar, xbarBar - a2 * rBar,
                rBar, d4 * rBar, d3 * rBar,
                rBar / D2_TABLE[n - 2], // σ̂ = R̄/d2(n)（个体口径，能力指数用）
                a2 * rBar / 3d);        // σ_x̄ = A2·R̄/3（3σ 阈值 = X̄ 绘制限同口径）
    }

    /**
     * X̄-R 统计结果（{@link #xbarChart}）：按子组的均值/极差序列 + 双图控制限 +
     * σ̂ 两口径。不可变（字段 final；数组引用内部不再改写）。
     */
    public static final class XbarRStats {
        /** 子组均值序列 X̄_i（k=⌊N/n⌋ 组，末组不足 n 丢弃）。 */
        public final double[] means;
        /** 子组极差序列 R_i（与 {@link #means} 平行）。 */
        public final double[] ranges;
        /** X̄ 图中心线 X̄̄（= 均值序列的均值）。 */
        public final double xbarCL;
        /** X̄ 图上限 = X̄̄+A2(n)·R̄。 */
        public final double xbarUCL;
        /** X̄ 图下限 = X̄̄−A2(n)·R̄。 */
        public final double xbarLCL;
        /** R 图中心线 R̄。 */
        public final double rCL;
        /** R 图上限 = D4(n)·R̄。 */
        public final double rUCL;
        /** R 图下限 = D3(n)·R̄（n&lt;7 时 D3=0 —— 下限无信息恒 0，消费方不判 &lt;LCL）。 */
        public final double rLCL;
        /** σ̂（个体口径 = R̄/d2(n)；能力指数用；R̄=0 时 0）。 */
        public final double sigma;
        /** 子组均值口径 σ_x̄ = A2(n)·R̄/3（= 3σ̂/√n 取整表值；Nelson 3σ 阈值与 X̄ 绘制限同口径）。 */
        public final double sigmaMeans;

        private XbarRStats(double[] means, double[] ranges,
                double xbarCL, double xbarUCL, double xbarLCL,
                double rCL, double rUCL, double rLCL, double sigma, double sigmaMeans) {
            this.means = means;
            this.ranges = ranges;
            this.xbarCL = xbarCL;
            this.xbarUCL = xbarUCL;
            this.xbarLCL = xbarLCL;
            this.rCL = rCL;
            this.rUCL = rUCL;
            this.rLCL = rLCL;
            this.sigma = sigma;
            this.sigmaMeans = sigmaMeans;
        }
    }

    /** 过程能力指数 Cp=(USL−LSL)/(6σ̂)。 */
    public static double cp(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double sigma = sigmaFromMR(v);
        if (!(sigma > 0)) {   // 批二十一复审：全等值样本除零出 ±∞——与判异 sigma>0 卫兵口径对齐
            throw new IllegalArgumentException("cp undefined: zero variation (all samples equal)");
        }
        return (usl - lsl) / (6 * sigma);
    }

    /** 过程能力指数 Cpk=min((USL−μ),(μ−LSL))/(3σ̂)。 */
    public static double cpk(double[] v, double usl, double lsl) {
        checkSpec(usl, lsl);
        double mu = mean(v);
        double sigma = sigmaFromMR(v);
        if (!(sigma > 0)) {   // 批二十一复审：同 cp 卫兵
            throw new IllegalArgumentException("cpk undefined: zero variation (all samples equal)");
        }
        return Math.min((usl - mu) / (3 * sigma), (mu - lsl) / (3 * sigma));
    }

    /**
     * Nelson 1-4 判异（默认全四规则）：违规点索引合并升序去重（整段 run 全部点标注）。
     * 既有三参 API 零行为变化——委托四参重载 + 全四规则集（spec §2.1）。
     *
     * @param v     单值序列（全有限）
     * @param cl    中心线（调用方传入，通常 = mean(v)）
     * @param sigma 估计标准差（须有限且 &gt; 0，通常 = sigmaFromMR(v)）
     * @return 升序去重后的违规点下标列表（无违规为空列表）
     */
    public static List<Integer> nelsonViolations(double[] v, double cl, double sigma) {
        return nelsonViolations(v, cl, sigma, EnumSet.allOf(SpcRule.class));
    }

    /**
     * Nelson 判异（规则子集版，SPC V2 spec §2.1）：仅按 rules 启用的规则判异，
     * 违规点索引合并升序去重。标注口径与三参版一致（整段 run 全部点），且标注 =
     * 单点成员判定（{@link #violatedRulesAt}）逐点应用的结果——两入口同一 helper，同源无漂移。
     *
     * @param rules 启用规则集合（null/空/含 null → IAE 消息附值；重复元素无害）
     * @return 升序去重后的违规点下标列表（无违规为空列表）
     */
    public static List<Integer> nelsonViolations(double[] v, double cl, double sigma, Collection<SpcRule> rules) {
        checkFinite(v);
        if (!(sigma > 0) || !Double.isFinite(sigma))
            throw new IllegalArgumentException("sigma must be finite and > 0: " + sigma);
        EnumSet<SpcRule> enabled = normalizeRules(rules);
        boolean[] mark = new boolean[v.length];
        if (enabled.contains(SpcRule.R1)) markR1(v, cl, sigma, mark);
        if (enabled.contains(SpcRule.R2)) markR2(v, cl, mark);
        if (enabled.contains(SpcRule.R3)) markR3(v, mark);
        if (enabled.contains(SpcRule.R4)) markR4(v, mark);
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < mark.length; i++) if (mark[i]) out.add(i);
        return out; // 下标序即升序；boolean 标记天然去重
    }

    /**
     * 单点判异归因（SPC V2 单源，spec §2.1）：点属于某启用规则的违规 run 即返回该规则
     * （「整段 run 全标」口径的单点成员判定——与 {@link #nelsonViolations(double[], double, double, Collection)}
     * 同一 run 语义 helper）。R1 单点阈值判定；R2/R3/R4 沿链扩展的单点成员判定
     * （{@link #sameSideRun}/{@link #monotonicRun}/{@link #alternateRun}）。
     *
     * @param idx   归因点下标（越界 → IAE，消息附 idx 与 n）
     * @param rules 启用规则集合（null/空/含 null → IAE 消息附值）
     * @return 升序命中的规则列表（R1&lt;R2&lt;R3&lt;R4；非违规点为空列表）
     */
    public static List<SpcRule> violatedRulesAt(double[] v, int idx, double cl, double sigma,
            Collection<SpcRule> rules) {
        checkFinite(v);
        if (!(sigma > 0) || !Double.isFinite(sigma))
            throw new IllegalArgumentException("sigma must be finite and > 0: " + sigma);
        EnumSet<SpcRule> enabled = normalizeRules(rules);
        if (idx < 0 || idx >= v.length)
            throw new IllegalArgumentException("idx out of range: idx=" + idx + ", n=" + v.length);
        List<SpcRule> out = new ArrayList<SpcRule>(); // 按 R1..R4 判定，天然升序
        if (enabled.contains(SpcRule.R1) && Math.abs(v[idx] - cl) > 3 * sigma) out.add(SpcRule.R1);
        if (enabled.contains(SpcRule.R2) && sameSideRun(v, cl, idx) >= 9) out.add(SpcRule.R2);
        if (enabled.contains(SpcRule.R3) && Math.max(monotonicRun(v, idx, 1), monotonicRun(v, idx, -1)) >= 6)
            out.add(SpcRule.R3);
        if (enabled.contains(SpcRule.R4) && alternateRun(v, idx) >= 14) out.add(SpcRule.R4);
        return out;
    }

    /** 规则集校验 + 归一（EnumSet 去重）：null 集合/空集/含 null 元素 → IAE（消息附值）。 */
    private static EnumSet<SpcRule> normalizeRules(Collection<SpcRule> rules) {
        if (rules == null) throw new IllegalArgumentException("rules must not be null");
        if (rules.isEmpty()) throw new IllegalArgumentException("rules must not be empty");
        EnumSet<SpcRule> out = EnumSet.noneOf(SpcRule.class);
        for (SpcRule r : rules) {
            if (r == null) throw new IllegalArgumentException("rules must not contain null");
            out.add(r);
        }
        return out;
    }

    // ==================== 判异四规则（整段 run 全标；标注 = 单点成员判定同源） ====================

    /** R1：单点越出 3σ（|x−cl| &gt; 3σ）。 */
    private static void markR1(double[] v, double cl, double sigma, boolean[] mark) {
        for (int i = 0; i < v.length; i++) {
            if (Math.abs(v[i] - cl) > 3 * sigma) mark[i] = true;
        }
    }

    /**
     * R2：连续 ≥9 点同侧（=cl 断链）→ 整段 run 全部点标注。实现 = Ruling-1 单源口径：
     * 「点属于 run 即标注」的单点成员判定（{@link #sameSideRun} ≥ 9）逐点应用，
     * 与 violatedRulesAt 的 R2 归因共用同一 run 长度 helper——结构上杜绝两套循环口径漂移。
     * 代价 O(n·L)（L = 所在 run 长）：典型 SPC 序列 run 短；病态长 run 的二次开销
     * 以正确性同源优先（取代旧版 O(n) 前向扫描——扫描与成员判定语义已验证等价）。
     */
    private static void markR2(double[] v, double cl, boolean[] mark) {
        for (int i = 0; i < v.length; i++) {
            if (sameSideRun(v, cl, i) >= 9) mark[i] = true;
        }
    }

    /**
     * R3：连续 ≥6 点单调升或降（相邻相等断链）→ 整段 run 全部点标注。同 markR2 的
     * 单源口径：单调 run 成员判定（{@link #monotonicRun} ≥ 6，升/降取大）逐点应用。
     * 转向点同属前后两段（旧扫描「前一点+当前点起新段」口径），成员判定天然覆盖。
     */
    private static void markR3(double[] v, boolean[] mark) {
        for (int i = 0; i < v.length; i++) {
            if (Math.max(monotonicRun(v, i, 1), monotonicRun(v, i, -1)) >= 6) mark[i] = true;
        }
    }

    /**
     * R4：连续 ≥14 点交替上下（相邻相等断链、同向重复另起新段）→ 整段 run 全部点标注。
     * 同 markR2 的单源口径：交替 run 成员判定（{@link #alternateRun} ≥ 14）逐点应用。
     * 段界与旧版前向扫描一致：断链/重复处「前一点+当前点」起新段（段间共享一点）。
     */
    private static void markR4(double[] v, boolean[] mark) {
        for (int i = 0; i < v.length; i++) {
            if (alternateRun(v, i) >= 14) mark[i] = true;
        }
    }

    // ==================== 单点成员判定（自 ui.AstControlChart 上收单源——Ruling-1） ====================

    /** idx 所在同侧 run 的点数（=cl 不属于同侧 run——返回 1，恒不判 R2）。 */
    private static int sameSideRun(double[] v, double cl, int idx) {
        double d = v[idx] - cl;
        if (d == 0) return 1;
        int j = idx;
        while (j > 0 && (v[j - 1] - cl) * d > 0) j--;
        int k = idx;
        while (k < v.length - 1 && (v[k + 1] - cl) * d > 0) k++;
        return k - j + 1;
    }

    /** idx 所在 dir（+1 升 / −1 降）单调 run 的点数（相邻相等断链）。 */
    private static int monotonicRun(double[] v, int idx, int dir) {
        int j = idx;
        while (j > 0 && sign(v[j] - v[j - 1]) == dir) j--;
        int k = idx;
        while (k < v.length - 1 && sign(v[k + 1] - v[k]) == dir) k++;
        return k - j + 1;
    }

    /**
     * idx 所属最长交替 run 的点数（相等断链、同向重复另起新段）。含/不含紧邻左对
     * (idx−1,idx) 两相位取大：点位于同向重复断段边界时，含左对相位会锁错走向、
     * 漏掉从本点起新段的右向交替 run——「属于某 ≥14 交替 run 即标注」要求两相位都试
     * （与旧版前向扫描的段界严格一致：扫描在重复处「前一点+当前点」起新段，共享点两段皆属）。
     */
    private static int alternateRun(double[] v, int idx) {
        // 相位一：含紧邻左对——左向延伸锁相位后，右向首对须与紧邻 idx 左侧那对相反
        int j = idx;
        int last = 0; // 左向已接受最后一对的走向
        while (j > 0) {
            int d = sign(v[j] - v[j - 1]);
            if (d == 0 || (last != 0 && d == last)) break;
            last = d;
            j--;
        }
        int withLeft = 0;
        if (j < idx) {
            // 右向首对须与紧邻 idx 左侧那对相反——左向 last 折算 (idx-1-j) 次翻转
            int prevDir = last;
            for (int m = j; m < idx - 1; m++) prevDir = -prevDir;
            withLeft = extendAlternate(v, idx, prevDir) - j + 1;
        }
        // 相位二：不含左对（本点为 run 左端起新段）——右向首对非零即入段
        int fromSelf = extendAlternate(v, idx, 0) - idx + 1;
        return Math.max(withLeft, fromSelf);
    }

    /** 从 idx 右向延伸交替 run：首对 prevDir==0 时非零即入段，此后逐对须与上一对相反（相等断链）。 */
    private static int extendAlternate(double[] v, int idx, int prevDir) {
        int k = idx;
        while (k < v.length - 1) {
            int d = sign(v[k + 1] - v[k]);
            if (d == 0 || (prevDir != 0 && d == prevDir)) break;
            prevDir = d;
            k++;
        }
        return k;
    }

    private static int sign(double d) {
        return d > 0 ? 1 : (d < 0 ? -1 : 0);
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

        // ---- X̄-R 子组（SPC V2+ 清单兑现）：5 组×4 手算 + 末组不足丢弃 + 系数抽样（n=2/7/10）+ 零变异 + IAE ----
        double[] sub = {10, 12, 11, 13, 11, 10, 12, 9, 12, 11, 10, 11, 10, 11, 11, 12, 11, 12, 10, 11};
        XbarRStats xs = xbarChart(sub, 4);
        assert xs.means.length == 5 && xs.ranges.length == 5 : "5 组×4 应恰 5 组";
        double[] expMeans = {11.5, 10.5, 11, 11, 11};
        double[] expRanges = {3, 3, 2, 2, 2};
        for (int i = 0; i < 5; i++) {
            assert Math.abs(xs.means[i] - expMeans[i]) < 1e-12 : "子组均值[" + i + "], got " + xs.means[i];
            assert Math.abs(xs.ranges[i] - expRanges[i]) < 1e-12 : "子组极差[" + i + "], got " + xs.ranges[i];
        }
        assert Math.abs(xs.xbarCL - 11.0) < 1e-12 : "X̄̄=11, got " + xs.xbarCL;
        assert Math.abs(xs.xbarUCL - (11 + 0.729 * 2.4)) < 1e-9 : "X̄ UCL=X̄̄+A2·R̄=12.7496, got " + xs.xbarUCL;
        assert Math.abs(xs.xbarLCL - (11 - 0.729 * 2.4)) < 1e-9 : "X̄ LCL=9.2504, got " + xs.xbarLCL;
        assert Math.abs(xs.rCL - 2.4) < 1e-12 : "R̄=2.4, got " + xs.rCL;
        assert Math.abs(xs.rUCL - 2.282 * 2.4) < 1e-9 : "R UCL=D4·R̄=5.4768（n=4 表值 D4=2.282）, got " + xs.rUCL;
        assert xs.rLCL == 0.0 : "n=4（D3=0）R LCL 应无效恒 0, got " + xs.rLCL;
        assert Math.abs(xs.sigma - 2.4 / 2.059) < 1e-12 : "σ̂=R̄/d2(4), got " + xs.sigma;
        assert Math.abs(xs.sigmaMeans - 0.729 * 2.4 / 3d) < 1e-12 : "σ_x̄=A2·R̄/3, got " + xs.sigmaMeans;
        // 末组不足 n 丢弃（SPC 惯例）：+3 个离群样本不改变统计（20+3 → 仍 5 组）
        double[] subTail = {10, 12, 11, 13, 11, 10, 12, 9, 12, 11, 10, 11, 10, 11, 11, 12, 11, 12, 10, 11, 99, 99, 99};
        XbarRStats xt = xbarChart(subTail, 4);
        assert xt.means.length == 5 : "末组不足 4 应丢弃（仍 5 组）, got " + xt.means.length;
        assert Math.abs(xt.xbarCL - 11.0) < 1e-12 && Math.abs(xt.rCL - 2.4) < 1e-12
                && Math.abs(xt.xbarUCL - xs.xbarUCL) < 1e-12 && Math.abs(xt.rUCL - xs.rUCL) < 1e-12
                : "末组丢弃后双图限值应不变";
        // 系数表抽样（全 n=2..10 抽 3）：n=2 —— A2=1.880/D3=0/D4=3.267（与 n=2 常量同源）
        XbarRStats x2 = xbarChart(new double[]{0, 10}, 2);
        assert x2.means.length == 1 && Math.abs(x2.means[0] - 5) < 1e-12 && Math.abs(x2.ranges[0] - 10) < 1e-12;
        assert Math.abs(x2.xbarUCL - (5 + 1.880 * 10)) < 1e-12 : "n=2 A2=1.880, got " + x2.xbarUCL;
        assert Math.abs(x2.xbarLCL - (5 - 1.880 * 10)) < 1e-12 : "n=2 X̄ LCL";
        assert Math.abs(x2.rUCL - D4 * 10) < 1e-12 : "n=2 D4 表值=常量 3.267, got " + x2.rUCL;
        assert x2.rLCL == 0.0 : "n=2 D3 表值=常量 0";
        assert Math.abs(x2.sigma - 10 / D2) < 1e-12 : "n=2 d2 表值=常量 1.128, got " + x2.sigma;
        // 系数抽样：n=7 —— A2=0.419/D3=0.076/D4=1.924（D3>0 下限开始有效）
        XbarRStats x7 = xbarChart(new double[]{0, 0, 0, 0, 0, 0, 14}, 7);
        assert x7.means.length == 1 && Math.abs(x7.means[0] - 2) < 1e-12 && Math.abs(x7.ranges[0] - 14) < 1e-12;
        assert Math.abs(x7.xbarUCL - (2 + 0.419 * 14)) < 1e-12 : "n=7 A2=0.419, got " + x7.xbarUCL;
        assert Math.abs(x7.xbarLCL - (2 - 0.419 * 14)) < 1e-12 : "n=7 X̄ LCL";
        assert Math.abs(x7.rUCL - 1.924 * 14) < 1e-12 : "n=7 D4=1.924, got " + x7.rUCL;
        assert Math.abs(x7.rLCL - 0.076 * 14) < 1e-12 : "n=7 D3=0.076（下限有效）, got " + x7.rLCL;
        // 系数抽样：n=10 —— A2=0.308/D3=0.256/D4=1.752
        XbarRStats x10 = xbarChart(new double[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 10}, 10);
        assert x10.means.length == 1 && Math.abs(x10.means[0] - 1) < 1e-12 && Math.abs(x10.ranges[0] - 10) < 1e-12;
        assert Math.abs(x10.xbarUCL - (1 + 0.308 * 10)) < 1e-12 : "n=10 A2=0.308, got " + x10.xbarUCL;
        assert Math.abs(x10.xbarLCL - (1 - 0.308 * 10)) < 1e-12 : "n=10 X̄ LCL";
        assert Math.abs(x10.rUCL - 1.752 * 10) < 1e-12 : "n=10 D4=1.752, got " + x10.rUCL;
        assert Math.abs(x10.rLCL - 0.223 * 10) < 1e-12 : "n=10 D3=0.223, got " + x10.rLCL;
        // 零变异（每组全等值 → R̄=0）：限值塌缩不抛（imrLimits/mrLimits 同款退化口径）
        XbarRStats xz = xbarChart(new double[]{5, 5, 5, 5, 5, 5, 5, 5}, 4);
        assert xz.means.length == 2 && xz.xbarCL == 5 && xz.xbarUCL == 5 && xz.xbarLCL == 5
                : "零变异 X̄ 限应塌缩 {5,5,5}, got " + xz.xbarUCL + "/" + xz.xbarLCL;
        assert xz.rCL == 0 && xz.rUCL == 0 && xz.rLCL == 0 : "零变异 R 限应塌缩 {0,0,0}";
        assert xz.sigma == 0 && xz.sigmaMeans == 0 : "零变异 σ̂ 两口径均 0（消费方降级依据）";
        // IAE 全套：n 越界（0/1/11）+ 样本不足成组（<n）+ 非有限
        expectIae("subgroup size must be in 2..10", () -> xbarChart(sub, 0));
        expectIae("subgroup size must be in 2..10", () -> xbarChart(sub, 1));
        expectIae("subgroup size must be in 2..10", () -> xbarChart(sub, 11));
        expectIae("at least 4 samples required", () -> xbarChart(new double[]{1, 2, 3}, 4));
        expectIae("values must be finite", () -> xbarChart(new double[]{1, Double.NaN, 3, 4}, 2));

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

        // ---- 规则集子集（SPC V2 spec §2.1）：仅 R1 → R2 内部点不标；仅 R4 → 只标交替违规 ----
        // 构造：idx0 = 10（R1 尖峰）；idx1-2 值 2 相邻相等（3σ 内、R3/R4 断链，与尖峰、后段交替
        // run 隔断）；idx3..16 交替恰 14 点（成 R4 run）。cl=0、σ=1：R1={0}、R4={3..16}、R2/R3 无。
        double[] r4mix = new double[17];
        r4mix[0] = 10;
        r4mix[1] = 2;
        r4mix[2] = 2;
        for (int i = 3; i < r4mix.length; i++) r4mix[i] = (i % 2 == 1) ? 1 : -1;
        List<Integer> r1only = nelsonViolations(r4mix, 0, 1, EnumSet.of(SpcRule.R1));
        assert r1only.equals(Arrays.asList(0)) : "仅 R1 → 只标越限点 {0}, got " + r1only;
        List<Integer> r4exp = new ArrayList<Integer>();
        for (int i = 3; i < r4mix.length; i++) r4exp.add(i);
        List<Integer> r4only = nelsonViolations(r4mix, 0, 1, EnumSet.of(SpcRule.R4));
        assert r4only.equals(r4exp) : "仅 R4 → 只标交替 run 3..16, got " + r4only;
        List<Integer> allExp = new ArrayList<Integer>(r4exp);
        allExp.add(0, 0);
        assert nelsonViolations(r4mix, 0, 1).equals(allExp)
                : "全四 = {0}∪{3..16}, got " + nelsonViolations(r4mix, 0, 1);

        // ---- 子集直证（审查 M1）：仅 R2 / 仅 R3 的判异清单——与仅 R1/仅 R4 对称的直接探针 ----
        // mix 全体 10 点同侧（含 R1 尖峰点 4）→ 仅 R2 整段 run 0..9 全标；单调序列 → 仅 R3
        // 整段 run 0..5；相邻相等打断 → 仅 R3 不判。
        List<Integer> r2only = nelsonViolations(mix, 0, 1, EnumSet.of(SpcRule.R2));
        List<Integer> r2exp = new ArrayList<Integer>();
        for (int i = 0; i < mix.length; i++) r2exp.add(i);
        assert r2only.equals(r2exp) : "仅 R2 → 整段同侧 run 0..9（含尖峰点 4）, got " + r2only;
        List<Integer> r3only = nelsonViolations(new double[]{10, 11, 12, 13, 14, 15}, 12.5, 1,
                EnumSet.of(SpcRule.R3));
        assert r3only.equals(Arrays.asList(0, 1, 2, 3, 4, 5)) : "仅 R3 → 整段单调 run 0..5, got " + r3only;
        assert nelsonViolations(flat3, 12.5, 1, EnumSet.of(SpcRule.R3)).isEmpty() : "仅 R3 相等打断后不判";

        // ---- 三参与四参（全四）等价：既有 API 零行为变化（spec §2.1 委托口径） ----
        assert nelsonViolations(mix, 0, 1).equals(nelsonViolations(mix, 0, 1, EnumSet.allOf(SpcRule.class)))
                : "三参 = 全四委托（mix）";
        assert nelsonViolations(nine, 0, 1).equals(nelsonViolations(nine, 0, 1, EnumSet.allOf(SpcRule.class)))
                : "三参 = 全四委托（nine）";
        assert nelsonViolations(alt, 0, 1).equals(nelsonViolations(alt, 0, 1, EnumSet.allOf(SpcRule.class)))
                : "三参 = 全四委托（alt）";
        assert nelsonViolations(s, 10.8, sigma).equals(nelsonViolations(s, 10.8, sigma, EnumSet.allOf(SpcRule.class)))
                : "三参 = 全四委托（s）";

        // ---- violatedRulesAt 单点归因（点属于启用规则违规 run 即标注；升序；正常点空） ----
        List<SpcRule> at4 = violatedRulesAt(mix, 4, 0, 1, EnumSet.allOf(SpcRule.class));
        assert at4.equals(Arrays.asList(SpcRule.R1, SpcRule.R2)) : "mix[4] 归因 [R1,R2], got " + at4;
        assert violatedRulesAt(mix, 3, 0, 1, EnumSet.allOf(SpcRule.class)).equals(Arrays.asList(SpcRule.R2))
                : "mix[3]（R2 内部点）归因 [R2]";
        assert violatedRulesAt(mix, 3, 0, 1, EnumSet.of(SpcRule.R1)).isEmpty() : "仅 R1 时 R2 内部点归因空";
        assert violatedRulesAt(mix, 4, 0, 1, EnumSet.of(SpcRule.R4)).isEmpty() : "仅 R4 时越限点归因空";
        assert violatedRulesAt(mix, 4, 0, 1, EnumSet.of(SpcRule.R1)).equals(Arrays.asList(SpcRule.R1))
                : "归因 ⊆ 启用集";
        assert violatedRulesAt(new double[]{10, 11, 12, 13, 14, 15}, 0, 12.5, 1, EnumSet.allOf(SpcRule.class))
                .equals(Arrays.asList(SpcRule.R3)) : "单调段首点归因 [R3]";
        assert violatedRulesAt(alt, 7, 0, 1, EnumSet.allOf(SpcRule.class)).equals(Arrays.asList(SpcRule.R4))
                : "交替段内点归因 [R4]";
        assert violatedRulesAt(Arrays.copyOf(alt, 13), 7, 0, 1, EnumSet.allOf(SpcRule.class)).isEmpty()
                : "13 交替 <14 归因空";
        assert violatedRulesAt(broken, 4, 0, 1, EnumSet.allOf(SpcRule.class)).isEmpty() : "=cl 点归因空";
        assert violatedRulesAt(s, 0, 10.8, sigma, EnumSet.allOf(SpcRule.class)).isEmpty() : "正常点归因空";
        assertAttributionConsistent(mix, 0, 1);
        assertAttributionConsistent(r4mix, 0, 1);
        assertAttributionConsistent(alt, 0, 1);

        // ---- 规则集 IAE 全套（消息含关键词；null 集合/空集/含 null；idx 越界） ----
        expectIae("rules must not be null", () -> nelsonViolations(s, 0, 1, null));
        expectIae("rules must not be empty", () -> nelsonViolations(s, 0, 1, new ArrayList<SpcRule>()));
        expectIae("rules must not contain null", () -> nelsonViolations(s, 0, 1, Arrays.asList(SpcRule.R1, null)));
        expectIae("rules must not be null", () -> violatedRulesAt(s, 0, 0, 1, null));
        expectIae("rules must not be empty", () -> violatedRulesAt(s, 0, 0, 1, EnumSet.noneOf(SpcRule.class)));
        expectIae("rules must not contain null",
                () -> violatedRulesAt(s, 0, 0, 1, Arrays.asList(SpcRule.R2, (SpcRule) null)));
        expectIae("idx out of range", () -> violatedRulesAt(s, 5, 10.8, sigma, EnumSet.allOf(SpcRule.class)));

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

    /**
     * 归因一致性（spec §3）：violatedRulesAt 与 nelsonViolations 同一规则集下互为镜像——
     * 违规点归因必非空、非违规点归因必空；归因列表 ⊆ 启用集（仅 R1 时归因只能为空或 [R1]）。
     */
    private static void assertAttributionConsistent(double[] v, double cl, double sigma) {
        List<Integer> all = nelsonViolations(v, cl, sigma);
        List<Integer> r1 = nelsonViolations(v, cl, sigma, EnumSet.of(SpcRule.R1));
        for (int i = 0; i < v.length; i++) {
            assert all.contains(i) == !violatedRulesAt(v, i, cl, sigma, EnumSet.allOf(SpcRule.class)).isEmpty()
                    : "全四归因一致性 [" + i + "]";
            List<SpcRule> at = violatedRulesAt(v, i, cl, sigma, EnumSet.of(SpcRule.R1));
            assert r1.contains(i) == !at.isEmpty() : "仅 R1 归因一致性 [" + i + "]";
            assert at.isEmpty() || at.equals(Arrays.asList(SpcRule.R1)) : "归因 ⊆ 启用集 [" + i + "]";
        }
    }

    /** 自检入口：手算样例/系数表抽样/判异四规则/规则集子集/归因一致性/IAE 全套等断言。 */
    public static void main(String[] args) {
        selfCheck();
        System.out.println("SpcStatistics self-check OK");
    }
}
