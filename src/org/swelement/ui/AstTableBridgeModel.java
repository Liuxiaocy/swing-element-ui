package org.swelement.ui;

import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/**
 * {@link AstTableModel} → Swing {@link javax.swing.table.TableModel} 桥（AstTable 2.0 Task 1/4）。
 *
 * <p>包私有适配器：让 javax.swing {@link javax.swing.JTable} / {@link javax.swing.table.TableRowSorter}
 * 能直接消费自研 {@link AstTableModel} 的视图数据。门面（Task 2）持本桥装配 JTable。</p>
 *
 * <h3>行映射契约（读旧 AstTable 源码核实，行为必须与旧实现一致）</h3>
 * <ul>
 *   <li>{@link #getRowCount()} = {@code src.viewRowCount() + src.expandedCount()}，
 *       与旧 {@code AstTable.getRowCount()}（AstTable.java:266）同口径。</li>
 *   <li><b>展开行</b>：旧实现在已展开数据行的<b>正下方</b>绘制一个 EXPAND_H 高的详情区块
 *       （AstTable.BodyView.paintExpandRow），即展开行紧跟其数据行、恰占 1 行；
 *       排序/筛选后展开行随其数据行移动。桥行序 = 旧视觉行序：
 *       view 行 v → 数据行；若 v 已展开，紧随 1 行展开详情行，然后才是 v+1。</li>
 *   <li><b>展开行内容</b>：旧实现展开区块文本/renderer 由 AstTable 的
 *       {@code expandTextFn}/{@code expandRenderer} 按<b> raw 行号</b>取值（不从 model 取）。
 *       桥提供等价访问 {@link #setExpandText(Function)}：展开详情行的
 *       {@link #getValueAt(int, int)} 在第 0 列返回展开文本，其余列返回 ""。
 *       组件级 renderer（旧 expandRenderer）是门面职责，不属模型桥。</li>
 *   <li><b>数据行值</b>：委托 {@link AstTableModel#getValueAtView(int, int)}，
 *       与旧 {@code AstTable.getValueAt(row, col)} 同源。</li>
 *   <li>{@link AstTableModel#expandedCount()} 是视图口径（只统计当前视图中可见的展开行）；
 *       本桥行遍历用 {@link AstTableModel#isExpandedView(int)}，与之严格一致。</li>
 * </ul>
 *
 * <h3>变更通知（读源结论：AstTableModel 无任何通知机制）</h3>
 * <p>{@link AstTableModel} 既无自研 listener 也无 Swing EventListenerList，所有变更
 * （addRow/setRows/clearRows/sort/filter/toggleExpanded…）均<b>静默</b>修改内部状态。
 * 因此本桥无法被动感知 src 变更，提供 {@link #syncFromSource()} 主动刷新：
 * 内部触发 {@code fireTableDataChanged()} 通知 JTable 整表重取数据。
 * 门面（Task 2）必须在<b>每次修改 src 之后</b>调用一次 {@link #syncFromSource()}
 * （时机等价于旧 AstTable 各写方法末尾的 {@code revalidate(); repaint();}）。</p>
 *
 * <h3>行映射缓存（2.0 性能修复）</h3>
 * <p>桥行 → 视图行的定位曾逐次 O(view) 全视图扫描，是大数据量导出/排序/过滤超时的根因；
 * 现缓存于 {@code bridgeMapView}，以 {@code src.viewGen} 结构代数判失效、读时惰性重建
 * （代数自增点覆盖 view/expanded 的全部改写点，不失真论证见 {@link #syncBridgeMap()}），
 * 单次访问 O(1)。缓存的正确性不依赖 {@link #syncFromSource()} 被调用。</p>
 *
 * <h3>线程模型</h3>
 * <p>与 AstTableModel/JTable 一致：仅在 EDT 上使用。</p>
 *
 * @see AstTableModel
 * @see AstTable
 */
class AstTableBridgeModel extends AbstractTableModel {

    /** 被桥接的数据源模型。 */
    private final AstTableModel src;

    /** 展开行文本渲染函数（按 raw 行返回字符串）；null 表示未设置，展开行值返回 ""。 */
    private Function<Integer, String> expandTextFn = null;

