package org.swelement.chart;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表数据系列：名称 + 值列表（null=空缺）+ 可见性 + 可选覆盖色（设计文档 §4.1）。
 */
public final class Series {

    private String name;
    private final List<Double> values;
    private boolean visible = true;
    private Color overrideColor;

    /**
     * 以变参数组创建系列。
     *
     * @param name   系列名（null → IllegalArgumentException）
     * @param values 值序列（可为空变参 = 空系列）
     */
    public Series(String name, double... values) {
        this(name, toList(values));
    }

    /**
     * 以值列表创建系列（内部拷贝入参，隔离外部修改）。
     *
     * @param name   系列名（null → IllegalArgumentException）
     * @param values 值列表（元素可为 null = 空缺；传 null 列表 = 空系列）
     */
    public Series(String name, List<Double> values) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
        this.values = new ArrayList<Double>();
        if (values != null) this.values.addAll(values);
    }

    private static List<Double> toList(double[] arr) {
        List<Double> l = new ArrayList<Double>(arr.length);
        for (double v : arr) l.add(v);
        return l;
    }

    /** 系列名（图例与按名查找用）。 */
    public String getName() { return name; }

    /**
     * 改系列名。
     *
     * @param name 新名（null → IllegalArgumentException）
     */
    public void setName(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
    }

    /** 不可变视图；元素可为 null（空缺）。 */
    public List<Double> getValues() { return Collections.unmodifiableList(values); }

    /** 越界返回 null（与空缺同语义）。 */
    public Double getValue(int i) {
        return (i >= 0 && i < values.size()) ? values.get(i) : null;
    }

    /** 值个数（含空缺）。 */
    public int size() { return values.size(); }

    /** 全量替换值序列（清空后按序写入；原有空缺收敛为 NaN 语义在增量路径维护）。 */
    public void setValues(double... values) {
        this.values.clear();
        for (double v : values) this.values.add(v);
    }

    /** 单点赋值；v 传 null 表示空缺。越界抛 IndexOutOfBoundsException。 */
    public void setValue(int i, Double v) { values.set(i, v); }

    // ==================== 增量维护（ChartData 实时 append 专用，包私有） ====================

    /**
     * 增量尾部追加单值：不重建列表、不重装箱既有值（原全量重建路径每次 append
     * {@code new double[N+1]} + N+1 个新 Double + ArrayList 整体重建 → O(N) 分配）。
     * 既有空缺（null）就地收敛为 NaN——与全量重建经 {@link #setValues(double...)} 的
     * null→NaN 语义<b>逐元素一致</b>（ChartData.append 原实现 :79-82 的既有语义）。
     */
    void appendValue(double v) {
        coalesceGaps();
        values.add(v);
    }

    /**
     * 增量窗口裁剪：移除最早 {@code drop} 个值，再不足 {@code targetLen} 以 NaN 补位、
     * 超出截尾——与原全量重建（取 [drop, drop+targetLen) 段、null→NaN、恰 targetLen 长）
     * 逐元素一致；既有空缺同收敛为 NaN。零分配于常态（列表仅移动元素）。
     */
    void trimWindow(int drop, int targetLen) {
        coalesceGaps();
        if (drop > 0 && values.size() > 0) {
            values.subList(0, Math.min(drop, values.size())).clear();
        }
        while (values.size() < targetLen) values.add(Double.NaN);
        while (values.size() > targetLen) values.remove(values.size() - 1);
    }

    /** 空缺收敛：null → NaN（绘制同语义；与 setValues 全量重建的承载口径逐元素一致）。 */
    private void coalesceGaps() {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) == null) values.set(i, Double.NaN);
        }
    }

    /** 是否可见（图例开关；不可见系列不参与绘制）。 */
    public boolean isVisible() { return visible; }

    /** 设置可见性（不触发通知，变更由 ChartData 粗粒度口径统一）。 */
    public void setVisible(boolean visible) { this.visible = visible; }

    /** 覆盖色（null = 使用色板/主题色）。 */
    public Color getOverrideColor() { return overrideColor; }

    /** null = 使用色板色。 */
    public void setOverrideColor(Color overrideColor) { this.overrideColor = overrideColor; }

    // ==================== 自检 ====================

    static void selfCheck() {
        Series s = new Series("销量", 120, 200, 150);
        assert s.getName().equals("销量") : "name 读写";
        assert s.size() == 3 : "变参构造长度";
        assert s.getValue(1) == 200d : "getValue";
        assert s.getValue(9) == null : "getValue 越界返 null";
        s.setValue(1, null); // 空缺语义
        assert s.getValue(1) == null : "setValue(null) 应可置空缺";
        s.setValue(1, 200d);
        s.setValues(1, 2, 3, 4);
        assert s.size() == 4 && s.getValue(3) == 4d : "setValues 重置长度";
        java.util.List<Double> vals = s.getValues();
        boolean threw = false;
        try { vals.add(9d); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getValues 应为不可变视图";
        threw = false;
        try { new Series(null, 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "name null 应抛异常";
        assert s.isVisible() : "默认可见";
        s.setVisible(false);
        assert !s.isVisible() : "setVisible 生效";
        assert s.getOverrideColor() == null : "默认无覆盖色";
        java.awt.Color c = new java.awt.Color(0x409EFF);
        s.setOverrideColor(c);
        assert s.getOverrideColor().equals(c) : "覆盖色读写";
        // List 构造：拷贝入参（外部改不影响内部）
        java.util.List<Double> external = new java.util.ArrayList<Double>();
        external.add(7d);
        Series s2 = new Series("B", external);
        external.add(8d);
        assert s2.size() == 1 : "List 构造应拷贝";
        System.out.println("Series self-check OK");
    }

    /** 自检入口：读写/空缺语义/不可变视图/构造拷贝等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
