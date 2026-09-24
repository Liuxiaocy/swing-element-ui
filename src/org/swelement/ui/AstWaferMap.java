package org.swelement.ui;

import org.swelement.chart.WaferMapData;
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
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 晶圆图（P2-A spec §3）：矩形 die 网格内接于圆形晶圆轮廓的硅片厂身份组件。
 * <ul>
 *   <li><b>几何</b>：min(w,h) − 2×margin（spaceElement）为直径，圆心居中；die 节距 = 直径/cols、
 *       直径/rows（含共享间隙 {@link #DIE_GAP}=1px）；<b>die 有效性判据 = die 中心落在圆内</b>
 *       （行业惯例），圆外不画（die 墨迹裁剪到晶圆 Area 内）。</li>
 *   <li><b>绘制序</b>：底（fillBlank）→ die 填充（类别色/未注册兜底灰；NONE 不画）→ die 网格线
 *       （borderBase 1px，仅 die 区内）→ 晶圆圆环（borderBase 系派生墨 1.5px，压在 die 之上）
 *       → notch 缺口（NOTCH：轮廓上 V 形底色楔形遮断圆环；FLAT：弦切平底）。</li>
 *   <li><b>类别</b>：注册表在组件层（chart/ 零 UI 依赖裁定）——默认 1=PASS（success 系）、
 *       2=FAIL（danger 系）、3=EDGE（borderBase 系）；默认色按主题 token 经
 *       {@link ElementTheme#ensureContrast} 派生非文本 3:1 墨（浅色原 token 对 fillBlank 仅
 *       2.25/2.90/约1.2:1，与 P1-D① 参考线派生墨同口径）；业务可用
 *       {@link #setCategory} 覆盖（业务数据语义色不做断言）。</li>
 *   <li><b>hover 气泡</b>：die 上悬停 → {@link AstTooltip#SHOW_DELAY_MS} 延时 → 气泡
 *       {@code die (r,c) · label}（未注册码显示 {@code code=N}）；移出/换 die 收旧。
 *       AstTimeline 静态 AnimatedPopup+balloon 先例（共享弹层，收尾须强制收起防 JVM 挂住）。</li>
 *   <li><b>V1 边界</b>：双 map 叠加比对模式、连续值 ColorScale、die 点击选中 = V2（spec §3）。</li>
 * </ul>
 */
public class AstWaferMap extends AstDisplayComponent {

    /** die 间隙（px，共享——相邻 die 间共 1px 露底，AstHeatmap CELL_GAP 同款）。 */
    private static final int DIE_GAP = 1;
    /** 晶圆圆环描边宽（px，spec §3：1.5px）。 */
    private static final float RING_STROKE = 1.5f;
    /** NOTCH V 形楔：顶点切入圆内的深度（px）。 */
    private static final int NOTCH_DEPTH = 16;
    /** NOTCH V 形楔：底边半宽（px）。 */
    private static final int NOTCH_HALF = 10;
    /** NOTCH V 形楔：底边超出圆周的外扩（px，保证完全遮断圆环）。 */
    private static final int NOTCH_OUTSET = 6;
    /** FLAT 弦切：弦到圆心的距离 = 半径 × 此比例。 */
    private static final float FLAT_CHORD_RATIO = 0.85f;
    /** 气泡内边距：左右 12px / 上下 8px（AstTimeline 气泡同款）。 */
    private static final int BUBBLE_PAD_X = 12, BUBBLE_PAD_Y = 8;

    /** 缺口类型：无 / V 形 notch / 平边 flat。 */
    public enum NotchType { NONE, NOTCH, FLAT }

    /** 缺口方位：北 / 南（默认）/ 东 / 西。 */
    public enum Orientation { N, S, E, W }

    /** 类别注册项：label + 业务覆盖色（null = 按默认 token 派生）。 */
    private static final class Category {
        final String label;
        final Color color;
        Category(String label, Color color) { this.label = label; this.color = color; }
    }

    private WaferMapData data;
    private NotchType notchType = NotchType.NOTCH;
    private Orientation notchOrientation = Orientation.S;
    private final Map<Integer, Category> categories = new LinkedHashMap<Integer, Category>();

    // ---- hover 状态（气泡泡层为静态共享，AstTimeline 先例） ----
    private int hoverRow = -1, hoverCol = -1;
    private Timer hoverTimer;

    /** 共享弹层（与 AstTooltip/AstTimeline 同模式：全局单例，避免每次 hover 创建 HeavyWeight Window）。 */
    private static final AnimatedPopup waferPopup = new AnimatedPopup();
    /** 气泡自绘面板：fillBlank 底 + borderBase 圆角边框 + fontSmall 单行文本。 */
    private static final AstAbstractComponent waferBalloon = new AstAbstractComponent() {
        @Override protected void selfCheck() { }
        @Override public boolean isOptimizedDrawingEnabled() { return false; }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int w = getWidth(), h = getHeight();
            Color bg = ThemeManager.getCurrent().getFillBlank();
            Color fg = ThemeManager.getCurrent().getTextPrimary();
            assertContrast(fg, bg, "AstWaferMap balloon text");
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
        waferPopup.getContent().setLayout(new BorderLayout());
        waferPopup.getContent().add(waferBalloon, BorderLayout.CENTER);
        AnimatedPopup.registerGlobal(waferPopup, AnimatedPopup.PopupLayer.TOOL);
    }

    public AstWaferMap() {
        super();
        resetCategories();
        initHover();
    }

    // ==================== 数据与类别 ====================

    /**
     * 设置晶圆数据。
     *
     * @param data die 码矩阵；null → IllegalArgumentException
     */
    public void setWaferData(WaferMapData data) {
        if (data == null) throw new IllegalArgumentException("data cannot be null");
        this.data = data;
        cancelHover();
        repaint();
    }

    public WaferMapData getWaferData() { return data; }

    /**
     * 注册/覆盖类别（业务数据语义色，不参与主题派生）。
     *
     * @param code  类别码，&ge; 0（-1 为 NONE 保留码，不可注册）
     * @param label 悬停标签；null → IAE
     * @param color die 填充色；null → IAE
     */
    public void setCategory(int code, String label, Color color) {
        if (code < 0) throw new IllegalArgumentException("category code must be >= 0: " + code);
        if (label == null) throw new IllegalArgumentException("label cannot be null");
        if (color == null) throw new IllegalArgumentException("color cannot be null");
        categories.put(code, new Category(label, color));
        repaint();
    }

    /** 恢复默认类别：1=PASS、2=FAIL、3=EDGE（色按主题 token 派生）。 */
    public void resetCategories() {
        categories.clear();
        categories.put(1, new Category("PASS", null));
        categories.put(2, new Category("FAIL", null));
        categories.put(3, new Category("EDGE", null));
        repaint();
    }

    /**
     * 类别悬停标签。未注册码 → {@code code=N}。
     */
    public String categoryLabel(int code) {
        Category cat = categories.get(code);
        return cat != null ? cat.label : "code=" + code;
    }

    /**
     * 类别填充色（按当前主题解析：默认类别 = token 派生 3:1 墨；业务覆盖 = 原色；
     * 未注册 = 兜底灰派生墨）。
     */
    public Color categoryColor(int code) {
        Category cat = categories.get(code);
        Color fb = theme().getFillBlank();
        if (cat == null) return ElementTheme.ensureContrast(theme().getTextPlaceholder(), fb, 3f);
        if (cat.color != null) return cat.color;
        Color token;
        switch (code) {
            case 1: token = theme().getSuccess(); break;
            case 2: token = theme().getDanger(); break;
            case 3: token = theme().getBorderBase(); break;
            default: return ElementTheme.ensureContrast(theme().getTextPlaceholder(), fb, 3f);
        }
        return ElementTheme.ensureContrast(token, fb, 3f);
    }

    /** 未注册码兜底灰（textPlaceholder 派生 ≥3:1 vs fillBlank）。 */
    private Color fallbackInk() {
        return ElementTheme.ensureContrast(theme().getTextPlaceholder(), theme().getFillBlank(), 3f);
    }

    /** 晶圆圆环墨色（borderBase 派生非文本 3:1，P1-D① 参考线派生墨同口径）。 */
    private Color ringInk() {
        return ElementTheme.ensureContrast(theme().getBorderBase(), theme().getFillBlank(), 3f);
    }

    // ==================== notch ====================

    /**
     * 设置缺口。
     *
     * @param type 缺口类型；null → IAE
     * @param o    方位；null → IAE
     */
    public void setNotch(NotchType type, Orientation o) {
        if (type == null) throw new IllegalArgumentException("notch type cannot be null");
        if (o == null) throw new IllegalArgumentException("notch orientation cannot be null");
        this.notchType = type;
        this.notchOrientation = o;
        repaint();
    }

    public NotchType getNotchType() { return notchType; }

    public Orientation getNotchOrientation() { return notchOrientation; }

    // ==================== 几何 ====================

    /** 方位方向向量（单位）：N(0,-1) S(0,1) E(1,0) W(-1,0)。 */
    private double[] dirVector(Orientation o) {
        switch (o) {
            case N: return new double[]{0, -1};
            case E: return new double[]{1, 0};
            case W: return new double[]{-1, 0};
            default: return new double[]{0, 1};
        }
    }

    /** die (r,c) 中心 x（节距几何，paint/命中共用）。 */
    private double dieCenterX(double gridX, double dieW, int c) { return gridX + (c + 0.5) * dieW; }

    /** die (r,c) 中心 y。 */
    private double dieCenterY(double gridY, double dieH, int r) { return gridY + (r + 0.5) * dieH; }

    /** FLAT 弦到圆心的有向距离（非 FLAT 无意义）。 */
    private double chordDist(double radius) { return FLAT_CHORD_RATIO * radius; }

    /** die (r,c) 是否绘制：中心在圆内且（FLAT 时）不在弦切侧；NONE 由调用方判。 */
    private boolean dieInWafer(double dx, double dy, double radius) {
        if (dx * dx + dy * dy > radius * radius) return false;
        if (notchType == NotchType.FLAT) {
            double[] dir = dirVector(notchOrientation);
            return dx * dir[0] + dy * dir[1] <= chordDist(radius);
        }
        return true;
    }

    /** 晶圆 Area（圆 ∩ FLAT 半平面），die 墨迹与圆环共用。 */
    private Area waferArea(double cx, double cy, double radius) {
        Area a = new Area(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
        if (notchType == NotchType.FLAT) {
            double[] dir = dirVector(notchOrientation);
            double cd = chordDist(radius);
            Rectangle2D.Double cut = new Rectangle2D.Double();
            if (notchOrientation == Orientation.S) {
                cut.setRect(cx - radius - 2, cy + cd, radius * 2 + 4, radius - cd + 2);
            } else if (notchOrientation == Orientation.N) {
                cut.setRect(cx - radius - 2, cy - radius - 2, radius * 2 + 4, radius - cd + 2);
            } else if (notchOrientation == Orientation.E) {
                cut.setRect(cx + cd, cy - radius - 2, radius - cd + 2, radius * 2 + 4);
            } else {
                cut.setRect(cx - radius - 2, cy - radius - 2, radius - cd + 2, radius * 2 + 4);
            }
            a.subtract(new Area(cut));
        }
        return a;
    }

    // ==================== 绘制 ====================

    @Override public Dimension getPreferredSize() { return new Dimension(320, 320); }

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
            int margin = theme().getSpaceElement();
            double d = Math.min(w, h) - 2.0 * margin;
            if (d <= 0) return;
            double cx = w / 2.0, cy = h / 2.0, radius = d / 2.0;
            double dieW = d / data.getCols(), dieH = d / data.getRows();
            double gridX = cx - d / 2.0, gridY = cy - d / 2.0;

            Area wafer = waferArea(cx, cy, radius);
            // die 填充 + 网格线：墨迹裁剪到晶圆内（圆外不画）
            g2.setClip(wafer);
            for (int r = 0; r < data.getRows(); r++) {
                for (int c = 0; c < data.getCols(); c++) {
                    int code = data.getCode(r, c);
                    if (code == WaferMapData.NONE) continue;
                    double dx = dieCenterX(gridX, dieW, c) - cx;
                    double dy = dieCenterY(gridY, dieH, r) - cy;
                    if (!dieInWafer(dx, dy, radius)) continue;
                    double x = gridX + c * dieW, y = gridY + r * dieH;
                    double dw = dieW - DIE_GAP, dh = dieH - DIE_GAP;
                    // die 填充（类别色/兜底灰）
                    g2.setColor(categoryColor(code));
                    g2.fill(new Rectangle2D.Double(x, y, dw, dh));
                    // die 网格线：borderBase 1px，仅 die 区内
                    g2.setColor(theme().getBorderBase());
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(new Rectangle2D.Double(x, y, dw, dh));
                }
            }
            g2.setClip(null);
            // 晶圆圆环：borderBase 系派生墨 1.5px，压在 die 之上（FLAT 时同裁剪）
            g2.setColor(ringInk());
            g2.setStroke(new BasicStroke(RING_STROKE));
            if (notchType == NotchType.FLAT) g2.setClip(wafer);
            g2.draw(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
            if (notchType == NotchType.FLAT) {
                g2.setClip(null);
                // 弦切平底：沿弦直线墨（连接圆的两个交点）
                double[] dir = dirVector(notchOrientation);
                double px = -dir[1], py = dir[0];
                double cd = chordDist(radius);
                double half = Math.sqrt(Math.max(0, radius * radius - cd * cd));
                double x1 = cx + dir[0] * cd + px * half, y1 = cy + dir[1] * cd + py * half;
                double x2 = cx + dir[0] * cd - px * half, y2 = cy + dir[1] * cd - py * half;
                g2.draw(new Line2D.Double(x1, y1, x2, y2));
            }
            g2.setClip(null);
            // notch 缺口：轮廓上 V 形底色楔形（最后绘制——遮断圆环与其下 die 墨迹）
            if (notchType == NotchType.NOTCH) {
                double[] dir = dirVector(notchOrientation);
                double px = -dir[1], py = dir[0];
                double ax = cx + dir[0] * (radius - NOTCH_DEPTH);
                double ay = cy + dir[1] * (radius - NOTCH_DEPTH);
                double b1x = cx + dir[0] * (radius + NOTCH_OUTSET) + px * NOTCH_HALF;
                double b1y = cy + dir[1] * (radius + NOTCH_OUTSET) + py * NOTCH_HALF;
                double b2x = cx + dir[0] * (radius + NOTCH_OUTSET) - px * NOTCH_HALF;
                double b2y = cy + dir[1] * (radius + NOTCH_OUTSET) - py * NOTCH_HALF;
                Path2D tri = new Path2D.Double();
                tri.moveTo(ax, ay);
                tri.lineTo(b1x, b1y);
                tri.lineTo(b2x, b2y);
                tri.closePath();
                g2.setColor(theme().getFillBlank());
                g2.fill(tri);
            }
        } finally {
            g2.dispose();
        }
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
        int[] rc = dieAt(e.getX(), e.getY());
        int r = rc != null ? rc[0] : -1, c = rc != null ? rc[1] : -1;
        if (r == hoverRow && c == hoverCol) return; // 同一 die 不重臂（避免微小抖动反复闪烁）
        cancelHover();
        if (r < 0) return;
        hoverRow = r;
        hoverCol = c;
        Timer tm = new Timer(AstTooltip.SHOW_DELAY_MS, null);
        tm.setRepeats(false);
        tm.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent ev) { showBalloon(); }
        });
        hoverTimer = tm;
        tm.start();
    }

    /** 命中 die 反算（须为绘制中 die：中心在圆内/弦切侧内、非 NONE，且点在晶圆内）。 */
    private int[] dieAt(int x, int y) {
        int w = getWidth(), h = getHeight();
        int margin = theme().getSpaceElement();
        double d = Math.min(w, h) - 2.0 * margin;
        if (data == null || d <= 0) return null;
        double cx = w / 2.0, cy = h / 2.0, radius = d / 2.0;
        double dx = x - cx, dy = y - cy;
        if (dx * dx + dy * dy > radius * radius) return null;
        double dieW = d / data.getCols(), dieH = d / data.getRows();
        double gridX = cx - d / 2.0, gridY = cy - d / 2.0;
        int c = (int) Math.floor((x - gridX) / dieW);
        int r = (int) Math.floor((y - gridY) / dieH);
        if (r < 0 || c < 0 || r >= data.getRows() || c >= data.getCols()) return null;
        if (data.getCode(r, c) == WaferMapData.NONE) return null;
        double ddx = dieCenterX(gridX, dieW, c) - cx, ddy = dieCenterY(gridY, dieH, r) - cy;
        if (!dieInWafer(ddx, ddy, radius)) return null;
        return new int[]{r, c};
    }

    /** 显示气泡：优先 die 下方 4px（spaceXs），纵向放不下则放 die 上方（AstTimeline 先例）。 */
    private void showBalloon() {
        if (!isShowing() || data == null || hoverRow < 0) return;
        int margin = theme().getSpaceElement();
        double d = Math.min(getWidth(), getHeight()) - 2.0 * margin;
        double dieW = d / data.getCols(), dieH = d / data.getRows();
        double gridX = getWidth() / 2.0 - d / 2.0, gridY = getHeight() / 2.0 - d / 2.0;
        int code = data.getCode(hoverRow, hoverCol);
        balloonText = "die (" + hoverRow + "," + hoverCol + ") · " + categoryLabel(code);
        waferBalloon.setSize(waferBalloon.getPreferredSize());
        int bubbleTotal = waferBalloon.getHeight() + 2 * AnimatedPopup.shadowPad();
        int bx = (int) Math.round(gridX + hoverCol * dieW);
        int by = (int) Math.round(gridY + (hoverRow + 1) * dieH + theme().getSpaceXs());
        if (by + bubbleTotal > getHeight()) {
            by = (int) Math.round(gridY + hoverRow * dieH - bubbleTotal - theme().getSpaceXs());
        }
        waferPopup.show(this, bx, by);
    }

    /** 取消待触发的气泡定时器并收起已显示的气泡。 */
    private void cancelHover() {
        if (hoverTimer != null) { hoverTimer.stop(); hoverTimer = null; }
        if (waferPopup.getParent() != null) waferPopup.setVisible(false);
        hoverRow = -1;
        hoverCol = -1;
    }

    /**
     * 当前是否有 die 悬停气泡在显示（挂载于层级且指向有效 die；自检用）。
     */
    public boolean isDieHover() {
        return hoverRow >= 0 && hoverCol >= 0 && waferPopup.getParent() != null;
    }

    // ==================== 自检 ====================

    /** 像素采样比对：各通道差 ≤ tol。 */
    private static boolean pixelClose(int rgb, Color expected, int tol) {
        return Math.abs(((rgb >> 16) & 0xFF) - expected.getRed()) <= tol
                && Math.abs(((rgb >> 8) & 0xFF) - expected.getGreen()) <= tol
                && Math.abs((rgb & 0xFF) - expected.getBlue()) <= tol;
    }

    @Override
    protected void selfCheck() {
        // ---- 契约：null 数据 / null 类别字段 / null notch → IAE（消息附值） ----
        AstWaferMap wm = new AstWaferMap();
        boolean threw = false;
        try { wm.setWaferData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null data must throw IAE"; threw = false;
        try { wm.setCategory(5, null, Color.RED); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null label must throw IAE"; threw = false;
        try { wm.setCategory(5, "X", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null color must throw IAE"; threw = false;
        try { wm.setCategory(-1, "X", Color.RED); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("-1"); }
        assert threw : "NONE 保留码不可注册（IAE 附值）"; threw = false;
        try { wm.setNotch(null, Orientation.S); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null notch type must throw IAE"; threw = false;
        try { wm.setNotch(NotchType.NOTCH, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null orientation must throw IAE";
        assert wm.getNotchType() == NotchType.NOTCH && wm.getNotchOrientation() == Orientation.S
                : "默认 notch = S + NOTCH";

        // ---- 类别注册表（组件层裁定）：默认三类别 + 覆盖 + reset + 未注册 ----
        assert "PASS".equals(wm.categoryLabel(1)) && "FAIL".equals(wm.categoryLabel(2))
                && "EDGE".equals(wm.categoryLabel(3)) : "默认类别 PASS/FAIL/EDGE";
        assert "code=7".equals(wm.categoryLabel(7)) : "未注册码 label = code=N";
        wm.setCategory(2, "NG", new Color(0x123456));
        assert "NG".equals(wm.categoryLabel(2)) && wm.categoryColor(2).getRGB() == 0xFF123456
                : "业务覆盖色原样返回";
        wm.resetCategories();
        assert "FAIL".equals(wm.categoryLabel(2)) : "resetCategories 恢复默认";

        // ---- 样例数据：5×5，中心 PASS、边缘 FAIL/EDGE、角落 NONE、(1,3) 未注册码 7 ----
        int[][] codes = {
                {-1, 1, 1, 1, -1},
                { 1, 2, 1, 7,  1},
                { 1, 1, 1, 2,  1},
                { 1, 3, 1, 1,  1},
                {-1, 1, 1, 1, -1}
        };
        AstWaferMap map = new AstWaferMap();
        map.setWaferData(new WaferMapData(5, 5, codes));
        final int SZ = 300;
        map.setSize(SZ, SZ);
        int margin = theme().getSpaceElement();
        final double d = SZ - 2.0 * margin, radius = d / 2.0, dieW = d / 5.0, dieH = d / 5.0;
        final double gridX = SZ / 2.0 - d / 2.0, gridY = SZ / 2.0 - d / 2.0;
        final int cx = SZ / 2, cy = SZ / 2;

        // ---- 无 die 基线：全 NONE 渲染 → 无任何 die 墨迹（NONE 不画），圆环仍在 ----
        // （扫描限于圆环带以内——EDGE 兜底墨与圆环墨同源 borderBase 派生，属同色设计）
        AstWaferMap noneMap = new AstWaferMap();
        noneMap.setNotch(NotchType.NONE, Orientation.S);
        int[][] noneCodes = new int[5][5];
        for (int r = 0; r < 5; r++) java.util.Arrays.fill(noneCodes[r], WaferMapData.NONE);
        noneMap.setWaferData(new WaferMapData(5, 5, noneCodes));
        noneMap.setSize(SZ, SZ);
        java.awt.image.BufferedImage nimg = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ng = nimg.createGraphics();
        try { noneMap.paint(ng); } finally { ng.dispose(); }
        Color[] inks = {map.categoryColor(1), map.categoryColor(2), map.categoryColor(3), map.fallbackInk()};
        int noneInk = 0;
        int innerR = (int) Math.round(radius - 4);
        for (int x = 0; x < SZ; x++)
            for (int y = 0; y < SZ; y++) {
                double ddx = x - cx, ddy = y - cy;
                if (ddx * ddx + ddy * ddy >= innerR * (double) innerR) continue; // 排除圆环带
                for (Color ink : inks)
                    if (pixelClose(nimg.getRGB(x, y), ink, 3)) noneInk++;
            }
        assert noneInk == 0 : "全 NONE 渲染不得有 die 墨迹, noneInk=" + noneInk;
        assert !pixelClose(nimg.getRGB(cx, cy + (int) Math.round(radius)),
                theme().getFillBlank(), 10) : "无 die 基线圆环墨迹仍在（S 最低点）";

        // ---- 像素断言（NOTCH+S 默认态） ----
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { map.paint(gg); } finally { gg.dispose(); }
        // ⑴ 圆心 die（2,2）PASS 墨迹在位（精确色匹配，容差 ±10/通道）
        int ccx = (int) Math.round(dieCenterX(gridX, dieW, 2));
        int ccy = (int) Math.round(dieCenterY(gridY, dieH, 2));
        assert pixelClose(img.getRGB(ccx, ccy), map.categoryColor(1), 10)
                : "圆心 die 应为 PASS 墨迹, px=" + Integer.toHexString(img.getRGB(ccx, ccy))
                + " expect=" + map.categoryColor(1);
        // 边缘 FAIL（1,1）/ EDGE（3,1）墨迹抽样（die 内部远离网格线）
        int fx = (int) Math.round(dieCenterX(gridX, dieW, 1)), fy = (int) Math.round(dieCenterY(gridY, dieH, 1));
        assert pixelClose(img.getRGB(fx, fy), map.categoryColor(2), 10) : "die(1,1) FAIL 墨迹在位";
        int ex = (int) Math.round(dieCenterX(gridX, dieW, 1)), ey = (int) Math.round(dieCenterY(gridY, dieH, 3));
        assert pixelClose(img.getRGB(ex, ey), map.categoryColor(3), 10) : "die(3,1) EDGE 墨迹在位";
        // ⑵ 对角角落（圆外 NONE 区）无 die 墨迹（底色判定）：die(0,0) 矩形中心在圆外
        int cornerX = (int) Math.round(dieCenterX(gridX, dieW, 0)), cornerY = (int) Math.round(dieCenterY(gridY, dieH, 0));
        assert (cornerX - cx) * (double) (cornerX - cx) + (cornerY - cy) * (double) (cornerY - cy) > radius * radius
                : "样例 (0,0) 中心应在圆外";
        assert pixelClose(img.getRGB(cornerX, cornerY), theme().getFillBlank(), 10)
                : "圆外 NONE 角落应为底色, px=" + Integer.toHexString(img.getRGB(cornerX, cornerY));
        // ⑵b 排除分支（审查 M2）：非 NONE（code=PASS）但中心在圆外的 die 同样不绘制
        int[][] exclCodes = new int[5][];
        for (int r = 0; r < 5; r++) exclCodes[r] = codes[r].clone();
        exclCodes[0][0] = 1; // PASS 码、中心在圆外 → 仍应排除
        AstWaferMap exclMap = new AstWaferMap();
        exclMap.setWaferData(new WaferMapData(5, 5, exclCodes));
        exclMap.setSize(SZ, SZ);
        java.awt.image.BufferedImage ximg = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D xg = ximg.createGraphics();
        try { exclMap.paint(xg); } finally { xg.dispose(); }
        assert pixelClose(ximg.getRGB(cornerX, cornerY), theme().getFillBlank(), 10)
                : "中心在圆外的非 NONE die 应被排除（底色）, px=" + Integer.toHexString(ximg.getRGB(cornerX, cornerY));
        assert pixelClose(ximg.getRGB(cornerX + 8, cornerY + 8), theme().getFillBlank(), 10)
                : "被排除 die 矩形内部第二抽样点也应为底色";
        // ⑶ notch：S 方位圆最低点有底色断口（对照 NONE 型无断口）
        int botY = (int) Math.round(cy + radius);
        assert pixelClose(img.getRGB(cx, botY), theme().getFillBlank(), 10)
                : "NOTCH S 最低点应为底色断口, px=" + Integer.toHexString(img.getRGB(cx, botY));
        AstWaferMap flatNone = new AstWaferMap();
        flatNone.setNotch(NotchType.NONE, Orientation.S);
        flatNone.setWaferData(new WaferMapData(5, 5, codes));
        flatNone.setSize(SZ, SZ);
        java.awt.image.BufferedImage fimg = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D fg2 = fimg.createGraphics();
        try { flatNone.paint(fg2); } finally { fg2.dispose(); }
        assert !pixelClose(fimg.getRGB(cx, botY), theme().getFillBlank(), 10)
                : "NONE 型最低点应有圆环墨迹（无断口）, px=" + Integer.toHexString(fimg.getRGB(cx, botY));
        // ⑶b FLAT 平边（审查 Finding 1 覆盖缺口闭合）：弦切平底直线墨在位 + 弦外露底（S/E 双方位）。
        // 弦心距 cd = 0.85×radius；S 弦线 y = cy+cd、E 弦线 x = cx+cd；半长 = √(r²−cd²)。
        double cdS = 0.85 * radius;
        int chordYS = (int) Math.round(cy + cdS);
        double halfS = Math.sqrt(radius * radius - cdS * cdS);
        AstWaferMap flatS = new AstWaferMap();
        flatS.setNotch(NotchType.FLAT, Orientation.S);
        flatS.setWaferData(new WaferMapData(5, 5, codes));
        flatS.setSize(SZ, SZ);
        java.awt.image.BufferedImage simg = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = simg.createGraphics();
        try { flatS.paint(sg); } finally { sg.dispose(); }
        // (a) 平底直线墨：弦线上左/中/右三点均非底色（直线横贯切口区，非 1.5px 实心墨故判非底色）
        for (double t : new double[]{-0.6, 0.0, 0.6}) {
            int sx = (int) Math.round(cx + t * halfS);
            assert !pixelClose(simg.getRGB(sx, chordYS), theme().getFillBlank(), 10)
                    : "FLAT S 弦线应有平底墨迹, px=" + Integer.toHexString(simg.getRGB(sx, chordYS))
                    + " at (" + sx + "," + chordYS + ")";
        }
        // (b) 弦切侧露底：圆内、弦外的旧 die/旧弧区应为底色（无墨越弦）
        int inCutS = (int) Math.round(cy + radius - 2);
        assert inCutS > chordYS : "S 抽样点应位于弦外";
        assert pixelClose(simg.getRGB(cx, inCutS), theme().getFillBlank(), 10)
                : "FLAT S 弦外应为底色（die 墨已裁剪）, px=" + Integer.toHexString(simg.getRGB(cx, inCutS));
        assert pixelClose(simg.getRGB(cx, botY), theme().getFillBlank(), 10)
                : "FLAT S 旧圆环最低点应为底色（无弧墨越弦）, px=" + Integer.toHexString(simg.getRGB(cx, botY));
        // E 方位：弦线 x = cx+cd 垂直横贯；弦外右侧露底
        double cdE = 0.85 * radius;
        int chordXE = (int) Math.round(cx + cdE);
        double halfE = Math.sqrt(radius * radius - cdE * cdE);
        AstWaferMap flatE = new AstWaferMap();
        flatE.setNotch(NotchType.FLAT, Orientation.E);
        flatE.setWaferData(new WaferMapData(5, 5, codes));
        flatE.setSize(SZ, SZ);
        java.awt.image.BufferedImage eimg = new java.awt.image.BufferedImage(
                SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D eg = eimg.createGraphics();
        try { flatE.paint(eg); } finally { eg.dispose(); }
        for (double t : new double[]{-0.6, 0.0, 0.6}) {
            int sy = (int) Math.round(cy + t * halfE);
            assert !pixelClose(eimg.getRGB(chordXE, sy), theme().getFillBlank(), 10)
                    : "FLAT E 弦线应有平底墨迹, px=" + Integer.toHexString(eimg.getRGB(chordXE, sy))
                    + " at (" + chordXE + "," + sy + ")";
        }
        int inCutE = (int) Math.round(cx + radius - 2);
        assert inCutE > chordXE : "E 抽样点应位于弦外";
        assert pixelClose(eimg.getRGB(inCutE, cy), theme().getFillBlank(), 10)
                : "FLAT E 弦外应为底色（die 墨已裁剪）, px=" + Integer.toHexString(eimg.getRGB(inCutE, cy));
        // ⑷ 未注册码 die 兜底灰在位：die(1,3) 中心
        int ux = (int) Math.round(dieCenterX(gridX, dieW, 3)), uy = (int) Math.round(dieCenterY(gridY, dieH, 1));
        assert pixelClose(img.getRGB(ux, uy), map.fallbackInk(), 10)
                : "未注册码 die 应为兜底灰, px=" + Integer.toHexString(img.getRGB(ux, uy))
                + " expect=" + map.fallbackInk();
        // ⑹ 对比度：三默认类别墨 + 兜底灰 + 圆环墨 vs fillBlank ≥3:1，双主题
        assertContrast(map.categoryColor(1), theme().getFillBlank(), "wafer PASS vs fillBlank", 3f);
        assertContrast(map.categoryColor(2), theme().getFillBlank(), "wafer FAIL vs fillBlank", 3f);
        assertContrast(map.categoryColor(3), theme().getFillBlank(), "wafer EDGE vs fillBlank", 3f);
        assertContrast(map.fallbackInk(), theme().getFillBlank(), "wafer fallback vs fillBlank", 3f);
        assertContrast(map.ringInk(), theme().getFillBlank(), "wafer ring vs fillBlank", 3f);
        String savedTheme = theme().getName();
        final Throwable[] darkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                AstWaferMap dwm = new AstWaferMap();
                assertContrast(dwm.categoryColor(1), theme().getFillBlank(), "wafer PASS (dark)", 3f);
                assertContrast(dwm.categoryColor(2), theme().getFillBlank(), "wafer FAIL (dark)", 3f);
                assertContrast(dwm.categoryColor(3), theme().getFillBlank(), "wafer EDGE (dark)", 3f);
                assertContrast(dwm.fallbackInk(), theme().getFillBlank(), "wafer fallback (dark)", 3f);
                assertContrast(dwm.ringInk(), theme().getFillBlank(), "wafer ring (dark)", 3f);
                // 暗色下圆心 die 墨迹重抽样（派生墨随主题重解析）；圆心 die 中心 = 组件中心
                dwm.setWaferData(new WaferMapData(5, 5, codes));
                dwm.setSize(SZ, SZ);
                java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                        SZ, SZ, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D dg = dimg.createGraphics();
                try { dwm.paint(dg); } finally { dg.dispose(); }
                int dd = SZ - 2 * theme().getSpaceElement();
                assert dd > 0 : "暗色几何应有效";
                int dcx = (int) Math.round(SZ / 2.0 - dd / 2.0 + 2.5 * dd / 5.0);
                int dcy = dcx; // 方形组件 → 圆心 die 中心对称
                assert pixelClose(dimg.getRGB(dcx, dcy), dwm.categoryColor(1), 10)
                        : "暗色圆心 die PASS 墨迹在位";
            } catch (Throwable t) { darkErr[0] = t; }
        }}); } catch (Throwable t) { darkErr[0] = t; }
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (darkErr[0] != null) throw new RuntimeException(darkErr[0]);
        assert savedTheme.equals(theme().getName()) : "dark 分支后主题现场应恢复";

        // ---- ⑸ hover：合成 mouseMoved 于圆心 die → 有界轮询气泡挂载 → 文本含 die 坐标与类别
        //      label；移出 → 气泡收起；收尾强制收起弹层（Timeline 教训：防 JVM 挂住） ----
        final Throwable[] errPop = {null};
        final javax.swing.JFrame[] popFrame = {null};
        final AstWaferMap[] hwmRef = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    popFrame[0] = new javax.swing.JFrame("WaferMap balloon SC");
                    popFrame[0].getContentPane().setLayout(null);
                    popFrame[0].setSize(SZ + 60, SZ + 60);
                    AstWaferMap hwm = new AstWaferMap();
                    hwm.setWaferData(new WaferMapData(5, 5, codes));
                    hwm.setBounds(30, 30, SZ, SZ);
                    popFrame[0].getContentPane().add(hwm);
                    popFrame[0].setVisible(true);
                    hwmRef[0] = hwm;
                    // hover 圆心 die（PASS）
                    hwm.dispatchEvent(new MouseEvent(hwm, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, cx, cy, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            // 覆盖 300ms 延迟 + 弹层挂载：有界轮询（25ms 步进，15s 上限）+ 每 ~800ms 周期重发
            // 同一 hover 事件重臂定时器（Timeline 稳定后口径）——禁固定 sleep
            long mountDeadline = System.currentTimeMillis() + 15000;
            long lastDispatch = System.currentTimeMillis();
            boolean interrupted = false;
            while (!(hwmRef[0] != null && hwmRef[0].isDieHover())
                    && System.currentTimeMillis() < mountDeadline) {
                try { Thread.sleep(25); } catch (InterruptedException e) { interrupted = true; break; }
                if (System.currentTimeMillis() - lastDispatch >= 800) {
                    lastDispatch = System.currentTimeMillis();
                    final AstWaferMap src = hwmRef[0];
                    javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        src.dispatchEvent(new MouseEvent(src, MouseEvent.MOUSE_MOVED,
                                System.currentTimeMillis(), 0, cx, cy, 0, false));
                    }});
                }
            }
            assert !interrupted : "mount poll interrupted";
            assert hwmRef[0] != null && hwmRef[0].isDieHover()
                    : "悬浮圆心 die 后气泡应已挂载显示（isDieHover）";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert waferPopup.getParent() != null : "气泡弹层应挂载于层级";
                    assert balloonText.contains("die (2,2)") : "气泡应含 die 坐标, got: " + balloonText;
                    assert balloonText.contains("PASS") : "气泡应含类别 label, got: " + balloonText;
                    // 气泡面板离屏渲染：文本墨迹存在
                    waferBalloon.setSize(waferBalloon.getPreferredSize());
                    java.awt.image.BufferedImage bimg = new java.awt.image.BufferedImage(
                            Math.max(1, waferBalloon.getWidth()), Math.max(1, waferBalloon.getHeight()),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D bg2 = bimg.createGraphics();
                    try { waferBalloon.paint(bg2); } finally { bg2.dispose(); }
                    int bubbleInk = 0;
                    for (int x = 0; x < bimg.getWidth(); x++)
                        for (int y = 0; y < bimg.getHeight(); y++)
                            if (((bimg.getRGB(x, y) >>> 24) & 0xFF) > 120) bubbleInk++;
                    assert bubbleInk > 50 : "气泡面板应渲染文本墨迹, bubbleInk=" + bubbleInk;
                    // 换 die → 未注册码 die(1,3)：旧收新挂（文本换码）
                    int ux = (int) Math.round(gridX + 3.5 * (SZ - 2.0 * theme().getSpaceElement()) / 5.0);
                    int uy = (int) Math.round(gridY + 1.5 * (SZ - 2.0 * theme().getSpaceElement()) / 5.0);
                    hwmRef[0].dispatchEvent(new MouseEvent(hwmRef[0], MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, ux, uy, 0, false));
                } catch (Throwable t) { errPop[0] = t; }
            }});
            // 换 die 后新气泡挂载等待：有界轮询（25ms 步进/15s 上限；审查 M1——去固定 sleep）。
            // 换 die 事件已在 EDT 派发成功并重臂 300ms 定时器，重发同 die 事件不会重臂（同 die
            // 早退守卫），故此处仅轮询不重派发；showBalloon 先置文本后挂载（同一 EDT runnable），
            // isDieHover 为真时 balloonText 必已是新 die 文本。
            long remountDeadline = System.currentTimeMillis() + 15000;
            while (!(hwmRef[0].isDieHover() && balloonText.contains("die (1,3)"))
                    && System.currentTimeMillis() < remountDeadline) {
                Thread.sleep(25);
            }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert hwmRef[0].isDieHover() : "换 die 后气泡应重新挂载";
                    assert balloonText.contains("die (1,3)") && balloonText.contains("code=7")
                            : "未注册码气泡应为 code=N, got: " + balloonText;
                } catch (Throwable t) { errPop[0] = t; }
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // 移出（组件左上角圆外）→ 气泡收起。cancelHover 在 dispatchEvent 内同步完成
                    //（Timer.stop + 弹层 setVisible(false) 均同步），派发返回即可直接断言——
                    // 审查 M1：免固定 sleep，亦无需轮询（收起路径无异步环节）
                    hwmRef[0].dispatchEvent(new MouseEvent(hwmRef[0], MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, 4, 4, 0, false));
                    assert !hwmRef[0].isDieHover() : "移出后 isDieHover 应为 false";
                    assert waferPopup.getParent() == null : "移出后气泡应已收起";
                } catch (Throwable t) { errPop[0] = t; } finally {
                    // 收尾：强制收起共享弹层（停掉动画 Timer），否则自检 JVM 无法退出（Timeline 同款教训）
                    waferPopup.setVisible(false);
                    assert waferPopup.getParent() == null : "共享气泡弹层自检后必须脱离层级";
                    if (popFrame[0] != null) popFrame[0].dispose();
                }
            }});
        } catch (Throwable t) { errPop[0] = t; }
        if (errPop[0] != null) throw new RuntimeException(errPop[0]);

        System.out.println("AstWaferMap self-check OK");
    }

    public static void main(String[] args) {
        new AstWaferMap().selfCheck();
    }
}
