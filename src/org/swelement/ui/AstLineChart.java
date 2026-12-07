package org.swelement.ui;

import org.swelement.chart.CategoryScale;
import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 折线图（设计文档 §8.2）：直线（默认）/平滑（setSmooth，二次贝塞尔中点法）/
 * 面积（setArea，系列色 15% alpha 平铺填充）三态可叠加；空缺值（null）断线不跨连；
 * 值域取可见系列极值 ±8% padding（不强制 0 基线）；入场=自左向右 clip 揭示，
 * 数据变更=tween 插值（基类通道）；hover 类目时显示各系列数据点标记。
 */
public class AstLineChart extends AstChart {

    /** 线宽（px）：主题不管的图形量，spec §8.2 固定 2px。 */
    private static final int LINE_W = 2;
    /** 面积填充 alpha：系列色 20% 平铺（评审批 D：0.15→0.2，ECharts 面积惯例 ~0.25 取整档）。 */
    private static final float AREA_ALPHA = 0.2f;
    /** 值域两端留白比例：极值 ±8%（spec §8.2，不强制零基线）。 */
    private static final double DOMAIN_PAD = 0.08;
    /** 点位辅助线（crosshair）虚线样式 {4,3}——静态共享，避免每帧分配。 */
    private static final BasicStroke CROSSHAIR_STROKE = new BasicStroke(
            1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f);
    /** 系列折线描边（LINE_W / 圆帽圆角）——常量静态共享（原每系列每帧 new）。 */
    private static final BasicStroke LINE_STROKE = new BasicStroke(
            LINE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    /** 缩略条微缩折线描边（1px）——常量静态共享。 */
    private static final BasicStroke THUMB_STROKE = new BasicStroke(
            1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** 平滑曲线：二次贝塞尔中点法。 */
    private boolean smooth;
    /** 面积填充。 */
    private boolean area;
    /**
     * 最近一次绘制的绘图区矩形（V2 双轴：副轴开启时为按右轴带收缩的<b>内层</b>矩形，
     * 关闭时==外层 plot——Pareto 内嵌右轴同款「外层不动 + 内层收缩」零风险方案；
     * hover/brush 命中与 selfCheck 像素探针同源消费）。
     */
    private Rectangle innerPlot;

    /**
     * 创建空数据折线图（{@code setChartData} 后开始渲染）。
     */
    public AstLineChart() { }

    /**
     * 用指定数据创建折线图（委托 {@code setChartData} 触发首绘与入场动画）。
     *
     * @param d 图表数据（null 画空态）
     */
    public AstLineChart(ChartData d) { setChartData(d); }

    /** 折线是 dataZoom 消费方（V5 T2 契约：支持者覆写 true，开启不抛）。 */
    @Override
    protected boolean supportsZoom() { return true; }

    /**
     * 切换平滑曲线模式（平滑样条拟合折点，替代直线段连接）并重绘。
     *
     * @param b true = 平滑曲线
     */
    public void setSmooth(boolean b) {
        smooth = b;
        repaint();
    }

    /**
     * 是否平滑曲线模式（默认 false 直线段）。
     */
    public boolean isSmooth() { return smooth; }

    /**
     * 切换面积图模式（折线与类目轴之间填充系列色半透明面积）并重绘。
     *
     * @param b true = 面积图
     */
    public void setArea(boolean b) {
        area = b;
        repaint();
    }

    /**
     * 是否面积图模式（默认 false 纯折线）。
     */
    public boolean isArea() { return area; }

    // ==================== 轴范围钉死（W16 T1 轴范围族） ====================

    /**
     * 钉死 X 域覆盖（类目指数单位，{@code setXRange} 写入）：null = auto（全量类目，
     * 既有行为零变化）；非 null = X 轴窗口精确为 [min, max)，并为 dataZoom 分数基准。
     */
    private double[] xRangeOverride;
    /**
     * 钉死值域覆盖（{@code setYRange} 写入）：null = auto 派生（既有行为零变化）；
     * 非 null = 主轴值域精确为 {min, max}。
     */
    private double[] yRangeOverride;

    /**
     * 钉死 X 域（W16 轴范围族；类目指数单位）：X 轴窗口精确为 {@code [min, max)}——
     * <b>钉死域为 dataZoom 分数基准</b>：基类 zoomStartIndex/zoomEndIndex 按 totalCount
     * 的分数换算改为相对钉死域（窗口 = 钉死域起点 + 分数 × 钉死域宽度，映射回全量类目
     * 索引）。语义要点：
     * <ul>
     *   <li>先设范围后开 zoom 语义自洽：zoom 开关只管滑块带显示，钉死域恒为窗口基准——
     *       关闭 zoom 不清窗口状态（模型独立，AstChart {@code setZoomEnabled} 既有口径），
     *       恢复显示时窗口仍在钉死域内；</li>
     *   <li>类目带位仍为全量绝对位置（窗口子集落在全量带位上，与 dataZoom 既有语义
     *       一致）；窗外类目不绘线、不绘标签、不参与 hover/刷选（窗口过滤同源）；</li>
     *   <li>min/max 超出类目范围时使用处钳制到 [0, 类目数]（部分越界如 [4,99)@12 →
     *       [4,12)；<b>完全越界</b> min ≥ 类目数 → 空窗 [12,12)，窗外过滤同源、渲染
     *       与 hover/刷选安全不抛）。</li>
     * </ul>
     *
     * @param min 钉死域起点（类目指数，须有限且 &lt; max）
     * @param max 钉死域终点（排他，须有限）
     * @throws IllegalArgumentException 当 min/max 非有限值（NaN/±∞），或 min ≥ max
     */
    public void setXRange(double min, double max) {
        xRangeOverride = checkedRange(min, max, "xRange");
        repaint();
    }

    /**
     * 钉死主轴值域（W16 轴范围族）：值域精确为 {@code [min, max]}——取代派生全程
     * （极值统计、参考线折叠、±8% padding）；<b>钉死域与 niceTicks=精确</b>：比例尺域
     * 恰为 {@code [min, max]}，刻度仍按 {@code niceTicks(·,·,5)} 计算供网格/标签，但
     * <b>不复对 nice 首末刻度</b>（与 plotCtx/locateHover 既有的 {@code tickAlignedScale}
     * 域对齐行为的契约差异——钉死 [0,47] 时值 47 数据点贴绘图区顶）。Y 仅主轴：副轴
     * （{@code secondaryDomain}）独立派生域不涉。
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

    /** 钉死 X 域钳入 [0, totalCount] 的起点（类目指数；null 覆盖时不应调用）。 */
    private int pinnedXStart(int totalCount) {
        return Math.max(0, Math.min(totalCount, (int) Math.floor(xRangeOverride[0])));
    }

    /** 钉死 X 域钳入 [0, totalCount] 的终点（排他；ceil 保小数端点向上取整）。 */
    private int pinnedXEnd(int totalCount) {
        return Math.max(0, Math.min(totalCount, (int) Math.ceil(xRangeOverride[1])));
    }

    /**
     * 钉死域 × dataZoom 分数对接（W16 T1 核心契约）：zoomStart/EndIndex 按 totalCount
     * 的分数换算改为<b>相对钉死域</b>——窗口 = 钉死域起点 + 分数 × 钉死域宽度，映射回
     * 全量类目索引。未钉死（null）委托基类，既有行为零变化。
     */
    @Override
    protected int zoomStartIndex(int totalCount) {
        if (xRangeOverride == null) return super.zoomStartIndex(totalCount);
        int a = pinnedXStart(totalCount);
        if (!isZoomEnabled() || getZoom().isDefault() || totalCount <= 0) return a;
        int w = pinnedXEnd(totalCount) - a;
        if (w <= 0) return a;
        return Math.min(a + (int) Math.floor(getZoom().getStart() * w), Math.max(a, totalCount - 1));
    }

    /**
     * 钉死域 × dataZoom 分数对接（终点，排他）：{@code max(起点+1, 钉死域终点)} 钳制
     * 与基类「恒 &gt; 起点」同口径，且终点<b>恒钳 totalCount</b>（W16-T1 评审修复）——
     * 完全越界钉死域（min ≥ 类目数 → a=b=totalCount）不得因「恒 &gt; 起点」守卫越出
     * [0, totalCount]（修复前禁用分支 max(a+1,b)=totalCount+1 → subList(from,to)
     * 绘制线程 IOOBE）；空窗 [totalCount, totalCount) 对 subList/类目循环均安全。
     * 未钉死委托基类。
     */
    @Override
    protected int zoomEndIndex(int totalCount) {
        if (xRangeOverride == null) return super.zoomEndIndex(totalCount);
        int a = zoomStartIndex(totalCount);
        int b = pinnedXEnd(totalCount);
        if (!isZoomEnabled() || getZoom().isDefault() || totalCount <= 0) {
            return Math.min(Math.max(a + 1, b), totalCount);
        }
        int w = b - a;
        if (w <= 0) return Math.min(a + 1, totalCount); // 完全越界（a=b=totalCount）同钳为空窗
        return Math.max(a + 1, Math.min(b, a + (int) Math.ceil(getZoom().getEnd() * w)));
    }

    // ==================== 绘制 ====================

    /**
     * 轴边距：左 = 值轴全部刻度最宽格式化串 + 一格间距（负号防低估），底 = 单行类目带。
     *
     * @param capFm caption 字体量测
     * @return (left, bottom) 边距（px）
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 估算值轴最大刻度文字宽：遍历全部刻度取最宽（与 T5 横向类目标签同一口径）。
        // 只量末档会低估——负值域的末档常为 0/正数短标签，而 "-2500000" 带负号明显
        // 更宽，标签右对齐于 plot.x − gap 绘制时会左溢出组件被裁
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        int left = 0;
        if (ticks.length > 1) {
            left = widestTickWidth(capFm, ticks) + theme().getSpaceXs(); // 刻度串缓存共享
        }
        return new Point(left, capFm.getHeight() + theme().getSpaceXs());
    }

    /** 值域：主轴（axis 0）可见系列极值 ± 8% padding（不强制 0 基线，spec §8.2）。
     *  未登记副轴时主轴系列=全量可见（逐值同旧，零回归）。
     *  W16 T1：yRangeOverride 钉死时精确返回 {min, max}（取代派生全程）。 */
    private double[] domain() {
        if (yRangeOverride != null) return yRangeOverride;
        return domain(axisArrays(paintSeries(), 0), true);
    }

    /** 副轴值域：副轴可见系列极值；参考线不折（spec §1 非目标：副轴参考线不做）。 */
    private double[] secondaryDomain() {
        return domain(axisArrays(paintSeries(), 1), false);
    }

    /**
     * 参数化值域（V2 双轴，spec §4）：{@code arrays} 的有效值极值 ± DOMAIN_PAD。
     * {@code foldRefs} 时参考线并入（仅主轴调用传 true——参考线只并入左主轴域）；
     * padding/退化规则与原 domain() 逐值相同。副轴开启时主轴调用只传主轴系列数组
     * （spec §1 目标：量纲差异系列不互相压扁量程）。
     */
    private double[] domain(List<double[]> arrays, boolean foldRefs) {
        double dmin = Double.MAX_VALUE, dmax = -Double.MAX_VALUE;
        for (double[] arr : arrays) {
            for (double v : arr) {
                if (Double.isNaN(v)) continue;
                dmin = Math.min(dmin, v);
                dmax = Math.max(dmax, v);
            }
        }
        if (dmin > dmax) return new double[]{0d, 1d}; // 无有效值
        if (foldRefs) {
            double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入值域（P1-D①）
            dmin = folded[0];
            dmax = folded[1];
        }
        if (dmax - dmin < 1e-12) {
            // 全部等值：上下各扩 10%+1，避免退化 domain（normalize 恒 0.5）
            dmin -= Math.abs(dmin) * 0.1d + 1d;
            dmax += Math.abs(dmax) * 0.1d + 1d;
        }
        double pad = (dmax - dmin) * DOMAIN_PAD;
        return new double[]{dmin - pad, dmax + pad};
    }

    /** 可见系列数组按轴过滤（0=左主轴 / 1=右副轴；与 paintSeries 同序）。 */
    private List<double[]> axisArrays(List<double[]> ps, int axis) {
        List<Series> series = visibleSeries();
        List<double[]> out = new ArrayList<double[]>();
        for (int si = 0; si < ps.size(); si++) {
            if (getSeriesAxis(series.get(si)) == axis) out.add(ps.get(si));
        }
        return out;
    }

    /** 系列比例尺选择（spec §5）：副轴系列用副轴比例尺，其余恒主轴
     *  （secVs null = 副轴未开启，全量主轴——零回归口径）。 */
    private LinearScale scaleFor(Series s, LinearScale vs, LinearScale secVs) {
        return (secVs != null && getSeriesAxis(s) == 1) ? secVs : vs;
    }

    /** 最近一次绘制的绘图区（副轴开启时=内层收缩矩形；包私有，selfCheck 探针，
     *  Pareto 同款——与 paintPlot/locateHover 几何同源）。 */
    Rectangle innerPlotRect() { return innerPlot; }

    /** 一帧绘图区上下文：窗口/值域/比例尺/副轴内层收缩的头部计算（分层两通道共用）。 */
    private static final class PlotCtx {
        final ChartData d;
        final List<double[]> ps;
        final List<Series> series;
        /** 缩放窗口子集 [from,to)（bandCenter 仍用绝对索引）。 */
        final int from, to;
        final double[] ticks;
        final LinearScale vs;
        final boolean hasSec;
        final LinearScale secVs;
        final double[] secTicks;
        final Rectangle inner;
        final CategoryScale cs;

        PlotCtx(ChartData d, List<double[]> ps, List<Series> series, int from, int to,
                double[] ticks, LinearScale vs, boolean hasSec, LinearScale secVs,
                double[] secTicks, Rectangle inner, CategoryScale cs) {
            this.d = d;
            this.ps = ps;
            this.series = series;
            this.from = from;
            this.to = to;
            this.ticks = ticks;
            this.vs = vs;
            this.hasSec = hasSec;
            this.secVs = secVs;
            this.secTicks = secTicks;
            this.inner = inner;
            this.cs = cs;
        }

        /** 副轴带有效刻度（与 paintSecondaryYAxis 内部 null/空防御同语义——几何/文字分支共用）。 */
        boolean secTicksValid() {
            return secTicks != null && secTicks.length > 0;
        }
    }

    /** paintPlot 头部计算（data==null / 类目 &lt; 2 / 无可见系列 → null；innerPlot 同步刷新）。 */
    private PlotCtx plotCtx(Graphics2D g2, Rectangle plot) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 2) return null; // 折线至少需要 2 个类目
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return null;
        // 缩放窗口（V4 T8）：类目遍历取窗口子集 [from,to)，bandCenter 仍用绝对索引；
        // 值域/类目刻度保持全量（缩略条需数据全貌，y 轴不随窗口跳动）
        int from = zoomStartIndex(d.getCategoryCount());
        int to = zoomEndIndex(d.getCategoryCount());
        double[] dm = domain(); // 主域（W16 T1：含 yRangeOverride 钉死覆盖；未钉死=主轴系列派生，参考线并入）
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        // 域对齐 nice 刻度（首尾重叠修复）；钉死值域（W16 T1）比例尺精确不复对 nice
        LinearScale vs = yRangeOverride != null ? new LinearScale(dm[0], dm[1])
                                                : tickAlignedScale(dm[0], dm[1]);
        // 副轴（V2 双轴，spec §3）：外层 plot 原样，内层收缩矩形承载全部图元与 hover 几何
        // ——关闭（无可见副轴系列）时 inner==plot，每个几何消费点逐值同旧（零回归红线）
        boolean hasSec = hasSecondarySeries();
        LinearScale secVs = null;
        double[] secTicks = null;
        Rectangle inner = plot;
        if (hasSec) {
            double[] secDm = domain(axisArrays(ps, 1), false); // 副域不折参考线（spec §1）
            secTicks = LinearScale.niceTicks(secDm[0], secDm[1], 5);
            secVs = tickAlignedScale(secDm[0], secDm[1]);
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            inner = new Rectangle(plot.x, plot.y,
                    Math.max(1, plot.width - secondaryBandWidth(capFm, secTicks)), plot.height);
        }
        innerPlot = inner;
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        return new PlotCtx(d, ps, series, from, to, ticks, vs, hasSec, secVs, secTicks, inner, cs);
    }

