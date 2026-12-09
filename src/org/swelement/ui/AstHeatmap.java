package org.swelement.ui;

import org.swelement.chart.ColorScale;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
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
import java.awt.image.BufferedImage;

/**
 * 类目网格热力图（V3 spec §5）：行×列值矩阵，ColorScale 连续着色，空格不画不命中。
 * 色条图例（右侧垂直渐变 + min/max 标注）+ 可选行列标题 + hover 单元格 tooltip。
 * 固定值域 {@link #setValueRange}（W16-T4：着色与色条标注同源、域外值钳 [0,1]）+
 * 值格式化器 {@link #setValueFormatter}（tooltip 与色条标注同源）。
 * 动画："fade" 通道 theme().getAnimSlow() 慢档 easeOut 入场整体 alpha；主题切换重绘。
 */
public class AstHeatmap extends AstDisplayComponent {

    /** 单元格间隙（px，露底色）。 */
    private static final int CELL_GAP = 1;
    /** 色条宽（px）。 */
    private static final int BAR_W = 14;
    /** 色条与网格间距（px）。 */
    private static final int BAR_GAP = 10;

    private HeatmapData data;
    private ColorScale scale;
    private boolean showHeaders = true;
    /** 固定值域（W16-T4；[min,max]，null = 按 [数据 min, 数据 max] 自适应）。 */
    private double[] valueRange;
    /** 值格式化器（W16-T4；null = 默认 String.valueOf——tooltip 与色条标注同源走 formatValue）。 */
    private java.util.function.DoubleFunction<String> valueFormatter;
    private Rectangle lastGrid;
    private Rectangle lastBar;
    private ScreenLayer tipLayer;
    private int hoverRow = -1, hoverCol = -1;
    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point cellClickPress;

    /**
     * 构造热力图：注册 fade 入场通道，装载数据与色阶并启动 hover 监听。
     *
     * @param data  行×列值矩阵（null 拒绝，见 {@link #setData}）
     * @param scale 连续色阶（null 拒绝，见 {@link #setColorScale}）
     */
    public AstHeatmap(HeatmapData data, ColorScale scale) {
        anim.register("fade", theme().getAnimSlow(), Easing::easeOut);
        try {
            setData(data);
            setColorScale(scale);
        } catch (RuntimeException e) {
            throw failConstruction(e);   // 校验在两个 setter 里：构造期抛出要先摘监听
        }
        initHover();
    }

    /**
     * 替换数据矩阵：隐藏 tooltip、重放 fade 入场动画并重绘；hover 状态按坐标重算。
     *
     * @param d 新数据（null 抛 IAE）
     * @throws IllegalArgumentException d 为 null
     */
    public final void setData(HeatmapData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        hideTip();
        anim.go("fade", 0f, 1f);
        repaint();
    }

    /**
     * 替换连续色阶（影响全部单元格与色条着色）并重绘。
     *
     * @param s 新色阶（null 抛 IAE）
     * @throws IllegalArgumentException s 为 null
     */
    public final void setColorScale(ColorScale s) {
        if (s == null) throw new IllegalArgumentException("scale cannot be null");
        this.scale = s;
        repaint();
    }

    /**
     * 当前数据矩阵（构造/setData 原样返回）。
     */
    public HeatmapData getData() { return data; }

    // ==================== 固定值域 + 值格式化器（W16-T4） ====================

    /**
     * 固定值域（W16-T4）：锁定着色归一域为 {@code [min, max]}——单元格着色与右侧色条
     * min/max 标注<b>同源</b>走 {@link #getRangeMin()}/{@link #getRangeMax()}（固定域下
     * 色条标注显示固定域两端而非数据极值）；域外值归一分钳 [0,1]（不外溢色阶端点）。
     * 语义同族：{@code AstSparkline.setValueRange}（多实例同刻度对齐）。
     *
     * @param min 域下界（有限）
     * @param max 域上界（有限，须 &gt; min）
     * @throws IllegalArgumentException NaN/±∞ 或 max ≤ min
     */
    public void setValueRange(double min, double max) {
        if (Double.isNaN(min) || Double.isInfinite(min)
                || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("range must be finite: " + min + ", " + max);
        }
        if (!(max > min)) {
            throw new IllegalArgumentException("max must be > min: " + min + ", " + max);
        }
        valueRange = new double[]{min, max};
        repaint();
    }

    /** 清除固定值域，恢复按 [数据 min, 数据 max] 归一（W16-T4）。 */
    public void clearValueRange() {
        valueRange = null;
        repaint();
    }

    /** 固定值域是否生效（true = setValueRange 已设且未清除）。 */
    public boolean isValueRangeFixed() { return valueRange != null; }

    /**
     * 当前归一域下界（W16-T4）：固定域生效时为固定 min，否则数据 min
     * （着色与色条标注同源读口）。
     */
    public double getRangeMin() { return valueRange != null ? valueRange[0] : data.getMin(); }

    /**
     * 当前归一域上界（W16-T4）：固定域生效时为固定 max，否则数据 max
     * （着色与色条标注同源读口）。
     */
    public double getRangeMax() { return valueRange != null ? valueRange[1] : data.getMax(); }

    /**
     * 值格式化器（W16-T4，AstGauge {@code setValueFormatter} 同款口径）：作用于
     * hover 单元格 tooltip 值与色条 min/max 标注两处（同一 {@code formatValue} 单源）；
     * null = 清除回落默认 {@code String.valueOf}。
     *
     * @param f 格式化器（null 清除）
     */
    public void setValueFormatter(java.util.function.DoubleFunction<String> f) {
        valueFormatter = f;
        repaint();
    }

    /** 当前值格式化器（null = 默认 {@code String.valueOf} 口径）。 */
    public java.util.function.DoubleFunction<String> getValueFormatter() { return valueFormatter; }

    /** 值文案单源（W16-T4）：formatter 生效走 formatter，否则 String.valueOf（内部）。 */
    private String formatValue(double v) {
        return valueFormatter != null ? valueFormatter.apply(v) : String.valueOf(v);
    }

