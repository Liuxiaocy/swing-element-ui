package org.swelement.composite;

import org.swelement.chart.SpcStatistics;
import org.swelement.chart.SpcStatistics.SpcRule;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstControlChart;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstSection;
import org.swelement.ui.AstSegmented;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * SPC 质量分析工作台（组合层，场景后缀 <b>Page</b>，批三 MES 领域件·spec §批三追加）：
 * 顶部模式切换条（{@link AstSegmented}：I-MR ↔ X̄-R ↔ I）+ 主区 {@link AstControlChart}
 * （全能力主图）+ 底部双面板（{@link AstSplit} 左右分栏：左 = 判异清单 {@link AstTable}
 * 三列〔样本号/规则/说明〕，右 = 过程能力 {@link AstDescriptions}〔Cp/Cpk/σ̂/均值/违规点占比〕）
 * ——「灌一批样本、看图、看判异归因、看过程能力」场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstSpcAnalysisPage page = new AstSpcAnalysisPage();
 *   page.setSamples(values);                    // 主数据（I 图口径；X̄-R 由 setSubgroupSize 切）
 *   page.setLslUsl(96, 106);                    // 规格限 → Cp/Cpk 行 + 主图 LSL/USL 虚线参考线
 *   page.setViolationRules(SpcRule.R1, SpcRule.R2);   // Nelson 子集（默认全四）
 *   page.setSampleLabels(timestamps);           // 样本号列显示时间戳/批次号（缺省 1..n）
 * </pre></p>
 *
 * <p><b>统计不重复实现（单源纪律）</b>：判异归因 = 底层 {@link AstControlChart#getViolations()}
 * 逐点经 {@link SpcStatistics#violatedRulesAt} 单源判定（Nelson 段）+ 内建超限规则段
 * （I-MR：{@link SpcStatistics#movingRanges}/{@link SpcStatistics#mrLimits} 公开限值比对
 * MR-UCL；X̄-R：{@link SpcStatistics#xbarChart} 公开统计比对 R-UCL/R-LCL）——归因串与底层
 * hover 的 {@code violatedRuleLabel} 同式（"Nelson R1+MR-UCL"）；能力指数 I 模式直调
 * {@link SpcStatistics#cp}/{@link SpcStatistics#cpk}，X̄-R 子组模式按底层
 * {@link AstControlChart#getCapabilitySummary()} 同式内联（σ̂=R̄/d2(n) 个体口径，公式同源
 * ——SpcStatistics.cp 仅覆盖 MR 口径，子组分支与底层角标同一公式，不另立第二套真相）。</p>
 *
 * <p><b>模式切换与互斥（读源裁定）</b>：底部 {@link AstControlChart} 的 I-MR
 * （{@code setShowMr}）与 X̄-R（{@code setSubgroupSize} ≥2）互斥由底层 IAE 兜底——
 * {@link #setShowMr}/{@link #setSubgroupSize} 透传时冲突组合照抛 IAE（程序路显式声明）；
 * 顶部切换条则<b>自身先解除冲突项再落地</b>（I-MR ← → X̄-R 切换先复位对方轴，全程无 IAE），
 * 且样本不足以满组（N &lt; n）时拒绝切入 X̄-R（分段选中回弹到原模式，不炸——
 * {@link AstSegmented} 无逐段禁用 API，回弹即「禁用冲突项」的等效呈现）。程序 setter
 * 成功后切换条选中自动同步。X̄-R 分段入口使用的子组大小 = 最近一次 {@link #setSubgroupSize}
 * 设定值（默认 5，SPC 惯例）。</p>
 *
 * <p><b>规格限参考线（裁定）</b>：{@link AstControlChart} 自身无 LSL/USL 参考线 API，但其
 * 基类 {@code AstChart.addReferenceLine(value, label)} 公开继承可用——本件在
 * {@link #setLslUsl} 时先清后加两条默认墨色虚线（标签 "USL"/"LSL"，色/虚线形态随基类
 * refLineInk 主题派生），与组件自带控制线互不干扰（底层既有契约：组件控制线不占用户
 * 参考线 API）。重复 setLslUsl = 清旧加新。</p>
 *
 * <p><b>联动收口</b>：setSamples / appendSamples / setSubgroupSize / setShowMr /
 * setViolationRules / setLslUsl / clearSpecLimits / setSampleLabels / 模式切换全部经私有
 * {@code refreshPanels()} 单一出口重算底部双面板（判异清单行数 ≡ 底层 getViolations；
 * 能力面板随模式/规格限/规则集重算）。</p>
 *
 * <p><b>i18n</b>：本件自有文案前缀 {@code spcpage.*}（模式/面板标题/列名/未设置规格限/
 * 规则说明，批 12 四份同源）；"USL"/"LSL"/"Nelson R#"/"MR-UCL" 等为 SPC 标准记号不翻译；
 * 数值格式 σ̂/μ 4 位小数、Cp/Cpk 2 位（与底层能力角标同式 BigDecimal HALF_UP）。</p>
 *
 * <p><b>W17-T6 增补</b>：规格限清空 {@link #clearSpecLimits}（立项 javadoc 明文留白
 * ——本版立项即补：规格限 + 主图 USL/LSL 参考线一并撤，chart 同步）；批量样本增量
 * {@link #appendSamples}（底层 {@code appendSample} 单样本通道同源——滚动窗口/子组
 * 静默积累口径一致）；违规点点击回调 {@link #setOnViolationClicked}（判异清单行点击
 * ——负载 (行号, 违规点下标) 快照）；模式切换公开回调 {@link #setOnModeChanged}
 * （既有分段私有接线转公开——分段用户路 + 程序 setter 路统一）；状态透出
 * {@link #isShowMr()}/{@link #getSubgroupSize()}（页级转发底层读数）；加载态
 * {@link #setLoading(boolean)}（统一模式：主图区切骨架卡）。</p>
 *
 * <p><b>V1 边界（留档，W17-T6 更新）</b>：无 loader 通道（setSamples 整批重灌 + 批量
 * 增量 appendSamples；实时逐样本通道归底层 appendSample 不透出）；不透出底层
 * addCustomRule（自定义规则归因留后续批次）；clearSpecLimits 对外 API 已补（立项
 * javadoc 原明文留白「无 clearSpecLimits 对外 API（重复 setLslUsl 覆盖即可）」——
 * W17-T6 立项即补）；底部不汇总多特性/多参数（一页一特性，多页并置）。</p>
 */
public class AstSpcAnalysisPage extends AstContainerComponent {

    /** 分段下标：I-MR 联图模式。 */
    private static final int MODE_IMR = 0;
    /** 分段下标：X̄-R 子组模式。 */
    private static final int MODE_XBAR = 1;
    /** 分段下标：单值 I 模式（默认）。 */
    private static final int MODE_I = 2;
    /** 分段切入 X̄-R 时使用的默认子组大小（SPC 惯例 n=5）。 */
    private static final int DEFAULT_SUBGROUP_SIZE = 5;
    /** 底部双面板最小首选高（px）。 */
    private static final int BOTTOM_PREF_HEIGHT = 224;
    /** 主图区二态卡约束名：控制图（默认）。 */
    private static final String CARD_CHART = "chart";
    /** 主图区二态卡约束名：加载骨架卡。 */
    private static final String CARD_LOADING = "loading";
    /** 能力面板「无定义」占位（样本 &lt;2 或零变异 σ̂=0——区别于「未设置」规格限）。 */
    private static final String NA = "—";
    /** 多规则说明列连接符（locale 中性）。 */
    private static final String DESC_SEP = "; ";

    /** 主图（全能力：控制线/判异标红/hover 归因/能力角标）。 */
    private final AstControlChart chart = new AstControlChart();
    /** 模式切换条（I-MR / X̄-R / I）。 */
    private final AstSegmented segmented = new AstSegmented();
    /** 判异清单表（三列：样本号/规则/说明）。 */
    private final AstTable table;
    /** 过程能力面板（Cp/Cpk/σ̂/均值/违规点占比）。 */
    private final AstDescriptions capability = new AstDescriptions(1);
    /** 单值样本快照（chart 接受后缓存；能力面板/归因序列源）。 */
    private double[] samples;
    /** 类目标签快照（样本号列显示；null = 数字号 1..n）。 */
    private List<String> sampleLabels;
    /** 规格限（null = 未设；[0]=usl、[1]=lsl——与底层存储同序）。 */
    private double[] specLimits;
    /** 最近一次 setSubgroupSize 设定值（分段 X̄-R 入口用；默认 5）。 */
    private int lastSubgroupSize = DEFAULT_SUBGROUP_SIZE;
    /** 程序 setter → 分段选中同步的防回环守卫（同步期分段监听不触发 applyMode）。 */
    private boolean syncing;
    /** 违规点点击回调（W17-T6；负载 (清单行号, 违规点下标) 快照；null = 未配置）。 */
    private java.util.function.BiConsumer<Integer, Integer> onViolationClicked;
    /** 模式切换回调（W17-T6；负载新模式分段下标；null = 未配置）。 */
    private java.util.function.IntConsumer onModeChanged;
    /** 上次通知的模式下标（水位去重；构造末定基线——装配非切换，SectionCard tab 先例）。 */
    private int lastNotifiedMode = MODE_I;
    /** 违规点下标快照（refreshPanels 与清单行同源登记；点击回调负载源——W17-T6）。 */
    private final List<Integer> violationPoints = new ArrayList<Integer>();
    /** 加载态骨架（W17-T6 统一模式——主图区 LIST 三行；动画仅加载期运行）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
    /** 主图区二态卡宿主（CardLayout：控制图 ↔ 加载骨架卡）。 */
    private final JPanel chartZone = new JPanel(new CardLayout());
    /** 加载骨架卡（loading 可见性探针——W17-T6）。 */
    private final JPanel loadingCard = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 24));
    /** 当前是否处于加载态（幂等守卫——W17-T6）。 */
    private boolean loading;

    /**
     * 构造：顶控制条（模式分段）+ 主区控制图 + 底部左右分栏（判异清单 | 过程能力），
     * 初态 = I 模式空数据（能力面板五项占位）。
     */
    public AstSpcAnalysisPage() {
        setLayout(new BorderLayout());
        setOpaque(false);
        // 顶部控制条：左对齐流式（分段自备档位高度）
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topBar.setOpaque(false);
        segmented.addItem(AstMessages.get("spcpage.mode.imr"));
        segmented.addItem(AstMessages.get("spcpage.mode.xbar-r"));
        segmented.addItem(AstMessages.get("spcpage.mode.i"));
        segmented.addSelectionListener(new java.util.function.IntConsumer() {
            @Override public void accept(int idx) { onSegmentSelected(idx); }
        });
        topBar.add(segmented);
        // 判异清单（列名构造期解析——V1 已渲染组件不随 locale 切换自动刷新，AstMessages 既有契约）
        table = new AstTable(new AstTableColumn[]{
                new AstTableColumn(AstMessages.get("spcpage.col.sample"), 96),
                new AstTableColumn(AstMessages.get("spcpage.col.rule"), 170),
                new AstTableColumn(AstMessages.get("spcpage.col.desc"), 330)});
        wireViolationClick();   // W17-T6：违规点点击回调接线（内层 JTable 定位一次，表不重建）
        AstSection violationSection = new AstSection(AstMessages.get("spcpage.panel.violations"));
        violationSection.add(table);
        // 过程能力（单列；AstSection 已带框，描述列表退框避免双框）
        capability.setBorderVisible(false);
        AstSection capabilitySection = new AstSection(AstMessages.get("spcpage.panel.capability"));
        capabilitySection.add(capability);
        // 底部左右分栏（左清单 0.55 / 右能力 0.45），最小高兜底
        final AstSplit bottom = new AstSplit(violationSection, capabilitySection);
        bottom.setResizeWeight(0.55);
        JPanel bottomHost = new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                d.height = Math.max(d.height, BOTTOM_PREF_HEIGHT);
                return d;
            }
        };
        bottomHost.setOpaque(false);
        bottomHost.add(bottom, BorderLayout.CENTER);
        add(topBar, BorderLayout.NORTH);
        // W17-T6 主图区二态卡（控制图 ↔ 加载骨架卡；顶部分段与底部双面板不遮——
        // ToolLife 统计头不遮同口径）：骨架动画仅加载期运行（零空闲时钟）
        loadingSkeleton.setAnimated(false);
        loadingCard.setOpaque(false);
        loadingCard.add(loadingSkeleton);
        loadingCard.setVisible(false);   // 初态确定性：非加载卡不可见（布局前 isVisible 显式钉死）
        chartZone.setOpaque(false);
        chartZone.add(chart, CARD_CHART);
        chartZone.add(loadingCard, CARD_LOADING);
        add(chartZone, BorderLayout.CENTER);
        add(bottomHost, BorderLayout.SOUTH);
        // 初态：I 模式选中（同步守卫——构造期不触发 applyMode）
        syncing = true;
        segmented.setSelectedIndex(MODE_I);
        syncing = false;
        refreshPanels();
        lastNotifiedMode = currentModeIndex();   // W17-T6 模式回调基线（装配非切换）
    }

    // ==================== 公开 API（spec 契约照实现） ====================

    /**
     * 设置主数据（唯一数据入口，透传底层）：全有限/子组满组校验由底层
     * {@link AstControlChart#setSamples} 把关（IAE 附值透传，本件缓存不动），接受后
     * 缓存快照并重算底部双面板。零变异平线为合法输入（判异清单空、能力指数无定义占位）。
     *
     * @param values 单值样本（非 null、全有限；X̄-R 模式下须 ≥ 子组大小）
     * @throws IllegalArgumentException 透传底层校验（null/非有限/子组不满组）
     */
    public void setSamples(double[] values) {
        chart.setSamples(values); // 先底层（IAE 时本件状态不动）
        samples = values.clone();
        refreshPanels();
    }

    /**
     * 批量追加样本（W17-T6 增量口，{@link #setSamples} 全量替换外）：逐值经底层
     * {@code appendSample} 单通道灌入（滚动窗口滑出/子组模式静默积累等底层既有口径
     * 一致生效），成功后快照与底层 {@code getSamples()} 同源重同步（超窗滑出首部时
     * 本件缓存同步收紧）并重算底部双面板。<b>all-or-nothing</b>：null / 含非有限值
     * 整批预校验先行（IAE 时本件与底层状态均不动，不半灌）；空数组 = no-op。
     *
     * @param values 追加样本（非 null、全有限；空数组 no-op）
     * @throws IllegalArgumentException values 为 null 或含非有限值（消息附下标/值）
     */
    public void appendSamples(double[] values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        for (int i = 0; i < values.length; i++) {   // 全批预校验先行（不半灌）
            if (!Double.isFinite(values[i]))
                throw new IllegalArgumentException("values must be finite: v[" + i + "]=" + values[i]);
        }
        for (int i = 0; i < values.length; i++) {
            chart.appendSample(values[i]);   // 底层增量单通道（appendData 恒拒口径不变）
        }
        samples = chart.getSamples();   // 快照与底层同源（滚动窗口超限滑出后同步收紧）
        refreshPanels();
    }

    /**
     * 设置子组大小（透传底层，2..10 = X̄-R 联图、0 = 回单值 I 模式）：成功后记忆为
     * 分段 X̄-R 入口的子组大小，分段选中自动同步。冲突组合（I-MR 开启时 n≥2 /
     * 样本不足以满组）由底层 IAE 兜底透传；分段切换路径见类注释「模式切换与互斥」。
     *
     * @param n 0（I 模式）或 2..10
     * @throws IllegalArgumentException 透传底层（越界/与 I-MR 互斥/样本不足）
     */
    public void setSubgroupSize(int n) {
        chart.setSubgroupSize(n); // 先底层（IAE 时本件状态不动）
        if (n >= 2) lastSubgroupSize = n;
        syncSegmented();
        refreshPanels();
        notifyModeChanged();   // W17-T6：程序路模式变化通知（水位去重）
    }

    /**
     * 开关 I-MR 联图（透传底层）：成功后分段选中自动同步。X̄-R 模式下开 MR 由底层
     * IAE 兜底（两种统计体系互斥）；分段切换路径自身先解除冲突项（无 IAE）。
     *
     * @param b true = 主图 + MR 副图（MR-UCL 判异并入清单）
     * @throws IllegalArgumentException X̄-R 模式下 b=true（透传底层互斥守卫）
     */
    public void setShowMr(boolean b) {
        chart.setShowMr(b);
        syncSegmented();
        refreshPanels();
        notifyModeChanged();   // W17-T6：程序路模式变化通知（水位去重）
    }

    /** @return 底层当前是否 I-MR 联图（W17-T6 页级透出——读数与 chart 内部一致） */
    public boolean isShowMr() { return chart.isShowMr(); }

    /** @return 底层当前子组大小（0 = 单值 I 模式；2..10 = X̄-R；W17-T6 页级透出） */
    public int getSubgroupSize() { return chart.getSubgroupSize(); }

    /**
     * 设置判异规则集（Nelson 1-4 任选非空子集，varargs → 底层集合口径透传）：成功后
     * 清单归因与能力面板违规占比同步重算。
     *
     * @param rules 启用规则（null 数组/空/含 null 元素 → IllegalArgumentException）
     */
    public void setViolationRules(SpcRule... rules) {
        if (rules == null) throw new IllegalArgumentException("rules must not be null");
        chart.setViolationRules(Arrays.asList(rules)); // 空/含 null 由底层校验 IAE
        refreshPanels();
    }

    /**
     * 设置规格限：① 透传底层 {@link AstControlChart#setSpecLimits}（能力角标/统计口径）；
     * ② 主图叠加 LSL/USL 两条默认墨色虚线参考线（基类 addReferenceLine 公开 API——
     * 组件控制线不占参考线 API，两组线互不干扰，见类注释「规格限参考线」裁定）；
     * ③ 能力面板出现 Cp/Cpk 行（此前为「未设置」占位）。重复调用清旧加新。
     *
     * @param lsl 规格下限（有限）
     * @param usl 规格上限（有限，须 &gt; lsl）
     * @throws IllegalArgumentException 非有限或 usl ≤ lsl（透传底层校验）
     */
    public void setLslUsl(double lsl, double usl) {
        chart.setSpecLimits(usl, lsl); // 底层参数序 (usl, lsl)；IAE 时本件状态不动
        specLimits = new double[]{usl, lsl};
        chart.clearReferenceLines();
        chart.addReferenceLine(usl, "USL");
        chart.addReferenceLine(lsl, "LSL");
        refreshPanels();
    }

    /**
     * 清除规格限（W17-T6——立项 javadoc 原明文留白「无 clearSpecLimits 对外 API（重复
     * setLslUsl 覆盖即可）」随本版立项即补）：① 底层 {@link AstControlChart
     * #clearSpecLimits} 透传（能力角标随隐）；② {@link #setLslUsl} 加挂的 USL/LSL
     * 两条参考线一并撤（清旧加新的「清」半边——chart 同步）；③ 本件快照复位 →
     * 能力面板 Cp/Cpk 行回「未设置」占位（其余三项照常）。未设规格限时调用幂等
     * （状态本就为空）。清后可重设（setLslUsl 通道不受影响）。
     */
    public void clearSpecLimits() {
        chart.clearSpecLimits();       // 底层规格限清空（角标随隐）
        chart.clearReferenceLines();   // USL/LSL 参考线一并撤（chart 同步）
        specLimits = null;
        refreshPanels();               // Cp/Cpk 回「未设置」占位（联动单一收口）
    }

    /**
     * 设置类目标签（样本号列显示时间戳/批次号等业务标识）：I/I-MR 按<b>样本下标</b>取用；
     * X̄-R 的违规 idx 是<b>子组号</b>，须乘子组大小映射回样本下标再取标签（批 C 修复，
     * 底层 getViolations 索引 = 子组号），越界/未设置回退数字号 1..n。
     * 空列表 = 清除回数字号。构造快照，后续列表变异不影响。
     *
     * @param labels 标签列表（非 null、元素非 null；长度 ≤ 样本数时超出部分回退数字号）
     * @throws IllegalArgumentException labels 为 null 或含 null 元素（消息附下标）
     */
    public void setSampleLabels(List<String> labels) {
        if (labels == null) throw new IllegalArgumentException("labels must not be null");
        for (int i = 0; i < labels.size(); i++) {
            if (labels.get(i) == null)
                throw new IllegalArgumentException("labels must not contain null: index=" + i);
        }
        sampleLabels = new ArrayList<String>(labels);
        refreshPanels();
    }

    // ==================== 违规点点击回调（W17-T6） ====================

    /**
     * 设违规点点击公开回调（W17-T6）：点击底部判异清单行即触发。负载为
     * <b>(清单行号 row, 违规点下标 idx)</b> 不可变快照（两个装箱 Integer，W16 终审
     * M-1 快照口径）——idx 与底层 {@code getViolations()} 同一口径（I/I-MR 模式 =
     * 样本下标、X̄-R 模式 = 子组下标；换算样本号见清单首列 {@code sampleLabelOf}
     * 同式：X̄-R 下 idx × 子组大小 = 样本下标）。行号/下标取自最近一次
     * {@code refreshPanels} 的违规点快照（与清单行一一同源，模式/数据切换后旧负载
     * 不漂移）。仅实际点击清单行触发（程序路径无「点击」语义不派发）；空清单/
     * 越界行点击不动作。回调异常经 System.err 留痕不外抛（清单渲染不受扰）。传
     * {@code null} 清除回调。
     *
     * @param cb 违规点点击回调（null = 清除）
     */
    public void setOnViolationClicked(java.util.function.BiConsumer<Integer, Integer> cb) {
        this.onViolationClicked = cb;
    }

    /** 违规点点击接线（构造期一次）：定位判异清单内层 JTable（表不重建，BomExplorerView
     *  同款定位）挂真实鼠标点击监听——行号经 rowAtPoint 直读，越界/空清单静默收口。 */
    private void wireViolationClick() {
        javax.swing.JTable inner = findInnerTable(table);
        if (inner == null) return;   // 防御：内层表未就绪不接线（自检定位口可另行验证）
        inner.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = ((javax.swing.JTable) e.getComponent()).rowAtPoint(e.getPoint());
                if (row < 0 || row >= violationPoints.size()) return;   // 空清单/表头外不动作
                notifyViolationClicked(row, violationPoints.get(row).intValue());
            }
        });
    }

    /** 违规点点击回调通知（W17-T6）：负载装箱快照；回调异常 System.err 留痕不外抛。 */
    private void notifyViolationClicked(int row, int idx) {
        java.util.function.BiConsumer<Integer, Integer> cb = onViolationClicked;
        if (cb == null) return;
        try {
            cb.accept(Integer.valueOf(row), Integer.valueOf(idx));
        } catch (RuntimeException e) {
            System.err.println("AstSpcAnalysisPage: violation click callback failed; keeping list flow");
            e.printStackTrace(System.err);
        }
    }

    // ==================== 模式切换（分段 → 底层安全落地） ====================

    /**
     * 分段选中变化：构造同步/程序 setter 同步期直接忽略；用户切换经
     * {@link #applyMode} 先解除互斥轴再落地（无 IAE），X̄-R 样本不足时回弹原选中。
     */
    private void onSegmentSelected(int idx) {
        if (syncing) return;
        int prev = currentModeIndex();
        if (applyMode(idx)) {
            refreshPanels();
            notifyModeChanged();   // W17-T6：分段路模式变化通知（回弹路径模式未落地不通知）
        } else {
            // 样本不足以满组：回弹原模式（分段无逐段禁用 API，回弹 = 禁用冲突项等效呈现）
            syncing = true;
            try {
                segmented.setSelectedIndex(prev);
            } finally {
                syncing = false;
            }
        }
    }

    /**
     * 落地目标模式（仅分段路径调用；程序 setter 直接透传底层）：
     * I-MR：子组 &gt;0 时先 setSubgroupSize(0) 再 setShowMr(true)；
     * X̄-R：showMr 时先 setShowMr(false) 再 setSubgroupSize(lastSubgroupSize)——
     * 样本不足满组（底层必抛 IAE）则前置拒绝返回 false；
     * I：setShowMr(false) + setSubgroupSize(0)。
     *
     * @return true = 已落地；false = X̄-R 样本不足被拒（现场未动）
     */
    private boolean applyMode(int idx) {
        if (idx == MODE_IMR) {
            if (chart.getSubgroupSize() != 0) chart.setSubgroupSize(0);
            chart.setShowMr(true);
            return true;
        }
        if (idx == MODE_XBAR) {
            if (samples != null && samples.length < lastSubgroupSize) return false;
            if (chart.isShowMr()) chart.setShowMr(false);
            chart.setSubgroupSize(lastSubgroupSize);
            return true;
        }
        // MODE_I（及其余越界兜底：回单值 I 模式）
        chart.setShowMr(false);
        if (chart.getSubgroupSize() != 0) chart.setSubgroupSize(0);
        return true;
    }

    /** 程序 setter 成功后同步分段选中（防回环：syncing 期监听忽略）。 */
    private void syncSegmented() {
        int idx = currentModeIndex();
        if (segmented.getSelectedIndex() != idx) {
            syncing = true;
            try {
                segmented.setSelectedIndex(idx);
            } finally {
                syncing = false;
            }
        }
    }

    /** 由底层状态推导当前分段下标（I-MR / X̄-R / I）。 */
    private int currentModeIndex() {
        if (chart.getSubgroupSize() >= 2) return MODE_XBAR;
        return chart.isShowMr() ? MODE_IMR : MODE_I;
    }

    /**
     * 设模式切换公开回调（W17-T6，构造期分段私有接线 {@code onSegmentSelected} 转公开
     * ——照 W17-T1/T4 既有监听暴露先例）：负载为<b>新模式分段下标</b>（0=I-MR、1=X̄-R、
     * 2=I，与 {@link AstSegmented} 选中下标同语义）。触发通道统一覆盖：用户分段切换
     * （applyMode 落地后）、程序 {@link #setSubgroupSize}/{@link #setShowMr} 落地后——
     * 仅<b>实际模式变化</b>触发（水位去重）；X̄-R 样本不足回弹不触发（模式未落地）；
     * 构造初选为基线不触发（装配非切换，SectionCard tab 先例）；回调清除期间发生的
     * 切换基线仍无条件追踪（重挂后首次切换收正确负载）。回调异常经 System.err 留痕
     * 不外抛（模式落地与联动不受扰）。传 {@code null} 清除回调。
     *
     * @param cb 模式切换回调（null = 清除）
     */
    public void setOnModeChanged(java.util.function.IntConsumer cb) {
        this.onModeChanged = cb;
    }

    /** 模式回调通知（W17-T6）：水位去重（下标等值不重发）；清挂期基线照常追踪；
     *  回调异常 System.err 留痕不外抛。 */
    private void notifyModeChanged() {
        int cur = currentModeIndex();
        if (cur == lastNotifiedMode) return;
        lastNotifiedMode = cur;
        java.util.function.IntConsumer cb = onModeChanged;
        if (cb == null) return;
        try {
            cb.accept(cur);
        } catch (RuntimeException e) {
            System.err.println("AstSpcAnalysisPage: mode changed callback failed; keeping mode flow");
            e.printStackTrace(System.err);
        }
    }

    // ==================== 底部双面板重算（单一收口） ====================

    /**
     * 判异序列与统计上下文（重算期单次构造，清单/能力两面板共用）：
     * 序列源随模式切换（I/I-MR = 单值样本；X̄-R = 子组均值序列）；cl/σ 取底层同一
     * 公开口径（imrLimits/xbarChart）；σ̂ 两口径（Nelson 用 σ/σ_x̄，能力指数用个体
     * 口径 σInd = MR̄/D2 或 R̄/d2(n)——与底层 getCapabilitySummary 同式）。
     */
    private static final class Stats {
        /** 判异序列源（I = 样本本体；X̄-R = 子组均值；无数据 null）。 */
        final double[] seq;
        /** 中心线（Nelson 口径；无数据 NaN）。 */
        final double cl;
        /** Nelson σ 口径（I = σ̂=MR̄/D2；X̄-R = σ_x̄=A2·R̄/3；无数据/守卫 NaN）。 */
        final double sigma;
        /** 移动极差序列（仅 I-MR 模式非 null）。 */
        final double[] mr;
        /** MR 上限 D4·MR̄（仅 I-MR 模式有效）。 */
        final double mrUcl;
        /** X̄-R 统计（仅子组模式非 null）。 */
        final SpcStatistics.XbarRStats xr;
        /** 个体口径 σ̂（能力指数用；无数据 NaN、零变异 0）。 */
        final double sigmaInd;
        /** 均值（X̄-R = X̄̄〔末组丢弃口径〕；I = 样本均值；无数据 NaN）。 */
        final double mu;
        /** 样本数（原始输入 n；无数据 0）。 */
        final int n;

        Stats(double[] seq, double cl, double sigma, double[] mr, double mrUcl,
                SpcStatistics.XbarRStats xr, double sigmaInd, double mu, int n) {
            this.seq = seq; this.cl = cl; this.sigma = sigma;
            this.mr = mr; this.mrUcl = mrUcl; this.xr = xr;
            this.sigmaInd = sigmaInd; this.mu = mu; this.n = n;
        }
    }

    /** 按当前底层模式构造统计上下文（全经 SpcStatistics 公开口径，单源）。 */
    private Stats computeStats() {
        if (samples == null || samples.length == 0) {
            return new Stats(null, Double.NaN, Double.NaN, null, Double.NaN, null,
                    Double.NaN, Double.NaN, samples == null ? 0 : samples.length);
        }
        int n = samples.length;
        int sub = chart.getSubgroupSize();
        if (sub >= 2 && n >= sub) {
            SpcStatistics.XbarRStats xr = SpcStatistics.xbarChart(samples, sub);
            return new Stats(xr.means, xr.xbarCL, xr.sigmaMeans, null, Double.NaN,
                    xr, xr.sigma, xr.xbarCL, n);
        }
        if (n >= 2) {
            double[] lim = SpcStatistics.imrLimits(samples);
            double s = SpcStatistics.sigmaFromMR(samples);
            boolean mrOn = chart.isShowMr();
            return new Stats(samples, lim[0], s,
                    mrOn ? SpcStatistics.movingRanges(samples) : null,
                    mrOn ? SpcStatistics.mrLimits(samples)[1] : Double.NaN,
                    null, s, SpcStatistics.mean(samples), n);
        }
        return new Stats(samples, Double.NaN, Double.NaN, null, Double.NaN, null,
                Double.NaN, Double.NaN, n);
    }

    /**
     * 底部双面板重算（联动单一收口）：判异清单 = 底层 getViolations() 逐点归因三列；
     * 能力面板 = Cp/Cpk（规格限已设且有定义时）/σ̂/均值/违规点占比五项。
     */
    private void refreshPanels() {
        Stats st = computeStats();
        // ---- 判异清单（行数 ≡ 底层 getViolations） ----
        List<Integer> violations = chart.getViolations();
        violationPoints.clear();          // W17-T6：违规点下标快照（与清单行一一同源登记）
        violationPoints.addAll(violations);
        List<Object[]> rows = new ArrayList<Object[]>(violations.size());
        for (int idx : violations) {
            rows.add(new Object[]{ sampleLabelOf(st, idx), ruleLabelOf(st, idx), descLabelOf(st, idx) });
        }
        table.setRows(rows);
        // ---- 能力面板（五项，顺序：Cp/Cpk/σ̂/均值/违规点占比） ----
        boolean hasSpec = specLimits != null;
        String cpV = NA, cpkV = NA;
        if (!hasSpec) {
            cpV = cpkV = AstMessages.get("spcpage.spec-unset");
        } else if (st.n >= 2 && st.sigmaInd > 0) {
            double usl = specLimits[0], lsl = specLimits[1];
            double cp, cpk;
            if (st.xr != null) { // X̄-R：σ̂=R̄/d2(n) 个体口径（底层 getCapabilitySummary 同式内联）
                cp = (usl - lsl) / (6 * st.xr.sigma);
                cpk = Math.min(usl - st.mu, st.mu - lsl) / (3 * st.xr.sigma);
            } else {             // I：SpcStatistics 公开直调
                cp = SpcStatistics.cp(samples, usl, lsl);
                cpk = SpcStatistics.cpk(samples, usl, lsl);
            }
            cpV = fmt(cp, 2);
            cpkV = fmt(cpk, 2);
        } // hasSpec 且无定义（n<2 或零变异 σ̂=0）→ NA
        String sigmaV = st.n >= 2 ? fmt(st.sigmaInd, 4) : NA;
        String meanV = st.n >= 2 ? fmt(st.mu, 4) : NA;
        int seqLen = st.seq == null ? 0 : st.seq.length;
        String ratioV = seqLen > 0
                ? String.format(Locale.CHINA, "%.1f%%", 100d * violations.size() / seqLen)
                : NA;
        capability.clearItems();
        capability.addItem(AstMessages.get("spcpage.cap.cp"), cpV);
        capability.addItem(AstMessages.get("spcpage.cap.cpk"), cpkV);
        capability.addItem(AstMessages.get("spcpage.cap.sigma"), sigmaV);
        capability.addItem(AstMessages.get("spcpage.cap.mean"), meanV);
        capability.addItem(AstMessages.get("spcpage.cap.violation-ratio"), ratioV);
        // 值快照（AstDescriptions 无单项读取 API；addItem 序登记供自检对位读取）
        capWindow.clear();
        capWindow.add(cpV);
        capWindow.add(cpkV);
        capWindow.add(sigmaV);
        capWindow.add(meanV);
        capWindow.add(ratioV);
        revalidate();
        repaint();
    }

    /** 样本号列：业务标签优先（序列源下标），未设/越界回退数字号 1..n。
     *  批 C 修复：X̄-R 模式（st.xr != null）下 violations 的 idx 是<b>子组</b>下标
     *  （底层 getViolations 索引 = 子组号），须乘子组大小映射回<b>样本</b>下标再取标签；
     *  I / I-MR 模式 idx 即样本下标，原样使用。 */
    private String sampleLabelOf(Stats st, int idx) {
        if (sampleLabels != null && idx >= 0) {
            int sampleIdx = st.xr != null ? idx * chart.getSubgroupSize() : idx;
            if (sampleIdx < sampleLabels.size()) {
                return sampleLabels.get(sampleIdx);
            }
        }
        return String.valueOf(idx + 1);
    }

    /**
     * 规则列：底层 hover 归因同式——"Nelson R1[+R2…]"（violatedRulesAt 单源）+
     * "+MR-UCL"（I-MR 超限，movingRanges/mrLimits 公开限值比对）+
     * "+R-UCL"/"+R-LCL"（X̄-R 超限，xbarChart 公开统计比对）。零变异守卫：σ̂≤0 时
     * 判异恒空，本方法不被调用（防御性仍先卫兵）。
     */
    private String ruleLabelOf(Stats st, int idx) {
        StringBuilder sb = new StringBuilder();
        if (st.sigma > 0 && st.seq != null && idx >= 0 && idx < st.seq.length) {
            List<SpcRule> hits = SpcStatistics.violatedRulesAt(
                    st.seq, idx, st.cl, st.sigma, chart.getViolationRules());
            if (!hits.isEmpty()) {
                sb.append("Nelson");
                for (int i = 0; i < hits.size(); i++) sb.append(i == 0 ? " " : "+").append(hits.get(i).name());
            }
        }
        if (st.mr != null && idx >= 1 && idx - 1 < st.mr.length && st.mr[idx - 1] > st.mrUcl) {
            sb.append(sb.length() == 0 ? "" : "+").append("MR-UCL");
        }
        if (st.xr != null && idx >= 0 && idx < st.xr.ranges.length) {
            if (st.xr.ranges[idx] > st.xr.rUCL) {
                sb.append(sb.length() == 0 ? "" : "+").append("R-UCL");
            } else if (st.xr.rLCL > 0 && st.xr.ranges[idx] < st.xr.rLCL) {
                sb.append(sb.length() == 0 ? "" : "+").append("R-LCL");
            }
        }
        return sb.toString();
    }

    /** 说明列：命中规则的 i18n 说明逐段拼接（顺序与规则列一致）。 */
    private String descLabelOf(Stats st, int idx) {
        StringBuilder sb = new StringBuilder();
        if (st.sigma > 0 && st.seq != null && idx >= 0 && idx < st.seq.length) {
            for (SpcRule r : SpcStatistics.violatedRulesAt(
                    st.seq, idx, st.cl, st.sigma, chart.getViolationRules())) {
                appendDesc(sb, ruleDescKey(r.name()));
            }
        }
        if (st.mr != null && idx >= 1 && idx - 1 < st.mr.length && st.mr[idx - 1] > st.mrUcl) {
            appendDesc(sb, "spcpage.rule.mr-ucl");
        }
        if (st.xr != null && idx >= 0 && idx < st.xr.ranges.length) {
            if (st.xr.ranges[idx] > st.xr.rUCL) {
                appendDesc(sb, "spcpage.rule.r-ucl");
            } else if (st.xr.rLCL > 0 && st.xr.ranges[idx] < st.xr.rLCL) {
                appendDesc(sb, "spcpage.rule.r-lcl");
            }
        }
        return sb.toString();
    }

    /** 说明拼接辅助（首段直入，后续以连接符续接）。 */
    private static void appendDesc(StringBuilder sb, String key) {
        if (sb.length() > 0) sb.append(DESC_SEP);
        sb.append(AstMessages.get(key));
    }

    /** Nelson 规则名 → 说明文案键（R1..R4）。 */
    private static String ruleDescKey(String name) {
        return "spcpage.rule." + Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    /** 数值格式（与底层能力角标同式：BigDecimal HALF_UP 定位小数，无千分位）。 */
    private static String fmt(double x, int scale) {
        return new java.math.BigDecimal(x).setScale(scale, java.math.RoundingMode.HALF_UP)
                .toPlainString();
    }

    // ==================== 加载态（W17-T6 统一模式） ====================

    /**
     * 加载态开关（统一模式，RecordList/ToolLife/Traceability 先例形态）：主图区
     * （CENTER 控制图整体）切 LIST 型 {@link AstSkeleton} 骨架卡——顶部分段与底部
     * 双面板不遮（统计/工具条同源可见，ToolLife「遮卡不遮头」同口径）；骨架动画仅
     * 加载期间运行（零空闲时钟）；幂等（同态重复设置不动作）。<b>本件无 loader
     * 通道</b>——加载态为纯手动开关：即设即生效、需显式 {@code setLoading(false)}
     * 退出。加载卡为无文字纯骨架——AA 文字对不适用（块色经 AstSkeleton 自身自检）。
     * 加载态只遮主图视觉，不阻断程序 API（数据/模式/规格限通道照常，退出后按最新
     * 状态呈现）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        ((CardLayout) chartZone.getLayout()).show(chartZone, b ? CARD_LOADING : CARD_CHART);
        revalidate();
        repaint();
    }

    // ==================== 自检 ====================

    /** 自检入口：骨架三区/联动清单/能力一致性/规格限参考线/模式互斥与切换/归因/i18n/渲染烟雾。 */
    public static void main(String[] args) {
        new AstSpcAnalysisPage().selfCheck();
    }

    /**
     * 自检：EDT 上跑 {@code runSelfCheck}（骨架三区/联动清单/能力一致性/规格限参考线/
     * 模式互斥与切换/归因/i18n/渲染烟雾）；W17-T6：clearSpecLimits 留白补齐/
     * appendSamples 增量/违规点点击/模式回调/透出/loading（⑾b），异常聚拢为
     * RuntimeException 抛出。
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
        System.out.println("AstSpcAnalysisPage self-check OK");
    }

    /**
     * 自检主样本 ①（20 点稳态 + 下标 9 尖峰，AstControlChart 同款）：全四判异恰 {9}
     * （R1 单点——「violatedRulesAt 单点样本」归因锚点）。
     */
    private static final double[] SPIKE = {
            100, 100, 101, 100, 101, 100, 101, 100, 101, 110,
            100, 101, 100, 101, 100, 101, 101, 100, 101, 100};
    /** 自检主样本 ②（12 点）：idx0-8 同侧 9 点（R2）+ idx9 尖峰（R1）；X̄-R n=3 时子组 4 仅 R-UCL（A2(3)=1.023 阈内）。 */
    private static final double[] MIXED = {1, 1, 1, 1, 1, 1, 1, 1, 1, 8, 1, 1};
    /** 自检主样本 ③（12 点，X̄-R 双归因用例）：n=3 时第 4 组均值 5 超 X̄ UCL（Nelson R1）且极差 9 超 R UCL → "Nelson R1+R-UCL"。 */
    private static final double[] XRMIX = {0, 0, 0, 0, 0, 0, 0, 0, 0, 9, 0, 6};

    private void runSelfCheck() {
        // 离屏渲染确定性：禁动画（AstControlChart selfCheck 同款教训）
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            runSelfCheckBody();
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }
    }

    private void runSelfCheckBody() {
        // ---- ⑴ 构造骨架：三区非空（顶分段/主图/底双面板），初态 I 模式空数据 ----
        final AstSpcAnalysisPage page = this;
        assert countInstances(page, AstSegmented.class) == 1 : "顶部应恰 1 个模式分段";
        assert countInstances(page, AstControlChart.class) == 1 : "主区应恰 1 张控制图";
        assert countInstances(page, AstSplit.class) == 1 : "底部应恰 1 组左右分栏";
        assert countInstances(page, AstTable.class) == 1 : "底部应恰 1 张判异清单表";
        assert countInstances(page, AstDescriptions.class) == 1 : "底部应恰 1 个能力面板";
        assert countInstances(page, AstSection.class) == 2 : "底部两面板各带 1 个节标题";
        assert segmented.getItemCount() == 3 : "分段应 3 项（I-MR/X̄-R/I）";
        assert segmented.getSelectedIndex() == MODE_I : "初态应选中 I 模式";
        assert chart.getSubgroupSize() == 0 && !chart.isShowMr() : "底层初态 = 单值 I 模式";
        assert table.getColumnCount() == 3 : "清单应 3 列";
        assert table.getRowCount() == 0 : "空数据清单应 0 行";
        // 空数据能力面板：五项占位（Cp/Cpk 未设置规格限；σ̂/均值/占比 NA）
        assert capability.getItemCount() == 5 : "能力面板应恒 5 项";
        assert capValue(0).equals(AstMessages.get("spcpage.spec-unset")) : "空数据 Cp 应为未设置占位";
        assert capValue(1).equals(AstMessages.get("spcpage.spec-unset")) : "空数据 Cpk 应为未设置占位";
        assert capValue(2).equals(NA) && capValue(3).equals(NA) && capValue(4).equals(NA)
                : "空数据 σ̂/均值/占比应为 NA";

        // ---- ⑵ IAE 守卫（页面自有 + 透传底层） ----
        boolean threw = false;
        try { page.setSamples(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSamples(null) 应 IAE（底层透传）"; threw = false;
        try { page.setSamples(new double[]{1, Double.NaN, 3}); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSamples 含 NaN 应 IAE"; threw = false;
        try { page.setSampleLabels(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSampleLabels(null) 应 IAE"; threw = false;
        try { page.setSampleLabels(Arrays.asList("a", null)); }
        catch (IllegalArgumentException e) { threw = e.getMessage() != null && e.getMessage().contains("1"); }
        assert threw : "setSampleLabels 含 null 元素应 IAE 附下标"; threw = false;
        try { page.setViolationRules((SpcRule[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setViolationRules(null 数组) 应 IAE"; threw = false;
        try { page.setViolationRules(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setViolationRules(空) 应 IAE（底层透传）"; threw = false;
        try { page.setViolationRules(SpcRule.R1, null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setViolationRules 含 null 元素应 IAE"; threw = false;
        try { page.setLslUsl(10, 8); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "usl<=lsl 应 IAE（底层透传）"; threw = false;
        try { page.setLslUsl(Double.NaN, 8); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非有限规格限应 IAE"; threw = false;

        // ---- ⑶ setSamples 联动：清单行数 ≡ getViolations（含 Nelson 违规样本）+ 单点归因 ----
        page.setSamples(SPIKE);
        List<Integer> vio = chart.getViolations();
        assert vio.equals(Arrays.asList(9)) : "SPIKE 判异应恰 {9}, got " + vio;
        assert table.getRowCount() == vio.size()
                : "清单行数应 == getViolations 数 (" + vio.size() + "), got " + table.getRowCount();
        assert table.getValueAt(0, 0).equals("10") : "样本号列缺省应为数字号 1..n";
        assert table.getValueAt(0, 1).equals("Nelson R1")
                : "尖峰归因应恰 Nelson R1, got " + table.getValueAt(0, 1);
        assert table.getValueAt(0, 2).equals(AstMessages.get("spcpage.rule.r1"))
                : "说明列应 = R1 说明文案, got " + table.getValueAt(0, 2);
        // 与 SpcStatistics 单源直算互证（20 点全四 = 底层并集口径）
        double cl = SpcStatistics.mean(SPIKE);
        double sd = SpcStatistics.sigmaFromMR(SPIKE);
        assert SpcStatistics.nelsonViolations(SPIKE, cl, sd).equals(vio)
                : "底层判异应与 SpcStatistics 公开口径一致";

        // ---- ⑷ 能力面板与 SpcStatistics 直算一致 + 未设规格限占位（前置已验）+ 参考线透传 ----
        page.setLslUsl(96, 106);
        double usl = 106, lsl = 96;
        assert capValue(0).equals(fmt(SpcStatistics.cp(SPIKE, usl, lsl), 2))
                : "Cp 应与 SpcStatistics.cp 直算一致, got " + capValue(0);
        assert capValue(1).equals(fmt(SpcStatistics.cpk(SPIKE, usl, lsl), 2))
                : "Cpk 应与 SpcStatistics.cpk 直算一致, got " + capValue(1);
        assert capValue(2).equals(fmt(sd, 4)) : "σ̂ 应与 sigmaFromMR 一致, got " + capValue(2);
        assert capValue(3).equals(fmt(cl, 4)) : "均值应与 mean 一致, got " + capValue(3);
        assert capValue(4).equals(String.format(Locale.CHINA, "%.1f%%", 100d * 1 / 20))
                : "违规占比应 1/20, got " + capValue(4);
        assert chart.getCapabilitySummary().contains("Cp=" + fmt(SpcStatistics.cp(SPIKE, usl, lsl), 2))
                : "底层角标 Cp 应与面板同源, got " + chart.getCapabilitySummary();
        // 规格限参考线透传（基类 addReferenceLine 公开 API——裁定兑现）：两条默认虚线
        assert chart.getReferenceLineCount() == 2 : "setLslUsl 后应恰 2 条参考线";
        assert chart.getReferenceLines().get(0).value == usl
                && "USL".equals(chart.getReferenceLines().get(0).label) : "首条应为 USL";
        assert chart.getReferenceLines().get(1).value == lsl
                && "LSL".equals(chart.getReferenceLines().get(1).label) : "次条应为 LSL";
        assert chart.getReferenceLines().get(0).dashed : "参考线应为虚线（基类默认）";
        page.setLslUsl(94, 104); // 重复设置 = 清旧加新
        assert chart.getReferenceLineCount() == 2 : "重复 setLslUsl 应清旧加新仍 2 条";
        assert chart.getReferenceLines().get(1).value == 94 : "新 LSL 应生效";
        assert capValue(0).equals(fmt(SpcStatistics.cp(SPIKE, 104, 94), 2)) : "Cp 应随新规格限重算";
        usl = 104; lsl = 94;

        // ---- ⑸ setSampleLabels：样本号列显示业务标签，越界回退数字号 ----
        List<String> labels = new ArrayList<String>();
        for (int i = 0; i < SPIKE.length; i++) labels.add(String.format("T%02d", i + 1));
        page.setSampleLabels(labels);
        assert table.getValueAt(0, 0).equals("T10") : "样本号列应显示标签 T10, got " + table.getValueAt(0, 0);
        page.setSampleLabels(new ArrayList<String>()); // 清除回数字号
        assert table.getValueAt(0, 0).equals("10") : "清除标签后应回退数字号";

        // ---- ⑹ 规则集变化联动：R2-only 时交替序列无违规 → 清单空 ----
        page.setViolationRules(SpcRule.R2);
        assert chart.getViolations().isEmpty() : "SPIKE 仅 R2 应无违规（同侧 run 短）";
        assert table.getRowCount() == 0 : "规则变化后清单应同步清空";
        page.setViolationRules(SpcRule.R1, SpcRule.R2, SpcRule.R3, SpcRule.R4); // 回全四
        assert table.getRowCount() == 1 : "回全四后清单应恢复 1 行";

        // ---- ⑺ X̄-R：程序透传 + 分段同步 + 清单/能力随底层刷新 + 双归因（R1+R-UCL） ----
        page.setSamples(MIXED);
        vio = chart.getViolations();
        assert vio.size() == 10 && vio.get(0) == 0 && vio.get(9) == 9
                : "MIXED 全四判异应 {0..9}, got " + vio;
        assert table.getRowCount() == 10 : "MIXED 清单应 10 行";
        assert table.getValueAt(0, 1).equals("Nelson R2")
                : "idx0 归因应 Nelson R2（同侧 9 点 run）, got " + table.getValueAt(0, 1);
        assert table.getValueAt(9, 1).equals("Nelson R1")
                : "idx9 归因应恰 Nelson R1, got " + table.getValueAt(9, 1);
        page.setSubgroupSize(3); // I 模式（showMr=false）下透传合法 → X̄-R + 分段同步
        assert chart.getSubgroupSize() == 3 : "子组大小应透传生效";
        assert segmented.getSelectedIndex() == MODE_XBAR : "分段应自动同步到 X̄-R";
        SpcStatistics.XbarRStats xr = SpcStatistics.xbarChart(MIXED, 3); // 公开口径单源互证
        assert chart.getViolations().equals(Arrays.asList(3))
                : "X̄-R n=3 判异应恰子组 {3}（尖峰 s9 落第 4 组）, got " + chart.getViolations();
        assert table.getRowCount() == 1 : "切子组后清单应随底层刷新为 1 行";
        assert table.getValueAt(0, 0).equals("4") : "X̄-R 样本号 = 子组号 4";
        // A2(3)=1.023（标准系数表）：σ_x̄=0.5968、3σ_x̄=1.7903 > |X̄₃−X̄̄|=1.75——X̄ 的
        // R1 恰不触发，本例归因仅 R-UCL（极差 7 > 4.5045）；双归因用例见 XRMIX ⑺b
        assert table.getValueAt(0, 1).equals("R-UCL")
                : "MIXED n=3 子组 4 应仅 R-UCL 归因（X̄ R1 阈内）, got " + table.getValueAt(0, 1);
        assert table.getValueAt(0, 2).equals(AstMessages.get("spcpage.rule.r-ucl"))
                : "R-UCL 说明文案应正确, got " + table.getValueAt(0, 2);
        // 能力随子组口径刷新（σ̂=R̄/d2(3) 个体口径，与底层角标同式）
        assert capValue(2).equals(fmt(xr.sigma, 4)) : "X̄-R σ̂ 应 = R̄/d2(n), got " + capValue(2);
        assert capValue(3).equals(fmt(xr.xbarCL, 4)) : "X̄-R 均值应 = X̄̄, got " + capValue(3);
        assert capValue(0).equals(fmt((usl - lsl) / (6 * xr.sigma), 2))
                : "X̄-R Cp 应 = (USL-LSL)/(6σ̂), got " + capValue(0);
        assert capValue(1).equals(fmt(Math.min(usl - xr.xbarCL, xr.xbarCL - lsl) / (3 * xr.sigma), 2))
                : "X̄-R Cpk 应与底层角标同式, got " + capValue(1);
        assert chart.getCapabilitySummary().contains("Cp=" + capValue(0))
                : "底层角标 Cp 应与面板同源（X̄-R）";
        assert capValue(4).equals(String.format(Locale.CHINA, "%.1f%%", 100d * 1 / xr.means.length))
                : "占比分母应为子组数 k";

        // ---- ⑺b X̄-R 双归因（Nelson R1+R-UCL 同点）+ 说明两段拼接 ----
        page.setSamples(XRMIX); // 仍在 X̄-R n=3 模式
        assert chart.getViolations().equals(Arrays.asList(3))
                : "XRMIX n=3 判异应恰子组 {3}, got " + chart.getViolations();
        assert table.getValueAt(0, 1).equals("Nelson R1+R-UCL")
                : "XRMIX 子组 4 应双归因 Nelson R1+R-UCL, got " + table.getValueAt(0, 1);
        String wantDesc = AstMessages.get("spcpage.rule.r1") + DESC_SEP + AstMessages.get("spcpage.rule.r-ucl");
        assert table.getValueAt(0, 2).equals(wantDesc)
                : "双归因说明应为两段拼接, got " + table.getValueAt(0, 2);
        page.setSamples(MIXED); // 回主样本 ② 继续（模式不变）

        // ---- ⑻ 互斥：底层 IAE 兜底（程序路）+ 分段安全切换（自身先解除冲突项） ----
        threw = false;
        try { page.setShowMr(true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "X̄-R 模式下 setShowMr(true) 应 IAE（底层互斥兜底）";
        assert segmented.getSelectedIndex() == MODE_XBAR : "IAE 后模式应保持 X̄-R";
        threw = false;
        try { page.setSubgroupSize(3); } catch (IllegalArgumentException e) { threw = true; }
        assert !threw : "同值 setSubgroupSize(3) 在 X̄-R 模式下应合法（幂等重设）";
        segmented.setSelectedIndex(MODE_IMR); // 分段路径：先回 I 再开 MR——无 IAE
        assert chart.isShowMr() && chart.getSubgroupSize() == 0 : "分段切 I-MR 应安全落地";
        assert segmented.getSelectedIndex() == MODE_IMR : "分段应保持 I-MR 选中";
        // I-MR 清单：MIXED = Nelson {0..9} ∪ MR-UCL {9,10} → {0..10}；idx10 仅 MR-UCL
        vio = chart.getViolations();
        assert vio.size() == 11 : "I-MR 联合判异应 11 点, got " + vio;
        assert table.getRowCount() == 11 : "I-MR 清单应 11 行";
        assert table.getValueAt(10, 1).equals("MR-UCL")
                : "idx10 应仅 MR-UCL 归因, got " + table.getValueAt(10, 1);
        assert table.getValueAt(9, 1).equals("Nelson R1+MR-UCL")
                : "idx9 应 Nelson R1+MR-UCL 双归因, got " + table.getValueAt(9, 1);
        assert table.getValueAt(10, 2).equals(AstMessages.get("spcpage.rule.mr-ucl"))
                : "MR-UCL 说明文案应正确";
        assert capValue(2).equals(fmt(SpcStatistics.sigmaFromMR(MIXED), 4))
                : "I-MR σ̂ 应回 MR̄/D2 口径";
        segmented.setSelectedIndex(MODE_XBAR); // 再切回 X̄-R（lastSubgroupSize=3 已记忆）
        assert !chart.isShowMr() && chart.getSubgroupSize() == 3 : "分段切回 X̄-R 应安全落地";
        assert table.getRowCount() == 1 : "切回后清单应回到子组口径 1 行";
        segmented.setSelectedIndex(MODE_I);
        assert !chart.isShowMr() && chart.getSubgroupSize() == 0 : "分段切 I 应安全落地";
        assert segmented.getSelectedIndex() == MODE_I : "分段应保持 I 选中";
        // 程序 setter 后分段同步（I 模式开 MR）
        page.setShowMr(true);
        assert segmented.getSelectedIndex() == MODE_IMR : "setShowMr(true) 后分段应同步 I-MR";
        page.setSubgroupSize(0); // 清子组轴（透传语义：MR 开关不动）→ 仍 I-MR
        assert segmented.getSelectedIndex() == MODE_IMR : "setSubgroupSize(0) 且 MR 开应保持 I-MR 同步";
        page.setShowMr(false); // 关 MR → 回单值 I
        assert segmented.getSelectedIndex() == MODE_I : "setShowMr(false) 后分段应同步 I";

        // ---- ⑼ 样本不足满组：分段切 X̄-R 被拒回弹（禁用冲突项等效呈现，无 IAE） ----
        final AstSpcAnalysisPage small = new AstSpcAnalysisPage();
        small.setSamples(new double[]{1, 2, 3}); // n=3 < 默认子组 5
        assert small.segmented.getSelectedIndex() == MODE_I;
        small.segmented.setSelectedIndex(MODE_XBAR);
        assert small.segmented.getSelectedIndex() == MODE_I
                : "样本不足时切 X̄-R 应回弹 I（拒绝切入）";
        assert small.chart.getSubgroupSize() == 0 : "底层模式不应被破坏";
        assert small.table.getRowCount() == small.chart.getViolations().size()
                : "任何样本下清单行数应 ≡ getViolations";
        small.setSubgroupSize(2); // 程序路显式声明：合法（3 ≥ 2）→ 切入 X̄-R
        assert small.chart.getSubgroupSize() == 2 && small.segmented.getSelectedIndex() == MODE_XBAR;

        // ---- ⑽ 零变异平线：合法输入不炸，判异空、能力指数无定义占位 ----
        page.setSamples(new double[]{5, 5, 5, 5, 5});
        assert chart.getViolations().isEmpty() && table.getRowCount() == 0 : "零变异清单应空";
        assert capValue(2).equals("0.0000") : "零变异 σ̂ 应为 0.0000, got " + capValue(2);
        assert capValue(0).equals(NA) && capValue(1).equals(NA)
                : "零变异 Cp/Cpk 应无定义占位（规格限已设）";
        render(page); // 渲染不抛

        // ---- ⑾ 对比度（本件无自绘文字，面板文本 token AA 双主题）+ 整页渲染烟雾 ----
        String saved = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                Theme t = ThemeManager.getCurrent();
                assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " spcpage 面板主文本", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(), tn + " spcpage 面板正文", 4.5f);
            }
        } finally {
            ThemeManager.setCurrent(saved);
        }
        assert ThemeManager.getCurrent().getName().equals(saved) : "dark 分支后主题现场应恢复";
        // 整页烟雾：恢复主样本全要素（I-MR + 规格限 + 标签）离屏渲染不抛且有文本墨迹
        page.setSamples(SPIKE);
        page.setShowMr(true);
        page.setSampleLabels(labels);
        page.setSize(960, 640);
        page.doLayout();
        page.chartZone.doLayout();   // W17-T6 机械适配：主图区改二态卡（CardLayout 区子界由自身 doLayout 下发——离屏无 peer 时 validate 不下钻）
        BufferedImage img = render(page);
        assert countNear(img, ThemeManager.getCurrent().getTextPrimary()) > 0
                : "整页渲染应有主文本色墨迹（清单/能力面板文本在位）";

        // ---- ⑾b W17-T6：clearSpecLimits（:79 留白立项即补）/appendSamples/违规点击/mode 回调/透出/loading ----
        final AstSpcAnalysisPage t6 = new AstSpcAnalysisPage();
        // ⑾b-1 clearSpecLimits：规格限清空 + chart 同步（参考线撤/角标隐）+ Cp/Cpk 回未设置占位
        t6.setSamples(SPIKE);
        t6.setLslUsl(96, 106);
        assert t6.chart.getReferenceLineCount() == 2
                && !t6.capValue(0).equals(AstMessages.get("spcpage.spec-unset"))
                : "前置：规格限已设（参考线 2 条/Cp 已算）";
        t6.clearSpecLimits();
        assert t6.capValue(0).equals(AstMessages.get("spcpage.spec-unset"))
                && t6.capValue(1).equals(AstMessages.get("spcpage.spec-unset"))
                : "clear 后 Cp/Cpk 应回未设置占位, got " + t6.capValue(0);
        assert t6.chart.getReferenceLineCount() == 0 : "clear 后 USL/LSL 参考线应一并撤（chart 同步）";
        assert t6.chart.getCapabilitySummary().isEmpty() : "clear 后底层能力角标应隐藏";
        t6.clearSpecLimits();   // 幂等
        assert t6.capValue(0).equals(AstMessages.get("spcpage.spec-unset")) : "重复 clear 应幂等";
        t6.setLslUsl(96, 106);
        assert t6.chart.getReferenceLineCount() == 2 : "clear 后重设应恢复参考线";

        // ⑾b-2 appendSamples：底层 appendSample 同源批量增量 + all-or-nothing 守卫
        t6.setSamples(new double[]{100, 100, 100, 100});
        t6.appendSamples(new double[]{100, 104});
        assert t6.chart.getSamples() != null && t6.chart.getSamples().length == 6
                : "append 后底层样本应 6, got "
                  + (t6.chart.getSamples() == null ? -1 : t6.chart.getSamples().length);
        double[] merged = {100, 100, 100, 100, 100, 104};
        assert t6.capValue(3).equals(fmt(SpcStatistics.mean(merged), 4))
                : "append 后均值应按并集重算（快照与底层同源）, got " + t6.capValue(3);
        threw = false;
        try { t6.appendSamples(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "appendSamples(null) 应 IAE";
        threw = false;
        try { t6.appendSamples(new double[]{1, Double.NaN}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "appendSamples 含非有限应 IAE";
        assert t6.chart.getSamples() != null && t6.chart.getSamples().length == 6
                : "IAE 后不得半灌（all-or-nothing）, got "
                  + (t6.chart.getSamples() == null ? -1 : t6.chart.getSamples().length);
        t6.appendSamples(new double[0]);   // 空批 no-op
        assert t6.chart.getSamples().length == 6 : "空批应 no-op";

        // ⑾b-3 setOnViolationClicked：点击判异清单行 → (行号, 违规点下标) 快照负载
        final List<Integer> clickRows = new ArrayList<Integer>();
        final List<Integer> clickIdxs = new ArrayList<Integer>();
        t6.setOnViolationClicked(new java.util.function.BiConsumer<Integer, Integer>() {
            public void accept(Integer row, Integer idx) { clickRows.add(row); clickIdxs.add(idx); }
        });
        javax.swing.JTable t6Inner = findInnerTable(t6.table);
        assert t6Inner != null : "应能定位判异清单内层 JTable";
        assert t6.table.getRowCount() == 1
                : "前置：merged 应有 1 行违规（idx5 R1）, got " + t6.table.getRowCount();
        clickRow(t6Inner, 0);
        assert clickRows.equals(Arrays.asList(0)) && clickIdxs.equals(Arrays.asList(5))
                : "点击违规行应回调 (0,5), got " + clickRows + "/" + clickIdxs;
        t6.setOnViolationClicked(null);
        clickRow(t6Inner, 0);
        assert clickRows.size() == 1 : "null 清除后点击不应通知";
        t6.setOnViolationClicked(new java.util.function.BiConsumer<Integer, Integer>() {
            public void accept(Integer row, Integer idx) {
                throw new RuntimeException("boom（T6 违规点击回调异常留痕钉）");
            }
        });
        clickRow(t6Inner, 0);   // 异常留痕不外抛
        assert t6.table.getRowCount() == 1 : "回调异常不应扰清单";

        // ⑾b-4 isShowMr/getSubgroupSize 透出（页级读数与 chart 一致）
        assert !t6.isShowMr() && t6.getSubgroupSize() == 0 : "初态透出应 I 模式";
        t6.setShowMr(true);
        assert t6.isShowMr() && t6.chart.isShowMr() : "isShowMr 应透出与 chart 一致";
        t6.setShowMr(false);
        t6.setSubgroupSize(2);
        assert t6.getSubgroupSize() == 2 && t6.chart.getSubgroupSize() == 2
                && !t6.isShowMr() : "getSubgroupSize 应透出（X̄-R）";
        t6.setSubgroupSize(0);
        assert t6.getSubgroupSize() == 0 : "回 I 后透出应复位";

        // ⑾b-5 setOnModeChanged：分段用户路+程序 setter 路统一触发（仅实际变化；水位去重）
        final List<Integer> modeEvts = new ArrayList<Integer>();
        t6.setOnModeChanged(new java.util.function.IntConsumer() {
            public void accept(int m) { modeEvts.add(m); }
        });
        t6.segmented.setSelectedIndex(MODE_IMR);
        assert modeEvts.equals(Arrays.asList(MODE_IMR)) : "分段切 I-MR 应回调 0, got " + modeEvts;
        t6.segmented.setSelectedIndex(MODE_IMR);   // 同模式重复选中
        assert modeEvts.size() == 1 : "同模式重复选中不应重发（水位去重）";
        t6.setShowMr(false);   // 程序路 I-MR → I
        assert modeEvts.equals(Arrays.asList(MODE_IMR, MODE_I))
                : "程序 setter 模式变化也应回调, got " + modeEvts;
        t6.setSubgroupSize(2);   // 程序路 I → X̄-R
        assert modeEvts.equals(Arrays.asList(MODE_IMR, MODE_I, MODE_XBAR))
                : "setSubgroupSize 切 X̄-R 应回调, got " + modeEvts;
        t6.setOnModeChanged(null);
        t6.segmented.setSelectedIndex(MODE_I);
        assert modeEvts.size() == 3 : "清除后切换不应通知";
        // 回弹不触发（样本不足满组：fresh page n=3 < 默认子组 5）
        final AstSpcAnalysisPage smallT6 = new AstSpcAnalysisPage();
        smallT6.setSamples(new double[]{1, 2, 3});
        final List<Integer> smallModeEvts = new ArrayList<Integer>();
        smallT6.setOnModeChanged(new java.util.function.IntConsumer() {
            public void accept(int m) { smallModeEvts.add(m); }
        });
        smallT6.segmented.setSelectedIndex(MODE_XBAR);   // 回弹（3 < 5）
        assert smallT6.segmented.getSelectedIndex() == MODE_I && smallModeEvts.isEmpty()
                : "X̄-R 回弹（模式未落地）不应触发模式回调";
        // 异常留痕：回调抛 RuntimeException 不外抛、模式落地不受扰
        t6.setOnModeChanged(new java.util.function.IntConsumer() {
            public void accept(int m) { throw new RuntimeException("boom（T6 模式回调异常留痕钉）"); }
        });
        t6.segmented.setSelectedIndex(MODE_IMR);
        assert t6.isShowMr() && t6.getSubgroupSize() == 0
                && t6.segmented.getSelectedIndex() == MODE_IMR : "回调异常不应扰模式落地";

        // ⑾b-6 setLoading：统一模式（主图区 LIST 骨架卡，顶部分段/底部双面板不遮）
        assert !t6.loadingCard.isVisible() && t6.chart.isVisible() : "初态应非加载态（图卡可见）";
        t6.setLoading(true);
        assert t6.loadingCard.isVisible() && !t6.chart.isVisible() : "setLoading(true) 应切骨架遮罩卡";
        t6.setLoading(true);   // 幂等
        assert t6.loadingCard.isVisible() : "重复 setLoading(true) 应幂等";
        t6.setLoading(false);
        assert !t6.loadingCard.isVisible() && t6.chart.isVisible() : "退出应恢复图卡";

        // ---- ⑿ i18n：zh 锚点 + en 新构造解析（V1 已渲染组件不自动刷新） ----
        assert "未设置".equals(AstMessages.get("spcpage.spec-unset"))
                : "zh spcpage.spec-unset=" + AstMessages.get("spcpage.spec-unset");
        assert "判异清单".equals(AstMessages.get("spcpage.panel.violations"))
                : "zh spcpage.panel.violations=" + AstMessages.get("spcpage.panel.violations");
        assert "单点超出 3σ 控制限".equals(AstMessages.get("spcpage.rule.r1"))
                : "zh spcpage.rule.r1=" + AstMessages.get("spcpage.rule.r1");
        org.swelement.framework.util.AstMessages.setLocale(Locale.ENGLISH);
        try {
            AstSpcAnalysisPage en = new AstSpcAnalysisPage();
            assert "Not set".equals(org.swelement.framework.util.AstMessages.get("spcpage.spec-unset"))
                    : "en spcpage.spec-unset=" + org.swelement.framework.util.AstMessages.get("spcpage.spec-unset");
            assert en.capability.getItemCount() == 5 : "en 构造能力面板应 5 项";
            assert en.capValue(0).equals("Not set") : "en Cp 占位应为 Not set, got " + en.capValue(0);
            assert "Rule violations".equals(org.swelement.framework.util.AstMessages.get("spcpage.panel.violations"))
                    : "en panel title=" + org.swelement.framework.util.AstMessages.get("spcpage.panel.violations");
            assert "I-MR".equals(org.swelement.framework.util.AstMessages.get("spcpage.mode.imr"))
                    && "I".equals(org.swelement.framework.util.AstMessages.get("spcpage.mode.i"))
                    : "en 分段模式文案应非空解析";
        } finally {
            org.swelement.framework.util.AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
        }
        assert Locale.SIMPLIFIED_CHINESE.equals(AstMessages.getLocale()) : "i18n 现场应恢复 zh-CN";
    }

    /** 能力面板第 i 项的值（自检辅助；capWindow 与 addItem 同序登记）。 */
    private String capValue(int i) {
        return capWindow.size() > i ? capWindow.get(i) : null;
    }

    /** 能力面板值快照（refreshPanels 与 addItem 同步登记；自检对位读取）。 */
    private final List<String> capWindow = new ArrayList<String>();

    /** 自检辅助：离屏渲染组件树。 */
    private static BufferedImage render(java.awt.Component c) {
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

    /** 自检辅助：BFS 子树内定位 AstTable 子树内层 JTable（经视口；AstBomExplorerView 同款）。 */
    private static javax.swing.JTable findInnerTable(java.awt.Container root) {
        java.util.ArrayDeque<java.awt.Component> q = new java.util.ArrayDeque<java.awt.Component>();
        q.add(root);
        while (!q.isEmpty()) {
            java.awt.Component c = q.poll();
            if (c instanceof javax.swing.JTable && !(c instanceof javax.swing.table.JTableHeader)) {
                return (javax.swing.JTable) c;
            }
            if (c instanceof java.awt.Container) {
                for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** 自检辅助：在内层表指定行派发真实鼠标按下/释放/点击（BasicTableUI 选择路径；
     *  modifier 须带 BUTTON1 位——AstBomExplorerView clickRow 同款口径）。 */
    private static void clickRow(javax.swing.JTable inner, int row) {
        java.awt.Rectangle r = inner.getCellRect(row, 0, true);
        long t = System.currentTimeMillis();
        int x = r.x + 2, y = r.y + r.height / 2;
        int mods = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
        inner.dispatchEvent(new java.awt.event.MouseEvent(
                inner, java.awt.event.MouseEvent.MOUSE_PRESSED, t, mods, x, y, 1, false));
        inner.dispatchEvent(new java.awt.event.MouseEvent(
                inner, java.awt.event.MouseEvent.MOUSE_RELEASED, t + 8, mods, x, y, 1, false));
        inner.dispatchEvent(new java.awt.event.MouseEvent(
                inner, java.awt.event.MouseEvent.MOUSE_CLICKED, t + 8, mods, x, y, 1, false));
    }

    /** 自检辅助：子树内某类型实例计数（AstKpiBoard 同款）。 */
    private static int countInstances(java.awt.Container root, Class<?> type) {
        int n = 0;
        java.util.ArrayDeque<java.awt.Component> q = new java.util.ArrayDeque<java.awt.Component>();
        q.add(root);
        while (!q.isEmpty()) {
            java.awt.Component c = q.poll();
            if (type.isInstance(c)) n++;
            if (c instanceof java.awt.Container) {
                for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }
}
