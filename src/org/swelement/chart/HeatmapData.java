package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 热力图数据（V3 spec §5.1）：行名 × 列名 + 值矩阵。元素 null = 空格（不画不命中）。
 * 构造时深拷贝 values；全空格时 getMin/getMax 返回 0/0。
 */
public final class HeatmapData {

    private final List<String> rowNames;
    private final List<String> colNames;
    private final double[][] values;

    public HeatmapData(List<String> rowNames, List<String> colNames, double[][] values) {
        if (rowNames == null || rowNames.isEmpty()) {
            throw new IllegalArgumentException("rowNames cannot be null or empty");
        }
        if (colNames == null || colNames.isEmpty()) {
            throw new IllegalArgumentException("colNames cannot be null or empty");
        }
        if (values == null || values.length != rowNames.size()
                || (values.length > 0 && values[0].length != colNames.size())) {
            throw new IllegalArgumentException("values must be rows x cols: "
                    + rowNames.size() + "x" + colNames.size());
        }
        this.rowNames = new ArrayList<String>(rowNames);
        this.colNames = new ArrayList<String>(colNames);
        this.values = new double[values.length][];
        for (int i = 0; i < values.length; i++) this.values[i] = values[i].clone();
    }

    public List<String> getRowNames() { return Collections.unmodifiableList(rowNames); }

    public List<String> getColNames() { return Collections.unmodifiableList(colNames); }

    public int getRowCount() { return rowNames.size(); }

    public int getColCount() { return colNames.size(); }

    /** 深拷贝值矩阵。 */
    public double[][] getValues() {
        double[][] out = new double[values.length][];
        for (int i = 0; i < values.length; i++) out[i] = values[i].clone();
        return out;
    }

    /** null = 空格。越界抛 IndexOutOfBoundsException。 */
    public Double getValue(int row, int col) {
        double v = values[row][col];
        return Double.isNaN(v) ? null : v;
    }

    /** 非空格值极值（全空格 0/0）。 */
    public double getMin() { return extreme(true); }

    public double getMax() { return extreme(false); }

    private double extreme(boolean min) {
        double best = min ? Double.MAX_VALUE : -Double.MAX_VALUE;
        for (double[] row : values)
            for (double v : row) {
                if (Double.isNaN(v)) continue;
                best = min ? Math.min(best, v) : Math.max(best, v);
            }
        return best == Double.MAX_VALUE || best == -Double.MAX_VALUE ? 0d : best;
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        double[][] vals = {
                {1d, Double.NaN, 3d},
                {0d, 5d, 2d}
        };
        HeatmapData d = new HeatmapData(
                java.util.Arrays.asList("行一", "行二"),
                java.util.Arrays.asList("列一", "列二", "列三"), vals);
        assert d.getRowCount() == 2 && d.getColCount() == 3 : "尺寸";
        assert d.getValue(0, 1) == null : "NaN = 空格";
        assert d.getValue(1, 1) == 5d : "取值";
        boolean threw = false;
        try { d.getValue(2, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "越界应抛异常";
        assert d.getMin() == 0d && d.getMax() == 5d : "极值（忽略空格）";
        // 深拷贝
        double[][] copy = d.getValues();
        copy[0][0] = 99d;
        assert d.getValue(0, 0) == 1d : "getValues 应深拷贝";
        vals[1][1] = 50d;
        assert d.getValue(1, 1) == 5d : "构造应拷贝入参";
        // 不可变视图
        java.util.List<String> view = d.getRowNames();
        threw = false;
        try { view.add("X"); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "行列名应不可变视图";
        // 参数校验
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("只读"), null, vals); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 列名应抛异常";
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("行一"), java.util.Arrays.asList("列一"), vals); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "尺寸不符应抛异常";
        // 全空格极值
        HeatmapData empty = new HeatmapData(
                java.util.Arrays.asList("r"), java.util.Arrays.asList("c"),
                new double[][]{{Double.NaN}});
        assert empty.getMin() == 0d && empty.getMax() == 0d : "全空格极值 0/0";
        System.out.println("HeatmapData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
