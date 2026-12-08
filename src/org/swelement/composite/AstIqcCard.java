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
 * 来料检验卡（新场景，批十九）——IQC 抽检判定面板：头部信息行（物料/批次/供应商）+
 * 检验项目表（项目名+规格+方法+[合格][不合格]互斥改判）+ 结论区（自动建议实时刷新 +
 * 让步接收〔仅建议不合格可用〕+ 提交〔全部判定后才可，回调后全卡锁定〕）。聚合：壳 =
 * {@link AstCard}、标签 = {@link AstTag}。
 *
 * <p><b>结论建议</b>：有未判项 → PENDING；全合格 → PASS；任一不合格 → FAIL（此态可
 * {@link #setConcession(true)} 切让步）。提交终值 = concession ? CONCESSION : suggest。
 * 提交后全卡锁定（项目改判与让步均拒）。
 *
 * <p><b>W17-T3 增补</b>：整态灌入 {@link #setResults(ItemResult[], boolean, boolean)}
 * （历史检验单恢复——判定/让步/提交三面一次落位）；撤锁 {@link #reopen()}（撤销提交
 * 单向锁——judge/setConcession 恢复可用）；判定公开回调
 * {@link #setOnItemJudged(BiConsumer)}；只读统一模式 {@link #setReadOnly(boolean)}
 * （比提交锁更强——两态均拒改，重灌后仍持续，reopen 不撤只读）；标题转发
 * {@link #setTitle(String)}（对齐 ui/AstCard 运行时改题口）。
 *
 * <p>用法：
 * <pre>
 *   AstIqcCard card = new AstIqcCard("IQC-20261006-01");
 *   card.setInfo("轴承 6204ZZ", "B-2210", "华东轴承");
 *   card.setItems(
 *           new AstIqcCard.IqcItem("外观").spec("无锈蚀划伤").method("目测"),
 *           new AstIqcCard.IqcItem("外径").spec("φ20+0/-0.01").method("千分尺"));
 *   card.setOnSubmit(new AstIqcCard.SubmitListener() {
 *       public void onSubmit(Verdict v, List&lt;Integer&gt; failIndexes, boolean concession) {
 *           dao.save(v, failIndexes, concession);
 *       }
 *   });
 *   card.passItem(0);
 *   card.failItem(1);
 *   card.setConcession(true);   // 让步接收（可选）
 *   card.submit();              // 全判定才成功；成功后锁定
 * </pre>
 *
 * <p><b>边界申报（V1）</b>：无 AQL 抽样量计算（业务侧）；检验项目不可增删（重灌
 * setItems 复位判定）；提交无二次确认（业务可自加 AstMessageBox.confirm）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstIqcCard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstIqcCard.class);

    /** 检验结论。 */
    public enum Verdict { PENDING, PASS, FAIL, CONCESSION }

    /** 单项目判定态。 */
    public enum ItemResult { UNTESTED, PASS, FAIL }

    /** 检验项目 schema（链式）。 */
    public static final class IqcItem {
        /** 项目名（必填）。 */
        private final String name;
        /** 规格要求（可空）。 */
        private String spec;
        /** 检验方法（可空）。 */
        private String method;

        /**
         * 构造项目。
         *
         * @param name 项目名，null 或空串抛 IllegalArgumentException
         */
        public IqcItem(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("item name must not be null or empty");
            }
            this.name = name;
        }

        /** @return 项目名 */
        public String getName() { return name; }
        /** @return 规格要求（null = 未设） */
        public String getSpec() { return spec; }
        /** @return 检验方法（null = 未设） */
        public String getMethod() { return method; }

        /** 设规格要求（链式）。 */
        public IqcItem spec(String s) { this.spec = s; return this; }
        /** 设检验方法（链式）。 */
        public IqcItem method(String m) { this.method = m; return this; }
    }

    /** 提交回调（全部判定后 submit 才触发；verdict 为终值）。 */
    public interface SubmitListener {
        /**
         * 提交。
         *
         * @param v 终值结论（concession ? CONCESSION : suggest）
         * @param failIndexes 不合格项目下标（升序）
         * @param concession 是否让步
         */
        void onSubmit(Verdict v, List<Integer> failIndexes, boolean concession);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 信息行宿主。 */
    private final JPanel infoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 2));
    /** 项目行宿主。 */
    private final JPanel itemsPanel = new JPanel();
    /** 结论 tag。 */
    private AstTag verdictTag;
    /** 结论条宿主（显式重绘用）。 */
    private JComponent verdictBar;
    /** 未判提示标签。 */
    private final JLabel untestedLabel = new JLabel();
    /** 让步钮。 */
    private AstButton concessionBtn;
    /** 提交钮。 */
    private AstButton submitBtn;
    /** 项目数据。 */
    private final List<IqcItem> items = new ArrayList<IqcItem>();
    /** 项目判定态（与 items 同序）。 */
    private final List<ItemResult> results = new ArrayList<ItemResult>();
    /** 信息三字段。 */
    private String material = "", batch = "", supplier = "";
    /** 让步开关。 */
    private boolean concession;
    /** 提交锁定。 */
    private boolean submitted;
    /** 只读模式（W17-T3 统一模式——比 submitted 更强：两态均拒改，重灌后仍持续）。 */
    private boolean readOnly;
    /** 提交回调。 */
    private SubmitListener onSubmit;
    /** 项目判定变化公开回调（W17-T3；null = 未配/清除）。 */
    private java.util.function.BiConsumer<IqcItem, ItemResult> onItemJudged;

    /**
     * 构造检验卡。
     *
     * @param title 卡标题（检验单号），null 或空串抛 IllegalArgumentException
     */
    public AstIqcCard(String title) {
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
        body.add(buildVerdictBar());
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

    /** 结论条：建议 tag + 未判提示 + 让步钮 + 提交钮。 */
    private JComponent buildVerdictBar() {
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        verdictBar = bar;
        bar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        verdictTag = new AstTag(verdictText(Verdict.PENDING), AstTag.Type.WARNING, false);
        left.add(verdictTag);
        untestedLabel.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        untestedLabel.setForeground(theme().getTextRegular());
        left.add(untestedLabel);
        bar.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        concessionBtn = new AstButton(AstMessages.get("iqc.btn-concession"),
                AstButton.Type.DEFAULT, false);
        concessionBtn.setTextStyle(true);
        concessionBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setConcession(!concession);
            }
        });
        right.add(concessionBtn);
        submitBtn = new AstButton(AstMessages.get("iqc.btn-submit"), AstButton.Type.PRIMARY, false);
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
     * @param material 物料（null 归一空串）
     * @param batch 批次
     * @param supplier 供应商
     * @return this（链式）
     */
    public AstIqcCard setInfo(String material, String batch, String supplier) {
        this.material = material == null ? "" : material;
        this.batch = batch == null ? "" : batch;
        this.supplier = supplier == null ? "" : supplier;
        renderInfo();
        return this;
    }

    /** 信息行重建（空字段跳过）。 */
    private void renderInfo() {
        infoPanel.removeAll();
        appendInfo(AstMessages.get("iqc.info.material"), material);
        appendInfo(AstMessages.get("iqc.info.batch"), batch);
        appendInfo(AstMessages.get("iqc.info.supplier"), supplier);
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
     * 检验项目全量写入（判定态复位为全未判、让步与提交锁解除——新检验单语义）。
     * <b>只读不复位</b>（W17-T3 统一模式守卫）：{@link #setReadOnly(boolean)} 比提交锁
     * 更强——重灌新单后 readOnly 仍持续，恢复可写需显式 {@code setReadOnly(false)}。
     *
     * @param newItems 项目（≥1，元素 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstIqcCard setItems(IqcItem... newItems) {
        if (newItems == null || newItems.length == 0) {
            throw new IllegalArgumentException("items must not be empty");
        }
        for (IqcItem i : newItems) {
            if (i == null) throw new IllegalArgumentException("item must not be null");
        }
        items.clear();
        results.clear();
        items.addAll(Arrays.asList(newItems));
        for (int i = 0; i < items.size(); i++) results.add(ItemResult.UNTESTED);
        submitted = false;
        concession = false;
        renderItems();
        return this;
    }

    /** @return 项目数 */
    public int getItemCount() { return items.size(); }

    /** @return 未判定项目数 */
    public int getUntestedCount() {
        int n = 0;
        for (ItemResult r : results) {
            if (r == ItemResult.UNTESTED) n++;
        }
        return n;
    }

    // ==================== 判定与结论 ====================

    /**
     * 判定第 i 项合格（行内钮同路；submitted 后拒绝）。
     *
     * @param i 下标
     * @return true 生效；越界/锁定 false
     */
    public boolean passItem(int i) { return judge(i, ItemResult.PASS); }

    /**
     * 判定第 i 项不合格。
     *
     * @param i 下标
     * @return true 生效；越界/锁定 false
     */
    public boolean failItem(int i) { return judge(i, ItemResult.FAIL); }

    /** 判定落地（改判自由；concession 随 FAIL→非 FAIL 自动清除）。W17-T3：readOnly 与
     *  submitted 两态均拒；生效即通知 {@link #onItemJudged}（判定动作语义——同值重判也
     *  通知；{@link #setResults} 整态灌入不经此，不通知）。 */
    private boolean judge(int i, ItemResult r) {
        if (i < 0 || i >= results.size() || submitted || readOnly) return false;
        results.set(i, r);
        if (r != ItemResult.FAIL) concession = false;   // 让步仅挂在不合格结论上
        renderItems();
        notifyItemJudged(items.get(i), r);
        return true;
    }

    /**
     * 第 i 项判定态。
     *
     * @param i 下标
     * @return 判定态；越界 UNTESTED
     */
    public ItemResult getItemResult(int i) {
        if (i < 0 || i >= results.size()) return ItemResult.UNTESTED;
        return results.get(i);
    }

    /**
     * 结论建议（实时）：有未判 → PENDING；全合格 → PASS；任一不合格 → FAIL。
     *
     * @return 建议结论
     */
    public Verdict suggestVerdict() {
        if (items.isEmpty() || getUntestedCount() > 0) return Verdict.PENDING;   // 空集 vacuous-PASS 排除（审查 B1）
        for (ItemResult r : results) {
            if (r == ItemResult.FAIL) return Verdict.FAIL;
        }
        return Verdict.PASS;
    }

    /**
     * 让步开关（仅建议 FAIL 时可开；改判脱离 FAIL 自动关；submitted 后拒绝；
     * W17-T3 readOnly 同拒——两态均拒写口径）。
     *
     * @param b true 让步
     * @return true 生效
     */
    public boolean setConcession(boolean b) {
        if (submitted || readOnly) return false;
        if (b && suggestVerdict() != Verdict.FAIL) return false;
        this.concession = b;
        renderItems();
        return true;
    }

    /** @return 是否让步 */
    public boolean isConcession() { return concession; }

    /**
     * 提交（全部判定才成功；成功后回调 + 全卡锁定；verdict 终值 = concession?CONCESSION:suggest）。
     * W17-T3：readOnly 态拒绝（只读卡不得落提交锁——回显展示卡不是可提交单）。
     *
     * @return true 成功；有未判/已提交/只读 false
     */
    public boolean submit() {
        if (readOnly || submitted || items.isEmpty() || getUntestedCount() > 0) return false;   // 空检验单不可提交（审查 B1）
        submitted = true;
        renderItems();
        if (onSubmit != null) {
            List<Integer> fails = new ArrayList<Integer>();
            for (int i = 0; i < results.size(); i++) {
                if (results.get(i) == ItemResult.FAIL) fails.add(i);
            }
            onSubmit.onSubmit(concession ? Verdict.CONCESSION : suggestVerdict(), fails, concession);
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

    // ==================== W17-T3：整态灌入 / 撤锁 / 判定回调 / 只读 / 标题转发 ====================

    /**
     * 整态灌入（W17-T3——历史检验单恢复）：判定态数组 + 让步 + 提交锁三面一次落位，
     * 生效后渲染同步（判定钮随提交态禁用、结论条刷新）。<b>在档一致性契约（写死，
     * 违者抛 IllegalArgumentException 且整卡不动）</b>：数组长度 == {@link #getItemCount()}
     * （先 {@link #setItems(IqcItem...)} 建单）、元素非 null；{@code newConcession=true}
     * 要求灌入后有 FAIL 项（让步仅挂不合格结论，与 {@link #setConcession(boolean)} 门禁
     * 同口径）；{@code newSubmitted=true} 要求灌入后无 UNTESTED 项（提交前提全判，与
     * {@link #submit()} 门禁同口径）。空卡（未建单）抛 IAE。
     *
     * <p><b>锁语义</b>：整态恢复覆盖提交锁（{@code newSubmitted=false} 即解锁——与
     * {@link #setItems(IqcItem...)} 重灌复位同语义家族）；<b>readOnly 不拒</b>——只读
     * 展示卡的恢复通道（与 {@link #passItem(int)} 交互写路相反）；<b>不触发</b>
     * {@link #setOnItemJudged}（状态恢复非判定动作）。全量替换外无逐项写口——
     * 灌入粒度即整单。</p>
     *
     * @param newResults    判定态数组（与项目同序同长，元素非 null）
     * @param newConcession 让步开关（true 需有 FAIL 项）
     * @param newSubmitted  提交锁（true 需全判）
     * @return this（链式）
     * @throws IllegalArgumentException 数组 null / 空卡 / 长度不匹配 / 含 null 元素 /
     *         让步-FAIL 不一致 / 提交-全判不一致时抛出
     */
    public AstIqcCard setResults(ItemResult[] newResults, boolean newConcession, boolean newSubmitted) {
        if (newResults == null) throw new IllegalArgumentException("results must not be null");
        if (items.isEmpty()) throw new IllegalArgumentException("setResults 前先 setItems 建单");
        if (newResults.length != items.size()) {
            throw new IllegalArgumentException("results length " + newResults.length
                    + " != items " + items.size());
        }
        int untested = 0;
        boolean hasFail = false;
        for (ItemResult r : newResults) {
            if (r == null) throw new IllegalArgumentException("result must not be null");
            if (r == ItemResult.UNTESTED) untested++;
            if (r == ItemResult.FAIL) hasFail = true;
        }
        if (newConcession && !hasFail) {
            throw new IllegalArgumentException("concession=true requires a FAIL result");
        }
        if (newSubmitted && untested > 0) {
            throw new IllegalArgumentException("submitted=true requires all judged, got "
                    + untested + " untested");
        }
        results.clear();
        results.addAll(Arrays.asList(newResults));
        concession = newConcession;
        submitted = newSubmitted;
        renderItems();
        return this;
    }

    /**
     * 撤销提交单向锁（W17-T3——提交后的解锁口）：submitted 回 false，行内判定钮与让步钮
     * 恢复可用、提交钮随门禁重新收敛——<b>reopen 后 judge（passItem/failItem）与
     * setConcession 恢复可用</b>（javadoc 写死与两拒绝语义的关系）。<b>只撤锁不改数据</b>：
     * 判定态与让步保留（复检改判场景——改完再 {@link #submit()} 重提）。未提交态调用
     * no-op 返回 false。本方法撤的只是提交锁——{@link #setReadOnly(boolean)} 只读不受
     * reopen 影响（撤锁非改判；撤后 readOnly 仍拒一切写路，见 setReadOnly javadoc）。
     *
     * @return true 状态变化（原已提交）；false 本就未提交
     */
    public boolean reopen() {
        if (!submitted) return false;
        submitted = false;
        renderItems();
        return true;
    }

    /**
     * 设项目判定变化公开回调（W17-T3，挂在 judge() 私有判定落点上——程序
     * {@link #passItem(int)}/{@link #failItem(int)} 与行内钮点击同路统一覆盖）。每次判定
     * 生效即通知——同值重判也通知（判定动作语义，不去重）；越界拒绝不通知。负载为
     * <b>(在档 {@link IqcItem} 规范引用, 判定态)</b>：item 非拷贝（业务以引用同一性对位
     * 在档项）。回调异常经 AstLog 留痕不外抛，判定生效与渲染联动不受扰（W13-T1
     * 广播留痕先例）。{@link #setResults(ItemResult[], boolean, boolean)} 整态灌入<b>不</b>
     * 触发本回调（状态恢复非判定动作）。传 {@code null} 清除回调。
     *
     * @param cb 判定回调（null = 清除）
     */
    public void setOnItemJudged(java.util.function.BiConsumer<IqcItem, ItemResult> cb) {
        this.onItemJudged = cb;
    }

    /**
     * 只读模式（W17-T3 统一模式，与 AstChecklistCard 同口径）：开启后<b>用户交互与程序
     * 写路全拒</b>——判定（passItem/failItem）、让步（setConcession）、提交一概 false，
     * 行内钮/让步钮/提交钮禁用。<b>与既有单向提交锁的调和（写死）</b>：readOnly 比
     * submitted 更强——submitted 两态均拒改（未提交态与已提交态都拒）；
     * {@link #setItems(IqcItem...)} 重灌复位 submitted=false 后 <b>readOnly 仍持续</b>；
     * {@link #reopen()} 撤提交锁<b>不</b>撤只读（撤后写路仍全拒），恢复可写需显式
     * {@code setReadOnly(false)}。幂等（同态重复设置不动作）。只读态不新增灰字文案
     * （禁用钮渲染走 AstButton 既有 AA 自检口径）。
     *
     * @param ro true 设为只读
     */
    public void setReadOnly(boolean ro) {
        if (this.readOnly == ro) return;
        this.readOnly = ro;
        renderItems();   // 判定钮/让步钮/提交钮可用性随只读态收敛（syncVerdictBar 同路）
    }

    /**
     * 运行时更新卡标题（W17-T3 补转发——composite 未转发 ui/AstCard 运行时改题口，
     * 此前改标题只能销毁重建）：直转 {@link AstCard#setTitle}（W10-T1 既有，标题自绘
     * 无标题子标签，null 归一空串同口径）。
     *
     * @param t 新标题，null 归一空串
     * @return this（链式）
     */
    public AstIqcCard setTitle(String t) {
        card.setTitle(t);
        return this;
    }

    /** 项目判定回调通知（W17-T3）：负载为 (在档规范引用, 判定态)；回调异常 AstLog
     *  留痕不外抛（渲染联动不受扰，W13-T1 广播留痕先例）。 */
    private void notifyItemJudged(IqcItem item, ItemResult r) {
        java.util.function.BiConsumer<IqcItem, ItemResult> cb = onItemJudged;
        if (cb == null) return;
        try {
            cb.accept(item, r);
        } catch (RuntimeException e) {
            LOG.warn("onItemJudged listener threw: " + e);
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
        // 表头行
        itemsPanel.add(headerRow());
        for (int i = 0; i < items.size(); i++) {
            itemsPanel.add(itemRow(i));
        }
        syncVerdictBar();
        itemsPanel.revalidate();
        itemsPanel.repaint();
    }

    /** 表头行：项目/规格/方法/判定 四列标签。 */
    private JComponent headerRow() {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(headLabel(AstMessages.get("iqc.col-item")));
        left.add(headLabel(AstMessages.get("iqc.col-spec")));
        left.add(headLabel(AstMessages.get("iqc.col-method")));
        row.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(headLabel(AstMessages.get("iqc.btn-pass") + "/"
                + AstMessages.get("iqc.btn-fail")));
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

    /** 项目行：名称加粗 + 规格/方法次要 + [合格][不合格] 双钮（互斥态、锁定禁用）。 */
    private JComponent itemRow(final int idx) {
        IqcItem it = items.get(idx);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        JLabel name = new JLabel(it.getName());
        name.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        name.setForeground(theme().getTextPrimary());
        left.add(name);
        appendSecondary(left, it.getSpec());
        appendSecondary(left, it.getMethod());
        row.add(left, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        right.setOpaque(false);
        right.add(judgeButton(idx, ItemResult.PASS));
        right.add(judgeButton(idx, ItemResult.FAIL));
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
        // （一处墨色服务规格/方法两视觉行）
        l.setForeground(theme().getTextRegular());
        p.add(l);
    }

    /** 判定钮（实心 = 当前判定；点击改判；锁定/只读禁用）。 */
    private AstButton judgeButton(final int idx, final ItemResult r) {
        boolean selected = results.get(idx) == r;
        AstButton b = new AstButton(r == ItemResult.PASS
                ? AstMessages.get("iqc.btn-pass") : AstMessages.get("iqc.btn-fail"),
                r == ItemResult.PASS ? AstButton.Type.SUCCESS : AstButton.Type.DANGER,
                !selected);   // 第三参 = plain 弱化态：选中者实心、未选者描边（审查 B7 传参倒置修正）
        b.setEnabled(!submitted && !readOnly);   // 锁定/只读禁点不只靠 judge() 静默拒（审查 B3）
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (r == ItemResult.PASS) passItem(idx); else failItem(idx);
            }
        });
        return b;
    }

    /** 结论条刷新（tag 色档重建 + 未判提示 + 让步/提交可用性；显式重绘——审查 B5）。 */
    private void syncVerdictBar() {
        if (verdictTag == null || concessionBtn == null || submitBtn == null) return;   // 兜底：字段未就绪时无 UI 可刷新（构造失败已由 failConstruction 摘监听）
        Verdict v = concession ? Verdict.CONCESSION : suggestVerdict();
        if (verdictTag.getParent() != null) {
            java.awt.Container p = verdictTag.getParent();
            p.remove(verdictTag);   // AstTag 无 setType——移除重建（父容器引用即刻放手可回收）
            verdictTag = new AstTag(verdictText(v), verdictTagType(v), false);
            p.add(verdictTag, 0);
            p.revalidate();
            p.repaint();
        }
        int untested = getUntestedCount();
        untestedLabel.setText(untested > 0
                ? AstMessages.getFmt("iqc.untested-hint", untested)
                : (submitted ? AstMessages.get("iqc.submitted") : ""));
        concessionBtn.setVisible(!submitted && suggestVerdict() == Verdict.FAIL);
        concessionBtn.setEnabled(!readOnly);   // W17-T3：只读禁点（可见性仍归 FAIL 结论与提交态管）
        concessionBtn.setText((concession ? "✓ " : "") + AstMessages.get("iqc.btn-concession"));
        submitBtn.setEnabled(!submitted && !readOnly && untested == 0 && !items.isEmpty());
        if (verdictBar != null) {
            verdictBar.revalidate();   // setEnabled 不触发重绘，显式收敛（审查 B5）
            verdictBar.repaint();
        }
    }

    /** 结论名（i18n）。 */
    private static String verdictText(Verdict v) {
        switch (v) {
            case PASS: return AstMessages.get("iqc.verdict.pass");
            case FAIL: return AstMessages.get("iqc.verdict.fail");
            case CONCESSION: return AstMessages.get("iqc.verdict.concession");
            case PENDING:
            default: return AstMessages.get("iqc.verdict.pending");
        }
    }

    /** 结论→tag 色档。 */
    private static AstTag.Type verdictTagType(Verdict v) {
        switch (v) {
            case PASS: return AstTag.Type.SUCCESS;
            case FAIL: return AstTag.Type.DANGER;
            case CONCESSION: return AstTag.Type.INFO;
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

    /** 自检辅助：按文字找按钮（第 n 个同名者）。 */
    private static AstButton findButton(Component c, String text, int nth, int[] seen) {
        if (c instanceof AstButton && text.equals(((AstButton) c).getText())) {
            if (seen[0]++ == nth) return (AstButton) c;
        }
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                AstButton found = findButton(child, text, nth, seen);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * 自检（批十九 RED 先行——renderItems 留桩跑红后转绿）：构造/IqcItem IAE/info 跳空/
     * 项目判定（含改判 + 越界 + 锁定后拒绝）/结论建议三态实时/让步门禁（仅 FAIL 可开 +
     * 改判自动关 + 锁定拒）/提交（有未判 false → 全判 true + 回调终值与失败索引 + 锁定全拒）/
     * setItems 复位/行内钮同路/双主题烟雾。EDT 岛。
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
        System.out.println("AstIqcCard self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 IqcItem IAE ----
        threw = false;
        try { new AstIqcCard(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstIqcCard(null) 应 IAE";
        threw = false;
        try { new IqcItem(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "IqcItem(空白) 应 IAE";
        IqcItem probe = new IqcItem("外观").spec("无锈蚀").method("目测");
        assert "外观".equals(probe.getName()) && "无锈蚀".equals(probe.getSpec())
                && "目测".equals(probe.getMethod()) : "IqcItem 链式";

        // ---- ② 装配 + info 空字段跳过 ----
        AstIqcCard card = new AstIqcCard("IQC-20261006-01");
        threw = false;
        try { card.setItems(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems() 空 IAE";
        threw = false;
        try { card.setItems(new IqcItem("a"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems 含 null IAE";
        card.setInfo("轴承 6204ZZ", "B-2210", null);
        assert countDescendants(card.infoPanel, JLabel.class) == 2 : "空 supplier 跳行, got "
                + countDescendants(card.infoPanel, JLabel.class);
        card.setItems(
                new IqcItem("外观").spec("无锈蚀划伤").method("目测"),
                new IqcItem("外径").spec("φ20+0/-0.01").method("千分尺"),
                new IqcItem("径向游隙").spec("0.005-0.015"));
        assert card.getItemCount() == 3 && card.getUntestedCount() == 3 : "三项目全未判";
        assert countDescendants(card.itemsPanel, AstButton.class) == 6 : "三行各双判定钮, got "
                + countDescendants(card.itemsPanel, AstButton.class);

        // ---- ③ 判定与建议实时 ----
        assert card.suggestVerdict() == Verdict.PENDING : "有未判 PENDING";
        assert !card.submit() : "有未判提交拒绝";
        assert card.passItem(0) && card.passItem(1) : "判定 0/1 合格";
        assert card.getUntestedCount() == 1 && card.suggestVerdict() == Verdict.PENDING : "仍 PENDING";
        assert !card.passItem(9) && !card.failItem(-1) : "越界拒绝";
        assert !card.setConcession(true) : "PENDING 不可让步";
        assert card.failItem(2) : "判定 2 不合格";
        assert card.suggestVerdict() == Verdict.FAIL : "任一不合格 FAIL";
        assert card.setConcession(true) && card.isConcession() : "FAIL 可让步";
        assert card.passItem(2) : "改判合格";
        assert !card.isConcession() : "脱离 FAIL 让步自动关";
        assert card.suggestVerdict() == Verdict.PASS : "全合格 PASS";

        // ---- ④ 提交：门禁 + 回调终值 + 锁定 ----
        final List<Object[]> submitted = new ArrayList<Object[]>();
        card.setOnSubmit(new SubmitListener() {
            public void onSubmit(Verdict v, List<Integer> fails, boolean concession) {
                submitted.add(new Object[]{v, fails, concession});
            }
        });
        card.failItem(1);
        assert card.suggestVerdict() == Verdict.FAIL;
        assert card.submit() : "全判定提交成功";
        assert submitted.size() == 1 && submitted.get(0)[0] == Verdict.FAIL
                && ((List<?>) submitted.get(0)[1]).equals(Arrays.asList(1))
                && Boolean.FALSE.equals(submitted.get(0)[2]) : "回调终值/失败索引/非让步";
        assert card.isSubmitted() : "锁定";
        assert !card.passItem(0) && !card.failItem(0) : "锁定后改判拒";
        assert !card.setConcession(true) : "锁定后让步拒";
        assert !card.submit() : "重复提交拒";

        // ---- ⑤ 让步提交路径 + setItems 复位 ----
        card.setItems(new IqcItem("a"), new IqcItem("b"));
        assert !card.isSubmitted() && card.getUntestedCount() == 2 : "重灌复位";
        card.failItem(0);
        card.passItem(1);
        assert card.setConcession(true) : "FAIL 让步开";
        assert card.submit();
        assert submitted.size() == 2 && submitted.get(1)[0] == Verdict.CONCESSION
                && Boolean.TRUE.equals(submitted.get(1)[2]) : "让步终值 CONCESSION";

        // ---- ⑥ 行内钮同路 ----
        card.setItems(new IqcItem("x"));
        int[] seen = {0};
        AstButton passBtn = findButton(card, AstMessages.get("iqc.btn-pass"), 0, seen);
        assert passBtn != null : "项目行合格钮可达";
        passBtn.doClick();
        assert card.getItemResult(0) == ItemResult.PASS : "行内钮同路判定";

        // ---- ⑥b 复审补测（批二十）：空项目卡不可提交 / 锁定后判定钮禁用 ----
        AstIqcCard empty = new AstIqcCard("空单");
        assert empty.suggestVerdict() == Verdict.PENDING : "空项目建议 PENDING（vacuous-PASS 排除，审查 B1）";
        assert !empty.submit() : "空检验单不可提交";
        assert !empty.submitBtn.isEnabled() : "空单提交钮禁用";
        card.setItems(new IqcItem("锁定探针"));
        card.passItem(0);
        card.submit();
        int[] seen2 = {0};
        AstButton lockedPass = findButton(card, AstMessages.get("iqc.btn-pass"), 0, seen2);
        assert lockedPass != null && !lockedPass.isEnabled() : "锁定后判定钮应禁用（审查 B3）";

        // ---- ⑥c W17-T3：整态灌入 setResults + reopen 撤锁 + 判定回调 + readOnly + setTitle ----
        AstIqcCard w17 = new AstIqcCard("W17 检验");
        // setTitle 补转发（ui/AstCard W10-T1 既有运行时改题口——composite 补通道）
        assert w17.setTitle("IQC-NEW-01") == w17 : "setTitle 链式";
        assert "IQC-NEW-01".equals(w17.card.getTitle())
                : "setTitle 补转发落 ui/AstCard（标题自绘数据源）";
        assert "".equals(w17.setTitle(null).card.getTitle())
                : "setTitle(null) 归一空串（ui/AstCard 同口径）";

        // setResults 整态灌入：判定/让步/提交三面断言
        w17.setItems(new IqcItem("外观"), new IqcItem("外径"), new IqcItem("游隙"));
        assert w17.setResults(new ItemResult[]{ItemResult.PASS, ItemResult.FAIL, ItemResult.PASS},
                true, false) == w17 : "setResults 链式";
        assert w17.getItemResult(0) == ItemResult.PASS && w17.getItemResult(1) == ItemResult.FAIL
                && w17.getItemResult(2) == ItemResult.PASS : "setResults 判定态灌入";
        assert w17.isConcession() : "setResults 让步灌入（FAIL 结论可让步）";
        assert !w17.isSubmitted() : "setResults 未提交态灌入";
        assert w17.suggestVerdict() == Verdict.FAIL : "灌入后建议实时";
        // 提交态整态灌入（历史单回显）
        assert w17.setResults(new ItemResult[]{ItemResult.PASS, ItemResult.FAIL, ItemResult.FAIL},
                true, true) == w17 : "提交态整态灌入";
        assert w17.isSubmitted() && w17.isConcession() : "提交/让步态落位";
        int[] w17seen = {0};
        AstButton w17btn = findButton(w17, AstMessages.get("iqc.btn-pass"), 0, w17seen);
        assert w17btn != null && !w17btn.isEnabled()
                : "整态灌入提交态后判定钮禁用（渲染同步）";
        // 一致性契约 IAE
        w17.setItems(new IqcItem("外观"), new IqcItem("外径"), new IqcItem("游隙"));
        threw = false;
        try { w17.setResults(new ItemResult[]{ItemResult.PASS}, false, false); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "长度不匹配 IAE";
        threw = false;
        try { w17.setResults(null, false, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 数组 IAE";
        threw = false;
        try { w17.setResults(new ItemResult[]{ItemResult.PASS, null, ItemResult.PASS}, false, false); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 元素 IAE";
        threw = false;
        try { w17.setResults(new ItemResult[]{ItemResult.PASS, ItemResult.PASS, ItemResult.PASS},
                true, false); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "concession=true 而无 FAIL 应 IAE（让步仅挂不合格结论）";
        threw = false;
        try { w17.setResults(new ItemResult[]{ItemResult.PASS, ItemResult.UNTESTED, ItemResult.PASS},
                false, true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "submitted=true 而有未判应 IAE（提交前提全判）";
        AstIqcCard emptyW17 = new AstIqcCard("空单灌入");
        threw = false;
        try { emptyW17.setResults(new ItemResult[]{ItemResult.PASS}, false, false); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空卡 setResults 应 IAE（先 setItems 建单）";

        // reopen：撤销提交单向锁（judge/setConcession 恢复可用——非只读时）
        w17.setItems(new IqcItem("外观"), new IqcItem("外径"));
        w17.passItem(0);
        w17.failItem(1);
        assert w17.setConcession(true) && w17.submit() : "前置：FAIL 让步提交";
        assert !w17.setConcession(false) : "提交锁内让步拒（既有语义）";
        assert w17.reopen() : "reopen 生效（原已提交）";
        assert !w17.isSubmitted() : "reopen 后 submitted 回 false";
        assert w17.isConcession() && w17.getItemResult(1) == ItemResult.FAIL
                : "reopen 只撤锁不改数据（判定态与让步保留）";
        assert w17.setConcession(false) : "reopen 后让步恢复可用";
        assert w17.passItem(1) : "reopen 后判定恢复可用";
        assert !w17.reopen() : "未提交态 reopen no-op（返回 false）";

        // setOnItemJudged：passItem/failItem 回调 (item, 判定态)
        AstIqcCard cb = new AstIqcCard("回调检验");
        IqcItem cbItem0 = new IqcItem("外观");
        cb.setItems(cbItem0, new IqcItem("外径"));
        final List<String> judgings = new ArrayList<String>();
        final List<IqcItem> judgedPayloads = new ArrayList<IqcItem>();   // W18-T5 身份断言捕获
        cb.setOnItemJudged(new java.util.function.BiConsumer<IqcItem, ItemResult>() {
            public void accept(IqcItem it, ItemResult r) {
                judgedPayloads.add(it);
                judgings.add(it.getName() + "=" + r);
            }
        });
        cb.passItem(0);
        assert judgings.equals(Arrays.asList("外观=PASS")) : "passItem → 回调, got " + judgings;
        // W18-T5 身份断言（名称串断言偏弱——同名牌不同实例也能骗过）：负载须为在档
        // IqcItem 同一引用（与 ChecklistCard「引用同一性对位」同口径）
        assert judgedPayloads.get(0) == cbItem0
                : "判定回调负载 item 应为在档项同一引用（非同名牌拷贝）, got " + judgedPayloads.get(0);
        cb.failItem(0);
        assert judgings.equals(Arrays.asList("外观=PASS", "外观=FAIL")) : "failItem → 回调";
        cb.failItem(0);
        assert judgings.size() == 3 : "同值重判仍通知（判定动作语义）";
        cb.passItem(9);
        assert judgings.size() == 3 : "越界不通知";
        cb.setOnItemJudged(new java.util.function.BiConsumer<IqcItem, ItemResult>() {
            public void accept(IqcItem it, ItemResult r) { throw new RuntimeException("boom"); }
        });
        assert cb.failItem(1) && cb.getItemResult(1) == ItemResult.FAIL
                : "回调异常留痕不炸（判定生效与渲染联动不受扰，W13-T1 先例）";
        cb.setOnItemJudged(null);
        assert cb.passItem(1) : "null 清除回调后判定照常";
        final int[] cbCalls = {0};
        cb.setOnItemJudged(new java.util.function.BiConsumer<IqcItem, ItemResult>() {
            public void accept(IqcItem it, ItemResult r) { cbCalls[0]++; }
        });
        cb.setResults(new ItemResult[]{ItemResult.FAIL, ItemResult.FAIL}, false, false);
        assert cbCalls[0] == 0 : "setResults 不触发判定回调（judge() 判定路专属）";
        cb.setOnItemJudged(null);

        // readOnly：未提交态拒改（判定/让步/提交全拒 + 钮禁用）
        w17.setItems(new IqcItem("a"), new IqcItem("b"));
        w17.setReadOnly(true);
        // W18-T5 幂等钉：同态重复设置不动作（javadoc 写死——重渲染会整体换新 itemsPanel 子件）
        java.awt.Component t5IqcHeadBefore = w17.itemsPanel.getComponent(0);
        w17.setReadOnly(true);
        assert w17.itemsPanel.getComponent(0) == t5IqcHeadBefore
                : "setReadOnly 同态重复应幂等不动作（不重渲染）";
        assert !w17.passItem(0) && !w17.failItem(1) : "readOnly 未提交态拒判定";
        assert !w17.setConcession(true) : "readOnly 拒让步";
        assert !w17.submit() : "readOnly 拒提交";
        assert w17.getItemResult(0) == ItemResult.UNTESTED : "拒改后判定态不动";
        int[] roSeen = {0};
        AstButton roBtn = findButton(w17, AstMessages.get("iqc.btn-pass"), 0, roSeen);
        assert roBtn != null && !roBtn.isEnabled() && !w17.submitBtn.isEnabled()
                : "readOnly 判定钮与提交钮禁用";
        // readOnly 不拒整态灌入（只读展示卡恢复通道）
        assert w17.setResults(new ItemResult[]{ItemResult.FAIL, ItemResult.FAIL}, false, false) == w17
                : "readOnly 不拒 setResults（只读展示卡恢复通道）";
        assert w17.concessionBtn.isVisible() && !w17.concessionBtn.isEnabled()
                : "readOnly 让步钮可见但禁用（FAIL 结论态）";
        // readOnly：submitted 态仍拒；reopen 不撤 readOnly（readOnly 更强）
        w17.setItems(new IqcItem("a"), new IqcItem("b"));
        w17.setReadOnly(false);   // 先回可写完成提交（再进只读钉两态调和）
        w17.passItem(0);
        w17.passItem(1);
        assert w17.submit();
        w17.setReadOnly(true);
        assert !w17.passItem(0) && !w17.setConcession(true) : "readOnly submitted 态拒判定/让步";
        assert w17.reopen() : "readOnly 不拒 reopen（撤锁非改判）";
        assert !w17.isSubmitted() && !w17.passItem(0)
                : "reopen 后 readOnly 仍拒判定（readOnly 比 submitted 强）";
        w17.setReadOnly(false);
        assert w17.passItem(0) : "退出 readOnly 恢复";
        // setItems 重置后 readOnly 持续（统一模式守卫——变异靶，与 Checklist 同口径）
        w17.setReadOnly(true);
        w17.setItems(new IqcItem("fresh"));
        assert !w17.isSubmitted() : "重灌复位提交锁";
        assert !w17.passItem(0) && !w17.submit() : "setItems 重置后 readOnly 仍持续";
        w17.setReadOnly(false);
        assert w17.passItem(0) : "显式退出后恢复";

        // ---- ⑦ 双主题烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstIqcCard smoke = new AstIqcCard("烟雾");
                smoke.setInfo("m", "b", "s");
                smoke.setItems(new IqcItem("i1").spec("s1"), new IqcItem("i2"));
                smoke.setResults(new ItemResult[]{ItemResult.FAIL, ItemResult.PASS}, true, true);
                smoke.setReadOnly(true);   // W17-T3：整态灌入+只读态烟雾（禁用渲染随 AstButton 既有 AA 口径）
                // W18-T1 清偿钉：未判提示/表头/项目次要信息墨色（textSecondary light 卡面
                // 3.08 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "iqc 次级文字墨色", 4.5f);
                smoke.setSize(380, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        380, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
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
        AstIqcCard host = new AstIqcCard("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（按钮动画通道 + EDT）显式退出——库内既定口径
    }
}