    /**
     * 桥行 → 视图行映射缓存（2.0 性能修复：治愈 {@code locate} 逐次 O(view) 全视图扫描——
     * 修复前导出/排序/过滤在 3.2 万行时为 O(n²)，百秒级超时）。
     * 编码与旧 {@link #locate} 逐位一致：数据行 = 视图行号 v（≥0），
     * 展开详情行 = {@code -(v)-1}（<0）。数组长度恒等于
     * {@code src.viewRowCount() + src.expandedCount()}，故 {@link #getRowCount()}
     * 直接取长度（同时治愈其逐次 O(view) 的 {@code expandedCount} 扫描）。
     */
    private int[] bridgeMapView = new int[0];

    /** {@link #bridgeMapView} 构建时的 {@code src.viewGen}；不等即失效（初值 -1 强制首访构建）。 */
    private int bridgeMapGen = -1;

    /**
     * 创建桥接模型。
     *
     * @param src 数据源模型，不能为 null
     * @throws IllegalArgumentException 如果 src 为 null
     */
    AstTableBridgeModel(AstTableModel src) {
        if (src == null) throw new IllegalArgumentException("src must not be null");
        this.src = src;
    }

    // --- TableModel 契约 ---

    /**
     * 桥行数 = 视图行数 + 展开详情行数（与旧 {@code AstTable.getRowCount()} 同口径）。
     * 树模式互斥（spec §5）：详情行不产出，桥行数 = 视图行数（见 {@link #syncBridgeMap()}）。
     *
     * @return 数据行数与展开详情行数之和（树模式即视图行数）
     */
    @Override public int getRowCount() {
        syncBridgeMap();
        return bridgeMapView.length;
    }

    /**
     * 列数 = 叶子列数（多级表头按深度优先拍平，与旧 {@code AstTable.getColumnCount()} 同口径）。
     *
     * @return 叶子列数量
     */
    @Override public int getColumnCount() {
        return src.leafCount();
    }

    /**
     * 列名 = 对应叶子列标题（{@link AstTableColumn#title}）。
     *
     * @param column 叶子列索引
     * @return 列标题
     * @throws IndexOutOfBoundsException 如果 column 超出有效范围
     */
    @Override public String getColumnName(int column) {
        List<AstTableColumn> leaves = src.getLeafColumns();
        if (column < 0 || column >= leaves.size()) throw new IndexOutOfBoundsException("column " + column);
        return leaves.get(column).title;
    }

    /**
     * 获取桥行 row、叶子列 column 处的值。
     * <ul>
     *   <li>数据行：委托 {@link AstTableModel#getValueAtView(int, int)}（含排序/筛选后的视图映射）。</li>
     *   <li>展开详情行：第 0 列返回 {@link #setExpandText(Function)} 按 raw 行计算的展开文本
     *       （未设置或函数返回 null 时为 ""），其余列返回 ""。</li>
     * </ul>
     *
     * @param row    桥行索引（含展开详情行的交错行序）
     * @param column 叶子列索引
     * @return 单元格值
     * @throws IndexOutOfBoundsException 如果 row 或 column 超出有效范围
     */
    @Override public Object getValueAt(int row, int column) {
        if (column < 0 || column >= getColumnCount()) throw new IndexOutOfBoundsException("column " + column);
        int located = locate(row);
        if (located >= 0) return src.getValueAtView(located, column);
        int rawRow = src.rawRowOf(-(located + 1));
        if (column == 0 && expandTextFn != null) {
            String text = expandTextFn.apply(rawRow);
            return text == null ? "" : text;
        }
        return "";
    }

    // --- 展开行标记与行映射（供门面/renderer 使用）---

    /**
     * 判断桥行 row 是否为「展开详情行」（即旧实现中数据行下方的展开区块）。
     * 数据行（含已展开的数据行本身）返回 false。
     * 越界返回 false（口径同 {@link AstTableModel#isExpandedView(int)}）。
     *
     * @param row 桥行索引
     * @return true 如果该行是展开详情行
     */
    public boolean isExpandedRow(int row) {
        if (row < 0 || row >= getRowCount()) return false;
        return locate(row) < 0;
    }

