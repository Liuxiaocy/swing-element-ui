package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.ChartPalette;
import org.swelement.chart.CategoryScale;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表组件基类（设计文档 §7）：三段式布局（标题/图例/绘图区）、四个命名动画通道
 * （enter/tween/hover/legend）、hover 命中与图表 tooltip（ScreenLayer 底座、内容自绘）、
 * 图例点击显隐（保留至少一个可见系列）。间距/字体/颜色全走主题 token。
 * <p>子类实现 {@link #paintPlot}/{@link #locateHover}/{@link #axisInsets}。
 * tooltip 重定位只在命中目标变更时发生（不逐像素跟随，防 EDT 压力，spec §13）。
 */
public abstract class AstChart extends AstDisplayComponent {

    /** 图例行高（px）：色块 12 + 上下留白（评审批 D：20→24，ECharts 惯例）。 */
    private static final int LEGEND_ROW_H = 24;
    /** 图例色块边长（px）。评审批 D：10→12。 */
    private static final int SWATCH = 12;
    /** tooltip 相对命中点的屏幕偏移（px）。 */
    private static final int TIP_OFFSET = 12;
    /** 隐藏系列图例的弱化 alpha。 */
    private static final float OFF_ALPHA = 0.35f;

    /** 动画通道：入场生长。 */
    protected static final String A_ENTER = "enter";
    /** 动画通道：数据值过渡。 */
    protected static final String A_TWEEN = "tween";
    /** 动画通道：hover 高亮淡入。 */
    protected static final String A_HOVER = "hover";
    /** 动画通道：图例显隐 alpha 过渡。 */
    protected static final String A_LEGEND = "legend";

    private ChartData data;
    private String title;
    private boolean legendVisible = true;
    private ChartPalette palette;

    /** 下次 tween 的起点快照（上次绘制时的原始目标值）。 */
    private double[][] lastTargets;
    /** 本次 tween 的起点（dataChanged 时从 lastTargets 捕获）。 */
    private double[][] tweenFrom;

    /** 最近一次图例切换的图例项名（alpha 过渡用），null=无过渡中。
     *  必须按名称匹配而非实例身份：{@link #legendItems()} 每次调用重构建全新 LegendItem
     *  实例，身份比较永不命中（曾致 200ms fade 沦为死代码，T4 评审修复）。 */
    private String fadeName;
    private boolean fadeOut;

    /** hover 状态（子类 locateHover 产出；-1 = 无）。 */
    protected int hoverCategory = -1;
    protected int hoverSeries = -1;

    private Rectangle lastPlot;
    private final List<Rectangle> legendItemRects = new ArrayList<Rectangle>();
    private ScreenLayer tipLayer;

    /** 图例项模型：名称/颜色/是否启用/点击回调。 */
    protected static final class LegendItem {
        public final String name;
        public final Color color;
        public final boolean on;
        public final Runnable onToggle;

        public LegendItem(String name, Color color, boolean on, Runnable onToggle) {
            this.name = name;
            this.color = color;
            this.on = on;
            this.onToggle = onToggle;
        }
    }

    /** tooltip 行：色点 + 名称 + 值。 */
    public static final class TipRow {
        public final Color color;
        public final String name;
        public final String value;

        public TipRow(Color color, String name, String value) {
            this.color = color;
            this.name = name;
            this.value = value;
        }
    }

    /** hover 命中描述：类目/系列索引 + tooltip 内容。 */
    protected static final class HoverInfo {
        public final int category;
        public final int series;
        public final String tipTitle;
        public final List<TipRow> tipRows;

        public HoverInfo(int category, int series, String tipTitle, List<TipRow> tipRows) {
            this.category = category;
            this.series = series;
            this.tipTitle = tipTitle;
            this.tipRows = tipRows;
        }
    }

    /** 初始化：注册四个动画通道 + 安装鼠标监听。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(A_ENTER, 400, Easing::easeOut);
        anim.register(A_TWEEN, 400, Easing::easeInOut);
        anim.register(A_HOVER, 200, Easing::easeOut);
        anim.register(A_LEGEND, 200, Easing::easeOut);
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
        addMouseListener(new MouseAdapter() {
            public void mouseExited(MouseEvent e) {
                setHover(null);
                hideChartTip();
            }
            public void mousePressed(MouseEvent e) { onLegendClick(e.getPoint()); }
        });
        setPreferredSize(new Dimension(480, 320));
    }

    // ==================== 公开 API ====================

    public void setChartData(ChartData d) {
        if (data != null) data.removeListener(dataListener);
        data = d;
        lastTargets = null;
        tweenFrom = null;
        hideChartTip();
        if (data != null) {
            data.addListener(dataListener);
            palette = ChartPalette.resolve(theme());
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    public ChartData getChartData() { return data; }

    public void setTitle(String t) {
        title = t;
        repaint();
    }

    public String getTitle() { return title; }

    public void setLegendVisible(boolean b) {
        legendVisible = b;
        repaint();
    }

    public boolean isLegendVisible() { return legendVisible; }

    // ==================== 数据与 tween ====================

    private final ChartData.ChartDataListener dataListener = new ChartData.ChartDataListener() {
        public void dataChanged() {
            if (lastTargets != null) {
                tweenFrom = lastTargets; // 上次绘制的目标值作为本次过渡起点
                lastTargets = null;
            }
            // 注：tween 进行中再次变更，起点直接取上次目标（非当前插值位置）——
            // 数据集变更是离散事件，V1 接受此简化（spec §7.2 playTo 只承诺单值通道）。
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    /**
     * 当前绘制快照：每可见系列一个 double[]（tween 插值后；null 值→NaN）。
     * 隐藏系列不在结果中（索引与 data.getSeries() 不再一一对应——子类如需系列
     * 元数据请用 {@link #visibleSeries()}）。
     * 同时把原始目标值记录为下次 tween 起点。
     */
    protected List<double[]> paintSeries() {
        List<Series> all = data == null ? Collections.<Series>emptyList() : data.getSeries();
        float p = anim.getProgress(A_TWEEN);
        List<double[]> out = new ArrayList<double[]>();
        double[][] snap = new double[all.size()][];
        for (int si = 0; si < all.size(); si++) {
            Series s = all.get(si);
            List<Double> vals = s.getValues();
            double[] raw = new double[vals.size()];
            for (int i = 0; i < raw.length; i++) {
                Double c = vals.get(i);
                raw[i] = c == null ? Double.NaN : c;
            }
            snap[si] = raw;
            if (!s.isVisible()) continue;
            double[] arr = new double[raw.length];
            for (int i = 0; i < raw.length; i++) {
                double v = raw[i];
                if (!Double.isNaN(v) && p < 1f && tweenFrom != null
                        && si < tweenFrom.length && i < tweenFrom[si].length
                        && !Double.isNaN(tweenFrom[si][i])) {
                    v = tweenFrom[si][i] + (v - tweenFrom[si][i]) * p;
                }
                arr[i] = v;
            }
            out.add(arr);
        }
        lastTargets = snap;
        return out;
    }

    /** 与 paintSeries 同序的可见系列元数据列表。 */
    protected List<Series> visibleSeries() {
        List<Series> out = new ArrayList<Series>();
        if (data == null) return out;
        for (Series s : data.getSeries()) if (s.isVisible()) out.add(s);
        return out;
    }

    // ==================== 色板与颜色 ====================

    protected ChartPalette palette() {
        if (palette == null) palette = ChartPalette.resolve(theme());
        return palette;
    }

    /** 系列生效色：显式覆盖色 > 色板按系列序号。 */
    protected Color effectiveColor(Series s) {
        if (s.getOverrideColor() != null) return s.getOverrideColor();
        return palette().seriesColor(data.getSeries().indexOf(s));
    }

    /** WCAG 对比度（复用 ElementTheme.luminance，与基类 assertContrast 同一公式）。 */
    private static float ratioOn(Color fg, Color bg) {
        float l1 = org.swelement.core.ElementTheme.luminance(fg);
        float l2 = org.swelement.core.ElementTheme.luminance(bg);
        float hi = Math.max(l1, l2), lo = Math.min(l1, l2);
        return (hi + 0.05f) / (lo + 0.05f);
    }

    /**
     * 轴刻度/tooltip 标题文字色：设计 spec §7 指定 textSecondary，但仅当其对 fillBlank
     * 对比度 ≥4.5:1 时可用（WCAG AA 为规范最高优先级）——element-light 的 #909399
     * 对白底仅 3.08:1，此时回退 textRegular（#606266，5.90:1）。
     */
    static Color axisTextColor(org.swelement.core.theme.Theme t) {
        Color secondary = t.getTextSecondary();
        return ratioOn(secondary, t.getFillBlank()) >= 4.5f ? secondary : t.getTextRegular();
    }

    // ==================== 布局与绘制 ====================

    @Override
    public Dimension getPreferredSize() { return new Dimension(480, 320); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int pad = theme().getSpaceGroup();
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            Point axis = axisInsets(capFm); // 子类轴标注边距（left, bottom）
            int y = pad;
            if (title != null) {
                FontMetrics tFm = g2.getFontMetrics(theme().getFontSubtitle());
                g2.setColor(theme().getTextPrimary());
                g2.setFont(theme().getFontSubtitle());
                g2.drawString(title, pad + axis.x, y + tFm.getAscent());
                y += tFm.getHeight() + theme().getSpaceSm();
            }
            legendItemRects.clear();
            List<LegendItem> items = legendItems();
            if (legendVisible && !items.isEmpty()) {
                g2.setFont(theme().getFontCaption());
                float legendP = anim.getProgress(A_LEGEND);
                int x = pad + axis.x;
                for (int i = 0; i < items.size(); i++) {
                    LegendItem it = items.get(i);
                    int tw = capFm.stringWidth(it.name);
                    Rectangle r = new Rectangle(x, y, SWATCH + theme().getSpaceXs() + tw, LEGEND_ROW_H);
                    legendItemRects.add(r);
                    float a = legendAlpha(it, legendP);
                    Color sw = withAlpha(it.color, a);
                    g2.setColor(sw);
                    fillRoundRect(g2, r.x, r.y + (LEGEND_ROW_H - SWATCH) / 2, SWATCH, SWATCH,
                            theme().getRadiusSmall());
                    g2.setColor(withAlpha(it.on ? theme().getTextRegular() : theme().getTextPlaceholder(), a));
                    g2.drawString(it.name, r.x + SWATCH + theme().getSpaceXs(),
                            y + (LEGEND_ROW_H + capFm.getAscent()) / 2f - 1);
                    x += r.width + theme().getSpaceInline();
                }
                y += LEGEND_ROW_H + theme().getSpaceElement();
            }
            Rectangle plot = new Rectangle(pad + axis.x, y,
                    w - pad * 2 - axis.x, h - y - pad - axis.y);
            lastPlot = plot;
            paintPlot(g2, plot, anim.getProgress(A_ENTER), anim.getProgress(A_TWEEN));
        } finally {
            g2.dispose();
        }
    }

    private Color withAlpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(Math.max(0f, Math.min(1f, a)) * 255f));
    }

    /** 最近一次绘制的绘图区矩形（包私有，自检用）。 */
    Rectangle lastPlotRect() { return lastPlot; }

    /** 值 → 绘图区像素 y（上大下小）。 */
    protected int plotY(LinearScale ys, Rectangle plot, double v) {
        return (int) Math.round(plot.y + plot.height * (1d - ys.normalize(v)));
    }

    /** 水平网格线 + 左侧刻度文字 + 底部轴线。 */
    protected void paintYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        // 网格线（不含底边）
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int py = plotY(ys, plot, t);
            if (py < plot.y + plot.height) {
                g2.drawLine(plot.x, py, plot.x + plot.width, py);
            }
        }
        // 底部轴线（评审批 D：borderBase→borderLighter——ECharts/EP 惯例轴线与网格同色或更浅，
        // 原「底轴一条重线压着浅网格」观感）
        g2.setColor(theme().getBorderLighter());
        g2.drawLine(plot.x, plot.y + plot.height, plot.x + plot.width, plot.y + plot.height);
        // 左侧刻度文字
        g2.setColor(axisTextColor(theme()));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            int py = plotY(ys, plot, t);
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            g2.drawString(label, plot.x - gap - lw, py + fm.getAscent() / 2f - 1f);
        }
    }

    /** X 轴类目文字（绘图区下方，带内居中）。 */
    protected void paintXLabels(Graphics2D g2, Rectangle plot, CategoryScale xs, List<String> labels) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(axisTextColor(theme()));
        int y = plot.y + plot.height + theme().getSpaceXs() + fm.getAscent();
        int n = Math.min(labels.size(), xs.getCount());
        for (int i = 0; i < n; i++) {
            String label = labels.get(i);
            int lw = fm.stringWidth(label);
            float cx = (float) (plot.x + xs.bandCenter(i) * plot.width);
            g2.drawString(label, cx - lw / 2f, y);
        }
    }

    /** 子类报告轴标注额外边距：(left, bottom)，基于 caption 字体测量。 */
    protected abstract Point axisInsets(FontMetrics captionFm);

    /** 绘制绘图区内容（数据已由基类插值）。 */
    protected abstract void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP);

    /** hover 命中（返回 null = 无命中）。 */
    protected abstract HoverInfo locateHover(int px, int py);

    /** 图例项（默认=系列；饼图覆写为类目项）。 */
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        if (data == null) return items;
        List<Series> list = data.getSeries();
        for (int i = 0; i < list.size(); i++) {
            final Series s = list.get(i);
            items.add(new LegendItem(s.getName(), effectiveColor(s), s.isVisible(),
                    new Runnable() { public void run() { toggleSeries(s); } }));
        }
        return items;
    }

    /** 图例项当前 alpha：on=1 / off=OFF_ALPHA；被切换项（按 {@code fadeName} 名称匹配，
     *  legendItems() 重建实例后仍命中）在两态间随 legendP 插值。 */
    float legendAlpha(LegendItem it, float legendP) {
        float a = it.on ? 1f : OFF_ALPHA;
        if (it.name.equals(fadeName)) {
            float t = fadeOut ? 1f - legendP : legendP;
            a = OFF_ALPHA + (1f - OFF_ALPHA) * t;
        }
        return a;
    }

    /**
     * 启动图例项 alpha 过渡（A_LEGEND，200ms）：paint 时按名称匹配 legendItems() 中的项，
     * fadingOut=true 由当前态渐隐至 OFF_ALPHA，否则渐显至 1；完成回调清 fadeName。
     * 子类自定义图例（如饼图按类目出项）的点击切换复用本方法驱动过渡。
     */
    protected void startLegendFade(String itemName, boolean fadingOut) {
        fadeOut = fadingOut;
        fadeName = itemName;
        anim.get(A_LEGEND).go(0f, 1f, new Runnable() {
            public void run() { fadeName = null; repaint(); }
        });
        repaint();
    }

    private void toggleSeries(Series s) {
        boolean target = !s.isVisible();
        if (!target) {
            int vis = 0;
            for (Series o : data.getSeries()) if (o.isVisible()) vis++;
            if (vis <= 1) return; // 至少保留一个可见系列
        }
        boolean out = !target;
        s.setVisible(target);
        startLegendFade(s.getName(), out);
    }

    /** 图例点击：命中图例项则触发其 onToggle（顺序与 legendItemRects 一致）。 */
    void onLegendClick(Point p) {
        for (int i = 0; i < legendItemRects.size(); i++) {
            if (legendItemRects.get(i).contains(p)) {
                List<LegendItem> items = legendItems();
                if (i < items.size()) items.get(i).onToggle.run();
                return;
            }
        }
    }

    // ==================== hover 与 tooltip ====================

    private void onMoved(MouseEvent e) {
        for (Rectangle r : legendItemRects) {
            if (r.contains(e.getPoint())) {
                setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                setHover(null);
                hideChartTip();
                return;
            }
        }
        setCursor(java.awt.Cursor.getDefaultCursor());
        HoverInfo hit = locateHover(e.getX(), e.getY());
        if (hit == null) {
            if (hoverCategory != -1 || hoverSeries != -1) {
                hoverCategory = -1;
                hoverSeries = -1;
                hideChartTip();
                repaint();
            }
            return;
        }
        boolean changed = hit.category != hoverCategory || hit.series != hoverSeries;
        hoverCategory = hit.category;
        hoverSeries = hit.series;
        if (changed) {
            anim.go(A_HOVER, 0f, 1f);
            showChartTip(e.getX(), e.getY(), hit);
            repaint();
        }
    }

    private void setHover(HoverInfo ignore) {
        hoverCategory = -1;
        hoverSeries = -1;
        repaint();
    }

    protected void showChartTip(int px, int py, HoverInfo info) {
        hideChartTip();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        TipPanel panel = new TipPanel(info.tipTitle, info.tipRows);
        Dimension pref = panel.getPreferredSize();
        tipLayer = ScreenLayer.forOwner(w);
        tipLayer.setContent(panel, pref.width, pref.height);
        Point loc = new Point(px + TIP_OFFSET, py + TIP_OFFSET);
        SwingUtilities.convertPointToScreen(loc, this);
        tipLayer.setScreenLocation(loc.x, loc.y);
        tipLayer.show();
    }

    protected void hideChartTip() {
        if (tipLayer != null) {
            tipLayer.dispose();
            tipLayer = null;
        }
    }

    @Override
    public void removeNotify() {
        hideChartTip();
        super.removeNotify();
    }

    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        palette = ChartPalette.resolve(newTheme);
        hideChartTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题行 + 「色点 名称 … 值」行，内容自绘（spec §7.3）。 */
    private static final class TipPanel extends JComponent {
        private final String title;
        private final List<TipRow> rows;

        TipPanel(String title, List<TipRow> rows) {
            this.title = title;
            this.rows = rows == null ? Collections.<TipRow>emptyList() : rows;
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int wMax = fm.stringWidth(title);
            for (TipRow r : rows) {
                wMax = Math.max(wMax, fm.stringWidth(r.name) + fm.stringWidth(r.value) + 40);
            }
            int h = theme().getSpaceElement() + (title.isEmpty() ? 0 : fm.getHeight())
                    + rows.size() * fm.getHeight();
            return new Dimension(wMax + t.getSpaceElement() * 2, h + t.getSpaceSm());
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                org.swelement.core.theme.Theme t = theme();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.getFillBlank());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setColor(t.getBorderLight());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setFont(t.getFontCaption());
                FontMetrics fm = g2.getFontMetrics();
                int pad = t.getSpaceSm();
                int y = pad;
                if (!title.isEmpty()) {
                    g2.setColor(axisTextColor(t));
                    g2.drawString(title, pad, y + fm.getAscent());
                    y += fm.getHeight();
                }
                for (TipRow r : rows) {
                    g2.setColor(r.color);
                    g2.fillOval(pad, y + (fm.getHeight() - 8) / 2, 8, 8);
                    int valueW = fm.stringWidth(r.value);
                    g2.setColor(t.getTextRegular());
                    g2.drawString(r.name, pad + 8 + t.getSpaceXs(), y + fm.getAscent());
                    g2.setColor(t.getTextPrimary());
                    g2.drawString(r.value, getWidth() - pad - valueW, y + fm.getAscent());
                    y += fm.getHeight();
                }
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 自检 ====================

    /** 自检专用：模拟图例点击。 */
    void onLegendClickForTest(java.awt.Point p) { onLegendClick(p); }

    @Override
    protected void selfCheck() {
        // ① 布局：无标题无图例时 plot = pad+axisInsets 收缩
        AstChart c = stub();
        c.setSize(480, 320);
        render(c);
        Rectangle p = c.lastPlot;
        assert p.x == 24 + 30 && p.y == 24 : "plot 应含 pad(24)+axis.left(30), got " + p;
        assert p.width == 480 - 48 - 30 : "plot 宽";
        assert p.height == 320 - 24 - 18 - 24 : "plot 高应减 axis.bottom(18), got " + p;

        // ② 标题与图例占位收缩绘图区
        ChartData d = sample();
        c.setTitle("T");
        c.setChartData(d);
        render(c);
        Rectangle p2 = c.lastPlot;
        assert p2.y > p.y : "标题+图例应下移绘图区";
        assert c.legendItemRects.size() == 2 : "图例项数=系列数";

        // ③ 图例点击：隐藏/恢复/保底
        java.awt.Rectangle first = c.legendItemRects.get(0);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2));
        assert !d.getSeries().get(0).isVisible() : "点击图例应隐藏系列";
        d.getSeries().get(1).setVisible(false);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2)); // 隐藏唯一可见→忽略
        assert d.getSeries().get(0).isVisible() : "最后一个可见系列不可被隐藏";
        d.getSeries().get(1).setVisible(true);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2));
        assert !d.getSeries().get(0).isVisible() : "恢复可再次隐藏";
        d.getSeries().get(0).setVisible(true);
        c.anim.get(A_LEGEND).stop();

        // ③b 图例 fade 过渡真实生效：切换后被切换项 alpha 应处于过渡中间值。
        // 若按实例身份匹配 fadeItem，legendItems() 重建的全新实例恒失配、alpha 恒走终值
        // （fade 沦为死代码），本断言失败。
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2)); // 隐藏系列 A，启动 fadeOut
        c.anim.setProgress(A_LEGEND, 0.5f); // 硬置过渡中点（停动画、进度=0.5，确定性）
        java.util.List<LegendItem> li = c.legendItems();
        float fadeA = c.legendAlpha(li.get(0), c.anim.getProgress(A_LEGEND));
        assert fadeA > OFF_ALPHA && fadeA < 1f : "被切换图例项 alpha 应处于中间值, got " + fadeA;
        assert c.legendAlpha(li.get(1), 0.5f) == 1f : "未切换项 alpha 不受影响";
        d.getSeries().get(0).setVisible(true); // 恢复双系列可见（④ 依赖 snap.size()==2）

        // ④ tween：数据变更→快照起点→禁用动画直接落终值
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            java.util.List<double[]> snap = c.paintSeries();
            assert snap.size() == 2 && snap.get(0)[0] == 120d : "绘制快照应为目标值";
            d.getSeries().get(0).setValues(60, 60, 60);
            d.fireChanged();
            snap = c.paintSeries();
            assert snap.get(0)[0] == 60d : "禁用动画时 dataChanged 应直接落新值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ⑤ tooltip 内容：TipPanel 首选尺寸随行数增长
        java.util.List<TipRow> rows = new java.util.ArrayList<TipRow>();
        rows.add(new TipRow(java.awt.Color.RED, "A", "12"));
        TipPanel tp = new TipPanel("标题", rows);
        int h1 = tp.getPreferredSize().height;
        rows.add(new TipRow(java.awt.Color.BLUE, "B", "34"));
        int h2 = new TipPanel("标题", rows).getPreferredSize().height;
        assert h2 > h1 : "tooltip 高度应随行数增长";

        // ⑥ 主题切换：色板重解析（浅→深第一槽随语义色变化）
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            ChartPalette pd = ChartPalette.resolve(org.swelement.core.theme.ThemeManager.getCurrent());
            assert pd.seriesColor(0) != null : "深色色板应可解析";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }

        // ⑦ 图表文字对比度：四主题 × 实际绘制色 on fillBlank ≥ 4.5（WCAG AA 最高优先级）。
        // 轴刻度/tooltip 标题按 axisTextColor 生效色断言（textSecondary 不达标的主题回退
        // textRegular，如 element-light #909399 对白底仅 3.08:1）。
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                assertContrast(axisTextColor(t), t.getFillBlank(), tn + " 轴刻度/tooltip 标题文字", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(), tn + " 图例/tooltip 名称文字", 4.5f);
                assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " tooltip 值文字", 4.5f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

        // ⑧ 移除层级安全（removeNotify→hideChartTip 不抛异常）
        c.removeNotify();

        System.out.println("AstChart self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        d.addSeries(new Series("A", 120d, 200d, 150d));
        d.addSeries(new Series("B", 90d, 130d, 110d));
        return d;
    }

    private AstChart stub() {
        return new AstChart() {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                g2.setColor(java.awt.Color.RED);
                g2.fillRect(plot.x, plot.y, plot.width, plot.height);
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
        };
    }

    /** 离屏渲染。 */
    private static BufferedImage render(AstChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** main：跑基类自检（匿名桩子类）。 */
    public static void main(String[] args) {
        AstChart chart = new AstChart() {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) { }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
        };
        chart.selfCheck();
    }
}
