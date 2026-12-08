package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.AnimationManager;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * 日期选择器 — Element UI DatePicker 的 Java 实现。
 * 点击输入框弹出日历卡片，支持月份切换、今日高亮、选中日期；
 * W12-T4 起支持粒度面板（{@link #setPickerType(PickerType)}：月/年/周）与
 * 触发框直输（{@link #setEditable(boolean)}，ENTER 经 setFormValue 通道解析落值）。
 *
 * 单值用法：
 *   AstDatePicker dp = new AstDatePicker();
 *   dp.setDate(LocalDate.of(2026, 8, 21));
 *   dp.addDateChangeListener(date -&gt; System.out.println("选中: " + date));
 *
 * 区间模式（日期范围选择）：
 *   AstDatePicker rp = new AstDatePicker();
 *   rp.setRangeMode(true);
 *   rp.setDateRange(LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 20));  // end&lt;start 自动交换
 *   LocalDate[] range = rp.getDateRange();                                 // {start, end}
 *
 * 粒度（W12-T4，单值通道）：
 *   AstDatePicker mp = new AstDatePicker();
 *   mp.setPickerType(AstDatePicker.PickerType.MONTH);   // 月面板，值 "YYYY-MM"
 *   mp.setPickerType(AstDatePicker.PickerType.YEAR);    // 年面板（12 年跨段），值 "yyyy"
 *   mp.setPickerType(AstDatePicker.PickerType.WEEK);    // 周面板（ISO 周行），值 "YYYY-Www"
 *   mp.setEditable(true);                               // 直输：ENTER 经 setFormValue 解析落值
 *
 * 设计：
 *  - 触发框：AstButton 风格，显示 YYYY-MM-DD（区间模式显示 "start  至  end"，未选侧显示 placeholder）。
 *    悬停时触发框描边淡入到 primary 派生墨（"boxHover" 通道，180ms，Wave3 ⑥ 起 ≥3:1——原生
 *    primary 对白底 2.78:1），与 AstInput 的 hover 观感一致。
 *  - 弹层：单值模式一块日历面板；区间模式左右并排两块（左=起始月，右=起始月+1），各自独立翻月。
 *    日期格（日历面板）有独立 hover 反馈：悬停格淡入 fillBase 灰底（"dayHover" 通道，120ms；
 *    S-13 月历视觉语言统一——与 AstCalendar 的 hover 同语）。
 *  - 区间选取：点击-点击——第一次点设 start，第二次点设 end（end&lt;start 自动交换），两者都选后再点开启新一轮。
 *    联动高亮：start/end 实心 PRIMARY 底白字；两者之间的日期浅 PRIMARY 底纹（TEXT_PRIMARY 文字，做 AA 断言）；
 *    未选 end 时悬浮某天预览 [start, hover] 区间。其他月份用静音灰（豁免对比度）；
 *    A2 起禁用日（setDisabledDate）用 textRegular（AA 断言覆盖）。
 *  - 单值选中（S-2 修复）：选中日与区间端点同一视觉语言——实心 endpointBg 圆角块（arc 4，内缩 2px）+ 白字。
 *  - 表单值契约：{@link #getFormValue()} 始终用机器格式 "start~end"（ASCII 波浪号），
 *    仅**显示**用 locale 键分隔符（zh「至」/ en "to"，批 2 key 化）；{@link #setFormValue(String)}
 *    兼容 "~"、显示分隔符（随 locale）与「至」。
 */
public class AstDatePicker extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    private LocalDate selectedDate;
    // 区间模式状态
    private boolean rangeMode = false;
    /** W3-3 键盘激活日（单值模式弹层键位游标；null = 未启用/已关闭）。 */
    LocalDate kbdActiveDay;
    private LocalDate startDate, endDate;
    private boolean startSelected = false, endSelected = false;
    private LocalDate hoverDate = null;
    /** 区间弹层会话期间冻结的触发框首选尺寸（null = 未冻结；单值模式永不冻结）。
     *  作用见 {@link #freezeRangePrefForSession()}。 */
    private Dimension rangeFrozenPref;

    private String placeholder = AstMessages.get("datepicker.placeholder"); // i18n 批 2 key 化
    private Consumer<LocalDate> dateChangeListener;
    /** A5：日期变化多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<LocalDate>> dateChangeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<LocalDate>>();
    private final AstButton invoker;
    private final AnimatedPopup popup;
    private final CalendarPanel calendarPanel;   // 单值模式面板
    private CalendarPanel leftPanel, rightPanel; // 区间模式左右面板（在 RangePanel 内创建）
    private boolean open;
    private boolean invalid = false;

    // --- 尺寸档位（对齐 Element UI，与 AstInput 一致）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private int tier = SIZE_DEFAULT;

    /** 星期表头键序（i18n 批 2：calendar.weekday.* 7 键，与 AstCalendar/AstCalendarHeatmap 共用；
     *  键槽与文案分离——绘制时现取，V1 语义下切 locale 后重绘即生效，避免 static final 快照固化语言）。 */
    private static final String[] WEEKDAY_KEYS = {
        "calendar.weekday.sun", "calendar.weekday.mon", "calendar.weekday.tue", "calendar.weekday.wed",
        "calendar.weekday.thu", "calendar.weekday.fri", "calendar.weekday.sat",
    };

    /** 星期表头文案（按列下标 0=周日..6=周六 现取）。 */
    private static String weekdayLabel(int i) { return AstMessages.get(WEEKDAY_KEYS[i]); }
    private static final int CELL_W = 36;
    private static final int CELL_H = 32;
    private static final int CAL_W = CELL_W * 7 + 16; // 7 cols + padding
    private static final int HEADER_H = 40;
    /** 星期行高（S-13 统一：24，与 AstCalendar 星期行高一致；原 28 不在任何一套月历参数里） */
    private static final int WEEKDAY_H = 24;
    /** 底部「点击今天」栏高度：与 handleClick 的命中条带（footerTopY..footerTopY+FOOTER_H）一致。 */
    private static final int FOOTER_H = 24;

    /** 底部栏顶端 Y（绘制 / 点击命中 / 自检断言共用，避免多套公式漂移）。 */
    static int footerTopY() { return HEADER_H + WEEKDAY_H + CELL_H * 6 + 4; }

    /** 底部栏文字基线 Y（绘制 / 自检断言共用）：在底栏条带内垂直居中，保证 ascent+descent 都在面板内。 */
    static int footerBaselineY(FontMetrics ffm) { return footerTopY() + (FOOTER_H - ffm.getHeight()) / 2 + ffm.getAscent(); }

    /** 触发框 hover 描边动画通道名。 */
    private static final String BOX_HOVER = "boxHover";
    /** 日历格 hover 底纹动画通道名（由各 CalendarPanel 自己的 AnimationManager 持有）。 */
    private static final String DAY_HOVER = "dayHover";
    /** 区间**显示**分隔符（两侧留空以拉开两个日期的视觉距离）。
     *  i18n 批 2 key 化（datepicker.range.separator）：包值整串取用（含两侧空格，勿自行拼），
     *  现取随 locale。 */
    private static String rangeSepDisplay() { return AstMessages.get("datepicker.range.separator"); }
    /** 区间**表单值**分隔符，始终用 ASCII 波浪号，保证机器可解析。 */
    private static final String RANGE_SEP_VALUE = "~";

    /**
     * 构造一个未选中日期的日期选择器。
     * 表单场景下不应默认填充为今天。
     */
    public AstDatePicker() { this(null); }

    /**
     * 使用指定初始日期构造日期选择器。
     *
     * @param initial 初始选中日期；传 null 表示未选中（空），常用于表单字段
     */
    public AstDatePicker(LocalDate initial) {
        this.selectedDate = initial;
        this.invoker = new AstButton((initial == null ? placeholder : formatDate(initial)), AstButton.Type.DEFAULT, false);
        invoker.setIcon(new AstIcon(AstIcon.Type.CALENDAR));
        this.popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() { public void run() { onPopupClosed(); }});
        // 外部点击关闭走 AnimatedPopup 内置机制（默认开启）：其判定已按「按下点是否落在
        // 弹层 bounds 内」几何判定（修复了快照动画期间把点弹层误判为外部点击的问题），
        // 无需再自管监听。触发框上的按下被内置 invoker 豁免，交给 {@link #toggle()}。
        this.calendarPanel = new CalendarPanel(initial);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        this.invoker.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { toggle(); }});
        // 触发框 hover：描边淡入淡出到 primary 派生墨 ≥3:1（"boxHover" 通道，Wave3 ⑥）。
        // 叶子悬停接力（HoverRelay，2026-11-28）挂在 this 上：JDK 只把 enter/exit 发给光标下最深的
        // 叶子、不发给祖先——触发器（AstButton，或 setEditable(true) 后替换上的 AstInput 及其内层
        // 文本域）才是叶子。监听原只装在按钮触发器上，切到可编辑模式后监听留在已摘下的组件上，
        // 外框 hover 描边永不出现；接力对两种触发器一视同仁。
        HoverRelay.track(this, new HoverRelay.Host() {
            @Override public void descendantEntered() { boxHover(true); }
            @Override public void descendantExited()  { boxHover(false); }
        });
        setLayout(new BorderLayout());
        add(invoker, BorderLayout.CENTER);
        applyTier();
    }

    /** 驱动触发框 hover 动画（只影响描边可见度，不参与布局）。 */
    private void boxHover(boolean on) {
        float cur = anim.getProgress(BOX_HOVER);
        float target = on && isEnabled() ? 1f : 0f;
        if (cur == target) return;
        anim.goTo(BOX_HOVER, target);
    }

    /** 触发框 hover 描边进度 [0,1]；0 = 完全无描边，静止态观感与历史版本一致。 */
    float boxHoverProgress() { return anim.getProgress(BOX_HOVER); }

    /**
     * 触发框 hover 描边：必须画在子组件（invoker）**之上**，所以覆写 {@code paint} 而不是
     * {@code paintComponent}（后者先于 paintChildren 执行，会被 invoker 完全盖住）。
     * 描边矩形按 insets 内缩，与 invoker 的圆角外框对齐（setInvalid 会给本组件加 1px 边框）。
     */
    @Override public void paint(Graphics g) {
        super.paint(g);
        float hp = boxHoverProgress();
        if (hp <= 0.01f) return;
        Graphics2D g2 = createGraphics(g);
        Insets in = getInsets();
        int w = getWidth() - in.left - in.right;
        int h = getHeight() - in.top - in.bottom;
        if (w <= 2 || h <= 2) { g2.dispose(); return; }
        // Wave3 ⑥：hover 末态描边不能以原生 primary 收尾（对白底 2.78:1 不达 1.4.11）——
        // primary 派生墨 ≥3:1（AstTimePicker.hoverInk 同款）
        Color p = org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
        int alpha = Math.round(255 * Math.min(1f, hp));
        g2.setColor(new Color(p.getRed(), p.getGreen(), p.getBlue(), alpha));
        g2.setStroke(new BasicStroke(1f));
        float arc = theme().getRadiusBase() * 2f;
        g2.draw(new RoundRectangle2D.Float(in.left + 0.5f, in.top + 0.5f, w - 1f, h - 1f, arc, arc));
        g2.dispose();
    }

    /**
     * 初始化：注册触发框 hover 过渡通道（fast 档）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(BOX_HOVER, theme().getAnimFast(), Easing::easeInOut); // S-10：触发框 hover=fast（原 180）
    }

    // ===================== 区间模式 API =====================

    /**
     * 设置是否启用区间模式（日期范围选择）。
     * 启用时会重置已选日期。
     *
     * @param on true 启用区间模式，false 禁用
     */
    public void setRangeMode(boolean on) {
        this.rangeMode = on;
        if (on) { startSelected = false; endSelected = false; startDate = null; endDate = null; hoverDate = null; }
        updateInvokerText();
        repaintPanels();
    }

    /**
     * 查询当前是否为区间模式。
     *
     * @return true 表示区间模式
     */
    public boolean isRangeMode() { return rangeMode; }

    /**
     * 设置区间模式下的日期范围。如果 end 早于 start 会自动交换。
     *
     * @param start 起始日期
     * @param end   结束日期
     * @throws IllegalStateException 如果未启用区间模式
     * @throws IllegalArgumentException 如果 start 或 end 为 null
     */
    public void setDateRange(LocalDate start, LocalDate end) {
        if (!rangeMode) throw new IllegalStateException("setDateRange 需先 setRangeMode(true)");
        if (start == null || end == null) throw new IllegalArgumentException("start/end must not be null");
        LocalDate s = start, e = end;
        if (s.isAfter(e)) { LocalDate t = s; s = e; e = t; } // 自动交换保证 start<=end
        this.startDate = s; this.endDate = e; startSelected = true; endSelected = true; hoverDate = null;
        updateInvokerText();
        repaintPanels();
    }

    /**
     * 获取当前区间模式下选中的日期范围。
     *
     * @return 包含 [start, end] 的 LocalDate 数组
     * @throws IllegalStateException 如果未启用区间模式
     */
    public LocalDate[] getDateRange() {
        if (!rangeMode) throw new IllegalStateException("getDateRange 需先 setRangeMode(true)");
        return new LocalDate[]{ startDate, endDate };
    }

    // ==================== 区间快捷选项（W1-2） ====================

    /** 快捷选项列表（null = 无快捷列；仅区间弹层渲染，单值模式静默忽略——V1 边界）。 */
    private DateShortcut[] shortcuts;

    /**
     * 设置区间弹层左侧快捷选项列（点击 = 按点击时刻求值并选定区间 + 关闭弹层，spec 2026-10-26-w1-batch）。
     * <p>仅区间模式生效；单值模式下设置不报错、不渲染。</p>
     *
     * @param list 快捷选项（可变参数）
     * @throws IllegalArgumentException list 为 null 或含 null 元素
     */
    public void setShortcuts(DateShortcut... list) {
        if (list == null) throw new IllegalArgumentException("shortcuts must not be null");
        for (DateShortcut s : list) {
            if (s == null) throw new IllegalArgumentException("shortcut element must not be null");
        }
        this.shortcuts = (list.length == 0) ? null : list.clone();
        if (open && rangeMode) hideDatePicker();   // 打开态改列表：先收起，下次打开按新列表重建（弹层内容随 show 构建）
    }

    /**
     * 获取当前快捷选项（拷贝；未设置返回空数组）。
     *
     * @return 快捷选项数组
     */
    public DateShortcut[] getShortcuts() {
        return shortcuts == null ? new DateShortcut[0] : shortcuts.clone();
    }

    /**
     * 快捷选项（W1-2）：展示文案 + 区间供给器。<b>取值在点击时求值</b>——「近 7 天」相对
     * 点击日而非构造日；预设六工厂文案走 i18n（datepicker.shortcut.*）。
     */
    public static final class DateShortcut {
        private final String label;
        private final Supplier<LocalDate[]> rangeSupplier;

        private DateShortcut(String label, Supplier<LocalDate[]> supplier) {
            if (label == null || label.trim().isEmpty()) throw new IllegalArgumentException("label must not be blank");
            if (supplier == null) throw new IllegalArgumentException("range supplier must not be null");
            this.label = label;
            this.rangeSupplier = supplier;
        }

        /**
         * 自定义快捷项。
         *
         * @param label    展示文案（空串/空白 IAE）
         * @param supplier 区间供给器，点击时调用，须返回非 null 的 {start, end}
         * @return 快捷项
         * @throws IllegalArgumentException label 空白或 supplier 为 null
         */
        public static DateShortcut of(String label, Supplier<LocalDate[]> supplier) {
            return new DateShortcut(label, supplier);
        }

        /** 今天（[今日, 今日]）。 */
        public static DateShortcut today() {
            return new DateShortcut(AstMessages.get("datepicker.shortcut.today"),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() { LocalDate t = LocalDate.now(); return new LocalDate[]{t, t}; } });
        }

        /** 昨天（[昨日, 昨日]）。 */
        public static DateShortcut yesterday() {
            return new DateShortcut(AstMessages.get("datepicker.shortcut.yesterday"),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() { LocalDate y = LocalDate.now().minusDays(1); return new LocalDate[]{y, y}; } });
        }

        /**
         * 最近 N 天（[今日-(N-1), 今日]，含今日共 N 天）。
         *
         * @param n 天数（≥1）
         * @return 快捷项
         * @throws IllegalArgumentException n &lt; 1
         */
        public static DateShortcut lastNDays(final int n) {
            if (n < 1) throw new IllegalArgumentException("n must be >= 1, got " + n);
            return new DateShortcut(AstMessages.getFmt("datepicker.shortcut.last-n-days", n),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() {
                        LocalDate t = LocalDate.now(); return new LocalDate[]{t.minusDays(n - 1), t};
                    } });
        }

        /** 本周（[周一, 周日]，ISO 周）。 */
        public static DateShortcut thisWeek() {
            return new DateShortcut(AstMessages.get("datepicker.shortcut.this-week"),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() {
                        LocalDate t = LocalDate.now();
                        return new LocalDate[]{t.minusDays(t.getDayOfWeek().getValue() - 1), t.plusDays(7 - t.getDayOfWeek().getValue())};
                    } });
        }

        /** 本月（[1 日, 月末]）。 */
        public static DateShortcut thisMonth() {
            return new DateShortcut(AstMessages.get("datepicker.shortcut.this-month"),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() {
                        LocalDate t = LocalDate.now();
                        return new LocalDate[]{t.withDayOfMonth(1), t.withDayOfMonth(t.lengthOfMonth())};
                    } });
        }

        /** 本年（[1 月 1 日, 12 月 31 日]）。 */
        public static DateShortcut thisYear() {
            return new DateShortcut(AstMessages.get("datepicker.shortcut.this-year"),
                    new Supplier<LocalDate[]>() { public LocalDate[] get() {
                        LocalDate t = LocalDate.now();
                        return new LocalDate[]{t.withDayOfYear(1), t.withDayOfYear(t.lengthOfYear())};
                    } });
        }

        /** 展示文案。 */
        String label() { return label; }

        /**
         * 点击时求值区间（防御校验）。
         *
         * @return {start, end}
         * @throws IllegalArgumentException supplier 返回 null / 长度非 2 / 含 null
         */
        LocalDate[] range() {
            LocalDate[] r = rangeSupplier.get();
            if (r == null || r.length != 2 || r[0] == null || r[1] == null) {
                throw new IllegalArgumentException("shortcut range supplier must return [start, end] non-null, got " + java.util.Arrays.toString(r));
            }
            return r;
        }
    }

    /**
     * 判断指定日期是否在当前区间内（含端点由 isEndpoint 单独判断）。
     * 用于行为级测试。
     *
     * @param d 要判断的日期
     * @return true 表示在区间内
     */
    boolean inRange(LocalDate d) {
        if (!rangeMode || !startSelected) return false;
        LocalDate s = startDate;
        LocalDate e = endSelected ? endDate : hoverDate;
        if (e == null) return false;
        LocalDate lo = s.isBefore(e) ? s : e;
        LocalDate hi = s.isAfter(e) ? s : e;
        return !d.isBefore(lo) && !d.isAfter(hi);
    }

    /**
     * 判断指定日期是否为区间端点（start 或 end）。
     * 用于行为级测试。
     *
     * @param d 要判断的日期
     * @return true 表示是端点
     */
    boolean isEndpoint(LocalDate d) {
        if (!rangeMode) return false;
        if (startSelected && d.equals(startDate)) return true;
        if (endSelected && d.equals(endDate)) return true;
        return false;
    }

    // ===================== W12-T4 粒度（PickerType） =====================

    /**
     * 选择粒度（W12-T4）：单值模式面板与值序列化随粒度变化。
     * <ul>
     *   <li>{@link #DAY} —— 日面板（默认，行为零破坏），值 "YYYY-MM-DD"</li>
     *   <li>{@link #MONTH} —— 月面板（12 格年网格），值 "YYYY-MM"</li>
     *   <li>{@link #YEAR} —— 年面板（12 格跨段网格），值 "yyyy"</li>
     *   <li>{@link #WEEK} —— 周面板（日网格 + ISO 周数列，周行点击整周选定），
     *       值 ISO "YYYY-Www"（weekBasedYear + weekOfWeekBasedYear）</li>
     * </ul>
     */
    public enum PickerType { DAY, MONTH, YEAR, WEEK }

    /** 当前粒度（默认 DAY 零破坏）。 */
    private PickerType pickerType = PickerType.DAY;
    /** MONTH 面板（show 期间非 null；自检探针）。 */
    MonthPanel monthPanel;
    /** YEAR 面板（show 期间非 null；自检探针）。 */
    YearPanel yearPanel;
    /** WEEK 面板（show 期间非 null；自检探针）。 */
    WeekPanel weekPanel;
    /** 周面板左侧 ISO 周数列宽（px）。 */
    static final int WEEK_COL_W = 30;

    /**
     * 设置选择粒度（W12-T4）：面板、键盘形态与值序列化随粒度变化。
     * <p><b>既有选中不丢</b>（最小破坏）：切换粒度保留当前选中 {@link LocalDate}，
     * 仅显示/表单值序列化按新粒度重新格式化（如 2026-08-21 在 MONTH 下读作 "2026-08"）。
     * 开着的弹层立即收起（下次打开按新粒度装配面板）。粒度仅作用于单值通道——
     * 区间模式设置后对表单值/面板无影响（javadoc 写死）。</p>
     *
     * @param type 粒度，不能为 null
     * @throws IllegalArgumentException 如果 type 为 null
     */
    public void setPickerType(PickerType type) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        this.pickerType = type;
        updateInvokerText();
        repaintPanels();
        if (open) hideDatePicker();   // 下次打开按新粒度装配面板
    }

    /**
     * @return 当前粒度（默认 {@link PickerType#DAY}）
     */
    public PickerType getPickerType() { return pickerType; }

    /**
     * 按当前粒度格式化选中值（getFormValue 单值通道与触发框显示共用同一公式）：
     * DAY "YYYY-MM-DD" / MONTH "YYYY-MM" / YEAR "yyyy" / WEEK ISO "YYYY-Www"。
     *
     * @param d 代表日（非 null）
     * @return 粒度序列化串
     */
    private String formatValue(LocalDate d) {
        switch (pickerType) {
            case MONTH:
                return String.format("%04d-%02d", d.getYear(), d.getMonthValue());
            case YEAR:
                return String.format("%04d", d.getYear());
            case WEEK:
                java.time.temporal.WeekFields wf = java.time.temporal.WeekFields.ISO;
                return String.format("%04d-W%02d", d.get(wf.weekBasedYear()), d.get(wf.weekOfWeekBasedYear()));
            default:
                return formatDate(d);
        }
    }

    // ===================== 单值 API =====================

    /**
     * 设置选中的日期。
     *
     * @param date 要选中的日期，不能为 null
     * @throws IllegalArgumentException 如果 date 为 null
     */
    public void setDate(LocalDate date) {
        if (date == null) throw new IllegalArgumentException("date must not be null");
        this.selectedDate = date;
        this.calendarPanel.viewMonth = date.withDayOfMonth(1);
        updateInvokerText();
        repaintPanels();
    }

    /**
     * 获取当前选中的日期。
     *
     * @return 选中的日期
     * @throws IllegalStateException 如果处于区间模式（应使用 {@link #getDateRange()}）
     */
    public LocalDate getDate() {
        if (rangeMode) throw new IllegalStateException("区间模式下请用 getDateRange()");
        return selectedDate;
    }

    /**
     * 清除选中的日期。区间模式下重置所有区间状态。
     */
    public void clear() {
        if (rangeMode) { startSelected = false; endSelected = false; startDate = null; endDate = null; hoverDate = null; }
        else { this.selectedDate = null; }
        updateInvokerText();
        repaintPanels();
    }

    /**
     * 获取表单值。单值模式按粒度返回：DAY "YYYY-MM-DD" / MONTH "YYYY-MM" /
     * YEAR "yyyy" / WEEK ISO "YYYY-Www"；区间模式返回 "start~end"（不受粒度影响）。
     *
     * @return 表单值字符串，未选中时返回空字符串
     */
    @Override public String getFormValue() {
        if (rangeMode) {
            if (!startSelected) return "";
            if (!endSelected) return formatDate(startDate) + RANGE_SEP_VALUE;
            return formatDate(startDate) + RANGE_SEP_VALUE + formatDate(endDate);
        }
        return selectedDate == null ? "" : formatValue(selectedDate);
    }
    /**
     * 设置表单值。单值模式按粒度解析：DAY "YYYY-MM-DD"、MONTH "YYYY-MM"（落该月 1 日）、
     * YEAR "yyyy"（落 1 月 1 日）、WEEK ISO "YYYY-Www"（落该周代表日）；解析失败 → 清空
     * （原通道口径）。区间模式支持 "~"、显示分隔符（随 locale）或「至」（不受粒度影响）。
     *
     * @param v 表单值字符串，null 或空字符串表示清除
     */
    @Override public void setFormValue(String v) {
        if (v == null || v.isEmpty()) { clear(); return; }
        if (rangeMode) {
            // 显示用 locale 键分隔符（批 2 key 化）、表单值用 "~"：机器格式与当前显示
            // 分隔符都要能回填（en 显示 "  to  " 时回填显示文案不断链——审查 R1）；
            // 同时容忍显示态两侧的空白
            String disp = rangeSepDisplay();
            String norm = (v.indexOf('至') >= 0 ? v.replace('至', '~') : v);
            if (!disp.isEmpty() && norm.indexOf(disp) >= 0) norm = norm.replace(disp, "~");
            String[] parts = norm.split("~");
            try {
                LocalDate s = LocalDate.parse(parts[0].trim());
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    LocalDate e = LocalDate.parse(parts[1].trim());
                    setDateRange(s, e);
                } else {
                    startDate = s; startSelected = true; endSelected = false; endDate = null; hoverDate = null;
                    updateInvokerText(); repaintPanels();
                }
            } catch (Exception e) { clear(); }
            return;
        }
        try {
            switch (pickerType) {
                case MONTH:
                    setDate(java.time.YearMonth.parse(v.trim()).atDay(1));
                    break;
                case YEAR:
                    setDate(LocalDate.of(Integer.parseInt(v.trim()), 1, 1));
                    break;
                case WEEK: {
                    String[] pp = v.trim().split("-W");
                    int y = Integer.parseInt(pp[0].trim());
                    int w = Integer.parseInt(pp[1].trim());
                    java.time.temporal.WeekFields wf = java.time.temporal.WeekFields.ISO;
                    // 1 月 4 日恒在 ISO 周 1：以它为锚改周字段，保留锚的星期序（周代表日任意日可）
                    setDate(LocalDate.of(y, 1, 4).with(wf.weekBasedYear(), y).with(wf.weekOfWeekBasedYear(), w));
                    break;
                }
                default:
                    setDate(LocalDate.parse(v.trim()));
                    break;
            }
        } catch (Exception e) { clear(); }
    }
    /**
     * 设置无效状态（表单校验失败）。显示红色边框（danger 派生墨——Wave3 ⑥：对 fillBlank
     * ≥3:1（1.4.11），原生 danger 对白底 2.90:1 不达标，输入族 invalidInk 同口径）。
     *
     * @param inv true 为无效状态，false 为正常状态
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        setBorder(inv ? BorderFactory.createLineBorder(invalidInk(), 1) : null);
        repaint();
    }

    /**
     * invalid 边框 ink（Wave3 ⑥，S2 输入族 invalidInk 同口径）：danger 派生到对
     * fillBlank ≥3.0:1（原生 danger light 2.90:1 临界不达标；dark 原色达标原样返回）。
     */
    private Color invalidInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 设置尺寸档位（对齐 Element UI）。触发框高度由 invoker(AstButton) 档位驱动。
     *
     * @param t 尺寸档位：{@link #SIZE_LARGE}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 如果档位无效
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        applyTier();
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    private void applyTier() {
        invoker.setSize(tier);
        if (editor != null) editor.setSize(tier);   // W12-T4：直输编辑框同档位
    }

    /**
     * 设置占位文字（未选中时显示）。
     *
     * @param s 占位文字，不能为 null
     * @throws IllegalArgumentException 如果 s 为 null
     */
    public void setPlaceholder(String s) {
        if (s == null) throw new IllegalArgumentException("placeholder must not be null");
        this.placeholder = s;
        updateInvokerText();
    }

    /**
     * 设置日期变化监听器。单值模式在选中日期时触发，区间模式在两端都选中时触发。
     *
     * @param l 监听器，接收选中的日期，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addDateChangeListener} /
     *     {@link #removeDateChangeListener}。
     */
    @Deprecated
    public void setDateChangeListener(Consumer<LocalDate> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.dateChangeListener = l;
    }

    /** A5：注册日期变化监听（多播，注册序触发；仅用户交互路径回调，程序写值不广播——A2 口径不变）。null 抛 IAE。 */
    public void addDateChangeListener(java.util.function.Consumer<LocalDate> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        dateChangeListeners.add(l);
    }

    /** A5：注销日期变化监听。null/未注册无操作。 */
    public void removeDateChangeListener(java.util.function.Consumer<LocalDate> l) { dateChangeListeners.remove(l); }

    // ==================== W3-3 弹层键盘（单值模式；range 键位与手输解析按范围申报延后） ====================

    /** 键位动作名（装卸成对；WHEN_IN_FOCUSED_WINDOW——弹层期触发器/弹层均可能持焦）。 */
    private static final String[] KBD_ACTIONS = {"dpk-left", "dpk-right", "dpk-up", "dpk-down", "dpk-pgup", "dpk-pgdn", "dpk-enter"};
    /** 键位 → 动作名（装卸同表）。 */
    private static final int[] KBD_KEYS = {java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT,
            java.awt.event.KeyEvent.VK_UP, java.awt.event.KeyEvent.VK_DOWN,
            java.awt.event.KeyEvent.VK_PAGE_UP, java.awt.event.KeyEvent.VK_PAGE_DOWN, java.awt.event.KeyEvent.VK_ENTER};

    /** 弹层打开时装键位（随弹层装卸——关闭即摘，AstSelect「ESC 随弹层装卸」同款口径）。 */
    private void installKbdBindings() {
        javax.swing.InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = getActionMap();
        for (int i = 0; i < KBD_KEYS.length; i++) {
            final int idx = i;
            im.put(javax.swing.KeyStroke.getKeyStroke(KBD_KEYS[i], 0), KBD_ACTIONS[i]);
            am.put(KBD_ACTIONS[i], new javax.swing.AbstractAction() {
                /** 键位分发。 */
                public void actionPerformed(java.awt.event.ActionEvent e) { runKbdAction(idx); }
            });
        }
    }

    /** 弹层关闭摘键位（幂等）。 */
    private void uninstallKbdBindings() {
        javax.swing.InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = getActionMap();
        for (int i = 0; i < KBD_KEYS.length; i++) {
            im.remove(javax.swing.KeyStroke.getKeyStroke(KBD_KEYS[i], 0));
            am.remove(KBD_ACTIONS[i]);
        }
    }

    /** 键位动作分发（未开/区间模式静默——range 键位延后；W12-T4 起按粒度分流：
     *  月面板 ←→ 列翻 ±1 月 / ↑↓ 行翻 ±3 月 / PgUp·PgDn 年翻；年面板同构年步长 ±1/±3/±12；
     *  周面板复用日游标 ←→ ±1 日 / ↑↓ ±7 日 / Enter 选定游标周）。 */
    private void runKbdAction(int idx) {
        if (!open || rangeMode) return;
        if (pickerType == PickerType.MONTH) {
            if (idx == 0) moveKbdMonths(-1);
            else if (idx == 1) moveKbdMonths(1);
            else if (idx == 2) moveKbdMonths(-3);
            else if (idx == 3) moveKbdMonths(3);
            else if (idx == 4) moveKbdYears(-1);
            else if (idx == 5) moveKbdYears(1);
            else commitKbdPick();
            return;
        }
        if (pickerType == PickerType.YEAR) {
            if (idx == 0) moveKbdYears(-1);
            else if (idx == 1) moveKbdYears(1);
            else if (idx == 2) moveKbdYears(-3);
            else if (idx == 3) moveKbdYears(3);
            else if (idx == 4) moveKbdYears(-12);
            else if (idx == 5) moveKbdYears(12);
            else commitKbdPick();
            return;
        }
        if (pickerType == PickerType.WEEK && idx == 6) { commitKbdPick(); return; }
        if (idx == 0) moveKbdDay(-1);
        else if (idx == 1) moveKbdDay(1);
        else if (idx == 2) moveKbdDay(-7);
        else if (idx == 3) moveKbdDay(7);
        else if (idx == 4) flipKbdMonth(-1);
        else if (idx == 5) flipKbdMonth(1);
        else commitKbdDay();
    }

    /** 键盘游标基日（激活日 → 选中日 → 今日）。 */
    private LocalDate kbdBase() {
        return kbdActiveDay != null ? kbdActiveDay : (selectedDate != null ? selectedDate : LocalDate.now());
    }

    /** 方向键移日（±1/±7；跨月自动翻视图月）。 */
    private void moveKbdDay(long days) {
        kbdActiveDay = kbdBase().plusDays(days);
        syncViewToKbd();
    }

    /** 键盘移月（W12-T4 月面板游标：±1 月列翻 / ±3 月行翻——flipKbdMonth 同形态带日同移）。 */
    private void moveKbdMonths(int months) {
        kbdActiveDay = kbdBase().plusMonths(months);
        syncViewToKbd();
    }

    /** 键盘移年（W12-T4 月/年面板游标：±1 年 / ±3 年 / ±12 年跨段——日钳月长同 flipKbdMonth）。 */
    private void moveKbdYears(int years) {
        LocalDate b = kbdBase();
        LocalDate m = b.plusYears(years);
        kbdActiveDay = m.withDayOfMonth(Math.min(b.getDayOfMonth(), m.lengthOfMonth()));
        syncViewToKbd();
    }

    /** PgUp/PgDn 翻月（激活日随月同移，日钳月长）。 */
    private void flipKbdMonth(int delta) {
        LocalDate b = kbdBase();
        LocalDate m = b.plusMonths(delta);
        kbdActiveDay = m.withDayOfMonth(Math.min(b.getDayOfMonth(), m.lengthOfMonth()));
        syncViewToKbd();
    }

    /** 激活日出视图月/年/页 → 翻到激活日所在视图并重绘（W12-T4 按粒度联动对应面板）。 */
    private void syncViewToKbd() {
        if (pickerType == PickerType.MONTH) {
            if (monthPanel != null && monthPanel.viewYear != kbdActiveDay.getYear()) {
                monthPanel.viewYear = kbdActiveDay.getYear();
            }
        } else if (pickerType == PickerType.YEAR) {
            if (yearPanel != null) yearPanel.ensureYearVisible(kbdActiveDay.getYear());
        } else if (pickerType == PickerType.WEEK) {
            // 修复轮 1：周面板视图月随游标联动（此前更新的是未挂载的 calendarPanel——
            // PgUp/PgDn 后游标离开 42 格窗口即无焦点环死路）
            if (weekPanel != null
                    && (kbdActiveDay.getMonth() != weekPanel.viewMonth.getMonth()
                        || kbdActiveDay.getYear() != weekPanel.viewMonth.getYear())) {
                weekPanel.viewMonth = kbdActiveDay.withDayOfMonth(1);
            }
        } else if (kbdActiveDay.getMonth() != calendarPanel.viewMonth.getMonth()
                || kbdActiveDay.getYear() != calendarPanel.viewMonth.getYear()) {
            calendarPanel.viewMonth = kbdActiveDay.withDayOfMonth(1);
        }
        repaintPanels();
    }

    /** Enter 选定激活日（走既有 onDayClick 单值路径：选中 + 回显 + fire + 收起）。 */
    private void commitKbdDay() {
        if (kbdActiveDay == null) kbdActiveDay = kbdBase();
        onDayClick(kbdActiveDay, calendarPanel);
    }

    /** Enter 选定游标（W12-T4 非日粒度：月 → 该月 1 日 / 年 → 1 月 1 日 / 周 → 游标日为周代表）。 */
    private void commitKbdPick() {
        if (kbdActiveDay == null) kbdActiveDay = kbdBase();
        switch (pickerType) {
            case MONTH: onMonthPick(kbdActiveDay.withDayOfMonth(1)); return;
            case YEAR:  onYearPick(LocalDate.of(kbdActiveDay.getYear(), 1, 1)); return;
            case WEEK:  onWeekPick(kbdActiveDay); return;
            default:    commitKbdDay(); return;
        }
    }

    /**
     * 键盘激活日（探针/selfCheck 用；弹层关闭后为 null）。
     *
     * @return 激活日
     */
    public LocalDate getKeyboardActiveDay() { return kbdActiveDay; }

    /**
     * 显示日期选择器弹层。如果已打开则不执行任何操作。
     */
    public void showDatePicker() {
        if (!isEnabled()) return;   // A2：禁用门——禁用下弹层不可开（后续任务「日期禁用」依赖此语义）
        if (open) return;
        open = true;
        Container cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout());
        if (rangeMode) {
            RangePanel rp = new RangePanel();
            cc.add(rp, BorderLayout.CENTER);
            // 弹层总尺寸 = 内容首选 + 2×shadowPad，由布局自动累加（AnimatedPopup 自带阴影外扩边框）。
            // 禁止 popup.setPreferredSize(内容首选)：AnimatedPopup.show 把该值当作含 2×8px
            // 阴影外扩的总 bounds，内容区被压缩 16px —— 单值模式日历右侧 8px 被裁掉
            // （左边距 8px、右边贴边的不对称观感）；区间模式右面板折行到不可见第二行。
        } else {
            // W12-T4：面板按粒度装配（默认 DAY 零变化；MONTH/YEAR 十二格网格、WEEK 周行网格）
            switch (pickerType) {
                case MONTH:
                    monthPanel = new MonthPanel(viewBase());
                    cc.add(monthPanel, BorderLayout.CENTER);
                    break;
                case YEAR:
                    yearPanel = new YearPanel(viewBase());
                    cc.add(yearPanel, BorderLayout.CENTER);
                    break;
                case WEEK:
                    weekPanel = new WeekPanel(viewBase());
                    cc.add(weekPanel, BorderLayout.CENTER);
                    break;
                default:
                    calendarPanel.updateView();
                    cc.add(calendarPanel, BorderLayout.CENTER);
                    break;
            }
        }
        if (rangeMode) freezeRangePrefForSession(); // 必须先于 popup.show：冻结若加宽，先同步落位再定位
        if (!rangeMode) kbdActiveDay = selectedDate != null ? selectedDate : LocalDate.now();   // W3-3：单值模式键位游标初始化
        installKbdBindings();   // W3-3：随弹层装卸
        popup.show(this, AnimatedPopup.Direction.BELOW);
    }

    /**
     * 冻结区间弹层会话期间（showDatePicker → 弹层关闭）的触发框首选尺寸。
     *
     * <p>会话内触发框文案会经手三种状态：双占位 → 「日期+占位」（首击设起始后）→
     * 双日期（二击后）。每次变化都经 {@code invoker.setText} 触发 revalidate，若首选宽
     * 随之变化，按首选尺寸布局的宿主（FlowLayout/BoxLayout 行——demo 与真实表单的常态）
     * 会重排，本组件作为弹层 invoker 被 resize/move，AnimatedPopup 的「宿主移动/缩放
     * 即关」watcher 立即关闭弹层 —— 首击选起始即收起，用户必须点开两次（实测缺陷根因）。
     *
     * <p>冻结值取 max(当前文案宽, 双日期宽)：由字符串宽度按段可加性，任何中间态宽
     * （日期+占位）≤ 两者较大者，会话全程首选尺寸恒定，重排不再发生（Element UI 区间
     * 触发框固定宽的等价实现）。冻结若加宽了首选尺寸，必须**同步落位**
     * （revalidate + Window.validate）：RepaintManager 的异步 validate 晚于 popup.show
     * 执行的话，宿主 resize 会落在 watcher 挂上之后，开面板瞬间即被误关。
     * 解冻收口在 {@link #onPopupClosed()}（所有关闭路径的汇聚点）。</p>
     */
    private void freezeRangePrefForSession() {
        Dimension cur = invoker.getPreferredSize();
        String saved = invoker.getText();
        // 双日期态样本（同为 "YYYY-MM-DD" 定宽，取哪天都等宽）
        invoker.setText(formatDate(LocalDate.now()) + rangeSepDisplay() + formatDate(LocalDate.now()));
        Dimension full = invoker.getPreferredSize();
        invoker.setText(saved);
        rangeFrozenPref = new Dimension(Math.max(cur.width, full.width), Math.max(cur.height, full.height));
        revalidate();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null) w.validate();
    }

    /**
     * 隐藏日期选择器弹层。如果已关闭则不执行任何操作。
     */
    public void hideDatePicker() {
        if (!open) return;
        onPopupClosed(); // 先摘监听：淡出动画期间弹层已进入关闭流程，不再响应外部点击
        popup.hideWithAnimation(null);
    }

    /** 弹层已关闭的收尾：复位 open（所有关闭路径的汇聚点，含内置外部点击关闭）+ 解冻区间会话首选尺寸
     * + 清 hoverDate（上一会话残留会导致重开 RangePanel 立即画陈旧高亮带）。 */
    private void onPopupClosed() {
        open = false;
        rangeFrozenPref = null;
        hoverDate = null;
        kbdActiveDay = null;          // W3-3：游标随弹层清（防陈旧）
        uninstallKbdBindings();       // W3-3：键位随弹层摘
        monthPanel = null;            // W12-T4：粒度面板随弹层清（防陈旧；探针经局部引用断言）
        yearPanel = null;
        weekPanel = null;
    }

    /**
     * 切换日期选择器弹层的显示/隐藏状态。
     */
    public void toggle() { if (!isEnabled()) return; if (open) hideDatePicker(); else showDatePicker(); }   // A2：禁用门

    /**
     * 查询日期选择器弹层是否处于打开状态。
     *
     * @return true 表示已打开
     */
    public boolean isOpen() { return open; }

    // ==================== A2：禁用生效 ====================

    /** A2：禁用级联触发框（含 W12-T4 直输编辑框）；禁用瞬间开着的弹层立即收起。值设置不受禁用影响（表单只读回填场景）。 */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        invoker.setEnabled(enabled);
        if (editor != null) editor.setEnabled(enabled);
        if (!enabled && open) hideDatePicker();
    }

    // ==================== A2：日期禁用（setDisabledDate + min/max） ====================

    /** 日期禁用谓词（单一状态源；null = 无禁用）。绘制与点击时同步求值——勿做耗时操作。 */
    private Predicate<LocalDate> disabledDatePredicate;
    /** min/max 便捷重载的记忆边界（{@link #applyRange} 组合出谓词写入 {@link #disabledDatePredicate}）。 */
    private LocalDate minBound, maxBound;

    /**
     * 设置日期禁用谓词：返回 true 的日期不可选——渲染禁用文字（textDisabled）+ 日格点击/
     * footer 今天/快捷/键盘 Enter 全拦截；键盘导航可路过不可选定。传 null 清除。
     * <p>注：{@link #setMinDate(LocalDate)}/{@link #setMaxDate(LocalDate)} 便捷重载会<b>覆盖</b>
     * 既有谓词（min/max 组合式重写，spec §4.2 单一状态源）。已 setDate 的禁用值不回退。</p>
     *
     * @param p 禁用谓词，null 表示清除全部禁用
     */
    public void setDisabledDate(Predicate<LocalDate> p) { this.disabledDatePredicate = p; repaintPanels(); }

    /**
     * 便捷重载：等价 {@code setDisabledDate(d -> d.isBefore(min) || d.isAfter(max))}——
     * min/max 当天可选。null 边界不限该侧；覆盖既有谓词（与另一侧便捷边界组合）。
     *
     * @param min 可选下界（含当天），null = 不限
     */
    public void setMinDate(LocalDate min) { applyRange(min, maxBound); }

    /**
     * 便捷重载（上界侧），语义同 {@link #setMinDate(LocalDate)}。
     *
     * @param max 可选上界（含当天），null = 不限
     */
    public void setMaxDate(LocalDate max) { applyRange(minBound, max); }

    /** min/max 组合出谓词写入 disabledDatePredicate（单一状态源）；双 null = 清除禁用。 */
    private void applyRange(final LocalDate min, final LocalDate max) {
        this.minBound = min; this.maxBound = max;
        if (min == null && max == null) this.disabledDatePredicate = null;
        else this.disabledDatePredicate = d -> (min != null && d.isBefore(min)) || (max != null && d.isAfter(max));
        repaintPanels();
    }

    /**
     * 判断日期当前是否被禁用（包私有：日格绘制/点击门/自检共用同一判定，避免两套口径漂移）。
     *
     * @param d 日期（不能为 null）
     * @return true 表示禁用（不可选）
     */
    boolean isDateDisabled(LocalDate d) { return disabledDatePredicate != null && disabledDatePredicate.test(d); }

    /**
     * 更新触发框显示文案。区间模式显示 "start  至  end"；单值模式按粒度显示
     * （{@link #formatValue}）或占位文字；直输编辑框（{@link #setEditable(boolean)}）
     * 显示态同步回写。
     */
    private void updateInvokerText() {
        String text;
        if (rangeMode) {
            String s = startSelected ? formatDate(startDate) : placeholder;
            String e = endSelected ? formatDate(endDate) : placeholder;
            text = s + rangeSepDisplay() + e;
        } else {
            text = selectedDate != null ? formatValue(selectedDate) : placeholder;
        }
        invoker.setText(text);
        if (editor != null) editor.setText(text);   // 直输编辑框显示态同步（程序写值后回写规范格式）
    }

    // ==================== W12-T4 setEditable 直输 ====================

    /** 直输开关（默认 false——按钮触发框零破坏）。 */
    private boolean editable = false;
    /** 直输编辑框（setEditable(true) 首次启用时创建；替换 AstButton 挂 BorderLayout.CENTER）。 */
    private AstInput editor;
    /** 编辑框内层文本域（JTextField 原生 action 通道挂接点）。 */
    private javax.swing.JTextField editorField;

    /**
     * 开启/关闭触发框直输（W12-T4）：开启后触发框由 AstButton 替换为 {@link AstInput}
     * 编辑框（同档位高度），键入 + ENTER 经 {@link #setFormValue(String)} 既有解析通道
     * 落值（非法文本 → 清空，原 catch→clear 口径）；点击编辑框仍开合弹层。
     * 程序写值路径经 {@link #updateInvokerText()} 同步回写编辑框显示态。
     *
     * @param b true 开启直输
     */
    public void setEditable(boolean b) {
        if (this.editable == b) return;
        this.editable = b;
        if (editor == null) createEditor();
        if (editable) {
            remove(invoker);
            add(editor, BorderLayout.CENTER);
        } else {
            remove(editor);
            add(invoker, BorderLayout.CENTER);
        }
        editor.setSize(tier);
        updateInvokerText();   // 编辑框显示态按当前值/占位同步
        revalidate();
        repaint();
    }

    /**
     * @return 是否开启直输（默认 false）
     */
    public boolean isEditable() { return editable; }

    /** 创建直输编辑框（惰性；ENTER → {@link #commitDirectInput()}，点击 → 开合弹层）。 */
    private void createEditor() {
        editor = new AstInput(placeholder);
        editor.setSize(tier);
        editorField = findTextField(editor);
        if (editorField != null) {
            editorField.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) { commitDirectInput(); }
            });
        }
        editor.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (AstDatePicker.this.isEnabled()) toggle();   // A2 禁用门同口径
            }
        });
    }

    /** 直输 ENTER 落值：文本交 {@link #setFormValue(String)} 既有解析通道（:463 复挂——粒度自适应、非法清空）。 */
    private void commitDirectInput() {
        if (editorField == null) return;
        setFormValue(editorField.getText());
        updateInvokerText();   // 编辑框回写规范格式（或占位）
    }

    /** 递归找容器内首个 JTextField（AstTreeSelect.findEditor 同法收窄）。 */
    private static javax.swing.JTextField findTextField(Container c) {
        for (Component cc : c.getComponents()) {
            if (cc instanceof javax.swing.JTextField) return (javax.swing.JTextField) cc;
            if (cc instanceof Container) {
                javax.swing.JTextField r = findTextField((Container) cc);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 触发框当前显示文案（供自检/文档核对「至」分隔符）。 */
    String getInvokerText() { return invoker.getText(); }

    /**
     * 格式化日期为 "YYYY-MM-DD" 字符串。
     *
     * @param d 要格式化的日期
     * @return 格式化后的字符串
     */
    private static String formatDate(LocalDate d) {
        return String.format("%04d-%02d-%02d", d.getYear(), d.getMonthValue(), d.getDayOfMonth());
    }

    /**
     * 获取区间模式的起始月份（用于初始化左右面板的显示月份）。
     *
     * @return 起始月份的第一天
     */
    private LocalDate rangeStartMonth() {
        LocalDate base = startSelected ? startDate : (selectedDate != null ? selectedDate : LocalDate.now());
        return base.withDayOfMonth(1);
    }

    /**
     * 刷新所有日历面板的显示（W12-T4：粒度面板一并重绘）。
     */
    private void repaintPanels() {
        if (calendarPanel != null) calendarPanel.repaint();
        if (leftPanel != null) leftPanel.repaint();
        if (rightPanel != null) rightPanel.repaint();
        if (monthPanel != null) monthPanel.repaint();
        if (yearPanel != null) yearPanel.repaint();
        if (weekPanel != null) weekPanel.repaint();
    }

    /** 视图基日（W12-T4 粒度面板初始视图）：选中日 → 今日。 */
    private LocalDate viewBase() { return selectedDate != null ? selectedDate : LocalDate.now(); }

    /**
     * 粒度选值落点（W12-T4，月面板/键盘 Enter 汇聚——onDayClick 单值分支同形态）：
     * 记代表日 + 触发框回显 + 双通道回调 + 收起弹层。
     *
     * @param representative 代表日（MONTH = 该月 1 日）
     */
    void onMonthPick(LocalDate representative) {
        selectedDate = representative;
        calendarPanel.viewMonth = representative;   // 日面板视图同步（切回 DAY 所见即所得）
        updateInvokerText();
        if (dateChangeListener != null) dateChangeListener.accept(representative);                                 // legacy 槽先（原体）
        for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(representative);   // A5 多播
        repaintPanels();
        hideDatePicker();
    }

    /** 粒度选值落点（年面板/键盘）：代表日 = 该年 1 月 1 日，其余同 {@link #onMonthPick}。 */
    void onYearPick(LocalDate representative) {
        selectedDate = representative;
        calendarPanel.viewMonth = representative;
        updateInvokerText();
        if (dateChangeListener != null) dateChangeListener.accept(representative);
        for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(representative);
        repaintPanels();
        hideDatePicker();
    }

    /** 粒度选值落点（周面板/键盘）：代表日 = 被点击/游标日（表单值 = 该日 ISO 周），其余同上。 */
    void onWeekPick(LocalDate representative) {
        selectedDate = representative;
        calendarPanel.viewMonth = representative.withDayOfMonth(1);
        updateInvokerText();
        if (dateChangeListener != null) dateChangeListener.accept(representative);
        for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(representative);
        repaintPanels();
        hideDatePicker();
    }

    /**
     * 仅刷新区间模式的左右面板显示。
     */
    private void repaintRangePanels() {
        if (leftPanel != null) leftPanel.repaint();
        if (rightPanel != null) rightPanel.repaint();
    }

    /**
     * 处理日期格点击事件。单值模式直接设 selectedDate；区间模式按 start→end→新一轮 推进。
     *
     * @param clicked 被点击的日期
     * @param src     来源日历面板
     */
    void onDayClick(LocalDate clicked, CalendarPanel src) {
        if (isDateDisabled(clicked)) return;   // A2：禁用日三路（日格/footer 今天/键盘 Enter）汇聚门
        if (!rangeMode) {
            selectedDate = clicked;
            calendarPanel.viewMonth = clicked.withDayOfMonth(1);
            updateInvokerText();
            if (dateChangeListener != null) dateChangeListener.accept(clicked);                                 // legacy 槽先（原体）
            for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(clicked);   // A5 多播
            repaintPanels();
            hideDatePicker();
            return;
        }
        if (!startSelected) {
            startDate = clicked; startSelected = true; endSelected = false; endDate = null; hoverDate = null;
        } else if (!endSelected) {
            endDate = clicked; endSelected = true;
            if (startDate.isAfter(endDate)) { LocalDate t = startDate; startDate = endDate; endDate = t; } // 自动交换
            if (dateChangeListener != null) dateChangeListener.accept(startDate);                                // legacy 槽先（原体）
            for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(startDate); // A5 多播
        } else {
            startDate = clicked; startSelected = true; endSelected = false; endDate = null; hoverDate = null;
        }
        updateInvokerText();
        repaintPanels();
        if (rangeMode && startSelected && endSelected) hideDatePicker();
    }

    @Override public Dimension getPreferredSize() {
        if (rangeFrozenPref != null) return new Dimension(rangeFrozenPref);
        return invoker.getPreferredSize();
    }
    /**
     * 最小尺寸：宽度可压缩（沿用触发框最小宽），高度不低于首选高度（档位不压缩）。
     * <p>默认实现委托触发框（AstButton 无布局管理器时最小尺寸为 0×0），父容器高度不足
     * 时日期触发框会被整体压扁。与输入家族同语义：宽度可压缩、高度恒为首选高度。</p>
     */
    @Override public Dimension getMinimumSize() {
        return new Dimension(invoker.getMinimumSize().width, getPreferredSize().height);
    }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    // --- Calendar Panel ---
    /**
     * 日历面板组件：显示月份视图，支持日期选择、hover 反馈、月份切换。
     * 单值模式下直接使用；区间模式下左右各一个。
     * <p>
     * 本面板持有自己的 {@link AnimationManager}，因为弹层 reparent 后面板不在
     * AstDatePicker 的组件树里，外部 anim 的 tick 不会触发本面板重绘。
     * <p>
     * 布局：顶部月份标题（40px）+ 星期行（24px，S-13 统一）+ 6行7列日期格（每格 36×32）+ 底部"今天"按钮。
     */
    /** II4 滚轮翻月开关（默认 true；日历面上滚动即翻月）。 */
    private boolean wheelEnabled = true;

    /**
     * 设置滚轮翻月开关（II4）：弹层日历面上滚=上月、下滚=下月。默认 true。
     *
     * @param enabled true 开启
     */
    public void setWheelEnabled(boolean enabled) { this.wheelEnabled = enabled; }

    /** 滚轮翻月开关当前状态。 */
    public boolean isWheelEnabled() { return wheelEnabled; }

    private final class CalendarPanel extends JPanel {
        LocalDate viewMonth;
        /** 当前悬停的日期格（null = 无悬停）。 */
        private LocalDate hoverDay;
        /**
         * 本面板**自有**的动画管理器：日历面板会被弹层 reparent，不在 AstDatePicker 的组件树里，
         * 挂在外部 anim 上的 tick 只会 repaint 外部组件，日历面板不会重绘 —— 所以 owner 必须是本面板。
         */
        private final AnimationManager hoverAnim = new AnimationManager(this);

        /**
         * 构造日历面板。
         *
         * @param initialMonth 初始显示的月份，null 则显示当前月份
         */
        CalendarPanel(LocalDate initialMonth) {
            this.viewMonth = (initialMonth == null ? LocalDate.now() : initialMonth).withDayOfMonth(1);
            setOpaque(false);
            setLayout(new BorderLayout());
            hoverAnim.register(DAY_HOVER, theme().getAnimFast(), Easing::easeInOut); // S-10：格 hover=fast（原 120）
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { handleClick(e.getX(), e.getY()); }
                @Override public void mouseExited(MouseEvent e)  { setHoverDay(null); }
            });
            // II4 滚轮翻月（弹层开着时在日历面上滚动即翻月，方向与隐形翻月区同语义：
            // 上滚=上月、下滚=下月；开关 setWheelEnabled 全局口径默认开）
            addMouseWheelListener(new java.awt.event.MouseWheelListener() {
                /** 滚轮翻月：开关开且组件启用才响应。 */
                @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                    if (!AstDatePicker.this.wheelEnabled || !AstDatePicker.this.isEnabled()) return;
                    viewMonth = e.getWheelRotation() < 0 ? viewMonth.minusMonths(1) : viewMonth.plusMonths(1);
                    repaint();
                    e.consume();
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    LocalDate d = dateAt(e.getX(), e.getY());
                    setHoverDay(d);
                    if (!AstDatePicker.this.rangeMode || !AstDatePicker.this.startSelected || AstDatePicker.this.endSelected) return;
                    if (d != null && !d.equals(AstDatePicker.this.hoverDate)) {
                        AstDatePicker.this.hoverDate = d;
                        AstDatePicker.this.repaintRangePanels();
                    }
                }
            });
        }

        /** 设置悬停格并驱动 hover 动画：进入淡入、离开淡出；格间移动不重新计时。 */
        void setHoverDay(LocalDate d) {
            if (d == null ? hoverDay == null : d.equals(hoverDay)) return;
            hoverDay = d;
            float cur = hoverAnim.getProgress(DAY_HOVER);
            hoverAnim.go(DAY_HOVER, cur, d == null ? 0f : 1f);
            repaint();
        }

        /**
         * 获取当前悬停的日期格。
         *
         * @return 悬停日期，无悬停时返回 null
         */
        LocalDate getHoverDay() { return hoverDay; }

        /**
         * 强制把 hover 动画拉到指定进度（自检用，避免等待 120ms 动画）。
         *
         * @param p 动画进度，0~1
         */
        void forceHoverProgress(float p) { hoverAnim.setProgress(DAY_HOVER, p); }

        /** 触发重绘以更新日期格显示。 */
        void updateView() { repaint(); }

        /**
         * 返回日历面板首选尺寸（固定宽高）。
         *
         * @return 首选尺寸
         */
        @Override public Dimension getPreferredSize() {
            return new Dimension(CAL_W, footerTopY() + FOOTER_H);
        }

        /**
         * 日历网格左/右留白（间距 S1：字面 8 归档 token 源 getSpaceSm()，值不变；
         * 绘制/命中/自检三处共用本方法，公式化同步）。
         */
        int gridPad() { return AstDatePicker.this.theme().getSpaceSm(); }

        /**
         * 根据坐标计算对应的日期。坐标在标题区或星期行内返回 null。
         *
         * @param x x 坐标
         * @param y y 坐标
         * @return 对应日期，无命中返回 null
         */
        private LocalDate dateAt(int x, int y) {
            if (y < HEADER_H) return null;
            int wky = HEADER_H;
            if (y >= wky + WEEKDAY_H && y < wky + WEEKDAY_H + 6 * CELL_H) {
                if (x < gridPad()) return null; // 左留白负偏移截断为 0 会误判第 0 列（y 守卫对称）
                int col = (x - gridPad()) / CELL_W;
                int row = (y - wky - WEEKDAY_H) / CELL_H;
                if (col >= 0 && col < 7 && row >= 0 && row < 6) {
                    LocalDate first = viewMonth.withDayOfMonth(1);
                    int firstDayOfWeek = first.getDayOfWeek().getValue() % 7; // Sunday=0
                    LocalDate gridStart = first.minusDays(firstDayOfWeek);
                    return gridStart.plusDays(row * 7 + col);
                }
            }
            return null;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int W = getWidth(), H = getHeight();
            // 面板底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
            Color bg = AstDatePicker.this.theme().getFillBlank();
            Color borderC = AstDatePicker.this.theme().getControlBorder();
            int r = AstDatePicker.this.theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, W-1.5f, H-1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(borderC); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);

            // Header（i18n 批 2：calendar.month.title，与 AstCalendar 共用；数值槽传字符串——keymap 契约 1）
            int headerY = 0;
            String headerText = AstMessages.getFmt("calendar.month.title",
                    String.valueOf(viewMonth.getYear()), String.valueOf(viewMonth.getMonthValue()));
            g2.setColor(AstDatePicker.this.theme().getTextPrimary());
            AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), bg, "AstDatePicker header");
            g2.setFont(AstDatePicker.this.theme().getFontBase().deriveFont(Font.BOLD));
            FontMetrics hfm = g2.getFontMetrics();
            int hx = (W - hfm.stringWidth(headerText)) / 2;
            int hy = headerY + (HEADER_H - hfm.getHeight()) / 2 + hfm.getAscent();
            g2.drawString(headerText, hx, hy);

            // 月份导航：AstIcon 细 V 形箭头（替代原 ‹/› 字符串字形），墨色 textRegular
            g2.setColor(AstDatePicker.this.theme().getTextRegular());
            int navSize = 16; // 评审批 D S-15 与 AstCalendar NAV_ICON 统一 16 栅格（评审轻微-6：14→16）
            int navY = headerY + (HEADER_H - navSize) / 2;
            Graphics2D lg = (Graphics2D) g2.create();
            lg.translate(16, navY);
            AstIcon.paintIcon(lg, AstIcon.Type.CHEVRON_LEFT,
                    AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            lg.dispose();
            Graphics2D rg = (Graphics2D) g2.create();
            rg.translate(W - 16 - navSize, navY);
            AstIcon.paintIcon(rg, AstIcon.Type.CHEVRON_RIGHT,
                    AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            rg.dispose();

            // Weekday row（S-13 统一：星期行 textRegular——原 textPlaceholder ~1.9:1 且无断言兜底）
            int wky = HEADER_H;
            g2.setFont(AstDatePicker.this.theme().getFontSmall());
            FontMetrics wfm = g2.getFontMetrics();
            g2.setColor(AstDatePicker.this.theme().getTextRegular());
            AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextRegular(), bg, "AstDatePicker weekday");
            for (int i = 0; i < 7; i++) {
                String wl = weekdayLabel(i); // i18n 批 2：表头现取（en 下 Su/Mo/…，宽度按 FontMetrics 居中）
                int cx = gridPad() + i * CELL_W + (CELL_W - wfm.stringWidth(wl)) / 2;
                int cy = wky + (WEEKDAY_H - wfm.getHeight()) / 2 + wfm.getAscent();
                g2.drawString(wl, cx, cy);
            }

            // Day grid
            LocalDate firstOfMonth = viewMonth.withDayOfMonth(1);
            int firstDayOfWeek = firstOfMonth.getDayOfWeek().getValue() % 7;
            LocalDate gridStart = firstOfMonth.minusDays(firstDayOfWeek);
            LocalDate today = LocalDate.now();

            // 区间高亮边界（含未选 end 时的 hover 预览）
            LocalDate rs = AstDatePicker.this.startSelected ? AstDatePicker.this.startDate : null;
            LocalDate re = AstDatePicker.this.rangeMode ? (AstDatePicker.this.endSelected ? AstDatePicker.this.endDate : AstDatePicker.this.hoverDate) : null;
            LocalDate bandLo = null, bandHi = null;
            if (AstDatePicker.this.rangeMode && rs != null && re != null) {
                bandLo = rs.isBefore(re) ? rs : re;
                bandHi = rs.isAfter(re) ? rs : re;
            }
            // 格子底纹对照面 = 面板底 fillBlank（light 与旧白底一致）
            Color bandTint = lerp(bg, AstDatePicker.this.theme().getPrimary(), 0.10f);
            // 悬停格：浅 PRIMARY 底纹，浓度随 DAY_HOVER 进度淡入淡出
            LocalDate hoveredDay = hoverDay;
            float hoverP = hoverAnim.getProgress(DAY_HOVER);

            g2.setFont(AstDatePicker.this.theme().getFontBase());
            FontMetrics dfm = g2.getFontMetrics();
            for (int row = 0; row < 6; row++) {
                for (int col = 0; col < 7; col++) {
                    int idx = row * 7 + col;
                    LocalDate cellDate = gridStart.plusDays(idx);
                    int cellX = gridPad() + col * CELL_W;
                    int cellY = wky + WEEKDAY_H + row * CELL_H;
                    boolean isCurrentMonth = cellDate.getMonth() == viewMonth.getMonth() && cellDate.getYear() == viewMonth.getYear();
                    boolean isToday = cellDate.equals(today);
                    boolean isStart = AstDatePicker.this.rangeMode && AstDatePicker.this.startSelected && cellDate.equals(AstDatePicker.this.startDate);
                    boolean isEnd = AstDatePicker.this.rangeMode && AstDatePicker.this.endSelected && cellDate.equals(AstDatePicker.this.endDate);
                    boolean inBand = bandLo != null && !cellDate.isBefore(bandLo) && !cellDate.isAfter(bandHi);
                    boolean isHovered = hoverP > 0.01f && hoveredDay != null && cellDate.equals(hoveredDay);
                    // S-2 修复：单值模式选中日与区间端点同一视觉语言——实心 endpointBg 圆角块 + 白字
                    boolean isSelectedSingle = !AstDatePicker.this.rangeMode
                            && AstDatePicker.this.selectedDate != null
                            && cellDate.equals(AstDatePicker.this.selectedDate);
                    // A2 禁用日：先于选中/今日分支判定（禁用优先于一切高亮语言）
                    boolean isDisabledDay = AstDatePicker.this.isDateDisabled(cellDate);

                    if (isDisabledDay) {
                        // 面板底 + textDisabled 令牌文字（批次二 · 6 收口 >= 3:1；无特殊底色）
                        g2.setColor(bg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getTextDisabled());
                        AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextDisabled(), bg, "AstDatePicker 禁用日", 3.0f);
                    } else if (isStart || isEnd || isSelectedSingle) {
                        // 端点/单值选中：实心主色加深变体底 + 白字（列表选中格，非按钮实心例外范畴）
                        Color endpointBg = AstDatePicker.this.endpointBg();
                        g2.setColor(endpointBg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(Color.WHITE);
                        // 2026-11-28 裁定修订：端点底 = primary 原色（白字豁免），等值断言防派生回潮
                        ElementTheme.check(endpointBg.getRGB() == theme().getPrimary().getRGB(),
                                "AstDatePicker 端点底应为 primary 原色, got " + endpointBg);
                    } else if (inBand) {
                        // 区间内部：浅 PRIMARY 底纹 + TEXT_PRIMARY（做 AA 断言，底纹近白应满足）
                        g2.setColor(bandTint);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getTextPrimary());
                        AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), bandTint, "AstDatePicker range band");
                    } else if (isHovered) {
                        // 悬停格（S-13 统一）：hover = fillBase 灰底（与 AstCalendar hover 同语；
                        // 原浅 PRIMARY 底纹与选中/区间底纹语言重叠），浓度随动画淡入 + TEXT_PRIMARY 文字
                        Color hvTint = lerp(bg, AstDatePicker.this.theme().getFillBase(), hoverP);
                        g2.setColor(hvTint);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getTextPrimary());
                        AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), hvTint, "AstDatePicker hover day");
                    } else if (isToday) {
                        g2.setColor(bg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getPrimary());
                        g2.setStroke(new BasicStroke(1.5f));
                        g2.draw(new RoundRectangle2D.Float(cellX + 2.5f, cellY + 2.5f, CELL_W - 5, CELL_H - 5, 4, 4));
                        g2.setColor(AstDatePicker.this.todayInk());
                        AstDatePicker.this.assertContrast(AstDatePicker.this.todayInk(), bg, "AstDatePicker today text");
                    } else if (isCurrentMonth) {
                        g2.setColor(bg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getTextPrimary());
                        AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), bg, "AstDatePicker normal day");
                    } else {
                        g2.setColor(bg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        g2.setColor(AstDatePicker.this.theme().getTextPlaceholder());
                    }
                    String dayStr = String.valueOf(cellDate.getDayOfMonth());
                    int dx = cellX + (CELL_W - dfm.stringWidth(dayStr)) / 2;
                    int dy = cellY + (CELL_H - dfm.getHeight()) / 2 + dfm.getAscent();
                    g2.drawString(dayStr, dx, dy);
                }
            }

            // W3-3 键盘激活日环形高亮（focus-visible 视觉语言：focusRing 2px 圆角环）
            if (!AstDatePicker.this.rangeMode && AstDatePicker.this.kbdActiveDay != null) {
                long kIdx = java.time.temporal.ChronoUnit.DAYS.between(gridStart, AstDatePicker.this.kbdActiveDay);
                if (kIdx >= 0 && kIdx < 42) {
                    int kRow = (int) (kIdx / 7), kCol = (int) (kIdx % 7);
                    int kx = gridPad() + kCol * CELL_W, ky2 = HEADER_H + WEEKDAY_H + kRow * CELL_H;
                    g2.setColor(AstDatePicker.this.theme().getFocusRing());
                    g2.setStroke(new BasicStroke(2f));
                    g2.draw(new RoundRectangle2D.Float(kx + 1.5f, ky2 + 1.5f, CELL_W - 3, CELL_H - 3, 4, 4));
                }
            }

            // Footer: "今天" button area
            int footY = footerTopY();
            g2.setColor(AstDatePicker.this.theme().getTextRegular());
            g2.setFont(AstDatePicker.this.theme().getFontSmall());
            FontMetrics ffm = g2.getFontMetrics();
            String footText = AstMessages.getFmt("datepicker.today.hint", formatDate(today)); // i18n 批 2 key 化
            int fx = (W - ffm.stringWidth(footText)) / 2;
            int fy = footerBaselineY(ffm);
            g2.drawString(footText, fx, fy);

            g2.dispose();
        }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        @Override public boolean contains(int x, int y) {
            return x >= 0 && x < getWidth() && y >= 0 && y < getHeight();
        }

        /**
         * 处理鼠标点击事件：标题区点击切换月份，日期格点击触发选取。
         *
         * @param x 点击 x 坐标
         * @param y 点击 y 坐标
         */
        private void handleClick(int x, int y) {
            int W = getWidth();
            if (y < HEADER_H) {
                if (x < 40) { viewMonth = viewMonth.minusMonths(1); repaint(); return; }
                if (x > W - 40) { viewMonth = viewMonth.plusMonths(1); repaint(); return; }
                return;
            }
            LocalDate d = dateAt(x, y);
            if (d != null) { AstDatePicker.this.onDayClick(d, this); return; }
            int footY = footerTopY();
            if (y >= footY && y < footY + FOOTER_H) { AstDatePicker.this.onDayClick(LocalDate.now(), this); }
        }
    }

    // ==================== W12-T4 粒度面板（MONTH/YEAR 十二格 + WEEK 周行） ====================
    /**
     * 十二格网格面板骨架（MONTH/YEAR 共用）：外框/表头/导航与 {@link CalendarPanel}
     * 同一视觉语言（fillBlank 底 + controlBorder 圆角框 + 粗体表头 + chevron 导航 +
     * 选中格 endpointBg 实心白字 S-2 语言），网格区 3 列 × 4 行 = 12 格。
     */
    private abstract class TwelveGridPanel extends JPanel {
        /** 表头文案（MONTH = 年份数字 / YEAR = 跨段区间，纯数字 locale 无关）。 */
        abstract String headerText();

        /** 导航箭头步长（年；MONTH ±1 / YEAR ±12）。 */
        abstract void nav(int years);

        /** 格文案。 */
        abstract String cellLabel(int i);

        /** 格是否命中当前选中。 */
        abstract boolean isCellSelected(int i);

        /** 格是否为「今天」所在格（todayInk 提示）。 */
        abstract boolean isCellToday(int i);

        /** 格选定（落值 + 回调 + 收起由 onXxxPick 承接）。 */
        abstract void pick(int i);

        /**
         * 构造：面板不透明关闭（弹层底透出），点击走 {@link #handleClick(int, int)}
         * （自检与鼠标共用同一入口，CalendarPanel 同口径）。
         */
        TwelveGridPanel() {
            setOpaque(false);
            setLayout(new BorderLayout());
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { handleClick(e.getX(), e.getY()); }
            });
        }

        /** 网格左右留白（CalendarPanel.gridPad 同源公式）。 */
        int gridPad() { return AstDatePicker.this.theme().getSpaceSm(); }

        /** 网格行高（4 行均分日网格带 6×CELL_H）。 */
        int gridCellH() { return CELL_H * 6 / 4; }

        /** 网格列宽（3 列均分可用宽）。 */
        int gridCellW() { return (Math.max(CAL_W, getWidth()) - 2 * gridPad()) / 3; }

        /** 面板首选尺寸（与日面板同箱：宽 CAL_W、高含底部栏条带——视觉高度一致）。 */
        @Override public Dimension getPreferredSize() {
            return new Dimension(CAL_W, footerTopY() + FOOTER_H);
        }

        /** 点击命中：标题区导航（x<40 上月/上年，x>W-40 下月/下年）；网格区按格选定。 */
        void handleClick(int x, int y) {
            int W = getWidth();
            if (y < HEADER_H) {
                if (x < 40) { nav(-1); repaint(); return; }
                if (x > W - 40) { nav(1); repaint(); return; }
                return;
            }
            int bandY = HEADER_H + WEEKDAY_H;
            int cellH = gridCellH(), cellW = gridCellW();
            if (y >= bandY && y < bandY + 4 * cellH && x >= gridPad()) {
                int col = (x - gridPad()) / cellW;
                int row = (y - bandY) / cellH;
                if (col >= 0 && col < 3 && row >= 0 && row < 4) { pick(row * 3 + col); repaint(); }
            }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int W = getWidth(), H = getHeight();
            Color bg = AstDatePicker.this.theme().getFillBlank();
            Color borderC = AstDatePicker.this.theme().getControlBorder();
            int r = AstDatePicker.this.theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, W - 1.5f, H - 1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(borderC); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);

            // Header（纯数字文案 locale 无关；AstCalendar 月头同式粗体居中）
            String headerText = headerText();
            g2.setColor(AstDatePicker.this.theme().getTextPrimary());
            AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), bg, "AstDatePicker 粒度面板表头");
            g2.setFont(AstDatePicker.this.theme().getFontBase().deriveFont(Font.BOLD));
            FontMetrics hfm = g2.getFontMetrics();
            int hx = (W - hfm.stringWidth(headerText)) / 2;
            int hy = (HEADER_H - hfm.getHeight()) / 2 + hfm.getAscent();
            g2.drawString(headerText, hx, hy);

            // 月份导航 chevron（CalendarPanel 同款 16 栅格）
            int navSize = 16;
            int navY = (HEADER_H - navSize) / 2;
            Graphics2D lg = (Graphics2D) g2.create();
            lg.translate(16, navY);
            AstIcon.paintIcon(lg, AstIcon.Type.CHEVRON_LEFT, AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            lg.dispose();
            Graphics2D rg = (Graphics2D) g2.create();
            rg.translate(W - 16 - navSize, navY);
            AstIcon.paintIcon(rg, AstIcon.Type.CHEVRON_RIGHT, AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            rg.dispose();

            // 12 格（3×4）：选中格 endpointBg 实心白字（S-2 语言）/ 今日格 todayInk / 普通格 textPrimary
            int bandY = HEADER_H + WEEKDAY_H;
            int cellH = gridCellH(), cellW = gridCellW();
            g2.setFont(AstDatePicker.this.theme().getFontBase());
            FontMetrics cfm = g2.getFontMetrics();
            LocalDate today = LocalDate.now();
            for (int i = 0; i < 12; i++) {
                int cx = gridPad() + (i % 3) * cellW, cy = bandY + (i / 3) * cellH;
                boolean sel = isCellSelected(i);
                Color ink;
                if (sel) {
                    Color ep = AstDatePicker.this.endpointBg();
                    g2.setColor(ep);
                    g2.fill(new RoundRectangle2D.Float(cx + 2, cy + 2, cellW - 4, cellH - 4, 4, 4));
                    ink = Color.WHITE;
                    ElementTheme.check(ep.getRGB() == theme().getPrimary().getRGB(), "粒度选中格底应为主色原色, got " + ep);   // 白字豁免（2026-11-28）
                } else {
                    g2.setColor(bg);
                    g2.fill(new RoundRectangle2D.Float(cx + 2, cy + 2, cellW - 4, cellH - 4, 4, 4));
                    ink = isCellToday(i) ? AstDatePicker.this.todayInk() : AstDatePicker.this.theme().getTextPrimary();
                    AstDatePicker.this.assertContrast(ink, bg, "AstDatePicker 粒度格文字");
                }
                String label = cellLabel(i);
                int tx = cx + (cellW - cfm.stringWidth(label)) / 2;
                int ty = cy + (cellH - cfm.getHeight()) / 2 + cfm.getAscent();
                g2.setColor(ink);
                g2.drawString(label, tx, ty);
            }
            g2.dispose();
        }

        @Override public boolean contains(int x, int y) {
            return x >= 0 && x < getWidth() && y >= 0 && y < getHeight();
        }
    }

    /** 月面板（W12-T4）：显示年 12 个月格，选月 = 该月 1 日（值 "YYYY-MM"）。 */
    final class MonthPanel extends TwelveGridPanel {
        /** 显示年份（自检探针读：键盘跨年联动断言）。 */
        int viewYear;

        /** 以初始日所在年建面板。 */
        MonthPanel(LocalDate init) { this.viewYear = init.getYear(); }

        @Override String headerText() { return String.valueOf(viewYear); }

        @Override void nav(int years) { viewYear += years; }

        @Override String cellLabel(int i) { return AstMessages.getFmt("calendar.month.short", i + 1); }

        @Override boolean isCellSelected(int i) {
            return selectedDate != null && selectedDate.getYear() == viewYear
                    && selectedDate.getMonthValue() == i + 1;
        }

        @Override boolean isCellToday(int i) {
            LocalDate t = LocalDate.now();
            return t.getYear() == viewYear && t.getMonthValue() == i + 1;
        }

        @Override void pick(int i) { onMonthPick(LocalDate.of(viewYear, i + 1, 1)); }
    }

    /** 年面板（W12-T4）：12 年跨段页（页首 = (年/12)×12），选年 = 1 月 1 日（值 "yyyy"）。 */
    final class YearPanel extends TwelveGridPanel {
        /** 页首年（自检探针读：键盘跨段联动断言）。 */
        int pageStartYear;

        /** 以初始日所在年定位页。 */
        YearPanel(LocalDate init) { this.pageStartYear = (init.getYear() / 12) * 12; }

        /** 游标年出页 → 翻到所在页（键盘跨段联动）。 */
        void ensureYearVisible(int y) {
            if (y < pageStartYear || y >= pageStartYear + 12) pageStartYear = (y / 12) * 12;
        }

        @Override String headerText() { return pageStartYear + " - " + (pageStartYear + 11); }

        @Override void nav(int years) { pageStartYear += years; }

        @Override String cellLabel(int i) { return String.valueOf(pageStartYear + i); }

        @Override boolean isCellSelected(int i) {
            return selectedDate != null && selectedDate.getYear() == pageStartYear + i;
        }

        @Override boolean isCellToday(int i) { return LocalDate.now().getYear() == pageStartYear + i; }

        @Override void pick(int i) { onYearPick(LocalDate.of(pageStartYear + i, 1, 1)); }
    }

    /**
     * 周面板（W12-T4）：日网格 + 左侧 ISO 周数列（提示列），点击任意日格 = 选定该日所在周
     * （代表日 = 被点击日，值 = 该日 ISO "YYYY-Www"）。周内格（含相邻月溢出格）同周高亮。
     */
    final class WeekPanel extends JPanel {
        /** 显示月份（自检探针读；键盘游标/头部 chevron 联动改写——修复轮 1 起非 final）。 */
        LocalDate viewMonth;
        /** 当前悬停日（null = 无）。 */
        private LocalDate hoverDay;
        /** 面板自有动画管理器（弹层 reparent 后外部 anim 不达，CalendarPanel 同因）。 */
        private final AnimationManager hoverAnim = new AnimationManager(this);

        /** 以初始日所在月建面板。 */
        WeekPanel(LocalDate init) {
            this.viewMonth = init.withDayOfMonth(1);
            setOpaque(false);
            setLayout(new BorderLayout());
            hoverAnim.register(DAY_HOVER, theme().getAnimFast(), Easing::easeInOut);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { handleClick(e.getX(), e.getY()); }
                @Override public void mouseExited(MouseEvent e) { hoverDay = null; hoverAnim.goTo(DAY_HOVER, 0f); }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    LocalDate d = dateAt(e.getX(), e.getY());
                    if (d == null ? hoverDay == null : d.equals(hoverDay)) return;
                    hoverDay = d;
                    hoverAnim.go(DAY_HOVER, hoverAnim.getProgress(DAY_HOVER), d == null ? 0f : 1f);
                }
            });
        }

        /** 网格左右留白（CalendarPanel.gridPad 同源公式）。 */
        int gridPad() { return AstDatePicker.this.theme().getSpaceSm(); }

        /** 面板首选尺寸：日面板宽 + 周数列宽。 */
        @Override public Dimension getPreferredSize() {
            return new Dimension(CAL_W + WEEK_COL_W, footerTopY() + FOOTER_H);
        }

        /** 日网格区左缘 X（周数列之后）。 */
        private int gridX() { return gridPad() + WEEK_COL_W; }

        /** 坐标 → 日期（几何与 CalendarPanel.dateAt 同构，原点右移周数列）。 */
        private LocalDate dateAt(int x, int y) {
            if (y < HEADER_H + WEEKDAY_H || y >= HEADER_H + WEEKDAY_H + 6 * CELL_H) return null;
            if (x < gridX()) return null;
            int col = (x - gridX()) / CELL_W;
            int row = (y - HEADER_H - WEEKDAY_H) / CELL_H;
            if (col >= 0 && col < 7 && row >= 0 && row < 6) {
                LocalDate first = viewMonth.withDayOfMonth(1);
                LocalDate gridStart = first.minusDays(first.getDayOfWeek().getValue() % 7);
                return gridStart.plusDays(row * 7 + col);
            }
            return null;
        }

        /** 点击：标题区前后月导航（chevron 命中条带，CalendarPanel 同款）；日格 → 选定所在周。 */
        void handleClick(int x, int y) {
            int W = getWidth();
            if (y < HEADER_H) {
                if (x < 40) { viewMonth = viewMonth.minusMonths(1); repaint(); return; }
                if (x > W - 40) { viewMonth = viewMonth.plusMonths(1); repaint(); return; }
                return;
            }
            LocalDate d = dateAt(x, y);
            if (d != null) { AstDatePicker.this.onWeekPick(d); }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int W = getWidth(), H = getHeight();
            Color bg = AstDatePicker.this.theme().getFillBlank();
            Color borderC = AstDatePicker.this.theme().getControlBorder();
            int r = AstDatePicker.this.theme().getRadiusBase() * 2;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, W - 1.5f, H - 1.5f, r, r);
            g2.setColor(bg); g2.fill(rect);
            g2.setColor(borderC); g2.setStroke(new BasicStroke(1f)); g2.draw(rect);

            // Header（日面板同键同式）
            String headerText = AstMessages.getFmt("calendar.month.title",
                    String.valueOf(viewMonth.getYear()), String.valueOf(viewMonth.getMonthValue()));
            g2.setColor(AstDatePicker.this.theme().getTextPrimary());
            AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextPrimary(), bg, "AstDatePicker 周面板表头");
            g2.setFont(AstDatePicker.this.theme().getFontBase().deriveFont(Font.BOLD));
            FontMetrics hfm = g2.getFontMetrics();
            int hx = (W - hfm.stringWidth(headerText)) / 2;
            int hy = (HEADER_H - hfm.getHeight()) / 2 + hfm.getAscent();
            g2.drawString(headerText, hx, hy);

            // 月份导航 chevron（CalendarPanel/TwelveGridPanel 同款 16 栅格；修复轮 1 补鼠标换月）
            int navSize = 16;
            int navY = (HEADER_H - navSize) / 2;
            Graphics2D lg = (Graphics2D) g2.create();
            lg.translate(16, navY);
            AstIcon.paintIcon(lg, AstIcon.Type.CHEVRON_LEFT, AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            lg.dispose();
            Graphics2D rg = (Graphics2D) g2.create();
            rg.translate(W - 16 - navSize, navY);
            AstIcon.paintIcon(rg, AstIcon.Type.CHEVRON_RIGHT, AstDatePicker.this.theme().getTextRegular(), navSize, 0f);
            rg.dispose();

            // Weekday row（右移周数列；CalendarPanel 同键现取）
            g2.setFont(AstDatePicker.this.theme().getFontSmall());
            FontMetrics wfm = g2.getFontMetrics();
            g2.setColor(AstDatePicker.this.theme().getTextRegular());
            AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextRegular(), bg, "AstDatePicker 周面板星期行");
            for (int i = 0; i < 7; i++) {
                String wl = weekdayLabel(i);
                int cx = gridX() + i * CELL_W + (CELL_W - wfm.stringWidth(wl)) / 2;
                int cy = HEADER_H + (WEEKDAY_H - wfm.getHeight()) / 2 + wfm.getAscent();
                g2.drawString(wl, cx, cy);
            }

            // 周数列 + 日网格
            LocalDate first = viewMonth.withDayOfMonth(1);
            int firstDayOfWeek = first.getDayOfWeek().getValue() % 7;
            LocalDate gridStart = first.minusDays(firstDayOfWeek);
            java.time.temporal.WeekFields wf = java.time.temporal.WeekFields.ISO;
            LocalDate hv = hoverDay;
            float hoverP = hoverAnim.getProgress(DAY_HOVER);
            g2.setFont(theme().getFontSmall());
            FontMetrics wnm = g2.getFontMetrics();
            for (int row = 0; row < 6; row++) {
                LocalDate rowDate = gridStart.plusDays(row * 7);
                // 修复轮 1：周数标签取该行多数周——周日首列行的 ISO 周代表日是周四（+4，
                // 一行 7 天中 6 天属该 ISO 周）；行首周日的 ISO 周属上一周（跨周行错标）
                int wn = rowDate.plusDays(4).get(wf.weekOfWeekBasedYear());
                // 周数列（提示信息，textRegular 保证可读）
                String wnStr = String.valueOf(wn);
                int wnx = (WEEK_COL_W - wnm.stringWidth(wnStr)) / 2;
                int wny = HEADER_H + WEEKDAY_H + row * CELL_H + (CELL_H - wnm.getHeight()) / 2 + wnm.getAscent();
                g2.setColor(AstDatePicker.this.theme().getTextRegular());
                AstDatePicker.this.assertContrast(AstDatePicker.this.theme().getTextRegular(), bg, "AstDatePicker 周数列");
                g2.drawString(wnStr, wnx, wny);
            }
            g2.setFont(AstDatePicker.this.theme().getFontBase());
            FontMetrics dfm = g2.getFontMetrics();
            for (int row = 0; row < 6; row++) {
                for (int col = 0; col < 7; col++) {
                    int idx = row * 7 + col;
                    LocalDate cellDate = gridStart.plusDays(idx);
                    int cellX = gridX() + col * CELL_W;
                    int cellY = HEADER_H + WEEKDAY_H + row * CELL_H;
                    boolean isCurrentMonth = cellDate.getMonth() == viewMonth.getMonth()
                            && cellDate.getYear() == viewMonth.getYear();
                    boolean isHovered = hoverP > 0.01f && hv != null && cellDate.equals(hv);
                    // 修复轮 1：高亮按格逐日 ISO 周判定——周日首列一行横跨两个 ISO 周
                    // （行首周日属上 ISO 周、周一~六属下 ISO 周），行级判定会把高亮推到
                    // 下一行；保周日首列（与日面板网格/星期表头视觉一致）改为逐格判定，
                    // 选中 ISO 周的格子在哪里就在哪里高亮
                    boolean cellWeekSelected = selectedDate != null
                            && cellDate.get(wf.weekBasedYear()) == selectedDate.get(wf.weekBasedYear())
                            && cellDate.get(wf.weekOfWeekBasedYear()) == selectedDate.get(wf.weekOfWeekBasedYear());
                    Color ink;
                    if (cellWeekSelected) {
                        Color ep = AstDatePicker.this.endpointBg();
                        g2.setColor(ep);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        ink = Color.WHITE;
                        ElementTheme.check(ep.getRGB() == theme().getPrimary().getRGB(), "周选中格底应为主色原色, got " + ep);   // 白字豁免（2026-11-28）
                    } else if (isHovered) {
                        Color hvTint = lerp(bg, AstDatePicker.this.theme().getFillBase(), hoverP);
                        g2.setColor(hvTint);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        ink = AstDatePicker.this.theme().getTextPrimary();
                        AstDatePicker.this.assertContrast(ink, hvTint, "AstDatePicker 周格 hover");
                    } else {
                        g2.setColor(bg);
                        g2.fill(new RoundRectangle2D.Float(cellX + 2, cellY + 2, CELL_W - 4, CELL_H - 4, 4, 4));
                        ink = AstDatePicker.this.theme().getTextPrimary();
                        AstDatePicker.this.assertContrast(ink, bg, "AstDatePicker 周格文字");
                    }
                    g2.setColor(isCurrentMonth || cellWeekSelected ? ink : AstDatePicker.this.theme().getTextPlaceholder());
                    String dayStr = String.valueOf(cellDate.getDayOfMonth());
                    int dx = cellX + (CELL_W - dfm.stringWidth(dayStr)) / 2;
                    int dy = cellY + (CELL_H - dfm.getHeight()) / 2 + dfm.getAscent();
                    g2.drawString(dayStr, dx, dy);
                }
            }

            // 键盘激活日环形（W3-3 同语言，原点右移）
            if (AstDatePicker.this.kbdActiveDay != null) {
                long kIdx = java.time.temporal.ChronoUnit.DAYS.between(gridStart, AstDatePicker.this.kbdActiveDay);
                if (kIdx >= 0 && kIdx < 42) {
                    int kRow = (int) (kIdx / 7), kCol = (int) (kIdx % 7);
                    int kx = gridX() + kCol * CELL_W, ky2 = HEADER_H + WEEKDAY_H + kRow * CELL_H;
                    g2.setColor(AstDatePicker.this.theme().getFocusRing());
                    g2.setStroke(new BasicStroke(2f));
                    g2.draw(new RoundRectangle2D.Float(kx + 1.5f, ky2 + 1.5f, CELL_W - 3, CELL_H - 3, 4, 4));
                }
            }
            g2.dispose();
        }

        @Override public boolean contains(int x, int y) {
            return x >= 0 && x < getWidth() && y >= 0 && y < getHeight();
        }
    }

    // --- 区间弹层：左右两块日历面板 ---
    /**
     * 区间模式弹层面板，左右并排两块日历面板（左=起始月，右=起始月+1），
     * 各自独立翻月。使用 FlowLayout 水平排列。
     */
    private final class RangePanel extends JPanel {
        RangePanel() {
            // W1-2：有快捷列时 WEST=快捷列、CENTER=双日历；无快捷列维持纯 FlowLayout（历史布局逐位不变）
            if (shortcuts != null && shortcuts.length > 0) {
                setLayout(new BorderLayout(theme().getSpaceSm(), 0));
                setOpaque(false);
                JPanel panels = new JPanel(new FlowLayout(FlowLayout.CENTER, theme().getSpaceMd(), theme().getSpaceSm())); // S1：区间双面板 gap 12→16（md token），纵向维持 sm
                panels.setOpaque(false);
                leftPanel = new CalendarPanel(rangeStartMonth());
                rightPanel = new CalendarPanel(rangeStartMonth().plusMonths(1));
                panels.add(leftPanel);
                panels.add(rightPanel);
                add(new ShortcutPanel(), BorderLayout.WEST);
                add(panels, BorderLayout.CENTER);
            } else {
                setLayout(new FlowLayout(FlowLayout.CENTER, theme().getSpaceMd(), theme().getSpaceSm())); // S1：区间双面板 gap 12→16（md token），纵向维持 sm
                setOpaque(false);
                leftPanel = new CalendarPanel(rangeStartMonth());
                rightPanel = new CalendarPanel(rangeStartMonth().plusMonths(1));
                add(leftPanel);
                add(rightPanel);
            }
        }
        /** 首选尺寸不手工指定：由布局自动累加（历史教训：手算小于实际需求会让右面板折行）。 */
    }

    /**
     * 应用快捷项（点击路径）：按<b>点击时刻</b>求值区间 → setDateRange（含自动交换/触发框/重绘）→
     * fire dateChangeListener(startDate)（与手动选完区间同口径）→ 关闭弹层（Element Plus 同款）。
     */
    void applyShortcut(DateShortcut sc) {
        LocalDate[] r = sc.range();
        if (isDateDisabled(r[0]) || isDateDisabled(r[1])) return;   // A2：落点（起止两端）含禁用日 → 不应用（不关弹层）
        setDateRange(r[0], r[1]);
        if (dateChangeListener != null) dateChangeListener.accept(startDate);                                // legacy 槽先（原体）
        for (java.util.function.Consumer<LocalDate> l : dateChangeListeners.snapshot()) l.accept(startDate);   // A5 多播
        hideDatePicker();
    }

    /** 快捷列竖排容器（W1-2）。 */
    private final class ShortcutPanel extends JPanel {
        /**
         * 构建快捷列。
         */
        ShortcutPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
            setOpaque(false);
            for (final DateShortcut sc : shortcuts) add(new ShortcutItem(sc));
        }
    }

    /** 单个快捷项：自绘文字项（hover → todayInk 派生色，手型光标，M3-14 语义名=label）。 */
    private final class ShortcutItem extends AstAbstractComponent {
        private final DateShortcut sc;
        private boolean hover;

        /**
         * 构建快捷项。
         *
         * @param sc 快捷定义
         */
        ShortcutItem(final DateShortcut sc) {
            this.sc = sc;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                /** 进入：置 hover 并重绘。 */
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                /** 离开：清 hover 并重绘。 */
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                /** 点击：应用快捷区间。 */
                @Override public void mousePressed(MouseEvent e) { applyShortcut(sc); }
            });
        }

        @Override protected void selfCheck() {}
        /** 快捷项尺寸 150×32（pref=max=min 三口径统一，防 BoxLayout 压缩截断）。 */
        @Override public Dimension getPreferredSize() { return new Dimension(150, 32); }
        @Override public Dimension getMaximumSize() { return new Dimension(150, 32); }
        @Override public Dimension getMinimumSize() { return new Dimension(150, 32); }

        /** 绘制：左对齐文字（textRegular；hover → todayInk——primary 对面板底 AA 派生，与今日格同源）。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            g2.setFont(theme().getFontBody());
            Color ink = hover ? todayInk() : theme().getTextRegular();
            assertContrast(ink, theme().getFillBlank(), "AstDatePicker shortcut" + (hover ? " hover" : ""));
            g2.setColor(ink);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(sc.label(), theme().getSpaceSm(), (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }

        /** M3-14：惰性语义名 = 快捷文案（交互件口径）。 */
        @Override public javax.accessibility.AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new javax.swing.JComponent.AccessibleJComponent() {
                    /** 语义名 = 快捷文案。 */
                    @Override public String getAccessibleName() { return sc.label(); }
                };
            }
            return accessibleContext;
        }
    }

    // --- Self-check ---

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 区间端点实心底：主色沿"远离白字"方向加深到白字 ≥ 4.5:1（AstCascader/AstPagination 同式）。
     * <p>S-2 修复后单值模式选中日共用此色（与端点同一视觉语言）。
     * 原实现端点实心主色底配白字仅 2.78:1（light/dark），
     * 且注释声明"跳过对比度断言"——日期选中格非按钮实心，不适用 guidelines 的实心按钮白字例外。</p>
     */
    /** 端点底色：primary 原色（2026-11-28 提亮裁定；白字走实心填充豁免）。 */
    Color endpointBg() { return theme().getPrimary(); }

    /**
     * 今日格文字墨：主色对面板底 fillBlank 派生到 ≥ 4.5:1（light 与旧白底一致）。
     * <p>原实现今日格数字直接用生主色（对白 2.78:1，light/dark 不达 AA 且无断言）。</p>
     */
    Color todayInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 4.5f); }

    /**
     * 断言自检：null 初始值容忍与 null setter IAE、默认单值模式、EDT 实窗单值/区间
     * 两种模式的选值回调与回显。
     */
    @Override
    protected void selfCheck() {
        // Constructor: null initial → empty (no selection) picker, not an error
        AstDatePicker empty = new AstDatePicker(null);
        assert empty.getFormValue().isEmpty() : "null initial → empty picker";
        boolean threw = false;
        AstDatePicker dp0 = new AstDatePicker();
        try { dp0.setDate(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setDate";
        threw = false;
        try { dp0.setPlaceholder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null placeholder";
        threw = false;
        try { dp0.setDateChangeListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";
        // 迁自 AstDatePickerDemo（T1 断言审计）：默认非区间模式
        assert !dp0.isRangeMode() : "默认应为单值（非区间）模式";

        // ===== 单值模式功能测试 =====
        final Throwable[] err = {null};
        final LocalDate[] picked = new LocalDate[1];
        final JFrame[] holder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker SC"); holder[0] = jf; jf.setSize(800, 600); jf.setVisible(true);
                    LocalDate init = LocalDate.of(2026, 8, 21);
                    AstDatePicker dp = new AstDatePicker(init);
                    dp.setDateChangeListener(date -> picked[0] = date);
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(dp); jf.validate(); // 不 pack：pack 会把窗口压成首选小尺寸（弹层比窗口大时走独立窗口承载，分层窗格断言前提失效）
                    assert dp.getDate().equals(init) : "initial date";
                    dp.showDatePicker();
                    assert dp.isOpen() : "picker open";
                    JLayeredPane lp = jf.getLayeredPane();
                    AnimatedPopup popup = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) { popup = (AnimatedPopup) lp.getComponent(i); break; }
                    assert popup != null : "popup found";
                    // 回归断言（阴影外扩压缩）：弹层总尺寸 = 日历首选 + 2×阴影外扩，
                    // 日历面板按完整首选宽布局 —— 修复前被压缩 16px，网格左侧 8px 留白、
                    // 右侧 8px 被裁（左右边距不对称）
                    int padDp = AnimatedPopup.shadowPad();
                    assert popup.getWidth() == CAL_W + 2 * padDp
                            : "弹层宽 = CAL_W + 2×阴影外扩, got " + popup.getWidth();
                    assert popup.getHeight() == (footerTopY() + FOOTER_H) + 2 * padDp
                            : "弹层高 = 日历首选高 + 2×阴影外扩, got " + popup.getHeight();
                    // 网格绘制区 x∈[gp, gp+7×CELL_W]，左右留白各 gp（间距 S1：字面 8 → getSpaceSm() token 源，值不变）
                    int gp = theme().getSpaceSm();
                    assert CAL_W - (gp + 7 * CELL_W) == gp : "日历网格左右留白应对称（各 " + gp + "px）";
                    Component calPanel = null;
                    for (int i = 0; i < popup.getComponentCount(); i++) {
                        Component c = popup.getComponent(i);
                        if (c instanceof JPanel) { calPanel = c; break; }
                    }
                    if (calPanel == null) {
                        Container cc = popup.getContent();
                        for (int i = 0; i < cc.getComponentCount(); i++) if (cc.getComponent(i) instanceof JPanel) { calPanel = cc.getComponent(i); break; }
                    }
                    assert calPanel != null : "calendar panel found";
                    calPanel.setSize(CAL_W, footerTopY() + FOOTER_H);
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(CAL_W, footerTopY() + FOOTER_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    try { calPanel.paint(gg); } finally { gg.dispose(); }
                    int headerPx = img.getRGB(CAL_W / 2, 20);
                    int ha = (headerPx >>> 24) & 0xFF;
                    assert ha > 100 : "header rendered; alpha=" + ha;
                    int dayPx = img.getRGB(gp + 3 * CELL_W + CELL_W / 2, HEADER_H + WEEKDAY_H + 2 * CELL_H + CELL_H / 2);
                    int da = (dayPx >>> 24) & 0xFF;
                    assert da > 100 : "day cell rendered; alpha=" + da;
                    // ===== S-2 回归：单值选中日期必须有实心主色加深块（endpointBg 同一语言）=====
                    // 修复前单值 selectedDate 不参与绘制，选中格与普通格无异。
                    LocalDate selD = LocalDate.of(2026, 8, 21); // 初始选中日（本块 dp 的 selectedDate）
                    LocalDate sGridStart = LocalDate.of(2026, 8, 1)
                            .minusDays(LocalDate.of(2026, 8, 1).getDayOfWeek().getValue() % 7);
                    int sIdx = (int) java.time.temporal.ChronoUnit.DAYS.between(sGridStart, selD);
                    int sCol = sIdx % 7, sRow = sIdx / 7;
                    int selCx = gp + sCol * CELL_W + CELL_W / 2;
                    int selCy = HEADER_H + WEEKDAY_H + sRow * CELL_H + CELL_H / 2;
                    Color selPx = new Color(img.getRGB(selCx, selCy));
                    Color selExpected = dp.endpointBg();
                    int sDiff = Math.abs(selPx.getRed() - selExpected.getRed())
                            + Math.abs(selPx.getGreen() - selExpected.getGreen())
                            + Math.abs(selPx.getBlue() - selExpected.getBlue());
                    assert sDiff <= 6 : "单值选中格中心应为 endpointBg 实心底, px=" + selPx + " expected=" + selExpected;
                    // 选中格内必须存在白色文字笔画（数字以白色绘制）
                    boolean whiteInk = false;
                    for (int wy = HEADER_H + WEEKDAY_H + sRow * CELL_H + 4;
                         wy < HEADER_H + WEEKDAY_H + (sRow + 1) * CELL_H - 4 && !whiteInk; wy++) {
                        for (int wx = gp + sCol * CELL_W + 4;
                             wx < gp + (sCol + 1) * CELL_W - 4; wx++) {
                            Color wc = new Color(img.getRGB(wx, wy));
                            if (wc.getRed() >= 250 && wc.getGreen() >= 250 && wc.getBlue() >= 250) { whiteInk = true; break; }
                        }
                    }
                    assert whiteInk : "单值选中格内应存在白色数字笔画";
                    // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）；endpointBg 等值断言见上方
                    // 内容完整可见（2026-09-13）：底部「点击今天: YYYY-MM-DD」文字（含 ascent/descent）
                    // 必须带 padding 完整落在面板内 —— 此前面板首选高未计入底部栏完整高度，
                    // 文字基线正好压在面板底边，下半被裁（只见上半截）。
                    FontMetrics ffmF = calPanel.getFontMetrics(
                            AstDatePicker.this.theme().getFontSmall());
                    int fby = footerBaselineY(ffmF);
                    int footTop = footerTopY();
                    assert fby - ffmF.getAscent() >= footTop
                            : "底部栏文字必须落在日期网格之下: 文字顶=" + (fby - ffmF.getAscent())
                              + " 底栏顶=" + footTop;
                    assert fby + ffmF.getDescent() <= footerTopY() + FOOTER_H - 2
                            : "底部栏文字(含下延)必须完整在面板内: 文字底=" + (fby + ffmF.getDescent())
                              + " 面板高=" + (footerTopY() + FOOTER_H);
                    // 移入(contains)不得选中；点击(handleClick)才选中
                    LocalDate beforeRe = dp.getDate();
                    boolean hitRe = dp.calendarPanel.contains(134, 148);
                    assert hitRe : "day cell hit";
                    assert dp.getDate().equals(beforeRe) : "hover(contains) must NOT select; got " + dp.getDate();
                    dp.calendarPanel.handleClick(134, 148);
                    assert dp.getDate().equals(LocalDate.of(2026, 8, 12)) : "click(handleClick) should select 2026-08-12; got " + dp.getDate();
                    // 迁自 AstDatePickerDemo（T1 断言审计）：监听回调收到所选日期 + 单值选中后自动收起
                    assert picked[0] != null && picked[0].equals(LocalDate.of(2026, 8, 12))
                            : "监听回调应收到 2026-08-12, 实际=" + picked[0];
                    assert !dp.isOpen() : "单值选中后应自动收起";
                    dp.hideDatePicker();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t2) { err[0] = t2; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder[0] != null) { holder[0].dispose(); holder[0] = null; }
            }}); } catch (Throwable ignored) {}
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // FormValueProvider 取值契约（单值）
        AstDatePicker dpTest = new AstDatePicker();
        assert dpTest.getFormValue().isEmpty() : "DatePicker empty when no date";
        dpTest.setDate(LocalDate.of(2026, 8, 24));
        assert dpTest.getFormValue().equals("2026-08-24") : "DatePicker getFormValue, got " + dpTest.getFormValue();
        dpTest.setFormValue("");
        assert dpTest.getFormValue().isEmpty() : "DatePicker clear";

        // M3-14 无障碍基础：触发框（AstButton）AccessibleName = 当前显示值——未选 = 占位
        // （datepicker.placeholder）、选值 = 日期；updateInvokerText → invoker.setText →
        // AstButton.updateAccessibleName 已联动（选值/清空/区间/占位全路径），此处断言锁定该契约。
        String dpPh = AstMessages.get("datepicker.placeholder");
        assert dpPh.equals(dpTest.invoker.getAccessibleContext().getAccessibleName())
                : "DatePicker 未选态 invoker name 应为占位「选择日期」, got " + dpTest.invoker.getAccessibleContext().getAccessibleName();
        dpTest.setDate(LocalDate.of(2026, 8, 24));
        assert "2026-08-24".equals(dpTest.invoker.getAccessibleContext().getAccessibleName())
                : "DatePicker 选值后 invoker name 应联动为日期, got " + dpTest.invoker.getAccessibleContext().getAccessibleName();
        dpTest.clear();
        assert dpPh.equals(dpTest.invoker.getAccessibleContext().getAccessibleName())
                : "DatePicker clear 后 invoker name 应回落占位, got " + dpTest.invoker.getAccessibleContext().getAccessibleName();

        // 尺寸档位（LARGE>DEFAULT>SMALL）
        AstDatePicker dpSz = new AstDatePicker(LocalDate.of(2026, 8, 24));
        int hDef = dpSz.getPreferredSize().height;
        dpSz.setSize(AstDatePicker.SIZE_LARGE);
        int hL = dpSz.getPreferredSize().height;
        dpSz.setSize(AstDatePicker.SIZE_SMALL);
        int hS = dpSz.getPreferredSize().height;
        assert hL > hDef && hDef > hS : "DatePicker tier height monotonic LARGE>DEFAULT>SMALL, got " + hL + "/" + hDef + "/" + hS;
        // 最小高度不压缩（缺陷修复回归）：min.height == pref.height（触发框 0×0 最小尺寸不再下传）
        assert dpSz.getMinimumSize().height == hS : "DatePicker SMALL min height, got " + dpSz.getMinimumSize().height;
        dpSz.setSize(AstDatePicker.SIZE_DEFAULT);
        assert dpSz.getMinimumSize().height == hDef : "DatePicker DEFAULT min height, got " + dpSz.getMinimumSize().height;
        dpSz.setSize(AstDatePicker.SIZE_LARGE);
        assert dpSz.getMinimumSize().height == hL : "DatePicker LARGE min height, got " + dpSz.getMinimumSize().height;
        threw = false;
        try { dpSz.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "DatePicker invalid tier throws";

        // ===== 区间模式测试 =====
        AstDatePicker rdp = new AstDatePicker();
        rdp.setRangeMode(true);
        // 迁自 AstDatePickerDemo（T1 断言审计）：setRangeMode(true) 后开关应可读回
        assert rdp.isRangeMode() : "setRangeMode(true) 后 isRangeMode 应为 true";
        threw = false;
        try { rdp.setDateRange(null, LocalDate.now()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "区间 setDateRange(null,...) 必须抛 IllegalArgumentException";
        rdp.setDateRange(LocalDate.of(2026, 8, 20), LocalDate.of(2026, 8, 5)); // end<start → 自动交换
        LocalDate[] rng = rdp.getDateRange();
        assert rng[0].equals(LocalDate.of(2026, 8, 5)) && rng[1].equals(LocalDate.of(2026, 8, 20)) : "区间 end<start 自动交换, got " + rng[0] + "~" + rng[1];
        // 区间 form value
        assert rdp.getFormValue().equals("2026-08-05~2026-08-20") : "区间 getFormValue, got " + rdp.getFormValue();
        rdp.setFormValue("2026-08-01~2026-08-10");
        LocalDate[] rng2 = rdp.getDateRange();
        assert rng2[0].equals(LocalDate.of(2026, 8, 1)) && rng2[1].equals(LocalDate.of(2026, 8, 10)) : "区间 setFormValue roundtrip";
        // 迁自 AstDatePickerDemo（T1 断言审计）：区间模式 getDate 必须抛 ISE
        threw = false;
        try { rdp.getDate(); } catch (IllegalStateException e) { threw = true; }
        assert threw : "区间模式 getDate 必须抛 IllegalStateException";
        // 迁自 AstDatePickerDemo（T1 断言审计）：非区间模式 setDateRange 必须抛 ISE
        threw = false;
        try { new AstDatePicker().setDateRange(LocalDate.now(), LocalDate.now()); } catch (IllegalStateException e) { threw = true; }
        assert threw : "非区间模式 setDateRange 必须抛 IllegalStateException";
        // 非区间模式 getDateRange 抛异常
        threw = false;
        try { new AstDatePicker().getDateRange(); } catch (IllegalStateException e) { threw = true; }
        assert threw : "非区间模式 getDateRange 必须抛 IllegalStateException";
        // 行为级：点击-点击 + 区间/端点判定
        AstDatePicker cpk = new AstDatePicker();
        cpk.setRangeMode(true);
        cpk.onDayClick(LocalDate.of(2026, 8, 5), null);
        assert cpk.startSelected && cpk.getStartDate().equals(LocalDate.of(2026, 8, 5)) && !cpk.endSelected : "第一次点击设 start";
        cpk.onDayClick(LocalDate.of(2026, 8, 20), null);
        assert cpk.endSelected && cpk.getStartDate().equals(LocalDate.of(2026, 8, 5)) && cpk.getEndDate().equals(LocalDate.of(2026, 8, 20)) : "第二次点击设 end";
        assert cpk.inRange(LocalDate.of(2026, 8, 12)) : "区间内日期应 inRange";
        assert !cpk.inRange(LocalDate.of(2026, 8, 1)) : "区间前日期不应 inRange";
        assert cpk.isEndpoint(LocalDate.of(2026, 8, 5)) && cpk.isEndpoint(LocalDate.of(2026, 8, 20)) : "端点判定";
        // 第三次点击开启新一轮
        cpk.onDayClick(LocalDate.of(2026, 9, 1), null);
        assert cpk.startSelected && !cpk.endSelected && cpk.getStartDate().equals(LocalDate.of(2026, 9, 1)) : "第三轮重置 start";

        // 区间弹层：含 2 个 CalendarPanel
        final Throwable[] err3 = {null};
        final JFrame[] holder3 = {null};
        final AstDatePicker[] rppRef = {null};
        final AnimatedPopup[] popup3Ref = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker Range SC"); holder3[0] = jf; jf.setSize(900, 600); jf.setVisible(true);
                    AstDatePicker rpp = new AstDatePicker();
                    rpp.setRangeMode(true);
                    rpp.setDateRange(LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 20));
                    JPanel cpn = (JPanel) jf.getContentPane(); cpn.setLayout(new FlowLayout());
                    cpn.add(rpp);
                    // 必须先同步布局再 showDatePicker（但不得 pack()）：
                    //  - 不布局直接 show，rpp 边界尚未定，show 之后排队的 validate 会移动宿主，
                    //    触发弹层「宿主移动自动关闭」watcher，弹层在按下采样前就被关掉；
                    //  - pack() 会把窗口压成首选小尺寸，弹层经 PopupPositioner 翻转后盖满整个
                    //    内容面板，后面的「弹层外采样点」将不存在（外部点击判定是几何判定——
                    //    按在弹层 bounds 内不算外部点击，采样点必须在弹层之外才有意义）。
                    jf.validate();
                    rpp.showDatePicker();
                    try { Thread.sleep(60); } catch (Throwable ignore) {}
                    JLayeredPane lp3 = jf.getLayeredPane();
                    AnimatedPopup popup3 = null;
                    for (int i = 0; i < lp3.getComponentCount(); i++) if (lp3.getComponent(i) instanceof AnimatedPopup) { popup3 = (AnimatedPopup) lp3.getComponent(i); break; }
                    assert popup3 != null : "区间 popup 已挂载";
                    rppRef[0] = rpp; popup3Ref[0] = popup3;
                    int calCount = 0;
                    java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(popup3);
                    while (!q.isEmpty()) {
                        Container cur = q.poll();
                        for (int i = 0; i < cur.getComponentCount(); i++) {
                            Component ch = cur.getComponent(i);
                            if (ch instanceof CalendarPanel) calCount++;
                            if (ch instanceof Container) q.add((Container) ch);
                        }
                    }
                    assert calCount == 2 : "区间弹层应含 2 个 CalendarPanel，实际=" + calCount;
                    // 回归断言（阴影外扩压缩）：左右两块日历面板必须并排、完整落在
                    // 弹层内容区（阴影 pad 内侧），且各占完整首选宽 —— 修复前右面板
                    // 折行到不可见第二行，左面板右缘 8px 被裁
                    java.util.List<Component> rangeCals = new java.util.ArrayList<Component>();
                    java.util.Queue<Container> qc2 = new java.util.LinkedList<Container>(); qc2.add(popup3);
                    while (!qc2.isEmpty()) {
                        Container cur2 = qc2.poll();
                        for (int i = 0; i < cur2.getComponentCount(); i++) {
                            Component ch2 = cur2.getComponent(i);
                            if (ch2 instanceof CalendarPanel) rangeCals.add(ch2);
                            if (ch2 instanceof Container) qc2.add((Container) ch2);
                        }
                    }
                    int padRg = AnimatedPopup.shadowPad();
                    int rowYRg = -1;
                    for (Component c : rangeCals) {
                        Rectangle rb = javax.swing.SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), popup3);
                        assert rb.x >= padRg && rb.x + rb.width <= popup3.getWidth() - padRg
                                : "区间面板必须完整落在内容区: x=" + rb.x + " w=" + rb.width + " popupW=" + popup3.getWidth();
                        assert rb.y >= padRg && rb.y + rb.height <= popup3.getHeight() - padRg
                                : "区间面板必须完整落在内容区(纵向): y=" + rb.y + " h=" + rb.height;
                        assert c.getWidth() == CAL_W : "日历面板应占完整首选宽(含对称 8px 边距), got " + c.getWidth();
                        if (rowYRg < 0) rowYRg = rb.y; else assert rb.y == rowYRg : "左右面板必须并排（不得折行）";
                    }
                    assert rangeCals.size() == 2 && javax.swing.SwingUtilities.convertRectangle(
                            rangeCals.get(0).getParent(), rangeCals.get(0).getBounds(), popup3).x
                            < javax.swing.SwingUtilities.convertRectangle(
                            rangeCals.get(1).getParent(), rangeCals.get(1).getBounds(), popup3).x
                            : "起始面板必须在左、结束面板在右";
                    // 离屏绘制左面板（含区间高亮），确认不抛异常且表头已绘制
                    rpp.leftPanel.setSize(CAL_W, footerTopY() + FOOTER_H);
                    java.awt.image.BufferedImage img3 = new java.awt.image.BufferedImage(CAL_W, footerTopY() + FOOTER_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg3 = img3.createGraphics();
                    try { rpp.leftPanel.paint(gg3); } finally { gg3.dispose(); }
                    int ph = (img3.getRGB(CAL_W / 2, 20) >>> 24) & 0xFF;
                    assert ph > 100 : "区间左面板表头已绘制; alpha=" + ph;
                    // 内容完整可点（2026-09-13）：弹层内按下（含开动画快照期间按到弹层壳自身）
                    // 不得误关弹层 —— AnimatedPopup 的外部点击判定按「按下点是否落在弹层
                    // bounds 内」几何判定（修复前快照期 content 不可见，命中测试落到弹层下面
                    // 的组件，区间模式第一次点日期格即被吞掉且弹层消失，起止要 2-3 次才能选中）。
                    java.awt.event.MouseEvent insidePress = new java.awt.event.MouseEvent(
                            popup3, java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                            popup3.getWidth() / 2, popup3.getHeight() / 2, 1, false);
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(insidePress);
                } catch (Throwable t) { err3[0] = t; }
            }});
            // 泵队列：让上面 postEvent 的 MOUSE_PRESSED 先于本块派发
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert popup3Ref[0].getParent() != null : "弹层内按下后弹层仍应挂载（不得误关）";
                    assert rppRef[0].isOpen() : "弹层内按下后 isOpen 应保持 true";
                    // 弹层外按下（内容面板左下角，须真正落在弹层 bounds 之外——判定是几何判定）
                    // 必须照常关闭
                    Container content3 = holder3[0].getContentPane();
                    java.awt.Rectangle pbc = javax.swing.SwingUtilities.convertRectangle(
                            popup3Ref[0].getParent(), popup3Ref[0].getBounds(), content3);
                    int ox = 5, oy = content3.getHeight() - 5;                    // 左下角
                    if (pbc.contains(ox, oy)) { ox = content3.getWidth() - 5; }   // 右下角兜底
                    if (pbc.contains(ox, oy)) { oy = 5; }                          // 右上角兜底
                    assert !pbc.contains(ox, oy) : "前提：弹层外采样点不得落在弹层 bounds 内";
                    java.awt.event.MouseEvent outsidePress = new java.awt.event.MouseEvent(
                            content3, java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                            ox, oy, 1, false);
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(outsidePress);
                } catch (Throwable t) { err3[0] = t; }
            }});
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert !rppRef[0].isOpen() : "弹层外按下必须关闭弹层";
                } catch (Throwable t) { err3[0] = t; }
            }});
        } catch (Throwable t2) { err3[0] = t2; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder3[0] != null) { holder3[0].dispose(); holder3[0] = null; }
            }}); } catch (Throwable ignored) {}
        }
        if (err3[0] != null) throw new RuntimeException(err3[0]);

        // ===== 区间弹层快照期点击透传：开动画快照期间（content 不可见）点日期格必须一次选中 =====
        // 此前「误关」已由 AnimatedPopup 外部点击几何判定修复，本断言锚定剩余一半根因：
        // Swing 命中测试跳过不可见组件，点击事件全部落在弹层壳上，CalendarPanel 收不到
        // mouseClicked —— 弹层壳必须把 PRESSED/RELEASED/CLICKED 透传回 content 子树。
        final Throwable[] err5 = {null};
        final JFrame[] holder5 = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker Passthrough SC"); holder5[0] = jf; jf.setSize(900, 600); jf.setVisible(true);
                    AstDatePicker pt = new AstDatePicker();
                    pt.setRangeMode(true);
                    JPanel cpt = (JPanel) jf.getContentPane(); cpt.setLayout(new FlowLayout());
                    cpt.add(pt);
                    jf.validate();
                    pt.showDatePicker();
                    AnimatedPopup popup5 = pt.popup;
                    assert popup5.isSnapshotAnimating()
                            : "前提：show 后仍在开动画快照期";
                    // 左面板固定显示 2026-08，格中心 (134,148) = 2026-08-12（与单值 handleClick 断言同格）
                    pt.leftPanel.viewMonth = LocalDate.of(2026, 8, 1);
                    Point at = javax.swing.SwingUtilities.convertPoint(pt.leftPanel, 134, 148, popup5);
                    long when = System.currentTimeMillis();
                    // 模拟 LightweightDispatcher：快照期最深层可见组件是弹层壳，事件派发给壳
                    popup5.dispatchEvent(new java.awt.event.MouseEvent(popup5, java.awt.event.MouseEvent.MOUSE_PRESSED, when, 0, at.x, at.y, 1, false));
                    popup5.dispatchEvent(new java.awt.event.MouseEvent(popup5, java.awt.event.MouseEvent.MOUSE_RELEASED, when, 0, at.x, at.y, 1, false));
                    popup5.dispatchEvent(new java.awt.event.MouseEvent(popup5, java.awt.event.MouseEvent.MOUSE_CLICKED, when, 0, at.x, at.y, 1, false));
                    assert pt.startSelected && LocalDate.of(2026, 8, 12).equals(pt.getStartDate())
                            : "快照期点击日期格必须直接选中（首击不吞）, start=" + pt.getStartDate();
                    assert popup5.getParent() != null : "区间模式首击只设 start，弹层应保持打开";
                    pt.hideDatePicker();
                } catch (Throwable t) { err5[0] = t; }
            }});
        } catch (Throwable t2) { err5[0] = t2; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder5[0] != null) { holder5[0].dispose(); holder5[0] = null; }
            }}); } catch (Throwable ignored) {}
        }
        if (err5[0] != null) throw new RuntimeException(err5[0]);

        // ===== 区间会话首击不收起（用户实测缺陷：选起始日后弹层自动关闭，必须点开两次）=====
        // 真实时序复现：FlowLayout 宿主（demo 行布局同构，按首选宽重排）→ 开动画结束后
        // 经系统事件队列点击日格（Toolkit 级外部点击判定 + 组件监听都与真实点击同构）→
        // 泵 EDT 让 setText 触发的 revalidate 布局落地（真实时序里这就发生在点击后一瞬间）。
        // 根因：区间首击后触发框文案变宽（placeholder→日期）→ 宿主重排 → 弹层 invoker
        // （AstDatePicker 自身，见 showDatePicker 的 popup.show(this,...)）被 resize/move →
        // AnimatedPopup「宿主移动/缩放即关」watcher 误关弹层。
        final Throwable[] err6 = {null};
        final JFrame[] holder6 = {null};
        final AstDatePicker[] stRef = {null};
        final LocalDate[] listenerGot = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker range first-click SC"); holder6[0] = jf;
                    jf.setSize(900, 600); jf.setVisible(true);
                    AstDatePicker st = new AstDatePicker();
                    stRef[0] = st;
                    st.setRangeMode(true);
                    st.setPlaceholder("选"); // 短占位：首击后触发框文案必然变宽（重排确定性）
                    st.setDateChangeListener(new Consumer<LocalDate>() {
                        public void accept(LocalDate d) { listenerGot[0] = d; }
                    });
                    JPanel cp6 = (JPanel) jf.getContentPane(); cp6.setLayout(new FlowLayout());
                    cp6.add(st);
                    jf.validate();
                    st.showDatePicker();
                } catch (Throwable t) { err6[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> stRef[0].isOpen() && !stRef[0].popup.isSnapshotAnimating(), 3000, "range popup open animation done");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDatePicker st = stRef[0];
                    assert st.isOpen() && st.popup.getParent() != null : "前提：弹层已挂载";
                    st.leftPanel.viewMonth = LocalDate.of(2026, 8, 1);
                    st.repaintPanels();
                    // 第一次点击：格中心 (134,148) = 2026-08-12（与单值 handleClick 断言同格），
                    // 经系统事件队列派发（与真实点击同构：外部点击判定 + 组件监听都看到事件）
                    long w1 = System.currentTimeMillis();
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_PRESSED, w1, 0, 134, 148, 1, false));
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_RELEASED, w1, 0, 134, 148, 1, false));
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_CLICKED, w1, 0, 134, 148, 1, false));
                } catch (Throwable t) { err6[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> stRef[0].getStartDate() != null, 3000, "range first click set start date");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDatePicker st = stRef[0];
                    assert LocalDate.of(2026, 8, 12).equals(st.getStartDate())
                            : "首击应设起始 2026-08-12, got " + st.getStartDate();
                    assert st.isOpen() && st.popup.getParent() != null
                            : "区间首击后弹层必须保持打开（不得被宿主重排误关）, isOpen=" + st.isOpen()
                              + " parent=" + st.popup.getParent();
                    // 第二次点击：(162,170) = 2026-08-20 → 设 end 并收起
                    long w2 = System.currentTimeMillis();
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_PRESSED, w2, 0, 162, 170, 1, false));
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_RELEASED, w2, 0, 162, 170, 1, false));
                    Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new MouseEvent(
                            st.leftPanel, MouseEvent.MOUSE_CLICKED, w2, 0, 162, 170, 1, false));
                } catch (Throwable t) { err6[0] = t; }
            }});
            // 首击保持失败（弹层已被误关）时不再续跑二击断言——点击事件会因面板已拆除而被
            // 派发层丢弃，覆盖性的末端错误（"二击 end=null"）会掩盖真正的首击根因证据。
            if (err6[0] == null) SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstDatePicker st = stRef[0];
                    assert LocalDate.of(2026, 8, 20).equals(st.getEndDate())
                            : "二击应设终止 2026-08-20, got " + st.getEndDate();
                    assert !st.isOpen() : "区间两端齐后应自动收起";
                    assert listenerGot[0] != null && listenerGot[0].equals(LocalDate.of(2026, 8, 12))
                            : "区间完成回调应收到起始日期 2026-08-12, got " + listenerGot[0];
                } catch (Throwable t) { err6[0] = t; }
            }});
        } catch (Throwable t2) { err6[0] = t2; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder6[0] != null) { holder6[0].dispose(); holder6[0] = null; }
            }}); } catch (Throwable ignored) {}
        }
        if (err6[0] != null) throw new RuntimeException(err6[0]);

        // ===== 区间显示：分隔符键化整串（datepicker.range.separator，M2 同源比较）+ 两侧留白；表单值仍用 ASCII "~" =====
        String rangeSep = AstMessages.get("datepicker.range.separator");
        AstDatePicker sdp = new AstDatePicker();
        sdp.setRangeMode(true);
        assert sdp.getInvokerText().contains(rangeSep)
                : "区间显示应使用键化分隔符(" + rangeSep + ")，实际=" + sdp.getInvokerText();
        assert sdp.getInvokerText().indexOf('~') < 0
                : "区间显示文案不应再出现波浪号，实际=" + sdp.getInvokerText();
        sdp.setDateRange(LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 20));
        String shown = sdp.getInvokerText();
        assert shown.contains(rangeSep) && shown.indexOf('~') < 0 : "区间显示文案，实际=" + shown;
        assert shown.indexOf("  ") >= 0 : "两个日期之间必须有留白以拉开距离，实际=" + shown;
        assert sdp.getFormValue().equals("2026-08-05~2026-08-20")
                : "表单值仍须是 ASCII 波浪号（机器格式），实际=" + sdp.getFormValue();
        // 回填兼容：显示态文案（含「至」与两侧空白）也必须能解析
        sdp.clear();
        sdp.setFormValue(shown);
        LocalDate[] back = sdp.getDateRange();
        assert back[0].equals(LocalDate.of(2026, 8, 5)) && back[1].equals(LocalDate.of(2026, 8, 20))
                : "「至」分隔的显示文案必须能回填，实际=" + back[0] + "~" + back[1];

        // ===== hover 动画：触发框描边 + 日历格底纹（绘制级 + 行为级）=====
        final Throwable[] err4 = {null};
        final JFrame[] holder4 = {null};
        final AstDatePicker[] hoverPicker = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker Hover SC"); holder4[0] = jf; jf.setSize(800, 600); jf.setVisible(true);
                    AstDatePicker hp = new AstDatePicker(LocalDate.of(2026, 8, 21));
                    hoverPicker[0] = hp;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(hp); jf.pack();

                    // --- 触发框 hover：静止态无描边；进度到 1 时框边像素必须改变 ---
                    assert hp.boxHoverProgress() == 0f : "初始不应有 hover 描边, got " + hp.boxHoverProgress();
                    hp.setSize(hp.getPreferredSize());
                    hp.doLayout();
                    java.awt.image.BufferedImage box0 = paintTo(hp);
                    hp.anim.setProgress(AstDatePicker.BOX_HOVER, 1f);
                    java.awt.image.BufferedImage box1 = paintTo(hp);
                    int edgeDiff = 0;
                    for (int y = hp.getHeight() / 4; y < hp.getHeight() * 3 / 4; y++) {
                        if (box0.getRGB(0, y) != box1.getRGB(0, y)) edgeDiff++;
                    }
                    assert edgeDiff > 0 : "hover 描边必须改变触发框左边缘像素（实际无变化）";
                    hp.anim.setProgress(AstDatePicker.BOX_HOVER, 0f);

                    // --- 日历格 hover：绘制级像素断言 ---
                    CalendarPanel cpp = hp.calendarPanel;
                    cpp.viewMonth = LocalDate.of(2026, 8, 1);
                    cpp.setSize(CAL_W, footerTopY() + FOOTER_H);
                    cpp.setHoverDay(null);
                    cpp.forceHoverProgress(0f);
                    java.awt.image.BufferedImage d0 = paintTo(cpp);
                    LocalDate hd = LocalDate.of(2026, 8, 12);
                    LocalDate gridStart = LocalDate.of(2026, 8, 1)
                            .minusDays(LocalDate.of(2026, 8, 1).getDayOfWeek().getValue() % 7);
                    int idx = (int) java.time.temporal.ChronoUnit.DAYS.between(gridStart, hd);
                    int hCol = idx % 7, hRow = idx / 7;
                    cpp.setHoverDay(hd);
                    cpp.forceHoverProgress(1f);
                    java.awt.image.BufferedImage d1 = paintTo(cpp);
                    int hx0 = theme().getSpaceSm() + hCol * CELL_W, hy0 = HEADER_H + WEEKDAY_H + hRow * CELL_H; // S1：网格留白 token 源
                    int hoveredDiff = countDiff(d0, d1, hx0 + 3, hy0 + 3, hx0 + CELL_W - 3, hy0 + CELL_H - 3);
                    // 对照组：同一行的下一格未被悬停，不得有任何变化
                    int cx0 = theme().getSpaceSm() + ((hCol + 1) % 7) * CELL_W;
                    int ctrlDiff = countDiff(d0, d1, cx0 + 3, hy0 + 3, cx0 + CELL_W - 3, hy0 + CELL_H - 3);
                    assert hoveredDiff > 20 : "悬停格必须出现可见底纹，diff=" + hoveredDiff;
                    assert ctrlDiff == 0 : "未被悬停的格子不得发生变化，diff=" + ctrlDiff;
                    assert cpp.getHoverDay().equals(hd) : "悬停日期记录错误";
                    cpp.setHoverDay(null);
                    cpp.forceHoverProgress(0f);
                } catch (Throwable t) { err4[0] = t; }
            }});
        } catch (Throwable t2) { err4[0] = t2; }

        // 行为级：真实派发 mouseEntered / mouseExited，动画在 EDT 上跑完后进度应到位
        if (err4[0] == null) {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    hoverPicker[0].invoker.dispatchEvent(new MouseEvent(hoverPicker[0].invoker,
                            MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 5, 5, 0, false));
                }});
                AwaitUtil.edtAwait(() -> hoverPicker[0].boxHoverProgress() > 0.9f, 3000, "date invoker hover border faded in");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert hoverPicker[0].boxHoverProgress() > 0.9f
                                : "mouseEntered 后 180ms 描边应淡入到 1，实际=" + hoverPicker[0].boxHoverProgress();
                        hoverPicker[0].invoker.dispatchEvent(new MouseEvent(hoverPicker[0].invoker,
                                MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 5, 5, 0, false));
                    } catch (Throwable t) { err4[0] = t; }
                }});
                AwaitUtil.edtAwait(() -> hoverPicker[0].boxHoverProgress() < 0.1f, 3000, "date invoker hover border faded out");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        assert hoverPicker[0].boxHoverProgress() < 0.1f
                                : "mouseExited 后描边应淡出到 0，实际=" + hoverPicker[0].boxHoverProgress();
                    } catch (Throwable t) { err4[0] = t; }
                }});
            } catch (Throwable t) { err4[0] = t; }
        }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder4[0] != null) { holder4[0].dispose(); holder4[0] = null; }
            }});
        } catch (Throwable ignored) {}
        if (err4[0] != null) throw new RuntimeException(err4[0]);

        // ---- 四主题对比度矩阵：区间端点白字 on 主色底 / 今日格主色文字 on fillBlank 面板底（现状绘制色）----
        String savedDpTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）；endpointBg 等值断言见绘制处
                assertContrast(todayInk(), theme().getFillBlank(), tn + " AstDatePicker 今日格文字 on fillBlank 底");
                // Wave3 ⑥ N1：日历面板外框描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstDatePicker 面板外框 on fillBlank (1.4.11)", 3.0f);
                // Wave3 ⑥：触发框 hover 末态描边 + invalid 边框（派生墨，1.4.11 ≥3:1）
                assertContrast(org.swelement.core.ElementTheme.ensureContrast(
                                theme().getPrimary(), theme().getFillBlank(), 3.0f),
                        theme().getFillBlank(), tn + " AstDatePicker hover 描边末态 (1.4.11)", 3.0f);
                assertContrast(invalidInk(), theme().getFillBlank(),
                        tn + " AstDatePicker invalid 边框 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedDpTheme);
        }
        assert savedDpTheme.equals(theme().getName()) : "DatePicker 对比度矩阵后主题现场应恢复";

        // ---- dark 白底回归：面板底 token 化后，深色主题下面板底像素应为 fillBlank ----
        // （走真实 show 路径取日历面板离屏绘制；直接 paint 字段无弹层 alpha，采样必为透明）
        String savedDpDarkTheme = theme().getName();
        final Throwable[] dpDarkErr = {null};
        final JFrame[] dpDarkHolder = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    AstDatePicker dp = new AstDatePicker(java.time.LocalDate.of(2026, 8, 21));
                    JFrame jfd = new JFrame("DatePicker dark SC"); dpDarkHolder[0] = jfd;
                    jfd.setSize(800, 600); jfd.setVisible(true);
                    JPanel cpd = (JPanel) jfd.getContentPane(); cpd.setLayout(new FlowLayout());
                    cpd.add(dp); jfd.validate(); // 不 pack：同上，保留 800×600 窗口尺寸
                    dp.showDatePicker();
                    JLayeredPane lpd = jfd.getLayeredPane();
                    AnimatedPopup popupD = null;
                    for (int i = 0; i < lpd.getComponentCount(); i++) if (lpd.getComponent(i) instanceof AnimatedPopup) { popupD = (AnimatedPopup) lpd.getComponent(i); break; }
                    assert popupD != null : dark + " popup found";
                    Component calPanelD = null;
                    for (int i = 0; i < popupD.getComponentCount(); i++) {
                        Component c = popupD.getComponent(i);
                        if (c instanceof JPanel) { calPanelD = c; break; }
                    }
                    if (calPanelD == null) {
                        Container ccd = popupD.getContent();
                        for (int i = 0; i < ccd.getComponentCount(); i++) if (ccd.getComponent(i) instanceof JPanel) { calPanelD = ccd.getComponent(i); break; }
                    }
                    assert calPanelD != null : dark + " calendar panel found";
                    calPanelD.setSize(CAL_W, footerTopY() + FOOTER_H);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            CAL_W, footerTopY() + FOOTER_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { calPanelD.paint(dgg); } finally { dgg.dispose(); }
                    Color dfb = theme().getFillBlank();
                    // 头部左侧空白区（避开标题文字与 ‹ › 按钮）
                    int px = dimg.getRGB(70, 14);
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 日期面板底应为 fillBlank, px=" + px;
                    // S-2 dark 回归：单值选中格中心同样为 endpointBg 实心底（跨主题证据）
                    LocalDate dSel = LocalDate.of(2026, 8, 21); // 本块 dp 的 selectedDate
                    LocalDate dGS = LocalDate.of(2026, 8, 1)
                            .minusDays(LocalDate.of(2026, 8, 1).getDayOfWeek().getValue() % 7);
                    int dIdx = (int) java.time.temporal.ChronoUnit.DAYS.between(dGS, dSel);
                    Color dSelPx = new Color(dimg.getRGB(
                            theme().getSpaceSm() + (dIdx % 7) * CELL_W + CELL_W / 2, // S1：网格留白 token 源
                            HEADER_H + WEEKDAY_H + (dIdx / 7) * CELL_H + CELL_H / 2));
                    Color dExp = dp.endpointBg();
                    int dSelDiff = Math.abs(dSelPx.getRed() - dExp.getRed())
                            + Math.abs(dSelPx.getGreen() - dExp.getGreen())
                            + Math.abs(dSelPx.getBlue() - dExp.getBlue());
                    assert dSelDiff <= 6 : dark + " 单值选中格中心应为 endpointBg, px=" + dSelPx + " expected=" + dExp;
                    dp.hideDatePicker();
                    jfd.dispose(); dpDarkHolder[0] = null;
                }
            } catch (Throwable t) { dpDarkErr[0] = t; }
        }}); } catch (Throwable t) { dpDarkErr[0] = t; }
        finally {
            final JFrame f = dpDarkHolder[0];
            if (f != null) try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); } }); } catch (Throwable ignored) { }
        }
        org.swelement.core.theme.ThemeManager.setCurrent(savedDpDarkTheme);
        if (dpDarkErr[0] != null) throw new RuntimeException(dpDarkErr[0]);
        assert savedDpDarkTheme.equals(theme().getName()) : "DatePicker dark 分支后主题现场应恢复";

        // ===== 缺陷修复回归（小窗口弹层遮挡）：弹层"置于窗口之上"的两级保证 =====
        // 场景A：窗口放得下弹层 → 弹层 bounds 必须 ⊆ 分层窗格 bounds（方向翻转/贴边钳制约束在
        //        窗口内；旧实现按屏幕定位，窗口缩小时日历被窗口边缘裁掉）。
        // 场景B：窗口比弹层还小 → 独立无框 JWindow 承载，屏幕坐标定位完整可见，关闭后释放。
        final Throwable[] errClip = {null};
        final JFrame[] holderClip = {null};
        final AnimatedPopup[] clipPopup = {null};
        final Window[] extWin = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    // 场景A：460×420（弹层 284×300 放得下），触发框放窗口底部
                    // → BELOW 在窗口内放不下，必须翻到 ABOVE 或贴边钳制
                    JFrame jf = new JFrame("DatePicker small-window SC"); holderClip[0] = jf;
                    jf.setSize(460, 420); jf.setVisible(true);
                    AstDatePicker sp = new AstDatePicker(LocalDate.of(2026, 8, 21));
                    JPanel cpA = new JPanel(new BorderLayout());
                    cpA.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
                    cpA.add(sp, BorderLayout.SOUTH);
                    jf.setContentPane(cpA);
                    jf.validate();
                    sp.showDatePicker();
                    JLayeredPane lpA = jf.getLayeredPane();
                    AnimatedPopup pcA = null;
                    for (int i = 0; i < lpA.getComponentCount(); i++)
                        if (lpA.getComponent(i) instanceof AnimatedPopup) {
                            pcA = (AnimatedPopup) lpA.getComponent(i); break;
                        }
                    assert pcA != null : "场景A：弹层应挂分层窗格";
                    Rectangle pb = pcA.getBounds(), lb = lpA.getBounds();
                    assert lb.contains(pb) : "场景A：弹层必须完整落在窗口内: popup=" + pb + " lp=" + lb;
                    clipPopup[0] = pcA;
                    sp.hideDatePicker(); // 淡出后移除，父容器断言放到下一 EDT 块
                } catch (Throwable t) { errClip[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> clipPopup[0].getParent() == null, 3000, "scenario-A popup removed after fade-out");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert clipPopup[0].getParent() == null : "场景A：关闭后弹层应从分层窗格移除";
                    if (holderClip[0] != null) { holderClip[0].dispose(); holderClip[0] = null; } // 场景A 窗口释放（残留可显示窗口会挂住 JVM）
                    // 场景B：260×200（弹层放不下）→ 独立无框窗口承载，完整可见
                    JFrame jf = new JFrame("DatePicker tiny-window SC"); holderClip[0] = jf;
                    jf.setSize(260, 200); jf.setVisible(true);
                    AstDatePicker tp = new AstDatePicker(LocalDate.of(2026, 8, 21));
                    JPanel cpB = new JPanel(new BorderLayout());
                    cpB.add(tp, BorderLayout.NORTH);
                    jf.setContentPane(cpB);
                    jf.validate();
                    tp.showDatePicker();
                    AnimatedPopup pcB = tp.popup;
                    assert pcB.getParent() != null : "场景B：弹层应已挂载";
                    assert !(pcB.getParent() instanceof JLayeredPane) : "场景B：窗口放不下时不应挂分层窗格";
                    assert pcB.isShowing() : "场景B：独立窗口承载的日历应可见";
                    Window ext = SwingUtilities.getWindowAncestor(pcB);
                    assert ext != null && ext != jf && ext instanceof JWindow : "场景B：应由独立无框窗口承载";
                    assert ext.isVisible() : "场景B：独立窗口应可见";
                    Rectangle scr = GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
                    assert scr.contains(ext.getBounds()) : "场景B：独立窗口应整体在屏幕内: " + ext.getBounds();
                    clipPopup[0] = pcB;
                    extWin[0] = ext;
                    tp.hideDatePicker(); // 淡出 + dispose 断言放到下一 EDT 块
                } catch (Throwable t) { errClip[0] = t; }
            }});
            AwaitUtil.edtAwait(() -> clipPopup[0].getParent() == null && !extWin[0].isDisplayable(), 3000, "scenario-B popup removed and window disposed");
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert clipPopup[0].getParent() == null : "场景B：关闭后弹层应脱离承载窗口";
                assert !extWin[0].isDisplayable() : "场景B：承载窗口应已 dispose（残留会挂住 AWT）";
            }});
        } catch (Throwable t2) { errClip[0] = t2; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holderClip[0] != null) { holderClip[0].dispose(); holderClip[0] = null; }
            }}); } catch (Throwable ignored) {}
        }
        if (errClip[0] != null) throw new RuntimeException(errClip[0]);

        // ===== W1-2 快捷选项：IAE / 弹层含 N 项 / 点击 today 全链路（求值-选值-监听-关闭）=====
        boolean scThrew = false;
        AstDatePicker scDp = new AstDatePicker();
        scDp.setRangeMode(true);
        try { scDp.setShortcuts((DateShortcut[]) null); } catch (IllegalArgumentException iae) { scThrew = true; }
        assert scThrew : "null shortcuts 数组必须 IAE"; scThrew = false;
        try { scDp.setShortcuts(DateShortcut.today(), null); } catch (IllegalArgumentException iae) { scThrew = true; }
        assert scThrew : "null 元素必须 IAE"; scThrew = false;
        try { DateShortcut.lastNDays(0); } catch (IllegalArgumentException iae) { scThrew = true; }
        assert scThrew : "lastNDays(0) 必须 IAE"; scThrew = false;
        try { DateShortcut.of("  ", () -> null); } catch (IllegalArgumentException iae) { scThrew = true; }
        assert scThrew : "空白 label 必须 IAE"; scThrew = false;
        try { DateShortcut.of("坏供给", () -> new LocalDate[]{LocalDate.now(), null}).range(); }
        catch (IllegalArgumentException iae) { scThrew = true; }
        assert scThrew : "供给器返回含 null 必须 IAE";
        assert scDp.getShortcuts().length == 0 : "未设置时 getShortcuts 为空数组";
        scDp.setShortcuts(DateShortcut.today(), DateShortcut.thisMonth());
        assert scDp.getShortcuts().length == 2 : "设置后长度可读";
        scDp.setShortcuts();                                     // 空数组 = 清空
        assert scDp.getShortcuts().length == 0 : "空数组清空";

        final AstDatePicker scPick = new AstDatePicker();
        scPick.setRangeMode(true);
        scPick.setShortcuts(DateShortcut.today(), DateShortcut.lastNDays(7), DateShortcut.thisMonth());
        final int[] scFired = {0};
        scPick.setDateChangeListener(d -> scFired[0]++);
        final Throwable[] scErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker SC shortcuts"); jf.setSize(900, 600); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(scPick); jf.validate();
                        scPick.showDatePicker();
                        assert scPick.isOpen();
                        // 弹层内找 ShortcutPanel（含 2 个 ShortcutItem 的容器）
                        JLayeredPane lp = jf.getLayeredPane();
                        java.util.List<ShortcutItem> items = new java.util.ArrayList<ShortcutItem>();
                        for (int i = 0; i < lp.getComponentCount(); i++) {
                            Component c = lp.getComponent(i);
                            if (c instanceof AnimatedPopup) collectShortcutItems((Container) c, items);
                        }
                        assert items.size() == 3 : "弹层应含 3 个快捷项，实际=" + items.size();
                        // 首项 accessible 语义名 = i18n「今天」
                        assert AstMessages.get("datepicker.shortcut.today").equals(
                                items.get(0).getAccessibleContext().getAccessibleName()) : "快捷项语义名 = 文案";
                        // 点击 today：[today,today] + 监听 1 次 + 关闭
                        ShortcutItem first = items.get(0);
                        first.dispatchEvent(new MouseEvent(first, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                first.getWidth() / 2, first.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
                        LocalDate[] got = scPick.getDateRange();
                        LocalDate t = LocalDate.now();
                        assert t.equals(got[0]) && t.equals(got[1])
                                : "点击 today 应选中 [今日,今日]，got=" + got[0] + "~" + got[1];
                        assert scFired[0] == 1 : "快捷点击应 fire 监听恰一次，fired=" + scFired[0];
                        assert !scPick.isOpen() : "快捷点击后应关闭弹层";
                        // 近 7 天口径：[今日-6, 今日]（重开弹层取第 2 项）
                        scPick.showDatePicker();
                        items.clear();
                        for (int i = 0; i < lp.getComponentCount(); i++) {
                            Component c = lp.getComponent(i);
                            if (c instanceof AnimatedPopup) collectShortcutItems((Container) c, items);
                        }
                        items.get(1).dispatchEvent(new MouseEvent(items.get(1), MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                                items.get(1).getWidth() / 2, items.get(1).getHeight() / 2, 1, false, MouseEvent.BUTTON1));
                        got = scPick.getDateRange();
                        assert t.minusDays(6).equals(got[0]) && t.equals(got[1])
                                : "近 7 天应选中 [今日-6,今日]，got=" + got[0] + "~" + got[1];
                    } finally { jf.dispose(); }
                } catch (Throwable t) { scErr[0] = t; }
            }});
        } catch (Throwable t) { scErr[0] = t; }
        if (scErr[0] != null) throw new RuntimeException(scErr[0]);

        // ===== W3-3 弹层键盘（单值模式）：游标初始化 / 移日 / 翻月联动 / Enter 选定 / 关闭装卸 =====
        final AstDatePicker kd = new AstDatePicker(LocalDate.of(2026, 8, 21));
        final LocalDate[] kbPicked = new LocalDate[1];
        kd.setDateChangeListener(d -> kbPicked[0] = d);
        final Throwable[] kbErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker kbd SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(kd); jf.validate();
                        kd.showDatePicker();
                        assert kd.isOpen();
                        assert LocalDate.of(2026, 8, 21).equals(kd.getKeyboardActiveDay()) : "游标初始 = 选中日";
                        javax.swing.InputMap kim = kd.getInputMap(WHEN_IN_FOCUSED_WINDOW);
                        assert kim.get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0)) != null
                                : "弹层开：方向键绑定应就位";
                        // 动作直驱（确定性；真实键派发依赖窗口焦点）
                        javax.swing.Action act = kd.getActionMap().get("dpk-right");
                        assert act != null : "dpk-right 动作应注册";
                        act.actionPerformed(new java.awt.event.ActionEvent(kd, 0, "dpk-right"));
                        assert LocalDate.of(2026, 8, 22).equals(kd.getKeyboardActiveDay()) : "→ 移日 +1";
                        kd.getActionMap().get("dpk-down").actionPerformed(new java.awt.event.ActionEvent(kd, 0, "dpk-down"));
                        assert LocalDate.of(2026, 8, 29).equals(kd.getKeyboardActiveDay()) : "↓ 移日 +7";
                        kd.getActionMap().get("dpk-pgup").actionPerformed(new java.awt.event.ActionEvent(kd, 0, "dpk-pgup"));
                        assert LocalDate.of(2026, 7, 29).equals(kd.getKeyboardActiveDay()) : "PgUp 翻月带日同移";
                        assert kd.calendarPanel.viewMonth.equals(LocalDate.of(2026, 7, 1)) : "视图月随游标翻";
                        kd.getActionMap().get("dpk-enter").actionPerformed(new java.awt.event.ActionEvent(kd, 0, "dpk-enter"));
                        assert LocalDate.of(2026, 7, 29).equals(kd.getDate()) : "Enter 选定激活日";
                        assert LocalDate.of(2026, 7, 29).equals(kbPicked[0]) : "Enter 走既有路径 fire 监听";
                        assert !kd.isOpen() : "Enter 后弹层收起（单值模式）";
                        assert kd.getKeyboardActiveDay() == null : "关闭清游标（防陈旧）";
                        assert kim.get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0)) == null
                                : "弹层关：方向键绑定应摘除";
                    } finally { jf.dispose(); }
                } catch (Throwable t) { kbErr[0] = t; }
            }});
        } catch (Throwable t) { kbErr[0] = t; }
        if (kbErr[0] != null) throw new RuntimeException(kbErr[0]);

        // ===== A2：禁用四路（setEnabled 真正生效）=====
        // ①程序开合被拦 ②值设置照常（表单只读回填场景）
        AstDatePicker dpA2 = new AstDatePicker();
        dpA2.setEnabled(false);
        dpA2.showDatePicker();
        assert !dpA2.isOpen() : "禁用下 showDatePicker 不应打开";
        dpA2.toggle();
        assert !dpA2.isOpen() : "禁用下 toggle 不应打开";
        dpA2.setDate(LocalDate.of(2026, 11, 8));
        assert dpA2.getDate() != null : "禁用下 setDate 应照常";
        dpA2.setEnabled(true);

        // ③开着弹层时禁用→自动收起 ④触发框点击被拦（EDT 可见窗，复用本文件弹层用例范式）
        final AstDatePicker dpA2e = new AstDatePicker();
        final Throwable[] a2Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker A2 SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(dpA2e); jf.validate();
                        dpA2e.showDatePicker();
                        assert dpA2e.isOpen() : "前提：弹层开着";
                        dpA2e.setEnabled(false);
                        assert !dpA2e.isOpen() : "禁用应立即收起开着的弹层";
                        assert !dpA2e.invoker.isEnabled() : "禁用应级联触发框（Swing setEnabled 不传染子组件）";
                        dpA2e.invoker.doClick();
                        assert !dpA2e.isOpen() : "禁用下触发框 doClick 不应打开弹层";
                        // 对照：恢复启用后点击应可正常打开（防过度拦截）
                        dpA2e.setEnabled(true);
                        dpA2e.invoker.doClick();
                        assert dpA2e.isOpen() : "恢复启用后 doClick 应可正常打开";
                        dpA2e.hideDatePicker();
                        assert !dpA2e.isOpen();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { a2Err[0] = t; }
            }});
        } catch (Throwable t) { a2Err[0] = t; }
        if (a2Err[0] != null) throw new RuntimeException(a2Err[0]);

        // ===== A2：日期禁用八断言（spec §8）=====
        // ① 谓词设置 + 禁用日点击 no-op + 正常日可选（onDayClick 直调：日格/footer/键盘三路汇聚门范式）
        AstDatePicker dd = new AstDatePicker();
        dd.setDate(LocalDate.of(2026, 11, 8));
        dd.setDisabledDate(d -> d.isAfter(LocalDate.of(2026, 11, 10)));
        dd.onDayClick(LocalDate.of(2026, 11, 12), null);
        assert LocalDate.of(2026, 11, 8).equals(dd.getDate()) : "禁用日点击不应改值";
        dd.onDayClick(LocalDate.of(2026, 11, 9), null);
        assert LocalDate.of(2026, 11, 9).equals(dd.getDate()) : "正常日应可选";
        // 已设禁用值不回退（setDisabledDate javadoc + datepicker.md 两处承诺；终审 5b）：上文谓词（>11-10）仍生效时程序
        // setDate 写入禁用日 11-12（值确有变化 11-09→11-12，非同值空写），再换谓词命中该值——两路均不回退
        dd.setDate(LocalDate.of(2026, 11, 12)); dd.setDisabledDate(d -> d.equals(LocalDate.of(2026, 11, 12))); assert LocalDate.of(2026, 11, 12).equals(dd.getDate()) : "已设禁用值不应回退";

        // ② min/max 便捷边界（当天可选）+ 便捷重载覆盖既有谓词 + null 清除
        //（isDateDisabled 包私有——selfCheck 同类可直访，勿造 Public 别名）
        AstDatePicker dm = new AstDatePicker();
        dm.setMinDate(LocalDate.of(2026, 11, 5));
        assert !dm.isDateDisabled(LocalDate.of(2026, 11, 5)) : "min 当天应可选";
        assert dm.isDateDisabled(LocalDate.of(2026, 11, 4)) : "min 前一天应禁用";
        dm.setDisabledDate(d -> d.equals(LocalDate.of(2026, 11, 6)));
        assert dm.isDateDisabled(LocalDate.of(2026, 11, 6)) : "自定义谓词生效";
        dm.setMaxDate(LocalDate.of(2026, 11, 20)); // 与既有 minBound=11-05 组合并覆盖上一谓词
        assert !dm.isDateDisabled(LocalDate.of(2026, 11, 6)) : "便捷重载应覆盖既有谓词";
        assert dm.isDateDisabled(LocalDate.of(2026, 11, 4)) : "组合保留 min 边界";
        assert !dm.isDateDisabled(LocalDate.of(2026, 11, 20)) : "max 当天应可选";
        assert dm.isDateDisabled(LocalDate.of(2026, 11, 21)) : "max 后一天应禁用";
        dm.setDisabledDate(null);
        assert !dm.isDateDisabled(LocalDate.of(2026, 11, 1)) : "清除后恢复";

        // ③ 快捷拦截：落点（起止两端）含禁用日 → 不应用（值不变/监听不 fire）
        AstDatePicker dsc = new AstDatePicker();
        dsc.setRangeMode(true);
        dsc.setDateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2));
        dsc.setDisabledDate(d -> d.isAfter(LocalDate.of(2026, 11, 10)));
        final int[] dscFired = {0};
        dsc.setDateChangeListener(d -> dscFired[0]++);
        dsc.applyShortcut(DateShortcut.of("落禁用日", () -> new LocalDate[]{LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 20)}));
        LocalDate[] dscR = dsc.getDateRange();
        assert LocalDate.of(2026, 11, 1).equals(dscR[0]) && LocalDate.of(2026, 11, 2).equals(dscR[1])
                : "快捷落禁用日不应应用, got " + dscR[0] + "~" + dscR[1];
        assert dscFired[0] == 0 : "被拦快捷不应 fire 监听";
        dsc.applyShortcut(DateShortcut.of("合法区间", () -> new LocalDate[]{LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 4)}));
        dscR = dsc.getDateRange();
        assert LocalDate.of(2026, 11, 3).equals(dscR[0]) && LocalDate.of(2026, 11, 4).equals(dscR[1]) : "合法快捷照常应用";
        assert dscFired[0] == 1 : "合法快捷 fire 恰一次, fired=" + dscFired[0];

        // ④ 今天被禁 → footer「点击今天」no-op（:1131 链路：handleClick 底栏条带 → onDayClick(今天)）
        AstDatePicker dToday = new AstDatePicker(LocalDate.now().minusDays(1));
        dToday.setDisabledDate(d -> d.equals(LocalDate.now()));
        dToday.calendarPanel.handleClick(CAL_W / 2, footerTopY() + FOOTER_H / 2);
        assert LocalDate.now().minusDays(1).equals(dToday.getDate()) : "今天被禁时 footer 应 no-op";

        // ⑤ 键盘：导航可路过禁用日（可路过不可选定）+ Enter 落禁用日 no-op（:617 链路：dpk-enter → commitKbdDay → onDayClick 门）
        final AstDatePicker kdA2 = new AstDatePicker(LocalDate.of(2026, 11, 8));
        final Throwable[] kbA2Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker A2 date-disabled kbd SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(kdA2); jf.validate();
                        kdA2.setDisabledDate(d -> d.isAfter(LocalDate.of(2026, 11, 10)));
                        kdA2.showDatePicker();
                        assert kdA2.isOpen() : "前提：弹层开着";
                        javax.swing.Action right = kdA2.getActionMap().get("dpk-right");
                        assert right != null : "dpk-right 动作应注册";
                        for (int i = 0; i < 3; i++) right.actionPerformed(new java.awt.event.ActionEvent(kdA2, 0, "dpk-right"));
                        assert LocalDate.of(2026, 11, 11).equals(kdA2.getKeyboardActiveDay())
                                : "键盘导航应可路过禁用日（11-11 > 11-10）";
                        javax.swing.Action enter = kdA2.getActionMap().get("dpk-enter");
                        assert enter != null : "dpk-enter 动作应注册";
                        enter.actionPerformed(new java.awt.event.ActionEvent(kdA2, 0, "dpk-enter"));
                        assert LocalDate.of(2026, 11, 8).equals(kdA2.getDate()) : "Enter 落禁用日应 no-op";
                        assert kdA2.isOpen() : "Enter 落禁用日弹层不应收起";
                        kdA2.hideDatePicker();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { kbA2Err[0] = t; }
            }});
        } catch (Throwable t2) { kbA2Err[0] = t2; }
        if (kbA2Err[0] != null) throw new RuntimeException(kbA2Err[0]);

        // ⑥ 渲染采样（离屏 paint，hover 用例同范式）：禁用日文字 = textRegular（AstButton 禁用口径）、
        //    正常日 = textPrimary；谓词只改变禁用日格（对照组零变化）——R10：谓词变更后重绘即反映禁用态。
        //    2026-11-01 恰为周日（网格起点=月初）：11-04=正常格、11-15=禁用格（> 11-10）。
        final AstDatePicker dr = new AstDatePicker();
        final Throwable[] drErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    CalendarPanel cpR = dr.calendarPanel;
                    cpR.viewMonth = LocalDate.of(2026, 11, 1);
                    cpR.setSize(CAL_W, footerTopY() + FOOTER_H);
                    cpR.setHoverDay(null);
                    cpR.forceHoverProgress(0f);
                    LocalDate gsR = LocalDate.of(2026, 11, 1).minusDays(LocalDate.of(2026, 11, 1).getDayOfWeek().getValue() % 7);
                    LocalDate disD = LocalDate.of(2026, 11, 15), norD = LocalDate.of(2026, 11, 4);
                    int dIdxR = (int) java.time.temporal.ChronoUnit.DAYS.between(gsR, disD);
                    int nIdxR = (int) java.time.temporal.ChronoUnit.DAYS.between(gsR, norD);
                    int dX0 = theme().getSpaceSm() + (dIdxR % 7) * CELL_W, dY0 = HEADER_H + WEEKDAY_H + (dIdxR / 7) * CELL_H;
                    int nX0 = theme().getSpaceSm() + (nIdxR % 7) * CELL_W, nY0 = HEADER_H + WEEKDAY_H + (nIdxR / 7) * CELL_H;
                    java.awt.image.BufferedImage img0R = paintTo(cpR);              // 基线：无谓词
                    dr.setDisabledDate(d -> d.isAfter(LocalDate.of(2026, 11, 10)));
                    java.awt.image.BufferedImage img1R = paintTo(cpR);
                    int disDiff = countDiff(img0R, img1R, dX0 + 3, dY0 + 3, dX0 + CELL_W - 3, dY0 + CELL_H - 3);
                    int norDiff = countDiff(img0R, img1R, nX0 + 3, nY0 + 3, nX0 + CELL_W - 3, nY0 + CELL_H - 3);
                    assert disDiff > 20 : "禁用日格应立即反映禁用态（文字变灰）, diff=" + disDiff;
                    assert norDiff == 0 : "正常日格不应受谓词影响, diff=" + norDiff;
                    Color disR = theme().getTextDisabled(), tpR = theme().getTextPrimary();
                    assert inkNear(img1R, dX0 + 4, dY0 + 4, dX0 + CELL_W - 4, dY0 + CELL_H - 4, disR, 30)
                            : "禁用日文字应为 textDisabled(" + disR + ")";
                    assert !inkNear(img1R, dX0 + 4, dY0 + 4, dX0 + CELL_W - 4, dY0 + CELL_H - 4, tpR, 30)
                            : "禁用日文字不应为 textPrimary(" + tpR + ")";
                    assert inkNear(img1R, nX0 + 4, nY0 + 4, nX0 + CELL_W - 4, nY0 + CELL_H - 4, tpR, 30)
                            : "正常日文字应为 textPrimary(" + tpR + ")";
                } catch (Throwable t) { drErr[0] = t; }
            }});
        } catch (Throwable t2) { drErr[0] = t2; }
        if (drErr[0] != null) throw new RuntimeException(drErr[0]);

        // ⑦⑧ AA：禁用日文字（textRegular）对日历面板底（fillBlank）双主题达标（绘制点另有同名断言兜底）
        String savedA2Theme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextDisabled(), theme().getFillBlank(), tn + " AstDatePicker 禁用日", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedA2Theme);
        }
        assert savedA2Theme.equals(theme().getName()) : "A2 日期禁用矩阵后主题现场应恢复";

        // ---- A5：监听器多播（dateChangeListener；样板同 AstInputNumber）----
        // 触发走用户路径：onDayClick 直调（日格/footer/键盘三路汇聚门，既有用例同范式）；
        // 程序路径（setDate/clear 家族）不广播，见块尾回归断言
        {
            final AstDatePicker a5dp = new AstDatePicker();
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            java.util.function.Consumer<LocalDate> a5l1 = d -> a5order.add("一:" + d);
            java.util.function.Consumer<LocalDate> a5l2 = d -> a5order.add("二:" + d);
            final Throwable[] a5Err = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    a5dp.addDateChangeListener(a5l1);
                    a5dp.addDateChangeListener(a5l2);
                    // ① 双监听按注册序都触发
                    a5dp.onDayClick(LocalDate.of(2026, 9, 1), null);
                    assert a5order.equals(java.util.Arrays.asList("一:2026-09-01", "二:2026-09-01"))
                            : "① 双监听注册序: " + a5order;
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                    a5order.clear();
                    a5dp.removeDateChangeListener(a5l1);
                    a5dp.removeDateChangeListener(a5l1);
                    a5dp.removeDateChangeListener(null);
                    a5dp.removeDateChangeListener(d -> {});
                    a5dp.onDayClick(LocalDate.of(2026, 9, 2), null);
                    assert a5order.equals(java.util.Arrays.asList("二:2026-09-02"))
                            : "③ remove 幂等后仅 l2: " + a5order;
                    // ④ add(null) IAE + 旧 setter null IAE（原体）
                    boolean a5Threw = false;
                    try { a5dp.addDateChangeListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addDateChangeListener(null) 应抛 IAE"; a5Threw = false;
                    try { a5dp.setDateChangeListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ 旧 setDateChangeListener(null) 仍抛 IAE（原行为原样）";
                    // ⑤ 旧 setter 回归：legacy 槽先/多播后
                    a5order.clear();
                    a5dp.setDateChangeListener(d -> a5order.add("旧:" + d));
                    a5dp.onDayClick(LocalDate.of(2026, 9, 3), null);
                    assert a5order.equals(java.util.Arrays.asList("旧:2026-09-03", "二:2026-09-03"))
                            : "⑤ legacy 先/多播后: " + a5order;
                    // 程序路径回归：setDate 不广播（与 setDate/clear 家族口径一致，legacy/多播均静默）
                    a5order.clear();
                    a5dp.setDate(LocalDate.of(2026, 9, 4));
                    assert LocalDate.of(2026, 9, 4).equals(a5dp.getDate()) : "程序路径前提：值确有变化";
                    assert a5order.isEmpty() : "程序路径 setDate 不应广播: " + a5order;
                } catch (Throwable t) { a5Err[0] = t; }
            }}); } catch (Throwable t) { a5Err[0] = t; }
            if (a5Err[0] != null) throw new RuntimeException(a5Err[0]);
        }

        // ==================== W12-T4：粒度（MONTH/YEAR/WEEK）+ setEditable 直输 ====================
        {
            // ---- ① 粒度枚举与值语义：默认 DAY 零破坏 / 切换保留选中 LocalDate / 序列化随粒度 ----
            AstDatePicker gt = new AstDatePicker(LocalDate.of(2026, 8, 21));
            assert gt.getPickerType() == AstDatePicker.PickerType.DAY : "默认粒度应为 DAY";
            boolean gThrew = false;
            try { gt.setPickerType(null); } catch (IllegalArgumentException e) { gThrew = true; }
            assert gThrew : "setPickerType(null) 应抛 IAE";
            gt.setPickerType(AstDatePicker.PickerType.MONTH);
            assert gt.getPickerType() == AstDatePicker.PickerType.MONTH : "setPickerType 回读";
            assert "2026-08".equals(gt.getFormValue()) : "MONTH 粒度表单值 YYYY-MM, got " + gt.getFormValue();
            gt.setPickerType(AstDatePicker.PickerType.YEAR);
            assert "2026".equals(gt.getFormValue()) : "YEAR 粒度表单值 yyyy, got " + gt.getFormValue();
            gt.setPickerType(AstDatePicker.PickerType.WEEK);
            String wVal = gt.getFormValue();
            java.time.temporal.WeekFields wfIso = java.time.temporal.WeekFields.ISO;
            String wExp = String.format("%04d-W%02d",
                    LocalDate.of(2026, 8, 21).get(wfIso.weekBasedYear()),
                    LocalDate.of(2026, 8, 21).get(wfIso.weekOfWeekBasedYear()));
            assert wExp.equals(wVal) : "WEEK 粒度表单值 ISO YYYY-Www, got " + wVal + " exp " + wExp;
            gt.setPickerType(AstDatePicker.PickerType.DAY);
            assert "2026-08-21".equals(gt.getFormValue()) : "切回 DAY 序列化复原";
            assert LocalDate.of(2026, 8, 21).equals(gt.getDate())
                    : "粒度切换保留既有选中 LocalDate（最小破坏——javadoc 写死）";
            // 区间模式不受粒度影响（粒度仅单值通道——javadoc 写死）
            AstDatePicker gr = new AstDatePicker();
            gr.setRangeMode(true);
            gr.setPickerType(AstDatePicker.PickerType.MONTH);
            gr.setDateRange(LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 20));
            assert "2026-08-05~2026-08-20".equals(gr.getFormValue())
                    : "区间模式表单值不受粒度影响, got " + gr.getFormValue();

            // ---- ② MONTH 粒度回填：YearMonth 解析 + 非法清空 ----
            AstDatePicker gm = new AstDatePicker();
            gm.setPickerType(AstDatePicker.PickerType.MONTH);
            gm.setFormValue("2026-03");
            assert LocalDate.of(2026, 3, 1).equals(gm.getDate()) : "MONTH 回填落该月 1 日";
            assert "2026-03".equals(gm.getFormValue()) : "MONTH 回填往返";
            gm.setFormValue("not-a-month");
            assert gm.getFormValue().isEmpty() : "MONTH 非法回填清空（原通道口径）";
            // YEAR 粒度回填
            gm.setPickerType(AstDatePicker.PickerType.YEAR);
            gm.setFormValue("2027");
            assert LocalDate.of(2027, 1, 1).equals(gm.getDate()) : "YEAR 回填落 1 月 1 日";
            assert "2027".equals(gm.getFormValue()) : "YEAR 回填往返";
            gm.setFormValue("abcd");
            assert gm.getFormValue().isEmpty() : "YEAR 非法回填清空";
            // WEEK 粒度回填：ISO 周串 → 该周代表日 → 往返
            gm.setPickerType(AstDatePicker.PickerType.WEEK);
            gm.setFormValue("2026-W34");
            assert wExp.equals(gm.getFormValue())
                    : "WEEK 回填往返（2026-W34 → 代表日 → 2026-W34）, got " + gm.getFormValue();

            // ---- ③ MONTH 面板：装配 + 月格点击落值（YYYY-MM）+ 离屏渲染 ----
            final Throwable[] mpErr = {null};
            final AstDatePicker mpDp = new AstDatePicker();
            mpDp.setPickerType(AstDatePicker.PickerType.MONTH);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker MONTH SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(mpDp); jf.validate();
                        mpDp.showDatePicker();
                        assert mpDp.isOpen() : "MONTH 弹层可开";
                        assert mpDp.monthPanel != null : "MONTH 弹层应装配 MonthPanel";
                        assert mpDp.monthPanel.getParent() != null : "MONTH 面板已挂入弹层内容区";
                        // 离屏渲染：表头已绘制（年份数字头）
                        mpDp.monthPanel.setSize(CAL_W, footerTopY() + FOOTER_H);
                        java.awt.image.BufferedImage mimg = paintTo(mpDp.monthPanel);
                        int mAlpha = (mimg.getRGB(CAL_W / 2, 20) >>> 24) & 0xFF;
                        assert mAlpha > 100 : "MONTH 面板表头已渲染; alpha=" + mAlpha;
                        // 点击 8 月格：3 列网格，col=(8-1)%3=1、row=(8-1)/3=2
                        int cellW = (CAL_W - 2 * mpDp.monthPanel.gridPad()) / 3;
                        int bandY = HEADER_H + WEEKDAY_H;
                        int cellH = CELL_H * 6 / 4;
                        int augCx = mpDp.monthPanel.gridPad() + 1 * cellW + cellW / 2;
                        int augCy = bandY + 2 * cellH + cellH / 2;
                        mpDp.monthPanel.handleClick(augCx, augCy);
                        assert LocalDate.of(2026, 8, 1).equals(mpDp.getDate())
                                : "点击 8 月格应选中 2026-08-01, got " + mpDp.getDate();
                        assert "2026-08".equals(mpDp.getFormValue())
                                : "选月后表单值 YYYY-MM, got " + mpDp.getFormValue();
                        assert !mpDp.isOpen() : "选月后弹层收起";
                    } finally { jf.dispose(); }
                } catch (Throwable t) { mpErr[0] = t; }
            }}); } catch (Throwable t) { mpErr[0] = t; }
            if (mpErr[0] != null) throw new RuntimeException(mpErr[0]);

            // ---- ④ MONTH 键盘：←→ 列翻 ±1 月 / ↑↓ 行翻 ±3 月 / PgDn 年翻 / Enter 选定（flip 形态）----
            final AstDatePicker mk = new AstDatePicker(LocalDate.of(2026, 8, 21));
            mk.setPickerType(AstDatePicker.PickerType.MONTH);
            final LocalDate[] mkPicked = new LocalDate[1];
            mk.addDateChangeListener(d -> mkPicked[0] = d);
            final Throwable[] mkErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame jf = new JFrame("DatePicker MONTH kbd SC"); jf.setSize(700, 500); jf.setVisible(true);
                        try {
                            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(mk); jf.validate();
                            mk.showDatePicker();
                            assert mk.isOpen() && mk.monthPanel != null : "MONTH 键盘前置";
                            assert LocalDate.of(2026, 8, 21).equals(mk.getKeyboardActiveDay()) : "游标初始 = 选中日";
                            mk.getActionMap().get("dpk-right").actionPerformed(new java.awt.event.ActionEvent(mk, 0, "dpk-right"));
                            assert LocalDate.of(2026, 9, 21).equals(mk.getKeyboardActiveDay())
                                    : "→ 列翻 +1 月, got " + mk.getKeyboardActiveDay();
                            mk.getActionMap().get("dpk-down").actionPerformed(new java.awt.event.ActionEvent(mk, 0, "dpk-down"));
                            assert LocalDate.of(2026, 12, 21).equals(mk.getKeyboardActiveDay())
                                    : "↓ 行翻 +3 月, got " + mk.getKeyboardActiveDay();
                            mk.getActionMap().get("dpk-right").actionPerformed(new java.awt.event.ActionEvent(mk, 0, "dpk-right"));
                            assert LocalDate.of(2027, 1, 21).equals(mk.getKeyboardActiveDay())
                                    : "跨年 +1 月, got " + mk.getKeyboardActiveDay();
                            assert mk.monthPanel.viewYear == 2027 : "MONTH 视图年随游标联动, got " + mk.monthPanel.viewYear;
                            mk.getActionMap().get("dpk-pgdn").actionPerformed(new java.awt.event.ActionEvent(mk, 0, "dpk-pgdn"));
                            assert LocalDate.of(2028, 1, 21).equals(mk.getKeyboardActiveDay())
                                    : "PgDn 年翻 +1 年, got " + mk.getKeyboardActiveDay();
                            mk.getActionMap().get("dpk-enter").actionPerformed(new java.awt.event.ActionEvent(mk, 0, "dpk-enter"));
                            assert LocalDate.of(2028, 1, 1).equals(mk.getDate()) : "Enter 选定游标月（该月 1 日）";
                            assert "2028-01".equals(mk.getFormValue()) : "Enter 后表单值 YYYY-MM";
                            assert LocalDate.of(2028, 1, 1).equals(mkPicked[0]) : "Enter 走既有回调通道";
                            assert !mk.isOpen() : "Enter 后弹层收起";
                        } finally { jf.dispose(); }
                    } catch (Throwable t) { mkErr[0] = t; }
                }});
            } catch (Throwable t) { mkErr[0] = t; }
            if (mkErr[0] != null) throw new RuntimeException(mkErr[0]);

            // ---- ⑤ YEAR 面板：装配 + 年格点击（yyyy）+ 键盘 ±1/±3/±12 ----
            final Throwable[] ypErr = {null};
            final AstDatePicker ypDp = new AstDatePicker();
            ypDp.setPickerType(AstDatePicker.PickerType.YEAR);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker YEAR SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(ypDp); jf.validate();
                        ypDp.showDatePicker();
                        assert ypDp.isOpen() && ypDp.yearPanel != null : "YEAR 弹层应装配 YearPanel";
                        int page0 = ypDp.yearPanel.pageStartYear;
                        // 点击页内第 3 个年格（2026 → 页首 = (2026/12)*12 = 2016，格 3 = 2019）
                        int yCellW = (CAL_W - 2 * ypDp.yearPanel.gridPad()) / 3;
                        int yBandY = HEADER_H + WEEKDAY_H;
                        int yCellH = CELL_H * 6 / 4;
                        ypDp.yearPanel.handleClick(
                                ypDp.yearPanel.gridPad() + 0 * yCellW + yCellW / 2,
                                yBandY + 0 * yCellH + yCellH / 2);
                        assert LocalDate.of(page0, 1, 1).equals(ypDp.getDate())
                                : "点击首格应选中页首年 1 月 1 日, got " + ypDp.getDate();
                        assert String.valueOf(page0).equals(ypDp.getFormValue())
                                : "选年后表单值 yyyy, got " + ypDp.getFormValue();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { ypErr[0] = t; }
            }}); } catch (Throwable t) { ypErr[0] = t; }
            if (ypErr[0] != null) throw new RuntimeException(ypErr[0]);

            final AstDatePicker yk = new AstDatePicker(LocalDate.of(2026, 8, 21));
            yk.setPickerType(AstDatePicker.PickerType.YEAR);
            final Throwable[] ykErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame jf = new JFrame("DatePicker YEAR kbd SC"); jf.setSize(700, 500); jf.setVisible(true);
                        try {
                            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(yk); jf.validate();
                            yk.showDatePicker();
                            yk.getActionMap().get("dpk-right").actionPerformed(new java.awt.event.ActionEvent(yk, 0, "dpk-right"));
                            assert LocalDate.of(2027, 8, 21).equals(yk.getKeyboardActiveDay())
                                    : "YEAR → 列翻 +1 年, got " + yk.getKeyboardActiveDay();
                            yk.getActionMap().get("dpk-down").actionPerformed(new java.awt.event.ActionEvent(yk, 0, "dpk-down"));
                            assert LocalDate.of(2030, 8, 21).equals(yk.getKeyboardActiveDay())
                                    : "YEAR ↓ 行翻 +3 年, got " + yk.getKeyboardActiveDay();
                            yk.getActionMap().get("dpk-pgup").actionPerformed(new java.awt.event.ActionEvent(yk, 0, "dpk-pgup"));
                            assert LocalDate.of(2018, 8, 21).equals(yk.getKeyboardActiveDay())
                                    : "YEAR PgUp 跨段 -12 年, got " + yk.getKeyboardActiveDay();
                            assert yk.yearPanel.pageStartYear == 2016 : "YEAR 视图页随游标联动, got " + yk.yearPanel.pageStartYear;
                            yk.getActionMap().get("dpk-enter").actionPerformed(new java.awt.event.ActionEvent(yk, 0, "dpk-enter"));
                            assert "2018".equals(yk.getFormValue()) : "YEAR Enter 选定, got " + yk.getFormValue();
                        } finally { jf.dispose(); }
                    } catch (Throwable t) { ykErr[0] = t; }
                }});
            } catch (Throwable t) { ykErr[0] = t; }
            if (ykErr[0] != null) throw new RuntimeException(ykErr[0]);

            // ---- ⑥ WEEK 面板：装配 + 周行点击（ISO YYYY-Www）+ 键盘 ±1 日/±7 日 ----
            final Throwable[] wkErr = {null};
            final AstDatePicker wkDp = new AstDatePicker();
            wkDp.setPickerType(AstDatePicker.PickerType.WEEK);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker WEEK SC"); jf.setSize(800, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(wkDp); jf.validate();
                        wkDp.showDatePicker();
                        assert wkDp.isOpen() && wkDp.weekPanel != null : "WEEK 弹层应装配 WeekPanel";
                        // 面板视图月（viewBase = 今日月）12 日：周列在最左，日网格右移 WEEK_COL_W
                        int wx0 = WEEK_COL_W + wkDp.weekPanel.gridPad();
                        LocalDate wFirst = wkDp.weekPanel.viewMonth.withDayOfMonth(1);
                        LocalDate wkTarget = wFirst.withDayOfMonth(12);
                        LocalDate wGridStart = wFirst.minusDays(wFirst.getDayOfWeek().getValue() % 7);
                        int wIdx = (int) java.time.temporal.ChronoUnit.DAYS.between(wGridStart, wkTarget);
                        int wCx = wx0 + (wIdx % 7) * CELL_W + CELL_W / 2;
                        int wCy = HEADER_H + WEEKDAY_H + (wIdx / 7) * CELL_H + CELL_H / 2;
                        wkDp.weekPanel.handleClick(wCx, wCy);
                        assert wkTarget.equals(wkDp.getDate())
                                : "周行点击应记点击日为周代表, got " + wkDp.getDate();
                        String wClickExp = String.format("%04d-W%02d",
                                wkTarget.get(wfIso.weekBasedYear()), wkTarget.get(wfIso.weekOfWeekBasedYear()));
                        assert wClickExp.equals(wkDp.getFormValue())
                                : "周行点击表单值 = 点击日 ISO 周, got " + wkDp.getFormValue() + " exp " + wClickExp;
                    } finally { jf.dispose(); }
                } catch (Throwable t) { wkErr[0] = t; }
            }}); } catch (Throwable t) { wkErr[0] = t; }
            if (wkErr[0] != null) throw new RuntimeException(wkErr[0]);

            final AstDatePicker wkK = new AstDatePicker(LocalDate.of(2026, 8, 21));
            wkK.setPickerType(AstDatePicker.PickerType.WEEK);
            final Throwable[] wkkErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame jf = new JFrame("DatePicker WEEK kbd SC"); jf.setSize(800, 500); jf.setVisible(true);
                        try {
                            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(wkK); jf.validate();
                            wkK.showDatePicker();
                            wkK.getActionMap().get("dpk-right").actionPerformed(new java.awt.event.ActionEvent(wkK, 0, "dpk-right"));
                            assert LocalDate.of(2026, 8, 22).equals(wkK.getKeyboardActiveDay())
                                    : "WEEK → 列翻 +1 日";
                            wkK.getActionMap().get("dpk-down").actionPerformed(new java.awt.event.ActionEvent(wkK, 0, "dpk-down"));
                            assert LocalDate.of(2026, 8, 29).equals(wkK.getKeyboardActiveDay())
                                    : "WEEK ↓ 行翻 +7 日";
                            wkK.getActionMap().get("dpk-enter").actionPerformed(new java.awt.event.ActionEvent(wkK, 0, "dpk-enter"));
                            assert "2026-W35".equals(wkK.getFormValue())
                                    : "WEEK Enter 选定游标周, got " + wkK.getFormValue();
                        } finally { jf.dispose(); }
                    } catch (Throwable t) { wkkErr[0] = t; }
                }});
            } catch (Throwable t) { wkkErr[0] = t; }
            if (wkkErr[0] != null) throw new RuntimeException(wkkErr[0]);

            // ---- ⑦ setEditable 直输：触发框编辑框 + ENTER 解析落值（复挂 setFormValue 通道）----
            AstDatePicker ed = new AstDatePicker();
            assert !ed.isEditable() : "默认只读触发（按钮）";
            ed.setEditable(true);
            assert ed.isEditable() : "setEditable 回读";
            assert ed.editor != null && ed.editorField != null : "直输编辑框应就位";
            assert ed.editorField.isEditable() : "内层文本域可编辑";
            assert java.util.Arrays.asList(ed.getComponents()).contains(ed.editor)
                    : "可编辑态编辑框替换触发框按钮挂载";
            // ---- 叶子悬停接力（2026-11-28）：两种触发器下外框 hover 描边都要跟手 ----
            // hover 监听原只装在按钮触发器上：切到可编辑模式后监听留在已摘下的组件上，外框 hover
            // 描边永不出现。按真实派发语义（编辑框内层文本域 ENTERED）验证 boxHover 进度到 1；
            // 文本域 EXITED 且无后继进入回落为 0。按钮触发器（AstDatePicker ed2）同口径复验。
            {
                org.swelement.core.Animator.setAnimationsEnabled(false);   // 直接落终值：断言确定性
                try {
                    long ht = System.currentTimeMillis();
                    javax.swing.text.JTextComponent ef = ed.editorField;
                    assert ed.anim.getProgress(AstDatePicker.BOX_HOVER) == 0f : "未悬停 boxHover 应为 0";
                    ef.dispatchEvent(new java.awt.event.MouseEvent(ef, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
                    assert ed.anim.getProgress(AstDatePicker.BOX_HOVER) == 1f
                            : "可编辑模式光标在编辑框上外框应 hover, progress=" + ed.anim.getProgress(AstDatePicker.BOX_HOVER);
                    ef.dispatchEvent(new java.awt.event.MouseEvent(ef, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
                    assert ed.anim.getProgress(AstDatePicker.BOX_HOVER) == 0f
                            : "离开编辑框后 boxHover 应回落, progress=" + ed.anim.getProgress(AstDatePicker.BOX_HOVER);
                    AstDatePicker bd = new AstDatePicker();
                    bd.invoker.dispatchEvent(new java.awt.event.MouseEvent(bd.invoker, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
                    assert bd.anim.getProgress(AstDatePicker.BOX_HOVER) == 1f
                            : "按钮触发器上外框应 hover, progress=" + bd.anim.getProgress(AstDatePicker.BOX_HOVER);
                    bd.invoker.dispatchEvent(new java.awt.event.MouseEvent(bd.invoker, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
                    assert bd.anim.getProgress(AstDatePicker.BOX_HOVER) == 0f : "离开按钮触发器后 boxHover 应回落";
                } finally { org.swelement.core.Animator.setAnimationsEnabled(true); }
            }
            ed.editorField.setText("2026-08-15");
            ed.editorField.postActionEvent();   // JTextField 原生 action 通道（W3-3 action 直驱同口径）
            assert LocalDate.of(2026, 8, 15).equals(ed.getDate())
                    : "直输 ENTER 解析落值, got " + ed.getDate();
            assert "2026-08-15".equals(ed.getFormValue()) : "直输落值表单值同源";
            ed.editorField.setText("garbage-input");
            ed.editorField.postActionEvent();
            assert ed.getFormValue().isEmpty() : "直输非法文本清空（setFormValue 通道 catch→clear 原口径）";
            // MONTH 粒度直输：YYYY-MM 解析
            ed.setPickerType(AstDatePicker.PickerType.MONTH);
            ed.editorField.setText("2027-05");
            ed.editorField.postActionEvent();
            assert "2027-05".equals(ed.getFormValue()) : "MONTH 粒度直输解析, got " + ed.getFormValue();
            // 触发框值变化联动编辑框显示态
            ed.editorField.setText("2027-06");
            ed.editorField.postActionEvent();
            assert "2027-06".equals(ed.editor.getText()) : "落值后编辑框回写规范格式, got " + ed.editor.getText();
            ed.setEditable(false);
            assert !ed.isEditable() && java.util.Arrays.asList(ed.getComponents()).contains(ed.invoker)
                    : "关闭直输恢复按钮触发框";

            // ---- ⑧ 修复轮 1：WEEK 高亮按格逐日 ISO 周判定（周日首列一行横跨两个 ISO 周，
            //      行级判定把高亮推到下一行——评审 Important-1；渲染级像素钉）----
            final Throwable[] whErr = {null};
            final AstDatePicker whDp = new AstDatePicker();
            whDp.setPickerType(AstDatePicker.PickerType.WEEK);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("DatePicker WEEK highlight SC"); jf.setSize(800, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(whDp); jf.validate();
                        whDp.showDatePicker();
                        assert whDp.weekPanel != null : "前提：WEEK 弹层装配";
                        whDp.weekPanel.viewMonth = LocalDate.of(2026, 8, 1);
                        int hx0 = WEEK_COL_W + whDp.weekPanel.gridPad();
                        LocalDate hFirst = LocalDate.of(2026, 8, 1);
                        LocalDate hGridStart = hFirst.minusDays(hFirst.getDayOfWeek().getValue() % 7);
                        final LocalDate hTarget = LocalDate.of(2026, 8, 5);   // 周三，ISO 周 32
                        int hIdx = (int) java.time.temporal.ChronoUnit.DAYS.between(hGridStart, hTarget);
                        assert hIdx / 7 == 1 : "前提：08-05 在网格行 1（周日首列行 1 = 08-02..08-08）, idx=" + hIdx;
                        whDp.weekPanel.handleClick(
                                hx0 + (hIdx % 7) * CELL_W + CELL_W / 2,
                                HEADER_H + WEEKDAY_H + (hIdx / 7) * CELL_H + CELL_H / 2);
                        assert hTarget.equals(whDp.getDate()) : "点击落值, got " + whDp.getDate();
                        assert "2026-W32".equals(whDp.getFormValue()) : "值 = 点击日 ISO 周, got " + whDp.getFormValue();
                        whDp.showDatePicker();   // 重开保持选中态渲染
                        whDp.weekPanel.viewMonth = LocalDate.of(2026, 8, 1);
                        whDp.weekPanel.setSize(whDp.weekPanel.getPreferredSize());
                        java.awt.image.BufferedImage wimg = paintTo(whDp.weekPanel);
                        Color ep = whDp.endpointBg();
                        // 点击行（行 1）周一~周六 6 格应高亮（ISO 周 32 落在该行 Mon..Sat 列）；
                        // 采样用墨色存在性判定（格心有数字笔画——单点采样会命中文字反锯齿混色）
                        for (int c = 1; c <= 6; c++) {
                            int cxx0 = hx0 + c * CELL_W, cyy0 = HEADER_H + WEEKDAY_H + 1 * CELL_H;
                            assert inkNear(wimg, cxx0 + 6, cyy0 + 6, cxx0 + CELL_W - 6, cyy0 + CELL_H - 6, ep, 30)
                                    : "点击行（行 1）周内格应高亮 endpointBg, col=" + c;
                        }
                        // 下一行（行 2）周一~周六不得高亮（ISO 周 33——错行即红；
                        // 行 2 的周日 08-09 属 ISO 周 32，按格判定高亮属预期语义，不在此列）
                        for (int c = 1; c <= 6; c++) {
                            int cxx0 = hx0 + c * CELL_W, cyy0 = HEADER_H + WEEKDAY_H + 2 * CELL_H;
                            assert !inkNear(wimg, cxx0 + 6, cyy0 + 6, cxx0 + CELL_W - 6, cyy0 + CELL_H - 6, ep, 30)
                                    : "下一行（行 2）周内格不得高亮（错行）, col=" + c;
                        }
                        whDp.hideDatePicker();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { whErr[0] = t; }
            }}); } catch (Throwable t) { whErr[0] = t; }
            if (whErr[0] != null) throw new RuntimeException(whErr[0]);

            // ---- ⑨ 修复轮 1：WEEK 键盘翻月视图联动 + 头部前后月 chevron（死路修复，评审 Important-2）----
            final AstDatePicker wv = new AstDatePicker(LocalDate.of(2026, 8, 21));
            wv.setPickerType(AstDatePicker.PickerType.WEEK);
            final Throwable[] wvErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame jf = new JFrame("DatePicker WEEK nav SC"); jf.setSize(800, 500); jf.setVisible(true);
                        try {
                            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(wv); jf.validate();
                            wv.showDatePicker();
                            assert wv.weekPanel != null && wv.weekPanel.viewMonth.equals(LocalDate.of(2026, 8, 1))
                                    : "前提：视图月 2026-08, got " + wv.weekPanel.viewMonth;
                            assert wv.weekPanel.getWidth() > 0 : "前提：周面板已布局";
                            wv.getActionMap().get("dpk-pgdn").actionPerformed(new java.awt.event.ActionEvent(wv, 0, "dpk-pgdn"));
                            assert LocalDate.of(2026, 9, 21).equals(wv.getKeyboardActiveDay()) : "PgDn 游标 +1 月";
                            assert wv.weekPanel.viewMonth.equals(LocalDate.of(2026, 9, 1))
                                    : "WEEK 视图月应随游标联动, got " + wv.weekPanel.viewMonth;
                            // 游标可见：落在视图月 42 格窗口内（死路修复的落点断言）
                            LocalDate wFirst2 = wv.weekPanel.viewMonth.withDayOfMonth(1);
                            LocalDate g0 = wFirst2.minusDays(wFirst2.getDayOfWeek().getValue() % 7);
                            long kIdx2 = java.time.temporal.ChronoUnit.DAYS.between(g0, wv.getKeyboardActiveDay());
                            assert kIdx2 >= 0 && kIdx2 < 42 : "PgDn 后游标应在 42 格窗口内, idx=" + kIdx2;
                            // 鼠标头部导航：左 chevron → 上月；右 chevron → 下月
                            wv.weekPanel.handleClick(10, 20);
                            assert wv.weekPanel.viewMonth.equals(LocalDate.of(2026, 8, 1)) : "头部左 chevron 应翻上月";
                            wv.weekPanel.handleClick(wv.weekPanel.getWidth() - 10, 20);
                            assert wv.weekPanel.viewMonth.equals(LocalDate.of(2026, 9, 1)) : "头部右 chevron 应翻下月";
                            wv.hideDatePicker();
                        } finally { jf.dispose(); }
                    } catch (Throwable t) { wvErr[0] = t; }
                }});
            } catch (Throwable t) { wvErr[0] = t; }
            if (wvErr[0] != null) throw new RuntimeException(wvErr[0]);
        }

        System.out.println("AstDatePicker self-check OK");
    }

    /** 递归收集容器内的全部 ShortcutItem（自检用）。 */
    private static void collectShortcutItems(Container c, java.util.List<ShortcutItem> out) {
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof ShortcutItem) out.add((ShortcutItem) ch);
            if (ch instanceof Container) collectShortcutItems((Container) ch, out);
        }
    }

    /** 获取起始日期（供自检/测试访问）。 */
    LocalDate getStartDate() { return startDate; }
    /** 获取结束日期（供自检/测试访问）。 */
    LocalDate getEndDate() { return endDate; }

    /**
     * 离屏绘制一个组件（含子组件），返回图像供像素断言使用。
     *
     * @param c 要绘制的组件
     * @return 包含组件渲染结果的 BufferedImage
     */
    private static java.awt.image.BufferedImage paintTo(JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 统计矩形区域内两张图像的差异像素数。用于验证动画效果的绘制正确性。
     *
     * @param a 第一张图像
     * @param b 第二张图像
     * @param x0 矩形左上角 x
     * @param y0 矩形左上角 y
     * @param x1 矩形右下角 x
     * @param y1 矩形右下角 y
     * @return 差异像素的数量
     */
    private static int countDiff(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                                 int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(a.getHeight(), y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(a.getWidth(), x1); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) n++;
            }
        }
        return n;
    }

    /**
     * 判断图像指定矩形内是否存在与目标色足够接近的像素（自检采样文字墨色用；
     * 全覆盖率笔画核心像素与字色一致，容差 30 足以区分 textPrimary/textRegular）。
     *
     * @param img    图像
     * @param x0     矩形左上角 x（含）
     * @param y0     矩形左上角 y（含）
     * @param x1     矩形右下角 x（不含）
     * @param y1     矩形右下角 y（不含）
     * @param target 目标色
     * @param tol    三通道绝对差之和容差
     * @return 存在接近像素返回 true
     */
    private static boolean inkNear(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1,
                                   Color target, int tol) {
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                Color p = new Color(img.getRGB(x, y));
                if (Math.abs(p.getRed() - target.getRed()) + Math.abs(p.getGreen() - target.getGreen())
                        + Math.abs(p.getBlue() - target.getBlue()) <= tol) return true;
            }
        }
        return false;
    }

    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstDatePicker().selfCheck();
    }
}
