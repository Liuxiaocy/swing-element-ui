package org.swelement.composite;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstTimeline;
import org.swelement.ui.AstTree;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JSplitPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 批次追溯（组合层，场景后缀 <b>View</b>，spec 批四追加节）：上溯谱系树 + 底部工序
 * 时间线两区视图——MES「以批次为轴，向上看这批货由哪些来料/上工序层层构成」场景。
 *
 * <p><b>用法</b>：
 * <pre>
 *   TraceNode root = new TraceNode("FG-2609-118", "V6 缸体", "OP50 终检", "2026-09-10", Kind.PRODUCT)
 *           .upstream(new TraceNode("SF-2609-011", "缸体毛坯", "OP20 铣削", "2026-09-05", Kind.PROCESS)
 *                   .upstream(new TraceNode("RM-2609-001", "铝合金锭 A356", null, "2026-09-01", Kind.INCOMING)))
 *           .upstream(new TraceNode("RM-2609-002", "主轴钢", null, "2026-09-02", Kind.INCOMING));
 *   AstTraceabilityView view = new AstTraceabilityView();
 *   view.setTrace(root);                                    // 上区：谱系树（根=中枢批次，递归上溯）
 *   view.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削", "OP50 终检"));  // 下区：工序时间线
 *   TraceNode sel = view.getSelected();                     // 树内选中节点 → 域对象（null=未选）
 * </pre></p>
 *
 * <p><b>读源裁定</b>：</p>
 * <ul>
 *   <li><b>Kind 区分 = 真彩类型点（批六 B1 {@code setNodeStyler} 通道消费方）</b>：
 *       构造时经 {@link AstTree#setNodeStyler} 装配 {@code userObject → NodeKind} 映射——
 *       来料 incoming→INFO / 工序 process→PRIMARY / 成品 product→SUCCESS / 出货
 *       shipment→WARNING（spec 注记色向逐值落笔），谱系树节点绘制为「类型点（标签前缀位
 *       小圆点）+ 类型语义深墨文字」（对比度对实际行底派生 ≥4.5:1，AstTree B1 契约）；
 *       节点文案 =「批号 · 物料 · 工序」<b>不再拼 [类型名] 后缀</b>（V1 的
 *       {@code trace.kind.suffix} 后缀通道由本批升级废止——键保留供外部复用，见
 *       {@link #kindName}）；树节点→域对象映射走 {@code TreeNode.userObject} 携带
 *       {@link TraceNode}（styler 即经该 userObject 查询类型）。</li>
 *   <li><b>时间线复用换装（批六 B3 setItems 通道）</b>：读源 {@link AstTimeline}——批六后
 *       items 可变（{@code setItems(List<Item>)} 整组替换 + {@code addItem} 尾部追加，守卫同
 *       构造），{@link #setTimeline} 首次（或空占位后重新）非空调用构建 AstTimeline 装入下区
 *       宿主，此后连续非空调用<b>复用同一组件实例</b>经 setItems 换内容（批六前 items 构造后
 *       不可变、每次整体重建——本组合件是该绕行根因的申报方之一）；步骤文案 →
 *       {@link AstTimeline.Item} 标题、序号槽（{@code trace.step.unit}「步骤 01」式，两位数字串
 *       避免 MessageFormat 千位分组）→ 时间戳，类型统一 PRIMARY（步骤间无语义级差，不虚构
 *       SUCCESS/WARNING 级差）。本用法不带描述（description=null），不触发 AstTimeline
 *       长描述气泡通道。</li>
 *   <li><b>纵向分栏直用 {@link AstSplit}</b>：构造为水平，但
 *       {@code setOrientation(VERTICAL_SPLIT)} 一 call 即得上下分栏（其自检明言「垂直方向可用：
 *       first 在上、分隔线仍 1px」）——上 60% 谱系树 / 下 40% 时间线经
 *       {@code setResizeWeight(0.6)} 落位（AstSplit 首次获得真实尺寸时按权重应用一次，
 *       之后交还用户拖动）。</li>
 *   <li><b>不裹 JScrollPane</b>：AstTree 内部可见行上限 12 行（首选高自限）、AstTimeline
 *       按内容派生首选高，库内两者均裸用无滚动包裹先例（ComponentShowcase/AstSplit 自检同）；
 *       谱系上溯链通常浅（2-4 层），V1 不引入滚动包裹。</li>
 *   <li><b>空态占位（最小高，非 0 高）</b>：未设谱系（初态）/空步骤列表时以
 *       {@link AstEmpty} 占位（{@code trace.placeholder}/{@code trace.timeline.empty}），
 *       保有分栏两区结构可读性；0 高会使下区塌缩、分隔线贴底。</li>
 * </ul>
 *
 * <p><b>V1 边界（留档）</b>：上溯单向（正向追溯 = 反转谱系树由业务构造，spec 明示）；
 * 不做图数据库查询；{@code setTrace(null)}/{@code setTimeline(null)} 抛 IAE（库内域对象
 * setter 口径），空步骤列表 = 回占位（非 IAE）；节点选中联动详情由外部经 {@link #getSelected}
 * 拉取（spec「可选不做」内置详情面板）；大批量装配入口（setTrace/setTimeline）按库内惯例
 * 由调用方负责 EDT 线程（无点更新通道，与 AstDeviceMonitorView updateMetric 的 marshal
 * 语义不同类）；i18n V1 语义——setLocale 后新取值生效，已渲染节点文案不自动刷新。</p>
 *
 * <p><b>W17-T5 增补</b>：按批号选中 {@link #setSelected}/{@link #selectLot}（后者定位
 * +滚动——AstTree scrollToNode 通道：祖先链展开+行可见）；谱系空态新开通道
 * {@link #clearTrace}（树卸载回占位——不走 setTrace(null) IAE，只清谱系、时间线不动）；
 * 富 Item 时间线重载 {@link #setTimelineItems}（类型/时间戳原样装载，与
 * {@link #setTimeline(List)} 文案映射通道并存互认——复用同一 AstTimeline 实例）；
 * 加载态 {@link #setLoading}（统一模式：主区切 {@link AstSkeleton} 骨架卡）。</p>
 */
public class AstTraceabilityView extends AstContainerComponent {

    /** 上区占比（谱系树）：AstSplit 纵向 resizeWeight，下区占其余 40%。 */
    public static final double TREE_WEIGHT = 0.6;

    /** 谱系环节类型（spec：来料/工序/成品/出货四类；树上经 setNodeStyler 类型点/类型墨区分，
     *  映射见 {@link #kindToNodeKind}）。 */
    public enum Kind {
        /** 来料（外购/原材料入厂环节）。 */
        INCOMING,
        /** 工序（厂内加工环节）。 */
        PROCESS,
        /** 成品（完工入库环节）。 */
        PRODUCT,
        /** 出货（发运环节）。 */
        SHIPMENT
    }

    /**
     * 谱系节点（链式纯数据类，spec 契约）：批号/物料/工序/时间/类型 + 上溯子节点。
     * <p>构造后仍可经 {@link #upstream} 追加上溯（builder 语义）；{@link #upstreams()}
     * 返回内部列表的只读<b>活视图</b>（后续 upstream 追加对其可见，防调用方误持快照）。
     * material/process/time 允许 null（来料节点常无工序），节点文案自动省略空段。</p>
     */
    public static final class TraceNode {
        private final String lot;
        private final String material;
        private final String process;
        private final String time;
        private final Kind kind;
        private final List<TraceNode> upstreams = new ArrayList<TraceNode>();

        /**
         * 创建谱系节点。
         *
         * @param lot      批次号（谱系主键，非 null 且非空）
         * @param material 物料名（可 null，文案省略该段）
         * @param process  工序名（可 null，文案省略该段）
         * @param time     时间（可 null，V1 不入节点文案，供业务经 getSelected 拉取）
         * @param kind     环节类型（非 null）
         * @throws IllegalArgumentException lot 为 null/空串或 kind 为 null
         */
        public TraceNode(String lot, String material, String process, String time, Kind kind) {
            if (lot == null || lot.isEmpty()) {
                throw new IllegalArgumentException("lot must not be null or empty: " + lot);
            }
            if (kind == null) throw new IllegalArgumentException("kind must not be null");
            this.lot = lot;
            this.material = material;
            this.process = process;
            this.time = time;
            this.kind = kind;
        }

        /**
         * 追加一个上溯节点（来料/上工序），链式。
         *
         * @param n 上溯节点，非 null
         * @return this（链式）
         * @throws IllegalArgumentException n 为 null
         */
        public TraceNode upstream(TraceNode n) {
            if (n == null) throw new IllegalArgumentException("upstream must not be null");
            upstreams.add(n);
            return this;
        }

        /** 上溯节点列表（只读活视图；构造后 upstream 追加对其可见）。 */
        public List<TraceNode> upstreams() { return Collections.unmodifiableList(upstreams); }

        /** 批次号。 */
        public String getLot() { return lot; }

        /** 物料名（可 null）。 */
        public String getMaterial() { return material; }

        /** 工序名（可 null）。 */
        public String getProcess() { return process; }

        /** 时间（可 null）。 */
        public String getTime() { return time; }

        /** 环节类型。 */
        public Kind getKind() { return kind; }
    }

    // ==================== 结构（构造期固定，内容换装） ====================

    /** 主区二态卡名：内容（split 分栏）。 */
    private static final String BODY_CONTENT = "content";
    /** 主区二态卡名：加载骨架。 */
    private static final String BODY_LOADING = "loading";

    /** 上谱系树（dummy 根占位起步，setTrace 换根；未设谱系期间不挂树）。 */
    private final AstTree tree;
    /** 上区宿主：谱系树 / 未设占位二选一装填（BorderLayout CENTER 整体替换）。 */
    private final JPanel treePane = new JPanel(new BorderLayout());
    /** 下区宿主：时间线 / 空占位二选一装填（BorderLayout CENTER 整体替换）。 */
    private final JPanel timelinePane = new JPanel(new BorderLayout());
    /** 未设谱系占位（trace.placeholder）。 */
    private final AstEmpty treeEmpty;
    /** 空时间线占位（trace.timeline.empty）。 */
    private final AstEmpty timelineEmpty;
    /** 当前时间线（null = 未设/空，占位可见）。 */
    private AstTimeline timeline;
    /** 主区内容卡（分栏本体；loading 互斥卡，自检可见性探针）。 */
    private final AstSplit split;
    /** 主区二态卡：content(split 分栏) / loading(骨架)（W17-T5 统一加载态）。 */
    private final JPanel bodyCards = new JPanel(new CardLayout());
    /** 加载骨架（TABLE 型六行；动画仅加载期间运行——零空闲时钟）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.TABLE, 6);
    /** 加载骨架卡（bodyCards 二态之一；自检可见性探针）。 */
    private final JPanel loadingCard;
    /** 加载态（W17-T5 统一模式；纯手动开关）。 */
    private boolean loading;

    /**
     * 创建批次追溯视图：AstSplit 纵向分栏（上 60% 谱系树 / 下 40% 时间线），
     * 两区初态均为空态占位。
     */
    public AstTraceabilityView() {
        setLayout(new BorderLayout());
        this.tree = new AstTree(new AstTree.TreeNode(AstMessages.get("trace.placeholder")));
        // 批六 B1 消费方：Kind 四值 → NodeKind 类型色映射（真彩类型点 + 类型语义深墨，AstTree B1 契约）；
        // 占位 dummy 根 userObject=null → styler 返回 null → 默认墨色（构造期装一次，setRoot 不清 styler）
        this.tree.setNodeStyler(new java.util.function.Function<Object, AstTree.NodeKind>() {
            public AstTree.NodeKind apply(Object u) {
                return u instanceof TraceNode ? kindToNodeKind(((TraceNode) u).getKind()) : null;
            }
        });
        this.treeEmpty = new AstEmpty(AstMessages.get("trace.placeholder"));
        this.timelineEmpty = new AstEmpty(AstMessages.get("trace.timeline.empty"));
        treePane.add(treeEmpty, BorderLayout.CENTER);
        timelinePane.add(timelineEmpty, BorderLayout.CENTER);
        AstSplit split = new AstSplit(treePane, timelinePane);
        split.setOrientation(JSplitPane.VERTICAL_SPLIT);
        split.setResizeWeight(TREE_WEIGHT);
        this.split = split;
        // W17-T5 加载态：主区二态卡（setLoading 切换；AstRecordList/SectionCard 三态卡先例形态）
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        JPanel lc = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 24));
        lc.setOpaque(false);
        lc.add(loadingSkeleton);
        this.loadingCard = lc;
        bodyCards.add(split, BODY_CONTENT);
        bodyCards.add(lc, BODY_LOADING);
        add(bodyCards, BorderLayout.CENTER);
    }

    // ==================== 公开 API（spec 批四契约） ====================

    /**
     * 设置中枢批次：上区按 <b>根=中枢批次、children=upstreams 递归</b>构建谱系树
     * （来料/上工序层层上溯），构建后全展（深层上溯直接可见）；换 trace 整体重建、
     * 旧选择清空。节点文案 =「批号 · 物料 · 工序」（空段省略），节点经 userObject 携带
     * {@link TraceNode}（{@link #getSelected} 映射域对象；构造期装配的 styler 据此
     * 派生类型点/类型墨——来料 INFO / 工序 PRIMARY / 成品 SUCCESS / 出货 WARNING）。
     *
     * @param currentLot 中枢批次节点，非 null
     * @throws IllegalArgumentException currentLot 为 null
     */
    public void setTrace(TraceNode currentLot) {
        if (currentLot == null) throw new IllegalArgumentException("currentLot must not be null");
        tree.setRoot(buildTreeNode(currentLot));   // 新根 = 全新 TreeNode 集 → 旧选择随旧节点一并清空
        tree.expandAll();                          // 深层上溯直接可见
        treePane.removeAll();
        treePane.add(tree, BorderLayout.CENTER);   // 树换装（占位卸载）
        revalidate();
        repaint();
    }

    /**
     * 设置底部工序时间线（工序顺序）：步骤文案逐条映射 {@link AstTimeline.Item}
     * （标题=步骤文案、时间戳=序号槽「步骤 01」式、类型 PRIMARY）；空列表回空态占位
     * （{@code trace.timeline.empty}，时间线卸载置空——下次非空调用重新构建）。换装通道
     * （批六 B3 接入）：连续非空调用<b>复用同一 AstTimeline 组件实例</b>经
     * {@link AstTimeline#setItems} 整组替换（替代批六前的每次整体重建——items 不可变
     * 的绕行根因已补齐）；空列表 → 非空边界重建新实例。W17-T5 起与富 Item 重载
     * {@link #setTimelineItems} 并存互认（共用换装通道）。
     *
     * @param steps 步骤文案列表（非 null、不含 null 元素；空列表 = 占位）
     * @throws IllegalArgumentException steps 为 null 或含 null 元素
     */
    public void setTimeline(List<String> steps) {
        if (steps == null) throw new IllegalArgumentException("steps must not be null");
        for (String s : steps) {
            if (s == null) throw new IllegalArgumentException("steps 含 null 元素");
        }
        List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>(steps.size());
        for (int i = 0; i < steps.size(); i++) {
            items.add(new AstTimeline.Item(
                    AstMessages.getFmt("trace.step.unit", String.format("%02d", i + 1)),
                    steps.get(i), AstTimeline.Type.PRIMARY));
        }
        applyTimelineItems(items);
    }

    /**
     * 富 Item 时间线重载（W17-T5，{@link #setTimeline(List)} 文案映射通道既有保留）：
     * {@link AstTimeline.Item} 原样装载——<b>类型/时间戳由调用方携带，本件不虚构</b>
     * （工序级差/时刻语义归业务）；元素校验与空列表边界与 {@link #setTimeline(List)}
     * 同口径（null/含 null 元素 IAE；空列表回占位）；连续非空调用<b>复用同一
     * AstTimeline 组件实例</b>经 {@link AstTimeline#setItems} 整组替换（批六 B3 通道，
     * 空 → 非空边界重建新实例）；两通道混用互认（共用同一实例换装，后调者生效）。
     *
     * @param items 时间线条目（非 null、不含 null 元素；空列表 = 占位）
     * @throws IllegalArgumentException items 为 null 或含 null 元素
     */
    public void setTimelineItems(List<AstTimeline.Item> items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        for (AstTimeline.Item it : items) {
            if (it == null) throw new IllegalArgumentException("items 含 null 元素");
        }
        applyTimelineItems(items);
    }

    /** 时间线换装共用通道（setTimeline/setTimelineItems 共用；非空复用 B3、空回占位）。 */
    private void applyTimelineItems(List<AstTimeline.Item> items) {
        if (items.isEmpty()) {
            // 空列表回最小高占位（非 0 高）；既有时间线卸载并置空（复用通道以本边界为界）
            timeline = null;
            timelinePane.removeAll();
            timelinePane.add(timelineEmpty, BorderLayout.CENTER);
        } else if (timeline == null) {
            // 首次构建（或空占位后重建）：新 AstTimeline 装入下区宿主（占位卸载）
            timelinePane.removeAll();
            timeline = new AstTimeline(items);
            timelinePane.add(timeline, BorderLayout.CENTER);
        } else {
            // 批六 B3：连续非空调用复用既有组件——setItems 整组替换（自带失效/revalidate/repaint）
            timeline.setItems(items);
        }
        revalidate();
        repaint();
    }

    /**
     * 按批号选中树内节点（W17-T5）：谱系树深度递归定位首个批号命中的节点并选中
     * （不滚动——定位滚动走 {@link #selectLot}）；未命中<b>静默 no-op</b>（选中不变，
     * composite 增量口惯例）。跨视图共享 {@link TraceNode} 数据时各视图树独立定位。
     *
     * @param lot 批次号，null/空串抛 IllegalArgumentException
     * @throws IllegalArgumentException lot 为 null 或空串
     */
    public void setSelected(String lot) {
        selectByLot(lot, false);
    }

    /**
     * 按批号定位并滚动到可见（W17-T5，{@link #setSelected} 的定位+滚动形态）：命中节点
     * 经 {@link AstTree#scrollToNode} 展开<b>祖先链</b>并滚动行可见（无滚动容器时滚动为
     * no-op、展开仍生效——AstTree 自检同口径）；未命中<b>静默 no-op</b>（选中与展开不变）。
     *
     * @param lot 批次号，null/空串抛 IllegalArgumentException
     * @throws IllegalArgumentException lot 为 null 或空串
     */
    public void selectLot(String lot) {
        selectByLot(lot, true);
    }

    /** 批号选中共用通道（setSelected 不滚动 / selectLot 定位+滚动）。 */
    private void selectByLot(String lot, boolean scroll) {
        if (lot == null || lot.isEmpty()) {
            throw new IllegalArgumentException("lot must not be null or empty: " + lot);
        }
        AstTree.TreeNode hit = findNodeByLot(tree.getRoot(), lot);
        if (hit == null) return;              // 未命中静默 no-op（composite 增量口惯例）
        if (scroll) tree.scrollToNode(hit);   // 定位+滚动（展开祖先链 + 行可见）
        tree.selectNode(hit);
    }

    /** 谱系树深度递归按批号定位节点（userObject 携带的 TraceNode 批号匹配；未命中 null）。 */
    private static AstTree.TreeNode findNodeByLot(AstTree.TreeNode n, String lot) {
        if (n == null) return null;
        if (n.userObject instanceof TraceNode && lot.equals(((TraceNode) n.userObject).getLot())) {
            return n;
        }
        for (AstTree.TreeNode c : n.getChildren()) {
            AstTree.TreeNode hit = findNodeByLot(c, lot);
            if (hit != null) return hit;
        }
        return null;
    }

    /**
     * 清空谱系回空态（W17-T5，<b>新开通道——不走 {@code setTrace(null)} IAE</b>）：
     * 树卸载回 {@code trace.placeholder} 占位（模型重置回占位 dummy 根——选择随根一并
     * 清空）、{@link #getSelected} 回 null；<b>只清谱系——时间线不受影响</b>（javadoc
     * 写死）；未设谱系（初态）调用幂等不炸。清空后 {@link #setTrace} 照常重建。
     */
    public void clearTrace() {
        tree.setRoot(new AstTree.TreeNode(AstMessages.get("trace.placeholder")));   // 模型复位 + 选择随根清空
        treePane.removeAll();
        treePane.add(treeEmpty, BorderLayout.CENTER);   // 树卸载、占位回装
        revalidate();
        repaint();
    }

    // ==================== 加载态（W17-T5 统一模式） ====================

    /**
     * 加载态开关（统一模式，AstRecordList :546/AstSectionCard :400 先例形态）：true 主区
     * （谱系树+时间线分栏整体）切 TABLE 型 {@link AstSkeleton} 骨架卡——骨架动画仅加载
     * 期间运行（零空闲时钟）；幂等（同态重复设置不动作）。<b>本件无 loader 通道</b>——
     * 加载态为纯手动开关：即设即生效、需显式 {@code setLoading(false)} 退出。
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

    /** @return 当前是否处于加载态 */
    public boolean isLoading() { return loading; }

    /**
     * 当前树内选中节点对应的域对象。
     *
     * @return 选中的 {@link TraceNode}；未选/未设谱系时 null
     */
    public TraceNode getSelected() {
        AstTree.TreeNode sel = tree.getSelectedNode();
        return sel != null && sel.userObject instanceof TraceNode
                ? (TraceNode) sel.userObject : null;
    }

    // ==================== 内部 ====================

    /** TraceNode → AstTree.TreeNode 递归构建（userObject 携带域对象，映射锚点）。 */
    private static AstTree.TreeNode buildTreeNode(TraceNode n) {
        AstTree.TreeNode tn = new AstTree.TreeNode(nodeLabel(n));
        tn.userObject = n;
        for (TraceNode u : n.upstreams()) tn.addChild(buildTreeNode(u));
        return tn;
    }

    /**
     * 节点文案：「批号 · 物料 · 工序」——空段（null/空串）省略；分隔符「·」为 locale
     * 中性排版符号（不入包，同批号/工序为业务数据不翻译）。Kind 类型经 B1 类型点区分，
     * 文案<b>不拼后缀</b>（V1 的 {@code trace.kind.suffix} 后缀已废止，键保留供外部复用）。
     */
    static String nodeLabel(TraceNode n) {
        StringBuilder sb = new StringBuilder(n.getLot());
        if (notBlank(n.getMaterial())) sb.append(" · ").append(n.getMaterial());
        if (notBlank(n.getProcess())) sb.append(" · ").append(n.getProcess());
        return sb.toString();
    }

    /** Kind 四值 → NodeKind 类型色映射（B1 消费方核心）：来料 INFO / 工序 PRIMARY /
     *  成品 SUCCESS / 出货 WARNING（spec 色向逐值落笔；永不出 null——Kind 无第五值）。 */
    static AstTree.NodeKind kindToNodeKind(Kind k) {
        switch (k) {
            case INCOMING: return AstTree.NodeKind.INFO;
            case PROCESS:  return AstTree.NodeKind.PRIMARY;
            case PRODUCT:  return AstTree.NodeKind.SUCCESS;
            case SHIPMENT: return AstTree.NodeKind.WARNING;
            default:       return null;
        }
    }

    /** Kind → i18n 四名（trace.kind.*；随 Locale 取值）。<b>可选外部复用件</b>：树节点
     *  文案自批六升级起不再拼类型后缀（类型点区分），本方法与 {@code trace.kind.suffix}
     *  格式键保留供调用方自组后缀/tooltip（如 {@code getFmt("trace.kind.suffix", kindName(k))}）。
     */
    static String kindName(Kind k) {
        switch (k) {
            case INCOMING: return AstMessages.get("trace.kind.incoming");
            case PROCESS: return AstMessages.get("trace.kind.process");
            case PRODUCT: return AstMessages.get("trace.kind.product");
            case SHIPMENT: return AstMessages.get("trace.kind.shipment");
            default: return k.name();
        }
    }

    /** 空段判定（null / 空串 / 全空白）。 */
    private static boolean notBlank(String s) { return s != null && !s.trim().isEmpty(); }

    // ==================== 自检（java -ea）====================

    /** 自检入口：覆盖 TraceNode 契约、初态占位、谱系树构建（多层递归 + Kind 类型点/类型墨
     *  像素——B1 消费方）、选择联动、换 trace 重建清选择、时间线渲染（AstTimeline 口径 +
     *  离屏烟雾）、空占位、null 守卫、i18n（zh 锚点 + en 新构造 + 后缀格式键保留可用性）、
     *  60/40 分栏几何、对比度矩阵、整页烟雾。W17-T5：setSelected/selectLot 批号定位、
     *  clearTrace 空态通道、setTimelineItems 富 Item 双通道互认、setLoading 统一模式、
     *  禁用文字组合 AA（textDisabled 对页面底双主题）。 */
    public static void main(String[] args) {
        new AstTraceabilityView().selfCheck();
    }

    /**
     * 自检：EDT 上跑 {@code runSelfCheck}（追溯链装配/空占位/null 守卫/i18n/60/40 分栏
     * 几何/对比度矩阵/整页离屏烟雾），异常聚拢为 RuntimeException 抛出。
     */
    @Override
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstTraceabilityView self-check OK");
    }

    private void runSelfCheck() {
        boolean threw = false;

        // ---- ⑴ TraceNode 契约：null/空守卫 + 链式 + 活视图 + getters ----
        try { new TraceNode(null, "m", "p", "t", Kind.PROCESS); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TraceNode(null lot) 应 IAE"; threw = false;
        try { new TraceNode("", "m", "p", "t", Kind.PROCESS); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TraceNode(空 lot) 应 IAE"; threw = false;
        try { new TraceNode("L", "m", "p", "t", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TraceNode(null kind) 应 IAE"; threw = false;
        try { new TraceNode("L", "m", "p", "t", Kind.PROCESS).upstream(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "upstream(null) 应 IAE"; threw = false;
        // 链式三层：FG-99(成品) ← SF-11(工序，再上溯 RM-01 来料) + RM-02(来料)
        final TraceNode leaf1 = new TraceNode("RM-01", "铝合金锭", null, "2026-09-01", Kind.INCOMING);
        final TraceNode mid1 = new TraceNode("SF-11", "缸体毛坯", "OP20 铣削", "2026-09-05", Kind.PROCESS);
        final TraceNode leaf2 = new TraceNode("RM-02", "主轴钢", null, "2026-09-02", Kind.INCOMING);
        final TraceNode root = new TraceNode("FG-99", "V6 缸体", "OP50 终检", "2026-09-10", Kind.PRODUCT)
                .upstream(mid1.upstream(leaf1))
                .upstream(leaf2);
        assert root.upstreams().size() == 2 : "根应 2 个上溯, got " + root.upstreams().size();
        assert root.upstreams().get(0) == mid1 && root.upstreams().get(1) == leaf2 : "上溯序=装配序";
        assert mid1.upstreams().get(0) == leaf1 : "二层上溯应挂 mid1 下";
        assert root.getLot().equals("FG-99") && root.getKind() == Kind.PRODUCT
                && "V6 缸体".equals(root.getMaterial()) && "OP50 终检".equals(root.getProcess())
                && "2026-09-10".equals(root.getTime()) : "getters 应取构造值";
        // 活视图：构造后追加仍可见
        TraceNode live = new TraceNode("LV", "m", null, null, Kind.PROCESS);
        List<TraceNode> liveView = live.upstreams();
        live.upstream(new TraceNode("LV-2", "m2", null, null, Kind.INCOMING));
        assert liveView.size() == 1 : "upstreams() 应为活视图（追加可见）";
        try { root.upstreams().add(leaf1); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "upstreams() 只读视图 add 应 UOE"; threw = false;

        // ---- ⑵ 初态：两区占位、无选择、无时间线、分栏纵向 0.6 ----
        final AstTraceabilityView v0 = new AstTraceabilityView();
        assert v0.tree.getParent() == null : "初态谱系树不应挂载";
        assert v0.treeEmpty.getParent() != null : "初态应挂谱系占位";
        assert v0.timeline == null && v0.timelineEmpty.getParent() != null : "初态应挂时间线占位";
        assert countInstances(v0, AstTimeline.class) == 0 : "初态无 AstTimeline";
        assert countInstances(v0, AstEmpty.class) == 2 : "两占位常驻组件树";
        assert v0.getSelected() == null : "初态无选择";
        assert "输入批次号查看谱系".equals(v0.treeEmpty.getDescription())
                : "谱系占位文案应走 trace.placeholder, got " + v0.treeEmpty.getDescription();
        assert "暂无工序时间线".equals(v0.timelineEmpty.getDescription())
                : "时间线占位文案应走 trace.timeline.empty, got " + v0.timelineEmpty.getDescription();
        JSplitPane sp0 = findSplit(v0);
        assert sp0 != null : "构造后应内含 JSplitPane（AstSplit）";
        assert sp0.getOrientation() == JSplitPane.VERTICAL_SPLIT : "分栏应为纵向";
        assert Math.abs(sp0.getResizeWeight() - TREE_WEIGHT) < 1e-9
                : "resizeWeight 应为 " + TREE_WEIGHT + ", got " + sp0.getResizeWeight();

        // ---- ⑶ setTrace 树构建（多层 upstream 递归 + 节点文案） ----
        final AstTraceabilityView v = new AstTraceabilityView();
        v.setTrace(root);
        assert v.tree.getParent() == v.treePane && v.treeEmpty.getParent() == null
                : "setTrace 后树挂载、占位卸载";
        assert countTreeNodes(v.tree.getRoot()) == 4
                : "谱系树应 4 节点（根+2 上溯+1 再上溯）, got " + countTreeNodes(v.tree.getRoot());
        assert v.tree.getRoot().userObject == root : "根节点应映射域对象 root";
        assert v.tree.getRoot().isExpanded()
                && v.tree.getRoot().getChildren().get(0).isExpanded()
                : "setTrace 后应全展（深层上溯可见）";
        // 文案：批号 · 物料 · 工序（空段省略；批六升级后不拼 [类型名] 后缀——Kind 走类型点）
        assert "FG-99 · V6 缸体 · OP50 终检".equals(v.tree.getRoot().label)
                : "根文案=批号·物料·工序, got " + v.tree.getRoot().label;
        AstTree.TreeNode midNode = v.tree.getRoot().getChildren().get(0);
        assert "SF-11 · 缸体毛坯 · OP20 铣削".equals(midNode.label)
                : "上工序文案应含批号+工序, got " + midNode.label;
        AstTree.TreeNode leaf1Node = midNode.getChildren().get(0);
        assert "RM-01 · 铝合金锭".equals(leaf1Node.label)
                : "无工序来料文案应省略空段, got " + leaf1Node.label;
        assert "RM-02 · 主轴钢".equals(v.tree.getRoot().getChildren().get(1).label)
                : "第二上溯文案（无工序来料）, got " + v.tree.getRoot().getChildren().get(1).label;
        // 逐层域对象映射
        assert midNode.userObject == mid1 && leaf1Node.userObject == leaf1
                && v.tree.getRoot().getChildren().get(1).userObject == leaf2
                : "各树节点应经 userObject 携带对应 TraceNode";

        // ---- ⑶b Kind 真彩类型点（批六 B1 消费方）----
        // 四值映射：来料 INFO / 工序 PRIMARY / 成品 SUCCESS / 出货 WARNING
        assert kindToNodeKind(Kind.INCOMING) == AstTree.NodeKind.INFO
                && kindToNodeKind(Kind.PROCESS) == AstTree.NodeKind.PRIMARY
                && kindToNodeKind(Kind.PRODUCT) == AstTree.NodeKind.SUCCESS
                && kindToNodeKind(Kind.SHIPMENT) == AstTree.NodeKind.WARNING
                : "Kind 四值应映射 NodeKind 四色";
        // 节点文案不再含后缀方括号
        assert !v.tree.getRoot().label.contains("[") && !midNode.label.contains("[")
                : "升级后节点文案不应含 [ 类型后缀";
        // 类型点像素（AstTree 默认档 rowH=26、行顶 y=2+行号*26；dotX=4+depth*20+16+4+3）：
        // 期望色与 AstTree.kindDotInk 同式派生（kindColor(token) 对 fillBlank ensureContrastMemo 3.0f）
        v.tree.setSize(360, 4 * 26 + 4);
        BufferedImage treeImg = renderComponent(v.tree);
        assert nearColor(new Color(treeImg.getRGB(31, 2 + 13)), dotColor(AstTree.NodeKind.SUCCESS))
                : "根行（成品）应出现 SUCCESS 类型点, px=" + new Color(treeImg.getRGB(31, 15))
                  + " expected=" + dotColor(AstTree.NodeKind.SUCCESS);
        assert nearColor(new Color(treeImg.getRGB(51, 2 + 26 + 13)), dotColor(AstTree.NodeKind.PRIMARY))
                : "上工序行应出现 PRIMARY 类型点";   // dotX +4：caret→文字 gap 8 同步
        assert nearColor(new Color(treeImg.getRGB(71, 2 + 2 * 26 + 13)), dotColor(AstTree.NodeKind.INFO))
                : "二层来料行应出现 INFO 类型点";
        assert nearColor(new Color(treeImg.getRGB(51, 2 + 3 * 26 + 13)), dotColor(AstTree.NodeKind.INFO))
                : "第二来料行应出现 INFO 类型点";
        // 类型墨：行带内出现类型语义深墨像素（同式派生 4.5f——根行 SUCCESS 墨）
        Color rootInk = org.swelement.core.ElementTheme.ensureContrastMemo(
                ThemeManager.getCurrent().getSuccess(), ThemeManager.getCurrent().getFillBlank(), 4.5f);
        assert countNear(treeImg.getSubimage(0, 2, 360, 26), rootInk) > 0
                : "根行文字应为 SUCCESS 派生墨";

        // ---- ⑷ 选择联动 getSelected（树节点 → 域对象） ----
        v.tree.selectNode(midNode);
        assert v.getSelected() == mid1 : "选中应映射回域对象 mid1, got " + v.getSelected();
        v.tree.selectNode(v.tree.getRoot().getChildren().get(1));
        assert v.getSelected() == leaf2 : "换选应映射 leaf2";
        assert v.getSelected() != mid1 : "换选后旧映射应失效";
        assert v0.getSelected() == null : "未设谱系 view 恒 null";

        // ---- ⑸ 换 trace 重建清选择 ----
        TraceNode root2 = new TraceNode("FG-77", "变速箱总成", "OP60 装配", "2026-09-12", Kind.SHIPMENT)
                .upstream(new TraceNode("SF-31", "齿轮组", "OP30 滚齿", "2026-09-08", Kind.PROCESS));
        v.setTrace(root2);
        assert v.getSelected() == null : "换 trace 应清选择";
        assert countTreeNodes(v.tree.getRoot()) == 2 : "重建后应 2 节点";
        assert v.tree.getRoot().userObject == root2 && v.tree.getRoot().label.contains("FG-77")
                : "重建后根应换为新域对象";
        assert "FG-77 · 变速箱总成 · OP60 装配".equals(v.tree.getRoot().label)
                : "Kind.SHIPMENT 节点文案同样不带后缀, got " + v.tree.getRoot().label;

        // ---- ⑹ setTimeline 步骤渲染（AstTimeline 口径 + 离屏烟雾） ----
        v.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削", "OP30 滚齿"));
        assert v.timeline != null && v.timeline.getParent() == v.timelinePane
                && v.timelineEmpty.getParent() == null : "setTimeline 后时间线挂载、占位卸载";
        assert countInstances(v, AstTimeline.class) == 1 : "恰一 AstTimeline 实例";
        // 口径断言（AstTimeline 自检同式）：首选宽 440；高 = n*(2*spaceSm+titleH+spaceXs+smallH) + (n-1)*spaceLg
        Theme th = ThemeManager.getCurrent();
        FontMetrics tfm = v.getFontMetrics(th.getFontBase().deriveFont(Font.BOLD));
        FontMetrics sfm = v.getFontMetrics(th.getFontSmall());
        int rowNoDesc = th.getSpaceSm() * 2 + tfm.getHeight() + th.getSpaceXs() + sfm.getHeight();
        int expectH3 = 3 * rowNoDesc + 2 * th.getSpaceLg();
        assert v.timeline.getPreferredSize().width == 440 : "时间线首选宽应 440";
        assert v.timeline.getPreferredSize().height == expectH3
                : "3 步首选高应按 AstTimeline 口径派生 " + expectH3 + ", got " + v.timeline.getPreferredSize().height;
        // 离屏烟雾：步骤文案经 AstTimeline 渲染出主文字墨迹
        Dimension tps = v.timeline.getPreferredSize();
        v.timeline.setSize(tps.width, tps.height);
        BufferedImage timg = renderComponent(v.timeline);
        assert countNear(timg, th.getTextPrimary()) > 20
                : "时间线应渲染出步骤标题墨迹, ink=" + countNear(timg, th.getTextPrimary());
        // 换 5 步：B3 复用换装（连续非空调用经 setItems 整组替换，仍恰一实例且同一实例）、高度按 5 步派生
        final AstTimeline tl3 = v.timeline;   // B3 接入探针：三条目实例引用（复用前身份）
        v.setTimeline(Arrays.asList("S1", "S2", "S3", "S4", "S5"));
        assert v.timeline == tl3 : "B3：连续 setTimeline 应复用同一 AstTimeline 实例（setItems 换装）";
        assert countInstances(v, AstTimeline.class) == 1 : "换装后仍恰一 AstTimeline";
        int expectH5 = 5 * rowNoDesc + 4 * th.getSpaceLg();
        assert v.timeline.getPreferredSize().height == expectH5
                : "5 步首选高应 " + expectH5 + ", got " + v.timeline.getPreferredSize().height;
        // 恢复 3 步（后续几何/烟雾用）：复用通道下仍为同一实例
        v.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削", "OP30 滚齿"));
        assert v.timeline == tl3 : "B3：往返 setTimeline 仍应复用同一 AstTimeline 实例";

        // ---- ⑺ 空 timeline 占位（最小高占位，非 0 高——高度由 60/40 分栏比例保证，
        //      几何证明入 ⑫ 布局断言；自定义件 getMinimumSize 常为 0 不作探针） ----
        v.setTimeline(new ArrayList<String>());
        assert v.timeline == null && v.timelineEmpty.getParent() != null
                && countInstances(v, AstTimeline.class) == 0 : "空列表应回占位且无 AstTimeline";
        v.setTimeline(Arrays.asList("OP10 下料"));
        assert v.timeline != null && v.timeline != tl3
                : "空占位后非空调用应重建新 AstTimeline 实例（复用通道以「已卸载置空」为界）";

        // ---- ⑻ null 守卫 ----
        try { v.setTrace(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTrace(null) 应 IAE"; threw = false;
        try { v.setTimeline(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTimeline(null) 应 IAE"; threw = false;
        try { v.setTimeline(Arrays.asList("a", null)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTimeline 含 null 元素应 IAE"; threw = false;

        // ---- ⑼ i18n：Kind 四名/后缀/步骤槽（zh 现场锚点）+ en 新构造解析 ----
        assert kindName(Kind.INCOMING).equals("来料") && kindName(Kind.PROCESS).equals("工序")
                && kindName(Kind.PRODUCT).equals("成品") && kindName(Kind.SHIPMENT).equals("出货")
                : "Kind 四名 zh=" + kindName(Kind.INCOMING) + "/" + kindName(Kind.PROCESS)
                   + "/" + kindName(Kind.PRODUCT) + "/" + kindName(Kind.SHIPMENT);
        // 后缀格式键保留可用性断言（升级后树节点不再消费——外部复用通道，见 kindName javadoc）
        assert AstMessages.getFmt("trace.kind.suffix", "来料").equals("[来料]") : "后缀格式 [{0}]";
        assert AstMessages.getFmt("trace.step.unit", "03").equals("步骤 03") : "步骤槽「步骤 {0}」";
        Locale savedLocale = AstMessages.getLocale();
        try {
            AstMessages.setLocale(Locale.ENGLISH);
            assert kindName(Kind.INCOMING).equals("Incoming") : "en Kind 名";
            AstTraceabilityView ve = new AstTraceabilityView();
            assert "Enter a lot number to view its genealogy".equals(ve.treeEmpty.getDescription())
                    : "en 谱系占位, got " + ve.treeEmpty.getDescription();
            assert "No process timeline".equals(ve.timelineEmpty.getDescription())
                    : "en 时间线占位, got " + ve.timelineEmpty.getDescription();
            ve.setTrace(new TraceNode("FG-EN", "Gearbox", "OP60", "t", Kind.SHIPMENT));
            assert "FG-EN · Gearbox · OP60".equals(ve.tree.getRoot().label)
                    : "en 节点文案（无后缀——类型点不随 locale 变）, got " + ve.tree.getRoot().label;
        } finally {
            AstMessages.setLocale(savedLocale);
        }
        assert Locale.SIMPLIFIED_CHINESE.equals(AstMessages.getLocale()) : "i18n 现场应恢复 zh-CN";

        // ---- ⑽ 60/40 分栏几何（真实窗口 validate：divider ≈ 0.6H，上区全宽） ----
        JFrame fr = new JFrame("Trace SC");
        fr.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        try {
            fr.setContentPane(v);
            fr.setSize(900, 600);
            fr.setVisible(true);
            fr.validate();
            int h = v.getHeight();
            JSplitPane sp = findSplit(v);
            int div = sp.getDividerLocation();
            assert Math.abs(div - Math.round(h * TREE_WEIGHT)) <= 2
                    : "分隔线应 ≈0.6H(" + Math.round(h * TREE_WEIGHT) + "), got " + div + "/" + h;
            assert v.treePane.getWidth() == v.getWidth() : "上区应全宽";
            assert v.timelinePane.getY() >= v.treePane.getY() + v.treePane.getHeight()
                    : "下区应在上方之下（纵向）";
        } finally {
            fr.dispose();
        }

        // ---- ⑾ 对比度矩阵（本件无自绘文字：全部文案经 AstTree/AstTimeline/AstEmpty
        //      各自绘制路径的 assertContrast；此处钉容器底墨 token 明暗双主题） ----
        assertContrast(th.getTextPrimary(), th.getFillBlank(), "trace textPrimary on fillBlank");
        assertContrast(th.getTextRegular(), th.getFillBlank(), "trace textRegular on fillBlank");
        String savedTheme = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-dark");
            Theme dth = ThemeManager.getCurrent();
            assertContrast(dth.getTextPrimary(), dth.getFillBlank(), "trace textPrimary on fillBlank (dark)");
            assertContrast(dth.getTextRegular(), dth.getFillBlank(), "trace textRegular on fillBlank (dark)");
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(ThemeManager.getCurrent().getName()) : "dark 分支后主题现场应恢复";

        // ---- ⑿ 整页渲染烟雾（初态占位 + 数据态全要素；墨迹=主题主文字色探针——
        //      容器底不透明，「不透明像素」口径会数满整页背景，不可用） ----
        AstTraceabilityView smoke = new AstTraceabilityView();
        smoke.setSize(960, 640);
        layoutDeep(smoke);
        // ⑺ 几何证明：初态两区均为占位，60/40 分栏仍给两区实高（非 0 高塌缩）
        assert smoke.treePane.getHeight() > 60 && smoke.timelinePane.getHeight() > 60
                : "占位态两区应保有分栏实高, got 上" + smoke.treePane.getHeight()
                  + "/下" + smoke.timelinePane.getHeight();
        BufferedImage phImg = renderComponent(smoke);
        int phInk = countNear(phImg, th.getTextPrimary());
        smoke.setTrace(root);
        smoke.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削", "OP30 滚齿", "OP50 终检"));
        smoke.setSize(960, 640);
        layoutDeep(smoke);
        BufferedImage fullImg = renderComponent(smoke);
        int fullInk = countNear(fullImg, th.getTextPrimary());
        assert fullInk > 0 : "数据态整页应有主文字墨迹（树标签 + 时间线标题）, ink=" + fullInk;
        assert fullInk > phInk : "数据态墨迹应多于占位态, " + fullInk + " vs " + phInk;

        // ---- ⒀ W17-T5：setSelected/selectLot/clearTrace/setTimelineItems/setLoading ----
        // 禁用文字对比度（批次二 · 6 收口——AstButton 禁用渲染口径：
        // textDisabled 墨对 fillBase(钮底)/fillBlank(plain 底) >= 3:1，双主题钉）
        assertContrast(th.getTextDisabled(), th.getFillBlank(), "trace disabled ink on fillBlank", 3.0f);
        assertContrast(th.getTextDisabled(), th.getFillBase(), "trace disabled ink on fillBase", 3.0f);
        String savedTheme5 = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-dark");
            Theme dth5 = ThemeManager.getCurrent();
            assertContrast(dth5.getTextDisabled(), dth5.getFillBlank(),
                    "trace disabled ink on fillBlank (dark)", 3.0f);
            assertContrast(dth5.getTextDisabled(), dth5.getFillBase(),
                    "trace disabled ink on fillBase (dark)", 3.0f);
        } finally {
            ThemeManager.setCurrent(savedTheme5);
        }
        assert savedTheme5.equals(ThemeManager.getCurrent().getName()) : "T5 dark 分支后主题现场应恢复";
        // setSelected：按批号选中（模型递归定位首个命中；未命中静默 no-op）
        final AstTraceabilityView v5 = new AstTraceabilityView();
        v5.setTrace(root);
        AstTree.TreeNode midNode5 = v5.tree.getRoot().getChildren().get(0);
        assert v5.getSelected() == null : "前置：设谱系后未选";
        v5.setSelected("SF-11");
        assert v5.getSelected() == mid1 : "setSelected(批号) 应选中首个命中, got " + v5.getSelected();
        v5.setSelected("RM-02");
        assert v5.getSelected() == leaf2 : "换选应命中第二上溯";
        v5.setSelected("NO-404");
        assert v5.getSelected() == leaf2 : "未命中应静默 no-op（选中不变）";
        threw = false;
        try { v5.setSelected(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSelected(null) 应 IAE"; threw = false;
        try { v5.setSelected(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSelected(空串) 应 IAE"; threw = false;
        // selectLot：定位+滚动（AstTree.scrollToNode 通道——祖先链展开+行可见）
        v5.tree.collapseNode(midNode5);
        assert !midNode5.isExpanded() : "前置：上工序节点应已折叠";
        v5.selectLot("RM-01");
        assert v5.getSelected() == leaf1 : "selectLot 应定位深层命中节点, got " + v5.getSelected();
        assert midNode5.isExpanded() : "selectLot 应展开祖先链（scrollToNode 通道）";
        v5.selectLot("NO-404");
        assert v5.getSelected() == leaf1 : "selectLot 未命中应静默 no-op";
        threw = false;
        try { v5.selectLot(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "selectLot(null) 应 IAE"; threw = false;
        // clearTrace：新开空态通道（不走 setTrace(null) IAE）——树卸载回占位、选择清空、时间线不动
        threw = false;
        try { v.setTrace(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTrace(null) 既有 IAE 应保留"; threw = false;
        assert v.timeline != null : "前置：v 时间线在挂";
        v.clearTrace();
        assert v.tree.getParent() == null : "clearTrace 应卸载谱系树";
        assert v.treeEmpty.getParent() == v.treePane : "clearTrace 应回谱系占位";
        assert v.getSelected() == null : "clearTrace 应清空选择";
        assert v.timeline != null && v.timeline.getParent() == v.timelinePane
                : "clearTrace 只清谱系——时间线不受影响（javadoc 写死）";
        v.setTrace(root2);
        assert v.tree.getParent() == v.treePane && countTreeNodes(v.tree.getRoot()) == 2
                : "clearTrace 后重设谱系应照常重建";
        assert v.getSelected() == null : "重建后选择应随新根清空";
        v0.clearTrace();   // 初态件幂等
        assert v0.treeEmpty.getParent() != null : "初态 clearTrace 应幂等不炸";
        // setTimelineItems：富 Item 重载（类型/时间戳原样装载——不虚构）
        final AstTraceabilityView v6 = new AstTraceabilityView();
        List<AstTimeline.Item> rich5 = new ArrayList<AstTimeline.Item>();
        rich5.add(new AstTimeline.Item("2026-09-01", "来料检验", AstTimeline.Type.INFO));
        rich5.add(new AstTimeline.Item("2026-09-05", "OP20 铣削", AstTimeline.Type.PRIMARY));
        rich5.add(new AstTimeline.Item("2026-09-10", "终检合格", AstTimeline.Type.SUCCESS));
        v6.setTimelineItems(rich5);
        assert v6.timeline != null && v6.timeline.getParent() == v6.timelinePane
                : "setTimelineItems 后时间线应挂载";
        assert v6.timeline.getItemCount() == 3 : "富 Item 应 3 条";
        assert "2026-09-01".equals(v6.timeline.getItems().get(0).timestamp)
                && "来料检验".equals(v6.timeline.getItems().get(0).title)
                && v6.timeline.getItems().get(0).type == AstTimeline.Type.INFO
                : "富 Item 类型/时间戳应原样装载（不虚构）";
        AstTimeline tlRich5 = v6.timeline;
        v6.setTimelineItems(rich5.subList(0, 2));
        assert v6.timeline == tlRich5 : "连续非空 setTimelineItems 应复用实例（B3 通道同款）";
        assert v6.timeline.getItemCount() == 2 : "换装应整组替换";
        v6.setTimelineItems(new ArrayList<AstTimeline.Item>());
        assert v6.timeline == null && v6.timelineEmpty.getParent() != null
                : "空列表应回占位（setTimeline 同边界）";
        v6.setTimelineItems(rich5);
        assert v6.timeline != null && v6.timeline != tlRich5 : "空占位后非空应重建新实例";
        // 与 setTimeline(String) 通道并存互认（复用同一 AstTimeline 实例）
        v6.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削"));
        assert v6.timeline != null && v6.timeline.getItemCount() == 2
                && v6.timeline.getItems().get(0).type == AstTimeline.Type.PRIMARY
                : "setTimeline(String) 既有语义保留（文案映射/PRIMARY）";
        v6.setTimelineItems(rich5);
        assert v6.timeline.getItemCount() == 3 : "String/Item 双通道应互认换装";
        threw = false;
        try { v6.setTimelineItems(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTimelineItems(null) 应 IAE"; threw = false;
        List<AstTimeline.Item> withNull5 = new ArrayList<AstTimeline.Item>();
        withNull5.add(new AstTimeline.Item("t", "x", AstTimeline.Type.INFO));
        withNull5.add(null);
        try { v6.setTimelineItems(withNull5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTimelineItems 含 null 元素应 IAE"; threw = false;
        // setLoading（统一模式）：主区二态卡（content=split / loading=骨架）
        final AstTraceabilityView v7 = new AstTraceabilityView();
        assert !v7.isLoading() : "默认非加载态";
        v7.setLoading(true);
        assert v7.loadingCard.isVisible() : "setLoading(true) 应切骨架卡";
        assert !v7.split.isVisible() : "加载态内容卡应隐藏";
        assert countInstances(v7, AstSkeleton.class) == 1 : "应恰一骨架";
        v7.setLoading(true);   // 幂等
        assert v7.loadingCard.isVisible() : "重复 setLoading(true) 应幂等";
        v7.setLoading(false);
        assert !v7.loadingCard.isVisible() && v7.split.isVisible() : "退出应恢复内容卡";
    }

    // ==================== 自检辅助 ====================

    /** 两色接近判定（通道容差和 ≤6，AstTree.nearColor8 同口径——类型点像素断言用）。 */
    private static boolean nearColor(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen())
                + Math.abs(a.getBlue() - b.getBlue()) <= 6;
    }

    /** NodeKind → 主题类型色 token（与 AstTree.kindColor 包私有同源映射：PRIMARY→primary、
     *  SUCCESS→success、WARNING→warning、INFO→info；消费方自检以同式派生期望色，防两套算法漂移）。 */
    private static Color kindTokenColor(AstTree.NodeKind k) {
        switch (k) {
            case PRIMARY: return ThemeManager.getCurrent().getPrimary();
            case SUCCESS: return ThemeManager.getCurrent().getSuccess();
            case WARNING: return ThemeManager.getCurrent().getWarning();
            default:      return ThemeManager.getCurrent().getInfo();
        }
    }

    /** 类型点期望色（AstTree.kindDotInk 同式：token 对 fillBlank ensureContrastMemo 3.0f）。 */
    private static Color dotColor(AstTree.NodeKind k) {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                kindTokenColor(k), ThemeManager.getCurrent().getFillBlank(), 3.0f);
    }

    /** 递归统计 TreeNode 子树节点数（含自身）。 */
    private static int countTreeNodes(AstTree.TreeNode n) {
        int c = 1;
        for (AstTree.TreeNode ch : n.getChildren()) c += countTreeNodes(ch);
        return c;
    }

    /** 组件树深度统计指定类型实例数（非 Container 叶子仅判类型）。 */
    private static int countInstances(Component c, Class<?> type) {
        int n = type.isInstance(c) ? 1 : 0;
        if (c instanceof Container) {
            Container cc = (Container) c;
            for (int i = 0; i < cc.getComponentCount(); i++) {
                n += countInstances(cc.getComponent(i), type);
            }
        }
        return n;
    }

    /** 深度优先查找内嵌 JSplitPane（AstSplit 包装层）。 */
    private static JSplitPane findSplit(Component c) {
        if (c instanceof JSplitPane) return (JSplitPane) c;
        if (c instanceof Container) {
            Container cc = (Container) c;
            for (int i = 0; i < cc.getComponentCount(); i++) {
                JSplitPane r = findSplit(cc.getComponent(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 深度布局（父先子后逐层 doLayout）——Component.doLayout 不递归，未入窗组件树
     *  （JSplitPane 内层）须经此展开才有子组件 bounds。 */
    private static void layoutDeep(Component c) {
        if (!(c instanceof Container)) return;
        Container cc = (Container) c;
        cc.doLayout();
        for (int i = 0; i < cc.getComponentCount(); i++) {
            layoutDeep(cc.getComponent(i));
        }
    }

    /** 离屏整绘（当前 size；未定尺寸回退首选尺寸）。 */
    private static BufferedImage renderComponent(JComponent c) {        Dimension d = c.getSize();
        if (d.width <= 0 || d.height <= 0) d = c.getPreferredSize();
        BufferedImage img = new BufferedImage(Math.max(1, d.width), Math.max(1, d.height),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 统计与目标色接近（通道容差 30）且不透明（alpha>200）的像素数——主题色墨迹探针
     *  （AstTree.countNear 同口径）。 */
    private static int countNear(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                        && Math.abs(b - c.getBlue()) <= 30) n++;
            }
        }
        return n;
    }
}