    /** 自检辅助：值文案单源探针（tooltip 与色条标注同走此路）。 */
    String formatValueForTest(double v) { return formatValue(v); }

    /**
     * 单格增量设值（W7 批次 B·实时数据流）：值矩阵单格落模型（HeatmapData 不可变 →
     * 深拷贝改格后整阵替换）并重绘——色阶按新 min/max 重归一（连续色阶语义）；
     * <b>固定值域（{@link #setValueRange}）生效时不随增量重算域</b>，仍按固定域归一
     * （W16-T4 注释更新——「重归一」仅指自适应域）。
     * NaN = 置空格（模型空格语义：不画不命中）；±∞ 抛 IAE（模型 finite 口径）。
     * 不走 {@link #setData} 的 fade 入场重放（增量更新不重入动画——AstSparkline
     * appendValue 绕开 tween 同款裁定）。
     *
     * @param row 行（0 起，模型行界）
     * @param col 列（0 起，模型列界）
     * @param v   新值（有限或 NaN=空格）
     * @throws IllegalArgumentException v 为 ±∞
     * @throws IndexOutOfBoundsException 行列越界（消息附 row/col 与矩阵尺寸）
     */
    public void setValue(int row, int col, double v) {
        if (row < 0 || row >= data.getRowCount() || col < 0 || col >= data.getColCount()) {
            throw new IndexOutOfBoundsException("cell index out of bounds: row=" + row
                    + " col=" + col + " (" + data.getRowCount() + "x" + data.getColCount() + ")");
        }
        if (Double.isInfinite(v)) {
            throw new IllegalArgumentException("value must be finite: " + v);
        }
        double[][] next = data.getValues();
        next[row][col] = v;
        this.data = new HeatmapData(data.getRowNames(), data.getColNames(), next);
        if (row == hoverRow && col == hoverCol) hideTip(); // 悬停格值变——旧 tooltip 文本作废
        repaint();
    }

    /**
     * 当前色阶（构造/setColorScale 原样返回）。
     */
    public ColorScale getColorScale() { return scale; }

    /**
     * 显示/隐藏行列标题带（隐藏后网格回收标题占位，触发 revalidate + repaint）。
     */
    public void setShowHeaders(boolean b) {
        showHeaders = b;
        revalidate();
        repaint();
    }

    /**
     * 是否显示行列标题（默认 true）。
     */
    public boolean isShowHeaders() { return showHeaders; }

