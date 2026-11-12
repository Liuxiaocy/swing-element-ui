package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.core.Easing;
import org.swelement.framework.util.AstMessages;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * 饼图/环形图（设计文档 §8.3）：取第一个可见系列的值为各项值、类目名为各项名，
 * 扇区色按类目序取色板。12 点钟起弧顺时针（Arc2D start=90°、负 extent）；扇区间 1px
 * 背景色分隔描边；{@link #setDonut(boolean)} 环形（Area 减内圆镂空，ratio 默认 0.6、
 * 钳制 0~0.9）；hover 扇区沿角平分线外扩 4px，tooltip=项名+值+百分比（series 恒 -1，
 * 饼图不区分系列）；图例=类目项（BitSet 逐项开关、至少保留一项，alpha 过渡复用基类
 * {@link AstChart#startLegendFade} 按名匹配）；total≤0 画「暂无数据」。
 */
public class AstPieChart extends AstChart {

    /** hover 扇区沿角平分线外扩距离（px）。 */
    private static final double HOVER_OFFSET = 4d;
    /** hover 外扩动画通道最近一次目标（1=有 hover，0=无；评审批 D：外扩 150ms 过渡）。 */
    private float lastPieHoverTarget = -1f;
    /** 半径 = 绘图区短边一半的收缩量（px）。 */
    private static final int RADIUS_INSET = 4;
    /** 扫角小于该值（度）的扇区不绘制（避免 0 扇区描边闪点）。 */
    private static final double MIN_SWEEP = 0.01d;
    /** 标签启用时饼半径收缩比例（腾出标签带）。 */
    private static final double LABEL_R_SHRINK = 0.72d;
    /** 引导线延伸长度（px，labelLineLength 默认值）。 */
    private static final int LABEL_LINE = 14;
    /** 引导线长度范围（钳制）。 */
    private static final int LABEL_LINE_MIN = 6, LABEL_LINE_MAX = 40;
    /** 薄扇区不画标签的扫角下限（度）。 */
    private static final double MIN_LABELED_SWEEP = 6d;
    /** 扇区分隔描边（1px，fillBlank 色）与引导线描边——常量静态共享（原每帧 new）。 */
    private static final java.awt.BasicStroke SEPARATOR_STROKE = new java.awt.BasicStroke(1f);

    /** 环形模式（默认 false）。 */
    private boolean donut;
    /** 环形内圆半径占比（默认 0.6，钳制 0~0.9）。 */
    private float donutRatio = 0.6f;
    /** 类目可见性：未设置位 = 可见（BitSet 默认 false → 未设置即开）。 */
    private final BitSet itemVisible = new BitSet();
    /** 引导线标签开关（默认 false：关闭时行为与 V1 完全一致）。 */
    private boolean labelEnabled;
    /** 引导线延伸长度（px，钳制 [LABEL_LINE_MIN, LABEL_LINE_MAX]）。 */
    private int labelLineLength = LABEL_LINE;
    /** 最近一次 paint 的标签命中区（与 {@link #labelIndex} 一一对应）。 */
    private final List<Rectangle> labelRects = new ArrayList<Rectangle>();
    /** 标签命中区对应的类目索引。 */
    private final List<Integer> labelIndex = new ArrayList<Integer>();

    /**
     * 创建空数据饼图（setChartData 后开始渲染）。
     */
    public AstPieChart() { }

    /**
     * 用指定数据创建饼图（委托 setChartData 触发首绘）。
     *
     * @param d 图表数据（空安全——空数据绘制空态）
     */
    public AstPieChart(ChartData d) { setChartData(d); }

    /**
     * 切换环形 / 实心饼模式并重绘。
     *
     * @param b true 为环形（中心镂空）
     */
    public void setDonut(boolean b) {
        donut = b;
        repaint();
    }

    /**
     * 是否环形模式。
     *
     * @return 环形返回 true
     */
    public boolean isDonut() { return donut; }

    /** 环形内圆半径占比；越界钳制 0~0.9（0=实心饼）。 */
    public void setDonutRatio(float ratio) {
        donutRatio = Math.max(0f, Math.min(0.9f, ratio));
        repaint();
    }

    /**
     * 读取环形内圆半径占比。
     *
     * @return 占比（设置时已钳制 0~0.9）
     */
    public float getDonutRatio() { return donutRatio; }

    /**
     * 初始化：注册 hover 外扩过渡动画通道，并挂独立的标签点击监听（AWT 多播，不干扰基类图例点击/hover）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 评审批 D：hover 外扩 150ms 过渡（原瞬时无动画）
        anim.register("pieHover", theme().getAnimFast(), Easing::easeInOut);
        // 标签点击：独立 MouseListener（不干扰基类图例点击/ hover——AWT 多播各自触发，
        // 基类 onLegendClick 只命中图例矩形，标签在绘图区不会误触）
        addMouseListener(new MouseAdapter() {
            /**
             * 标签命中点击：落在引导线标签命中矩形时切换对应类目显隐（与图例联动）。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mousePressed(MouseEvent e) {
                for (int k = 0; k < labelRects.size(); k++) {
                    if (labelRects.get(k).contains(e.getPoint())) {
                        toggleItem(labelIndex.get(k));
                        return;
                    }
                }
            }
        });
    }

    // ==================== 引导线标签（V3 T6） ====================

    /** 开关引导线标签：启用后饼半径收缩至原值的 {@link #LABEL_R_SHRINK}，扇区外侧
     *  绘制引导线 + 「类目名 百分比」标签，点击标签可切换该项显隐（与图例联动）。 */
    public void setLabelEnabled(boolean b) {
        labelEnabled = b;
        labelRects.clear();
        repaint();
    }

    /**
     * 引导线标签是否启用。
     *
     * @return 启用返回 true
     */
    public boolean isLabelEnabled() { return labelEnabled; }

    /** 自检专用：最近一次 paint 的标签命中区（包私有转调，防回退断言用）。 */
    List<Rectangle> labelRectsForTest() { return labelRects; }

    /** 引导线延伸长度（px），越界钳制 [6, 40]。 */
    public void setLabelLineLength(int len) {
        labelLineLength = Math.max(LABEL_LINE_MIN, Math.min(LABEL_LINE_MAX, len));
        repaint();
    }

    /**
     * 读取引导线延伸长度。
     *
     * @return 长度（px，设置时已钳制 [6,40]）
     */
    public int getLabelLineLength() { return labelLineLength; }

    /** 绘制与命中共用的有效半径：标签启用时收缩腾出标签带（paint/locate 一致性——
     *  二者必须同走此方法，否则标签开启后命中错位）；关闭时等于 {@link #radiusOf}。 */
    private int effectiveRadius(Rectangle plot) {
        int base = radiusOf(plot);
        return labelEnabled ? (int) Math.round(base * LABEL_R_SHRINK) : base;
    }

    /** 引导线标签绘制（扇区循环后调用一次，独立重扫一遍）：total/vals/enter 与主循环
     *  同参，扫角公式与主循环一致（12 点钟起顺时针、total 同源 visibleTotalForTest），
     *  保证标签锚点与扇区绘制一致。sweep &lt; 6° 的薄扇区不标。 */
    private void drawGuideLabels(Graphics2D g2, Rectangle plot, int cx, int cy, int r,
                                 double total, double[] vals, int n, float enter) {
        labelRects.clear();
        labelIndex.clear();
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(axisTextColor(theme()));
        g2.setStroke(SEPARATOR_STROKE);
        double start = 90d;
        // 左右分侧收集：a = {径向起点x, 径向起点y, 外点x, 外点y, 折点y（compressByY 可调）, 侧向(+1右/-1左), 扇区索引}
        List<double[]> right = new ArrayList<double[]>(), left = new ArrayList<double[]>();
        for (int i = 0; i < n; i++) {
            double v = vals[i];
            double sweep = (itemOn(i) && !Double.isNaN(v) && v >= 0 && total > 1e-12)
                    ? v / total * 360d * enter : 0d;
            if (sweep < MIN_LABELED_SWEEP) { start -= sweep; continue; }
            double midDeg = start - sweep / 2d; // 扇区角分线（与主循环同一公式）
            double rad = Math.toRadians(midDeg);
            // 方向公式必须与主循环 Arc2D 同式（用户反馈：引导线指向错误扇区，隐藏项时
            // 与相邻扇区互换）：屏幕 x = cos(a)、y = −sin(a)。旧实现误用 (sin, −cos)
            // 相当于整体偏转 90°——甲指向 12 点钟边界、隐藏乙后甲/丙指向互换
            double dx = Math.cos(rad), dy = -Math.sin(rad);
            // 修复（用户反馈：连接线未与图形区域连接）：径向段起点必须在扇区边缘 r 处——
            // 旧实现直接从 r+labelLineLength 外点起笔，饼边缘到外点之间悬空 labelLineLength px
            int sx = (int) Math.round(cx + dx * r), sy = (int) Math.round(cy + dy * r);
            int ex = (int) Math.round(cx + dx * (r + labelLineLength));
            int ey = (int) Math.round(cy + dy * (r + labelLineLength));
            String text = textFor(i, vals, total);
            boolean isRight = (ex + fm.stringWidth(text) / 2.0) >= cx;
            double[] a = {sx, sy, ex, ey, ey, isRight ? 1 : -1, i};
            (isRight ? right : left).add(a);
            start -= sweep;
        }
        compressByY(right);
        compressByY(left);
        drawSide(g2, right, fm, cx, r, total, true, vals);
        drawSide(g2, left, fm, cx, r, total, false, vals);
    }

    /**
     * 同侧标签按外点<b>自然 y（a[3]）</b>排序后步进压缩（最小间距 = 行高，调整折点 y = a[4]）。
     * 几何与所属扇区索引（a[6]）作为整体参与排序——排序重排后标签文字仍跟随自身几何
     * （旧实现几何/索引分离排序，重排后文字挂到别的扇区上）。
     */
    private void compressByY(List<double[]> side) {
        side.sort((a, b) -> Double.compare(a[3], b[3]));
        for (int i = 1; i < side.size(); i++) {
            double minY = side.get(i - 1)[4] + fmRowHeight();
            if (side.get(i)[4] < minY) side.get(i)[4] = minY;
        }
    }

    /** 单侧标签绘制：两段式引导线（ECharts labelLine 同构）+ 文本 + 命中区。
     *  径向段 = 扇区边缘 (sx,sy) → 外点 (ex,ey)（长度 labelLineLength，紧贴图形区域——
     *  用户反馈「连接线未与图形区域连接」修复）；斜段 = 外点 → 水平折点 (elbowX, ly)。
     *  扇区索引随几何整体排序（a[6]），文字始终跟随自身几何。 */
    private void drawSide(Graphics2D g2, List<double[]> side,
                          FontMetrics fm, int cx, int r, double total, boolean right,
                          double[] vals) {
        for (int k = 0; k < side.size(); k++) {
            double[] a = side.get(k);
            int sx = (int) Math.round(a[0]), sy = (int) Math.round(a[1]);
            int ex = (int) Math.round(a[2]), ey = (int) Math.round(a[3]);
            int ly = (int) Math.round(a[4]);
            int dir = (int) a[5];
            int sliceIdx = (int) a[6];
            int elbowX = cx + dir * (r + labelLineLength);
            g2.drawLine(sx, sy, ex, ey);       // 径向段：扇区边缘 → 外点（与饼面连接）
            g2.drawLine(ex, ey, elbowX, ly);   // 斜段：外点 → 水平折点
            String text = textFor(sliceIdx, vals, total);
            int textX = right ? elbowX + 4 : elbowX - 4 - fm.stringWidth(text);
            g2.drawString(text, textX, ly + fm.getAscent() / 2f);
            labelRects.add(new Rectangle(Math.min(textX, elbowX), ly - fm.getAscent() / 2,
                    Math.abs(textX - elbowX) + fm.stringWidth(text) + 4, fm.getHeight()));
            labelIndex.add(sliceIdx);
        }
    }

    /** 标签文本：类目名 + 占比百分比（占比口径与 tooltip 一致：v/total，负值按 0）。 */
    private String textFor(int i, double[] vals, double total) {
        double pct = total > 1e-12 ? (vals[i] < 0 ? 0 : vals[i]) / total * 100d : 0d;
        return legendName(i) + " " + String.format(java.util.Locale.CHINA, "%.1f%%", pct);
    }

    private int fmRowHeight() {
        return getFontMetrics(theme().getFontCaption()).getHeight();
    }

    // ==================== 绘制 ====================

    /**
     * 饼图无坐标轴：内边距恒 (0,0)。
     *
     * @param capFm 标题字体度量（未使用）
     * @return (0,0)
     */
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        return new Point(0, 0); // 饼图无轴
    }

    /**
     * 饼/环扇区绘制：空数据时清空标签命中区（防幽灵点击）；按有效值序列绘制扇区（入场比例截断角度），环形按 donutRatio 镂空；标签启用时收缩半径并绘制引导线标签且登记命中区。
     *
     * @param g2 画布
     * @param plot 绘图区矩形
     * @param enterP 入场动画进度 0-1
     * @param tweenP 数据切换插值进度
     */
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0 || d.getSeriesCount() == 0) {
            labelRects.clear(); // 防幽灵点击区：空数据路径残留上一帧标签命中区会静默 toggleItem
            labelIndex.clear();
            return;
        }
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) {
            labelRects.clear();
            labelIndex.clear();
            return;
        }
        double[] vals = ps.get(0); // 饼图语义：第一个可见系列的值为各项值
        int n = Math.min(d.getCategoryCount(), vals.length);
        // 类目可见性（图例逐项开关；默认全开）。越界防御：基类 dataChanged 不重置
        // hoverCategory（T4 已知 minor），只在 0~n-1 循环内比较，陈旧索引自然失配。
        double total = visibleTotalForTest(); // 负值按 0 跳过（Excel 策略，V2 spec §9）
        if (total <= 1e-12) {
            g2.setFont(theme().getFontCaption());
            // 占位文字不用 textPlaceholder（对 fillBlank 仅 ~1.6:1，违反 WCAG AA；
            // AstFloatField 同因派生），axisTextColor 各主题已断言 ≥4.5
            g2.setColor(axisTextColor(theme()));
            FontMetrics fm = g2.getFontMetrics();
            String msg = AstMessages.get("empty.default");
            g2.drawString(msg, plot.x + (plot.width - fm.stringWidth(msg)) / 2f,
                    plot.y + plot.height / 2f + fm.getAscent() / 2f);
            labelRects.clear(); // 「暂无数据」分支同样清残留命中区（终审 Important 修复）
            labelIndex.clear();
            return;
        }
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int R = effectiveRadius(plot); // 标签启用时收缩腾出标签带（与 locateHover 同口径）
        float enter = Math.max(0f, Math.min(1f, enterP));
        // 累计扫角（12 点钟顺时针；Arc2D 角逆时针为正 → 用负 extent）
        double start = 90d;
        // hover 目标变化 → 驱动外扩过渡（评审批 D）
        float pieHoverTarget = hoverCategory >= 0 ? 1f : 0f;
        if (pieHoverTarget != lastPieHoverTarget) {
            lastPieHoverTarget = pieHoverTarget;
            anim.goTo("pieHover", pieHoverTarget);
        }
        BasicStroke separator = SEPARATOR_STROKE; // 静态共享（原每帧 new BasicStroke(1f)）
        for (int i = 0; i < n; i++) {
            double v = vals[i];
            if (!itemOn(i) || Double.isNaN(v) || v < 0) continue; // 负值按 0：不画扇区（Excel 策略，V2 spec §9）
            double sweep = total > 1e-12 ? (v / total) * 360d * enter : 0d;
            if (sweep <= MIN_SWEEP) continue;
            Color color = palette().seriesColor(i);
            // hover 外扩：沿扇区角平分线偏移 4px × pieHover 过渡（评审批 D：原瞬时无动画；
            // Arc2D 角 y 向上、屏幕 y 向下 → oy 取负）
            int ox = 0, oy = 0;
            if (hoverCategory == i) {
                float hp = anim.getProgress("pieHover");
                double mid = Math.toRadians(start - sweep / 2d);
                ox = (int) Math.round(Math.cos(mid) * HOVER_OFFSET * hp);
                oy = (int) -Math.round(Math.sin(mid) * HOVER_OFFSET * hp);
            }
            Arc2D.Float slice = new Arc2D.Float(cx - R + ox, cy - R + oy, R * 2f, R * 2f,
                    (float) start, (float) -sweep, Arc2D.PIE);
            g2.setColor(color);
            if (donut && donutRatio > 0f) {
                int ir = Math.round(R * donutRatio);
                Area area = new Area(slice);
                area.subtract(new Area(new Ellipse2D.Float(
                        cx - ir + ox, cy - ir + oy, ir * 2f, ir * 2f)));
                g2.fill(area);
                // 分隔描边只描可见环带轮廓：PIE 轮廓的径向线会穿过镂空区，
                // 在非 fillBlank 底色上留下穿过圆心的白色伪影
                g2.setColor(theme().getFillBlank());
                g2.setStroke(separator);
                g2.draw(area);
            } else {
                g2.fill(slice);
                // 1px 背景色分隔（沿扇区轮廓描边，相邻扇区间即成 1px 间隙）
                g2.setColor(theme().getFillBlank());
                g2.setStroke(separator);
                g2.draw(slice);
            }
            start -= sweep;
        }
        // 引导线标签（V3 T6）：扇区循环后独立重扫一遍，total/vals/enter 与主循环同参，
        // 扫角公式一致，保证标签锚点与扇区绘制/命中一致
        if (labelEnabled) {
            drawGuideLabels(g2, plot, cx, cy, R, total, vals, n, enter);
        }
    }

    /**
     * hover 定位：半径（与绘制同口径，环形镂空区不命中）+ 12 点钟顺时针角度定位扇区；提示行为「值 (百分比)」，series 恒 -1（饼图不区分系列）。
     *
     * @param px 指针 x（组件坐标）
     * @param py 指针 y（组件坐标）
     * @return 命中扇区信息；未命中 / 空数据返回 null
     */
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getSeriesCount() == 0 || d.getCategoryCount() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null) return null;
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int dx = px - cx, dy = py - cy;
        int R = effectiveRadius(plot); // 与 paintPlot 同口径（标签开启时同样收缩）
        double r = Math.sqrt(dx * dx + (double) dy * dy);
        if (r > R || r < (donut ? R * donutRatio : 0d)) return null; // 环形镂空区不命中
        // 屏幕角 → 图表角（12 点钟=0°，顺时针增）：atan2(x, −y)
        double deg = Math.toDegrees(Math.atan2(dx, -dy));
        if (deg < 0) deg += 360d;
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) return null;
        double[] vals = ps.get(0);
        int n = Math.min(d.getCategoryCount(), vals.length);
        double total = visibleTotalForTest(); // 与 paintPlot 同口径：负值按 0（V2 spec §9）
        int slice = locateSlice(deg, total, vals, n);
        if (slice < 0 || slice >= n) return null; // 陈旧数据防御（T4 已知 hover 不重置）
        double v = vals[slice];
        String name = slice < d.getCategories().size() ? d.getCategories().get(slice) : "";
        List<TipRow> rows = new ArrayList<TipRow>();
        rows.add(new TipRow(palette().seriesColor(slice), name,
                LinearScale.formatTick(v, 0.001d) + " ("
                        + String.format("%.1f%%", total > 1e-12 ? v / total * 100d : 0d) + ")"));
        // series 恒 -1：饼图 hover 不区分系列（基类 hoverSeries 为绝对系列索引语义）
        return new HoverInfo(slice, -1, name.isEmpty() ? AstMessages.get("pie.percent") : name, rows);
    }

    // ==================== 类目图例 ====================

    /**
     * 类目级图例：每个类目一项（色取 palette、点击切换显隐、隐藏项划线）。
     *
     * @return 图例项列表（空数据为空表）
     */
    @Override
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        ChartData d = getChartData();
        if (d == null) return items;
        for (int i = 0; i < d.getCategoryCount(); i++) {
            final int idx = i;
            String name = legendName(i);
            items.add(new LegendItem(name, palette().seriesColor(i), itemOn(i),
                    new Runnable() { public void run() { toggleItem(idx); } }));
        }
        return items;
    }

    /** 类目 i 的图例名（类目名缺失时兜底）。 */
    private String legendName(int i) {
        ChartData d = getChartData();
        return d != null && d.getCategories().size() > i
                ? d.getCategories().get(i) : AstMessages.getFmt("pie.item", String.valueOf(i));
    }

    /** 图例点击：切换类目显隐（至少保留一项可见）；alpha 过渡复用基类 startLegendFade
     *  按名称匹配驱动 A_LEGEND——不自行操作 A_LEGEND/fadeName（基类已封装）。 */
    private void toggleItem(int idx) {
        ChartData d = getChartData();
        if (d == null || idx < 0 || idx >= d.getCategoryCount()) return; // 数据已换/越界防御
        boolean target = !itemOn(idx);
        if (!target) {
            int onCount = 0;
            for (int i = 0; i < d.getCategoryCount(); i++) if (itemOn(i)) onCount++;
            if (onCount <= 1) return; // 至少保留一项可见
        }
        if (target) itemVisible.clear(idx); else itemVisible.set(idx);
        startLegendFade(legendName(idx), !target); // fadingOut = 该项即将隐藏
        repaint();
    }

    private boolean itemOn(int i) { return !itemVisible.get(i); }

    /** 可见项正值和（paint/locate/自检共用口径；负值按 0 跳过——Excel 策略，V2 spec §9）。 */
    double visibleTotalForTest() {
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) return 0d;
        double[] vals = ps.get(0);
        double total = 0d;
        ChartData d = getChartData();
        int n = d == null ? 0 : Math.min(d.getCategoryCount(), vals.length);
        for (int i = 0; i < n; i++) {
            if (!itemOn(i) || Double.isNaN(vals[i]) || vals[i] < 0) continue;
            total += vals[i];
        }
        return total;
    }

    // ==================== 角度数学 ====================

    /** 图表角（度，12 点钟=0 顺时针）→ 扇区索引；未命中返回 -1。 */
    private int locateSlice(double deg, double total, double[] vals, int n) {
        if (total <= 1e-12) return -1;
        int lastVis = lastVisibleIndex(vals, n);
        if (lastVis < 0) return -1;
        double acc = 0d;
        for (int i = 0; i < n; i++) {
            if (!itemOn(i) || Double.isNaN(vals[i]) || vals[i] < 0) continue; // 负值不画不命中
            double sweep = vals[i] / total * 360d;
            if (deg < acc + sweep || i == lastVis) {
                if (deg <= acc + sweep) return i;
            }
            acc += sweep;
        }
        // 浮点尾差：落在最末扇区末尾
        return lastVis;
    }

    private int lastVisibleIndex(double[] vals, int n) {
        int last = -1;
        for (int i = 0; i < n; i++) if (itemOn(i) && !Double.isNaN(vals[i]) && vals[i] >= 0) last = i;
        return last;
    }

    /** 自检专用：直接按采样角（度，12 点钟=0 顺时针）查扇区。 */
    static int locateSliceForTest(AstPieChart pie, double deg) {
        ChartData d = pie.getChartData();
        if (d == null) return -1;
        List<double[]> ps = pie.paintSeries();
        if (ps.isEmpty()) return -1;
        double[] vals = ps.get(0);
        return pie.locateSlice(deg, pie.visibleTotalForTest(), vals,
                Math.min(d.getCategoryCount(), vals.length));
    }

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 非刷选消费方（spec §6.2 消费方=散点/折线）：本类型恒无命中。 */
    @Override
    protected List<Integer> hitTestBrush(Rectangle selection) {
        return java.util.Collections.emptyList();
    }

    /**
     * 饼图非刷选消费方：恒空集。
     *
     * @param indices 刷选类目下标（未使用）
     * @return 空表
     */
    @Override
    protected List<double[]> brushPoints(List<Integer> indices) {
        return java.util.Collections.emptyList();
    }

    // ==================== 自检 ====================

    /**
     * 自检：禁用动画后执行渲染、hover 命中、引导线标签、环形镂空与图例联动等断言。
     */
    @Override
    protected void selfCheck() {
        super.selfCheck();
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            // 注：必须先禁动画再建图（T5/T6 同因）——构造内 setChartData 的 go(A_ENTER)
            // 若真实起播，离屏渲染发生在数毫秒内、enter≈0，像素断言拿到零扫角（非确定性红）。
            AstPieChart pie = new AstPieChart(sample()); // 3 类目：100/60/40
            pie.setSize(480, 320);

            // ① 12 点钟起弧：中心正上方内侧 = 第 0 项色。探针取图表角 5°（避开 12 点钟整的
            //    扇区分隔描边——首尾扇区边界恰在 12 点钟线上），起弧错到 3 点钟或逆时针时该点
            //    落入末扇区（第 2 项色），断言失败
            BufferedImage img = render(pie);
            Rectangle plot = pie.lastPlotRect();
            int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
            int R = radiusOf(plot);
            int[] p5 = probeAt(cx, cy, R - 6, 5d);
            assert colorNear(img, p5[0], p5[1], itemColor(pie, 0))
                    : "12 点钟应为第 0 项色";

            // ② 扇区占比角度：右侧 3 点钟应为第 0 项（100/200 = 180° 覆盖图表角 0°~180°）
            int[] p90 = probeAt(cx, cy, R - 6, 90d);
            assert colorNear(img, p90[0], p90[1], itemColor(pie, 0))
                    : "3 点钟应仍属第 0 项（占 180°）";

            // ③ donut 中心镂空：圆心非第 0 项色；环带（外缘内侧）应为第 0 项色
            pie.setDonut(true);
            img = render(pie);
            assert !colorNear(img, cx, cy, itemColor(pie, 0)) : "环形中心应镂空";
            assert colorNear(img, p5[0], p5[1], itemColor(pie, 0)) : "环带应有色";
            pie.setDonut(false);

            // ④ donutRatio 钳制
            pie.setDonutRatio(1.5f);
            assert pie.getDonutRatio() == 0.9f : "ratio 上限 0.9";
            pie.setDonutRatio(-1f);
            assert pie.getDonutRatio() == 0f : "ratio 下限 0";
            pie.setDonutRatio(0.6f);

            // ⑤ hover 命中角数学：0°（12 点钟）→ 第 0 项；185° → 第 1 项；300° → 第 2 项
            assert locateSliceForTest(pie, 0d) == 0 : "12 点钟命中第 0 项";
            assert locateSliceForTest(pie, 185d) == 1 : "185° 命中第 1 项";
            assert locateSliceForTest(pie, 300d) == 2 : "300° 命中第 2 项";

            // ⑤b hover 外扩：非 hover 时第 1 项角平分线（180°+108°/2=234°）圆外 R+2~R+3 无色；
            //    hover 后扇区外扩 4px，该环带应出现第 1 项色
            assert ringCount(pie, cx, cy, R + 2, R + 3, 234d, itemColor(pie, 1)) == 0
                    : "非 hover 时圆外不应有第 1 项色";
            pie.hoverCategory = 1;
            assert ringCount(pie, cx, cy, R + 2, R + 3, 234d, itemColor(pie, 1)) > 0
                    : "hover 扇区应沿角平分线外扩覆盖圆外 R+2 处";
            pie.hoverCategory = -1;

            // ⑤c hover 命中：tooltip 行=项名+值+百分比；series 恒 -1（饼图不区分系列）
            HoverInfo hit = pie.locateHover(p5[0], p5[1]);
            assert hit != null && hit.category == 0 && hit.series == -1
                    : "5° 处应命中第 0 项且 series=-1";
            assert hit.tipRows.size() == 1 && hit.tipRows.get(0).value.endsWith("%)")
                    : "tooltip 应为 项名+值+百分比";
            assert pie.locateHover(2, 2) == null : "圆外不应命中";

            // ⑥ 图例=类目项（覆写 legendItems）
            assert pie.legendItems().size() == 3 : "饼图图例应为类目项";
            assert pie.legendItems().get(0).name.equals("A") && pie.legendItems().get(0).on
                    : "图例项名与初态";

            // ⑥b 图例逐项开关：BitSet 可见性 + 至少保留一项（走 onToggle 回调全链路）
            pie.legendItems().get(1).onToggle.run(); // 隐藏 B
            assert !pie.legendItems().get(1).on : "切换后第 1 项应隐藏";
            assert countColor(render(pie), itemColor(pie, 1)) == 0 : "隐藏项扇区应消失";
            pie.legendItems().get(0).onToggle.run(); // 隐藏 A（剩 C 可见）
            assert !pie.legendItems().get(0).on : "第 0 项应隐藏";
            pie.legendItems().get(2).onToggle.run(); // 唯一可见项 → 忽略
            assert pie.legendItems().get(2).on : "唯一可见项不可被隐藏";
            pie.legendItems().get(0).onToggle.run(); // 恢复
            pie.legendItems().get(1).onToggle.run();
            assert pie.legendItems().get(0).on && pie.legendItems().get(1).on
                    && pie.legendItems().get(2).on : "全部恢复可见";
            assert countColor(render(pie), itemColor(pie, 1)) > 0 : "恢复后扇区应重现";

            // ⑦ 空数据安全 + 全零值画「暂无数据」不抛异常
            render(new AstPieChart());
            ChartData dz = new ChartData(java.util.Arrays.asList("A", "B"));
            dz.addSeries(new Series("Z", 0d, 0d));
            render(new AstPieChart(dz));

            // ⑦b 幽灵标签命中区防回退（终审 Important）：带标签渲染后切空数据/全零数据
            //    再渲染，提前 return 路径必须清空 labelRects——否则点击旧标签带会静默
            //    toggleItem（残留矩形落在新数据的图例/扇区语义之外）
            AstPieChart ghost = new AstPieChart(sample());
            ghost.setSize(480, 320);
            ghost.setLabelEnabled(true);
            render(ghost);
            assert !ghost.labelRectsForTest().isEmpty() : "带标签渲染后应有标签命中区";
            ghost.setChartData(new ChartData(java.util.Arrays.asList("A", "B"))); // 无系列 → 空数据路径
            render(ghost);
            assert ghost.labelRectsForTest().isEmpty() : "空数据渲染后标签命中区应清空";
            ChartData dz2 = new ChartData(java.util.Arrays.asList("A", "B"));
            dz2.addSeries(new Series("Z", 0d, 0d)); // 全零 → 「暂无数据」路径
            ghost.setChartData(dz2);
            render(ghost);
            assert ghost.labelRectsForTest().isEmpty() : "全零数据渲染后标签命中区应清空";

            // ⑧ 占位文字对比度：绘制用 axisTextColor（各主题对 fillBlank ≥4.5，基类 ⑦ 已四主题
            //    断言同一色对），此处显式绑定占位用途，防止回退到不达 AA 的 textPlaceholder
            assertContrast(axisTextColor(theme()), theme().getFillBlank(), "饼图占位文字", 4.5f);

            // ⑨ 负值 clamp-0：混合符号数据只画正值项，角度按正值和归一（Excel 策略，V2 spec §9；
            //    动画已在本方法开头禁用，构造即全量扫角）
            ChartData dm = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            dm.addSeries(new Series("M", 100d, -20d, 60d));
            AstPieChart pm = new AstPieChart(dm);
            pm.setSize(480, 320);
            render(pm);
            assert pm.visibleTotalForTest() == 160d
                    : "total 应只含正值 160, got " + pm.visibleTotalForTest();
            assert locateSliceForTest(pm, 10d) == 0 : "10° 属甲（100/160）";
            assert locateSliceForTest(pm, 300d) == 2 : "300° 属丙（60/160 段 225°~360°）";

            // ⑩ 引导线标签（V3 T6）：启用后标签带（收缩半径外、绘图区内）存在引导线/
            //    文字的不透明像素；关闭为默认态，行为与 V1 完全一致（effectiveRadius==radiusOf）
            AstPieChart labeled = new AstPieChart(sample()); // 3 类目：100/60/40 三正值扇区
            labeled.setSize(480, 320);
            BufferedImage without = render(labeled); // 关闭标签基线（V1 现状）
            labeled.setLabelEnabled(true);
            BufferedImage withLabels = render(labeled);
            Rectangle lp = labeled.lastPlotRect();
            int rFull = radiusOf(lp);
            int rSmall = (int) Math.round(rFull * LABEL_R_SHRINK);
            boolean labelInkOutside = false;
            int bandDiff = 0;
            for (int x = lp.x; x < lp.x + lp.width; x++)
                for (int y = lp.y; y < lp.y + lp.height; y++) {
                    double dist = Math.hypot(x - (lp.x + lp.width / 2.0),
                            y - (lp.y + lp.height / 2.0));
                    if (dist <= rSmall + 6 || dist >= lp.width / 2.0) continue;
                    if (((withLabels.getRGB(x, y) >>> 24) & 0xFF) >= 200) {
                        labelInkOutside = true; // 标签带（收缩半径外）存在引导线/文字像素
                    }
                    if (withLabels.getRGB(x, y) != without.getRGB(x, y)) {
                        bandDiff++; // 与关闭基线逐像素对比：标签带出现新增/变化像素
                    }
                }
            assert labelInkOutside : "启用标签后标签带应有像素（引导线/文字）";
            assert bandDiff > 0 : "启用标签后标签带应相对关闭基线出现新增像素"
                    + "（半径收缩 + 引导线/文字）";
            // ⑩b（用户反馈修复）引导线径向段必须与扇区边缘连接：样例甲（50%）分角线在
            // arc 0° = 3 点钟方向（朝右），径向段中点（rSmall 与 rSmall+LABEL_LINE 之间）
            // 应有线条墨——旧实现从 r+LABEL_LINE 外点起笔，该处为空（连接线悬空）。
            // 注：1px drawLine 在 AA 下跨相邻两行各 ~50% alpha（T4 影线先例同款），
            // 故取相邻两行 alpha 最大值判定
            int pcx = lp.x + lp.width / 2, pcy = lp.y + lp.height / 2;
            int probeX = pcx + rSmall + LABEL_LINE / 2;
            int aT = (withLabels.getRGB(probeX, pcy) >>> 24) & 0xFF;
            int aB = (withLabels.getRGB(probeX, pcy - 1) >>> 24) & 0xFF;
            assert Math.max(aT, aB) >= 100
                    : "引导线径向段应贴扇区边缘（连接线不悬空）, aT=" + aT + " aB=" + aB;
            // ⑩c（用户反馈修复）引导线指向必须落在自身扇区内：隐藏乙（甲 100 / 丙 40，
            // total=140）后甲分角线在 arc −38.6°（右下）、丙分角线在 arc 141.4°（左上）——
            // 分角线上、扇区边缘内侧的像素必须是各自扇区色。旧方向公式 (sin,−cos) 整体
            // 偏转 90°：甲指向丙、丙指向甲，本断言可真实抓住该缺陷。
            labeled.toggleItem(1); // 隐藏乙
            BufferedImage hiddenMid = render(labeled);
            int hcx = lp.x + lp.width / 2, hcy = lp.y + lp.height / 2;
            double sweepJia = 100d / 140d * 360d, sweepBing = 40d / 140d * 360d;
            double[] mids = {90d - sweepJia / 2d,
                             90d - sweepJia - sweepBing / 2d};
            Color[] wants = {palette().seriesColor(0), palette().seriesColor(2)};
            String[] names = {"甲", "丙"};
            for (int k = 0; k < 2; k++) {
                double rk = Math.toRadians(mids[k]);
                int pxIn = (int) Math.round(hcx + Math.cos(rk) * (rSmall - 4));
                int pyIn = (int) Math.round(hcy - Math.sin(rk) * (rSmall - 4));
                Color got = new Color(hiddenMid.getRGB(pxIn, pyIn));
                Color want = wants[k];
                assert Math.abs(got.getRed() - want.getRed()) <= 12
                        && Math.abs(got.getGreen() - want.getGreen()) <= 12
                        && Math.abs(got.getBlue() - want.getBlue()) <= 12
                        : names[k] + " 引导线应指向自身扇区（分角线边缘内侧应为 "
                          + names[k] + " 色）, got " + got;
            }
            labeled.toggleItem(1); // 恢复乙可见（后续/重复自检不受影响）

            // ⑩d（用户需求）多小扇区同侧标签防重叠：9 类目（含多个相邻小占比）全部标注，
            // 所有标签命中区两两不相交（compressByY 同侧最小间距 = 行高 + 左右分侧隔离）
            java.util.List<String> manyCats = new ArrayList<String>();
            List<Double> manyVals = new ArrayList<Double>();
            double[] mv = {30d, 22d, 12d, 9d, 8d, 7d, 6d, 4d, 2d};
            for (int i = 0; i < mv.length; i++) {
                manyCats.add("渠道" + (i + 1));
                manyVals.add(mv[i]);
            }
            ChartData dMany = new ChartData(manyCats);
            dMany.addSeries(new Series("访问量", manyVals));
            AstPieChart many = new AstPieChart(dMany);
            many.setSize(520, 400);
            many.setLabelEnabled(true);
            BufferedImage manyImg = render(many);
            java.util.List<Rectangle> mRects = many.labelRectsForTest();
            assert mRects.size() == mv.length : "9 类目应全部标注, got " + mRects.size();
            for (int i = 0; i < mRects.size(); i++)
                for (int j = i + 1; j < mRects.size(); j++)
                    assert !mRects.get(i).intersects(mRects.get(j))
                            : "相邻小扇区标签不得重叠, [" + i + "]x[" + j + "]";
            boolean manyInk = false;
            for (int y = 0; y < manyImg.getHeight() && !manyInk; y += 2)
                for (int x = 0; x < manyImg.getWidth() && !manyInk; x += 2)
                    if (((manyImg.getRGB(x, y) >>> 24) & 0xFF) >= 200) manyInk = true;
            assert manyInk : "多小扇区图应有可见绘制";
            // 防重叠步进：compressByY 直测——同侧两标签压缩到最小行距（7 元素布局：
            // 排序键 = a[3] 自然 y、压缩目标 = a[4] 折点 y、a[6] = 扇区索引随几何整体排序）
            java.util.List<double[]> side = new java.util.ArrayList<double[]>();
            side.add(new double[]{0, 0, 0, 0, 10, 1, 0});
            side.add(new double[]{0, 0, 0, 0, 12, 1, 1});
            compressByY(side);
            assert side.get(1)[4] - side.get(0)[4] >= fmRowHeight()
                    : "同侧标签应被压缩到最小行距";

            // ⑪ W6 批次 B 受益钉（T1）：基类统一点击回调零改动覆盖饼图——真窗 + Robot
            //     命中点单击派发 (category=命中扇区, series 恒 -1)，与 locateHover 同口径
            //     （网格探针形态复用基类 ⑬；正钉+四反钉全量已在基类 ⑬ 覆盖，此处为
            //     扇区语义抽查 + 零改动回归）
            ChartClickEvent pieClick = pie.selfCheckClickPin();
            assert pieClick != null || java.awt.GraphicsEnvironment.isHeadless()
                    : "⑪ 非交互环境外点击钉应执行";
            if (pieClick != null) {
                assert pieClick.getSeries() == -1
                        : "⑪ 饼图点击 series 应恒 -1（扇区语义，与 hover 同口径）";
                assert pieClick.getCategory() >= 0 && pieClick.getCategory() < 3
                        : "⑪ 饼图点击 category 应为命中扇区下标, got " + pieClick.getCategory();
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        // 评审批 D：外扩过渡 = fast 档（150ms）
        assert anim.get("pieHover") != null : "pieHover 通道应已注册";
        assert anim.get("pieHover").getBaseDurationMs() == theme().getAnimFast()
                : "hover 外扩过渡应为 fast 档, got " + anim.get("pieHover").getBaseDurationMs();
        System.out.println("AstPieChart self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("A", "B", "C"));
        d.addSeries(new Series("销量", 100d, 60d, 40d));
        return d;
    }

    /** 扇区半径：绘图区短边一半 − 4px（下限 8px，防极小尺寸负半径）。 */
    private static int radiusOf(Rectangle plot) {
        return Math.max(8, Math.min(plot.width, plot.height) / 2 - RADIUS_INSET);
    }

    /** 自检用：类目 i 的扇区色（与 paintPlot 同源：色板按类目序）。 */
    private static Color itemColor(AstPieChart pie, int i) {
        return pie.palette().seriesColor(i);
    }

    /** 自检用：图表角坐标（12 点钟=0° 顺时针）→ 屏幕像素。 */
    private static int[] probeAt(int cx, int cy, int r, double chartDeg) {
        double rad = Math.toRadians(chartDeg);
        return new int[]{(int) Math.round(cx + Math.sin(rad) * r),
                (int) Math.round(cy - Math.cos(rad) * r)};
    }

    /** 自检用：渲染 chart 后沿图表角 deg 方向半径 fromR~toR 逐像素取色，返回命中 color 次数。 */
    private int ringCount(AstPieChart chart, int cx, int cy, int fromR, int toR,
                          double deg, Color color) {
        BufferedImage img = render(chart);
        int n = 0;
        for (int r = fromR; r <= toR; r++) {
            int[] p = probeAt(cx, cy, r, deg);
            if (colorNear(img, p[0], p[1], color)) n++;
        }
        return n;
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

    private static BufferedImage render(AstPieChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) { new AstPieChart().selfCheck(); }
}
