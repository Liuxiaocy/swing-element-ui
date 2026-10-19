package org.swelement.chart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 批三十 JUnit：GanttData 甘特数据层（构造校验 / 行列口径 / 越界 / setBar 替换）。
 */
public class GanttDataTest {

    private static List<List<GanttBar>> rows(GanttBar[]... rows) {
        List<List<GanttBar>> out = new ArrayList<List<GanttBar>>();
        for (GanttBar[] r : rows) out.add(new ArrayList<GanttBar>(Arrays.asList(r)));
        return out;
    }

    /** 构造与行列计数。 */
    @Test
    public void constructionAndCounts() {
        GanttData d = new GanttData(
                Arrays.asList("喷漆", "装配"),
                rows(new GanttBar[]{new GanttBar(0, 100, "A", 0)},
                        new GanttBar[]{new GanttBar(50, 80, "B", 1), new GanttBar(90, 200, "C", 0)}));
        assertEquals(2, d.getRowCount());
        assertEquals("喷漆", d.getRowLabel(0));
        assertEquals(1, d.getBarCount(0));
        assertEquals(2, d.getBarCount(1));
        assertEquals("C", d.getBar(1, 1).getLabel());
        assertEquals(2, d.getRowLabels().size());
    }

    /** 尺寸不匹配 IAE（消息附两个行数）。 */
    @Test
    public void sizeMismatchIae() {
        try {
            new GanttData(Arrays.asList("a", "b"),
                    rows(new GanttBar[]{new GanttBar(0, 10, "x", 0)}));
            fail("labels=2 rows=1 should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** null 入参与 null 行 IAE。 */
    @Test
    public void nullArgsIae() {
        assertIae(null, rows());
        assertIae(Arrays.asList("a"), null);
        try {
            new GanttData(Arrays.asList("a"), Arrays.asList((List<GanttBar>) null));
            fail("null row should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** 条时间序 IAE：endMs ≤ startMs（消息附值）。 */
    @Test
    public void barTimeOrderIae() {
        try {
            new GanttBar(100, 100, "x", 0);
            fail("end==start should IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            new GanttBar(200, 100, "x", 0);
            fail("end<start should IAE");
        } catch (IllegalArgumentException expected) { }
    }

    /** getBar/setBar 越界 + setBar 替换生效。 */
    @Test
    public void barAccessAndReplace() {
        GanttData d = new GanttData(Arrays.asList("r"),
                rows(new GanttBar[]{new GanttBar(0, 10, "old", 0)}));
        try {
            d.getBar(1, 0);
            fail("row oob");
        } catch (IndexOutOfBoundsException expected) { }
        try {
            d.getBar(0, 1);
            fail("bar oob");
        } catch (IndexOutOfBoundsException expected) { }
        GanttBar replacement = new GanttBar(5, 50, "new", 1);
        d.setBar(0, 0, replacement);
        assertEquals("new", d.getBar(0, 0).getLabel());
        assertEquals(50, d.getBar(0, 0).getEndMs());
    }

    private static void assertIae(List<String> labels, List<List<GanttBar>> rows) {
        try {
            new GanttData(labels, rows);
            fail("expected IAE");
        } catch (IllegalArgumentException expected) { }
    }
}
