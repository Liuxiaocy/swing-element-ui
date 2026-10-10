package org.swelement.chart;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * SpcStatistics 统计量——纯数据层 JUnit 单测（批二十三）。
 * 用例口径与 SpcStatistics.selfCheck 同源：mean/MR/σ̂ 手算基准、能力指数、
 * 批二十一加的 σ̂=0 卫兵、Nelson 判异代表样本。
 */
public class SpcStatisticsTest {

    private static final double EPS = 1e-9;

    @Test
    public void meanAndMovingRanges() {
        double[] v = {10, 12, 9, 13, 11};
        assertEquals(11.0, SpcStatistics.mean(v), EPS);
        double[] mr = SpcStatistics.movingRanges(v);
        assertEquals(4, mr.length);
        assertEquals(2, mr[0], EPS);
        assertEquals(3, mr[1], EPS);
        assertEquals(4, mr[2], EPS);
        assertEquals(2, mr[3], EPS);
        assertEquals(2.75, SpcStatistics.meanMovingRange(v), EPS);
        // σ̂ = MR̄ / d2（d2=1.128 对 n=2 极差）
        assertEquals(2.75 / 1.128, SpcStatistics.sigmaFromMR(v), 1e-6);
    }

    @Test
    public void imrLimitsUseSigmaHat() {
        double[] v = {10, 12, 9, 13, 11};
        double[] limits = SpcStatistics.imrLimits(v);
        assertEquals(3, limits.length);   // {CL, UCL, LCL}（实现序）
        assertEquals(11.0, limits[0], EPS);
        assertEquals(11.0 + 3 * 2.75 / 1.128, limits[1], 1e-6);
        assertEquals(11.0 - 3 * 2.75 / 1.128, limits[2], 1e-6);
    }

    /** MR 图限值：{D3×MR̄, D4×MR̄}，n=2 系数 D3=0/D4=3.267。 */
    @Test
    public void mrLimitsUseD3D4() {
        double[] v = {10, 12, 9, 13, 11};
        double[] mr = SpcStatistics.mrLimits(v);
        assertEquals(0.0, mr[0], EPS);                       // D3=0
        assertEquals(3.267 * 2.75, mr[1], 1e-6);            // D4=3.267
    }

    @Test
    public void cpCpkFormulas() {
        double[] v = {10, 12, 9, 13, 11};
        double usl = 16, lsl = 6;
        double sigma = SpcStatistics.sigmaFromMR(v);
        assertEquals((usl - lsl) / (6 * sigma), SpcStatistics.cp(v, usl, lsl), 1e-6);
        double mu = SpcStatistics.mean(v);
        double cpk = Math.min((usl - mu) / (3 * sigma), (mu - lsl) / (3 * sigma));
        assertEquals(cpk, SpcStatistics.cpk(v, usl, lsl), 1e-6);
    }

    /** 批二十一卫兵：全等值样本 σ̂=0 → cp/cpk 抛 IAE（与判异 sigma>0 口径对齐）。 */
    @Test
    public void zeroVariationRejected() {
        double[] flat = {5, 5, 5, 5};
        try {
            SpcStatistics.cp(flat, 8, 2);
            fail("cp 全等值应抛 IAE");
        } catch (IllegalArgumentException expected) { /* 卫兵口径 */ }
        try {
            SpcStatistics.cpk(flat, 8, 2);
            fail("cpk 全等值应抛 IAE");
        } catch (IllegalArgumentException expected) { /* 卫兵口径 */ }
    }

    /** Nelson R1（单点超 3σ）代表样本：第 3 点为尖峰应命中。 */
    @Test
    public void nelsonRule1CatchesSpike() {
        double[] v = {10, 10, 20, 10, 10, 10, 10, 10};
        double cl = 11.125;   // mean
        double sigma = SpcStatistics.sigmaFromMR(v);
        List<Integer> violations = SpcStatistics.nelsonViolations(v, cl, sigma,
                java.util.EnumSet.of(SpcStatistics.SpcRule.R1));
        assertTrue("尖峰点（下标 2）应被 R1 命中, got " + violations,
                violations.contains(2));
    }

    /** 无违规样本返回空列表。 */
    @Test
    public void cleanSampleNoViolations() {
        double[] v = {10.0, 10.1, 9.9, 10.05, 10.0, 9.95, 10.02, 10.08};
        double sigma = SpcStatistics.sigmaFromMR(v);
        List<Integer> violations = SpcStatistics.nelsonViolations(
                v, SpcStatistics.mean(v), sigma);
        assertEquals("近中心样本应零违规", 0, violations.size());
    }

    /** 输入守卫：空数组 IAE（javadoc 契约）；nelson sigma=0 IAE（sigma 须 >0 契约）。 */
    @Test
    public void inputGuards() {
        try {
            SpcStatistics.mean(new double[0]);
            fail("mean(空) 应抛 IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            SpcStatistics.nelsonViolations(new double[]{7, 8, 9}, 8, 0);
            fail("nelson sigma=0 应抛 IAE（sigma 须 >0）");
        } catch (IllegalArgumentException expected) { }
    }
}
