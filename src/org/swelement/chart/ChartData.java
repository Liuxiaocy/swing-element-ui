package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表数据集：类目 + 系列 + 变更监听（设计文档 §4.2）。
 * <p>变更通知为粗粒度 {@link ChartDataListener#dataChanged()}；直接改 Series 内部值
 * （如 {@code series.setValue}）不经过本类，调用方需手动 {@link #fireChanged()}。
 * 饼图复用本类：第一个系列为各项值、类目名为各项名称。
 */
public final class ChartData {

    /** 数据变更监听。 */
    public interface ChartDataListener { void dataChanged(); }

    private final List<String> categories = new ArrayList<String>();
    private final List<Series> seriesList = new ArrayList<Series>();
    private final List<ChartDataListener> listeners = new ArrayList<ChartDataListener>();

    public ChartData() { }

    public ChartData(List<String> categories) { setCategories(categories); }

    public void setCategories(List<String> categories) {
        if (categories == null) throw new IllegalArgumentException("categories cannot be null");
        this.categories.clear();
        this.categories.addAll(categories);
        fireChanged();
    }

    public List<String> getCategories() { return Collections.unmodifiableList(categories); }

    public int getCategoryCount() { return categories.size(); }

    public void addSeries(Series s) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        seriesList.add(s);
        fireChanged();
    }

    public void removeSeries(Series s) {
        seriesList.remove(s);
        fireChanged();
    }

    public void clearSeries() {
        seriesList.clear();
        fireChanged();
    }

    public List<Series> getSeries() { return Collections.unmodifiableList(seriesList); }

    public int getSeriesCount() { return seriesList.size(); }

    /** 按名查找，未命中返回 null。 */
    public Series getSeries(String name) {
        for (Series s : seriesList) if (s.getName().equals(name)) return s;
        return null;
    }

    public void addListener(ChartDataListener l) { listeners.add(l); }

    public void removeListener(ChartDataListener l) { listeners.remove(l); }

    /** 手动触发变更通知（Series 内部值被直接修改后由调用方调用）。 */
    public void fireChanged() {
        for (ChartDataListener l : new ArrayList<ChartDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        final int[] fired = {0};
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        assert d.getCategoryCount() == 3 : "构造类目";
        d.addListener(new ChartDataListener() { public void dataChanged() { fired[0]++; } });
        d.addSeries(new Series("A", 1, 2, 3));
        assert fired[0] == 1 : "addSeries 应通知";
        d.addSeries(new Series("B", 2, 3, 4));
        assert d.getSeriesCount() == 2 : "系列数";
        assert d.getSeries("B") != null && d.getSeries("X") == null : "按名查找";
        java.util.List<Series> view = d.getSeries();
        boolean threw = false;
        try { view.add(new Series("C", 1)); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getSeries 应为不可变视图";
        threw = false;
        try { d.addSeries(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addSeries(null) 应抛异常";
        threw = false;
        try { d.setCategories(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCategories(null) 应抛异常";
        d.removeSeries(d.getSeries("A"));
        assert d.getSeriesCount() == 1 : "removeSeries";
        assert fired[0] == 3 : "removeSeries 应通知, got " + fired[0];
        d.clearSeries();
        assert d.getSeriesCount() == 0 && fired[0] == 4 : "clearSeries 应通知";
        d.fireChanged();
        assert fired[0] == 5 : "手动 fireChanged 应通知";
        ChartData.ChartDataListener l = new ChartDataListener() { public void dataChanged() { } };
        d.addListener(l);
        d.removeListener(l);
        d.fireChanged(); // 移除后不再计数（无断言、只验证不抛异常）
        assert d.getCategories().equals(java.util.Arrays.asList("一月", "二月", "三月")) : "类目内容";
        System.out.println("ChartData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
