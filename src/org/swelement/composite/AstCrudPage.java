package org.swelement.composite;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.AstLog;
import org.swelement.core.ElementTheme;
import org.swelement.framework.util.AstMessages;
import org.swelement.core.theme.SizeTier;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstDatePicker;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstPopover;
import org.swelement.ui.AstRow;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * 三通道 CRUD 工作台（组合层，场景后缀 <b>Page</b>）：在四槽列表页
 * {@link AstListPage}（布局本职）之上向上生长的三条通道——
 * <b>数据双模式</b>（内存全量切片 / {@link DataLoader} 异步分页）、<b>CRUD 操作</b>
 * （新增按钮 / 行双击编辑 / 删除确认）、<b>声明式筛选</b>（{@link AstFilterBar} 自动接线），
 * 外加<b>脏行提交通道</b>（表尾 DirtyBar）。表格+筛选+分页+增删改查场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstCrudPage page = new AstCrudPage()
 *           .setColumns(new AstTableColumn("名称", 160), new AstTableColumn("数量", 80));
 *   page.setDataLoader((p, ps, params) -&gt; dao.page(p, ps, params));      // 或 setData(allRows) 内存模式
 *   page.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", FilterFieldSpec.Type.TEXT));
 *   page.onCreate(() -&gt; AstFormDialog.show(frame, "新增", specs, v -&gt; { save(v); page.reload(); return true; }));
 *   page.setRowEditor((table, row) -&gt; editRow(table, row));              // row = 数据视图行号
 *   page.setDeleteConfirm(rows -&gt; { remove(rows); });                    // 确认后自动 reload
 * </pre></p>
 *
 * <p><b>双模式与切换语义</b>：{@link #setDataLoader} 进入 loader 模式（翻页/查询/刷新均经
 * {@code AsyncTasks} 在工作线程调 {@code load(page, pageSize, filterParams 快照)}，回填与
 * 分页器 totalCount 驱动在 EDT）；{@link #setData} 进入内存模式（loader 失效置 null，全量数据
 * 由分页器前端切片，filterParams 对全量做<b>包含匹配</b>过滤）。两 setter 后调者生效且页号回 1；
 * loader 在途回填被序号作废（快速翻页/查询不串页）。<b>load 抛异常/返回 null →
 * {@code AstNotification.error}（宿主 = 页面窗口祖先），当前数据与页号不动</b>；内存过滤语义：
 * 参数键先按列标题定位列（命中则只对该列做不区分大小写包含匹配），无同名列则对整行任意列匹配；
 * 参数值与单元格做<b>类型对齐</b>——Number 参数数值包含（规范化后，非数字单元格回退串包含）、
 * LocalDate 参数双向 ISO 化后包含（LocalDate / ISO 串〔含日期时间前缀〕/ java.util.Date 系单元格）。</p>
 *
 * <p><b>CRUD 三通道</b>：{@link #onCreate} 工具栏出现 PRIMARY「新增」按钮（toolbar 槽空则自动建
 * {@code AstRow}；已设 AstRow 工具行则复用追加，非 AstRow 自定义工具栏抛 {@code IllegalStateException}
 * ——按钮落位需要行容器）；{@link #setRowEditor} 表行<b>双击</b>回调 {@code (table, row)}
 * （数据视图行号，与 getValueAt/getSelectedRows/getDirtyRows 同一索引空间；单击不触发；经内层
 * JTable 鼠标事件接入——AstTable 门面行监听 {@code addRowClickListener} 为单击语义，不适用）；
 * {@link #setDeleteConfirm} 自动启用 MULTI 选择 + 工具栏出现 DANGER「删除」按钮 →
 * {@code AstMessageBox.confirm(宿主, "确认删除选中的 N 行？")} → 确认回调收选中行号（同为数据视图
 * 行号）、完成后自动 {@link #reload}，取消不动。<b>确认期间数据被刷新（在途异步装载回填/翻页/查询——GlassPane
 * 模态不阻塞 EDT 队列）则确认作废</b>：提示重新选择、不执行回调（捕获期行号已不指向用户
 * 当初选中的记录，防错删）。未配置的通道不出现对应按钮。选择模式可经 {@link #setRowSelection}
 * 显式指定（NONE 经内层表 rowSelectionAllowed=false 实现——AstTableModel 无 NONE 枚举值）。
 * <b>行级操作扩展（W17-T2）</b>：{@link #setRowActions} 在每个可见行行尾挂操作钮组（行内通道，
 * 作用于单行）——与固定 CRUD 的工具栏通道正交并存、互不挤占，共存与点击语义见其 javadoc。
 * <b>行号口径</b>：行回调与行操作回调的行号均为数据视图行号，<b>非</b> AstTable 原始行号（raw）——需 raw 坐标
 * （{@code setValueAt}/{@code removeRows}/{@code setRowStatus} 等）时经门面
 * {@code getTable().rawRowOf(row)} 换算（表内排序、表头漏斗筛选、展开详情行下均正确；
 * <b>勿用</b> {@code getTable().getModel().rawRowOf}——其按模型视图取值、未计表头漏斗筛选，漏斗下错位）。</p>
 *
 * <p><b>加载态（W17-T2 统一模式首落 CrudPage）</b>：{@link #setLoading} 经 table 槽二态卡
 * （实表 ↔ TABLE 型骨架遮罩卡）切换加载态——loader 模式取数期自动进入、回填成功/失败自动
 * 退出；装载成功/失败旁路回调 {@link #setOnLoaded}/{@link #setOnLoadError}（AstRecordList/
 * AstSectionCard 先例形态，AstMasterDetailView 同款）。程序化筛选值回填/复位见
 * {@link #setFilterValues}/{@link #resetFilter}，筛选条读回 {@link #getFilterBar}。</p>
 *
 * <p><b>DirtyBar 可见性接线（读源裁定）</b>：AstTable 无脏行变化监听（{@code CellEditListener}
 * 包私有、门面未暴露），且编辑提交路径（CoreTable.setValueAt → commitEdit）只重绘不触发
 * TableModelEvent——桥模型事件仅覆盖 setRows 等结构变更。故接线取三点混合：
 * ① 内层 JTable 的 {@code PropertyChangeListener}（"tableCellEditor"——编辑器装/卸必经，
 * 覆盖单元格编辑提交与取消）；② 内层表 TableModel 的 {@code TableModelListener}（桥
 * {@code syncFromSource} 的 fireTableDataChanged——覆盖 setRows/reload 等脏行清零路径）；
 * ③ CrudPage 自身动作路径（提交/放弃按钮、删除完成、装载回填）后直调 {@code refreshDirtyBar()}。
 * 已知边界：表内 Ctrl+Z 撤销/Ctrl+V 粘贴不产生上述任一事件，脏条计数延迟到下一次编辑器或模型
 * 事件时校正（AstTable 公开 API 无从感知，最小侵入取舍——不为边界场景修改基础件）。</p>
 *
 * <p><b>槽位所有权</b>：table 与 pagination 槽由本类自动装配（构造建占位 AstTable，
 * {@link #setColumns} 重建换列并自动迁移双击/脏行/选择接线；pagination 槽 = DirtyBar +
 * 分页器组合件）。覆盖 {@code setTable} 可换入自备 AstTable（接线自动迁移）；分页器为内部
 * 驱动件（{@link #getPagination} 可读），替换 pagination 槽将失去自动翻页。</p>
 */
public class AstCrudPage extends AstListPage {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstCrudPage.class);

    /** 行选择模式常量：无选择。 */
    public static final int SELECTION_NONE = 0;
    /** 行选择模式常量：单选。 */
    public static final int SELECTION_SINGLE = 1;
    /** 行选择模式常量：多选。 */
    public static final int SELECTION_MULTIPLE = 2;

    private AstTable table;
    private final AstPagination pager = new AstPagination();
    private final DirtyBar dirtyBar = new DirtyBar();
    private AstRow toolbarRow;
    private Component externalToolbar;
    private AstButton createButton;
    private AstButton deleteButton;
    private AstFilterBar filterBar;
    private DataLoader loader;
    private List<Object[]> memoryRows;
    /** 本页切片身份快照（A4 终审 I3）：{@link #sliceMemory} 落表时记录本页内存行对象引用——表内 raw k ≡
     *  {@code pageSlice.get(k)}（表格 setRows 防御性拷贝行数组，身份只能在本侧留档）。
     *  {@link #removeMemoryRows} 由此取删除对象（所见即所删）、手术删行与补位后同步维护；
     *  离开内存模式（{@link #setDataLoader}）与换表（{@link #wireTable}）时置 null。 */
    private List<Object[]> pageSlice;
    private Map<String, Object> filterParams = new LinkedHashMap<String, Object>();
    private List<String> columnTitles = new ArrayList<String>();
    private boolean dirtyBarEnabled = true;
    /** 列设置面板开关（V2-1，默认 false——默认行为零变化）。 */
    private boolean columnPanelEnabled;
    /** 列设置面板载体（开启后唯一；关闭撤除）。 */
    private AstPopover columnPanelPopover;
    /** 列设置面板体（AstPopover body；随 setColumns/setTable 重建内容）。 */
    private final JPanel columnPanelBody = new JPanel();
    private Runnable onCreateAction;
    private BiConsumer<AstTable, Integer> rowEditor;
    private Consumer<int[]> deleteHandler;
    private int selectionMode = SELECTION_NONE;
    private int loadSeq;
    /** 装载成功回调（W17-T2；null = 未配/清除）。仅 loader 异步回填成功触发（挂 onSuccess 落表点）。 */
    private Runnable onLoaded;
    /** 装载失败回调（W17-T2；null = 未配/清除）。挂 {@link #notifyLoadError} 收口点
     *  （load 抛异常与 null PageResult 两路统一），收原 Throwable。 */
    private java.util.function.Consumer<Throwable> onLoadError;
    // ---- W17-T2 加载态：table 槽二态卡（实表 + 骨架遮罩；AstSectionCard/AstRecordList 先例形态） ----
    private static final String ZONE_CONTENT = "zone.content";
    private static final String ZONE_LOADING = "zone.loading";
    /** table 槽承载件（CardLayout 二态卡）：CONTENT = 实表，LOADING = 骨架遮罩卡。
     *  槽恒装本件（{@link #setTable} 入口装配），{@link #getTable()} 覆写仍返回实表——
     *  基类槽字段已非 AstTable，故 {@link #getSelectedRows()} 一并覆写保委托语义。 */
    private final JPanel tableZone = new JPanel(new CardLayout());
    /** 加载态骨架（TABLE 型；动画仅加载期间运行——零空闲时钟）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.TABLE, 6);
    /** 加载卡（骨架载体；theme 依赖 → 构造体建）。 */
    private JPanel loadingCard;
    /** 当前加载态。 */
    private boolean loading;
    // ---- W17-T2 行级操作扩展：行内操作钮覆盖层（内层表子件，所见即所点） ----
    /** 行操作标签（非 null = 已配置；元素非 null 非空白、互不重复）。 */
    private List<String> rowActionLabels;
    /** 行操作回调（数据视图行号, 标签）。 */
    private BiConsumer<Integer, String> rowActionHandler;
    /** 行操作钮覆盖层（null 布局透明层，内层表子件；钮几何在 paint 期随行同步——排序/漏斗/滚动下恒正确）。 */
    private JPanel actionsOverlay;
    /** 行区几何同步监听（视口滚动；换表卸载）。 */
    private javax.swing.event.ChangeListener rowActionsViewportSync;
    /** 行区几何同步监听（内层表尺寸变化；换表卸载）。 */
    private java.awt.event.ComponentListener rowActionsResizeSync;
    /** 在途装载句柄（A1 · 2026-10-26）：新装载先 cancel(false) 旧者；dispose 终局收口。
     *  removeNotify 不取消——瞬态出树可能是暂时的（JTabbedPane 切页/重挂），见 spec §2.3。 */
    private javax.swing.SwingWorker<?, ?> inFlightLoad;
    /** 数据纪元：每次表内容落表（sliceMemory/loadAsync onSuccess 的 setRows）递增。
     *  删除确认竞态守卫用——confirm（GlassPane 模态）不阻塞 EDT 上已排队的异步回填，
     *  序号不变但内容已换的场景由纪元捕捉（见 onDeleteClicked）。 */
    private int dataEpoch;

    private JTable innerTable;
    private MouseListener doubleClickListener;
    private PropertyChangeListener editorListener;
    private TableModelListener tableModelListener;

    /** 构造：table 槽自动建占位 AstTable（列经 {@link #setColumns} 配置时重建）、
     *  pagination 槽自动建「DirtyBar + 分页器」组合件并接翻页监听。 */
    public AstCrudPage() {
        JPanel pagerLine = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pagerLine.setOpaque(false);
        pagerLine.add(pager);
        AstColumn south = new AstColumn(org.swelement.core.theme.Space.SM);
        south.add(dirtyBar, AstColumn.FILL_WIDTH);
        south.add(pagerLine, AstColumn.FILL_WIDTH);
        dirtyBar.setVisible(false);
        // W17-T2 加载卡（theme 依赖 → 构造体建；AstMasterDetailView 同款二态卡形态）
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        // D6（2026-11-30 用户裁定）：骨架行数随内容几何——固定 6 行与少行内容差大，
        // CardLayout 取 max 导致加载过后高度塌缩。同步见 syncLoadingSkeletonRows()。

        loadingCard = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, theme().getSpaceMd()));
        loadingCard.setOpaque(false);
        loadingCard.add(loadingSkeleton);
        setTable(new AstTable(new AstTableColumn[]{ new AstTableColumn("", 120) }));
        setPagination(south);
        pager.addPageChangeListener(new IntConsumer() {
            public void accept(int page) { onPageChanged(page); }
        });
        // 2026-11-30 间距审计：页面槽位原左右/下全裸——根容器 md(16) 外沿（顶沿归宿主/工具栏间距）
        setBorder(new EmptyBorder(0, theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd()));
    }

    // ==================== 列与表格槽 ====================

    /**
     * 设置列（重建 table 槽的 AstTable，双击/脏行/选择接线自动迁移）。
     * 列标题同时登记为内存过滤的参数键定位表（见类注释「内存过滤语义」）。
     *
     * @param cols 列定义（非 null、非空；元素 null 由 AstTable 拒绝）
     * @return this（链式）
     * @throws IllegalArgumentException cols 为 null 或空数组
     */
    public AstCrudPage setColumns(AstTableColumn... cols) {
        if (cols == null) throw new IllegalArgumentException("cols must not be null");
        if (cols.length == 0) throw new IllegalArgumentException("cols must have at least one column");
        List<String> titles = new ArrayList<String>();
        for (AstTableColumn c : cols) titles.add(c == null ? null : c.title);
        columnTitles = titles;
        setTable(new AstTable(cols));
        return this;
    }

    /**
     * {@inheritDoc}
     * <p>AstCrudPage 扩展：换入 {@link AstTable} 时自动迁移 CRUD 接线（行双击、脏条监听、
     * 选择模式、行操作钮 W17-T2）。<b>table 槽须为 AstTable</b>——本类按其扩展 API（脏行/多选/
     * 数据行号/setRows）装配 CRUD 通道，传入非 AstTable 组件抛 {@code IllegalArgumentException}
     * （旧实现的「装入但不接线」幽灵表路径会使 {@link #getTable} 与槽内实际组件脱钩、
     * 旧表接线残留，属误用，构造期即拦；null 语义归基类）。实表不入槽直装——槽恒装
     * {@code tableZone} 二态卡（CONTENT=实表 / LOADING=骨架遮罩卡，W17-T2 加载态承载）；
     * {@link #getTable()} 覆写仍返回实表、{@link #getSelectedRows()} 覆写保委托语义；
     * 换表重灌兜底退出加载态（AstRecordList R1 先例——在途回填作废后无人复位）。</p>
     *
     * @throws IllegalArgumentException t 为 null（基类），或 t 非 {@link AstTable}
     */
    @Override public void setTable(Component t) {
        if (t != null && !(t instanceof AstTable)) {
            throw new IllegalArgumentException(
                    "AstCrudPage 的 table 槽须为 AstTable（CRUD 通道按其扩展 API 装配）, got: "
                            + t.getClass().getName());
        }
        if (t == null) {                      // 基类 null 语义保持（IAE），槽不动
            super.setTable(null);
            return;
        }
        super.setTable(tableZone);            // 槽恒装二态卡（W17-T2 加载态承载）
        wireTable((AstTable) t);
    }

    /**
     * {@inheritDoc}
     * <p>AstCrudPage 扩展：记录当前工具栏组件——{@link AstRow} 可被 {@link #onCreate}/
     * {@link #setDeleteConfirm} 复用追加按钮；非 AstRow 的自定义工具栏在首个 CRUD 通道
     * 配置时抛 {@code IllegalStateException}（按钮落位需要行容器）。</p>
     */
    @Override public void setToolbar(Component b) {
        super.setToolbar(b);
        externalToolbar = b;
        toolbarRow = b instanceof AstRow ? (AstRow) b : null;
    }

    /** 当前 table 槽的 AstTable（构造即有；setColumns/setTable 后为最新实例）。
     *  槽内装载的是 tableZone 二态卡（W17-T2 加载态承载），本覆写保证读回的仍是实表。 */
    public AstTable getTable() { return table; }

    /**
     * 当前选中行（数据视图行号，升序；W11 口径保持）。基类经槽字段委托，本类槽内为
     * tableZone 二态卡（W17-T2）——覆写直达实表，委托语义不变（无表/无选中为空数组）。
     *
     * @return 选中数据视图行数组（升序）
     */
    @Override public int[] getSelectedRows() {
        return table == null ? new int[0] : table.getSelectedRows();
    }

    /** 内部驱动的分页器（与 DirtyBar 组合占据 pagination 槽）。 */
    public AstPagination getPagination() { return pager; }

    /**
     * 当前选中行的值快照（W11 getters；数据视图行号口径——与 {@code getTable().getValueAt}
     * 同索引空间，表内排序/漏斗筛选下取的仍是所见行）。防御性副本。
     *
     * @return 行值数组副本；无选择返回 null
     */
    public Object[] getSelectedRowData() {
        if (table == null) return null;
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int cols = table.getColumnCount();
        Object[] vals = new Object[cols];
        for (int c = 0; c < cols; c++) vals[c] = table.getValueAt(row, c);
        return vals;
    }

    /** 换表接线：卸旧表监听 → 挂新表（双击/编辑器/桥模型事件）→ tableZone 内容卡重建
     *  （实表入 CONTENT 卡，加载态兜底退出）→ 应用选择模式 → 行操作钮迁移 → 刷新脏条。 */
    private void wireTable(AstTable nt) {
        unwireInnerTable();
        table = nt;
        pageSlice = null;                      // 新表内容非本页切片灌入（待下次切片重设快照）
        innerTable = findInnerTable(nt);
        if (innerTable != null) {
            innerTable.addMouseListener(doubleClickListener = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { handleRowDoubleClick(e); }
            });
            innerTable.addPropertyChangeListener(editorListener = new PropertyChangeListener() {
                public void propertyChange(PropertyChangeEvent e) {
                    if ("tableCellEditor".equals(e.getPropertyName())) refreshDirtyBar();
                }
            });
            innerTable.getModel().addTableModelListener(tableModelListener = new TableModelListener() {
                public void tableChanged(TableModelEvent e) {
                    syncRowActionButtons();    // W17-T2：行数变化 → 钮集重建（每可见行 × 每标签一枚）
                    refreshDirtyBar();
                }
            });
        }
        // W17-T2：tableZone 内容卡重建（实表 = CONTENT 卡；加载卡常驻 LOADING 卡）
        tableZone.removeAll();
        tableZone.add(nt, ZONE_CONTENT);
        tableZone.add(loadingCard, ZONE_LOADING);
        setLoading(false);                     // 换表重灌兜底退出加载态（R1 先例——在途作废后无人复位）
        applySelectionMode();
        refreshDirtyBar();
        installRowActions();                   // W17-T2：行操作钮随换表迁移（CRUD 接线迁移同款）
        if (columnPanelEnabled) rebuildColumnPanelBody();   // V2-1：换表后列全显，面板体随新列重建
    }

    /** 卸掉旧内层表上的全部接线（换表/setColumns 重建时；行操作覆盖层与其几何监听随表卸载）。 */
    private void unwireInnerTable() {
        if (innerTable != null) {
            if (doubleClickListener != null) innerTable.removeMouseListener(doubleClickListener);
            if (editorListener != null) innerTable.removePropertyChangeListener(editorListener);
            if (tableModelListener != null && innerTable.getModel() != null) {
                innerTable.getModel().removeTableModelListener(tableModelListener);
            }
            if (rowActionsResizeSync != null) innerTable.removeComponentListener(rowActionsResizeSync);
        }
        if (rowActionsViewportSync != null) {
            javax.swing.JViewport vp = rowActionsViewport();
            if (vp != null) vp.removeChangeListener(rowActionsViewportSync);
        }
        rowActionsViewportSync = null;
        rowActionsResizeSync = null;
        actionsOverlay = null;
        innerTable = null;
        doubleClickListener = null;
        editorListener = null;
        tableModelListener = null;
    }

    /** 行双击（clickCount==2）→ rowEditor(table, 数据行号)；单击与无配置不触发。 */
    private void handleRowDoubleClick(MouseEvent e) {
        if (rowEditor == null || e.getClickCount() != 2 || !(e.getSource() instanceof JTable)) return;
        JTable inner = (JTable) e.getSource();
        int viewRow = inner.rowAtPoint(e.getPoint());
        if (viewRow < 0) return;
        int dataRow = dataRowOfInner(inner, viewRow);
        if (dataRow >= 0) rowEditor.accept(table, dataRow);
    }

    /**
     * 内层表视图行 → AstTable 数据视图行号（跳过展开详情行的桥行重演，仅用公开模型 API：
     * {@code viewRowCount}/{@code isExpandedView}——与门面 dataRowOfBridgeRow 同构）。
     */
    private int dataRowOfInner(JTable inner, int viewRow) {
        int bridgeRow = inner.convertRowIndexToModel(viewRow);
        if (bridgeRow < 0) return -1;
        org.swelement.ui.AstTableModel m = table.getModel();
        int bridgeCursor = 0;
        int rows = m.viewRowCount();
        for (int v = 0; v < rows; v++) {
            if (bridgeCursor == bridgeRow) return v;
            bridgeCursor++;
            if (m.isExpandedView(v)) bridgeCursor++;
        }
        return -1;
    }

    // ==================== 数据双模式 ====================

    /**
     * 进入 loader 模式（内存数据失效；页号回 1 立即首载）。
     *
     * @param l 数据装载器（非 null；线程契约见 {@link DataLoader} 类注释）
     * @return this（链式）
     * @throws IllegalArgumentException l 为 null
     */
    public AstCrudPage setDataLoader(DataLoader l) {
        if (l == null) throw new IllegalArgumentException("loader must not be null");
        loader = l;
        memoryRows = null;
        pageSlice = null;                      // 离开内存模式：本页切片快照作废
        restartAtFirstPage();
        return this;
    }

    /**
     * 进入内存模式：loader 失效（置 null），全量数据交分页器前端切片翻页；
     * filterParams 对全量做包含匹配过滤（见类注释「内存过滤语义」）。页号回 1。
     * W17-T2：内存重灌兜底退出加载态（在途回填作废后无人复位的 R1 先例）。
     *
     * @param allRows 全量行数据（非 null；防御性拷贝）
     * @throws IllegalArgumentException allRows 为 null
     */
    public void setData(List<Object[]> allRows) {
        if (allRows == null) throw new IllegalArgumentException("allRows must not be null");
        loader = null;
        memoryRows = new ArrayList<Object[]>(allRows);
        restartAtFirstPage();
        setLoading(false);
    }

    /** 当前页重载（双模式通用）：loader 模式异步重取当前页，内存模式按当前过滤重切片。 */
    public void reload() {
        loadSeq++;
        if (loader != null) loadAsync(pager.getCurrentPage());
        else sliceMemory(pager.getCurrentPage());
    }

    /** 翻页监听落点：按当前模式装载目标页。 */
    private void onPageChanged(int page) {
        if (loader != null) loadAsync(page);
        else sliceMemory(page);
    }

    /** 作废在途回填并回第 1 页（setCurrentPage 恒触发页监听，即使页号未变）。 */
    private void restartAtFirstPage() {
        loadSeq++;
        pager.setCurrentPage(1);
    }

    /** 内存模式切片：过滤 → 总数驱动分页器 → 当前页切片灌表。 */
    private void sliceMemory(int page) {
        if (table == null) return;
        List<Object[]> source = filteredMemory();
        int pageSize = pager.getPageSize();
        pager.setTotal(source.size());
        int from = Math.min((page - 1) * pageSize, source.size());
        int to = Math.min(from + pageSize, source.size());
        List<Object[]> slice = new ArrayList<Object[]>(source.subList(from, to));
        pageSlice = slice;                     // 身份快照（A4 终审 I3：表内 raw k ≡ slice.get(k)）
        table.setRows(new ArrayList<Object[]>(slice));
        dataEpoch++;
        refreshDirtyBar();
    }

    /** 内存全量按 filterParams 包含匹配过滤（无参数即全量）。 */
    private List<Object[]> filteredMemory() {
        if (memoryRows == null) return new ArrayList<Object[]>();
        if (filterParams.isEmpty()) return memoryRows;
        List<Object[]> out = new ArrayList<Object[]>();
        for (Object[] row : memoryRows) if (rowMatches(row)) out.add(row);
        return out;
    }

    private boolean rowMatches(Object[] row) {
        for (Map.Entry<String, Object> p : filterParams.entrySet()) {
            if (!cellMatches(row, p.getKey(), p.getValue())) return false;
        }
        return true;
    }

    /** 参数匹配：键先按列标题定位（只查该列），无同名列则任意列；不区分大小写包含。
     *  类型对齐（FilterBar 值类型）：参数为 Number → 数值包含（单元格串 parse 为 double 后
     *  规范化串包含，parse 失败回退串包含）；参数为 LocalDate → 双向 ISO 化后串包含
     *  （单元格 LocalDate/ISO 串〔含日期时间前缀〕/java.util.Date 系，其余回退串包含）。
     *  动机：Double 参数 String.valueOf 得 "18.0"，对整型单元格 "18" 的直接串包含恒 false。
     *  <p>V2-1 裁定（所见即所筛）：隐藏列不参与前端筛选——参数命中的同名列被隐藏时该参数
     *  被忽略（不过滤任何行）；任意列回退路径只扫可见列。loader 模式 params 照常透传。</p> */
    private boolean cellMatches(Object[] row, String label, Object value) {
        // V2-1 裁定（所见即所筛）：隐藏列不参与前端筛选——参数命中的同名列被隐藏时该参数忽略
        Integer namedCol = columnIndexOf(label);
        if (namedCol != null && !filterColumnVisible(namedCol)) return true;
        if (value instanceof Number) {
            String needle = numericString(((Number) value).doubleValue());
            Integer col = columnIndexOf(label);
            if (col != null) return col < row.length && numericCellMatches(row[col], needle);
            for (int i = 0; i < row.length; i++) {
                if (filterColumnVisible(i) && numericCellMatches(row[i], needle)) return true;
            }
            return false;
        }
        if (value instanceof LocalDate) {
            String needle = value.toString();               // ISO yyyy-MM-dd
            Integer col = columnIndexOf(label);
            if (col != null) return col < row.length && dateCellMatches(row[col], needle);
            for (int i = 0; i < row.length; i++) {
                if (filterColumnVisible(i) && dateCellMatches(row[i], needle)) return true;
            }
            return false;
        }
        String needle = String.valueOf(value).toLowerCase(java.util.Locale.ROOT);
        if (needle.isEmpty()) return true;
        Integer col = columnIndexOf(label);
        if (col != null) {
            return col < row.length && containsIgnoreCase(row[col], needle);
        }
        for (int i = 0; i < row.length; i++) {
            if (filterColumnVisible(i) && containsIgnoreCase(row[i], needle)) return true;
        }
        return false;
    }

    /** 前端筛选列可见性（V2-1 所见即所筛）：列索引在当前 table 中被隐藏 → false；
     *  table 未建/索引越界（自备表与列集不齐的既有现场）→ true（宽松，保持既有行为不抛）。 */
    private boolean filterColumnVisible(int colIndex) {
        if (table == null) return true;
        List<AstTableColumn> leaves = table.getModel().getLeafColumns();
        if (colIndex < 0 || colIndex >= leaves.size()) return true;
        return table.isColumnVisible(leaves.get(colIndex).title);
    }

    /** 数值包含：单元格 Number 直取 / 串可 parse 则 parse，双方规范化（18.0→"18"）后包含；
     *  串不可 parse（如 "18A"）回退原串包含（宽松筛选口径）。 */
    private static boolean numericCellMatches(Object cell, String canonicalNeedle) {
        if (cell == null) return false;
        if (cell instanceof Number) {
            return numericString(((Number) cell).doubleValue()).contains(canonicalNeedle);
        }
        String s = String.valueOf(cell).trim();
        try {
            return numericString(Double.parseDouble(s)).contains(canonicalNeedle);
        } catch (NumberFormatException e) {
            return s.toLowerCase(java.util.Locale.ROOT).contains(canonicalNeedle);
        }
    }

    /** 数值规范化串：整值域内去小数点（18.0→"18"），与 FilterBar NUMBER 默认值归一同式。 */
    private static String numericString(double d) {
        if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    /** 日期包含：单元格 LocalDate / ISO 串（含日期时间串前缀）/ java.util.Date 系（默认时区
     *  yyyy-MM-dd 格式化）双向 ISO 化后包含；其余回退原串包含。 */
    private static boolean dateCellMatches(Object cell, String isoNeedle) {
        if (cell == null) return false;
        if (cell instanceof LocalDate) return cell.toString().contains(isoNeedle);
        if (cell instanceof java.util.Date) {
            return new java.text.SimpleDateFormat("yyyy-MM-dd").format((java.util.Date) cell)
                    .contains(isoNeedle);
        }
        String s = String.valueOf(cell).trim();
        if (s.length() >= 10) {
            try {
                return LocalDate.parse(s.substring(0, 10)).toString().contains(isoNeedle);
            } catch (java.time.format.DateTimeParseException ignore) {
                // 非日期串 → 回退
            }
        }
        return s.toLowerCase(java.util.Locale.ROOT).contains(isoNeedle);
    }

    private Integer columnIndexOf(String title) {
        for (int i = 0; i < columnTitles.size(); i++) {
            if (title != null && title.equals(columnTitles.get(i))) return i;
        }
        return null;
    }

    private static boolean containsIgnoreCase(Object cell, String needle) {
        return cell != null && String.valueOf(cell).toLowerCase(java.util.Locale.ROOT).contains(needle);
    }

    /** loader 模式异步装载（序号防在途串页；A1：句柄保存 + 新装载作废旧者 + dispose 守卫；
     *  异常/null 回填走 Notification，数据与页号不动；W17-T2：取数期自动进入加载态，
     *  回填成功/失败自动退出——AstRecordList 先例同款）。 */
    private void loadAsync(final int page) {
        final DataLoader l = loader;
        if (l == null || table == null) return;
        if (inFlightLoad != null) inFlightLoad.cancel(false);   // A1：作废旧回调路径（不打断业务线程）
        final int seq = ++loadSeq;
        final int pageSize = pager.getPageSize();
        final Map<String, Object> params = filterParams;
        setLoading(true);                       // W17-T2：取数期间骨架遮罩（回填成功/失败自动退出）
        inFlightLoad = org.swelement.framework.AsyncTasks.run(
                new org.swelement.framework.AsyncTasks.BackgroundTask<DataLoader.PageResult>() {
                    public DataLoader.PageResult run() { return l.load(page, pageSize, params); }
                },
                new org.swelement.framework.AsyncTasks.SuccessCallback<DataLoader.PageResult>() {
                    public void onSuccess(DataLoader.PageResult result) {
                        if (isDisposed() || seq != loadSeq) return;   // A1：终局不落死页 + 在途作废
                        if (result == null) {                // 契约：null 按异常路径处理
                            setLoading(false);               // W18-T3：null 失败路同样退出加载态
                                                             // （收尾先行——修前缺失，与守卫分支
                                                             // 跳过同族的骨架滞留）
                            notifyLoadError(new IllegalStateException("loader returned null PageResult"));
                            return;
                        }
                        table.setRows(new ArrayList<Object[]>(result.rows));
                        pager.setTotal(result.totalCount);
                        if (pager.getCurrentPage() > pager.getTotalPages() && pager.getTotalPages() >= 1) {
                            // 服务端总数收缩回夹末页（批二十一复审，AstRecordList 批十五同款）：
                            // 删除末页数据后 reload 停在越界空页的缺陷。回夹触发新装载，加载态
                            // 与 onLoaded 由新装载收口（本请求不触发——javadoc 写死）
                            pager.setCurrentPage(pager.getTotalPages());
                            return;
                        }
                        dataEpoch++;
                        refreshDirtyBar();
                        setLoading(false);               // W17-T2：回填落地自动退出加载态
                        fireOnLoaded();                  // 回调在遮罩退出后触发（可安全读最终态）
                    }
                },
                new org.swelement.framework.AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) {
                        if (isDisposed() || seq != loadSeq) return;   // A1：终局/在途均不呈现
                        setLoading(false);               // W17-T2：失败路同样自动退出加载态；
                                                         // W18-T3 收尾先行——不依赖呈现成败
                                                         // （守卫分支亦必达，骨架滞留病理）
                        notifyLoadError(e);              // W17-T2 失败呈现+回调；W18-T3 未入窗
                                                         // 静默跳过呈现（回调照发）
                    }
                });
    }

    /** A1 终局收口：作废在途装载（世代号 + cancel）并清句柄。 */
    // ==================== 加载态（W17-T2 统一模式） ====================

    /**
     * 装载成功回调（W17-T2；null = 清除）：挂 loader 异步流程 onSuccess 落表私有点——
     * 回填（setRows + 总数驱动 + 脏条刷新）完成后、加载态退出后触发，回调内可安全读最终态。
     * <b>仅 loader 模式异步装载触发</b>（内存模式切片同步落表不触发）；翻页/查询/定时刷新/
     * reload 每次成功装载各触发一次。<b>总数收缩回夹路径不触发</b>（该路径立即发起新装载，
     * 由新装载的落表回调收口）；在途作废（快速翻页/模式切换）与终局（dispose）守卫先行，
     * 被作废装载不触发。回调异常 AstLog 留痕不炸（W17-T1 先例）。
     *
     * @param r 回调（null 清除）
     */
    public void setOnLoaded(Runnable r) { this.onLoaded = r; }

    /**
     * 装载失败回调（W17-T2；null = 清除）：挂 {@code notifyLoadError} 收口私有点——
     * {@code load} 抛异常与返回 null（按异常路径处理）两路统一，收原 Throwable
     * （null 路径收 {@code IllegalStateException}）。Notification 呈现照旧并行（本回调为
     * 旁路监听，不替代呈现；未入窗〔无宿主〕呈现静默跳过——AstLog 留痕——而本回调
     * 照发，W18-T3）；在途作废与终局守卫先行，被作废装载不触发。回调异常
     * AstLog 留痕不炸（W17-T1 先例）。
     *
     * @param c 回调（null 清除）
     */
    public void setOnLoadError(java.util.function.Consumer<Throwable> c) { this.onLoadError = c; }

    /**
     * 加载态开关（统一模式，AstRecordList/AstSectionCard 先例形态；composite 域统一加载态
     * W17-T2 首落 CrudPage）：table 槽二态卡——CONTENT（实表）↔ LOADING（TABLE 型骨架遮罩卡）。
     * 骨架动画仅加载期间运行（零空闲时钟）；幂等（同态重复设置不动作）。
     * 生命周期：<b>手动开关即设即生效</b>；loader 模式取数期间自动进入、回填成功/失败自动
     * 退出（AstRecordList 先例同款）；{@link #setData}/{@link #setTable}（含
     * {@link #setColumns} 重建）重灌兜底退出（在途回填作废后无人复位的 R1 先例）。加载卡为
     * 无文字纯骨架——AA 文字对不适用（块色经 AstSkeleton 自身自检）。加载态只覆盖 table 槽
     * 视觉（筛选条/工具行/DirtyBar/分页器保持可见），不阻断程序 API（装载回填照常落模型）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        applyLoadingCard();
    }

    /** 加载态卡切换落地（幂等早退在 {@link #setLoading}；换表重灌兜底亦走此处）。 */
    private void applyLoadingCard() {
        loadingSkeleton.setAnimated(loading);  // 循环随加载卡启停（离开即零帧零时钟）
        syncLoadingSkeletonRows();             // D6：骨架行数跟随页大小（加载态占位≈内容占位）
        ((CardLayout) tableZone.getLayout()).show(tableZone, loading ? ZONE_LOADING : ZONE_CONTENT);
        revalidate();
        repaint();
    }

    /** 装载成功回调触发（W17-T2；异常留痕不炸）。 */
    private void fireOnLoaded() {
        if (onLoaded == null) return;
        try { onLoaded.run(); }
        catch (RuntimeException e) {
            LOG.warn("onLoaded 回调异常已留痕: " + e);
        }
    }

    /** 装载失败回调触发（W17-T2；异常留痕不炸）。 */
    private void fireOnLoadError(Throwable t) {
        if (onLoadError == null) return;
        try { onLoadError.accept(t); }
        catch (RuntimeException e) {
            LOG.warn("onLoadError 回调异常已留痕: " + e);
        }
    }

    // ==================== N2-1 定时刷新（W2-5 · 2026-10-26）====================

    /** 定时刷新周期（秒；0 = 关）。 */
    private int refreshIntervalSec = 0;
    /** 定时刷新 Timer（null = 未运行）。 */
    private javax.swing.Timer refreshTimer;

    /**
     * 定时刷新周期（N2-1，仅 loader 模式生效）：到期自动 reload 当前页（世代号守卫与手动
     * 装载同口径）。**可见性门控**（perf-idle）：页面不在显示层级（切页隐藏）时到期跳过，
     * 回显自然恢复；{@code dispose()} 终局停表。
     *
     * @param seconds 周期秒数（0 = 关闭）
     * @throws IllegalArgumentException seconds &lt; 0
     */
    public void setRefreshInterval(int seconds) {
        if (seconds < 0) throw new IllegalArgumentException("refresh seconds must be >= 0, got " + seconds);
        this.refreshIntervalSec = seconds;
        if (refreshTimer != null) { refreshTimer.stop(); refreshTimer = null; }
        if (seconds <= 0 || loader == null) return;
        refreshTimer = new javax.swing.Timer(seconds * 1000, new java.awt.event.ActionListener() {
            /** 到期：可见且未终局才刷新。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isDisposed() || !isShowing() || loader == null) return;
                reload();
            }
        });
        refreshTimer.start();
    }

    /**
     * 定时刷新周期（秒；0 = 关）。
     *
     * @return 秒数
     */
    public int getRefreshInterval() { return refreshIntervalSec; }

    @Override
    protected void onDispose() {
        if (refreshTimer != null) { refreshTimer.stop(); refreshTimer = null; }   // N2-1 停表
        loadSeq++;
        if (inFlightLoad != null) inFlightLoad.cancel(false);
        inFlightLoad = null;
        super.onDispose();
    }

    /** 装载失败呈现（AstNotification error，宿主=页面窗口祖先——确定性，不依赖活动窗口
     *  解析；未入窗〔自检/无头〕无处挂载则落 stderr 不炸回调链——AstRecordList
     *  notifyLoadError 先例同款，W18-T3；不动数据不翻页）。W17-T2：本方法为 loader 异步
     *  流程的失败收口私有点（load 抛异常 / null PageResult 两路统一），公开 onLoadError
     *  回调挂此处——seq/disposed 守卫在调用点先行，被作废装载不触发。<b>未入窗时呈现
     *  静默跳过而回调照发</b>（W18-T3）：回调语义不变，仅呈现这一旁路动作在无宿主时
     *  跳过；{@code setLoading(false)} 收尾已在调用点先行，不依赖本方法成败。 */
    private void notifyLoadError(Exception e) {
        String detail = e.getMessage() == null || e.getMessage().isEmpty() ? e.toString() : e.getMessage();
        notifyUser(AstNotification.NotificationType.ERROR,
                AstMessages.get("crudpage.load-error-title"),
                AstMessages.getFmt("crudpage.load-error", detail));
        fireOnLoadError(e);
    }

    // ==================== 声明式筛选通道 ====================

    /**
     * 声明式筛选：按规格自动建 {@link AstFilterBar} 占 filter 槽并接线——
     * 查询/回车/重置（FilterBar 自带，经 onQuery 链）→ 参数快照 → 页号回 1 →
     * loader 模式重载第 1 页 / 内存模式重新过滤切片。与自备 {@code setFilter} 互斥（后设者占槽）。
     *
     * @param specs 字段规格（非 null；元素约束见 AstFilterBar）
     * @return this（链式）
     * @throws IllegalArgumentException specs 为 null
     */
    public AstCrudPage setFilterFields(AstFilterBar.FilterFieldSpec... specs) {
        if (specs == null) throw new IllegalArgumentException("specs must not be null");
        filterBar = new AstFilterBar(specs);
        filterBar.setOnQuery(new Runnable() {
            public void run() { onFilterQuery(); }
        });
        setFilter(filterBar);
        return this;
    }

    /** FilterBar onQuery 落点：快照参数 → 回第 1 页（双模式各自装载）。 */
    private void onFilterQuery() {
        filterParams = filterBar.collectParams();
        restartAtFirstPage();
    }

    /** 最近一次查询的筛选参数快照（无 FilterBar 或未查询过为空 Map；永不为 null）。 */
    public Map<String, Object> currentFilterParams() {
        return new LinkedHashMap<String, Object>(filterParams);
    }

    /**
     * 当前声明式筛选条（W17-T2 转正——包私有测试钩子 {@code getFilterBarForTest} 与本方法
     * <b>同源同一字段</b>，测试钩子保留为别名转发，二者恒返回同一实例）。未配声明式筛选
     * 通道（{@link #setFilterFields} 未调）返回 null。读回后可走 {@link AstFilterBar} 公开
     * API（{@code setOptions}/{@code setOnQuery} 等）；字段值回填请优先 {@link #setFilterValues}
     * （自带查询链路联动）。
     *
     * @return 当前筛选条；未配置返回 null
     */
    public AstFilterBar getFilterBar() { return filterBar; }

    /**
     * 程序化回填筛选值（W17-T2）：按「标签 → 值」逐字段写入 {@link AstFilterBar} 对应控件
     * （典型用途：恢复已保存的筛选状态），随后走<b>与查询按钮同一链路</b>——参数快照
     * （{@link #currentFilterParams()} 随之反映）→ 页号回 1 → 双模式重载（loader 异步重取 /
     * 内存重新过滤切片）。值类型口径（按字段控件类型，与 FilterBar 收集/复位语义对齐）：
     * <ul>
     *   <li>文本类字段（TEXT/NUMBER，内嵌 {@code AstInput}）：{@code String.valueOf} 落框；
     *       Number 值按数值规范化落框（18.0 → "18"，与内存过滤数值包含同式）；null → 清空。</li>
     *   <li>下拉字段（SELECT，{@code AstSelect}）：值落选中项（未在选项内由 AstSelect 既有
     *       口径忽略）；null → 清空选择。</li>
     *   <li>日期字段（DATE，{@code AstDatePicker}）：{@link LocalDate} 或 {@code yyyy-MM-dd}
     *       串（其余类型 IllegalArgumentException 附标签与值）；null → 清除。</li>
     * </ul>
     * <b>未命中标签静默 no-op</b>（composite 增量口惯例，越界跳过同款）；映射中缺席的字段
     * 保持原值不动（整条回默认请用 {@link #resetFilter()}）。
     *
     * <p><b>部分失败语义（写死）</b>：逐条写入按映射迭代序执行——<b>靠后条目抛
     * IllegalArgumentException 时（DATE 值类型非法），靠前条目已写入的字段值保持不动
     * （不回滚），且查询链路（快照/页 1/重载）不执行</b>——本调用要么整体走完查询链路、
     * 要么停在异常点，不存在「半写入又触发重载」的中间态（⒂-4b 行为钉）。</p>
     *
     * <p><b>挂点申报（读源裁定）</b>：标签 → 控件定位经 FilterBar 既有装配契约
     * （「标签：」行单元 + 控件同容器，与 {@link AstFilterBar#collectParams} 的键寻址同源；
     * 布局内幕依赖与 {@link AstTable} 内层表 BFS {@code findInnerTable} 同款读源取舍——
     * FilterBar 未公开字段写入口，最小侵入不为单一场景改基础件）。</p>
     *
     * @param values 标签 → 值（非 null；空 Map 为无害 no-op——仍走一次查询链路）
     * @return this（链式）
     * @throws IllegalArgumentException values 为 null；DATE 值类型非法（抛出时靠前条目
     *         已写入、查询链未走——见上文部分失败语义）
     * @throws IllegalStateException 未配声明式筛选通道（先 {@link #setFilterFields}）
     */
    public AstCrudPage setFilterValues(Map<String, Object> values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        requireFilterBar("setFilterValues");
        for (Map.Entry<String, Object> e : values.entrySet()) {
            applyFilterValue(e.getKey(), e.getValue());   // 未命中标签 no-op（composite 惯例）
        }
        onFilterQuery();                       // 与查询按钮同链路：快照 + 页 1 重载
        return this;
    }

    /**
     * 筛选复位（W17-T2）：全部字段回规格默认值（无默认即空态）并经 FilterBar 既有
     * {@code reset()} → onQuery 链联动——参数快照清空（有默认值字段则落默认值）、
     * 页号回 1、双模式重载。与筛选条自带「重置」按钮完全同语义。
     *
     * @throws IllegalStateException 未配声明式筛选通道（先 {@link #setFilterFields}）
     */
    public void resetFilter() {
        requireFilterBar("resetFilter");
        filterBar.reset();
    }

    /** 声明式筛选通道守卫（未配置 ISE——removeMemoryRows 内存模式守卫同款裁定）。 */
    private void requireFilterBar(String op) {
        if (filterBar == null) {
            throw new IllegalStateException(op + " 仅声明式筛选通道可用（先 setFilterFields 配置筛选字段）");
        }
    }

    /**
     * 按标签写单个字段值（未命中标签静默 no-op）。控件定位见 {@link #setFilterValues} 挂点申报。
     */
    private void applyFilterValue(String label, Object value) {
        if (label == null || filterBar == null) return;
        Component control = filterControlOf(label);
        if (control instanceof org.swelement.ui.AstInput) {
            ((org.swelement.ui.AstInput) control).setText(filterTextOf(value));
        } else if (control instanceof org.swelement.ui.AstSelect) {
            if (value == null) ((org.swelement.ui.AstSelect) control).clearSelection();
            else ((org.swelement.ui.AstSelect) control).setSelectedValue(value);
        } else if (control instanceof AstDatePicker) {
            AstDatePicker dp = (AstDatePicker) control;
            if (value == null) { dp.clear(); return; }
            if (value instanceof LocalDate) { dp.setDate((LocalDate) value); return; }
            if (value instanceof String) {
                try {
                    dp.setDate(LocalDate.parse(((String) value).trim()));
                } catch (java.time.format.DateTimeParseException e) {
                    throw new IllegalArgumentException(
                            "DATE filter value must be LocalDate or yyyy-MM-dd: " + label + " = " + value);
                }
                return;
            }
            throw new IllegalArgumentException(
                    "DATE filter value must be LocalDate or yyyy-MM-dd: " + label + " = " + value);
        }
        // 控件未定位到（标签未命中）→ no-op
    }

    /** 文本类字段值落框串：Number 数值规范化（18.0→"18"，与内存过滤同式）；null → 空串；其余 String.valueOf。 */
    private static String filterTextOf(Object value) {
        if (value == null) return "";
        if (value instanceof Number) return numericString(((Number) value).doubleValue());
        return String.valueOf(value);
    }

    /**
     * 标签 → FilterBar 字段控件（读源裁定见 {@link #setFilterValues}）：BFS 定位「标签：」
     * 行单元标签，就近上溯取同容器内的字段控件（AstInput/AstSelect/AstDatePicker）。
     * 未命中返回 null。
     */
    private Component filterControlOf(String label) {
        String want = label + "：";
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(filterBar);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JLabel && want.equals(((JLabel) c).getText())) {
                Container unit = c.getParent();          // labelCell → unit（控件与标签同容器链）
                for (int hop = 0; unit != null && hop < 4; hop++, unit = unit.getParent()) {
                    for (Component ch : unit.getComponents()) {
                        if (ch instanceof org.swelement.ui.AstInput || ch instanceof org.swelement.ui.AstSelect
                                || ch instanceof AstDatePicker) {
                            return ch;
                        }
                    }
                }
                return null;
            }
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    // ==================== 列设置面板（V2-1） ====================

    /**
     * 列设置面板开关（V2-1，默认 false）：true 时工具栏出现「列设置」DEFAULT 按钮，
     * 点击经 {@link AstPopover} 弹出列显示面板——每列一行 {@link org.swelement.ui.AstCheckbox}
     * （label=列标题，勾选=可见），勾选变化<b>即时生效</b>（经
     * {@link AstTable#setColumnVisible(String, boolean)} 视图层移出/恢复，<b>数据不丢</b>——
     * 恢复即回）；面板尾「恢复默认」链接按钮（textStyle）一键回全显。false 撤按钮与面板
     * （已隐藏列不自动恢复——开关只管面板在否，列状态归面板操作与表格 API）。
     *
     * <p><b>与列筛选的正交裁定（所见即所筛/所导）</b>：隐藏列<b>不参与前端筛选</b>——
     * 内存模式 {@code cellMatches} 中，参数键命中的列若被隐藏则该参数<b>被忽略</b>（不过滤
     * 任何行），「无同名列对整行任意列匹配」的回退路径也只扫可见列；loader 模式 params 照常
     * 透传（后端契约，前端不代裁）。导出口径归 {@link AstTable}（所见即所导，见其 javadoc）。
     * setColumns/setTable 重建表格后列全显、面板体随新列重建。</p>
     *
     * @param b true 开启；false 关闭（默认）
     * @return this（链式）
     */
    public AstCrudPage setColumnPanelEnabled(boolean b) {
        if (columnPanelEnabled == b) return this;
        columnPanelEnabled = b;
        if (b) {
            AstRow row = ensureToolbar();
            rebuildColumnPanelBody();
            columnPanelPopover = new AstPopover(AstMessages.get("crudpage.colpanel.title"),
                    columnPanelBody, AnimatedPopup.Direction.BELOW,
                    AstMessages.get("crudpage.colpanel.button"));
            row.add(columnPanelPopover);
        } else if (columnPanelPopover != null) {
            if (columnPanelPopover.getParent() != null) {
                columnPanelPopover.getParent().remove(columnPanelPopover);
            }
            columnPanelPopover = null;
        }
        return this;
    }

    /** 重建面板体：按当前 table 叶子列逐列一行 AstCheckbox（勾选态 = 当前列可见性）+
     *  尾部「恢复默认」链接按钮（textStyle）。setColumns/setTable 重建表格后经
     *  {@link #wireTable} 调用（新表全显 → 全勾）。 */
    private void rebuildColumnPanelBody() {
        columnPanelBody.removeAll();
        columnPanelBody.setOpaque(false);
        columnPanelBody.setLayout(new javax.swing.BoxLayout(columnPanelBody, javax.swing.BoxLayout.Y_AXIS));
        columnPanelBody.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        if (table != null) {
            for (final AstTableColumn leaf : table.getModel().getLeafColumns()) {
                final AstCheckbox cb = new AstCheckbox(leaf.title);
                cb.setSelected(table.isColumnVisible(leaf.title));
                cb.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
                cb.addItemListener(new java.awt.event.ItemListener() {
                    public void itemStateChanged(java.awt.event.ItemEvent e) {
                        table.setColumnVisible(leaf.title, cb.isSelected());   // 即时生效
                    }
                });
                columnPanelBody.add(cb);
            }
        }
        AstButton reset = new AstButton(AstMessages.get("crudpage.colpanel.reset"), AstButton.Type.PRIMARY, false);
        reset.setTextStyle(true);   // 链接按钮（textStyle 墨 AA 由 AstButton 既有断言覆盖）
        reset.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        reset.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { resetColumnsToDefault(); }
        });
        columnPanelBody.add(javax.swing.Box.createVerticalStrut(theme().getSpaceSm()));
        columnPanelBody.add(reset);
        columnPanelBody.revalidate();
        columnPanelBody.repaint();
    }

    /** 「恢复默认」落点：面板复选框全勾（ItemListener 即时驱动表格全显，幂等）。 */
    private void resetColumnsToDefault() {
        for (Component c : columnPanelBody.getComponents()) {
            if (c instanceof AstCheckbox) ((AstCheckbox) c).setSelected(true);
        }
    }

    // ==================== CRUD 操作通道 ====================

    /**
     * 新增通道：工具栏出现 PRIMARY「新增」按钮，点击回调 r。
     * 典型接法一行：{@code page.onCreate(() -> AstFormDialog.show(frame, "新增", specs, v -> { save(v); page.reload(); return true; }))}。
     *
     * @param r 新增动作（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException r 为 null；工具栏槽已被非 AstRow 组件占用时
     *         {@code IllegalStateException}
     */
    public AstCrudPage onCreate(Runnable r) {
        if (r == null) throw new IllegalArgumentException("action must not be null");
        onCreateAction = r;
        ensureCreateButton();
        return this;
    }

    /**
     * 行编辑通道：表行<b>双击</b>回调 {@code ed(table, row)}——row 为数据视图行号
     * （与 getValueAt/getSelectedRows 同索引空间；非 AstTable 原始行号，换算见类注释「行号口径」），
     * 典型接 FormDialog 回填编辑、提交后 reload。
     *
     * @param ed 编辑入口（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException ed 为 null
     */
    public AstCrudPage setRowEditor(BiConsumer<AstTable, Integer> ed) {
        if (ed == null) throw new IllegalArgumentException("editor must not be null");
        rowEditor = ed;
        return this;
    }

    /**
     * 删除通道：自动启用 MULTI 行选择 + 工具栏出现 DANGER「删除」按钮 →
     * {@code AstMessageBox.confirm}「确认删除选中的 N 行？」→ 确认后回调 cb 收选中行号、
     * 完成自动 {@link #reload}；取消不动。未选中点击删除仅提示不弹确认。回调行号 =
     * {@code getTable().getSelectedRows()} 原值——<b>数据视图行号</b>（与 getValueAt 同索引空间，
     * 可直接 {@code getTable().getValueAt(row, col)} 取所删记录；<b>非</b> AstTable 原始行号，
     * 需 raw 坐标时经门面 {@code getTable().rawRowOf(row)} 换算——表头漏斗筛选下亦正确）。
     *
     * <p><b>数据源更新责任在回调方</b>：回调收行号后须自行更新数据，否则 reload 后被删行
     * 会回来——loader 模式由回调内重取数据 + 完成后的自动 {@link #reload} 覆盖（或回调内
     * 自行 {@link #reload}）；<b>内存模式 reload 只是重切原 memoryRows，被删行必然「复活」</b>
     * ——回调内改调 {@link #removeMemoryRows}(rows)（便捷闭环，停留当前页）或 {@link #setData}
     * 重灌全量。确认期间数据被刷新（在途异步装载回填/翻页/查询）则确认作废：提示重新选择、
     * 不执行回调（防错删，见类注释）。</p>
     *
     * @param cb 删除执行体（非 null；入参为选中数据视图行号，升序）
     * @return this（链式）
     * @throws IllegalArgumentException cb 为 null
     */
    public AstCrudPage setDeleteConfirm(Consumer<int[]> cb) {
        if (cb == null) throw new IllegalArgumentException("handler must not be null");
        deleteHandler = cb;
        selectionMode = SELECTION_MULTIPLE;      // 删除通道契约：MULTI 选择
        applySelectionMode();
        ensureDeleteButton();
        return this;
    }

    /**
     * 内存模式删除便捷通道（A4 真删）：按<b>数据视图行号</b>（与 {@link #setDeleteConfirm} 回调
     * 收到的行号、{@code getSelectedRows/getValueAt} 同一索引空间）删除当前页上的<b>所见行</b>——行号经门面
     * {@code getTable().rawRowOf} 换算为表内原始行号（表内排序、表头漏斗筛选下删除的仍是所见行），
     * 删除对象取自本页切片<b>身份快照</b>（{@code sliceMemory} 落表时留档，表内 raw k ↔ 快照第 k 个内存行
     * 对象），内存全量按对象身份同步移除（Object[] 的 equals 即身份），表格经
     * {@link AstTable#removeRows(int...)} <b>手术式</b>删行：存活行的未提交编辑、脏标记与撤销
     * 历史随行保留，选中清空。<b>页号不回 1</b>（当前页重切）：后续行前移补位；末页整页删空退到
     * 新末页（中间页删空由后续行补满；与 AstTable 内建分页「保持页号、只钳越界」同口径）。越界/重复行号安全
     * 忽略（重复去重、越界跳过）。
     *
     * <p><b>过滤语义漂移</b>（按当前过滤重算的本页窗口与快照不一致——如 FilterBar 参数命中的列被隐藏，
     * 所见即所筛使该参数被忽略、而表格仍是旧切片）：仍删快照中的所见行，表格<b>整页重切</b>（宁重切不错删，
     * 总数随之按当前过滤语义重算）。表格行被直改（行数与快照不符——内存模式表格行须由本页切片灌入）时
     * 身份不可判定：<b>不删</b>、重切当前页复位并 stderr 告警。</p>
     *
     * <p>删除闭环一行式：{@code page.setDeleteConfirm(rows -> page.removeMemoryRows(rows));}
     * ——回调即删，其后的自动 {@link #reload} 在当前页重切已更新的内存全量，被删行不再「复活」
     * （reload 按其既有语义整页重灌——当前页未提交编辑与撤销历史随之清空，手术式保留只在直调本方法
     * 时可见；页不回 1、选中清空、排序下删所见行在闭环下照常成立）。</p>
     *
     * @param rows 数据视图行号（非 null；空数组为无害 no-op）
     * @return this（链式）
     * @throws IllegalArgumentException rows 为 null
     * @throws IllegalStateException 非 内存模式（loader 模式内存全量不在档——回调内请重取数据）
     */
    public AstCrudPage removeMemoryRows(int[] rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        if (memoryRows == null) {
            throw new IllegalStateException(
                    "removeMemoryRows 仅内存模式可用（先 setData；loader 模式请在删除回调中重取数据）");
        }
        if (rows.length == 0) return this;
        // 1 所见行 → 表内 raw（门面换算：排序/表头漏斗筛选/展开行下均正确）；越界跳过、去重升序
        java.util.TreeSet<Integer> raws = new java.util.TreeSet<Integer>();
        for (int r : rows) {
            try { raws.add(Integer.valueOf(table.rawRowOf(r))); }
            catch (IndexOutOfBoundsException oob) { /* 越界跳过 */ }
        }
        if (raws.isEmpty()) return this;
        int pageSize = pager.getPageSize();
        int page = pager.getCurrentPage();
        int from = (page - 1) * pageSize;
        List<Object[]> shown = pageSlice;
        if (shown == null || shown.size() != table.getModel().rawRowCount()) {
            // 表格行与本页快照脱钩（直改 getTable() 行等）：所见行身份不可判定——不删，按当前全量重切当前页复位
            LOG.warn("removeMemoryRows 已忽略：表格行与本页切片不一致（内存模式表格行"
                    + "由本页切片灌入，勿直改 getTable() 行）；已按当前内存全量重切当前页");
            resliceCurrentPage(page);
            return this;
        }
        // 2 删除对象取自本页身份快照（所见即所删——不经「过滤全量 + 页偏移」重算，过滤语义漂移不错删）
        List<Object[]> doomed = new ArrayList<Object[]>(raws.size());
        for (Integer raw : raws) doomed.add(shown.get(raw.intValue()));
        // 3 漂移判定（删前）：按当前过滤语义重算本页窗口，须与快照逐位同一身份（补位基准才可信）
        boolean inSync = sameWindow(filteredMemory(), from, pageSize, shown);
        memoryRows.removeAll(doomed);          // Object[] equals 即身份：精确移除快照中的所见行
        if (!inSync) {                         // 漂移（如 FilterBar 命中列被隐藏）：宁重切不错删
            resliceCurrentPage(page);
            return this;
        }
        // 4 手术删行 + 当前页补位（快照同步维护）
        int[] rawArr = new int[raws.size()];
        int k = 0;
        for (Integer raw : raws) rawArr[k++] = raw.intValue();
        table.removeRows(rawArr);              // 手术式：存活行编辑/脏标记/撤销随行，选中清空
        List<Object[]> kept = new ArrayList<Object[]>(shown.size());
        for (int i = 0; i < shown.size(); i++) if (!raws.contains(Integer.valueOf(i))) kept.add(shown.get(i));
        // 当前页重切：后续行前移补位（追加不动存活行键）；末页整页删空 → 退到新末页（中间页删空由后续行补满）
        List<Object[]> after = filteredMemory();
        pager.setTotal(after.size());
        dataEpoch++;
        if (page > pager.getTotalPages()) {
            pager.setCurrentPage(pager.getTotalPages());      // 页监听 → sliceMemory 装载新末页（重设快照）
        } else {
            int have = from + kept.size();
            int want = Math.min(from + pageSize, after.size());
            if (have < want) {
                List<Object[]> fill = new ArrayList<Object[]>(after.subList(have, want));
                table.addRows(fill);
                kept.addAll(fill);
            }
            pageSlice = kept;
        }
        refreshDirtyBar();
        return this;
    }

    /** 当前页整页重切（A4 终审 I3 回退路径）：按当前内存全量钳页后装载——页监听 → sliceMemory（重设快照）。 */
    private void resliceCurrentPage(int page) {
        pager.setTotal(filteredMemory().size());
        pager.setCurrentPage(Math.min(page, pager.getTotalPages()));   // 恒触发页监听（页号未变亦然）
    }

    /** 本页窗口身份校验（A4 终审 I3 漂移判定）：filtered[from, from+pageSize) 与快照逐位同一引用。 */
    private static boolean sameWindow(List<Object[]> filtered, int from, int pageSize, List<Object[]> shown) {
        if (from < 0 || from > filtered.size()) return false;
        int to = Math.min(from + pageSize, filtered.size());
        if (to - from != shown.size()) return false;
        for (int i = 0; i < shown.size(); i++) if (filtered.get(from + i) != shown.get(i)) return false;
        return true;
    }

    // ==================== 行级操作扩展（W17-T2） ====================

    /**
     * 行级操作扩展（W17-T2）：给每个可见数据行的行尾挂一组操作钮（每行 × 每标签一枚
     * SMALL DEFAULT 钮，自右向左排布），点击回调 {@code cb.accept(数据视图行号, 标签)}
     * ——行号为<b>数据视图行号</b>（与 {@code getValueAt/getSelectedRows/setRowEditor} 同一
     * 索引空间，非 AstTable 原始行号，换算见类注释「行号口径」），语义为<b>所见即所点</b>：
     * 排序/表头漏斗/翻页下钮位恒随行重排，点击的永远是所见该行的钮。再次调用即整体替换
     * （钮集按新配置重建）；本类不提供移除口（YAGNI——无调用方需求）。
     *
     * <p><b>形态申报（读源裁定）</b>：AstTable 模型 {@code setRows} 校验行宽=叶子列数
     * （追加「操作」列需全数据通路补宽，不可行）、C7 详情行为直绘不入组件层级（点击不落
     * 组件，不可行）——故操作钮取<b>内层表子件覆盖层</b>形态（真实 AstButton 子件、
     * 真实点击；几何在绘制期随行同步，滚动/排序/漏斗下恒正确）。覆盖层其余区域
     * {@code contains} 穿透——行选择/双击编辑/悬停等表格既有交互不受遮罩影响；
     * 钮区自身消费点击（<b>行尾钮区双击不触发行编辑器</b>，点击不改变行选择——与
     * {@link #setDeleteConfirm} 的选中行删除语义互不干扰）。</p>
     *
     * <p><b>z 序申报（W18-T6 读源核实现状，不改变行为）</b>：覆盖层安装期即加入内层表
     * 子件层，而单元格编辑器（双击/行编辑器打开）由内层 JTable {@code editCellAt} 在
     * <b>编辑期</b>才 {@code add()} 入列（JDK 既有行为）——Swing 先入子件居上层，故
     * <b>末列单元格编辑器打开时行尾钮区绘制于编辑器之上</b>并优先消费其矩形内的点击
     * （编辑器被钮区部分遮挡；编辑器所在单元格在行尾钮带内时视觉上有钮叠于其上）。
     * 钮区之外的编辑器区域照常收事件与输入（覆盖层 {@code contains} 穿透不拦截）——
     * 编辑本身可用，仅被钮遮挡的矩形不可点入。现状如实申报，重排 z 序（编辑器置顶等）
     * 属行为变化不在本申报内。</p>
     *
     * <p><b>与固定 CRUD 三通道的并存关系（写死）</b>：{@link #onCreate}/
     * {@link #setDeleteConfirm} 是<b>工具栏通道</b>（按钮在工具行，作用于选中行集），
     * 本方法是<b>行内通道</b>（按钮在行尾，作用于单行）——三者正交并存、互不挤占槽位，
     * 同页同时配置为预期用法（典型：工具栏「新增/删除」+ 行内「编辑/下架」）；
     * {@link #setRowEditor} 行双击编辑与行内钮并存（见上——钮区双击归钮、其余区域双击
     * 照常进编辑器）。换表（{@link #setColumns}/{@link #setTable}）随 CRUD 接线一并迁移。</p>
     *
     * @param labels 操作标签（非 null、非空；元素非 null 非空白、互不重复——重复使
     *               回调 (行序,label) 寻址歧义）
     * @param cb     点击回调（非 null；入参 = 数据视图行号 + 标签；回调异常 AstLog
     *               留痕不炸）
     * @return this（链式）
     * @throws IllegalArgumentException labels 为 null/空/含 null 或空白元素/含重复标签，
     *                                  或 cb 为 null
     */
    public AstCrudPage setRowActions(List<String> labels, BiConsumer<Integer, String> cb) {
        if (labels == null) throw new IllegalArgumentException("labels must not be null");
        if (labels.isEmpty()) throw new IllegalArgumentException("labels must not be empty");
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (String l : labels) {
            if (l == null || l.trim().isEmpty()) throw new IllegalArgumentException("label must not be null or blank");
            if (!seen.add(l)) throw new IllegalArgumentException("duplicate row action label: " + l);
        }
        if (cb == null) throw new IllegalArgumentException("callback must not be null");
        rowActionLabels = new ArrayList<String>(labels);
        rowActionHandler = cb;
        installRowActions();
        return this;
    }

    /** D1a（2026-11-30 用户实测：详情按钮与更新日期列重叠）：追加内部操作列预留钮空间。
     * 原实现钮锚定表右缘（getWidth() - rightPad），数据列恰好铺满时钮覆在最后一列文字上。
     * 现在表格最右追加一个固定宽度「操作」列（不可排序、无漏斗），钮锚定操作列内。 */
    /** 操作列预留宽（D1a：行操作钮空间——不追加真列，扩展内层表首选宽预留）。 */
    private int rowActionExtraWidth;

    private void ensureRowActionColumn() {
        if (innerTable == null || rowActionLabels == null) { rowActionExtraWidth = 0; return; }
        int btnW = 0;
        for (String label : rowActionLabels) {
            btnW += new AstButton(label, AstButton.Type.DEFAULT, false).getPreferredSize().width;
        }
        rowActionExtraWidth = btnW + (rowActionLabels.size() - 1) * theme().getSpaceInline()
                + theme().getSpaceMd() * 2;
        innerTable.revalidate();
        innerTable.repaint();
    }

    private void removeRowActionColumn() {
        rowActionExtraWidth = 0;
        if (innerTable != null) { innerTable.revalidate(); innerTable.repaint(); }
    }


    /** 摘除操作列（setRowActions(null) / 卸载路径）。 */
  /** D6：骨架行数跟随页大小（钳制 [1, 12]——空/极端页不炸）。 */
    private void syncLoadingSkeletonRows() {
        int rows = getPagination() != null ? Math.max(1, Math.min(12, getPagination().getPageSize())) : 6;
        loadingSkeleton.setRows(rows);
    }

    /**
     * 行操作钮装配（配置/换表两路汇入）：覆盖层惰性建（内层表子件；contains 穿透 +
     * 绘制期几何同步）→ 几何同步监听挂载（视口滚动/内层表尺寸）→ 钮集按当前可见行重建。
     * 内层表未定位（理论不可达——wireTable 前置）时保守不动。
     */
    private void installRowActions() {
        if (innerTable == null) return;
        if (rowActionLabels == null) {         // 未配置（含换表后）：覆盖层卸载
            if (actionsOverlay != null) { actionsOverlay.getParent().remove(actionsOverlay); }
            actionsOverlay = null;
            removeRowActionColumn();
            return;
        }
        ensureRowActionColumn();               // D1a（2026-11-30）：追加操作列预留钮空间
        if (actionsOverlay == null) {
            actionsOverlay = new JPanel(null) {
                /** 钮区外事件穿透（行选择/双击编辑等表格既有交互不受遮罩影响）。 */
                @Override public boolean contains(int x, int y) {
                    for (Component ch : getComponents()) {
                        if (ch.isVisible() && ch.getBounds().contains(x, y)) return true;
                    }
                    return false;
                }
                /** 绘制期几何同步（排序/漏斗等不发模型事件的路径兜底——钮位恒随行）。 */
                @Override protected void paintComponent(java.awt.Graphics g) {
                    super.paintComponent(g);
                    relayoutActionButtons();
                }
            };
            actionsOverlay.setOpaque(false);
            innerTable.add(actionsOverlay);
            actionsOverlay.setBounds(0, 0, innerTable.getWidth(), innerTable.getHeight());
            rowActionsResizeSync = new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) {
                    actionsOverlay.setBounds(0, 0, innerTable.getWidth(), innerTable.getHeight());
                    relayoutActionButtons();
                }
            };
            innerTable.addComponentListener(rowActionsResizeSync);
            javax.swing.JViewport vp = rowActionsViewport();
            if (vp != null) {
                vp.addChangeListener(rowActionsViewportSync = new javax.swing.event.ChangeListener() {
                    public void stateChanged(javax.swing.event.ChangeEvent e) { relayoutActionButtons(); }
                });
            }
        }
        actionsOverlay.setBounds(0, 0, innerTable.getWidth(), innerTable.getHeight());
        syncRowActionButtons();
    }

    /** 内层表所在视口（滚动同步挂点；未入滚动层级返回 null）。 */
    private javax.swing.JViewport rowActionsViewport() {
        return innerTable == null ? null
                : (javax.swing.JViewport) SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, innerTable);
    }

    /** 钮集重建（每可见数据行 × 每标签一枚 SMALL DEFAULT 钮；行序即钮的身份——所见即所点）。 */
    private void syncRowActionButtons() {
        if (actionsOverlay == null || rowActionLabels == null) return;
        actionsOverlay.removeAll();
        int rows = table == null ? 0 : table.getRowCount();
        for (int k = 0; k < rows; k++) {
            for (final String label : rowActionLabels) {
                final int dataRow = k;
                AstButton b = new AstButton(label, AstButton.Type.DEFAULT, false);
                b.setSize(SizeTier.SMALL);
                b.addActionListener(new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) {
                        try {
                            rowActionHandler.accept(Integer.valueOf(dataRow), label);
                        } catch (RuntimeException ex) {
                            LOG.warn("行操作回调异常已留痕: " + ex);
                        }
                    }
                });
                actionsOverlay.add(b);
            }
        }
        actionsOverlay.setVisible(rows > 0);
        relayoutActionButtons();
        actionsOverlay.revalidate();
        actionsOverlay.repaint();
    }

    /** 钮几何随行落位（右缘对齐、行内垂直居中；数据视图行 → 内层桥行经 {@link #innerViewRowOf}）。 */
    private void relayoutActionButtons() {
        if (actionsOverlay == null || rowActionLabels == null || innerTable == null || table == null) return;
        int rows = table.getRowCount();
        int labels = rowActionLabels.size();
        int rowH = innerTable.getRowHeight();
        int gap = theme().getSpaceInline();
        int rightPad = theme().getSpaceMd();
        java.util.List<Component> btns = new ArrayList<Component>();
        for (Component c : actionsOverlay.getComponents()) btns.add(c);
        int idx = 0;
        for (int k = 0; k < rows; k++) {
            int viewRow = innerViewRowOf(k);
            if (viewRow < 0) break;
            java.awt.Rectangle band = innerTable.getCellRect(viewRow, 0, true);
            // D1a（2026-11-30）：钮锚定数据列右缘 + 预留空间（非表右缘）——
            // 扩展内层表首选宽预留行操作钮空间，钮不覆数据列文字。
            int dataRight = innerTable.getColumnModel().getTotalColumnWidth();
            int x = dataRight + rowActionExtraWidth - rightPad;
            // 同行内自右向左排布（标签序从右往左：首标签最靠右）
            for (int li = labels - 1; li >= 0; li--) {
                Component b = btns.get(idx + li);
                java.awt.Dimension pref = b.getPreferredSize();
                x -= pref.width;
                b.setBounds(x, band.y + Math.max(0, (band.height - pref.height) / 2),
                        pref.width, pref.height);
                b.setVisible(true);
                if (li > 0) x -= gap;
            }
            idx += labels;
        }
        for (int i = idx; i < btns.size(); i++) btns.get(i).setVisible(false);   // 行数收缩：富余钮隐藏
    }

    /**
     * 数据视图行 → 内层 JTable 桥行（{@code dataRowOfInner} 的逆走——展开详情行桥位跳过，
     * 同构口径）。未命中（越界）返回 -1。
     */
    private int innerViewRowOf(int dataRow) {
        org.swelement.ui.AstTableModel m = table.getModel();
        int rows = m.viewRowCount();
        int v = 0, dataCursor = 0;
        while (v < rows) {
            if (dataCursor == dataRow) return v;
            boolean expanded = m.isExpandedView(v);   // 该数据行展开 → 详情桥行紧随其后
            v++;
            if (expanded) v++;
            dataCursor++;
        }
        return -1;
    }

    /**
     * 行选择模式（NONE/SINGLE/MULTI 常量）。NONE 经内层表 rowSelectionAllowed=false 实现
     * （AstTableModel 无 NONE 枚举值）；显式调用可覆盖 {@link #setDeleteConfirm} 的自动 MULTI。
     *
     * @param mode {@link #SELECTION_NONE}/{@link #SELECTION_SINGLE}/{@link #SELECTION_MULTIPLE}
     * @return this（链式）
     * @throws IllegalArgumentException mode 不在常量集内
     */
    public AstCrudPage setRowSelection(int mode) {
        if (mode < SELECTION_NONE || mode > SELECTION_MULTIPLE) {
            throw new IllegalArgumentException("unknown selection mode: " + mode);
        }
        selectionMode = mode;
        applySelectionMode();
        return this;
    }

    private void applySelectionMode() {
        if (table == null) return;
        table.setSelectionMode(selectionMode == SELECTION_MULTIPLE
                ? AstTable.SELECTION_MULTIPLE : AstTable.SELECTION_SINGLE);
        if (innerTable != null) {
            boolean allow = selectionMode != SELECTION_NONE;
            innerTable.setRowSelectionAllowed(allow);
            if (!allow) table.clearRowSelection();
        }
    }

    /** 工具行惰性建立/复用（用户已设 AstRow 则追加；非 AstRow 自定义工具栏 fail-fast）。 */
    private AstRow ensureToolbar() {
        if (toolbarRow != null) return toolbarRow;
        if (externalToolbar != null) {
            throw new IllegalStateException(
                    "AstCrudPage 工具栏按钮需要 AstRow 工具行；当前工具栏槽为非 AstRow 自定义组件");
        }
        toolbarRow = new AstRow();
        setToolbar(toolbarRow);
        return toolbarRow;
    }

    private void ensureCreateButton() {
        AstRow row = ensureToolbar();
        if (createButton != null) return;
        createButton = new AstButton(AstMessages.get("crudpage.create"), AstButton.Type.PRIMARY, false);
        createButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (onCreateAction != null) onCreateAction.run();
            }
        });
        row.add(createButton);
    }

    private void ensureDeleteButton() {
        AstRow row = ensureToolbar();
        if (deleteButton != null) return;
        deleteButton = new AstButton(AstMessages.get("crudpage.delete"), AstButton.Type.DANGER, true);
        deleteButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { onDeleteClicked(); }
        });
        row.add(deleteButton);
    }

    /** 删除按钮落点：无选中→提示；有选中→confirm（确认=回调+reload，取消不动）。
     *  <b>P1 竞态守卫</b>：点击时刻快照 loadSeq / filterParams 引用 / dataEpoch（每次
     *  setRows 落表递增）。confirm 的 GlassPane 模态不阻塞 EDT 上已排队的在途异步装载
     *  回填——确认时任一已变即数据已刷新，捕获期视图行号不再指向用户当初选中的记录：
     *  提示重新选择、<b>不执行回调</b>（回调签名收 int[] 行号，方案 a 以快照守卫实现
     *  签名零变化）。 */
    private void onDeleteClicked() {
        if (table == null || deleteHandler == null) return;
        final int[] selected = table.getSelectedRows();
        if (selected == null || selected.length == 0) {
            notifyUser(AstNotification.NotificationType.WARNING,
                    AstMessages.get("crudpage.delete"),
                    AstMessages.get("crudpage.delete-none"));
            return;
        }
        final int seqAtClick = loadSeq;
        final Map<String, Object> paramsAtClick = filterParams;
        final int epochAtClick = dataEpoch;
        AstMessageBox.confirm(ownerWindow(), AstMessages.getFmt("crudpage.delete-confirm", selected.length),
                new AstMessageBox.ConfirmCallback() {
                    public void onConfirm() {
                        if (seqAtClick != loadSeq || paramsAtClick != filterParams
                                || epochAtClick != dataEpoch) {
                            // 数据已刷新：旧索引作废（防错删）。复用 crudpage.delete-none
                            // （「请先选中要删除的行」——i18n 三包同步纪律，专用键
                            // crudpage.delete-stale 归 properties 批次落键后一行切换）。
                            notifyUser(AstNotification.NotificationType.WARNING,
                                    AstMessages.get("crudpage.delete"),
                                    AstMessages.get("crudpage.delete-none"));
                            return;
                        }
                        deleteHandler.accept(selected);
                        reload();
                    }
                    public void onCancel() { }
                });
    }

    /** 通知落点：页面窗口祖先为宿主（确定性，不依赖活动窗口解析）。W18-T3 owner-null
     *  守卫：页面未入窗（无 RootPaneContainer 宿主）时<b>静默跳过呈现</b>、AstLog
     *  留痕不炸调用链（AstRecordList.notifyLoadError 先例同款）——不再回退全局门面：
     *  无活动窗口场景全局门面 {@code show(activeWindow()==null)} 自身抛 IAE
     *  （AstNotification :220 owner must not be null），异常灌回回调链曾吞掉 onFailure
     *  的 {@code setLoading(false)} 收尾（加载骨架永久滞留病理，⒂-5b 未入窗钉）。 */
    private void notifyUser(AstNotification.NotificationType type, String title, String message) {
        Window w = ownerWindow();
        if (w instanceof javax.swing.RootPaneContainer) {
            AstNotification.show(w, type, title, message);
            return;
        }
        // W18-T3 owner-null 守卫：未入窗〔自检/无头〕静默跳过呈现、AstLog 留痕
        // （AstRecordList.notifyLoadError 先例同款）；不回退全局门面——无活动窗口场景
        // 其 owner==null 自身 IAE（AstNotification :220）。
        LOG.warn(title + ": " + message);
    }

    // ==================== 脏行提交通道（DirtyBar） ====================

    /**
     * 脏行提交通道开关（默认 true）：表尾「N 行已修改 [提交][放弃]」条随
     * {@code table.getDirtyRows()} 计数自动出现/消失（接线方案见类注释），提交/放弃各经
     * confirm 后 commitDirtyRows/discardDirtyRows + reload；false 时永不出现（手接路径保留）。
     */
    public AstCrudPage setDirtyBarEnabled(boolean b) {
        dirtyBarEnabled = b;
        refreshDirtyBar();
        return this;
    }

    /** 脏条刷新（三点接线汇入：编辑器属性事件/桥模型事件/自身动作路径）。 */
    private void refreshDirtyBar() {
        int n = table == null ? 0 : table.getDirtyRows().length;
        dirtyBar.update(n);
    }

    /** 脏行提交通道表尾条（warning tint 底 + 计数 + 提交/放弃）。 */
    private final class DirtyBar extends JPanel {
        final JLabel label = new JLabel();
        final AstButton commitButton = new AstButton(
                AstMessages.get("crudpage.dirty-commit"), AstButton.Type.PRIMARY, true);
        final AstButton discardButton = new AstButton(
                AstMessages.get("crudpage.dirty-discard"), AstButton.Type.DEFAULT, false);

        DirtyBar() {
            super(new BorderLayout(AstCrudPage.this.theme().getSpaceInline(), 0));
            setOpaque(false);
            commitButton.setSize(SizeTier.SMALL);
            discardButton.setSize(SizeTier.SMALL);
            label.setFont(AstCrudPage.this.theme().getFontBase());
            label.setForeground(AstCrudPage.this.theme().getTextPrimary());
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT,
                    AstCrudPage.this.theme().getSpaceInline(), 0));
            buttons.setOpaque(false);
            buttons.add(commitButton);
            buttons.add(discardButton);
            add(label, BorderLayout.CENTER);
            add(buttons, BorderLayout.EAST);
            setBorder(new EmptyBorder(AstCrudPage.this.theme().getSpaceSm(),
                    AstCrudPage.this.theme().getSpaceMd(),
                    AstCrudPage.this.theme().getSpaceSm(),
                    AstCrudPage.this.theme().getSpaceMd()));
            commitButton.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    final int n = table == null ? 0 : table.getDirtyRows().length;
                    if (n == 0) return;
                    AstMessageBox.confirm(ownerWindow(), AstMessages.getFmt("crudpage.dirty-confirm-commit", n),
                            new AstMessageBox.ConfirmCallback() {
                                public void onConfirm() {
                                    if (table != null) table.commitDirtyRows();
                                    reload();
                                }
                            });
                }
            });
            discardButton.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    final int n = table == null ? 0 : table.getDirtyRows().length;
                    if (n == 0) return;
                    AstMessageBox.confirm(ownerWindow(), AstMessages.getFmt("crudpage.dirty-confirm-discard", n),
                            new AstMessageBox.ConfirmCallback() {
                                public void onConfirm() {
                                    if (table != null) table.discardDirtyRows();
                                    reload();
                                }
                            });
                }
            });
        }

        /** 按脏行数更新可见性与文案（disabled 或 0 行时隐藏）。 */
        void update(int dirtyCount) {
            setVisible(dirtyBarEnabled && dirtyCount > 0);
            label.setText(AstMessages.getFmt("crudpage.dirty-count", dirtyCount));
        }

        /**
         * 自绘脏条背景：warning 向 fillBlank 插值 90% 的淡染底 + 圆角（radiusBase×2）；
         * -ea 下断言 textPrimary 对该淡染底的对比度。
         *
         * @param g 目标画笔
         */
        @Override protected void paintComponent(java.awt.Graphics g) {
            Color tint = ElementTheme.lerp(AstCrudPage.this.theme().getWarning(),
                    AstCrudPage.this.theme().getFillBlank(), 0.9f);
            AstCrudPage.this.assertContrast(AstCrudPage.this.theme().getTextPrimary(), tint,
                    "AstCrudPage DirtyBar 文案 on warning tint 底");
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setColor(tint);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(),
                        AstCrudPage.this.theme().getRadiusBase() * 2,
                        AstCrudPage.this.theme().getRadiusBase() * 2);
            } finally {
                g2.dispose();
            }
        }
    }

    private Window ownerWindow() {
        return SwingUtilities.getWindowAncestor(AstCrudPage.this);
    }

    // ==================== 自检（java -ea） ====================

    /** 自检入口。失败路径同样清扫顶层窗（断言红时通知弹层若在显示期，
     *  AWT 非守护线程会挂住 JVM——全量跑「超时红」的放大器），扫完再抛。 */
    public static void main(String[] args) {
        try {
            new AstCrudPage().selfCheck();
        } catch (Throwable t) {
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                try { w.dispose(); } catch (Throwable ignore) { }
            }
            throw t;
        }
    }

    /** 自检截获 System.err 用：显式 UTF-8。两参的 PrintStream 按平台默认字符集编码，英文
     *  Windows（Cp1252）上中文全成 ?，「留痕含中文文案」的断言会假失败（2026-12-07 GitHub
     *  windows-latest 实证，系统语言 en-US）。读回时同样按 UTF-8 解码。
     *  截获期间调用处还把 {@code AstLog.ENCODING_PROPERTY} 钉成 UTF-8、截获完复原：JDK 17 及
     *  更早的版本上 AstLog 问不到流自己的编码，按平台默认字符集把编不了的中文转义成反斜杠形式，
     *  截获文本里就没有原文了（2026-12-08 本地 -Dfile.encoding=windows-1252 复现）。 */
    private static java.io.PrintStream utf8Err(java.io.ByteArrayOutputStream buf) {
        try {
            return new java.io.PrintStream(buf, true, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 自检（java -ea）：守卫 IAE → 装配/双模式数据装载口径 → CRUD 三通道回调时序 →
     * DirtyBar 可见性接线 → 列设置面板（V2-1）→ W17-T2（筛选回填/重置/getFilterBar 转正/
     * 加载回调与遮罩/行级操作）→ W18-T3 未入窗失败路钉（⒂-5b：失败路无异常+回调照发+
     * 加载态必退出+stderr 留痕）等分组断言（见方法体内分组注释）。
     */
    @Override protected void selfCheck() {
        // ---- ⒂-5b W18-T3 未入窗失败路钉（owner-null 呈现守卫）：离屏构造〔不挂窗、不
        //      addNotify 的真实形态〕loader 抛异常 / null PageResult 两路。修前病理：
        //      notifyLoadError → notifyUser 全局门面回退 → AstNotification.show(owner==null)
        //      抛 IAE（AstNotification :220）→ onFailure 的 setLoading(false) 被跳过 → 加载
        //      骨架永久滞留 + 原异常被掩盖。钉：失败路无异常 + onLoadError 照发 + 加载态必
        //      退出（守卫分支亦必达）+ System.err 留痕（AstRecordList.notifyLoadError 范本）。
        //      置于自检最前：先于任何窗体可见，保 activeWindow()==null 前置（修前 IAE 复现
        //      确定性——后半程的 host/lvFrame 窗体在场会喂活全局门面、掩掉病理） ----
        {
            final java.io.ByteArrayOutputStream errA = new java.io.ByteArrayOutputStream();
            final java.io.PrintStream prevErrA = System.err;
            final String prevLogEncA = System.setProperty(AstLog.ENCODING_PROPERTY, "UTF-8");   // 与截获流一致，见 utf8Err
            System.setErr(utf8Err(errA));
            final java.util.concurrent.atomic.AtomicBoolean cbA = new java.util.concurrent.atomic.AtomicBoolean();
            final AstCrudPage offA = new AstCrudPage();   // 未入窗真实形态
            offA.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            offA.setOnLoadError(new java.util.function.Consumer<Throwable>() {
                public void accept(Throwable t) { cbA.set(true); }
            });
            offA.setDataLoader(new DataLoader() {
                public PageResult load(int p, int ps, Map<String, Object> params) {
                    throw new RuntimeException("boom（W18-T3 未入窗失败路钉）");
                }
            });
            boolean offASettled = false;
            for (int i = 0; i < 40 && !offASettled; i++) { sleep(100); offASettled = cbA.get(); }
            System.setErr(prevErrA);
            if (prevLogEncA == null) System.clearProperty(AstLog.ENCODING_PROPERTY);
            else System.setProperty(AstLog.ENCODING_PROPERTY, prevLogEncA);
            String errAText = new String(errA.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            assert offASettled : "未入窗失败路应照发 onLoadError（呈现静默跳过不得炸回调链）";
            assert !offA.loadingCard.isVisible() && offA.getTable().isVisible()
                    : "失败路加载态必须退出（收尾不依赖呈现——守卫分支亦必达）";
            assert errAText.contains("AstCrudPage:")
                    && errAText.contains(AstMessages.get("crudpage.load-error-title"))
                    : "未入窗失败路应 AstLog 留痕（静默跳过呈现）";
            assert !errAText.contains("IllegalArgumentException")
                    : "未入窗失败路不得抛 IAE（修前 AstNotification :220 病理）, got " + errAText;
            // null PageResult 同构路（契约：null 按异常路径处理——修前该路无 setLoading(false)，
            // 与 IAE 跳过同族的骨架滞留）
            final java.io.ByteArrayOutputStream errB = new java.io.ByteArrayOutputStream();
            System.setErr(new java.io.PrintStream(errB, true));
            final java.util.concurrent.atomic.AtomicBoolean cbB = new java.util.concurrent.atomic.AtomicBoolean();
            final AstCrudPage offB = new AstCrudPage();
            offB.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            offB.setOnLoadError(new java.util.function.Consumer<Throwable>() {
                public void accept(Throwable t) { cbB.set(true); }
            });
            offB.setDataLoader(new DataLoader() {
                public PageResult load(int p, int ps, Map<String, Object> params) { return null; }
            });
            boolean offBSettled = false;
            for (int i = 0; i < 40 && !offBSettled; i++) { sleep(100); offBSettled = cbB.get(); }
            System.setErr(prevErrA);
            String errBText = errB.toString();
            assert offBSettled : "null PageResult 失败路应照发 onLoadError";
            assert !offB.loadingCard.isVisible() && offB.getTable().isVisible()
                    : "null PageResult 失败路加载态必须退出（收尾必达）";
            assert errBText.contains("AstCrudPage:") : "null 失败路应 AstLog 留痕";
            assert !errBText.contains("IllegalArgumentException") : "null 失败路不得抛 IAE";
        }

        // ---- ⑴ 守卫（IAE） ----
        boolean threw = false;
        try { new AstCrudPage().setColumns((AstTableColumn[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setColumns(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setColumns(new AstTableColumn[0]); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setColumns(空数组) 应 IAE"; threw = false;
        try { new AstCrudPage().setData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setData(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setDataLoader(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDataLoader(null) 应 IAE"; threw = false;
        try { new AstCrudPage().onCreate(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "onCreate(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setRowEditor(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRowEditor(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setDeleteConfirm(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDeleteConfirm(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setFilterFields((AstFilterBar.FilterFieldSpec[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setFilterFields(null) 应 IAE"; threw = false;
        try { new AstCrudPage().setRowSelection(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRowSelection(未知模式) 应 IAE"; threw = false;
        // P3：table 槽须为 AstTable（非 AstTable 旧路径=装入但不接线 → getTable 与槽内容
        // 脱钩的幽灵表，构造期拦截）
        try { new AstCrudPage().setTable(new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTable(非 AstTable) 应 IAE"; threw = false;
        try { new AstCrudPage().setTable(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTable(null) 应 IAE（基类语义保持）";

        // ---- ⑴.5 W11 getter 钉：getSelectedRowData 数据视图行值读回 ----
        AstCrudPage gp = new AstCrudPage();
        gp.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        java.util.List<Object[]> grows = new java.util.ArrayList<Object[]>();
        grows.add(new Object[]{ "甲", Integer.valueOf(1) });
        grows.add(new Object[]{ "乙", Integer.valueOf(2) });
        gp.setData(grows);
        gp.setRowSelection(SELECTION_SINGLE);
        gp.getTable().setSelectedRow(1);
        assert java.util.Arrays.equals(gp.getSelectedRowData(), new Object[]{ "乙", Integer.valueOf(2) })
                : "getSelectedRowData 读回（数据视图行值）";
        gp.getTable().setSelectedRow(-1);
        assert gp.getSelectedRowData() == null : "无选择 getSelectedRowData null";

        // ---- ⑵ 构造占槽：table=自动 AstTable、pagination=自动 AstPagination、无 CRUD 按钮无脏条 ----
        AstCrudPage page = new AstCrudPage();
        assert page.getTable() != null && page.getTable() instanceof AstTable
                : "构造后 table 槽应自动建 AstTable, got " + page.getTable();
        assert page.getPagination() != null && page.getPagination() instanceof AstPagination
                : "构造后 pagination 槽应自动建 AstPagination";
        assert page.currentFilterParams().isEmpty() : "未配筛选时 currentFilterParams 应为空 Map";
        assert findButtonByText(page, AstMessages.get("crudpage.create")) == null
                : "未配 onCreate 不应出现「新增」按钮";
        assert findButtonByText(page, AstMessages.get("crudpage.delete")) == null
                : "未配 setDeleteConfirm 不应出现「删除」按钮";
        assert !page.dirtyBar.isVisible() : "无脏行时 DirtyBar 不应可见";

        // ---- ⑶ 内存模式：setData 全量 + 前端切片翻页 ----
        page.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        page.setData(genRows(25));
        assert page.getPagination().getTotalCount() == 25
                : "内存模式 total=25, got " + page.getPagination().getTotalCount();
        assert page.getTable().getRowCount() == 10 : "首屏应 10 行, got " + page.getTable().getRowCount();
        awaitCell(page, "行1", "首行 行1");
        page.getPagination().setCurrentPage(2);
        assert page.getTable().getRowCount() == 10 && "行11".equals(page.getTable().getValueAt(0, 0))
                : "第 2 页应 行11 起, got " + page.getTable().getValueAt(0, 0);
        page.getPagination().setCurrentPage(3);
        assert page.getTable().getRowCount() == 5 && "行21".equals(page.getTable().getValueAt(0, 0))
                : "第 3 页应 5 行且 行21 起";
        page.getPagination().setCurrentPage(1);
        awaitCell(page, "行1", "回第 1 页");

        // ---- ⑷ FilterBar 接线（内存模式前端过滤）：查询→第 1 页+包含匹配；reset→回默认 ----
        page.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT));
        JTextComponent kw = findText(page.getFilterBarForTest());
        assert kw != null : "应能定位 FilterBar TEXT 内嵌文本框";
        kw.setText("行1");
        AstButton queryBtn = findPrimaryButton(page.getFilterBarForTest());
        assert queryBtn != null : "应能定位 FilterBar 查询按钮";
        queryBtn.doClick();
        assert page.getPagination().getCurrentPage() == 1 : "查询后应回第 1 页";
        assert page.getPagination().getTotalCount() == 11
                : "「行1」包含匹配应 11 行（行1、行10..行19）, got " + page.getPagination().getTotalCount();
        assert page.getTable().getRowCount() == 10 : "过滤后第 1 页 10 行";
        awaitCell(page, "行1", "过滤后首行 行1");
        Map<String, Object> snap = page.currentFilterParams();
        assert "行1".equals(snap.get("名称")) : "currentFilterParams 应为查询快照, got " + snap;
        AstButton resetBtn = findDefaultButton(page.getFilterBarForTest());
        resetBtn.doClick();
        assert page.getPagination().getTotalCount() == 25 : "重置后应回全量 25";
        assert page.currentFilterParams().isEmpty() : "重置后快照为空";

        // ---- ⑸ 交互宿主窗口（通知/confirm 弹层/编辑会话需要宿主；后续全部用例共用） ----
        javax.swing.JFrame host = new javax.swing.JFrame("CrudPage SC");
        host.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        host.getContentPane().setLayout(new BorderLayout());
        host.getContentPane().add(page, BorderLayout.CENTER);
        host.setSize(760, 520);
        host.setVisible(true);

        // ---- ⑹ loader 模式：page/pageSize/params 精确透传 + totalCount 驱动分页 + 翻页 ----
        final List<int[]> calls = new ArrayList<int[]>();
        final List<Map<String, Object>> callParams = new ArrayList<Map<String, Object>>();
        final RuntimeException[] boom = { null };
        page.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                if (boom[0] != null) throw boom[0];
                calls.add(new int[]{ p, ps });
                callParams.add(new LinkedHashMap<String, Object>(params));
                List<Object[]> rows = new ArrayList<Object[]>();
                for (int i = 1; i <= ps; i++) rows.add(new Object[]{ "页" + p + "行" + i, i });
                return new PageResult(rows, 42);
            }
        });
        sleep(400);
        assert calls.size() == 1 && calls.get(0)[0] == 1 && calls.get(0)[1] == 10
                : "loader 首载应 load(1,10), got " + Arrays.deepToString(calls.toArray());
        assert page.getPagination().getTotalCount() == 42 : "totalCount=42 驱动分页, got " + page.getPagination().getTotalCount();
        assert page.getPagination().getTotalPages() == 5 : "42/10 → 5 页, got " + page.getPagination().getTotalPages();
        assert page.getTable().getRowCount() == 10 : "loader 页行灌表";
        awaitCell(page, "页1行1", "loader 首行");
        page.getPagination().setCurrentPage(3);
        sleep(400);
        assert calls.size() == 2 && calls.get(1)[0] == 3 : "翻页应 load(3,...), got " + Arrays.deepToString(calls.toArray());
        awaitCell(page, "页3行1", "第 3 页内容");

        // ---- ⑺ loader 模式查询带 params：查询→第 1 页 + 快照透传 ----
        kw.setText("页3");
        queryBtn.doClick();
        sleep(400);
        assert calls.get(calls.size() - 1)[0] == 1 : "查询应回第 1 页, got " + Arrays.deepToString(calls.toArray());
        assert "页3".equals(callParams.get(callParams.size() - 1).get("名称"))
                : "查询 params 应透传, got " + callParams.get(callParams.size() - 1);
        assert "页3".equals(page.currentFilterParams().get("名称")) : "currentFilterParams 快照";

        // ---- ⑻ loader 抛异常：AstNotification error、不动当前数据、后续可恢复 ----
        final int rowsBefore = page.getTable().getRowCount();
        final String cellBefore = String.valueOf(page.getTable().getValueAt(0, 0));
        boom[0] = new RuntimeException("boom（CrudPage 自检异常路径）");
        page.getPagination().setCurrentPage(2);
        sleep(400);
        assert page.getTable().getRowCount() == rowsBefore : "异常后行数不变, got " + page.getTable().getRowCount();
        assert cellBefore.equals(String.valueOf(page.getTable().getValueAt(0, 0))) : "异常后数据不变";
        assert page.getPagination().getCurrentPage() == 2 : "异常路径停留请求页 2";
        boom[0] = null;
        page.reload();
        sleep(400);
        awaitCell(page, "页2行1", "异常恢复后 reload 正常");

        // ---- ⑼ 模式切换：setData 后 loader 失效（后者生效）+ 页号回 1 ----
        // 前置：经 FilterBar 重置清掉 ⑦ 的筛选快照（「名称=页3」会把内存行 全滤空——
        //       筛选跨模式持久是既定语义：currentFilterParams 即当前查询）。
        resetBtn.doClick();
        sleep(400);
        assert page.currentFilterParams().isEmpty() : "重置后筛选快照为空";
        // B6 立项项（2026-11-03 落地）：满载下固定墙钟窗漏窗假红——快照前先等在途
        // 装载静默（两段 100ms 无增长即静默，上限 4s），期望式断言改轮询上限窗
        for (int i = 0; i < 40; i++) {
            int s0 = calls.size();
            sleep(100);
            if (calls.size() == s0) break;
        }
        int callsBeforeSwitch = calls.size();
        page.setData(genRows(25));
        assert page.getPagination().getCurrentPage() == 1 : "模式切换页号回 1";
        awaitCell(page, "行1", "内存接管首行 行1");
        sleep(300);
        assert calls.size() == callsBeforeSwitch : "setData 后 loader 不应再被调用, got +" + (calls.size() - callsBeforeSwitch);
        page.getPagination().setCurrentPage(2);
        awaitCell(page, "行11", "内存翻页恢复");
        page.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ "L" + p, 1 });
                return new PageResult(rows, 1);
            }
        });
        boolean loaderTookOver = false;
        for (int i = 0; i < 40 && !loaderTookOver; i++) {
            sleep(100);
            loaderTookOver = "L1".equals(page.getTable().getValueAt(0, 0));
        }
        assert loaderTookOver : "loader 再接管首行 L1, got " + page.getTable().getValueAt(0, 0);
        assert page.getPagination().getCurrentPage() == 1 : "loader 切入页号回 1";

        // ---- ⑼-2 P1 竞态：confirm 开着时在途异步装载回填换数据 → 确认不得把旧索引交回调 ----
        // 场景合成：慢装载（CountDownLatch 门控）在途时选中行并点删除（捕获旧视图行号）→
        // confirm 弹层开着（GlassPane 模态不阻塞 EDT 队列）→ 放行装载 → onSuccess setRows
        // 换数据（行号 0 已指向不同记录）→ 点确认。旧索引若交回调即「删错行」。
        final CountDownLatch slowGate = new CountDownLatch(1);
        final int[] slowCalls = { 0 };
        page.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                if (slowCalls[0]++ == 0) {
                    return new PageResult(genRows(ps), 42);      // 首载：行1..行10 立即回
                }
                try { slowGate.await(5, TimeUnit.SECONDS); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                List<Object[]> rows = new ArrayList<Object[]>();
                for (int i = 1; i <= ps; i++) rows.add(new Object[]{ "刷新行" + p + "-" + i, i });
                return new PageResult(rows, 42);
            }
        });
        boolean p1FirstLoaded = false;
        for (int i = 0; i < 40 && !p1FirstLoaded; i++) {
            sleep(100);
            p1FirstLoaded = "行1".equals(page.getTable().getValueAt(0, 0));
        }
        assert p1FirstLoaded : "P1 前置：首载行1, got " + page.getTable().getValueAt(0, 0);
        final List<int[]> staleDeleted = new ArrayList<int[]>();
        page.setDeleteConfirm(new Consumer<int[]>() {
            public void accept(int[] rawRows) { staleDeleted.add(rawRows.clone()); }
        });
        AstButton p1DeleteBtn = findButtonByText(page, AstMessages.get("crudpage.delete"));
        assert p1DeleteBtn != null : "P1 前置：删除按钮在位";
        page.getTable().setSelectedRows(new int[]{ 0, 2 });     // 选中 行1、行3（视图行号）
        page.reload();                                          // 慢装载 #2 在途（阻塞于 slowGate）
        final String selBefore = String.valueOf(page.getTable().getValueAt(0, 0));
        p1DeleteBtn.doClick();                                  // confirm 弹层（此刻捕获旧索引）
        AstButton staleOk = null;
        for (int i = 0; i < 40 && staleOk == null; i++) { sleep(100); staleOk = findDialogPrimaryButton(); }
        assert staleOk != null : "P1：confirm 应弹出";
        slowGate.countDown();                                   // confirm 开着：在途回填换数据
        boolean applied = false;
        for (int i = 0; i < 40 && !applied; i++) {
            sleep(100);
            applied = "刷新行1-1".equals(String.valueOf(page.getTable().getValueAt(0, 0)));
        }
        assert applied : "P1：confirm 期间在途回填应换数据（合成回填路径）";
        assert !selBefore.equals(String.valueOf(page.getTable().getValueAt(0, 0)))
                : "P1 前置：行号 0 已指向不同记录（旧索引即错删）";
        int notifyBefore = countNotificationCards();
        staleOk.doClick();                                      // 确认 → 旧索引指向新数据
        sleep(400);
        boolean warned = false;
        for (int i = 0; i < 20 && !warned; i++) {
            if (countNotificationCards() > notifyBefore) warned = true;
            else sleep(100);
        }
        assert warned : "P1：数据已刷新时确认应出现提示（Notification 卡片）";
        assert staleDeleted.isEmpty()
                : "P1：数据已刷新，回调不得收到旧索引, got " + Arrays.deepToString(staleDeleted.toArray());
        // 绿路（防过拦）：无在途装载/数据未变时，确认照常回调索引
        page.getTable().setSelectedRows(new int[]{ 1 });
        p1DeleteBtn.doClick();
        AstButton greenOk = null;
        for (int i = 0; i < 40 && greenOk == null; i++) { sleep(100); greenOk = findDialogPrimaryButton(); }
        assert greenOk != null : "P1 绿路：confirm 应弹出";
        greenOk.doClick();
        sleep(400);
        assert staleDeleted.size() == 1 && staleDeleted.get(0).length == 1 && staleDeleted.get(0)[0] == 1
                : "P1 绿路：数据未变时确认应照常回调选中索引, got "
                + Arrays.deepToString(staleDeleted.toArray());

        // ---- ⑽ CRUD·onCreate：PRIMARY「新增」按钮 → 回调 ----
        page.setData(genRows(25));
        final int[] created = { 0 };
        page.onCreate(new Runnable() { public void run() { created[0]++; } });
        AstButton createBtn = findButtonByText(page, AstMessages.get("crudpage.create"));
        assert createBtn != null && createBtn.getType() == AstButton.Type.PRIMARY.ordinal() : "onCreate 后应出现 PRIMARY 新增按钮";
        createBtn.doClick();
        assert created[0] == 1 : "新增按钮应触发回调, got " + created[0];

        // ---- ⑾ setRowEditor：双击回调 (table, rawRow)；单击不触发 ----
        final List<int[]> edited = new ArrayList<int[]>();
        page.setRowEditor(new BiConsumer<AstTable, Integer>() {
            public void accept(AstTable t, Integer rawRow) { edited.add(new int[]{ rawRow }); }
        });
        JTable inner = findInnerTable(page.getTable());
        assert inner != null : "应能定位内层 JTable";
        dispatchDoubleClick(inner, 1);
        assert edited.size() == 1 && edited.get(0)[0] == 1
                : "双击行 1 应回调 rawRow=1, got " + edited;
        dispatchDoubleClick(inner, 0);
        assert edited.size() == 2 && edited.get(1)[0] == 0 : "双击行 0 回调 rawRow=0";
        dispatchSingleClick(inner, 2);
        assert edited.size() == 2 : "单击不应触发 rowEditor, got " + edited.size();

        // ---- ⑿ setDeleteConfirm：MULTI 选择 + DANGER 删除按钮 + confirm 接受/取消两路 + 完成后 reload ----
        final List<int[]> deleted = new ArrayList<int[]>();
        page.setDeleteConfirm(new Consumer<int[]>() {
            public void accept(int[] rawRows) { deleted.add(rawRows.clone()); }
        });
        AstButton deleteBtn = findButtonByText(page, AstMessages.get("crudpage.delete"));
        assert deleteBtn != null && deleteBtn.getType() == AstButton.Type.DANGER.ordinal() : "setDeleteConfirm 后应出现 DANGER 删除按钮";
        assert inner.getSelectionModel().getSelectionMode()
                == javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
                : "setDeleteConfirm 应自动启用 MULTI 选择, got " + inner.getSelectionModel().getSelectionMode();
        awaitRowsMin(page, 3, "⑿删除选择前");   // B6：同族竞态门
        page.getTable().setSelectedRows(new int[]{ 0, 2 });
        deleteBtn.doClick();
        AstButton confirmOk = null;
        for (int i = 0; i < 40 && confirmOk == null; i++) { sleep(100); confirmOk = findDialogPrimaryButton(); }
        assert confirmOk != null : "删除应弹 confirm 对话框";
        confirmOk.doClick();
        sleep(400);
        assert deleted.size() == 1 && deleted.get(0).length == 2
                && deleted.get(0)[0] == 0 && deleted.get(0)[1] == 2
                : "确认后回调应收到选中 rawRows {0,2}, got " + Arrays.deepToString(deleted.toArray());
        page.getTable().setSelectedRows(new int[]{ 1 });
        deleteBtn.doClick();
        AstButton confirmCancel = null;
        for (int i = 0; i < 40 && confirmCancel == null; i++) { sleep(100); confirmCancel = findDialogDefaultButton(); }
        assert confirmCancel != null : "取消路对话框";
        confirmCancel.doClick();
        sleep(400);
        assert deleted.size() == 1 : "取消不应回调, got " + deleted.size();

        // ---- ⒓-2 P2 + A4 真删：removeMemoryRows 按视图行号移除且不「复活」——经 AstTable.removeRows
        //      手术（页号不回 1·当前页重切补位·存活行编辑/脏标记/撤销随行·选中清空·脏条刷新） ----
        try { page.removeMemoryRows(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "removeMemoryRows(null) 应 IAE"; threw = false;
        // A4 本段（含其前置翻页、过滤复核与闭环确认点击）整段收进 EDT（edt()）。根因（实证）：自检主线程
        // 直改/直读活表违反「公开方法仅 EDT」契约——桥行映射缓存的惰性重建（AstTableBridgeModel.syncBridgeMap）
        // 先读 viewRowCount、末尾再读 viewGen 落戳，主线程改表与 EDT 绘制交错时会把半更新态的行数连同
        // 最新代数一起缓存，陈旧行数一直留存到下一次结构变更（症状：EDT 绘制 IOOBE row 8/9、首格持续
        // <empty>、getValueAt(0,0) 抛 row 0）。确认框回调在点击线程同步执行（AstDialog.finish），故确认
        // 按钮亦在 EDT 点击；edt() 内 AssertionError 经 RuntimeException 包装上抛，自检照红
        edt(new Runnable() { public void run() {
            AstTable t = page.getTable();
            page.getPagination().setCurrentPage(2);      // 第 2 页：行11..行20
            assert "行11".equals(t.getValueAt(0, 0)) : "P2 前置：第 2 页 行11, got " + t.getValueAt(0, 0);
            t.setValueAt(1, 1, Integer.valueOf(1200));   // 存活行 行12（raw1）的未提交编辑
            t.setSelectedRows(new int[]{ 0, 2 });
            page.removeMemoryRows(new int[]{ 0, 2 });    // 视图行 0、2 = 行11、行13
            assert page.getPagination().getCurrentPage() == 2
                    : "A4：删除后页号不回 1（当前页重切）, got " + page.getPagination().getCurrentPage();
            assert page.getPagination().getTotalCount() == 23
                    : "内存全量应 25-2=23, got " + page.getPagination().getTotalCount();
            assert t.getRowCount() == 10 && "行12".equals(t.getValueAt(0, 0))
                    && "行14".equals(t.getValueAt(1, 0)) && "行22".equals(t.getValueAt(9, 0))
                    : "A4：当前页重切补位（后续行前移满 10 行：行12,行14..行22）, got rows="
                    + t.getRowCount() + " 首格=" + t.getValueAt(0, 0);
            assert Integer.valueOf(1200).equals(t.getValueAt(0, 1)) && t.isRowDirty(0) && t.canUndo()
                    : "A4 手术式：存活行 行12 的未提交编辑/脏标记/撤销历史随行保留（整页 setRows 重切会清场）, got "
                    + t.getValueAt(0, 1);
            assert page.dirtyBar.isVisible()
                    && AstMessages.getFmt("crudpage.dirty-count", 1).equals(page.dirtyBar.label.getText())
                    : "A4：删行后脏条按存活脏行刷新（1 行）, got " + page.dirtyBar.label.getText();
            assert t.getSelectedRows().length == 0 : "A4：删除后选中清空";
            // 被删行确已从内存全量消失（过滤单行计数）、未选行保留
            kw.setText("行11"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 0 : "行11 应已删除";
            kw.setText("行13"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 0 : "行13 应已删除";
            kw.setText("行12"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 1 : "未选行 行12 应保留";
            resetBtn.doClick();
            assert page.getPagination().getTotalCount() == 23 : "重置后全量 23";
            // 原 B6 竞态门 awaitRowsMin（主线程轮询行数）在 EDT 同步段内不再需要：重置即同步重切
            assert t.getRowCount() == 10 : "重置后第 1 页 10 行（闭环删除前置）, got " + t.getRowCount();
        }});
        // 闭环链路（A4：停留当前页）：第 2 页 setDeleteConfirm 回调内 removeMemoryRows → 自动 reload
        // 重切新全量——页号不回 1、被删行不复活
        final List<int[]> memDeleted = new ArrayList<int[]>();
        edt(new Runnable() { public void run() {
            page.getPagination().setCurrentPage(2);      // 23 行全量第 2 页：行12,行14..行22
            assert "行12".equals(page.getTable().getValueAt(0, 0))
                    : "闭环前置：第 2 页首行 行12, got " + page.getTable().getValueAt(0, 0);
            page.setDeleteConfirm(new Consumer<int[]>() {
                public void accept(int[] rows) {
                    memDeleted.add(rows.clone());
                    page.removeMemoryRows(rows);         // 回调方负责更新数据源（内存模式便捷通道）
                }
            });
            page.getTable().setSelectedRows(new int[]{ 4, 5 });   // 视图行 4、5 = 行17、行18
            deleteBtn.doClick();                         // confirm 弹层（点击期捕获选中行号）
        }});
        AstButton memOk = null;
        for (int i = 0; i < 40 && memOk == null; i++) { sleep(100); memOk = findDialogPrimaryButton(); }
        assert memOk != null : "闭环删除 confirm 应弹出";
        final AstButton memOkBtn = memOk;
        edt(new Runnable() { public void run() {
            memOkBtn.doClick();                          // 确认 → 回调（removeMemoryRows）+ 自动 reload，同步于 EDT
            assert memDeleted.size() == 1 && memDeleted.get(0).length == 2
                    && memDeleted.get(0)[0] == 4 && memDeleted.get(0)[1] == 5
                    : "闭环回调应收视图行 {4,5}, got " + Arrays.deepToString(memDeleted.toArray());
            assert page.getPagination().getTotalCount() == 21
                    : "回调内 removeMemoryRows + 自动 reload 后不复活：全量应 21, got "
                    + page.getPagination().getTotalCount();
            assert page.getPagination().getCurrentPage() == 2
                    : "A4：闭环删除后停留第 2 页（不回 1）, got " + page.getPagination().getCurrentPage();
            assert "行12".equals(page.getTable().getValueAt(0, 0)) && "行19".equals(page.getTable().getValueAt(4, 0))
                    : "A4：闭环删除后第 2 页重切（首行仍 行12、视图行 4 前移为 行19）, got "
                    + page.getTable().getValueAt(0, 0) + "/" + page.getTable().getValueAt(4, 0);
            kw.setText("行17"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 0 : "被删行 行17 不应复活";
            kw.setText("行18"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 0 : "被删行 行18 不应复活";
            resetBtn.doClick();
        }});
        sleep(400);                                      // 确认框淡出收尾（后续 confirm 定位不撞残卡）
        // A4：表内排序下按所见行删除——数据视图行经门面 rawRowOf 换算表内原始行
        // （旧实现按「当前页偏移 + 视图行号」映射切片，排序后误删切片首行 行1）
        edt(new Runnable() { public void run() {
            AstTable t = page.getTable();
            assert "行1".equals(t.getValueAt(0, 0)) : "排序删前置：第 1 页首行 行1, got " + t.getValueAt(0, 0);
            t.setSort(1, org.swelement.ui.AstTableModel.SortDir.DESC);
            assert "行10".equals(t.getValueAt(0, 0))
                    : "排序删前置：第 1 页按数量降序首行 行10, got " + t.getValueAt(0, 0);
            page.removeMemoryRows(new int[]{ 0 });       // 删所见首行 行10
            assert page.getPagination().getTotalCount() == 20
                    : "排序删：全量 21-1=20, got " + page.getPagination().getTotalCount();
            assert "行12".equals(t.getValueAt(0, 0))
                    : "排序删：补位行 行12 入页并按降序居首, got " + t.getValueAt(0, 0);
            t.setSort(1, org.swelement.ui.AstTableModel.SortDir.NONE);
            kw.setText("行10"); queryBtn.doClick();
            assert page.getPagination().getTotalCount() == 0 : "A4：排序下删的是所见行 行10（非切片首行）";
            resetBtn.doClick();
            assert "行1".equals(t.getValueAt(0, 0)) : "A4：排序删后 行1 仍在（未被误删）, got " + t.getValueAt(0, 0);
        }});
        // A4：整页删空两分支（EDT 收口理由同 ⒓-2）——中间页删空由后续行补满（页号不动）；末页整页删空
        // 退到新末页（AstTable 内建分页「保持页号、只钳越界」同口径）
        edt(new Runnable() { public void run() {
            AstCrudPage pg = new AstCrudPage();
            pg.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            pg.setData(genRows(25));
            pg.getPagination().setCurrentPage(2);        // 中间页：行11..行20
            pg.removeMemoryRows(new int[]{ 0, 1, 2, 3, 4, 5, 6, 7, 8, 9 });
            assert pg.getPagination().getCurrentPage() == 2 && pg.getPagination().getTotalCount() == 15
                    && pg.getTable().getRowCount() == 5 && "行21".equals(pg.getTable().getValueAt(0, 0))
                    : "A4：中间页整页删空由后续行补满（页 2·5 行·行21 起）, got page="
                    + pg.getPagination().getCurrentPage() + " rows=" + pg.getTable().getRowCount();
            pg.removeMemoryRows(new int[]{ 0, 1, 2, 3, 4 });   // 此刻页 2 即末页（行21..行25）：整页删空
            assert pg.getPagination().getCurrentPage() == 1 && pg.getPagination().getTotalCount() == 10
                    && pg.getTable().getRowCount() == 10 && "行1".equals(pg.getTable().getValueAt(0, 0))
                    : "A4：末页整页删空退到新末页（页 1·10 行·行1 起）, got page="
                    + pg.getPagination().getCurrentPage() + " rows=" + pg.getTable().getRowCount();
        }});
        // A4 终审 I2/I3：删除对象按「所见行身份」定位——视图行经门面 rawRowOf 换算（表头漏斗筛选下
        // 模型视图换算错位，曾删错记录）；内存对象取自本页切片身份快照，过滤语义漂移（FilterBar 命中列
        // 被隐藏——列设置面板同路径，视图即时生效不重切）时退回整页重切（曾错删 + 补位重复 + 总数跳变）
        edt(new Runnable() { public void run() {
            // I2：漏斗 setFilter(0,"行2") 下删所见选中行 → 内存删的是该行
            AstCrudPage fp = new AstCrudPage();
            fp.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            fp.setData(genRows(25));                     // 第 1 页：行1..行10
            fp.getTable().setFilter(0, "行2");           // 表头漏斗：本页仅 行2 可见
            assert fp.getTable().getRowCount() == 1 && "行2".equals(fp.getTable().getValueAt(0, 0))
                    : "I2 前置：漏斗下本页仅 行2 可见, got rows=" + fp.getTable().getRowCount();
            fp.getTable().setSelectedRows(new int[]{ 0 });
            fp.removeMemoryRows(fp.getTable().getSelectedRows());   // 删所见 行2
            assert !hasRow(fp.memoryRows, "行2") && hasRow(fp.memoryRows, "行1") && fp.memoryRows.size() == 24
                    : "I2：漏斗下删的是所见行 行2（非模型视图首行 行1）, got 行1在=" + hasRow(fp.memoryRows, "行1")
                    + " 行2在=" + hasRow(fp.memoryRows, "行2");
            assert fp.getPagination().getTotalCount() == 24 && fp.getTable().getModel().rawRowCount() == 10
                    : "I2：总数 24、本页补满 10 行";
            // I3：FilterBar 命中「名称」→ 隐藏「名称」列 → 删所见视图行 1
            AstCrudPage dp = new AstCrudPage();
            dp.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            dp.setData(genRows(25));
            dp.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT));
            findText(dp.getFilterBarForTest()).setText("行1");
            findPrimaryButton(dp.getFilterBarForTest()).doClick();   // 命中 11 行：行1、行10..行19
            assert dp.getPagination().getTotalCount() == 11 && "行10".equals(dp.getTable().getValueAt(1, 0))
                    : "I3 前置：FilterBar 命中 11 行、本页视图行 1 = 行10";
            dp.getTable().setColumnVisible("名称", false);  // 所见即所筛：命中列隐藏 → 参数被忽略（漂移）
            dp.removeMemoryRows(new int[]{ 1 });            // 删所见 行10
            assert !hasRow(dp.memoryRows, "行10") && hasRow(dp.memoryRows, "行2") && dp.memoryRows.size() == 24
                    : "I3：删的是所见 行10（按漂移后过滤全量偏移会误删 行2）, got 行10在=" + hasRow(dp.memoryRows, "行10")
                    + " 行2在=" + hasRow(dp.memoryRows, "行2");
            AstTable dt = dp.getTable();
            java.util.Set<Object> dSeen = new java.util.HashSet<Object>();
            for (int i = 0; i < dt.getRowCount(); i++) dSeen.add(dt.getValueAt(i, 0));
            assert dSeen.size() == dt.getRowCount() && !dSeen.contains("行10")
                    : "I3：本页无重复行、被删行不在表中, got rows=" + dt.getRowCount() + " distinct=" + dSeen.size();
            int dFull = dp.filteredMemory().size();
            assert dp.getPagination().getTotalCount() == dFull && dt.getRowCount() == Math.min(10, dFull)
                    : "I3：总数与当前过滤语义一致（漂移 → 整页重切）, got total=" + dp.getPagination().getTotalCount()
                    + " full=" + dFull + " rows=" + dt.getRowCount();
            // 防御：表格行被直改（误用，快照脱钩）→ 身份不可判定：不删、按当前全量重切当前页复位（stderr 一行告警）
            AstCrudPage xp = new AstCrudPage();
            xp.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            xp.setData(genRows(25));
            xp.getTable().addRow("外", 0);                 // 直改表格行：快照 10 ≠ 表格 11
            xp.removeMemoryRows(new int[]{ 0 });
            assert xp.memoryRows.size() == 25 && xp.getTable().getModel().rawRowCount() == 10
                    && "行1".equals(xp.getTable().getValueAt(0, 0)) && xp.getTable().findRow(0, "外") < 0
                    : "快照脱钩：不删（内存仍 25）、当前页重切复位（10 行、无直改行）, got memory="
                    + xp.memoryRows.size() + " rows=" + xp.getTable().getModel().rawRowCount();
        }});
        // loader 模式（内存全量不在档）调用 → ISE
        final AstCrudPage loaderOnly = new AstCrudPage();
        loaderOnly.setColumns(new AstTableColumn("名称", 120));
        loaderOnly.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                return new PageResult(new ArrayList<Object[]>(), 0);
            }
        });
        sleep(400);
        try { loaderOnly.removeMemoryRows(new int[]{ 0 }); }
        catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 removeMemoryRows 应 ISE（内存全量不在档）";

        // ---- ⒀ DirtyBar 全流程：真实编辑会话→出现计数→提交消失/放弃消失 → disabled 回退 ----
        // 编辑会话、确认点击与即时读回收进 EDT（edt()，⒓-2 同一根因）：确认回调在点击线程同步执行
        // （AstDialog.finish）——主线程点确认 = 主线程 commitDirtyRows/discardDirtyRows + reload（setRows），
        // 与 EDT 绘制交错会把桥行映射缓存钉成半更新态（实证：「提交后 reload 回数据源值」首格持续
        // <empty>、其后 editCellAt 失败；约 1/12 概率红门禁）。内存模式 reload 同步重切——原轮询门
        // awaitCell 改 EDT 内直断。弹层淡入异步：确认按钮仍由主线程轮询定位；确认后 sleep(400) 让旧卡
        // 淡出收尾（后续 confirm 定位不撞残卡）
        edt(new Runnable() { public void run() {
            assert page.getTable().getDirtyRows().length == 0 : "前置无脏行";
            editCell(inner, 0, 0, "行1改");
            assert page.getTable().getDirtyRows().length == 1 : "编辑 1 行后脏行=1";
            assert page.dirtyBar.isVisible() : "编辑后 DirtyBar 应出现";
            assert AstMessages.getFmt("crudpage.dirty-count", 1).equals(page.dirtyBar.label.getText())
                    : "脏条计数文案, got " + page.dirtyBar.label.getText();
            editCell(inner, 1, 0, "行2改");
            assert page.dirtyBar.isVisible() && AstMessages.getFmt("crudpage.dirty-count", 2).equals(page.dirtyBar.label.getText())
                    : "脏条计数 2, got " + page.dirtyBar.label.getText();
            page.dirtyBar.commitButton.doClick();        // confirm 弹层
        }});
        AstButton commitOk = null;
        for (int i = 0; i < 40 && commitOk == null; i++) { sleep(100); commitOk = findDialogPrimaryButton(); }
        assert commitOk != null : "提交应弹 confirm";
        final AstButton commitOkBtn = commitOk;
        edt(new Runnable() { public void run() {
            commitOkBtn.doClick();                       // 确认 → commitDirtyRows + reload（内存模式同步重切）
            assert page.getTable().getDirtyRows().length == 0 : "提交后脏行清零";
            assert !page.dirtyBar.isVisible() : "提交后 DirtyBar 消失";
            assert "行1".equals(page.getTable().getValueAt(0, 0))
                    : "提交后 reload 回数据源值, got " + page.getTable().getValueAt(0, 0);
        }});
        sleep(400);                                      // 提交确认框淡出收尾
        edt(new Runnable() { public void run() {
            editCell(inner, 2, 0, "行3改");
            assert page.dirtyBar.isVisible() : "放弃用例前置条出现";
            page.dirtyBar.discardButton.doClick();       // confirm 弹层
        }});
        AstButton discardOk = null;
        for (int i = 0; i < 40 && discardOk == null; i++) { sleep(100); discardOk = findDialogPrimaryButton(); }
        assert discardOk != null : "放弃应弹 confirm";
        final AstButton discardOkBtn = discardOk;
        edt(new Runnable() { public void run() {
            discardOkBtn.doClick();                      // 确认 → discardDirtyRows + reload
            assert !page.dirtyBar.isVisible() : "放弃后 DirtyBar 消失";
            assert page.getTable().getDirtyRows().length == 0 : "放弃后脏行清零";
        }});
        sleep(400);                                      // 放弃确认框淡出收尾
        edt(new Runnable() { public void run() {
            page.setDirtyBarEnabled(false);
            editCell(inner, 3, 0, "行4改");
            assert page.getTable().getDirtyRows().length == 1 : "disabled 不影响脏行本身";
            assert !page.dirtyBar.isVisible() : "setDirtyBarEnabled(false) 后永不出现";
            page.setDirtyBarEnabled(true);
            assert page.dirtyBar.isVisible() : "重新启用后按当前脏行恢复可见";
            page.getTable().discardDirtyRows();
            page.setDirtyBarEnabled(true);
            assert !page.dirtyBar.isVisible() : "脏行清后条隐藏";
        }});

        // ---- ⒁ setRowSelection 三态 + setDeleteConfirm 自动 MULTI ----
        page.setRowSelection(AstCrudPage.SELECTION_NONE);
        assert !findInnerTable(page.getTable()).getRowSelectionAllowed() : "NONE 应禁止行选择";
        page.setRowSelection(AstCrudPage.SELECTION_SINGLE);
        page.getTable().setSelectedRow(1);
        assert page.getTable().getSelectedRow() == 1 : "SINGLE 可选";
        page.setRowSelection(AstCrudPage.SELECTION_MULTIPLE);
        awaitRowsMin(page, 3, "⒁多选前");       // B6：同族竞态门
        page.getTable().setSelectedRows(new int[]{ 0, 1, 2 });
        assert page.getTable().getSelectedRows().length == 3 : "MULTI 可多选";
        page.setDeleteConfirm(new Consumer<int[]>() { public void accept(int[] r) { } });
        assert findInnerTable(page.getTable()).getSelectionModel().getSelectionMode()
                == javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
                : "setDeleteConfirm 自动 MULTI";

        // ---- ⒂ bind() static 兼容回归（迁移后原语义 + ui 别名可达） ----
        List<Object[]> bindRows = new ArrayList<Object[]>();
        List<Object[]> bindRows30 = new ArrayList<Object[]>();
        for (int i = 1; i <= 30; i++) {
            if (i <= 25) bindRows.add(new Object[]{ "行" + i });
            bindRows30.add(new Object[]{ "新行" + i });
        }
        AstTable bindTable = new AstTable(new AstTableColumn[]{ new AstTableColumn("名称", 120) });
        AstPagination bindPager = new AstPagination();
        AstListPage.bind(bindTable, bindPager, bindRows, 10);
        assert bindPager.getTotalCount() == 25 && bindTable.getRowCount() == 10 : "bind 首屏";
        bindPager.setCurrentPage(3);
        assert bindTable.getRowCount() == 5 : "bind 第 3 页 5 行";
        org.swelement.ui.AstListPage.bind(bindTable, bindPager, bindRows30, 10);
        assert bindPager.getTotalCount() == 30 && bindTable.getRowCount() == 10 : "ui 别名 bind 仍可用";

        // ---- ⑮-2 P2：内存过滤类型对齐——FilterBar NUMBER(Double)/DATE(LocalDate) 参数不再假阴性 ----
        page.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80),
                new AstTableColumn("日期", 90));
        List<Object[]> typed = new ArrayList<Object[]>();
        typed.add(new Object[]{ "甲", 18, LocalDate.of(2026, 9, 1) });
        typed.add(new Object[]{ "乙", 185, LocalDate.of(2026, 9, 30) });
        typed.add(new Object[]{ "丙", "18A", "2026-09-30 12:30" });   // 非数字单元格 / 日期时间串
        typed.add(new Object[]{ "丁", 7, new java.util.Date(2026 - 1900, 8, 30) });   // java.util.Date 系单元格（toString 非 ISO）
        page.setData(typed);
        page.setFilterFields(
                new AstFilterBar.FilterFieldSpec("数量", AstFilterBar.FilterFieldSpec.Type.NUMBER),
                new AstFilterBar.FilterFieldSpec("日期", AstFilterBar.FilterFieldSpec.Type.DATE));
        AstFilterBar typedBar = page.getFilterBarForTest();
        JTextComponent numField = findText(typedBar);             // NUMBER 内嵌文本框（DatePicker 无 JTextComponent）
        assert numField != null : "应能定位 NUMBER 内嵌文本框";
        AstDatePicker dateField = findDatePicker(typedBar);
        assert dateField != null : "应能定位 DATE 控件";
        AstButton typedQuery = findPrimaryButton(typedBar);
        // NUMBER：输入 85 → FilterBar 收集为 Double 85.0；单元格 185 应数值包含命中
        //（旧实现 needle "85.0" 对 "185" 串包含恒 false —— 假阴性）；
        // 数值包含语义与 TEXT 包含同构：18 命中 18 与 185，非数字单元格 "18A" 回退串包含仍命中。
        numField.setText("85");
        typedQuery.doClick();
        assert page.getPagination().getTotalCount() == 1 && "乙".equals(page.getTable().getValueAt(0, 0))
                : "NUMBER=85 应数值包含命中 185 一行, got " + page.getPagination().getTotalCount();
        numField.setText("18");
        typedQuery.doClick();
        assert page.getPagination().getTotalCount() == 3
                : "NUMBER=18 应命中 18/185/\"18A\" 三行（数值包含 + 非数字回退）, got "
                + page.getPagination().getTotalCount();
        // DATE：LocalDate 参数 ↔ LocalDate / ISO 串 / java.util.Date 系单元格 双向 ISO 化后包含
        numField.setText("");
        dateField.setDate(LocalDate.of(2026, 9, 30));
        typedQuery.doClick();
        assert page.getPagination().getTotalCount() == 3
                : "DATE=2026-09-30 应命中 LocalDate/ISO串/java.sql.Date 三行, got "
                + page.getPagination().getTotalCount();
        // 清场：回内存常规现场（后续 i18n 断言不依赖筛选）
        dateField.clear();
        typedQuery.doClick();
        page.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT));

        // ---- ⒂-3 V2-1 列设置面板（按钮在位/即时生效/数据不丢/恢复默认/隐藏列不参与筛选与导出） ----
        // 现场重置：名称/数量 两列 + 内存 25 行（typed 现场用毕，回归常规列集）。
        // 本节全部 TableColumnModel 变更（勾选/恢复/开关面板）经 edt() 收进 EDT——
        // 主线程直改活列模型会与 EDT 表头绘制竞态（BasicTableHeaderUI.paint AIOOBE）。
        page.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        page.setData(genRows(25));
        JTable colInner = findInnerTable(page.getTable());
        assert colInner.getColumnModel().getColumnCount() == 2 : "前置：两列在视";
        AstFilterBar colBar = page.getFilterBarForTest();          // ⒂-2 末重建的 TEXT(名称) 条
        JTextComponent colKw = findText(colBar);
        AstButton colQuery = findPrimaryButton(colBar);
        // 默认关：无「列设置」按钮
        assert findColumnPopover(page) == null : "默认列设置面板关，不应出现 AstPopover";
        edt(new Runnable() { public void run() { page.setColumnPanelEnabled(true); } });
        AstPopover colPop = findColumnPopover(page);
        assert colPop != null : "开启后应出现列设置 AstPopover";
        // 触发按钮 = DEFAULT 型「列设置」
        AstButton colTrigger = findButtonByText(colPop, AstMessages.get("crudpage.colpanel.button"));
        assert colTrigger != null && colTrigger.getType() == AstButton.Type.DEFAULT.ordinal()
                : "列设置触发按钮应为 DEFAULT 型";
        // 面板体：每列一行 AstCheckbox（勾选=可见）+「恢复默认」链接按钮（textStyle）
        Container colBody = colPop.getBody();
        final AstCheckbox cbName = findCheckbox(colBody, "名称");
        final AstCheckbox cbQty = findCheckbox(colBody, "数量");
        assert cbName != null && cbQty != null : "面板应含每列一行 AstCheckbox";
        assert cbName.isSelected() && cbQty.isSelected() : "默认全勾（全显）";
        AstButton colReset = findTextStyleButton(colBody);
        assert colReset != null && AstMessages.get("crudpage.colpanel.reset").equals(colReset.getText())
                : "面板应含「恢复默认」链接按钮（textStyle）";
        // 触发器真实路径：点击 → 面板打开（AstPopover/AnimatedPopup 承载）
        edt(new Runnable() { public void run() { colTrigger.doClick(); } });
        assert colPop.isOpen() : "点击列设置按钮应打开面板";
        edt(new Runnable() { public void run() { colPop.hidePopover(); } });
        // 勾掉「数量」→ 即时生效：表头无该列、数据行仍在、叶子口径可读（数据不丢）
        edt(new Runnable() { public void run() { cbQty.setSelected(false); } });
        assert colInner.getColumnModel().getColumnCount() == 1
                : "勾掉一列后表头列数应 2→1, got " + colInner.getColumnModel().getColumnCount();
        assert !"数量".equals(colInner.getColumnName(0)) : "「数量」标题不在表头";
        assert page.getTable().getRowCount() == 10 && page.getPagination().getTotalCount() == 25
                : "数据行仍在（行数不变，数据不丢）";
        assert Integer.valueOf(1).equals(page.getTable().getValueAt(0, 1))
                : "隐藏列数据仍可经叶子口径读取";
        // 重新勾选 → 列与数据恢复（叶子序原位）
        edt(new Runnable() { public void run() { cbQty.setSelected(true); } });
        assert colInner.getColumnModel().getColumnCount() == 2
                && "数量".equals(colInner.getColumnName(1)) : "重新勾选应恢复列";
        assert Integer.valueOf(1).equals(page.getTable().getValueAt(0, 1)) : "恢复即回";
        // 隐藏列不参与前端筛选：隐藏「名称」→ 同名参数被忽略（全量 25，所见即所筛）
        edt(new Runnable() { public void run() { cbName.setSelected(false); } });
        colKw.setText("行1");
        colQuery.doClick();
        assert page.getPagination().getTotalCount() == 25
                : "隐藏列参数应被忽略（所见即所筛）, got " + page.getPagination().getTotalCount();
        // 对照：恢复可见 → 同一查询回既有 11 行语义（正交不互扰）
        edt(new Runnable() { public void run() { cbName.setSelected(true); } });
        colQuery.doClick();
        assert page.getPagination().getTotalCount() == 11
                : "恢复可见后同名参数恢复既有过滤语义, got " + page.getPagination().getTotalCount();
        AstButton colResetFilter = findDefaultButton(colBar);
        colResetFilter.doClick();
        assert page.getPagination().getTotalCount() == 25 : "重置筛选回全量";
        // 隐藏列不参与导出：隐藏「数量」→ toTsv 表头无「数量」、行值仅可见列
        edt(new Runnable() { public void run() { cbQty.setSelected(false); } });
        String colTsv = page.getTable().toTsv();
        assert !colTsv.contains("数量") : "隐藏列不应出现在导出";
        assert colTsv.split("\r\n", -1).length == 11 && "行1".equals(colTsv.split("\r\n")[1])
                : "导出 = 表头 + 当前页 10 行、每行仅可见列值, got " + colTsv;
        edt(new Runnable() { public void run() { cbQty.setSelected(true); } });
        assert page.getTable().toTsv().contains("数量") : "恢复可见后导出回归";
        // 恢复默认：勾掉一列 → reset → 全显
        edt(new Runnable() { public void run() { cbQty.setSelected(false); } });
        edt(new Runnable() { public void run() { colReset.doClick(); } });
        assert colInner.getColumnModel().getColumnCount() == 2 : "恢复默认应全显";
        assert cbName.isSelected() && cbQty.isSelected() : "恢复默认复选框全勾";
        // setColumns 重建：新表全显 + 面板体随新列重建
        edt(new Runnable() { public void run() {
            page.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80),
                    new AstTableColumn("日期", 90));
        } });
        colInner = findInnerTable(page.getTable());
        assert colInner.getColumnModel().getColumnCount() == 3 : "重建后三列全显";
        AstCheckbox cbDate = findCheckbox(findColumnPopover(page).getBody(), "日期");
        assert cbDate != null && cbDate.isSelected() : "面板体应随新列重建（日期在列且勾选）";
        // 关闭开关：按钮与面板撤
        edt(new Runnable() { public void run() { page.setColumnPanelEnabled(false); } });
        assert findColumnPopover(page) == null : "关闭后不应再有列设置面板";

        // ---- ⒂-4 W17-T2 筛选回填族：getFilterBar 转正（与测试钩子同源）/ setFilterValues
        //      （字段回填 + currentFilterParams 反映 + 页 1 重载；未命中标签 no-op）/ resetFilter（回默认） ----
        AstCrudPage gp2 = new AstCrudPage();
        assert gp2.getFilterBar() == null : "未配筛选通道 getFilterBar 应为 null";
        gp2.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        gp2.setData(genRows(25));
        gp2.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT));
        assert gp2.getFilterBar() != null && gp2.getFilterBar() == gp2.getFilterBarForTest()
                : "getFilterBar 应与包私有测试钩子同源（同一 filterBar 字段转正）";
        Map<String, Object> fvs = new LinkedHashMap<String, Object>();
        fvs.put("名称", "行2");
        gp2.setFilterValues(fvs);
        JTextComponent fvField = findText(gp2.getFilterBarForTest());
        assert fvField != null && "行2".equals(fvField.getText())
                : "setFilterValues 应回填字段值, got " + (fvField == null ? "null" : fvField.getText());
        assert "行2".equals(gp2.currentFilterParams().get("名称"))
                : "currentFilterParams 应反映回填值";
        assert gp2.getPagination().getCurrentPage() == 1 : "回填后页号应回 1（查询链路）";
        assert gp2.getPagination().getTotalCount() == 7
                : "「行2」包含匹配应 7 行（行2、行20..行25）, got " + gp2.getPagination().getTotalCount();
        Map<String, Object> ghost2 = new LinkedHashMap<String, Object>();
        ghost2.put("不存在", "x");
        gp2.setFilterValues(ghost2);
        assert "行2".equals(gp2.currentFilterParams().get("名称"))
                : "未命中标签应 no-op（快照不变）";
        boolean t2threw = false;
        try { gp2.setFilterValues(null); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setFilterValues(null) 应 IAE"; t2threw = false;
        try { new AstCrudPage().setFilterValues(fvs); } catch (IllegalStateException e) { t2threw = true; }
        assert t2threw : "未配筛选通道 setFilterValues 应 ISE（先 setFilterFields）";
        gp2.resetFilter();
        assert fvField.getText().isEmpty() : "resetFilter 应回字段默认（空）, got " + fvField.getText();
        assert gp2.currentFilterParams().isEmpty() : "resetFilter 后快照应空";
        assert gp2.getPagination().getTotalCount() == 25 : "resetFilter 应回全量 25";
        assert gp2.getPagination().getCurrentPage() == 1 : "resetFilter 页号应回 1";
        t2threw = false;
        try { new AstCrudPage().resetFilter(); } catch (IllegalStateException e) { t2threw = true; }
        assert t2threw : "未配筛选通道 resetFilter 应 ISE（先 setFilterFields）";

        // ---- ⒂-4b W18-T5 setFilterValues SELECT/DATE/Number 路径钉（⒂-4 只钉 TEXT 路径——
        //      其余控件类型路径补齐）+ 部分失败语义钉（javadoc 写死口径的行为覆盖）----
        AstCrudPage gp3 = new AstCrudPage();
        gp3.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        gp3.setData(genRows(25));
        gp3.setFilterFields(
                new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT),
                new AstFilterBar.FilterFieldSpec("工序", AstFilterBar.FilterFieldSpec.Type.SELECT)
                        .options(java.util.Arrays.asList("OP10", "OP20")),
                new AstFilterBar.FilterFieldSpec("数量", AstFilterBar.FilterFieldSpec.Type.NUMBER),
                new AstFilterBar.FilterFieldSpec("日期", AstFilterBar.FilterFieldSpec.Type.DATE));
        org.swelement.ui.AstInput gp3Name = (org.swelement.ui.AstInput) gp3.filterControlOf("名称");
        org.swelement.ui.AstSelect gp3Op = (org.swelement.ui.AstSelect) gp3.filterControlOf("工序");
        org.swelement.ui.AstInput gp3Qty = (org.swelement.ui.AstInput) gp3.filterControlOf("数量");
        AstDatePicker gp3Date = (AstDatePicker) gp3.filterControlOf("日期");
        assert gp3Name != null && gp3Op != null && gp3Qty != null && gp3Date != null
                : "四类型字段控件应全部定位（SELECT/DATE/Number 路径钉前置）";
        // SELECT 路径：值落选中项
        java.util.Map<String, Object> selMap = new LinkedHashMap<String, Object>();
        selMap.put("工序", "OP20");
        gp3.setFilterValues(selMap);
        assert "OP20".equals(gp3Op.getSelectedValue())
                : "SELECT 路径应回填选中项, got " + gp3Op.getSelectedValue();
        assert "OP20".equals(gp3.currentFilterParams().get("工序"))
                : "SELECT 回填应入快照（查询链联动）";
        assert gp3.getPagination().getCurrentPage() == 1 : "SELECT 回填页号应回 1（查询链）";
        // Number 路径：数值规范化落框（18.0 → "18"，与内存过滤数值包含同式）
        java.util.Map<String, Object> numMap = new LinkedHashMap<String, Object>();
        numMap.put("数量", Double.valueOf(18.0d));
        gp3.setFilterValues(numMap);
        assert "18".equals(gp3Qty.getText())
                : "Number 路径应数值规范化落框（18.0→\"18\"）, got " + gp3Qty.getText();
        Object qtySnap = gp3.currentFilterParams().get("数量");
        assert qtySnap instanceof Double && ((Double) qtySnap).doubleValue() == 18.0d
                : "Number 回填应入快照（FilterBar NUMBER 收集口径可解析落 Double）, got " + qtySnap;
        // DATE 路径：yyyy-MM-dd 串与 LocalDate 两式均落
        java.util.Map<String, Object> dateMap = new LinkedHashMap<String, Object>();
        dateMap.put("日期", "2026-01-15");
        gp3.setFilterValues(dateMap);
        assert java.time.LocalDate.of(2026, 1, 15).equals(gp3Date.getDate())
                : "DATE 串路径应落 yyyy-MM-dd, got " + gp3Date.getDate();
        java.util.Map<String, Object> dateMap2 = new LinkedHashMap<String, Object>();
        dateMap2.put("日期", java.time.LocalDate.of(2026, 2, 20));
        gp3.setFilterValues(dateMap2);
        assert java.time.LocalDate.of(2026, 2, 20).equals(gp3Date.getDate())
                : "DATE LocalDate 路径应原样落, got " + gp3Date.getDate();
        // DATE 非法串 → IllegalArgumentException 附标签与值
        t2threw = false;
        try {
            java.util.Map<String, Object> badDate = new LinkedHashMap<String, Object>();
            badDate.put("日期", "not-a-date");
            gp3.setFilterValues(badDate);
        } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "DATE 非法串应 IAE";
        // 部分失败语义（javadoc 写死）：靠后条目 IAE 时靠前字段已写入、查询链未走
        java.util.Map<String, Object> beforeBad = gp3.currentFilterParams();
        gp3Name.setText("");
        java.util.Map<String, Object> partial = new LinkedHashMap<String, Object>();
        partial.put("名称", "行2");          // 靠前条目（TEXT，合法）
        partial.put("日期", "bad-date");     // 靠后条目（DATE，非法 → IAE）
        boolean partialThrew = false;
        try { gp3.setFilterValues(partial); } catch (IllegalArgumentException e) { partialThrew = true; }
        assert partialThrew : "部分失败：靠后 DATE 非法仍应 IAE";
        assert "行2".equals(gp3Name.getText())
                : "部分失败：靠前条目应已写入, got " + gp3Name.getText();
        assert gp3.currentFilterParams().equals(beforeBad)
                : "部分失败：查询链未走（快照应不动）, got " + gp3.currentFilterParams();

        // ---- ⒂-5 W17-T2 加载态：setOnLoaded/setOnLoadError（loader 异步流程挂点）+
        //      setLoading（统一模式首落 CrudPage：取数期自动进入、回填成功/失败自动退出、
        //      手动开关幂等。加载卡无文字纯骨架——AA 文字对不适用，块色经 AstSkeleton 自身自检） ----
        final java.util.concurrent.atomic.AtomicInteger w17Loaded = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.List<Throwable> w17Errs = new ArrayList<Throwable>();
        final AstCrudPage lv3 = new AstCrudPage();
        lv3.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        javax.swing.JFrame lvFrame = new javax.swing.JFrame("CrudPage W17T2 loading SC");
        lvFrame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        lvFrame.getContentPane().setLayout(new BorderLayout());
        lvFrame.getContentPane().add(lv3, BorderLayout.CENTER);
        lvFrame.setSize(560, 400);
        lvFrame.setVisible(true);
        lv3.setOnLoaded(new Runnable() { public void run() { w17Loaded.incrementAndGet(); } });
        lv3.setOnLoadError(new java.util.function.Consumer<Throwable>() { public void accept(Throwable t) { w17Errs.add(t); } });
        final CountDownLatch t2Gate = new CountDownLatch(1);
        lv3.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                try { t2Gate.await(5, TimeUnit.SECONDS); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ "T2L" + p, 1 });
                return new PageResult(rows, 1);
            }
        });
        boolean t2LoadingSeen = false;
        for (int i = 0; i < 40 && !t2LoadingSeen; i++) {
            AstSkeleton sk = findSkeleton(lv3);
            // 可见性判据取二态卡（CardLayout 切换动的是直接子件标志；MasterDetail ㉕ 同款口径）
            t2LoadingSeen = sk != null && lv3.loadingCard.isVisible() && !lv3.getTable().isVisible();
            if (!t2LoadingSeen) sleep(100);
        }
        assert t2LoadingSeen : "loader 取数期间应自动进入加载态（骨架遮罩内容卡）";
        t2Gate.countDown();
        boolean t2Settled = false;
        for (int i = 0; i < 40 && !t2Settled; i++) {
            sleep(100);
            t2Settled = lv3.getTable().isVisible()
                    && "T2L1".equals(String.valueOf(lv3.getTable().getValueAt(0, 0)));
        }
        assert t2Settled : "回填后应自动退出加载态并落表";
        assert w17Loaded.get() == 1 : "onLoaded 应恰一次, got " + w17Loaded.get();
        assert w17Errs.isEmpty() : "成功装载不得触发 onLoadError";
        edt(new Runnable() { public void run() {
            lv3.setLoading(true);
            assert lv3.loadingCard.isVisible() : "setLoading(true) 应切骨架遮罩卡";
            assert !lv3.getTable().isVisible() : "加载态内容卡应隐藏";
            lv3.setLoading(true);                                // 幂等
            assert lv3.loadingCard.isVisible() && !lv3.getTable().isVisible() : "重复 setLoading(true) 应幂等";
            lv3.setLoading(false);
            assert lv3.getTable().isVisible() : "退出加载态内容卡应恢复";
        }});
        final RuntimeException t2Boom = new RuntimeException("boom（W17-T2 onLoadError 钉）");
        lv3.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) { throw t2Boom; }
        });
        boolean t2ErrSettled = false;
        for (int i = 0; i < 40 && !t2ErrSettled; i++) {
            sleep(100);
            t2ErrSettled = !w17Errs.isEmpty() && lv3.getTable().isVisible();
        }
        assert t2ErrSettled : "装载失败应触发 onLoadError 并退出加载态";
        assert w17Errs.get(0) == t2Boom : "onLoadError 应收原异常, got " + w17Errs.get(0);
        assert w17Loaded.get() == 1 : "失败路不得触发 onLoaded";
        // 换表重灌兜底退出（W17-T2 评审补钉）：手动 loading 下 setColumns 重建换表 →
        // 加载态退出 + 新表内容卡可见——setTable/setLoading javadoc 与 wireTable 落点共同承诺
        edt(new Runnable() { public void run() {
            lv3.setLoading(true);
            assert lv3.loadingCard.isVisible() : "换表钉前置：手动进入加载态";
            lv3.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
            assert !lv3.loadingCard.isVisible() : "换表重灌应兜底退出加载态";
            assert lv3.getTable().isVisible() : "换表后新表内容卡应可见";
            assert lv3.getTable() != null && lv3.getTable().getColumnCount() == 2 : "换表后新表应在位";
        }});
        lvFrame.dispose();

        // ---- ⒂-5c W18-T5 回夹/作废 onLoaded 双钉（setOnLoaded javadoc 写死两路的专钉：
        //      ⒂-5 只钉成功恰一次/失败不触发——回夹路与在途作废路补齐；离屏构造同 ⒂-5b）----
        // 回夹钉：总数收缩回夹末页时本请求不触发 onLoaded，由回夹发起的新装载恰收口一次
        final java.util.concurrent.atomic.AtomicInteger reclipLoaded =
                new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger reclipCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        final AstCrudPage rp5 = new AstCrudPage();
        rp5.setColumns(new AstTableColumn("名称", 120));
        rp5.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                int n = reclipCalls.incrementAndGet();
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ "RC" + p });
                return new PageResult(rows, n <= 2 ? 20 : 5);   // 前两载 20 条（2 页）→ 收缩 5 条（1 页）
            }
        });
        rp5.setOnLoaded(new Runnable() { public void run() { reclipLoaded.incrementAndGet(); } });
        awaitCell(rp5, "RC1", "回夹钉前置：首载");
        assert reclipLoaded.get() == 1 : "回夹钉前置：首载 onLoaded 恰一次, got " + reclipLoaded.get();
        rp5.getPagination().setCurrentPage(2);
        awaitCell(rp5, "RC2", "回夹钉前置：第 2 页");
        assert reclipLoaded.get() == 2 : "回夹钉前置：翻页 onLoaded 再一次, got " + reclipLoaded.get();
        final int loadedBeforeReclip = reclipLoaded.get();
        rp5.reload();   // 前置：页 2 + 总数收缩 5 → 2 > 1 页 → 回夹触发新装载
        awaitCell(rp5, "RC1", "回夹后应落第 1 页内容");
        assert rp5.getPagination().getCurrentPage() == 1 : "回夹应落页 1";
        assert reclipLoaded.get() == loadedBeforeReclip + 1
                : "回夹路径本请求不触发 onLoaded（新装载恰收口一次）, delta="
                  + (reclipLoaded.get() - loadedBeforeReclip);
        // 作废钉：在途装载被新装载作废后不得落表、不得触发 onLoaded（守卫先行）
        final java.util.concurrent.atomic.AtomicInteger staleLoaded =
                new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger staleCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.CountDownLatch staleGate = new java.util.concurrent.CountDownLatch(1);
        final AstCrudPage sp5 = new AstCrudPage();
        sp5.setColumns(new AstTableColumn("名称", 120));
        sp5.setDataLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> params) {
                boolean first = staleCalls.incrementAndGet() == 1;
                if (first) {
                    try { staleGate.await(5, TimeUnit.SECONDS); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                }
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ first ? "STALE" : "FRESH" });
                return new PageResult(rows, 10);
            }
        });
        sp5.setOnLoaded(new Runnable() { public void run() { staleLoaded.incrementAndGet(); } });
        boolean staleStarted = false;
        for (int i = 0; i < 40 && !staleStarted; i++) {
            staleStarted = staleCalls.get() == 1;
            if (!staleStarted) sleep(100);
        }
        assert staleStarted : "作废钉前置：首载应已发起";
        sp5.reload();   // 作废在途旧载（cancel + 世代号）→ 新载 FRESH 落表
        boolean freshShown = false;
        for (int i = 0; i < 40 && !freshShown; i++) {
            sleep(100);
            try { freshShown = "FRESH".equals(String.valueOf(sp5.getTable().getValueAt(0, 0))); }
            catch (RuntimeException transientEmpty) { /* 轮询窗口 */ }
        }
        assert freshShown : "作废钉前置：新装载应落表";
        staleGate.countDown();   // 放行被作废旧载——守卫先行则不落表不触发
        sleep(400);
        assert "FRESH".equals(String.valueOf(sp5.getTable().getValueAt(0, 0)))
                : "被作废装载不得落表";
        assert staleLoaded.get() == 1
                : "被作废装载不得触发 onLoaded（守卫先行）, got " + staleLoaded.get();

        // ---- ⒂-6 W17-T2 行级操作扩展：setRowActions（行内出现操作钮 + 点击回调 (行序,label)；
        //      排序下钮位随行——所见即所点；与固定 CRUD 工具栏通道正交并存；交互经原始
        //      MouseEvent 直派（W17-T2 评审修复：doClick 绕过 AWT 命中测试）+ 覆盖层 contains
        //      钮区外穿透钉（行选择/双击编辑不受遮罩影响——javadoc 契约的行为覆盖）） ----
        final AstCrudPage rv = new AstCrudPage();
        rv.setColumns(new AstTableColumn("名称", 120), new AstTableColumn("数量", 80));
        rv.setData(genRows(25));
        final List<String> rowActionCalls = new ArrayList<String>();
        rv.setRowActions(java.util.Arrays.asList("编辑", "下架"),
                new BiConsumer<Integer, String>() {
                    public void accept(Integer row, String label) { rowActionCalls.add(row + "|" + label); }
                });
        final List<Integer> rvEdits = new ArrayList<Integer>();
        rv.setRowEditor(new BiConsumer<AstTable, Integer>() {
            public void accept(AstTable t, Integer row) { rvEdits.add(row); }
        });
        rv.setRowSelection(SELECTION_SINGLE);
        javax.swing.JFrame rvFrame = new javax.swing.JFrame("CrudPage W17T2 rowActions SC");
        rvFrame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        rvFrame.getContentPane().setLayout(new BorderLayout());
        rvFrame.getContentPane().add(rv, BorderLayout.CENTER);
        rvFrame.setSize(560, 400);
        rvFrame.setVisible(true);
        sleep(500);                                      // 布局收敛（行内钮几何随行定位）
        JTable rvInner = findInnerTable(rv.getTable());
        assert rvInner != null : "行操作前置：内层表在位";
        final List<AstButton> editBtns = new ArrayList<AstButton>();
        collectRowActionButtons(rvInner, "编辑", editBtns);
        assert editBtns.size() == 10 : "每可见行应一枚「编辑」钮, got " + editBtns.size();
        assert editBtns.get(0).isVisible() : "行内操作钮应在显示层级";
        // 覆盖层穿透钉（contains 契约）：行 0 内「钮区外」落点的最深命中组件应为内层表自身
        // ——若 contains 恒返 true 则命中覆盖层，行选择/双击即被遮罩静默破坏
        final java.awt.Rectangle rvBand0 = rvInner.getCellRect(0, 0, true);
        final int rvOutsideX = rvBand0.x + 10;
        final int rvOutsideY = rvBand0.y + rvBand0.height / 2;
        java.awt.Component rvHit = javax.swing.SwingUtilities.getDeepestComponentAt(rvInner, rvOutsideX, rvOutsideY);
        assert rvHit == rvInner
                : "钮区外落点应穿透覆盖层命中表格, got " + (rvHit == null ? "null" : rvHit.getClass().getName());
        // 行选择仍生效（穿透行为）：原始 MouseEvent 直派行 0（钮区外落点）→ 选中行 0
        edt(new Runnable() { public void run() {
            long now = System.currentTimeMillis();
            rvInner.dispatchEvent(new MouseEvent(rvInner, MouseEvent.MOUSE_PRESSED,
                    now, MouseEvent.BUTTON1_MASK, rvOutsideX, rvOutsideY, 1, false));
            rvInner.dispatchEvent(new MouseEvent(rvInner, MouseEvent.MOUSE_RELEASED,
                    now, MouseEvent.BUTTON1_MASK, rvOutsideX, rvOutsideY, 1, false));
            rvInner.dispatchEvent(new MouseEvent(rvInner, MouseEvent.MOUSE_CLICKED,
                    now, MouseEvent.BUTTON1_MASK, rvOutsideX, rvOutsideY, 1, false));
        }});
        assert rv.getTable().getSelectedRow() == 0
                : "行操作页钮区外点击应照常选中行 0, got " + rv.getTable().getSelectedRow();
        // 双击仍生效（并存钉）：直派行 0 双击 → 行编辑器回调（与行操作钮并存，javadoc 写死）
        edt(new Runnable() { public void run() { dispatchDoubleClick(rvInner, 0); }});
        assert rvEdits.size() == 1 && rvEdits.get(0).intValue() == 0
                : "行操作页双击应照常进行编辑器, got " + rvEdits;
        // 行内钮真实点击（原始 MouseEvent 直派，落点在钮区 → 回调 (行序,label)）
        edt(new Runnable() { public void run() {
            AstButton b = rowActionButtonAt(editBtns, 1);
            assert b != null : "应定位到行 1 的「编辑」钮";
            dispatchClick(b);
        }});
        assert rowActionCalls.size() == 1 && "1|编辑".equals(rowActionCalls.get(0))
                : "点击行内钮应回调 (行序,label), got " + rowActionCalls;
        edt(new Runnable() { public void run() {
            rv.getTable().setSort(1, org.swelement.ui.AstTableModel.SortDir.DESC);
        }});
        sleep(500);                                      // 钮位随行重排（排序下所见即所点）
        edt(new Runnable() { public void run() {
            final List<AstButton> xiajiaBtns = new ArrayList<AstButton>();
            collectRowActionButtons(rvInner, "下架", xiajiaBtns);
            AstButton b0 = rowActionButtonAt(xiajiaBtns, 0);
            assert b0 != null : "排序后行 0 的「下架」钮应在位";
            dispatchClick(b0);
        }});
        assert "0|下架".equals(rowActionCalls.get(rowActionCalls.size() - 1))
                : "排序后点击行内钮应回调所见行 (0,下架), got " + rowActionCalls;
        t2threw = false;
        java.util.function.BiConsumer<Integer, String> noopHandler =
                new java.util.function.BiConsumer<Integer, String>() { public void accept(Integer r, String l) { } };
        try { rv.setRowActions(null, noopHandler); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(null labels) 应 IAE"; t2threw = false;
        try { rv.setRowActions(new ArrayList<String>(), noopHandler); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(空列表) 应 IAE"; t2threw = false;
        try { rv.setRowActions(java.util.Arrays.asList("a", null), noopHandler); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(含 null 标签) 应 IAE"; t2threw = false;
        try { rv.setRowActions(java.util.Arrays.asList("a", " "), noopHandler); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(空白标签) 应 IAE"; t2threw = false;
        try { rv.setRowActions(java.util.Arrays.asList("a", "a"), noopHandler); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(重复标签) 应 IAE（回调 (行序,label) 歧义）"; t2threw = false;
        try { rv.setRowActions(java.util.Arrays.asList("a"), null); } catch (IllegalArgumentException e) { t2threw = true; }
        assert t2threw : "setRowActions(null handler) 应 IAE";
        rvFrame.dispose();

        // ---- ⒃ i18n BATCH8（zh 默认 + en） ----
        assert "新增".equals(AstMessages.get("crudpage.create")) : "zh crudpage.create=" + AstMessages.get("crudpage.create");
        assert "删除".equals(AstMessages.get("crudpage.delete")) : "zh crudpage.delete";
        assert "2 行已修改".equals(AstMessages.getFmt("crudpage.dirty-count", 2)) : "zh crudpage.dirty-count";
        assert "提交 2 行修改？".equals(AstMessages.getFmt("crudpage.dirty-confirm-commit", 2)) : "zh dirty-confirm-commit";
        assert "确认删除选中的 3 行？".equals(AstMessages.getFmt("crudpage.delete-confirm", 3)) : "zh delete-confirm";
        assert "列设置".equals(AstMessages.get("crudpage.colpanel.button")) : "zh crudpage.colpanel.button";
        assert "列显示".equals(AstMessages.get("crudpage.colpanel.title")) : "zh crudpage.colpanel.title";
        assert "恢复默认".equals(AstMessages.get("crudpage.colpanel.reset")) : "zh crudpage.colpanel.reset";
        // i18n 锚点：切换 + 断言在 EDT 上（线程契约 §6.2）——宿主窗口开着，主线程切换会被投递。
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstMessages.setLocale(java.util.Locale.ENGLISH);
                try {
                    assert "Create".equals(AstMessages.get("crudpage.create")) : "en create=" + AstMessages.get("crudpage.create");
                    assert "Delete".equals(AstMessages.get("crudpage.delete")) : "en delete";
                    assert "2 rows modified".equals(AstMessages.getFmt("crudpage.dirty-count", 2)) : "en dirty-count";
                    assert "Columns".equals(AstMessages.get("crudpage.colpanel.button"))
                            : "en colpanel.button=" + AstMessages.get("crudpage.colpanel.button");
                    assert "Reset".equals(AstMessages.get("crudpage.colpanel.reset"))
                            : "en colpanel.reset=" + AstMessages.get("crudpage.colpanel.reset");
                } finally {
                    AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
                }
            }});
        } catch (java.lang.reflect.InvocationTargetException | InterruptedException e) {
            throw new RuntimeException(e);
        }

        // ---- A1（2026-10-26）：dispose 终局作废在途装载——慢 loader 回填不落死页 ----
        final AstCrudPage cp = new AstCrudPage().setColumns(new AstTableColumn("c", 120));
        cp.setDataLoader(new DataLoader() {
            /** 慢装载：250ms 后返回 3 行（期间页面已 dispose——回填必须被守卫拦截）。 */
            public DataLoader.PageResult load(int p, int ps, java.util.Map<String, Object> params) {
                try { Thread.sleep(250); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                return new DataLoader.PageResult(java.util.Arrays.asList(
                        new Object[]{"a"}, new Object[]{"b"}, new Object[]{"c"}), 3);
            }
        });
        final int rowsAtDispose = cp.getTable().getRowCount();
        cp.dispose();                      // 终局：在途回调必须被作废（世代号 + isDisposed 守卫）
        try { Thread.sleep(600); } catch (InterruptedException ignore) { }
        assert cp.getTable().getRowCount() == rowsAtDispose
                : "dispose 后在途回填不得落表（A1 守卫），rows=" + cp.getTable().getRowCount();

        // ---- N2-1 定时刷新（EDT 实窗）：1s 周期自动 reload；隐藏跳过；终局停表 ----
        final java.util.concurrent.atomic.AtomicInteger n2Loads = new java.util.concurrent.atomic.AtomicInteger();
        final AstCrudPage rp2 = new AstCrudPage().setColumns(new AstTableColumn("c", 120));
        rp2.setDataLoader(new DataLoader() {
            /** 计数供给：单行。 */
            public DataLoader.PageResult load(int p, int ps, java.util.Map<String, Object> params) {
                n2Loads.incrementAndGet();
                return new DataLoader.PageResult(java.util.Arrays.<Object[]>asList(new Object[]{"x"}), 1);
            }
        });
        boolean n2Threw = false;
        try { rp2.setRefreshInterval(-1); } catch (IllegalArgumentException e) { n2Threw = true; }
        assert n2Threw : "负周期必须 IAE";
        final Throwable[] n2Err = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.JFrame rf = new javax.swing.JFrame("N2 refresh"); rf.setSize(400, 300); rf.setVisible(true);
                    try {
                        rf.getContentPane().setLayout(new java.awt.FlowLayout());
                        rf.getContentPane().add(rp2); rf.validate();
                        rp2.setRefreshInterval(1);
                        assert rp2.getRefreshInterval() == 1;
                        assert rp2.refreshTimer != null && rp2.refreshTimer.isRunning() : "刷新表在跑";
                    } finally { rf.dispose(); }   // 窗口关 → rp2 出树（隐藏），定时器仍在但 reload 被可见性门控跳过
                } catch (Throwable t) { n2Err[0] = t; }
            }});
        } catch (Throwable t) { n2Err[0] = t; }
        if (n2Err[0] != null) throw new RuntimeException(n2Err[0]);
        // B6 立项项：固定 2300ms 窗在满载下漏首个周期装载 → frozen==0 假红。
        // 改轮询上限窗：等首载落地（cap 10s）+ 1.2s 隐藏观察窗（>1 周期，保住
        // 「隐藏不计数」的观察语义），语义不变、上限受控。
        long n2Deadline = System.currentTimeMillis() + 10000;
        while (n2Loads.get() < 1 && System.currentTimeMillis() < n2Deadline) {
            try { Thread.sleep(100); } catch (InterruptedException ignore) { }
        }
        try { Thread.sleep(1200); } catch (InterruptedException ignore) { }   // 隐藏观察窗（>1 周期）
        final int frozen = n2Loads.get();
        rp2.dispose();   // 终局停表
        assert rp2.refreshTimer == null : "终局应停刷新表（停点断言）";
        assert frozen >= 1 : "初始装载至少一次, got=" + frozen;

        host.dispose();
        // B6 立项项补（2026-11-03 实证）：通知弹层等顶层窗在测试结束时仍处显示期
        // → AWT-EventQueue/AWT-Shutdown（非守护）不退 → JVM 挂起（全量跑「超时红」
        // 的真身，jstack 实证 DestroyJavaVM 在等非守护线程）。终局全窗清扫兜底。
        for (java.awt.Window w : java.awt.Window.getWindows()) w.dispose();
        System.out.println("AstCrudPage self-check OK");
    }

    // ==================== 测试辅助（自检专用，非公开 API） ====================

    /** B6 立项项：等首格文本到位——翻页/过滤/装载切换后的回填竞态确定性门。
     *  瞬时空表（IOOBE）视为未就绪继续轮询，上限 4s。 */
    private static void awaitCell(AstCrudPage p, String expected, String what) {
        boolean ok = false;
        String got = null;
        for (int i = 0; i < 40 && !ok; i++) {
            try { got = String.valueOf(p.getTable().getValueAt(0, 0)); }
            catch (IndexOutOfBoundsException transientEmpty) { got = "<empty>"; }
            if (expected.equals(got)) ok = true;
            else sleep(100);
        }
        assert ok : what + "：等首格=" + expected + " 超时, got " + got;
    }

    /** B6 立项项：等门面数据视图行数到位（分页计数与表格回填非原子，并发实证
     *  setSelectedRows 可撞少行态抛 IOOBE；视图行数=当前页条数而非总量）。
     *  下限语义——不少于所选最大行号+1 即安全。上限 4s。 */
    private static void awaitRowsMin(AstCrudPage p, int min, String what) {
        boolean ok = false;
        for (int i = 0; i < 40 && !ok; i++) {
            if (p.getTable().getRowCount() >= min) ok = true;
            else sleep(100);
        }
        assert ok : what + "：等行数≥" + min + " 超时, got " + p.getTable().getRowCount();
    }


    /** 包私有测试钩子（W17-T2 前的本钩子即 filterBar 字段直读；公开 API {@link #getFilterBar}
     *  转正后保留为同源别名——二者恒返回同一实例，既有钉调用点零改动）。 */
    AstFilterBar getFilterBarForTest() { return getFilterBar(); }

    private static List<Object[]> genRows(int n) {
        List<Object[]> rows = new ArrayList<Object[]>();
        for (int i = 1; i <= n; i++) rows.add(new Object[]{ "行" + i, i });
        return rows;
    }

    /** 自检辅助：行集合中是否存在首列为 name 的行（genRows 口径：首列即行名）。 */
    private static boolean hasRow(List<Object[]> rows, String name) {
        for (Object[] r : rows) if (name.equals(r[0])) return true;
        return false;
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** 自检辅助：EDT 同步执行（列模型等结构性变更与 EDT 绘制同线程，消除跨线程竞态）。 */
    private static void edt(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        }
    }

    /** BFS 子树内按文案找 AstButton。 */
    private static AstButton findButtonByText(Container root, String text) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && text.equals(((AstButton) c).getText())) return (AstButton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    private static AstButton findPrimaryButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.PRIMARY.ordinal()) return (AstButton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    private static AstButton findDefaultButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.DEFAULT.ordinal()) return (AstButton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位容器子树内首个文本组件（AstInput 内嵌 JTextField 才是文档/动作事件源）。 */
    private static JTextComponent findText(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JTextComponent) return (JTextComponent) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位 FilterBar 子树内 DATE 控件（AstDatePicker）。 */
    private static AstDatePicker findDatePicker(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstDatePicker) return (AstDatePicker) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位子树内加载态骨架（AstSkeleton，W17-T2 loading 钉）。 */
    private static AstSkeleton findSkeleton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstSkeleton) return (AstSkeleton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** 收集内层表子树内指定文案的行操作钮（W17-T2 setRowActions 钉；overlay 为内层表子件）。 */
    private static void collectRowActionButtons(Container root, String text, List<AstButton> out) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && text.equals(((AstButton) c).getText())) out.add((AstButton) c);
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
    }

    /** 按钮位 y 升序取第 k 行的操作钮（W17-T2 setRowActions 钉；一行一枚同文案钮）。 */
    private static AstButton rowActionButtonAt(List<AstButton> btns, final int row) {
        List<AstButton> sorted = new ArrayList<AstButton>(btns);
        java.util.Collections.sort(sorted, new java.util.Comparator<AstButton>() {
            public int compare(AstButton a, AstButton b) {
                return Integer.valueOf(a.getY()).compareTo(Integer.valueOf(b.getY()));
            }
        });
        return row >= 0 && row < sorted.size() ? sorted.get(row) : null;
    }

    /** BFS 定位 AstTable 子树内层 JTable（经 JScrollPane viewport）。 */
    static JTable findInnerTable(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JTable) return (JTable) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位子树内 AstPopover（列设置面板载体，自检专用）。 */
    private static AstPopover findColumnPopover(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstPopover) return (AstPopover) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位容器子树内指定文案的 AstCheckbox（列设置面板行，自检专用）。 */
    private static AstCheckbox findCheckbox(Container root, String text) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstCheckbox && text.equals(((AstCheckbox) c).getText())) return (AstCheckbox) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 定位容器子树内首个 textStyle AstButton（链接按钮，自检专用）。 */
    private static AstButton findTextStyleButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).isTextStyle()) return (AstButton) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** 在内层表指定行派发双击事件（真实 MouseEvent 路径）。 */
    private static void dispatchDoubleClick(JTable inner, int row) {
        Rectangle r = inner.getCellRect(row, 0, true);
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, r.x + 2, r.y + r.height / 2, 2, false));
    }

    /** 原始 MouseEvent 直派点击交互组件（press→release→clicked 序列；AstButton 动作在
     *  release 触发——AstInteractiveComponent pressStarted 语义；不经 doClick 以走真实
     *  事件通道，W17-T2 评审修复口径）。 */
    private static void dispatchClick(Component c) {
        long now = System.currentTimeMillis();
        int x = Math.max(1, c.getWidth() / 2);
        int y = Math.max(1, c.getHeight() / 2);
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED,
                now, MouseEvent.BUTTON1_MASK, x, y, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED,
                now, MouseEvent.BUTTON1_MASK, x, y, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED,
                now, MouseEvent.BUTTON1_MASK, x, y, 1, false));
    }

    private static void dispatchSingleClick(JTable inner, int row) {
        Rectangle r = inner.getCellRect(row, 0, true);
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, r.x + 2, r.y + r.height / 2, 1, false));
    }

    /** 经真实编辑会话改值并提交（editCellAt → 编辑器组件改值 → stopCellEditing → commitEdit 标脏）。 */
    private static void editCell(JTable inner, int row, int col, String value) {
        assert inner.editCellAt(row, col) : "editCellAt 应成功";
        Component ed = inner.getCellEditor().getTableCellEditorComponent(inner, value, false, row, col);
        if (ed instanceof JTextComponent) ((JTextComponent) ed).setText(value);
        boolean stopped = inner.getCellEditor().stopCellEditing();
        assert stopped : "stopCellEditing 应成功";
    }

    /** 全部窗口 GlassPane 子树 BFS 定位 AstDialog 卡片（confirm 弹层按钮定位用）。 */
    private static JComponent findDialogCard() {
        for (Window w : Window.getWindows()) {
            if (!(w instanceof javax.swing.RootPaneContainer)) continue;
            Component gp = ((javax.swing.RootPaneContainer) w).getGlassPane();
            if (!(gp instanceof Container)) continue;
            java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
            q.add(gp);
            while (!q.isEmpty()) {
                Component c = q.poll();
                if (c instanceof AstDialog.DialogCardPanel) return (JComponent) c;
                if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    private static AstButton findDialogPrimaryButton() {
        JComponent card = findDialogCard();
        return card == null ? null : findPrimaryButton(card);
    }

    private static AstButton findDialogDefaultButton() {
        JComponent card = findDialogCard();
        return card == null ? null : findDefaultButton(card);
    }

    /** 屏上 AstNotification 卡片计数（跨包不可见，按类 SimpleName 探针；通知窗口为 ScreenLayer JWindow）。 */
    private static int countNotificationCards() {
        int n = 0;
        for (Window w : Window.getWindows()) {
            java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
            q.add(w);
            while (!q.isEmpty()) {
                Component c = q.poll();
                if ("NotificationCard".equals(c.getClass().getSimpleName())) n++;
                if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }
}
