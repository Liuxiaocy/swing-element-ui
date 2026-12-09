package org.swelement.ui;

import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.ColorScale;
import org.swelement.chart.LinearColorScale;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * 日历热力图（V3 spec §6）：GitHub 贡献图风格——列=ISO 周（左→右递增）、行=星期一~日（上→下）。
 * 月份标签顶部、星期标签左侧（垂直居中对齐所在行格子，格子下限 = 星期字高 + 2）；
 * 零值/无数据日淡灰底（fillBase 系派生，对画布底 ≥3:1 可辨）；未来日期（相对数据最大日期）
 * 不画；ColorScale 与 AstHeatmap 共享。hover 单元格描边 + tooltip 浮层（文案可经
 * {@link #setTooltipFormatter} 定制，W13 终审 I-1 平移姊妹件 AstHeatmap）+ Less/More 图例。
 * 动画："fade" 通道 400ms easeOut。
 */
public class AstCalendarHeatmap extends AstDisplayComponent {

    /** 基准格子边长（px）——动态下限见 {@link #minCellSize()}。 */
    private static final int CELL = 12;
    /** 格子间隙（px）。 */
    private static final int GAP = 2;
    /** 格子圆角（px）。 */
    private static final int CELL_ARC = 2;

    private CalendarHeatmapData data;
    private ColorScale scale;
    /** 动态格子边长（paint 按容器尺寸与周数计算，4..26px；绘制/cellAt/自检共用——
     *  用户需求「放大」：固定 12px 格子在大容器中过小，改为随容器缩放铺满）。 */
    private int cellSize = CELL;
    /** 动态格子步距（边长 + 间隙）。 */
    private int cellPitch = CELL + GAP;
    /** hover 命中格（列/行），null = 无（评审批 D：补 hover 描边，对照 AstHeatmap）。 */
    private Point hoverCell;
    /** Less/More 图例开关（评审批 D：补齐 AstHeatmap 同款图例）。 */
    private boolean legendEnabled = true;
    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point cellClickPress;

    // ==================== tooltip（W13 终审 I-1 补遗——平移姊妹件 AstHeatmap :286-363） ====================

    /** tooltip 浮层宿主（ScreenLayer 屏幕级浮层——不被 owner 窗口边界裁剪；showTip 建 / hideTip 销毁）。 */
    private ScreenLayer tipLayer;
    /**
     * tooltip 文案定制器（null = 默认文案）：入参 (日期, 值) 与 {@link #addCellClickListener}
     * 同 Integer 口径（无数据/零值 0、有值四舍五入）；异常不捕获——随被平移件 AstHeatmap
     * 无捕获口径，沿事件线程传播。
     */
    private java.util.function.BiFunction<LocalDate, Integer, String> tooltipFormatter;
    /** 最近一次 tooltip 文案捕获（showTip 入参原样）：离屏自检无 Window 祖先时浮层不建
     *  （showTip 早退），文案仍可断言——⑨ 钉观测口（AstHeatmap ④ 局限的同款补法）。 */
    private String lastTipTitle = "", lastTipValue = "";

    /**
     * 构造日历热力图：注册 fade 入场通道、装载数据与色阶，并安装 hover 单元格描边 +
     * tooltip 浮层监听（对照 AstHeatmap 的 hover 反馈——W13 终审 I-1 补文字提示机制）。
     *
     * @param data 日期→值映射（null 拒绝，见 {@link #setData}）
     * @param scale 连续色阶（null 拒绝，见 {@link #setColorScale}）
     */
    public AstCalendarHeatmap(CalendarHeatmapData data, ColorScale scale) {
        anim.register("fade", theme().getAnimSlow(), Easing::easeOut);
        try {
            setData(data);
            setColorScale(scale);
        } catch (RuntimeException e) {
            throw failConstruction(e);   // 校验在两个 setter 里：构造期抛出要先摘监听
        }
        // 评审批 D：hover 单元格描边（对照 AstHeatmap 的 hover 反馈）；W13 终审 I-1：
        // hover 变更时同步挂载/销毁 tooltip 浮层（showTipForDate——平移 AstHeatmap onMoved）
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                Point hit = cellAt(e.getX(), e.getY());
                if (hit == null ? hoverCell != null : !hit.equals(hoverCell)) {
                    hoverCell = hit;
                    LocalDate d = hit == null ? null : dateAt(e.getPoint());
                    if (d != null) showTipForDate(e.getX(), e.getY(), d);
                    else hideTip(); // 移出 / 命中未来格（不画不提示，与点击派发同口径）
                    repaint();
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                if (hoverCell != null) { hoverCell = null; repaint(); }
                hideTip(); // 幂等——AstHeatmap mouseExited 同款
            }
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) cellClickPress = e.getPoint(); // 点击起点（拖拽判据，W6 批次 B）
            }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                boolean plainClick = e.getButton() == java.awt.event.MouseEvent.BUTTON1
                        && cellClickPress != null
                        && cellClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                cellClickPress = null;
                if (!plainClick) return;
                Point hit = cellAt(e.getX(), e.getY());
                if (hit == null) return; // 格间隙/标签带/网格外不派发
                LocalDate date = dateOfCell(hit);
                if (date == null || date.isAfter(data.getMaxDate())) return; // 未来格（绘制侧不画）不派发
                fireCellClick(date, cellClickValue(data.get(date)));
            }
        });
    }

    /** 图例开关。 */
    public void setLegendEnabled(boolean b) { this.legendEnabled = b; repaint(); }
    /**
     * 图例开关（Less/More 色标带，默认 true）。
     */
    public boolean isLegendEnabled() { return legendEnabled; }

    /**
     * 最小格子边长 = 星期 caption 字高 + 2px（用户实测缺陷 b 修复）：旧固定 12px 格子里
     * caption（YaHei 14px，字高 19）文字比格子大且顶对齐溢出行——格子下限随字高，
     * 行距按「格子 + 间隙」重算，星期文字才可能与所在行格子对齐。
     */
    private int minCellSize() {
        return getFontMetrics(theme().getFontCaption()).getHeight() + 2;
    }

    /**
     * 零值/无数据格底色：fillBase token 系派生，对画布底 fillBlank 保持 ≥3:1
     * （WCAG 2.1 非文字图形下限；格子无文字，不适用 4.5 文字档）——纯 fillBase
     * （light #F5F7FA）对白底仅 ~1.06:1，旧实现干脆不画（与背景不可辨，用户实测缺陷 a）。
     * ensureContrast 自动分支：浅底加深 / 深底提亮，双主题同式。
     */
    private Color emptyCellColor() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getFillBase(), theme().getFillBlank(), 3f);
    }

    /** 自检用：零值/无数据格底色。 */
    Color emptyCellColorForTest() { return emptyCellColor(); }

    /** 组件坐标 → 命中格（列/行），网格外或未 paint 前返回 null。 */
    private Point cellAt(int x, int y) {
        if (gridOrigin == null) return null;
        if (x < gridOrigin.x || y < gridOrigin.y) return null; // 负偏移截断为 0 会误判第 0 列/行
        int col = (x - gridOrigin.x) / cellPitch;
        int row = (y - gridOrigin.y) / cellPitch;
        if (col < 0 || row < 0 || row > 6) return null;
        if (x - gridOrigin.x > col * cellPitch + cellSize) return null;
        if (y - gridOrigin.y > row * cellPitch + cellSize) return null;
        return new Point(col, row);
    }

    /**
     * 组件坐标 → 命中日期（W13 终审 I-1 提公开，审计：点击位置查询——W6-T2 姊妹件
     * AstHeatmap {@code cellAt(Point)} 提公开同款）：网格外、格间隙（GAP 带不归属任何格）、
     * 未 paint（无网格几何）或未来日期格（相对数据最大日期，绘制侧不画——点击派发同口径）
     * 返回 null；零值/无数据灰底格为一等公民正常命中。行列命中与 paint 绘制节距同几何
     * （{@code cellPitch} 整除节距 floor 取格）；hover 描边/tooltip 与外部位点查询由此法共用。
     *
     * @param p 组件坐标点（null 返回 null）
     * @return 命中格日期；无命中 null
     */
    public LocalDate dateAt(java.awt.Point p) {
        if (p == null) return null;
        Point cell = cellAt(p.x, p.y);
        if (cell == null) return null;
        LocalDate d = dateOfCell(cell);
        if (d == null || d.isAfter(data.getMaxDate())) return null; // 未来格（不画）不命中
        return d;
    }

    // ==================== 单元格点击回调（W6 批次 B，T2） ====================

    private final org.swelement.core.ListenerList<
            java.util.function.BiConsumer<LocalDate, Integer>> cellClickListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<LocalDate, Integer>>();

    /**
     * 注册日历格点击监听（W6 批次 B）。监听器由组件强引用持有（开发规范 §8.1），匿名 lambda
     * 可以直接传入。左键无拖拽（&lt;4px）单击<b>已绘制</b>日历格时回调 {@code accept(日期, 值)}：
     * <ul>
     *   <li>值口径（模型 Double → 回调 Integer）：无数据/零值日回调 0（灰底格在绘制侧为一等
     *       公民，点击查值语义 = 该日计数缺省 0）；有值日四舍五入取整。</li>
     *   <li>未来日期格（相对数据最大日期，绘制侧不画）与格间隙/标签带不派发。</li>
     * </ul>
     *
     * @param l 监听器（BiConsumer&lt;日期, 值&gt;）
     */
    public void addCellClickListener(java.util.function.BiConsumer<LocalDate, Integer> l) {
        cellClickListeners.add(l);
    }

    /** 注销日历格点击监听。 */
    public void removeCellClickListener(java.util.function.BiConsumer<LocalDate, Integer> l) {
        cellClickListeners.remove(l);
    }

    /** 日历格点击派发（mouseReleased 左键无拖拽且 cellAt 命中已绘制日期时；内部）。 */
    private void fireCellClick(LocalDate date, int value) {
        for (java.util.function.BiConsumer<LocalDate, Integer> l : cellClickListeners.snapshot()) {
            l.accept(date, Integer.valueOf(value));
        }
    }

    /**
     * 命中格（列/行）→ 该格日期（首列周一 = alignToMonday(minDate)，行 = 星期一~日）。
     * 未装数据返回 null。
     */
    private LocalDate dateOfCell(Point cell) {
        if (data == null || data.size() == 0 || cell == null) return null;
        return alignToMonday(data.getMinDate()).plusDays(cell.x * 7L + cell.y);
    }

    /** 命中格值 → 回调 Integer 口径（null/零值 → 0，有值四舍五入；见 addCellClickListener）。 */
    private static int cellClickValue(java.lang.Double v) {
        return v == null ? 0 : (int) Math.round(v.doubleValue());
    }

    // ==================== tooltip 浮层（W13 终审 I-1 补遗——平移姊妹件 AstHeatmap :286-363） ====================

    /**
     * 设置 tooltip 文案定制器（W13 终审 I-1 补遗）：hover 日历格时浮层文案改为
     * {@code apply(日期, 值)} 返回串（单串口径——浮层标题列承载，值列留空）。
     * <ul>
     *   <li>入参值口径与 {@link #addCellClickListener} 同款：无数据/零值日 0、有值日四舍五入取整。</li>
     *   <li>{@code f} 为 null 回默认文案：标题列 = ISO 日期（{@link LocalDate#toString()}）、
     *       值列 = 同口径取整值——平移姊妹件 AstHeatmap「标题 + 值」双列默认同款。</li>
     *   <li>formatter 抛出异常不捕获（随被平移件 AstHeatmap 无捕获口径），沿事件线程传播；
     *       定制器由组件强持有（字段引用）。</li>
     * </ul>
     *
     * @param f 文案定制器（null = 默认文案）
     */
    public void setTooltipFormatter(java.util.function.BiFunction<LocalDate, Integer, String> f) {
        this.tooltipFormatter = f;
    }

    /** hover 格 → tooltip 文案（formatter 优先单串；null 回默认「ISO 日期 | 取整值」双列）并显示。 */
    private void showTipForDate(int px, int py, LocalDate date) {
        Integer v = Integer.valueOf(cellClickValue(data.get(date)));
        if (tooltipFormatter != null) {
            showTip(px, py, tooltipFormatter.apply(date, v), "");
        } else {
            showTip(px, py, date.toString(), String.valueOf(v));
        }
    }

    /**
     * 在命中点右下偏移 12px 处显示日历格 tooltip 浮层（先销毁旧层再建；无 Window 祖先
     * 时早退——离屏自检常态，文案观测口 {@code lastTipTitle/lastTipValue} 仍已记录）。
     * 平移姊妹件 AstHeatmap 同名机制（ScreenLayer 屏幕级浮层宿主，W13 终审 I-1）。
     *
     * @param px    命中点 x（组件坐标）
     * @param py    命中点 y（组件坐标）
     * @param title 标题（默认口径 = ISO 日期）
     * @param value 值文本（默认口径 = 取整值；formatter 单串口径留空）
     */
    protected void showTip(int px, int py, String title, String value) {
        hideTip();
        lastTipTitle = title;   // 自检观测口：无窗早退前捕获——离屏文案断言锚点
        lastTipValue = value;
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

    /** 日历格 tooltip 面板：标题 + 单值行（AstHeatmap TipPanel 平移——fillBlank 圆角底 + borderLight 描边）。 */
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

    // 自检观测口（原样读出——AstHeatmap hideTipForTest 同款形态；文案/浮层显示态）
    String tipTitleForTest() { return lastTipTitle; }
    String tipValueForTest() { return lastTipValue; }
    boolean tipShowingForTest() { return tipLayer != null && tipLayer.isShowing(); }

    /**
     * 替换日期数据并重放 fade 入场动画；tooltip 浮层随旧数据文案作废即销毁
     * （AstHeatmap setData 同款）。
     *
     * @param d 新数据（null 抛 IAE）
     * @throws IllegalArgumentException d 为 null
     */
    public final void setData(CalendarHeatmapData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        hideTip();
        anim.go("fade", 0f, 1f);
        repaint();
    }

    /**
     * 替换连续色阶并重绘。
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
     * 当前日期数据（构造/setData 原样返回）。
     */
    public CalendarHeatmapData getData() { return data; }

    /**
     * 当前色阶（构造/setColorScale 原样返回）。
     */
    public ColorScale getColorScale() { return scale; }

    /** 当周周一（纯函数）。 */
    static LocalDate alignToMonday(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /**
     * 首选尺寸：按 20 周基准宽 × 7 行（周一开头）+ 星期/月份标签带 + Less/More 图例带
     * 推导，格子基准取「caption 字高 + 2」下限。
     */
    @Override
    public Dimension getPreferredSize() {
        int weeks = 20; // 基准展示宽度（20 周），容器可拉伸按实际数据铺满
        // 高度含 Less/More 图例带（评审批 D）：7 行格 + 图例 16px；
        // 格子基准取 minCellSize()（字高 + 2，用户实测缺陷 b：格子不小于星期文字）
        int cell = Math.max(CELL, minCellSize());
        return new Dimension(8 + weeks * (cell + GAP) + 24, 14 + 7 * (cell + GAP) + 18 + 16);
    }

    /**
     * 自绘日历格：按容器动态缩放格子边长（上限 26px、下限字高 + 2），零值/无数据画
     * 可辨淡灰底、有值经色阶着色（整体随 fade 淡入），月份标签带 + 星期标签带 + 可选
     * Less/More 色标图例。
     */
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
            // 动态格子边长（用户需求「放大」）：按容器可用宽/周数与高/7 行缩放，
            // 上限 26px（过大的格子会失去贡献图密度感）；下限 = 字高 + 2（缺陷 b：
            // 格子不得小于星期文字——间隙固定 GAP，行距 = 格子 + 间隙随之重算）
            long weeks = java.time.temporal.ChronoUnit.WEEKS.between(first, lastAligned) + 1;
            int legendH = legendEnabled ? 16 + 6 : 0;
            int availW = w - gx - theme().getSpaceElement();
            int availH = h - gy - legendH - theme().getSpaceSm();
            int minPitch = Math.max(CELL, minCellSize()) + GAP;
            int pitch = (int) Math.max(minPitch, Math.min(
                    Math.min(availW / (double) Math.max(1, weeks),
                            availH / 7d), 26 + GAP));
            cellPitch = pitch;
            cellSize = Math.max(4, pitch - GAP);
            // 格子：零值/无数据 → 淡灰底（fillBase 系派生，与画布底 ≥3:1 可辨——
            // 用户实测缺陷 a：旧实现 v==null 直接跳过、零值走色标最低色近白，均与背景不可辨）
            for (LocalDate d = first; !d.isAfter(lastAligned); d = d.plusDays(1)) {
                if (d.isAfter(last)) continue; // 未来日期不画
                Double v = data.get(d);
                long col = java.time.temporal.ChronoUnit.WEEKS.between(first, d);
                int row = d.getDayOfWeek().getValue() - 1; // MONDAY=1 → 0
                int x = gx + (int) col * cellPitch;
                int y = gy + row * cellPitch;
                if (v == null || v == 0d) {
                    g2.setColor(withAlpha(emptyCellColor(), alpha));
                    g2.fillRoundRect(x, y, cellSize, cellSize, CELL_ARC * 2, CELL_ARC * 2);
                    continue;
                }
                double norm = data.getMax() > data.getMin()
                        ? (v - data.getMin()) / (data.getMax() - data.getMin()) : 0.5d;
                g2.setColor(withAlpha(scale.colorFor(norm), alpha));
                g2.fillRoundRect(x, y, cellSize, cellSize, CELL_ARC * 2, CELL_ARC * 2);
            }
            gridOrigin = new Point(gx, gy);
            // 月份标签：当月 1 号所在列顶部
            g2.setColor(labelTextColor());
            LocalDate monthCursor = first.withDayOfMonth(1);
            while (!monthCursor.isAfter(last)) {
                if (!monthCursor.isBefore(first)) {
                    long col = java.time.temporal.ChronoUnit.WEEKS.between(first, monthCursor);
                    int x = gx + (int) col * cellPitch;
                    g2.drawString(AstMessages.getFmt("calendar.month.short", // i18n 批 2 key 化（en 下 8M）
                            String.valueOf(monthCursor.getMonthValue())), x, gy - 4);
                }
                monthCursor = monthCursor.plusMonths(1).withDayOfMonth(1);
            }
            // 星期标签：一/三/五（行 0/2/4；i18n 批 2 复用 calendar.weekday.*，en 下 Mo/We/Fr）
            // 垂直居中对齐所在行格子（缺陷 b 修复：旧基线 = 格顶 + ascent，文字从格顶
            // 向下溢出行；现按格中心 - 字高/2 + ascent 居中，格子下限 ≥ 字高 + 2）
            String[] names = {AstMessages.get("calendar.weekday.mon"), "",
                    AstMessages.get("calendar.weekday.wed"), "",
                    AstMessages.get("calendar.weekday.fri"), "", ""};
            for (int row = 0; row < 7; row++) {
                if (names[row].isEmpty()) continue;
                int rowCenterY = gy + row * cellPitch + cellSize / 2;
                g2.drawString(names[row], theme().getSpaceElement(),
                        rowCenterY - fm.getHeight() / 2 + fm.getAscent());
            }
            // hover 单元格描边（评审批 D）：文本 ink ≥4.5:1，覆盖非文本 3:1 下限
            if (hoverCell != null) {
                int hx = gx + hoverCell.x * cellPitch;
                int hy = gy + hoverCell.y * cellPitch;
                g2.setColor(labelTextColor());
                g2.setStroke(new BasicStroke(1f));
                g2.drawRect(hx - 1, hy - 1, cellSize + 2, cellSize + 2);
            }
            // Less/More 图例（评审批 D，对照 AstHeatmap 色条图例）：底部 5 档渐变小格
            // 文案经 AstMessages 本地化（i18n：宽度和绘制取同一本地串）
            if (legendEnabled) {
                String less = AstMessages.get("heatmap.less");
                String more = AstMessages.get("heatmap.more");
                int ly = gy + 7 * cellPitch + 6;
                int sw = 10;
                int lx = gx;
                g2.setFont(theme().getFontCaption());
                FontMetrics lfm = g2.getFontMetrics();
                g2.setColor(labelTextColor());
                g2.drawString(less, lx, ly + lfm.getAscent());
                lx += lfm.stringWidth(less) + 6;
                for (int i = 0; i < 5; i++) {
                    g2.setColor(withAlpha(scale.colorFor(i / 4d), alpha));
                    g2.fillRect(lx, ly, sw, sw);
                    lx += sw + 2;
                }
                g2.setColor(labelTextColor());
                g2.drawString(more, lx + 4, ly + lfm.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    private Point gridOrigin; // paint 后有效（自检断言用）

    /** paint 后动态格子边长（自检/调试）。 */
    int cellSizeForTest() { return cellSize; }

    /** paint 后动态格子步距（自检/调试）。 */
    int cellPitchForTest() { return cellPitch; }

    /** paint 后网格原点（自检/调试）。 */
    Point gridOriginForTest() { return gridOrigin; }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：alignToMonday 纯数学（周三/周一对齐）、禁动画离屏渲染下格子颜色映射、
     * 零值/未来日期绘制口径与图例几何。
     */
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
            // 400×200：可用高/7 ≈ 21 < 新下限（字高+2+间隙）→ pitch 走下限路径，
            // 旧固定 12px 下限（pitch≈21、格 19 < 字高+2）在 ⑦ 的格子尺寸断言处被拦截
            cal.setSize(400, 200);
            BufferedImage img = render(cal);

            // ① 首格：start 为周一 → 首列首行（网格原点处）应有格子像素
            Point origin = cal.gridOriginForTest();
            assert origin != null : "paint 后应有网格原点";
            assert hasInk(img, origin.x + 1, origin.y + 1) : "首格应有像素";

            // ② 未来日期不画：第 5 列（col 4）周一 2026-02-02 应有像素（部分周确实绘制），
            //    同列周六 2026-02-07 / 周日 2026-02-08 超出最大日期 → 该行应全空
            Point fifthCol = new Point(origin.x + 4 * cal.cellPitch + 1, origin.y);
            assert hasInk(img, fifthCol.x, fifthCol.y + 1) : "第 5 列周一应有像素（部分周绘制）";
            assert allTransparentIn(img, new Point(fifthCol.x, origin.y + 5 * cal.cellPitch + 1), cal.cellSize - 2)
                    : "未来日期（第 5 列周六）不应绘制";
            assert allTransparentIn(img, new Point(fifthCol.x, origin.y + 6 * cal.cellPitch + 1), cal.cellSize - 2)
                    : "未来日期（第 5 列周日）不应绘制";

            // ③ 月份/星期标签像素（labelTextColor）
            assert countTextPixels(img) > 0 : "应有月份/星期标签像素";
            assertContrast(cal.labelTextColorForTest(), theme().getFillBlank(), "calendar 标签", 4.5f);

            // ④ 评审批 D：Less/More 图例（网格下方应有图例墨迹）
            {
                int legendY = origin.y + 7 * cal.cellPitch + 6;
                int legendInk = 0;
                for (int y = legendY; y < legendY + 10 && y < img.getHeight(); y++)
                    for (int x = origin.x; x < img.getWidth(); x++)
                        if (hasInk(img, x, y)) legendInk++;
                assert legendInk > 20 : "Less/More 图例应有像素, got " + legendInk;
                // hover 描边：命中首格 → 外扩 1px 描边像素出现。
                // 注：1px BasicStroke + drawRect 在 AA + STROKE_PURE 下为亚像素覆盖，
                // 描边像素 alpha 最高约 191（角）/127（边），永不达 hasInk 的 200 门限——
                // 改用描边环带最大 alpha ≥ 100 判定（描边缺失时环带为背景 0，断言仍有效）。
                java.awt.event.MouseEvent mv = new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                        origin.x + 5, origin.y + 5, 0, false);
                cal.dispatchEvent(mv);
                BufferedImage himg = render(cal);
                int ringL = origin.x - 1, ringR = origin.x + cal.cellSize + 1;
                int ringT = origin.y - 1, ringB = origin.y + cal.cellSize + 1;
                int maxAlpha = 0;
                for (int x = ringL; x <= ringR; x++) {
                    maxAlpha = Math.max(maxAlpha, alphaAt(himg, x, ringT));
                    maxAlpha = Math.max(maxAlpha, alphaAt(himg, x, ringB));
                }
                for (int y = ringT; y <= ringB; y++) {
                    maxAlpha = Math.max(maxAlpha, alphaAt(himg, ringL, y));
                    maxAlpha = Math.max(maxAlpha, alphaAt(himg, ringR, y));
                }
                assert maxAlpha >= 100 : "hover 描边应在命中格外沿出现（环带最大 alpha）, got " + maxAlpha;
                cal.dispatchEvent(new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1, 0, false));
            }
            // ⑤ 动态格子缩放（用户需求「放大」）：大容器中格子应比基准 12px 大
            //（400×200 / 5 周 → 下限路径 pitch=23（字高 19+2+间隙 2），格子 21px > 12px）
            assert cal.cellSize > CELL : "大容器格子应放大, got " + cal.cellSize;

            // ⑥ 用户实测缺陷 a：零值/无数据格淡灰底可辨——一年数据（大量零值天 +
            //    无数据天）离屏绘制，断言灰底像素 rgbNear 且与画布底色可区分（色距断言）
            {
                CalendarHeatmapData yr = new CalendarHeatmapData();
                LocalDate yStart = LocalDate.of(2026, 1, 5); // 周一
                for (int i = 0; i < 365; i++) {
                    LocalDate dd = yStart.plusDays(i);
                    if (i % 3 == 0) yr.put(dd, 0.4 + (i % 7) / 10d); // 有热力天
                    else if (i % 3 == 1) yr.put(dd, 0.0);            // 零值天（约 1/3）
                    // i % 3 == 2 → 无数据天（不 put；位于 min/max 之间 → 亦应画灰底）
                }
                AstCalendarHeatmap yc = new AstCalendarHeatmap(yr, LinearColorScale.blueGreenRed());
                yc.setSize(1320, 280);
                BufferedImage yimg = render(yc);
                Point yOrig = yc.gridOriginForTest();
                int yPitch = yc.cellPitchForTest(), yCell = yc.cellSizeForTest();
                assert yOrig != null && yCell > 0 : "年数据 paint 后应有网格几何";
                Color emptyC = yc.emptyCellColorForTest();
                LocalDate zeroDay = yStart.plusDays(1); // i=1 → 0.0
                LocalDate missDay = yStart.plusDays(2); // i=2 → 未 put（无数据天）
                LocalDate hotDay = yStart.plusDays(3);  // i=3 → 有值（0.4+）
                java.util.List<LocalDate> empties = java.util.Arrays.asList(zeroDay, missDay);
                for (LocalDate dd : empties) {
                    int px = yOrig.x + (int) java.time.temporal.ChronoUnit.WEEKS.between(yStart, dd) * yPitch + yCell / 2;
                    int py = yOrig.y + (dd.getDayOfWeek().getValue() - 1) * yPitch + yCell / 2;
                    int rgb = yimg.getRGB(px, py);
                    assert ((rgb >>> 24) & 0xFF) == 255
                            : "零值/无数据格应不透明（灰底实体）, day=" + dd;
                    assert Math.abs(((rgb >> 16) & 0xFF) - emptyC.getRed()) <= 6
                            && Math.abs(((rgb >> 8) & 0xFF) - emptyC.getGreen()) <= 6
                            && Math.abs((rgb & 0xFF) - emptyC.getBlue()) <= 6
                            : "零值/无数据格像素应为淡灰底（rgbNear）, day=" + dd
                            + " px=" + Integer.toHexString(rgb) + " exp=" + Integer.toHexString(emptyC.getRGB());
                }
                // 有值天不应是灰底（防灰底误刷到正常格）
                int hx = yOrig.x + (int) java.time.temporal.ChronoUnit.WEEKS.between(yStart, hotDay) * yPitch + yCell / 2;
                int hy = yOrig.y + (hotDay.getDayOfWeek().getValue() - 1) * yPitch + yCell / 2;
                int hrgb = yimg.getRGB(hx, hy);
                int hDist = Math.abs(((hrgb >> 16) & 0xFF) - emptyC.getRed())
                        + Math.abs(((hrgb >> 8) & 0xFF) - emptyC.getGreen())
                        + Math.abs((hrgb & 0xFF) - emptyC.getBlue());
                assert hDist > 30 : "有值天像素不应接近灰底, dist=" + hDist;
                // 灰底与画布背景（fillBlank）可区分：对比度 ≥2.9（ensureContrast 3f 的实现舍入余量）
                // + 曼哈顿色距 ≥30——纯 fillBase 对白底仅 ~1.06:1 即缺陷 a 的不可辨根源
                Color bg = theme().getFillBlank();
                float l1 = org.swelement.core.ElementTheme.luminance(emptyC);
                float l2 = org.swelement.core.ElementTheme.luminance(bg);
                float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
                assert ratio >= 2.9f : "零值格灰底与画布底对比度不足, got " + ratio;
                int emptyDist = Math.abs(emptyC.getRed() - bg.getRed())
                        + Math.abs(emptyC.getGreen() - bg.getGreen())
                        + Math.abs(emptyC.getBlue() - bg.getBlue());
                assert emptyDist >= 30 : "零值格灰底与画布底色距不足, got " + emptyDist;
            }

            // ⑦ 用户实测缺陷 b：星期文字与格子行对齐——「一」墨迹中心 y 与第一行格子
            //    中心 y 对齐（±2px），格子边长 ≥ 星期字高 + 2px
            {
                FontMetrics cfm = cal.getFontMetrics(theme().getFontCaption());
                assert cal.cellSize >= cfm.getHeight() + 2
                        : "格子边长应 ≥ 星期字高+2, cell=" + cal.cellSize + " fontH=" + cfm.getHeight();
                // 左带（x < 网格原点）第一行区间内唯一墨迹 = 星期「一」；月标签在带外（x ≥ gx）
                long sumY = 0;
                int cntY = 0;
                for (int y = origin.y; y < origin.y + cal.cellPitch; y++)
                    for (int x = 0; x < origin.x; x++)
                        if (hasInk(img, x, y)) { sumY += y; cntY++; }
                assert cntY > 0 : "第一行星期文字「一」应有墨迹";
                double centroidY = sumY / (double) cntY;
                double row0Center = origin.y + cal.cellSize / 2d;
                assert Math.abs(centroidY - row0Center) <= 2
                        : "星期「一」墨迹中心应与第一行格子中心对齐(±2px), ink=" + centroidY
                        + " cellCenter=" + row0Center;
            }

            // ⑨ W13 终审 I-1 补遗钉：dateAt 提公开 + tooltip 文案机制（平移姊妹件
            //    AstHeatmap :286-363 showTip/hideTip ScreenLayer 浮层）。离屏口径：
            //    ScreenLayer 浮层需 Window 祖先（showTip 无窗早退——AstHeatmap ④ 同款
            //    局限），文案观测口 = lastTip 捕获（showTip 入参原样）；「浮层真出现/
            //    移出真隐藏」在 ⑧ 真窗段以 tipShowingForTest 钉（dispatchEvent 直派，
            //    W11 R4 口径）。变异锚点：mouseMoved 的 tooltip 挂载（showTipForDate）。
            {
                // —— dateAt 正钉：已知格中心 → 该格日期（2026-01-26，i=21，与 ⑧ 正钉2 同日） ——
                LocalDate at21 = start.plusDays(21);
                int col21 = (int) java.time.temporal.ChronoUnit.WEEKS.between(start, at21);
                int row21 = at21.getDayOfWeek().getValue() - 1;
                Point p21 = new Point(origin.x + col21 * cal.cellPitch + cal.cellSize / 2,
                        origin.y + row21 * cal.cellPitch + cal.cellSize / 2);
                assert at21.equals(cal.dateAt(p21))
                        : "⑨ dateAt 已知格中心应返回该格日期, got " + cal.dateAt(p21);
                // —— dateAt 反钉1：网格外（左上标签带）null；反钉2：格间隙 null；反钉3：null 入参 null ——
                assert cal.dateAt(new Point(2, 2)) == null : "⑨ dateAt 网格外应 null";
                Point pGap = new Point(origin.x + col21 * cal.cellPitch + cal.cellSize + 1, p21.y);
                assert cal.dateAt(pGap) == null : "⑨ dateAt 格间隙应 null";
                assert cal.dateAt(null) == null : "⑨ dateAt null 入参应 null";
                // —— dateAt 反钉4：未来格（绘制侧不画）不命中——AstHeatmap「空格不命中」同款口径 ——
                LocalDate atF = d.getMaxDate().plusDays(1);
                int colF = (int) java.time.temporal.ChronoUnit.WEEKS.between(start, atF);
                int rowF = atF.getDayOfWeek().getValue() - 1;
                if (colF >= 0 && rowF >= 0 && rowF <= 6 && atF.isAfter(d.getMaxDate())) {
                    Point pF = new Point(origin.x + colF * cal.cellPitch + cal.cellSize / 2,
                            origin.y + rowF * cal.cellPitch + cal.cellSize / 2);
                    assert cal.dateAt(pF) == null
                            : "⑨ dateAt 未来格应 null（不画不命中）, got " + cal.dateAt(pF);
                }

                // —— tooltip 默认口径：MOUSE_MOVED 直派（W11 R4）到 p21 →
                //    「ISO 日期（标题列）+ 取整值（值列）」——AstHeatmap 标题/值双列默认同款 ——
                cal.dispatchEvent(new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                        p21.x, p21.y, 0, false));
                assert at21.toString().equals(cal.tipTitleForTest())
                        : "⑨ tooltip 默认标题应为 ISO 日期, got " + cal.tipTitleForTest();
                assert String.valueOf(cellClickValue(d.get(at21))).equals(cal.tipValueForTest())
                        : "⑨ tooltip 默认值应为模型值取整口径, got " + cal.tipValueForTest();

                // —— formatter 钉：set → 换格 hover → 自定义文案；null → 回默认 ——
                final String customTip = "自定义·终审I1";
                cal.setTooltipFormatter(new java.util.function.BiFunction<LocalDate, Integer, String>() {
                    public String apply(LocalDate dd, Integer vv) { return customTip + ":" + dd + "#" + vv; }
                });
                LocalDate at22 = start.plusDays(22); // 相邻格（col 3/row 1）——showTip 仅 hover 变更时触发
                Point p22 = new Point(origin.x + col21 * cal.cellPitch + cal.cellSize / 2,
                        origin.y + (row21 + 1) * cal.cellPitch + cal.cellSize / 2);
                cal.dispatchEvent(new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                        p22.x, p22.y, 0, false));
                assert (customTip + ":" + at22 + "#" + cellClickValue(d.get(at22)))
                        .equals(cal.tipTitleForTest())
                        : "⑨ setTooltipFormatter 后应为自定义文案, got " + cal.tipTitleForTest();
                assert "".equals(cal.tipValueForTest())
                        : "⑨ formatter 单串口径值列应留空, got " + cal.tipValueForTest();
                cal.setTooltipFormatter(null);
                LocalDate at23 = start.plusDays(23);
                Point p23 = new Point(origin.x + col21 * cal.cellPitch + cal.cellSize / 2,
                        origin.y + (row21 + 2) * cal.cellPitch + cal.cellSize / 2);
                cal.dispatchEvent(new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                        p23.x, p23.y, 0, false));
                assert at23.toString().equals(cal.tipTitleForTest())
                        : "⑨ formatter 清除应回默认文案, got " + cal.tipTitleForTest();

                // —— 移出隐藏钉：MOUSE_EXITED → hover 清 + tip 层销毁（离屏层未建，断言字段态） ——
                cal.dispatchEvent(new java.awt.event.MouseEvent(cal,
                        java.awt.event.MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1, 0, false));
                assert cal.hoverCell == null : "⑨ 移出后 hover 应清";
                assert cal.tipLayer == null : "⑨ 移出后 tooltip 层应销毁";
                assert !cal.tipShowingForTest() : "⑨ 移出后浮层不应在显示";
            }

        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        // ⑧ W6 批次 B 点击钉（T2）：日历格点击回调——正钉1 探针首命中格（(日期,值) 与模型一致）；
        //     正钉2 已知非零日期格（行列由模型日期推得，非写死坐标）；空档格钉（min/max 之间
        //     未 put 日 → 派发值缺省 0，语义见 addCellClickListener）；反钉1 未来格
        //     （> maxDate，绘制侧不画）不派发；反钉2 右键不派发。真窗 + Robot（AstChart ⑬
        //     先例形态，host/click helper 取 AstHeatmap 矩阵件共用静态版）；首命中格由 4px
        //     网格探针经 cellAt 定位（不写死坐标）。headless / Robot 不可用环境跳过。
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot8 = null;
            try {
                robot8 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstCalendarHeatmap click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot8 != null) {
                boolean animPrev8 = org.swelement.core.Animator.isAnimationsEnabled();
                javax.swing.JFrame pinFrame8 = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // fade 直接落终值——几何确定
                    robot8.setAutoDelay(40);
                    CalendarHeatmapData pinD = new CalendarHeatmapData();
                    LocalDate pinStart = LocalDate.of(2026, 1, 5); // 周一
                    for (int i = 0; i < 33; i++) {
                        if (i == 3) continue; // 空档日 2026-01-08：不 put（位于 min/max 之间 → 画灰底）
                        pinD.put(pinStart.plusDays(i), i % 4 == 0 ? 0.0 : i / 33d);
                    }
                    AstCalendarHeatmap pin = new AstCalendarHeatmap(pinD, LinearColorScale.blueGreenRed());
                    pin.setSize(400, 200);
                    pinFrame8 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑧ 宿主窗应完成显示";
                    robot8.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降（gridOrigin 就绪）
                    Point origin8 = pin.gridOriginForTest();
                    int pitch8 = pin.cellPitchForTest(), cell8 = pin.cellSizeForTest();
                    assert origin8 != null && pitch8 > 0 && cell8 > 0 : "⑧ 前置：paint 后应有网格几何";
                    LocalDate first8 = alignToMonday(pinD.getMinDate());
                    // 网格探针：4px 步进扫 cellAt 找首个「已绘制日期」命中格（跳过未来格）→ 格中心为点击点
                    int probeCol = -1, probeRow = -1;
                    for (int y = 0; y < pin.getHeight() && probeCol < 0; y += 4) {
                        for (int x = 0; x < pin.getWidth(); x += 4) {
                            Point hit = pin.cellAt(x, y);
                            if (hit == null) continue;
                            LocalDate d = first8.plusDays(hit.x * 7L + hit.y);
                            if (!d.isAfter(pinD.getMaxDate())) { probeCol = hit.x; probeRow = hit.y; break; }
                        }
                    }
                    assert probeCol >= 0 : "⑧ 网格探针应找到已绘制命中格";
                    final java.util.List<Object[]> hits8 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<Object[]>());
                    final java.util.function.BiConsumer<LocalDate, Integer> held8 =
                            new java.util.function.BiConsumer<LocalDate, Integer>() {
                                public void accept(LocalDate d, Integer v) {
                                    hits8.add(new Object[]{d, v});
                                }
                            };
                    pin.addCellClickListener(held8);
                    // 正钉1：探针首命中格中心左键单击 → 恰派发一次，(日期,值) 与模型一致
                    int hitX8 = origin8.x + probeCol * pitch8 + cell8 / 2;
                    int hitY8 = origin8.y + probeRow * pitch8 + cell8 / 2;
                    LocalDate expDate1 = first8.plusDays(probeCol * 7L + probeRow);
                    int expVal1 = cellClickValue(pinD.get(expDate1));
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, hitX8, hitY8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑧ 正钉1 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits8.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits8.size() == 1 : "⑧ 正钉1：命中点击应恰派发一次, got " + hits8.size();
                    assert expDate1.equals(hits8.get(0)[0]) && Integer.valueOf(expVal1).equals(hits8.get(0)[1])
                            : "⑧ 正钉1：派发 (日期,值) 应与模型一致, got (" + hits8.get(0)[0] + ","
                              + hits8.get(0)[1] + ") exp (" + expDate1 + "," + expVal1 + ")";
                    // 正钉2：已知非零日期格 2026-01-26（i=21 → 21/33 四舍五入 = 1；行列由模型日期推得）
                    LocalDate expDate2 = pinStart.plusDays(21);
                    int col2 = (int) java.time.temporal.ChronoUnit.WEEKS.between(first8, expDate2);
                    int row2 = expDate2.getDayOfWeek().getValue() - 1;
                    int expVal2 = cellClickValue(pinD.get(expDate2));
                    assert expVal2 == 1 : "⑧ 前置：已知日应取非零整值, got " + expVal2;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin,
                            origin8.x + col2 * pitch8 + cell8 / 2, origin8.y + row2 * pitch8 + cell8 / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑧ 正钉2 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits8.size() < 2; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits8.size() == 2 : "⑧ 正钉2：已知日点击应派发, got " + hits8.size();
                    assert expDate2.equals(hits8.get(1)[0]) && Integer.valueOf(expVal2).equals(hits8.get(1)[1])
                            : "⑧ 正钉2：派发 (日期,值) 应与模型一致, got (" + hits8.get(1)[0] + ","
                              + hits8.get(1)[1] + ") exp (" + expDate2 + "," + expVal2 + ")";
                    // 空档格钉：2026-01-08（min/max 之间未 put，画灰底）→ 派发值缺省 0（本件语义裁定）
                    LocalDate gapDate = pinStart.plusDays(3);
                    assert pinD.get(gapDate) == null : "⑧ 前置：空档日应未 put";
                    int colG = (int) java.time.temporal.ChronoUnit.WEEKS.between(first8, gapDate);
                    int rowG = gapDate.getDayOfWeek().getValue() - 1;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin,
                            origin8.x + colG * pitch8 + cell8 / 2, origin8.y + rowG * pitch8 + cell8 / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑧ 空档格 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits8.size() < 3; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits8.size() == 3 : "⑧ 空档格：灰底格点击应派发（值缺省 0）, got " + hits8.size();
                    assert gapDate.equals(hits8.get(2)[0]) && Integer.valueOf(0).equals(hits8.get(2)[1])
                            : "⑧ 空档格：派发应为 (空档日, 0), got (" + hits8.get(2)[0] + "," + hits8.get(2)[1] + ")";
                    // 反钉1：未来格 2026-02-07（maxDate+1 周六，绘制侧不画）→ 不派发
                    LocalDate futureDate = pinD.getMaxDate().plusDays(1);
                    assert futureDate.isAfter(pinD.getMaxDate()) : "⑧ 前置：未来格应在最大日期之后";
                    int colF = (int) java.time.temporal.ChronoUnit.WEEKS.between(first8, futureDate);
                    int rowF = futureDate.getDayOfWeek().getValue() - 1;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin,
                            origin8.x + colF * pitch8 + cell8 / 2, origin8.y + rowF * pitch8 + cell8 / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑧ 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits8.size() == 3 : "⑧ 反钉1：未来格点击不应派发, got " + hits8.size();
                    // 反钉2：右键（BUTTON3）正钉1 命中中心 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, hitX8, hitY8,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑧ 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits8.size() == 3 : "⑧ 反钉2：右键点击不应派发, got " + hits8.size();
                    // 反钉3（W6 修复轮 1，评审 Important#2）：press 后拖出 40px 再 release（拖拽手势，
                    //     release 落命中格邻格）→ 不派发（AstChart ⑬ 反钉3 同形态）
                    int dragDx8 = hitX8 + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin, hitX8, hitY8,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx8, 0)
                            : "⑧ 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits8.size() == 3 : "⑧ 反钉3：拖拽释放不应派发, got " + hits8.size();
                    // ⑧ tooltip 浮层钉（W13 终审 I-1；dispatchEvent 直派——W11 R4 口径，勿用
                    //    Robot）：ScreenLayer 浮层仅真窗可建（离屏无 Window 祖先 showTip 早退，
                    //    AstHeatmap ④ 同款局限），「出现/移出隐藏」观测口 = tipShowingForTest
                    //    （ScreenLayer.isShowing）；文案口径已在 ⑨ 离屏覆盖，此处兼断默认标题。
                    //    起点取正钉2 已知日格（col2/row2）——反钉3 拖拽后 hover 停在探针格，
                    //    换格 hover 才触发 showTip（仅 hover 变更时挂载，AstHeatmap 同口径）。
                    Point pTip8 = new Point(origin8.x + col2 * pitch8 + cell8 / 2,
                            origin8.y + row2 * pitch8 + cell8 / 2);
                    pin.dispatchEvent(new java.awt.event.MouseEvent(pin,
                            java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                            pTip8.x, pTip8.y, 0, false));
                    for (int i = 0; i < 25 && !pin.tipShowingForTest(); i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert pin.tipShowingForTest() : "⑧ tooltip 浮层应在 hover 格出现（ScreenLayer）";
                    assert expDate2.toString().equals(pin.tipTitleForTest())
                            : "⑧ tooltip 默认标题应为 ISO 日期, got " + pin.tipTitleForTest();
                    pin.dispatchEvent(new java.awt.event.MouseEvent(pin,
                            java.awt.event.MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, -1, -1, 0, false));
                    for (int i = 0; i < 25 && pin.tipShowingForTest(); i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert !pin.tipShowingForTest() : "⑧ 移出后 tooltip 浮层应隐藏";
                } finally {
                    if (pinFrame8 != null) {
                        AstChart.selfCheckParkCursor(robot8, pinFrame8); // 光标停左下角——防残留位注入后续真窗探针
                        pinFrame8.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev8);
                }
            }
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

    /** 像素 alpha（越界返回 0）——AA 亚像素覆盖（描边/抗锯齿边缘）检测用。 */
    private int alphaAt(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return 0;
        return (img.getRGB(x, y) >>> 24) & 0xFF;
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

    /**
     * 自检入口：确保默认主题后对样例数据执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        CalendarHeatmapData d = new CalendarHeatmapData();
        d.put(java.time.LocalDate.of(2026, 1, 5), 1d);
        new AstCalendarHeatmap(d, LinearColorScale.blueGreenRed()).selfCheck();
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
