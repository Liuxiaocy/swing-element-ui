package org.swelement.chart;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * 日历热力图数据（V3 spec §6.1）：日期 → 值。TreeMap 有序，支持范围遍历。
 */
public final class CalendarHeatmapData {

    private final TreeMap<LocalDate, Double> values = new TreeMap<LocalDate, Double>();

    public void put(LocalDate date, double value) {
        if (date == null) throw new IllegalArgumentException("date cannot be null");
        values.put(date, value);
    }

    /** 未命中返回 null。 */
    public Double get(LocalDate date) {
        return date == null ? null : values.get(date);
    }

    public LocalDate getMinDate() { return values.isEmpty() ? null : values.firstKey(); }

    public LocalDate getMaxDate() { return values.isEmpty() ? null : values.lastKey(); }

    public double getMin() { return extreme(true); }

    public double getMax() { return extreme(false); }

    private double extreme(boolean min) {
        double best = min ? Double.MAX_VALUE : -Double.MAX_VALUE;
        for (double v : values.values()) best = min ? Math.min(best, v) : Math.max(best, v);
        return best == Double.MAX_VALUE || best == -Double.MAX_VALUE ? 0d : best;
    }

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
        CalendarHeatmapData empty = new CalendarHeatmapData();
        assert empty.getMinDate() == null && empty.getMin() == 0d && empty.getMax() == 0d : "空数据";
        System.out.println("CalendarHeatmapData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
