package org.swelement.composite;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.FieldPosition;
import java.text.Format;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 设备监控墙（组合层，场景后缀 <b>View</b>，spec 批三追加节）：{@link DeviceSpec}
 * 声明的设备卡 N 列栅格墙——MES 车间「一屏看全部机台状态」场景。每卡 = 状态徽标
 * （token 色圆点 + 状态文字）+ 设备名 + 指标行 + 可选趋势 sparkline；卡头状态与
 * 指标值均支持<b>不重建卡</b>的单点实时更新（{@link #setStatus} / {@link #updateMetric}，
 * 两入口任意线程可调——非 EDT 自动 marshal 到 EDT）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstDeviceMonitorView wall = new AstDeviceMonitorView(4);   // 4 列（1..6，越界 IAE 附值）
 *   wall.addDevice(new DeviceSpec("CNC-01", "CNC 一号机")
 *                   .status(DeviceStatus.RUNNING)
 *                   .metric("主轴负载", 62, "%").metric("油温", 41, "℃")
 *                   .trend("主轴负载", 55, 58, 60, 62))
 *          .addDevice(new DeviceSpec("OVEN-02", "热处理炉").status(DeviceStatus.FAULT)
 *                   .metric("炉温", 812, "℃"));
 *   wall.setOnDeviceClick(id -&gt; openDeviceDetail(id));
 *   // 实时通道：单点更新（不重建卡；单指标卡复用 Statistic 400ms 滚动 + trend 尾追）
 *   wall.updateMetric("CNC-01", "主轴负载", 63.5);
 *   wall.setStatus("OVEN-02", DeviceStatus.IDLE);
 * </pre></p>
 *
 * <p><b>状态色向（token 系，AA 派生入绘制路径）</b>：RUNNING={@code getSuccess()} 系、
 * IDLE={@code getInfo()} 系、FAULT={@code getDanger()} 系、OFFLINE 与未设状态=
 * {@code getTextSecondary()} 系——圆点与状态文字统一取
 * {@code ElementTheme.ensureContrastMemo(token, overlaySurface, 4.5f)} 派生墨色
 * （对卡底 overlaySurface；AstKpiBoard DeltaBadge 同策略先例——element-light 下
 * 生 token 对白底仅 ~2.0:1，不达 WCAG AA 4.5:1），dark 主题原值达标时即原值；
 * {@code assertContrast} 断言入绘制路径（-ea 下每次绘制校验）。未设状态
 * （spec 未调 {@code status()}）显示 {@code devicemonitor.status.unset}（未知），按
 * OFFLINE 同色向处理、不计入故障数。</p>
 *
 * <p><b>读源裁定（卡内布局与指标滚动）</b>：</p>
 * <ul>
 *   <li><b>单指标卡内嵌 {@link AstStatistic}、多指标卡自绘指标行（无滚动）</b>：
 *       Statistic 的 400ms 数值滚动是其核心能力，单指标卡 = 「一颗大数字」场景，
 *       内嵌直享滚动（0→目标起步）；但一卡多指标嵌多颗 Statistic 时，每颗自带
 *       group(24)×2 内边距 + fontLarge×1.4 大数字，卡高与卡宽随指标数线性膨胀，
 *       破坏监控墙「一屏多机」的紧凑性——故多指标卡改自绘紧凑指标行
 *       （label 左 + value/unit 右，fontSmall 档，行距 SM），值更新直接落值重绘
 *       （无滚动，留档：如需多指标滚动可后续评估行内 mini-Statistic）。</li>
 *   <li><b>trend sparkline 直用</b>：单指标卡经 {@link AstStatistic#attachSparkline}
 *       挂载（Statistic 既有能力）；多指标卡由 {@link TrendArea} 全宽铺底 40px 手绘
 *       转发（AstStatistic 内嵌 sparkline 同款机制，值滚动动画由 AstSparkline 既有
 *       400ms tween 承担）。</li>
 *   <li><b>updateMetric 尾追</b>：命中带 trend 的指标时新值追加入趋势序列
 *       （滑窗上限 {@link #MAX_TREND_POINTS}，与库内实时图 40 点滑窗惯例同口径）。</li>
 *   <li><b>静默忽略</b>：未知 deviceId / 未知 metricLabel 不抛不重建、原值保持
 *       （实时通道数据源抖动不应炸 UI，见 {@link #updateMetric} javadoc）。</li>
 * </ul>
 *
 * <p><b>V1 边界（留档）</b>：FAULT 呼吸/脉动动画不做（V1 静态色点；spec「可选不做」）；
 * FAULT 卡自动置顶不做（装配序保持，spec 明示）；重复 id 装配抛 IAE（设备 id 是
 * 实时通道寻址键，不允许歧义）；trend 引用未声明指标抛 IAE（装配期，附标签）。</p>
 */
public class AstDeviceMonitorView extends AstContainerComponent {

    /** 列数上限（clamp 1..6，AstKpiBoard 同口径：超出监控墙可读性的密度上限）。 */
    public static final int MAX_COLUMNS = 6;

    /** trend 尾追滑窗上限（点）：超限丢最旧点，与库内实时图 40 点滑窗惯例同口径。 */
    public static final int MAX_TREND_POINTS = 40;

    /** 设备运行状态（四态；spec 未设 status 时按「未设」显示，见类 javadoc 状态色向节）。 */
    public enum DeviceStatus {
        /** 运行中（success 系）。 */
        RUNNING,
        /** 待机（info 系）。 */
        IDLE,
        /** 故障（danger 系；计入 {@link #getFaultCount()}）。 */
        FAULT,
        /** 离线（textSecondary 系）。 */
        OFFLINE
    }

    /** 设备卡栅格（定宽列）。 */
    private final AstGrid grid;
    /** 空态占位（0 卡时可见；描述走 devicemonitor.empty）。 */
    private final AstEmpty empty;
    /** 按装配序的设备卡（与 specs 一一对应）。 */
    private final List<DeviceCard> cards = new ArrayList<DeviceCard>();
    /** id → 卡（updateMetric/setStatus 寻址）。 */
    private final Map<String, DeviceCard> byId = new LinkedHashMap<String, DeviceCard>();
    /** 整卡点击回调（view 级；null = 无）。 */
    private Consumer<String> onDeviceClick;
    /** FAULT 实时计数（rebuild 重算 + setStatus 增减）。 */
    private int faultCount;

    /**
     * 创建设备监控墙。
     *
     * @param columns 列数（1..6，越界抛 IAE 附实际值）
     * @throws IllegalArgumentException columns 越界
     */
    public AstDeviceMonitorView(int columns) {
        if (columns < 1 || columns > MAX_COLUMNS) {
            throw new IllegalArgumentException(
                    "columns " + columns + " 超出区间 1.." + MAX_COLUMNS);
        }
        this.grid = new AstGrid(columns);
        this.empty = new AstEmpty(AstMessages.get("devicemonitor.empty"));
        setLayout(null);               // 手动布局（grid / empty 二选一铺满）
        add(grid);
        add(empty);
        rebuild();                     // 初态 = 0 卡空态（empty 占位、grid 隐藏）
    }

    /**
     * 追加一张设备卡（整墙重建后生效；监控墙 N 小，重建成本可忽略）。
     *
     * @param spec 设备规格（非 null；trend 须引用已声明指标）
     * @return this（链式）
     * @throws IllegalArgumentException spec 为 null / id 重复（附 id）/ trend 引用未声明指标（附标签）
     */
    public AstDeviceMonitorView addDevice(DeviceSpec spec) {
        if (spec == null) throw new IllegalArgumentException("spec must not be null");
        if (byId.containsKey(spec.id)) {
            throw new IllegalArgumentException("设备 id 重复: " + spec.id);
        }
        validateSpec(spec);
        specsAdd(spec);
        rebuild();
        return this;
    }

    /**
     * 整组替换（监控墙刷新场景）：清空旧卡，按新列表重建。旧卡连同其监听器/动画
     * 状态随卡对象一并丢弃，空列表清空回空态。
     *
     * @param list 新规格列表（非 null；元素非 null；空列表 = 清空）
     * @throws IllegalArgumentException list 为 null / 含 null 元素 / 内部 id 重复 / trend 引用未声明指标
     */
    public void setDevices(List<DeviceSpec> list) {
        if (list == null) throw new IllegalArgumentException("list must not be null");
        for (DeviceSpec s : list) {
            if (s == null) throw new IllegalArgumentException("list 含 null 元素");
        }
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (DeviceSpec s : list) {
            if (!seen.add(s.id)) {
                throw new IllegalArgumentException("设备 id 重复: " + s.id);
            }
            validateSpec(s);
        }
        specsClear();
        specsAddAll(list);
        rebuild();
    }

    /** 当前设备卡数（装配序规格数）。 */
    public int getDeviceCount() { return cards.size(); }

    /**
     * 移除一张设备卡（W7-T2 增量口）：按 id 定位规格并走 {@code setDevices} 同一装配路径
     * （specs 出表 + rebuild 整墙重建——与 addDevice/setDevices 同一结构写点纪律；监控墙
     * N 小，重建成本可忽略，见 addDevice javadoc）。故障计数随 rebuild 重算；移到 0 卡
     * 回空态；id 随之释放（同 id 可再 addDevice）。未命中或 null id 静默 no-op
     * （与 setStatus/updateMetric 的实时通道静默口径一致——数据源抖动不炸 UI）。
     *
     * @param id 设备 id（{@link DeviceSpec} 构造第一参）
     */
    public void removeDevice(String id) {
        if (id == null) return;
        DeviceSpec match = null;
        for (DeviceSpec s : specs) {
            if (s.id.equals(id)) { match = s; break; }
        }
        if (match == null) return;   // 未命中 no-op
        specs.remove(match);
        rebuild();
    }

    /**
     * 实时单点更新：定位卡内指标行/Statistic 就地更新（<b>不重建卡</b>）。单指标卡
     * 走 {@link AstStatistic#setValue}（既有 400ms 滚动；禁动画立即落终值）；多指标卡
     * 自绘行直接落值重绘（无滚动，见类 javadoc 裁定）。命中带 trend 的指标时新值
     * 追加入趋势序列（滑窗 {@link #MAX_TREND_POINTS}）。
     *
     * <p><b>线程</b>：任意线程可调——非 EDT 调用自动 marshal 到 EDT 执行（EDT 上同步执行）。</p>
     *
     * <p><b>静默忽略</b>：deviceId / metricLabel 为 null、未知设备、未知指标——不抛
     * 不重建、原值保持（实时数据源抖动不应炸 UI）。</p>
     *
     * @param deviceId 设备 id（{@link DeviceSpec} 构造第一参）
     * @param metricLabel 指标标签（{@link DeviceSpec#metric} 第一参）
     * @param value 新值
     */
    public void updateMetric(final String deviceId, final String metricLabel, final double value) {
        if (deviceId == null || metricLabel == null) return;
        runOnEdt(new Runnable() { public void run() {
            DeviceCard card = byId.get(deviceId);
            if (card == null) return;                       // 未知设备：静默忽略
            card.updateMetric(metricLabel, value);
        }});
    }

    /**
     * 状态单点更新：状态点/徽标色与文字就地重绘（<b>不重建卡</b>），
     * {@link #getFaultCount()} 实时增减。
     *
     * <p><b>线程</b>：任意线程可调——非 EDT 调用自动 marshal 到 EDT 执行（EDT 上同步执行）。</p>
     *
     * <p><b>静默忽略</b>：deviceId 为 null 或未知设备——不抛、状态保持。</p>
     *
     * @param deviceId 设备 id
     * @param s 新状态（非 null）
     * @throws IllegalArgumentException s 为 null
     */
    public void setStatus(final String deviceId, final DeviceStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        if (deviceId == null) return;
        runOnEdt(new Runnable() { public void run() {
            DeviceCard card = byId.get(deviceId);
            if (card == null) return;                       // 未知设备：静默忽略
            if (card.status == s) return;
            if (card.status == DeviceStatus.FAULT) faultCount--;
            if (s == DeviceStatus.FAULT) faultCount++;
            card.setStatus(s);
        }});
    }

    /** EDT 单线程落点：EDT 上同步执行，否则 invokeLater marshal（Swing 状态写回纪律）。 */
    private static void runOnEdt(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    /**
     * 整卡点击回调（view 级，所有卡生效；null 清除）。
     * 存在时各卡手型光标可供性，清除后回默认光标。
     *
     * @param cb 回调（参数 = 被点设备 id）
     */
    public void setOnDeviceClick(Consumer<String> cb) {
        this.onDeviceClick = cb;
        applyClickCursor();
    }

    /** FAULT 设备实时计数（顶部汇总徽标用；rebuild 重算 + setStatus 增减）。 */
    public int getFaultCount() { return faultCount; }   // EDT 读取（最终一致口径——批二十一复审申报）

    // ==================== 装配与布局（AstKpiBoard 同构，独立实现） ====================

    /** 按装配序的规格快照。 */
    private final List<DeviceSpec> specs = new ArrayList<DeviceSpec>();

    private void specsAdd(DeviceSpec s) { specs.add(s); }

    private void specsClear() { specs.clear(); }

    private void specsAddAll(List<DeviceSpec> list) { specs.addAll(list); }

    /** trend 引用的指标必须已声明（metric 链提供），否则装配期 IAE 附标签。 */
    private static void validateSpec(DeviceSpec spec) {
        if (spec.trend == null || spec.trend.length == 0) return;
        for (DeviceSpec.Metric m : spec.metrics) {
            if (m.label.equals(spec.trendMetric)) return;
        }
        throw new IllegalArgumentException("trend 引用未声明指标: " + spec.trendMetric);
    }

    /** 清旧卡 → 逐规格装配 → 等高统一 → 空态/栅格可见性切换 → 故障计数重算。 */
    private void rebuild() {
        grid.removeAll();
        cards.clear();
        byId.clear();
        faultCount = 0;
        for (DeviceSpec spec : specs) {
            DeviceCard card = new DeviceCard(spec);
            cards.add(card);
            byId.put(spec.id, card);
            grid.add(card);
            if (card.status == DeviceStatus.FAULT) faultCount++;
        }
        unifyHeights();
        boolean hasCards = !cards.isEmpty();
        grid.setVisible(hasCards);
        empty.setVisible(!hasCards);
        applyClickCursor();
        revalidate();
        repaint();
    }

    /** 按当前 onDeviceClick 统一刷新各卡光标（监听器常驻，仅光标可供性随回调切换）。 */
    private void applyClickCursor() {
        Cursor want = onDeviceClick != null
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null;
        for (DeviceCard c : cards) c.setCursor(want);
    }

    /** 整卡点击派发（DeviceCard 常驻监听回调；回调清除时不派发）。 */
    private void fireDeviceClick(String id) {
        Consumer<String> cb = onDeviceClick;
        if (cb != null) cb.accept(id);
    }

    /** 全墙统一高：各行自然 preferred 高取 max 写入各卡（AstGrid 布局取 preferred 高，等高落位）。 */
    private void unifyHeights() {
        int max = 0;
        for (DeviceCard c : cards) max = Math.max(max, c.naturalPrefHeight());
        for (DeviceCard c : cards) c.setUniformHeight(max);
    }

    /** 主题切换：字体/间距变化改变自然高，等高需随主题重算。 */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        unifyHeights();
        revalidate(); repaint();   // 批二十一复审
    }

    /** 手动布局：可见子件（栅格或空态）铺满本件；栅格内卡片随 AstGrid 落位后再摆卡内内容。 */
    @Override
    public void doLayout() {
        super.doLayout();
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (grid.isVisible()) {
            grid.setBounds(0, 0, w, h);
            grid.doLayout();
            for (DeviceCard c : cards) c.doLayout();   // null-layout 卡的手动内容落位
        }
        if (empty.isVisible()) {
            empty.setBounds(0, 0, w, h);
            empty.doLayout();
        }
    }

    /** 首选尺寸 = 可见子件首选（栅格路径已含等高卡；空态路径 = Empty 首选）。 */
    @Override
    public Dimension getPreferredSize() {
        return cards.isEmpty() ? empty.getPreferredSize() : grid.getPreferredSize();
    }

    /**
     * 最小尺寸 = 首选尺寸：设备墙内容（等高卡栅格或空态）不可压缩，小于自然尺寸时由外层布局兜底。
     *
     * @return 与 {@link #getPreferredSize()} 相同
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    // ==================== 状态名 / 状态墨色（token 系 AA 派生） ====================

    /** 状态名（i18n）：四态各有键；null = 未设状态（devicemonitor.status.unset）。 */
    static String statusName(DeviceStatus s) {
        return AstMessages.get(s == DeviceStatus.RUNNING ? "devicemonitor.status.running"
                : s == DeviceStatus.IDLE ? "devicemonitor.status.idle"
                : s == DeviceStatus.FAULT ? "devicemonitor.status.fault"
                : s == DeviceStatus.OFFLINE ? "devicemonitor.status.offline"
                : "devicemonitor.status.unset");
    }

    /**
     * 状态墨色：token 系（RUNNING=success / IDLE=info / FAULT=danger /
     * OFFLINE 与未设=textSecondary）经 {@code ensureContrastMemo} 对卡底
     * overlaySurface 派生至 AA 4.5:1（圆点与状态文字同墨色，圆点同时满足非文字 3:1）。
     */
    static Color statusInk(DeviceStatus s) {
        Theme t = ThemeManager.getCurrent();
        Color token = s == DeviceStatus.RUNNING ? t.getSuccess()
                : s == DeviceStatus.IDLE ? t.getInfo()
                : s == DeviceStatus.FAULT ? t.getDanger()
                : t.getTextSecondary();
        return ElementTheme.ensureContrastMemo(token, t.getOverlaySurface(), 4.5f);
    }

    /** 指标行标签墨色：textSecondary 对卡底达标即原值，否则回退 textRegular（AstStatistic.labelTextColor 同策略，基准换 overlaySurface）。 */
    static Color metricLabelInk(Theme t) {
        Color secondary = t.getTextSecondary();
        return ElementTheme.contrastRatio(secondary, t.getOverlaySurface()) >= 4.5f
                ? secondary : t.getTextRegular();
    }

    // ==================== 设备规格（链式） ====================

    /**
     * 设备卡规格：id（实时通道寻址键，墙内唯一）+ name + 链式 metric（可多次）/
     * status / trend（对某指标）。规格在 {@link #addDevice}/{@link #setDevices}
     * 装配时快照读取，装配后改规格不回灌既有卡。
     */
    public static final class DeviceSpec {
        final String id;
        final String name;
        final List<Metric> metrics = new ArrayList<Metric>();
        DeviceStatus status;
        String trendMetric;
        double[] trend;

        /**
         * 创建设备规格。
         *
         * @param id 设备 id（非 null/非空；墙内唯一，重复装配 IAE）
         * @param name 设备名（非 null；卡头显示）
         * @throws IllegalArgumentException id 为 null/空串，或 name 为 null
         */
        public DeviceSpec(String id, String name) {
            if (id == null || id.isEmpty()) {
                throw new IllegalArgumentException("id must not be null or empty");
            }
            if (name == null) throw new IllegalArgumentException("name must not be null");
            this.id = id;
            this.name = name;
        }

        /**
         * 追加一项指标（可多次，声明序即卡内行序）。
         *
         * @param label 指标标签（非 null/非空；卡内唯一——updateMetric 寻址键）
         * @param value 初值
         * @param unit 单位后缀（null = 无单位）
         * @return this（链式）
         * @throws IllegalArgumentException label 为 null/空串或重复（附标签）
         */
        public DeviceSpec metric(String label, double value, String unit) {
            if (label == null || label.isEmpty()) {
                throw new IllegalArgumentException("metric label must not be null or empty");
            }
            for (Metric m : metrics) {
                if (m.label.equals(label)) {
                    throw new IllegalArgumentException("指标标签重复: " + label);
                }
            }
            metrics.add(new Metric(label, value, unit));
            return this;
        }

        /**
         * 设置状态（四态；不设 = 未设状态，显示「未知」、OFFLINE 色向）。
         *
         * @param s 状态（非 null）
         * @return this（链式）
         * @throws IllegalArgumentException s 为 null
         */
        public DeviceSpec status(DeviceStatus s) {
            if (s == null) throw new IllegalArgumentException("status must not be null");
            this.status = s;
            return this;
        }

        /**
         * 指标迷你趋势（sparkline）：对某已声明指标（装配期校验，未声明 IAE 附标签）。
         * 单指标卡挂为 Statistic 底部迷你图，多指标卡全宽铺底；updateMetric 命中该
         * 指标时尾追。
         *
         * @param metricLabel 趋势所属指标标签（非 null/非空）
         * @param points 序列点（null/空数组 = 清除趋势）
         * @return this（链式）
         * @throws IllegalArgumentException metricLabel 为 null/空串
         */
        public DeviceSpec trend(String metricLabel, double... points) {
            if (metricLabel == null || metricLabel.isEmpty()) {
                throw new IllegalArgumentException("trend metricLabel must not be null or empty");
            }
            this.trendMetric = metricLabel;
            this.trend = points == null || points.length == 0 ? null : points.clone();
            return this;
        }

        /** 指标项（label 寻址键 + 可变值：updateMetric 单点改值）。 */
        static final class Metric {
            final String label;
            double value;
            final String unit;

            Metric(String label, double value, String unit) {
                this.label = label;
                this.value = value;
                this.unit = unit;
            }
        }
    }

    // ==================== 设备卡（等高无头卡） ====================

    /** 状态圆点直径（px）。 */
    private static final int DOT = 8;

    /**
     * 设备卡：无头 AstCard + 卡头（状态徽标 + 设备名）+ 单指标 Statistic /
     * 多指标自绘行 + 可选 TrendArea。等高机制同 AstKpiBoard 的 KpiCard
     * （preferred 高取「自然高与全墙统一高」较大者）。
     */
    private final class DeviceCard extends AstCard {
        final String id;
        final String name;
        DeviceStatus status;                 // null = 未设
        final StatusHeader header;
        final AstStatistic statistic;        // 单指标卡（多指标卡为 null）
        final MetricRows rows;               // 多指标卡（单指标卡为 null）
        final TrendArea trendArea;           // 多指标卡 trend 容器（无则为 null）
        AstSparkline trend;                  // 两模式共用的趋势序列引用（无则 null）
        final String trendMetric;
        private int uniformH;

        DeviceCard(DeviceSpec spec) {
            super("", true, Shadow.NEVER);
            this.id = spec.id;
            this.name = spec.name;
            this.status = spec.status;
            this.trendMetric = spec.trendMetric;
            this.header = new StatusHeader(name, status);
            if (spec.metrics.size() == 1) {
                // 单指标卡：内嵌 Statistic（400ms 滚动 + 可选 sparkline）
                DeviceSpec.Metric m = spec.metrics.get(0);
                AstStatistic st = new AstStatistic(m.label, 0d);
                st.setValue(m.value);                    // 0→目标起步滚动；禁动画立即落终值
                if (m.unit != null) st.setFormat(new UnitFormat(m.unit));
                st.setAlignmentX(LEFT_ALIGNMENT);
                this.statistic = st;
                this.rows = null;
                this.trendArea = null;
                if (spec.trend != null) {
                    this.trend = new AstSparkline(spec.trend.clone());
                    st.attachSparkline(this.trend);
                }
                setContent(header, st);
            } else {
                // 多指标卡（含 0 指标状态卡）：自绘紧凑指标行 + 可选 TrendArea 直用 sparkline
                this.statistic = null;
                this.rows = new MetricRows(spec.metrics);
                if (spec.trend != null) {
                    this.trend = new AstSparkline(spec.trend.clone());
                    this.trendArea = new TrendArea(this.trend);
                    setContent(header, rows, trendArea);
                } else {
                    this.trendArea = null;
                    setContent(header, rows);
                }
            }
            // 整卡点击监听常驻（派发与否由 view 级回调决定）
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    fireDeviceClick(id);
                }
            });
        }

        /** 单点更新（view.updateMetric 委托；未知标签静默）。 */
        void updateMetric(String label, double value) {
            if (statistic != null) {
                if (statistic.getLabel().equals(label)) statistic.setValue(value);
            } else if (rows != null) {
                rows.update(label, value);
            }
            if (trend != null && label.equals(trendMetric)) appendTrend(value);
        }

        /** trend 尾追：滑窗 MAX_TREND_POINTS（超限丢最旧）。 */
        private void appendTrend(double v) {
            double[] cur = trend.getValues();
            int len = Math.min(cur.length + 1, MAX_TREND_POINTS);
            double[] next = new double[len];
            int src = cur.length + 1 - len;               // 丢最旧
            System.arraycopy(cur, src, next, 0, len - 1);
            next[len - 1] = v;
            trend.setValues(next);
        }

        /** 状态单点更新：仅卡头重绘（不重建卡）。 */
        void setStatus(DeviceStatus s) {
            this.status = s;
            header.setStatus(s);
        }

        /** 内容堆叠容器（多参 setContent 的 BoxLayout 面板）随卡手动布局：
         *  AstCard.doLayout 只摆到 content 一层，堆叠内部需递归（null-layout 手动
         *  布局路径下无 validate 链，板 doLayout 逐层驱动）。 */
        @Override
        public void doLayout() {
            super.doLayout();
            JComponent content = getContentContainer();
            if (content != null) content.doLayout();
        }

        /** 自然首选高（未放大，等高统一的基准）。 */
        int naturalPrefHeight() { return super.getPreferredSize().height; }

        /** 写入全墙统一高（仅放大不缩小）。 */
        void setUniformHeight(int h) { this.uniformH = h; }

        /**
         * 首选尺寸：自然首选与全墙统一高取大者（仅放大不缩小；AstGrid 按 preferred 高落位，
         * 行内/跨行等高由此达成，宽保持自然）。
         *
         * @return 可能已抬高至 uniformH 的首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (uniformH > 0 && d.height < uniformH) d.height = uniformH;
            return d;
        }
    }

    // ==================== 卡头：状态徽标 + 设备名（自绘） ====================

    /**
     * 卡头行：设备名（fontLarge BOLD、textPrimary）居左 + 状态组（token 色圆点 +
     * 状态文字，AA 派生墨色）居右。对比度断言入绘制路径（-ea 下每次绘制校验）。
     */
    private static final class StatusHeader extends AstDisplayComponent {
        private final String name;
        private DeviceStatus status;         // null = 未设

        StatusHeader(String name, DeviceStatus status) {
            this.name = name;
            this.status = status;
            setAlignmentX(LEFT_ALIGNMENT);
        }

        /** 状态单点更新（不重建卡）：文字/色随状态重解析。 */
        void setStatus(DeviceStatus s) {
            this.status = s;
            revalidate();
            repaint();
        }

        /** 私有装配件：不独立自检（View 级 selfCheck 覆盖像素/对比度断言）。 */
        @Override
        protected void selfCheck() { }

        private Font nameFont(Theme t) {
            return t.getFontLarge().deriveFont(Font.BOLD);
        }

        /**
         * 首选尺寸：设备名宽（fontLarge BOLD 度量）+ MD 间隙 + 状态圆点 + XS 间隙 +
         * 状态文字宽（fontSmall 度量）；高取两字体行高的较大者。
         *
         * @return 卡头行首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            Theme t = ThemeManager.getCurrent();
            FontMetrics nf = getFontMetrics(nameFont(t));
            FontMetrics sf = getFontMetrics(t.getFontSmall());
            String text = statusName(status);
            int w = nf.stringWidth(name) + t.getSpaceMd() + DOT + t.getSpaceXs()
                    + sf.stringWidth(text);
            return new Dimension(w, Math.max(nf.getHeight(), sf.getHeight()));
        }

        /**
         * 最小 = 首选（自绘单行不可压缩）。
         *
         * @return getPreferredSize()
         */
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        /** 纵向钉高、横向可铺满（BoxLayout Y 轴栈内全宽对齐）。 */
        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        /**
         * 自绘卡头：左设备名（fontLarge BOLD、textPrimary）+ 右状态组（token 系 AA 派生墨色
         * 的圆点与状态文字，色向见 {@code statusInk}）；-ea 下对卡底 overlaySurface 逐项断言对比度。
         *
         * @param g 目标画笔
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g2 = createGraphics(g);
            try {
                Theme t = ThemeManager.getCurrent();
                Color bg = t.getOverlaySurface();          // 卡底
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                // 设备名：textPrimary（AA 断言）
                Color nameC = t.getTextPrimary();
                assertContrast(nameC, bg, "devicemonitor.设备名", 4.5f);
                Font nfont = nameFont(t);
                g2.setFont(nfont);
                g2.setColor(nameC);
                FontMetrics nf = g2.getFontMetrics(nfont);
                g2.drawString(name, 0, (h - nf.getHeight()) / 2 + nf.getAscent());
                // 状态组：圆点 + 状态文字（token 系 AA 派生墨色）
                Color ink = statusInk(status);
                assertContrast(ink, bg, "devicemonitor.状态徽标", 4.5f);
                Font sfont = t.getFontSmall();
                g2.setFont(sfont);
                FontMetrics sf = g2.getFontMetrics(sfont);
                String text = statusName(status);
                int startX = w - (DOT + t.getSpaceXs() + sf.stringWidth(text));
                int cy = h / 2;
                g2.setColor(ink);
                g2.fillOval(startX, cy - DOT / 2, DOT, DOT);
                g2.drawString(text, startX + DOT + t.getSpaceXs(),
                        (h - sf.getHeight()) / 2 + sf.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 多指标自绘行（紧凑，无滚动——见类 javadoc 裁定） ====================

    /**
     * 指标行堆（多指标卡）：每行 label 左（AA 解析墨色）+ value/unit 右
     * （value fontSmall BOLD textPrimary + unit 常规 textRegular），行距 SM。
     * 值更新直接落值重绘（无滚动）。对比度断言入绘制路径。
     */
    private static final class MetricRows extends AstDisplayComponent {
        private final Map<String, DeviceSpec.Metric> rows =
                new LinkedHashMap<String, DeviceSpec.Metric>();
        private final NumberFormat number = NumberFormat.getNumberInstance(Locale.CHINA);

        MetricRows(List<DeviceSpec.Metric> metrics) {
            for (DeviceSpec.Metric m : metrics) rows.put(m.label, m);
            setAlignmentX(LEFT_ALIGNMENT);
        }

        /** 单点改值（未知标签静默）。 */
        void update(String label, double value) {
            DeviceSpec.Metric m = rows.get(label);
            if (m == null) return;
            m.value = value;
            repaint();
        }

        /** 自检辅助：当前值（未知标签 NaN）。 */
        double getValue(String label) {
            DeviceSpec.Metric m = rows.get(label);
            return m == null ? Double.NaN : m.value;
        }

        /** 自检辅助：行数。 */
        int rowCount() { return rows.size(); }

        /**
         * 私有装配件：不独立自检（View 级 selfCheck 覆盖改值/行数断言）。
         */
        @Override
        protected void selfCheck() { }

        /**
         * 首选尺寸：逐行取 label + MD 间隙 + value + unit（含 XS 间隙）的最宽行；
         * 高 = 行数 × fontSmall 行高 + 行间 SM。
         *
         * @return 指标行堆首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            Theme t = ThemeManager.getCurrent();
            FontMetrics fm = getFontMetrics(t.getFontSmall());
            int w = 0;
            for (DeviceSpec.Metric m : rows.values()) {
                int rowW = fm.stringWidth(m.label) + t.getSpaceMd()
                        + fm.stringWidth(valueText(m)) + unitWidth(m, fm, t);
                w = Math.max(w, rowW);
            }
            int n = rows.size();
            int h = n == 0 ? 0 : n * fm.getHeight() + (n - 1) * t.getSpaceSm();
            return new Dimension(w, h);
        }

        /**
         * 最小 = 首选（自绘行堆不可压缩）。
         *
         * @return getPreferredSize()
         */
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        /**
         * 横向可铺满、纵向钉高（BoxLayout Y 轴栈内全宽对齐）。
         *
         * @return 宽无限、高锁定首选高的尺寸
         */
        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        private String valueText(DeviceSpec.Metric m) {
            return number.format(m.value);
        }

        private int unitWidth(DeviceSpec.Metric m, FontMetrics fm, Theme t) {
            return m.unit == null ? 0 : t.getSpaceXs() + fm.stringWidth(m.unit);
        }

        /**
         * 自绘指标行堆：label 左（AA 解析墨色）、value 右（fontSmall BOLD textPrimary）+
         * unit 后缀（textRegular），右对齐、行距 SM；-ea 下逐行断言三项墨色对卡底的对比度。
         *
         * @param g 目标画笔
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0 || rows.isEmpty()) return;
            Graphics2D g2 = createGraphics(g);
            try {
                Theme t = ThemeManager.getCurrent();
                Color bg = t.getOverlaySurface();
                Font plain = t.getFontSmall();
                Font bold = plain.deriveFont(Font.BOLD);
                FontMetrics fm = g2.getFontMetrics(plain);
                FontMetrics fb = g2.getFontMetrics(bold);
                Color labelC = metricLabelInk(t);
                Color valueC = t.getTextPrimary();
                Color unitC = t.getTextRegular();
                assertContrast(labelC, bg, "devicemonitor.指标label", 4.5f);
                assertContrast(valueC, bg, "devicemonitor.指标值", 4.5f);
                assertContrast(unitC, bg, "devicemonitor.指标单位", 4.5f);
                int y = 0;
                for (DeviceSpec.Metric m : rows.values()) {
                    String vs = valueText(m);
                    int uw = unitWidth(m, fm, t);
                    // label 左
                    g2.setFont(plain);
                    g2.setColor(labelC);
                    g2.drawString(m.label, 0, y + fm.getAscent());
                    // value/unit 右对齐
                    g2.setFont(bold);
                    g2.setColor(valueC);
                    int vx = w - uw - fb.stringWidth(vs);
                    g2.drawString(vs, vx, y + fm.getAscent());
                    if (m.unit != null) {
                        g2.setFont(plain);
                        g2.setColor(unitC);
                        g2.drawString(m.unit, vx + fb.stringWidth(vs), y + fm.getAscent());
                    }
                    y += fm.getHeight() + t.getSpaceSm();
                }
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== trend 容器（AstSparkline 直用，全宽铺底） ====================

    /** trend 区高（px，AstStatistic 内嵌 sparkline 同款 40px 档）。 */
    private static final int SPARK_H = 40;
    /** trend 区最小展示宽（过窄迷你图无意义，AstStatistic 同口径 160）。 */
    private static final int SPARK_MIN_W = 160;

    /**
     * 多指标卡趋势区：持一颗 {@link AstSparkline} 全宽铺底手绘转发
     * （AstStatistic 内嵌 sparkline 同款机制——值 tween 动画由 AstSparkline
     * 既有 400ms 通道承担，本类只负责定位）。
     */
    private static final class TrendArea extends AstDisplayComponent {
        private final AstSparkline spark;

        TrendArea(AstSparkline spark) {
            this.spark = spark;
            setAlignmentX(LEFT_ALIGNMENT);
        }

        /**
         * 私有装配件：不独立自检（View 级 selfCheck 覆盖挂载与几何断言）。
         */
        @Override
        protected void selfCheck() { }

        /**
         * 首选：宽 = max(SPARK_MIN_W, sparkline 首选宽)（过窄迷你图无意义），高 = SPARK_H（40px 档）。
         *
         * @return 趋势区首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(SPARK_MIN_W, spark.getPreferredSize().width), SPARK_H);
        }

        /**
         * 最小 = 首选（铺底转发区不可压缩）。
         *
         * @return getPreferredSize()
         */
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        /**
         * 横向可铺满、纵向钉高（与卡内其他自绘件同口径）。
         *
         * @return 宽无限、高锁定首选高的尺寸
         */
        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        /**
         * 全宽铺底转发：把内嵌 {@code AstSparkline} 尺寸设为本区大小后，以裁剪画笔直调其
         * {@code paint}（值 tween 动画由 AstSparkline 既有 400ms 通道承担，本类只负责定位）。
         *
         * @param g 目标画笔
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            spark.setSize(w, h);
            Graphics2D sg = (Graphics2D) g.create(0, 0, w, h);
            try { spark.paint(sg); } finally { sg.dispose(); }
        }
    }

    // ==================== Format 适配（unit 后缀） ====================

    /** 单位后缀 Format：数字（库默认 CHINA 千分位）+ 空格 + 单位（AstKpiBoard 同款）。 */
    private static final class UnitFormat extends Format {
        private final String unit;
        private final NumberFormat number = NumberFormat.getNumberInstance(Locale.CHINA);

        UnitFormat(String unit) { this.unit = unit; }

        /**
         * 单位后缀格式化：数字按 CHINA 千分位格式化后追加空格 + 单位（AstKpiBoard 同款）。
         *
         * @param obj 待格式化的数值对象
         * @param toAppendTo 追加目标缓冲
         * @param pos 字段位置（未使用）
         * @return toAppendTo（追加结果后返回）
         */
        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            toAppendTo.append(number.format(obj)).append(' ').append(unit);
            return toAppendTo;
        }

        /**
         * 解析委托数字部分（单位后缀不参与回读——展示型 Format 口径）。
         *
         * @param source 源字符串
         * @param status 解析位置游标
         * @return 数字值（Number）
         */
        @Override
        public Object parseObject(String source, ParsePosition status) {
            return number.parseObject(source, status);
        }
    }

    // ==================== 自检 ====================

    /** 自检入口：列 clamp IAE/装配计数与栅格几何、状态四色向像素探针 + AA（light/dark）、
     *  updateMetric 单点更新（滚动落值/未知静默/trend 尾追与滑窗）、setStatus 色向切换
     *  与故障计数、trend 挂载、点击回调 deviceId、setDevices 整组替换、空态与 i18n。 */
    public static void main(String[] args) {
        new AstDeviceMonitorView(2).selfCheck();
    }

    /**
     * 自检：EDT 上跑 {@code runSelfCheck}（几何/像素探针/AA/i18n 等），异常聚拢为
     * RuntimeException 抛出；随后在调用线程跑 P2 EDT 纪律子检
     * （updateMetric/setStatus 非 EDT 调用必须 marshal 到 EDT）。
     */
    @Override
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] == null) {
                // P2 EDT 纪律子检跑在自检调用线程（非 EDT——invokeAndWait 已返回，
                // 与既有「selfCheck 不得在 EDT 调用」前提一致）
                try { runEdtDisciplineCheck(); } catch (Throwable t) { err[0] = t; }
            }
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstDeviceMonitorView self-check OK");
    }

    /**
     * P2 EDT 纪律：updateMetric/setStatus 任意线程可调——非 EDT 调用必须 marshal 到 EDT。
     * 钉住 EDT（invokeLater + CountDownLatch）后从非 EDT 直调两入口：值不得提前落地
     * （RED：旧实现直接改字段立即生效），放行排空后生效（FIFO：marshal 排在钉柱之后，
     * 校验 invokeAndWait 又排在其后——确定性无竞态）。
     */
    private void runEdtDisciplineCheck() throws Exception {
        final AstDeviceMonitorView view = new AstDeviceMonitorView(1);
        view.addDevice(new DeviceSpec("EDT-1", "线程纪律机")
                .status(DeviceStatus.RUNNING).metric("a", 1, "").metric("b", 2, ""));
        final DeviceCard card = view.cards.get(0);
        final CountDownLatch edtPinned = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        SwingUtilities.invokeLater(new Runnable() { public void run() {
            edtPinned.countDown();
            try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { }
        }});
        assert edtPinned.await(5, TimeUnit.SECONDS) : "EDT 钉柱应就位";
        view.updateMetric("EDT-1", "a", 42);                // 非 EDT 调用：只许排队
        view.setStatus("EDT-1", DeviceStatus.FAULT);
        assert card.rows.getValue("a") != 42d
                : "P2：非 EDT updateMetric 不得立即落地（须 marshal 到 EDT）";
        assert card.status != DeviceStatus.FAULT
                : "P2：非 EDT setStatus 不得立即落地（须 marshal 到 EDT）";
        assert view.getFaultCount() == 0 : "P2：非 EDT setStatus 不得立即改故障计数";
        release.countDown();
        final Throwable[] err = {null};
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                assert card.rows.getValue("a") == 42d : "P2：marshal 排空后 updateMetric 应生效";
                assert card.status == DeviceStatus.FAULT : "P2：marshal 排空后 setStatus 应生效";
                assert view.getFaultCount() == 1 : "P2：marshal 排空后故障计数应为 1";
            } catch (Throwable t) { err[0] = t; }
        }});
        if (err[0] != null) throw new RuntimeException(err[0]);
    }

    private void runSelfCheck() {
        // ---- ⑴ 列数 clamp：0/7 抛 IAE 附值，1/6 合法；spec 守卫 ----
        boolean threw = false;
        try { new AstDeviceMonitorView(0); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("0");
        }
        assert threw : "columns=0 应 IAE 附值";
        threw = false;
        try { new AstDeviceMonitorView(7); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("7");
        }
        assert threw : "columns=7 应 IAE 附值";
        new AstDeviceMonitorView(1);
        new AstDeviceMonitorView(MAX_COLUMNS);
        try { new AstDeviceMonitorView(2).addDevice(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addDevice(null) 应 IAE"; threw = false;
        try { new AstDeviceMonitorView(2).setDevices(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDevices(null) 应 IAE"; threw = false;
        try { new AstDeviceMonitorView(2).setDevices(java.util.Arrays.asList(
                new DeviceSpec("a", "甲"), null)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDevices 含 null 元素应 IAE"; threw = false;
        try { new DeviceSpec(null, "无 id"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "DeviceSpec(null,..) 应 IAE"; threw = false;
        try { new DeviceSpec("", "空 id"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "DeviceSpec('',..) 应 IAE"; threw = false;
        try { new DeviceSpec("id", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "DeviceSpec(id,null) 应 IAE"; threw = false;
        try { new DeviceSpec("a", "甲").metric(null, 1, ""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "metric(null,..) 应 IAE"; threw = false;
        try { new DeviceSpec("a", "甲").metric("x", 1, "").metric("x", 2, ""); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复指标标签应 IAE"; threw = false;
        try { new DeviceSpec("a", "甲").status(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "status(null) 应 IAE"; threw = false;
        try { new DeviceSpec("a", "甲").trend(null, 1, 2); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "trend(null,..) 应 IAE"; threw = false;
        // 重复 id：addDevice 与 setDevices 内部两种形态
        AstDeviceMonitorView dup = new AstDeviceMonitorView(2);
        dup.addDevice(new DeviceSpec("D1", "一号机"));
        try { dup.addDevice(new DeviceSpec("D1", "重复机")); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("D1");
        }
        assert threw : "addDevice 重复 id 应 IAE 附 id"; threw = false;
        try { new AstDeviceMonitorView(2).setDevices(java.util.Arrays.asList(
                new DeviceSpec("D1", "甲"), new DeviceSpec("D1", "乙"))); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDevices 内部重复 id 应 IAE"; threw = false;
        try { new AstDeviceMonitorView(2).addDevice(
                new DeviceSpec("a", "甲").trend("鬼指标", 1, 2)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "trend 引用未声明指标应 IAE"; threw = false;

        // ---- ⑵ 装配计数：单指标卡（Statistic+sparkline）/ 多指标卡（自绘行+TrendArea） ----
        final AstDeviceMonitorView wall = new AstDeviceMonitorView(2);
        wall.addDevice(new DeviceSpec("CNC-01", "CNC 一号机")
                        .status(DeviceStatus.RUNNING)
                        .metric("主轴负载", 62, "%")
                        .trend("主轴负载", 55, 58, 60, 62))
               .addDevice(new DeviceSpec("OVEN-02", "热处理炉")
                        .status(DeviceStatus.FAULT)
                        .metric("炉温", 812, "℃").metric("氧含量", 3.2, "%")
                        .trend("炉温", 790, 800, 812))
               .addDevice(new DeviceSpec("AGV-03", "AGV 三号"));   // 0 指标状态卡
        assert wall.getDeviceCount() == 3 : "应装配 3 张卡, got " + wall.getDeviceCount();
        assert countInstances(wall, AstCard.class) == 3
                : "树内应 3 张 AstCard, got " + countInstances(wall, AstCard.class);
        assert countInstances(wall, AstStatistic.class) == 1 : "仅单指标卡内嵌 1 颗 Statistic";
        assert countInstances(wall, AstEmpty.class) == 1 : "空态组件常驻（隐藏）";
        assert wall.grid.isVisible() && !wall.empty.isVisible() : "有卡时栅格可见/空态隐藏";
        DeviceCard c0 = wall.cards.get(0), c1 = wall.cards.get(1), c2 = wall.cards.get(2);
        // 单指标卡：Statistic 承载指标 + sparkline 经 attachSparkline（不入树，计数走 hasSparkline）
        assert c0.statistic != null && c0.rows == null : "单指标卡应内嵌 Statistic";
        assert c0.statistic.getLabel().equals("主轴负载") : "Statistic 标签应为指标标签";
        assert c0.statistic.hasSparkline() : "单指标卡 trend 应挂载 sparkline";
        assert c0.trendArea == null : "单指标卡无 TrendArea";
        assert c0.statistic.getFormat().format(62d).equals("62 %") : "unit 应拼后缀, got "
                + c0.statistic.getFormat().format(62d);
        // 多指标卡：自绘行 + TrendArea 直用 AstSparkline（不入树，引用断言）
        assert c1.statistic == null && c1.rows != null && c1.rows.rowCount() == 2
                : "多指标卡应自绘 2 行指标";
        assert c1.trend != null && c1.trendArea != null : "多指标卡 trend 应直用 AstSparkline";
        assert countInstances(wall, TrendArea.class) == 1 : "仅多指标 trend 卡有 TrendArea";
        // 0 指标状态卡：仅卡头
        assert c2.statistic == null && c2.rows != null && c2.rows.rowCount() == 0
                : "0 指标卡应为空行堆";
        assert c2.trend == null : "无 trend 卡不应有序列引用";

        // ---- ⑶ 栅格列几何与等高（AstKpiBoard 同构） ----
        AstDeviceMonitorView geo = new AstDeviceMonitorView(2);
        geo.addDevice(new DeviceSpec("T1", "高卡").metric("a", 1, "").metric("b", 2, "")
                        .trend("a", 1, 2, 3))
           .addDevice(new DeviceSpec("T2", "矮卡"));   // 0 指标状态卡（仅卡头，自然高最低）
        geo.setSize(500, 400);
        geo.doLayout();
        DeviceCard g0 = geo.cards.get(0), g1 = geo.cards.get(1);
        int md = ThemeManager.getCurrent().getSpaceMd();
        int expectCol = (500 - md) / 2;
        assert Math.abs(g0.getWidth() - expectCol) <= 1
                : "首列宽应=" + expectCol + "±1, got " + g0.getWidth();
        assert Math.abs(g1.getWidth() - expectCol) <= 1 : "次列宽应与首列等宽±1";
        assert Math.abs(g1.getX() - (g0.getX() + g0.getWidth() + md)) <= 1
                : "列距应为 md=" + md;
        assert g0.getY() == g1.getY() : "同行卡应顶对齐";
        int naturalMax = Math.max(g0.naturalPrefHeight(), g1.naturalPrefHeight());
        assert g0.naturalPrefHeight() > g1.naturalPrefHeight() : "前置：trend 卡自然高应更高";
        assert g0.getHeight() == naturalMax && g1.getHeight() == naturalMax
                : "卡片应等高=行内 max preferred(" + naturalMax + "), got "
                        + g0.getHeight() + "/" + g1.getHeight();
        geo.addDevice(new DeviceSpec("T3", "三卡").metric("d", 4, ""));
        geo.setSize(500, 400);
        geo.doLayout();
        assert geo.cards.get(2).getY() > geo.cards.get(0).getY() : "第三卡应换行";

        // ---- ⑷ 状态四色向：像素探针（AA 派生色）+ 对比度（light/dark）+ 故障计数 ----
        AstDeviceMonitorView sb = new AstDeviceMonitorView(3);
        sb.addDevice(new DeviceSpec("S1", "运行机").status(DeviceStatus.RUNNING).metric("a", 1, ""))
          .addDevice(new DeviceSpec("S2", "待机机").status(DeviceStatus.IDLE).metric("a", 1, ""))
          .addDevice(new DeviceSpec("S3", "故障机").status(DeviceStatus.FAULT).metric("a", 1, ""))
          .addDevice(new DeviceSpec("S4", "离线机").status(DeviceStatus.OFFLINE).metric("a", 1, ""))
          .addDevice(new DeviceSpec("S5", "未设机").metric("a", 1, ""));
        assert sb.getFaultCount() == 1 : "装配期 1 台 FAULT, got " + sb.getFaultCount();
        Theme th = ThemeManager.getCurrent();
        Color runInk = statusInk(DeviceStatus.RUNNING);
        Color idleInk = statusInk(DeviceStatus.IDLE);
        Color faultInk = statusInk(DeviceStatus.FAULT);
        Color offInk = statusInk(DeviceStatus.OFFLINE);
        Color unsetInk = statusInk(null);
        assertContrast(runInk, th.getOverlaySurface(), "devicemonitor RUNNING light", 4.5f);
        assertContrast(idleInk, th.getOverlaySurface(), "devicemonitor IDLE light", 4.5f);
        assertContrast(faultInk, th.getOverlaySurface(), "devicemonitor FAULT light", 4.5f);
        assertContrast(offInk, th.getOverlaySurface(), "devicemonitor OFFLINE light", 4.5f);
        assertContrast(unsetInk, th.getOverlaySurface(), "devicemonitor 未设 light", 4.5f);
        assert offInk.equals(unsetInk) : "未设与 OFFLINE 同 textSecondary 系派生应同色";
        sb.setSize(sb.getPreferredSize().width, sb.getPreferredSize().height);
        sb.doLayout();
        BufferedImage simg = render(sb);
        assert countNear(simg, runInk) > 0 : "RUNNING 应有 success 系派生色像素";
        assert countNear(simg, idleInk) > 0 : "IDLE 应有 info 系派生色像素";
        assert countNear(simg, faultInk) > 0 : "FAULT 应有 danger 系派生色像素";
        assert countNear(simg, offInk) > 0 : "OFFLINE 应有 textSecondary 系派生色像素";
        assert countNear(simg, th.getTextPrimary()) > 0 : "设备名应有主文字色像素";
        // 单卡定向（色向互斥；IDLE/OFFLINE light 下同 token 派生同色，不做互斥断言）
        BufferedImage rimg = renderSized(sb.cards.get(0)), fimg = renderSized(sb.cards.get(2));
        assert countNear(rimg, runInk) > 0 && countNear(rimg, faultInk) == 0
                : "RUNNING 卡应仅 success 系徽标";
        assert countNear(fimg, faultInk) > 0 && countNear(fimg, runInk) == 0
                : "FAULT 卡应仅 danger 系徽标";
        // dark 主题：原值达标即原值，AA 同样成立
        String savedTheme = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-dark");
            AstDeviceMonitorView sdb = new AstDeviceMonitorView(1);
            sdb.addDevice(new DeviceSpec("SD1", "暗色故障机")
                    .status(DeviceStatus.FAULT).metric("a", 1, ""));
            Theme dth = ThemeManager.getCurrent();
            Color dInk = statusInk(DeviceStatus.FAULT);
            assertContrast(dInk, dth.getOverlaySurface(), "devicemonitor FAULT dark", 4.5f);
            sdb.setSize(sdb.getPreferredSize());
            sdb.doLayout();
            assert countNear(render(sdb), dInk) > 0 : "dark FAULT 徽标像素应出现";
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(ThemeManager.getCurrent().getName()) : "dark 分支后主题现场应恢复";

        // ---- ⑸ updateMetric：单点更新（不重建卡）/ 滚动落值 / 未知静默 / trend 尾追 ----
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // 单指标卡：走 Statistic setValue 通道（禁动画立即落终值）
            wall.updateMetric("CNC-01", "主轴负载", 6688);
            assert c0.statistic.getValue() == 6688d && c0.statistic.getDisplayed() == 6688d
                    : "单指标卡应经 setValue 落终值, got " + c0.statistic.getDisplayed();
            // 多指标卡：自绘行落值
            wall.updateMetric("OVEN-02", "炉温", 815.5);
            assert c1.rows.getValue("炉温") == 815.5 : "多指标行应落新值";
            assert c1.rows.getValue("氧含量") == 3.2 : "未命中行原值保持";
            // trend 尾追：单指标卡（挂 Statistic 的 sparkline 引用）
            double[] t0 = c0.trend.getValues();
            assert t0.length == 5 && t0[4] == 6688d
                    : "单指标卡 trend 应尾追（4→5 点末值=新值）, len=" + t0.length;
            // trend 尾追：多指标卡（TrendArea 直用引用）
            double[] t1 = c1.trend.getValues();
            assert t1.length == 4 && t1[3] == 815.5 : "多指标卡 trend 应尾追";
            // 未命中 trend 指标：序列不变
            wall.updateMetric("OVEN-02", "氧含量", 2.1);
            assert c1.trend.getValues().length == 4 : "未命中 trend 指标序列应不变";
            // 卡不重建（同一卡实例仍在树内）
            assert wall.cards.get(0) == c0 && countInstances(wall, AstCard.class) == 3
                    : "updateMetric 不应重建卡";
            // 未知设备/未知指标/null：静默（不抛、值不变）
            wall.updateMetric("ghost", "主轴负载", 1);
            wall.updateMetric("CNC-01", "不存在指标", 1);
            wall.updateMetric(null, "主轴负载", 1);
            wall.updateMetric("CNC-01", null, 1);
            assert c0.statistic.getValue() == 6688d : "未知/空指标应静默保持原值";
            // 滑窗上限：40 点后尾追丢最旧
            double[] forty = new double[MAX_TREND_POINTS];
            for (int i = 0; i < MAX_TREND_POINTS; i++) forty[i] = i;
            AstDeviceMonitorView cap = new AstDeviceMonitorView(1);
            cap.addDevice(new DeviceSpec("CAP", "滑窗机").metric("v", 1, "")
                    .trend("v", forty));
            cap.updateMetric("CAP", "v", 999);
            double[] cv = cap.cards.get(0).trend.getValues();
            assert cv.length == MAX_TREND_POINTS
                    : "尾追后应保持滑窗上限 " + MAX_TREND_POINTS + ", got " + cv.length;
            assert cv[0] == 1d : "超限应丢最旧（首点=原第二点）";
            assert cv[cv.length - 1] == 999d : "末点应为新值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑹ setStatus：色向切换（像素）+ getFaultCount 实时计数 + 未知静默 ----
        AstDeviceMonitorView st = new AstDeviceMonitorView(2);
        st.addDevice(new DeviceSpec("P1", "切换机甲").status(DeviceStatus.RUNNING).metric("a", 1, ""))
          .addDevice(new DeviceSpec("P2", "切换机乙").status(DeviceStatus.RUNNING).metric("a", 1, ""));
        assert st.getFaultCount() == 0 : "初始无故障";
        DeviceCard p1 = st.cards.get(0);
        st.setStatus("P1", DeviceStatus.FAULT);
        assert st.getFaultCount() == 1 : "切 FAULT 后应计 1, got " + st.getFaultCount();
        assert p1.status == DeviceStatus.FAULT : "卡内状态应已切换";
        BufferedImage pFault = renderSized(p1);
        assert countNear(pFault, faultInk) > 0 && countNear(pFault, runInk) == 0
                : "切 FAULT 后卡应仅 danger 系徽标（不重建卡）";
        assert countInstances(st, AstCard.class) == 2 : "setStatus 不应重建卡";
        st.setStatus("P1", DeviceStatus.FAULT);          // 同状态幂等
        assert st.getFaultCount() == 1 : "同状态重复设置应幂等";
        st.setStatus("P1", DeviceStatus.RUNNING);
        assert st.getFaultCount() == 0 : "切回 RUNNING 应减计";
        BufferedImage pRun = renderSized(p1);
        assert countNear(pRun, runInk) > 0 && countNear(pRun, faultInk) == 0
                : "切回 RUNNING 后卡应仅 success 系徽标";
        // 状态名同步（卡头文字随状态切换）
        assert statusName(DeviceStatus.FAULT).equals("故障") : "状态名应走 i18n zh";
        try { st.setStatus("P1", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setStatus(null 状态) 应 IAE"; threw = false;
        st.setStatus("ghost", DeviceStatus.FAULT);       // 未知设备：静默
        st.setStatus(null, DeviceStatus.FAULT);
        assert st.getFaultCount() == 0 : "未知设备静默不应计数";

        // ---- ⑺ trend sparkline 挂载（⑵ 已覆盖计数，此处单卡直证） ----
        assert c0.statistic.hasSparkline() : "单指标 trend 卡应经 attachSparkline 挂载";
        AstStatistic bare = new AstStatistic("裸", 1);
        assert !bare.hasSparkline() : "前置：裸 Statistic 无 sparkline";
        // 多指标卡 TrendArea 直用（引用非空即挂载，sparkline 不入组件树）
        assert c1.trend != null && c1.trend.getValues().length == 4 : "多指标 trend 序列在档";
        assert c2.trend == null : "无 trend 卡不应有序列";

        // ---- ⑻ 点击回调：整卡点击回传 deviceId + 手型光标切换 ----
        final List<String> clicked = new ArrayList<String>();
        wall.setOnDeviceClick(new Consumer<String>() {
            public void accept(String id) { clicked.add(id); }
        });
        for (DeviceCard c : wall.cards) {
            assert c.getCursor() == Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                    : "回调存在时各卡应手型光标";
        }
        wall.cards.get(0).dispatchEvent(new MouseEvent(wall.cards.get(0), MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 5, 5, 1, false));
        wall.cards.get(1).dispatchEvent(new MouseEvent(wall.cards.get(1), MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicked.size() == 2 && clicked.get(0).equals("CNC-01") && clicked.get(1).equals("OVEN-02")
                : "点击应回传各自 deviceId, got " + clicked;
        wall.setOnDeviceClick(null);
        assert wall.cards.get(0).getCursor() != Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "清回调后应回默认光标";
        wall.cards.get(0).dispatchEvent(new MouseEvent(wall.cards.get(0), MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicked.size() == 2 : "清回调后点击不应派发";
        // 后设回调：已装配卡光标同步刷新
        wall.setOnDeviceClick(new Consumer<String>() {
            public void accept(String id) { clicked.add(id); }
        });
        assert wall.cards.get(2).getCursor() == Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "后设回调应同步已有卡光标";

        // ---- ⑼ setDevices 整组替换：清旧重建 + 旧卡出树 + 故障计数重算 + 空列表回空态 ----
        AstDeviceMonitorView rb = new AstDeviceMonitorView(3);
        rb.addDevice(new DeviceSpec("R1", "甲").metric("a", 1, ""))
          .addDevice(new DeviceSpec("R2", "乙").status(DeviceStatus.FAULT).metric("a", 1, ""))
          .addDevice(new DeviceSpec("R3", "丙").metric("a", 1, ""));
        assert rb.getFaultCount() == 1 : "前置：1 台故障";
        List<DeviceCard> oldCards = new ArrayList<DeviceCard>(rb.cards);
        rb.setDevices(java.util.Arrays.asList(
                new DeviceSpec("N1", "新甲").status(DeviceStatus.FAULT).metric("a", 1, ""),
                new DeviceSpec("N2", "新乙").status(DeviceStatus.FAULT).metric("a", 1, "")));
        assert rb.getDeviceCount() == 2 : "替换后应 2 卡, got " + rb.getDeviceCount();
        assert rb.getFaultCount() == 2 : "替换后故障计数应重算为 2";
        assert countInstances(rb, AstCard.class) == 2 : "树内旧卡应清零重建";
        for (DeviceCard old : oldCards) {
            assert SwingUtilities.getWindowAncestor(old) == null && old.getParent() == null
                    : "旧卡应脱离组件树";
        }
        rb.setDevices(new ArrayList<DeviceSpec>());
        assert rb.getDeviceCount() == 0 && !rb.grid.isVisible() && rb.empty.isVisible()
                : "setDevices(空) 应回空态";
        assert rb.getFaultCount() == 0 : "清空后故障计数应为 0";

        // ---- ⑽ 空态与 i18n：devicemonitor.empty / 状态五名（zh + en） ----
        AstDeviceMonitorView eb = new AstDeviceMonitorView(2);
        assert eb.empty.isVisible() && !eb.grid.isVisible() : "0 卡时空态应占位";
        assert eb.empty.getDescription().equals(AstMessages.get("devicemonitor.empty"))
                : "空态描述应走 devicemonitor.empty, got " + eb.empty.getDescription();
        assert "暂无设备".equals(eb.empty.getDescription())
                : "zh 空态应为「暂无设备」";
        assert "运行中".equals(statusName(DeviceStatus.RUNNING))
                && "待机".equals(statusName(DeviceStatus.IDLE))
                && "故障".equals(statusName(DeviceStatus.FAULT))
                && "离线".equals(statusName(DeviceStatus.OFFLINE))
                && "未知".equals(statusName(null)) : "状态五名应走 i18n zh";
        eb.addDevice(new DeviceSpec("E1", "回填机").metric("a", 1, ""));
        assert !eb.empty.isVisible() && eb.grid.isVisible() : "addDevice 后应离开空态";
        // en：新构造现场解析（AstMessages V1 语义：已渲染组件不自动刷新）
        AstMessages.setLocale(Locale.ENGLISH);
        try {
            AstDeviceMonitorView en = new AstDeviceMonitorView(2);
            assert "No devices".equals(en.empty.getDescription())
                    : "en 空态应为 'No devices', got " + en.empty.getDescription();
            assert "Running".equals(statusName(DeviceStatus.RUNNING))
                    && "Idle".equals(statusName(DeviceStatus.IDLE))
                    && "Fault".equals(statusName(DeviceStatus.FAULT))
                    && "Offline".equals(statusName(DeviceStatus.OFFLINE))
                    && "Unknown".equals(statusName(null)) : "状态五名应走 i18n en";
        } finally {
            AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
        }

        // ---- ⑪ 烟雾：整墙离屏渲染（全要素）不抛 ----
        wall.setSize(wall.getPreferredSize());
        wall.doLayout();
        render(wall);

        // ---- ⑫ W7-T2 removeDevice：单卡移除 + 故障计数扣减 + 空态回落 + id 释放 + 未命中 no-op ----
        AstDeviceMonitorView rm = new AstDeviceMonitorView(2);
        rm.addDevice(new DeviceSpec("RM-1", "留卡").metric("a", 1, ""))
          .addDevice(new DeviceSpec("RM-2", "撤卡").status(DeviceStatus.FAULT).metric("a", 1, ""));
        assert rm.getDeviceCount() == 2 && rm.getFaultCount() == 1 : "前置：2 卡 1 故障";
        rm.removeDevice("RM-2");
        assert rm.getDeviceCount() == 1 : "removeDevice 后设备数应减, got " + rm.getDeviceCount();
        assert countInstances(rm, AstCard.class) == 1 : "树内卡应只剩 1（撤卡出树）";
        assert rm.byId.containsKey("RM-1") && !rm.byId.containsKey("RM-2") : "寻址表同步";
        assert rm.getFaultCount() == 0 : "撤 FAULT 卡后故障计数应扣减为 0";
        assert rm.grid.isVisible() && !rm.empty.isVisible() : "仍有卡不回空态";
        // id 释放：同 id 撤后可再装配（specs 同步移除不残留重复键）
        rm.addDevice(new DeviceSpec("RM-2", "再入卡").metric("a", 1, ""));
        assert rm.getDeviceCount() == 2 : "removeDevice 后同 id 应可再装配";
        // 移到 0 卡回空态
        rm.removeDevice("RM-1");
        rm.removeDevice("RM-2");
        assert rm.getDeviceCount() == 0 && !rm.grid.isVisible() && rm.empty.isVisible()
                : "移到 0 卡应回空态";
        // 未命中/null id：静默 no-op（与 setStatus/updateMetric 实时通道同口径）
        rm.addDevice(new DeviceSpec("RM-3", "三卡").metric("a", 1, ""));
        int rmBefore = rm.getDeviceCount();
        rm.removeDevice("ghost");
        rm.removeDevice(null);
        assert rm.getDeviceCount() == rmBefore : "未命中/null 应 no-op";
    }

    // ==================== 自检辅助 ====================

    /** 自检辅助：按首选尺寸落位并渲染（含子树）。 */
    private static BufferedImage renderSized(DeviceCard card) {
        card.setSize(card.getPreferredSize());
        card.doLayout();
        return render(card);
    }

    /** 自检辅助：离屏渲染组件树。 */
    private static BufferedImage render(java.awt.Component c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：近似色像素计数（±30 容差，AstStatistic 同款口径）。 */
    private static int countNear(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                        && Math.abs(b - c.getBlue()) <= 30) n++;
            }
        return n;
    }

    /** 自检辅助：子树内某类型实例计数（AstFilterBar/AstKpiBoard 同款）。 */
    private static int countInstances(java.awt.Container root, Class<?> type) {
        int n = 0;
        java.util.ArrayDeque<java.awt.Component> q = new java.util.ArrayDeque<java.awt.Component>();
        q.add(root);
        while (!q.isEmpty()) {
            java.awt.Component c = q.poll();
            if (type.isInstance(c)) n++;
            if (c instanceof java.awt.Container) {
                for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }
}
