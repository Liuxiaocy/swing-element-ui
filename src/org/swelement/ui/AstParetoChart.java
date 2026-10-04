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
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.swelement.framework.util.AstMessages;

/**
 * 帕累托图（P2-C，设计文档 {@code docs/superpowers/specs/2026-09-24-pareto-design.md}）：
 * 质量柏拉图——不良类目按频次<b>稳定降序</b>柱（同值保持调用序）+ 累积百分比折线 +
 * 80% 参考虚线。V1 范围裁定：组件<b>自包含</b>——右轴为<b>固定 0-100% 累积刻度</b>
 * （帕累托行业标准），自绘右轴不依赖通用 series→axis 双轴机制（第二个真实双轴消费者
 * 出现时再立项，YAGNI）。
 * <p>结构沿用 {@link AstControlChart} 自治先例：extends AstChart、paintPlot 自绘
 * （轴/网格/刻度/参考线/系列/hover 标记），danger 派生墨
 * {@code ensureContrast(danger, fillBlank, 3.0)} 单点 helper（基类 refLineInk 为 private，
 * 子类同式自派）、primary 派生柱墨同口径；离屏渲染式 selfCheck。
 * <p>图例/轴标注经 P1-E AstMessages（i18n 框架首个消费者）：左轴"频次"= 单系列名
 * （走基类图例机制，AstControlChart 系列名进图例同款）；右轴顶"累积%"= caption 直绘
 * （基类 setAxisNames 只支持左/下名称带，右轴标注无位可占）。
 * 注（V1 i18n 时机）：系列名在 setParetoData 时一次性取 AstMessages 写入 ChartData
 * （基类图例数据源），右轴标注则每次绘制现取——setLocale 后重绘会出现图例旧语言 /
 * 右轴新语言的过渡混合态（AstMessages V1 语义：已渲染组件不自动刷新，V2 全局监听统一解决）。
 * 基类 plot 矩形只含左/下轴标注边距（axisInsets 契约 Point(left, bottom)），右轴刻度带
 * 由 paintPlot 在自身内部收缩绘图区预留（零风险方案：外层 plot 保持基类原样，
 * hover 命中使用内层矩形，两者几何同源）。
 * <p>hover = 最近柱顶中心 12px 内命中（AstControlChart 最近样本点同款口径）：
 * tip 标题=类目名，行=频次值 / 占比% / 累积%。合计 0 时累积% 全 0 且累积线不画
 * （spec §2：线语义需非零分母），80% 参考线仍画（线语义独立于数据）。
 * dataZoom/刷选 V1 不启用（{@code hitTestBrush}/{@code brushPoints} 空实现）。
 * <p>不做（V2+）：通用双轴机制、"关键少数"高亮（≤80% 累积前 N 类自动着色）、多系列 Pareto。
 */
public class AstParetoChart extends AstChart {