    /**
     * 桥行 row → 其所属的 src 视图行号。
     * 数据行返回自身视图行号；展开详情行返回其所属数据行的视图行号。
     * 排序/筛选后仍正确（locate 按当前视图遍历）。
     *
     * @param row 桥行索引
     * @return 所属的 src 视图行号
     * @throws IndexOutOfBoundsException 如果 row 超出有效范围
     */
    public int viewRowOf(int row) {
        int located = locate(row);
        return located >= 0 ? located : -(located + 1);
    }

    /**
     * 桥行 row → 其对应的 src 原始（raw）行号。
     * 数据行返回其数据来源的 raw 行；展开详情行返回其所属数据行的 raw 行
     * （与旧 paintExpandRow 按 raw 行取展开内容一致，供门面切换展开/取展开 renderer）。
     *
     * @param row 桥行索引
     * @return 对应的原始行号
     * @throws IndexOutOfBoundsException 如果 row 超出有效范围
     */
    public int rawRowOf(int row) {
        return src.rawRowOf(viewRowOf(row));
    }

    // --- 树形层级透传（V2 树表格，spec §2 最小面）---
    // 内核（AstTableCore）持 src 直取同款查询；桥面按「桥行口径消费方统一入口」补齐透传，
    // 全部按 raw 行语义直 delegation，无本地状态（树状态唯一写口在模型）。

    /** 是否树模式（任一 parentRaw ≥ 0 登记；见 {@link AstTableModel#isTreeMode()}）。 */
    public boolean isTreeMode() { return src.isTreeMode(); }

    /** 原始行层级深度（根 = 0，见 {@link AstTableModel#depthOf(int)}）。 */
    public int depthOf(int rawRow) { return src.depthOf(rawRow); }

    /** 原始行是否登记了子行（见 {@link AstTableModel#hasChildren(int)}）。 */
    public boolean hasChildren(int rawRow) { return src.hasChildren(rawRow); }

    /** 原始行树形子层是否展开（独立于 C7 展开集，见 {@link AstTableModel#isTreeExpanded(int)}）。 */
    public boolean isTreeExpanded(int rawRow) { return src.isTreeExpanded(rawRow); }

    /** 切换原始行树形展开状态（见 {@link AstTableModel#toggleTreeExpanded(int)}；无子 no-op）。 */
    public void toggleTreeExpanded(int rawRow) { src.toggleTreeExpanded(rawRow); }

    // --- 展开内容访问（等价旧 AstTable.setRowExpandText）---

    /**
     * 设置展开行文本渲染函数（按 raw 行返回字符串），等价旧
     * {@code AstTable.setRowExpandText(Function)}。设置后展开详情行第 0 列的
     * {@link #getValueAt(int, int)} 返回该文本。传 null 清除（展开行值回到 ""）。
     * 设置会触发 {@code fireTableDataChanged()}（展开行显示内容变化）。
     *
     * @param fn 展开文本函数；null 表示清除
     */
    public void setExpandText(Function<Integer, String> fn) {
        this.expandTextFn = fn;
        fireTableDataChanged();
    }

    // --- 变更通知 ---

    /**
     * 从 src 主动同步并通知所有 TableModelListener（{@code fireTableDataChanged()}）。
     *
     * <p><b>为什么需要主动同步</b>：AstTableModel 无任何变更通知机制（读源核实：
     * 无 listener 字段、无 fire 方法，所有变更静默），本桥无法被动感知。
     * 门面必须在<b>每次修改 src 之后</b>调用本方法——addRow/setRows/clearRows/
     * sort/filter/clearFilter/toggleExpanded/setSpan/setRowStatus 等，
     * 时机等价于旧 AstTable 各写方法末尾的 {@code revalidate(); repaint();}。</p>
     */
    public void syncFromSource() {
        fireTableDataChanged();
    }

