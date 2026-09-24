package org.swelement.ui;

import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 只读甘特图（P2-B spec §3）：左侧资源行标签列 + 顶部时间轴 + 状态色块条 + 当前线 + 条悬停气泡。
 * <ul>
 *   <li><b>布局</b>：标签列宽 = 最宽行标签（fontBase 度量，上限 {@link #LABEL_MAX_W}=160px
 *       省略号）+ spaceXs 内边距；时间轴带 = caption 字高 + spaceXs；行高 {@link #ROW_H}=32
 *       （default 档）；条高 = 行高 − 2×{@link #BAR_V_INSET}（上下各留 4px）。</li>
 *   <li><b>时间轴</b>：值域 = 全部条极值 ±5% 边距（退化域 ±10%+1 扩张，AstLineChart 同式）；
 *       均分 {@link #TICK_SEGMENTS}=5 段取整点 ms；标签格式时长自适应
 *       {@link #formatTick(long, long)}（≤48h → HH:mm；≤90 天 → MM-dd；否则 yyyy-MM-dd，
 *       java.time，静态包私有暴露给自检单测）。<b>V1 简化：均分刻度非墙钟对齐刻度</b>。</li>
 *   <li><b>绘制序</b>：底（fillBlank）→ 时间轴刻度 → 行斑马（隔行 fillBase，AstTableCore
 *       斑马口径，仅绘图区）→ 行标签（textPrimary，省略号）→ 色块条（类别派生墨，条上
 *       label 省略号）→ 当前线（danger 派生墨 1px 纵贯行带区）→ 列分隔（标签列右缘 1px
 *       borderBase）。</li>
 *   <li><b>类别</b>：注册表在组件层（chart/ 零 UI 依赖裁定，P2-A 同裁定）——默认 1=primary 系、
 *       2=danger 系、3=borderBase 系，<b>默认标签为空</b>（通用组件不预置中文业务词；hover
 *       未注册显示 {@code code=N} 兜底，业务 {@link #setCategory} 注册）。派生墨参照背景取
 *       行斑马 fillBase（条有一半概率落在斑马行上，比 P2-A 的 fillBlank 参照更严——
 *       vs fillBlank 随之 ≥3:1 a fortiori，自检双断言）。条上标签墨 =
 *       {@link ElementTheme#pickTextColorForBg}（spec 原文"textPrimary ≥4.5"经实测
 *       算术不可达：textPrimary vs 3:1 派生条墨实测 4.13~4.28（浅）/2.30~2.40（暗），
 *       pickTextColorForBg 保证 ≥4.5 且浅色下多选 textPrimary 同族——设计裁定记录于组件页）。</li>
 *   <li><b>当前线</b>：{@link #setNowLine(Long)}（null 隐藏，默认隐藏——业务决定"now"语义，
 *       重放/回看友好）。</li>
 *   <li><b>hover 气泡</b>：条上悬停 → {@link AstTooltip#SHOW_DELAY_MS} 延时 → 气泡
 *       {@code 行标签 · 条标签 · 起始 ~ 结束}（区间格式自适应条时长）；移出/换条收旧。
 *       AstTimeline/AstWaferMap 静态 AnimatedPopup+balloon 先例（共享弹层，收尾须强制收起
 *       防 JVM 挂住）。</li>
 *   <li><b>V1 边界</b>：拖拽调度/缩放平移/依赖箭头 = V2（spec §1/§3 范围裁定）。</li>
 * </ul>
 */
public class AstGantt extends AstDisplayComponent {

    /** 行高（px，spec §3：32 = default 档）。 */
    private static final int ROW_H = 32;
    /** 条上下留白（px）：条高 = 行高 − 2×4 = 24（spec §3：条高 = 行高−8）。 */
    private static final int BAR_V_INSET = 4;
    /** 标签列宽上限（px，超出省略号；spec §3）。 */
    private static final int LABEL_MAX_W = 160;
    /** 时间轴均分段数 → 6 个刻度点（spec §3：~5 刻度）。 */
    private static final int TICK_SEGMENTS = 5;
    /** 时间域两端留白比例（spec §3：±5%）。 */
    private static final double DOMAIN_PAD = 0.05;
    /** 条上标签水平内边距（px，两侧各 4）。 */
    private static final int BAR_TEXT_PAD = 4;
    /** 气泡内边距：左右 12px / 上下 8px（AstTimeline/AstWaferMap 气泡同款）。 */
    private static final int BUBBLE_PAD_X = 12, BUBBLE_PAD_Y = 8;
    /** formatTick 第一档上限：48h。 */
    private static final long SPAN_H48 = 48L * 3600_000L;
    /** formatTick 第二档上限：90 天。 */
    private static final long SPAN_D90 = 90L * 24L * 3600_000L;

    /** 类别注册项：label + 业务覆盖色（null = 按默认 token 派生）。 */
    private static final class Category {
        final String label;
        final Color color;
        Category(String label, Color color) { this.label = label; this.color = color; }
    }

    private GanttData data;
    private Long nowLine;
    private final Map<Integer, Category> categories = new LinkedHashMap<Integer, Category>();

    // ---- hover 状态（气泡泡层为静态共享，AstTimeline/AstWaferMap 先例） ----
    private int hoverRow = -1, hoverBar = -1;
    private Timer hoverTimer;

    /** 共享弹层（与 AstTooltip/AstTimeline/AstWaferMap 同模式：全局单例，避免每次 hover 创建 HeavyWeight Window）。 */
    private static final AnimatedPopup ganttPopup = new AnimatedPopup();
    /** 气泡自绘面板：fillBlank 底 + borderBase 圆角边框 + fontSmall 单行文本。 */
    private static final AstAbstractComponent ganttBalloon = new AstAbstractComponent() {
        @Override protected void selfCheck() { }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            Color bg = ThemeManager.getCurrent().getFillBlank();
            Color fg = ThemeManager.getCurrent().getTextPrimary();
            assertContrast(fg, bg, "AstGantt balloon text");
            int r = ThemeManager.getCurrent().getRadiusBase() * 2; // S-6：浮层档 arc=直径语义
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, w, h, r, r);
            g2.setColor(ThemeManager.getCurrent().getBorderBase());
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, r, r);
            g2.setColor(fg);
            g2.setFont(ThemeManager.getCurrent().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(balloonText, BUBBLE_PAD_X, BUBBLE_PAD_Y + fm.getAscent());
            g2.dispose();
        }
        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(ThemeManager.getCurrent().getFontSmall());
            return new Dimension(2 * BUBBLE_PAD_X + fm.stringWidth(balloonText),
                    2 * BUBBLE_PAD_Y + fm.getHeight());
        }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }
    };
    /** 当前气泡文本。 */
    private static String balloonText = "";

    static {
        ganttPopup.getContent().setLayout(new BorderLayout());
        ganttPopup.getContent().add(ganttBalloon, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(ganttPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    public AstGantt() {
        super();
        resetCategories();
        initHover();
    }

    // ==================== 数据 / 类别 / 当前线 ====================

    /**
     * 设置甘特数据。
     *
     * @param d 行 × 条数据；null → IllegalArgumentException（消息附值裁定）
     */
    public void setGanttData(GanttData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        cancelHover();
        repaint();
    }

    public GanttData getGanttData() { return data; }

    /**
     * 注册/覆盖类别（业务数据语义色，不参与主题派生）。
     *
     * @param code  类别码（数据层纯码，&ge; 0）
     * @param label 悬停标签；null → IAE
     * @param color 条填充色；null → IAE
     */
    public void setCategory(int code, String label, Color color) {
        if (code < 0) throw new IllegalArgumentException("category code must be >= 0: " + code);
        if (label == null) throw new IllegalArgumentException("label cannot be null");
        if (color == null) throw new IllegalArgumentException("color cannot be null");
        categories.put(code, new Category(label, color));
        repaint();
    }

    /**
     * 恢复默认类别：1/2/3 色 = primary/danger/borderBase 派生墨；
     * <b>标签为空</b>（通用组件不预置业务词，Ruling-2；hover 未注册回退 code=N）。
     */
    public void resetCategories() {
        categories.clear();
        categories.put(1, new Category("", null));
        categories.put(2, new Category("", null));
        categories.put(3, new Category("", null));
        repaint();
    }

    /** 类别悬停标签：未注册码 → {@code code=N}（默认标签为空 → 亦回退 code=N）。 */
    public String categoryLabel(int code) {
        Category cat = categories.get(code);
        if (cat == null || cat.label == null || cat.label.isEmpty()) return "code=" + code;
        return cat.label;
    }

    /**
     * 类别条填充色（按当前主题解析）：默认类别 = token 派生 ≥3:1 墨（参照斑马 fillBase，
     * 自检同时断言 vs fillBlank）；业务覆盖 = 原色；未注册 = textPlaceholder 派生墨。
     */
    public Color categoryColor(int code) {
        Category cat = categories.get(code);
        Color zebra = theme().getFillBase();
        if (cat == null) return ElementTheme.ensureContrast(theme().getTextPlaceholder(), zebra, 3f);
        if (cat.color != null) return cat.color;
        Color token;
        switch (code) {
            case 1: token = theme().getPrimary(); break;
            case 2: token = theme().getDanger(); break;
            case 3: token = theme().getBorderBase(); break;
            default: return ElementTheme.ensureContrast(theme().getTextPlaceholder(), zebra, 3f);
        }
        return ElementTheme.ensureContrast(token, zebra, 3f);
    }

    /** 条上标签墨（保证 vs 条墨 ≥4.5，spec ⑸；见类注:textPrimary 直用算术不可达）。 */
    public Color barLabelInk(Color barColor) {
        return ElementTheme.pickTextColorForBg(barColor);
    }

    /** 当前线墨（danger 派生 ≥3:1，参照斑马 fillBase，自检双断言 vs fillBlank）。 */
    public Color nowInk() {
        return ElementTheme.ensureContrast(theme().getDanger(), theme().getFillBase(), 3f);
    }

    /**
     * 设置当前线时刻；null 隐藏（默认隐藏，业务决定"now"语义）。
     */
    public void setNowLine(Long ms) {
        this.nowLine = ms;
        repaint();
    }

    /** 当前线时刻；null = 隐藏。 */
    public Long getNowLine() { return nowLine; }

    // ==================== 几何（paint/命中/自检共用） ====================

    /** 时间轴带高 = caption 字高 + spaceXs（AstLineChart axisInsets 同式）。 */
    private int axisBandHeight() {
        return getFontMetrics(theme().getFontCaption()).getHeight() + theme().getSpaceXs();
    }

    /** 行带区顶 y（= 时间轴带高）。 */
    private int bandTop() { return axisBandHeight(); }

    /** 行带区底 y。数据 null → bandTop。 */
    private int bandBottom() {
        return data == null ? bandTop() : bandTop() + data.getRowCount() * ROW_H;
    }

    /**
     * 标签列宽 = max(行标签 fontBase 宽) 上限 {@link #LABEL_MAX_W}（省略号）+ spaceXs。
     * 数据 null → spaceXs。
     */
    private int labelColumnWidth(int w) {
        if (data == null) return theme().getSpaceXs();
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        int maxText = 0;
        for (int r = 0; r < data.getRowCount(); r++) {
            String s = data.getRowLabel(r);
            if (s != null) maxText = Math.max(maxText, fm.stringWidth(s));
        }
        return Math.min(LABEL_MAX_W, maxText) + theme().getSpaceXs();
    }

    /** 时间域：全部条极值 ±5% 边距（退化域 ±10%+1 扩张，AstLineChart 同式）。 */
    private double[] domain() {
        long tmin = data.getTimeMin(), tmax = data.getTimeMax();
        if (tmax - tmin < 1L) {
            tmin -= Math.abs(tmin) / 10L + 1L;
            tmax += Math.abs(tmax) / 10L + 1L;
        }
        double pad = (tmax - tmin) * DOMAIN_PAD;
        return new double[]{tmin - pad, tmax + pad};
    }

    /** 均分刻度点：domMin + i×(domMax−domMin)/{@link #TICK_SEGMENTS} 取整点 ms。 */
    private long tickMs(int i) {
        double[] dm = domain();
        return Math.round(dm[0] + (dm[1] - dm[0]) * i / (double) TICK_SEGMENTS);
    }

    /** 时间轴跨度（格式自适应判据，自检与气泡共用）。 */
    private long domainSpan() {
        double[] dm = domain();
        return Math.round(dm[1] - dm[0]);
    }

    /** ms → 像素 x 线性映射：[domMin, domMax] → [labelW, w]。 */
    private double xAt(long ms, int w, int labelW) {
        double[] dm = domain();
        if (w <= labelW) return labelW;
        return labelW + (ms - dm[0]) / (dm[1] - dm[0]) * (w - labelW);
    }

    /** 像素 x → ms 反算（hover 命中共用）。 */
    private long msAt(int x, int w, int labelW) {
        double[] dm = domain();
        if (w <= labelW) return Math.round(dm[0]);
        return Math.round(dm[0] + (x - labelW) / (double) (w - labelW) * (dm[1] - dm[0]));
    }

    /** 行 r 顶 y。 */
    private int rowTop(int r) { return bandTop() + r * ROW_H; }

    // ==================== 绘制 ====================

    @Override public Dimension getPreferredSize() { return new Dimension(480, 200); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        Graphics2D g2 = createGraphics(g);
        try {
            // 底：fillBlank（像素断言的底色基准）
            g2.setColor(theme().getFillBlank());
            g2.fillRect(0, 0, w, h);
            if (data == null || w <= 0 || h <= 0) return;
            int labelW = labelColumnWidth(w);
            int top = bandTop();
            int bottom = bandBottom();

            // 时间轴刻度（caption 字 + axisTextColor，AstChart 轴文字同款）
            g2.setFont(theme().getFontCaption());
            FontMetrics capFm = g2.getFontMetrics();
            g2.setColor(AstChart.axisTextColor(theme()));
            long span = domainSpan();
            for (int i = 0; i <= TICK_SEGMENTS; i++) {
                long t = tickMs(i);
                String label = formatTick(t, span);
                int lw = capFm.stringWidth(label);
                int dx = (int) Math.round(xAt(t, w, labelW)) - lw / 2;
                dx = Math.max(1, Math.min(dx, w - lw - 1));
                g2.drawString(label, dx, capFm.getAscent());
            }

            // 行斑马：隔行 fillBase，仅绘图区 [labelW, w]（AstTableCore 斑马口径）
            g2.setColor(theme().getFillBase());
            for (int r = 1; r < data.getRowCount(); r += 2) {
                g2.fillRect(labelW, rowTop(r), w - labelW, ROW_H);
            }

            // 行标签：textPrimary，省略号（列宽内），行内垂直居中
            g2.setFont(theme().getFontBase());
            FontMetrics baseFm = g2.getFontMetrics();
            g2.setColor(theme().getTextPrimary());
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstGantt row label");
            int maxTextW = labelW - theme().getSpaceXs();
            for (int r = 0; r < data.getRowCount(); r++) {
                String s = data.getRowLabel(r);
                if (s == null || s.isEmpty()) continue;
                int baseline = rowTop(r) + (ROW_H - baseFm.getHeight()) / 2 + baseFm.getAscent();
                g2.drawString(ellipsize(baseFm, s, maxTextW), theme().getSpaceXs() / 2 + 2, baseline);
            }

            // 色块条：类别派生墨；条上 label 省略号（裁剪到条内）
            for (int r = 0; r < data.getRowCount(); r++) {
                for (int b = 0; b < data.getBarCount(r); b++) {
                    GanttBar bar = data.getBar(r, b);
                    Color ink = categoryColor(bar.getCategory());
                    int x1 = (int) Math.round(xAt(bar.getStartMs(), w, labelW));
                    int x2 = (int) Math.round(xAt(bar.getEndMs(), w, labelW));
                    int bw = Math.max(1, x2 - x1);
                    int by = rowTop(r) + BAR_V_INSET;
                    int bh = ROW_H - 2 * BAR_V_INSET;
                    g2.setColor(ink);
                    g2.fillRect(x1, by, bw, bh);
                    String label = bar.getLabel();
                    if (label != null && !label.isEmpty() && bw > 2 * BAR_TEXT_PAD + 4) {
                        Graphics2D g3 = (Graphics2D) g2.create();
                        try {
                            g3.clip(new Rectangle2D.Double(x1, by, bw, bh));
                            g3.setFont(theme().getFontSmall());
                            FontMetrics sfm = g3.getFontMetrics();
                            Color textInk = barLabelInk(ink);
                            g3.setColor(textInk);
                            String shown = ellipsize(sfm, label, bw - 2 * BAR_TEXT_PAD);
                            int ty = by + (bh - sfm.getHeight()) / 2 + sfm.getAscent();
                            g3.drawString(shown, x1 + BAR_TEXT_PAD, ty);
                        } finally {
                            g3.dispose();
                        }
                    }
                }
            }

            // 当前线：danger 派生墨 1px 纵贯行带区（null 隐藏）。
            // fillRect 而非 drawLine：AA 下 1f 描边落整坐标会跨像素边界各 50%（实测 48%
            // 覆盖致像素断言失败）；fillRect 整数界 = 精确 1px 列（条/斑马同口径）
            if (nowLine != null) {
                int nx = (int) Math.round(xAt(nowLine.longValue(), w, labelW));
                g2.setColor(nowInk());
                g2.fillRect(nx, top, 1, bottom - top);
            }

            // 列分隔：标签列右缘 1px borderBase（压轴绘制；同上 fillRect 保证精确 1px）
            g2.setColor(theme().getBorderBase());
            g2.fillRect(labelW, 0, 1, bottom);
        } finally {
            g2.dispose();
        }
    }

    /** 省略号截断（AstAlert/AstHeatmap 同式：… U+2026）。 */
    private static String ellipsize(FontMetrics fm, String s, int maxW) {
        if (s == null || fm.stringWidth(s) <= maxW) return s;
        String ell = "\u2026";
        String t = s;
        while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + ell;
    }

    // ==================== 时间轴格式（时长自适应，静态包私有供自检单测） ====================

    /**
     * 刻度/区间格式（时长自适应，spec §3）：span ≤ 48h → {@code HH:mm}；
     * ≤ 90 天 → {@code MM-dd}；否则 {@code yyyy-MM-dd}（java.time，系统默认时区）。
     *
     * @param ms     时刻（epoch ms）
     * @param spanMs 判据跨度（时间轴用整轴跨度，气泡用条时长）
     */
    static String formatTick(long ms, long spanMs) {
        java.time.Instant ins = java.time.Instant.ofEpochMilli(ms);
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        if (spanMs <= SPAN_H48) {
            return java.time.format.DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(ins);
        }
        if (spanMs <= SPAN_D90) {
            return java.time.format.DateTimeFormatter.ofPattern("MM-dd").withZone(zone).format(ins);
        }
        return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone).format(ins);
    }

    // ==================== hover 气泡 ====================

    private void initHover() {
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                cancelHover();
                repaint();
            }
        });
    }

    private void onMoved(MouseEvent e) {
        if (data == null) return;
        int[] rb = barAt(e.getX(), e.getY());
        int r = rb != null ? rb[0] : -1, b = rb != null ? rb[1] : -1;
        if (r == hoverRow && b == hoverBar) return; // 同一条不重臂（避免微小抖动反复闪烁）
        cancelHover();
        if (r < 0) return;
        hoverRow = r;
        hoverBar = b;
        Timer tm = new Timer(AstTooltip.SHOW_DELAY_MS, null);
        tm.setRepeats(false);
        tm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) { showBalloon(); }
        });
        hoverTimer = tm;
        tm.start();
    }

    /** 命中条反算：行 y → 行号；x 反算 ms ∈ [start,end]。命中行内第一条（最左）。 */
    private int[] barAt(int x, int y) {
        if (data == null) return null;
        int top = bandTop();
        if (y < top || y >= top + data.getRowCount() * ROW_H) return null;
        int r = (y - top) / ROW_H;
        int w = getWidth();
        long ms = msAt(x, w, labelColumnWidth(w));
        for (int b = 0; b < data.getBarCount(r); b++) {
            GanttBar bar = data.getBar(r, b);
            if (ms >= bar.getStartMs() && ms <= bar.getEndMs()) return new int[]{r, b};
        }
        return null;
    }

    /** 显示气泡：优先条下方 4px（spaceXs），纵向放不下则放条上方（AstTimeline 先例）。 */
    private void showBalloon() {
        if (!isShowing() || data == null || hoverRow < 0 || hoverBar < 0) return;
        GanttBar bar = data.getBar(hoverRow, hoverBar);
        String rowLabel = data.getRowLabel(hoverRow);
        if (rowLabel == null || rowLabel.isEmpty()) rowLabel = "row " + hoverRow;
        String barLabel = bar.getLabel();
        if (barLabel == null || barLabel.isEmpty()) barLabel = categoryLabel(bar.getCategory());
        long dur = bar.getEndMs() - bar.getStartMs();
        balloonText = rowLabel + " \u00b7 " + barLabel + " \u00b7 "
                + formatTick(bar.getStartMs(), dur) + " ~ " + formatTick(bar.getEndMs(), dur);
        ganttBalloon.setSize(ganttBalloon.getPreferredSize());
        int bubbleTotal = ganttBalloon.getHeight() + 2 * AnimatedPopup.shadowPad();
        int w = getWidth();
        int labelW = labelColumnWidth(w);
        int bx = Math.max(0, Math.min((int) Math.round(xAt(bar.getStartMs(), w, labelW)),
                w - ganttBalloon.getWidth()));
        int by = rowTop(hoverRow) + ROW_H + theme().getSpaceXs();
        if (by + bubbleTotal > getHeight()) {
            by = rowTop(hoverRow) - bubbleTotal - theme().getSpaceXs();
        }
        ganttPopup.show(this, bx, by);
    }

    /** 取消待触发的气泡定时器并收起已显示的气泡。 */
    private void cancelHover() {
        if (hoverTimer != null) { hoverTimer.stop(); hoverTimer = null; }
        if (ganttPopup.getParent() != null) ganttPopup.setVisible(false);
        hoverRow = -1;
        hoverBar = -1;
    }

    /**
     * 当前是否有条悬停气泡在显示（挂载于层级且指向有效条；自检用）。
     */
    public boolean isBarHover() {
        return hoverRow >= 0 && hoverBar >= 0 && ganttPopup.getParent() != null;
    }

    // ==================== 自检 ====================

    /** 像素采样比对：各通道差 ≤ tol。 */
    private static boolean pixelClose(int rgb, Color expected, int tol) {
        return Math.abs(((rgb >> 16) & 0xFF) - expected.getRed()) <= tol
                && Math.abs(((rgb >> 8) & 0xFF) - expected.getGreen()) <= tol
                && Math.abs((rgb & 0xFF) - expected.getBlue()) <= tol;
    }

    /** 离屏渲染整组件。 */
    private java.awt.image.BufferedImage render() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                getWidth(), getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { paint(gg); } finally { gg.dispose(); }
        return img;
    }

    @Override
    protected void selfCheck() {
        // ---- 契约：null 数据 / null 类别字段 → IAE；当前线默认隐藏 ----
        AstGantt g0 = new AstGantt();
        boolean threw = false;
        try { g0.setGanttData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null data must throw IAE"; threw = false;
        try { g0.setCategory(5, null, Color.RED); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null label must throw IAE"; threw = false;
        try { g0.setCategory(5, "X", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null color must throw IAE"; threw = false;
        try { g0.setCategory(-1, "X", Color.RED); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("-1"); }
        assert threw : "负类别码应抛 IAE 附值";
        assert g0.getNowLine() == null : "当前线默认 null（隐藏）";
        g0.setNowLine(100L);
        assert Long.valueOf(100L).equals(g0.getNowLine()) : "setNowLine 生效";
        g0.setNowLine(null);
        assert g0.getNowLine() == null : "setNowLine(null) 隐藏";

        // ---- 类别注册表（组件层裁定）：默认标签 EMPTY（Ruling-2）→ code=N 兜底 + 覆盖 + reset ----
        AstGantt g1 = new AstGantt();
        assert "code=1".equals(g1.categoryLabel(1)) && "code=2".equals(g1.categoryLabel(2))
                && "code=3".equals(g1.categoryLabel(3)) : "默认类别标签为空 → code=N 兜底（Ruling-2）";
        assert "code=7".equals(g1.categoryLabel(7)) : "未注册码 label = code=N";
        g1.setCategory(2, "停机", new Color(0x123456));
        assert "停机".equals(g1.categoryLabel(2)) && g1.categoryColor(2).getRGB() == 0xFF123456
                : "业务覆盖色原样返回";
        g1.resetCategories();
        assert "code=2".equals(g1.categoryLabel(2)) : "resetCategories 恢复默认（标签空 → code=N）";

        // ---- ⑹ formatTick 三档单测（不依赖像素；spec Step3 ⑹） ----
        final long H = 3600_000L, D = 24L * H;
        final long BASE = 1_735_689_600_000L; // 固定 epoch 常量（2025-01-01T00:00Z；结构断言与时区无关）
        String f1 = formatTick(BASE + H, 2 * H); // 2h span → HH:mm
        assert f1.length() == 5 && f1.contains(":") : "2h 档应为 HH:mm（含 ':'）, got=" + f1;
        String f2 = formatTick(BASE + 15 * D, 30 * D); // 30 天 span → MM-dd
        assert f2.length() == 5 && f2.contains("-") && Character.isDigit(f2.charAt(0))
                && f2.charAt(2) == '-' : "30d 档应为 MM-dd（含 '-' 且 5 字符段）, got=" + f2;
        String f3 = formatTick(BASE + 200 * D, 400 * D); // 400 天 → yyyy-MM-dd
        assert f3.length() == 10 && f3.contains("-") && Character.isDigit(f3.charAt(0))
                && Character.isDigit(f3.charAt(1)) && Character.isDigit(f3.charAt(2))
                && Character.isDigit(f3.charAt(3)) : "400d 档应为 yyyy-MM-dd（年份 4 位）, got=" + f3;

        // ---- P2-B：甘特图像素断言（两行三条夹具，epoch ms 用常量：BASE、BASE+2h、BASE+6h…） ----
        java.util.List<GanttBar> rowA = new java.util.ArrayList<GanttBar>();
        rowA.add(new GanttBar(BASE, BASE + 2 * H, "备料", 1));
        rowA.add(new GanttBar(BASE + 2 * H, BASE + 6 * H, "加工", 2));
        java.util.List<GanttBar> rowB = new java.util.ArrayList<GanttBar>();
        rowB.add(new GanttBar(BASE + H, BASE + 5 * H, "检验", 3));
        java.util.List<java.util.List<GanttBar>> rows =
                new java.util.ArrayList<java.util.List<GanttBar>>();
        rows.add(rowA);
        rows.add(rowB);
        GanttData fix = new GanttData(java.util.Arrays.asList("M1", "M2"), rows);
        final AstGantt g = new AstGantt();
        g.setGanttData(fix);
        final int W = 520, HT = 140;
        g.setSize(W, HT);
        final int labelW = g.labelColumnWidth(W);
        final int top = g.bandTop();
        final int bottom = g.bandBottom();
        assert bottom > top : "行带区应有效";
        // 期望 x（±5% 边距后的线性映射，⑴ 判据）
        final int expS1 = (int) Math.round(g.xAt(BASE, W, labelW));
        final int expE1 = (int) Math.round(g.xAt(BASE + 2 * H, W, labelW));
        final int expE2 = (int) Math.round(g.xAt(BASE + 6 * H, W, labelW));
        final int expS3 = (int) Math.round(g.xAt(BASE + H, W, labelW));
        final int expE3 = (int) Math.round(g.xAt(BASE + 5 * H, W, labelW));
        final int rowCY0 = top + ROW_H / 2, rowCY1 = top + ROW_H + ROW_H / 2;
        final Color cat1 = g.categoryColor(1), cat2 = g.categoryColor(2), cat3 = g.categoryColor(3);
        final Color fb = theme().getFillBlank(), fbase = theme().getFillBase();

        java.awt.image.BufferedImage img = g.render();

        // ⑴ 条 x 映射：条起点/终点像素 ±2px 与 (start−domMin)/(domMax−domMin) 线性映射一致
        int left1 = -1, right1 = -1, right2 = -1, left3 = -1, right3 = -1;
        for (int x = 1; x < W; x++) {
            int p0 = img.getRGB(x, rowCY0), p1 = img.getRGB(x, rowCY1);
            if (pixelClose(p0, cat1, 10)) { if (left1 < 0) left1 = x; right1 = x; }
            if (pixelClose(p0, cat2, 10)) right2 = x;
            if (pixelClose(p1, cat3, 10)) { if (left3 < 0) left3 = x; right3 = x; }
        }
        assert left1 > 0 && Math.abs(left1 - expS1) <= 2
                : "条1 起点应在线性映射 ±2px, left=" + left1 + " exp=" + expS1;
        assert Math.abs(right1 - expE1) <= 2
                : "条1 终点应在线性映射 ±2px, right=" + right1 + " exp=" + expE1;
        assert right2 > 0 && Math.abs(right2 - expE2) <= 2
                : "条2 终点应在线性映射 ±2px, right=" + right2 + " exp=" + expE2;
        assert left3 > 0 && Math.abs(left3 - expS3) <= 2
                : "条3 起点应在线性映射 ±2px, left=" + left3 + " exp=" + expS3;
        assert right3 > 0 && Math.abs(right3 - expE3) <= 2
                : "条3 终点应在线性映射 ±2px, right=" + right3 + " exp=" + expE3;
        // 条内纯色抽样（左缘 +2px，字前）：条1 = 类别1 墨
        assert pixelClose(img.getRGB(left1 + 2, rowCY0), cat1, 10) : "条1 内部应为类别1 墨";

        // ⑵ 标签列墨迹（行标签文本）与列右缘分隔线
        int labelInk = 0;
        for (int x = 1; x < labelW - 1; x++)
            for (int y = top; y < bottom; y++) {
                int p = img.getRGB(x, y);
                if (Math.abs(((p >> 16) & 0xFF) - fb.getRed()) > 40
                        || Math.abs(((p >> 8) & 0xFF) - fb.getGreen()) > 40
                        || Math.abs((p & 0xFF) - fb.getBlue()) > 40) labelInk++;
            }
        assert labelInk > 30 : "标签列应有行标签文本墨迹, labelInk=" + labelInk;
        assert pixelClose(img.getRGB(labelW, rowCY1), theme().getBorderBase(), 10)
                : "标签列右缘应有 1px borderBase 分隔线, px=" + Integer.toHexString(img.getRGB(labelW, rowCY1));

        // ⑶ 当前线：setNowLine(中点) → 纵贯墨迹；置 null → 消失
        final long mid = BASE + 3 * H;
        g.setNowLine(Long.valueOf(mid));
        java.awt.image.BufferedImage nimg = g.render();
        final int nx = (int) Math.round(g.xAt(mid, W, labelW));
        assert nx > labelW && nx < W : "当前线 x 应在绘图区内";
        assert pixelClose(nimg.getRGB(nx, top + 1), g.nowInk(), 12)
                : "当前线顶应有 danger 派生墨, px=" + Integer.toHexString(nimg.getRGB(nx, top + 1));
        assert pixelClose(nimg.getRGB(nx, bottom - 1), g.nowInk(), 12)
                : "当前线底应纵贯行带区, px=" + Integer.toHexString(nimg.getRGB(nx, bottom - 1));
        g.setNowLine(null);
        java.awt.image.BufferedImage cimg = g.render();
        assert pixelClose(cimg.getRGB(nx, top + 1), fb, 10)
                : "当前线置 null 后应消失（底色）, px=" + Integer.toHexString(cimg.getRGB(nx, top + 1));

        // ⑸ 类别色 vs fillBlank ≥3:1（spec 口径）且 vs 斑马 fillBase ≥3:1（条落斑马行参照）；
        //    条上 label ≥4.5（pickTextColorForBg 保证，双主题）
        for (int c = 1; c <= 3; c++) {
            Color ink = g.categoryColor(c);
            assertContrast(ink, fb, "gantt cat" + c + " vs fillBlank", 3f);
            assertContrast(ink, fbase, "gantt cat" + c + " vs fillBase(zebra)", 3f);
            assertContrast(g.barLabelInk(ink), ink, "gantt cat" + c + " bar label", 4.5f);
        }
        assertContrast(g.nowInk(), fb, "gantt now line vs fillBlank", 3f);
        assertContrast(g.nowInk(), fbase, "gantt now line vs fillBase", 3f);
        assertContrast(theme().getTextPrimary(), fb, "gantt row label vs fillBlank");

        // 暗色主题：派生墨随主题重解析 + 双主题对比度（AstWaferMap ⑹ 同款镜像）
        String savedTheme = theme().getName();
        final Throwable[] darkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                AstGantt dg = new AstGantt();
                dg.setGanttData(fix);
                dg.setSize(W, HT);
                Color dfb = theme().getFillBlank(), dfbase = theme().getFillBase();
                for (int c = 1; c <= 3; c++) {
                    Color ink = dg.categoryColor(c);
                    assertContrast(ink, dfb, "gantt cat" + c + " (dark) vs fillBlank", 3f);
                    assertContrast(ink, dfbase, "gantt cat" + c + " (dark) vs fillBase", 3f);
                    assertContrast(dg.barLabelInk(ink), ink, "gantt cat" + c + " bar label (dark)", 4.5f);
                }
                assertContrast(dg.nowInk(), dfb, "gantt now line (dark) vs fillBlank", 3f);
                // 暗色条1 墨迹重抽样（左缘 +2px，行0 中心）
                java.awt.image.BufferedImage dimg = dg.render();
                int dlw = dg.labelColumnWidth(W);
                int dsx = (int) Math.round(dg.xAt(BASE, W, dlw)) + 2;
                int dcy = dg.bandTop() + ROW_H / 2;
                assert pixelClose(dimg.getRGB(dsx, dcy), dg.categoryColor(1), 10)
                        : "暗色条1 类别1 墨迹在位, px=" + Integer.toHexString(dimg.getRGB(dsx, dcy));
            } catch (Throwable t) { darkErr[0] = t; }
        }}); } catch (Throwable t) { darkErr[0] = t; }
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (darkErr[0] != null) throw new RuntimeException(darkErr[0]);
        assert savedTheme.equals(theme().getName()) : "dark 分支后主题现场应恢复";

        // ---- ⑷ hover：合成 mouseMoved 于条 1 中心 → 有界轮询气泡挂载 → 文本含行标签与条标签
        //      与时间区间；移出 → 收起；收尾强制收起弹层（Timeline/P2-A 同款镜像，防 JVM 挂住） ----
        final String expRange1 = formatTick(BASE, 2 * H) + " ~ " + formatTick(BASE + 2 * H, 2 * H);
        final int bar1cx = (expS1 + expE1) / 2;
        final Throwable[] errPop = {null};
        final javax.swing.JFrame[] popFrame = {null};
        final AstGantt[] hgRef = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    popFrame[0] = new javax.swing.JFrame("Gantt balloon SC");
                    popFrame[0].getContentPane().setLayout(null);
                    popFrame[0].setSize(W + 60, HT + 60);
                    AstGantt hg = new AstGantt();
                    hg.setGanttData(fix);
                    hg.setBounds(30, 30, W, HT);
                    popFrame[0].getContentPane().add(hg);
                    popFrame[0].setVisible(true);
                    hgRef[0] = hg;
                    // hover 条 1（行 0 中心 × 条 1 水平中点）
                    hg.dispatchEvent(new MouseEvent(hg, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, bar1cx, top + ROW_H / 2, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            // 覆盖 300ms 延迟 + 弹层挂载：有界轮询（25ms 步进，15s 上限）+ 每 ~800ms 周期重发
            // 同一 hover 事件重臂定时器（Timeline 稳定后口径）——禁固定 sleep
            long mountDeadline = System.currentTimeMillis() + 15000;
            long lastDispatch = System.currentTimeMillis();
            boolean interrupted = false;
            while (!(hgRef[0] != null && hgRef[0].isBarHover())
                    && System.currentTimeMillis() < mountDeadline) {
                try { Thread.sleep(25); } catch (InterruptedException e) { interrupted = true; break; }
                if (System.currentTimeMillis() - lastDispatch >= 800) {
                    lastDispatch = System.currentTimeMillis();
                    final AstGantt src = hgRef[0];
                    javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        src.dispatchEvent(new MouseEvent(src, MouseEvent.MOUSE_MOVED,
                                System.currentTimeMillis(), 0, bar1cx, top + ROW_H / 2, 0, false));
                    }});
                }
            }
            assert !interrupted : "mount poll interrupted";
            assert hgRef[0] != null && hgRef[0].isBarHover()
                    : "悬浮条 1 后气泡应已挂载显示（isBarHover）";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert ganttPopup.getParent() != null : "气泡弹层应挂载于层级";
                    assert balloonText.contains("M1") : "气泡应含行标签, got: " + balloonText;
                    assert balloonText.contains("备料") : "气泡应含条标签, got: " + balloonText;
                    assert balloonText.contains(expRange1)
                            : "气泡应含自适应时间区间 " + expRange1 + ", got: " + balloonText;
                    // 换条 → 条 3（行 1）：旧收新挂（文本换条）
                    int bar3cx = (expS3 + expE3) / 2;
                    hgRef[0].dispatchEvent(new MouseEvent(hgRef[0], MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, bar3cx, top + ROW_H + ROW_H / 2, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            // 换条后新气泡挂载等待：有界轮询（25ms 步进/15s 上限；审查 M1——去固定 sleep）。
            // 换条事件已在 EDT 派发成功并重臂 300ms 定时器，重发同条事件不会重臂（同条
            // 早退守卫），故此处仅轮询不重派发；showBalloon 先置文本后挂载（同一 EDT runnable），
            // isBarHover 为真时 balloonText 必已是新条文本。
            final String expRange3 = formatTick(BASE + H, 4 * H) + " ~ " + formatTick(BASE + 5 * H, 4 * H);
            long remountDeadline = System.currentTimeMillis() + 15000;
            while (!(hgRef[0].isBarHover() && balloonText.contains("检验"))
                    && System.currentTimeMillis() < remountDeadline) {
                Thread.sleep(25);
            }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert hgRef[0].isBarHover() : "换条后气泡应重新挂载";
                    assert balloonText.contains("M2") && balloonText.contains("检验")
                            && balloonText.contains(expRange3)
                            : "换条气泡应为 M2 · 检验 · 区间, got: " + balloonText;
                } catch (Throwable t) { errPop[0] = t; }
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // 移出（组件左上角标签列空白）→ 气泡收起。cancelHover 在 dispatchEvent 内
                    // 同步完成（Timer.stop + 弹层 setVisible(false) 均同步），派发返回即可直接
                    // 断言——审查 M1：免固定 sleep，亦无需轮询（收起路径无异步环节）
                    hgRef[0].dispatchEvent(new MouseEvent(hgRef[0], MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, 4, 4, 0, false));
                    assert !hgRef[0].isBarHover() : "移出后 isBarHover 应为 false";
                    assert ganttPopup.getParent() == null : "移出后气泡应已收起";
                } catch (Throwable t) { errPop[0] = t; } finally {
                    // 收尾：强制收起共享弹层（停掉动画 Timer），否则自检 JVM 无法退出（Timeline 同款教训）
                    ganttPopup.setVisible(false);
                    assert ganttPopup.getParent() == null : "共享气泡弹层自检后必须脱离层级";
                    if (popFrame[0] != null) popFrame[0].dispose();
                }
            }});
        } catch (Throwable t) { errPop[0] = t; }
        if (errPop[0] != null) throw new RuntimeException(errPop[0]);

        System.out.println("AstGantt self-check OK");
    }

    public static void main(String[] args) {
        new AstGantt().selfCheck();
    }
}
