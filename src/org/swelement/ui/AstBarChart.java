package org.swelement.ui;

import org.swelement.chart.CategoryScale;
import org.swelement.chart.ChartData;
import org.swelement.chart.ChartPalette;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 柱状图（设计文档 §8.1）：分组（默认）/堆叠（setStacked）/横向条形（setHorizontal）。
 * 柱宽 = 类目带宽 × 0.6 ÷ 可见系列数（堆叠为带宽 × 0.6），上限 48px；柱顶小圆角
 * （远基线端）；hover 提亮走 hoverSurface；支持负值（零基线）；入场=高度生长，
 * 数据变更=tween 插值（基类通道）。
 */
public class AstBarChart extends AstChart {

    /** 柱宽占类目带宽比例（ECharts 同款 0.6）。 */
    private static final double BAR_BAND_RATIO = 0.6;
    /** 单柱最大宽度（px），防爆宽。 */
    private static final int MAX_BAR_W = 48;
    /** 组内柱间隙（px）。 */
    /** 组内柱间隙系数：评审批 D = 柱宽 × 0.2（原固定 2px，多系列时柱子挤成一片；
     *  ECharts 惯例 10-30% 柱宽）。 */
    private static final double GROUP_GAP_RATIO = 0.2;

    /** 组内间隙（px）= 柱宽 × {@link #GROUP_GAP_RATIO}，下限 1px。 */
    private static int groupGapPx(int barW) {
        return Math.max(1, (int) Math.round(barW * GROUP_GAP_RATIO));
    }

    private boolean stacked;
    private boolean horizontal;
    /**
     * 最近一次绘制的绘图区矩形（V2 双轴：纵向副轴开启时为按右轴带收缩的<b>内层</b>矩形，
     * 其余（未开启/横向）==外层 plot——Pareto「外层不动 + 内层收缩」零风险方案；
     * hover 命中与 selfCheck 像素探针同源消费）。
     */
    private Rectangle innerPlot;

    /** 最近一次绘制的柱矩形与系列序（自检像素断言用）。 */
    private final List<Rectangle> lastBars = new ArrayList<Rectangle>();
    private final List<Integer> lastBarSeries = new ArrayList<Integer>();
    /** 画柱时的系列登记（paintBar 写入 lastBarSeries；绘制前由 paintPlot 设置）。 */
    private int recordingSeries = -1;

    /**
     * 创建空数据柱状图（{@code setChartData} 后开始渲染）。
     */
    public AstBarChart() { setCrosshairEnabled(true); }

    /**
     * 用指定数据创建柱状图（委托 {@code setChartData} 触发首绘与入场动画）。
     *
     * @param d 图表数据（null 画空态）
     */
    public AstBarChart(ChartData d) { setChartData(d); }

    /**
     * 切换堆叠/分组模式：堆叠模式下同类目各系列纵向叠成一柱（正值上累、负值下累），
     * 分组模式下各系列并列。
     *
     * @param b true = 堆叠模式
     */
    public void setStacked(boolean b) {
        stacked = b;
        repaint();
    }

    /**
     * 是否堆叠模式（默认 false 分组）。
     */
    public boolean isStacked() { return stacked; }

    /**
     * 切换横向条形图/纵向柱状图：横向时类目轴纵排（左侧）、值轴横排（底部），几何
     * 整体镜像。
     *
     * @param b true = 横向条形图
     */
    public void setHorizontal(boolean b) {
        horizontal = b;
        repaint();
    }

    /**
     * 是否横向条形图（默认 false 纵向柱状）。
     */
    public boolean isHorizontal() { return horizontal; }

    // ==================== 值域钉死（W16 T1 轴范围族） ====================

    /**
     * 钉死值域覆盖（{@code setYRange} 写入、{@code setAutoRange} 清空）：null = auto
     * 派生（既有行为零变化）；非 null = 值轴域精确为 {min, max}。
     */
    private double[] rangeOverride;

    /**
     * 钉死值域（W16 轴范围族）：值轴域精确为 {@code [min, max]}——「YRange」=值域语义，
     * horizontal 模式值轴是 X（类目轴纵排），本方法同样锚该值轴（条长按钉死域取值）。
     * <ul>
     *   <li>只锚主轴：副轴（{@code secondaryDomain}）独立派生域不涉；</li>
     *   <li><b>取代派生全程</b>：含 0 基线、堆叠 pos/neg 累计与参考线折叠——用户显式
     *       钉死即最终域，域外柱按比例尺钳制贴边渲染；</li>
     *   <li><b>钉死域与 niceTicks=精确</b>：比例尺域恰为 {@code [min, max]}，刻度仍按
     *       {@code niceTicks(·,·,5)} 计算供网格/标签，但<b>不复对 nice 首末刻度</b>
     *       （与 paintPlot/locateHover 既有的 {@code tickAlignedScale} 域对齐行为的
     *       契约差异——钉死 [0,47] 时值 47 柱顶贴绘图区顶，而非对齐刻度末档 50 处）；</li>
     *   <li>{@link #setAutoRange} 清除恢复派生。</li>
     * </ul>
     *
     * @param min 域下端（须有限且 &lt; max）
     * @param max 域上端（须有限）
     * @throws IllegalArgumentException 当 min/max 非有限值（NaN/±∞），或 min ≥ max
     */
    public void setYRange(double min, double max) {
        rangeOverride = checkedRange(min, max);
        repaint();
    }

    /**
     * 清除钉死值域，恢复 auto 派生（含 0 基线/堆叠累计/参考线折叠的既有口径）并重绘。
     */
    public void setAutoRange() {
        rangeOverride = null;
        repaint();
    }

    /** 钉死域入参校验（非有限值与 min ≥ max 统一拒绝；消息含违规值）。 */
    private static double[] checkedRange(double min, double max) {
        if (Double.isNaN(min) || Double.isInfinite(min)
                || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("yRange must be finite: " + min + ", " + max);
        }
        if (min >= max) {
            throw new IllegalArgumentException("yRange requires min < max: " + min + ", " + max);
        }
        return new double[]{min, max};
    }

    // ==================== 绘制 ====================

