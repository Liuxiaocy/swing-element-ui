package org.swelement.composite;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstEmpty;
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
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

/**
 * 主从视图（组合层，场景后缀 <b>View</b>）：左 master（{@link AstTable} 简列表，
 * 单选）+ 右 detail（渲染器换装容器），{@link AstSplit} 可拖分栏——「列表选条目、
 * 右侧看详情」场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstMasterDetailView view = new AstMasterDetailView();
 *   view.setMasterColumns(new AstTableColumn("名称", 140), new AstTableColumn("数量", 80));
 *   view.setMasterData(rows);                                        // V1 内存（loader 留批三）
 *   view.setDetailRenderer((rawRow, values) -&gt; buildDetail(values)); // 行值 → 详情组件
 * </pre></p>
 *
 * <p><b>选择联动语义（读源裁定）</b>：master 行<b>选择变化</b>（非点击）→ 右侧换装。
 * AstTable 门面唯一行监听 {@code setRowClickListener} 为<b>单击</b>语义（单槽、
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
        installMaster(new AstTable(cols));
        showPlaceholder();                      // 换表无选择事件，直接回占位
    }

    /**
     * 设置 master 行数据（V1 内存全量；loader 留批三）。行数组经防御性逐行拷贝后
     * 灌表（调用方后续改原数组不影响视图与 renderer 收值）；AstTable {@code setRows}
     * 清空选择（既有口径）→ 右侧回占位。行宽须匹配当前列数。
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
        data = copy;
        dataVersion++;
        master.setRows(copy);                   // 清选事件路 → refreshDetail
        refreshDetailFromSelection();           // 无事件路径（本就无选择）确定性收口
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
     * 当前选中行（数据视图行号口径，与 renderer 收到的 rawRow 同一空间）。
     *
     * @return 选中行号；无选择返回 -1
     */
    public int getSelectedRawRow() {
        return master == null ? -1 : master.getSelectedRow();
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