    /**
     * 折线启用静态层分层缓存（perf2）：静态通道 = 家具几何，动态通道 = 家具文字 +
     * 参考线 + 系列/hover 指示。分解与未分层路径像素一致性由 AstChart selfCheck 的
     * 双路 samePixels 断言实证（含双主题/多尺寸/hover 态）。
     */
    @Override
    protected boolean isPlotLayered() { return true; }

    /**
     * 分层双通道（perf2，仅 isPlotLayered()==true 时由基类调用）：
     * <ul>
     *   <li>staticPass：Y 网格+底轴 / 副轴右缘轴线 / 纵向类目网格——与 enter/tween/hover
     *       进度无关，渲染进静态缓存面（键失效才重建）；</li>
     *   <li>动态通道：刻度数字/轴名/类目标签（文字直绘保 LCD）/ 参考线（enterP 淡入）/
     *       enter 揭示 clip + crosshair + 系列 + hover 标记——每帧直绘。</li>
     * </ul>
     * 几何与文字的绘制区互不重叠（文字恒在绘图区外侧带），通道重组不改变相互覆盖关系；
     * 系列/参考线恒在几何之上（动态覆盖静态）与未分层顺序一致。
     */
    @Override
    protected void paintPlotLayers(Graphics2D g2, Rectangle plot, float enterP, float tweenP,
                                   boolean staticPass) {
        PlotCtx c = plotCtx(g2, plot);
        if (c == null) return;
        if (staticPass) {
            paintYAxisGeometry(g2, c.inner, c.vs, c.ticks);
            if (c.hasSec && c.secTicksValid()) {
                paintSecondaryYAxisGeometry(g2, c.inner); // 右轴轴线（spec §3：与左轴同层）
            }
            paintXGridLines(g2, c.inner, c.cs, c.from, c.to); // 纵向网格（轴/网格不参与入场揭示）
            return;
        }
        paintYAxisText(g2, c.inner, c.vs, c.ticks);
        if (c.hasSec && c.secTicksValid()) {
            paintSecondaryYAxisText(g2, c.inner, c.secVs, c.secTicks);
        }
        paintXLabels(g2, c.inner, c.cs, c.d.getCategories().subList(c.from, c.to), c.from);
        paintReferenceLines(g2, c.inner, c.vs, enterP); // 参考线（横向，网格后、系列前；随入场淡入）
        paintLineSeries(g2, c, enterP);
    }