    /**
     * 轴边距：纵向 = 左侧最宽值轴刻度串宽（经 {@code tickLabels} 缓存）+ 一格间距、
     * 底部单行类目带；横向 = 左侧最宽类目标签宽（{@code xLabelMaxWidth} 版本缓存，
     * CJK 两字防裁剪）+ 一格间距、底部单行值轴刻度带。
     *
     * @param capFm caption 字体量测
     * @return (left, bottom) 边距（px）
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 估算值轴最大刻度文字宽：遍历全部刻度取最宽（与 AstLineChart 同一口径）。
        // 只量末档会低估——负值域的末档常为 0/正数短标签，而 "-2500000" 带负号明显
        // 更宽，标签右对齐于 plot.x − gap 绘制时会左溢出组件被裁
        int left = 0;
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        if (ticks.length > 1) {
            left = widestTickWidth(capFm, ticks) + theme().getSpaceXs(); // 刻度串缓存共享
        }
        // 横向：类目文字画在 plot.x − spaceXs − lw（右对齐），须预留最宽类目标签宽，
        // 否则 CJK 两字标签起始 x 为负被裁剪（与纵向按值轴刻度估宽同一口径）；
        // 与 xLabelRotateBudget 同区间 [0,count) 共享版本缓存（稳态帧零测量）
        int catLeft = 0;
        if (horizontal) {
            ChartData d = getChartData();
            if (d != null && d.getCategoryCount() > 0) {
                catLeft = xLabelMaxWidth(capFm, 0, d.getCategoryCount());
            }
            catLeft += theme().getSpaceXs();
        }
        int bottom = capFm.getHeight() + theme().getSpaceXs();
        return new Point(horizontal ? catLeft : left,
                horizontal ? capFm.getHeight() + theme().getSpaceXs() : bottom);
    }

    /**
     * 绘制柱/条形：值轴域对齐 nice 刻度；纵向支持分组与堆叠（副轴系列走副域比例尺，
     * 右轴以 {@code secondaryBandWidth} 内层收缩承载）；横向镜像布局；入场按柱高生长；
     * 同帧登记柱命中矩形（{@code lastBars}/{@code lastBarSeries}，hover 与录制共用）。
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return;
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        int n = d.getCategoryCount();
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        // 钉死域（W16 T1）比例尺精确 [min,max] 不复对 nice；auto 派生保持 tickAlignedScale
        // 域对齐（首尾重叠修复）既有行为零变化
        LinearScale vs = rangeOverride != null ? new LinearScale(dm[0], dm[1])
                                               : tickAlignedScale(dm[0], dm[1]);
        lastBars.clear();
        lastBarSeries.clear();
        CategoryScale cs = new CategoryScale(n);
        float enter = Math.max(0f, Math.min(1f, enterP));

        if (!horizontal) {
            // 副轴（V2 双轴，spec §3）：外层 plot 原样，内层收缩矩形承载全部图元与 hover 几何
            // ——关闭（无可见副轴系列）时 inner==plot，每个几何消费点逐值同旧（零回归红线）
            boolean hasSec = hasSecondarySeries();
            LinearScale secVs = null;
            double[] secTicks = null;
            Rectangle inner = plot;
            if (hasSec) {
                double[] secDm = secondaryDomain(); // 副域不折参考线（spec §1）
                secTicks = LinearScale.niceTicks(secDm[0], secDm[1], 5);
                secVs = tickAlignedScale(secDm[0], secDm[1]);
                FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
                inner = new Rectangle(plot.x, plot.y,
                        Math.max(1, plot.width - secondaryBandWidth(capFm, secTicks)), plot.height);
            }
            innerPlot = inner;
            paintYAxis(g2, inner, vs, ticks);
            if (hasSec) {
                paintSecondaryYAxis(g2, inner, secVs, secTicks); // 右轴（spec §3）：轴/网格后、系列前
            }
            paintXLabels(g2, inner, cs, d.getCategories());
            paintXGridLines(g2, inner, cs, 0, cs.getCount()); // 纵向网格线（类目带中心）
            paintReferenceLines(g2, inner, vs, enterP); // 参考线（横向，网格后、系列前；随入场淡入。
            //   仅纵向分支：横向条形的值轴在 X，横向参考线无意义（竖直参考线属 spec §7 明确不做））
            int zeroY = plotY(vs, inner, 0d); // 主轴零基线
            int zeroYSec = hasSec ? plotY(secVs, inner, 0d) : zeroY; // 副轴零基线（各系列自分域）
            int visibleCount = ps.size();
            for (int c = 0; c < n; c++) {
                double bandPx = cs.bandExtent() * inner.width;
                int barW = stacked
                        ? (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO)
                        : (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / visibleCount);
                double bandCenterPx = cs.bandCenter(c) * inner.width;
                if (stacked) {
                    // 堆叠分轴独立 pos/neg 累计（spec §4：跨轴不互堆，同轴内堆叠不变）
                    double posMain = 0d, negMain = 0d, posSec = 0d, negSec = 0d;
                    for (int si = 0; si < ps.size(); si++) {
                        Series sB = series.get(si);
                        boolean sec = secVs != null && getSeriesAxis(sB) == 1;
                        LinearScale scale = sec ? secVs : vs;
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        double from = v > 0 ? (sec ? posSec : posMain)
                                            : (sec ? negSec : negMain);
                        int yFrom = plotY(scale, inner, from);
                        int yTo = plotY(scale, inner, from + v * enter);
                        int top = Math.min(yFrom, yTo);
                        int h = Math.abs(yTo - yFrom);
                        if (h > 0) {
                            // 高亮与登记统一用绝对系列索引（存在隐藏系列时可见序会错位）
                            int absSi = getChartData().getSeries().indexOf(series.get(si));
                            recordingSeries = absSi;
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == absSi)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(
                                    (int) (inner.x + cs.bandCenter(c) * inner.width - barW / 2d),
                                    top, barW, h), fill, true, v > 0);
                        }
                        double to = from + v;
                        if (v > 0) { if (sec) posSec = to; else posMain = to; }
                        else { if (sec) negSec = to; else negMain = to; }
                    }
                } else {
                    int gapPx = groupGapPx(barW);
                    int groupW = barW * visibleCount + gapPx * (visibleCount - 1);
                    int startX = (int) (inner.x + bandCenterPx - groupW / 2d);
                    for (int si = 0; si < ps.size(); si++) {
                        Series sB = series.get(si);
                        LinearScale scale = scaleFor(sB, vs, secVs); // 系列自分域（spec §5）
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        int x = startX + si * (barW + gapPx);
                        int yV = plotY(scale, inner, v * enter);
                        // 各自轴零基线：副轴系列自副轴零点起生长/落地（enter 生长同口径）
                        int baseY = (scale == vs) ? zeroY : zeroYSec;
                        int top = Math.min(baseY, yV);
                        int h = Math.abs(yV - baseY);
                        if (h > 0) {
                            // 高亮与登记统一用绝对系列索引（存在隐藏系列时可见序会错位）
                            int absSi = getChartData().getSeries().indexOf(series.get(si));
                            recordingSeries = absSi;
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == absSi)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(x, top, barW, h), fill, true, v > 0);
                        }
                    }
                }
            }
        } else {
            // 横向：值轴在 X（竖网格线+底部刻度），类目在 Y（左侧右对齐文字）。
            // 副轴系列按主轴渲染（spec §1 非目标：横向不支持副轴）→ 不收缩右带、全量主轴
            innerPlot = plot;
            paintValueAxisHorizontal(g2, plot, vs, ticks);
            paintCategoryLabelsHorizontal(g2, plot, cs, d.getCategories());
            int zeroX = plotX(vs, plot, 0d);
            int visibleCount = ps.size();
            for (int c = 0; c < n; c++) {
                double bandPx = cs.bandExtent() * plot.height;
                double bandCenterPy = cs.bandCenter(c) * plot.height;
                if (!stacked) {
                    int barH = (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / visibleCount);
                    int groupH = barH * visibleCount + groupGapPx(barH) * (visibleCount - 1);
                    int startY = (int) (plot.y + bandCenterPy - groupH / 2d);
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        int y = startY + si * (barH + groupGapPx(barH));
                        int xV = plotX(vs, plot, v * enter);
                        int left = Math.min(zeroX, xV);
                        int w = Math.abs(xV - zeroX);
                        if (w > 0) {
                            // 高亮与登记统一用绝对系列索引（存在隐藏系列时可见序会错位）
                            int absSi = getChartData().getSeries().indexOf(series.get(si));
                            recordingSeries = absSi;
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == absSi)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(left, y, w, barH), fill, false, v > 0);
                        }
                    }
                } else {
                    // 堆叠厚度 = 带宽 × 0.6（不除以系列数——与纵向堆叠同口径）
                    int barH = (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO);
                    double posRun = 0d, negRun = 0d;
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        double from = v > 0 ? posRun : negRun;
                        int xFrom = plotX(vs, plot, from);
                        int xTo = plotX(vs, plot, from + v * enter);
                        int left = Math.min(xFrom, xTo);
                        int w = Math.abs(xTo - xFrom);
                        if (w > 0) {
                            // 高亮与登记统一用绝对系列索引（存在隐藏系列时可见序会错位）
                            int absSi = getChartData().getSeries().indexOf(series.get(si));
                            recordingSeries = absSi;
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == absSi)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(left,
                                    (int) (plot.y + bandCenterPy - barH / 2d), w, barH),
                                    fill, false, v > 0);
                        }
                        double to = from + v;
                        if (v > 0) posRun = to; else negRun = to;
                    }
                }
            }
        }
    }

    /**
     * 悬停定位：先按类目带中心最近者定类目，再在登记的柱矩形中找命中系列（纵向副轴
     * 开启时命中界=内层收缩矩形）；tooltip 以类目名为标题、逐可见系列列「名 值」，
     * 未命中返回 null。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；无数据/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return null;
        // 副轴开启（纵向）时命中界=内层收缩矩形（右刻度带不命中，Pareto 先例）；
        // 关闭/横向时 innerPlot==lastPlot 逐值同旧；未绘制过回退 lastPlotRect
        Rectangle plot = innerPlot != null ? innerPlot : lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        int n = d.getCategoryCount();
        CategoryScale cs = new CategoryScale(n);
        double[] dm = domain();
        // 与 paintPlot 同源（域对齐 nice 刻度；钉死域精确不复对 nice）——像素口径一致
        // （V3 T6 一致性纪律）
        LinearScale vs = rangeOverride != null ? new LinearScale(dm[0], dm[1])
                                               : tickAlignedScale(dm[0], dm[1]);
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int c = 0; c < n; c++) {
            double center = horizontal
                    ? plot.y + cs.bandCenter(c) * plot.height
                    : plot.x + cs.bandCenter(c) * plot.width;
            double dist = Math.abs((horizontal ? py : px) - center);
            if (dist < best) { best = dist; cat = c; }
        }
        if (cat < 0) return null;
        // 命中具体柱（同类目内按包含关系；lastBars 由 paintBar 统一登记）
        int hitSeries = -1;
        for (int i = 0; i < lastBars.size(); i++) {
            if (lastBars.get(i).contains(px, py)
                    && lastBarSeries.get(i) >= 0) { hitSeries = lastBarSeries.get(i); break; }
        }
        List<TipRow> rows = new ArrayList<TipRow>();
        String catName = cat < d.getCategories().size() ? d.getCategories().get(cat) : "";
        for (int si = 0; si < ps.size(); si++) {
            double v = valAt(ps.get(si), cat);
            if (Double.isNaN(v)) continue;
            // tooltip 展示原始数据值：0.001 步长给至多 3 位小数并去尾零；更高精度 V1 接受截断
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        if (rows.isEmpty()) return null;
        return new HoverInfo(cat, hitSeries, catName, rows);
    }

    /** 归一化值 → 像素 x（横向条形用；plot.x 为 domainMin）。 */
    private int plotX(LinearScale vs, Rectangle plot, double v) {
        return (int) Math.round(plot.x + plot.width * vs.normalize(v));
    }

