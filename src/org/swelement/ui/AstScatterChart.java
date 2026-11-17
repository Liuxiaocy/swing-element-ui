package org.swelement.ui;

import org.swelement.chart.LinearScale;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.framework.util.AstMessages;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * XY 散点图（V2 spec §6.2）：双值轴（niceTicks + 横竖网格）、系列色实心点（r=4）、
 * 可选气泡模式（第三维 size → 半径 4~14）、hover 最近点 tooltip、图例显隐。
 * 数据走 setXYData（XYSeries/XYChartData），布局/动画/hover/tooltip 框架复用 AstChart。
 * tween：新旧点集同长度时逐点插值，长度变化直接落终值（spec §6.2）。
 * <p>hover 语义（与 V1 类目轴不同）：{@link AstChart.HoverInfo#category} 对散点 =
 * 命中点在该系列内的点索引；{@link AstChart.HoverInfo#series} =
 * {@code xyData.getXYSeries()} 全量绝对系列索引（存在隐藏系列时可见序会错位，
 * 同 AstLineChart T5 评审裁定）。tooltip 标题为系列名。
 * <p>非有限值（NaN/±∞）数据点跳过绘制与命中：∞/NaN 入 niceTicks 产生 NaN 档、
 * formatTick 的 BigDecimal 拒绝非有限值（T3 雷达 dimMaxima 同源裁定）。
 * <p>V2+ 双 Y 轴（并行批 A）：{@link #setSeriesAxis(XYSeries, int)} 逐系列登记
 * 左主轴/右副轴（散点走 XYChartData/XYSeries，基类 setSeriesAxis(Series,int) 不适用，
 * 在子类内镜像基类 IdentityHashMap 登记语义）；副轴名称沿用基类
 * {@link AstChart#setSecondaryAxisName(String)}。副轴开启（存在可见副轴系列）时
 * 外层 plot 不动、绘图区内层收缩一个右轴带宽，主/副系列各自分域绘制与命中
 * （参考线只并入主轴域——镜像 AstLineChart/AstParetoChart 先例）；
 * 关闭时几何逐值同旧（零回归红线）。
 * <p>W16 实时流/显隐门面：{@link #appendPoint(int, double, double)} 追加点并经
 * XYChartData 变更通知驱动 tween 入场与重绘；{@link #setXYSeriesVisible(int, boolean)}
 * 为 {@code XYSeries.setVisible} 的组件级纯门面（基类 {@code setSeriesVisible} 对散点
 * 恒抛 no chart data 的可用化——行为变化随 T5 CHANGELOG 声明）。
 */
public class AstScatterChart extends AstChart {

    /** 点半径（px，非气泡）。 */
    private static final int POINT_R = 4;
    /** 气泡最小/最大半径（px）。 */
    private static final int BUBBLE_MIN = 4;
    private static final int BUBBLE_MAX = 14;
    /** tooltip 行名（评审批 D：可配置，默认中文；原硬编码 "x"/"y"/"size"）。 */
    private String tipLabelX = "X";
    /** tooltip Y 行名。 */
    private String tipLabelY = "Y";
    /** tooltip 气泡 size 行名。 */
    private String tipLabelSize = AstMessages.get("scatter.size");

    /**
     * 设置 tooltip 行名（评审批 D）。传 null 的槽位保持原值。
     *
     * @param x    X 行名（默认 "X"）
     * @param y    Y 行名（默认 "Y"）
     * @param size 气泡 size 行名（默认 "大小"）
     */
    public void setTipLabels(String x, String y, String size) {
        if (x != null) tipLabelX = x;
        if (y != null) tipLabelY = y;
        if (size != null) tipLabelSize = size;
    }

    /** hover 命中距离（px）。 */
    private static final int HIT_R = 12;
    /** 值域 padding 比例（同 AstLineChart 先例）。 */
    private static final double DOMAIN_PAD = 0.08;

    private XYChartData xyData;
    private boolean bubble;
    private final List<double[][]> lastTargets = new ArrayList<double[][]>();
    private List<double[][]> tweenFrom;
    private final List<double[][]> paintSnapshot = new ArrayList<double[][]>();

    /**
     * XYSeries → 值轴登记表（V2+ 双轴，并行批 A）：按 XYSeries 实例身份存储
     * （IdentityHashMap，与基类 Series 登记语义一致）——系列增删/重排后登记不串位。
     */
    private final java.util.IdentityHashMap<XYSeries, Integer> xySeriesAxis =
            new java.util.IdentityHashMap<XYSeries, Integer>();

    /**
     * 最近一次绘制的绘图区（V2+ 双轴：副轴开启时为按右轴带收缩的<b>内层</b>矩形，
     * 关闭时==外层 plot——AstLineChart/AstParetoChart 同款「外层不动 + 内层收缩」；
     * hover/brush 命中与 selfCheck 像素探针同源消费）。
     */
    private Rectangle innerPlot;

    private final XYChartData.XYDataListener dataListener = new XYChartData.XYDataListener() {
        /**
         * 数据变化监听：把当前点位快照为 tween 插值起点、关闭 tooltip、启动 tween 过渡并重绘。
         */
        public void dataChanged() {
            tweenFrom = lastTargets.isEmpty() ? null : snapshot(lastTargets);
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    /**
     * 创建空数据散点图（setXYData 后开始渲染）。
     */
    public AstScatterChart() { }

    /**
     * 用指定数据创建散点图（委托 setXYData 挂监听并触发入场）。
     *
     * @param d 散点数据（空安全——空数据绘制空态）
     */
    public AstScatterChart(XYChartData d) { setXYData(d); }

    /** 散点是 dataZoom 消费方（V5 T2 契约：支持者覆写 true，开启不抛）。 */
    @Override
    protected boolean supportsZoom() { return true; }

    // ==================== 轴范围钉死（W16 T1 轴范围族） ====================

    /**
     * 钉死 X 域覆盖（{@code setXRange} 写入）：null = auto 派生（既有行为零变化）；
     * 非 null = X 域精确为 {min, max}，并为 dataZoom 分数基准。
     */
    private double[] xRangeOverride;
    /**
     * 钉死值域覆盖（{@code setYRange} 写入）：null = auto 派生（既有行为零变化）；
     * 非 null = 主轴 y 域精确为 {min, max}。
     */
    private double[] yRangeOverride;

    /**
     * 钉死 X 域（W16 轴范围族）：X 域精确为 {@code [min, max]}——取代可见点极值派生
     * 全程（无 padding/退化外扩）；<b>钉死域为 dataZoom 分数基准</b>：zoomActive 时
     * X 域收缩为钉死域的窗口子域（窗口 = 钉死域起点 + 分数 × 钉死域宽度，既有
     * {@code domainForTest(true)} 收缩式不变、基准改为钉死域）；窗口外点不绘制/不命中、
     * 刷选索引保持全量绝对（既有口径不变）。
     *
     * @param min 域下端（须有限且 &lt; max）
     * @param max 域上端（须有限）
     * @throws IllegalArgumentException 当 min/max 非有限值（NaN/±∞），或 min ≥ max
     */
    public void setXRange(double min, double max) {
        xRangeOverride = checkedRange(min, max, "xRange");
        repaint();
    }

    /**
     * 钉死主轴值域（W16 轴范围族）：y 域精确为 {@code [min, max]}——取代派生全程
     * （极值统计、参考线折叠、±8% padding）；<b>钉死域与 niceTicks=精确</b>：比例尺域
     * 恰为 {@code [min, max]}，刻度仍按 {@code niceTicks(·,·,5)} 计算供网格/标签，但
     * <b>不复对 nice 首末刻度</b>（与 paintPlot/locateHover/hitTestBrush 既有的
     * {@code tickAlignedScale} 域对齐行为的契约差异）。Y 仅主轴：副轴
     * （{@code secondaryDomain}）独立派生域不涉；zoom 只收缩 x 域，y 域保持钉死全值
     * （既有口径）。
     * <p>「如何解除钉死」：Bar 同族以 {@link AstBarChart#setAutoRange()} 解除恢复派生；
     * 本类本波未设解除门面（钉死随实例生命周期持续，恢复 auto 派生请新建实例）——
     * 解除门面已登记长尾候选。
     *
     * @param min 域下端（须有限且 &lt; max）
     * @param max 域上端（须有限）
     * @throws IllegalArgumentException 当 min/max 非有限值（NaN/±∞），或 min ≥ max
     */
    public void setYRange(double min, double max) {
        yRangeOverride = checkedRange(min, max, "yRange");
        repaint();
    }

    /** 钉死域入参校验（非有限值与 min ≥ max 统一拒绝；消息含轴名与违规值）。 */
    private static double[] checkedRange(double min, double max, String axis) {
        if (Double.isNaN(min) || Double.isInfinite(min)
                || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException(axis + " must be finite: " + min + ", " + max);
        }
        if (min >= max) {
            throw new IllegalArgumentException(axis + " requires min < max: " + min + ", " + max);
        }
        return new double[]{min, max};
    }

    /** null = 清空（解挂监听）。非 null = 挂监听 + enter 入场。 */
    public void setXYData(XYChartData d) {
        if (xyData != null) xyData.removeListener(dataListener);
        xyData = d;
        lastTargets.clear();
        tweenFrom = null;
        hideChartTip();
        if (xyData != null) {
            xyData.addListener(dataListener);
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    /**
     * 读取绑定的散点数据模型。
     *
     * @return 当前 XYChartData（未绑定为 null）
     */
    public XYChartData getXYData() { return xyData; }

    // ==================== 实时流/显隐门面（W16 T2） ====================

    /**
     * 向指定系列追加一个数据点（W16 T2 实时流门面）：走 {@code XYSeries} 点集写入通道
     * （{@code addPoint} 为私有——本方法经 {@code setPoints} 全量克隆重写实现语义等价
     * 追加）并<b>触发 {@code XYChartData} 变更通知</b>——图表自挂的 dataListener 随之
     * 驱动 tween 入场（A_TWEEN：既有点同位插值、新点直接落终值）与重绘，免调用方手动
     * {@code fireChanged()}。
     * <p>非有限值（NaN/±∞）不另行校验：按既有 T3 口径跳过绘制与命中。
     * dataZoom 消费不受影响：窗口外新点不绘制/不命中（既有过滤对追加点同样生效）。
     *
     * @param series 系列索引（xyData 全量绝对序）
     * @param x      新点 X 值
     * @param y      新点 Y 值
     * @throws IllegalArgumentException    未绑定数据（{@code setXYData} 未调用），与基类
     *                                     {@code appendData} 同口径
     * @throws IndexOutOfBoundsException  {@code series} 越界（负值或 ≥ 系列数）
     */
    public void appendPoint(int series, double x, double y) {
        if (xyData == null) throw new IllegalArgumentException("no chart data");
        List<XYSeries> all = xyData.getXYSeries();
        if (series < 0 || series >= all.size()) {
            throw new IndexOutOfBoundsException(
                    "series index out of range [0," + (all.size() - 1) + "]: " + series);
        }
        XYSeries s = all.get(series);
        List<double[]> pts = s.getPoints();
        double[][] arr = new double[pts.size() + 1][];
        for (int i = 0; i < pts.size(); i++) arr[i] = pts.get(i);
        arr[pts.size()] = new double[]{x, y};
        s.setPoints(arr);
        xyData.fireChanged(); // dataListener：tweenFrom 快照 + hideChartTip + A_TWEEN + repaint
    }

    /**
     * 设置 XY 系列显隐（W16 T2 纯门面）：直写 {@code XYSeries.setVisible} 状态源——
     * 渲染/命中/图例全链已按可见性过滤（{@code paintPoints}/{@code visibleSeriesXY}/
     * {@code legendItems}），无「至少一个可见」守卫（与基类 {@code setSeriesVisible}
     * 纯门面同型；图例点击通道 {@code toggleXY} 保留守卫）。
     * <p><b>行为变化（随 T5 CHANGELOG 声明）</b>：基类 {@code setSeriesVisible} 对散点
     * 恒抛 {@code no chart data}（散点走 XYChartData、基类 data 恒 null）——本门面使
     * 组件级系列显隐对散点可用。
     *
     * @param idx     系列绝对序（0..系列数-1）
     * @param visible 是否可见
     * @throws IllegalArgumentException 未绑定数据，或 {@code idx} 越界（消息对齐基类
     *                                  {@code setSeriesVisible} 口径）
     */
    public void setXYSeriesVisible(int idx, boolean visible) {
        if (xyData == null) throw new IllegalArgumentException("no chart data");
        List<XYSeries> ss = xyData.getXYSeries();
        if (idx < 0 || idx >= ss.size()) {
            throw new IllegalArgumentException(
                    "series index out of range [0," + (ss.size() - 1) + "]: " + idx);
        }
        ss.get(idx).setVisible(visible);
        repaint();
    }

    /** 气泡模式开关（默认 false）：第三维 size → 半径 [BUBBLE_MIN, BUBBLE_MAX] 线性映射。 */
    public void setBubbleEnabled(boolean b) {
        bubble = b;
        repaint();
    }

    /**
     * 气泡模式是否启用。
     *
     * @return 启用返回 true
     */
    public boolean isBubbleEnabled() { return bubble; }

    // ==================== 双 Y 轴登记（V2+ 并行批 A，镜像基类 Series 登记语义） ====================

    /**
     * XYSeries → 值轴登记：0=左主轴（默认，未登记系列恒主轴），1=右副轴；其他值
     * IAE 附值；null → IAE。按 XYSeries 实例身份存储（IdentityHashMap，与基类
     * Series 登记语义一致——散点走 XYChartData/XYSeries，基类
     * {@code setSeriesAxis(Series,int)} 不适用，故在子类内镜像）。任意变更 →
     * repaint（外层 plot 布局不变，内层收缩由 paintPlot 承载，无需 revalidate）。
     * 副轴名称沿用基类 {@link AstChart#setSecondaryAxisName(String)}。
     *
     * @param s    目标系列（null → IAE）
     * @param axis 0=左主轴 / 1=右副轴
     * @throws IllegalArgumentException s 为 null 或 axis ∉ {0,1}（消息附违规值）
     */
    public void setSeriesAxis(XYSeries s, int axis) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        if (axis != 0 && axis != 1) {
            throw new IllegalArgumentException("axis must be 0 or 1: axis=" + axis);
        }
        xySeriesAxis.put(s, axis);
        repaint();
    }

    /** 系列值轴：0=左主轴。未登记 / null → 0（兜底主轴，与基类 getSeriesAxis 语义一致）。 */
    public int getSeriesAxis(XYSeries s) {
        Integer a = s == null ? null : xySeriesAxis.get(s);
        return a == null ? 0 : a.intValue();
    }

    /**
     * 是否存在可见副轴系列（XY 版 hasSecondarySeries）：xyData 非空且存在
     * {@code isVisible() && getSeriesAxis==1} 的系列。隐藏全部副轴系列后自动回落
     * 单轴（几何逐值回到 inner==plot，零回归口径）。
     */
    private boolean isScatterSecondary() {
        if (xyData == null) return false;
        for (XYSeries s : xyData.getXYSeries()) {
            if (s.isVisible() && getSeriesAxis(s) == 1) return true;
        }
        return false;
    }

    /** 最近一次绘制的绘图区（副轴开启时=内层收缩矩形；包私有，selfCheck 探针，
     *  AstLineChart 同款——与 paintPlot/locateHover 几何同源）。 */
    Rectangle innerPlotRect() { return innerPlot; }

    // 轴名称 API 由基类 AstChart.setAxisNames(String, String) 提供（原 setAxisLabels
    // 已上收基类——全部直角系轴图共用一套渲染与布局加成）。

    // ==================== 数据与 tween ====================

    /** 目标快照（每系列一个 double[][]，含隐藏系列）。 */
    private List<double[][]> snapshot(List<double[][]> src) {
        List<double[][]> out = new ArrayList<double[][]>();
        for (double[][] s : src) {
            double[][] copy = new double[s.length][];
            for (int i = 0; i < s.length; i++) copy[i] = s[i].clone();
            out.add(copy);
        }
        return out;
    }

    /**
     * 当前绘制快照：可见系列的点集（tween 同长度逐点插值；隐藏系列不在结果中）。
     * 同时把全部系列的原始目标值记录为下次 tween 起点（含隐藏系列）。
     * 注：XYSeries.getPoints() 元素为内部数组活引用——此处只读并 clone，不回写。
     */
    private List<double[][]> paintPoints() {
        paintSnapshot.clear();
        if (xyData == null) return paintSnapshot;
        float p = anim.getProgress(A_TWEEN);
        List<XYSeries> all = xyData.getXYSeries();
        for (int si = 0; si < all.size(); si++) {
            XYSeries s = all.get(si);
            if (!s.isVisible()) continue;
            List<double[]> pts = s.getPoints();
            double[][] arr = new double[pts.size()][];
            for (int i = 0; i < pts.size(); i++) {
                double[] cur = pts.get(i);
                double[] out = cur.clone();
                if (p < 1f && tweenFrom != null && si < tweenFrom.size()
                        && i < tweenFrom.get(si).length
                        && tweenFrom.get(si)[i].length == cur.length) {
                    double[] from = tweenFrom.get(si)[i];
                    for (int k = 0; k < cur.length; k++) out[k] = from[k] + (cur[k] - from[k]) * p;
                }
                arr[i] = out;
            }
            paintSnapshot.add(arr);
        }
        // 记录目标快照（供下次 tween 起点；含隐藏系列）
        lastTargets.clear();
        for (XYSeries s : all) {
            List<double[]> pts = s.getPoints();
            double[][] arr = new double[pts.size()][];
            for (int i = 0; i < pts.size(); i++) arr[i] = pts.get(i).clone();
            lastTargets.add(arr);
        }
        return paintSnapshot;
    }

    /** 与 paintPoints 同序的可见系列元数据。 */
    private List<XYSeries> visibleSeriesXY() {
        List<XYSeries> out = new ArrayList<XYSeries>();
        if (xyData == null) return out;
        for (XYSeries s : xyData.getXYSeries()) if (s.isVisible()) out.add(s);
        return out;
    }

    /** 系列比例尺选择（V2+ 双轴，镜像 AstLineChart）：副轴系列用副轴比例尺，其余恒主轴
     *  （secVs null = 副轴未开启，全量主轴——零回归口径）。 */
    private LinearScale scaleFor(XYSeries s, LinearScale vs, LinearScale secVs) {
        return (secVs != null && getSeriesAxis(s) == 1) ? secVs : vs;
    }

    // ==================== 绘制 ====================

    // 不覆写 getPreferredSize（原固定 480×320）：基类 preferredSize 自治（spec §9.5）
    // 统一供数——有界父内填满可用区、无父兜底 480×320，子类覆写会使自治失效。

    /**
     * 轴内边距：左 = Y 轴最宽刻度宽 + spaceXs，下 = X 轴刻度行高 + spaceXs（轴名称带由基类统一加成）。
     *
     * @param capFm 刻度字体度量
     * @return (左, 下) 内边距
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 左：Y 轴最宽刻度 + spaceXs；下：X 轴刻度行高 + spaceXs。
        // 轴名称带由基类 paintComponent 统一加成（setAxisNames）——本方法只管刻度带
        double[] yd = domainForTest(false);
        double[] yTicks = LinearScale.niceTicks(yd[0], yd[1], 5);
        int left = 0;
        if (yTicks.length > 1) {
            double step = yTicks[1] - yTicks[0];
            for (double t : yTicks) left = Math.max(left, capFm.stringWidth(LinearScale.formatTick(t, step)));
            left += theme().getSpaceXs();
        }
        return new Point(left, capFm.getHeight() + theme().getSpaceXs());
    }

    /**
     * 散点绘制：按可见系列在域内映射点位，入场/插值进度驱动渐显与位置插值；气泡模式把第三维线性映射为半径。
     *
     * @param g2 画布
     * @param plot 绘图区矩形
     * @param enterP 入场进度 0-1
     * @param tweenP 数据切换插值进度
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        if (xyData == null) return;
        List<double[][]> ps = paintPoints();
        List<XYSeries> series = visibleSeriesXY();
        if (ps.isEmpty()) return;
        double[] xd = domainForTest(true), yd = domainForTest(false);
        double[] xTicks = LinearScale.niceTicks(xd[0], xd[1], 5);
        double[] yTicks = LinearScale.niceTicks(yd[0], yd[1], 5);
        // 域对齐 nice 刻度（首尾重叠修复）：双值轴 X/Y 两侧刻度首末恰落绘图区边缘；
        // 钉死域（W16 T1）比例尺精确不复对 nice
        LinearScale xs = xRangeOverride != null ? new LinearScale(xd[0], xd[1])
                                                : tickAlignedScale(xd[0], xd[1]);
        LinearScale ys = yRangeOverride != null ? new LinearScale(yd[0], yd[1])
                                                : tickAlignedScale(yd[0], yd[1]);
        // 副轴（V2+ 双轴）：外层 plot 原样，内层收缩矩形承载全部图元与命中几何
        // ——关闭（无可见副轴系列）时 inner==plot，每个几何消费点逐值同旧（零回归红线）
        boolean hasSec = isScatterSecondary();
        LinearScale secVs = null;
        double[] secTicks = null;
        Rectangle inner = plot;
        if (hasSec) {
            double[] secDm = secondaryDomain(); // 副域不折参考线（家族口径：只并入主轴域）
            secTicks = LinearScale.niceTicks(secDm[0], secDm[1], 5);
            secVs = tickAlignedScale(secDm[0], secDm[1]);
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            inner = new Rectangle(plot.x, plot.y,
                    Math.max(1, plot.width - secondaryBandWidth(capFm, secTicks)), plot.height);
        }
        innerPlot = inner;
        paintYAxis(g2, inner, ys, yTicks); // 横网格 + 左刻度 + 底轴线 + 轴名称（基类）
        paintXValueAxis(g2, inner, xs, xTicks); // 竖网格 + 底刻度 + 左轴线（本类）
        if (hasSec) {
            // 右轴：与左轴同层——轴/网格后、参考线与系列前（基类 paintSecondaryYAxis 契约）
            paintSecondaryYAxis(g2, inner, secVs, secTicks);
        }
        paintReferenceLines(g2, inner, ys, enterP); // 参考线（横向，网格后、系列前；随入场淡入）
        float alpha = Math.max(0.15f, enterP); // 入场整体淡入（下限 0.15 保证可辨识）
        // 气泡半径映射的 size 域（可见点集 size 维最大值，仅取有限值）
        double sizeMax = 0d;
        for (double[][] arr : ps) {
            for (double[] p : arr) {
                if (p.length == 3 && isFinite(p[2])) sizeMax = Math.max(sizeMax, p[2]);
            }
        }
        for (int si = 0; si < ps.size(); si++) {
            XYSeries s = series.get(si);
            int absIdx = xyData.getXYSeries().indexOf(s);
            Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                    : palette().seriesColor(absIdx);
            Color fill = withAlpha(color, alpha);
            LinearScale scale = scaleFor(s, ys, secVs); // 系列自分域（主 ys / 副 secVs）
            for (int pi = 0; pi < ps.get(si).length; pi++) {
                double[] p = ps.get(si)[pi];
                // 非有限值（NaN/±∞）跳过绘制（T3 同源裁定；长度 <2 为防御）
                if (p.length < 2 || !isFinite(p[0]) || !isFinite(p[1])) continue;
                // 缩放窗口外（X 域外）点不画（V4 T8；y 域保持全量不过滤）——
                // 逐像素裁切虽也能挡住域外点，但气泡半径可回渗入域内，显式过滤兜底
                if (p[0] < xd[0] || p[0] > xd[1]) continue;
                int cx = plotX(xs, inner, p[0]);
                int cy = plotY(scale, inner, p[1]);
                int r = POINT_R;
                if (bubble && p.length == 3 && sizeMax > 0 && isFinite(p[2])) {
                    r = BUBBLE_MIN + (int) Math.round((BUBBLE_MAX - BUBBLE_MIN) * (p[2] / sizeMax));
                }
                // 命中点强调（评审批 D）：hover 点放大 r+2 并加系列色描边
                boolean hovered = hoverCategory == pi && hoverSeries == absIdx;
                int rr = hovered ? r + 2 : r;
                g2.setColor(fill);
                g2.fillOval(cx - rr, cy - rr, rr * 2, rr * 2);
                if (hovered) {
                    g2.setColor(color);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawOval(cx - rr, cy - rr, rr * 2, rr * 2);
                }
            }
        }
    }

    /**
     * hover 命中最近数据点（副轴开启时命中界为内层收缩矩形，右刻度带不命中）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中点信息；未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        if (xyData == null) return null;
        // 副轴开启时命中界=内层收缩矩形（右刻度带不命中，AstLineChart 同款）；
        // 关闭时 innerPlot==lastPlot 逐值同旧；未绘制过回退 lastPlotRect
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (plot == null) return null;
        List<double[][]> ps = paintPoints();
        List<XYSeries> series = visibleSeriesXY();
        if (ps.isEmpty()) return null;
        double[] xd = domainForTest(true), yd = domainForTest(false);
        // 与 paintPlot 同源（域对齐 nice 刻度；钉死域精确不复对 nice，W16 T1）——
        // 像素口径一致（V3 T6 一致性纪律）；副轴开启时副轴系列按副域取 y（各系列自分域，
        // spec §5 家族口径）
        LinearScale xs = xRangeOverride != null ? new LinearScale(xd[0], xd[1])
                                                : tickAlignedScale(xd[0], xd[1]);
        LinearScale ys = yRangeOverride != null ? new LinearScale(yd[0], yd[1])
                                                : tickAlignedScale(yd[0], yd[1]);
        LinearScale secVs = null;
        if (isScatterSecondary()) {
            double[] secDm = secondaryDomain();
            secVs = tickAlignedScale(secDm[0], secDm[1]);
        }
        // 最近点命中（欧氏距离 ≤ HIT_R；气泡不放大命中区——spec §6.2 固定 HIT_R）
        int bestSi = -1, bestPi = -1;
        double bestDist = HIT_R;
        for (int si = 0; si < ps.size(); si++) {
            LinearScale scale = scaleFor(series.get(si), ys, secVs);
            for (int pi = 0; pi < ps.get(si).length; pi++) {
                double[] p = ps.get(si)[pi];
                if (p.length < 2 || !isFinite(p[0]) || !isFinite(p[1])) continue; // 非有限值不命中
                if (p[0] < xd[0] || p[0] > xd[1]) continue; // 缩放窗口外点不命中（V4 T8）
                int cx = plotX(xs, plot, p[0]);
                int cy = plotY(scale, plot, p[1]);
                double dist = Math.hypot(px - cx, py - cy);
                if (dist < bestDist) { bestDist = dist; bestSi = si; bestPi = pi; }
            }
        }
        if (bestSi < 0) return null;
        XYSeries s = series.get(bestSi);
        double[] p = ps.get(bestSi)[bestPi];
        List<TipRow> rows = new ArrayList<TipRow>();
        Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                : palette().seriesColor(xyData.getXYSeries().indexOf(s));
        // 评审批 D：tooltip 行名可配置（原硬编码英文 "x"/"y"/"size"，全库中文语境）
        rows.add(new TipRow(color, tipLabelX, LinearScale.formatTick(p[0], 0.001d)));
        rows.add(new TipRow(color, tipLabelY, LinearScale.formatTick(p[1], 0.001d)));
        // size 行仅有限值（BigDecimal 拒绝 NaN/±∞，防 NFE）
        if (p.length == 3 && isFinite(p[2])) {
            rows.add(new TipRow(color, tipLabelSize, LinearScale.formatTick(p[2], 0.001d)));
        }
        // category = 点在系列内的索引；series = xyData 全量绝对索引（类 javadoc）
        return new HoverInfo(bestPi, xyData.getXYSeries().indexOf(s), s.getName(), rows);
    }

    /** 自检专用：转调 locateHover。 */
    HoverInfo locateHoverForTest(int px, int py) { return locateHover(px, py); }

    // ==================== 绘制辅助 ====================

    private FontMetrics capFm(Graphics2D g2) { return g2.getFontMetrics(theme().getFontCaption()); }

    /** 值有限（非 NaN/±∞）——数据点可绘制/可命中的门槛（T3 同源裁定）。 */
    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    /** 竖网格线 + 底部刻度 + 左轴线（双值轴 X 侧；Y 侧网格/刻度由基类 paintYAxis 承担）。 */
    private void paintXValueAxis(Graphics2D g2, Rectangle plot, LinearScale xs, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = capFm(g2);
        int gap = theme().getSpaceXs();
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int x = plotX(xs, plot, t);
            if (x > plot.x) g2.drawLine(x, plot.y, x, plot.y + plot.height);
        }
        g2.setColor(theme().getBorderBase());
        g2.drawLine(plot.x, plot.y, plot.x, plot.y + plot.height); // 左轴线
        g2.setColor(axisTextColor(theme()));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            // 下移滑块带条带（V4 T8）：标签保持 zoom 关闭时的绝对位置，不被 band 覆盖
            g2.drawString(label, plotX(xs, plot, t) - lw / 2f,
                    plot.y + plot.height + zoomBandStripHeight() + gap + fm.getAscent());
        }
    }

    private int plotX(LinearScale xs, Rectangle plot, double v) {
        return (int) Math.round(plot.x + xs.normalize(v) * plot.width);
    }

    /** withAlpha 私有副本（基类同名方法为 private 不可见，V1 同款处理）。 */
    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    /**
     * 系列级图例：每可见 XYSeries 一项（色为生效色，点击切换显隐）。
     *
     * @return 图例项列表（无数据为空表）
     */
    @Override
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        if (xyData == null) return items;
        List<XYSeries> list = xyData.getXYSeries();
        for (int i = 0; i < list.size(); i++) {
            final XYSeries s = list.get(i);
            items.add(new LegendItem(s.getName(), effectiveColorXY(s, i), s.isVisible(),
                    new Runnable() { public void run() { toggleXY(s); } }));
        }
        return items;
    }

    /** 系列生效色：显式覆盖色 > 色板按绝对系列序号。 */
    private Color effectiveColorXY(XYSeries s, int absoluteIdx) {
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : palette().seriesColor(absoluteIdx);
    }

    /** 图例点击切换显隐（保留至少一个可见系列；名称匹配 startLegendFade）。 */
    private void toggleXY(XYSeries s) {
        boolean target = !s.isVisible();
        if (!target) {
            int vis = 0;
            for (XYSeries o : xyData.getXYSeries()) if (o.isVisible()) vis++;
            if (vis <= 1) return; // 至少保留一个可见系列
        }
        startLegendFade(s.getName(), !target);
        s.setVisible(target);
        repaint();
    }

    // ==================== 值域（自检共用） ====================

    /**
     * 指定轴值域：可见点 min/max ±8% padding；极值相等时对称外扩（±|v|×0.1+1，
     * 同 AstLineChart 先例）。isX=true 取 p[0]，否则 p[1]。
     * 非有限值（NaN/±∞）当无数据跳过：∞/NaN 入 niceTicks 产生 NaN 档（T3 同源裁定）。
     * <p>V2+ 双轴：y 域（isX=false）只并主轴（axis 0）可见系列——未登记副轴时
     * 主轴系列=全量可见（逐值同旧，零回归）；参考线只并入主轴域（家族口径）。
     * <p>V4 T8 dataZoom：X 域在 zoomActive() 时收缩为窗口子域
     * （xmin' = xmin + (xmax−xmin)·zoom.start，y 域保持全量）。paintPlot 与
     * locateHover 共用本方法——paint/locate 域口径天然一致（V3 T6 一致性纪律）。
     */
    double[] domainForTest(boolean isX) {
        // 钉死域（W16 T1）：精确 {min,max} 取代派生全程（无 padding/无参考线折叠/无退化
        // 外扩）；x 域在 zoomActive 时收缩为钉死域的窗口子域（分数基准=钉死域，既有
        // 收缩式不变）
        double[] pinned = isX ? xRangeOverride : yRangeOverride;
        if (pinned != null) {
            if (isX && zoomActive()) {
                double s = getZoom().getStart(), e = getZoom().getEnd();
                double span = pinned[1] - pinned[0];
                return new double[]{pinned[0] + span * s, pinned[0] + span * e};
            }
            return pinned;
        }
        double dmin = Double.MAX_VALUE, dmax = -Double.MAX_VALUE;
        if (xyData != null) {
            for (XYSeries s : xyData.getXYSeries()) {
                if (!s.isVisible()) continue;
                // 主轴域只并主轴系列（V2+ 双轴分域：量纲差异系列不互相压扁量程）
                if (!isX && getSeriesAxis(s) != 0) continue;
                for (double[] p : s.getPoints()) {
                    if (p.length < 2) continue;
                    double v = isX ? p[0] : p[1];
                    if (Double.isNaN(v) || Double.isInfinite(v)) continue;
                    dmin = Math.min(dmin, v);
                    dmax = Math.max(dmax, v);
                }
            }
        }
        if (dmin > dmax) return new double[]{0d, 1d};
        if (!isX) {
            double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入 y 域（P1-D①）
            dmin = folded[0];
            dmax = folded[1];
        }
        if (dmax - dmin < 1e-12) {
            dmin -= Math.abs(dmin) * 0.1d + 1d;
            dmax += Math.abs(dmax) * 0.1d + 1d;
        }
        double pad = (dmax - dmin) * DOMAIN_PAD;
        double[] out = new double[]{dmin - pad, dmax + pad};
        if (isX && zoomActive()) {
            double s = getZoom().getStart(), e = getZoom().getEnd();
            double x0 = out[0], span = out[1] - out[0];
            out = new double[]{x0 + span * s, x0 + span * e};
        }
        return out;
    }

    /**
     * 副轴值域（V2+ 双轴，镜像 AstLineChart.secondaryDomain）：副轴（axis 1）可见系列
     * y 极值 ± DOMAIN_PAD，不强制 0 基线；参考线不折（家族口径：参考线只并入主轴域）；
     * 退化规则与主域逐值相同（无有效值 {0,1}、全等值 ±|v|×0.1+1）。
     */
    private double[] secondaryDomain() {
        double dmin = Double.MAX_VALUE, dmax = -Double.MAX_VALUE;
        if (xyData != null) {
            for (XYSeries s : xyData.getXYSeries()) {
                if (!s.isVisible() || getSeriesAxis(s) != 1) continue;
                for (double[] p : s.getPoints()) {
                    if (p.length < 2) continue;
                    double v = p[1];
                    if (Double.isNaN(v) || Double.isInfinite(v)) continue;
                    dmin = Math.min(dmin, v);
                    dmax = Math.max(dmax, v);
                }
            }
        }
        if (dmin > dmax) return new double[]{0d, 1d}; // 无有效值（空系列/全 NaN）
        if (dmax - dmin < 1e-12) {
            // 全部等值：上下各扩 10%+1，避免退化 domain（normalize 恒 0.5）
            dmin -= Math.abs(dmin) * 0.1d + 1d;
            dmax += Math.abs(dmax) * 0.1d + 1d;
        }
        double pad = (dmax - dmin) * DOMAIN_PAD;
        return new double[]{dmin - pad, dmax + pad};
    }

    /** paint 后查询 X 轴值域（自检用）。 */
    double[] xDomainForTest() { return domainForTest(true); }

    /** paint 后查询 Y 轴值域（自检用）。 */
    double[] yDomainForTest() { return domainForTest(false); }

    /**
     * 自检辅助：值域对齐 nice 刻度后的比例尺域端点 {first, last}——与 paintPlot/
     * locateHover 的 {@link AstChart#tickAlignedScale} 同一口径（像素探针复算用）。
     */
    private static double[] alignedEnds(double[] dm) {
        double[] t = LinearScale.niceTicks(dm[0], dm[1], 5);
        return t.length > 1 ? new double[]{t[0], t[t.length - 1]} : new double[]{dm[0], dm[1]};
    }

    // ==================== 框选刷选 Brush（V5 T9） ====================

    /**
     * 刷选命中（spec §6.2）：遍历当前绘制快照中的可见点（与 {@link #paintPlot}/
     * {@link #locateHover} 同源——zoom 开启时 X 域外点先行过滤，即「zoom 裁剪后」口径；
     * V2+ 双轴：副轴开启时选区裁剪与命中按内层收缩矩形计算，右刻度带不命中），
     * 点像素落入选区即收集。selection 为组件坐标，先按 {@link #innerPlotRect()} 裁剪再判断
     * （与选区绘制同一坐标系，T3 一致性教训）。
     * <p>返回索引为 <b>xyData 全量下标</b>：全部系列（含隐藏系列）点集展平后的绝对序号
     * （各系列点数为后续系列基址）——不随缩放窗口/图例显隐重排，与 T5 hoverSeries
     * 绝对索引、T8 hitTestBrush 一致性纪律同源。非有限值（NaN/±∞）点与长度 &lt; 2 的
     * 防御性跳过，与 {@link #paintPlot} 不绘制的点保持同区。
     */
    @Override
    protected List<Integer> hitTestBrush(Rectangle selection) {
        List<Integer> out = new ArrayList<Integer>();
        // 副轴开启时命中界=内层收缩矩形（右刻度带不命中，AstLineChart 同款）；
        // 关闭时 innerPlot==lastPlot 逐值同旧；未绘制过回退 lastPlotRect
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (xyData == null || plot == null || selection == null) return out;
        Rectangle sel = selection.intersection(plot); // 组件坐标选区按 plot 裁剪
        if (sel.isEmpty()) return out;
        List<double[][]> ps = paintPoints();
        if (ps.isEmpty()) return out;
        double[] xd = domainForTest(true), yd = domainForTest(false);
        // 与 paintPlot 同源（域对齐 nice 刻度；钉死域精确不复对 nice，W16 T1）——
        // 像素口径一致（V3 T6 一致性纪律）；副轴开启时副轴系列按副域取 y（各系列自分域）
        LinearScale xs = xRangeOverride != null ? new LinearScale(xd[0], xd[1])
                                                : tickAlignedScale(xd[0], xd[1]);
        LinearScale ys = yRangeOverride != null ? new LinearScale(yd[0], yd[1])
                                                : tickAlignedScale(yd[0], yd[1]);
        LinearScale secVs = null;
        if (isScatterSecondary()) {
            double[] secDm = secondaryDomain();
            secVs = tickAlignedScale(secDm[0], secDm[1]);
        }
        int base = 0; // 当前系列在全量点空间的基址（含隐藏系列点数累加）
        int vi = 0;   // 可见系列在 ps 中的序
        for (XYSeries s : xyData.getXYSeries()) {
            if (s.isVisible()) {
                double[][] arr = ps.get(vi++);
                LinearScale scale = scaleFor(s, ys, secVs);
                for (int pi = 0; pi < arr.length; pi++) {
                    double[] p = arr[pi];
                    if (p.length < 2 || !isFinite(p[0]) || !isFinite(p[1])) continue;
                    if (p[0] < xd[0] || p[0] > xd[1]) continue; // 缩放窗口外不命中（与 paint/locate 同口径）
                    if (sel.contains(plotX(xs, plot, p[0]), plotY(scale, plot, p[1]))) {
                        out.add(base + pi);
                    }
                }
            }
            base += s.getPoints().size();
        }
        return out;
    }

    /**
     * 与 {@link #hitTestBrush} 索引同序的坐标明细：数据值 {@code double[]{x, y}}
     * （数据坐标，与 tooltip X/Y 行同口径；size 维不携带）。
     * <b>brushPoints 不得返回 null</b>（T8 评审遗留裁定）：空命中/空入参恒返回空列表。
     */
    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        List<double[]> out = new ArrayList<double[]>();
        if (indices == null || indices.isEmpty() || xyData == null) return out;
        int base = 0;
        int k = 0; // indices 为 hitTestBrush 的升序输出，单趟展平遍历解码
        List<XYSeries> all = xyData.getXYSeries();
        for (int si = 0; si < all.size() && k < indices.size(); si++) {
            List<double[]> pts = all.get(si).getPoints();
            for (int pi = 0; pi < pts.size() && k < indices.size(); pi++) {
                if (indices.get(k) == base + pi) {
                    double[] p = pts.get(pi);
                    // 防御：XYSeries 恒 {x,y} 或 {x,y,size}，长度 < 2 不可达
                    out.add(p.length >= 2 ? new double[]{p[0], p[1]}
                                          : new double[]{Double.NaN, Double.NaN});
                    k++;
                }
            }
            base += pts.size();
        }
        return out;
    }

    // ==================== 自检 ====================

    /**
     * 自检：禁动画后对散点/气泡渲染、hover 命中与刷选联动执行断言。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck();
        // 构造在禁用动画后（A_ENTER 竞态教训：禁用下 go() 同步落 to=1，确定性）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            XYChartData data = sample(); // 两系列：A(3点 {x,y}) B(2点 {x,y,size})
            AstScatterChart sc = new AstScatterChart(data);
            sc.setSize(480, 320);
            render(sc);

            // ① 点位像素：系列 A 第 0 点 (10, 20) 应落在其归一化坐标附近
            //（域对齐 nice 刻度后，像素比例尺域 = niceTicks 首末刻度——alignedEnds 同式）
            Rectangle plot = sc.lastPlotRect();
            double[] xd = sc.xDomainForTest(), yd = sc.yDomainForTest();
            double[] xe = alignedEnds(xd), ye = alignedEnds(yd);
            double nx = (10d - xe[0]) / (xe[1] - xe[0]);
            double ny = (20d - ye[0]) / (ye[1] - ye[0]);
            int px = (int) (plot.x + nx * plot.width);
            int py = (int) (plot.y + (1 - ny) * plot.height);
            assert hasColorNear(img(), px, py, colorOf(sc, 0), 6) : "数据点 (10,20) 附近应有系列 A 色";

            // ② 气泡：开气泡后 size 大的点着色像素更多
            int plainCount = countColor(render(sc), colorOf(sc, 1));
            sc.setBubbleEnabled(true);
            int bubbleCount = countColor(render(sc), colorOf(sc, 1));
            assert bubbleCount > plainCount : "气泡模式 B 系列着色应更多, plain=" + plainCount + " bubble=" + bubbleCount;
            sc.setBubbleEnabled(false);

            // ③ 轴名称（基类 API）：设置后绘图区左/下各收缩一个名称带（caption 高 + 间距，
            // 基类 paintComponent 统一加成；子类 axisInsets 只管刻度带），渲染不抛异常；
            // 清除后布局复原（默认 null 零变化由基类 ① 布局断言覆盖）
            java.awt.Graphics2D tmpG = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
            FontMetrics fmC = tmpG.getFontMetrics(theme().getFontCaption());
            tmpG.dispose();
            render(sc);
            Rectangle ins0 = sc.lastPlotRect();
            sc.setAxisNames("月份", "销量");
            render(sc);
            Rectangle ins1 = sc.lastPlotRect();
            int nameBand = fmC.getHeight() + theme().getSpaceXs();
            assert ins1.x - ins0.x == nameBand : "y 轴名应使绘图区右移一个名称带, got "
                    + (ins1.x - ins0.x) + " exp " + nameBand;
            assert ins0.height - ins1.height == nameBand : "x 轴名应使绘图区缩短一个名称带";
            assert "月份".equals(sc.getXAxisName()) && "销量".equals(sc.getYAxisName())
                    : "轴名 getter 应回读";
            sc.setAxisNames(null, null);
            render(sc);
            Rectangle ins2 = sc.lastPlotRect();
            assert ins2.x == ins0.x && ins2.height == ins0.height : "清除轴名后布局应复原";

            // ③b（V4 T1）轴名带与刻度带 x 区间分离：修复前轴名紧贴绘图区左缘、与右对齐刻度数字
            // 同带（重叠宽 = capFm 高度）；修复后轴名（旋转后占一个 ascent 宽）应整体位于
            // 最左刻度数字左缘之左，且像素上刻度带左侧应有轴名墨水（修复前该区域无文字）
            sc.setAxisNames("月份", "销量");
            BufferedImage imS = render(sc);
            plot = sc.lastPlotRect();
            double[] ydS = sc.yDomainForTest();
            double[] yTS = LinearScale.niceTicks(ydS[0], ydS[1], 5);
            int tickWS = 0;
            if (yTS.length > 1) {
                double stepS = yTS[1] - yTS[0];
                for (double t : yTS) tickWS = Math.max(tickWS, fmC.stringWidth(LinearScale.formatTick(t, stepS)));
            }
            int nameX = plot.x - theme().getSpaceXs() - tickWS - theme().getSpaceXs()
                    - fmC.getAscent() + 2; // 与 paintAxisLabels 修复后 x 同式
            int tickLeftEdge = plot.x - theme().getSpaceXs() - tickWS; // 最左刻度数字左缘
            assert nameX + fmC.getAscent() / 2 <= tickLeftEdge
                    : "轴名带应在刻度带左侧（不重叠）, nameX=" + nameX + " tickLeftEdge=" + tickLeftEdge;
            // 像素复核：绘图区垂直中段、刻度带再左一个间距的区域内应有轴名墨水
            //（该区域只有旋转的 y 轴名：y 刻度数字在右侧、x 刻度在绘图区下方、图例在绘图区上方）
            boolean labelInk = false;
            int yMid0 = plot.y + plot.height / 4, yMid1 = plot.y + plot.height * 3 / 4;
            for (int yy = yMid0; yy <= yMid1 && !labelInk; yy++)
                for (int xx = 0; xx < tickLeftEdge - theme().getSpaceXs() && !labelInk; xx++)
                    labelInk = colorNear(imS, xx, yy, axisTextColor(theme()), 60);
            assert labelInk : "刻度带左侧应有旋转轴名墨水";
            sc.setAxisNames(null, null);

            // ④ 图例隐藏 B 后其点消失
            int beforeB = countColor(render(sc), colorOf(sc, 1));
            data.getXYSeries().get(1).setVisible(false);
            int afterB = countColor(render(sc), colorOf(sc, 1));
            assert beforeB > 0 && afterB == 0 : "隐藏 B 后其点应消失";
            data.getXYSeries().get(1).setVisible(true);

            // ④b 图例 onToggle（toggleXY 路径）：可隐藏/恢复，且唯一可见系列不可被隐藏
            sc.legendItems().get(1).onToggle.run(); // 隐藏 B
            assert !data.getXYSeries().get(1).isVisible() : "图例 onToggle 应隐藏 B";
            sc.legendItems().get(0).onToggle.run(); // A 为唯一可见 → 应被忽略
            assert data.getXYSeries().get(0).isVisible() : "唯一可见系列不可被隐藏";
            sc.legendItems().get(1).onToggle.run(); // 恢复 B
            assert data.getXYSeries().get(1).isVisible() : "再次 onToggle 应恢复 B";

            // ⑤ hover 命中：最近点 tooltip 行含 x/y，series 为绝对索引
            render(sc);
            plot = sc.lastPlotRect();
            // 用系列 A 第 1 点 (25, 40) 的屏幕坐标模拟命中（域对齐：比例尺域 = 刻度首末）
            double nx2 = (25d - xe[0]) / (xe[1] - xe[0]);
            double ny2 = (40d - ye[0]) / (ye[1] - ye[0]);
            HoverInfo hit = sc.locateHoverForTest(
                    (int) (plot.x + nx2 * plot.width), (int) (plot.y + (1 - ny2) * plot.height));
            assert hit != null : "(25,40) 附近应命中数据点";
            assert hit.series == 0 : "命中应属系列 A（绝对索引 0）";
            boolean hasX = false, hasY = false;
            for (TipRow row : hit.tipRows) {
                if (row.name.equals("X")) hasX = true;
                if (row.name.equals("Y")) hasY = true;
            }
            assert hasX && hasY : "tooltip 应含 X/Y 行（评审批 D 中文行名）";

            // ⑥ 空数据 / 单点域安全
            render(new AstScatterChart());
            XYChartData single = new XYChartData();
            single.addXYSeries(new XYSeries("S", new double[]{7, 7}));
            AstScatterChart s1 = new AstScatterChart(single);
            s1.setSize(480, 320);
            render(s1); // 极值相等对称外扩，不抛异常

            // ⑥b 非有限值（NaN/±∞）点：跳过绘制与命中，不抛异常（T3 dimMaxima 同源裁定）
            XYChartData inf = new XYChartData();
            inf.addXYSeries(new XYSeries("INF",
                    new double[]{Double.NaN, 20}, new double[]{30, Double.POSITIVE_INFINITY}));
            AstScatterChart infChart = new AstScatterChart(inf);
            infChart.setSize(480, 320);
            render(infChart); // 绘制路径不抛异常（formatTick 拒绝非有限值）
            Rectangle infPlot = infChart.lastPlotRect();
            assert infChart.locateHoverForTest(infPlot.x + infPlot.width / 2,
                    infPlot.y + infPlot.height / 2) == null : "非有限值点不应命中";

            // ⑥c 2000 点性能探针（V3 spec §9：完成 + 上限断言 + 耗时打印供观测）
            XYChartData big = new XYChartData();
            double[] bx = new double[2000], by = new double[2000];
            for (int i = 0; i < 2000; i++) {
                bx[i] = i;
                by[i] = (i * 37) % 100;
            }
            big.addXYSeries(new XYSeries("BIG", toPoints(bx, by)));
            AstScatterChart bigChart = new AstScatterChart(big);
            bigChart.setSize(480, 320);
            long t0 = System.nanoTime();
            BufferedImage bigImg = render(bigChart);
            long costMs = (System.nanoTime() - t0) / 1_000_000L;
            System.out.println("  scatter 2000-point render: " + costMs + " ms");
            assert costMs < 500 : "2000 点渲染应 < 500ms, got " + costMs + "ms";
            assert bigImg.getWidth() == 480 : "渲染完成";

            // ⑥d（V4 T8）dataZoom：X domain 收缩为窗口子域，域外点不画不命中；y 域保持全量。
            // 样本 X 全量域≈[7.6,42.4]，窗 [0.5,1] → 收缩域≈[25,42.4]：左半域外点
            // (10,20)/(15,30) 不绘制，域内点 (40,15) 正常。
            double[] ydFull = sc.yDomainForTest();
            // ⑥d-0（V5 T2）消费方契约：散点支持 zoom——setZoomEnabled(true) 不抛
            boolean zoomThrew = false;
            try { sc.setZoomEnabled(true); } catch (IllegalArgumentException e) { zoomThrew = true; }
            assert !zoomThrew : "散点应支持 zoom（setZoomEnabled(true) 不抛）";
            sc.getZoom().setRange(0.5, 1.0);
            BufferedImage imgZ = render(sc);
            Rectangle zp = sc.lastPlotRect();
            double[] xdZ = sc.xDomainForTest();
            double[] ydZ = sc.yDomainForTest();
            assert ydZ[0] == ydFull[0] && ydZ[1] == ydFull[1] : "y 域应保持全量";
            assert xdZ[0] > xd[0] && Math.abs(xdZ[1] - xd[1]) < 1e-9
                    : "X domain 左缘应收缩为窗口子域, got [" + xdZ[0] + "," + xdZ[1] + "] exp≤" + xd[0];
            // 域外点 (10,20)：其原域像素位不应再有系列 A 色（domain 收缩后该点被过滤）
            int leftPx = (int) (zp.x + (10d - xe[0]) / (xe[1] - xe[0]) * zp.width);
            double[] yeZ = alignedEnds(yd);
            int leftPy = (int) (zp.y + (1 - (20d - yeZ[0]) / (yeZ[1] - yeZ[0])) * zp.height);
            assert !hasColorNear(imgZ, leftPx, leftPy, colorOf(sc, 0), 8) : "域外点 (10,20) 不应绘制";
            // 域内点 (40,15) 仍在（用收缩域的刻度对齐端点求其屏幕位），且可命中
            double[] xeZ = alignedEnds(xdZ);
            double nx40 = (40d - xeZ[0]) / (xeZ[1] - xeZ[0]);
            int rightPx = (int) (zp.x + nx40 * zp.width);
            int rightPy = (int) (zp.y + (1 - (15d - yeZ[0]) / (yeZ[1] - yeZ[0])) * zp.height);
            assert hasColorNear(imgZ, rightPx, rightPy, colorOf(sc, 0), 8) : "域内点 (40,15) 应绘制";
            assert sc.locateHoverForTest(leftPx, leftPy) == null : "域外点不应命中";
            HoverInfo hz = sc.locateHoverForTest(rightPx, rightPy);
            assert hz != null && hz.series == 0 : "域内点应命中系列 A";
            // zoom 关闭回归：域外点恢复绘制（plot 高度还原 → 先渲染再取布局，
            // 探针 y 按还原后布局重算；x 不变——zoom 只缩减 plot 高度）
            sc.setZoomEnabled(false);
            BufferedImage imgOff = render(sc);
            Rectangle zoff = sc.lastPlotRect();
            int leftPyOff = (int) (zoff.y + (1 - (20d - ye[0]) / (ye[1] - ye[0])) * zoff.height);
            assert hasColorNear(imgOff, leftPx, leftPyOff, colorOf(sc, 0), 8)
                    : "关闭 zoom 后 (10,20) 应恢复绘制";

            // ⑥e（V5 T9）brush 消费：dispatchEvent 真实拖拽 → 回调收到全量绝对索引与数据坐标；
            // zoom 并存时选区只命中窗口内点（索引仍为全量绝对下标，不随窗口重排）
            sc.setBrushEnabled(true);
            render(sc);
            Rectangle bPlot = sc.lastPlotRect();
            final int[] selCalls = {0};
            final List<Integer> selIdx = new ArrayList<Integer>();
            final List<double[]> selPts = new ArrayList<double[]>();
            AstChart.BrushListener bl = new AstChart.BrushListener() {
                /**
                 * 自检刷选探针：记录选中下标集与点位集。
                 *
                 * @param idx 选中的点下标集
                 * @param pts 选中的点坐标集
                 */
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    selCalls[0]++;
                    selIdx.clear();
                    selIdx.addAll(idx);
                    selPts.clear();
                    selPts.addAll(pts);
                }
                /**
                 * 自检刷选清除探针：空实现（本探针不断言清除路）。
                 */
                public void brushCleared() { }
            };
            sc.addBrushListener(bl);
            long stamp = System.currentTimeMillis();
            int mods = MouseEvent.BUTTON1_DOWN_MASK;
            // 全 plot 选区（两角各内缩 2px；数据点距 plot 边缘 ≥8% padding，必在选区内）：
            // zoom 关闭 → 全部 5 点命中，索引为 xyData 全量下标（A:0-2 / B:3-4）
            dragBrush(sc, stamp, mods, bPlot.x + 2, bPlot.y + 2,
                    bPlot.x + bPlot.width - 2, bPlot.y + bPlot.height - 2);
            assert selCalls[0] == 1 : "release 应触发一次 brushSelected, got " + selCalls[0];
            assert selIdx.equals(java.util.Arrays.asList(0, 1, 2, 3, 4))
                    : "全 plot 选区应命中全部 5 点的全量绝对索引, got " + selIdx;
            assert selPts.size() == 5 : "坐标明细应与索引同长, got " + selPts.size();
            assert selPts.get(0)[0] == 10d && selPts.get(0)[1] == 20d
                    : "索引 0 坐标应为数据值 (10,20), got " + selPts.get(0)[0] + "," + selPts.get(0)[1];
            assert selPts.get(3)[0] == 15d && selPts.get(3)[1] == 30d
                    : "索引 3（B 首点）坐标应为数据值 (15,30)（size 维不携带）, got "
                      + selPts.get(3)[0] + "," + selPts.get(3)[1];
            // zoom 并存：窗口 [0.25,1] → X 域外 (10,20)/(15,30) 不命中，命中索引仍全量绝对（1,2,4）
            sc.setZoomEnabled(true);
            sc.getZoom().setRange(0.25, 1.0);
            render(sc);
            Rectangle bPlotZ = sc.lastPlotRect();
            dragBrush(sc, stamp, mods, bPlotZ.x + 2, bPlotZ.y + 2,
                    bPlotZ.x + bPlotZ.width - 2, bPlotZ.y + bPlotZ.height - 2);
            assert selCalls[0] == 2 : "zoom 下 release 应再次触发 brushSelected, got " + selCalls[0];
            assert selIdx.equals(java.util.Arrays.asList(1, 2, 4))
                    : "zoom 窗口外点不应命中且索引保持全量绝对下标, got " + selIdx;
            sc.setZoomEnabled(false);
            sc.getZoom().setRange(0d, 1d);
            sc.setBrushEnabled(false);
            sc.removeBrushListener(bl);

            // ⑦ 轴刻度/轴名文字对比度（当前主题；基类 ⑦ 已测四主题矩阵）
            assertContrast(axisTextColor(theme()), theme().getFillBlank(),
                    "scatter 轴刻度/轴名文字", 4.5f);

            // ⑧ 参考线（P1-D①）：y 域并入（x 域不折入）+ 绘制墨迹 + 清空恢复。
            // 墨迹探针 = 基线（无参考线）/加线两次渲染逐像素对比中「新增且红主导」的像素——
            // 1px 虚线经基类 createGraphics 的 AA+STROKE_PURE 栅格化为两行 ~75% 覆盖
            // （alpha≈191 且 RGB 掺 AA 偏移），colorNear 的 alpha≥200 门对 1px 线恒空，
            // 故与 ⑥d「对照渲染防空通过」同一纪律改用基线对比（AA 不敏感、确定性）。
            AstScatterChart rchart = new AstScatterChart(sample());
            rchart.setSize(480, 320);
            double dmaxBefore = rchart.domainForTest(false)[1];
            double xmaxBefore = rchart.domainForTest(true)[1];
            BufferedImage rbase = render(rchart);
            rchart.addReferenceLine(dmaxBefore + 500d, "UCL");
            assert rchart.domainForTest(false)[1] >= dmaxBefore + 500d
                    : "scatter y domain must fold reference value, got "
                      + rchart.domainForTest(false)[1];
            assert rchart.domainForTest(true)[1] == xmaxBefore
                    : "x domain must not fold reference values";
            BufferedImage rimg = render(rchart);
            assert countRefInk(rbase, rimg) > 8
                    : "reference line ink must be visible on scatter chart, got "
                      + countRefInk(rbase, rimg);
            rchart.clearReferenceLines();
            assert rchart.getReferenceLineCount() == 0
                    && rchart.domainForTest(false)[1] == dmaxBefore
                    : "clear restores y domain";

            // ⑨ 通用双 Y 轴（V2+ 并行批 A，设计 §3 门禁）：⑨-1 零回归 → ⑨-5 IAE/身份语义。
            // 数据口径：主轴产量 0..1000 量纲且含 0（主域=全量域——左轴刻度带在开关副轴间
            // 逐像素不变的前提）；副轴良率 0..100（%量纲），50 恰为副域对齐刻度的中点。
            // ⑨-1 零回归红线（设计 §3-1）：从未开启实例 vs set→unset 回环实例逐字节一致
            AstScatterChart never = new AstScatterChart(dualSample());
            never.setSize(480, 320);
            BufferedImage imgNever = render(never);
            AstScatterChart loop = new AstScatterChart(dualSample());
            loop.setSize(480, 320);
            XYSeries loopSec = loop.getXYData().getXYSeries().get(1);
            loop.setSeriesAxis(loopSec, 1);
            loop.setSecondaryAxisName("良率%");
            render(loop); // 开启态先渲染一帧（登记与名称曾真实生效）
            loop.setSeriesAxis(loopSec, 0);
            loop.setSecondaryAxisName(null);
            assert samePixels(imgNever, render(loop))
                    : "set→unset 回环应与从未开启实例逐像素一致（零回归红线）";

            // ⑨-2 开启几何 + 分域像素探针（设计 §3-2/3-3）：外层 plot 原样、
            //      inner = plot − 右带、右脊线/右刻度出现、副值 50 落 inner 垂直中点
            AstScatterChart dual = new AstScatterChart(dualSample());
            dual.setSize(480, 320);
            render(dual);
            Rectangle plotOff = dual.lastPlotRect();
            assert dual.innerPlotRect() != null && dual.innerPlotRect().width == plotOff.width
                    : "未开启时 inner==plot";
            dual.setSeriesAxis(dual.getXYData().getXYSeries().get(1), 1);
            BufferedImage imgOn = render(dual);
            Rectangle plotOn = dual.lastPlotRect();
            assert plotOn.x == plotOff.x && plotOn.width == plotOff.width
                    && plotOn.height == plotOff.height : "副轴开启外层 plot 应原样（内层收缩方案）";
            // 右带宽度（与实现同式）：副域 [0,100] ±8% → [-8,108]（无参考线折叠）→ nice 刻度
            double[] secDm = new double[]{-8d, 108d};
            double[] secTicks = LinearScale.niceTicks(secDm[0], secDm[1], 5);
            java.awt.Graphics2D gCap = imgOn.createGraphics();
            FontMetrics fmCap = gCap.getFontMetrics(theme().getFontCaption());
            gCap.dispose();
            int rightBand = dual.secondaryBandWidth(fmCap, secTicks);
            Rectangle inner = dual.innerPlotRect();
            assert inner.width == plotOn.width - rightBand
                    : "inner 宽应 = plot − 副轴带, got " + inner.width
                      + " vs " + (plotOn.width - rightBand);
            // 右脊线：inner 右缘一列 borderLighter
            Color spineCol = theme().getBorderLighter();
            int spineX = inner.x + inner.width;
            int spineCnt = 0;
            for (int y = inner.y; y < inner.y + inner.height; y++) {
                Color c = new Color(imgOn.getRGB(spineX, y));
                if (Math.abs(c.getRed() - spineCol.getRed()) <= 12
                        && Math.abs(c.getGreen() - spineCol.getGreen()) <= 12
                        && Math.abs(c.getBlue() - spineCol.getBlue()) <= 12) {
                    spineCnt++;
                }
            }
            assert spineCnt >= inner.height / 2 : "inner 右缘应有右轴脊线, got " + spineCnt;
            // 右刻度文字：脊线右侧带内深色文字墨
            boolean secText = false;
            for (int y = inner.y; y < inner.y + inner.height && !secText; y++) {
                for (int x = spineX + 2;
                        x < Math.min(imgOn.getWidth(), spineX + rightBand) && !secText; x++) {
                    int p = imgOn.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) >= 200
                            && Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF)) < 170) {
                        secText = true;
                    }
                }
            }
            assert secText : "右轴刻度文字应出现在脊线右侧带内";
            // 分域像素探针：副轴点 (30,50) 按副域恰落 inner 垂直中点 ±1px；主轴点
            // (20,1000) 按主域绘制（误用全量/副域则必偏）
            double[] xeD = dual.xDomainForTest();
            double[] xeE = alignedEnds(xeD);
            int sx = (int) (inner.x + (30d - xeE[0]) / (xeE[1] - xeE[0]) * inner.width);
            double[] secEnds = alignedEnds(secDm);
            int sy = (int) (inner.y + (1 - (50d - secEnds[0]) / (secEnds[1] - secEnds[0])) * inner.height);
            assert Math.abs(sy - (inner.y + inner.height / 2)) <= 1
                    : "副值 50 应落副轴垂直中点 ±1px, got " + sy
                      + " vs " + (inner.y + inner.height / 2);
            assert hasColorNear(imgOn, sx, sy, colorOf(dual, 1), 6)
                    : "副轴点 (30,50) 应按副域绘制在垂直中点";
            // 主轴探针特意取 (40,400) 而非 (20,1000)：后者与副轴点 (20,100) 在两把对齐
            // 比例尺下归一化相同（vm=10·vs）落在同一像素，被后画系列圆点完全遮盖
            double[] mainDm = dual.yDomainForTest();
            double[] mainEnds = alignedEnds(mainDm);
            int mx = (int) (inner.x + (40d - xeE[0]) / (xeE[1] - xeE[0]) * inner.width);
            int my = (int) (inner.y + (1 - (400d - mainEnds[0]) / (mainEnds[1] - mainEnds[0])) * inner.height);
            assert hasColorNear(imgOn, mx, my, colorOf(dual, 0), 6)
                    : "主轴点 (40,400) 应按主域绘制";
            // 同值 100 在两轴 y 坐标应不同（分域语义）
            LinearScale mainVs = tickAlignedScale(mainDm[0], mainDm[1]);
            LinearScale secVs = tickAlignedScale(secDm[0], secDm[1]);
            assert plotY(mainVs, inner, 100d) != plotY(secVs, inner, 100d)
                    : "同值 100 在两轴 y 坐标应不同（分域）";
            // 名称：开启后右带加宽一个名称带、刻度带外侧新增墨迹（对照渲染防空通过）
            BufferedImage imgNoName = render(dual);
            dual.setSecondaryAxisName("良率");
            BufferedImage imgNamed = render(dual);
            Rectangle innerNamed = dual.innerPlotRect();
            assert innerNamed.width == plotOn.width - dual.secondaryBandWidth(fmCap, secTicks)
                    && innerNamed.width < inner.width
                    : "名称非空时右带应加宽一个名称带, innerNamed=" + innerNamed.width
                      + " exp=" + (plotOn.width - dual.secondaryBandWidth(fmCap, secTicks))
                      + " innerNoName=" + inner.width;
            boolean nameDiff = false;
            for (int y = 0; y < imgNamed.getHeight() && !nameDiff; y++) {
                for (int x = inner.x + inner.width + 2; x < imgNamed.getWidth(); x++) {
                    if (imgNamed.getRGB(x, y) != imgNoName.getRGB(x, y)) { nameDiff = true; break; }
                }
            }
            assert nameDiff : "副轴名称应在刻度带外侧新增墨迹（对照渲染）";
            dual.setSecondaryAxisName(null);
            render(dual);

            // ⑨-4 hover 命中副轴系列点（设计 §3-4）：像素构造副轴点 (30,50) →
            //      hitSeries=绝对索引 1、category=该系列内点索引 2（名称已清除，
            //      inner 恢复 ⑨-2 基准；xeE/sy 为 ⑨-2 同一几何下算出的探针位）
            inner = dual.innerPlotRect();
            int hx = (int) (inner.x + (30d - xeE[0]) / (xeE[1] - xeE[0]) * inner.width);
            HoverInfo hitSec = dual.locateHoverForTest(hx, sy);
            assert hitSec != null && hitSec.series == 1
                    : "应命中副轴系列点（绝对索引 1）, got "
                      + (hitSec == null ? "null" : String.valueOf(hitSec.series));
            assert hitSec.category == 2
                    : "category 应为副轴系列内点索引 2, got " + hitSec.category;

            // ⑨-5 IAE 附值 + 身份语义（设计 §3-5）：axis=2 / null 系列；登记随实例
            boolean threw = false;
            try { dual.setSeriesAxis(dual.getXYData().getXYSeries().get(0), 2); }
            catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("2");
            }
            assert threw : "axis=2 应 IAE 且消息附违规值";
            threw = false;
            // null 字面量对 Series/XYSeries 双重载有歧义，显式定型为 XYSeries
            try { dual.setSeriesAxis((XYSeries) null, 1); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "null 系列应 IAE";
            assert dual.getSeriesAxis((XYSeries) null) == 0 : "null 查询应兜底主轴 0";
            XYChartData idData = new XYChartData();
            XYSeries idA = new XYSeries("同名", new double[]{1, 1});
            XYSeries idB = new XYSeries("同名", new double[]{2, 2});
            idData.addXYSeries(idA);
            idData.addXYSeries(idB);
            AstScatterChart idc = new AstScatterChart(idData);
            idc.setSize(480, 320);
            idc.setSeriesAxis(idB, 1);
            assert idc.getSeriesAxis(idA) == 0 && idc.getSeriesAxis(idB) == 1
                    : "登记应按 XYSeries 实例身份（同名系列互不影响）";
            idData.removeXYSeries(idA);
            assert idc.getSeriesAxis(idB) == 1 : "remove 后登记不串位";
            idData.addXYSeries(new XYSeries("新", new double[]{3, 3}));
            assert idc.getSeriesAxis(idB) == 1
                    && idc.getSeriesAxis(idData.getXYSeries().get(1)) == 0
                    : "add 后登记不串位";

            // ⑨-6 退化路径不崩（设计 §3-6）：副轴全 NaN（域 {0,1} 仍开右带）；
            //      副轴全等值（±10%+1）；全部系列登记副轴（主域退化 {0,1} 照画）
            XYChartData dNaN = new XYChartData();
            dNaN.addXYSeries(new XYSeries("主", new double[]{10, 100}, new double[]{20, 500}));
            dNaN.addXYSeries(new XYSeries("空", new double[]{10, Double.NaN},
                    new double[]{20, Double.NaN}));
            AstScatterChart scNaN = new AstScatterChart(dNaN);
            scNaN.setSize(480, 320);
            scNaN.setSeriesAxis(dNaN.getXYSeries().get(1), 1);
            render(scNaN); // 不抛异常即通过
            assert scNaN.innerPlotRect() != null
                    && scNaN.innerPlotRect().width < scNaN.lastPlotRect().width
                    : "副轴全 NaN 仍应开启右带（域 {0,1} 照画）";
            XYChartData dEq = new XYChartData();
            dEq.addXYSeries(new XYSeries("主", new double[]{10, 100}, new double[]{20, 500}));
            dEq.addXYSeries(new XYSeries("恒", new double[]{10, 50}, new double[]{20, 50}));
            AstScatterChart scEq = new AstScatterChart(dEq);
            scEq.setSize(480, 320);
            scEq.setSeriesAxis(dEq.getXYSeries().get(1), 1);
            render(scEq); // 全等值退化 ±10%+1，不抛异常即通过
            AstScatterChart scAll = new AstScatterChart(dualSample());
            scAll.setSize(480, 320);
            scAll.setSeriesAxis(scAll.getXYData().getXYSeries().get(0), 1);
            scAll.setSeriesAxis(scAll.getXYData().getXYSeries().get(1), 1);
            double[] allDm = scAll.yDomainForTest();
            assert allDm[0] == 0d && allDm[1] == 1d
                    : "全部系列登记副轴时主域应退化 {0,1}, got " + java.util.Arrays.toString(allDm);
            render(scAll); // 主轴 {0,1} 照画，不抛异常即通过

            // ⑩（W16 T1）轴范围钉死族：setXRange/setYRange 钉死精确域（取代派生全程，
            // 比例尺不复对 nice）；setXRange 钉死域为 dataZoom 分数基准；zoom 窗口外点
            // 不命中/刷选索引全量绝对（:609/:880-931 既有口径 × 钉死域组合回归）；
            // 关闭 zoom 不清窗口；min≥max/非有限值 IAE。
            XYChartData dR10 = new XYChartData();
            dR10.addXYSeries(new XYSeries("R",
                    new double[]{10, 5}, new double[]{30, 170}, new double[]{37, 100}));
            AstScatterChart sr10 = new AstScatterChart(dR10);
            sr10.setSize(480, 320);
            sr10.setYRange(0, 170); // 钉死精确 y 域（派生 ≈[-3.2, 178.2] 被取代）
            double[] yd10 = sr10.yDomainForTest();
            assert yd10[0] == 0d && yd10[1] == 170d
                    : "setYRange(0,170) 后 y 域应为钉死精确值, got " + java.util.Arrays.toString(yd10);
            sr10.setXRange(10, 37); // 钉死精确 x 域（zoom 默认全窗 → 域即钉死值）
            double[] xd10 = sr10.xDomainForTest();
            assert xd10[0] == 10d && xd10[1] == 37d
                    : "setXRange(10,37) 后 x 域应为钉死精确值, got " + java.util.Arrays.toString(xd10);
            // 比例尺精确像素钉：点 (30,170) 恰贴绘图区顶（y 精确域 normalize(170)=1）、
            // 点 (37,100) 恰贴绘图区右缘（x 精确域 normalize(37)=1）；若误走
            // tickAlignedScale（y 域扩至 nice 末档 200、x 域扩至 40）两点各内缩
            // ~15%H/~10%W，探针必红
            BufferedImage img10 = render(sr10);
            Rectangle plot10 = sr10.lastPlotRect();
            int pxTop10 = (int) (plot10.x + (30d - 10d) / 27d * plot10.width);
            assert hasColorNear(img10, pxTop10, plot10.y + 1, colorOf(sr10, 0), 4)
                    : "钉死 y 域比例尺应精确：点 (30,170) 应贴绘图区顶（tick 不复对 nice）";
            int pxRight10 = (int) (plot10.x + (37d - 10d) / 27d * plot10.width);
            int pyRight10 = plot10.y + (int) ((1d - 100d / 170d) * plot10.height);
            assert hasColorNear(img10, pxRight10, pyRight10, colorOf(sr10, 0), 4)
                    : "钉死 x 域比例尺应精确：点 (37,100) 应贴绘图区右缘（tick 不复对 nice）";
            // IAE：min≥max 与非有限值
            int iae10 = 0;
            try { sr10.setXRange(3, 3); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iae10++;
            }
            try { sr10.setYRange(9, 2); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iae10++;
            }
            try { sr10.setXRange(0, Double.NaN); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iae10++;
            }
            try { sr10.setYRange(Double.POSITIVE_INFINITY, 1); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iae10++;
            }
            assert iae10 == 4 : "setXRange/setYRange min≥max/非有限值应 IAE×4, got " + iae10;
            // zoom 分数相对钉死域：[0.5,1]×钉死域宽 27 → x 域 [23.5,37]
            sr10.setZoomEnabled(true);
            sr10.getZoom().setRange(0.5, 1.0);
            double[] xdZ10 = sr10.xDomainForTest();
            assert Math.abs(xdZ10[0] - 23.5d) < 1e-9 && Math.abs(xdZ10[1] - 37d) < 1e-9
                    : "zoom 分数应相对钉死域：0.5/1.0×[10,37] → [23.5,37], got "
                      + java.util.Arrays.toString(xdZ10);
            double[] ydZ10 = sr10.yDomainForTest();
            assert ydZ10[0] == 0d && ydZ10[1] == 170d
                    : "zoom 只收缩 x 域，y 域钉死值应保持";
            // zoom 窗口外点不命中 × 刷选全量绝对索引（既有口径回归）：dispatchEvent
            // 真实拖拽全 plot 选区。点集全部严格域内（钉死域边缘点像素位恰落 plot 边缘、
            // ±2px 内缩选区天然不含——auto 域 ±8% padding 时代从不触边的既有几何口径），
            // 窗外判定纯由 x 过滤承担：窗 [23.5,37] 外点 (12,40) 不命中
            XYChartData dBr10 = new XYChartData();
            dBr10.addXYSeries(new XYSeries("B",
                    new double[]{12, 40}, new double[]{26, 80}, new double[]{35, 120}));
            AstScatterChart sb10 = new AstScatterChart(dBr10);
            sb10.setSize(480, 320);
            sb10.setXRange(10, 37);
            sb10.setYRange(0, 170);
            sb10.setZoomEnabled(true);
            sb10.getZoom().setRange(0.5, 1.0); // 窗 [23.5,37]
            sb10.setBrushEnabled(true);
            render(sb10);
            Rectangle bPlot10 = sb10.lastPlotRect();
            final List<Integer> sel10 = new ArrayList<Integer>();
            AstChart.BrushListener bl10 = new AstChart.BrushListener() {
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    sel10.clear();
                    sel10.addAll(idx);
                }
                public void brushCleared() { }
            };
            sb10.addBrushListener(bl10);
            long stamp10 = System.currentTimeMillis();
            int mods10 = MouseEvent.BUTTON1_DOWN_MASK;
            dragBrush(sb10, stamp10, mods10, bPlot10.x + 2, bPlot10.y + 2,
                    bPlot10.x + bPlot10.width - 2, bPlot10.y + bPlot10.height - 2);
            assert sel10.equals(java.util.Arrays.asList(1, 2))
                    : "钉死域+zoom 窗口外点 (12,40) 不应命中，命中索引保持全量绝对, got " + sel10;
            sb10.setBrushEnabled(false);
            // 关闭 zoom：窗口模型保持，x 域回钉死全值
            sr10.setZoomEnabled(false);
            assert sr10.getZoom().getStart() == 0.5d && sr10.getZoom().getEnd() == 1.0d
                    : "关闭 zoom 不清窗口状态（模型独立）";
            double[] xdOff10 = sr10.xDomainForTest();
            assert xdOff10[0] == 10d && xdOff10[1] == 37d : "关闭后 x 域应回钉死全值";

            // ⑪ W16 T2：appendPoint（实时流门面——XYSeries.addPoint 私有通道公开化 +
            //     xyData.fireChanged 触发图表 dataListener 重绘/A_TWEEN 入场）+
            //     setXYSeriesVisible（纯门面——基类 setSeriesVisible 对 scatter 抛
            //     no chart data 的可用化，行为变化随 T5 CHANGELOG）
            XYChartData dAp = new XYChartData();
            final int[] apFired = {0};
            dAp.addListener(new XYChartData.XYDataListener() {
                public void dataChanged() { apFired[0]++; }
            });
            dAp.addXYSeries(new XYSeries("AP", new double[]{10, 10}, new double[]{20, 40}));
            AstScatterChart sap = new AstScatterChart(dAp);
            sap.setSize(480, 320);
            render(sap);
            // ⑪-1 appendPoint：dataListener 触发 + A_TWEEN 入场落终值钉 + 点出现 + 命中
            sap.anim.setProgress(A_TWEEN, 0.25f); // 预置非终值：listener 驱动 go(0,1) 后必落 1（禁动画同步）
            int apBefore = apFired[0];
            sap.appendPoint(0, 28, 70);
            assert apFired[0] == apBefore + 1
                    : "⑪ appendPoint 应触发 dataListener, fired delta=" + (apFired[0] - apBefore);
            assert sap.anim.getProgress(A_TWEEN) == 1f
                    : "⑪ appendPoint 应经图表 dataListener 驱动 A_TWEEN 入场（禁动画同步落终值）, got "
                      + sap.anim.getProgress(A_TWEEN);
            assert dAp.getXYSeries().get(0).size() == 3 : "⑪ 点应已入系列";
            BufferedImage apImg = render(sap);
            Rectangle apPlot = sap.lastPlotRect();
            double[] xeAp = alignedEnds(sap.xDomainForTest());
            double[] yeAp = alignedEnds(sap.yDomainForTest());
            int apPx = (int) (apPlot.x + (28d - xeAp[0]) / (xeAp[1] - xeAp[0]) * apPlot.width);
            int apPy = (int) (apPlot.y + (1 - (70d - yeAp[0]) / (yeAp[1] - yeAp[0])) * apPlot.height);
            assert hasColorNear(apImg, apPx, apPy, colorOf(sap, 0), 6)
                    : "⑪ appendPoint 新点 (28,70) 应出现";
            HoverInfo apHit = sap.locateHoverForTest(apPx, apPy);
            assert apHit != null && apHit.series == 0 && apHit.category == 2
                    : "⑪ 新点应可命中（category=系列内点索引 2）";
            // ⑪-2 越界 IOOBE / 无数据 IAE
            boolean apOob = false;
            try { sap.appendPoint(1, 1, 1); } catch (IndexOutOfBoundsException e) { apOob = true; }
            assert apOob : "⑪ series 越界应 IOOBE";
            boolean apNeg = false;
            try { sap.appendPoint(-1, 1, 1); } catch (IndexOutOfBoundsException e) { apNeg = true; }
            assert apNeg : "⑪ series 负索引应 IOOBE";
            boolean apIae = false;
            try { new AstScatterChart().appendPoint(0, 1, 1); } catch (IllegalArgumentException e) { apIae = true; }
            assert apIae : "⑪ 无数据应 IAE";

            // ⑪-3 zoom 窗口外新点不命中（既有口径回归钉——多一张点后仍成立）：
            //     钉死域 [5,30] 全含三点，窗 [0,0.5] → x 域 [5,17.5]：新点 (28,70) 窗外
            //     不绘制/不命中；旧点 (10,10) 窗内命中（正控）
            sap.setXRange(5, 30);
            sap.setZoomEnabled(true);
            sap.getZoom().setRange(0d, 0.5d);
            BufferedImage apZ = render(sap);
            Rectangle zpAp = sap.lastPlotRect();
            double[] xeZAp = alignedEnds(sap.xDomainForTest()); // [5,17.5]
            double[] yeZAp = alignedEnds(sap.yDomainForTest());
            int newZx = (int) (zpAp.x + (28d - xeZAp[0]) / (xeZAp[1] - xeZAp[0]) * zpAp.width);
            int newZy = (int) (zpAp.y + (1 - (70d - yeZAp[0]) / (yeZAp[1] - yeZAp[0])) * zpAp.height);
            assert !hasColorNear(apZ, newZx, newZy, colorOf(sap, 0), 6) : "⑪ zoom 窗口外新点不应绘制";
            assert sap.locateHoverForTest(newZx, newZy) == null : "⑪ zoom 窗口外新点不应命中";
            int oldZx = (int) (zpAp.x + (10d - xeZAp[0]) / (xeZAp[1] - xeZAp[0]) * zpAp.width);
            int oldZy = (int) (zpAp.y + (1 - (10d - yeZAp[0]) / (yeZAp[1] - yeZAp[0])) * zpAp.height);
            HoverInfo oldHit = sap.locateHoverForTest(oldZx, oldZy);
            assert oldHit != null && oldHit.category == 0 : "⑪ 窗内旧点 (10,10) 应命中（正控）";
            sap.setZoomEnabled(false);
            sap.getZoom().setRange(0d, 1d);

            // ⑪-4 setXYSeriesVisible：纯门面（渲染/命中/图例全链）+ 行为变化钉
            AstScatterChart sf = new AstScatterChart(sample());
            sf.setSize(480, 320);
            render(sf);
            // 行为变化钉：基类门面对 scatter 无 ChartData 仍 IAE（基类零改动——历史口径保持），
            // 新门面 setXYSeriesVisible 不抛且生效（可用化=行为变化本体，随 T5 CHANGELOG）
            boolean baseThrew = false;
            try { sf.setSeriesVisible(0, false); } catch (IllegalArgumentException e) {
                baseThrew = e.getMessage() != null && e.getMessage().contains("no chart data");
            }
            assert baseThrew : "⑪ 基类 setSeriesVisible 对 scatter 应仍 IAE no chart data（基类未改）";
            int bBefore = countColor(render(sf), colorOf(sf, 1));
            assert bBefore > 0 : "⑪ 前置：B 系列应有墨";
            sf.setXYSeriesVisible(1, false);
            assert !sf.getXYData().getXYSeries().get(1).isVisible()
                    : "⑪ 门面应写 XYSeries 状态源";
            assert countColor(render(sf), colorOf(sf, 1)) == 0 : "⑪ 隐藏系列点应消失（渲染链）";
            // 命中链：B 系列点 (15,30) 不再命中
            double[] xeF = alignedEnds(sf.xDomainForTest());
            double[] yeF = alignedEnds(sf.yDomainForTest());
            Rectangle fPlot = sf.lastPlotRect();
            int bPx = (int) (fPlot.x + (15d - xeF[0]) / (xeF[1] - xeF[0]) * fPlot.width);
            int bPy = (int) (fPlot.y + (1 - (30d - yeF[0]) / (yeF[1] - yeF[0])) * fPlot.height);
            HoverInfo bHit = sf.locateHoverForTest(bPx, bPy);
            assert bHit == null || bHit.series != 1 : "⑪ 隐藏系列点不应命中（命中链）";
            assert !sf.legendItems().get(1).on : "⑪ 隐藏系列图例应 off（图例链）";
            // IAE：越界（对齐基类消息口径）/ 无数据
            boolean fOob = false;
            try { sf.setXYSeriesVisible(5, true); } catch (IllegalArgumentException e) { fOob = true; }
            assert fOob : "⑪ 系列越界应 IAE";
            boolean fNd = false;
            try { new AstScatterChart().setXYSeriesVisible(0, true); } catch (IllegalArgumentException e) { fNd = true; }
            assert fNd : "⑪ 无数据应 IAE";
            // 恢复可见
            sf.setXYSeriesVisible(1, true);
            assert sf.getXYData().getXYSeries().get(1).isVisible() : "⑪ 恢复可见读回";
            assert countColor(render(sf), colorOf(sf, 1)) > 0 : "⑪ 恢复后点应重现";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstScatterChart self-check OK");
    }

    private XYChartData sample() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B", new double[]{15, 30, 5}, new double[]{35, 10, 2}));
        return d;
    }

    /**
     * 双轴样本（V2+ 双轴自检专用）：主轴产量 0..1000（含 0：左轴刻度带在开关副轴间
     * 逐像素不变的前提）；副轴良率 0..100（%量纲），50 恰为副域对齐刻度的垂直中点。
     * 数值口径与 AstLineChart.dualSample 同源（设计 §2 镜像 Line 先例）。
     */
    private XYChartData dualSample() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("产量", new double[]{10, 0}, new double[]{20, 1000},
                new double[]{30, 600}, new double[]{40, 400}));
        d.addXYSeries(new XYSeries("良率", new double[]{10, 0}, new double[]{20, 100},
                new double[]{30, 50}, new double[]{40, 80}));
        return d;
    }

    /** 自检辅助：交织 x/y 数组为点集（每行 {x,y}，适配 XYSeries 的 double[]... 变参）。 */
    private static double[][] toPoints(double[] xs, double[] ys) {
        double[][] pts = new double[xs.length][];
        for (int i = 0; i < xs.length; i++) pts[i] = new double[]{xs[i], ys[i]};
        return pts;
    }

    private Color colorOf(AstScatterChart sc, int seriesIdx) {
        XYSeries s = sc.getXYData().getXYSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : sc.palette().seriesColor(seriesIdx);
    }

    private BufferedImage lastImg;

    private BufferedImage img() {
        if (lastImg == null) throw new AssertionError("先调用 render() 生成 lastImg");
        return lastImg;
    }

    private BufferedImage render(AstScatterChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        lastImg = bi;
        return bi;
    }

    /** 自检辅助：参考线墨迹计数——基线（无参考线）与加线渲染逐像素对比中
     *  「新增且红主导（R − max(G,B) ≥ 30）」的像素数。1px 虚线经基类 createGraphics
     *  的 AA+STROKE_PURE 离屏栅格化为两行 ~75% 覆盖（alpha≈191、RGB 掺 AA 偏移），
     *  colorNear 的 alpha≥200 门对 1px 线恒空；基线对比 + 红主导判定对 AA 不敏感，
     *  且标签（textSecondary 灰）、网格/系列色均不满足红主导，确定性。样例限两系列
     *  （默认表槽位 0/1）；槽位 4 为 danger 红系，勿加第 4 系列，否则探针前提失效。 */
    private static int countRefInk(BufferedImage base, BufferedImage with) {
        int n = 0;
        for (int y = 0; y < with.getHeight(); y++) {
            for (int x = 0; x < with.getWidth(); x++) {
                if (base.getRGB(x, y) == with.getRGB(x, y)) continue;
                int p = with.getRGB(x, y);
                int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                if (r - Math.max(g, b) >= 30) n++;
            }
        }
        return n;
    }

    private boolean hasColorNear(BufferedImage img, int x, int y, Color c, int radius) {
        for (int dy = -radius; dy <= radius; dy++)
            for (int dx = -radius; dx <= radius; dx++)
                if (colorNear(img, x + dx, y + dy, c, 40)) return true;
        return false;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c, 30)) n++;
        return n;
    }

    /** 逐像素一致（尺寸一致 + 全部 ARGB 相等）——零回归红线探针（AstControlChart 同款）。 */
    private static boolean samePixels(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    /** 自检专用：派发 press→drag→release 事件序列（brush 拖拽交互测试）。 */
    private static void dragBrush(AstScatterChart c, long stamp, int mods,
                                  int x1, int y1, int x2, int y2) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, stamp, mods, x1, y1, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, stamp, mods, x2, y2, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, stamp, mods, x2, y2, 1, false));
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) { new AstScatterChart().selfCheck(); }
}