    /**
     * 行重排后的轻量同步（行拖拽排序）：{@code fireTableRowsUpdated(0, n-1)} —— UPDATE 行
     * 事件而非 {@link #syncFromSource()} 的全表数据事件：JTable 保留列结构（列宽不重算）与
     * 当前选择，按新行序重取受影响行取值；桥行映射经 {@code viewGen} 惰性重建
     * （{@link #syncBridgeMap()} 读时自愈，与通知无关）。
     */
    public void syncRowsMoved() {
        int n = getRowCount();
        if (n > 0) fireTableRowsUpdated(0, n - 1);
    }

    // --- 行定位核心 ---

    /**
     * 桥行定位（读 {@link #bridgeMapView} 缓存，O(1)；缓存失效时先 O(view) 重建一遍）。
     * 行序契约：对每个视图行 v 先产出数据行，若 v 已展开紧随 1 行展开详情行
     * （与旧的全视图遍历逐位一致，见 {@link #syncBridgeMap()}）。
     *
     * @param row 桥行索引
     * @return 数据行：视图行号 v（≥0）；展开详情行：{@code -(v)-1}（<0，解码用 {@code -(r+1)}）
     * @throws IndexOutOfBoundsException 如果 row 超出 [0, getRowCount())
     */
    private int locate(int row) {
        syncBridgeMap();
        if (row < 0 || row >= bridgeMapView.length)
            throw new IndexOutOfBoundsException("row " + row + " >= " + bridgeMapView.length);
        return bridgeMapView[row];
    }

    /**
     * 桥行映射缓存失效检查与惰性重建：{@code src.viewGen} 与缓存代数不一致时，
     * 按旧 {@code locate} 的同一行走序做一次 O(view) 单遍重建
     * （数据行产出 v，已展开则紧随产出 {@code -(v)-1}），同时填好行数（= 数组长度）。
     * 树模式互斥（spec §5）：树模式下详情行不产出（不渲染不命中的行结构落点）——
     * C7 expanded 仅剩直改模型可达，此时桥行集 = 纯视图行。
     *
     * <p><b>不会失真的论证</b>：映射仅由 src 的 {@code view}（顺序）、{@code expanded}
     * （视图内展开集）与 {@code treeMode}（详情行产出开关）决定，而模型侧每一处对三者的改写
     * 都伴随 {@code viewGen} 自增——{@code rebuildView()}（addRow/setRows/sort/filter/clearFilter
     * 的唯一落点，亦是 treeMode 翻转的必经点：addRow 登记 / setRows·clearRows 复位）、
     * {@code setRows} 的 {@code view.clear()} 后（覆盖校验异常的半更新态）、
     * {@code clearRows()}（原地清空）、{@code toggleExpanded()}（expanded 的唯一写点）。
     * 因此「映射可能变了 ⟹ viewGen 已变 ⟹ 下次读前必然重建」，与变更来自门面 refresh、
     * 内核 toggleExpandedAtViewRow 还是调用方直改模型无关（selfCheck 的直改路径亦被覆盖）。
     * 单值代数在 EDT 单线程模型下无竞态；int 溢出回卷需 2³² 次结构变更，不可达。</p>
     *
     * <p><b>代数盖戳的跨线程自愈（批次A② 2.2）</b>：失效检查与盖戳同用<b>入口捕获</b>的
     * {@code int gen = src.viewGen}，而非末尾重读。若构建期间有线程违背 EDT 契约并发改
     * 模型（viewGen 已变），盖上的仍是捕获的旧 gen——下次读必因「代数不等」重建，缓存
     * 至多短暂供出一版可判旧的映射（零成本自愈）。旧实现末尾重读 {@code src.viewGen}，
     * 会把「混合了两代数据」的缓存盖上新代数——错代盖戳后该缓存被视为有效、静默供值直至
     * 下次结构变更（挂死窗口）。EDT 单线程下捕获值与末尾重读恒等，本变更零行为差异；
     * 构造稳定复现「构建期间 gen 变化」的跨线程竞态测试与投入不成比例，以本论证 +
     * 常规回归（selfCheck 全量）承载。</p>
     */
    private void syncBridgeMap() {
        int gen = src.viewGen;   // 入口捕获：检查与盖戳同源（见方法 javadoc 自愈论证）
        if (bridgeMapGen == gen) return;
        boolean c7 = !src.isTreeMode();   // 树模式互斥：详情行不产出（平表逐值同旧）
        int n = src.viewRowCount();
        int[] map = new int[n + (c7 ? src.expandedCount() : 0)];
        int cursor = 0;
        for (int v = 0; v < n; v++) {
            map[cursor++] = v;
            if (c7 && src.isExpandedView(v)) map[cursor++] = -(v) - 1;
        }
        bridgeMapView = map;
        bridgeMapGen = gen;   // 盖构建前捕获的代数：构建期间并发变更 → 下次读发现不等即重建（自愈）
    }

