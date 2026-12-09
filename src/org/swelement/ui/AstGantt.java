package org.swelement.ui;

import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.Timer;
import java.awt.AWTEvent;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 甘特图（P2-B spec §3；V2 备案兑现：拖拽调度，默认关闭）：左侧资源行标签列 + 顶部时间轴 +
 * 状态色块条 + 当前线 + 条悬停气泡 + 拖拽调度。
 * <ul>
 *   <li><b>布局</b>：标签列宽 = 最宽行标签（fontBase 度量，上限 {@link #LABEL_MAX_W}=160px
 *       省略号）+ spaceXs 内边距；时间轴带 = caption 字高 + spaceXs；行高 {@link #ROW_H}=32
 *       （default 档）；条高 = 行高 − 2×{@link #BAR_V_INSET}（上下各留 4px）；
 *       preferred 高度 = 轴带 + <b>行数 × 行高</b> + 底部余量（全行计入，末行不截断）。</li>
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
 *   <li><b>拖拽调度（V2 备案兑现，默认关闭）</b>：{@link #setDragEnabled}(true) 开启——
 *       条身按住水平拖动 = 整体平移（起止同移）；条两端 8px 热区 = 单端调整（最小条长 1ms =
 *       GanttBar endMs&gt;startMs 契约）；像素↔时间换算与绘制共用同一比例尺（msAt/xAt 同源，
 *       防漂移；拖动中组件变宽/变窄——分割面板拖动——时位移换算冻结按下时刻比例尺
 *       msAtFrozen，几何未变时恒等）；拖动中条实时预览（<b>不写数据</b>——防 domain 随数据
 *       重算的反馈环）且 hover 气泡抑制；越界钳制到按下时刻的时间域（domain ±5% 边距）；
 *       松开提交——GanttData.setBar 写回 + {@link ScheduleListener} 回调新旧起止（恰好一次；
 *       原地点击/ESC/中途关闸/换数据不触发）；ESC 取消还原（Toolkit KEY_EVENT_MASK 系统级
 *       键监听，焦点无关——AnimatedPopup Esc 同路径；拖拽期挂/结束摘——宿主 dispose/移出
 *       层级经 removeNotify 收口 + 监听器 !isShowing 自愈双保险，不泄漏）。
 *       <b>默认 false = 零变化</b>（渲染与事件行为与未开启时逐位一致，自检 D1 断言）。</li>
 *   <li><b>条选择/定位/显式窗口（W15-T5）</b>：{@link #setSelectedBar(int)}（<b>行优先
 *       展平索引</b>——行 0 的条按行内序在前，随后行 1……空行贡献 0；选中条外扩 3px 绘
 *       2px {@code focusRing} 圆角环——focus-visible 同视觉语言 AstCascader W3-3b 先例；
 *       环外缘即选区可见边界，对行底 fillBlank/fillBase ≥3:1 双断言）/{
 *       @link #clearSelection()}；{@link #scrollToBar(int)} 经 scrollRectToVisible 父链
 *       寻最近视口滚动（AstAnchor.scrollTo 同式）+ {@link #getBarBounds(int)} 组件坐标
 *       可视矩形（与绘制单源）；{@link #setTimeRange(long, long)} 显式时间窗口——覆盖
 *       GanttData 派生域（ChartZoom.setRange 先例：跨数据变更持续），越界条渲染裁剪 +
 *       bounds 值钳制。</li>
 *   <li><b>边界</b>：缩放平移/依赖箭头仍 V2+（spec §1/§3 范围裁定）。</li>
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

    // ---- 条选择（W15-T5）：行优先展平索引；-1 = 无选择（默认，渲染零变化） ----
    /** 当前选中条（行优先展平索引）；-1 无。 */
    private int selectedBar = -1;

    // ---- 显式时间窗口（W15-T5）：覆盖 GanttData 派生域；跨 setGanttData 持续 ----
    private boolean timeRangeSet;
    private long timeRangeStart, timeRangeEnd;

    // ---- 拖拽调度（V2 备案兑现；默认关闭 = 零变化） ----
    /** 端点热区（px）：条两端 8px 内按下 = 单端调整。 */
    private static final int EDGE_HOT_PX = 8;
    /** 命中容差（px）：极窄条（1ms → 0~1px 宽）左右各放 2px 可抓。 */
    private static final int HIT_SLOP_PX = 2;
    /** 最小条时长（ms）：GanttBar 契约 endMs &gt; startMs → 单端拖拽钳制的最小宽度。 */
    private static final long MIN_BAR_MS = 1L;
    /** 拖拽模式：无 / 整体平移 / 调起点 / 调终点。 */
    private static final int DRAG_NONE = 0, DRAG_MOVE = 1, DRAG_START = 2, DRAG_END = 3;

    private boolean dragEnabled = false;
    private ScheduleListener scheduleListener;
    /** A5：调度提交多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<ScheduleListener> scheduleListeners =
            new org.swelement.core.ListenerList<ScheduleListener>();
    private int dragMode = DRAG_NONE, dragRow = -1, dragBar = -1;
    private long dragOrigStart, dragOrigEnd;   // 按下时刻的原始起止（提交/取消的基准）
    private long dragCurStart, dragCurEnd;     // 拖动中的预览起止（实时跟随）
    private long dragDomMin, dragDomMax;       // 按下时刻的时间域（越界钳制目标，不随预览抖动）
    private long dragGrabMs;                   // 按下点的 ms（整体平移的位移基准）
    // 按下时刻冻结的换算几何（复审 P2 修复：拖动中组件变宽/变窄——分割面板拖动——时，
    // dragGrabMs 与 onDragged 的 curMs 若各用各的实时几何，两次像素→ms 比例尺不同，
    // shift 失真条跳变；换算输入全部取按下时刻，几何未变时与 msAt 逐位恒等）
    private int dragFrozenW = -1, dragFrozenLabelW = -1;
    private double dragDomMinD, dragDomMaxD;   // 按下时刻域界的 double 基准（冻结换算同式）

    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击
     *  （与拖拽调度手势互斥：≥4px 的平移/单端调整 release 不派发任务条点击）。 */
    private Point taskClickPress;

    /** ESC 取消监听：拖拽期挂 Toolkit（KEY_EVENT_MASK，焦点无关）/ 结束即摘（防泄漏）。 */
    private final AWTEventListener escListener = new AWTEventListener() {
        public void eventDispatched(AWTEvent ev) {
            if (dragMode == DRAG_NONE) return;
            // 自愈（复审 P2 修复）：拖拽中宿主窗口 dispose/隐藏时无 release、无后续组件事件
            // 可达——任一系统事件到达即收口摘监听，防 Toolkit 全局监听器永久持有本组件子树
            if (!AstGantt.this.isShowing()) { endDragState(); return; }
            if (ev instanceof KeyEvent && ev.getID() == KeyEvent.KEY_PRESSED
                    && ((KeyEvent) ev).getKeyCode() == KeyEvent.VK_ESCAPE) {
                cancelDrag();
            }
        }
    };

    /** 自检访问器：macOS 等平台向无焦点窗口 post 的 KeyEvent 不经 Toolkit 监听器分发，
     *  自检在投递超时后直接向监听器喂同一 KeyEvent——真分支逻辑（键码判定/cancelDrag/
     *  endDragState 摘监听）全量受测，仅绕过 Toolkit 布线。 */
    AWTEventListener escListenerForTest() { return escListener; }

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

    /**
     * 构造甘特图：恢复默认类别注册表并安装 hover 与拖拽监听。
     */
    public AstGantt() {
        super();
        resetCategories();
        initHover();
        initDrag();
    }

    // ==================== 数据 / 类别 / 当前线 ====================

    /**
     * 设置甘特数据。
     *
     * @param d 行 × 条数据；null → IllegalArgumentException（消息附值裁定）。
     *          拖拽进行中换数据 → 拖拽取消还原（行/条索引对新数据失效；不提交不回调）。
     *          选中条（{@link #setSelectedBar}）仍在新数据条总数内则保留，越出则自动
     *          清除为 -1（W15-T5：同拖拽取消的索引失效口径）。
     */
    public void setGanttData(GanttData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        cancelDrag();
        cancelHover();
        if (selectedBar >= 0 && selectedBar >= barTotal()) selectedBar = -1;
        revalidate(); // 行数变化 → preferred 高度变化，容器须重排（AstTable 先例）
        repaint();
    }

    /**
     * 当前甘特数据（可能为 null——尚未 setGanttData）。
     */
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

    // ==================== 拖拽调度（V2 备案兑现，默认关闭 = 零变化） ====================

    /**
     * 开关拖拽调度。<b>默认 false = 零行为变化</b>：渲染、事件响应、光标与未开启时逐位一致。
     * 拖拽中途关闭 → 当前拖拽取消还原（不提交、不回调、光标复位）。
     */
    public void setDragEnabled(boolean b) {
        if (dragEnabled == b) return;
        cancelDrag();
        dragEnabled = b;
        if (!b) setCursor(Cursor.getDefaultCursor());
    }

    /** 拖拽调度是否开启（默认 false）。 */
    public boolean isDragEnabled() { return dragEnabled; }

    /** 是否处于拖拽进行中（按下条起至松开/取消；自检/测试用）。 */
    public boolean isDragActive() { return dragMode != DRAG_NONE; }

    /**
     * 设置调度提交回调（null 清除）。松开鼠标且起止<b>确有变化</b>时触发恰好一次；
     * 原地点击、ESC 取消、中途关闸/换数据均不触发。
     *
     * @param l 回调，null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addScheduleListener} /
     *     {@link #removeScheduleListener}。null 清除语义原样保留。
     */
    @Deprecated
    public void setScheduleListener(ScheduleListener l) { this.scheduleListener = l; }

    /** A5：注册调度提交监听（多播，注册序触发；触发条件与旧 setter 同口径——起止确有变化的松开恰好一次）。null 抛 IAE。 */
    public void addScheduleListener(ScheduleListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        scheduleListeners.add(l);
    }

    /** A5：注销调度提交监听。null/未注册无操作。 */
    public void removeScheduleListener(ScheduleListener l) { scheduleListeners.remove(l); }

    /** 当前调度提交回调（legacy 槽）；null = 未设置。 */
    public ScheduleListener getScheduleListener() { return scheduleListener; }

    /**
     * 拖拽调度提交回调（函数式接口，按 GanttBar 实际字段类型取 long）。
     */
    public interface ScheduleListener {
        /**
         * @param bar      提交后的新条实例（已写入 GanttData；label/类别保留）
         * @param oldStart 提交前起始（ms）
         * @param oldEnd   提交前结束（ms）
         * @param newStart 提交后起始（ms）
         * @param newEnd   提交后结束（ms）
         */
        void onScheduled(GanttBar bar, long oldStart, long oldEnd, long newStart, long newEnd);
    }

    // ==================== 任务条点击回调（W6 批次 B，T3） ====================

    /**
     * 任务条点击监听注册表（多播监听，强引用，开发规范 §8.1）。
     */
    private final org.swelement.core.ListenerList<
            java.util.function.BiConsumer<Integer, Integer>> taskClickListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<Integer, Integer>>();

    /**
     * 注册任务条点击监听（W6 批次 B）：mouseReleased 左键、无拖拽（press→release 距离
     * &lt; 4px——含 dragEnabled 开启下原地点击条身的不提交路径）且 {@code barAt} 命中条体时
     * 回调 {@code (行号, 行内条序)}；命中几何与 hover 气泡同源（msAt/xAt 同一比例尺——
     * 时间域缩放/组件变宽时坐标随域换算，行 y 按行带换算）。轨道空白处（行带内无条）、
     * 拖拽平移/单端调整后的 release（仲裁例外：拖拽手势 ≥4px）不派发。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addTaskClickListener(java.util.function.BiConsumer<Integer, Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        taskClickListeners.add(l);
    }

    /** 注销任务条点击监听（未注册时无操作）。 */
    public void removeTaskClickListener(java.util.function.BiConsumer<Integer, Integer> l) {
        taskClickListeners.remove(l);
    }

    /** 任务条点击派发（mouseReleased 左键无拖拽且 barAt 命中时；内部）。 */
    private void fireTaskClick(int row, int bar) {
        for (java.util.function.BiConsumer<Integer, Integer> l : taskClickListeners.snapshot()) {
            l.accept(Integer.valueOf(row), Integer.valueOf(bar));
        }
    }

    // ==================== 条选择 / 滚动定位 / 显式时间窗口（W15-T5） ====================

    /** 展平条总数（行优先：行 0 的条在前，随后行 1……空行贡献 0）。数据 null → 0。 */
    private int barTotal() {
        if (data == null) return 0;
        int n = 0;
        for (int r = 0; r < data.getRowCount(); r++) n += data.getBarCount(r);
        return n;
    }

    /** 越界校验：负值（-1 语义清除，由调用方先行处理）或 ≥ 总数 → IOOBE 附 idx/total。 */
    private void checkBarIndex(int idx) {
        int total = barTotal();
        if (idx < 0 || idx >= total) {
            throw new IndexOutOfBoundsException(
                    "bar index out of bounds: idx=" + idx + " (total=" + total + ")");
        }
    }

    /** 展平索引 → {行, 行内条序}；调用方保证已过 {@link #checkBarIndex}。 */
    private int[] barCell(int idx) {
        int rest = idx;
        for (int r = 0; r < data.getRowCount(); r++) {
            int n = data.getBarCount(r);
            if (rest < n) return new int[]{r, rest};
            rest -= n;
        }
        throw new IndexOutOfBoundsException(
                "bar index out of bounds: idx=" + idx + " (total=" + barTotal() + ")");
    }

    /**
     * 设置选中条。<b>索引语义（落定）：行优先展平</b>——行 0 的条按行内序在前，随后行 1……
     * 空行贡献 0（如两行数据「行 0 两条 + 行 1 一条」：0=行 0 条 0、1=行 0 条 1、2=行 1 条 0）。
     * 选中渲染 = 条可视矩形外扩 3px 绘 2px {@code theme().getFocusRing()} 圆角环
     * （focus-visible 同视觉语言，AstCascader W3-3b 先例；环外缘即选区可见边界——对行底
     * fillBlank/fillBase ≥3:1，自检双主题双底断言；环内缘贴条墨不作为对比基准）。
     * <p>{@code -1} = 清除（等效 {@link #clearSelection()}）；其余负值或 ≥ 条总数
     * → IndexOutOfBoundsException（消息附 idx/total）。换数据（{@link #setGanttData}）
     * 后索引越出新总数 → 自动清除。默认 -1 = 无选择（渲染零变化）。</p>
     *
     * @param idx 行优先展平条索引；-1 清除
     * @throws IndexOutOfBoundsException idx 为其余负值或 ≥ 条总数
     */
    public void setSelectedBar(int idx) {
        if (idx == -1) {
            clearSelection();
            return;
        }
        checkBarIndex(idx);
        selectedBar = idx;
        repaint();
    }

    /**
     * 当前选中条（行优先展平索引，语义见 {@link #setSelectedBar}）；-1 = 无选择。
     */
    public int getSelectedBar() { return selectedBar; }

    /**
     * 清除选中（{@link #setSelectedBar}(-1) 等效）：复位 -1 并重绘；未选中时为无操作。
     */
    public void clearSelection() {
        if (selectedBar == -1) return;
        selectedBar = -1;
        repaint();
    }

    /**
     * 条的<b>可视矩形</b>（组件坐标——与绘制同一坐标系；挂于 JScrollPane 时可经
     * {@code SwingUtilities.convertRectangle} 换视口坐标）。几何与绘制单源（barRect）：
     * {@link #setTimeRange} 显式窗口下越界条返回<b>裁剪后可视部分</b>（值钳制到绘图区
     * [labelW, w]）；条完全在窗外 → 空矩形（宽 0）。拖拽预览态不参与（返回数据几何）。
     *
     * @param idx 行优先展平条索引
     * @return 组件坐标矩形；完全越界窗外为空矩形
     * @throws IndexOutOfBoundsException idx 越界（消息附 idx/total）
     */
    public Rectangle getBarBounds(int idx) {
        checkBarIndex(idx);
        int[] cell = barCell(idx);
        int w = getWidth();
        GanttBar bar = data.getBar(cell[0], cell[1]);
        return barRect(cell[0], w, labelColumnWidth(w), bar.getStartMs(), bar.getEndMs());
    }

    /**
     * 滚动定位使指定条可见：经 {@link JComponent#scrollRectToVisible} 沿父链寻找最近
     * 滚动容器视口（AstAnchor.scrollTo 同式）做<b>最少滚动量</b>；无视口祖先 → 无操作；
     * 条完全在 {@link #setTimeRange} 窗外（可视矩形为空）→ 不滚动。越界索引 IOOBE
     * 同 {@link #getBarBounds(int)}。
     *
     * @param idx 行优先展平条索引
     * @throws IndexOutOfBoundsException idx 越界
     */
    public void scrollToBar(int idx) {
        Rectangle br = getBarBounds(idx);
        if (br.isEmpty()) return;
        scrollRectToVisible(br);
    }

    /**
     * 设置显式时间窗口 [start, end]（W15-T5）：<b>覆盖</b> GanttData 派生域——时间轴
     * 刻度、值↔像素映射、拖拽钳制域全部随窗口重算；窗口<b>原样使用</b>（不加派生域的
     * ±5% 边距）。与派生域的关系（落定）：显式窗口优先且<b>跨 {@link #setGanttData}
     * 持续</b>（视图级窗口锁定，ChartZoom.setRange 先例——显式范围不随数据变更重置）。
     * <p>越界条行为（落定）：<b>渲染裁剪 + 值钳制</b>——仅绘制窗口内部分（从绘图区
     * 左/右缘起/收），条数据不动；{@link #getBarBounds(int)} 返回钳制后的可视矩形，
     * 完全在窗外 → 空矩形、{@link #scrollToBar(int)} 不滚动。未设置时维持派生域
     * （全部条极值 ±5% 边距）。</p>
     *
     * @param start 窗口起始时刻（ms）
     * @param end   窗口结束时刻（ms），必须 &gt; start
     * @throws IllegalArgumentException start &ge; end（消息附两值，GanttBar 构造器先例口径）
     */
    public void setTimeRange(long start, long end) {
        if (start >= end) {
            throw new IllegalArgumentException(
                    "timeRange must be start < end: start=" + start + " end=" + end);
        }
        timeRangeStart = start;
        timeRangeEnd = end;
        timeRangeSet = true;
        repaint();
    }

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

    /**
     * 时间域：{@link #setTimeRange} 显式窗口优先（<b>原样使用，不加 ±5% 边距</b>——
     * 业务要求精确窗口，加边距即失真；W15-T5）；否则全部条极值 ±5% 边距
     * （退化域 ±10%+1 扩张，AstLineChart 同式）。
     */
    private double[] domain() {
        if (timeRangeSet) {
            return new double[]{(double) timeRangeStart, (double) timeRangeEnd};
        }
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

    /**
     * 冻结几何的像素→ms（拖拽位移换算专用，复审 P2 修复）：全部输入取按下时刻——
     * {@link #dragFrozenW}/{@link #dragFrozenLabelW}/{@link #dragDomMinD}/{@link #dragDomMaxD}
     * （msAt 的全部输入清单），公式与 {@link #msAt} 逐位同式——几何未变时两者恒等；
     * 拖动中组件变宽/变窄不失真。e.getX() 仍是当前事件坐标：指针相对按下时刻的位移。
     */
    private long msAtFrozen(int x) {
        if (dragFrozenW <= dragFrozenLabelW) return Math.round(dragDomMinD);
        return Math.round(dragDomMinD + (x - dragFrozenLabelW)
                / (double) (dragFrozenW - dragFrozenLabelW) * (dragDomMaxD - dragDomMinD));
    }

    /** 行 r 顶 y。 */
    private int rowTop(int r) { return bandTop() + r * ROW_H; }

    /**
     * 条可视矩形（绘制 / {@link #getBarBounds} 单源——裁剪与命中几何同源防漂移，W15-T5）：
     * 起止像素映射后<b>钳制到绘图区 [labelW, w]</b>（显式窗口的「越界条渲染裁剪 + 值钳制」；
     * 派生域下映射值天然在区内，钳制为 no-op 零变化）。条完全在窗外（钳后 x2 &lt; x1）→
     * 空矩形（宽 0，绘制跳过 / bounds 为空）；否则宽 max(1, x2−x1)（退化极窄条与既有
     * 绘制口径一致）。
     */
    private Rectangle barRect(int r, int w, int labelW, long bs, long be) {
        int x1 = Math.max((int) Math.round(xAt(bs, w, labelW)), labelW);
        int x2 = Math.min((int) Math.round(xAt(be, w, labelW)), w);
        int by = rowTop(r) + BAR_V_INSET;
        int bh = ROW_H - 2 * BAR_V_INSET;
        if (x2 < x1) return new Rectangle(x1, by, 0, 0);
        return new Rectangle(x1, by, Math.max(1, x2 - x1), bh);
    }

    // ==================== 绘制 ====================

    /**
     * 首选尺寸：高度计入<b>全部行</b>——轴带 + 行数 × 行高 + 底部 spaceXs 余量
     * （用户实测缺陷：旧值硬编码 200，6 行 × 32 + 轴带 ≈ 23 = 215 &gt; 200 → 末行
     * （如 demo「OP60 终检」）下缘被裁 ~15px；任何按 preferred 装配的容器
     * （BorderLayout/JScrollPane 视口等）都会复现）。少行数据保持旧观感下限 200
     * （此前全行数一律 200，小数据不缩成窄条）。宽度维持 480 基准（图表横向自适应）。
     */
    @Override public Dimension getPreferredSize() {
        int rows = data == null ? 0 : data.getRowCount();
        int content = bandTop() + rows * ROW_H + theme().getSpaceXs();
        return new Dimension(480, Math.max(200, content));
    }

    /**
     * 自绘甘特图：顶部时间轴刻度 + 当前时间线（可选）、行斑马底、左侧行标签列、
     * 按类别色绘制条形（hover 高亮、拖拽跟随），坐标随数据时间域映射。
     */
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

            // 色块条：类别派生墨；条上 label 省略号（裁剪到条内）；选中条外扩 2px focusRing 环
            int flat = 0;   // 行优先展平条索引（selectedBar 判定，W15-T5）
            for (int r = 0; r < data.getRowCount(); r++) {
                for (int b = 0; b < data.getBarCount(r); b++) {
                    GanttBar bar = data.getBar(r, b);
                    Color ink = categoryColor(bar.getCategory());
                    // 拖动中：被拖条以预览起止绘制（实时跟随；不写数据——domain 由数据派生，
                    // 写数据会使钳制基准随拖动抖动形成反馈环）
                    long bs = bar.getStartMs(), be = bar.getEndMs();
                    if (dragMode != DRAG_NONE && r == dragRow && b == dragBar) {
                        bs = dragCurStart;
                        be = dragCurEnd;
                    }
                    Rectangle br = barRect(r, w, labelW, bs, be);   // 裁剪/钳制单源（显式窗口）
                    int x1 = br.x, bw = br.width, by = br.y, bh = br.height;
                    if (bw > 0) {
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
                    // 选中环：条可视矩形外扩 3px 的 2px focusRing 圆角环（focus-visible 同
                    // 视觉语言；环外缘即选区可见边界——对行底 ≥3:1，自检双主题双底断言）
                    if (flat == selectedBar && bw > 0) {
                        g2.setColor(theme().getFocusRing());
                        g2.setStroke(new BasicStroke(2f));
                        g2.draw(new RoundRectangle2D.Float(
                                x1 - 3, by - 3, bw + 6, bh + 6, 6, 6));
                    }
                    flat++;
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
        if (dragMode != DRAG_NONE) return; // 拖动中抑制 hover 重臂
        if (data == null) return;
        int[] rb = barAt(e.getX(), e.getY());
        int r = rb != null ? rb[0] : -1, b = rb != null ? rb[1] : -1;
        if (r == hoverRow && b == hoverBar) return; // 同一条不重臂（避免微小抖动反复闪烁）
        cancelHover();
        if (r < 0) return;
        hoverRow = r;
        hoverBar = b;
        Timer tm = new Timer(AstTooltip.effectiveShowDelay(), null);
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

    // ==================== 拖拽调度（交互） ====================

    private void initDrag() {
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { onPressed(e); }
            @Override public void mouseReleased(MouseEvent e) { onReleased(e); }
            @Override public void mouseExited(MouseEvent e) {
                // 非拖拽期离组件 → 还原光标（拖拽期保持模式光标直到松开）
                if (dragEnabled && dragMode == DRAG_NONE
                        && getCursor() != Cursor.getDefaultCursor()) {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseDragged(MouseEvent e) { onDragged(e); }
            @Override public void mouseMoved(MouseEvent e) { updateCursorFor(e); }
        });
    }

    /**
     * 拖拽命中（像素几何口径，与绘制同源）：行 y → 行号；条像素区间 [x1-2, x2+2] 内命中，
     * 距两端 ≤8px 取近端（平手取先遍历者）= 单端调整，否则整体平移。命中行内第一条。
     *
     * @return {row, bar, DRAG_MOVE/DRAG_START/DRAG_END}；未命中 null
     */
    private int[] dragHitAt(int x, int y) {
        if (data == null) return null;
        int top = bandTop();
        if (y < top || y >= top + data.getRowCount() * ROW_H) return null;
        int r = (y - top) / ROW_H;
        int w = getWidth();
        int labelW = labelColumnWidth(w);
        for (int b = 0; b < data.getBarCount(r); b++) {
            GanttBar bar = data.getBar(r, b);
            int x1 = (int) Math.round(xAt(bar.getStartMs(), w, labelW));
            int x2 = (int) Math.round(xAt(bar.getEndMs(), w, labelW));
            if (x < x1 - HIT_SLOP_PX || x > x2 + HIT_SLOP_PX) continue;
            int ds = Math.abs(x - x1), de = Math.abs(x - x2);
            int mode = (ds <= EDGE_HOT_PX && ds <= de) ? DRAG_START
                    : (de <= EDGE_HOT_PX ? DRAG_END : DRAG_MOVE);
            return new int[]{r, b, mode};
        }
        return null;
    }

    private void onPressed(MouseEvent e) {
        // W6 批次 B：点击起点先于拖拽门记录（dragEnabled=false 时拖拽调度不参与，
        // 点击手势仲裁仍需起点；与拖拽共享同一 press——互斥由 release 距离判据承担）
        if (e.getButton() == MouseEvent.BUTTON1) taskClickPress = e.getPoint();
        if (!dragEnabled || data == null || dragMode != DRAG_NONE) return;
        if (e.getButton() != MouseEvent.BUTTON1) return;
        int[] hit = dragHitAt(e.getX(), e.getY());
        if (hit == null) return;
        dragMode = hit[2];
        dragRow = hit[0];
        dragBar = hit[1];
        GanttBar bar = data.getBar(dragRow, dragBar);
        dragOrigStart = bar.getStartMs();
        dragOrigEnd = bar.getEndMs();
        dragCurStart = dragOrigStart;
        dragCurEnd = dragOrigEnd;
        double[] dm = domain(); // 按下时刻的域界：钳制目标不随预览/数据抖动
        dragDomMin = Math.round(dm[0]);
        dragDomMax = Math.round(dm[1]);
        // 冻结换算几何（复审 P2）：位移换算的 w/labelW/域界全部定格按下时刻，
        // 拖动中尺寸变化不失真（见 dragFrozenW 字段注释与 msAtFrozen）
        dragFrozenW = getWidth();
        dragFrozenLabelW = labelColumnWidth(dragFrozenW);
        dragDomMinD = dm[0];
        dragDomMaxD = dm[1];
        dragGrabMs = msAtFrozen(e.getX());
        setCursor(dragMode == DRAG_START ? Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR)
                : dragMode == DRAG_END ? Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)
                : Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        cancelHover(); // 拖拽期间抑制 hover 气泡（含待触发定时器）
        Toolkit tk = Toolkit.getDefaultToolkit();
        tk.removeAWTEventListener(escListener); // 幂等重挂（AnimatedPopup ensureDismissListenerRegistered 同式）
        tk.addAWTEventListener(escListener, AWTEvent.KEY_EVENT_MASK);
        repaint();
    }

    private void onDragged(MouseEvent e) {
        if (dragMode == DRAG_NONE) return;
        // 像素→时间：冻结的按下时刻比例尺（与 dragGrabMs 同一基准——复审 P2 修复：
        // 拖动中组件变宽/变窄时若各用各的实时几何，两次换算比例尺不同 → shift 失真条跳变；
        // 域界 domain() 换数据即取消拖拽，数据期不变，冻结 double 基准 = msAt 同式）
        long curMs = msAtFrozen(e.getX());
        if (dragMode == DRAG_MOVE) {
            long shift = curMs - dragGrabMs;
            if (dragOrigStart + shift < dragDomMin) shift = dragDomMin - dragOrigStart;
            if (dragOrigEnd + shift > dragDomMax) shift = dragDomMax - dragOrigEnd;
            dragCurStart = dragOrigStart + shift;
            dragCurEnd = dragOrigEnd + shift;
        } else if (dragMode == DRAG_START) {
            // 起不得晚于止：钳到 [域下界, 原终点 − 最小条长]
            dragCurStart = clampMs(curMs, dragDomMin, dragOrigEnd - MIN_BAR_MS);
        } else {
            // 止不得早于起：钳到 [原起点 + 最小条长, 域上界]
            dragCurEnd = clampMs(curMs, dragOrigStart + MIN_BAR_MS, dragDomMax);
        }
        repaint();
    }

    private void onReleased(MouseEvent e) {
        // W6 批次 B：先结算点击手势判据（与拖拽调度共存——零位移原地点击在拖拽路径是
        // 「不提交不回调」，在点击路径恰是有效单击；≥4px 拖拽则两者皆不发）
        boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                && taskClickPress != null
                && taskClickPress.distance(e.getPoint()) < 4.0;
        taskClickPress = null;
        if (dragMode != DRAG_NONE && e.getButton() == MouseEvent.BUTTON1) {
            final int r = dragRow, b = dragBar;
            final long os = dragOrigStart, oe = dragOrigEnd, ns = dragCurStart, ne = dragCurEnd;
            GanttBar oldBar = data.getBar(r, b);
            endDragState();
            if (ns != os || ne != oe) { // 原地点击/零位移 → 不提交不回调（改跳过不整段 return，让点击路径继续）
                GanttBar nb = new GanttBar(ns, ne, oldBar.getLabel(), oldBar.getCategory());
                data.setBar(r, b, nb);
                repaint();
                if (scheduleListener != null) {
                    scheduleListener.onScheduled(nb, os, oe, ns, ne);   // legacy 槽先（原体）
                }
                for (ScheduleListener l : scheduleListeners.snapshot()) l.onScheduled(nb, os, oe, ns, ne);   // A5 多播
            }
        }
        if (!plainClick) return; // 拖拽（≥4px）/非左键/无按下记录 → 不派发点击（仲裁例外）
        int[] rb = barAt(e.getX(), e.getY());   // 命中反算与 hover 同源（:612 段同几何）
        if (rb == null) return;                 // 轨道空白/行带外 → 不派发
        fireTaskClick(rb[0], rb[1]);
    }

    /** 光标反馈：可拖热区条身 MOVE / 起点 W / 终点 E，其余默认；仅开启拖拽时生效。 */
    private void updateCursorFor(MouseEvent e) {
        if (!dragEnabled || dragMode != DRAG_NONE) return;
        int[] hit = dragHitAt(e.getX(), e.getY());
        Cursor c = Cursor.getDefaultCursor();
        if (hit != null) {
            if (hit[2] == DRAG_START) c = Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR);
            else if (hit[2] == DRAG_END) c = Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR);
            else c = Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);
        }
        if (getCursor() != c) setCursor(c);
    }

    private static long clampMs(long v, long lo, long hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** ESC/中途关闸/换数据：取消拖拽恢复原位（不写数据、不回调）。 */
    private void cancelDrag() {
        if (dragMode == DRAG_NONE) return;
        endDragState();
    }

    /** 清拖拽态 + 摘 ESC 监听 + 光标复位 + 重绘（提交/取消共用收尾）。 */
    private void endDragState() {
        dragMode = DRAG_NONE;
        dragRow = -1;
        dragBar = -1;
        dragFrozenW = -1;       // 冻结几何随拖拽结束清空（下次按下重取）
        dragFrozenLabelW = -1;
        dragDomMinD = 0d;
        dragDomMaxD = 0d;
        Toolkit.getDefaultToolkit().removeAWTEventListener(escListener);
        if (getCursor() != Cursor.getDefaultCursor()) setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    /**
     * 拖拽中宿主窗口 dispose / 本组件移出显示层级（复审 P2 修复）：既无 release 也无
     * ESC 可达——在此收口（还原 + 摘 Toolkit 全局监听），防进程级泄漏（与 AnimatedPopup
     * 构造期注册同型教训）。先 super（库内纪律，AstAbstractComponent.removeNotify 同序；
     * 此后 peer 已拆，cancelDrag 内 setCursor 为纯字段写、repaint 对离层组件安全无害）；
     * 与 escListener 的 isShowing 自愈守卫构成双保险。
     */
    @Override
    public void removeNotify() {
        super.removeNotify();
        if (dragMode != DRAG_NONE) cancelDrag();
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

    /**
     * 断言自检：null 数据/类别字段 IAE、类别注册表与默认色、时间域映射像素、
     * hover/拖拽状态机与当前线等契约。
     */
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
        //    扫描起点跳过标签列：灰色系类别色（如 info 类）与标签文本的 AA 灰阶像素可
        //    在容差内误匹配（macOS Quartz AA 实证 x=6 处 (140,140,141)≈cat3）；条体受
        //    5% 域内边距保护，左缘恒 > labelW + 边距，跳过标签列不丢检出。
        int left1 = -1, right1 = -1, right2 = -1, left3 = -1, right3 = -1;
        for (int x = labelW + 2; x < W; x++) {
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

        // ---- preferred 全行高度计入（用户实测缺陷：末行「OP60 终检」下半截断——
        //      旧 getPreferredSize 硬编码 200，6 行 × 32 + 轴带 23 = 215 > 200，裁 15px；
        //      公式从绘制代码提取：行带区 = bandTop() + rowCount × ROW_H）----
        {
            final int N = 6; // 与 demo 同规模：OP10~OP60 六行
            java.util.List<java.util.List<GanttBar>> rows6 =
                    new java.util.ArrayList<java.util.List<GanttBar>>();
            java.util.List<String> labels6 = new java.util.ArrayList<String>();
            for (int i = 0; i < N; i++) {
                rows6.add(java.util.Arrays.asList(
                        new GanttBar(BASE + i * H, BASE + (i + 2) * H, "OP" + (i + 1) * 10, 1)));
                labels6.add("OP" + (i + 1) * 10);
            }
            GanttData d6 = new GanttData(labels6, rows6);
            AstGantt g6 = new AstGantt();
            g6.setGanttData(d6);
            Dimension pref6 = g6.getPreferredSize();
            int axis6 = g6.axisBandHeight();
            assert pref6.height >= N * ROW_H + axis6 + theme().getSpaceXs()
                    : "preferred 高度须计入全部行（轴带+行数×行高+余量）, got " + pref6.height
                    + " need " + (N * ROW_H + axis6 + theme().getSpaceXs());
            // 离屏以 preferred 尺寸绘制：末行条墨迹 bbox 完整落在组件高度内（底部 ≥2px 余量）
            g6.setSize(pref6.width, pref6.height);
            java.awt.image.BufferedImage img6 = g6.render();
            Color ink6 = g6.categoryColor(1);
            int maxY6 = -1;
            for (int y = img6.getHeight() - 1; y >= 0 && maxY6 < 0; y--)
                for (int x = 0; x < img6.getWidth(); x++)
                    if (pixelClose(img6.getRGB(x, y), ink6, 10)) { maxY6 = y; break; }
            assert maxY6 >= 0 : "应有条墨迹（末行条已绘制）";
            int expBottom6 = g6.bandTop() + N * ROW_H - BAR_V_INSET; // 末行条底 = 行带底 − 条下留白
            assert maxY6 >= expBottom6 - 2
                    : "末行条应完整绘制到底, maxY=" + maxY6 + " exp=" + expBottom6;
            assert maxY6 <= pref6.height - 2
                    : "末行条底须落在组件高度内（≥2px 余量）, maxY=" + maxY6 + " H=" + pref6.height;
        }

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
                // W15-T5 选中环墨（dark 分支）：对行底双底 ≥3:1（1.4.11，选区可见边界）
                assertContrast(theme().getFocusRing(), dfb, "gantt selection ring (dark) vs fillBlank", 3f);
                assertContrast(theme().getFocusRing(), dfbase, "gantt selection ring (dark) vs fillBase", 3f);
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

        // ---- 拖拽调度（V2 备案兑现）：默认关零变化 / 光标三态 / 整体平移（拖动中预览）/
        //      端点单动 / 双越界钳制 / ESC 取消 / hover 抑制 / 中途关闸·换数据取消 /
        //      拖动中 resize 冻结比例尺（D11）/ 拖拽中移出层级·dispose·隐藏收口（D12）/ ESC 监听器零泄漏 ----
        final java.awt.Toolkit tk = java.awt.Toolkit.getDefaultToolkit();
        final int escBefore = tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length;
        final javax.swing.JFrame[] dgFrame = {null};
        final Throwable[] errDrag = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    dgFrame[0] = new javax.swing.JFrame("Gantt drag SC");
                    dgFrame[0].getContentPane().setLayout(null);
                    dgFrame[0].setSize(W + 60, HT + 60);
                    dgFrame[0].setVisible(true);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D1) 默认关闭 = 零行为变化：合成 press→drag→release 后数据不动、零回调、光标不动
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstGantt gz = new AstGantt();
                    gz.setGanttData(freshDragFixture(BASE));
                    gz.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gz);
                    assert !gz.isDragEnabled() : "拖拽默认关闭";
                    final int[] calls0 = {0};
                    gz.setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { calls0[0]++; }
                    });
                    final int cy0 = gz.bandTop() + ROW_H / 2;
                    final int bx0 = (int) Math.round(gz.xAt(BASE + H, W, labelW));
                    gz.dispatchEvent(new MouseEvent(gz, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx0, cy0, 1, false, MouseEvent.BUTTON1));
                    gz.dispatchEvent(new MouseEvent(gz, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx0 + 80, cy0, 1, false, MouseEvent.BUTTON1));
                    gz.dispatchEvent(new MouseEvent(gz, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bx0 + 80, cy0, 1, false, MouseEvent.BUTTON1));
                    assert gz.getGanttData().getBar(0, 0).getStartMs() == BASE
                            && gz.getGanttData().getBar(0, 0).getEndMs() == BASE + 2 * H
                            : "默认关闭不得写数据";
                    assert calls0[0] == 0 : "默认关闭不得触发回调";
                    assert gz.getCursor() == Cursor.getDefaultCursor() : "默认关闭光标不动";
                    assert !gz.isDragActive() : "默认关闭无拖拽状态";
                    dgFrame[0].getContentPane().remove(gz);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D2+D3) 光标三态 / 原地点击零提交 / 整体平移：拖动中预览（数据未写、像素随动）
            //      + 松开提交（起止同移、回调新旧值、像素随新值）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    final AstGantt gm = new AstGantt();
                    final GanttData fx = freshDragFixture(BASE);
                    gm.setGanttData(fx);
                    gm.setDragEnabled(true);
                    gm.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gm);
                    final int[] calls = {0};
                    final long[] got = new long[4];
                    final GanttBar[] gotBar = {null};
                    gm.setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) {
                            calls[0]++; got[0] = os; got[1] = oe; got[2] = ns; got[3] = ne; gotBar[0] = bar;
                        }
                    });
                    // 行 1 条（[BASE+1h, BASE+5h]，域内部条）——平移不改变全域极值，像素映射前后同源
                    final int cy1 = gm.bandTop() + ROW_H + ROW_H / 2;
                    final int bx = (int) Math.round(gm.xAt(BASE + 3 * H, W, labelW));
                    final int sx = (int) Math.round(gm.xAt(BASE + H, W, labelW));
                    final int ex = (int) Math.round(gm.xAt(BASE + 5 * H, W, labelW));
                    // 光标反馈：条身 MOVE / 左端 W / 右端 E / 空白默认
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, bx, cy1, 0, false));
                    assert gm.getCursor() == Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : "条身应 MOVE 光标";
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, sx + 1, cy1, 0, false));
                    assert gm.getCursor() == Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR) : "左端热区应 W_RESIZE 光标";
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, ex - 1, cy1, 0, false));
                    assert gm.getCursor() == Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR) : "右端热区应 E_RESIZE 光标";
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, 4, cy1, 0, false));
                    assert gm.getCursor() == Cursor.getDefaultCursor() : "标签列空白应默认光标";
                    // 原地点击（press=release 同点）：零位移 → 不提交不回调
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx, cy1, 1, false, MouseEvent.BUTTON1));
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bx, cy1, 1, false, MouseEvent.BUTTON1));
                    assert calls[0] == 0 && fx.getBar(1, 0).getStartMs() == BASE + H : "原地点击零提交零回调";
                    // 整体平移 +30px：拖动中预览不写数据，条实时跟随；松开提交起止同移
                    final long delta = gm.msAt(bx + 30, W, labelW) - gm.msAt(bx, W, labelW);
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx, cy1, 1, false, MouseEvent.BUTTON1));
                    assert gm.isDragActive() : "按下条身进入拖拽";
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx + 30, cy1, 1, false, MouseEvent.BUTTON1));
                    assert fx.getBar(1, 0).getStartMs() == BASE + H : "拖动中不得写数据（预览态）";
                    java.awt.image.BufferedImage pimg = gm.render();
                    int pv = -1;
                    for (int x = labelW + 2; x < W; x++) {
                        if (pixelClose(pimg.getRGB(x, cy1), gm.categoryColor(3), 10)) { pv = x; break; }
                    }
                    final int expPx = (int) Math.round(gm.xAt(BASE + H + delta, W, labelW));
                    assert pv > 0 && Math.abs(pv - expPx) <= 2
                            : "拖动中条应实时预览于 " + expPx + ", got " + pv;
                    gm.dispatchEvent(new MouseEvent(gm, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bx + 30, cy1, 1, false, MouseEvent.BUTTON1));
                    assert !gm.isDragActive() : "松开后拖拽结束";
                    GanttBar nb = fx.getBar(1, 0);
                    assert nb.getStartMs() == BASE + H + delta && nb.getEndMs() == BASE + 5 * H + delta
                            : "整体平移起止同移: " + nb.getStartMs() + "~" + nb.getEndMs();
                    assert "检验".equals(nb.getLabel()) && nb.getCategory() == 3 : "标签/类别保留";
                    assert fx.getBar(0, 0).getStartMs() == BASE
                            && fx.getBar(0, 1).getEndMs() == BASE + 6 * H : "他条不动";
                    assert calls[0] == 1 : "恰好一次回调, got " + calls[0];
                    assert got[0] == BASE + H && got[1] == BASE + 5 * H
                            && got[2] == nb.getStartMs() && got[3] == nb.getEndMs() : "回调新旧起止";
                    assert gotBar[0] == nb : "回调传提交后的新条实例";
                    java.awt.image.BufferedImage cimg = gm.render();
                    int cv = -1;
                    for (int x = labelW + 2; x < W; x++) {
                        if (pixelClose(cimg.getRGB(x, cy1), gm.categoryColor(3), 10)) { cv = x; break; }
                    }
                    assert cv > 0 && Math.abs(cv - expPx) <= 2 : "提交后条位置随新值移动";
                    dgFrame[0].getContentPane().remove(gm);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D4+D5+D6) 端点单动（右端只动终点）/ 左端最小宽钳制 / 整体双越界钳制（域界）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // D4：右端拖拽只动终点（行 1 条 +40px，未触域界）
                    AstGantt gr = new AstGantt();
                    GanttData fxr = freshDragFixture(BASE);
                    gr.setGanttData(fxr);
                    gr.setDragEnabled(true);
                    gr.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gr);
                    final long[] gotr = new long[4];
                    final int[] callsR = {0};
                    gr.setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) {
                            callsR[0]++; gotr[0] = os; gotr[1] = oe; gotr[2] = ns; gotr[3] = ne;
                        }
                    });
                    final int cy1 = gr.bandTop() + ROW_H + ROW_H / 2;
                    final int exr = (int) Math.round(gr.xAt(BASE + 5 * H, W, labelW));
                    gr.dispatchEvent(new MouseEvent(gr, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, exr - 2, cy1, 1, false, MouseEvent.BUTTON1));
                    gr.dispatchEvent(new MouseEvent(gr, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, exr - 2 + 40, cy1, 1, false, MouseEvent.BUTTON1));
                    gr.dispatchEvent(new MouseEvent(gr, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, exr - 2 + 40, cy1, 1, false, MouseEvent.BUTTON1));
                    final long expEndR = gr.msAt(exr - 2 + 40, W, labelW);
                    assert fxr.getBar(1, 0).getStartMs() == BASE + H : "右端拖拽起点不动";
                    assert fxr.getBar(1, 0).getEndMs() == expEndR
                            : "右端拖拽终点随拖点: " + fxr.getBar(1, 0).getEndMs() + " exp=" + expEndR;
                    assert callsR[0] == 1 && gotr[1] == BASE + 5 * H && gotr[3] == expEndR : "端点回调新旧值";
                    dgFrame[0].getContentPane().remove(gr);

                    // D5：左端拖过条自身终点 → 钳到 end-1（最小条长 1ms，GanttBar 契约）
                    AstGantt gl = new AstGantt();
                    GanttData fxl = freshDragFixture(BASE);
                    gl.setGanttData(fxl);
                    gl.setDragEnabled(true);
                    gl.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gl);
                    final int cy1l = gl.bandTop() + ROW_H + ROW_H / 2;
                    final int sxl = (int) Math.round(gl.xAt(BASE + H, W, labelW));
                    final int exl = (int) Math.round(gl.xAt(BASE + 5 * H, W, labelW));
                    gl.dispatchEvent(new MouseEvent(gl, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, sxl + 2, cy1l, 1, false, MouseEvent.BUTTON1));
                    gl.dispatchEvent(new MouseEvent(gl, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, exl + 120, cy1l, 1, false, MouseEvent.BUTTON1));
                    gl.dispatchEvent(new MouseEvent(gl, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, exl + 120, cy1l, 1, false, MouseEvent.BUTTON1));
                    assert fxl.getBar(1, 0).getStartMs() == BASE + 5 * H - 1
                            : "左端拖过终点应钳到 end-1, got " + fxl.getBar(1, 0).getStartMs();
                    assert fxl.getBar(1, 0).getEndMs() == BASE + 5 * H : "左端拖拽终点不动";
                    assert fxl.getBar(1, 0).getEndMs() - fxl.getBar(1, 0).getStartMs() == 1 : "最小条长 1ms";
                    dgFrame[0].getContentPane().remove(gl);

                    // D6a：整体右越界 → 终点钳到域上界（按下时刻的 domain，条宽保持）
                    AstGantt gc = new AstGantt();
                    GanttData fxc = freshDragFixture(BASE);
                    gc.setGanttData(fxc);
                    gc.setDragEnabled(true);
                    gc.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gc);
                    final double[] dm = gc.domain(); // 拖拽前的域界（钳制目标）
                    final int cy0c = gc.bandTop() + ROW_H / 2;
                    final int bxc = (int) Math.round(gc.xAt(BASE + H, W, labelW));
                    gc.dispatchEvent(new MouseEvent(gc, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxc, cy0c, 1, false, MouseEvent.BUTTON1));
                    gc.dispatchEvent(new MouseEvent(gc, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, W + 500, cy0c, 1, false, MouseEvent.BUTTON1));
                    gc.dispatchEvent(new MouseEvent(gc, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, W + 500, cy0c, 1, false, MouseEvent.BUTTON1));
                    assert fxc.getBar(0, 0).getEndMs() == Math.round(dm[1])
                            : "右越界终点钳到域上界, got " + fxc.getBar(0, 0).getEndMs() + " exp=" + Math.round(dm[1]);
                    assert fxc.getBar(0, 0).getEndMs() - fxc.getBar(0, 0).getStartMs() == 2 * H : "整体平移条宽保持";
                    dgFrame[0].getContentPane().remove(gc);

                    // D6b：整体左越界 → 起点钳到域下界
                    AstGantt gcl = new AstGantt();
                    GanttData fxcl = freshDragFixture(BASE);
                    gcl.setGanttData(fxcl);
                    gcl.setDragEnabled(true);
                    gcl.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gcl);
                    final int cy0l = gcl.bandTop() + ROW_H / 2;
                    final int bxl = (int) Math.round(gcl.xAt(BASE + H, W, labelW));
                    gcl.dispatchEvent(new MouseEvent(gcl, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxl, cy0l, 1, false, MouseEvent.BUTTON1));
                    gcl.dispatchEvent(new MouseEvent(gcl, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, -500, cy0l, 1, false, MouseEvent.BUTTON1));
                    gcl.dispatchEvent(new MouseEvent(gcl, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, -500, cy0l, 1, false, MouseEvent.BUTTON1));
                    assert fxcl.getBar(0, 0).getStartMs() == Math.round(dm[0])
                            : "左越界起点钳到域下界, got " + fxcl.getBar(0, 0).getStartMs() + " exp=" + Math.round(dm[0]);
                    assert fxcl.getBar(0, 0).getEndMs() - fxcl.getBar(0, 0).getStartMs() == 2 * H : "钳制后条宽保持";
                    dgFrame[0].getContentPane().remove(gcl);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D7) ESC 取消：press→drag→Esc → 值还原、无回调、像素回原位（KeyEvent 经系统事件队列
            //      真分发路径命中 Toolkit KEY_EVENT_MASK 监听——AnimatedPopup Phase 3.5 同款）
            final AstGantt[] ge = {null};
            final GanttData[] fxe = {null};
            final int[] callsE = {0};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    ge[0] = new AstGantt();
                    fxe[0] = freshDragFixture(BASE);
                    ge[0].setGanttData(fxe[0]);
                    ge[0].setDragEnabled(true);
                    ge[0].setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(ge[0]);
                    ge[0].setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { callsE[0]++; }
                    });
                    final int cy1e = ge[0].bandTop() + ROW_H + ROW_H / 2;
                    final int bxe = (int) Math.round(ge[0].xAt(BASE + 3 * H, W, labelW));
                    ge[0].dispatchEvent(new MouseEvent(ge[0], MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxe, cy1e, 1, false, MouseEvent.BUTTON1));
                    ge[0].dispatchEvent(new MouseEvent(ge[0], MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxe + 60, cy1e, 1, false, MouseEvent.BUTTON1));
                    assert ge[0].isDragActive() : "Esc 前应处于拖拽中";
                } catch (Throwable t) { errDrag[0] = t; }
            }});
            try {
                tk.getSystemEventQueue().postEvent(new KeyEvent(dgFrame[0], KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, (char) KeyEvent.VK_ESCAPE));
                Thread.sleep(150);   // 队列分发 + cancelDrag 同步完成余量
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            } catch (Exception e) { throw new RuntimeException(e); }
            // 自适应回退：无焦点窗口的合成 KeyEvent 在 macOS 不经 Toolkit 监听器分发
            //（Windows 正常派发），投递超时后直接喂监听器走同一分支逻辑
            if (ge[0] != null && ge[0].isDragActive()) {
                System.err.println("[AstGantt] 自检降级：ESC 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直喂 escListener");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    ge[0].escListenerForTest().eventDispatched(new KeyEvent(dgFrame[0], KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, (char) KeyEvent.VK_ESCAPE));
                }});
            }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert !ge[0].isDragActive() : "Esc 后拖拽应已取消";
                    assert fxe[0].getBar(1, 0).getStartMs() == BASE + H
                            && fxe[0].getBar(1, 0).getEndMs() == BASE + 5 * H : "Esc 后数据应还原";
                    assert callsE[0] == 0 : "Esc 取消不得回调";
                    java.awt.image.BufferedImage eimg = ge[0].render();
                    final int cy1e = ge[0].bandTop() + ROW_H + ROW_H / 2;
                    final int sxe = (int) Math.round(ge[0].xAt(BASE + H, W, labelW));
                    int ev = -1;
                    for (int x = labelW + 2; x < W; x++) {
                        if (pixelClose(eimg.getRGB(x, cy1e), ge[0].categoryColor(3), 10)) { ev = x; break; }
                    }
                    assert ev > 0 && Math.abs(ev - sxe) <= 2 : "Esc 后条应回原位像素";
                    dgFrame[0].getContentPane().remove(ge[0]);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D8) hover 气泡抑制：move 臂定时器 → press 即消 → 定时器期满也不出泡
            final AstGantt[] gh = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    gh[0] = new AstGantt();
                    gh[0].setGanttData(freshDragFixture(BASE));
                    gh[0].setDragEnabled(true);
                    gh[0].setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gh[0]);
                    final int cy1h = gh[0].bandTop() + ROW_H + ROW_H / 2;
                    final int bxh = (int) Math.round(gh[0].xAt(BASE + 3 * H, W, labelW));
                    gh[0].dispatchEvent(new MouseEvent(gh[0], MouseEvent.MOUSE_MOVED,
                            System.currentTimeMillis(), 0, bxh, cy1h, 0, false));
                    gh[0].dispatchEvent(new MouseEvent(gh[0], MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxh, cy1h, 1, false, MouseEvent.BUTTON1));
                    assert gh[0].isDragActive() : "press 后拖拽进行中";
                } catch (Throwable t) { errDrag[0] = t; }
            }});
            try { Thread.sleep(500); } catch (InterruptedException e) { throw new RuntimeException(e); }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert !gh[0].isBarHover() : "拖拽期间 hover 气泡应被抑制";
                    gh[0].dispatchEvent(new MouseEvent(gh[0], MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0,
                            (int) Math.round(gh[0].xAt(BASE + 3 * H, W, labelW)),
                            gh[0].bandTop() + ROW_H + ROW_H / 2, 1, false, MouseEvent.BUTTON1));
                    dgFrame[0].getContentPane().remove(gh[0]);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D9+D10) 中途关闸取消 / 中途换数据取消（AstFunnel 监听器泄漏教训的解挂口径）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstGantt gd = new AstGantt();
                    GanttData fxd = freshDragFixture(BASE);
                    gd.setGanttData(fxd);
                    gd.setDragEnabled(true);
                    gd.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gd);
                    final int[] callsD = {0};
                    gd.setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { callsD[0]++; }
                    });
                    final int cy1d = gd.bandTop() + ROW_H + ROW_H / 2;
                    final int bxd = (int) Math.round(gd.xAt(BASE + 3 * H, W, labelW));
                    gd.dispatchEvent(new MouseEvent(gd, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxd, cy1d, 1, false, MouseEvent.BUTTON1));
                    gd.dispatchEvent(new MouseEvent(gd, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxd + 60, cy1d, 1, false, MouseEvent.BUTTON1));
                    gd.setDragEnabled(false); // 拖拽中途关闸
                    assert !gd.isDragActive() : "中途关闸应取消拖拽";
                    assert fxd.getBar(1, 0).getStartMs() == BASE + H : "中途关闸不提交";
                    assert callsD[0] == 0 : "中途关闸不回调";
                    assert gd.getCursor() == Cursor.getDefaultCursor() : "关闸后光标还原";
                    gd.dispatchEvent(new MouseEvent(gd, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bxd + 60, cy1d, 1, false, MouseEvent.BUTTON1));
                    assert fxd.getBar(1, 0).getStartMs() == BASE + H : "关闸后的 release 不得提交";
                    dgFrame[0].getContentPane().remove(gd);

                    AstGantt gs = new AstGantt();
                    GanttData fxs = freshDragFixture(BASE);
                    gs.setGanttData(fxs);
                    gs.setDragEnabled(true);
                    gs.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(gs);
                    final int[] callsS = {0};
                    gs.setScheduleListener(new ScheduleListener() {
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { callsS[0]++; }
                    });
                    final int cy1s = gs.bandTop() + ROW_H + ROW_H / 2;
                    final int bxs = (int) Math.round(gs.xAt(BASE + 3 * H, W, labelW));
                    gs.dispatchEvent(new MouseEvent(gs, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxs, cy1s, 1, false, MouseEvent.BUTTON1));
                    gs.dispatchEvent(new MouseEvent(gs, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxs + 60, cy1s, 1, false, MouseEvent.BUTTON1));
                    gs.setGanttData(freshDragFixture(BASE)); // 拖拽中途换数据 → 索引失效须取消
                    assert !gs.isDragActive() : "中途换数据应取消拖拽";
                    assert fxs.getBar(1, 0).getStartMs() == BASE + H : "旧数据对象不被写入";
                    assert callsS[0] == 0 : "中途换数据不回调";
                    gs.dispatchEvent(new MouseEvent(gs, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bxs + 60, cy1s, 1, false, MouseEvent.BUTTON1));
                    dgFrame[0].getContentPane().remove(gs);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D11) 拖拽中组件变窄（分割面板拖动语义，复审 P2——resize 基准失真）：
            //      位移换算冻结按下时刻比例尺——不冻结时 curMs 按新宽度换算，两次比例尺
            //      不同 → shift 失真、条预览跳变；冻结后预览与提交像素均与手算一致
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstGantt grz = new AstGantt();
                    GanttData fxz = freshDragFixture(BASE);
                    grz.setGanttData(fxz);
                    grz.setDragEnabled(true);
                    grz.setBounds(30, 30, W, HT);
                    dgFrame[0].getContentPane().add(grz);
                    final int cy1z = grz.bandTop() + ROW_H + ROW_H / 2;
                    final int bxz = (int) Math.round(grz.xAt(BASE + 3 * H, W, labelW));
                    grz.dispatchEvent(new MouseEvent(grz, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxz, cy1z, 1, false, MouseEvent.BUTTON1));
                    assert grz.isDragActive() : "resize 用例：按下条身进入拖拽";
                    final int W2 = W - 140;
                    grz.setSize(W2, HT); // 拖动中途变窄（实时几何 ≠ 按下几何）
                    grz.dispatchEvent(new MouseEvent(grz, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxz + 30, cy1z, 1, false, MouseEvent.BUTTON1));
                    assert fxz.getBar(1, 0).getStartMs() == BASE + H : "拖动中不得写数据（预览态）";
                    // 手算（冻结比例尺 = 按下时刻几何 W/labelW）：30px 位移 → deltaZ；
                    // 预览像素按当前（窄）几何渲染 → 期望 x = xAt(BASE+H+deltaZ, W2)
                    final long deltaZ = grz.msAt(bxz + 30, W, labelW) - grz.msAt(bxz, W, labelW);
                    final int labelW2 = grz.labelColumnWidth(W2);
                    final int expPxZ = (int) Math.round(grz.xAt(BASE + H + deltaZ, W2, labelW2));
                    java.awt.image.BufferedImage zimg = grz.render();
                    int zv = -1;
                    for (int x = labelW2 + 2; x < W2; x++) {
                        if (pixelClose(zimg.getRGB(x, cy1z), grz.categoryColor(3), 10)) { zv = x; break; }
                    }
                    assert zv > 0 && Math.abs(zv - expPxZ) <= 2
                            : "变窄后预览应按冻结比例尺计算于 " + expPxZ + "（不跳变）, got " + zv;
                    grz.dispatchEvent(new MouseEvent(grz, MouseEvent.MOUSE_RELEASED,
                            System.currentTimeMillis(), 0, bxz + 30, cy1z, 1, false, MouseEvent.BUTTON1));
                    GanttBar nbz = fxz.getBar(1, 0);
                    assert nbz.getStartMs() == BASE + H + deltaZ && nbz.getEndMs() == BASE + 5 * H + deltaZ
                            : "提交值须按冻结比例尺: " + nbz.getStartMs() + "~" + nbz.getEndMs()
                                    + " exp=" + (BASE + H + deltaZ) + "~" + (BASE + 5 * H + deltaZ);
                    java.awt.image.BufferedImage zcimg = grz.render();
                    int zcv = -1;
                    for (int x = labelW2 + 2; x < W2; x++) {
                        if (pixelClose(zcimg.getRGB(x, cy1z), grz.categoryColor(3), 10)) { zcv = x; break; }
                    }
                    assert zcv > 0 && Math.abs(zcv - expPxZ) <= 2 : "提交后像素与冻结手算一致";
                    dgFrame[0].getContentPane().remove(grz);
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // (D12) 拖拽中宿主移出层级 / 整窗 dispose / 隐藏（复审 P2——ESC 监听器泄漏）：
            //      双保险 = removeNotify→cancelDrag（容器 remove 与 dispose 均触发）+
            //      监听器 !isShowing 自愈（隐藏不触发 removeNotify，任一事件到达即收口）
            final AstGantt[] gdc = {null};
            final javax.swing.JFrame[] rf3 = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // ①a 容器 remove → removeNotify → cancelDrag（摘监听 + 拖拽取消）
                    javax.swing.JFrame rf = new javax.swing.JFrame("Gantt drag remove SC");
                    rf.getContentPane().setLayout(null);
                    rf.setSize(W + 60, HT + 60);
                    rf.setVisible(true);
                    AstGantt ga = new AstGantt();
                    ga.setGanttData(freshDragFixture(BASE));
                    ga.setDragEnabled(true);
                    ga.setBounds(30, 30, W, HT);
                    rf.getContentPane().add(ga);
                    final int cya = ga.bandTop() + ROW_H + ROW_H / 2;
                    final int bxa = (int) Math.round(ga.xAt(BASE + 3 * H, W, labelW));
                    ga.dispatchEvent(new MouseEvent(ga, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxa, cya, 1, false, MouseEvent.BUTTON1));
                    ga.dispatchEvent(new MouseEvent(ga, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxa + 60, cya, 1, false, MouseEvent.BUTTON1));
                    assert ga.isDragActive() : "移除用例：拖拽进行中";
                    assert tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore + 1
                            : "拖拽期 ESC 监听器应恰挂一条（+1）";
                    rf.getContentPane().remove(ga); // 移出显示层级
                    assert !ga.isDragActive() : "移出层级应经 removeNotify 取消拖拽";
                    assert tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore
                            : "移出层级后 ESC 监听器必须摘除（removeNotify 路径）";
                    rf.dispose();

                    // ①b 整窗 dispose（removeNotify 级联到全部子组件）
                    javax.swing.JFrame rf2 = new javax.swing.JFrame("Gantt drag dispose SC");
                    rf2.getContentPane().setLayout(null);
                    rf2.setSize(W + 60, HT + 60);
                    rf2.setVisible(true);
                    AstGantt gb = new AstGantt();
                    GanttData fxb = freshDragFixture(BASE);
                    gb.setGanttData(fxb);
                    gb.setDragEnabled(true);
                    gb.setBounds(30, 30, W, HT);
                    rf2.getContentPane().add(gb);
                    final int cyb = gb.bandTop() + ROW_H + ROW_H / 2;
                    final int bxb = (int) Math.round(gb.xAt(BASE + 3 * H, W, labelW));
                    gb.dispatchEvent(new MouseEvent(gb, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxb, cyb, 1, false, MouseEvent.BUTTON1));
                    gb.dispatchEvent(new MouseEvent(gb, MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxb + 60, cyb, 1, false, MouseEvent.BUTTON1));
                    assert gb.isDragActive() && tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore + 1
                            : "dispose 用例：拖拽进行中且监听器在挂";
                    rf2.dispose(); // 拖拽未松开时 dispose 宿主 → 无 release、无 ESC 可达
                    assert !gb.isDragActive() : "宿主 dispose 应经 removeNotify 取消拖拽";
                    assert fxb.getBar(1, 0).getStartMs() == BASE + H : "dispose 取消不写数据";
                    assert tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore
                            : "宿主 dispose 后 ESC 监听器必须摘除（进程级零泄漏）";

                    // ② 监听器自愈：窗口隐藏（isShowing false 且不触发 removeNotify）
                    rf3[0] = new javax.swing.JFrame("Gantt drag hide SC");
                    rf3[0].getContentPane().setLayout(null);
                    rf3[0].setSize(W + 60, HT + 60);
                    rf3[0].setVisible(true);
                    gdc[0] = new AstGantt();
                    gdc[0].setGanttData(freshDragFixture(BASE));
                    gdc[0].setDragEnabled(true);
                    gdc[0].setBounds(30, 30, W, HT);
                    rf3[0].getContentPane().add(gdc[0]);
                    final int cyc = gdc[0].bandTop() + ROW_H + ROW_H / 2;
                    final int bxc = (int) Math.round(gdc[0].xAt(BASE + 3 * H, W, labelW));
                    gdc[0].dispatchEvent(new MouseEvent(gdc[0], MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxc, cyc, 1, false, MouseEvent.BUTTON1));
                    gdc[0].dispatchEvent(new MouseEvent(gdc[0], MouseEvent.MOUSE_DRAGGED,
                            System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bxc + 60, cyc, 1, false, MouseEvent.BUTTON1));
                    assert gdc[0].isDragActive() && tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore + 1
                            : "自愈用例：拖拽进行中且监听器在挂";
                    rf3[0].setVisible(false); // 隐藏不触发 removeNotify——只剩监听器自愈一路
                    assert gdc[0].isDragActive() : "隐藏瞬间尚无事件到达，拖拽态仍在（待自愈）";
                } catch (Throwable t) { errDrag[0] = t; }
            }});
            try {
                // 非 ESC 键（VK_F2）经系统事件队列真分发 → 监听器首行 !isShowing 守卫收口
                //（证明自愈先于 ESC 键判定——事件本身不携带取消语义）
                tk.getSystemEventQueue().postEvent(new KeyEvent(dgFrame[0], KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_F2, (char) KeyEvent.VK_F2));
                Thread.sleep(150);   // 队列分发 + endDragState 同步完成余量（D7 同式）
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            } catch (Exception e) { throw new RuntimeException(e); }
            // 自适应回退（D7 同因）：投递未达时直喂监听器，!isShowing 自愈守卫照常受测
            if (gdc[0] != null && gdc[0].isDragActive()) {
                System.err.println("[AstGantt] 自检降级：F2 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直喂 escListener");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    gdc[0].escListenerForTest().eventDispatched(new KeyEvent(dgFrame[0], KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_F2, (char) KeyEvent.VK_F2));
                }});
            }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    if (gdc[0] != null) { // 前置用例失败时不叠加 NPE（错误归因首个断言）
                        assert !gdc[0].isDragActive() : "隐藏后任一事件到达应自愈取消拖拽";
                        assert tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore
                                : "自愈路径后 ESC 监听器必须摘除（监听器自愈路径）";
                    }
                    if (rf3[0] != null) rf3[0].dispose();
                } catch (Throwable t) { errDrag[0] = t; }
            }});

            // ESC 监听器零泄漏：拖拽期挂/结束摘（含取消路径），全部用例后 KEY_EVENT_MASK 计数复原
            assert tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length == escBefore
                    : "ESC 监听器必须随拖拽结束摘除（AstFunnel 监听器泄漏教训）, actual="
                      + tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK).length
                      + " escBefore=" + escBefore
                      + " listeners=" + java.util.Arrays.toString(
                          tk.getAWTEventListeners(java.awt.AWTEvent.KEY_EVENT_MASK));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    ganttPopup.setVisible(false); // 共享弹层收尾（防 JVM 挂住，hover 节同款）
                    assert ganttPopup.getParent() == null : "共享气泡弹层自检后必须脱离层级";
                    if (dgFrame[0] != null) dgFrame[0].dispose();
                } catch (Throwable t) { errDrag[0] = t; }
            }});
        } catch (Throwable t) { errDrag[0] = t; }
        if (errDrag[0] != null) throw new RuntimeException(errDrag[0]);

        // ---- A5：调度提交回调多播（scheduleListener；样板同 AstInputNumber；触发走拖拽用户路径）----
        final javax.swing.JFrame[] a5Frame = {null};
        final Throwable[] a5Err = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    a5Frame[0] = new javax.swing.JFrame("Gantt A5 SC");
                    a5Frame[0].getContentPane().setLayout(null);
                    a5Frame[0].setSize(W + 60, HT + 60);
                    a5Frame[0].setVisible(true);
                } catch (Throwable t) { a5Err[0] = t; }
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    final AstGantt g5 = new AstGantt();
                    final GanttData fx5 = freshDragFixture(BASE);
                    g5.setGanttData(fx5);
                    g5.setDragEnabled(true);
                    g5.setBounds(30, 30, W, HT);
                    a5Frame[0].getContentPane().add(g5);
                    final java.util.List<String> a5order = new java.util.ArrayList<String>();
                    final ScheduleListener a5l1 = new ScheduleListener() {
                        /** 收听。 */
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { a5order.add("一:" + ns + "-" + ne); }
                    };
                    final ScheduleListener a5l2 = new ScheduleListener() {
                        /** 收听。 */
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { a5order.add("二:" + ns + "-" + ne); }
                    };
                    g5.addScheduleListener(a5l1);
                    g5.addScheduleListener(a5l2);
                    // ① 双监听按注册序都触发（+ 移动真提交：负载=数据写入值）
                    long[] nse = a5DragMoveOnce(g5, 20);
                    assert nse[0] != BASE + H : "① 前提：拖拽确已移动条（提交值≠原值）, got " + nse[0];
                    assert a5order.equals(java.util.Arrays.asList(
                            "一:" + nse[0] + "-" + nse[1], "二:" + nse[0] + "-" + nse[1]))
                            : "① 双监听注册序触发: " + a5order;
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                    a5order.clear();
                    g5.removeScheduleListener(a5l1);
                    g5.removeScheduleListener(a5l1);
                    g5.removeScheduleListener(null);
                    g5.removeScheduleListener(new ScheduleListener() {
                        /** 未注册探针。 */
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { }
                    });
                    long[] nse2 = a5DragMoveOnce(g5, 20);
                    assert a5order.equals(java.util.Arrays.asList("二:" + nse2[0] + "-" + nse2[1]))
                            : "③ remove 幂等后仅 l2: " + a5order;
                    // ④ add(null) IAE
                    boolean a5threw = false;
                    try { g5.addScheduleListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
                    assert a5threw : "④ addScheduleListener(null) 应抛 IAE";
                    // ⑤ 旧 setter 回归：null 清除（原行为原样，Gantt 语义 null=清除非 IAE）→ 仅多播；
                    //    再设 legacy → legacy 先/多播后
                    g5.setScheduleListener(null);
                    a5order.clear();
                    long[] nse3 = a5DragMoveOnce(g5, 20);
                    assert a5order.equals(java.util.Arrays.asList("二:" + nse3[0] + "-" + nse3[1]))
                            : "⑤ 旧 setter null 清除后仅多播: " + a5order;
                    g5.setScheduleListener(new ScheduleListener() {
                        /** 收听。 */
                        public void onScheduled(GanttBar bar, long os, long oe, long ns, long ne) { a5order.add("旧:" + ns + "-" + ne); }
                    });
                    a5order.clear();
                    long[] nse4 = a5DragMoveOnce(g5, 20);
                    assert a5order.equals(java.util.Arrays.asList(
                            "旧:" + nse4[0] + "-" + nse4[1], "二:" + nse4[0] + "-" + nse4[1]))
                            : "⑤ legacy 先/多播后: " + a5order;
                } catch (Throwable t) { a5Err[0] = t; }
            }});
        } catch (Throwable t) { a5Err[0] = t; }
        finally {
            try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (a5Frame[0] != null) a5Frame[0].dispose();
            }}); } catch (Throwable ignore) { }
        }
        if (a5Err[0] != null) throw new RuntimeException(a5Err[0]);

        // ---- W15-T5：条选择三件（行优先展平索引 / focusRing 选中环像素 / IOOBE）+
        //      滚动定位两件（组件坐标 bounds / 视口滚动）+ setTimeRange 显式窗口
        //      （覆盖派生 / 越界条渲染裁剪 + bounds 值钳制 / IAE / 跨 setGanttData 持续）----
        final Color ringInk = theme().getFocusRing();
        // 选中环墨 1.4.11：环外缘即选区可见边界——对行底双底（fillBlank / 斑马 fillBase）
        // ≥3:1；环内缘贴条墨不作为对比基准（指示由外缘承担，AstCascader W3-3b 同视觉语言）
        assertContrast(ringInk, fb, "gantt selection ring vs fillBlank", 3f);
        assertContrast(ringInk, fbase, "gantt selection ring vs fillBase", 3f);
        final AstGantt gs = new AstGantt();
        gs.setGanttData(freshDragFixture(BASE));
        gs.setSize(W, HT);
        assert gs.getSelectedBar() == -1 : "默认无选中";
        gs.clearSelection();
        assert gs.getSelectedBar() == -1 : "未选中态 clearSelection 幂等";
        boolean selThrew = false;
        try { gs.setSelectedBar(3); }
        catch (IndexOutOfBoundsException e) { selThrew = e.getMessage().contains("3"); }
        assert selThrew : "选中越界（idx=total=3）应 IOOBE 附值";
        selThrew = false;
        try { gs.setSelectedBar(-2); } catch (IndexOutOfBoundsException e) { selThrew = true; }
        assert selThrew : "选中负索引（非 -1）应 IOOBE";
        selThrew = false;
        AstGantt gEmpty = new AstGantt();   // 无数据：条总数 0 → 任意 idx 越界
        try { gEmpty.getBarBounds(0); } catch (IndexOutOfBoundsException e) { selThrew = true; }
        assert selThrew : "getBarBounds 越界应 IOOBE（无数据总数 0）";
        selThrew = false;
        try { gEmpty.scrollToBar(0); } catch (IndexOutOfBoundsException e) { selThrew = true; }
        assert selThrew : "scrollToBar 越界应 IOOBE（无数据总数 0；无视口不掩盖索引校验）";
        selThrew = false;
        try { gs.getBarBounds(3); } catch (IndexOutOfBoundsException e) { selThrew = true; }
        assert selThrew : "getBarBounds 越界应 IOOBE（idx=total=3）";
        // setSelectedBar(1)：展平 1 = 行 0 条 1（「加工」，行优先展平语义）→ 左缘环
        assert !pixelClose(g.render().getRGB(expE1 - 3, rowCY0), ringInk, 12)
                : "选中前环位应为条墨非环墨";
        gs.setSelectedBar(1);
        assert gs.getSelectedBar() == 1 : "getSelectedBar 读回";
        java.awt.image.BufferedImage simg1 = gs.render();
        assert pixelClose(simg1.getRGB(expE1 - 3, rowCY0), ringInk, 12)
                : "选中条应绘 focusRing 外扩环, px=" + Integer.toHexString(simg1.getRGB(expE1 - 3, rowCY0));
        // setSelectedBar(2)：展平 2 = 行 1 条 0（跨行——行优先）→ 行 1 条左缘环
        gs.setSelectedBar(2);
        java.awt.image.BufferedImage simg2 = gs.render();
        assert pixelClose(simg2.getRGB(expS3 - 3, rowCY1), ringInk, 12)
                : "换选行 1 条环应随动, px=" + Integer.toHexString(simg2.getRGB(expS3 - 3, rowCY1));
        assert !pixelClose(simg2.getRGB(expE1 - 3, rowCY0), ringInk, 12) : "旧条环应消失（单选）";
        gs.clearSelection();
        assert gs.getSelectedBar() == -1 : "clearSelection 清";
        assert !pixelClose(gs.render().getRGB(expS3 - 3, rowCY1), ringInk, 12) : "清除后环应消失";
        // 换数据索引维护：同形数据选中保留；越新数据总数自动清除（同拖拽取消索引失效口径）
        gs.setSelectedBar(2);
        gs.setGanttData(fix);
        assert gs.getSelectedBar() == 2 : "同形换数据选中保留";
        java.util.List<GanttBar> rowOnlyA = new java.util.ArrayList<GanttBar>();
        rowOnlyA.add(new GanttBar(BASE, BASE + 2 * H, "备料", 1));
        java.util.List<java.util.List<GanttBar>> rowsOnlyA =
                new java.util.ArrayList<java.util.List<GanttBar>>();
        rowsOnlyA.add(rowOnlyA);
        gs.setGanttData(new GanttData(java.util.Arrays.asList("M1"), rowsOnlyA));
        assert gs.getSelectedBar() == -1 : "换数据越新条总数应自动清除选中";
        // getBarBounds（派生域）：组件坐标可视矩形（与 paint 同源 barRect）
        java.awt.Rectangle bb0 = g.getBarBounds(0);
        assert bb0.x == expS1 && bb0.x + bb0.width == expE1
                : "bounds(0) 应为条 1 可视矩形（组件坐标）, got " + bb0 + " exp [" + expS1 + "," + expE1 + "]";
        assert bb0.y == top + BAR_V_INSET && bb0.height == ROW_H - 2 * BAR_V_INSET : "bounds 行几何";
        assert g.getBarBounds(2).y == top + ROW_H + BAR_V_INSET : "bounds(2) 行 1（展平行优先）";
        // scrollToBar（真窗 + JScrollPane 视口）：末条在折叠下方 → 视口下移 + 整条入视口
        final javax.swing.JFrame[] scFrame = {null};
        final javax.swing.JScrollPane[] scPane = {null};
        final AstGantt[] scGantt = {null};
        final Throwable[] scErr = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.JFrame f = new javax.swing.JFrame("Gantt scroll SC");
                    f.getContentPane().setLayout(null);
                    AstGantt vg = new AstGantt();
                    vg.setGanttData(freshDragFixture(BASE));
                    javax.swing.JScrollPane vsp = new javax.swing.JScrollPane(vg);
                    vsp.setBounds(0, 0, 300, 70);   // 视口 < 行 1 条底 → 末条折叠下方
                    f.getContentPane().add(vsp);
                    f.setSize(360, 160);
                    f.setVisible(true);
                    scFrame[0] = f;
                    scPane[0] = vsp;
                    scGantt[0] = vg;
                } catch (Throwable t) { scErr[0] = t; }
            }});
            for (int i = 0; i < 50 && (scPane[0] == null
                    || scPane[0].getViewport().getViewRect().height <= 0); i++) {
                AstChart.pumpEdt(); AstChart.nap(20);
            }
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert scPane[0] != null && scGantt[0] != null : "滚动宿主窗应已建";
                    java.awt.Rectangle vr0 = scPane[0].getViewport().getViewRect();
                    assert vr0.height > 0 : "视口应已布局";
                    assert vr0.y == 0 : "前提：视口初始应在顶, got " + vr0;
                    java.awt.Rectangle br2 = scGantt[0].getBarBounds(2);
                    assert br2.y + br2.height > vr0.y + vr0.height
                            : "前提：末条应在折叠下方, br=" + br2 + " viewRect=" + vr0;
                    scGantt[0].scrollToBar(2);
                    java.awt.Rectangle vr1 = scPane[0].getViewport().getViewRect();
                    assert vr1.y > 0 : "scrollToBar(末条) 视口应下移, got " + vr1;
                    java.awt.Rectangle inter = vr1.intersection(br2);
                    assert inter.height == br2.height && inter.width > 0
                            : "滚动后末条应纵向整条入视口, view=" + vr1 + " br=" + br2;
                    // 无视口 no-op：裸组件 scrollToBar 不抛（scrollRectToVisible 父链终止）
                    AstGantt bare = new AstGantt();
                    bare.setGanttData(freshDragFixture(BASE));
                    bare.setSize(W, HT);
                    bare.scrollToBar(1);
                } catch (Throwable t) { scErr[0] = t; } finally {
                    if (scFrame[0] != null) scFrame[0].dispose();
                }
            }});
        } catch (Throwable t) { scErr[0] = t; }
        if (scErr[0] != null) throw new RuntimeException(scErr[0]);
        // setTimeRange 显式窗口：覆盖派生域（原样无 ±5% 边距）/ 越界条渲染裁剪 +
        // bounds 值钳制（同源 barRect）/ 完全越界空矩形 / IAE / 跨 setGanttData 持续
        AstGantt gw = new AstGantt();
        gw.setGanttData(freshDragFixture(BASE));
        gw.setSize(W, HT);
        boolean trThrew = false;
        try { gw.setTimeRange(BASE + 3 * H, BASE + 3 * H); }
        catch (IllegalArgumentException e) { trThrew = e.getMessage().contains(String.valueOf(BASE + 3 * H)); }
        assert trThrew : "start == end 应 IAE 附值";
        trThrew = false;
        try { gw.setTimeRange(BASE + 4 * H, BASE + 3 * H); }
        catch (IllegalArgumentException e) { trThrew = true; }
        assert trThrew : "start > end 应 IAE";
        final long wS = BASE + 5 * H / 2, wE = BASE + 11 * H / 2;   // 窗口 [2.5H, 5.5H]
        gw.setTimeRange(wS, wE);
        double[] dw = gw.domain();
        assert Math.round(dw[0]) == wS && Math.round(dw[1]) == wE
                : "显式窗口应覆盖派生域且原样（无 ±5% 边距）, got "
                        + Math.round(dw[0]) + "~" + Math.round(dw[1]) + " exp " + wS + "~" + wE;
        gw.setGanttData(freshDragFixture(BASE));   // 换数据窗口持续（ChartZoom.setRange 先例）
        dw = gw.domain();
        assert Math.round(dw[0]) == wS && Math.round(dw[1]) == wE : "显式窗口跨 setGanttData 持续";
        java.awt.image.BufferedImage wimg = gw.render();
        final int xEnd3w = (int) Math.round(gw.xAt(BASE + 5 * H, W, labelW));
        assert xEnd3w < W : "前提：行 1 条终点应映射在窗内（右缘内收）";
        // 渲染裁剪：行 1 条（[1H,5H]）起点越窗（2.5H）→ 从绘图区左缘起绘，不渗标签列
        assert pixelClose(wimg.getRGB(labelW + 2, rowCY1), cat3, 10) : "窗口左裁条应从绘图区左缘起绘";
        assert !pixelClose(wimg.getRGB(labelW - 2, rowCY1), cat3, 10)
                : "窗口外部分不得渗入标签列, px=" + Integer.toHexString(wimg.getRGB(labelW - 2, rowCY1));
        // 右缘：行 0 条 2（[2H,6H]）终点越窗（5.5H）→ 绘至绘图区右缘
        assert pixelClose(wimg.getRGB(W - 2, rowCY0), cat2, 10) : "窗口右裁条应绘至绘图区右缘";
        // getBarBounds 值钳制（与渲染同源）：左/右裁钳制到 [labelW, w]；完全越界 → 空矩形
        assert gw.getBarBounds(0).isEmpty() : "完全越界条 bounds 应为空矩形, got " + gw.getBarBounds(0);
        java.awt.Rectangle wb1 = gw.getBarBounds(1);
        assert wb1.x == labelW && wb1.x + wb1.width == W : "窗跨条 bounds 应钳制到绘图区, got " + wb1;
        java.awt.Rectangle wb2 = gw.getBarBounds(2);
        assert wb2.x == labelW && Math.abs((wb2.x + wb2.width) - xEnd3w) <= 1
                : "左裁条 bounds 应为可视部分（值钳制）, got " + wb2 + " exp 右缘≈" + xEnd3w;

        // ---- W6 批次 B（T3）：任务条点击回调 Robot 钉 ----
        // 正钉（默认 dragEnabled=false）：探针命中条中心左键单击 → 恰派发一次 (行,条)；
        // 反钉1：轨道空白处（行带内无条——时间域右缘）不派发；正钉2（dragEnabled=true
        // 原地点击）：零位移不提交路径仍是有效单击 → 派发且数据不变；反钉2（仲裁例外）：
        // 条身水平拖 40px 再 release（整体平移提交）→ 不派发。真窗+Robot（AstChart ⑬ 先例
        // 形态，经 AstHeatmap 矩阵件共用 helper——本件不继承 AstChart 不能复用其形参版本）；
        // 子钉间 EDT 上取消 hover 气泡（共享弹层防遮挡后续点击）；finally 停泊光标
        // （selfCheckParkCursor 纪律——门禁防 flake）。headless / Robot 不可用环境跳过。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robotT3 = null;
            try {
                robotT3 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstGantt click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robotT3 != null) {
                javax.swing.JFrame pinFrameT3 = null;
                try {
                    robotT3.setAutoDelay(40);
                    AstGantt pinT3 = new AstGantt();
                    pinT3.setGanttData(freshDragFixture(BASE));
                    pinFrameT3 = AstHeatmap.selfCheckMatrixHostFrame(pinT3);
                    for (int i = 0; i < 20 && !pinT3.isShowing(); i++) AstChart.pumpEdt();
                    assert pinT3.isShowing() : "T3 宿主窗应完成显示";
                    robotT3.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    // 网格探针：4px 步进扫 barAt 找首个命中 (行,条) → 条体中心为点击点
                    int prT3 = -1, pbT3 = -1;
                    for (int y = 0; y < pinT3.getHeight() && prT3 < 0; y += 4) {
                        for (int x = 0; x < pinT3.getWidth(); x += 4) {
                            int[] rbT3 = pinT3.barAt(x, y);
                            if (rbT3 != null) { prT3 = rbT3[0]; pbT3 = rbT3[1]; break; }
                        }
                    }
                    assert prT3 >= 0 : "T3 网格探针应找到命中条";
                    GanttBar barT3 = pinT3.getGanttData().getBar(prT3, pbT3);
                    int wT3 = pinT3.getWidth();
                    int labelWT3 = pinT3.labelColumnWidth(wT3);
                    final int barXT3 = (int) Math.round(
                            pinT3.xAt((barT3.getStartMs() + barT3.getEndMs()) / 2, wT3, labelWT3));
                    final int barYT3 = pinT3.bandTop() + prT3 * ROW_H + ROW_H / 2;
                    final java.util.List<int[]> hitsT3 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<int[]>());
                    final java.util.function.BiConsumer<Integer, Integer> heldT3 =
                            new java.util.function.BiConsumer<Integer, Integer>() {
                                public void accept(Integer row, Integer bar) {
                                    hitsT3.add(new int[]{row.intValue(), bar.intValue()});
                                }
                            };
                    pinT3.addTaskClickListener(heldT3);
                    // 正钉：条体中心左键单击 → 恰派发一次，(行,条) 与探针一致
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, barXT3, barYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "T3 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hitsT3.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hitsT3.size() == 1 : "T3 正钉：条点击应恰派发一次, got " + hitsT3.size();
                    assert hitsT3.get(0)[0] == prT3 && hitsT3.get(0)[1] == pbT3
                            : "T3 正钉：派发(行,条)应与探针一致, got (" + hitsT3.get(0)[0] + ","
                              + hitsT3.get(0)[1] + ") exp (" + prT3 + "," + pbT3 + ")";
                    cancelPinHover(pinT3);
                    // 反钉1：轨道空白处（行 1 中心、时间域右缘 3px 内——所有条之后）→ 不派发
                    int blankYT3 = pinT3.bandTop() + ROW_H + ROW_H / 2;
                    int blankXT3 = pinT3.getWidth() - 3;
                    assert pinT3.barAt(blankXT3, blankYT3) == null : "T3 反钉1 前提：空白点应无命中";
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, blankXT3, blankYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "T3 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hitsT3.size() == 1 : "T3 反钉1：轨道空白点击不应派发, got " + hitsT3.size();
                    cancelPinHover(pinT3);
                    // 正钉2（dragEnabled=true 原地点击）：零位移 = 不提交路径的有效单击 → 仍派发
                    pinT3.setDragEnabled(true);
                    long sBeforeT3 = pinT3.getGanttData().getBar(prT3, pbT3).getStartMs();
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, barXT3, barYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "T3 正钉2 Robot 点击应执行";
                    for (int i = 0; i < 25 && hitsT3.size() < 2; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hitsT3.size() == 2 && hitsT3.get(1)[0] == prT3 && hitsT3.get(1)[1] == pbT3
                            : "T3 正钉2：dragEnabled 原地点击应仍派发 (行,条), got " + hitsT3.size();
                    assert pinT3.getGanttData().getBar(prT3, pbT3).getStartMs() == sBeforeT3
                            : "T3 正钉2：零位移不应提交数据";
                    cancelPinHover(pinT3);
                    // 反钉2（仲裁例外）：条身水平拖 40px 再 release（整体平移提交）→ 不派发
                    int dragDxT3 = barXT3 + 40 < pinT3.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robotT3, pinT3, barXT3, barYT3,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDxT3, 0)
                            : "T3 反钉2 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hitsT3.size() == 2 : "T3 反钉2：拖拽平移 release 不应派发, got " + hitsT3.size();
                } finally {
                    if (pinFrameT3 != null) {
                        AstChart.selfCheckParkCursor(robotT3, pinFrameT3); // 光标停左下角（AstChart ⑬ 纪律）
                        pinFrameT3.dispose();
                    }
                }
            }
        }

        System.out.println("AstGantt self-check OK");
    }

    /**
     * T3 钉辅助：EDT 上取消 hover 气泡（停待触发定时器 + 收共享弹层）——Robot 逐钉 move
     * 会反复重臂气泡 Timer，弹层一旦先于下一钉出现会遮挡其原生点击（门禁防 flake）。
     */
    private static void cancelPinHover(final AstGantt pin) {
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
                public void run() { pin.cancelHover(); }
            });
        } catch (Throwable ignored) { }
    }

    /**
     * A5 自检辅助：对行 1 的条做一次「整体平移 px 像素并松开」的合成拖拽（press→drag→release），
     * 返回提交后的新起止（读数据——与监听负载同源断言，不依赖手算比例尺）。
     */
    private long[] a5DragMoveOnce(AstGantt g, int px) {
        GanttBar bar = g.getGanttData().getBar(1, 0);
        int w = g.getWidth();
        int labelW = g.labelColumnWidth(w);
        int cy = g.bandTop() + ROW_H + ROW_H / 2;
        int bx = (int) Math.round(g.xAt((bar.getStartMs() + bar.getEndMs()) / 2, w, labelW));
        g.dispatchEvent(new MouseEvent(g, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx, cy, 1, false, MouseEvent.BUTTON1));
        g.dispatchEvent(new MouseEvent(g, MouseEvent.MOUSE_DRAGGED,
                System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, bx + px, cy, 1, false, MouseEvent.BUTTON1));
        g.dispatchEvent(new MouseEvent(g, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), 0, bx + px, cy, 1, false, MouseEvent.BUTTON1));
        GanttBar nb = g.getGanttData().getBar(1, 0);
        return new long[]{nb.getStartMs(), nb.getEndMs()};
    }

    /** 拖拽自检夹具（与像素断言夹具同构，每次独立实例防用例间数据串写）。 */
    private static GanttData freshDragFixture(long base) {
        final long H = 3600_000L;
        java.util.List<GanttBar> rowA = new java.util.ArrayList<GanttBar>();
        rowA.add(new GanttBar(base, base + 2 * H, "备料", 1));
        rowA.add(new GanttBar(base + 2 * H, base + 6 * H, "加工", 2));
        java.util.List<GanttBar> rowB = new java.util.ArrayList<GanttBar>();
        rowB.add(new GanttBar(base + H, base + 5 * H, "检验", 3));
        java.util.List<java.util.List<GanttBar>> rows =
                new java.util.ArrayList<java.util.List<GanttBar>>();
        rows.add(rowA);
        rows.add(rowB);
        return new GanttData(java.util.Arrays.asList("M1", "M2"), rows);
    }

    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstGantt().selfCheck();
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
