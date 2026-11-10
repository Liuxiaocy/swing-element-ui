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
 *   <li>树形层级（V2 树表格）：{@link #addRow(int, Object...)} 父先行登记 +
 *       {@link #rebuildView()} 树分支（DFS 扁平化、兄弟递归排序、筛选自上而下裁剪）；
 *       {@code treeExpanded} 独立于 C7 展开集（spec 2026-09-26-tree-table-design §2）</li>
 *   <li>2.0 最小扩展：模型侧选择变更回调 {@link SelectionListener}——1.x 模型无任何通知机制
 *       （静默变更），为恢复「模型侧选择驱动 UI」的 1.x 语义而新增；未注册监听器时
 *       与 1.x 行为完全一致（静默）。</li>
 *   <li>客户端内建分页：{@link #setPageSize(int)} 在平表视图上切片（重建序：筛选→排序→切片），
 *       {@link #setPage(int)} / {@link #getPage()} / {@link #getPageCount()} 翻页查询。
 *       默认关闭（{@code getPageSize()==0}），关闭态一切行为与本特性引入前逐位一致；
 *       树模式组合 V1 不支持（{@link #setPageSize(int)} 抛 IAE）。</li>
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

    /** 行快照（包内：N2-2 setRows 差异计算用，浅拷贝引用）。 */
    List<Object[]> rawSnapshot() { return new ArrayList<Object[]>(raw); }
    /**
     * 视图行索引数组：每个元素是对应原始行的索引。排序/筛选后重建（F08 去装箱：
     * 原 {@code List<Integer>} 的全部消费点改为 {@code int[] + viewCount}——逐帧读取
     * 零装箱，装箱只发生在排序激活时的重建路径）。有效长度 = {@link #viewCount}
     * （分页切片后数组超长段为陈旧数据，消费一律以 viewCount 界定）。
     */
    private int[] view = new int[0];
    /** {@link #view} 的有效长度（视图行数；数组容量可能大于它）。 */
    private int viewCount = 0;
    /** 全量视图序（筛选+排序后、<b>分页切片前</b>；批二 scrollToRow 页号计算用）。
     *  与 view 同在 rebuildView 落点维护；分页关闭时与 view 前段等值。 */
    private int[] fullView = new int[0];
    /** {@link #fullView} 的有效长度。 */
    private int fullViewCount = 0;

    /**
     * 结构代数：{@code view} 或 {@code expanded} 每次变更即自增（2.0 性能修复）。
     * 唯一消费者是同包的 {@link AstTableBridgeModel} 行映射缓存——桥以
     * 「缓存代数 ≠ {@code viewGen}」判定缓存失效（读时惰性重建，无需通知机制）。
     * 自增点即映射状态的全部改写点，缺一即缓存失真：
     * {@code view} 只在 {@link #rebuildView()}（含 addRow/setRows/sort/filter/clearFilter、
     * 树展开 toggleTreeExpanded/setRowExpanded/expandAll/collapseAll 路径）、
     * {@link #setRows}（{@code view}/{@code viewCount} 归零后立即自增，覆盖行校验异常导致的半更新状态）、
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

    // --- 分页（客户端内建）---
    /** 分页大小（每页行数）；<= 0 = 分页关闭（默认，视图 = 筛选/排序全量，行为零变化）。 */
    private int pageSize = 0;
    /** 当前页号（1 基；分页关闭时恒 1）。 */
    private int page = 1;
    /** 总页数缓存：rebuildView 末段按筛选/排序后的全量行数重算（分页关闭恒 1；空表 1）。 */
    private int pageCount = 1;

    // --- 展开行（C7）：以 raw 行记录展开状态 ---
    /** 已展开的原始行索引集合。 */
    private final Set<Integer> expanded = new HashSet<Integer>();

    // --- 树形层级（V2 树表格，spec §2）---
    /**
     * 树形父链平行数组：与 {@link #raw} 一一对应，-1 = 根/平表登记（spec §2.1）。
     * raw 行三类写入口：尾部追加（addRow/addRows）、整体替换（setRows/clearRows）、
     * 手术式删除（A4 {@link #removeRowsInternal}：级联闭合的删除集 + {@link #rawRemoveMap}
     * 平移——存活行按「其前方删除数」整体前移、相对序不变）——平行数组在各写入口同点
     * 扩缩/重建，不会错位。不变式：父先于子登记（{@code parentRaw[i] < i}）；删行平移保序，
     * 不变式随之保持（平表拖拽 {@link #moveRow} 树模式禁用，不触及本数组语义）。
     */
    private int[] parentRaw = new int[0];
    /** 树模式激活口径（spec §2.1）：存在 parentRaw ≥ 0 的登记即树模式；纯平表走既有路径。 */
    private boolean treeMode = false;
    /** 树形子表：父 raw 行 → 子 raw 行列表（登记序）。追加时增量维护、删行时按存活行重建
     *  （A4，保子登记序），hasChildren/DFS 共用。 */
    private final Map<Integer, List<Integer>> treeChildren = new HashMap<Integer, List<Integer>>();
    /** 已展开的树形父行集合——独立于 C7 {@link #expanded}（两个语义绝不共享状态，spec §2.2）。 */
    private final Set<Integer> treeExpanded = new HashSet<Integer>();

    // --- 合计行（C8）---
    /** 列聚合器映射：叶子列索引 → 聚合器 */
    private final Map<Integer, Aggregator> summaries = new HashMap<Integer, Aggregator>();

    /**
     * 数据代数（F08 性能修复）：{@code view}（行集/行序）、{@code raw}（行数据）或
     * {@code summaries}（聚合器注册）任一变更即自增。唯一消费者是 {@link #getSummary(int)}
     * 的 (leafCol, dataVersion) 结果缓存——表尾合计行每 paint 逐列查询，无缓存时每列
     * 全量重建视图行 List 再跑聚合（1 万行 × 5 合计列 = 每 paint 5 万次行引用拷贝）。
     * 自增点即聚合输入的全部改写点，缺一即缓存失真：
     * {@link #rebuildView()}（addRow/addRows/sort/filter/clearFilter/分页/树展开的唯一落点）、
     * {@link #setRows} 与 {@link #clearRows}（{@code view}/{@code raw} 原地改写）、
     * {@link #removeRowsInternal}（A4 删行：{@code raw} 拼接，末段再经 rebuildView）、
     * {@link #setSummary} / {@link #clearSummary}（聚合器身份变更）。
     * 注：编辑覆盖层（AstTableCore.editOverlay）不写回本模型——提交后合计仍按模型原值
     * （既有语义），故无需在编辑路径失效。
     */
    private long dataVersion = 0;

    /** getSummary 结果缓存：叶子列索引 → 聚合结果（与 {@link #summaryCacheVersion} 配套整体失效）。 */
    private final Map<Integer, Object> summaryCache = new HashMap<Integer, Object>();

    /** {@link #summaryCache} 构建时的 {@link #dataVersion}；不等即整体失效重填。 */
    private long summaryCacheVersion = -1;

    // --- 选择（C1 单选 + C4 多选）---
    /** 单选：当前选中的视图行索引；-1 表示无选中 */
    private int selectedViewRow = -1;
    /** 多选：选中的视图行索引集合 */
    private final java.util.Set<Integer> selectedViewRows = new java.util.HashSet<Integer>();

    // --- 合并单元格 + 行状态（C9）---
    /** 合并 span 映射：key = spanKey(rawRow, leafCol) → {rowspan, colspan}
     *  （long 键：rawRow 占高 48 位、leafCol 占低 16 位——旧 int 位拼键在
     *    rawRow ≥ 65536 时高位截断，与低行号碰撞互相覆盖） */
    private final Map<Long, int[]> spans = new HashMap<Long, int[]>();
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
     * 单行值守卫（Wave3 ① M1 抽出）：{@link #addRow(Object...)} / {@link #addRow(int, Object...)}
     * 与门面 {@code AstTable.addRow} 前置校验共用——null / null 元素 / 长度不匹配抛 IAE
     * （消息为既有口径逐字不变；门面先校验后收口编辑会话，非法参数不动会话——setSort 1.4 先例）。
     *
     * @param values 行数据值
     * @throws IllegalArgumentException 如果 values 为 null、包含 null 元素或长度不匹配
     */
    void checkRowValues(Object[] values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        if (values.length != leafCount())
            throw new IllegalArgumentException("values length (" + values.length + ") must match leaf columns (" + leafCount() + ")");
        for (Object v : values) if (v == null) throw new IllegalArgumentException("value must not be null");
    }

    /**
     * 批量行守卫（Wave3 ① M1 抽出）：{@link #addRows(java.util.List)} 与门面
     * {@code AstTable.addRows} 前置校验共用——null 列表 / null 行 / 长度不匹配抛 IAE
     * （消息为既有口径逐字不变；门面先校验后收口，事务性整批拒绝语义不变）。
     *
     * @param rows 行数据列表
     * @throws IllegalArgumentException 如果 rows 为 null、包含 null 行或任一行长度不匹配
     */
    void checkRowsList(java.util.List<Object[]> rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        int leaves = leafCount();
        for (Object[] row : rows) {
            if (row == null) throw new IllegalArgumentException("row must not be null");
            if (row.length != leaves)
                throw new IllegalArgumentException("row length (" + row.length + ") must match leaf columns (" + leaves + ")");
        }
    }

    /**
     * 添加一行数据。
     * 值数组长度必须与叶子列数匹配，且不能包含 null 元素。
     * 添加后自动重建视图（排序/筛选），清空选择。
     *
     * @param values 行数据值，不能为 null，不能包含 null 元素，长度必须匹配叶子列数
     * @throws IllegalArgumentException 如果 values 为 null、包含 null 元素或长度不匹配
     */
    public void addRow(Object... values) {
        addRow(-1, values);   // 平表登记 = 根口径（-1）；守卫与视图重建在树形入口统一
    }

    /**
     * 树形登记一行数据（spec §2.1）。
     * parentRaw = 父行原始索引（-1 = 根/平表）；父必须先于子登记（否则 IAE 附违规值）。
     * values 语义与 {@link #addRow(Object...)} 完全一致。
     * 添加后自动重建视图（树模式走 DFS 分支），清空选择。
     *
     * @param parentRaw 父行原始索引；-1 表示根
     * @param values    行数据值，不能为 null，不能包含 null 元素，长度必须匹配叶子列数
     * @return 新行的原始行索引
     * @throws IllegalArgumentException 如果 values 为 null、包含 null 元素或长度不匹配；
     *                                  或 parentRaw &lt; -1 或父行未先行登记（消息附违规值）
     */
    public int addRow(int parentRaw, Object... values) {
        checkRowValues(values);   // Wave3 ① M1：守卫抽包私有共用（消息逐字不变）
        if (parentRaw < -1 || parentRaw >= raw.size())
            throw new IllegalArgumentException("parentRaw (" + parentRaw + ") 未先行登记（当前 raw 行数 " + raw.size() + "）");
        Object[] copy = Arrays.copyOf(values, values.length);
        int index = raw.size();
        raw.add(copy);
        this.parentRaw = Arrays.copyOf(this.parentRaw, index + 1);   // 追加路径：逐行同步扩容
        this.parentRaw[index] = parentRaw;
        if (parentRaw >= 0) {
            treeMode = true;
            List<Integer> kids = treeChildren.get(parentRaw);
            if (kids == null) { kids = new ArrayList<Integer>(); treeChildren.put(parentRaw, kids); }
            kids.add(index);   // 登记序即兄弟序基准（排序前）
        }
        rebuildView();
        return index;
    }

    /**
     * 批量添加多行平表数据。
     * <p>
     * 与逐行 {@link #addRow(Object...)} 的区别：视图只重建一次——逐行添加触发
     * N 次 rebuildView（每次 O(n)），万行导入为 O(n²)；本接口整体 O(n)。
     * 校验口径与 addRow 一致且事务性：任一行非法整批拒绝，raw 不产生半更新。
     *
     * @param rows 行数据列表，不能为 null，不能包含 null 行，每行长度必须匹配叶子列数
     * @throws IllegalArgumentException 如果 rows 为 null、包含 null 行或任一行长度不匹配
     */
    public void addRows(java.util.List<Object[]> rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        if (rows.isEmpty()) return;
        checkRowsList(rows);   // Wave3 ① M1：守卫抽包私有共用（消息逐字不变；null 列表仍在此入口先抛）
        int base = raw.size();
        for (Object[] row : rows) raw.add(Arrays.copyOf(row, row.length));
        parentRaw = Arrays.copyOf(parentRaw, raw.size());
        Arrays.fill(parentRaw, base, parentRaw.length, -1);   // 新段全 -1 = 平表登记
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
        view = new int[0];
        viewCount = 0;
        viewGen++;
        dataVersion++;   // raw/view 整体改写 = 聚合输入变更（F08 缓存失效点）
        resetTreeState();   // setRows 为平表整体替换（无父口径）：树登记/展开一并复位
        parentRaw = new int[0];   // 先归零：行校验异常半更新态下 parentOf 恒 -1（不残留旧父链）
        for (Object[] row : data) {
            if (row == null) throw new IllegalArgumentException("row must not be null");
            if (row.length != leafCount())
                throw new IllegalArgumentException("row length must match leaf columns");
            for (Object cell : row) {
                // 批二十一复审：null 格经编辑入撤销栈后 applyUndoUnit 的 equals 比较抛 NPE——
                // 与 addRow 元素级校验对齐（setRows 原只查行级）
                if (cell == null) throw new IllegalArgumentException("cell value must not be null (use empty string)");
            }
            raw.add(Arrays.copyOf(row, row.length));
        }
        parentRaw = new int[raw.size()];
        Arrays.fill(parentRaw, -1);   // 全 -1 = 平表登记（int[] 默认 0 会伪指 raw0，必须显式填充）
        rebuildView();
        selectedViewRow = -1;
        selectedViewRows.clear();
    }

    /**
     * 清空所有行数据和选择状态。
     */
    public void clearRows() {
        raw.clear();
        view = new int[0];
        viewCount = 0;
        viewGen++;
        dataVersion++;   // raw/view 整体改写 = 聚合输入变更（F08 缓存失效点）
        resetTreeState();
        parentRaw = new int[0];
        selectedViewRow = -1;
        selectedViewRows.clear();
        fireSelectionChanged();
    }

    // --- 行拖拽排序（AntD Table drag-sort 对齐；门面 setDragSortable → 内核 → 本方法）---

    /**
     * 行重排（行拖拽排序的模型落点）：把原始行 from 移动到原始位置 to。
     * 语义与 {@code DefaultTableModel.moveRow} 单行一致：先移除 from，再在 to 插入
     * （to 按「移除 from 之后」的坐标系解释）；{@code from == to} 无操作（不动视图）。
     *
     * <p>随行同步移动的 raw 键控状态：详情展开标记（{@link #toggleExpanded}）、行状态
     * （{@link #setRowStatus}）、合并单元格（{@link #setSpan}）——状态属于行业务记录，
     * 不随位置丢失。越界键（raw ≥ 行数——{@code setRowStatus}/{@code setSpan} 只拒负数
     * 不拒上界的写入）原样保留不平移（批次A①1.3，core {@code remapUndoStackForRemoval} 同款语义）。
     * 树模式抛 {@link IllegalArgumentException}（V1 边界：父行先行登记的
     * raw 序是树结构不变量，重排会破坏「父先于子」约束；拖拽手势在树模式下前置禁用，
     * 本守卫为直改模型的防御层）。视图重建按既有口径清空模型侧选择并通知
     * {@link SelectionListener}（门面同步清 UI 侧选择，拖拽落位后由内核重选被拖行）。</p>
     *
     * @param from 移动源的原始行索引
     * @param to   移动目标的原始行索引（移除 from 之后的坐标系）
     * @throws IndexOutOfBoundsException 如果 from 或 to 越出原始行范围
     * @throws IllegalArgumentException 如果当前处于树模式
     */
    public void moveRow(int from, int to) {
        if (from < 0 || from >= raw.size()) throw new IndexOutOfBoundsException("from " + from);
        if (to < 0 || to >= raw.size()) throw new IndexOutOfBoundsException("to " + to);
        if (isTreeMode())
            throw new IllegalArgumentException("树模式不支持 moveRow（父行先行登记的 raw 序为树结构不变量）");
        if (from == to) return;
        raw.add(to, raw.remove(from));
        int[] map = rawMoveMap(from, to, raw.size());
        remapRawSet(map, expanded);
        remapRawSet(map, treeExpanded);
        if (!rowStatus.isEmpty()) {
            Map<Integer, Status> st = new HashMap<Integer, Status>();
            for (Map.Entry<Integer, Status> e : rowStatus.entrySet())
                st.put(Integer.valueOf(remapKey(map, e.getKey().intValue())), e.getValue());
            rowStatus.clear();
            rowStatus.putAll(st);
        }
        if (!spans.isEmpty()) {
            Map<Long, int[]> sp = new HashMap<Long, int[]>();
            for (Map.Entry<Long, int[]> e : spans.entrySet())
                sp.put(spanKey(remapKey(map, (int) (e.getKey() >> 16)), (int) (e.getKey() & 0xFFFFL)), e.getValue());
            spans.clear();
            spans.putAll(sp);
        }
        // parentRaw 不重排：树模式已在上文排除，平表恒 -1（无语义可随行移动）
        rebuildView();
    }

    /**
     * 行移动的 raw 索引映射（old → new）：被移动行落 to；两个区间段整体平移一格
     * （from &lt; to 时 (from, to] 各下移一位、from &gt; to 时 [to, from) 各上移一位）。
     * 模型 {@link #moveRow(int, int)} 与内核 raw 键控状态（编辑覆盖层/撤销栈）重排共用。
     *
     * @param from  移动源（旧坐标系）
     * @param to    移动目标（移除 from 之后的坐标系）
     * @param count 行数
     * @return old raw → new raw 映射数组
     */
    static int[] rawMoveMap(int from, int to, int count) {
        int[] map = new int[count];
        for (int i = 0; i < count; i++) map[i] = i;
        map[from] = to;
        if (from < to) {
            for (int i = from + 1; i <= to; i++) map[i] = i - 1;
        } else {
            for (int i = to; i < from; i++) map[i] = i + 1;
        }
        return map;
    }

    /** raw 键控集合按映射重排（原地；空集合零开销；越界键同 {@link #remapKey} 原样保留——
     *  expanded/treeExpanded 写入口（{@link #toggleExpanded} 等）界内校验，正常路径不可达，防御同核）。 */
    private static void remapRawSet(int[] map, Set<Integer> set) {
        if (set.isEmpty()) return;
        Set<Integer> out = new HashSet<Integer>(set.size());
        for (Integer k : set) out.add(Integer.valueOf(remapKey(map, k.intValue())));
        set.clear();
        set.addAll(out);
    }

    /**
     * 键平移取值（批次A①1.3）：界内取 {@code map[k]} 平移、越界键原样保留——core 侧
     * {@code AstTableCore.remapUndoStackForRemoval} 同款语义（越界键应用时本就跳过/原样保留）。
     * {@link #setRowStatus}/{@link #setSpan} 只拒负数不拒上界，越界 raw 键可达；无界
     * {@code map[k]} 取值会 AIOOBE 且抛在 raw 已移、键控层未平移之间（半更新态）。
     *
     * @param map old raw → new raw 映射（长度 = 行数）
     * @param k   旧 raw 键
     * @return 新 raw 键；越界键返回 k 本身
     */
    private static int remapKey(int[] map, int k) {
        return k >= 0 && k < map.length ? map[k] : k;
    }

    // --- A4：手术式删行（removeRows 的模型落点；门面编排级联收集与内核平移）---

    /**
     * 删除行的 raw 索引映射（A4；{@link #rawMoveMap} 的删行姊妹）：old raw → new raw，
     * 被删除行映射为 -1 哨兵，存活行按「其前方的删除数」整体前移。
     *
     * @param removedSortedAsc 被删行号（升序去重；界内——门面已校验）
     * @param n                删除前行数
     * @return old raw → new raw 映射数组（长度 n；删除位为 -1）
     */
    static int[] rawRemoveMap(int[] removedSortedAsc, int n) {
        boolean[] removed = new boolean[n];
        for (int r : removedSortedAsc) removed[r] = true;
        int[] map = new int[n];
        int drop = 0;
        for (int i = 0; i < n; i++) {
            if (removed[i]) { map[i] = -1; drop++; }
            else map[i] = i - drop;
        }
        return map;
    }

    /**
     * 收集 raw 行的全部树形子孙（A4 级联删；只读不改）。父先于子登记（parentRaw[i] &lt; i）
     * 下父子链无环，已收录节点跳过再下钻（防御口径）。
     *
     * @param rawRow 起始父行
     * @param out    收集输出集（增量并入）
     */
    void collectDescendants(int rawRow, Set<Integer> out) {
        List<Integer> kids = treeChildren.get(Integer.valueOf(rawRow));
        if (kids == null) return;
        for (Integer kid : kids) {
            if (!out.add(kid)) continue;
            collectDescendants(kid.intValue(), out);
        }
    }

    /**
     * 手术式删除数据行（A4；门面 {@code AstTable.removeRows} 落点，包私有）。
     * 契约：removedSortedAsc 升序、去重、界内，且<b>级联闭合</b>（含每个成员的全部子孙
     * ——门面经 {@link #collectDescendants} 并集后传入）；否则存活行的父可能已被删，
     * parentRaw 重建会将其降级为根（不崩溃，语义未定义）。
     *
     * <p>随行手术（业务状态属于行记录，不随位置错挂、不残留悬挂）的模型侧 raw 键控状态：
     * {@link #parentRaw}（平行数组重建）、{@link #treeChildren}（重建，保子登记序）、
     * C7 {@link #expanded} 与树形 {@link #treeExpanded}（摘除+平移）、{@link #spans}
     * （spanKey 平移+摘除）、{@link #rowStatus}（平移+摘除）；{@code treeMode} 按
     * 「存在 parentRaw ≥ 0 登记」激活口径重估（树登记清空即回平表）。raw 行拼接 +
     * {@code dataVersion++}（合计缓存失效；rebuildView 末段会再自增，双跳只多失效一次
     * 无害）+ {@link #rebuildView()}（viewGen++ 使桥行映射缓存失效、分页重切、模型侧
     * 选择清空并通知）。内核侧键控层（编辑覆盖层/脏行/撤销栈/格行底墨色）由门面先行经
     * {@code AstTableCore.remapKernelStateForRemoval} 在旧键空间平移。</p>
     *
     * @param removedSortedAsc 最终删除集（升序；含级联子孙）
     */
    void removeRowsInternal(int[] removedSortedAsc) {
        if (removedSortedAsc.length == 0) return;   // 防御：门面已拦空集
        int n = raw.size();
        int[] map = rawRemoveMap(removedSortedAsc, n);
        boolean[] removed = new boolean[n];
        for (int r : removedSortedAsc) removed[r] = true;
        // raw 拼接（保序单遍）
        List<Object[]> kept = new ArrayList<Object[]>(n - removedSortedAsc.length);
        for (int i = 0; i < n; i++) if (!removed[i]) kept.add(raw.get(i));
        raw.clear();
        raw.addAll(kept);
        // parentRaw 重建：级联闭合 ⇒ 存活行的父必存活（map[父] ≥ 0）
        int[] oldParent = parentRaw;
        int[] newParent = new int[raw.size()];
        for (int i = 0; i < n; i++) {
            if (removed[i]) continue;
            newParent[map[i]] = oldParent[i] < 0 ? -1 : map[oldParent[i]];
        }
        parentRaw = newParent;
        // treeChildren 重建（升序扫存活行 = 子登记序保持）
        treeChildren.clear();
        for (int i = 0; i < n; i++) {
            if (removed[i]) continue;
            int p = oldParent[i];
            if (p < 0) continue;
            List<Integer> kids = treeChildren.get(Integer.valueOf(map[p]));
            if (kids == null) { kids = new ArrayList<Integer>(); treeChildren.put(Integer.valueOf(map[p]), kids); }
            kids.add(Integer.valueOf(map[i]));
        }
        // treeMode 重估（激活口径：存在 parentRaw ≥ 0 的登记）
        treeMode = false;
        for (int p : parentRaw) if (p >= 0) { treeMode = true; break; }
        // C7/树形展开集：摘除+平移
        remapRemoveSet(map, expanded);
        remapRemoveSet(map, treeExpanded);
        // spans / rowStatus：摘除+平移（与 moveRow 同口径，删行多一层「被删键摘除」）
        if (!spans.isEmpty()) {
            Map<Long, int[]> sp = new HashMap<Long, int[]>(spans.size());
            for (Map.Entry<Long, int[]> e : spans.entrySet()) {
                int r = (int) (e.getKey() >> 16);
                if (r < 0 || r >= n || map[r] < 0) continue;
                sp.put(spanKey(map[r], (int) (e.getKey() & 0xFFFFL)), e.getValue());
            }
            spans.clear();
            spans.putAll(sp);
        }
        if (!rowStatus.isEmpty()) {
            Map<Integer, Status> st = new HashMap<Integer, Status>(rowStatus.size());
            for (Map.Entry<Integer, Status> e : rowStatus.entrySet()) {
                int r = e.getKey().intValue();
                if (r < 0 || r >= n || map[r] < 0) continue;
                st.put(Integer.valueOf(map[r]), e.getValue());
            }
            rowStatus.clear();
            rowStatus.putAll(st);
        }
        dataVersion++;   // raw 改写 = 聚合输入变更（F08 缓存失效点）
        rebuildView();
    }

    /** raw 键控集合按删行映射重排（被删键摘除；空集合零开销）。 */
    private static void remapRemoveSet(int[] map, Set<Integer> set) {
        if (set.isEmpty()) return;
        Set<Integer> out = new HashSet<Integer>(set.size());
        for (Integer k : set) {
            int v = map[k.intValue()];
            if (v >= 0) out.add(Integer.valueOf(v));
        }
        set.clear();
        set.addAll(out);
    }

    /** 复位树形状态（setRows/clearRows 整体替换共用）：登记/模式/子表/展开集全部归零。
     *  C7 {@link #expanded} 详情展开集一并清空——展开按 raw 行键控，整体替换后残留旧
     *  索引会把详情行错挂到新数据行（桥模型自检曾为它打「先收起残余展开」变通补丁，
     *  现行为修正后已删）。与 treeExpanded 同口径：安全优先。
     *  1.x「clearRows 不清 expanded」行为废止（CHANGELOG 有记录）。 */
    private void resetTreeState() {
        treeMode = false;
        treeChildren.clear();
        treeExpanded.clear();
        expanded.clear();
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
    public int viewRowCount() { return viewCount; }

    /**
     * 将<b>模型</b>视图行号转换为原始行号（模型视图 = 模型侧排序/筛选/分页后的行序）。
     * <p>注意：门面 {@code AstTable} 的数据视图行号（{@code getSelectedRows}/{@code getValueAt}
     * 口径）另计内核表头漏斗筛选与展开详情行——门面行号请用 {@code AstTable.rawRowOf(int)}，
     * 漏斗筛选下本方法错位（A4 终审 I2）。</p>
     *
     * @param v 视图行索引
     * @return 对应的原始行号
     * @throws IndexOutOfBoundsException 如果 v 超出有效范围
     */
    public int rawRowOf(int v) {
        if (v < 0 || v >= viewCount) throw new IndexOutOfBoundsException("view row " + v);
        return view[v];
    }

    /**
     * 全量视图序中查找原始行（2026-11-05 批二；scrollToRow 页号计算用）：
     * 全量序 = 筛选+排序后、分页切片<b>前</b>的行序——与 {@link #rawRowOf(int)} 的区别
     * 在于不受当前页切片影响。
     *
     * @param rawRow 原始行号
     * @return 全量视图序（0 基）；不在全量序（被筛选隐藏）返回 -1
     */
    public int fullViewIndexOf(int rawRow) {
        for (int i = 0; i < fullViewCount; i++) {
            if (fullView[i] == rawRow) return i;
        }
        return -1;
    }

    /**
     * 获取视图行 v 在叶子列 leafCol 上的值。
     *
     * @param v       视图行索引
     * @param leafCol 叶子列索引
     * @return 该单元格的值
     */
    public Object getValueAtView(int v, int leafCol) {
        if (v < 0 || v >= viewCount) throw new IndexOutOfBoundsException("view row " + v);
        return raw.get(view[v])[leafCol];
    }

    /**
     * 按 raw 行取模型原值（内核撤销/重做判定「编辑值是否已回到原值」用——
     * 回到原值时摘除覆盖层条目与脏标记，避免 commit 产生 old==new 的空通知）。
     * 包私有：仅内核消费，非公开 API。
     *
     * @param rawRow  原始行索引
     * @param leafCol 叶子列索引
     * @return 模型原值
     */
    Object getValueAtRaw(int rawRow, int leafCol) {
        return raw.get(rawRow)[leafCol];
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

    // --- 分页（客户端内建）---

    /**
     * 分页树模式守卫（Wave3 ③ 3.3 抽出）：{@link #setPageSize(int)} 与门面
     * {@code AstTable.setPageSize} 前置校验共用——树模式抛 IAE（消息为既有口径逐字
     * 不变；门面先校验后收口编辑会话，树模式 IAE 不动会话——checkRowValues 同式）。
     *
     * @throws IllegalArgumentException 如果当前处于树模式
     */
    void checkPagingAllowed() {
        if (isTreeMode())
            throw new IllegalArgumentException("树模式不支持分页（V1 边界，分页仅对平表）");
    }

    /**
     * 设置客户端分页大小（每页行数），触发视图重建（选择清空——与排序/筛选同口径）。
     *
     * <p>切片发生在视图重建链末段：<b>筛选 → 排序 → 切片 {@code [(page-1)*size, page*size)}</b>。
     * 开启后 {@link #viewRowCount()} 语义 = 当前页行数，全部视图派生物（选择 / 表尾合计
     * {@link #getSummary(int)} / 门面导出等）随之按当前页取值。页号语义：保持当前页号，
     * 数据量变化时越界钳到最后一页（{@link #rebuildView()} 末段统一钳制）。</p>
     *
     * <p>{@code size <= 0} 关闭分页（默认态）：视图恢复筛选/排序全量，页号归 1，
     * 行为与未开启分页逐位一致。重复设置同值无特殊处理（照常重建）。</p>
     *
     * <p><b>V1 边界</b>：树模式（{@link #isTreeMode()} 为 true，即存在 parentRaw &ge; 0 的
     * 树形登记）不支持分页——本方法抛 {@link IllegalArgumentException}（AntD 分页也只对平表）。
     * 反向组合（分页开启后再登记树形行）防御性处理：树分支视图不切片，分页实际失效。</p>
     *
     * @param size 每页行数；<= 0 关闭分页
     * @throws IllegalArgumentException 如果当前处于树模式
     */
    public void setPageSize(int size) {
        checkPagingAllowed();   // Wave3 ③ 3.3：守卫抽包私有共用（消息逐字不变）
        this.pageSize = size;
        rebuildView();
    }

    /**
     * 获取当前分页大小。
     *
     * @return 每页行数；<= 0（默认 0）表示分页关闭
     */
    public int getPageSize() { return pageSize; }

    /**
     * 切换到指定页（1 基），触发视图重建（选择清空——与排序/筛选同口径）。
     * 越界钳制：下界钳到 1；上界在 {@link #rebuildView()} 末段按当前数据量统一钳到
     * 最后一页（空表钳到 1）。分页关闭时本调用无可见效果（页号存储后在重建中归 1）。
     *
     * @param p 目标页号（1 基）
     */
    public void setPage(int p) {
        this.page = Math.max(1, p);
        rebuildView();
    }

    /**
     * 获取当前页号（1 基；分页关闭或空表时恒 1）。
     *
     * @return 当前页号
     */
    public int getPage() { return page; }

    /**
     * 获取总页数（按当前筛选/排序后的全量行数与分页大小计算）。
     * 分页关闭或空表时返回 1。
     *
     * @return 总页数（>= 1）
     */
    public int getPageCount() { return pageCount; }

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
        return v >= 0 && v < viewCount && expanded.contains(view[v]);
    }

    /**
     * 获取当前展开的视图行数量（用于布局高度计算）。
     *
     * @return 已展开的行数
     */
    public int expandedCount() {
        int c = 0;
        for (int i = 0; i < viewCount; i++) if (expanded.contains(view[i])) c++;
        return c;
    }

    // --- 树形层级（V2 树表格，spec §2.2 查询与展开 API）---

    /**
     * 是否处于树模式（spec §2.1 激活口径：存在 parentRaw ≥ 0 的登记）。
     * 纯平表恒 false，走既有路径（渲染与行为逐值同旧，零回归红线）。
     *
     * @return true 如果至少一行以 parentRaw ≥ 0 登记
     */
    public boolean isTreeMode() { return treeMode; }

    /**
     * 获取原始行的父行原始索引。
     *
     * @param rawRow 原始行索引
     * @return 父行原始索引；-1 = 根/平表；越界返回 -1
     */
    public int parentOf(int rawRow) {
        return (rawRow < 0 || rawRow >= parentRaw.length) ? -1 : parentRaw[rawRow];
    }

    /**
     * 获取原始行的层级深度（沿父链逐级上溯）。
     *
     * @param rawRow 原始行索引
     * @return 层级深度；根/平表 = 0；越界返回 0
     */
    public int depthOf(int rawRow) {
        int d = 0;
        for (int p = parentOf(rawRow); p >= 0; p = parentOf(p)) d++;
        return d;
    }

    /**
     * 判断原始行是否登记了子行。
     *
     * @param rawRow 原始行索引
     * @return true 如果存在子行
     */
    public boolean hasChildren(int rawRow) { return treeChildren.containsKey(rawRow); }

    /**
     * 判断原始行的树形子层是否展开（{@link #treeExpanded} 独立于 C7 展开集）。
     *
     * @param rawRow 原始行索引
     * @return true 如果已展开
     */
    public boolean isTreeExpanded(int rawRow) { return treeExpanded.contains(rawRow); }

    /**
     * 切换原始行的树形展开状态（视图重建走树分支；viewGen 随 rebuildView 自增）。
     * 越界静默返回（口径同 C7 {@link #toggleExpanded(int)}）；无子行 no-op。
     *
     * @param rawRow 原始行索引
     */
    public void toggleTreeExpanded(int rawRow) {
        if (rawRow < 0 || rawRow >= raw.size()) return;
        if (!hasChildren(rawRow)) return;
        if (treeExpanded.contains(rawRow)) treeExpanded.remove(rawRow); else treeExpanded.add(rawRow);
        rebuildView();
    }

    /**
     * 设置原始行的树形展开状态。
     * 无子行或状态未变化时 no-op（不动视图、不清选择）。
     *
     * @param rawRow 原始行索引
     * @param on     true = 展开，false = 收起
     * @throws IllegalArgumentException 如果 rawRow 越界（消息附违规值）
     */
    public void setRowExpanded(int rawRow, boolean on) {
        if (rawRow < 0 || rawRow >= raw.size())
            throw new IllegalArgumentException("rawRow (" + rawRow + ") 越界（当前 raw 行数 " + raw.size() + "）");
        if (!hasChildren(rawRow) || isTreeExpanded(rawRow) == on) return;
        if (on) treeExpanded.add(rawRow); else treeExpanded.remove(rawRow);
        rebuildView();
    }

    /**
     * 展开全部已登记父行（视图实际变化才重建——无变化时不清选择）。
     */
    public void expandAll() {
        boolean changed = false;
        for (Integer p : treeChildren.keySet()) if (treeExpanded.add(p)) changed = true;
        if (changed) rebuildView();
    }

    /**
     * 收起全部已展开父行（无展开状态时空操作）。
     */
    public void collapseAll() {
        if (treeExpanded.isEmpty()) return;
        treeExpanded.clear();
        rebuildView();
    }

    // --- 合计行（C8）---

    /**
     * 列聚合器接口：对当前视图中的行在指定叶子列上求值。
     * 用于表尾合计行的数值计算。
     *
     * <p><b>纯函数约定</b>：{@link #getSummary(int)} 的结果按 (leafCol, 数据代数) 缓存
     * （F08 性能修复——表尾每 paint 逐列查询，不缓存则每列全量重建行集重跑聚合），
     * 同一数据代数内聚合器只会被调用一次。因此聚合器<b>必须是纯函数</b>：对同一行集与
     * 列索引恒返回相同结果（内建 SUM/AVG/COUNT 均满足）；依赖外部可变状态或返回随机/
     * 时变值的聚合器会拿到缓存的首算值。</p>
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
        /**
         * 求和聚合：对视图中指定叶列的数值求和（无可聚合值返回空串；整数值结果返回 Integer）。
         *
         * @param rows 当前视图行
         * @param leafCol 叶列下标
         * @return 求和结果或空串
         */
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
        /**
         * 平均聚合：对视图中指定叶列的数值求算术平均（无可聚合值返回空串）。
         *
         * @param rows 当前视图行
         * @param leafCol 叶列下标
         * @return 平均值或空串
         */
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
        /**
         * 计数聚合：返回当前视图的行总数。
         *
         * @param rows 当前视图行
         * @param leafCol 叶列下标（未使用）
         * @return 行数（Integer）
         */
        public Object apply(List<Object[]> rows, int leafCol) { return Integer.valueOf(rows.size()); }
    };

    /**
     * 注册列聚合器。
     * 注册后表尾合计行将显示该列的聚合结果。agg 为 null 时默认使用 SUM。
     * 注册/覆盖均使 {@link #getSummary(int)} 缓存按新聚合器重算（数据代数自增）。
     *
     * @param leafCol 叶子列索引
     * @param agg     聚合器；为 null 时默认使用求和
     * @throws IndexOutOfBoundsException 如果 leafCol 超出有效范围
     */
    public void setSummary(int leafCol, Aggregator agg) {
        if (leafCol < 0 || leafCol >= leafCount()) throw new IndexOutOfBoundsException("leafCol " + leafCol);
        summaries.put(leafCol, agg == null ? SUM : agg);
        dataVersion++;   // 聚合器身份变更 = 聚合输入变更（F08 缓存失效点）
    }

    /**
     * 清空所有聚合器。
     * 清空后 {@link #getSummary(int)} 对全部列返回空字符串（数据代数自增，缓存失效）。
     */
    public void clearSummary() {
        summaries.clear();
        dataVersion++;   // 聚合器注册变更（F08 缓存失效点）
    }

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
     * <p><b>结果缓存（F08 性能修复）</b>：表尾合计行每 paint 逐列调用本方法，而聚合需
     * 全量遍历视图行（行集 List 重建 + 聚合器扫描，O(view)/列/paint）。结果按
     * (leafCol, 数据代数) memo——同一数据代数内同列重复查询直接返回缓存值（同引用），
     * 行数据/筛选/排序/分页/树展开/聚合器注册任一变更（数据代数自增）即整体失效重算。
     * 这要求聚合器为纯函数（见 {@link Aggregator} javadoc 的纯函数约定）。
     * 编辑覆盖层不写回本模型，编辑提交不触发失效（合计按模型原值，既有语义不变）。</p>
     *
     * @param leafCol 叶子列索引
     * @return 聚合结果
     */
    public Object getSummary(int leafCol) {
        Aggregator a = summaries.get(leafCol);
        if (a == null) return "";
        if (summaryCacheVersion != dataVersion) {
            summaryCache.clear();
            summaryCacheVersion = dataVersion;
        }
        Integer key = Integer.valueOf(leafCol);
        if (summaryCache.containsKey(key)) return summaryCache.get(key);   // 命中：跳过行集重建与聚合
        List<Object[]> rows = new ArrayList<Object[]>(viewCount);
        for (int i = 0; i < viewCount; i++) rows.add(raw.get(view[i]));
        Object result = a.apply(rows, leafCol);
        summaryCache.put(key, result);
        return result;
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
     * long：rawRow 占高 48 位、leafCol 占低 16 位。旧 int 位拼键 {@code (rawRow << 16) | leafCol}
     * 在 rawRow ≥ 65536 时高位截断——row 65536 的键与 row 0 相同，span 互相覆盖。
     */
    private static long spanKey(int rawRow, int leafCol) {
        return ((long) rawRow << 16) | (leafCol & 0xFFFFL);
    }

    /**
     * 依据当前 filter + sort 重建视图索引（F08 去装箱：{@code int[]} 单遍填充）。
     * 平表分支：先筛选 raw → 单遍填充 base（int[]，计数游标）→ 排序（激活时）→
     * 赋值给 view（既有口径逐值不动）。树分支（spec §2.3）：自根 DFS（登记序），
     * 只下钻 {@code treeExpanded} 已展开父层；兄弟集合按既有 sortLeaf/sortDir 比较
     * 器递归重排（父定子随）；筛选自上而下裁剪（节点不过 → 整棵子树不入视图）。
     * 分页（客户端内建）：平表且 pageSize > 0 时在排序结果上切片
     * {@code [(page-1)*size, page*size)}（arraycopy 前移，免 subList 装箱拷贝），页号
     * 越界钳到最后一页（末段统一钳——筛选/排序/数据变化后保持页号、只钳越界）；
     * 树模式不切片（V1 边界，防御性失效）。
     * 清空当前选择（单选和多选），并通知选择监听（2.0：addRow/setRows/sort/filter/
     * 树展开变更经此路径清空选择时，门面得以同步清空 UI 侧选择，1.x 口径）。
     */
    private void rebuildView() {
        int[] base = new int[raw.size()];
        int n;
        if (treeMode) {
            n = rebuildTreeView(base);
        } else {
            n = 0;
            for (int i = 0; i < raw.size(); i++) {
                if (filter == null || filter.test(raw.get(i))) base[n++] = i;
            }
            sortFlatView(base, n);
        }
        // 批二：全量序留档（筛选+排序后、切片<b>前</b>的 base——view 本体切片后不可反推，
        // scrollToRow 页号计算用；分页关闭时与 view 前段等值，冗余无扰）
        fullView = n == 0 ? new int[0] : java.util.Arrays.copyOf(base, n);
        fullViewCount = n;
        if (pageSize > 0 && !treeMode) {
            int full = n;
            pageCount = Math.max(1, (full + pageSize - 1) / pageSize);
            if (page > pageCount) page = pageCount;   // 越界钳到最后一页（空表钳 1）
            int from = (page - 1) * pageSize;
            int to = Math.min(from + pageSize, full);
            if (from > 0) System.arraycopy(base, from, base, 0, to - from);   // 切片段前移（单遍）
            n = to - from;
        } else {
            pageCount = 1;
            page = 1;   // 分页关闭页号归位（重新开启从页 1 起）
        }
        view = base;
        viewCount = n;
        viewGen++;
        dataVersion++;   // view 改写 = 聚合输入变更（F08 缓存失效点；rebuildView 是 view 的唯一落点）
        selectedViewRow = -1;
        selectedViewRows.clear();
        fireSelectionChanged();
    }

    /**
     * 树分支视图重建：取根集合（登记序）→ 兄弟排序 → 逐根 DFS 填充 int[]。
     * 未展开父的整棵子树不入视图；filter.test 不过的节点连同子树整体裁剪（自上而下）。
     *
     * @param out 输出数组（容量 ≥ raw 行数）
     * @return 填充的视图行数
     */
    private int rebuildTreeView(int[] out) {
        List<Integer> roots = new ArrayList<Integer>();
        for (int i = 0; i < parentRaw.length; i++) if (parentRaw[i] < 0) roots.add(i);
        sortSiblings(roots);
        int n = 0;
        for (Integer root : roots) n = dfsTreeView(root, out, n);
        return n;
    }

    /** 树 DFS 单节点：筛选裁剪 → 入视图 → 已展开才下钻子层（兄弟递归排序，父定子随）。
     *  游标 n 透传返回（DFS 总写入量 ≤ raw 行数，无越界）。 */
    private int dfsTreeView(int rawRow, int[] out, int n) {
        if (filter != null && !filter.test(raw.get(rawRow))) return n;   // 自上而下裁剪
        out[n++] = rawRow;
        if (!treeExpanded.contains(rawRow)) return n;
        List<Integer> kids = treeChildren.get(rawRow);
        if (kids == null) return n;
        List<Integer> ordered = new ArrayList<Integer>(kids);
        sortSiblings(ordered);
        for (Integer kid : ordered) n = dfsTreeView(kid, out, n);
        return n;
    }

    /**
     * 平表视图段排序（F08 去装箱：view 改 int[] 后平表分支的排序落点）。
     * 与旧 {@code Collections.sort(base)} 同比较器同口径、同稳定性（TimSort），
     * 排序结果逐值不变；装箱仅发生在排序激活的重建路径（用户点排序时一次），
     * 逐帧读取零装箱。无排序时零开销直过。
     */
    private void sortFlatView(int[] a, int n) {
        if (sortDir == SortDir.NONE || sortLeaf < 0) return;
        final int col = sortLeaf;
        Integer[] boxed = new Integer[n];
        for (int i = 0; i < n; i++) boxed[i] = Integer.valueOf(a[i]);
        Arrays.sort(boxed, 0, n, new Comparator<Integer>() {
            /**
             * 平表排序比较器：按 sortLeaf 列值比较（compareValues 口径），DESC 方向取反。
             *
             * @param x 行下标 x
             * @param y 行下标 y
             * @return 比较结果（方向已按 sortDir 翻转）
             */
            public int compare(Integer x, Integer y) {
                int c = compareValues(raw.get(x)[col], raw.get(y)[col]);
                return sortDir == SortDir.ASC ? c : -c;
            }
        });
        for (int i = 0; i < n; i++) a[i] = boxed[i];
    }

    /**
     * 兄弟集合按既有排序口径重排（spec §2.3-2）：无排序时保持原序（登记序/DFS 产出的
     * 父随序）；排序激活时用 sortLeaf/sortDir 比较器（与平表分支同一 compareValues 口径）。
     * 树模式兄弟递归排序专用（平表全局扁平排序在 {@link #sortFlatView(int[], int)}，
     * int[] 去装箱落点）——两处比较器语义一处维护（同 compareValues + 同方向翻转）。
     */
    private void sortSiblings(List<Integer> siblings) {
        if (sortDir == SortDir.NONE || sortLeaf < 0) return;
        final int col = sortLeaf;
        Collections.sort(siblings, new Comparator<Integer>() {
            /**
             * 树模式兄弟排序比较器：与平表排序同一 compareValues 口径与方向翻转（一处维护）。
             *
             * @param a 行下标 a
             * @param b 行下标 b
             * @return 比较结果
             */
            public int compare(Integer a, Integer b) {
                int c = compareValues(raw.get(a)[col], raw.get(b)[col]);
                return sortDir == SortDir.ASC ? c : -c;
            }
        });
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
     * @throws IndexOutOfBoundsException 如果 v 超出有效范围（v &lt; -1 或 v &gt;= viewRowCount()）
     */
    public void setSelectedViewRow(int v) {
        if (v < -1 || v >= viewCount) throw new IndexOutOfBoundsException("view row " + v);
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
        if (v < 0 || v >= viewCount) return;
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
        if (selectedViewRows.size() == viewCount) selectedViewRows.clear();
        else for (int i = 0; i < viewCount; i++) selectedViewRows.add(i);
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

    // --- 树形层级（V2 树表格）自检 ---

    /**
     * 运行模型自检（需 {@code java -ea}）。
     * 覆盖树形三层登记与视图口径（spec §6-2/3/4/5 模型级）：收起=根集、expand 后含子、
     * depthOf/hasChildren/parentOf 父链、兄弟递归排序父定子随、筛选自上而下裁剪（双向）、
     * 展开 API（toggle/setRowExpanded/expandAll/collapseAll）与 viewGen 自增、
     * IAE 三例附值、纯平表 rebuild 逐值同旧（对照实例）；
     * 客户端分页（默认关闭零变化、页切片/页数/钳制、排序/筛选联动、关闭恢复、空表、树模式 IAE）、
     * moveRow 行重排（行拖拽排序模型落点：数据与 raw 键控状态随行移动、原位 no-op、
     * 越界抛、选择清空通知、树模式 IAE）。
     */
    static void selfCheck() {
        // --- addRows 批量登记（缺陷：逐行 addRow 每行 rebuildView → 万行导入 O(n²)）---
        AstTableModel bm = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 80), new AstTableColumn("B", 80)));
        java.util.List<Object[]> batch = new ArrayList<Object[]>();
        batch.add(new Object[]{"a", 1});
        batch.add(new Object[]{"b", 2});
        bm.addRows(batch);
        assert bm.rawRowCount() == 2 && bm.viewRowCount() == 2 : "addRows 后 2 行";
        assert "a".equals(bm.getValueAtView(0, 0)) && "b".equals(bm.getValueAtView(1, 0))
            : "addRows 顺序保持（登记序）";
        int bmBefore = bm.rawRowCount();
        batch.add(null);
        boolean bmThrew = false;
        try { bm.addRows(batch); } catch (IllegalArgumentException e) { bmThrew = true; }
        assert bmThrew : "null 行应整批拒绝（事务性）";
        assert bm.rawRowCount() == bmBefore : "拒绝后零半更新";

        // --- span 键碰撞回归：rawRow ≥65536 时旧 int 位拼键高位溢出，row 65537 与 row 0 键碰撞 ---
        java.util.List<Object[]> bulk = new ArrayList<Object[]>();
        for (int i = 0; i < 65536; i++) bulk.add(new Object[]{"填充" + i, i});
        bm.addRows(bulk);   // 共 65538 行（0..65537）
        assert bm.rawRowCount() == 65538 : "bulk addRows 行数";
        bm.setSpan(0, 0, 2, 1);
        bm.setSpan(65536, 0, 1, 2);   // (65536<<16) 截断为 int 低位全 0 → 与 key(0,0) 碰撞
        assert bm.getSpan(0, 0)[0] == 2 && bm.getSpan(0, 0)[1] == 1
            : "row 65536 的 span 不得覆盖 row 0（旧 int 键高位溢出碰撞）, got row0="
              + java.util.Arrays.toString(bm.getSpan(0, 0));
        assert bm.getSpan(65536, 0)[0] == 1 && bm.getSpan(65536, 0)[1] == 2
            : "高行 span 正常登记";

        // --- 三层登记：默认全收起（视图 = 根集）；expand 后子行入视图 ---
        // 注：树形登记统一用 addRow(parent, new Object[]{...}) 形式——与平表
        // addRow(Object...) 重载在「数值首参 + varargs」下歧义（JLS 15.12.2.5），
        // 显式数组使编译器在定长阶段唯一选定树形重载。
        AstTableModel tm = new AstTableModel(Arrays.asList(
            new AstTableColumn("物料", 120), new AstTableColumn("数量", 80)));
        int bom0 = tm.addRow(-1, new Object[]{"成品A", 1});
        int bom1 = tm.addRow(bom0, new Object[]{"部件B", 2});
        int bom2 = tm.addRow(bom1, new Object[]{"零件C", 4});
        int bom3 = tm.addRow(-1, new Object[]{"成品D", 1});
        assert bom0 == 0 && bom1 == 1 && bom2 == 2 && bom3 == 3
            : "addRow(parent,...) 返回新行 raw 索引";
        assert tm.isTreeMode() : "任一 parent ≥ 0 登记即树模式";
        assert tm.parentOf(1) == 0 && tm.parentOf(2) == 1 && tm.parentOf(0) == -1 && tm.parentOf(3) == -1
            : "parentOf 父链（-1=根）";
        assert tm.depthOf(0) == 0 && tm.depthOf(1) == 1 && tm.depthOf(2) == 2 && tm.depthOf(3) == 0
            : "depthOf 根=0 沿父链";
        assert tm.hasChildren(0) && tm.hasChildren(1) && !tm.hasChildren(2) && !tm.hasChildren(3)
            : "hasChildren 按登记";
        assert !tm.isTreeExpanded(0) && !tm.isTreeExpanded(1) : "初始全收起";
        assert tm.viewRowCount() == 2 : "收起 = 根集（2 根）, got " + tm.viewRowCount();
        assert tm.rawRowOf(0) == 0 && tm.rawRowOf(1) == 3 : "收起视图 = 登记序根行";

        int g0 = tm.viewGen;
        tm.toggleTreeExpanded(0);
        assert tm.viewGen == g0 + 1 : "树展开变更 viewGen 自增";
        assert tm.viewRowCount() == 3 : "expand 后含子, got " + tm.viewRowCount();
        assert tm.rawRowOf(1) == 1 : "子行紧随父行";
        assert !tm.isTreeExpanded(1) && tm.viewRowCount() == 3 : "未展开父不下钻（孙层不入视图）";
        tm.setRowExpanded(1, true);
        assert tm.viewRowCount() == 4 && tm.rawRowOf(2) == 2 : "setRowExpanded 展开中间层（孙入视图）";
        // 无子 no-op：视图与 viewGen 均不动
        int g1 = tm.viewGen;
        tm.toggleTreeExpanded(2);
        tm.setRowExpanded(3, true);
        assert tm.viewGen == g1 : "无子行 toggle/setRowExpanded no-op（viewGen 不自增）";
        assert !tm.isTreeExpanded(2) && !tm.isTreeExpanded(3) : "无子行展开状态不变";
        // setRowExpanded(false)：收起父行整棵子树出视图
        tm.setRowExpanded(0, false);
        assert tm.viewRowCount() == 2 && tm.rawRowOf(0) == 0 && tm.rawRowOf(1) == 3
            : "收起后整棵子树出视图（两根保留，子/孙不入视图）";
        tm.setRowExpanded(0, true);
        assert tm.viewRowCount() == 4 : "重新展开还原 DFS 序";
        // expandAll / collapseAll
        tm.collapseAll();
        assert tm.viewRowCount() == 2 && !tm.isTreeExpanded(0) && !tm.isTreeExpanded(1)
            : "collapseAll 回根集";
        tm.expandAll();
        assert tm.viewRowCount() == 4 && tm.rawRowOf(0) == 0 && tm.rawRowOf(1) == 1
            && tm.rawRowOf(2) == 2 && tm.rawRowOf(3) == 3 : "expandAll 全展开（DFS 登记序）";
        tm.collapseAll();

        // --- 兄弟排序：父定子随（既有比较器只对兄弟集合递归重排）---
        AstTableModel sm = new AstTableModel(Arrays.asList(
            new AstTableColumn("名称", 120), new AstTableColumn("值", 80)));
        sm.addRow(-1, new Object[]{"R1", 2});
        sm.addRow(0, new Object[]{"R1-b", 9});
        sm.addRow(0, new Object[]{"R1-a", 1});
        sm.addRow(-1, new Object[]{"R2", 1});
        sm.addRow(3, new Object[]{"R2-b", 5});
        sm.addRow(3, new Object[]{"R2-a", 6});
        sm.setRowExpanded(0, true);
        sm.setRowExpanded(3, true);
        sm.sort(1, AstTableModel.SortDir.ASC);
        // 根层升序 R2(1)<R1(2)；子层独立升序：R1→[R1-a,R1-b]、R2→[R2-b(5),R2-a(6)]
        assert sm.rawRowOf(0) == 3 && sm.rawRowOf(1) == 4 && sm.rawRowOf(2) == 5
            && sm.rawRowOf(3) == 0 && sm.rawRowOf(4) == 2 && sm.rawRowOf(5) == 1
            : "兄弟递归排序、子随父（父定子随）, view="
              + java.util.Arrays.toString(java.util.Arrays.copyOf(sm.view, sm.viewCount));
        sm.sort(1, AstTableModel.SortDir.DESC);
        assert sm.rawRowOf(0) == 0 && sm.rawRowOf(1) == 1 && sm.rawRowOf(2) == 2
            && sm.rawRowOf(3) == 3 && sm.rawRowOf(4) == 5 && sm.rawRowOf(5) == 4
            : "降序整树翻转仍父定子随";
        sm.sort(1, AstTableModel.SortDir.NONE);
        assert sm.rawRowOf(0) == 0 && sm.rawRowOf(1) == 1 && sm.rawRowOf(2) == 2
            && sm.rawRowOf(3) == 3 && sm.rawRowOf(4) == 4 && sm.rawRowOf(5) == 5
            : "NONE 还原登记序";

        // --- 筛选自上而下裁剪（spec §2.3-3 双向）---
        AstTableModel fmx = new AstTableModel(Arrays.asList(
            new AstTableColumn("名称", 120), new AstTableColumn("值", 80)));
        fmx.addRow(-1, new Object[]{"根", 0});
        fmx.addRow(0, new Object[]{"子", 1});
        fmx.addRow(1, new Object[]{"孙", 2});
        fmx.expandAll();
        assert fmx.viewRowCount() == 3 : "筛选前置：全展开 3 行";
        fmx.filter(r -> "子".equals(r[0]));
        assert fmx.viewRowCount() == 0 : "父不过滤 → 子树整体隐藏（子匹配亦随父隐藏）, got " + fmx.viewRowCount();
        fmx.filter(r -> "根".equals(r[0]) || "孙".equals(r[0]));
        assert fmx.viewRowCount() == 1 && fmx.rawRowOf(0) == 0
            : "父过子不过 → 父在子隐（自上而下裁剪）";
        fmx.clearFilter();
        assert fmx.viewRowCount() == 3 : "清筛选还原";

        // --- IAE 三例（附违规值）---
        boolean threw = false;
        try { sm.addRow(99, new Object[]{"x", 1}); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("99");
        }
        assert threw : "parent 未先行登记 IAE 附违规值";
        threw = false;
        try { sm.addRow(-2, new Object[]{"x", 1}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "parent < -1 IAE";
        threw = false;
        try { sm.setRowExpanded(99, true); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("99");
        }
        assert threw : "setRowExpanded 越界 IAE 附违规值";

        // --- 纯平表逐值同旧（对照实例；全 -1 登记走既有分支零回归）---
        AstTableColumn cn = new AstTableColumn("姓名", 120);
        AstTableColumn ca = new AstTableColumn("年龄", 80);
        AstTableModel old = new AstTableModel(Arrays.asList(cn, ca));
        old.addRow("a", 1);
        old.addRow("c", 3);
        old.addRow("b", 2);
        AstTableModel flat = new AstTableModel(Arrays.asList(cn, ca));
        flat.addRow(-1, new Object[]{"a", 1});
        flat.addRow(-1, new Object[]{"c", 3});
        flat.addRow(-1, new Object[]{"b", 2});
        assert !flat.isTreeMode() : "全 -1 登记仍为平表口径";
        assert flat.viewRowCount() == old.viewRowCount() : "平表视图行数同旧";
        for (int i = 0; i < 3; i++) assert flat.rawRowOf(i) == old.rawRowOf(i) : "平表视图序同旧";
        flat.sort(1, AstTableModel.SortDir.DESC);
        old.sort(1, AstTableModel.SortDir.DESC);
        for (int i = 0; i < 3; i++)
            assert flat.rawRowOf(i) == old.rawRowOf(i)
                && flat.getValueAtView(i, 0).equals(old.getValueAtView(i, 0))
                : "平表排序后逐值同旧";
        flat.filter(r -> ((Number) r[1]).intValue() > 1);
        old.filter(r -> ((Number) r[1]).intValue() > 1);
        assert flat.viewRowCount() == old.viewRowCount() && flat.rawRowOf(0) == old.rawRowOf(0)
            : "平表筛选后逐值同旧";
        flat.clearFilter();
        flat.collapseAll();
        flat.expandAll();
        assert flat.viewRowCount() == 3 : "平表上展开 API no-op（无子行）";

        // --- setRows/clearRows 整体替换复位树状态（平行数组随写入口同步）---
        List<Object[]> data = new ArrayList<Object[]>();
        data.add(new Object[]{"n", 1});
        tm.setRows(data);
        assert !tm.isTreeMode() && tm.viewRowCount() == 1 && tm.parentOf(0) == -1
            : "setRows 平表替换复位树状态";
        tm.clearRows();
        assert !tm.isTreeMode() && tm.viewRowCount() == 0 : "clearRows 复位树状态";

        // --- 客户端内建分页（模型层切片：筛选→排序→切片）---
        AstTableModel pm = new AstTableModel(Arrays.asList(
            new AstTableColumn("名称", 120), new AstTableColumn("值", 80)));
        java.util.List<Object[]> prows = new ArrayList<Object[]>();
        for (int i = 0; i < 25; i++) prows.add(new Object[]{"r" + i, i});
        pm.addRows(prows);
        assert pm.getPageSize() == 0 && pm.getPage() == 1 && pm.getPageCount() == 1
            : "分页默认关闭（getPageSize=0 / page=1 / pageCount=1）";
        assert pm.viewRowCount() == 25 : "分页关闭时全量 25 行（默认态零变化）";
        pm.setPageSize(10);
        assert pm.viewRowCount() == 10 && pm.getPageCount() == 3 && pm.getPage() == 1
            : "pageSize=10 → 首页 10 行 / 共 3 页";
        assert pm.rawRowOf(0) == 0 && pm.rawRowOf(9) == 9 : "页 1 = raw [0,10)";
        pm.setPage(2);
        assert pm.getPage() == 2 && pm.viewRowCount() == 10 && pm.rawRowOf(0) == 10
            : "页 2 首行 = raw 第 11 行（rawRowOf(0)==10）";
        pm.setPage(3);
        assert pm.viewRowCount() == 5 && pm.rawRowOf(0) == 20 : "末页 5 行（25 % 10）";
        pm.setPage(99);
        assert pm.getPage() == 3 : "setPage 越界钳到最后一页";
        pm.setPage(0);
        assert pm.getPage() == 1 : "setPage 下界钳到 1";
        // 排序先于切片：页 1 = 全序前 10（升序值 0..9）
        pm.sort(1, AstTableModel.SortDir.ASC);
        assert pm.getPage() == 1 && pm.viewRowCount() == 10 : "排序触发重建仍钳页 1";
        int pprev = Integer.MIN_VALUE;
        for (int v = 0; v < 10; v++) {
            int val = ((Number) pm.getValueAtView(v, 1)).intValue();
            assert val > pprev : "分页 + 排序：页内为全序前 10, got " + val;
            pprev = val;
        }
        // 筛选收缩钳页：末页上筛到 2 行 → 页号钳回 1（保持页号语义 + 越界钳制）
        pm.setPage(3);
        pm.filter(r -> ((Number) r[1]).intValue() < 2);   // 值 0,1 → 2 行
        assert pm.getPage() == 1 && pm.viewRowCount() == 2 && pm.getPageCount() == 1
            : "筛选后页号钳到唯一页";
        pm.clearFilter();
        assert pm.getPage() == 1 && pm.getPageCount() == 3
            : "清筛选回 3 页（钳过的页号不回跳）";
        // 关闭分页恢复全量
        pm.setPageSize(0);
        assert pm.viewRowCount() == 25 && pm.getPageCount() == 1 && pm.getPage() == 1
            : "setPageSize(0) 关闭分页恢复全量 25 行";
        // 空表 + 分页：1 页 0 行（页号不越界）
        AstTableModel pe = new AstTableModel(Arrays.asList(
            new AstTableColumn("名称", 120), new AstTableColumn("值", 80)));
        pe.setPageSize(10);
        assert pe.getPageCount() == 1 && pe.getPage() == 1 && pe.viewRowCount() == 0
            : "空表分页 = 1 页 0 行";
        // 树模式组合：V1 不支持（AntD 分页也只对平表）——IAE
        AstTableModel ptree = new AstTableModel(Arrays.asList(
            new AstTableColumn("名称", 120), new AstTableColumn("值", 80)));
        int ptreeRoot = ptree.addRow(-1, new Object[]{"父", 1});
        ptree.addRow(ptreeRoot, new Object[]{"子", 2});
        boolean ptreeThrew = false;
        try { ptree.setPageSize(10); } catch (IllegalArgumentException e) { ptreeThrew = true; }
        assert ptreeThrew : "树模式 setPageSize 应抛 IllegalArgumentException";

        // --- 合计缓存（F08）：getSummary 按 (leafCol, dataVersion) memo——命中同引用，mutator 后失效重算 ---
        AstTableModel scm = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 80), new AstTableColumn("B", 80)));
        scm.addRow("a", 1); scm.addRow("b", 2);
        scm.setSummary(1, SUM);
        Object s1 = scm.getSummary(1);
        assert Integer.valueOf(3).equals(s1) : "F08 SUM=3";
        assert scm.getSummary(1) == s1 : "F08 缓存命中：数据未变更时同引用（免行集重建与聚合）";
        scm.addRow("c", 7);   // 行数据变更 → 失效重算
        assert Integer.valueOf(10).equals(scm.getSummary(1)) : "F08 addRow 后合计重算=10";
        scm.filter(r -> ((Number) r[1]).intValue() > 2);   // 筛选 → 失效（仅剩 c=7）
        assert Integer.valueOf(7).equals(scm.getSummary(1)) : "F08 筛选后合计=7";
        scm.sort(0, AstTableModel.SortDir.ASC);   // 排序 → 失效（值集不变仍 7）
        assert Integer.valueOf(7).equals(scm.getSummary(1)) : "F08 排序后重算仍 7";
        scm.clearFilter();
        scm.setSummary(1, AVG);   // 聚合器变更 → 失效
        assert Double.valueOf(10.0 / 3).equals(scm.getSummary(1)) : "F08 换 AVG 后重算";
        scm.setSummary(1, null);   // 覆盖回 SUM → 失效
        scm.setPageSize(2);   // 分页切片 → 失效
        scm.setPage(2);
        assert Integer.valueOf(7).equals(scm.getSummary(1)) : "F08 分页后合计按当前页（页 2 仅 c=7）";
        // F08 去装箱：int[] + viewCount——分页切片后有效段以 viewCount 界定（越段抛界，防读陈旧尾段）
        assert scm.viewRowCount() == 1 && scm.rawRowOf(0) == 2 : "F08 分页后视图段 = 页内行";
        boolean f08Range = false;
        try { scm.rawRowOf(1); } catch (IndexOutOfBoundsException e) { f08Range = true; }
        assert f08Range : "F08 去装箱：越 viewCount 读取抛 IndexOutOfBoundsException（不读陈旧尾段）";
        scm.clearSummary();
        assert "".equals(scm.getSummary(1)) : "F08 clearSummary 后空串";
        assert "".equals(scm.getSummary(0)) : "F08 未注册列恒空串";

        // --- moveRow（行拖拽排序模型落点）：数据 + raw 键控状态随行移动；树模式 IAE ---
        AstTableModel mm = new AstTableModel(Arrays.asList(cn, ca));
        mm.addRow("a", 1);
        mm.addRow("b", 2);
        mm.addRow("c", 3);
        mm.moveRow(0, 2);   // [a,b,c] → [b,c,a]
        assert "b".equals(mm.getValueAtView(0, 0)) && "c".equals(mm.getValueAtView(1, 0))
            && "a".equals(mm.getValueAtView(2, 0)) : "moveRow(0,2) → [b,c,a]";
        mm.moveRow(2, 0);   // [b,c,a] → [a,b,c]
        assert "a".equals(mm.getValueAtView(0, 0)) && "b".equals(mm.getValueAtView(1, 0))
            && "c".equals(mm.getValueAtView(2, 0)) : "moveRow(2,0) 还原 [a,b,c]";
        int mmGen = mm.viewGen;
        mm.moveRow(1, 1);   // 原位 no-op
        assert mm.viewGen == mmGen : "from == to 无操作（viewGen 不自增、视图不动）";
        boolean mmThrew = false;
        try { mm.moveRow(-1, 0); } catch (IndexOutOfBoundsException e) { mmThrew = true; }
        assert mmThrew : "moveRow from 越界应抛 IndexOutOfBoundsException";
        mmThrew = false;
        try { mm.moveRow(0, 9); } catch (IndexOutOfBoundsException e) { mmThrew = true; }
        assert mmThrew : "moveRow to 越界应抛 IndexOutOfBoundsException";
        // raw 键控状态随行移动：expanded / rowStatus / span 键重排
        mm.setRowStatus(0, Status.WARNING);
        mm.setSpan(0, 0, 2, 1);
        mm.toggleExpanded(0);
        mm.moveRow(0, 2);   // 携带状态的 raw0（a）移到 raw2
        assert mm.isExpanded(2) && !mm.isExpanded(0) : "展开标记随行移动（raw0 → raw2）";
        assert mm.getRowStatus(2) == Status.WARNING && mm.getRowStatus(0) == Status.DEFAULT
            : "行状态随行移动（raw0 → raw2）";
        assert mm.getSpan(2, 0)[0] == 2 && mm.getSpan(0, 0)[0] == 1
            : "span 键随行移动（锚点 raw0 → raw2）";
        // 视图重建口径：清空模型侧选择 + SelectionListener 通知（与 sort/filter 同口径）
        final int[] mmSel = {0};
        mm.addSelectionListener(new SelectionListener() {
            /** 自检探针：moveRow 触发选择监听计数。 */
            public void selectionChanged() { mmSel[0]++; }
        });
        mm.setSelectedViewRow(0);
        int mmSelBefore = mmSel[0];
        mm.moveRow(2, 0);   // [b,c,a] → [a,b,c]（携带状态的 a 回到 raw0）
        assert mm.getSelectedViewRow() == -1 && mm.getSelectedViewRows().isEmpty()
            : "moveRow 视图重建清空选择";
        assert mmSel[0] > mmSelBefore : "moveRow 通知 SelectionListener";
        assert mm.isExpanded(0) && mm.getRowStatus(0) == Status.WARNING
            : "再移回后状态还原到 raw0";
        // --- 批次A清理① 1.3：moveRow 越界键原样保留（core remapUndoStackForRemoval 同款语义）——
        // setRowStatus/setSpan 只拒负数不拒上界，越界 raw 键可达；无界 map[k] 取值 AIOOBE
        // 且抛在 raw 已移、键控层未平移之间（半更新态）---
        AstTableModel mo = new AstTableModel(Arrays.asList(cn, ca));
        mo.addRow("a", 1); mo.addRow("b", 2); mo.addRow("c", 3);
        mo.setRowStatus(9, Status.WARNING);   // 越界 raw 键（9 > n-1）
        mo.setSpan(9, 0, 2, 1);               // 越界锚点 span
        mo.moveRow(0, 2);                     // 现状：rowStatus remap map[9] AIOOBE
        assert "b".equals(mo.getValueAtView(0, 0)) && "c".equals(mo.getValueAtView(1, 0))
            && "a".equals(mo.getValueAtView(2, 0))
            : "1.3 moveRow(0,2) → [b,c,a]（越界键不阻断平移）";
        assert mo.getRowStatus(9) == Status.WARNING : "1.3 越界 rowStatus 键原样保留";
        assert mo.getSpan(9, 0)[0] == 2 : "1.3 越界 span 键原样保留";
        mo.setRowStatus(1, Status.SUCCESS);   // 界内键对照（同批）
        mo.moveRow(0, 2);                     // [b,c,a] → [c,a,b]
        assert mo.getRowStatus(0) == Status.SUCCESS : "1.3 界内键照常平移（raw1 → raw0）";
        assert mo.getRowStatus(9) == Status.WARNING : "1.3 越界键仍原样保留（平移不动）";
        // 树模式 IAE（V1 边界：父行先行登记的 raw 序为树结构不变量）
        AstTableModel mtree2 = new AstTableModel(Arrays.asList(cn, ca));
        int mtRoot = mtree2.addRow(-1, new Object[]{"父", 1});
        mtree2.addRow(mtRoot, new Object[]{"子", 2});
        mmThrew = false;
        try { mtree2.moveRow(0, 1); } catch (IllegalArgumentException e) { mmThrew = true; }
        assert mmThrew : "树模式 moveRow 应抛 IllegalArgumentException";

        System.out.println("AstTableModel self-check OK");
    }

    /**
     * 自检入口（{@code java -ea -cp out org.swelement.ui.AstTableModel}）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
