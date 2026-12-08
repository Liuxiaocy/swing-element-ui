package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstStyledLabel;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.FormValueProvider;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 工单报工台（组合层，场景后缀 <b>Page</b>，批四 MES 领域深水区·spec §批四追加）：
 * 三区上下（BorderLayout）——顶部<b>工单卡</b>（{@link #setWorkOrder} 后
 * {@link AstDescriptions}〔工单号/物料/计划数/已完成数〕+ {@link AstProgress}
 * 完成百分比条）+ 中部<b>报工表单</b>（内嵌 {@link AstDynamicForm} 五字段：
 * 工位/班组 SELECT + 合格/不良/报废 NUMBER，附 PRIMARY「报工」按钮）+
 * 底部<b>今日报工</b>（{@link AstTable} 六列 + 汇总行三颗 {@link AstStatistic}
 * 累计合格/不良/报废）——「领一张工单、连班报工、收班看账」场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstWorkOrderReportPage page = new AstWorkOrderReportPage();
 *   page.setWorkOrder(new WorkOrder("WO-2026-0901", "轴承座 BT-200", 500, 132));
 *   page.setStations(stations);                       // 工位下拉数据源
 *   page.setTeams(teams);                             // 班组下拉
 *   page.setReportListener((entry, summary) -&gt; mes.submit(entry, summary));
 *   // 操作工连报：填五字段 →「报工」→ 回调 + 入列 + 数字清零（工位/班组保留）
 *   page.addReport(new ReportEntry("09:30:00", "OP10", 60, 2, 1, "甲班"));  // 程序补录路
 * </pre></p>
 *
 * <p><b>校验与提交语义（读源裁定）</b>：</p>
 * <ul>
 *   <li><b>数字 ≥ 0（字段规则）</b>：三个 NUMBER 字段挂正则规则 {@code \d+}
 *       （AstDynamicForm.FieldSpec.regex）——AstInputNumber 底值可为负
 *       （DynamicForm 既有 min=-1e12），负值提交时 {@code validateForm()} 拦截，
 *       错误行呈现在字段下方（AstForm 既有机制），<b>不弹任何窗</b>；
 *       错误文案复用 DynamicForm 既有消息通道 {@code dynamicform.rule.invalid-format}
 *       （「{标签} 格式不正确」——RegexRule 消息由 DynamicForm 构建期固定，本件不另立）。</li>
 *   <li><b>三项不全为 0（提交时判断）</b>：全零报工无业务意义——校验通过后三值全 0
 *       则 {@link AstMessage#warning} toast（宿主=页面窗口祖先，未入窗回退全局门面，
 *       AstCrudPage notifyUser 同口径）后中止：不回调、不入列、<b>不弹模态窗</b>、
 *       表单常驻不关（本件不是弹窗，无「关窗」语义）。</li>
 *   <li><b>提交次序（事务语义）</b>：合法笔先回调 {@link ReportListener#onReport}
 *       （entry + <b>含本笔</b>的汇总快照）——回调抛 RuntimeException 则本笔
 *       <b>不入列</b>、数字不清零（业务回调如 MES 服务端提交失败即本地不记账，
 *       带栈轨迹记 error 日志（AstLog））；回调通过后
 *       {@link #addReport} 入列（今日表 + 汇总重算）。</li>
 *   <li><b>连续报工惯例</b>：提交成功后三个数字字段清零（回 "0"），工位/班组
 *       <b>保留</b>——同工位同班组连报是产线常态，避免每笔重选。</li>
 *   <li><b>未设工单（裁定）</b>：顶部工单位显示 {@link AstEmpty} 占位
 *       （{@code woreport.wo-empty}），报工按钮禁用（doClick 即拒）；表单字段
 *       <b>保持可编辑可预填</b>（开班先填数、领单后一键提交的产线节奏），
 *       程序路 {@link #onSubmitReport} 内另有 workOrder 判空双保险。</li>
 * </ul>
 *
 * <p><b>工单卡只读展示（spec 边界）</b>：进度 = 已完成/计划数（AstProgress 自带
 * 百分比文字；plan ≤ 0 → 0%，超产钳 100%）。报工<b>不自动回写</b>完成数——
 * 业务侧在 listener 内累计后经 {@code setWorkOrder} 重设（MES 服务端是唯一真相源）。
 * 顶部四项随 {@link #setWorkOrder} 整组刷新；{@code setWorkOrder(null)} 清回占位态。</p>
 *
 * <p><b>表单重建（读源裁定）</b>：AstSelect 无选项重置 API、AstDynamicForm
 * build 一次性冻结——{@link #setStations}/{@link #setTeams} 走<b>整表重建</b>：
 * 新建 DynamicForm（SELECT 选项 = 当前快照，未配置时单占位项
 * {@code woreport.option.placeholder}，规避「SELECT spec needs options」构建 IAE），
 * 旧表单连同字段级校验状态一并丢弃，但<b>五字段当前值原样回填</b>（重建不吞操作工
 * 已填内容）。报工按钮为单一实例跨重建复用（组件复父自动迁移）。</p>
 *
 * <p><b>i18n</b>：自有文案前缀 {@code woreport.*}（i18n 批 16；基础包与英文包两处同步）；标签在构造/重建期解析，V1 已渲染组件不随
 * locale 切换自动刷新（AstMessages 既有契约）。时间列格式 {@code HH:mm:ss}
 * （locale 中性）。</p>
 *
 * <p><b>V1 边界（留档）</b>：不做与 MES 服务端对接（listener 由业务实现）；
 * 工位/班组不强制必填（spec 五字段仅声明类型，校验只有数字 ≥0 + 三项不全 0——
 * 未配置数据源时报工值可能为空串，业务侧自行约束）；今日列表不跨日清仓
 * （「今日」语义由调用方装载时机决定）；无 loader/实时通道。</p>
 *
 * <p><b>W17-T5 增补</b>：今日账本增删改通道 {@link #removeReport}/{@link #updateReport}
 * （{@link #addReport} 已有——引用同一性定位、table 行同步、汇总重算；未命中静默
 * no-op）；<b>提交中态 {@link #setSubmitting}</b>（按钮禁用/程序防重——纯手动开关）；
 * <b>异步报工通道 {@link #setOnReport}</b>（回调收 {@link java.util.function.Consumer}
 * 收尾——true 落列清零/false 拒绝保留，收尾可任意线程调用、内部 marshal 回 EDT；
 * 配置后同步 {@link ReportListener} 挂起不触发——异步优先，两通道共存）；<b>只读统一
 * 模式 {@link #setReadOnly}</b>（报工路径拒改——提交/删改拒，addReport 预灌与
 * {@link #setFormValues} 回填不拒；与「未设工单禁用」「提交中禁用」并联调和——任一
 * 即禁用）；表单值填充 {@link #setFormValues}（≠{@link #setStations}/{@link #setTeams}
 * 选项列表 setter——不重建表单、不动选项，null = 保留现值）。</p>
 */
public class AstWorkOrderReportPage extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstWorkOrderReportPage.class);

    // ==================== 嵌套数据类（spec 契约照实现） ====================

    /** 工单（纯数据类：工单号/物料/计划数/已完成数，getters 只读）。 */
    public static final class WorkOrder {
        private final String id;
        private final String material;
        private final int planned;
        private final int completed;

        /**
         * 创建工单数据。
         *
         * @param id        工单号
         * @param material  物料（名称/编码）
         * @param planned   计划数
         * @param completed 已完成数
         */
        public WorkOrder(String id, String material, int planned, int completed) {
            this.id = id;
            this.material = material;
            this.planned = planned;
            this.completed = completed;
        }

        /** 工单号。 */
        public String getId() { return id; }

        /** 物料。 */
        public String getMaterial() { return material; }

        /** 计划数。 */
        public int getPlanned() { return planned; }

        /** 已完成数。 */
        public int getCompleted() { return completed; }
    }

    /** 报工记录（纯数据类：时间/工位/合格/不良/报废/班组，getters 只读）。 */
    public static final class ReportEntry {
        private final String time;
        private final String station;
        private final int good;
        private final int defect;
        private final int scrap;
        private final String team;

        /**
         * 创建报工记录。
         *
         * @param time    时间（HH:mm:ss 口径由提交方保证，本件只透传展示）
         * @param station 工位
         * @param good    合格数
         * @param defect  不良数
         * @param scrap   报废数
         * @param team    班组
         */
        public ReportEntry(String time, String station, int good, int defect, int scrap, String team) {
            this.time = time;
            this.station = station;
            this.good = good;
            this.defect = defect;
            this.scrap = scrap;
            this.team = team;
        }

        /** 时间。 */
        public String getTime() { return time; }

        /** 工位。 */
        public String getStation() { return station; }

        /** 合格数。 */
        public int getGood() { return good; }

        /** 不良数。 */
        public int getDefect() { return defect; }

        /** 报废数。 */
        public int getScrap() { return scrap; }

        /** 班组。 */
        public String getTeam() { return team; }
    }

    /** 今日报工汇总（累计合格/不良/报废 + 合计；不可变快照）。 */
    public static final class ReportSummary {
        private final int good;
        private final int defect;
        private final int scrap;

        ReportSummary(int good, int defect, int scrap) {
            this.good = good;
            this.defect = defect;
            this.scrap = scrap;
        }

        /** 累计合格。 */
        public int getGood() { return good; }

        /** 累计不良。 */
        public int getDefect() { return defect; }

        /** 累计报废。 */
        public int getScrap() { return scrap; }

        /** 合计（合格 + 不良 + 报废）。 */
        public int getTotal() { return good + defect + scrap; }
    }

    /** 报工提交回调（校验通过、入列前触发；收到 entry 与含本笔的汇总快照）。 */
    public interface ReportListener {
        /**
         * 报工回调（EDT 上执行）。
         *
         * @param entry   本笔报工记录
         * @param summary 含本笔的今日汇总快照
         * @throws RuntimeException 异常 = 业务拒绝：本笔不入列、数字不清零（带栈轨迹记 error 日志，AstLog）
         */
        void onReport(ReportEntry entry, ReportSummary summary);
    }

    // ==================== 状态 ====================

    // ---- 标签（构造期解析；V1 已渲染组件不随 locale 切换自动刷新）----
    private final String L_WO_ID;
    private final String L_WO_MATERIAL;
    private final String L_WO_PLANNED;
    private final String L_WO_COMPLETED;
    private final String L_WO_PROGRESS;
    private final String L_STATION;
    private final String L_TEAM;
    private final String L_GOOD;
    private final String L_DEFECT;
    private final String L_SCRAP;

    /** 顶部工单卡（节容器；内含工单信息面板与未设占位，可见性互斥）。 */
    private final AstSection woSection;
    /** 工单信息面板（Descriptions 四项 + 进度行；未设工单时隐藏）。 */
    private final JPanel woPanel;
    /** 工单信息四项（工单号/物料/计划数/已完成数；AstSection 已带框，退框防双框）。 */
    private final AstDescriptions woInfo;
    /** 完成百分比条（AstProgress 既有 showText 百分比模式）。 */
    private final AstProgress progress;
    /** 未设工单占位（描述 = woreport.wo-empty）。 */
    private final AstEmpty woEmpty;
    /** Descriptions 值镜像（AstDescriptions 无单项读取 API；addItem 同序登记，自检对位用）。 */
    private final List<String> woWindow = new ArrayList<String>();

    /** 中部报工表单节。 */
    private final AstSection formSection;
    /** 内嵌动态表单（五字段；setStations/setTeams 时整表重建，值回填保留）。 */
    private AstDynamicForm form;
    /** PRIMARY 报工按钮（单一实例跨表单重建复用；未设工单禁用）。 */
    private final AstButton submitBtn;

    /** 底部今日报工节。 */
    private final AstSection todaySection;
    /** 今日报工表（时间/工位/合格/不良/报废/班组 六列）。 */
    private final AstTable table;
    /** 汇总行三颗 Statistic（累计合格/不良/报废；addReport 后重算）。 */
    private final AstStatistic sumGood;
    private final AstStatistic sumDefect;
    private final AstStatistic sumScrap;

    /** 当前工单（null = 未设，顶部占位 + 按钮禁用）。 */
    private WorkOrder workOrder;
    /** 工位下拉数据源快照（构造后由 setStations 写入）。 */
    private List<String> stations = new ArrayList<String>();
    /** 班组下拉数据源快照（构造后由 setTeams 写入）。 */
    private List<String> teams = new ArrayList<String>();
    /** 今日报工记录（按报工序，今日表与汇总的唯一数据源）。 */
    private final List<ReportEntry> entries = new ArrayList<ReportEntry>();
    /** 报工回调（null = 未配）。 */
    private ReportListener listener;
    /** 异步报工通道（W17-T5；null = 未配——同步 listener 通道生效；配置后异步优先）。 */
    private java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>> onReportAsync;
    /** 提交中态（W17-T5：按钮禁用/程序防重；纯手动开关）。 */
    private boolean submitting;
    /** 只读态（W17-T5 统一模式：报工路径拒改——提交/删改拒，预灌通道不拒）。 */
    private boolean readOnly;

    // ==================== 构造 ====================

    /**
     * 创建工单报工台：三区上下（工单卡 / 报工表单 / 今日报工），
     * 初态 = 未设工单（顶部占位、报工按钮禁用、下拉为单占位项）。
     */
    public AstWorkOrderReportPage() {
        // 标签构造期解析（新构造现场随 locale，en 自检走此口径）
        L_WO_ID = AstMessages.get("woreport.wo.id");
        L_WO_MATERIAL = AstMessages.get("woreport.wo.material");
        L_WO_PLANNED = AstMessages.get("woreport.wo.planned");
        L_WO_COMPLETED = AstMessages.get("woreport.wo.completed");
        L_WO_PROGRESS = AstMessages.get("woreport.wo.progress");
        L_STATION = AstMessages.get("woreport.form.station");
        L_TEAM = AstMessages.get("woreport.form.team");
        L_GOOD = AstMessages.get("woreport.form.good");
        L_DEFECT = AstMessages.get("woreport.form.defect");
        L_SCRAP = AstMessages.get("woreport.form.scrap");

        setLayout(new BorderLayout(0, ThemeManager.getCurrent().getSpaceMd()));
        setOpaque(false);

        // ---- 顶部工单卡 ----
        woInfo = new AstDescriptions(4);
        woInfo.setBorderVisible(false);
        progress = new AstProgress();              // showText 默认 true = 百分比模式
        JPanel progressRow = new JPanel(new FlowLayout(FlowLayout.LEFT,
                ThemeManager.getCurrent().getSpaceSm(), 0));
        progressRow.setOpaque(false);
        progressRow.add(new AstStyledLabel(L_WO_PROGRESS));
        progressRow.add(progress);
        woPanel = new JPanel(new BorderLayout(0, ThemeManager.getCurrent().getSpaceSm()));
        woPanel.setOpaque(false);
        woPanel.add(woInfo, BorderLayout.CENTER);
        woPanel.add(progressRow, BorderLayout.SOUTH);
        woEmpty = new AstEmpty(AstMessages.get("woreport.wo-empty"));
        woSection = new AstSection(AstMessages.get("woreport.wo.title"));
        woSection.add(woPanel);
        woSection.add(woEmpty);

        // ---- 中部报工表单（按钮先建，表单重建时复用）----
        submitBtn = new AstButton(AstMessages.get("woreport.form.submit"), AstButton.Type.PRIMARY, false);
        submitBtn.setEnabled(false);               // 未设工单禁用（类注释「未设工单」裁定）
        submitBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { onSubmitReport(); }
        });
        formSection = new AstSection(AstMessages.get("woreport.form.title"));
        rebuildForm();                             // 初建（下拉单占位项）

        // ---- 底部今日报工 ----
        table = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("woreport.col.time"), 96),
                new AstTableColumn(AstMessages.get("woreport.col.station"), 130),
                new AstTableColumn(AstMessages.get("woreport.col.good"), 80, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("woreport.col.defect"), 80, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("woreport.col.scrap"), 80, AstTable.Align.RIGHT),
                new AstTableColumn(AstMessages.get("woreport.col.team"), 130)});
        sumGood = new AstStatistic(AstMessages.get("woreport.sum.good"), 0d);
        sumDefect = new AstStatistic(AstMessages.get("woreport.sum.defect"), 0d);
        sumScrap = new AstStatistic(AstMessages.get("woreport.sum.scrap"), 0d);
        JPanel sumRow = new JPanel(new FlowLayout(FlowLayout.LEFT,
                ThemeManager.getCurrent().getSpaceLg(), 0));
        sumRow.setOpaque(false);
        sumRow.add(sumGood);
        sumRow.add(sumDefect);
        sumRow.add(sumScrap);
        todaySection = new AstSection(AstMessages.get("woreport.today.title"));
        todaySection.add(table);
        todaySection.add(sumRow);

        add(woSection, BorderLayout.NORTH);
        add(formSection, BorderLayout.CENTER);
        add(todaySection, BorderLayout.SOUTH);
        refreshWoCard();
    }

    // ==================== 公开 API（spec 契约照实现） ====================

    /**
     * 设置工单：顶部工单卡刷新（Descriptions 四项 + 进度百分比）并启用报工按钮；
     * {@code null} = 清除回「未设工单」占位态（按钮禁用）。
     *
     * @param wo 工单（null = 未设占位态）
     */
    public void setWorkOrder(WorkOrder wo) {
        this.workOrder = wo;
        refreshWoCard();
    }

    /** 当前工单（null = 未设）。 */
    public WorkOrder getWorkOrder() { return workOrder; }

    /**
     * 设置工位下拉数据源（整表重建 SELECT 字段；五字段当前值回填保留）。
     *
     * @param s 工位列表（非 null、元素非 null；空列表 = 回单占位项）
     * @throws IllegalArgumentException s 为 null 或含 null 元素（消息附下标）
     */
    public void setStations(List<String> s) {
        if (s == null) throw new IllegalArgumentException("stations must not be null");
        for (int i = 0; i < s.size(); i++) {
            if (s.get(i) == null) {
                throw new IllegalArgumentException("stations must not contain null: index=" + i);
            }
        }
        stations = new ArrayList<String>(s);
        rebuildForm();
    }

    /**
     * 设置班组下拉数据源（整表重建 SELECT 字段；五字段当前值回填保留）。
     *
     * @param t 班组列表（非 null、元素非 null；空列表 = 回单占位项）
     * @throws IllegalArgumentException t 为 null 或含 null 元素（消息附下标）
     */
    public void setTeams(List<String> t) {
        if (t == null) throw new IllegalArgumentException("teams must not be null");
        for (int i = 0; i < t.size(); i++) {
            if (t.get(i) == null) {
                throw new IllegalArgumentException("teams must not contain null: index=" + i);
            }
        }
        teams = new ArrayList<String>(t);
        rebuildForm();
    }

    /**
     * 设置报工提交回调（校验通过、入列前触发，收到 entry 与含本笔的汇总快照）。
     *
     * @param l 回调（null = 清除）
     * @return this（链式）
     */
    public AstWorkOrderReportPage setReportListener(ReportListener l) {
        this.listener = l;
        return this;
    }

    /**
     * 记录入列（今日列表追加一行 + 汇总重算 + 汇总行 Statistic 刷新）——
     * 表单提交链路与业务补录路共用；不触发 listener。
     *
     * @param e 报工记录（非 null）
     * @throws IllegalArgumentException e 为 null
     */
    public void addReport(ReportEntry e) {
        if (e == null) throw new IllegalArgumentException("entry must not be null");
        entries.add(e);
        table.addRow(e.getTime(), e.getStation(), Integer.valueOf(e.getGood()),
                Integer.valueOf(e.getDefect()), Integer.valueOf(e.getScrap()), e.getTeam());
        applySummary();
    }

    /** 今日报工汇总快照（按当前入列记录重算；无记录 = 三零）。 */
    public ReportSummary getSummary() { return computeSummary(); }

    /** 今日报工笔数（入列记录数）。 */
    public int getEntryCount() { return entries.size(); }

    /**
     * 已入列报工记录快照（W11 getters；入列序）。防御性副本——外部修改返回列表不影响内部入列。
     *
     * @return 记录列表快照（与 {@link #getEntryCount} 同源）
     */
    public List<ReportEntry> getReports() { return new ArrayList<ReportEntry>(entries); }

    // ==================== 今日账本增删改与状态面（W17-T5） ====================

    /**
     * 移除已入列报工记录（W17-T5，{@link #addReport} 入列通道外的删改通道）：按
     * <b>引用同一性</b>定位首个命中（ReportEntry 无 equals 重写，恒等语义）→ 今日表
     * 对应行同步移除 + 汇总重算（含汇总行 Statistic 刷新）；<b>未命中静默 no-op</b>
     * （composite 增量口惯例，写死语义）。只读态拒改（{@link #setReadOnly}——展示态不得
     * 改账，静默 no-op）。
     *
     * @param e 报工记录（非 null；未命中 no-op）
     * @throws IllegalArgumentException e 为 null
     */
    public void removeReport(ReportEntry e) {
        if (e == null) throw new IllegalArgumentException("entry must not be null");
        if (readOnly) return;                 // W17-T5 readOnly：账本删改拒
        int i = entries.indexOf(e);
        if (i < 0) return;                    // 未命中静默 no-op（composite 增量口惯例）
        entries.remove(i);
        table.removeRows(i);                  // 入列序 = 表行序（addReport 单一入列通道——entries/表同尾追加；updateReport 原位重写不改序）
        applySummary();
    }

    /**
     * 原位更新已入列报工记录（W17-T5）：按<b>引用同一性</b>定位 target 首个命中 →
     * entries 原位换为 updated 新引用（ReportEntry 不可变——单参无从改写，故收
     * (target, updated) 引用对位）→ 今日表对应行六列同步重写 + 汇总重算；
     * <b>未命中静默 no-op</b>。只读态拒改（同 {@link #removeReport} 口径）。
     *
     * @param target  待更新记录（非 null；未命中 no-op）
     * @param updated 新记录（非 null）
     * @throws IllegalArgumentException target 或 updated 为 null
     */
    public void updateReport(ReportEntry target, ReportEntry updated) {
        if (target == null) throw new IllegalArgumentException("target must not be null");
        if (updated == null) throw new IllegalArgumentException("updated must not be null");
        if (readOnly) return;                 // W17-T5 readOnly：账本删改拒
        int i = entries.indexOf(target);
        if (i < 0) return;                    // 未命中静默 no-op（composite 增量口惯例）
        entries.set(i, updated);
        table.setValueAt(i, 0, updated.getTime());
        table.setValueAt(i, 1, updated.getStation());
        table.setValueAt(i, 2, Integer.valueOf(updated.getGood()));
        table.setValueAt(i, 3, Integer.valueOf(updated.getDefect()));
        table.setValueAt(i, 4, Integer.valueOf(updated.getScrap()));
        table.setValueAt(i, 5, updated.getTeam());
        applySummary();
    }

    /**
     * 提交中态开关（W17-T5；纯手动开关——即设即生效、需显式 {@code setSubmitting(false)}
     * 退出；幂等同态不动作）：true 报工按钮禁用（防重）+ 程序提交路静默拒
     * （{@code onSubmitReport} 双保险）；与「未设工单禁用」「只读禁用」并联调和——
     * 任一条件即禁用（{@link #setWorkOrder}/{@link #setReadOnly} 变更后仍保持提交中
     * 禁用，恢复需显式退出提交态）。只读展示/预灌通道不受提交中态影响。
     *
     * @param s true 进入提交中态
     */
    public void setSubmitting(boolean s) {
        if (this.submitting == s) return;
        this.submitting = s;
        syncSubmitButton();
    }

    /** @return 当前是否处于提交中态 */
    public boolean isSubmitting() { return submitting; }

    /**
     * 只读模式（W17-T5 统一模式，ui 域 AstRate 拒改语义同源）：开启后<b>报工路径拒改</b>
     * ——提交（按钮禁用 + 程序路静默拒）、{@link #removeReport}/{@link #updateReport}
     * 账本删改一概拒（今日表与汇总保持只读展示）；<b>预灌通道不拒</b>——
     * {@link #addReport} 程序补录/回显照常（历史账回灌正是只读模式的主要用途，
     * ChecklistCard loadResults 同口径）、{@link #setFormValues} 表单回填照常
     * （V1 边界：表单字段保持可编辑可预填）。
     * <p>
     * <b>与既有锁的调和（写死）</b>：本件无 submitted 类单向锁，readOnly 与「未设工单
     * 禁用」「提交中禁用」<b>并联</b>（任一即禁用——{@code setWorkOrder} 后仍只读则按钮
     * 仍禁用）；重灌数据（addReport/setFormValues）后 readOnly 仍持续，恢复可写需显式
     * {@code setReadOnly(false)}。幂等（同态重复设置不动作）。只读态不新增灰字文案
     * （禁用钮渲染走 AstButton 既有 AA 自检口径）。
     *
     * @param ro true 设为只读
     */
    public void setReadOnly(boolean ro) {
        if (this.readOnly == ro) return;
        this.readOnly = ro;
        syncSubmitButton();
    }

    /** @return 当前是否处于只读态 */
    public boolean isReadOnly() { return readOnly; }

    /**
     * 设异步报工通道（W17-T5，null = 清除）：配置后提交链路<b>走异步</b>——校验/全零
     * 判断照常通过后收 {@code (entry, finish)}，<b>落列/拒绝由收尾消费者负责</b>：
     * {@code finish.accept(true)} 落列（addReport + 数字清零，工位/班组保留——同步收尾
     * 口径同）、{@code finish.accept(false)} 拒绝（不入列、数字保留可重报）；收尾可任意
     * 线程调用（内部 marshal 回 EDT——AsyncTasks 终态回调先例）、重复调用忽略（首个
     * 结果生效——防双落列）；异步回调自身抛 RuntimeException 按业务拒绝处理
     * （带栈迹记 error 日志、不入列不清零——同步异常同口径）。
     * <p>
     * <b>两通道共存语义（写死）</b>：异步通道已配置时<b>优先</b>——同步
     * {@link ReportListener} 挂起不触发（业务二选一挂载或自行调和）；{@code null} 清除
     * 异步后同步通道恢复生效。
     *
     * @param cb 异步报工回调（null = 清除，恢复同步通道）
     * @return this（链式）
     */
    public AstWorkOrderReportPage setOnReport(
            java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>> cb) {
        this.onReportAsync = cb;
        return this;
    }

    /**
     * 表单五字段值填充（W17-T5；null = 保留该字段现值——部分回填合法）。
     * <p>
     * <b>与选项列表 setter 的区别（写死）</b>：本方法<b>只回填当前表单字段值</b>
     * （FormValueProvider 通道，值写入即归一显示）——<b>不重建表单、不动
     * {@link #setStations}/{@link #setTeams} 维护的 SELECT 选项列表</b>；值填充后重设
     * 数据源（setStations/setTeams 整表重建）时已填值照常保留（既有回填通道不冲突）。
     * 数值串不做域校验（提交时表单规则统一把关——与人工输入同路径）；只读态不拒
     * （回填=预灌通道）。
     *
     * @param station 工位（null = 保留现值；空串 = 不写，同重建回填口径）
     * @param team    班组（null = 保留现值；空串 = 不写）
     * @param good    合格数串（null = 保留现值）
     * @param defect  不良数串（null = 保留现值）
     * @param scrap   报废数串（null = 保留现值）
     */
    public void setFormValues(String station, String team, String good, String defect, String scrap) {
        if (station != null && !station.isEmpty()) setFieldValue(form, L_STATION, station);
        if (team != null && !team.isEmpty()) setFieldValue(form, L_TEAM, team);
        if (good != null) setFieldValue(form, L_GOOD, good);
        if (defect != null) setFieldValue(form, L_DEFECT, defect);
        if (scrap != null) setFieldValue(form, L_SCRAP, scrap);
    }

    // ==================== 报工提交通道 ====================

    /**
     * 报工按钮动作：守卫（未设工单/提交中/只读）→ 字段校验（数字 ≥ 0，错误行呈现不弹窗）→
     * 全零判断（warning toast 中止）→ 提交通道分流——异步通道（{@link #setOnReport} 已配）
     * 收 (entry, 收尾消费者) 交业务，落列/拒绝由收尾负责；未配走同步回调（异常 = 业务拒绝，
     * 不入列）→ 入列 → 数字清零（工位/班组保留）。逐段语义见类注释「校验与提交语义」。
     */
    private void onSubmitReport() {
        if (workOrder == null || form == null) return;          // 未设工单防路（按钮禁用外的双保险）
        if (submitting) return;                                 // W17-T5 提交中防重（按钮禁用外的双保险）
        if (readOnly) return;                                   // W17-T5 readOnly：报工路径拒改
        if (!form.validateForm()) return;                       // 数字 ≥0 等字段规则：错误行呈现，不弹窗
        int good = intValue(fieldText(L_GOOD));
        int defect = intValue(fieldText(L_DEFECT));
        int scrap = intValue(fieldText(L_SCRAP));
        if (good == 0 && defect == 0 && scrap == 0) {
            warnAllZero();                                      // toast 中止：不回调不入列不弹模态窗
            return;
        }
        ReportEntry entry = new ReportEntry(nowTime(),
                fieldText(L_STATION), good, defect, scrap, fieldText(L_TEAM));
        java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>> async =
                onReportAsync;
        if (async != null) {
            try {
                async.accept(entry, buildFinisher(entry));      // 异步通道：收尾消费者负责落列/拒绝
            } catch (RuntimeException ex) {
                LOG.error("onReport async threw (entry not recorded)", ex);
                return;                                        // 业务拒绝：不入列、数字不清零（同步口径同）
            }
            return;                                            // 提交终局交收尾——本路径不入列不清零
        }
        ReportSummary current = computeSummary();              // 含本笔快照（回调口径）
        ReportSummary next = new ReportSummary(current.getGood() + good,
                current.getDefect() + defect, current.getScrap() + scrap);
        if (listener != null) {
            try {
                listener.onReport(entry, next);
            } catch (RuntimeException ex) {
                LOG.error("ReportListener threw (entry not recorded)", ex);
                return;                                        // 业务拒绝：不入列、数字不清零
            }
        }
        addReport(entry);                                      // 入列（今日表 + 汇总重算，数值同 next）
        setFieldValue(form, L_GOOD, "0");                      // 数字清零
        setFieldValue(form, L_DEFECT, "0");
        setFieldValue(form, L_SCRAP, "0");                     // 工位/班组保留（连续报工惯例）
    }

    /**
     * 构建异步收尾消费者（W17-T5）：true = 业务确认 → 落列（addReport + 数字清零，工位/
     * 班组保留——同步收尾口径同）；false = 业务拒绝 → 不入列、数字保留（操作工可改后重报）。
     * 收尾<b>可任意线程调用</b>——非 EDT 内部 marshal 回 EDT（AsyncTasks 先例：终态回调
     * 必在 EDT）；<b>重复调用忽略（首个结果生效）</b>——防双落列/双向收尾竞态。
     */
    private java.util.function.Consumer<Boolean> buildFinisher(final ReportEntry entry) {
        return new java.util.function.Consumer<Boolean>() {
            private boolean done;   // 首个收尾生效（防双落列）

            @Override public void accept(final Boolean ok) {
                Runnable apply = new Runnable() {
                    @Override public void run() {
                        if (done) return;
                        done = true;
                        if (Boolean.TRUE.equals(ok)) {
                            addReport(entry);                  // 收尾落列（今日表 + 汇总重算）
                            setFieldValue(form, L_GOOD, "0");  // 数字清零（同步口径同）
                            setFieldValue(form, L_DEFECT, "0");
                            setFieldValue(form, L_SCRAP, "0"); // 工位/班组保留
                        }   // false = 拒绝：不入列、数字保留（可改后重报）
                    }
                };
                if (SwingUtilities.isEventDispatchThread()) {
                    apply.run();
                } else {
                    SwingUtilities.invokeLater(apply);   // 收尾 marshal 回 EDT（终态回调必在 EDT）
                }
            }
        };
    }

    /** 表单数值串 → int（regex 通过后必为可解析整数；防御性 round）。 */
    private static int intValue(String s) {
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ==================== 装配与刷新（私有） ====================

    /** 工单卡刷新：四项 Descriptions + 进度百分比 + 占位/信息互斥 + 按钮启停。 */
    private void refreshWoCard() {
        woWindow.clear();
        if (workOrder == null) {
            woInfo.clearItems();
            progress.setValue(0);
            woPanel.setVisible(false);
            woEmpty.setVisible(true);
            syncSubmitButton();
        } else {
            woInfo.clearItems();
            woInfo.addItem(L_WO_ID, String.valueOf(workOrder.getId()));
            woInfo.addItem(L_WO_MATERIAL, String.valueOf(workOrder.getMaterial()));
            woInfo.addItem(L_WO_PLANNED, String.valueOf(workOrder.getPlanned()));
            woInfo.addItem(L_WO_COMPLETED, String.valueOf(workOrder.getCompleted()));
            woWindow.add(String.valueOf(workOrder.getId()));
            woWindow.add(String.valueOf(workOrder.getMaterial()));
            woWindow.add(String.valueOf(workOrder.getPlanned()));
            woWindow.add(String.valueOf(workOrder.getCompleted()));
            int pct = workOrder.getPlanned() > 0
                    ? (int) Math.round(workOrder.getCompleted() * 100d / workOrder.getPlanned()) : 0;
            progress.setValue(pct);                // AstProgress 自行钳 0..100（超产 100）
            woPanel.setVisible(true);
            woEmpty.setVisible(false);
            syncSubmitButton();
        }
        revalidate();
        repaint();
    }

    /** 报工按钮启停收口（W17-T5）：未设工单/提交中/只读三条件并联——任一即禁用。 */
    private void syncSubmitButton() {
        submitBtn.setEnabled(workOrder != null && !submitting && !readOnly);
    }

    /**
     * 整表重建动态表单（setStations/setTeams 后调用；初建走同一路）：
     * SELECT 选项 = 当前快照（空则单占位项）、NUMBER 三字段 0 起步挂 ≥0 正则，
     * 旧表单五字段值捕获回填（重建不吞已填内容），按钮单一实例复用。
     */
    private void rebuildForm() {
        String st = null, tm = null, gd = null, df = null, sc = null;
        if (form != null) {
            st = fieldText(L_STATION);
            tm = fieldText(L_TEAM);
            gd = fieldText(L_GOOD);
            df = fieldText(L_DEFECT);
            sc = fieldText(L_SCRAP);
            formSection.remove(form);
        }
        AstDynamicForm nf = new AstDynamicForm();
        nf.addFieldSpec(new AstDynamicForm.FieldSpec(L_STATION, AstDynamicForm.InputType.SELECT)
                .options(selectOptions(stations)));
        nf.addFieldSpec(new AstDynamicForm.FieldSpec(L_TEAM, AstDynamicForm.InputType.SELECT)
                .options(selectOptions(teams)));
        nf.addFieldSpec(new AstDynamicForm.FieldSpec(L_GOOD, AstDynamicForm.InputType.NUMBER)
                .defaultValue("0").regex("\\d+"));        // ≥0 整数（负数拒绝，错误行走表单机制）
        nf.addFieldSpec(new AstDynamicForm.FieldSpec(L_DEFECT, AstDynamicForm.InputType.NUMBER)
                .defaultValue("0").regex("\\d+"));
        nf.addFieldSpec(new AstDynamicForm.FieldSpec(L_SCRAP, AstDynamicForm.InputType.NUMBER)
                .defaultValue("0").regex("\\d+"));
        nf.build();
        nf.setActions(submitBtn);                 // 按钮迁移入新表单动作区（旧表单弃）
        if (st != null && !st.isEmpty()) setFieldValue(nf, L_STATION, st);
        if (tm != null && !tm.isEmpty()) setFieldValue(nf, L_TEAM, tm);
        if (gd != null) setFieldValue(nf, L_GOOD, gd);
        if (df != null) setFieldValue(nf, L_DEFECT, df);
        if (sc != null) setFieldValue(nf, L_SCRAP, sc);
        form = nf;
        formSection.add(form);
        revalidate();
        repaint();
    }

    /** SELECT 选项快照：空数据源回单占位项（规避「SELECT spec needs options」构建 IAE）。 */
    private static String[] selectOptions(List<String> src) {
        if (src.isEmpty()) return new String[]{ AstMessages.get("woreport.option.placeholder") };
        return src.toArray(new String[0]);
    }

    /** 今日汇总重算 + 汇总行三颗 Statistic 刷新（getSummary 单一数据源）。 */
    private void applySummary() {
        ReportSummary s = computeSummary();
        sumGood.setValue(s.getGood());
        sumDefect.setValue(s.getDefect());
        sumScrap.setValue(s.getScrap());
        revalidate();
        repaint();
    }

    /** 按入列记录重算汇总（唯一数据源 = entries）。 */
    private ReportSummary computeSummary() {
        int g = 0, d = 0, s = 0;
        for (ReportEntry e : entries) {
            g += e.getGood();
            d += e.getDefect();
            s += e.getScrap();
        }
        return new ReportSummary(g, d, s);
    }

    /** 读表单字段值（FormValueProvider 优先；无该字段/非 provider 回空串）。 */
    private String fieldText(String label) {
        if (form == null) return "";
        JComponent f = form.getField(label);
        return f instanceof FormValueProvider ? ((FormValueProvider) f).getFormValue() : "";
    }

    /** 写表单字段值（FormValueProvider 通道；数值字段写入即归一显示）。 */
    private static void setFieldValue(AstDynamicForm target, String label, String value) {
        JComponent f = target.getField(label);
        if (f instanceof FormValueProvider) ((FormValueProvider) f).setFormValue(value);
    }

    /** 报工时间戳（HH:mm:ss，locale 中性；每笔新建避免共享格式器）。 */
    private static String nowTime() {
        return new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new java.util.Date());
    }

    /** 全零警告 toast 宿主：页面窗口祖先（AstCrudPage notifyUser 同口径）。W18-T3
     *  owner-null 守卫：未入窗〔自检/无头〕静默跳过呈现、AstLog 留痕不炸提交链
     *  （AstRecordList notifyLoadError 先例同款）——不回退全局门面：无活动窗口场景
     *  {@code AstMessage.show(activeWindow()==null)} 自身抛 IAE（AstMessage :115
     *  owner must not be null）。 */
    private void warnAllZero() {
        java.awt.Window w = SwingUtilities.getWindowAncestor(this);
        String text = AstMessages.get("woreport.warn-all-zero");
        if (w instanceof javax.swing.RootPaneContainer) {
            AstMessage.warning(w, text);
        } else {
            // W18-T3 owner-null 守卫：未入窗静默跳过呈现、AstLog 留痕（⑷b 未入窗钉）；
            // 不回退全局门面——无活动窗口场景其 owner==null 自身 IAE（AstMessage :115）。
            LOG.warn(text);
        }
    }

    // ==================== 自检（java -ea）====================

    /** 自检入口：三区骨架/工单卡与进度/五字段与校验/全零警告/提交链路与连续报工/
     *  addReport 入列汇总/未设工单防路/渲染与对比度/i18n。W17-T5：removeReport/
     *  updateReport 增删改同步、setSubmitting 防重、setOnReport 异步通道收尾、
     *  setReadOnly 报工拒改、setFormValues 值填充。W18-T3：⑷b 未入窗全零警告钉
     *  （不抛 IAE+不入列+stderr 留痕）。 */
    public static void main(String[] args) { new AstWorkOrderReportPage().selfCheck(); }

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
     * 自检：EDT 上跑 {@code runSelfCheck}（三区骨架/工单卡与进度/五字段与校验/全零警告/
     * 提交链路与连续报工/addReport 入列汇总/渲染与对比度/i18n；W17-T5 增删改/防重/
     * 异步通道/只读/值填充；W18-T3 ⑷b 未入窗全零警告钉），异常聚拢为 RuntimeException 抛出。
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
        System.out.println("AstWorkOrderReportPage self-check OK");
    }

    /** 自检主体（EDT；禁动画保证 Statistic 滚动/进度条填充确定性）。 */
    private void runSelfCheck() {
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            runSelfCheckBody();
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }
    }

    private void runSelfCheckBody() {
        final AstWorkOrderReportPage page = this;

        // ---- ⑴ 骨架与未设工单初态 ----
        assert countInstances(page, AstSection.class) == 3 : "应恰 3 个节（工单卡/表单/今日）";
        assert countInstances(page, AstDescriptions.class) == 1 : "工单卡应恰 1 个描述列表";
        assert countInstances(page, AstProgress.class) == 1 : "工单卡应恰 1 条进度条";
        assert countInstances(page, AstDynamicForm.class) == 1 : "中区应恰 1 个动态表单";
        assert countInstances(page, AstTable.class) == 1 : "底区应恰 1 张表";
        assert countInstances(page, AstStatistic.class) == 3 : "底区汇总行应恰 3 颗 Statistic";
        assert countInstances(page, AstEmpty.class) == 1 : "未设工单占位应常驻组件树";
        assert progress.isShowText() : "进度条应为百分比文字模式（AstProgress 既有默认）";
        assert table.getColumnCount() == 6 : "今日表应 6 列, got " + table.getColumnCount();
        assert table.getRowCount() == 0 : "初态今日表应 0 行";
        assert getEntryCount() == 0 : "初态应 0 笔";
        assert getSummary().getTotal() == 0 : "初态汇总应全零";
        assert woEmpty.isVisible() && !woPanel.isVisible() : "未设工单应占位可见/卡隐藏";
        assert !submitBtn.isEnabled() : "未设工单报工按钮应禁用（裁定）";
        assert submitBtn.getType() == AstButton.Type.PRIMARY.ordinal() : "报工按钮应为 PRIMARY";

        // ---- ⑴.5 W11 getter 钉：getReports 读回（防御性快照；隔离实例不扰本页计数） ----
        AstWorkOrderReportPage w11page = new AstWorkOrderReportPage();
        ReportEntry w11e = new ReportEntry("09:30:00", "OP10", 60, 2, 1, "甲班");
        w11page.addReport(w11e);
        assert w11page.getReports().size() == 1 && w11page.getReports().get(0) == w11e
                : "getReports 读回（同引用）";
        w11page.getReports().clear();
        assert w11page.getEntryCount() == 1 : "getReports 防御性快照";
        assert woInfo.getItemCount() == 0 : "未设工单卡四项应空";
        // 下拉未配置：单占位项
        org.swelement.ui.AstSelect stSel =
                (org.swelement.ui.AstSelect) form.getField(L_STATION);
        assert stSel.getOptions().size() == 1 : "未配置工位应单占位项";
        assert stSel.getOptions().get(0).label
                .equals(AstMessages.get("woreport.option.placeholder")) : "占位项文案";

        // ---- ⑵ IAE 守卫 ----
        boolean threw = false;
        try { setStations(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setStations(null) 应 IAE"; threw = false;
        try { setStations(java.util.Arrays.asList("OP10", null)); }
        catch (IllegalArgumentException e) { threw = e.getMessage() != null && e.getMessage().contains("1"); }
        assert threw : "setStations 含 null 元素应 IAE 附下标"; threw = false;
        try { setTeams(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTeams(null) 应 IAE"; threw = false;
        try { setTeams(java.util.Arrays.asList("甲班", null)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTeams 含 null 元素应 IAE"; threw = false;
        try { addReport(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addReport(null) 应 IAE";

        // ---- ⑶ setWorkOrder：四项 + 进度 + 启停 + null 回退 ----
        setWorkOrder(new WorkOrder("WO-2026-0901", "轴承座 BT-200", 500, 132));
        assert woPanel.isVisible() && !woEmpty.isVisible() : "设单后卡可见/占位隐藏";
        assert submitBtn.isEnabled() : "设单后报工按钮应启用";
        assert woInfo.getItemCount() == 4 : "工单卡应 4 项, got " + woInfo.getItemCount();
        assert "WO-2026-0901".equals(woValue(0)) : "工单号项, got " + woValue(0);
        assert "轴承座 BT-200".equals(woValue(1)) : "物料项, got " + woValue(1);
        assert "500".equals(woValue(2)) : "计划数项, got " + woValue(2);
        assert "132".equals(woValue(3)) : "已完成项, got " + woValue(3);
        assert progress.getValue() == 26 : "132/500 应 26%, got " + progress.getValue();
        // 计划 0 → 0%；超产 → 钳 100
        setWorkOrder(new WorkOrder("WO-2", "m", 0, 10));
        assert progress.getValue() == 0 : "计划 0 应 0%";
        setWorkOrder(new WorkOrder("WO-3", "m", 100, 260));
        assert progress.getValue() == 100 : "超产应钳 100%, got " + progress.getValue();
        setWorkOrder(new WorkOrder("WO-2026-0901", "轴承座 BT-200", 500, 132));   // 回主样本
        setWorkOrder(null);
        assert woEmpty.isVisible() && !woPanel.isVisible() : "setWorkOrder(null) 应回占位";
        assert !submitBtn.isEnabled() && woInfo.getItemCount() == 0 : "null 后应禁用+清项";
        setWorkOrder(new WorkOrder("WO-2026-0901", "轴承座 BT-200", 500, 132));   // 回设

        // ---- ⑷ 表单装配：五字段/选项注入/重建回填 ----
        assert form.getSpecCount() == 5 : "表单应 5 字段, got " + form.getSpecCount();
        setStations(java.util.Arrays.asList("OP10", "OP20", "OP30"));
        setTeams(java.util.Arrays.asList("甲班", "乙班"));
        assert countInstances(page, AstDynamicForm.class) == 1 : "重建后树内应仍恰 1 个表单";
        stSel = (org.swelement.ui.AstSelect) form.getField(L_STATION);
        org.swelement.ui.AstSelect tmSel = (org.swelement.ui.AstSelect) form.getField(L_TEAM);
        assert stSel.getOptions().size() == 3 : "工位选项应 3 项";
        assert tmSel.getOptions().size() == 2 : "班组选项应 2 项";
        assert "OP10".equals(stSel.getOptions().get(0).label) : "工位选项首项";
        // 数字字段默认 0
        assert "0".equals(fieldText(L_GOOD)) && "0".equals(fieldText(L_DEFECT))
                && "0".equals(fieldText(L_SCRAP)) : "数字三字段应 0 起步";
        // 重建回填：填值后重设数据源 → 值保留
        ((FormValueProvider) form.getField(L_STATION)).setFormValue("OP20");
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("7");
        setStations(java.util.Arrays.asList("OP10", "OP20", "OP30", "OP40"));
        assert "OP20".equals(fieldText(L_STATION)) : "重建后工位选择应保留";
        assert "7".equals(fieldText(L_GOOD)) : "重建后数字应保留";
        // 空数据源回占位
        setTeams(new ArrayList<String>());
        tmSel = (org.swelement.ui.AstSelect) form.getField(L_TEAM);
        assert tmSel.getOptions().size() == 1 : "空班组应回单占位项";
        setTeams(java.util.Arrays.asList("甲班", "乙班"));

        // ---- ⑷b W18-T3 未入窗全零警告钉（owner-null 呈现守卫）：离屏构造〔不挂窗的真实
        //      形态；本节先于任何窗体可见，保 activeWindow()==null 前置〕提交三数字默认 0 →
        //      全零警告路。修前病理：warnAllZero → 全局门面 AstMessage.warning(text) →
        //      show(activeWindow()==null) → IAE（AstMessage :115 owner==null）灌回提交链。
        //      钉：不抛异常 + 不入列 + System.err 留痕（AstRecordList.notifyLoadError 范本） ----
        {
            final java.io.ByteArrayOutputStream woErr = new java.io.ByteArrayOutputStream();
            final java.io.PrintStream woPrevErr = System.err;
            final String woPrevLogEnc = System.setProperty(AstLog.ENCODING_PROPERTY, "UTF-8");   // 与截获流一致，见 utf8Err
            System.setErr(utf8Err(woErr));
            final AstWorkOrderReportPage offP = new AstWorkOrderReportPage();   // 未入窗真实形态
            offP.setStations(java.util.Arrays.asList("OP10", "OP20"));
            offP.setTeams(java.util.Arrays.asList("甲班", "乙班"));
            ((FormValueProvider) offP.form.getField(offP.L_STATION)).setFormValue("OP10");
            offP.setWorkOrder(new WorkOrder("WO-W18T3", "离屏样本", 100, 10));
            RuntimeException offThrew = null;
            try { offP.submitBtn.doClick(); }          // 三数字默认 0 → 全零警告路
            catch (RuntimeException ex) { offThrew = ex; }
            System.setErr(woPrevErr);
            if (woPrevLogEnc == null) System.clearProperty(AstLog.ENCODING_PROPERTY);
            else System.setProperty(AstLog.ENCODING_PROPERTY, woPrevLogEnc);
            String woErrText = new String(woErr.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            assert offThrew == null : "未入窗全零提交不得抛异常（呈现静默跳过）, got " + offThrew;
            assert offP.getEntryCount() == 0 : "全零提交不应入列";
            assert woErrText.contains("AstWorkOrderReportPage:")
                    && woErrText.contains(AstMessages.get("woreport.warn-all-zero"))
                    : "未入窗全零警告应 AstLog 留痕（静默跳过呈现）";
            assert !woErrText.contains("IllegalArgumentException")
                    : "未入窗全零警告不得抛 IAE（修前 AstMessage :115 病理）, got " + woErrText;
        }

        // ---- ⑸ 提交链路：负数拒绝 → 全零警告 → 合法提交 → 连续报工 ----
        final List<ReportEntry> cbEntries = new ArrayList<ReportEntry>();
        final List<ReportSummary> cbSummaries = new ArrayList<ReportSummary>();
        setReportListener(new ReportListener() {
            public void onReport(ReportEntry entry, ReportSummary summary) {
                cbEntries.add(entry);
                cbSummaries.add(summary);
            }
        });
        // 负数拒绝：错误行呈现，不回调不弹窗
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("-5");
        submitBtn.doClick();
        assert cbEntries.isEmpty() : "负数提交不应回调";
        assert table.getRowCount() == 0 : "负数提交不应入列";
        assert form.getErrors().containsKey(L_GOOD) : "负数应呈现字段错误行";
        // 全零拒绝：warning toast、不回调不入列
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("0");
        final javax.swing.JFrame f = new javax.swing.JFrame("WorkOrderReportPage SC");
        f.setSize(960, 720);
        f.add(page);
        f.setVisible(true);
        submitBtn.doClick();
        assert cbEntries.isEmpty() : "全零提交不应回调";
        assert table.getRowCount() == 0 : "全零提交不应入列";
        assert AstMessage.getVisibleCount(f) == 1 : "全零应弹 1 条 warning toast";
        // 合法提交：entry/summary/入表/清数字留工位
        ((FormValueProvider) form.getField(L_STATION)).setFormValue("OP10");
        ((FormValueProvider) form.getField(L_TEAM)).setFormValue("甲班");
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("12");
        ((FormValueProvider) form.getField(L_DEFECT)).setFormValue("2");
        ((FormValueProvider) form.getField(L_SCRAP)).setFormValue("1");
        submitBtn.doClick();
        assert cbEntries.size() == 1 : "合法提交应回调 1 次";
        ReportEntry e1 = cbEntries.get(0);
        assert e1.getStation().equals("OP10") && e1.getTeam().equals("甲班") : "entry 工位/班组";
        assert e1.getGood() == 12 && e1.getDefect() == 2 && e1.getScrap() == 1 : "entry 三量";
        assert e1.getTime().matches("\\d{2}:\\d{2}:\\d{2}") : "entry 时间 HH:mm:ss, got " + e1.getTime();
        assert cbSummaries.get(0).getGood() == 12 && cbSummaries.get(0).getTotal() == 15
                : "summary 应含本笔";
        assert getSummary().getGood() == 12 && getSummary().getDefect() == 2
                && getSummary().getScrap() == 1 : "getSummary 应重算";
        assert table.getRowCount() == 1 : "今日表应 1 行";
        assert table.getValueAt(0, 1).equals("OP10") : "行·工位";
        assert ((Integer) table.getValueAt(0, 2)).intValue() == 12 : "行·合格";
        assert ((Integer) table.getValueAt(0, 3)).intValue() == 2 : "行·不良";
        assert ((Integer) table.getValueAt(0, 4)).intValue() == 1 : "行·报废";
        assert table.getValueAt(0, 5).equals("甲班") : "行·班组";
        assert sumGood.getDisplayed() == 12d && sumDefect.getDisplayed() == 2d
                && sumScrap.getDisplayed() == 1d : "汇总行 Statistic 应刷新（禁动画落终值）";
        // 连续报工：数字清零、工位/班组保留
        assert "0".equals(fieldText(L_GOOD)) && "0".equals(fieldText(L_DEFECT))
                && "0".equals(fieldText(L_SCRAP)) : "提交后数字三字段应清零";
        assert "OP10".equals(fieldText(L_STATION)) && "甲班".equals(fieldText(L_TEAM))
                : "提交后工位/班组应保留（连续报工惯例）";
        assert form.getErrors().isEmpty() : "合法提交后字段错误应清除";

        // ---- ⑹ 多笔累计 + addReport 程序补录路 ----
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("8");
        ((FormValueProvider) form.getField(L_SCRAP)).setFormValue("3");
        submitBtn.doClick();
        assert cbEntries.size() == 2 : "第二笔应回调";
        assert cbSummaries.get(1).getGood() == 20 && cbSummaries.get(1).getScrap() == 4
                && cbSummaries.get(1).getTotal() == 26 : "第二笔 summary 应累计（含本笔 26）";
        assert table.getRowCount() == 2 : "今日表应 2 行";
        assert getSummary().getGood() == 20 : "多笔累计合格 20, got " + getSummary().getGood();
        assert sumGood.getDisplayed() == 20d : "累计合格 Statistic 应 20";
        addReport(new ReportEntry("08:05:00", "OP30", 6, 1, 0, "乙班"));
        assert getEntryCount() == 3 && table.getRowCount() == 3 : "补录应入列（不回调）";
        assert cbEntries.size() == 2 : "addReport 程序路不应触发 listener";
        assert getSummary().getGood() == 26 && getSummary().getDefect() == 3
                && getSummary().getTotal() == 33 : "补录后汇总应重算（26/3/4=33）";
        assert table.getValueAt(2, 1).equals("OP30") : "补录行工位";
        assert sumGood.getDisplayed() == 26d : "补录后 Statistic 应 26";
        // 回调异常 = 业务拒绝：不入列不清零
        setReportListener(new ReportListener() {
            public void onReport(ReportEntry entry, ReportSummary summary) {
                throw new IllegalStateException("boom（业务拒绝用例）");
            }
        });
        ((FormValueProvider) form.getField(L_GOOD)).setFormValue("5");
        submitBtn.doClick();
        assert getEntryCount() == 3 : "回调异常本笔不应入列";
        assert "5".equals(fieldText(L_GOOD)) : "回调异常数字不应清零";

        // ---- ⑺ 未设工单防路径：按钮禁用即拒（程序 doClick 亦不回调） ----
        final AstWorkOrderReportPage blank = new AstWorkOrderReportPage();
        blank.setStations(java.util.Arrays.asList("OP10"));
        final boolean[] blankCb = {false};
        blank.setReportListener(new ReportListener() {
            public void onReport(ReportEntry entry, ReportSummary summary) { blankCb[0] = true; }
        });
        ((FormValueProvider) blank.form.getField(blank.L_GOOD)).setFormValue("3");
        assert blank.submitBtn.isEnabled() == false : "未设工单按钮应禁用";
        blank.submitBtn.doClick();
        assert !blankCb[0] : "未设工单提交不应回调（禁用即拒）";

        // ---- ⑻ 渲染烟雾 + 双主题对比度 ----
        page.setSize(960, 720);
        page.doLayout();
        BufferedImage img = render(page);
        assert countNear(img, ThemeManager.getCurrent().getTextPrimary()) > 0
                : "整页渲染应有主文本色墨迹";
        String saved = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                Theme t = ThemeManager.getCurrent();
                assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " woreport 主文本", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(), tn + " woreport 正文", 4.5f);
                // W18-T5 disabled 墨双主题化：只读/提交中禁用钮渲染口径（textRegular 墨对
                // fillBase(钮底)/fillBlank(plain 底)——AstButton 禁用渲染分支同源）随 ⑻ 循环
                // 双主题覆盖（原构造期单主题断言移入本循环，旧注「随 ⑻ 循环一致」名实相符）
                assertContrast(t.getTextRegular(), t.getFillBase(),
                        tn + " woreport disabled ink on fillBase", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(),
                        tn + " woreport disabled ink on fillBlank", 4.5f);
            }
        } finally {
            ThemeManager.setCurrent(saved);
        }
        assert ThemeManager.getCurrent().getName().equals(saved) : "主题现场应恢复";

        // ---- ⑻b W17-T5：removeReport/updateReport/setSubmitting/setOnReport 异步/setReadOnly/setFormValues ----
        AstWorkOrderReportPage t5p = new AstWorkOrderReportPage();
        t5p.setStations(java.util.Arrays.asList("OP10", "OP20", "OP30"));
        t5p.setTeams(java.util.Arrays.asList("甲班", "乙班"));
        t5p.setWorkOrder(new WorkOrder("WO-T5", "轴承座", 100, 0));
        final javax.swing.JFrame f5 = new javax.swing.JFrame("WorkOrderReportPage T5");
        f5.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        f5.setSize(960, 720);
        f5.add(t5p);
        f5.setVisible(true);
        f5.validate();
        // updateReport：entries 原位替换 + table 行同步 + 汇总重算
        //（(target, updated) 引用对位——ReportEntry 不可变，单参无从改写）
        ReportEntry t5r1 = new ReportEntry("08:00:00", "OP10", 10, 1, 0, "甲班");
        ReportEntry t5r2 = new ReportEntry("09:00:00", "OP20", 20, 2, 1, "乙班");
        t5p.addReport(t5r1);
        t5p.addReport(t5r2);
        assert t5p.getEntryCount() == 2 && t5p.table.getRowCount() == 2 : "前置：两笔入列";
        ReportEntry t5r1u = new ReportEntry("08:00:00", "OP10", 15, 4, 2, "乙班");   // W18-T5：3-5 列改新值（原与原值相同掩盖漂移）
        t5p.updateReport(t5r1, t5r1u);
        assert t5p.getReports().get(0) == t5r1u && t5p.getEntryCount() == 2
                : "updateReport 应原位换新引用";
        assert ((Integer) t5p.table.getValueAt(0, 2)).intValue() == 15 : "table 行应同步新值";
        assert "OP10".equals(t5p.table.getValueAt(0, 1)) : "table 行其余列不动";
        // W18-T5 列 3-5 断言（updated 条目 3-5 列改新值——原条目与原值相同掩盖漂移）
        assert ((Integer) t5p.table.getValueAt(0, 3)).intValue() == 4
                : "updateReport 列 3 defect 应同步新值, got " + t5p.table.getValueAt(0, 3);
        assert ((Integer) t5p.table.getValueAt(0, 4)).intValue() == 2
                : "updateReport 列 4 scrap 应同步新值, got " + t5p.table.getValueAt(0, 4);
        assert "乙班".equals(t5p.table.getValueAt(0, 5))
                : "updateReport 列 5 team 应同步新值, got " + t5p.table.getValueAt(0, 5);
        assert t5p.getSummary().getGood() == 35 && t5p.getSummary().getDefect() == 6
                && t5p.getSummary().getTotal() == 44 : "汇总应重算（good 15+20/defect 4+2/total 44）";
        assert t5p.sumGood.getDisplayed() == 35d : "汇总行 Statistic 应刷新";
        threw = false;
        try { t5p.updateReport(null, t5r1u); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "updateReport(null target) 应 IAE"; threw = false;
        try { t5p.updateReport(t5r1u, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "updateReport(null updated) 应 IAE"; threw = false;
        t5p.updateReport(new ReportEntry("x", "s", 1, 0, 0, "t"), t5r1u);
        assert t5p.getEntryCount() == 2 : "updateReport 未命中应静默 no-op";
        // removeReport：命中移除 + 行同步 + 汇总重算；未命中 no-op；null IAE
        t5p.removeReport(t5r2);
        assert t5p.getEntryCount() == 1 && t5p.table.getRowCount() == 1 : "removeReport 应移行";
        assert t5p.getReports().get(0) == t5r1u : "余行应原引用";
        assert t5p.getSummary().getGood() == 15 && t5p.sumGood.getDisplayed() == 15d : "汇总应重算";
        t5p.removeReport(t5r2);
        assert t5p.getEntryCount() == 1 : "removeReport 未命中应静默 no-op";
        threw = false;
        try { t5p.removeReport(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "removeReport(null) 应 IAE";
        // setSubmitting：按钮禁用/防重、退出恢复；与设单并联调和（任一即禁用）
        assert !t5p.submitting : "默认非提交态";
        t5p.setSubmitting(true);
        assert !t5p.submitBtn.isEnabled() : "提交中应禁用报工按钮（防重）";
        t5p.setWorkOrder(new WorkOrder("WO-T5b", "m", 50, 0));
        assert !t5p.submitBtn.isEnabled() : "提交中设单按钮仍禁用（并联调和）";
        t5p.setSubmitting(true);   // 幂等
        assert !t5p.submitBtn.isEnabled() : "setSubmitting 幂等不动作";
        t5p.setSubmitting(false);
        assert t5p.submitBtn.isEnabled() : "退出提交态应恢复按钮";
        // setOnReport 异步通道：回调收尾落列/拒绝；同步 listener 挂起不触发（两通道共存——异步优先）
        final List<ReportEntry> syncCb5 = new ArrayList<ReportEntry>();
        final List<ReportEntry> asyncCb5 = new ArrayList<ReportEntry>();
        t5p.setReportListener(new ReportListener() {
            public void onReport(ReportEntry entry, ReportSummary summary) { syncCb5.add(entry); }
        });
        ((FormValueProvider) t5p.form.getField(L_STATION)).setFormValue("OP10");
        ((FormValueProvider) t5p.form.getField(L_TEAM)).setFormValue("甲班");
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("12");
        t5p.setOnReport(new java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>>() {
            public void accept(ReportEntry entry, java.util.function.Consumer<Boolean> finish) {
                asyncCb5.add(entry);
                finish.accept(Boolean.TRUE);   // EDT 收尾——落列
            }
        });
        dispatchClick(t5p.submitBtn);
        assert asyncCb5.size() == 1 && syncCb5.isEmpty()
                : "异步通道配置时同步 listener 应挂起（异步优先——javadoc 写死）, async="
                  + asyncCb5.size() + " sync=" + syncCb5.size();
        assert t5p.getEntryCount() == 2 && t5p.table.getRowCount() == 2 : "收尾 true 应落列";
        assert "0".equals(t5p.fieldText(L_GOOD)) : "收尾落列后数字应清零（同步口径同）";
        // 收尾 false = 拒绝：不入列、数字保留（可改后重报）
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("6");
        t5p.setOnReport(new java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>>() {
            public void accept(ReportEntry entry, java.util.function.Consumer<Boolean> finish) {
                finish.accept(Boolean.FALSE);
            }
        });
        dispatchClick(t5p.submitBtn);
        assert t5p.getEntryCount() == 2 : "收尾 false 不应落列";
        assert "6".equals(t5p.fieldText(L_GOOD)) : "收尾 false 数字应保留";
        // 收尾重复调用忽略（首个结果生效——防双落列）
        t5p.setOnReport(new java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>>() {
            public void accept(ReportEntry entry, java.util.function.Consumer<Boolean> finish) {
                finish.accept(Boolean.TRUE);
                finish.accept(Boolean.FALSE);   // 迟到收尾应忽略
            }
        });
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("3");
        dispatchClick(t5p.submitBtn);
        assert t5p.getEntryCount() == 3 : "首个收尾应生效（落列一次）";
        assert "0".equals(t5p.fieldText(L_GOOD)) : "首个收尾 true 应清零（迟到 false 忽略）";
        // 非 EDT 收尾 → 内部 marshal 回 EDT（AsyncTasks 先例——终态回调必在 EDT）
        final Thread[] bg5 = new Thread[1];
        t5p.setOnReport(new java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>>() {
            public void accept(final ReportEntry entry, final java.util.function.Consumer<Boolean> finish) {
                bg5[0] = new Thread(new Runnable() {
                    public void run() { finish.accept(Boolean.TRUE); }   // 后台线程收尾
                });
                bg5[0].start();
            }
        });
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("4");
        dispatchClick(t5p.submitBtn);
        // AwaitUtil 嵌套泵等待（EDT 内不阻塞派发——bg 线程 invokeLater marshal 排空后落列）
        org.swelement.framework.util.AwaitUtil.edtAwait(
                new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() { return t5p.getEntryCount() == 4; }
                }, 5000, "非 EDT 收尾 marshal 回 EDT 落列");
        assert t5p.getEntryCount() == 4 : "非 EDT 收尾应 marshal 回 EDT 落列, got " + t5p.getEntryCount();
        // 异步回调抛异常 = 拒绝：留痕不外抛、不入列不清零（同步异常同口径）
        t5p.setOnReport(new java.util.function.BiConsumer<ReportEntry, java.util.function.Consumer<Boolean>>() {
            public void accept(ReportEntry entry, java.util.function.Consumer<Boolean> finish) {
                throw new IllegalStateException("boom-async");
            }
        });
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("9");
        dispatchClick(t5p.submitBtn);
        assert t5p.getEntryCount() == 4 && "9".equals(t5p.fieldText(L_GOOD))
                : "异步回调异常应不入列不清零";
        // null 清除 → 恢复同步通道
        t5p.setOnReport(null);
        ((FormValueProvider) t5p.form.getField(L_GOOD)).setFormValue("5");
        dispatchClick(t5p.submitBtn);
        assert syncCb5.size() == 1 : "清除异步后应恢复同步通道";
        assert t5p.getEntryCount() == 5 && "0".equals(t5p.fieldText(L_GOOD)) : "同步路照常落列清零";
        // setReadOnly：报工路径拒改——提交/删改拒；addReport 预灌与 setFormValues 回填不拒
        AstWorkOrderReportPage t5ro = new AstWorkOrderReportPage();
        t5ro.setStations(java.util.Arrays.asList("OP10"));
        t5ro.setTeams(java.util.Arrays.asList("甲班"));
        t5ro.setWorkOrder(new WorkOrder("WO-RO", "m", 100, 0));
        final ReportEntry roR5 = new ReportEntry("08:00:00", "OP10", 8, 0, 0, "甲班");
        t5ro.addReport(roR5);
        final List<ReportEntry> roSync5 = new ArrayList<ReportEntry>();
        t5ro.setReportListener(new ReportListener() {
            public void onReport(ReportEntry entry, ReportSummary summary) { roSync5.add(entry); }
        });
        t5ro.setReadOnly(true);
        assert !t5ro.submitBtn.isEnabled() : "readOnly 应禁用报工按钮";
        ((FormValueProvider) t5ro.form.getField(L_GOOD)).setFormValue("7");
        dispatchClick(t5ro.submitBtn);
        assert roSync5.isEmpty() && t5ro.getEntryCount() == 1 : "readOnly 提交应拒（程序路双保险）";
        assert "7".equals(t5ro.fieldText(L_GOOD)) : "readOnly 数字不清零";
        t5ro.removeReport(roR5);
        assert t5ro.getEntryCount() == 1 : "readOnly removeReport 应拒";
        t5ro.updateReport(roR5, new ReportEntry("08:00:00", "OP10", 9, 0, 0, "甲班"));
        assert t5ro.getReports().get(0).getGood() == 8 : "readOnly updateReport 应拒";
        t5ro.addReport(new ReportEntry("09:00:00", "OP10", 2, 0, 0, "甲班"));
        assert t5ro.getEntryCount() == 2
                : "readOnly addReport 预灌不拒（回显通道——ChecklistCard loadResults 同口径）";
        t5ro.setFormValues("OP10", "甲班", "1", null, null);
        assert "1".equals(t5ro.fieldText(L_GOOD)) : "readOnly setFormValues 回填不拒";
        t5ro.setReadOnly(true);   // 幂等
        assert t5ro.getEntryCount() == 2 : "setReadOnly 幂等不动作";
        t5ro.setReadOnly(false);
        assert t5ro.submitBtn.isEnabled() : "退出只读应恢复按钮";
        t5ro.removeReport(roR5);
        assert t5ro.getEntryCount() == 1 : "退出只读删改应恢复";
        // 禁用文字组合 AA（submitting/readOnly 禁用钮渲染口径 = textRegular 墨对
        // fillBase(钮底)/fillBlank(plain 底)——AstButton 禁用渲染分支同源）：W18-T5 双主题化
        // 断言已移入 ⑻ 双主题循环（原此处单主题执行、注释「随 ⑻ 循环一致」高估——名实相符）
        // setFormValues：值填充≠setStations/setTeams 选项列表（不重建表单/不动选项；null=保留现值）
        AstWorkOrderReportPage t5fv = new AstWorkOrderReportPage();
        t5fv.setStations(java.util.Arrays.asList("OP10", "OP20", "OP30"));
        t5fv.setTeams(java.util.Arrays.asList("甲班", "乙班"));
        t5fv.setFormValues("OP20", "乙班", "7", "3", "1");
        assert "OP20".equals(t5fv.fieldText(L_STATION)) && "乙班".equals(t5fv.fieldText(L_TEAM))
                && "7".equals(t5fv.fieldText(L_GOOD)) && "3".equals(t5fv.fieldText(L_DEFECT))
                && "1".equals(t5fv.fieldText(L_SCRAP)) : "setFormValues 五字段应回填";
        t5fv.setFormValues("OP30", null, null, "5", null);
        assert "OP30".equals(t5fv.fieldText(L_STATION)) : "工位应更新";
        assert "乙班".equals(t5fv.fieldText(L_TEAM)) : "null 班组应保留";
        assert "7".equals(t5fv.fieldText(L_GOOD)) : "null 合格应保留";
        assert "5".equals(t5fv.fieldText(L_DEFECT)) : "不良应更新";
        assert "1".equals(t5fv.fieldText(L_SCRAP)) : "null 报废应保留";
        org.swelement.ui.AstSelect fvSel5 = (org.swelement.ui.AstSelect) t5fv.form.getField(L_STATION);
        assert fvSel5.getOptions().size() == 3 : "setFormValues 不动选项列表（≠setStations）";
        assert countInstances(t5fv, AstDynamicForm.class) == 1 : "setFormValues 不重建表单";
        // 回填后重设数据源：值照常保留（既有 rebuildForm 回填通道不冲突）
        t5fv.setTeams(java.util.Arrays.asList("甲班", "乙班", "丙班"));
        assert "乙班".equals(t5fv.fieldText(L_TEAM)) : "重建后 setFormValues 已填值应保留";
        f5.dispose();

        // ---- ⑼ i18n：zh 锚点 + en 新构造解析 ----
        assert "报工".equals(AstMessages.get("woreport.form.submit"))
                : "zh submit=" + AstMessages.get("woreport.form.submit");
        assert "合格/不良/报废不能全为 0".equals(AstMessages.get("woreport.warn-all-zero"))
                : "zh warn=" + AstMessages.get("woreport.warn-all-zero");
        assert "工单信息".equals(AstMessages.get("woreport.wo.title"))
                && "今日报工".equals(AstMessages.get("woreport.today.title")) : "zh 节标题";
        AstMessages.setLocale(Locale.ENGLISH);
        try {
            AstWorkOrderReportPage en = new AstWorkOrderReportPage();
            assert en.form.getField("Station") != null : "en 表单字段应按英文标签装配";
            assert en.form.getField("Team") != null && en.form.getField("Good qty") != null
                    : "en 班组/数量字段标签";
            assert "Report".equals(primaryButtonOf(en).getText())
                    : "en 报工按钮文案, got " + primaryButtonOf(en).getText();
            assert "No work order set. Call setWorkOrder first."
                    .equals(AstMessages.get("woreport.wo-empty")) : "en 占位文案";
            assert "Good/defect/scrap cannot all be zero"
                    .equals(AstMessages.get("woreport.warn-all-zero")) : "en 全零警告";
            assert "Today's reports".equals(AstMessages.get("woreport.today.title"))
                    : "en 节标题";
        } finally {
            AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
        }
        assert Locale.SIMPLIFIED_CHINESE.equals(AstMessages.getLocale()) : "i18n 现场应恢复 zh-CN";

        f.dispose();
    }

    /** 工单卡第 i 项的值（自检辅助；woWindow 与 addItem 同序登记）。 */
    private String woValue(int i) {
        return woWindow.size() > i ? woWindow.get(i) : null;
    }

    /** 自检辅助：原始 MouseEvent 直派点击按钮（press→release→clicked 序列；AstButton
     *  动作在 release 触发——不经 doClick 以走真实事件通道，W17-T2 评审修复口径）。 */
    private static void dispatchClick(Component c) {
        long now = System.currentTimeMillis();
        int x = Math.max(1, c.getWidth() / 2);
        int y = Math.max(1, c.getHeight() / 2);
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_PRESSED,
                now, java.awt.event.MouseEvent.BUTTON1_MASK, x, y, 1, false));
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_RELEASED,
                now, java.awt.event.MouseEvent.BUTTON1_MASK, x, y, 1, false));
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_CLICKED,
                now, java.awt.event.MouseEvent.BUTTON1_MASK, x, y, 1, false));
    }

    /** 自检辅助：树内 PRIMARY 报工按钮（BFS 定位）。 */
    private static AstButton primaryButtonOf(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.PRIMARY.ordinal()) {
                return (AstButton) c;
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** 自检辅助：离屏渲染组件树。 */
    private static BufferedImage render(Component c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：近似色像素计数（±30 容差，AstStatistic 同款口径）。 */
    private static int countNear(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                        && Math.abs(b - c.getBlue()) <= 30) n++;
            }
        return n;
    }

    /** 自检辅助：子树内某类型实例计数（AstKpiBoard 同款）。 */
    private static int countInstances(Container root, Class<?> type) {
        int n = 0;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (type.isInstance(c)) n++;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }
}
