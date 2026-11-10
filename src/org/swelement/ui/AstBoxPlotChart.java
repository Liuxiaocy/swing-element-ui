package org.swelement.ui;

import org.swelement.chart.BoxPlotData;
import org.swelement.chart.CategoryScale;
import org.swelement.chart.LinearScale;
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
 * 箱线图（可视化 V4 spec §6.2）：每类目一箱的五数统计图。须线 1px borderLighter（端帽 4px）+
 * 箱体（Q1~Q3 系列色 alpha 0.15 填充 + 2px 描边）+ 中位线（2.5px 系列色）+ 异常点（r=3 空心圆）；
 * 箱宽 = 类目带宽 × 0.5；值域 = 数据全域（含异常点）±8% pad。
 * 入场箱体自中位线两向展开（须线随箱展开），逐箱错峰渐入（相位 clamp(enter×1.4 − i×stagger)，
 * stagger 按类目数归一 = min(0.05, 0.4/n)——T4 修复教训：固定步进长序列尾部永久不绘制）。
 * hover 命中箱体/须线带（带宽×0.7 区域）→ 五数 + 异常点数 tooltip。
 * <p>特化路线（{@link AstCandlestickChart} 同款）：数据走 {@link #setBoxPlotData}
 * （BoxItem 不可变值对象，所有变更经 {@code BoxPlotData.add/addOutlier} 自动通知），基类
 * ChartData data 字段闲置不用；布局/四动画通道/hover/tooltip 框架复用 {@link AstChart}。
 * 构造默认隐藏图例（单序列语义）。
 */
public class AstBoxPlotChart extends AstChart {

    /** 箱宽占类目带宽比例（spec §6.2 字面 0.5）。 */
    private static final double BOX_BAND_RATIO = 0.5;
    /** hover 命中带占带宽比例（箱体/须线带）。 */
    private static final double HOVER_BAND_RATIO = 0.7;
    /** 值域 padding 比例（AstLineChart/AstScatterChart/T4 K 线同款）。 */
    private static final double DOMAIN_PAD = 0.08;
    /** 须线端帽宽（px）。 */
    private static final int WHISKER_CAP = 4;
    /** 异常点空心圆半径（px）。 */
    private static final int OUTLIER_R = 3;
    /** 箱体填充 alpha（spec §6.2 字面 0.15）。 */
    private static final float BOX_FILL_ALPHA = 0.15f;

    private BoxPlotData boxData;

    /** 数据变更 → tween 过渡（基类通道；BoxItem 变更必经 BoxPlotData.add/addOutlier，通知不漏）。 */
    private final BoxPlotData.BoxPlotDataListener dataListener = new BoxPlotData.BoxPlotDataListener() {
        public void dataChanged() {
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    /**
     * 创建空数据箱线图：隐藏图例（单序列语义），入场时长沿用基类 token 注册。
     */
    public AstBoxPlotChart() {
        setLegendVisible(false);
        // enter 通道时长 = 基类 token 注册（getAnimSlow 慢档，评审中-4 收敛后基类即慢档，
        // 此前覆盖基类 400ms 裸数字的显式覆写已冗余）
    }

    /**
     * 用指定统计数据创建箱线图（委托 {@link #setBoxPlotData} 挂监听并触发入场）。
     *
     * @param d 箱线统计数据（null = 空态）
     */
    public AstBoxPlotChart(BoxPlotData d) {
        this();
        setBoxPlotData(d);
    }

    // ==================== 公开 API ====================

    /** null = 清空（解挂监听）。非 null = 挂监听 + enter 入场（T4 K 线同款）。 */
    public void setBoxPlotData(BoxPlotData d) {
        if (boxData != null) boxData.removeListener(dataListener);
        boxData = d;
        hideChartTip();
        if (boxData != null) {
            boxData.addListener(dataListener);
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    /**
     * 当前箱线统计数据（可能为 null）。
     */
    public BoxPlotData getBoxPlotData() { return boxData; }

    // ==================== 颜色与几何 ====================

    /** 系列色：单序列语义 → 色板第 0 槽。 */
    Color seriesColor() { return palette().seriesColor(0); }

    /** 展开算子：中位线以上的点自 medY 向上生长、以下向下（箱体/须线/异常点统一）。 */
    private static int expand(int yMed, int yFinal, float phase) {
        return (int) Math.round(yMed + (yFinal - yMed) * phase);
    }

    // ==================== 值域 ====================

    /**
     * 值域：全域极值（含异常点）±8% padding；空数据返回 {0,1}（与 axisInsets/paintPlot 共用口径）；
     * 全等值数据（dmax−dmin &lt; 1e-12，pad=0）设防为 {dmin, dmin+1}——否则单刻度文字无左缘
     * 预算被裁掉（AstWaterfallChart hi=lo+1 先例，V5 T1）。
     */
    double[] domainForTest() {
        BoxPlotData d = getBoxPlotData();
        if (d == null || d.size() == 0) return new double[]{0d, 1d};
        double dmin = d.getMin(), dmax = d.getMax();
        if (dmax - dmin < 1e-12) return new double[]{dmin, dmin + 1d};
        double pad = (dmax - dmin) * DOMAIN_PAD;
        return new double[]{dmin - pad, dmax + pad};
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
        // 左：值轴最宽刻度文字 + spaceXs（AstBarChart/T4 K 线同口径——只量末档会低估负号宽）
        int left = 0;
        BoxPlotData d = getBoxPlotData();
        if (d != null && d.size() > 0) {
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
     * 绘制箱线图：值轴域对齐刻度 + 类目标签与纵向网格；逐类目绘制须线（min~Q1/Q3~max
     * 带端帽）、Q1~Q3 箱体（系列色 alpha 0.15 填充 + 2px 描边）、中位线与空心离群点；
     * 入场自中位线两向展开且逐箱错峰渐入，hover 箱提亮。
     */
    /** W4-4/F7：dataZoom 放开箱线图。 */
    @Override
    protected boolean supportsZoom() { return true; }

    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        BoxPlotData d = getBoxPlotData();
        if (d == null || d.size() == 0) return;
        double[] dm = domainForTest();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（首尾重叠修复）
        CategoryScale cs = new CategoryScale(d.size());
        paintYAxis(g2, plot, vs, ticks);
        paintXLabels(g2, plot, cs, d.getCategories());
        paintXGridLines(g2, plot, cs, 0, cs.getCount()); // 纵向网格线（类目带中心）
        float enter = Math.max(0f, Math.min(1f, enterP));
        int boxW = (int) Math.round(cs.bandExtent() * plot.width * BOX_BAND_RATIO);
        Color color = seriesColor();
        // Wave3 ⑥ N12：须线=分布数据的图形组成部分（非网格装饰）——borderLighter 原值
        // 对白底 1.16:1 不达 1.4.11，升档轨道族派生墨（getTrackBg ≈#939599，仍弱于
        // 箱体主色，层级保留）
        Color whisker = theme().getTrackBg();
        // 错峰偏移按类目数归一（T4 修复教训：固定 0.05 步进 i≥28 恒 0，尾部永久不绘制）
        float stagger = Math.min(0.05f, 0.4f / Math.max(1, d.size()));
        Color fill = new Color(color.getRed(), color.getGreen(), color.getBlue(),
                Math.round(BOX_FILL_ALPHA * 255f));
        for (int i = 0; i < d.size(); i++) {
            BoxPlotData.BoxItem it = d.getItem(i);
            // 图元级 hover 高亮（评审轻微-9：漏斗/饼图提亮范式同款；仅 hover 箱重新派生，避免每帧分配）
            boolean hovered = i == hoverCategory;
            Color boxInk = hovered ? org.swelement.core.ElementTheme.lighten(color, 0.2f) : color;
            Color boxFill = hovered ? new Color(boxInk.getRed(), boxInk.getGreen(), boxInk.getBlue(),
                    Math.round(BOX_FILL_ALPHA * 255f)) : fill;
            // 逐箱错峰渐入：相位 clamp(enter×1.4 − i×stagger)（漏斗/T4 先例）
            float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * stagger));
            if (phase <= 0f) continue;
            int cx = (int) Math.round(plot.x + cs.bandCenter(i) * plot.width);
            int yMin = plotY(vs, plot, it.getMin());
            int yQ1 = plotY(vs, plot, it.getQ1());
            int yMed = plotY(vs, plot, it.getMedian());
            int yQ3 = plotY(vs, plot, it.getQ3());
            int yMax = plotY(vs, plot, it.getMax());
            // 箱体自中位线两向展开：中位线上方各点自 medY 向上生长、下方向下（须线随箱展开）
            int yQ1a = expand(yMed, yQ1, phase);
            int yQ3a = expand(yMed, yQ3, phase);
            int yMina = expand(yMed, yMin, phase);
            int yMaxa = expand(yMed, yMax, phase);
            int left = cx - boxW / 2;
            // 须线 1px + 端帽 4px。用 fillRect 而非 drawLine：AA 下整数坐标 1px 线被渲染成
            // 跨两列各 ~50% alpha 混合，像素断言拿不到纯色（T4 影线同款先例，视觉同为 1px）
            g2.setColor(whisker);
            g2.fillRect(cx, yMaxa, 1, yQ3a - yMaxa + 1); // 上须 Q3~max
            g2.fillRect(cx, yQ1a, 1, yMina - yQ1a + 1);  // 下须 min~Q1
            g2.fillRect(cx - WHISKER_CAP / 2, yMaxa, WHISKER_CAP, 1);
            g2.fillRect(cx - WHISKER_CAP / 2, yMina, WHISKER_CAP, 1);
            // 箱体 Q1~Q3：alpha 0.15 系列色填充 + 2px 描边（四边 fillRect，像素确定）
            int boxH = Math.max(2, yQ1a - yQ3a);
            g2.setColor(boxFill);
            g2.fillRect(left, yQ3a, boxW, boxH);
            g2.setColor(boxInk);
            g2.fillRect(left, yQ3a, boxW, 2); // 上边
            g2.fillRect(left, yQ3a + boxH - 2, boxW, 2); // 下边
            g2.fillRect(left, yQ3a, 2, boxH); // 左边
            g2.fillRect(left + boxW - 2, yQ3a, 2, boxH); // 右边
            // 中位线 2.5px 系列色（整数填充居中 3px；stroke 走 AA 会混合，T4 fillRect 先例）
            g2.fillRect(left, yMed - 1, boxW, 3);
            // 异常点：r=3 空心圆。描边 2px——1px AA 圆环在 r=3 尺寸下像素覆盖率不足
            // （α<200 像素断言拿不到纯色）；2px 与箱体描边同级更清晰。位置随箱展开。
            g2.setStroke(new BasicStroke(2f));
            for (double o : it.getOutliers()) {
                int oy = expand(yMed, plotY(vs, plot, o), phase);
                g2.drawOval(cx - OUTLIER_R, oy - OUTLIER_R, OUTLIER_R * 2, OUTLIER_R * 2);
            }
            g2.setStroke(new BasicStroke(1f));
        }
    }

    /**
     * 悬停定位：类目带宽 0.7 区域内命中（带间留白不命中；单类目按全绘图区），tooltip
     * 列 min/Q1/中位/Q3/max 与离群点数（单序列语义 series 恒 -1）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；无数据/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        BoxPlotData d = getBoxPlotData();
        if (d == null || d.size() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        // 类目命中：带宽 × 0.7 区域（箱体/须线带）；带间留白不命中（0.7 < 1 天然留缝）。
        // 单类目时 bandExtent=1 带满绘图区，0.7 系数会留出左右各 15% 死区（评审中-12）
        // → 单类目按全绘图区命中
        CategoryScale cs = new CategoryScale(d.size());
        double bandW = cs.bandExtent() * plot.width;
        double half = d.size() == 1 ? plot.width / 2d : bandW * HOVER_BAND_RATIO / 2d;
        for (int i = 0; i < d.size(); i++) {
            double center = plot.x + cs.bandCenter(i) * plot.width;
            if (Math.abs(px - center) <= half) {
                BoxPlotData.BoxItem it = d.getItem(i);
                Color color = seriesColor();
                List<TipRow> rows = new ArrayList<TipRow>();
                rows.add(new TipRow(color, AstMessages.get("boxplot.min"), LinearScale.formatTick(it.getMin(), 0.001d)));
                rows.add(new TipRow(color, "Q1", LinearScale.formatTick(it.getQ1(), 0.001d)));
                rows.add(new TipRow(color, AstMessages.get("boxplot.median"), LinearScale.formatTick(it.getMedian(), 0.001d)));
                rows.add(new TipRow(color, "Q3", LinearScale.formatTick(it.getQ3(), 0.001d)));
                rows.add(new TipRow(color, AstMessages.get("boxplot.max"), LinearScale.formatTick(it.getMax(), 0.001d)));
                rows.add(new TipRow(color, AstMessages.get("boxplot.outliers"),
                        AstMessages.getFmt("boxplot.outliers.count", String.valueOf(it.getOutliers().size()))));
                return new HoverInfo(i, -1, it.getCategory(), rows); // 单序列语义：series 恒 -1
            }
        }
        return null;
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
     * 断言自检（先全量复验基类 {@code selfCheck}）：构造隐藏图例、数据 getter、禁动画
     * 离屏渲染下逐像素断言须线/箱体/中位线/离群点几何与颜色、hover 提亮与空数据行为。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // ⑦ 基类行为全量复验

        // 构造/断言全在禁动画区（历轮 A_ENTER 竞态教训：禁用下 go() 同步落终值，确定性）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstBoxPlotChart k = new AstBoxPlotChart(sample());
            assert !k.isLegendVisible() : "⓪ 构造应隐藏图例（单序列语义）";
            assert k.getBoxPlotData() != null && k.getBoxPlotData().size() == 4 : "⓪ 数据 getter";
            k.setSize(480, 320);
            BufferedImage img = render(k);
            Rectangle plot = k.lastPlotRect();
            int n = k.getBoxPlotData().size();
            CategoryScale cs = new CategoryScale(n);
            double[] dm = k.domainForTest();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 与 paintPlot 同源（域对齐）
            Color color = k.seriesColor();
            Color whisker = theme().getTrackBg();   // Wave3 ⑥ N12：与 paintPlot 同源派生墨
            Color bg = theme().getFillBlank();
            Color fill = blend(color, bg, BOX_FILL_ALPHA);
            int boxW = (int) Math.round(cs.bandExtent() * plot.width * BOX_BAND_RATIO);

            // ① 五数 y 坐标单调（min 底 max 顶），全部类目
            int zFrom = zoomStartIndex(n);
        int zTo = zoomEndIndex(n);
        for (int i = zFrom; i < zTo; i++) {
                BoxPlotData.BoxItem it = k.getBoxPlotData().getItem(i);
                assert plotY(vs, plot, it.getMin()) > plotY(vs, plot, it.getQ1())
                        && plotY(vs, plot, it.getQ1()) > plotY(vs, plot, it.getMedian())
                        && plotY(vs, plot, it.getMedian()) > plotY(vs, plot, it.getQ3())
                        && plotY(vs, plot, it.getQ3()) > plotY(vs, plot, it.getMax())
                        : "① 五数 y 应单调（min 底 max 顶）, item " + i;
            }
            BoxPlotData.BoxItem it0 = k.getBoxPlotData().getItem(0); // 甲 5/8/10/13/16 outliers 3,19
            int cx = (int) Math.round(plot.x + cs.bandCenter(0) * plot.width);
            int yMed = plotY(vs, plot, it0.getMedian());
            int yQ1 = plotY(vs, plot, it0.getQ1());
            int yQ3 = plotY(vs, plot, it0.getQ3());

            // ② 箱体填充 = 系列色 α0.15 混合（探针 q1~median 中点，避开中位线/描边）
            int yFill = plotY(vs, plot, (it0.getQ1() + it0.getMedian()) / 2d);
            assert colorNear(img, cx, yFill, fill, 12) : "② 箱体填充应为系列色 α0.15 混合";

            // ③ 中位线像素 = 纯系列色（fillRect 3px 居中于 medY）
            assert colorNear(img, cx, yMed, color) : "③ 中位线应为系列色像素";

            // ④ 箱体 2px 描边：顶边行 = 纯系列色
            assert colorNear(img, cx, yQ3, color) : "④ 箱体顶边描边应为系列色";

            // ④b 箱宽 = 带宽×0.5：yFill 行扫描——填充混合 run = boxW-4、左右描边纯色 run = 4
            int runFill = 0, runBorder = 0;
            for (int x = cx - boxW; x <= cx + boxW; x++) {
                if (colorNear(img, x, yFill, fill, 12)) runFill++;
                if (colorNear(img, x, yFill, color)) runBorder++;
            }
            assert runFill == boxW - 4 : "④b 箱体填充宽应为 boxW-4, got " + runFill
                    + "/" + (boxW - 4);
            assert runBorder == 4 : "④b 左右描边各 2px 应共 4 列纯系列色, got " + runBorder;

            // ⑤ 须线像素：上下须中点（非 niceTick，排除网格线同色干扰）= 轨道族派生墨（Wave3 ⑥ N12）；端帽 4px
            int yWLo = plotY(vs, plot, (it0.getMin() + it0.getQ1()) / 2d);
            int yWHi = plotY(vs, plot, (it0.getQ3() + it0.getMax()) / 2d);
            assert colorNear(img, cx, yWLo, whisker) : "⑤ 下须应为轨道派生墨像素";
            assert colorNear(img, cx, yWHi, whisker) : "⑤ 上须应为轨道派生墨像素";
            int yCapMax = plotY(vs, plot, it0.getMax());
            assert colorNear(img, cx - WHISKER_CAP / 2, yCapMax, whisker)
                    && colorNear(img, cx + WHISKER_CAP / 2 - 1, yCapMax, whisker)
                    : "⑤ 上须端帽应 4px";

            // ⑥ 异常点像素：r=3 空心圆（甲 outliers 3/19）——环有系列色像素、圆心不填充
            int yOutHi = plotY(vs, plot, 19d);
            assert countColorNear(img, cx, yOutHi, color, OUTLIER_R + 1) >= 4
                    : "⑥ 上异常点圆环应有系列色像素";
            assert !colorNear(img, cx, yOutHi, color) : "⑥ 异常点应空心（圆心不填充）";
            int yOutLo = plotY(vs, plot, 3d);
            assert hasColorNear(img, cx, yOutLo, color, OUTLIER_R + 1) : "⑥ 下异常点应有系列色像素";

            // ⑥b hover：箱内命中 → 六行 tooltip（五数 + 异常点数），标题=类目名；带间留白不命中
            HoverInfo hit = k.locateHover(cx, plot.y + plot.height / 2);
            assert hit != null && hit.category == 0 : "⑥b 带内应命中类目 0";
            assert "甲".equals(hit.tipTitle) : "⑥b tooltip 标题应为类目名, got " + hit.tipTitle;
            assert hit.tipRows.size() == 6 : "⑥b tooltip 应六行（五数+异常点）, got "
                    + hit.tipRows.size();
            assert AstMessages.get("boxplot.min").equals(hit.tipRows.get(0).name)
                    && hit.tipRows.get(0).value.equals(LinearScale.formatTick(5d, 0.001d)) : "⑥b 最小值行";
            assert "Q1".equals(hit.tipRows.get(1).name)
                    && hit.tipRows.get(1).value.equals(LinearScale.formatTick(8d, 0.001d)) : "⑥b Q1 行";
            assert AstMessages.get("boxplot.median").equals(hit.tipRows.get(2).name)
                    && hit.tipRows.get(2).value.equals(LinearScale.formatTick(10d, 0.001d)) : "⑥b 中位数行";
            assert "Q3".equals(hit.tipRows.get(3).name)
                    && hit.tipRows.get(3).value.equals(LinearScale.formatTick(13d, 0.001d)) : "⑥b Q3 行";
            assert AstMessages.get("boxplot.max").equals(hit.tipRows.get(4).name)
                    && hit.tipRows.get(4).value.equals(LinearScale.formatTick(16d, 0.001d)) : "⑥b 最大值行";
            assert AstMessages.get("boxplot.outliers").equals(hit.tipRows.get(5).name)
                    && AstMessages.getFmt("boxplot.outliers.count", "2").equals(hit.tipRows.get(5).value)
                    : "⑥b 异常点行, got " + hit.tipRows.get(5).value;
            assert hit.tipRows.get(0).color.equals(color) : "⑥b 行色应为系列色";
            int cx1 = (int) Math.round(plot.x + cs.bandCenter(1) * plot.width);
            int gapX = (cx + cx1) / 2; // 两带间留白中点（0.7 命中区外）
            assert k.locateHover(gapX, plot.y + plot.height / 2) == null : "⑥b 带间留白不应命中";
            assert k.locateHover(0, 0) == null : "⑥b 绘图区外不应命中";

            // ⑥b-2（评审轻微-9）hover 图元高亮：hover 箱为提亮色，邻箱保持原色
            k.hoverCategory = 1;
            BufferedImage imgHv1 = render(k);
            Color hiBox = org.swelement.core.ElementTheme.lighten(color, 0.2f);
            assert colorNear(imgHv1, cx1, plotY(vs, plot, 11d), hiBox)
                    : "⑥b-2 hover 箱描边/中位线应为提亮色";
            assert colorNear(img, cx, yMed, color) : "⑥b-2 非 hover 箱应保持原色";
            k.hoverCategory = -1;

            // ⑥b-3（评审中-12）单类目全绘图区命中：不再有 0.7 系数两侧死区
            BoxPlotData dOne = new BoxPlotData();
            dOne.add("单", 1, 2, 3, 4, 5);
            AstBoxPlotChart kOne = new AstBoxPlotChart(dOne);
            kOne.setSize(480, 320);
            render(kOne);
            Rectangle plotOne = kOne.lastPlotRect();
            HoverInfo hL = kOne.locateHover(plotOne.x + 2, plotOne.y + plotOne.height / 2);
            assert hL != null && hL.category == 0 : "单类目左缘应命中（评审中-12 死区回归）";
            HoverInfo hR = kOne.locateHover(plotOne.x + plotOne.width - 3, plotOne.y + plotOne.height / 2);
            assert hR != null && hR.category == 0 : "单类目右缘应命中";

            // ⑥c listener→tween 接线：数据变更应驱动 A_TWEEN（禁动画下 go 同步落 1）
            BoxPlotData d2 = new BoxPlotData();
            AstBoxPlotChart k2 = new AstBoxPlotChart(d2);
            k2.setSize(480, 320);
            render(k2);
            d2.add("子", 1, 2, 3, 4, 5);
            assert k2.anim.getProgress(A_TWEEN) == 1f : "⑥c 数据变更应驱动 tween 通道";
            k2.setBoxPlotData(null);
            assert k2.getBoxPlotData() == null : "⑥c null=清空";
            render(k2); // 空数据绘制安全
            render(new AstBoxPlotChart()); // 空构造安全

            // ⑥d 长序列错峰相位按类目数归一（T4 修复教训）：enter=1（禁动画全量）时末箱必须可见。
            // （固定 0.05 步进下 i≥28 恒 0 → 第 29 箱起永久不绘制；箱线类目无界，静默丢数据）
            BoxPlotData d60 = sampleMany(60);
            AstBoxPlotChart k60 = new AstBoxPlotChart(d60);
            k60.setSize(480, 320);
            BufferedImage img60 = render(k60);
            Rectangle plot60 = k60.lastPlotRect();
            CategoryScale cs60 = new CategoryScale(60);
            double[] dm60 = k60.domainForTest();
            LinearScale vs60 = tickAlignedScale(dm60[0], dm60[1]); // 与 paintPlot 同源（域对齐）
            BoxPlotData.BoxItem last = d60.getItem(59);
            int cxLast = (int) Math.round(plot60.x + cs60.bandCenter(59) * plot60.width);
            int yMedLast = plotY(vs60, plot60, last.getMedian());
            assert colorNear(img60, cxLast, yMedLast, k60.seriesColor())
                    : "⑥d 长序列末箱中位线应可见（错峰相位按类目数归一）";

            // ⑦ 系列/须线 token 可解析（文字对比度四主题矩阵由 super.selfCheck() ⑦ 覆盖）
            assert color != null && whisker != null : "⑦ 系列色/须线 token 应可解析";
            // Wave3 ⑥ N12：须线墨对图表面 ≥3:1（1.4.11；borderLighter 原值 1.16:1）
            assertContrast(whisker, bg, "AstBoxPlotChart 须线 on 图表面 (1.4.11)", 3.0f);

            // ⑧（V5 T1）退化域设防：全等值五数（全域极值相等，pad=0）渲染不抛异常，且 Y 轴
            //    刻度文字不被左缘裁掉（绘图区左侧带内存在 axisTextColor 文字像素）
            BoxPlotData dEq = new BoxPlotData();
            dEq.add("等", 7, 7, 7, 7, 7); // 退化箱合法（BoxPlotData 边界用例同款）
            AstBoxPlotChart keq = new AstBoxPlotChart(dEq);
            keq.setSize(480, 320);
            BufferedImage imgeq = render(keq); // 全等值渲染不抛异常
            double[] dmeq = keq.domainForTest();
            assert dmeq[1] - dmeq[0] >= 1d : "⑧ 全等值域应设防为 lo+1, got ["
                    + dmeq[0] + "," + dmeq[1] + "]";
            Rectangle ploteq = keq.lastPlotRect();
            Color tickText = axisTextColor(theme());
            int textInk = 0;
            for (int y = ploteq.y; y < ploteq.y + ploteq.height && textInk == 0; y++) {
                for (int x = 0; x < ploteq.x; x++) {
                    int px = imgeq.getRGB(x, y);
                    if (((px >>> 24) & 0xFF) < 200) continue;
                    int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                    if (Math.abs(r - tickText.getRed()) <= 40
                            && Math.abs(g - tickText.getGreen()) <= 40
                            && Math.abs(b - tickText.getBlue()) <= 40) { textInk++; break; }
                }
            }
            assert textInk > 0 : "⑧ Y 轴刻度文字应有像素（左缘不裁）";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstBoxPlotChart self-check OK");
    }

    /** 4 类目样例：甲（2 异常点）/乙/丙（1 异常点）/丁，五数严格递增。 */
    private BoxPlotData sample() {
        BoxPlotData d = new BoxPlotData();
        d.add("甲", 5, 8, 10, 13, 16);
        d.add("乙", 6, 9, 11, 14, 17);
        d.add("丙", 4, 7, 9, 12, 15);
        d.add("丁", 7, 10, 12, 15, 18);
        d.addOutlier("甲", 3d);
        d.addOutlier("甲", 19d);
        d.addOutlier("丙", 18d);
        return d;
    }

    /** n 类目确定性样例（五数有界递增、每 5 类目 1 异常点），长序列错峰断言用。 */
    private BoxPlotData sampleMany(int n) {
        BoxPlotData d = new BoxPlotData();
        for (int i = 0; i < n; i++) {
            double min = 10 + (i % 7);
            d.add("c" + i, min, min + 3, min + 5, min + 8, min + 11);
            if (i % 5 == 0) d.addOutlier("c" + i, min + 15);
        }
        return d;
    }

    /** 离屏渲染（先铺主题 fillBlank 底：箱体 α0.15 填充混合需要已知不透明背景——组件
     *  setOpaque(false)，透明底上混合结果 alpha&lt;200，像素断言不可行）。 */
    private BufferedImage render(AstBoxPlotChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            g.setColor(theme().getFillBlank());
            g.fillRect(0, 0, bi.getWidth(), bi.getHeight());
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** α 混合期望色（不透明底）：整数近似，±1 舍入差由断言 tol 覆盖。 */
    private static Color blend(Color src, Color bg, float a) {
        int al = Math.round(a * 255f);
        return new Color((src.getRed() * al + bg.getRed() * (255 - al)) / 255,
                (src.getGreen() * al + bg.getGreen() * (255 - al)) / 255,
                (src.getBlue() * al + bg.getBlue() * (255 - al)) / 255);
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

    /** 邻域存在命中（AstScatterChart 先例：圆形图元 AA 像素分散，单点探针不可靠）。 */
    private boolean hasColorNear(BufferedImage img, int x, int y, Color c, int radius) {
        for (int dy = -radius; dy <= radius; dy++)
            for (int dx = -radius; dx <= radius; dx++)
                if (colorNear(img, x + dx, y + dy, c, 40)) return true;
        return false;
    }

    private int countColorNear(BufferedImage img, int x, int y, Color c, int radius) {
        int n = 0;
        for (int dy = -radius; dy <= radius; dy++)
            for (int dx = -radius; dx <= radius; dx++)
                if (colorNear(img, x + dx, y + dy, c, 30)) n++;
        return n;
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstBoxPlotChart().selfCheck(); }
}