    /** 未分层路径（基类 paintPlot 契约）：头部 + 家具（原顺序）+ 系列——逐语句保持原实现。 */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        PlotCtx c = plotCtx(g2, plot);
        if (c == null) return;
        paintYAxis(g2, c.inner, c.vs, c.ticks);
        if (c.hasSec) {
            // 右轴（spec §3）：与左轴同层——轴/网格后、参考线与系列前
            paintSecondaryYAxis(g2, c.inner, c.secVs, c.secTicks);
        }
        paintXLabels(g2, c.inner, c.cs, c.d.getCategories().subList(c.from, c.to), c.from);
        paintXGridLines(g2, c.inner, c.cs, c.from, c.to); // 纵向网格（轴/网格不参与入场揭示）
        paintReferenceLines(g2, c.inner, c.vs, enterP); // 参考线（横向，网格后、系列前；随入场淡入）
        paintLineSeries(g2, c, enterP);
    }

    /** 系列 + hover 指示（分层动态通道 = 未分层 paintPlot 尾段，逐语句同源）。 */
    private void paintLineSeries(Graphics2D g2, PlotCtx c, float enterP) {
        List<double[]> ps = c.ps;
        List<Series> series = c.series;
        LinearScale vs = c.vs;
        LinearScale secVs = c.secVs;
        Rectangle inner = c.inner;
        CategoryScale cs = c.cs;
        ChartData d = c.d;
        int from = c.from, to = c.to;
        float enter = Math.max(0f, Math.min(1f, enterP));
        boolean clipEnter = enter < 1f;
        if (clipEnter) {
            // 入场=自左向右揭示（轴/网格不参与，已画完）
            g2 = (Graphics2D) g2.create();
            g2.clip(new Rectangle(inner.x, inner.y, (int) (inner.width * enter), inner.height));
        }
        // 正在查看的点位辅助线（crosshair，用户需求）：hover 类目 → 带中心纵贯竖线；
        // 命中具体系列数据点时再补横贯横线——交点即当前查看的点位，一眼可辨。
        // 画在系列之下（数据不被遮挡）；虚线 borderBase 比网格线深一档（辅助指示层级）。
        if (hoverCategory >= from && hoverCategory < to && hoverCategory < cs.getCount()) {
            int gx = (int) Math.round(inner.x + cs.bandCenter(hoverCategory) * inner.width);
            g2.setColor(theme().getBorderBase());
            g2.setStroke(CROSSHAIR_STROKE);
            g2.drawLine(gx, inner.y, gx, inner.y + inner.height);
            if (hoverSeries >= 0) {
                // hoverSeries 为绝对系列索引（T5 语义），映射回可见序取数据点 y；
                // 副轴系列横线按副轴比例尺（各系列自分域，spec §5）
                for (int si = 0; si < ps.size(); si++) {
                    if (d.getSeries().indexOf(series.get(si)) != hoverSeries) continue;
                    if (hoverCategory >= ps.get(si).length) continue;
                    double v = ps.get(si)[hoverCategory];
                    if (Double.isNaN(v)) continue;
                    int gy = plotY(scaleFor(series.get(si), vs, secVs), inner, v);
                    g2.drawLine(inner.x, gy, inner.x + inner.width, gy);
                }
            }
        }
        for (int si = 0; si < ps.size(); si++) {
            Series s = series.get(si);
            Color color = effectiveColor(s);
            LinearScale scale = scaleFor(s, vs, secVs); // 系列自分域（主 vs / 副 secVs）
            List<double[]> runs = collectRuns(ps.get(si), cs, scale, inner, from, to);
            Path2D path = buildStrokePath(runs);
            if (path == null) continue;
            if (area) {
                // 面积=每段 run 各自闭合到绘图区底边，系列色 15% alpha 平铺。
                // 注：不能整条 path 一次闭合——Path2D 填充只隐式闭合各 moveTo 子路径，
                // 非末段 run 会「折线+首末连线」成弦多边形（2 点 run 面积归零），
                // 末段还会带着全系列首末点沿基线越过 gap 外扩
                g2.setColor(withAlpha(color, AREA_ALPHA));
                g2.fill(buildFillPath(runs, inner));
            }
            g2.setColor(color);
            g2.setStroke(LINE_STROKE);
            g2.draw(path);
            // hover 数据点标记（仅 hover 类目时显示；陈旧索引防御——基类 dataChanged
            // 不重置 hoverCategory（T4 已知 minor，立案勿顺手修），数据变短后可能越界；
            // 窗口外类目不画标记（V4 T8：与 locateHover 窗口过滤一致））
            if (hoverCategory >= from && hoverCategory < to
                    && hoverCategory < cs.getCount()
                    && hoverCategory < ps.get(si).length) {
                double v = ps.get(si)[hoverCategory];
                if (!Double.isNaN(v)) {
                    int mx = firstXlike(ps.get(si), cs, inner, hoverCategory);
                    int my = plotY(scale, inner, v);
                    g2.setColor(theme().getFillBlank()); // 白边描圈，压线上仍可辨
                    g2.fillOval(mx - 4, my - 4, 8, 8);
                    g2.setColor(color);
                    g2.fillOval(mx - 3, my - 3, 6, 6);
                }
            }
        }
        if (clipEnter) g2.dispose();
    }

    /** 滑块缩略渲染（V4 T8）：全量数据微缩折线（线宽 1，全量域），窗外部分由基类遮罩弱化。
     *  V2 双轴：副轴系列按副域渲染（缩略条分域不混轴，spec §4），副轴关闭时逐值同旧。 */
    @Override
    protected void paintZoomThumb(Graphics2D g2, Rectangle band) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 2) return;
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        double[] dm = domain(); // 主轴全量域：缩略条呈现数据全貌
        LinearScale vs = new LinearScale(dm[0], dm[1]);
        LinearScale secVs = null;
        if (hasSecondarySeries()) {
            double[] secDm = secondaryDomain(); // 副轴全量域（不折参考线）
            secVs = new LinearScale(secDm[0], secDm[1]);
        }
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        g2.setStroke(THUMB_STROKE);
        for (int si = 0; si < ps.size(); si++) {
            g2.setColor(effectiveColor(series.get(si)));
            Path2D path = buildStrokePath(collectRuns(ps.get(si), cs,
                    scaleFor(series.get(si), vs, secVs), band, 0, d.getCategoryCount()));
            if (path != null) g2.draw(path);
        }
    }

    /**
     * 悬停定位：缩放窗口子集内取最近类目带中心（副轴开启时命中界=内层收缩矩形），
     * tooltip 逐可见系列列值——主/副轴系列各按本轴比例尺取 y。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；类目不足/未绘制/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 2) return null;
        // 副轴开启时命中界=内层收缩矩形（右刻度带不命中，Pareto 先例）；
        // 关闭时 innerPlot==lastPlot 逐值同旧；未绘制过回退 lastPlotRect
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        // 缩放窗口（V4 T8）：只在窗口子集内找最近类目——与 paintPlot 同一窗口口径
        int from = zoomStartIndex(d.getCategoryCount());
        int to = zoomEndIndex(d.getCategoryCount());
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int c = from; c < to; c++) {
            double center = plot.x + cs.bandCenter(c) * plot.width;
            double dist = Math.abs(px - center);
            if (dist < best) { best = dist; cat = c; }
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        double[] dm = domain();
        // 与 paintPlot 同源（域对齐 nice 刻度；钉死值域精确不复对 nice，W16 T1）——
        // 像素口径一致（V3 T6 一致性纪律）；副轴系列按副域取 y（各系列自分域，spec §5）
        LinearScale vs = yRangeOverride != null ? new LinearScale(dm[0], dm[1])
                                                : tickAlignedScale(dm[0], dm[1]);
        LinearScale secVs = null;
        if (hasSecondarySeries()) {
            double[] secDm = secondaryDomain();
            secVs = tickAlignedScale(secDm[0], secDm[1]);
        }
        // 命中 12px 内最近数据点；hitSeries 记绝对系列索引（T5 评审统一语义：
        // hoverSeries 为 getChartData().getSeries() 下标，存在隐藏系列时可见序会错位）
        int hitSeries = -1;
        double bestD = 12;
        for (int si = 0; si < ps.size(); si++) {
            if (cat >= ps.get(si).length) continue;
            double v = ps.get(si)[cat];
            if (Double.isNaN(v)) continue;
            double dx = px - (plot.x + cs.bandCenter(cat) * plot.width);
            double dy = py - plotY(scaleFor(series.get(si), vs, secVs), plot, v);
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < bestD) {
                bestD = dist;
                hitSeries = d.getSeries().indexOf(series.get(si));
            }
        }
        List<TipRow> rows = new ArrayList<TipRow>();
        for (int si = 0; si < ps.size(); si++) {
            double v = cat < ps.get(si).length ? ps.get(si)[cat] : Double.NaN;
            if (Double.isNaN(v)) continue;
            // tooltip 展示原始数据值：0.001 步长给至多 3 位小数并去尾零（与柱状图同口径）
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        if (rows.isEmpty()) return null;
        return new HoverInfo(cat, hitSeries,
                cat < d.getCategories().size() ? d.getCategories().get(cat) : "", rows);
    }

    // ==================== 私有辅助 ====================

    /**
     * 收集连续非空缺段的点坐标：每段一个 [x0,y0,x1,y1,…] 数组（像素坐标）。
     * 空缺（NaN）抬笔分段；类目遍历限 [from,to)（V4 T8 缩放窗口；bandCenter 用绝对
     * 索引，故窗口内点仍落在全量带位上）；值多于窗口时越界部分无处安放，跳过。
     */
    private List<double[]> collectRuns(double[] vals, CategoryScale cs,
                                       LinearScale vs, Rectangle plot, int from, int to) {
        List<double[]> runs = new ArrayList<double[]>();
        int n = Math.min(to, vals.length);
        double[] runX = new double[n + 1];
        double[] runY = new double[n + 1];
        int run = 0;
        for (int i = from; i <= n; i++) {
            if (i < n && i >= 0 && !Double.isNaN(vals[i])) {
                runX[run] = plot.x + cs.bandCenter(i) * plot.width;
                runY[run] = plotY(vs, plot, vals[i]);
                run++;
                continue;
            }
            if (run > 0) {
                double[] pts = new double[run * 2];
                for (int k = 0; k < run; k++) {
                    pts[2 * k] = runX[k];
                    pts[2 * k + 1] = runY[k];
                }
                runs.add(pts);
                run = 0;
            }
        }
        return runs;
    }

    /**
     * 折线描边路径：每段 run 一个子路径；smooth 时段内以二次贝塞尔中点法平滑——
     * 数据点为控制点、相邻点中点为锚（首段控制点=起点、末段直线收尾均为该法固有
     * 形态；曲线过中点、不超调）。
     * <p>实现注：任务简报片段「quadTo(ctrl=prev, mid) + quadTo(end=cur)」两段分别
     * 退化为直线（控制点=起点 / 控制点=终点），几何与折线完全一致（实测像素级相同），
     * smooth 开关形同虚设——本实现按标准中点法修正，selfCheck ② 的形状变化断言防回归。
     * 返回 null = 无可画点。
     */
    private Path2D buildStrokePath(List<double[]> runs) {
        if (runs.isEmpty()) return null;
        Path2D.Float path = new Path2D.Float();
        for (double[] pts : runs) appendRunSubpath(path, pts);
        return path;
    }

    /**
     * 面积填充路径：每段 run 各自「折线 → (末点 x, 底边) → (首点 x, 底边) → 闭合」，
     * 逐段落到基线——前段 run 不因隐式闭合面积归零/成弦多边形，也不越过 gap 外扩。
     * 返回 null = 无可画点。
     */
    private Path2D buildFillPath(List<double[]> runs, Rectangle plot) {
        if (runs.isEmpty()) return null;
        Path2D.Float fill = new Path2D.Float();
        int bottom = plot.y + plot.height;
        for (double[] pts : runs) {
            appendRunSubpath(fill, pts);
            fill.lineTo(pts[pts.length - 2], bottom);
            fill.lineTo(pts[0], bottom);
            fill.closePath();
        }
        return fill;
    }

    /** 将一个 run 的折线/平滑子路径追加到 path（自 moveTo 起，不含闭合）。 */
    private void appendRunSubpath(Path2D.Float path, double[] pts) {
        int m = pts.length / 2;
        path.moveTo(pts[0], pts[1]);
        if (smooth && m > 2) {
            for (int c = 0; c < m - 1; c++) {
                path.quadTo(pts[2 * c], pts[2 * c + 1],
                        (pts[2 * c] + pts[2 * c + 2]) / 2d,
                        (pts[2 * c + 1] + pts[2 * c + 3]) / 2d);
            }
            path.lineTo(pts[2 * (m - 1)], pts[2 * (m - 1) + 1]); // 末段直线收尾（该法固有）
        } else {
            for (int j = 1; j < m; j++) path.lineTo(pts[2 * j], pts[2 * j + 1]);
        }
    }

    /** 第 i 点像素 x 坐标（调用方保证 i 为已检查的合法类目）。 */
    private int firstXlike(double[] vals, CategoryScale cs, Rectangle plot, int i) {
        return (int) Math.round(plot.x + cs.bandCenter(i) * plot.width);
    }

    /** withAlpha 私有副本（基类同名方法为 private 不可见）。 */
    private static Color withAlpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(Math.max(0f, Math.min(1f, a)) * 255f));
    }

    // ==================== 框选刷选 Brush（V5 T9） ====================

    /**
     * 刷选命中（spec §6.2）：类目带中心（与 {@link #paintXLabels}/hover 同式
     * {@code plot.x + bandCenter(c)·plot.width}）落在选区 x 区间内即命中——类目为
     * 「全高带」语义，y 不参与判定。只遍历缩放窗口内可见类目（V4 T8 窗口口径，
     * 与 {@link #paintPlot}/{@link #locateHover} 一致，T3 一致性教训），返回
     * <b>绝对类目索引</b>（非窗口内相对下标——与 paintXLabels 的 fromIdx 同一纪律）。
     * selection 为组件坐标，先按 {@link #lastPlotRect()} 裁剪再判断。空缺值（NaN）
     * 类目仍按带覆盖命中（选中语义是「类目区间」而非数据点）。
     */
    @Override
    protected List<Integer> hitTestBrush(Rectangle selection) {
        List<Integer> out = new ArrayList<Integer>();
        ChartData d = getChartData();
        // 副轴开启时选区按内层收缩矩形裁剪、带中心按 inner 宽展开（spec §6 扫描清单；
        // 关闭时 innerPlot==lastPlot 逐值同旧）
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (d == null || d.getCategoryCount() < 2 || plot == null || selection == null) return out;
        Rectangle sel = selection.intersection(plot); // 组件坐标选区按 plot 裁剪
        if (sel.isEmpty()) return out;
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        int from = zoomStartIndex(d.getCategoryCount());
        int to = zoomEndIndex(d.getCategoryCount());
        for (int c = from; c < to; c++) {
            double cx = plot.x + cs.bandCenter(c) * plot.width;
            if (cx >= sel.x && cx < sel.x + sel.width) out.add(c);
        }
        return out;
    }

    /**
     * 与 {@link #hitTestBrush} 索引同序的坐标明细：类目带中心像素
     * {@code double[]{x, y}}——x = 带中心像素（类目轴无数据 x，带中心即其位置语义），
     * y = 绘图区垂直中点（全高带选中的区域中心）。
     * <b>brushPoints 不得返回 null</b>（T8 评审遗留裁定）：空命中/空入参恒返回空列表。
     */
    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        List<double[]> out = new ArrayList<double[]>();
        ChartData d = getChartData();
        // y 取绘图区垂直中点：副轴开启时为内层矩形中点（与命中界同源，spec §6）
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (indices == null || indices.isEmpty() || d == null || plot == null) return out;
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        for (int i = 0; i < indices.size(); i++) {
            int c = indices.get(i);
            if (c < 0 || c >= d.getCategoryCount()) continue; // 防御：越界索引跳过
            out.add(new double[]{plot.x + cs.bandCenter(c) * plot.width,
                                 plot.y + plot.height / 2d});
        }
        return out;
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（先全量复验基类 {@code selfCheck}）：线过数据点像素、平滑模式真实改变
     * 形状、面积图填充、双轴系列分域、缩放窗口过滤与图例显隐等契约（禁动画确定性断言）。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // 基类行为全量复验

        // 注：必须在禁用动画之后再 setChartData（T5 同款教训）——构造内 go(A_ENTER)
        // 会真实起播（400ms 从 0 爬升），离屏渲染发生在数毫秒内、enter≈0，左侧 clip
        // 把数据点裁掉，① 像素断言非确定性红。
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstLineChart line = new AstLineChart(sample());
            line.setSize(480, 320);

            // ① 线经过数据点：点坐标附近应存在系列色像素（r=4 邻域，2px 线宽 + AA）
            BufferedImage img = render(line);
            Rectangle plot = line.lastPlotRect();
            CategoryScale cs = new CategoryScale(3);
            double[] dm = line.domainForTest();
            org.swelement.chart.LinearScale vs = tickAlignedScale(dm[0], dm[1]);
            int px = (int) (plot.x + cs.bandCenter(1) * plot.width);
            int py = line.plotYForTest(vs, plot, 200d); // 系列 A 第 2 点值 200
            assert hasColorNear(img, px, py, colorOf(line, 0), 4)
                    : "折线应经过 (二月, 200) 数据点";

            // ② 平滑模式不抛异常、有系列色、且确实改变了折线形状（对照直线渲染，
            // 防平滑开关静默失效时 countColor 仍被直线满足的空通过）
            BufferedImage straight = render(line);
            line.setSmooth(true);
            img = render(line);
            assert countColor(img, colorOf(line, 0)) > 0 : "平滑折线应有系列色";
            assert countChangedNear(straight, img, px, py, 40) > 0 : "平滑应改变折线形状";
            line.setSmooth(false);

            // ③ 面积填充：绘图区内应出现带 alpha 的系列色染色像素（0.15 平铺）。
            // 阈值取 plot 宽：线缘 AA 溢出进该 alpha 带实测 ~146px（area=off 亦 >0），
            // 填充为数千级（480×320 实测 21514）——>0 会被线缘空通过（T5 ⑦ 同款教训）
            line.setArea(true);
            img = render(line);
            assert countAreaTint(img, colorOf(line, 0), plot) > plot.width
                    : "面积图应有染色像素, got " + countAreaTint(img, colorOf(line, 0), plot);
            line.setArea(false);

            // ④ 空缺断线：null 值处无线段（中间断开不抛异常）
            ChartData dgap = new ChartData(java.util.Arrays.asList("一", "二", "三", "四", "五"));
            // 注：Series 变参构造为 double...，字面 null 无法经 varargs 传入，走 List 构造
            Series sgap = new Series("G", java.util.Arrays.asList(10d, 20d, null, 30d, 40d));
            dgap.addSeries(sgap);
            AstLineChart lgap = new AstLineChart(dgap);
            lgap.setSize(480, 320);
            render(lgap); // 不抛异常即通过

            // ④b gap+area：每段 run 须各自闭合到基线——前段 run 靠基线处应有填充色、
            // 空缺 gap 带中心处基线附近不得有填充色、末段 run 靠基线处应有填充色
            // （若整体闭合：前段 run 隐式闭合面积归零，末段沿基线越过 gap 向左外扩）
            Series s0g = dgap.getSeries().get(0);
            Color c0g = s0g.getOverrideColor() != null ? s0g.getOverrideColor()
                    : lgap.palette().seriesColor(0);
            lgap.setArea(true);
            BufferedImage imgG = render(lgap);
            Rectangle plotG = lgap.lastPlotRect();
            CategoryScale csG = new CategoryScale(5);
            int bottomG = plotG.y + plotG.height;
            int xRun1 = plotG.x + (int) ((csG.bandCenter(0) + csG.bandCenter(1)) / 2d * plotG.width);
            int xGap = plotG.x + (int) (csG.bandCenter(2) * plotG.width);
            int xRun2 = plotG.x + (int) ((csG.bandCenter(3) + csG.bandCenter(4)) / 2d * plotG.width);
            boolean run1Fill = scanTintDown(imgG, xRun1, bottomG - 2, bottomG - 16, c0g);
            boolean gapFill = scanTintDown(imgG, xGap, bottomG - 2, bottomG - 16, c0g);
            boolean run2Fill = scanTintDown(imgG, xRun2, bottomG - 2, bottomG - 16, c0g);
            assert run1Fill : "前段 run 靠基线处应有面积填充（隐式闭合会使其归零）";
            assert !gapFill : "面积填充不得越过空缺 gap（末段沿基线外扩）";
            assert run2Fill : "末段 run 靠基线处应有面积填充";
            lgap.setArea(false);

            // ⑤ hover 数据点标记：hover 前后该点邻域像素必须发生改变（标记含 fillBlank
            // 外圈、落在折线之外——若标记未画，仅探系列色会被折线本身空满足），且点
            // 附近仍应存在系列色（标记内圈）
            img = render(line);
            plot = line.lastPlotRect();
            BufferedImage plain = img;
            line.hoverCategory = 1;
            img = render(line);
            int px2 = (int) (plot.x + new CategoryScale(3).bandCenter(1) * plot.width);
            int py2 = line.plotYForTest(vs, plot, 200d);
            assert countChangedNear(plain, img, px2, py2, 7) >= 8 : "hover 点应有标记";
            assert hasColorNear(img, px2, py2, colorOf(line, 0), 7) : "hover 点应有系列色内圈";
            // ⑤-2（用户需求）点位辅助线 crosshair：hoverCategory=1 → 带中心纵贯虚线。
            // borderBase 覆盖同位置的 borderLighter 纵网格线——列顶部采样应为一档更深的墨
            Color cb = theme().getBorderBase();
            boolean vLine = false;
            for (int y = plot.y + 1; y <= plot.y + 8 && !vLine; y++) {
                Color c = new Color(img.getRGB(px2, y));
                vLine = Math.abs(c.getRed() - cb.getRed()) <= 12
                        && Math.abs(c.getGreen() - cb.getGreen()) <= 12
                        && Math.abs(c.getBlue() - cb.getBlue()) <= 12;
            }
            assert vLine : "hover 类目应有纵贯辅助线（borderBase 虚线）";
            // ⑤-3 命中具体系列点（series 0 @ cat 1 = 200）→ 该行左缘应有 borderBase 横线
            line.hoverCategory = 1;
            line.hoverSeries = 0;
            img = render(line);
            boolean hLine = false;
            for (int x = plot.x + 2; x <= plot.x + 12 && !hLine; x++) {
                Color c = new Color(img.getRGB(x, py2));
                hLine = Math.abs(c.getRed() - cb.getRed()) <= 12
                        && Math.abs(c.getGreen() - cb.getGreen()) <= 12
                        && Math.abs(c.getBlue() - cb.getBlue()) <= 12;
            }
            assert hLine : "命中系列点应有横贯辅助线（crosshair 横线）";
            line.hoverCategory = -1;
            line.hoverSeries = -1;

            // ⑤b locateHover 语义：hitSeries 为绝对系列索引（T5 评审统一）——
            // 隐藏系列 A 后 B 的可见序变 0，但命中结果仍必须是绝对索引 1
            double[] dm1 = line.domainForTest();
            org.swelement.chart.LinearScale vs1 = tickAlignedScale(dm1[0], dm1[1]);
            int yB = line.plotYForTest(vs1, plot, 130d); // 系列 B 在类目 1 的值
            HoverInfo hit = line.locateHover(px2, yB + 1);
            assert hit != null && hit.category == 1 : "应命中类目 1";
            assert hit.series == 1 : "B 的绝对索引应为 1, got " + hit.series;
            line.getChartData().getSeries().get(0).setVisible(false); // 隐藏 A
            render(line);
            plot = line.lastPlotRect(); // 隐藏 A 改变值域/轴宽 → plot 需刷新
            double[] dm2 = line.domainForTest();
            org.swelement.chart.LinearScale vs2 = tickAlignedScale(dm2[0], dm2[1]);
            int pxB = (int) (plot.x + new CategoryScale(3).bandCenter(1) * plot.width);
            int yB2 = line.plotYForTest(vs2, plot, 130d);
            hit = line.locateHover(pxB, yB2 + 1);
            assert hit != null && hit.series == 1
                    : "隐藏 A 后 B 的绝对索引仍应为 1（非可见序 0）, got " + hit.series;
            line.getChartData().getSeries().get(0).setVisible(true);
            render(line);
            plot = line.lastPlotRect(); // 恢复 A 可见后的布局基准

            // ⑤c 入场 clip：enter=0.5 时折线只揭示左半，右半不得出现系列色像素
            line.anim.setProgress(A_ENTER, 0.5f);
            img = render(line);
            Color c0 = colorOf(line, 0);
            int mid = plot.x + plot.width / 2;
            int right = 0;
            for (int y = plot.y; y < plot.y + plot.height; y++) {
                for (int x = mid + 8; x < plot.x + plot.width; x++) { // +8: 线缘 AA 余量
                    int p = img.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 200) continue;
                    int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.abs(r - c0.getRed()) <= 30 && Math.abs(g - c0.getGreen()) <= 30
                            && Math.abs(b - c0.getBlue()) <= 30) {
                        right++;
                    }
                }
            }
            assert right == 0 : "入场中途右半不应出现折线像素, got " + right;
            line.anim.setProgress(A_ENTER, 1f);

            // ⑤d（V4 T8）缩放窗口：paint/locate/类目标签三处一致的窗口过滤。
            // 12 点单调数据开 zoom [0.25,0.75] → 窗口 [3,9) 恰 6 类目：窗外（cat1=20）
            // 无折线无标签、窗内（cat5=60）有；zoom 关闭回归全量。
            ChartData d12 = new ChartData(java.util.Arrays.asList(
                    "1月", "2月", "3月", "4月", "5月", "6月",
                    "7月", "8月", "9月", "10月", "11月", "12月"));
            double[] v12 = new double[12];
            for (int i = 0; i < 12; i++) v12[i] = 10d * (i + 1);
            d12.addSeries(new Series("M", v12));
            AstLineChart l12 = new AstLineChart(d12);
            l12.setSize(480, 320);
            Color cM = colorOf(l12, 0);
            BufferedImage img12off = render(l12); // zoom 关闭基线
            CategoryScale cs12 = new CategoryScale(12);
            double[] dm12 = l12.domainForTest();
            org.swelement.chart.LinearScale vs12 = tickAlignedScale(dm12[0], dm12[1]);
            int outX = (int) (l12.lastPlotRect().x + cs12.bandCenter(1) * l12.lastPlotRect().width);
            int inX = (int) (l12.lastPlotRect().x + cs12.bandCenter(5) * l12.lastPlotRect().width);
            // 探针 y 按各自布局状态计算（zoom 启用使 plot 高度缩减，数据 y 随之变化）
            int outYOff = l12.plotYForTest(vs12, l12.lastPlotRect(), 20d);
            assert hasColorNear(img12off, outX, outYOff, cM, 6) : "zoom 关闭时 cat1 应有折线";
            // ⑤d-0（V5 T2）消费方契约：折线支持 zoom——setZoomEnabled(true) 不抛
            boolean zoomThrew = false;
            try { l12.setZoomEnabled(true); } catch (IllegalArgumentException e) { zoomThrew = true; }
            assert !zoomThrew : "折线应支持 zoom（setZoomEnabled(true) 不抛）";
            l12.getZoom().setRange(0.25, 0.75);
            BufferedImage img12 = render(l12);
            Rectangle plotOn = l12.lastPlotRect();
            int outYOn = l12.plotYForTest(vs12, plotOn, 20d);
            int inYOn = l12.plotYForTest(vs12, plotOn, 60d);
            assert l12.zoomStartIndex(12) == 3 && l12.zoomEndIndex(12) == 9
                    : "窗口 [0.25,0.75]×12 → [3,9) 恰 6 类目, got ["
                      + l12.zoomStartIndex(12) + "," + l12.zoomEndIndex(12) + ")";
            assert !hasColorNear(img12, outX, outYOn, cM, 6) : "窗口外 cat1 不应再有折线";
            assert hasColorNear(img12, inX, inYOn, cM, 6) : "窗口内 cat5 应有折线";
            // locate 一致：类目遍历限窗口子集——窗外位置命中吸附到最近窗口类目（from），
            // 窗内命中为绝对类目索引（类目轴 hover 语义：吸附最近列，12px 仅约束 hitSeries）
            HoverInfo hitOut = l12.locateHover(outX, outYOn);
            assert hitOut != null && hitOut.category >= 3 && hitOut.category < 9
                    : "窗外位置命中应吸附窗口内类目（遍历限 [3,9)）, got "
                      + (hitOut == null ? "null" : String.valueOf(hitOut.category));
            HoverInfo hit12 = l12.locateHover(inX, inYOn);
            assert hit12 != null && hit12.category == 5 : "窗口内应命中绝对类目 5, got "
                    + (hit12 == null ? "null" : String.valueOf(hit12.category));
            // 类目标签子集：绘制于滑块带之下——窗外类目带下无文字墨水、窗内有
            Rectangle band12 = l12.zoomBandRect();
            int labelY0 = band12.y + band12.height + 2;
            boolean outLabel = false, inLabel = false;
            for (int dy = 0; dy < 12 && !(outLabel && inLabel); dy++) {
                for (int dx = -14; dx <= 14; dx++) {
                    if (((img12.getRGB(outX + dx, labelY0 + dy) >>> 24) & 0xFF) >= 200) outLabel = true;
                    if (((img12.getRGB(inX + dx, labelY0 + dy) >>> 24) & 0xFF) >= 200) inLabel = true;
                }
            }
            assert !outLabel : "窗外类目标签不应绘制（子集标签）";
            assert inLabel : "窗内类目标签应绘制于滑块带之下";
            // 缩略条：全量微缩折线——滑块带内应有系列色墨水（窗内区域）
            Rectangle bandIn = l12.zoomBandRect();
            boolean thumbInk = false;
            for (int y = bandIn.y; y < bandIn.y + bandIn.height && !thumbInk; y++) {
                for (int x = bandIn.x + 5; x < bandIn.x + bandIn.width - 5 && !thumbInk; x++) {
                    thumbInk = colorNear(img12, x, y, cM, 60);
                }
            }
            assert thumbInk : "缩略条内应有全量微缩折线墨水";
            // zoom 关闭回归：全量折线恢复
            l12.setZoomEnabled(false);
            assert hasColorNear(render(l12), outX, outYOff, cM, 6) : "关闭 zoom 应恢复全量折线";

            // ⑥ 负值域：最宽刻度是带负号的长标签（如 -2500000），只量末档（0）会低估
            // left inset，标签左溢出组件被裁——断言 axisInsets ≥ 最宽标签 + gap，
            // 且标签区确有文字像素、组件左缘 2px 内无文字像素（左溢裁切特征）
            ChartData dneg = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dneg.addSeries(new Series("N", -2_000_000d, -500_000d));
            AstLineChart lneg = new AstLineChart(dneg);
            lneg.setSize(480, 320);
            BufferedImage imgN = render(lneg);
            Rectangle plotN = lneg.lastPlotRect();
            java.awt.Graphics2D tmpG = imgN.createGraphics();
            java.awt.FontMetrics fmN = tmpG.getFontMetrics(theme().getFontCaption());
            tmpG.dispose();
            double[] dmN = lneg.domainForTest();
            double[] ticksN = LinearScale.niceTicks(dmN[0], dmN[1], 5);
            double stepN = ticksN[1] - ticksN[0];
            int widestN = 0;
            for (double t : ticksN) {
                widestN = Math.max(widestN, fmN.stringWidth(LinearScale.formatTick(t, stepN)));
            }
            assert lneg.axisInsets(fmN).x >= widestN + theme().getSpaceXs()
                    : "left inset 应覆盖最宽刻度标签（含负号）, inset="
                      + lneg.axisInsets(fmN).x + " widest=" + widestN;
            boolean labelSeen = false, edgeClipped = false;
            for (int y = plotN.y; y < plotN.y + plotN.height; y++) {
                for (int x = 0; x < plotN.x - 2; x++) {
                    int p = imgN.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 200) continue;
                    int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.max(r, Math.max(g, b)) >= 150) continue; // 只认深色文字像素
                    labelSeen = true;
                    if (x < 2) edgeClipped = true;
                }
            }
            assert labelSeen : "负值域左侧应绘有轴刻度标签";
            assert !edgeClipped : "轴刻度标签不应贴组件左缘（左溢裁切特征）";

            // ⑥b（用户需求）Y 轴首尾刻度重叠修复：值域对齐 niceTicks 首末刻度后，全部刻度
            // 字形独立（左侧带墨水行簇按小间隙合并后计数 = 刻度数）。修复前首末刻度越出
            // 数据域被 normalize 钳制到绘图区边缘，与相邻刻度字形粘连（簇数 < 刻度数，
            // showcase 440×260 实测 8 簇/10 刻度——顶部 120/130 合并、底部 40/50 重叠）。
            ChartData dov = new ChartData(java.util.Arrays.asList(
                    "1月", "2月", "3月", "4月", "5月", "6月",
                    "7月", "8月", "9月", "10月", "11月", "12月"));
            dov.addSeries(new Series("北京", 82d, 78d, 90d, 86d, 95d, 102d,
                    118d, 112d, 96d, 88d, 92d, 108d));
            dov.addSeries(new Series("上海", 70d, 74d, 68d, 82d, 88d, 94d,
                    105d, 99d, 108d, 96d, 84d, 90d));
            dov.addSeries(new Series("广州", 55d, 60d, 64d, 58d, 72d, 80d,
                    86d, 92d, 84d, 76d, 68d, 74d));
            AstLineChart lov = new AstLineChart(dov);
            lov.setSize(440, 260); // showcase chartCompare 同尺寸（缺陷实测尺寸）
            BufferedImage imgOv = render(lov);
            Rectangle plotOv = lov.lastPlotRect();
            java.util.List<int[]> inkRows = new ArrayList<int[]>(); // 墨水行簇 {minY, maxY}
            for (int y = 0; y < imgOv.getHeight(); y++) {
                boolean ink = false;
                for (int x = 0; x < plotOv.x - 1 && !ink; x++) {
                    int p = imgOv.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 200) continue;
                    int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.max(r, Math.max(g, b)) < 170) ink = true;
                }
                if (ink) {
                    if (!inkRows.isEmpty() && y - inkRows.get(inkRows.size() - 1)[1] <= 3) {
                        inkRows.get(inkRows.size() - 1)[1] = y; // AA 碎片合并（同字形间隙 ≤3px）
                    } else {
                        inkRows.add(new int[]{y, y});
                    }
                }
            }
            double[] dmOv = lov.domainForTest();
            int tickCount = LinearScale.niceTicks(dmOv[0], dmOv[1], 5).length;
            assert inkRows.size() == tickCount
                    : "⑥b 全部 Y 刻度字形应独立（无首尾钳制粘连）, 字形簇=" + inkRows.size()
                      + " 刻度数=" + tickCount;

            // ⑦ 空数据安全
            render(new AstLineChart());

            // ⑧（V5 T9）brush 消费：选区 x 区间覆盖类目带中心 → 绝对类目索引 + 带中心像素坐标；
            // zoom 窗口开启时只命中窗口内类目（索引仍为绝对下标）
            line.setBrushEnabled(true);
            render(line);
            Rectangle bPlot = line.lastPlotRect();
            final int[] selCalls = {0};
            final List<Integer> selIdx = new ArrayList<Integer>();
            final List<double[]> selPts = new ArrayList<double[]>();
            AstChart.BrushListener bl = new AstChart.BrushListener() {
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    selCalls[0]++;
                    selIdx.clear();
                    selIdx.addAll(idx);
                    selPts.clear();
                    selPts.addAll(pts);
                }
                public void brushCleared() { }
            };
            line.addBrushListener(bl);
            long stamp = System.currentTimeMillis();
            int mods = MouseEvent.BUTTON1_DOWN_MASK;
            // 选区覆盖类目 1、2（x 自 0.4 宽起至右缘内缩 2px；类目 0 带中心 1/6 在选区外）
            CategoryScale csB = new CategoryScale(3);
            double cx1 = bPlot.x + csB.bandCenter(1) * bPlot.width;
            int brushX0 = bPlot.x + (int) (bPlot.width * 0.4);
            dragBrush(line, stamp, mods, brushX0, bPlot.y + 2,
                    bPlot.x + bPlot.width - 2, bPlot.y + bPlot.height - 2);
            assert selCalls[0] == 1 : "release 应触发一次 brushSelected, got " + selCalls[0];
            assert selIdx.equals(java.util.Arrays.asList(1, 2))
                    : "选区应覆盖类目 1、2 的绝对索引, got " + selIdx;
            assert selPts.size() == 2 : "坐标明细应与索引同长, got " + selPts.size();
            assert Math.abs(selPts.get(0)[0] - cx1) < 1e-6
                    : "索引 1 坐标 x 应为类目带中心像素, got " + selPts.get(0)[0] + " exp " + cx1;
            assert Math.abs(selPts.get(0)[1] - (bPlot.y + bPlot.height / 2d)) < 1e-6
                    : "索引 1 坐标 y 应为绘图区垂直中点, got " + selPts.get(0)[1];
            // zoom 并存（复用 ⑤d 的 12 类目图）：窗口 [0.25,0.75] → 全 plot 选区只命中窗口内
            // 类目，且为绝对索引 [3,9)（非窗口相对 0..5）
            l12.setBrushEnabled(true);
            l12.setZoomEnabled(true); // 窗口模型保留 ⑤d 的 [0.25,0.75]
            assert l12.zoomStartIndex(12) == 3 && l12.zoomEndIndex(12) == 9
                    : "窗口应仍为 [3,9), got [" + l12.zoomStartIndex(12) + "," + l12.zoomEndIndex(12) + ")";
            render(l12);
            Rectangle bPlot12 = l12.lastPlotRect();
            final List<Integer> selIdx12 = new ArrayList<Integer>();
            l12.addBrushListener(new AstChart.BrushListener() {
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    selIdx12.clear();
                    selIdx12.addAll(idx);
                }
                public void brushCleared() { }
            });
            dragBrush(l12, stamp, mods, bPlot12.x + 2, bPlot12.y + 2,
                    bPlot12.x + bPlot12.width - 2, bPlot12.y + bPlot12.height - 2);
            assert selIdx12.equals(java.util.Arrays.asList(3, 4, 5, 6, 7, 8))
                    : "zoom 窗口下应只命中窗口内类目的绝对索引, got " + selIdx12;
            line.setBrushEnabled(false);
            l12.setBrushEnabled(false);
            l12.setZoomEnabled(false);

            // ⑩ 参考线（P1-D①）：值域并入 + 绘制墨迹 + 清空恢复。
            // 墨迹探针 = 基线(无参考线)/加线两次渲染逐像素对比中「新增且红主导」的像素——
            // 1px 虚线经基类 createGraphics 的 AA+STROKE_PURE 栅格化为两行 ~75% 覆盖
            // （alpha≈191 且 RGB 掺 AA 偏移），既有 countColor 的 alpha≥200 门对 1px 线恒空，
            // 故按本文件 ⑤「对照渲染防空通过」同一纪律改用基线对比（AA 不敏感、确定性）。
            AstLineChart rchart = new AstLineChart(sample());
            rchart.setSize(480, 320);
            double dmaxBefore = rchart.domain()[1];
            BufferedImage rbase = render(rchart);
            rchart.addReferenceLine(dmaxBefore + 500d, "UCL");
            assert rchart.domain()[1] >= dmaxBefore + 500d
                    : "line domain must fold reference value, got " + rchart.domain()[1];
            BufferedImage rimg = render(rchart);
            assert countRefInk(rbase, rimg) > 8
                    : "reference line ink must be visible on line chart, got "
                      + countRefInk(rbase, rimg);
            rchart.clearReferenceLines();
            assert rchart.getReferenceLineCount() == 0 && rchart.domain()[1] == dmaxBefore
                    : "clear restores domain";

            // ⑪ 通用双 Y 轴（V2 双轴，spec §7）：① 零回归 samePixels 门禁 → ⑥ brush inner 口径。
            // 数据口径：主轴产量 0..1000 量纲且含 0（主域=全量域——左轴刻度带在开关副轴间
            // 逐像素不变的前提）；副轴良率 0..100（%量纲），50 恰为副域对齐刻度的中点。
            // ⑪-1 零回归红线（spec §7-1）：从未开启实例 vs set→unset 回环实例逐字节一致
            AstLineChart never2 = new AstLineChart(dualSample());
            never2.setSize(480, 320);
            BufferedImage imgNever = render(never2);
            AstLineChart loop2 = new AstLineChart(dualSample());
            loop2.setSize(480, 320);
            loop2.setSeriesAxis(1, 1);
            loop2.setSecondaryAxisName("良率%");
            render(loop2); // 开启态先渲染一帧（登记与名称曾真实生效）
            loop2.setSeriesAxis(1, 0);
            loop2.setSecondaryAxisName(null);
            assert samePixels(imgNever, render(loop2))
                    : "set→unset 回环应与从未开启实例逐像素一致（零回归红线）";

            // ⑪-2 开启几何门禁（spec §7-2）：外层 plot 原样、inner = plot − 右带、
            //      左轴刻度位逐像素不变、右脊线/右刻度出现
            AstLineChart dual = new AstLineChart(dualSample());
            dual.setSize(480, 320);
            BufferedImage imgOff = render(dual);
            Rectangle plotOff = dual.lastPlotRect();
            assert dual.innerPlotRect() != null && dual.innerPlotRect().width == plotOff.width
                    : "未开启时 inner==plot";
            dual.setSeriesAxis(1, 1);
            BufferedImage imgOn = render(dual);
            Rectangle plotOn2 = dual.lastPlotRect();
            assert plotOn2.x == plotOff.x && plotOn2.width == plotOff.width
                    && plotOn2.height == plotOff.height : "副轴开启外层 plot 应原样（内层收缩方案）";
            // 右带宽度（与实现同式）：副域 [0,100] ±8% → [-8,108]（无参考线折叠）→ nice 刻度
            double[] secDm = new double[]{-8d, 108d};
            double[] secTicks = LinearScale.niceTicks(secDm[0], secDm[1], 5);
            java.awt.Graphics2D gCap = imgOn.createGraphics();
            FontMetrics fmCap = gCap.getFontMetrics(theme().getFontCaption());
            gCap.dispose();
            int rightBand = dual.secondaryBandWidth(fmCap, secTicks);
            Rectangle inner2 = dual.innerPlotRect();
            assert inner2.width == plotOn2.width - rightBand
                    : "inner 宽应 = plot − 副轴带, got " + inner2.width
                      + " vs " + (plotOn2.width - rightBand);
            // 左轴带（x < plot.x）逐像素不变：主域 [0,1000] 不随登记变化 → 左刻度位原样
            boolean leftSame = true;
            for (int y = 0; y < imgOn.getHeight() && leftSame; y++) {
                for (int x = 0; x < plotOn2.x; x++) {
                    if (imgOn.getRGB(x, y) != imgOff.getRGB(x, y)) { leftSame = false; break; }
                }
            }
            assert leftSame : "副轴开启不应移动左轴刻度位（x < plot.x 区域逐像素不变）";
            // 右脊线：inner 右缘一列 borderLighter
            Color spineCol = theme().getBorderLighter();
            int spineX2 = inner2.x + inner2.width;
            int spineCnt = 0;
            for (int y = inner2.y; y < inner2.y + inner2.height; y++) {
                Color c = new Color(imgOn.getRGB(spineX2, y));
                if (Math.abs(c.getRed() - spineCol.getRed()) <= 12
                        && Math.abs(c.getGreen() - spineCol.getGreen()) <= 12
                        && Math.abs(c.getBlue() - spineCol.getBlue()) <= 12) {
                    spineCnt++;
                }
            }
            assert spineCnt >= inner2.height / 2 : "inner 右缘应有右轴脊线, got " + spineCnt;
            // 右刻度文字：脊线右侧带内深色文字墨
            boolean secText = false;
            for (int y = inner2.y; y < inner2.y + inner2.height && !secText; y++) {
                for (int x = spineX2 + 2;
                        x < Math.min(imgOn.getWidth(), spineX2 + rightBand) && !secText; x++) {
                    int p = imgOn.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) >= 200
                            && Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF)) < 170) {
                        secText = true;
                    }
                }
            }
            assert secText : "右轴刻度文字应出现在脊线右侧带内";
            // 名称：开启后右带加宽一个名称带、刻度带外侧新增墨迹（对照渲染防空通过）
            BufferedImage imgNoName = render(dual);
            dual.setSecondaryAxisName("良率");
            BufferedImage imgNamed = render(dual);
            Rectangle innerNamed = dual.innerPlotRect();
            assert innerNamed.width == plotOn2.width - dual.secondaryBandWidth(fmCap, secTicks)
                    && innerNamed.width < inner2.width
                    : "名称非空时右带应加宽一个名称带, innerNamed=" + innerNamed.width
                      + " exp=" + (plotOn2.width - dual.secondaryBandWidth(fmCap, secTicks))
                      + " innerNoName=" + inner2.width;
            boolean nameDiff = false;
            for (int y = 0; y < imgNamed.getHeight() && !nameDiff; y++) {
                for (int x = inner2.x + inner2.width + 2; x < imgNamed.getWidth(); x++) {
                    if (imgNamed.getRGB(x, y) != imgNoName.getRGB(x, y)) { nameDiff = true; break; }
                }
            }
            assert nameDiff : "副轴名称应在刻度带外侧新增墨迹（对照渲染）";
            dual.setSecondaryAxisName(null);

            // ⑪-3 分域正确性（spec §7-3）：副值 50 落 inner 垂直中点 ±1px；同值 100 两轴 y 不同；
            //      主轴系列仍按主域绘制
            render(dual); // 名称清除后恢复 ⑪-2 的 inner 基准
            inner2 = dual.innerPlotRect();
            LinearScale secVs = tickAlignedScale(secDm[0], secDm[1]);
            int y50 = dual.plotYForTest(secVs, inner2, 50d);
            assert Math.abs(y50 - (inner2.y + inner2.height / 2)) <= 1
                    : "副值 50 应落副轴垂直中点 ±1px, got " + y50
                      + " vs " + (inner2.y + inner2.height / 2);
            double[] mainDm = dual.domainForTest();
            LinearScale mainVs = tickAlignedScale(mainDm[0], mainDm[1]);
            assert dual.plotYForTest(mainVs, inner2, 100d) != dual.plotYForTest(secVs, inner2, 100d)
                    : "同值 100 在两轴 y 坐标应不同（分域）";
            int px1000 = (int) (inner2.x + new CategoryScale(4).bandCenter(1) * inner2.width);
            int y1000 = dual.plotYForTest(mainVs, inner2, 1000d);
            assert hasColorNear(imgOn, px1000, y1000, colorOf(dual, 0), 6)
                    : "主轴系列应按主域绘制（产量 cat1=1000）";

            // ⑪-4 hover 命中副轴系列点（spec §7-4）：像素构造副轴点 → hitSeries=绝对索引 1
            CategoryScale cs4 = new CategoryScale(4);
            int hx2 = (int) (inner2.x + cs4.bandCenter(2) * inner2.width); // cat2 = 良率 50
            HoverInfo hitSec = dual.locateHover(hx2, y50 + 1);
            assert hitSec != null && hitSec.category == 2 && hitSec.series == 1
                    : "应命中副轴系列点（绝对索引 1）, got "
                      + (hitSec == null ? "null" : String.valueOf(hitSec.series));

            // ⑪-5 退化路径不崩（spec §7-7）：副轴全 NaN（域 {0,1} 仍画右轴）；全等值（±10%+1）；
            //      全部系列登记副轴（主轴 {0,1} 照画）
            ChartData dNaN = new ChartData(java.util.Arrays.asList("一", "二", "三"));
            dNaN.addSeries(new Series("主", 10d, 20d, 30d));
            dNaN.addSeries(new Series("空", java.util.Arrays.asList(null, null, null)));
            AstLineChart lNaN = new AstLineChart(dNaN);
            lNaN.setSize(480, 320);
            lNaN.setSeriesAxis(1, 1);
            render(lNaN); // 不抛异常即通过
            assert lNaN.hasSecondarySeries() && lNaN.innerPlotRect().width < lNaN.lastPlotRect().width
                    : "副轴全 NaN 仍应开启右带（域 {0,1} 照画）";
            ChartData dEq = new ChartData(java.util.Arrays.asList("一", "二", "三"));
            dEq.addSeries(new Series("主", 10d, 20d, 30d));
            dEq.addSeries(new Series("恒", 50d, 50d, 50d));
            AstLineChart lEq = new AstLineChart(dEq);
            lEq.setSize(480, 320);
            lEq.setSeriesAxis(1, 1);
            render(lEq); // 全等值退化 ±10%+1，不抛异常即通过
            AstLineChart lAll = new AstLineChart(dualSample());
            lAll.setSize(480, 320);
            lAll.setSeriesAxis(0, 1);
            lAll.setSeriesAxis(1, 1);
            double[] allDm = lAll.domain();
            assert allDm[0] == 0d && allDm[1] == 1d
                    : "全部系列登记副轴时主域应退化 {0,1}, got " + java.util.Arrays.toString(allDm);
            render(lAll); // 主轴 {0,1} 照画，不抛异常即通过

            // ⑪-6 brush 类目命中 inner 口径（spec §5/§6）：副轴开启时选区与带中心按 inner 计算
            dual.setBrushEnabled(true);
            render(dual);
            Rectangle bInner = dual.innerPlotRect();
            final List<Integer> brushHits = new ArrayList<Integer>();
            dual.addBrushListener(new AstChart.BrushListener() {
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    brushHits.clear();
                    brushHits.addAll(idx);
                }
                public void brushCleared() { }
            });
            long stmp = System.currentTimeMillis();
            int bmods = MouseEvent.BUTTON1_DOWN_MASK;
            // 选区 [0.26, 0.76]×inner 宽：覆盖类目 1、2 带中心（0.375/0.625），
            // 排除类目 0（0.125）与 3（0.875）——若实现误用外层 plot 宽则命中集必偏移
            dragBrush(dual, stmp, bmods,
                    bInner.x + (int) (bInner.width * 0.26), bInner.y + 2,
                    bInner.x + (int) (bInner.width * 0.76), bInner.y + bInner.height - 2);
            assert brushHits.equals(java.util.Arrays.asList(1, 2))
                    : "副轴开启时 brush 应按 inner 口径命中类目 1、2, got " + brushHits;
            dual.setBrushEnabled(false);

            // ⑪-7 缩略条分域（计划验收②/spec §4）：开启 dataZoom 后缩略条内副轴系列须按
            //      副域渲染——良率 cat2=50 在副域 [-8,108] 的顶点 y 应恰为带垂直中点；
            //      若回归为主域 [-80,1080] 渲染则落在带下部 ~21/24 处（断言必红）
            dual.setZoomEnabled(true);
            BufferedImage imgThumb = render(dual);
            Rectangle band7 = dual.zoomBandRect();
            assert band7 != null && band7.width > 0 && band7.height > 0 : "开启 zoom 后应有滑块带";
            int thumbX = band7.x + (int) Math.round(cs4.bandCenter(2) * band7.width);
            int expThumbY = (int) Math.round(band7.y + band7.height
                    * (1d - new LinearScale(-8d, 108d).normalize(50d)));
            // 探针匹配口径：1px 缩略线经 AA 栅格化，整数顶点处两行各 ~50% 覆盖——
            // colorNear 的 alpha≥200 门在此恒空（⑤d 全带扫描能命中是靠多段斜坡的整像素），
            // 故降为 alpha≥140 + tol 60（槽 0 蓝与槽 1 绿 B 通道距离 81>60，互相不可假匹配；
            // 手柄/轨道灰距顶点列甚远），并在顶点列 ±4px 窗口内取最高墨行。
            int thumbY = -1;
            Color cSThumb = colorOf(dual, 1);
            for (int y = band7.y; y < band7.y + band7.height && thumbY < 0; y++) {
                for (int x = thumbX - 4; x <= thumbX + 4 && thumbY < 0; x++) {
                    int p = imgThumb.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 140) continue;
                    int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.abs(r - cSThumb.getRed()) <= 60 && Math.abs(g - cSThumb.getGreen()) <= 60
                            && Math.abs(b - cSThumb.getBlue()) <= 60) {
                        thumbY = y;
                    }
                }
            }
            assert thumbY >= 0 : "缩略条内应有副轴系列墨（顶点列 ±4 窗口）";
            assert Math.abs(thumbY - expThumbY) <= 2
                    : "缩略条副轴系列应按副域渲染, got y=" + thumbY + " exp " + expThumbY
                      + " (主域渲染位置≈" + (int) Math.round(band7.y + band7.height
                          * (1d - new LinearScale(-80d, 1080d).normalize(50d))) + ")";
            dual.setZoomEnabled(false);

            // ⑫（2026-09-27 实时数据 API）滑动窗口追加：连续 append 渲染不崩（含 hover
            // 悬停态与 dataZoom 组合）、窗口类目数恒 ≤ 上限且系列/类目对齐、zoom 窗口随
            // count 平移、窗口饱和后 lastPlotRect 几何稳定、hover 陈旧索引防御路径不崩。
            // 数据口径：值按 7/5 周期循环 → 窗口饱和后每帧极值恒定（[20,26]×[0.5,0.9]），
            // 轴刻度标签宽度不变 → 布局输入恒定，几何稳定断言确定。
            ChartData rtData = new ChartData();
            rtData.addSeries(new Series("温度"));
            rtData.addSeries(new Series("压力"));
            rtData.setWindowSize(30);
            AstLineChart lrt = new AstLineChart(rtData);
            lrt.setSize(480, 320);
            lrt.getZoom().setRange(0.5, 1.0); // dataZoom + append 组合：窗口随 count 平移
            lrt.setZoomEnabled(true);
            rtData.append("t0", 20d, 0.5d); // 折线至少 2 类目，先垫起步数据
            rtData.append("t1", 21d, 0.6d);
            Rectangle rtPlot = null;
            for (int i = 2; i < 40; i++) {
                rtData.append("t" + i, 20d + (i % 7), 0.5d + (i % 5) * 0.1d);
                lrt.hoverCategory = Math.min(i, 29); // 悬停态连续 append（实时场景常态）
                lrt.hoverSeries = 0;
                render(lrt); // 连续 append 渲染不抛异常即通过（tween/zoom/hover 复合路径）
                int n = rtData.getCategoryCount();
                assert n <= 30 : "窗口类目数恒 ≤ 上限, got " + n;
                assert rtData.getSeries().get(0).size() == n
                        && rtData.getSeries().get(1).size() == n : "各系列值窗口应与类目数对齐";
                assert lrt.zoomStartIndex(n) == n / 2 && lrt.zoomEndIndex(n) == n
                        : "zoom 窗口应随 count 平移, got [" + lrt.zoomStartIndex(n)
                          + "," + lrt.zoomEndIndex(n) + ") exp [" + (n / 2) + "," + n + ")";
                if (n == 30) { // 窗口饱和后布局输入恒定 → plot 几何稳定
                    if (rtPlot != null) assert lrt.lastPlotRect().equals(rtPlot)
                            : "窗口饱和后 lastPlotRect 应稳定, got " + lrt.lastPlotRect()
                              + " vs " + rtPlot;
                    rtPlot = lrt.lastPlotRect();
                }
            }
            // hover 陈旧索引防御：悬停位/系列位远超当前规模（既有已知路径：dataChanged
            // 不重置 hoverCategory），渲染与 hover 命中都不得抛异常
            lrt.hoverCategory = 999;
            lrt.hoverSeries = 7;
            render(lrt);
            lrt.locateHover(240, 160);
            lrt.hoverCategory = -1;
            lrt.hoverSeries = -1;
            lrt.setZoomEnabled(false);

            // ⑬（用户实测缺陷1）横轴类目标签拥挤治理：默认态逐字节不变 + 抽稀不交叠 + 斜排预算。
            // a) 默认态红线：12 个放得下的短标签——paintXLabels 新路径 vs 桩内逐语句复刻的
            //    修复前旧循环，samePixels 逐位一致（两级策略只在「放不下」时介入）
            class XStub extends AstChart {
                final boolean legacy;
                final List<String> cats;
                XStub(boolean legacy, List<String> cats) { this.legacy = legacy; this.cats = cats; }
                @Override
                protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
                @Override
                protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                    CategoryScale cs = new CategoryScale(cats.size());
                    if (!legacy) {
                        paintXLabels(g2, plot, cs, cats);
                        return;
                    }
                    // —— 修复前旧循环逐语句复刻（samePixels 基线 oracle）——
                    g2.setFont(theme().getFontCaption());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.setColor(axisTextColor(theme()));
                    int y = plot.y + plot.height + zoomBandStripHeight()
                            + theme().getSpaceXs() + fm.getAscent();
                    int n = Math.min(cats.size(), cs.getCount());
                    for (int i = 0; i < n; i++) {
                        String label = cats.get(i);
                        int lw = fm.stringWidth(label);
                        float cx = (float) (plot.x + cs.bandCenter(i) * plot.width);
                        g2.drawString(label, cx - lw / 2f, y);
                    }
                }
                @Override
                protected HoverInfo locateHover(int px, int py) { return null; }
                @Override
                protected List<Integer> hitTestBrush(Rectangle selection) {
                    return java.util.Collections.<Integer>emptyList();
                }
                @Override
                protected List<double[]> brushPoints(List<Integer> indices) {
                    return java.util.Collections.<double[]>emptyList();
                }
            }
            List<String> cats12 = new ArrayList<String>();
            for (int i = 0; i < 12; i++) cats12.add(String.valueOf(i + 1));
            XStub stubNew = new XStub(false, cats12);
            XStub stubOld = new XStub(true, cats12);
            stubNew.setSize(480, 320);
            stubOld.setSize(480, 320);
            assert samePixels(render(stubNew), render(stubOld))
                    : "⑬a 默认态（标签放得下）渲染应与修复前逐字节一致";

            // b) 抽稀：120 个 "HH:mm:ss.SSS" 长类目 × 400px 窄图（实时模式实测口径）——
            //    横轴文字带墨迹竖簇互不交叠（相邻簇间隙 ≥ 最小间隙 − AA 容差）、簇数 =
            //    抽稀网格期望（i % N == 0）、首标签恒显（簇 0 横跨带 0 中心）
            List<String> cats120 = new ArrayList<String>();
            for (int i = 0; i < 120; i++) {
                cats120.add(String.format("%02d:%02d:%02d.%03d", 10, 8, i % 60, (i * 37) % 1000));
            }
            ChartData d120 = new ChartData(cats120);
            double[] v120 = new double[120];
            for (int i = 0; i < 120; i++) v120[i] = 20d + (i % 7);
            d120.addSeries(new Series("RT", v120));
            AstLineChart l120 = new AstLineChart(d120);
            l120.setSize(400, 300);
            BufferedImage img120 = render(l120);
            Rectangle plot120 = l120.lastPlotRect();
            java.awt.Graphics2D g120 = img120.createGraphics();
            FontMetrics fm120 = g120.getFontMetrics(theme().getFontCaption());
            g120.dispose();
            int maxW120 = 0;
            for (String s : cats120) maxW120 = Math.max(maxW120, fm120.stringWidth(s));
            double pitch120 = plot120.width / 120d;
            assert maxW120 + X_LABEL_MIN_GAP > pitch120 && maxW120 + X_LABEL_MIN_GAP <= plot120.width
                    : "⑬b 前置：400px 窄图应触发抽稀而非斜排, maxW=" + maxW120
                      + " pitch=" + pitch120 + " plotW=" + plot120.width;
            int stride120 = Math.max(1, (int) Math.ceil((maxW120 + X_LABEL_MIN_GAP) / pitch120));
            int expCount120 = (120 - 1) / stride120 + 1;
            int bandTop120 = plot120.y + plot120.height + theme().getSpaceXs();
            java.util.List<int[]> clusters120 = xLabelInkClusters(img120, plot120,
                    bandTop120, bandTop120 + fm120.getHeight());
            assert clusters120.size() == expCount120
                    : "⑬b 抽稀簇数应 = 网格期望, got " + clusters120.size() + " exp " + expCount120
                      + " (stride=" + stride120 + ")";
            for (int ci = 1; ci < clusters120.size(); ci++) {
                int gapPx = clusters120.get(ci)[0] - clusters120.get(ci - 1)[1] - 1;
                assert gapPx >= X_LABEL_MIN_GAP - 2
                        : "⑬b 相邻标签墨迹簇应保有最小间隙, gap=" + gapPx;
            }
            float cx0 = plot120.x + (float) ((0.5d / 120d) * plot120.width);
            assert clusters120.get(0)[0] <= cx0 + 2 && clusters120.get(0)[1] >= cx0 - 2
                    : "⑬b 首标签应恒显（簇 0 横跨带 0 中心）";

            // c) 斜排：130px 窄图 × 6 个 12 字符时间戳（单标签宽 + 间隙 > 轴宽）——45°
            //    旋转生效：x 轴下边距加高预算使 plot 恰缩短该量（对照同尺寸短标签图）、
            //    标签墨迹垂入单行带之下、且不出组件底缘（预算内不被裁剪）
            List<String> catsRot = new ArrayList<String>();
            for (int i = 0; i < 6; i++) catsRot.add(String.format("10:08:%02d.123", 10 + i));
            ChartData dRot = new ChartData(catsRot);
            dRot.addSeries(new Series("R", 21d, 22d, 23d, 24d, 25d, 26d));
            AstLineChart lrot = new AstLineChart(dRot);
            lrot.setSize(130, 170);
            BufferedImage imgRot = render(lrot);
            Rectangle plotRot = lrot.lastPlotRect();
            java.awt.Graphics2D gRot = imgRot.createGraphics();
            FontMetrics fmRot = gRot.getFontMetrics(theme().getFontCaption());
            gRot.dispose();
            int maxWRot = 0;
            for (String s : catsRot) maxWRot = Math.max(maxWRot, fmRot.stringWidth(s));
            assert maxWRot + X_LABEL_MIN_GAP > plotRot.width
                    : "⑬c 前置：130px 窄图应触发斜排, maxW=" + maxWRot + " plotW=" + plotRot.width;
            int expBudget = Math.max(0, (int) Math.ceil(X_LABEL_DIAG * (maxWRot + fmRot.getHeight()))
                    + theme().getSpaceXs() - (fmRot.getHeight() + theme().getSpaceXs()));
            List<String> catsShort = new ArrayList<String>();
            for (int i = 0; i < 6; i++) catsShort.add(String.valueOf(i + 1));
            ChartData dShort = new ChartData(catsShort);
            dShort.addSeries(new Series("R", 21d, 22d, 23d, 24d, 25d, 26d));
            AstLineChart lshort = new AstLineChart(dShort);
            lshort.setSize(130, 170);
            render(lshort);
            assert lshort.lastPlotRect().height - plotRot.height == expBudget
                    : "⑬c 斜排应使 x 轴下边距加高预算, diff="
                      + (lshort.lastPlotRect().height - plotRot.height) + " exp=" + expBudget;
            int bandBottomRot = plotRot.y + plotRot.height + theme().getSpaceXs()
                    + fmRot.getHeight();
            boolean inkBelow = false, inkAtEdge = false;
            for (int yy = bandBottomRot + 1; yy < imgRot.getHeight(); yy++) {
                for (int xx = 0; xx < imgRot.getWidth(); xx++) {
                    if (((imgRot.getRGB(xx, yy) >>> 24) & 0xFF) >= 200) {
                        inkBelow = true;
                        if (yy >= imgRot.getHeight() - 1) inkAtEdge = true;
                    }
                }
            }
            assert inkBelow : "⑬c 斜排标签墨迹应垂入单行带之下（45° 生效）";
            assert !inkAtEdge : "⑬c 斜排标签不应触组件底缘（预算内不被裁剪）";

            // ⑭（W16 T1）轴范围钉死族：setYRange 值域精确（比例尺不复对 nice——钉死 [0,47]
            // 时值 47 数据点贴绘图区顶，若误走对齐刻度（域扩至 nice 末档 50）点下移 ~6%H
            // 探针必红）；setXRange 钉死域为 dataZoom 分数基准（zoomStart/EndIndex 按
            // totalCount 分数换算改为相对钉死域——先设范围后开 zoom 语义自洽；关闭 zoom
            // 不清窗口 :686 既有；zoom 带拖拽后窗口恒在钉死域内）；min≥max/非有限值 IAE。
            ChartData dR14 = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dR14.addSeries(new Series("R", 5d, 47d));
            AstLineChart lr14 = new AstLineChart(dR14);
            lr14.setSize(480, 320);
            lr14.setYRange(0, 47); // 值域精确 + 比例尺精确：值 47 点贴绘图区顶
            double[] dm14 = lr14.domainForTest();
            assert dm14[0] == 0d && dm14[1] == 47d
                    : "setYRange(0,47) 后值域应为钉死精确 {0,47}, got "
                      + java.util.Arrays.toString(dm14);
            BufferedImage img14 = render(lr14);
            Rectangle plot14 = lr14.lastPlotRect();
            CategoryScale cs14 = new CategoryScale(2);
            int px14 = (int) (plot14.x + cs14.bandCenter(1) * plot14.width);
            assert hasColorNear(img14, px14, plot14.y + 2, colorOf(lr14, 0), 3)
                    : "钉死域 [0,47] 比例尺应精确（值 47 数据点贴顶, tick 不复对 nice）";
            // IAE：min≥max 与非有限值
            int iae14 = 0;
            try { lr14.setXRange(3, 3); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iae14++;
            }
            try { lr14.setXRange(9, 2); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iae14++;
            }
            try { lr14.setYRange(0, Double.NaN); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iae14++;
            }
            try { lr14.setXRange(Double.NEGATIVE_INFINITY, 2); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iae14++;
            }
            assert iae14 == 4 : "setXRange/setYRange min≥max/非有限值应 IAE×4, got " + iae14;

            // setXRange 钉死域 × dataZoom 分数基准（12 类目单调数据，复用 ⑤d 口径）
            ChartData d14b = new ChartData(java.util.Arrays.asList(
                    "1月", "2月", "3月", "4月", "5月", "6月",
                    "7月", "8月", "9月", "10月", "11月", "12月"));
            double[] v14 = new double[12];
            for (int i = 0; i < 12; i++) v14[i] = 10d * (i + 1);
            d14b.addSeries(new Series("M", v14));
            AstLineChart lx14 = new AstLineChart(d14b);
            lx14.setSize(480, 320);
            lx14.setXRange(2, 8); // 钉死域 = 类目 [2,8)
            assert lx14.zoomStartIndex(12) == 2 && lx14.zoomEndIndex(12) == 8
                    : "钉死域应即默认窗口 [2,8), got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            BufferedImage img14b = render(lx14);
            Rectangle plot14b = lx14.lastPlotRect();
            CategoryScale cs12b = new CategoryScale(12);
            double[] dm14b = lx14.domainForTest();
            org.swelement.chart.LinearScale vs14b = tickAlignedScale(dm14b[0], dm14b[1]);
            int outX14 = (int) (plot14b.x + cs12b.bandCenter(1) * plot14b.width);
            int inX14 = (int) (plot14b.x + cs12b.bandCenter(5) * plot14b.width);
            int outY14 = lx14.plotYForTest(vs14b, plot14b, 20d);
            int inY14 = lx14.plotYForTest(vs14b, plot14b, 60d);
            assert !hasColorNear(img14b, outX14, outY14, colorOf(lx14, 0), 6)
                    : "钉死域外 cat1 不应有折线";
            assert hasColorNear(img14b, inX14, inY14, colorOf(lx14, 0), 6)
                    : "钉死域内 cat5 应有折线";
            // 先设范围后开 zoom：语义自洽（默认全窗 → 窗口仍在钉死域内）
            lx14.setZoomEnabled(true);
            assert lx14.zoomStartIndex(12) == 2 && lx14.zoomEndIndex(12) == 8
                    : "开 zoom（默认全窗）后窗口应仍为钉死域 [2,8)";
            // zoom 分数相对钉死域：[0.25,0.75]×钉死域宽 6 → [2+1, 2+5) = [3,7)（非全量 [3,9)）
            lx14.getZoom().setRange(0.25, 0.75);
            assert lx14.zoomStartIndex(12) == 3 && lx14.zoomEndIndex(12) == 7
                    : "zoom 分数应相对钉死域：0.25/0.75×[2,8) → [3,7), got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            // 关闭 zoom 不清窗口（:686 既有 × 钉死域组合）：模型保持、显示回钉死域基准窗
            lx14.setZoomEnabled(false);
            assert lx14.getZoom().getStart() == 0.25 && lx14.getZoom().getEnd() == 0.75
                    : "关闭 zoom 不清窗口状态（模型独立）";
            assert lx14.zoomStartIndex(12) == 2 && lx14.zoomEndIndex(12) == 8
                    : "关闭后显示应回钉死域基准窗 [2,8)";
            lx14.setZoomEnabled(true);
            assert lx14.zoomStartIndex(12) == 3 && lx14.zoomEndIndex(12) == 7
                    : "重新开启后窗口应恢复钉死域内 [3,7)";
            // 交互钉（dispatchEvent 直派 zoomBand MOUSE 序列，W12 先例）：窗拖 +25% 带宽
            // → 窗口平移且恒在钉死域内
            render(lx14); // band 矩形 paint 后有效
            Rectangle band14 = lx14.zoomBandRect();
            long stamp14 = System.currentTimeMillis();
            int mods14 = MouseEvent.BUTTON1_DOWN_MASK;
            int winMid14 = band14.x + (int) Math.round(
                    (lx14.getZoom().getStart() + lx14.getZoom().getEnd()) / 2 * band14.width);
            int midY14 = band14.y + band14.height / 2;
            lx14.dispatchEvent(new MouseEvent(lx14, MouseEvent.MOUSE_PRESSED,
                    stamp14, mods14, winMid14, midY14, 1, false));
            lx14.dispatchEvent(new MouseEvent(lx14, MouseEvent.MOUSE_DRAGGED,
                    stamp14, mods14, winMid14 + band14.width / 4, midY14, 1, false));
            lx14.dispatchEvent(new MouseEvent(lx14, MouseEvent.MOUSE_RELEASED,
                    stamp14, mods14, winMid14 + band14.width / 4, midY14, 1, false));
            assert lx14.zoomStartIndex(12) >= 2 && lx14.zoomEndIndex(12) <= 8
                    : "zoom 带拖拽后窗口应恒在钉死域 [2,8) 内, got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            // 钉死域越界钳制：上限超过类目数钳到全量（窗口 reset 回全窗后按钉死域取整窗）
            lx14.getZoom().reset();
            lx14.setXRange(4, 99);
            assert lx14.zoomStartIndex(12) == 4 && lx14.zoomEndIndex(12) == 12
                    : "钉死域上限应钳到类目数 [4,12), got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            // 完全越界（W16-T1 评审修复钉）：min ≥ 类目数 → 空窗 [12,12)，渲染不抛。
            // 修复前 zoomEndIndex 禁用分支 max(a+1,b)=13 > totalCount → paintXLabels
            // subList(12,13) 绘制线程 IndexOutOfBoundsException、组件停摆（Bar/Scatter
            // 同输入优雅不抛——家族一致性缺口）
            lx14.setXRange(15, 99);
            render(lx14); // 修复前此处绘制线程 IOOBE
            assert lx14.zoomStartIndex(12) == 12 && lx14.zoomEndIndex(12) == 12
                    : "完全越界钉死域应钳为空窗 [12,12), got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            // zoom 激活退化路径（w≤0 分支）同钳：非默认窗 × 完全越界 → 空窗渲染不抛
            lx14.getZoom().setRange(0.25, 0.75);
            render(lx14);
            assert lx14.zoomStartIndex(12) == 12 && lx14.zoomEndIndex(12) == 12
                    : "完全越界 × zoom 激活退化应钳为空窗 [12,12), got ["
                      + lx14.zoomStartIndex(12) + "," + lx14.zoomEndIndex(12) + ")";
            lx14.setZoomEnabled(false);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // 批二（2026-11-05）：setSeriesVisible / isSeriesVisible（基类门面）
        {
            org.swelement.chart.ChartData d2 = new org.swelement.chart.ChartData(
                    java.util.Arrays.asList("a", "b", "c"));
            d2.addSeries(new org.swelement.chart.Series("S1",
                    new double[]{1, 2, 3}));
            d2.addSeries(new org.swelement.chart.Series("S2",
                    new double[]{3, 2, 1}));
            AstLineChart c2 = new AstLineChart(d2);
            assert c2.isSeriesVisible(0) && c2.isSeriesVisible(1) : "默认全可见";
            c2.setSeriesVisible(1, false);
            assert !c2.isSeriesVisible(1) && c2.isSeriesVisible(0) : "隐藏 S2 生效";
            assert c2.visibleSeries().size() == 1 && "S1".equals(c2.visibleSeries().get(0).getName())
                    : "可见系列过滤应剩 S1";
            c2.setSeriesVisible(1, true);
            assert c2.isSeriesVisible(1) : "恢复可见";
            boolean svT = false;
            try { c2.setSeriesVisible(9, false); } catch (IllegalArgumentException e) { svT = true; }
            assert svT : "系列序越界应 IAE";
            AstLineChart empty = new AstLineChart();
            svT = false;
            try { empty.isSeriesVisible(0); } catch (IllegalArgumentException e) { svT = true; }
            assert svT : "无数据应 IAE";
        }
                // 批三：appendData 门面 + setTooltipFormatter 行替换
        {
            org.swelement.chart.ChartData fd = new org.swelement.chart.ChartData(
                    java.util.Arrays.asList("t0"));
            fd.addSeries(new org.swelement.chart.Series("S1", new double[]{1.0}));
            AstLineChart fc = new AstLineChart(fd);
            fc.appendData("t1", 2.5);
            assert fd.getCategories().size() == 2 && "t1".equals(fd.getCategories().get(1))
                    : "appendData 类目入列";
            assert fd.getSeries().get(0).getValues().size() == 2
                    && fd.getSeries().get(0).getValues().get(1) == 2.5 : "系列值追加";
            boolean apT = false;
            try { fc.appendData("t2"); } catch (IllegalArgumentException e) { apT = true; }
            assert apT : "值数不符 IAE";
            // formatter：effectiveTipRows 经包内 formatter() 单元验证
            fc.setTooltipFormatter(new java.util.function.Function<HoverInfo, java.util.List<TipRow>>() {
                public java.util.List<TipRow> apply(HoverInfo h) {
                    java.util.List<TipRow> rows = new ArrayList<TipRow>();
                    rows.add(new TipRow(java.awt.Color.BLACK, "custom", "9"));
                    return rows;
                }
            });
            HoverInfo probe = new HoverInfo(0, 0, "", java.util.Arrays.<TipRow>asList(
                    new TipRow(java.awt.Color.RED, "orig", "1")));
            java.util.List<TipRow> eff = fc.effectiveTipRows(probe);
            assert eff.size() == 1 && "custom".equals(eff.get(0).name) : "formatter 行替换";
            fc.setTooltipFormatter(null);
            assert fc.effectiveTipRows(probe).get(0).name.equals("orig") : "清除回落默认";
        }

