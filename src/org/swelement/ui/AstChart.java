package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.ChartPalette;
import org.swelement.chart.ChartZoom;
import org.swelement.chart.CategoryScale;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageOutputStream;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.image.VolatileImage;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import javax.swing.JFrame;
import javax.swing.JPanel;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 图表组件基类（设计文档 §7）：三段式布局（标题/图例/绘图区）、四个命名动画通道
 * （enter/tween/hover/legend）、hover 命中与图表 tooltip（ScreenLayer 底座、内容自绘）、
 * 图例点击显隐（保留至少一个可见系列）、dataZoom 内嵌滑块（V4 T8）与框选刷选
 * Brush（V5 T8，spec §6.1：选区绘制/命中回调/清除，与 zoom 并存）。间距/字体/颜色全走主题 token。
 * <p>子类实现 {@link #paintPlot}/{@link #locateHover}/{@link #axisInsets}，并按图元语义
 * 实现框选命中 {@link #hitTestBrush}/{@link #brushPoints}（散点=点索引、折线=类目索引）。
 * tooltip 跟随鼠标：mouseMoved 只更新目标点（EDT 每事件工作量有界），面板位置由 16ms
 * 定时器指数缓动趋近（丝滑移动，取代 spec §13 原「命中变更才重定位」退化方案）；
 * 离开绘图区后面板保留 600ms 宽限期，期内重入则取消隐藏并平滑飞向新鼠标位置，
 * 移动过程中展示数据随命中图元实时更新。
 * 参考线：addReferenceLine 系列（横向数据坐标线，值域自动并入；P1-D①）。
 * 通用双 Y 轴（V2 备忘池）：setSeriesAxis 逐系列登记左主轴/右副轴 + paintSecondaryYAxis
 * 右轴通用绘制——外层 plot 不动，副轴带宽由消费子类在 paintPlot 内层收缩承载
 * （AstParetoChart 零风险先例提升为基类机制；默认未登记渲染逐像素零变化）。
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
    /** 默认首选尺寸（无父容器时的兜底，保证 pack 阶段不塌陷；spec §9.5）。 */
    private static final int DEFAULT_PREF_W = 480;
    private static final int DEFAULT_PREF_H = 320;
    /** 有界父容器内首选尺寸下限（父小于此值时兜底，spec §9.5）。 */
    private static final int MIN_PREF_W = 240;
    private static final int MIN_PREF_H = 160;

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
    /**
     * 轴名称（用户需求；默认 null = 不显示，渲染与布局逐像素零变化）。
     * X 名称画在绘图区下方（类目文字带之下）水平居中；Y 名称沿左缘旋转 -90°
     * （刻度文字带外侧）垂直居中于绘图区。文字 = axisTextColor + caption 字体。
     */
    private String xAxisName;
    private String yAxisName;
    /** 图例竖向排列（用户需求：标签过长或图例项多时竖排每项独占一行更易读；默认横排）。 */
    private boolean legendVertical;
    private ChartPalette palette;
    /** 组件级色板覆写（V6 spec §5），null=无覆写；独立于主题，主题切换后仍生效。 */
    private Color[] paletteOverride;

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
    /** F7-c：crosshair 轴指针开关（默认关；开启后 hover 类目画纵向虚线）。 */
    private boolean crosshairEnabled = false;
    /** crosshair 虚线样式 {4,3}——静态共享。 */
    private static final java.awt.BasicStroke CROSSHAIR_STROKE = new java.awt.BasicStroke(
            1f, java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_MITER,
            10f, new float[]{4, 3}, 0);
    protected int hoverSeries = -1;

    private Rectangle lastPlot;
    private final List<Rectangle> legendItemRects = new ArrayList<Rectangle>();
    private ScreenLayer tipLayer;

    // ==================== tooltip 跟随（用户需求：随鼠标平滑移动 + 离开宽限期） ====================

    /** 离开绘图区后提示面板保留时长（ms）：期内重入不消失，面板平滑飞向新鼠标位置。 */
    private static final int TIP_HIDE_DELAY_MS = 600;
    /** 提示面板位置平滑 tick（ms，≈60fps）。 */
    private static final int TIP_MOVE_TICK_MS = 16;
    /** 每 tick 向目标趋近的比例（指数缓动；60fps 下约 120ms 收敛到 95% 距离）。 */
    private static final float TIP_MOVE_EASE = 0.35f;
    /** 提示面板位置平滑定时器（initComponent 创建——super 构造器内回调早于字段
     *  初始化，zoom 同款约束；非 final）。 */
    private javax.swing.Timer tipMoveTimer;
    /** 离开宽限期单发定时器（到点隐藏提示面板）。 */
    private javax.swing.Timer tipHideTimer;
    /** 提示面板目标屏幕坐标（左上角；null = 无移动目标）。 */
    private Point tipTarget;

    // ==================== dataZoom 内嵌滑块（V4 T8） ====================

    /** dataZoom 滑块带高度（px）。 */
    private static final int ZOOM_BAND_H = 24;
    /** 手柄命中半宽（px）：窗口边界 ±6px 内按下判定为拖手柄（手柄竖条本身 6px 宽）。 */
    private static final int HANDLE_W = 6;
    /**
     * 缩放窗口模型（T7）：独立于数据——数据清空/removeNotify 不重置缩放状态。
     * 注：在 {@link #initComponent()} 创建——框架在 super 构造器内回调 initComponent，
     * 早于本类字段初始化执行，字段内联初始化在该点尚为 null。
     */
    private ChartZoom zoom;
    /** 内嵌 dataZoom 滑块开关（默认 false）。 */
    private boolean zoomEnabled;
    /** 最近一次绘制的滑块带矩形（zoom 关闭时 null）。 */
    private Rectangle zoomBand;

    /** 滑块拖动状态机：无 / 拖左（start）手柄 / 拖右（end）手柄 / 拖动整窗。 */
    private enum DragMode { NONE, DRAG_START, DRAG_END, DRAG_WINDOW }

    private DragMode dragMode = DragMode.NONE;
    /** DRAG_WINDOW：按下手位相对窗口 start 的偏移（归一化），拖动中保持不变。 */
    private double dragAnchorOffset;
    /** DRAG_WINDOW：按下时窗宽（归一化），拖动中保持不变。 */
    private double dragWindowSpan;
    /** 左键按下点（组件坐标）：W6 批次 B 点击手势仲裁的拖拽判据——release 与按下点距离
     *  &lt;4px 才视为 plain click 派发 {@link ChartClickEvent}（brush/zoom 拖拽自然超阈）。 */
    private Point clickPressPoint;

    // ==================== 框选刷选 Brush（V5 T8） ====================

    /** 选区填充 alpha（spec §6.1：primary 0.15）。 */
    static final float BRUSH_FILL_ALPHA = 0.15f;
    /** 选区边框虚线段（spec §6.1：{4,3}）。 */
    private static final float[] BRUSH_DASH = {4f, 3f};
    /** 单击判阈（px）：release 时选区宽高均小于此值视为 plot 内单击 → 清除选区。 */
    private static final int BRUSH_CLICK_TOL = 4;

    // ==================== 横轴类目标签拥挤治理（用户实测缺陷1，2026-09-29） ====================

    /** 横轴相邻类目标签的最小间隙（px）：抽稀/斜排判定中的保底空隙。 */
    static final int X_LABEL_MIN_GAP = 8;
    /** 45° 斜排的对角系数 sin(π/4)：旋转后标签的水平/竖直占宽 ≈ (w+h)·本值。 */
    static final double X_LABEL_DIAG = Math.sin(Math.PI / 4);

    /** 框选开关（默认 false；spec §6.1 与 zoom 并存——brush 按下优先于 zoom band 命中）。 */
    private boolean brushEnabled;
    /** brush 拖拽进行中（press 登记起点后、release 前为 true）。 */
    private boolean brushDrag;
    /** brush 拖拽起点（组件坐标）。 */
    private Point brushStart;
    /** 当前选区矩形（拖拽中随动、release 定格保留；null=无）。 */
    private Rectangle brushRect;
    private final List<BrushListener> brushListeners = new ArrayList<BrushListener>();

    /** 框选刷选监听器（spec §6.1）：选区命中回调 + 清除回调。 */
    public interface BrushListener {
        /**
         * 选区命中。{@code pointIndices} 为数据索引（散点=点索引、折线=类目索引，
         * 由子类 {@link #hitTestBrush} 语义决定）；{@code selectedPoints} 为对应坐标明细
         * （与索引同序，由子类 {@link #brushPoints} 给出）。
         */
        void brushSelected(List<Integer> pointIndices, List<double[]> selectedPoints);

        /** 选区清除：plot 内单击（未成选区）或选区无命中。 */
        void brushCleared();
    }

    // ==================== 参考线（P1-D①） ====================

    /** 参考线列表（添加序即绘制序；P1-D① spec §2）。 */
    private final java.util.List<ReferenceLine> refLines = new java.util.ArrayList<ReferenceLine>();
    /** 参考线描边：1px 虚线（4/4）/实线；网格同级的家具层线宽。 */
    private static final Stroke REF_DASH_STROKE = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{4f, 4f}, 0f);
    private static final Stroke REF_SOLID_STROKE = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    // ==================== 通用双 Y 轴（V2 备忘池，spec §2） ====================

    /**
     * 系列值轴登记表（键=Series 实例身份，值=0 左主轴 / 1 右副轴）。按实例身份而非
     * 名称/位置存储——系列增删/重排后登记不串位（图例 fade 按名称匹配的教训反面：
     * 此处语义恰是「同一实例」而非「同一名字」）；removeSeries 后残留条目无害
     * （查询恒走 {@link #getSeriesAxis} 兜底 0，渲染只遍历 data 内的系列）。
     */
    private final java.util.IdentityHashMap<Series, Integer> seriesAxis =
            new java.util.IdentityHashMap<Series, Integer>();
    /** 副轴名称（null = 不显示，默认 null；沿右缘旋转 +90°，与左轴 -90° 镜像）。 */
    private String secondaryAxisName;

    /** 图例项模型：名称/颜色/是否启用/点击回调。 */
    protected static final class LegendItem {
        public final String name;
        public final Color color;
        public final boolean on;
        public final Runnable onToggle;

        /**
         * 构造图例项。
         *
         * @param name     系列名（图例文字）
         * @param color    色块颜色（系列生效色）
         * @param on       当前是否可见（false = 弱化态）
         * @param onToggle 点击该项的显隐切换回调
         */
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

        /**
         * 构造 tooltip 行。
         *
         * @param color 行首色点颜色（null 时画不出彩点，调用方约定非 null）
         * @param name  行名称（左对齐，textRegular）
         * @param value 行值（右对齐，textPrimary）
         */
        public TipRow(Color color, String name, String value) {
            this.color = color;
            this.name = name;
            this.value = value;
        }
    }

    /**
     * hover 命中描述：类目/系列索引 + tooltip 内容。
     * <p>W6 批次 B 提 public（2026-11-12）——{@code setTooltipFormatter} 的 Function 入参
     * 类型已是公开 API 面，嵌套类型可见性随之对齐。
     */
    public static final class HoverInfo {
        public final int category;
        public final int series;
        public final String tipTitle;
        public final List<TipRow> tipRows;

        /**
         * 构造 hover 命中描述。
         *
         * @param category 命中类目索引（无类目语义的子类可自定含义）
         * @param series   命中系列索引
         * @param tipTitle tooltip 标题（空串 = 不画标题行）
         * @param tipRows  tooltip 数据行（null 由消费方兜底为空列表）
         */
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
        // 动画时长走主题 token（评审中-4 收敛双轨：原 400/400/200/200 裸数字与
        // K 线/箱线/瀑布构造器的 getAnimSlow 覆写并存，同库两种入场节奏且不随主题可调。
        // 映射：enter/tween=slow（大体量值变化）、legend=base（切换过渡）、hover=fast（悬停惯例）
        anim.register(A_ENTER, Math.max(1, theme().getAnimSlow()), Easing::easeOut);
        anim.register(A_TWEEN, Math.max(1, theme().getAnimSlow()), Easing::easeInOut);
        anim.register(A_HOVER, Math.max(1, theme().getAnimFast()), Easing::easeOut);
        anim.register(A_LEGEND, Math.max(1, theme().getAnimBase()), Easing::easeOut);
        // 缩放模型构造即建（见字段 javadoc：initComponent 早于字段初始化执行）
        zoom = new ChartZoom();
        // tooltip 跟随机构：move 定时器驱动指数缓动趋近（mouseMoved 只更新目标点，
        // EDT 每事件工作量有界——spec §13 原风险方案「命中变更才重定位」由本机构取代）；
        // hide 定时器为单发宽限期（离开后 600ms 内重入则取消隐藏、面板平滑飞向新位置）
        tipMoveTimer = new javax.swing.Timer(TIP_MOVE_TICK_MS,
                new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { stepTipTowardTarget(); } });
        tipHideTimer = new javax.swing.Timer(TIP_HIDE_DELAY_MS,
                new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { hideChartTip(); } });
        tipHideTimer.setRepeats(false);
        // zoom 模型 → 视图：编程式 getZoom().setRange(...)（如「重置缩放」按钮，spec §7.2）
        // 必须即时重绘。拖动路径 onZoomDragged 尾部的显式 repaint 与此重复，AWT 合并无害；
        // 相同区间不通知由 ChartZoom 保证（无重绘噪音）。
        zoom.addListener(new ChartZoom.ZoomListener() {
            public void zoomChanged() { repaint(); }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
            public void mouseDragged(MouseEvent e) {
                if (onBrushDragged(e.getPoint())) return; // brush 拖拽活动期间抑制 zoom 拖动（spec §6.1）
                onZoomDragged(e);
            }
        });
        addMouseListener(new MouseAdapter() {
            public void mouseExited(MouseEvent e) {
                setHover(null);
                scheduleTipHide(); // 宽限期：期内重入面板平滑飞向新位置（不马上消失）
            }
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) clickPressPoint = e.getPoint(); // 点击起点（拖拽判据，W6 批次 B）
                if (onBrushPressed(e.getPoint())) return; // brush 拖拽优先于 zoom band 命中（spec §6.1）
                if (onZoomPressed(e.getPoint())) return;  // zoomBand 优先：抑制图例点击
                onLegendClick(e.getPoint());
            }
            public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && clickPressPoint != null
                        && clickPressPoint.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                boolean wasBrushDrag = dragMode != DragMode.NONE;          // 仲裁先于复位（zoom 手柄/整窗拖拽不派发；onBrushPressed 只置 brushDrag 不置 dragMode——brush 拖拽由距离判据排除）
                clickPressPoint = null;
                onBrushReleased(e.getPoint());
                dragMode = DragMode.NONE;
                if (!plainClick || wasBrushDrag) return;
                if (zoomBand != null && zoomBand.contains(e.getPoint())) return;      // zoomBand 区不派发
                for (Rectangle r : legendItemRects) if (r.contains(e.getPoint())) return; // 图例区不派发
                HoverInfo hit = locateHover(e.getX(), e.getY());
                if (hit != null) fireChartClick(hit.category, hit.series, e);
            }
        });
        // 不在构造期 setPreferredSize 固定值（spec §9.5）：固定值会让 isPreferredSizeSet()
        // 恒为 true，使 getPreferredSize 的自治计算失效；兜底 480×320 移入覆写的无父分支。
    }

    // ==================== 公开 API ====================

    /**
     * 替换整个数据集：解绑旧数据监听、清空 tween 起点快照并隐藏 tooltip；新数据非 null
     * 时重绑监听、按当前主题解析默认色板并重放入场动画（A_ENTER）。缩放窗口与系列轴登记
     * 不受影响（模型独立于数据实例）。
     *
     * @param d 新数据集（null = 清空图表，保留缩放状态）
     */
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

    /**
     * 当前数据集（{@code setChartData} 原样返回，可能为 null）。
     */
    public ChartData getChartData() { return data; }

    /**
     * 设置系列显隐（2026-11-05 批二）：免经手 ChartData/Series 对象的组件级便捷口
     * （数据层 {@code Series.setVisible} 的门面；渲染/命中/提示全链已按可见性过滤）。
     *
     * @param idx 系列绝对序（0..系列数-1）
     * @param visible 是否可见
     * @throws IllegalArgumentException 无数据或系列序越界
     */
    public void setSeriesVisible(int idx, boolean visible) {
        if (data == null) throw new IllegalArgumentException("no chart data");
        java.util.List<Series> ss = data.getSeries();
        if (idx < 0 || idx >= ss.size())
            throw new IllegalArgumentException("series index out of range [0," + (ss.size() - 1) + "]: " + idx);
        ss.get(idx).setVisible(visible);
        repaint();
    }

    /**
     * 读回系列可见性（2026-11-05 批二）。
     *
     * @param idx 系列绝对序
     * @return 可见性
     * @throws IllegalArgumentException 无数据或系列序越界
     */
    public boolean isSeriesVisible(int idx) {
        if (data == null) throw new IllegalArgumentException("no chart data");
        java.util.List<Series> ss = data.getSeries();
        if (idx < 0 || idx >= ss.size())
            throw new IllegalArgumentException("series index out of range [0," + (ss.size() - 1) + "]: " + idx);
        return ss.get(idx).isVisible();
    }

    /** tooltip 行定制器（批三 setTooltipFormatter；null = 图型默认行）。 */
    private java.util.function.Function<HoverInfo, java.util.List<TipRow>> tooltipFormatter;

    /**
     * 定制 tooltip 数据行（2026-11-06 批三）：命中图元时以 formatter 产出替换图型
     * 默认行（标题保留默认；返回 null / 空列表 = 不显示数据行）。典型用途：数值
     * 格式化、单位附加、行定制。
     *
     * @param f Function&lt;HoverInfo, 数据行列表&gt;；null 清除恢复默认
     */
    public void setTooltipFormatter(java.util.function.Function<HoverInfo, java.util.List<TipRow>> f) {
        this.tooltipFormatter = f;
    }

    /** tooltip 定制器（批三；内部消费口）。 */
    java.util.function.Function<HoverInfo, java.util.List<TipRow>> tooltipFormatter() { return tooltipFormatter; }

    /**
     * 追加一个采样点（2026-11-06 批三·实时流门面）：转发 {@code ChartData.append}
     * （类目 + 各系列对位值，超窗裁剪与监听链内置；系列数不符抛 IAE）。无数据抛 IAE。
     *
     * @param category 新类目名
     * @param values   每系列一个值（与系列数相等）
     */
    public void appendData(String category, double... values) {
        if (data == null) throw new IllegalArgumentException("no chart data");
        data.append(category, values);
    }

    /**
     * 设置图表标题。
     *
     * @param t 标题文字（null = 不显示标题行，布局相应回收）
     */
    public void setTitle(String t) {
        title = t;
        repaint();
    }

    /**
     * 标题文字（null = 未设置）。
     */
    public String getTitle() { return title; }

    /**
     * 语义名（批四十口径保留）：图表标题（每次取用即刷新）。
     * 批次三 · 3a：遮蔽基类的旧覆写迁移为名称钩子——原覆写在每次 getAccessibleContext()
     * 都把 title 写回显式名，会覆盖子类写点（AstParetoChart 的数据摘要名）；钩子方案下
     * 子类显式 setAccessibleName 优先、无写点时回落 title，冲突消解。
     */
    @Override
    protected String accessibleName() {
        return title;
    }

    /**
     * 显示/隐藏图例带（隐藏后绘图区回收图例占位高度）。
     */
    public void setLegendVisible(boolean b) {
        legendVisible = b;
        repaint();
    }

    /**
     * 是否显示图例。
     */
    public boolean isLegendVisible() { return legendVisible; }

    /**
     * 设置 X/Y 轴名称（用户需求；任一传 null 表示该轴不显示名称，默认双 null 向后兼容）。
     * 名称带空间计入布局：左/下边距各加成 caption 行高 + spaceXs（子类
     * {@link #axisInsets} 只管刻度/类目带，名称带由基类统一加成）。
     * 触发 revalidate + repaint（绘图区随名称带收缩）。
     */
    public void setAxisNames(String xName, String yName) {
        xAxisName = xName;
        yAxisName = yName;
        revalidate();
        repaint();
    }

    /** X 轴名称（null = 不显示）。 */
    public String getXAxisName() { return xAxisName; }

    /** Y 轴名称（null = 不显示）。 */
    public String getYAxisName() { return yAxisName; }

    /**
     * 设置图例竖向排列（用户需求）：开启后图例逐项下行（左对齐、每项独占一行），
     * 超出绘图区宽度的长文字做省略号截断——标签文字过长或图例项较多时比横排更易读。
     * 点击显隐命中区随布局同步（legendItemRects 与绘制同源）。
     *
     * @param b true = 竖排；false = 横排（默认）
     */
    public void setLegendVertical(boolean b) {
        legendVertical = b;
        repaint();
    }

    /**
     * 图例是否竖排（默认横排）。
     */
    public boolean isLegendVertical() { return legendVertical; }

    // ==================== 参考线（P1-D①） ====================

    /** 参考线：横向数据坐标线（SPC 控制限、目标线、告警阈值）；value 必须有限。 */
    public static final class ReferenceLine {
        /** 线的 y 值（数据坐标，有限值）。 */
        public final double value;
        /** 右端标签（null = 不画标签）。 */
        public final String label;
        /** 线色（null = 跟随主题 danger 派生墨色，对图表表面 ≥3:1）。 */
        public final Color color;
        /** 是否虚线（默认 true）。 */
        public final boolean dashed;

        /**
         * 构造参考线。
         *
         * @param value  y 值（数据坐标，必须有限）
         * @param label  右端标签（null = 不画）
         * @param color  线色（null = 主题 danger 派生墨）
         * @param dashed 虚线（true）或实线（false）
         */
        public ReferenceLine(double value, String label, Color color, boolean dashed) {
            if (!Double.isFinite(value)) throw new IllegalArgumentException("value must be finite");
            this.value = value;
            this.label = label;
            this.color = color;
            this.dashed = dashed;
        }
    }

    /** 添加参考线：默认无标签、主题 danger 派生墨色、虚线。 */
    public void addReferenceLine(double value) {
        addRefLine(new ReferenceLine(value, null, null, true));
    }

    /** 添加带标签的参考线（默认主题 danger 派生墨色、虚线）。 */
    public void addReferenceLine(double value, String label) {
        addRefLine(new ReferenceLine(value, label, null, true));
    }

    /** 添加带标签与线色的参考线（默认虚线）。 */
    public void addReferenceLine(double value, String label, Color color) {
        addRefLine(new ReferenceLine(value, label, color, true));
    }

    /** 添加全参参考线。 */
    public void addReferenceLine(double value, String label, Color color, boolean dashed) {
        addRefLine(new ReferenceLine(value, label, color, dashed));
    }

    private void addRefLine(ReferenceLine r) {
        refLines.add(r);
        refLineStamp++; // 静态层失效：参考线与其折叠值域均入静态层，增删不走 fireChanged
        repaint();
    }

    /** 清空全部参考线。 */
    public void clearReferenceLines() {
        if (!refLines.isEmpty()) {
            refLines.clear();
            refLineStamp++; // 静态层失效：同 addRefLine 口径
            repaint();
        }
    }

    /** 参考线只读视图（不可变、实时反映增删；顺序 = 添加序）。 */
    public java.util.List<ReferenceLine> getReferenceLines() {
        return java.util.Collections.unmodifiableList(refLines);
    }

    /** 参考线数量。 */
    public int getReferenceLineCount() {
        return refLines.size();
    }

    /**
     * 值域并入参考线值：子类 domain() 在数据扫描后、padding/退化处理前调用；
     * 把 [dm0,dm1] 扩到包含全部线值（spec §4——UCL 高于数据极值时图必须能看到线）。
     * 空列表原样返回。
     */
    protected double[] foldReferenceDomain(double[] dm) {
        if (refLines.isEmpty() || dm == null || dm.length < 2) return dm;
        double lo = dm[0], hi = dm[1];
        for (ReferenceLine r : refLines) lo = Math.min(lo, r.value);
        for (ReferenceLine r : refLines) hi = Math.max(hi, r.value);
        return new double[]{lo, hi};
    }

    /**
     * 绘制参考线（横向虚/实线 + 右端标签）：由值轴子类在网格之后、系列之前调用。
     * 线随入场进度淡入（0.15 下限，与散点整体淡入同口径）；标签用 textSecondary
     * （AA 由主题 token 保证），右对齐绘图区右缘、线上方 spaceXs 处（贴顶改画线下方）。
     * <p>线随入场淡入使用全量域（调用方传全量 ys）——参考线不随缩放窗口跳动（spec §3）。
     *
     * @param g2     图形上下文
     * @param plot   绘图区
     * @param ys     值轴刻度（全量域——参考线不随缩放窗口跳动）
     * @param enterP 入场进度 [0,1]
     */
    protected void paintReferenceLines(Graphics2D g2, Rectangle plot, LinearScale ys, float enterP) {
        if (refLines.isEmpty()) return;
        float a = 0.15f + 0.85f * Math.max(0f, Math.min(1f, enterP));
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.clip(plot);
            FontMetrics fm = g.getFontMetrics(theme().getFontCaption());
            for (ReferenceLine r : refLines) {
                int y = plotY(ys, plot, r.value);
                if (y < plot.y || y > plot.y + plot.height) continue; // 域外防御（域应已折入）
                Color c = r.color != null ? r.color : refLineInk();
                g.setColor(withAlpha(c, a));
                g.setStroke(r.dashed ? REF_DASH_STROKE : REF_SOLID_STROKE);
                g.drawLine(plot.x, y, plot.x + plot.width, y);
                if (r.label != null) {
                    g.setColor(withAlpha(theme().getTextSecondary(), a));
                    int tw = fm.stringWidth(r.label);
                    boolean above = y - theme().getSpaceXs() - fm.getDescent() >= plot.y;
                    int ty = above ? y - theme().getSpaceXs() - fm.getDescent()
                            : y + fm.getAscent() + theme().getSpaceXs();
                    g.drawString(r.label, plot.x + plot.width - tw, ty);
                }
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * 参考线默认墨色：主题 danger 派生至对图表表面（fillBlank）≥3:1（WCAG 1.4.11 非文本）。
     * element-light danger #F56C6C 对白底仅 2.90:1，按每步 2.5% 向黑派生 #EF6969（3.05:1）；
     * element-dark danger 对 fillBlank #141414 已 6.35:1，原样返回。主题常量不动——
     * 与 AstRate.warningInk / AstButton focusInk 同款「派生墨」惯例。
     */
    private Color refLineInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    // ==================== dataZoom 查询 API（V4 T8） ====================

    /**
     * 是否支持 dataZoom（默认 false；支持者覆写返回 true——当前消费方：折线/散点/K 线）。
     * 消费方契约：{@code setZoomEnabled(true)} 对不支持者抛 {@link IllegalArgumentException}，
     * 关闭方向恒允许（能力门只拦开启，关闭/查询 API 对所有类型可用）。
     */
    protected boolean supportsZoom() { return false; }

    /**
     * 启用/关闭内嵌 dataZoom 滑块。关闭不清零窗口状态（模型独立于数据与开关）。
     * @throws IllegalArgumentException 当 {@code b} 为 true 且当前图表类型不支持缩放
     *          （{@link #supportsZoom()} 为 false；当前支持：折线/散点/K 线）
     */
    public void setZoomEnabled(boolean b) {
        if (b && !supportsZoom()) {
            throw new IllegalArgumentException(
                    "zoom not supported by this chart type (supported: line, scatter, candlestick)");
        }
        zoomEnabled = b;
        dragMode = DragMode.NONE;
        repaint();
    }

    /**
     * 是否已启用内嵌 dataZoom 滑块（能力查询对所有图表类型可用）。
     */
    public boolean isZoomEnabled() { return zoomEnabled; }

    /** 缩放窗口模型（T7 ChartZoom，initComponent 即建、组件构造完成前可用）。 */
    public ChartZoom getZoom() { return zoom; }

    /** 最近一次绘制的滑块带矩形（paint 后有效；zoom 关闭为 null）。 */
    protected Rectangle zoomBandRect() { return zoomBand; }

    /** 缩放过滤是否生效：已启用且窗口非全窗。 */
    protected boolean zoomActive() {
        return zoomEnabled && !zoom.isDefault();
    }

    /** 类目窗口起点索引（未启用/全窗 → 0）。 */
    protected int zoomStartIndex(int totalCount) {
        if (!zoomEnabled || zoom.isDefault() || totalCount <= 0) return 0;
        return (int) Math.floor(zoom.getStart() * totalCount);
    }

    /** 类目窗口终点索引（排他；未启用/全窗 → totalCount；恒 > 起点）。 */
    protected int zoomEndIndex(int totalCount) {
        if (!zoomEnabled || zoom.isDefault() || totalCount <= 0) return totalCount;
        return Math.max(zoomStartIndex(totalCount) + 1, (int) Math.ceil(zoom.getEnd() * totalCount));
    }

    /**
     * zoom 启用时 plot 下方被滑块带占用的条带高度（X 轴类目标签的下移量）；
     * 关闭时 0。布局不变式：plot 缩减本条带 + 标签下移本条带 ⇒ 标签绝对位置不变、
     * 滑块带恰好落入绘图区让出的空隙（否则 band 会盖住标签字形上半部）。
     */
    protected int zoomBandStripHeight() {
        return zoomEnabled ? ZOOM_BAND_H + theme().getSpaceSm() : 0;
    }

    // ==================== 框选刷选 API（V5 T8，spec §6.1） ====================

    /**
     * 启用/关闭框选刷选（默认 false）。与 dataZoom 并存：brush 按下优先于 zoom band 命中。
     * 关闭时清空进行中的拖拽与已定格选区。
     */
    /**
     * crosshair 轴指针开关（F7-c）：开启后 hover 类目时画纵向虚线（{4,3} dash，
     * textSecondary 色）——与 AstLineChart 内嵌 crosshair 同视觉语言，泛化到基类
     * 供柱状/箱线/K 线等类目轴图型消费。
     *
     * @param b 是否开启
     */
    public void setCrosshairEnabled(boolean b) { this.crosshairEnabled = b; repaint(); }

    /**
     * crosshair 轴指针是否开启。
     *
     * @return true 表示开启
     */
    public boolean isCrosshairEnabled() { return crosshairEnabled; }

    public void setBrushEnabled(boolean b) {
        brushEnabled = b;
        brushDrag = false;
        brushRect = null;
        repaint();
    }

    /**
     * 是否已启用框选刷选（默认 false）。
     */
    public boolean isBrushEnabled() { return brushEnabled; }

    /**
     * 注册框选监听器（选区命中/清除回调；快照遍历，回调中增删监听器安全）。
     *
     * @param l 监听器
     */
    public void addBrushListener(BrushListener l) { brushListeners.add(l); }

    /**
     * 移除框选监听器（未注册时无操作）。
     *
     * @param l 监听器
     */
    public void removeBrushListener(BrushListener l) { brushListeners.remove(l); }

    // ==================== 统一点击回调（W6 批次 B，T1 基建） ====================

    /** 图表点击事件（W6 批次 B）：命中几何语义取自 locateHover，MouseEvent 原件随附。 */
    public static final class ChartClickEvent {
        private final int category; private final int series;
        private final java.awt.event.MouseEvent event;
        ChartClickEvent(int category, int series, java.awt.event.MouseEvent event) {
            this.category = category; this.series = series; this.event = event;
        }
        /** 命中类目下标（与 hover/tooltip 同口径）。 */
        public int getCategory() { return category; }
        /** 命中系列下标。 */
        public int getSeries() { return series; }
        /** 原始鼠标事件（修饰键/坐标/点击位置可查）。 */
        public java.awt.event.MouseEvent getMouseEvent() { return event; }
    }

    /** 图表点击监听（强引用多播，开发规范 §8.1）。 */
    public interface ChartClickListener { void chartClicked(ChartClickEvent e); }

    private final org.swelement.core.ListenerList<ChartClickListener> chartClickListeners =
            new org.swelement.core.ListenerList<ChartClickListener>();

    /** 注册图表点击监听（强引用多播，开发规范 §8.1；命中类目/系列见 {@link ChartClickEvent}）。 */
    public void addChartClickListener(ChartClickListener l) { chartClickListeners.add(l); }

    /** 注销图表点击监听。 */
    public void removeChartClickListener(ChartClickListener l) { chartClickListeners.remove(l); }

    /** 点击派发（mouseReleased 左键无拖拽且 locateHover 命中时；内部）。 */
    private void fireChartClick(int category, int series, java.awt.event.MouseEvent e) {
        ChartClickEvent ev = new ChartClickEvent(category, series, e);
        for (ChartClickListener l : chartClickListeners.snapshot()) l.chartClicked(ev);
    }

    /** 选区命中回调入口（子类/基类交互态共用；监听器快照遍历，回调中增删安全）。 */
    protected void fireBrushSelected(List<Integer> indices, List<double[]> points) {
        List<BrushListener> snapshot = new ArrayList<BrushListener>(brushListeners);
        for (BrushListener l : snapshot) l.brushSelected(indices, points);
    }

    private void fireBrushCleared() {
        List<BrushListener> snapshot = new ArrayList<BrushListener>(brushListeners);
        for (BrushListener l : snapshot) l.brushCleared();
    }

    /** 当前选区矩形（包私有，自检用；拖拽中随动、release 定格；null=无）。 */
    Rectangle brushRectForTest() { return brushRect; }

    /**
     * 框选命中测试（子类按各自图元语义实现）：返回选区覆盖的数据索引——
     * 散点=点索引、折线=类目索引（spec §6.2，消费方 T9 实装）。
     * 空列表或 null 视为无命中（release 走 {@link BrushListener#brushCleared}）。
     */
    protected abstract List<Integer> hitTestBrush(Rectangle selection);

    /**
     * 与 {@link #hitTestBrush} 索引同序的坐标明细（散点=点坐标等，数据语义由子类定）。
     * 实现不得返回 null（空命中/空入参恒返回空列表）；返回坐标语义由子类定义
     * （散点=数据值、折线=带中心像素）。
     */
    protected abstract List<double[]> brushPoints(List<Integer> indices);

    /**
     * brush 按下判定（返回 true = 已消费，抑制 zoom band 与图例点击）：
     * brushEnabled 且 press 落在绘图区内 → 登记拖拽起点进入 brush 状态机。
     * zoomBand 位于 plot 之外（下方条带），plot.contains 判定天然排除带体；
     * 已有定格选区时 plot 内再次按下即开新选区——拖距不足单击阈由 release 清除。
     */
    private boolean onBrushPressed(Point p) {
        if (!brushEnabled || lastPlot == null || !lastPlot.contains(p)) return false;
        brushDrag = true;
        brushStart = p;
        brushRect = new Rectangle(p.x, p.y, 0, 0);
        setHover(null); // 拖拽期间抑制 hover/tooltip（spec §6.1）
        hideChartTip();
        repaint();
        return true;
    }

    /** brush 拖拽更新选区矩形（返回 true = 已消费，抑制 zoom 拖动）。 */
    private boolean onBrushDragged(Point p) {
        if (!brushDrag) return false;
        brushRect = normalizeBrushRect(brushStart, p);
        repaint();
        return true;
    }

    /**
     * brush 释放收尾：plot 内单击（选区宽高均 &lt; {@value #BRUSH_CLICK_TOL}px）→ 清除并
     * {@code brushCleared}；否则定格选区 → {@link #hitTestBrush} → 非空命中
     * {@code fireBrushSelected}（同步取 {@link #brushPoints} 坐标明细），无命中 → 清除并
     * {@code brushCleared}。
     */
    private void onBrushReleased(Point p) {
        if (!brushDrag) return;
        brushDrag = false;
        Rectangle sel = normalizeBrushRect(brushStart, p);
        if (sel.width < BRUSH_CLICK_TOL && sel.height < BRUSH_CLICK_TOL) {
            brushRect = null;
            fireBrushCleared();
            repaint();
            return;
        }
        brushRect = sel;
        List<Integer> hits = hitTestBrush(sel);
        if (hits == null || hits.isEmpty()) {
            brushRect = null;
            fireBrushCleared();
        } else {
            fireBrushSelected(hits, brushPoints(hits));
        }
        repaint();
    }

    /** 两角点归一化为正选区矩形（左上角 + 正宽高）。 */
    private static Rectangle normalizeBrushRect(Point a, Point b) {
        int x = Math.min(a.x, b.x);
        int y = Math.min(a.y, b.y);
        return new Rectangle(x, y, Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    /**
     * 绘制当前选区（拖拽中随动/定格保留）：primary {@value #BRUSH_FILL_ALPHA} 填充 +
     * borderBase 虚线 {4,3} 边框（spec §6.1）。paintComponent 末尾调用——覆盖在
     * plot/zoomBand 之上；无选区或零尺寸（单击起点）时不绘制。
     */
    private void paintBrushSelection(Graphics2D g2) {
        Rectangle r = brushRect;
        if (r == null || r.width <= 0 || r.height <= 0) return;
        Graphics2D g3 = (Graphics2D) g2.create();
        try {
            g3.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g3.setColor(withAlpha(theme().getPrimary(), BRUSH_FILL_ALPHA));
            g3.fillRect(r.x, r.y, r.width, r.height);
            // 评审轻微-11：选区虚线随网格线降为 borderLight——同图两档灰（borderBase 比
            // 网格线深一档）属视觉噪点
            g3.setColor(theme().getBorderLight());
            g3.setStroke(new java.awt.BasicStroke(1f, java.awt.BasicStroke.CAP_BUTT,
                    java.awt.BasicStroke.JOIN_MITER, 10f, BRUSH_DASH, 0f));
            g3.drawRect(r.x, r.y, r.width - 1, r.height - 1);
        } finally {
            g3.dispose();
        }
    }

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

    // ==================== paintSeries 单帧 memo（性能，2026-09-29） ====================
    // 一次 paint 内 axisInsets→domain 与 paintPlot/paintZoomThumb 各取一次快照
    // （折线 2-3 次、饼图 3 次全量拆箱拷贝），locateHover 又在每次 MOUSE_MOVED 取一次
    // ——同输入同输出，同帧及静止帧复用同一份。键四元组任一变化即失效：
    //   数据集身份（setChartData 换数据）/ 数据版本（fireChanged，含直接改值后手动通知）
    //   / 系列可见性指纹（toggleSeries 与 Series.setVisible 直改均不经 fireChanged，
    //                     必须独立入键——自检 ⑤b 隐藏系列后 locateHover 依赖新快照）
    //   / tween 进度（动画逐帧插值，帧间进度不同必须重算）
    private ChartData psData;
    private long psVersion = Long.MIN_VALUE;
    private int psVis = 0;
    private float psTweenP = Float.NaN;
    private List<double[]> psSeries = java.util.Collections.emptyList();
    private double[][] psTargets = new double[0][];

    /**
     * 当前绘制快照：每可见系列一个 double[]（tween 插值后；null 值→NaN）。
     * 隐藏系列不在结果中（索引与 data.getSeries() 不再一一对应——子类如需系列
     * 元数据请用 {@link #visibleSeries()}）。
     * 同时把原始目标值记录为下次 tween 起点。
     * <p>单帧 memo：键（数据集/版本/可见性指纹/tween 进度）未变的重复调用返回同一
     * List 与同一 double[] 引用——插值公式确定性 ⇒ 复用值与重算逐位相同（默认渲染
     * 逐位不变）；调用方不得改写返回数组（全部消费方只读，见各子类）。
     */
    protected List<double[]> paintSeries() {
        if (data == null) {
            lastTargets = new double[0][];
            return new ArrayList<double[]>(); // 保持原路径行为（data==null 不入 memo）
        }
        float p = anim.getProgress(A_TWEEN);
        List<Series> all = data.getSeries();
        int vis = 1;
        for (int i = 0; i < all.size(); i++) {
            vis = vis * 31 + (all.get(i).isVisible() ? 1 : 0);
        }
        if (data == psData && data.getVersion() == psVersion && vis == psVis && p == psTweenP) {
            lastTargets = psTargets; // 同帧复用：目标快照同引用重挂（值恒等）
            return psSeries;
        }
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
        psData = data;
        psVersion = data.getVersion();
        psVis = vis;
        psTweenP = p;
        psSeries = out;
        psTargets = snap;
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

    /**
     * 组件级色板覆写（V6 spec §5）：null/空参清除；元素 null 表示该槽回落主题默认表。
     * 优先级：数据级（{@code Series.setOverrideColor}）> 本方法 > 主题默认表。
     * 槽位语义 = 系列绝对序；超槽位循环取模同默认表；主题切换后覆写仍生效。
     */
    public void setPalette(Color... colors) {
        paletteOverride = (colors == null || colors.length == 0) ? null
                : java.util.Arrays.copyOf(colors, colors.length);
        repaint();
    }

    /** 清除组件级色板覆写，恢复主题默认表。 */
    public void clearPalette() { setPalette(); }

    /** 是否存在组件级色板覆写。 */
    public boolean isPaletteOverridden() { return paletteOverride != null; }

    /**
     * 全家族色板唯一入口：返回当前生效色板——无覆写时为主题默认表，覆写存在时为主题默认表
     * 叠加组件级覆写的合成结果。覆写存在时<b>每次调用返回新包装实例</b>，调用方不得缓存其身份
     * （paint 每帧每系列一次调用，V6 规模无碍）；{@code palette} 字段只缓存主题默认表，
     * onThemeUpdated 重解析后覆写照常应用。
     */
    protected ChartPalette palette() {
        if (palette == null) palette = ChartPalette.resolve(theme());
        if (paletteOverride == null) return palette;
        return ChartPalette.overlay(palette, paletteOverride);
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

    /**
     * 值域对齐 nice 刻度比例尺（Y 轴首尾刻度重叠修复）：先取 {@code niceTicks(·,·,5)}，
     * 再以<b>首末刻度</b>为比例尺域。修复前域=数据域，niceTicks 按 floor/ceil 扩展出的
     * 域外首末刻度被 {@code normalize} 钳制到绘图区边缘，与相邻刻度间距 &lt; 文字高 →
     * 字形粘连重叠（用户实测 30/40、120/130）；对齐后首尾刻度恰落绘图区上下边、间距均匀。
     * 单刻度退化（数据域 &lt; 1e-12，各图 domain 均已设防）回退数据域，行为同旧。
     */
    protected static LinearScale tickAlignedScale(double dm0, double dm1) {
        double[] t = LinearScale.niceTicks(dm0, dm1, 5);
        return t.length > 1 ? new LinearScale(t[0], t[t.length - 1])
                            : new LinearScale(dm0, dm1);
    }

    // ==================== 刻度串缓存（性能，2026-09-29） ====================
    // formatTick 每刻度走 BigDecimal 链（setScale+stripTrailingZeros+toPlainString），
    // 且主轴 paintYAxis 画一遍、paintAxisNames 测宽再一遍，副轴 paintSecondaryYAxis
    // 同串格式化两次、secondaryBandWidth 又一遍——每帧同一刻度集重复格式化 2-4 遍。
    // 双槽缓存：键 = 刻度数组内容 + 步长（域不变时 niceTicks 输出逐元素相同，formatTick
    // 确定性 ⇒ 同键必同串）；两槽轮转，主/副轴（及雷达环档）交替调用互不逐出。
    private final double[][] tickCacheKeys = new double[2][];
    private final double[] tickCacheSteps = new double[2];
    private final String[][] tickCacheLabels = new String[2][];
    private int tickCacheSlot;

    /**
     * 刻度集的格式化串数组（缓存共享）：同一刻度集重复调用返回同一 String[] 引用，
     * 供「绘制」与「测宽」两处消费共用一份串（消除同帧重复 BigDecimal 链）。
     * 子类（axisInsets/环档数值等）同享本缓存。
     */
    protected String[] tickLabels(double[] ticks, double step) {
        for (int s = 0; s < 2; s++) {
            double[] key = tickCacheKeys[s];
            if (key != null && tickCacheSteps[s] == step && java.util.Arrays.equals(key, ticks)) {
                return tickCacheLabels[s];
            }
        }
        String[] labels = new String[ticks.length];
        for (int i = 0; i < labels.length; i++) labels[i] = LinearScale.formatTick(ticks[i], step);
        tickCacheSlot ^= 1;
        tickCacheKeys[tickCacheSlot] = ticks.clone();
        tickCacheSteps[tickCacheSlot] = step;
        tickCacheLabels[tickCacheSlot] = labels;
        return labels;
    }

    /** 刻度集最宽格式化串像素宽（经 {@link #tickLabels} 缓存；axisInsets 与
     *  secondaryBandWidth 共用口径：遍历全部刻度取最宽，负值域长标签防低估）。 */
    protected int widestTickWidth(FontMetrics fm, double[] ticks) {
        if (ticks == null || ticks.length == 0) return 0;
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        int w = 0;
        for (String s : tickLabels(ticks, step)) w = Math.max(w, fm.stringWidth(s));
        return w;
    }

    // ==================== 通用双 Y 轴（V2 备忘池，spec §2-§5） ====================

    /**
     * 系列值轴登记：0=左主轴（默认，未登记系列恒主轴），1=右副轴；其他值 IAE 附值
     * （否决枚举——两轴已满，第三轴无语义）。按 Series 实例身份存储（IdentityHashMap）
     * ——系列增删/重排后登记不串位。任意变更 → repaint（外层 plot 布局不变，
     * 内层收缩由子类 paintPlot 承载，无需 revalidate）。
     *
     * @param s    目标系列（null → IAE）
     * @param axis 0=左主轴 / 1=右副轴
     * @throws IllegalArgumentException s 为 null 或 axis ∉ {0,1}（消息附违规值）
     */
    public void setSeriesAxis(Series s, int axis) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        if (axis != 0 && axis != 1) {
            throw new IllegalArgumentException("axis must be 0 or 1: axis=" + axis);
        }
        seriesAxis.put(s, axis);
        layoutStamp++; // 静态层失效：副轴内层收缩/轴线几何随登记直改变（perf2）
        repaint();
    }

    /**
     * 便捷重载：seriesIndex 经 {@code getChartData().getSeries()} 解析后委托上者。
     *
     * @param seriesIndex 系列绝对下标（getChartData().getSeries() 序）
     * @param axis        0=左主轴 / 1=右副轴
     * @throws IllegalArgumentException 未设数据或 seriesIndex 越界（消息附违规值）
     */
    public void setSeriesAxis(int seriesIndex, int axis) {
        if (data == null) throw new IllegalArgumentException("no chart data set");
        List<Series> list = data.getSeries();
        if (seriesIndex < 0 || seriesIndex >= list.size()) {
            throw new IllegalArgumentException(
                    "seriesIndex out of range: index=" + seriesIndex);
        }
        setSeriesAxis(list.get(seriesIndex), axis);
    }

    /** 系列值轴：0=左主轴。未登记 / null → 0（兜底主轴，spec §2）。 */
    public int getSeriesAxis(Series s) {
        Integer a = s == null ? null : seriesAxis.get(s);
        return a == null ? 0 : a.intValue();
    }

    /**
     * 副轴名称（null = 不显示，默认 null）：沿右缘旋转 +90°、垂直居中于绘图区，
     * 位于刻度文字带外侧一格间距。仅影响 {@link #paintSecondaryYAxis} 的名称绘制，
     * 不触发外层布局变化（右带由子类内层收缩承载）。
     */
    public void setSecondaryAxisName(String name) {
        secondaryAxisName = name;
        layoutStamp++; // 静态层失效：名称带加宽改变副轴内层收缩（perf2）
        repaint();
    }

    /** 副轴名称（null = 不显示）。 */
    public String getSecondaryAxisName() { return secondaryAxisName; }

    /**
     * 是否存在可见副轴系列：data 非空且存在 {@code isVisible() && getSeriesAxis==1}
     * 的系列。子类据此决定内层收缩与副轴绘制；隐藏全部副轴系列后自动回落单轴
     * （几何逐值回到 inner==plot，spec §3 零回归口径）。
     */
    protected boolean hasSecondarySeries() {
        if (data == null) return false;
        for (Series s : data.getSeries()) {
            if (s.isVisible() && getSeriesAxis(s) == 1) return true;
        }
        return false;
    }

    /**
     * 副轴刻度带宽度：最宽刻度数字 + 一格间距；名称非空再加名称带（一行 caption 高
     * + 间距）——与左轴 axisInsets 口径镜像（左轴 = 最宽刻度 + spaceXs，名称带由基类
     * 统一加成）。子类在 paintPlot 内层收缩前调用；fm 须为 caption 字体（与绘制同源）。
     *
     * @param fm    caption 字体量测（与 {@link #paintSecondaryYAxis} 同源）
     * @param ticks 副轴刻度（通常 {@code LinearScale.niceTicks(副域, 5)}）
     */
    protected int secondaryBandWidth(FontMetrics fm, double[] ticks) {
        int w = ticks != null && ticks.length > 1 ? widestTickWidth(fm, ticks) : 0;
        w += theme().getSpaceXs();
        if (secondaryAxisName != null) w += fm.getHeight() + theme().getSpaceXs();
        return w;
    }

    /**
     * 右副轴通用绘制：右缘竖轴线（borderLighter，与左轴轴线/网格同档——评审批 D
     * 惯例）+ 右侧刻度文字（axisTextColor，plot 右缘外一格间距处左对齐；域外刻度
     * 防御同 {@link #paintYAxis}——比例尺域外的刻度跳过，防 normalize 钳边致字形
     * 粘连）+ 可选名称（{@link #setSecondaryAxisName} 非 null 时沿右缘旋转 +90°，
     * 位于刻度文字带外侧一格间距、垂直居中于绘图区；+2 基线微调同 paintAxisNames
     * ——+90° 字形自基线向右伸展，基线即字形内缘）。
     * <p>调用位次与左轴同层：<b>轴/网格之后、参考线与系列之前</b>（spec §3）。
     * plot 传<b>内层收缩矩形</b>——副轴开启时子类已按 {@link #secondaryBandWidth}
     * 收缩，右轴画在内层右缘，带宽恰容刻度与名称（Pareto 内嵌右轴同款几何）。
     * 文字 AA 由 {@link #axisTextColor} 保证（≥4.5:1，spec §7-8）。
     *
     * @param g2    图形上下文
     * @param plot  绘图区（副轴开启时为内层收缩矩形）
     * @param ys    副轴比例尺（tickAlignedScale 域对齐）
     * @param ticks 副轴刻度
     */
    protected void paintSecondaryYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        if (ticks == null || ticks.length == 0) return; // 与 secondaryBandWidth 的 null 防御契约一致
        paintSecondaryYAxisGeometry(g2, plot);
        paintSecondaryYAxisText(g2, plot, ys, ticks);
    }

    /** 副轴<b>几何</b>（静态层通道，perf2）：右缘竖轴线（borderLighter，与左轴同档）。 */
    protected void paintSecondaryYAxisGeometry(Graphics2D g2, Rectangle plot) {
        g2.setColor(theme().getBorderLighter());
        int ax = plot.x + plot.width;
        g2.drawLine(ax, plot.y, ax, plot.y + plot.height);
    }

    /** 副轴<b>文字</b>（动态层通道，perf2）：右侧刻度数字 + 可选名称（动态直绘，LCD 保真）。 */
    protected void paintSecondaryYAxisText(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        if (ticks == null || ticks.length == 0) return;
        int ax = plot.x + plot.width;
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        // 右侧刻度文字（左对齐 plot 右缘 + gap；域外刻度防御同 paintYAxis）。
        // 格式化一次共用（原实现画一遍 + 副轴名测宽再遍历格式化一遍——同串 BigDecimal 链×2）
        g2.setColor(axisTextColor(theme()));
        double dmin = ys.getDomainMin(), dmax = ys.getDomainMax();
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        String[] labels = tickLabels(ticks, step);
        int maxW = 0;
        if (labels.length > 1) {
            for (String s : labels) maxW = Math.max(maxW, fm.stringWidth(s));
        }
        for (int i = 0; i < ticks.length; i++) {
            double t = ticks[i];
            if (t < dmin - 1e-9 || t > dmax + 1e-9) continue;
            int py = plotY(ys, plot, t);
            g2.drawString(labels[i], ax + gap, py + fm.getAscent() / 2f - 1f);
        }
        // 可选副轴名称：刻度带外侧一格间距，垂直居中；旋转 +90°（左轴 -90° 镜像）
        if (secondaryAxisName != null) {
            Graphics2D g3 = (Graphics2D) g2.create();
            try {
                int x = ax + gap + maxW + gap + 2; // +2 旋转基线微调（paintAxisNames 同式）
                g3.translate(x, plot.y + plot.height / 2f);
                g3.rotate(Math.PI / 2);
                g3.drawString(secondaryAxisName, -fm.stringWidth(secondaryAxisName) / 2f, 0f);
            } finally {
                g3.dispose();
            }
        }
    }

    // ==================== 布局与绘制 ====================

    /**
     * preferredSize 自治（spec §9.5）：显式 {@code setPreferredSize} 恒优先（demo 双设与
     * 业务覆写不受影响）；否则父容器存在且宽度 &gt; 0 时返回填充父容器可用区的尺寸
     * （宽/高各以 240×160 兜底）；无父容器（pack 前独立摆放）返回默认 480×320。
     */
    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        Container parent = getParent();
        if (parent != null && parent.getWidth() > 0) {
            Insets in = parent.getInsets();
            int w = Math.max(MIN_PREF_W, parent.getWidth() - in.left - in.right);
            int h = Math.max(MIN_PREF_H, parent.getHeight() - in.top - in.bottom);
            return new Dimension(w, h);
        }
        return new Dimension(DEFAULT_PREF_W, DEFAULT_PREF_H);
    }

    /**
     * 主绘制入口：尺寸为正时按 {@link #isPlotLayered()} 分流——已迁移子类走
     * 「静态面 blit + 动态直绘」分层帧，未迁移子类走原全量路径（渲染逐字节不变）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            // 分层缓存（perf2）：已迁移子类双通道（静态几何面 + 动态直绘）；未迁移子类
            // 走原全量路径，渲染逐字节不变
            if (isPlotLayered()) {
                paintLayeredFrame(g2, w, h);
            } else {
                paintFullFrame(g2, w, h);
            }
        } finally {
            g2.dispose();
        }
    }

    /** 未分层原路径：逐语句保持 paintComponent 原实现（未迁移子类零回归红线）。 */
    private void paintFullFrame(Graphics2D g2, int w, int h) {
        int pad = theme().getSpaceGroup();
        FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        Point axis = axisInsets(capFm); // 子类轴标注边距（left, bottom）
        // 轴名称带（基类统一加成）：名称非空时各加一行 caption 高 + 间距；
        // 双 null（默认）零加成——渲染与布局逐像素零变化
        if (yAxisName != null) axis.x += capFm.getHeight() + theme().getSpaceXs();
        if (xAxisName != null) axis.y += capFm.getHeight() + theme().getSpaceXs();
        // 斜排高度预算（用户实测缺陷1）：仅单标签宽于轴宽的 45° 斜排模式加高 x 轴
        // 下边距；默认/仅抽稀时恒 0——布局逐像素零变化（见 xLabelRotateBudget）
        axis.y += xLabelRotateBudget(capFm, w - pad * 2 - axis.x);
        int y = pad;
        if (title != null) {
            FontMetrics tFm = g2.getFontMetrics(theme().getFontSubtitle());
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontSubtitle());
            g2.drawString(title, pad + axis.x, y + tFm.getAscent());
            // 间距 S3/R4：标题↔下方 SM(8)→MD(16)（全族基线像素下移 8px，探针多从
            // lastPlotRect 活算自愈；无标题路径零变化）
            y += tFm.getHeight() + theme().getSpaceMd();
        }
        legendItemRects.clear();
        List<LegendItem> items = legendItems();
        if (legendVisible && !items.isEmpty()) {
            g2.setFont(theme().getFontCaption());
            float legendP = anim.getProgress(A_LEGEND);
            int x = pad + axis.x;
            // 竖排：逐项下行，长文字按绘图区可用宽度省略号截断（用户需求）
            int vMaxText = legendVertical
                    ? Math.max(40, w - pad * 2 - axis.x - SWATCH - theme().getSpaceXs())
                    : Integer.MAX_VALUE;
            int[] nameW = legendNameWidths(items, capFm); // 名宽缓存（性能）
            for (int i = 0; i < items.size(); i++) {
                LegendItem it = items.get(i);
                int tw = nameW[i];
                String shown = it.name;
                int ry = legendVertical ? y + i * LEGEND_ROW_H : y;
                if (legendVertical && tw > vMaxText) {
                    shown = AstSelect.ellipsize(capFm, it.name, vMaxText);
                    tw = capFm.stringWidth(shown);
                }
                Rectangle r = new Rectangle(x, ry, SWATCH + theme().getSpaceXs() + tw, LEGEND_ROW_H);
                legendItemRects.add(r);
                float a = legendAlpha(it, legendP);
                Color sw = withAlpha(it.color, a);
                g2.setColor(sw);
                fillRoundRect(g2, r.x, r.y + (LEGEND_ROW_H - SWATCH) / 2, SWATCH, SWATCH,
                        theme().getRadiusSmall());
                g2.setColor(withAlpha(it.on ? theme().getTextRegular() : theme().getTextPlaceholder(), a));
                g2.drawString(shown, r.x + SWATCH + theme().getSpaceXs(),
                        ry + (LEGEND_ROW_H + capFm.getAscent()) / 2f - 1);
                if (!legendVertical) x += r.width + theme().getSpaceInline();
            }
            y += (legendVertical ? items.size() * LEGEND_ROW_H : LEGEND_ROW_H)
                    + theme().getSpaceElement();
        }
        Rectangle plot = new Rectangle(pad + axis.x, y,
                w - pad * 2 - axis.x, h - y - pad - axis.y);
        if (zoomEnabled) plot.height = Math.max(0, plot.height - zoomBandStripHeight());
        lastPlot = plot;
        paintPlot(g2, plot, anim.getProgress(A_ENTER), anim.getProgress(A_TWEEN));
        // F7-c：crosshair 轴指针（paintPlot 之后、zoomBand 之前——线在图元之上、滑块带之下）
        if (crosshairEnabled && hoverCategory >= 0 && isShowing() && getChartData() != null) {   // B5
            int n = getChartData().getCategoryCount();
            if (n > 0 && hoverCategory < n) {
                org.swelement.chart.CategoryScale cs = new org.swelement.chart.CategoryScale(n);
                int cx = (int) (plot.x + cs.bandCenter(hoverCategory) * plot.width);
                g2.setColor(theme().getPrimaryTextDeep());
                g2.setStroke(CROSSHAIR_STROKE);
                g2.drawLine(cx, plot.y, cx, plot.y + plot.height);
                g2.setStroke(new java.awt.BasicStroke(1f));
            }
        }
        if (zoomEnabled) {
            zoomBand = new Rectangle(plot.x, plot.y + plot.height + theme().getSpaceSm(),
                    plot.width, ZOOM_BAND_H);
            paintZoomBand(g2, zoomBand);
        } else {
            zoomBand = null;
        }
        paintBrushSelection(g2); // 框选选区（V5 T8）：覆盖在 plot/zoomBand 之上
    }

    // ==================== 分层帧（perf2-chartlayer，2026-09-30） ====================
    // A_HOVER(150ms≈15帧)/A_ENTER/A_TWEEN(slow 300ms≈30帧) 每帧全图自绘是仪表盘多图
    // 场景核心成本。已迁移子类拆两路：与动画进度无关的静态几何（轴线/网格/滑块带轨道）
    // 缓存到离屏面，键不变帧一次 blit；其余（全部文字 + 系列 + hover + brush）每帧直绘。
    // 文字不入静态层的实证依据：加速面（D3D/OGL）与软件路径的 LCD 子像素合成/AA 覆盖率
    // 舍入不逐位一致（本机探针：几何 765px、文字 165px 差异），且图表组件透明底
    // （AstAbstractComponent setOpaque(false)），文字离屏化会同时破坏屏上 ClearType 观感
    // 与双路像素断言——故分层边界 = 几何（静态）/ 文字+系列（动态）。

    /** 一帧纯布局结果（无绘制副作用；分层路径供键计算/静态渲染/动态绘制三方共用）。 */
    private static final class ChartLayout {
        final int w, h;
        final int pad;
        /** 轴标注边距（left, bottom）——轴名带与斜排预算并入后的终值。 */
        final Point axis;
        final Rectangle plot;
        /** dataZoom 滑块带矩形（null = 无带）。 */
        final Rectangle band;

        ChartLayout(int w, int h, int pad, Point axis, Rectangle plot, Rectangle band) {
            this.w = w;
            this.h = h;
            this.pad = pad;
            this.axis = axis;
            this.plot = plot;
            this.band = band;
        }
    }

    /**
     * 布局计算：与 {@link #paintFullFrame} 同源公式（pad/axisInsets/轴名带/斜排预算/
     * 标题高/图例高/plot/滑块带），但不做任何绘制——静态层键（plot 矩形承载全部布局
     * 后果：标题/图例增删、轴名、字体变化均以 plot 变化进入失效键）。
     */
    private ChartLayout computeChartLayout(Graphics2D g2, int w, int h) {
        int pad = theme().getSpaceGroup();
        FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        Point axis = axisInsets(capFm);
        if (yAxisName != null) axis.x += capFm.getHeight() + theme().getSpaceXs();
        if (xAxisName != null) axis.y += capFm.getHeight() + theme().getSpaceXs();
        axis.y += xLabelRotateBudget(capFm, w - pad * 2 - axis.x);
        int y = pad;
        if (title != null) {
            y += g2.getFontMetrics(theme().getFontSubtitle()).getHeight() + theme().getSpaceMd();
        }
        List<LegendItem> items = legendItems();
        if (legendVisible && !items.isEmpty()) {
            y += (legendVertical ? items.size() * LEGEND_ROW_H : LEGEND_ROW_H)
                    + theme().getSpaceElement();
        }
        Rectangle plot = new Rectangle(pad + axis.x, y,
                w - pad * 2 - axis.x, h - y - pad - axis.y);
        Rectangle band = null;
        if (zoomEnabled) {
            plot.height = Math.max(0, plot.height - zoomBandStripHeight());
            band = new Rectangle(plot.x, plot.y + plot.height + theme().getSpaceSm(),
                    plot.width, ZOOM_BAND_H);
        }
        return new ChartLayout(w, h, pad, axis, plot, band);
    }

    /** 分层帧：静态面 blit（键失效时先重渲染）→ 动态层直绘。 */
    private void paintLayeredFrame(Graphics2D g2, int w, int h) {
        ChartLayout L = computeChartLayout(g2, w, h);
        lastPlot = L.plot;
        zoomBand = L.band;
        float enterP = anim.getProgress(A_ENTER);
        float tweenP = anim.getProgress(A_TWEEN);
        // 静态层：缓存面 blit；无可用面（headless/GC 不可解析/创建失败）→ 静态内容
        // 直绘（分层路径永不缺层——回退的是缓存不是内容）
        if (!blitStaticLayer(g2, L, enterP, tweenP)) {
            paintPlotLayers(g2, L.plot, enterP, tweenP, true);
            if (L.band != null) paintZoomBandTrack(g2, L.band);
        }
        // 动态层：标题/图例（文字+色块，LCD 直绘保屏上观感）→ 子类动态通道 → 滑块带
        // 覆盖物（缩略随 tween 插值）→ brush 框
        paintDynamicChrome(g2, L);
        paintPlotLayers(g2, L.plot, enterP, tweenP, false);
        if (L.band != null) paintZoomBandOverlay(g2, L.band);
        paintBrushSelection(g2);
    }

    /** 动态 chrome：标题文字 + 图例（布局/命中矩形/色块/文字——与 paintFullFrame 逐语句同源）。 */
    private void paintDynamicChrome(Graphics2D g2, ChartLayout L) {
        int y = L.pad;
        if (title != null) {
            FontMetrics tFm = g2.getFontMetrics(theme().getFontSubtitle());
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontSubtitle());
            g2.drawString(title, L.pad + L.axis.x, y + tFm.getAscent());
            y += tFm.getHeight() + theme().getSpaceMd();
        }
        legendItemRects.clear();
        List<LegendItem> items = legendItems();
        if (legendVisible && !items.isEmpty()) {
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            g2.setFont(theme().getFontCaption());
            float legendP = anim.getProgress(A_LEGEND);
            int x = L.pad + L.axis.x;
            int vMaxText = legendVertical
                    ? Math.max(40, L.w - L.pad * 2 - L.axis.x - SWATCH - theme().getSpaceXs())
                    : Integer.MAX_VALUE;
            int[] nameW = legendNameWidths(items, capFm); // 名宽缓存（性能）
            for (int i = 0; i < items.size(); i++) {
                LegendItem it = items.get(i);
                int tw = nameW[i];
                String shown = it.name;
                int ry = legendVertical ? y + i * LEGEND_ROW_H : y;
                if (legendVertical && tw > vMaxText) {
                    shown = AstSelect.ellipsize(capFm, it.name, vMaxText);
                    tw = capFm.stringWidth(shown);
                }
                Rectangle r = new Rectangle(x, ry, SWATCH + theme().getSpaceXs() + tw, LEGEND_ROW_H);
                legendItemRects.add(r);
                float a = legendAlpha(it, legendP);
                Color sw = withAlpha(it.color, a);
                g2.setColor(sw);
                fillRoundRect(g2, r.x, r.y + (LEGEND_ROW_H - SWATCH) / 2, SWATCH, SWATCH,
                        theme().getRadiusSmall());
                g2.setColor(withAlpha(it.on ? theme().getTextRegular() : theme().getTextPlaceholder(), a));
                g2.drawString(shown, r.x + SWATCH + theme().getSpaceXs(),
                        ry + (LEGEND_ROW_H + capFm.getAscent()) / 2f - 1);
                if (!legendVertical) x += r.width + theme().getSpaceInline();
            }
        }
    }

    private Color withAlpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(Math.max(0f, Math.min(1f, a)) * 255f));
    }

    // ==================== 静态层缓存面（VolatileImage / BufferedImage 回退，perf2） ====================

    /** 全透明清面色（配合 AlphaComposite.Src 清面——VI 初始内容未定义，BI 复用防残留）。 */
    private static final Color FULLY_TRANSPARENT = new Color(0, 0, 0, 0);

    /** 静态层缓存键：任一分量变 → 重建。动画进度（enter/tween/hover/legend）<b>不入键</b>——
     *  协议契约静态层内容与动画无关，动画帧复用静态层正是本优化的目的。 */
    private static final class StaticLayerKey {
        /** 组件尺寸（缓存面尺寸）。 */
        final int w, h;
        /** 数据集身份（setChartData 换集）。 */
        final ChartData data;
        /** 数据版本（fireChanged/append 等一切经 ChartData 的变更）。 */
        final long dataVersion;
        /** 主题代（onThemeUpdated 递增——颜色/字体/间距 token 全部后果）。 */
        final int themeGeneration;
        /** 绘图区矩形：承载全部布局后果（尺寸/标题/图例/轴名/斜排预算/字体测量）。 */
        final Rectangle plot;
        /** 滑块带开关与缩放窗口（带几何存在性 + 窗位 + 纵向网格密度——坐标域）。 */
        final boolean zoomEnabled;
        final double zoomStart, zoomEnd;
        /** 系列可见性指纹（副轴收缩/网格密度；直改可见性不经 fireChanged，须独立入键——
         *  与 paintSeries memo 同款教训）。 */
        final int visFingerprint;
        /** 直改布局计数（setSeriesAxis / setSecondaryAxisName——不经数据版本与 plot 的内层收缩）。 */
        final int layoutStamp;
        /** 参考线变更戳（addRefLine/clearReferenceLines 递增——增删线不走 fireChanged，
         *  线本身与其折叠值域 foldReferenceDomain 均属静态层内容，须独立入键）。 */
        final int refLineStamp;

        StaticLayerKey(int w, int h, ChartData data, long dataVersion, int themeGeneration,
                       Rectangle plot, boolean zoomEnabled, double zoomStart, double zoomEnd,
                       int visFingerprint, int layoutStamp, int refLineStamp) {
            this.w = w;
            this.h = h;
            this.data = data;
            this.dataVersion = dataVersion;
            this.themeGeneration = themeGeneration;
            this.plot = plot;
            this.zoomEnabled = zoomEnabled;
            this.zoomStart = zoomStart;
            this.zoomEnd = zoomEnd;
            this.visFingerprint = visFingerprint;
            this.layoutStamp = layoutStamp;
            this.refLineStamp = refLineStamp;
        }

        /**
         * 缓存键值相等：全部键分量（尺寸/数据集身份/数据版本/主题代/绘图区/zoom 开关与
         * 窗口/系列可见性指纹/直改布局戳）逐项相等才视为同一静态层内容。
         *
         * @param o 比较对象
         * @return 键分量全等返回 true
         */
        @Override
        public boolean equals(Object o) {
            if (!(o instanceof StaticLayerKey)) return false;
            StaticLayerKey k = (StaticLayerKey) o;
            return w == k.w && h == k.h && data == k.data && dataVersion == k.dataVersion
                    && themeGeneration == k.themeGeneration && plot.equals(k.plot)
                    && zoomEnabled == k.zoomEnabled && zoomStart == k.zoomStart
                    && zoomEnd == k.zoomEnd && visFingerprint == k.visFingerprint
                    && layoutStamp == k.layoutStamp && refLineStamp == k.refLineStamp;
        }

        /**
         * 与 {@link #equals} 一致的键哈希（31 混合，zoom 边界取 raw 位高低半段参与）。
         *
         * @return 键哈希值
         */
        @Override
        public int hashCode() {
            int c = 31 * w + h;
            c = 31 * c + (data == null ? 0 : System.identityHashCode(data));
            c = 31 * c + (int) (dataVersion ^ (dataVersion >>> 32));
            c = 31 * c + themeGeneration;
            c = 31 * c + plot.hashCode();
            c = 31 * c + (zoomEnabled ? 1 : 0);
            c = 31 * c + (int) (Double.doubleToRawLongBits(zoomStart) >>> 32);
            c = 31 * c + (int) Double.doubleToRawLongBits(zoomEnd);
            c = 31 * c + visFingerprint;
            c = 31 * c + layoutStamp;
            return 31 * c + refLineStamp;
        }
    }

    /** VI 主面（逐位校验通过的环境启用；null = 未建/已释放）。 */
    private VolatileImage staticVi;
    /** BI 软件面回退（D3D/OGL 管线像素不等、headless、VI 创建失败）。 */
    private BufferedImage staticBi;
    /** 当前缓存面内容键（两面对独占使用）；null = 面内容无效。 */
    private StaticLayerKey staticKey;
    /** VI 创建/使用失败烙印（会话内永久回退 BI，避免每帧重试失败路径）。 */
    private boolean viUnavailable;
    /** 主题代计数（onThemeUpdated 递增，入键）。 */
    private int themeGeneration;
    /** 直改布局计数（setSeriesAxis / setSecondaryAxisName 递增，入键）。 */
    private int layoutStamp;
    /** 参考线变更计数（addRefLine/clearReferenceLines 递增，入键）。 */
    private int refLineStamp;
    /** 自检探针：静态层重建次数（renderStaticLayer 实际执行）。 */
    int staticLayerBuildCount;
    /** 自检探针：静态层命中次数（键不变直接 blit 的帧）。 */
    int staticLayerHitCount;

    /** 当前静态层缓存键（数据/主题/布局/坐标域/可见性全量入键——见 StaticLayerKey）。 */
    private StaticLayerKey buildStaticLayerKey(ChartLayout L) {
        int vis = 1;
        if (data != null) {
            List<Series> all = data.getSeries();
            for (int i = 0; i < all.size(); i++) {
                vis = vis * 31 + (all.get(i).isVisible() ? 1 : 0);
            }
        }
        return new StaticLayerKey(L.w, L.h, data,
                data == null ? Long.MIN_VALUE : data.getVersion(),
                themeGeneration, L.plot, zoomEnabled,
                zoom.getStart(), zoom.getEnd(), vis, layoutStamp, refLineStamp);
    }

    /**
     * 静态层输出到帧图形：返回 true = 已 blit（命中或重渲染后）；false = 无可用缓存面
     * （headless/GC 不可解析/面创建失败——调用方直绘静态内容，回退的是缓存不是内容）。
     * <p>VolatileImage 舞蹈（ThemeTransition.captureWindows 同款加速面纪律）：
     * validate → {@code IMAGE_INCOMPATIBLE} 重建面 / {@code IMAGE_RESTORED} 内容失效 →
     * 键变时渲染 → drawImage → {@code contentsLost()} 复检整循环（显示途中面丢失则
     * 重走一遍）。BI 回退面无丢失语义，键检查直通。
     */
    private boolean blitStaticLayer(Graphics2D g2, ChartLayout L, float enterP, float tweenP) {
        StaticLayerKey key = buildStaticLayerKey(L);
        // ---- VI 主路：逐位校验通过 + 本会话未烙印失败 ----
        if (!viUnavailable && volatileLayerSafe()) {
            GraphicsConfiguration gc = resolveGraphicsConfig();
            VolatileImage vi = staticVi;
            if (gc != null) {
                try {
                    do {
                        if (vi == null || vi.getWidth() != L.w || vi.getHeight() != L.h) {
                            if (vi != null) vi.flush();
                            vi = gc.createCompatibleVolatileImage(L.w, L.h, VolatileImage.TRANSLUCENT);
                            staticKey = null;
                        }
                        int vc = vi.validate(gc);
                        if (vc == VolatileImage.IMAGE_INCOMPATIBLE) {
                            vi.flush();
                            vi = gc.createCompatibleVolatileImage(L.w, L.h, VolatileImage.TRANSLUCENT);
                            staticKey = null;
                        } else if (vc == VolatileImage.IMAGE_RESTORED) {
                            staticKey = null; // 内容丢失后恢复为空白——必须重渲染
                        }
                        if (!key.equals(staticKey)) {
                            Graphics2D sg = vi.createGraphics();
                            try {
                                renderStaticLayer(sg, L, enterP, tweenP);
                            } finally {
                                sg.dispose();
                            }
                            staticKey = key;
                            staticLayerBuildCount++;
                        } else {
                            staticLayerHitCount++;
                        }
                        g2.drawImage(vi, 0, 0, null);
                    } while (vi.contentsLost());
                    staticVi = vi;
                    return true;
                } catch (Exception e) {
                    viUnavailable = true; // 本会话回退 BI（下次 paint 生效）
                    if (vi != null) vi.flush();
                    if (staticVi != null) staticVi.flush();
                    staticVi = null;
                    staticKey = null;
                } catch (OutOfMemoryError e) {
                    viUnavailable = true;
                    if (vi != null) vi.flush();
                    if (staticVi != null) staticVi.flush();
                    staticVi = null;
                    staticKey = null; // 面分配失败：回退直绘（下一行 return false 路径）
                    return false;
                }
            }
        }
        // ---- BI 软件面回退：与直绘同一软件光栅器（逐位同源由双路 samePixels 自检实证） ----
        BufferedImage bi = staticBi;
        if (bi == null || bi.getWidth() != L.w || bi.getHeight() != L.h || !key.equals(staticKey)) {
            bi = new BufferedImage(L.w, L.h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D sg = bi.createGraphics();
            try {
                renderStaticLayer(sg, L, enterP, tweenP);
            } finally {
                sg.dispose();
            }
            staticLayerBuildCount++;
            staticBi = bi;
            staticKey = key;
        } else {
            staticLayerHitCount++;
        }
        g2.drawImage(bi, 0, 0, null);
        return true;
    }

    /**
     * 静态层内容渲染（面无关——同一函数渲染进 VI 或 BI，分层分解与面型解耦）：
     * 清面 → 渲染提示对齐 → 子类静态几何（{@code paintPlotLayers staticPass}）→
     * 滑块带轨道/窗底。<b>不含任何文字</b>（LCD 子像素合成差异，见分层帧节注释）。
     */
    private void renderStaticLayer(Graphics2D sg, ChartLayout L, float enterP, float tweenP) {
        sg.setComposite(java.awt.AlphaComposite.Src);
        sg.setColor(FULLY_TRANSPARENT);
        sg.fillRect(0, 0, L.w, L.h);
        sg.setComposite(java.awt.AlphaComposite.SrcOver);
        applyStaticHints(sg);
        paintPlotLayers(sg, L.plot, enterP, tweenP, true);
        if (L.band != null) paintZoomBandTrack(sg, L.band);
    }

    /**
     * 静态层渲染提示：与 {@code AstAbstractComponent.createGraphics} 同源逻辑（AA /
     * STROKE_PURE / 桌面文字 AA 优先、缺失回落 LCD_HRGB）。静态层当前不含文字，但保持
     * 同源提示使未来入层内容口径与直绘一致。自持副本而非改基类：createGraphics 是全体
     * 组件热路径（并行改动域），本副本只随图表静态层演进。
     */
    private static void applyStaticHints(Graphics2D g2) {
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL,
                java.awt.RenderingHints.VALUE_STROKE_PURE);
        boolean hasTextAA = false;
        Object raw = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (raw instanceof Map) {
            try {
                @SuppressWarnings("unchecked")
                Map<java.awt.RenderingHints.Key, Object> hints =
                        (Map<java.awt.RenderingHints.Key, Object>) raw;
                if (!hints.isEmpty()) {
                    g2.addRenderingHints(hints);
                    hasTextAA = hints.containsKey(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING);
                }
            } catch (ClassCastException ignored) {
                // 非 JDK 期望的 map 类型，保持默认
            }
        }
        if (!hasTextAA) {
            g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        }
    }

    /** VI 逐位校验结果（会话级缓存；null = 未校验）。 */
    private static volatile Boolean volatileLayerSafe;

    /**
     * VolatileImage 逐位能力校验（一次性，会话缓存）：静态层全部图元类型（AA 横/斜线、
     * 虚线、圆角填充、半透明填充）分别渲染进 TRANSLUCENT VI 与 BI，逐位比对。
     * D3D/OGL 管线的加速面 AA 覆盖率舍入与软件路径不一致（perf2 探针实测：本机 D3D
     * 几何 765px 差异、LCD 文字 165px 差异）→ false 回退 BI 软件面；软件管线
     * （如 {@code -Dsun.java2d.d3d=false}）下 VI 由同一软件循环渲染 → true。
     * headless / 默认屏配置不可得 → false。
     */
    private static boolean volatileLayerSafe() {
        Boolean v = volatileLayerSafe;
        if (v != null) return v.booleanValue();
        synchronized (AstChart.class) {
            if (volatileLayerSafe != null) return volatileLayerSafe.booleanValue();
            boolean ok = false;
            try {
                if (!GraphicsEnvironment.isHeadless()) {
                    GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .getDefaultScreenDevice().getDefaultConfiguration();
                    if (gc != null) {
                        ok = calibrateVolatileOn(gc);
                    }
                }
            } catch (Throwable t) {
                ok = false;
            }
            volatileLayerSafe = Boolean.valueOf(ok);
            return ok;
        }
    }

    /** 校准主体：VI/BI 双面同图元渲染 + 逐位比对（失败/异常一律 false）。 */
    private static boolean calibrateVolatileOn(GraphicsConfiguration gc) {
        final int w = 41, h = 29;
        BufferedImage ref = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D rg = ref.createGraphics();
        try {
            applyStaticHints(rg);
            paintCalibration(rg, w, h);
        } finally {
            rg.dispose();
        }
        VolatileImage vi = gc.createCompatibleVolatileImage(w, h, VolatileImage.TRANSLUCENT);
        try {
            do {
                if (vi.validate(gc) == VolatileImage.IMAGE_INCOMPATIBLE) return false;
                Graphics2D vg = vi.createGraphics();
                try {
                    applyStaticHints(vg);
                    paintCalibration(vg, w, h);
                } finally {
                    vg.dispose();
                }
            } while (vi.contentsLost());
            BufferedImage shot = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D sg = shot.createGraphics();
            try {
                sg.drawImage(vi, 0, 0, null);
            } finally {
                sg.dispose();
            }
            return samePixels(ref, shot);
        } finally {
            vi.flush();
        }
    }

    /** 校准图元集：静态层图元类型代表样本（半透明填充兼暴露 BITMASK 1-bit alpha 量化）。
     *  <p>色值走主题 token（B2 令牌纪律）：网格线 = borderLighter、参考线 = borderBase、
     *  圆角填充 = primary、半透明圆 = success@0.35α；light 系主题逐位不变
     *  （#EBEEF5 / #DCDFE6 / #409EFF / #67C23A@89）。本方法只服务加速通道像素比对，
     *  不进入任何产品绘制路径。</p> */
    private static void paintCalibration(Graphics2D g2, int w, int h) {
        org.swelement.core.theme.Theme th = org.swelement.core.theme.ThemeManager.getCurrent();
        g2.setComposite(java.awt.AlphaComposite.Src);
        g2.setColor(FULLY_TRANSPARENT);
        g2.fillRect(0, 0, w, h);
        g2.setComposite(java.awt.AlphaComposite.SrcOver);
        g2.setColor(th.getBorderLighter());
        g2.drawLine(2, 3, w - 2, 3);            // 水平网格线
        g2.drawLine(5, 2, 9, h - 2);            // 斜线（AA 覆盖率路径）
        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f, 3f}, 0f));
        g2.setColor(th.getBorderBase());
        g2.drawLine(2, h - 5, w - 2, h - 5);    // 虚线（参考线描边）
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(th.getPrimary());
        g2.fillRoundRect(2, 8, 12, 12, 4, 4);   // 圆角填充（图例色块/滑块带轨道）
        Color sc = th.getSuccess();
        g2.setColor(new Color(sc.getRed(), sc.getGreen(), sc.getBlue(), 89)); // 0.35 alpha（图例弱化项）
        g2.fillOval(20, 10, 9, 9);
        g2.drawOval(w - 14, 10, 10, 10);        // AA 圆环（marker）
    }

    /** 组件 GC；游离组件（无 peer 无父窗——离屏自检常态）回落默认屏配置；不可得返回 null。 */
    private GraphicsConfiguration resolveGraphicsConfig() {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        if (gc != null) return gc;
        try {
            return GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 释放静态层缓存面（removeNotify；下次 paint 按需重建）。内存护栏：单图一面、
     * 尺寸 = 组件尺寸——N 图仪表盘静态层合计 ≈ N × W × H × 4B（480×320 单图 ≈ 0.6MB）。
     */
    private void releaseStaticLayer() {
        if (staticVi != null) {
            staticVi.flush();
            staticVi = null;
        }
        staticBi = null;
        staticKey = null;
    }

    /** 自检探针：静态层缓存面是否已释放（removeNotify 后应为 true）。 */
    boolean staticLayerReleased() {
        return staticVi == null && staticBi == null && staticKey == null;
    }

    /** 自检/诊断探针：当前环境静态层缓存面型（headless 回退 / VI 逐位校准 / BI 校准回退）。 */
    static String staticLayerSurfaceName() {
        if (GraphicsEnvironment.isHeadless()) return "BufferedImage (headless 回退)";
        return volatileLayerSafe() ? "VolatileImage (逐位校准通过)"
                : "BufferedImage (加速管线像素不等, 校准回退)";
    }

    // ==================== 图例名宽缓存（性能，2026-09-29） ====================
    // 每图例项每帧 stringWidth(name)（横排/竖排各一遍）。名宽是 (名列表, 字体) 的
    // 纯函数——以名列表内容与字体为键（Series.setName 直改不经 fireChanged，故不以
    // 数据版本为键；同名列表换字体（主题切换）自然失配重算）。
    private List<String> legendNamesKey;
    private java.awt.Font legendFontKey;
    private int[] legendNameWidthsCache;

    /** 图例项名宽数组（缓存共享）：名列表与字体未变的重复调用零测量。
     *  竖排超长名的省略号截断仍即时测量（罕见路径，保持原行为）。 */
    private int[] legendNameWidths(List<LegendItem> items, FontMetrics fm) {
        List<String> names = new ArrayList<String>(items.size());
        for (LegendItem it : items) names.add(it.name);
        java.awt.Font f = fm.getFont();
        if (f.equals(legendFontKey) && names.equals(legendNamesKey)
                && legendNameWidthsCache != null && legendNameWidthsCache.length == names.size()) {
            return legendNameWidthsCache;
        }
        int[] widths = new int[names.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = fm.stringWidth(names.get(i));
        legendNamesKey = names;
        legendFontKey = f;
        legendNameWidthsCache = widths;
        return widths;
    }

    /** 最近一次绘制的绘图区矩形（包私有，自检用）。 */
    Rectangle lastPlotRect() { return lastPlot; }

    /** 值 → 绘图区像素 y（上大下小）。 */
    protected int plotY(LinearScale ys, Rectangle plot, double v) {
        return (int) Math.round(plot.y + plot.height * (1d - ys.normalize(v)));
    }

    /** 水平网格线 + 左侧刻度文字 + 底部轴线 + 轴名称（{@link #paintAxisNames}）。
     *  分层缓存（perf2）：本方法 = {@link #paintYAxisGeometry} + {@link #paintYAxisText}
     *  顺序组合——几何入静态层、文字入动态层，未分层路径两者相邻调用，像素不变。 */
    protected void paintYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        paintYAxisGeometry(g2, plot, ys, ticks);
        paintYAxisText(g2, plot, ys, ticks);
    }

    /**
     * Y 轴<b>几何</b>（静态层通道，perf2）：水平网格线（不含底边）+ 底部轴线。
     * 内容只依赖尺寸/数据域/主题/zoom——与 enter/tween/hover 进度无关。
     */
    protected void paintYAxisGeometry(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        // 域外刻度防御（域对齐后理论不触发）：normalize 会把域外值钳到绘图区边缘致字形
        // 粘连——比例尺域外（含容差）的刻度跳过网格线与文字，绘制恒在域内均匀展开
        double dmin = ys.getDomainMin(), dmax = ys.getDomainMax();
        // 网格线（不含底边）
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            if (t < dmin - 1e-9 || t > dmax + 1e-9) continue;
            int py = plotY(ys, plot, t);
            if (py < plot.y + plot.height) {
                g2.drawLine(plot.x, py, plot.x + plot.width, py);
            }
        }
        // 底部轴线（评审批 D：borderBase→borderLighter——ECharts/EP 惯例轴线与网格同色或更浅，
        // 原「底轴一条重线压着浅网格」观感）
        g2.setColor(theme().getBorderLighter());
        g2.drawLine(plot.x, plot.y + plot.height, plot.x + plot.width, plot.y + plot.height);
    }

    /**
     * Y 轴<b>文字</b>（动态层通道，perf2）：左侧刻度数字 + 轴名称。
     * 文字渲染进离屏加速面无法与直绘逐位一致（LCD 子像素合成差异），故恒走动态直绘。
     */
    protected void paintYAxisText(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        double dmin = ys.getDomainMin(), dmax = ys.getDomainMax();
        // 左侧刻度文字（格式化经 tickLabels 缓存——同刻度集与 paintAxisNames 的
        // 刻度带宽测量共用一份串，消除同帧重复 BigDecimal 链）
        g2.setColor(axisTextColor(theme()));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        String[] labels = tickLabels(ticks, step);
        for (int i = 0; i < ticks.length; i++) {
            double t = ticks[i];
            if (t < dmin - 1e-9 || t > dmax + 1e-9) continue;
            int py = plotY(ys, plot, t);
            String label = labels[i];
            int lw = fm.stringWidth(label);
            g2.drawString(label, plot.x - gap - lw, py + fm.getAscent() / 2f - 1f);
        }
        // 轴名称（X 下方居中 / Y 左缘旋转；名称非空才画——直角系轴图经 paintYAxis
        // 统一到达此处，雷达/饼/仪表等无轴图不调本方法故不受影响）
        paintAxisNames(g2, plot, labels, fm);
    }

    /**
     * 轴名称绘制（用户需求；名称 null 的轴跳过）：Y 名称沿左缘旋转 -90°、垂直居中于
     * 绘图区，x 位于刻度文字带外侧一格间距处（与刻度数字同带会重叠，散点图 V4 T1 同款
     * 教训）；X 名称在类目文字带之下再让一格间距，水平居中于绘图区。文字 =
     * {@link #axisTextColor} + caption 字体。由 {@link #paintYAxis} 末尾调用
     * （labels 为其已格式化的刻度串——测刻度带宽直接复用，不再重复格式化）。
     */
    private void paintAxisNames(Graphics2D g2, Rectangle plot, String[] labels, FontMetrics fm) {
        if (xAxisName == null && yAxisName == null) return;
        g2.setFont(theme().getFontCaption());
        g2.setColor(axisTextColor(theme()));
        int gap = theme().getSpaceXs();
        if (xAxisName != null) {
            // 类目文字带（plot 底 + spaceXs + ascent）之下再让一行：+ 高度 + 间距 + ascent
            int y = plot.y + plot.height + zoomBandStripHeight() + gap + fm.getHeight()
                    + gap + fm.getAscent();
            g2.drawString(xAxisName, plot.x + (plot.width - fm.stringWidth(xAxisName)) / 2f, y);
        }
        if (yAxisName != null) {
            Graphics2D g3 = (Graphics2D) g2.create();
            try {
                // 刻度文字带（最宽刻度数字右缘止于 plot.x − gap）再往左一格间距 +
                // 一个 ascent（旋转后字高即横向占宽）；+2 为旋转基线微调（V4 T1 同式）
                int tickW = 0;
                if (labels.length > 1) {
                    for (String s : labels) tickW = Math.max(tickW, fm.stringWidth(s));
                }
                int x = plot.x - gap - tickW - gap - fm.getAscent() + 2; // 旋转后基线
                g3.translate(x, plot.y + plot.height / 2f);
                g3.rotate(-Math.PI / 2);
                g3.drawString(yAxisName, -fm.stringWidth(yAxisName) / 2f, 0f);
            } finally {
                g3.dispose();
            }
        }
    }

    /** X 轴类目文字（绘图区下方，带内居中）。 */
    protected void paintXLabels(Graphics2D g2, Rectangle plot, CategoryScale xs, List<String> labels) {
        paintXLabels(g2, plot, xs, labels, 0);
    }

    /**
     * X 轴类目纵向网格线（类目带中心 1px borderLighter 竖线，用户需求：坐标轴图表
     * 增加网格线——横向网格线已由 {@link #paintYAxis} 提供，此处补齐纵向）。
     * 由各直角系子类在画系列之前调用（数据图元覆盖其上）；[from,to) 为缩放窗口子集。
     */
    protected void paintXGridLines(Graphics2D g2, Rectangle plot, CategoryScale xs, int from, int to) {
        g2.setColor(theme().getBorderLighter());
        for (int i = Math.max(0, from); i < Math.min(xs.getCount(), to); i++) {
            int cx = (int) Math.round(plot.x + xs.bandCenter(i) * plot.width);
            g2.drawLine(cx, plot.y, cx, plot.y + plot.height);
        }
    }

    /**
     * X 轴类目文字（带内居中，V4 T8 增加窗口偏移与滑块带下移）：
     * {@code labels} 可为缩放窗口子集，{@code fromIdx} 为 labels[0] 的绝对类目索引；
     * 绘制 y 下移 {@link #zoomBandStripHeight()}——滑块带占用 plot 让出的空隙，
     * 标签保持原绝对位置不被带体覆盖。
     * <p><b>拥挤治理（用户实测缺陷1：实时 append 采样多，横轴时间戳标签挤成一团）</b>——
     * 两级策略，仅在「放不下」时介入；放得下时逐语句走治理前原路径（渲染逐字节不变，
     * selfCheck 以桩复刻旧循环做 samePixels 基线对照）：
     * <ol>
     * <li><b>抽稀</b>：最宽标签 + {@value #X_LABEL_MIN_GAP}px 最小间隙 &gt; 相邻带中心间距
     *     （plot 宽 / 类目数）时，隔 {@code N} 取一，{@code N = ceil((最宽标签+间隙)/带距)}——
     *     相邻被绘标签中心距 = N·带距 ≥ 最宽标签 + 间隙，恒不交叠。抽稀网格对齐窗口内
     *     相对下标 0：<b>首标签恒显</b>；末标签在网格内自然保留（当 (n−1) mod N = 0），
     *     不特判恒显（实现从简的口径选择）。</li>
     * <li><b>斜排</b>：抽稀后仍放不下——单标签宽 + 间隙 &gt; 轴宽（窄图 × 长日期串）——
     *     标签旋转 45°（屏幕 y 向下，正角顺时针 = 向右下倾斜）：基线中点沿斜向锚在带中心
     *     （与平排的「带内居中」语义一致），字形顶端贴轴线下方一格间距处；旋转后水平
     *     占宽收敛为 (w+h)·sin45°，按同式保距抽稀。超出单行带的高度由
     *     {@link #xLabelRotateBudget} 在布局时预留。</li>
     * </ol>
     * 所有直角系消费子类（折线/柱状/箱线/K 线/控制图）共享本方法同步受益；
     * 各自默认态（标签放得下）渲染逐字节不变。
     */
    protected void paintXLabels(Graphics2D g2, Rectangle plot, CategoryScale xs,
                                List<String> labels, int fromIdx) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(axisTextColor(theme()));
        int y = plot.y + plot.height + zoomBandStripHeight() + theme().getSpaceXs() + fm.getAscent();
        int n = Math.min(labels.size(), xs.getCount() - fromIdx);
        if (n <= 0) return;
        // 单遍测量（性能）：一次 stringWidth 存入宽度数组，maxW 判定与绘制共用
        // （原实现先全量测 maxW、再对每绘制标签重测——每帧 2 遍全量）
        int[] widths = new int[n];
        int maxW = 0;
        for (int i = 0; i < n; i++) {
            widths[i] = fm.stringWidth(labels.get(i));
            if (widths[i] > maxW) maxW = widths[i];
        }
        double pitch = plot.width / (double) xs.getCount(); // 相邻带中心间距（类目均分恒定）
        if (maxW + X_LABEL_MIN_GAP > pitch) {
            if (maxW + X_LABEL_MIN_GAP > plot.width) {
                paintXLabelsRotated(g2, plot, xs, labels, fromIdx, n, widths, maxW, pitch, fm);
            } else {
                // ① 抽稀：隔 N 取一（首标签恒显；末标签网格内自然保留，见 javadoc 口径）
                int stride = Math.max(1, (int) Math.ceil((maxW + X_LABEL_MIN_GAP) / pitch));
                for (int i = 0; i < n; i += stride) {
                    String label = labels.get(i);
                    int lw = widths[i];
                    float cx = (float) (plot.x + xs.bandCenter(fromIdx + i) * plot.width);
                    g2.drawString(label, cx - lw / 2f, y);
                }
            }
            return;
        }
        for (int i = 0; i < n; i++) {
            String label = labels.get(i);
            int lw = widths[i];
            float cx = (float) (plot.x + xs.bandCenter(fromIdx + i) * plot.width);
            g2.drawString(label, cx - lw / 2f, y);
        }
    }

    /**
     * 45° 斜排绘制（用户实测缺陷1 策略②，由 {@link #paintXLabels} 在单标签宽 + 间隙
     * &gt; 轴宽时调用）：每标签基线中点沿斜向锚在带中心、顶端贴轴线下方一格间距，
     * 向右下倾斜；水平占宽 (w+h)·sin45° 按同式保距抽稀（对角系数见
     * {@link #X_LABEL_DIAG}）。竖向超出单行带的部分依赖 {@link #xLabelRotateBudget}
     * 预留的布局预算。
     */
    private void paintXLabelsRotated(Graphics2D g2, Rectangle plot, CategoryScale xs,
                                     List<String> labels, int fromIdx, int n, int[] widths,
                                     int maxW, double pitch, FontMetrics fm) {
        double rotSpan = X_LABEL_DIAG * (maxW + fm.getHeight()); // 旋转后标签水平占宽
        int stride = Math.max(1, (int) Math.ceil((rotSpan + X_LABEL_MIN_GAP) / pitch));
        int top = plot.y + plot.height + zoomBandStripHeight() + theme().getSpaceXs();
        for (int i = 0; i < n; i += stride) {
            String label = labels.get(i);
            int lw = widths[i]; // 单遍测量复用（见 paintXLabels）
            float cx = (float) (plot.x + xs.bandCenter(fromIdx + i) * plot.width);
            // 基线 y：使本标签斜排墨迹的顶端正落轴线下方一格间距处（逐标签自适应宽）
            float ay = top + (float) (X_LABEL_DIAG * (lw / 2d + fm.getAscent()));
            Graphics2D rg = (Graphics2D) g2.create();
            try {
                rg.translate(cx, ay);
                rg.rotate(Math.PI / 4); // 屏幕 y 向下 → 正角顺时针 = 向右下倾斜
                rg.drawString(label, -lw / 2f, 0f);
            } finally {
                rg.dispose();
            }
        }
    }

    /**
     * 45° 斜排模式的 x 轴下边距预算（px）：斜排触发（单标签宽 + {@value #X_LABEL_MIN_GAP}
     * &gt; 可用轴宽）时，旋转墨迹在单行类目带（字高 + 一格间距，{@link #axisInsets}
     * 契约已预留）之外还需约 (最宽标签+字高)·sin45° 的竖向空间；非斜排（默认/仅抽稀）
     * 恒返回 0——布局逐像素零变化。可用轴宽按外层 plot 宽估算；AstLineChart 副轴把
     * 标签画在更窄的内层矩形上，斜排临界宽度差处的预算可能少预留一格（极端角落接受
     * 底部少许越界，不构成重叠缺陷）。
     */
    // ==================== 类目最宽标签缓存（性能，2026-09-29） ====================
    // xLabelRotateBudget 每 paint 全量 stringWidth 一遍（未触发斜排也测），横向条形
    // axisInsets 的类目带宽估算再测一遍。键 = 数据集 + 数据版本 + 字体 + 区间
    // [from,to)：版本未变（动画/悬停等非数据帧）命中零测量。单槽不互逐——当前调用方
    // 中两处同帧同区间（bar 横向 rotateBudget 与 axisInsets 均 [0,count)）；zoom 窗口
    // 变化/数据变更自然失效重算。
    private ChartData xlCacheData;
    private long xlCacheVersion = Long.MIN_VALUE;
    private java.awt.Font xlCacheFont;
    private int xlCacheFrom = -1, xlCacheTo = -1, xlCacheMaxW;

    /**
     * 类目区间 [from,to) 内最宽标签的像素宽（缓存共享）：同一（数据/版本/字体/区间）
     * 重复调用零测量。消费方：{@link #xLabelRotateBudget}（斜排预算）、横向条形
     * axisInsets（类目带宽估算）。
     */
    protected int xLabelMaxWidth(FontMetrics fm, int from, int to) {
        ChartData d = data;
        if (d == null || fm == null) return 0;
        List<String> cats = d.getCategories();
        int lo = Math.max(0, from), hi = Math.min(to, cats.size());
        if (hi <= lo) return 0;
        java.awt.Font f = fm.getFont();
        if (d != xlCacheData || d.getVersion() != xlCacheVersion || !f.equals(xlCacheFont)
                || lo != xlCacheFrom || hi != xlCacheTo) {
            int w = 0;
            for (int i = lo; i < hi; i++) w = Math.max(w, fm.stringWidth(cats.get(i)));
            xlCacheData = d;
            xlCacheVersion = d.getVersion();
            xlCacheFont = f;
            xlCacheFrom = lo;
            xlCacheTo = hi;
            xlCacheMaxW = w;
        }
        return xlCacheMaxW;
    }

    /**
     * 45° 斜排模式的 x 轴下边距预算（px）：斜排触发（缩放窗口内最宽标签 +
     * {@value #X_LABEL_MIN_GAP} &gt; 可用轴宽）时返回「旋转墨迹竖向需求 − 单行类目带」的
     * 差值，否则恒 0（默认/仅抽稀时布局逐像素零变化）。标签宽度经
     * {@link #xLabelMaxWidth} 版本缓存，稳态帧零测量。
     *
     * @param capFm     caption 字体量测
     * @param availWidth 可用轴宽（px，外层 plot 宽口径）
     * @return 需额外预留的下边距（px，非斜排为 0）
     */
    protected int xLabelRotateBudget(FontMetrics capFm, int availWidth) {
        if (availWidth <= 0 || data == null) return 0;
        int count = data.getCategoryCount();
        int from = zoomStartIndex(count);
        int to = zoomEndIndex(count);
        if (to <= from) return 0;
        int maxW = xLabelMaxWidth(capFm, from, to); // 版本缓存：稳态帧零测量
        if (maxW + X_LABEL_MIN_GAP <= availWidth) return 0; // 斜排未触发（放得下/抽稀可解）
        int need = (int) Math.ceil(X_LABEL_DIAG * (maxW + capFm.getHeight()))
                + theme().getSpaceXs(); // 斜排带总需求（自 plot 底）
        int oneLine = capFm.getHeight() + theme().getSpaceXs(); // 单行类目带（axisInsets 已留）
        return Math.max(0, need - oneLine);
    }

    /** 子类报告轴标注额外边距：(left, bottom)，基于 caption 字体测量。 */
    protected abstract Point axisInsets(FontMetrics captionFm);

    /** 绘制绘图区内容（数据已由基类插值）。 */
    protected abstract void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP);

    // ==================== 静态层分层协议（perf2-chartlayer，2026-09-30） ====================
    // paintComponent 双路：未分层子类走原 paintComponent 全量路径（零风险零收益）；
    // 已迁移子类（isPlotLayered()==true，当前：AstLineChart）拆两路——
    //   静态层（标题/刻度串/图例等全部<b>文字</b>与系列/hover/brush 之外的家具备份：
    //   轴线+网格线等几何 + 缩略带轨道/窗底）缓存到离屏面，键不变帧直接 blit；
    //   动态层每帧直绘：全部文字（LCD 文字进离屏面无法逐位保真，见 paintStaticLayer
    //   javadoc）+ 系列/hover 指示/enter 揭示/参考线/brush 框。
    // 契约：staticPass 分支的内容必须是 enterP/tweenP/hover <b>无关</b>量（键不含动画
    // 进度，动画帧复用静态层正是本优化的目的）；violation 会以「动画帧像素漂移」暴露。

    /**
     * 本子类是否启用静态层分层缓存：true 时基类以 {@link #paintPlotLayers} 双通道
     * 绘制（静态几何入缓存面 + 动态内容每帧直绘）；默认 false = 未迁移子类走原
     * {@link #paintPlot} 单路径，渲染逐字节不变。覆写为 true 的子类必须同时覆写
     * {@link #paintPlotLayers} 拆分两通道（几何入 staticPass，其余入动态通道）。
     */
    protected boolean isPlotLayered() { return false; }

    /**
     * 分层双通道入口（仅 {@link #isPlotLayered()}==true 时被基类调用）：
     * <ul>
     *   <li>{@code staticPass==true}：绘制与动画进度无关的静态几何（网格线/轴线/
     *       纵向类目网格等）——进入 VolatileImage/离屏缓存面，键失效才重绘；</li>
     *   <li>{@code staticPass==false}：绘制其余内容（刻度文字/类目标签/参考线/
     *       系列/hover 指示）——每帧直绘到组件 Graphics。</li>
     * </ul>
     * 默认实现（未迁移子类）：动态通道委托全量 {@link #paintPlot}，静态通道无操作
     * （静态面为空——缓存无收益但不改变任何像素）。
     */
    protected void paintPlotLayers(Graphics2D g2, Rectangle plot, float enterP, float tweenP,
                                   boolean staticPass) {
        if (!staticPass) paintPlot(g2, plot, enterP, tweenP);
    }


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
     * 启动图例项 alpha 过渡（A_LEGEND，主题 base 档 token）：paint 时按名称匹配 legendItems() 中的项，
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

    // ==================== dataZoom 滑块交互与绘制（V4 T8） ====================

    /**
     * 滑块带按下判定 + 拖动模式登记（返回 true = 已消费，抑制图例点击）。
     * 判定顺序：|x−startPx|≤HANDLE_W → DRAG_START；|x−endPx|≤HANDLE_W → DRAG_END；
     * 窗内 → DRAG_WINDOW（记锚点偏移与窗宽）；窗外 → 轨道点击（窗宽保持，中心跳至点击处，
     * 随后拖动以钳制后的实际窗心为锚）。
     */
    private boolean onZoomPressed(Point p) {
        dragMode = DragMode.NONE;
        if (!zoomEnabled || zoomBand == null) return false;
        // 命中区相对 band 外扩 HANDLE_W（垂直 ±2px）：默认全窗时手柄恰贴 band 左右边界，
        // Rectangle.contains 对右/下边界排他——不外扩则端部手柄永远抓不到
        if (p.x < zoomBand.x - HANDLE_W || p.x > zoomBand.x + zoomBand.width + HANDLE_W
                || p.y < zoomBand.y - 2 || p.y > zoomBand.y + zoomBand.height + 2) {
            return false;
        }
        setHover(null); // 带上按下即收 hover/tooltip，与拖动状态互不纠缠
        hideChartTip();
        Rectangle win = zoomWindowRect(zoomBand);
        int sx = win.x, ex = win.x + win.width;
        if (Math.abs(p.x - sx) <= HANDLE_W) {
            dragMode = DragMode.DRAG_START;
        } else if (Math.abs(p.x - ex) <= HANDLE_W) {
            dragMode = DragMode.DRAG_END;
        } else if (p.x > sx && p.x < ex) {
            dragMode = DragMode.DRAG_WINDOW;
            dragWindowSpan = zoom.getWindowSize();
            dragAnchorOffset = pxToBandFrac(p.x) - zoom.getStart();
        } else {
            // 轨道点击：窗宽保持，窗口中心跳至点击处。T7 setRange 只独立钳端点、不保窗宽，
            // 「窗宽保持」语义由调用侧钳中心到 [span/2, 1−span/2] 保证（T7 报告 Concern#3）
            double span = zoom.getWindowSize();
            double half = span / 2d;
            double center = pxToBandFrac(p.x);
            center = Math.max(half, Math.min(1d - half, center));
            zoom.setRange(center - half, center + half);
            dragMode = DragMode.DRAG_WINDOW;
            dragWindowSpan = zoom.getWindowSize();
            dragAnchorOffset = dragWindowSpan / 2d;
        }
        return true;
    }

    /** 拖动中按模式更新窗口：手柄跟随（前置钳制 [0,1] + 不越过对侧手柄−MIN_WINDOW）。 */
    private void onZoomDragged(MouseEvent e) {
        if (dragMode == DragMode.NONE || zoomBand == null || zoomBand.width <= 0) return;
        double f = pxToBandFrac(e.getX()); // 前置钳制 [0,1]（越界钳制 + 上游 width 卫兵共同防护，见 pxToBandFrac）
        if (dragMode == DragMode.DRAG_START) {
            // 不越过 end−MIN_WINDOW（setRange 的 start>end 交换语义不适用手柄拖动）
            double s = Math.min(f, zoom.getEnd() - ChartZoom.MIN_WINDOW);
            zoom.setRange(s, zoom.getEnd());
        } else if (dragMode == DragMode.DRAG_END) {
            double en = Math.max(f, zoom.getStart() + ChartZoom.MIN_WINDOW);
            zoom.setRange(zoom.getStart(), en);
        } else if (dragMode == DragMode.DRAG_WINDOW) {
            // 平移：期望起点钳到 [0, 1−span] 保持窗宽（理由同 onZoomPressed 轨道点击——
            // T7 setRange 不保窗宽，越界由调用侧钳制；此处窗口平贴边缘即停）
            double span = dragWindowSpan;
            double s = Math.max(0d, Math.min(1d - span, f - dragAnchorOffset));
            zoom.setRange(s, s + span);
        }
        repaint();
    }

    /**
     * band 内 px → 归一化 [0,1]。越界钳制 + 上游 width 卫兵（onZoomDragged 的
     * {@code width <= 0} 检查）共同防护：除法恒有限，NaN 不可能由此产生
     * （原注「防 ChartZoom NaN GIGO」易误导为单点防护，更正）。
     */
    private double pxToBandFrac(int px) {
        double f = (px - zoomBand.x) / (double) zoomBand.width;
        return Math.max(0d, Math.min(1d, f));
    }

    /** band 内当前选中窗的像素矩形（zoom 模型归一化区间 → band 像素）。 */
    private Rectangle zoomWindowRect(Rectangle band) {
        int x0 = band.x + (int) Math.round(zoom.getStart() * band.width);
        int x1 = band.x + (int) Math.round(zoom.getEnd() * band.width);
        return new Rectangle(x0, band.y, Math.max(1, x1 - x0), band.height);
    }

    /**
     * 绘制滑块带：① 轨道圆角带（borderLighter）→ ② 选中窗底（fillLight）→
     * ③ 缩略渲染钩子（{@link #paintZoomThumb}）→ ④ 窗外 alpha 0.4 遮罩（fillBlank，
     * 弱化窗外缩略）→ ⑤ 选中窗 borderBase 1px 边框 → ⑥ 左右手柄（6px 竖条 textSecondary）。
     * 全程裁剪到圆角带内。
     * 分层缓存（perf2）：= {@link #paintZoomBandTrack}（①②，静态层——窗位由键的
     * zoomStamp 失效）+ {@link #paintZoomBandOverlay}（③④⑤⑥，动态层——缩略随
     * tween 插值逐帧直绘），顺序组合像素不变。
     */
    private void paintZoomBand(Graphics2D g2, Rectangle band) {
        if (band.width <= 0 || band.height <= 0) return;
        paintZoomBandTrack(g2, band);
        paintZoomBandOverlay(g2, band);
    }

    /** 滑块带<b>静态层</b>（perf2）：① 轨道圆角带 + ② 选中窗底（几何，与 tween/hover 无关）。 */
    private void paintZoomBandTrack(Graphics2D g2, Rectangle band) {
        if (band.width <= 0 || band.height <= 0) return;
        Graphics2D g3 = (Graphics2D) g2.create();
        try {
            g3.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = theme().getRadiusSmall() * 2;
            // ① 轨道圆角带
            g3.setColor(theme().getBorderLighter());
            g3.fillRoundRect(band.x, band.y, band.width, band.height, arc, arc);
            // 后续全部裁剪到圆角带内（缩略折线/遮罩不溢出圆角）
            g3.clip(new java.awt.geom.RoundRectangle2D.Float(
                    band.x, band.y, band.width, band.height, arc, arc));
            Rectangle win = zoomWindowRect(band);
            // ② 选中窗底（fillLight：窗内缩略在浅底上可辨，与窗外弱化形成层次）
            g3.setColor(theme().getFillLight());
            g3.fillRect(win.x, band.y, win.width, band.height);
        } finally {
            g3.dispose();
        }
    }

    /**
     * 缩放窗手柄墨（Wave3 ⑥ N11，1.4.11 ≥3:1）：手柄落在选中窗 fillLight 底上——
     * textSecondary 派生到对 fillLight ≥3:1（light 原色 2.95:1 临界不达标；
     * dark 原色达标原样返回，零视觉变化）。
     */
    private Color zoomHandleInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getTextSecondary(), theme().getFillLight(), 3.0f);
    }

    /**
     * 缩放窗框墨（Wave3 ⑥ N11，1.4.11 ≥3:1）：borderLight 原值对白底 1.24:1——窗框是
     * 缩放操作的把手边界；对窗底 fillLight（框内侧最不利相邻面）派生 ≥3:1
     * （AstSegmented.frameInk 同款公式，对 fillBlank 自动 ≥3）。
     */
    private Color zoomFrameInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getBorderBase(), theme().getFillLight(), 3.0f);
    }

    /** 滑块带<b>动态层</b>（perf2）：③ 缩略渲染 + ④ 窗外遮罩 + ⑤ 窗边框 + ⑥ 手柄。 */
    private void paintZoomBandOverlay(Graphics2D g2, Rectangle band) {
        if (band.width <= 0 || band.height <= 0) return;
        Graphics2D g3 = (Graphics2D) g2.create();
        try {
            g3.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = theme().getRadiusSmall() * 2;
            g3.clip(new java.awt.geom.RoundRectangle2D.Float(
                    band.x, band.y, band.width, band.height, arc, arc));
            Rectangle win = zoomWindowRect(band);
            // ③ 缩略渲染钩子（默认=窗内 primary 0.3 色带条；折线覆写全量微缩折线）
            paintZoomThumb(g3, band);
            // ④ 窗外 alpha 0.4 遮罩（fillBlank 半透明弱化窗外缩略）
            g3.setColor(withAlpha(theme().getFillBlank(), 0.4f));
            if (win.x > band.x) {
                g3.fillRect(band.x, band.y, win.x - band.x, band.height);
            }
            if (win.x + win.width < band.x + band.width) {
                g3.fillRect(win.x + win.width, band.y,
                        band.x + band.width - win.x - win.width, band.height);
            }
            // ⑤ 选中窗边框（Wave3 ⑥ N11：zoomFrameInk 派生墨——borderLight 原值 1.24:1
            //    白底上缩放窗几乎不可辨，窗框是缩放操作的把手边界须 ≥3:1）
            g3.setColor(zoomFrameInk());
            g3.drawRect(win.x, band.y, win.width - 1, band.height - 1);
            // ⑥ 左右手柄（6px 竖条 textSecondary 派生墨，上下留 5px；原色 2.95:1 临界）
            g3.setColor(zoomHandleInk());
            g3.fillRoundRect(win.x - HANDLE_W / 2, band.y + 5, HANDLE_W, band.height - 10, 3, 3);
            g3.fillRoundRect(win.x + win.width - HANDLE_W / 2, band.y + 5, HANDLE_W, band.height - 10, 3, 3);
        } finally {
            g3.dispose();
        }
    }

    /**
     * 滑块带缩略渲染钩子（调用方已裁剪到带内并铺好选中窗底）：默认窗内数据色带条
     * （primary alpha 0.3 平铺）；AstLineChart 覆写为全量微缩折线。
     */
    protected void paintZoomThumb(Graphics2D g2, Rectangle band) {
        Rectangle win = zoomWindowRect(band);
        g2.setColor(withAlpha(theme().getPrimary(), 0.3f));
        g2.fillRect(win.x, win.y, win.width, win.height);
    }

    // ==================== hover 与 tooltip ====================

    private void onMoved(MouseEvent e) {
        if (zoomEnabled && zoomBand != null && zoomBand.contains(e.getPoint())) {
            // zoomBand 优先（V4 T8）：手型光标 + 抑制 hover tooltip
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            setHover(null);
            scheduleTipHide();
            return;
        }
        for (Rectangle r : legendItemRects) {
            if (r.contains(e.getPoint())) {
                setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                setHover(null);
                scheduleTipHide();
                return;
            }
        }
        setCursor(java.awt.Cursor.getDefaultCursor());
        HoverInfo hit = locateHover(e.getX(), e.getY());
        if (hit == null) {
            if (hoverCategory != -1 || hoverSeries != -1) {
                hoverCategory = -1;
                hoverSeries = -1;
                scheduleTipHide(); // 宽限期保留提示面板（用户需求：不马上消失）
                repaint();
            }
            return;
        }
        boolean changed = hit.category != hoverCategory || hit.series != hoverSeries;
        hoverCategory = hit.category;
        hoverSeries = hit.series;
        if (changed) {
            anim.go(A_HOVER, 0f, 1f);
            repaint();
        }
        // 每次移动都更新提示面板目标位置（move 定时器平滑趋近）；命中目标变更时换内容
        // ——移动过程中展示数据随所悬停图元实时更新
        showChartTip(e.getX(), e.getY(), hit, changed);
    }

    private void setHover(HoverInfo ignore) {
        hoverCategory = -1;
        hoverSeries = -1;
        repaint();
    }

    /**
     * 显示/跟随图表 tooltip 的便捷入口：内容视为已变更（等价于 contentChanged=true，
     * 命中目标变更时原位换内容）。
     *
     * @param px   命中点 x（组件坐标）
     * @param py   命中点 y（组件坐标）
     * @param info 命中描述（标题 + 数据行）
     */
    protected void showChartTip(int px, int py, HoverInfo info) {
        showChartTip(px, py, info, true);
    }

    /**
     * 显示/跟随图表 tooltip。
     * <ul>
     *   <li>面板不存在：在鼠标 + 偏移处直接创建显示（首现不做飞入动画）。</li>
     *   <li>面板已显示（宽限期内重入或持续跟随）：{@code contentChanged} 时原位换内容
     *       （尺寸随内容自适应），目标点交由 move 定时器指数缓动趋近——丝滑跟随鼠标，
     *       移动过程中展示数据随命中图元实时更新。</li>
     *   <li>目标位置越出屏幕时向鼠标另一侧翻转并钳制在屏内（跟随模式下必要，否则
     *       贴边鼠标会把面板推出屏外）。</li>
     * </ul>
     */
    /** tooltip 行实效值（批三）：formatter 产出优先，null/清空时回落图型默认行。 */
    java.util.List<TipRow> effectiveTipRows(HoverInfo info) {
        if (tooltipFormatter != null) {
            java.util.List<TipRow> rows = tooltipFormatter.apply(info);
            if (rows != null) return rows;
        }
        return info.tipRows != null ? info.tipRows : new ArrayList<TipRow>();
    }

    private void showChartTip(int px, int py, HoverInfo info, boolean contentChanged) {
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        if (tipLayer == null) {
            TipPanel panel = new TipPanel(info.tipTitle, effectiveTipRows(info));
            Dimension pref = panel.getPreferredSize();
            tipLayer = ScreenLayer.forOwner(w);
            tipLayer.setContent(panel, pref.width, pref.height);
            tipTarget = tipScreenTarget(px, py, w, pref);
            tipLayer.setScreenLocation(tipTarget.x, tipTarget.y);
            tipLayer.show();
            tipHideTimer.stop();
            tipMoveTimer.stop();
            return;
        }
        if (contentChanged) {
            TipPanel panel = new TipPanel(info.tipTitle, effectiveTipRows(info));
            Dimension pref = panel.getPreferredSize();
            tipLayer.setContent(panel, pref.width, pref.height);
        }
        tipTarget = tipScreenTarget(px, py, w, tipLayer.getSize());
        tipHideTimer.stop();
        tipMoveTimer.start();
    }

    /** 计算提示面板目标屏幕坐标：鼠标 + 偏移，越出屏幕时向另一侧翻转并钳制在屏内。 */
    private Point tipScreenTarget(int px, int py, Window owner, Dimension tipSize) {
        Point mouse = new Point(px, py);
        SwingUtilities.convertPointToScreen(mouse, this);
        Rectangle screen = owner.getGraphicsConfiguration().getBounds();
        int x = mouse.x + TIP_OFFSET, y = mouse.y + TIP_OFFSET;
        if (x + tipSize.width > screen.x + screen.width) x = mouse.x - TIP_OFFSET - tipSize.width;
        if (y + tipSize.height > screen.y + screen.height) y = mouse.y - TIP_OFFSET - tipSize.height;
        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - tipSize.width));
        y = Math.max(screen.y, Math.min(y, screen.y + screen.height - tipSize.height));
        return new Point(x, y);
    }

    /** 移动定时器 tick：提示面板向目标点指数缓动（丝滑跟随），到达后停止定时器。 */
    private void stepTipTowardTarget() {
        if (tipLayer == null || tipTarget == null || !tipLayer.isShowing()) {
            tipMoveTimer.stop();
            return;
        }
        Point cur = tipLayer.getWindow().getLocation();
        int dx = tipTarget.x - cur.x, dy = tipTarget.y - cur.y;
        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1) {
            tipLayer.setScreenLocation(tipTarget.x, tipTarget.y);
            tipMoveTimer.stop();
            return;
        }
        tipLayer.setScreenLocation(cur.x + Math.round(dx * TIP_MOVE_EASE),
                cur.y + Math.round(dy * TIP_MOVE_EASE));
    }

    /** 离开命中区/组件：提示面板保留 {@link #TIP_HIDE_DELAY_MS} 宽限期——期内重新
     *  移入时取消隐藏，面板平滑飞向新鼠标位置（用户需求：不马上消失）。 */
    private void scheduleTipHide() {
        if (tipLayer != null) tipHideTimer.restart();
    }

    /**
     * 立即销毁 tooltip 面板并停掉跟随/宽限定时器（不走 600ms 宽限期；数据变更与
     * 组件移除时使用）。
     */
    protected void hideChartTip() {
        if (tipMoveTimer != null) tipMoveTimer.stop();
        if (tipHideTimer != null) tipHideTimer.stop();
        tipTarget = null;
        if (tipLayer != null) {
            tipLayer.dispose();
            tipLayer = null;
        }
    }

    /**
     * 组件离屏钩子：销毁 tooltip、释放静态层缓存面（内存护栏——N 图仪表盘离屏即回收），
     * 再交超类（下次显示时按需重建）。
     */
    @Override
    public void removeNotify() {
        hideChartTip();
        releaseStaticLayer(); // 静态层缓存面释放（perf2 内存护栏：离屏即回收）
        super.removeNotify();
    }

    /**
     * 主题切换回调：按新主题重解析默认色板（组件级覆写照常叠加）、递增主题代使静态层
     * 缓存全量失效、隐藏 tooltip 并重绘。
     *
     * @param oldTheme 切换前主题
     * @param newTheme 切换后主题
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        palette = ChartPalette.resolve(newTheme);
        themeGeneration++; // 静态层失效：颜色/字体/间距 token 全部后果入代计数（perf2）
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

        /**
         * tooltip 面板首选尺寸：按当前主题 caption 字体量测标题与各行（名称+值+色点+呼吸位）
         * 的最大宽度，四边加 Element 档内距；高度 = 内距×2 + 标题行 + 数据行数 × 行高。
         */
        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            // 间距 S3/R4：tooltip 内距统一 Element(16) 四边（清 8/16 混档）——宽高公式与
            // paintComponent 的 pad=getSpaceElement() 同源。行宽最小项 = 名称+值+2*pad+
            // 色点(8)+点距(spaceXs)+呼吸位(12)，pad 16 时合计 +56（原 pad 8 时 +40 公式同步）。
            int wMax = fm.stringWidth(title);
            for (TipRow r : rows) {
                wMax = Math.max(wMax, fm.stringWidth(r.name) + fm.stringWidth(r.value)
                        + 2 * t.getSpaceElement() + 8 + t.getSpaceXs() + 12);
            }
            int h = t.getSpaceElement() * 2 + (title.isEmpty() ? 0 : fm.getHeight())
                    + rows.size() * fm.getHeight();
            return new Dimension(wMax + t.getSpaceElement() * 2, h);
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
        }

        /**
         * 自绘 tooltip：overlaySurface 圆角面板 + borderLight 描边，标题行（axisTextColor）
         * 与「色点 名称 … 值」数据行（值右对齐 textPrimary）。
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                org.swelement.core.theme.Theme t = theme();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                // 浮层表面 token：tooltip 悬浮于图表之上，底色取 overlaySurface（暗色下提亮一级，
                // 与弹层/浮层同源），不再与图表区 fillBlank 同色仅靠边框区分（遗留清理 2026-09-23）
                g2.setColor(t.getOverlaySurface());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setColor(t.getBorderLight());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setFont(t.getFontCaption());
                FontMetrics fm = g2.getFontMetrics();
                int pad = t.getSpaceElement(); // 间距 S3/R4：内距统一 Element(16) 四边（原 SM=8）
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

    // ==================== 图片导出（V2+ 并行批 C：离屏渲染 / PNG / 剪贴板） ====================

    /**
     * 离屏整图渲染（标题/图例/绘图区全量；与屏上同一 {@link #paintComponent} 绘制路径，
     * 含当前动画进度——建议数据稳定后调用）。不闪现组件、不落持久状态：内部临时
     * setSize + doLayout 于 BufferedImage，渲染后恢复调用前尺寸（无副作用红线）。
     * <p>典型用法（MES 日报周报贴图）：
     * <pre>{@code
     * BufferedImage img = chart.renderToImage(960, 640);
     * }</pre>
     *
     * @param width  目标宽（px），必须 &gt; 0
     * @param height 目标高（px），必须 &gt; 0
     * @return TYPE_INT_ARGB 离屏图像
     * @throws IllegalArgumentException width 或 height ≤ 0（消息附违规值）
     */
    public BufferedImage renderToImage(int width, int height) {
        if (width <= 0) throw new IllegalArgumentException("width 必须 > 0, got width=" + width);
        if (height <= 0) throw new IllegalArgumentException("height 必须 > 0, got height=" + height);
        Dimension old = getSize();
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            setSize(width, height);
            doLayout();
            paint(g);
        } finally {
            g.dispose();
            setSize(old.width, old.height); // 无副作用红线：恢复调用前尺寸
        }
        return img;
    }

    /**
     * 导出 PNG 文件（ImageIO，JDK 内置零新依赖）。渲染经 {@link #renderToImage}
     * （尺寸校验与无副作用约束同上）。
     * <p>实现注记：显式经 {@link FileImageOutputStream} 打开输出流而非使用
     * {@code ImageIO.write(img, "png", file)} 的 File 便捷重载——后者在目标不可开
     * （目录/父路径缺失）时由内部 SPI 吞掉异常并可能返回 true / 抛 NPE，契约不可靠；
     * 直接构造流则确定性抛 {@link java.io.FileNotFoundException}，失败路径行为可断言。
     *
     * @param file   目标文件，不能为 null
     * @param width  目标宽（px），必须 &gt; 0
     * @param height 目标高（px），必须 &gt; 0
     * @return 写出成功 true；IO 失败（目标为目录/父路径缺失/不可写等）返回 false 而非抛出
     * @throws IllegalArgumentException file 为 null 或尺寸 ≤ 0（消息附违规值）
     */
    public boolean exportPng(File file, int width, int height) {
        if (file == null) throw new IllegalArgumentException("file 不能为 null, got file=null");
        // 先渲染后开流（审查 Minor ②）：尺寸非法在开流前 IAE，不在目标路径遗留空文件
        java.awt.image.BufferedImage img = renderToImage(width, height);
        FileImageOutputStream out = null;
        try {
            out = new FileImageOutputStream(file); // 目标不可开在此确定性抛 IOException
            return ImageIO.write(img, "png", out);
        } catch (IOException e) {
            return false; // 写出失败按契约返回 false，不打断调用方
        } finally {
            if (out != null) {
                try { out.close(); } catch (IOException e) { /* 关闭失败不影响契约返回值 */ }
            }
        }
    }

    /**
     * 复制整图到系统剪贴板（{@link DataFlavor#imageFlavor}）。headless（无头）环境
     * 显式判定并抛 {@link IllegalStateException}（中文消息附尺寸值）——Toolkit 无头下
     * 本就不可用，提前给出可读错误而非深层 HeadlessException。
     *
     * @param width  目标宽（px），必须 &gt; 0
     * @param height 目标高（px），必须 &gt; 0
     * @throws IllegalArgumentException 尺寸 ≤ 0（消息附违规值）
     * @throws IllegalStateException    headless 环境下调用
     */
    public void copyToClipboard(int width, int height) {
        if (width <= 0) throw new IllegalArgumentException("width 必须 > 0, got width=" + width);
        if (height <= 0) throw new IllegalArgumentException("height 必须 > 0, got height=" + height);
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("无头（headless）环境无系统剪贴板可用, width="
                    + width + ", height=" + height);
        }
        BufferedImage img = renderToImage(width, height);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageSelection(img), null);
    }

    /** 剪贴板 Transferable：imageFlavor 单一 flavor（JDK 惯例约 20 行实现）。 */
    private static final class ImageSelection implements Transferable {
        private final Image image;

        ImageSelection(Image image) { this.image = image; }

        /**
         * 支持的 flavor 集：仅 {@link DataFlavor#imageFlavor}。
         *
         * @return 单元素数组（每次新数组，调用方可安全持有）
         */
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        /**
         * 仅支持 {@link DataFlavor#imageFlavor}。
         *
         * @param flavor 待查询 flavor
         * @return 是否为 imageFlavor
         */
        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        /**
         * 返回承载图像。
         *
         * @param flavor 请求 flavor
         * @return 构造时传入的图像对象
         * @throws UnsupportedFlavorException flavor 非 imageFlavor
         */
        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!DataFlavor.imageFlavor.equals(flavor)) throw new UnsupportedFlavorException(flavor);
            return image;
        }
    }

    // ==================== 自检 ====================

    /** 自检专用：模拟图例点击。 */
    void onLegendClickForTest(java.awt.Point p) { onLegendClick(p); }

    /**
     * 断言自检（{@code java -ea} 下运行）：四动画通道时长对齐主题 token、preferredSize
     * 三态自治（无父默认/有界父填充/父小于下限兜底，EDT 实窗验证）、纵向类目网格线等
     * 渲染契约。
     */
    @Override
    protected void selfCheck() {
        // ⓪（评审中-4）四动画通道时长 = 主题 token（enter/tween=slow、hover=fast、legend=base），
        // 不得回退为 400/200 裸数字（曾与子类 getAnimSlow 覆写并存成双轨）
        assert anim.get(A_ENTER).getBaseDurationMs() == Math.max(1, theme().getAnimSlow())
                : "enter 时长应对齐 getAnimSlow, got " + anim.get(A_ENTER).getBaseDurationMs();
        assert anim.get(A_TWEEN).getBaseDurationMs() == Math.max(1, theme().getAnimSlow())
                : "tween 时长应对齐 getAnimSlow, got " + anim.get(A_TWEEN).getBaseDurationMs();
        assert anim.get(A_HOVER).getBaseDurationMs() == Math.max(1, theme().getAnimFast())
                : "hover 时长应对齐 getAnimFast, got " + anim.get(A_HOVER).getBaseDurationMs();
        assert anim.get(A_LEGEND).getBaseDurationMs() == Math.max(1, theme().getAnimBase())
                : "legend 时长应对齐 getAnimBase, got " + anim.get(A_LEGEND).getBaseDurationMs();

        // ⓪a（T14，spec §9.5）preferredSize 自治三态：无父=默认 480×320；有界父=填充父
        // 可用区；父小于下限=240×160 兜底。显式 setPreferredSize 恒优先（demo 双设不冲突）。
        AstChart psChart = stub();
        Dimension noParent = psChart.getPreferredSize();
        assert noParent.width == DEFAULT_PREF_W && noParent.height == DEFAULT_PREF_H
                : "无父时 preferredSize 应为默认 " + DEFAULT_PREF_W + "×" + DEFAULT_PREF_H
                  + ", got " + noParent;
        psChart.setPreferredSize(new Dimension(600, 400));
        Dimension explicit = psChart.getPreferredSize();
        assert explicit.width == 600 && explicit.height == 400
                : "显式 setPreferredSize 应优先于自治计算, got " + explicit;
        psChart.setPreferredSize(null); // 复位，继续自治路径断言

        final AstChart fChart = psChart;
        final Dimension[] filled = new Dimension[1];
        final Dimension[] floored = new Dimension[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (GraphicsEnvironment.isHeadless()) return; // headless CI 跳过窗口块（AstSelect 同款守卫）
                JFrame jf = new JFrame();
                try {
                    JPanel host = new JPanel(new BorderLayout());
                    host.add(fChart, BorderLayout.CENTER);
                    jf.setContentPane(host);
                    jf.pack(); // 先建 peer 完成首轮布局（无 peer 时 validate 不排版）
                    jf.setSize(900, 700);
                    jf.validate();
                    Insets hin = host.getInsets();
                    filled[0] = fChart.getPreferredSize();
                    assert filled[0].width == host.getWidth() - hin.left - hin.right
                            && filled[0].height == host.getHeight() - hin.top - hin.bottom
                            : "有界父内 preferredSize 应填充父容器可用区, got " + filled[0]
                              + " vs host " + host.getSize();
                    jf.setSize(200, 120);
                    jf.validate();
                    floored[0] = fChart.getPreferredSize();
                } finally {
                    jf.dispose();
                }
            }});
        } catch (Exception e) {
            Throwable cause = e instanceof java.lang.reflect.InvocationTargetException
                    ? e.getCause() : e;
            throw new AssertionError("preferredSize 自治 EDT 断言失败: " + cause, cause);
        }
        assert filled[0] != null && filled[0].width > DEFAULT_PREF_W
                && filled[0].height > DEFAULT_PREF_H
                : "有界父(≥900×700)内应填满可用区, got " + filled[0];
        assert floored[0] != null && floored[0].width == MIN_PREF_W
                && floored[0].height == MIN_PREF_H
                : "父小于下限时 preferredSize 应兜底 " + MIN_PREF_W + "×" + MIN_PREF_H
                  + ", got " + floored[0];

        // ⓪b（用户需求）纵向网格线：paintXGridLines 在类目带中心画 borderLighter 1px 竖线
        AstChart gridStub = new AstChart() {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                paintXGridLines(g2, plot, new CategoryScale(3), 0, 3);
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) { return Collections.<Integer>emptyList(); }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) { return Collections.<double[]>emptyList(); }
        };
        gridStub.setSize(DEFAULT_PREF_W, DEFAULT_PREF_H);
        BufferedImage gridImg = render(gridStub);
        Rectangle gp = gridStub.lastPlot;
        int gcx = (int) Math.round(gp.x + new CategoryScale(3).bandCenter(0) * gp.width);
        Color gl = theme().getBorderLighter();
        boolean gridInk = false;
        for (int y = gp.y + 4; y < gp.y + gp.height - 4 && !gridInk; y += 2) {
            Color c = new Color(gridImg.getRGB(gcx, y));
            gridInk = Math.abs(c.getRed() - gl.getRed()) <= 12
                    && Math.abs(c.getGreen() - gl.getGreen()) <= 12
                    && Math.abs(c.getBlue() - gl.getBlue()) <= 12;
        }
        assert gridInk : "类目带中心应有 borderLighter 纵向网格线";
        boolean midBlankBetweenBands = true;
        CategoryScale gcs = new CategoryScale(3);
        int gbx = (int) Math.round(gp.x + (gcs.bandCenter(0) + gcs.bandExtent() / 2d) * gp.width); // 第 0/1 带边界
        for (int y = gp.y + 4; y < gp.y + gp.height - 4 && midBlankBetweenBands; y += 2) {
            if (gridImg.getRGB(gbx, y) != 0) midBlankBetweenBands = false; // 带间不应有竖线
        }
        assert midBlankBetweenBands : "类目带之间不应画纵向网格线";

        // ⓪c（用户需求）轴名称：setAxisNames 后绘图区左/下各收缩一个名称带（caption 高 +
        // 间距，基类统一加成）；Y 名墨水在刻度带外侧（旋转）、X 名墨水在类目带下方；
        // 清除后布局复原。默认 null 零变化由 ① 布局断言（axisInsets 30/18 原样）覆盖。
        class AxisNameStub extends AstChart {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                paintYAxis(g2, plot, new LinearScale(0d, 100d), new double[]{0d, 50d, 100d});
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) { return Collections.<Integer>emptyList(); }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) { return Collections.<double[]>emptyList(); }
        }
        AxisNameStub ns = new AxisNameStub();
        ns.setSize(480, 320);
        render(ns); // 基线（轴名默认 null——布局零变化由 ① 断言覆盖）
        Rectangle nP0 = ns.lastPlotRect();
        ns.setAxisNames("月份", "数值");
        assert "月份".equals(ns.getXAxisName()) && "数值".equals(ns.getYAxisName()) : "轴名 getter 应回读";
        BufferedImage nImg1 = render(ns);
        Rectangle nP1 = ns.lastPlotRect();
        java.awt.Graphics2D nTmpG = nImg1.createGraphics();
        FontMetrics nFm = nTmpG.getFontMetrics(theme().getFontCaption());
        nTmpG.dispose();
        int nameBand = nFm.getHeight() + theme().getSpaceXs();
        assert nP1.x - nP0.x == nameBand
                : "y 轴名应使绘图区右移一个名称带, got " + (nP1.x - nP0.x) + " exp " + nameBand;
        assert nP0.height - nP1.height == nameBand : "x 轴名应使绘图区缩短一个名称带";
        // X 名墨水：类目带（plot 底 + spaceXs + ascent）之下一行——本桩无类目标签，
        // 该行 y ∈ [plot 底 + gap + 高度 + gap, + 高度) 原本必为空白，出现墨水即 X 名
        int xNameY0 = nP1.y + nP1.height + theme().getSpaceXs() + nFm.getHeight()
                + theme().getSpaceXs();
        boolean xNameInk = false;
        for (int y = xNameY0; y < xNameY0 + nFm.getHeight() && !xNameInk; y++) {
            for (int x = nP1.x; x < nP1.x + nP1.width && !xNameInk; x++) {
                int p = nImg1.getRGB(x, y);
                if (((p >>> 24) & 0xFF) >= 200) xNameInk = true;
            }
        }
        assert xNameInk : "类目带下方应出现 X 轴名墨水";
        // Y 名墨水：刻度带外侧一格间距的竖排区域（仅旋转 Y 名可达——刻度数字止于 plot.x − gap，
        // 图例在绘图区上方、本桩无类目文字；基线 nImg0 该区域为空白，此处直接探 nImg1）
        int tickW = nFm.stringWidth("100");
        int yNameX1 = nP1.x - theme().getSpaceXs() - tickW - theme().getSpaceXs(); // 名带右缘
        boolean yNameInk = false;
        for (int x = Math.max(0, yNameX1 - nFm.getHeight()); x <= yNameX1 && !yNameInk; x++) {
            for (int y = nP1.y + nP1.height / 4; y < nP1.y + nP1.height * 3 / 4 && !yNameInk; y++) {
                int p = nImg1.getRGB(x, y);
                yNameInk = ((p >>> 24) & 0xFF) >= 200;
            }
        }
        assert yNameInk : "刻度带外侧应有旋转 Y 轴名墨水";
        // 清除复原
        ns.setAxisNames(null, null);
        render(ns);
        Rectangle nP2 = ns.lastPlotRect();
        assert nP2.x == nP0.x && nP2.height == nP0.height : "清除轴名后布局应复原";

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

        // ③c（用户需求）图例竖排：逐项下行（行距 LEGEND_ROW_H）、左对齐；
        // 超长名称按绘图区可用宽省略号截断，命中区不得越出组件宽
        c.setLegendVertical(true);
        render(c);
        java.util.List<Rectangle> vRects = c.legendItemRects;
        assert vRects.size() == 2 : "竖排图例项数=系列数";
        assert vRects.get(1).y - vRects.get(0).y == LEGEND_ROW_H : "竖排图例应逐行下行";
        assert vRects.get(0).x == vRects.get(1).x : "竖排图例应左对齐";
        StringBuilder longName = new StringBuilder("超长系列名称占位");
        for (int i = 0; i < 20; i++) longName.append("文字");
        int legendWBefore = c.legendItemRects.get(0).width;
        d.getSeries().get(0).setName(longName.toString()); // setName 直改不经 fireChanged——名宽缓存须失效
        render(c);
        assert c.legendItemRects.get(0).width <= c.getWidth()
                : "竖排超长图例文字应省略号截断（命中区不越界）";
        assert c.legendItemRects.get(0).width > legendWBefore
                : "改系列名后图例名宽缓存应失效重算（新名更宽）, got "
                  + c.legendItemRects.get(0).width + " vs " + legendWBefore;
        d.getSeries().get(0).setName("A");
        c.setLegendVertical(false);
        render(c);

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

            // ④c（性能 2026-09-29）paintSeries 单帧 memo：同帧重复取快照同引用；
            //     可见性直改（不经 fireChanged，图例 toggle 即此路径）与数据变更
            //     （版本递增）都必须失效重算
            java.util.List<double[]> psA = c.paintSeries();
            java.util.List<double[]> psB = c.paintSeries();
            assert psA == psB && psA.get(0) == psB.get(0) && psA.get(1) == psB.get(1)
                    : "同帧重复取快照应复用同一 List 与元素数组引用（单帧 memo）";
            d.getSeries().get(0).setVisible(false); // 直改可见性：无 fireChanged → 指纹失效
            java.util.List<double[]> psC = c.paintSeries();
            assert psC != psA && psC.size() == psA.size() - 1
                    : "可见性直改应使 memo 失效且系列数随可见集变化";
            d.getSeries().get(0).setVisible(true);
            d.getSeries().get(1).setValues(9d, 13d, 11d);
            d.fireChanged();
            java.util.List<double[]> psD = c.paintSeries();
            assert psD != psC && psD.get(1)[0] == 9d
                    : "数据变更（版本递增）应使 memo 失效并反映新值";

            // ④d（性能）xLabelMaxWidth 版本缓存：同键命中；数据变更后失效重算
            java.awt.image.BufferedImage tmpImg = new java.awt.image.BufferedImage(
                    1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D tmpG = tmpImg.createGraphics();
            FontMetrics tmpFm = tmpG.getFontMetrics(theme().getFontCaption());
            int xlw0 = c.xLabelMaxWidth(tmpFm, 0, 3);
            assert xlw0 > 0 : "类目最宽标签宽应 > 0, got " + xlw0;
            assert c.xLabelMaxWidth(tmpFm, 0, 3) == xlw0 : "同键重复调用应命中缓存同值";
            d.setCategories(java.util.Arrays.asList("一月", "二月", "三月三月三月"));
            int xlw1 = c.xLabelMaxWidth(tmpFm, 0, 3);
            assert xlw1 > xlw0 : "数据变更后缓存应失效并给出更宽标签, got " + xlw1 + " vs " + xlw0;
            d.setCategories(java.util.Arrays.asList("一月", "二月", "三月"));
            tmpG.dispose();

            // ④e（性能）tickLabels 双槽缓存：同刻度集同引用；不同刻度集失效；双槽不互逐
            String[] tl0 = c.tickLabels(new double[]{0d, 50d, 100d}, 50d);
            String[] tl1 = c.tickLabels(new double[]{0d, 50d, 100d}, 50d);
            assert tl0 == tl1 : "同刻度集重复格式化应复用缓存串数组";
            assert tl0[2].equals("100") : "缓存串内容应正确, got " + tl0[2];
            String[] tl2 = c.tickLabels(new double[]{0d, 100d, 200d}, 100d);
            assert tl2 != tl0 && tl2[2].equals("200") : "不同刻度集应失效重算";
            String[] tl3 = c.tickLabels(new double[]{0d, 50d, 100d}, 50d);
            assert tl3 == tl0 : "双槽下主/副轴刻度交替不互逐（首个键仍命中）";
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
        // 轴刻度按 axisTextColor 生效色对 fillBlank 断言（textSecondary 不达标的主题回退
        // textRegular，如 element-light #909399 对白底仅 3.08:1）；
        // tooltip 文字对 overlaySurface 断言（tooltip 底色已收编浮层表面 token，
        // 暗色 0x262727 提亮一级——遗留清理 2026-09-23）。
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                assertContrast(axisTextColor(t), t.getFillBlank(), tn + " 轴刻度文字", 4.5f);
                assertContrast(axisTextColor(t), t.getOverlaySurface(), tn + " tooltip 标题文字", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(), tn + " 图例名称文字", 4.5f);
                assertContrast(t.getTextRegular(), t.getOverlaySurface(), tn + " tooltip 名称文字", 4.5f);
                assertContrast(t.getTextPrimary(), t.getOverlaySurface(), tn + " tooltip 值文字", 4.5f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

        // ⑦b 内嵌 dataZoom 滑块（V4 T8）：布局缩减 + 查询 API + 交互状态机 + hover 抑制。
        // 交互经 dispatchEvent 真实事件序列（press/drag/release/moved）驱动，覆盖接线本身。
        class ZoomStub extends AstChart {
            final int[] hoverCalls = {0};
            final int[] repaintCalls = {0};
            // 桩=缩放能力替身（基类默认不支持；本节测的是缩放机构本身，经能力门放行）
            @Override
            protected boolean supportsZoom() { return true; }
            @Override
            public void repaint() {
                repaintCalls[0]++;
                super.repaint();
            }
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                g2.setColor(java.awt.Color.RED);
                g2.fillRect(plot.x, plot.y, plot.width, plot.height);
            }
            @Override
            protected HoverInfo locateHover(int px, int py) {
                hoverCalls[0]++;
                return null;
            }
            // 本节只测缩放机构：brush 恒无命中
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) { return Collections.<Integer>emptyList(); }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) { return Collections.<double[]>emptyList(); }
        }
        // ⑦b-0（V5 T2）zoom 消费方契约：默认 supportsZoom=false——setZoomEnabled(true)
        // 抛 IAE 且 zoomEnabled 保持 false（半开启态不得残留）；关闭方向恒允许。
        AstChart noZoom = stub();
        boolean zoomThrew = false;
        try { noZoom.setZoomEnabled(true); } catch (IllegalArgumentException e) { zoomThrew = true; }
        assert zoomThrew : "默认图表 setZoomEnabled(true) 应抛 IAE";
        assert !noZoom.isZoomEnabled() : "抛 IAE 后 zoom 应保持关闭";
        noZoom.setZoomEnabled(false); // 关闭不抛（能力门只拦开启方向）
        assert !noZoom.isZoomEnabled() : "setZoomEnabled(false) 应恒允许";
        // 覆写 supportsZoom 的桩（下方 ZoomStub）开启不抛——由 ⑦b 首行 setZoomEnabled(true) 隐式断言。

        boolean animPrev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            ZoomStub zc = new ZoomStub();
            zc.setSize(480, 320);
            render(zc);
            Rectangle basePlot = zc.lastPlotRect();
            assert !zc.isZoomEnabled() && zc.zoomBandRect() == null : "zoom 默认关闭且无 band";
            assert zc.zoomStartIndex(8) == 0 && zc.zoomEndIndex(8) == 8 : "未启用时窗口索引=全量";

            // ① 布局：启用后 plot 高度缩减一个条带，band 矩形位于 plot 下方 spaceSm 处
            zc.setZoomEnabled(true);
            render(zc);
            Rectangle zoomPlot = zc.lastPlotRect();
            int strip = ZOOM_BAND_H + theme().getSpaceSm();
            assert zoomPlot.height == basePlot.height - strip
                    : "启用 zoom 后 plot 高度应缩减滑块带条带, " + zoomPlot.height
                      + " vs " + basePlot.height;
            Rectangle band = zc.zoomBandRect();
            assert band != null && band.height == ZOOM_BAND_H : "band 高度应为 " + ZOOM_BAND_H;
            assert band.x == zoomPlot.x && band.width == zoomPlot.width : "band 与 plot 同 x 同宽";
            assert band.y == zoomPlot.y + zoomPlot.height + theme().getSpaceSm()
                    : "band 应位于 plot 下方 spaceSm 处";
            BufferedImage imgFull = render(zc); // 全窗基线（②b 编程式 setRange 前后对照）

            // ② 查询 API：默认窗=全量索引；设窗后按比例取整（floor/ceil，终点>起点）
            assert zc.zoomStartIndex(8) == 0 && zc.zoomEndIndex(8) == 8 : "默认窗全量索引";
            // ②b 编程式 setRange（spec §7.2「重置缩放」按钮类用法）：无任何鼠标事件派发，
            // 模型变更必须经监听器调度重绘（修复前窗口变画面不变），渲染产物随之变化
            // （12.5% 宽探针：全窗基线在选中窗内、[0.25,0.75] 时落在窗外遮罩区）
            int repaints0 = zc.repaintCalls[0];
            zc.getZoom().setRange(0.25, 0.75);
            assert zc.repaintCalls[0] > repaints0
                    : "编程式 setRange 应调度 repaint（模型变更→视图接线）";
            render(zc);
            assert zc.zoomActive() : "启用 + 非默认窗 → zoomActive";
            assert zc.zoomStartIndex(8) == 2 && zc.zoomEndIndex(8) == 6
                    : "0.25/0.75 × 8 → [2,6), got " + zc.zoomStartIndex(8) + "/" + zc.zoomEndIndex(8);
            BufferedImage imgQuarter = render(zc);
            int probeX = band.x + band.width / 8, probeY = band.y + band.height / 2;
            assert imgQuarter.getRGB(probeX, probeY) != imgFull.getRGB(probeX, probeY)
                    : "编程式 setRange 后选中窗渲染应变化（12.5% 探针出窗）";

            // ③ 滑块带实际绘制：带体横贯全宽（轨道+窗+遮罩均为不透明像素）
            band = zc.zoomBandRect();
            BufferedImage zimg = render(zc);
            int midY = band.y + band.height / 2;
            int opaque = 0;
            for (int x = band.x; x < band.x + band.width; x++) {
                if (((zimg.getRGB(x, midY) >>> 24) & 0xFF) > 0) opaque++;
            }
            assert opaque >= band.width - 2 : "滑块带应横贯 plot 全宽绘制, got " + opaque;

            // ④ 交互：轨道点击（窗宽保持，中心跳至点击处，右缘钳制）
            long stamp = System.currentTimeMillis();
            int mods = MouseEvent.BUTTON1_DOWN_MASK;
            int clickX = band.x + (int) Math.round(0.8 * band.width);
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_PRESSED, stamp, mods, clickX, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_RELEASED, stamp, mods, clickX, midY, 1, false));
            double span0 = zc.getZoom().getWindowSize();
            assert Math.abs(span0 - 0.5) < 1e-9 : "轨道点击应保持窗宽, got " + span0;
            double centerF = (double) (clickX - band.x) / band.width;
            double expCenter = Math.max(span0 / 2, Math.min(1d - span0 / 2, centerF));
            assert Math.abs(zc.getZoom().getStart() - (expCenter - span0 / 2)) < 1e-9
                    && Math.abs(zc.getZoom().getEnd() - (expCenter + span0 / 2)) < 1e-9
                    : "轨道点击后窗口中心应跳至点击处（越界侧贴边、窗宽不变）, got ["
                      + zc.getZoom().getStart() + "," + zc.getZoom().getEnd() + "]";

            // ⑤ 交互：DRAG_END——press 于 endPx、左拖 80px、release → end 减小且 start 不变
            double sBefore = zc.getZoom().getStart();
            int endPx = band.x + (int) Math.round(zc.getZoom().getEnd() * band.width);
            int dragTo = endPx - 80;
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_PRESSED, stamp, mods, endPx, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_DRAGGED, stamp, mods, dragTo, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_RELEASED, stamp, mods, dragTo, midY, 1, false));
            double expEnd = (double) (dragTo - band.x) / band.width;
            assert Math.abs(zc.getZoom().getEnd() - expEnd) < 0.02
                    : "拖 end 手柄应更新窗口 end, got " + zc.getZoom().getEnd() + " exp≈" + expEnd;
            assert zc.getZoom().getStart() == sBefore : "拖 end 手柄不应改动 start";

            // ⑥ 交互：DRAG_START——press 于 startPx、右拖 60px → start 增大且 end 不变
            double eBefore = zc.getZoom().getEnd();
            int startPx = band.x + (int) Math.round(zc.getZoom().getStart() * band.width);
            int drag2 = startPx + 60;
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_PRESSED, stamp, mods, startPx, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_DRAGGED, stamp, mods, drag2, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_RELEASED, stamp, mods, drag2, midY, 1, false));
            double expStart = (double) (drag2 - band.x) / band.width;
            assert Math.abs(zc.getZoom().getStart() - expStart) < 0.02
                    : "拖 start 手柄应更新窗口 start, got " + zc.getZoom().getStart() + " exp≈" + expStart;
            assert zc.getZoom().getEnd() == eBefore : "拖 start 手柄不应改动 end";

            // ⑦ 交互：DRAG_WINDOW——窗内按下平移 50px → 窗宽不变、整窗随动
            double span1 = zc.getZoom().getWindowSize();
            double s1 = zc.getZoom().getStart(), e1 = zc.getZoom().getEnd();
            int winMid = band.x + (int) Math.round((s1 + e1) / 2 * band.width);
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_PRESSED, stamp, mods, winMid, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_DRAGGED, stamp, mods, winMid + 50, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_RELEASED, stamp, mods, winMid + 50, midY, 1, false));
            double shift = 50d / band.width;
            assert Math.abs((zc.getZoom().getEnd() - zc.getZoom().getStart()) - span1) < 1e-9
                    : "窗拖应保持窗宽";
            assert Math.abs(zc.getZoom().getStart() - (s1 + shift)) < 0.02
                    : "窗拖应整窗平移, got start " + zc.getZoom().getStart() + " exp≈" + (s1 + shift);

            // ⑧ 交互：最小窗宽钳制经拖动生效——end 手柄拖过 start → 窗宽钳在 MIN_WINDOW
            double s2 = zc.getZoom().getStart();
            int endPx2 = band.x + (int) Math.round(zc.getZoom().getEnd() * band.width);
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_PRESSED, stamp, mods, endPx2, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_DRAGGED, stamp, mods, band.x + 2, midY, 1, false));
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_RELEASED, stamp, mods, band.x + 2, midY, 1, false));
            assert Math.abs(zc.getZoom().getWindowSize() - ChartZoom.MIN_WINDOW) < 1e-9
                    : "手柄拖越对侧 → 最小窗宽钳制, got " + zc.getZoom().getWindowSize();
            assert zc.getZoom().getStart() == s2 : "越界拖动不应改动 start";

            // ⑨ zoomBand 优先：带内 moved 走手型光标且不探测 hover；带外恢复
            int calls0 = zc.hoverCalls[0];
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_MOVED, stamp, 0, band.x + band.width / 2, midY, 0, false));
            assert zc.hoverCalls[0] == calls0 : "带内 moved 应抑制 hover 探测（zoomBand 优先）";
            assert zc.getCursor().getType() == java.awt.Cursor.HAND_CURSOR : "带内应为手型光标";
            zc.dispatchEvent(new MouseEvent(zc, MouseEvent.MOUSE_MOVED, stamp, 0, 2, 2, 0, false));
            assert zc.hoverCalls[0] == calls0 + 1 : "带外 moved 应恢复 hover 探测";
            assert zc.getCursor().getType() == java.awt.Cursor.DEFAULT_CURSOR : "带外应恢复默认光标";

            // ⑩ 关闭态：plot 高度还原、band 清空、窗口状态保留（模型独立）
            zc.setZoomEnabled(false);
            render(zc);
            assert zc.lastPlotRect().height == basePlot.height : "关闭 zoom 后 plot 高度应还原";
            assert zc.zoomBandRect() == null : "关闭 zoom 后无 band";
            assert Math.abs(zc.getZoom().getWindowSize() - ChartZoom.MIN_WINDOW) < 1e-9
                    : "关闭 zoom 不清零窗口状态（模型独立）";
            assert zc.zoomStartIndex(8) == 0 && zc.zoomEndIndex(8) == 8 : "关闭后窗口索引回全量";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animPrev);
        }

        // ⑦c 框选刷选 Brush（V5 T8）：选区绘制/命中回调/单击清除/zoom 并存/关闭回归/反向验证。
        // 交互经 dispatchEvent 真实事件序列（press/drag/release）驱动，覆盖接线本身。
        class BrushStub extends AstChart {
            final int[] selectedCalls = {0};
            final int[] clearedCalls = {0};
            List<Integer> lastIndices;
            List<double[]> lastPoints;
            // 反向验证开关：置位后 hitTestBrush 返回注入索引 {7,8}（回调参数断言必须真实侦测）
            boolean broken;
            @Override
            protected boolean supportsZoom() { return true; }
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                g2.setColor(java.awt.Color.RED);
                g2.fillRect(plot.x, plot.y, plot.width, plot.height);
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
            // 桩固定点：plot 内 1/4 与 3/4 处两枚像素点（真实图元命中在 T9 散点/折线实装）
            private Point stubPoint(int i) {
                Rectangle plot = lastPlotRect();
                int f = i == 0 ? 1 : 3;
                return new Point(plot.x + plot.width * f / 4, plot.y + plot.height * f / 4);
            }
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) {
                if (broken) return java.util.Arrays.asList(7, 8);
                List<Integer> out = new ArrayList<Integer>();
                for (int i = 0; i < 2; i++) {
                    if (selection.contains(stubPoint(i))) out.add(i);
                }
                return out;
            }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) {
                List<double[]> pts = new ArrayList<double[]>();
                for (int i : indices) {
                    Point p = stubPoint(i);
                    pts.add(new double[]{p.x, p.y});
                }
                return pts;
            }
        }
        boolean brushAnimPrev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            BrushStub bc = new BrushStub();
            bc.setSize(480, 320);
            render(bc);
            bc.addBrushListener(new BrushListener() {
                public void brushSelected(List<Integer> idx, List<double[]> pts) {
                    bc.selectedCalls[0]++;
                    bc.lastIndices = idx;
                    bc.lastPoints = pts;
                }
                public void brushCleared() { bc.clearedCalls[0]++; }
            });
            long stamp = System.currentTimeMillis();
            int mods = MouseEvent.BUTTON1_DOWN_MASK;

            // ① 选区绘制：brushEnabled 默认 false；启用后 plot 内拖拽出现选区矩形，
            //    选区内为 primary 0.15 混合像素、边框为 borderBase 虚线
            assert !bc.isBrushEnabled() && bc.brushRectForTest() == null : "brush 默认关闭且无选区";
            bc.setBrushEnabled(true);
            render(bc);
            Rectangle bp = bc.lastPlotRect();
            BufferedImage imgBase = render(bc);
            // 拖拽端点各外扩 3px：桩点恰在 plot 1/4 与 3/4 处，而 Rectangle.contains 对
            // 右/下边界排他（onZoomPressed 命中区外扩同款教训）——外扩保证两枚桩点严格入选区
            int bx1 = bp.x + bp.width / 4 - 3, by1 = bp.y + bp.height / 4 - 3;
            int bx2 = bp.x + bp.width * 3 / 4 + 3, by2 = bp.y + bp.height * 3 / 4 + 3;
            // 在拖拽中态检查选区绘制（release 留给 ②）
            bc.dispatchEvent(new MouseEvent(bc, MouseEvent.MOUSE_PRESSED, stamp, mods, bx1, by1, 1, false));
            bc.dispatchEvent(new MouseEvent(bc, MouseEvent.MOUSE_DRAGGED, stamp, mods, bx2, by2, 1, false));
            Rectangle sel = bc.brushRectForTest();
            assert sel != null && sel.x == Math.min(bx1, bx2) && sel.y == Math.min(by1, by2)
                    && sel.width == bx2 - bx1 && sel.height == by2 - by1
                    : "拖拽中选区矩形应随动（归一化左上角+正宽高）, got " + sel;
            BufferedImage imgDrag = render(bc);
            Color prim = theme().getPrimary();
            int px1 = sel.x + sel.width / 2, py1 = sel.y + sel.height / 2;
            int baseRgb = imgBase.getRGB(px1, py1), dragRgb = imgDrag.getRGB(px1, py1);
            assert dragRgb != baseRgb : "选区内应出现选区填充（基线像素被改变）";
            int expR = Math.round(prim.getRed() * BRUSH_FILL_ALPHA + ((baseRgb >> 16) & 0xFF) * (1f - BRUSH_FILL_ALPHA));
            int expG = Math.round(prim.getGreen() * BRUSH_FILL_ALPHA + ((baseRgb >> 8) & 0xFF) * (1f - BRUSH_FILL_ALPHA));
            int expB = Math.round(prim.getBlue() * BRUSH_FILL_ALPHA + (baseRgb & 0xFF) * (1f - BRUSH_FILL_ALPHA));
            int gotR = (dragRgb >> 16) & 0xFF, gotG = (dragRgb >> 8) & 0xFF, gotB = dragRgb & 0xFF;
            assert Math.abs(gotR - expR) <= 2 && Math.abs(gotG - expG) <= 2 && Math.abs(gotB - expB) <= 2
                    : "选区填充应为 primary 0.15 混合, got (" + gotR + "," + gotG + "," + gotB
                      + ") exp≈(" + expR + "," + expG + "," + expB + ")";
            int borderHits = 0;
            for (int x = sel.x; x < sel.x + sel.width; x += 2) {
                if (imgDrag.getRGB(x, sel.y) != imgBase.getRGB(x, sel.y)) borderHits++;
            }
            assert borderHits > 0 : "选区边框虚线应真实绘制";

            // ② release 命中回调：监听器计数 + 索引/坐标参数 + 选区定格保留
            bc.dispatchEvent(new MouseEvent(bc, MouseEvent.MOUSE_RELEASED, stamp, mods, bx2, by2, 1, false));
            assert bc.selectedCalls[0] == 1 : "release 应触发一次 brushSelected, got " + bc.selectedCalls[0];
            assert bc.clearedCalls[0] == 0 : "命中时不应触发 brushCleared";
            assert bc.lastIndices.equals(java.util.Arrays.asList(0, 1))
                    : "桩固定命中应为 {0,1}, got " + bc.lastIndices;
            assert bc.lastPoints.size() == 2 : "坐标明细应与索引同长度";
            double[] hp0 = bc.lastPoints.get(0);
            assert Math.abs(hp0[0] - (bp.x + bp.width / 4)) < 1e-6
                    && Math.abs(hp0[1] - (bp.y + bp.height / 4)) < 1e-6
                    : "索引 0 坐标应为桩 plot 1/4 点, got " + hp0[0] + "," + hp0[1];
            assert sel.equals(bc.brushRectForTest()) : "release 后选区定格保留";

            // ③ plot 内单击（不成选区）→ brushCleared + 选区清空
            int cx = bp.x + bp.width / 2, cy = bp.y + bp.height / 2;
            drag(bc, stamp, mods, cx, cy, cx, cy);
            assert bc.clearedCalls[0] == 1 : "plot 内单击应触发 brushCleared";
            assert bc.brushRectForTest() == null : "单击后选区应清空";
            assert bc.selectedCalls[0] == 1 : "单击不成选区不应触发 brushSelected";

            // ④ 与 zoom 并存：brush 拖拽期间 zoom 窗口不动；brush 不劫持 zoom band
            bc.setZoomEnabled(true);
            render(bc);
            Rectangle bpz = bc.lastPlotRect();
            bc.getZoom().setRange(0.25, 0.75);
            double zs = bc.getZoom().getStart(), ze = bc.getZoom().getEnd();
            int zx1 = bpz.x + bpz.width / 4 - 3, zy1 = bpz.y + bpz.height / 4 - 3;
            int zx2 = bpz.x + bpz.width * 3 / 4 + 3, zy2 = bpz.y + bpz.height * 3 / 4 + 3;
            drag(bc, stamp, mods, zx1, zy1, zx2, zy2);
            assert bc.getZoom().getStart() == zs && bc.getZoom().getEnd() == ze
                    : "brush 拖拽期间 zoom 窗口不得变化, got [" + bc.getZoom().getStart()
                      + "," + bc.getZoom().getEnd() + "]";
            assert bc.selectedCalls[0] == 2 : "brush 拖拽应照常命中回调";
            Rectangle band = bc.zoomBandRect();
            int bandX = band.x + (int) Math.round(0.8 * band.width), bandY = band.y + band.height / 2;
            drag(bc, stamp, mods, bandX, bandY, bandX, bandY);
            assert Math.abs(bc.getZoom().getWindowSize() - 0.5) < 1e-9 : "band 点击窗宽保持";
            assert Math.abs(bc.getZoom().getStart() - 0.5) < 1e-9
                    : "brush 开启时 band 轨道点击仍应跳窗（press 在 plot 外 brush 不消费）";
            assert bc.clearedCalls[0] == 1 && bc.selectedCalls[0] == 2 : "band 点击不进 brush 状态机";
            bc.getZoom().setRange(zs, ze);

            // ⑤ brushEnabled=false 回归：plot 内拖拽无任何 brush 回调、不留选区、zoom 不动
            bc.setBrushEnabled(false);
            assert bc.brushRectForTest() == null : "关闭 brush 应清空选区";
            int selBefore = bc.selectedCalls[0], clrBefore = bc.clearedCalls[0];
            double zs2 = bc.getZoom().getStart(), ze2 = bc.getZoom().getEnd();
            drag(bc, stamp, mods, zx1, zy1, zx2, zy2);
            assert bc.selectedCalls[0] == selBefore && bc.clearedCalls[0] == clrBefore
                    : "关闭 brush 后 plot 内拖拽不应产生任何 brush 回调";
            assert bc.brushRectForTest() == null : "关闭 brush 后拖拽不得留下选区";
            assert bc.getZoom().getStart() == zs2 && bc.getZoom().getEnd() == ze2
                    : "关闭 brush 后行为与现状一致（plot 内拖拽不动 zoom）";

            // ⑥ 反向验证：桩 hitTestBrush 注入 {7,8} → 回调参数断言真实 AssertionError → 还原无残留
            bc.setBrushEnabled(true);
            bc.broken = true;
            drag(bc, stamp, mods, zx1, zy1, zx2, zy2);
            boolean detected = false;
            try {
                assert bc.lastIndices.equals(java.util.Arrays.asList(0, 1)) : "回调索引应为桩固定 {0,1}";
            } catch (AssertionError ex) {
                detected = true;
            }
            assert detected : "反向验证：hitTestBrush 破坏后回调参数断言必须真实 AssertionError";
            assert bc.lastIndices.equals(java.util.Arrays.asList(7, 8)) : "破坏态下回调确实收到注入索引";
            bc.broken = false;
            drag(bc, stamp, mods, zx1, zy1, zx2, zy2);
            assert bc.lastIndices.equals(java.util.Arrays.asList(0, 1)) : "还原后命中回调恢复固定 {0,1}";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(brushAnimPrev);
        }

        // ⑧ 移除层级安全（removeNotify→hideChartTip 不抛异常）
        c.removeNotify();

        // ⑨ 参考线 API（P1-D①）：校验 / 快照不可变 / 域并入数学 / 默认墨色双主题 ≥3:1
        AstChart rc = stub();
        assert rc.getReferenceLineCount() == 0 : "no ref lines initially";
        rc.addReferenceLine(1.2d, "UCL");
        rc.addReferenceLine(0.3d);
        assert rc.getReferenceLineCount() == 2 : "two ref lines";
        assert rc.getReferenceLines().get(0).value == 1.2d : "ref order = add order";
        assert rc.getReferenceLines().get(0).dashed : "default dashed";
        assert rc.getReferenceLines().get(1).label == null : "labelless overload";
        boolean threw = false;
        try {
            rc.addReferenceLine(Double.NaN);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "NaN reference value must be rejected";
        threw = false;
        try {
            rc.addReferenceLine(Double.POSITIVE_INFINITY);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "infinite reference value must be rejected";
        threw = false;
        try {
            rc.getReferenceLines().add(new AstChart.ReferenceLine(0d, null, null, true));
        } catch (UnsupportedOperationException e) {
            threw = true;
        }
        assert threw : "reference lines view must be unmodifiable";
        double[] folded = rc.foldReferenceDomain(new double[]{0d, 1d});
        assert folded[0] <= 0.3d && folded[1] >= 1.2d
                : "domain must fold reference values, got [" + folded[0] + "," + folded[1] + "]";
        rc.clearReferenceLines();
        assert rc.getReferenceLineCount() == 0 : "clear ref lines";
        double[] id = rc.foldReferenceDomain(new double[]{2d, 3d});
        assert id[0] == 2d && id[1] == 3d : "empty fold is identity";
        // 默认线色（refLineInk 派生墨，非文本图形）对图表表面 fillBlank 与浮层表面
        // overlaySurface 均 ≥3:1（WCAG 1.4.11），明暗双主题。断言入口 = 项目现有
        // SelfCheckBase.assertContrast(fg, bg, where, minRatio)（非文本传 3.0f）；
        // element-light danger #F56C6C 对白底仅 2.90:1，故默认墨经 ensureContrast
        // 派生（#EF6969=3.05:1）而非改主题色（dark #F56C6C 对 #141414 已 6.35:1 原样）。
        String savedInkTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme rt = org.swelement.core.theme.ThemeManager.getCurrent();
                Color ink = refLineInk();
                assertContrast(ink, rt.getFillBlank(), tn + " refLine ink on chart surface", 3.0f);
                assertContrast(ink, rt.getOverlaySurface(), tn + " refLine ink on overlay surface", 3.0f);
                // Wave3 ⑥ N11：缩放窗框（zoomFrameInk 派生）+ 手柄（textSecondary 派生）≥3:1
                assertContrast(zoomFrameInk(), theme().getFillLight(),
                        tn + " zoom 窗框 on 窗底 fillLight (1.4.11)", 3.0f);
                assertContrast(zoomFrameInk(), rt.getFillBlank(),
                        tn + " zoom 窗框 on 图表面 (1.4.11)", 3.0f);
                assertContrast(zoomHandleInk(), rt.getFillLight(),
                        tn + " zoom 手柄 on 窗底 fillLight (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedInkTheme);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(savedInkTheme)
                : "恢复主题现场";

        // ⑩ 通用双 Y 轴（V2 备忘池，spec §2/§7）：系列轴登记机构——查询兜底 / IAE 守卫 /
        //    身份语义 / hasSecondarySeries 随可见性切换；右轴通用绘制以桩 paintPlot 直接
        //    调用做像素探针（Line/Bar 消费子类的整图门禁在各子类 selfCheck）。
        class SecAxisStub extends AstChart {
            Rectangle lastPlot;
            int repaints = 0;
            @Override public void repaint() { repaints++; super.repaint(); }
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                // 桩固定刻度 0/50/100：左轴 + 右轴同框。按 paintSecondaryYAxis 契约传
                // 内层收缩矩形（右带 80px 预留在组件内，名称/刻度不被组件缘裁剪）
                Rectangle inner = new Rectangle(plot.x, plot.y, plot.width - 80, plot.height);
                paintYAxis(g2, inner, new LinearScale(0d, 100d), new double[]{0d, 50d, 100d});
                paintSecondaryYAxis(g2, inner, new LinearScale(0d, 100d), new double[]{0d, 50d, 100d});
                lastPlot = inner;
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) { return Collections.<Integer>emptyList(); }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) { return Collections.<double[]>emptyList(); }
        }
        SecAxisStub sc = new SecAxisStub();
        ChartData sd = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        Series sa = new Series("A", 10d, 20d, 30d);
        Series sb = new Series("B", 1d, 2d, 3d);
        sd.addSeries(sa);
        sd.addSeries(sb);
        sc.setChartData(sd);
        sc.setSize(480, 320);

        // ⑩-1 兜底：未登记 / null 恒主轴 0（spec §2「未登记系列恒主轴」）
        assert sc.getSeriesAxis(sa) == 0 && sc.getSeriesAxis(sb) == 0 && sc.getSeriesAxis(null) == 0
                : "未登记/null 系列应兜底主轴 0";
        assert !sc.hasSecondarySeries() : "未登记时不应有副轴系列";

        // ⑩-2 登记/重载回读 + 变更 repaint + hasSecondarySeries 随登记与可见性切换
        int rp0 = sc.repaints;
        sc.setSeriesAxis(sb, 1);
        assert sc.repaints > rp0 : "setSeriesAxis 变更应调度 repaint";
        assert sc.getSeriesAxis(sb) == 1 : "登记后应回读 1";
        assert sc.hasSecondarySeries() : "存在可见副轴系列 → true";
        sb.setVisible(false);
        assert !sc.hasSecondarySeries() : "副轴系列全部隐藏 → false";
        sb.setVisible(true);
        assert sc.hasSecondarySeries() : "副轴系列恢复可见 → true";
        sc.setSeriesAxis(0, 1);
        assert sc.getSeriesAxis(sa) == 1 : "index 重载应解析到对应系列实例";
        sc.setSeriesAxis(sa, 0);

        // ⑩-3 IAE 守卫（消息附违规值，spec §7-6）
        boolean secThrew = false;
        try {
            sc.setSeriesAxis(sa, 2);
        } catch (IllegalArgumentException e) {
            secThrew = e.getMessage() != null && e.getMessage().contains("axis=2");
        }
        assert secThrew : "axis=2 应抛 IAE 且附值";
        secThrew = false;
        try {
            sc.setSeriesAxis(-1, 1);
        } catch (IllegalArgumentException e) {
            secThrew = e.getMessage() != null && e.getMessage().contains("-1");
        }
        assert secThrew : "seriesIndex=-1 应抛 IAE 且附值";
        secThrew = false;
        try {
            sc.setSeriesAxis(null, 1);
        } catch (IllegalArgumentException e) {
            secThrew = true;
        }
        assert secThrew : "null series 应抛 IAE";

        // ⑩-4 身份语义（IdentityHashMap）：登记随实例而非名称/位置——removeSeries 后
        //    其余系列不串位、同名新 Series 实例不继承登记、残留条目无害
        sc.setSeriesAxis(sb, 0); // 复位 ⑩-2 的登记，隔离本节断言
        sc.setSeriesAxis(sa, 1);
        sd.removeSeries(sa);
        assert sc.getSeriesAxis(sb) == 0 : "removeSeries 后其余系列登记不得串位";
        Series sa2 = new Series("A", 5d, 6d, 7d);
        sd.addSeries(sa2);
        assert sc.getSeriesAxis(sa2) == 0 : "同名新 Series 实例不得继承登记（身份语义）";
        assert sc.getSeriesAxis(sa) == 1 : "残留条目按身份查询保持原登记（无害）";
        sd.addSeries(sa); // 原实例回归：登记仍随实例生效
        assert sc.getSeriesAxis(sa) == 1 && sc.hasSecondarySeries() : "重新加回后登记仍随实例";

        // ⑩-5 右轴通用绘制像素探针：右脊线（borderLighter）+ 右刻度文字 + 名称墨（对照渲染）
        BufferedImage secImg = render(sc);
        Rectangle secPlot = sc.lastPlot;
        Color spineC = theme().getBorderLighter();
        int spineX = secPlot.x + secPlot.width;
        int spineInk = 0;
        for (int y = secPlot.y; y < secPlot.y + secPlot.height; y++) {
            Color spinePix = new Color(secImg.getRGB(spineX, y));
            if (Math.abs(spinePix.getRed() - spineC.getRed()) <= 12
                    && Math.abs(spinePix.getGreen() - spineC.getGreen()) <= 12
                    && Math.abs(spinePix.getBlue() - spineC.getBlue()) <= 12) {
                spineInk++;
            }
        }
        assert spineInk >= secPlot.height / 2 : "右缘应有 borderLighter 脊线, got " + spineInk;
        // 右刻度文字：脊线右侧一格间距起的带内应有深色文字墨（刻度 0/50/100 逐档探）
        boolean secTickInk = false;
        for (double t : new double[]{0d, 50d, 100d}) {
            int ty = secPlot.y + (int) Math.round(secPlot.height * (1d - t / 100d));
            for (int dx = 2; dx < 40 && !secTickInk; dx++) {
                for (int dy = -9; dy <= 9 && !secTickInk; dy++) {
                    int tickPix = secImg.getRGB(spineX + dx, ty + dy);
                    if (((tickPix >>> 24) & 0xFF) >= 200
                            && Math.max((tickPix >> 16) & 0xFF,
                                        Math.max((tickPix >> 8) & 0xFF, tickPix & 0xFF)) < 170) {
                        secTickInk = true; // 深色文字墨（浅主题下 axisTextColor 恒深）
                    }
                }
            }
        }
        assert secTickInk : "脊线右侧应有副轴刻度文字墨";
        // 带宽口径：band = 最宽刻度 + gap（名称 null 不加名称带）——与左轴 axisInsets 镜像
        java.awt.Graphics2D secTmpG = secImg.createGraphics();
        FontMetrics secFm = secTmpG.getFontMetrics(theme().getFontCaption());
        secTmpG.dispose();
        int expBand = secFm.stringWidth("100") + theme().getSpaceXs();
        assert sc.secondaryBandWidth(secFm, new double[]{0d, 50d, 100d}) == expBand
                : "secondaryBandWidth 应为最宽刻度+gap, got " + sc.secondaryBandWidth(secFm, new double[]{0d, 50d, 100d})
                  + " exp " + expBand;
        // 名称：开启后带内加宽一个名称带、刻度带外侧出现新墨（与关闭态对照防空通过）
        BufferedImage secNoName = render(sc);
        sc.setSecondaryAxisName("良率");
        assert "良率".equals(sc.getSecondaryAxisName()) : "副轴名 getter 应回读";
        BufferedImage secNamed = render(sc);
        int secNameBand = secFm.getHeight() + theme().getSpaceXs();
        assert sc.secondaryBandWidth(secFm, new double[]{0d, 50d, 100d}) == expBand + secNameBand
                : "名称非空时 band 应加宽一个名称带";
        boolean nameDiff = false;
        int nameX0 = spineX + theme().getSpaceXs() + secFm.stringWidth("100") + theme().getSpaceXs();
        for (int y = secPlot.y + secPlot.height / 4;
                y < secPlot.y + secPlot.height * 3 / 4 && !nameDiff; y++) {
            for (int x = Math.max(0, nameX0 - 4);
                    x < Math.min(secNamed.getWidth(), nameX0 + secFm.getHeight() + 4); x++) {
                if (secNamed.getRGB(x, y) != secNoName.getRGB(x, y)) { nameDiff = true; break; }
            }
        }
        assert nameDiff : "副轴名称应在刻度带外侧出现旋转墨（对照渲染）";
        sc.setSecondaryAxisName(null);

        // ⑩-6 副轴文字 AA（spec §7-8）：右轴刻度/名称走 axisTextColor，双主题对图表
        //      表面 fillBlank ≥4.5:1（WCAG AA 最高优先级）
        String secSaved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme st = org.swelement.core.theme.ThemeManager.getCurrent();
                assertContrast(axisTextColor(st), st.getFillBlank(), tn + " 副轴刻度/名称文字", 4.5f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(secSaved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(secSaved)
                : "恢复主题现场";

        // ⑪ 图表图片导出（V2+ 并行批 C，spec 2026-09-27-chart-export §2）：离屏渲染 /
        //    PNG 写出 / 剪贴板。动画全局禁用保证像素确定性（AstPieChart selfCheck 同款
        //    教训：enter 若真实起播，两次渲染间进度漂移 → samePixels 非确定性红）。
        boolean prevExportAnim = org.swelement.core.Animator.isAnimationsEnabled();
        java.io.File expTmp1 = null;
        java.io.File expTmpDir = null;
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);

            // ⑪-1 离屏渲染 oracle（最强门禁）：renderToImage 与既有 render()（同一 paint
            //    路径）同尺寸逐字节一致 + 调用前后组件 size 不变（无副作用红线）
            AstChart ex = stub();
            ex.setTitle("月度产量");
            ex.setChartData(sample());
            ex.setSize(480, 320);
            BufferedImage off = ex.renderToImage(480, 320);
            assert off != null && off.getWidth() == 480 && off.getHeight() == 320
                    : "renderToImage 应返回请求尺寸非 null 图, got "
                      + off.getWidth() + "x" + off.getHeight();
            assert samePixels(off, render(ex)) : "离屏渲染应与屏上绘制逐字节一致（同一 paint 路径）";
            assert ex.getWidth() == 480 && ex.getHeight() == 320
                    : "renderToImage 调用后组件 size 应复原";

            // ⑪-1a 异尺寸跨实例：目标尺寸 ≠ 当前尺寸时输出请求尺寸，且内容与「真实该尺寸」
            //    实例逐字节一致（setSize+doLayout 路径真实生效，非碰巧等于当前尺寸）
            AstChart ex2 = stub();
            ex2.setTitle("月度产量");
            ex2.setChartData(sample());
            ex2.setSize(300, 200);
            BufferedImage off300 = ex.renderToImage(300, 200);
            assert off300 != null && off300.getWidth() == 300 && off300.getHeight() == 200
                    : "非当前尺寸渲染应返回请求尺寸";
            assert samePixels(off300, render(ex2)) : "异尺寸离屏渲染应与同尺寸实例逐字节一致";
            assert ex.getWidth() == 480 && ex.getHeight() == 320
                    : "异尺寸渲染后组件 size 应复原（480×320）";

            // ⑪-1b IAE 附值（width/height ≤0，spec §1）
            boolean expIae = false;
            try {
                ex.renderToImage(0, 320);
            } catch (IllegalArgumentException e) {
                expIae = e.getMessage() != null && e.getMessage().contains("width=0");
            }
            assert expIae : "width=0 应抛 IAE 且附值";
            expIae = false;
            try {
                ex.renderToImage(480, -1);
            } catch (IllegalArgumentException e) {
                expIae = e.getMessage() != null && e.getMessage().contains("height=-1");
            }
            assert expIae : "height=-1 应抛 IAE 且附值";

            // ⑪-2 PNG 导出：写出 → ImageIO.read 回读 → 与 renderToImage 逐字节一致；
            //    失败路径（目标为目录，不可写）返回 false 不抛；null file IAE 附值
            expTmp1 = java.io.File.createTempFile("astchart_export_", ".png");
            expTmp1.deleteOnExit();
            assert ex.exportPng(expTmp1, 480, 320) : "exportPng 到可写临时文件应返回 true";
            BufferedImage back = javax.imageio.ImageIO.read(expTmp1);
            BufferedImage again = ex.renderToImage(480, 320);
            assert back != null && samePixels(back, again) : "PNG 回读应与 renderToImage 逐字节一致";
            assert ex.getWidth() == 480 && ex.getHeight() == 320 : "exportPng 调用后组件 size 应复原";
            expTmpDir = java.io.File.createTempFile("astchart_export_dir_", ".tmp");
            assert expTmpDir.delete() && expTmpDir.mkdir() : "测试前置：目录占位创建失败";
            expTmpDir.deleteOnExit();
            assert !ex.exportPng(expTmpDir, 480, 320) : "导出目标为目录（不可写）应返回 false 而非抛出";
            expIae = false;
            try {
                ex.exportPng(null, 480, 320);
            } catch (IllegalArgumentException e) {
                expIae = e.getMessage() != null && e.getMessage().contains("null");
            }
            assert expIae : "file=null 应抛 IAE 且附值";

            // ⑪-3 剪贴板：headless（CI 即 headless）显式 ISE 中文附值断言；非 headless
            //    跳过实际复制（不污染真实剪贴板，仅要求不崩）。尺寸 IAE 先于 headless 判定。
            if (GraphicsEnvironment.isHeadless()) {
                boolean expIse = false;
                try {
                    ex.copyToClipboard(480, 320);
                } catch (IllegalStateException e) {
                    expIse = e.getMessage() != null && e.getMessage().contains("480")
                            && e.getMessage().contains("无头");
                }
                assert expIse : "headless 下 copyToClipboard 应抛 ISE 且中文消息附尺寸值";
            }
            expIae = false;
            try {
                ex.copyToClipboard(0, 320);
            } catch (IllegalArgumentException e) {
                expIae = e.getMessage() != null && e.getMessage().contains("width=0");
            }
            assert expIae : "copyToClipboard 尺寸 IAE 应先于 headless 判定且附值";

            // ⑪-4 家族抽查：折线/饼图各一实例经基类导出路径可渲染可写出（基类通用性）
            AstLineChart line = new AstLineChart(sample());
            line.setSize(560, 360);
            BufferedImage limg = line.renderToImage(560, 360);
            assert limg != null && limg.getWidth() == 560 && limg.getHeight() == 360
                    : "折线 renderToImage 应返回请求尺寸";
            java.io.File lpng = java.io.File.createTempFile("astchart_line_", ".png");
            lpng.deleteOnExit();
            assert line.exportPng(lpng, 560, 360) : "折线 exportPng 应成功";
            BufferedImage lback = javax.imageio.ImageIO.read(lpng);
            assert lback != null && samePixels(lback, limg) : "折线 PNG 回读应逐字节一致";
            lpng.delete();

            ChartData pieData = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            pieData.addSeries(new Series("S", 100d, 60d, 40d));
            AstPieChart pie = new AstPieChart(pieData);
            pie.setSize(560, 360);
            BufferedImage pimg = pie.renderToImage(560, 360);
            assert pimg != null && pimg.getWidth() == 560 && pimg.getHeight() == 360
                    : "饼图 renderToImage 应返回请求尺寸";
            java.io.File ppng = java.io.File.createTempFile("astchart_pie_", ".png");
            ppng.deleteOnExit();
            assert pie.exportPng(ppng, 560, 360) : "饼图 exportPng 应成功";
            BufferedImage pback = javax.imageio.ImageIO.read(ppng);
            assert pback != null && samePixels(pback, pimg) : "饼图 PNG 回读应逐字节一致";
            ppng.delete();
        } catch (java.io.IOException e) {
            throw new AssertionError("导出自检临时文件 IO 异常: " + e, e);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevExportAnim);
            if (expTmp1 != null) expTmp1.delete();
            if (expTmpDir != null) expTmpDir.delete();
        }

        // ⑫ 静态层分层缓存（perf2-chartlayer）：双路 samePixels oracle + 失效矩阵 + 释放护栏。
        //     双路 = 同一图「分层缓存路」vs「无缓存直绘路」（覆写 isPlotLayered=false 的对照
        //     实例）逐位比对——分层分解（静态几何 / 动态文字+系列+hover）像素不变的最强证明。
        //     矩阵：双主题（light/dark）× 双尺寸（初始/resize 后）+ hover 态 + enter/tween
        //     中程（动画全局禁用保证确定性，⑪ 同款纪律）。
        String savedTheme12 = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        boolean prevAnim12 = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                for (int[] size : new int[][]{{560, 360}, {640, 420}}) {
                    ChartData d12 = new ChartData(java.util.Arrays.asList(
                            "一月", "二月", "三月", "四月", "五月", "六月"));
                    d12.addSeries(new Series("甲", 120d, 200d, 150d, 80d, 170d));
                    d12.addSeries(new Series("乙", 90d, 130d, 110d, 160d, 60d));
                    AstLineChart cachePath = new AstLineChart(d12);
                    cachePath.setTitle("分层缓存 oracle");
                    cachePath.setAxisNames("类目", "数值"); // 轴名（动态层文字）
                    cachePath.setZoomEnabled(true);        // 滑块带（静态轨道 + 动态缩略）
                    cachePath.addReferenceLine(180d, "UCL"); // 参考线（动态层，enterP 淡入）
                    cachePath.setSize(size[0], size[1]);
                    BufferedImage built12 = render(cachePath);
                    BufferedImage hit12 = render(cachePath); // 缓存命中帧
                    assert samePixels(built12, hit12) : "⑫ 静态层命中帧应与构建帧逐位一致 ("
                            + tn + " " + size[0] + "x" + size[1] + ")";
                    assert cachePath.staticLayerBuildCount >= 1 && cachePath.staticLayerHitCount >= 1
                            : "⑫ 缓存路应至少一次构建与一次命中";
                    AstLineChart directPath = new AstLineChart(d12) {
                        @Override
                        protected boolean isPlotLayered() { return false; } // 无缓存直绘对照路
                    };
                    directPath.setTitle("分层缓存 oracle");
                    directPath.setAxisNames("类目", "数值");
                    directPath.setZoomEnabled(true);
                    directPath.addReferenceLine(180d, "UCL");
                    directPath.setSize(size[0], size[1]);
                    assert samePixels(built12, render(directPath))
                            : "⑫ 缓存路应与无缓存直绘路逐位一致 (" + tn + " " + size[0] + "x" + size[1] + ")";

                    // hover 态：crosshair + 数据点标记（动态层）双路一致
                    cachePath.hoverCategory = 2;
                    cachePath.hoverSeries = 0;
                    BufferedImage hover12 = render(cachePath);
                    assert samePixels(hover12, render(cachePath)) : "⑫ hover 命中帧确定性";
                    directPath.hoverCategory = 2;
                    directPath.hoverSeries = 0;
                    assert samePixels(hover12, render(directPath)) : "⑫ hover 态双路一致";

                    // 中程动画态：enter 揭示 clip 40% + tween 插值 50%（fireChanged 后
                    // setProgress 钉住中程——插值真实参与两路取值）双路一致
                    cachePath.anim.setProgress(A_ENTER, 0.4f);
                    d12.fireChanged(); // tweenFrom = 上次绘制目标
                    cachePath.anim.setProgress(A_TWEEN, 0.5f);
                    BufferedImage mid12 = render(cachePath);
                    assert samePixels(mid12, render(cachePath)) : "⑫ 中程动画命中帧确定性";
                    directPath.anim.setProgress(A_ENTER, 0.4f);
                    directPath.anim.setProgress(A_TWEEN, 0.5f);
                    assert samePixels(mid12, render(directPath)) : "⑫ 中程动画（enter clip + tween 插值）双路一致";

                    // 释放护栏：离屏即回收（多图仪表盘内存 = N×W×H×4B 的上限依据）
                    cachePath.removeNotify();
                    assert cachePath.staticLayerReleased()
                            : "⑫ removeNotify 应释放静态层缓存面 (VolatileImage flush + BI 置空)";
                    directPath.removeNotify();
                }
            }
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme12);

            // ⑫-2 失效矩阵：键任一分量变 → 重建；无变化帧 → 命中零重建
            ChartData dz = new ChartData(java.util.Arrays.asList(
                    "一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月"));
            dz.addSeries(new Series("甲", 120d, 200d, 150d, 80d, 170d, 140d, 190d));
            dz.addSeries(new Series("乙", 90d, 130d, 110d, 160d, 60d, 100d, 120d));
            AstLineChart zc = new AstLineChart(dz);
            zc.setTitle("失效矩阵");
            zc.setZoomEnabled(true);
            zc.setSize(480, 320);
            render(zc);
            int builds = zc.staticLayerBuildCount, hits = zc.staticLayerHitCount;
            assert builds >= 1 : "⑫-2 前置：首帧应构建静态层";
            render(zc);
            assert zc.staticLayerBuildCount == builds && zc.staticLayerHitCount == hits + 1
                    : "⑫-2 无变化帧应命中不重建";
            dz.fireChanged();
            render(zc);
            assert zc.staticLayerBuildCount == builds + 1 : "⑫-2 数据版本（fireChanged）应重建";
            zc.setSize(500, 340);
            render(zc);
            assert zc.staticLayerBuildCount == builds + 2 : "⑫-2 尺寸变化应重建";
            zc.getZoom().setRange(0.25, 0.75);
            render(zc);
            assert zc.staticLayerBuildCount == builds + 3 : "⑫-2 坐标域（zoom 窗口）应重建";
            dz.getSeries().get(0).setVisible(false); // 直改可见性不经 fireChanged
            render(zc);
            assert zc.staticLayerBuildCount == builds + 4 : "⑫-2 系列可见性指纹（直改）应重建";
            zc.setSeriesAxis(dz.getSeries().get(1), 1); // 副轴登记：内层收缩直改
            render(zc);
            assert zc.staticLayerBuildCount == builds + 5 : "⑫-2 setSeriesAxis（layoutStamp）应重建";
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            render(zc);
            assert zc.staticLayerBuildCount == builds + 6 : "⑫-2 主题代（onThemeUpdated）应重建";
            render(zc);
            assert zc.staticLayerBuildCount == builds + 6 : "⑫-2 主题切换后稳态帧应命中";
            zc.removeNotify();
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme12);
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim12);
        }
        // ⑬ W6 批次 B 基建钉（T1）：统一点击回调——ChartClickEvent(category,series) 派发 +
        //     手势仲裁（拖拽/右键/图例区不派发）+ 强引用多播。真窗（Wave5 T1 教训：
        //     JFrame+pack 宿主，裸 JPanel 不触发 notify）+ java.awt.Robot 原生点击
        //     （AstTableCore 真窗自检先例形态）；命中点用网格探针定位（4px 步进扫
        //     locateHover，不写死坐标）。headless / Robot 不可用环境跳过（打印说明）。
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot13 = null;
            try {
                robot13 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstChart click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot13 != null) {
                boolean animPrev13 = org.swelement.core.Animator.isAnimationsEnabled();
                JFrame probeFrame = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // enter/tween 直接落终值——几何确定
                    robot13.setAutoDelay(40);
                    final java.util.List<ChartClickEvent> hits = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<ChartClickEvent>());
                    AstChart probeChart = new AstBarChart(sample()); // 两系列三类目（② 同数据形态）
                    probeChart.setSize(480, 320);
                    probeFrame = selfCheckHostFrame(probeChart);
                    for (int i = 0; i < 20 && !probeChart.isShowing(); i++) pumpEdt();
                    assert probeChart.isShowing() : "⑬ 宿主窗应完成显示";
                    robot13.waitForIdle();
                    for (int i = 0; i < 5; i++) { pumpEdt(); nap(20); } // 首轮屏上 paint 沉降（几何同源）
                    // 网格探针：命中点 + 同点 locateHover 语义 oracle + 图例矩形快照（沉降后一次取齐）
                    java.awt.Point hitPt = probeChart.selfCheckProbeHoverPoint();
                    assert hitPt != null : "⑬ 网格探针应找到 locateHover 命中点";
                    final HoverInfo expect = probeChart.locateHover(hitPt.x, hitPt.y);
                    assert expect != null && expect.series >= 0
                            : "⑬ 探针点应为图元命中（series>=0 的柱矩形）";
                    assert !probeChart.legendItemRects.isEmpty() : "⑬ 前置：图例矩形已就绪";
                    final Rectangle legendRect = new Rectangle(probeChart.legendItemRects.get(0));
                    final ChartClickListener[] held = { new ChartClickListener() {
                        public void chartClicked(ChartClickEvent e) { hits.add(e); }
                    } };
                    probeChart.addChartClickListener(held[0]); // held 置 null 后监听器仍由组件持有
                    java.lang.ref.WeakReference<ChartClickListener> weak13 =
                            new java.lang.ref.WeakReference<ChartClickListener>(held[0]);

                    // 正钉：命中点左键单击 → 恰派发一次，category/series 与 locateHover 同口径
                    assert selfCheckRobotClick(robot13, probeChart, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑬ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits.size() < 1; i++) { pumpEdt(); nap(20); }
                    assert hits.size() == 1 : "⑬ 正钉：命中点击应恰派发一次, got " + hits.size();
                    ChartClickEvent ev13 = hits.get(0);
                    assert ev13.getCategory() == expect.category && ev13.getSeries() == expect.series
                            : "⑬ 正钉：派发 category/series 应与 locateHover 同口径, got ("
                              + ev13.getCategory() + "," + ev13.getSeries() + ") exp ("
                              + expect.category + "," + expect.series + ")";
                    assert ev13.getMouseEvent() != null
                            && ev13.getMouseEvent().getButton() == MouseEvent.BUTTON1
                            : "⑬ 正钉：事件应随附 BUTTON1 原件";

                    // 反钉 1：图例区左键点击 → hits 不增（图例走系列显隐，不进点击回调）
                    assert selfCheckRobotClick(robot13, probeChart, legendRect.x + 2, legendRect.y + 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑬ 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) pumpEdt();
                    assert hits.size() == 1 : "⑬ 反钉1：图例区点击不应派发, got " + hits.size();
                    probeChart.getChartData().getSeries().get(0).setVisible(true); // 还原图例点击造成的隐藏

                    // 反钉 2：右键（BUTTON3）命中点点击 → hits 不增
                    assert selfCheckRobotClick(robot13, probeChart, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑬ 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) pumpEdt();
                    assert hits.size() == 1 : "⑬ 反钉2：右键点击不应派发, got " + hits.size();

                    // 反钉 3：press 后拖出 40px 再 release（拖拽手势）→ hits 不增。
                    //     拖拽方向按命中点在组件内的余量取（release 恒落在组件内，事件不外泄）
                    int dragDx = hitPt.x + 40 < probeChart.getWidth() - 4 ? 40 : -40;
                    assert selfCheckRobotClick(robot13, probeChart, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx, 0)
                            : "⑬ 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) pumpEdt();
                    assert hits.size() == 1 : "⑬ 反钉3：拖拽释放不应派发, got " + hits.size();

                    // 强引用钉（2026-12-07，取代 A5 的反钉4）：held 置 null + GC 之后，
                    //     点击仍然派发（组件强引用持有监听器）
                    held[0] = null;
                    org.swelement.core.SelfCheckBase.forceGc();
                    assert weak13.get() != null : "⑬ 强引用钉：组件持有监听器，GC 之后不得被回收";
                    assert selfCheckRobotClick(robot13, probeChart, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑬ 强引用钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) pumpEdt();
                    assert hits.size() == 2
                            : "⑬ 强引用钉：外部引用置 null 并 GC 之后点击仍应派发, got " + hits.size();
                } finally {
                    if (probeFrame != null) {
                        selfCheckParkCursor(robot13, probeFrame); // 光标停左下角——防残留位注入后续真窗探针（见 helper javadoc）
                        probeFrame.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev13);
                }
            }
        }

        System.out.println("AstChart static layer surface: " + staticLayerSurfaceName());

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
            // 桩：固定命中 {0,1}（brush 机构测试用；消费方真实实装在 T9 散点/折线）
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) {
                return java.util.Arrays.asList(0, 1);
            }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) {
                List<double[]> pts = new ArrayList<double[]>();
                for (int i : indices) pts.add(new double[]{i, i * 2d});
                return pts;
            }
        };
    }

    /** 自检专用：派发 press→dragged→released 事件序列（brush/zoom 交互测试；两点重合即单击）。 */
    private static void drag(AstChart c, long stamp, int mods, int x1, int y1, int x2, int y2) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, stamp, mods, x1, y1, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, stamp, mods, x2, y2, 1, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, stamp, mods, x2, y2, 1, false));
    }

    // ==================== W6-T1 点击钉共用（自检） ====================

    /** W6-T1 自检共用：host 入 JFrame+pack+setVisible（Wave5 T1 教训：裸 JPanel 不触发
     *  addNotify/removeNotify）。alwaysOnTop 保证 Robot 原生点击不被他窗遮挡（门禁防
     *  flake）。返回 frame——调用方 finally dispose。 */
    static JFrame selfCheckHostFrame(AstChart chart) {
        JFrame f = new JFrame();
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.setAlwaysOnTop(true);
        JPanel host = new JPanel(new BorderLayout());
        host.add(chart, BorderLayout.CENTER);
        f.setContentPane(host);
        f.setLocation(60, 60);
        f.pack();
        f.setVisible(true);
        return f;
    }

    /** W6-T1 自检共用：泵一拍 EDT 事件（AstTableCore 真窗自检先例形态）。 */
    static void pumpEdt() {
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { } }); }
        catch (Throwable ignored) { }
    }

    /** W6-T1 自检共用：静默小睡（轮询等待用）。 */
    static void nap(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /**
     * W6-T1 自检共用：网格探针（4px 步进全组件扫描）找 locateHover 非空命中点——优先
     * series&gt;=0 的图元命中（柱/点），兜底任意命中点（饼/雷达 series 恒 -1）。
     * 须在组件已绘制（lastPlot/lastBars 就绪）后调用。
     *
     * @return 组件坐标命中点；无命中返回 null
     */
    Point selfCheckProbeHoverPoint() {
        Point fallback = null;
        for (int y = 0; y < getHeight(); y += 4) {
            for (int x = 0; x < getWidth(); x += 4) {
                HoverInfo info = locateHover(x, y);
                if (info == null) continue;
                if (info.series >= 0) return new Point(x, y);
                if (fallback == null) fallback = new Point(x, y);
            }
        }
        return fallback;
    }

    /**
     * W6-T1 自检共用：Robot 原生鼠标点击 chart 的组件坐标 (cx,cy)——mouseMove → press →
     * （dragDx/dragDy 非 0 时拖动）→ release → waitForIdle（事件已全部派发）。坐标换算 =
     * getLocationOnScreen + 组件内偏移（窗须可见）。
     *
     * @return true=已执行；false=robot/窗不可用（调用方跳过）
     */
    static boolean selfCheckRobotClick(java.awt.Robot robot, AstChart chart, int cx, int cy,
                                       int buttonMask, int dragDx, int dragDy) {
        if (robot == null || !chart.isShowing()) return false;
        Point loc = chart.getLocationOnScreen();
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

    /**
     * W6-T1 自检共用：探针收尾把物理光标停到屏幕左下角（任务栏带，无 Swing 探针窗）。
     * Robot 探针移动过真实光标——残留位置若落在后续真窗探针的默认窗位（实测 (280,155)
     * 恰在 AstDescriptions 停驻弹层探针窗的条目区），会注入真实鼠标事件取消其合成
     * dwell，造成门禁级联 flake（超时 + 失败路径窗未 dispose 挂死 JVM）。每个 Robot
     * 探针 finally 必须调用。
     */
    static void selfCheckParkCursor(java.awt.Robot robot, Window w) {
        try {
            GraphicsConfiguration gc = w != null ? w.getGraphicsConfiguration() : null;
            if (gc == null) {
                gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice().getDefaultConfiguration();
            }
            Rectangle b = gc.getBounds();
            robot.mouseMove(b.x + 4, b.y + b.height - 4);
            robot.waitForIdle();
        } catch (Throwable ignored) { }
    }

    /**
     * W6-T1 子类受益抽查共用钉：真窗 + Robot 左键单击网格探针命中点 → 断言点击回调与
     * locateHover 同口径（category/series/事件原件 BUTTON1）。断言失败照常抛
     * AssertionError（钉不可静默）；headless / Robot 不可用 / 无命中点环境返回 null
     * （调用方按环境守卫跳过）。host 布局会重排组件尺寸——finally 恢复原尺寸与 hover 态。
     *
     * @return 派发到的 ChartClickEvent；环境不可用时 null
     */
    ChartClickEvent selfCheckClickPin() {
        if (GraphicsEnvironment.isHeadless()) return null;
        java.awt.Robot robot;
        try { robot = new java.awt.Robot(); } catch (java.awt.AWTException e) { return null; }
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        Dimension preSize = getSize();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            robot.setAutoDelay(40);
            JFrame frame = selfCheckHostFrame(this);
            ChartClickEvent out = null;
            try {
                for (int i = 0; i < 20 && !isShowing(); i++) pumpEdt();
                assert isShowing() : "click pin 宿主窗应完成显示";
                robot.waitForIdle();
                for (int i = 0; i < 5; i++) { pumpEdt(); nap(20); } // 首轮屏上 paint 沉降
                Point hitPt = selfCheckProbeHoverPoint();
                if (hitPt == null) return null;
                final HoverInfo expect = locateHover(hitPt.x, hitPt.y);
                final java.util.List<ChartClickEvent> hits =
                        java.util.Collections.synchronizedList(new java.util.ArrayList<ChartClickEvent>());
                final ChartClickListener held = new ChartClickListener() {
                    public void chartClicked(ChartClickEvent e) { hits.add(e); }
                };
                addChartClickListener(held);
                try {
                    assert selfCheckRobotClick(robot, this, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "click pin Robot 点击应执行";
                    for (int i = 0; i < 25 && hits.size() < 1; i++) { pumpEdt(); nap(20); }
                    assert hits.size() == 1 : "click pin 命中点击应恰派发一次, got " + hits.size();
                    ChartClickEvent ev = hits.get(0);
                    assert expect != null
                            && ev.getCategory() == expect.category && ev.getSeries() == expect.series
                            : "click pin 派发应与 locateHover 同口径, got ("
                              + ev.getCategory() + "," + ev.getSeries() + ")";
                    assert ev.getMouseEvent() != null
                            && ev.getMouseEvent().getButton() == MouseEvent.BUTTON1
                            : "click pin 事件应随附 BUTTON1 原件";
                    out = ev;
                } finally {
                    removeChartClickListener(held);
                }
            } finally {
                selfCheckParkCursor(robot, frame); // 光标停左下角——防残留位注入后续真窗探针（见 helper javadoc）
                frame.dispose();
                hoverCategory = -1; // 真鼠标事件 hover 残留清理（后续探针不受污染）
                hoverSeries = -1;
            }
            return out;
        } finally {
            if (preSize.width > 0 && preSize.height > 0) setSize(preSize); // host 布局重排后复原
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
    }

    /** 离屏渲染。 */
    private static BufferedImage render(AstChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 逐像素一致（尺寸一致 + 全部 ARGB 相等）——导出 oracle 探针（批 C 自检 ⑪）。 */
    private static boolean samePixels(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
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
            @Override
            protected List<Integer> hitTestBrush(Rectangle selection) { return Collections.<Integer>emptyList(); }
            @Override
            protected List<double[]> brushPoints(List<Integer> indices) { return Collections.<double[]>emptyList(); }
        };
        chart.selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 图表基类一处声明，10 个子类（柱状/折线/饼图/雷达/散点/箱线/K线/控制/瀑布/帕累托）继承白得。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }
}
