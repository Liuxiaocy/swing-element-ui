package org.swelement.ui;

import org.swelement.chart.CategoryScale;
import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.chart.SpcStatistics;
import org.swelement.chart.SpcStatistics.SpcRule;
import org.swelement.core.AstLog;
import org.swelement.framework.util.AstMessages;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 单值控制图（SPC I 图，设计文档 P1-D②③；X̄-R 子组变体见 {@link #setSubgroupSize}，
 * 类注释末段）：序列折线 + 组件自绘 CL/UCL/LCL 三控制线
 * （CL 实线、UCL/LCL 虚线，1px danger 派生墨——与基类参考线 refLineInk 同式
 * {@code ensureContrast(danger, fillBlank, 3.0)}；基类该方法为 private 且本任务文件范围
 * 不触及 AstChart，故子类同式自派）+ Nelson 1-4 判异点常显 danger 实心圆标红 +
 * Cp/Cpk 能力角标（设规格限时左上角 caption 文本）。控制线值并入值域（UCL 高于数据
 * 极值时图仍能看到线）；用户规格限 USL/LSL 经基类 addReferenceLine 自加（组件页示例）
 * ——组件控制线不占用户参考线 API，两组线互不干扰。
 * <p>hover = 最近样本点 12px 内命中（AstLineChart 口径）：tooltip 值行 + 判异行
 * （"违规：Nelson R2"式规则归因或"正常"）。dataZoom/刷选 V1 不启用
 * （{@code hitTestBrush}/{@code brushPoints} 空实现）。
 * <p>判异规则集可配置（SPC V2，{@link #setViolationRules}）：Nelson 1-4 任选非空子集
 * （默认全四——既有用法零变化）；判异点标红与 hover 归因均只按启用规则进行，
 * 单点归因经 SpcStatistics.violatedRulesAt 单源判定（显示层复刻上收）。
 * <p>自定义判异规则（SPC V2+，{@link #addCustomRule}）：用户注入 {@link CustomRule} 谓词
 * （Westgard 组合、行业专用判据等）与 Nelson 并行判定——违规点 = 启用 Nelson 规则 ∪
 * 全部自定义规则的并集标红；hover 归因 = Nelson 规则号后按登记序拼接自定义 id。
 * 规则 id 登记内唯一（null/空白/重复 → IAE 附值）；getViolations 即并集口径。
 * 零变异平线（σ̂=0）降级守卫覆盖自定义规则：平线时 Nelson 与自定义一并跳过、
 * violations 回调不被调用，hover 判异行报"正常"（既有降级口径延伸）。
 * <p>I-MR 联图（SPC V2，{@link #setShowMr}）：主图下方追加 MR 副图（移动极差柱 +
 * D4 控制上限虚线 + "MR" 标注），共享类目 x 轴；默认关闭——关闭时渲染与单图逐像素
 * 一致。MR 副图判异与 hover 已兑现（V2 备案兑现）：MR_i &gt; UCL（D4·MR̄）即违规——
 * 内建规则 id {@code "MR-UCL"} 随 setShowMr(true) 并入判异并集（{@link #getViolations()}
 * 联合口径：超限柱 danger 红 + 主图违规点标红 + hover 归因；D3=0 下 LCL 无效不判），
 * 副图柱 hover 显示移动极差/MR 上限/判异（文案键 {@code spc.mr.*}，判异行复用
 * controlchart.*）；showMr=false（默认）时 MR 判异退出并集、MR hover 不命中，主图
 * 行为与 V1 逐位一致。σ̂=0 平线：MR 判异一并跳过（既有降级口径延伸）。
 * <p>X̄-R 子组变体（SPC V2+ 清单兑现，{@link #setSubgroupSize}）：子组大小 n∈2..10
 * 时图表切换为 X̄-R 联图——主图 = 子组均值 X̄ 折线（限值 X̄̄±A2·R̄，控制线绘制/
 * {@link #getControlLimits()} 同一来源），副图 = 子组极差 R 柱（UCL=D4·R̄ 虚线；
 * LCL=D3·R̄——n&lt;7 时 D3=0 无下限不画不判），共享子组序号轴（类目标签 = 子组号
 * "1".."k"，沿用既有类目体系；k=⌊N/n⌋ 满组，末组不足 n 丢弃——SPC 惯例）。
 * 判异：X̄ 图沿用既有规则集管线（Nelson/自定义对子组<b>均值序列</b>计算——序列源
 * 随图切换，规则语义不变；R1 的 3σ 阈值取 σ_x̄=A2·R̄/3，与绘制限同口径）；R 图只做
 * 超限判异（&gt;UCL → id {@code "R-UCL"}、&lt;LCL（仅 n≥7）→ id {@code "R-LCL"}——
 * 对齐 MR-UCL 内建规则先例）；{@link #getViolations()} 联合口径（X̄ 违规 ∪ R 违规，
 * 均为子组号）。hover：X̄ 点（均值/X̄ 限值/判异）与 R 柱（极差/R 限值/判异）各自命中
 * （文案键 {@code spc.xbar.*}，R 柱经哨兵 series 复用 MR hover 管线模式）。
 * 与 I-MR 互斥：子组模式下 setShowMr(true) 抛 IAE（I-MR 与 X̄-R 是两种体系）；
 * setSubgroupSize(0)（默认）回单值 I 模式，渲染与既有逐位一致。σ̂=0（R̄=0）平线：
 * 双图限值塌缩、判异跳过（既有降级口径延伸）。
 * <p>固定控制限（W16-T3，{@link #setControlLimitsFixed}）：三参精确值（CL/UCL/LCL
 * 原样生效——非 nice 对齐、非窗口派生）——生效后 I 图控制限不随 appendSample/
 * setSamples 的滚动窗口 rebuild 重算（「限固定、数据滚动」），{@link #getControlLimits()}
 * 回传固定值；Nelson/自定义规则/hover 归因的判异 σ 口径改吃反推值 σ=(UCL−CL)/3
 * （Nelson 依赖 σ̂——fixed 下用反推值保判异管线可用）。仅 I 模式：X̄-R 子组模式调用
 * IAE（X̄̄/D4·R̄ 另算，不支持 fixed）；fixed 在手时切子组亦 IAE（先
 * {@link #clearControlLimitsFixed()} 回派生）。反推 σ 非零除非三参相等——σ̂=0 零变异
 * 降级（判异空）在 fixed 下不适用，三参相等（σ=0）回落既有降级语义；能力摘要 σ̂ 恒
 * 数据派生（MR̄/d2——固定限是判异口径，不改变过程散布估计）。MR 副图散布口径仍按
 * 窗口派生（D4·MR̄）——fixed 只固定 I 图三线。{@link #clearControlLimitsFixed()}
 * 恢复派生通道（rebuild 按窗口重算，零变异降级随之恢复）。
 * <p>违例快照监听（W16-T3，{@link #addViolationListener}）：appendSample/setSamples
 * 判异后派发违例索引快照（防御拷贝，与 {@code getViolations()} 同内容；监听器由组件
 * 强引用持有，匿名 lambda 可以直接传入）。
 * <p>不做（V2+）：Westgard 等其他规则族内建
 * （可经 {@link CustomRule} 自行组合）、每图多规则集、规格线自动绘制。
 */
public class AstControlChart extends AstChart {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstControlChart.class);

    /** 线宽（px）：与 AstLineChart 同款 2px 序列折线。 */
    private static final int LINE_W = 2;
    /** 判异点半径（px）：spec §3 r≈4。 */
    private static final int DOT_R = 4;
    /** 值域两端留白比例：极值 ±8%（AstLineChart 同款，不强制零基线）。 */
    private static final double DOMAIN_PAD = 0.08;
    /** 控制线描边：1px（CL 实线 / UCL·LCL 虚线 4/4）——基类 REF_*_STROKE 为 private，同式自备。 */
    private static final Stroke CONTROL_SOLID = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Stroke CONTROL_DASH = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{4f, 4f}, 0f);
    /** 序列折线描边（LINE_W / 圆帽圆角）——常量静态共享（原每帧 new）。 */
    private static final Stroke SERIES_STROKE = new BasicStroke(
            LINE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    /** showMr 主图高度占比（spec §2.2：~70%）。 */
    private static final double MR_MAIN_FRACTION = 0.70;
    /** MR 值域顶留白比例（spec §2.2：±5%）。 */
    private static final double MR_DOMAIN_PAD = 0.05;
    /** MR 柱宽上限（px）：AstBarChart 同款惯例。 */
    private static final int MR_BAR_MAX_W = 48;
    /** MR 柱类目带宽占比：AstBarChart BAR_BAND_RATIO 同款。 */
    private static final double MR_BAR_BAND_RATIO = 0.6;
    /**
     * MR 判异内建规则 id（SPC V2 兑现）：MR_i &gt; UCL（D4·MR̄）即违规。与 Nelson 规则号/
     * 自定义规则 id 并轨进 hover 归因 "+" 拼接链（内建段 "Nelson R#"+本 id，再接自定义）；
     * getViolations 联合口径（随 showMr 开关参与/退出并集）。D3=0（n=2 移动极差组常数）
     * 下 LCL 无信息不判——极差非负、下限恒 0。
     */
    private static final String MR_RULE_ID = "MR-UCL";
    /**
     * R 图超限判异内建规则 id（X̄-R 兑现）：R_i &gt; UCL（D4·R̄）即违规。归因拼接链与
     * {@link #MR_RULE_ID} 同式（Nelson 段后 "+" 续接）；getViolations 联合口径
     * （X̄ 违规 ∪ R 违规，均为子组号）。
     */
    private static final String R_UCL_RULE_ID = "R-UCL";
    /**
     * R 图超下限判异内建规则 id（X̄-R 兑现）：R_i &lt; LCL（D3·R̄）即违规——仅 n≥7
     * （D3&gt;0）时 LCL 有效；n&lt;7 下限无信息不判（rLCL 恒 0、极差非负）。
     */
    private static final String R_LCL_RULE_ID = "R-LCL";
    /**
     * 副图 hover 的系列哨兵（≠0；MR 柱与 X̄-R 的 R 柱共用）：主图 hover 恒 series=0 且
     * paintHoverMarker 只消费 series==0——副图柱命中不绘制主图小圆；与主图 hover 经
     * 基类 onMoved 的 (category,series) 变更检测互斥共享同一 tooltip 管线
     * （主图↔副图移动内容必换）。
     */
    private static final int STRIP_HOVER_SERIES = -2;

    /** 单值样本（唯一数据入口缓存；全有限）。 */
    private double[] samples;
    /** 滚动窗口上限（appendSample 超窗滑出；默认 500）。 */
    private int maxSamples = 500;
    /** I-MR 控制限 {CL, UCL, LCL}（样本 ≥2 时非 null）。 */
    private double[] limits;
    /**
     * 判异 σ（样本 ≥2 时有效；Nelson/自定义规则/hover 归因共用口径）：派生通道
     * I 模式 = MR̄/D2、子组模式 = σ_x̄；fixed 通道 = (UCL−CL)/3 反推（W16-T3）。
     * 能力摘要 σ̂ 恒数据派生（{@link #getCapabilitySummary}，与本字段解耦——fixed 限
     * 是判异口径，不改过程散布估计）。
     */
    private double sigma = Double.NaN;
    /**
     * 固定控制限 {CL, UCL, LCL}（W16-T3 {@link #setControlLimitsFixed} 三参精确值；
     * null = 派生通道——rebuild 按窗口重算 imrLimits）。非 null 时 I 模式 rebuild 以
     * 本值为限（appendSample/setSamples 滚动窗口不重算限——「限固定、数据滚动」），
     * 判异 σ = (UCL−CL)/3 反推；子组模式不支持（{@link #setControlLimitsFixed}/
     * {@link #setSubgroupSize} 双向 IAE）。能力摘要与 MR 副图口径不受影响（恒数据派生）。
     */
    private double[] fixedLimits;
    /** 判异点索引（升序；= 启用 Nelson 规则 ∪ 自定义规则违规并集）。 */
    private List<Integer> violations = new ArrayList<Integer>();
    /** 判异规则集（SPC V2 spec §2.2，默认全四；EnumSet 快照语义——setViolationRules 复制入）。 */
    private EnumSet<SpcRule> violationRules = EnumSet.allOf(SpcRule.class);
    /** 自定义判异规则（SPC V2+，登记序；id 唯一由 addCustomRule 校验保证）。 */
    private final List<CustomRule> customRules = new ArrayList<CustomRule>();
    /**
     * 各自定义规则最近一次判异的违规标记（与 customRules 平行、登记序；recomputeViolations
     * 时回调一次并缓存——并集合并与 hover 归因共用同一份结果，杜绝二次回调口径漂移，
     * Ruling-1 单源同款纪律）。
     */
    private List<boolean[]> customMarks = new ArrayList<boolean[]>();
    /**
     * 违例快照监听注册表（W16-T3 多播监听，强引用，开发规范 §8.1）。
     * 负载 = 判异点索引快照（升序、防御拷贝——监听器
     * 可安全持有/变异，不反噬组件判异状态）。派发时机钉在两个数据入口
     * （{@link #appendSample}/{@link #setSamples} 判异后；空快照亦派发）。
     */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<List<Integer>>> violationListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<List<Integer>>>();
    /** 规格限 {USL, LSL}（null = 未设，仅作 Cp/Cpk 角标依据，不绘制）。 */
    private double[] specLimits;
    /** 单一系列（折线色经 effectiveColor）。 */
    private Series series;
    /** MR 副图开关（默认 false——既有单图用法零变化，关闭时渲染逐像素等同基线）。 */
    private boolean showMr;
    /** 移动极差序列 MR_i=|x_i−x_{i−1}|（n−1 长；rebuild 缓存，与开关无关）。 */
    private double[] mrRanges;
    /** MR 控制限 {LCL, UCL}={D3×MR̄, D4×MR̄}（rebuild 缓存；样本 &lt; 2 为 null）。 */
    private double[] mrLim;
    /**
     * MR-UCL 违规标记（长度 n；recomputeViolations 时与并集同源缓存——柱标红与 hover
     * 归因共用同一份结果，customMarks 同款单源纪律）。mrRanges[i] 超限置位 i+1
     * （「MR_i 归属类目 i+1」绘制同口径）；showMr=false 恒空。
     */
    private boolean[] mrMarks = new boolean[0];
    /** showMr 绘制时的主图区/副图区矩形（主图 hover 限定与 MR 柱 hover 命中用；showMr=false 不更新）。 */
    private Rectangle mrMainPlot;
    private Rectangle mrStripPlot;
    /**
     * 子组大小（0 = 单值 I 模式——默认，渲染/判异与既有逐位一致；2..10 = X̄-R 联图模式，
     * 与 showMr 互斥）。setSubgroupSize 校验后写入。
     */
    private int subgroupSize;
    /** X̄-R 统计缓存（rebuild 产出；子组模式且样本就绪时非 null）。 */
    private SpcStatistics.XbarRStats xbarStats;
    /**
     * R 图超限标记（按子组，长度 k；recomputeViolations 时与并集同源缓存——柱标红与
     * hover 归因共用同一份结果，mrMarks/customMarks 同款单源纪律）。I 模式恒空。
     */
    private boolean[] rMarks = new boolean[0];
    /** X̄-R 绘制时的主图区（X̄）/副图区（R）矩形（hover 限定用；I 模式不更新）。 */
    private Rectangle xrMainPlot;
    private Rectangle xrStripPlot;

    // ==================== 自定义判异规则（SPC V2+） ====================

    /**
     * 自定义判异规则（SPC V2+，{@link #addCustomRule}）：与 Nelson 规则并行判定的组件层
     * 扩展点（Westgard 组合、行业专用判据等——组件只管并集标注与归因，判据语义全在实现）。
     * id 用于 hover 归因（不得为 null/空白，登记内唯一）；violations 返回违规样本下标集合
     * （升序由实现保证——组件按返回集标注，不做排序修正；越界下标忽略不崩）。
     * 零变异平线（σ̂=0）降级守卫覆盖自定义规则：平线时组件不调用 violations（平线判异
     * 无意义，与 Nelson 一并跳过）。
     */
    public interface CustomRule {
        /** 规则标识（hover 归因显示；不得为 null/空白，登记内唯一）。 */
        String id();

        /**
         * 判定违规样本下标集合（每次判异重算调用一次，结果由组件缓存用于标注与归因）。
         *
         * @param v     判异序列源（全有限，与 setSamples 同源）：I 模式 = 单值样本；
         *              X̄-R 子组模式 = 子组均值序列（下标 = 子组号）
         * @param cl    中心线（I 模式 = imrLimits 的 CL；子组模式 = X̄̄）
         * @param sigma 估计标准差（&gt; 0——零变异平线时组件不调用本方法）：I 模式 σ̂=MR̄/D2；
         *              子组模式 σ_x̄=A2·R̄/3（3σ 阈值 = X̄ 图绘制限）
         * @return 违规下标集合（升序由实现保证；无违规为空列表）
         */
        List<Integer> violations(double[] v, double cl, double sigma);
    }

    /**
     * 创建空数据控制图（{@code setSamples} 为唯一数据入口）。
     */
    public AstControlChart() { }

    // ==================== 公开 API ====================

    /**
     * 设置单值样本（唯一数据入口）：全有限校验（IAE 消息同 SpcStatistics 口径，
     * 附越界下标与值）→ 缓存 → 构造 ChartData（I 模式：类目 "1".."n"、单系列 "I"；
     * X̄-R 子组模式：类目 = 子组号 "1".."k"（k=⌊N/n⌋ 满组，末组不足 n 丢弃）、
     * 单系列 "X̄" 值 = 子组均值）→ 重算控制限与判异 → 重绘。
     * 子组模式（{@link #setSubgroupSize} ≥2）下样本不足以成一个满组（&lt;n）→
     * IAE 附值（构造期防御，缓存不变）。样本 &lt; 2 时控制限/判异为空（图不画序列）；
     * 零变异平线（σ̂=0 / R̄=0，全等值）为合法输入：判异降级为空、控制限塌缩、
     * 图退化为 CL 处平线。判异后向 {@link #addViolationListener} 注册方派发违例索引
     * 快照（空快照亦派发；W16-T3）。
     */
    public void setSamples(double[] values) {
        if (values == null) throw new IllegalArgumentException("values cannot be null");
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i]))
                throw new IllegalArgumentException("values must be finite: v[" + i + "]=" + values[i]);
        }
        if (subgroupSize >= 2 && values.length < subgroupSize)
            throw new IllegalArgumentException("at least " + subgroupSize
                + " samples required for subgroup size " + subgroupSize
                + ": got " + values.length);
        samples = values.clone();
        rebuild();
        fireViolationListeners(); // 判异后派发违例快照（W16-T3；注册方为空时零开销）
        repaint();
    }

    /** 当前单值样本副本（未设置过为 null）。 */
    public double[] getSamples() {
        return samples == null ? null : samples.clone();
    }

    /**
     * 追加单样本（W7 批次 B·实时数据流；SPC 在线采样）：追加 + 超
     * {@link #setMaxSamples} 滑出首部 + 控制限按窗口重算（rebuild 全路径——窗口有界
     * O(窗口) 可接受）。子组模式（{@link #setSubgroupSize} ≥2）且样本不足以成一个满组
     * （&lt;n）时<b>静默积累不 rebuild</b>——SpcStatistics.xbarChart 对 N&lt;n 抛 IAE 是
     * setSamples 的整批构造期防御语义，append 是运行时逐步累积语义（样本累积、控制限
     * 保持空、图不画），满组后 rebuild 生效。控制限已设固定限（
     * {@link #setControlLimitsFixed}）时超窗滑出只影响数据与判异——限不按新窗口重算
     * （「限固定、数据滚动」）。判异后向 {@link #addViolationListener} 注册方派发违例
     * 索引快照（静默积累未判异不派发；空快照亦派发；W16-T3）。
     *
     * @param v 新样本（有限值）
     * @throws IllegalArgumentException v 非有限值（消息附值）
     */
    public void appendSample(double v) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException("sample must be finite: " + v);
        java.util.List<Double> next = new java.util.ArrayList<Double>(
            (samples == null ? 0 : samples.length) + 1);
        if (samples != null) {
            int src = samples.length >= maxSamples ? 1 : 0;   // 超窗丢首部
            for (int i = src; i < samples.length; i++) next.add(samples[i]);
        }
        next.add(v);
        samples = new double[next.size()];
        for (int i = 0; i < next.size(); i++) samples[i] = next.get(i);
        if (!isSubgroup() || samples.length >= subgroupSize) {
            rebuild();   // 子组短样本静默积累，满组才 rebuild（见方法注释）
            fireViolationListeners(); // 判异后派发违例快照（W16-T3；静默积累不派发）
        }
        repaint();
    }

    /**
     * 设置滚动窗口上限（appendSample 超窗滑出；默认 500）。现有超窗部分即刻滑出
     * （保尾部）并重算。
     *
     * @param n 窗口上限（≥1）
     * @throws IllegalArgumentException n &lt; 1
     */
    public void setMaxSamples(int n) {
        if (n < 1) throw new IllegalArgumentException("maxSamples must be >= 1: " + n);
        this.maxSamples = n;
        if (samples != null && samples.length > maxSamples) {
            samples = java.util.Arrays.copyOfRange(samples, samples.length - maxSamples,
                    samples.length);
            if (!isSubgroup() || samples.length >= subgroupSize) {
                rebuild();   // 滑出后仍不足成组（子组模式）时静默积累（appendSample 同口径）
            }
        }
    }

    /** 当前滚动窗口上限（默认 500）。 */
    public int getMaxSamples() { return maxSamples; }

    /**
     * 陷阱封闭（W7 批次 B，审计缺陷#9）：本组件不走类目数据模型——基类 appendData 会致
     * 控制限缓存失真（ChartData 直改绕过 rebuild，控制限/判异停留在旧窗口），禁止误用。
     *
     * @param category 类目名（未使用）
     * @param values   系列值（未使用）
     * @throws UnsupportedOperationException 恒抛——指引使用 {@link #appendSample(double)}
     */
    @Override
    public void appendData(String category, double... values) {
        throw new UnsupportedOperationException(
            "AstControlChart 不走类目数据模型（appendData 会致控制限缓存失真）——请用 appendSample(double)");
    }

    /**
     * 设置规格限（Cp/Cpk 能力角标依据；仅统计口径，不绘制线——用户规格线经
     * 基类 addReferenceLine 自加以与组件控制线互不干扰）。
     *
     * @throws IllegalArgumentException usl ≤ lsl 或非有限值（消息附值）
     */
    public void setSpecLimits(double usl, double lsl) {
        if (!Double.isFinite(usl) || !Double.isFinite(lsl))
            throw new IllegalArgumentException("spec limits must be finite: usl=" + usl + ", lsl=" + lsl);
        if (usl <= lsl)
            throw new IllegalArgumentException("usl must be > lsl: usl=" + usl + ", lsl=" + lsl);
        specLimits = new double[]{usl, lsl};
        repaint();
    }

    /** 清除规格限（角标随之隐藏）。 */
    public void clearSpecLimits() {
        specLimits = null;
        repaint();
    }

    /**
     * 控制限 {CL, UCL, LCL}（样本 &lt; 2 时 null；副本）。I 模式 = I-MR 限；
     * X̄-R 子组模式 = X̄ 图限 {X̄̄, X̄̄+A2·R̄, X̄̄−A2·R̄}（与主图绘制同一来源）。
     * 固定限（{@link #setControlLimitsFixed}）生效后回传固定值（三参精确、副本）。
     */
    public double[] getControlLimits() {
        return limits == null ? null : limits.clone();
    }

    /**
     * 固定控制限（W16-T3）：三参精确值（CL/UCL/LCL 原样生效——非 nice 对齐、非窗口
     * 派生）。生效后 I 图控制限不随 {@link #appendSample}/{@link #setSamples} 的滚动
     * 窗口 rebuild 重算（「限固定、数据滚动」——超窗滑出只影响数据与判异，不重算限），
     * {@link #getControlLimits()} 回传固定值；判异 σ 口径 = (UCL−CL)/3 反推（Nelson、
     * 自定义规则与 hover 归因同吃——Nelson 依赖 σ̂，fixed 下用反推值保判异管线可用）。
     * <p>仅 I 模式：X̄-R 子组模式（{@link #setSubgroupSize} ≥2）下调用抛 IAE
     * （X̄̄/D4·R̄ 另算，不支持 fixed）；对称地，fixed 在手时切子组亦 IAE——先
     * {@link #clearControlLimitsFixed()}。登记序无关（先限后数据亦合法，样本 ≥2 后
     * 生效；样本 &lt; 2 时 {@link #getControlLimits()} 仍为 null——图不画序列）。
     * <p>σ̂=0 零变异降级（判异空）在 fixed 下不适用（反推 σ 非零除非三参相等）：
     * 平线数据在非退化 fixed 限下判异管线照跑（含自定义规则回调）；三参相等
     * （σ 反推 = 0）为合法输入，回落既有零变异降级语义（判异空、回调跳过）。
     * 能力摘要（Cp/Cpk）的 σ̂ 恒数据派生（MR̄/d2）——固定限是判异口径，不改变过程
     * 散布估计。MR 副图（{@link #setShowMr}）散布口径仍按窗口派生（D4·MR̄）——fixed
     * 只固定 I 图三线。失败（IAE）不改既有限状态。
     *
     * @param cl  中心线（lcl ≤ cl ≤ ucl）
     * @param ucl 上控制限
     * @param lcl 下控制限
     * @throws IllegalArgumentException 子组模式下调用（消息含 I-mode only）；三参含
     *         非有限值（消息含 must be finite）；不满足 lcl ≤ cl ≤ ucl（消息附值）
     */
    public void setControlLimitsFixed(double cl, double ucl, double lcl) {
        if (isSubgroup())
            throw new IllegalArgumentException(
                "setControlLimitsFixed is I-mode only (X-bar/R limits are derived);"
                + " call setSubgroupSize(0) first: subgroupSize=" + subgroupSize);
        if (!Double.isFinite(cl) || !Double.isFinite(ucl) || !Double.isFinite(lcl))
            throw new IllegalArgumentException(
                "control limits must be finite: cl=" + cl + ", ucl=" + ucl + ", lcl=" + lcl);
        if (!(lcl <= cl && cl <= ucl))
            throw new IllegalArgumentException(
                "control limits must satisfy lcl <= cl <= ucl: cl=" + cl
                + ", ucl=" + ucl + ", lcl=" + lcl);
        fixedLimits = new double[]{cl, ucl, lcl};
        if (samples != null) rebuild(); // 样本就绪即以固定限重算限/判异（滚动语义见 javadoc）
        repaint();
    }

    /**
     * 清除固定控制限（W16-T3）：恢复派生通道——此后 rebuild（含 appendSample/
     * setSamples 滚动窗口）按窗口重算 {@link #getControlLimits()}（imrLimits / X̄ 限），
     * 判异 σ 回数据派生口径；零变异 σ̂=0 降级语义随之恢复。未设固定限时静默无操作
     * （幂等——rebuild 语义不变）。
     */
    public void clearControlLimitsFixed() {
        fixedLimits = null;
        if (samples != null) rebuild(); // 派生通道恢复：按当前窗口重算限/判异
        repaint();
    }

    /**
     * 判异点索引（升序只读视图；样本 &lt; 2 为空）。I 模式：= 启用 Nelson 规则 ∪
     * 自定义规则 ∪ MR-UCL（showMr=true 时，超限移动极差归属类目）违规并集；
     * X̄-R 子组模式：索引 = <b>子组号</b>（0 起），= X̄ 序列违规（Nelson/自定义对
     * 子组均值序列）∪ R 图超限（R-UCL/R-LCL）的并集。
     */
    public List<Integer> getViolations() {
        return Collections.unmodifiableList(violations);
    }

    /**
     * 注册违例快照监听（W16-T3，强引用多播，开发规范 §8.1）：{@link #appendSample}/
     * {@link #setSamples} 判异后派发当前违例索引快照（升序，与 {@link #getViolations()}
     * 同内容；每监听器独立防御拷贝——监听器可安全持有/变异，监听间互不交叉篡改、
     * 不反噬组件判异状态；空快照亦派发）。
     * 其余判异重算入口（setViolationRules/setShowMr/add·removeCustomRule/
     * setSubgroupSize/set·clearControlLimitsFixed/setMaxSamples）不派发——派发时机钉在
     * 两个数据入口；子组模式短样本静默积累（未判异）不派发，满组 rebuild 判异后派发。
     * <p><b>注册口径</b>：监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以
     * 直接传入。单监听器 RuntimeException 隔离留痕（AstLog）不阻断后续监听器
     * （W13-T1 AstAlert 先例）。
     *
     * @param l 监听器（null 抛 IAE——addCloseListener 同款先例）
     * @throws IllegalArgumentException l 为 null
     */
    public void addViolationListener(java.util.function.Consumer<List<Integer>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        violationListeners.add(l);
    }

    /** 注销违例快照监听（未注册时无操作；null 忽略）。 */
    public void removeViolationListener(java.util.function.Consumer<List<Integer>> l) {
        violationListeners.remove(l);
    }

    /**
     * 违例快照派发（appendSample/setSamples 判异后调用；内部）：快照 = 判异点索引
     * 防御拷贝，且逐监听器独立新建（与 {@link #getViolations()} 同内容；同一实例
     * 派发即监听间交叉篡改——A5 可变负载不变式，AstCollapse 多播循环内独立取值
     * 同款先例）；注册方为空时零拷贝早退；逐监听器 try/catch 留痕不阻断
     * （W13-T1 先例）。
     */
    private void fireViolationListeners() {
        List<java.util.function.Consumer<List<Integer>>> ls = violationListeners.snapshot();
        if (ls.isEmpty()) return;
        for (java.util.function.Consumer<List<Integer>> l : ls) {
            List<Integer> snap = new ArrayList<Integer>(violations); // A5：每监听器独立快照
            try {
                l.accept(snap);
            } catch (RuntimeException e) {
                LOG.warn("violation listener threw: " + e);
            }
        }
    }

    /**
     * 注册自定义判异规则（SPC V2+，{@link CustomRule}）：与 Nelson（受
     * {@link #setViolationRules} 子集控制）并行判定——违规点并集标红
     * （{@link #getViolations()}）、hover 归因按登记序拼接 id。登记即重算判异并重绘
     * （登记先于 setSamples 亦合法，数据到达后生效）。零变异平线（σ̂=0）降级守卫覆盖
     * 自定义规则：平线时判异恒空、violations 不被调用（与规则集无关的既有降级口径）。
     *
     * @param r 自定义规则（null / id 为 null 或空白 / id 与已登记规则重复 →
     *          IllegalArgumentException，消息附值）
     */
    public void addCustomRule(CustomRule r) {
        if (r == null) throw new IllegalArgumentException("custom rule must not be null");
        String id = r.id();
        if (id == null || id.trim().isEmpty())
            throw new IllegalArgumentException("custom rule id must not be null or blank: id=" + id);
        for (CustomRule e : customRules) {
            if (e.id().equals(id))
                throw new IllegalArgumentException("duplicate custom rule id: id=" + id);
        }
        // 事务性登记（审查 Minor ①）：先对当前判异序列源试算一次——用户规则抛异常或
        // 返回 null 时不向登记表遗留半注册状态（「校验失败不改登记表」既有纪律延伸）。
        // σ=0 时规则本就不会被调用，跳过试算（与 recompute 守卫同口径）；序列源
        // = plotted()（子组模式下自定义规则对均值序列判定，与判异/hover 同源）。
        double[] seq = plotted();
        if (seq != null && seq.length >= 2 && limits != null && sigma > 0) {
            java.util.List<Integer> trial = r.violations(seq, limits[0], sigma);
            if (trial == null)
                throw new IllegalArgumentException(
                    "custom rule violations() must not return null: id=" + id);
        }
        customRules.add(r);
        recomputeViolations();
        repaint();
    }

    /**
     * 注销自定义判异规则（SPC V2+）：按 id 移除并重算判异重绘；id 不存在（含 null）
     * 静默无操作——「登记从严、注销宽容」的对称口径。
     */
    public void removeCustomRule(String id) {
        for (int i = customRules.size() - 1; i >= 0; i--) {
            if (customRules.get(i).id().equals(id)) customRules.remove(i);
        }
        recomputeViolations();
        repaint();
    }

    /** 已登记自定义规则 id（不可变快照，登记序；未登记为空列表）。 */
    public List<String> getCustomRuleIds() {
        List<String> ids = new ArrayList<String>(customRules.size());
        for (CustomRule r : customRules) ids.add(r.id());
        return Collections.unmodifiableList(ids);
    }

    /**
     * 能力摘要（角标文本）：{@code "σ̂=0.0126 Cp=1.42 Cpk=1.31"} 式
     * （σ̂ 4 位小数、Cp/Cpk 2 位小数）；未设规格限、样本 &lt; 2 或零变异
     * （σ̂=0，能力指数无定义）返回空串。σ̂ 口径随模式且恒数据派生（W16-T3 起与
     * 判异 σ 显式解耦——固定控制限是判异口径，不改变过程散布估计）：I 模式 = MR̄/D2
     * （SpcStatistics.cp/cpk 同源）；X̄-R 子组模式 = R̄/d2(n)（组内极差法——
     * 子组化数据的标准个体 σ̂ 估计，μ 取 X̄̄；公式同源内联，σ&gt;0 卫兵同款）。
     */
    public String getCapabilitySummary() {
        if (specLimits == null || samples == null || samples.length < 2) return "";
        if (isSubgroup() && xbarStats != null) {
            double sd = xbarStats.sigma; // σ̂ = R̄/d2(n)（个体口径）
            if (!(sd > 0)) return ""; // 零变异（R̄=0）：能力指数无定义
            double mu = xbarStats.xbarCL; // X̄̄
            double cp = (specLimits[0] - specLimits[1]) / (6 * sd);
            double cpk = Math.min(specLimits[0] - mu, mu - specLimits[1]) / (3 * sd);
            return "σ̂=" + fmt(sd, 4) + " Cp=" + fmt(cp, 2) + " Cpk=" + fmt(cpk, 2);
        }
        double sd = SpcStatistics.sigmaFromMR(samples); // 能力 σ̂ 恒数据派生（fixed 通道解耦）
        if (!(sd > 0)) return ""; // 零变异：能力指数无定义
        double cp = SpcStatistics.cp(samples, specLimits[0], specLimits[1]);
        double cpk = SpcStatistics.cpk(samples, specLimits[0], specLimits[1]);
        return "σ̂=" + fmt(sd, 4) + " Cp=" + fmt(cp, 2) + " Cpk=" + fmt(cpk, 2);
    }

    /**
     * 开关 I-MR 联图（SPC V2，默认 false）。true 后主图压缩至原绘图区高的
     * {@value #MR_MAIN_FRACTION} 倍，间隙 spaceSm 后下方余下区域为 MR 副图（约 22%）：
     * 移动极差柱（超限柱 danger 红、余者 primary 派生墨 + hover 提亮，柱宽 =
     * min(48px, 类目带宽×0.6)，柱顶 = |x_i − x_{i−1}| 绘于类目 i+1 中心——行业惯例
     * MR_i 归属后点，首类目（i=0）无柱）+ MR UCL 虚线（danger 派生墨 + "MR UCL" 标签）
     * + 副图右上 "MR" 标注 + 底部轴线。
     * 两图共享类目 x 映射（带中心一致），x 类目标签移至副图下方（绝对位置与单图一致）。
     * MR 值域 0..max(D4×MR̄, MR 极值)×1.05（0 恒在副图底——零变异 σ̂=0 时 MR 全 0、
     * UCL=0 线贴副图底）。
     * <p>MR 判异与 MR hover（V2 备案兑现）：开启即生效——MR_i &gt; UCL（D4·MR̄）即违规
     * （内建规则 id {@code "MR-UCL"}，D3=0 下 LCL 无效不判），违规自动并入
     * {@link #getViolations()} 联合口径（超限柱标红 + 主图违规点标红 + hover 归因），
     * 与 {@link #setViolationRules} 的 Nelson 子集及自定义规则互不干扰（MR 判异独立于
     * 规则集，无单独开关——setShowMr 即开关）；副图柱 hover（值/上限/判异三行，文案键
     * {@code spc.mr.*}）与主图 hover 经基类管线互斥共享。σ̂=0 平线：MR 判异一并跳过
     * （Nelson/自定义同款降级）。false（默认）时 MR 判异退出并集、MR hover 不命中，
     * 渲染与既有单图逐像素一致（V1 行为逐位保真）。
     * <p>注：{@code setAxisNames} 的 X 轴名称在 showMr 下仍按主图底定位（画于主/副图
     * 之间）——V1 未重定位，联图时建议不设 X 轴名称。
     */
    public void setShowMr(boolean b) {
        if (b && subgroupSize >= 2)
            throw new IllegalArgumentException(
                "I-MR (setShowMr) and X-bar-R (setSubgroupSize) are exclusive chart families;"
                + " call setSubgroupSize(0) first: subgroupSize=" + subgroupSize);
        showMr = b;
        recomputeViolations(); // MR-UCL 判异随开关并入/退出并集（V2；false 回 V1 口径）
        repaint();
    }

    /** MR 副图开关（默认 false）。 */
    public boolean isShowMr() {
        return showMr;
    }

    /**
     * 设置子组大小（SPC V2+ 清单兑现，X̄-R 子组变体）：0（默认）= 单值 I 模式——
     * 渲染/判异/hover 与既有逐位一致；2..10 = X̄-R 联图模式——主图切换为子组均值 X̄
     * 折线（限值 X̄̄±A2·R̄），下方追加 R 副图（子组极差柱 + R UCL 虚线；n≥7 时另画
     * R LCL 虚线），共享子组序号轴（类目标签 = 子组号，k=⌊N/n⌋ 满组、末组不足 n
     * 丢弃——SPC 惯例，javadoc 注明于 {@link #setSamples}）。判异/hover 口径见类注释
     * X̄-R 段（X̄ 图沿用规则集管线、序列源换子组均值；R 图只做超限判异 R-UCL/R-LCL；
     * {@link #getViolations()} 索引 = 子组号）。模式切换即重算重绘；切换后样本不足
     * 以成组（&lt;n）→ IAE 附值（构造期防御）；已设样本且 n 有效时无 IAE。
     * <p>互斥：子组模式下 {@link #setShowMr}(true) 抛 IAE（I-MR 与 X̄-R 是两种
     * 统计体系——MR 是相邻单值差的散布估计、R 是组内极差，同图并存会双口径打架）；
     * 对称地，showMr=true 时本方法 n≥2 亦抛 IAE。固定控制限（
     * {@link #setControlLimitsFixed}——仅 I 模式支持）在手时本方法 n≥2 亦抛 IAE
     * （W16-T3 双向互斥同款口径），先 {@link #clearControlLimitsFixed()} 回派生。
     * setSubgroupSize(0) 回 I 模式（重建类目/序列与切换前逐位一致）。
     *
     * @param n 子组大小（0 = I 模式；2..10；其余值 → IllegalArgumentException 消息附值）
     */
    public void setSubgroupSize(int n) {
        if (n != 0 && (n < 2 || n > 10))
            throw new IllegalArgumentException("subgroup size must be 0 (I mode) or in 2..10: n=" + n);
        if (n >= 2 && showMr)
            throw new IllegalArgumentException(
                "I-MR (setShowMr) and X-bar-R (setSubgroupSize) are exclusive chart families;"
                + " call setShowMr(false) first: showMr=" + showMr);
        if (n >= 2 && fixedLimits != null)
            throw new IllegalArgumentException(
                "fixed control limits (setControlLimitsFixed) are I-mode only"
                + " (X-bar/R limits are derived); call clearControlLimitsFixed() first");
        if (n >= 2 && samples != null && samples.length < n)
            throw new IllegalArgumentException("at least " + n
                + " samples required for subgroup size " + n
                + ": got " + samples.length);
        subgroupSize = n;
        if (samples != null) rebuild();
        else recomputeViolations(); // 无样本时判异态复位（mark 长度随模式切换）
        repaint();
    }

    /** 当前子组大小（默认 0 = 单值 I 模式；2..10 = X̄-R 联图模式）。 */
    public int getSubgroupSize() {
        return subgroupSize;
    }

    /**
     * 设置判异规则集（SPC V2 spec §2.2）：Nelson 1-4 任选非空子集，默认全四。
     * 判异点标红（{@link #getViolations()}）与 hover 判异归因均只按启用规则进行——
     * 例如仅 R1 时连续同侧 run 不再标注、hover 仅报单点越限。规则变更即重算判异并重绘。
     * 零变异平线（σ̂=0）降级语义与规则集无关：violations 恒为空（无变异无从判异）。
     * 既有用法零变化（默认全四 = 既有判异口径）。
     *
     * @param rules 启用规则集合（null/空/含 null 元素 → IllegalArgumentException，消息附值；
     *              重复元素无害；内部保存设置时快照，调用方集合后续变异不影响）
     */
    public void setViolationRules(Collection<SpcRule> rules) {
        if (rules == null) throw new IllegalArgumentException("rules must not be null");
        if (rules.isEmpty()) throw new IllegalArgumentException("rules must not be empty");
        for (SpcRule r : rules) {
            if (r == null) throw new IllegalArgumentException("rules must not contain null");
        }
        violationRules = EnumSet.copyOf(rules); // 设置时快照：外部集合后续变异不影响
        recomputeViolations();
        repaint();
    }

    /** 当前判异规则集（不可变快照，迭代序 R1&lt;R2&lt;R3&lt;R4；默认全四）。 */
    public Set<SpcRule> getViolationRules() {
        return Collections.unmodifiableSet(EnumSet.copyOf(violationRules));
    }

    // ==================== 内部 ====================

    /** 子组模式判定（subgroupSize ∈ 2..10）。 */
    private boolean isSubgroup() {
        return subgroupSize >= 2;
    }

    /**
     * 绘制/值域/判异的序列源：I 模式 = 单值样本；X̄-R 子组模式 = 子组均值序列
     * （统计/折线/判异/hover 全部随图源切换——「X̄ 图沿用规则集语义、序列源换均值」
     * 的单源锚点）。子组模式且统计未就绪（无样本）时 = samples（null 同既有）。
     */
    private double[] plotted() {
        return isSubgroup() && xbarStats != null ? xbarStats.means : samples;
    }

    private void rebuild() {
        limits = null;
        sigma = Double.NaN;
        mrRanges = null;
        mrLim = null;
        xbarStats = null;
        int n = samples.length;
        int count; // 类目数 = 序列长（I=样本数；子组=满组数 k）
        double[] vals;
        String seriesName;
        if (isSubgroup()) {
            xbarStats = SpcStatistics.xbarChart(samples, subgroupSize); // 入口已预检 N≥n
            limits = new double[]{xbarStats.xbarCL, xbarStats.xbarUCL, xbarStats.xbarLCL};
            // σ_x̄ = A2·R̄/3：X̄ 图 Nelson 3σ 阈值与绘制限（±A2·R̄）同口径；
            // R̄=0（零变异）时为 0 → 判异入口先行降级（既有 σ̂=0 语义延伸）
            sigma = xbarStats.sigmaMeans;
            vals = xbarStats.means;
            count = vals.length;
            seriesName = "X̄";
        } else if (n >= 2) {
            mrRanges = SpcStatistics.movingRanges(samples); // MR 副图数据（showMr 时绘制）
            mrLim = SpcStatistics.mrLimits(samples); // MR 散布口径恒窗口派生（fixed 不触及）
            if (fixedLimits != null) {
                // 固定限通道（W16-T3）：三参精确值原样生效（非 nice 对齐、非派生）——
                // appendSample/setSamples 滚动窗口不重算限（「限固定、数据滚动」）；
                // 判异 σ = (UCL−CL)/3 反推（Nelson :607 / 自定义规则 :202 / hover 归因
                // 同吃——反推 σ 非零除非三参相等，故 σ̂=0 零变异降级在 fixed 下不适用，
                // 三参相等时 σ=0 回落既有降级语义）。能力 σ̂/MR 口径恒数据派生（解耦）。
                limits = fixedLimits.clone();
                sigma = (fixedLimits[1] - fixedLimits[0]) / 3d;
            } else {
                // 派生通道（既有口径）：限与判异 σ 均按窗口重算
                sigma = SpcStatistics.sigmaFromMR(samples);
                limits = SpcStatistics.imrLimits(samples);
            }
            vals = samples;
            count = n;
            seriesName = "I";
        } else {
            vals = samples;
            count = n;
            seriesName = "I";
        }
        recomputeViolations();
        List<String> cats = new ArrayList<String>(count);
        for (int i = 0; i < count; i++) {
            cats.add(String.valueOf(i + 1)); // I=样本号；子组=子组号（既有类目体系沿用）
        }
        ChartData d = new ChartData(cats);
        series = new Series(seriesName, vals);
        d.addSeries(series);
        setChartData(d);
    }

    /**
     * 判异重算（setSamples / setSubgroupSize / setViolationRules / setShowMr /
     * add·removeCustomRule 共用单路径）：对判异序列源（{@link #plotted}——I 模式 =
     * 单值样本；子组模式 = 子组均值）按当前启用 Nelson 规则集判异（CL 取 limits[0]，
     * 与限值同源同值；子组模式 σ 取 σ_x̄，3σ 阈值 = X̄ 绘制限），再逐个调用自定义规则
     * 取违规集（序列源同上——自定义规则随图源对均值序列判定），最后并入内建超限规则
     * （I+showMr = MR-UCL；子组模式 = R-UCL/R-LCL，仅超限判异——对齐 MR-UCL 先例），
     * 并集合并（boolean 标记数组结构性升序去重；子组模式下索引 = 子组号）。
     * 每条自定义规则的违规集回调一次并缓存进 customMarks——并集合并与 hover 归因
     * 共用同一份结果，杜绝二次回调口径漂移（Ruling-1 单源同款纪律）。
     * 零变异（平线）降级：σ=0（I 模式 σ̂=MR̄/D2；子组模式 R̄=0 → σ_x̄=0）是合法输入
     * （传感器平线/停线），无变异无从判异——Nelson、自定义规则与内建超限规则一并
     * 跳过（既有降级口径延伸：violations 回调不被调用、customMarks/mrMarks/rMarks
     * 置空，归因随 violatedRuleLabel 的 σ 卫兵同返空串；nelsonViolations 的
     * sigma&gt;0 卫兵对限值计算口径是正确的，此处先行降级而非放行）。
     * 序列长 &lt;2（含样本 &lt;2、limits 尚为 null）时判异为空。
     */
    private void recomputeViolations() {
        customMarks = new ArrayList<boolean[]>();
        int n = samples == null ? 0 : samples.length;
        mrMarks = new boolean[n];
        rMarks = new boolean[0];
        double[] seq = plotted(); // 判异序列源（单源锚点：统计/标红/归因共用）
        int m = seq == null ? 0 : seq.length;
        boolean[] mark = new boolean[m];
        if (seq != null && m >= 2 && limits != null && sigma > 0) {
            for (int idx : SpcStatistics.nelsonViolations(seq, limits[0], sigma, violationRules))
                mark[idx] = true;
            for (int ci = 0; ci < customRules.size(); ci++) {
                boolean[] cm = new boolean[m];
                for (int idx : customRules.get(ci).violations(seq, limits[0], sigma)) {
                    if (idx >= 0 && idx < m) cm[idx] = true; // 越界下标忽略（陈旧索引防御同款口径）
                }
                customMarks.add(cm);
                for (int i = 0; i < m; i++) if (cm[i]) mark[i] = true;
            }
            if (isSubgroup() && xbarStats != null) {
                // R 图超限判异（X̄-R 兑现）：R_i > UCL（D4·R̄）→ "R-UCL"；R_i < LCL
                // （D3·R̄，仅 n≥7 即 D3>0 时下限有效）→ "R-LCL"。标记缓存 rMarks 供柱标红
                // 与 hover 归因单源消费，违规子组号直接并入 getViolations 联合口径；
                // R̄=0 平线由外层 sigma>0（σ_x̄=A2·R̄/3）卫兵一并跳过（降级口径延伸）。
                rMarks = new boolean[m];
                for (int i = 0; i < m; i++) {
                    if (xbarStats.ranges[i] > xbarStats.rUCL
                            || (xbarStats.rLCL > 0 && xbarStats.ranges[i] < xbarStats.rLCL)) {
                        rMarks[i] = true;
                        mark[i] = true;
                    }
                }
            } else if (showMr && mrRanges != null && mrLim != null) {
                // MR-UCL 内建规则（SPC V2 兑现）：mrRanges[i] > UCL（D4·MR̄）即违规，归属类目
                // i+1（「MR_i 归属类目 i+1」绘制同口径）；标记缓存 mrMarks 供柱标红与 hover
                // 归因单源消费。随 showMr 开关参与/退出并集——false（默认）判异与 V1 逐位一致；
                // σ̂=0 平线由外层 sigma>0 卫兵一并跳过（MR̄=0、UCL=0，无变异无从判异——既有
                // 降级口径延伸）。D3=0 下 LCL 无效不判（mrLim[0] 恒 0，极差非负）。
                for (int i = 0; i < mrRanges.length; i++) {
                    if (mrRanges[i] > mrLim[1]) {
                        mrMarks[i + 1] = true;
                        mark[i + 1] = true;
                    }
                }
            }
        }
        violations = new ArrayList<Integer>();
        for (int i = 0; i < m; i++) if (mark[i]) violations.add(i);
    }

    /**
     * 值域：数据极值（序列源 {@link #plotted}——子组模式 = 子组均值）∪ 控制线
     * （CL/UCL/LCL）∪ 用户参考线（foldReferenceDomain），退化防护后 ±8% padding
     * ——UCL 高于全部数据时图必须能看到线。
     */
    private double[] domain() {
        double[] vals = plotted();
        if (vals == null || vals.length < 2) return new double[]{0d, 1d};
        double dmin = vals[0], dmax = vals[0];
        for (double v : vals) {
            dmin = Math.min(dmin, v);
            dmax = Math.max(dmax, v);
        }
        if (limits != null) {
            dmin = Math.min(dmin, limits[2]); // LCL
            dmax = Math.max(dmax, limits[1]); // UCL
        }
        double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 用户参考线并入（P1-D①）
        dmin = folded[0];
        dmax = folded[1];
        if (dmax - dmin < 1e-12) {
            // 全部等值（含控制线重合）：上下各扩 10%+1，避免退化 domain
            dmin -= Math.abs(dmin) * 0.1d + 1d;
            dmax += Math.abs(dmax) * 0.1d + 1d;
        }
        double pad = (dmax - dmin) * DOMAIN_PAD;
        return new double[]{dmin - pad, dmax + pad};
    }

    /** danger 派生墨（非文本图形 ≥3:1）——AstChart.refLineInk 同式（private，子类自派）。 */
    private Color dangerInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    // ==================== 绘制 ====================

    /**
     * 轴边距：左 = 值轴全部刻度最宽格式化串 + 一格间距（负值域长标签防左溢），
     * 底 = 单行类目带。
     *
     * @param capFm caption 字体量测
     * @return (left, bottom) 边距（px）
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 与 AstLineChart 同式：遍历全部刻度取最宽（负值域长标签防左溢）+ 一格间距
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        int left = 0;
        if (ticks.length > 1) {
            left = widestTickWidth(capFm, ticks) + theme().getSpaceXs(); // 刻度串缓存共享
        }
        return new Point(left, capFm.getHeight() + theme().getSpaceXs());
    }

    /**
     * 按模式分流绘制：X̄-R 子组模式画主图（X̄ 均值线）+ R 副图；I-MR 模式画主图
     * （单值线）+ 移动极差副图；纯 I 模式画单值折线——均含 CL/UCL/LCL 控制限、判异
     * 点标红与西电规则标记。
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        if (samples == null || samples.length < 2) return;
        ChartData d = getChartData();
        if (d == null) return;
        if (isSubgroup()) {
            paintXbarRPlot(g2, plot, d, enterP);
            return;
        }
        if (showMr) {
            paintImrPlot(g2, plot, d, enterP);
            return;
        }
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（AstLineChart 同款）
        CategoryScale cs = new CategoryScale(samples.length);
        paintYAxis(g2, plot, vs, ticks);
        paintXLabels(g2, plot, cs, d.getCategories());
        paintXGridLines(g2, plot, cs, 0, samples.length);
        paintReferenceLines(g2, plot, vs, enterP); // 用户规格线（P1-D① API，两组线互不干扰）
        paintControlLines(g2, plot, vs, enterP);   // 组件自绘 CL/UCL/LCL（不占参考线 API）
        paintCapabilityBadge(g2, plot);
        float enter = Math.max(0f, Math.min(1f, enterP));
        boolean clipEnter = enter < 1f;
        if (clipEnter) {
            // 入场=自左向右揭示（轴/网格/控制线不参与，已画完）
            g2 = (Graphics2D) g2.create();
            g2.clip(new Rectangle(plot.x, plot.y, (int) (plot.width * enter), plot.height));
        }
        paintSeriesLine(g2, plot, cs, vs);
        paintViolationDots(g2, plot, cs, vs);
        paintHoverMarker(g2, plot, cs, vs);
        if (clipEnter) g2.dispose();
    }

    /**
     * I-MR 联图布局（showMr=true，spec §2.2）：主图 = 原绘图区高 ×0.70，能力与单图
     * 完全一致（Y 轴/网格/参考线/控制线/角标/折线/判异点/hover 全套照画，仅高度变化）；
     * 间隙 spaceSm 后余下区域至绘图区底为 MR 副图。两图共享类目 x 映射（同一
     * CategoryScale、同宽同 x——带中心一致），x 类目标签移至副图下方（整体区底部，
     * 绝对位置与单图基线相同）。showMr=false 路径不进入本方法（逐像素等同基线）。
     */
    private void paintImrPlot(Graphics2D g2, Rectangle plot, ChartData d, float enterP) {
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（单图同款）
        CategoryScale cs = new CategoryScale(samples.length);
        int mainH = (int) Math.round(plot.height * MR_MAIN_FRACTION);
        Rectangle main = new Rectangle(plot.x, plot.y, plot.width, mainH);
        Rectangle strip = new Rectangle(plot.x, plot.y + mainH + theme().getSpaceSm(),
                plot.width, Math.max(0, plot.height - mainH - theme().getSpaceSm()));
        mrMainPlot = main;
        mrStripPlot = strip;
        // ---- 主图：全套能力不变（仅高度 ~70%）----
        paintYAxis(g2, main, vs, ticks);
        paintXGridLines(g2, main, cs, 0, samples.length);
        paintReferenceLines(g2, main, vs, enterP); // 用户规格线（两组线互不干扰）
        paintControlLines(g2, main, vs, enterP);   // 组件自绘 CL/UCL/LCL
        paintCapabilityBadge(g2, main);
        float enter = Math.max(0f, Math.min(1f, enterP));
        boolean clipEnter = enter < 1f;
        Graphics2D gg = g2;
        if (clipEnter) {
            // 入场=自左向右揭示（与单图同口径，裁剪限定主图区）
            gg = (Graphics2D) g2.create();
            gg.clip(new Rectangle(main.x, main.y, (int) (main.width * enter), main.height));
        }
        paintSeriesLine(gg, main, cs, vs);
        paintViolationDots(gg, main, cs, vs);
        paintHoverMarker(gg, main, cs, vs);
        if (clipEnter) gg.dispose();
        // ---- 共享 x：类目标签画在副图下方（整体区底部，基线同位）----
        paintXLabels(g2, strip, cs, d.getCategories());
        // ---- MR 副图 ----
        paintMrStrip(g2, strip, cs, enter);
    }

    /**
     * X̄-R 联图布局（setSubgroupSize(n≥2)，SPC V2+ 兑现）：主图 = 子组均值 X̄ 折线，
     * 布局与 I-MR 联图同式（主图高 ×0.70 + spaceSm 间隙 + 余下为 R 副图），两图共享
     * 子组序号轴（同一 CategoryScale、带中心一致），x 类目标签（= 子组号）移至副图下方。
     * 主图全套能力照画（Y 轴/网格/用户参考线/X̄ 控制线/能力角标/折线/判异点/hover——
     * 控制线取 X̄̄±A2·R̄，判异点/折线序列源 = 子组均值）；副图 = R 柱 + 限值线
     * （{@link #paintRStrip}）。I 模式（subgroupSize=0）不进入本方法。
     */
    private void paintXbarRPlot(Graphics2D g2, Rectangle plot, ChartData d, float enterP) {
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（单图同款）
        int k = plotted().length;
        CategoryScale cs = new CategoryScale(k);
        int mainH = (int) Math.round(plot.height * MR_MAIN_FRACTION);
        Rectangle main = new Rectangle(plot.x, plot.y, plot.width, mainH);
        Rectangle strip = new Rectangle(plot.x, plot.y + mainH + theme().getSpaceSm(),
                plot.width, Math.max(0, plot.height - mainH - theme().getSpaceSm()));
        xrMainPlot = main;
        xrStripPlot = strip;
        // ---- 主图（X̄ 图）：全套能力（仅高度 ~70%）----
        paintYAxis(g2, main, vs, ticks);
        paintXGridLines(g2, main, cs, 0, k);
        paintReferenceLines(g2, main, vs, enterP); // 用户规格线（两组线互不干扰）
        paintControlLines(g2, main, vs, enterP);   // X̄̄ ± A2·R̄（limits 已是子组口径）
        paintCapabilityBadge(g2, main);
        float enter = Math.max(0f, Math.min(1f, enterP));
        boolean clipEnter = enter < 1f;
        Graphics2D gg = g2;
        if (clipEnter) {
            // 入场=自左向右揭示（与单图同口径，裁剪限定主图区）
            gg = (Graphics2D) g2.create();
            gg.clip(new Rectangle(main.x, main.y, (int) (main.width * enter), main.height));
        }
        paintSeriesLine(gg, main, cs, vs);   // 序列 = 子组均值（rebuild 构造的 ChartData）
        paintViolationDots(gg, main, cs, vs); // 索引 = 子组号（X̄ ∪ R 联合口径）
        paintHoverMarker(gg, main, cs, vs);
        if (clipEnter) gg.dispose();
        // ---- 共享 x：类目标签（子组号）画在副图下方（整体区底部，基线同位）----
        paintXLabels(g2, strip, cs, d.getCategories());
        // ---- R 副图 ----
        paintRStrip(g2, strip, cs, enter);
    }

    /**
     * MR 副图值比例尺（绘制与 selfCheck 同源）：0..max(D4×MR̄, MR 极值)×(1+5% 顶留白)。
     * 0 恒为域底——零变异（MR̄=0 且 MR 全 0）时退化取域顶 1：UCL=0 线恰贴副图底
     * （spec §2.2 javadoc 口径）。
     */
    private LinearScale mrScale() {
        double hi = mrLim[1];
        for (double v : mrRanges) hi = Math.max(hi, v);
        if (hi < 1e-12) hi = 1d;
        return new LinearScale(0d, hi * (1d + MR_DOMAIN_PAD));
    }

    /** MR 柱派生墨：primary 推进到对图表表面 ≥3:1（非文本 WCAG 1.4.11，dangerInk 同式）。 */
    private Color primaryInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * MR 副图：底部轴线（borderLighter，与主图轴线同款）→ 移动极差柱（MR_i=|x_i−x_{i−1}|
     * 绘于类目 i+1 中心——Ruling-1 后点归属，首类目无柱；超限柱（MR-UCL 违规，V2 兑现）
     * danger 派生墨标红——主图违规点同色口径，正常柱 primary 派生墨 + hover 提亮
     * （hoverSurface，AstBarChart 同款；违规柱恒 danger 不吃提亮）；柱随 enter 左→右揭示，
     * 柱宽 min(48px, 带宽×0.6) AstBarChart 惯例）→ MR UCL 虚线（danger 派生墨，
     * 控制线淡入口径）→ "MR UCL" 标签（常规线上方右对齐；副图矮、UCL 贴顶时上放会与
     * "MR" 标注带重叠，改画线下方）→ 副图右上 "MR" 标注。文字用 axisTextColor
     * （textSecondary 对 fillBlank &lt;4.5:1 的主题回退 textRegular——文本 AA 最高优先级）。
     */
    private void paintMrStrip(Graphics2D g2, Rectangle strip, CategoryScale cs, float enter) {
        if (mrRanges == null || mrRanges.length == 0 || mrLim == null) return;
        LinearScale mvs = mrScale();
        float a = 0.15f + 0.85f * enter; // 控制线同款淡入口径
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.clip(strip);
            g.setFont(theme().getFontCaption());
            FontMetrics fm = g.getFontMetrics();
            int gap = theme().getSpaceXs();
            // 底部轴线（柱的落点基准；Wave3 ⑥ N13：轨道族派生墨 ≥3:1——borderLighter
            // 原值 1.16:1，轴线是柱高的读数基准；淡入 alpha 为入场瞬态）
            g.setColor(withAlpha(theme().getTrackBg(), a));
            g.drawLine(strip.x, strip.y + strip.height, strip.x + strip.width,
                    strip.y + strip.height);
            // 极差柱：MR_i 绘于类目 i+1 中心（首类目无），随 enter 左→右揭示；
            // 超限柱 danger 红（MR-UCL 判异标记缓存 mrMarks 单源），正常柱 hover 提亮
            int bandPx = Math.max(1, strip.width / samples.length);
            int barW = (int) Math.min(MR_BAR_MAX_W, bandPx * MR_BAR_BAND_RATIO);
            int bottom = strip.y + strip.height;
            Graphics2D gb = (Graphics2D) g.create();
            try {
                gb.clip(new Rectangle(strip.x, strip.y, (int) (strip.width * enter),
                        strip.height));
                for (int i = 0; i < mrRanges.length; i++) {
                    int cx = (int) Math.round(strip.x + cs.bandCenter(i + 1) * strip.width);
                    int top = plotY(mvs, strip, mrRanges[i]);
                    if (top >= bottom) continue;
                    boolean bad = i + 1 < mrMarks.length && mrMarks[i + 1];
                    boolean hot = hoverCategory == i + 1 && hoverSeries == STRIP_HOVER_SERIES;
                    gb.setColor(bad ? dangerInk()
                            : hot ? theme().hoverSurface(primaryInk()) : primaryInk());
                    gb.fillRect(cx - barW / 2, top, barW, bottom - top);
                }
            } finally {
                gb.dispose();
            }
            // MR UCL 虚线 + 标签
            int uy = plotY(mvs, strip, mrLim[1]);
            g.setColor(withAlpha(dangerInk(), a));
            g.setStroke(CONTROL_DASH);
            g.drawLine(strip.x, uy, strip.x + strip.width, uy);
            String name = "MR UCL";
            int tw = fm.stringWidth(name);
            int labelAboveY = uy - gap - fm.getDescent();
            boolean above = labelAboveY - fm.getAscent()
                    >= strip.y + gap + fm.getAscent() + gap; // 不与 "MR" 标注带重叠
            int ty = above ? labelAboveY : uy + fm.getAscent() + gap;
            g.setColor(withAlpha(axisTextColor(theme()), a));
            g.drawString(name, strip.x + strip.width - tw, ty);
            // 副图右上 "MR" 标注
            String mr = "MR";
            g.drawString(mr, strip.x + strip.width - fm.stringWidth(mr),
                    strip.y + gap + fm.getAscent());
        } finally {
            g.dispose();
        }
    }

    /**
     * R 副图值比例尺（绘制与 selfCheck 同源；mrScale 同式）：0..max(D4×R̄, R 极值)
     * ×(1+5% 顶留白)。0 恒为域底（极差非负、柱自 0 起）——零变异（R̄=0 且 R 全 0）
     * 时退化取域顶 1：UCL=0 线恰贴副图底（MR 零变异同款口径）。
     */
    private LinearScale rScale() {
        double hi = xbarStats.rUCL;
        for (double v : xbarStats.ranges) hi = Math.max(hi, v);
        if (hi < 1e-12) hi = 1d;
        return new LinearScale(0d, hi * (1d + MR_DOMAIN_PAD));
    }

    /**
     * R 副图（X̄-R 兑现；paintMrStrip 同式、柱位不同——R 柱在<b>每个</b>子组带中心，
     * 无「首类目无柱」偏移）：底部轴线 → 极差柱（超限柱（R-UCL/R-LCL 判异标记缓存
     * rMarks 单源）danger 派生墨标红，正常柱 primary 派生墨 + hover 提亮（hoverSurface，
     * 违规柱恒 danger 不吃提亮）；柱随 enter 左→右揭示，柱宽 min(48px, 带宽×0.6)
     * AstBarChart 惯例）→ R UCL 虚线 + "R UCL" 标签 → R LCL 虚线 + "R LCL" 标签
     * （仅 n≥7 即 D3&gt;0 时下限有效；n&lt;7 无下限不画不判）→ 副图右上 "R" 标注。
     * 文字用 axisTextColor（textSecondary 对 fillBlank &lt;4.5:1 的主题回退
     * textRegular——文本 AA 最高优先级）。
     */
    private void paintRStrip(Graphics2D g2, Rectangle strip, CategoryScale cs, float enter) {
        if (xbarStats == null || xbarStats.ranges.length == 0) return;
        LinearScale rvs = rScale();
        float a = 0.15f + 0.85f * enter; // 控制线同款淡入口径
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.clip(strip);
            g.setFont(theme().getFontCaption());
            FontMetrics fm = g.getFontMetrics();
            int gap = theme().getSpaceXs();
            int k = xbarStats.ranges.length;
            // 底部轴线（柱的落点基准；Wave3 ⑥ N13：轨道族派生墨 ≥3:1——borderLighter
            // 原值 1.16:1，轴线是柱高的读数基准；淡入 alpha 为入场瞬态）
            g.setColor(withAlpha(theme().getTrackBg(), a));
            g.drawLine(strip.x, strip.y + strip.height, strip.x + strip.width,
                    strip.y + strip.height);
            // 极差柱：每个子组带中心（无 MR 的「归属后点」偏移），随 enter 左→右揭示
            int bandPx = Math.max(1, strip.width / k);
            int barW = (int) Math.min(MR_BAR_MAX_W, bandPx * MR_BAR_BAND_RATIO);
            int bottom = strip.y + strip.height;
            Graphics2D gb = (Graphics2D) g.create();
            try {
                gb.clip(new Rectangle(strip.x, strip.y, (int) (strip.width * enter),
                        strip.height));
                for (int i = 0; i < k; i++) {
                    int cx = (int) Math.round(strip.x + cs.bandCenter(i) * strip.width);
                    int top = plotY(rvs, strip, xbarStats.ranges[i]);
                    if (top >= bottom) continue;
                    boolean bad = i < rMarks.length && rMarks[i];
                    boolean hot = hoverCategory == i && hoverSeries == STRIP_HOVER_SERIES;
                    gb.setColor(bad ? dangerInk()
                            : hot ? theme().hoverSurface(primaryInk()) : primaryInk());
                    gb.fillRect(cx - barW / 2, top, barW, bottom - top);
                }
            } finally {
                gb.dispose();
            }
            // R UCL / R LCL 虚线 + 标签（LCL 仅 n≥7 有效；标签贴顶上放冲突时下放——MR 同款）
            g.setColor(withAlpha(dangerInk(), a));
            g.setStroke(CONTROL_DASH);
            int uy = plotY(rvs, strip, xbarStats.rUCL);
            g.drawLine(strip.x, uy, strip.x + strip.width, uy);
            g.setColor(withAlpha(axisTextColor(theme()), a));
            g.drawString("R UCL", strip.x + strip.width - fm.stringWidth("R UCL"),
                    stripLabelY(fm, strip, uy, gap));
            if (xbarStats.rLCL > 0) {
                g.setColor(withAlpha(dangerInk(), a));
                g.setStroke(CONTROL_DASH);
                int ly = plotY(rvs, strip, xbarStats.rLCL);
                g.drawLine(strip.x, ly, strip.x + strip.width, ly);
                g.setColor(withAlpha(axisTextColor(theme()), a));
                g.drawString("R LCL", strip.x + strip.width - fm.stringWidth("R LCL"),
                        stripLabelY(fm, strip, ly, gap));
            }
            // 副图右上 "R" 标注
            g.setColor(withAlpha(axisTextColor(theme()), a));
            String r = "R";
            g.drawString(r, strip.x + strip.width - fm.stringWidth(r),
                    strip.y + gap + fm.getAscent());
        } finally {
            g.dispose();
        }
    }

    /** 副图限值线标签 y（线上方一格；贴顶与角标带重叠时改画线下方——MR UCL 标签同款口径）。 */
    private int stripLabelY(FontMetrics fm, Rectangle strip, int lineY, int gap) {
        int labelAboveY = lineY - gap - fm.getDescent();
        boolean above = labelAboveY - fm.getAscent()
                >= strip.y + gap + fm.getAscent() + gap; // 不与副图右上标注带重叠
        return above ? labelAboveY : lineY + fm.getAscent() + gap;
    }

    /** 三控制线：CL 实线 + UCL/LCL 虚线（1px danger 派生墨）+ 线旁右对齐小标签。 */
    private void paintControlLines(Graphics2D g2, Rectangle plot, LinearScale vs, float enterP) {
        if (limits == null) return;
        float a = 0.15f + 0.85f * Math.max(0f, Math.min(1f, enterP)); // 参考线同款淡入口径
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.clip(plot);
            FontMetrics fm = g.getFontMetrics(theme().getFontCaption());
            String[] names = {"UCL", "CL", "LCL"};
            double[] vals = {limits[1], limits[0], limits[2]};
            for (int i = 0; i < 3; i++) {
                int y = plotY(vs, plot, vals[i]);
                if (y < plot.y || y > plot.y + plot.height) continue; // 域外防御（域应已折入）
                g.setColor(withAlpha(dangerInk(), a)); // 每条线各自设色（标签会换色）
                boolean dashed = i != 1; // 仅 CL 实线
                g.setStroke(dashed ? CONTROL_DASH : CONTROL_SOLID);
                g.drawLine(plot.x, y, plot.x + plot.width, y);
                // 标签：caption 右对齐绘图区右缘、线上方一格间距（贴顶改画线下方）——
                // 与基类参考线标签同位惯例（textSecondary，AA 由主题 token 保证）
                int tw = fm.stringWidth(names[i]);
                g.setColor(withAlpha(theme().getTextSecondary(), a));
                boolean above = y - theme().getSpaceXs() - fm.getDescent() >= plot.y;
                int ty = above ? y - theme().getSpaceXs() - fm.getDescent()
                        : y + fm.getAscent() + theme().getSpaceXs();
                g.drawString(names[i], plot.x + plot.width - tw, ty);
            }
        } finally {
            g.dispose();
        }
    }

    /** 能力角标：设规格限时绘图区左上角 caption 文本（textPrimary）；未设不画。 */
    private void paintCapabilityBadge(Graphics2D g2, Rectangle plot) {
        String badge = getCapabilitySummary();
        if (badge.isEmpty()) return;
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(theme().getTextPrimary());
        g2.drawString(badge, plot.x + theme().getSpaceXs(),
                plot.y + theme().getSpaceXs() + fm.getAscent());
    }

    /** 序列折线：全有限单系列，无 NaN 断段（setSamples 已校验）——单段 Path2D 直线。 */
    private void paintSeriesLine(Graphics2D g2, Rectangle plot, CategoryScale cs, LinearScale vs) {
        List<double[]> ps = paintSeries(); // 经基类 tween 插值（数据变更平滑过渡）
        if (ps.isEmpty() || series == null) return;
        double[] arr = ps.get(0);
        Path2D.Float path = new Path2D.Float();
        boolean started = false;
        for (int i = 0; i < arr.length && i < cs.getCount(); i++) {
            double x = plot.x + cs.bandCenter(i) * plot.width;
            double y = plotY(vs, plot, arr[i]);
            if (!started) {
                path.moveTo(x, y);
                started = true;
            } else {
                path.lineTo(x, y);
            }
        }
        if (!started) return;
        g2.setColor(effectiveColor(series));
        g2.setStroke(SERIES_STROKE);
        g2.draw(path);
    }

    /**
     * 判异点常显标红：danger 派生墨实心圆 r≈4（圆心=带中心×plotY）。序列源 =
     * {@link #plotted}（子组模式 = 子组均值，索引 = 子组号——X̄ 违规与 R 超限违规
     * 联合口径都在主图 X̄ 点位标红）。
     */
    private void paintViolationDots(Graphics2D g2, Rectangle plot, CategoryScale cs, LinearScale vs) {
        double[] vals = plotted();
        g2.setColor(dangerInk());
        for (int idx : violations) {
            if (idx >= vals.length) continue; // 陈旧索引防御
            int cx = (int) Math.round(plot.x + cs.bandCenter(idx) * plot.width);
            int cy = plotY(vs, plot, vals[idx]);
            g2.fillOval(cx - DOT_R, cy - DOT_R, DOT_R * 2, DOT_R * 2);
        }
    }

    /** hover 小圆（AstLineChart 惯例：fillBlank 外圈 + 系列色内圈）——仅主图 hover
     * （series==0）；副图柱 hover（哨兵 series——MR 柱/R 柱）不画主图小圆，
     * 副图以柱提亮反馈。 */
    private void paintHoverMarker(Graphics2D g2, Rectangle plot, CategoryScale cs, LinearScale vs) {
        double[] vals = plotted();
        if (hoverCategory < 0 || hoverCategory >= vals.length || series == null
                || hoverSeries != 0) return;
        int mx = (int) Math.round(plot.x + cs.bandCenter(hoverCategory) * plot.width);
        int my = plotY(vs, plot, vals[hoverCategory]);
        g2.setColor(theme().getFillBlank());
        g2.fillOval(mx - 4, my - 4, 8, 8);
        g2.setColor(effectiveColor(series));
        g2.fillOval(mx - 3, my - 3, 6, 6);
    }

    private static Color withAlpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(Math.max(0f, Math.min(1f, a)) * 255f));
    }

    /** 定长小数格式（HALF_UP 去科学计数；BigDecimal 免默认地区小数点差异）。 */
    private static String fmt(double x, int scale) {
        return new java.math.BigDecimal(x).setScale(scale, java.math.RoundingMode.HALF_UP)
                .toPlainString();
    }

    // ==================== hover ====================

    /**
     * 悬停定位：主图区（联图模式限定主图矩形）内最近样本点 12px 命中，子组模式命中
     * X̄ 均值点；联图模式下移动极差/极差副图另行命中（同一 mouseMoved 事件内分流）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述（值/均值 + 控制限参考）；样本不足/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        if (samples == null || samples.length < 2) return null;
        double[] vals = plotted();
        // 主图命中：联图模式限定主图区（MR/R 副图命中走下方副图 hover 分支）
        Rectangle plot = isSubgroup() && xrMainPlot != null ? xrMainPlot
                : showMr && mrMainPlot != null ? mrMainPlot : lastPlotRect();
        if (plot != null && plot.contains(px, py)) {
            CategoryScale cs = new CategoryScale(vals.length);
            double[] dm = domain();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 与 paintPlot 同源像素口径
            // 最近样本点 12px 内命中（AstLineChart 口径；子组模式命中 X̄ 均值点）
            int hit = -1;
            double best = 12;
            for (int i = 0; i < vals.length; i++) {
                double dx = px - (plot.x + cs.bandCenter(i) * plot.width);
                double dy = py - plotY(vs, plot, vals[i]);
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist < best) {
                    best = dist;
                    hit = i;
                }
            }
            if (hit >= 0) {
                List<TipRow> rows = new ArrayList<TipRow>();
                // tooltip 展示原始数据值：0.001 步长至多 3 位小数去尾零（AstLineChart 同口径）
                rows.add(new TipRow(effectiveColor(series), AstMessages.get(
                        isSubgroup() ? "spc.xbar.mean" : "controlchart.value"),
                        LinearScale.formatTick(vals[hit], 0.001d)));
                if (isSubgroup()) {
                    // X̄ 点限值行（X̄-R 兑现）：X̄ 上/下限（danger 派生墨点，与控制线同色）
                    rows.add(new TipRow(dangerInk(), AstMessages.get("spc.xbar.ucl"),
                            LinearScale.formatTick(xbarStats.xbarUCL, 0.001d)));
                    rows.add(new TipRow(dangerInk(), AstMessages.get("spc.xbar.lcl"),
                            LinearScale.formatTick(xbarStats.xbarLCL, 0.001d)));
                }
                String label = violatedRuleLabel(hit);
                boolean bad = !label.isEmpty();
                rows.add(new TipRow(bad ? dangerInk() : theme().getTextSecondary(),
                        AstMessages.get("controlchart.rule"),
                        bad ? AstMessages.getFmt("controlchart.violation", label)
                            : AstMessages.get("controlchart.normal")));
                // tipTitle=样本号（I）/ 子组号（X̄-R）
                return new HoverInfo(hit, 0, String.valueOf(hit + 1), rows);
            }
        }
        // MR 副图柱 hover（SPC V2 兑现）：showMr 时最近柱带命中（半带宽界限——首类目无柱
        // 的带域不命中），tooltip 三行：移动极差 / MR 上限 / 判异（文案键对齐主图 hover 风格，
        // 判异行复用 controlchart.*）。与主图 hover 经基类 onMoved (category,series) 互斥共享。
        if (showMr && mrStripPlot != null && mrStripPlot.contains(px, py)
                && mrRanges != null && mrRanges.length > 0 && mrLim != null) {
            return locateMrHover(px);
        }
        // R 副图柱 hover（X̄-R 兑现）：子组模式最近柱带命中（每个子组带中心皆有柱），
        // tooltip：极差 / R 上限（/ R 下限，仅 n≥7）/ 判异。与主图 hover 经基类
        // onMoved (category,series) 互斥共享（哨兵 series 同 MR 管线）。
        if (isSubgroup() && xrStripPlot != null && xrStripPlot.contains(px, py) && xbarStats != null
                && xbarStats.ranges.length > 0) {
            return locateRHover(px);
        }
        return null;
    }

    /**
     * MR 副图柱命中（SPC V2 兑现）：类目 k∈[1,n) 的柱带内取最近带中心（|px−中心| ≤ 半带宽，
     * 同距取小号——首类目无柱带域不命中，MR_i 归属类目 i+1 绘制同口径）。tooltip 三行：
     * 移动极差（primary 派生墨点）/ MR 上限（danger 派生墨点，与 UCL 虚线同色）/
     * 判异（MR-UCL 归因或 正常）；tipTitle = 归属类目号（与主图样本号同式 k+1）；
     * series = {@link #STRIP_HOVER_SERIES} 哨兵（不画主图小圆）。σ̂=0 平线：值/上限均 0、
     * 判异行 正常（MR 判异降级跳过的呈现面）。
     */
    private HoverInfo locateMrHover(int px) {
        CategoryScale cs = new CategoryScale(samples.length);
        double halfBand = mrStripPlot.width / (double) samples.length / 2d;
        int hit = -1;
        double best = Double.MAX_VALUE;
        for (int k = 1; k < samples.length; k++) { // 首类目无柱（mrRanges[i] 绘于类目 i+1）
            double dx = Math.abs(px - (mrStripPlot.x + cs.bandCenter(k) * mrStripPlot.width));
            if (dx <= halfBand && dx < best) {
                best = dx;
                hit = k;
            }
        }
        if (hit < 0) return null;
        boolean bad = hit < mrMarks.length && mrMarks[hit];
        List<TipRow> rows = new ArrayList<TipRow>();
        rows.add(new TipRow(primaryInk(), AstMessages.get("spc.mr.value"),
                LinearScale.formatTick(mrRanges[hit - 1], 0.001d)));
        rows.add(new TipRow(dangerInk(), AstMessages.get("spc.mr.ucl"),
                LinearScale.formatTick(mrLim[1], 0.001d)));
        rows.add(new TipRow(bad ? dangerInk() : theme().getTextSecondary(),
                AstMessages.get("controlchart.rule"),
                bad ? AstMessages.getFmt("controlchart.violation", MR_RULE_ID)
                    : AstMessages.get("controlchart.normal")));
        return new HoverInfo(hit, STRIP_HOVER_SERIES, String.valueOf(hit + 1), rows);
    }

    /**
     * R 副图柱命中（X̄-R 兑现）：子组 k∈[0,k) 带内取最近带中心（|px−中心| ≤ 半带宽，
     * 同距取小号——每个子组带中心皆有柱，无 MR 的首类目偏移）。tooltip 行：极差
     * （primary 派生墨点）/ R 上限（danger 派生墨点，与 UCL 虚线同色）/ R 下限
     * （仅 n≥7 即 D3&gt;0 时给出）/ 判异（{@link #R_UCL_RULE_ID}/{@link #R_LCL_RULE_ID}
     * 归因或 正常）；tipTitle = 子组号（与主图 X̄ 点同式 hit+1）；
     * series = {@link #STRIP_HOVER_SERIES} 哨兵（不画主图小圆，柱提亮反馈）。
     * σ=0（R̄=0）平线：值/上限均 0、判异行 正常（R 判异降级跳过的呈现面）。
     */
    private HoverInfo locateRHover(int px) {
        int k = xbarStats.ranges.length;
        CategoryScale cs = new CategoryScale(k);
        double halfBand = xrStripPlot.width / (double) k / 2d;
        int hit = -1;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < k; i++) {
            double dx = Math.abs(px - (xrStripPlot.x + cs.bandCenter(i) * xrStripPlot.width));
            if (dx <= halfBand && dx < best) {
                best = dx;
                hit = i;
            }
        }
        if (hit < 0) return null;
        boolean bad = hit < rMarks.length && rMarks[hit];
        String ruleId = bad
                ? (xbarStats.ranges[hit] > xbarStats.rUCL ? R_UCL_RULE_ID : R_LCL_RULE_ID)
                : null;
        List<TipRow> rows = new ArrayList<TipRow>();
        rows.add(new TipRow(primaryInk(), AstMessages.get("spc.xbar.range"),
                LinearScale.formatTick(xbarStats.ranges[hit], 0.001d)));
        rows.add(new TipRow(dangerInk(), AstMessages.get("spc.xbar.r-ucl"),
                LinearScale.formatTick(xbarStats.rUCL, 0.001d)));
        if (xbarStats.rLCL > 0) {
            rows.add(new TipRow(dangerInk(), AstMessages.get("spc.xbar.r-lcl"),
                    LinearScale.formatTick(xbarStats.rLCL, 0.001d)));
        }
        rows.add(new TipRow(bad ? dangerInk() : theme().getTextSecondary(),
                AstMessages.get("controlchart.rule"),
                bad ? AstMessages.getFmt("controlchart.violation", ruleId)
                    : AstMessages.get("controlchart.normal")));
        return new HoverInfo(hit, STRIP_HOVER_SERIES, String.valueOf(hit + 1), rows);
    }

    /**
     * 单点判异归因（悬停提示展示层辅助）：Nelson 部分经 SpcStatistics.violatedRulesAt
     * 单源判定（点属于某启用规则的违规 run 即标注该规则号，与「整段 run 全标」口径同源；
     * 原 sameSideRun/monotonicRun/alternateRun 显示层复刻已上收 SpcStatistics——Ruling-1；
     * 序列源 = {@link #plotted}——子组模式对子组均值序列归因，idx = 子组号），
     * 拼 "Nelson R1+R2" 式标签；内建超限规则衔接在 Nelson 段后——I+showMr 查 mrMarks
     * （标注 {@link #MR_RULE_ID}），子组模式查 rMarks（按超上/下限标注
     * {@link #R_UCL_RULE_ID}/{@link #R_LCL_RULE_ID}）；自定义规则部分查 customMarks
     * （点属于该规则返回的违规集即标注其 id），按登记序以 "+" 续接——如
     * "Nelson R1+MR-UCL+westgard-r4"、"R-UCL+rule-a"。无命中返回空串。
     * 零变异平线（σ=0，文档化合法输入）先行降级返回空串——与 recomputeViolations /
     * getCapabilitySummary 的消费方降级约定一致（statistics 层 sigma&gt;0 卫兵不归 hover 触发）。
     */
    private String violatedRuleLabel(int idx) {
        if (!(sigma > 0)) return ""; // 零变异降级（σ=0 判异恒空）；NaN（样本 <2）同式覆盖
        double[] seq = plotted();
        StringBuilder sb = new StringBuilder();
        List<SpcRule> hits = SpcStatistics.violatedRulesAt(seq, idx, limits[0], sigma, violationRules);
        if (!hits.isEmpty()) {
            sb.append("Nelson");
            for (int i = 0; i < hits.size(); i++) sb.append(i == 0 ? " " : "+").append(hits.get(i).name());
        }
        if (showMr && idx >= 0 && idx < mrMarks.length && mrMarks[idx]) {
            sb.append(sb.length() == 0 ? "" : "+").append(MR_RULE_ID);
        }
        if (idx >= 0 && idx < rMarks.length && rMarks[idx]) {
            sb.append(sb.length() == 0 ? "" : "+")
                    .append(xbarStats.ranges[idx] > xbarStats.rUCL ? R_UCL_RULE_ID : R_LCL_RULE_ID);
        }
        for (int ci = 0; ci < customRules.size() && ci < customMarks.size(); ci++) {
            boolean[] m = customMarks.get(ci);
            if (idx >= 0 && idx < m.length && m[idx]) {
                sb.append(sb.length() == 0 ? "" : "+").append(customRules.get(ci).id());
            }
        }
        return sb.toString();
    }

    // ==================== brush（V1 不启用） ====================

    /**
     * 非刷选消费方——框选命中恒为空列表。
     *
     * @param selection 选区矩形（组件坐标）
     * @return 空列表
     */
    @Override
    protected List<Integer> hitTestBrush(Rectangle selection) {
        return Collections.<Integer>emptyList();
    }

    /**
     * 非刷选消费方——坐标明细恒为空列表。
     *
     * @param indices 命中索引（本类型不会非空）
     * @return 空列表
     */
    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        return Collections.<double[]>emptyList();
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（先全量复验基类 {@code selfCheck}）：空数据安全与空态查询 API、控制限
     * 计算（I/X̄-R 两模式）、判异规则命中、规格限能力摘要与像素渲染等契约（禁动画
     * 确定性断言）。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // 基类行为全量复验

        // 注：禁用动画后再 setSamples（AstLineChart T5 同款教训）——离屏渲染时 enter 已到 1
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstControlChart chart = new AstControlChart();
            chart.setSize(480, 320);

            // ⓪ 空数据安全 + 空态查询 API
            assert chart.getControlLimits() == null : "无样本时控制限应为 null";
            assert chart.getViolations().isEmpty() : "无样本时判异应为空";
            assert chart.getCapabilitySummary().isEmpty() : "未设规格限摘要应为空串";
            assert chart.getCustomRuleIds().isEmpty() : "未登记时自定义规则 id 应为空列表";
            render(chart); // 不抛异常即通过

            // ⓪b setSamples finite 校验（IAE 消息同 SpcStatistics 口径）
            boolean threw = false;
            try {
                chart.setSamples(new double[]{1, Double.NaN, 3});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("values must be finite");
            }
            assert threw : "NaN 样本应抛 IAE 且消息含 values must be finite";
            threw = false;
            try {
                chart.setSpecLimits(8, 14);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("usl must be > lsl");
            }
            assert threw : "usl<=lsl 应抛 IAE";

            // ① 主样本：20 点稳态 + 下标 9 一个 CL+4σ̂ 尖峰（四规则互不污染 → 判异恰 {9}）
            chart.setSamples(SAMPLES);
            double[] lim = SpcStatistics.imrLimits(SAMPLES);
            double[] got = chart.getControlLimits();
            assert got != null && got.length == 3 : "控制限三值";
            for (int i = 0; i < 3; i++) {
                assert Math.abs(got[i] - lim[i]) < 1e-12 : "控制限应与 SpcStatistics 一致";
            }
            assert chart.getViolations().equals(java.util.Arrays.asList(9))
                    : "判异应恰 {9}, got " + chart.getViolations();
            assert chart.getCapabilitySummary().isEmpty() : "未设规格限无角标文本";
            BufferedImage base = render(chart); // ⑶ 角标基线（未设规格限）
            Rectangle plot = chart.lastPlotRect();

            // ② 控制线/判异点像素探针共用坐标系：域对齐 nice 刻度（与 paintPlot 同源）
            CategoryScale cs = new CategoryScale(20);
            double[] dm = chart.domainForTest();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]);

            // ⑴ 三控制线墨迹在位：各自 y ±2 行带内红主导墨横贯（虚线 50% 占空 → 宽/3 下限；
            //    1px 线 AA 后 alpha 门失效，用红主导判定——AstLineChart countRefInk 同款纪律）
            assert countRedInkBand(base, vs, plot, lim[1]) >= plot.width / 3 : "UCL 墨迹横贯";
            assert countRedInkBand(base, vs, plot, lim[0]) >= plot.width / 2 : "CL 墨迹横贯";
            assert countRedInkBand(base, vs, plot, lim[2]) >= plot.width / 3 : "LCL 墨迹横贯";

            // ⑵ 判异红点：尖峰点 danger 墨实心圆在位；正常点（距 CL ≥15px）无红标
            Color ink = chart.dangerInk();
            int x9 = (int) Math.round(plot.x + cs.bandCenter(9) * plot.width);
            int y9 = chart.plotYForTest(vs, plot, SAMPLES[9]);
            assert hasColorNear(base, x9, y9, ink, DOT_R + 2) : "判异点应有 danger 墨圆";
            int x3 = (int) Math.round(plot.x + cs.bandCenter(3) * plot.width);
            int y3 = chart.plotYForTest(vs, plot, SAMPLES[3]);
            assert !hasRedNear(base, x3, y3, DOT_R + 2) : "正常点不应有红标";

            // ⑶ 角标：设规格限后左上角出现深色文本墨迹；清除后复原（基线对照防空通过）
            assert countDarkInRegion(base, plot) == 0 : "未设规格限时左上角应无文本墨迹";
            chart.setSpecLimits(106, 96); // 手算：σ̂=1.5864 Cp=1.05 Cpk=1.04
            assert "σ̂=1.5864 Cp=1.05 Cpk=1.04".equals(chart.getCapabilitySummary())
                    : "能力摘要格式, got " + chart.getCapabilitySummary();
            BufferedImage badged = render(chart);
            assert countDarkInRegion(badged, plot) > 0 : "设规格限后左上角应有角标墨迹";
            chart.clearSpecLimits();
            assert chart.getCapabilitySummary().isEmpty() : "清除规格限后摘要回空串";
            assert countDarkInRegion(render(chart), plot) == 0 : "清除后角标应消失";

            // ⑷ hover TipRow：首点值正确；违规点含 "Nelson R1"；正常点 "正常"
            int x0 = (int) Math.round(plot.x + cs.bandCenter(0) * plot.width);
            int y0 = chart.plotYForTest(vs, plot, SAMPLES[0]);
            HoverInfo h0 = chart.locateHover(x0, y0);
            assert h0 != null && h0.category == 0 : "首点应命中";
            assert h0.tipRows.get(0).value.equals(LinearScale.formatTick(SAMPLES[0], 0.001d))
                    : "tooltip 值应正确, got " + h0.tipRows.get(0).value;
            assert tipText(h0).contains(AstMessages.get("controlchart.normal")) : "正常点判异行应为 正常";
            HoverInfo h9 = chart.locateHover(x9, y9);
            assert h9 != null && h9.category == 9 : "尖峰点应命中";
            assert tipText(h9).contains("Nelson R1") : "违规点判异行应含 Nelson R1, got " + tipText(h9);
            assert chart.locateHover(-1, -1) == null : "绘图区外不命中";

            // ⑸ 对比度：角标 textPrimary vs fillBlank ≥4.5（文本 AA）、判异点墨 vs row 底
            //    （fillBlank）≥3:1（非文本）——明暗双主题
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                    assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " 能力角标文字", 4.5f);
                    assertContrast(chart.dangerInk(), t.getFillBlank(), tn + " 判异点墨", 3.0f);
                    assertContrast(chart.primaryInk(), t.getFillBlank(), tn + " MR 柱墨", 3.0f);
                    // Wave3 ⑥ N13：MR/R 副图底部轴线（读数基准）派生墨 ≥3:1（1.4.11）
                    assertContrast(t.getTrackBg(), t.getFillBlank(),
                            tn + " 副图底部轴线 on 图表面 (1.4.11)", 3.0f);
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
            assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

            // ⑹ 值域并入：UCL/LCL 均在数据极值之外时控制线仍可见（线 y 在绘图区内）
            AstControlChart chart2 = new AstControlChart();
            chart2.setSize(480, 320);
            chart2.setSamples(GENTLE);
            double[] lim2 = chart2.getControlLimits();
            assert lim2[1] > 12 : "GENTLE 的 UCL 应高于数据极值 12";
            BufferedImage img2 = render(chart2);
            Rectangle plot2 = chart2.lastPlotRect();
            double[] dm2 = chart2.domainForTest();
            assert dm2[1] >= lim2[1] : "值域应并入 UCL";
            assert dm2[0] <= lim2[2] : "值域应并入 LCL";
            LinearScale vs2 = tickAlignedScale(dm2[0], dm2[1]);
            for (int i = 0; i < 3; i++) {
                int cy = chart2.plotYForTest(vs2, plot2, lim2[i]);
                assert cy >= plot2.y && cy <= plot2.y + plot2.height
                        : "控制线 y 应在绘图区内, line " + i + " y=" + cy;
            }
            assert countRedInkBand(img2, vs2, plot2, lim2[1]) > 0 : "UCL 高于数据仍应有墨迹";

            // ⑦ 零变异（平线）：全有限 n≥2 的合法输入（传感器平线/停线）——不得抛未文档化
            //    IAE；判异降级为空（无变异无从判异）、控制限塌缩 {CL,CL,CL}、能力摘要空串、
            //    渲染不抛（I 图退化为 CL 处平线，绘图自然呈现）
            AstControlChart flat = new AstControlChart();
            flat.setSize(480, 320);
            flat.setSamples(new double[]{5, 5, 5, 5, 5});
            double[] flim = flat.getControlLimits();
            assert flim != null && flim[0] == 5 && flim[1] == 5 && flim[2] == 5
                    : "零变异控制限应塌缩为 {CL,CL,CL}, got " + java.util.Arrays.toString(flim);
            assert flat.getViolations().isEmpty() : "零变异判异应为空";
            assert flat.getCapabilitySummary().isEmpty() : "零变异能力摘要应为空串（能力无定义）";
            flat.setSpecLimits(6, 4);
            assert flat.getCapabilitySummary().isEmpty() : "零变异 + 规格限仍应空串";
            render(flat); // 平线渲染不抛异常

            // 平线 hover（审查 Fix Round 1 判据）：归因入口同样先行降级——不得把
            // SpcStatistics 的 sigma>0 卫兵 IAE 泄漏到 hover（旧实现纯算术不抛，
            // 零变异为文档化合法输入），判异行应为"正常"
            Rectangle fplot = flat.lastPlotRect();
            CategoryScale fcs = new CategoryScale(5);
            double[] fdm = flat.domainForTest();
            LinearScale fvs = tickAlignedScale(fdm[0], fdm[1]);
            int fx = (int) Math.round(fplot.x + fcs.bandCenter(2) * fplot.width);
            int fy = flat.plotYForTest(fvs, fplot, 5);
            HoverInfo fh = flat.locateHover(fx, fy);
            assert fh != null && fh.category == 2 : "平线点应命中 hover";
            assert tipText(fh).contains(AstMessages.get("controlchart.normal")) : "平线 hover 判异行应为 正常, got " + tipText(fh);

            // 用户参考线与组件控制线互不干扰：addReferenceLine 正常并入域（组件线不占该 API）
            double dmaxBefore = chart.domainForTest()[1];
            chart.addReferenceLine(dmaxBefore + 500d, "SPEC");
            assert chart.domainForTest()[1] >= dmaxBefore + 500d : "用户参考线应并入值域";
            render(chart);
            chart.clearReferenceLines();
            assert chart.domainForTest()[1] == dmaxBefore : "清空参考线后域复原";

            // ⑧ I-MR 联图（showMr，SPC V2 spec §2.2 / Ruling-1·2）：默认关闭与基线逐像素
            //    一致；开启后副图柱/UCL 线/"MR" 标注在位（首类目无柱、MR_i 归属类目 i+1），
            //    主图判异点/hover/角标照常且 hover 限定主图区；零变异 UCL=0 线贴副图底
            assert !chart.isShowMr() : "showMr 默认应为 false";
            BufferedImage baseA = render(chart);
            chart.setShowMr(true);
            BufferedImage mrOn = render(chart);
            chart.setShowMr(false);
            assert samePixels(baseA, render(chart))
                    : "showMr=false 渲染应与基线逐像素一致（toggle 往返）";
            AstControlChart plain = new AstControlChart(); // 从未开启对照实例
            plain.setSize(480, 320);
            plain.setSamples(SAMPLES);
            assert !plain.isShowMr() : "新实例 showMr 默认应为 false";
            assert samePixels(baseA, render(plain)) : "showMr=false 应与从未开启实例逐像素一致";
            chart.setShowMr(true);
            mrOn = render(chart);
            Rectangle mainR = chart.mrMainPlot;
            Rectangle strip = chart.mrStripPlot;
            assert mainR != null && strip != null : "showMr=true 绘制后应有主/副图矩形";
            assert mainR.x == plot.x && mainR.width == plot.width
                    && strip.x == plot.x && strip.width == plot.width : "主/副图应共享 x 映射";
            assert mainR.height == (int) Math.round(plot.height * 0.70)
                    : "主图高应 = 原绘图区高 ×0.70";
            assert strip.y == mainR.y + mainR.height + theme().getSpaceSm()
                    && strip.y + strip.height == plot.y + plot.height
                    : "副图应在 spaceSm 间隙后占据余下区域至绘图区底";
            // 副图内容：UCL 虚线横贯（danger 墨）、首类目无柱、类目 2 柱在位且柱顶=mr[1]、
            // 右上 "MR" 标注墨迹
            double[] mlim = SpcStatistics.mrLimits(SAMPLES);
            assert countRedInkBand(mrOn, chart.mrScale(), strip, mlim[1]) >= strip.width / 3
                    : "MR UCL 虚线墨迹应横贯副图";
            int cx0 = (int) Math.round(strip.x + cs.bandCenter(0) * strip.width);
            assert !hasColorNear(mrOn, cx0, strip.y + strip.height - 3, chart.primaryInk(), 4)
                    : "首类目位不应有 MR 柱墨（Ruling-1：首柱无）";
            double[] mrArr = SpcStatistics.movingRanges(SAMPLES);
            int cx2 = (int) Math.round(strip.x + cs.bandCenter(2) * strip.width);
            assert hasColorNear(mrOn, cx2, strip.y + strip.height - 3, chart.primaryInk(), 4)
                    : "类目 2 中心应有 MR 柱墨（MR_1=|101−100|=1 归属后点）";
            assert hasColorNear(mrOn, cx2, chart.plotYForTest(chart.mrScale(), strip, mrArr[1]),
                    chart.primaryInk(), 3) : "MR 柱顶应对应 mr[1] 值高度";
            FontMetrics capFm = chart.getFontMetrics(theme().getFontCaption());
            int mrTw = capFm.stringWidth("MR");
            assert countColorInRegion(mrOn, new Rectangle(strip.x + strip.width - mrTw - 2,
                    strip.y, mrTw + 4, theme().getSpaceXs() + capFm.getHeight()),
                    axisTextColor(theme())) > 0 : "副图右上应有 MR 标注墨迹";
            // 主图能力照常（Ruling-2b）：判异点/hover 在主图区原位；能力角标照常（主图左上）。
            // MR 副图 hover（V2 兑现）：类目 9 柱位命中 MR hover（哨兵 series 非 0 → 不画主图
            // 小圆，与主图 hover 经 onMoved 的 (category,series) 变更检测互斥共享同一管线）；
            // 首类目（无柱，MR_i 归属类目 i+1）带域内不命中。
            int x9m = (int) Math.round(mainR.x + cs.bandCenter(9) * mainR.width);
            int y9m = chart.plotYForTest(vs, mainR, SAMPLES[9]);
            assert hasColorNear(mrOn, x9m, y9m, ink, DOT_R + 2) : "showMr 下判异点应照常在主图区";
            HoverInfo hm = chart.locateHover(x9m, y9m);
            assert hm != null && hm.category == 9 : "showMr 下 hover 应照常命中尖峰点";
            HoverInfo mh9 = chart.locateHover(x9m, strip.y + strip.height / 2);
            assert mh9 != null && mh9.category == 9 && mh9.series != 0
                    : "副图类目 9 柱位应命中 MR hover（哨兵 series 非 0）";
            assert tipText(mh9).contains(AstMessages.getFmt("controlchart.violation", "MR-UCL"))
                    : "SAMPLES 的类目 9 MR=9 > UCL≈5.85，柱 9 hover 判异行应含 MR-UCL, got " + tipText(mh9);
            int cx0b = (int) Math.round(strip.x + cs.bandCenter(0) * strip.width);
            assert chart.locateHover(cx0b, strip.y + strip.height / 2) == null
                    : "首类目（无柱）带域内不应命中 MR hover";
            chart.setSpecLimits(106, 96);
            assert countDarkInRegion(render(chart), mainR) > 0
                    : "showMr 下能力角标应照常（主图左上）";
            chart.clearSpecLimits();
            // 零变异 + showMr：MR 全 0、UCL=0 线贴副图底，渲染不抛且有墨
            flat.setShowMr(true);
            assert countRedInkBand(render(flat), flat.mrScale(), flat.mrStripPlot, 0d) > 0
                    : "零变异 MR UCL=0 线应贴副图底有墨";
            chart.setShowMr(false); // 复位默认，收尾块与基线一致

            // brush V1 不启用：空实现
            assert chart.hitTestBrush(new Rectangle(0, 0, 10, 10)).isEmpty() : "brush 命中应为空";
            assert chart.brushPoints(java.util.Arrays.asList(0)).isEmpty() : "brush 点应为空";

            // ⑨ 判异规则集（SPC V2 spec §2.2）：默认全四；仅 R1 → 越限点仍标红、R2 内部点
            //    不标红；hover 归因只含启用规则；IAE（null/空集/含 null）；快照与不可变语义。
            //    样本 RULE_MIX：idx0-8 = 1（CL 下方同侧恰 9 点成 R2 run）、idx9 = 8（R1 尖峰）、
            //    idx10-11 = 1。手算：CL=19/12≈1.5833、σ̂=(14/11)/1.128≈1.1282、3σ̂≈3.385
            //    → R1={9}、R2={0..8}、R3/R4 无（最长单调 2、最长交替 3）。
            AstControlChart chart9 = new AstControlChart();
            chart9.setSize(480, 320);
            assert chart9.getViolationRules().equals(EnumSet.allOf(SpcRule.class))
                    : "默认规则集应为全四, got " + chart9.getViolationRules();
            boolean threwUoe = false;
            try {
                chart9.getViolationRules().add(SpcRule.R2);
            } catch (UnsupportedOperationException e) {
                threwUoe = true;
            }
            assert threwUoe : "getViolationRules 应不可变";
            chart9.setSamples(RULE_MIX);
            assert chart9.getViolations().equals(java.util.Arrays.asList(0, 1, 2, 3, 4, 5, 6, 7, 8, 9))
                    : "默认全四判异 = R2 run 0..8 + R1 点 9, got " + chart9.getViolations();
            chart9.setViolationRules(EnumSet.of(SpcRule.R1));
            assert chart9.getViolations().equals(java.util.Arrays.asList(9))
                    : "仅 R1 判异应恰 {9}, got " + chart9.getViolations();
            BufferedImage img9 = render(chart9);
            Rectangle plot9 = chart9.lastPlotRect();
            CategoryScale cs9 = new CategoryScale(RULE_MIX.length);
            double[] dm9 = chart9.domainForTest();
            LinearScale vs9 = tickAlignedScale(dm9[0], dm9[1]);
            int x9b = (int) Math.round(plot9.x + cs9.bandCenter(9) * plot9.width);
            int y9b = chart9.plotYForTest(vs9, plot9, RULE_MIX[9]);
            assert hasColorNear(img9, x9b, y9b, chart9.dangerInk(), DOT_R + 2) : "仅 R1 时越限点仍应标红";
            int x3b = (int) Math.round(plot9.x + cs9.bandCenter(3) * plot9.width);
            int y3b = chart9.plotYForTest(vs9, plot9, RULE_MIX[3]);
            assert !hasRedNear(img9, x3b, y3b, DOT_R + 2) : "仅 R1 时 R2 内部点不应标红";
            HoverInfo h3b = chart9.locateHover(x3b, y3b);
            assert h3b != null && h3b.category == 3 : "R2 内部点应命中 hover";
            assert tipText(h3b).contains(AstMessages.get("controlchart.normal")) : "仅 R1 时 R2 内部点归因应为 正常, got " + tipText(h3b);
            HoverInfo h9b = chart9.locateHover(x9b, y9b);
            assert tipText(h9b).contains("Nelson R1") : "越限点归因应含 Nelson R1, got " + tipText(h9b);
            // 恢复全四：R2 内部点恢复标红且 hover 报 Nelson R2
            chart9.setViolationRules(EnumSet.allOf(SpcRule.class));
            assert chart9.getViolations().size() == 10 : "恢复全四判异应 0..9, got " + chart9.getViolations();
            assert tipText(chart9.locateHover(x3b, y3b)).contains("Nelson R2")
                    : "全四时 R2 内部点 hover 应报 Nelson R2";
            assert hasRedNear(render(chart9), x3b, y3b, DOT_R + 2) : "全四时 R2 内部点应标红";
            // 仅 R4：该数据无交替违规 → 判异空、越限点 hover 亦不报（归因只含启用规则）
            chart9.setViolationRules(EnumSet.of(SpcRule.R4));
            assert chart9.getViolations().isEmpty() : "仅 R4 无交替数据判异应为空";
            assert tipText(chart9.locateHover(x9b, y9b)).contains(AstMessages.get("controlchart.normal"))
                    : "仅 R4 时越限点 hover 应为 正常（R1 未启用）";
            // 快照语义：外部集合后续变异不影响已设规则集
            java.util.List<SpcRule> mutRules = new java.util.ArrayList<SpcRule>(
                    EnumSet.of(SpcRule.R1, SpcRule.R4));
            chart9.setViolationRules(mutRules);
            mutRules.clear();
            assert chart9.getViolationRules().size() == 2 : "规则集应为设置时快照（外部变异不影响）";
            // IAE 全套（消息附值口径，与 SpcStatistics 规则集校验一致）
            threw = false;
            try {
                chart9.setViolationRules(null);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("rules must not be null");
            }
            assert threw : "null 规则集应抛 IAE 且消息含 rules must not be null";
            threw = false;
            try {
                chart9.setViolationRules(new java.util.ArrayList<SpcRule>());
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("rules must not be empty");
            }
            assert threw : "空规则集应抛 IAE 且消息含 rules must not be empty";
            threw = false;
            try {
                chart9.setViolationRules(java.util.Arrays.asList(SpcRule.R1, (SpcRule) null));
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("rules must not contain null");
            }
            assert threw : "含 null 规则应抛 IAE 且消息含 rules must not contain null";

            // ⑩ 自定义判异规则（SPC V2+ 并行批 B 设计 §4-1/2/5）：与 Nelson 并行判定，
            //    违规并集标红 + hover 归因含自定义 id；登记先于数据亦合法；IAE 全套 +
            //    getCustomRuleIds 不可变快照。样本复用 RULE_MIX（CL≈1.5833、3σ̂≈3.385、
            //    仅 R1 判异 = {9}；idx3 为 R2 内部点、idx5 默认 Nelson 下"正常"）。
            AstControlChart chart10 = new AstControlChart();
            chart10.setSize(480, 320);
            chart10.addCustomRule(fixedRule("westgard-r45", null, 5)); // 登记先于 setSamples（合法次序）
            assert chart10.getCustomRuleIds().equals(java.util.Arrays.asList("westgard-r45"))
                    : "登记序 id 快照, got " + chart10.getCustomRuleIds();
            assert chart10.getViolations().isEmpty() : "未设样本时判异应为空（自定义规则待数据）";
            chart10.setSamples(RULE_MIX);
            chart10.setViolationRules(EnumSet.of(SpcRule.R1)); // §4-2：仅 R1 + 自定义叠加
            assert chart10.getViolations().equals(java.util.Arrays.asList(5, 9))
                    : "并集判异应 {5,9}（自定义 5 ∪ R1 的 9）, got " + chart10.getViolations();
            BufferedImage img10 = render(chart10);
            Rectangle plot10 = chart10.lastPlotRect();
            CategoryScale cs10 = new CategoryScale(RULE_MIX.length);
            double[] dm10 = chart10.domainForTest();
            LinearScale vs10 = tickAlignedScale(dm10[0], dm10[1]);
            int x5c = (int) Math.round(plot10.x + cs10.bandCenter(5) * plot10.width);
            int y5c = chart10.plotYForTest(vs10, plot10, RULE_MIX[5]);
            assert hasColorNear(img10, x5c, y5c, chart10.dangerInk(), DOT_R + 2)
                    : "自定义违规点应标红（danger 墨圆）";
            int x3c = (int) Math.round(plot10.x + cs10.bandCenter(3) * plot10.width);
            int y3c = chart10.plotYForTest(vs10, plot10, RULE_MIX[3]);
            assert !hasRedNear(img10, x3c, y3c, DOT_R + 2)
                    : "仅 R1 + 自定义时 R2 内部点不应标红（§4-2 叠加口径）";
            HoverInfo h5c = chart10.locateHover(x5c, y5c);
            assert h5c != null && h5c.category == 5 : "自定义违规点应命中 hover";
            assert tipText(h5c).contains(AstMessages.getFmt("controlchart.violation", "westgard-r45"))
                    : "自定义违规点归因应含 id, got " + tipText(h5c);
            assert !tipText(h5c).contains("Nelson") : "idx5 非启用 Nelson 违规，归因不应含 Nelson";
            int x9c = (int) Math.round(plot10.x + cs10.bandCenter(9) * plot10.width);
            int y9c = chart10.plotYForTest(vs10, plot10, RULE_MIX[9]);
            HoverInfo h9c = chart10.locateHover(x9c, y9c);
            assert tipText(h9c).contains("Nelson R1") && !tipText(h9c).contains("westgard")
                    : "越限点归因应仅 Nelson R1, got " + tipText(h9c);
            HoverInfo h3c = chart10.locateHover(x3c, y3c);
            assert tipText(h3c).contains(AstMessages.get("controlchart.normal")) : "正常点归因应为 正常, got " + tipText(h3c);
            // IAE 全套（§4-5，消息附值口径）
            boolean threwCr = false;
            try {
                chart10.addCustomRule(null);
            } catch (IllegalArgumentException e) {
                threwCr = e.getMessage() != null && e.getMessage().contains("custom rule must not be null");
            }
            assert threwCr : "null 自定义规则应抛 IAE 且消息含 custom rule must not be null";
            threwCr = false;
            try {
                chart10.addCustomRule(fixedRule(null, null, 0));
            } catch (IllegalArgumentException e) {
                threwCr = e.getMessage() != null
                        && e.getMessage().contains("custom rule id must not be null or blank");
            }
            assert threwCr : "null id 应抛 IAE 且消息含 custom rule id must not be null or blank";
            threwCr = false;
            try {
                chart10.addCustomRule(fixedRule("   ", null, 0));
            } catch (IllegalArgumentException e) {
                threwCr = e.getMessage() != null
                        && e.getMessage().contains("custom rule id must not be null or blank")
                        && e.getMessage().contains("id=   ");
            }
            assert threwCr : "空白 id 应抛 IAE 且消息附原值";
            threwCr = false;
            try {
                chart10.addCustomRule(fixedRule("westgard-r45", null, 7));
            } catch (IllegalArgumentException e) {
                threwCr = e.getMessage() != null
                        && e.getMessage().contains("duplicate custom rule id: id=westgard-r45");
            }
            assert threwCr : "重复 id 应抛 IAE 且消息附 id";
            assert chart10.getCustomRuleIds().size() == 1 : "IAE 失败登记不得改变登记表";
            // getCustomRuleIds 不可变 + 快照语义
            boolean threwUoe2 = false;
            try {
                chart10.getCustomRuleIds().add("x");
            } catch (UnsupportedOperationException e) {
                threwUoe2 = true;
            }
            assert threwUoe2 : "getCustomRuleIds 应不可变";
            java.util.List<String> snapIds = chart10.getCustomRuleIds();
            chart10.addCustomRule(fixedRule("second", null, 7));
            assert snapIds.size() == 1 : "快照不应被后续登记影响";
            assert chart10.getCustomRuleIds().equals(java.util.Arrays.asList("westgard-r45", "second"))
                    : "登记序快照, got " + chart10.getCustomRuleIds();
            assert chart10.getViolations().equals(java.util.Arrays.asList(5, 7, 9))
                    : "second(7) 登记后判异应 {5,7,9}, got " + chart10.getViolations();

            // ⑩b 多自定义规则登记序归因 + 注销（设计 §4-3）：共享点归因按登记序 "+" 拼接；
            //    removeCustomRule 后该规则标注消失、归因同步消退，全部注销回 Nelson 口径。
            //    chart11：RULE_MIX + 仅 R3（该数据无单调违规 → Nelson 判异空），rule-a={5,6}、
            //    rule-b={6,7} → 并集 {5,6,7}，共享点 6 归因 "rule-a+rule-b"。
            AstControlChart chart11 = new AstControlChart();
            chart11.setSize(480, 320);
            chart11.setSamples(RULE_MIX);
            chart11.setViolationRules(EnumSet.of(SpcRule.R3));
            assert chart11.getViolations().isEmpty() : "仅 R3 时 RULE_MIX 判异应为空";
            chart11.addCustomRule(fixedRule("rule-a", null, 5, 6));
            chart11.addCustomRule(fixedRule("rule-b", null, 6, 7));
            assert chart11.getCustomRuleIds().equals(java.util.Arrays.asList("rule-a", "rule-b"))
                    : "登记序应为 rule-a、rule-b, got " + chart11.getCustomRuleIds();
            assert chart11.getViolations().equals(java.util.Arrays.asList(5, 6, 7))
                    : "两自定义规则并集应 {5,6,7}, got " + chart11.getViolations();
            render(chart11); // 先渲染（lastPlotRect 为绘制产物）
            Rectangle plot11 = chart11.lastPlotRect();
            CategoryScale cs11 = new CategoryScale(RULE_MIX.length);
            double[] dm11 = chart11.domainForTest();
            LinearScale vs11 = tickAlignedScale(dm11[0], dm11[1]);
            int x6d = (int) Math.round(plot11.x + cs11.bandCenter(6) * plot11.width);
            int y6d = chart11.plotYForTest(vs11, plot11, RULE_MIX[6]);
            HoverInfo h6d = chart11.locateHover(x6d, y6d);
            assert h6d != null && h6d.category == 6 : "共享点应命中 hover";
            assert tipText(h6d).contains(AstMessages.getFmt("controlchart.violation", "rule-a+rule-b"))
                    : "共享点归因应按登记序 rule-a+rule-b, got " + tipText(h6d);
            int x5d = (int) Math.round(plot11.x + cs11.bandCenter(5) * plot11.width);
            int y5d = chart11.plotYForTest(vs11, plot11, RULE_MIX[5]);
            HoverInfo h5d = chart11.locateHover(x5d, y5d);
            assert tipText(h5d).contains(AstMessages.getFmt("controlchart.violation", "rule-a")) && !tipText(h5d).contains("rule-b")
                    : "仅 rule-a 点归因不应混入 rule-b, got " + tipText(h5d);
            int x7d = (int) Math.round(plot11.x + cs11.bandCenter(7) * plot11.width);
            int y7d = chart11.plotYForTest(vs11, plot11, RULE_MIX[7]);
            HoverInfo h7d = chart11.locateHover(x7d, y7d);
            assert tipText(h7d).contains(AstMessages.getFmt("controlchart.violation", "rule-b")) && !tipText(h7d).contains("rule-a")
                    : "仅 rule-b 点归因不应混入 rule-a, got " + tipText(h7d);
            chart11.removeCustomRule("rule-a");
            assert chart11.getViolations().equals(java.util.Arrays.asList(6, 7))
                    : "注销 rule-a 后判异应 {6,7}, got " + chart11.getViolations();
            assert tipText(chart11.locateHover(x6d, y6d)).contains(AstMessages.getFmt("controlchart.violation", "rule-b"))
                    : "注销 rule-a 后共享点归因应余 rule-b, got " + tipText(chart11.locateHover(x6d, y6d));
            assert tipText(chart11.locateHover(x5d, y5d)).contains(AstMessages.get("controlchart.normal"))
                    : "注销 rule-a 后其独占点应回 正常";
            chart11.removeCustomRule("no-such"); // 不存在 id：静默无操作
            assert chart11.getCustomRuleIds().equals(java.util.Arrays.asList("rule-b"))
                    : "注销不存在 id 应静默, got " + chart11.getCustomRuleIds();
            chart11.removeCustomRule("rule-b");
            assert chart11.getViolations().isEmpty() : "全部注销后应回 Nelson 口径（空）";
            assert chart11.getCustomRuleIds().isEmpty() : "全部注销后登记表应为空";
            assert tipText(chart11.locateHover(x6d, y6d)).contains(AstMessages.get("controlchart.normal")) : "全部注销后归因应 正常";
            render(chart11); // 注销后渲染不抛

            // ⑩c σ̂=0 平线降级守卫覆盖自定义规则（设计 §4-4）：平线判异无意义——Nelson 与
            //    自定义一并跳过，组件不调用 violations 回调（sigma 如实传递的前提是确有调用），
            //    hover 不崩、判异行 "正常"（既有平线断言的延伸）。
            flat.setShowMr(false); // ⑧ 曾开启，复位默认
            render(flat); // 复位后重绘，lastPlotRect 与单图模式同源
            boolean[] flatCalled = {false};
            flat.addCustomRule(fixedRule("flat-all", flatCalled, 0, 1, 2, 3, 4));
            assert flat.getCustomRuleIds().equals(java.util.Arrays.asList("flat-all"))
                    : "平线上登记仍应生效（降级的是判异不是登记）";
            assert flat.getViolations().isEmpty() : "平线自定义规则应一并跳过（降级守卫延伸）";
            assert !flatCalled[0] : "平线时组件不应调用 violations 回调";
            Rectangle fplot2 = flat.lastPlotRect();
            double[] fdm2 = flat.domainForTest();
            LinearScale fvs2 = tickAlignedScale(fdm2[0], fdm2[1]);
            CategoryScale fcs2 = new CategoryScale(5);
            int fx2 = (int) Math.round(fplot2.x + fcs2.bandCenter(2) * fplot2.width);
            int fy2 = flat.plotYForTest(fvs2, fplot2, 5);
            HoverInfo fh2 = flat.locateHover(fx2, fy2);
            assert fh2 != null && fh2.category == 2 : "平线 hover 不崩且应命中";
            assert tipText(fh2).contains(AstMessages.get("controlchart.normal"))
                    : "平线 hover 判异行应为 正常（含自定义登记）, got " + tipText(fh2);
            render(flat); // 平线 + 自定义登记渲染不抛

            // ⑪ MR 副图判异 + hover（V2 备案兑现，本批）：MR_i > UCL（D4·MR̄）即违规——
            //     内建规则 id "MR-UCL" 随 setShowMr(true) 并入判异并集（getViolations 联合
            //     口径：超限柱 danger 红 + 主图违规点标红 + hover 归因），D3=0 下 LCL 无效
            //     不判；副图柱 hover 显示移动极差/MR 上限/判异三行。样本 MR_SPIKE：
            //     Nelson 全四={5}（R1 尖峰）、MR-UCL={5,6}（mr[4]=mr[5]=24 > UCL=22.275）——
            //     类目 6 为纯 MR 违规（Nelson 无），证 MR 判异独立增量；showMr=false 时
            //     判异回 {5}（V1 口径保真，MR 标记不泄漏进默认态）。
            AstControlChart chart12 = new AstControlChart();
            chart12.setSize(480, 320);
            chart12.setSamples(MR_SPIKE);
            assert chart12.getViolations().equals(java.util.Arrays.asList(5))
                    : "showMr=false 时 MR 判异不参与（V1 口径）, got " + chart12.getViolations();
            BufferedImage base12 = render(chart12);
            Rectangle plot12 = chart12.lastPlotRect();
            CategoryScale cs12 = new CategoryScale(MR_SPIKE.length);
            double[] dm12 = chart12.domainForTest();
            LinearScale vs12 = tickAlignedScale(dm12[0], dm12[1]);
            int x6p = (int) Math.round(plot12.x + cs12.bandCenter(6) * plot12.width);
            int y6p = chart12.plotYForTest(vs12, plot12, MR_SPIKE[6]);
            assert !hasRedNear(base12, x6p, y6p, DOT_R + 2)
                    : "默认态纯 MR 违规点 6 不应有红标（V1 主图行为逐位保真）";
            chart12.setShowMr(true);
            assert chart12.getViolations().equals(java.util.Arrays.asList(5, 6))
                    : "MR-UCL 应并入判异并集 {5,6}, got " + chart12.getViolations();
            BufferedImage mr12 = render(chart12);
            Rectangle main12 = chart12.mrMainPlot;
            Rectangle strip12 = chart12.mrStripPlot;
            LinearScale mvs12 = chart12.mrScale();
            double[] mrArr12 = SpcStatistics.movingRanges(MR_SPIKE);
            double mUcl12 = SpcStatistics.mrLimits(MR_SPIKE)[1];
            // 主图：MR 并集在主图呈现——纯 MR 违规点 6 标红（V1 无、V2 有；点 5 由 R1 既有覆盖）
            int x6m = (int) Math.round(main12.x + cs12.bandCenter(6) * main12.width);
            int y6m = chart12.plotYForTest(vs12, main12, MR_SPIKE[6]);
            assert hasColorNear(mr12, x6m, y6m, chart12.dangerInk(), DOT_R + 2)
                    : "showMr 下纯 MR 违规点 6 应在主图标红（联合口径）";
            // 副图：超限柱（类目 5、6，MR=24 > UCL=22.275）danger 红；正常柱（类目 2，MR=3）primary 不红
            int x5s = (int) Math.round(strip12.x + cs12.bandCenter(5) * strip12.width);
            int x6s = (int) Math.round(strip12.x + cs12.bandCenter(6) * strip12.width);
            int x2s = (int) Math.round(strip12.x + cs12.bandCenter(2) * strip12.width);
            int top5 = chart12.plotYForTest(mvs12, strip12, mrArr12[4]);
            int top6 = chart12.plotYForTest(mvs12, strip12, mrArr12[5]);
            int top2 = chart12.plotYForTest(mvs12, strip12, mrArr12[1]);
            assert hasColorNear(mr12, x5s, top5 + 2, chart12.dangerInk(), 3) : "超限柱 5 应为 danger 红";
            assert hasColorNear(mr12, x6s, top6 + 2, chart12.dangerInk(), 3) : "超限柱 6 应为 danger 红";
            assert hasColorNear(mr12, x2s, top2 + 2, chart12.primaryInk(), 3) : "正常柱 2 应仍为 primary 墨";
            assert !hasRedNear(mr12, x2s, top2, 6) : "正常 MR 柱不应标红";
            // 主图 hover 归因：点 5 "Nelson R1+MR-UCL"（内建规则衔接在 Nelson 段后）、
            // 点 6 "MR-UCL"（纯 MR 违规，无 Nelson）
            HoverInfo h5m = chart12.locateHover(
                    (int) Math.round(main12.x + cs12.bandCenter(5) * main12.width),
                    chart12.plotYForTest(vs12, main12, MR_SPIKE[5]));
            assert tipText(h5m).contains(AstMessages.getFmt("controlchart.violation", "Nelson R1+MR-UCL"))
                    : "双规则点归因应 Nelson R1+MR-UCL, got " + tipText(h5m);
            HoverInfo h6m = chart12.locateHover(x6m, y6m);
            assert h6m != null && h6m.category == 6 : "纯 MR 违规点应命中主图 hover";
            assert tipText(h6m).contains(AstMessages.getFmt("controlchart.violation", "MR-UCL"))
                    && !tipText(h6m).contains("Nelson")
                    : "纯 MR 违规点归因应仅 MR-UCL, got " + tipText(h6m);
            // MR 柱 hover：移动极差/MR 上限/判异三行（文案键对齐主图 hover 风格）+
            // 哨兵 series（不画主图小圆）；tipTitle = 归属类目号（与主图同式 hit+1）
            HoverInfo mh6 = chart12.locateHover(x6s, (top6 + strip12.y + strip12.height) / 2);
            assert mh6 != null && mh6.category == 6 && mh6.series != 0
                    : "副图柱 6 应命中 MR hover（哨兵 series 非 0）";
            assert "7".equals(mh6.tipTitle)
                    : "MR hover 标题应为归属类目号（mrRanges[5] 归属类目 6 → \"7\"）, got " + mh6.tipTitle;
            assert mh6.tipRows.get(0).name.equals(AstMessages.get("spc.mr.value"))
                    && mh6.tipRows.get(0).value.equals(LinearScale.formatTick(mrArr12[5], 0.001d))
                    : "MR hover 首行应为移动极差值, got " + mh6.tipRows.get(0).value;
            assert mh6.tipRows.get(1).name.equals(AstMessages.get("spc.mr.ucl"))
                    && mh6.tipRows.get(1).value.equals(LinearScale.formatTick(mUcl12, 0.001d))
                    : "MR hover 次行应为 MR 上限, got " + mh6.tipRows.get(1).value;
            assert tipText(mh6).contains(AstMessages.getFmt("controlchart.violation", "MR-UCL"))
                    : "MR 柱 hover 判异行应为 MR-UCL, got " + tipText(mh6);
            HoverInfo mh2 = chart12.locateHover(x2s, (top2 + strip12.y + strip12.height) / 2);
            assert mh2 != null && mh2.category == 2 : "正常柱应命中 MR hover";
            assert tipText(mh2).contains(AstMessages.get("controlchart.normal"))
                    : "正常 MR 柱判异行应为 正常, got " + tipText(mh2);
            assert chart12.locateHover(
                    (int) Math.round(strip12.x + cs12.bandCenter(0) * strip12.width),
                    strip12.y + strip12.height / 2) == null : "首类目（无柱）不应命中 MR hover";
            // MR 判异独立于 Nelson 规则集：仅 R2（该数据无 R2）下并集仍 = MR-UCL {5,6}
            chart12.setViolationRules(EnumSet.of(SpcRule.R2));
            assert chart12.getViolations().equals(java.util.Arrays.asList(5, 6))
                    : "仅 R2 时 MR-UCL 仍应独立判异 {5,6}, got " + chart12.getViolations();
            assert tipText(chart12.locateHover(x6m, y6m)).contains("MR-UCL")
                    && !tipText(chart12.locateHover(x6m, y6m)).contains("Nelson")
                    : "仅 R2 时点 6 归因应仅 MR-UCL";
            assert tipText(chart12.locateHover(
                    (int) Math.round(main12.x + cs12.bandCenter(5) * main12.width),
                    chart12.plotYForTest(vs12, main12, MR_SPIKE[5]))).contains(
                            AstMessages.getFmt("controlchart.violation", "MR-UCL"))
                    && !tipText(chart12.locateHover(
                            (int) Math.round(main12.x + cs12.bandCenter(5) * main12.width),
                            chart12.plotYForTest(vs12, main12, MR_SPIKE[5]))).contains("Nelson")
                    : "仅 R2 时点 5 归因应仅 MR-UCL（R1 未启用）";
            chart12.setViolationRules(EnumSet.allOf(SpcRule.class)); // 复原
            // toggle 回默认：含纯 MR 违规数据下主图与 V1 逐像素一致（MR 标记不泄漏进默认态）
            chart12.setShowMr(false);
            assert chart12.getViolations().equals(java.util.Arrays.asList(5))
                    : "setShowMr(false) 后 MR-UCL 应退出并集回 V1 口径";
            assert samePixels(base12, render(chart12))
                    : "setShowMr(false) 后渲染应与 V1 逐像素一致（纯 MR 违规数据）";
            // σ̂=0 平线 + showMr：MR 判异一并跳过（降级守卫延伸）；MR hover 判异行 正常
            flat.setShowMr(true);
            assert flat.getViolations().isEmpty() : "σ̂=0 平线 MR 判异应一并跳过";
            render(flat);
            int fxm = (int) Math.round(flat.mrStripPlot.x
                    + new CategoryScale(5).bandCenter(2) * flat.mrStripPlot.width);
            HoverInfo mhf = flat.locateHover(fxm, flat.mrStripPlot.y + flat.mrStripPlot.height / 2);
            assert mhf != null && mhf.category == 2 : "平线 MR 柱位应命中 hover（值 0/上限 0）";
            assert tipText(mhf).contains(AstMessages.get("controlchart.normal"))
                    : "平线 MR hover 判异行应为 正常, got " + tipText(mhf);
            flat.setShowMr(false); // 复位默认

            // ⑫ X̄-R 子组变体（SPC V2+ 清单兑现，本批）：setSubgroupSize(n∈2..10) 切换
            //     X̄-R 联图（主图 = 子组均值折线 + X̄̄±A2·R̄ 限；副图 = 子组极差柱 +
            //     D4·R̄ 上限线，n≥7 另有 D3·R̄ 下限线）；判异 = X̄ 序列沿用规则集管线
            //     （R1 阈值与绘制限同口径）∪ R 图超限（R-UCL/R-LCL）；hover = X̄ 点
            //     （均值/限值/判异）与 R 柱（极差/限值/判异）；与 showMr 互斥；默认 0 =
            //     I 模式逐位不变。手算（SUBGROUPS_5X4，5 组×4）：means={11.5,10.5,11,11,11}、
            //     ranges={3,3,2,2,2}、X̄̄=11、R̄=2.4 → n=4（A2=0.729/D3=0/D4=2.282）：
            //     X̄ 限 {11, 12.7496, 9.2504}、R 限 {2.4, 5.4768, 0}。
            AstControlChart chart13 = new AstControlChart();
            chart13.setSize(480, 320);
            assert chart13.getSubgroupSize() == 0 : "默认子组大小应为 0（I 模式）";
            chart13.setSamples(SUBGROUPS_5X4);
            assert chart13.getViolations().isEmpty() : "I 模式基线：SUBGROUPS_5X4 无判异";
            BufferedImage base13 = render(chart13); // 模式切换默认零变化的对照基线
            Rectangle plot13 = chart13.lastPlotRect(); // 同实例 I 模式基线绘图区（几何对照）
            chart13.setSubgroupSize(4);
            assert chart13.getSubgroupSize() == 4 : "子组大小应为 4";
            double[] lim13 = chart13.getControlLimits();
            assert lim13 != null && Math.abs(lim13[0] - 11.0) < 1e-12
                    && Math.abs(lim13[1] - (11 + 0.729 * 2.4)) < 1e-9
                    && Math.abs(lim13[2] - (11 - 0.729 * 2.4)) < 1e-9
                    : "X̄ 限应 {11, 12.7496, 9.2504}, got " + java.util.Arrays.toString(lim13);
            // 序列源切换：ChartData 类目 = 子组号（5 个）、系列名 "X̄"、值 = 子组均值
            assert chart13.getChartData().getCategories().size() == 5 : "类目应为 5 个子组号";
            assert "X̄".equals(chart13.seriesName()) : "系列名应为 X̄";
            double[] means13 = {11.5, 10.5, 11, 11, 11};
            for (int i = 0; i < 5; i++) {
                assert Math.abs(chart13.seriesValue(i) - means13[i]) < 1e-12
                        : "系列值应为子组均值[" + i + "], got " + chart13.seriesValue(i);
            }
            assert chart13.getViolations().isEmpty() : "干净数据子组判异应为空";
            // IAE：n 越界（1/11/−3）
            boolean threwSg = false;
            try {
                chart13.setSubgroupSize(1);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("subgroup size must be 0");
            }
            assert threwSg : "n=1 应抛 IAE 且消息含 subgroup size must be 0";
            threwSg = false;
            try {
                chart13.setSubgroupSize(11);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("subgroup size must be 0");
            }
            assert threwSg : "n=11 应抛 IAE";
            threwSg = false;
            try {
                chart13.setSubgroupSize(-3);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("subgroup size must be 0");
            }
            assert threwSg : "n=-3 应抛 IAE";
            // IAE：与 showMr 互斥（双向——子组模式下 setShowMr(true)；showMr 下开子组）
            threwSg = false;
            try {
                chart13.setShowMr(true);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("exclusive");
            }
            assert threwSg : "子组模式下 setShowMr(true) 应抛 IAE 且消息含 exclusive";
            assert !chart13.isShowMr() : "互斥 IAE 后 showMr 不得翻转";
            chart13.setShowMr(false); // 关闭方向在子组模式合法（无 IAE）
            AstControlChart chartMr = new AstControlChart();
            chartMr.setSize(480, 320);
            chartMr.setShowMr(true);
            threwSg = false;
            try {
                chartMr.setSubgroupSize(4);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("exclusive");
            }
            assert threwSg : "showMr=true 时 setSubgroupSize(4) 应抛 IAE（对称互斥）";
            // IAE：样本不足以成组（<n）——先样本后切模式 / 先模式后设样本（构造期防御）
            AstControlChart chartFew = new AstControlChart();
            chartFew.setSize(480, 320);
            chartFew.setSamples(new double[]{1, 2, 3});
            threwSg = false;
            try {
                chartFew.setSubgroupSize(4);
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("at least 4 samples required");
            }
            assert threwSg : "3 样本开 n=4 应抛 IAE 且消息附 n";
            assert chartFew.getSubgroupSize() == 0 : "IAE 后模式不得切换";
            AstControlChart chartFew2 = new AstControlChart();
            chartFew2.setSubgroupSize(4); // 先模式后数据（合法次序）
            threwSg = false;
            try {
                chartFew2.setSamples(new double[]{1, 2, 3});
            } catch (IllegalArgumentException e) {
                threwSg = e.getMessage() != null && e.getMessage().contains("at least 4 samples required");
            }
            assert threwSg : "子组模式下 setSamples(<n) 应抛 IAE（构造期防御）";
            // 末组不足 n 丢弃（SPC 惯例）：20+3 个样本仍 5 组、限值不变（99 只进丢弃段）
            AstControlChart chartTail = new AstControlChart();
            chartTail.setSize(480, 320);
            chartTail.setSamples(withTail(SUBGROUPS_5X4, 99, 99, 99));
            chartTail.setSubgroupSize(4);
            assert chartTail.getChartData().getCategories().size() == 5 : "末组不足 4 应丢弃（仍 5 组）";
            double[] limTail = chartTail.getControlLimits();
            for (int i = 0; i < 3; i++) {
                assert Math.abs(limTail[i] - lim13[i]) < 1e-12 : "末组丢弃后 X̄ 限应不变";
            }
            // 布局与内容像素探针（布局与 I-MR 联图同式：主图 ×0.70 + spaceSm 间隙 + R 副图）
            BufferedImage img13 = render(chart13);
            Rectangle main13 = chart13.xrMainPlot;
            Rectangle strip13 = chart13.xrStripPlot;
            assert main13 != null && strip13 != null : "子组模式绘制后应有主/副图矩形";
            assert main13.x == plot13.x && main13.width == plot13.width
                    && strip13.x == plot13.x && strip13.width == plot13.width : "主/副图应共享 x 映射";
            assert main13.height == (int) Math.round(plot13.height * 0.70)
                    : "主图高应 = 原绘图区高 ×0.70";
            assert strip13.y == main13.y + main13.height + theme().getSpaceSm()
                    && strip13.y + strip13.height == plot13.y + plot13.height
                    : "R 副图应在 spaceSm 间隙后占据余下区域至绘图区底";
            double[] dm13 = chart13.domainForTest();
            LinearScale vs13 = tickAlignedScale(dm13[0], dm13[1]);
            LinearScale rvs13 = chart13.rScale();
            // X̄ 控制线在位（UCL 虚线横贯主图）；判异点无（干净数据）
            assert countRedInkBand(img13, vs13, main13, lim13[1]) >= main13.width / 3
                    : "X̄ UCL 墨迹应横贯主图";
            CategoryScale cs13 = new CategoryScale(5);
            int x13_0 = (int) Math.round(main13.x + cs13.bandCenter(0) * main13.width);
            int y13_0 = chart13.plotYForTest(vs13, main13, means13[0]);
            assert !hasRedNear(img13, x13_0, y13_0, DOT_R + 2) : "干净数据 X̄ 点不应标红";
            // R 副图：每个子组带中心皆有柱（无 MR 的首类目偏移）；柱顶对应极差值；
            // R UCL 虚线横贯；右上 "R" 标注
            double[] ranges13 = {3, 3, 2, 2, 2};
            for (int i = 0; i < 5; i++) {
                int cx = (int) Math.round(strip13.x + cs13.bandCenter(i) * strip13.width);
                assert hasColorNear(img13, cx, strip13.y + strip13.height - 3, chart13.primaryInk(), 4)
                        : "子组 " + i + " 带中心应有 R 柱墨（全部子组有柱）";
                assert hasColorNear(img13, cx,
                        chart13.plotYForTest(rvs13, strip13, ranges13[i]), chart13.primaryInk(), 3)
                        : "R 柱 " + i + " 柱顶应对应极差值高度";
            }
            double rUcl13 = 2.282 * 2.4;
            assert countRedInkBand(img13, rvs13, strip13, rUcl13) >= strip13.width / 3
                    : "R UCL 虚线墨迹应横贯副图";
            FontMetrics capFm13 = chart13.getFontMetrics(theme().getFontCaption());
            int rTw = capFm13.stringWidth("R");
            assert countColorInRegion(img13, new Rectangle(strip13.x + strip13.width - rTw - 2,
                    strip13.y, rTw + 4, theme().getSpaceXs() + capFm13.getHeight()),
                    axisTextColor(theme())) > 0 : "副图右上应有 R 标注墨迹";
            // X̄ 点 hover（X̄-R 兑现）：均值/X̄ 上限/X̄ 下限/判异 四行（文案键 spc.xbar.*）
            HoverInfo h13 = chart13.locateHover(x13_0, y13_0);
            assert h13 != null && h13.category == 0 && h13.series == 0 : "首子组均值点应命中主图 hover";
            assert h13.tipTitle.equals("1") : "tipTitle 应为子组号, got " + h13.tipTitle;
            assert h13.tipRows.size() == 4 : "X̄ hover 应四行（均值/上限/下限/判异）, got " + h13.tipRows.size();
            assert h13.tipRows.get(0).name.equals(AstMessages.get("spc.xbar.mean"))
                    && h13.tipRows.get(0).value.equals(LinearScale.formatTick(11.5, 0.001d))
                    : "X̄ hover 首行应为子组均值, got " + h13.tipRows.get(0).value;
            assert h13.tipRows.get(1).name.equals(AstMessages.get("spc.xbar.ucl"))
                    && h13.tipRows.get(1).value.equals(LinearScale.formatTick(lim13[1], 0.001d))
                    : "X̄ hover 次行应为 X̄ 上限, got " + h13.tipRows.get(1).value;
            assert h13.tipRows.get(2).name.equals(AstMessages.get("spc.xbar.lcl"))
                    && h13.tipRows.get(2).value.equals(LinearScale.formatTick(lim13[2], 0.001d))
                    : "X̄ hover 三行应为 X̄ 下限, got " + h13.tipRows.get(2).value;
            assert tipText(h13).contains(AstMessages.get("controlchart.normal")) : "干净点判异行应为 正常";
            // R 柱 hover：极差/R 上限/判异 三行（n=4 无下限行——D3=0 下限无效不显示）；
            // 哨兵 series 非 0（不画主图小圆，与 X̄ hover 经 onMoved 互斥共享管线）
            int cx13_2 = (int) Math.round(strip13.x + cs13.bandCenter(2) * strip13.width);
            HoverInfo rh13 = chart13.locateHover(cx13_2, strip13.y + strip13.height / 2);
            assert rh13 != null && rh13.category == 2 && rh13.series != 0
                    : "R 柱 2 应命中副图 hover（哨兵 series 非 0）";
            assert rh13.tipTitle.equals("3") : "R hover 标题应为子组号, got " + rh13.tipTitle;
            assert rh13.tipRows.size() == 3 : "n=4 R hover 应三行（无下限行）, got " + rh13.tipRows.size();
            assert rh13.tipRows.get(0).name.equals(AstMessages.get("spc.xbar.range"))
                    && rh13.tipRows.get(0).value.equals(LinearScale.formatTick(2, 0.001d))
                    : "R hover 首行应为子组极差, got " + rh13.tipRows.get(0).value;
            assert rh13.tipRows.get(1).name.equals(AstMessages.get("spc.xbar.r-ucl"))
                    && rh13.tipRows.get(1).value.equals(LinearScale.formatTick(rUcl13, 0.001d))
                    : "R hover 次行应为 R 上限, got " + rh13.tipRows.get(1).value;
            assert tipText(rh13).contains(AstMessages.get("controlchart.normal")) : "正常 R 柱判异行应为 正常";
            // n=7：D3>0 下限有效——R hover 增第四行（R 下限）；限值 = 系数表 n=7 口径
            AstControlChart chartN7 = new AstControlChart();
            chartN7.setSize(480, 320);
            chartN7.setSamples(XBAR_N7);
            chartN7.setSubgroupSize(7);
            assert chartN7.getChartData().getCategories().size() == 2 : "14 样本 n=7 应 2 组";
            render(chartN7);
            Rectangle stripN7 = chartN7.xrStripPlot;
            CategoryScale csN7 = new CategoryScale(2);
            int cxN7 = (int) Math.round(stripN7.x + csN7.bandCenter(1) * stripN7.width);
            HoverInfo rhN7 = chartN7.locateHover(cxN7, stripN7.y + stripN7.height / 2);
            assert rhN7 != null && rhN7.tipRows.size() == 4
                    : "n=7 R hover 应四行（含下限行）, got " + rhN7.tipRows.size();
            assert rhN7.tipRows.get(2).name.equals(AstMessages.get("spc.xbar.r-lcl"))
                    && rhN7.tipRows.get(2).value.equals(LinearScale.formatTick(0.076 * 12, 0.001d))
                    : "n=7 R hover 三行应为 R 下限 D3·R̄=0.912, got " + rhN7.tipRows.get(2).value;
            // X̄ 判异（XBAR_SPIKE，子组 2 均值 15）：限值 {11.8, 13.258, 10.342}（R̄=2）、
            // 15 > 13.258 → R1；ranges {3,3,0,2,2} 全 < UCL=4.564 无 R 违规——证 X̄ 管线独立
            AstControlChart chartXs = new AstControlChart();
            chartXs.setSize(480, 320);
            chartXs.setSamples(XBAR_SPIKE);
            chartXs.setSubgroupSize(4);
            assert chartXs.getViolations().equals(java.util.Arrays.asList(2))
                    : "X̄ 超限均值应判异 {2}, got " + chartXs.getViolations();
            BufferedImage imgXs = render(chartXs);
            Rectangle mainXs = chartXs.xrMainPlot;
            double[] dmXs = chartXs.domainForTest();
            LinearScale vsXs = tickAlignedScale(dmXs[0], dmXs[1]);
            int xXs2 = (int) Math.round(mainXs.x + new CategoryScale(5).bandCenter(2) * mainXs.width);
            int yXs2 = chartXs.plotYForTest(vsXs, mainXs, 15);
            assert hasColorNear(imgXs, xXs2, yXs2, chartXs.dangerInk(), DOT_R + 2)
                    : "超限均值点（子组 2）应 danger 标红";
            HoverInfo hXs2 = chartXs.locateHover(xXs2, yXs2);
            assert hXs2 != null && hXs2.category == 2 : "超限均值点应命中 hover";
            assert tipText(hXs2).contains("Nelson R1")
                    : "X̄ 超限归因应含 Nelson R1, got " + tipText(hXs2);
            assert !tipText(hXs2).contains("R-UCL") : "无 R 违规时归因不应混入 R-UCL";
            // R 判异（XBAR_R_SPIKE，子组 3 极差 9 > UCL=8.6716）：柱 danger 红 + 联合口径
            // 点标红 + hover 归因 R-UCL（纯 R 违规无 Nelson——证 R 判异独立增量）。
            // 手算：means={11.5,10.5,11,12.25,11}、X̄̄=11.25、R̄=3.8 → X̄ 限
            // {11.25, 14.0202, 8.4798}（均值全在内）、R 限 {3.8, 8.6716, 0}
            AstControlChart chartRs = new AstControlChart();
            chartRs.setSize(480, 320);
            chartRs.setSamples(XBAR_R_SPIKE);
            chartRs.setSubgroupSize(4);
            assert chartRs.getViolations().equals(java.util.Arrays.asList(3))
                    : "R 超限柱应并入联合判异 {3}, got " + chartRs.getViolations();
            BufferedImage imgRs = render(chartRs);
            Rectangle mainRs = chartRs.xrMainPlot;
            Rectangle stripRs = chartRs.xrStripPlot;
            LinearScale rvsRs = chartRs.rScale();
            double[] dmRs = chartRs.domainForTest();
            LinearScale vsRs = tickAlignedScale(dmRs[0], dmRs[1]);
            CategoryScale csRs = new CategoryScale(5);
            int xRs3 = (int) Math.round(stripRs.x + csRs.bandCenter(3) * stripRs.width);
            int topRs3 = chartRs.plotYForTest(rvsRs, stripRs, 9);
            assert hasColorNear(imgRs, xRs3, topRs3 + 2, chartRs.dangerInk(), 3) : "超限 R 柱 3 应为 danger 红";
            int xRs2 = (int) Math.round(stripRs.x + csRs.bandCenter(2) * stripRs.width);
            int topRs2 = chartRs.plotYForTest(rvsRs, stripRs, 2);
            assert hasColorNear(imgRs, xRs2, topRs2 + 2, chartRs.primaryInk(), 3) : "正常 R 柱 2 应仍为 primary 墨";
            // 主图 X̄ 点 3 同子组号标红（联合口径：R 违规 → 该子组主图点标红）
            int xM3 = (int) Math.round(mainRs.x + csRs.bandCenter(3) * mainRs.width);
            int yM3 = chartRs.plotYForTest(vsRs, mainRs, 12.25);
            assert hasColorNear(imgRs, xM3, yM3, chartRs.dangerInk(), DOT_R + 2)
                    : "纯 R 违规子组的 X̄ 点应标红（联合口径）";
            HoverInfo hRs3 = chartRs.locateHover(xM3, yM3);
            assert hRs3 != null && hRs3.category == 3 : "纯 R 违规 X̄ 点应命中主图 hover";
            assert tipText(hRs3).contains(AstMessages.getFmt("controlchart.violation", "R-UCL"))
                    && !tipText(hRs3).contains("Nelson")
                    : "纯 R 违规点归因应仅 R-UCL, got " + tipText(hRs3);
            HoverInfo rhRs3 = chartRs.locateHover(xRs3, (topRs3 + stripRs.y + stripRs.height) / 2);
            assert rhRs3 != null && rhRs3.category == 3 && rhRs3.series != 0
                    : "超限 R 柱 3 应命中副图 hover（哨兵 series 非 0）";
            assert rhRs3.tipTitle.equals("4") : "R hover 标题应为子组号 4, got " + rhRs3.tipTitle;
            assert rhRs3.tipRows.get(0).name.equals(AstMessages.get("spc.xbar.range"))
                    && rhRs3.tipRows.get(0).value.equals(LinearScale.formatTick(9, 0.001d))
                    : "超限 R hover 首行应为极差 9, got " + rhRs3.tipRows.get(0).value;
            assert rhRs3.tipRows.get(1).name.equals(AstMessages.get("spc.xbar.r-ucl"))
                    && rhRs3.tipRows.get(1).value.equals(LinearScale.formatTick(2.282 * 3.8, 0.001d))
                    : "超限 R hover 次行应为 R 上限 8.6716, got " + rhRs3.tipRows.get(1).value;
            assert tipText(rhRs3).contains(AstMessages.getFmt("controlchart.violation", "R-UCL"))
                    : "超限 R 柱判异行应为 R-UCL, got " + tipText(rhRs3);
            // σ̂=0（R̄=0）降级：全等值样本 → 双图限值塌缩、判异跳过、渲染不抛、hover 正常
            AstControlChart flatX = new AstControlChart();
            flatX.setSize(480, 320);
            flatX.setSamples(new double[]{5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5});
            flatX.setSubgroupSize(4);
            double[] flimX = flatX.getControlLimits();
            assert flimX != null && flimX[0] == 5 && flimX[1] == 5 && flimX[2] == 5
                    : "零变异 X̄ 限应塌缩 {5,5,5}, got " + java.util.Arrays.toString(flimX);
            assert flatX.getViolations().isEmpty() : "零变异子组判异应为空";
            BufferedImage imgFlatX = render(flatX);
            assert countRedInkBand(imgFlatX, flatX.rScale(), flatX.xrStripPlot, 0d) > 0
                    : "零变异 R UCL=0 线应贴副图底有墨";
            Rectangle mainFx = flatX.xrMainPlot;
            double[] dmFx = flatX.domainForTest();
            LinearScale vsFx = tickAlignedScale(dmFx[0], dmFx[1]);
            int xFx = (int) Math.round(mainFx.x + new CategoryScale(3).bandCenter(1) * mainFx.width);
            int yFx = flatX.plotYForTest(vsFx, mainFx, 5);
            HoverInfo hFx = flatX.locateHover(xFx, yFx);
            assert hFx != null && hFx.category == 1 : "零变异 X̄ 点应命中 hover";
            assert tipText(hFx).contains(AstMessages.get("controlchart.normal"))
                    : "零变异 X̄ hover 判异行应为 正常, got " + tipText(hFx);
            HoverInfo rhFx = flatX.locateHover(
                    (int) Math.round(flatX.xrStripPlot.x
                            + new CategoryScale(3).bandCenter(1) * flatX.xrStripPlot.width),
                    flatX.xrStripPlot.y + flatX.xrStripPlot.height / 2);
            assert rhFx != null && rhFx.category == 1 : "零变异 R 柱位应命中 hover（值 0/上限 0）";
            assert tipText(rhFx).contains(AstMessages.get("controlchart.normal"))
                    : "零变异 R hover 判异行应为 正常, got " + tipText(rhFx);
            // 能力角标（子组模式 σ̂ = R̄/d2(n) = 2.4/2.059 = 1.1656；μ=X̄̄=11）
            chart13.setSpecLimits(14, 8);
            assert "σ̂=1.1656 Cp=0.86 Cpk=0.86".equals(chart13.getCapabilitySummary())
                    : "子组模式能力摘要, got " + chart13.getCapabilitySummary();
            assert countDarkInRegion(render(chart13), main13) > 0 : "子组模式能力角标应照常（主图左上）";
            chart13.clearSpecLimits();
            assert chart13.getCapabilitySummary().isEmpty() : "清除规格限后摘要回空串";
            // 模式切换回 I：与切换前基线逐像素一致（类目/序列/限值全量重建回 I 口径）
            chart13.setSubgroupSize(0);
            assert chart13.getSubgroupSize() == 0 : "setSubgroupSize(0) 应回 I 模式";
            assert samePixels(base13, render(chart13)) : "切回 I 模式后渲染应与基线逐像素一致";
            AstControlChart plain13 = new AstControlChart(); // 从未切子组的对照实例
            plain13.setSize(480, 320);
            plain13.setSamples(SUBGROUPS_5X4);
            assert samePixels(base13, render(plain13)) : "默认 I 模式应与从未切子组实例逐像素一致";

            // ⑬ 违例显式钉（W8-T1 ③，Wave7 验收收窄）：appendSample 后违例检出必须反映新窗口
            //     （rebuild 全路径）——稳态基线无违例 → append 尖峰 → getViolations 必含该点
            //     （观测口 = getViolations 公开违例读取口；判别变异 = 撤 appendSample 的
            //     rebuild 调用 → 违例停留在旧窗口即红）。
            AstControlChart chartVa = new AstControlChart();
            chartVa.setSize(480, 320);
            chartVa.setSamples(new double[]{10, 10.2, 9.9, 10.1, 10, 10.2, 9.8, 10.1, 10, 10});
            assert chartVa.getViolations().isEmpty()
                    : "稳态基线应无违例, got " + chartVa.getViolations();
            chartVa.appendSample(12);   // 尖峰：|12−CL|≈1.79 > 3σ̂≈1.011 → Nelson R1 必触发
            java.util.List<Integer> vVa = chartVa.getViolations();
            assert vVa.contains(Integer.valueOf(10))
                    : "appendSample 尖峰点必须被判异检出（含该点）, got " + vVa;
            // 单源校验：违例口与 SpcStatistics 全四规则判定一致（I 模式、showMr=false、无自定义）
            double[] winVa = chartVa.getSamples();
            assert SpcStatistics.nelsonViolations(winVa,
                    SpcStatistics.imrLimits(winVa)[0], SpcStatistics.sigmaFromMR(winVa),
                    java.util.EnumSet.allOf(SpcRule.class)).contains(Integer.valueOf(10))
                    : "SpcStatistics 单源应同判 idx10 违例（R1: |12−CL|>3σ̂）";
            render(chartVa); // 违例态渲染不抛

            // ⑭ 增量口（W7 批次 B·实时数据流）：appendSample 追加 + 控制限按窗口重算 +
            //     超窗滑出；appendData 陷阱封闭（UOE 指引 appendSample）；setMaxSamples
            //     IAE/即刻滑出；子组模式短样本静默积累（xbarChart 对 N<n 抛 IAE——满组才 rebuild）。
            AstControlChart chart14 = new AstControlChart();
            chart14.setSize(480, 320);
            chart14.setSamples(new double[]{10, 11, 10, 12, 11});
            chart14.appendSample(13);
            double[] win1 = {10, 11, 10, 12, 11, 13};
            double[] got1 = chart14.getSamples();
            assert got1.length == 6 && got1[5] == 13d : "appendSample 应追加（未超窗不滑出）";
            double[] lim14 = chart14.getControlLimits();
            double[] exp14 = SpcStatistics.imrLimits(win1);
            for (int i = 0; i < 3; i++) {
                assert Math.abs(lim14[i] - exp14[i]) < 1e-12 : "控制限应按追加后窗口重算";
            }
            render(chart14); // 增量路径渲染不抛
            // 超窗滑出：小窗口钉（默认 500 过重——setMaxSamples(5) 即刻滑出 + 后续 append 恒 5）
            chart14.setMaxSamples(5);
            double[] got14b = chart14.getSamples();
            assert got14b.length == 5 : "setMaxSamples 即刻滑出应留尾 5, got " + got14b.length;
            assert got14b[0] == 11d && got14b[4] == 13d : "滑出应保尾部窗口";
            chart14.appendSample(14);
            got14b = chart14.getSamples();
            assert got14b.length == 5 : "超窗 append 应滑出首部（length 恒 maxSamples）, got " + got14b.length;
            assert got14b[0] == 10d && got14b[4] == 14d : "滑出后窗口应为 {10,12,11,13,14} 前移一位";
            double[] exp14b = SpcStatistics.imrLimits(new double[]{10, 12, 11, 13, 14});
            double[] lim14b = chart14.getControlLimits();
            for (int i = 0; i < 3; i++) {
                assert Math.abs(lim14b[i] - exp14b[i]) < 1e-12 : "滑出后控制限应按新窗口重算";
            }
            // setMaxSamples(0) → IAE；appendSample(NaN) → IAE 且样本不变
            threw = false;
            try { chart14.setMaxSamples(0); } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("maxSamples must be >= 1");
            }
            assert threw : "setMaxSamples(0) 应抛 IAE";
            threw = false;
            try { chart14.appendSample(Double.NaN); } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("sample must be finite");
            }
            assert threw : "appendSample(NaN) 应抛 IAE 且消息含 sample must be finite";
            assert chart14.getSamples().length == 5 : "IAE 后样本不得变化";
            // appendData 陷阱封闭（审计缺陷#9）：UOE 指引 appendSample
            boolean threwUoe3 = false;
            try { chart14.appendData("x", 1.0); } catch (UnsupportedOperationException e) {
                threwUoe3 = e.getMessage() != null && e.getMessage().contains("appendSample");
            }
            assert threwUoe3 : "appendData 应抛 UOE 且消息指引 appendSample";
            // 子组模式短样本：静默积累不 rebuild（满组才重算——控制限空、渲染不抛）
            AstControlChart chart15 = new AstControlChart();
            chart15.setSize(480, 320);
            chart15.setSubgroupSize(4);
            chart15.appendSample(10);
            chart15.appendSample(12);
            chart15.appendSample(11);
            assert chart15.getSamples().length == 3 : "子组短样本应静默积累";
            assert chart15.getControlLimits() == null : "满组前控制限应为空（不 rebuild）";
            render(chart15); // 短样本态渲染不抛（无 ChartData 早退）
            chart15.appendSample(13);
            SpcStatistics.XbarRStats xs15 = SpcStatistics.xbarChart(new double[]{10, 12, 11, 13}, 4);
            double[] lim15 = chart15.getControlLimits();
            assert lim15 != null && Math.abs(lim15[0] - xs15.xbarCL) < 1e-12
                    && Math.abs(lim15[1] - xs15.xbarUCL) < 1e-12
                    && Math.abs(lim15[2] - xs15.xbarLCL) < 1e-12
                    : "满组后控制限应就绪（X̄ 口径）, got " + java.util.Arrays.toString(lim15);
            assert chart15.getChartData().getCategories().size() == 1 : "满组后类目应为 1 个子组";

            // ⑮ 固定控制限（W16-T3）：三参精确值通道——限不随 appendSample/setSamples
            //     rebuild 重算（「限固定、数据滚动」）；σ 判异口径 = (UCL−CL)/3 反推
            //     （Nelson/自定义/hover 同吃）；仅 I 模式（子组 IAE、fixed 在手切子组亦
            //     IAE）；clear 恢复派生（rebuild 按窗口重算）；三参相等 σ=0 合法回落降级。
            //     基线 FIXED_BASE（10 点近 10 稳态）：派生通道 CL=10.04、σ̂≈0.1773
            //     （3σ̂≈0.532）——与 fixed(10,16,4) 反推 σ=2（3σ=6）判异可区分。
            AstControlChart chartF = new AstControlChart();
            chartF.setSize(480, 320);
            chartF.setSamples(FIXED_BASE);
            double[] dlimF = SpcStatistics.imrLimits(FIXED_BASE);
            assert dlimF[1] != 16d : "基线派生限应异于 fixed（否则 fixed 断言失去区分度）";
            chartF.setControlLimitsFixed(10, 16, 4);
            double[] gotF = chartF.getControlLimits();
            assert gotF != null && gotF[0] == 10d && gotF[1] == 16d && gotF[2] == 4d
                    : "fixed 限应三参精确回传, got " + java.util.Arrays.toString(gotF);
            assert chartF.getViolations().isEmpty() : "基线在 fixed(10±6) 下应无违例";
            // appendSample 后限不重算（限固定、数据滚动）——反推 σ 钉前置限值钉：
            //     13.5 在派生 σ̂（3σ̂≈0.53）下必违例、在反推 σ=2（3σ=6）下不违例
            chartF.appendSample(13.5);
            double[] gotF1b = chartF.getControlLimits();
            assert gotF1b[0] == 10d && gotF1b[1] == 16d && gotF1b[2] == 4d
                    : "appendSample 后限不得重算（限固定、数据滚动）, got "
                      + java.util.Arrays.toString(gotF1b);
            assert chartF.getViolations().isEmpty()
                    : "fixed 反推 σ=2 下 13.5 不应违例（派生 σ̂≈0.18 会误标——反推口径钉）, got "
                      + chartF.getViolations();
            chartF.appendSample(30); // |30−10|=20 > 6 → fixed 下 Nelson R1 检出（出界点钉）
            assert chartF.getViolations().contains(Integer.valueOf(11))
                    : "fixed σ=2 下出界点 30（idx11）应被检出, got " + chartF.getViolations();
            double[] gotF2 = chartF.getControlLimits();
            assert gotF2[0] == 10d && gotF2[1] == 16d && gotF2[2] == 4d
                    : "appendSample 后限不得重算（二次复核）, got " + java.util.Arrays.toString(gotF2);
            double[] dwinF = SpcStatistics.imrLimits(chartF.getSamples());
            assert Math.abs(dwinF[1] - 16d) > 1e-9 : "滚动窗口派生限应异于 fixed（区分度自检）";
            // fixed 下 hover 归因同吃反推 σ：13.5（idx10）→ 正常；30（idx11）→ Nelson R1
            render(chartF);
            Rectangle plotF = chartF.lastPlotRect();
            double[] dmF = chartF.domainForTest();
            LinearScale vsF = tickAlignedScale(dmF[0], dmF[1]);
            CategoryScale csF = new CategoryScale(12);
            HoverInfo hF10 = chartF.locateHover(
                    (int) Math.round(plotF.x + csF.bandCenter(10) * plotF.width),
                    chartF.plotYForTest(vsF, plotF, 13.5));
            assert hF10 != null && hF10.category == 10 : "fixed 下 13.5 点应命中 hover";
            assert tipText(hF10).contains(AstMessages.get("controlchart.normal"))
                    : "fixed 反推 σ=2 下 13.5 归因应为 正常, got " + tipText(hF10);
            HoverInfo hF11 = chartF.locateHover(
                    (int) Math.round(plotF.x + csF.bandCenter(11) * plotF.width),
                    chartF.plotYForTest(vsF, plotF, 30));
            assert tipText(hF11).contains("Nelson R1")
                    : "fixed 下 30 归因应含 Nelson R1, got " + tipText(hF11);
            // 能力摘要 σ̂ 恒数据派生（fixed 限不改变过程散布口径——判异/能力解耦）
            chartF.setSpecLimits(12, 8);
            double[] winF = chartF.getSamples();
            String expCapF = "σ̂=" + fmt(SpcStatistics.sigmaFromMR(winF), 4)
                    + " Cp=" + fmt(SpcStatistics.cp(winF, 12, 8), 2)
                    + " Cpk=" + fmt(SpcStatistics.cpk(winF, 12, 8), 2);
            assert expCapF.equals(chartF.getCapabilitySummary())
                    : "能力摘要应按数据派生 σ̂（fixed 解耦）, got " + chartF.getCapabilitySummary();
            chartF.clearSpecLimits();
            // clear 恢复派生：限回窗口重算、30（idx11）派生 σ̂ 下仍检出
            chartF.clearControlLimitsFixed();
            double[] gotF3 = chartF.getControlLimits();
            double[] dwinF3 = SpcStatistics.imrLimits(chartF.getSamples());
            for (int i = 0; i < 3; i++) {
                assert Math.abs(gotF3[i] - dwinF3[i]) < 1e-12
                        : "clear 后控制限应恢复派生（按窗口重算）, line " + i;
            }
            assert Math.abs(dwinF3[1] - 16d) > 1e-9 : "clear 后派生 UCL 应异于 fixed";
            assert chartF.getViolations().contains(Integer.valueOf(11))
                    : "clear 后派生通道应检出 30（idx11）, got " + chartF.getViolations();
            // IAE 全套（乱序/非有限，消息附值；失败不改限状态——上一步 clear 已回派生）
            double[] keepF = chartF.getControlLimits();
            boolean threwF = false;
            try { chartF.setControlLimitsFixed(10, 4, 16); } // ucl<lcl 乱序
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("lcl <= cl <= ucl");
            }
            assert threwF : "ucl<lcl 应抛 IAE 且消息含 lcl <= cl <= ucl";
            threwF = false;
            try { chartF.setControlLimitsFixed(16, 10, 4); } // cl>ucl 乱序
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("lcl <= cl <= ucl");
            }
            assert threwF : "cl>ucl 应抛 IAE";
            threwF = false;
            try { chartF.setControlLimitsFixed(5, 10, 8); } // cl<lcl 乱序
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("lcl <= cl <= ucl");
            }
            assert threwF : "cl<lcl 应抛 IAE";
            threwF = false;
            try { chartF.setControlLimitsFixed(Double.NaN, 16, 4); }
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("must be finite");
            }
            assert threwF : "非有限值应抛 IAE 且消息含 must be finite";
            assert java.util.Arrays.equals(chartF.getControlLimits(), keepF)
                    : "IAE 失败不得改限状态";
            // 三参相等（cl==ucl==lcl）：σ 反推=0 → 判异空（合法语义）——σ=0 降级回落
            AstControlChart chartEq = new AstControlChart();
            chartEq.setSize(480, 320);
            chartEq.setSamples(FIXED_BASE);
            chartEq.setControlLimitsFixed(10, 10, 10);
            double[] gotEq = chartEq.getControlLimits();
            assert gotEq[0] == 10d && gotEq[1] == 10d && gotEq[2] == 10d : "三参相等应原样生效";
            assert chartEq.getViolations().isEmpty() : "三参相等（σ=0）判异应空（合法降级）";
            final boolean[] eqCalled = {false};
            chartEq.addCustomRule(fixedRule("eq-probe", eqCalled, 0));
            assert !eqCalled[0] : "三参相等（σ=0）自定义回调应被降级跳过";
            // 零变异平线 + 非退化 fixed：σ̂=0 降级不适用（反推 σ=2>0）——判异管线照跑
            AstControlChart chartFlat = new AstControlChart();
            chartFlat.setSize(480, 320);
            chartFlat.setSamples(new double[]{5, 5, 5, 5, 5});
            chartFlat.setControlLimitsFixed(5, 11, -1); // σ=(11−5)/3=2
            final boolean[] flatFxCalled = {false};
            chartFlat.addCustomRule(fixedRule("flat-probe", flatFxCalled, 1));
            assert flatFxCalled[0] : "fixed 下平线不应降级（反推 σ=2，自定义回调应被调用）";
            assert chartFlat.getViolations().equals(java.util.Arrays.asList(1))
                    : "fixed 平线判异应恰自定义 {1}（Nelson 无贡献——点全等 CL 在限内，"
                      + "降级未发生）, got " + chartFlat.getViolations();
            chartFlat.appendSample(20); // |20−5|=15 > 6 → Nelson R1
            assert chartFlat.getViolations().equals(java.util.Arrays.asList(1, 5))
                    : "fixed 下平线+出界点应检出 custom {1} ∪ Nelson {5}, got "
                      + chartFlat.getViolations();
            // clear 后零变异恢复降级：派生 σ̂=0 → 判异空、回调不再被调用
            chartFlat.clearControlLimitsFixed();
            chartFlat.setSamples(new double[]{5, 5, 5, 5, 5});
            assert chartFlat.getViolations().isEmpty() : "clear 后平线应恢复派生降级（判异空）";
            flatFxCalled[0] = false;
            chartFlat.appendSample(5); // 判异跑但 σ̂=0 降级跳过
            assert !flatFxCalled[0] : "clear 后平线派生降级应恢复（自定义回调跳过）";
            assert chartFlat.getViolations().isEmpty() : "clear 后平线 append 仍降级空判异";
            double[] flimF = chartFlat.getControlLimits();
            assert flimF != null && flimF[0] == 5d && flimF[1] == 5d && flimF[2] == 5d
                    : "clear 后限应回派生塌缩 {5,5,5}, got " + java.util.Arrays.toString(flimF);
            // 仅 I 模式：子组模式 setControlLimitsFixed IAE（X̄̄/D4·R̄ 另算不支持 fixed）
            AstControlChart chartSgF = new AstControlChart();
            chartSgF.setSize(480, 320);
            chartSgF.setSamples(SUBGROUPS_5X4);
            chartSgF.setSubgroupSize(4);
            double[] limSgF = chartSgF.getControlLimits();
            threwF = false;
            try { chartSgF.setControlLimitsFixed(10, 16, 4); }
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("I-mode only");
            }
            assert threwF : "子组模式 setControlLimitsFixed 应抛 IAE 且消息含 I-mode only";
            assert java.util.Arrays.equals(chartSgF.getControlLimits(), limSgF)
                    : "子组 IAE 后派生限不得变化";
            // 对称互斥：fixed 在手切子组亦 IAE（指引 clearControlLimitsFixed）
            AstControlChart chartFxSg = new AstControlChart();
            chartFxSg.setSize(480, 320);
            chartFxSg.setSamples(SUBGROUPS_5X4);
            chartFxSg.setControlLimitsFixed(10, 16, 4);
            threwF = false;
            try { chartFxSg.setSubgroupSize(4); }
            catch (IllegalArgumentException e) {
                threwF = e.getMessage() != null && e.getMessage().contains("clearControlLimitsFixed");
            }
            assert threwF : "fixed 在手 setSubgroupSize(4) 应抛 IAE（指引 clear）";
            assert chartFxSg.getSubgroupSize() == 0 : "IAE 后模式不得切换";
            chartFxSg.clearControlLimitsFixed();
            chartFxSg.setSubgroupSize(4);
            assert chartFxSg.getSubgroupSize() == 4 : "clear 后切子组应合法";
            // 登记序无关：fixed 先于数据亦合法（数据到达后生效）；getControlLimits 副本防御
            AstControlChart chartPre = new AstControlChart();
            chartPre.setSize(480, 320);
            chartPre.setControlLimitsFixed(10, 16, 4);
            assert chartPre.getControlLimits() == null : "无样本时控制限仍为 null（fixed 待数据）";
            chartPre.setSamples(FIXED_BASE);
            double[] gotPre = chartPre.getControlLimits();
            assert gotPre[0] == 10d && gotPre[1] == 16d && gotPre[2] == 4d
                    : "fixed 先登记、数据后到达应生效, got " + java.util.Arrays.toString(gotPre);
            gotPre[1] = 999d;
            assert chartPre.getControlLimits()[1] == 16d : "getControlLimits 应为副本（fixed 通道）";

            // ⑯ 违例快照监听（W16-T3 A5 四件套）：appendSample/setSamples 判异后派发
            //     违例索引快照（防御拷贝——变异快照不反噬）；null IAE；注册本身不派发；
            //     remove 后不再派发；单监听器 RuntimeException 隔离留痕不阻断（W13-T1
            //     先例）；子组静默积累（未判异）不派发、满组 rebuild 判异后派发。
            AstControlChart chartL = new AstControlChart();
            chartL.setSize(480, 320);
            final java.util.List<java.util.List<Integer>> gotSnap =
                    new ArrayList<java.util.List<Integer>>();
            final java.util.function.Consumer<java.util.List<Integer>> l1 =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            gotSnap.add(new ArrayList<Integer>(snap));
                        }
                    };
            chartL.addViolationListener(l1);
            boolean threwL = false;
            try { chartL.addViolationListener(null); }
            catch (IllegalArgumentException e) {
                threwL = e.getMessage() != null
                        && e.getMessage().contains("listener must not be null");
            }
            assert threwL : "addViolationListener(null) 应抛 IAE";
            assert gotSnap.isEmpty() : "注册本身不应派发";
            chartL.setSamples(FIXED_BASE); // 判异空——空快照亦派发
            assert gotSnap.size() == 1 && gotSnap.get(0).isEmpty()
                    : "setSamples 判异后应派发一次（空快照亦派发）, got " + gotSnap.size();
            chartL.setSamples(RULE_MIX); // 判异 {0..9}
            assert gotSnap.size() == 2 : "setSamples 再判异应再派发, got " + gotSnap.size();
            assert gotSnap.get(1).equals(chartL.getViolations())
                    : "快照应与 getViolations 同内容, got " + gotSnap.get(1);
            gotSnap.get(1).clear(); // 防御拷贝钉：变异快照不反噬组件状态
            assert chartL.getViolations().size() == 10 : "变异派发快照不得影响组件判异状态";
            chartL.appendSample(40); // 尖峰：派生 σ̂ 下 R1（idx12）
            assert gotSnap.size() == 3 : "appendSample 判异后应派发, got " + gotSnap.size();
            assert gotSnap.get(2).contains(Integer.valueOf(12))
                    : "append 尖峰应入快照, got " + gotSnap.get(2);
            chartL.removeViolationListener(l1);
            chartL.appendSample(41);
            assert gotSnap.size() == 3 : "remove 后不应再派发";
            // 异常隔离：bad 监听器抛 RuntimeException 不阻断后续监听器（留痕走 System.err）
            final java.util.List<Integer> gotIso = new ArrayList<Integer>();
            final java.util.function.Consumer<java.util.List<Integer>> badL =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            throw new RuntimeException("boom");
                        }
                    };
            final java.util.function.Consumer<java.util.List<Integer>> l2 =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            gotIso.addAll(snap);
                        }
                    };
            chartL.addViolationListener(badL);
            chartL.addViolationListener(l2);
            chartL.setSamples(MR_SPIKE); // 判异 {5}
            assert gotIso.equals(java.util.Arrays.asList(5))
                    : "bad 监听器异常应被隔离（l2 仍收到快照）, got " + gotIso;
            chartL.removeViolationListener(badL);
            chartL.removeViolationListener(l2);
            // 监听器间隔离钉（A5 可变负载不变式）：快照逐监听器独立新建——先派发的 A
            // 变异其收到的快照，后派发的 B 收到的快照不受影响（同一实例派发即交叉篡改）
            final java.util.List<Integer> isoA = new ArrayList<Integer>();
            final java.util.List<Integer> isoB = new ArrayList<Integer>();
            final java.util.function.Consumer<java.util.List<Integer>> mutA =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            isoA.addAll(snap);
                            snap.clear(); // A 变异其快照（同实例派发时 B 将看到空）
                        }
                    };
            final java.util.function.Consumer<java.util.List<Integer>> mutB =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            isoB.addAll(snap);
                        }
                    };
            chartL.addViolationListener(mutA);
            chartL.addViolationListener(mutB);
            chartL.setSamples(RULE_MIX); // 判异 {0..9}
            assert isoA.size() == 10 && isoB.size() == 10
                    : "A 变异快照不得影响 B 收到的快照, a=" + isoA.size() + " b=" + isoB.size();
            chartL.removeViolationListener(mutA);
            chartL.removeViolationListener(mutB);
            chartL.setSamples(FIXED_BASE); // 收尾复位（无监听器残留）
            // 子组模式：静默积累（未判异）不派发；满组 rebuild 判异后派发
            AstControlChart chartLs = new AstControlChart();
            chartLs.setSize(480, 320);
            chartLs.setSubgroupSize(4);
            final int[] lsFired = {0};
            final java.util.function.Consumer<java.util.List<Integer>> l3 =
                    new java.util.function.Consumer<java.util.List<Integer>>() {
                        public void accept(java.util.List<Integer> snap) {
                            lsFired[0]++;
                        }
                    };
            chartLs.addViolationListener(l3);
            chartLs.appendSample(10);
            chartLs.appendSample(11);
            assert lsFired[0] == 0 : "子组静默积累（未判异）不应派发";
            chartLs.appendSample(12);
            chartLs.appendSample(13); // 满组 → rebuild → 判异 → 派发
            assert lsFired[0] == 1 : "满组 rebuild 判异后应派发, got " + lsFired[0];
            chartLs.removeViolationListener(l3);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstControlChart self-check OK");
    }

    /**
     * 自检样本（20 点）：稳态 {100,101} 交替 + 下标 0/1 相等、15/16 相等（打断 R4 长交替）、
     * 下标 9 = CL+4σ̂ 尖峰。四规则归因互不污染：R2 最长同侧 2、R3 最长单调 3、
     * R4 最长交替 8 → 判异恰 {9}。MR̄=34/19、σ̂=1.5864、CL=100.95（手算）。
     */
    private static final double[] SAMPLES = {
            100, 100, 101, 100, 101, 100, 101, 100, 101, 110,
            100, 101, 100, 101, 100, 101, 101, 100, 101, 100};

    /** 自检样本 ②（10 点缓变）：数据极值 12 在 UCL（≈13.85）之内——值域并入用例。 */
    private static final double[] GENTLE = {10, 11, 10, 11, 10, 11, 10, 12, 10, 11};

    /**
     * 自检样本 ③（12 点，判异规则集用例）：idx0-8 = 1（CL 下方同侧恰 9 点成 R2 run）、
     * idx9 = 8（R1 尖峰）、idx10-11 = 1。CL=19/12≈1.5833、MR̄=14/11、σ̂≈1.1282、3σ̂≈3.385
     * → 全四判异 = {0..9}（R2∪R1）；仅 R1 = {9}；仅 R4 = {}（最长交替 3）。
     */
    private static final double[] RULE_MIX = {1, 1, 1, 1, 1, 1, 1, 1, 1, 8, 1, 1};

    /**
     * 自检样本 ④（12 点，MR 副图判异用例）：{0,3} 交替基线 + 下标 5 尖峰 24。手算：
     * CL=39/12=3.25、MR̄=75/11≈6.818、σ̂≈6.045、3σ̂≈18.13 → R1={5}（|24−3.25|=20.75 越限，
     * 其余点距 CL ≤0.25）；R2 最长同侧 6、R3 最长单调 3、R4 需 14 点（n=12 不及）→
     * Nelson 全四={5}。MR UCL=D4×MR̄=3.267×75/11=22.275 &lt; mr[4]=mr[5]=24 →
     * MR-UCL={5,6}——类目 6 为纯 MR 违规（Nelson 无），证 MR 判异独立增量。
     */
    private static final double[] MR_SPIKE = {0, 3, 0, 3, 0, 24, 0, 3, 0, 3, 0, 3};

    /**
     * 自检样本 ⑤（20 点 = 5 组×4，X̄-R 用例·干净基线）：组均值 {11.5,10.5,11,11,11}、
     * 组极差 {3,3,2,2,2}、X̄̄=11、R̄=2.4 → n=4（A2=0.729/D3=0/D4=2.282）：X̄ 限
     * {11, 12.7496, 9.2504}、R 限 {2.4, 5.4768, 0}——全在限内（X̄/R 均无违规）；
     * I 模式基线亦无判异（数据 9..13 距 CL=11 最远 2 &lt; 3σ̂≈3.92、run 均断链）。
     */
    private static final double[] SUBGROUPS_5X4 = {
            10, 12, 11, 13, 11, 10, 12, 9, 12, 11, 10, 11, 10, 11, 11, 12, 11, 12, 10, 11};

    /**
     * 自检样本 ⑥（20 点，X̄ 超限用例）：组 2（下标 8-11）= 全 15 → 均值 15 &gt;
     * UCL 13.258（X̄̄=11.8、R̄=2）→ Nelson R1 恰 {2}；极差 {3,3,0,2,2} 全 &lt;
     * R UCL=4.564 → 无 R 违规（X̄ 管线独立增量）。
     */
    private static final double[] XBAR_SPIKE = {
            10, 12, 11, 13, 11, 10, 12, 9, 15, 15, 15, 15, 10, 11, 11, 12, 11, 12, 10, 11};

    /**
     * 自检样本 ⑦（20 点，R 超限用例）：组 3（下标 12-15）= {8,8,16,17} → 极差 9 &gt;
     * R UCL=8.6716（R̄=3.8）→ R-UCL 恰 {3}；均值 {11.5,10.5,11,12.25,11} 全在 X̄ 限
     * {11.25±2.7702} 内 → 无 Nelson 违规（纯 R 违规——R 判异独立增量 + 联合口径
     * 主图点标红用例）。σ_x̄=A2·R̄/3=0.9234、3σ=2.7702（与绘制限同口径）。
     */
    private static final double[] XBAR_R_SPIKE = {
            10, 12, 11, 13, 11, 10, 12, 9, 12, 11, 10, 11, 8, 8, 16, 17, 11, 12, 10, 11};

    /**
     * 自检样本 ⑧（14 点 = 2 组×7，n=7 下限有效用例）：组均值 {2, 10/7}、组极差
     * {14, 10}、X̄̄=12/7、R̄=12 → R 限 {12, 23.088, 0.912}（D3(7)=0.076&gt;0——
     * R hover 增下限行）；极差全 &gt; LCL 且 &lt; UCL、均值全在 X̄ 限 12/7±5.028 内 →
     * 无违规（纯 UI 形态用例）。
     */
    private static final double[] XBAR_N7 = {0, 0, 0, 0, 0, 0, 14, 0, 0, 0, 0, 0, 0, 10};

    /**
     * 自检样本 ⑨（W16-T3 固定限用例，10 点近 10 稳态）：派生通道 CL=10.04、MR̄=0.2、
     * σ̂≈0.1773（3σ̂≈0.532）——与 fixed(10,16,4) 反推 σ=2（3σ=6）两通道判异可区分
     * （13.5 点：派生 R1 违例 / fixed 不违例；30 点：两通道均 R1）。
     */
    private static final double[] FIXED_BASE = {10, 10.2, 9.9, 10.1, 10, 10.2, 9.8, 10.1, 10, 10};

    /** 自检辅助：数组拼接（末组不足丢弃用例的 +3 样本构造）。 */
    private static double[] withTail(double[] head, double... tail) {
        double[] out = new double[head.length + tail.length];
        System.arraycopy(head, 0, out, 0, head.length);
        System.arraycopy(tail, 0, out, head.length, tail.length);
        return out;
    }

    /** 自检辅助：当前系列名（I / X̄——模式切换后序列源探针）。 */
    String seriesName() {
        return series == null ? null : series.getName();
    }

    /** 自检辅助：当前系列第 i 值（I 模式 = 单值样本；子组模式 = 子组均值）。 */
    double seriesValue(int i) {
        return series.getValue(i);
    }

    /** tooltip 全文本拼接（判异断言用）。 */
    private static String tipText(HoverInfo h) {
        StringBuilder sb = new StringBuilder();
        for (TipRow r : h.tipRows) sb.append(r.name).append('=').append(r.value).append(';');
        return sb.toString();
    }

    /**
     * 自检辅助：恒返回固定违规下标集的自定义规则（id 定制；called 非 null 时在
     * violations 回调内置位——平线降级「组件不调用回调」断言用）。
     */
    private static CustomRule fixedRule(final String id, final boolean[] called, final int... idxs) {
        return new CustomRule() {
            public String id() {
                return id;
            }
            public List<Integer> violations(double[] v, double cl, double sigma) {
                if (called != null) called[0] = true;
                List<Integer> out = new ArrayList<Integer>();
                for (int i : idxs) out.add(i);
                return out;
            }
        };
    }

    /** (x,y) 半径 r 邻域内是否存在指定色像素（小图元探针，逐点采会漏）。 */
    private static boolean hasColorNear(BufferedImage img, int x, int y, Color c, int r) {
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int xx = x + dx, yy = y + dy;
                if (xx < 0 || yy < 0 || xx >= img.getWidth() || yy >= img.getHeight()) continue;
                int p = img.getRGB(xx, yy);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= 40
                        && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= 40
                        && Math.abs((p & 0xFF) - c.getBlue()) <= 40) return true;
            }
        }
        return false;
    }

    /** (x,y) 半径 r 邻域内是否存在红主导像素（R−max(G,B)≥30；1px 线/AA 不敏感）。 */
    private static boolean hasRedNear(BufferedImage img, int x, int y, int r) {
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int xx = x + dx, yy = y + dy;
                if (xx < 0 || yy < 0 || xx >= img.getWidth() || yy >= img.getHeight()) continue;
                int p = img.getRGB(xx, yy);
                int rr = (p >> 16) & 0xFF, gg = (p >> 8) & 0xFF, bb = p & 0xFF;
                if (rr - Math.max(gg, bb) >= 30) return true;
            }
        }
        return false;
    }

    /** 值 v 对应行 ±2 行带内的红主导墨像素数（控制线横贯探针）。 */
    private static int countRedInkBand(BufferedImage img, LinearScale vs, Rectangle plot, double v) {
        int cy = (int) Math.round(plot.y + plot.height * (1d - vs.normalize(v)));
        int n = 0;
        for (int dy = -2; dy <= 2; dy++) {
            int y = cy + dy;
            if (y < 0 || y >= img.getHeight()) continue;
            for (int x = Math.max(0, plot.x); x < Math.min(img.getWidth(), plot.x + plot.width); x++) {
                int p = img.getRGB(x, y);
                int rr = (p >> 16) & 0xFF, gg = (p >> 8) & 0xFF, bb = p & 0xFF;
                if (rr - Math.max(gg, bb) >= 30) n++;
            }
        }
        return n;
    }

    /** 区域内接近指定墨色的像素数（±40 通道容差、alpha≥200——文本/图元探针）。 */
    private static int countColorInRegion(BufferedImage img, Rectangle r, Color c) {
        int n = 0;
        for (int y = Math.max(0, r.y); y < Math.min(img.getHeight(), r.y + r.height); y++) {
            for (int x = Math.max(0, r.x); x < Math.min(img.getWidth(), r.x + r.width); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= 40
                        && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= 40
                        && Math.abs((p & 0xFF) - c.getBlue()) <= 40) n++;
            }
        }
        return n;
    }

    /** 逐像素一致（尺寸一致 + 全部 ARGB 相等）——showMr=false 基线回归探针（Ruling-2a）。 */
    private static boolean samePixels(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    /** 绘图区左上角条带内的深色文本墨迹像素数（角标探针；折线蓝/网格浅灰均不计）。 */
    private static int countDarkInRegion(BufferedImage img, Rectangle plot) {
        int n = 0;
        int x1 = Math.min(img.getWidth(), plot.x + 160);
        int y1 = Math.min(img.getHeight(), plot.y + 24);
        for (int y = Math.max(0, plot.y); y < y1; y++) {
            for (int x = Math.max(0, plot.x); x < x1; x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                int mx = Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF));
                if (mx < 120) n++;
            }
        }
        return n;
    }

    /** 自检辅助：当前值域（与绘制同源，复刻基类 plotY 公式所需）。 */
    double[] domainForTest() {
        return domain();
    }

    /** 自检辅助：基类 plotY 公式（值 → 绘图区像素 y）。 */
    int plotYForTest(LinearScale vs, Rectangle plot, double v) {
        return plotY(vs, plot, v);
    }

    private static BufferedImage render(AstControlChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) {
        new AstControlChart().selfCheck();
    }
}
