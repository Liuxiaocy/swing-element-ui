package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.PolarCoord;
import org.swelement.chart.Series;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 雷达图（V2 spec §5）：N 维等角（N≥3），数据=ChartData（类目=维度名、系列=对象）。
 * 同心多边形网格 + 轴线 + 维度标签 + 系列多边形（alpha 0.15 填充 + 2px 描边）；
 * 入场半径生长（enter）、数据过渡（tween）、图例显隐、hover 维度 tooltip 全走基类通道。
 * 每维值域默认取可见系列该维最大值向上 nice，setMax 可全局锁定，
 * setMax(int,double) 可分维显式覆盖（W16-T4：分维显式 &gt; 全局 &gt; 自适应，
 * clearMax(int) 恢复该维回落）。
 * <p><b>负值语义（V6 定案）</b>：负值维度按 0 绘制（钳圆心）且 tooltip 显示 0——与饼图/漏斗
 * 的 clamp-0 策略同族；负值不参与值域计算。该语义自 V1 起即为本组件行为，V6 正式定案。
 */
public class AstRadarChart extends AstChart {

    /** 网格环数（含最外环）。 */
    private static final int GRID_RINGS = 4;
    /** 多边形填充 alpha。 */
    private static final float POLY_ALPHA = 0.15f;
    /** hover 点标记半径（px）。 */
    private static final int MARK_R = 4;
    /** 多边形描边宽（px，主题不管的图形量）。 */
    private static final float STROKE_W = 2f;
    /** 维度标签与最外网格多边形的间隙（px）：标签包围盒沿轴向外移的保底距离（缺陷2）。 */
    private static final int RADAR_LABEL_GAP = 4;
    // 常量描边静态共享（性能，2026-09-29：原网格/hover 轴/系列描边各每帧 new BasicStroke）
    /** 同心网格环描边（1px）。 */
    private static final BasicStroke GRID_STROKE = new BasicStroke(1f);
    /** hover 维度轴线加亮描边（1.5px）。 */
    private static final BasicStroke HOVER_AXIS_STROKE = new BasicStroke(1.5f);
    /** 系列多边形描边（STROKE_W / 圆帽圆角）。 */
    private static final BasicStroke SERIES_STROKE = new BasicStroke(
            STROKE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private Double maxOverride;
    /** 分维显式值域上界（W16-T4；下标 = 维度，未设槽位 NaN = 未设走全局/自适应；惰性扩容）。 */
    private double[] dimMaxOverride;

    /**
     * 创建空数据雷达图（{@code setChartData} 后开始渲染；preferredSize 走基类自治）。
     */
    public AstRadarChart() { }

    // 不覆写 getPreferredSize（原固定 520×400）：基类 preferredSize 自治（spec §9.5）
    // 统一供数——有界父内填满可用区、无父兜底 480×320，子类覆写会使自治失效。

    /**
     * 用指定数据创建雷达图（委托 {@code setChartData} 触发首绘与入场动画）。
     *
     * @param d 图表数据（类目 = 各维，null 画空态）
     */
    public AstRadarChart(ChartData d) { setChartData(d); }

    /** 全局锁定各维最大值（>0 且有限）。 */
    public void setMax(double max) {
        if (max <= 0 || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max must be > 0 and finite: " + max);
        }
        maxOverride = max;
        repaint();
    }

    /**
     * 清除全局最大值锁定，恢复按各维数据自适应。
     */
    public void clearMax() {
        maxOverride = null;
        repaint();
    }

    /**
     * 分维显式值域上界（W16-T4）：仅锁定第 {@code dim} 维，其余维度不受影响。
     * <p><b>覆盖语义（显式优先三级）</b>：分维显式（本方法）&gt; 全局锁定
     * （{@link #setMax(double)}）&gt; 按数据自适应 nice——该维设过分维值后全局与自适应
     * 均被覆盖；{@link #clearMax(int)} 恢复该维回落全局/自适应。值域上界单源
     * {@code dimMaxima}（自检 {@code axisMaxForTest} 同源读口）。
     * <p>校验对齐全局 {@link #setMax(double)}：NaN/≤0/±∞ 抛 IllegalArgumentException；
     * dim 越界（负数，或数据在位时 ≥ 类目数）抛 IndexOutOfBoundsException——dim 与值同时
     * 非法时先报 dim 越界。失败不改任何状态。
     *
     * @param dim 维度下标（0 起）
     * @param max 该维值域上界（&gt;0 且有限）
     * @throws IllegalArgumentException max 非 &gt;0 有限值
     * @throws IndexOutOfBoundsException dim 越界
     */
    public void setMax(int dim, double max) {
        if (dim < 0) {
            throw new IndexOutOfBoundsException("dim must be >= 0: " + dim);
        }
        ChartData d = getChartData();
        if (d != null && dim >= d.getCategoryCount()) {
            throw new IndexOutOfBoundsException("dim out of range: " + dim
                    + " >= categories " + d.getCategoryCount());
        }
        if (max <= 0 || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max must be > 0 and finite: " + max);
        }
        if (dimMaxOverride == null || dimMaxOverride.length <= dim) {
            double[] next = new double[dim + 1];
            java.util.Arrays.fill(next, Double.NaN);
            if (dimMaxOverride != null) {
                System.arraycopy(dimMaxOverride, 0, next, 0, dimMaxOverride.length);
            }
            dimMaxOverride = next;
        }
        dimMaxOverride[dim] = max;
        repaint();
    }

    /**
     * 清除第 {@code dim} 维的分维显式锁定（W16-T4），该维回落全局锁定/自适应
     * （{@link #clearMax()} 无参版清全局，两通道互不牵连）。未设过的维 no-op；
     * dim 负数抛 IndexOutOfBoundsException。
     *
     * @param dim 维度下标（0 起）
     * @throws IndexOutOfBoundsException dim 负数
     */
    public void clearMax(int dim) {
        if (dim < 0) {
            throw new IndexOutOfBoundsException("dim must be >= 0: " + dim);
        }
        if (dimMaxOverride == null || dim >= dimMaxOverride.length) return;
        dimMaxOverride[dim] = Double.NaN;
        repaint();
    }

    // ==================== 绘制 ====================

    /**
     * 轴边距恒 (0,0)：维度标签画在绘图区内（半径已为标签留 margin）。
     *
     * @param capFm caption 字体量测（未使用）
     * @return (0,0)
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        return new Point(0, 0); // 标签画在绘图区内（R 已为标签留 margin）
    }

    /**
     * 绘制雷达图：各维按本维最大值（或 {@code setMax} 全局锁定的上界）归一，逐系列画
     * 多边形（半透明填充 + 描边，入场随进度展开）+ 同心环刻度线与维度标签。
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 3) {
            // 雷达至少 3 维才能成多边形
            g2.setColor(axisTextColor(theme()));
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            String msg = d != null && d.getCategoryCount() > 0
                    ? AstMessages.get("radar.min.dimensions") : AstMessages.get("empty.default");
            g2.drawString(msg, plot.x + (plot.width - fm.stringWidth(msg)) / 2f,
                    plot.y + plot.height / 2f + fm.getAscent() / 2f);
            return;
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        int n = d.getCategoryCount();
        PolarCoord polar = new PolarCoord(n);
        FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int r = radarRadius(plot, capFm);
        double[] maxima = dimMaxima(ps, n);
        float enter = Math.max(0f, Math.min(1f, enterP));

        // 同心多边形网格（GRID_RINGS 环）。borderBase 一档深灰（用户反馈：网格线需要
        // 更明显——原与轴线同为 borderLighter，环线/轴线/数据描边混在一起难以分辨层级）
        g2.setColor(theme().getBorderBase());
        g2.setStroke(GRID_STROKE);
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            Path2D poly = new Path2D.Float();
            for (int i = 0; i < n; i++) {
                double[] xy = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, polar.axisAngle(i));
                if (i == 0) poly.moveTo(xy[0], xy[1]); else poly.lineTo(xy[0], xy[1]);
            }
            poly.closePath();
            g2.draw(poly);
        }
        // 轴线 + 维度标签（标签沿轴向外移出网格线，用户实测缺陷2——原锚点半径
        // r+spaceXs 上居中绘制，包围盒内半压在最外网格多边形上不清晰）
        for (int i = 0; i < n; i++) {
            double ang = polar.axisAngle(i);
            double[] tip = PolarCoord.toCartesian(cx, cy, r, ang);
            g2.setColor(theme().getBorderLighter());
            g2.drawLine(cx, cy, (int) Math.round(tip[0]), (int) Math.round(tip[1]));
            String label = i < d.getCategories().size() ? d.getCategories().get(i)
                    : AstMessages.getFmt("radar.dimension", String.valueOf(i));
            g2.setColor(axisTextColor(theme()));
            drawRadarLabel(g2, capFm, cx, cy, r, ang, label);
        }
        // 查看点位辅助线（用户需求）：hover 维度的轴线加亮为 borderBase 1.5px——
        // 与加亮的网格同档、亮于其余轴线，明确指示当前查看的是哪个维度的数据
        //（tooltip 数值行 + 系列色点标记 + 加亮轴线三重指示）。画在系列多边形之前，
        // 15% alpha 填充下仍清晰可见
        if (hoverCategory >= 0 && hoverCategory < n) {
            double[] tipH = PolarCoord.toCartesian(cx, cy, r, polar.axisAngle(hoverCategory));
            g2.setColor(theme().getBorderBase());
            g2.setStroke(HOVER_AXIS_STROKE);
            g2.drawLine(cx, cy, (int) Math.round(tipH[0]), (int) Math.round(tipH[1]));
        }
        // 环档数值沿第一轴（12 点钟）标注在环线下方内侧（V4 T1：让出维度标签带，
        // 最外环数字不再与维度 0 标签同带重叠；原 lp.y − 2 使数字带与标签带同带）。
        // 格式化经基类 tickLabels 双槽缓存（maxima 不变的动画/悬停帧零 BigDecimal 链）
        g2.setColor(axisTextColor(theme()));
        double step0 = maxima[0] / GRID_RINGS;
        double[] ringVals = new double[GRID_RINGS];
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            ringVals[ring - 1] = maxima[0] * ring / (double) GRID_RINGS;
        }
        String[] ringLabels = tickLabels(ringVals, step0);
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            double[] lp = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, 0d);
            g2.drawString(ringLabels[ring - 1],
                    (float) lp[0] + 2, (float) lp[1] + capFm.getAscent());
        }
        // 系列多边形
        for (int si = 0; si < ps.size(); si++) {
            Series s = series.get(si);
            Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                    : palette().seriesColor(getChartData().getSeries().indexOf(s));
            Path2D poly = new Path2D.Float();
            for (int i = 0; i < n; i++) {
                double v = i < ps.get(si).length ? ps.get(si)[i] : 0d;
                if (Double.isNaN(v)) v = 0d;
                double frac = Math.max(0d, Math.min(1d, maxima[i] <= 0 ? 0 : v / maxima[i])) * enter;
                double[] xy = PolarCoord.toCartesian(cx, cy, r * frac, polar.axisAngle(i));
                if (i == 0) poly.moveTo(xy[0], xy[1]); else poly.lineTo(xy[0], xy[1]);
            }
            poly.closePath();
            g2.setColor(withAlpha(color, POLY_ALPHA));
            g2.fill(poly);
            g2.setColor(color);
            g2.setStroke(SERIES_STROKE);
            g2.draw(poly);
            // hover 维度点标记（blank 底 + 系列色内核）
            if (hoverCategory >= 0 && hoverCategory < n) {
                double v = hoverCategory < ps.get(si).length ? ps.get(si)[hoverCategory] : 0d;
                if (Double.isNaN(v)) v = 0d;
                double frac = Math.max(0d, Math.min(1d, maxima[hoverCategory] <= 0 ? 0 : v / maxima[hoverCategory])) * enter;
                double[] pt = PolarCoord.toCartesian(cx, cy, r * frac, polar.axisAngle(hoverCategory));
                g2.setColor(theme().getFillBlank());
                g2.fillOval((int) pt[0] - MARK_R, (int) pt[1] - MARK_R, MARK_R * 2, MARK_R * 2);
                g2.setColor(color);
                g2.fillOval((int) pt[0] - MARK_R + 1, (int) pt[1] - MARK_R + 1, MARK_R * 2 - 2, MARK_R * 2 - 2);
            }
        }
    }

    /**
     * 悬停定位：按极角找最近维度轴、半径不超 R + 一行标签带的区域命中，tooltip 逐可
     * 见系列列本维值（非有限值不入行）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中描述；维度不足/圆外/无数据返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 3) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null) return null;
        FontMetrics capFm = getFontMetrics(theme().getFontCaption());
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int r = radarRadius(plot, capFm);
        int dx = px - cx, dy = py - cy;
        double dist = Math.sqrt(dx * dx + (double) dy * dy);
        if (dist > r + capFm.getHeight()) return null; // 圆外（含标签带）不命中
        double deg = Math.toDegrees(Math.atan2(dx, -dy));
        if (deg < 0) deg += 360d;
        PolarCoord polar = new PolarCoord(d.getCategoryCount());
        int cat = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < d.getCategoryCount(); i++) {
            double diff = Math.abs(deg - polar.axisAngle(i));
            diff = Math.min(diff, 360d - diff);
            if (diff < best) { best = diff; cat = i; }
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return null;
        double[] maxima = dimMaxima(ps, d.getCategoryCount());
        List<TipRow> rows = new ArrayList<TipRow>();
        for (int si = 0; si < ps.size(); si++) {
            double v = cat < ps.get(si).length ? ps.get(si)[cat] : Double.NaN;
            if (Double.isNaN(v) || Double.isInfinite(v)) continue; // 非有限值不入 tooltip（BigDecimal 拒 ∞/NaN）
            if (v < 0) v = 0d; // 负值按 0（与绘制钳圆心一致；V3 spec §9 清账）
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        if (rows.isEmpty()) return null; // 该维无任何有效值 → 不出提示（与折线图同口径）
        return new HoverInfo(cat, -1,
                cat < d.getCategories().size() ? d.getCategories().get(cat) : "", rows);
    }

    // 自检辅助（转调）
    int radarRadiusForTest(Rectangle plot, FontMetrics capFm) { return radarRadius(plot, capFm); }
    Color axisTextColorForTest() { return axisTextColor(theme()); }
    /** 自检专用：转调 locateHover。 */
    HoverInfo locateHoverForTest(int px, int py) { return locateHover(px, py); }

    /** 私有副本（基类 withAlpha 为 private）。 */
    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== 几何（paint/locate 共用） ====================

    /** 雷达半径：绘图区内切圆半径 − 标签 margin。 */
    private int radarRadius(Rectangle plot, FontMetrics capFm) {
        return Math.max(20, Math.min(plot.width, plot.height) / 2 - capFm.getHeight() - theme().getSpaceXs());
    }

    /**
     * 维度标签外移绘制（用户实测缺陷2：标签文字压在网格线上不清晰）。
     * 锚点沿轴向外平移，使文字包围盒（宽 w、字形带 [−ascent, +descent]）内<b>任意点</b>
     * 在轴向单位向量 u=(sinθ, −cosθ) 上的投影 ≥ r + {@value #RADAR_LABEL_GAP}——按轴向
     * 分量展开即得八向对齐效果：右轴（|u.x| 大）等效左对齐向外（左缘贴间隙）、左轴右对齐、
     * 顶/底轴水平居中（底/顶边贴间隙）、对角轴近角贴间隙。包围盒整体位于半径 r 的外接圆
     * 之外 ⇒ 与最外网格多边形恒无交叠（环多边形内接于该圆）。基线中心点距离：
     * {@code D = r + GAP + (w/2)·|ux| + (uy>0 ? ascent : descent)·|uy|}。
     */
    private void drawRadarLabel(Graphics2D g2, FontMetrics fm, int cx, int cy, int r,
                                double angleDeg, String label) {
        int w = fm.stringWidth(label);
        double rad = Math.toRadians(angleDeg);
        double ux = Math.sin(rad), uy = -Math.cos(rad);
        double vert = uy > 0 ? fm.getAscent() : fm.getDescent();
        double dist = r + RADAR_LABEL_GAP + (w / 2.0) * Math.abs(ux) + vert * Math.abs(uy);
        g2.drawString(label, (float) (cx + ux * dist - w / 2.0), (float) (cy + uy * dist));
    }

    /**
     * 各维值域上界（单源）：分维显式（{@code setMax(int,double)}）&gt; 全局
     * {@code maxOverride} &gt; 可见数据该维最大值向上 nice（无有效数据为 1）。
     */
    private double[] dimMaxima(List<double[]> ps, int n) {
        double[] maxima = new double[n];
        for (int i = 0; i < n; i++) {
            if (dimMaxOverride != null && i < dimMaxOverride.length
                    && !Double.isNaN(dimMaxOverride[i])) {
                maxima[i] = dimMaxOverride[i];   // W16-T4 分维显式优先
                continue;
            }
            if (maxOverride != null) { maxima[i] = maxOverride; continue; }
            double m = 0d;
            for (double[] arr : ps) {
                double v = i < arr.length ? arr[i] : Double.NaN;
                // 非有限值（NaN/±∞）当无数据跳过：∞ 入 niceTicks 会 round(NaN)=0 → 单元素 [NaN]，上界 NaN
                if (!Double.isNaN(v) && !Double.isInfinite(v)) m = Math.max(m, v);
            }
            maxima[i] = niceCeil(m);
        }
        return maxima;
    }

    /** 值向上取 nice 刻度末档（无正值为 1）。 */
    private double niceCeil(double v) {
        if (v <= 0) return 1d;
        double[] ticks = LinearScale.niceTicks(0, v, GRID_RINGS);
        return ticks[ticks.length - 1];
    }

    /** paint 后查询第 dim 维值域上界（自检用）。 */
    double axisMaxForTest(int dim) {
        ChartData d = getChartData();
        List<double[]> ps = paintSeries();
        return dimMaxima(ps, d == null ? 0 : d.getCategoryCount())[dim];
    }

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 非刷选消费方（spec §6.2 消费方=散点/折线）：本类型恒无命中。 */
    @Override
    protected List<Integer> hitTestBrush(java.awt.Rectangle selection) {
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
     * 断言自检（先全量复验基类 {@code selfCheck}）：各维顶点像素色与极角对位、环档
     * 数值标签、setMax 全局锁定与维度归一、hover 等契约（禁动画确定性断言）。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck();

        // 构造须在禁用动画后（V1 教训：A_ENTER 竞态使 enter≈0 裁掉绘制）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            ChartData data = sample(); // 4 维（产品/价格/服务/速度），系列 A/B
            AstRadarChart radar = new AstRadarChart(data);
            radar.setSize(480, 400);

            // ① 第一维顶点：A 第 0 维值 = 该维最大，顶点在 12 点钟方向 frac·R 处——
            // 值域上界向上 nice（axisMaxForTest(0)=500>420），frac = 值/上界 ≤ 1、不必恰为 R。
            // 2px 描边半宽 1 + 顶点圆角连接：round(frac·R) 行像素必被 100% 覆盖 → 应为 A 纯色
            //（顶点角错位一轴时该处只剩 alpha≈0.15 填充，alpha 门拒之 → 本断言即反向验证探针）
            BufferedImage img = render(radar);
            Rectangle plot = radar.lastPlotRect();
            int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
            FontMetrics capFm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                    .createGraphics().getFontMetrics(theme().getFontCaption());
            int r = radar.radarRadiusForTest(plot, capFm);
            double a0 = data.getSeries().get(0).getValues().get(0); // 禁动画时快照=目标值
            int vy = cy - (int) Math.round(r * a0 / radar.axisMaxForTest(0));
            assert colorNear(img, cx, vy, colorOf(radar, 0), 40)
                    : "第一维顶点附近应有系列 A 描边色";

            // ② 网格最外环顶点应为网格灰系（borderLighter/borderBase）——颜色分支必须先验：
            // 若 !transparentAt 在前，两个 colorNear（均要求 alpha≥200）会被短路成死断言
            assert colorNear(img, cx, cy - r, theme().getBorderLighter(), 40)
                    || colorNear(img, cx, cy - r, theme().getBorderBase(), 40)
                    || !transparentAt(img, cx, cy - r)
                    : "最外环顶点应有网格或描边像素";

            // ③ hover 标记：hoverCategory=0 → A 顶点处标记（blank 底 + 系列色内核）
            radar.hoverCategory = 0;
            img = render(radar);
            assert colorNear(img, cx, vy, colorOf(radar, 0), 40) : "hover 维度顶点应有标记";
            // ③b（用户需求）查看点位辅助线：hover 维度轴线应加亮为 borderBase。
            // 专用图：setMax(1000)+值 400 → 顶点 0.4R，探针 0.8R 处于顶点标记（±4px）与
            // 填充多边形之外；取底部轴（维度 2，180°）——12 点钟轴两侧是环档数字带，
            // 探针会被数字墨水污染（实测教训）
            ChartData dG = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
            dG.addSeries(new Series("S", 400d, 400d, 400d, 400d));
            AstRadarChart rg = new AstRadarChart(dG);
            rg.setMax(1000);
            rg.setSize(480, 400);
            Rectangle gp = rg.lastPlotRect();
            render(rg);
            gp = rg.lastPlotRect();
            int gcx = gp.x + gp.width / 2, gcy = gp.y + gp.height / 2;
            int gr = rg.radarRadiusForTest(gp, capFm);
            int spokeProbeY = gcy + (int) Math.round(gr * 0.8); // 底部轴 0.8R 处
            rg.hoverCategory = 2;
            BufferedImage gHov = render(rg);
            assert colorNear(gHov, gcx, spokeProbeY, theme().getBorderBase(), 12)
                    : "hover 维度轴线应加亮为 borderBase（点位辅助线）";
            rg.hoverCategory = -1;
            BufferedImage gIdle = render(rg);
            // 1px 整数线在 AA 下跨相邻两列各 ~50% alpha（T4 影线先例同款），idle 探针
            // 用 alpha≥100 变体判定；hover 态 1.5px 加亮线叠加后 alpha≥200 走 colorNear
            assert colorNearA(gIdle, gcx, spokeProbeY, theme().getBorderLighter(), 12, 100)
                    : "非 hover 态轴线应为 borderLighter（AA 半 alpha 计入）";

            // ④ 图例隐藏系列 B 后其描边消失
            int before = countColor(render(radar), colorOf(radar, 1));
            data.getSeries().get(1).setVisible(false);
            int after = countColor(render(radar), colorOf(radar, 1));
            assert before > 0 && after == 0 : "隐藏系列 B 后其描边应消失, before=" + before + " after=" + after;
            data.getSeries().get(1).setVisible(true);

            // ⑤ 维度 <3 → 「暂无数据」提示（axisTextColor 实际绘制色像素）
            ChartData two = new ChartData(java.util.Arrays.asList("甲", "乙"));
            two.addSeries(new Series("S", 1d, 2d));
            AstRadarChart small = new AstRadarChart(two);
            small.setSize(480, 400);
            img = render(small);
            assert countColor(img, radar.axisTextColorForTest()) > 0 : "维度不足应绘制提示文字";

            // ⑥ setMax：非法抛异常 + 生效（axisMaxForTest 锁定值）
            boolean threw = false;
            try { radar.setMax(0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setMax(0) 应抛异常";
            threw = false;
            try { radar.setMax(-5); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setMax(-5) 应抛异常";
            radar.setMax(500);
            render(radar);
            assert radar.axisMaxForTest(0) == 500d : "setMax 应锁定值域上界, got " + radar.axisMaxForTest(0);
            radar.clearMax();

            // ⑥-e W16-T4 分维显式值域：显式覆盖 > 全局 > 自适应（axisMaxForTest :316 单源保持）+
            //     NaN/≤0/∞ IAE 对齐全局 :425-429 + dim 越界 IOOBE + 失败不改状态
            {
                ChartData dDim = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
                dDim.addSeries(new Series("D", 100d, 200d, 300d, 400d));
                AstRadarChart rd = new AstRadarChart(dDim);
                rd.setSize(480, 400);
                BufferedImage imDim = render(rd);
                double auto0 = rd.axisMaxForTest(0);
                double auto1 = rd.axisMaxForTest(1);
                double auto2 = rd.axisMaxForTest(2);
                double auto3 = rd.axisMaxForTest(3);
                assert auto2 != 350d : "前置区分度：自适应上界应非 350, got " + auto2;
                rd.setMax(2, 350d);                        // 分维显式
                assert rd.axisMaxForTest(2) == 350d : "分维显式应覆盖自适应, got " + rd.axisMaxForTest(2);
                assert rd.axisMaxForTest(1) == auto1 : "未设维度不受影响";
                rd.setMax(500d);                           // 全局锁定
                assert rd.axisMaxForTest(1) == 500d : "未设维度应走全局";
                assert rd.axisMaxForTest(3) == 500d : "其余维度走全局";
                assert rd.axisMaxForTest(2) == 350d : "分维显式应压过全局（显式优先）";
                rd.clearMax();                             // 清全局
                assert rd.axisMaxForTest(1) == auto1 : "清全局后未设维度回落自适应";
                assert rd.axisMaxForTest(3) == auto3 : "清全局后其余维度回落自适应";
                assert rd.axisMaxForTest(2) == 350d : "清全局不影响分维显式";
                // 分维锁定生效于绘制：维 0 锁 100 = 本维值 100 → 顶点恰在 12 点钟 R 处
                rd.setMax(0, 100d);
                assert rd.axisMaxForTest(0) == 100d : "分维锁定读回";
                imDim = render(rd);
                Rectangle pd = rd.lastPlotRect();
                int pcxd = pd.x + pd.width / 2, pcyd = pd.y + pd.height / 2;
                int prd = rd.radarRadiusForTest(pd, capFm);
                assert colorNear(imDim, pcxd, pcyd - prd, colorOf(rd, 0), 40)
                        : "分维锁定 frac=1 顶点应恰在 R";
                rd.clearMax(0);
                assert rd.axisMaxForTest(0) == auto0 : "clearMax(dim) 后该维回落自适应";
                // IAE 对齐全局（NaN/≤0/∞）
                threw = false;
                try { rd.setMax(0, Double.NaN); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "分维 NaN 应抛 IAE";
                threw = false;
                try { rd.setMax(0, 0); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "分维 0 应抛 IAE";
                threw = false;
                try { rd.setMax(0, -5); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "分维 -5 应抛 IAE";
                threw = false;
                try { rd.setMax(0, Double.POSITIVE_INFINITY); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "分维 ∞ 应抛 IAE";
                // dim 越界 IOOBE（负数/超类目数）
                threw = false;
                try { rd.setMax(4, 100d); } catch (IndexOutOfBoundsException e) { threw = true; }
                assert threw : "dim 超类目数应抛 IOOBE";
                threw = false;
                try { rd.setMax(-1, 100d); } catch (IndexOutOfBoundsException e) { threw = true; }
                assert threw : "dim 负数应抛 IOOBE";
                // dim 与值同时非法先报 dim 越界（IOOBE）
                threw = false;
                try { rd.setMax(99, Double.NaN); } catch (IndexOutOfBoundsException e) { threw = true; }
                assert threw : "dim 与值同时非法应先报 dim 越界（IOOBE）";
                // 失败不改状态
                rd.setMax(2, 350d);
                threw = false;
                try { rd.setMax(2, Double.NaN); } catch (IllegalArgumentException e) { threw = true; }
                assert threw && rd.axisMaxForTest(2) == 350d : "失败 setMax 不改分维状态";
            }

            // ⑥b 非有限数据值（+∞）不得进入值域计算：dimMaxima 跳过非有限值 → 该维上界回落 nice。
            // 修复前 niceCeil(+∞)→niceTicks(0,∞) 产生 NaN 档（round(NaN)=0 → 单元素 [NaN]），
            // 上界与顶点坐标静默变 NaN；实测亦可能因实现路径演化为 NegativeArraySizeException
            ChartData inf = new ChartData(java.util.Arrays.asList("甲", "乙", "丙", "丁"));
            inf.addSeries(new Series("INF", 1d, Double.POSITIVE_INFINITY, 3d, 2d));
            AstRadarChart infChart = new AstRadarChart(inf);
            infChart.setSize(480, 400);
            render(infChart); // 执行到下一行即证明 paint 路径未抛异常
            assert infChart.axisMaxForTest(1) == 1d
                    : "仅含 ∞ 的维度上界应回落 1, got " + infChart.axisMaxForTest(1);
            Rectangle ip = infChart.lastPlotRect();
            int ir = infChart.radarRadiusForTest(ip, capFm);
            assert infChart.locateHover(ip.x + ip.width / 2 + ir / 2, ip.y + ip.height / 2) == null
                    : "hover 到仅含非有限值的维度应安全返回 null 而非抛异常";

            // ⑥c 负值 tooltip 一致化：负值维度 tooltip 值应为 0（与绘制钳圆心一致；V3 spec §9 清账）
            ChartData dneg = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            dneg.addSeries(new Series("N", 100d, -50d, 60d));
            AstRadarChart rneg = new AstRadarChart(dneg);
            rneg.setSize(480, 400);
            render(rneg);
            Rectangle pl = rneg.lastPlotRect();
            int cx0 = pl.x + pl.width / 2, cy0 = pl.y + pl.height / 2;
            // 3 维轴角 0°/120°/240°：探针取正右 90° 方向（cx+40, cy），最近轴必为维度 1（乙，负值），
            // 且 40 < R+标签带 → 几何确定性命中，不做 if 跳过（跳过=无判别力）
            HoverInfo hit = rneg.locateHoverForTest(cx0 + 40, cy0);
            assert hit != null : "负值探针应命中雷达命中区";
            assert hit.category == 1 : "正右探针应命中维度 1（乙）, got " + hit.category;
            assert hit.tipRows.get(0).value.equals("0")
                    : "负值维度 tooltip 应显示 0, got " + hit.tipRows.get(0).value;

            // ⑥d 8/12 维渲染（V3 spec §9 多维目检的无头部分；人工目检走 Demo 12 维面板）
            for (int dims : new int[]{8, 12}) {
                java.util.List<String> cats = new java.util.ArrayList<String>();
                double[] vals = new double[dims];
                for (int i = 0; i < dims; i++) {
                    cats.add("维度" + (i + 1));
                    vals[i] = 20d + i * 5d;
                }
                ChartData many = new ChartData(cats);
                many.addSeries(new Series("M", vals));
                AstRadarChart rm = new AstRadarChart(many);
                rm.setSize(480, 480);
                BufferedImage im = render(rm);
                // 第一维顶点在 12 点钟方向 frac·R 处（frac = 值/上界，与 paint 同式）；
                // 用顶点实际行而非最外环（最外环处轴线恒有墨，区分度不足）
                Rectangle pr = rm.lastPlotRect();
                int pcx = pr.x + pr.width / 2, pcy = pr.y + pr.height / 2;
                int prr = rm.radarRadiusForTest(pr, capFm);
                int pvy = pcy - (int) Math.round(prr * vals[0] / rm.axisMaxForTest(0));
                assert hasInkNear(im, pcx, pvy) : dims + " 维第一维顶点应有像素";
                // hasInkNear 处轴线恒有墨、区分度不足 → 再验顶点像素为系列描边色（frac=1 时描边最后绘制）
                assert colorNear(im, pcx, pvy, colorOf(rm, 0), 40)
                        : dims + " 维第一维顶点应为系列描边色";
            }

            // ⑦ 维度标签/提示文字对比度（当前主题；基类 ⑦ 已测四主题矩阵）
            assertContrast(radar.axisTextColorForTest(), theme().getFillBlank(), "radar 维度标签", 4.5f);

            // ⑧ V4 T1：最外环环档数字带与维度 0 标签带 y 区间分离（内移修复重叠）——
            // 修复前数字基线 = 环线 y − 2（数字带 [环线−ascent−2, 环线−2] 与标签带同带）；
            // 修复后基线 = 环线 y + ascent，数字带顶恰在环线上、低于标签带中心（环线 y − spaceXs）
            {
                BufferedImage im8 = render(radar); // 刷新 lastPlotRect 并留像素探针用
                Rectangle p8 = radar.lastPlotRect();
                int cy8 = p8.y + p8.height / 2;
                int r8 = radar.radarRadiusForTest(p8, capFm);
                int ringY8 = cy8 - r8; // 最外环线 y；维度 0 标签带位于环线上方（外移后底边贴 ringY8 − GAP）
                int numBaseline8 = ringY8 + capFm.getAscent(); // 内移后绘制基线（与 paint 同式）
                int numTop8 = numBaseline8 - capFm.getAscent(); // 数字像素带顶
                int labAnchor8 = ringY8 - RADAR_LABEL_GAP - capFm.getHeight() / 2; // 维度 0 标签像素带中心（外移后）
                assert numBaseline8 > ringY8
                        : "最外环数字基线应在环线内侧（内移生效）, numBaseline=" + numBaseline8
                                + " ringY=" + ringY8;
                assert numTop8 >= labAnchor8
                        : "数字带顶应不低于维度 0 标签带中心（不再同带重叠）, numTop=" + numTop8
                                + " labAnchor=" + labAnchor8;
                // 像素级探针（判别性）：旧缺陷位置——环线上方、维度 0 标签（"产品"，右缘
                // cx+14）右侧的 [cx+16, cx+44] × [环线−ascent−2, 环线−1] 区域，修复前环档
                // 数字（x 自 cx+2 起、行带 [环线−ascent, 环线−2]）必有墨水，修复后必无
                int cx8 = p8.x + p8.width / 2;
                Color textC8 = radar.axisTextColorForTest();
                boolean leaked = false;
                for (int yy = ringY8 - capFm.getAscent() - 2; yy <= ringY8 - 1 && !leaked; yy++)
                    for (int xx = cx8 + 16; xx <= cx8 + 44 && !leaked; xx++)
                        leaked = colorNear(im8, xx, yy, textC8, 60);
                assert !leaked : "环线上方不应再有环档数字墨水（内移生效）";
            }

            // ⑨（用户实测缺陷2）维度标签外移出网格线：8 轴雷达——最外网格多边形（半径 r
            // 的内接八边形）之外的墨迹只有维度标签（轴线/环线止于 r、环档数字与系列
            // 多边形均在 r 内）。断言：轴向楔形内 (r+1.5, r+GAP−1) 环带无墨迹（标签与
            // 网格 AA 缘之间保有间隙带）、r+GAP−1 之外确有标签墨迹（外移生效）、标签墨迹
            // 到对应顶点的最近距离 ≥ GAP − 1.5（AA 容差）。墨迹判定走 alpha 通道（与
            // 主题颜色无关）——暗色主题复跑同一断言（token 派生色不破）。
            assertLabelsOutsideGrid("element-light");
            assertLabelsOutsideGrid("element-dark");

            // ⑩ W6 批次 B 受益钉（T1）：基类统一点击回调零改动覆盖雷达——真窗 + Robot
            //     命中点单击派发 (category=命中维度, series 恒 -1)，与 locateHover 同口径
            //     （网格探针形态复用基类 ⑬；正钉+四反钉全量已在基类 ⑬ 覆盖，此处为
            //     维度语义抽查 + 零改动回归——雷达 locateHover 既有实现即命中）
            ChartClickEvent radarClick = radar.selfCheckClickPin();
            assert radarClick != null || GraphicsEnvironment.isHeadless()
                    : "⑩ 非交互环境外点击钉应执行";
            if (radarClick != null) {
                assert radarClick.getSeries() == -1
                        : "⑩ 雷达点击 series 应恒 -1（维度语义，与 hover 同口径）";
                assert radarClick.getCategory() >= 0 && radarClick.getCategory() < 4
                        : "⑩ 雷达点击 category 应为命中维度下标, got " + radarClick.getCategory();
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstRadarChart self-check OK");
    }

    /**
     * ⑨ 自检辅助（用户实测缺陷2）：在指定主题下构造 8 轴雷达（setMax 锁值域使系列
     * 顶点远离最外环——只有标签墨迹出现在环外）离屏渲染并做标签外移像素断言；
     * 渲染后恢复原主题现场。断言内容见 selfCheck ⑨ 注释。
     */
    private void assertLabelsOutsideGrid(String themeName) {
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent(themeName);
            ChartData d8 = new ChartData(java.util.Arrays.asList(
                    "维度一", "维度二", "维度三", "维度四",
                    "维度五", "维度六", "维度七", "维度八"));
            d8.addSeries(new Series("S", 400d, 500d, 600d, 700d, 700d, 600d, 500d, 400d));
            d8.addSeries(new Series("T", 300d, 400d, 500d, 600d, 500d, 400d, 300d, 200d));
            AstRadarChart rc = new AstRadarChart(d8);
            rc.setMax(1000d); // 系列顶点 0.7R——环外墨迹只有维度标签（探针前提）
            rc.setSize(480, 480);
            BufferedImage im = render(rc);
            Rectangle p8 = rc.lastPlotRect();
            FontMetrics capFm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                    .createGraphics().getFontMetrics(
                            org.swelement.core.theme.ThemeManager.getCurrent().getFontCaption());
            int ccx = p8.x + p8.width / 2, ccy = p8.y + p8.height / 2;
            int rr = rc.radarRadiusForTest(p8, capFm);
            PolarCoord polar8 = new PolarCoord(8);
            for (int i = 0; i < 8; i++) {
                double ang = polar8.axisAngle(i);
                double[] vtip = PolarCoord.toCartesian(ccx, ccy, rr, ang);
                boolean gapInk = false, beyondInk = false;
                double minVertexDist = Double.MAX_VALUE;
                int x0 = Math.max(0, ccx - rr - 80), x1 = Math.min(im.getWidth(), ccx + rr + 80);
                int y0 = Math.max(0, ccy - rr - 80), y1 = Math.min(im.getHeight(), ccy + rr + 80);
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        if (((im.getRGB(x, y) >>> 24) & 0xFF) < 200) continue; // 墨迹=alpha（主题无关）
                        double dx = x - ccx, dy = y - ccy;
                        double dist = Math.sqrt(dx * dx + dy * dy);
                        if (dist <= rr + 1.5 || dist > rr + 80) continue; // 网格 AA 缘内/扫描窗外
                        double deg = Math.toDegrees(Math.atan2(dx, -dy));
                        if (deg < 0) deg += 360d;
                        double diff = Math.abs(deg - ang);
                        diff = Math.min(diff, 360d - diff);
                        if (diff > 16.5) continue; // 轴向楔形（±16.5°，邻轴标签不入界）
                        if (dist < rr + RADAR_LABEL_GAP - 1) {
                            gapInk = true; // 间隙带内出现墨迹 = 标签贴/压网格线
                        } else {
                            beyondInk = true;
                            double vd = Math.hypot(x - vtip[0], y - vtip[1]);
                            minVertexDist = Math.min(minVertexDist, vd);
                        }
                    }
                }
                assert !gapInk : themeName + " 轴" + i + " 间隙带内不应有标签墨迹（标签压网格线）";
                assert beyondInk : themeName + " 轴" + i + " 顶点外应有维度标签墨迹（外移生效）";
                assert minVertexDist >= RADAR_LABEL_GAP - 1.5
                        : themeName + " 轴" + i + " 标签墨迹距顶点应 ≥ 间隙, got " + minVertexDist;
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
        d.addSeries(new Series("A", 420d, 300d, 380d, 350d));
        d.addSeries(new Series("B", 350d, 380d, 300d, 400d));
        return d;
    }

    private Color colorOf(AstRadarChart radar, int seriesIdx) {
        Series s = radar.getChartData().getSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : radar.palette().seriesColor(seriesIdx);
    }

    private static BufferedImage render(AstRadarChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean transparentAt(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return true;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) < 200;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        return colorNearA(img, x, y, c, tol, 200);
    }

    /** colorNear 的 alpha 门槛变体：1px 细线在 AA 下半 alpha 渲染时用 minAlpha=100。 */
    private boolean colorNearA(BufferedImage img, int x, int y, Color c, int tol, int minAlpha) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < minAlpha) return false;
        int rr = (px >> 16) & 0xFF, gg = (px >> 8) & 0xFF, bb = px & 0xFF;
        return Math.abs(rr - c.getRed()) <= tol && Math.abs(gg - c.getGreen()) <= tol
                && Math.abs(bb - c.getBlue()) <= tol;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c, 30)) n++;
        return n;
    }

    /** 半径 4 邻域内存在不透明像素（alpha ≥ 200；自检辅助）。 */
    private boolean hasInkNear(BufferedImage img, int x, int y) {
        for (int dy = -4; dy <= 4; dy++)
            for (int dx = -4; dx <= 4; dx++) {
                int px = x + dx, py = y + dy;
                if (px < 0 || py < 0 || px >= img.getWidth() || py >= img.getHeight()) continue;
                if (((img.getRGB(px, py) >>> 24) & 0xFF) >= 200) return true;
            }
        return false;
    }

    /**
     * 自检入口：执行 {@link #selfCheck}（样例数据在方法内构造）。
     */
    public static void main(String[] args) { new AstRadarChart().selfCheck(); }
}
