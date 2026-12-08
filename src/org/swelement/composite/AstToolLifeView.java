package org.swelement.composite;

import org.swelement.core.AstLog;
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
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * 刀具寿命视图（新场景，批四十九）——数控加工刀具的寿命追踪面板：统计头（四状态计数）+
 * 刀具行（状态 tag + 编号/名称/工位 + 累计/寿命分钟 + 寿命比进度条 + 行内换刀钮）+
 * 换刀流转（retire → REPLACED，回调）。View 词表内——与 {@link AstDeviceMonitorView} 同族，
 * 视角互补：监控看设备状态、刀具寿命看消耗件额度。
 * <p>
 * <b>状态派生</b>：寿命比 = 累计/寿命额度——≥ 100% → EXPIRED（到期）；≥ 80% → WARNING
 * （临期）；否则 ACTIVE（在用）；`replace` 流转后 REPLACED（已换，终态——同型号新刀
 * 以新 ToolItem 实例入列，历史刀留列供追溯）。
 * <p>
 * 用法：
 * <pre>
 *   AstToolLifeView view = new AstToolLifeView("一号车间 刀具寿命");
 *   view.setTools(
 *           new AstToolLifeView.ToolItem("T01", "φ12 立铣刀").station("CNC-01")
 *                   .usage(460, 500),
 *           new AstToolLifeView.ToolItem("T02", "φ8 钻头").station("CNC-02")
 *                   .usage(120, 600));
 *   view.setOnReplaced(new AstToolLifeView.ToolListener() {
 *       public void onReplaced(ToolItem tool) { dao.recordToolChange(tool.getCode()); }
 *   });
 *   view.replace(firstTool);   // ACTIVE/WARNING/EXPIRED → REPLACED（回调）
 * </pre>
 * <p>
 * <b>色档</b>——状态：ACTIVE=INFO / WARNING=WARNING / EXPIRED=DANGER / REPLACED=SUCCESS；
 * 进度条颜色随状态（AstProgress 无着色 API——进度条上方状态 tag 承担色彩语义，条恒
 * primary 填充）。
 * <p>
 * <b>边界申报（V1）</b>：寿命分钟由业务汇报（`usage` 全量写入——增量口径 newUsed ≥ 旧值
 * 或 IAE，防倒退）；无自动加工时长累计（机床数据采集归业务）；行内仅换刀钮（寿命调整/
 * 报废原因不做）。
 * <p>
 * <b>W17-T5 增补</b>：行增量口 {@link #addTool}（{@link #setTools} 全量替换外——本件
 * 纯手动数据无 loader 通道，无 loader 模式互斥问题）；按编号查找 {@link #findTool}；
 * 行点击公开回调 {@link #setOnToolClicked}（负载含 Swing 派发 {@link MouseEvent} 原对象，
 * 异常留痕不外炸）；换刀前置守卫 {@link #setReplaceGuard}（false 阻断——状态不变、
 * 回调不发，抛异常按拒处理 fail-closed）；<b>只读统一模式 {@link #setReadOnly}
 * （composite 域首例）</b>：readOnly 态替换/用量更新写路全拒、行内换刀钮禁用，只读
 * 展示正常——数据装配通道（setTools/addTool）作为预灌口不拒（ChecklistCard loadResults
 * 同口径）；本件无既有单向锁，readOnly 与「REPLACED 终态不可变」并存（两口径始终同时
 * 成立，恢复可写需显式 {@code setReadOnly(false)}）；加载态 {@link #setLoading}（统一
 * 模式：行区切 {@link AstSkeleton} 骨架卡，统计头不遮）。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstToolLifeView extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstToolLifeView.class);

    /** 刀具状态（REPLACED 终态）。 */
    public enum ToolStatus { ACTIVE, WARNING, EXPIRED, REPLACED }

    /** 刀具 schema（链式；状态由寿命比派生或 replace 流转）。 */
    public static final class ToolItem {
        /** 刀具编号（必填）。 */
        private final String code;
        /** 名称（可空）。 */
        private String name;
        /** 装机工位（可空）。 */
        private String station;
        /** 累计加工分钟。 */
        private int usedMinutes;
        /** 寿命额度分钟。 */
        private int lifeMinutes;
        /** 状态（面板管理）。 */
        private ToolStatus status = ToolStatus.ACTIVE;

        /**
         * 构造刀具（初始累计 0）。
         *
         * @param code   编号，null/空白抛 IllegalArgumentException
         * @param name   名称，可 null
         * @param lifeMinutes 寿命额度（分钟），&lt; 1 抛 IllegalArgumentException
         */
        public ToolItem(String code, String name, int lifeMinutes) {
            this(code, name, 0, lifeMinutes);
        }

        /**
         * 构造刀具（全量用量）。
         *
         * @param code   编号，null/空白抛 IllegalArgumentException
         * @param name   名称，可 null
         * @param usedMinutes 累计加工分钟，&lt; 0 或 &gt; 寿命额度 ×2 抛 IllegalArgumentException（×2 = 溢出防护，超寿命运转由业务申报）
         * @param lifeMinutes 寿命额度（分钟），&lt; 1 抛 IllegalArgumentException
         */
        public ToolItem(String code, String name, int usedMinutes, int lifeMinutes) {
            if (code == null || code.trim().isEmpty()) {
                throw new IllegalArgumentException("code must not be null or empty");
            }
            if (lifeMinutes < 1) {
                throw new IllegalArgumentException("lifeMinutes must be >= 1, got " + lifeMinutes);
            }
            if (usedMinutes < 0 || usedMinutes > lifeMinutes * 2) {
                throw new IllegalArgumentException("usedMinutes must be 0.." + (lifeMinutes * 2)
                        + ", got " + usedMinutes);
            }
            this.code = code;
            this.name = name;
            this.lifeMinutes = lifeMinutes;
            this.usedMinutes = usedMinutes;
            this.status = deriveStatus();
        }

        /** 寿命比派生状态。 */
        private ToolStatus deriveStatus() {
            double ratio = (double) usedMinutes / lifeMinutes;
            if (ratio >= 1.0) return ToolStatus.EXPIRED;
            if (ratio >= 0.8) return ToolStatus.WARNING;
            return ToolStatus.ACTIVE;
        }

        /** @return 编号 */
        public String getCode() { return code; }
        /** @return 名称（null = 未设） */
        public String getName() { return name; }
        /** @return 工位（null = 未设） */
        public String getStation() { return station; }
        /** @return 累计分钟 */
        public int getUsedMinutes() { return usedMinutes; }
        /** @return 寿命额度分钟 */
        public int getLifeMinutes() { return lifeMinutes; }
        /** @return 寿命比 [0, 2] */
        public double getLifeRatio() { return (double) usedMinutes / lifeMinutes; }
        /** @return 状态 */
        public ToolStatus getStatus() { return status; }

        /** 设名称（链式）。 */
        public ToolItem name(String n) { this.name = n; return this; }
        /** 设工位（链式）。 */
        public ToolItem station(String s) { this.station = s; return this; }
        /** 设全量用量（链式；域校验同构造；REPLACED 拒绝）。 */
        public ToolItem usage(int used, int life) {
            if (status == ToolStatus.REPLACED) {
                throw new IllegalArgumentException("replaced tool is immutable: " + code);
            }
            if (life < 1) throw new IllegalArgumentException("lifeMinutes must be >= 1, got " + life);
            if (used < 0 || used > life * 2) {
                throw new IllegalArgumentException("usedMinutes must be 0.." + (life * 2)
                        + ", got " + used);
            }
            this.lifeMinutes = life;
            this.usedMinutes = used;
            this.status = deriveStatus();
            return this;
        }
    }

    /** 换刀回调。 */
    public interface ToolListener {
        /**
         * 刀具已换（status 已是 REPLACED）。
         *
         * @param tool 刀具
         */
        void onReplaced(ToolItem tool);
    }

    /** 行区二态卡名：行内容（滚动）。 */
    private static final String CARD_ROWS = "rows";
    /** 行区二态卡名：加载骨架。 */
    private static final String CARD_LOADING = "loading";

    /** 卡壳。 */
    private final AstCard card;
    /** 统计头。 */
    private final JLabel summaryLabel = new JLabel();
    /** 行宿主。 */
    private final JPanel rowsPanel = new JPanel();
    /** 行区二态卡：rows(滚动行区) / loading(骨架)（W17-T5 统一加载态）。 */
    private final JPanel rowsZone = new JPanel();
    /** 行区滚动宿主（loading 互斥卡；自检可见性探针）。 */
    private final JScrollPane rowsScroll;
    /** 加载骨架（LIST 型三行；动画仅加载期间运行——零空闲时钟）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
    /** 加载骨架卡（rowsZone 二态之一）。 */
    private final JPanel loadingCard;
    /** 加载态（W17-T5 统一模式；纯手动开关）。 */
    private boolean loading;
    /** 只读态（W17-T5 统一模式首落本域：替换/用量写路拒，预灌通道不拒）。 */
    private boolean readOnly;
    /** 刀具列表。 */
    private final List<ToolItem> tools = new ArrayList<ToolItem>();
    /** 换刀回调。 */
    private ToolListener onReplaced;
    /** 换刀前置守卫（null = 不拦截；抛异常按拒处理 fail-closed）。 */
    private Predicate<ToolItem> replaceGuard;
    /** 行点击回调（null = 未配）。 */
    private BiConsumer<ToolItem, MouseEvent> onToolClick;

    /**
     * 构造刀具寿命视图。
     *
     * @param title 卡标题，null/空白抛 IllegalArgumentException
     */
    public AstToolLifeView(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw failConstruction("title must not be null or empty");
        }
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
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        JPanel loadingHost = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 24));
        loadingHost.setOpaque(false);
        loadingHost.add(loadingSkeleton);
        this.loadingCard = loadingHost;
        this.rowsScroll = sp;
        rowsZone.setLayout(new CardLayout());
        rowsZone.setOpaque(false);
        rowsZone.add(sp, CARD_ROWS);
        rowsZone.add(loadingHost, CARD_LOADING);
        body.add(rowsZone, BorderLayout.CENTER);
        card.setContent(body);
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        syncSummary();
        renderRows();
    }

    // ==================== 数据 ====================

    /**
     * 全量写入刀具（身份去重——重复实例静默丢弃，AndonBoard 同口径）。
     *
     * @param newTools 刀具（可空数组）；null 数组 / 含 null 元素抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstToolLifeView setTools(ToolItem... newTools) {
        if (newTools == null) throw new IllegalArgumentException("tools must not be null");
        java.util.Set<ToolItem> unique = new java.util.LinkedHashSet<ToolItem>();
        for (ToolItem t : newTools) {
            if (t == null) throw new IllegalArgumentException("tool must not be null");
            unique.add(t);
        }
        tools.clear();
        tools.addAll(unique);
        syncSummary();
        renderRows();
        return this;
    }

    /** @return 刀具总数 */
    public int getToolCount() { return tools.size(); }

    /**
     * 刀具全量快照（W11 getters；装配序）。防御性副本——外部修改返回列表不影响内部装配。
     *
     * @return 刀具列表快照
     */
    public List<ToolItem> getTools() { return new ArrayList<ToolItem>(tools); }

    /**
     * 单刀增量口（W17-T5，{@link #setTools} 全量替换外）：尾部追加一把刀 + 统计头刷新 +
     * 行区重建（装配序 = setTools 装配后的尾插序）。<b>身份去重</b>——已在面板内的实例
     * 静默丢弃 no-op（setTools/AndonBoard 同口径，身份语义冲突防双计）。只读态<b>不拒</b>
     * ——数据装配通道作为预灌口（只读展示卡的历史刀回灌正是只读模式的主要用途，
     * ChecklistCard loadResults 同口径）。
     * <p>
     * <b>与 loader 模式共存语义（写死）</b>：本件为纯手动数据组件（无 loader/实时通道），
     * 无 AstMasterDetailView/AstRecordList 增量口的 loader 模式 IllegalStateException 互斥
     * 问题（T1/T4 先例的「页内切片直改将被翻页回填覆写」不适用——本件数据全量在档）。
     *
     * @param t 刀具（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null
     */
    public AstToolLifeView addTool(ToolItem t) {
        if (t == null) throw new IllegalArgumentException("tool must not be null");
        if (tools.contains(t)) return this;     // 身份去重（setTools 去重同口径）
        tools.add(t);
        syncSummary();
        renderRows();
        return this;
    }

    /**
     * 按刀具编号查刀（W17-T5；装配序首个命中）。
     *
     * @param code 刀具编号，null 抛 IllegalArgumentException（ScheduleBoard findOrder 同源守卫）
     * @return 命中刀具（原引用）；未命中返回 null
     * @throws IllegalArgumentException code 为 null
     */
    public ToolItem findTool(String code) {
        if (code == null) throw new IllegalArgumentException("code must not be null");
        for (ToolItem t : tools) {
            if (code.equals(t.getCode())) return t;
        }
        return null;
    }

    /**
     * 按状态过滤的刀具快照（W11 getters；装配序保持）。
     *
     * @param s 状态，null 抛 IllegalArgumentException（{@link #getCountByStatus} 同口径）
     * @return 命中刀具列表快照
     */
    public List<ToolItem> getToolsByStatus(ToolStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        List<ToolItem> out = new ArrayList<ToolItem>();
        for (ToolItem t : tools) if (t.status == s) out.add(t);
        return out;
    }

    /**
     * 按状态计数。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return 该状态刀具数
     */
    public int getCountByStatus(ToolStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        int n = 0;
        for (ToolItem t : tools) if (t.status == s) n++;
        return n;
    }

    /**
     * 指定刀具状态（面板外实例返回 null）。
     *
     * @param t 刀具
     * @return 状态；面板外 / null 入参返回 null
     */
    public ToolStatus getStatus(ToolItem t) {
        if (t == null || !tools.contains(t)) return null;
        return t.status;
    }

    /**
     * 换刀（ACTIVE/WARNING/EXPIRED → REPLACED）。W17-T5 起流转前置两级拦截：
     * <b>只读拒</b>——{@link #setReadOnly(boolean)} 态直接 false（状态不变、回调不发）；
     * <b>业务守卫</b>——{@link #setReplaceGuard} 已配置时收待流转刀具，false 阻断
     * （状态不变、回调不发），守卫抛 RuntimeException 按拒处理并 AstLog 留痕
     * （fail-closed，AstDescCard onBeforeSave 先例）。null 守卫 = 不拦截。
     *
     * @param t 刀具
     * @return true 流转成功（回调已触发）；面板外 / 已换 / 只读 / 守卫拒返回 false
     */
    public boolean replace(ToolItem t) {
        if (t == null || !tools.contains(t) || t.status == ToolStatus.REPLACED) return false;
        if (readOnly) return false;                  // W17-T5 readOnly 统一模式：流转写路拒
        Predicate<ToolItem> g = replaceGuard;
        if (g != null) {
            boolean allow;
            try {
                allow = g.test(t);
            } catch (RuntimeException ex) {
                LOG.warn("replaceGuard threw: " + ex);
                allow = false;                       // fail-closed（AstDescCard onBeforeSave 先例）
            }
            if (!allow) return false;                // 前置拦截——false 阻断，状态不变、回调不发
        }
        t.status = ToolStatus.REPLACED;
        syncSummary();
        renderRows();
        if (onReplaced != null) onReplaced.onReplaced(t);
        return true;
    }

    /**
     * 设换刀回调（null 清除）。
     *
     * @param l 回调
     */
    public void setOnReplaced(ToolListener l) {
        this.onReplaced = l;
    }

    /**
     * 设换刀前置守卫（W17-T5，null 清除 = 不拦截）：{@link #replace} 流转前收待流转
     * 刀具，返回 false 阻断（状态不变、统计不变、{@link ToolListener} 回调不发）；
     * 守卫抛 RuntimeException 按拒处理并 AstLog 留痕（fail-closed——不可疑存脏流转）。
     * 与只读态的先后（写死）：readOnly 先拒（更强），守卫仅在可写态被咨询。
     *
     * @param guard 守卫谓词（null = 清除，不拦截）
     */
    public void setReplaceGuard(Predicate<ToolItem> guard) {
        this.replaceGuard = guard;
    }

    /**
     * 设刀具行点击公开回调（W17-T5，内部行 MouseListener 既有形态转公开；null 清除）：
     * 整行可点（含 REPLACED 历史刀行——追溯视角）。负载为
     * <b>(在档 {@link ToolItem} 规范引用, Swing 派发 {@link MouseEvent} 原对象)</b>：
     * tool 非拷贝（业务以引用同一性对位在档刀具）；事件对象为 Swing 派发对象，消费方
     * <b>不得复用或改写</b>。回调异常经 AstLog 留痕不外抛（渲染状态不受扰，
     * AstRecordList notifyRecordClick 同款口径）。
     *
     * @param cb 点击回调（null = 清除）
     */
    public void setOnToolClicked(BiConsumer<ToolItem, MouseEvent> cb) {
        this.onToolClick = cb;
    }

    /**
     * 只读模式（W17-T5 统一模式，<b>composite 域首例</b>——ui 域 AstRate :298 拒改语义
     * 同源落本域）：开启后<b>写路全拒</b>——{@link #replace} 流转、
     * {@link #updateUsage} 用量更新一概 false（状态不变、统计不变、回调不发），行内
     * 换刀钮禁用（只读展示不隐藏——行渲染照常）；<b>数据装配通道不拒</b>——
     * {@link #setTools}/{@link #addTool} 预灌口照常（历史刀回灌正是只读模式的主要用途，
     * ChecklistCard loadResults 同口径）。
     * <p>
     * <b>与既有锁的调和（写死）</b>：本件无 submitted 类单向锁，readOnly 与「REPLACED
     * 终态不可变」并存——两口径始终同时成立（REPLACED 刀具在只读内外都不可再流转/
     * 回写）；重灌新数据（setTools）后 readOnly 仍持续，恢复可写需显式
     * {@code setReadOnly(false)}。幂等（同态重复设置不动作）。只读态不新增灰字文案
     * （禁用钮渲染走 AstButton 既有 AA 自检口径）。
     *
     * @param ro true 设为只读
     */
    public void setReadOnly(boolean ro) {
        if (this.readOnly == ro) return;
        this.readOnly = ro;
        renderRows();   // 行内换刀钮可用性随只读态收敛
    }

    // ==================== 加载态（W17-T5 统一模式） ====================

    /**
     * 加载态开关（统一模式，AstRecordList :546/AstSectionCard :400 先例形态）：true 行区
     * 切 LIST 型 {@link AstSkeleton} 骨架卡（统计头不遮——AstScheduleBoard 同口径：统计头
     * 与行区同源刷新，遮卡不遮头）；骨架动画仅加载期间运行（零空闲时钟）；幂等（同态
     * 重复设置不动作）。<b>本件无 loader 通道</b>——加载态为纯手动开关：即设即生效、
     * 需显式 {@code setLoading(false)} 退出。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        ((CardLayout) rowsZone.getLayout()).show(rowsZone, b ? CARD_LOADING : CARD_ROWS);
        revalidate();
        repaint();
    }

    /** @return 当前是否处于加载态 */
    public boolean isLoading() { return loading; }

    /** 行点击回调通知（W17-T5）：负载为 (在档刀具引用, Swing 派发原事件对象)；回调异常
     *  AstLog 留痕不外抛（渲染状态不受扰，AstRecordList notifyRecordClick 同口径）。 */
    private void notifyToolClick(ToolItem t, MouseEvent e) {
        BiConsumer<ToolItem, MouseEvent> cb = onToolClick;
        if (cb == null) return;
        try {
            cb.accept(t, e);
        } catch (RuntimeException ex) {
            LOG.warn("onToolClick listener threw: " + ex);
        }
    }

    /**
     * 单刀增量用量更新（W7 批次 B·实时数据流）：模型经 {@link ToolItem#usage} 全量域校验
     * （REPLACED 不可变 / 域 0..寿命×2）+ 增量防倒退（used &lt; 当前累计 → IAE，类注释
     * 申报口径）→ 视图刷新（{@link #setTools} 同款 syncSummary+renderRows 路径——统计头、
     * 行内分钟文案、寿命比进度条与状态 tag 随寿命比重新派生）。W17-T5：只读态拒改
     * （{@link #setReadOnly}——写路静默 false，不做域校验）。
     *
     * @param t    刀具（面板内实例）
     * @param used 新累计加工分钟
     * @return true 更新成功；面板外 / null 入参 / 只读态 no-op false
     * @throws IllegalArgumentException used 倒退、超域（&gt; 寿命×2）或刀具已换（消息附值）
     */
    public boolean updateUsage(ToolItem t, int used) {
        if (t == null || !tools.contains(t)) return false;
        if (readOnly) return false;           // W17-T5 readOnly 统一模式：用量写路拒（静默 false）
        if (used < t.getUsedMinutes()) {
            throw new IllegalArgumentException("usage must not regress: " + t.getCode()
                    + " used " + used + " < current " + t.getUsedMinutes());
        }
        t.usage(used, t.getLifeMinutes()); // 域校验 + 状态重派生（REPLACED 拒绝）
        syncSummary();
        renderRows();
        return true;
    }

    /** 语言切换：统计头与行区按新语言重建（批二十四口径）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        syncSummary();
        renderRows();
    }

    /** 统计头刷新。 */
    private void syncSummary() {
        summaryLabel.setText(AstMessages.getFmt("toollife.summary",
                tools.size(),
                getCountByStatus(ToolStatus.ACTIVE),
                getCountByStatus(ToolStatus.WARNING),
                getCountByStatus(ToolStatus.EXPIRED),
                getCountByStatus(ToolStatus.REPLACED)));
    }

    // ==================== 渲染 ====================

    /** 行区重建（空态）。 */
    private void renderRows() {
        rowsPanel.removeAll();
        if (tools.isEmpty()) {
            rowsPanel.add(new AstEmpty());
        } else {
            for (ToolItem t : tools) {
                rowsPanel.add(buildRow(t));
            }
        }
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    /** 单刀行：[状态 tag] 编号(名称·工位) ··· 分钟 · [寿命条 + 换刀钮]。整行挂点击
     *  MouseListener（W17-T5 setOnToolClicked 通道——含 REPLACED 行，追溯视角）。 */
    private JComponent buildRow(final ToolItem t) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { notifyToolClick(t, e); }
        });
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        head.setOpaque(false);
        head.add(new AstTag(statusText(t.status), statusTagType(t.status), false));
        JLabel code = new JLabel(t.code + (t.name == null || t.name.isEmpty() ? "" : " " + t.name)
                + (t.station == null || t.station.isEmpty() ? "" : " · " + t.station));
        code.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        // W18-T1 清偿：REPLACED 刀编码的淡化语义层级改由 textRegular 承担（textSecondary
        // 在 light 卡面 3.08 不达 AA 禁用；清偿优先于淡化美学——AA 最高规则，HandoverLog
        // 先例已接受的同款取舍；REPLACED 与在役行的区分仍由状态 tag + 行尾按钮有无保持）
        code.setForeground(t.status == ToolStatus.REPLACED
                ? theme().getTextRegular() : theme().getTextPrimary());
        head.add(code);
        row.add(head, BorderLayout.CENTER);
        JPanel tail = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tail.setOpaque(false);
        tail.add(infoLabel(AstMessages.getFmt("toollife.minutes", t.usedMinutes, t.lifeMinutes)));
        AstProgress bar = new AstProgress((int) Math.min(100,
                Math.round(t.getLifeRatio() * 100)));
        bar.setShowText(false);
        bar.setPreferredSize(new java.awt.Dimension(120, 10));
        tail.add(bar);
        if (t.status != ToolStatus.REPLACED) {
            org.swelement.ui.AstButton btn = new org.swelement.ui.AstButton(
                    AstMessages.get("toollife.btn-replace"),
                    org.swelement.ui.AstButton.Type.DEFAULT, true);
            btn.setTextStyle(true);
            btn.setEnabled(!readOnly);   // W17-T5：只读态行内换刀钮禁用（只读展示不隐藏）
            btn.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { replace(t); }
            });
            tail.add(btn);
        }
        row.add(tail, BorderLayout.EAST);
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        return row;
    }

    /** 次要信息标签。 */
    private JLabel infoLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        l.setForeground(theme().getTextRegular());
        return l;
    }

    /** 状态名（i18n）。 */
    private static String statusText(ToolStatus s) {
        switch (s) {
            case WARNING: return AstMessages.get("toollife.status.warning");
            case EXPIRED: return AstMessages.get("toollife.status.expired");
            case REPLACED: return AstMessages.get("toollife.status.replaced");
            case ACTIVE:
            default: return AstMessages.get("toollife.status.active");
        }
    }

    /** 状态→tag 色档。 */
    private static AstTag.Type statusTagType(ToolStatus s) {
        switch (s) {
            case WARNING: return AstTag.Type.WARNING;
            case EXPIRED: return AstTag.Type.DANGER;
            case REPLACED: return AstTag.Type.SUCCESS;
            case ACTIVE:
            default: return AstTag.Type.INFO;
        }
    }

    // ==================== 自检 ====================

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

    /** 自检辅助：按容器子序收集指定类子孙（行序视图断言用）。 */
    private static <T extends Component> void collectDescendants(Component c, Class<T> type,
                                                                 java.util.List<T> out) {
        if (type.isInstance(c)) out.add(type.cast(c));
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                collectDescendants(child, type, out);
            }
        }
    }

    /**
     * 自检（批四十九）：ToolItem IAE 家族 / 状态派生三档（79.9% ACTIVE、80% WARNING、
     * 100% EXPIRED）/ setTools 去重 / 统计计数 / usage 增量域与已换拒绝 / replace 流转
     * + 回调 + 终态拒 + 行内钮显隐 / 空态 / 双主题烟雾。EDT 岛。W17-T5：addTool 增量
     * 去重 / findTool 命中与守卫 / setOnToolClicked dispatchEvent 直派与异常留痕 /
     * setReplaceGuard 阻断·放行·fail-closed / setReadOnly 写路拒·预灌不拒·行内钮禁用 /
     * setLoading 骨架卡统一模式。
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
        System.out.println("AstToolLifeView self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ⓪ W11 getters 钉：getTools/getToolsByStatus 读回（防御性快照） ----
        ToolItem w11a = new ToolItem("W11-T01", "W11-铣刀", 100);
        ToolItem w11b = new ToolItem("W11-T02", "W11-钻头", 200);
        AstToolLifeView w11tv = new AstToolLifeView("W11 刀具寿命");
        w11tv.setTools(w11a, w11b);
        assert w11tv.getTools().size() == 2 && w11tv.getTools().get(0) == w11a
                && w11tv.getTools().get(1) == w11b : "getTools 读回（装配序同引用）";
        w11tv.getTools().clear();
        assert w11tv.getToolCount() == 2 : "getTools 防御性快照";
        assert w11tv.getToolsByStatus(ToolStatus.ACTIVE).size() == 2 : "新刀默认 ACTIVE 全量";
        assert w11tv.getToolsByStatus(ToolStatus.REPLACED).isEmpty() : "无 REPLACED 刀";
        w11tv.getToolsByStatus(ToolStatus.ACTIVE).clear();
        assert w11tv.getToolCount() == 2 : "getToolsByStatus 防御性快照";
        threw = false;
        try { w11tv.getToolsByStatus(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "getToolsByStatus(null) 应 IAE（getCountByStatus 同口径）";

        // ---- ① ToolItem IAE + 状态派生 ----
        threw = false;
        try { new ToolItem(null, "n", 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 编号应 IAE";
        threw = false;
        try { new ToolItem(" ", "n", 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白编号应 IAE";
        threw = false;
        try { new ToolItem("T01", "n", 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "寿命 < 1 应 IAE";
        threw = false;
        try { new ToolItem("T01", "n", -5, 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "负累计应 IAE";
        threw = false;
        try { new ToolItem("T01", "n", 201, 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "累计超寿命×2 应 IAE";
        ToolItem probe = new ToolItem("T01", "φ12 立铣刀", 799, 1000).station("CNC-01");
        assert probe.getStatus() == ToolStatus.ACTIVE : "79.9% → ACTIVE";
        probe.usage(800, 1000);
        assert probe.getStatus() == ToolStatus.WARNING : "80% → WARNING";
        probe.usage(1000, 1000);
        assert probe.getStatus() == ToolStatus.EXPIRED : "100% → EXPIRED";
        assert probe.getLifeRatio() == 1.0 : "寿命比";
        threw = false;
        try { probe.usage(2001, 1000); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "usage 超域应 IAE";

        // ---- ② setTools + 统计 ----
        AstToolLifeView view = new AstToolLifeView("一号车间 刀具寿命");
        assert view.getToolCount() == 0 && findDescendant(view.rowsPanel, AstEmpty.class) != null
                : "默认空 + 空态";
        threw = false;
        try { view.setTools(new ToolItem("T01", null, 100), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTools 含 null 应 IAE";
        ToolItem a = new ToolItem("T01", "φ12 立铣刀", 460, 500).station("CNC-01");   // 92% WARNING
        ToolItem b = new ToolItem("T02", "φ8 钻头", 120, 600).station("CNC-02");      // 20% ACTIVE
        ToolItem c = new ToolItem("T03", "φ10 铰刀", 300, 300).station("CNC-01");     // 100% EXPIRED
        view.setTools(a, b, c, a);
        assert view.getToolCount() == 3 : "重复实例去重";
        assert view.getCountByStatus(ToolStatus.ACTIVE) == 1
                && view.getCountByStatus(ToolStatus.WARNING) == 1
                && view.getCountByStatus(ToolStatus.EXPIRED) == 1 : "统计计数";
        assert view.getStatus(a) == ToolStatus.WARNING && view.getStatus(null) == null : "getStatus";
        assert view.getStatus(new ToolItem("T9", null, 100)) == null : "面板外实例 null";
        threw = false;
        try { view.getCountByStatus(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 状态应 IAE";

        // ---- ③ replace 流转 + 回调 + 终态拒 + 钮显隐 ----
        final List<String> events = new ArrayList<String>();
        view.setOnReplaced(new ToolListener() {
            public void onReplaced(ToolItem tool) { events.add(tool.getCode()); }
        });
        int btnsBefore = countDescendants(view.rowsPanel, org.swelement.ui.AstButton.class);
        assert btnsBefore == 3 : "三未换行各一换刀钮, got " + btnsBefore;
        assert view.replace(c) : "EXPIRED → REPLACED";
        assert c.getStatus() == ToolStatus.REPLACED : "终态落位";
        assert events.equals(Arrays.asList("T03")) : "回调序列, got " + events;
        assert !view.replace(c) : "已换再换应拒";
        assert !view.replace(new ToolItem("T9", null, 100)) : "面板外应拒";
        assert view.replace(a) && view.replace(b) : "其余两刀流转";
        assert events.equals(Arrays.asList("T03", "T01", "T02")) : "回调累序";
        assert countDescendants(view.rowsPanel, org.swelement.ui.AstButton.class) == 0
                : "全换后无钮";
        threw = false;
        try { a.usage(100, 500); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "已换刀具不可变（usage IAE）";
        assert view.getCountByStatus(ToolStatus.REPLACED) == 3 : "已换计数";

        // ---- ③b 增量口（W7 批次 B·实时数据流）：updateUsage 单刀用量更新 + 状态迁移
        //      getCountByStatus 同步 + 视图行刷新（寿命比进度条随新用量重建） ----
        AstToolLifeView uv = new AstToolLifeView("增量");
        ToolItem ua = new ToolItem("U01", "钻头", 399, 500);   // 79.8% ACTIVE
        ToolItem ub2 = new ToolItem("U02", "铰刀", 100, 500);  // 20% ACTIVE
        uv.setTools(ua, ub2);
        java.util.List<AstProgress> bars0 = new ArrayList<AstProgress>();
        collectDescendants(uv.rowsPanel, AstProgress.class, bars0);
        assert bars0.size() == 2 && bars0.get(0).getValue() == 80
                : "前置：ua 行寿命条应为 80%, got " + bars0.get(0).getValue();
        assert uv.getCountByStatus(ToolStatus.ACTIVE) == 2 : "前置：两刀均 ACTIVE";
        assert uv.updateUsage(ua, 450) : "面板内刀具应更新成功";   // → 90% WARNING
        assert ua.getUsedMinutes() == 450 : "模型 used 应更新";
        assert ua.getStatus() == ToolStatus.WARNING : "状态应随寿命比重新派生为 WARNING";
        assert uv.getCountByStatus(ToolStatus.ACTIVE) == 1
                && uv.getCountByStatus(ToolStatus.WARNING) == 1
                : "getCountByStatus 应与模型/视图同步";
        java.util.List<AstProgress> bars1 = new ArrayList<AstProgress>();
        collectDescendants(uv.rowsPanel, AstProgress.class, bars1);
        assert bars1.size() == 2 : "两刀行各一条寿命条";
        assert bars1.get(0).getValue() == 90
                : "ua 行寿命条应刷新为 90%（视图刷新）, got " + bars1.get(0).getValue();
        assert bars1.get(1).getValue() == 20 : "ub2 行寿命条应保持 20%";
        // 倒退 IAE（防倒退申报）/ 越域 IAE（域校验同 usage）/ 面板外·null no-op false
        threw = false;
        try { uv.updateUsage(ua, 400); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "used 倒退应 IAE（防倒退申报）";
        threw = false;
        try { uv.updateUsage(ua, 1001); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "used 超寿命×2 应 IAE（域校验同 usage）";
        assert !uv.updateUsage(new ToolItem("U9", null, 100), 10) : "面板外刀具应 no-op false";
        assert !uv.updateUsage(null, 10) : "null 刀具应 no-op false";
        // 已换刀具 IAE（REPLACED 不可变）+ REPLACED 计数同步
        uv.replace(ua);
        threw = false;
        try { uv.updateUsage(ua, 460); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "已换刀具应 IAE（REPLACED 不可变）";
        assert uv.getCountByStatus(ToolStatus.REPLACED) == 1 : "REPLACED 计数应同步";
        uv.setSize(560, 300);
        java.awt.image.BufferedImage ubi = new java.awt.image.BufferedImage(
                560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D ug = ubi.createGraphics();
        try { uv.paint(ug); } finally { ug.dispose(); }   // 增量路径渲染不抛

        // ---- ③c W17-T5：addTool/findTool/setOnToolClicked/setReplaceGuard/setReadOnly/setLoading ----
        // 增量口（setTools 全量替换外；本件无 loader 通道——T1/T4 loader 互斥语义不适用）
        AstToolLifeView t5v = new AstToolLifeView("T5 增量");
        ToolItem t5a = new ToolItem("T5-A", "铣刀", 100);
        ToolItem t5b = new ToolItem("T5-B", "钻头", 200);
        t5v.setTools(t5a);
        t5v.addTool(t5b);
        assert t5v.getToolCount() == 2 && t5v.getTools().get(1) == t5b : "addTool 应尾随增量";
        assert t5v.getCountByStatus(ToolStatus.ACTIVE) == 2 : "统计头应随增量刷新";
        threw = false;
        try { t5v.addTool(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addTool(null) 应 IAE";
        t5v.addTool(t5a);   // 重复实例
        assert t5v.getToolCount() == 2 : "addTool 重复实例应静默丢弃（setTools 去重同口径）";
        // findTool：按编号查（ScheduleBoard findOrder 同源口径——null IAE、未命中 null）
        assert t5v.findTool("T5-A") == t5a : "findTool 命中原引用";
        assert t5v.findTool("T5-404") == null : "findTool 未命中 null";
        threw = false;
        try { t5v.findTool(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "findTool(null) 应 IAE";
        // 行点击公开回调：dispatchEvent 直派（T4 RecordList 先例——交互路径不 doClick）
        AstToolLifeView t5ck = new AstToolLifeView("T5 点击");
        ToolItem t5c1 = new ToolItem("C-01", "铣刀", 100);
        ToolItem t5c2 = new ToolItem("C-02", "钻头", 100);
        t5ck.setTools(t5c1, t5c2);
        final List<String> clicks5 = new ArrayList<String>();
        t5ck.setOnToolClicked(new java.util.function.BiConsumer<ToolItem, java.awt.event.MouseEvent>() {
            public void accept(ToolItem t, java.awt.event.MouseEvent e) { clicks5.add(t.getCode()); }
        });
        java.awt.Component row05 = t5ck.rowsPanel.getComponent(0);
        row05.dispatchEvent(new java.awt.event.MouseEvent(row05,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks5.equals(Arrays.asList("C-01")) : "行点击应回调, got " + clicks5;
        t5ck.replace(t5c2);   // REPLACED 行仍可点（历史刀追溯视角）
        java.awt.Component row15 = t5ck.rowsPanel.getComponent(1);
        row15.dispatchEvent(new java.awt.event.MouseEvent(row15,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks5.equals(Arrays.asList("C-01", "C-02")) : "REPLACED 行点击应回调, got " + clicks5;
        // 异常留痕不炸（AstIqcCard/AstRecordList 广播留痕先例）
        t5ck.setOnToolClicked(new java.util.function.BiConsumer<ToolItem, java.awt.event.MouseEvent>() {
            public void accept(ToolItem t, java.awt.event.MouseEvent e) {
                throw new RuntimeException("boom-click");
            }
        });
        row05.dispatchEvent(new java.awt.event.MouseEvent(row05,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert t5ck.getToolCount() == 2 : "回调异常不得扰渲染状态";
        t5ck.setOnToolClicked(null);   // null 清除
        row05.dispatchEvent(new java.awt.event.MouseEvent(row05,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks5.size() == 2 : "null 清除后不应再回调, got " + clicks5;
        // setReplaceGuard：false 阻断（状态不变、回调不发）/ true 放行 / 抛异常 fail-closed / null 清除
        AstToolLifeView t5g = new AstToolLifeView("T5 守卫");
        ToolItem t5g1 = new ToolItem("G-01", "铰刀", 100);
        ToolItem t5g2 = new ToolItem("G-02", "镗刀", 100);
        t5g.setTools(t5g1, t5g2);
        final List<String> replaced5 = new ArrayList<String>();
        t5g.setOnReplaced(new ToolListener() {
            public void onReplaced(ToolItem t) { replaced5.add(t.getCode()); }
        });
        t5g.setReplaceGuard(new java.util.function.Predicate<ToolItem>() {
            public boolean test(ToolItem t) { return false; }
        });
        assert !t5g.replace(t5g1) : "守卫 false 应阻断 replace";
        assert t5g.getStatus(t5g1) == ToolStatus.ACTIVE : "阻断后状态不变";
        assert t5g.getCountByStatus(ToolStatus.REPLACED) == 0 && replaced5.isEmpty()
                : "阻断不落终态不回调";
        t5g.setReplaceGuard(new java.util.function.Predicate<ToolItem>() {
            public boolean test(ToolItem t) { return true; }
        });
        assert t5g.replace(t5g1) && replaced5.equals(Arrays.asList("G-01")) : "守卫 true 应放行流转";
        t5g.setReplaceGuard(new java.util.function.Predicate<ToolItem>() {
            public boolean test(ToolItem t) { throw new RuntimeException("boom-guard"); }
        });
        assert !t5g.replace(t5g2) : "守卫抛异常应按拒处理（fail-closed）";
        assert t5g.getStatus(t5g2) == ToolStatus.ACTIVE : "守卫异常后状态不变";
        t5g.setReplaceGuard(null);   // null 清除（不再拦截）
        assert t5g.replace(t5g2) : "null 守卫应放行";
        // setReadOnly（composite 域首例）：替换/用量写路拒、行内钮禁用；预灌通道不拒
        AstToolLifeView t5ro = new AstToolLifeView("T5 只读");
        ToolItem t5r1 = new ToolItem("R-01", "铣刀", 100);
        ToolItem t5r2 = new ToolItem("R-02", "钻头", 100);
        t5ro.setTools(t5r1, t5r2);
        final List<String> roCb5 = new ArrayList<String>();
        t5ro.setOnReplaced(new ToolListener() {
            public void onReplaced(ToolItem t) { roCb5.add(t.getCode()); }
        });
        t5ro.setReadOnly(true);
        assert !t5ro.replace(t5r1) : "readOnly 应拒 replace";
        assert t5ro.getStatus(t5r1) == ToolStatus.ACTIVE : "readOnly 阻断状态不变";
        assert roCb5.isEmpty() : "readOnly 不发流转回调";
        assert !t5ro.updateUsage(t5r1, 50) : "readOnly 应拒 updateUsage（写路径）";
        assert t5r1.getUsedMinutes() == 0 : "readOnly 用量不变";
        java.util.List<org.swelement.ui.AstButton> roBtns5 = new ArrayList<org.swelement.ui.AstButton>();
        collectDescendants(t5ro.rowsPanel, org.swelement.ui.AstButton.class, roBtns5);
        assert roBtns5.size() == 2 : "只读态行内换刀钮仍在（只读展示不隐藏）, got " + roBtns5.size();
        for (org.swelement.ui.AstButton rb5 : roBtns5) {
            assert !rb5.isEnabled() : "只读态换刀钮应禁用";
        }
        ToolItem t5r3 = new ToolItem("R-03", "铰刀", 100);
        t5ro.addTool(t5r3);
        assert t5ro.getToolCount() == 3
                : "readOnly 数据装配（addTool）不拒——预灌通道（ChecklistCard loadResults 同口径）";
        assert t5ro.getCountByStatus(ToolStatus.ACTIVE) == 3 : "只读展示统计正常";
        t5ro.setReadOnly(true);   // 幂等
        assert t5ro.getToolCount() == 3 : "setReadOnly 幂等不动作";
        t5ro.setReadOnly(false);
        assert t5ro.replace(t5r3) && roCb5.equals(Arrays.asList("R-03")) : "退出只读应恢复可写+回调";
        // setLoading（统一模式）：行区骨架卡切换、幂等、退出恢复（统计头不遮——ScheduleBoard 同口径）
        AstToolLifeView t5lg = new AstToolLifeView("T5 加载");
        assert !t5lg.isLoading() : "默认非加载态";
        assert t5lg.rowsScroll.isVisible() && !t5lg.loadingCard.isVisible() : "初态行卡应可见";
        t5lg.setLoading(true);
        assert t5lg.loadingCard.isVisible() && !t5lg.rowsScroll.isVisible()
                : "setLoading(true) 应切骨架遮罩卡";
        t5lg.setLoading(true);   // 幂等
        assert t5lg.loadingCard.isVisible() : "重复 setLoading(true) 应幂等";
        t5lg.setLoading(false);
        assert t5lg.rowsScroll.isVisible() && !t5lg.loadingCard.isVisible() : "退出应恢复行卡";
        // 只读/加载态渲染烟雾（离屏 paint 不抛；禁用钮渲染走 AstButton 既有 AA 自检口径）
        t5ro.setReadOnly(true);
        t5ro.setSize(560, 300);
        java.awt.image.BufferedImage roImg5 = new java.awt.image.BufferedImage(
                560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D roG5 = roImg5.createGraphics();
        try { t5ro.paint(roG5); } finally { roG5.dispose(); }
        t5lg.setLoading(true);
        t5lg.setSize(560, 300);
        java.awt.image.BufferedImage lgImg5 = new java.awt.image.BufferedImage(
                560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D lgG5 = lgImg5.createGraphics();
        try { t5lg.paint(lgG5); } finally { lgG5.dispose(); }
        t5lg.setLoading(false);
        // 禁用文字组合 AA（readOnly 禁用钮渲染口径 = textRegular 墨对 fillBase(钮底)/
        // fillBlank(plain 底)——AstButton 禁用渲染分支同源）：W18-T5 双主题化断言已移入
        // ④ 双主题循环（原此处单主题执行、注释「随循环一致」高估——名实相符）

        // ---- ④ 空态 + 双主题烟雾 ----
        view.setTools();
        assert view.getToolCount() == 0 && findDescendant(view.rowsPanel, AstEmpty.class) != null
                : "清空后空态";
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstToolLifeView smoke = new AstToolLifeView("烟雾");
                smoke.setTools(
                        new ToolItem("T01", "立铣刀", 450, 500).station("CNC-01"),
                        new ToolItem("T02", "钻头", 100, 500));
                smoke.replace(smoke.tools.get(1));
                // W18-T1 清偿钉：摘要行/REPLACED 刀编码/行尾次要信息墨色（textSecondary
                // light 卡面 3.08 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "toollife 次级文字墨色", 4.5f);
                // W18-T5 disabled 墨双主题化：只读/加载态禁用钮渲染口径（textRegular 墨对
                // fillBase(钮底)/fillBlank(plain 底)——AstButton 禁用渲染分支同源）随 ④ 循环
                // 双主题覆盖（原构造期单主题断言移入本循环，旧注「随循环一致」名实相符）
                assertContrast(theme().getTextRegular(), theme().getFillBase(),
                        tn + " toollife disabled ink on fillBase", 4.5f);
                assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                        tn + " toollife disabled ink on fillBlank", 4.5f);
                smoke.setSize(560, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        560, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstToolLifeView host = new AstToolLifeView("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含进度动画通道 + EDT 的重量级自检显式退出——库内既定口径
    }
}
