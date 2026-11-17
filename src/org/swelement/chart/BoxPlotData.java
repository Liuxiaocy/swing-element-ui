package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 箱线图数据集（可视化 V4 spec §6.1）：类目 → 五数（min/Q1/median/Q3/max）+ 异常点列表，
 * 风格镜像 {@link CandleData}。
 * <p>校验：五数须满足 min ≤ q1 ≤ median ≤ q3 ≤ max（违者 IllegalArgumentException）；
 * 数值参数逐一拒绝 NaN/±∞（消息含 "must be finite"，V5 T1 统一口径）；
 * 同类目重复 {@link #add} 抛 IllegalArgumentException；{@link #addOutlier} 类目未命中
 * 抛 IllegalArgumentException。样本压缩口 {@link #fromSamples}/{@link #addSampleGroup}
 * （W16-T4）：Tukey 四分位（hinges：奇数含中位/偶数排除中位的半数据集中位数）+
 * 1.5·IQR 自动异常点（栅栏外样本入 outliers、须尖取栅栏内极值），整组恰通知一次。
 * 极值 {@link #getMin()}/{@link #getMax()} 含异常点，空数据
 * 返回 0/0（found 标记模式，V3 T2 裁定先例，不用 ±MAX_VALUE 哨兵）。
 */
public final class BoxPlotData {

    /** 数据变更监听。 */
    public interface BoxPlotDataListener { void dataChanged(); }

    /** 单类目箱线不可变值对象：类目名 + 五数 + 异常点（不可变列表）。 */
    public static final class BoxItem {

        private final String category;
        private final double min;
        private final double q1;
        private final double median;
        private final double q3;
        private final double max;
        private final List<Double> outliers;

        BoxItem(String category, double min, double q1, double median, double q3, double max,
                List<Double> outliers) {
            this.category = category;
            this.min = min;
            this.q1 = q1;
            this.median = median;
            this.q3 = q3;
            this.max = max;
            this.outliers = new ArrayList<Double>(outliers); // 防御拷贝（不可变值对象）
        }

        /** 类目名（同类目在数据集中唯一）。 */
        public String getCategory() { return category; }

        /** 下须须尖（箱外正常下界，五数最小值）。 */
        public double getMin() { return min; }

        /** 下四分位数 Q1（箱体下沿，25% 分位）。 */
        public double getQ1() { return q1; }

        /** 中位数（箱内横线，50% 分位）。 */
        public double getMedian() { return median; }

        /** 上四分位数 Q3（箱体上沿，75% 分位）。 */
        public double getQ3() { return q3; }

        /** 上须须尖（箱外正常上界，五数最大值）。 */
        public double getMax() { return max; }

        /** 不可变视图。 */
        public List<Double> getOutliers() { return Collections.unmodifiableList(outliers); }
    }

    private final List<BoxItem> items = new ArrayList<BoxItem>();
    private final java.util.Set<String> categories = new java.util.HashSet<String>();   // 查重索引（与 items 同步）
    private final List<BoxPlotDataListener> listeners = new ArrayList<BoxPlotDataListener>();

    /** 创建空数据集（无类目、无监听）。 */
    public BoxPlotData() { }

    /** 类目数（含五数相等与已挂异常点的类目）。 */
    public int size() { return items.size(); }

    /** 越界抛 IndexOutOfBoundsException。 */
    public BoxItem getItem(int i) { return items.get(i); }

    /** 不可变视图（按 add 顺序）。 */
    public List<String> getCategories() {
        List<String> cats = new ArrayList<String>(items.size());
        for (BoxItem it : items) cats.add(it.getCategory());
        return Collections.unmodifiableList(cats);
    }

    /** V5 T1：数值参数拒绝 NaN/±∞（消息统一含 must be finite；NaN 会让五数比较恒 false 静默漏过）。 */
    private static void requireFinite(String name, double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException(
                name + " must be finite: " + v);
    }

    /**
     * 加入一个类目的五数：数值参数逐一拒绝 NaN/±∞；min ≤ q1 ≤ median ≤ q3 ≤ max 违者抛
     * IllegalArgumentException；同类目重复 add 抛 IllegalArgumentException；成功后自动通知。
     */
    public void add(String category, double min, double q1, double median, double q3, double max) {
        if (category == null) throw new IllegalArgumentException("category cannot be null");
        requireFinite("min", min);
        requireFinite("q1", q1);
        requireFinite("median", median);
        requireFinite("q3", q3);
        requireFinite("max", max);
        if (min > q1 || q1 > median || median > q3 || q3 > max) throw new IllegalArgumentException(
                "five-number summary must satisfy min <= q1 <= median <= q3 <= max: got "
                        + min + ", " + q1 + ", " + median + ", " + q3 + ", " + max);
        if (categories.contains(category)) throw new IllegalArgumentException(
                "duplicate category: " + category);   // HashSet 查重（批二十二性能清偿：原 O(n) 线性扫 → O(n²) 构建）
        items.add(new BoxItem(category, min, q1, median, q3, max,
                Collections.<Double>emptyList()));
        categories.add(category);
        fireChanged();
    }

    /** 异常点挂到已有类目（数值拒绝 NaN/±∞；类目未命中抛 IllegalArgumentException），成功后自动通知。 */
    public void addOutlier(String category, double value) {
        if (category == null) throw new IllegalArgumentException("category cannot be null");
        requireFinite("value", value);
        if (!attachOutliers(category, java.util.Collections.singletonList(value))) {
            throw new IllegalArgumentException("category not found: " + category);
        }
        fireChanged();
    }

    // ==================== 样本压缩入口（W16-T4：Tukey hinges + 1.5·IQR 自动异常点） ====================

    /**
     * 样本组工厂（W16-T4）：按 Tukey hinges 四分位 + 1.5·IQR 自动异常点把
     * {@code samples} 压缩为单类目五数箱线，装入<b>新建</b>数据集返回
     * （等价 {@code new BoxPlotData() + addSampleGroup}；压缩口径见
     * {@link #addSampleGroup(String, double[])}）。
     *
     * @param category 类目名（null 抛 IllegalArgumentException）
     * @param samples  样本数组（null/空抛 IllegalArgumentException；NaN/±∞ 抛 IllegalArgumentException）
     * @return 含该单组的新数据集
     */
    public static BoxPlotData fromSamples(String category, double[] samples) {
        BoxPlotData d = new BoxPlotData();
        d.addSampleGroup(category, samples);
        return d;
    }

    /**
     * 样本组压缩入箱（W16-T4）：对样本（防御拷贝后）<b>升序排序</b>，按
     * <b>Tukey 四分位（hinges，口径 javadoc 写死）</b>求 Q1/median/Q3——
     * <ul>
     *   <li>median = 全体中位数（偶数 n 取中间两值均值）；</li>
     *   <li>奇数 n：中位数<b>归入两半</b>（下半 = s[0..n/2]、上半 = s[n/2..n−1]，共享中位
     *       槽位），Q1/Q3 = 各半的中位数；</li>
     *   <li>偶数 n：对半切分（各 n/2 个，排除中位歧义），Q1/Q3 = 各半的中位数。</li>
     * </ul>
     * <b>1.5·IQR 自动异常点</b>：IQR = Q3 − Q1；样本值低于 Q1 − 1.5·IQR 或高于
     * Q3 + 1.5·IQR 者进 outliers（按样本升序）；五数 min/max 取<b>栅栏内（非异常）样本</b>
     * 的极值（经典箱线须尖口径——原始 min/max 为异常点时不作须尖）。
     * <p>整组<b>恰通知一次</b>（异常点随五数一并入箱，不走 {@link #addOutlier} 逐点通知）；
     * min ≤ q1 ≤ median ≤ q3 ≤ max 恒成立（铰链侧翼样本恒在栅栏内——栅栏距 Q1/Q3 恒
     * 1.5·IQR ≥ 侧翼间距，数学保证），故复用 {@link #add(String, double, double, double, double, double)
     * add} 全套校验不会误拒。校验：category null / samples null·空 抛 IllegalArgumentException；
     * 样本逐一拒绝 NaN/±∞（消息含 "must be finite"，对齐 add 既有校验）；同类目重复抛
     * IllegalArgumentException。
     *
     * @param category 类目名（同类目在数据集中唯一）
     * @param samples  样本数组（≥1 个有限值）
     * @throws IllegalArgumentException 类目 null/重复、samples null/空、样本含 NaN/±∞
     */
    public void addSampleGroup(String category, double[] samples) {
        if (category == null) throw new IllegalArgumentException("category cannot be null");
        if (samples == null || samples.length == 0) {
            throw new IllegalArgumentException("samples cannot be null or empty");
        }
        double[] s = samples.clone();
        java.util.Arrays.sort(s);
        for (double v : s) requireFinite("sample", v);
        int n = s.length;
        double median = (n % 2 == 1) ? s[n / 2] : (s[n / 2 - 1] + s[n / 2]) / 2d;
        double q1, q3;
        if (n % 2 == 1) {
            int m = n / 2;                          // 中位下标：两半共享 s[m]（奇数含中位）
            q1 = medianOf(s, 0, m);                 // 下半 s[0..m]
            q3 = medianOf(s, m, n - 1);             // 上半 s[m..n-1]
        } else {
            q1 = medianOf(s, 0, n / 2 - 1);         // 下半 s[0..n/2-1]
            q3 = medianOf(s, n / 2, n - 1);         // 上半 s[n/2..n-1]
        }
        double iqr = q3 - q1;
        double loFence = q1 - 1.5 * iqr, hiFence = q3 + 1.5 * iqr;
        List<Double> outliers = new ArrayList<Double>();
        double min = Double.NaN, max = Double.NaN;
        for (double v : s) {
            if (v < loFence || v > hiFence) {
                outliers.add(v);                    // 1.5·IQR 栅栏外 → 异常点（s 升序故天然升序）
            } else {
                if (Double.isNaN(min)) min = v;     // 首个栅栏内样本 = 须尖 min
                max = v;                            // 末个栅栏内样本 = 须尖 max
            }
        }
        add(category, min, q1, median, q3, max);    // 复用全套校验（五数序恒成立，见方法注释）
        if (!outliers.isEmpty()) attachOutliers(category, outliers);   // 随五数一并入箱、不补发通知
    }

    /**
     * 升序数组闭区间 [from, to] 的中位数（Tukey hinges 求半中位用；内部）。
     */
    private static double medianOf(double[] s, int from, int to) {
        int len = to - from + 1;
        int mid = from + len / 2;
        return len % 2 == 1 ? s[mid] : (s[mid - 1] + s[mid]) / 2d;
    }

    /**
     * 异常点批量挂载（挂载本身不发通知——通知由调用方负责：addOutlier 单点口挂后补发、
     * addSampleGroup 随 add 一并入箱不再补发；内部）。
     * BoxItem 不可变值对象：以携带合并后异常点列表的新实例替换（原位替换，其余不动）。
     *
     * @return 类目命中并已挂载 true；类目未命中 false（调用方决定是否抛 IAE）
     */
    private boolean attachOutliers(String category, List<Double> appended) {
        for (int i = 0; i < items.size(); i++) {
            BoxItem it = items.get(i);
            if (it.getCategory().equals(category)) {
                List<Double> merged = new ArrayList<Double>(it.getOutliers());
                merged.addAll(appended);
                items.set(i, new BoxItem(category, it.getMin(), it.getQ1(), it.getMedian(),
                        it.getQ3(), it.getMax(), merged));
                return true;
            }
        }
        return false;
    }

    /** 全部类目的最小值（含异常点）；空数据返回 0（found 标记模式）。 */
    public double getMin() { return extreme(true); }

    /** 全部类目的最大值（含异常点）；空数据返回 0（found 标记模式）。 */
    public double getMax() { return extreme(false); }

    /** found 标记模式求极值（V3 T2 裁定先例）：空数据返回 0，±MAX_VALUE 为合法极值。 */
    private double extreme(boolean min) {
        double best = 0d;
        boolean found = false;
        for (BoxItem it : items) {
            double v = min ? it.getMin() : it.getMax();
            best = !found ? v : (min ? Math.min(best, v) : Math.max(best, v));
            found = true;
            for (double o : it.getOutliers()) best = min ? Math.min(best, o) : Math.max(best, o);
        }
        return found ? best : 0d;
    }

    /** 注册数据变更监听（add/addOutlier 成功后回调；同一监听可重复注册，回调多次）。 */
    public void addListener(BoxPlotDataListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(BoxPlotDataListener l) { listeners.remove(l); }

    private void fireChanged() {
        for (BoxPlotDataListener l : new ArrayList<BoxPlotDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // BoxPlotData：五数校验/重复类目/异常点挂载/值域/监听
        BoxPlotData d = new BoxPlotData();
        final int[] fired = {0};
        d.addListener(new BoxPlotData.BoxPlotDataListener() { public void dataChanged() { fired[0]++; } });
        d.add("甲", 5, 8, 10, 13, 16);
        d.add("乙", 6, 9, 11, 14, 17);
        assert d.size() == 2 && fired[0] == 2 : "add 应通知";
        assert d.getCategories().equals(java.util.Arrays.asList("甲", "乙")) : "类目序";
        BoxPlotData.BoxItem it0 = d.getItem(0);
        assert it0.getCategory().equals("甲") && it0.getMin() == 5d && it0.getQ1() == 8d
                && it0.getMedian() == 10d && it0.getQ3() == 13d && it0.getMax() == 16d : "五数读回";
        assert d.getMin() == 5d && d.getMax() == 17d : "值域（未挂异常点时取五数极值）";
        // 异常点：命中挂载 + 计入全域极值；未命中类目 IAE
        d.addOutlier("甲", 3d);
        d.addOutlier("甲", 19d);
        assert fired[0] == 4 : "addOutlier 应通知";
        assert d.getItem(0).getOutliers().equals(java.util.Arrays.asList(3d, 19d)) : "异常点读回";
        assert d.getMin() == 3d && d.getMax() == 19d : "值域应含异常点";
        boolean threw = false;
        try { d.addOutlier("丙", 99d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "异常点类目未命中应抛 IAE";
        assert fired[0] == 4 : "失败的 addOutlier 不应通知";
        // 乱序五数 IAE（四个方向逐一）
        threw = false;
        try { d.add("丙", 8, 5, 10, 13, 16); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min > q1 应抛 IAE";
        threw = false;
        try { d.add("丙", 5, 10, 8, 13, 16); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "q1 > median 应抛 IAE";
        threw = false;
        try { d.add("丙", 5, 8, 13, 10, 16); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "median > q3 应抛 IAE";
        threw = false;
        try { d.add("丙", 5, 8, 10, 16, 13); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "q3 > max 应抛 IAE";
        // 同类目重复 add IAE（含前面失败用例未污染：丙 仍未加入）
        threw = false;
        try { d.add("甲", 1, 2, 3, 4, 5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "同类目重复 add 应抛 IAE";
        assert d.size() == 2 : "失败 add 不应改变数据";
        // null 类目
        threw = false;
        try { d.add(null, 1, 2, 3, 4, 5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "add(null) 应抛 IAE";
        threw = false;
        try { d.addOutlier(null, 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addOutlier(null) 应抛 IAE";
        // 边界合法：五数相等（退化箱）
        d.add("丁", 7, 7, 7, 7, 7);
        assert d.size() == 3 && fired[0] == 5 : "五数相等应合法";
        assert d.getMin() == 3d && d.getMax() == 19d : "退化箱不影响全域极值";
        // 不可变视图：categories / outliers
        List<String> cats = d.getCategories();
        threw = false;
        try { cats.add("戊"); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getCategories 应为不可变视图";
        List<Double> outs = d.getItem(0).getOutliers();
        threw = false;
        try { outs.add(42d); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getOutliers 应为不可变视图";
        // getItem 越界
        threw = false;
        try { d.getItem(3); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "getItem 越界应抛 IndexOutOfBoundsException";
        // removeListener 后不再通知（独立数据集：仅 l 的回调改 fired，T3 先例）
        BoxPlotData d3 = new BoxPlotData();
        BoxPlotData.BoxPlotDataListener l = new BoxPlotData.BoxPlotDataListener() {
            /** 自检监听：以 100 为步进计数，与主监听（步进 1）区分注销效果。 */
            public void dataChanged() { fired[0] += 100; }
        };
        d3.addListener(l);
        d3.add("甲", 1, 2, 3, 4, 5);
        assert fired[0] == 105 : "addListener 生效, got " + fired[0];
        d3.removeListener(l);
        d3.addOutlier("甲", 6d);
        assert fired[0] == 105 : "removeListener 生效, got " + fired[0];
        // 空数据值域 0/0（found 标记模式）
        BoxPlotData empty = new BoxPlotData();
        assert empty.getMin() == 0d && empty.getMax() == 0d : "空数据值域 0/0";
        // V5 T1：NaN/∞ 统一拒绝（add 六参逐一 + addOutlier，消息含 must be finite）
        BoxPlotData fin = new BoxPlotData();
        fin.add("甲", 1, 2, 3, 4, 5);
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        String[] names = {"min", "q1", "median", "q3", "max"};
        for (double bad : bads) {
            for (int p = 0; p < 5; p++) {
                threw = false;
                try {
                    double[] f = {1, 2, 3, 4, 5};
                    f[p] = bad;
                    fin.add("bad", f[0], f[1], f[2], f[3], f[4]);
                } catch (IllegalArgumentException e) {
                    threw = e.getMessage().contains("must be finite");
                }
                assert threw : names[p] + " 非有限值应抛 must be finite, got " + bad;
            }
            threw = false;
            try { fin.addOutlier("甲", bad); } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "addOutlier 非有限值应抛 must be finite, got " + bad;
        }
        assert fin.size() == 1 && fin.getItem(0).getOutliers().isEmpty()
                : "非法输入不应改变数据/挂载异常点";
        // W16-T4：fromSamples Tukey 四分位（hinges：奇数含中位/偶数排除中位的半数据集中位数）
        // + 1.5·IQR 自动异常点（低于 Q1−1.5·IQR 或高于 Q3+1.5·IQR 进 outliers；须尖=栅栏内极值）
        // 奇数 n=5：1,2,3,4,100 → median 3；下半 {1,2,3}（含中位）→ Q1=2；上半 {3,4,100} → Q3=4；
        // IQR=2 → 栅栏 [−1,5] → 100 异常点；须尖 = 非异常极值 1/4
        BoxPlotData ts = BoxPlotData.fromSamples("甲", new double[]{3, 1, 4, 2, 100});
        BoxPlotData.BoxItem ti = ts.getItem(0);
        assert ti.getMin() == 1d && ti.getQ1() == 2d && ti.getMedian() == 3d
                && ti.getQ3() == 4d && ti.getMax() == 4d
                : "Tukey hinges 五数（奇数含中位）, got " + ti.getMin() + "/" + ti.getQ1() + "/"
                + ti.getMedian() + "/" + ti.getQ3() + "/" + ti.getMax();
        assert ti.getOutliers().equals(java.util.Arrays.asList(100d))
                : "上须外异常点, got " + ti.getOutliers();
        // 偶数 n=6：1,2,3,4,5,100 → median 3.5；下半 {1,2,3} → Q1=2；上半 {4,5,100} → Q3=5；
        // IQR=3 → 上栅栏 9.5 → 100 异常；须尖 max=5
        BoxPlotData te = BoxPlotData.fromSamples("乙", new double[]{5, 2, 4, 1, 100, 3});
        BoxPlotData.BoxItem ie = te.getItem(0);
        assert ie.getQ1() == 2d && ie.getMedian() == 3.5d && ie.getQ3() == 5d : "偶数对半（排除中位）铰链";
        assert ie.getMax() == 5d && ie.getOutliers().equals(java.util.Arrays.asList(100d))
                : "须尖 = 栅栏内极值（非原始 max）";
        // 下侧异常点：n=5 0,100..103 → Q1=100（下半 {0,100,101}）、Q3=102；栅栏 [97,105] → 0 异常
        BoxPlotData tl = BoxPlotData.fromSamples("丙", new double[]{101, 103, 100, 102, 0});
        assert tl.getItem(0).getMin() == 100d && tl.getItem(0).getQ1() == 100d
                && tl.getItem(0).getMedian() == 101d && tl.getItem(0).getQ3() == 102d
                && tl.getItem(0).getMax() == 103d : "下侧栅栏口径五数";
        assert tl.getItem(0).getOutliers().equals(java.util.Arrays.asList(0d)) : "下侧异常点";
        // 双侧异常点升序 + 一次通知（异常点随五数一并入——不走 addOutlier 多次通知）
        final int[] firedS = {0};
        BoxPlotData tb = new BoxPlotData();
        tb.addListener(new BoxPlotData.BoxPlotDataListener() { public void dataChanged() { firedS[0]++; } });
        tb.addSampleGroup("丁", new double[]{0, 10, 11, 12, 13, 100});
        BoxPlotData.BoxItem ib = tb.getItem(0);
        assert ib.getQ1() == 10d && ib.getMedian() == 11.5d && ib.getQ3() == 13d : "n=6 铰链";
        assert ib.getMin() == 10d && ib.getMax() == 13d : "须尖 = 栅栏内极值 10/13";
        assert ib.getOutliers().equals(java.util.Arrays.asList(0d, 100d))
                : "双侧异常点按样本升序, got " + ib.getOutliers();
        assert firedS[0] == 1 : "addSampleGroup 应恰通知一次（异常点一并入）, got " + firedS[0];
        assert tb.getMin() == 0d && tb.getMax() == 100d : "全域极值含异常点";
        // IAE 家族：null 类目 / null·空 samples / NaN/±∞ / 重复类目——失败不落库不通知
        threw = false;
        try { tb.addSampleGroup(null, new double[]{1}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 类目应 IAE";
        threw = false;
        try { tb.addSampleGroup("戊", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null samples 应 IAE";
        threw = false;
        try { tb.addSampleGroup("戊", new double[0]); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空 samples 应 IAE";
        threw = false;
        try { tb.addSampleGroup("戊", new double[]{1, Double.NaN, 2}); } catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("must be finite");
        }
        assert threw : "NaN 样本应 must be finite（对齐 add 既有校验）";
        threw = false;
        try { tb.addSampleGroup("戊", new double[]{1, Double.POSITIVE_INFINITY, 2}); } catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("must be finite");
        }
        assert threw : "∞ 样本应 must be finite";
        threw = false;
        try { tb.addSampleGroup("丁", new double[]{1, 2, 3}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复类目应 IAE";
        assert tb.size() == 1 && firedS[0] == 1 : "失败 addSampleGroup 不落库不通知";
        // fromSamples 工厂：新实例单组
        BoxPlotData tf = BoxPlotData.fromSamples("工厂", new double[]{1, 2, 3, 4, 5});
        assert tf.size() == 1 && "工厂".equals(tf.getItem(0).getCategory())
                && tf.getItem(0).getOutliers().isEmpty() : "fromSamples 新实例单组";
        System.out.println("BoxPlotData self-check OK");
    }

    /** 自检入口：五数校验/异常点挂载/值域口径/监听注销/NaN 拒绝等全量断言。 */
    public static void main(String[] args) { selfCheck(); }
}
