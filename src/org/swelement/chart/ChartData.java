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
    /**
     * 数据代次（版本号）：每次 {@link #fireChanged()} 自增——所有变更入口
     * （setCategories/addSeries/append/setWindowSize 裁剪及手动 fireChanged）都经此
     * 通知链，消费方可据「版本未变」判定数据内容未变并复用绘制期缓存
     * （如 AstChart 的类目标签宽度缓存）。只读操作不递增。
     */
    private long version;

    /** 创建空数据集（无类目、无系列；可后续 {@link #setCategories} 补充）。 */
    public ChartData() { }

    /** 以初始类目创建数据集（等价于空构造 + {@link #setCategories}，触发一次通知）。 */
    public ChartData(List<String> categories) { setCategories(categories); }

    /**
     * 整体替换类目列表（{@link #fireChanged()} 通知一次）。
     *
     * @param categories 新类目列表（null → IllegalArgumentException）
     */
    public void setCategories(List<String> categories) {
        if (categories == null) throw new IllegalArgumentException("categories cannot be null");
        this.categories.clear();
        this.categories.addAll(categories);
        fireChanged();
    }

    /** 类目列表（不可变视图，按 setCategories/append 顺序）。 */
    public List<String> getCategories() { return Collections.unmodifiableList(categories); }

    /** 类目数（与系列值长度独立，斜齐由消费方对齐）。 */
    public int getCategoryCount() { return categories.size(); }

    /**
     * 追加一个系列到列表尾部并通知。
     *
     * @param s 系列（null → IllegalArgumentException）
     */
    public void addSeries(Series s) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        seriesList.add(s);
        fireChanged();
    }

    /** 移除系列（按引用相等；未命中无操作）并通知。 */
    public void removeSeries(Series s) {
        seriesList.remove(s);
        fireChanged();
    }

    /** 清空全部系列（类目保留）并通知。 */
    public void clearSeries() {
        seriesList.clear();
        fireChanged();
    }

    /** 系列列表（不可变视图，按 add 顺序）。 */
    public List<Series> getSeries() { return Collections.unmodifiableList(seriesList); }

    /** 系列数。 */
    public int getSeriesCount() { return seriesList.size(); }

    // ==================== 实时数据（滑动窗口追加） ====================

    /**
     * 追加一个采样点：类目名入 categories 尾部，values[i] 追加到第 i 系列
     * （values.length 必须等于系列数，否则 IAE 附值；无系列 → IAE 附值）。
     * 追加后超窗裁剪（见 {@link #setWindowSize(int)}）并 {@link #fireChanged()}
     * （恰好一次——既有监听链驱动图表 tween+repaint）。校验先于任何变更，
     * 失败的 append 不留下半截状态。
     * <p>实现（性能）：经 Series 包私有增量方法尾部追加 + 头部裁剪——不再对每系列
     * 全量重建（每次 append 曾为每系列 {@code new double[N+1]} + N+1 个新 Double +
     * ArrayList 整体重建，O(N) 分配）；null→NaN 空缺承载与全量重建逐元素等价
     * （Series.appendValue javadoc），由自检双路径比对门禁。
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
            seriesList.get(i).appendValue(values[i]); // 增量追加：overrideColor/visible 天然保留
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

    /** 超窗裁剪：移除最早 size−windowSize 个（categories 与各系列同步）；返回是否确有裁剪。
     *  斜齐防御：系列短于类目时越界位以 NaN（空缺）补位，不假造 0 值。
     *  实现（性能）：经 Series 包私有 trimWindow 头部移除 + NaN 补位，不整表重建。 */
    private boolean trimToWindow() {
        int n = categories.size();
        if (windowSize <= 0 || n <= windowSize) return false;
        int excess = n - windowSize;
        categories.subList(0, excess).clear();
        for (int i = 0; i < seriesList.size(); i++) {
            seriesList.get(i).trimWindow(excess, windowSize);
        }
        return true;
    }

    /** 按名查找，未命中返回 null。 */
    public Series getSeries(String name) {
        for (Series s : seriesList) if (s.getName().equals(name)) return s;
        return null;
    }

    /** 注册数据变更监听（粗粒度 dataChanged；同一监听可重复注册，回调多次）。 */
    public void addListener(ChartDataListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(ChartDataListener l) { listeners.remove(l); }

    /** 手动触发变更通知（Series 内部值被直接修改后由调用方调用）；每次通知数据代次 +1。 */
    public void fireChanged() {
        version++;
        for (ChartDataListener l : new ArrayList<ChartDataListener>(listeners)) l.dataChanged();
    }

    /** 数据代次：每次 {@link #fireChanged()} 自增；消费方以「代次未变」判定内容未变复用缓存。 */
    public long getVersion() { return version; }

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

        // ==== 版本号（数据代次，2026-09-29 性能批：绘制期缓存失效键）====
        ChartData ver = new ChartData(java.util.Arrays.asList("一", "二"));
        ver.addSeries(new Series("V", 1d, 2d));
        long v0 = ver.getVersion();
        ver.getCategoryCount(); // 只读不递增
        ver.getSeries();
        assert ver.getVersion() == v0 : "只读操作不应递增版本";
        ver.append("三", 3d); // 通知一次 → +1
        assert ver.getVersion() == v0 + 1 : "append 应递增版本一次, got "
                + (ver.getVersion() - v0);
        ver.setWindowSize(1); // 即时裁剪通知 → +1
        assert ver.getVersion() == v0 + 2 : "确有裁剪的 setWindowSize 应递增版本";
        ver.setWindowSize(1); // 无裁剪不通知 → 不递增
        assert ver.getVersion() == v0 + 2 : "无裁剪的 setWindowSize 不应递增版本";
        ver.fireChanged();
        assert ver.getVersion() == v0 + 3 : "手动 fireChanged 应递增版本";

        // ==== 增量 append 与全量重建逐元素等价（双路径比对：同起点各自 append/裁剪）====
        // 路径 A（现实现）：增量 appendValue/trimWindow；路径 B（oracle）：逐语句复刻
        // 修复前全量重建语义（null→NaN + setValues 整表替换）。含空缺（null）与斜齐
        // （系列短于类目）两个边界口径。
        java.util.List<Double> startA = java.util.Arrays.asList(1d, null, 3d);
        java.util.List<Double> startB = java.util.Arrays.asList(1d, null, 3d);
        Series sa = new Series("A", startA);
        Series sb = new Series("B", startB);
        ChartData da = new ChartData(java.util.Arrays.asList("c0", "c1", "c2"));
        ChartData db = new ChartData(java.util.Arrays.asList("c0", "c1", "c2"));
        da.addSeries(sa);
        db.addSeries(sb);
        da.setWindowSize(4);
        db.setWindowSize(4);
        for (int i = 0; i < 5; i++) {
            double val = 10d + i;
            da.append("n" + i, val); // A：增量路径
            // B：oracle——修复前 append 的全量重建逐语句复刻
            java.util.List<String> bcats = new java.util.ArrayList<String>(db.getCategories());
            bcats.add("n" + i);
            db.setCategories(bcats);
            double[] next = new double[sb.size() + 1];
            for (int k = 0; k < sb.size(); k++) {
                Double v = sb.getValue(k);
                next[k] = v == null ? Double.NaN : v;
            }
            next[sb.size()] = val;
            sb.setValues(next);
            if (bcats.size() > 4) { // oracle 裁剪（修复前 trimToWindow 逐语句复刻）
                int excess = bcats.size() - 4;
                db.setCategories(bcats.subList(excess, bcats.size()));
                double[] kept = new double[4];
                for (int k = 0; k < 4; k++) {
                    Double v = sb.getValue(excess + k);
                    kept[k] = v == null ? Double.NaN : v;
                }
                sb.setValues(kept);
            }
            assert da.getCategoryCount() == db.getCategoryCount()
                    : "增量/全量类目数应一致, i=" + i;
            assert da.getCategories().equals(db.getCategories())
                    : "增量/全量类目内容应一致, i=" + i;
            assert sa.size() == sb.size() : "增量/全量系列长度应一致, i=" + i + " got "
                    + sa.size() + "/" + sb.size();
            for (int k = 0; k < sb.size(); k++) {
                Double va = sa.getValue(k), vb = sb.getValue(k);
                boolean same = (va == null && vb == null)
                        || (va != null && vb != null
                            && (va.doubleValue() == vb.doubleValue()
                                || (Double.isNaN(va) && Double.isNaN(vb))));
                assert same : "增量/全量第 " + k + " 值应逐元素一致（null≡NaN 归一）, i=" + i
                        + " got " + va + " vs " + vb;
            }
        }
        // 斜齐增量裁剪：短系列经 setWindowSize 即时裁剪与全量重建口径一致（NaN 补位/截尾）
        ChartData sh1 = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
        Series shs1 = new Series("S", java.util.Arrays.asList(null, 2d, 3d));
        sh1.addSeries(shs1);
        sh1.setWindowSize(2);
        // oracle：修复前 trimToWindow 全量重建逐语句复刻（excess=2, window=2 → 取 [3, NaN]）
        Series shs2 = new Series("S", 3d, Double.NaN);
        assert sh1.getCategoryCount() == 2 && shs1.size() == shs2.size()
                : "斜齐增量/全量尺寸应一致, got cats=" + sh1.getCategoryCount()
                  + " s1=" + shs1.size() + " s2=" + shs2.size();
        for (int k = 0; k < shs2.size(); k++) {
            double va = shs1.getValue(k), vb = shs2.getValue(k);
            assert va == vb || (Double.isNaN(va) && Double.isNaN(vb))
                    : "斜齐增量/全量第 " + k + " 值应一致, got " + va + " vs " + vb;
        }
        System.out.println("ChartData self-check OK");
    }

    /** 自检入口：类目/系列变更通知、滑动窗口裁剪、增量与全量重建等价性等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
