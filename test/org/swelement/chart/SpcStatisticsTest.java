package org.swelement.chart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import org.junit.Test;

/**
 * SpcStatistics 统计公式数据层单测（首批 JUnit，2026-10-04）。
 * 基准值按公式手算：σ̂=MR̄/D2（D2=1.128）、I-MR 限 = CL±3σ̂、MR 限 = {D3·MR̄, D4·MR̄}。
 */
public class SpcStatisticsTest {

    private static final double EPS = 1e-9;

    @Test public void meanSimple() {
        assertEquals(2.5, SpcStatistics.mean(new double[]{1, 2, 3, 4}), EPS);
    }

    @Test public void movingRangesHandComputed() {
        double[] mr = SpcStatistics.movingRanges(new double[]{3, 1, 4});
        assertEquals(2, mr.length);
        assertEquals(2.0, mr[0], EPS);   // |1-3|
        assertEquals(3.0, mr[1], EPS);   // |4-1|
    }

    @Test public void meanMovingRange() {
        assertEquals(2.5, SpcStatistics.meanMovingRange(new double[]{3, 1, 4}), EPS);
    }

    @Test public void sigmaFromMrFormula() {
        // MR̄=2.5 → σ̂=2.5/1.128
        assertEquals(2.5 / 1.128, SpcStatistics.sigmaFromMR(new double[]{3, 1, 4}), 1e-6);
    }

    @Test public void imrLimitsFormula() {
        // {2,4,6}: CL=4, MR̄=2, σ̂=2/1.128 → UCL=4+3σ̂, LCL=4-3σ̂
        double[] lim = SpcStatistics.imrLimits(new double[]{2, 4, 6});
        double sigma = 2.0 / 1.128;
        assertEquals(4.0, lim[0], 1e-6);
        assertEquals(4.0 + 3 * sigma, lim[1], 1e-6);
        assertEquals(4.0 - 3 * sigma, lim[2], 1e-6);
    }

    @Test public void mrLimitsFormula() {
        // MR̄=2.5 → {D3*2.5=0, D4*2.5=3.267*2.5}
        double[] lim = SpcStatistics.mrLimits(new double[]{3, 1, 4});
        assertEquals(0.0, lim[0], EPS);
        assertEquals(3.267 * 2.5, lim[1], 1e-9);
    }

    @Test public void zeroVariationCollapses() {
        double[] imr = SpcStatistics.imrLimits(new double[]{5, 5, 5});
        assertEquals(5.0, imr[0], EPS);
        assertEquals(5.0, imr[1], EPS);
        assertEquals(5.0, imr[2], EPS);
        double[] mr = SpcStatistics.mrLimits(new double[]{5, 5, 5});
        assertEquals(0.0, mr[0], EPS);
        assertEquals(0.0, mr[1], EPS);
    }

    @Test public void validationContracts() {
        try { SpcStatistics.mean(new double[0]); fail("空数组应抛 IAE"); }
        catch (IllegalArgumentException expected) { }
        try { SpcStatistics.movingRanges(new double[]{1}); fail("单值应抛 IAE"); }
        catch (IllegalArgumentException expected) { }
        try { SpcStatistics.mean(new double[]{1, Double.NaN}); fail("NaN 应抛 IAE"); }
        catch (IllegalArgumentException expected) { }
        try { SpcStatistics.mean(new double[]{1, Double.POSITIVE_INFINITY}); fail("∞ 应抛 IAE"); }
        catch (IllegalArgumentException expected) { }
    }
}
