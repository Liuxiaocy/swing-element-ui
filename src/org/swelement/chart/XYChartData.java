package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * XY 散点数据集（V2 spec §6.1）：系列表 + 变更监听。与 V1 ChartData 同构。
 * 直接改 XYSeries 内部点集不经过本类，调用方需手动 fireChanged()。
 */
public final class XYChartData {

    /** 数据变更监听。 */
    public interface XYDataListener { void dataChanged(); }

    private final List<XYSeries> seriesList = new ArrayList<XYSeries>();
    private final List<XYDataListener> listeners = new ArrayList<XYDataListener>();

    /**
     * 追加一个 XY 系列到列表尾部并通知。
     *
     * @param s 系列（null → IllegalArgumentException）
     */
    public void addXYSeries(XYSeries s) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        seriesList.add(s);
        fireChanged();
    }

    /** 移除系列（按引用相等；未命中无操作）并通知。 */
    public void removeXYSeries(XYSeries s) {
        seriesList.remove(s);
        fireChanged();
    }

    /** 清空全部系列并通知。 */
    public void clearSeries() {
        seriesList.clear();
        fireChanged();
    }

    /** 系列列表（不可变视图，按 add 顺序）。 */
    public List<XYSeries> getXYSeries() { return Collections.unmodifiableList(seriesList); }

    /** 系列数。 */
    public int getSeriesCount() { return seriesList.size(); }

    /** 按名查找，未命中返回 null。 */
    public XYSeries getSeries(String name) {
        for (XYSeries s : seriesList) if (s.getName().equals(name)) return s;
        return null;
    }

    /** 注册数据变更监听（粗粒度 dataChanged；同一监听可重复注册，回调多次）。 */
    public void addListener(XYDataListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(XYDataListener l) { listeners.remove(l); }

    /** 手动触发变更通知。 */
    public void fireChanged() {
        for (XYDataListener l : new ArrayList<XYDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        final int[] fired = {0};
        XYChartData d = new XYChartData();
        d.addListener(new XYDataListener() { public void dataChanged() { fired[0]++; } });
        d.addXYSeries(new XYSeries("A", new double[]{1, 2}, new double[]{3, 4}));
        assert fired[0] == 1 : "addXYSeries 应通知";
        d.addXYSeries(new XYSeries("B", new double[]{5, 6}));
        assert d.getSeriesCount() == 2 : "系列数";
        assert d.getSeries("B") != null && d.getSeries("X") == null : "按名查找";
        java.util.List<XYSeries> view = d.getXYSeries();
        boolean threw = false;
        try { view.add(new XYSeries("C", new double[]{1, 2})); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getXYSeries 应为不可变视图";
        threw = false;
        try { d.addXYSeries(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addXYSeries(null) 应抛异常";
        d.removeXYSeries(d.getSeries("A"));
        assert d.getSeriesCount() == 1 && fired[0] == 3 : "removeSeries 应通知";
        d.clearSeries();
        assert d.getSeriesCount() == 0 && fired[0] == 4 : "clearSeries 应通知";
        d.fireChanged();
        assert fired[0] == 5 : "手动 fireChanged 应通知";
        XYChartData.XYDataListener l = new XYDataListener() { public void dataChanged() { } };
        d.addListener(l);
        d.removeListener(l);
        d.fireChanged(); // 移除后不计数（不抛异常即可）
        System.out.println("XYChartData self-check OK");
    }

    /** 自检入口：增删系列通知/按名查找/不可变视图/手动通知等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
