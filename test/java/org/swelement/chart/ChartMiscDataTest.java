package org.swelement.chart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 批五十 JUnit：图表数据层杂项四件——BoxPlotData（五数序 + 类目查重 + 异常点挂载）/
 * WaferMapData（晶圆码阵校验）/ HeatmapData（尺寸匹配 + NaN 空格语义 + 极值）/
 * CalendarHeatmapData（日期域校验 + 极值与边界日期）。
 */
public class ChartMiscDataTest {

    // ==================== BoxPlotData ====================

    /** 五数序：min ≤ q1 ≤ median ≤ q3 ≤ max，违序 IAE。 */
    @Test
    public void boxPlotFiveNumberOrder() {
        BoxPlotData d = new BoxPlotData();
        d.add("A", 1, 2, 3, 4, 5);
        assertEquals(1, d.size());
        assertEquals("A", d.getCategories().get(0));
        try {
            d.add("B", 2, 1, 3, 4, 5);   // min > q1
            fail("min>q1 should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            d.add("B", 1, 2, 4, 3, 5);   // median > q3
            fail("median>q3 should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            d.add("B", Double.NaN, 2, 3, 4, 5);
            fail("NaN min should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            d.add(null, 1, 2, 3, 4, 5);
            fail("null category should IAE");
        } catch (IllegalArgumentException expected) { }
        assertEquals(1, d.size());
    }

    /** 类目查重（HashSet O(1)——批二十二性能口径）+ 异常点挂载到已有类目。 */
    @Test
    public void boxPlotDuplicateAndOutlier() {
        BoxPlotData d = new BoxPlotData();
        d.add("A", 1, 2, 3, 4, 5);
        try {
            d.add("A", 0, 1, 2, 3, 4);
            fail("duplicate category should IAE");
        } catch (IllegalArgumentException expected) { }
        final int[] fires = {0};
        d.addListener(new BoxPlotData.BoxPlotDataListener() {
            public void dataChanged() { fires[0]++; }
        });
        d.addOutlier("A", 9.9);
        assertEquals(1, d.getItem(0).getOutliers().size());
        assertEquals(9.9, d.getItem(0).getOutliers().get(0), 0);
        assertEquals(1, fires[0]);
        try {
            d.addOutlier("MISSING", 1);
            fail("unknown category should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    // ==================== WaferMapData ====================

    /** 码阵校验：行列 ≥1、null 阵、行列不符、码 < -1。 */
    @Test
    public void waferMapValidation() {
        int[][] codes = {{0, 1, 2}, {WaferMapData.NONE, 0, 1}};
        WaferMapData d = new WaferMapData(2, 3, codes);
        assertEquals(2, d.getRows());
        assertEquals(3, d.getCols());
        assertEquals(2, d.getCode(0, 2));
        assertEquals(WaferMapData.NONE, d.getCode(1, 0));
        try {
            new WaferMapData(0, 3, codes);
            fail("rows<1 should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            new WaferMapData(2, 3, null);
            fail("null codes should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            new WaferMapData(2, 3, new int[][]{{0, 1}});
            fail("ragged codes should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            new WaferMapData(1, 2, new int[][]{{0, -2}});
            fail("code<-1 should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    // ==================== HeatmapData ====================

    /** 尺寸匹配 IAE + NaN 空格语义（不拒绝）+ 极值跳空格。 */
    @Test
    public void heatmapSizeAndNullCells() {
        double[][] v = new double[][]{
                {1.0, Double.NaN, 3.0},
                {Double.NaN, 5.0, Double.NaN}};
        HeatmapData d = new HeatmapData(
                Arrays.asList("r1", "r2"), Arrays.asList("c1", "c2", "c3"), v);
        try {
            new HeatmapData(Arrays.asList("r1"), Arrays.asList("c1"), v);
            fail("size mismatch should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            new HeatmapData(null, Arrays.asList("c1"), new double[][]{{1.0}});
            fail("null rowNames should IAE");
        } catch (IllegalArgumentException expected) { }
        // 极值：跳过 NaN 空格 → min 1 max 5
        assertEquals(1.0, d.getMin(), 0);
        assertEquals(5.0, d.getMax(), 0);
        // 全空格 → 0/0 口径
        HeatmapData empty = new HeatmapData(
                Arrays.asList("r"), Arrays.asList("c"), new double[][]{{Double.NaN}});
        assertEquals(0.0, empty.getMin(), 0);
        assertEquals(0.0, empty.getMax(), 0);
    }

    /** ±∞ 拒绝（NaN 保留空格语义但 ∞ 不保留）。 */
    @Test
    public void heatmapInfinityRejected() {
        try {
            new HeatmapData(Arrays.asList("r"), Arrays.asList("c"),
                    new double[][]{{Double.POSITIVE_INFINITY}});
            fail("+inf should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    // ==================== CalendarHeatmapData ====================

    /** 日期域校验 + put/get + 极值 + 边界日期（firstKey/lastKey）。 */
    @Test
    public void calendarHeatmapBasics() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        assertNull(d.getMinDate());
        assertNull(d.getMaxDate());
        d.put(LocalDate.of(2026, 10, 1), 5);
        d.put(LocalDate.of(2026, 10, 3), 15);
        d.put(LocalDate.of(2026, 10, 2), 10);
        assertEquals(3, d.size());
        assertEquals(5.0, d.get(LocalDate.of(2026, 10, 1)), 0);
        assertNull(d.get(LocalDate.of(2026, 10, 5)));
        assertEquals(5.0, d.getMin(), 0);
        assertEquals(15.0, d.getMax(), 0);
        assertEquals(LocalDate.of(2026, 10, 1), d.getMinDate());
        assertEquals(LocalDate.of(2026, 10, 3), d.getMaxDate());
        try {
            d.put(null, 1);
            fail("null date should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            d.put(LocalDate.of(2026, 10, 5), Double.NaN);
            fail("NaN value should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** 同日期覆盖语义 + 空数据极值口径。 */
    @Test
    public void calendarHeatmapOverwrite() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        d.put(LocalDate.of(2026, 10, 1), 5);
        d.put(LocalDate.of(2026, 10, 1), 8);
        assertEquals(1, d.size());
        assertEquals(8.0, d.get(LocalDate.of(2026, 10, 1)), 0);
        assertEquals(8.0, d.getMin(), 0);
        assertEquals(8.0, d.getMax(), 0);
    }

    /** 列表化辅助（防御拷贝口径的旁证：原数组变更不影响）。 */
    @Test
    public void heatmapDeepCopy() {
        double[][] v = new double[][]{{1.0}};
        List<String> rows = new ArrayList<String>(Arrays.asList("r"));
        HeatmapData d = new HeatmapData(rows, Arrays.asList("c"), v);
        v[0][0] = 99.0;
        assertEquals(1.0, d.getMin(), 0);   // 深拷贝——外部改不影响
    }
}
