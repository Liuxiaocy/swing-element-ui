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

    /**
     * 以变参点集创建系列。
     *
     * @param name   系列名（null → IllegalArgumentException）
     * @param points 点集（每个为 {x,y} 或 {x,y,size}，其他长度/null 点 → IllegalArgumentException）
     */
    public XYSeries(String name, double[]... points) {
        this(name, toList(points));
    }

    /**
     * 以点列表创建系列（内部逐点克隆拷贝，隔离外部修改）。
     *
     * @param name   系列名（null → IllegalArgumentException）
     * @param points 点列表（元素长度校验同变参构造；传 null 列表 = 空系列）
     */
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

    /** 不可变视图；元素为内部数组的活引用，需拷贝用 {@link #getPoint(int)}。 */
    public List<double[]> getPoints() { return Collections.unmodifiableList(points); }

    /** 点数。 */
    public int size() { return points.size(); }

    /** 返回第 i 点的拷贝。越界抛 IndexOutOfBoundsException。 */
    public double[] getPoint(int i) { return points.get(i).clone(); }

    /** 全量替换点集（清空后逐点克隆写入；非法长度 → IllegalArgumentException）。 */
    public void setPoints(double[]... points) {
        this.points.clear();
        if (points != null) for (double[] p : points) addPoint(p);
    }

    /** 是否可见（图例开关；不可见系列不参与绘制）。 */
    public boolean isVisible() { return visible; }

    /** 设置可见性（不触发通知，变更由 XYChartData 粗粒度口径统一）。 */
    public void setVisible(boolean visible) { this.visible = visible; }

    /** 覆盖色（null = 使用色板/主题色）。 */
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

    /** 自检入口：点长度校验/拷贝隔离/不可变视图/可见性与覆盖色读写等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
