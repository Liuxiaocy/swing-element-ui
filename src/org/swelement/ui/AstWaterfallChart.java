package org.swelement.ui;

import org.swelement.chart.CategoryScale;
import org.swelement.chart.ChartData;
import org.swelement.chart.ColorMode;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.framework.util.AstMessages;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 瀑布图（可视化 V4 spec §5）：取第一个可见系列的值为各项增量、类目名为各项名，
 * running 累计画浮动柱——正项柱体 [run, run+v]、负项 [run+v, run]，run += v；
 * 合计柱（{@link #setTotalItem} 标记，默认 -1）柱体 [0, v]、不推进 run，色 = 色板
 * 按项序；普通项色 = {@link ColorMode} 增/减色（CHINA 增=danger 减=success，与 K 线
 * 红涨绿跌同构；瀑布正负是「增/减」而非涨跌，颜色语义经 setColorMode 共用枚举）。
 * <p><b>负值合法是「减少」语义，不跳过</b>（与饼图 clamp-0 口径不同——台账 Ruling 已确认）；
 * 缺失项（NaN）仍跳过不画、不推进 run。柱间连接虚线（前一柱远端 → 当前柱近端，
 * borderLighter dash 2,2；合计柱/缺失项断链）；域 = [min(0, 累计谷底/合计负端),
 * max(累计峰, 合计柱值)] nice + 8% pad；柱宽 = 类目带宽 × 0.6 上限 48。
 * 入场逐柱错峰渐入（相位 clamp(enter×1.4 − i×stagger)，stagger 按类目数归一
 * min(0.05, 0.4/n)——T4 修复先例），柱体从自身基线向远端生长；hover 命中 →
 * tooltip「项名 / 增量 / 当前累计」。
 * <p>数据走基类原生 {@link #setChartData(ChartData)}（ChartData 本就是基类数据集，
 * 监听挂接/变更→A_TWEEN/色板解析由基类全权，无需子类监听）；布局/四动画通道/hover/
 * tooltip 框架复用 {@link AstChart}。构造默认隐藏图例（单序列语义）。
 */
public class AstWaterfallChart extends AstChart {

    /** 柱宽占类目带宽比例（ECharts/柱图/K 线同款 0.6）。 */
    private static final double BAR_BAND_RATIO = 0.6;
    /** 单柱最大宽（px），防爆宽。 */
    private static final int MAX_BAR_W = 48;
    /** 值域 padding 比例（T4 K 线/T5 箱线同款）。 */
    private static final double DOMAIN_PAD = 0.08;

    /** 增/减配色模式（默认 CHINA）。 */
    private ColorMode colorMode = ColorMode.CHINA;
    /** 合计柱标记（默认 -1 = 无）；数据变更后可能越界——绘制侧以 {@link #totalIdxOf} 防御忽略。 */
    private int totalItem = -1;
    /** 最近一次 paint 的各位置累计值快照（paint 顺序 run 值；自检用）。 */
    private double[] lastRunning = new double[0];

    /**
     * 创建空数据瀑布图：隐藏图例（单序列语义），入场时长沿用基类 token 注册。
     */
    public AstWaterfallChart() {
        setLegendVisible(false);
        // enter 通道时长 = 基类 token 注册（getAnimSlow 慢档，评审中-4 收敛后基类即慢档，
        // 此前覆盖基类 400ms 裸数字的显式覆写已冗余）
    }

    /**
     * 用指定数据创建瀑布图（委托 {@code setChartData} 触发首绘与入场）。
     *
     * @param d 图表数据（取第一可见系列为各项值；null = 空态）
     */
    public AstWaterfallChart(ChartData d) {
        this();
        setChartData(d);
    }

    // ==================== 公开 API ====================

    /** 增/减配色模式（null 回退默认 CHINA，防后续比较歧义）；与 K 线共用 ColorMode 枚举。 */
    public void setColorMode(ColorMode m) {
        colorMode = m == null ? ColorMode.CHINA : m;
        repaint();
    }

    /**
     * 增/减配色模式（CHINA 默认：增 danger 红减 success 绿；INTERNATIONAL 反之）。
     */
    public ColorMode getColorMode() { return colorMode; }

    /**
     * 标记合计柱（该值按绝对高度 [0, v] 绘制、不推进 run 累计）；-1 = 无。
     * 越界（&lt; -1 或 ≥ 当前数据类目数；无数据时仅 -1 合法）抛 IAE。
     * 注：先 setTotalItem 再换更小数据集时标记可能陈旧——绘制侧防御按无合计柱处理。
     */
    public void setTotalItem(int idx) {
        ChartData d = getChartData();
        int bound = d == null ? 0 : d.getCategoryCount();
        if (idx < -1 || idx >= bound) {
            throw new IllegalArgumentException(
                    "totalItem out of range: " + idx + " (items=" + bound + ")");
        }
        totalItem = idx;
        repaint();
    }

    /**
     * 合计柱类目索引（-1 = 无合计柱）。
     */
    public int getTotalItem() { return totalItem; }

    /** 自检用：最近一次 paint 后各位置累计值快照（run 数组，长度 = 项数；合计项位置 run 不变）。 */
    double[] runningTotalsForTest() { return lastRunning.clone(); }

    // ==================== 颜色与几何 ====================

    /** 增/减色：CHINA 增=danger 减=success（与 K 线红涨绿跌同构）；INTERNATIONAL 反之。 */
    Color deltaColor(boolean increase) {
        boolean inc = increase;
        if (colorMode == ColorMode.INTERNATIONAL) inc = !inc;
        return inc ? theme().getDanger() : theme().getSuccess();
    }

    /** 单系列语义：第一可见系列值（饼图同款口径）；无 → null。 */
    private double[] valuesOf() {
        List<double[]> ps = paintSeries();
        return ps.isEmpty() ? null : ps.get(0);
    }

    /** 陈旧 totalItem 防御：越界/未设置时按无合计柱处理（基类 dataChanged 不重置外部索引）。 */
    private static int totalIdxOf(int total, int n) {
        return (total >= 0 && total < n) ? total : -1;
    }

    /** 各位置 run 累计（第 i 项处理后的值；合计项/缺失项不动 run）。 */
    private double[] runningOf(double[] vals, int n, int totalIdx) {
        double[] run = new double[n];
        double acc = 0d;
        int zFrom = zoomStartIndex(n);
        int zTo = zoomEndIndex(n);
        for (int i = zFrom; i < zTo; i++) {
            double v = vals[i];
            if (i != totalIdx && !Double.isNaN(v)) acc += v;
            run[i] = acc;
        }
        return run;
    }

    // ==================== 值域 ====================

    /**
     * 值域：[min(0, 累计谷底/合计负端), max(累计峰, 合计柱值)] ± 8% pad；空数据返回 {0,1}
     * （与 axisInsets/paintPlot 共用口径）。退化（全零）时 hi=lo+1 防 0 域（柱图先例）。
     */
    double[] domainForTest() {
        ChartData d = getChartData();
        double[] vals = d == null ? null : valuesOf();
        if (d == null || d.getCategoryCount() == 0 || vals == null) return new double[]{0d, 1d};
        int n = Math.min(d.getCategoryCount(), vals.length);
        int totalIdx = totalIdxOf(totalItem, n);
        double acc = 0d, lo = 0d, hi = 0d;
        for (int i = 0; i < n; i++) {
            double v = vals[i];
            if (Double.isNaN(v)) continue;
            if (i == totalIdx) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            } else {
                lo = Math.min(lo, Math.min(acc, acc + v));
                hi = Math.max(hi, Math.max(acc, acc + v));
                acc += v;
            }
        }
        if (hi - lo < 1e-12) hi = lo + 1d;
        double pad = (hi - lo) * DOMAIN_PAD;
        return new double[]{lo - pad, hi + pad};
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
        // 左：值轴最宽刻度文字 + spaceXs（AstBarChart/T4/T5 同口径——只量末档会低估负号宽）
        int left = 0;
        ChartData d = getChartData();
        if (d != null && d.getCategoryCount() > 0) {
            double[] dm = domainForTest();
            double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
            if (ticks.length > 1) {
                double step = ticks[1] - ticks[0];
                for (double t : ticks) {
                    left = Math.max(left, capFm.stringWidth(LinearScale.formatTick(t, step)));
                }
                left += theme().getSpaceXs();
            }
        }
        int bottom = capFm.getHeight() + theme().getSpaceXs();
        return new Point(left, bottom);
    }

    /**
     * 绘制瀑布图：逐类目按 run 累计绘制浮动柱（增/减配色，合计柱按绝对值 [0,v] 画
     * 且不推进 run），入场自累计基线生长；paint 后快照 run 数组供自检。
     */
    /** W4-4/F7：dataZoom 放开瀑布图。 */
    @Override
    protected boolean supportsZoom() { return true; }

    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0 || d.getSeriesCount() == 0) return;
        double[] vals = valuesOf();
        if (vals == null) return;
        int n = Math.min(d.getCategoryCount(), vals.length);
        int totalIdx = totalIdxOf(totalItem, n);
        double[] run = runningOf(vals, n, totalIdx);
        lastRunning = run; // paint 后快照（runningTotalsForTest 消费）
        double[] dm = domainForTest();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（首尾重叠修复）
        CategoryScale cs = new CategoryScale(n);
        paintYAxis(g2, plot, vs, ticks);
        paintXLabels(g2, plot, cs, d.getCategories());
        int zFrom = zoomStartIndex(n);
        int zTo = zoomEndIndex(n);
        paintXGridLines(g2, plot, cs, zFrom, zTo); // 纵向网格线（缩放窗口子集）
        float enter = Math.max(0f, Math.min(1f, enterP));
        int barW = (int) Math.min(MAX_BAR_W, cs.bandExtent() * plot.width * BAR_BAND_RATIO);
        // 错峰偏移按类目数归一（T4 修复先例：固定 0.05 步进 i≥28 恒 0，尾部永久不绘制）
        float stagger = Math.min(0.05f, 0.4f / Math.max(1, n));
        // 连接虚线（前一柱远端 → 当前柱近端；spec 字面 stroke 参数，T5 须线 1px 同宽度档）
        BasicStroke dash = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{2, 2}, 0);
        for (int i = 0; i < n; i++) {
            double v = vals[i];
            if (Double.isNaN(v)) continue; // 缺失项不画、不动 run（负值合法，不在此列）
            // 逐柱错峰渐入：相位 clamp(enter×1.4 − i×stagger)（漏斗/T4/T5 先例）
            float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * stagger));
            if (phase <= 0f) continue;
            boolean isTotal = i == totalIdx;
            // 柱体从自身基线向远端生长：普通项基线 = 前序累计（正项柱底/负项柱顶同为
            // run[i]−v 值位），合计项基线 = 0；远端随 phase 插值（值域插值，绘制同函数）
            double baseVal = isTotal ? 0d : run[i] - v;
            double farVal = isTotal ? v : run[i];
            Color color = isTotal ? palette().seriesColor(i) : deltaColor(v > 0);
            int cx = (int) Math.round(plot.x + cs.bandCenter(i) * plot.width);
            int left = cx - barW / 2;
            int yBase = plotY(vs, plot, baseVal);
            int yFar = plotY(vs, plot, baseVal + (farVal - baseVal) * phase);
            int top = Math.min(yBase, yFar);
            int h = Math.abs(yFar - yBase);
            if (h > 0) {
                g2.setColor(color);
                g2.fillRect(left, top, barW, h);
            }
            // 连接虚线：仅相邻两普通项之间（前柱远端累计与本柱近端累计同一水平线；
            // 合计柱/缺失项断链）。y 取本柱近端值位（动画中基线不移动，远端柱向其生长）。
            // 线段止于本柱左缘前一列，避免压柱体边缘像素。
            if (i > 0 && !isTotal && i - 1 != totalIdx && !Double.isNaN(vals[i - 1])) {
                int cxPrev = (int) Math.round(plot.x + cs.bandCenter(i - 1) * plot.width);
                int yLink = plotY(vs, plot, run[i] - v); // 相邻普通项：run[i-1] == run[i] - v
                g2.setColor(theme().getBorderLighter());
                g2.setStroke(dash);
                g2.drawLine(cxPrev + barW - barW / 2, yLink, left - 1, yLink);
                g2.setStroke(new BasicStroke(1f));
            }
        }
    }

    /**
     * 悬停定位：最近类目带中心命中，tooltip 列本项增/减值与处理后累计值（合计项列
     * 合计值本身；缺失项 NaN 不可命中）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；无数据/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0 || d.getSeriesCount() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        double[] vals = valuesOf();
        if (vals == null) return null;
        int n = Math.min(d.getCategoryCount(), vals.length);
        int totalIdx = totalIdxOf(totalItem, n);
        // 类目命中：最近带中心（AstBarChart/T4 同模式）
        CategoryScale cs = new CategoryScale(n);
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double center = plot.x + cs.bandCenter(i) * plot.width;
            double dist = Math.abs(px - center);
            if (dist < best) { best = dist; cat = i; }
        }
        if (cat < 0) return null;
        double v = vals[cat];
        if (Double.isNaN(v)) return null; // 缺失项不可命中
        boolean isTotal = cat == totalIdx;
        // 当前累计：普通项 = 该项处理后 run；合计项 = 合计值本身
        double cumulative = isTotal ? v : runningOf(vals, n, totalIdx)[cat];
        Color color = isTotal ? palette().seriesColor(cat) : deltaColor(v > 0);
        List<TipRow> rows = new ArrayList<TipRow>();
        rows.add(new TipRow(color, isTotal ? AstMessages.get("table.summary.total")
                : AstMessages.get("waterfall.increment"), LinearScale.formatTick(v, 0.001d)));
        rows.add(new TipRow(color, AstMessages.get("waterfall.cumulative"), LinearScale.formatTick(cumulative, 0.001d)));
        String title = cat < d.getCategories().size() ? d.getCategories().get(cat) : "";
        return new HoverInfo(cat, -1, title, rows); // 单序列语义：series 恒 -1
    }

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 非刷选消费方（spec §6.2 消费方=散点/折线）：本类型恒无命中。 */
    @Override
    protected List<Integer> hitTestBrush(Rectangle selection) {
        return java.util.Collections.emptyList();
    }

    /**
     * 非刷选消费方——坐标明细恒为空列表。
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
     * 断言自检（先全量复验基类 {@code selfCheck}）：构造隐藏图例、totalItem 读写、
     * 禁动画离屏渲染下增/减/合计柱像素色与 run 累计快照、hover 与配色模式等契约。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // ⑦ 基类行为全量复验

        // 构造/断言全在禁动画区（历轮 A_ENTER 竞态教训：禁用下 go() 同步落终值，确定性；
        // 必须先禁动画再建图——构造内 setChartData 的 go(A_ENTER) 真实起播会让像素断言非确定性红）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstWaterfallChart k = new AstWaterfallChart(sample());
            assert !k.isLegendVisible() : "⓪ 构造应隐藏图例（单序列语义）";
            assert k.getChartData() != null && k.getChartData().getCategoryCount() == 5 : "⓪ 数据 getter";
            assert k.getColorMode() == ColorMode.CHINA : "⓪ 默认 CHINA";
            assert k.getTotalItem() == -1 : "⓪ totalItem 默认 -1";
            k.setTotalItem(4);
            assert k.getTotalItem() == 4 : "⓪ totalItem 读写";
            k.setSize(480, 320);
            BufferedImage img = render(k);
            Rectangle plot = k.lastPlotRect();
            int n = k.getChartData().getCategoryCount();
            CategoryScale cs = new CategoryScale(n);
            double[] dm = k.domainForTest();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 与 paintPlot 同源（域对齐）
            Color danger = theme().getDanger();
            Color success = theme().getSuccess();
            Color whisker = theme().getBorderLighter();
            Color totalColor = k.palette().seriesColor(4);
            int barW = (int) Math.min(MAX_BAR_W, cs.bandExtent() * plot.width * BAR_BAND_RATIO);
            int cxA = (int) Math.round(plot.x + cs.bandCenter(0) * plot.width);
            int cxB = (int) Math.round(plot.x + cs.bandCenter(1) * plot.width);
            int cxC = (int) Math.round(plot.x + cs.bandCenter(2) * plot.width);
            int cxD = (int) Math.round(plot.x + cs.bandCenter(3) * plot.width);
            int cxE = (int) Math.round(plot.x + cs.bandCenter(4) * plot.width);
            // 甲 [0,120] 增 | 乙 [85,120] 减 | 丙 [85,145] 增 | 丁 [145,225] 增 | 戊 合计 [0,225]
            int[] extA = columnExtent(img, cxA, danger);
            int[] extB = columnExtent(img, cxB, success);
            int[] extC = columnExtent(img, cxC, danger);
            int[] extD = columnExtent(img, cxD, danger);
            int[] extE = columnExtent(img, cxE, totalColor);

            // ① 浮动几何（running 衔接）：柱体像素端 y 与同累计水平线精确相等。
            // 注：fillRect 行区间 [top, top+h) 为排他末端（AstBarChart 同款——正柱底行 =
            // zeroY−1），故纯「上项→上项」衔接两柱共享值位 painted 行相邻（差 1）；
            // 「上项→负项/负项→上项」中负项柱基线行（向下柱 top=min 恰为基线）被绘制，相等。
            assert extA[0] >= 0 : "① 第一柱（正项）应有 danger 色像素";
            assert extB[0] >= 0 : "① 第二柱（负项）应有 success 色像素";
            assert extC[0] >= 0 : "① 第三柱应有 danger 色像素";
            assert extD[0] >= 0 : "① 第四柱应有 danger 色像素";
            assert extE[0] >= 0 : "① 合计柱应有色板色像素";
            assert extA[0] == extB[0] : "① 第二柱顶 y 应=第一柱顶 y（run=120 衔接浮动）, got "
                    + extA[0] + "/" + extB[0];
            assert extB[1] == extC[1] : "① 第三柱底 y 应=第二柱底 y（run=85 衔接浮动）, got "
                    + extB[1] + "/" + extC[1];
            assert extD[1] + 1 == extC[0] : "① 第四柱底 y+1 应=第三柱顶 y（run=145 衔接浮动）, got "
                    + extD[1] + "/" + extC[0];
            assert extD[0] == extE[0] : "① 合计柱顶 y 应=第四柱顶 y（v=225 绝对高度）, got "
                    + extD[0] + "/" + extE[0];
            assert extA[1] == plotY(vs, plot, 0d) - 1 : "① 首项柱体应自零基线起";

            // ② 合计柱从零基线起（不随 run 浮动；排他末端 → 底行 = 基线行 − 1）
            assert extE[1] == plotY(vs, plot, 0d) - 1 : "② 合计柱应从零基线起, got "
                    + extE[1] + " vs " + (plotY(vs, plot, 0d) - 1);

            // ③ 连接虚线像素：甲→乙 区间（y=120 水平线）应有 borderLighter 虚线；
            //    丁→戊 区间（合计柱前）应无虚线（断链负控制）。
            //    虚线是 AA 弱像素：1px dash 行实测 alpha≈0x80（RGB 恰为 borderLighter），
            //    alpha 门限放宽到 ≥60（brief 预案），色距收紧 tol 12 保判别力。
            int yLink1 = plotY(vs, plot, 120d);
            int dashCount = 0;
            for (int x = cxA + barW - barW / 2; x <= cxB - barW / 2 - 1; x++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dashNear(img, x, yLink1 + dy, whisker)) dashCount++;
                }
            }
            assert dashCount >= 8 : "③ 甲→乙 连接虚线应有 borderLighter 像素, got " + dashCount;
            int yNoLink = plotY(vs, plot, 225d);
            int noLink = 0;
            for (int x = cxD + barW - barW / 2; x <= cxE - barW / 2 - 1; x++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dashNear(img, x, yNoLink + dy, whisker)) noLink++;
                }
            }
            assert noLink == 0 : "③ 合计柱前不应有连接虚线（断链）, got " + noLink;

            // ④ 正负色：甲（正项）= danger、乙（负项）= success；INTERNATIONAL 反转；null 回退 CHINA
            int yMidA = (extA[0] + extA[1]) / 2;
            int yMidB = (extB[0] + extB[1]) / 2;
            assert colorNear(img, cxA, yMidA, danger) : "④ 正项柱应为 danger 色";
            assert colorNear(img, cxB, yMidB, success) : "④ 负项柱应为 success 色";
            k.setColorMode(ColorMode.INTERNATIONAL);
            assert k.getColorMode() == ColorMode.INTERNATIONAL : "④ 模式读写";
            img = render(k);
            assert colorNear(img, cxA, yMidA, success) : "④ INTERNATIONAL 正项应为 success";
            assert colorNear(img, cxB, yMidB, danger) : "④ INTERNATIONAL 负项应为 danger";
            k.setColorMode(null);
            assert k.getColorMode() == ColorMode.CHINA : "④ null 回退 CHINA";
            img = render(k);

            // ⑤ 负项柱体在累计线下方：乙 整柱位于前序累计线（y=120）之下或其上沿
            assert extB[0] >= yLink1 && extB[1] > yLink1 : "⑤ 负项柱体应在累计线下方";

            // ⑥ setTotalItem 越界 IAE + runningTotalsForTest 快照正确性
            Exception[] caught = new Exception[1];
            try { k.setTotalItem(5); } catch (IllegalArgumentException e) { caught[0] = e; }
            assert caught[0] != null : "⑥ totalItem ≥ 项数应抛 IAE";
            caught[0] = null;
            try { k.setTotalItem(-2); } catch (IllegalArgumentException e) { caught[0] = e; }
            assert caught[0] != null : "⑥ totalItem < -1 应抛 IAE";
            AstWaterfallChart kn = new AstWaterfallChart(); // 无数据：仅 -1 合法
            caught[0] = null;
            try { kn.setTotalItem(0); } catch (IllegalArgumentException e) { caught[0] = e; }
            assert caught[0] != null : "⑥ 无数据时 totalItem=0 应抛 IAE";
            double[] rt = k.runningTotalsForTest();
            assert rt.length == 5 : "⑥ 快照长度应=项数, got " + rt.length;
            assert rt[0] == 120d && rt[1] == 85d && rt[2] == 145d
                    && rt[3] == 225d && rt[4] == 225d : "⑥ 快照应= {120,85,145,225,225}（合计项不动 run）, got "
                    + java.util.Arrays.toString(rt);

            // ⑥b hover：命中柱 → 三段 tooltip（项名标题 / 增量 / 累计）；合计项「合计/累计」
            HoverInfo hit = k.locateHover(cxB, plot.y + plot.height / 2);
            assert hit != null && hit.category == 1 && hit.series == -1
                    : "⑥b 乙带内应命中且 series=-1";
            assert "乙".equals(hit.tipTitle) : "⑥b tooltip 标题应为项名, got " + hit.tipTitle;
            assert hit.tipRows.size() == 2 : "⑥b tooltip 应两行（增量+累计）, got " + hit.tipRows.size();
            assert AstMessages.get("waterfall.increment").equals(hit.tipRows.get(0).name)
                    && "-35".equals(hit.tipRows.get(0).value) : "⑥b 增量行, got "
                    + hit.tipRows.get(0).name + "/" + hit.tipRows.get(0).value;
            assert AstMessages.get("waterfall.cumulative").equals(hit.tipRows.get(1).name)
                    && "85".equals(hit.tipRows.get(1).value) : "⑥b 累计行, got "
                    + hit.tipRows.get(1).name + "/" + hit.tipRows.get(1).value;
            assert hit.tipRows.get(0).color.equals(success) : "⑥b 行色应为柱色（负项=success）";
            HoverInfo hitT = k.locateHover(cxE, plot.y + plot.height / 2);
            assert hitT != null && hitT.category == 4 : "⑥b 合计带应命中";
            assert AstMessages.get("table.summary.total").equals(hitT.tipRows.get(0).name)
                    && "225".equals(hitT.tipRows.get(0).value) : "⑥b 合计行";
            assert AstMessages.get("waterfall.cumulative").equals(hitT.tipRows.get(1).name)
                    && "225".equals(hitT.tipRows.get(1).value) : "⑥b 合计项累计行";
            assert hitT.tipRows.get(0).color.equals(totalColor) : "⑥b 合计行色应为色板色";
            assert k.locateHover(0, 0) == null : "⑥b 绘图区外不应命中";

            // ⑥c tween 接线（基类 dataListener）：数据变更应驱动 A_TWEEN；null=清空；空构造安全
            ChartData d2 = new ChartData(java.util.Arrays.asList("甲", "乙"));
            d2.addSeries(new Series("W", 10d, 20d));
            AstWaterfallChart k2 = new AstWaterfallChart(d2);
            k2.setSize(480, 320);
            render(k2);
            d2.getSeries().get(0).setValues(15d, 25d);
            d2.fireChanged();
            assert k2.anim.getProgress(A_TWEEN) == 1f : "⑥c 数据变更应驱动 tween 通道";
            k2.setChartData(null);
            assert k2.getChartData() == null : "⑥c null=清空";
            render(k2); // 空数据绘制安全
            render(new AstWaterfallChart()); // 空构造安全
            ChartData dz = new ChartData(java.util.Arrays.asList("甲", "乙")); // 无系列
            render(new AstWaterfallChart(dz)); // 无系列渲染安全

            // ⑥d 长序列错峰相位按类目数归一（T4 修复先例）：enter=1（禁动画全量）时末柱必须可见。
            // （固定 0.05 步进下 i≥28 恒 0 → 第 29 柱起永久不绘制；瀑布类目无界，静默丢数据）
            AstWaterfallChart k60 = new AstWaterfallChart(sampleMany(60));
            k60.setSize(480, 320);
            BufferedImage img60 = render(k60);
            Rectangle plot60 = k60.lastPlotRect();
            CategoryScale cs60 = new CategoryScale(60);
            int cxLast = (int) Math.round(plot60.x + cs60.bandCenter(59) * plot60.width);
            assert countColorInColumn(img60, cxLast, success) > 0
                    : "⑥d 长序列末柱应可见（错峰相位按类目数归一）";

            // ⑥e NaN 缺失项：跳过不画、不动 run、不可命中（负值不跳过、缺失值跳过——两口径分立）
            ChartData dn = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            List<Double> mixed = new ArrayList<Double>();
            mixed.add(Double.valueOf(50d));
            mixed.add(null); // 缺失 → NaN
            mixed.add(Double.valueOf(30d));
            dn.addSeries(new Series("M", mixed));
            AstWaterfallChart knan = new AstWaterfallChart(dn);
            knan.setSize(480, 320);
            render(knan);
            double[] rtN = knan.runningTotalsForTest();
            assert rtN.length == 3 && rtN[0] == 50d && rtN[1] == 50d && rtN[2] == 80d
                    : "⑥e NaN 项应不动 run, got " + java.util.Arrays.toString(rtN);
            Rectangle plotN = knan.lastPlotRect();
            assert knan.locateHover(
                    (int) Math.round(plotN.x + new CategoryScale(3).bandCenter(1) * plotN.width),
                    plotN.y + plotN.height / 2) == null : "⑥e NaN 项不应命中";

            // ⑦ 增减/虚线 token 可解析（文字对比度四主题矩阵由 super.selfCheck() ⑦ 覆盖）
            assert danger != null && success != null && whisker != null && totalColor != null
                    : "⑦ 增减/虚线/色板 token 应可解析";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // 入场动画时长对齐 getAnimSlow 慢档（T4/T5 构造器同款注册）
        assert anim.get(A_ENTER) != null
                && anim.get(A_ENTER).getBaseDurationMs() == Math.max(1, theme().getAnimSlow())
                : "入场动画时长应对齐 getAnimSlow, got "
                + (anim.get(A_ENTER) == null ? -1 : anim.get(A_ENTER).getBaseDurationMs());

        System.out.println("AstWaterfallChart self-check OK");
    }

    /** 5 项样例：甲 +120 / 乙 −35 / 丙 +60 / 丁 +80 / 戊 合计 225（累计水平线 120/85/145/225
     *  均非 niceTick（步长 50），避免连接虚线与网格线同色干扰）。 */
    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁", "戊"));
        d.addSeries(new Series("增量", 120d, -35d, 60d, 80d, 225d));
        return d;
    }

    /** n 项确定性样例（增减交替 +12/−5、累计有界），长序列错峰断言用。 */
    private ChartData sampleMany(int n) {
        List<String> cats = new ArrayList<String>();
        List<Double> vals = new ArrayList<Double>();
        for (int i = 0; i < n; i++) {
            cats.add("c" + i);
            vals.add(i % 2 == 0 ? Double.valueOf(12d) : Double.valueOf(-5d));
        }
        ChartData d = new ChartData(cats);
        d.addSeries(new Series("增量", vals));
        return d;
    }

    /** 整列扫描色像素 {minY, maxY}（无命中 {-1,-1}）。柱体 fillRect 整数坐标、像素确定。 */
    private int[] columnExtent(BufferedImage img, int cx, Color c) {
        int min = -1, max = -1;
        for (int y = 0; y < img.getHeight(); y++) {
            if (colorNear(img, cx, y, c)) {
                if (min < 0) min = y;
                max = y;
            }
        }
        return new int[]{min, max};
    }

    private int countColorInColumn(BufferedImage img, int cx, Color c) {
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            if (colorNear(img, cx, y, c)) count++;
        }
        return count;
    }

    private BufferedImage render(AstWaterfallChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                && Math.abs(b - c.getBlue()) <= 30;
    }

    /** 虚线像素判定（AA 弱像素专用）：1px dash 经 AA 光栅化 alpha≈128（约为 200 门限的一半），
     *  colorNear 拿不到；RGB 与目标色距收紧 tol 12 + alpha ≥ 60 保判别力（自检 ③ 专用）。 */
    private boolean dashNear(BufferedImage img, int x, int y, Color c) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 60) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= 12 && Math.abs(g - c.getGreen()) <= 12
                && Math.abs(b - c.getBlue()) <= 12;
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstWaterfallChart().selfCheck(); }
}
