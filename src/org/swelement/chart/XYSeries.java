package org.swelement.chart;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * XY 点集系列（V2 spec §6.1）：名称 + 点集 + 可见性 + 可选覆盖色。
 * 每点 {@code double[]{x, y}} 或 {@code double[]{x, y, size}}（气泡维度），
 * 其他长度抛 IllegalArgumentException。与 V1 Series 同构（镜像风格）。
 */
public final class XYSeries {

    private String name;
    private final List<double[]> points;
    private boolean visible = true;
    private Color overrideColor;

    public XYSeries(String name, double[]... points) {
        this(name, toList(points));
    }

    public XYSeries(String name, List<double[]> points) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
        this.points = new ArrayList<double[]>();
        if (points != null) for (double[] p : points) addPoint(p);
    }

    private static List<double[]> toList(double[][] arr) {
        List<double[]> l = new ArrayList<double[]>();
        if (arr != null) for (double[] p : arr) l.add(p);
        return l;
    }

    private void addPoint(double[] p) {
        if (p == null || (p.length != 2 && p.length != 3)) {
            throw new IllegalArgumentException(
                    "point must be {x,y} or {x,y,size}: length=" + (p == null ? -1 : p.length));
        }
        points.add(p.clone());
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
    }

    /** 不可变视图；元素为内部数组的活引用，需拷贝用 {@link #getPoint(int)}。 */
    public List<double[]> getPoints() { return Collections.unmodifiableList(points); }

    public int size() { return points.size(); }

    /** 返回第 i 点的拷贝。越界抛 IndexOutOfBoundsException。 */
    public double[] getPoint(int i) { return points.get(i).clone(); }

    public void setPoints(double[]... points) {
        this.points.clear();
        if (points != null) for (double[] p : points) addPoint(p);
    }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) { this.visible = visible; }

    public Color getOverrideColor() { return overrideColor; }

    /** null = 使用色板色。 */
    public void setOverrideColor(Color overrideColor) { this.overrideColor = overrideColor; }

    // ==================== 自检 ====================

    static void selfCheck() {
        XYSeries s = new XYSeries("A", new double[]{1, 2}, new double[]{3, 4, 10});
        assert s.getName().equals("A") : "name 读写";
        assert s.size() == 2 : "点数";
        double[] p0 = s.getPoint(0);
        assert p0.length == 2 && p0[0] == 1d && p0[1] == 2d : "两元点";
        double[] p1 = s.getPoint(1);
        assert p1.length == 3 && p1[2] == 10d : "三元点（size 维）";
        // 拷贝隔离：改返回值不影响内部
        p0[0] = 99d;
        assert s.getPoint(0)[0] == 1d : "getPoint 应返回拷贝";
        // List 构造拷贝入参
        java.util.List<double[]> external = new java.util.ArrayList<double[]>();
        external.add(new double[]{5, 6});
        XYSeries s2 = new XYSeries("B", external);
        external.add(new double[]{7, 8});
        assert s2.size() == 1 : "List 构造应拷贝";
        // 非法点长度
        boolean threw = false;
        try { new XYSeries("C", new double[]{1}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "点长度 1 应抛异常";
        threw = false;
        try { new XYSeries("C", new double[]{1, 2, 3, 4}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "点长度 4 应抛异常";
        threw = false;
        try { new XYSeries(null, new double[]{1, 2}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "name null 应抛异常";
        // setPoints 重置 + 不可变视图
        s.setPoints(new double[]{9, 9});
        assert s.size() == 1 && s.getPoint(0)[0] == 9d : "setPoints 重置";
        java.util.List<double[]> view = s.getPoints();
        threw = false;
        try { view.add(new double[]{1, 2}); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getPoints 应为不可变视图";
        // 可见性与覆盖色
        assert s.isVisible() : "默认可见";
        s.setVisible(false);
        assert !s.isVisible() : "setVisible 生效";
        assert s.getOverrideColor() == null : "默认无覆盖色";
        java.awt.Color c = new java.awt.Color(0x409EFF);
        s.setOverrideColor(c);
        assert s.getOverrideColor().equals(c) : "覆盖色读写";
        System.out.println("XYSeries self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
