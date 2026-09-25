package org.swelement.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 表格数据视图模型（P4-C）。
 *
 * <p>持有原始行数据（raw）与「视图行」索引（view）的映射关系。
 * 视图行是原始行经过排序和筛选后的可见顺序，供 {@link AstTable} 渲染使用。</p>
 *
 * <h3>核心概念</h3>
 * <ul>
 *   <li><b>原始行（raw）</b>：数据源中的行，索引为 raw 行号</li>
 *   <li><b>视图行（view）</b>：排序/筛选后可见的行，索引为 view 行号</li>
 *   <li>{@link #rawRowOf(int)}：将视图行号转换为原始行号</li>
 *   <li>{@link #rawRowOf(int)}：将视图行号转换为原始行号</li>
 * </ul>
 *
 * <h3>功能扩展</h3>
 * <ul>
 *   <li>C1：原始行/视图行、单选</li>
 *   <li>C4：多选</li>
 *   <li>C5：排序（升序/降序/无）</li>
 *   <li>C6：筛选（行级谓词）</li>
 *   <li>C7：展开行（每行可展开/收起详情区块）</li>
 *   <li>C8：表尾合计行（数值聚合：求和/平均/计数）</li>
 *   <li>C9：合并单元格（rowspan/colspan）、行状态（SUCCESS/WARNING/DANGER/INFO）</li>
 *   <li>2.0 最小扩展：模型侧选择变更回调 {@link SelectionListener}——1.x 模型无任何通知机制
 *       （静默变更），为恢复「模型侧选择驱动 UI」的 1.x 语义而新增；未注册监听器时
 *       与 1.x 行为完全一致（静默）。</li>
 * </ul>
 *
 * @see AstTable
 * @see AstTableColumn
 */
public class AstTableModel {

    /**
     * 选择模式。
     */
    public enum SelectionMode {
        /** 单选：一次只能选中一行 */
        SINGLE,
        /** 多选：可以同时选中多行 */
        MULTIPLE
    }

    /**
     * 排序方向（C5）。
     */
    public enum SortDir {
        /** 升序（从小到大） */
        ASC,
        /** 降序（从大到小） */
        DESC,
        /** 无排序 */
        NONE
    }

    /**
     * 行状态（C9），影响行的背景色显示。
     */
    public enum Status {
        /** 默认状态，无色背景 */
        DEFAULT,
        /** 成功：浅绿色背景 */
        SUCCESS,
        /** 警告：浅黄色背景 */
        WARNING,
        /** 危险：浅红色背景 */
        DANGER,
        /** 信息：浅蓝色背景 */
        INFO
    }

    /**
     * 模型侧选择变更监听器（2.0 最小扩展）。
     *
     * <p>1.x 的 {@code AstTableModel} 没有任何变更通知机制（读源结论：无 listener 字段、
     * 无 fire 方法，所有变更静默），因此 2.0 内核化后「直改模型侧选择不会驱动 UI」。
     * 为恢复 1.x 的模型侧语义，本回调在模型侧选择写入口变更选择状态后触发，
     * 门面（{@link AstTable}）借此把模型侧选择驱动到 UI 内核。</p>
     *
     * <p>触发点（均为选择状态真正被写入的路径）：{@link #setSelectionMode}、
     * {@link #setSelectedViewRow(int)}、{@link #toggleSelectedViewRow(int)}、
     * {@link #toggleSelectAll()}，以及清空选择的内部路径（数据重建
     * {@code rebuildView}：addRow/setRows/sort/filter，与 {@link #clearRows()}）。
     * 回调无参数，监听器经 {@link #getSelectedViewRow()} /
     * {@link #getSelectedViewRows()} / {@link #isSelectedView(int)} 读取最新状态。</p>
     */
    public interface SelectionListener {
        /**
         * 模型侧选择状态变更后回调（仅 EDT）。
         */
        void selectionChanged();
    }

    /** 列定义列表。 */
    private final List<AstTableColumn> columns;
    /** 原始行数据。 */
    private final List<Object[]> raw = new ArrayList<Object[]>();
    /** 视图行索引列表：每个元素是对应原始行的索引。排序/筛选后重建。 */
    private List<Integer> view = new ArrayList<Integer>();

    /**
     * 结构代数：{@code view} 或 {@code expanded} 每次变更即自增（2.0 性能修复）。
     * 唯一消费者是同包的 {@link AstTableBridgeModel} 行映射缓存——桥以
     * 「缓存代数 ≠ {@code viewGen}」判定缓存失效（读时惰性重建，无需通知机制）。
     * 自增点即映射状态的全部改写点，缺一即缓存失真：
     * {@code view} 只在 {@link #rebuildView()}（含 addRow/setRows/sort/filter/clearFilter 路径）、
     * {@link #setRows}（{@code view.clear()} 后立即自增，覆盖行校验异常导致的半更新状态）、
     * {@link #clearRows}（原地清空，不经 rebuildView）被改写；
     * {@code expanded} 只在 {@link #toggleExpanded} 被改写。新增改写点必须同步自增。
     */
    int viewGen = 0;

    // --- 排序（C5）---
    /** 当前排序的叶子列索引；-1 表示无排序。 */
    private int sortLeaf = -1;
    /** 当前排序方向。 */
    private SortDir sortDir = SortDir.NONE;

    // --- 筛选（C6）---
    /** 行级筛选谓词；null 表示无筛选。 */
    private Predicate<Object[]> filter = null;

    // --- 展开行（C7）：以 raw 行记录展开状态 ---
    /** 已展开的原始行索引集合。 */
    private final Set<Integer> expanded = new HashSet<Integer>();

    // --- 合计行（C8）---
    /** 列聚合器映射：叶子列索引 → 聚合器 */
    private final Map<Integer, Aggregator> summaries = new HashMap<Integer, Aggregator>();

    // --- 选择（C1 单选 + C4 多选）---
    /** 单选：当前选中的视图行索引；-1 表示无选中 */
    private int selectedViewRow = -1;
    /** 多选：选中的视图行索引集合 */
    private final java.util.Set<Integer> selectedViewRows = new java.util.HashSet<Integer>();

    // --- 合并单元格 + 行状态（C9）---
    /** 合并 span 映射：key = spanKey(rawRow, leafCol) → {rowspan, colspan} */
    private final Map<Integer, int[]> spans = new HashMap<Integer, int[]>();
    /** 行状态映射：key = rawRow → Status */
    private final Map<Integer, Status> rowStatus = new HashMap<Integer, Status>();

    /** 选择模式。 */
    private SelectionMode selectionMode = SelectionMode.SINGLE;

    // --- 2.0 最小扩展：模型侧选择变更回调（见 SelectionListener javadoc）---
    /** 选择变更监听列表（未注册时模型保持 1.x 静默行为）。 */
    private final List<SelectionListener> selectionListeners = new ArrayList<SelectionListener>();

    /**
     * 创建表格数据视图模型。
     *
     * @param columns 列定义列表，不能为 null，不能包含 null 元素
     * @throws IllegalArgumentException 如果 columns 为 null 或包含 null 元素
     */
    public AstTableModel(List<AstTableColumn> columns) {
        if (columns == null) throw new IllegalArgumentException("columns must not be null");
        for (AstTableColumn c : columns) if (c == null) throw new IllegalArgumentException("column must not be null");
        this.columns = new ArrayList<AstTableColumn>(columns);
    }

    // --- 列 ---

    /**
     * 获取所有列定义（含父列和叶子列）。
     *
     * @return 列定义列表
     */
    public List<AstTableColumn> getColumns() { return columns; }

    /**
     * 获取所有叶子列（深度优先拍平）。
     *
     * @return 叶子列列表
     */
    public List<AstTableColumn> getLeafColumns() {
        List<AstTableColumn> out = new ArrayList<AstTableColumn>();
        for (AstTableColumn c : columns) out.addAll(c.getLeafColumns());
        return out;
    }

    /**
     * 获取叶子列数量。
     *
     * @return 叶子列数量
     */
    public int leafCount() { return getLeafColumns().size(); }

    // --- 数据写入 ---

    /**
     * 添加一行数据。
     * 值数组长度必须与叶子列数匹配，且不能包含 null 元素。
     * 添加后自动重建视图（排序/筛选），清空选择。
     *
     * @param values 行数据值，不能为 null，不能包含 null 元素，长度必须匹配叶子列数
     * @throws IllegalArgumentException 如果 values 为 null、包含 null 元素或长度不匹配
     */
    public void addRow(Object... values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        if (values.length != leafCount())
            throw new IllegalArgumentException("values length (" + values.length + ") must match leaf columns (" + leafCount() + ")");
        for (Object v : values) if (v == null) throw new IllegalArgumentException("value must not be null");
        Object[] copy = Arrays.copyOf(values, values.length);
        raw.add(copy);
        rebuildView();
    }

    /**
     * 设置所有行数据。
     * 清空原有数据后批量添加，自动重建视图和清空选择。
     *
     * @param data 行数据列表，不能为 null，不能包含 null 行，每行长度必须匹配叶子列数
     * @throws IllegalArgumentException 如果 data 为 null、包含 null 行或行长度不匹配
     */
    public void setRows(List<Object[]> data) {
        if (data == null) throw new IllegalArgumentException("data must not be null");
        raw.clear();
        view.clear();
        viewGen++;
        for (Object[] row : data) {
            if (row == null) throw new IllegalArgumentException("row must not be null");
            if (row.length != leafCount())
                throw new IllegalArgumentException("row length must match leaf columns");
            raw.add(Arrays.copyOf(row, row.length));
        }
        rebuildView();
        selectedViewRow = -1;
        selectedViewRows.clear();
    }

    /**
     * 清空所有行数据和选择状态。
     */
    public void clearRows() {
        raw.clear();
        view.clear();
        viewGen++;
        selectedViewRow = -1;
        selectedViewRows.clear();
        fireSelectionChanged();
    }

    // --- 视图查询 ---

    /**
     * 获取原始数据行数。
     *
     * @return 原始数据行数
     */
    public int rawRowCount() { return raw.size(); }

    /**
     * 获取视图行数量（排序/筛选后的可见行数）。
     *
     * @return 视图行数量
     */
    public int viewRowCount() { return view.size(); }

    /**
     * 将视图行号转换为原始行号。
     *
     * @param v 视图行索引
     * @return 对应的原始行号
     * @throws IndexOutOfBoundsException 如果 v 超出有效范围
     */
    public int rawRowOf(int v) {
        if (v < 0 || v >= view.size()) throw new IndexOutOfBoundsException("view row " + v);
        return view.get(v);
    }

    /**
     * 获取视图行 v 在叶子列 leafCol 上的值。
     *
     * @param v       视图行索引
     * @param leafCol 叶子列索引
     * @return 该单元格的值
     */
    public Object getValueAtView(int v, int leafCol) {
        return raw.get(view.get(v))[leafCol];
    }

    // --- 排序 + 筛选（C5/C6）---

    /**
     * 获取当前排序的叶子列索引。
     *
     * @return 排序列索引；-1 表示无排序
     */
    public int getSortLeaf() { return sortLeaf; }

    /**
     * 获取当前排序方向。
     *
     * @return 排序方向
     */
    public SortDir getSortDir() { return sortDir; }

    /**
     * 判断当前是否有筛选条件生效。
     *
     * @return true 如果有筛选条件
     */
    public boolean getFilterActive() { return filter != null; }

    /**
     * 按叶子列排序，重建视图索引。
     * 在筛选结果上应用排序；NONE 时还原为筛选序。
     * 切换排序会清空选择。
     *
     * @param leafCol 叶子列索引
     * @param dir     排序方向
     * @throws IndexOutOfBoundsException 如果 leafCol 超出有效范围
     */
    public void sort(int leafCol, SortDir dir) {
        if (leafCol < 0 || leafCol >= leafCount()) throw new IndexOutOfBoundsException("leafCol " + leafCol);
        this.sortLeaf = (dir == SortDir.NONE) ? -1 : leafCol;
        this.sortDir = dir;
        rebuildView();
    }

    /**
     * 应用行级筛选谓词，重建视图索引。
     * 在筛选结果上再应用排序。传入 null 视为清空筛选。
     *
     * @param p 筛选谓词，为 null 时清空筛选
     */
    public void filter(Predicate<Object[]> p) {
        if (p == null) { clearFilter(); return; }
        this.filter = p;
        rebuildView();
    }

    /**
     * 清空筛选条件，保留当前排序。
     * 重建视图后清空选择。
     */
    public void clearFilter() {
        this.filter = null;
        rebuildView();
    }

    // --- 展开行（C7）---

    /**
     * 切换原始行的展开状态。
     * 如果已展开则收起，如果未展开则展开。
     *
     * @param rawRow 原始行索引
     */
    public void toggleExpanded(int rawRow) {
        if (rawRow < 0 || rawRow >= raw.size()) return;
        if (expanded.contains(rawRow)) expanded.remove(rawRow); else expanded.add(rawRow);
        viewGen++;
    }

    /**
     * 判断原始行是否已展开。
     *
     * @param rawRow 原始行索引
     * @return true 如果已展开
     */
    public boolean isExpanded(int rawRow) { return expanded.contains(rawRow); }

    /**
     * 判断视图行 v 是否展开（v 为筛选/排序后的视图索引）。
     * 展开行会在数据行下方显示一个高度为 EXPAND_H 的详情区块。
     *
     * @param v 视图行索引
     * @return true 如果该视图行已展开
     */
    public boolean isExpandedView(int v) {
        return v >= 0 && v < view.size() && expanded.contains(view.get(v));
    }

    /**
     * 获取当前展开的视图行数量（用于布局高度计算）。
     *
     * @return 已展开的行数
     */
    public int expandedCount() {
        int c = 0;
        for (Integer v : view) if (expanded.contains(v)) c++;
        return c;
    }

    // --- 合计行（C8）---

    /**
     * 列聚合器接口：对当前视图中的行在指定叶子列上求值。
     * 用于表尾合计行的数值计算。
     */
    public interface Aggregator {
        /**
         * 对给定行集合在指定列上执行聚合计算。
         *
         * @param rows    当前视图中的行数据
         * @param leafCol 叶子列索引
         * @return 聚合结果
         */
        Object apply(List<Object[]> rows, int leafCol);
    }

    /**
     * 数值求和聚合器。
     * 对当前视图中所有行的指定列求和；无可聚合数值时返回空字符串。
     */
    public static final Aggregator SUM = new Aggregator() {
        public Object apply(List<Object[]> rows, int leafCol) {
            double s = 0; boolean any = false;
            for (Object[] r : rows) {
                Object v = r[leafCol];
                if (v instanceof Number) { s += ((Number) v).doubleValue(); any = true; }
            }
            if (!any) return "";
            if (s == Math.rint(s) && Math.abs(s) < 1e15) return Integer.valueOf((int) s);
            return Double.valueOf(s);
        }
    };

    /**
     * 数值平均聚合器。
     * 对当前视图中所有行的指定列求平均值；无可聚合数值时返回空字符串。
     */
    public static final Aggregator AVG = new Aggregator() {
        public Object apply(List<Object[]> rows, int leafCol) {
            double s = 0; int n = 0;
            for (Object[] r : rows) {
                Object v = r[leafCol];
                if (v instanceof Number) { s += ((Number) v).doubleValue(); n++; }
            }
            if (n == 0) return "";
            return Double.valueOf(s / n);
        }
    };

    /**
     * 行数统计聚合器。
     * 返回当前视图中行的总数。
     */
    public static final Aggregator COUNT = new Aggregator() {
        public Object apply(List<Object[]> rows, int leafCol) { return Integer.valueOf(rows.size()); }
    };

    /**
     * 注册列聚合器。
     * 注册后表尾合计行将显示该列的聚合结果。agg 为 null 时默认使用 SUM。
     *
     * @param leafCol 叶子列索引
     * @param agg     聚合器；为 null 时默认使用求和
     * @throws IndexOutOfBoundsException 如果 leafCol 超出有效范围
     */
    public void setSummary(int leafCol, Aggregator agg) {
        if (leafCol < 0 || leafCol >= leafCount()) throw new IndexOutOfBoundsException("leafCol " + leafCol);
        summaries.put(leafCol, agg == null ? SUM : agg);
    }

    /**
     * 清空所有聚合器。
     */
    public void clearSummary() { summaries.clear(); }

    /**
     * 判断是否有聚合器注册。
     *
     * @return true 如果有至少一列注册了聚合器
     */
    public boolean hasSummary() { return !summaries.isEmpty(); }

    /**
     * 判断指定列是否注册了聚合器。
     *
     * @param leafCol 叶子列索引
     * @return true 如果该列注册了聚合器
     */
    public boolean hasSummary(int leafCol) { return summaries.containsKey(leafCol); }

    /**
     * 对当前视图行（含筛选结果）求指定列的聚合值。
     * 未注册的列返回空字符串。
     *
     * @param leafCol 叶子列索引
     * @return 聚合结果
     */
    public Object getSummary(int leafCol) {
        Aggregator a = summaries.get(leafCol);
        if (a == null) return "";
        List<Object[]> rows = new ArrayList<Object[]>();
        for (Integer ri : view) rows.add(raw.get(ri));
        return a.apply(rows, leafCol);
    }

    // --- 合并单元格 + 行状态（C9）---

    /**
     * 设置合并单元格。
     * 锚点 (rawRow, leafCol) 向下跨 rowspan 行、向右跨 colspan 列。
     * 被覆盖的单元格在绘制时跳过。
     *
     * @param rawRow   原始行索引
     * @param leafCol  叶子列索引
     * @param rowspan  向下跨行数（≥1）
     * @param colspan  向右跨列数（≥1）
     * @throws IndexOutOfBoundsException 如果 rawRow 或 leafCol 超出有效范围
     * @throws IllegalArgumentException 如果 rowspan 或 colspan 小于 1
     */
    public void setSpan(int rawRow, int leafCol, int rowspan, int colspan) {
        if (rawRow < 0) throw new IndexOutOfBoundsException("rawRow " + rawRow);
        if (leafCol < 0 || leafCol >= leafCount()) throw new IndexOutOfBoundsException("leafCol " + leafCol);
        if (rowspan < 1 || colspan < 1) throw new IllegalArgumentException("span must be >= 1");
        spans.put(spanKey(rawRow, leafCol), new int[]{rowspan, colspan});
    }

    /**
     * 获取单元格的合并跨度。
     *
     * @param rawRow  原始行索引
     * @param leafCol 叶子列索引
     * @return {rowspan, colspan} 数组；未合并时返回 {1, 1}（返回副本）
     */
    public int[] getSpan(int rawRow, int leafCol) {
        int[] sp = spans.get(spanKey(rawRow, leafCol));
        return sp == null ? new int[]{1, 1} : new int[]{sp[0], sp[1]};
    }

    /**
     * 清空所有合并单元格。
     */
    public void clearSpans() { spans.clear(); }

    /**
     * 设置行状态。
     * 影响该行在表体中的背景色（状态行有半透明底色）。
     *
     * @param rawRow 原始行索引
     * @param s      状态；不能为 null
     * @throws IllegalArgumentException 如果 status 为 null
     * @throws IndexOutOfBoundsException 如果 rawRow 为负
     */
    public void setRowStatus(int rawRow, Status s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        if (rawRow < 0) throw new IndexOutOfBoundsException("rawRow " + rawRow);
        rowStatus.put(rawRow, s);
    }

    /**
     * 获取原始行的状态。
     *
     * @param rawRow 原始行索引
     * @return 行状态；未设置时返回 DEFAULT
     */
    public Status getRowStatus(int rawRow) {
        Status s = rowStatus.get(rawRow);
        return s == null ? Status.DEFAULT : s;
    }

    /**
     * 将 rawRow 和 leafCol 编码为 Map 键。
     */
    private static int spanKey(int rawRow, int leafCol) { return (rawRow << 16) | leafCol; }

    /**
     * 依据当前 filter + sort 重建视图索引。
     * 步骤：先筛选 raw → 得到 base 列表 → 在 base 上排序 → 赋值给 view。
     * 清空当前选择（单选和多选），并通知选择监听（2.0：addRow/setRows/sort/filter
     * 经此路径清空选择时，门面得以同步清空 UI 侧选择，1.x 口径）。
     */
    private void rebuildView() {
        List<Integer> base = new ArrayList<Integer>();
        for (int i = 0; i < raw.size(); i++) {
            if (filter == null || filter.test(raw.get(i))) base.add(i);
        }
        if (sortDir != SortDir.NONE && sortLeaf >= 0) {
            final int col = sortLeaf;
            Collections.sort(base, new Comparator<Integer>() {
                public int compare(Integer a, Integer b) {
                    int c = compareValues(raw.get(a)[col], raw.get(b)[col]);
                    return sortDir == SortDir.ASC ? c : -c;
                }
            });
        }
        view = base;
        viewGen++;
        selectedViewRow = -1;
        selectedViewRows.clear();
        fireSelectionChanged();
    }

    /**
     * 比较两个值的大小。
     * 支持 Number 数值比较和 String 字符串比较。
     * null 被视为最小值。
     *
     * @param a 第一个值
     * @param b 第二个值
     * @return 负数表示 a < b，0 表示 a == b，正数表示 a > b
     */
    private static int compareValues(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        if (a instanceof Number && b instanceof Number)
            return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        return String.valueOf(a).compareTo(String.valueOf(b));
    }

    // --- 选择（C1 单选 + C4 多选）---

    /**
     * 设置选择模式。
     * 切换模式时会清空当前所有选择，并通知选择监听（2.0）。
     *
     * @param m 选择模式
     */
    public void setSelectionMode(SelectionMode m) {
        this.selectionMode = m;
        selectedViewRow = -1;
        selectedViewRows.clear();
        fireSelectionChanged();
    }

    /**
     * 获取当前选择模式。
     *
     * @return 选择模式
     */
    public SelectionMode getSelectionMode() { return selectionMode; }

    /**
     * 设置选中的视图行。
     * 在多选模式下会清空多选集合。
     * 变更后通知选择监听（2.0；门面借此把模型侧选择驱动到 UI 内核）。
     *
     * @param v 视图行索引；-1 表示取消选中
     * @throws IndexOutOfBoundsException 如果 v 超出有效范围（v &lt; -1 或 v &gt;= view.size()）
     */
    public void setSelectedViewRow(int v) {
        if (v < -1 || v >= view.size()) throw new IndexOutOfBoundsException("view row " + v);
        this.selectedViewRow = v;
        selectedViewRows.clear();
        if (v >= 0) selectedViewRows.add(v);
        fireSelectionChanged();
    }

    /**
     * 获取选中的视图行。
     * 单选模式下返回选中的行索引或 -1；多选模式下返回选中的第一行或 -1。
     *
     * @return 选中的视图行索引；无选中时返回 -1
     */
    public int getSelectedViewRow() {
        if (selectionMode == SelectionMode.MULTIPLE) return selectedViewRows.isEmpty() ? -1 : selectedViewRows.iterator().next();
        return selectedViewRow;
    }

    /**
     * 判断指定视图行是否被选中。
     *
     * @param v 视图行索引
     * @return true 如果该行被选中
     */
    public boolean isSelectedView(int v) {
        return selectionMode == SelectionMode.MULTIPLE ? selectedViewRows.contains(v) : v == selectedViewRow;
    }

    /**
     * 切换指定视图行的选中状态。
     * 单选模式下：如果已选中则取消，否则选中该行。
     * 多选模式下：如果已选中则取消，否则加入选中集合。
     * 状态实际变更（v 在有效范围内）后通知选择监听（2.0）。
     *
     * @param v 视图行索引
     */
    public void toggleSelectedViewRow(int v) {
        if (v < 0 || v >= view.size()) return;
        if (selectionMode == SelectionMode.SINGLE) selectedViewRow = (v == selectedViewRow) ? -1 : v;
        else if (selectedViewRows.contains(v)) selectedViewRows.remove(v);
        else selectedViewRows.add(v);
        fireSelectionChanged();
    }

    /**
     * 切换全选状态（仅多选模式有效）。
     * 如果所有行都已选中则取消全选，否则选中所有行。
     * 状态变更后通知选择监听（2.0；门面借此把全选驱动到 UI 内核，展开详情行不选）。
     */
    public void toggleSelectAll() {
        if (selectionMode != SelectionMode.MULTIPLE) return;
        if (selectedViewRows.size() == view.size()) selectedViewRows.clear();
        else for (int i = 0; i < view.size(); i++) selectedViewRows.add(i);
        fireSelectionChanged();
    }

    /**
     * 获取所有选中的视图行索引集合。
     * 返回副本，不受后续选择变化影响。
     *
     * @return 选中行索引集合
     */
    public java.util.Set<Integer> getSelectedViewRows() {
        java.util.Set<Integer> s = new java.util.HashSet<Integer>(selectedViewRows);
        if (selectionMode != SelectionMode.MULTIPLE && selectedViewRow >= 0) s.add(selectedViewRow);
        return s;
    }

    // --- 2.0 最小扩展：选择变更监听（见 SelectionListener javadoc；触发点均已接入）---

    /**
     * 注册模型侧选择变更监听（2.0 新增；1.x 模型静默无通知，本回调为恢复
     * 「模型侧选择驱动 UI」语义的最小扩展）。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addSelectionListener(SelectionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.add(l);
    }

    /**
     * 移除模型侧选择变更监听。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void removeSelectionListener(SelectionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.remove(l);
    }

    /** 通知所有选择监听（索引循环，容忍监听器在回调中自我移除）。 */
    private void fireSelectionChanged() {
        for (int i = 0; i < selectionListeners.size(); i++) {
            selectionListeners.get(i).selectionChanged();
        }
    }
}
