package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 热力图数据（V3 spec §5.1）：行名 × 列名 + 值矩阵。元素 null = 空格（不画不命中）。
 * 构造时深拷贝 values；全空格时 getMin/getMax 返回 0/0。
 * <p>校验（V5 T1）：元素级 ±∞ 拒绝（IllegalArgumentException，消息含 "must be finite"）；
 * NaN 保留空格语义不拒绝（热力图特性，区别于其余模型）。
 */
public final class HeatmapData {

    private final List<String> rowNames;
    private final List<String> colNames;
    private final double[][] values;

    /**
     * 创建热力图数据（不可变值对象：行/列名防御拷贝 + 值矩阵深拷贝）。
     *
     * @param rowNames 行名（null/空 → IllegalArgumentException）
     * @param colNames 列名（null/空 → IllegalArgumentException）
     * @param values   值矩阵，须为 rows×cols（null 行/锯齿行/尺寸不符 → IllegalArgumentException）；
     *                 元素 ±∞ 拒绝（NaN 保留 = 空格语义）
     */
    public HeatmapData(List<String> rowNames, List<String> colNames, double[][] values) {
        if (rowNames == null || rowNames.isEmpty()) {
            throw new IllegalArgumentException("rowNames cannot be null or empty");
        }
        if (colNames == null || colNames.isEmpty()) {
            throw new IllegalArgumentException("colNames cannot be null or empty");
        }
        if (values == null || values.length != rowNames.size()) {
            throw new IllegalArgumentException("values must be rows x cols: "
                    + rowNames.size() + "x" + colNames.size());
        }
        for (double[] row : values) {
            if (row == null || row.length != colNames.size()) {
                throw new IllegalArgumentException("values must be rows x cols: "
                        + rowNames.size() + "x" + colNames.size());
            }
            // V5 T1：元素级 ±∞ 拒绝（NaN 保留空格语义，不在此列）
            for (double v : row) {
                if (Double.isInfinite(v)) throw new IllegalArgumentException(
                        "value must be finite: " + v);
            }
        }
        this.rowNames = new ArrayList<String>(rowNames);
        this.colNames = new ArrayList<String>(colNames);
        this.values = new double[values.length][];
        for (int i = 0; i < values.length; i++) this.values[i] = values[i].clone();
    }

    /** 行名列表（不可变视图，与构造同序）。 */
    public List<String> getRowNames() { return Collections.unmodifiableList(rowNames); }

    /** 列名列表（不可变视图，与构造同序）。 */
    public List<String> getColNames() { return Collections.unmodifiableList(colNames); }

    /** 行数。 */
    public int getRowCount() { return rowNames.size(); }

    /** 列数。 */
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

    /** 非空格值的最大值；全空格返回 0（与 {@link #getMin()} 同口径）。 */
    public double getMax() { return extreme(false); }

    private double extreme(boolean min) {
        double best = 0d;
        boolean found = false;
        for (double[] row : values)
            for (double v : row) {
                if (Double.isNaN(v)) continue;
                best = !found ? v : (min ? Math.min(best, v) : Math.max(best, v));
                found = true;
            }
        return found ? best : 0d;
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
        // 哨兵边界：真实值恰为 ±Double.MAX_VALUE 应作为合法极值返回（而非误判全空 0）
        HeatmapData ext = new HeatmapData(
                java.util.Arrays.asList("r1", "r2"), java.util.Arrays.asList("c1", "c2"),
                new double[][]{{Double.MAX_VALUE, Double.NaN}, {1d, -Double.MAX_VALUE}});
        assert ext.getMax() == Double.MAX_VALUE : "MAX_VALUE 应为合法最大值";
        assert ext.getMin() == -Double.MAX_VALUE : "-MAX_VALUE 应为合法最小值";
        // null 行 / 锯齿行应在构造期抛 IAE
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("r1", "r2"),
                java.util.Arrays.asList("c1", "c2"),
                new double[][]{{1d, 2d}, null}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 行应抛异常";
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("r1", "r2"),
                java.util.Arrays.asList("c1", "c2"),
                new double[][]{{1d, 2d}, {3d}}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "锯齿行应抛异常";
        // 全空格极值
        HeatmapData empty = new HeatmapData(
                java.util.Arrays.asList("r"), java.util.Arrays.asList("c"),
                new double[][]{{Double.NaN}});
        assert empty.getMin() == 0d && empty.getMax() == 0d : "全空格极值 0/0";
        // V5 T1：元素级 ±∞ 拒绝（消息含 must be finite）；NaN 仍为空格语义不拒绝
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("r1"), java.util.Arrays.asList("c1", "c2"),
                new double[][]{{1d, Double.POSITIVE_INFINITY}}); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
        assert threw : "元素级 +∞ 应抛 must be finite";
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("r1"), java.util.Arrays.asList("c1", "c2"),
                new double[][]{{1d, Double.NEGATIVE_INFINITY}}); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
        assert threw : "元素级 -∞ 应抛 must be finite";
        HeatmapData nanKept = new HeatmapData(
                java.util.Arrays.asList("r1"), java.util.Arrays.asList("c1", "c2"),
                new double[][]{{1d, Double.NaN}});
        assert nanKept.getValue(0, 1) == null : "NaN 仍应为空格语义（不拒绝）";
        System.out.println("HeatmapData self-check OK");
    }

    /** 自检入口：空格语义/深拷贝/尺寸与 ±∞ 校验/极值哨兵边界等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
