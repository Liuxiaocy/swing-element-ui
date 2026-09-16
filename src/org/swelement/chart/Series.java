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

    public Series(String name, double... values) {
        this(name, toList(values));
    }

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

    public String getName() { return name; }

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

    public int size() { return values.size(); }

    public void setValues(double... values) {
        this.values.clear();
        for (double v : values) this.values.add(v);
    }

    /** 单点赋值；v 传 null 表示空缺。越界抛 IndexOutOfBoundsException。 */
    public void setValue(int i, Double v) { values.set(i, v); }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) { this.visible = visible; }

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

    public static void main(String[] args) { selfCheck(); }
}