    private void initHover() {
        addMouseMotionListener(new MouseAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
        addMouseListener(new MouseAdapter() {
            public void mouseExited(MouseEvent e) {
                hoverRow = hoverCol = -1;
                hideTip();
                repaint();
            }
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) cellClickPress = e.getPoint(); // 点击起点（拖拽判据，W6 批次 B）
            }
            public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && cellClickPress != null
                        && cellClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                cellClickPress = null;
                if (!plainClick) return;
                Point hit = cellAt(e.getPoint());
                if (hit == null) return; // 网格区外/空格不派发
                fireCellClick(hit.y, hit.x, e);
            }
        });
    }

    // ==================== 几何（paint/locate 共用） ====================

    private Rectangle computeGrid(Rectangle plot) {
        return new Rectangle(plot.x, plot.y,
                plot.width - (BAR_W + BAR_GAP), plot.height);
    }

    private int cellW(Rectangle grid) { return Math.max(1, grid.width / Math.max(1, data.getColCount()) - CELL_GAP); }

    private int cellH(Rectangle grid) { return Math.max(1, grid.height / Math.max(1, data.getRowCount()) - CELL_GAP); }

    // ==================== 绘制 ====================

    /**
     * 固定首选尺寸 320×200（本组件不做内容自治测量）。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(320, 200); }

    /**
     * 自绘整图：单元格按值在 [min,max] 归一后经色阶着色（空格不画、整体随 fade 通道
     * 淡入且 alpha 下限 0.15）、hover 单元格外描边、右侧色条垂直渐变 + min/max 标注、
     * 可选行列标题（行标题带宽 40px 内省略号截断）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null || scale == null) return;
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress("fade"));
            int pad = theme().getSpaceElement();
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            Rectangle body = new Rectangle(pad, pad,
                    w - pad * 2 - (BAR_W + BAR_GAP), h - pad * 2);
            if (showHeaders) {
                body.y += capFm.getHeight() + theme().getSpaceXs();
                body.height -= capFm.getHeight() + theme().getSpaceXs();
                body.x += 40; // 行标题带（约 4 个中文字宽）
                body.width -= 40;
            }
            Rectangle grid = computeGrid(body);
            lastGrid = grid;
            lastBar = new Rectangle(grid.x + grid.width + BAR_GAP, grid.y, BAR_W, grid.height);
            double vmin = getRangeMin(), vmax = getRangeMax();   // 固定域优先（与色条标注同源，W16-T4）
            int cw = cellW(grid), ch = cellH(grid);
            for (int r = 0; r < data.getRowCount(); r++) {
                for (int c = 0; c < data.getColCount(); c++) {
                    Double v = data.getValue(r, c);
                    if (v == null) continue;
                    double norm = vmax > vmin ? (v - vmin) / (vmax - vmin) : 0.5d;
                    norm = Math.max(0d, Math.min(1d, norm));   // 域外值钳 [0,1]（固定域不外溢色阶端点）
                    Color cell = scale.colorFor(norm);
                    g2.setColor(withAlpha(cell, alpha));
                    int x = grid.x + c * (cw + CELL_GAP);
                    int y = grid.y + r * (ch + CELL_GAP);
                    g2.fillRect(x, y, cw, ch);
                    if (r == hoverRow && c == hoverCol) {
                        g2.setColor(theme().getBorderBase());
                        g2.setStroke(new BasicStroke(1f));
                        g2.drawRect(x - 1, y - 1, cw + 2, ch + 2);
                    }
                }
            }
            // 色条：垂直渐变（上=high）+ min/max 标注
            for (int y = 0; y < lastBar.height; y++) {
                double norm = 1d - (double) y / lastBar.height;
                g2.setColor(scale.colorFor(norm));
                g2.fillRect(lastBar.x, lastBar.y + y, lastBar.width, 1);
            }
            g2.setColor(theme().getBorderLight());
            g2.drawRect(lastBar.x, lastBar.y, lastBar.width, lastBar.height);
            g2.setColor(labelTextColor());
            g2.setFont(theme().getFontCaption());
            // W16-T4：标注 = 当前归一域两端（固定域优先）经 formatter（与 tooltip 同源 formatValue）
            String hi = formatValue(round2(getRangeMax()));
            String lo = formatValue(round2(getRangeMin()));
            // 评审批 D：标注与色条间距 4→8
            g2.drawString(hi, lastBar.x + lastBar.width + 8, lastBar.y + capFm.getAscent());
            g2.drawString(lo, lastBar.x + lastBar.width + 8, lastBar.y + lastBar.height);
            // 行列标题
            if (showHeaders) {
                g2.setColor(labelTextColor());
                for (int c = 0; c < data.getColCount(); c++) {
                    String name = data.getColNames().get(c);
                    g2.drawString(name, grid.x + c * (cw + CELL_GAP) + Math.max(0, (cw - capFm.stringWidth(name)) / 2),
                            grid.y - theme().getSpaceXs());
                }
                for (int r = 0; r < data.getRowCount(); r++) {
                    String name = data.getRowNames().get(r);
                    // 评审批 D：行标题省略号截断（原固定 40px 行标题带无裁剪，长行名重叠出界）
                    String clipped = ellipsize(g2, capFm, name, 40 - theme().getSpaceXs());
                    g2.drawString(clipped, pad, grid.y + r * (ch + CELL_GAP) + ch / 2 + capFm.getAscent() / 2);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 文本省略号截断（评审批 D：行标题带固定宽内裁剪）。宽度足够时原样返回。
     */
    private static String ellipsize(Graphics2D g2, FontMetrics fm, String text, int maxW) {
        if (text == null || text.isEmpty()) return text;
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "…";
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + ell;
    }

    private double round2(double v) { return Math.round(v * 100d) / 100d; }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== tooltip ====================

    /**
     * 组件坐标 → 命中单元格：{@code Point.x=列、Point.y=行}；未 paint（无网格）、
     * 网格区外或空格（null 值格——NaN 槽位，V3 spec §5 空格不画不命中）返回 null。
     * 行列命中与 paint 绘制节距同几何（{@code cellW/cellH + CELL_GAP} 整除节距 floor 取格，
     * 格间 1px 间隙归属左/上格——AstWaferMap dieAt 同款语义）；onMoved（hover/tooltip）由此法共用。
     * W6 批次 B 提公开（审计：点击位置查询）；W6 修复轮 1：根治命中/绘制几何发散——旧比例映射
     * {@code dx*cols/W} 在非整除尺寸（W%cols≠0）下已绘格左缘像素误中前列，hover 描边随本修复对齐。
     *
     * @param p 组件坐标点
     * @return 命中格（x=col, y=row）；无命中 null
     */
    public Point cellAt(Point p) {
        if (p == null || lastGrid == null || data == null) return null;
        if (p.x < lastGrid.x || p.y < lastGrid.y) return null;   // 负偏移截断守卫（二审：同族漏网件）
        int pitchW = cellW(lastGrid) + CELL_GAP;   // 与 paint 同源节距（cellW = floor(W/cols) − GAP）
        int pitchH = cellH(lastGrid) + CELL_GAP;
        int col = (p.x - lastGrid.x) / pitchW;
        int row = (p.y - lastGrid.y) / pitchH;
        if (row < 0 || col < 0 || row >= data.getRowCount() || col >= data.getColCount()) return null;
        if (data.getValue(row, col) == null) return null;        // 空格不命中
        return new Point(col, row);
    }

    private void onMoved(MouseEvent e) {
        if (lastGrid == null || data == null) return;
        Point hit = cellAt(e.getPoint());
        if (hit == null) {
            if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); }
            return;
        }
        int row = hit.y, col = hit.x;
        Double v = data.getValue(row, col);   // cellAt 已保证非空格
        boolean changed = row != hoverRow || col != hoverCol;
        hoverRow = row;
        hoverCol = col;
        if (changed) {
            showTip(e.getX(), e.getY(),
                    data.getRowNames().get(row) + " × " + data.getColNames().get(col),
                    formatValue(v));   // W16-T4：formatter 与色条标注同源
            repaint();
        }
    }

    // ==================== 格子点击回调（W6 批次 B，T2） ====================

    /** 格子点击监听（W6 批次 B；强引用，开发规范 §8.1）。 */
    public interface CellClickListener {
        /**
         * 格子被单击（mouseReleased 左键、无拖拽且 cellAt 命中时回调）。
         *
         * @param row   命中行（与 hover 同几何）
         * @param col   命中列
         * @param value 命中格值（HeatmapData.getValue——空格（NaN 槽位）不派发，恒非 null）
         * @param e     原始鼠标事件（修饰键/坐标可查）
         */
        void cellClicked(int row, int col, java.lang.Double value, java.awt.event.MouseEvent e);
    }

    private final org.swelement.core.ListenerList<CellClickListener> cellClickListeners =
            new org.swelement.core.ListenerList<CellClickListener>();

    /** 注册格子点击监听（强引用多播；行列命中与 hover 同几何，空格/网格区外不派发）。 */
    public void addCellClickListener(CellClickListener l) { cellClickListeners.add(l); }

    /** 注销格子点击监听。 */
    public void removeCellClickListener(CellClickListener l) { cellClickListeners.remove(l); }

    /** 格子点击派发（mouseReleased 左键无拖拽且 cellAt 命中时；内部）。 */
    private void fireCellClick(int row, int col, java.awt.event.MouseEvent e) {
        for (CellClickListener l : cellClickListeners.snapshot()) {
            l.cellClicked(row, col, data.getValue(row, col), e);
        }
    }

    /**
     * 在命中点右下偏移 12px 处显示单元格 tooltip 浮层（先销毁旧层再建；无 Window 祖先
     * 时早退——离屏自检常态）。
     *
     * @param px    命中点 x（组件坐标）
     * @param py    命中点 y（组件坐标）
     * @param title 标题（「行名 × 列名」）
     * @param value 单元格值文本
     */
    protected void showTip(int px, int py, String title, String value) {
        hideTip();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        JComponent panel = new TipPanel(title, value);
        Dimension pref = panel.getPreferredSize();
        tipLayer = ScreenLayer.forOwner(w);
        tipLayer.setContent(panel, pref.width, pref.height);
        Point loc = new Point(px + 12, py + 12);
        SwingUtilities.convertPointToScreen(loc, this);
        tipLayer.setScreenLocation(loc.x, loc.y);
        tipLayer.show();
    }

    /**
     * 立即销毁 tooltip 浮层（幂等，无浮层时无操作）。
     */
    protected void hideTip() {
        if (tipLayer != null) { tipLayer.dispose(); tipLayer = null; }
    }

    /**
     * 组件离屏钩子：销毁 tooltip 浮层防止悬空引用，再交超类。
     */
    @Override
    public void removeNotify() {
        hideTip();
        super.removeNotify();
    }

    /**
     * 主题切换回调：隐藏 tooltip 并重绘（色阶为数据侧对象，不受主题影响）。
     *
     * @param oldTheme 切换前主题
     * @param newTheme 切换后主题
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        hideTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题 + 单值行（色块 = 单元格色）。 */
    private static final class TipPanel extends JComponent {
        private final String title;
        private final String value;

        TipPanel(String title, String value) {
            this.title = title;
            this.value = value;
            setOpaque(false);
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
        }

        /**
         * tooltip 面板首选尺寸：标题与值同行共宽 + Element 档左右内距 + 20px 呼吸位，
         * 高 = caption 行高 + SM×2。
         */
        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = theme();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int w = fm.stringWidth(title) + fm.stringWidth(value) + t.getSpaceElement() * 2 + 20;
            return new Dimension(w, fm.getHeight() + t.getSpaceSm() * 2);
        }

        /**
         * 自绘 tooltip：fillBlank 圆角面板 + borderLight 描边，标题左对齐（textRegular）、
         * 值右对齐（textPrimary）。
         */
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
                g2.setColor(t.getTextRegular());
                g2.drawString(title, pad, pad + fm.getAscent());
                g2.setColor(t.getTextPrimary());
                g2.drawString(value, getWidth() - pad - fm.stringWidth(value), pad + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 自检 ====================

    /**
     * 断言自检（{@code java -ea}）：单元格颜色映射（极值落蓝/红端）、空格不绘制、
     * 色条上下端渐变方向、hover 命中状态机（(1,1)）与表头/标注文字对比度 ≥4.5:1。
     */
    @Override
    protected void selfCheck() {
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            double[][] vals = {
                    {0.0, 0.5, 1.0},
                    {Double.NaN, 0.25, 0.75}
            };
            AstHeatmap hm = new AstHeatmap(new HeatmapData(
                    java.util.Arrays.asList("低", "高"),
                    java.util.Arrays.asList("一", "二", "三"), vals),
                    LinearColorScale.blueGreenRed());
            hm.setSize(320, 200);
            BufferedImage img = render(hm);

            // ① 单元格颜色：(0,0) 值 0 → 蓝端；(0,2) 值 1 → 红端
            Rectangle grid = hm.lastGrid;
            assert grid != null : "paint 后应有网格区域";
            // 注意：cellWForTest/cellHForTest 必须绑定 hm（其 data 才是自检矩阵），
            // 无限定调用会取到 main() 实例的 1×1 数据导致几何计算错误。
            int cw = hm.cellWForTest(grid), ch = hm.cellHForTest(grid);
            Color blue = new Color(0x409EFF), red = new Color(0xF56C6C);
            assert colorNear(img, grid.x + cw / 2, grid.y + ch / 2, blue, 40) : "(0,0) 应为蓝端色";
            assert colorNear(img, grid.x + cw * 2 + cw / 2 + 2, grid.y + ch / 2, red, 40) : "(0,2) 应为红端色";
            // ② 空格不画：靠底色（采样透明即未画）
            assert transparentAt(img, grid.x + cw / 2, grid.y + ch + ch / 2) : "空格不应绘制";

            // ③ 色条真实受验：渐变下端 = norm 0 = 蓝端（low），上端 = norm 1 = 红端（high）。
            // 不再用 countColor 全图扫描——网格 (0,0) 的蓝端像素会掩盖色条未绘制的情况。
            assert colorNear(img, hm.lastBar.x + BAR_W / 2,
                    hm.lastBar.y + hm.lastBar.height - 2, blue, 60) : "色条底端应为蓝端色";
            assert colorNear(img, hm.lastBar.x + BAR_W / 2,
                    hm.lastBar.y + 2, red, 60) : "色条顶端应为红端色";

            // ④ hover：命中 (1,1) → tooltip 显示调用不抛异常 + hover 状态
            // 注意：用上面已按 hm 修正的 cw/ch，勿再走绑定到 this 的 cellWForTest。
            // 局限：tooltip 的 ScreenLayer 路径无法离屏执行——hm 无 Window 祖先，
            // showTip 在创建 ScreenLayer 前即早退，本断言只覆盖 hover 状态机；
            // ScreenLayer 浮层本身的显示效果需人工目检（演示入口见 ComponentShowcase，待 T2 增强）。
            hm.onMovedForTest(grid.x + cw + cw / 2,
                    grid.y + ch + ch / 2);
            assert hm.hoverRow == 1 && hm.hoverCol == 1 : "hover 应命中 (1,1)";
            hm.hideTipForTest();

            // ⑤ 文字对比度（表头/标注实际绘制色）
            assertContrast(labelTextColor(), theme().getFillBlank(), "heatmap 表头", 4.5f);

            // ⑤b 增量口（W7 批次 B·实时数据流）：setValue 单格落模型（不可变模型 → 深拷贝
            //     改格整阵替换）+ 重绘；越界 IOOBE；±∞ IAE（模型 finite 口径）；NaN=置空格。
            hm.setValue(1, 1, 5.0);
            java.lang.Double gotV = hm.getData().getValue(1, 1);
            assert gotV != null && gotV == 5.0 : "setValue 后模型取值口应为 5.0, got " + gotV;
            java.lang.Double kept = hm.getData().getValue(0, 1);
            assert kept != null && kept == 0.5 : "他格不得被牵连, got " + kept;
            boolean threwHm = false;
            try { hm.setValue(-1, 0, 1); } catch (IndexOutOfBoundsException e) { threwHm = true; }
            assert threwHm : "行越界 setValue 应抛 IOOBE";
            threwHm = false;
            try { hm.setValue(0, 3, 1); } catch (IndexOutOfBoundsException e) { threwHm = true; }
            assert threwHm : "列越界 setValue 应抛 IOOBE";
            threwHm = false;
            try { hm.setValue(0, 0, Double.POSITIVE_INFINITY); } catch (IllegalArgumentException e) {
                threwHm = e.getMessage() != null && e.getMessage().contains("must be finite");
            }
            assert threwHm : "±∞ setValue 应抛 IAE（模型 finite 口径）";
            hm.setValue(0, 0, Double.NaN);
            assert hm.getData().getValue(0, 0) == null : "NaN setValue 应置空格（模型空格语义）";
            // 增量后渲染不抛 + (1,1)=5.0 为新全局 max → 红端色像素在位
            BufferedImage imgHm2 = render(hm);
            int cw2 = hm.cellWForTest(hm.lastGrid), ch2 = hm.cellHForTest(hm.lastGrid);
            assert colorNear(imgHm2, hm.lastGrid.x + (cw2 + CELL_GAP) + cw2 / 2,
                    hm.lastGrid.y + (ch2 + CELL_GAP) + ch2 / 2, new Color(0xF56C6C), 40)
                    : "(1,1)=5.0 新全局 max 应为红端色";

            // ⑦ W16-T4 固定值域 + formatter：着色与色条 min/max 标注同源（getRangeMin/Max）
            //     + formatter 双处（tooltip 与色条标注走同一 formatValue）+ clearValueRange + IAE
            {
                double[][] fvals7 = {{1, 2, 3}, {4, 5, 6}};
                AstHeatmap fh7 = new AstHeatmap(new HeatmapData(
                        java.util.Arrays.asList("低", "高"),
                        java.util.Arrays.asList("一", "二", "三"), fvals7),
                        LinearColorScale.blueGreenRed());
                fh7.setSize(320, 200);
                fh7.setValueRange(0, 100);   // 固定域：值 6 → norm 0.06 ≈ 蓝端（数据域则红端）
                assert fh7.isValueRangeFixed() : "setValueRange 后固定域应生效";
                assert fh7.getRangeMin() == 0d && fh7.getRangeMax() == 100d
                        : "固定域读口应为 0/100（着色与色条标注同源）";
                assert fh7.getData().getMin() == 1d && fh7.getData().getMax() == 6d
                        : "数据极值不受固定域污染";
                BufferedImage im7 = render(fh7);
                Rectangle g7 = fh7.lastGrid;
                int cw7 = fh7.cellWForTest(g7), ch7 = fh7.cellHForTest(g7);
                int rcx7 = g7.x + 2 * (cw7 + CELL_GAP) + cw7 / 2;   // (0,2)=6 列中心
                int rcy7 = g7.y + ch7 / 2;                          // 行 0 中心
                assert colorNear(im7, rcx7, rcy7, new Color(0x409EFF), 60)
                        : "固定域 [0,100] 下值 6 应近蓝端（norm 0.06）, 实探 (" + rcx7 + "," + rcy7 + ")";
                // formatter 抹空 → 色条 top 标注消失（formatter 作用于色条标注的像素级反向钉）
                BufferedImage tmpFm7 = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
                Graphics2D tgFm7 = tmpFm7.createGraphics();
                int fmH7 = tgFm7.getFontMetrics(theme().getFontCaption()).getHeight();
                tgFm7.dispose();
                Rectangle bar7 = fh7.lastBar;
                int lx7 = bar7.x + bar7.width + 8 - 2;
                boolean defInk7 = false;
                for (int yy = bar7.y; yy <= bar7.y + fmH7 && !defInk7; yy++) {
                    for (int xx = lx7; xx <= lx7 + 80 && !defInk7; xx++) {
                        if (xx < 0 || yy < 0 || xx >= im7.getWidth() || yy >= im7.getHeight()) continue;
                        if (((im7.getRGB(xx, yy) >>> 24) & 0xFF) >= 200) defInk7 = true;
                    }
                }
                assert defInk7 : "前置区分度：默认标注（rangeMax 100.0）应有文字像素";
                fh7.setValueFormatter(new java.util.function.DoubleFunction<String>() {
                    public String apply(double v) { return ""; }
                });
                assert fh7.getValueFormatter() != null : "formatter 读口";
                BufferedImage im7b = render(fh7);
                boolean blankInk7 = false;
                for (int yy = bar7.y; yy <= bar7.y + fmH7 && !blankInk7; yy++) {
                    for (int xx = lx7; xx <= lx7 + 80 && !blankInk7; xx++) {
                        if (xx < 0 || yy < 0 || xx >= im7b.getWidth() || yy >= im7b.getHeight()) continue;
                        if (((im7b.getRGB(xx, yy) >>> 24) & 0xFF) >= 200) blankInk7 = true;
                    }
                }
                assert !blankInk7 : "formatter 置空应抹去色条 top 标注（原 100.0 文字像素）";
                // formatValue 单源单元钉：formatter 输出直通（tooltip 与标注同走此路）
                fh7.setValueFormatter(new java.util.function.DoubleFunction<String>() {
                    public String apply(double v) { return "v=" + ((int) v); }
                });
                assert "v=100".equals(fh7.formatValueForTest(fh7.getRangeMax()))
                        && "v=0".equals(fh7.formatValueForTest(fh7.getRangeMin()))
                        : "formatter 应作用于固定域标注值（tooltip 同源 formatValue）";
                // null formatter 清除回落默认
                fh7.setValueFormatter(null);
                assert fh7.getValueFormatter() == null && "100.0".equals(fh7.formatValueForTest(100d))
                        : "null formatter 应回落 String.valueOf";
                // clearValueRange 恢复数据域着色（值 6 = 数据 max → 红端；6 在 (1,2)——行 1）
                fh7.clearValueRange();
                assert !fh7.isValueRangeFixed() : "clearValueRange 后应回数据域";
                BufferedImage im7c = render(fh7);
                g7 = fh7.lastGrid;
                cw7 = fh7.cellWForTest(g7);
                ch7 = fh7.cellHForTest(g7);
                assert colorNear(im7c, g7.x + 2 * (cw7 + CELL_GAP) + cw7 / 2,
                        g7.y + (ch7 + CELL_GAP) + ch7 / 2, new Color(0xF56C6C), 60)
                        : "清除固定域后值 6（(1,2)）应回红端（数据域归一）";
                // IAE 家族（失败不改状态）
                fh7.setValueRange(0, 50);
                boolean threw7 = false;
                try { fh7.setValueRange(0, Double.NaN); } catch (IllegalArgumentException e) { threw7 = true; }
                assert threw7 : "NaN 应抛 IAE";
                threw7 = false;
                try { fh7.setValueRange(Double.NEGATIVE_INFINITY, 1); } catch (IllegalArgumentException e) { threw7 = true; }
                assert threw7 : "−∞ 应抛 IAE";
                threw7 = false;
                try { fh7.setValueRange(5, 5); } catch (IllegalArgumentException e) { threw7 = true; }
                assert threw7 : "min==max 应抛 IAE";
                threw7 = false;
                try { fh7.setValueRange(5, 2); } catch (IllegalArgumentException e) { threw7 = true; }
                assert threw7 : "min>max 应抛 IAE";
                assert fh7.isValueRangeFixed() && fh7.getRangeMin() == 0d && fh7.getRangeMax() == 50d
                        : "失败 setValueRange 不得改状态";
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(true);
        }
        // ⑥ W6 批次 B 点击钉（T2）：格子点击回调——正钉（命中格中心 Robot 左键单击 → 恰派发
        //     一次，(row,col,value) 与模型一致、事件随附 BUTTON1）；反钉1 空格（NaN 槽位）中心
        //     不派发；反钉2 网格区外（色条区）不派发；反钉3 右键不派发；反钉4 拖拽（±40px 邻格
        //     release）不派发（W6 修复轮 1 补）。真窗（JFrame+pack 宿主，Wave5 T1 教训：裸
        //     JPanel 不触发 notify）+ java.awt.Robot 原生点击（AstChart ⑬ 先例形态）；命中格由
        //     4px 网格探针经 cellAt 定位（不写死坐标）。headless / Robot 不可用环境跳过（打印说明）。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot6 = null;
            try {
                robot6 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstHeatmap click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot6 != null) {
                boolean animPrev6 = org.swelement.core.Animator.isAnimationsEnabled();
                javax.swing.JFrame pinFrame6 = null;
                javax.swing.JFrame pinFrame6b = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // fade 直接落终值——几何确定
                    robot6.setAutoDelay(40);
                    double[][] pinVals = {
                            {0.0, 0.5, 1.0},
                            {Double.NaN, 0.25, 0.75}
                    };
                    AstHeatmap pin = new AstHeatmap(new HeatmapData(
                            java.util.Arrays.asList("低", "高"),
                            java.util.Arrays.asList("一", "二", "三"), pinVals),
                            LinearColorScale.blueGreenRed());
                    pin.setSize(320, 200);
                    pinFrame6 = selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑥ 宿主窗应完成显示";
                    robot6.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降（lastGrid 就绪）
                    // 网格探针：4px 步进扫 cellAt 找首个命中格 → 该格中心为点击点
                    int probeR = -1, probeC = -1;
                    for (int y = 0; y < pin.getHeight() && probeR < 0; y += 4) {
                        for (int x = 0; x < pin.getWidth(); x += 4) {
                            Point hit = pin.cellAt(new Point(x, y));
                            if (hit != null) { probeC = hit.x; probeR = hit.y; break; }
                        }
                    }
                    assert probeR >= 0 : "⑥ 网格探针应找到命中格";
                    Rectangle pinGrid = pin.lastGrid;
                    int pcw = pin.cellWForTest(pinGrid), pch = pin.cellHForTest(pinGrid);
                    final int hitX = pinGrid.x + probeC * (pcw + CELL_GAP) + pcw / 2;
                    final int hitY = pinGrid.y + probeR * (pch + CELL_GAP) + pch / 2;
                    final java.lang.Double expectV = pin.data.getValue(probeR, probeC);
                    final java.util.List<Object[]> hits6 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<Object[]>());
                    final CellClickListener held6 = new CellClickListener() {
                        public void cellClicked(int row, int col, java.lang.Double value,
                                                java.awt.event.MouseEvent e) {
                            hits6.add(new Object[]{Integer.valueOf(row), Integer.valueOf(col), value, e});
                        }
                    };
                    pin.addCellClickListener(held6);
                    // 正钉：命中格中心左键单击 → 恰派发一次，(row,col,value) 与模型一致
                    assert selfCheckMatrixRobotClick(robot6, pin, hitX, hitY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits6.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits6.size() == 1 : "⑥ 正钉：命中点击应恰派发一次, got " + hits6.size();
                    Object[] ev6 = hits6.get(0);
                    assert ((Integer) ev6[0]).intValue() == probeR && ((Integer) ev6[1]).intValue() == probeC
                            : "⑥ 正钉：派发行列应与探针命中一致, got (" + ev6[0] + "," + ev6[1]
                              + ") exp (" + probeR + "," + probeC + ")";
                    assert expectV != null && expectV.equals(ev6[2])
                            : "⑥ 正钉：派发值应与模型一致, got " + ev6[2] + " exp " + expectV;
                    assert ev6[3] instanceof java.awt.event.MouseEvent
                            && ((java.awt.event.MouseEvent) ev6[3]).getButton() == MouseEvent.BUTTON1
                            : "⑥ 正钉：事件应随附 BUTTON1 原件";
                    // 反钉1：空格（NaN 槽位 (1,0)）中心左键 → cellAt null → 不派发
                    assert selfCheckMatrixRobotClick(robot6, pin,
                            pinGrid.x + pcw / 2, pinGrid.y + (pch + CELL_GAP) + pch / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥ 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "⑥ 反钉1：空格点击不应派发, got " + hits6.size();
                    // 反钉2：网格区外（色条区中心）左键 → 不派发
                    assert selfCheckMatrixRobotClick(robot6, pin,
                            pin.lastBar.x + BAR_W / 2, pin.lastBar.y + pin.lastBar.height / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥ 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "⑥ 反钉2：区外（色条）点击不应派发, got " + hits6.size();
                    // 反钉3：右键（BUTTON3）命中格 → 不派发
                    assert selfCheckMatrixRobotClick(robot6, pin, hitX, hitY,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑥ 反钉3 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "⑥ 反钉3：右键点击不应派发, got " + hits6.size();
                    // 反钉4（W6 修复轮 1，评审 Important#2）：press 后拖出 40px 再 release（拖拽手势，
                    //     release 落命中点邻格）→ 不派发（AstChart ⑬ 反钉3 同形态——helper 的
                    //     dragDx 形参自此有判别力）
                    int dragDx6 = hitX + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert selfCheckMatrixRobotClick(robot6, pin, hitX, hitY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx6, 0)
                            : "⑥ 反钉4 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "⑥ 反钉4：拖拽释放不应派发, got " + hits6.size();

                    // ⑥-b 非整除尺寸钉（W6 修复轮 1，评审 Important#1）：grid.width % cols ≠ 0 时
                    //     旧比例映射会把已绘格左缘像素误中前列（发散幅度随 W%cols 与节距变化）。
                    //     断言：末列已绘格正中心 cellAt == 该列（评审处方）+ 末列左缘+1 命中该列
                    //     （变异敏感点——纯中心在部分尺寸下两映射同果，左缘在余数 ≥2 时必发散）
                    //     + 首列/末列中心 Robot 点击回调 col 正确。
                    double[][] nbVals = new double[2][12];
                    for (int r = 0; r < 2; r++) {
                        for (int c = 0; c < 12; c++) nbVals[r][c] = (r * 12 + c) / 24d;
                    }
                    java.util.List<String> nbCols = new java.util.ArrayList<String>();
                    for (int c = 0; c < 12; c++) nbCols.add("列" + (c + 1));
                    AstHeatmap nb = new AstHeatmap(new HeatmapData(
                            java.util.Arrays.asList("低", "高"), nbCols, nbVals),
                            LinearColorScale.blueGreenRed());
                    nb.setSize(320, 200);
                    pinFrame6b = selfCheckMatrixHostFrame(nb);
                    for (int i = 0; i < 20 && !nb.isShowing(); i++) AstChart.pumpEdt();
                    assert nb.isShowing() : "⑥-b 宿主窗应完成显示";
                    robot6.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    Rectangle nbGrid = nb.lastGrid;
                    assert nbGrid != null && nbGrid.width % 12 >= 2
                            : "⑥-b 前置：网格宽 % 12 应 ≥2（钉住发散场景）, w="
                              + (nbGrid == null ? -1 : nbGrid.width);
                    int nbCw = nb.cellWForTest(nbGrid), nbCh = nb.cellHForTest(nbGrid);
                    int nbPitch = nbCw + CELL_GAP;
                    int nbRowY = nbGrid.y + nbCh / 2;
                    int nbFirstX = nbGrid.x + nbCw / 2;                          // 首列中心
                    int nbLastX = nbGrid.x + 11 * nbPitch + nbCw / 2;            // 末列中心
                    int nbEdgeX = nbGrid.x + 11 * nbPitch + 1;                   // 末列左缘+1（必在已绘格内）
                    Point nbLastHit = nb.cellAt(new Point(nbLastX, nbRowY));
                    assert nbLastHit != null && nbLastHit.x == 11 && nbLastHit.y == 0
                            : "⑥-b 末列中心应命中 col 11, got " + (nbLastHit == null ? "null" : nbLastHit.x);
                    Point nbEdgeHit = nb.cellAt(new Point(nbEdgeX, nbRowY));
                    assert nbEdgeHit != null && nbEdgeHit.x == 11
                            : "⑥-b 末列左缘+1 应命中 col 11（旧比例映射此处误中 10）, got "
                              + (nbEdgeHit == null ? "null" : nbEdgeHit.x);
                    final java.util.List<Integer> nbColsHit = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<Integer>());
                    final CellClickListener heldNb = new CellClickListener() {
                        public void cellClicked(int row, int col, java.lang.Double value,
                                                java.awt.event.MouseEvent e) {
                            nbColsHit.add(Integer.valueOf(col));
                        }
                    };
                    nb.addCellClickListener(heldNb);
                    // Robot 点击：首列中心 → col 0；末列中心 → col 11；末列左缘+1 → col 11
                    assert selfCheckMatrixRobotClick(robot6, nb, nbFirstX, nbRowY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥-b Robot 点击（首列）应执行";
                    for (int i = 0; i < 25 && nbColsHit.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert nbColsHit.size() == 1 && nbColsHit.get(0).intValue() == 0
                            : "⑥-b 首列中心点击应回调 col 0, got " + nbColsHit;
                    assert selfCheckMatrixRobotClick(robot6, nb, nbLastX, nbRowY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥-b Robot 点击（末列）应执行";
                    for (int i = 0; i < 25 && nbColsHit.size() < 2; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert nbColsHit.size() == 2 && nbColsHit.get(1).intValue() == 11
                            : "⑥-b 末列中心点击应回调 col 11, got " + nbColsHit;
                    assert selfCheckMatrixRobotClick(robot6, nb, nbEdgeX, nbRowY,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑥-b Robot 点击（末列左缘）应执行";
                    for (int i = 0; i < 25 && nbColsHit.size() < 3; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert nbColsHit.size() == 3 && nbColsHit.get(2).intValue() == 11
                            : "⑥-b 末列左缘点击应回调 col 11, got " + nbColsHit;

                    // ⑥-c 布局缓存钉（W8-T1 ③，Wave7 验收「布局缓存不动」收窄）：setValue 单格
                    //     增量零重算——已布局宿主窗内 setValue 后组件恒 valid（判别变异 = setValue
                    //     临时加 revalidate：EDT 分支内联 invalidate 即红——后继 RepaintManager
                    //     校验 runnable 排在本 runnable 之后，同步判读无竞态）+ 布局缓存 lastGrid
                    //     （paint 期布局快照口）setValue 后同实例不动 / 重绘沉降后几何逐位相等。
                    assert nb.isValid() : "⑥-c 前置：宿主窗布局后组件应处 valid 定态";
                    Rectangle nbGridBefore = nb.lastGrid;
                    final boolean[] validAfterVa = new boolean[1];
                    try {
                        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            nb.setValue(0, 1, 0.2);
                            validAfterVa[0] = nb.isValid();   // EDT 内同步判读（变异即 false）
                        }});
                    } catch (InterruptedException e) {
                        throw new RuntimeException("⑥-c EDT 判读被中断", e);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw new RuntimeException("⑥-c EDT 判读抛异常", e.getCause());
                    }
                    assert nb.lastGrid == nbGridBefore : "setValue 不得触碰布局缓存字段（同实例不动）";
                    assert validAfterVa[0]
                            : "setValue 不得触发布局失效（增量更新零重算——spec「布局缓存不动」）";
                    for (int i = 0; i < 3; i++) { AstChart.pumpEdt(); }   // 增量重绘沉降
                    assert nb.lastGrid != null && nb.lastGrid.equals(nbGridBefore)
                            : "setValue 后网格几何应逐位不变, before=" + nbGridBefore
                              + " after=" + nb.lastGrid;
                } finally {
                    if (pinFrame6 != null) {
                        AstChart.selfCheckParkCursor(robot6, pinFrame6); // 光标停左下角——防残留位注入后续真窗探针（AstChart ⑬ 纪律）
                        pinFrame6.dispose();
                    }
                    if (pinFrame6b != null) {
                        AstChart.selfCheckParkCursor(robot6, pinFrame6b);
                        pinFrame6b.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev6);
                }
            }
        }
        System.out.println("AstHeatmap self-check OK");
    }

    // ==================== W6-T2 矩阵件点击钉共用（自检） ====================

    /** W6-T2 矩阵件自检共用：host 入 JFrame+pack+setVisible（AstChart.selfCheckHostFrame 同款
     * 形态，形参泛化 JComponent——矩阵四件不继承 AstChart，不能复用其 AstChart 形参版本）。
     * alwaysOnTop 保证 Robot 原生点击不被他窗遮挡（门禁防 flake）。返回 frame——调用方
     * finally dispose。 */
    static javax.swing.JFrame selfCheckMatrixHostFrame(javax.swing.JComponent c) {
        javax.swing.JFrame f = new javax.swing.JFrame();
        f.setDefaultCloseOperation(javax.swing.JFrame.DO_NOTHING_ON_CLOSE);
        f.setAlwaysOnTop(true);
        javax.swing.JPanel host = new javax.swing.JPanel(new java.awt.BorderLayout());
        host.add(c, java.awt.BorderLayout.CENTER);
        f.setContentPane(host);
        f.setLocation(60, 60);
        f.pack();
        f.setVisible(true);
        return f;
    }

    /** W6-T2 矩阵件自检共用：Robot 原生鼠标点击组件坐标 (cx,cy)（AstChart.selfCheckRobotClick
     * 同款逻辑，形参泛化 JComponent）——mouseMove → press →（dragDx/dragDy 非 0 时拖动）→
     * release → waitForIdle。坐标换算 = getLocationOnScreen + 组件内偏移（窗须可见）。 */
    static boolean selfCheckMatrixRobotClick(java.awt.Robot robot, javax.swing.JComponent c,
                                             int cx, int cy, int buttonMask, int dragDx, int dragDy) {
        if (robot == null || !c.isShowing()) return false;
        Point loc = c.getLocationOnScreen();
        robot.mouseMove(loc.x + cx, loc.y + cy);
        robot.waitForIdle();
        robot.mousePress(buttonMask);
        if (dragDx != 0 || dragDy != 0) {
            robot.mouseMove(loc.x + cx + dragDx, loc.y + cy + dragDy);
            robot.waitForIdle();
        }
        robot.mouseRelease(buttonMask);
        robot.waitForIdle();
        return true;
    }

    /** 非 AstChart 子类的文字色策略（AstGauge/AstStatistic 先例）。 */
    private Color labelTextColor() {
        org.swelement.core.theme.Theme t = theme();
        Color sec = t.getTextSecondary();
        float l1 = org.swelement.core.ElementTheme.luminance(sec);
        float l2 = org.swelement.core.ElementTheme.luminance(t.getFillBlank());
        float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
        return ratio >= 4.5f ? sec : t.getTextRegular();
    }

    // 自检辅助（转调私有）
    int cellWForTest(Rectangle grid) { return cellW(grid); }
    int cellHForTest(Rectangle grid) { return cellH(grid); }
    void onMovedForTest(int x, int y) {
        onMoved(new java.awt.event.MouseEvent(this, java.awt.event.MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, y, 0, false));
    }
    void hideTipForTest() { hideTip(); }

    private static BufferedImage render(AstHeatmap c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean transparentAt(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return true;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) < 10;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    /**
     * 自检入口：确保默认主题后对 1×1 样例矩阵执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        new AstHeatmap(new HeatmapData(java.util.Arrays.asList("r"), java.util.Arrays.asList("c"),
                new double[][]{{1d}}), LinearColorScale.blueGreenRed()).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 图形近似件直挂 AstDisplayComponent（不挂 AstChart），基类声明不覆盖，须各自声明。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }
}
