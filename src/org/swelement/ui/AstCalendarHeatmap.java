package org.swelement.ui;

import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.ColorScale;
import org.swelement.chart.LinearColorScale;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * 日历热力图（V3 spec §6）：GitHub 贡献图风格——列=ISO 周（左→右递增）、行=星期一~日（上→下）。
 * 月份标签顶部、星期标签左侧；未来日期（相对数据最大日期）不画；ColorScale 与 AstHeatmap 共享。
 * 动画："fade" 通道 400ms easeOut。
 */
public class AstCalendarHeatmap extends AstDisplayComponent {

    /** 格子边长（px）。 */
    private static final int CELL = 12;
    /** 格子间隙（px）。 */
    private static final int GAP = 2;
    /** 格子圆角（px）。 */
    private static final int CELL_ARC = 2;

    private CalendarHeatmapData data;
    private ColorScale scale;

    public AstCalendarHeatmap(CalendarHeatmapData data, ColorScale scale) {
        anim.register("fade", theme().getAnimSlow(), Easing::easeOut);
        setData(data);
        setColorScale(scale);
    }

    public final void setData(CalendarHeatmapData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        anim.go("fade", 0f, 1f);
        repaint();
    }

    public final void setColorScale(ColorScale s) {
        if (s == null) throw new IllegalArgumentException("scale cannot be null");
        this.scale = s;
        repaint();
    }

    public CalendarHeatmapData getData() { return data; }

    public ColorScale getColorScale() { return scale; }

