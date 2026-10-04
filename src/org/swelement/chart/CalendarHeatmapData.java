package org.swelement.chart;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * 日历热力图数据（V3 spec §6.1）：日期 → 值。TreeMap 有序，支持范围遍历。
 * <p>值拒绝 NaN/±∞（IllegalArgumentException，消息含 "must be finite"，V5 T1 统一口径）。
 */
public final class CalendarHeatmapData {

    private final TreeMap<LocalDate, Double> values = new TreeMap<LocalDate, Double>();

    /**
     * 写入一条日期 → 值映射（同日期覆盖）。
     *
     * @param date  日期（null → IllegalArgumentException）
     * @param value 值（NaN/±∞ → IllegalArgumentException，消息含 must be finite）
     */
    public void put(LocalDate date, double value) {
        if (date == null) throw new IllegalArgumentException("date cannot be null");
        if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException(
                "value must be finite: " + value);
        values.put(date, value);
    }

    /** 未命中返回 null。 */
    public Double get(LocalDate date) {
        return date == null ? null : values.get(date);
    }

    /** 最早日期（TreeMap 首键；空数据返回 null）。 */
    public LocalDate getMinDate() { return values.isEmpty() ? null : values.firstKey(); }

    /** 最晚日期（TreeMap 末键；空数据返回 null）。 */
    public LocalDate getMaxDate() { return values.isEmpty() ? null : values.lastKey(); }

    /** 全部值的最小值；空数据返回 0（found 标记模式，±MAX_VALUE 为合法极值）。 */
    public double getMin() { return extreme(true); }

    /** 全部值的最大值；空数据返回 0（found 标记模式，±MAX_VALUE 为合法极值）。 */
    public double getMax() { return extreme(false); }

    private double extreme(boolean min) {
        double best = 0d;
        boolean found = false;
        for (double v : values.values()) {
            best = !found ? v : (min ? Math.min(best, v) : Math.max(best, v));
            found = true;
        }
        return found ? best : 0d;
    }

    /** 已写入的日期条数（同日期覆盖不重复计数）。 */
    public int size() { return values.size(); }

    /** 有序条目视图（只读），供组件按日期范围遍历。 */
    public Map<LocalDate, Double> entries() { return java.util.Collections.unmodifiableMap(values); }

    // ==================== 自检 ====================

    static void selfCheck() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        LocalDate d1 = LocalDate.of(2026, 1, 1), d2 = LocalDate.of(2026, 1, 15);
        d.put(d1, 3d);
        d.put(d2, 9d);
        assert d.size() == 2 : "size";
        assert d.get(d1) == 3d && d.get(LocalDate.of(2026, 2, 1)) == null : "取值/未命中";
        assert d.getMinDate().equals(d1) && d.getMaxDate().equals(d2) : "日期范围";
        assert d.getMin() == 3d && d.getMax() == 9d : "值域极值";
        boolean threw = false;
        try { d.put(null, 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 日期应抛异常";
        // 哨兵边界：真实值恰为 ±Double.MAX_VALUE 应作为合法极值返回（而非误判全空 0）
        CalendarHeatmapData ext = new CalendarHeatmapData();
        ext.put(LocalDate.of(2026, 3, 1), Double.MAX_VALUE);
        ext.put(LocalDate.of(2026, 3, 2), -Double.MAX_VALUE);
        assert ext.getMax() == Double.MAX_VALUE && ext.getMin() == -Double.MAX_VALUE : "±MAX_VALUE 应为合法极值";
        CalendarHeatmapData empty = new CalendarHeatmapData();
        assert empty.getMinDate() == null && empty.getMin() == 0d && empty.getMax() == 0d : "空数据";
        // V5 T1：NaN/∞ 统一拒绝（消息含 must be finite）
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : bads) {
            threw = false;
            try { d.put(LocalDate.of(2026, 5, 1), bad); } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "非有限值应抛 must be finite, got " + bad;
        }
        assert d.size() == 2 && d.getMaxDate().equals(d2) : "非法 put 不应改变数据";
        System.out.println("CalendarHeatmapData self-check OK");
    }

    /** 自检入口：取值/日期范围/值域哨兵边界/null 与非有限值拒绝等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
