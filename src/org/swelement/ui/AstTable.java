package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 表格组件 — AstTable 2.0（JTable 内核门面，Task 3/4 门面切换）。
 *
 * <p>结构：AstTable（{@link AstContainerComponent}，BorderLayout）内含
 * <ul>
 *   <li>{@link AstTableCore}（CENTER）：真实 {@link JTable} + TableRowSorter 内核，
 *       mac 渲染层（无竖网格线、1px 行分隔 token、斑马/选中/hover 行底统一绘制层、
 *       表头底部分隔 + 排序 chevron、双击单元格编辑）；</li>
 *   <li>SummaryFooter（SOUTH）：合计行独立 {@link JComponent}（非 JTable 行，token 取色）。</li>
 * </ul>
 * 数据通路：{@link AstTableModel}（src，唯一数据源，本类 {@link #getModel()} 仍返回它）
 * → {@link AstTableBridgeModel}（桥，视图行/展开行交错映射）→ JTable。</p>
 *
 * <h3>行号语义（读 1.x 源码核实并保持兼容）</h3>
 * <p>本门面<b>公开 API 的行参数沿用 1.x 口径 = 数据视图行号</b>：只数数据行、
 * 展开详情行不占编号、筛选后只数可见行（1.x 的 {@code viewRowAtPoint} 对展开区返回 -1、
 * {@code setSelectedRow} 边界为 {@code model.viewRowCount()}，均为此口径）。
 * 内核桥行号为数据行与展开详情行<b>交错</b>编号，门面在公开 API 边界做双向互转
 * （{@link #bridgeRowOfDataRow} / {@link #dataRowOfBridgeRow}），调用方无感。
 * {@link #getRowCount()} 仍含展开详情行（= 1.x 口径：数据视图行 + 展开行），
 * 因此有展开行时 {@code getRowCount()} 可大于最大有效数据行号（1.x 既有怪癖，保留）。</p>
 *
 * <h3>语义变化申报（2.0 breaking / 行为变更）</h3>
 * <ol>
 *   <li><b>双击 = 进入单元格编辑（2.0 新增）</b>：1.x 双击行为是切换展开行；2.0 双击
 *       单元格进入文本编辑（Enter 提交 / Esc 取消），展开改为点击第一列行首 chevron。
 *       提交值写入内核编辑覆盖层（{@code raw 行 × 叶子列}），不写回
 *       {@link AstTableModel}（模型本体无写 API、不可变），取值口（渲染/过滤/
 *       {@link #getValueAt}）覆盖层优先，可经 {@code AstTableCore} 编辑监听做持久化。
 *       注（勘误债 2026-09-25）：模型另有 addRow/setRows/setSpan 等配置写 API——「不可变」指编辑通路不落模型。</li>
 *   <li><b>MULTIPLE 单击不再 toggle（Ctrl 才 toggle）</b>：1.x 多选模式单击即翻转选中；
 *       2.0 遵循 Swing 惯例——单击置选中（替换），Ctrl+单击 toggle，Shift 扩展区间，
 *       Ctrl+A 全选；展开详情行不可选。</li>
 *   <li><b>编辑值不参与排序键</b>：排序始终按 src 原始值比较（内核所有列
 *       {@code setSortable(false)}，表头点击走 {@code src.sort}）；编辑覆盖层只影响
 *       显示与取值，排序结果不受已编辑单元格影响。</li>
 * </ol>
 *
 * <h3>其他与 1.x 的差异</h3>
 * <ul>
 *   <li><b>删除三个内部视图类与访问器</b>（breaking）：{@code HeaderView / BodyView /
 *       FooterView} 与 {@code getHeaderView() / getBodyView() / getFooterView()}；
 *       手写交互（自管视口滚动、冻结带三段式 clip、表头筛选漏斗弹窗）随内核重做移除。</li>
 *   <li>冻结列：{@link AstTableColumn.Fixed} 元数据生效，内核冻结带渲染（T3 落地）；合并视觉：冻结带内锚点不渲染合并视觉（V1），滚动区锚点在冻结带边界钳制（P1-C②）。</li>
 *   <li>筛选：{@link #setFilter} 走内核 RowFilter（列包含匹配、多列 AND，与 1.x
 *       filterQueries 语义一致）；表头每列带筛选漏斗入口（P1-C③ 已重实现）：漏斗图标
 *       双色态（未筛选 placeholder 色/已筛选 primary 3:1 派生墨色）、窄列（&lt;44px）
 *       隐藏入口，点击弹出 AstPopover 筛选面板（输入预填当前 query + 确定/清除按钮，
 *       ENTER 提交，方向 DOWN），命中分流先于排序分支、不干扰表头排序与拖宽。
 *       V1 限制（spec §6）：无值域勾选列表筛选、无跨列联合筛选面板、无漏斗 hover
 *       tooltip、键盘直达漏斗不做（{@link #setFilter} API 为无障碍路径）。
 *       当前 query 可经 {@link #getColumnFilter} 查询。</li>
 *   <li>合并单元格：{@link #setSpan} 合并视觉已实现（两遍绘制；rowspan 跟随视图行序、跳过展开详情行、自定义 renderer 列截断，冻结带内锚点不渲染合并视觉（V1）而滚动区锚点在冻结带边界钳制——见 {@link #setSpan}）。</li>
 *   <li>空状态：rows==0（含筛选到 0 行）时 {@link #setEmptyComponent} 的组件显示于
 *       <b>视口中央</b>（表头仍可见）；1.x 为替换表体。</li>
 *   <li>视觉：容器白底 + primary 外边框改为内核 mac token 风格（无外边框、
 *       表头 fillBase 底），light 主题允许与旧表有差异（重做裁定）。</li>
 * </ul>
 *
 * <h3>模型侧状态 API（1.x 遗留）与 UI 状态的关系（2.0 申报）</h3>
 * <p>{@link AstTableModel} 自带的选择/展开状态口是 1.x 的模型侧状态，2.0 明确其与 UI 状态的
 * 关系如下：</p>
 * <ul>
 *   <li><b>选择（双向镜像，2.0 特性补齐 T1 恢复 1.x 模型侧语义）</b>：UI 选择状态以内核为准，
 *       读写走 {@link #getSelectedRow()} / {@link #setSelectedRow(int)} /
 *       {@link #getSelectedRows()} / {@link #setSelectedRows(int[])} /
 *       {@link #clearRowSelection()} / {@link #setSelectionMode(AstTableModel.SelectionMode)}。
 *       <b>UI → 模型</b>：内核选择变化经 {@code ListSelectionListener} <b>完整镜像</b>为模型侧
 *       选中视图行集合——1.x 模型口 {@code getSelectedViewRow / isSelectedView /
 *       getSelectedViewRows} 与 UI 读数一致（含多选全部行）。
 *       <b>模型 → UI</b>：模型侧选择写入口（{@code setSelectedViewRow /
 *       toggleSelectedViewRow / toggleSelectAll}）经 2.0 新增的
 *       {@link AstTableModel.SelectionListener} 轻量回调驱动内核选择
 *       （展开详情行与被筛选隐藏的行不可选，跳过；两个同步方向均有重入守卫，
 *       不会来回回灌）。数据重建（addRow/setRows/sort/filter/clearRows）清空模型侧选择时
 *       同步清空 UI 选择（1.x 口径）。
 *       <br><b>索引口径</b>：镜像值为<b>模型视图行（src 空间）</b>；筛选场景下与门面
 *       {@link #getSelectedRow()} / {@link #getSelectedRows()}（数据视图行口径）
 *       <b>可能不等</b>。</li>
 *   <li><b>展开（数据源在模型；树形有门面程序化 API，C7 详情行仅 chevron 点击）</b>：展开状态
 *       分两套独立系统（W14-T3 起门面程序化口只覆盖树形一套）——<b>树形</b> treeExpanded 集合
 *       （{@link #setRowExpanded(int, boolean)} / {@link #expandAll()} / {@link #collapseAll()}，
 *       门面委托模型后刷新内核视图）与 <b>C7 详情行</b> expanded 集合（桥按 {@code isExpandedView}
 *       交错出展开详情行；无程序化门面 API，仅由第一列行首 chevron 点击触发）。直改
 *       {@code model.toggleExpanded(raw)} / {@code model.setRowExpanded(…)} 不刷新内核视图
 *       （模型展开状态无变更通知；门面的 refresh 只在自身写 API 内调用）。</li>
 * </ul>
 *
 * <h3>主题同步</h3>
 * <p>沿用库内既定模式（{@link org.swelement.framework.AstAbstractComponent} 构造时注册
 * {@link ThemeManager.ThemeChangeListener}、{@code removeNotify} 时移除）：
 * 门面在 {@link #onThemeUpdated} 中同步内核（viewport 背景在内核构造时只设一次，
 * 主题切换必须显式重置，否则滞留旧色）并触发内核重绘。</p>
 *
 * <p>用法（与 1.x 兼容）：</p>
 * <pre>{@code
 *   AstTableColumn[] cols = {
 *       new AstTableColumn("姓名", 120),
 *       new AstTableColumn("年龄", 80, AstTable.Align.CENTER),
 *       new AstTableColumn("地址", 200),
 *   };
 *   AstTable table = new AstTable(cols);
 *   table.addRow("张三", 28, "北京市朝阳区");
 * }</pre>
 *
 * <p>线程模型：仅 EDT。设计要点：表头行高 44/36/32、数据行高 40/32/28（尺寸档位 R1）；
 * 有组列（带子列的列，{@link AstTableColumn#getChildren()} 非空）时表头渲染为两段式
 * ——组行（组单元格跨其全部子列宽、标题居中）+ 叶子行（叶子列标题 + 排序 chevron），
 * 行间 1px 分隔 token，表头总高度 = 2 × 行高（{@link #getHeaderHeight()}）；
 * 无组列时单行表头与既有像素完全一致。组列不支持排序（组行点击无效果，最小语义），
 * 组列所在叶子位置在叶子行画其子列自身标题、不重复画组标题（2.0 特性补齐 T2）。</p>
 *
 * <p>打印契约：本类实现 framework 侧 {@link org.swelement.framework.util.PrintableTable}
 * 接口（P2 备案兑现的依赖反转——{@code PrintUtil.printTable/previewTable} 参数为该接口，
 * framework util 包不再 import 本类）。契约义务：preferred 尺寸 = 全表（当前排序 + 过滤视图，
 * 见 {@link #getPreferredSize()}），打印为全表普通渲染（冻结带按普通列）。</p>
 *
 * @see AstTableCore
 * @see AstTableBridgeModel
 * @see AstTableModel
 * @see AstTableColumn
 */
public class AstTable extends AstContainerComponent implements org.swelement.framework.util.PrintableTable {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstTable.class);

    /**
     * 列文本对齐方式。
     */
    public enum Align { LEFT, CENTER, RIGHT }

    /**
     * 表格列（向后兼容的薄子类）。
     * 继承 {@link AstTableColumn}，保留旧的 2 参/3 参构造器。
     */
    public static final class Column extends AstTableColumn {
        /**
         * 创建列，左对齐。
         *
         * @param title 列标题
         * @param width 列宽度（≥ 24px）
         */
        public Column(String title, int width) { super(title, width); }
        /**
         * 创建列，指定对齐方式。
         *
         * @param title 列标题
         * @param width 列宽度（≥ 24px）
         * @param align 对齐方式
         */
        public Column(String title, int width, Align align) { super(title, width, align); }
    }

    // --- 尺寸档位（对齐 Element UI，与 1.x 同名同值）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    public static final AstTableModel.SelectionMode SELECTION_SINGLE = AstTableModel.SelectionMode.SINGLE;
    public static final AstTableModel.SelectionMode SELECTION_MULTIPLE = AstTableModel.SelectionMode.MULTIPLE;

    /** 各档位字体（S-9）：单元格/表尾为正文行文字 → 统一 small(14)，与 EP 表格 14px 对齐；
     *  表头字体在内核（同档 BOLD）。档位差异由行高/表头高承载，不再靠字号。 */
    private Font tierFont(int t) {
        return theme().getFontSmall();
    }

    /** 单元格水平内边距（表尾与内核同口径）。 */
    // 间距 S2：12→16（与 AstTableCore.CELL_PAD_X 四文件同源联动；表尾渲染/clip 公式自动跟随）。
    private static final int CELL_PAD_X = 16;

    // --- Fields ---
    /** 表格数据模型（唯一数据源，1.x 同名 API）。 */
    private final AstTableModel model;
    /** JTable 内核（Task 2/4 产物，门面委托目标）。 */
    private final AstTableCore core;
    /** 表尾合计行（表格下方独立 JComponent，有合计时可见）。 */
    private final SummaryFooter footer;
    /** 空状态宿主（视口中央承载 emptyComponent 的非透明包装）。 */
    private final JPanel emptyHost;
    /** 数据为空时显示于视口中央的组件（null = 保持空表头）。 */
    private JComponent emptyComponent;
    /** 门面筛选条件缓存（与内核 RowFilter 同源镜像；用于 getRowCount 的活派生）。 */
    private final Map<Integer, String> filterQueries = new HashMap<Integer, String>();
    /** 选择双向同步重入守卫：任一方向同步进行期间抑制反方向回灌（仅 EDT，单标志即可）。 */
    private boolean syncingSelection = false;
    /** 表体右键菜单（P1-C④；null = 未挂载）。 */
    private AstContextMenu contextMenu;
    /** 右键 popup-trigger 监听（挂载/撤销用同一实例，保证 removeMouseListener 精确配对）。 */
    private java.awt.event.MouseAdapter contextMenuTrigger;

    // --- Constructors ---
    /**
     * 创建表格，使用 {@link AstTableColumn} 列定义。
     *
     * @param cols 列定义数组，不能为 null、不能为空、不能包含 null 元素
     * @throws IllegalArgumentException 如果 cols 为 null、为空或包含 null 元素
     */
    public AstTable(AstTableColumn[] cols) {
        if (cols == null) throw failConstruction("cols must not be null");
        if (cols.length == 0) throw failConstruction("cols must have at least one column");
        try {
            this.model = new AstTableModel(Arrays.asList(cols));   // null 元素守卫在模型
        } catch (RuntimeException e) {
            throw failConstruction(e);   // 含 null 元素时模型抛 IllegalArgumentException
        }
        this.core = new AstTableCore(model);
        this.footer = new SummaryFooter();
        this.emptyHost = new JPanel(new BorderLayout());
        emptyHost.setOpaque(false);
        emptyHost.setFocusable(false);
        init();
    }
    /**
     * 创建表格，使用向后兼容的 {@link Column} 列定义。
     *
     * @param cols 列定义数组，不能为 null、不能为空
     * @throws IllegalArgumentException 如果 cols 为 null、为空或包含 null 元素
     */
    public AstTable(Column[] cols) {
        if (cols == null) throw failConstruction("cols must not be null");
        if (cols.length == 0) throw failConstruction("cols must have at least one column");
        AstTableColumn[] a = new AstTableColumn[cols.length];
        for (int i = 0; i < cols.length; i++) a[i] = cols[i];
        try {
            this.model = new AstTableModel(Arrays.asList(a));   // null 元素守卫在模型
        } catch (RuntimeException e) {
            throw failConstruction(e);   // 含 null 元素时模型抛 IllegalArgumentException
        }
        this.core = new AstTableCore(model);
        this.footer = new SummaryFooter();
        this.emptyHost = new JPanel(new BorderLayout());
        emptyHost.setOpaque(false);
        emptyHost.setFocusable(false);
        init();
    }
    /**
     * 创建表格，使用已有的 {@link AstTableModel}。
     *
     * @param model 数据模型，不能为 null
     * @throws IllegalArgumentException 如果 model 为 null
     */
    public AstTable(AstTableModel model) {
        if (model == null) throw failConstruction("model must not be null");
        this.model = model;
        this.core = new AstTableCore(model);
        this.footer = new SummaryFooter();
        this.emptyHost = new JPanel(new BorderLayout());
        emptyHost.setOpaque(false);
        emptyHost.setFocusable(false);
        init();
    }

    /**
     * 初始化容器布局：内核居中、表尾（合计行）置底；装配选择双向镜像
     * （UI → 模型完整镜像 + 模型 API → 驱动内核，2.0 特性补齐 T1 恢复 1.x 模型侧语义）。
     */
    private void init() {
        setLayout(new BorderLayout());
        add(core, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        applyFooterTier();
        // T1：内核选择变化 → 完整镜像到模型侧多选集合（getSelectedViewRows/isSelectedView 与 UI 一致）
        core.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) mirrorSelectionToModel();
        });
        // T1：模型侧选择写入口（toggleSelectAll 等）→ 驱动内核选择（1.x「模型口驱动 UI」语义恢复）
        model.addSelectionListener(new AstTableModel.SelectionListener() {
            /**
             * 模型选择变化监听：模型侧写入口（toggleSelectAll 等）反向驱动内核选择（模型口驱动 UI 语义）。
             */
            public void selectionChanged() { applyModelSelectionToCore(); }
        });
        // 行拖拽排序：内核拖拽落位（fromRaw/toRaw，重排后）→ 门面多播 RowDragListener
        core.setRowDragCallback(new RowDragListener() {
            /**
             * 内核拖拽回调桥：转发门面多播（raw 索引口径无需翻译）。
             *
             * @param fromRaw 拖拽起始 raw 行
             * @param toRaw 拖拽落位 raw 行
             */
            public void onRowDragged(int fromRaw, int toRaw) { fireRowDragged(fromRaw, toRaw); }
        });
    }

    /**
     * 把内核当前选择<b>完整镜像</b>到模型侧选择状态（T1，取代旧「最小行镜像」）：
     * 选中桥行 → src 视图行集合写入 {@link AstTableModel}（单选写 {@code selectedViewRow}、
     * 多选写整个集合），使 1.x 模型口 {@code getSelectedViewRows / isSelectedView} 读数与
     * UI 一致。镜像写入期间由 {@link #syncingSelection} 守卫，模型回调不会回灌内核；
     * 与模型侧现状等值时跳过（免写免回调）。数据源被直改后选中行可能越界，越界行跳过不写。
     */
    private void mirrorSelectionToModel() {
        if (syncingSelection) return;
        Set<Integer> sel = new HashSet<Integer>();
        try {
            for (int br : core.getSelectedRows()) {
                if (core.bridge.isExpandedRow(br)) continue;    // 展开详情行不可选，防御性跳过
                int v = core.bridge.viewRowOf(br);
                if (v >= 0 && v < model.viewRowCount()) sel.add(v);
            }
        } catch (IndexOutOfBoundsException stale) {
            return;   // 行集被直改而内核视图未刷新（模型静默直改窗口），内核读数不可信，跳过本事件
        }
        if (model.getSelectedViewRows().equals(sel)) return;    // 已一致（含同为空）
        syncingSelection = true;
        try {
            model.setSelectedViewRow(-1);                       // 先清（合法值，不抛）
            for (Integer v : sel) model.toggleSelectedViewRow(v);
        } finally {
            syncingSelection = false;
        }
    }

    /**
     * 把模型侧选择状态驱动到内核选择（模型 → UI 方向，1.x「模型口驱动 UI」语义恢复）。
     * 由 {@link AstTableModel.SelectionListener} 回调触发（{@code toggleSelectAll} /
     * {@code setSelectedViewRow} / {@code setSelectionMode} 等模型侧写入口，以及数据重建
     * 清空选择的路径）。内核当前选择与模型一致时跳过（镜像回写场景零干扰，不重置内核
     * anchor/lead）；驱动期间由 {@link #syncingSelection} 守卫抑制镜像回灌。
     *
     * <p><b>选择模式同样属于模型侧选择状态</b>（多选回归修复）：模型口
     * {@code setSelectionMode} 写入时经此处驱动内核 Swing 选择模式——否则内核停留
     * SINGLE_SELECTION，Ctrl+点击经 {@code DefaultListSelectionModel} 的单选规则通道化
     * （add→set），永远只能选中一行（合成事件与真实 AWT 派发同经 BasicTableUI，行为一致）。</p>
     *
     * <p>内核选择读数可能落在「行集被直改而内核视图未刷新」的陈旧窗口
     * （{@code DefaultRowSorter.convertRowIndexToModel} 按实时桥行数校验陈旧选中行号会抛
     * {@link IndexOutOfBoundsException}）：此时等值快路径不可判，直接走写入
     * （信任模型侧状态——数据重建后模型选择为空，写入即清空内核选择，1.x 口径）。</p>
     */
    private void applyModelSelectionToCore() {
        if (syncingSelection) return;
        // 模式驱动（多选回归修复）：模型口切模式必须同步内核 Swing 选择模式。
        // core.setSelectionMode 内部 fire 被 guard 抑制；切换清空选择（旧语义）。
        AstTableModel.SelectionMode wantMode = model.getSelectionMode();
        int curMode = core.getTable().getSelectionModel().getSelectionMode();
        int targetMode = wantMode == AstTableModel.SelectionMode.MULTIPLE
            ? javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            : javax.swing.ListSelectionModel.SINGLE_SELECTION;
        if (curMode != targetMode) {
            syncingSelection = true;
            try {
                core.setSelectionMode(wantMode);
            } finally {
                syncingSelection = false;
            }
        }
        Set<Integer> want = model.getSelectedViewRows();
        Set<Integer> cur = new HashSet<Integer>();
        boolean readable = true;
        try {
            for (int br : core.getSelectedRows()) {
                if (core.bridge.isExpandedRow(br) || !bridgeRowVisible(br)) continue;
                cur.add(core.bridge.viewRowOf(br));
            }
        } catch (IndexOutOfBoundsException stale) {
            readable = false;
        }
        if (readable && cur.equals(want)) return;
        syncingSelection = true;
        try {
            int[] brs = new int[want.size()];
            int n = 0;
            for (Integer v : want) {
                int br = bridgeRowOfSrcViewRow(v);
                if (br >= 0) brs[n++] = br;      // 越界/不可见行跳过（数据源直改后防御）
            }
            core.setSelectedRows(Arrays.copyOf(brs, n));
        } finally {
            syncingSelection = false;
        }
    }

    /**
     * src 视图行 → 桥行（其数据行的桥位置 = v + 前面已展开数据行数）。
     * 越界、落点是展开详情行或被门面筛选隐藏时返回 -1（调用方跳过）。
     *
     * @param v src 视图行号
     * @return 对应桥行号；不可达返回 -1
     */
    private int bridgeRowOfSrcViewRow(int v) {
        if (v < 0 || v >= model.viewRowCount()) return -1;
        // 树模式（树表格 spec §5 互斥）：桥行 = src 视图行一一对应（桥不产出 C7 详情行）。
        // 直改模型 C7 状态（合法 API 不可达）不得参与偏移，否则映射错行（审查 Minor ④）。
        if (model.isTreeMode()) {
            int br = v;
            if (br >= core.bridge.getRowCount() || core.bridge.isExpandedRow(br)) return -1;
            return bridgeRowVisible(br) ? br : -1;
        }
        int extra = 0;
        for (int i = 0; i < v; i++) if (model.isExpandedView(i)) extra++;
        int br = v + extra;
        if (br >= core.bridge.getRowCount() || core.bridge.isExpandedRow(br)) return -1;
        return bridgeRowVisible(br) ? br : -1;
    }

    /**
     * 获取表格数据模型（2.0 仍返回 src；内核经桥消费它）。
     * <p>注意：直接改模型（{@code addRow/sort/filter/toggleExpanded…}）<b>不会刷新内核视图</b>
     * （模型无变更通知机制）——数据增删/排序/筛选请走门面 API（门面每次修改后调内核 refresh）；
     * 模型侧选择/展开 API 与 UI 状态的关系见类 javadoc「模型侧状态 API」一节。</p>
     *
     * @return 数据模型
     */
    public AstTableModel getModel() { return model; }

    // --- 尺寸档位 ---
    /**
     * 设置表格尺寸档位。
     * LARGE：表头 44px / 行 40px / 字号 base 16
     * DEFAULT：表头 36px / 行 32px / 字号 base 16
     * SMALL：表头 32px / 行 28px / 字号 small 14
     * <p>表头高度指单行高度；有组列时表头为两段式（组行 + 叶子行，
     * {@link #getHeaderHeight()} 返回 2 × 该值，2.0 特性补齐 T2）。</p>
     *
     * @param tier 尺寸档位（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL）
     * @throws IllegalArgumentException 如果 tier 超出有效范围
     */
    public void setSize(int tier) {
        core.setTier(tier);
        applyFooterTier();
        revalidate(); repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }
    /**
     * 按当前档位同步表尾字体/行高。
     */
    private void applyFooterTier() {
        Font f = tierFont(core.getTier());
        footer.applyTier(core.rowHeight(), f);
    }
    /**
     * 获取当前表头总高度（2.0 特性补齐 T2）：
     * 无组列 = 表头行高（单行表头）；有组列 = 2 × 表头行高（组行 + 叶子行两段式）。
     *
     * @return 表头总高度（px）
     */
    public int getHeaderHeight() { return core.headerHeight(); }
    /**
     * 获取当前数据行行高。
     *
     * @return 数据行行高（px）
     */
    public int getRowHeight() { return core.rowHeight(); }
    /**
     * 获取当前尺寸档位。
     *
     * @return 尺寸档位（0=large, 1=default, 2=small）
     */
    public int getTier() { return core.getTier(); }

    // --- 斑马纹 / 行 hover 高亮（文档 §7.14 承诺兑现：自 2.0 起内建常开，此为显式开关）---
    /**
     * 斑马纹开关：<b>默认 true = 既有默认渲染口径</b>（表格自 1.x/2.0 起常开奇数视图行
     * fillBase 淡底，默认态逐位不变）；{@code false} 关闭带状底色——常规行统一 fillBlank、
     * 全部常规行底画分隔线（无带状对比后相邻行仍可分）。
     * <p>斑马按<b>视图行号</b>奇偶取底：排序/筛选/分页/展开后行色自动跟随当前视图
     * （视图重建即重绘，无额外状态）。行底取舍优先级：选中 &gt; 展开行 &gt; 状态淡染 &gt;
     * 斑马 &gt; 常规。对比度纪律：行文字墨经内核 {@code rowInk} 对实效行底统一断言
     * （fillBase/fillBlank 均为既有达标色对，selfCheck 四主题矩阵覆盖开关组合）。</p>
     *
     * @param stripe true 开启斑马纹（默认）；false 关闭
     */
    public void setStripe(boolean stripe) { core.setStripe(stripe); }
    /**
     * 获取斑马纹开关。
     *
     * @return true 开启（默认）；false 关闭
     */
    public boolean getStripe() { return core.getStripe(); }
    /**
     * 行 hover 高亮开关：<b>默认 true = 既有默认行为</b>（鼠标所在视图行 hoverOverlay
     * 灰底叠加——fillBase 系 4% 偏移、对行底 90% 合成，灰底口径来自评审中-7）；
     * {@code false} 关闭叠加与鼠标追踪。
     * <p>优先级（含选中交互）：<b>选中行底 &gt; hover 叠加 &gt; 斑马 &gt; 常规</b>——hover
     * 对胜出底色做末态合成（选中行 hover 时 = hoverOverlay(选中淡 accent 底)，状态色仍可辨）。
     * 展开详情区与既有口径一致无 hover。</p>
     *
     * @param on true 开启行 hover 高亮（默认）；false 关闭
     */
    public void setHighlightOnHover(boolean on) { core.setHighlightOnHover(on); }
    /**
     * 获取行 hover 高亮开关。
     *
     * @return true 开启（默认）；false 关闭
     */
    public boolean getHighlightOnHover() { return core.getHighlightOnHover(); }

    // --- Public API（行号口径见类 javadoc：数据视图行号，展开行不占号）---
    /**
     * 添加一行数据。
     * <p>
     * 先校验后收口（Wave3 ① M1）：非法参数（null/元素 null/长度不匹配）抛 IAE 且<b>不动
     * 进行中的编辑会话</b>（setSort 1.4 先例）。参数合法时体首<b>无条件</b>收口进行中的单元
     * 格编辑（Wave3 ①——与 setRows/removeRows 既有先例一致）：stop 优先提交按当前正确
     * raw 落原行（排序激活时新行经模型重建入排序位——未收口时编辑器绑定的旧视图行号被
     * 置换，事后提交串到换位后同号行），提交被拒则取消。<b>行为变化申报</b>：无排序时同样
     * 收口（提交或取消进行中编辑——后台轮询式 addRow 会打断编辑）；漏斗筛选激活时此收口
     * 顺带修复编辑静默丢失缺陷。</p>
     *
     * @param values 行数据值，长度必须匹配叶子列数，不能包含 null 元素
     * @throws IllegalArgumentException 如果 values 为 null、包含 null 元素或长度不匹配（此时编辑会话不动）
     */
    public void addRow(Object... values) {
        model.checkRowValues(values);   // Wave3 ① M1：先校验（守卫与模型同源共用）——非法参数不动编辑会话
        closeEditSession(true);         // Wave3 ①：无条件收口（见 javadoc 行为变化申报）
        model.addRow(values);           // 旧口径守卫仍在模型（双入口共用同一实现）
        core.refresh();
        syncEmptyState();
    }
    /**
     * 批量添加多行数据（平表）。
     * <p>
     * 视图只重建一次：逐行 {@link #addRow(Object...)} 循环导入大数据为 O(n²)，
     * 本接口 O(n)。校验失败整批拒绝（事务性）；先校验后收口——非法参数不动编辑会话
     * （Wave3 ① M1），空列表 no-op 直接返回（对齐 removeRows 空集先例——不结构变更
     * 不收口）。参数合法且非空时体首无条件收口进行中的单元格编辑（Wave3 ①，行为变化
     * 申报同 {@link #addRow(Object...)}——无排序时同样收口）。</p>
     *
     * @param rows 行数据列表
     * @throws IllegalArgumentException 如果 rows 为 null、包含 null 行或任一行长度不匹配（此时编辑会话不动）
     */
    public void addRows(java.util.List<Object[]> rows) {
        model.checkRowsList(rows);      // Wave3 ① M1：先校验（守卫与模型同源共用）——非法参数不动编辑会话
        if (rows.isEmpty()) return;     // I2：空列表 no-op（对齐 removeRows 空集先例——不结构变更不收口）
        closeEditSession(true);         // Wave3 ①：无条件收口（见 javadoc 行为变化申报）
        model.addRows(rows);            // 旧口径守卫仍在模型（双入口共用同一实现）
        core.refresh();
        syncEmptyState();
    }
    /**
     * 在指定位置插入一行数据（W14-T3；raw 行号口径——与 {@link #removeRows(int...)} /
     * {@link #setValueAt(int, int, Object)} / {@link #setRowStatus(int, AstTableModel.Status)}
     * 同坐标系，排序/筛选下稳定；{@code rawRow == rawRowCount()} 即末尾追加）。
     *
     * <p><b>先校验后收口</b>（W1-4 铁律先例，addRow/addRows/removeRows 同款）：行号越界
     * （抛 {@link IndexOutOfBoundsException}，消息附界）、树模式（抛 {@link IllegalArgumentException}，
     * 同 {@link AstTableModel#moveRow(int, int)} V1 边界——父行先行登记的 raw 序是树结构
     * 不变量，中位插入会破坏它）与非法参数（{@code values} 为 null / 含 null 元素 / 长度
     * 不匹配，抛 {@link IllegalArgumentException}）均在动第一刀之前整体拒绝，<b>不动进行中的
     * 编辑会话</b>。参数合法时体首无条件收口进行中的单元格编辑（Wave3 ①）：stop 优先提交
     * 按当前正确 raw 落格，随后该格<b>随行平移</b>到新键位（插入位之后的行整体下移一位）；
     * 提交被拒（NUMBER 非法输入等）则取消。重入防护（{@code stoppingEdit}）收口于内核
     * {@code closeEditSession} 公共入口，本方法走同一通道即获得。</p>
     *
     * <p><b>raw 键控状态随行平移</b>（W1 铁律「格/行底色与状态随行移动」——状态属于行业务
     * 记录，不随位置错挂）：模型侧 C7 详情展开标记、行状态、合并单元格与内核侧编辑覆盖层/
     * 脏行/撤销重做栈/格行自定义底色墨色四层，均按插入映射（插入位之前原位、之后整体
     * 上移一位）平移；平移取法与模型 {@code moveRow}/{@code removeRowsInternal} 的
     * raw 键控重排同源（越界键原样保留）。撤销单元随其键平移——插入后 {@link #undo()}
     * 仍还原原编辑行（落新键位）。</p>
     *
     * <p><b>排序/筛选/分页下落位同 {@link #addRow(Object...)}</b>：模型视图按既有
     * 筛选 → 排序 → 分页切片重建，新行落入排序位/过滤位/当前页切片（{@code rawRow} 只
     * 决定 raw 序中的登记位置）。数据重建清空选择（UI 与模型镜像同步，addRow 同口径）。</p>
     *
     * @param rawRow 插入位置（原始行号，0..rawRowCount；rawRowCount = 末尾追加）
     * @param values 行数据值，长度必须匹配叶子列数，不能包含 null 元素
     * @throws IndexOutOfBoundsException 如果 rawRow 超出 [0, rawRowCount]（此时编辑会话不动）
     * @throws IllegalArgumentException 如果当前处于树模式；或 values 为 null、包含 null 元素
     *         或长度不匹配（此时编辑会话不动）
     */
    public void insertRow(int rawRow, Object... values) {
        int n = model.rawRowCount();
        if (rawRow < 0 || rawRow > n)
            throw new IndexOutOfBoundsException("rawRow out of range [0," + n + "]: " + rawRow);
        if (model.isTreeMode())
            throw new IllegalArgumentException("树模式不支持 insertRow（父行先行登记的 raw 序为树结构不变量，同 moveRow V1 边界）");
        model.checkRowValues(values);   // Wave3 ① M1：先校验（守卫与模型同源共用）——非法参数不动编辑会话
        closeEditSession(true);         // W1-4 铁律：无条件收口（stop 提交按当前 raw 落格，随后随行平移；被拒则取消）
        // 1 模型侧 raw 键控状态快照（旧键空间 [0, n)：C7 详情展开 / 行状态 / 合并单元格——
        //   只读快照先于一切改写，回灌不依赖 setRows 对这些图的保存行为）
        boolean[] expOld = new boolean[n];
        boolean anyExp = false;
        for (int k = 0; k < n; k++) { expOld[k] = model.isExpanded(k); if (expOld[k]) anyExp = true; }
        int leaves = model.leafCount();
        AstTableModel.Status[] stOld = new AstTableModel.Status[n];
        boolean anyStatus = false;
        for (int k = 0; k < n; k++) {
            stOld[k] = model.getRowStatus(k);
            if (stOld[k] != AstTableModel.Status.DEFAULT) anyStatus = true;
        }
        int[][][] spOld = new int[n][leaves][];
        boolean anySpan = false;
        for (int k = 0; k < n; k++) {
            for (int c = 0; c < leaves; c++) {
                spOld[k][c] = model.getSpan(k, c);
                if (spOld[k][c][0] != 1 || spOld[k][c][1] != 1) anySpan = true;
            }
        }
        // 2 内核键控层平移（旧键空间 n，模型改写之前——removeRows/moveRowForDrag 同序）：
        //   插入映射（i < rawRow 原位、i ≥ rawRow 上移一位；纯平移无 -1 哨兵——
        //   remapKernelStateForRemoval 的删行丢弃分支不可达），覆盖编辑覆盖层/脏行/
        //   撤销重做栈/格行底色墨色四层
        int[] map = new int[n];
        for (int i = 0; i < n; i++) map[i] = i < rawRow ? i : i + 1;
        core.remapKernelStateForRemoval(map, n);
        // 3 模型数据插入：raw 快照插位后经模型 setRows 整体替换落位（行数组逐行拷贝、
        //   无共享变异；视图重建走筛选→排序→切片——落位同 addRow；setRows 复位树态/清
        //   展开/清模型侧选择，平表 insertRow 无树态可失、展开/状态经下方快照回灌）
        java.util.List<Object[]> rows = model.rawSnapshot();
        rows.add(rawRow, java.util.Arrays.copyOf(values, values.length));
        model.setRows(rows);
        // 4 模型侧 raw 键控状态回灌（平移 k ≥ rawRow → k+1；降序覆写防半更新；rowStatus/
        //   span 覆写含中性值——旧键残条被中和为「未设」等价，越界键（≥ n）原样保留同模型口径）
        if (anyExp) {
            for (int k = 0; k < n; k++) {
                if (expOld[k]) model.toggleExpanded(k < rawRow ? k : k + 1);   // setRows 清空展开集 → toggle 即登记
            }
        }
        if (anyStatus) {
            for (int k = n - 1; k >= rawRow; k--) {
                model.setRowStatus(k + 1, stOld[k]);
            }
            model.setRowStatus(rawRow, AstTableModel.Status.DEFAULT);   // 原位残键中和（旧 rawRow 已上移）
        }
        if (anySpan) {
            for (int k = n - 1; k >= rawRow; k--) {
                for (int c = 0; c < leaves; c++) {
                    int[] sp = spOld[k][c];
                    model.setSpan(k + 1, c, sp[0], sp[1]);
                }
            }
            for (int c = 0; c < leaves; c++) model.setSpan(rawRow, c, 1, 1);   // 原位残键中和
        }
        // 5 内核刷新 + 空态同步（addRow 同款收尾；模型侧选择清空经既有 SelectionListener 镜像清 UI）
        core.refresh();
        syncEmptyState();
    }
    /**
     * 行变更闪示开关（N2-2 · 默认关）：开启后 setRows 对<b>同长度</b>差异行做 token 化渐隐闪示
     * （时长 {@code Theme.getRowFlashMs()}，默认 2000ms；行底向 primaryFillTint 回落，
     * 文字墨色随实效底派生、AA 自动保持）。行数变化（增删行）不闪（V1 边界）。
     *
     * @param b 是否开启
     */
    public void setRowFlashOnUpdate(boolean b) { core.setRowFlashEnabled(b); }

    /**
     * 行变更闪示是否开启。
     *
     * @return true 表示开启
     */
    public boolean isRowFlashOnUpdate() { return core.isRowFlashEnabled(); }

    /**
     * 设置所有行数据。整体替换后清空编辑覆盖层与撤销/重做栈（均按 raw 行键控，残留值会错挂到同号新行）；
     * 进行中的单元格编辑先<b>取消</b>（不提交——否则编辑器仍绑旧行号，事后提交串到新数据同号行）。
     *
     * @param data 行数据列表
     */
    public void setRows(List<Object[]> data) {
        // N2-2 行闪示：开关开启时对同长度差异行（Arrays 逐列 equals）发起渐隐闪示
        java.util.List<Integer> flashIdx = null;
        if (core.isRowFlashEnabled()) {
            java.util.List<Object[]> old = model.rawSnapshot();
            if (old.size() == data.size()) {
                flashIdx = new java.util.ArrayList<Integer>();
                for (int i = 0; i < data.size(); i++) {
                    if (!java.util.Arrays.equals(old.get(i), data.get(i))) flashIdx.add(i);
                }
            }
        }
        closeEditSession(false);       // A4 终审 I1：整换数据——进行中的编辑取消不提交（编辑器不再绑旧行号）
        model.setRows(data);
        core.clearEditOverlay();       // T2 审查强制项：整体替换数据后必须清覆盖层
        core.clearUndoHistory();       // 撤销栈同口径清空（raw 键控语义失效）
        core.refresh();
        core.clearSelection();         // 旧 setRows 清空选择（模型口径），JTable 选择同步清
        if (flashIdx != null && !flashIdx.isEmpty()) core.flashRows(flashIdx);   // N2-2 行闪示
        syncEmptyState();
    }
    /**
     * 清空所有行数据（同样清空编辑覆盖层与撤销/重做栈；进行中的单元格编辑取消不提交）。
     */
    public void clearRows() {
        closeEditSession(false);       // A4 终审 I1：同 setRows——取消不提交
        model.clearRows();
        core.clearEditOverlay();
        core.clearUndoHistory();       // 撤销栈同口径清空
        core.refresh();
        core.clearSelection();         // 旧 clearRows 清空选择（模型口径），JTable 选择同步清
        syncEmptyState();
    }

    // --- 脏行标记与批量提交（P3-T2）---

    /**
     * 判断数据视图行是否有未提交的编辑（脏）。脏 = 该行存在编辑覆盖层写入（编辑提交 /
     * 矩形粘贴）；clearRows/setRows、commitDirtyRows、discardDirtyRows 清除。
     *
     * @param row 数据视图行索引（展开行不占号）
     * @return true 如果该行脏
     * @throws IndexOutOfBoundsException 如果 row 超出可见数据行范围
     */
    public boolean isRowDirty(int row) {
        int br = bridgeRowOfDataRow(row);   // 越界抛 IndexOutOfBoundsException（旧口径）
        return core.isRawRowDirty(core.bridge.rawRowOf(br));
    }

    /**
     * 获取全部脏行（数据视图行号，升序）。被筛选隐藏的脏行不出现（覆盖层仍在，
     * 清除筛选后恢复可见）。
     *
     * @return 脏行数组（升序；无脏行为空数组）
     */
    public int[] getDirtyRows() {
        int[] out = new int[core.bridge.getRowCount()];
        int n = 0;
        for (int br = 0, m = core.bridge.getRowCount(); br < m; br++) {
            if (!bridgeRowVisible(br) || core.bridge.isExpandedRow(br)) continue;
            if (core.isRawRowDirty(core.bridge.rawRowOf(br))) out[n++] = dataRowOfBridgeRow(br);
        }
        return n == out.length ? out : Arrays.copyOf(out, n);
    }

    /**
     * 批量提交脏行：遍历脏格（升序）→ CellEditListener 通知（old = 模型原值、
     * new = 编辑值）→ 清编辑覆盖层与脏标记。持久化约定：业务在监听回调中落库；
     * 覆盖层清后表格显示回模型值（与设计 spec §2.3 一致——覆盖层 = 未提交编辑）。
     * commit 会连被筛选隐藏的脏行一起提交通知（getDirtyRows 仅列可见脏行）。
     *
     * <p>粘贴格在粘贴时已「逐格 + 聚合（{@link PasteListener#onPasted}）」双通知过
     * （old = 模型原值、new = 编辑值），commitDirtyRows 将再次通知同一载荷——业务回调
     * 应幂等（update 型）。</p>
     */
    public void commitDirtyRows() {
        core.commitDirtyRows();
    }

    /**
     * 丢弃全部未提交编辑（清编辑覆盖层与脏标记，值回模型原值）。撤销单元与编辑覆盖层
     * 同生共死（编辑停表即提交+入撤销栈，无「未提交」中间态）——残留单元会经 undo 把
     * 已丢弃的编辑写回，撤销/重做栈同清（A4 R7）。
     */
    public void discardDirtyRows() {
        core.clearEditOverlay();
        core.clearUndoHistory();   // A4 R7：与覆盖层同点接线（undo 写回 = 复活已丢弃编辑）
    }

    // --- 粘贴聚合通知（编辑 V2）---

    /**
     * 粘贴聚合监听（编辑 V2）：一次矩形粘贴事务成功后<b>单次</b>回调（EDT 粘贴动作路径），
     * 与既有逐格 {@code CellEditListener} 通知并存（先逐格、后聚合）；任一格类型不符
     * 整批拒绝时不回调。单监听——重复设置覆盖前值（无多播），传 null 清除。
     */
    public interface PasteListener {
        /**
         * 粘贴事务成功后回调（每次成功粘贴恰好一次）。
         *
         * @param rowCount 实际写入行数（越界截断 / 展开详情行截断后的落位行数）
         * @param colCount 单行最大写入列数（TSV 各行列数取最大）
         * @param firstRow 首个写入行（数据视图行号，展开行不占号）
         * @param lastRow  末个写入行（数据视图行号）
         */
        void onPasted(int rowCount, int colCount, int firstRow, int lastRow);
    }

    /**
     * 设置粘贴聚合监听（编辑 V2）。null 清除；单监听（重复设置覆盖，不做多播）。
     * 内核回调的桥行号经门面翻译为数据视图行号（展开行不占号口径）。
     *
     * @param l 监听器；null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addPasteListener} /
     *     {@link #removePasteListener}。R7 门面聚合：改写门面 legacy 槽（null 清除原语义，
     *     不再直写内核单槽，已注册多播不被顶掉）。
     */
    @Deprecated
    public void setPasteListener(final PasteListener l) {
        legacyPasteListener = l;
        installPasteBridge();
    }

    /**
     * A5：注册粘贴聚合监听（多播，注册序触发；桥行号→数据视图行号翻译口径与旧 setter 一致）。
     * null 抛 IAE。
     */
    public void addPasteListener(PasteListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        pasteListeners.add(l);
        installPasteBridge();
    }

    /** A5：注销粘贴聚合监听。null/未注册无操作。 */
    public void removePasteListener(PasteListener l) { pasteListeners.remove(l); }

    /**
     * R7 门面聚合：core 是单监听器槽——首个注册（add 或旧 setter）时装一次桥，
     * 桥内把内核回报的桥行区间换算为数据行区间后扇出 legacy 槽先/多播后。
     */
    private void installPasteBridge() {
        if (pasteBridgeInstalled) return;
        pasteBridgeInstalled = true;
        core.setPasteListener(new PasteListener() {
            /**
             * 粘贴事件转发：把内核回报的桥行区间换算为数据行区间后扇出。
             *
             * @param rowCount 粘贴行数
             * @param colCount 粘贴列数
             * @param firstBridgeRow 受影响首行（桥行口径）
             * @param lastBridgeRow 受影响末行（桥行口径）
             */
            @Override public void onPasted(int rowCount, int colCount, int firstBridgeRow, int lastBridgeRow) {
                firePaste(rowCount, colCount,
                    dataRowOfBridgeRow(firstBridgeRow), dataRowOfBridgeRow(lastBridgeRow));
            }
        });
    }

    /** 粘贴聚合扇出：legacy 槽先（原体语义）、多播后（注册序）。 */
    private void firePaste(int rowCount, int colCount, int firstRow, int lastRow) {
        if (legacyPasteListener != null) legacyPasteListener.onPasted(rowCount, colCount, firstRow, lastRow);
        for (PasteListener l : pasteListeners.snapshot()) l.onPasted(rowCount, colCount, firstRow, lastRow);
    }

    // --- 行拖拽排序（AntD Table drag-sort 对齐）---

    /**
     * 行重排序回调（行拖拽排序）：拖拽松开且落位有效（≠原位）时触发——模型已按
     * {@code AstTableModel.moveRow(from, to)} 重排（数据与行状态/展开标记/编辑覆盖层随行
     * 移动）、被拖行已重选。原位释放与 Esc 取消不触发。
     */
    public interface RowDragListener {
        /**
         * 行重排序回调。
         *
         * @param fromRaw 拖拽起始的原始行索引（重排前坐标）
         * @param toRaw   拖拽落位的原始行索引（{@code DefaultTableModel.moveRow} 坐标系：
         *                先移除 from 再在 to 插入）
         */
        void onRowDragged(int fromRaw, int toRaw);
    }

    /** 行拖拽回调列表（多播；addRowDragListener/removeRowDragListener 维护）。 */
    private final List<RowDragListener> rowDragListeners = new ArrayList<RowDragListener>();

    /**
     * 启用/禁用行拖拽排序（默认禁用）。启用后可拖拽行到新位置重排序：
     * 普通左键按住数据行移动超过 5px 进入拖拽（MOVE 光标 + 被拖行淡染 + 2px 插入指示线），
     * 松开落位（模型重排 + {@link RowDragListener} 回调），Esc 取消还原。
     *
     * <p><b>约束</b>：</p>
     * <ul>
     *   <li><b>排序激活时忽略</b>：{@code setDragSortable(true)} 时若已有激活排序
     *       （数据重排无意义），日志警告并忽略（开关保持关闭）——先
     *       {@code setSort(col, SortDir.NONE)} 清除排序再开启；</li>
     *   <li><b>树模式忽略</b>：父行先行登记的 raw 序为树结构不变量（V1 边界）；</li>
     *   <li><b>筛选模式下拖拽不可用</b>（含开启后再筛选）：viewRow↔rawRow 映射不连续，
     *       手势按下时实时判定；</li>
     *   <li>展开详情行不可拖拽也不可作为拖拽目标（跳过，指示线不落入详情块内部）；
     *       已展开行的详情块随其数据行整体移动，展开标记/行状态/编辑值随行保留；
     *       格底色/行底色/格墨色/行墨色四层着色亦随行平移（批次A② 2.3 拖拽改调
     *       泛化键平移——着色属行业务记录，非屏幕位置）。</li>
     * </ul>
     *
     * @param sortable true 启用；false 禁用（进行中的拖拽即时取消）
     */
    public void setDragSortable(boolean sortable) {
        if (sortable && model.getSortLeaf() >= 0) {
            LOG.warn("setDragSortable(true) 已忽略：排序激活中，数据重排无意义"
                + "（先 setSort(" + model.getSortLeaf() + ", SortDir.NONE) 清除排序再开启）");
            core.setDragSortable(false);
            return;
        }
        if (sortable && model.isTreeMode()) {
            LOG.warn("setDragSortable(true) 已忽略：树模式不支持行拖拽排序（V1 边界）");
            core.setDragSortable(false);
            return;
        }
        core.setDragSortable(sortable);
    }

    /**
     * 获取行拖拽排序开关（默认 false）。
     *
     * @return true 如果已启用（且启用时刻无激活排序/非树模式）
     */
    public boolean isDragSortable() { return core.isDragSortable(); }

    /**
     * 注册行重排序监听（可多播；重排已生效后按注册序回调）。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addRowDragListener(RowDragListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rowDragListeners.add(l);
    }

    /**
     * 移除行重排序监听。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void removeRowDragListener(RowDragListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rowDragListeners.remove(l);
    }

    /** 行重排序多播（快照遍历——回调内增删监听不影响本轮）。 */
    private void fireRowDragged(int fromRaw, int toRaw) {
        for (RowDragListener l : new ArrayList<RowDragListener>(rowDragListeners))
            l.onRowDragged(fromRaw, toRaw);
    }

    /**
     * 获取行数（含展开详情行，1.x 同口径；当前筛选下只数可见行）。
     * 注意：有展开行时本值可大于最大有效数据行号（1.x 既有怪癖，见类 javadoc）。
     *
     * @return 总行数
     */
    public int getRowCount() {
        int n = 0;
        for (int r = 0, m = core.bridge.getRowCount(); r < m; r++) if (bridgeRowVisible(r)) n++;
        return n;
    }
    /**
     * 获取叶子列数量。
     *
     * @return 叶子列数量
     */
    public int getColumnCount() { return model.leafCount(); }

    /**
     * 名称钩子：批次三 · 3b 读时写回型迁移，写点覆盖缺陷随迁移消除（3a AstChart 先例）；
     * 名称 = 行×列摘要（locale-neutral，每次取用即刷新——数据动态）。
     */
    @Override
    protected String accessibleName() {
        return org.swelement.framework.util.AstMessages.getFmt(
                "table.accessible.name", getRowCount(), getColumnCount());
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：表格（行列数据）。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TABLE;
    }
    /**
     * 获取数据视图行 row、叶子列 col 处的单元格值（编辑覆盖层优先——2.0 编辑能力）。
     *
     * @param row 数据视图行索引（展开行不占号）
     * @param col 叶子列索引
     * @return 单元格值
     * @throws IndexOutOfBoundsException 如果 row 超出范围
     */
    public Object getValueAt(int row, int col) {
        return core.getValueAt(bridgeRowOfDataRow(row), col);
    }
    /**
     * 获取选中的数据视图行索引。
     *
     * @return 选中行索引；无选中时返回 -1
     */
    public int getSelectedRow() {
        int br = core.getSelectedRow();
        return br < 0 ? -1 : dataRowOfBridgeRow(br);
    }
    /**
     * 设置选中的数据视图行。
     *
     * @param row 要选中的数据视图行索引；-1 表示取消选中
     * @throws IndexOutOfBoundsException 如果 row 超出有效范围
     */
    public void setSelectedRow(int row) {
        if (row == -1) { core.setSelectedRow(-1); return; }
        core.setSelectedRow(bridgeRowOfDataRow(row));   // 越界抛 IndexOutOfBoundsException（旧口径）
    }

    /**
     * 获取所有选中的数据视图行（多选批量读取口，2.0 特性补齐 T1）。
     * 展开详情行不可选故不在其中；被筛选隐藏的行不占数据行号也不会出现。
     * 模型侧镜像同步更新（{@code model.getSelectedViewRows()} 与本读数在无筛选时一致）。
     *
     * @return 选中数据视图行数组（升序）；无选中返回空数组
     */
    public int[] getSelectedRows() {
        int[] brs = core.getSelectedRows();             // 桥行号，已升序
        int[] out = new int[brs.length];
        int n = 0;
        for (int br : brs) {
            if (core.bridge.isExpandedRow(br) || !bridgeRowVisible(br)) continue;
            out[n++] = dataRowOfBridgeRow(br);
        }
        if (n < brs.length) out = Arrays.copyOf(out, n);
        Arrays.sort(out);                               // 防御性升序（映射本就单调）
        return out;
    }

    /**
     * A4 终审：门面数据视图行号 → 原始行号（raw）。与 {@link #getValueAt(int, int)} /
     * {@link #getSelectedRows()} 同一索引空间（排序 + 筛选后的可见数据行序；表头漏斗筛选隐藏的行与
     * 展开详情行不占号）——把选中/行点击/双击等视图口径行号转成 {@link #setValueAt(int, int, Object)} /
     * {@link #removeRows(int...)} / {@code setRowStatus} 等 raw 口径 API 的坐标。
     * <b>勿用 {@code getModel().rawRowOf(int)} 换算门面行号</b>：后者按模型视图取值（未计表头漏斗筛选
     * 与展开详情行），漏斗筛选下错位。
     *
     * @param dataRow 数据视图行号（0..可见数据行数-1）
     * @return 原始行号（排序/筛选下稳定）
     * @throws IndexOutOfBoundsException 如果 dataRow 越出可见数据行范围
     */
    public int rawRowOf(int dataRow) {
        return core.bridge.rawRowOf(bridgeRowOfDataRow(dataRow));   // 越界抛 IndexOutOfBoundsException（getValueAt 同口径）
    }

    /**
     * A4 终审：选中行的原始行号，与 {@link #getSelectedRows()} <b>逐位对应</b>（同长、同序：按数据视图行
     * 升序排列，raw 值本身不保证升序）——可直接交给 {@link #removeRows(int...)} 等 raw 口径 API。
     *
     * @return 选中行原始行号数组；无选中返回空数组
     */
    public int[] getSelectedRawRows() {
        int[] brs = core.getSelectedRows();             // 桥行号，已升序（数据视图行随之单调）
        int[] out = new int[brs.length];
        int n = 0;
        for (int br : brs) {
            if (core.bridge.isExpandedRow(br) || !bridgeRowVisible(br)) continue;   // 与 getSelectedRows 同一跳过口径
            out[n++] = core.bridge.rawRowOf(br);
        }
        return n == out.length ? out : Arrays.copyOf(out, n);
    }

    /**
     * 批量设置选中的数据视图行（多选批量设置口，2.0 特性补齐 T1）。
     * 替换式：先清空再选中给定全部行；模型侧镜像经选择监听同步更新。
     * 单选模式下仅保留最后一行（Swing 单选语义）。
     *
     * @param rows 数据视图行数组；null 抛 IllegalArgumentException；空数组清空选择
     * @throws IllegalArgumentException 如果 rows 为 null
     * @throws IndexOutOfBoundsException 如果任一行越出可见数据行范围（与
     *         {@link #setSelectedRow(int)} 同口径；校验先于任何选择变更，批量原子）
     */
    public void setSelectedRows(int[] rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        int[] brs = new int[rows.length];
        for (int i = 0; i < rows.length; i++) brs[i] = bridgeRowOfDataRow(rows[i]);
        core.setSelectedRows(brs);
    }

    /**
     * 清空行选择（2.0 特性补齐 T1；模型侧镜像经选择监听同步清空）。
     */
    public void clearRowSelection() {
        core.clearSelection();
    }

    /**
     * 设置选择模式（单选/多选）。切换会清空当前选择。
     * <p>注意 2.0 多选语义：单击置选中（替换），Ctrl+单击 toggle，Shift 扩展区间
     * （见类 javadoc 语义变化申报 2）。</p>
     *
     * @param m 选择模式
     * @throws IllegalArgumentException 如果 mode 为 null
     */
    public void setSelectionMode(AstTableModel.SelectionMode m) {
        core.setSelectionMode(m);
    }
    /**
     * 按叶子列排序（升/降/无）；切换会清空选择。
     * 排序按 src 原始值比较（编辑值不参与排序键，见类 javadoc 语义变化申报 3）。
     * 进行中的单元格编辑先收口（stop 提交按正确 raw 落格、随换位保持；提交被拒则取消
     * ——收口在内核 {@code core.setSort} 校验后执行，Wave2 复审 Minor2：非法参数不动编辑
     * 会话；Wave3 ① 1.4 补齐 leafCol 界校验前置——越界 IOOBE 同样不动编辑会话）。
     *
     * @param leafCol 叶子列索引
     * @param dir     排序方向
     * @throws IllegalArgumentException 如果 dir 为 null
     * @throws IndexOutOfBoundsException 如果 leafCol 越界
     */
    public void setSort(int leafCol, AstTableModel.SortDir dir) {
        core.setSort(leafCol, dir);
    }
    /**
     * 按叶子列文本子串筛选（内核 RowFilter：列包含匹配、多列 AND，1.x filterQueries 语义）；
     * 空查询清空该列筛选。筛选到 0 行时触发空状态显示。
     * 表头漏斗入口与本校验同源（{@link #getColumnFilter} 可查）。
     * 进行中的单元格编辑先收口（Wave2 A3：过滤可能滤隐藏被编辑行——先提交保数据不丢；
     * stop 优先提交落原 raw 行，提交被拒则取消）。
     *
     * @param leafCol 叶子列索引
     * @param query   筛选文本
     * @throws IndexOutOfBoundsException 如果 leafCol 超出范围
     */
    public void setFilter(int leafCol, String query) {
        core.setFilter(leafCol, query);   // 收口在内核校验后执行（复审 Minor2）——覆盖表头漏斗内核直达路径（I1）
        if (query == null || query.isEmpty()) filterQueries.remove(leafCol);
        else filterQueries.put(leafCol, query);
        syncEmptyState();
    }
    /**
     * 清除全部筛选条件。进行中的单元格编辑先收口（同 {@link #setFilter(int, String)}
     * ——收口在内核 {@code core.clearFilter} 执行，复审 Minor2）。
     */
    public void clearFilter() {
        core.clearFilter();
        filterQueries.clear();
        syncEmptyState();
    }
    /**
     * 该列当前筛选 query（无筛选返回 null）。表头漏斗入口设置的同源状态；
     * 亦可用于业务侧筛选状态展示。
     *
     * @param leafCol 叶子列索引
     * @return 该列筛选文本；无筛选（或列不存在）返回 null
     */
    public String getColumnFilter(int leafCol) {
        return core.getColumnFilter(leafCol);
    }

    // --- 客户端内建分页 ---
    /**
     * 设置客户端分页大小（每页行数），内核视图随之刷新为当前页（门面转发模型
     * {@link AstTableModel#setPageSize(int)}；行号口径不变——数据视图行号即当前页内行号）。
     * 切片序：筛选 → 排序 → 分页切片；视图派生物（{@link #getRowCount()} /
     * {@link #getValueAt(int, int)} / 表尾合计 / 导出）均按当前页取值。
     * 触发视图重建，清空选择（与排序/筛选同口径）。
     *
     * <p>{@code size <= 0} 关闭分页（默认态，行为与未开启分页逐位一致）。
     * <b>V1 边界</b>：树模式（模型存在树形登记）不支持分页——转发模型的
     * {@link IllegalArgumentException}（AntD 分页也只对平表）。</p>
     * <p>进行中的单元格编辑先收口（Wave2 A2：同 {@link #setPage(int)}——整切 view、
     * 页钳制后同号行换人；stop 优先提交落原 raw 行、随页保持，提交被拒则取消）。</p>
     *
     * @param size 每页行数；<= 0 关闭分页
     * @throws IllegalArgumentException 如果当前处于树模式
     */
    public void setPageSize(int size) {
        model.checkPagingAllowed();   // Wave3 ③ 3.3：先校验（守卫与模型同源共用）——树模式 IAE 不动编辑会话
        closeEditSession(true);       // Wave2 A2 + 复审 Minor2：先校验后收口（removeRows 先例）
        model.setPageSize(size);
        core.refresh();
        syncEmptyState();
    }
    /**
     * 获取当前分页大小。
     *
     * @return 每页行数；<= 0（默认 0）表示分页关闭
     */
    public int getPageSize() { return model.getPageSize(); }
    /**
     * 切换到指定页（1 基；越界钳到最后一页，下界钳 1），内核视图刷新为该页。
     * 触发视图重建，清空选择（与排序/筛选同口径）；进行中的单元格编辑先收口
     * （批次A①1.1：stop 提交按正确 raw 落格、随页保持；提交被拒则取消）。
     *
     * @param page 目标页号（1 基）
     */
    public void setPage(int page) {
        closeEditSession(true);   // 批次A①1.1：翻页前收口（同 setSort——分页整体换 view，编辑器绑旧页行号）
        model.setPage(page);
        core.refresh();
        syncEmptyState();
    }
    /**
     * 获取当前页号（1 基；分页关闭或空表时恒 1）。
     *
     * @return 当前页号
     */
    public int getPage() { return model.getPage(); }
    /**
     * 获取总页数（按当前筛选/排序后的全量行数与分页大小计算；分页关闭或空表返回 1）。
     *
     * @return 总页数（>= 1）
     */
    public int getPageCount() { return model.getPageCount(); }

    /**
     * 滚动定位到指定行（2026-11-05 批二）：分页开启时先自动翻到所在页，再滚动使该行
     * 可见并触发一次行闪示（定位反馈）。行被当前筛选过滤隐藏（无可见位置）时静默 no-op。
     * 跨页翻页经 {@link #setPage}——翻页前同样先收口进行中编辑（批次A①）；目标行在本页时不翻页、编辑不动。
     *
     * @param rawRow 原始行号（越界抛 IndexOutOfBoundsException）
     */
    public void scrollToRow(int rawRow) {
        if (rawRow < 0 || rawRow >= model.rawRowCount())
            throw new IndexOutOfBoundsException("raw row: " + rawRow);
        // 全量视图序定位（过滤/排序后、分页切片前——view 本体已切片不可反推，见 fullViewIndexOf）
        int v = model.fullViewIndexOf(rawRow);
        if (v < 0) return;   // 被过滤隐藏：无可见位置
        // 分页：翻到所在页（1 基）
        int ps = model.getPageSize();
        if (ps > 0) {
            int want = v / ps + 1;
            if (want != model.getPage()) setPage(want);
        }
        // 桥行定位 → 视图行 → 滚动 + 闪示
        for (int br = 0, n = core.bridge.getRowCount(); br < n; br++) {
            if (!core.bridge.isExpandedRow(br) && core.bridge.rawRowOf(br) == rawRow) {
                int vr = core.table.convertRowIndexToView(br);
                if (vr >= 0) {
                    core.table.scrollRectToVisible(core.table.getCellRect(vr, 0, true));
                    core.flashRows(java.util.Arrays.asList(Integer.valueOf(br)));
                }
                return;
            }
        }
    }

    // --- 编辑撤销/重做 ---
    /**
     * 撤销最近一次编辑（单格编辑提交或整次粘贴事务），值经编辑覆盖层还原，内核视图刷新。
     * 一次粘贴 = 一个单元（一次 undo 整批还原）。
     *
     * <p>栈语义：上限 100 单元（超出丢最旧）；撤销后可经 {@link #redo()} 重做；新编辑提交
     * 后既有重做分支失效（标准分叉）。<b>边界</b>：{@link #setRows} / {@link #clearRows}
     * 整体替换数据、{@link #discardDirtyRows()} 丢弃编辑时清空撤销/重做栈（单元按 raw 行
     * 键控，与编辑覆盖层同口径——撤销单元与覆盖层同生共死）；撤销目标行已被删除时该单元
     * 中的越界项跳过（尽力恢复，不抛异常）。空栈时本调用无操作。
     * {@link #commitDirtyRows()} 不清栈——撤销仍可恢复刚提交的编辑值。</p>
     */
    public void undo() {
        if (core.undoEdit()) core.refresh();
    }
    /**
     * 重做最近一次撤销的编辑（与 {@link #undo()} 对称，值经编辑覆盖层恢复），内核视图刷新。
     * 空栈时无操作；新编辑提交后重做栈已失效（分叉语义）。
     */
    public void redo() {
        if (core.redoEdit()) core.refresh();
    }
    /**
     * 是否存在可撤销的编辑单元（仅在实际发生变化的编辑/粘贴后才为 true——默认恒 false，
     * 行为零变化硬约束）。
     *
     * @return true 如果撤销栈非空
     */
    public boolean canUndo() { return core.canUndoEdit(); }
    /**
     * 是否存在可重做的编辑单元（最近一次操作为 undo 且之后无新编辑时为 true）。
     *
     * @return true 如果重做栈非空
     */
    public boolean canRedo() { return core.canRedoEdit(); }

    /**
     * 设置单元格编辑开关（默认 true 可编辑）。关闭后双击 / F2 不再进入编辑、Ctrl+V
     * 粘贴不写入；编辑会话进行中关闭时<b>取消</b>当前编辑（取消不提交——编辑器中的
     * 半成品值不落覆盖层、不入撤销栈、不标脏）。行选中、滚动等浏览行为不受影响。
     *
     * @param editable true 允许编辑
     */
    public void setEditable(boolean editable) { core.setEditingEnabled(editable); }

    /**
     * 单元格编辑开关当前值（默认 true，见 {@link #setEditable(boolean)}）。
     *
     * @return true 表示可编辑
     */
    public boolean isEditable() { return core.isEditingEnabled(); }

    /**
     * A4：程序化更新单元格——走编辑覆盖层（与用户编辑同一提交链：标脏、可撤销
     * {@link #undo()}、cellEdited/列值监听通知、重绘）。行坐标为<b>原始行号 rawRow</b>
     * （排序/筛选下稳定，与 {@link #findRow(int, Object)} / {@code setRowStatus} 同口径；
     * 与 {@link #getValueAt(int, int)} 的数据视图行坐标不同——视图行/选中行请经 {@link #rawRowOf(int)} /
     * {@link #getSelectedRawRows()} 换算）；被筛选隐藏的行同样可写。
     * <p><b>同实效值写入、或 {@code null} 施于未编辑格（无覆盖条目）：完全 no-op</b>——不写覆盖层、不标脏、
     * 不通知、不入撤销栈（A4 终审裁定：后台同步循环反复写同值不把整表标脏、不虚增脏条；有意偏离用户
     * 编辑提交的边界行为）。{@code value == null} 施于已编辑格为显式「清除该格编辑」——删覆盖条目、
     * 实效值回模型原值，行内无残余编辑格时同步摘脏（实效值有变时该清除本身可撤销）。
     * 不受 {@link #setEditable(boolean)} 门控（那是对用户编辑入口的限制，程序调用是明确意图）。</p>
     *
     * @param rawRow  原始行号（0..{@code getModel().rawRowCount()-1}）
     * @param leafCol 叶子列索引（0..{@link #getColumnCount()}-1）
     * @param value   新值；null = 清除该格编辑
     * @throws IndexOutOfBoundsException 如果 rawRow 或 leafCol 越界
     */
    public void setValueAt(int rawRow, int leafCol, Object value) {
        if (rawRow < 0 || rawRow >= model.rawRowCount())
            throw new IndexOutOfBoundsException(
                "rawRow out of range [0," + (model.rawRowCount() - 1) + "]: " + rawRow);
        if (leafCol < 0 || leafCol >= getColumnCount())
            throw new IndexOutOfBoundsException(
                "leafCol out of range [0," + (getColumnCount() - 1) + "]: " + leafCol);
        core.applyProgrammaticEdit(rawRow, leafCol, value);
    }

    /**
     * A4：删除数据行（raw 行号口径；与 {@link #setValueAt(int, int, Object)} 同坐标系，
     * 排序/筛选下稳定）。树模式下删除父行<b>级联删除其全部子孙</b>。随行手术（业务状态
     * 属于行记录，不随位置错挂、不残留悬挂）：编辑覆盖层/脏行/撤销重做栈（含被删键的
     * 撤销单元<b>整组丢弃</b>）、格/行自定义底色与墨色、C7 与树形展开标记、合并单元格、
     * 行状态、树登记（parentRaw/子表重建）；合计缓存随 dataVersion 失效重算；分页重切；
     * 选择清空（UI 与模型镜像）。
     *
     * <p>进行中的单元格编辑先收口（A4 终审）：stop 提交——按正确 raw 落格，随后随行平移（被编辑行
     * 被删时随行摘除，不落邻行）；提交被拒（NUMBER 非法输入等）则取消。</p>
     *
     * <p>原子性：全量校验（含级联展开后的最终删除集）通过后才动第一刀——任一行号越界
     * 抛 {@link IndexOutOfBoundsException}（消息附违规值与上界）且整体不动。空数组
     * no-op；{@code null} 抛 {@link IllegalArgumentException}。行号无须升序，重复自动去重。</p>
     *
     * @param rawRows 要删除的原始行号
     * @throws IllegalArgumentException 如果 rawRows 为 null
     * @throws IndexOutOfBoundsException 如果任一行号越出 [0, rawRowCount-1]
     */
    public void removeRows(int... rawRows) {
        if (rawRows == null) throw new IllegalArgumentException("rawRows must not be null");
        if (rawRows.length == 0) return;   // 空集 no-op（不动视图/历史）
        int n = model.rawRowCount();
        // 1 全量校验（界）→ IOOBE 先于一切改动；TreeSet 顺带去重升序
        java.util.TreeSet<Integer> removed = new java.util.TreeSet<Integer>();
        for (int r : rawRows) {
            if (r < 0 || r >= n)
                throw new IndexOutOfBoundsException("rawRow out of range [0," + (n - 1) + "]: " + r);
            removed.add(Integer.valueOf(r));
        }
        // 2 级联：子孙并入（最终删除集；只读收集）
        java.util.TreeSet<Integer> cascade = new java.util.TreeSet<Integer>(removed);
        for (Integer r : removed) model.collectDescendants(r.intValue(), cascade);
        int[] removedAsc = new int[cascade.size()];
        int i = 0;
        for (Integer r : cascade) removedAsc[i++] = r.intValue();
        // 2.5 收口编辑会话（A4 终审 I1）：stop 优先——按正确 raw 提交，随后由手术平移/摘除该格；
        //     stop 被拒（非法输入）→ cancel。须在校验之后（越界整体不动）、旧键空间手术之前
        closeEditSession(true);
        // 3+4 内核键控层手术（旧键空间：n = 删除前行数）
        core.remapKernelStateForRemoval(AstTableModel.rawRemoveMap(removedAsc, n), n);
        // 5 模型拼接 + raw 键控重建 + dataVersion++ + rebuildView（viewGen++/分页重切/清选）
        model.removeRowsInternal(removedAsc);
        // 6+7 选中清空（setRows 先例）+ 空态同步 + 内核刷新
        core.refresh();
        core.clearSelection();
        syncEmptyState();
    }

    /**
     * A4：删除单行（{@link #removeRows(int...)} 便捷；树模式级联删子孙）。
     *
     * @param rawRow 要删除的原始行号
     * @throws IndexOutOfBoundsException 如果 rawRow 越出 [0, rawRowCount-1]
     */
    public void removeRow(int rawRow) { removeRows(rawRow); }

    /**
     * A4 终审 I1：结构变更前收口进行中的单元格编辑会话。实现收口于内核公共入口
     * {@code AstTableCore#closeEditSession(boolean)}（Wave2 A1 抽出，两侧共用同一收口实现）。
     *
     * @param commit true 先尝试提交（removeRows/setPage/setPageSize/setFilter/clearFilter/
     *                addRow/addRows 路径——Wave3 ① M3 同步；列结构变更 setColumnVisible——
     *                Wave4 B1；setSort 已不经本门面口——收口在
     *                内核直达路径 {@code core.setSort} 校验后执行）；false 只取消（setRows/clearRows 整换数据）
     */
    private void closeEditSession(boolean commit) {
        core.closeEditSession(commit);
    }

    /**
     * 设置展开行文本渲染函数。
     * 点击第一列行首 chevron 切换展开，按 raw 行索引返回显示文本。
     * 详情文本横跨滚动区全宽绘制（P1 §1.2：起点 = 左冻结带右缘（有冻结时；无冻结 =
     * 视口左缘），终点 = 表格右缘；超宽省略号截断）。
     * （1.x 的「双击行切换展开」已让位于双击单元格编辑，见类 javadoc 语义变化申报 1。）
     *
     * @param fn 展开文本渲染函数，按 raw 行索引返回字符串
     * @throws IllegalArgumentException 如果 fn 为 null
     */
    public void setRowExpandText(Function<Integer, String> fn) {
        core.setRowExpandText(fn);
    }
    /**
     * 设置展开行组件渲染函数。
     * 优先级高于 {@link #setRowExpandText(Function)}。
     * 组件横跨滚动区全宽定位（P1 §1.2：起点 = 左冻结带右缘（有冻结时），终点 = 表格
     * 右缘；组件为直绘、不入组件层级——点击不落入详情组件，与旧机制同口径）。
     *
     * @param fn 展开组件渲染函数，按 raw 行索引返回 JComponent
     * @throws IllegalArgumentException 如果 fn 为 null
     */
    public void setRowExpandRenderer(Function<Integer, ? extends JComponent> fn) {
        core.setRowExpandRenderer(fn);
    }

    // ==================== 树形展开（程序化门面 API，W14-T3）====================
    // 契约（与 C7 详情行展开「两套语义各归各」）：下列三方法是<b>树形展开</b>（treeExpanded
    // 集合，V2 树表格）的程序化入口——不作用于 C7 详情行展开（expanded 集合，chevron 点击
    // 触发，无程序化门面 API）；两套状态互斥共存（树模式下 C7 指示带失活，spec §5）。
    // 与直改模型（{@code model.setRowExpanded/expandAll/collapseAll}）的区别：门面调用后
    // 刷新内核视图（模型展开状态无变更通知，直改不刷——见 getModel() javadoc）；结构变更
    // （子层插拔置换其后视图行号）前先收口进行中的单元格编辑（Wave3 ①，内核 chevron
    // 路径同款）；无结构变化的调用（越界除外）为 no-op——不收口不加刷新（addRows 空集先例）。

    /**
     * 设置指定原始行的树形子层展开/收起状态（W14-T3 门面补口——树形语义，委托模型
     * {@link AstTableModel#setRowExpanded(int, boolean)} 后刷新内核视图）。
     * <p>仅作用于<b>树形展开</b>（treeExpanded；C7 详情行展开是另一套状态，见类顶
     * 「模型侧状态 API」）。无子行或状态未变化的调用是 no-op（不动视图、不收口、不清选择）；
     * 进行中的单元格编辑先收口（子层插拔置换其后视图行号——stop 优先提交按当前正确 raw
     * 落格、随展开保持，提交被拒则取消）。内核视图随调用刷新（子行入视图/出视图）。</p>
     *
     * @param rawRow 原始行号（0..{@code getModel().rawRowCount()-1}）
     * @param on     true = 展开子层，false = 收起
     * @throws IllegalArgumentException 如果 rawRow 越界（此时编辑会话不动）
     */
    public void setRowExpanded(int rawRow, boolean on) {
        // 先校验（守卫与模型同源同消息）：越界 IAE 不动编辑会话（removeRows 原子性同款）
        if (rawRow < 0 || rawRow >= model.rawRowCount())
            throw new IllegalArgumentException("rawRow (" + rawRow + ") 越界（当前 raw 行数 " + model.rawRowCount() + "）");
        if (!model.hasChildren(rawRow) || model.isTreeExpanded(rawRow) == on) return;   // no-op：不结构变更不收口
        closeEditSession(true);   // Wave3 ①：先校验后收口（内核 chevron 路径同款）
        model.setRowExpanded(rawRow, on);
        core.refresh();
    }
    /**
     * 展开全部已登记父行（W14-T3 门面补口——树形语义，委托模型
     * {@link AstTableModel#expandAll()} 后刷新内核视图）。
     * <p>仅作用于<b>树形展开</b>（C7 详情行展开不受影响）；平表（无树登记）调用是 no-op。
     * 有可展开父行时先收口进行中的单元格编辑（子层插拔置换其后视图行号——同
     * {@link #setRowExpanded(int, boolean)}）；全部已展开（视图无变化）时 no-op 不收口。
     * 不清选中（父行视图位次稳定，子层插拔在其后——内核收展口径）。</p>
     */
    public void expandAll() {
        boolean pending = false;
        for (int r = 0, nn = model.rawRowCount(); r < nn; r++) {
            if (model.hasChildren(r) && !model.isTreeExpanded(r)) { pending = true; break; }
        }
        if (!pending) return;   // no-op：视图无变化不收口（addRows 空集先例）
        closeEditSession(true);
        model.expandAll();
        core.refresh();
    }
    /**
     * 收起全部已展开父行（W14-T3 门面补口——树形语义，委托模型
     * {@link AstTableModel#collapseAll()} 后刷新内核视图）。
     * <p>仅作用于<b>树形展开</b>（C7 详情行展开不受影响）；无已展开父行时调用是 no-op
     * （不收口不加刷新）。有收起动作时先收口进行中的单元格编辑（同
     * {@link #setRowExpanded(int, boolean)}）；收起后子行出视图，选中若落在被收起子行
     * 按内核既有口径处理（桥行随重建消失）。</p>
     */
    public void collapseAll() {
        boolean any = false;
        for (int r = 0, nn = model.rawRowCount(); r < nn; r++) {
            if (model.isTreeExpanded(r)) { any = true; break; }
        }
        if (!any) return;   // no-op：视图无变化不收口
        closeEditSession(true);
        model.collapseAll();
        core.refresh();
    }
    /**
     * 行高约定（2026-11-30 审计挂账清偿）：行高由档位固定（40/32/28）或 setRowHeight
     * 显式设定，<b>不随渲染器组件首选高自适应</b>——渲染器宿组件高于行高时超出部分被裁
     * （JTable 契约）。宿组件请控制在行高内，或调大 setRowHeight。
     */

/**
     * 为指定列注入自定义单元格 renderer（V2 spec §8：AstTable 嵌入 Sparkline 的官方通道）。
     * <p>title 按 AstTableColumn.title 匹配（JTable 列的 identifier/headerValue——内核列由
     * 桥模型自动建出，identifier 与 headerValue 均为列标题）。未命中抛
     * IllegalArgumentException；renderer 传 null 恢复默认内核渲染。
     * <p>注意：冻结列的冻结侧渲染固定使用内置 renderer（内核冻结带走专用
     * {@code ElementCellRenderer} 重绘），自定义 renderer 生效于滚动主区。
     *
     * @param title    列标题（AstTableColumn.title）
     * @param renderer 自定义 renderer；null 恢复默认
     * @throws IllegalArgumentException 如果 title 为 null 或未命中任何叶子列
     */
    public void setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer) {
        core.setColumnRenderer(title, renderer);
    }

    /**
     * 按列标题设置列可见性（V2 列设置通道）：{@code visible=false} 把该列的
     * {@code TableColumn} 从视图列模型移出（表头与单元格即时消失），{@code true} 按叶子序
     * 回插原位。<b>数据不丢</b>——隐藏只是视图层移出，数据模型与编辑覆盖层不动，
     * {@link #getValueAt(int, int)}/{@link #getColumnCount()}（叶子口径）照常可读，恢复即回。
     *
     * <p><b>所见即所导</b>（裁定）：导出（{@link #toTsv()} / {@code exportCsv/exportTsv}
     * /剪贴板复制）只含可见列——隐藏列的标题与值不参与导出。与行筛选
     * （{@link #setFilter(int, String)}）正交：行筛选按数据模型进行，不受列隐藏影响。
     * 首个同名标题命中（与 {@link #setColumnRenderer} 同口径）；重复隐藏/恢复幂等。</p>
     *
     * <p>边界：内核经 TableColumn 移出/回插实现，本库表格默认关闭列拖动重排（视图序=叶子序），
     * 恢复位按叶子序计算；与列冻结/合并跨列的组合未定义（最小通道，列设置面板场景无此组合）。</p>
     *
     * <p>进行中的单元格编辑先收口（Wave4 B1——列结构变更，与行收口同语义）：JDK
     * {@code JTable.columnRemoved/columnAdded} 内自 {@code removeEditor}，未收口时隐藏/恢复
     * <b>任一列</b>都会把进行中的编辑静默丢弃（编辑值蒸发：不落格、不标脏、不入撤销栈）；
     * 现 stop 优先提交落原 raw 行，提交被拒（NUMBER 非法输入等）则取消。<b>先校验后收口</b>：
     * 非法标题抛 IAE 且不动编辑会话（Wave3 ① M1 先例）；可见性未变化的幂等调用是 no-op
     * ——不结构变更不收口（{@link #addRows(java.util.List)} 空列表先例）。</p>
     *
     * @param title   列标题（非 null；须命中叶子列）
     * @param visible true 恢复可见；false 隐藏
     * @throws IllegalArgumentException title 为 null 或未命中任何叶子列（此时编辑会话不动）
     */
    public void setColumnVisible(String title, boolean visible) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        int leaf = leafIndexOf(title);   // 先校验（未知标题 IAE）——非法参数不动编辑会话（Wave3 ① M1 先例）
        if (core.isLeafColumnVisible(leaf) == visible) return;   // 幂等 no-op：不结构变更不收口（addRows 空集先例）
        closeEditSession(true);   // Wave4 B1：列结构变更前收口——JTable columnRemoved/columnAdded 自
                                  // removeEditor 静默丢编辑；stop 优先提交落原 raw 行，被拒则取消
        core.setColumnVisible(leaf, visible);
    }

    /**
     * 按列标题读取列可见性（{@link #setColumnVisible(String, boolean)} 读侧）。
     * 与写侧不同，未知标题<b>不抛</b>而返回 true（「未隐藏」）：组合层以其裁列筛选口径时，
     * 自备 table 与标题集不一致的既有现场保持既有行为不抛。
     *
     * @param title 列标题
     * @return 可见 true；已隐藏 false；未知标题 true（未隐藏）
     */
    public boolean isColumnVisible(String title) {
        int leaf = indexOfLeafTitled(title);
        return leaf < 0 ? true : core.isLeafColumnVisible(leaf);
    }

    /** 按标题解析叶子索引（首个命中；-1 = 未命中）。 */
    private int leafIndexOf(String title) {
        int leaf = indexOfLeafTitled(title);
        if (leaf < 0) throw new IllegalArgumentException("no column titled: " + title);
        return leaf;
    }

    private int indexOfLeafTitled(String title) {
        List<AstTableColumn> leaves = model.getLeafColumns();
        for (int i = 0; i < leaves.size(); i++) {
            if (title.equals(leaves.get(i).title)) return i;
        }
        return -1;
    }
    /**
     * 挂载表体右键菜单（P1-C④）：popup trigger → 命中行同步选中（标准表格 UX）→ 菜单在光标处弹出；
     * null 撤销挂载。命中按几何行列（合并区被覆盖格命中为其自身格，P1-C② 注记沿用）；
     * 展开详情行不可选（右键命中详情行不改选中）；表头行为不变（右键维持既有排序语义，
     * 漏斗带右键不开面板——见 P1-C③ 勘误落裁）。
     * <p>业务在 action 里读 {@link #getSelectedRow()} / {@link #getValueAt(int, int)} 即所见即所得
     * （编辑覆盖层优先）。重复挂载先撤旧监听再装新（替换语义）；菜单自身的
     * show 幂等 / 空菜单 IAE 契约见 {@link AstContextMenu}。</p>
     *
     * @param menu 右键菜单；null 撤销挂载
     */
    public void setContextMenu(AstContextMenu menu) {
        if (contextMenuTrigger != null) {   // 替换/撤销：先精确摘除旧监听
            core.getTable().removeMouseListener(contextMenuTrigger);
            contextMenuTrigger = null;
        }
        this.contextMenu = menu;
        if (menu == null) return;
        contextMenuTrigger = new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { maybeShowContextMenu(e); }
            @Override public void mouseReleased(MouseEvent e) { maybeShowContextMenu(e); }
        };
        core.getTable().addMouseListener(contextMenuTrigger);
    }
    /** popup trigger 分流：命中数据行 → 同步选中；命中展开详情行 → 不改选中（详情行不可选）；坐标原样交菜单。 */
    private void maybeShowContextMenu(MouseEvent e) {
        if (contextMenu == null || !e.isPopupTrigger()) return;
        if (core.rowMenuShownRecently()) return;   // II5：行级菜单优先窗口内让位
        JTable t = core.getTable();
        int r = t.rowAtPoint(e.getPoint());
        if (r >= 0 && !core.isExpandedDetailViewRow(r)) {
            t.setRowSelectionInterval(r, r);   // 几何命中行同步选中（bridge 行经视图选择映射回数据行口径）
        }
        contextMenu.show(t, e.getX(), e.getY());
    }
    /**
     * 注册表尾合计聚合器（合计行为表格下方独立 JComponent，token 取色）。
     *
     * @param leafCol 叶子列索引
     * @param agg     聚合器；为 null 时默认求和
     * @throws IndexOutOfBoundsException 如果 leafCol 超出范围
     */
    public void setSummary(int leafCol, AstTableModel.Aggregator agg) {
        if (leafCol < 0 || leafCol >= model.leafCount()) throw new IndexOutOfBoundsException("leafCol " + leafCol);
        model.setSummary(leafCol, agg);
        footer.setVisible(model.hasSummary());
        revalidate(); repaint();
    }
    /**
     * 清除全部合计并隐藏表尾合计行。
     */
    public void clearSummary() {
        model.clearSummary();
        footer.setVisible(false);
        revalidate(); repaint();
    }
    /**
     * 设置行点击事件回调（单击数据行触发；展开详情行/展开指示区/表头不触发）。
     *
     * @param l 点击回调，接收被点击的数据视图行索引
     * @throws IllegalArgumentException 如果 listener 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addRowClickListener} /
     *     {@link #removeRowClickListener}。R7 门面聚合：改写门面 legacy 槽（不再直写内核单槽，
     *     已注册多播不被顶掉）。
     */
    @Deprecated
    public void setRowClickListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        legacyRowClickListener = l;
        installRowClickBridge();
    }

    /**
     * A5：注册行点击监听（多播，注册序触发；数据视图行号口径与旧 setter 一致）。
     * null 抛 IAE。
     */
    public void addRowClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rowClickListeners.add(l);
        installRowClickBridge();
    }

    /** A5：注销行点击监听。null/未注册无操作。 */
    public void removeRowClickListener(java.util.function.Consumer<Integer> l) { rowClickListeners.remove(l); }

    /**
     * R7 门面聚合：core 是单监听器槽——首个注册（add 或旧 setter）时装一次桥，
     * 桥内先扇出 legacy 槽、后多播；桥常驻内核，后续注册不重装不顶掉。
     */
    private void installRowClickBridge() {
        if (rowClickBridgeInstalled) return;
        rowClickBridgeInstalled = true;
        core.setRowClickListener(new java.util.function.Consumer<Integer>() {
            /** 内核桥行号 → 数据视图行号翻译后扇出。 */
            @Override public void accept(Integer bridgeRow) { fireRowClick(dataRowOfBridgeRow(bridgeRow)); }
        });
    }

    /** 行点击扇出：legacy 槽先（原体语义）、多播后（注册序）。 */
    private void fireRowClick(int dataRow) {
        if (legacyRowClickListener != null) legacyRowClickListener.accept(dataRow);
        for (java.util.function.Consumer<Integer> l : rowClickListeners.snapshot()) l.accept(dataRow);
    }

    /**
     * II5 行双击回调：双击（左键）数据行时触发一次，接收<b>数据视图行索引</b>
     * （与 {@link #setRowClickListener} 同口径；单击不触发）。
     *
     * @param l 双击回调，null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addRowDoubleClickListener} /
     *     {@link #removeRowDoubleClickListener}。R7 门面聚合：改写门面 legacy 槽（null 清除原语义，
     *     不再直写内核单槽，已注册多播不被顶掉）。
     */
    @Deprecated
    public void setRowDoubleClickListener(final Consumer<Integer> l) {
        legacyRowDoubleClickListener = l;
        installRowDoubleClickBridge();
    }

    /**
     * A5：注册行双击监听（多播，注册序触发；数据视图行号口径与旧 setter 一致）。
     * null 抛 IAE。
     */
    public void addRowDoubleClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rowDoubleClickListeners.add(l);
        installRowDoubleClickBridge();
    }

    /**
     * A5：注销行双击监听。null/未注册不改在册集合。
     * <p>终审修复（方案 a 门面卸载）：每次 remove 后若本槽空闲（legacy 槽空且多播表无活监听）即卸载
     * 内核桥——内核双击单槽置 null（从未注册时的原体状态，内核侧安全），恢复<b>未注册的落穿语义</b>：
     * 双击手势第二击不再被内核双击分支吞掉、重新落穿到行点击（与从未注册一致；add/remove 动态平衡，
     * AstTree remove 同口径）。下次 add / setRowDoubleClickListener 重装桥（install 幂等）。
     * 残余情形已不存在：监听器表是强引用，监听器只会经本方法出表，出表后即按上面的条件卸桥。</p>
     */
    public void removeRowDoubleClickListener(java.util.function.Consumer<Integer> l) {
        rowDoubleClickListeners.remove(l);
        uninstallRowDoubleClickBridgeIfIdle();
    }

    /** R7 门面聚合：行双击桥（core 单槽 IntConsumer → 门面扇出；install 幂等，终审起 remove 清空即卸）。 */
    private void installRowDoubleClickBridge() {
        if (rowDoubleClickBridgeInstalled) return;
        rowDoubleClickBridgeInstalled = true;
        core.setRowDoubleClickListener(new java.util.function.IntConsumer() {
            /** 内核桥行号 → 数据视图行号翻译后扇出。 */
            @Override public void accept(int bridgeRow) { fireRowDoubleClick(dataRowOfBridgeRow(bridgeRow)); }
        });
    }

    /**
     * 终审修复（方案 a 门面卸载，仅 remove 路径调用）：legacy 槽空且多播无活监听 → 内核置 null +
     * 复位标志（下次注册重装）。修复前桥常驻：add→remove 清空后内核双击分支仍按「注册态」return，
     * 双击手势第二击被永久吞（行点击只剩 1 次），与从未注册分叉。旧 setter 不走本卸载——其 null
     * 在 A5 前即于内核留空操作回调（第二击同样不落穿），按 A5 旧口逐字保留契约不改。
     */
    private void uninstallRowDoubleClickBridgeIfIdle() {
        if (!rowDoubleClickBridgeInstalled) return;
        if (legacyRowDoubleClickListener != null || rowDoubleClickListeners.liveCount() > 0) return;
        core.setRowDoubleClickListener(null);
        rowDoubleClickBridgeInstalled = false;
    }

    /** 行双击扇出：legacy 槽先（原体语义）、多播后（注册序）。 */
    private void fireRowDoubleClick(int dataRow) {
        if (legacyRowDoubleClickListener != null) legacyRowDoubleClickListener.accept(dataRow);
        for (java.util.function.Consumer<Integer> l : rowDoubleClickListeners.snapshot()) l.accept(dataRow);
    }

    /**
     * II5 行右键菜单提供器：右键按下数据行时在事件坐标弹出提供的
     * {@link AstContextMenu}（提供器返回 null 则不弹）。null = 右键透传默认行为。
     *
     * @param p 菜单提供器（入参为数据视图行索引），null 清除
     */
    public void setRowContextMenuProvider(final java.util.function.Function<Integer, AstContextMenu> p) {
        core.setRowContextMenuProvider(bridgeRow -> p == null ? null : p.apply(dataRowOfBridgeRow(bridgeRow)));
    }

    // --- 合并单元格 / 行状态（C9：数据 API + 内核合并视觉渲染，P1-C②）---
    /**
     * 设置合并单元格。
     * 锚点 (rawRow, leafCol) 向下跨 rowspan 行、向右跨 colspan 列；被覆盖的单元格由
     * 内核合并渲染阶段盖字（数据不受影响，取值仍按各自叶子格）。
     *
     * <p><b>合并视觉语义（spec §2，内核每次绘制重算，排序/过滤/展开后自动跟随视图）：</b></p>
     * <ul>
     *   <li><b>两遍绘制</b>：被合并格以行底色盖字并抹去合并区内的横向行分隔线；锚点格按
     *       合并矩形重绘文本（对齐锚点列 Align、CELL_PAD_X 内边距、合并矩形垂直居中、
     *       超宽省略号），右缘画上下缩 4px 的纵向分隔线。合并区域以<b>锚点行行底色整片填充</b>
     *       （被覆盖行的斑马/状态底色不在合并区内呈现）。文本取数据 API 值（编辑覆盖层
     *       优先），模型 span 数据原样存储（钳制仅在渲染层）。</li>
     *   <li><b>rowspan 跟随视图行序</b>：从锚点在当前视图位置起向下数 rowspan 个<b>可见数据行</b>
     *       ——跳过展开详情行（2.0 新现实），表尾截断；排序/过滤改变视图后合并区域随视图重算。</li>
     *   <li><b>colspan 截断</b>：在叶子列末尾、冻结边界（跨边界 span 两侧各自截断、互不越界）
     *       与自定义 renderer 列边界截断。</li>
     *   <li><b>自定义 renderer 列（{@link #setColumnRenderer} 注入）不支持合并视觉</b>：
     *       其格保持原 renderer 绘制、不进覆盖集；锚点列带自定义 renderer 时整个 span 不渲染。</li>
     *   <li><b>对比度</b>：锚点文字色 = 内核默认单元格文字色，底 = 行底色（选中/状态语义随行），
     *       light/dark 双主题 WCAG AA（≥4.5:1）由内核 selfCheck 断言。</li>
     * </ul>
     *
     * <p><b>V1 已知限制</b>（设计 §6，文档明示）：合并为纯渲染，点击/编辑命中仍按几何列
     * （编辑器命中合并区域不做）；冻结带内锚点的合并视觉不渲染（冻结覆盖层整带重绘覆盖之，
     * 带内格照常渲染）；锚点在第一列且开启展开时，合并底色会覆盖该行行首展开 chevron；
     * rowspan 跨越展开详情行时，合并底色会视觉上吸收该详情区块（V1 副作用）；
     * hover 高亮不延伸进合并区（合并底 = {@code rowBackground}，无 hover 叠加）；
     * covered 格 hover/选中视觉联动、动态改 span 的局部重绘优化不做（refresh 全量）。</p>
     *
     * <p>绕过本方法直接写模型（{@link AstTableModel#setSpan}）的调用方，须随后触发一次门面
     * 刷新（如改行数/数据的写方法或重建组件）：内核以 refresh 时重算的 span 存在性缓存作
     * 零开销门控，模型写方法无通知机制（契约同展开状态）。本方法已内含刷新。</p>
     *
     * @param rawRow   原始行索引
     * @param leafCol  叶子列索引
     * @param rowspan  向下跨行数（≥1）
     * @param colspan  向右跨列数（≥1）
     * @throws IndexOutOfBoundsException 如果 rawRow 或 leafCol 超出有效范围
     * @throws IllegalArgumentException 如果 rowspan 或 colspan 小于 1
     */
    public void setSpan(int rawRow, int leafCol, int rowspan, int colspan) {
        model.setSpan(rawRow, leafCol, rowspan, colspan);
        core.refresh();
    }
    /**
     * 设置行状态，影响整行底色。
     *
     * @param rawRow 原始行索引
     * @param st     行状态
     * @throws IllegalArgumentException 如果 status 为 null
     */
    public void setRowStatus(int rawRow, AstTableModel.Status st) {
        core.invalidateRowColorMemo();   // 行色 memo 键不含 status（2026-10-05 审查修复）
        if (st == null) throw new IllegalArgumentException("status must not be null");
        model.setRowStatus(rawRow, st);
        core.repaint();
    }

    // ===================== 功能 API 三族（2026-11-05 批一）=====================

    /**
     * 按值查首个匹配行（2026-11-05 批一）：在<b>实效值</b>（编辑覆盖层优先）上 equals
     * 匹配指定列，返回首个命中的<b>原始行号</b>（升序首个；跨排序/过滤稳定，
     * 与 setRowStatus/setSpan 同口径）。
     *
     * @param leafCol 叶子列索引（0..getColumnCount()-1）
     * @param value   目标值（null 不匹配）
     * @return 命中的原始行号；无匹配 -1
     * @throws IllegalArgumentException 列越界
     */
    public int findRow(int leafCol, Object value) {
        checkLeafCol(leafCol, "findRow");
        int[] all = core.findRows(leafCol, value);
        return all.length == 0 ? -1 : all[0];
    }

    /**
     * 按值查全部匹配行（2026-11-05 批一；口径同 {@link #findRow}）。
     *
     * @param leafCol 叶子列索引
     * @param value   目标值
     * @return 升序原始行号数组；无命中为空数组（非 null）
     */
    public int[] findRows(int leafCol, Object value) {
        checkLeafCol(leafCol, "findRows");
        return core.findRows(leafCol, value);
    }

    /** 列参数守卫（批一三族共用）。 */
    private void checkLeafCol(int leafCol, String what) {
        if (leafCol < 0 || leafCol >= getColumnCount())
            throw new IllegalArgumentException(what + ": leafCol out of range [0,"
                    + (getColumnCount() - 1) + "]: " + leafCol);
    }

    /**
     * 设置<b>单元格</b>自定义底色（2026-11-05 批一）。优先级：格色 > 行色
     * ({@link #setRowBackground}) > 行状态色斑 ({@link #setRowStatus}) > 斑马纹 > 默认
     * ——显式调用即最后意图，压过语义状态；选中/hover/闪示等瞬态反馈仍最高。
     * <p>消费方选色须自保文字对比度（文字色走主题 ink 派生链，库不代选色）。</p>
     *
     * @param rawRow  原始行号
     * @param leafCol 叶子列索引
     * @param bg      底色；null = 清除该格
     */
    public void setCellBackground(int rawRow, int leafCol, Color bg) {
        checkLeafCol(leafCol, "setCellBackground");
        core.setCellBackground(rawRow, leafCol, bg);
    }

    /**
     * 清除单元格自定义底色（2026-11-05 批一）。
     *
     * @param rawRow  原始行号
     * @param leafCol 叶子列索引
     */
    public void clearCellBackground(int rawRow, int leafCol) {
        core.setCellBackground(rawRow, leafCol, null);
    }

    /**
     * 清除全部单元格自定义底色（2026-11-05 批一；行色不受影响）。
     */
    public void clearAllCellBackgrounds() { core.clearAllCellBackgrounds(); }

    /**
     * 读回单元格自定义底色（2026-11-05 批一；未设置返回 null）。
     *
     * @param rawRow  原始行号
     * @param leafCol 叶子列索引
     * @return 底色或 null
     */
    public Color getCellBackground(int rawRow, int leafCol) {
        return core.cellBackgroundColor(rawRow, leafCol);
    }

    /**
     * 设置<b>行</b>自定义底色（2026-11-05 批一；整行生效，优先级见
     * {@link #setCellBackground}）。null = 清除该行。
     *
     * @param rawRow 原始行号
     * @param bg     底色或 null
     */
    public void setRowBackground(int rawRow, Color bg) {
        core.invalidateRowColorMemo();   // 行色 memo 不含自定义色键
        core.setRowBackground(rawRow, bg);
    }

    /**
     * 清除行自定义底色（2026-11-05 批一）。
     *
     * @param rawRow 原始行号
     */
    public void clearRowBackground(int rawRow) { setRowBackground(rawRow, null); }

    /**
     * 读回行自定义底色（2026-11-05 批一；未设置返回 null）。
     *
     * @param rawRow 原始行号
     * @return 底色或 null
     */
    public Color getRowBackground(int rawRow) { return core.rowBackgroundColor(rawRow); }

    /**
     * 设置<b>单元格</b>自定义墨色（2026-11-06 批三）：优先级 格墨 > 行墨 > 默认主题墨。
     * 自定义墨不参与底色派生——消费方选墨须自保对格底对比度（同批一底色族口径）。
     *
     * @param rawRow  原始行号
     * @param leafCol 叶子列索引（越界抛 IAE）
     * @param fg      墨色；null = 清除
     */
    public void setCellForeground(int rawRow, int leafCol, Color fg) {
        checkLeafCol(leafCol, "setCellForeground");
        core.setCellForeground(rawRow, leafCol, fg);
    }

    /**
     * 读回单元格自定义墨色（批三；未设置 null）。
     */
    public Color getCellForeground(int rawRow, int leafCol) {
        return core.cellForegroundColor(rawRow, leafCol);
    }

    /**
     * 设置<b>行</b>自定义墨色（2026-11-06 批三；整行生效）。null = 清除。
     */
    public void setRowForeground(int rawRow, Color fg) { core.setRowForeground(rawRow, fg); }

    /**
     * 读回行自定义墨色（批三；未设置 null）。
     */
    public Color getRowForeground(int rawRow) { return core.rowForegroundColor(rawRow); }

    /**
     * 动态列宽（2026-11-06 批三）：按列标题（叶子列首个 equals 匹配）设像素宽，
     * 走 Swing 列模型 setPreferredWidth（即时生效，不重建表格）。
     *
     * @param title 列标题（无匹配抛 IllegalArgumentException）
     * @param width 新宽（&lt; 40 钳制为 40——内核 COL_MIN_W 口径）
     */
    public void setColumnWidth(String title, int width) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        java.util.List<AstTableColumn> leaves = model.getLeafColumns();
        for (int i = 0; i < leaves.size(); i++) {
            if (title.equals(leaves.get(i).title)) {
                int w = Math.max(40, width);
                // 视图列模型定位（隐藏列场景 convertColumnIndexToView = -1 时仍写 preferred，
                // 恢复可见时生效；configureColumns 同源 setPreferredWidth 口径）
                javax.swing.table.TableColumn tc =
                        core.table.getColumnModel().getColumn(
                                core.table.convertColumnIndexToView(i) < 0
                                        ? i : core.table.convertColumnIndexToView(i));
                tc.setPreferredWidth(w);
                tc.setWidth(w);
                core.table.doLayout();
                core.repaint();
                return;
            }
        }
        throw new IllegalArgumentException("no such column: " + title);
    }

    /** 值事件：格编辑监听多播列表（2026-11-05 批一）。 */
    private final java.util.List<AstTableCore.CellEditListener> cellEditListeners =
            new java.util.ArrayList<AstTableCore.CellEditListener>();
    /** 值事件：列值监听（leafCol → 有序列表；2026-11-05 批一）。 */
    private final java.util.Map<Integer, java.util.List<java.util.function.BiConsumer<Object, Object>>> columnValueListeners =
            new java.util.LinkedHashMap<Integer, java.util.List<java.util.function.BiConsumer<Object, Object>>>();
    /** 值事件桥是否已装（core 单槽 → 门面聚合广播只装一次）。 */
    private boolean editBridgeInstalled;

    // ---- A5（R7 门面聚合）：行点击/行双击/粘贴聚合 三槽——门面持 ListenerList + legacy 槽，
    //      向内核单槽 setter 转发一个桥接 lambda 扇出（桥常驻内核，首个注册时装一次；
    //      addCellEditListener 批一先例；内核单槽字段/语义不动）----
    /** A5（R7）：行点击多播（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> rowClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();
    /** A5（R7）：行点击 legacy 单槽（旧 setRowClickListener 改写此处，不再直写内核）。 */
    private java.util.function.Consumer<Integer> legacyRowClickListener;
    /** 行点击桥是否已装（core 单槽 → 门面扇出只装一次）。 */
    private boolean rowClickBridgeInstalled;
    /** A5（R7）：行双击多播（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> rowDoubleClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();
    /** A5（R7）：行双击 legacy 单槽（旧 setRowDoubleClickListener 改写此处；null=清除原语义）。 */
    private java.util.function.Consumer<Integer> legacyRowDoubleClickListener;
    /** 行双击桥是否已装（core 单槽 → 门面扇出；终审起装/卸随需求——清空即卸，不再常驻）。 */
    private boolean rowDoubleClickBridgeInstalled;
    /** A5（R7）：粘贴聚合多播（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<PasteListener> pasteListeners =
            new org.swelement.core.ListenerList<PasteListener>();
    /** A5（R7）：粘贴聚合 legacy 单槽（旧 setPasteListener 改写此处；null=清除原语义）。 */
    private PasteListener legacyPasteListener;
    /** 粘贴聚合桥是否已装（core 单槽 → 门面扇出只装一次）。 */
    private boolean pasteBridgeInstalled;

    /**
     * 注册单元格编辑监听（2026-11-05 批一）：编辑提交与批量提交脏行
     * （commitDirtyRows）两路都会回调；raw 行 + 叶子列口径。
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addCellEditListener(AstTableCore.CellEditListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        cellEditListeners.add(l);
        installEditBridge();
    }

    /**
     * 注销单元格编辑监听（2026-11-05 批一）。
     *
     * @param l 此前注册的监听器
     */
    public void removeCellEditListener(AstTableCore.CellEditListener l) { cellEditListeners.remove(l); }

    /**
     * 注册<b>列值监听</b>（2026-11-05 批一）——「某列值变化触发事件」的便捷口：
     * 该列任何单元格编辑提交（含批量提交脏行路径）时回调 {@code (旧值, 新值)}。
     * 与 {@link #addCellEditListener} 同源（内部经同一广播）。
     *
     * @param leafCol 叶子列索引（越界抛 IllegalArgumentException）
     * @param l       监听器 BiConsumer&lt;旧值, 新值&gt;（null 抛 IllegalArgumentException）
     */
    public void addColumnValueListener(int leafCol, java.util.function.BiConsumer<Object, Object> l) {
        checkLeafCol(leafCol, "addColumnValueListener");
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        java.util.List<java.util.function.BiConsumer<Object, Object>> list = columnValueListeners.get(leafCol);
        if (list == null) {
            list = new java.util.ArrayList<java.util.function.BiConsumer<Object, Object>>();
            columnValueListeners.put(leafCol, list);
        }
        list.add(l);
        installEditBridge();
    }

    /**
     * 注销列值监听（2026-11-05 批一）。
     *
     * @param leafCol 叶子列索引
     * @param l       此前注册的监听器
     */
    public void removeColumnValueListener(int leafCol, java.util.function.BiConsumer<Object, Object> l) {
        java.util.List<java.util.function.BiConsumer<Object, Object>> list = columnValueListeners.get(leafCol);
        if (list != null) list.remove(l);
    }

    /**
     * 值事件桥安装（2026-11-05 批一）：core 是单监听器槽——门面聚合两类监听
     * （CellEditListener 全量 + 列值过滤）为一次广播，首个注册时装一次。
     */
    private void installEditBridge() {
        if (editBridgeInstalled) return;
        editBridgeInstalled = true;
        core.setCellEditListener(new AstTableCore.CellEditListener() {
            @Override public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                for (AstTableCore.CellEditListener l : new java.util.ArrayList<AstTableCore.CellEditListener>(cellEditListeners)) {
                    l.cellEdited(rawRow, leafCol, oldVal, newVal);
                }
                java.util.List<java.util.function.BiConsumer<Object, Object>> cs = columnValueListeners.get(leafCol);
                if (cs != null) {
                    for (java.util.function.BiConsumer<Object, Object> c
                            : new java.util.ArrayList<java.util.function.BiConsumer<Object, Object>>(cs)) {
                        c.accept(oldVal, newVal);
                    }
                }
            }
        });
    }

    // --- 空状态 ---

    /**
     * 判断当前是否处于「无可见数据」状态（含筛选到 0 行）。
     *
     * @return true 如果当前可见行数为 0
     */
    boolean isEmptyData() { return getRowCount() == 0; }

    /**
     * 设置数据为空时显示于视口中央的组件。
     * 例如 {@code t.setEmptyComponent(new AstEmpty("暂无数据"))}。
     * 传 null 移除空状态组件（回到「只有空表头」）。
     * 空态显示中重复调用可随时更换组件（立即重装生效）。
     * 表头与表尾不受影响；筛选/清空数据后自动切换显示。
     * <p>2.0 变化：组件显示于内核滚动视口中央（表头仍可见）；1.x 为替换表体。</p>
     *
     * @param c 空状态组件；不能是表格内核自身
     * @throws IllegalArgumentException 如果 c 是表格内核或内核表格
     */
    public void setEmptyComponent(JComponent c) {
        if (c == core || c == core.getTable())
            throw new IllegalArgumentException("emptyComponent must not be the table kernel");
        if (emptyComponent != null) emptyHost.remove(emptyComponent);
        this.emptyComponent = c;
        // Task 4 顺手修：空态激活中换组件必须强制重装（先还原视口，syncEmptyState 再装新组件），
        // 否则 syncEmptyState 判定「已是空态」提前返回，视口停在已被移除旧组件的空宿主上（1.x 既有怪癖）
        if (core.getViewportView() == emptyHost) core.setViewportView(core.getTable());
        syncEmptyState();
    }
    /**
     * 获取当前空状态组件。
     *
     * @return 当前空状态组件；可能为 null
     */
    public JComponent getEmptyComponent() { return emptyComponent; }

    /**
     * 同步「表格视口 ↔ 空状态组件」的切换：
     * 数据为空且设置了空状态组件时，把内核视口内容换成空状态宿主（组件居中）；
     * 其余情况视口内容为内核表格。
     */
    private void syncEmptyState() {
        boolean showEmpty = isEmptyData() && emptyComponent != null;
        boolean shown = core.getViewportView() == emptyHost;
        if (showEmpty == shown) return;                     // 已是目标状态
        if (showEmpty) {
            emptyHost.add(emptyComponent, BorderLayout.CENTER);
            core.setViewportView(emptyHost);
        } else {
            emptyHost.removeAll();
            core.setViewportView(core.getTable());
        }
        revalidate(); repaint();
    }

    /**
     * 获取所有叶子列的总宽度。
     *
     * @return 总宽度（px）
     */
    public int getTotalWidth() {
        int w = 0;
        for (AstTableColumn c : model.getLeafColumns()) w += c.width;
        return w;
    }

    // ==================== 导出（P1-C①；分页口径 2026-09-28 明示 + allRows 重载） ====================

    /**
     * 导出当前视图为 CSV 文件（RFC 4180、UTF-8 带 BOM）：排序+过滤后的可见行 × <b>可见</b>
     * 叶子列（{@code setColumnVisible(title,false)} 隐藏的列不参与导出——所见即所导，V2-1 裁定），
     * 首行为叶子列标题；行展开详情/合计行/行状态不参与。
     * <p><b>分页口径</b>：{@code setPageSize} 开启分页时本方法导出<b>仅当前页</b>
     * （视图派生物随页切换——与 {@link #getRowCount()} / {@link #getValueAt(int, int)} 同口径）；
     * 需要跨页全量时用 {@link #exportCsv(java.io.File, boolean)}（{@code allRows=true}）。</p>
     * <p>合并视觉（P1-C② 已实现）不影响导出——仍按叶子格数据逐行（被合并格各自导出自身值）。
     * 单元格取值「编辑覆盖层优先」——
     * 导出包含未提交的编辑（所见即所得）。</p>
     *
     * @param out 目标文件（非 null）
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportCsv(java.io.File out) throws java.io.IOException {
        return org.swelement.framework.util.TableExportUtil.exportCsv(out, leafTitles(), exportCells());
    }

    /**
     * 导出视图为 CSV 文件（口径开关）：{@code allRows=false} 与 {@link #exportCsv(java.io.File)}
     * 同口径（分页开启 = 仅当前页）；{@code allRows=true} 遍历<b>模型全量视图</b>——
     * 筛选+排序后的全部行（绕过分页切片，含全部页）。全量收集为只读遍历：临时绕过切片、
     * 收集后即恢复分页几何与页号，<b>不改动当前页状态与选择</b>（内核选中与模型侧镜像
     * 均保持）；分页未开启时两口径等价。
     *
     * @param out     目标文件（非 null）
     * @param allRows true = 全量视图（跨页）；false = 当前视图（分页开启 = 当前页）
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportCsv(java.io.File out, boolean allRows) throws java.io.IOException {
        return org.swelement.framework.util.TableExportUtil.exportCsv(
            out, leafTitles(), allRows ? exportCellsAllRows() : exportCells());
    }

    /**
     * 导出视图为 TSV 文件（UTF-8 无 BOM、{@code \r\n} 行界——{@link #toTsv()} 同文本口径落盘）。
     * {@code allRows} 语义同 {@link #exportCsv(java.io.File, boolean)}：分页开启时
     * {@code false} = 当前页（与 {@link #toTsv()} 一致）、{@code true} = 全量视图（跨页，
     * 只读收集不扰动分页几何与选择）。
     *
     * @param out     目标文件（非 null）
     * @param allRows true = 全量视图（跨页）；false = 当前视图（分页开启 = 当前页）
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportTsv(java.io.File out, boolean allRows) throws java.io.IOException {
        // 流式落盘（批二十二性能清偿）：原 toTsv→String→bytes 全量驻留三份，大数据集峰值约 4 倍
        org.swelement.framework.util.TableExportUtil.writeTsv(
            out, leafTitles(), allRows ? exportCellsAllRows() : exportCells());
        return out;
    }

    /**
     * 导出视图为 Excel 打开友好的 XML 电子表格（批二十五：SpreadsheetML 2003，.xls 扩展名
     * Excel/WPS 双击直开；表头加粗灰底 + 列宽估算 + 数字单元格类型保留——见
     * {@link org.swelement.framework.util.TableExportUtil#writeExcelML}）。数据口径与
     * {@link #exportCsv(java.io.File, boolean)} 完全一致：{@code false} = 当前视图
     * （分页开启 = 当前页）、{@code true} = 全量视图（跨页）。
     *
     * @param out     目标文件（建议 .xls 扩展名）
     * @param allRows true = 全量视图（跨页）；false = 当前视图
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportExcel(java.io.File out, boolean allRows) throws java.io.IOException {
        org.swelement.framework.util.TableExportUtil.writeExcelML(
            out, leafTitles(), allRows ? exportCellsAllRows() : exportCells());
        return out;
    }

    /**
     * HTML 报表导出（导出家族第五路，批三十四）：自包含 HTML5（charset 中文直开 +
     * 内联样式 + 打印友好）。
     *
     * @param out     目标文件（建议 .html 扩展名）
     * @param allRows true = 全量视图（跨页）；false = 当前视图
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportHtml(java.io.File out, boolean allRows) throws java.io.IOException {
        org.swelement.framework.util.TableExportUtil.writeHtml(
            out, null, leafTitles(), allRows ? exportCellsAllRows() : exportCells());
        return out;
    }

    /**
     * 生成当前视图的 TSV 文本（剪贴板口径，见 {@link #copyTsvToClipboard()}）。
     * <b>分页口径</b>：分页开启时 = 当前页（与 {@link #exportCsv(java.io.File)} 同口径）；
     * 全量落盘用 {@link #exportTsv(java.io.File, boolean)}。
     */
    public String toTsv() {
        return org.swelement.framework.util.TableExportUtil.toTsv(leafTitles(), exportCells());
    }

    /** 把当前视图以 TSV 复制到系统剪贴板（EDT 调用；Excel 可直接粘贴）。
     * 分页开启时 = 当前页（同 {@link #toTsv()} 口径）。 */
    public void copyTsvToClipboard() {
        java.awt.datatransfer.StringSelection sel =
                new java.awt.datatransfer.StringSelection(toTsv());
        java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
    }

    private java.util.List<String> leafTitles() {
        java.util.List<String> titles = new java.util.ArrayList<String>();
        for (int i = 0; i < model.getLeafColumns().size(); i++) {
            if (!core.isLeafColumnVisible(i)) continue;   // 所见即所导：隐藏列标题不参与
            titles.add(model.getLeafColumns().get(i).title);
        }
        return titles;
    }

    private java.util.List<java.util.List<String>> exportCells() {
        int cols = getColumnCount();
        java.util.List<java.util.List<String>> cells = new java.util.ArrayList<java.util.List<String>>();
        for (int br = 0, m = core.bridge.getRowCount(); br < m; br++) {
            if (!bridgeRowVisible(br) || core.bridge.isExpandedRow(br)) continue; // 展开详情行不参与
            java.util.List<String> row = new java.util.ArrayList<String>(cols);
            for (int c = 0; c < cols; c++) {
                if (!core.isLeafColumnVisible(c)) continue;   // 所见即所导：隐藏列值不参与
                Object v = core.getValueAt(br, c); // 桥行寻址；内核取值口覆盖层优先，与 getValueAt 语义一致
                row.add(v == null ? "" : String.valueOf(v));
            }
            cells.add(row);
        }
        return cells;
    }

    /**
     * 全量视图导出格（{@code allRows=true} 口径，P2 2026-09-28）：分页开启时临时绕过
     * 切片收集「筛选+排序后的全部行」，随后恢复分页几何与页号——<b>只读遍历，不改动
     * 当前页状态与选择</b>。
     *
     * <p>实现口径：先按 <b>raw 行</b>快照当前选择（视图行号跨重建失效，raw 行稳定），
     * 再直接改模型 {@code setPageSize(0)}（全量视图）→ 经桥遍历（桥映射按 {@code viewGen}
     * 惰性重建，自动读全量行；期间不 {@code core.refresh()}——UI 全程不见中间态）→
     * finally 恢复 {@code setPageSize(原值) + setPage(原页号)} → 末尾一次
     * {@code core.refresh()}（桥/行高/span 与恢复后视图重同步，数据与导出前逐值一致）。
     * 两处状态还原：① 模型分页重建触发 {@code selectionChanged}（门面监听会把内核选择
     * 清掉）——遍历期间以 {@link #syncingSelection} 守卫抑制「模型 → UI」驱动；
     * ② {@code refresh()} 的 {@code fireTableDataChanged()} 会清 JTable 选择（HEADER_ROW
     * 事件，JTable 既有行为）——恢复后视图行集与导出前一致，按快照 raw 行映射回桥行经
     * {@code core.setSelectedRows} 恢复内核选择，选择事件再驱动 {@link #mirrorSelectionToModel()}
     * 回镜模型侧（末尾显式补一次，等值即跳过）。分页未开启时与 {@link #exportCells()}
     * 同一结果。</p>
     */
    private java.util.List<java.util.List<String>> exportCellsAllRows() {
        if (model.getPageSize() <= 0) return exportCells();   // 分页未开启：两口径等价
        final int savedSize = model.getPageSize();
        final int savedPage = model.getPage();
        java.util.List<Integer> selRaw = new java.util.ArrayList<Integer>();   // 选择快照（raw 行键控）
        for (int br : core.getSelectedRows()) {
            if (!core.bridge.isExpandedRow(br)) selRaw.add(core.bridge.rawRowOf(br));
        }
        java.util.List<java.util.List<String>> cells;
        syncingSelection = true;   // 抑制模型分页重建的选择事件驱动内核（选择零扰动）
        try {
            model.setPageSize(0);  // 全量视图（绕过分页切片；不 refresh——UI 不见中间态）
            try {
                cells = exportCells();
            } finally {
                model.setPageSize(savedSize);   // 恢复分页几何
                model.setPage(savedPage);       // 恢复页号（重建路径中页号被归位过，显式回设）
            }
        } finally {
            syncingSelection = false;
        }
        core.refresh();   // fireTableDataChanged 清 JTable 选择——下面按快照恢复（视图行集已复原）
        if (!selRaw.isEmpty()) {
            int[] brs = new int[selRaw.size()];
            int n = 0;
            for (int br = 0, m = core.bridge.getRowCount(); br < m; br++) {
                if (core.bridge.isExpandedRow(br)) continue;
                if (selRaw.contains(core.bridge.rawRowOf(br))) brs[n++] = br;
            }
            core.setSelectedRows(Arrays.copyOf(brs, n));
        }
        mirrorSelectionToModel();   // 重建清了模型侧选择：从内核选择回镜恢复（等值即跳过）
        return cells;
    }

    // --- 行号互转（门面数据视图行号 ↔ 内核桥交错行号；口径见类 javadoc）---

    /**
     * 桥行在「src 视图 + 门面筛选」联合作用下是否可见。
     * 展开详情行跟随其数据行判定（与内核 RowFilter 同语义：多列 AND、列包含匹配）。
     *
     * @param bridgeRow 桥行索引
     * @return true 如果可见
     */
    private boolean bridgeRowVisible(int bridgeRow) {
        int r = bridgeRow;
        if (core.bridge.isExpandedRow(r)) r = r - 1;        // 展开详情行跟随其数据行
        if (r < 0 || r >= core.bridge.getRowCount()) return false;
        for (Map.Entry<Integer, String> q : filterQueries.entrySet()) {
            if (!String.valueOf(core.getValueAt(r, q.getKey())).contains(q.getValue())) return false;
        }
        return true;
    }

    /**
     * 门面数据视图行号 → 桥行号（在可见数据行中数到第 row 个）。
     *
     * @param row 数据视图行号（≥ 0）
     * @return 对应桥行号
     * @throws IndexOutOfBoundsException 如果 row 超出可见数据行范围
     */
    private int bridgeRowOfDataRow(int row) {
        if (row < 0) throw new IndexOutOfBoundsException("row " + row);
        int seen = -1;
        for (int r = 0, n = core.bridge.getRowCount(); r < n; r++) {
            if (!bridgeRowVisible(r) || core.bridge.isExpandedRow(r)) continue;
            if (++seen == row) return r;
        }
        throw new IndexOutOfBoundsException("row " + row);
    }

    /**
     * 桥行号 → 门面数据视图行号（统计其之前可见数据行个数；桥行自身须为可见数据行）。
     *
     * @param bridgeRow 桥行号
     * @return 数据视图行号
     */
    private int dataRowOfBridgeRow(int bridgeRow) {
        int seen = -1;
        for (int r = 0; r <= bridgeRow && r < core.bridge.getRowCount(); r++) {
            if (bridgeRowVisible(r) && !core.bridge.isExpandedRow(r)) seen++;
        }
        return seen;
    }

    // --- 主题同步 ---
    /**
     * 主题变更钩子（库内既定模式：本组件由基类注册为 ThemeChangeListener，
     * removeNotify 时自动移除监听）：同步内核 viewport/表头底色并重绘（viewport 背景
     * 在内核构造时只设一次，不重置会滞留旧色——T2 审查强制项），表尾为独立
     * {@link AstDisplayComponent} 自行重绘。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (core == null) return;   // B7：构造中断保护——构造器 IAE 时基类已注册监听、字段未赋值
        core.themeSync();
        applyFooterTier();
    }

    // --- Layout ---
    /**
     * 当前可见数据行数（不含展开详情行；口径同 {@link #getRowCount()} 的内核列筛选）。
     *
     * @return 可见数据行数
     */
    private int visibleDataRowCount() {
        int n = 0;
        for (int r = 0, m = core.bridge.getRowCount(); r < m; r++)
            if (bridgeRowVisible(r) && !core.bridge.isExpandedRow(r)) n++;
        return n;
    }

    /**
     * 获取首选尺寸（1.x 公式，无显式 {@code setPreferredSize} 时）：
     * 宽 = 各叶子列宽之和 + 2；高 = 表头 + 可见数据行 × 行高 + 展开详情行 × 80
     * （{@link AstTableCore#EXPAND_H}）+ 表尾合计行 + 2；无可见数据行且设了空状态组件时，
     * 表体高度给空状态组件留出（至少 3 行，避免被压扁，1.x 同口径）。
     *
     * <p>显式 {@code setPreferredSize(...)} 过时按标准 JComponent 契约返回显式值
     * （1.x 公开 API 兼容——否则显式设定静默失效）。</p>
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        int dataRows = visibleDataRowCount();
        int bodyH = dataRows * core.rowHeight()
            + (getRowCount() - dataRows) * AstTableCore.EXPAND_H;
        if (bodyH == 0 && emptyComponent != null) {
            bodyH = Math.max(core.rowHeight() * 3, emptyComponent.getPreferredSize().height);
        }
        return new Dimension(getTotalWidth() + 2,
            core.headerHeight() + bodyH + footer.getPreferredHeight() + 2);
    }
    /**
     * 获取最小尺寸（1.x 公式，无显式 {@code setMinimumSize} 时）：至少一列一行 + 2。
     * 显式 {@code setMinimumSize(...)} 过时按标准 JComponent 契约返回显式值。
     *
     * @return 最小尺寸
     */
    @Override public Dimension getMinimumSize() {
        if (isMinimumSizeSet()) return super.getMinimumSize();
        return new Dimension(getTotalWidth() + 2, core.headerHeight() + core.rowHeight());
    }

    // ===================== SummaryFooter（合计行，表格下方独立 JComponent）=====================
    /**
     * 表尾合计行 — 独立 {@link AstDisplayComponent}（非 JTable 行）。
     * 有合计数据时可见；token 取色（fillBlank 底 / 上缘分隔线 borderBase 派生墨
     * （Wave4 C4，headerSeparator 同款 ≥3:1）/ textPrimary 文字，对比度断言把关），
     * 对齐与「合计」首列标签语义同 1.x FooterView。
     */
    private class SummaryFooter extends AstDisplayComponent {
        private int rowH = 32;
        private Font cellFont;

        /** 创建表尾合计行，初始隐藏。 */
        SummaryFooter() {
            setVisible(false);
            this.cellFont = tierFont(SIZE_DEFAULT);
        }

        /** 应用尺寸档位（行高/字体）。 */
        void applyTier(int h, Font f) { rowH = h; cellFont = f; repaint(); }

        /** 首选高度：有合计时为行高，否则 0。 */
        int getPreferredHeight() { return model.hasSummary() ? rowH : 0; }

        @Override public Dimension getPreferredSize() {
            return new Dimension(Math.max(1, getTotalWidth()), getPreferredHeight());
        }

        /**
         * 绘制合计行：fillBlank 底 + 顶部分隔线 + 各叶子列聚合文本（按列对齐，
         * 未注册聚合的首列显示「合计」标签）。
         *
         * @param g 图形上下文
         */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            Color bg = theme().getFillBlank();
            g2.setColor(bg);
            g2.fillRect(0, 0, w, h);
            // Wave4 C4：上缘分隔线与内核 headerSeparator（Wave3 ⑥ B1）同角色——表尾底与
            // 上方表体末行视觉相邻，分隔线实际承担合计区/表体区分（1.4.11 适用面）；
            // borderBase 复合基调对 fillBlank 仅 1.33:1 不达，同款「派生 + 就地断言」。
            Color sep = ElementTheme.ensureContrast(
                    ElementTheme.composite(theme().getBorderBase(), bg), bg, 3.0f);
            ElementTheme.assertContrast(sep, bg, "AstTable 合计行分隔线 vs 表尾底", 3.0f);
            g2.setColor(sep);
            g2.drawLine(0, 0, w, 0);
            Color ink = ElementTheme.composite(theme().getTextPrimary(), bg);
            ElementTheme.assertContrast(ink, bg, "AstTable 合计行文字 vs 表尾底");
            g2.setColor(ink);
            g2.setFont(cellFont);
            FontMetrics fm = g2.getFontMetrics();
            List<AstTableColumn> leaves = model.getLeafColumns();
            int x = 0;
            for (int c = 0; c < leaves.size(); c++) {
                AstTableColumn col = leaves.get(c);
                String text = summaryText(c);
                int tx = alignX(x, col.width, fm.stringWidth(text), col.align, CELL_PAD_X);
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(clipText(g2, text, col.width - 2 * CELL_PAD_X), tx, ty);
                x += col.width;
            }
            g2.dispose();
        }

        /**
         * 获取指定叶子列的合计文本。
         * 未注册合计的首列显示「合计」标签，其余未注册列留空（1.x 同语义）。
         *
         * @param c 叶子列索引
         * @return 合计显示文本
         */
        String summaryText(int c) {
            if (!model.hasSummary(c)) return c == 0 ? AstMessages.get("table.summary.total") : "";
            Object v = model.getSummary(c);
            return v == null ? "" : String.valueOf(v);
        }

        @Override protected void selfCheck() { }
    }

    // --- 文本/对齐工具（1.x 同式；表尾绘制复用）---
    /**
     * 根据对齐方式计算文本左缘 X 坐标。
     *
     * @param cellX 单元格左边界
     * @param cellW 单元格宽度
     * @param textW 文本宽度
     * @param align 对齐方式
     * @param pad   内边距
     * @return 文本左缘 X 坐标
     */
    private static int alignX(int cellX, int cellW, int textW, Align align, int pad) {
        if (align == Align.CENTER) return cellX + (cellW - textW) / 2;
        if (align == Align.RIGHT) return cellX + cellW - textW - pad;
        return cellX + pad;
    }
    /**
     * 裁剪文本：如果超出最大宽度则截断并追加省略号。
     *
     * @param g2      图形上下文
     * @param text    原始文本
     * @param maxW    最大宽度（px）
     * @return 裁剪后的文本
     */
    private static String clipText(Graphics2D g2, String text, int maxW) {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return ell;
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    // --- Self-check ---
    /**
     * 运行表格组件的全面自检（需 {@code java -ea}，EDT 上执行）。
     * 覆盖：构造器参数校验、数据 API（addRow/setRows/getRowCount/getValueAt/selection）、
     * 尺寸档位、排序（model.sort + 表头点击循环）、筛选（model.filter + 门面 RowFilter 双路径）、
     * 展开（chevron 点击 + 键盘跳过展开行）、编辑（双击提交/取消 + 覆盖层取值）、
     * 多选语义（Ctrl toggle / 单击替换 + 选择完整镜像到模型侧）、
     * 模型侧多选恢复（getSelectedViewRows/isSelectedView 与 UI 一致、toggleSelectAll 驱动内核、
     * 展开行排除）与门面批量 API（getSelectedRows/setSelectedRows/clearRowSelection）、
     * 合计行、合并/状态模型 API、空状态、
     * 多级表头（两段式：组行跨子列居中 + 叶子行标题/chevron，高度翻倍、组行点击不排序、
     * 无组单行回归、与多选/展开/排序/筛选兼容，2.0 特性补齐 T2）、
     * 显式 setPreferredSize/setMinimumSize 兼容 + 无显式值时 1.x 自然首选/最小公式、
     * 四主题同步与离屏绘制（内核绘制内含对比度断言）、
     * setColumnRenderer 注入自定义 renderer（V2 T6：sparkline 列 primary 像素 + 未知列抛 IAE）、
     * 客户端分页（门面转发：getRowCount 随页切换、setPage 取值、setPageSize(0) 恢复、树模式 IAE 转发）、
     * 导出双口径（分页开启：单参 exportCsv/toTsv = 当前页；exportTsv(File, true) = 全量 25 行，
     * 分页几何/页号/选择零扰动；exportTsv(File, false) 与单参同口径）、
     * 斑马纹 / 行 hover 高亮门面（文档 §7.14 承诺兑现：默认 true = 既有渲染口径；
     * 双关退素底/无叠加像素断言；MOUSE_MOVED/MOUSE_EXITED 经内核监听器追踪；
     * 开关 round-trip 后默认渲染逐位一致）、
     * 编辑撤销/重做（单格 undo/redo 值往返、同值提交不入栈、新编辑分叉清重做栈、
     * 粘贴事务一单元一次 undo 整批还原、setRows/clearRows/discardDirtyRows 清栈
     * （撤销单元与覆盖层同生共死）、空栈 no-op、栈上限 100）、
     * 编辑开关 setEditable（默认可编辑；关后双击/F2/粘贴禁、编辑中关闭取消不提交、
     * 选中不受影响、复开后编辑路径复跑）、
     * 行拖拽排序（setDragSortable/isDragSortable 闭环、null 监听 IAE、合成手势重排 +
     * RowDragListener 回调（raw 口径）+ 被拖行保持选中、阈值防误触、原位 no-op、ESC 取消还原、
     * 排序激活时忽略、筛选模式手势不可用、展开详情行跳过与展开标记随行、移除监听）、
     * 行删除 removeRows/removeRow（A4 手术式删行：树级联子孙、编辑覆盖层/脏行/撤销栈/
     * 格行底色墨色/展开标记/span/行状态随行平移与摘除、被删键撤销单元整组丢弃、
     * 合计重算（dataVersion 失效）、分页重切、选择清空、越界原子、空集 no-op/null IAE）。
     */
    @Override
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try { runSelfCheck(); } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // ===== N2-2 行闪示（W2-5）：差异行发起 / 到期自清 / 行数变化不闪 / 开关即时清 =====
        AstTable ft = new AstTable(new AstTableColumn[]{new AstTableColumn("A", 100)});
        ft.setRowFlashOnUpdate(true);
        assert ft.isRowFlashOnUpdate() : "开关默认可读写";
        ft.setRows(java.util.Arrays.<Object[]>asList(new Object[]{"1"}, new Object[]{"2"}));
        ft.setRows(java.util.Arrays.<Object[]>asList(new Object[]{"1"}, new Object[]{"9"}));   // 行 1 变化
        assert ft.core.flashingRows.contains(1) && ft.core.flashingRows.size() == 1
                : "同长度差异行应恰一行入闪示集, size=" + ft.core.flashingRows.size();
        AwaitUtil.edtAwait(() -> ft.core.flashingRows.isEmpty(),
                theme().getRowFlashMs() + 1500, "闪示到期自清（一次性 Animator 自释放）");
        ft.setRows(java.util.Arrays.<Object[]>asList(new Object[]{"1"}));   // 行数变化（2→1）
        assert ft.core.flashingRows.isEmpty() : "行数变化不发起闪示（V1 边界）";
        ft.setRowFlashOnUpdate(false);
        assert !ft.isRowFlashOnUpdate();
        // 关闭后同长度差异行不再发起（且关闭即时清既有闪示集）
        ft.setRows(java.util.Arrays.<Object[]>asList(new Object[]{"1"}, new Object[]{"9"}));
        assert ft.core.flashingRows.isEmpty() : "关闭后差异行不得再入闪示集";
        ft.dispose();

        // B7：构造中断实例（构造器 IAE 残留监听）不得在主题切换时冒监听器噪声
        try {
            java.io.PrintStream savedErr = System.err;
            java.io.ByteArrayOutputStream errBuf = new java.io.ByteArrayOutputStream();
            System.setErr(new java.io.PrintStream(errBuf, true, "UTF-8"));
            try {
                ThemeManager.setCurrent("element-dark");
                ThemeManager.setCurrent("element-light");
            } finally {
                System.setErr(savedErr);
            }
            String b7Noise = new String(errBuf.toByteArray(), "UTF-8");
            assert !b7Noise.contains("theme listener")
                    : "B7：主题切换冒监听器噪声: " + b7Noise;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }

        // ===================== 功能 API 三族（2026-11-05 批一）=====================
        final Throwable[] b1Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstTable t1 = new AstTable(new AstTableColumn[]{
                        new AstTableColumn("A", 90), new AstTableColumn("B", 90)});
                JFrame f1 = new JFrame("t1"); f1.setSize(400, 300);
                f1.add(t1); f1.setVisible(true);
                try {
                    t1.setRows(java.util.Arrays.asList(
                            new Object[]{"x", 1}, new Object[]{"y", 2},
                            new Object[]{"x", 3}, new Object[]{"z", 4}));
                    // ① 查询族：全命中/首命中/未命中 + 覆盖层实效值 + 越界 IAE
                    assert t1.findRow(0, "x") == 0 : "findRow 首命中 raw0, got " + t1.findRow(0, "x");
                    int[] all = t1.findRows(0, "x");
                    assert all.length == 2 && all[0] == 0 && all[1] == 2
                            : "findRows 应 [0,2], got " + java.util.Arrays.toString(all);
                    assert t1.findRow(0, "nope") == -1 : "未命中应 -1";
                    assert t1.findRows(0, "nope").length == 0 : "未命中应空数组";
                    assert t1.findRow(1, 2) == 1 : "B 列按值查行";
                    t1.core.table.setValueAt("w", 0, 0);   // 编辑覆盖层：实效值变化 → 查询跟随
                    assert t1.findRow(0, "w") == 0 : "编辑后 findRow 应跟随实效值";
                    assert t1.findRow(0, "x") == 2 : "编辑后旧值行应只剩 raw2";
                    boolean colThrew = false;
                    try { t1.findRow(9, "x"); } catch (IllegalArgumentException e) { colThrew = true; }
                    assert colThrew : "findRow 列越界应 IAE";
                    // ② 着色族：格色/行色读写回 + 清除 + renderer 生效 + 优先级（格 > 行 > status）
                    Color cellC = new Color(0xDD, 0xEE, 0xFF);
                    Color rowC = new Color(0xFD, 0xE7, 0xD9);
                    t1.setCellBackground(1, 0, cellC);
                    assert cellC.equals(t1.getCellBackground(1, 0)) : "格色读回";
                    t1.setRowBackground(2, rowC);
                    assert rowC.equals(t1.getRowBackground(2)) : "行色读回";
                    javax.swing.table.TableCellRenderer rr = t1.core.table.getCellRenderer(1, 0);
                    java.awt.Component rc = rr.getTableCellRendererComponent(t1.core.table, "y", false, false, 1, 0);
                    assert rc.isOpaque() && cellC.equals(rc.getBackground())
                            : "格色应经 renderer 生效, got opaque=" + rc.isOpaque() + " bg=" + rc.getBackground();
                    java.awt.Component rc2 = rr.getTableCellRendererComponent(t1.core.table, "x", false, false, 2, 0);
                    assert !rc2.isOpaque() : "行色行上的格（无格色）不应 renderer 不透明";
                    // 行色在行底决策链：优先级 行色 > status（status 视觉被压）
                    t1.setRowStatus(3, AstTableModel.Status.WARNING);
                    t1.setRowBackground(3, rowC);
                    assert rowC.equals(t1.core.rowBackgroundColor(3)) : "行色与 status 并存读回";
                    t1.clearCellBackground(1, 0);
                    assert t1.getCellBackground(1, 0) == null : "清格色";
                    t1.clearRowBackground(2);
                    assert t1.getRowBackground(2) == null : "清行色";
                    t1.setCellBackground(0, 1, cellC);
                    t1.clearAllCellBackgrounds();
                    assert t1.getCellBackground(0, 1) == null : "清全部格色";
                    // ③ 值事件族：cellEdit 全量 + 列值过滤（他列不触发）+ remove + null IAE
                    final java.util.List<String> edits = new java.util.ArrayList<String>();
                    final java.util.List<String> colEdits = new java.util.ArrayList<String>();
                    t1.addCellEditListener(new AstTableCore.CellEditListener() {
                        public void cellEdited(int rawRow, int leafCol, Object o, Object n) {
                            edits.add(rawRow + ":" + leafCol + ":" + o + ">" + n);
                        }
                    });
                    t1.addColumnValueListener(1, new java.util.function.BiConsumer<Object, Object>() {
                        public void accept(Object o, Object n) { colEdits.add(o + ">" + n); }
                    });
                    t1.core.table.setValueAt(99, 0, 1);   // B 列编辑 → 两监听都触发
                    assert edits.size() == 1 && edits.get(0).equals("0:1:1>99")
                            : "cellEdit 应 [0:1:1>99], got " + edits;
                    assert colEdits.size() == 1 && colEdits.get(0).equals("1>99")
                            : "B 列监听应 [1>99], got " + colEdits;
                    t1.core.table.setValueAt("q", 1, 0);   // A 列编辑 → 仅全量监听
                    assert edits.size() == 2 : "A 列编辑全量监听应触发";
                    assert colEdits.size() == 1 : "A 列编辑 B 列监听不应触发";
                    boolean lThrew = false;
                    try { t1.addCellEditListener(null); } catch (IllegalArgumentException e) { lThrew = true; }
                    assert lThrew : "null 监听应 IAE";
                    lThrew = false;
                    try { t1.addColumnValueListener(9, null); } catch (IllegalArgumentException e) { lThrew = true; }
                    assert lThrew : "列越界/null 应 IAE";
                    // 批二：scrollToRow——分页自动翻页 + 定位；越界 IAE；被过滤行 no-op
                    AstTable t2 = new AstTable(new AstTableColumn[]{new AstTableColumn("V", 80)});
                    JFrame f2 = new JFrame("scroll"); f2.setSize(300, 200);
                    f2.add(t2); f2.setVisible(true);
                    try {
                        java.util.List<Object[]> big = new java.util.ArrayList<Object[]>();
                        for (int i = 1; i <= 25; i++) big.add(new Object[]{"r" + i});
                        t2.setRows(big);
                        t2.setPageSize(10);
                        t2.scrollToRow(14);   // 第 15 行 → 第 2 页（视图序 14 → 14/10+1=2）
                        assert t2.getPage() == 2 : "scrollToRow 应翻到第 2 页, got " + t2.getPage();
                        boolean found = false;
                        for (int br = 0, n = t2.core.bridge.getRowCount(); br < n; br++) {
                            if (!t2.core.bridge.isExpandedRow(br)
                                    && t2.core.bridge.rawRowOf(br) == 14) { found = true; break; }
                        }
                        assert found : "翻页后目标行应在当前页桥行中";
                        boolean srT = false;
                        try { t2.scrollToRow(99); } catch (IndexOutOfBoundsException e) { srT = true; }
                        assert srT : "rawRow 越界应 IOOBE";
                        t2.setFilter(0, "zzz-no-match");   // 全行被滤
                        t2.scrollToRow(0);                 // 被过滤 no-op 不炸（页保持）
                        t2.clearFilter();
                    } finally { f2.dispose(); }
                } finally { f1.dispose(); }
            } catch (Throwable t) { b1Err[0] = t; }
        }}); } catch (Throwable t) { b1Err[0] = t; }
        if (b1Err[0] != null) throw new RuntimeException(b1Err[0]);

                // 批三：墨色族 + setColumnWidth
        final Throwable[] b3Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstTable t3 = new AstTable(new AstTableColumn[]{
                        new AstTableColumn("C1", 90), new AstTableColumn("C2", 90)});
                JFrame f3 = new JFrame("b3"); f3.setSize(400, 260);
                f3.add(t3); f3.setVisible(true);
                try {
                    t3.setRows(java.util.Arrays.asList(new Object[]{"a", 1}, new Object[]{"b", 2}));
                    Color fg1 = new Color(0x0A, 0x5A, 0x0A);
                    Color fg2 = new Color(0x8A, 0x08, 0x08);
                    t3.setCellForeground(0, 1, fg1);
                    assert fg1.equals(t3.getCellForeground(0, 1)) : "格墨读回";
                    t3.setRowForeground(1, fg2);
                    assert fg2.equals(t3.getRowForeground(1)) : "行墨读回";
                    javax.swing.table.TableCellRenderer r3 = t3.core.table.getCellRenderer(0, 1);
                    java.awt.Component c3 = r3.getTableCellRendererComponent(t3.core.table, "1", false, false, 0, 1);
                    assert fg1.equals(c3.getForeground()) : "格墨 renderer 生效, got " + c3.getForeground();
                    java.awt.Component c4 = r3.getTableCellRendererComponent(t3.core.table, "2", false, false, 1, 1);
                    assert fg2.equals(c4.getForeground()) : "行墨 renderer 生效（格墨未设格）, got " + c4.getForeground();
                    t3.setCellForeground(0, 1, null);
                    assert t3.getCellForeground(0, 1) == null : "清格墨";
                    // 列宽：宽 + 越界 IAE + 钳制
                    int w0 = t3.core.table.getColumnModel().getColumn(0).getWidth();
                    t3.setColumnWidth("C1", w0 + 60);
                    assert t3.core.table.getColumnModel().getColumn(0).getPreferredWidth() == w0 + 60
                            : "列宽生效（preferred 口径）";
                    boolean cwT = false;
                    try { t3.setColumnWidth("nope", 100); } catch (IllegalArgumentException e) { cwT = true; }
                    assert cwT : "未知列 IAE";
                    t3.setColumnWidth("C1", 5);
                    assert t3.core.table.getColumnModel().getColumn(0).getPreferredWidth() == 40
                            : "低于 COL_MIN_W 钳到 40";
                } finally { f3.dispose(); }
            } catch (Throwable t) { b3Err[0] = t; }
        }}); } catch (Throwable t) { b3Err[0] = t; }
        if (b3Err[0] != null) throw new RuntimeException(b3Err[0]);

        // ==================== W14-T3：展开门面三委托 + insertRow 定位插行 ====================

        // --- ① 三委托（树形语义——treeExpanded 系统，与 C7 详情行展开两套状态各归各）：
        //     门面调用即刷新内核视图（视图行数变化；直改模型不刷——门面补口），越界先校验
        AstTable tw = new AstTable(new AstTableModel(java.util.Arrays.asList(
            new AstTableColumn("名", 80), new AstTableColumn("值", 80))));
        AstTableModel tmw = tw.getModel();
        int twPar = tmw.addRow(-1, new Object[]{"父", 0});
        tmw.addRow(twPar, new Object[]{"子", 1});
        tmw.addRow(-1, new Object[]{"根2", 2});
        tw.core.refresh();
        assert tw.getRowCount() == 2 : "① 前置：折叠两根行, got " + tw.getRowCount();
        tw.setRowExpanded(twPar, true);
        assert tw.getRowCount() == 3 : "① setRowExpanded(true) 子行入视图, got " + tw.getRowCount();
        assert tmw.isTreeExpanded(twPar) : "① treeExpanded 登记";
        tw.setRowExpanded(twPar, false);
        assert tw.getRowCount() == 2 : "① setRowExpanded(false) 收起";
        tw.expandAll();
        assert tw.getRowCount() == 3 : "① expandAll 全展开";
        tw.collapseAll();
        assert tw.getRowCount() == 2 : "① collapseAll 收起";
        boolean twIae = false;
        try { tw.setRowExpanded(99, true); } catch (IllegalArgumentException e) { twIae = true; }
        assert twIae : "① setRowExpanded 越界 IAE（先校验——不动编辑会话口径）";
        // 平表 no-op：无树登记时 expandAll/collapseAll 零扰动（不结构变更不收口先例）
        AstTable twFlat = new AstTable(new AstTableColumn[]{ new AstTableColumn("x", 80) });
        twFlat.addRow("r0"); twFlat.addRow("r1");
        twFlat.expandAll(); twFlat.collapseAll();
        assert twFlat.getRowCount() == 2 : "① 平表 expandAll/collapseAll no-op";

        // --- ② insertRow 定位插行（raw 口径；raw 键控状态随行平移——W1 铁律「格/行底色与状态随行移动」）---
        AstTable ti = new AstTable(new AstTableColumn[]{
            new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
        ti.addRow("a0", 0); ti.addRow("a1", 1); ti.addRow("a2", 2); ti.addRow("a3", 3);
        // raw 键控状态预置（旧键空间）：C7 详情展开 raw3 / 行状态 raw2 / span raw3 / 格底+行底 raw1 /
        // 编辑覆盖层+脏+撤销 raw0 与 raw1（raw1 将平移到 raw2）
        ti.getModel().toggleExpanded(3);
        ti.setRowStatus(2, AstTableModel.Status.WARNING);
        ti.setSpan(3, 0, 2, 1);
        ti.setCellBackground(1, 0, new Color(0xFF, 0x00, 0x00));
        ti.setRowBackground(1, new Color(0x00, 0x00, 0xFF));
        ti.setValueAt(0, 1, Integer.valueOf(9));
        ti.setValueAt(1, 1, Integer.valueOf(8));
        assert ti.core.undoUnitCount() == 2 : "② 前置：两个撤销单元";
        ti.insertRow(1, "new", 99);
        assert ti.getModel().rawRowCount() == 5 : "② 插行后 5 raw 行";
        assert "new".equals(ti.getModel().getValueAtRaw(1, 0)) : "② 新行落 raw1";
        assert "a0".equals(ti.getValueAt(0, 0)) && "a1".equals(ti.getValueAt(2, 0))
            && "a3".equals(ti.getValueAt(4, 0)) : "② 原行顺移（视图序 a0,new,a1,a2,a3）";
        // 模型侧 raw 键控状态随行平移（参考 model moveRow/removeRowsInternal 同款语义）
        assert ti.getModel().isExpanded(4) && !ti.getModel().isExpanded(3)
            : "② C7 展开随行平移（旧 raw3 → 新 raw4）";
        assert ti.getModel().getRowStatus(3) == AstTableModel.Status.WARNING
            && ti.getModel().getRowStatus(2) == AstTableModel.Status.DEFAULT
            : "② 行状态随行平移（旧 raw2 → 新 raw3）";
        assert ti.getModel().getSpan(4, 0)[0] == 2 : "② span 随行平移（旧 raw3 → 新 raw4）";
        // 内核侧 raw 键控层随行平移（编辑覆盖层/脏行/撤销栈/格行底色墨色）
        assert ti.core.isRawRowDirty(0) && !ti.core.isRawRowDirty(1)
            : "② raw0 编辑原位（键 < 插入位不动）";
        assert ti.core.isRawRowDirty(2)
            : "② 脏标记随行平移（旧 raw1 → 新 raw2）";
        assert new Color(0xFF, 0x00, 0x00).equals(ti.getCellBackground(2, 0))
            && ti.getCellBackground(1, 0) == null
            : "② 格底色随行平移（旧 raw1 → 新 raw2）";
        assert new Color(0x00, 0x00, 0xFF).equals(ti.getRowBackground(2))
            && ti.getRowBackground(1) == null
            : "② 行底色随行平移";
        // 撤销栈随行平移：undo 还原已平移的 raw2 编辑（旧 raw1 → 实效值回 1；若键未平移
        // 则 undo 会错写 raw1——新行值被破坏，可借此变红）
        ti.undo();
        assert Integer.valueOf(1).equals(ti.getValueAt(2, 1))
            && Integer.valueOf(99).equals(ti.getValueAt(1, 1))
            : "② 撤销栈随行平移（undo 命中平移后的 raw2、新行不被误写）";

        // --- ③ 编辑中 insertRow → 收口（W1-4 铁律：stop 提交按正确 raw 落格，随后随行平移）---
        AstTable tc = new AstTable(new AstTableColumn[]{
            new AstTableColumn("名", 150), new AstTableColumn("值", 150)});
        tc.addRow("x0", 0); tc.addRow("x1", 1); tc.addRow("x2", 2);
        JTable jtc3 = tc.core.getTable();
        jtc3.setSize(300, 3 * tc.getRowHeight()); jtc3.doLayout();
        press(jtc3, 200, tc.getRowHeight() + tc.getRowHeight() / 2, 2, 0);
        assert jtc3.isEditing() : "③ 前置：编辑会话进行中";
        javax.swing.JTextField etf3 = (javax.swing.JTextField) jtc3.getEditorComponent();
        etf3.setText("77");
        tc.insertRow(0, "new0", 50);
        assert !jtc3.isEditing() : "③ 编辑中 insertRow → 收口（编辑器关闭）";
        assert Integer.valueOf(77).equals(tc.getValueAt(2, 1))
            : "③ 收口提交按正确 raw 落格并随行平移（旧 raw1 → 新 raw2，实效值）";
        assert tc.core.undoUnitCount() == 1 : "③ 提交入撤销栈恰 1 单元";

        // --- ④ 先校验（非法参数不动编辑会话/撤销栈——removeRows 原子性同款）+ 越界 ---
        boolean tiThrew = false;
        try { tc.insertRow(1, (Object[]) null); } catch (IllegalArgumentException e) { tiThrew = true; }
        assert tiThrew : "④ insertRow null values IAE";
        tiThrew = false;
        try { tc.insertRow(1, "only-one"); } catch (IllegalArgumentException e) { tiThrew = true; }
        assert tiThrew : "④ insertRow 长度不匹配 IAE";
        tiThrew = false;
        try { tc.insertRow(-1, "a", 1); } catch (IndexOutOfBoundsException e) { tiThrew = true; }
        assert tiThrew : "④ insertRow 负位 IOOBE";
        tiThrew = false;
        try { tc.insertRow(99, "a", 1); } catch (IndexOutOfBoundsException e) { tiThrew = true; }
        assert tiThrew : "④ insertRow 越界 IOOBE（上界 = rawRowCount 可追加）";
        assert tc.getModel().rawRowCount() == 4 : "④ 校验失败整体不动（原子性）";
        assert tc.core.undoUnitCount() == 1 : "④ 非法参数不入撤销栈";

        // --- ⑤ 排序/筛选下落位同 addRow（新行落排序位/过滤位）---
        AstTable ts = new AstTable(new AstTableColumn[]{
            new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
        ts.addRow("甲", 30); ts.addRow("乙", 10); ts.addRow("丙", 20);
        ts.setSort(1, AstTableModel.SortDir.ASC);
        assert Integer.valueOf(10).equals(ts.getValueAt(0, 1)) : "⑤ 前置：排序生效";
        ts.insertRow(1, "丁", 15);
        assert Integer.valueOf(10).equals(ts.getValueAt(0, 1))
            && Integer.valueOf(15).equals(ts.getValueAt(1, 1))
            && Integer.valueOf(20).equals(ts.getValueAt(2, 1))
            && Integer.valueOf(30).equals(ts.getValueAt(3, 1))
            : "⑤ 排序下 insertRow 落排序位（同 addRow——非 raw 插入位）";
        ts.setSort(1, AstTableModel.SortDir.NONE);
        ts.setFilter(0, "丙");
        assert ts.getRowCount() == 1 : "⑤ 前置：过滤 1 行";
        ts.insertRow(0, "丙二", 21);
        assert ts.getRowCount() == 2 && "丙二".equals(ts.getValueAt(0, 0))
            : "⑤ 过滤下命中行入过滤视图（同 addRow）";
        ts.insertRow(0, "甲隐", 5);
        assert ts.getRowCount() == 2 : "⑤ 过滤下不命中行不入过滤视图（过滤位同 addRow）";
        assert ts.getModel().rawRowCount() == 6 : "⑤ 不命中行仍在模型（仅视图隐藏）";

System.out.println("AstTable self-check OK");
    }

    /** selfCheck 主体（EDT 上执行）。 */
    private void runSelfCheck() throws java.io.IOException {

        // S-9 字号映射：表格单元格为正文行文字 → small 档 14（与内核 tierFont 同一公式）
        AstTable f9 = new AstTable(new Column[]{ new Column("甲", 80) });
        f9.core.doLayout();
        assert f9.core.cellFont() != null && f9.core.cellFont().getSize2D() == 14f
                : "表格单元格字体应为 small 档 14, got " + (f9.core.cellFont() == null ? "null" : f9.core.cellFont().getSize2D());
        // M3-14 批四十：语义名 = 行×列摘要（i18n 批 52 键）
        assert f9.getAccessibleContext().getAccessibleName() != null
                && f9.getAccessibleContext().getAccessibleName().contains("×")
                : "表格语义名行×列摘要";

        // Constructor null guards（1.x 断言原样保留）
        boolean threw = false;
        try { new AstTable((Column[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null cols"; threw = false;
        try { new AstTable(new Column[0]); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "empty cols"; threw = false;
        try { new AstTable(new Column[]{ null }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null column entry"; threw = false;
        try { new Column(null, 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "Column null title"; threw = false;
        try { new Column("x", 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "Column width < 24"; threw = false;
        try { new Column("x", 100, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "Column null align"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).setRowClickListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null row click listener"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).addRow((Object[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addRow null values"; threw = false;
        threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).addRow("a", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addRow null value"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).addRow("a", "b"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addRow wrong arity"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).setRows(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRows null"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).setSelectedRow(99); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setSelectedRow out of range"; threw = false;
        try { new AstTable(new Column[]{ new Column("x", 100) }).getValueAt(0, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "getValueAt row OOB"; threw = false;

        // Build a table（数据 API：与 1.x 同断言）
        Column[] cols = {
            new Column("姓名", 120, Align.LEFT),
            new Column("年龄", 80, Align.CENTER),
            new Column("地址", 200, Align.LEFT),
        };
        AstTable table = new AstTable(cols);
        assert table.getColumnCount() == 3 : "3 columns";
        assert table.getRowCount() == 0 : "0 rows initially";
        assert table.getTotalWidth() == 400 : "total width 400";
        table.addRow("张三", 28, "北京市朝阳区");
        table.addRow("李四", 34, "上海市浦东新区");
        table.addRow("王五", 22, "广州市天河区");
        assert table.getRowCount() == 3 : "3 rows";
        assert table.getModel().rawRowCount() == 3 : "模型原始行数与 setRows 一致"; // demo 迁移（C7）
        assert "张三".equals(table.getValueAt(0, 0)) : "row0 col0 = 张三";
        assert Integer.valueOf(34).equals(table.getValueAt(1, 1)) : "row1 col1 = 34";
        assert "广州市天河区".equals(table.getValueAt(2, 2)) : "row2 col2";
        assert table.getSelectedRow() == -1 : "no selection initially";

        table.setSelectedRow(1);
        assert table.getSelectedRow() == 1 : "selected row 1";
        table.setSelectedRow(-1);
        assert table.getSelectedRow() == -1 : "cleared selection";

        table.clearRows();
        assert table.getRowCount() == 0 : "0 rows after clear";

        List<Object[]> data = new ArrayList<Object[]>();
        data.add(new Object[]{"a", 1, "x"});
        data.add(new Object[]{"b", 2, "y"});
        table.setRows(data);
        assert table.getRowCount() == 2 : "2 rows after setRows";
        assert "b".equals(table.getValueAt(1, 0)) : "row1 col0 = b";
        threw = false;
        java.util.List<Object[]> badData1 = new java.util.ArrayList<Object[]>();
        badData1.add(new Object[]{"only one"});
        try { table.setRows(badData1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRows wrong arity";
        threw = false;
        java.util.List<Object[]> badData2 = new java.util.ArrayList<Object[]>();
        badData2.add(null);
        try { table.setRows(badData2); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRows null row";

        // 行点击（合成鼠标按下 → 公开事件路径；门面回调收到数据视图行号）
        {
            final int[] clicked = {-99};
            Column[] c2 = {
                new Column("姓名", 120),
                new Column("年龄", 80, Align.CENTER),
                new Column("地址", 200),
            };
            AstTable t2 = new AstTable(c2);
            t2.addRow("张三", 28, "北京市朝阳区");
            t2.addRow("李四", 34, "上海市浦东新区");
            t2.addRow("王五", 22, "广州市天河区");
            t2.addRow("赵六", 45, "深圳市南山区");
            t2.setRowClickListener(row -> clicked[0] = row);
            JTable jt = t2.core.getTable();
            jt.setSize(500, 4 * t2.getRowHeight());
            jt.doLayout();
            int rh = t2.getRowHeight();
            int clickY = 2 * rh + rh / 2; // 第 2 个数据行（0张 1李 2王）行 2 中心
            press(jt, 10, clickY, 1, 0);
            assert clicked[0] == 2 : "clicked row 2; actual=" + clicked[0];
            assert t2.getSelectedRow() == 2 : "selected row 2";
            // 点击首行上方（表头区域）→ 不改变选择
            press(jt, 10, -5, 1, 0);
            assert t2.getSelectedRow() == 2 : "header-area click does not change selection";
            // 点击末行之后 → 不改变选择
            press(jt, 10, 5 * rh, 1, 0);
            assert t2.getSelectedRow() == 2 : "below-rows click does not change selection";
            // ---- II5 行双击 + 行级右键 provider ----
            final int[] dblFired = {-99};
            final int[] provFired = {0};
            t2.setRowDoubleClickListener(ri -> dblFired[0] = ri);
            t2.setRowContextMenuProvider(ri -> { provFired[0]++; return null; });   // 返回 null 不弹真实菜单
            // 单击不触发双击（但触发既有单击回调——语义分流验证）
            clicked[0] = -99;
            press(jt, 10, clickY, 1, 0);
            assert clicked[0] == 2 : "单击仍走单回调";
            assert dblFired[0] == -99 : "单击不得触发行双击";
            // 双击（clickCount=2）→ 双回调一次、单回调不触发
            clicked[0] = -99;
            press(jt, 10, clickY, 2, 0);
            assert dblFired[0] == 2 : "双击应触发行双击（数据行号）, got " + dblFired[0];
            assert clicked[0] == -99 : "双击不得触发单回调";
            // 右键（BUTTON3）→ provider 调用
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    java.awt.event.InputEvent.BUTTON3_DOWN_MASK | java.awt.event.InputEvent.BUTTON3_MASK,
                    10, clickY, 1, true));
            assert provFired[0] == 1 : "右键应调用行级 provider, got " + provFired[0];
            t2.setRowDoubleClickListener(null);
            t2.setRowContextMenuProvider(null);
        }

        // ---- A5（R7 门面聚合）：行点击/行双击/粘贴聚合 三槽多播（样板同 AstInputNumber；
        //      触发走合成行点击/双击与 Ctrl+V 粘贴用户路径；内核聚合点行为不变=数据行号翻译口径）----
        {
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            Column[] c5 = {
                new Column("姓名", 120),
                new Column("年龄", 80, Align.CENTER),
            };
            AstTable t5 = new AstTable(c5);
            t5.addRow("张三", 28);
            t5.addRow("李四", 34);
            t5.addRow("王五", 22);
            JTable jt5 = t5.core.getTable();
            jt5.setSize(200, 3 * t5.getRowHeight());
            jt5.doLayout();
            final int a5y = 2 * t5.getRowHeight() + t5.getRowHeight() / 2;   // 第 2 数据行中心
            // —— 行点击槽 ——
            java.util.function.Consumer<Integer> a5c1 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { a5order.add("一:" + r); }
            };
            java.util.function.Consumer<Integer> a5c2 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { a5order.add("二:" + r); }
            };
            t5.addRowClickListener(a5c1);
            t5.addRowClickListener(a5c2);
            press(jt5, 10, a5y, 1, 0);
            assert a5order.equals(java.util.Arrays.asList("一:2", "二:2"))
                    : "① 行点击双监听注册序（数据行号翻译口径不变）: " + a5order;
            a5order.clear();
            t5.removeRowClickListener(a5c1);
            t5.removeRowClickListener(a5c1);
            t5.removeRowClickListener(null);
            t5.removeRowClickListener(r -> {});
            press(jt5, 10, a5y, 1, 0);
            assert a5order.equals(java.util.Arrays.asList("二:2")) : "③ 行点击 remove 幂等后仅 l2: " + a5order;
            boolean a5threw = false;
            try { t5.addRowClickListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
            assert a5threw : "④ addRowClickListener(null) 应抛 IAE";
            // R7 核心：旧 setter 后设改写 legacy 槽——不顶掉已注册多播；legacy 先/多播后；单 fire
            a5order.clear();
            t5.setRowClickListener(r -> a5order.add("旧:" + r));
            press(jt5, 10, a5y, 1, 0);
            assert a5order.equals(java.util.Arrays.asList("旧:2", "二:2"))
                    : "⑤ 行点击 legacy 先/多播后（旧 setter 后设不顶掉多播）: " + a5order;
            a5order.clear();
            t5.setRowClickListener(r -> a5order.add("旧2:" + r));   // 后设覆盖 legacy 槽（单 fire 语义保持）
            press(jt5, 10, a5y, 1, 0);
            assert a5order.equals(java.util.Arrays.asList("旧2:2", "二:2"))
                    : "⑤ 行点击旧 setter 后设覆盖 legacy 槽（每监听恰一次）: " + a5order;

            // —— 行双击槽 ——
            a5order.clear();
            java.util.function.Consumer<Integer> a5d1 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { a5order.add("D一:" + r); }
            };
            java.util.function.Consumer<Integer> a5d2 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { a5order.add("D二:" + r); }
            };
            t5.addRowDoubleClickListener(a5d1);
            t5.addRowDoubleClickListener(a5d2);
            press(jt5, 10, a5y, 2, 0);
            assert a5order.equals(java.util.Arrays.asList("D一:2", "D二:2"))
                    : "① 行双击双监听注册序: " + a5order;
            a5order.clear();
            t5.removeRowDoubleClickListener(a5d1);
            t5.removeRowDoubleClickListener(a5d1);
            t5.removeRowDoubleClickListener(null);
            press(jt5, 10, a5y, 2, 0);
            assert a5order.equals(java.util.Arrays.asList("D二:2")) : "③ 行双击 remove 幂等后仅 l2: " + a5order;
            a5threw = false;
            try { t5.addRowDoubleClickListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
            assert a5threw : "④ addRowDoubleClickListener(null) 应抛 IAE";
            // null 清除原行为（清 legacy）+ 不顶掉多播；再设 legacy → 先/多播后
            a5order.clear();
            t5.setRowDoubleClickListener(null);
            press(jt5, 10, a5y, 2, 0);
            assert a5order.equals(java.util.Arrays.asList("D二:2"))
                    : "⑤ 行双击 null 清除 legacy 后多播仍在: " + a5order;
            a5order.clear();
            t5.setRowDoubleClickListener(r -> a5order.add("D旧:" + r));
            press(jt5, 10, a5y, 2, 0);
            assert a5order.equals(java.util.Arrays.asList("D旧:2", "D二:2"))
                    : "⑤ 行双击 legacy 先/多播后: " + a5order;

            // —— 粘贴聚合槽（剪贴板可用时；与既有编辑 V2 门面用例同范式）——
            boolean a5cb = false;
            try { a5cb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (a5cb) {
                AstTableColumn a5n = new AstTableColumn("数量", 80).editor(AstTableColumn.EditorType.NUMBER);
                AstTableColumn a5s = new AstTableColumn("名称", 80);
                final AstTable t5p = new AstTable(new AstTableColumn[]{a5n, a5s});
                t5p.addRow(Integer.valueOf(1), "a");
                t5p.addRow(Integer.valueOf(2), "b");
                JTable jt5p = t5p.core.getTable();
                jt5p.setSize(160, 96);
                jt5p.doLayout();
                final java.util.List<String> p5order = new java.util.ArrayList<String>();
                PasteListener p5a = new PasteListener() {
                    /** 收听。 */
                    public void onPasted(int rc, int cc, int fr, int lr) { p5order.add("一:" + rc + "/" + cc + "/" + fr + "/" + lr); }
                };
                PasteListener p5b = new PasteListener() {
                    /** 收听。 */
                    public void onPasted(int rc, int cc, int fr, int lr) { p5order.add("二:" + rc + "/" + cc + "/" + fr + "/" + lr); }
                };
                t5p.addPasteListener(p5a);
                t5p.addPasteListener(p5b);
                setClipboardText("5\t甲\r\n6\t乙\r\n");
                javax.swing.KeyStroke p5ks = javax.swing.KeyStroke.getKeyStroke("control V");
                javax.swing.Action p5paste =
                    jt5p.getActionMap().get(jt5p.getInputMap(JComponent.WHEN_FOCUSED).get(p5ks));
                p5paste.actionPerformed(new ActionEvent(jt5p, ActionEvent.ACTION_PERFORMED, "paste"));
                assert p5order.equals(java.util.Arrays.asList("一:2/2/0/1", "二:2/2/0/1"))
                        : "① 粘贴双监听注册序（桥行号→数据行号翻译口径不变）: " + p5order;
                p5order.clear();
                t5p.removePasteListener(p5a);
                t5p.removePasteListener(p5a);
                t5p.removePasteListener(null);
                // null 清除原行为（清 legacy）+ 不顶掉已注册多播（R7 核心保证）
                t5p.setPasteListener(null);
                setClipboardText("7\t丙\r\n");
                p5paste.actionPerformed(new ActionEvent(jt5p, ActionEvent.ACTION_PERFORMED, "paste"));
                assert p5order.equals(java.util.Arrays.asList("二:1/2/0/0"))
                        : "③⑤ 粘贴 null 清除 legacy 后仅多播: " + p5order;
                a5threw = false;
                try { t5p.addPasteListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
                assert a5threw : "④ addPasteListener(null) 应抛 IAE";
                p5order.clear();
                t5p.setPasteListener(new PasteListener() {
                    /** 收听。 */
                    public void onPasted(int rc, int cc, int fr, int lr) { p5order.add("旧:" + rc + "/" + cc + "/" + fr + "/" + lr); }
                });
                setClipboardText("8\t丁\r\n");
                p5paste.actionPerformed(new ActionEvent(jt5p, ActionEvent.ACTION_PERFORMED, "paste"));
                assert p5order.equals(java.util.Arrays.asList("旧:1/2/0/0", "二:1/2/0/0"))
                        : "⑤ 粘贴 legacy 先/多播后（旧 setter 后设不顶掉多播）: " + p5order;
            } else {
                System.out.println("[SKIP] A5 paste selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }

            // —— 终审钉（方案 a 门面卸载）：双击槽 remove 清空后恢复「未注册的落穿语义」——
            // 内核 mousePressed：双击分支以「内核双击单槽非 null」为入口、命中即 return；未注册时不入分支，
            // 第二击（clickCount=2）落穿到行点击。修复前常驻桥让 add→remove 后的表永远「注册态」，
            // press2 被双击分支静默吞掉（行点击只剩 1 次）——与从未注册分叉。
            final java.util.List<String> fall = new java.util.ArrayList<String>();
            AstTable tF = new AstTable(new Column[]{ new Column("姓名", 120), new Column("年龄", 80, Align.CENTER) });
            tF.addRow("张三", 28);
            tF.addRow("李四", 34);
            JTable jtF = tF.core.getTable();
            jtF.setSize(200, 2 * tF.getRowHeight());
            jtF.doLayout();
            final int fallY = tF.getRowHeight() / 2;   // 第 0 数据行中心
            java.util.function.Consumer<Integer> fallClick = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { fall.add("c:" + r); }
            };
            java.util.function.Consumer<Integer> fallDbl = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer r) { fall.add("d:" + r); }
            };
            tF.addRowClickListener(fallClick);
            // ⓐ 基线：从未注册双击 → 双击手势（press1 + press2）行点击 2 次
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "c:0"))
                    : "终审ⓐ 基线：从未注册双击时双击手势行点击 2 次: " + fall;
            // ⓑ 注册态：第二击归双击分支（行点击 1 + 双击 1）
            fall.clear();
            tF.addRowDoubleClickListener(fallDbl);
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "d:0"))
                    : "终审ⓑ 注册态：第二击走双击分支: " + fall;
            // ⓒ add→remove 清空 → 桥卸载，恢复基线落穿（与从未注册一致；add/remove 动态平衡）
            fall.clear();
            tF.removeRowDoubleClickListener(fallDbl);
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "c:0"))
                    : "终审ⓒ remove 清空后恢复未注册落穿（press2 不得被吞）: " + fall;
            // ⓓ 再 add → 桥重装（install 幂等 + 卸载复位标志），回到注册态
            fall.clear();
            tF.addRowDoubleClickListener(fallDbl);
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "d:0"))
                    : "终审ⓓ 再 add 重装桥: " + fall;
            // ⓔ 卸载条件含 legacy 槽：legacy 在册时 remove 掉全部多播不卸桥（legacy 仍收第二击）
            fall.clear();
            tF.setRowDoubleClickListener(r -> fall.add("L:" + r));
            tF.removeRowDoubleClickListener(fallDbl);
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "L:0"))
                    : "终审ⓔ legacy 在册时 remove 不卸桥: " + fall;
            // ⓕ 旧 setter null（A5 前原体即于内核留空操作回调——第二击不落穿）→ 不卸桥，逐字保留
            fall.clear();
            tF.setRowDoubleClickListener(null);
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0"))
                    : "终审ⓕ legacy null 后桥不卸（预 A5 语义逐字保留）: " + fall;
            // ⓖ remove 为平衡点：本槽已空闲时 remove（含未注册实例）即卸桥，落穿恢复——闭环
            fall.clear();
            tF.removeRowDoubleClickListener(r -> { });
            press(jtF, 10, fallY, 1, 0);
            press(jtF, 10, fallY, 2, 0);
            assert fall.equals(java.util.Arrays.asList("c:0", "c:0"))
                    : "终审ⓖ 空闲槽 remove 即卸桥（闭环）: " + fall;
        }

        // --- P1-C④: setContextMenu 表体右键集成（真实窗口：AnimatedPopup 弹层须挂宿主分层窗格）---
        {
            Column[] c9 = {
                new Column("姓名", 120),
                new Column("年龄", 80, Align.CENTER),
                new Column("地址", 200),
            };
            final AstTable t9 = new AstTable(c9);
            t9.addRow("张三", 28, "北京市朝阳区");
            t9.addRow("李四", 34, "上海市浦东新区");
            t9.addRow("王五", 22, "广州市天河区");
            final JTable jt9 = t9.core.getTable();
            final int rh9 = t9.getRowHeight();
            final int[] fired9 = {0};
            final AstContextMenu menuA = new AstContextMenu();
            menuA.addItem("暂停批次", new Runnable() { public void run() { fired9[0]++; } })
                 .addItemDanger("报废批次", new Runnable() { public void run() { fired9[0] += 10; } });
            final AstContextMenu menuB = new AstContextMenu();
            menuB.addItem("乙菜单", new Runnable() { public void run() { fired9[0] += 100; } });
            // try/finally 拆窗：断言失败不得残留可见窗（AWT 线程会挂住 JVM，AstPopover 同例）
            final JFrame jf9 = new JFrame("P1-C④ 右键集成");
            try {
                jf9.getContentPane().setLayout(new java.awt.BorderLayout());
                jf9.getContentPane().add(new javax.swing.JScrollPane(t9));
                jf9.setSize(560, 300);
                jf9.setVisible(true);
                t9.setContextMenu(menuA);
                // ① BUTTON3 在数据行上 → 命中行同步选中 + 菜单显示（popup trigger 口径：
                //    BUTTON3 + isPopupTrigger，Windows 真实触发在 release；press/release 各派发一次
                //    show 幂等先收旧，终态一致）
                long now9 = System.currentTimeMillis();
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_PRESSED, now9,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 + rh9 / 2, 1, true));
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_RELEASED, now9 + 10,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 + rh9 / 2, 1, true));
                assert t9.getSelectedRow() == 1 : "P1-C④ 右键命中行同步选中（行 1）, got " + t9.getSelectedRow();
                assert menuA.isShowing() : "P1-C④ 右键后菜单应显示";
                // ② BUTTON3 在展开详情行上 → 不改选中（详情行不可选）；菜单照常在光标处弹出
                menuA.close();
                t9.setSelectedRow(-1);
                t9.setRowExpandText(new Function<Integer, String>() {
                    /**
                     * 自检 P1-C④ 探针：展开详情文案（详情行不可选中断言）。
                     *
                     * @param r 数据行 raw 下标
                     * @return 详情文案
                     */
                    public String apply(Integer r) { return "详情#" + r; }
                });
                t9.getModel().toggleExpanded(0);
                t9.core.refresh();
                assert t9.getRowCount() == 4 : "P1-C④ 前置：展开行 0 后 4 视图行, got " + t9.getRowCount();
                t9.setSelectedRow(1);   // 预置选中数据行 1（展开后为视图行 2）
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_PRESSED, now9,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 + rh9 / 2, 1, true));
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_RELEASED, now9 + 10,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 + rh9 / 2, 1, true));
                assert t9.getSelectedRow() == 1 : "P1-C④ 右键详情行不改选中, got " + t9.getSelectedRow();
                assert menuA.isShowing() : "P1-C④ 详情行右键菜单照常（契约只约束选中）";
                menuA.close();
                assert fired9[0] == 0 : "P1-C④ 挂载阶段不误触发 action";
                // ③ 再次挂载替换旧菜单：右键只弹新菜单
                t9.setContextMenu(menuB);
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_PRESSED, now9,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 / 2, 1, true));
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_RELEASED, now9 + 10,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 / 2, 1, true));
                assert menuB.isShowing() && !menuA.isShowing() : "P1-C④ 再次挂载应替换旧菜单";
                assert t9.getSelectedRow() == 0 : "P1-C④ 替换后右键选中同步照常, got " + t9.getSelectedRow();
                // ④ null 撤销挂载：右键无菜单（触发监听已精确摘除）
                menuB.close();
                t9.setContextMenu(null);
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_PRESSED, now9,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 / 2, 1, true));
                jt9.dispatchEvent(new MouseEvent(jt9, MouseEvent.MOUSE_RELEASED, now9 + 10,
                        InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK, 10, rh9 / 2, 1, true));
                assert !menuB.isShowing() : "P1-C④ null 撤销后右键无菜单";

            } finally {
                if (menuA.isShowing()) menuA.close();
                if (menuB.isShowing()) menuB.close();
                jf9.dispose();
            }
        }

        // 尺寸档位（R1）
        AstTable tb3 = new AstTable(new Column[]{ new Column("姓名", 120), new Column("年龄", 80) });
        tb3.setSize(AstTable.SIZE_LARGE);
        int hHL = tb3.getHeaderHeight(), rHL = tb3.getRowHeight();
        tb3.setSize(AstTable.SIZE_DEFAULT);
        int hHD = tb3.getHeaderHeight(), rHD = tb3.getRowHeight();
        tb3.setSize(AstTable.SIZE_SMALL);
        int hHS = tb3.getHeaderHeight(), rHS = tb3.getRowHeight();
        assert hHL > hHD && hHD > hHS : "AstTable 档位表头高度应单调递减, got " + hHL + "," + hHD + "," + hHS;
        assert rHL > rHD && rHD > rHS : "AstTable 档位行高应单调递减, got " + rHL + "," + rHD + "," + rHS;
        threw = false;
        try { tb3.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstTable 非法档位应抛异常";

        // --- C1: 列模型 + 模型构造器 + 值委托 ---
        AstTableColumn c0 = new AstTableColumn("姓名", 120, Align.LEFT);
        AstTableColumn c1 = new AstTableColumn("年龄", 80, Align.CENTER);
        AstTableColumn c2 = new AstTableColumn("地址", 200, Align.LEFT);
        AstTable t1 = new AstTable(new AstTableColumn[]{c0, c1, c2});
        assert t1.getColumnCount() == 3 : "C1 列数=3";
        t1.addRow("张三", 28, "北京市");
        t1.addRow("李四", 34, "上海市");
        assert t1.getRowCount() == 2 : "C1 行数=2";
        assert "张三".equals(t1.getValueAt(0, 0)) : "C1 getValueAt 兼容";
        assert Integer.valueOf(34).equals(t1.getValueAt(1, 1)) : "C1 数值列";
        assert t1.getModel() == t1.core.src : "C1 getModel 返回 src 模型本体";

        // --- C3: 多级表头（叶子顺序为模型口径；getDepth 为列口径）---
        AstTableColumn c3name = new AstTableColumn("姓名", 100);
        AstTableColumn c3city = new AstTableColumn("城市", 120, Align.LEFT, true, AstTableColumn.Fixed.NONE, null);
        AstTableColumn c3street = new AstTableColumn("街道", 160);
        AstTableColumn c3addr = new AstTableColumn("地址", Arrays.asList(c3city, c3street));
        AstTableColumn c3age = new AstTableColumn("年龄", 80, Align.CENTER, true, AstTableColumn.Fixed.NONE, null);
        AstTable t3 = new AstTable(new AstTableColumn[]{c3name, c3addr, c3age});
        assert c3addr.getDepth() == 2 : "C3 地址组层级=2";
        assert t3.getColumnCount() == 4 : "C3 叶子列数=4";
        List<AstTableColumn> c3leaves = t3.getModel().getLeafColumns();
        assert c3leaves.size() == 4 : "C3 叶子=4";
        assert c3leaves.get(1) == c3city && c3leaves.get(2) == c3street : "C3 叶子顺序 城市→街道";

        // --- T2: 多级表头渲染（两段式：组行 + 叶子行；2.0 特性补齐）---
        // 高度口径：有组 = 2×表头行高；无组 = 单行行高（回归）
        AstTable t3plain = new AstTable(new Column[]{ new Column("姓名", 100), new Column("年龄", 80) });
        assert t3plain.getHeaderHeight() == 36 : "T2 无组表头单行 36, got " + t3plain.getHeaderHeight();
        assert t3.getHeaderHeight() == 2 * t3plain.getHeaderHeight()
            : "T2 有组表头 = 2×单行, got " + t3.getHeaderHeight();
        assert t3.getPreferredSize().equals(new Dimension(t3.getTotalWidth() + 2, 72 + 2))
            : "T2 组表 0 行自然首选含两行表头, got " + t3.getPreferredSize();
        assert t3.getMinimumSize().height == 72 + t3.getRowHeight() : "T2 组表自然最小含两行表头";
        assert t3plain.getPreferredSize().height == 36 + 2 : "T2 无组 0 行首选高不变（单行回归）";
        // 表头像素断言：组单元格跨子列范围、叶子标题位置、两行分隔线、chevron 在叶子行
        JTable jtg = t3.core.getTable();
        jtg.setSize(t3.getTotalWidth(), 96);
        jtg.doLayout();
        javax.swing.table.JTableHeader hd3 = jtg.getTableHeader();
        javax.swing.table.TableColumnModel cm3 = hd3.getColumnModel();
        int[] xs = new int[5];                          // 叶子列 x 累计（实际列宽口径）
        for (int i = 0; i < 4; i++) xs[i + 1] = xs[i] + cm3.getColumn(i).getWidth();
        assert xs[4] == t3.getTotalWidth() : "T2 列宽 = 声明宽, got " + xs[4];
        int gh = t3.core.groupRowHeight();              // 36
        int hh = t3.getHeaderHeight();                  // 72
        hd3.setSize(xs[4], hh);
        java.awt.image.BufferedImage gimg =
            new java.awt.image.BufferedImage(xs[4], hh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = gimg.createGraphics();
        hd3.paint(gg);
        Color hbg = t3.core.headerBg(), hsep = t3.core.headerSeparator();
        // 组行：顶层叶子位置留白，组单元格标题有墨且水平居中于子列范围
        assert allBg(gimg, xs[0] + 2, 2, xs[1] - 2, gh - 3, hbg) : "T2 组行叶子位置留白（姓名上方）";
        assert allBg(gimg, xs[3] + 2, 2, xs[4] - 2, gh - 3, hbg) : "T2 组行叶子位置留白（年龄上方无标题/chevron）";
        assert hasInk(gimg, xs[1] + 2, 2, xs[3] - 2, gh - 3, hbg) : "T2 组行「地址」标题有墨";
        int inkMinX = -1, inkMaxX = -1;
        for (int x = xs[1]; x <= xs[3]; x++)
            for (int y = 2; y <= gh - 3; y++)
                if (!rgbNear(gimg.getRGB(x, y), hbg)) { if (inkMinX < 0) inkMinX = x; inkMaxX = x; }
        assert inkMinX >= 0 && Math.abs((inkMinX + inkMaxX) / 2 - (xs[1] + xs[3]) / 2) <= 5
            : "T2 组标题水平居中, ink=" + inkMinX + ".." + inkMaxX;
        // 叶子行：全部叶子标题都有墨（组列所在叶子位置画子列自身标题，不重复组标题）
        assert hasInk(gimg, xs[0] + 2, gh + 2, xs[1] - 2, hh - 3, hbg) : "T2 叶子行「姓名」标题";
        assert hasInk(gimg, xs[1] + 2, gh + 2, xs[2] - 2, hh - 3, hbg) : "T2 叶子行「城市」子列标题";
        assert hasInk(gimg, xs[2] + 2, gh + 2, xs[3] - 2, hh - 3, hbg) : "T2 叶子行「街道」子列标题";
        assert hasInk(gimg, xs[3] + 2, gh + 2, xs[4] - 2, hh - 3, hbg) : "T2 叶子行「年龄」标题";
        // 组行/叶子行 1px 分隔 token + 表头底部 1px 分隔 token
        assert rgbNear(gimg.getRGB(xs[2], gh - 1), hsep) : "T2 组行/叶子行分隔 token";
        assert rgbNear(gimg.getRGB(xs[2], hh - 1), hsep) : "T2 表头底部 1px 分隔 token";
        // 排序 chevron 在叶子行（年龄可排序，中性 chevron 恒画；年龄上方组行已断言留白）
        int chX = xs[4] - 14, chY = gh + (hh - gh) / 2;
        assert hasInk(gimg, chX - 6, chY - 4, chX + 6, chY + 4, hbg) : "T2 排序 chevron 在叶子行";
        gg.dispose();

        // --- 组宽语义锁定（多级表头回归）：2 组 × 2 子列表 —— 组标题居中绘制于
        // 「该组子列宽度之和」范围（tx = x + span/2，故中心命中子列范围中点 ⟺ 组单元格
        // 绘制跨列宽度 == 子列宽度和）；组行恰有 2 个标题墨迹段（组标题不跨全部列、
        // 顶层叶子位置留白）；拖宽子列后组中心跟随新的子列宽度和（绘制读实时列宽，
        // setWidth 即 BasicTableHeaderUI 拖宽手势的最终入口）。
        AstTableColumn gwA = new AstTableColumn("甲", 100);
        AstTableColumn gwB = new AstTableColumn("乙", 140);
        AstTableColumn gwC = new AstTableColumn("丙", 120);
        AstTableColumn gwD = new AstTableColumn("丁", 160);
        AstTable tgw = new AstTable(new AstTableColumn[]{
            new AstTableColumn("组一", Arrays.asList(gwA, gwB)),
            new AstTableColumn("组二", Arrays.asList(gwC, gwD))});
        tgw.addRow("1", "2", "3", "4");
        JTable jtgw = tgw.core.getTable();
        javax.swing.table.JTableHeader hgw = jtgw.getTableHeader();
        int gwTotal = tgw.getTotalWidth();                       // 100+140+120+160 = 520
        jtgw.setSize(gwTotal, 96);
        jtgw.doLayout();
        hgw.setSize(gwTotal, tgw.getHeaderHeight());
        java.awt.image.BufferedImage gimg2 = new java.awt.image.BufferedImage(
            gwTotal, tgw.getHeaderHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ggw = gimg2.createGraphics();
        hgw.paint(ggw);
        ggw.dispose();
        Color hbg2 = tgw.core.headerBg();
        int gh2 = tgw.getHeaderHeight() / 2;
        // 组行墨迹段扫描（y ∈ [1, gh2-3]，组行/叶子行分隔线 y=gh2-1 不计入）
        java.util.List<int[]> gwSegs = new ArrayList<int[]>();
        int gwRun = -1;
        for (int x = 0; x < gimg2.getWidth(); x++) {
            boolean ink = false;
            for (int y = 1; y <= gh2 - 3 && !ink; y++) if (!rgbNear(gimg2.getRGB(x, y), hbg2)) ink = true;
            if (ink && gwRun < 0) gwRun = x;
            if ((!ink || x == gimg2.getWidth() - 1) && gwRun >= 0) { gwSegs.add(new int[]{gwRun, x}); gwRun = -1; }
        }
        assert gwSegs.size() == 2 : "T2 组行恰有 2 个组标题墨迹段（组标题不跨全部列）, got " + gwSegs.size();
        int gwC1 = (gwSegs.get(0)[0] + gwSegs.get(0)[1]) / 2;
        int gwC2 = (gwSegs.get(1)[0] + gwSegs.get(1)[1]) / 2;
        assert Math.abs(gwC1 - 120) <= 3 : "T2 组一标题居中于子列范围 [0,240)（宽=100+140）, center=" + gwC1;
        assert Math.abs(gwC2 - 380) <= 3 : "T2 组二标题居中于子列范围 [240,520)（宽=120+160）, center=" + gwC2;
        // 拖宽子列「乙」+60（140→200）：拖宽手势 = setWidth（BasicTableHeaderUI.changeColumnWidth
        // 的入口）+ preferred 重定基（doLayout 的 setWidthsFromPreferredWidths(true) 落点），
        // 否则下一次布局会把实际宽打回声明宽（JTable 布局契约）。组一中心跟随至 [0,300) 中点
        // 150，组二平移至 [300,580) 中点 440 —— 组宽绘制读实时列宽，跟随拖宽。
        javax.swing.table.TableColumn gwColB = hgw.getColumnModel().getColumn(1);
        gwColB.setWidth(200);
        gwColB.setPreferredWidth(200);
        jtgw.setSize(gwTotal + 60, 96);   // 表组件跟随新首选宽（视口按可滚动首选宽布局，不挤压列宽）
        jtgw.doLayout();
        java.awt.image.BufferedImage gimg3 = new java.awt.image.BufferedImage(
            gwTotal + 60, tgw.getHeaderHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ggw2 = gimg3.createGraphics();
        hgw.setSize(gwTotal + 60, tgw.getHeaderHeight());
        hgw.paint(ggw2);
        ggw2.dispose();
        java.util.List<int[]> gwSegs2 = new ArrayList<int[]>();
        gwRun = -1;
        for (int x = 0; x < gimg3.getWidth(); x++) {
            boolean ink = false;
            for (int y = 1; y <= gh2 - 3 && !ink; y++) if (!rgbNear(gimg3.getRGB(x, y), hbg2)) ink = true;
            if (ink && gwRun < 0) gwRun = x;
            if ((!ink || x == gimg3.getWidth() - 1) && gwRun >= 0) { gwSegs2.add(new int[]{gwRun, x}); gwRun = -1; }
        }
        assert gwSegs2.size() == 2 : "T2 拖宽后组行仍恰有 2 个组标题墨迹段, got " + gwSegs2.size();
        int gwC1b = (gwSegs2.get(0)[0] + gwSegs2.get(0)[1]) / 2;
        int gwC2b = (gwSegs2.get(1)[0] + gwSegs2.get(1)[1]) / 2;
        assert Math.abs(gwC1b - 150) <= 3 : "T2 拖宽后组一中心跟随子列宽度和 [0,300) 中点 150, center=" + gwC1b;
        assert Math.abs(gwC2b - 440) <= 3 : "T2 拖宽后组二中心跟随平移 [300,580) 中点 440, center=" + gwC2b;
        // 组行点击：无排序效果（组列不可排序，最小语义）
        press(hd3, (xs[1] + xs[3]) / 2, gh / 2, 1, 0);
        assert t3.getModel().getSortLeaf() == -1 : "T2 组行点击不排序（初始无排序）";
        t3.setSort(1, AstTableModel.SortDir.ASC);       // 城市（组子列）经 API 排序照常
        assert t3.core.sortApplyCount == 1 : "T2 组子列 setSort 正常";
        press(hd3, (xs[1] + xs[3]) / 2, gh / 2, 1, 0);
        assert t3.getModel().getSortLeaf() == 1 && t3.getModel().getSortDir() == AstTableModel.SortDir.ASC
            : "T2 组行点击不改变已有排序";
        // 叶子行点击排序照旧：城市 升 → 降 → 无（chevron 所在行即命中行）
        press(hd3, (xs[1] + xs[2]) / 2, gh + gh / 2, 1, 0);
        assert t3.getModel().getSortDir() == AstTableModel.SortDir.DESC : "T2 叶子行点击排序循环不变（降）";
        press(hd3, (xs[1] + xs[2]) / 2, gh + gh / 2, 1, 0);
        assert t3.getModel().getSortDir() == AstTableModel.SortDir.NONE : "T2 排序循环至无";
        // 组表与 T1 多选 / 展开 / 排序 / 筛选全兼容（回归）
        t3.addRow("张三", "上海市", "浦东新区", 28);
        t3.addRow("李四", "北京市", "海淀区", 34);
        t3.addRow("王五", "广州市", "天河区", 22);
        t3.setSort(1, AstTableModel.SortDir.ASC);
        assert "上海市".equals(t3.getValueAt(0, 1)) : "T2 组子列排序生效（城市 Unicode 升序：上<北<广）, got "
            + t3.getValueAt(0, 1);
        t3.setFilter(1, "京");
        assert t3.getRowCount() == 1 && "北京市".equals(t3.getValueAt(0, 1)) : "T2 组子列筛选生效";
        t3.clearFilter();
        assert t3.getRowCount() == 3 : "T2 清筛选还原 3 行";
        t3.setRowExpandText(r -> "详情#" + r);
        t3.getModel().toggleExpanded(0);
        t3.core.refresh();
        assert t3.getRowCount() == 4 : "T2 组表展开行照常";
        t3.setSelectionMode(AstTable.SELECTION_MULTIPLE);
        t3.setSelectedRows(new int[]{0, 2});
        assert Arrays.equals(t3.getSelectedRows(), new int[]{0, 2}) : "T2 组表多选批量 API 照常";
        assert t3.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(0, 2)))
            : "T2 组表多选镜像照常（T1 兼容）";
        assert t3.getHeaderHeight() == 72 : "T2 组表全程表头两行高不变";
        // 组表整表离屏绘制不抛异常（含两段式表头对比度断言）
        paintOffscreen(t3, t3.getTotalWidth() + 2, 200);

        // --- T3: 列冻结（门面装配 + 冻结带像素 + 表头排序；2.0 特性补齐）---
        AstTable tfr = new AstTable(new AstTableColumn[]{
            new AstTableColumn("F0", 100, AstTable.Align.LEFT, true, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("M1", 200),
            new AstTableColumn("M2", 200),
            new AstTableColumn("F3", 100, AstTable.Align.LEFT, true, AstTableColumn.Fixed.RIGHT, null)});
        tfr.addRow("a0", "b0", "c0", "d0");
        tfr.addRow("a1", "b1", "c1", "d1");
        tfr.addRow("a2", "b2", "c2", "d2");
        assert tfr.core.hasFrozen() && tfr.core.frozenLeftCount() == 1 && tfr.core.frozenRightCount() == 1
            : "T3 门面冻结集合 = 左前缀 1 + 右后缀 1";
        paintOffscreen(tfr, 300, 200);                  // 冻结覆盖层整表绘制冒烟（含对比度断言）
        tfr.setSize(300, 200);
        layoutDeep(tfr);                        // 递归布局：视口/滚动条就位后冻结几何才成立
        int fvw = tfr.core.getTable().getVisibleRect().width;
        assert fvw > 100 && fvw <= 300 : "T3 前置：视口就位, got " + fvw;
        int flw = tfr.core.frozenLeftWidth();
        java.awt.image.BufferedImage fa =
            new java.awt.image.BufferedImage(300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D fga = fa.createGraphics();
        tfr.paint(fga);
        fga.dispose();
        tfr.core.scrollHorizontalTo(150);
        java.awt.image.BufferedImage fb =
            new java.awt.image.BufferedImage(300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D fgb = fb.createGraphics();
        tfr.paint(fgb);
        fgb.dispose();
        assert AstTableCore.regionEquals(fa, fb, 0, 0, flw - 1, 150) : "T3 门面滚动后左冻结带逐像素不变";
        assert AstTableCore.regionEquals(fa, fb, fvw - 100, 0, 299, 150) : "T3 门面滚动后右冻结带逐像素不变";
        press(tfr.core.getTable().getTableHeader(), flw / 2 + 150, tfr.getHeaderHeight() / 2, 1, 0);
        assert tfr.core.sortApplyCount == 1 && tfr.getModel().getSortLeaf() == 0
            : "T3 门面冻结列表头点击排序";
        tfr.setSort(0, AstTableModel.SortDir.NONE);

        // --- C4: 单选 / 多选（2.0 语义：单击替换、Ctrl toggle、Shift 扩展）---
        AstTable t4 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("年龄", 80)});
        for (int i = 0; i < 5; i++) t4.addRow("u" + i, i);
        JTable jt4 = t4.core.getTable();
        jt4.setSize(300, 5 * t4.getRowHeight());
        jt4.doLayout();
        int rh4 = t4.getRowHeight();
        t4.setSelectionMode(AstTable.SELECTION_MULTIPLE);
        assert jt4.getSelectionModel().getSelectionMode() == javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            : "C4 MULTIPLE 映射 MULTIPLE_INTERVAL_SELECTION";
        // 2.0 语义变化：单击替换选中（1.x 单击即 toggle 累加）
        press(jt4, 30, 2 * rh4 + rh4 / 2, 1, 0);
        assert t4.getSelectedRow() == 2 : "C4 单击置选中行 2";
        assert t4.getModel().getSelectedViewRow() == 2 : "M1 选择变化镜像到模型侧（最小选中视图行）";
        press(jt4, 30, 3 * rh4 + rh4 / 2, 1, 0);
        assert t4.getSelectedRow() == 3 && t4.core.getSelectedRows().length == 1
            : "C4 2.0 单击替换（不再累加）";
        assert t4.getModel().getSelectedViewRow() == 3 : "M1 镜像跟随最新选择";
        // Ctrl/Cmd+单击 toggle（2.0 惯例；修饰键按平台菜单快捷键掩码，见 multiSelectMods）
        press(jt4, 30, 2 * rh4 + rh4 / 2, 1, multiSelectMods());
        assert t4.core.getSelectedRows().length == 2
            && t4.core.getSelectedRows()[0] == 2 && t4.core.getSelectedRows()[1] == 3
            : "C4 Ctrl+单击累加 {2,3}, got " + Arrays.toString(t4.core.getSelectedRows());
        // T1：模型镜像从「最小行」升级为完整选中集合（getSelectedViewRows/isSelectedView 与 UI 一致）
        assert t4.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(2, 3)))
            : "M1/T1 多选镜像完整集合 {2,3}, got " + t4.getModel().getSelectedViewRows();
        assert t4.getModel().isSelectedView(2) && t4.getModel().isSelectedView(3)
            && !t4.getModel().isSelectedView(4) : "M1/T1 isSelectedView 与 UI 一致";
        t4.setSelectionMode(AstTable.SELECTION_SINGLE);
        assert jt4.getSelectionModel().getSelectionMode() == javax.swing.ListSelectionModel.SINGLE_SELECTION
            : "C4 SINGLE 映射 SINGLE_SELECTION";
        assert t4.getSelectedRow() == -1 : "C4 切换模式清空选择";
        assert t4.getModel().getSelectedViewRow() == -1 : "M1 清空选择镜像 -1";
        press(jt4, 30, 1 * rh4 + rh4 / 2, 1, 0);
        assert t4.getSelectedRow() == 1 && t4.core.getSelectedRows().length == 1 : "C4 单选互斥";
        // 离屏绘制不抛异常（含选中行）
        paintOffscreen(t4, 300, 200);

        // --- T1: 模型侧多选恢复 + 门面批量 API（2.0 特性补齐；双向镜像 + 展开行排除）---
        AstTable tsel = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("年龄", 80)});
        for (int i = 0; i < 4; i++) tsel.addRow("m" + i, i);
        tsel.setRowExpandText(r -> "详情#" + r);
        tsel.getModel().toggleExpanded(1);          // raw1 展开：桥行 0,1,2(展开),3,4
        tsel.core.refresh();
        assert tsel.getRowCount() == 5 : "T1 前置：4 数据行 + 1 展开行, got " + tsel.getRowCount();
        JTable jtsel = tsel.core.getTable();
        jtsel.setSize(300, 5 * tsel.getRowHeight() + AstTableCore.EXPAND_H);   // 含展开行 80px
        jtsel.doLayout();
        int rhS = tsel.getRowHeight();
        tsel.setSelectionMode(AstTable.SELECTION_MULTIPLE);
        // UI 多选（Ctrl+点击合成，跨展开行）→ 模型 getSelectedViewRows/isSelectedView 一致
        // 视图行布局：vr0/vr1 各 32px，vr2 为展开行 80px，vr3/vr4 各 32px
        press(jtsel, 30, rhS / 2, 1, 0);                                        // 数据行 0（桥行 0）
        press(jtsel, 30, rhS + rhS / 2, 1, multiSelectMods());                   // +数据行 1
        press(jtsel, 30, 3 * rhS + AstTableCore.EXPAND_H + rhS / 2, 1,
            multiSelectMods());                                                  // +数据行 3（桥行 4）
        assert Arrays.equals(tsel.getSelectedRows(), new int[]{0, 1, 3})
            : "T1 门面多选读取 {0,1,3}, got " + Arrays.toString(tsel.getSelectedRows());
        assert tsel.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(0, 1, 3)))
            : "T1 UI→模型镜像完整多选集合, got " + tsel.getModel().getSelectedViewRows();
        assert tsel.getModel().isSelectedView(0) && tsel.getModel().isSelectedView(1)
            && tsel.getModel().isSelectedView(3) : "T1 isSelectedView 选中行 true";
        assert !tsel.getModel().isSelectedView(2) && !tsel.getModel().isSelectedView(4)
            : "T1 isSelectedView 未选中行 false";
        // 批量设置往返：setSelectedRows({0,2}) → getSelectedRows()
        tsel.setSelectedRows(new int[]{0, 2});
        assert Arrays.equals(tsel.getSelectedRows(), new int[]{0, 2})
            : "T1 setSelectedRows 往返, got " + Arrays.toString(tsel.getSelectedRows());
        assert tsel.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(0, 2)))
            : "T1 批量设置镜像到模型 {0,2}";
        // 模型 toggleSelectAll → 驱动内核选择 = 全部数据行（展开行排除）
        tsel.getModel().toggleSelectAll();
        assert Arrays.equals(tsel.core.getSelectedRows(), new int[]{0, 1, 3, 4})
            : "T1 toggleSelectAll 内核选中全部数据行(桥行, 展开行2排除), got "
              + Arrays.toString(tsel.core.getSelectedRows());
        assert !tsel.core.isRowSelected(2) : "T1 展开详情行不被选中";
        assert Arrays.equals(tsel.getSelectedRows(), new int[]{0, 1, 2, 3})
            : "T1 门面读数 = 全部数据视图行, got " + Arrays.toString(tsel.getSelectedRows());
        assert tsel.getModel().getSelectedViewRows().size() == 4 : "T1 模型读数 = 全部视图行";
        tsel.getModel().toggleSelectAll();          // 再 toggle → 全清（模型驱动 UI）
        assert tsel.getSelectedRows().length == 0 && tsel.getSelectedRow() == -1
            : "T1 再 toggle 全清（UI）";
        assert tsel.getModel().getSelectedViewRows().isEmpty() : "T1 再 toggle 全清（模型）";
        // clearRowSelection：双侧清空
        tsel.setSelectedRows(new int[]{1, 3});
        assert Arrays.equals(tsel.getSelectedRows(), new int[]{1, 3}) : "T1 前置 {1,3}";
        tsel.clearRowSelection();
        assert tsel.getSelectedRows().length == 0 && tsel.getSelectedRow() == -1
            && tsel.getModel().getSelectedViewRows().isEmpty() : "T1 clearRowSelection 双侧清空";
        // 越界口径与 null 守卫（与 setSelectedRow 同口径；校验先于任何选择变更）
        threw = false;
        try { tsel.setSelectedRows(new int[]{0, 99}); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "T1 setSelectedRows 越界应抛 IndexOutOfBoundsException";
        assert tsel.getSelectedRows().length == 0 : "T1 越界校验失败时无部分选择";
        threw = false;
        try { tsel.setSelectedRows(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "T1 setSelectedRows(null) 应抛 IAE";
        // 单选模式下批量设置仅保留最后一行（Swing 单选语义）
        tsel.setSelectionMode(AstTable.SELECTION_SINGLE);
        tsel.setSelectedRows(new int[]{0, 2});
        assert Arrays.equals(tsel.getSelectedRows(), new int[]{2})
            : "T1 单选批量设置保留最后一行, got " + Arrays.toString(tsel.getSelectedRows());
        // 模型侧 setSelectedViewRow 直接驱动 UI（1.x 模型口语义恢复）
        tsel.getModel().setSelectedViewRow(1);
        assert tsel.getSelectedRow() == 1 && tsel.getSelectedRows().length == 1
            : "T1 模型 setSelectedViewRow 驱动内核, got " + tsel.getSelectedRow();
        paintOffscreen(tsel, 300, 200);

        // --- 多选回归（模型口 setSelectionMode 驱动内核 Swing 选择模式）---
        // 根因：模式也是模型侧选择状态，但 T1 镜像只驱动选择集合不驱动模式——模型口
        // setSelectionMode(MULTIPLE) 后内核停留 SINGLE_SELECTION，Ctrl+点击经
        // DefaultListSelectionModel 单选规则通道化（add→set）永远只选中一行。
        // 断言走 press() 真实事件序列（BasicTableUI：setValueIsAdjusting 括弧 +
        // changeSelection toggle 分支，与真实 AWT 派发同路径）。
        AstTable tmode = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 100), new AstTableColumn("年龄", 60)});
        for (int i = 0; i < 4; i++) tmode.addRow("m" + i, i);
        JTable jtmode = tmode.core.getTable();
        jtmode.setSize(220, 4 * tmode.getRowHeight());
        jtmode.doLayout();
        int rhm = tmode.getRowHeight();
        tmode.setSelectionMode(AstTable.SELECTION_SINGLE);   // 显式单选起点（消除 JTable 默认 MULTIPLE 的巧合掩盖）
        tmode.getModel().setSelectionMode(AstTableModel.SelectionMode.MULTIPLE);   // 1.x 模型口切多选（不经门面）
        assert jtmode.getSelectionModel().getSelectionMode()
            == javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            : "模型口 MULTIPLE 驱动内核 Swing 选择模式, got "
              + jtmode.getSelectionModel().getSelectionMode();
        press(jtmode, 30, rhm / 2, 1, 0);                                          // 单击行 0
        press(jtmode, 30, rhm + rhm / 2, 1, multiSelectMods());                     // Ctrl/Cmd+行 1
        assert Arrays.equals(tmode.getSelectedRows(), new int[]{0, 1})
            : "模型口多选下 Ctrl/Cmd+点击第二行两行都选中, got " + Arrays.toString(tmode.getSelectedRows());
        assert tmode.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(0, 1)))
            : "模型口多选 Ctrl 镜像保持完整集合, got " + tmode.getModel().getSelectedViewRows();
        // 模型口切回单选：内核模式跟随且选择清空
        tmode.getModel().setSelectionMode(AstTableModel.SelectionMode.SINGLE);
        assert jtmode.getSelectionModel().getSelectionMode()
            == javax.swing.ListSelectionModel.SINGLE_SELECTION
            : "模型口 SINGLE 驱动内核 Swing 选择模式";
        assert tmode.getSelectedRows().length == 0 : "模型口切单选清空选择";
        press(jtmode, 30, rhm / 2, 1, 0);
        assert Arrays.equals(tmode.getSelectedRows(), new int[]{0}) : "模型口单选点击仅一行";
        paintOffscreen(tmode, 220, 200);

        // --- C5: 排序（升/降/无，model.sort 数据口径）---
        AstTable t5 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120),
            new AstTableColumn("年龄", 80, Align.CENTER, true, AstTableColumn.Fixed.NONE, null)});
        t5.addRow("王", 22); t5.addRow("张", 34); t5.addRow("李", 28);
        t5.getModel().sort(1, AstTableModel.SortDir.ASC);
        assert (Integer) t5.getValueAt(0, 1) == 22 && (Integer) t5.getValueAt(1, 1) == 28 && (Integer) t5.getValueAt(2, 1) == 34 : "C5 升序 22,28,34";
        t5.getModel().sort(1, AstTableModel.SortDir.DESC);
        assert (Integer) t5.getValueAt(0, 1) == 34 && (Integer) t5.getValueAt(2, 1) == 22 : "C5 降序 34,22";
        t5.getModel().sort(1, AstTableModel.SortDir.NONE);
        assert (Integer) t5.getValueAt(0, 1) == 22 : "C5 NONE 还原原始序";
        // 门面 setSort 委托内核（src.sort + 计数）
        t5.setSort(1, AstTableModel.SortDir.ASC);
        assert t5.core.sortApplyCount == 1 : "C5 门面 setSort 经内核计数";
        threw = false;
        try { t5.setSort(1, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "C5 null dir 应抛异常";
        // 离屏绘制不抛异常（含排序 chevron）
        paintOffscreen(t5, 300, 160);

        // --- bugfix1 回归（1.x）：点击表头必须整表刷新 + 排序循环 升→降→无 ---
        AstTable ts = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 200),
            new AstTableColumn("年龄", 200, Align.CENTER, true, AstTableColumn.Fixed.NONE, false, null)});
        ts.addRow("王", 22); ts.addRow("张", 34); ts.addRow("李", 28);
        JTable jts = ts.core.getTable();
        jts.setSize(500, 96); jts.doLayout();
        javax.swing.table.JTableHeader hd = jts.getTableHeader();
        hd.setSize(500, ts.getHeaderHeight());
        int ageX = 300;   // 列 1（年龄 200..400）中部
        press(hd, ageX, ts.getHeaderHeight() / 2, 1, 0);
        assert ts.getModel().getSortLeaf() == 1 && ts.getModel().getSortDir() == AstTableModel.SortDir.ASC
            : "bugfix1 点击表头应置 ASC";
        assert ts.core.sortApplyCount == 1 : "bugfix1 点击表头应经内核 setSort（整表刷新）";
        assert Integer.valueOf(22).equals(ts.getValueAt(0, 1)) : "bugfix1 升序首行年龄=22, got " + ts.getValueAt(0, 1);
        press(hd, ageX, ts.getHeaderHeight() / 2, 1, 0);
        assert ts.getModel().getSortDir() == AstTableModel.SortDir.DESC
            && Integer.valueOf(34).equals(ts.getValueAt(0, 1)) : "bugfix1 再点应为 DESC 首行=34";
        // 不可排序列点击无效
        press(hd, 100, ts.getHeaderHeight() / 2, 1, 0);
        assert ts.getModel().getSortLeaf() == 1 : "bugfix1 不可排序列（列 0）点击不改变排序";

        // --- C6: 筛选（model.filter 数据口径 + 门面 setFilter RowFilter 口径）---
        AstTable t6 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("城市", 160), new AstTableColumn("人数", 80)});
        t6.addRow("北京市", 100); t6.addRow("上海市", 200); t6.addRow("广州市", 150);
        t6.getModel().filter(r -> "上海市".equals(r[0]));
        assert t6.getRowCount() == 1 : "C6 过滤后1行";
        assert "上海市".equals(t6.getValueAt(0, 0)) : "C6 剩上海";
        t6.getModel().clearFilter();
        assert t6.getRowCount() == 3 : "C6 清空还原3行";
        // 筛选 + 排序组合：按人数降序后仅剩上海市(200)
        t6.getModel().sort(1, AstTableModel.SortDir.DESC);
        t6.getModel().filter(r -> (Integer) r[1] >= 200);
        assert t6.getRowCount() == 1 && "上海市".equals(t6.getValueAt(0, 0)) : "C6 筛选+排序组合";
        t6.getModel().clearFilter();
        assert t6.getRowCount() == 3 : "C6 组合清空还原3行";
        // 门面 setFilter 路径（内核 RowFilter；getRowCount 反映筛选）
        t6.setFilter(0, "上海");
        assert t6.getRowCount() == 1 && "上海市".equals(t6.getValueAt(0, 0)) : "C6 门面 setFilter 命中";
        t6.setFilter(0, "查无此地");
        assert t6.getRowCount() == 0 && t6.isEmptyData() : "C6 门面 setFilter 无命中 → 空";
        t6.clearFilter();
        assert t6.getRowCount() == 3 : "C6 门面 clearFilter 还原";
        threw = false;
        try { t6.setFilter(9, "x"); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "C6 setFilter 列越界应抛异常";
        // 门面 getColumnFilter：与内核 setFilter/clearFilter 联动（设→查→清→null；P1-C③）
        assert t6.getColumnFilter(0) == null : "P1-C③ 无筛选 getColumnFilter 返回 null";
        t6.setFilter(0, "上海");
        assert "上海".equals(t6.getColumnFilter(0)) : "P1-C③ setFilter → getColumnFilter 同源";
        t6.setFilter(0, "");
        assert t6.getColumnFilter(0) == null : "P1-C③ 空文本=清除 → getColumnFilter null";
        t6.setFilter(0, "京");
        assert "京".equals(t6.getColumnFilter(0)) : "P1-C③ 再设 → getColumnFilter 同步";
        t6.clearFilter();
        assert t6.getColumnFilter(0) == null : "P1-C③ clearFilter → getColumnFilter null";

        // --- C7: 展开行（数据口径 + chevron 点击 + 键盘跳过展开行）---
        AstTable t7 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("详情", 200)});
        t7.addRow("张", "..."); t7.addRow("李", "...");
        final int base = t7.getRowCount();
        t7.setRowExpandText(r -> "展开内容#" + r);
        t7.getModel().toggleExpanded(0);
        assert t7.getRowCount() == base + 1 : "C7 展开后视图行+1(" + (base + 1) + ")";
        t7.getModel().toggleExpanded(0);
        assert t7.getRowCount() == base : "C7 收起还原";
        threw = false;
        try { t7.setRowExpandText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "C7 null expandText 应抛异常";
        threw = false;
        try { t7.setRowExpandRenderer(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "C7 null expandRenderer 应抛异常";
        // chevron 点击展开：行数 +1、不产生选中（1.x bugfix6 回归）
        t7.core.refresh();
        JTable jt7 = t7.core.getTable();
        jt7.setSize(400, 200); jt7.doLayout();
        press(jt7, 4, 16, 1, 0);   // 行 0 列 0 行首指示区
        assert t7.getRowCount() == base + 1 : "C7 chevron 点击展开 +1 行, got " + t7.getRowCount();
        assert t7.getSelectedRow() == -1 : "C7 chevron 点击不产生选中";
        // 展开行不占数据行号：getValueAt(1,0) 仍是「李」（1.x 口径），且选中行 1 = 数据行「李」
        assert "李".equals(t7.getValueAt(1, 0)) : "C7 展开行不占门面数据行号";
        t7.setSelectedRow(1);
        assert t7.getSelectedRow() == 1 : "C7 选中数据行 1（跳过展开行编号）";
        // 键盘 DOWN/UP 跳过展开行（借内核 Action 路径）
        t7.setSelectedRow(0);
        key(jt7, "DOWN", "selectNextRow");
        assert t7.getSelectedRow() == 1 : "C7 DOWN 跳过展开行到数据行 1, got " + t7.getSelectedRow();
        key(jt7, "UP", "selectPreviousRow");
        assert t7.getSelectedRow() == 0 : "C7 UP 回数据行 0";
        press(jt7, 4, 16, 1, 0);   // chevron 收起
        assert t7.getRowCount() == base : "C7 chevron 点击收起";
        // 展开组件 renderer 设置不抛异常
        t7.setRowExpandRenderer(r -> new javax.swing.JLabel("组件#" + r));
        t7.core.refresh();
        paintOffscreen(t7, 400, 200);
        t7.setRowExpandText(r -> "展开内容#" + r);

        // --- 编辑（2.0 新增能力；借内核双击路径 + 门面取值口）---
        AstTable te = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 150), new AstTableColumn("年龄", 150)});
        te.addRow("张三", 28); te.addRow("李四", 34);
        JTable jte = te.core.getTable();
        jte.setSize(300, 2 * te.getRowHeight()); jte.doLayout();
        press(jte, 200, te.getRowHeight() + te.getRowHeight() / 2, 1, 0);
        assert !jte.isEditing() : "编辑 单击不进入编辑";
        press(jte, 200, te.getRowHeight() + te.getRowHeight() / 2, 2, 0);
        assert jte.isEditing() : "编辑 双击进入编辑";
        javax.swing.JTextField etf = (javax.swing.JTextField) jte.getEditorComponent();
        assert "34".equals(etf.getText()) : "编辑 编辑器显示当前值, got " + etf.getText();
        etf.setText("36");
        jte.getCellEditor().stopCellEditing();   // Enter 提交路径
        assert !jte.isEditing() : "编辑 Enter 提交后退出";
        assert Integer.valueOf(36).equals(te.getValueAt(1, 1)) : "编辑 提交后门面 getValueAt = 新值（覆盖层）";
        assert Integer.valueOf(34).equals(te.getModel().getValueAtView(1, 1))
            : "编辑 AstTableModel 本体不变（覆盖层语义）";
        // Esc 取消
        press(jte, 200, te.getRowHeight() + te.getRowHeight() / 2, 2, 0);
        etf = (javax.swing.JTextField) jte.getEditorComponent();
        etf.setText("999");
        jte.getCellEditor().cancelCellEditing();
        assert !jte.isEditing() : "编辑 Esc 后退出";
        assert Integer.valueOf(36).equals(te.getValueAt(1, 1)) : "编辑 Esc 不回写";
        // 整体替换数据清空覆盖层（T2 审查强制项 1）
        List<Object[]> fresh = new ArrayList<Object[]>();
        fresh.add(new Object[]{"王五", 22});
        te.setRows(fresh);
        assert Integer.valueOf(22).equals(te.getValueAt(0, 1)) : "编辑 setRows 后取新数据";
        assert te.core.getSelectedRow() == -1 : "编辑 setRows 后无越权选中";

        // --- C8: 表尾合计行（表格下方独立 JComponent）---
        AstTable t8 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("年龄", 80)});
        t8.addRow("张", 22); t8.addRow("李", 34); t8.addRow("王", 28);
        assert !t8.footer.isVisible() : "C8 无合计时表尾隐藏";
        t8.setSummary(1, null); // null → 默认求和
        assert (Integer) t8.getModel().getSummary(1) == 84 : "C8 合计=84";
        assert t8.footer.isVisible() : "C8 有合计时表尾可见";
        assert t8.footer.getPreferredHeight() > 0 : "C8 表尾高度>0";
        assert t8.getPreferredSize().height == t8.getHeaderHeight() + 3 * t8.getRowHeight()
            + t8.footer.getPreferredHeight() + 2
            : "C8 门面首选高度 = 表头+3 行+表尾+2，实际=" + t8.getPreferredSize().height;
        // 合计随筛选变化：仅留一行时合计=34
        t8.getModel().filter(r -> Integer.valueOf(34).equals(r[1]));
        assert (Integer) t8.getModel().getSummary(1) == 34 : "C8 合计随筛选变化=34";
        t8.getModel().clearFilter();
        assert (Integer) t8.getModel().getSummary(1) == 84 : "C8 清空筛选还原=84";
        // 离屏绘制不抛异常（含合计行 + 内部对比度断言）
        paintOffscreen(t8, 300, 200);
        t8.clearSummary();
        assert !t8.footer.isVisible() : "C8 clearSummary 后隐藏";
        threw = false;
        try { t8.setSummary(9, null); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "C8 setSummary 列越界应抛异常";

        // --- C9: 合并行/列 + 带状态表格（数据 API + 内核合并视觉渲染，P1-C②；排序跟随断言在下方）---
        AstTable t9 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("A", 100), new AstTableColumn("B", 100)});
        t9.addRow("x", "1"); t9.addRow("x", "2"); t9.addRow("y", "3");
        t9.setSpan(0, 0, 2, 1);
        int[] sp = t9.getModel().getSpan(0, 0);
        assert sp[0] == 2 && sp[1] == 1 : "C9 合并 2x1";
        assert Arrays.equals(t9.getModel().getSpan(0, 1), new int[]{1, 1}) : "C9 非合并默认 1x1";
        t9.setRowStatus(2, AstTableModel.Status.SUCCESS);
        assert t9.getModel().getRowStatus(2) == AstTableModel.Status.SUCCESS : "C9 状态行";
        assert t9.getModel().getRowStatus(0) == AstTableModel.Status.DEFAULT : "C9 未设置状态为 DEFAULT";
        threw = false;
        try { t9.setSpan(0, 0, 0, 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "C9 span<1 应抛异常";
        threw = false;
        try { t9.setRowStatus(0, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "C9 null status 应抛异常";
        // 合并 + 状态行离屏绘制不抛异常（状态行底色走内核 token 路径）
        paintOffscreen(t9, 220, 160);
        // 合并视觉排序跟随（P1-C② ⑦ 门面对应断言，判据对齐内核 ⑦）：翻转排序后锚点墨迹
        // 所在行随锚点数据行移动（x,x,y 降序 → y,x,x，锚点 raw0 从 vr0 移到 vr1）
        JTable t9t = t9.core.getTable();
        t9t.setSize(200, 96);
        t9t.doLayout();
        java.awt.image.BufferedImage img9 =
            new java.awt.image.BufferedImage(200, 96, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g9 = img9.createGraphics();
        t9t.paint(g9);
        int cy9a = inkCenterY(img9, 2, 2, 98, 62, t9.core.rowBackground(0));
        assert cy9a >= 24 && cy9a <= 40 : "C9 排序前合并锚点墨迹中心 ≈ 32, got " + cy9a;
        t9.setSort(0, AstTableModel.SortDir.DESC);
        assert "y".equals(t9.getValueAt(0, 0)) : "C9 排序前置：降序首行 y";
        t9t.paint(g9);
        int cy9b = inkCenterY(img9, 2, 34, 98, 94, t9.core.rowBackground(1));
        assert cy9b >= 56 && cy9b <= 72 : "C9 排序后锚点墨迹随行移动到 vr1+r2 合并区（中心 ≈64）, got " + cy9b;
        t9.setSort(0, AstTableModel.SortDir.NONE);
        g9.dispose();

        // --- C10: 显式 setPreferredSize/setMinimumSize 兼容 + 自然首选/最小（1.x 公式）---
        // 1.x 调用方依赖 JComponent 公开 API 设定首选/最小尺寸；门面覆写曾无条件忽略显式值
        // 并委托内核（内核返回与行数无关的 Swing 兜底尺寸），显式设定静默失效。
        // 无显式值时按 1.x 公式自然派生：宽 = 各叶子列宽和 + 2；高 = 表头 + 可见数据行 ×
        // 行高 + 展开详情行 × 80 + 表尾合计行 + 2；最小 = 一列一行 + 2。
        AstTable t10 = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("年龄", 80)});
        t10.setPreferredSize(new Dimension(600, 200));
        assert t10.isPreferredSizeSet() : "C10 setPreferredSize 应置显式标志";
        assert t10.getPreferredSize().equals(new Dimension(600, 200))
                : "C10 getPreferredSize 应返回显式设定值，实际=" + t10.getPreferredSize();
        t10.setMinimumSize(new Dimension(400, 100));
        assert t10.isMinimumSizeSet() : "C10 setMinimumSize 应置显式标志";
        assert t10.getMinimumSize().equals(new Dimension(400, 100))
                : "C10 getMinimumSize 应返回显式设定值，实际=" + t10.getMinimumSize();
        // 清除显式值（setPreferredSize(null)）→ 恢复 1.x 自然首选/最小公式
        t10.setPreferredSize(null);
        t10.setMinimumSize(null);
        assert !t10.isPreferredSizeSet() && !t10.isMinimumSizeSet() : "C10 清除后不应有显式标志";
        int hdr10 = t10.getHeaderHeight(), rh10 = t10.getRowHeight();   // 36 / 32
        int w10 = t10.getTotalWidth() + 2;                             // 120+80+2 = 202
        assert t10.getPreferredSize().equals(new Dimension(w10, hdr10 + 2))
            : "C10 0 行自然首选 = " + w10 + "×" + (hdr10 + 2) + "，实际=" + t10.getPreferredSize();
        assert t10.getMinimumSize().equals(new Dimension(w10, hdr10 + rh10))
            : "C10 自然最小 = " + w10 + "×" + (hdr10 + rh10) + "，实际=" + t10.getMinimumSize();
        t10.addRow("张三", 28); t10.addRow("李四", 34); t10.addRow("王五", 22);
        assert t10.getPreferredSize().equals(new Dimension(w10, hdr10 + 3 * rh10 + 2))
            : "C10 3 行自然首选 = " + w10 + "×" + (hdr10 + 3 * rh10 + 2)
              + "，实际=" + t10.getPreferredSize();
        // 展开详情行按 80px 计入自然首选（1.x：expandedCount × EXPAND_H）
        t10.setRowExpandText(r -> "详情#" + r);
        t10.getModel().toggleExpanded(0);
        assert t10.getPreferredSize().equals(new Dimension(w10, hdr10 + 3 * rh10 + 80 + 2))
            : "C10 带 1 个展开行自然首选 = " + w10 + "×" + (hdr10 + 3 * rh10 + 80 + 2)
              + "，实际=" + t10.getPreferredSize();
        t10.getModel().toggleExpanded(0);
        // 表尾合计行计入自然首选（+ 行高）
        t10.setSummary(1, null);
        assert t10.getPreferredSize().equals(new Dimension(w10, hdr10 + 3 * rh10 + rh10 + 2))
            : "C10 带表尾自然首选 = " + w10 + "×" + (hdr10 + 3 * rh10 + rh10 + 2)
              + "，实际=" + t10.getPreferredSize();
        // 空状态：无可见数据行时表体给空状态组件留出（至少 3 行，1.x 同口径）
        AstTable t10e = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("年龄", 80)});
        AstEmpty e10 = new AstEmpty("暂无数据");
        t10e.setEmptyComponent(e10);
        int body10e = Math.max(3 * t10e.getRowHeight(), e10.getPreferredSize().height);
        assert t10e.getPreferredSize().equals(new Dimension(w10, t10e.getHeaderHeight() + body10e + 2))
            : "C10 空状态自然首选 = " + w10 + "×" + (t10e.getHeaderHeight() + body10e + 2)
              + "，实际=" + t10e.getPreferredSize();

        // --- 空状态（rows==0 → 空状态组件显示于视口中央，表头仍可见）---
        AstTable tn = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("城市", 120)});
        assert tn.isEmptyData() : "新建表应为空数据";
        assert tn.core.getViewportView() == tn.core.getTable() : "未设空状态组件时视口应为表格";
        AstEmpty ne = new AstEmpty("暂无数据");
        tn.setEmptyComponent(ne);
        assert tn.getEmptyComponent() == ne : "空状态组件已记录";
        assert tn.core.getViewportView() == tn.emptyHost && ne.getParent() == tn.emptyHost
                : "数据为空时空状态组件显示于视口";
        assert tn.getPreferredSize().height >= ne.getPreferredSize().height
                : "首选高度应为空状态组件留出空间，实际=" + tn.getPreferredSize().height
                  + "，空状态首选=" + ne.getPreferredSize().height;
        tn.addRow("张三", "北京");
        assert tn.core.getViewportView() == tn.core.getTable() && ne.getParent() == null
                : "有数据后视口必须还原为表格、空状态组件移除";
        tn.clearRows();
        assert tn.core.getViewportView() == tn.emptyHost
                : "清空数据后应重新显示空状态组件";
        // Task 4 顺手修回归：空态激活中 setEmptyComponent(newC) 必须立即重装新组件
        // （1.x 既有怪癖被移植：旧实现只换引用不重装视口，激活中换组件显示空白）
        AstEmpty neSwap = new AstEmpty("换一个空态");
        tn.setEmptyComponent(neSwap);
        assert tn.getEmptyComponent() == neSwap && neSwap.getParent() == tn.emptyHost
                : "空态激活中 setEmptyComponent(newC) 应立即重装新组件";
        boolean nthrew = false;
        try { tn.setEmptyComponent(tn.core.getTable()); } catch (IllegalArgumentException ex) { nthrew = true; }
        assert nthrew : "setEmptyComponent(内核表格) 应抛 IllegalArgumentException";
        tn.setEmptyComponent(null);
        assert tn.core.getViewportView() == tn.core.getTable() && tn.getEmptyComponent() == null
                : "setEmptyComponent(null) 应还原为表格视口";
        // 筛选到 0 行同样应触发空状态
        AstTable tf = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120), new AstTableColumn("城市", 120)});
        tf.addRow("张三", "北京");
        AstEmpty fe = new AstEmpty("筛选无结果");
        tf.setEmptyComponent(fe);
        tf.setFilter(0, "查无此人");
        assert tf.isEmptyData() && tf.core.getViewportView() == tf.emptyHost
                : "筛选到 0 行时应显示空状态";
        tf.clearFilter();
        assert tf.core.getViewportView() == tf.core.getTable() : "清空筛选后应还原为表格视口";
        // 空状态离屏绘制不抛异常
        tn.setEmptyComponent(ne);
        paintOffscreen(tn, 300, 240);

        // ---- V2 T6：setColumnRenderer 注入 sparkline renderer ----
        {
            AstTable t = buildTableForRendererTest();
            t.setSize(600, 200);
            layoutDeep(t);                          // 递归布局：无布局时子组件无界，整表绘制为空
            javax.swing.table.DefaultTableCellRenderer sparkRenderer =
                    new javax.swing.table.DefaultTableCellRenderer() {
                        private final AstSparkline spark = new AstSparkline();
                        { spark.setOpaque(false); }
                        /**
                         * 演示渲染器：double[] 单元格值喂给内嵌迷你趋势图（AstSparkline）并以之作为渲染组件。
                         *
                         * @param table 宿主表格
                         * @param value 单元格值（double[] 时更新趋势数据）
                         * @param isSelected 是否选中（未使用）
                         * @param hasFocus 是否聚焦（未使用）
                         * @param row 行下标（未使用）
                         * @param column 列下标（未使用）
                         * @return 迷你趋势图组件
                         */
                        @Override
                        public java.awt.Component getTableCellRendererComponent(javax.swing.JTable table,
                                Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                            if (value instanceof double[]) spark.setValues((double[]) value);
                            return spark;
                        }
                    };
            t.setColumnRenderer("趋势", sparkRenderer);
            java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                600, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg6 = bi.createGraphics();
            try { t.paint(gg6); } finally { gg6.dispose(); }
            // sparkline 默认色 = theme primary：全表采样应有 primary 近似像素（趋势列）
            Color primary = theme().getPrimary();
            int hits = 0;
            for (int y = 0; y < bi.getHeight(); y++)
                for (int x = 0; x < bi.getWidth(); x++) {
                    int p = bi.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 200) continue;
                    int r = (p >> 16) & 0xFF, g2 = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.abs(r - primary.getRed()) <= 40 && Math.abs(g2 - primary.getGreen()) <= 40
                            && Math.abs(b - primary.getBlue()) <= 40) hits++;
                }
            assert hits > 10 : "趋势列应渲染 sparkline（primary 像素）, hits=" + hits;
            boolean threw6 = false;
            try { t.setColumnRenderer("不存在的列", sparkRenderer); } catch (IllegalArgumentException e) { threw6 = true; }
            assert threw6 : "未知列 title 应抛 IllegalArgumentException";
            threw6 = false;
            try { t.setColumnRenderer(null, sparkRenderer); } catch (IllegalArgumentException e) { threw6 = true; }
            assert threw6 : "null title 应抛 IllegalArgumentException（文档契约）";
        }

        // ---- 四主题矩阵：主题同步（viewport 底色不滞留旧色）+ 离屏绘制（内核内含对比度断言）----
        String savedTableTheme = theme().getName();
        try {
            for (String tm : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tm);
                assert tn.core.fillBlank().equals(tn.core.scrollViewportBackground())
                    : tm + " 主题切换后内核 viewport 底色应同步（不滞留旧色）";
                paintOffscreen(tn, 300, 240);   // 空状态表
                paintOffscreen(t8, 300, 200);   // 合计行表（触发表尾对比度断言）
                paintOffscreen(t9, 220, 160);   // 状态行表（触发内核行底对比度断言）
                paintOffscreen(t3, 470, 220);   // 组表（T2 两段式表头；触发组行/叶子行对比度断言）
                paintOffscreen(tfr, 300, 200);  // 冻结表（T3 冻结覆盖层；触发冻结分隔线对比度断言）
                ElementTheme.assertContrast(t3.core.headerInk(), t3.core.headerBg(),
                    tm + " T2 组表头文字 vs 表头底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTableTheme);
        }
        assert savedTableTheme.equals(theme().getName()) : "Table 四主题矩阵后主题现场应恢复";

        // 导出（P1-C①）：视图口径 + 往返
        AstTable ex = new AstTable(new AstTableColumn[]{
                new AstTableColumn("批次", 80), new AstTableColumn("备注", 120)});
        ex.addRow("L002", "x");
        ex.addRow("L001", "y");
        ex.setSort(0, AstTableModel.SortDir.ASC); // 视图顺序：L001, L002
        java.io.File exCsv = java.io.File.createTempFile("atexp", ".csv");
        exCsv.deleteOnExit();
        ex.exportCsv(exCsv);
        String csvText = new String(java.nio.file.Files.readAllBytes(exCsv.toPath()), "UTF-8");
        if (csvText.startsWith("\uFEFF")) csvText = csvText.substring(1); // BOM 已由 TableExportUtil 自检断言
        String[] exLines = csvText.split("\r\n", -1);
        assert exLines[0].equals("批次,备注") : "csv header, got " + exLines[0];
        assert exLines.length == 3 && exLines[1].startsWith("L001,") && exLines[2].startsWith("L002,")
                : "sorted view rows exported, got " + exLines[1] + " | " + exLines[2];
        assert ex.toTsv().equals("批次\t备注\r\nL001\ty\r\nL002\tx") : "tsv view, got " + ex.toTsv();
        ex.setFilter(0, "L001");
        assert ex.toTsv().split("\r\n").length == 2 : "filter respected in export";
        ex.clearFilter();
        assert ex.getRowCount() == 2 : "filter cleared";
        // 展开详情行不参与导出（getRowCount 含展开行，不得作导出上界）
        ex.getModel().toggleExpanded(0);
        assert ex.toTsv().split("\r\n").length == 3 : "expanded detail rows excluded, got " + ex.toTsv();

        // --- P3-T2 门面：脏行标记与批量提交（isRowDirty/getDirtyRows/commitDirtyRows/discardDirtyRows）---
        {
            AstTable p3t2 = new AstTable(new Column[]{ new Column("A", 80), new Column("B", 80) });
            p3t2.addRow("a", 1);
            p3t2.addRow("b", 2);
            p3t2.addRow("c", 3);
            JTable p3jt = p3t2.core.getTable();
            p3jt.setSize(160, 96);   // = Σ preferred：离屏 doLayout 下列宽落在声明值
            p3jt.doLayout();
            assert !p3t2.isRowDirty(0) && p3t2.getDirtyRows().length == 0 : "P3-T2 门面：初始无脏行";
            // 编辑 2 行（真实编辑器路径：双击 → 提交）
            press(p3jt, 40, 16, 2, 0);
            ((JTextField) p3jt.getEditorComponent()).setText("A2");
            p3jt.getCellEditor().stopCellEditing();
            press(p3jt, 40, 80, 2, 0);
            ((JTextField) p3jt.getEditorComponent()).setText("C2");
            p3jt.getCellEditor().stopCellEditing();
            assert p3t2.isRowDirty(0) && p3t2.isRowDirty(2) && !p3t2.isRowDirty(1)
                : "P3-T2 门面：编辑行标脏, got " + Arrays.toString(p3t2.getDirtyRows());
            assert Arrays.equals(p3t2.getDirtyRows(), new int[]{0, 2})
                : "P3-T2 门面：getDirtyRows 升序 {0,2}, got " + Arrays.toString(p3t2.getDirtyRows());
            // commit：逐格通知 + 清覆盖层与标记
            final int[] p3commit = {0};
            p3t2.core.setCellEditListener(new AstTableCore.CellEditListener() {
                /**
                 * 自检 P3-T2 计数探针：commitDirtyRows 逐格通知计数。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) { p3commit[0]++; }
            });
            p3t2.commitDirtyRows();
            assert p3commit[0] == 2 : "P3-T2 门面：commitDirtyRows 逐格通知 2 次, got " + p3commit[0];
            assert !p3t2.isRowDirty(0) && p3t2.getDirtyRows().length == 0 : "P3-T2 门面：commit 后不脏";
            assert "a".equals(p3t2.getValueAt(0, 0)) && "c".equals(p3t2.getValueAt(2, 0))
                : "P3-T2 门面：commit 后覆盖层清（值回模型原值）";
            // discard：值回原 + 清标记 + 监听不通知（discard 仅清，M4）
            press(p3jt, 40, 48, 2, 0);   // row 1 col 0（x∈[0,80), y=48）
            ((JTextField) p3jt.getEditorComponent()).setText("B2");
            p3jt.getCellEditor().stopCellEditing();
            assert p3t2.isRowDirty(1) : "P3-T2 门面前置：行 1 脏";
            int p3beforeDiscard = p3commit[0];
            p3t2.discardDirtyRows();
            assert "b".equals(p3t2.getValueAt(1, 0)) : "P3-T2 门面：discard 后值回原, got " + p3t2.getValueAt(1, 0);
            assert p3t2.getDirtyRows().length == 0 : "P3-T2 门面：discard 后不脏";
            assert p3commit[0] == p3beforeDiscard : "P3-T2 门面：discard 不通知监听";
            // setRows 清脏（数据整体替换 → 覆盖层与脏标记清）
            press(p3jt, 40, 16, 2, 0);
            ((JTextField) p3jt.getEditorComponent()).setText("X9");
            p3jt.getCellEditor().stopCellEditing();
            assert p3t2.isRowDirty(0) : "P3-T2 门面前置：行 0 脏";
            java.util.List<Object[]> p3fresh = new java.util.ArrayList<Object[]>();
            p3fresh.add(new Object[]{"x", 9});
            p3t2.setRows(p3fresh);
            assert !p3t2.isRowDirty(0) && p3t2.getDirtyRows().length == 0 : "P3-T2 门面：setRows 后脏清";
        }

        // --- 编辑 V2 门面：setPasteListener 聚合通知（桥行号 → 数据视图行号翻译；成功单次回调；null 清除）---
        {
            boolean v2fcb = false;
            try { v2fcb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (v2fcb) {
                AstTableColumn v2fn = new AstTableColumn("数量", 80).editor(AstTableColumn.EditorType.NUMBER);
                AstTableColumn v2fs = new AstTableColumn("名称", 80);
                AstTable v2f = new AstTable(new AstTableColumn[]{v2fn, v2fs});
                v2f.addRow(Integer.valueOf(1), "a");
                v2f.addRow(Integer.valueOf(2), "b");
                JTable v2fjt = v2f.core.getTable();
                v2fjt.setSize(160, 96);   // = Σ preferred：离屏 doLayout 下列宽落在声明值
                v2fjt.doLayout();
                final int[] v2ffire = {0};
                final int[][] v2fargs = {{-1}, {-1}, {-1}, {-1}};   // 最近一次 rowCount/colCount/firstRow/lastRow
                v2f.setPasteListener(new PasteListener() {
                    /**
                     * 自检探针：粘贴聚合回调计数并记录最近一次参数。
                     *
                     * @param rowCount 粘贴行数
                     * @param colCount 粘贴列数
                     * @param firstRow 受影响首行
                     * @param lastRow 受影响末行
                     */
                    public void onPasted(int rowCount, int colCount, int firstRow, int lastRow) {
                        v2ffire[0]++;
                        v2fargs[0][0] = rowCount; v2fargs[1][0] = colCount;
                        v2fargs[2][0] = firstRow; v2fargs[3][0] = lastRow;
                    }
                });
                setClipboardText("7\t甲\r\n8\t乙\r\n");
                javax.swing.KeyStroke v2fks = javax.swing.KeyStroke.getKeyStroke("control V");
                javax.swing.Action v2fpaste =
                    v2fjt.getActionMap().get(v2fjt.getInputMap(JComponent.WHEN_FOCUSED).get(v2fks));
                v2fpaste.actionPerformed(new ActionEvent(v2fjt, ActionEvent.ACTION_PERFORMED, "paste"));
                assert Integer.valueOf(7).equals(v2f.getValueAt(0, 0)) && "乙".equals(v2f.getValueAt(1, 1))
                    : "编辑V2 门面：粘贴写入, got " + v2f.getValueAt(0, 0) + "/" + v2f.getValueAt(1, 1);
                assert v2ffire[0] == 1 && v2fargs[0][0] == 2 && v2fargs[1][0] == 2
                    && v2fargs[2][0] == 0 && v2fargs[3][0] == 1
                    : "编辑V2 门面：onPasted 单次回调参数 2/2/0/1, got " + v2ffire[0] + " 次 "
                      + v2fargs[0][0] + "/" + v2fargs[1][0] + "/" + v2fargs[2][0] + "/" + v2fargs[3][0];
                // null 清除：再粘贴写入照常、不再回调
                v2f.setPasteListener(null);
                setClipboardText("9\t丙\r\n");
                v2fpaste.actionPerformed(new ActionEvent(v2fjt, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2ffire[0] == 1 && Integer.valueOf(9).equals(v2f.getValueAt(0, 0))
                    : "编辑V2 门面：null 清除后不再回调且写入照常, got " + v2ffire[0] + "/" + v2f.getValueAt(0, 0);
            } else {
                System.out.println("[SKIP] 编辑V2 门面 paste selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }
        }

        // --- 客户端内建分页（门面转发 + 内核刷新）---
        {
            AstTable tp = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名称", 100), new AstTableColumn("值", 80)});
            java.util.List<Object[]> tpRows = new java.util.ArrayList<Object[]>();
            for (int i = 0; i < 25; i++) tpRows.add(new Object[]{"r" + i, i});
            tp.addRows(tpRows);
            assert tp.getRowCount() == 25 && tp.getPageSize() == 0
                && tp.getPage() == 1 && tp.getPageCount() == 1
                : "分页门面：默认关闭（getRowCount 全量，零变化默认态）";
            tp.setPageSize(10);
            assert tp.getRowCount() == 10 && tp.getPageCount() == 3 && tp.getPage() == 1
                : "分页门面：setPageSize 转发（内核视图 = 当前页）, got "
                  + tp.getRowCount() + "/" + tp.getPageCount();
            tp.setPage(2);
            assert tp.getPage() == 2 && tp.getRowCount() == 10 && "r10".equals(tp.getValueAt(0, 0))
                : "分页门面：setPage(2) 首行 = raw 第 11 行, got " + tp.getValueAt(0, 0);
            // 导出双口径（分页开启）：单参 = 当前页；allRows = 全量视图（分页几何/选择零扰动）
            assert tp.toTsv().split("\r\n", -1).length == 11
                : "分页开启：toTsv = 当前页 10 行 + 表头, got " + tp.toTsv().split("\r\n", -1).length;
            java.io.File pexCsv = java.io.File.createTempFile("atpg", ".csv");
            pexCsv.deleteOnExit();
            tp.exportCsv(pexCsv);
            String pexText = new String(java.nio.file.Files.readAllBytes(pexCsv.toPath()), "UTF-8");
            if (pexText.startsWith("\uFEFF")) pexText = pexText.substring(1);
            assert pexText.split("\r\n", -1).length == 11
                : "分页开启：exportCsv(File) = 当前页 10 行 + 表头, got " + pexText.split("\r\n", -1).length;
            tp.setSelectedRow(0);                     // 当前页行 0（raw 10）：allRows 导出后应保持选中
            java.io.File pexTsv = java.io.File.createTempFile("atpg", ".tsv");
            pexTsv.deleteOnExit();
            tp.exportTsv(pexTsv, true);
            String pexAllText = new String(java.nio.file.Files.readAllBytes(pexTsv.toPath()), "UTF-8");
            String[] pexAllLines = pexAllText.split("\r\n", -1);
            assert pexAllLines.length == 26 && pexAllLines[1].startsWith("r0\t")
                && pexAllLines[25].startsWith("r24\t")
                : "exportTsv(File, true) = 全量 25 行 + 表头（r0..r24）, got " + pexAllLines.length;
            assert tp.getPage() == 2 && tp.getRowCount() == 10 && "r10".equals(tp.getValueAt(0, 0))
                : "allRows 导出后分页现场不变（页号/行数/行值）";
            assert tp.getSelectedRow() == 0 && tp.getModel().getSelectedViewRows().size() == 1
                : "allRows 导出后选择保持（内核选中 + 模型镜像恢复）";
            tp.exportTsv(pexTsv, false);
            String pexCurText = new String(java.nio.file.Files.readAllBytes(pexTsv.toPath()), "UTF-8");
            assert pexCurText.split("\r\n", -1).length == 11
                : "exportTsv(File, false) = 当前页（与单参 exportCsv/toTsv 同口径）, got "
                  + pexCurText.split("\r\n", -1).length;
            tp.setPageSize(0);
            assert tp.getRowCount() == 25 && tp.getPageCount() == 1 && tp.getPage() == 1
                : "分页门面：setPageSize(0) 恢复全量";
            // 树模式组合：门面转发模型 IAE（V1 不支持，javadoc 明示）
            AstTable tpt = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名称", 100), new AstTableColumn("值", 80)});
            int tptRoot = tpt.getModel().addRow(-1, new Object[]{"父", 1});
            tpt.getModel().addRow(tptRoot, new Object[]{"子", 2});
            tpt.core.refresh();
            boolean tptThrew = false;
            try { tpt.setPageSize(5); } catch (IllegalArgumentException e) { tptThrew = true; }
            assert tptThrew : "分页门面：树模式 setPageSize 应转发模型 IAE";
        }

        // --- 斑马纹 / 行 hover 高亮门面（文档 §7.14 承诺兑现；默认 true = 既有渲染口径）---
        {
            AstTable tsh = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名称", 120), new AstTableColumn("值", 80)});
            tsh.addRow("a", 1);
            tsh.addRow("b", 2);
            JTable jsh = tsh.core.getTable();
            int shRh = tsh.getRowHeight();
            jsh.setSize(200, 2 * shRh);
            jsh.doLayout();
            assert tsh.getStripe() && tsh.getHighlightOnHover()
                : "门面开关默认 true（= 既有常开渲染，默认态逐位不变）";
            java.awt.image.BufferedImage shOn =
                new java.awt.image.BufferedImage(200, 2 * shRh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D shg = shOn.createGraphics();
            jsh.paint(shg);
            shg.dispose();
            assert rgbNear(shOn.getRGB(100, shRh + shRh / 2), tsh.core.fillBase())
                : "默认（stripe 开）：奇数视图行 = fillBase（既有斑马口径）";
            // 双开关关：奇数行退 fillBlank；hoverRow 置位不叠加
            tsh.setStripe(false);
            tsh.setHighlightOnHover(false);
            java.awt.image.BufferedImage shOff =
                new java.awt.image.BufferedImage(200, 2 * shRh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D shog = shOff.createGraphics();
            jsh.paint(shog);
            shog.dispose();
            assert rgbNear(shOff.getRGB(100, shRh + shRh / 2), tsh.core.fillBlank())
                : "stripe off：奇数视图行退 fillBlank";
            tsh.core.hoverRow = 1;
            java.awt.image.BufferedImage shHov =
                new java.awt.image.BufferedImage(200, 2 * shRh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D shhg = shHov.createGraphics();
            jsh.paint(shhg);
            shhg.dispose();
            assert rgbNear(shHov.getRGB(100, shRh + shRh / 2), tsh.core.fillBlank())
                : "hover off：hoverRow 置位像素无叠加";
            // 回位默认 + 合成 MOUSE_MOVED/MOUSE_EXITED：经门面表格的追踪路径 + round-trip 逐位
            tsh.setStripe(true);
            tsh.setHighlightOnHover(true);
            jsh.dispatchEvent(new MouseEvent(jsh, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 100, shRh + shRh / 2, 0, false));
            assert tsh.core.hoverRow == 1 : "hover 开：MOUSE_MOVED 经门面表格追踪视图行";
            java.awt.image.BufferedImage shHover =
                new java.awt.image.BufferedImage(200, 2 * shRh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D shhvg = shHover.createGraphics();
            jsh.paint(shhvg);
            shhvg.dispose();
            assert rgbNear(shHover.getRGB(100, shRh + shRh / 2), tsh.core.hoverOverlay(tsh.core.fillBase()))
                : "hover 开：行 1 = hoverOverlay(fillBase)（斑马底之上叠加）";
            jsh.dispatchEvent(new MouseEvent(jsh, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, 100, shRh + shRh / 2, 0, false));
            java.awt.image.BufferedImage shBase =
                new java.awt.image.BufferedImage(200, 2 * shRh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D shbg = shBase.createGraphics();
            jsh.paint(shbg);
            shbg.dispose();
            assert AstTableCore.regionEquals(shOn, shBase, 0, 0, 199, 2 * shRh - 1)
                : "开关 round-trip + hover 退出后渲染逐位一致（默认态零状态泄漏）";
        }

        // --- 编辑撤销/重做（undo/redo/canUndo/canRedo；编辑提交与粘贴事务入栈）---
        {
            AstTable tu = new AstTable(new AstTableColumn[]{
                new AstTableColumn("姓名", 150), new AstTableColumn("年龄", 150)});
            tu.addRow("张三", 28); tu.addRow("李四", 34);
            JTable jtU = tu.core.getTable();
            jtU.setSize(300, 2 * tu.getRowHeight()); jtU.doLayout();
            assert !tu.canUndo() && !tu.canRedo() : "撤销/重做栈初始为空（默认态零变化——仅编辑后才非空）";
            // 单格编辑 → undo 值还原 → redo 值恢复
            press(jtU, 200, tu.getRowHeight() + tu.getRowHeight() / 2, 2, 0);
            ((JTextField) jtU.getEditorComponent()).setText("36");
            jtU.getCellEditor().stopCellEditing();
            assert Integer.valueOf(36).equals(tu.getValueAt(1, 1)) : "撤销前置：编辑提交 36";
            assert tu.canUndo() && !tu.canRedo() : "编辑提交后可撤销";
            tu.undo();
            assert Integer.valueOf(34).equals(tu.getValueAt(1, 1)) : "undo 值还原（覆盖层回旧值）, got " + tu.getValueAt(1, 1);
            assert !tu.canUndo() && tu.canRedo() : "undo 后单元转移到重做栈";
            tu.redo();
            assert Integer.valueOf(36).equals(tu.getValueAt(1, 1)) : "redo 值恢复";
            assert tu.canUndo() && !tu.canRedo() : "redo 后可再撤销";
            // 值相同的提交不入栈（仅记录实际发生变化的格）
            press(jtU, 200, tu.getRowHeight() + tu.getRowHeight() / 2, 2, 0);
            ((JTextField) jtU.getEditorComponent()).setText("36");
            jtU.getCellEditor().stopCellEditing();
            assert Integer.valueOf(36).equals(tu.getValueAt(1, 1)) : "同值提交照常写入（行为不变）";
            assert tu.core.undoUnitCount() == 1 : "值相同的提交不入撤销栈, got " + tu.core.undoUnitCount();
            // 新编辑分叉清空重做栈（标准撤销语义）
            tu.undo();
            assert Integer.valueOf(34).equals(tu.getValueAt(1, 1)) : "分叉前置：undo 回 34";
            press(jtU, 200, tu.getRowHeight() + tu.getRowHeight() / 2, 2, 0);
            ((JTextField) jtU.getEditorComponent()).setText("38");
            jtU.getCellEditor().stopCellEditing();
            assert !tu.canRedo() : "新编辑提交后重做栈失效（分叉）";
            tu.undo();
            assert Integer.valueOf(34).equals(tu.getValueAt(1, 1)) : "分叉后 undo 回到分叉前值 34";
        }

        // --- 撤销/重做：粘贴事务 = 一个单元（一次 undo 整批还原）---
        {
            boolean undoCb = false;
            try { undoCb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (undoCb) {
                AstTable tup = new AstTable(new AstTableColumn[]{
                    new AstTableColumn("数量", 80).editor(AstTableColumn.EditorType.NUMBER),
                    new AstTableColumn("名称", 80),
                    new AstTableColumn("备注", 80)});
                tup.addRow(Integer.valueOf(1), "a", "x");
                tup.addRow(Integer.valueOf(2), "b", "y");
                JTable jtup = tup.core.getTable();
                jtup.setSize(240, 96);   // = Σ preferred：离屏 doLayout 下列宽落在声明值
                jtup.doLayout();
                setClipboardText("7\t甲\t丙\r\n");
                javax.swing.KeyStroke uks = javax.swing.KeyStroke.getKeyStroke("control V");
                javax.swing.Action upaste =
                    jtup.getActionMap().get(jtup.getInputMap(JComponent.WHEN_FOCUSED).get(uks));
                upaste.actionPerformed(new ActionEvent(jtup, ActionEvent.ACTION_PERFORMED, "paste"));
                assert Integer.valueOf(7).equals(tup.getValueAt(0, 0)) && "甲".equals(tup.getValueAt(0, 1))
                    && "丙".equals(tup.getValueAt(0, 2)) : "撤销前置：粘贴 3 格写入";
                assert tup.canUndo() : "粘贴事务入撤销栈";
                tup.undo();
                assert Integer.valueOf(1).equals(tup.getValueAt(0, 0)) && "a".equals(tup.getValueAt(0, 1))
                    && "x".equals(tup.getValueAt(0, 2))
                    : "一次 undo 三格全还原（一个粘贴 = 一个单元）, got " + tup.getValueAt(0, 0)
                      + "/" + tup.getValueAt(0, 1) + "/" + tup.getValueAt(0, 2);
                assert !tup.canUndo() && tup.canRedo() : "粘贴单元撤销后入重做栈";
                tup.redo();
                assert Integer.valueOf(7).equals(tup.getValueAt(0, 0)) && "丙".equals(tup.getValueAt(0, 2))
                    : "redo 恢复粘贴值";
            } else {
                System.out.println("[SKIP] 撤销粘贴 selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }
        }

        // --- 撤销/重做：越界防御（setRows/clearRows 清栈）+ 空栈 no-op + 栈上限 ---
        {
            AstTable tc2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            tc2.addRow("a", 1);
            JTable jtc = tc2.core.getTable();
            jtc.setSize(160, 48); jtc.doLayout();
            press(jtc, 40, 16, 2, 0);
            ((JTextField) jtc.getEditorComponent()).setText("Z");
            jtc.getCellEditor().stopCellEditing();
            assert "Z".equals(tc2.getValueAt(0, 0)) && tc2.canUndo() : "清栈前置：编辑后可撤销";
            java.util.List<Object[]> freshRows = new java.util.ArrayList<Object[]>();
            freshRows.add(new Object[]{"n", 9});
            tc2.setRows(freshRows);
            assert !tc2.canUndo() && !tc2.canRedo()
                : "setRows 整体替换清空撤销栈（raw 键控语义失效，与 editOverlay 同口径）";
            // clearRows 同口径 + 空栈 no-op（不抛）
            press(jtc, 40, 16, 2, 0);
            ((JTextField) jtc.getEditorComponent()).setText("M");
            jtc.getCellEditor().stopCellEditing();
            assert tc2.canUndo() : "clearRows 前置：编辑后可撤销";
            tc2.clearRows();
            assert !tc2.canUndo() && !tc2.canRedo() : "clearRows 清空撤销栈";
            tc2.undo();
            tc2.redo();   // 空栈 no-op，不抛不写
            assert !tc2.canUndo() && !tc2.canRedo() : "空栈 undo/redo 无效果";
            // 栈上限：120 次编辑 → 保留最新 100 单元，撤销到底 = 第 21 次编辑的 old 值
            AstTable tk = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            tk.addRow("k", 1);
            for (int i = 0; i < 120; i++) tk.core.commitEdit(0, 1, Integer.valueOf(100 + i));
            assert tk.core.undoUnitCount() == 100
                : "撤销栈上限 100（120 次编辑丢最旧 20 单元）, got " + tk.core.undoUnitCount();
            while (tk.canUndo()) tk.undo();
            assert Integer.valueOf(119).equals(tk.getValueAt(0, 1))
                : "撤销到底 = 最旧保留单元（第 21 次编辑）的 old 值 119, got " + tk.getValueAt(0, 1);

            // undo 回到模型原值 → 覆盖层条目与脏标记同步摘除（复审 P3：原实现仍标脏，
            // commitDirtyRows 会产生 old==new 的空通知）
            AstTable tb = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            tb.addRow("b0", 1);
            tb.core.commitEdit(0, 1, Integer.valueOf(5));   // 1 → 5 标脏
            assert tb.isRowDirty(0) : "编辑后行标脏（前置）";
            tb.undo();                                       // 5 → 1 回模型原值
            assert Integer.valueOf(1).equals(tb.getValueAt(0, 1)) : "undo 值还原（前置）";
            assert !tb.isRowDirty(0) && tb.getDirtyRows().length == 0
                : "undo 回原值后行应摘脏, got " + java.util.Arrays.toString(tb.getDirtyRows());
            final int[] tbEvents = {0};
            tb.core.setCellEditListener(new AstTableCore.CellEditListener() {
                /**
                 * 自检探针：无脏格 commit 不得产生空通知的计数基线。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) { tbEvents[0]++; }
            });
            tb.commitDirtyRows();
            assert tbEvents[0] == 0 : "无脏格时 commit 不得产生空通知, got " + tbEvents[0];
            // 交叉：同行另一格仍脏时，单格 undo 回原值只摘该格、行保持脏
            AstTable tx = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            tx.addRow("x0", 1);
            tx.core.commitEdit(0, 0, "X");        // A 列改（保持脏）
            tx.core.commitEdit(0, 1, Integer.valueOf(5));
            tx.undo();                             // 只撤最后一个单元（B 列回原值，A 保持 X）
            assert tx.isRowDirty(0) : "同行另一格仍脏时行保持脏";
            assert "X".equals(tx.getValueAt(0, 0)) && Integer.valueOf(1).equals(tx.getValueAt(0, 1))
                : "交叉场景值正确（A=X, B 回 1）";

            // ---- A4：discardDirtyRows 同清撤销历史（R7：撤销单元与覆盖层同生共死——
            // 编辑停表即提交+入栈，无「未提交」中间态；丢弃后残留单元会经 undo 写回已丢弃编辑）----
            AstTable tdd = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            tdd.addRow("a", 1);
            tdd.core.commitEdit(0, 0, "Z");   // 内核既有写格路径（T2 前门面无 setValueAt）：覆盖层+标脏+入撤销栈
            assert "Z".equals(tdd.getValueAt(0, 0)) && tdd.isRowDirty(0) && tdd.canUndo()
                : "前置：编辑写入后行脏且可撤销";
            tdd.undo();                       // 撤销一单元 → 转入重做栈（值回模型原值、摘脏）
            assert !tdd.canUndo() && tdd.canRedo() && !tdd.isRowDirty(0)
                : "前置：undo 后单元在重做栈、行摘脏";
            tdd.core.commitEdit(0, 1, Integer.valueOf(9));   // 新编辑分叉清重做栈
            assert tdd.canUndo() && !tdd.canRedo() : "前置：分叉后仅撤销栈有单元";
            tdd.discardDirtyRows();
            assert !tdd.canUndo() && !tdd.canRedo()
                : "discardDirtyRows 清撤销/重做历史（残留单元会经 undo 写回已丢弃编辑, R7）";
            assert "a".equals(tdd.getValueAt(0, 0)) && Integer.valueOf(1).equals(tdd.getValueAt(0, 1))
                && !tdd.isRowDirty(0) : "丢弃后值回模型原值且摘脏";
            tdd.undo();   // 空栈 no-op（不清不写）
            assert "a".equals(tdd.getValueAt(0, 0)) : "丢弃后 undo 无写回（空栈 no-op）";
            tdd.dispose();
        }

        // ---- A4：setEditable（默认可编辑；关后双击/F2/粘贴禁；编辑中关闭取消不提交；
        // 选中不受影响；复开后既有编辑路径复跑）----
        {
            AstTable ted = new AstTable(new AstTableColumn[]{
                new AstTableColumn("A", 80), new AstTableColumn("B", 80)});
            ted.addRow("x", 1);
            ted.addRow("y", 2);
            JTable jtE = ted.core.getTable();
            jtE.setSize(160, 2 * ted.getRowHeight()); jtE.doLayout();
            assert ted.isEditable() : "默认可编辑";
            ted.setEditable(false);
            assert !ted.isEditable() : "关闭后 isEditable 为 false";
            press(jtE, 40, ted.getRowHeight() / 2, 2, 0);   // 双击
            assert !jtE.isEditing() : "关闭后双击不进入编辑";
            key(jtE, "F2", "startEditing");                 // InputMap→Action 真实按键路径
            assert !jtE.isEditing() : "关闭后 F2 不进入编辑";
            boolean cbok = false;
            try { cbok = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (cbok) {
                ted.setSelectedRows(new int[]{0});           // 粘贴锚点 = 当前格（行 0 列 0）
                setClipboardText("P\tQ\r\n");
                key(jtE, "control V", "astPaste");
                assert "x".equals(ted.getValueAt(0, 0)) && ted.getDirtyRows().length == 0
                    : "关闭后粘贴不写入（不标脏、不入撤销栈）";
            } else {
                System.out.println("[SKIP] A4 setEditable 粘贴 selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }
            press(jtE, 40, ted.getRowHeight() + ted.getRowHeight() / 2, 1, 0);   // 单击行 1
            assert ted.getSelectedRows().length == 1 && ted.getSelectedRows()[0] == 1
                : "关闭编辑后行选中不受影响";
            // 编辑中关闭：取消不提交（半成品不落覆盖层、不入撤销栈、不标脏）
            ted.setEditable(true);
            press(jtE, 40, ted.getRowHeight() / 2, 2, 0);
            assert jtE.isEditing() : "前置：复开后双击进入编辑";
            ((JTextField) jtE.getEditorComponent()).setText("半");
            ted.setEditable(false);
            assert !jtE.isEditing() : "编辑中关闭取消当前编辑（cancelCellEditing）";
            assert "x".equals(ted.getValueAt(0, 0)) : "取消不提交（值不落覆盖层）";
            assert !ted.canUndo() && ted.getDirtyRows().length == 0 : "取消不产生撤销单元/脏行";
            // 复开后既有编辑用例路径复跑（提交/撤销往返）
            ted.setEditable(true);
            assert ted.isEditable() : "复开回 true";
            press(jtE, 40, ted.getRowHeight() / 2, 2, 0);
            assert jtE.isEditing() : "复开后双击进入编辑";
            ((JTextField) jtE.getEditorComponent()).setText("z");
            jtE.getCellEditor().stopCellEditing();
            assert "z".equals(ted.getValueAt(0, 0)) && ted.canUndo() : "复开后提交生效且可撤销";
            ted.undo();
            assert "x".equals(ted.getValueAt(0, 0)) : "复开后撤销还原";
            ted.dispose();
        }

        // ---- A4：setValueAt 六断言（程序化写格走覆盖层——与用户编辑同链：实效值/列值监听/
        // 可撤销/undo 恢复/redo 重放/null 清编辑；另界校验 IOOBE ×2 与排序下 raw 行稳定）----
        {
            AstTable tset = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tset.addRow("甲", 1); tset.addRow("乙", 2);
            final int[] heard = {0};
            tset.addColumnValueListener(1, (ov, nv) -> heard[0]++);
            tset.setValueAt(0, 1, Integer.valueOf(99));   // ① 实效值生效（raw=0 数据视图行 0）
            assert Integer.valueOf(99).equals(tset.getValueAt(0, 1)) : "程序写实效值生效";
            assert heard[0] == 1 : "列值监听触发一次, got " + heard[0];   // ②
            assert tset.canUndo() : "程序写可撤销";   // ③
            tset.setValueAt(0, 1, Integer.valueOf(99));   // ④ 同实效值：真 no-op（A4 终审裁定——不写覆盖层/不标脏/不通知/不入栈）
            assert heard[0] == 1 : "同实效值写入不通知（真 no-op）, got " + heard[0];
            assert tset.core.undoUnitCount() == 1 : "同实效值写入不入撤销栈, got " + tset.core.undoUnitCount();
            // 未编辑格（无覆盖条目）：写模型原值 / 写 null 均真 no-op——后台同步循环反复写同值不把整表标脏
            tset.setValueAt(1, 1, Integer.valueOf(2));   // raw1 模型原值 2：未编辑格写同值
            assert !tset.isRowDirty(1) && heard[0] == 1 && tset.core.undoUnitCount() == 1
                : "未编辑格写同值：真 no-op（不写覆盖层/不标脏/不通知/不入栈）, dirty=" + tset.isRowDirty(1)
                + " heard=" + heard[0] + " units=" + tset.core.undoUnitCount();
            tset.setValueAt(1, 1, null);                 // null 施于未编辑格
            assert !tset.isRowDirty(1) && heard[0] == 1 && tset.core.undoUnitCount() == 1
                : "null 施于未编辑格：真 no-op, dirty=" + tset.isRowDirty(1)
                + " heard=" + heard[0] + " units=" + tset.core.undoUnitCount();
            // null 施于「编辑值恰等模型原值」的冗余条目（用户提交原值即可产生：commitEdit 照写覆盖层并标脏）：
            // 照常删条目并摘脏（null 后该格必无编辑），实效值未变——不入栈、不通知
            tset.core.commitEdit(1, 1, Integer.valueOf(2));   // 视图行 1 = raw1，提交原值 2
            assert tset.isRowDirty(1) : "前置：提交原值产生冗余覆盖条目（行脏）";
            int heardRedundant = heard[0], unitsRedundant = tset.core.undoUnitCount();
            tset.setValueAt(1, 1, null);
            assert !tset.isRowDirty(1) && heard[0] == heardRedundant && tset.core.undoUnitCount() == unitsRedundant
                : "null 清冗余条目：摘脏、不通知、不入栈, dirty=" + tset.isRowDirty(1) + " heard=" + heard[0];
            tset.undo();   // 栈内仅一个单元：一次 undo 直回模型原值（同值若误入栈会先撤 99→99）
            assert Integer.valueOf(1).equals(tset.getValueAt(0, 1))
                : "undo 恢复原值（同值未入栈）, got " + tset.getValueAt(0, 1);
            assert !tset.canUndo() : "撤销栈仅一个单元（同实效值不入栈）";
            tset.redo();   // ⑤ redo 重放
            assert Integer.valueOf(99).equals(tset.getValueAt(0, 1)) : "redo 重放程序写";
            tset.setValueAt(0, 1, null);   // ⑥ null = 清除该格编辑 → 实效值回模型原值
            assert Integer.valueOf(1).equals(tset.getValueAt(0, 1)) : "null 清编辑回模型原值";
            assert !tset.isRowDirty(0) && tset.getDirtyRows().length == 0 : "清编辑后行同步摘脏";
            tset.undo();   // 清编辑本身可撤销（单元 old = 清编辑前实效值 99）
            assert Integer.valueOf(99).equals(tset.getValueAt(0, 1)) : "清编辑可撤销回编辑值";
            tset.redo();   // 重放「清编辑」单元：new = 模型原值 → 覆盖层摘除 + 摘脏（回到原值即摘除）
            assert Integer.valueOf(1).equals(tset.getValueAt(0, 1)) && !tset.isRowDirty(0)
                && tset.getDirtyRows().length == 0 && tset.canUndo() && !tset.canRedo()
                : "清编辑单元 redo：覆盖层摘除且摘脏、单元回撤销栈, got " + tset.getValueAt(0, 1)
                + " dirty=" + tset.isRowDirty(0);
            // 越界 IOOBE ×2（rawRow / leafCol）
            boolean svThrew = false;
            try { tset.setValueAt(2, 1, Integer.valueOf(9)); } catch (IndexOutOfBoundsException e) { svThrew = true; }
            assert svThrew : "rawRow 越界应抛 IndexOutOfBoundsException"; svThrew = false;
            try { tset.setValueAt(0, 2, Integer.valueOf(9)); } catch (IndexOutOfBoundsException e) { svThrew = true; }
            assert svThrew : "leafCol 越界应抛 IndexOutOfBoundsException";
            // 排序稳定：setSort 后 setValueAt 按 raw 行写（非视图行）
            AstTable tso = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tso.addRow("b", 2); tso.addRow("a", 1);
            tso.setSort(0, AstTableModel.SortDir.ASC);   // 视图序：a(raw1)@0, b(raw0)@1 —— raw 与视图行错位
            tso.setValueAt(1, 1, Integer.valueOf(55));   // 写 raw=1（a 行），非视图行 1（b 行）
            assert tso.findRow(1, Integer.valueOf(55)) == 1
                : "排序下 findRow 命中原数据行 raw=1（非视图行）, got " + tso.findRow(1, Integer.valueOf(55));
            assert Integer.valueOf(55).equals(tso.getValueAt(0, 1)) : "raw=1 的编辑值显示于其视图行 0";
            assert Integer.valueOf(2).equals(tso.getValueAt(1, 1)) : "视图行 1（raw=0）不受串写";
            tset.dispose();
            tso.dispose();
        }

        // ---- 批次A② 2.1：setValueAt 批量性能钉（内核 raw→桥行反查 O(n) 线扫 → viewGen
        // 代数判失效缓存 O(1)；2 万行表向视图尾段 raw 行写 100 格 < 100ms——尾段是反查
        // 最坏段，阈值宽松防 CI 抖动）----
        {
            List<Object[]> perfRows = new ArrayList<Object[]>(20000);
            for (int i = 0; i < 20000; i++) perfRows.add(new Object[]{"行" + i, Integer.valueOf(i)});
            AstTable tperf = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tperf.setRows(perfRows);
            long perf0 = System.nanoTime();
            for (int i = 0; i < 100; i++) tperf.setValueAt(19900 + i, 1, Integer.valueOf(100000 + i));
            long perfMs = (System.nanoTime() - perf0) / 1000000L;
            assert Integer.valueOf(100099).equals(tperf.getValueAt(19999, 1))
                : "性能钉前置：尾格写入生效";
            assert perfMs < 100 : "setValueAt 批量：2 万行表 100 格 < 100ms（raw→桥行缓存）, got " + perfMs + "ms";
            tperf.dispose();
        }

        // --- V2-1 列可见性通道（门面转发内核 TableColumn 移出/回插；数据不丢；所见即所导）---
        {
            AstTable cv = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名称", 100), new AstTableColumn("数量", 80)});
            cv.addRow("行1", 1);
            cv.addRow("行2", 2);
            // 守卫：null/未知标题写侧 IAE
            boolean cvThrew = false;
            try { cv.setColumnVisible(null, false); } catch (IllegalArgumentException e) { cvThrew = true; }
            assert cvThrew : "setColumnVisible(null) 应 IAE"; cvThrew = false;
            try { cv.setColumnVisible("不存在", false); } catch (IllegalArgumentException e) { cvThrew = true; }
            assert cvThrew : "setColumnVisible(未知标题) 应 IAE";
            JTable cvInner = cv.core.getTable();
            assert cvInner.getColumnModel().getColumnCount() == 2 : "前置：两列在视";
            assert cv.isColumnVisible("数量") : "前置：默认全可见";
            // 隐藏：视图列 2→1、剩余列标题正确、数据行数与叶子列数不动、叶子口径取值仍可达
            cv.setColumnVisible("数量", false);
            assert cvInner.getColumnModel().getColumnCount() == 1
                : "隐藏后视图列应 2→1, got " + cvInner.getColumnModel().getColumnCount();
            assert "名称".equals(cvInner.getColumnName(0)) : "剩余列应为 名称, got " + cvInner.getColumnName(0);
            assert cv.getRowCount() == 2 && cv.getColumnCount() == 2
                : "数据不丢：行数与叶子列数（模型口径）不动";
            assert Integer.valueOf(1).equals(cv.getValueAt(0, 1))
                : "隐藏列数据仍可经 getValueAt 叶子口径读取";
            assert !cv.isColumnVisible("数量") : "isColumnVisible 应报隐藏";
            // 所见即所导：toTsv 仅含可见列（表头与行值）
            String cvTsv = cv.toTsv();
            assert !cvTsv.contains("数量") : "隐藏列不应出现在导出表头";
            assert cvTsv.split("\r\n", -1).length == 3 && "行1".equals(cvTsv.split("\r\n")[1])
                : "导出应每行仅可见列值, got " + cvTsv;
            // 恢复：回叶子序原位，数据与导出回归；重复隐藏/恢复幂等
            cv.setColumnVisible("数量", true);
            assert cvInner.getColumnModel().getColumnCount() == 2
                && "数量".equals(cvInner.getColumnName(1)) : "恢复后列回叶子序原位";
            assert Integer.valueOf(2).equals(cv.getValueAt(1, 1)) : "恢复后数据即回";
            assert cv.toTsv().contains("数量") : "恢复后导出回归";
            cv.setColumnVisible("数量", true);
            assert cvInner.getColumnModel().getColumnCount() == 2 : "重复恢复幂等";
            cv.setColumnVisible("数量", false);
            cv.setColumnVisible("数量", false);
            assert cvInner.getColumnModel().getColumnCount() == 1 : "重复隐藏幂等";
            cv.setColumnVisible("数量", true);
            // 未知标题读侧：不抛、true（宽松读，组合层筛选裁定依赖）
            assert cv.isColumnVisible("不存在") : "未知标题读侧应 true（未隐藏）";
        }

        // --- 行拖拽排序（门面：闭环 / 合成手势重排+回调 / 原位 no-op / ESC 取消 / 排序忽略 / 筛选禁用 / 展开行跳过）---
        {
            AstTable td = new AstTable(new AstTableColumn[]{
                new AstTableColumn("甲", 120), new AstTableColumn("乙", 80)});
            td.addRow("a", 1);
            td.addRow("b", 2);
            td.addRow("c", 3);
            JTable jt = td.core.getTable();
            jt.setSize(200, 3 * td.getRowHeight());
            jt.doLayout();
            int rhD = td.getRowHeight();
            final int modsD = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
            assert !td.isDragSortable() : "门面：拖拽默认禁用";
            td.setDragSortable(true);
            assert td.isDragSortable() : "门面：setDragSortable/isDragSortable 闭环";
            final int[] dragged = {0, -1, -1};
            final AstTable.RowDragListener tdL = new AstTable.RowDragListener() {
                /**
                 * 自检探针：门面拖拽回调计数与最近一次参数。
                 *
                 * @param fromRaw 拖拽起始 raw 行
                 * @param toRaw 拖拽落位 raw 行
                 */
                public void onRowDragged(int fromRaw, int toRaw) {
                    dragged[0]++; dragged[1] = fromRaw; dragged[2] = toRaw;
                }
            };
            td.addRowDragListener(tdL);
            boolean tdThrew = false;
            try { td.addRowDragListener(null); } catch (IllegalArgumentException e) { tdThrew = true; }
            assert tdThrew : "门面：addRowDragListener(null) 应抛 IAE";
            tdThrew = false;
            try { td.removeRowDragListener(null); } catch (IllegalArgumentException e) { tdThrew = true; }
            assert tdThrew : "门面：removeRowDragListener(null) 应抛 IAE";
            // ① 合成手势：行 0 按下 → 阈值内不激活 → 拖到行 2 中心（间隙 3）→ 释放
            //    → 模型重排 [b,c,a] + 回调 (0,2) + 被拖行保持选中（模型镜像同步）
            long tD = System.currentTimeMillis();
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_PRESSED, tD, modsD, 30, rhD / 2, 1, false));
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_DRAGGED, tD + 5, modsD, 33, rhD / 2 + 2, 1, false));
            assert !td.core.dragActiveForTest() : "门面：阈值内位移不进入拖拽（单击选中不受干扰）";
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_DRAGGED, tD + 10, modsD, 30, 2 * rhD + rhD / 2, 1, false));
            assert td.core.dragActiveForTest() && td.core.dragGapForTest() == 3
                : "门面：超阈值激活且间隙 3, got " + td.core.dragGapForTest();
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_RELEASED, tD + 20, modsD, 30, 2 * rhD + rhD / 2, 1, false));
            jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_CLICKED, tD + 20, modsD, 30, 2 * rhD + rhD / 2, 1, false));
            assert dragged[0] == 1 && dragged[1] == 0 && dragged[2] == 2
                : "门面：RowDragListener 回调 (0,2), got " + dragged[0] + " 次 (" + dragged[1] + "," + dragged[2] + ")";
            assert "b".equals(td.getValueAt(0, 0)) && "c".equals(td.getValueAt(1, 0)) && "a".equals(td.getValueAt(2, 0))
                : "门面：重排后视图 [b,c,a]";
            assert td.getSelectedRow() == 2 : "门面：重排后被拖行保持选中, got " + td.getSelectedRow();
            assert td.getModel().getSelectedViewRows().equals(new HashSet<Integer>(Arrays.asList(2)))
                : "门面：重排后选择镜像到模型侧";
            // ② 反向拖：末行 a（raw2）拖到顶部（间隙 0）→ [a,b,c] + 回调 (2,0)
            dragGesture(jt, modsD, 30, 2 * rhD + rhD / 2, 30, 3);
            assert dragged[0] == 2 && dragged[1] == 2 && dragged[2] == 0
                : "门面：反向拖回调 (2,0), got " + dragged[0] + " 次 (" + dragged[1] + "," + dragged[2] + ")";
            assert "a".equals(td.getValueAt(0, 0)) && "b".equals(td.getValueAt(1, 0)) && "c".equals(td.getValueAt(2, 0))
                : "门面：反向拖后视图还原 [a,b,c]";
            // ③ 原位释放：行 0 拖到自身上方（间隙 0）→ no-op（不重排不回调）
            dragGesture(jt, modsD, 30, rhD / 2, 30, 4);
            assert dragged[0] == 2 && "a".equals(td.getValueAt(0, 0)) : "门面：原位释放 no-op";
            // ④ ESC 取消还原（真实窗口：Toolkit 键监听焦点无关；isShowing 自愈需可见宿主）
            final JFrame jfD = new JFrame("行拖拽排序 ESC");
            try {
                jfD.getContentPane().setLayout(new BorderLayout());
                jfD.getContentPane().add(td);
                jfD.setSize(400, 260);
                jfD.setVisible(true);
                jt.setSize(200, 3 * rhD);
                jt.doLayout();
                jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_PRESSED, tD + 40, modsD, 30, rhD + rhD / 2, 1, false));
                jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_DRAGGED, tD + 50, modsD, 30, 2 * rhD + rhD / 2, 1, false));
                assert td.core.dragActiveForTest() : "门面：ESC 前置——拖拽激活";
                td.core.dragEscListenerForTest().eventDispatched(new KeyEvent(jt, KeyEvent.KEY_PRESSED,
                    tD + 60, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
                assert !td.core.dragActiveForTest() && jt.getCursor() == java.awt.Cursor.getDefaultCursor()
                    : "门面：ESC 取消还原（拖拽态清空 + 光标复位）";
                assert dragged[0] == 2 && "a".equals(td.getValueAt(0, 0)) && "b".equals(td.getValueAt(1, 0))
                    : "门面：ESC 不写模型不回调";
            } finally {
                jfD.dispose();
            }
            // ⑤ 排序激活时忽略：setDragSortable(true) 警告并忽略（开关保持关、手势无效）
            td.setSort(1, AstTableModel.SortDir.ASC);
            td.setDragSortable(true);
            assert !td.isDragSortable() : "门面：排序激活时 setDragSortable(true) 忽略";
            dragGesture(jt, modsD, 30, rhD / 2, 30, 2 * rhD + rhD / 2);
            assert dragged[0] == 2 && "a".equals(td.getValueAt(0, 0)) : "门面：排序激活时手势无效";
            td.setSort(1, AstTableModel.SortDir.NONE);
            td.setDragSortable(true);
            assert td.isDragSortable() : "门面：清除排序后可开启";
            // ⑥ 筛选模式下拖拽不可用（viewRow↔rawRow 映射不连续）
            td.setFilter(0, "a");
            assert td.getRowCount() == 1 : "门面：筛选前置（仅 1 行可见）";
            dragGesture(jt, modsD, 30, rhD / 2, 30, rhD / 3);
            td.clearFilter();
            assert td.getRowCount() == 3 && "a".equals(td.getValueAt(0, 0)) && "b".equals(td.getValueAt(1, 0))
                && "c".equals(td.getValueAt(2, 0)) && dragged[0] == 2 : "门面：筛选期间手势不可用（清筛选后原序）";
            // ⑦ 展开详情行跳过：详情行上按下不产生拖拽；拖 r0 到末位有效且展开标记随行
            td.setRowExpandText(r -> "详情#" + r);
            td.getModel().toggleExpanded(0);
            td.core.refresh();
            jt.setSize(200, 3 * rhD + AstTableCore.EXPAND_H);
            jt.doLayout();
            int detailMid = rhD + AstTableCore.EXPAND_H / 2;
            dragGesture(jt, modsD, 30, detailMid, 30, detailMid + 6);
            assert dragged[0] == 2 : "门面：展开详情行上按下不产生拖拽";
            dragGesture(jt, modsD, 30, rhD / 2, 30, 2 * rhD + AstTableCore.EXPAND_H + rhD / 2);
            assert dragged[0] == 3 && dragged[1] == 0 && dragged[2] == 2
                : "门面：展开组合拖拽照常（回调 (0,2)）, got " + dragged[0] + " 次";
            assert "b".equals(td.getValueAt(0, 0)) && "c".equals(td.getValueAt(1, 0)) && "a".equals(td.getValueAt(2, 0))
                : "门面：展开组合重排后 [b,c,a]";
            assert td.getModel().isExpanded(2) && td.getRowCount() == 4
                : "门面：展开标记随行移动（raw0 → raw2）且行数不变";
            assert td.getSelectedRow() == 2 : "门面：展开组合重排后被拖行（含详情块）保持选中";
            // ⑧ removeRowDragListener：数据照常重排、不再回调
            td.removeRowDragListener(tdL);
            dragGesture(jt, modsD, 30, rhD / 2, 30, 2 * rhD + rhD / 2 + AstTableCore.EXPAND_H);
            assert dragged[0] == 3 && "c".equals(td.getValueAt(0, 0)) && "a".equals(td.getValueAt(1, 0))
                && "b".equals(td.getValueAt(2, 0)) : "门面：移除监听后重排照常、不再回调";
        }

        // ---- A4：removeRows 组合自愈（手术式删行——复用并推广拖拽排序 remap 机器；
        // 布置：5 行平表 + 3 格编辑（raw0/2/4 值列）+ 撤销栈 3 单元 + 树表独立一组）----
        {
            // ①基本删 + ②存活行实效值不串行 + ④脏行平移（同表递进）
            AstTable tr = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tr.addRow("r0", 0); tr.addRow("r1", 1); tr.addRow("r2", 2);
            tr.addRow("r3", 3); tr.addRow("r4", 4);
            tr.setValueAt(0, 1, Integer.valueOf(100));
            tr.setValueAt(2, 1, Integer.valueOf(102));
            tr.setValueAt(4, 1, Integer.valueOf(104));
            assert tr.canUndo() && tr.core.undoUnitCount() == 3 : "前置：撤销栈 3 单元";
            assert tr.getDirtyRows().length == 3 : "前置：脏行 3（raw0/2/4）";
            tr.getModel().setSummary(1, AstTableModel.SUM);
            assert Integer.valueOf(10).equals(tr.getModel().getSummary(1))
                : "前置：合计=10（模型原值口径，先填缓存）";
            // ① removeRows(1,3) → rawRowCount 5→3、视图重切；getSummary 重算（dataVersion 失效——
            //    不失效则缓存仍报 10）
            tr.removeRows(1, 3);
            assert tr.getModel().rawRowCount() == 3 : "① rawRowCount 5→3";
            assert tr.getRowCount() == 3 : "① 视图重切为 3 行";
            assert Integer.valueOf(6).equals(tr.getModel().getSummary(1))
                : "① 合计重算=6（0+2+4）, got " + tr.getModel().getSummary(1);
            // ② 存活行实效值不串行：旧 raw0/2/4 → 新 raw0/1/2，逐格比对（编辑覆盖层随行平移）
            assert "r0".equals(tr.getValueAt(0, 0)) && Integer.valueOf(100).equals(tr.getValueAt(0, 1))
                && "r2".equals(tr.getValueAt(1, 0)) && Integer.valueOf(102).equals(tr.getValueAt(1, 1))
                && "r4".equals(tr.getValueAt(2, 0)) && Integer.valueOf(104).equals(tr.getValueAt(2, 1))
                : "② 存活行实效值不串行（名/值逐格比对）";
            // ④ 脏行平移：commitDirtyRows 提交行号恰为存活三行（未平移会通知错行/越界）
            final java.util.List<Integer> committed = new java.util.ArrayList<Integer>();
            tr.core.setCellEditListener(new AstTableCore.CellEditListener() {
                /**
                 * 自检探针：记录提交通知的 raw 行号。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                    committed.add(Integer.valueOf(rawRow));
                }
            });
            tr.commitDirtyRows();
            assert committed.size() == 3 && committed.get(0).intValue() == 0
                && committed.get(1).intValue() == 1 && committed.get(2).intValue() == 2
                : "④ 脏行平移：提交恰为存活三行 0/1/2, got " + committed;
            assert tr.getDirtyRows().length == 0 : "④ 提交后无脏行";

            // ③ 撤销栈手术：raw0/1/4 各一单元 → 删 raw1（含其编辑单元）→ 该单元整组丢弃、
            //    raw0/4 单元保留并平移；undo 一次写回的是 raw4（新 raw2）的旧值（非串行）
            AstTable tu = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tu.addRow("r0", 0); tu.addRow("r1", 1); tu.addRow("r2", 2);
            tu.addRow("r3", 3); tu.addRow("r4", 4);
            tu.setValueAt(0, 1, Integer.valueOf(100));
            tu.setValueAt(1, 1, Integer.valueOf(101));
            tu.setValueAt(4, 1, Integer.valueOf(104));
            assert tu.core.undoUnitCount() == 3 : "前置③：撤销栈 3 单元";
            tu.removeRows(1);   // 删 raw1（含其编辑单元）→ 存活序 [r0,r2,r3,r4]（旧 raw4 → 新 raw3）
            assert tu.core.undoUnitCount() == 2 : "③ 被删键单元整组丢弃（3→2）";
            tu.undo();   // 栈顶 = 平移后的 raw4 单元（新 raw3）：104 → 4
            assert Integer.valueOf(4).equals(tu.getValueAt(3, 1))
                : "③ undo 写回的是 raw4（新 raw3）的旧值（非串行）, got " + tu.getValueAt(3, 1);
            assert Integer.valueOf(100).equals(tu.getValueAt(0, 1)) : "③ raw0 单元保留未误撤";
            assert tu.canUndo() : "③ raw0 单元仍在栈（可再撤）";

            // ③b redo 栈手术（T3 评审遗留搭车）：undo 后单元入 redo 栈 → removeRows → redo 栈与撤销栈
            //    同口径手术。布置：raw1/raw3 先后造史再两次 undo → redo 栈底→顶 [U3, U1]（栈顶 U1 键行
            //    即将被删）；删 raw1 → U1 整组丢弃、U3 平移到新 raw2。判别：redo 栈未手术 → 首次 redo
            //    弹 U1 把 101 错挂到新 raw1（r2）；只平移不摘 → 弹出越界 U1 空写、U3 未重放；只摘不平移
            //    → U3 写到新 raw3（r4）——三种变异均在下方首个值断言处失败
            AstTable tro = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tro.addRow("r0", 0); tro.addRow("r1", 1); tro.addRow("r2", 2);
            tro.addRow("r3", 3); tro.addRow("r4", 4);
            tro.setValueAt(1, 1, Integer.valueOf(101));
            tro.setValueAt(3, 1, Integer.valueOf(103));
            tro.undo(); tro.undo();   // redo 栈 [U3, U1]（栈顶 U1）；两格回模型原值
            assert tro.canRedo() && !tro.canUndo() && Integer.valueOf(1).equals(tro.getValueAt(1, 1))
                && Integer.valueOf(3).equals(tro.getValueAt(3, 1)) : "前置③b：两单元均已 undo 入 redo 栈";
            tro.removeRows(1);   // 删 r1 → 存活序 [r0,r2,r3,r4]（旧 raw3 → 新 raw2）
            assert tro.canRedo() : "③b 存活单元 U3 仍在 redo 栈";
            tro.redo();          // 应重放平移后的 U3（U1 已随被删行整组丢弃，不得写回）
            assert Integer.valueOf(103).equals(tro.getValueAt(2, 1))
                && Integer.valueOf(2).equals(tro.getValueAt(1, 1)) && Integer.valueOf(4).equals(tro.getValueAt(3, 1))
                : "③b redo 重放 U3 落新 raw2=r3（103）；被删键单元无写回（新 raw1=r2 仍模型原值 2）、无错挂"
                + "（新 raw3=r4 仍 4）, got " + tro.getValueAt(1, 1) + "/" + tro.getValueAt(2, 1) + "/" + tro.getValueAt(3, 1);
            assert !tro.canRedo() && tro.canUndo() : "③b redo 栈恰一存活单元（被删键单元已丢弃）；重放后转回撤销栈";

            // ③c 混合多键单元整组丢弃（批次A清理③ 3.4）：③/③b 的单元均单键——单键单元
            //    「整组丢」与「逐键过滤」不可判别。本钉经粘贴造一个跨行混合单元（一次粘贴 =
            //    一个单元，键含 raw0+raw1 两行），删 raw1 后单元必须「整组」丢弃：
            //    变异「逐键过滤（只丢被删键保留存活键）」在单元数断言处即红（变异残留 1 单元）；
            //    undo 不写回为第二道（变异会把 raw0 的粘贴值撤回旧值 r0）。剪贴板不可用环境 SKIP
            //    （既有 A5 粘贴用例同款门）。
            boolean mixCb = false;
            try { mixCb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (mixCb) {
                AstTable tmix = new AstTable(new AstTableColumn[]{
                    new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
                tmix.addRow("r0", 0); tmix.addRow("r1", 1); tmix.addRow("r2", 2);
                JTable jtmix = tmix.core.getTable();
                jtmix.setSize(160, 96);
                jtmix.doLayout();
                setClipboardText("50\r\n51\r\n");   // 锚 (0,0)：单列跨 raw0/raw1 两行 → 一单元两键
                javax.swing.KeyStroke mixKs = javax.swing.KeyStroke.getKeyStroke("control V");
                javax.swing.Action mixPaste =
                    jtmix.getActionMap().get(jtmix.getInputMap(JComponent.WHEN_FOCUSED).get(mixKs));
                mixPaste.actionPerformed(new ActionEvent(jtmix, ActionEvent.ACTION_PERFORMED, "paste"));
                assert tmix.core.undoUnitCount() == 1 : "③c 前置：一次粘贴恰一撤销单元（键跨 raw0/raw1）";
                assert "50".equals(tmix.getValueAt(0, 0)) && "51".equals(tmix.getValueAt(1, 0))
                    : "③c 前置：粘贴落 raw0/raw1, got " + tmix.getValueAt(0, 0) + "/" + tmix.getValueAt(1, 0);
                tmix.removeRow(1);   // 删 r1 → 混合单元任一键命中被删行 → 整组丢弃（A4 裁定）
                assert tmix.core.undoUnitCount() == 0
                    : "③c 混合多键单元整组丢弃（逐键过滤变异会残留存活键单元, got "
                      + tmix.core.undoUnitCount() + "）";
                assert "50".equals(tmix.getValueAt(0, 0)) && "r2".equals(tmix.getValueAt(1, 0))
                    : "③c raw0 粘贴实效值原位保留；被删行覆盖层条目已摘除、未错挂到前移的 r2（新 raw1）, got "
                      + tmix.getValueAt(0, 0) + "/" + tmix.getValueAt(1, 0);
                tmix.undo();   // 空栈 no-op——逐键过滤变异下此 undo 会把 raw0 粘贴值撤回旧值 r0
                assert "50".equals(tmix.getValueAt(0, 0)) && "r2".equals(tmix.getValueAt(1, 0))
                    : "③c 混合单元已整组丢弃，undo 不得写回（raw0 保持粘贴值 50、新 raw1 仍为 r2）, got "
                      + tmix.getValueAt(0, 0) + "/" + tmix.getValueAt(1, 0);
            } else {
                System.out.println("[SKIP] ③c 混合撤销单元 selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }

            // ⑤ 树级联 + treeExpanded/父链平移：前(raw0) + 父(raw1) + 子(raw2) + 根2(raw3)
            AstTable tt = new AstTable(new AstTableModel(java.util.Arrays.asList(
                new AstTableColumn("名", 80), new AstTableColumn("值", 80))));
            AstTableModel tmr = tt.getModel();
            tmr.addRow(-1, new Object[]{"前", 0});
            int tpar = tmr.addRow(-1, new Object[]{"父", 1});
            tmr.addRow(tpar, new Object[]{"子", 2});
            tmr.addRow(-1, new Object[]{"根2", 3});
            tmr.setRowExpanded(tpar, true);
            tt.core.refresh();
            assert tt.getRowCount() == 4 : "前置⑤：父展开 4 行";
            tt.removeRow(0);   // 删「前」→ 父 1→0、子 2→1、根2 3→2
            assert tmr.rawRowCount() == 3 && tt.getRowCount() == 3 : "⑤ 行数 4→3";
            assert tmr.isTreeExpanded(0) && !tmr.isTreeExpanded(1)
                : "⑤ treeExpanded 随行平移（旧 raw1 → 新 raw0）";
            assert tmr.parentOf(1) == 0 && tmr.hasChildren(0) && !tmr.hasChildren(1)
                : "⑤ parentRaw/childRows 重建（子挂新父位）";
            tt.removeRow(0);   // 再删「父」→ 级联删「子」
            assert tmr.rawRowCount() == 1 && tt.getRowCount() == 1 : "⑤ 级联：父+子同删";
            assert !tmr.hasChildren(0) && tmr.parentOf(0) == -1 && !tmr.isTreeExpanded(0)
                : "⑤ childRows/parentRaw/展开集无悬挂";
            assert !tmr.isTreeMode() : "⑤ 树登记清空后退出树模式（激活口径重估）";
            assert "根2".equals(tt.getValueAt(0, 0)) : "⑤ 存活行数据";

            // ⑤b 多层级联（批次A清理③ 3.5）：⑤ 只覆盖两层（父→子）——「collectDescendants
            //    不递归（只收直接子）」的变异在 ⑤ 不红。本钉三层树（顶→子→孙）删顶层，
            //    三行全删：孙行存活即该钉红。
            AstTable tt3 = new AstTable(new AstTableModel(java.util.Arrays.asList(
                new AstTableColumn("名", 80), new AstTableColumn("值", 80))));
            AstTableModel tm3 = tt3.getModel();
            int top3 = tm3.addRow(-1, new Object[]{"顶", 0});
            int mid3 = tm3.addRow(top3, new Object[]{"子", 1});
            tm3.addRow(mid3, new Object[]{"孙", 2});
            tm3.setRowExpanded(top3, true);
            tm3.setRowExpanded(mid3, true);
            tt3.core.refresh();
            assert tt3.getRowCount() == 3 && tm3.rawRowCount() == 3 : "⑤b 前置：三层展开 3 行";
            tt3.removeRow(0);   // 删「顶」→ 级联删「子」「孙」（孙隔层——非递归收集漏删）
            assert tm3.rawRowCount() == 0 && tt3.getRowCount() == 0
                : "⑤b 多层级联：顶+子+孙三行全删（collectDescendants 不递归则孙行存活）";
            assert !tm3.isTreeMode() : "⑤b 树登记清空后退出树模式";

            // ⑥ C7 展开态平移 + R10 新发现层（spans/rowStatus）
            AstTable texp = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            texp.addRow("a0", 0); texp.addRow("a1", 1); texp.addRow("a2", 2);
            texp.addRow("a3", 3); texp.addRow("a4", 4);
            texp.getModel().toggleExpanded(3);
            texp.setSpan(4, 0, 2, 1);
            texp.setRowStatus(2, AstTableModel.Status.WARNING);
            texp.core.refresh();
            texp.removeRows(1);
            assert texp.getModel().isExpanded(2) && !texp.getModel().isExpanded(3)
                : "⑥ C7 展开态随行平移（旧 raw3 → 新 raw2）";
            assert texp.getModel().getSpan(3, 0)[0] == 2 && texp.getModel().getSpan(4, 0)[0] == 1
                : "⑥ span 键随行平移（旧 raw4 → 新 raw3）";
            assert texp.getModel().getRowStatus(1) == AstTableModel.Status.WARNING
                && texp.getModel().getRowStatus(2) == AstTableModel.Status.DEFAULT
                : "⑥ rowStatus 随行平移（旧 raw2 → 新 raw1）";

            // ⑦ 分页重切（平表断言——树+分页 V1 不支持）：pageSize=2 页 2 → 删 1 行 → 当前页重切
            AstTable tp = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tp.addRow("p0", 0); tp.addRow("p1", 1); tp.addRow("p2", 2);
            tp.addRow("p3", 3); tp.addRow("p4", 4);
            tp.setPageSize(2);
            tp.setPage(2);
            assert tp.getRowCount() == 2 && tp.getPageCount() == 3 : "前置⑦：页 2 两行共 3 页";
            tp.removeRows(0);
            assert tp.getModel().rawRowCount() == 4 : "⑦ 删后 4 行";
            assert tp.getPageCount() == 2 : "⑦ 总页数 3→2";
            assert tp.getRowCount() == 2 && "p3".equals(tp.getValueAt(0, 0))
                && "p4".equals(tp.getValueAt(1, 0)) : "⑦ 当前页（页 2）重切为新序 [p3,p4]";

            // ⑧ 选中清空：选 2 行 → 删 1 行 → 选择空（UI 与模型镜像同步）
            AstTable tselr = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tselr.addRow("s0", 0); tselr.addRow("s1", 1); tselr.addRow("s2", 2);
            tselr.setSelectionMode(AstTable.SELECTION_MULTIPLE);
            tselr.setSelectedRows(new int[]{0, 1});
            assert tselr.getSelectedRows().length == 2 : "前置⑧：两行选中";
            tselr.removeRows(1);
            assert tselr.getSelectedRows().length == 0 : "⑧ 删行后选择清空";
            assert tselr.getModel().getSelectedViewRows().isEmpty() : "⑧ 模型侧镜像同步清空";

            // ⑨ 越界原子性：removeRows(0, 99) → IOOBE（消息附界）且整体未动
            AstTable ta = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            ta.addRow("q0", 0); ta.addRow("q1", 1); ta.addRow("q2", 2);
            ta.setValueAt(0, 1, Integer.valueOf(9));
            boolean taThrew = false;
            String taMsg = null;
            try { ta.removeRows(0, 99); }
            catch (IndexOutOfBoundsException e) { taThrew = true; taMsg = String.valueOf(e.getMessage()); }
            assert taThrew : "⑨ 越界应抛 IndexOutOfBoundsException";
            assert taMsg != null && taMsg.contains("99") && taMsg.contains("2")
                : "⑨ IOOBE 消息附界（违规值与上界）, got " + taMsg;
            assert ta.getModel().rawRowCount() == 3 && "q0".equals(ta.getValueAt(0, 0))
                && Integer.valueOf(9).equals(ta.getValueAt(0, 1))
                && ta.core.undoUnitCount() == 1 && ta.getDirtyRows().length == 1
                : "⑨ 整体未动（数据/覆盖层/撤销栈/脏行原样）";
            // ⑩ 空数组 no-op；null IAE
            int genBefore = ta.model.viewGen;
            ta.removeRows();
            assert ta.model.viewGen == genBefore && ta.getModel().rawRowCount() == 3
                && ta.core.undoUnitCount() == 1 : "⑩ 空数组 no-op（视图代数/数据/历史不动）";
            boolean taNull = false;
            try { ta.removeRows(null); } catch (IllegalArgumentException e) { taNull = true; }
            assert taNull : "⑩ null 应抛 IllegalArgumentException";

            // R10 新发现层（Step 0 grep 超出 brief 九项）：格/行底色与墨色四层平移+摘除
            AstTable tc = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tc.addRow("c0", 0); tc.addRow("c1", 1); tc.addRow("c2", 2);
            Color cbg = new Color(0x102030), rbg = new Color(0x304050);
            Color cfg = new Color(0x506070), rfg = new Color(0x708090);
            tc.setCellBackground(2, 0, cbg);
            tc.setRowBackground(2, rbg);
            tc.setCellForeground(2, 1, cfg);
            tc.setRowForeground(2, rfg);
            tc.setCellBackground(0, 1, cbg);   // 被删行上的格色（删后应摘除）
            tc.removeRows(0);
            assert cbg.equals(tc.getCellBackground(1, 0)) : "R10 cellBgOverlay 随行平移（旧 raw2 → 新 raw1）";
            assert rbg.equals(tc.getRowBackground(1)) : "R10 rowBgOverlay 随行平移";
            assert cfg.equals(tc.getCellForeground(1, 1)) : "R10 cellFgOverlay 随行平移";
            assert rfg.equals(tc.getRowForeground(1)) : "R10 rowFgOverlay 随行平移";
            assert tc.getCellBackground(0, 1) == null : "R10 被删行格色摘除";

            tr.dispose(); tu.dispose(); tro.dispose(); tt.dispose(); texp.dispose();
            tp.dispose(); tselr.dispose(); ta.dispose(); tc.dispose();
        }

        // ---- A4 终审 I1：结构变更收口编辑会话。无排序（排序在模型侧）且无列筛选时 JDK8
        // DefaultRowSorter.sort() 早退不发 SORTED 事件，JTable 编辑器仍绑旧视图行号——事后提交串到
        // 同号新行。removeRows：stop 优先（先按正确 raw 提交，再由手术平移/摘除），stop 被拒（非法
        // 输入）→ cancel 兜底；setRows/clearRows：cancel（整换数据，提交无意义）。各场景的兜底
        // stopCellEditing 模拟用户事后按 Enter（评审探针）----
        {
            // ① 编辑存活行 b → removeRows(0)（删其前一行）：提交落 b（随手术平移到新 raw0），c 不受串写
            AstTable e1 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            e1.addRow("a", 0); e1.addRow("b", 1); e1.addRow("c", 2);
            JTable j1 = e1.core.getTable();
            assert j1.editCellAt(1, 0) : "前置①：b 行进入编辑";
            ((JTextField) j1.getEditorComponent()).setText("b改");
            e1.removeRows(0);
            boolean open1 = j1.isEditing();
            if (open1) j1.getCellEditor().stopCellEditing();   // 用户事后 Enter（未收口时此提交串行）
            assert "b改".equals(e1.getValueAt(0, 0)) && "c".equals(e1.getValueAt(1, 0))
                : "I1① 提交落 b（平移后 raw0）、c 不受串写, got " + e1.getValueAt(0, 0) + "/" + e1.getValueAt(1, 0);
            assert !open1 : "I1① removeRows 后编辑会话已收口（stop 提交）";
            assert e1.isRowDirty(0) && !e1.isRowDirty(1) && e1.canUndo() : "I1① b 的提交随行（脏/可撤销）";

            // ② 编辑被删行 a → removeRows(0)：提交按正确 raw 落 a 后随行摘除，不落邻行 b
            AstTable e2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            e2.addRow("a", 0); e2.addRow("b", 1); e2.addRow("c", 2);
            JTable j2 = e2.core.getTable();
            assert j2.editCellAt(0, 0) : "前置②：a 行进入编辑";
            ((JTextField) j2.getEditorComponent()).setText("a改");
            e2.removeRows(0);
            boolean open2 = j2.isEditing();
            if (open2) j2.getCellEditor().stopCellEditing();
            assert "b".equals(e2.getValueAt(0, 0)) && !e2.isRowDirty(0) && e2.getDirtyRows().length == 0
                : "I1② 被删行的编辑不落邻行 b, got " + e2.getValueAt(0, 0);
            assert !open2 : "I1② removeRows 后编辑会话已收口";
            assert !e2.canUndo() : "I1② 被删行提交的撤销单元随行整组丢弃";

            // ③ stop 被拒（NUMBER 非法输入）→ cancel 兜底：收口且不提交
            AstTable e3 = new AstTable(new AstTableColumn[]{ new AstTableColumn("名", 80),
                new AstTableColumn("值", 80).editor(AstTableColumn.EditorType.NUMBER)});
            e3.addRow("a", 0); e3.addRow("b", 1);
            JTable j3 = e3.core.getTable();
            assert j3.editCellAt(1, 1) : "前置③：b 行 NUMBER 列进入编辑";
            ((JTextField) j3.getEditorComponent()).setText("abc");   // JFormattedTextField：提交闸门拒绝
            e3.removeRows(0);
            assert !j3.isEditing() : "I1③ stop 被拒（非法输入）→ cancel 兜底收口";
            assert Integer.valueOf(1).equals(e3.getValueAt(0, 1)) && !e3.isRowDirty(0) && !e3.canUndo()
                : "I1③ 取消不提交（b 值仍 1）, got " + e3.getValueAt(0, 1);

            // ④ setRows（同量换数据）：cancel——旧会话提交不串到新数据同号行
            AstTable e4 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            e4.addRow("a", 0); e4.addRow("b", 1);
            JTable j4 = e4.core.getTable();
            assert j4.editCellAt(1, 0) : "前置④：b 行进入编辑";
            ((JTextField) j4.getEditorComponent()).setText("x");
            e4.setRows(java.util.Arrays.asList(new Object[]{"p", 0}, new Object[]{"q", 1}));
            boolean open4 = j4.isEditing();
            if (open4) j4.getCellEditor().stopCellEditing();
            assert "q".equals(e4.getValueAt(1, 0)) && e4.getDirtyRows().length == 0 && !e4.canUndo()
                : "I1④ setRows 后旧会话提交不串到新行 q, got " + e4.getValueAt(1, 0);
            assert !open4 : "I1④ setRows 后编辑会话已收口（cancel）";

            // ⑤ clearRows：cancel——旧会话提交不落后续新增的同号行
            AstTable e5 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            e5.addRow("a", 0); e5.addRow("b", 1);
            JTable j5 = e5.core.getTable();
            assert j5.editCellAt(1, 0) : "前置⑤：b 行进入编辑";
            ((JTextField) j5.getEditorComponent()).setText("x");
            e5.clearRows();
            boolean open5 = j5.isEditing();
            e5.addRow("p", 0); e5.addRow("q", 1);
            if (j5.isEditing()) j5.getCellEditor().stopCellEditing();
            assert "q".equals(e5.getValueAt(1, 0)) && e5.getDirtyRows().length == 0
                : "I1⑤ clearRows 后旧会话提交不落新行 q, got " + e5.getValueAt(1, 0);
            assert !open5 : "I1⑤ clearRows 后编辑会话已收口（cancel）";

            e1.dispose(); e2.dispose(); e3.dispose(); e4.dispose(); e5.dispose();
        }

        // ---- 批次A清理① 1.1：排序/翻页收口编辑会话（stop 优先）——A4 I1 的排序/翻页延伸。
        // 模型侧排序（无 SORTED 事件）与分页切片（整体换 view）均不重定位不取消 JTable 编辑器，
        // 事后 Enter 绑旧视图行号串到同号新行（b 的编辑落换位后的同号行）。入口 stop 收口后
        // 提交按正确 raw 落格，随后随排序/翻页自然保持（raw 键在排序/翻页下稳定，用户数据不丢）。
        // 兜底 stopCellEditing 模拟用户事后按 Enter（未收口时此提交串行）----
        {
            // ① 编辑 b 行 → setSort 视图换位 → 事后 Enter：提交落 b（排序后视图行 2）非同号行 a
            AstTable s1 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            s1.addRow("a", 1); s1.addRow("b", 2); s1.addRow("c", 0);
            JTable js1 = s1.core.getTable();
            assert js1.editCellAt(1, 0) : "1.1① 前置：b 行进入编辑";
            ((JTextField) js1.getEditorComponent()).setText("b改");
            s1.setSort(1, AstTableModel.SortDir.ASC);   // 视图换位 c/a/b，视图行 1 换人为 a
            boolean s1Open = js1.isEditing();
            if (s1Open) js1.getCellEditor().stopCellEditing();   // 用户事后 Enter（未收口时串到视图行 1 = a）
            assert "c".equals(s1.getValueAt(0, 0)) && "a".equals(s1.getValueAt(1, 0))
                && "b改".equals(s1.getValueAt(2, 0))
                : "1.1① 排序提交落 b（ASC 视图行 2）、a 不受串写, got "
                + s1.getValueAt(0, 0) + "/" + s1.getValueAt(1, 0) + "/" + s1.getValueAt(2, 0);
            assert !s1Open : "1.1① setSort 后编辑会话已收口（stop 提交）";
            assert s1.isRowDirty(2) && !s1.isRowDirty(1) : "1.1① b 的提交随行（脏在视图行 2 非 1）";

            // ② 编辑 b 行 → setPage 翻页 → 事后 Enter：提交落 b（翻页前页外）非新页同号行 d
            AstTable s2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            s2.addRow("a", 0); s2.addRow("b", 1); s2.addRow("c", 2); s2.addRow("d", 3);
            s2.setPageSize(2);   // 页 1 = a/b
            JTable js2 = s2.core.getTable();
            assert js2.editCellAt(1, 0) : "1.1② 前置：b 行进入编辑";
            ((JTextField) js2.getEditorComponent()).setText("b改");
            s2.setPage(2);   // 页 2 = c/d，视图行 1 换人为 d
            boolean s2Open = js2.isEditing();
            if (s2Open) js2.getCellEditor().stopCellEditing();   // 未收口时串到新页视图行 1 = d
            assert "c".equals(s2.getValueAt(0, 0)) && "d".equals(s2.getValueAt(1, 0))
                : "1.1② 新页同号行 d 不受串写, got " + s2.getValueAt(0, 0) + "/" + s2.getValueAt(1, 0);
            assert !s2Open : "1.1② setPage 后编辑会话已收口（stop 提交）";
            s2.setPage(1);   // 回页 1 验证提交随 b 保持（raw 键翻页下稳定）
            assert "b改".equals(s2.getValueAt(1, 0)) && s2.isRowDirty(1)
                : "1.1② 翻页提交落 b（回页后视图行 1）, got " + s2.getValueAt(1, 0);

            s1.dispose(); s2.dispose();
        }

        // ---- 批次A清理 Wave2 A 组：表头点击排序 / setPageSize / setFilter(+clearFilter) 收口。
        // 表头点击走内核 mousePressed→core.setSort（内核直达路径，门面 setSort 的收口盖不到）；
        // setPageSize 整切分页（页钳制后同号视图行换人）；setFilter 可能滤隐藏被编辑行（先提交保
        // 数据不丢）。表头侧为合成 MOUSE_PRESSED 于表头区（1/4 处避开右侧漏斗带 [w-40,w-12]），
        // sortApplyCount 断言保证真触达（未命中排序区则前置失败而非静默通过）。
        // 兜底 stopCellEditing 模拟用户事后按 Enter（未收口时此提交串行）----
        {
            // ① 编辑 b 行 → 合成点击表头「值」列（可排序）→ 事后 Enter：提交落 b（排序后视图行 2）非同号行 a
            AstTable w1 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80),
                new AstTableColumn("值", 80, AstTable.Align.LEFT, true, AstTableColumn.Fixed.NONE, null)});
            w1.addRow("a", 1); w1.addRow("b", 2); w1.addRow("c", 0);
            JTable jw1 = w1.core.getTable();
            assert jw1.editCellAt(1, 0) : "A① 前置：b 行进入编辑";
            ((JTextField) jw1.getEditorComponent()).setText("b改");
            javax.swing.table.JTableHeader hw1 = jw1.getTableHeader();
            hw1.setSize(hw1.getPreferredSize());   // 离屏无布局：表头 0 高时 BasicTableHeaderUI 判全部
            hw1.doLayout();                        // 点击为 resize 边界带（resizingColumn 置位被守卫早退）——
            java.awt.Rectangle hw1r = hw1.getHeaderRect(1);   // 「值」列表头（先铺出真实高）
            hw1.dispatchEvent(new MouseEvent(hw1, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK, hw1r.x + hw1r.width / 4, hw1r.y + hw1r.height / 2, 1, false));
            assert w1.core.sortApplyCount == 1
                : "A① 前置：合成点击触达 core.setSort（表头→setSort 汇入），got " + w1.core.sortApplyCount;
            boolean w1Open = jw1.isEditing();
            if (w1Open) jw1.getCellEditor().stopCellEditing();   // 用户事后 Enter（未收口时串到换位后同号行 a）
            assert "c".equals(w1.getValueAt(0, 0)) && "a".equals(w1.getValueAt(1, 0))
                && "b改".equals(w1.getValueAt(2, 0))
                : "A① 表头点击排序提交落 b（ASC 视图行 2）、a 不受串写, got "
                + w1.getValueAt(0, 0) + "/" + w1.getValueAt(1, 0) + "/" + w1.getValueAt(2, 0);
            assert !w1Open : "A① 表头点击排序后编辑会话已收口（stop 提交）";
            assert w1.isRowDirty(2) && !w1.isRowDirty(1) : "A① b 的提交随行（脏在视图行 2 非 1）";

            // ② 编辑页 2 的 d 行 → setPageSize(4)（页钳制回页 1，同号视图行换人为 b）→ 事后 Enter：提交落 d 非 b
            AstTable w2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            w2.addRow("a", 0); w2.addRow("b", 1); w2.addRow("c", 2); w2.addRow("d", 3);
            w2.setPageSize(2);   // 页 1 = a/b
            w2.setPage(2);       // 页 2 = c/d
            JTable jw2 = w2.core.getTable();
            assert jw2.editCellAt(1, 0) : "A② 前置：d 行进入编辑";
            ((JTextField) jw2.getEditorComponent()).setText("d改");
            w2.setPageSize(4);   // 单页全量：页钳制回页 1，视图行 1 换人为 b
            boolean w2Open = jw2.isEditing();
            if (w2Open) jw2.getCellEditor().stopCellEditing();   // 未收口时串到全量视图行 1 = b
            assert "a".equals(w2.getValueAt(0, 0)) && "b".equals(w2.getValueAt(1, 0))
                && "c".equals(w2.getValueAt(2, 0)) && "d改".equals(w2.getValueAt(3, 0))
                : "A② setPageSize 提交落 d（全量视图行 3）、b 不受串写, got "
                + w2.getValueAt(0, 0) + "/" + w2.getValueAt(1, 0) + "/"
                + w2.getValueAt(2, 0) + "/" + w2.getValueAt(3, 0);
            assert !w2Open : "A② setPageSize 后编辑会话已收口（stop 提交）";
            assert w2.isRowDirty(3) && !w2.isRowDirty(1) : "A② d 的提交随行（脏在视图行 3 非 1）";

            // ③ 编辑 b 行 → setFilter 滤隐藏 b：会话先收口（隐藏前落格）——编辑值在、undo 可回；
            //    随后编辑 a 行 → clearFilter：同样先收口（提交落 a 随全量恢复保持）
            AstTable w3 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            w3.addRow("a", 0); w3.addRow("b", 1); w3.addRow("c", 2);
            JTable jw3 = w3.core.getTable();
            assert jw3.editCellAt(1, 0) : "A③ 前置：b 行进入编辑";
            ((JTextField) jw3.getEditorComponent()).setText("b改");
            w3.setFilter(0, "a");   // 仅 a 可见——被编辑行 b 被滤隐藏
            assert !jw3.isEditing() : "A③ setFilter 后编辑会话已收口（stop 提交——行被隐藏前落格）";
            assert w3.getRowCount() == 1 && "a".equals(w3.getValueAt(0, 0))
                : "A③ 过滤生效仅 a 可见, got " + w3.getRowCount() + " 行/" + w3.getValueAt(0, 0);
            w3.clearFilter();   // b 回视图——编辑值已随行提交，数据不丢
            assert "b改".equals(w3.getValueAt(1, 0)) && w3.isRowDirty(1) && w3.canUndo()
                : "A③ 被滤隐藏行的编辑值不丢（提交在、脏、undo 可回）, got " + w3.getValueAt(1, 0);
            assert jw3.editCellAt(0, 0) : "A③ 前置：a 行进入编辑";
            ((JTextField) jw3.getEditorComponent()).setText("a改");
            w3.clearFilter();   // 无筛选时同样先收口（clearFilter 独立入口）
            boolean w3Open = jw3.isEditing();
            if (w3Open) jw3.getCellEditor().stopCellEditing();
            assert !w3Open : "A③ clearFilter 后编辑会话已收口（stop 提交）";
            assert "a改".equals(w3.getValueAt(0, 0)) && "b改".equals(w3.getValueAt(1, 0))
                && "c".equals(w3.getValueAt(2, 0))
                : "A③ clearFilter 提交落 a、两次提交值均在, got "
                + w3.getValueAt(0, 0) + "/" + w3.getValueAt(1, 0) + "/" + w3.getValueAt(2, 0);

            // ④ 复审 I1：编辑 b 行 → 表头漏斗（内核直达 setFilter 路径）滤掉 b → 确定 →
            //    编辑值不丢（提交在、行脏）+ undo/redo 真回放（Minor1）。驱动范式 = 内核
            //    selfCheck P1-C③⑶：press 点漏斗带（图标中心 w−26）→ filterInput.setText → 确定 doClick
            AstTable w4 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80, true), new AstTableColumn("值", 80)});
            w4.addRow("a", 0); w4.addRow("b", 1); w4.addRow("c", 2);
            JTable jw4 = w4.core.getTable();
            assert jw4.editCellAt(1, 0) : "A④ 前置：b 行进入编辑";
            ((JTextField) jw4.getEditorComponent()).setText("b改");
            javax.swing.table.JTableHeader hw4 = jw4.getTableHeader();
            hw4.setSize(hw4.getPreferredSize());   // 离屏铺真实高（同 A①：0 高表头一切点击被判 resize 带）
            hw4.doLayout();
            java.awt.Rectangle hw4r = hw4.getHeaderRect(0);   // 「名」列漏斗带
            int fx4 = hw4r.x + hw4r.width - 26, fy4 = hw4r.y + hw4r.height / 2;   // w−26 = 图标中心 ∈ [w−40,w−12]
            int fmods4 = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;   // 新旧位并集（内核 press 同口径）
            hw4.dispatchEvent(new MouseEvent(hw4, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), fmods4, fx4, fy4, 1, false));
            hw4.dispatchEvent(new MouseEvent(hw4, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis() + 10, fmods4, fx4, fy4, 1, false));
            hw4.dispatchEvent(new MouseEvent(hw4, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis() + 10, fmods4, fx4, fy4, 1, false));
            assert w4.core.filterPopover != null && w4.core.filterPopover.isOpen()
                : "A④ 前置：漏斗命中打开筛选面板";
            assert jw4.isEditing() : "A④ 前置：失焦不开 terminateEditOnFocusLost（全库零设置）——弹层期编辑会话仍在";
            w4.core.filterInput.setText("a");   // 仅 a 可见——滤隐藏被编辑行 b
            java.awt.Container fbtns4 = (java.awt.Container) w4.core.filterPopover.getBody().getComponent(1);
            ((AstButton) fbtns4.getComponent(1)).doClick();   // 按钮行按构造序 = [清除, 确定]
            assert w4.core.filterPopover == null : "A④ 确定后面板关闭";
            assert !jw4.isEditing() : "A④ 漏斗确定（内核直达 setFilter）后编辑会话已收口（stop 提交）";
            assert jw4.getRowCount() == 1 && "a".equals(jw4.getValueAt(0, 0))
                : "A④ 漏斗过滤生效（内核视图仅 a 可见——门面数据视图不计漏斗，A4 终审 I2 口径）, got "
                + jw4.getRowCount() + " 行/" + jw4.getValueAt(0, 0);
            w4.clearFilter();   // b 回视图——漏斗路径的编辑值同样不丢
            assert "b改".equals(w4.getValueAt(1, 0)) && w4.isRowDirty(1)
                : "A④ 被滤隐藏行的编辑值不丢（提交在、行脏）, got " + w4.getValueAt(1, 0);
            w4.undo();
            assert "b".equals(w4.getValueAt(1, 0)) && !w4.isRowDirty(1) : "A④ undo 真回放还原 b";
            w4.redo();
            assert "b改".equals(w4.getValueAt(1, 0)) && w4.isRowDirty(1) : "A④ redo 恢复 b改（行脏）";

            w1.dispose(); w2.dispose(); w3.dispose(); w4.dispose();
        }

        // ---- 批次A清理 Wave3 ①：opt-in 收口组——展开箭头（C7/树）两路 / 拖拽重排 / 排序下
        // addRow·addRows + setSort leafCol 先校验。前四路是 Wave2「八路径」之外的结构变更面：
        // 展开插详情/子行、拖拽 moveRow 平移、排序下新行入排序位——均让编辑器绑定的旧视图行号
        // 「换人」（未收口时事后 Enter 串到同号新行或提交落详情行被守卫丢弃）。收口统一 stop
        // 优先（提交按当前正确 raw 落格、随行平移/换位保持），被拒则 cancel；拖拽钉用非法
        // NUMBER 输入（press 期 BasicTableUI 的 stop 已被拒、事件被 UI 早退——内核手势候选
        // 先于 UI 记录故仍激活，落位时收口兜底）。⑤ 非法 leafCol：IOOBE 且编辑会话不动（先
        // 校验后收口——setFilter/removeRows 先例）。兜底 stopCellEditing 模拟用户事后按
        // Enter（未收口时此提交串行/丢失）----
        {
            // ① C7 展开箭头：编辑 b 行 → 点行 0 chevron（MOUSE_PRESSED 在内核管线被吞——
            //    BasicTableUI 不可达，编辑会话不经 UI 收口）→ 详情行插入置换视图行 1 → 事后
            //    Enter：未收口时提交落点是详情行（commitEdit 守卫丢弃——编辑值静默丢失）
            AstTable x1 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x1.setRowExpandText(r -> "详情#" + r);
            x1.addRow("a", 1); x1.addRow("b", 2); x1.addRow("c", 3);
            JTable jx1 = x1.core.getTable();
            jx1.setSize(200, 3 * x1.getRowHeight());
            jx1.doLayout();
            assert jx1.editCellAt(1, 0) : "① 前置：b 行进入编辑";
            ((JTextField) jx1.getEditorComponent()).setText("b改");
            jx1.dispatchEvent(new MouseEvent(jx1, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK, 5, x1.getRowHeight() / 2, 1, false));
            assert x1.getModel().isExpanded(0) : "① 前置：chevron 命中展开（点击真触达 toggle 路径）";
            boolean x1Open = jx1.isEditing();
            if (x1Open) jx1.getCellEditor().stopCellEditing();   // 用户事后 Enter（未收口时提交落详情行被丢弃）
            assert "b改".equals(x1.getValueAt(1, 0))
                : "① 展开箭头收口：提交落 b（数据视图行 1）不丢失, got " + x1.getValueAt(1, 0);
            assert !x1Open : "① 展开后编辑会话已收口（stop 提交）";
            assert x1.isRowDirty(1) && x1.getDirtyRows().length == 1 : "① b 的提交随行（脏在数据视图行 1）";

            // ② 树形展开箭头：编辑 根2 行 → 点 父 行 chevron → 子行插入置换视图行 1 → 事后
            //    Enter：未收口时串写到同号新行 子
            AstTable x2 = new AstTable(new AstTableModel(java.util.Arrays.asList(
                new AstTableColumn("名", 80), new AstTableColumn("值", 80))));
            AstTableModel x2m = x2.getModel();
            int x2p = x2m.addRow(-1, new Object[]{"父", 0});
            x2m.addRow(x2p, new Object[]{"子", 1});
            x2m.addRow(-1, new Object[]{"根2", 2});
            x2.core.refresh();
            JTable jx2 = x2.core.getTable();
            jx2.setSize(200, 3 * x2.getRowHeight());
            jx2.doLayout();
            assert jx2.editCellAt(1, 0) : "② 前置：根2 行进入编辑";
            ((JTextField) jx2.getEditorComponent()).setText("根2改");
            jx2.dispatchEvent(new MouseEvent(jx2, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK, 5, x2.getRowHeight() / 2, 1, false));
            assert x2m.isTreeExpanded(x2p) : "② 前置：树 chevron 命中展开";
            boolean x2Open = jx2.isEditing();
            if (x2Open) jx2.getCellEditor().stopCellEditing();   // 未收口时串到换位后视图行 1 = 子
            assert "父".equals(x2.getValueAt(0, 0)) && "子".equals(x2.getValueAt(1, 0))
                && "根2改".equals(x2.getValueAt(2, 0))
                : "② 树展开收口：提交落 根2（视图行 2）、子 不受串写, got "
                + x2.getValueAt(0, 0) + "/" + x2.getValueAt(1, 0) + "/" + x2.getValueAt(2, 0);
            assert !x2Open : "② 树展开后编辑会话已收口（stop 提交）";
            assert x2.isRowDirty(2) && !x2.isRowDirty(1) : "② 根2 的提交随行（脏在视图行 2 非 1）";

            // ③ 拖拽重排：编辑 b 行 NUMBER 列输入非法值 → 拖 b（raw1）到底部（落位 raw2）→
            //    收口 stop 被拒 → cancel 兜底：会话关、b 值不动（未收口时会话随行换人悬挂）
            AstTable x3 = new AstTable(new AstTableColumn[]{ new AstTableColumn("名", 80),
                new AstTableColumn("值", 80).editor(AstTableColumn.EditorType.NUMBER)});
            x3.addRow("a", 1); x3.addRow("b", 2); x3.addRow("c", 3);
            x3.setDragSortable(true);
            final int[] x3cb = {0, -1, -1};
            x3.addRowDragListener(new RowDragListener() {
                /** 自检探针：拖拽回调计数与最近一次参数。 */
                @Override public void onRowDragged(int fromRaw, int toRaw) {
                    x3cb[0]++; x3cb[1] = fromRaw; x3cb[2] = toRaw;
                }
            });
            JTable jx3 = x3.core.getTable();
            int x3rh = x3.getRowHeight();
            jx3.setSize(200, 3 * x3rh);
            jx3.doLayout();
            assert jx3.editCellAt(1, 1) : "③ 前置：b 行 NUMBER 列进入编辑";
            ((JTextField) jx3.getEditorComponent()).setText("abc");   // JFormattedTextField：提交闸门拒绝
            dragGesture(jx3, InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK,
                30, x3rh + x3rh / 2, 30, 2 * x3rh + x3rh / 2);   // b 拖到 c 之后（回调 (1,2)）
            assert x3cb[0] == 1 && x3cb[1] == 1 && x3cb[2] == 2
                : "③ 前置：拖拽落位真触达（回调 (1,2)）, got " + x3cb[0] + " 次 (" + x3cb[1] + "," + x3cb[2] + ")";
            assert !jx3.isEditing() : "③ 拖拽重排后编辑会话已收口（stop 被拒 → cancel 兜底）";
            assert "a".equals(x3.getValueAt(0, 0)) && "c".equals(x3.getValueAt(1, 0))
                && "b".equals(x3.getValueAt(2, 0))
                : "③ 重排后视图 [a,c,b], got "
                + x3.getValueAt(0, 0) + "/" + x3.getValueAt(1, 0) + "/" + x3.getValueAt(2, 0);
            assert Integer.valueOf(2).equals(x3.getValueAt(2, 1)) && x3.getDirtyRows().length == 0 && !x3.canUndo()
                : "③ 取消不提交（b 值仍 2、不脏、无撤销单元）";

            // ④ 排序下 addRow：编辑 b 行（排序视图行 2）→ addRow("d",-1)（新行值最小入排序
            //    首位——视图行 2 换人为 a）→ 事后 Enter：未收口时串写到换位后同号行 a
            AstTable x4 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x4.addRow("a", 1); x4.addRow("b", 2); x4.addRow("c", 0);
            x4.setSort(1, AstTableModel.SortDir.ASC);   // 视图 c/a/b（值 0/1/2）
            JTable jx4 = x4.core.getTable();
            assert jx4.editCellAt(2, 0) : "④ 前置：排序视图行 2（b）进入编辑";
            ((JTextField) jx4.getEditorComponent()).setText("b改");
            x4.addRow("d", -1);   // d 值 -1 入排序首位：视图 d/c/a/b
            boolean x4Open = jx4.isEditing();
            if (x4Open) jx4.getCellEditor().stopCellEditing();   // 未收口时串到视图行 2 = a
            assert "d".equals(x4.getValueAt(0, 0)) && "c".equals(x4.getValueAt(1, 0))
                && "a".equals(x4.getValueAt(2, 0)) && "b改".equals(x4.getValueAt(3, 0))
                : "④ 排序下 addRow 提交落 b（视图行 3）、a 不受串写, got "
                + x4.getValueAt(0, 0) + "/" + x4.getValueAt(1, 0) + "/"
                + x4.getValueAt(2, 0) + "/" + x4.getValueAt(3, 0);
            assert !x4Open : "④ addRow 后编辑会话已收口（stop 提交）";
            assert x4.isRowDirty(3) && !x4.isRowDirty(2) : "④ b 的提交随行（脏在视图行 3 非 2）";

            // ④b 排序下 addRows：同 ④（批量口同款收口——新行入排序位同样置换视图行号）
            AstTable x5 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x5.addRow("a", 1); x5.addRow("b", 2); x5.addRow("c", 0);
            x5.setSort(1, AstTableModel.SortDir.ASC);   // 视图 c/a/b
            JTable jx5 = x5.core.getTable();
            assert jx5.editCellAt(2, 0) : "④b 前置：排序视图行 2（b）进入编辑";
            ((JTextField) jx5.getEditorComponent()).setText("b改");
            x5.addRows(java.util.Collections.singletonList(new Object[]{"d", -1}));   // 视图 d/c/a/b
            boolean x5Open = jx5.isEditing();
            if (x5Open) jx5.getCellEditor().stopCellEditing();   // 未收口时串到视图行 2 = a
            assert "d".equals(x5.getValueAt(0, 0)) && "c".equals(x5.getValueAt(1, 0))
                && "a".equals(x5.getValueAt(2, 0)) && "b改".equals(x5.getValueAt(3, 0))
                : "④b 排序下 addRows 提交落 b（视图行 3）、a 不受串写, got "
                + x5.getValueAt(0, 0) + "/" + x5.getValueAt(1, 0) + "/"
                + x5.getValueAt(2, 0) + "/" + x5.getValueAt(3, 0);
            assert !x5Open : "④b addRows 后编辑会话已收口（stop 提交）";
            assert x5.isRowDirty(3) && !x5.isRowDirty(2) : "④b b 的提交随行（脏在视图行 3 非 2）";

            // ⑤ setSort leafCol 先校验（Wave3 ① 1.4）：编辑中越界 leafCol → IOOBE 且编辑会话
            //    不动（原校验在 src.sort 内——收口后，非法调用会先提交再抛）
            AstTable x6 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x6.addRow("a", 0); x6.addRow("b", 1);
            JTable jx6 = x6.core.getTable();
            assert jx6.editCellAt(1, 0) : "⑤ 前置：b 行进入编辑";
            ((JTextField) jx6.getEditorComponent()).setText("b改");
            boolean x6Threw = false;
            try { x6.setSort(5, AstTableModel.SortDir.ASC); }
            catch (IndexOutOfBoundsException e) { x6Threw = true; }
            assert x6Threw : "⑤ 越界 leafCol 抛 IndexOutOfBoundsException";
            assert jx6.isEditing() : "⑤ 非法参数不动编辑会话（编辑器仍开——先校验后收口）";
            assert "b".equals(x6.getValueAt(1, 0)) && x6.getDirtyRows().length == 0
                : "⑤ 未提交（值不动、不脏）, got " + x6.getValueAt(1, 0);
            assert x6.core.sortApplyCount == 0 : "⑤ 排序未生效";
            jx6.getCellEditor().cancelCellEditing();   // 收尾：取消悬挂会话

            // ⑥ I1 重入钉（无排序态）：CellEditListener 回调内 addRow——JDK editingStopped
            //    内 setValueAt（提交→回调）先于 removeEditor（isEditing 仍 true），未防再入时
            //    closeEditSession→stopCellEditing→editingStopped 再入：重复提交 + 无限递归
            //    （StackOverflowError 亦算红）。修复 = CoreTable.editingStopped 置 stoppingEdit
            //    标志（finally 清），closeEditSession 见标志即 return（提交已落、removeEditor 紧随）
            AstTable x7 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x7.addRow("a", 1); x7.addRow("b", 2);
            JTable jx7 = x7.core.getTable();
            x7.addCellEditListener(new AstTableCore.CellEditListener() {
                /** 自检探针：提交回调内追加一行（I1 再入路径）。 */
                @Override public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                    x7.addRow("新", 9);
                }
            });
            assert jx7.editCellAt(1, 0) : "⑥ 前置：b 行进入编辑";
            ((JTextField) jx7.getEditorComponent()).setText("b改");
            jx7.getCellEditor().stopCellEditing();   // 模拟 Enter（未防再入时此处递归崩溃）
            assert !jx7.isEditing() : "⑥ 会话正常收束（removeEditor 紧随回调）";
            assert x7.getRowCount() == 3 : "⑥ 恰追加一行（再入会重复追加）, got " + x7.getRowCount();
            assert "b改".equals(x7.getValueAt(1, 0)) && "新".equals(x7.getValueAt(2, 0))
                : "⑥ 提交落 b、追加行在尾, got " + x7.getValueAt(1, 0) + "/" + x7.getValueAt(2, 0);
            assert x7.core.undoUnitCount() == 1 && x7.isRowDirty(1)
                : "⑥ 提交恰一次（一个撤销单元、b 脏）, got " + x7.core.undoUnitCount();

            // ⑥b I1 重入钉（排序态）：排序激活时回调内 addRow——新行入排序位，收口早退后
            //    提交仍恰一次、追加仍恰一行（编辑器此刻仍挂旧视图行，removeEditor 收尾清）
            AstTable x8 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x8.addRow("a", 1); x8.addRow("b", 2);
            x8.setSort(1, AstTableModel.SortDir.ASC);   // 视图 a/b
            JTable jx8 = x8.core.getTable();
            x8.addCellEditListener(new AstTableCore.CellEditListener() {
                /** 自检探针：提交回调内追加一行（排序态，值最小入首位）。 */
                @Override public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                    x8.addRow("新", 0);
                }
            });
            assert jx8.editCellAt(1, 0) : "⑥b 前置：排序视图行 1（b）进入编辑";
            ((JTextField) jx8.getEditorComponent()).setText("b改");
            jx8.getCellEditor().stopCellEditing();   // 未防再入时同款递归崩溃
            assert !jx8.isEditing() : "⑥b 会话正常收束";
            assert x8.getRowCount() == 3 : "⑥b 恰追加一行, got " + x8.getRowCount();
            assert "新".equals(x8.getValueAt(0, 0)) && "a".equals(x8.getValueAt(1, 0))
                && "b改".equals(x8.getValueAt(2, 0))
                : "⑥b 新行入排序首位、提交落 b, got "
                + x8.getValueAt(0, 0) + "/" + x8.getValueAt(1, 0) + "/" + x8.getValueAt(2, 0);
            assert x8.core.undoUnitCount() == 1 && x8.isRowDirty(2)
                : "⑥b 提交恰一次（脏在 b 现位视图行 2）, got " + x8.core.undoUnitCount();

            // ⑦ I2.4 无排序态钉：编辑 b → addRow 尾部追加（视图行号不置换——收口非串行
            //    必需，但为申报的行为变化：无条件收口，提交落原行、会话收束）
            AstTable x9 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x9.addRow("a", 1); x9.addRow("b", 2); x9.addRow("c", 3);
            JTable jx9 = x9.core.getTable();
            assert jx9.editCellAt(1, 0) : "⑦ 前置：b 行进入编辑";
            ((JTextField) jx9.getEditorComponent()).setText("b改");
            x9.addRow("d", 4);   // 无排序尾部追加——收口照走（行为变化申报）
            boolean x9Open = jx9.isEditing();
            if (x9Open) jx9.getCellEditor().stopCellEditing();
            assert !x9Open : "⑦ 无排序 addRow 同样收口（申报的行为变化——提交或取消进行中编辑）";
            assert x9.getRowCount() == 4 && "b改".equals(x9.getValueAt(1, 0)) && x9.isRowDirty(1)
                && "d".equals(x9.getValueAt(3, 0))
                : "⑦ 提交落原行 b、尾部追加 d, got " + x9.getValueAt(1, 0) + "/" + x9.getValueAt(3, 0);

            // ⑦b I2.2：addRows 空列表 no-op（对齐 removeRows 空集先例——不结构变更不收口）
            assert jx9.editCellAt(0, 0) : "⑦b 前置：a 行进入编辑";
            ((JTextField) jx9.getEditorComponent()).setText("a改");
            x9.addRows(java.util.Collections.emptyList());
            assert jx9.isEditing() : "⑦b 空列表不动编辑会话";
            assert x9.getRowCount() == 4 : "⑦b 行数不变, got " + x9.getRowCount();

            // ⑦c M1：非法参数不动编辑会话（先校验后收口——与 setSort 1.4/展开箭头同口径）
            boolean x9Threw = false;
            try { x9.addRow("单元素"); }   // arity 1 ≠ 叶子列数 2
            catch (IllegalArgumentException e) { x9Threw = true; }
            assert x9Threw : "⑦c 非法 arity 抛 IllegalArgumentException";
            assert jx9.isEditing() : "⑦c 非法参数不动编辑会话（先校验后收口）";
            boolean x9Threw2 = false;
            try { x9.addRows(java.util.Arrays.asList(new Object[]{"x"}, new Object[]{"y", 1})); }
            catch (IllegalArgumentException e) { x9Threw2 = true; }
            assert x9Threw2 && jx9.isEditing() : "⑦c addRows 批内非法同样先抛不动会话";
            jx9.getCellEditor().cancelCellEditing();   // 收尾：取消悬挂会话

            // ⑧ setPageSize 树模式 IAE 不动编辑会话（Wave3 ③ 3.3 评审 Minor6，Wave2 留白）：
            //    编辑中经模型登记树形行（切树模式，不经门面收口）→ setPageSize → IAE 且
            //    会话不动（checkPagingAllowed 守卫先校验后收口保序——门面复用模型口径后不回退）
            AstTable x10 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            x10.addRow("a", 0); x10.addRow("b", 1);
            int x10Root = x10.getModel().addRow(-1, new Object[]{"父", 2});
            x10.getModel().addRow(x10Root, new Object[]{"子", 3});   // 树形登记（parentRaw>=0）→ isTreeMode
            x10.core.refresh();
            assert x10.getModel().isTreeMode() : "⑧ 前置：树模式生效";
            JTable jx10 = x10.core.getTable();
            assert jx10.editCellAt(1, 0) : "⑧ 前置：b 行进入编辑";
            ((JTextField) jx10.getEditorComponent()).setText("b改");
            boolean x10Threw = false;
            try { x10.setPageSize(5); }
            catch (IllegalArgumentException e) { x10Threw = true; }
            assert x10Threw : "⑧ 树模式 setPageSize 抛 IllegalArgumentException";
            assert jx10.isEditing() : "⑧ 树模式 IAE 不动编辑会话（编辑器仍开——守卫先校验后收口）";
            assert "b".equals(x10.getValueAt(1, 0)) && x10.getDirtyRows().length == 0
                    : "⑧ 未提交（值不动、不脏）, got " + x10.getValueAt(1, 0);
            assert x10.getPageSize() == 0 : "⑧ 分页未开启（IAE 前状态原样）";
            jx10.getCellEditor().cancelCellEditing();   // 收尾：取消悬挂会话

            x1.dispose(); x2.dispose(); x3.dispose(); x4.dispose(); x5.dispose();
            x6.dispose(); x7.dispose(); x8.dispose(); x9.dispose(); x10.dispose();
        }

        // ---- 批次A清理 Wave4 B1：setColumnVisible 列收口。JDK JTable 的 columnRemoved/
        // columnAdded（隐藏/恢复列必经）内自 removeEditor——进行中的编辑被静默丢弃
        //（编辑值蒸发：不落格、不标脏、不入撤销栈）。门面收口后 stop 优先提交落原 raw 行
        //（与行收口同语义），被拒则取消；先校验后收口（null/未知标题 IAE 不动编辑会话——
        // Wave3 ① M1 先例）；幂等 no-op 不收口（不结构变更——addRows 空集先例）----
        {
            // ① 编辑 b 行「值」列 → 隐藏前置列「名」（columnRemoved；视图列号左移）→
            //    提交落 b：值在、行脏、可撤销（未收口时 removeEditor 收走会话——2改蒸发）
            AstTable y1 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            y1.addRow("a", "1"); y1.addRow("b", "2"); y1.addRow("c", "3");
            JTable jy1 = y1.core.getTable();
            assert jy1.editCellAt(1, 1) : "B1① 前置：b 行「值」列进入编辑";
            ((JTextField) jy1.getEditorComponent()).setText("2改");
            y1.setColumnVisible("名", false);
            assert !jy1.isEditing() : "B1① 隐藏列后编辑会话已收口";
            assert "2改".equals(y1.getValueAt(1, 1)) && y1.isRowDirty(1) && y1.canUndo()
                : "B1① 隐藏前置列：提交落 b（编辑值不蒸发）, got " + y1.getValueAt(1, 1);
            y1.setColumnVisible("名", true);
            // T2 评审 Minor2：原 y1.getColumnCount() 恒叶子数（门面叶子口径）断言空转——
            // 改内表视图口径（JTable 视图列数 + 门面可见性读）
            assert "2改".equals(y1.getValueAt(1, 1)) && jy1.getColumnCount() == 2
                    && y1.isColumnVisible("名")
                : "B1① 恢复列后视图两列、值仍在";

            // ② 编辑「值」列 → 隐藏被编辑列自身：提交先落格、列暂离视图（数据/编辑覆盖层
            //    不动）→ 恢复后编辑值在（「数据不丢」的列版钉）
            AstTable y2 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            y2.addRow("a", "1"); y2.addRow("b", "2");
            JTable jy2 = y2.core.getTable();
            assert jy2.editCellAt(1, 1) : "B1② 前置：b 行「值」列进入编辑";
            ((JTextField) jy2.getEditorComponent()).setText("2改");
            y2.setColumnVisible("值", false);
            assert !jy2.isEditing() : "B1② 隐藏被编辑列后编辑会话已收口";
            assert "2改".equals(y2.getValueAt(1, 1)) && y2.isRowDirty(1)
                : "B1② 提交先落格（叶子口径仍可读）, got " + y2.getValueAt(1, 1);
            y2.setColumnVisible("值", true);
            assert "2改".equals(y2.getValueAt(1, 1)) && y2.isColumnVisible("值")
                : "B1② 恢复后编辑值仍在";

            // ③ 编辑 b 行 → 恢复此前隐藏的列（addColumn+moveColumn：columnAdded 同样自
            //    removeEditor、columnMoved 自 stop/cancel——双路径同样蒸发）→ 提交落 b
            AstTable y3 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            y3.addRow("a", "1"); y3.addRow("b", "2"); y3.addRow("c", "3");
            y3.setColumnVisible("名", false);   // 前置：名 已隐藏（此步无编辑在身）
            JTable jy3 = y3.core.getTable();
            assert jy3.editCellAt(1, 0) : "B1③ 前置：b 行（值 = 现视图列 0）进入编辑";
            ((JTextField) jy3.getEditorComponent()).setText("2改");
            y3.setColumnVisible("名", true);   // 恢复：columnAdded + columnMoved
            assert !jy3.isEditing() : "B1③ 恢复列后编辑会话已收口（stop 提交）";
            assert "a".equals(y3.getValueAt(0, 0)) && "2改".equals(y3.getValueAt(1, 1))
                && y3.isRowDirty(1)
                : "B1③ 恢复列：提交落 b（值列）、a 不受串写, got "
                + y3.getValueAt(0, 0) + "/" + y3.getValueAt(1, 1);

            // ④ stop 被拒（NUMBER 非法输入）→ cancel 兜底：会话关、值不动、不脏、无撤销单元
            //   （未收口时 removeEditor 同样关会话——本钉锚定收口路径的 cancel 语义，I1③ 同款）
            AstTable y4 = new AstTable(new AstTableColumn[]{ new AstTableColumn("名", 80),
                new AstTableColumn("值", 80).editor(AstTableColumn.EditorType.NUMBER)});
            y4.addRow("a", 1); y4.addRow("b", 2);
            JTable jy4 = y4.core.getTable();
            assert jy4.editCellAt(1, 1) : "B1④ 前置：b 行 NUMBER 列进入编辑";
            ((JTextField) jy4.getEditorComponent()).setText("abc");   // JFormattedTextField：提交闸门拒绝
            y4.setColumnVisible("名", false);
            assert !jy4.isEditing() : "B1④ stop 被拒（非法输入）→ cancel 兜底收口";
            assert Integer.valueOf(2).equals(y4.getValueAt(1, 1)) && !y4.isRowDirty(1) && !y4.canUndo()
                : "B1④ 取消不提交（b 值仍 2）, got " + y4.getValueAt(1, 1);

            // ⑤ 非法参数不动编辑会话（先校验后收口）：null/未知标题 → IAE 且编辑器仍开
            AstTable y5 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            y5.addRow("a", "1"); y5.addRow("b", "2");
            JTable jy5 = y5.core.getTable();
            assert jy5.editCellAt(1, 0) : "B1⑤ 前置：b 行进入编辑";
            ((JTextField) jy5.getEditorComponent()).setText("b改");
            boolean y5Threw = false;
            try { y5.setColumnVisible(null, false); }
            catch (IllegalArgumentException e) { y5Threw = true; }
            assert y5Threw : "B1⑤ null 标题应 IAE"; y5Threw = false;
            try { y5.setColumnVisible("不存在", false); }
            catch (IllegalArgumentException e) { y5Threw = true; }
            assert y5Threw : "B1⑤ 未知标题应 IAE";
            assert jy5.isEditing() : "B1⑤ 非法参数不动编辑会话（编辑器仍开——先校验后收口）";
            assert "b".equals(y5.getValueAt(1, 0)) && y5.getDirtyRows().length == 0
                : "B1⑤ 未提交（值不动、不脏）, got " + y5.getValueAt(1, 0);
            jy5.getCellEditor().cancelCellEditing();   // 收尾：取消悬挂会话

            // ⑥ 幂等 no-op 不收口（不结构变更——addRows 空集先例）：已隐藏再隐藏 /
            //    本就可见再恢复，编辑会话保持
            y5.setColumnVisible("值", false);   // 无编辑在身的结构变更（B1⑤ 已收口）
            assert jy5.editCellAt(1, 0) : "B1⑥ 前置：b 行进入编辑";
            ((JTextField) jy5.getEditorComponent()).setText("b改");
            y5.setColumnVisible("值", false);   // 已隐藏再隐藏：no-op
            assert jy5.isEditing() : "B1⑥ 幂等隐藏不动编辑会话";
            y5.setColumnVisible("名", true);    // 本就可见再恢复：no-op
            assert jy5.isEditing() : "B1⑥ 幂等恢复不动编辑会话";
            jy5.getCellEditor().cancelCellEditing();   // 收尾
            y5.setColumnVisible("值", true);    // 复原可见性

            // ⑦ I1 重入守卫沿用（列版）：CellEditListener 回调内 setColumnVisible——
            //    editingStopped 置位窗口内收口早退（提交已落、removeEditor 紧随），
            //    提交恰一次、无递归、列隐藏生效
            AstTable y6 = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            y6.addRow("a", "1"); y6.addRow("b", "2");
            JTable jy6 = y6.core.getTable();
            final AstTable y6t = y6;
            final int[] y6Edits = {0};
            y6.addCellEditListener(new AstTableCore.CellEditListener() {
                /** 自检探针：提交回调内隐藏一列（I1 再入路径 · 列版）。 */
                @Override public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                    y6Edits[0]++;
                    y6t.setColumnVisible("名", false);   // 回调内再入收口（未防再入时二次 editingStopped → 重复提交 + 递归）
                }
            });
            assert jy6.editCellAt(1, 0) : "B1⑦ 前置：b 行进入编辑";
            ((JTextField) jy6.getEditorComponent()).setText("b改");
            jy6.getCellEditor().stopCellEditing();   // 模拟 Enter（未防再入时此处递归崩溃）
            assert y6Edits[0] == 1 : "B1⑦ 提交恰一次（回调内列收口经 stoppingEdit 早退）, got " + y6Edits[0];
            assert !jy6.isEditing() : "B1⑦ 会话正常收束";
            assert "b改".equals(y6.getValueAt(1, 0)) && y6.isRowDirty(1) && y6.core.undoUnitCount() == 1
                : "B1⑦ 提交落 b、恰一个撤销单元, got " + y6.getValueAt(1, 0);
            assert !y6.isColumnVisible("名") && y6.getColumnCount() == 2
                : "B1⑦ 回调内的列隐藏真生效（叶子口径仍两列）";

            y1.dispose(); y2.dispose(); y3.dispose(); y4.dispose(); y5.dispose(); y6.dispose();
        }

        // ---- A4 终审 I2：门面数据视图行 → raw 换算（rawRowOf / getSelectedRawRows）——与
        // getValueAt/getSelectedRows 同一索引空间：排序 + 表头漏斗筛选 + 展开详情行下均正确
        //（getModel().rawRowOf 按未计漏斗的模型视图取值——漏斗下错位，曾致组合层删错记录）----
        {
            AstTable tv = new AstTable(new AstTableColumn[]{
                new AstTableColumn("名", 80), new AstTableColumn("值", 80)});
            tv.addRow("k0", 0); tv.addRow("x1", 1); tv.addRow("k2", 2); tv.addRow("k3", 3); tv.addRow("x4", 4);
            tv.setSort(1, AstTableModel.SortDir.DESC);   // 模型视图序 raw 4,3,2,1,0
            tv.setFilter(0, "k");                         // 漏斗：可见 k3(raw3) / k2(raw2) / k0(raw0)
            tv.getModel().toggleExpanded(3);              // k3 展开详情行：桥行占位、数据视图行不占号
            tv.core.refresh();
            assert tv.getRowCount() == 4 && "k3".equals(tv.getValueAt(0, 0)) && "k2".equals(tv.getValueAt(1, 0))
                && "k0".equals(tv.getValueAt(2, 0)) : "I2 前置：3 数据行 + 1 详情行，视图序 k3/k2/k0";
            assert tv.rawRowOf(0) == 3 && tv.rawRowOf(1) == 2 && tv.rawRowOf(2) == 0
                : "I2 rawRowOf 跨排序/漏斗/展开行正确, got " + tv.rawRowOf(0) + "/" + tv.rawRowOf(1) + "/" + tv.rawRowOf(2);
            boolean tvOob = false;
            try { tv.rawRowOf(3); } catch (IndexOutOfBoundsException e) { tvOob = true; }
            assert tvOob : "I2 rawRowOf 越界（≥ 可见数据行数）抛 IndexOutOfBoundsException"; tvOob = false;
            try { tv.rawRowOf(-1); } catch (IndexOutOfBoundsException e) { tvOob = true; }
            assert tvOob : "I2 rawRowOf 负数抛 IndexOutOfBoundsException";
            tv.setSelectionMode(AstTable.SELECTION_MULTIPLE);
            tv.setSelectedRows(new int[]{0, 2});
            int[] tvSel = tv.getSelectedRawRows();
            assert tvSel.length == 2 && tvSel[0] == 3 && tvSel[1] == 0
                : "I2 getSelectedRawRows 与 getSelectedRows 逐位对应, got " + java.util.Arrays.toString(tvSel);
            tv.removeRows(tv.getSelectedRawRows());       // 按所见删：k3 / k0
            assert tv.getModel().rawRowCount() == 3 && tv.findRow(0, "k3") < 0 && tv.findRow(0, "k0") < 0
                && tv.findRow(0, "k2") >= 0 && tv.findRow(0, "x1") >= 0 : "I2 按所见选中行删除（漏斗下不删错）";
            assert tv.getSelectedRawRows().length == 0 : "I2 删后选中清空";
            tv.dispose();
        }

        // Wave5 ④受益方钉：表出层期间切主题→重新入层，内核 viewport 底色应随补发刷新
        //（宿主经 pack 变 displayable 而不显示——host.add/remove 即真实驱动
        //  addNotify/removeNotify；纯 JPanel 宿主无 peer 不触发 notify，钉将无判别力）
        {
            String savedT = theme().getName();
            javax.swing.JFrame pinHostFrame = new javax.swing.JFrame();
            try {
                javax.swing.JPanel host = new javax.swing.JPanel();
                pinHostFrame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                pinHostFrame.add(host);
                pinHostFrame.pack();
                AstTable tbl = new AstTable(new AstTableColumn[]{
                        new AstTableColumn("列甲", 100), new AstTableColumn("列乙", 100)});
                host.add(tbl);                            // 入层
                ThemeManager.setCurrent("element-light"); // 常规回调路径先刷一遍
                host.remove(tbl);                         // 出层：removeNotify 摘除主题广播
                ThemeManager.setCurrent("element-dark");  // missed（无补发时 viewport 停留 light）
                host.add(tbl);                            // 重新入层：addNotify 补发 → themeSync
                assert tbl.core.scrollViewportBackground().getRGB() == tbl.core.fillBlank().getRGB()
                        : "re-add 后 viewport 底色应随补发刷新为当前主题 fillBlank";
            } finally {
                pinHostFrame.dispose();
                ThemeManager.setCurrent(savedT);
            }
        }
    }

    /** 自检合成拖拽手势（门面）：按下 (x0,y0) → 拖到 (x1,y1) → 释放 + 点击（与真实 AWT 事件序一致）。 */
    private static void dragGesture(JTable jt, int mods, int x0, int y0, int x1, int y1) {
        long now = System.currentTimeMillis();
        jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_PRESSED, now, mods, x0, y0, 1, false));
        jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_DRAGGED, now + 10, mods, x1, y1, 1, false));
        jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_RELEASED, now + 20, mods, x1, y1, 1, false));
        jt.dispatchEvent(new MouseEvent(jt, MouseEvent.MOUSE_CLICKED, now + 20, mods, x1, y1, 1, false));
    }

    /** 递归布局子树（自检冻结像素断言用；内核 layoutTree 同式）。 */
    private static void layoutDeep(java.awt.Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            java.awt.Component ch = c.getComponent(i);
            if (ch instanceof java.awt.Container) layoutDeep((java.awt.Container) ch);
        }
    }

    /** 离屏构建并绘制门面整组件（触发内核绘制路径内全部对比度断言）。 */
    private static void paintOffscreen(AstTable t, int w, int h) {
        t.setSize(w, h);
        t.doLayout();
        java.awt.image.BufferedImage img =
            new java.awt.image.BufferedImage(Math.max(1, w), Math.max(1, h), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { t.paint(g); } finally { g.dispose(); }
    }

    /** renderer 注入断言用：名称/趋势(double[])/数值 三列表（V2 T6）。 */
    private AstTable buildTableForRendererTest() {
        AstTableColumn[] cols = {
            new AstTableColumn("名称", 120),
            new AstTableColumn("趋势", 140),
            new AstTableColumn("数值", 80, AstTable.Align.RIGHT)};
        AstTable t = new AstTable(cols);
        java.util.List<Object[]> rows = new java.util.ArrayList<Object[]>();
        rows.add(new Object[]{"项目一", new double[]{3, 5, 4, 8, 7, 10}, 120});
        rows.add(new Object[]{"项目二", new double[]{8, 6, 9, 5, 11, 9}, 98});
        t.setRows(rows);
        return t;
    }

    /** 采样色与期望色的通道差和 ≤ 6 视为一致（内核同口径）。 */
    private static boolean rgbNear(int rgb, Color c) {
        return Math.abs(((rgb >> 16) & 0xFF) - c.getRed())
            + Math.abs(((rgb >> 8) & 0xFF) - c.getGreen())
            + Math.abs((rgb & 0xFF) - c.getBlue()) <= 6;
    }

    /** 矩形内是否存在异于底色的墨迹像素（文字/图形判定；抗锯齿边缘像素即算命中）。 */
    private static boolean hasInk(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!rgbNear(img.getRGB(x, y), bg)) return true;
        return false;
    }

    /** 矩形内全部像素与底色一致（留白/空白断言）。 */
    private static boolean allBg(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        return !hasInk(img, x0, y0, x1, y1, bg);
    }

    /** 区域内墨迹的垂直中心（最上/最下墨迹行中点；内核同式，合并排序跟随断言用）。 */
    private static int inkCenterY(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!rgbNear(img.getRGB(x, y), bg)) {
                    if (y < top) top = y;
                    if (y > bottom) bottom = y;
                    break;
                }
        return bottom == Integer.MIN_VALUE ? Integer.MIN_VALUE : (top + bottom) / 2;
    }

    /** 合成鼠标左键按下/释放/点击（组件局部坐标；并入 BUTTON1 与新旧修饰位 = 真实 AWT 口径）。 */
    private static void press(java.awt.Component c, int x, int y, int clickCount, int modifiers) {
        int mods = modifiers | InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
        long now = System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, now, mods, x, y, clickCount, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, now + 10, mods, x, y, clickCount, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, now + 10, mods, x, y, clickCount, false));
    }

    /** 多选合成修饰键（新旧位并集 = 真实 AWT 口径）：JDK 的 BasicTableUI 按平台菜单快捷键
     *  掩码判定多选 toggle（Windows=Ctrl、macOS=Cmd/META），合成事件必须同口径——
     *  Windows 上恒等旧硬编码 CTRL；macOS 上 Cmd 才触发 toggle（Ctrl+单击是平台右键语义）。 */
    private static int multiSelectMods() {
        int mask = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
        int mods = 0;
        if ((mask & InputEvent.CTRL_MASK) != 0) mods |= InputEvent.CTRL_DOWN_MASK | InputEvent.CTRL_MASK;
        if ((mask & InputEvent.META_MASK) != 0) mods |= InputEvent.META_DOWN_MASK | InputEvent.META_MASK;
        return mods != 0 ? mods : InputEvent.CTRL_DOWN_MASK | InputEvent.CTRL_MASK;
    }

    /** 合成按键：按 InputMap 解析 stroke 对应 Action 并执行（与真实按键同一路径）。 */
    private static void key(JTable t, String stroke, String fallbackAction) {
        javax.swing.KeyStroke ks = javax.swing.KeyStroke.getKeyStroke(stroke);
        Object k = t.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(ks);
        javax.swing.Action a = k == null ? null : t.getActionMap().get(k);
        if (a == null) a = t.getActionMap().get(fallbackAction);
        assert a != null : "无按键动作: " + stroke;
        int mods = 0;
        if (stroke.contains("ctrl")) mods |= InputEvent.CTRL_DOWN_MASK;
        if (stroke.contains("shift")) mods |= InputEvent.SHIFT_DOWN_MASK;
        a.actionPerformed(new ActionEvent(t, ActionEvent.ACTION_PERFORMED, stroke, mods));
    }

    /** 合成剪贴板文本（编辑 V2 门面粘贴自检用；与内核 setClipboardText 同一系统剪贴板通道）。
     *  Windows 剪贴板为全系统单例锁——并发进程（IDE/输入法等）瞬时持锁时 OpenClipboard
     *  抛 IllegalStateException；短重试去抖（2026-09-29 门禁两次环境性失败实证后加固）。 */
    private static void setClipboardText(String s) {
        java.awt.datatransfer.StringSelection sel = new java.awt.datatransfer.StringSelection(s);
        IllegalStateException last = null;
        for (int i = 0; i < 5; i++) {
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
                return;
            } catch (IllegalStateException e) {
                last = e;
                // 验证式降级（批十九 2026-10-06）：Windows 剪贴板异常态下 setContentsNative 抛
                // openClipboard 失败但数据可能已实际生效（强杀持锁进程遗留的悬挂锁实证）——
                // 读回期望文本即视为写入成功
                try {
                    Object got = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                            .getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                    if (s.equals(got)) return;
                } catch (Exception ignore) { }
                try { Thread.sleep(250); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw last;
    }

    /**
     * 入口方法：运行 selfCheck 自检。
     *
     * @param args 命令行参数（本方法不使用）
     */
    public static void main(String[] args) {
        AstTableColumn[] cols = { new AstTableColumn("test", 100) };
        new AstTable(cols).selfCheck();
    }
}