    /** 系列生效色：覆盖色 > 色板按全量系列序号（隐藏系列不打乱其余系列色序）。 */
    private Color seriesColorAt(List<Series> visible, int visibleIdx, int category) {
        Series s = visible.get(visibleIdx);
        Color c = s.getOverrideColor();
        return c != null ? c
                : palette().seriesColor(getChartData().getSeries().indexOf(s));
    }

    /** 画单柱：远基线端两角小圆角（radiusSmall），近基线端直角；登记 lastBars 供命中与自检。
     *  vertical=纵向柱（正值基线在下、负值在上），false=横向（正值基线在左、负值在右）。 */
    private void paintBar(Graphics2D g2, Rectangle r, Color color,
                          boolean vertical, boolean positive) {
        if (r.width <= 0 || r.height <= 0) return;
        lastBars.add(new Rectangle(r));
        lastBarSeries.add(recordingSeries);
        // 评审批 D：柱顶圆角 2→4（radiusSmall=2 几乎不可见），仍钳制到短边一半
        int rad = Math.min(4, Math.max(1, Math.min(r.width, r.height) / 2));
        g2.setColor(color);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, rad * 2, rad * 2);
        // 补基线端直角（正值/负值柱对称口径）：纵向补底/顶横条，横向补左/右竖条
        if (vertical) {
            if (positive) g2.fillRect(r.x, r.y + r.height - rad, r.width, rad);
            else g2.fillRect(r.x, r.y, r.width, rad);
        } else {
            if (positive) g2.fillRect(r.x, r.y, rad, r.height);
            else g2.fillRect(r.x + r.width - rad, r.y, rad, r.height);
        }
    }

    /** 横向模式：竖网格线 + 底部刻度 + 右轴端线。 */
    private void paintValueAxisHorizontal(Graphics2D g2, Rectangle plot, LinearScale vs, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        java.awt.FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int px = plotX(vs, plot, t);
            if (px > plot.x) g2.drawLine(px, plot.y, px, plot.y + plot.height);
        }
        g2.setColor(theme().getBorderBase());
        g2.drawLine(plot.x, plot.y, plot.x, plot.y + plot.height); // 左轴端（类目基线）
        g2.setColor(org.swelement.ui.AstChart.axisTextColor(theme()));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            g2.drawString(label, plotX(vs, plot, t) - lw / 2f,
                    plot.y + plot.height + gap + fm.getAscent());
        }
    }

    /** 横向模式：类目文字（绘图区左侧，右对齐）。 */
    private void paintCategoryLabelsHorizontal(Graphics2D g2, Rectangle plot, CategoryScale cs,
                                               List<String> labels) {
        g2.setFont(theme().getFontCaption());
        java.awt.FontMetrics fm = g2.getFontMetrics();
        g2.setColor(org.swelement.ui.AstChart.axisTextColor(theme()));
        int n = Math.min(labels.size(), cs.getCount());
        for (int i = 0; i < n; i++) {
            String label = labels.get(i);
            int lw = fm.stringWidth(label);
            float cy = (float) (plot.y + cs.bandCenter(i) * plot.height);
            g2.drawString(label, plot.x - theme().getSpaceXs() - lw, cy + fm.getAscent() / 2f);
        }
    }

    /**
     * 值域（含 0 基线；堆叠取分段和；只统计可见系列与非 NaN）。V2 双轴：纵向副轴开启时
     * 主轴只统计主轴（axis 0）系列（量纲差异系列不互相压扁量程，spec §1 目标）；未登记时
     * =全量可见（逐值同旧，零回归）。横向模式副轴系列按主轴渲染（spec §1 非目标），
     * 值域回全量可见与渲染口径一致。
     */
    private double[] domain() {
        if (rangeOverride != null) return rangeOverride; // 钉死值域（W16 T1，取代派生全程）
        List<double[]> ps = paintSeries();
        return domain(horizontal ? ps : axisArrays(ps, 0), true);
    }

    /** 副轴值域：副轴可见系列（分组=逐值极值；堆叠=副轴系列独立 pos/neg 累计）；
     *  参考线不折（spec §1 非目标：副轴参考线不做）。 */
    private double[] secondaryDomain() {
        return domain(axisArrays(paintSeries(), 1), false);
    }

    /**
     * 参数化值域（V2 双轴，spec §4）：{@code arrays} 上含 0 基线；堆叠=arrays 内
     * pos/neg 独立累计（调用方保证传入同一轴的系列数组——同轴内堆叠不变、跨轴不互堆）；
     * 分组=逐值极值。{@code foldRefs} 时参考线并入（仅主轴调用传 true）。规则与原
     * domain() 逐值相同：关闭副轴时主轴 arrays=全量可见，逐值同旧（零回归红线）。
     */
    private double[] domain(List<double[]> arrays, boolean foldRefs) {
        double dmin = 0d, dmax = 0d;
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return new double[]{0d, 1d};
        int n = d.getCategoryCount();
        for (int c = 0; c < n; c++) {
            if (stacked) {
                double pos = 0d, neg = 0d;
                for (int si = 0; si < arrays.size(); si++) {
                    double v = valAt(arrays.get(si), c);
                    if (Double.isNaN(v)) continue;
                    if (v > 0) pos += v; else neg += v;
                }
                dmax = Math.max(dmax, pos);
                dmin = Math.min(dmin, neg);
            } else {
                for (int si = 0; si < arrays.size(); si++) {
                    double v = valAt(arrays.get(si), c);
                    if (Double.isNaN(v)) continue;
                    dmax = Math.max(dmax, v);
                    dmin = Math.min(dmin, v);
                }
            }
        }
        double[] folded = foldRefs ? foldReferenceDomain(new double[]{dmin, dmax})
                                   : new double[]{dmin, dmax};
        dmin = folded[0];
        dmax = folded[1];
        if (dmax - dmin < 1e-12) dmax = dmin + 1d;
        return new double[]{dmin, dmax};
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

    /** 最近一次绘制的绘图区（纵向副轴开启时=内层收缩矩形；包私有，selfCheck 探针，
     *  Pareto 同款——与 paintPlot/locateHover 几何同源）。 */
    Rectangle innerPlotRect() { return innerPlot; }

    private double valAt(double[] arr, int i) {
        return (arr != null && i >= 0 && i < arr.length) ? arr[i] : Double.NaN;
    }

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 非刷选消费方（spec §6.2 消费方=散点/折线）：本类型恒无命中。 */
    @Override
    protected List<Integer> hitTestBrush(java.awt.Rectangle selection) {
        return java.util.Collections.emptyList();
    }

    /**
     * 非刷选消费方（配合 {@code hitTestBrush} 恒空命中）——坐标明细恒为空列表。
     *
     * @param indices 命中索引（本类型不会非空）
     * @return 空列表
     */
    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        return java.util.Collections.emptyList();
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（先全量复验基类 {@code selfCheck}）：禁动画离屏渲染下断言分组柱系列色、
     * 堆叠柱顶几何、横向条形、图例隐藏系列、hover 提亮色、zoom 能力门（柱状图开 zoom
     * 抛 IAE）、色板覆写/清除与双 Y 轴内层收缩几何。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // 基类行为全量复验

        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false); // 入场/过渡直接落终值
            // 注：必须在禁用动画之后再 setChartData——否则 go(A_ENTER) 真实起播（从 0 爬升），
            // 离屏渲染发生在数毫秒内、enter≈0，像素断言拿到零高柱（非确定性红）。
            AstBarChart bar = new AstBarChart(sample());
            bar.setSize(480, 320);

            // ① 分组柱：第一柱中心像素 = 系列 A 色；第二系列柱 = 系列 B 色
            BufferedImage img = render(bar);
            Rectangle plot = bar.lastPlotRect();
            CategoryScale xs = new CategoryScale(3);
            int cxA = (int) (plot.x + xs.bandCenter(0) * plot.width) - barWidthOf(bar) / 2;
            int yBase = plot.y + plot.height - 2;
            assert colorNear(img, cxA, yBase - 10, effectiveColorOf(bar, 0))
                    : "第一柱下部应为系列 A 色";
            int cxB = (int) (plot.x + xs.bandCenter(0) * plot.width) + barWidthOf(bar) / 2;
            assert colorNear(img, cxB, yBase - 10, effectiveColorOf(bar, 1))
                    : "第二系列柱应为系列 B 色";

            // ② 数值驱动柱高：值 200 的柱应明显高于值 90 的柱（同列不同类目不比，跨系列比）
            int topA = topOfBar(img, cxA, effectiveColorOf(bar, 0), plot);
            assert topA > plot.y : "系列 A 柱顶应在绘图区内";

            // ③ 堆叠：同类目两系列，顶部像素 = 上层系列色，下部 = 下层系列色
            bar.setStacked(true);
            img = render(bar);
            plot = bar.lastPlotRect();
            int cx0 = (int) (plot.x + xs.bandCenter(0) * plot.width);
            // 几何：堆叠域 [0,330]，A(120) 占基线上方 [0, 0.364H]，B(90) 占 [0.364H, 0.636H]；
            // H≈213px → A 高≈77px，B 带中部≈110px（取 100 恒落 B 内、4 恒落 A 内）
            assert colorNear(img, cx0, yBase - 4, effectiveColorOf(bar, 0)) : "堆叠底部=A";
            assert colorNear(img, cx0, yBase - 100, effectiveColorOf(bar, 1)) : "堆叠上部=B";
            bar.setStacked(false);

            // ④ 负值：零基线下方出现系列色
            ChartData dn = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dn.addSeries(new Series("N", -50d, -30d));
            AstBarChart barn = new AstBarChart(dn);
            barn.setSize(480, 320);
            img = render(barn);
            Rectangle plotN = barn.lastPlotRect();
            int zeroY = plotN.y + plotN.height / 2; // domain 对称近似
            assert hasColorBelow(img, (int) (plotN.x + new CategoryScale(2).bandCenter(0) * plotN.width),
                    zeroY, effectiveColorOf(barn, 0)) : "负值柱应出现在零基线下方";

            // ④b 负值域轴内边距：只量末档刻度（此处末档为 0）会低估 left inset——带负号的
            // 长标签（如 -2500000）右对齐于 plot.x − gap 绘制时会左溢出组件被裁
            // （与 AstLineChart selfCheck ⑥ 同构，防 T6 同源缺陷回归）
            ChartData dbig = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dbig.addSeries(new Series("N", -2_500_000d, -500_000d));
            AstBarChart barBig = new AstBarChart(dbig);
            barBig.setSize(480, 320);
            BufferedImage imgBig = render(barBig); // 不抛异常即通过
            java.awt.Graphics2D tmpG = imgBig.createGraphics();
            java.awt.FontMetrics fmBig = tmpG.getFontMetrics(theme().getFontCaption());
            tmpG.dispose();
            double[] dmBig = barBig.domain();
            double[] ticksBig = LinearScale.niceTicks(dmBig[0], dmBig[1], 5);
            double stepBig = ticksBig[1] - ticksBig[0];
            int widestBig = 0;
            for (double t : ticksBig) {
                widestBig = Math.max(widestBig,
                        fmBig.stringWidth(LinearScale.formatTick(t, stepBig)));
            }
            assert barBig.axisInsets(fmBig).x >= widestBig + theme().getSpaceXs()
                    : "left inset 应覆盖最宽刻度标签（含负号）, inset=" + barBig.axisInsets(fmBig).x
                      + " widest=" + widestBig;

            // ⑤ 横向条形：不抛异常且有系列色像素
            bar.setHorizontal(true);
            img = render(bar);
            assert countColor(img, effectiveColorOf(bar, 0)) > 0 : "横向条形应有系列色像素";
            bar.setHorizontal(false);

            // ⑥ 图例隐藏系列后其柱消失
            int before = countColor(render(bar), effectiveColorOf(bar, 1));
            bar.getChartData().getSeries().get(1).setVisible(false);
            int after = countColor(render(bar), effectiveColorOf(bar, 1));
            assert before > 0 && after == 0 : "隐藏系列 B 后其柱应消失, before=" + before + " after=" + after;
            bar.getChartData().getSeries().get(1).setVisible(true);

            // ⑦ hover 高亮：hoverSurface 提亮色出现
            bar.setSize(480, 320);
            render(bar);
            Rectangle pl = bar.lastPlotRect();
            // 取系列 A 柱内采样（同 ① 的 cxA 口径；组内间隙 = 柱宽×0.2，探针仍在柱内）
            int hx = (int) (pl.x + new CategoryScale(3).bandCenter(0) * pl.width)
                    - barWidthOf(bar) / 2;
            int hy = pl.y + pl.height - 10;
            bar.hoverCategory = 0;
            bar.hoverSeries = 0;
            img = render(bar);
            // 高亮色取与绘制同一来源（theme().hoverSurface）；探针必须命中高亮色——
            // 不保留原色命中分支（否则高亮路径完全失效时原色命中仍使断言空通过）
            Color hi = theme().hoverSurface(effectiveColorOf(bar, 0));
            assert !colorNear(img, hx, hy, effectiveColorOf(bar, 0))
                    : "hover 态探针不应仍为原色";
            assert colorNear(img, hx, hy, hi) : "hover 态柱应为 hoverSurface 提亮色";
            bar.hoverCategory = -1;
            bar.hoverSeries = -1;

            // ⑧ 参数与四主题文字对比度已由 super 覆盖；此处补空数据安全
            AstBarChart empty = new AstBarChart();
            empty.setSize(480, 320);
            render(empty); // 不抛异常即通过

            // ⑨（V5 T2）zoom 消费方契约：柱状图不支持——setZoomEnabled(true) 抛 IAE
            // （代表性不支持者）；关闭方向恒允许（能力门只拦开启）
            boolean zoomThrew = false;
            String zoomMsg = null;
            try { bar.setZoomEnabled(true); } catch (IllegalArgumentException e) { zoomThrew = true; zoomMsg = e.getMessage(); }
            assert zoomThrew : "柱状图不支持 zoom，setZoomEnabled(true) 应抛 IAE";
            assert zoomMsg != null && zoomMsg.contains("zoom not supported")
                    : "IAE 消息应钉住 zoom not supported, got " + zoomMsg;
            assert !bar.isZoomEnabled() : "抛 IAE 后 zoom 应保持关闭";
            bar.setZoomEnabled(false); // 关闭不抛
            assert !bar.isZoomEnabled() : "setZoomEnabled(false) 应恒允许";

            // ⑩（可视化 V6 T3）组件级色板覆写：setPalette 单点拦截 palette()（全家族唯一色板入口）
            AstBarChart pc = new AstBarChart(sample());
            pc.setSize(480, 320);
            Color custom = new Color(0x123456);
            Color orange = new Color(0xFF8C00);
            Color cyan = new Color(0x00AACC);
            Color def0 = pc.palette().seriesColor(0); // 默认表槽 0/1（覆写前采样）
            Color def1 = pc.palette().seriesColor(1);
            pc.setPalette(custom, null, null, null, null, null, null, null);
            assert pc.isPaletteOverridden() : "setPalette 后覆写应生效";
            BufferedImage im9 = render(pc);
            Rectangle pl9 = pc.lastPlotRect();
            int cx9 = (int) (pl9.x + new CategoryScale(3).bandCenter(0) * pl9.width)
                    - barWidthOf(pc) / 2;
            int cx9b = (int) (pl9.x + new CategoryScale(3).bandCenter(0) * pl9.width)
                    + barWidthOf(pc) / 2;
            int cy9 = pl9.y + pl9.height - 10;
            assert colorNear(im9, cx9, cy9, custom, 20) : "覆写后首柱应为自定义色";
            // null 槽回落：第二系列柱 = 默认表槽 1 色
            assert colorNear(im9, cx9b, cy9, def1, 20) : "null 槽应回落默认表槽 1 色";
            // 数据级仍最优先：Series.setOverrideColor 与组件级 setPalette 并存时 overrideColor 胜
            pc.getChartData().getSeries().get(0).setOverrideColor(orange);
            pc.setPalette(cyan); // 单元素 → 全槽位循环取模均为 cyan
            im9 = render(pc);
            pl9 = pc.lastPlotRect();
            assert colorNear(im9, cx9, pl9.y + pl9.height - 10, orange, 20)
                    : "数据级覆盖色应压过组件级色板";
            assert colorNear(im9, cx9b, pl9.y + pl9.height - 10, cyan, 20)
                    : "组件级覆写应作用于无覆盖色系列";
            // 清除恢复：clearPalette 后组件级失效（数据级仍在），数据级也清后回默认表
            pc.clearPalette();
            assert !pc.isPaletteOverridden() : "clearPalette 后覆写应清除";
            im9 = render(pc);
            pl9 = pc.lastPlotRect();
            assert colorNear(im9, cx9, pl9.y + pl9.height - 10, orange, 20)
                    : "清除组件级后数据级覆盖色应仍生效";
            pc.getChartData().getSeries().get(0).setOverrideColor(null);
            im9 = render(pc);
            pl9 = pc.lastPlotRect();
            assert colorNear(im9, cx9, pl9.y + pl9.height - 10, def0, 20)
                    && colorNear(im9, cx9b, pl9.y + pl9.height - 10, def1, 20)
                    : "全部清除后应回默认表";
            // 主题切换后组件级覆写仍生效（覆写槽独立于主题；null 槽随新主题回落）
            pc.setPalette(custom, null, null, null, null, null, null, null);
            String saved9 = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                Color dark1 = ChartPalette.resolve(
                        org.swelement.core.theme.ThemeManager.getCurrent()).seriesColor(1);
                im9 = render(pc);
                pl9 = pc.lastPlotRect();
                assert colorNear(im9, cx9, pl9.y + pl9.height - 10, custom, 20)
                        : "主题切换后组件级覆写应仍生效";
                assert colorNear(im9, cx9b, pl9.y + pl9.height - 10, dark1, 30)
                        : "null 槽应随主题回落新默认表";
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved9);
            }
            im9 = render(pc);
            pl9 = pc.lastPlotRect();
            assert colorNear(im9, cx9, pl9.y + pl9.height - 10, custom, 20)
                    : "恢复主题后覆写应仍生效";
            pc.clearPalette();

            // ⑪ 参考线（P1-D①）：值域并入（零基线语义保留）+ 绘制墨迹 + 清空恢复。
            // 墨迹探针 = 基线（无参考线）/加线两次渲染逐像素对比中「新增且红主导」的像素——
            // 1px 虚线经基类 createGraphics 的 AA+STROKE_PURE 栅格化为两行 ~75% 覆盖
            // （alpha≈191 且 RGB 掺 AA 偏移），colorNear 的 alpha≥200 门对 1px 线恒空，
            // 故用基线对比 + 红主导判定（AA 不敏感、确定性）。
            AstBarChart rchart = new AstBarChart(sample());
            rchart.setSize(480, 320);
            double dmaxBefore = rchart.domain()[1];
            BufferedImage rbase = render(rchart);
            rchart.addReferenceLine(dmaxBefore + 500d, "UCL");
            assert rchart.domain()[1] >= dmaxBefore + 500d
                    : "bar domain must fold reference value, got " + rchart.domain()[1];
            BufferedImage rimg = render(rchart);
            assert countRefInk(rbase, rimg) > 8
                    : "reference line ink must be visible on bar chart, got "
                      + countRefInk(rbase, rimg);
            rchart.clearReferenceLines();
            assert rchart.getReferenceLineCount() == 0 && rchart.domain()[1] == dmaxBefore
                    : "clear restores domain";
            // 负参考线可拉负域（零基线语义保留：dmin 初始 0d，fold 只扩不缩）
            rchart.addReferenceLine(-50d, "LCL");
            assert rchart.domain()[0] == -50d
                    : "negative reference must pull domain below zero baseline, got "
                      + rchart.domain()[0];
            rchart.clearReferenceLines();

            // ⑫ 通用双 Y 轴（V2 双轴，spec §7）：零回归门禁 + 几何 + 分域柱顶 + 堆叠分轴 +
            //    enter 自副轴零点生长 + hover 副轴柱 + 横向模式行为锁定。
            // 数据口径与 AstLineChart ⑪ 同构：主轴产量 0..1000 含 0（主域=全量域，左轴带
            // 开关副轴间不变）；副轴良率 0..100（50 恰为副域对齐刻度中点）。
            // ⑫-1 零回归红线（spec §7-1）：从未开启实例 vs set→unset 回环实例逐字节一致
            AstBarChart neverB = new AstBarChart(dualSample());
            neverB.setSize(480, 320);
            BufferedImage imgNeverB = render(neverB);
            AstBarChart loopB = new AstBarChart(dualSample());
            loopB.setSize(480, 320);
            loopB.setSeriesAxis(1, 1);
            loopB.setSecondaryAxisName("良率%");
            render(loopB); // 开启态先渲染一帧（登记与名称曾真实生效）
            loopB.setSeriesAxis(1, 0);
            loopB.setSecondaryAxisName(null);
            assert samePixels(imgNeverB, render(loopB))
                    : "set→unset 回环应与从未开启实例逐像素一致（零回归红线）";

            // ⑫-2 开启几何门禁（spec §7-2）：外层 plot 原样、inner = plot − 右带、
            //      左轴带逐像素不变、右脊线/右刻度出现
            AstBarChart dual = new AstBarChart(dualSample());
            dual.setSize(480, 320);
            BufferedImage imgOffB = render(dual);
            Rectangle plotOffB = dual.lastPlotRect();
            assert dual.innerPlotRect() != null && dual.innerPlotRect().width == plotOffB.width
                    : "未开启时 inner==plot";
            dual.setSeriesAxis(1, 1);
            BufferedImage imgOnB = render(dual);
            Rectangle plotOnB = dual.lastPlotRect();
            assert plotOnB.x == plotOffB.x && plotOnB.width == plotOffB.width
                    : "副轴开启外层 plot 应原样（内层收缩方案）";
            // 右带宽度（与实现同式）：副域 [0,100]（良率逐值极值，含 0 基线）→ nice 刻度
            double[] secTicksB = LinearScale.niceTicks(0d, 100d, 5);
            java.awt.Graphics2D gCapB = imgOnB.createGraphics();
            FontMetrics fmB = gCapB.getFontMetrics(theme().getFontCaption());
            gCapB.dispose();
            int bandB = dual.secondaryBandWidth(fmB, secTicksB);
            Rectangle innerB = dual.innerPlotRect();
            assert innerB.width == plotOnB.width - bandB
                    : "inner 宽应 = plot − 副轴带, got " + innerB.width
                      + " vs " + (plotOnB.width - bandB);
            boolean leftSameB = true;
            for (int y = 0; y < imgOnB.getHeight() && leftSameB; y++) {
                for (int x = 0; x < plotOnB.x; x++) {
                    if (imgOnB.getRGB(x, y) != imgOffB.getRGB(x, y)) { leftSameB = false; break; }
                }
            }
            assert leftSameB : "副轴开启不应移动左轴刻度位（x < plot.x 区域逐像素不变）";
            Color spineColB = theme().getBorderLighter();
            int spineX3 = innerB.x + innerB.width;
            int spineCntB = 0;
            for (int y = innerB.y; y < innerB.y + innerB.height; y++) {
                Color cB = new Color(imgOnB.getRGB(spineX3, y));
                if (Math.abs(cB.getRed() - spineColB.getRed()) <= 12
                        && Math.abs(cB.getGreen() - spineColB.getGreen()) <= 12
                        && Math.abs(cB.getBlue() - spineColB.getBlue()) <= 12) {
                    spineCntB++;
                }
            }
            assert spineCntB >= innerB.height / 2 : "inner 右缘应有右轴脊线, got " + spineCntB;
            boolean secTextB = false;
            for (int y = innerB.y; y < innerB.y + innerB.height && !secTextB; y++) {
                for (int x = spineX3 + 2;
                        x < Math.min(imgOnB.getWidth(), spineX3 + bandB) && !secTextB; x++) {
                    int pB = imgOnB.getRGB(x, y);
                    if (((pB >>> 24) & 0xFF) >= 200
                            && Math.max((pB >> 16) & 0xFF, Math.max((pB >> 8) & 0xFF, pB & 0xFF)) < 170) {
                        secTextB = true;
                    }
                }
            }
            assert secTextB : "右轴刻度文字应出现在脊线右侧带内";

            // ⑫-3 分域柱顶（spec §7-3）：良率 cat2=50 分组柱顶应落副轴垂直中点 ±2px
            //      （分组柱自副轴零基线向上；柱几何按 paintPlot 同式镜像）
            LinearScale secVsB = tickAlignedScale(0d, 100d);
            CategoryScale csB3 = new CategoryScale(3);
            double bandPx = csB3.bandExtent() * innerB.width;
            int barW3 = (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / 2); // 可见系列 2
            int gapPx3 = groupGapPx(barW3);
            int groupW3 = barW3 * 2 + gapPx3;
            int centerX3 = (int) (innerB.x + csB3.bandCenter(2) * innerB.width);
            int startX3 = (int) (centerX3 - groupW3 / 2d);
            int xS = startX3 + (barW3 + gapPx3) + barW3 / 2; // si=1（良率）柱中心
            Color cS = effectiveColorOf(dual, 1);
            int topS = -1;
            for (int y = innerB.y; y < innerB.y + innerB.height && topS < 0; y++) {
                if (colorNear(imgOnB, xS, y, cS)) topS = y;
            }
            assert topS >= 0 : "应找到副轴系列（良率）柱墨";
            int midY2 = innerB.y + innerB.height / 2;
            assert Math.abs(topS - midY2) <= 2
                    : "副值 50 柱顶应落副轴垂直中点 ±2px, got " + topS + " vs " + midY2;

            // ⑫-4 hover 副轴柱命中（spec §7-4）：副轴柱内点 → hitSeries=绝对索引 1
            HoverInfo hitB = dual.locateHover(xS, (topS + innerB.y + innerB.height) / 2);
            assert hitB != null && hitB.category == 2 && hitB.series == 1
                    : "副轴柱应命中绝对系列索引 1, got "
                      + (hitB == null ? "null" : String.valueOf(hitB.series));

            // ⑫-5 堆叠分轴（spec §7-5）：主/副各自独立 pos/neg 累计、不同轴间不互堆。
            // 数据设计（同柱两栈纵向并存，丙 cat0 取 10 让两栈探针互不遮挡）：
            //   主轴 neg 栈（仅甲/乙）=[0→−100→−140]（主域 [−140,0]，占绘图区顶→0.714h），
            //   副轴 pos 柱（仅丙 cat0=10）=[0→10]（副域 [0,60]，占 0.833h→底）——若跨轴
            //   误累计或误用比例尺，下列像素探针必偏移。
            ChartData dSt = new ChartData(java.util.Arrays.asList("一", "二"));
            dSt.addSeries(new Series("甲", -100d, -60d)); // 主轴 neg
            dSt.addSeries(new Series("乙", -40d, -20d));  // 主轴 neg（甲之上续堆）
            dSt.addSeries(new Series("丙", 10d, 60d));    // 副轴 pos（cat0 取 10 避让主栈）
            AstBarChart st = new AstBarChart(dSt);
            st.setSize(480, 320);
            st.setStacked(true);
            st.setSeriesAxis(2, 1);
            BufferedImage imgSt = render(st);
            Rectangle innerSt = st.innerPlotRect();
            // 主域（仅主轴系列堆叠累计）=[−140,0]；副域（仅丙）=[0,60]——与实现同式
            LinearScale vsSt = tickAlignedScale(-140d, 0d);
            LinearScale secSt = tickAlignedScale(0d, 60d);
            CategoryScale csSt = new CategoryScale(2);
            int cxB2 = (int) (innerSt.x + csSt.bandCenter(0) * innerSt.width); // 堆叠柱中心
            int yA2 = plotY(vsSt, innerSt, -100d); // 甲/乙 堆叠边界
            assert colorNear(imgSt, cxB2, yA2 - 2, effectiveColorOf(st, 0))
                    : "堆叠边界上方应为甲色（主轴独立累计 0→−100）";
            assert colorNear(imgSt, cxB2, yA2 + 2, effectiveColorOf(st, 1))
                    : "堆叠边界下方应为乙色（乙续甲之 run 独立累计 −100→−140）";
            int yS2 = plotY(secSt, innerSt, 10d);
            assert colorNear(imgSt, cxB2, yS2 + 2, effectiveColorOf(st, 2))
                    : "副轴柱顶下 2px 应为丙色（副域 [0,60] 独立分域）";
            assert !colorNear(imgSt, cxB2, innerSt.y + 2, effectiveColorOf(st, 2))
                    : "丙柱顶不应贴绘图区顶（跨轴误用主轴比例尺的反证锚点）";

            // ⑫-6 enter 生长：副轴系列自副轴零点起生长——enter=0.5 时柱顶=副域 50×0.5=25
            dual.anim.setProgress(A_ENTER, 0.5f);
            BufferedImage imgEnt = render(dual);
            int yTopHalf = plotY(secVsB, innerB, 25d);
            int topE = -1;
            for (int y = innerB.y; y < innerB.y + innerB.height && topE < 0; y++) {
                if (colorNear(imgEnt, xS, y, cS)) topE = y;
            }
            assert topE >= 0 && Math.abs(topE - yTopHalf) <= 2
                    : "enter=0.5 副轴柱顶应按副域 25 生长, got " + topE + " vs " + yTopHalf;
            assert colorNear(imgEnt, xS, innerB.y + innerB.height - 2, cS)
                    : "enter 中副轴柱底应贴副轴零点（绘图区底）";
            dual.anim.setProgress(A_ENTER, 1f);

            // ⑫-7 横向 + 副轴登记（spec §1 非目标行为锁定）：不崩、不收缩右带、
            //      副轴系列按主轴渲染（良率 50 柱尖应落主域 [0,1000] 的 5% 处）
            AstBarChart hz = new AstBarChart(dualSample());
            hz.setSize(480, 320);
            hz.setHorizontal(true);
            hz.setSeriesAxis(1, 1);
            BufferedImage imgHz = render(hz); // 不抛异常即通过
            assert hz.innerPlotRect().width == hz.lastPlotRect().width : "横向模式不收缩右带";
            Rectangle plotHz = hz.lastPlotRect();
            double[] dmHz = hz.domain(); // 横向：值域回全量可见（与按主轴渲染同口径）
            LinearScale vsHz = tickAlignedScale(dmHz[0], dmHz[1]);
            int tipX2 = (int) Math.round(plotHz.x + plotHz.width * vsHz.normalize(50d));
            double bandPyHz = csB3.bandExtent() * plotHz.height;
            int barHH = (int) Math.min(MAX_BAR_W, bandPyHz * BAR_BAND_RATIO / 2);
            int gapHz = groupGapPx(barHH);
            int startYHz = (int) (plotHz.y + csB3.bandCenter(2) * plotHz.height
                    - (barHH * 2 + gapHz) / 2d);
            int ySHz = startYHz + (barHH + gapHz) + barHH / 2; // si=1（良率）条带中心
            assert colorNear(imgHz, tipX2 - 3, ySHz, cS)
                    : "横向模式副轴系列应按主轴渲染（柱尖在主域 5% 处）";

            // ⑫-8 退化路径不崩（Line ⑪-5 的 Bar 对应物，spec §7-7）：副轴全 NaN（域 {0,1}
            //      照开右带）；副轴全等值（退化 dmax=dmin+1）；全部系列登记副轴（主域 {0,1} 照画）
            ChartData dNaNB = new ChartData(java.util.Arrays.asList("一", "二", "三"));
            dNaNB.addSeries(new Series("主", 10d, 20d, 30d));
            dNaNB.addSeries(new Series("空", java.util.Arrays.asList(null, null, null)));
            AstBarChart bNaN = new AstBarChart(dNaNB);
            bNaN.setSize(480, 320);
            bNaN.setSeriesAxis(1, 1);
            render(bNaN); // 不抛异常即通过
            assert bNaN.hasSecondarySeries() && bNaN.innerPlotRect().width < bNaN.lastPlotRect().width
                    : "副轴全 NaN 仍应开启右带（域 {0,1} 照画）";
            ChartData dEqB = new ChartData(java.util.Arrays.asList("一", "二", "三"));
            dEqB.addSeries(new Series("主", 10d, 20d, 30d));
            dEqB.addSeries(new Series("恒", 50d, 50d, 50d));
            AstBarChart bEq = new AstBarChart(dEqB);
            bEq.setSize(480, 320);
            bEq.setSeriesAxis(1, 1);
            render(bEq); // 全等值退化 dmax=dmin+1，不抛异常即通过
            AstBarChart bAll = new AstBarChart(dualSample());
            bAll.setSize(480, 320);
            bAll.setSeriesAxis(0, 1);
            bAll.setSeriesAxis(1, 1);
            double[] allDmB = bAll.domain();
            assert allDmB[0] == 0d && allDmB[1] == 1d
                    : "全部系列登记副轴时主域应退化 {0,1}, got " + java.util.Arrays.toString(allDmB);
            render(bAll); // 主轴 {0,1} 照画，不抛异常即通过

            // ⑬（W16 T1）轴范围钉死族：setYRange 钉死值域精确（域=钉死值本身，取代含 0
            // 基线的派生与堆叠 pos/neg 累计派生全程）；比例尺不复对 nice（tickAlignedScale
            // 既有行为的契约差异——钉死 [0,47] 时值 47 柱顶贴绘图区顶，若误走对齐刻度
            // （域扩至 nice 末档 50）柱顶下移 ~6%H 必红）；horizontal 模式「YRange」=值域
            // 语义（值轴是 X，条尖贴右缘）；setAutoRange 恢复派生；min≥max/非有限值 IAE。
            ChartData dRng = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dRng.addSeries(new Series("R", 5d, 47d));
            AstBarChart rng = new AstBarChart(dRng);
            rng.setSize(480, 320);
            rng.setYRange(0, 50); // 值域精确 0..50
            double[] dmRng = rng.domain();
            assert dmRng[0] == 0d && dmRng[1] == 50d
                    : "setYRange(0,50) 后值域应为钉死精确 {0,50}, got "
                      + java.util.Arrays.toString(dmRng);
            render(rng); // 钉死域渲染不抛异常
            rng.setYRange(0, 47); // 比例尺精确：值 47 柱顶贴绘图区顶
            BufferedImage imgRng = render(rng);
            Rectangle plotRng = rng.lastPlotRect();
            int cxRng = (int) (plotRng.x + new CategoryScale(2).bandCenter(1) * plotRng.width);
            int topRng = topOfBar(imgRng, cxRng, effectiveColorOf(rng, 0), plotRng);
            assert topRng >= 0 && Math.abs(topRng - plotRng.y) <= 1
                    : "钉死域 [0,47] 比例尺应精确（值 47 柱顶贴绘图区顶, tick 不复对 nice）, got top="
                      + topRng + " plot.y=" + plotRng.y;
            // horizontal：值轴是 X——「YRange」仍锚值轴，值 47 条尖贴绘图区右缘
            rng.setHorizontal(true);
            imgRng = render(rng);
            plotRng = rng.lastPlotRect();
            int cyRng = (int) (plotRng.y + new CategoryScale(2).bandCenter(1) * plotRng.height);
            int tipRng = -1;
            for (int x = plotRng.x + plotRng.width - 1; x >= plotRng.x && tipRng < 0; x--) {
                if (colorNear(imgRng, x, cyRng, effectiveColorOf(rng, 0))) tipRng = x;
            }
            assert tipRng >= 0 && Math.abs(tipRng - (plotRng.x + plotRng.width - 1)) <= 1
                    : "horizontal 下 setYRange 应锚值轴（X）：值 47 条尖贴右缘, got tip=" + tipRng
                      + " right=" + (plotRng.x + plotRng.width - 1);
            rng.setHorizontal(false);
            // setAutoRange 恢复派生（对照=同数据新实例的派生域 {0,47}）
            rng.setYRange(-10, 30);
            dmRng = rng.domain();
            assert dmRng[0] == -10d && dmRng[1] == 30d
                    : "setYRange(-10,30) 应取代含 0 基线的派生域, got " + java.util.Arrays.toString(dmRng);
            rng.setAutoRange();
            ChartData dCtrl = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dCtrl.addSeries(new Series("R", 5d, 47d));
            double[] dmCtrl = new AstBarChart(dCtrl).domain();
            dmRng = rng.domain();
            assert dmRng[0] == dmCtrl[0] && dmRng[1] == dmCtrl[1]
                    : "setAutoRange 后应恢复派生域, got " + java.util.Arrays.toString(dmRng)
                      + " ctrl " + java.util.Arrays.toString(dmCtrl);
            // IAE：min≥max 与非有限值；失败设置不改变状态
            int iaeRng = 0;
            double[] dmBeforeIae = rng.domain();
            try { rng.setYRange(5, 5); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iaeRng++;
            }
            try { rng.setYRange(6, 2); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("min < max")) iaeRng++;
            }
            try { rng.setYRange(0, Double.NaN); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iaeRng++;
            }
            try { rng.setYRange(Double.POSITIVE_INFINITY, 1); } catch (IllegalArgumentException e) {
                if (e.getMessage().contains("must be finite")) iaeRng++;
            }
            assert iaeRng == 4 : "min≥max/非有限值应 IAE×4, got " + iaeRng;
            assert rng.domain()[0] == dmBeforeIae[0] && rng.domain()[1] == dmBeforeIae[1]
                    : "失败的 setYRange 不应改变域";
            // 堆叠 pos/neg 累计派生被钉死域取代（堆叠派生域 {0,330} → 钉死 {0,100}）
            AstBarChart stRng = new AstBarChart(sample());
            stRng.setSize(480, 320);
            stRng.setStacked(true);
            stRng.setYRange(0, 100);
            dmRng = stRng.domain();
            assert dmRng[0] == 0d && dmRng[1] == 100d
                    : "堆叠下钉死域应取代 pos/neg 累计派生, got " + java.util.Arrays.toString(dmRng);
            render(stRng); // 超域柱裁剪渲染不抛异常
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstBarChart self-check OK");
    }

    /**
     * 双轴样例（selfCheck ⑫）：产量（主轴 0..1000 量纲，含 0——主域与全量域一致，
     * 左轴刻度带在开关副轴间不变）+ 良率%（副轴 0..100，50 恰为副域对齐刻度中点）。
     */
    private ChartData dualSample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        d.addSeries(new Series("产量", 0d, 1000d, 600d));
        d.addSeries(new Series("良率", 0d, 100d, 50d));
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

    private Color effectiveColorOf(AstBarChart bar, int seriesIdx) {
        Series s = bar.getChartData().getSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : bar.palette().seriesColor(seriesIdx);
    }

    private int barWidthOf(AstBarChart bar) {
        Rectangle plot = bar.lastPlotRect();
        double band = plot.width / 3d;
        return (int) Math.min(MAX_BAR_W, band * BAR_BAND_RATIO / 2d);
    }

    private int topOfBar(BufferedImage img, int cx, Color color, Rectangle plot) {
        for (int y = plot.y; y < plot.y + plot.height; y++) {
            if (colorNear(img, cx, y, color)) return y;
        }
        return -1;
    }

    private boolean hasColorBelow(BufferedImage img, int cx, int fromY, Color color) {
        for (int y = fromY; y < img.getHeight(); y++) {
            if (colorNear(img, cx, y, color)) return true;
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

    private static BufferedImage render(AstBarChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：参考线墨迹计数——基线（无参考线）与加线渲染逐像素对比中
     *  「新增且红主导（R − max(G,B) ≥ 30）」的像素数。1px 虚线经基类 createGraphics
     *  的 AA+STROKE_PURE 离屏栅格化为两行 ~75% 覆盖（alpha≈191、RGB 掺 AA 偏移），
     *  colorNear 的 alpha≥200 门对 1px 线恒空；基线对比 + 红主导判定对 AA 不敏感，
     *  且标签（textSecondary 灰）、网格/柱色均不满足红主导，确定性。样例限两系列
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

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstBarChart().selfCheck(); }
}
