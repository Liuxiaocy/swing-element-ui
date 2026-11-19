package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstTag;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 排产看板（新场景，批二十八）——产线 × 时段的工单排布网格：统计头（四状态计数）+
 * 产线行（行名 + 行负载 + 时段槽位列，槽内工单卡：状态 tag / 单号 / 产品 / 数量进度）+
 * 流转 API（非法迁移拒绝、合法迁移回调）+ 点击选中回调 + 工单增量口（{@link #addOrder} 追加 /
 * {@link #removeOrder} 按单号移除，W17-T2）+ 加载态（{@link #setLoading}，行区骨架遮罩卡）。
 * 聚合：壳 = {@link AstCard}、
 * 标签 = {@link AstTag}、进度 = {@link AstProgress}、空态 = {@link AstEmpty}——与
 * {@link AstAndonBoard}（安灯看板）同族的 Board 聚合件，视角互补：安灯看异常、排产看计划。
 *
 * <p><b>流转矩阵</b>：PLANNED→RUNNING/DELAYED；RUNNING→DONE/DELAYED；
 * DELAYED→RUNNING（延误单恢复执行）；DONE 为终态——start/complete/delay/resume 对
 * 非法源态返回 false、不回调、不变更。DELAYED 不可直接 complete（须先 resume——
 * 「延误中」是执行中断语义，语义申报）。
 *
 * <p><b>进度</b>：RUNNING 态可 {@link #updateProgress(WorkOrder, int)} 增量汇报
 * （0..计划量，越界抛 IllegalArgumentException 消息附值；非 RUNNING 返回 false 不变更）；
 * complete 落满位（done = planned）。
 *
 * <p>用法：
 * <pre>
 *   AstScheduleBoard board = new AstScheduleBoard("十月上旬 排产", "早班", "中班", "夜班");
 *   board.setOrders(
 *           new AstScheduleBoard.WorkOrder("WO-2601-001", "L1 一号线", "早班", 500)
 *                   .product("XF-300 变速箱"),
 *           new AstScheduleBoard.WorkOrder("WO-2601-002", "L1 一号线", "中班", 400)
 *                   .product("轴承座"));
 *   board.setOnOrderChanged(new AstScheduleBoard.OrderListener() {
 *       public void onOrderChanged(WorkOrder o, OrderStatus from, OrderStatus to) { dao.save(o); }
 *   });
 *   board.start(firstOrder);                    // PLANNED→RUNNING（合法迁移回调）
 *   board.updateProgress(firstOrder, 180);      // 执行中增量汇报（进度条刷新）
 *   board.complete(firstOrder);                 // RUNNING→DONE（落满位）
 * </pre>
 *
 * <p><b>色档</b>——状态：PLANNED=INFO / RUNNING=PRIMARY / DONE=SUCCESS / DELAYED=DANGER；
 * 选中卡描边 = primary；DONE 卡文字淡化（textSecondary）。
 *
 * <p><b>边界申报（V1）</b>：时段列构造即定（不随单变更重排列）；工单数据由业务写入
 * （无内建排产编辑 / 拖拽调整——持久化与撤销归业务）；行内无流转钮（流转走 API——
 * 排产调整是计划员操作，非看板浏览操作）；无状态过滤视图（网格语义下过滤意义弱，
 * 安灯看板已有该形态）；时段粒度为文本槽位（非时间轴刻度——时间轴视图见图表族甘特）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstScheduleBoard extends AstContainerComponent {

    /** 工单状态（DONE 终态）。 */
    public enum OrderStatus { PLANNED, RUNNING, DONE, DELAYED }

    /** 工单 schema（链式；status 与 doneQty 由面板流转管理，默认 PLANNED/0）。 */
    public static final class WorkOrder {
        /** 单号（必填）。 */
        private final String orderNo;
        /** 产线（必填，自由文本——行按该字段派生）。 */
        private final String line;
        /** 时段槽位（必填，须在面板构造的槽位列内）。 */
        private final String slot;
        /** 计划量（必填 ≥1）。 */
        private final int plannedQty;
        /** 产品（可空）。 */
        private String product;
        /** 完成量（0..plannedQty；complete 落满位）。 */
        private int doneQty;
        /** 当前状态（面板管理）。 */
        private OrderStatus status = OrderStatus.PLANNED;

        /**
         * 构造工单。
         *
         * @param orderNo 单号，null 或空串抛 IllegalArgumentException
         * @param line    产线，null 或空串抛 IllegalArgumentException
         * @param slot    时段槽位，null 或空串抛 IllegalArgumentException（须在面板槽位列内）
         * @param plannedQty 计划量，&lt; 1 抛 IllegalArgumentException
         */
        public WorkOrder(String orderNo, String line, String slot, int plannedQty) {
            if (orderNo == null || orderNo.trim().isEmpty()) {
                throw new IllegalArgumentException("orderNo must not be null or empty");
            }
            if (line == null || line.trim().isEmpty()) {
                throw new IllegalArgumentException("line must not be null or empty");
            }
            if (slot == null || slot.trim().isEmpty()) {
                throw new IllegalArgumentException("slot must not be null or empty");
            }
            if (plannedQty < 1) {
                throw new IllegalArgumentException("plannedQty must be >= 1, got " + plannedQty);
            }
            this.orderNo = orderNo;
            this.line = line;
            this.slot = slot;
            this.plannedQty = plannedQty;
        }

        /** @return 单号 */
        public String getOrderNo() { return orderNo; }
        /** @return 产线 */
        public String getLine() { return line; }
        /** @return 时段槽位 */
        public String getSlot() { return slot; }
        /** @return 计划量 */
        public int getPlannedQty() { return plannedQty; }
        /** @return 产品（null = 未设） */
        public String getProduct() { return product; }
        /** @return 完成量 */
        public int getDoneQty() { return doneQty; }
        /** @return 当前状态 */
        public OrderStatus getStatus() { return status; }

        /** 设产品（链式）。 */
        public WorkOrder product(String p) { this.product = p; return this; }
    }

    /** 状态迁移回调（合法迁移才触发）。 */
    public interface OrderListener {
        /**
         * 工单状态变化。
         *
         * @param order 工单（status 已是新值）
         * @param from  迁移前状态
         * @param to    迁移后状态
         */
        void onOrderChanged(WorkOrder order, OrderStatus from, OrderStatus to);
    }

    /** 工单点击回调（EDT；点击同时置选中）。 */
    public interface OrderClickListener {
        /**
         * 工单被点击。
         *
         * @param order 工单
         */
        void onOrderClicked(WorkOrder order);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 统计头标签。 */
    private final JLabel summaryLabel = new JLabel();
    /** 行列宿主（滚动）。 */
    private final JPanel rowsPanel = new JPanel();
    /** 时段槽位列（构造即定）。 */
    private final List<String> slots;
    /** 工单列表（数据源）。 */
    private final List<WorkOrder> orders = new ArrayList<WorkOrder>();
    /** 迁移回调。 */
    private OrderListener onOrderChanged;
    /** 点击回调。 */
    private OrderClickListener onOrderClicked;
    /** 选中工单（null = 无）。 */
    private WorkOrder selected;

    // ---- W17-T2 加载态：行区二态卡（AstSectionCard/AstRecordList 先例形态） ----
    private static final String DATA_CONTENT = "data.content";
    private static final String DATA_LOADING = "data.loading";
    /** 行区承载件（CardLayout 二态卡）：CONTENT = 滚动行区，LOADING = 骨架遮罩卡。
     *  统计头在卡外（loading 只遮数据区——统计头与行区同源刷新，遮卡不遮头）。 */
    private final JPanel dataZone = new JPanel(new CardLayout());
    /** 加载态骨架（LIST 型；动画仅加载期间运行——零空闲时钟）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
    /** 当前加载态。 */
    private boolean loading;

    /**
     * 构造排产看板。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     * @param slots 时段槽位列（列序即展示序），null / 空数组 / 含 null 或空元素 /
     *              含重复元素抛 IllegalArgumentException
     */
    public AstScheduleBoard(String title, String... slots) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        if (slots == null || slots.length == 0) {
            throw new IllegalArgumentException("slots must not be null or empty");
        }
        Set<String> seen = new LinkedHashSet<String>();
        for (String s : slots) {
            if (s == null || s.trim().isEmpty()) {
                throw new IllegalArgumentException("slot must not be null or empty");
            }
            if (!seen.add(s)) {
                throw new IllegalArgumentException("duplicate slot: " + s);
            }
        }
        this.slots = new ArrayList<String>(seen);
        card = new AstCard(title, true, true);
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        summaryLabel.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        // （light 6.11 / dark 9.99 双达标，AstHandoverLog 先例同款）
        summaryLabel.setForeground(theme().getTextRegular());
        body.add(summaryLabel, BorderLayout.NORTH);
        rowsPanel.setLayout(new javax.swing.BoxLayout(rowsPanel, javax.swing.BoxLayout.Y_AXIS));
        rowsPanel.setOpaque(false);
        JScrollPane sp = new JScrollPane(rowsPanel);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        // W17-T2 加载态：行区二态卡（CONTENT = 滚动行区 / LOADING = 骨架遮罩卡）
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        JPanel loadingCard = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0,
                theme().getSpaceMd()));   // W18-T5：硬编码 24 → 主题间距 token（对齐 AstCrudPage 同款加载卡）
        loadingCard.setOpaque(false);
        loadingCard.add(loadingSkeleton);
        dataZone.setOpaque(false);
        dataZone.add(sp, DATA_CONTENT);
        dataZone.add(loadingCard, DATA_LOADING);
        body.add(dataZone, BorderLayout.CENTER);
        card.setContent(body);
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        syncSummary();
        renderRows();
    }

    // ==================== 数据 ====================

    /**
     * 全量写入工单（重建行区 + 统计；按实例身份去重——重复实例一格镜像双计是身份语义
     * 冲突，静默丢弃后者，与 AndonBoard 同口径）。
     *
     * @param newOrders 工单（可为空数组）；null 数组 / 含 null 元素 / 槽位不在面板列内
     *                  抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstScheduleBoard setOrders(WorkOrder... newOrders) {
        if (newOrders == null) throw new IllegalArgumentException("orders must not be null");
        Set<WorkOrder> unique = new java.util.LinkedHashSet<WorkOrder>();
        for (WorkOrder o : newOrders) {
            if (o == null) throw new IllegalArgumentException("order must not be null");
            if (!slots.contains(o.slot)) {
                throw new IllegalArgumentException("slot not on board: '" + o.slot
                        + "' (order " + o.orderNo + ")");
            }
            unique.add(o);
        }
        orders.clear();
        orders.addAll(unique);
        if (selected != null && !orders.contains(selected)) selected = null;
        syncSummary();
        renderRows();
        return this;
    }

    /** @return 工单总数 */
    public int getOrderCount() { return orders.size(); }

    /**
     * 按工单号查工单（W11 getters；装配序首个命中）。
     *
     * @param orderNo 工单号，null 抛 IllegalArgumentException
     * @return 命中工单（原引用）；未命中返回 null
     */
    public WorkOrder findOrder(String orderNo) {
        if (orderNo == null) throw new IllegalArgumentException("orderNo must not be null");
        for (WorkOrder o : orders) {
            if (orderNo.equals(o.getOrderNo())) return o;
        }
        return null;
    }

    /**
     * 追加一张工单（W7-T2 增量口）：校验与 {@link #setOrders} 同源（null / 槽位不在
     * 面板列内 IAE）；重复实例静默丢弃（一格镜像双计是身份语义冲突——setOrders 同口径）；
     * 与格内已有工单同产线同槽位时竖排堆叠（冲突布局语义与 setOrders 装配一致——
     * 同走 renderRows 全量行重建）；新产线即时派生新行、统计头同步刷新；既有选中保持。
     *
     * @param o 工单
     * @return this（链式）
     * @throws IllegalArgumentException o 为 null 或槽位不在面板列内
     */
    public AstScheduleBoard addOrder(WorkOrder o) {
        if (o == null) throw new IllegalArgumentException("order must not be null");
        if (!slots.contains(o.slot)) {
            throw new IllegalArgumentException("slot not on board: '" + o.slot
                    + "' (order " + o.orderNo + ")");
        }
        if (orders.contains(o)) return this;   // 重复实例静默丢弃（setOrders 同口径）
        orders.add(o);
        syncSummary();
        renderRows();
        return this;
    }

    /**
     * 按单号移除一张工单（W17-T2）：命中即从数据源移除——行区全量重建、统计头刷新；
     * 被移除的恰是选中单时清除选中（{@code setOrders} 口径：不在板内即无选中）。
     * <b>未命中 no-op</b>（计数、选中、渲染均不动——composite 增量口惯例，越界跳过同款）；
     * null 单号 IAE（与 {@link #findOrder} 同源守卫）。
     *
     * @param orderNo 单号（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException orderNo 为 null
     */
    public AstScheduleBoard removeOrder(String orderNo) {
        WorkOrder o = findOrder(orderNo);      // null IAE 守卫同源
        if (o == null) return this;            // 未命中 no-op（javadoc 写死语义）
        orders.remove(o);
        if (selected == o) selected = null;
        syncSummary();
        renderRows();
        return this;
    }

    // ==================== 加载态（W17-T2 统一模式） ====================

    /**
     * 加载态开关（统一模式，AstRecordList/AstSectionCard 先例形态）：行区二态卡——
     * CONTENT（滚动行区）↔ LOADING（LIST 型骨架遮罩卡）。骨架动画仅加载期间运行
     * （零空闲时钟）；幂等（同态重复设置不动作）。统计头在卡外不被遮蔽（loading 只遮
     * 数据区——统计头与行区同源刷新，遮卡不遮头）。加载卡为无文字纯骨架——AA 文字对
     * 不适用（块色经 AstSkeleton 自身自检）。本件无内建 loader（数据由业务写入），
     * 加载态为<b>纯手动开关</b>：即设即生效、需显式 {@code setLoading(false)} 退出。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        ((CardLayout) dataZone.getLayout()).show(dataZone, b ? DATA_LOADING : DATA_CONTENT);
        revalidate();
        repaint();
    }

    /**
     * 按状态计数。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return 该状态工单数
     */
    public int getCountByStatus(OrderStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        int n = 0;
        for (WorkOrder o : orders) {
            if (o.status == s) n++;
        }
        return n;
    }

    /**
     * 按状态取工单列表（快照）。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return 该状态工单副本列表
     */
    public List<WorkOrder> getOrdersByStatus(OrderStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        List<WorkOrder> out = new ArrayList<WorkOrder>();
        for (WorkOrder o : orders) {
            if (o.status == s) out.add(o);
        }
        return out;
    }

    /** @return 产线行数（按工单 line 字段派生，插入序） */
    public int getLineCount() { return deriveLines().size(); }

    /**
     * 指定工单当前状态（未知实例返回 null）。
     *
     * @param o 工单
     * @return 状态；不在面板内或 null 入参返回 null
     */
    public OrderStatus getStatus(WorkOrder o) {
        if (o == null || !orders.contains(o)) return null;
        return o.status;
    }

    /** 产线派生（插入序去重）。 */
    private List<String> deriveLines() {
        Set<String> lines = new LinkedHashSet<String>();
        for (WorkOrder o : orders) lines.add(o.line);
        return new ArrayList<String>(lines);
    }

    /** 语言切换：统计头与行区按新语言重建（批二十四 V2 口径）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        syncSummary();
        renderRows();
    }

    /** 统计头刷新。 */
    private void syncSummary() {
        summaryLabel.setText(AstMessages.getFmt("scheduleboard.summary",
                orders.size(),
                getCountByStatus(OrderStatus.RUNNING),
                getCountByStatus(OrderStatus.DELAYED),
                getCountByStatus(OrderStatus.DONE)));
    }

    // ==================== 流转 API ====================

    /**
     * 开工（PLANNED→RUNNING）。
     *
     * @param o 工单
     * @return true 迁移成功（回调已触发）
     */
    public boolean start(WorkOrder o) {
        if (o == null || !orders.contains(o) || o.status != OrderStatus.PLANNED) return false;
        return transition(o, OrderStatus.RUNNING);
    }

    /**
     * 完工（RUNNING→DONE；完成量落满位）。
     *
     * @param o 工单
     * @return true 迁移成功
     */
    public boolean complete(WorkOrder o) {
        if (o == null || !orders.contains(o) || o.status != OrderStatus.RUNNING) return false;
        o.doneQty = o.plannedQty;
        return transition(o, OrderStatus.DONE);
    }

    /**
     * 延误（PLANNED/RUNNING→DELAYED）。
     *
     * @param o 工单
     * @return true 迁移成功
     */
    public boolean delay(WorkOrder o) {
        if (o == null || !orders.contains(o)
                || (o.status != OrderStatus.PLANNED && o.status != OrderStatus.RUNNING)) {
            return false;
        }
        return transition(o, OrderStatus.DELAYED);
    }

    /**
     * 恢复执行（DELAYED→RUNNING；完成量保留——中断恢复语义）。
     *
     * @param o 工单
     * @return true 迁移成功
     */
    public boolean resume(WorkOrder o) {
        if (o == null || !orders.contains(o) || o.status != OrderStatus.DELAYED) return false;
        return transition(o, OrderStatus.RUNNING);
    }

    /**
     * 执行中增量汇报完成量（仅 RUNNING；进度条刷新，非状态迁移不触发回调）。
     *
     * @param o    工单
     * @param done 完成量，&lt; 0 或 &gt; 计划量抛 IllegalArgumentException（消息附值与域）；
     *             工单不在面板内或非 RUNNING 返回 false 不变更
     * @return true 更新成功
     */
    public boolean updateProgress(WorkOrder o, int done) {
        if (done < 0 || (o != null && done > o.plannedQty)) {
            throw new IllegalArgumentException("doneQty must be 0.." + (o == null ? "?" : o.plannedQty)
                    + ", got " + done);
        }
        if (o == null || !orders.contains(o) || o.status != OrderStatus.RUNNING) return false;
        if (o.doneQty == done) return true;
        o.doneQty = done;
        renderRows();
        return true;
    }

    /** 状态迁移落地（校验已过）：置状态 + 重建行区统计 + 回调。 */
    private boolean transition(WorkOrder o, OrderStatus to) {
        OrderStatus from = o.status;
        o.status = to;
        syncSummary();
        renderRows();
        if (onOrderChanged != null) onOrderChanged.onOrderChanged(o, from, to);
        return true;
    }

    /**
     * 设迁移回调（合法迁移才触发；null 清除）。
     *
     * @param l 回调
     */
    public void setOnOrderChanged(OrderListener l) {
        this.onOrderChanged = l;
    }

    // ==================== 选中与点击 ====================

    /**
     * 设选中工单（选中卡 primary 描边；程序化选中不触发点击回调）。
     *
     * @param o 工单，null 或面板外实例清除选中
     */
    public void setSelected(WorkOrder o) {
        WorkOrder next = o != null && orders.contains(o) ? o : null;
        if (next == selected) return;
        this.selected = next;
        renderRows();
    }

    /** @return 选中工单（null = 无） */
    public WorkOrder getSelected() { return selected; }

    /**
     * 设点击回调（点击工单卡时触发——点击同时置选中；null 清除）。
     *
     * @param l 回调
     */
    public void setOnOrderClicked(OrderClickListener l) {
        this.onOrderClicked = l;
    }

    // ==================== 行渲染 ====================

    /** 行区重建（列头 + 产线行 + 空态）。 */
    private void renderRows() {
        rowsPanel.removeAll();
        if (orders.isEmpty()) {
            rowsPanel.add(new AstEmpty());
        } else {
            rowsPanel.add(buildHeaderRow());
            for (String line : deriveLines()) {
                rowsPanel.add(buildLineRow(line));
            }
        }
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    /** 列头行：[产线][槽位…]（与数据行同构等宽列）。 */
    private JComponent buildHeaderRow() {
        JPanel row = new JPanel(new GridLayout(1, slots.size() + 1));
        row.setOpaque(false);
        row.add(headCell(AstMessages.get("scheduleboard.col-line")));
        for (String s : slots) {
            row.add(headCell(s));
        }
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        return row;
    }

    /** 列头格。 */
    private JComponent headCell(String text) {
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        l.setForeground(theme().getTextRegular());
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(l, BorderLayout.WEST);
        return p;
    }

    /** 产线行：首格 = 行名 + 行负载，其余格 = 槽内工单卡竖排。 */
    private JComponent buildLineRow(String line) {
        JPanel row = new JPanel(new GridLayout(1, slots.size() + 1));
        row.setOpaque(false);
        // 首格：产线名 + 行负载（单数 / 计划量合计）
        int cnt = 0, planned = 0;
        for (WorkOrder o : orders) {
            if (o.line.equals(line)) {
                cnt++;
                planned += o.plannedQty;
            }
        }
        JPanel lineHead = new JPanel();
        lineHead.setLayout(new javax.swing.BoxLayout(lineHead, javax.swing.BoxLayout.Y_AXIS));
        lineHead.setOpaque(false);
        JLabel name = new JLabel(line);
        name.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        name.setForeground(theme().getTextPrimary());
        lineHead.add(name);
        JLabel load = new JLabel(AstMessages.getFmt("scheduleboard.line-load", cnt, planned));
        load.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        load.setForeground(theme().getTextRegular());
        lineHead.add(load);
        row.add(lineHead);
        // 槽位格
        for (String s : slots) {
            JPanel cell = new JPanel();
            cell.setLayout(new javax.swing.BoxLayout(cell, javax.swing.BoxLayout.Y_AXIS));
            cell.setOpaque(false);
            boolean any = false;
            for (WorkOrder o : orders) {
                if (o.line.equals(line) && o.slot.equals(s)) {
                    cell.add(buildOrderCard(o));
                    any = true;
                }
            }
            if (!any) cell.add(emptySlotCell());
            row.add(cell);
        }
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        return row;
    }

    /** 空槽位占位（虚线弱化边——排产版位可视化）。 */
    private JComponent emptySlotCell() {
        JLabel l = new JLabel("—");
        l.setFont(theme().getFontBase());
        // 主路径 textPlaceholder（装饰字形占位语义，N3 挂长尾不动）；仅 fallback 分支
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        l.setForeground(theme().getTextPlaceholder() != null
                ? theme().getTextPlaceholder() : theme().getTextRegular());
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(l, BorderLayout.CENTER);
        p.setBorder(javax.swing.BorderFactory.createDashedBorder(theme().getBorderBase(), 1f, 3f));
        return p;
    }

    /** 工单卡：[状态 tag + 单号] / 产品 · 数量 / 进度条（RUNNING）——点击选中 + 回调。 */
    private JComponent buildOrderCard(final WorkOrder o) {
        JPanel cardPanel = new JPanel(new BorderLayout(4, 2));
        cardPanel.setOpaque(false);
        // 头：状态 tag + 单号
        JPanel head = new JPanel(new BorderLayout(6, 0));
        head.setOpaque(false);
        head.add(new AstTag(statusText(o.status), statusTagType(o.status), false), BorderLayout.WEST);
        JLabel no = new JLabel(o.orderNo);
        no.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        // W18-T1 清偿：DONE 单号的淡化语义层级改由 textRegular 承担（textSecondary 在
        // light 卡面 3.08 不达 AA 禁用；清偿优先于淡化美学——AA 最高规则，HandoverLog
        // 先例已接受的同款取舍，dark 侧视觉重量略增亦然）
        no.setForeground(o.status == OrderStatus.DONE
                ? theme().getTextRegular() : theme().getTextPrimary());
        head.add(no, BorderLayout.CENTER);
        cardPanel.add(head, BorderLayout.NORTH);
        // 中：产品 · 数量/计划量
        JPanel mid = new JPanel(new BorderLayout(4, 0));
        mid.setOpaque(false);
        StringBuilder desc = new StringBuilder();
        if (o.product != null && !o.product.isEmpty()) desc.append(o.product).append(" · ");
        desc.append(AstMessages.getFmt("scheduleboard.qty-fmt", o.doneQty, o.plannedQty));
        JLabel descL = new JLabel(desc.toString());
        descL.setFont(theme().getFontBase());
        // W18-T1 清偿：死三元两支同为 textSecondary，归一单值；light 卡面 3.08 不达 AA
        // 禁用 → textRegular（DONE 行淡化层级同 DONE 单号取舍——textRegular 承担）
        descL.setForeground(theme().getTextRegular());
        mid.add(descL, BorderLayout.CENTER);
        cardPanel.add(mid, BorderLayout.CENTER);
        // 尾：进度条（仅 RUNNING）
        if (o.status == OrderStatus.RUNNING) {
            AstProgress progress = new AstProgress(o.doneQty * 100 / o.plannedQty);
            progress.setShowText(false);
            cardPanel.add(progress, BorderLayout.SOUTH);
        }
        // 边框：选中 primary / 延误 danger / 默认 borderBase
        Color edge = o == selected ? theme().getPrimary()
                : o.status == OrderStatus.DELAYED ? theme().getDanger() : theme().getBorderBase();
        int edgeW = o == selected ? 2 : 1;
        cardPanel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(edge, edgeW),
                javax.swing.BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        cardPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                setSelected(o);
                if (onOrderClicked != null) onOrderClicked.onOrderClicked(o);
            }
        });
        return cardPanel;
    }

    /** 状态名（i18n）。 */
    private static String statusText(OrderStatus s) {
        switch (s) {
            case RUNNING: return AstMessages.get("scheduleboard.status.running");
            case DONE: return AstMessages.get("scheduleboard.status.done");
            case DELAYED: return AstMessages.get("scheduleboard.status.delayed");
            case PLANNED:
            default: return AstMessages.get("scheduleboard.status.planned");
        }
    }

    /** 状态→tag 色档。 */
    private static AstTag.Type statusTagType(OrderStatus s) {
        switch (s) {
            case RUNNING: return AstTag.Type.PRIMARY;
            case DONE: return AstTag.Type.SUCCESS;
            case DELAYED: return AstTag.Type.DANGER;
            case PLANNED:
            default: return AstTag.Type.INFO;
        }
    }

    // ==================== 自检 ====================

    /** 自检辅助：向下找指定类的子孙。 */
    private static <T extends Component> T findDescendant(Component c, Class<T> type) {
        if (type.isInstance(c)) return type.cast(c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                T found = findDescendant(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 自检辅助：统计子孙中指定类实例数。 */
    private static int countDescendants(Component c, Class<? extends Component> type) {
        int n = 0;
        if (type.isInstance(c)) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countDescendants(child, type);
            }
        }
        return n;
    }

    /**
     * 自检（批二十八）：构造与槽位列 IAE 家族 / WorkOrder IAE / setOrders 去重与槽位校验 /
     * 行派生与列头 / 流转矩阵（合法四路 + 非法拒绝）/ 回调 from-to / updateProgress 域与态 /
     * 选中与点击回调 / W17-T2（removeOrder 命中与未命中 / setLoading 统一模式）/ 空态 /
     * 双主题烟雾。EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstScheduleBoard self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ⓪ W11 getter 钉：findOrder 命中同引用/未命中 null ----
        AstScheduleBoard w11sb = new AstScheduleBoard("W11 排产", "08:00", "10:00");
        WorkOrder w11wo = new WorkOrder("WO-W11-001", "L1", "08:00", 100);
        w11sb.setOrders(w11wo);
        assert w11sb.findOrder("WO-W11-001") == w11wo : "findOrder 命中同引用";
        assert w11sb.findOrder("WO-404") == null : "findOrder 未命中 null";
        threw = false;
        try { w11sb.findOrder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "findOrder(null) 应 IAE";

        // ---- ① 构造与槽位列 IAE ----
        threw = false;
        try { new AstScheduleBoard(null, "早班"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstScheduleBoard(null) 应 IAE";
        threw = false;
        try { new AstScheduleBoard(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空槽位列应 IAE";
        threw = false;
        try { new AstScheduleBoard("t", (String[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 槽位列应 IAE";
        threw = false;
        try { new AstScheduleBoard("t", "早班", " "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "含空白槽位应 IAE";
        threw = false;
        try { new AstScheduleBoard("t", "早班", "早班"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复槽位应 IAE";

        // ---- ② WorkOrder IAE ----
        threw = false;
        try { new WorkOrder(null, "L1", "早班", 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "WorkOrder(null 单号) 应 IAE";
        threw = false;
        try { new WorkOrder("WO-1", " ", "早班", 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "WorkOrder(空白产线) 应 IAE";
        threw = false;
        try { new WorkOrder("WO-1", "L1", null, 10); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "WorkOrder(null 槽位) 应 IAE";
        threw = false;
        try { new WorkOrder("WO-1", "L1", "早班", 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "plannedQty < 1 应 IAE";
        WorkOrder probe = new WorkOrder("WO-1", "L1", "早班", 500).product("XF-300");
        assert probe.getStatus() == OrderStatus.PLANNED && probe.getDoneQty() == 0
                && "XF-300".equals(probe.getProduct()) : "新单默认 PLANNED/0 完成量";

        // ---- ③ setOrders：去重 / null / 槽位校验 / 行派生 / 统计 ----
        AstScheduleBoard board = new AstScheduleBoard("十月上旬 排产", "早班", "中班", "夜班");
        assert board.getOrderCount() == 0 && findDescendant(board.rowsPanel, AstEmpty.class) != null
                : "默认空 + 空态";
        threw = false;
        try { board.setOrders(new WorkOrder("WO-1", "L1", "白班", 10)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "槽位不在面板列内应 IAE";
        threw = false;
        try { board.setOrders(new WorkOrder("WO-1", "L1", "早班", 10), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setOrders 含 null 应 IAE";
        WorkOrder a = new WorkOrder("WO-2601-001", "L1 一号线", "早班", 500).product("XF-300 变速箱");
        WorkOrder b = new WorkOrder("WO-2601-002", "L1 一号线", "中班", 400);
        WorkOrder c = new WorkOrder("WO-2601-003", "L2 二号线", "早班", 300);
        WorkOrder d = new WorkOrder("WO-2601-004", "L2 二号线", "夜班", 200);
        board.setOrders(a, b, c, d, a);
        assert board.getOrderCount() == 4 : "重复实例去重, got " + board.getOrderCount();
        assert board.getLineCount() == 2 : "两产线行（插入序派生）";
        assert board.getCountByStatus(OrderStatus.PLANNED) == 4 : "全 PLANNED";
        assert board.getStatus(a) == OrderStatus.PLANNED && board.getStatus(null) == null
                : "getStatus 口径";
        assert board.getStatus(new WorkOrder("WO-9", "L9", "早班", 1)) == null : "面板外实例 null";

        // ---- ④ 行装配：列头 + 工单卡 + 空槽占位 ----
        // 列头 4 格各一标签；4 工单各 1 状态 tag；L1 夜班 / L2 中班 = 空槽（"—" 占位）
        assert countDescendants(board.rowsPanel, AstTag.class) == 4
                : "四单各一状态 tag, got " + countDescendants(board.rowsPanel, AstTag.class);
        assert countDescendants(board.rowsPanel, AstProgress.class) == 0 : "无 RUNNING 无进度条";
        int dashCells = 0;
        for (JLabel l : collectLabels(board.rowsPanel)) {
            if ("—".equals(l.getText())) dashCells++;
        }
        assert dashCells == 2 : "两空槽占位, got " + dashCells;

        // ---- ⑤ 流转矩阵：合法四路 + 非法拒绝 ----
        final List<String> events = new ArrayList<String>();
        board.setOnOrderChanged(new OrderListener() {
            public void onOrderChanged(WorkOrder o, OrderStatus from, OrderStatus to) {
                events.add(from + "->" + to);
            }
        });
        assert board.start(a) : "PLANNED→RUNNING";
        assert board.updateProgress(a, 180) : "RUNNING 增量汇报";
        assert a.getDoneQty() == 180 : "完成量落位";
        assert board.complete(a) : "RUNNING→DONE";
        assert a.getDoneQty() == 500 : "complete 落满位";
        assert board.delay(b) : "PLANNED→DELAYED";
        assert !board.complete(b) : "DELAYED 须先 resume 才可 complete（语义申报）";
        assert board.resume(b) : "DELAYED→RUNNING";
        assert events.equals(Arrays.asList("PLANNED->RUNNING", "RUNNING->DONE",
                "PLANNED->DELAYED", "DELAYED->RUNNING"))
                : "回调序列, got " + events;
        int eventsBefore = events.size();
        assert !board.start(a) : "DONE 终态 start 拒绝";
        assert !board.complete(a) : "DONE 终态 complete 拒绝";
        assert !board.delay(a) : "DONE 终态 delay 拒绝";
        assert !board.resume(a) : "DONE resume 拒绝";
        assert !board.start(b) : "RUNNING start 拒绝";
        WorkOrder ghost = new WorkOrder("WO-9", "L9", "早班", 1);
        assert !board.start(ghost) && !board.complete(ghost) && !board.delay(ghost)
                && !board.resume(ghost) : "面板外实例全拒绝";
        assert events.size() == eventsBefore : "非法迁移不得回调";
        assert board.getCountByStatus(OrderStatus.DONE) == 1
                && board.getCountByStatus(OrderStatus.RUNNING) == 1
                && board.getCountByStatus(OrderStatus.PLANNED) == 2 : "统计随流转刷新";
        assert board.getOrdersByStatus(OrderStatus.RUNNING).equals(Arrays.asList(b)) : "按态取列表";

        // ---- ⑥ updateProgress：域 IAE + 态拒绝 ----
        threw = false;
        try { board.updateProgress(b, -1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "负完成量应 IAE";
        threw = false;
        try { board.updateProgress(b, 401); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "超计划量应 IAE（planned=400）";
        assert !board.updateProgress(c, 100) : "非 RUNNING 拒绝（PLANNED）";
        assert !board.updateProgress(a, 100) : "非 RUNNING 拒绝（DONE）";
        assert !board.updateProgress(ghost, 1) : "面板外拒绝";
        assert board.updateProgress(b, 400) && b.getDoneQty() == 400 : "满位汇报（RUNNING）";

        // ---- ⑦ 进度条 / 选中 / 点击回调 ----
        assert countDescendants(board.rowsPanel, AstProgress.class) == 1
                : "RUNNING 单恰一进度条, got " + countDescendants(board.rowsPanel, AstProgress.class);
        assert board.getSelected() == null : "默认无选中";
        final List<WorkOrder> clicked = new ArrayList<WorkOrder>();
        board.setOnOrderClicked(new OrderClickListener() {
            public void onOrderClicked(WorkOrder o) { clicked.add(o); }
        });
        board.setSelected(c);
        assert board.getSelected() == c : "程序化选中";
        assert clicked.isEmpty() : "程序化选中不触发点击回调";
        board.setSelected(ghost);
        assert board.getSelected() == null : "面板外实例 = 清除选中（javadoc 口径）";
        board.setSelected(null);
        assert board.getSelected() == null : "null 清除选中";

        // ---- ⑦b W7-T2（2026-11-12）addOrder：追加入板 + 冲突同格竖排（与 setOrders 布局一致）----
        AstScheduleBoard ab = new AstScheduleBoard("增量排产", "早班", "中班");
        WorkOrder s1 = new WorkOrder("WO-A1", "L1", "早班", 100);
        WorkOrder s2 = new WorkOrder("WO-A2", "L1", "中班", 80);
        WorkOrder s3 = new WorkOrder("WO-A3", "L1", "早班", 60);   // 与 s1 同产线同槽位（冲突）
        ab.setOrders(s1, s2);
        assert ab.getOrderCount() == 2 : "前置两单";
        ab.addOrder(s3);
        assert ab.getOrderCount() == 3 : "addOrder 后计数+1, got " + ab.getOrderCount();
        assert ab.getLineCount() == 1 : "同产线不派生新行";
        assert countDescendants(ab.rowsPanel, AstTag.class) == 3
                : "三单各一状态 tag（冲突单同样可见）, got "
                + countDescendants(ab.rowsPanel, AstTag.class);
        // 冲突格内两卡竖排（L1 行第 2 格 = 早班格）：与 setOrders 装配相同数据的布局一致
        java.awt.Container l1Row = (java.awt.Container) ab.rowsPanel.getComponent(1);
        java.awt.Container earlyCell = (java.awt.Container) l1Row.getComponent(1);
        assert earlyCell.getComponentCount() == 2
                : "冲突格应竖排两卡, got " + earlyCell.getComponentCount();
        AstScheduleBoard ref = new AstScheduleBoard("参照", "早班", "中班");
        ref.setOrders(s1, s2, s3);
        java.awt.Container refRow = (java.awt.Container) ref.rowsPanel.getComponent(1);
        assert ((java.awt.Container) refRow.getComponent(1)).getComponentCount()
                == earlyCell.getComponentCount() : "addOrder 冲突布局应与 setOrders 一致";
        assert ((java.awt.Container) l1Row.getComponent(2)).getComponentCount() == 1
                : "非冲突格（中班）应单卡";
        // 单号可见（工单入板）
        boolean sawA1 = false, sawA3 = false;
        for (JLabel l : collectLabels(ab.rowsPanel)) {
            if ("WO-A1".equals(l.getText())) sawA1 = true;
            if ("WO-A3".equals(l.getText())) sawA3 = true;
        }
        assert sawA1 && sawA3 : "两冲突单单号均应可见";
        // 新产线派生行 + 既有选中保持 + 统计刷新
        ab.setSelected(s1);
        ab.addOrder(new WorkOrder("WO-A4", "L2", "早班", 10));
        assert ab.getLineCount() == 2 && ab.getOrderCount() == 4 : "新产线应派生新行";
        assert ab.getSelected() == s1 : "addOrder 不得清除既有选中";
        assert ab.getCountByStatus(OrderStatus.PLANNED) == 4 : "统计随 addOrder 刷新";
        // 重复实例静默丢弃（setOrders 同口径）
        ab.addOrder(s3);
        assert ab.getOrderCount() == 4 : "重复实例应静默丢弃";
        // IAE：null / 槽位不在面板列（与 setOrders 同源）
        threw = false;
        try { ab.addOrder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addOrder(null) 应 IAE";
        threw = false;
        try { ab.addOrder(new WorkOrder("WO-X", "L1", "白班", 1)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "槽位不在面板列内应 IAE";

        // ---- ⑦c W17-T2：removeOrder（命中移除 + 未命中 no-op）+ setLoading（统一模式：
        //      骨架遮罩行区、幂等、退出恢复；加载卡无文字纯骨架——AA 文字对不适用）----
        AstScheduleBoard rb2 = new AstScheduleBoard("移除排产", "早班", "中班");
        WorkOrder r1 = new WorkOrder("WO-R1", "L1", "早班", 100);
        WorkOrder r2 = new WorkOrder("WO-R2", "L1", "中班", 80);
        WorkOrder r3 = new WorkOrder("WO-R3", "L2", "早班", 60);
        rb2.setOrders(r1, r2, r3);
        rb2.setSelected(r2);
        rb2.removeOrder("WO-R2");
        assert rb2.getOrderCount() == 2 && rb2.findOrder("WO-R2") == null
                : "removeOrder 命中应移除, got " + rb2.getOrderCount();
        assert rb2.getSelected() == null : "移除选中单应清除选中（setOrders 口径）";
        assert countDescendants(rb2.rowsPanel, AstTag.class) == 2
                : "行区随移除重建, got " + countDescendants(rb2.rowsPanel, AstTag.class);
        assert rb2.getCountByStatus(OrderStatus.PLANNED) == 2 : "统计头随移除刷新";
        rb2.setSelected(r1);
        rb2.removeOrder("WO-404");
        assert rb2.getOrderCount() == 2 && rb2.getSelected() == r1
                : "未命中应 no-op（计数与选中均不动）";
        threw = false;
        try { rb2.removeOrder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "removeOrder(null) 应 IAE（findOrder 同源守卫）";
        javax.swing.JFrame t2f = new javax.swing.JFrame("ScheduleBoard W17T2 SC");
        t2f.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        t2f.getContentPane().setLayout(new java.awt.BorderLayout());
        t2f.getContentPane().add(rb2, java.awt.BorderLayout.CENTER);
        t2f.setSize(460, 360);
        t2f.setVisible(true);
        t2f.validate();
        AstSkeleton t2sk = findDescendant(rb2, AstSkeleton.class);
        assert t2sk != null : "加载卡应常驻骨架树";
        // 可见性判据取二态卡（CardLayout 切换动的是直接子件标志；MasterDetail ㉕ 同款口径）
        java.awt.Component t2Content = rb2.dataZone.getComponent(0);
        java.awt.Component t2Loading = rb2.dataZone.getComponent(1);
        assert !t2Loading.isVisible() && t2Content.isVisible() : "默认行区卡可见、加载卡不可见";
        rb2.setLoading(true);
        assert t2Loading.isVisible() : "setLoading(true) 应切骨架遮罩卡";
        assert !t2Content.isVisible() : "加载态行区卡应隐藏";
        rb2.setLoading(true);
        assert t2Loading.isVisible() && !t2Content.isVisible() : "重复 setLoading(true) 应幂等";
        rb2.setLoading(false);
        assert !t2Loading.isVisible() && t2Content.isVisible() : "退出加载态行区应恢复";
        // W18-T5 loadingCard vgap 主题化钉：硬编码 24 清偿为 theme().getSpaceMd()（对齐
        // AstCrudPage 同款加载卡 :215——间隔随主题规格而非写死像素）
        java.awt.FlowLayout t3Fl = (java.awt.FlowLayout) rb2.loadingSkeleton.getParent().getLayout();
        assert t3Fl.getVgap() == theme().getSpaceMd()
                : "loadingCard vgap 应随主题 spaceMd（对齐 CrudPage 同款卡）, got " + t3Fl.getVgap();
        t2f.dispose();

        // ---- ⑧ 空态 + 双主题烟雾 ----
        board.setOrders();
        assert board.getOrderCount() == 0 && findDescendant(board.rowsPanel, AstEmpty.class) != null
                : "清空后空态";
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstScheduleBoard smoke = new AstScheduleBoard("烟雾", "早班", "中班");
                smoke.setOrders(
                        new WorkOrder("WO-S1", "L1", "早班", 100).product("P1"),
                        new WorkOrder("WO-S2", "L1", "中班", 50));
                smoke.start(smoke.getOrdersByStatus(OrderStatus.PLANNED).get(0));
                // W18-T1 清偿钉：摘要/列头/行负载/空槽 fallback/DONE 单号/产品数量行墨色
                // （textSecondary light 卡面 3.08 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "scheduleboard 次级文字墨色", 4.5f);
                smoke.setSize(420, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        420, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /** 自检辅助：收集子孙标签。 */
    private static void collectLabels(Component c, List<JLabel> out) {
        if (c instanceof JLabel) out.add((JLabel) c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                collectLabels(child, out);
            }
        }
    }

    /** 自检辅助：收集子孙标签（入口）。 */
    private static List<JLabel> collectLabels(Component c) {
        List<JLabel> out = new ArrayList<JLabel>();
        collectLabels(c, out);
        return out;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstScheduleBoard host = new AstScheduleBoard("自检", "早班");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（含进度动画通道 + EDT）显式退出——库内既定口径
    }
}