System.out.println("AstLineChart self-check OK");
    }

    /**
     * 双轴样例（selfCheck ⑪）：产量（主轴 0..1000 量纲，含 0——主域与全量域一致，
     * 左轴刻度带在开关副轴间不变）+ 良率%（副轴 0..100，对齐刻度后 50 恰为中点）。
     */
    private ChartData dualSample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月", "四月"));
        d.addSeries(new Series("产量", 0d, 1000d, 600d, 400d));
        d.addSeries(new Series("良率", 0d, 100d, 50d, 80d));
        return d;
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

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        d.addSeries(new Series("销量A", 120d, 200d, 150d));
        d.addSeries(new Series("销量B", 90d, 130d, 110d));
        return d;
    }

    /** 自检辅助：系列生效色（覆盖色 > 色板按绝对系列序，与绘制同源）。 */
    private static Color colorOf(AstLineChart line, int seriesIdx) {
        Series s = line.getChartData().getSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : line.palette().seriesColor(seriesIdx);
    }

    /** 自检辅助：当前值域（与绘制同源，复刻基类 plotY 公式所需）。 */
    double[] domainForTest() { return domain(); }

    /** 自检辅助：基类 plotY 公式（值 → 绘图区像素 y）。 */
    int plotYForTest(LinearScale vs, Rectangle plot, double v) {
        return plotY(vs, plot, v);
    }

    /** (x,y) 半径 r 邻域内是否存在系列色像素（细线/小标记的探针，逐点采会漏）。 */
    private boolean hasColorNear(BufferedImage img, int x, int y, Color c, int r) {
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                if (colorNear(img, x + dx, y + dy, c)) return true;
            }
        }
        return false;
    }

    /** 两幅渲染在 (x,y) 半径 r 邻域内的差异像素数（RGBA 任一通道不同即计）。
     *  用于「此状态必须改变渲染」类断言（hover 标记/平滑开关），比探色更能识破
     *  空通过——被探颜色可能被折线等既有元素预先满足。 */
    private static int countChangedNear(BufferedImage a, BufferedImage b, int x, int y, int r) {
        int n = 0;
        for (int dy = -r; dy <= r; dy++) {
            int yy = y + dy;
            if (yy < 0 || yy >= a.getHeight() || yy >= b.getHeight()) continue;
            for (int dx = -r; dx <= r; dx++) {
                int xx = x + dx;
                if (xx < 0 || xx >= a.getWidth() || xx >= b.getWidth()) continue;
                if (a.getRGB(xx, yy) != b.getRGB(xx, yy)) n++;
            }
        }
        return n;
    }

    /** 统计绘图区内带 alpha 的系列色染色像素（面积填充）。组件非透明、离屏底为
     *  透明：填充内像素 alpha≈0.15×255=38、RGB=系列色，不依赖背景合成，确定性。 */
    private int countAreaTint(BufferedImage img, Color c, Rectangle plot) {
        int n = 0;
        int x0 = Math.max(0, plot.x), x1 = Math.min(img.getWidth(), plot.x + plot.width);
        int y0 = Math.max(0, plot.y), y1 = Math.min(img.getHeight(), plot.y + plot.height);
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (isTintPixel(img, x, y, c)) n++;
            }
        }
        return n;
    }

    /** 单像素是否为面积填充染色：alpha 落 0.15 带（20~70）且 RGB 接近系列色——
     *  不透明线/网格/文字（alpha 255）与透明底（alpha 0）均被排除。 */
    private boolean isTintPixel(BufferedImage img, int x, int y, Color c) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        int a = (px >>> 24) & 0xFF;
        if (a < 20 || a > 70) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                && Math.abs(b - c.getBlue()) <= 30;
    }

    /** 在 x 列 [yFrom,yTo]（向上扫描）内是否存在面积填充染色像素。 */
    private boolean scanTintDown(BufferedImage img, int x, int yFrom, int yTo, Color c) {
        for (int y = yFrom; y >= yTo; y--) {
            if (isTintPixel(img, x, y, c)) return true;
        }
        return false;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c) {
        return colorNear(img, x, y, c, 30);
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
                if (colorNear(img, x, y, c)) n++;
        return n;
    }

    private static BufferedImage render(AstChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：参考线墨迹计数——基线（无参考线）与加线渲染逐像素对比中
     *  「新增且红主导（R − max(G,B) ≥ 30）」的像素数。1px 虚线经基类 createGraphics
     *  的 AA+STROKE_PURE 离屏栅格化为两行 ~75% 覆盖（alpha≈191、RGB 掺 AA 偏移），
     *  countColor 的 alpha≥200 门对 1px 线恒空；基线对比 + 红主导判定对 AA 不敏感，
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

    /** 自检专用：派发 press→drag→release 事件序列（brush 拖拽交互测试）。 */
    private static void dragBrush(AstLineChart c, long stamp, int mods,
                                  int x1, int y1, int x2, int y2) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, stamp, mods, x1, y1, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, stamp, mods, x2, y2, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, stamp, mods, x2, y2, 1, false));
    }

    /**
     * ⑬ 自检辅助：在 [y0,y1) 行带内按列扫描墨迹（alpha ≥ 128，与主题无关），相邻列
     * 间隙 ≤ 5px 的合并为一个竖簇（AA 碎片与字形内小间隙——冒号/点号侧距可达 4~5px
     * ——同簇；标签间墨迹间隙 ≥ 最小间隙 8px − AA 2px = 6px，恒不误并），返回升序
     * 簇列表 {x0, x1}。x 扫描限 plot 横向范围 ±2px。
     * <p>阈值由 200 降到 128（2026-12-07）：冒号、点号所在列的最大 alpha 在 JDK 8u311 是
     * 208~229，在 8u514 是 182~207，200 恰好夹在中间——后者把这几列判成空白，标签被从
     * 冒号处拆成两簇（抽稀用例得到 7 簇，期望 4）。阈值 ≤ 160 时两种 JDK 的簇划分完全
     * 一致：字形内间隙 ≤ 4px，标签间 12~14px，与下面的合并规则两边都留有余量。
     */
    private static List<int[]> xLabelInkClusters(BufferedImage img, Rectangle plot, int y0, int y1) {
        List<int[]> clusters = new ArrayList<int[]>();
        int xStart = Math.max(0, plot.x - 2);
        int xEnd = Math.min(img.getWidth(), plot.x + plot.width + 2);
        int yStart = Math.max(0, y0), yEnd = Math.min(img.getHeight(), y1);
        int[] cur = null;
        int blankRun = 0;
        for (int x = xStart; x < xEnd; x++) {
            boolean ink = false;
            for (int y = yStart; y < yEnd && !ink; y++) {
                ink = ((img.getRGB(x, y) >>> 24) & 0xFF) >= 128;
            }
            if (ink) {
                if (cur == null || blankRun > 5) {
                    cur = new int[]{x, x};
                    clusters.add(cur);
                } else {
                    cur[1] = x;
                }
                blankRun = 0;
            } else if (cur != null) {
                blankRun++;
            }
        }
        return clusters;
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstLineChart().selfCheck(); }
}