    // --- Self-check ---

    /**
     * 运行桥模型自检（需 {@code java -ea}）。
     * 覆盖：构造守卫、行/列数映射（含展开行与多级表头）、值委托与排序视图映射、
     * 展开行标记/行映射/内容访问、展开行的视图口径（筛选）、
     * src 静默与 syncFromSource 生效、列名、JTable/TableRowSorter 消费冒烟、越界行为。
     */
    static void selfCheck() {
        // 构造守卫
        boolean threw = false;
        try { new AstTableBridgeModel(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null src 应抛 IllegalArgumentException";

        // --- 列名/列数：单级 + 多级表头（DFS 拍平）---
        AstTableColumn gCity = new AstTableColumn("城市", 120);
        AstTableColumn gStreet = new AstTableColumn("街道", 160);
        AstTableColumn gAddr = new AstTableColumn("地址", java.util.Arrays.asList(gCity, gStreet));
        AstTableModel srcM = new AstTableModel(java.util.Arrays.asList(
            new AstTableColumn("姓名", 120), gAddr, new AstTableColumn("年龄", 80)));
        AstTableBridgeModel brM = new AstTableBridgeModel(srcM);
        assert brM.getColumnCount() == 4 : "多级表头列数=叶子数4, got " + brM.getColumnCount();
        assert "姓名".equals(brM.getColumnName(0)) && "城市".equals(brM.getColumnName(1))
            && "街道".equals(brM.getColumnName(2)) && "年龄".equals(brM.getColumnName(3))
            : "列名按叶子 DFS 顺序";
        assert brM.getRowCount() == 0 : "初始 0 行";

        // --- 基础映射 + 值委托 ---
        AstTableColumn n = new AstTableColumn("姓名", 120);
        AstTableColumn a = new AstTableColumn("年龄", 80);
        AstTableModel src = new AstTableModel(java.util.Arrays.asList(n, a));
        AstTableBridgeModel br = new AstTableBridgeModel(src);
        assert br.getColumnCount() == 2 && "姓名".equals(br.getColumnName(0)) && "年龄".equals(br.getColumnName(1));
        assert br.getRowCount() == 0 : "0 行";
        src.addRow("张", 28);
        src.addRow("李", 34);
        src.addRow("王", 22);
        assert br.getRowCount() == 3 : "3 数据行";
        assert "张".equals(br.getValueAt(0, 0)) && Integer.valueOf(34).equals(br.getValueAt(1, 1))
            && "王".equals(br.getValueAt(2, 0)) : "值委托 getValueAtView";

        // --- 排序视图下 viewRow↔modelRow 转换 ---
        src.sort(1, AstTableModel.SortDir.DESC);
        assert br.getRowCount() == 3;
        assert Integer.valueOf(34).equals(br.getValueAt(0, 1)) && Integer.valueOf(22).equals(br.getValueAt(2, 1))
            : "桥行序跟随排序视图";
        assert br.viewRowOf(0) == 0 && br.viewRowOf(1) == 1 && br.viewRowOf(2) == 2
            : "无展开行时桥行=视图行（恒等）";
        assert br.rawRowOf(0) == 1 && br.rawRowOf(1) == 0 && br.rawRowOf(2) == 2 : "rawRowOf 还原 raw 行号";
        src.sort(1, AstTableModel.SortDir.NONE);

        // --- 展开行：紧跟数据行、占 1 行、标记与内容 ---
        br.setExpandText(r -> "展开#" + r);
        src.toggleExpanded(0); // 张展开
        assert src.expandedCount() == 1;
        assert br.getRowCount() == 4 : "展开后 +1 行（与旧 C7 口径一致）, got " + br.getRowCount();
        assert !br.isExpandedRow(0) && br.isExpandedRow(1) && !br.isExpandedRow(2) && !br.isExpandedRow(3)
            : "row1 为展开详情行";
        assert br.viewRowOf(1) == 0 && br.rawRowOf(1) == 0 : "展开详情行映射回所属数据行";
        assert "展开#0".equals(br.getValueAt(1, 0)) : "展开内容按 raw 行取值";
        assert "".equals(br.getValueAt(1, 1)) : "展开详情行非 0 列为空";
        assert "李".equals(br.getValueAt(2, 0)) : "展开行之后数据行右移";
        assert !br.isCellEditable(1, 0) : "桥只读";

        // 未设置展开文本时展开行值为 ""
        br.setExpandText(null);
        assert "".equals(br.getValueAt(1, 0)) : "无展开文本时为空";
        br.setExpandText(r -> "展开#" + r);

        // 两行都展开 + 收起一行
        src.toggleExpanded(1); // 李也展开 → 张/张展开/李/李展开
        assert br.getRowCount() == 5 : "两行展开=5 行";
        assert br.isExpandedRow(1) && br.isExpandedRow(3) : "两个展开详情行位置";
        assert "李".equals(br.getValueAt(2, 0)) && "展开#1".equals(br.getValueAt(3, 0));
        src.toggleExpanded(0); // 收起张 → 李/李展开/王... 等等：NONE 序=张,李,王；收起张 → 张/李/李展开/王
        assert br.getRowCount() == 4 : "收起后 -1";
        assert !br.isExpandedRow(1) && br.isExpandedRow(2) : "收起后展开详情行位置随之前移";

        // --- 展开行的视图口径：被筛选掉的展开行不计入 ---
        src.filter(row -> Integer.valueOf(34).equals(row[1])); // 只剩李（其展开仍计）
        assert src.viewRowCount() == 1 && src.expandedCount() == 1;
        assert br.getRowCount() == 2 : "筛选后行数=视图行+视图内展开行, got " + br.getRowCount();
        assert br.isExpandedRow(1) && "李".equals(br.getValueAt(0, 0));
        src.clearFilter();
        assert br.getRowCount() == 4 : "清筛选还原";

        // --- 排序 + 展开组合：展开详情行跟随其数据行移动 ---
        // 注：中文按 String 自然序（码点）排序，此处不假设具体次序，
        // 直接对任意排序结果断言「展开详情行紧跟其数据行且 raw 行一致」：
        src.sort(0, AstTableModel.SortDir.DESC);
        int rows = br.getRowCount();
        assert rows == 4 : "排序不改行数";
        for (int r = 0; r < rows; r++) {
            if (br.isExpandedRow(r)) {
                assert r > 0 && !br.isExpandedRow(r - 1) && br.rawRowOf(r) == br.rawRowOf(r - 1)
                    : "展开详情行必须紧跟其数据行且 raw 行一致";
            }
        }
        src.sort(1, AstTableModel.SortDir.NONE);
        src.clearRows();
        assert br.getRowCount() == 0 : "清空后 0 行";
        assert src.expandedCount() == 0 : "clearRows 必须清空详情展开集（展开按 raw 行键控，"
            + "残留旧索引会错挂到新数据行；旧 1.x「不清」行为废止）";

        // --- src 无通知机制：静默；syncFromSource 触发 fireTableDataChanged ---
        src.addRow("a", 1);
        src.addRow("b", 2);
        final int[] fired = {0};
        br.addTableModelListener(e -> fired[0]++);
        src.addRow("c", 3);
        assert fired[0] == 0 : "src 变更应静默（无通知机制）";
        assert br.getRowCount() == 3 : "行数方法实时派生自 src";
        br.syncFromSource();
        assert fired[0] == 1 : "syncFromSource 应触发 fireTableDataChanged";
        src.clearRows();
        br.syncFromSource();
        assert fired[0] == 2 && br.getRowCount() == 0 : "再次同步继续生效";
        br.setExpandText(null); // 清现场（也 fire，不计数）

        // --- JTable / TableRowSorter 消费冒烟（无头安全：不开窗）---
        AstTableModel src2 = new AstTableModel(java.util.Arrays.asList(n, a));
        src2.addRow("c", 3);
        src2.addRow("a", 1);
        src2.addRow("b", 2);
        AstTableBridgeModel br2 = new AstTableBridgeModel(src2);
        javax.swing.JTable jt = new javax.swing.JTable(br2);
        assert jt.getColumnCount() == 2 && jt.getRowCount() == 3 : "JTable 消费行/列数";
        assert "姓名".equals(jt.getColumnName(0)) : "JTable 取到列标题";
        br2.setExpandText(r -> "E#" + r);
        src2.toggleExpanded(0);
        assert jt.getRowCount() == 4 : "展开后 JTable 查询模型行数 +1";
        br2.setExpandText(null);
        javax.swing.table.TableRowSorter<AstTableBridgeModel> sorter =
            new javax.swing.table.TableRowSorter<AstTableBridgeModel>(br2);
        jt.setRowSorter(sorter);
        assert jt.getRowCount() == 4 : "无排序键时视图行=模型行";
        sorter.setSortKeys(java.util.Collections.singletonList(
            new javax.swing.RowSorter.SortKey(0, javax.swing.SortOrder.ASCENDING)));
        assert jt.getRowCount() == 4 : "排序后视图行数不变";
        boolean[] seen = new boolean[4];
        for (int i = 0; i < 4; i++) seen[jt.convertRowIndexToModel(i)] = true;
        for (boolean s : seen) assert s : "排序后模型行必须全覆盖";
        String first = String.valueOf(jt.getValueAt(0, 0));
        for (int i = 1; i < 4; i++)
            assert String.valueOf(jt.getValueAt(i, 0)).compareTo(first) >= 0 : "视图按 col0 升序";

        // --- 越界行为 ---
        threw = false;
        try { br2.getValueAt(99, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "row 越界应抛";
        threw = false;
        try { br2.getValueAt(-1, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "row 负数应抛";
        threw = false;
        try { br2.getValueAt(0, 2); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "column 越界应抛";
        threw = false;
        try { br2.getColumnName(2); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "getColumnName 越界应抛";
        assert !br2.isExpandedRow(99) : "isExpandedRow 越界返回 false（口径同 isExpandedView）";
        threw = false;
        try { br2.viewRowOf(99); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "viewRowOf 越界应抛";

        // --- V2 树表格：桥面树形透传冒烟（raw 行口径直 delegation，无本地状态）---
        AstTableModel tsrc = new AstTableModel(java.util.Arrays.asList(n, a));
        int tParent = tsrc.addRow(-1, new Object[]{"父", 1});
        tsrc.addRow(tParent, new Object[]{"子", 2});
        AstTableBridgeModel tbr = new AstTableBridgeModel(tsrc);
        assert tbr.isTreeMode() && tbr.depthOf(1) == 1 && !tbr.hasChildren(1) && tbr.hasChildren(0)
            : "树形透传查询与模型同源";
        assert tbr.getRowCount() == 1 : "收起 = 根集（桥行口径）";
        tbr.toggleTreeExpanded(0);
        assert tbr.isTreeExpanded(0) && tbr.getRowCount() == 2 : "透传 toggle 生效（视图重建随 viewGen）";

        // --- V2 树表格：C7 互斥行结构落点（spec §5）——树模式直改 expanded 也不产出详情行
        tsrc.toggleExpanded(0);   // 直改 C7 状态（树用户不可达路径；互斥必须在此也成立）
        assert tbr.getRowCount() == 2 : "树模式 C7 直改不产出详情行, got " + tbr.getRowCount();
        assert !tbr.isExpandedRow(1) : "树模式桥行 1 仍为数据行（非详情行）";

        System.out.println("AstTableBridgeModel self-check OK");
    }

    /**
     * 自检入口（{@code java -ea -cp out org.swelement.ui.AstTableBridgeModel}）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
