package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * 主从视图（组合层，场景后缀 <b>View</b>）：左 master（{@link AstTable} 简列表，
 * 单选）+ 右 detail（渲染器换装容器），{@link AstSplit} 可拖分栏——「列表选条目、
 * 右侧看详情」场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstMasterDetailView view = new AstMasterDetailView();
 *   view.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
 *   view.setMasterData(rows);                                        // 内存全量（默认）
 *   // 或 loader 模式（V2-3）：异步分页装载 + 底部 AstPagination
 *   view.setMasterLoader((page, pageSize, params) -&gt; dao.page(page, pageSize));
 *   view.setDetailRenderer((rawRow, values) -&gt; buildDetail(values)); // 行值 → 详情组件
 * </pre></p>
 *
 * <p><b>数据双模式（V2-3）</b>：{@link #setMasterData} 内存全量（默认，无分页器）；
 * {@link #setMasterLoader} loader 模式——{@code load(page, pageSize, 空参数快照)} 经
 * {@code AsyncTasks} 工作线程执行、EDT 回填，底部出现 {@link AstPagination}（totalCount
 * 驱动）。两者互斥<b>后设者生效</b>，切换页号回 1（AstCrudPage 同口径）。装载范式与
 * {@link AstCrudPage} 同构：序号防串页（在途回填按装载序号作废）；{@code load} 抛异常/
 * 返回 null → {@code AstNotification.error}（宿主 = 窗口祖先），数据与页号不动。
 * <b>rawRow 语义申报：loader 模式下 = 当前页内行号</b>（翻页重置，见
 * {@link #setMasterLoader} javadoc；renderer 收到的行值快照仍正确）。</p>
 *
 * <p><b>选择联动语义（读源裁定）</b>：master 行<b>选择变化</b>（非点击）→ 右侧换装。
 * AstTable 门面行监听 {@code addRowClickListener} 为<b>单击</b>语义（
 * 键盘导航不触发），不适用；{@code AstTableModel.SelectionListener} 为模型侧写入口
 * 回调——UI 选择经镜像写入时 clear-then-set <b>双触发</b>且等值跳过，时序不精确。
 * 故本件经内层 JTable 的 {@code ListSelectionModel} 挂 {@code ListSelectionListener}
 * （{@code !getValueIsAdjusting()} 收口；内层表经 BFS 定位，与 {@link AstCrudPage}
 * 内层表接线先例同构），鼠标点击 / 键盘上下键 / 程序 {@link #setSelectedRawRow(int)}
 * 三路统一覆盖。<b>同值重选（选择未变化）不重复渲染</b>（renderer 身份 + 数据版本 +
 * 行号三元组等值短路）。</p>
 *
 * <p><b>渲染契约与兜底</b>：选中行 r → {@code renderer.apply(r, rows.get(r))}
 * （rawRow = 数据视图行号、values = 该行原始值数组快照）；renderer <b>抛
 * RuntimeException 或返回 null → 日志记录（AstLog）+ 保持旧详情不炸</b>（未渲染过则
 * 保持占位）；无 renderer 配置时选中不换装（保持占位）。无选择/初始/{@code setRows}
 * 清选（AstTable 既有口径）→ 右侧显示占位（默认 {@code AstEmpty(masterview.placeholder)}，
 * 可经 {@link #setDetailPlaceholder} 换装；无选择时设置立即生效）。</p>
 *
 * <p><b>列与数据语义</b>：AstTable 列构造期固定（模型不可变），{@link #setMasterColumns}
 * <b>重建</b> master 表（AstCrudPage.setColumns 同构）——旧数据/旧选择不迁移（列结构
 * 已变），右侧回占位；{@link #setMasterData} 行数据经防御性快照（行数组逐行拷贝）
 * 灌表，行宽须匹配当前列数（先 setMasterColumns 再 setMasterData；占位表单列）。
 * 分栏默认 40/60（{@code setResizeWeight(0.4)}），拖动重分栏后两侧子组件自适应
 * （repaint/revalidate 走 {@link AstSplit} 既有）。</p>
 *
 * <p><b>增量口与加载态（W17-T1）</b>：{@link #addMasterRow}/{@link #updateMasterRow}/
 * {@link #removeMasterRow} 为 {@link #setMasterData} 全量替换外的<b>内存模式</b>增量口
 * （loader 模式抛 IllegalStateException——页内切片直改将被翻页回填覆写，
 * {@link AstCrudPage#removeMemoryRows} 同款裁定；越界静默 no-op，composite 增量口惯例）。
 * 选择变化公开回调 {@link #setOnSelectionChanged}——用户点击/键盘/程序选三路统一，
 * 行值快照负载、异常留痕不炸。{@link #setLoading(boolean)} 统一加载态（主区切
 * {@link AstSkeleton} 骨架卡；loader 取数自动进出，AstRecordList :546 先例形态）。
 * {@link #refreshDetail()} 强制重渲染（公开化既有私有联动落点，选择驱动路径不经它）。</p>
 */
public class AstMasterDetailView extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstMasterDetailView.class);

    /** master（左）侧默认分栏权重：40/60。 */
    public static final double MASTER_SPLIT_WEIGHT = 0.4;

    /** master 表宿主（AstSplit 子组件构造期固定，换表经本容器换装）。 */
    private final JPanel masterHolder = new JPanel(new BorderLayout());
    /** detail 换装容器（BorderLayout CENTER 整体替换）。 */
    private final JPanel detailPane = new JPanel(new BorderLayout());

    /** 详情栏外沿（2026-11-30 间距审计：原四面全裸——md(16)，与 master 侧列表沿一致）。 */
    private static final java.awt.Insets DETAIL_PAD = java.awt.Insets.class.cast(
            new java.awt.Insets(16, 16, 16, 16));
    /** 无选择占位（默认 AstEmpty(masterview.placeholder)，可换装）。 */
    private JComponent placeholder;
    /** 当前右侧内容（详情组件或占位）。 */
    private JComponent currentDetail;
    /** 当前右侧是否占位（占位换装/详情恢复的判据）。 */
    private boolean showingPlaceholder;
    /** master 表（当前实例；setMasterColumns 重建换新）。 */
    private AstTable master;
    /** master 内层 JTable（选择监听挂载点；随换表重定位）。 */
    private JTable innerTable;
    /** 内层表选择监听（换表时卸旧挂新）。 */
    private ListSelectionListener selectionListener;
    /** 行数据快照（setMasterData 防御性拷贝；renderer 行值来源）。 */
    private List<Object[]> data = new ArrayList<Object[]>();
    /** 数据版本（setMasterData/setMasterColumns 自增；同值渲染短路键之一）。 */
    private int dataVersion;
    /** 详情渲染器。 */
    private BiFunction<Integer, Object[], JComponent> renderer;
    /** 上次成功渲染的行号（-1 = 无；占位态复位）。 */
    private int lastRenderedRow = -1;
    /** 上次成功渲染所用 renderer（身份比较；换渲染器强制重渲染）。 */
    private BiFunction<Integer, Object[], JComponent> lastRenderedRenderer;
    /** 上次成功渲染时的数据版本。 */
    private int lastRenderedDataVersion = -1;
    /** 底部分页器（V2-3 loader 模式出现并 totalCount 驱动；内存模式在档但隐藏）。 */
    private final AstPagination pager = new AstPagination();
    /** loader 模式数据装载器（{@link #setMasterData} 置 null 互斥——后设者生效）。 */
    private DataLoader loader;
    /** 装载序号（防在途回填串页：每次装载启动/模式切换/换列自增，回填时等值才落表）。 */
    private int loadSeq;
    /** loader 模式筛选参数快照（本件无筛选通道，恒空只读 Map——{@link DataLoader} 参数契约）。 */
    private static final Map<String, Object> EMPTY_FILTER_PARAMS = Collections.emptyMap();
    /** 加载态（W17-T1 统一模式：主区切骨架卡；loader 取数期间自动进出）。 */
    private boolean loading;
    /** 加载骨架（TABLE 型；动画仅加载态期间运行——零空闲时钟，AstRecordList 教训）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.TABLE, 6);
    /** 主区二态内容卡：content(split) / loading(骨架)。 */
    private final JPanel bodyCards = new JPanel(new CardLayout());
    /** 内容卡键（split 主区）。 */
    private static final String BODY_CONTENT = "content";
    /** 加载卡键（骨架）。 */
    private static final String BODY_LOADING = "loading";
    /** 选择变化公开回调（W17-T1；null = 未配/清除）。 */
    private Consumer<Object[]> selectionCallback;
    /** 回调水位（上次通知的选中行号，-1 起步——渲染收口路径幂等去重；换表重建复位）。 */
    private int notifiedSelectionRow = -1;

    /**
     * 构造：左 master（占位单列 AstTable，SINGLE 单选）+ 右 detail（默认占位
     * {@code AstEmpty(masterview.placeholder)}）装入 {@link AstSplit}（40/60 可拖分栏）。
     */
    public AstMasterDetailView() {
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        setLayout(new BorderLayout());
        setOpaque(false);
        masterHolder.setOpaque(false);
        detailPane.setOpaque(false);
        detailPane.setBorder(new EmptyBorder(new java.awt.Insets(16, 16, 16, 16)));   // 间距审计：详情栏 md(16) 外沿
        placeholder = new AstEmpty(AstMessages.get("masterview.placeholder"));
        installMaster(new AstTable(new AstTableColumn[]{ new AstTableColumn("", 120) }));
        showPlaceholder();
        AstSplit split = new AstSplit(masterHolder, detailPane);
        split.setResizeWeight(MASTER_SPLIT_WEIGHT);
        // W17-T1 加载态：主区二态卡（setLoading 切换；AstRecordList/SectionCard 三态卡先例形态）
        bodyCards.setOpaque(false);
        bodyCards.add(split, BODY_CONTENT);
        JPanel loadingCard = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, theme().getSpaceMd()));
        loadingCard.setOpaque(false);
        loadingCard.add(loadingSkeleton);
        bodyCards.add(loadingCard, BODY_LOADING);
        add(bodyCards, BorderLayout.CENTER);
        // V2-3：loader 模式底部翻页器（默认隐藏；setMasterLoader 时出现，与 AstCrudPage 右对齐同构）
        JPanel pagerLine = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pagerLine.setOpaque(false);
        pagerLine.setBorder(new EmptyBorder(theme().getSpaceSm(), 0, 0, 0));
        pagerLine.add(pager);
        pager.setVisible(false);
        revalidate(); repaint();   // BorderLayout 不重排——可见性切换须显式收敛（批二十一复审）
        pager.addPageChangeListener(new IntConsumer() {
            public void accept(int page) { onPageChanged(page); }
        });
        add(pagerLine, BorderLayout.SOUTH);
    }

    // ==================== master 列与数据 ====================

    /**
     * 设置 master 列（<b>重建</b> master 表，单选与选择接线自动迁移）。
     * 列结构已变：既有行数据与选择不迁移（右侧回占位），随后需重新
     * {@link #setMasterData}。
     *
     * @param cols 列定义（非 null、非空；元素 null 由 AstTable 拒绝）
     * @throws IllegalArgumentException cols 为 null 或空数组
     */
    public void setMasterColumns(AstTableColumn... cols) {
        if (cols == null) throw new IllegalArgumentException("cols must not be null");
        if (cols.length == 0) throw new IllegalArgumentException("cols must have at least one column");
        data = new ArrayList<Object[]>();
        dataVersion++;
        loadSeq++;                              // 作废在途回填（旧列宽与新页行不匹配，不得落新表）
        notifiedSelectionRow = -1;              // 换表选择已空、旧表监听已卸——水位手动复位（新表同号选择须照常首发）
        setLoading(false);                      // 在途回填被作废后无人复位加载态——兜底（AstRecordList R1 先例）
        installMaster(new AstTable(cols));
        showPlaceholder();                      // 换表无选择事件，直接回占位
    }

    /**
     * 设置 master 行数据（内存模式全量直显；loader 模式见 {@link #setMasterLoader}，
     * 两者互斥后设者生效）。行数组经防御性逐行拷贝后灌表（调用方后续改原数组不影响
     * 视图与 renderer 收值）；AstTable {@code setRows} 清空选择（既有口径）→ 右侧回占位。
     * 行宽须匹配当前列数。
     *
     * @param rows 行数据（非 null；元素非 null 且长度 == 当前列数）
     * @throws IllegalArgumentException rows 为 null，或任一行为 null / 行宽不匹配
     */
    public void setMasterData(List<Object[]> rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        int leaves = master.getColumnCount();
        List<Object[]> copy = new ArrayList<Object[]>(rows.size());
        for (Object[] row : rows) {
            if (row == null) throw new IllegalArgumentException("row must not be null");
            if (row.length != leaves) {
                throw new IllegalArgumentException("row length (" + row.length
                        + ") must match master columns (" + leaves + ")");
            }
            copy.add(Arrays.copyOf(row, row.length));
        }
        loader = null;                          // 互斥：后设者生效（内存接管，loader 失效）
        pager.setVisible(false);
        restartAtFirstPage();                   // 作废在途回填 + 页号回 1（CrudPage 同口径）
        setLoading(false);                      // 在途回填被作废后无人复位加载态——兜底（AstRecordList R1 先例）
        data = copy;
        dataVersion++;
        master.setRows(copy);                   // 清选事件路 → refreshDetail
        refreshDetailFromSelection();           // 无事件路径（本就无选择）确定性收口
    }

    // ==================== master 行增量口（W17-T1，仅内存模式） ====================

    /**
     * 内存模式增量口：末尾追加一行（W17-T1，{@link #setMasterData} 全量替换外）。行值经
     * 防御性拷贝镜像进数据快照，表格走 {@link AstTable#addRow} 手术式入列（既有行编辑
     * 会话收口、撤销历史保留）。元素 {@code null} 由 AstTable 拒绝（IAE）——<b>增量口
     * 写入口径</b>（全量口 {@link #setMasterData} 允许 null 元素，两口径并存 javadoc 写死）。
     * 追加触发视图重建清选（AstTable addRow 既有口径）：选择变化回调收 {@code null}、
     * 右侧回占位。<b>仅内存模式可用</b>：loader 模式数据为页内切片，直改将被翻页回填
     * 覆写——抛 IllegalStateException（{@link AstCrudPage#removeMemoryRows} 同款裁定；
     * loader 侧请在数据源修改后翻页/重载）。
     *
     * @param row 行数据（非 null；长度 == 当前列数；元素非 null）
     * @throws IllegalArgumentException row 为 null / 行宽不匹配 / 含 null 元素（此时数据不动——先表后镜像）
     * @throws IllegalStateException loader 模式（内存全量不在档）
     */
    public void addMasterRow(Object[] row) {
        requireMemoryMode("addMasterRow");
        master.addRow(row);                     // 先表后镜像：表校验抛 IAE 则镜像不动（原子）
        data.add(Arrays.copyOf(row, row.length));
        dataVersion++;
        refreshDetailFromSelection();           // 无事件路径确定性收口（清选已回占位，幂等）
    }

    /**
     * 内存模式增量口：原位更新一行（W17-T1）。行值经防御性拷贝替换数据快照该行，表格走
     * {@link AstTable#setValueAt} 逐格程序写入（<b>选择保留</b>、不整表重建）；随后数据
     * 版本自增并联动刷新——更新的是当前选中行时，右侧详情立即按新值重渲染（更新其他行时
     * 版本自增使选中行详情幂等重渲染一次，内容不变）。写入顺序为<b>镜像先于表格
     * setValueAt</b>（与 {@link #addMasterRow}/{@link #removeMasterRow} 的先表后镜像相反，
     * 系有意）：行值先经全量预验证（null / 行宽 / 元素非 null + 越界预判），后续
     * {@link AstTable#setValueAt} 不可能再抛合同异常——镜像已写而表格未写的分歧窗口
     * 不可达，两侧恒同步落定（add/remove 侧靠表校验先行保镜像不动，同一原子性目标、
     * 各自顺序依据不同）。<b>越界静默 no-op</b>（composite
     * 增量口惯例，{@link AstCrudPage#removeMemoryRows} 越界跳过同款）；行值非法抛
     * IllegalArgumentException——实参契约与数据状态无关，先校验后越界判定。
     * <b>仅内存模式可用</b>（loader 模式 ISE，裁定见 {@link #addMasterRow}）。
     *
     * @param row 数据视图行号（越界静默 no-op）
     * @param values 新行值（非 null；长度 == 当前列数；元素非 null——AstTable 程序写入口径）
     * @throws IllegalArgumentException values 为 null / 行宽不匹配 / 含 null 元素（此时数据不动）
     * @throws IllegalStateException loader 模式（内存全量不在档）
     */
    public void updateMasterRow(int row, Object[] values) {
        requireMemoryMode("updateMasterRow");
        if (values == null) throw new IllegalArgumentException("values must not be null");
        int leaves = master.getColumnCount();
        if (values.length != leaves) {
            throw new IllegalArgumentException("row length (" + values.length
                    + ") must match master columns (" + leaves + ")");
        }
        for (Object v : values) {
            if (v == null) throw new IllegalArgumentException("row values must not contain null");
        }
        if (row < 0 || row >= data.size()) return;   // 越界静默 no-op（composite 增量口惯例）
        data.set(row, Arrays.copyOf(values, values.length));
        dataVersion++;
        for (int col = 0; col < values.length; col++) {
            master.setValueAt(row, col, values[col]);   // 逐格写入：选择保留、不整表重建
        }
        refreshDetailFromSelection();           // 版本已自增 → 选中行（含被更新行）重渲染
    }

    /**
     * 内存模式增量口：按数据视图行号删除一行（W17-T1）。表格走 {@link AstTable#removeRows}
     * 手术式删行（存活行编辑/撤销历史随行保留）；数据快照同步移除、版本自增。删除触发清选
     * （AstTable removeRows 既有口径）：选择变化回调收 {@code null}、右侧回占位。
     * <b>越界静默 no-op</b>（同 {@link #updateMasterRow} 口径）。
     * <b>仅内存模式可用</b>（loader 模式 ISE，裁定见 {@link #addMasterRow}）。
     *
     * @param row 数据视图行号（越界静默 no-op）
     * @throws IllegalStateException loader 模式（内存全量不在档）
     */
    public void removeMasterRow(int row) {
        requireMemoryMode("removeMasterRow");
        if (row < 0 || row >= data.size()) return;   // 越界静默 no-op（composite 增量口惯例）
        master.removeRows(row);                 // 先表后镜像（越界已预判，此处不抛）
        data.remove(row);
        dataVersion++;
        refreshDetailFromSelection();           // 无事件路径确定性收口（幂等）
    }

    /** 增量口内存模式守卫（AstCrudPage.removeMemoryRows 同款裁定：loader 页内切片不可直改）。 */
    private void requireMemoryMode(String op) {
        if (loader != null) {
            throw new IllegalStateException(op
                    + " 仅内存模式可用（先 setMasterData；loader 模式请在数据源侧修改后重载）");
        }
    }

    // ==================== master 数据 loader 模式（V2-3） ====================

    /**
     * 进入 loader 模式（V2-3）：master 数据改由 {@link DataLoader} 异步分页装载——
     * {@code load(page, pageSize, 空参数快照)} 在 {@code AsyncTasks} 工作线程执行，
     * 回填（灌表 + 分页器 totalCount 驱动）在 EDT；底部出现 {@link AstPagination}
     * （右对齐，AstCrudPage 同构）。页号回 1 立即首载；与 {@link #setMasterData}
     * 互斥——<b>后设者生效</b>（内存接管时 loader 失效、分页器隐藏；再设 loader 重新接管）。
     *
     * <p><b>rawRow 语义申报（loader 模式）</b>：选择联动契约不变，但 renderer 收到的
     * rawRow / {@link #getSelectedRawRow()} / {@link #setSelectedRawRow(int)} 均为
     * <b>当前页内行号</b>（0 起，翻页重置）——不是全量行号。renderer 收到的行值数组
     * 仍是当前页该行的原始值快照（正确性不受影响）；业务需要全量定位时请在 loader 侧
     * 以「页号 × 页大小 + 页内行号」自行换算。</p>
     *
     * <p>装载范式与 {@link AstCrudPage} 同构（seq 防串页：快速翻页/模式切换/换列时在途
     * 回填按序号作废）；{@code load} 抛异常或返回 null → {@code AstNotification.error}
     * （宿主 = 组件窗口祖先，页面未入窗回退全局门面），<b>当前数据与页号不动</b>。
     * 本件无筛选通道，{@code filterParams} 恒为空只读 Map（{@link DataLoader} 参数契约）。
     * 页大小取分页器当前值（默认 10，可经 {@link AstPagination#setPageSize} 调整）。</p>
     *
     * @param l 数据装载器（非 null；线程契约见 {@link DataLoader} 类注释）
     * @throws IllegalArgumentException l 为 null
     */
    public void setMasterLoader(DataLoader l) {
        if (l == null) throw new IllegalArgumentException("loader must not be null");
        loader = l;
        pager.setVisible(true);
        revalidate(); repaint();
        restartAtFirstPage();
    }

    /** 翻页监听落点：loader 在档即装载目标页（内存模式本件无分页切片，no-op）。 */
    private void onPageChanged(int page) {
        if (loader != null) loadAsync(page);
    }

    /** 作废在途回填并回第 1 页（AstPagination setCurrentPage 恒触发页监听，即使页号未变）。 */
    private void restartAtFirstPage() {
        loadSeq++;
        pager.setCurrentPage(1);
    }

    /** loader 模式异步装载（序号防在途串页；异常/null 回填走 Notification，数据与页号不动；
     *  取数期间自动进入加载态、回填成功/失败自动退出——AstRecordList 先例同款）。 */
    private void loadAsync(final int page) {
        final DataLoader l = loader;
        if (l == null || master == null) return;
        final int seq = ++loadSeq;
        final int pageSize = pager.getPageSize();
        setLoading(true);                       // 取数期间骨架卡（W17-T1 统一加载态）
        org.swelement.framework.AsyncTasks.run(
                new org.swelement.framework.AsyncTasks.BackgroundTask<DataLoader.PageResult>() {
                    public DataLoader.PageResult run() { return l.load(page, pageSize, EMPTY_FILTER_PARAMS); }
                },
                new org.swelement.framework.AsyncTasks.SuccessCallback<DataLoader.PageResult>() {
                    public void onSuccess(DataLoader.PageResult result) {
                        if (seq != loadSeq) return;           // 在途作废（翻页/模式切换/换列；加载态由新装载接管）
                        if (result == null) {                // 契约：null 按异常路径处理
                            setLoading(false);               // W18-T3：收尾先行，不依赖呈现
                                                             // 成败（守卫分支亦必达）
                            notifyLoadError(new IllegalStateException("loader returned null PageResult"));
                            return;
                        }
                        List<Object[]> copy = new ArrayList<Object[]>(result.rows.size());
                        for (Object[] row : result.rows) {
                            copy.add(row == null ? new Object[master.getColumnCount()]
                                                 : Arrays.copyOf(row, row.length));
                        }
                        data = copy;
                        dataVersion++;
                        pager.setTotal(result.totalCount);
                        if (pager.getCurrentPage() > pager.getTotalPages() && pager.getTotalPages() >= 1) {
                            pager.setCurrentPage(pager.getTotalPages());   // 总数收缩回夹（批二十一复审同 CrudPage）
                            return;                          // 回夹触发新装载，加载态由其接管
                        }
                        master.setRows(copy);                // 清选事件路 → 回占位
                        refreshDetailFromSelection();        // 无事件路径确定性收口
                        setLoading(false);
                    }
                },
                new org.swelement.framework.AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) {
                        if (seq != loadSeq) return;
                        setLoading(false);               // W18-T3：收尾先行——失败路 loading
                                                         // 必退出（不依赖呈现成败）
                        notifyLoadError(e);              // W18-T3：未入窗静默跳过呈现（stderr 留痕）
                    }
                });
    }

    /** 装载失败呈现（AstNotification error，宿主=组件窗口祖先——确定性，不依赖活动窗口
     *  解析；未入窗〔自检/无头〕无处挂载则落 stderr 不炸回调链——AstRecordList
     *  notifyLoadError 先例同款，W18-T3；不动数据不翻页）。失败路 {@code setLoading(false)}
     *  收尾已在调用点先行（不依赖本方法成败）。 */
    private void notifyLoadError(Exception e) {
        String detail = e.getMessage() == null || e.getMessage().isEmpty() ? e.toString() : e.getMessage();
        String title = AstMessages.get("masterview.load-error-title");
        String message = AstMessages.getFmt("masterview.load-error", detail);
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w instanceof javax.swing.RootPaneContainer) {
            AstNotification.show(w, AstNotification.NotificationType.ERROR, title, message);
            return;
        }
        // W18-T3 owner-null 守卫：未入窗〔自检/无头〕静默跳过呈现、AstLog 留痕
        // （AstRecordList.notifyLoadError 先例同款）；不回退全局门面——无活动窗口场景
        // AstNotification.show(owner==null) 自身 IAE（AstNotification :220），异常灌回
        // 回调链曾吞掉 onFailure 的 setLoading(false) 收尾（骨架滞留病理，㉕b 未入窗钉）。
        LOG.warn(title + ": " + message);
    }

    // ==================== 加载态（W17-T1 统一模式） ====================

    /**
     * 加载态开关（统一模式，AstRecordList/AstSectionCard 先例形态）：主区
     * （master+detail 分栏整体）切 TABLE 型 {@link AstSkeleton} 骨架卡——骨架动画仅
     * 加载期间运行（零空闲时钟）；幂等（同态重复设置不动作）。生命周期：手动开关即设
     * 即生效；loader 模式取数期间自动进入、回填成功/失败自动退出（AstRecordList 先例
     * 同款）；{@link #setMasterData}/{@link #setMasterColumns} 重灌兜底退出（在途回填
     * 作废后无人复位的 R1 先例）。加载卡为无文字纯骨架——AA 文字对不适用（块色经
     * AstSkeleton 自身自检）。加载态只覆盖主区视觉，不阻断程序 API（底部翻页器保持
     * 可见，翻页/重载照常）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        ((CardLayout) bodyCards.getLayout()).show(bodyCards, b ? BODY_LOADING : BODY_CONTENT);
        revalidate();
        repaint();
    }

    // ==================== detail 渲染通道 ====================

    /**
     * 设置详情渲染器：选中行 r → {@code r.apply(r, data.get(r))} 的返回组件换装右侧。
     * <b>配置即生效</b>——已有选中时立即按当前选中渲染（换渲染器换装）；
     * 无选中保持占位。渲染失败兜底见类注释「渲染契约与兜底」。
     *
     * @param r 渲染器（非 null）
     * @throws IllegalArgumentException r 为 null
     */
    public void setDetailRenderer(BiFunction<Integer, Object[], JComponent> r) {
        if (r == null) throw new IllegalArgumentException("renderer must not be null");
        renderer = r;
        refreshDetailFromSelection();           // renderer 身份入短路键 → 选中态立即重渲染
    }

    /**
     * 强制刷新右侧详情（W17-T1：公开化既有私有 {@code refreshDetailFromSelection}——
     * 裁定不另写渲染通道；私有名保留为内部联动路径的本体，见其注释）。与选择驱动路径
     * 的差别：本方法<b>重置同值短路键</b>后重走渲染——renderer 闭包引用的外部状态
     * （文案/主题/外部数据）变化后无需重选即可重取内容；选中行号未变化，故<b>不触发
     * {@link #setOnSelectionChanged} 回调</b>。无选择/renderer 未配置时幂等保持占位
     * 不炸；renderer 返回 null/抛异常的兜底同选择驱动路径（保持旧详情）。
     */
    public void refreshDetail() {
        lastRenderedDataVersion = -1;           // 短路键失配 → 强制重渲染（选择驱动路径不经此，幂等不受扰）
        refreshDetailFromSelection();
    }

    /**
     * 设置无选择占位（默认 {@code AstEmpty(masterview.placeholder)}）。
     * 当前正显示占位时立即换装新占位；显示详情时下次回占位生效。
     *
     * @param c 占位组件（非 null）
     * @throws IllegalArgumentException c 为 null
     */
    public void setDetailPlaceholder(JComponent c) {
        if (c == null) throw new IllegalArgumentException("placeholder must not be null");
        placeholder = c;
        if (showingPlaceholder) {
            setDetailContent(placeholder, true);
        }
    }

    // ==================== 选择 API（数据视图行号口径） ====================

    /**
     * 当前选中行（数据视图行号口径，与 renderer 收到的 rawRow 同一空间；
     * <b>loader 模式下 = 当前页内行号</b>，翻页重置——见类注释「数据双模式」）。
     *
     * @return 选中行号；无选择返回 -1
     */
    public int getSelectedRawRow() {
        return master == null ? -1 : master.getSelectedRow();
    }

    /**
     * 内部驱动分页器（W11 getters；loader 模式底部右对齐，内存模式隐藏但仍可读）。
     *
     * @return 分页器（构造即有，永不 null）
     */
    public AstPagination getPagination() { return pager; }

    /**
     * 当前选中行的值快照（W11 getters；数据视图行，与 {@link #getSelectedRawRow} 同索引空间）。
     * 防御性副本。
     *
     * @return 行值数组副本；无选择返回 null
     */
    public Object[] getSelectedRowValues() {
        int row = getSelectedRawRow();
        if (row < 0 || row >= data.size()) return null;
        return Arrays.copyOf(data.get(row), data.get(row).length);
    }

    /**
     * 程序选中（联动详情渲染）。选择未变化（同值重选）不重复渲染；
     * {@code -1} 清选回占位。best-effort 滚动 master 表使该行可见。
     *
     * @param rawRow 数据视图行号；-1 清空选择
     * @throws IndexOutOfBoundsException rawRow 越界（AstTable 门面口径）
     */
    public void setSelectedRawRow(int rawRow) {
        master.setSelectedRow(rawRow);          // 事件路 → refreshDetail（选择变化时）
        scrollMasterToRow(rawRow);
        refreshDetailFromSelection();           // 无事件路径（同值/无变化）确定性收口
    }

    /**
     * 设置选择变化公开回调（W17-T1，挂在既有内层 ListSelectionListener→联动落点链上）：
     * master 选中行变化即触发——用户点击/键盘导航（监听路）、程序 {@link #setSelectedRawRow}
     * 路、数据重灌/增删行清选路统一覆盖；<b>同值重选不重发</b>（水位去重）。负载为选中行
     * 值数组<b>防御性快照</b>（每次通知独立拷贝，与 {@link #getSelectedRowValues()} 同物；
     * W16 终审 M-1 可变负载快照先例）；清选（-1）收 {@code null}。回调异常经 AstLog 留痕
     * 不外抛，选择与渲染联动不受扰（W13-T1 广播留痕先例）。仅<b>选中行号变化</b>才
     * 通知——水位按行号去重，任何行号未变的选中保持均不触发本回调：{@link #refreshDetail()}
     * 强制重渲染、{@link #updateMasterRow} 行值原位更新均不重发（<b>含当前选中行被
     * updateMasterRow 原位更新</b>——行号未变即不重发，详情重渲染照常、选择回调不发）。
     * 传 {@code null} 清除回调（AstFilterBar.setOnQuery 同款）。
     *
     * @param cb 选择回调（null = 清除）
     */
    public void setOnSelectionChanged(Consumer<Object[]> cb) {
        selectionCallback = cb;
    }

    // ==================== 内部装配 ====================

    /** 换装 master 表：卸旧接线 → 单选模式 → holder 换装 → 挂新选择接线。 */
    private void installMaster(AstTable t) {
        unwireSelection();
        master = t;
        t.setSelectionMode(AstTable.SELECTION_SINGLE);
        masterHolder.removeAll();
        masterHolder.add(t, BorderLayout.CENTER);
        masterHolder.revalidate();
        masterHolder.repaint();
        wireSelection();
    }

    /** 定位新表内层 JTable 并挂选择监听（选择变化 → 右侧渲染联动）。 */
    private void wireSelection() {
        innerTable = findInnerTable(master);
        if (innerTable != null) {
            innerTable.getSelectionModel().addListSelectionListener(
                    selectionListener = new ListSelectionListener() {
                        public void valueChanged(ListSelectionEvent e) {
                            if (!e.getValueIsAdjusting()) refreshDetailFromSelection();
                        }
                    });
        }
    }

    /** 卸掉旧内层表上的选择监听（换表重建时）。 */
    private void unwireSelection() {
        if (innerTable != null && selectionListener != null) {
            innerTable.getSelectionModel().removeListSelectionListener(selectionListener);
        }
        innerTable = null;
        selectionListener = null;
    }

    /**
     * 选择 → 渲染联动落点（监听路/程序路/数据路共用；幂等）。W17-T1 公开化裁定：
     * 本体保留私有（既有调用点零改动、语义不变），公开入口 {@link #refreshDetail()}
     * 重置短路键后转发至此（强制重渲染语义）。首位先走选择回调通知（与渲染联动正交）。
     */
    private void refreshDetailFromSelection() {
        notifySelectionChanged();
        int row = master == null ? -1 : master.getSelectedRow();
        if (row < 0 || row >= data.size() || renderer == null) {
            if (!showingPlaceholder) showPlaceholder();
            return;
        }
        // 同值短路：行号 + renderer 身份 + 数据版本等值且当前非占位 → 免重渲染
        if (!showingPlaceholder && row == lastRenderedRow
                && renderer == lastRenderedRenderer && dataVersion == lastRenderedDataVersion) {
            return;
        }
        try {
            JComponent c = renderer.apply(row, data.get(row));
            if (c == null) {
                LOG.warn("detail renderer returned null for row "
                        + row + "; keeping previous detail");
                return;
            }
            setDetailContent(c, false);
            lastRenderedRow = row;
            lastRenderedRenderer = renderer;
            lastRenderedDataVersion = dataVersion;
        } catch (RuntimeException e) {
            LOG.warn("detail renderer failed for row "
                    + row + "; keeping previous detail", e);
        }
    }

    /**
     * 选择回调通知（W17-T1）：水位去重（选中行号未变化不重发——渲染收口路径高频进入），
     * 负载为行值防御性快照（清选 null）；回调异常 AstLog 留痕不外抛（联动不受扰）。
     */
    private void notifySelectionChanged() {
        int row = master == null ? -1 : master.getSelectedRow();
        if (row == notifiedSelectionRow) return;
        notifiedSelectionRow = row;
        Consumer<Object[]> cb = selectionCallback;
        if (cb == null) return;
        Object[] payload = (row >= 0 && row < data.size())
                ? Arrays.copyOf(data.get(row), data.get(row).length) : null;
        try {
            cb.accept(payload);
        } catch (RuntimeException e) {
            LOG.warn("selection callback failed; keeping selection flow", e);
        }
    }

    /** 右侧换装（BorderLayout CENTER 整体替换）。 */
    private void setDetailContent(JComponent c, boolean isPlaceholder) {
        detailPane.removeAll();
        detailPane.add(c, BorderLayout.CENTER);
        detailPane.revalidate();
        detailPane.repaint();
        currentDetail = c;
        showingPlaceholder = isPlaceholder;
    }

    /** 回占位（渲染短路键复位：重选回详情须重渲染）。 */
    private void showPlaceholder() {
        setDetailContent(placeholder, true);
        lastRenderedRow = -1;
        lastRenderedRenderer = null;
        lastRenderedDataVersion = -1;
    }

    /** best-effort 滚动 master 表使数据行可见（桥行重演经公开模型 API；失败静默）。 */
    private void scrollMasterToRow(int dataRow) {
        if (dataRow < 0 || innerTable == null || master == null) return;
        try {
            AstTableModel m = master.getModel();
            if (dataRow >= m.viewRowCount()) return;
            int extra = 0;
            for (int i = 0; i < dataRow; i++) if (m.isExpandedView(i)) extra++;
            int bridgeRow = dataRow + extra;
            if (bridgeRow >= innerTable.getRowCount()) return;
            int vr = innerTable.convertRowIndexToView(bridgeRow);
            if (vr >= 0) innerTable.scrollRectToVisible(innerTable.getCellRect(vr, 0, true));
        } catch (RuntimeException ignore) {
            // 滚动是可选增强：布局未定/映射失效等场景不炸主流程
        }
    }

    // ==================== 自检（java -ea） ====================

    /** 自检入口。 */
    /** 自检入口。失败路径同样清扫顶层窗（断言红时通知弹层若在显示期，
     *  AWT 非守护线程会挂住 JVM——全量跑「超时红」的放大器；AstCrudPage main 先例
     *  W18-T3），扫完再抛。 */
    public static void main(String[] args) {
        try {
            new AstMasterDetailView().selfCheck();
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
     * 自检（java -ea）：W18-T3 未入窗失败路钉（㉕b：加载态必退出+stderr 留痕+不抛 IAE）→
     * 守卫（列/数据/渲染器/占位 null 的 IAE）→ 构造（40/60 分栏、初始占位、无选择）→
     * 主表选择联动 Detail 渲染等分组断言。
     */
    @Override protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();

        // ---- ㉕b W18-T3 未入窗失败路钉（owner-null 呈现守卫；CrudPage ⒂-5b 同款）：离屏
        //      构造〔不挂窗的真实形态〕loader 抛异常。修前病理：notifyLoadError → 全局门面
        //      回退 → AstNotification.show(owner==null) 抛 IAE（AstNotification :220）→
        //      onFailure 的 setLoading(false) 被跳过 → 加载骨架永久滞留。钉：加载态必退出
        //      （守卫分支亦必达）+ System.err 留痕 + 不抛 IAE（AstRecordList 范本同款）。
        //      置于自检最前：先于任何窗体可见，保 activeWindow()==null 前置（修前 IAE 复现
        //      确定性——后半程的 host/lvHost 窗体在场会喂活全局门面、掩掉病理） ----
        {
            final java.io.ByteArrayOutputStream mdErr = new java.io.ByteArrayOutputStream();
            final java.io.PrintStream mdPrevErr = System.err;
            final String mdPrevLogEnc = System.setProperty(AstLog.ENCODING_PROPERTY, "UTF-8");   // 与截获流一致，见 utf8Err
            System.setErr(utf8Err(mdErr));
            final AstMasterDetailView mdOff = new AstMasterDetailView();   // 未入窗真实形态
            mdOff.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
            mdOff.setMasterLoader(new DataLoader() {
                public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                    throw new RuntimeException("boom（W18-T3 未入窗失败路钉）");
                }
            });
            AstSplit mdOffSplit = findAstSplit(mdOff);
            boolean mdOffSettled = false;
            for (int i = 0; i < 40 && !mdOffSettled; i++) { sleepMs(100); mdOffSettled = mdOffSplit.isVisible(); }
            System.setErr(mdPrevErr);
            if (mdPrevLogEnc == null) System.clearProperty(AstLog.ENCODING_PROPERTY);
            else System.setProperty(AstLog.ENCODING_PROPERTY, mdPrevLogEnc);
            String mdErrText = new String(mdErr.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            assert mdOffSettled : "未入窗失败路加载态必须退出（收尾不依赖呈现——守卫分支亦必达）";
            assert mdErrText.contains("AstMasterDetailView:")
                    && mdErrText.contains(AstMessages.get("masterview.load-error-title"))
                    : "未入窗失败路应 AstLog 留痕（静默跳过呈现）";
            assert !mdErrText.contains("IllegalArgumentException")
                    : "未入窗失败路不得抛 IAE（修前 AstNotification :220 病理）, got " + mdErrText;
        }

        // ---- ⑴ 守卫（IAE） ----
        boolean threw = false;
        try { new AstMasterDetailView().setMasterColumns((AstTableColumn[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setMasterColumns(null) 应 IAE"; threw = false;
        try { new AstMasterDetailView().setMasterColumns(new AstTableColumn[0]); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setMasterColumns(空数组) 应 IAE"; threw = false;
        try { new AstMasterDetailView().setMasterData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setMasterData(null) 应 IAE"; threw = false;
        try { new AstMasterDetailView().setDetailRenderer(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDetailRenderer(null) 应 IAE"; threw = false;
        try { new AstMasterDetailView().setDetailPlaceholder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDetailPlaceholder(null) 应 IAE";

        // ---- ⑴.5 W11 getters 钉：getPagination 构造即有 / getSelectedRowValues 读回 ----
        AstMasterDetailView gview = new AstMasterDetailView();
        assert gview.getPagination() != null && gview.getPagination() instanceof AstPagination
                : "getPagination 构造即有（内部驱动件）";
        gview.setMasterColumns(new AstTableColumn("列甲", 100), new AstTableColumn("列乙", 100));
        java.util.List<Object[]> grows = new java.util.ArrayList<Object[]>();
        grows.add(new Object[]{ "甲1", "甲2" });
        grows.add(new Object[]{ "乙1", "乙2" });
        gview.setMasterData(grows);
        gview.setSelectedRawRow(1);
        assert java.util.Arrays.equals(gview.getSelectedRowValues(), new Object[]{ "乙1", "乙2" })
                : "getSelectedRowValues 读回（数据视图行值）";
        gview.setSelectedRawRow(-1);
        assert gview.getSelectedRowValues() == null : "无选择 getSelectedRowValues null";

        // ---- ⑵ 构造：split 分栏存在两子非空、默认 40/60、初始占位 AstEmpty(masterview.placeholder)、无选择 ----
        AstMasterDetailView view = new AstMasterDetailView();
        JSplitPane split = findSplitPane(view);
        assert split != null : "构造后应内含 JSplitPane（AstSplit）";
        assert split.getLeftComponent() != null && split.getRightComponent() != null
                : "split 两侧子组件均应非空";
        assert Math.abs(split.getResizeWeight() - 0.4) < 1e-9
                : "master 侧默认分栏权重应为 0.4, got " + split.getResizeWeight();
        assert view.getSelectedRawRow() == -1 : "初始应无选择, got " + view.getSelectedRawRow();
        AstEmpty ph = findAstEmpty(view);
        assert ph != null && AstMessages.get("masterview.placeholder").equals(ph.getDescription())
                : "初始右侧应为默认占位 AstEmpty(masterview.placeholder), got " + (ph == null ? "null" : ph.getDescription());

        // ---- ⑶ 列/数据：setMasterColumns 建列 → setMasterData 灌行；未选仍占位 ----
        view.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        AstTable master = findAstTable(view);
        assert master != null : "应能定位 master AstTable";
        assert master.getColumnCount() == 2 : "setMasterColumns 后列数应为 2, got " + master.getColumnCount();
        assert master.getRowCount() == 0 : "重建后初始 0 行, got " + master.getRowCount();
        List<Object[]> rows = new ArrayList<Object[]>();
        rows.add(new Object[]{ "A", 10 });
        rows.add(new Object[]{ "B", 20 });
        rows.add(new Object[]{ "C", 30 });
        view.setMasterData(rows);
        assert master.getRowCount() == 3 : "setMasterData 后应 3 行, got " + master.getRowCount();
        assert "A".equals(master.getValueAt(0, 0)) : "首行首列 A, got " + master.getValueAt(0, 0);
        assert view.getSelectedRawRow() == -1 : "灌数据后无选择";
        assert findAstEmpty(view) != null : "无选择时右侧应保持占位";

        // ---- ⑷ 真实 MouseEvent 点击行 1 → renderer 收 (1, {B,20})，右侧换装 ----
        final List<Integer> callsRow = new ArrayList<Integer>();
        final List<Object[]> callsVals = new ArrayList<Object[]>();
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) {
                callsRow.add(row);
                callsVals.add(vals);
                return new JLabel("detail-" + vals[0]);
            }
        });
        JTable inner = findInnerTable(view);
        assert inner != null : "应能定位 master 内层 JTable";
        assert inner.getSelectionModel().getSelectionMode()
                == javax.swing.ListSelectionModel.SINGLE_SELECTION : "master 应为单选模式";
        clickRow(inner, 1);
        assert view.getSelectedRawRow() == 1 : "点击行 1 后 getSelectedRawRow()=1, got " + view.getSelectedRawRow();
        assert callsRow.size() == 1 && callsRow.get(0) == 1
                : "renderer 应恰收一次 rawRow=1, got " + callsRow;
        assert callsVals.get(0).length == 2 && "B".equals(callsVals.get(0)[0]) && Integer.valueOf(20).equals(callsVals.get(0)[1])
                : "renderer 行值应为 {B,20}, got " + java.util.Arrays.toString(callsVals.get(0));
        assert findLabelByText(view, "detail-B") != null : "右侧应换装为行 1 的详情组件";
        assert findAstEmpty(view) == null : "选中后右侧不应再显占位";

        // ---- ⑸ 切另一行 → 更新；旧组件移除 ----
        clickRow(inner, 2);
        assert view.getSelectedRawRow() == 2 : "切行 2, got " + view.getSelectedRawRow();
        assert callsRow.size() == 2 && callsRow.get(1) == 2 : "renderer 第二次应收 rawRow=2, got " + callsRow;
        assert findLabelByText(view, "detail-C") != null : "行 2 详情应显示";
        assert findLabelByText(view, "detail-B") == null : "行 1 旧详情应移除";

        // ---- ⑹ setSelectedRawRow 程序路 → 联动渲染 ----
        view.setSelectedRawRow(0);
        assert view.getSelectedRawRow() == 0 : "程序选中行 0, got " + view.getSelectedRawRow();
        assert callsRow.size() == 3 && callsRow.get(2) == 0 : "程序路应触发 renderer(0), got " + callsRow;
        assert inner.getSelectedRow() >= 0 : "程序路应同步内核表选中";

        // ---- ⑺ 清选（-1）→ 回占位 ----
        view.setSelectedRawRow(-1);
        assert view.getSelectedRawRow() == -1 : "清选后 -1, got " + view.getSelectedRawRow();
        assert findAstEmpty(view) != null : "清选后右侧应回占位";
        assert findLabelByText(view, "detail-A") == null : "清选后旧详情应移除";

        // ---- ⑻ renderer 异常/返回 null：System.err + 保持旧详情不炸 ----
        clickRow(inner, 1);
        assert findLabelByText(view, "detail-B") != null : "异常用例前置：行 1 详情在位";
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { throw new RuntimeException("boom（MasterDetailView 自检异常路径）"); }
        });
        clickRow(inner, 2);
        assert view.getSelectedRawRow() == 2 : "renderer 抛异常不应吞选择联动, got " + view.getSelectedRawRow();
        assert findLabelByText(view, "detail-B") != null : "renderer 抛异常应保持旧详情（行 1 组件）";
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { return null; }
        });
        view.setSelectedRawRow(0);
        assert findLabelByText(view, "detail-B") != null : "renderer 返回 null 应保持旧详情";
        // 恢复正常 renderer：配置即按当前选中（行 0）立即渲染
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { return new JLabel("detail2-" + vals[0]); }
        });
        assert findLabelByText(view, "detail2-A") != null : "恢复 renderer 后应按当前选中（行 0）立即渲染";
        view.setSelectedRawRow(2);
        assert findLabelByText(view, "detail2-C") != null : "切行 2 后恢复联动";

        // ---- ⑼ 空数据/换数据 → 选择清空回占位 ----
        view.setMasterData(new ArrayList<Object[]>());
        assert master.getRowCount() == 0 : "空数据 0 行";
        assert view.getSelectedRawRow() == -1 : "空数据后无选择";
        assert findAstEmpty(view) != null : "空数据后右侧回占位";
        view.setMasterData(rows);
        assert view.getSelectedRawRow() == -1 : "重灌数据选择不保留（AstTable setRows 口径）";

        // ---- ⑩ 自定义占位 ----
        JLabel customPh = new JLabel("自定义占位");
        view.setDetailPlaceholder(customPh);
        assert findLabelByText(view, "自定义占位") != null : "无选择时应显示自定义占位";
        assert findAstEmpty(view) == null : "自定义占位应取代默认 AstEmpty";

        // ---- ⑪ setMasterColumns 重建：数据清、选择清、回占位（自定义占位保留） ----
        view.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        AstTable rebuilt = findAstTable(view);
        assert rebuilt != master : "setMasterColumns 应重建 master 表";
        assert rebuilt.getColumnCount() == 2 && rebuilt.getRowCount() == 0 : "重建后 2 列 0 行";
        assert view.getSelectedRawRow() == -1 : "重建后无选择";
        assert findLabelByText(view, "自定义占位") != null : "重建后仍显（自定义）占位";

        // ---- ⑫ 同值重选不重复渲染 ----
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { return new JLabel("stable-" + vals[0]); }
        });
        List<Object[]> rows2 = new ArrayList<Object[]>();
        rows2.add(new Object[]{ "X", 1 });
        rows2.add(new Object[]{ "Y", 2 });
        view.setMasterData(rows2);
        view.setSelectedRawRow(0);
        final int[] stableCalls = { 0 };
        view.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) {
                stableCalls[0]++;
                return new JLabel("stable-" + vals[0]);
            }
        });
        view.setSelectedRawRow(0);   // 同值重选
        clickRow(findInnerTable(view), 0);   // 同行再点
        assert stableCalls[0] == 1
                : "选择未变化（同值程序选 + 同行再点）不应重复渲染, got " + stableCalls[0];

        // ---- ⑬ split 拖动重分栏不炸、两侧子自适应（真实窗口 validate） ----
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.JFrame host = new javax.swing.JFrame("MasterDetailView SC");
                    try {
                        host.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                        host.getContentPane().setLayout(new java.awt.BorderLayout());
                        host.getContentPane().add(view, java.awt.BorderLayout.CENTER);
                        host.setSize(800, 480);
                        host.setVisible(true);
                        host.validate();
                        JSplitPane sp = findSplitPane(view);
                        int before = sp.getDividerLocation();
                        sp.setDividerLocation(before + 180);   // 模拟用户拖动
                        host.validate();
                        assert sp.getLeftComponent().getWidth() > 0 && sp.getRightComponent().getWidth() > 0
                                : "拖动后两侧子组件应仍有非零尺寸";
                        assert Math.abs(sp.getDividerLocation() - (before + 180)) <= 2
                                : "拖动落位应生效, got " + sp.getDividerLocation();
                    } finally { host.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- ⑭ 对比度：组件自显唯一文案（占位描述，AstEmpty 同口径 token 对）AA 达标 ----
        assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                "AstMasterDetailView 占位描述 on fillBlank");

        // ---- ⑮ i18n：masterview.placeholder zh/en 锚点（三包齐落由 AstMessages BATCH10 断言） ----
        assert "选择左侧条目查看详情".equals(AstMessages.get("masterview.placeholder"))
                : "zh masterview.placeholder=" + AstMessages.get("masterview.placeholder");
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "Select an item to view details".equals(AstMessages.get("masterview.placeholder"))
                    : "en masterview.placeholder=" + AstMessages.get("masterview.placeholder");
        } finally {
            AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        }

        // ---- ⑯ V2-3 loader 守卫：setMasterLoader(null) IAE ----
        boolean threwL = false;
        try { new AstMasterDetailView().setMasterLoader(null); } catch (IllegalArgumentException e) { threwL = true; }
        assert threwL : "setMasterLoader(null) 应 IAE";

        // ---- ⑰ loader 模式：透传(page/pageSize)/工作线程装载/回填/totalCount 驱动分页器 ----
        final AstMasterDetailView lv = new AstMasterDetailView();
        lv.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        assert findAstPagination(lv) != null && !findAstPagination(lv).isVisible()
                : "未设 loader 前分页器应在档但不可见";
        javax.swing.JFrame lvHost = new javax.swing.JFrame("MasterDetailView loader SC");
        lvHost.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        lvHost.getContentPane().setLayout(new BorderLayout());
        lvHost.getContentPane().add(lv, BorderLayout.CENTER);
        lvHost.setSize(800, 480);
        lvHost.setVisible(true);
        final List<int[]> lCalls = new ArrayList<int[]>();
        final boolean[] lOnEdt = { true };
        final RuntimeException[] lBoom = { null };
        lv.setMasterLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                if (lBoom[0] != null) throw lBoom[0];
                assert filterParams != null && filterParams.isEmpty()
                        : "filterParams 应为空快照（非 null）, got " + filterParams;
                lCalls.add(new int[]{ p, ps });
                lOnEdt[0] = SwingUtilities.isEventDispatchThread();
                List<Object[]> rows = new ArrayList<Object[]>();
                for (int i = 1; i <= ps; i++) rows.add(new Object[]{ "页" + p + "行" + i, i });
                return new PageResult(rows, 35);
            }
        });
        sleepMs(400);
        assert lCalls.size() == 1 && lCalls.get(0)[0] == 1 && lCalls.get(0)[1] == 10
                : "loader 首载应 load(1,10), got " + Arrays.deepToString(lCalls.toArray());
        assert !lOnEdt[0] : "load 应在 AsyncTasks 工作线程执行（非 EDT）";
        AstPagination lvPager = findAstPagination(lv);
        assert lvPager.isVisible() : "loader 模式底部应出现分页器";
        assert lvPager.getTotalCount() == 35 : "totalCount=35 驱动分页器, got " + lvPager.getTotalCount();
        assert lvPager.getTotalPages() == 4 : "35/10 → 4 页, got " + lvPager.getTotalPages();
        AstTable lvMaster = findAstTable(lv);
        assert lvMaster.getRowCount() == 10 && "页1行1".equals(lvMaster.getValueAt(0, 0))
                : "loader 页行应灌表, got " + lvMaster.getRowCount() + " 行";

        // ---- ⑱ 选择联动（页内行号语义）：renderer 收 (页内 rawRow, 行值快照) ----
        final List<Integer> ldRows = new ArrayList<Integer>();
        final List<Object[]> ldVals = new ArrayList<Object[]>();
        lv.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) {
                ldRows.add(row);
                ldVals.add(vals);
                return new JLabel("ld-" + vals[0]);
            }
        });
        clickRow(findInnerTable(lv), 2);
        assert lv.getSelectedRawRow() == 2 : "loader 模式选择联动不变, got " + lv.getSelectedRawRow();
        assert ldRows.size() == 1 && ldRows.get(0) == 2
                : "rawRow 应为当前页内行号 2, got " + ldRows;
        assert "页1行3".equals(ldVals.get(0)[0])
                : "renderer 行值快照应取自当前页, got " + Arrays.toString(ldVals.get(0));
        lvPager.setCurrentPage(2);
        sleepMs(400);
        assert lCalls.size() == 2 && lCalls.get(1)[0] == 2
                : "翻页应 load(2,..), got " + Arrays.deepToString(lCalls.toArray());
        assert "页2行1".equals(lvMaster.getValueAt(0, 0)) : "第 2 页内容, got " + lvMaster.getValueAt(0, 0);
        assert lv.getSelectedRawRow() == -1 : "换页清选（AstTable setRows 口径）";
        assert findAstEmpty(lv) != null : "换页后右侧应回占位";
        clickRow(findInnerTable(lv), 0);
        assert ldRows.size() == 2 && ldRows.get(1) == 0 && "页2行1".equals(ldVals.get(1)[0])
                : "第 2 页 rawRow 应重新从 0 起（页内行号语义）, got " + ldRows;

        // ---- ⑲ load 异常：AstNotification error（宿主=窗口祖先）、数据不动、可恢复 ----
        final int rowsBefore = lvMaster.getRowCount();
        final String cellBefore = String.valueOf(lvMaster.getValueAt(0, 0));
        lBoom[0] = new RuntimeException("boom（MasterDetailView 自检异常路径）");
        int notifBefore = countNotificationCards();
        lvPager.setCurrentPage(3);
        sleepMs(400);
        assert lvMaster.getRowCount() == rowsBefore : "异常后行数不动, got " + lvMaster.getRowCount();
        assert cellBefore.equals(String.valueOf(lvMaster.getValueAt(0, 0))) : "异常后数据不动";
        assert lvPager.getCurrentPage() == 3 : "异常路径页号停留请求页 3, got " + lvPager.getCurrentPage();
        boolean notified = false;
        for (int i = 0; i < 20 && !notified; i++) {
            if (countNotificationCards() > notifBefore) notified = true;
            else sleepMs(100);
        }
        assert notified : "load 异常应出现 AstNotification error 卡片";
        lBoom[0] = null;
        lvPager.setCurrentPage(4);
        sleepMs(400);
        assert "页4行1".equals(String.valueOf(lvMaster.getValueAt(0, 0)))
                : "异常恢复后翻页正常, got " + lvMaster.getValueAt(0, 0);

        // ---- ⑳ 序号防串页：慢装载在途连翻，收敛到最后一次请求页 ----
        final java.util.concurrent.CountDownLatch slowGate = new java.util.concurrent.CountDownLatch(1);
        lv.setMasterLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                try { slowGate.await(5, java.util.concurrent.TimeUnit.SECONDS); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ "慢" + p, p });
                return new PageResult(rows, 40);
            }
        });
        sleepMs(200);
        lvPager.setCurrentPage(3);
        slowGate.countDown();
        boolean settled = false;
        for (int i = 0; i < 40 && !settled; i++) {
            sleepMs(100);
            settled = "慢3".equals(String.valueOf(findAstTable(lv).getValueAt(0, 0)));
        }
        assert settled : "在途回填应按装载序号收敛到最后请求页（防串页）, got "
                + findAstTable(lv).getValueAt(0, 0);

        // ---- ㉑ 互斥切换：setMasterData 后 loader 失效+分页器隐藏+页号回 1；loader 再接管重首载 ----
        final List<Integer> muxPages = new ArrayList<Integer>();
        final DataLoader muxLoader = new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                muxPages.add(p);
                List<Object[]> rows = new ArrayList<Object[]>();
                rows.add(new Object[]{ "M" + p, p });
                return new PageResult(rows, 20);
            }
        };
        lv.setMasterLoader(muxLoader);
        sleepMs(300);
        assert muxPages.size() == 1 && muxPages.get(0) == 1 : "互斥前置：loader 再接管应 load(1), got " + muxPages;
        assert findAstPagination(lv).getCurrentPage() == 1 : "loader 接管页号回 1";
        int muxCallsBefore = muxPages.size();
        lv.setMasterData(rows);
        assert !findAstPagination(lv).isVisible() : "内存接管分页器应隐藏";
        assert findAstPagination(lv).getCurrentPage() == 1 : "内存接管页号回 1";
        assert lvMaster.getRowCount() == 3 && "A".equals(lvMaster.getValueAt(0, 0))
                : "内存接管应全量灌表, got " + lvMaster.getValueAt(0, 0);
        sleepMs(300);
        assert muxPages.size() == muxCallsBefore
                : "setMasterData 后 loader 不得再被调用, got +" + (muxPages.size() - muxCallsBefore);
        lvPager.setCurrentPage(2);
        assert lvMaster.getRowCount() == 3 && "A".equals(lvMaster.getValueAt(0, 0))
                && "B".equals(lvMaster.getValueAt(1, 0))
                : "内存模式全量直显（分页器翻页不切片）, got "
                  + lvMaster.getValueAt(0, 0) + "/" + lvMaster.getValueAt(1, 0);
        sleepMs(200);
        assert muxPages.size() == muxCallsBefore : "内存模式翻页不应触发 loader";
        lv.setMasterLoader(muxLoader);
        sleepMs(300);
        assert muxPages.size() == muxCallsBefore + 1 && muxPages.get(muxPages.size() - 1) == 1
                : "loader 再接管应重首载 load(1), got " + muxPages;
        assert findAstPagination(lv).getCurrentPage() == 1 : "loader 再接管页号回 1";

        // ---- ㉒ i18n：masterview.load-error / load-error-title zh+en ----
        assert "加载失败".equals(AstMessages.get("masterview.load-error-title"))
                : "zh masterview.load-error-title=" + AstMessages.get("masterview.load-error-title");
        assert "数据加载失败：boom".equals(AstMessages.getFmt("masterview.load-error", "boom"))
                : "zh masterview.load-error=" + AstMessages.getFmt("masterview.load-error", "boom");
        // i18n 锚点：切换 + 断言在 EDT 上（线程契约 §6.2）——宿主窗口开着，主线程切换会被投递。
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstMessages.setLocale(java.util.Locale.ENGLISH);
                try {
                    assert "Load failed".equals(AstMessages.get("masterview.load-error-title"))
                            : "en masterview.load-error-title=" + AstMessages.get("masterview.load-error-title");
                    assert "Failed to load data: boom".equals(AstMessages.getFmt("masterview.load-error", "boom"))
                            : "en masterview.load-error=" + AstMessages.getFmt("masterview.load-error", "boom");
                } finally {
                    AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
                }
            }});
        } catch (java.lang.reflect.InvocationTargetException | InterruptedException e) {
            throw new RuntimeException(e);
        }

        // ---- ㉓ W17-T1 事件钉：setOnSelectionChanged——真实点击/程序选/清选三路触发、行值快照负载、
        //      同值不重发、回调异常留痕不炸、null 清除、refreshDetail 强制重渲染（不触发回调） ----
        final AstMasterDetailView cv = new AstMasterDetailView();
        cv.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        cv.setMasterData(rows);
        final List<Object[]> cbRows = new ArrayList<Object[]>();
        cv.setOnSelectionChanged(new java.util.function.Consumer<Object[]>() {
            public void accept(Object[] rowValues) { cbRows.add(rowValues); }
        });
        clickRow(findInnerTable(cv), 1);                    // 用户路（真实 MouseEvent 派发）
        assert cbRows.size() == 1 : "点击选择应触发回调一次, got " + cbRows.size();
        assert cbRows.get(0) != null && "B".equals(cbRows.get(0)[0]) && Integer.valueOf(20).equals(cbRows.get(0)[1])
                : "回调负载应为选中行值快照 {B,20}, got " + Arrays.toString(cbRows.get(0));
        cv.setSelectedRawRow(2);                            // 程序路
        assert cbRows.size() == 2 && "C".equals(cbRows.get(1)[0])
                : "程序选择也应触发回调, got " + cbRows.size();
        cv.setSelectedRawRow(-1);                           // 清选
        assert cbRows.size() == 3 && cbRows.get(2) == null
                : "清选应回调 null（清除语义）, got " + (cbRows.size() == 3 ? Arrays.toString(cbRows.get(2)) : cbRows.size());
        cv.setSelectedRawRow(2);
        cv.setSelectedRawRow(2);                            // 同值重选：水位去重不重发
        assert cbRows.size() == 4 : "同值重选不应重复回调, got " + cbRows.size();
        cv.setOnSelectionChanged(new java.util.function.Consumer<Object[]>() {
            public void accept(Object[] rowValues) { throw new RuntimeException("boom（MasterDetailView 回调异常路径）"); }
        });
        clickRow(findInnerTable(cv), 0);                    // 回调抛异常：留痕不炸、选择与占位联动不受扰
        assert cv.getSelectedRawRow() == 0 : "回调异常不应吞选择, got " + cv.getSelectedRawRow();
        assert findAstEmpty(cv) != null : "回调异常路径右侧保持占位（renderer 未配）不炸";
        cv.setOnSelectionChanged(null);                     // null = 清除（FilterBar.setOnQuery 同款）
        cv.setSelectedRawRow(1);
        assert cv.getSelectedRawRow() == 1 : "清除回调后选择照常";
        final List<Integer> frRows = new ArrayList<Integer>();
        final int cbBefore = cbRows.size();
        cv.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { frRows.add(row); return new JLabel("fr-" + vals[0]); }
        });
        cv.setSelectedRawRow(1);
        int afterSelect = frRows.size();
        assert afterSelect == 1 && findLabelByText(cv, "fr-B") != null : "refreshDetail 钉前置：选中行 1 渲染";
        cv.refreshDetail();                                  // 强制重渲染（无选择变化）
        assert frRows.size() == afterSelect + 1 && frRows.get(frRows.size() - 1) == 1
                : "refreshDetail 应强制 renderer 重取内容, got " + frRows;
        assert cbRows.size() == cbBefore : "refreshDetail 不应触发选择回调";
        assert findLabelByText(cv, "fr-B") != null : "强制刷新后详情内容保持";
        cv.setSelectedRawRow(-1);
        cv.refreshDetail();                                  // 无选择强刷：回占位幂等不炸
        assert findAstEmpty(cv) != null : "无选择 refreshDetail 应保持占位";

        // ---- ㉔ W17-T1 增量钉：addMasterRow/updateMasterRow/removeMasterRow（内存模式；越界静默 no-op；
        //      loader 模式 ISE；选中行 update 原位换值+选择保留+详情联动） ----
        final AstMasterDetailView iv = new AstMasterDetailView();
        iv.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        iv.setMasterData(rows);
        AstTable ivMaster = findAstTable(iv);
        iv.addMasterRow(new Object[]{ "D", 40 });
        assert ivMaster.getRowCount() == 4 : "addMasterRow 应 +1 行, got " + ivMaster.getRowCount();
        assert "D".equals(ivMaster.getValueAt(3, 0)) : "新增行应落末位, got " + ivMaster.getValueAt(3, 0);
        threw = false;
        try { iv.addMasterRow(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addMasterRow(null) 应 IAE"; threw = false;
        try { iv.addMasterRow(new Object[]{ "宽度不匹配" }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addMasterRow 行宽不匹配应 IAE"; threw = false;
        try { iv.addMasterRow(new Object[]{ null, 1 }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addMasterRow 含 null 元素应 IAE（AstTable 写入口径）"; threw = false;
        final List<Object[]> upVals = new ArrayList<Object[]>();
        iv.setDetailRenderer(new BiFunction<Integer, Object[], JComponent>() {
            public JComponent apply(Integer row, Object[] vals) { upVals.add(vals); return new JLabel("up-" + vals[0]); }
        });
        iv.setSelectedRawRow(0);
        int upBefore = upVals.size();
        iv.updateMasterRow(0, new Object[]{ "A2", 99 });
        assert "A2".equals(ivMaster.getValueAt(0, 0)) && Integer.valueOf(99).equals(ivMaster.getValueAt(0, 1))
                : "updateMasterRow 应原位换值, got " + ivMaster.getValueAt(0, 0) + "/" + ivMaster.getValueAt(0, 1);
        assert ivMaster.getRowCount() == 4 : "update 不改行数";
        assert iv.getSelectedRawRow() == 0 : "update 选中行应保留";
        assert upVals.size() == upBefore + 1 && "A2".equals(upVals.get(upVals.size() - 1)[0])
                : "update 选中行应驱动详情重渲染（新值）, got " + upVals.size();
        assert findLabelByText(iv, "up-A2") != null : "详情应显示更新后内容";
        threw = false;
        try { iv.updateMasterRow(0, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "updateMasterRow 行值 null 应 IAE"; threw = false;
        try { iv.updateMasterRow(0, new Object[]{ "宽" }); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "updateMasterRow 行宽不匹配应 IAE"; threw = false;
        iv.updateMasterRow(99, new Object[]{ "越界", 0 });   // 越界静默 no-op（composite 增量口惯例）
        assert ivMaster.getRowCount() == 4 && iv.getSelectedRawRow() == 0 : "update 越界应静默 no-op";
        iv.removeMasterRow(1);
        assert ivMaster.getRowCount() == 3 : "removeMasterRow 应 -1 行, got " + ivMaster.getRowCount();
        assert "A2".equals(ivMaster.getValueAt(0, 0)) && "C".equals(ivMaster.getValueAt(1, 0))
                && "D".equals(ivMaster.getValueAt(2, 0))
                : "删除行 1 后后续行应前移, got " + ivMaster.getValueAt(0, 0) + "/" + ivMaster.getValueAt(1, 0)
                  + "/" + ivMaster.getValueAt(2, 0);
        assert iv.getSelectedRawRow() == -1 : "删除应清选（AstTable removeRows 口径）";
        assert findAstEmpty(iv) != null : "删除清选后应回占位";
        iv.removeMasterRow(99);                              // 越界静默 no-op
        assert ivMaster.getRowCount() == 3 : "remove 越界应静默 no-op";
        final AstMasterDetailView ivl = new AstMasterDetailView();
        ivl.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        ivl.setMasterLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                return new PageResult(new ArrayList<Object[]>(), 0);
            }
        });
        sleepMs(400);
        threw = false;
        try { ivl.addMasterRow(new Object[]{ "x", 1 }); } catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 addMasterRow 应 ISE"; threw = false;
        try { ivl.updateMasterRow(0, new Object[]{ "x", 1 }); } catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 updateMasterRow 应 ISE"; threw = false;
        try { ivl.removeMasterRow(0); } catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 removeMasterRow 应 ISE";

        // ---- ㉕ W17-T1 loading 钉（统一模式，AstRecordList :546/AstSectionCard :400 先例形态）：
        //      主区骨架卡切换/幂等/内容恢复/loader 取数自动进出。加载卡无文字纯骨架——
        //      AA 文字对不适用（先例同款；块色经 AstSkeleton 自身自检） ----
        final AstMasterDetailView lv2 = new AstMasterDetailView();
        lv2.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
        lv2.setMasterData(rows);
        AstTable lv2Master = findAstTable(lv2);
        AstSplit lv2Split = findAstSplit(lv2);   // 加载卡切换的是 AstSplit 包装件（内层 JSplitPane 自身标志不动）
        lv2.setLoading(true);
        assert !lv2Split.isVisible() : "加载态主区应切骨架卡（split 卡隐藏）";
        AstSkeleton lv2Sk = findSkeleton(lv2);
        assert lv2Sk != null && lv2Sk.isVisible() : "加载态应显示骨架";
        lv2.setLoading(true);                                // 幂等
        assert !lv2Split.isVisible() : "重复 setLoading(true) 应幂等";
        lv2.setLoading(false);
        assert lv2Split.isVisible() && lv2Master.getRowCount() == 3 : "退出加载态内容应恢复";
        final java.util.concurrent.CountDownLatch gate2 = new java.util.concurrent.CountDownLatch(1);
        lv2.setMasterLoader(new DataLoader() {
            public PageResult load(int p, int ps, Map<String, Object> filterParams) {
                try { gate2.await(5, java.util.concurrent.TimeUnit.SECONDS); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                List<Object[]> r = new ArrayList<Object[]>();
                r.add(new Object[]{ "L1", 1 });
                return new PageResult(r, 1);
            }
        });
        assert !lv2Split.isVisible() : "loader 取数期间应自动进入加载态（骨架卡）";
        gate2.countDown();
        boolean lv2Settled = false;
        for (int i = 0; i < 40 && !lv2Settled; i++) {
            sleepMs(100);
            lv2Settled = lv2Split.isVisible() && "L1".equals(String.valueOf(lv2Master.getValueAt(0, 0)));
        }
        assert lv2Settled : "回填后应退出加载态并落表";

        lvHost.dispose();
        System.out.println("AstMasterDetailView self-check OK");
    }

    // ==================== 测试辅助（BFS/派发，自检专用） ====================

    /** BFS 子树内定位 JSplitPane（AstSplit 内核）。 */
    private static JSplitPane findSplitPane(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JSplitPane) return (JSplitPane) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内定位 AstTable（master 表）。 */
    private static AstTable findAstTable(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstTable) return (AstTable) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内定位 AstTable 子树内层 JTable（经 JScrollPane viewport）。 */
    private static JTable findInnerTable(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JTable && !(c instanceof JTableHeader)) return (JTable) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内定位首个 AstEmpty（右侧占位判定；选中详情期应不存在）。 */
    private static AstEmpty findAstEmpty(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstEmpty) return (AstEmpty) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内按文案找 JLabel。 */
    private static JLabel findLabelByText(Container root, String text) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JLabel && text.equals(((JLabel) c).getText())) return (JLabel) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内定位 AstPagination（loader 模式底部翻页器）。 */
    private static AstPagination findAstPagination(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstPagination) return (AstPagination) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** BFS 子树内定位首个 AstSkeleton（W17-T1 加载态骨架判定）。 */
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

    /** BFS 子树内定位首个 AstSplit（W17-T1 加载态主区卡判定——AstSplit 包装 JSplitPane，卡切换动包装件）。 */
    private static AstSplit findAstSplit(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstSplit) return (AstSplit) c;
            if (c instanceof Container) for (Component ch : ((Container) c).getComponents()) q.add(ch);
        }
        return null;
    }

    /** selfCheck 等待辅助（异步装载回填落地）。 */
    private static void sleepMs(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** 屏上 AstNotification 卡片计数（跨包不可见，按类 SimpleName 探针；与 AstCrudPage 自检同款）。 */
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

    /** 在内层表指定行派发真实鼠标按下/释放/点击（BasicTableUI 选择路径；
     *  modifier 须带 BUTTON1 位——0 位派发会被 UI 的左键守卫忽略，非真实左键）。 */
    private static void clickRow(JTable inner, int row) {
        Rectangle r = inner.getCellRect(row, 0, true);
        long t = System.currentTimeMillis();
        int x = r.x + 2, y = r.y + r.height / 2;
        int mods = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_PRESSED, t, mods, x, y, 1, false));
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_RELEASED, t + 8, mods, x, y, 1, false));
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_CLICKED, t + 8, mods, x, y, 1, false));
    }
}
