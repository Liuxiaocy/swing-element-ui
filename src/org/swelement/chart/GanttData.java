package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 甘特数据（P2-B spec §2，WaferMapData/HeatmapData 范式）：资源行标签 × 每行甘特条列表。
 * <p>
 * 构造时防御拷贝：外层 {@code rows} 与每个行内 List 均拷贝为新 ArrayList
 * （{@link GanttBar} 自身 final 不可变，行内存引用即可）；getter 返回不可变视图。
 * {@link #setBar} 为唯一变更口（拖拽调度提交路径——整实例替换，不派发通知）。
 * 时间值允许任意 long（不校验"合理 epoch"，业务可建相对时间轴做单测）；
 * 无任何条时 {@link #getTimeMin()}/{@link #getTimeMax()} 返回 0/0（javadoc 注明）。
 * 类别注册表在组件层（chart/ 零 UI 依赖裁定，P2-A 同裁定）。
 */
public final class GanttData {

    private final List<String> rowLabels;
    private final List<List<GanttBar>> rows;

    /**
     * 构造甘特数据。
     *
     * @param rowLabels 资源行标签（元素可 null = 该行无标签）；构造时拷贝
     * @param rows      每行甘特条列表（行内条顺序即绘制顺序）；构造时逐行拷贝
     * @throws IllegalArgumentException 入参为 null、rowLabels 与 rows 尺寸不匹配（消息附两个行数）、
     *                                  某行为 null（消息附行号）
     */
    public GanttData(List<String> rowLabels, List<List<GanttBar>> rows) {
        if (rowLabels == null || rows == null) {
            throw new IllegalArgumentException("rowLabels and rows cannot be null");
        }
        if (rowLabels.size() != rows.size()) {
            throw new IllegalArgumentException("rowLabels size must match rows size: rowLabels="
                    + rowLabels.size() + " rows=" + rows.size());
        }
        this.rowLabels = new ArrayList<String>(rowLabels);
        this.rows = new ArrayList<List<GanttBar>>(rows.size());
        for (int r = 0; r < rows.size(); r++) {
            List<GanttBar> row = rows.get(r);
            if (row == null) {
                throw new IllegalArgumentException("row " + r + " cannot be null");
            }
            this.rows.add(new ArrayList<GanttBar>(row)); // 外层/行内 List 拷贝；GanttBar 不可变存引用
        }
    }

    /** 资源行数。 */
    public int getRowCount() { return rows.size(); }

    /**
     * 行标签；元素可 null（无标签行）。
     *
     * @throws IndexOutOfBoundsException r 越界（消息附 r/行数）
     */
    public String getRowLabel(int r) {
        if (r < 0 || r >= rows.size()) {
            throw new IndexOutOfBoundsException("row index out of bounds: r=" + r
                    + " (rows=" + rows.size() + ")");
        }
        return rowLabels.get(r);
    }

    /**
     * 行内条数。
     *
     * @throws IndexOutOfBoundsException r 越界（消息附 r/行数）
     */
    public int getBarCount(int r) {
        if (r < 0 || r >= rows.size()) {
            throw new IndexOutOfBoundsException("row index out of bounds: r=" + r
                    + " (rows=" + rows.size() + ")");
        }
        return rows.get(r).size();
    }

    /**
     * 取条。
     *
     * @throws IndexOutOfBoundsException r/b 越界（消息附 r/b/行数）
     */
    public GanttBar getBar(int r, int b) {
        if (r < 0 || r >= rows.size()) {
            throw new IndexOutOfBoundsException("row index out of bounds: r=" + r
                    + " (rows=" + rows.size() + ")");
        }
        List<GanttBar> row = rows.get(r);
        if (b < 0 || b >= row.size()) {
            throw new IndexOutOfBoundsException("bar index out of bounds: b=" + b
                    + " (bars=" + row.size() + " r=" + r + ")");
        }
        return row.get(b);
    }

    /** 行标签不可变视图。 */
    public List<String> getRowLabels() { return Collections.unmodifiableList(rowLabels); }

    /**
     * 替换行内条（AstGantt 拖拽调度提交路径）。{@link GanttBar} 不可变 → 整实例替换；
     * 不派发变更通知（数据层无监听机制——组件层提交后自行 repaint）。
     *
     * @param r   行号
     * @param b   行内条序号（绘制顺序位）
     * @param bar 新条；null → IllegalArgumentException
     * @throws IndexOutOfBoundsException r/b 越界（消息附 r/b/行内条数，getBar 同口径）
     */
    public void setBar(int r, int b, GanttBar bar) {
        if (bar == null) throw new IllegalArgumentException("bar cannot be null");
        if (r < 0 || r >= rows.size()) {
            throw new IndexOutOfBoundsException("row index out of bounds: r=" + r
                    + " (rows=" + rows.size() + ")");
        }
        List<GanttBar> row = rows.get(r);
        if (b < 0 || b >= row.size()) {
            throw new IndexOutOfBoundsException("bar index out of bounds: b=" + b
                    + " (bars=" + row.size() + " r=" + r + ")");
        }
        row.set(b, bar);
    }

    /**
     * 全部条起始时刻的最小值；无任何条时返回 0（spec §2：空数据极值 0/0）。
     */
    public long getTimeMin() { return extreme(true); }

    /**
     * 全部条结束时刻的最大值；无任何条时返回 0（spec §2：空数据极值 0/0）。
     */
    public long getTimeMax() { return extreme(false); }

    /** 极值遍历（HeatmapData.extreme 同范式：found 标志区分"无条"与真实 0 值）。 */
    private long extreme(boolean min) {
        long best = 0L;
        boolean found = false;
        for (List<GanttBar> row : rows) {
            for (GanttBar b : row) {
                long v = min ? b.getStartMs() : b.getEndMs();
                best = !found ? v : (min ? Math.min(best, v) : Math.max(best, v));
                found = true;
            }
        }
        return best; // 未找到任何条 → 0
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // 先验 GanttBar 契约（T1 两文件一块验收）
        GanttBar.selfCheck();
        // 单行单条最小样例
        java.util.List<GanttBar> row0 = new java.util.ArrayList<GanttBar>();
        row0.add(new GanttBar(100L, 200L, "OP1", 1));
        java.util.List<java.util.List<GanttBar>> rs =
                new java.util.ArrayList<java.util.List<GanttBar>>();
        rs.add(row0);
        GanttData d = new GanttData(java.util.Arrays.asList("M1"), rs);
        assert d.getRowCount() == 1 : "行数";
        assert d.getBarCount(0) == 1 : "行内条数";
        assert d.getBar(0, 0).getLabel().equals("OP1") : "取条";
        assert d.getTimeMin() == 100L && d.getTimeMax() == 200L : "单条极值";
        // 两行三条 + 极值遍历全部条（min 取行 1 更早起点、max 取行 0 更晚终点）
        java.util.List<GanttBar> rowA = new java.util.ArrayList<GanttBar>();
        rowA.add(new GanttBar(1000L, 3000L, "A", 1));
        rowA.add(new GanttBar(3000L, 5000L, "B", 2));
        java.util.List<GanttBar> rowB = new java.util.ArrayList<GanttBar>();
        rowB.add(new GanttBar(500L, 2000L, "C", 3));
        java.util.List<java.util.List<GanttBar>> rs2 =
                new java.util.ArrayList<java.util.List<GanttBar>>();
        rs2.add(rowA);
        rs2.add(rowB);
        GanttData d2 = new GanttData(java.util.Arrays.asList("M1", "M2"), rs2);
        assert d2.getRowCount() == 2 && d2.getBarCount(0) == 2 && d2.getBarCount(1) == 1 : "两行三条";
        assert d2.getTimeMin() == 500L && d2.getTimeMax() == 5000L : "极值遍历全部条";
        assert d2.getRowLabel(1).equals("M2") : "行标签";
        // 双向防御拷贝：构造拷贝入参（外部改不影响数据）——行内 List 拷贝 + 外层 List 拷贝
        rowB.add(new GanttBar(9000L, 9500L, "X", 1));
        assert d2.getBarCount(1) == 1 : "构造应拷贝行内 List";
        rs2.set(0, null);
        assert d2.getBarCount(0) == 2 : "构造应拷贝外层入参（置 null 不影响）";
        java.util.List<String> view = d2.getRowLabels();
        boolean threw = false;
        try { view.add("Z"); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "行标签应不可变视图";
        // 越界 → IOOBE 附 r/b
        threw = false;
        try { d2.getRowLabel(2); } catch (IndexOutOfBoundsException e) { threw = e.getMessage().contains("r=2"); }
        assert threw : "行越界应抛 IOOBE 附 r";
        threw = false;
        try { d2.getBar(0, 2); } catch (IndexOutOfBoundsException e) {
            threw = e.getMessage().contains("b=2") && e.getMessage().contains("r=0");
        }
        assert threw : "条越界应抛 IOOBE 附 r/b";
        // 尺寸不匹配 → IAE（消息附两个行数）
        threw = false;
        try { new GanttData(java.util.Arrays.asList("M1", "M2"), rs); }
        catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("2") && e.getMessage().contains("1");
        }
        assert threw : "尺寸不匹配应抛 IAE 附行数";
        // null 行 → IAE 附行号
        threw = false;
        try {
            new GanttData(java.util.Arrays.asList("M1", "M2"),
                    java.util.Arrays.asList(null, rs.get(0)));
        } catch (IllegalArgumentException e) { threw = e.getMessage().contains("0"); }
        assert threw : "null 行应抛 IAE 附行号";
        threw = false;
        try { new GanttData(null, rs); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null rowLabels 应抛 IAE";
        threw = false;
        try { new GanttData(java.util.Arrays.asList("M1"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null rows 应抛 IAE";
        // bar 时序 IAE：条自身校验在 GanttBar 构造期抛（经 GanttData 入参路径仍附值）
        threw = false;
        try {
            java.util.List<GanttBar> bad = new java.util.ArrayList<GanttBar>();
            bad.add(new GanttBar(2000L, 1000L, "倒序", 1));
            new GanttData(java.util.Arrays.asList("M1"),
                    java.util.Collections.singletonList(bad));
        } catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("2000") && e.getMessage().contains("1000");
        }
        assert threw : "bar 时序 IAE 应附 start/end 值";
        // 空数据极值：0 行 → 0/0；有行无条 → 0/0（javadoc 口径）
        GanttData empty = new GanttData(
                java.util.Collections.<String>emptyList(),
                java.util.Collections.<java.util.List<GanttBar>>emptyList());
        assert empty.getRowCount() == 0 : "空数据 0 行";
        assert empty.getTimeMin() == 0L && empty.getTimeMax() == 0L : "空数据极值 0/0";
        java.util.List<java.util.List<GanttBar>> noBars =
                java.util.Collections.singletonList(new java.util.ArrayList<GanttBar>());
        GanttData blank = new GanttData(java.util.Arrays.asList("M1"), noBars);
        assert blank.getTimeMin() == 0L && blank.getTimeMax() == 0L : "有行无条极值 0/0";
        // setBar（AstGantt 拖拽调度提交路径）：整实例替换 / null IAE / 越界 IOOBE 附 r/b / 极值跟随
        d2.setBar(0, 0, new GanttBar(200L, 400L, "A2", 2));
        assert d2.getBar(0, 0).getLabel().equals("A2") && d2.getBar(0, 0).getEndMs() == 400L
                : "setBar 整实例替换（GanttBar 不可变）";
        assert d2.getTimeMin() == 200L : "极值随 setBar 重算（min 500→200）";
        assert d2.getTimeMax() == 5000L : "极值随 setBar 重算（max 不变）";
        d2.setBar(0, 0, new GanttBar(1000L, 3000L, "A", 1)); // 还原，后续断言现场干净
        threw = false;
        try { d2.setBar(0, 0, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setBar null 应抛 IAE";
        threw = false;
        try { d2.setBar(2, 0, new GanttBar(0L, 1L, "X", 1)); }
        catch (IndexOutOfBoundsException e) { threw = e.getMessage().contains("r=2"); }
        assert threw : "setBar 行越界应抛 IOOBE 附 r";
        threw = false;
        try { d2.setBar(0, 2, new GanttBar(0L, 1L, "X", 1)); }
        catch (IndexOutOfBoundsException e) { threw = e.getMessage().contains("b=2"); }
        assert threw : "setBar 条越界应抛 IOOBE 附 b";
        // 零 UI 依赖：公共 API 面（字段/方法签名类型）不得引用 UI 包
        for (java.lang.reflect.Field f : GanttData.class.getDeclaredFields()) {
            assert !isUiType(f.getType()) : "零 UI 依赖（字段 " + f.getName() + "）";
        }
        for (java.lang.reflect.Method m : GanttData.class.getDeclaredMethods()) {
            assert !isUiType(m.getReturnType()) : "零 UI 依赖（方法返回 " + m.getName() + "）";
            for (Class<?> p : m.getParameterTypes()) {
                assert !isUiType(p) : "零 UI 依赖（方法参数 " + m.getName() + "）";
            }
        }
        System.out.println("GanttData self-check OK");
    }

    /** UI 包类型判定（AWT/Swing/组件层——数据类不得触及）。 */
    private static boolean isUiType(Class<?> t) {
        String n = t.getName();
        return n.startsWith("java.awt.") || n.startsWith("javax.swing.") || n.startsWith("org.swelement.ui.");
    }

    /** 自检入口：构造拷贝/时间值域/setBar 变更口/零 UI 依赖等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
