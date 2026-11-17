package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * K 线数据集：类目 + Candle 列表 + 变更监听（可视化 V4 spec），风格镜像 {@link ChartData}。
 * <p>Candle 数不得超过类目数（每根 K 线对应一个类目），超出抛 IllegalArgumentException。
 * Candle 为不可变值对象，所有变更均经本类，故变更通知自动触发。
 * 极值 {@link #getMinLow()}/{@link #getMaxHigh()} 空数据返回 0/0
 * （found 标记模式，V3 T2 裁定先例，不用 ±MAX_VALUE 哨兵）。
 */
public final class CandleData {

    /** 数据变更监听。 */
    public interface CandleDataListener { void dataChanged(); }

    private final List<String> categories;
    private final List<Candle> candles = new ArrayList<Candle>();
    private final List<CandleDataListener> listeners = new ArrayList<CandleDataListener>();

    /**
     * 以类目列表创建数据集（每根 K 线对应一个类目，容量上限 = 类目数）。
     *
     * @param categories 类目列表（null → IllegalArgumentException；内部防御拷贝，隔离外部修改）
     */
    public CandleData(List<String> categories) {
        if (categories == null) throw new IllegalArgumentException("categories cannot be null");
        this.categories = new ArrayList<String>(categories);
    }

    /** 类目列表（不可变视图，与构造时同序）。 */
    public List<String> getCategories() { return Collections.unmodifiableList(categories); }

    /** 不可变视图。 */
    public List<Candle> getCandles() { return Collections.unmodifiableList(candles); }

    /** 已加入的 K 线根数（≤ 类目数）。 */
    public int size() { return candles.size(); }

    /** 越界抛 IndexOutOfBoundsException。 */
    public Candle get(int i) { return candles.get(i); }

    /** 超出类目数抛 IllegalArgumentException。 */
    public void add(Candle c) {
        if (c == null) throw new IllegalArgumentException("candle cannot be null");
        if (candles.size() >= categories.size()) throw new IllegalArgumentException(
                "candle count would exceed category count: candles=" + candles.size()
                        + " + 1 > categories=" + categories.size());
        candles.add(c);
        fireChanged();
    }

    /** 逐个 {@link #add(Candle)}（超容量时前面元素可能已加入，同 ChartData setCategories 语义）。 */
    public void addAll(List<Candle> candles) {
        if (candles == null) throw new IllegalArgumentException("candles cannot be null");
        for (Candle c : candles) add(c);
    }

    /**
     * 追加一根 K 线并同步追加一个自动类目名（滚动窗口口，W16-T4）。
     * <p><b>两列表长度耦合契约</b>：本方法使 candles 与 categories <b>同步各 +1</b>（每根
     * K 线恰对应本方法新增的类目，{@code candles ≤ categories} 不变式与逐根对应关系保持）；
     * {@link #removeOldest()} 为其逆操作（头部同步各 −1）。自动类目名 = {@code "K" + (追加前
     * 类目数 + 1)}（1 起序）。成功后恰通知一次（同 {@link #add(Candle)}）。
     *
     * @param c 新 K 线（null 抛 IllegalArgumentException，同 add）
     * @throws IllegalArgumentException c 为 null
     */
    public void append(Candle c) {
        if (c == null) throw new IllegalArgumentException("candle cannot be null");
        candles.add(c);
        categories.add("K" + (categories.size() + 1));   // 追加前类目数 + 1 = 1 起序号
        fireChanged();
    }

    /**
     * 移除最旧一根 K 线并同步移除首个类目名（滚动窗口口，W16-T4；{@link #append(Candle)}
     * 的逆操作）。<b>两列表长度耦合契约</b>：candles 与 categories 头部<b>同步各 −1</b>
     * （首根 K 线与其类目一并滑出，尾部保留）。无 K 线时 no-op（类目不动、不通知）。
     */
    public void removeOldest() {
        if (candles.isEmpty()) return;
        candles.remove(0);
        categories.remove(0);
        fireChanged();
    }

    /** 注册数据变更监听（add/addAll 成功后回调；同一监听可重复注册，回调多次）。 */
    public void addListener(CandleDataListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(CandleDataListener l) { listeners.remove(l); }

    private void fireChanged() {
        for (CandleDataListener l : new ArrayList<CandleDataListener>(listeners)) l.dataChanged();
    }

    /** 全部 Candle 的最低 low；空数据返回 0（found 标记模式）。 */
    public double getMinLow() { return extreme(true); }

    /** 全部 Candle 的最高 high；空数据返回 0（found 标记模式）。 */
    public double getMaxHigh() { return extreme(false); }

    /** found 标记模式求极值（V3 T2 裁定先例）：空数据返回 0，±MAX_VALUE 为合法极值。 */
    private double extreme(boolean min) {
        double best = 0d;
        boolean found = false;
        for (Candle c : candles) {
            double v = min ? c.getLow() : c.getHigh();
            best = !found ? v : (min ? Math.min(best, v) : Math.max(best, v));
            found = true;
        }
        return found ? best : 0d;
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // CandleData：类目绑定/值域/监听
        CandleData d = new CandleData(java.util.Arrays.asList("周一", "周二", "周三"));
        final int[] fired = {0};
        d.addListener(new CandleData.CandleDataListener() { public void dataChanged() { fired[0]++; } });
        d.add(new Candle(10, 15, 9, 14));
        d.add(new Candle(14, 16, 12, 13));
        assert d.size() == 2 && fired[0] == 2 : "add 应通知";
        assert d.getMinLow() == 9d && d.getMaxHigh() == 16d : "值域";
        assert d.get(0).getOpen() == 10d && d.get(1).getClose() == 13d : "get(i)";
        assert d.getCategories().equals(java.util.Arrays.asList("周一", "周二", "周三")) : "类目内容";
        // 超容量前一根在容量内：add 应成功并通知，第二根抛 IAE
        boolean threw = false;
        try { d.add(new Candle(1, 2, 0, 2)); d.add(new Candle(1, 2, 0, 2)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "超出类目数应抛 IAE";
        assert d.size() == 3 : "容量内的 add 应保留";
        assert fired[0] == 3 : "仅成功 add 通知, got " + fired[0];
        List<Candle> view = d.getCandles();
        threw = false;
        try { view.add(new Candle(1, 2, 0, 2)); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getCandles 应为不可变视图";
        threw = false;
        try { d.add(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "add(null) 应抛异常";
        threw = false;
        try { new CandleData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "categories null 应抛异常";
        // List 构造应拷贝（隔离外部修改）
        List<String> cats = new ArrayList<String>(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
        CandleData d2 = new CandleData(cats);
        cats.clear();
        assert d2.getCategories().size() == 4 : "类目 List 构造应拷贝";
        d2.add(new Candle(1, 2, 0, 2));
        assert d2.getMinLow() == 0d && d2.getMaxHigh() == 2d : "单根值域";
        // removeListener 后不再通知
        CandleData.CandleDataListener l = new CandleData.CandleDataListener() { public void dataChanged() { fired[0] += 100; } };
        d2.addListener(l);
        d2.add(new Candle(2, 3, 1, 3));
        assert fired[0] == 103 : "addListener 生效, got " + fired[0];
        d2.removeListener(l);
        d2.add(new Candle(3, 4, 2, 4));
        assert fired[0] == 103 : "removeListener 生效, got " + fired[0];
        CandleData empty = new CandleData(java.util.Arrays.asList("甲"));
        assert empty.getMinLow() == 0d && empty.getMaxHigh() == 0d : "空数据值域 0/0";
        // W16-T4：append/removeOldest 类目同步契约（两列表长度耦合 javadoc 写死——
        // append 同步各 +1 / removeOldest 头部同步各 −1；初始构造类目数是基数）
        final int[] firedRoll = {0};
        CandleData roll = new CandleData(new ArrayList<String>(java.util.Arrays.asList("周一", "周二")));
        roll.addListener(new CandleData.CandleDataListener() { public void dataChanged() { firedRoll[0]++; } });
        roll.append(new Candle(1, 2, 0, 2));
        assert roll.size() == 1 && roll.getCategories().size() == 3
                : "append 后 candles +1/categories 同步 +1（2 基数 → 3）, got " + roll.size()
                + "/" + roll.getCategories().size();
        assert "K3".equals(roll.getCategories().get(2))
                : "append 自动类目名应为 1 起序 K3 且落在尾部, got " + roll.getCategories();
        assert firedRoll[0] == 1 : "append 应恰通知一次, got " + firedRoll[0];
        roll.append(new Candle(2, 3, 1, 3));
        assert roll.size() == 2 && roll.getCategories().size() == 4
                && "K4".equals(roll.getCategories().get(3)) : "append 长度耦合持续成立（2/4）";
        assert firedRoll[0] == 2 : "append 通知 ×2, got " + firedRoll[0];
        roll.removeOldest();
        assert roll.size() == 1 && roll.getCategories().size() == 3
                : "removeOldest 后 candles/categories 头部同步各 −1（2/4 → 1/3）";
        assert roll.get(0).getOpen() == 2d && "周二".equals(roll.getCategories().get(0))
                && "K4".equals(roll.getCategories().get(2))
                : "removeOldest 应移除首 K 线（周一）与首类目（尾部 K4 保留）, got " + roll.getCategories();
        assert firedRoll[0] == 3 : "removeOldest 应通知, got " + firedRoll[0];
        // 无 K 线 removeOldest no-op（类目不动、不通知）
        CandleData emptyRoll = new CandleData(java.util.Arrays.asList("甲"));
        emptyRoll.removeOldest();
        assert emptyRoll.size() == 0 && emptyRoll.getCategories().size() == 1
                : "无 K 线 removeOldest 应 no-op（类目不动）";
        // append(null) IAE（失败不落库不通知）
        threw = false;
        try { roll.append(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "append(null) 应抛 IAE";
        assert firedRoll[0] == 3 : "失败 append 不应通知";
        System.out.println("CandleData self-check OK");
    }

    /** 自检入口：容量上限/通知语义/不可变视图/值域口径等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
