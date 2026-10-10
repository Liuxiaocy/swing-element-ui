package org.swelement.chart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * 批四十三 JUnit：LinearScale 线性标尺纯函数层（niceTicks 步长取整 / formatTick
 * 小数位 / normalize 单调钳制与退化 / 构造域整理）。
 */
public class LinearScaleTest {

    /** niceTicks：0..100 目标 5 档 → 步长 20（norm=2 → 2×mag）。 */
    @Test
    public void niceTicksBasicDomain() {
        double[] ticks = LinearScale.niceTicks(0, 100, 5);
        assertEquals(6, ticks.length);
        assertEquals(0d, ticks[0], 1e-9);
        assertEquals(100d, ticks[ticks.length - 1], 1e-9);
        assertEquals(20d, ticks[1] - ticks[0], 1e-9);
    }

    /** niceTicks：步长只会是 1/2/5×10^n（多域样本）。 */
    @Test
    public void niceTicksStepGratuities() {
        // 0..10 目标 4：rough=2.5 → norm 2.5 → step 2
        double[] t1 = LinearScale.niceTicks(0, 10, 4);
        assertEquals(2d, t1[1] - t1[0], 1e-9);
        // 0..1 目标 5：rough=0.2 → step 0.2
        double[] t = LinearScale.niceTicks(0, 1, 5);
        assertEquals(0.2d, t[1] - t[0], 1e-9);
        // 0..7 目标 1：rough=7 → norm 7 → step 10
        double[] t2 = LinearScale.niceTicks(0, 7, 1);
        assertEquals(10d, t2[1] - t2[0], 1e-9);
    }

    /** niceTicks 退化：min==max 单刻度；targetCount<1 归一。 */
    @Test
    public void niceTicksDegenerate() {
        double[] same = LinearScale.niceTicks(5, 5, 5);
        assertEquals(1, same.length);
        assertEquals(5d, same[0], 1e-9);
        assertTrue(LinearScale.niceTicks(0, 10, 0).length >= 2);
    }

    /** formatTick：步长量级定小数位、去尾零、HALF_UP 舍入。 */
    @Test
    public void formatTickDecimals() {
        assertEquals("5", LinearScale.formatTick(5, 1));
        assertEquals("0.2", LinearScale.formatTick(0.2, 0.2));
        assertEquals("2.5", LinearScale.formatTick(2.5, 0.5));
        // 步长为整数量级时 setScale(0) HALF_UP：1.5 → 2
        assertEquals("2", LinearScale.formatTick(1.5, 2));
        assertEquals("100", LinearScale.formatTick(100, 20));
    }

    /** normalize：端点/中点/域外钳制/单调。 */
    @Test
    public void normalizeEndpointsAndClamp() {
        LinearScale s = new LinearScale(0, 100);
        assertEquals(0d, s.normalize(0), 1e-9);
        assertEquals(1d, s.normalize(100), 1e-9);
        assertEquals(0.5d, s.normalize(50), 1e-9);
        assertEquals(0d, s.normalize(-20), 1e-9);
        assertEquals(1d, s.normalize(120), 1e-9);
        assertTrue(s.normalize(30) < s.normalize(60));
    }

    /** normalize 特例：NaN → 0.5（批二十一复审口径）；退化域恒 0.5。 */
    @Test
    public void normalizeSpecials() {
        LinearScale s = new LinearScale(0, 100);
        assertEquals(0.5d, s.normalize(Double.NaN), 1e-9);
        LinearScale degenerate = new LinearScale(5, 5);
        assertEquals(0.5d, degenerate.normalize(5), 1e-9);
        assertEquals(0.5d, degenerate.normalize(999), 1e-9);
    }

    /** 构造域整理：min/max 倒序入参静默交换（无 IAE——实现契约锚定）。 */
    @Test
    public void constructorSwapsDomain() {
        LinearScale s = new LinearScale(100, 0);
        assertEquals(0d, s.getDomainMin(), 1e-9);
        assertEquals(100d, s.getDomainMax(), 1e-9);
        assertEquals(0.5d, s.normalize(50), 1e-9);
    }
}
