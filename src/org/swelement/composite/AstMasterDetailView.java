package org.swelement.composite;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPagination;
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
 * RuntimeException 或返回 null → System.err 记录 + 保持旧详情不炸</b>（未渲染过则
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
 */
public class AstMasterDetailView extends AstContainerComponent {

    /** master（左）侧默认分栏权重：40/60。 */
    public static final double MASTER_SPLIT_WEIGHT = 0.4;

    /** master 表宿主（AstSplit 子组件构造期固定，换表经本容器换装）。 */
    private final JPanel masterHolder = new JPanel(new BorderLayout());
    /** detail 换装容器（BorderLayout CENTER 整体替换）。 */
    private final JPanel detailPane = new JPanel(new BorderLayout());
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

    /**
     * 构造：左 master（占位单列 AstTable，SINGLE 单选）+ 右 detail（默认占位
     * {@code AstEmpty(masterview.placeholder)}）装入 {@link AstSplit}（40/60 可拖分栏）。
     */
    public AstMasterDetailView() {
        setLayout(new BorderLayout());
        setOpaque(false);
        masterHolder.setOpaque(false);
        detailPane.setOpaque(false);
        placeholder = new AstEmpty(AstMessages.get("masterview.placeholder"));
        installMaster(new AstTable(new AstTableColumn[]{ new AstTableColumn("", 120) }));
        showPlaceholder();
        AstSplit split = new AstSplit(masterHolder, detailPane);
        split.setResizeWeight(MASTER_SPLIT_WEIGHT);
        add(split, BorderLayout.CENTER);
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
        data = copy;
        dataVersion++;
        master.setRows(copy);                   // 清选事件路 → refreshDetail
        refreshDetailFromSelection();           // 无事件路径（本就无选择）确定性收口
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

    /** loader 模式异步装载（序号防在途串页；异常/null 回填走 Notification，数据与页号不动）。 */
    private void loadAsync(final int page) {
        final DataLoader l = loader;
        if (l == null || master == null) return;
        final int seq = ++loadSeq;
        final int pageSize = pager.getPageSize();
        org.swelement.framework.AsyncTasks.run(
                new org.swelement.framework.AsyncTasks.BackgroundTask<DataLoader.PageResult>() {
                    public DataLoader.PageResult run() { return l.load(page, pageSize, EMPTY_FILTER_PARAMS); }
                },
                new org.swelement.framework.AsyncTasks.SuccessCallback<DataLoader.PageResult>() {
                    public void onSuccess(DataLoader.PageResult result) {
                        if (seq != loadSeq) return;           // 在途作废（翻页/模式切换/换列）
                        if (result == null) {                // 契约：null 按异常路径处理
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
                            return;
                        }
                        master.setRows(copy);                // 清选事件路 → 回占位
                        refreshDetailFromSelection();        // 无事件路径确定性收口
                    }
                },
                new org.swelement.framework.AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) {
                        if (seq != loadSeq) return;
                        notifyLoadError(e);
                    }
                });
    }

    /** 装载失败呈现（AstNotification error，宿主=组件窗口祖先——确定性，不依赖活动窗口
     *  解析；组件未入窗回退全局门面；不动数据不翻页）。 */
    private void notifyLoadError(Exception e) {
        String detail = e.getMessage() == null || e.getMessage().isEmpty() ? e.toString() : e.getMessage();
        String title = AstMessages.get("masterview.load-error-title");
        String message = AstMessages.getFmt("masterview.load-error", detail);
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w instanceof javax.swing.RootPaneContainer) {
            AstNotification.show(w, AstNotification.NotificationType.ERROR, title, message);
            return;
        }
        AstNotification.error(title, message);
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

    /** 选择 → 渲染联动落点（监听路/程序路/数据路共用；幂等）。 */
    private void refreshDetailFromSelection() {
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
                System.err.println("AstMasterDetailView: detail renderer returned null for row "
                        + row + "; keeping previous detail");
                return;
            }
            setDetailContent(c, false);
            lastRenderedRow = row;
            lastRenderedRenderer = renderer;
            lastRenderedDataVersion = dataVersion;
        } catch (RuntimeException e) {
            System.err.println("AstMasterDetailView: detail renderer failed for row "
                    + row + "; keeping previous detail");
            e.printStackTrace(System.err);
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
    public static void main(String[] args) { new AstMasterDetailView().selfCheck(); }

    /**
     * 自检（java -ea）：守卫（列/数据/渲染器/占位 null 的 IAE）→ 构造（40/60 分栏、
     * 初始占位、无选择）→ 主表选择联动 Detail 渲染等分组断言。
     */
    @Override protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();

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
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "Load failed".equals(AstMessages.get("masterview.load-error-title"))
                    : "en masterview.load-error-title=" + AstMessages.get("masterview.load-error-title");
            assert "Failed to load data: boom".equals(AstMessages.getFmt("masterview.load-error", "boom"))
                    : "en masterview.load-error=" + AstMessages.getFmt("masterview.load-error", "boom");
        } finally {
            AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        }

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
