package org.swelement.ui;

import org.swelement.chart.Candle;
import org.swelement.chart.CandleData;
import org.swelement.chart.CategoryScale;
import org.swelement.chart.ColorMode;
import org.swelement.chart.LinearScale;
import org.swelement.framework.util.AstMessages;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * K 线图（可视化 V4 spec）：OHLC 阴阳烛。影线 1px + 实体矩形（最小实体高 2px，
 * 保证 doji/平盘烛可见）；涨跌色走主题 token——{@link ColorMode#CHINA} 红涨绿跌
 * （涨=danger 跌=success），{@link ColorMode#INTERNATIONAL} 反转；烛宽 = 类目带宽
 * × 0.6 上限 16px；入场逐烛错峰渐入（相位 clamp(enter×1.4 − i×stagger)，
 * stagger = min(0.05, 0.4/n) 按类目数归一，漏斗先例），
 * 数据变更驱动基类 tween 通道。hover 类目命中 → 五行 tooltip（开/高/低/收 + 涨跌幅）。
 * <p>特化路线（AstScatterChart 同款）：数据走 {@link #setCandleData}（Candle 不可变
 * 值对象，所有变更经 {@code CandleData.add()} 自动通知），基类 ChartData data 字段
 * 闲置不用；布局/四动画通道/hover/tooltip 框架复用 {@link AstChart}。dataZoom 消费
 * （V4 T8/T9）：paint/locate/类目标签三处按缩放窗口子集过滤（AstLineChart 同纪律），
 * 值域/刻度保持全量。构造默认
 * 隐藏图例（单序列涨跌色无图例语义）。
 */
public class AstCandlestickChart extends AstChart {

    /** 烛体宽占类目带宽比例（ECharts/柱图同款 0.6）。 */
    private static final double CANDLE_BAND_RATIO = 0.6;
    /** 单烛最大宽（px），防爆宽。 */
    private static final int MAX_CANDLE_W = 16;
    /** 最小实体高（px）：doji/开=收 烛体不可为零高。 */
    private static final int MIN_BODY_H = 2;    /** 值域 padding 比例（ AstLineChart/AstScatterChart 同款）。 */
    private static final double DOMAIN_PAD = 0.08;

    private CandleData candles;
    private ColorMode colorMode = ColorMode.CHINA;

    /** 数据变更 → tween 过渡（基类通道；Candle 值对象变更必经 CandleData.add，通知不漏）。 */
    private final CandleData.CandleDataListener dataListener = new CandleData.CandleDataListener() {
        public void dataChanged() {
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    /**
     * 创建空数据 K 线图：隐藏图例（单序列语义），入场时长沿用基类 token 注册。
     */
    public AstCandlestickChart() {
        setLegendVisible(false);
        // enter 通道时长 = 基类 token 注册（getAnimSlow 慢档，评审中-4 收敛后基类即慢档，
        // 此前这里的显式覆写已冗余）
    }

    /**
     * 用指定行情数据创建 K 线图（委托 {@link #setCandleData} 挂监听并触发入场）。
     *
     * @param d K 线数据（null = 空态）
     */
    public AstCandlestickChart(CandleData d) {
        this();
        setCandleData(d);
    }

    /** K 线是 dataZoom 消费方（V5 T2 契约：支持者覆写 true，开启不抛）。 */
    @Override
    protected boolean supportsZoom() { return true; }

    // ==================== 公开 API ====================

    /** null = 清空（解挂监听）。非 null = 挂监听 + enter 入场（AstScatterChart 同款）。 */
    public void setCandleData(CandleData d) {
        if (candles != null) candles.removeListener(dataListener);
        candles = d;
        hideChartTip();
        if (candles != null) {
            candles.addListener(dataListener);
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    /**
     * 当前 K 线数据（可能为 null）。
     */
    public CandleData getCandleData() { return candles; }

    /** 涨跌配色模式（null 回退默认 CHINA，防后续比较歧义）。 */
    public void setColorMode(ColorMode m) {
        colorMode = m == null ? ColorMode.CHINA : m;
        repaint();
    }

    /**
     * 涨跌配色模式（CHINA 默认：涨 danger 红跌 success 绿；INTERNATIONAL 反之）。
     */
    public ColorMode getColorMode() { return colorMode; }

    // ==================== 涨跌色 ====================

    /** 涨跌色：CHINA 涨=danger 跌=success；INTERNATIONAL 反之（主题 token）。 */
    Color candleColor(Candle c) {
        boolean bull = c.isBull();
        if (colorMode == ColorMode.INTERNATIONAL) bull = !bull;
        return bull ? theme().getDanger() : theme().getSuccess();
    }

    // ==================== 值域 ====================

    /**
     * 值域：low/high 极值 ±8% padding；空数据返回 {0,1}（与 axisInsets/paintPlot 共用口径）；
     * 全等值数据（dmax−dmin &lt; 1e-12，pad=0）设防为 {dmin, dmin+1}——否则单刻度文字无左缘
     * 预算被裁掉（AstWaterfallChart hi=lo+1 先例，V5 T1）。
     */
    double[] domainForTest() {
        CandleData d = getCandleData();
        if (d == null || d.size() == 0) return new double[]{0d, 1d};
        double dmin = d.getMinLow(), dmax = d.getMaxHigh();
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
        // 左：值轴最宽刻度文字 + spaceXs（AstBarChart 同口径——只量末档会低估负号宽）
        int left = 0;
        CandleData d = getCandleData();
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
     * 绘制 K 线：类目遍历取缩放窗口子集 [from,to)（值域/刻度保持全量，y 轴不随窗口
     * 跳动）；逐烛按涨跌色绘制影线与实体（十字星退化为影线），逐烛错峰渐入（全量归一
     * stagger 保证长序列末项可见），hover 烛提亮。
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        CandleData d = getCandleData();
        if (d == null || d.size() == 0) return;
        // 缩放窗口（V4 T8）：类目遍历取窗口子集 [from,to)，bandCenter 仍用绝对索引；
        // 值域/类目刻度保持全量（缩略条需数据全貌，y 轴不随窗口跳动）——AstLineChart 同纪律
        int from = zoomStartIndex(d.size());
        int to = zoomEndIndex(d.size());
        double[] dm = domainForTest();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（首尾重叠修复）
        CategoryScale cs = new CategoryScale(d.size());
        paintYAxis(g2, plot, vs, ticks);
        paintXLabels(g2, plot, cs, d.getCategories().subList(from, to), from);
        paintXGridLines(g2, plot, cs, from, to); // 纵向网格线（窗口子集）
        float enter = Math.max(0f, Math.min(1f, enterP));
        int cw = candleW(cs, plot);
        // 错峰偏移按类目数归一（评审 T4 修复）：少量烛保持 0.05 步进原观感；大量烛偏移
        // 压缩为 0.4/n，保证 enter=1 时末项 phase = 1.4 − (n−1)×0.4/n ≥ 1.0——
        // 固定 0.05 步进下 i≥28 恒 0，第 29 根起永久不绘制（K 线类目无界，静默丢数据）
        float stagger = Math.min(0.05f, 0.4f / Math.max(1, d.size()));
        for (int i = from; i < to; i++) {
            Candle c = d.get(i);
            // 逐烛错峰渐入（漏斗先例）：相位 clamp(enter×1.4 − i×stagger)。
            // 绝对索引推进 + 全量归一 stagger：窗口子集相位单调不增，enter=1 时
            // 末窗烛 phase ≥ 1.0 恒可见（⑥d 长序列结论对任意窗口仍成立）
            float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * stagger));
            if (phase <= 0f) continue;
            Color color = candleColor(c);
            // 图元级 hover 高亮（评审轻微-9：漏斗/饼图提亮范式同款，基类 hoverCategory 驱动）
            if (i == hoverCategory) color = org.swelement.core.ElementTheme.lighten(color, 0.2f);
            int cx = (int) Math.round(plot.x + cs.bandCenter(i) * plot.width);
            int yHigh = plotY(vs, plot, c.getHigh());
            int yLow = plotY(vs, plot, c.getLow());
            // 影线 1px（缩放相位只作用于实体，影线全画——展开过渡 V1 简化）。
            // 用 fillRect 而非 drawLine：基类 createGraphics 开 AA，整数坐标 1px 线会被
            // 渲染成跨两列各 ~50% alpha 的混合（像素断言拿不到纯烛色，实测
            // 0x7F66C33A）；整数填充 coverage 精确、影线更锐利，视觉同为 1px 竖线。
            g2.setColor(color);
            g2.fillRect(cx, yHigh, 1, yLow - yHigh + 1);
            int yTop = plotY(vs, plot, Math.max(c.getOpen(), c.getClose()));
            int yBot = plotY(vs, plot, Math.min(c.getOpen(), c.getClose()));
            int h = Math.max(MIN_BODY_H, Math.round((yBot - yTop) * phase)); // 最小实体高 2px（doji 可见性）
            g2.fillRect(cx - cw / 2, yTop, cw, h);
        }
    }

    /**
     * 烛宽：类目带宽 × {@link #CANDLE_BAND_RATIO}，上限 {@link #MAX_CANDLE_W}，
     * 下限 1px（评审中-1：类目多时整数截断可为 0 → {@code fillRect(w=0)} 实体整体消失
     * 只剩影线；MIN_BODY_H 保证实体「至少 2px 高」，宽度需对等的可见性下限）。
     */
    int candleW(CategoryScale cs, Rectangle plot) {
        return Math.max(1, (int) Math.min(MAX_CANDLE_W, cs.bandExtent() * plot.width * CANDLE_BAND_RATIO));
    }

    /** 阳线色（ColorMode token）。 */
    Color upColor() { return colorMode == ColorMode.CHINA ? theme().getDanger() : theme().getSuccess(); }
    /** 阴线色（ColorMode token）。 */
    Color downColor() { return colorMode == ColorMode.CHINA ? theme().getSuccess() : theme().getDanger(); }

    /**
     * 滑块缩略渲染（W4-4/F7）：微缩阴阳烛——全量烛序列按 high/low 极值纵向映射，
     * 逐烛画影线（high→low 细线）+ 实体（open→close 粗线段），涨跌走 ColorMode token
     * （色带宽度内烛宽 = band/N，上限 3px；实体缺失时退化为影线）。
     */
    @Override
    protected void paintZoomThumb(Graphics2D g2, Rectangle band) {
        CandleData d = getCandleData();
        if (d == null || d.size() < 2) return;
        double dmin = d.getMinLow(), dmax = d.getMaxHigh();
        if (dmax - dmin < 1e-12) return;
        int n = d.size();
        double candleW = Math.max(1d, Math.min(3d, band.getWidth() / n));
        for (int i = 0; i < n; i++) {
            Candle c = d.get(i);
            double cx = band.x + band.getWidth() * (i + 0.5) / n;
            int yH = band.y + band.height - (int) ((c.getHigh() - dmin) / (dmax - dmin) * band.height);
            int yL = band.y + band.height - (int) ((c.getLow() - dmin) / (dmax - dmin) * band.height);
            boolean up = c.getClose() >= c.getOpen();
            Color col = up ? upColor() : downColor();
            g2.setColor(col);
            // 影线（high→low）
            g2.setStroke(new java.awt.BasicStroke(1f));
            g2.drawLine((int) cx, yH, (int) cx, yL);
            // 实体（open→close，宽 2px 粗线段）
            int yO = band.y + band.height - (int) ((c.getOpen() - dmin) / (dmax - dmin) * band.height);
            int yC = band.y + band.height - (int) ((c.getClose() - dmin) / (dmax - dmin) * band.height);
            if (Math.abs(yO - yC) >= 1) {
                g2.setStroke(new java.awt.BasicStroke(Math.max(1f, (float) candleW - 1f)));
                g2.drawLine((int) cx, Math.min(yO, yC), (int) cx, Math.max(yO, yC));
            }
        }
    }

    /**
     * 悬停定位：缩放窗口子集内取最近类目带中心（窗外位置吸附窗内最近类目），tooltip
     * 列开/高/低/收与相对开盘的涨跌幅（open=0 按 0 防除零，色随烛色）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；无数据/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        CandleData d = getCandleData();
        if (d == null || d.size() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        // 类目命中：最近带中心（AstBarChart 同模式）；缩放窗口（V4 T8）：遍历限窗口
        // 子集 [from,to)——与 paintPlot 同一窗口口径（T8 一致性纪律），窗外位置吸附窗口内最近类目
        CategoryScale cs = new CategoryScale(d.size());
        int from = zoomStartIndex(d.size());
        int to = zoomEndIndex(d.size());
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int i = from; i < to; i++) {
            double center = plot.x + cs.bandCenter(i) * plot.width;
            double dist = Math.abs(px - center);
            if (dist < best) { best = dist; cat = i; }
        }
        if (cat < 0) return null;
        Candle c = d.get(cat);
        Color color = candleColor(c);
        List<TipRow> rows = new ArrayList<TipRow>();
        rows.add(new TipRow(color, AstMessages.get("candlestick.open"), LinearScale.formatTick(c.getOpen(), 0.001d)));
        rows.add(new TipRow(color, AstMessages.get("candlestick.high"), LinearScale.formatTick(c.getHigh(), 0.001d)));
        rows.add(new TipRow(color, AstMessages.get("candlestick.low"), LinearScale.formatTick(c.getLow(), 0.001d)));
        rows.add(new TipRow(color, AstMessages.get("candlestick.close"), LinearScale.formatTick(c.getClose(), 0.001d)));
        // 涨跌幅行（相对开盘；open=0 按 0 处理防除零），色随烛色
        double pct = c.getOpen() == 0d ? 0d : (c.getClose() - c.getOpen()) / c.getOpen() * 100d;
        String pctText = (pct >= 0d ? "+" : "") + String.format(java.util.Locale.ROOT, "%.2f%%", pct);
        rows.add(new TipRow(color, AstMessages.get("candlestick.change"), pctText));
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
     * 断言自检（先全量复验基类 {@code selfCheck}）：阳/阴线实体与影线像素色、十字星
     * 退化、涨跌配色模式互换、缩放窗口、hover 行为与文字对比度等契约（禁动画确定性断言）。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // ⑦ 基类行为全量复验

        // 构造/断言全在禁动画区（历轮 A_ENTER 竞态教训：禁用下 go() 同步落终值，确定性）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstCandlestickChart k = new AstCandlestickChart(sample());
            k.setSize(480, 320);
            BufferedImage img = render(k);
            Rectangle plot = k.lastPlotRect();
            int n = k.getCandleData().size();
            CategoryScale cs = new CategoryScale(n);
            double[] dm = k.domainForTest();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 与 paintPlot 同源（域对齐）
            Candle up = k.getCandleData().get(0);   // 阳线 10→14
            Candle down = k.getCandleData().get(1); // 阴线 14→13
            Candle doji = k.getCandleData().get(3); // 十字星 17/17/15/19

            // ① 涨烛实体像素 = danger 色（实体中心采样）
            int cx0 = (int) Math.round(plot.x + cs.bandCenter(0) * plot.width);
            int yBody0 = plotY(vs, plot, (up.getOpen() + up.getClose()) / 2d);
            assert colorNear(img, cx0, yBody0, theme().getDanger()) : "① 涨烛实体应为 danger 色";

            // ② 跌烛实体像素 = success 色
            int cx1 = (int) Math.round(plot.x + cs.bandCenter(1) * plot.width);
            int yBody1 = plotY(vs, plot, (down.getOpen() + down.getClose()) / 2d);
            assert colorNear(img, cx1, yBody1, theme().getSuccess()) : "② 跌烛实体应为 success 色";

            // ③ 影线像素：阴线 high 顶端 y 处烛色（plotY 与绘制同函数，1px 线端点必中；
            //    该像素高于实体顶，只能来自影线）
            int yHigh1 = plotY(vs, plot, down.getHigh());
            assert colorNear(img, cx1, yHigh1, theme().getSuccess()) : "③ 影线顶端应有烛色像素";

            // ④ doji（开=收）：影线 + 最小实体高 2px 均可见
            int cx3 = (int) Math.round(plot.x + cs.bandCenter(3) * plot.width);
            int yHigh3 = plotY(vs, plot, doji.getHigh());
            int yBody3 = plotY(vs, plot, doji.getOpen());
            assert colorNear(img, cx3, yHigh3, theme().getDanger()) : "④ doji 影线应可见";
            // 探针取实体最右列（cx3+烛宽/2−1）：避开中央影线，只有实体绘制才能命中
            int candleW = candleW(cs, plot);
            assert colorNear(img, cx3 + candleW / 2 - 1, yBody3, theme().getDanger())
                    : "④ doji 实体（最小 2px）应可见";

            // ④b 烛宽上限 16px：实体中线水平扫描，烛色连续像素恰为 16
            int rowW = 0;
            for (int x = cx0 - 24; x <= cx0 + 24; x++) {
                if (colorNear(img, x, yBody0, theme().getDanger())) rowW++;
            }
            assert rowW == MAX_CANDLE_W : "④b 烛宽应为上限 16px, got " + rowW;

            // ⑤ INTERNATIONAL 切换：涨烛变 success、跌烛变 danger
            k.setColorMode(ColorMode.INTERNATIONAL);
            assert k.getColorMode() == ColorMode.INTERNATIONAL : "⑤ 模式读写";
            img = render(k);
            assert colorNear(img, cx0, yBody0, theme().getSuccess()) : "⑤ INTERNATIONAL 涨烛应为 success";
            assert colorNear(img, cx1, yBody1, theme().getDanger()) : "⑤ INTERNATIONAL 跌烛应为 danger";
            k.setColorMode(null); // null 回退默认 CHINA
            assert k.getColorMode() == ColorMode.CHINA : "⑤ null 回退 CHINA";

            // ⑥ hover：类目命中 → 五行 tooltip（开/高/低/收 + 涨跌幅），标题=类目名
            img = render(k);
            HoverInfo hit = k.locateHover(cx1, plot.y + plot.height / 2);
            assert hit != null : "⑥ 带内应命中";
            assert hit.category == 1 : "⑥ 命中类目应为 1, got " + hit.category;
            assert "周二".equals(hit.tipTitle) : "⑥ tooltip 标题应为类目名, got " + hit.tipTitle;
            assert hit.tipRows.size() == 5 : "⑥ tooltip 应五行（OHLC+涨跌幅）, got " + hit.tipRows.size();
            assert AstMessages.get("candlestick.open").equals(hit.tipRows.get(0).name)
                    && hit.tipRows.get(0).value.equals(LinearScale.formatTick(down.getOpen(), 0.001d)) : "⑥ 开行";
            assert AstMessages.get("candlestick.high").equals(hit.tipRows.get(1).name)
                    && hit.tipRows.get(1).value.equals(LinearScale.formatTick(down.getHigh(), 0.001d)) : "⑥ 高行";
            assert AstMessages.get("candlestick.low").equals(hit.tipRows.get(2).name)
                    && hit.tipRows.get(2).value.equals(LinearScale.formatTick(down.getLow(), 0.001d)) : "⑥ 低行";
            assert AstMessages.get("candlestick.close").equals(hit.tipRows.get(3).name)
                    && hit.tipRows.get(3).value.equals(LinearScale.formatTick(down.getClose(), 0.001d)) : "⑥ 收行";
            assert AstMessages.get("candlestick.change").equals(hit.tipRows.get(4).name)
                    && hit.tipRows.get(4).value.equals("-7.14%") : "⑥ 涨跌幅行, got " + hit.tipRows.get(4).value;
            assert hit.tipRows.get(0).color.equals(theme().getSuccess()) : "⑥ 行色应为烛色（跌=success）";
            assert k.locateHover(0, 0) == null : "⑥ 绘图区外不应命中";

            // ⑥g（评审轻微-9）hover 图元高亮：hoverCategory=1 → 该烛为提亮色，邻烛保持原色
            k.hoverCategory = 1;
            BufferedImage imgHv = render(k);
            Color hiCandle = org.swelement.core.ElementTheme.lighten(theme().getSuccess(), 0.2f);
            assert colorNear(imgHv, cx1, yBody1, hiCandle) : "⑥g hover 烛应为提亮色";
            assert colorNear(imgHv, cx0, yBody0, theme().getDanger()) : "⑥g 非 hover 烛应保持原色";
            k.hoverCategory = -1;

            // ⑥b listener→tween 接线：数据变更应驱动 A_TWEEN（禁动画下 go 同步落 1）
            CandleData d2 = new CandleData(java.util.Arrays.asList("甲", "乙"));
            AstCandlestickChart k2 = new AstCandlestickChart(d2);
            k2.setSize(480, 320);
            render(k2);
            d2.add(new Candle(1, 2, 0.5, 1.5));
            assert k2.anim.getProgress(A_TWEEN) == 1f : "⑥b 数据变更应驱动 tween 通道";
            k2.setCandleData(null);
            assert k2.getCandleData() == null : "⑥b null=清空";
            render(k2); // 空数据绘制安全

            // ⑥c 空构造安全
            render(new AstCandlestickChart());

            // ⑥d 长序列错峰相位按类目数归一：enter=1（禁动画全量）时末烛必须可见。
            // （修复前相位 = clamp(1.4 − i×0.05)，i≥28 恒 0 → 第 29 根起永久不绘制——
            //   K 线类目无界，季度日线量级即静默丢数据）
            CandleData d60 = sampleMany(60);
            AstCandlestickChart k60 = new AstCandlestickChart(d60);
            k60.setSize(480, 320);
            BufferedImage img60 = render(k60);
            Rectangle plot60 = k60.lastPlotRect();
            CategoryScale cs60 = new CategoryScale(60);
            double[] dm60 = k60.domainForTest();
            LinearScale vs60 = tickAlignedScale(dm60[0], dm60[1]); // 与 paintPlot 同源（域对齐）
            Candle last = d60.get(59);
            int cxLast = (int) Math.round(plot60.x + cs60.bandCenter(59) * plot60.width);
            int yBodyLast = plotY(vs60, plot60, (last.getOpen() + last.getClose()) / 2d);
            assert colorNear(img60, cxLast, yBodyLast,
                    last.isBull() ? theme().getDanger() : theme().getSuccess())
                    : "⑥d 长序列末烛应可见（错峰相位按类目数归一）";

            // ⑥f（评审中-1）烛宽下限 1px：类目极多（带宽×0.6 < 1）时旧实现整数截断为 0 →
            //    fillRect(w=0) 实体整体消失只剩影线；修复后烛宽恒 ≥ 1
            CandleData d400 = sampleMany(400);
            AstCandlestickChart k400 = new AstCandlestickChart(d400);
            k400.setSize(480, 320);
            render(k400);
            assert k400.candleW(new CategoryScale(400), k400.lastPlotRect()) >= 1
                    : "⑥f 烛宽应有 1px 下限（类目多时不得截断为 0）";

            // ⑥e（V4 T9 修复）缩放窗口：paint/locate/类目标签三处一致的窗口过滤（T8 纪律）。
            // 12 烛开 zoom [0.25,0.75] → 窗口 [3,9) 恰 6 烛：逐烛实体探针计数，窗口外列
            // 无烛色墨水；locate 窗外位置吸附窗口内；zoom 关闭回归全量。
            CandleData dz = sampleMany(12);
            AstCandlestickChart kz = new AstCandlestickChart(dz);
            // ⑥e-0（V5 T2）消费方契约：K 线支持 zoom——setZoomEnabled(true) 不抛
            boolean zoomThrew = false;
            try { kz.setZoomEnabled(true); } catch (IllegalArgumentException e) { zoomThrew = true; }
            assert !zoomThrew : "K 线应支持 zoom（setZoomEnabled(true) 不抛）";
            kz.getZoom().setRange(0.25, 0.75);
            kz.setSize(480, 320);
            BufferedImage imgz = render(kz);
            assert kz.zoomStartIndex(12) == 3 && kz.zoomEndIndex(12) == 9
                    : "⑥e 窗口 [0.25,0.75]×12 → [3,9), got ["
                      + kz.zoomStartIndex(12) + "," + kz.zoomEndIndex(12) + ")";
            CategoryScale csz = new CategoryScale(12);
            double[] dmz = kz.domainForTest(); // 全量域（不随窗口收缩，y 探针两态通用）
            LinearScale vsz = tickAlignedScale(dmz[0], dmz[1]); // 与 paintPlot 同源（域对齐）
            Rectangle plotz = kz.lastPlotRect();
            int drawn = 0;
            for (int i = 0; i < 12; i++) {
                Candle ci = dz.get(i);
                int cxi = (int) Math.round(plotz.x + csz.bandCenter(i) * plotz.width);
                boolean bodyInk = colorNear(imgz, cxi, plotY(vsz, plotz,
                        (ci.getOpen() + ci.getClose()) / 2d), kz.candleColor(ci));
                if (bodyInk) drawn++;
                if (i >= 3 && i < 9) assert bodyInk : "⑥e 窗口内烛 " + i + " 应绘制";
                else assert !bodyInk : "⑥e 窗口外烛 " + i + " 不应绘制";
            }
            assert drawn == 6 : "⑥e 绘制烛数应=窗口内数量 6, got " + drawn;
            // locate 一致（与 paintPlot 同窗口口径）：窗外带中心命中吸附窗口内、窗内命中绝对索引
            HoverInfo hitOut = kz.locateHover(
                    (int) Math.round(plotz.x + csz.bandCenter(1) * plotz.width),
                    plotz.y + plotz.height / 2);
            assert hitOut != null && hitOut.category >= 3 && hitOut.category < 9
                    : "⑥e 窗外位置命中应吸附窗口内, got "
                      + (hitOut == null ? "null" : String.valueOf(hitOut.category));
            HoverInfo hitIn = kz.locateHover(
                    (int) Math.round(plotz.x + csz.bandCenter(5) * plotz.width),
                    plotz.y + plotz.height / 2);
            assert hitIn != null && hitIn.category == 5 : "⑥e 窗口内应命中绝对类目 5, got "
                    + (hitIn == null ? "null" : String.valueOf(hitIn.category));
            // zoom 关闭回归：窗外烛恢复（滑块带撤除 → plot 回升，探针按关闭后布局重取）
            kz.setZoomEnabled(false);
            Rectangle plotOff = kz.lastPlotRect();
            Candle cout = dz.get(1);
            assert colorNear(render(kz),
                    (int) Math.round(plotOff.x + csz.bandCenter(1) * plotOff.width),
                    plotY(vsz, plotOff, (cout.getOpen() + cout.getClose()) / 2d),
                    kz.candleColor(cout)) : "⑥e 关闭 zoom 应恢复窗外烛";

            // ⑦ 涨跌 token 可解析（文字对比度四主题矩阵由 super.selfCheck() ⑦ 覆盖）
            assert theme().getDanger() != null && theme().getSuccess() != null : "⑦ 涨跌 token 应可解析";

            // ⑧（V5 T1）退化域设防：全等值 OHLC（dmax−dmin=0）渲染不抛异常，且 Y 轴
            //    刻度文字不被左缘裁掉（绘图区左侧带内存在 axisTextColor 文字像素）
            CandleData dEq = new CandleData(java.util.Arrays.asList("平一", "平二", "平三"));
            dEq.addAll(java.util.Arrays.asList(
                    new Candle(10, 10, 10, 10),
                    new Candle(10, 10, 10, 10),
                    new Candle(10, 10, 10, 10)));
            AstCandlestickChart keq = new AstCandlestickChart(dEq);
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

        System.out.println("AstCandlestickChart self-check OK");
    }

    /** 4 根样例：阳线 / 阴线 / 阳线 / 十字星（开=收）。 */
    private CandleData sample() {
        CandleData d = new CandleData(java.util.Arrays.asList("周一", "周二", "周三", "周四"));
        d.addAll(java.util.Arrays.asList(
                new Candle(10, 15, 9, 14),
                new Candle(14, 16, 12, 13),
                new Candle(13, 18, 11, 17),
                new Candle(17, 19, 15, 17)));
        return d;
    }

    /** n 根确定性样例（阴阳交替、值域有界），长序列错峰断言用。 */
    private CandleData sampleMany(int n) {
        List<String> cats = new ArrayList<String>();
        List<Candle> cs = new ArrayList<Candle>();
        for (int i = 0; i < n; i++) {
            cats.add("c" + i);
            double open = 10 + (i % 10);
            boolean bull = i % 2 == 0;
            double close = bull ? open + 5 : open - 3;
            cs.add(new Candle(open, Math.max(open, close) + 2, Math.min(open, close) - 2, close));
        }
        CandleData d = new CandleData(cats);
        d.addAll(cs);
        return d;
    }

    private BufferedImage render(AstCandlestickChart c) {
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

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstCandlestickChart().selfCheck(); }
}
