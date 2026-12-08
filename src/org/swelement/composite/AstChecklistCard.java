package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstTag;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 设备点检卡（新场景，批二十九）——班前 / 周期点检的执行记录面板：头部信息行（设备/编号/
 * 点检人）+ 点检项目表（项目名 + 点检基准 + 周期 + [正常][异常] 互斥改判 + 异常备注）+
 * 结论区（自动建议实时刷新 + 提交〔全部点检后才可，回调后全卡锁定〕）。与
 * {@link AstIqcCard}（来料检验卡）同构（逐项判定 + 提交锁定），域差异：点检是
 * <b>执行记录</b>——正常/异常二值 + 异常备注（现场处置描述），无让步概念（异常即
 * 报修，不存在「异常但接收」）。聚合：壳 = {@link AstCard}、标签 = {@link AstTag}。
 *
 * <p><b>结论建议</b>：有未检项 → PENDING；全正常 → ALL_OK；任一异常 → ABNORMAL。
 * 提交后全卡锁定（改判与备注均拒）。
 *
 * <p>用法：
 * <pre>
 *   AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检");
 *   card.setInfo("立式加工中心 VMC-850", "CNC-01", "张三");
 *   card.setItems(
 *           new AstChecklistCard.CheckItem("液压油位").standard("两刻度线之间"),
 *           new AstChecklistCard.CheckItem("气压").standard("0.5±0.05 MPa").cycle("班前"));
 *   card.setOnSubmit(new AstChecklistCard.SubmitListener() {
 *       public void onSubmit(CheckResult r, List&lt;Integer&gt; abnormalIndexes) {
 *           dao.save(r, abnormalIndexes);   // 异常项转报修单归业务
 *       }
 *   });
 *   card.okItem(0);
 *   card.abnormalItem(1);
 *   card.setAbnormalNote(1, "表压 0.32，低于下限");   // 异常备注（可选）
 *   card.submit();              // 全点检才成功；成功后锁定
 * </pre>
 *
 * <p><b>色档</b>——结论：PENDING=WARNING / ALL_OK=SUCCESS / ABNORMAL=DANGER；
 * 异常备注行内 danger 色次要文本。
 *
 * <p><b>W17-T3 增补</b>：项目判定公开回调 {@link #setOnItemChanged(BiConsumer)}（check()
 * 判定路专属——程序与行内钮同路统一）；只读统一模式 {@link #setReadOnly(boolean)}
 * （比提交锁更强——submitted 两态均拒改，重灌 setItems 后仍持续）；按名回显
 * {@link #loadResults(Map)}（历史点检单展示恢复——submitted 拒、readOnly 不拒）。
 *
 * <p><b>边界申报（V1）</b>：点检项目不可增删（重灌 setItems 复位）；异常备注为纯文本
 * （无结构化处置流转——报修单归业务）；提交无二次确认（业务可自加
 * AstMessageBox.confirm）；无让步概念（域差异申报，见类注释）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstChecklistCard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstChecklistCard.class);

    /** 点检结论。 */
    public enum CheckResult { PENDING, ALL_OK, ABNORMAL }

    /** 单项目点检态。 */
    public enum ItemResult { UNCHECKED, OK, ABNORMAL }

    /** 点检项目 schema（链式）。 */
    public static final class CheckItem {
        /** 项目名（必填）。 */
        private final String name;
        /** 点检基准（可空）。 */
        private String standard;
        /** 周期（可空，如「班前」/「每周」）。 */
        private String cycle;

        /**
         * 构造点检项目。
         *
         * @param name 项目名，null 或空串抛 IllegalArgumentException
         */
        public CheckItem(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("item name must not be null or empty");
            }
            this.name = name;
        }

        /** @return 项目名 */
        public String getName() { return name; }
        /** @return 点检基准（null = 未设） */
        public String getStandard() { return standard; }
        /** @return 周期（null = 未设） */
        public String getCycle() { return cycle; }

        /** 设点检基准（链式）。 */
        public CheckItem standard(String s) { this.standard = s; return this; }
        /** 设周期（链式）。 */
        public CheckItem cycle(String c) { this.cycle = c; return this; }
    }

    /** 提交回调（全部点检后 submit 才触发）。 */
    public interface SubmitListener {
        /**
         * 提交。
         *
         * @param r 终值结论（= suggest）
         * @param abnormalIndexes 异常项目下标（升序）
         */
        void onSubmit(CheckResult r, List<Integer> abnormalIndexes);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 信息行宿主。 */
    private final JPanel infoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 2));
    /** 项目行宿主。 */
    private final JPanel itemsPanel = new JPanel();
    /** 结论 tag。 */
    private AstTag resultTag;
    /** 结论条宿主（显式重绘用）。 */
    private JComponent resultBar;
    /** 未检提示标签。 */
    private final JLabel uncheckedLabel = new JLabel();
    /** 提交钮。 */
    private AstButton submitBtn;
    /** 项目数据。 */
    private final List<CheckItem> items = new ArrayList<CheckItem>();
    /** 项目点检态（与 items 同序）。 */
    private final List<ItemResult> results = new ArrayList<ItemResult>();
    /** 异常备注（与 items 同序；null = 无备注）。 */
    private final List<String> notes = new ArrayList<String>();
    /** 信息三字段。 */
    private String device = "", code = "", checker = "";
    /** 提交锁定。 */
    private boolean submitted;
    /** 只读模式（W17-T3 统一模式——比 submitted 更强：两态均拒改，重灌后仍持续）。 */
    private boolean readOnly;
    /** 提交回调。 */
    private SubmitListener onSubmit;
    /** 项目判定变化公开回调（W17-T3；null = 未配/清除）。 */
    private java.util.function.BiConsumer<CheckItem, Boolean> onItemChanged;

    /**
     * 构造点检卡。
     *
     * @param title 卡标题（如「CNC-01 班前点检」），null 或空串抛 IllegalArgumentException
     */
    public AstChecklistCard(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw failConstruction("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        JPanel body = new JPanel();
        body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
        body.setOpaque(false);
        infoPanel.setOpaque(false);
        body.add(infoPanel);
        itemsPanel.setLayout(new javax.swing.BoxLayout(itemsPanel, javax.swing.BoxLayout.Y_AXIS));
        itemsPanel.setOpaque(false);
        body.add(itemsPanel);
        body.add(buildResultBar());
        JScrollPane sp = new JScrollPane(body);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        card.setContent(sp);
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        renderInfo();
        renderItems();
    }

    /** 结论条：建议 tag + 未检提示 + 提交钮。 */
    private JComponent buildResultBar() {
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        resultBar = bar;
        bar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        resultTag = new AstTag(resultText(CheckResult.PENDING), AstTag.Type.WARNING, false);
        left.add(resultTag);
        uncheckedLabel.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        uncheckedLabel.setForeground(theme().getTextRegular());
        left.add(uncheckedLabel);
        bar.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        submitBtn = new AstButton(AstMessages.get("checklist.btn-submit"), AstButton.Type.PRIMARY, false);
        submitBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { submit(); }
        });
        right.add(submitBtn);
        bar.add(right, BorderLayout.EAST);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 4, 4, 4));
        return bar;
    }

    // ==================== 信息与项目 ====================

    /**
     * 头部信息三字段（空串/跳过对应行）。
     *
     * @param device  设备（null 归一空串）
     * @param code    设备编号
     * @param checker 点检人
     * @return this（链式）
     */
    public AstChecklistCard setInfo(String device, String code, String checker) {
        this.device = device == null ? "" : device;
        this.code = code == null ? "" : code;
        this.checker = checker == null ? "" : checker;
        renderInfo();
        return this;
    }

    /** 信息行重建（空字段跳过）。 */
    private void renderInfo() {
        infoPanel.removeAll();
        appendInfo(AstMessages.get("checklist.info.device"), device);
        appendInfo(AstMessages.get("checklist.info.code"), code);
        appendInfo(AstMessages.get("checklist.info.checker"), checker);
        infoPanel.revalidate();
        infoPanel.repaint();
    }

    /** 单信息键值标签追加（值空跳过）。 */
    private void appendInfo(String label, String value) {
        if (value == null || value.isEmpty()) return;
        JLabel l = new JLabel(label + "：" + value);
        l.setFont(theme().getFontBase());
        l.setForeground(theme().getTextRegular());
        infoPanel.add(l);
    }

    /**
     * 点检项目全量写入（点检态复位为全未检、备注清空、提交锁解除——新点检单语义）。
     * <b>只读不复位</b>（W17-T3 统一模式守卫）：{@link #setReadOnly(boolean)} 比提交锁
     * 更强——重灌新单后 readOnly 仍持续，恢复可写需显式 {@code setReadOnly(false)}。
     *
     * @param newItems 项目（≥1，元素 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstChecklistCard setItems(CheckItem... newItems) {
        if (newItems == null || newItems.length == 0) {
            throw new IllegalArgumentException("items must not be empty");
        }
        for (CheckItem i : newItems) {
            if (i == null) throw new IllegalArgumentException("item must not be null");
        }
        items.clear();
        results.clear();
        notes.clear();
        items.addAll(Arrays.asList(newItems));
        for (int i = 0; i < items.size(); i++) {
            results.add(ItemResult.UNCHECKED);
            notes.add(null);
        }
        submitted = false;
        renderItems();
        return this;
    }

    /** @return 项目数 */
    public int getItemCount() { return items.size(); }

    /** @return 未点检项目数 */
    public int getUncheckedCount() {
        int n = 0;
        for (ItemResult r : results) {
            if (r == ItemResult.UNCHECKED) n++;
        }
        return n;
    }

    // ==================== 点检与结论 ====================

    /**
     * 第 i 项点检正常（行内钮同路；submitted 后拒绝）。
     *
     * @param i 下标
     * @return true 生效；越界/锁定 false
     */
    public boolean okItem(int i) { return check(i, ItemResult.OK); }

    /**
     * 第 i 项点检异常。
     *
     * @param i 下标
     * @return true 生效；越界/锁定 false
     */
    public boolean abnormalItem(int i) { return check(i, ItemResult.ABNORMAL); }

    /** 点检落地（改判自由；改判脱离异常不清备注——备注是现场记录，异常改正常时备注
     *  保留供追溯，渲染仅在异常态显示）。W17-T3：readOnly 与 submitted 两态均拒；
     *  生效即通知 {@link #onItemChanged}（判定动作语义——同值重判也通知）。 */
    private boolean check(int i, ItemResult r) {
        if (i < 0 || i >= results.size() || submitted || readOnly) return false;
        results.set(i, r);
        renderItems();
        notifyItemChanged(items.get(i), r == ItemResult.OK);
        return true;
    }

    /**
     * 第 i 项判定态。
     *
     * @param i 下标
     * @return 判定态；越界 UNCHECKED
     */
    public ItemResult getItemResult(int i) {
        if (i < 0 || i >= results.size()) return ItemResult.UNCHECKED;
        return results.get(i);
    }

    /**
     * 异常备注（现场处置描述；任意态可写——渲染仅在异常态显示，正常态保留供追溯；
     * submitted 后拒绝；W17-T3 readOnly 同拒——两态均拒写口径）。
     *
     * @param i    下标
     * @param note 备注，null 归一清除
     * @return true 生效；越界/锁定/只读 false
     */
    public boolean setAbnormalNote(int i, String note) {
        if (i < 0 || i >= notes.size() || submitted || readOnly) return false;
        notes.set(i, note == null || note.trim().isEmpty() ? null : note);
        renderItems();
        return true;
    }

    /**
     * 第 i 项异常备注。
     *
     * @param i 下标
     * @return 备注（null = 无）
     */
    public String getAbnormalNote(int i) {
        if (i < 0 || i >= notes.size()) return null;
        return notes.get(i);
    }

    /**
     * 结论建议（实时）：有未检 → PENDING；全正常 → ALL_OK；任一异常 → ABNORMAL
     * （空集 vacuous-ALL_OK 排除——空点检单无结论）。
     *
     * @return 建议结论
     */
    public CheckResult suggestResult() {
        if (items.isEmpty() || getUncheckedCount() > 0) return CheckResult.PENDING;
        for (ItemResult r : results) {
            if (r == ItemResult.ABNORMAL) return CheckResult.ABNORMAL;
        }
        return CheckResult.ALL_OK;
    }

    /**
     * 提交（全部点检才成功；成功后回调 + 全卡锁定；终值 = suggest）。
     * W17-T3：readOnly 态拒绝（只读卡不得落提交锁——回显展示卡不是可提交单）。
     *
     * @return true 成功；有未检/已提交/只读/空集 false
     */
    public boolean submit() {
        if (readOnly || submitted || items.isEmpty() || getUncheckedCount() > 0) return false;
        submitted = true;
        renderItems();
        if (onSubmit != null) {
            List<Integer> abnormals = new ArrayList<Integer>();
            for (int i = 0; i < results.size(); i++) {
                if (results.get(i) == ItemResult.ABNORMAL) abnormals.add(i);
            }
            onSubmit.onSubmit(suggestResult(), abnormals);
        }
        return true;
    }

    /** @return 是否已提交（锁定） */
    public boolean isSubmitted() { return submitted; }

    /**
     * 设提交回调（null 清除）。
     *
     * @param l 回调
     */
    public void setOnSubmit(SubmitListener l) {
        this.onSubmit = l;
    }

    /**
     * 设项目判定变化公开回调（W17-T3，挂在 check() 私有改值落点上——程序
     * {@link #okItem(int)}/{@link #abnormalItem(int)} 与行内钮点击同路统一覆盖）。
     * 每次判定生效即通知——同值重判也通知（判定动作语义，不去重）；越界拒绝不通知。
     * 负载为 <b>(在档 {@link CheckItem} 规范引用, 勾选态布尔)</b>：item 非拷贝（业务以
     * 引用同一性对位在档项），ok = true 正常 / false 异常。回调异常经 AstLog 留痕
     * 不外抛，判定生效与渲染联动不受扰（W13-T1 广播留痕先例）。
     * {@link #loadResults(Map)} 回显<b>不</b>触发本回调（回显是状态恢复非判定动作）。
     * 传 {@code null} 清除回调。
     *
     * @param cb 判定回调（null = 清除）
     */
    public void setOnItemChanged(java.util.function.BiConsumer<CheckItem, Boolean> cb) {
        this.onItemChanged = cb;
    }

    /**
     * 只读模式（W17-T3 统一模式首落本域先例口径）：开启后<b>用户交互与程序写路全拒</b>——
     * 判定（okItem/abnormalItem）、异常备注、提交一概 false，行内钮与提交钮禁用。
     * <b>与既有单向提交锁的调和（写死）</b>：readOnly 比 submitted 更强——submitted
     * 两态均拒改（未提交态与已提交态都拒）；{@link #setItems(CheckItem...)} 重灌复位
     * submitted=false 后 <b>readOnly 仍持续</b>（重灌新单不改只读设置），恢复可写需显式
     * {@code setReadOnly(false)}。幂等（同态重复设置不动作）。只读态不新增灰字文案
     * （禁用钮渲染走 AstButton 既有 AA 自检口径）。
     *
     * @param ro true 设为只读
     */
    public void setReadOnly(boolean ro) {
        if (this.readOnly == ro) return;
        this.readOnly = ro;
        renderItems();   // 行内钮/提交钮可用性随只读态收敛（syncResultBar 同路）
    }

    /**
     * 按名回显点检态（W17-T3——历史点检单展示恢复）：key = 项目名（{@link CheckItem#getName()}
     * 口径），value = true 正常 / false 异常；<b>未在档名跳过、值 null 跳过</b>（对应项保持
     * UNCHECKED），部分命中合法（整卡先 {@link #setItems(CheckItem...)} 建单后回显）。
     * 生效后渲染与结论建议实时刷新。
     *
     * <p><b>锁语义（写死）</b>：submitted 拒绝（false）——提交锁内数据不得改写；
     * <b>readOnly 不拒</b>——只读展示卡的预灌通道（回显正是只读模式的主要用途，与
     * {@link #okItem(int)} 交互写路相反）；不触发 {@link #setOnItemChanged}（状态恢复
     * 非判定动作）。{@code null} map 抛 IllegalArgumentException（与 setRecords null
     * 同口径）。</p>
     *
     * @param nameToOk 项目名→勾选态（true 正常 / false 异常）
     * @return true 生效（含部分命中）；submitted false
     * @throws IllegalArgumentException nameToOk 为 null 时抛出
     */
    public boolean loadResults(java.util.Map<String, Boolean> nameToOk) {
        if (nameToOk == null) throw new IllegalArgumentException("results map must not be null");
        if (submitted) return false;
        for (int i = 0; i < items.size(); i++) {
            Boolean ok = nameToOk.get(items.get(i).getName());
            if (ok != null) {
                results.set(i, Boolean.TRUE.equals(ok) ? ItemResult.OK : ItemResult.ABNORMAL);
            }
        }
        renderItems();
        return true;
    }

    /** 项目判定回调通知（W17-T3）：负载为 (在档规范引用, 勾选态)；回调异常 AstLog
     *  留痕不外抛（渲染联动不受扰，W13-T1 广播留痕先例）。 */
    private void notifyItemChanged(CheckItem item, boolean ok) {
        java.util.function.BiConsumer<CheckItem, Boolean> cb = onItemChanged;
        if (cb == null) return;
        try {
            cb.accept(item, Boolean.valueOf(ok));
        } catch (RuntimeException e) {
            LOG.warn("onItemChanged listener threw: " + e);
        }
    }

    // ==================== 渲染 ====================

    /** 语言切换：信息行/项目行/结论条按新语言重建（批二十四 V2）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        renderInfo();
        renderItems();
    }

    /** 项目行 + 结论条刷新。 */
    private void renderItems() {
        itemsPanel.removeAll();
        itemsPanel.add(headerRow());
        for (int i = 0; i < items.size(); i++) {
            itemsPanel.add(itemRow(i));
        }
        syncResultBar();
        itemsPanel.revalidate();
        itemsPanel.repaint();
    }

    /** 表头行：项目/基准/周期 三列标签 + 判定列。 */
    private JComponent headerRow() {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(headLabel(AstMessages.get("checklist.col-item")));
        left.add(headLabel(AstMessages.get("checklist.col-standard")));
        left.add(headLabel(AstMessages.get("checklist.col-cycle")));
        row.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(headLabel(AstMessages.get("checklist.btn-ok") + "/"
                + AstMessages.get("checklist.btn-abnormal")));
        row.add(right, BorderLayout.EAST);
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        return row;
    }

    /** 表头标签。 */
    private JLabel headLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        l.setForeground(theme().getTextRegular());
        return l;
    }

    /** 项目行：名称加粗 + 基准/周期次要 + 异常备注（danger 色，仅异常态显示）+
     *  [正常][异常] 双钮（互斥态、锁定禁用）。 */
    private JComponent itemRow(final int idx) {
        CheckItem it = items.get(idx);
        ItemResult r = results.get(idx);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JPanel left = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        JLabel name = new JLabel(it.getName());
        name.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        name.setForeground(theme().getTextPrimary());
        left.add(name);
        appendSecondary(left, it.getStandard());
        appendSecondary(left, it.getCycle());
        // 异常备注：仅异常态显示（danger 色——异常现场记录的视觉层级）
        if (r == ItemResult.ABNORMAL && notes.get(idx) != null) {
            JLabel note = new JLabel(AstMessages.get("checklist.note-prefix") + notes.get(idx));
            note.setFont(theme().getFontBase());
            note.setForeground(theme().getDanger());
            left.add(note);
        }
        row.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        right.setOpaque(false);
        right.add(checkButton(idx, ItemResult.OK));
        right.add(checkButton(idx, ItemResult.ABNORMAL));
        row.add(right, BorderLayout.EAST);
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        return row;
    }

    /** 次要信息追加（空跳过）。 */
    private void appendSecondary(JPanel p, String text) {
        if (text == null || text.isEmpty()) return;
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        // （一处墨色服务基准/周期两视觉行）
        l.setForeground(theme().getTextRegular());
        p.add(l);
    }

    /** 点检钮（实心 = 当前判定；点击改判；锁定/只读禁用）。 */
    private AstButton checkButton(final int idx, final ItemResult r) {
        boolean selected = results.get(idx) == r;
        AstButton b = new AstButton(r == ItemResult.OK
                ? AstMessages.get("checklist.btn-ok") : AstMessages.get("checklist.btn-abnormal"),
                r == ItemResult.OK ? AstButton.Type.SUCCESS : AstButton.Type.DANGER,
                !selected);   // 第三参 = plain 弱化态：选中者实心、未选者描边（IqcCard 同口径）
        b.setEnabled(!submitted && !readOnly);   // 锁定/只读禁点不只靠 check() 静默拒（IqcCard B3 同口径）
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (r == ItemResult.OK) okItem(idx); else abnormalItem(idx);
            }
        });
        return b;
    }

    /** 结论条刷新（tag 色档重建 + 未检提示 + 提交可用性；显式重绘——IqcCard B5 同口径）。 */
    private void syncResultBar() {
        if (resultTag == null || submitBtn == null) return;   // 兜底：字段未就绪时无 UI 可刷新（构造失败已由 failConstruction 摘监听）
        CheckResult r = suggestResult();
        if (resultTag.getParent() != null) {
            java.awt.Container p = resultTag.getParent();
            p.remove(resultTag);   // AstTag 无 setType——移除重建（父容器引用即刻放手可回收）
            resultTag = new AstTag(resultText(r), resultTagType(r), false);
            p.add(resultTag, 0);
            p.revalidate();
            p.repaint();
        }
        int unchecked = getUncheckedCount();
        uncheckedLabel.setText(unchecked > 0
                ? AstMessages.getFmt("checklist.unchecked-hint", unchecked)
                : (submitted ? AstMessages.get("checklist.submitted") : ""));
        submitBtn.setEnabled(!submitted && !readOnly && unchecked == 0 && !items.isEmpty());
        if (resultBar != null) {
            resultBar.revalidate();
            resultBar.repaint();
        }
    }

    /** 结论名（i18n）。 */
    private static String resultText(CheckResult r) {
        switch (r) {
            case ALL_OK: return AstMessages.get("checklist.result.all-ok");
            case ABNORMAL: return AstMessages.get("checklist.result.abnormal");
            case PENDING:
            default: return AstMessages.get("checklist.result.pending");
        }
    }

    /** 结论→tag 色档。 */
    private static AstTag.Type resultTagType(CheckResult r) {
        switch (r) {
            case ALL_OK: return AstTag.Type.SUCCESS;
            case ABNORMAL: return AstTag.Type.DANGER;
            case PENDING:
            default: return AstTag.Type.WARNING;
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

    /** 自检辅助：按文字找标签（含指定子串）。 */
    private static List<JLabel> findLabelsContaining(Component c, String sub) {
        List<JLabel> out = new ArrayList<JLabel>();
        if (c instanceof JLabel && ((JLabel) c).getText() != null
                && ((JLabel) c).getText().contains(sub)) {
            out.add((JLabel) c);
        }
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                out.addAll(findLabelsContaining(child, sub));
            }
        }
        return out;
    }

    /** 自检辅助：子孙中可点（enabled）按钮计数（W17-T3 只读禁用钉）。 */
    private static int countEnabledButtons(Component c) {
        int n = 0;
        if (c instanceof AstButton && ((AstButton) c).isEnabled()) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countEnabledButtons(child);
            }
        }
        return n;
    }

    /**
     * 自检（批二十九）：构造/CheckItem IAE / setItems 复位 / 点检改判（行内钮同路）/
     * 异常备注域（任意态可写、仅异常态渲染、改正常保留追溯）/ 结论三态（空集 vacuous
     * 排除）/ 提交门禁 + 回调终值与异常下标 + 锁定全拒 + 重灌复位 / 行装配 / 双主题烟雾。
     * EDT 岛。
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
        System.out.println("AstChecklistCard self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 CheckItem IAE ----
        threw = false;
        try { new AstChecklistCard(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstChecklistCard(null) 应 IAE";
        threw = false;
        try { new AstChecklistCard(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstChecklistCard(空白) 应 IAE";
        threw = false;
        try { new CheckItem(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "CheckItem(null) 应 IAE";
        threw = false;
        try { new CheckItem(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "CheckItem(空白) 应 IAE";
        CheckItem probe = new CheckItem("液压油位").standard("两刻度线之间").cycle("班前");
        assert "液压油位".equals(probe.getName()) && "两刻度线之间".equals(probe.getStandard())
                && "班前".equals(probe.getCycle()) : "链式 schema";

        // ---- ② setItems 与复位 ----
        AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检");
        threw = false;
        try { card.setItems(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems() 空集应 IAE";
        threw = false;
        try { card.setItems(new CheckItem("油位"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems 含 null 应 IAE";
        card.setItems(
                new CheckItem("液压油位").standard("两刻度线之间"),
                new CheckItem("气压").standard("0.5±0.05 MPa").cycle("班前"),
                new CheckItem("导轨润滑").cycle("每周"));
        assert card.getItemCount() == 3 && card.getUncheckedCount() == 3 : "三项目全未检";
        assert card.suggestResult() == CheckResult.PENDING : "有未检 → PENDING";
        assert card.setInfo("VMC-850", "CNC-01", null) == card : "setInfo 链式";

        // ---- ③ 点检与改判 ----
        assert card.okItem(0) && card.getItemResult(0) == ItemResult.OK : "正常";
        assert card.abnormalItem(1) && card.getItemResult(1) == ItemResult.ABNORMAL : "异常";
        assert card.okItem(1) && card.getItemResult(1) == ItemResult.OK : "改判自由";
        assert !card.okItem(3) && !card.abnormalItem(-1) : "越界 false";
        assert card.getItemResult(3) == ItemResult.UNCHECKED && card.getItemResult(-1) == ItemResult.UNCHECKED
                : "越界读取 UNCHECKED";

        // ---- ④ 异常备注：任意态可写 / 仅异常态渲染 / 改正常保留 / 锁定拒 ----
        assert card.setAbnormalNote(1, "表压 0.32，低于下限") : "备注写入（未检态也可——现场记录先行）";
        assert "表压 0.32，低于下限".equals(card.getAbnormalNote(1)) : "备注读取";
        assert card.getAbnormalNote(9) == null : "越界备注 null";
        assert !card.setAbnormalNote(9, "x") : "越界备注写入 false";
        assert findLabelsContaining(card.itemsPanel, "表压 0.32").isEmpty()
                : "正常/未检态不渲染备注";
        card.abnormalItem(1);
        assert findLabelsContaining(card.itemsPanel, "表压 0.32").size() == 1
                : "异常态渲染备注（danger 色）";
        card.okItem(1);
        assert findLabelsContaining(card.itemsPanel, "表压 0.32").isEmpty()
                : "改正常后备注不再渲染";
        assert "表压 0.32，低于下限".equals(card.getAbnormalNote(1)) : "备注数据保留（追溯）";
        assert card.setAbnormalNote(1, "  ") && card.getAbnormalNote(1) == null : "空白备注清除";

        // ---- ⑤ 结论三态 ----
        assert card.suggestResult() == CheckResult.PENDING : "仍有未检（第 2 项）";
        card.okItem(2);
        assert card.suggestResult() == CheckResult.ALL_OK : "全正常 → ALL_OK";
        card.abnormalItem(0);
        assert card.suggestResult() == CheckResult.ABNORMAL : "任一异常 → ABNORMAL";

        // ---- ⑥ 提交：门禁 + 回调终值 + 锁定全拒 + 重灌复位 ----
        final List<String> submits = new ArrayList<String>();
        card.setOnSubmit(new SubmitListener() {
            public void onSubmit(CheckResult r, List<Integer> abnormalIndexes) {
                submits.add(r + ":" + abnormalIndexes);
            }
        });
        AstChecklistCard empty = new AstChecklistCard("空单");
        assert !empty.submit() : "空点检单不可提交（vacuous 排除）";
        AstChecklistCard pending = new AstChecklistCard("未检单");
        pending.setItems(new CheckItem("a"), new CheckItem("b"));
        pending.okItem(0);
        assert !pending.submit() : "有未检不可提交";
        assert card.submit() : "全点检提交成功";
        assert card.isSubmitted() : "锁定";
        assert submits.equals(Arrays.asList("ABNORMAL:[0]")) : "回调终值 + 异常下标, got " + submits;
        assert !card.okItem(1) && !card.abnormalItem(1) : "锁定后改判拒";
        assert !card.setAbnormalNote(1, "x") : "锁定后备注拒";
        assert !card.submit() : "重复提交拒";
        // 重灌复位（新点检单语义）
        card.setItems(new CheckItem("新单项目"));
        assert !card.isSubmitted() && card.getUncheckedCount() == 1
                && card.getAbnormalNote(0) == null : "重灌复位（锁/判定/备注）";

        // ---- ⑦ 行装配：按钮计数（未检双钮全在） ----
        card.setItems(new CheckItem("a"), new CheckItem("b"), new CheckItem("c"));
        assert countDescendants(card.itemsPanel, AstButton.class) == 6
                : "三行各双钮, got " + countDescendants(card.itemsPanel, AstButton.class);
        card.okItem(0);
        card.abnormalItem(1);
        assert countDescendants(card.itemsPanel, AstButton.class) == 6 : "改判后仍双钮（互斥态视觉）";
        card.okItem(2);
        card.submit();
        // 锁定后按钮禁用（数量不变、可点性归 0——API 拒绝已断言）

        // ---- ⑦b W17-T3：判定回调 + readOnly 统一模式（submitted 锁调和）+ 结果回显 ----
        AstChecklistCard w17 = new AstChecklistCard("W17 点检");
        CheckItem w17i0 = new CheckItem("油位");
        w17.setItems(w17i0, new CheckItem("气压"));
        final List<String> w17Changes = new ArrayList<String>();
        final List<CheckItem> w17Payloads = new ArrayList<CheckItem>();   // W18-T5 身份断言捕获
        w17.setOnItemChanged(new java.util.function.BiConsumer<CheckItem, Boolean>() {
            public void accept(CheckItem it, Boolean ok) {
                w17Payloads.add(it);
                w17Changes.add(it.getName() + "=" + ok);
            }
        });
        w17.okItem(0);
        assert w17Changes.equals(Arrays.asList("油位=true"))
                : "check 改值 → 回调 (item,勾选态), got " + w17Changes;
        assert w17Changes.get(0).startsWith("油位=") && w17.getItemResult(0) == ItemResult.OK
                : "回调负载 item 应为在档规范引用";
        // W18-T5 身份断言（名称串断言偏弱——名称相同的不同实例也能骗过）：负载须为在档
        // CheckItem 同一引用（javadoc「业务以引用同一性对位在档项」承诺的行为面）
        assert w17Payloads.get(0) == w17i0
                : "回调负载 item 应为在档项同一引用（非同名牌拷贝）, got " + w17Payloads.get(0);
        w17.abnormalItem(0);
        assert w17Changes.equals(Arrays.asList("油位=true", "油位=false"))
                : "abnormalItem → 回调 false, got " + w17Changes;
        w17.abnormalItem(0);
        assert w17Changes.size() == 3 : "同值重判仍通知（判定动作语义）, got " + w17Changes;
        w17.okItem(9);
        assert w17Changes.size() == 3 : "越界判定不通知";
        w17.setOnItemChanged(new java.util.function.BiConsumer<CheckItem, Boolean>() {
            public void accept(CheckItem it, Boolean ok) { throw new RuntimeException("boom"); }
        });
        assert w17.abnormalItem(1) && w17.getItemResult(1) == ItemResult.ABNORMAL
                : "回调异常留痕不炸（判定生效与渲染联动不受扰，W13-T1 先例）";
        w17.setOnItemChanged(null);
        assert w17.okItem(1) : "null 清除回调后判定照常";

        // readOnly：未 submitted 态拒改（判定/备注/提交全拒 + 钮全禁用）
        AstChecklistCard ro = new AstChecklistCard("只读点检");
        ro.setItems(new CheckItem("a"), new CheckItem("b"));
        ro.setReadOnly(true);
        // W18-T5 幂等钉：同态重复设置不动作（javadoc 写死——重渲染会整体换新 itemsPanel 子件）
        java.awt.Component t5HeadBefore = ro.itemsPanel.getComponent(0);
        ro.setReadOnly(true);
        assert ro.itemsPanel.getComponent(0) == t5HeadBefore
                : "setReadOnly 同态重复应幂等不动作（不重渲染）";
        assert !ro.okItem(0) && !ro.abnormalItem(1) : "readOnly 未提交态拒改判";
        assert !ro.setAbnormalNote(0, "x") : "readOnly 拒备注";
        assert !ro.submit() : "readOnly 拒提交";
        assert ro.getItemResult(0) == ItemResult.UNCHECKED : "拒改后判定态不动";
        assert countEnabledButtons(ro.itemsPanel) == 0 && !ro.submitBtn.isEnabled()
                : "readOnly 行内钮与提交钮全禁用";
        ro.setReadOnly(false);
        assert ro.okItem(0) : "退出 readOnly 恢复可写";

        // readOnly：submitted 态仍拒（两态均拒——readOnly 比 submitted 更强）
        AstChecklistCard roSub = new AstChecklistCard("提交后只读");
        roSub.setItems(new CheckItem("a"), new CheckItem("b"));
        roSub.okItem(0);
        roSub.okItem(1);
        assert roSub.submit();
        roSub.setReadOnly(true);
        assert !roSub.okItem(0) && !roSub.abnormalItem(0) : "readOnly submitted 态拒改判";
        assert !roSub.setAbnormalNote(0, "x") && !roSub.submit()
                : "readOnly submitted 态拒备注/重复提交";
        // setItems 重置 submitted=false 后 readOnly 持续（统一模式守卫——变异靶）
        roSub.setItems(new CheckItem("c"));
        assert !roSub.isSubmitted() : "重灌复位提交锁";
        assert !roSub.okItem(0) && !roSub.setAbnormalNote(0, "x") && !roSub.submit()
                : "setItems 重置后 readOnly 仍持续（readOnly 更强）";
        roSub.setReadOnly(false);
        assert roSub.okItem(0) : "显式退出 readOnly 后恢复可写";

        // loadResults：按名回显勾选态
        AstChecklistCard lr = new AstChecklistCard("回显点检");
        lr.setItems(new CheckItem("油位"), new CheckItem("气压"), new CheckItem("温度"));
        java.util.Map<String, Boolean> saved = new java.util.LinkedHashMap<String, Boolean>();
        saved.put("油位", Boolean.TRUE);
        saved.put("气压", Boolean.FALSE);
        saved.put("不在档项", Boolean.TRUE);
        saved.put("温度", null);   // W18-T5 值 null 跳过钉：在档名 + null 值 → 保持 UNCHECKED
        assert lr.loadResults(saved) : "loadResults 生效";
        assert lr.getItemResult(0) == ItemResult.OK : "按名回显 true→OK";
        assert lr.getItemResult(1) == ItemResult.ABNORMAL : "按名回显 false→ABNORMAL";
        assert lr.getItemResult(2) == ItemResult.UNCHECKED
                : "在档名值 null 应跳过保持 UNCHECKED（值 null 跳过口径）";
        assert lr.suggestResult() == CheckResult.PENDING : "回显后仍有未检项 → PENDING（建议实时）";
        final int[] lrCalls = {0};
        lr.setOnItemChanged(new java.util.function.BiConsumer<CheckItem, Boolean>() {
            public void accept(CheckItem it, Boolean ok) { lrCalls[0]++; }
        });
        lr.loadResults(saved);
        assert lrCalls[0] == 0 : "loadResults 不触发判定回调（check() 判定路专属）";
        lr.setOnItemChanged(null);
        assert lr.okItem(2) : "补检末项";
        assert lr.suggestResult() == CheckResult.ABNORMAL : "补检后建议刷新为 ABNORMAL";
        assert lr.submit() : "全检提交";
        assert !lr.loadResults(saved) : "submitted 拒回显（提交锁内数据不得改写）";
        AstChecklistCard roLr = new AstChecklistCard("只读回显");
        roLr.setItems(new CheckItem("油位"));
        roLr.setReadOnly(true);
        assert roLr.loadResults(saved) && roLr.getItemResult(0) == ItemResult.OK
                : "readOnly 不拒回显（只读展示卡预灌通道）";
        threw = false;
        try { roLr.loadResults(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "loadResults(null) 应 IAE";

        // ---- ⑧ 双主题烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstChecklistCard smoke = new AstChecklistCard("烟雾点检");
                smoke.setInfo("VMC-850", "CNC-01", "张三");
                smoke.setItems(new CheckItem("液压油位").standard("两刻度线之间"),
                        new CheckItem("气压").standard("0.5±0.05 MPa"));
                smoke.abnormalItem(1);
                smoke.setAbnormalNote(1, "表压偏低");
                smoke.setReadOnly(true);   // W17-T3：只读态烟雾（钮禁用渲染随 AstButton 既有 AA 口径）
                // W18-T1 清偿钉：未检提示/表头/项目次要信息墨色（textSecondary light 卡面
                // 3.08 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "checklist 次级文字墨色", 4.5f);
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

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstChecklistCard host = new AstChecklistCard("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（含 EDT）显式退出——库内既定口径
    }
}
