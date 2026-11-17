package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 报警面板（阶段三，设计文档 2026-09-24-alarm-panel-design）——车间报警墙：
 * 常驻面板实时展示报警条目（等级/内容/时间），未确认 CRITICAL 条目左缘等级竖条
 * 呼吸提示，操作员逐条/全部确认——{@link AstAlert}（页内提示条）与
 * {@link AstNotification}（弹出卡片）覆盖不了的常驻语义。
 *
 * <p><b>结构</b>：{@code extends AstContainerComponent}（fillBlank 容器底 +
 * borderBase 圆角描边）+ 标题行自绘（"报警" + 未确认徽标）+ 内部
 * {@link JScrollPane} 承载自绘条目列表（轻量子组件）。条目超过
 * {@link #MAX_VISIBLE_ROWS} 行时出滚动条（限高加在滚动面板首选高上而非视图上
 * ——AstSelect/AstDropdown 同款教训：压视图首选高会让 viewport extent == view
 * 首选高，滚动条按「不需要」处理）。
 *
 * <p><b>排序（spec §2 + 自检 ⑴ 锚定）</b>：未确认在前、已确认靠后；组内同级按
 * 时间<b>倒序</b>（新在前）；跨级取等级严格序 CRITICAL &gt; WARNING &gt; INFO
 * （报警墙语义：最严重优先——spec 只规定「同级时间倒序」，自检 ⑴ 要求两
 * CRITICAL 占前两位，跨级次序以此锚定）。add/acknowledge/remove 后自动重排
 * （已确认条目移动到确认组）。
 *
 * <p><b>呼吸</b>：未确认 CRITICAL 条目左缘 8px 等级竖条呼吸（alpha
 * {@value #BREATH_ALPHA_MIN}↔1.0，单共享 {@link Animator#goLoop(int)}
 * {@value #BREATH_CYCLE_MS}ms 周期，AstLoading goLoop 先例——一个面板一个循环
 * 实例驱动全部呼吸条，禁私建 Timer）。WARNING/INFO 静态；已确认全部静态。
 * 无未确认 CRITICAL 时 {@link Animator#loopStopAtCycleBreak()}（周期边界停，
 * 避免画面跳变）；动画全局禁用（{@code swelement.animation=false} /
 * {@link Animator#setAnimationsEnabled(boolean)}）→ goLoop 不进时钟（既有降级
 * 口径），竖条静态全 alpha 不崩。
 *
 * <p><b>确认交互（Ruling-2 裁定：V1 自绘文字按钮区）</b>：条目行右缘"确认"
 * 文字按钮区（等级派生墨实底 pill + 自动黑白文字，双主题 ≥4.5:1），自绘 +
 * {@code mousePressed} 命中判定；仅未确认条目可命中（已确认无按钮区，行内其余
 * 区域点击无动作）。组件式按钮 V2。确认语义：呼吸停止、条目保留、视觉降为
 * 已确认态（无竖条 + 次级文字色）。
 *
 * <p><b>时间戳口径</b>：显示 {@code HH:mm:ss}（java.time，固定<b>系统时区</b>，
 * javadoc 声明）。
 *
 * <p>用法示例：
 * <pre>
 *   AstAlarmPanel panel = new AstAlarmPanel();
 *   panel.addAlarmListener(new AstAlarmPanel.AlarmListener() {  // 弱引用持有：匿名 lambda/类需保持外部引用
 *       public void onAdd(long id, AstAlarmPanel.AlarmLevel level) { }
 *       public void onAcknowledge(long id, AstAlarmPanel.AlarmLevel level) { }
 *       public void onRemove(long id, AstAlarmPanel.AlarmLevel level) { }
 *   });
 *   long alarmId = panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "真空度异常", System.currentTimeMillis());
 *   panel.acknowledge(alarmId);       // 呼吸停止、条目保留（已确认态）
 *   panel.acknowledgeAll();
 *   panel.removeAlarm(alarmId);       // 报警解除移除
 * </pre>
 *
 * <p>线程口径（库内组件一致）：所有公开方法须在 EDT 上调用；回调在调用线程上
 * 触发（EDT 调用即 EDT 回调）。
 *
 * <p>V1 范围裁定（spec §4）：声光联动、MES 事件总线集成、弹层式报警
 * （AstNotification 语义）、条目持久化/历史查询、操作员姓名/确认备注字段、
 * 多面板聚合、呼吸节奏可配置均不做。文案经
 * {@link org.swelement.framework.util.AstMessages} 键化（i18n 批 1，含布局测量
 * 与绘制同源的 R1 修复——换 locale 不再错位）。
 */
public class AstAlarmPanel extends AstContainerComponent {

    // ==================== 公共类型 ====================

    /**
     * 报警等级：INFO/WARNING/CRITICAL。等级色 = 主题 info/warning/danger 派生墨
     * （{@code ensureContrast(token, fillBase, 3.0)}，P2-A categoryInk 同口径）。
     */
    public enum AlarmLevel { INFO, WARNING, CRITICAL }

    /**
     * 报警生命周期回调（可选）：add/acknowledge（逐条确认与 acknowledgeAll 的
     * 每次未确认→已确认转移各触发一次）/remove。清除用 {@link #removeAlarmListener}。
     */
    public interface AlarmListener {
        /** 条目新增后回调（EDT）。 */
        void onAdd(long alarmId, AlarmLevel level);
        /** 条目从未确认转移为已确认后回调（重复确认/不存在 id 不触发）。 */
        void onAcknowledge(long alarmId, AlarmLevel level);
        /** 条目移除后回调（不存在 id 不触发）。 */
        void onRemove(long alarmId, AlarmLevel level);
    }

    /**
     * 报警条目只读快照（W15-T1 读回三件：{@link #getAlarms()}/{@link #getAlarm(long)}
     * 返回）。字段公开 final 不可变——acknowledged 为快照时刻值，不随面板后续状态
     * 变化（需最新态请重新取快照或查 {@link #isAcknowledged(long)}）。
     */
    public static final class AlarmInfo {
        /** 报警 id（addAlarm 返回值）。 */
        public final long id;
        /** 报警等级。 */
        public final AlarmLevel level;
        /** 报警内容（完整原文，非截断显示文案）。 */
        public final String message;
        /** 报警发生时间戳（毫秒，addAlarm 入参原值）。 */
        public final long timestampMs;
        /** 快照时刻是否已确认。 */
        public final boolean acknowledged;

        AlarmInfo(long id, AlarmLevel level, String message, long timestampMs, boolean acknowledged) {
            this.id = id;
            this.level = level;
            this.message = message;
            this.timestampMs = timestampMs;
            this.acknowledged = acknowledged;
        }

        @Override public String toString() {
            return "AlarmInfo{id=" + id + ", level=" + level + ", message=" + message
                    + ", timestampMs=" + timestampMs + ", acknowledged=" + acknowledged + "}";
        }
    }

    // ==================== 常量 ====================

    /** 条目行高（px）：对齐 AstSelect ROW_H = 32 口径。 */
    static final int ROW_H = 32;
    /** 左缘等级竖条宽（px）：spec §2 左缘 8px。 */
    static final int BAR_W = 8;
    /** 竖条上下内缩（px）：条带不贴满行高。 */
    static final int BAR_INSET_Y = 4;
    /** 最多可见行数，超出滚动（spec §2 ~8 条，AstSelect MAX_VISIBLE_ROWS 先例口径）。 */
    static final int MAX_VISIBLE_ROWS = 8;
    /** 呼吸单周期（ms）：spec §2 goLoop ~1000ms。 */
    static final int BREATH_CYCLE_MS = 1000;
    /** 呼吸竖条 alpha 下限（spec §2 0.35↔1.0）。 */
    static final float BREATH_ALPHA_MIN = 0.35f;
    /** 文本/按钮水平内边距（px）：对齐 AstDescriptions.CELL_PAD_X = 16（AstTableCore 口径）。 */
    // 间距 S2：12 系→16（四文件同源联动；命中/tooltip 探针 BAR_W+TEXT_PAD+2 常量跟随）。
    static final int TEXT_PAD = 16;
    /** 按钮内边距/徽标 pill 内边距（px）：spaceSm 档 8。 */
    static final int BTN_PAD_X = 8;
    /** 滚动面板首选宽（px）：面板首选宽 = 本值 + 2×spaceMd。 */
    static final int SCROLL_PREF_W = 348;
    /** 时间戳显示格式（系统时区口径，javadoc 声明）。 */
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    // ==================== 数据与状态 ====================

    /** 条目（数据内聚）：id/level/message/timestamp 不可变，acknowledged 面板态可变。 */
    private static final class Entry {
        final long id;
        final AlarmLevel level;
        final String message;
        final long timestampMs;
        boolean acknowledged;

        Entry(long id, AlarmLevel level, String message, long timestampMs) {
            this.id = id;
            this.level = level;
            this.message = message;
            this.timestampMs = timestampMs;
        }
    }

    /** 全部条目（插入序；viewOrder 为其排序视图）。 */
    private final List<Entry> entries = new ArrayList<Entry>();
    /** 排序视图（paint/命中/计数单一来源）：未确认在前、等级降序、同级时间倒序。 */
    private final List<Entry> viewOrder = new ArrayList<Entry>();
    /** 递增 id（从 1 起）。 */
    private long nextId = 1;
    /** 生命周期回调；null = 未设置。 */
    private AlarmListener listener;
    /** A5：生命周期多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<AlarmListener> alarmListeners =
            new org.swelement.core.WeakListenerList<AlarmListener>();
    /** 呼吸循环（懒建单实例复用；EDT 专用）。 */
    private Animator breathAnim;
    /** 呼吸当前相位 ∈ [0,1)：竖条 alpha = BREATH_ALPHA_MIN + (1-MIN)×|sin(π·phase)|。 */
    private float breathPhase;
    /** loopStopAtCycleBreak 已请求（Animator 无该状态读取口，面板侧记账）。 */
    private boolean breathStopRequested;
    /** 条目列表视图（滚动面板 view）。 */
    private final AlarmListView view;
    /** 内部滚动容器。 */
    private final JScrollPane scroll;

    /**
     * 构造报警面板：空态显示"无报警"，标题行"报警"（无徽标）。
     */
    public AstAlarmPanel() {
        setLayout(new BorderLayout(0, 0));
        view = new AlarmListView();
        scroll = new JScrollPane(view, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        add(scroll, BorderLayout.CENTER);
        resort();
    }

    // ==================== 公开 API ====================

    /**
     * 新增报警条目并自动重排。
     *
     * @param level       等级（非 null）
     * @param message     报警内容（非 null；超宽省略号截断，悬停 tooltip 显示完整内容）
     * @param timestampMs 报警发生时间戳（毫秒；显示按系统时区取 {@code HH:mm:ss}）
     * @return 递增报警 id（从 1 起）
     * @throws IllegalArgumentException level 为 null 或 message 为 null
     */
    public long addAlarm(AlarmLevel level, String message, long timestampMs) {
        if (level == null) throw new IllegalArgumentException("level cannot be null");
        if (message == null) throw new IllegalArgumentException("message cannot be null");
        Entry e = new Entry(nextId++, level, message, timestampMs);
        entries.add(e);
        resort();
        AlarmListener l = listener;
        if (l != null) l.onAdd(e.id, e.level);   // legacy 槽先（原体）
        for (AlarmListener ml : alarmListeners.snapshot()) ml.onAdd(e.id, e.level);   // A5 多播
        return e.id;
    }

    /**
     * 确认单条：呼吸停止、条目保留（已确认态：无竖条 + 次级文字色）、自动重排
     * （移入确认组）。<b>不存在 id 或已确认 → 无操作</b>（不触发回调，javadoc 声明）。
     *
     * @param alarmId 报警 id（addAlarm 返回值）
     */
    public void acknowledge(long alarmId) {
        Entry e = findById(alarmId);
        if (e == null || e.acknowledged) return;   // 不存在/已确认 → 无操作
        e.acknowledged = true;
        resort();
        AlarmListener l = listener;
        if (l != null) l.onAcknowledge(e.id, e.level);   // legacy 槽先（原体）
        for (AlarmListener ml : alarmListeners.snapshot()) ml.onAcknowledge(e.id, e.level);   // A5 多播
    }

    /**
     * 全部确认：每条从未确认转移为已确认各触发一次 onAcknowledge
     * （重复调用对已确认条目无效果、不重复触发）。
     */
    public void acknowledgeAll() {
        boolean changed = false;
        List<Entry> transitions = new ArrayList<Entry>();
        for (Entry e : entries) {
            if (!e.acknowledged) {
                e.acknowledged = true;
                transitions.add(e);
                changed = true;
            }
        }
        if (!changed) return;
        resort();
        AlarmListener l = listener;
        for (Entry e : transitions) {
            if (l != null) l.onAcknowledge(e.id, e.level);   // legacy 槽先（原体）
            for (AlarmListener ml : alarmListeners.snapshot()) ml.onAcknowledge(e.id, e.level);   // A5 多播
        }
    }

    /**
     * 移除条目（报警解除）。<b>不存在 id → 无操作</b>（javadoc 声明）。
     *
     * @param alarmId 报警 id
     */
    public void removeAlarm(long alarmId) {
        Entry e = findById(alarmId);
        if (e == null) return;   // 不存在 → 无操作
        entries.remove(e);
        resort();
        AlarmListener l = listener;
        if (l != null) l.onRemove(e.id, e.level);   // legacy 槽先（原体）
        for (AlarmListener ml : alarmListeners.snapshot()) ml.onRemove(e.id, e.level);   // A5 多播
    }

    /** 未确认条目数（徽标 N 同源）。 */
    public int getUnacknowledgedCount() {
        int n = 0;
        for (Entry e : entries) if (!e.acknowledged) n++;
        return n;
    }

    /** 全部条目数（含已确认）。 */
    public int getAlarmCount() { return entries.size(); }

    // ==================== 读回三件（W15-T1 纯读回） ====================

    /**
     * 全部条目只读快照（W15-T1）：序为排序视图行序（未确认在前、等级降序、同级
     * 时间倒序——与界面行序一致）；元素为 {@link AlarmInfo} 不可变快照。防御性副本——
     * 修改返回列表不影响面板。纯读回零副作用（不重排、不触发回调、不动呼吸）。
     *
     * @return 快照列表（非 null；无条目为空表）
     */
    public List<AlarmInfo> getAlarms() {
        List<AlarmInfo> out = new ArrayList<AlarmInfo>(viewOrder.size());
        for (Entry e : viewOrder) out.add(toInfo(e));
        return out;
    }

    /**
     * 按 id 定位单条只读快照（W15-T1）。
     *
     * @param alarmId 报警 id（addAlarm 返回值）
     * @return 快照；不存在 id 返回 null
     */
    public AlarmInfo getAlarm(long alarmId) {
        Entry e = findById(alarmId);
        return e == null ? null : toInfo(e);
    }

    /**
     * 查询条目是否已确认（W15-T1）。
     *
     * @param alarmId 报警 id
     * @return 已确认 true；未确认或不存在 id 返回 false（与 acknowledge 不存在 id
     *         无操作同口径）
     */
    public boolean isAcknowledged(long alarmId) {
        Entry e = findById(alarmId);
        return e != null && e.acknowledged;
    }

    /** Entry → 只读快照（内部）。 */
    private static AlarmInfo toInfo(Entry e) {
        return new AlarmInfo(e.id, e.level, e.message, e.timestampMs, e.acknowledged);
    }

    /**
     * 设置生命周期回调（EDT 上触发）。传 null 仅清除回调，组件仍可用。
     *
     * @param l 回调，null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addAlarmListener} /
     *     {@link #removeAlarmListener}。null 清除语义原样保留。
     */
    @Deprecated
    public void setAlarmListener(AlarmListener l) { this.listener = l; }

    /** A5：注册生命周期监听（多播，注册序触发；onAdd/onAcknowledge/onRemove 三回调与旧 setter 同口径）。null 抛 IAE。 */
    public void addAlarmListener(AlarmListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        alarmListeners.add(l);
    }

    /** A5：注销生命周期监听。null/未注册无操作。 */
    public void removeAlarmListener(AlarmListener l) { alarmListeners.remove(l); }

    // ==================== 行点击回调（W6 批次 B，T4） ====================

    /**
     * 行点击监听注册表（A5 弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。
     * 负载 = 行序（排序视图 {@code viewOrder} 下标——排序规则见类 javadoc；已确认条目同样可派发）。
     */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<Integer>> rowClickListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<Integer>>();

    /**
     * 注册行点击监听（W6 批次 B）：mouseReleased 左键、无拖拽（&lt;4px）、命中条目行且
     * 不在行右缘「确认」按钮区时回调行序（与排序视图同空间；行序 = 点击 y ÷
     * {@link #ROW_H}——事件坐标即视图坐标，滚动偏移由视口换算天然包含）。确认按钮区
     * 保留既有 mousePressed 确认语义，不派发行点击。
     *
     * @param l 监听器（null 抛 IAE——addAlarmListener 同款先例）
     * @throws IllegalArgumentException l 为 null
     */
    public void addRowClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        rowClickListeners.add(l);
    }

    /** 注销行点击监听（未注册时无操作）。 */
    public void removeRowClickListener(java.util.function.Consumer<Integer> l) {
        rowClickListeners.remove(l);
    }

    /** 行点击派发（mouseReleased 左键无拖拽且命中行非确认区时；内部）。 */
    private void fireRowClick(int row) {
        for (java.util.function.Consumer<Integer> l : rowClickListeners.snapshot()) {
            l.accept(Integer.valueOf(row));
        }
    }

    /**
     * 呼吸循环是否运行中（存在未确认 CRITICAL 且动画全局启用；自检/查询用）。
     * 动画禁用时恒 false（静态全 alpha 降级）。
     * 停止请求已提交但尚未越过周期边界时，isBreathing() 在 ≤ 一个周期内仍返回 true（loopStopAtCycleBreak 语义）。
     */
    public boolean isBreathing() { return breathAnim != null && breathAnim.isRunning(); }

    // ==================== 排序与呼吸 ====================

    /** 等级严重度序（CRITICAL=0 &lt; WARNING=1 &lt; INFO=2，排序用）。 */
    private static int severity(AlarmLevel level) {
        return level == AlarmLevel.CRITICAL ? 0 : (level == AlarmLevel.WARNING ? 1 : 2);
    }

    /**
     * 重建排序视图并刷新（add/acknowledge/remove 后单一入口）：
     * 排序 → 滚动面板首选高（{@value #MAX_VISIBLE_ROWS} 行上限，限高在滚动面板上）
     * → 重绘 → 呼吸启停收敛。
     */
    private void resort() {
        viewOrder.clear();
        viewOrder.addAll(entries);
        Collections.sort(viewOrder, new Comparator<Entry>() {
            @Override public int compare(Entry x, Entry y) {
                if (x.acknowledged != y.acknowledged) return x.acknowledged ? 1 : -1; // 未确认在前
                int sx = severity(x.level), sy = severity(y.level);
                if (sx != sy) return sx < sy ? -1 : 1;                                 // 等级降序（CRITICAL 优先）
                if (x.timestampMs != y.timestampMs) return x.timestampMs > y.timestampMs ? -1 : 1; // 同级时间倒序
                return 0;                                                              // 稳定排序保持插入序
            }
        });
        int viewH = viewOrder.isEmpty() ? ROW_H : viewOrder.size() * ROW_H;
        scroll.setPreferredSize(new Dimension(SCROLL_PREF_W, Math.min(viewH, MAX_VISIBLE_ROWS * ROW_H)));
        view.revalidate();
        view.repaint();
        updateBreathing();
        // a11y 最小语义（B4）：条目变化同步 AccessibleName，屏幕阅读器可感知报警状态
        javax.accessibility.AccessibleContext ac = getAccessibleContext();
        if (ac != null) ac.setAccessibleName(AstMessages.getFmt("alarm.accessible.summary",
                getUnacknowledgedCount(), entries.size()));
    }

    private Entry findById(long alarmId) {
        for (Entry e : entries) if (e.id == alarmId) return e;
        return null;
    }

    /** 是否存在未确认 CRITICAL（呼吸的运行条件）。 */
    private boolean hasUnacknowledgedCritical() {
        for (Entry e : entries) {
            if (!e.acknowledged && e.level == AlarmLevel.CRITICAL) return true;
        }
        return false;
    }

    /**
     * 呼吸启停收敛（add/acknowledge/remove/addNotify 后调用）：
     * 有未确认 CRITICAL → 懒建单实例并 goLoop（含"stop 已请求未落地"的重开——
     * goLoop 内部先 stop 再重进循环并清除 cycle-break 请求）；无 → 对运行中的
     * 循环 loopStopAtCycleBreak（周期边界停，避免画面跳变）。动画全局禁用时
     * goLoop 不进时钟（{@code isBreathing()} 恒 false → 静态全 alpha 降级，
     * Animator 既有语义，面板侧无需额外分支）。
     */
    private void updateBreathing() {
        if (hasUnacknowledgedCritical()) {
            if (breathAnim == null) {
                breathAnim = new Animator(BREATH_CYCLE_MS, Easing::linear, new Animator.Listener() {
                    @Override public void update(float v) {
                        breathPhase = v;
                        view.repaint();
                    }
                });
            }
            if (!breathAnim.isRunning() || breathStopRequested) {
                breathAnim.goLoop(BREATH_CYCLE_MS);
                breathStopRequested = false;
            }
        } else if (breathAnim != null && breathAnim.isRunning() && !breathStopRequested) {
            breathAnim.loopStopAtCycleBreak();
            breathStopRequested = true;
        }
    }

    /** 强制同步停止呼吸循环（removeNotify 收口与自检防挂收尾用；正常路径走周期边界停）。 */
    private void stopBreathingNow() {
        breathStopRequested = false;
        if (breathAnim != null) breathAnim.stop();
    }

    /** 呼吸竖条 alpha：未确认 CRITICAL 且循环运行中按相位取值，其余静态全 alpha。 */
    private float breathAlpha(Entry e) {
        if (e.acknowledged || e.level != AlarmLevel.CRITICAL || !isBreathing()) return 1f;
        return BREATH_ALPHA_MIN + (1f - BREATH_ALPHA_MIN) * Math.abs((float) Math.sin(Math.PI * breathPhase));
    }

    // ==================== 墨迹（paint 与自检单一来源） ====================

    /**
     * 等级派生墨（非文本图形 ≥3:1）：{@code ensureContrast(token, fillBase, 3.0)}
     * ——P2-A categoryInk 同式；主题跟随现取（切主题即时生效）。
     */
    Color levelInk(AlarmLevel level) {
        org.swelement.core.theme.Theme t = theme();
        Color token = level == AlarmLevel.CRITICAL ? t.getDanger()
                : (level == AlarmLevel.WARNING ? t.getWarning() : t.getInfo());
        return ElementTheme.ensureContrast(token, t.getFillBase(), 3.0f);
    }

    /** 徽标 pill 底墨（danger 派生，未确认 = 需处置语义）。 */
    Color badgeInk() {
        return ElementTheme.ensureContrast(theme().getDanger(), theme().getFillBase(), 3.0f);
    }

    /**
     * 次级文字解析色：textSecondary 对底达 AA（≥4.5:1）用之，否则回落
     * textRegular（AstDescriptions.labelColorFor 同一策略——可访问性最高优先级；
     * 时间戳/已确认消息/空态共用）。
     */
    Color captionColorFor(Color bg) {
        Color secondary = theme().getTextSecondary();
        return contrastRatio(secondary, bg) >= 4.5f ? secondary : theme().getTextRegular();
    }

    /** 时间戳显示文本（HH:mm:ss，系统时区）。 */
    static String formatTime(long timestampMs) {
        return TIME_FORMAT.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(timestampMs), ZoneId.systemDefault()));
    }

    // ==================== 几何（paint/命中/自检单一来源） ====================

    /** 标题行带高（px）：fontTitle 行高。 */
    int headerH() { return getFontMetrics(theme().getFontTitle()).getHeight(); }

    /** 组件四周内边距（单一来源）：spaceLg。
     * 间距 S2：容器四周 16→24（getInsets/标题绘制/徽标几何同源引用，探针自动跟随）。 */
    int containerPad() { return theme().getSpaceLg(); }

    /** 组件内边距：四周 containerPad；顶部额外让出标题行带 + spaceMd（S2：标题↔内容 8→16）。 */
    @Override public Insets getInsets() {
        int pad = containerPad();
        return new Insets(pad + headerH() + theme().getSpaceMd(), pad, pad, pad);
    }

    /** 「确认」按钮文案（i18n 键 alarm.confirm）：布局测量与绘制共用同一取值（R1 同源）。 */
    String ackText() {
        return AstMessages.get("alarm.confirm");
    }

    /** "确认"按钮宽（px）：文字宽 + 2×{@value #BTN_PAD_X}（与绘制同源取 ackText()）。 */
    int ackWidth() {
        return getFontMetrics(theme().getFontCaption()).stringWidth(ackText()) + 2 * BTN_PAD_X;
    }

    /** 行 i 的按钮区（视图坐标）：行右缘 {@value #TEXT_PAD} 内缩，垂直居中。 */
    Rectangle ackRectInView(int i) {
        int w = ackWidth();
        int x = view.getWidth() - TEXT_PAD - w;
        int y = i * ROW_H + (ROW_H - (ROW_H - 12)) / 2;
        return new Rectangle(x, y, w, ROW_H - 12);
    }

    /** 行 i 矩形（面板坐标；离屏渲染探针用）。 */
    Rectangle rowRectInPanel(int i) {
        Point o = viewOriginInPanel();
        return new Rectangle(o.x, o.y + i * ROW_H, view.getWidth(), ROW_H);
    }

    /** 行 i 等级竖条矩形（面板坐标；探针用）。 */
    Rectangle barRectInPanel(int i) {
        Rectangle r = rowRectInPanel(i);
        return new Rectangle(r.x, r.y + BAR_INSET_Y, BAR_W, ROW_H - 2 * BAR_INSET_Y);
    }

    /** 行 i 确认按钮区（面板坐标；探针/命中一致性用）。 */
    Rectangle ackRectInPanel(int i) {
        Rectangle r = rowRectInPanel(i);
        Rectangle b = ackRectInView(i);
        return new Rectangle(r.x + b.x, r.y + b.y, b.width, b.height);
    }

    /** 条目视图区（面板坐标；空态墨迹探针用）。 */
    Rectangle viewRegionInPanel() {
        Insets in = getInsets();
        return new Rectangle(in.left, in.top,
                Math.max(0, getWidth() - in.left - in.right),
                Math.max(0, getHeight() - in.top - in.bottom));
    }

    /** 标题行带（面板坐标；徽标隐藏探针用）。 */
    Rectangle headerRegionInPanel() {
        int pad = containerPad();
        return new Rectangle(pad, 0, Math.max(0, getWidth() - 2 * pad), getInsets().top);
    }

    /** 未确认徽标 pill 矩形（面板坐标）；N=0 隐藏 → 空矩形。 */
    Rectangle badgeRect() {
        int n = getUnacknowledgedCount();
        if (n <= 0) return new Rectangle(-1, -1, 0, 0);
        FontMetrics fm = getFontMetrics(theme().getFontCaption());
        int w = fm.stringWidth(AstMessages.getFmt("alarm.unacknowledged", n)) + 2 * BTN_PAD_X;
        int h = fm.getHeight() + 6;
        int pad = containerPad();
        int x = getWidth() - pad - w;
        int y = Math.max(pad, pad + (headerH() - h) / 2);
        return new Rectangle(x, y, w, h);
    }

    private Point viewOriginInPanel() {
        Point p = SwingUtilities.convertPoint(view, 0, 0, this);
        return p;
    }

    /** 消息可用最大宽（px）：消息起点 → 时间左缘前一个 TEXT_PAD； paint/tooltip 同口径。 */
    private int messageMaxWidth() {
        FontMetrics fmCap = getFontMetrics(theme().getFontCaption());
        int timeW = fmCap.stringWidth(formatTime(0L));   // "HH:mm:ss" 定宽，各行一致
        int msgX = BAR_W + TEXT_PAD;
        return Math.max(0, view.getWidth() - TEXT_PAD - ackWidth() - TEXT_PAD - timeW - TEXT_PAD - msgX);
    }

    // ==================== 绘制 ====================

    @Override public Dimension getPreferredSize() {
        return super.getPreferredSize();   // BorderLayout：insets（含标题带）+ scroll 首选
    }

    /**
     * 自绘面板容器：容器基类口径的圆角底与描边 + 标题行（报警标题 + 未确认徽标 pill）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = createGraphics(g);
        try {
            paintContainer(g2);   // fillBlank 底 + borderBase 圆角描边（容器基类口径）
            paintHeader(g2);
        } finally {
            g2.dispose();
        }
    }

    /** 标题行："报警"（textPrimary）+ 右侧未确认徽标 pill（N=0 隐藏）。 */
    private void paintHeader(Graphics2D g2) {
        int pad = containerPad();
        FontMetrics fmT = g2.getFontMetrics(theme().getFontTitle());
        g2.setFont(theme().getFontTitle());
        g2.setColor(theme().getTextPrimary());
        g2.drawString(AstMessages.get("alarm.title"), pad, pad + fmT.getAscent());
        Rectangle badge = badgeRect();
        if (badge.width > 0) {
            FontMetrics fmC = g2.getFontMetrics(theme().getFontCaption());
            String text = AstMessages.getFmt("alarm.unacknowledged", getUnacknowledgedCount());
            Color ink = badgeInk();
            g2.setColor(ink);
            fillRoundRect(g2, badge.x, badge.y, badge.width, badge.height, badge.height / 2);
            g2.setFont(theme().getFontCaption());
            g2.setColor(pickTextColorForBg(ink));   // 徽标文字：底上自动黑白（自检断言 ≥4.5）
            float baseline = badge.y + (badge.height + fmC.getAscent() - fmC.getDescent()) / 2f;
            g2.drawString(text, badge.x + BTN_PAD_X, baseline);
        }
    }

    /** 行内垂直居中基线。 */
    private static float rowBaseline(int rowTop, FontMetrics fm) {
        return rowTop + (ROW_H - fm.getHeight()) / 2f + fm.getAscent();
    }

    /**
     * 超宽省略号（AstTable/AstDescriptions.clipText 同式惯例）：maxW 连一个省略号
     * 都放不下时返回空串（不越槽，内容显示硬规则）。
     */
    private static String clipText(FontMetrics fm, String text, int maxW) {
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "…";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return "";
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    /**
     * 条目列表视图（滚动面板 view，非 opaque 叠在容器底上）：
     * 行 = 左缘 8px 等级竖条（未确认 CRITICAL 呼吸）+ 消息（textPrimary；已确认
     * 次级色，省略号）+ 时间（HH:mm:ss，次级解析色）+ 右缘"确认"按钮区（仅未确认
     * 绘制与命中）。行内其余点击无动作（V1 简化，javadoc 声明）。
     */
    private final class AlarmListView extends JComponent implements Scrollable {

        /** 行点击起点（拖拽判据，W6 批次 B）；null = 非左键 press 或 press 已被确认语义消费。 */
        private Point rowClickPress;
        /** 本次 press 是否命中确认按钮区（确认语义优先，release 不派发行点击）。 */
        private boolean rowClickPressAcked;

        private AlarmListView() {
            setOpaque(false);
            setToolTipText("");   // 注册 ToolTipManager；文案经 getToolTipText(MouseEvent) 动态解析
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (e.getButton() != MouseEvent.BUTTON1) return;
                    rowClickPressAcked = handleAckClick(e.getX(), e.getY());   // 确认语义优先（Ruling-2 原体）
                    rowClickPress = e.getPoint();   // 行点击起点（拖拽判据，W6 批次 B）
                }
                // W6 批次 B（T4）：行点击 mouseReleased 左键无拖拽派发（AstHeatmap 统一口径）；
                // 确认按钮区不派发——press 命中确认（含重排）已记 rowClickPressAcked，release 点
                // 落未确认行确认区的直击同样排除（handleAckClick 已消费的路径二者重合）。
                @Override public void mouseReleased(MouseEvent e) {
                    boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                            && rowClickPress != null
                            && rowClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                    boolean wasAck = rowClickPressAcked;
                    rowClickPress = null;
                    rowClickPressAcked = false;
                    if (!plainClick || wasAck) return;
                    int i = e.getY() / ROW_H;
                    if (i < 0 || i >= viewOrder.size()) return;
                    if (!viewOrder.get(i).acknowledged
                            && ackRectInView(i).contains(e.getX(), e.getY())) return;   // 确认区不派发
                    fireRowClick(i);
                }
            });
        }

        @Override public Dimension getPreferredSize() {
            int h = viewOrder.isEmpty() ? ROW_H : viewOrder.size() * ROW_H;
            return new Dimension(1, h);   // 宽经 Scrollable 跟随视口；高 = 自然总高（限高在 scroll 上）
        }

        // ---- Scrollable：宽度跟随视口（消息/按钮/时间定位确定性），单位滚动 = 一行 ----
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return ROW_H;
        }
        @Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(ROW_H, visibleRect.height);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }

        /**
         * 自绘列表区：无报警时空态文案居中，否则逐行渲染报警条目（级别色标/消息/时间
         * 与确认态）。
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = createGraphics(g);
            try {
                if (viewOrder.isEmpty()) {
                    paintEmpty(g2);
                    return;
                }
                paintRows(g2);
            } finally {
                g2.dispose();
            }
        }

        /** 空态："无报警" 次级解析色居中（spec §2）。 */
        private void paintEmpty(Graphics2D g2) {
            FontMetrics fm = g2.getFontMetrics(theme().getFontCaption());
            g2.setFont(theme().getFontCaption());
            g2.setColor(captionColorFor(theme().getFillBlank()));
            String emptyText = AstMessages.get("alarm.empty");   // 测量与绘制同一取值（R1 同源）
            int x = (getWidth() - fm.stringWidth(emptyText)) / 2;
            float baseline = (getHeight() - fm.getHeight()) / 2f + fm.getAscent();
            g2.drawString(emptyText, Math.max(0, x), baseline);
        }

        private void paintRows(Graphics2D g2) {
            FontMetrics fmMsg = g2.getFontMetrics(theme().getFontBody());
            FontMetrics fmCap = g2.getFontMetrics(theme().getFontCaption());
            Color secondary = captionColorFor(theme().getFillBlank());
            int msgMaxW = messageMaxWidth();
            int msgX = BAR_W + TEXT_PAD;
            int viewW = getWidth();
            int timeW = fmCap.stringWidth(formatTime(0L));
            int timeLeft = viewW - TEXT_PAD - ackWidth() - TEXT_PAD - timeW;
            for (int i = 0; i < viewOrder.size(); i++) {
                Entry e = viewOrder.get(i);
                int rowTop = i * ROW_H;
                // 1) 左缘等级竖条（已确认不画——降级视觉；未确认 CRITICAL 呼吸 alpha）
                if (!e.acknowledged) {
                    Color ink = levelInk(e.level);
                    float alpha = breathAlpha(e);
                    g2.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), Math.round(255 * alpha)));
                    g2.fillRect(0, rowTop + BAR_INSET_Y, BAR_W, ROW_H - 2 * BAR_INSET_Y);
                }
                // 2) 时间（HH:mm:ss，右对齐于按钮区左侧）
                g2.setFont(theme().getFontCaption());
                g2.setColor(secondary);
                g2.drawString(formatTime(e.timestampMs), timeLeft, rowBaseline(rowTop, fmCap));
                // 3) 消息（未确认 textPrimary / 已确认次级解析色；超宽省略号）
                g2.setFont(theme().getFontBody());
                g2.setColor(e.acknowledged ? secondary : theme().getTextPrimary());
                g2.drawString(clipText(fmMsg, e.message, msgMaxW), msgX, rowBaseline(rowTop, fmMsg));
                // 4) 确认按钮区（仅未确认；等级派生墨实底 pill + 自动黑白文字）
                if (!e.acknowledged) {
                    Rectangle btn = ackRectInView(i);
                    Color ink = levelInk(e.level);
                    g2.setColor(ink);
                    fillRoundRect(g2, btn.x, btn.y, btn.width, btn.height, btn.height / 2);
                    g2.setFont(theme().getFontCaption());
                    g2.setColor(pickTextColorForBg(ink));
                    drawCenteredText(g2, ackText(), btn.x, btn.width,
                            btn.y + (btn.height + fmCap.getAscent() - fmCap.getDescent()) / 2f);
                }
            }
        }

        /** 确认命中（Ruling-2：mousePressed；仅未确认条目；行内其余区域无动作）。
         *  W6 批次 B 起返回是否已消费本次点击（命中确认按钮区并 acknowledge）——
         *  行点击 release 仲裁据此排除确认区。 */
        private boolean handleAckClick(int x, int y) {
            int i = y / ROW_H;
            if (i < 0 || i >= viewOrder.size()) return false;
            Entry e = viewOrder.get(i);
            if (e.acknowledged) return false;
            if (ackRectInView(i).contains(x, y)) {
                acknowledge(e.id);
                return true;
            }
            return false;
        }

        /** 悬停 tooltip：消息被省略号截断时显示完整内容（内容显示硬规则）。 */
        @Override public String getToolTipText(MouseEvent ev) {
            int i = ev.getY() / ROW_H;
            if (i < 0 || i >= viewOrder.size()) return null;
            Entry e = viewOrder.get(i);
            FontMetrics fm = getFontMetrics(theme().getFontBody());
            if (fm.stringWidth(e.message) > messageMaxWidth()) return e.message;
            return null;
        }
    }

    // ==================== 生命周期 ====================

    /** 移出显示层级：停呼吸循环（自建 Animator 不在基类 anim.stopAll 管辖内，须自收口）。 */
    @Override public void removeNotify() {
        super.removeNotify();
        stopBreathingNow();
    }

    /** 重新挂载：存在未确认 CRITICAL 且动画启用则恢复呼吸。 */
    @Override public void addNotify() {
        super.addNotify();
        updateBreathing();
    }

    // ==================== 自检 ====================

    /**
     * 自检（spec §3 全条目；AstScanField/AstDescriptions 口径）：
     * ⓪ IAE（消息附参数名）；⑴ 生命周期 add×3 → 计数/排序（未确认 CRITICAL
     * 前两位、同级时间倒序）/onAdd 计数；⑵ acknowledge → 未确认数减 +
     * onAcknowledge + 确认组重排 + 呼吸停（有界轮询，loopStopAtCycleBreak ≤ 一
     * 周期）；acknowledgeAll → 清零；不存在 id/重复确认 → 无操作；
     * ⑶ remove → onRemove + 条目消失，null listener 不触发；⑷ 呼吸启停 +
     * 动画禁用（Animator 全局开关）→ 不进呼吸、静态全 alpha 渲染不崩；
     * ⑦.5 W15-T1 读回三件（getAlarms 快照行序/防御性、getAlarm(id) 定位全字段、
     * isAcknowledged 确认态与不存在 id false、remove 后读回消失）；
     * ⑸ 视觉像素（浅色主题定锚 + 动画关 → 静态确定）：三等级竖条墨迹、已确认
     * 无竖条、徽标可见/0 隐藏、确认按钮墨迹、空态墨迹、滚动上限口径、tooltip；
     * ⑹ 对比度双主题：三等级派生墨 vs fillBase/fillBlank ≥3:1、消息 textPrimary
     * ≥4.5、次级解析色 ≥4.5、徽标 pill/文字 ≥4.5；⑺ 收尾 finally 强制停止呼吸
     * 循环（Timeline 教训：goLoop 不停 → JVM 挂住）。
     *
     * @param args 命令行参数（未使用）
     */
    @Override protected void selfCheck() {
        final List<AstAlarmPanel> created = new ArrayList<AstAlarmPanel>();
        boolean animSaved = Animator.isAnimationsEnabled();
        String themeSaved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            // ---- ⓪ IAE：消息附参数名（house rule）----
            expectIae(new Runnable() { public void run() { new AstAlarmPanel().addAlarm(null, "x", 0L); } },
                    "level cannot be null");
            expectIae(new Runnable() { public void run() { new AstAlarmPanel().addAlarm(AlarmLevel.INFO, null, 0L); } },
                    "message cannot be null");
            assert ROW_H == 32 : "行高基准应对齐 AstSelect 32, got " + ROW_H;
            assert MAX_VISIBLE_ROWS == 8 : "可见行上限应为 8（spec ~8 条）, got " + MAX_VISIBLE_ROWS;
            AstAlarmPanel empty0 = new AstAlarmPanel();
            created.add(empty0);
            assert empty0.getAlarmCount() == 0 && empty0.getUnacknowledgedCount() == 0 : "新面板计数 0";
            assert empty0.badgeRect().width == 0 : "N=0 徽标隐藏";

            // ---- ⑴ 生命周期：add×3（两 CRITICAL 一 WARNING）→ 计数/排序/onAdd ----
            final AstAlarmPanel a = new AstAlarmPanel();
            created.add(a);
            final Counter ca = new Counter();
            a.setAlarmListener(ca);
            final long[] ids = new long[3];
            edt(new Runnable() { public void run() {
                ids[0] = a.addAlarm(AlarmLevel.WARNING, "3号机温度超限", 2_000L);
                ids[1] = a.addAlarm(AlarmLevel.CRITICAL, "真空度异常", 1_000L);
                ids[2] = a.addAlarm(AlarmLevel.CRITICAL, "2号机真空度异常", 3_000L);
            }});
            assert a.getAlarmCount() == 3 && a.getUnacknowledgedCount() == 3 : "⑴ add×3 计数 3/3";
            assert ca.add == 3 : "⑴ onAdd 计数 3, got " + ca.add;
            // 排序：未确认 CRITICAL 前两位（等级降序）、同级时间倒序（3000 在 1000 前）、WARNING 随后
            assert orderIds(a).equals(java.util.Arrays.asList(ids[2], ids[1], ids[0]))
                    : "⑴ 排序应为 [C3000, C1000, W2000], got " + orderIds(a);
            assert a.isBreathing() : "⑴ 未确认 CRITICAL 存在 → 呼吸运行中";

            // ---- ⑵ acknowledge：未确认数减 + onAcknowledge + 确认组重排 + 呼吸启停 ----
            edt(new Runnable() { public void run() { a.acknowledge(ids[2]); }});
            assert a.getUnacknowledgedCount() == 2 && a.getAlarmCount() == 3 : "⑵ 确认后计数 2/3";
            assert ca.ack == 1 : "⑵ onAcknowledge 计数 1, got " + ca.ack;
            // 已确认条目移入确认组（末位），其余序不变
            assert orderIds(a).equals(java.util.Arrays.asList(ids[1], ids[0], ids[2]))
                    : "⑵ 已确认应重排至确认组, got " + orderIds(a);
            assert a.isBreathing() : "⑵ 仍有未确认 CRITICAL → 呼吸继续";
            edt(new Runnable() { public void run() { a.acknowledge(ids[1]); }});
            assert a.getUnacknowledgedCount() == 1 && ca.ack == 2 : "⑵ 第二条确认后计数 1、onAck 计数 2";
            waitForBreathingStop(a, 1500);   // 无未确认 CRITICAL → loopStopAtCycleBreak ≤ 一周期停
            edt(new Runnable() { public void run() { a.acknowledgeAll(); }});
            assert a.getUnacknowledgedCount() == 0 && a.getAlarmCount() == 3 : "⑵ acknowledgeAll 清零";
            assert ca.ack == 3 : "⑵ acknowledgeAll 仅对未确认转移各触发一次, got " + ca.ack;
            assert !a.isBreathing() : "⑵ 全部确认后呼吸停";
            // 不存在 id / 重复确认 → 无操作（计数与回调均不变）
            edt(new Runnable() { public void run() { a.acknowledge(999L); a.acknowledge(ids[0]); }});
            assert ca.ack == 3 && a.getUnacknowledgedCount() == 0 : "⑵ 不存在 id/重复确认应无操作";

            // ---- ⑶ remove：onRemove + 条目消失；不存在 id 无操作；null listener 清除 ----
            edt(new Runnable() { public void run() { a.removeAlarm(ids[0]); }});
            assert a.getAlarmCount() == 2 && ca.remove == 1 : "⑶ remove 后条目消失、onRemove 计数 1";
            edt(new Runnable() { public void run() { a.removeAlarm(999L); }});
            assert a.getAlarmCount() == 2 && ca.remove == 1 : "⑶ 不存在 id remove 应无操作";
            a.setAlarmListener(null);
            edt(new Runnable() { public void run() { a.removeAlarm(ids[1]); }});
            assert a.getAlarmCount() == 1 && ca.remove == 1 : "⑶ null listener 后 remove 不触发回调";

            // ---- ⑷ 呼吸：fresh 面板 CRITICAL 未确认 → goLoop 运行；确认 → 停 ----
            final AstAlarmPanel b = new AstAlarmPanel();
            created.add(b);
            final long[] bid = new long[1];
            edt(new Runnable() { public void run() { bid[0] = b.addAlarm(AlarmLevel.CRITICAL, "真空度异常", 5_000L); }});
            assert b.isBreathing() : "⑷ 未确认 CRITICAL → goLoop 运行中";
            edt(new Runnable() { public void run() { b.acknowledge(bid[0]); }});
            waitForBreathingStop(b, 1500);
            assert b.badgeRect().width == 0 : "⑷ 确认后徽标隐藏";

            // ---- ⑷ 动画禁用（Animator 全局开关）：不进呼吸 + 静态全 alpha 渲染不崩 ----
            Animator.setAnimationsEnabled(false);
            try {
                final AstAlarmPanel c = new AstAlarmPanel();
                created.add(c);
                edt(new Runnable() { public void run() { c.addAlarm(AlarmLevel.CRITICAL, "禁用环境报警", 6_000L); }});
                assert !c.isBreathing() : "⑷ 动画禁用 → 不进入呼吸";
                assert c.getUnacknowledgedCount() == 1 : "⑷ 动画禁用不影响数据语义";
                sizeAndValidate(c, 420, 160);
                BufferedImage imgC = render(c);
                assert hasColorIn(imgC, c.barRectInPanel(0), c.levelInk(AlarmLevel.CRITICAL), 10)
                        : "⑷ 动画禁用静态全 alpha 竖条墨迹在位";
            } finally {
                Animator.setAnimationsEnabled(true);
            }

            // ---- ⑸ 视觉像素（浅色主题定锚 + 动画关 → 静态确定；AstDescriptions 教训）----
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            Animator.setAnimationsEnabled(false);
            try {
                final AstAlarmPanel d = new AstAlarmPanel();
                created.add(d);
                edt(new Runnable() { public void run() {
                    d.addAlarm(AlarmLevel.WARNING, "3号机温度超限", 2_000L);
                    d.addAlarm(AlarmLevel.CRITICAL, "真空度异常", 3_000L);
                    d.addAlarm(AlarmLevel.INFO, "巡检提示", 1_000L);
                    long acked = d.addAlarm(AlarmLevel.CRITICAL, "已处置报警", 500L);
                    d.acknowledge(acked);
                }});
                sizeAndValidate(d, 420, 240);
                BufferedImage img = render(d);
                // 三等级竖条色墨迹（静态全 alpha 像素纯色）
                assert hasColorIn(img, d.barRectInPanel(0), d.levelInk(AlarmLevel.CRITICAL), 10) : "⑸ CRITICAL 竖条墨迹";
                assert hasColorIn(img, d.barRectInPanel(1), d.levelInk(AlarmLevel.WARNING), 10) : "⑸ WARNING 竖条墨迹";
                assert hasColorIn(img, d.barRectInPanel(2), d.levelInk(AlarmLevel.INFO), 10) : "⑸ INFO 竖条墨迹";
                // 已确认降级视觉：无竖条（行 3 = 已确认 CRITICAL）
                assert !hasColorIn(img, d.barRectInPanel(3), d.levelInk(AlarmLevel.CRITICAL), 10) : "⑸ 已确认无竖条";
                // 徽标可见（N=3）：pill 底墨 + 文字墨
                Rectangle badge = d.badgeRect();
                assert badge.width > 0 : "⑸ N=3 徽标可见";
                assert hasColorIn(img, badge, d.badgeInk(), 10) : "⑸ 徽标 pill 墨迹";
                assert hasColorIn(img, badge, d.pickTextColorForBg(d.badgeInk()), 60) : "⑸ 徽标文字墨迹";
                // 确认按钮墨迹（未确认行 0）
                assert hasColorIn(img, d.ackRectInPanel(0), d.levelInk(AlarmLevel.CRITICAL), 10) : "⑸ 确认按钮墨迹";
                // N=0 徽标隐藏：标题行带无徽标墨
                final AstAlarmPanel f = new AstAlarmPanel();
                created.add(f);
                sizeAndValidate(f, 420, 160);
                BufferedImage imgF = render(f);
                assert !hasColorIn(imgF, f.headerRegionInPanel(), f.badgeInk(), 10) : "⑸ N=0 徽标隐藏";
                // 空态墨迹："无报警" 在位
                assert anyDarkInk(imgF, f.viewRegionInPanel()) : "⑸ 空态 '无报警' 墨迹在位";
                // 滚动上限口径：限高在滚动面板上，视图保持自然总高（AstSelect 教训）
                final AstAlarmPanel g = new AstAlarmPanel();
                created.add(g);
                edt(new Runnable() { public void run() {
                    for (int k = 1; k <= 10; k++) g.addAlarm(AlarmLevel.INFO, "条目" + k, k * 1000L);
                }});
                assert g.scroll.getPreferredSize().height == MAX_VISIBLE_ROWS * ROW_H
                        : "⑸ 10 条时滚动面板首选高 = MAX×ROW_H, got " + g.scroll.getPreferredSize().height;
                assert g.view.getPreferredSize().height == 10 * ROW_H
                        : "⑸ 视图保持自然总高（滚动条按需出现）, got " + g.view.getPreferredSize().height;
                assert d.scroll.getPreferredSize().height == 4 * ROW_H
                        : "⑸ 4 条时不限高, got " + d.scroll.getPreferredSize().height;
                // tooltip：截断 → 完整内容；未截断 → null
                final AstAlarmPanel h = new AstAlarmPanel();
                created.add(h);
                final String longMsg = "这是一条非常长的报警消息内容用于验证省略号截断TooltipProbe0123456789";
                edt(new Runnable() { public void run() {
                    h.addAlarm(AlarmLevel.WARNING, longMsg, 9_000L);
                    h.addAlarm(AlarmLevel.INFO, "短消息", 8_000L);
                }});
                sizeAndValidate(h, 420, 200);
                int probeRowY = ROW_H / 2;
                assert longMsg.equals(h.view.getToolTipText(
                        new MouseEvent(h.view, MouseEvent.MOUSE_MOVED, 0L, 0, BAR_W + TEXT_PAD + 2, probeRowY, 0, false)))
                        : "⑸ 截断消息 tooltip 应为完整内容";
                assert h.view.getToolTipText(
                        new MouseEvent(h.view, MouseEvent.MOUSE_MOVED, 0L, 0, BAR_W + TEXT_PAD + 2, ROW_H + ROW_H / 2, 0, false)) == null
                        : "⑸ 未截断消息无 tooltip";
            } finally {
                Animator.setAnimationsEnabled(true);
                org.swelement.core.theme.ThemeManager.setCurrent(themeSaved);
            }

            // ---- ⑹ 对比度：三等级派生墨 vs 行底 ≥3:1 双主题；文字 ≥4.5 双主题 ----
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    org.swelement.core.theme.Theme t = a.theme();
                    for (AlarmLevel lv : AlarmLevel.values()) {
                        Color ink = a.levelInk(lv);
                        a.assertContrast(ink, t.getFillBase(), tn + " " + lv + " 派生墨 on fillBase", 3.0f);
                        a.assertContrast(ink, t.getFillBlank(), tn + " " + lv + " 派生墨 on fillBlank", 3.0f);
                    }
                    a.assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " 标题/未确认消息", 4.5f);
                    Color cap = a.captionColorFor(t.getFillBlank());
                    a.assertContrast(cap, t.getFillBlank(), tn + " 时间/已确认消息/空态解析色", 4.5f);
                    Color bInk = a.badgeInk();
                    a.assertContrast(bInk, t.getFillBlank(), tn + " 徽标 pill vs 容器底", 3.0f);
                    a.assertContrast(a.pickTextColorForBg(bInk), bInk, tn + " 徽标文字 on pill", 4.5f);
                    sizeAndValidate(a, 420, 160);
                    render(a);   // 双主题渲染不崩（a 此时仅剩 1 条已确认条目）
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(themeSaved);
            }
            assert themeSaved.equals(a.theme().getName()) : "恢复探针主题现场";

            // ---- A5：生命周期回调多播（listener；样板同 AstInputNumber；触发走 addAlarm→acknowledge→removeAlarm 用户路径）----
            final AstAlarmPanel ap = new AstAlarmPanel();
            created.add(ap);
            final java.util.List<String> a5order = new ArrayList<String>();
            final AlarmListener a5l1 = new AlarmListener() {
                /** 收听。 */
                @Override public void onAdd(long id, AlarmLevel lv) { a5order.add("一:add:" + id + ":" + lv); }
                @Override public void onAcknowledge(long id, AlarmLevel lv) { a5order.add("一:ack:" + id + ":" + lv); }
                @Override public void onRemove(long id, AlarmLevel lv) { a5order.add("一:rm:" + id + ":" + lv); }
            };
            final AlarmListener a5l2 = new AlarmListener() {
                /** 收听。 */
                @Override public void onAdd(long id, AlarmLevel lv) { a5order.add("二:add:" + id + ":" + lv); }
                @Override public void onAcknowledge(long id, AlarmLevel lv) { a5order.add("二:ack:" + id + ":" + lv); }
                @Override public void onRemove(long id, AlarmLevel lv) { a5order.add("二:rm:" + id + ":" + lv); }
            };
            ap.addAlarmListener(a5l1);
            ap.addAlarmListener(a5l2);
            final long[] a5id = new long[1];
            edt(new Runnable() { public void run() { a5id[0] = ap.addAlarm(AlarmLevel.WARNING, "A5 温度超限", 100L); }});
            // ① 双监听按注册序都触发（onAdd）
            assert a5order.equals(java.util.Arrays.asList("一:add:1:WARNING", "二:add:1:WARNING"))
                    : "① 双监听注册序触发 onAdd: " + a5order;
            // 同链补钉：acknowledge / remove 分支的多播（接口三回调各 fire 点全测）
            a5order.clear();
            edt(new Runnable() { public void run() { ap.acknowledge(a5id[0]); }});
            assert a5order.equals(java.util.Arrays.asList("一:ack:1:WARNING", "二:ack:1:WARNING"))
                    : "① 双监听注册序触发 onAcknowledge: " + a5order;
            a5order.clear();
            edt(new Runnable() { public void run() { ap.removeAlarm(a5id[0]); }});
            assert a5order.equals(java.util.Arrays.asList("一:rm:1:WARNING", "二:rm:1:WARNING"))
                    : "① 双监听注册序触发 onRemove: " + a5order;
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            final long[] a5id2 = new long[1];
            edt(new Runnable() { public void run() { a5id2[0] = ap.addAlarm(AlarmLevel.INFO, "A5 巡检提示", 200L); }});
            a5order.clear();
            ap.removeAlarmListener(a5l1);
            ap.removeAlarmListener(a5l1);
            ap.removeAlarmListener(null);
            ap.removeAlarmListener(new AlarmListener() {
                /** 未注册探针。 */
                @Override public void onAdd(long id, AlarmLevel lv) { }
                @Override public void onAcknowledge(long id, AlarmLevel lv) { }
                @Override public void onRemove(long id, AlarmLevel lv) { }
            });
            edt(new Runnable() { public void run() { ap.acknowledge(a5id2[0]); }});
            assert a5order.equals(java.util.Arrays.asList("二:ack:2:INFO"))
                    : "③ remove 幂等后仅 l2: " + a5order;
            // ④ add(null) IAE
            boolean a5threw = false;
            try { ap.addAlarmListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
            assert a5threw : "④ addAlarmListener(null) 应抛 IAE";
            // ⑤ 旧 setter 回归：null 清除（原行为原样，null=清除非 IAE）→ 仅多播；
            //    再设 legacy → legacy 先/多播后；acknowledgeAll 逐条转移 legacy 先/多播后
            ap.setAlarmListener(null);
            final long[] a5id3 = new long[2];
            a5order.clear();
            edt(new Runnable() { public void run() {
                a5id3[0] = ap.addAlarm(AlarmLevel.INFO, "A5 批量一", 300L);
                a5id3[1] = ap.addAlarm(AlarmLevel.INFO, "A5 批量二", 400L);
            }});
            assert a5order.equals(java.util.Arrays.asList("二:add:3:INFO", "二:add:4:INFO"))
                    : "⑤ 旧 setter null 清除后仅多播: " + a5order;
            ap.setAlarmListener(new AlarmListener() {
                /** 收听。 */
                @Override public void onAdd(long id, AlarmLevel lv) { a5order.add("旧:add:" + id + ":" + lv); }
                @Override public void onAcknowledge(long id, AlarmLevel lv) { a5order.add("旧:ack:" + id + ":" + lv); }
                @Override public void onRemove(long id, AlarmLevel lv) { a5order.add("旧:rm:" + id + ":" + lv); }
            });
            a5order.clear();
            edt(new Runnable() { public void run() { ap.acknowledgeAll(); }});
            // id2 已确认（③ 步 acknowledge 过）不重复转移；逐条转移各 legacy 先/多播后
            assert a5order.equals(java.util.Arrays.asList(
                    "旧:ack:3:INFO", "二:ack:3:INFO", "旧:ack:4:INFO", "二:ack:4:INFO"))
                    : "⑤ acknowledgeAll 逐条转移 legacy 先/多播后: " + a5order;

            // ---- ⑦.5 W15-T1 读回三件：getAlarms() 快照 / getAlarm(id) / isAcknowledged(id) ----
            // 纯读回（零副作用：不重排、不触发回调、不改呼吸）；getAlarms 序 = 排序视图行序。
            {
                final AstAlarmPanel rb = new AstAlarmPanel();
                created.add(rb);
                final long[] rid = new long[3];
                edt(new Runnable() { public void run() {
                    rid[0] = rb.addAlarm(AlarmLevel.WARNING, "读回甲", 2_000L);
                    rid[1] = rb.addAlarm(AlarmLevel.CRITICAL, "读回乙", 1_000L);
                    rid[2] = rb.addAlarm(AlarmLevel.INFO, "读回丙", 3_000L);
                }});
                // getAlarm(id) 定位：全字段读回
                assert rb.getAlarm(rid[1]) != null : "getAlarm 应定位存在条目";
                assert rb.getAlarm(rid[1]).id == rid[1] : "getAlarm id 读回";
                assert rb.getAlarm(rid[1]).level == AlarmLevel.CRITICAL : "getAlarm level 读回";
                assert "读回乙".equals(rb.getAlarm(rid[1]).message) : "getAlarm message 读回";
                assert rb.getAlarm(rid[1]).timestampMs == 1_000L : "getAlarm timestampMs 读回";
                assert !rb.getAlarm(rid[1]).acknowledged : "getAlarm acknowledged 初始 false";
                assert rb.getAlarm(999L) == null : "不存在 id 定位应 null";
                // isAcknowledged：确认前 false / 确认后 true / 不存在 id false（无操作口径）
                assert !rb.isAcknowledged(rid[0]) : "确认前 isAcknowledged 应 false";
                edt(new Runnable() { public void run() { rb.acknowledge(rid[0]); }});
                assert rb.isAcknowledged(rid[0]) : "确认后 isAcknowledged 应 true";
                assert !rb.isAcknowledged(rid[1]) : "未确认条目不受牵连";
                assert !rb.isAcknowledged(999L) : "不存在 id isAcknowledged 应 false";
                // getAlarms() 快照：条数 / 排序视图行序（未确认 CRITICAL→INFO→已确认）/ 防御性副本
                java.util.List<AstAlarmPanel.AlarmInfo> snap = rb.getAlarms();
                assert snap.size() == 3 : "getAlarms 条数应 3, got " + snap.size();
                assert snap.get(0).id == rid[1] : "行序 0 应未确认 CRITICAL";
                assert snap.get(1).id == rid[2] : "行序 1 应未确认 INFO";
                assert snap.get(2).id == rid[0] && snap.get(2).acknowledged : "行序 2 应已确认 WARNING 靠后";
                snap.clear();
                assert rb.getAlarms().size() == 3 : "getAlarms 应防御性快照（清外部副本不伤内部）";
                // 纯读回副作用面：确认转移后重排不误伤（计数与读回同源一致）
                assert rb.getAlarmCount() == 3 && rb.getUnacknowledgedCount() == 2 : "读回块前提计数";
                // removeAlarm 后读回消失
                final long rmId = rid[2];
                edt(new Runnable() { public void run() { rb.removeAlarm(rmId); }});
                assert rb.getAlarm(rmId) == null : "remove 后 getAlarm 应 null";
                assert !rb.isAcknowledged(rmId) : "remove 后 isAcknowledged 应 false";
                assert rb.getAlarms().size() == 2 : "remove 后 getAlarms 条数应 2, got " + rb.getAlarms().size();
            }

            // ---- ⑧ W6 批次 B 行点击钉（T4）：addRowClickListener——正钉（行体 Robot 左键
            //      单击 → 恰派发一次、行序与排序视图一致）；确认区反钉（行 0 右缘「确认」
            //      按钮区 → 不派发行点击且确认语义照旧）；滚动换算钉（10 条出滚动，视口
            //      下移 2 行后点 view 坐标行 9 → 行序仍准——view 坐标天然含滚动偏移）；
            //      拖拽反钉（press 后 ±40px release 不派发）。真窗（JFrame+pack 宿主，
            //      Wave5 T1 教训）+ Robot 原生点击（AstChart ⑬ 先例形态，经 AstHeatmap
            //      矩阵件共用 helper——本件非 AstChart 子类）；点击点全部由组件几何方法
            //      换算（不写死坐标）；finally 停泊光标（selfCheckParkCursor 纪律）。
            //      headless / Robot 不可用环境跳过（打印说明）。----
            if (!java.awt.GraphicsEnvironment.isHeadless()) {
                java.awt.Robot robot8 = null;
                try {
                    robot8 = new java.awt.Robot();
                } catch (java.awt.AWTException ex) {
                    System.out.println("AstAlarmPanel click pin skipped: Robot unavailable (" + ex + ")");
                }
                if (robot8 != null) {
                    boolean animPrev8 = Animator.isAnimationsEnabled();
                    javax.swing.JFrame pinFrame8 = null;
                    javax.swing.JFrame pinFrame8b = null;
                    try {
                        Animator.setAnimationsEnabled(false); // 呼吸停——排序/几何确定
                        robot8.setAutoDelay(40);
                        final AstAlarmPanel pin = new AstAlarmPanel();
                        created.add(pin);
                        edt(new Runnable() { public void run() {
                            pin.addAlarm(AlarmLevel.INFO, "巡检提示", 1_000L);
                            pin.addAlarm(AlarmLevel.WARNING, "温度超限", 2_000L);
                            pin.addAlarm(AlarmLevel.CRITICAL, "真空度异常", 3_000L);
                        }});
                        // 排序：未确认 CRITICAL(行0)/WARNING(行1)/INFO(行2)
                        pinFrame8 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                        for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                        assert pin.isShowing() : "⑧ 宿主窗应完成显示";
                        robot8.waitForIdle();
                        for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); sleep(20); } // 首轮屏上 paint 沉降
                        final java.util.List<Integer> hits8 = java.util.Collections.synchronizedList(
                                new ArrayList<Integer>());
                        final java.util.function.Consumer<Integer> held8 =
                                new java.util.function.Consumer<Integer>() {
                                    public void accept(Integer row) { hits8.add(row); }
                                };
                        pin.addRowClickListener(held8); // 强持有（局部 final 保命——A5）
                        // 正钉：行 1 消息区左端（view 坐标）左键单击 → 恰派发一次、行序 1
                        final int msgX8 = BAR_W + TEXT_PAD + 4;
                        final int row1Y8 = ROW_H + ROW_H / 2;
                        assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin.view, msgX8, row1Y8,
                                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                                : "⑧ 正钉 Robot 点击应执行";
                        for (int i = 0; i < 25 && hits8.size() < 1; i++) { AstChart.pumpEdt(); sleep(20); }
                        assert hits8.size() == 1 : "⑧ 正钉：行点击应恰派发一次, got " + hits8.size();
                        assert hits8.get(0).intValue() == 1
                                : "⑧ 正钉：行序应与排序视图一致（1）, got " + hits8.get(0);
                        // 确认区反钉：行 0（未确认 CRITICAL）右缘「确认」按钮区中心 → 不派发
                        //     行点击，且确认语义照旧（未确认数 3→2）
                        Rectangle ack8 = pin.ackRectInView(0);
                        assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin.view,
                                ack8.x + ack8.width / 2, ack8.y + ack8.height / 2,
                                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                                : "⑧ 确认区反钉 Robot 点击应执行";
                        for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                        assert hits8.size() == 1 : "⑧ 确认区反钉：确认按钮区不应派发行点击, got " + hits8.size();
                        assert pin.getUnacknowledgedCount() == 2
                                : "⑧ 确认区反钉：确认语义应照旧（未确认 3→2）, got " + pin.getUnacknowledgedCount();
                        // 拖拽反钉：行 2 press 后拖出 40px 再 release → 不派发
                        assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin.view, msgX8, 2 * ROW_H + ROW_H / 2,
                                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 40, 0)
                                : "⑧ 拖拽反钉 Robot 拖拽应执行";
                        for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                        assert hits8.size() == 1 : "⑧ 拖拽反钉：拖拽释放不应派发, got " + hits8.size();

                        // 滚动换算钉：10 条 INFO（超出 MAX_VISIBLE_ROWS=8 出滚动），视口
                        //     下移 2 行后点 view 坐标行 9 → 派发 9（view 坐标经 getLocationOnScreen
                        //     换算天然含滚动偏移——行序换算仍准）
                        final AstAlarmPanel pin2 = new AstAlarmPanel();
                        created.add(pin2);
                        edt(new Runnable() { public void run() {
                            for (int k = 1; k <= 10; k++) pin2.addAlarm(AlarmLevel.INFO, "条目" + k, k * 1000L);
                        }});
                        pinFrame8b = AstHeatmap.selfCheckMatrixHostFrame(pin2);
                        for (int i = 0; i < 20 && !pin2.isShowing(); i++) AstChart.pumpEdt();
                        assert pin2.isShowing() : "⑧ 滚动钉宿主窗应完成显示";
                        robot8.waitForIdle();
                        for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); sleep(20); }
                        assert pin2.view.getPreferredSize().height == 10 * ROW_H : "⑧ 前置：10 条出滚动";
                        final java.util.List<Integer> hits8b = java.util.Collections.synchronizedList(
                                new ArrayList<Integer>());
                        final java.util.function.Consumer<Integer> held8b =
                                new java.util.function.Consumer<Integer>() {
                                    public void accept(Integer row) { hits8b.add(row); }
                                };
                        pin2.addRowClickListener(held8b);
                        edt(new Runnable() { public void run() {
                            pin2.scroll.getViewport().setViewPosition(new Point(0, 2 * ROW_H));
                        }});
                        robot8.waitForIdle();
                        assert AstHeatmap.selfCheckMatrixRobotClick(robot8, pin2.view, msgX8, 9 * ROW_H + ROW_H / 2,
                                java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                                : "⑧ 滚动钉 Robot 点击应执行";
                        for (int i = 0; i < 25 && hits8b.size() < 1; i++) { AstChart.pumpEdt(); sleep(20); }
                        assert hits8b.size() == 1 && hits8b.get(0).intValue() == 9
                                : "⑧ 滚动钉：滚动后行序换算应仍准（9）, got " + hits8b;
                    } finally {
                        if (pinFrame8 != null) {
                            AstChart.selfCheckParkCursor(robot8, pinFrame8); // 停泊纪律（AstChart ⑬）
                            pinFrame8.dispose();
                        }
                        if (pinFrame8b != null) {
                            AstChart.selfCheckParkCursor(robot8, pinFrame8b);
                            pinFrame8b.dispose();
                        }
                        Animator.setAnimationsEnabled(animPrev8);
                    }
                }
            }

            System.out.println("AstAlarmPanel self-check OK");
        } finally {
            // ---- ⑺ 收尾：强制停止全部呼吸循环（Timeline 教训：goLoop 不停 → JVM 挂住）----
            for (AstAlarmPanel p : created) p.stopBreathingNow();
            Animator.setAnimationsEnabled(animSaved);
        }
    }

    /** 生命周期回调计数器。 */
    private static final class Counter implements AlarmListener {
        int add;
        int ack;
        int remove;
        @Override public void onAdd(long alarmId, AlarmLevel level) { add++; }
        @Override public void onAcknowledge(long alarmId, AlarmLevel level) { ack++; }
        @Override public void onRemove(long alarmId, AlarmLevel level) { remove++; }
    }

    /** EDT 直驱状态变更（AstScanField.commitVia 口径：呼吸/时钟回调均在 EDT，主线程经 invokeAndWait）。 */
    private static void edt(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    /** IAE 断言助手：应抛且消息含指定片段。 */
    private static void expectIae(Runnable r, String expectContains) {
        boolean threw = false;
        try {
            r.run();
        } catch (IllegalArgumentException e) {
            threw = e.getMessage() != null && e.getMessage().contains(expectContains);
        }
        assert threw : "应抛 IAE 且消息含 [" + expectContains + "]";
    }

    /** 呼吸停止有界轮询（loopStopAtCycleBreak 在一个周期边界内停；禁止固定 sleep 断言）。 */
    private static void waitForBreathingStop(AstAlarmPanel p, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (p.isBreathing() && System.currentTimeMillis() < deadline) sleep(40);
        assert !p.isBreathing() : "呼吸应在周期边界内停止（" + timeoutMs + "ms 有界轮询超时）";
    }

    /** 排序视图 id 序（自检断言用）。 */
    private static List<Long> orderIds(AstAlarmPanel p) {
        List<Long> out = new ArrayList<Long>();
        for (Entry e : p.viewOrder) out.add(e.id);
        return out;
    }

    /**
     * 定尺寸并完成布局（离屏渲染前置）。注意：无 peer 的 Container.validate()
     * 不做布局（HotSpot 源码 validate() 仅在 displayable 时生效）——递归
     * doLayout 让 BorderLayout/ScrollPaneLayout/ViewportLayout 全链就位
     * （scroll → viewport → view），子组件 bounds/origin 确定后像素探针才可用。
     */
    private static void sizeAndValidate(AstAlarmPanel p, int w, int h) {
        p.setSize(w, h);
        p.doLayout();
        layoutTree(p);
    }

    /** 递归完成子树布局（父级 doLayout 已定子级 bounds，子级再各自布局内部）。 */
    private static void layoutTree(java.awt.Container c) {
        for (int i = 0; i < c.getComponentCount(); i++) {
            java.awt.Component ch = c.getComponent(i);
            ch.doLayout();
            if (ch instanceof java.awt.Container) layoutTree((java.awt.Container) ch);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- 像素探针（AstDescriptions 同式） ----

    /** 离屏渲染。 */
    private static BufferedImage render(AstAlarmPanel p) {
        BufferedImage bi = new BufferedImage(Math.max(1, p.getWidth()), Math.max(1, p.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            p.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** 区域内是否存在指定色像素（容差 tol；纯色 fillRect/fillRoundRect 内部探针）。 */
    private static boolean hasColorIn(BufferedImage img, Rectangle r, Color c, int tol) {
        for (int y = Math.max(0, r.y); y < Math.min(img.getHeight(), r.y + r.height); y++) {
            for (int x = Math.max(0, r.x); x < Math.min(img.getWidth(), r.x + r.width); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= tol
                        && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= tol
                        && Math.abs((p & 0xFF) - c.getBlue()) <= tol) return true;
            }
        }
        return false;
    }

    /** 区域内是否存在深色文本墨迹（maxRGB&lt;150；浅色主题文字探针）。 */
    private static boolean anyDarkInk(BufferedImage img, Rectangle r) {
        for (int y = Math.max(0, r.y); y < Math.min(img.getHeight(), r.y + r.height); y++) {
            for (int x = Math.max(0, r.x); x < Math.min(img.getWidth(), r.x + r.width); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                int mx = Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF));
                if (mx < 150) return true;
            }
        }
        return false;
    }

    /** 自检入口（run-checks.bat/build.bat 挂项）。 */
    public static void main(String[] args) {
        new AstAlarmPanel().selfCheck();
    }
}
