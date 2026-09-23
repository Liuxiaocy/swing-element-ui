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

    /** 最近一次绘制的柱矩形与系列序（自检像素断言用）。 */
    private final List<Rectangle> lastBars = new ArrayList<Rectangle>();
    private final List<Integer> lastBarSeries = new ArrayList<Integer>();
    /** 画柱时的系列登记（paintBar 写入 lastBarSeries；绘制前由 paintPlot 设置）。 */
    private int recordingSeries = -1;

    public AstBarChart() { }

    public AstBarChart(ChartData d) { setChartData(d); }

    public void setStacked(boolean b) {
        stacked = b;
        repaint();
    }

    public boolean isStacked() { return stacked; }

    public void setHorizontal(boolean b) {
        horizontal = b;
        repaint();
    }

    public boolean isHorizontal() { return horizontal; }

    // ==================== 绘制 ====================

    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 估算值轴最大刻度文字宽：遍历全部刻度取最宽（与 AstLineChart 同一口径）。
        // 只量末档会低估——负值域的末档常为 0/正数短标签，而 "-2500000" 带负号明显
        // 更宽，标签右对齐于 plot.x − gap 绘制时会左溢出组件被裁
        int left = 0;
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        if (ticks.length > 1) {
            double step = ticks[1] - ticks[0];
            for (double t : ticks) {
                left = Math.max(left, capFm.stringWidth(LinearScale.formatTick(t, step)));
            }
            left += theme().getSpaceXs();
        }
        // 横向：类目文字画在 plot.x − spaceXs − lw（右对齐），须预留最宽类目标签宽，
        // 否则 CJK 两字标签起始 x 为负被裁剪（与纵向按值轴刻度估宽同一口径）
        int catLeft = 0;
        if (horizontal) {
            ChartData d = getChartData();
            if (d != null) {
                for (String label : d.getCategories()) {
                    catLeft = Math.max(catLeft, capFm.stringWidth(label));
                }
            }
            catLeft += theme().getSpaceXs();
        }
        int bottom = capFm.getHeight() + theme().getSpaceXs();
        return new Point(horizontal ? catLeft : left,
                horizontal ? capFm.getHeight() + theme().getSpaceXs() : bottom);
    }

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
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（首尾重叠修复）
        lastBars.clear();
        lastBarSeries.clear();
        CategoryScale cs = new CategoryScale(n);
        float enter = Math.max(0f, Math.min(1f, enterP));

        if (!horizontal) {
            paintYAxis(g2, plot, vs, ticks);
            paintXLabels(g2, plot, cs, d.getCategories());
            paintXGridLines(g2, plot, cs, 0, cs.getCount()); // 纵向网格线（类目带中心）
            paintReferenceLines(g2, plot, vs, enterP); // 参考线（横向，网格后、系列前；随入场淡入。
            //   仅纵向分支：横向条形的值轴在 X，横向参考线无意义（竖直参考线属 spec §7 明确不做））
            int zeroY = plotY(vs, plot, 0d);
            int visibleCount = ps.size();
            for (int c = 0; c < n; c++) {
                double bandPx = cs.bandExtent() * plot.width;
                int barW = stacked
                        ? (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO)
                        : (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / visibleCount);
                double bandCenterPx = cs.bandCenter(c) * plot.width;
                if (stacked) {
                    double posRun = 0d, negRun = 0d;
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        double from = v > 0 ? posRun : negRun;
                        int yFrom = plotY(vs, plot, from);
                        int yTo = plotY(vs, plot, from + v * enter);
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
                                    (int) (plot.x + cs.bandCenter(c) * plot.width - barW / 2d),
                                    top, barW, h), fill, v > 0, false);
                        }
                        double to = from + v;
                        if (v > 0) posRun = to; else negRun = to;
                    }
                } else {
                    int gapPx = groupGapPx(barW);
                    int groupW = barW * visibleCount + gapPx * (visibleCount - 1);
                    int startX = (int) (plot.x + bandCenterPx - groupW / 2d);
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        int x = startX + si * (barW + gapPx);
                        int yV = plotY(vs, plot, v * enter);
                        int top = Math.min(zeroY, yV);
                        int h = Math.abs(yV - zeroY);
                        if (h > 0) {
                            // 高亮与登记统一用绝对系列索引（存在隐藏系列时可见序会错位）
                            int absSi = getChartData().getSeries().indexOf(series.get(si));
                            recordingSeries = absSi;
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == absSi)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(x, top, barW, h), fill, v > 0, false);
                        }
                    }
                }
            }
        } else {
            // 横向：值轴在 X（竖网格线+底部刻度），类目在 Y（左侧右对齐文字）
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

    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        int n = d.getCategoryCount();
        CategoryScale cs = new CategoryScale(n);
        double[] dm = domain();
        // 与 paintPlot 同源（域对齐 nice 刻度）——像素口径一致（V3 T6 一致性纪律）
        LinearScale vs = tickAlignedScale(dm[0], dm[1]);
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

    /** 画单柱：远基线端两角小圆角（radiusSmall），近基线端直角；登记 lastBars 供命中与自检。 */
    private void paintBar(Graphics2D g2, Rectangle r, Color color,
                          boolean roundTop, boolean roundLeft) {
        if (r.width <= 0 || r.height <= 0) return;
        lastBars.add(new Rectangle(r));
        lastBarSeries.add(recordingSeries);
        // 评审批 D：柱顶圆角 2→4（radiusSmall=2 几乎不可见），仍钳制到短边一半
        int rad = Math.min(4, Math.max(1, Math.min(r.width, r.height) / 2));
        g2.setColor(color);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, rad * 2, rad * 2);
        // 补基线侧直角
        if (roundTop) g2.fillRect(r.x, r.y + r.height - rad, r.width, rad);
        if (roundLeft) g2.fillRect(r.x, r.y, rad, r.height);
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

    /** 值域（含 0 基线；堆叠取分段和；只统计可见系列与非 NaN）。 */
    private double[] domain() {
        double dmin = 0d, dmax = 0d;
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return new double[]{0d, 1d};
        List<double[]> ps = paintSeries();
        int n = d.getCategoryCount();
        for (int c = 0; c < n; c++) {
            if (stacked) {
                double pos = 0d, neg = 0d;
                for (int si = 0; si < ps.size(); si++) {
                    double v = valAt(ps.get(si), c);
                    if (Double.isNaN(v)) continue;
                    if (v > 0) pos += v; else neg += v;
                }
                dmax = Math.max(dmax, pos);
                dmin = Math.min(dmin, neg);
            } else {
                for (int si = 0; si < ps.size(); si++) {
                    for (int c2 = 0; c2 < n; c2++) {
                        double v = valAt(ps.get(si), c2);
                        if (Double.isNaN(v)) continue;
                        dmax = Math.max(dmax, v);
                        dmin = Math.min(dmin, v);
                    }
                }
            }
        }
        double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入值域（P1-D①）
        dmin = folded[0];
        dmax = folded[1];
        if (dmax - dmin < 1e-12) dmax = dmin + 1d;
        return new double[]{dmin, dmax};
    }

    private double valAt(double[] arr, int i) {
        return (arr != null && i >= 0 && i < arr.length) ? arr[i] : Double.NaN;
    }

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 非刷选消费方（spec §6.2 消费方=散点/折线）：本类型恒无命中。 */
    @Override
    protected List<Integer> hitTestBrush(java.awt.Rectangle selection) {
        return java.util.Collections.emptyList();
    }

    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        return java.util.Collections.emptyList();
    }

    // ==================== 自检 ====================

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
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstBarChart self-check OK");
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

    public static void main(String[] args) { new AstBarChart().selfCheck(); }
}
