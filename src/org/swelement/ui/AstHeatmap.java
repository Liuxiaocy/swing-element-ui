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
    private Rectangle lastGrid;
    private Rectangle lastBar;
    private ScreenLayer tipLayer;
    private int hoverRow = -1, hoverCol = -1;

    /**
     * 构造热力图：注册 fade 入场通道，装载数据与色阶并启动 hover 监听。
     *
     * @param data  行×列值矩阵（null 拒绝，见 {@link #setData}）
     * @param scale 连续色阶（null 拒绝，见 {@link #setColorScale}）
     */
    public AstHeatmap(HeatmapData data, ColorScale scale) {
        anim.register("fade", theme().getAnimSlow(), Easing::easeOut);
        setData(data);
        setColorScale(scale);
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
            double vmin = data.getMin(), vmax = data.getMax();
            int cw = cellW(grid), ch = cellH(grid);
            for (int r = 0; r < data.getRowCount(); r++) {
                for (int c = 0; c < data.getColCount(); c++) {
                    Double v = data.getValue(r, c);
                    if (v == null) continue;
                    double norm = vmax > vmin ? (v - vmin) / (vmax - vmin) : 0.5d;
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
            String hi = String.valueOf(round2(data.getMax()));
            String lo = String.valueOf(round2(data.getMin()));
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

    private void onMoved(MouseEvent e) {
        if (lastGrid == null || data == null) return;
        if (e.getX() < lastGrid.x || e.getY() < lastGrid.y) {   // 负偏移截断守卫（二审：同族漏网件）
            if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); }
            return;
        }
        int col = (e.getX() - lastGrid.x) * data.getColCount() / Math.max(1, lastGrid.width);
        int row = (e.getY() - lastGrid.y) * data.getRowCount() / Math.max(1, lastGrid.height);
        if (row < 0 || col < 0 || row >= data.getRowCount() || col >= data.getColCount()) {
            if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); }
            return;
        }
        Double v = data.getValue(row, col);
        if (v == null) { if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); } return; }
        boolean changed = row != hoverRow || col != hoverCol;
        hoverRow = row;
        hoverCol = col;
        if (changed) {
            showTip(e.getX(), e.getY(),
                    data.getRowNames().get(row) + " × " + data.getColNames().get(col),
                    String.valueOf(v));
            repaint();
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
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(true);
        }
        System.out.println("AstHeatmap self-check OK");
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
}
