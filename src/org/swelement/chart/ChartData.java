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
    /** 滑动窗口上限：>0 生效，0 = 无限制（默认，现状）。 */
    private int windowSize;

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

    // ==================== 实时数据（滑动窗口追加） ====================

    /**
     * 追加一个采样点：类目名入 categories 尾部，values[i] 追加到第 i 系列
     * （values.length 必须等于系列数，否则 IAE 附值；无系列 → IAE 附值）。
     * 追加后超窗裁剪（见 {@link #setWindowSize(int)}）并 {@link #fireChanged()}
     * （恰好一次——既有监听链驱动图表 tween+repaint）。校验先于任何变更，
     * 失败的 append 不留下半截状态。
     */
    public void append(String category, double... values) {
        if (seriesList.isEmpty())
            throw new IllegalArgumentException("append requires at least one series, got 0");
        if (values == null || values.length != seriesList.size())
            throw new IllegalArgumentException("append: values length "
                    + (values == null ? -1 : values.length)
                    + " != series count " + seriesList.size());
        categories.add(category);
        for (int i = 0; i < seriesList.size(); i++) {
            Series s = seriesList.get(i);
            double[] next = new double[s.size() + 1];
            for (int k = 0; k < s.size(); k++) {
                Double v = s.getValue(k);
                next[k] = v == null ? Double.NaN : v; // 空缺以 NaN 承载（绘制同语义）
            }
            next[s.size()] = values[i];
            s.setValues(next); // 仅替换值，overrideColor/visible 天然保留
        }
        trimToWindow();
        fireChanged();
    }

    /** 滑动窗口上限（>0 生效；0 = 无限制，默认）。 */
    public int getWindowSize() { return windowSize; }

    /**
     * 设置滑动窗口上限（>0；0 = 无限制，默认）：超窗时<b>立即</b>移除最早采样并
     * {@link #fireChanged()}（仅确有裁剪时通知）；负值 IAE 附值。上限持续生效于
     * 后续 append（先追加后裁剪，保留最新 max 个）。
     */
    public void setWindowSize(int max) {
        if (max < 0) throw new IllegalArgumentException("windowSize cannot be negative: " + max);
        windowSize = max;
        if (trimToWindow()) fireChanged();
    }

    /** 超窗裁剪：移除最早 size−windowSize 个（categories 与各系列同步重建）；返回是否确有裁剪。
     *  斜齐防御：系列短于类目时越界位以 NaN（空缺）补位，不假造 0 值。 */
    private boolean trimToWindow() {
        int n = categories.size();
        if (windowSize <= 0 || n <= windowSize) return false;
        int excess = n - windowSize;
        categories.subList(0, excess).clear();
        for (int i = 0; i < seriesList.size(); i++) {
            Series s = seriesList.get(i);
            double[] kept = new double[windowSize];
            for (int k = 0; k < windowSize; k++) {
                Double v = s.getValue(excess + k);
                kept[k] = v == null ? Double.NaN : v;
            }
            s.setValues(kept); // 仅替换值，overrideColor/visible 天然保留
        }
        return true;
    }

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

        // ==== 实时数据 API（滑动窗口追加，2026-09-27 spec §5-1/§5-2）====
        ChartData rt = new ChartData();
        assert rt.getWindowSize() == 0 : "默认窗口无上限";
        rt.addSeries(new Series("温度"));
        rt.addSeries(new Series("压力"));
        rt.addListener(new ChartDataListener() { public void dataChanged() { fired[0]++; } });
        fired[0] = 0;
        rt.append("09:00", 21.5d, 0.8d);
        assert rt.getCategoryCount() == 1 && "09:00".equals(rt.getCategories().get(0)) : "append 类目入尾";
        assert rt.getSeries().get(0).getValue(0) == 21.5d : "append 第 1 系列值";
        assert rt.getSeries().get(1).getValue(0) == 0.8d : "append 第 2 系列值";
        assert fired[0] == 1 : "append 应恰好通知一次, got " + fired[0];
        threw = false;
        try { rt.append("09:01", 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "values 长度≠系列数应抛 IAE";
        assert rt.getCategoryCount() == 1 : "失败 append 不应改数据（校验先于变更）";
        threw = false;
        try { new ChartData().append("x", 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "无系列 append 应抛 IAE";
        // 窗口裁剪：超窗移除最早采样，保留最新 windowSize 个
        rt.setWindowSize(3);
        rt.append("09:01", 22d, 0.9d);
        rt.append("09:02", 23d, 1.0d);
        assert rt.getCategoryCount() == 3 && rt.getSeries().get(0).size() == 3
                : "未超窗不裁剪";
        assert rt.getCategories().equals(java.util.Arrays.asList("09:00", "09:01", "09:02"))
                : "未超窗内容原样";
        rt.append("09:03", 24d, 1.1d);
        assert rt.getCategoryCount() == 3 : "超窗后仍为窗口大小";
        assert rt.getCategories().equals(java.util.Arrays.asList("09:01", "09:02", "09:03"))
                : "裁剪应移除最早采样";
        assert rt.getSeries().get(0).getValue(0) == 22d && rt.getSeries().get(1).getValue(2) == 1.1d
                : "系列值窗口应与类目对齐";
        // 裁剪经 setValues 重建值，覆盖色/可见性天然保留
        rt.setWindowSize(3);
        rt.getSeries().get(0).setVisible(false);
        java.awt.Color oc = new java.awt.Color(0x409EFF);
        rt.getSeries().get(0).setOverrideColor(oc);
        rt.append("09:04", 25d, 1.2d); // 2+1=3 未超窗
        rt.append("09:05", 26d, 1.3d); // 3+1=4 超窗 → 裁剪
        assert !rt.getSeries().get(0).isVisible() && oc.equals(rt.getSeries().get(0).getOverrideColor())
                : "裁剪经 setValues 重建，覆盖色/可见性应保留";
        // setWindowSize 即时裁剪 + 仅确有裁剪才通知；负值 IAE
        fired[0] = 0;
        rt.setWindowSize(2);
        assert rt.getCategoryCount() == 2 && fired[0] == 1 : "setWindowSize 即时裁剪应通知一次";
        fired[0] = 0;
        rt.setWindowSize(5);
        assert rt.getCategoryCount() == 2 && fired[0] == 0 : "setWindowSize 无裁剪不应通知";
        threw = false;
        try { rt.setWindowSize(-1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setWindowSize 负值应抛 IAE";
        assert rt.getWindowSize() == 5 : "失败 setWindowSize 不应改上限";
        // 往返一致性（spec §5-2）：append 100 次 @窗口 30 → 内容 = 第 70..99 个采样
        ChartData stream = new ChartData();
        stream.addSeries(new Series("A"));
        stream.addSeries(new Series("B"));
        stream.setWindowSize(30);
        for (int i = 0; i < 100; i++) stream.append("t" + i, i, i * 2d);
        assert stream.getCategoryCount() == 30 : "窗口 30 应保留 30 类目";
        assert stream.getSeries().get(0).size() == 30 && stream.getSeries().get(1).size() == 30
                : "各系列值窗口对齐";
        assert stream.getCategories().get(0).equals("t70") && stream.getCategories().get(29).equals("t99")
                : "应保留最新 30 个采样";
        assert stream.getSeries().get(0).getValue(0) == 70d && stream.getSeries().get(1).getValue(29) == 198d
                : "采样内容应为第 70..99 个";
        // setCategories 重置数据后，窗口上限持续生效于后续 append（既有语义不变）
        stream.setWindowSize(3);
        assert stream.getCategoryCount() == 3 : "setWindowSize 即时裁剪既有数据";
        stream.setCategories(java.util.Arrays.asList("新甲", "新乙", "新丙")); // 重置数据，上限不变
        stream.append("新丁", 1d, 2d); // 3+1 超窗 → 裁剪
        assert stream.getCategoryCount() == 3 : "窗口上限持续生效于后续 append";
        assert stream.getCategories().equals(java.util.Arrays.asList("新乙", "新丙", "新丁"))
                : "重置后裁剪自新数据起算";
        assert stream.getSeries().get(0).getValue(2) == 1d && stream.getSeries().get(1).getValue(2) == 2d
                : "重置后 append 值入尾";
        // 斜齐防御：系列短于类目时裁剪，窗内越界位以空缺（NaN）补位，不假造 0 值
        ChartData skew = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
        skew.addSeries(new Series("S", 1d, 2d, 3d)); // 3 值对 4 类目（丁无值）
        skew.setWindowSize(2);
        assert skew.getCategoryCount() == 2 && skew.getSeries().get(0).size() == 2 : "斜齐裁剪尺寸";
        assert skew.getSeries().get(0).getValue(0) == 3d
                && Double.isNaN(skew.getSeries().get(0).getValue(1))
                : "斜齐裁剪应保留窗内最新值、越界位以空缺补位";
        System.out.println("ChartData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
