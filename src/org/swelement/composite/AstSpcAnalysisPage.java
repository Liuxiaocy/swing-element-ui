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
import org.swelement.ui.AstSplit;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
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
 * <p><b>联动收口</b>：setSamples / setSubgroupSize / setShowMr / setViolationRules /
 * setLslUsl / setSampleLabels / 模式切换全部经私有 {@code refreshPanels()} 单一出口
 * 重算底部双面板（判异清单行数 ≡ 底层 getViolations；能力面板随模式/规格限/规则集重算）。</p>
 *
 * <p><b>i18n</b>：本件自有文案前缀 {@code spcpage.*}（模式/面板标题/列名/未设置规格限/
 * 规则说明，批 12 四份同源）；"USL"/"LSL"/"Nelson R#"/"MR-UCL" 等为 SPC 标准记号不翻译；
 * 数值格式 σ̂/μ 4 位小数、Cp/Cpk 2 位（与底层能力角标同式 BigDecimal HALF_UP）。</p>
 *
 * <p><b>V1 边界（留档）</b>：无 loader/实时通道（setSamples 整批重灌）；不透出底层
 * addCustomRule（自定义规则归因留后续批次）；无 clearSpecLimits 对外 API（重复 setLslUsl
 * 覆盖即可）；底部不汇总多特性/多参数（一页一特性，多页并置）。</p>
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
        add(chart, BorderLayout.CENTER);
        add(bottomHost, BorderLayout.SOUTH);
        // 初态：I 模式选中（同步守卫——构造期不触发 applyMode）
        syncing = true;
        segmented.setSelectedIndex(MODE_I);
        syncing = false;
        refreshPanels();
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
    }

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

    // ==================== 自检 ====================

    /** 自检入口：骨架三区/联动清单/能力一致性/规格限参考线/模式互斥与切换/归因/i18n/渲染烟雾。 */
    public static void main(String[] args) {
        new AstSpcAnalysisPage().selfCheck();
    }

    /**
     * 自检：EDT 上跑 {@code runSelfCheck}（骨架三区/联动清单/能力一致性/规格限参考线/
     * 模式互斥与切换/归因/i18n/渲染烟雾），异常聚拢为 RuntimeException 抛出。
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
        BufferedImage img = render(page);
        assert countNear(img, ThemeManager.getCurrent().getTextPrimary()) > 0
                : "整页渲染应有主文本色墨迹（清单/能力面板文本在位）";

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
