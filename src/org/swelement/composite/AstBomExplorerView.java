package org.swelement.composite;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstDescriptions;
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
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * BOM 浏览器（组合层，场景后缀 <b>View</b>）：左树表（{@link AstTable} 树模式——
 * {@link AstTableModel#addRow(int, Object...)} 父先行 DFS 登记）+ 右详情（默认
 * {@link AstDescriptions} 六项，{@link #setDetailRenderer} 可换装），
 * {@link AstSplit} 可拖分栏默认 55/45——「展开物料树、点节点、右侧看详情」场景的
 * 一行级收敛（{@link AstMasterDetailView} 同思路但树模式 + {@link BomNode} 域类型，
 * 不继承）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstBomExplorerView view = new AstBomExplorerView();
 *   view.setBom(new BomNode("XF-300", "变速箱总成", 1, "台")
 *           .child(new BomNode("CL-35", "齿轮轴", 4, "根")));   // 链式建树
 *   view.expandAll();                                            // 全展开（默认只显根）
 *   BomNode sel = view.getSelected();                            // 树行选择 → 节点
 * </pre></p>
 *
 * <p><b>树登记与映射</b>：{@link #setBom} 以 DFS 先序登记（child 的 parent 用登记
 * 序索引；登记序 = 先序展平序），并维护 raw 行号 → {@link BomNode} 映射表——
 * {@link #getSelected()} 按内层表选择（view 行号）→ {@code rawRowOf} → raw →
 * 节点三级换算。{@code setBom} 重建登记 + 映射并清空选择（右侧回占位）；
 * {@code null} 根 = 清空（表 0 行，空态 {@code AstEmpty(bom.empty)}）。</p>
 *
 * <p><b>选择联动语义</b>：树行<b>选择变化</b>（非点击）→ 右侧换装（内层 JTable 的
 * {@code ListSelectionModel} 挂 {@code ListSelectionListener}（{@code !
 * getValueIsAdjusting()} 收口），鼠标点击 / 键盘上下键 / 程序
 * {@link #select(BomNode)} 路统一，与 {@link AstMasterDetailView} 同构）。
 * 选择变化公开回调 {@link #setOnSelect}——用户点击/键盘/程序选中/数据重灌清选
 * 多路统一，节点引用负载、异常留痕不炸（W17-T6，MasterDetailView
 * {@code setOnSelectionChanged} 同款先例）。默认详情 = Descriptions 六项（物料号 / 名称 /
 * 用量 / 单位 / 类型 / 层级深度）；renderer 抛 RuntimeException 或返回 null →
 * System.err 记录 + 保持旧详情不炸。类型缺省按结构推导：叶 = 原料、根 = 成品、
 * 中间层 = 半成品（{@link BomNode#type} 可显式覆写）。同值重选不重复渲染
 * （节点身份 + renderer 身份 + 数据版本三元组等值短路）。</p>
 *
 * <p><b>展开语义</b>：{@code setBom} 后默认全部收起（仅根可见）；
 * {@link #expandAll()}/{@link #collapseAll()} 走模型展开集（{@code treeExpanded}）。
 * {@link #select(BomNode)}/{@link #selectByMaterial(String)} 命中定位走同一通道
 * 逐层展开祖先链（W17-T6）；树展开状态变更经 {@code rebuildView} 清空选择
 * （AstTable 既有口径）→ 右侧回占位。</p>
 */
public class AstBomExplorerView extends AstContainerComponent {

    /** 树表（左）侧默认分栏权重：55/45。 */
    public static final double TREE_SPLIT_WEIGHT = 0.55;

    /**
     * BOM 节点（纯数据类，spec 批四追加契约）：物料号 / 名称 / 用量 / 单位 + 子节点，
     * {@link #child(BomNode)} 链式建树。类型（原料 / 半成品 / 成品）缺省由视图按结构
     * 推导（叶 = 原料、根 = 成品、中间 = 半成品），{@link #type(String)} 可显式覆写。
     * null 字符串防御性归一为空串（模型登记禁 null 值）。
     */
    public static final class BomNode {
        private final String material;
        private final String name;
        private final double qty;
        private final String unit;
        private String type;
        private final List<BomNode> kids = new ArrayList<BomNode>();

        /**
         * @param material 物料号（null 归一空串）
         * @param name     名称（null 归一空串）
         * @param qty      用量（该层 BOM 用量，不递归汇总）
         * @param unit     单位（null 归一空串）
         */
        public BomNode(String material, String name, double qty, String unit) {
            this.material = material == null ? "" : material;
            this.name = name == null ? "" : name;
            this.qty = qty;
            this.unit = unit == null ? "" : unit;
        }

        /**
         * 链式追加子件。
         *
         * @param c 子节点（非 null）
         * @return this（链式）
         * @throws IllegalArgumentException c 为 null
         */
        public BomNode child(BomNode c) {
            if (c == null) throw new IllegalArgumentException("child must not be null");
            kids.add(c);
            return this;
        }

        /** 子节点列表（登记序；live 引用，调用方可继续遍历）。 */
        public List<BomNode> children() { return kids; }

        /** 物料号。 */
        public String getMaterial() { return material; }

        /** 名称。 */
        public String getName() { return name; }

        /** 用量（该层 BOM 用量）。 */
        public double getQty() { return qty; }

        /** 单位。 */
        public String getUnit() { return unit; }

        /** 显式覆写类型（链式；null = 按结构推导）。 */
        public BomNode type(String t) { this.type = t; return this; }

        /** 显式类型（未覆写返回 null）。 */
        public String getType() { return type; }
    }

    /** 树表（构造期固定五列：物料号/名称/用量/单位/类型；用量右对齐）。 */
    private final AstTable tree;
    /** detail 换装容器（BorderLayout CENTER 整体替换）。 */
    private final JPanel detailPane = new JPanel(new BorderLayout());
    /** 无选择占位（默认 AstEmpty(bom.placeholder)）。 */
    private JComponent placeholder;
    /** 当前右侧内容（详情组件或占位）。 */
    private JComponent currentDetail;
    /** 当前右侧是否占位（占位换装/详情恢复的判据）。 */
    private boolean showingPlaceholder;
    /** 详情渲染器（null = 默认 Descriptions 六项）。 */
    private Function<BomNode, JComponent> renderer;
    /** 默认渲染哨兵（短路键身份比较用；apply 不经此入口）。 */
    private static final Function<BomNode, JComponent> DEFAULT_RENDERER = new Function<BomNode, JComponent>() {
        public JComponent apply(BomNode n) { throw new UnsupportedOperationException("sentinel"); }
    };
    /** 当前 BOM 根（null = 空）。 */
    private BomNode root;
    /** raw 行号 → 节点映射（登记序 = DFS 先序；setBom 重建）。 */
    private final List<BomNode> rawNodes = new ArrayList<BomNode>();
    /** raw 行号 → 层级深度（与 rawNodes 平行；根 = 0）。 */
    private final List<Integer> depths = new ArrayList<Integer>();
    /** 数据版本（setBom 自增；同值渲染短路键之一）。 */
    private int dataVersion;
    /** 上次成功渲染的节点（null = 无；占位态复位）。 */
    private BomNode lastRenderedNode;
    /** 上次成功渲染所用 renderer（身份比较；换渲染器强制重渲染）。 */
    private Function<BomNode, JComponent> lastRenderedRenderer;
    /** 上次成功渲染时的数据版本。 */
    private int lastRenderedDataVersion = -1;
    /** 内层 JTable（选择监听挂载点；构造期定位一次，表不重建）。 */
    private final JTable innerTable;
    /** 内层表选择监听。 */
    private final ListSelectionListener selectionListener;
    /** 选中回调（W17-T6；null = 未配置，AstFilterBar.setOnQuery 同款 null 清除）。 */
    private Consumer<BomNode> onSelect;
    /** 上次通知的选中节点（水位去重——同节点/同为清选不重发；身份比较）。 */
    private BomNode lastNotifiedNode;
    /** 程序选中展开定位期守卫（W17-T6）：抑制展开清选（AstTable 口径）的瞬时 null
     *  通知——select/selectByMaterial 收口为恰一次目标节点通知。 */
    private boolean selecting;

    /**
     * 构造：左树表（五列固定 + 单选 + 空态 {@code AstEmpty(bom.empty)}）+ 右详情
     * （默认占位 {@code AstEmpty(bom.placeholder)}）装入 {@link AstSplit}（55/45 可拖分栏）。
     */
    public AstBomExplorerView() {
        setLayout(new BorderLayout());
        setOpaque(false);
        detailPane.setOpaque(false);
        tree = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("bom.col.material"), 140),
                new AstTableColumn(AstMessages.get("bom.col.name"), 170),
                new AstTableColumn(AstMessages.get("bom.col.qty"), 80, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("bom.col.unit"), 70),
                new AstTableColumn(AstMessages.get("bom.col.type"), 90),
        });
        tree.setSelectionMode(AstTable.SELECTION_SINGLE);
        // 内层 JTable 接线须在 setEmptyComponent 之前定位：空态激活时内核视口内容会
        // 换成空态宿主（JTable 暂离组件树，BFS 定位不到）——监听挂在 JTable 选择模型
        // 上，对象不随视口换装失效（重回视口后照常收事件）。
        innerTable = findInnerTable(tree);
        if (innerTable != null) {
            innerTable.getSelectionModel().addListSelectionListener(
                    selectionListener = new ListSelectionListener() {
                        public void valueChanged(ListSelectionEvent e) {
                            if (!e.getValueIsAdjusting()) refreshDetailFromSelection();
                        }
                    });
        } else {
            selectionListener = null;
        }
        tree.setEmptyComponent(new AstEmpty(AstMessages.get("bom.empty")));
        placeholder = new AstEmpty(AstMessages.get("bom.placeholder"));
        showPlaceholder();
        AstSplit split = new AstSplit(tree, detailPane);
        split.setResizeWeight(TREE_SPLIT_WEIGHT);
        add(split, BorderLayout.CENTER);
    }

    // ==================== BOM 数据与树登记 ====================

    /**
     * 设置 BOM 根（DFS 先序树形登记：child 的 parent 用登记序索引）。重建登记与
     * raw → 节点映射，清空选择（右侧回占位）；展开状态一并复位（默认全部收起，
     * 仅根可见——{@link #expandAll()} 全展开）。{@code null} = 清空（表 0 行显空态）。
     *
     * @param root BOM 根节点；null 清空
     */
    public void setBom(BomNode root) {
        this.root = root;
        tree.clearRows();   // 门面口径：模型复位（树登记/展开集/选择一并清）+ 空态视口同步
        rawNodes.clear();
        depths.clear();
        if (root != null) {
            register(root, -1, 0);
            resyncTableViewport();   // 模型侧登记绕过门面 syncEmptyState，强制视口回表
        }
        dataVersion++;
        refreshDetailFromSelection();   // 无事件路径（清选后本就无选择）确定性收口
    }

    /** 模型侧树形登记后视口复位：空态激活期（0 行）内核视口内容为空态宿主，模型直写
     *  不触发门面 {@code syncEmptyState}——经 {@code setEmptyComponent(同件)} 公开
     *  「强制重装」路径先还原视口再按新行数同步（有行 → 回表）。 */
    private void resyncTableViewport() {
        tree.setEmptyComponent(tree.getEmptyComponent());
    }

    /** DFS 先序登记 node（parentRaw = 父行登记序索引；-1 = 根）。
     *  登记序即先序展平序——rawNodes/depths 与模型 raw 行号一一对位。 */
    private void register(BomNode node, int parentRaw, int depth) {
        int idx = tree.getModel().addRow(parentRaw, new Object[]{
                node.getMaterial(), node.getName(), qtyText(node.getQty()), node.getUnit(), typeLabel(node) });
        rawNodes.add(node);
        depths.add(Integer.valueOf(depth));
        for (int i = 0; i < node.children().size(); i++) {
            register(node.children().get(i), idx, depth + 1);
        }
    }

    /**
     * 展开全部已登记父行（模型展开集 {@code treeExpanded} 操作）。树展开状态变更按
     * AstTable 既有口径清空选择 → 右侧回占位。
     */
    public void expandAll() {
        tree.getModel().expandAll();
        refreshDetailFromSelection();   // 展开清选（模型口径）→ 确定性收口回占位
    }

    /** 收起全部已展开父行（清空选择同 {@link #expandAll()} 口径 → 右侧回占位）。 */
    public void collapseAll() {
        tree.getModel().collapseAll();
        refreshDetailFromSelection();   // 收起清选（模型口径）→ 确定性收口回占位
    }

    /**
     * 当前选中节点。
     *
     * @return 选中的 {@link BomNode}（view 行 → raw → 节点映射）；无选择 / 空 BOM 返回 null
     */
    public BomNode getSelected() {
        int v = tree.getSelectedRow();
        if (v < 0) return null;
        AstTableModel m = tree.getModel();
        if (v >= m.viewRowCount()) return null;
        int raw = m.rawRowOf(v);
        return (raw >= 0 && raw < rawNodes.size()) ? rawNodes.get(raw) : null;
    }

    // ==================== 程序选中与公开回调（W17-T6） ====================

    /**
     * 设置选中变化公开回调（W17-T6，挂在既有内层 ListSelectionListener →
     * {@link #refreshDetailFromSelection} 联动链上）：树选中行变化即触发——用户点击/
     * 键盘导航（监听路）、程序 {@link #select(BomNode)}/{@link #selectByMaterial(String)}
     * 路、{@link #setBom} 重灌清选路、{@link #expandAll()}/{@link #collapseAll()} 展开
     * 清选路统一覆盖。<b>同节点重选不重发</b>（水位去重，节点身份比较）；程序选中
     * 展开定位期的展开清选不产生瞬时 null（select 收口为恰一次目标节点通知）。负载为选中
     * {@link BomNode} 引用；清选收 {@code null}。回调异常经 System.err 留痕不外抛，
     * 选择与渲染联动不受扰（W13-T1 广播留痕先例）。传 {@code null} 清除回调。
     *
     * @param cb 选中回调（null = 清除）
     */
    public void setOnSelect(Consumer<BomNode> cb) {
        this.onSelect = cb;
    }

    /**
     * 程序选中（W17-T6，与 {@link AstMasterDetailView#setSelectedRawRow} 同思路）：
     * 按 {@link #setBom} 登记序定位节点 → 逐层展开祖先链（模型展开集
     * {@code treeExpanded} 同通道——收起态下深层节点先展开再选中）→ 选中并 best-effort
     * 滚动至可见。命中即触发 {@link #setOnSelect} 回调（程序选择也触发，W17-T1
     * MasterDetail 先例；同值重选水位去重不重发）。
     *
     * @param node 目标节点（须在当前登记中）；null / 池外未命中静默 no-op
     *        （选中与回调均不变，composite 程序选中口惯例）
     */
    public void select(BomNode node) {
        if (node == null) return;   // 未命中 no-op 语义：null 直接收口
        selectRaw(rawNodes.indexOf(node));
    }

    /**
     * 按物料号程序选中（W17-T6，{@link #select} 的按值查找形态）：按 {@link #setBom}
     * 登记序（DFS 先序）取<b>首个</b>物料号精确匹配（区分大小写）节点 →
     * {@link #select} 语义（祖先链展开 + 选中 + 滚动 + 回调）。
     *
     * @param material 物料号；null / 未命中静默 no-op（选中与回调均不变）
     */
    public void selectByMaterial(String material) {
        if (material == null) return;   // 未命中 no-op 语义：null 直接收口
        for (int i = 0; i < rawNodes.size(); i++) {
            if (rawNodes.get(i).getMaterial().equals(material)) {
                selectRaw(i);
                return;
            }
        }   // 登记序先序扫描完毕无命中 → no-op
    }

    /** raw 行定位收口（select/selectByMaterial 共用）：祖先链逐层展开 → 选中 → 滚动 →
     *  确定性收口（同值重选无事件路径；回调由水位去重防重发）。未命中（raw &lt; 0）no-op。 */
    private void selectRaw(int raw) {
        if (raw < 0 || raw >= rawNodes.size()) return;   // 池外未命中 no-op
        AstTableModel m = tree.getModel();
        selecting = true;   // 展开清选期通知抑制（notifySelect）——不产生瞬时 null 回调
        try {
            for (int p = m.parentOf(raw); p >= 0; p = m.parentOf(p)) {
                if (!m.isTreeExpanded(p)) m.setRowExpanded(p, true);   // 祖先链逐层展开（幂等）
            }
        } finally {
            selecting = false;
        }
        int view = -1;
        for (int v = 0; v < m.viewRowCount(); v++) {
            if (m.rawRowOf(v) == raw) { view = v; break; }
        }
        if (view < 0) return;   // 防御：展开后仍不可见（不应发生）不动作
        tree.setSelectedRow(view);              // 事件路 → 选择联动 + 回调（选择变化时）
        scrollTreeToRow(view);
        refreshDetailFromSelection();           // 无事件路径（同值重选）确定性收口
    }

    /** best-effort 滚动树表使 view 行可见（滚动是可选增强：布局未定等场景不炸主流程，
     *  AstMasterDetailView.scrollMasterToRow 同款口径）。 */
    private void scrollTreeToRow(int view) {
        if (view < 0 || innerTable == null) return;
        try {
            if (view >= innerTable.getRowCount()) return;
            int vr = innerTable.convertRowIndexToView(view);
            if (vr >= 0) innerTable.scrollRectToVisible(innerTable.getCellRect(vr, 0, true));
        } catch (RuntimeException ignore) {
            // 滚动失败不炸主流程
        }
    }

    /**
     * 选中回调通知（W17-T6）：水位去重（节点身份等值不重发——渲染收口路径高频进入），
     * 负载为选中 {@link BomNode} 引用（清选 null）；程序选中展开定位期（{@code selecting}）
     * 通知抑制——展开清选（AstTable 口径）不产生瞬时 null，select/selectByMaterial
     * 收口为恰一次目标节点通知；回调异常 System.err 留痕不外抛（联动不受扰）。
     */
    private void notifySelect(BomNode node) {
        if (selecting) return;
        if (node == lastNotifiedNode) return;
        lastNotifiedNode = node;
        Consumer<BomNode> cb = onSelect;
        if (cb == null) return;
        try {
            cb.accept(node);
        } catch (RuntimeException e) {
            System.err.println("AstBomExplorerView: select callback failed; keeping selection flow");
            e.printStackTrace(System.err);
        }
    }

    // ==================== detail 渲染通道 ====================

    /**
     * 设置详情渲染器：选中节点 → {@code r.apply(node)} 的返回组件换装右侧（默认 =
     * Descriptions 六项，见类注释）。<b>配置即生效</b>——已有选中时立即按当前选中
     * 渲染；无选中保持占位。渲染失败兜底与 MasterDetailView 同契约（异常 / null →
     * System.err + 保持旧详情不炸）。
     *
     * @param r 渲染器（非 null）
     * @throws IllegalArgumentException r 为 null
     */
    public void setDetailRenderer(Function<BomNode, JComponent> r) {
        if (r == null) throw new IllegalArgumentException("renderer must not be null");
        renderer = r;
        refreshDetailFromSelection();   // renderer 身份入短路键 → 选中态立即重渲染
    }

    /** 默认详情工厂（自检对位读取覆写点；返回后经 {@link #fillDefaultDetail} 填六项）。 */
    protected AstDescriptions createDefaultDetail() {
        return new AstDescriptions(2);
    }

    /** 默认详情六项填充（物料号/名称/用量/单位/类型/层级深度；登记序即自检对位序）。 */
    protected void fillDefaultDetail(AstDescriptions d, BomNode node, int depth) {
        d.setTitle(AstMessages.get("bom.detail.title"));
        d.addItem(AstMessages.get("bom.detail.material"), node.getMaterial());
        d.addItem(AstMessages.get("bom.detail.name"), node.getName());
        d.addItem(AstMessages.get("bom.detail.qty"), qtyText(node.getQty()));
        d.addItem(AstMessages.get("bom.detail.unit"), node.getUnit());
        d.addItem(AstMessages.get("bom.detail.type"), typeLabel(node));
        d.addItem(AstMessages.get("bom.detail.depth"), String.valueOf(depth));
    }

    /** 类型缺省按结构推导：叶 = 原料、根 = 成品、中间层 = 半成品（显式覆写优先）。 */
    private String typeLabel(BomNode node) {
        if (node.getType() != null) return node.getType();
        if (node.children().isEmpty()) return AstMessages.get("bom.type.raw");
        return node == root ? AstMessages.get("bom.type.finished")
                            : AstMessages.get("bom.type.semifinished");
    }

    /** 用量文案：整数值去小数尾（1.0 → "1"），否则原样（2.5 → "2.5"）。 */
    private static String qtyText(double q) {
        if (q == Math.rint(q) && !Double.isInfinite(q) && Math.abs(q) < 1e15) {
            return String.valueOf((long) q);
        }
        return String.valueOf(q);
    }

    /** 选择 → 渲染联动落点（监听路/展开路/数据路共用；幂等）。W17-T6 公开化裁定：
     *  本体保留私有语义不变，首位先走选中回调通知（与渲染联动正交）。 */
    private void refreshDetailFromSelection() {
        BomNode sel = null;
        int depth = 0;
        int v = tree.getSelectedRow();
        if (v >= 0) {
            AstTableModel m = tree.getModel();
            if (v < m.viewRowCount()) {
                int raw = m.rawRowOf(v);
                if (raw >= 0 && raw < rawNodes.size()) {
                    sel = rawNodes.get(raw);
                    depth = depths.get(raw).intValue();
                }
            }
        }
        notifySelect(sel);   // W17-T6：选中回调首位通知（水位去重；清选收 null）
        if (sel == null) {
            if (!showingPlaceholder) showPlaceholder();
            return;
        }
        final boolean custom = renderer != null;
        final BomNode node = sel;
        final int d = depth;
        // 同值短路：节点身份 + renderer 身份（默认/自定义）+ 数据版本等值且当前非占位 → 免重渲染
        Function<BomNode, JComponent> key = custom ? renderer : DEFAULT_RENDERER;
        if (!showingPlaceholder && node == lastRenderedNode
                && key == lastRenderedRenderer && dataVersion == lastRenderedDataVersion) {
            return;
        }
        try {
            JComponent c = custom ? renderer.apply(node) : buildDefaultDetail(node, d);
            if (c == null) {
                System.err.println("AstBomExplorerView: detail renderer returned null for "
                        + node.getMaterial() + "; keeping previous detail");
                return;
            }
            setDetailContent(c, false);
            lastRenderedNode = node;
            lastRenderedRenderer = key;
            lastRenderedDataVersion = dataVersion;
        } catch (RuntimeException e) {
            System.err.println("AstBomExplorerView: detail renderer failed for "
                    + node.getMaterial() + "; keeping previous detail");
            e.printStackTrace(System.err);
        }
    }

    /** 默认详情装配（工厂 + 六项填充；两步均为自检可覆写/录制入口）。 */
    private JComponent buildDefaultDetail(BomNode node, int depth) {
        AstDescriptions d = createDefaultDetail();
        fillDefaultDetail(d, node, depth);
        return d;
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
        lastRenderedNode = null;
        lastRenderedRenderer = null;
        lastRenderedDataVersion = -1;
    }

    // ==================== 自检（java -ea） ====================

    /** 自检入口。 */
    public static void main(String[] args) { new AstBomExplorerView().selfCheck(); }

    /**
     * 自检（java -ea）：守卫（setDetailRenderer/BomNode null 的 IAE 与归一）→ 构造
     * （55/45 分栏、初始占位、空态）→ 树表联动/展开/Detail 渲染等分组断言；
     * W17-T6：选中回调三路统一/程序 select 收起态展开定位/selectByMaterial 首个命中/
     * 未命中 no-op/异常留痕（⑪b）。
     */
    @Override protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();

        // ---- ⑴ 守卫（IAE / 归一）----
        boolean threw = false;
        try { new AstBomExplorerView().setDetailRenderer(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDetailRenderer(null) 应 IAE";
        threw = false;
        try { new BomNode("M", "N", 1, "U").child(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "BomNode.child(null) 应 IAE";
        BomNode n0 = new BomNode(null, null, 1, null);
        assert "".equals(n0.getMaterial()) && "".equals(n0.getName()) && "".equals(n0.getUnit())
                : "BomNode null 字符串应归一空串";
        assert n0.getType() == null : "未覆写类型应为 null（结构推导）";
        assert n0.type("自定义") == n0 && "自定义".equals(n0.getType()) : "type() 应链式覆写";

        // ---- ⑵ 构造：split 两子非空、默认 55/45、初始占位 AstEmpty(bom.placeholder)、无选择、空态组件 ----
        AstBomExplorerView view = new AstBomExplorerView();
        JSplitPane split = findSplitPane(view);
        assert split != null : "构造后应内含 JSplitPane（AstSplit）";
        assert split.getLeftComponent() != null && split.getRightComponent() != null
                : "split 两侧子组件均应非空";
        assert Math.abs(split.getResizeWeight() - 0.55) < 1e-9
                : "树表侧默认分栏权重应为 0.55, got " + split.getResizeWeight();
        assert view.getSelected() == null : "初始应无选择";
        AstEmpty ph = findAstEmpty(view);
        assert ph != null && AstMessages.get("bom.placeholder").equals(ph.getDescription())
                : "初始右侧应为默认占位 AstEmpty(bom.placeholder), got " + (ph == null ? "null" : ph.getDescription());
        AstTable treeTable = findAstTable(view);
        assert treeTable != null : "应能定位树表 AstTable";
        assert treeTable.getColumnCount() == 5 : "树表应五列, got " + treeTable.getColumnCount();
        assert treeTable.getEmptyComponent() instanceof AstEmpty
                && AstMessages.get("bom.empty").equals(((AstEmpty) treeTable.getEmptyComponent()).getDescription())
                : "空 BOM 应有 AstEmpty(bom.empty) 空态组件";

        // ---- ⑶ setBom 树登记：DFS 先序 7 节点（含各级子件）；默认收起仅根可见 ----
        final BomNode root = new BomNode("XF-300", "变速箱总成", 1, "台")
                .child(new BomNode("XF-300-A", "上壳体总成", 1, "件")
                        .child(new BomNode("ZC-62", "轴承座", 2, "个"))
                        .child(new BomNode("MF-80", "密封垫", 1, "片")))
                .child(new BomNode("XF-300-B", "下壳体总成", 1, "件")
                        .child(new BomNode("FY-12", "放油塞", 1, "个")))
                .child(new BomNode("CL-35", "齿轮轴", 4, "根"));
        assert root.children().size() == 3 && root.children().get(0).children().size() == 2
                : "链式建树结构前置";
        view.setBom(root);
        AstTableModel m = treeTable.getModel();
        assert m.rawRowCount() == 7 : "树登记 raw 行数应为 7（含各级子件）, got " + m.rawRowCount();
        assert m.isTreeMode() : "父先行登记应激活树模式";
        assert m.viewRowCount() == 1 : "默认全部收起应仅根可见, got " + m.viewRowCount();
        assert "XF-300".equals(treeTable.getValueAt(0, 0)) : "根行物料号, got " + treeTable.getValueAt(0, 0);
        assert "1".equals(treeTable.getValueAt(0, 2)) : "用量整数值去尾（1.0 → 1）, got " + treeTable.getValueAt(0, 2);
        assert AstMessages.get("bom.type.finished").equals(treeTable.getValueAt(0, 4))
                : "根节点类型应为成品（结构推导）, got " + treeTable.getValueAt(0, 4);
        assert view.getSelected() == null : "setBom 后无选择";
        assert findAstEmpty(view) != null : "setBom 后无选择右侧应保持占位";

        // ---- ⑷ expandAll/collapseAll：模型展开集口径（view 行数 7 ↔ 1）+ DFS 先序 ----
        view.expandAll();
        assert m.viewRowCount() == 7 : "expandAll 后可见行数应为 7, got " + m.viewRowCount();
        String[] order = {"XF-300", "XF-300-A", "ZC-62", "MF-80", "XF-300-B", "FY-12", "CL-35"};
        for (int i = 0; i < order.length; i++) {
            assert order[i].equals(treeTable.getValueAt(i, 0))
                    : "expandAll 后 view 行 " + i + " 应为 " + order[i] + ", got " + treeTable.getValueAt(i, 0);
        }
        assert AstMessages.get("bom.type.semifinished").equals(treeTable.getValueAt(1, 4))
                : "中间层类型应为半成品, got " + treeTable.getValueAt(1, 4);
        assert AstMessages.get("bom.type.raw").equals(treeTable.getValueAt(2, 4))
                : "叶节点类型应为原料, got " + treeTable.getValueAt(2, 4);
        assert "2".equals(treeTable.getValueAt(2, 2)) : "子件用量列, got " + treeTable.getValueAt(2, 2);
        view.collapseAll();
        assert m.viewRowCount() == 1 : "collapseAll 后应折叠回仅根, got " + m.viewRowCount();
        view.expandAll();
        assert m.viewRowCount() == 7 : "再次 expandAll 应回到 7 行";

        // ---- ⑸ 选择联动（默认详情 Descriptions 值正确）：点击 view 行 1（XF-300-A，深度 1）----
        final AstBomExplorerView recView = new AstBomExplorerView() {
            @Override protected AstDescriptions createDefaultDetail() { return new RecordingDescriptions(2); }
        };
        recView.setBom(root);
        recView.expandAll();
        JTable inner = findInnerTable(recView);
        assert inner != null : "应能定位树表内层 JTable";
        assert inner.getSelectionModel().getSelectionMode()
                == javax.swing.ListSelectionModel.SINGLE_SELECTION : "树表应为单选模式";
        clickRow(inner, 1);
        assert recView.getSelected() == root.children().get(0)
                : "点击行 1 后 getSelected() 应为上壳体总成节点（身份同一）";
        RecordingDescriptions rec = findRecording(recView);
        assert rec != null : "默认详情应为（可录制的）AstDescriptions";
        assert rec.labels.size() == 6 : "默认详情应六项, got " + rec.labels.size();
        assert AstMessages.get("bom.detail.material").equals(rec.labels.get(0))
                && AstMessages.get("bom.detail.name").equals(rec.labels.get(1))
                && AstMessages.get("bom.detail.qty").equals(rec.labels.get(2))
                && AstMessages.get("bom.detail.unit").equals(rec.labels.get(3))
                && AstMessages.get("bom.detail.type").equals(rec.labels.get(4))
                && AstMessages.get("bom.detail.depth").equals(rec.labels.get(5))
                : "详情标签序 = 物料号/名称/用量/单位/类型/层级深度, got " + rec.labels;
        assert "XF-300-A".equals(rec.values.get(0)) && "上壳体总成".equals(rec.values.get(1))
                && "1".equals(rec.values.get(2)) && "件".equals(rec.values.get(3))
                && AstMessages.get("bom.type.semifinished").equals(rec.values.get(4)) && "1".equals(rec.values.get(5))
                : "详情值应取自选中节点, got " + rec.values;
        assert rec.getItemCount() == 6 : "Descriptions 条目数应为 6";
        assert findAstEmpty(recView) == null : "选中后右侧不应再显占位";

        // ---- ⑹ 自定义 renderer 收节点；配置即生效 ----
        final List<BomNode> got = new ArrayList<BomNode>();
        recView.setDetailRenderer(new Function<BomNode, JComponent>() {
            public JComponent apply(BomNode n) {
                got.add(n);
                return new JLabel("custom-" + n.getMaterial());
            }
        });
        assert got.size() == 1 && got.get(0) == root.children().get(0)
                : "配置即生效：renderer 应立即按当前选中（行 1）渲染";
        assert findLabelByText(recView, "custom-XF-300-A") != null : "自定义 renderer 组件应换装右侧";
        clickRow(inner, 2);       // ZC-62（叶，深度 2）
        assert recView.getSelected() == root.children().get(0).children().get(0)
                : "切行 2 后 getSelected() 应为轴承座节点";
        assert got.size() == 2 && got.get(1).getMaterial().equals("ZC-62")
                : "renderer 应收新节点 ZC-62, got " + got.get(1).getMaterial();
        assert findLabelByText(recView, "custom-ZC-62") != null : "行 2 详情应显示";
        assert findLabelByText(recView, "custom-XF-300-A") == null : "行 1 旧详情应移除";

        // ---- ⑺ 同值重选不重复渲染（短路）----
        final int[] calls = {got.size()};
        clickRow(inner, 2);       // 同行再点（选择未变化）
        assert got.size() == calls[0] : "同值重选不应重复渲染, got " + got.size() + " 次";

        // ---- ⑻ renderer 异常 / 返回 null：System.err + 保持旧详情不炸 ----
        recView.setDetailRenderer(new Function<BomNode, JComponent>() {
            public JComponent apply(BomNode n) { throw new RuntimeException("boom（BomExplorerView 自检异常路径）"); }
        });
        clickRow(inner, 3);       // MF-80
        assert recView.getSelected() != null && "MF-80".equals(recView.getSelected().getMaterial())
                : "renderer 抛异常不应吞选择联动";
        assert findLabelByText(recView, "custom-ZC-62") != null : "renderer 抛异常应保持旧详情";
        recView.setDetailRenderer(new Function<BomNode, JComponent>() {
            public JComponent apply(BomNode n) { return null; }
        });
        clickRow(inner, 4);       // XF-300-B
        assert findLabelByText(recView, "custom-ZC-62") != null : "renderer 返回 null 应保持旧详情";
        // 恢复正常 renderer：配置即按当前选中（行 4）立即渲染
        recView.setDetailRenderer(new Function<BomNode, JComponent>() {
            public JComponent apply(BomNode n) { return new JLabel("ok-" + n.getMaterial()); }
        });
        assert findLabelByText(recView, "ok-XF-300-B") != null : "恢复 renderer 后应按当前选中立即渲染";

        // ---- ⑼ collapseAll 清选（模型口径）→ getSelected null + 右侧回占位 ----
        view.setBom(root);
        view.expandAll();
        clickRow(findInnerTable(view), 5); // FY-12（深层叶）
        assert view.getSelected() != null && "FY-12".equals(view.getSelected().getMaterial())
                : "collapseAll 前置：深层叶已选中";
        assert findAstEmpty(view) == null : "选中期右侧应为详情";
        view.collapseAll();
        assert view.getSelected() == null : "collapseAll 清空选择后 getSelected 应为 null";
        assert findAstEmpty(view) != null : "collapseAll 清选后右侧应回占位";

        // ---- ⑩ 重灌清选择：setBom 换根 → 选择清、映射重建 ----
        BomNode root2 = new BomNode("GB-90", "减速机总成", 1, "台")
                .child(new BomNode("GB-90-A", "箱体", 1, "件"));
        view.setBom(root2);
        assert view.getSelected() == null : "重灌后选择应清空";
        assert treeTable.getModel().rawRowCount() == 2 : "重灌后登记行数应为 2";
        assert findAstEmpty(view) != null : "重灌后右侧应回占位";
        view.expandAll();
        clickRow(findInnerTable(view), 1);
        assert view.getSelected() == root2.children().get(0)
                : "重灌后映射应指向新树节点（箱体）";

        // ---- ⑪ setBom(null) 清空：0 行 + 空态 + 占位 ----
        view.setBom(null);
        assert treeTable.getModel().rawRowCount() == 0 && treeTable.getModel().viewRowCount() == 0
                : "setBom(null) 后应 0 行";
        assert view.getSelected() == null : "清空后无选择";
        assert findAstEmpty(view) != null : "清空后右侧应回占位";

        // ---- ⑪b W17-T6：setOnSelect/select/selectByMaterial——回调三路统一+收起态展开定位+未命中 no-op ----
        final List<BomNode> selEvents = new ArrayList<BomNode>();
        AstBomExplorerView t6v = new AstBomExplorerView();
        t6v.setBom(root);
        AstTable t6Tree = findAstTable(t6v);
        assert t6Tree != null : "应能定位 t6v 树表";
        assert t6Tree.getModel().viewRowCount() == 1 : "前置：t6v 收起态仅根可见";
        t6v.setOnSelect(new java.util.function.Consumer<BomNode>() {
            public void accept(BomNode n) { selEvents.add(n); }
        });
        BomNode fy12 = root.children().get(1).children().get(0);   // FY-12（深层叶）
        t6v.select(fy12);
        assert selEvents.size() == 1 && selEvents.get(0) == fy12
                : "select 命中应触发回调收深层叶节点, got " + selEvents.size();
        assert t6v.getSelected() == fy12 : "select 应选中目标节点";
        assert t6Tree.getModel().viewRowCount() == 5
                : "select 应展开祖先链（根+XF-300-B 展开：根/A/X-B/FY-12/CL-35 = 5 行）, got "
                  + t6Tree.getModel().viewRowCount();
        t6v.select(fy12);   // 同值重选
        assert selEvents.size() == 1 : "同值重选不应重发回调（水位去重）";
        BomNode mf80 = root.children().get(0).children().get(1);   // MF-80（另一深层叶）
        t6v.selectByMaterial("MF-80");
        assert selEvents.size() == 2 && selEvents.get(1) == mf80
                : "selectByMaterial 命中应回调（登记序首个命中）";
        assert t6v.getSelected() == mf80 : "selectByMaterial 应选中目标节点";
        assert t6Tree.getModel().viewRowCount() == 7
                : "selectByMaterial 应补展祖先链（MF-80 父 XF-300-A 展开 → 7 行全可见）, got "
                  + t6Tree.getModel().viewRowCount();
        t6v.selectByMaterial("NO-SUCH-MATERIAL");
        t6v.selectByMaterial(null);
        t6v.select(null);
        assert selEvents.size() == 2 && t6v.getSelected() == mf80
                : "未命中/null 应 no-op（回调不发/选中不变）";
        clickRow(findInnerTable(t6v), 0, 100);   // 用户点击路 → view 行 0 = XF-300（x=100 绕开树展开指示器命中区）
        assert selEvents.size() == 3 && selEvents.get(2) == root
                : "用户点击路应触发回调收 XF-300";
        t6v.collapseAll();   // 清选路
        assert selEvents.size() == 4 && selEvents.get(3) == null
                : "collapseAll 清选应回调收 null";
        t6v.setOnSelect(null);   // 清除回调
        clickRow(findInnerTable(t6v), 0);
        assert selEvents.size() == 4 : "清除后点击不应再通知";
        assert t6v.getSelected() == root : "回调清除不影响选择联动本体";
        // 回调异常留痕：RuntimeException 不外抛、选择与渲染联动不受扰
        t6v.setOnSelect(new java.util.function.Consumer<BomNode>() {
            public void accept(BomNode n) { throw new RuntimeException("boom（T6 回调异常留痕钉）"); }
        });
        t6v.expandAll();   // 展开清选 → 通知 null → 异常被留痕吞掉
        assert t6v.getSelected() == null && findAstEmpty(t6v) != null
                : "回调异常不应扰选择联动（清选后回占位）";
        clickRow(findInnerTable(t6v), 1);   // 再点击：异常同样留痕不外抛
        assert t6v.getSelected() == root.children().get(0)
                : "回调异常不应吞选择联动";
        // 重灌清选路通知
        final List<BomNode> reEvents = new ArrayList<BomNode>();
        t6v.setOnSelect(new java.util.function.Consumer<BomNode>() {
            public void accept(BomNode n) { reEvents.add(n); }
        });
        t6v.setBom(root2);
        assert reEvents.size() == 1 && reEvents.get(0) == null
                : "setBom 重灌清选应回调收 null";

        // ---- ⑫ 整页渲染烟雾：真实窗口 validate + 拖动重分栏不炸、两侧自适应 ----
        final AstBomExplorerView host = new AstBomExplorerView();
        host.setBom(root);
        host.expandAll();
        final Throwable[] err = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.JFrame f = new javax.swing.JFrame("BomExplorerView SC");
                    try {
                        f.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                        f.getContentPane().setLayout(new BorderLayout());
                        f.getContentPane().add(host, BorderLayout.CENTER);
                        f.setSize(860, 480);
                        f.setVisible(true);
                        f.validate();
                        JSplitPane sp = findSplitPane(host);
                        int before = sp.getDividerLocation();
                        sp.setDividerLocation(before + 160);   // 模拟用户拖动
                        f.validate();
                        assert sp.getLeftComponent().getWidth() > 0 && sp.getRightComponent().getWidth() > 0
                                : "拖动后两侧子组件应仍有非零尺寸";
                        assert Math.abs(sp.getDividerLocation() - (before + 160)) <= 2
                                : "拖动落位应生效, got " + sp.getDividerLocation();
                    } finally { f.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- ⑬ 对比度：占位描述 AstEmpty 同口径 token 对 AA 达标 ----
        assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                "AstBomExplorerView 占位描述 on fillBlank");

        // ---- ⑭ i18n：bom.* zh/en 锚点（三包齐落由 AstMessages BATCH16 断言）----
        assert "选择左侧 BOM 节点查看详情".equals(AstMessages.get("bom.placeholder"))
                : "zh bom.placeholder=" + AstMessages.get("bom.placeholder");
        assert "暂无 BOM 数据".equals(AstMessages.get("bom.empty"))
                : "zh bom.empty=" + AstMessages.get("bom.empty");
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "Select a BOM node to view details".equals(AstMessages.get("bom.placeholder"))
                    : "en bom.placeholder=" + AstMessages.get("bom.placeholder");
            assert "No BOM data".equals(AstMessages.get("bom.empty"))
                    : "en bom.empty=" + AstMessages.get("bom.empty");
        } finally {
            AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        }

        System.out.println("AstBomExplorerView self-check OK");
    }

    /** 自检录制：AstDescriptions addItem 对位记录（AstDescriptions 无单项读取 API）。 */
    static final class RecordingDescriptions extends AstDescriptions {
        final List<String> labels = new ArrayList<String>();
        final List<String> values = new ArrayList<String>();
        RecordingDescriptions(int columns) { super(columns); }
        /**
         * 录制重写：在 super.addItem 之外把 label/value 对位记录（AstDescriptions 无单项
         * 读取 API，自检借此断言装配内容）。
         *
         * @param label 记录并转发的描述标签
         * @param value 记录并转发的描述值
         */
        @Override public void addItem(String label, String value) {
            labels.add(label); values.add(value);
            super.addItem(label, value);
        }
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

    /** BFS 子树内定位 AstTable（树表）。 */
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

    /** BFS 子树内定位首个 RecordingDescriptions（默认详情对位读取）。 */
    private static RecordingDescriptions findRecording(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof RecordingDescriptions) return (RecordingDescriptions) c;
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
     *  modifier 须带 BUTTON1 位——0 位派发会被 UI 的左键守卫忽略，非真实左键）。
     *  默认 {@code xOffset=2}：行首带树展开指示器的行会命中指示器区=收展切换而非纯选行
     *  （见三参重载注）——选行落点请用三参重载调大 {@code xOffset} 规避
     *  （W17-T6 用户点击钉 {@code x=100} 先例）。 */
    private static void clickRow(JTable inner, int row) {
        clickRow(inner, row, 2);
    }

    /** 同上（x 偏移可调）：W17-T6 用户点击钉绕开行首树展开指示器命中区（AstTableCore
     *  processMouseEvent 指示器命中即 toggle+return——x=2 会收展切换而非纯选行）。 */
    private static void clickRow(JTable inner, int row, int xOffset) {
        Rectangle r = inner.getCellRect(row, 0, true);
        long t = System.currentTimeMillis();
        int x = r.x + xOffset, y = r.y + r.height / 2;
        int mods = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_PRESSED, t, mods, x, y, 1, false));
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_RELEASED, t + 8, mods, x, y, 1, false));
        inner.dispatchEvent(new MouseEvent(inner, MouseEvent.MOUSE_CLICKED, t + 8, mods, x, y, 1, false));
    }
}