    /** 当周周一（纯函数）。 */
    static LocalDate alignToMonday(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Override
    public Dimension getPreferredSize() {
        int weeks = 20; // 基准展示宽度（20 周），容器可拉伸按实际数据铺满
        return new Dimension(8 + weeks * (CELL + GAP) + 24, 14 + 7 * (CELL + GAP) + 18);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null || scale == null || data.size() == 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress("fade"));
            LocalDate first = alignToMonday(data.getMinDate());
            LocalDate last = data.getMaxDate();
            LocalDate lastAligned = alignToMonday(last).plusDays(6); // 补齐当周
            int leftBand = 20;   // 星期标签带
            int topBand = 14;    // 月份标签带
            int gx = theme().getSpaceElement() + leftBand;
            int gy = theme().getSpaceSm() + topBand;
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            // 格子
            for (LocalDate d = first; !d.isAfter(lastAligned); d = d.plusDays(1)) {
                if (d.isAfter(last)) continue; // 未来日期不画
                Double v = data.get(d);
                if (v == null) continue;
                long col = java.time.temporal.ChronoUnit.WEEKS.between(first, d);
                int row = d.getDayOfWeek().getValue() - 1; // MONDAY=1 → 0
                int x = gx + (int) col * (CELL + GAP);
                int y = gy + row * (CELL + GAP);
                double norm = data.getMax() > data.getMin()
                        ? (v - data.getMin()) / (data.getMax() - data.getMin()) : 0.5d;
                g2.setColor(withAlpha(scale.colorFor(norm), alpha));
                g2.fillRoundRect(x, y, CELL, CELL, CELL_ARC * 2, CELL_ARC * 2);
            }
            gridOrigin = new Point(gx, gy);
            // 月份标签：当月 1 号所在列顶部
            g2.setColor(labelTextColor());
            LocalDate monthCursor = first.withDayOfMonth(1);
            while (!monthCursor.isAfter(last)) {
                if (!monthCursor.isBefore(first)) {
                    long col = java.time.temporal.ChronoUnit.WEEKS.between(first, monthCursor);
                    int x = gx + (int) col * (CELL + GAP);
                    g2.drawString(monthCursor.getMonthValue() + "月", x, gy - 4);
                }
                monthCursor = monthCursor.plusMonths(1).withDayOfMonth(1);
            }
            // 星期标签：一/三/五（行 0/2/4）
            String[] names = {"一", "", "三", "", "五", "", ""};
            for (int row = 0; row < 7; row++) {
                if (names[row].isEmpty()) continue;
                g2.drawString(names[row], theme().getSpaceElement(),
                        gy + row * (CELL + GAP) + fm.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    private Point gridOrigin; // paint 后有效（自检断言用）

    /** paint 后网格原点（自检/调试）。 */
    Point gridOriginForTest() { return gridOrigin; }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        // alignToMonday 纯数学
        LocalDate wed = LocalDate.of(2026, 1, 7); // 周三
        assert alignToMonday(wed).equals(LocalDate.of(2026, 1, 5)) : "周三应对齐到本周一";
        assert alignToMonday(LocalDate.of(2026, 1, 5)).equals(LocalDate.of(2026, 1, 5)) : "周一不动";
        assert alignToMonday(wed).getDayOfWeek() == DayOfWeek.MONDAY : "对齐结果必为周一";

        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            CalendarHeatmapData d = new CalendarHeatmapData();
            LocalDate start = LocalDate.of(2026, 1, 5); // 周一
            // 33 天：末列（第 5 周）仅周一~周五有数据，周六/周日为未来日期被跳过
            // （28 天恰为 4 整周，第 5 列采样点落在网格外，未来日期断言会恒真——已弃用）
            for (int i = 0; i < 33; i++) d.put(start.plusDays(i), i % 4 == 0 ? 0.0 : i / 33d);
            AstCalendarHeatmap cal = new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed());
            cal.setSize(400, 180);
            BufferedImage img = render(cal);

            // ① 首格：start 为周一 → 首列首行（网格原点处）应有格子像素
            Point origin = cal.gridOriginForTest();
            assert origin != null : "paint 后应有网格原点";
            assert hasInk(img, origin.x + 1, origin.y + 1) : "首格应有像素";

            // ② 未来日期不画：第 5 列（col 4）周一 2026-02-02 应有像素（部分周确实绘制），
            //    同列周六 2026-02-07 / 周日 2026-02-08 超出最大日期 → 该行应全空
            Point fifthCol = new Point(origin.x + 4 * (CELL + GAP) + 1, origin.y);
            assert hasInk(img, fifthCol.x, fifthCol.y + 1) : "第 5 列周一应有像素（部分周绘制）";
            assert allTransparentIn(img, new Point(fifthCol.x, origin.y + 5 * (CELL + GAP) + 1), CELL - 2)
                    : "未来日期（第 5 列周六）不应绘制";
            assert allTransparentIn(img, new Point(fifthCol.x, origin.y + 6 * (CELL + GAP) + 1), CELL - 2)
                    : "未来日期（第 5 列周日）不应绘制";

            // ③ 月份/星期标签像素（labelTextColor）
            assert countTextPixels(img) > 0 : "应有月份/星期标签像素";
            assertContrast(cal.labelTextColorForTest(), theme().getFillBlank(), "calendar 标签", 4.5f);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstCalendarHeatmap self-check OK");
    }

    private Color labelTextColorForTest() { return labelTextColor(); }

    private Color labelTextColor() {
        org.swelement.core.theme.Theme t = theme();
        Color sec = t.getTextSecondary();
        float l1 = org.swelement.core.ElementTheme.luminance(sec);
        float l2 = org.swelement.core.ElementTheme.luminance(t.getFillBlank());
        float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
        return ratio >= 4.5f ? sec : t.getTextRegular();
    }

    private static BufferedImage render(AstCalendarHeatmap c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean hasInk(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) >= 200;
    }

    private boolean allTransparentIn(BufferedImage img, Point p, int size) {
        for (int dy = 0; dy < size; dy++)
            for (int dx = 0; dx < size; dx++)
                if (hasInk(img, p.x + dx, p.y + dy)) return false;
        return true;
    }

    private int countTextPixels(BufferedImage img) {
        Color c = labelTextColor();
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 40 && Math.abs(g - c.getGreen()) <= 40
                        && Math.abs(b - c.getBlue()) <= 40) n++;
            }
        return n;
    }

    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        CalendarHeatmapData d = new CalendarHeatmapData();
        d.put(java.time.LocalDate.of(2026, 1, 5), 1d);
        new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed()).selfCheck();
    }
}
