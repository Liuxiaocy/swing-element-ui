package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstTag;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstToolLifeView extends AstContainerComponent {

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

    /** 卡壳。 */
    private final AstCard card;
    /** 统计头。 */
    private final JLabel summaryLabel = new JLabel();
    /** 行宿主。 */
    private final JPanel rowsPanel = new JPanel();
    /** 刀具列表。 */
    private final List<ToolItem> tools = new ArrayList<ToolItem>();
    /** 换刀回调。 */
    private ToolListener onReplaced;

    /**
     * 构造刀具寿命视图。
     *
     * @param title 卡标题，null/空白抛 IllegalArgumentException
     */
    public AstToolLifeView(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        summaryLabel.setFont(theme().getFontBase());
        summaryLabel.setForeground(theme().getTextSecondary());
        body.add(summaryLabel, BorderLayout.NORTH);
        rowsPanel.setLayout(new javax.swing.BoxLayout(rowsPanel, javax.swing.BoxLayout.Y_AXIS));
        rowsPanel.setOpaque(false);
        JScrollPane sp = new JScrollPane(rowsPanel);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        body.add(sp, BorderLayout.CENTER);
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
     * 换刀（ACTIVE/WARNING/EXPIRED → REPLACED）。
     *
     * @param t 刀具
     * @return true 流转成功（回调已触发）；面板外 / 已换返回 false
     */
    public boolean replace(ToolItem t) {
        if (t == null || !tools.contains(t) || t.status == ToolStatus.REPLACED) return false;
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
     * 单刀增量用量更新（W7 批次 B·实时数据流）：模型经 {@link ToolItem#usage} 全量域校验
     * （REPLACED 不可变 / 域 0..寿命×2）+ 增量防倒退（used &lt; 当前累计 → IAE，类注释
     * 申报口径）→ 视图刷新（{@link #setTools} 同款 syncSummary+renderRows 路径——统计头、
     * 行内分钟文案、寿命比进度条与状态 tag 随寿命比重新派生）。
     *
     * @param t    刀具（面板内实例）
     * @param used 新累计加工分钟
     * @return true 更新成功；面板外 / null 入参 no-op false
     * @throws IllegalArgumentException used 倒退、超域（&gt; 寿命×2）或刀具已换（消息附值）
     */
    public boolean updateUsage(ToolItem t, int used) {
        if (t == null || !tools.contains(t)) return false;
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

    /** 单刀行：[状态 tag] 编号(名称·工位) ··· 分钟 · [寿命条 + 换刀钮]。 */
    private JComponent buildRow(final ToolItem t) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        head.setOpaque(false);
        head.add(new AstTag(statusText(t.status), statusTagType(t.status), false));
        JLabel code = new JLabel(t.code + (t.name == null || t.name.isEmpty() ? "" : " " + t.name)
                + (t.station == null || t.station.isEmpty() ? "" : " · " + t.station));
        code.setFont(theme().getFontBase().deriveFont(Font.BOLD));
        code.setForeground(t.status == ToolStatus.REPLACED
                ? theme().getTextSecondary() : theme().getTextPrimary());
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
        l.setForeground(theme().getTextSecondary());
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
     * + 回调 + 终态拒 + 行内钮显隐 / 空态 / 双主题烟雾。EDT 岛。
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