    /** 累积线宽（px）：与 AstLineChart/AstControlChart 同款 2px。 */
    private static final int LINE_W = 2;
    /** 累积线数据点半径（px）：数据点小圆。 */
    private static final int DOT_R = 3;
    /** hover 命中阈值（px）：最近柱顶中心 12px 内（AstControlChart 同款）。 */
    private static final double HOVER_R = 12;
    /** 柱宽占类目带比例：band×0.6 居中（AstBarChart 同款占比）。 */
    private static final double BAR_BAND_RATIO = 0.6;
    /** 右轴固定刻度（%）：0-100 恒定，帕累托行业标准。 */
    private static final int[] RIGHT_TICKS = {0, 25, 50, 75, 100};
    /** 80% 参考线位置（右轴刻度）。 */
    private static final double PARETO_LINE_PCT = 80;
    /** 左轴上边距比例：数据最大值 ×1.05。 */
    private static final double TOP_PAD = 1.05;
    /** 80% 参考线描边：1px 虚线 4/4（基类 REF_DASH_STROKE 同式，private 故自备）。 */
    private static final Stroke PARETO_DASH = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{4f, 4f}, 0f);
    private static final Stroke LINE_STROKE = new BasicStroke(LINE_W,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** 排序后类目名（稳定降序；唯一数据入口缓存）。 */
    private String[] names;
    /** 排序后频次值（与 names 同序）。 */
    private double[] values;
    /** 累积百分比（升序 0-100；合计 0 → 全 0）。 */
    private double[] cumulative;
    /** 频次合计（0 = 累积线不画）。 */
    private double total;
    /** 最近一次绘制的内层绘图区矩形（右轴带已收缩；包私有，自检与 hover 同源）。 */
    private Rectangle innerPlot;

    /**
     * 创建空数据帕累托图（{@code setParetoData} 为唯一数据入口）。
     */
    public AstParetoChart() { }

    // ==================== 公开 API ====================

    /**
     * 设置帕累托数据（唯一数据入口）：names/values 非 null、等长、至少 1 项、
     * 值全有限且 ≥ 0（频次/数量语义，负值无意义），违反即
     * {@link IllegalArgumentException} 且消息附参数名/长度/下标与值。
     * 内部按值<b>稳定降序</b>（同值保持调用序），显示顺序即排序后顺序；
     * 累积% {@code cum_i = Σ_{j≤i} v_j / Σv × 100}（合计 0 → 全 0）。
     * 构造 ChartData（类目=排序后类目名、单系列名=频次 i18n 键）驱动基类图例与 tween。
     */
    public void setParetoData(String[] names, double[] values) {
        if (names == null) throw new IllegalArgumentException("names cannot be null");
        if (values == null) throw new IllegalArgumentException("values cannot be null");
        if (names.length != values.length)
            throw new IllegalArgumentException(
                    "names size " + names.length + " != values size " + values.length);
        if (names.length < 1)
            throw new IllegalArgumentException("at least 1 item required: names size " + names.length);
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i]))
                throw new IllegalArgumentException(
                        "values must be finite: values[" + i + "]=" + values[i]);
            if (values[i] < 0)
                throw new IllegalArgumentException(
                        "values[" + i + "] must be >= 0: " + values[i]);
        }
        // 稳定降序：插入排序按值降序（相等不换位 → 同值保持调用序）
        Integer[] order = new Integer[values.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        for (int i = 1; i < order.length; i++) {
            for (int j = i; j > 0 && values[order[j - 1]] < values[order[j]]; j--) {
                Integer t = order[j - 1];
                order[j - 1] = order[j];
                order[j] = t;
            }
        }
        int n = order.length;
        this.names = new String[n];
        this.values = new double[n];
        total = 0;
        for (int k = 0; k < n; k++) {
            this.names[k] = names[order[k]];
            this.values[k] = values[order[k]];
            total += values[k];
        }
        cumulative = new double[n];
        double run = 0;
        for (int k = 0; k < n; k++) {
            run += values[k];
            cumulative[k] = total > 0 ? run / total * 100.0d : 0.0d;
        }
        List<String> cats = new ArrayList<String>(n);
        cats.addAll(Arrays.asList(this.names));
        ChartData d = new ChartData(cats);
        d.addSeries(new Series(AstMessages.get("pareto.legend.count"), this.values));
        setChartData(d);
        // a11y 最小语义（B4）：数据变化同步 AccessibleName（数据摘要，屏幕阅读器可感知）。
        javax.accessibility.AccessibleContext ac = getAccessibleContext();
        if (ac != null && n > 0) ac.setAccessibleName(AstMessages.getFmt("pareto.accessible.summary",
                String.valueOf(n), this.names[0], LinearScale.formatTick(this.values[0], 0.001d)));
        repaint();
    }

    /** 排序后类目名副本（稳定降序；未设置过为 null）。 */
    public String[] getNames() {
        return names == null ? null : names.clone();
    }

    /** 排序后频次值副本（与 {@link #getNames()} 同序；未设置过为 null）。 */
    public double[] getValues() {
        return values == null ? null : values.clone();
    }

    /** 累积百分比副本（升序 0-100，长度 n；合计 0 → 全 0；未设置过为 null）。 */
    public double[] getCumulativePercents() {
        return cumulative == null ? null : cumulative.clone();
    }

    /** 当前是否处于帕累托柱 hover 命中态（selfCheck / 查询用）。 */
    public boolean isParetoHover() {
        return hoverCategory >= 0 && names != null && hoverCategory < names.length;
    }

    // ==================== 内部 ====================

    /**
     * 左轴值域：[0, max×1.05]（Pareto 柱零基线，上留 5% 边距；max≤0 时退化 1 防
     * 零宽域），用户参考线经 foldReferenceDomain 并入（下界钳回 0 保零基线）。
     */
    private double[] valueDomain() {
        double max = 0;
        if (values != null) {
            for (double v : values) max = Math.max(max, v);
        }
        double[] dm = foldReferenceDomain(new double[]{0d, Math.max(1d, max * TOP_PAD)});
        return new double[]{Math.max(0d, dm[0]), dm[1]};
    }

    /** primary 派生柱墨（非文本图形 ≥3:1）——AstChart.refLineInk 同式（private，子类自派）。 */
    private Color primaryInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /** danger 派生墨（累积线/80% 线，非文本图形 ≥3:1）——基类 refLineInk 同式自派。 */
    private Color dangerInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    /** 右轴刻度带宽度：最宽刻度文本（"100"）+ 一格间距。 */
    private int rightBandWidth(FontMetrics fm) {
        int w = 0;
        for (int t : RIGHT_TICKS) w = Math.max(w, fm.stringWidth(String.valueOf(t)));
        return w + theme().getSpaceXs();
    }

    /** 累积百分比 → 绘图区像素 y（右轴固定 0-100 映射，与 paintPlot 同源）。 */
    private int yForPct(Rectangle inner, double pct) {
        return (int) Math.round(inner.y + inner.height * (1d - pct / 100.0d));
    }

    // ==================== 绘制 ====================

    /**
     * 轴边距：左 = 左值轴全部刻度最宽格式化串 + 一格间距，底 = 单行类目标签带
     * （右轴刻度带由 paintPlot 内层收缩预留，不进本边距）。
     *
     * @param capFm caption 字体量测
     * @return (left, bottom) 边距（px）
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 与 AstControlChart 同式：左轴全部刻度取最宽 + 一格间距；底部类目标签带一行
        int left = 0;
        if (values != null && values.length > 0) {
            double[] dm = valueDomain();
            double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
            if (ticks.length > 1) {
                double step = ticks[1] - ticks[0];
                for (double t : ticks) {
                    left = Math.max(left, capFm.stringWidth(LinearScale.formatTick(t, step)));
                }
                left += theme().getSpaceXs();
            }
        }
        return new Point(left, capFm.getHeight() + theme().getSpaceXs());
    }

    /**
     * 绘制帕累托图：内层矩形收缩预留右轴刻度带后，画降序柱（primary）+ 累积百分比
     * 折线（danger 色，右轴 0~100% 域）+ 左/右双轴刻度；入场柱高生长。
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        if (names == null || names.length < 1) return; // 空数据：绘图区空（安全渲染）
        FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        // 右轴刻度带：基类 plot 只含左/下轴边距（axisInsets 契约无右值），在此收缩预留
        // ——零风险方案：外层 plot 原样，内层矩形承载全部图元与 hover 几何（同源缓存）
        int rightBand = rightBandWidth(capFm);
        innerPlot = new Rectangle(plot.x, plot.y,
                Math.max(1, plot.width - rightBand), Math.max(1, plot.height));
        Rectangle inner = innerPlot;
        CategoryScale cs = new CategoryScale(names.length);
        double[] dm = valueDomain();
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 域对齐 nice 刻度（AstLineChart 同款）
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        paintYAxis(g2, inner, vs, ticks);          // 左轴：横向网格 + 底部轴线 + 频次刻度
        paintRightAxis(g2, inner, capFm);          // 右轴：轴线 + 0/25/50/75/100 + 顶部"累积%"
        paintXCategoryLabels(g2, inner, cs, capFm); // 类目标签（水平居中、超宽省略号）
        paintReferenceLines(g2, inner, vs, enterP); // 用户参考线（P1-D① API，AstControlChart 同位：轴/标签后、系列前）
        paintParetoLine80(g2, inner, capFm);       // 80% 参考虚线 + 右端 "80%"（线语义独立）
        float enter = Math.max(0f, Math.min(1f, enterP));
        boolean clipEnter = enter < 1f;
        if (clipEnter) {
            // 入场=自左向右揭示（轴/网格/参考线不参与，已画完——AstControlChart 同式）
            g2 = (Graphics2D) g2.create();
            g2.clip(new Rectangle(inner.x, inner.y, (int) (inner.width * enter), inner.height));
        }
        paintBars(g2, inner, cs, vs);
        paintCumulative(g2, inner, cs);
        if (clipEnter) g2.dispose();
        paintHoverMarker(g2, inner, cs, vs);
    }

    /** 右轴（累积%）：右缘竖轴线 + 固定刻度 0/25/50/75/100 + 顶部轴标注"累积%"。 */
    private void paintRightAxis(Graphics2D g2, Rectangle inner, FontMetrics fm) {
        int ax = inner.x + inner.width;
        g2.setFont(theme().getFontCaption());
        g2.setColor(theme().getBorderLighter()); // 轴线与网格同档（评审批 D 惯例）
        g2.drawLine(ax, inner.y, ax, inner.y + inner.height);
        g2.setColor(axisTextColor(theme()));
        int gap = theme().getSpaceXs();
        for (int p : RIGHT_TICKS) {
            int py = yForPct(inner, p);
            g2.drawString(String.valueOf(p), ax + gap, py + fm.getAscent() / 2f - 1f);
        }
        // 顶部轴标注（右轴顶，与刻度同带左对齐）；上方无空间（贴组件顶）则跳过
        String label = AstMessages.get("pareto.legend.cumulative");
        int ty = inner.y - theme().getSpaceXs() - fm.getDescent();
        if (ty - fm.getAscent() >= 0) {
            g2.drawString(label, ax + gap, ty);
        }
    }

    /** X 轴类目标签：带内水平居中，超带宽省略号截断（AstSelect.ellipsize 项目统一公式）。 */
    private void paintXCategoryLabels(Graphics2D g2, Rectangle inner, CategoryScale cs, FontMetrics fm) {
        g2.setFont(theme().getFontCaption());
        g2.setColor(axisTextColor(theme()));
        int y = inner.y + inner.height + theme().getSpaceXs() + fm.getAscent();
        int maxW = Math.max(1, (int) (cs.bandExtent() * inner.width));
        for (int i = 0; i < names.length; i++) {
            String shown = AstSelect.ellipsize(fm, names[i], maxW);
            int lw = fm.stringWidth(shown);
            float cx = (float) (inner.x + cs.bandCenter(i) * inner.width);
            g2.drawString(shown, cx - lw / 2f, y);
        }
    }

    /** 80% 参考线：右轴 80% 高度横贯虚线（1px danger 派生墨）+ 右端 "80%" 文本。 */
    private void paintParetoLine80(Graphics2D g2, Rectangle inner, FontMetrics fm) {
        int y = yForPct(inner, PARETO_LINE_PCT);
        g2.setColor(dangerInk());
        g2.setStroke(PARETO_DASH);
        g2.drawLine(inner.x, y, inner.x + inner.width, y);
        g2.setFont(theme().getFontCaption());
        String s = "80%";
        int tw = fm.stringWidth(s);
        g2.setColor(axisTextColor(theme())); // 文本 AA 由 axisTextColor 保证（≥4.5）
        boolean above = y - theme().getSpaceXs() - fm.getDescent() >= inner.y;
        int ty = above ? y - theme().getSpaceXs() - fm.getDescent()
                : y + fm.getAscent() + theme().getSpaceXs();
        g2.drawString(s, inner.x + inner.width - tw, ty);
    }

    /** 降序柱：band×0.6 居中、零基线、primary 派生墨；值经基类 tween 插值。 */
    private void paintBars(Graphics2D g2, Rectangle inner, CategoryScale cs, LinearScale vs) {
        List<double[]> ps = paintSeries(); // 经基类 tween 插值（数据变更平滑过渡）
        if (ps.isEmpty()) return;
        double[] arr = ps.get(0);
        int bottom = inner.y + inner.height;
        int barW = (int) Math.round(cs.bandExtent() * inner.width * BAR_BAND_RATIO);
        g2.setColor(primaryInk());
        for (int i = 0; i < arr.length && i < names.length; i++) {
            double v = arr[i];
            if (!(v > 0)) continue; // 0/NaN：零高柱无墨
            int top = plotY(vs, inner, v);
            int cx = (int) Math.round(inner.x + cs.bandCenter(i) * inner.width);
            g2.fillRect(cx - barW / 2, top, barW, Math.max(1, bottom - top));
        }
    }

    /**
     * 累积折线：柱顶中心（右轴映射）连线 danger 派生墨 2px + 数据点小圆；
     * 合计 0 不画（spec §2：累积语义需非零分母，API 仍返回全 0）。
     */
    private void paintCumulative(Graphics2D g2, Rectangle inner, CategoryScale cs) {
        if (total <= 0) return;
        Path2D.Float path = new Path2D.Float();
        for (int i = 0; i < names.length; i++) {
            double x = inner.x + cs.bandCenter(i) * inner.width;
            double y = yForPct(inner, cumulative[i]);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        g2.setColor(dangerInk());
        g2.setStroke(LINE_STROKE);
        g2.draw(path);
        for (int i = 0; i < names.length; i++) {
            int cx = (int) Math.round(inner.x + cs.bandCenter(i) * inner.width);
            int cy = yForPct(inner, cumulative[i]);
            g2.fillOval(cx - DOT_R, cy - DOT_R, DOT_R * 2, DOT_R * 2);
        }
    }

    /** hover 小圆（AstControlChart 惯例：fillBlank 外圈 + 柱墨内圈），钉在被命中柱顶中心。 */
    private void paintHoverMarker(Graphics2D g2, Rectangle inner, CategoryScale cs, LinearScale vs) {
        if (hoverCategory < 0 || hoverCategory >= names.length) return;
        int cx = (int) Math.round(inner.x + cs.bandCenter(hoverCategory) * inner.width);
        int cy = plotY(vs, inner, values[hoverCategory]);
        g2.setColor(theme().getFillBlank());
        g2.fillOval(cx - 4, cy - 4, 8, 8);
        g2.setColor(primaryInk());
        g2.fillOval(cx - 3, cy - 3, 6, 6);
    }

    // ==================== hover ====================

    /**
     * 悬停定位：内层矩形内最近柱顶中心 12px 命中，tooltip 列频次值、单项 % 与累积 %
     * （合计 0 时百分比行省略）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；无数据/未命中返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        if (names == null || names.length < 1) return null;
        Rectangle inner = innerPlot;
        if (inner == null || !inner.contains(px, py)) return null;
        CategoryScale cs = new CategoryScale(names.length);
        double[] dm = valueDomain();
        LinearScale vs = tickAlignedScale(dm[0], dm[1]); // 与 paintPlot 同源像素口径
        // 最近柱顶中心 12px 内命中（AstControlChart 最近样本点同款口径）
        int hit = -1;
        double best = HOVER_R;
        for (int i = 0; i < names.length; i++) {
            double dx = px - (inner.x + cs.bandCenter(i) * inner.width);
            double dy = py - plotY(vs, inner, values[i]);
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < best) {
                best = dist;
                hit = i;
            }
        }
        if (hit < 0) return null;
        List<TipRow> rows = new ArrayList<TipRow>();
        // 频次值：0.001 步长至多 3 位小数去尾零（AstLineChart 同口径）
        rows.add(new TipRow(primaryInk(), AstMessages.get("pareto.legend.count"),
                LinearScale.formatTick(values[hit], 0.001d)));
        if (total > 0) {
            rows.add(new TipRow(theme().getTextRegular(), "%", fmt1(values[hit] / total * 100.0d)));
        }
        // "累积%" 键值自带单位，值不再重复 % 号
        rows.add(new TipRow(dangerInk(), AstMessages.get("pareto.legend.cumulative"),
                fmt1(cumulative[hit])));
        return new HoverInfo(hit, 0, names[hit], rows); // tipTitle=类目名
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

    /** 定长一位小数（HALF_UP；BigDecimal 免默认地区小数点差异）。 */
    private static String fmt1(double x) {
        return new java.math.BigDecimal(x).setScale(1, java.math.RoundingMode.HALF_UP)
                .toPlainString();
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（先全量复验基类 {@code selfCheck}）：数据排序稳定性与累积百分比口径、
     * 降序柱与累积折线像素、右轴刻度带、hover 与能力对比度等契约（禁动画确定性断言）。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck(); // 基类行为全量复验

        // 注：禁用动画后再 setParetoData（AstControlChart 同款教训）——离屏渲染时 enter 已到 1
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstParetoChart chart = new AstParetoChart();
            chart.setSize(480, 320);

            // ⓪ 空数据安全 + 空态查询 API
            assert chart.getNames() == null : "未设数据时 names 应为 null";
            assert chart.getValues() == null : "未设数据时 values 应为 null";
            assert chart.getCumulativePercents() == null : "未设数据时累积应为 null";
            assert !chart.isParetoHover() : "未设数据时不应有 hover";
            render(chart); // 不抛异常即通过

            // ⓪b IAE 全套 ⑦（null/不等长/空数组/负值附下标/非有限——消息附 offending 值）
            boolean threw = false;
            try {
                chart.setParetoData(null, new double[]{1});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("names cannot be null");
            }
            assert threw : "null names 应抛 IAE";
            threw = false;
            try {
                chart.setParetoData(new String[]{"A"}, null);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("values cannot be null");
            }
            assert threw : "null values 应抛 IAE";
            threw = false;
            try {
                chart.setParetoData(new String[]{"A", "B"}, new double[]{1});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null
                        && e.getMessage().contains("names size 2 != values size 1");
            }
            assert threw : "不等长应抛 IAE 且附长度";
            threw = false;
            try {
                chart.setParetoData(new String[]{}, new double[]{});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("at least 1 item");
            }
            assert threw : "空数组应抛 IAE";
            threw = false;
            try {
                chart.setParetoData(new String[]{"A", "B", "C"}, new double[]{1, -3, 2});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("values[1] must be >= 0: -3");
            }
            assert threw : "负值应抛 IAE 且附下标与值, got "
                    + lastIae(chart, new String[]{"A", "B", "C"}, new double[]{1, -3, 2});
            threw = false;
            try {
                chart.setParetoData(new String[]{"A"}, new double[]{Double.NaN});
            } catch (IllegalArgumentException e) {
                threw = e.getMessage() != null && e.getMessage().contains("values must be finite");
            }
            assert threw : "NaN 应抛 IAE";

            // ⑧ i18n：两键非空且 ≠ key 本身（三包键已配）+ EN 探针（英文值逐字）
            String countKey = "pareto.legend.count";
            String cumKey = "pareto.legend.cumulative";
            String cnt = AstMessages.get(countKey);
            String cum = AstMessages.get(cumKey);
            assert cnt != null && !cnt.isEmpty() && !countKey.equals(cnt)
                    : "pareto.legend.count 应非空且 ≠ key 本身, got " + cnt;
            assert cum != null && !cum.isEmpty() && !cumKey.equals(cum)
                    : "pareto.legend.cumulative 应非空且 ≠ key 本身, got " + cum;
            Locale prevLocale = AstMessages.getLocale();
            try {
                AstMessages.setLocale(Locale.ENGLISH);
                assert "Frequency".equals(AstMessages.get(countKey))
                        : "en pareto.legend.count=Frequency, got " + AstMessages.get(countKey);
                assert "Cumulative %".equals(AstMessages.get(cumKey))
                        : "en pareto.legend.cumulative=Cumulative %, got " + AstMessages.get(cumKey);
            } finally {
                AstMessages.setLocale(prevLocale);
            }
            assert "频次".equals(AstMessages.get(countKey)) : "切回 zh 后 count 应为 频次";

            // ① 主样本（spec §2 示例）：数值语义——排序 / 累积手算 1e-9 / 副本防护
            chart.setParetoData(
                    new String[]{"划伤", "崩边", "沾污", "异物"},
                    new double[]{42, 27, 18, 7});
            assert Arrays.equals(chart.getNames(),
                    new String[]{"划伤", "崩边", "沾污", "异物"}) : "已降序输入应保持原序";
            double[] gv = chart.getValues();
            assert gv.length == 4 && gv[0] == 42 && gv[1] == 27 && gv[2] == 18 && gv[3] == 7
                    : "排序后值, got " + Arrays.toString(gv);
            double[] gc = chart.getCumulativePercents();
            double[] expCum = {42.0 / 94, 69.0 / 94, 87.0 / 94, 1.0};
            for (int i = 0; i < 4; i++) {
                assert Math.abs(gc[i] - expCum[i] * 100.0) < 1e-9
                        : "累积% 手算 1e-9, row " + i + " got " + gc[i];
            }
            gv[0] = -1; // 副本防护：改返回数组不得影响内部
            assert chart.getValues()[0] == 42 : "getValues 应返回副本";
            // 单系列名 = 频次 i18n 键值（图例"频次"走基类图例机制——Ruling-2 路径）
            assert cnt.equals(chart.getChartData().getSeries().get(0).getName())
                    : "系列名应为频次键值, got " + chart.getChartData().getSeries().get(0).getName();
            BufferedImage img = render(chart);
            Rectangle inner = chart.innerPlotRect();
            assert inner != null && inner.width > 0 && inner.height > 0 : "内层绘图区应有效";

            // ⑴ 排序降序：柱高单调不增——各柱中心列内柱墨像素数 42 > 27 > 7（严格递减）
            CategoryScale cs = new CategoryScale(4);
            double[] dm = chart.valueDomain();
            LinearScale vs = tickAlignedScale(dm[0], dm[1]);
            Color barInk = chart.primaryInk();
            int c0 = countInkInColumn(img, colX(inner, cs, 0), inner, barInk);
            int c1 = countInkInColumn(img, colX(inner, cs, 1), inner, barInk);
            int c2 = countInkInColumn(img, colX(inner, cs, 2), inner, barInk);
            int c3 = countInkInColumn(img, colX(inner, cs, 3), inner, barInk);
            assert c0 > c1 && c1 > c2 && c2 > c3
                    : "柱高应随降序严格递减, got " + c0 + "," + c1 + "," + c2 + "," + c3;

            // ⑶ 累积线：终点（末柱顶中心）触右轴顶（100%）±2px；80% 线 y = 绘图区顶 + 20% 高度 ±2px
            Color dInk = chart.dangerInk();
            int lastCx = colX(inner, cs, 3);
            assert hasColorNear(img, lastCx, inner.y, dInk, 3) : "累积线终点应触右轴顶 ±2px";
            int y80 = chart.yForPct(inner, 80);
            assert Math.abs(y80 - (inner.y + (int) Math.round(inner.height * 0.20))) <= 2
                    : "80% 线应在绘图区顶 +20% 高度处, got " + y80;
            assert countRedInkBand(img, inner, y80) >= inner.width / 3
                    : "80% 虚线应横贯（50% 占空 → 宽/3 下限）";

            // ⑷ 右轴刻度文本 "0"/"25"/"50"/"75"/"100" 在位（右缘区逐刻度探墨）
            for (int p : new int[]{0, 25, 50, 75, 100}) {
                int ty = chart.yForPct(inner, p);
                assert hasTextInkRight(img, inner, ty, theme().getFillBlank())
                        : "右轴刻度 " + p + " 文本应在位（右缘区）";
            }

            // ⑸ hover tip 三要素（类目名/频次/累积%）+ isParetoHover；移出收
            int x0 = colX(inner, cs, 0);
            int y0 = chart.plotYForTest(vs, inner, 42);
            HoverInfo h0 = chart.locateHover(x0, y0);
            assert h0 != null && h0.category == 0 && "划伤".equals(h0.tipTitle)
                    : "首柱应命中且 tipTitle=类目名, got " + h0;
            assert h0.tipRows.get(0).name.equals(cnt) && h0.tipRows.get(0).value.equals("42")
                    : "频次行应为 " + cnt + "=42, got " + h0.tipRows.get(0).name
                      + "=" + h0.tipRows.get(0).value;
            assert h0.tipRows.get(h0.tipRows.size() - 1).name.equals(cum)
                    && h0.tipRows.get(h0.tipRows.size() - 1).value.equals("44.7")
                    : "累积行应为 44.7, got " + tipText(h0);
            assert tipText(h0).contains("%") : "tip 应含占比%要素";
            dispatchMove(chart, x0, y0);
            assert chart.isParetoHover() : "命中后 isParetoHover 应为 true";
            dispatchMove(chart, 2, 2);
            assert !chart.isParetoHover() : "移出后 isParetoHover 应为 false";
            assert chart.locateHover(-1, -1) == null : "绘图区外不命中";

            // ⑹ 对比度：柱墨/累积线墨/80% 线 vs fillBlank ≥3:1、x 类目标签 ≥4.5（双主题）
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                    assertContrast(chart.primaryInk(), t.getFillBlank(), tn + " 柱墨", 3.0f);
                    assertContrast(chart.dangerInk(), t.getFillBlank(), tn + " 累积/80%线墨", 3.0f);
                    assertContrast(axisTextColor(t), t.getFillBlank(), tn + " x 类目标签", 4.5f);
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
            assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

            // ⑵ 同值稳定性：{5,5,3} + {A,B,C} → 显示顺序 A、B 在前（C 最后）；
            //    累积手算 5/13、10/13、1（×100）
            AstParetoChart stable = new AstParetoChart();
            stable.setSize(480, 320);
            stable.setParetoData(new String[]{"A", "B", "C"}, new double[]{5, 5, 3});
            assert Arrays.equals(stable.getNames(), new String[]{"A", "B", "C"})
                    : "同值应保持调用序, got " + Arrays.toString(stable.getNames());
            double[] sv = stable.getValues();
            assert sv[0] == 5 && sv[1] == 5 && sv[2] == 3 : "同值排序值序, got " + Arrays.toString(sv);
            double[] sc = stable.getCumulativePercents();
            assert Math.abs(sc[0] - 500.0 / 13) < 1e-9 && Math.abs(sc[1] - 1000.0 / 13) < 1e-9
                    && sc[2] == 100.0 : "同值累积手算, got " + Arrays.toString(sc);
            BufferedImage simg = render(stable);
            Rectangle sinner = stable.innerPlotRect();
            CategoryScale scs = new CategoryScale(3);
            double[] sdm = stable.valueDomain();
            LinearScale svs = tickAlignedScale(sdm[0], sdm[1]);
            Color sBarInk = stable.primaryInk();
            int s0 = countInkInColumn(simg, colX(sinner, scs, 0), sinner, sBarInk);
            int s1 = countInkInColumn(simg, colX(sinner, scs, 1), sinner, sBarInk);
            int s2 = countInkInColumn(simg, colX(sinner, scs, 2), sinner, sBarInk);
            assert Math.abs(s0 - s1) <= 2 : "同值两柱应等高, got " + s0 + " vs " + s1;
            assert s1 > s2 : "同值柱应高于末柱, got " + s1 + " vs " + s2;
            // hover 逐柱命中验证显示序：带 0→A、带 1→B、带 2→C（C 最后）
            int sTop = stable.plotYForTest(svs, sinner, 5);
            assert "A".equals(stable.locateHover(colX(sinner, scs, 0), sTop).tipTitle) : "带 0 应显示 A";
            assert "B".equals(stable.locateHover(colX(sinner, scs, 1), sTop).tipTitle) : "带 1 应显示 B";
            int cTop = stable.plotYForTest(svs, sinner, 3);
            assert "C".equals(stable.locateHover(colX(sinner, scs, 2), cTop).tipTitle) : "带 2 应显示 C（最后）";

            // 空数据/合计 0：累积全 0、累积线不画（底部带无 danger 墨）、80% 线仍画（线语义独立）
            AstParetoChart zero = new AstParetoChart();
            zero.setSize(480, 320);
            zero.setParetoData(new String[]{"x", "y"}, new double[]{0, 0});
            double[] zc = zero.getCumulativePercents();
            assert zc.length == 2 && zc[0] == 0 && zc[1] == 0 : "合计 0 累积应全 0";
            BufferedImage zimg = render(zero);
            Rectangle zinner = zero.innerPlotRect();
            assert countRedInkBand(zimg, zinner, zinner.y + zinner.height - 1) == 0
                    : "合计 0 累积线不应绘制（底带无 danger 墨）";
            assert countRedInkBand(zimg, zinner, zero.yForPct(zinner, 80)) >= zinner.width / 3
                    : "合计 0 时 80% 线仍应横贯";

            // 乱序输入：{27,42,7,18} → 降序 42,27,18,7（names 跟随换位）
            AstParetoChart shuffled = new AstParetoChart();
            shuffled.setSize(480, 320);
            shuffled.setParetoData(new String[]{"a", "b", "c", "d"}, new double[]{27, 42, 7, 18});
            assert Arrays.equals(shuffled.getNames(), new String[]{"b", "a", "d", "c"})
                    : "乱序输入应整体降序, got " + Arrays.toString(shuffled.getNames());

            // 用户参考线（P1-D① API）：像素在位 → 清空消失 → 域并入（零基线钳制）→ brush 空实现
            double dmaxBefore = chart.valueDomain()[1];
            chart.addReferenceLine(dmaxBefore - 0.1d); // 域内（fold 恒等）：高于全部柱顶、无柱遮挡
            assert chart.valueDomain()[1] == dmaxBefore : "域内参考线不应改变值域";
            BufferedImage refImg = render(chart);
            int yRef = chart.plotYForTest(vs, inner, dmaxBefore - 0.1d);
            int winW = Math.max(1, inner.width / 4);
            // 左 1/4 窗：累积线/柱/80% 线均不在该行带（见 countRedInkWindow 注），红墨=参考线本身
            assert countRedInkWindow(refImg, inner, yRef, inner.x, inner.x + winW) >= winW / 3
                    : "参考线墨迹应横贯（虚线 50% 占空 → 窗宽/3 下限）";
            chart.clearReferenceLines();
            assert chart.valueDomain()[1] == dmaxBefore : "清空参考线后域复原";
            BufferedImage noRefImg = render(chart);
            assert countRedInkWindow(noRefImg, inner, yRef, inner.x, inner.x + winW) == 0
                    : "清空后参考线墨迹应消失（左 1/4 窗内无 danger 墨）";
            // 域并入：SPEC 线高于数据极值时左轴拉伸且重绘不抛
            chart.addReferenceLine(dmaxBefore + 500d, "SPEC");
            assert chart.valueDomain()[1] >= dmaxBefore + 500d : "用户参考线应并入左轴值域";
            render(chart);
            chart.clearReferenceLines();
            assert chart.valueDomain()[1] == dmaxBefore : "清空参考线后域复原";
            assert chart.hitTestBrush(new Rectangle(0, 0, 10, 10)).isEmpty() : "brush 命中应为空";
            assert chart.brushPoints(java.util.Arrays.asList(0)).isEmpty() : "brush 点应为空";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstParetoChart self-check OK");
    }

    /** IAE 消息捕获辅助（负值断言失败时输出实际消息）。 */
    private static String lastIae(AstParetoChart c, String[] n, double[] v) {
        try {
            c.setParetoData(n, v);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        return "(no throw)";
    }

    /** 类目 i 带中心像素 x（自检与断言共用同源公式）。 */
    private static int colX(Rectangle inner, CategoryScale cs, int i) {
        return (int) Math.round(inner.x + cs.bandCenter(i) * inner.width);
    }

    /** tooltip 全文本拼接（三要素断言用）。 */
    private static String tipText(HoverInfo h) {
        StringBuilder sb = new StringBuilder();
        for (TipRow r : h.tipRows) sb.append(r.name).append('=').append(r.value).append(';');
        return sb.toString();
    }

    /** 柱中心列上柱墨（±40 容差）像素数（柱高代理，⑴/⑵ 用）。 */
    private static int countInkInColumn(BufferedImage img, int x, Rectangle inner, Color c) {
        int n = 0;
        for (int y = Math.max(0, inner.y); y < Math.min(img.getHeight(), inner.y + inner.height); y++) {
            int p = img.getRGB(x, y);
            if (((p >>> 24) & 0xFF) < 200) continue;
            if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= 40
                    && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= 40
                    && Math.abs((p & 0xFF) - c.getBlue()) <= 40) {
                n++;
            }
        }
        return n;
    }

    /** 值行 ±2 行带内红主导墨像素数（80% 虚线/累积线横贯探针；AA 不敏感）。 */
    private static int countRedInkBand(BufferedImage img, Rectangle inner, int cy) {
        int n = 0;
        for (int dy = -2; dy <= 2; dy++) {
            int y = cy + dy;
            if (y < 0 || y >= img.getHeight()) continue;
            for (int x = Math.max(0, inner.x); x < Math.min(img.getWidth(), inner.x + inner.width); x++) {
                int p = img.getRGB(x, y);
                int rr = (p >> 16) & 0xFF, gg = (p >> 8) & 0xFF, bb = p & 0xFF;
                if (rr - Math.max(gg, bb) >= 30) n++;
            }
        }
        return n;
    }

    /**
     * 值行 ±2 行带内 [xFrom,xTo) 窗口红主导墨像素数（用户参考线横贯/消失探针）。
     * 选窗依据（主样本、值域 [0,44.1] 对齐刻度 [0,50]、参考线 44）：该行带（≈绘图区顶
     * 12% 处）在左 1/4 窗内只有参考线可达——柱 0 顶（42）在其下方、累积线最低点
     * 44.7% 行带在其下方 ≥12%、80% 线在 20% 行带亦不相交。
     */
    private static int countRedInkWindow(BufferedImage img, Rectangle inner, int cy, int xFrom, int xTo) {
        int n = 0;
        for (int dy = -2; dy <= 2; dy++) {
            int y = cy + dy;
            if (y < 0 || y >= img.getHeight()) continue;
            for (int x = Math.max(xFrom, 0); x < Math.min(xTo, img.getWidth()); x++) {
                int p = img.getRGB(x, y);
                int rr = (p >> 16) & 0xFF, gg = (p >> 8) & 0xFF, bb = p & 0xFF;
                if (rr - Math.max(gg, bb) >= 30) n++;
            }
        }
        return n;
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

    /**
     * 绘图区顶 +2px 起一格行高的右缘区（刻度带内）是否有文字墨（异于背景的不透明像素）
     * ——+2 偏移避开右轴顶部"累积%"标注字形（标注字形在绘图区顶一格间距上方）。
     */
    private static boolean hasTextInkRight(BufferedImage img, Rectangle inner, int tickY, Color bg) {
        int x0 = inner.x + inner.width + 2;
        int x1 = Math.min(img.getWidth(), x0 + 40);
        int y0 = Math.max(0, tickY + 2);
        int y1 = Math.min(img.getHeight(), tickY + 2 + 20);
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - bg.getRed()) <= 12
                        && Math.abs(((p >> 8) & 0xFF) - bg.getGreen()) <= 12
                        && Math.abs((p & 0xFF) - bg.getBlue()) <= 12) {
                    continue; // 背景色
                }
                return true;
            }
        }
        return false;
    }

    /** 自检辅助：基类 plotY 公式（值 → 绘图区像素 y）。 */
    int plotYForTest(LinearScale vs, Rectangle plot, double v) {
        return plotY(vs, plot, v);
    }

    /** 自检辅助：最近一次绘制的内层绘图区（右轴带已收缩；与 paintPlot/locateHover 同源）。 */
    Rectangle innerPlotRect() {
        return innerPlot;
    }

    private static BufferedImage render(AstParetoChart c) {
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

    /** 自检辅助：派发 mouseMoved（headless 安全——无窗口时 tooltip 机构自行短路）。 */
    private static void dispatchMove(AstParetoChart c, int x, int y) {
        c.dispatchEvent(new java.awt.event.MouseEvent(c,
                java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, x, y, 0, false));
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) {
        new AstParetoChart().selfCheck();
    }
}
