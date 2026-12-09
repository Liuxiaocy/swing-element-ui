package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.function.Consumer;

/**
 * 日历组件 — 月份网格，可前后翻月、选中日期、高亮"今日"。
 *
 * <p>提供完整的日历视图，支持月份/年份导航、日期选择、鼠标悬停高亮等功能。
 * 今日日期以 primary 描边圆框 + primary 派生文字高亮，选中日期为 primary 实心底白字
 * （S-8/S-13 选中态语言统一，与 AstDatePicker 面板同一套），非当月日期以灰色显示。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstCalendar cal = new AstCalendar();
 * cal.addDateListener(date -> System.out.println(date[0]+"-"+(date[1]+1)+"-"+date[2]));
 * frame.add(cal);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>顶部标题栏：左 ‹ / 右 › 切换月份（AstIcon CHEVRON 矢量箭头），中间显示 "YYYY 年 MM 月"</li>
 *   <li>星期表头：默认 日 一 二 三 四 五 六（周日起始），TEXT_REGULAR（S-13 统一视觉参数）；
 *       W13-T5 起周起始可经 {@code setFirstDayOfWeek} 配置（表头重排 + 首日偏移重算）</li>
 *   <li>日期网格：6 行 × 7 列，每格 36×32（S-13 统一到 AstDatePicker 面板套）；当日 primary
 *       1.5px 描边圆框 + primary 派生文字，选中 primary 实心底白字，非本月 TEXT_PLACEHOLDER，
 *       本月 TEXT_PRIMARY，hover FILL_BASE（S-8/S-13 选中态语言统一）</li>
 *   <li>切换月份时整面板淡入（alpha 动画 180ms easeOut）</li>
 *   <li>对比度：日期文字白底断言；今日格文字 primary 派生到 ≥4.5:1</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstInteractiveComponent
 */
public class AstCalendar extends AstInteractiveComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstCalendar.class);

    /** 当前显示的年份 */
    private int year;

    /**
     * 语义名（规范 §3.8，批次三 · 3a）：当前年月（读屏可定位日历视图）。
     */
    @Override
    protected String accessibleName() {
        return org.swelement.framework.util.AstMessages.getFmt("a11y.calendar", year, month + 1);
    }

    /** 当前显示的月份（0-11，0 表示一月） */
    private int month;

    /** 周起始日（W13-T5：{@link Calendar} 星期常量口径 1..7；默认 SUNDAY 与旧版逐位一致）。 */
    private int firstDayOfWeek = Calendar.SUNDAY;

    /** 当前选中的日期，-1 表示未选中 */
    private int selDay = -1;

    /** 鼠标悬停的单元格索引，-1 表示未悬停 */
    private int hoverCell = -1;

    /** 日期选择监听器，接收 [year, month0, day] 格式的日期数组 */
    private Consumer<int[]> dateListener;
    /** A5：日期选择多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<int[]>> dateListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<int[]>>();
    /** W13-T5：月份变化多播监听（强引用，开发规范 §8.1；A5 先例 dateListeners 同源）。 */
    private final org.swelement.core.ListenerList<java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth>> monthListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth>>();

    /** W13-T5：当前日渲染器（null=默认回退既有三态绘制——选中/今日/hover 既有语言，默认路径像素零变化）。 */
    private DayRenderer dayRenderer;

    /** W13-T5：日期标记表（LocalDate 键；null=无标记）。 */
    private java.util.Map<java.time.LocalDate, Marker> markers;

    /**
     * 初始化组件，注册淡入动画。
     *
     * <p>创建 180ms 的 easeOut 淡入动画，用于月份切换时的视觉过渡效果。</p>
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("fade", theme().getAnimBase(), Easing::easeOut); // S-10：翻月过渡=base（原 180）
        anim.setProgress("fade", 1f);
    }

    /** 日期格宽（36 像素；S-13 统一视觉参数：与 AstDatePicker 面板同套） */
    private static final int CELL_W = 36;

    /** 日期格高（32 像素；S-13 统一：原 36 与 AstDatePicker 面板 36×32 冲突） */
    private static final int CELL_H = 32;

    /** 标题栏高度（40 像素） */
    private static final int HEADER_H = 40;

    /** 星期表头高度（24 像素） */
    private static final int WEEK_H = 24;

    /** 星期表头键序（i18n 批 2：calendar.weekday.* 7 键，与 AstDatePicker/AstCalendarHeatmap 共用；
     *  键槽与文案分离——绘制时现取，避免 static final 快照固化语言）。 */
    private static final String[] WEEKDAY_KEYS = {
        "calendar.weekday.sun", "calendar.weekday.mon", "calendar.weekday.tue", "calendar.weekday.wed",
        "calendar.weekday.thu", "calendar.weekday.fri", "calendar.weekday.sat",
    };

    /** 星期表头文案（按列下标 0=周日..6=周六 现取）。 */
    private static String weekdayLabel(int i) { return AstMessages.get(WEEKDAY_KEYS[i]); }

    /** 导航按钮标识：上一年 */
    private static final int NAV_PREV_YEAR = -4;

    /** 导航按钮标识：上一月 */
    private static final int NAV_PREV_MONTH = -2;

    /** 导航按钮标识：下一月 */
    private static final int NAV_NEXT_MONTH = -3;

    /** 导航按钮标识：下一年 */
    private static final int NAV_NEXT_YEAR = -5;

    /** 导航按钮区域：x 起始位置 */
    private static final int NB_X = 6;

    /** 导航按钮区域：y 起始位置 */
    private static final int NB_Y = 8;

    /** 导航按钮区域：宽度 */
    private static final int NB_W = 24;

    /**
     * 创建日历组件，初始化为当前日期。
     *
     * <p>自动获取系统当前日期作为初始显示月份，并注册鼠标事件监听器。</p>
     */
    public AstCalendar() {
        Calendar now = Calendar.getInstance();
        this.year = now.get(Calendar.YEAR);
        this.month = now.get(Calendar.MONTH);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int nav = navAt(e.getX(), e.getY());
                int cell = (nav == 0) ? cellAt(e.getX(), e.getY()) : nav;
                if (cell != hoverCell) {
                    hoverCell = cell;
                    repaint();
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseExited(java.awt.event.MouseEvent e) { hoverCell = -1; repaint(); }
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                int nav = navAt(e.getX(), e.getY());
                if (nav == NAV_PREV_YEAR) { prevYear(); return; }
                if (nav == NAV_NEXT_YEAR) { nextYear(); return; }
                if (nav == NAV_PREV_MONTH) { prevMonth(); return; }
                if (nav == NAV_NEXT_MONTH) { nextMonth(); return; }
                int cell = cellAt(e.getX(), e.getY());
                if (cell < 0) return;
                int[] grid = gridInfo();
                int firstWeekday = grid[0];
                int daysInMonth = grid[1];
                int day = cell - firstWeekday + 1;
                if (day >= 1 && day <= daysInMonth) {
                    selDay = day;
                    repaint();
                    if (dateListener != null) dateListener.accept(new int[]{ year, month, day });   // legacy 槽先（原体）
                    for (java.util.function.Consumer<int[]> l : dateListeners.snapshot()) l.accept(new int[]{ year, month, day });   // A5 多播（可变负载：每监听器独立 new int[]）
                } else if (day < 1) {
                    // 上月补位日期：点击跳到上月并选中该日
                    int pm = month - 1, py = year; if (pm < 0) { pm = 11; py--; }
                    int pdim = daysInMonth(pm, py);
                    int pday = pdim - (firstWeekday - 1 - cell);
                    year = py; month = pm; selDay = pday;
                    repaint();
                    if (dateListener != null) dateListener.accept(new int[]{ year, month, selDay });   // legacy 槽先（原体）
                    for (java.util.function.Consumer<int[]> l : dateListeners.snapshot()) l.accept(new int[]{ year, month, selDay });   // A5 多播（可变负载：每监听器独立 new int[]）
                } else {
                    // 下月补位日期：点击跳到下月并选中该日
                    int nm = month + 1, ny = year; if (nm > 11) { nm = 0; ny++; }
                    int nday = day - daysInMonth;
                    year = ny; month = nm; selDay = nday;
                    repaint();
                    if (dateListener != null) dateListener.accept(new int[]{ year, month, selDay });   // legacy 槽先（原体）
                    for (java.util.function.Consumer<int[]> l : dateListeners.snapshot()) l.accept(new int[]{ year, month, selDay });   // A5 多播（可变负载：每监听器独立 new int[]）
                }
            }
        });
    }

    /**
     * 设置日期选择监听器。
     *
     * <p>当用户点击日期时，监听器会收到包含年、月（0-11）、日的整型数组。</p>
     *
     * @param l 日期选择监听器，接收 int[]{year, month0, day} 格式的日期数组
     * @throws IllegalArgumentException 如果监听器为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addDateListener} /
     *     {@link #removeDateListener}。
     */
    @Deprecated
    public void setDateListener(Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.dateListener = l;
    }

    /** A5：注册日期选择监听（多播，注册序触发；仅点日格路径回调，setSelected 程序写值不广播——legacy 口径不变）。null 抛 IAE。 */
    public void addDateListener(java.util.function.Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        dateListeners.add(l);
    }

    /** A5：注销日期选择监听。null/未注册无操作。 */
    public void removeDateListener(java.util.function.Consumer<int[]> l) { dateListeners.remove(l); }

    // ==================== W13-T5：显示月 YearMonth 口 + 月份变化监听 ====================

    /**
     * 获取当前显示的年月（W13-T5）。
     *
     * @return 显示年月（裸 int 字段 year/month0 换算为 {@link java.time.YearMonth}）
     */
    public java.time.YearMonth getDisplayedYearMonth() {
        return java.time.YearMonth.of(year, month + 1);
    }

    /**
     * 设置显示的年月（W13-T5）：网格切换 + 清选中 + 淡入 + 月份变化回调——与四向导航
     * 全路径汇入同一单点（{@code changeDisplayedMonth}）。
     * <p>同值早退：与当前显示月相同时不做任何事（不清选中、不回调）。
     * 注意：{@link #setSelected(int, int, int)} 程序写值路径不触发月份回调
     * （与 dateListeners「程序写值不广播」口径一致）。</p>
     *
     * @param ym 目标年月
     * @throws IllegalArgumentException ym 为 null
     */
    public void setDisplayedMonth(java.time.YearMonth ym) {
        if (ym == null) throw new IllegalArgumentException("displayed month must not be null");
        changeDisplayedMonth(ym);
    }

    /**
     * 注册月份变化监听（W13-T5，多播，注册序触发）：显示年月每次实际变化回调
     * {@code (oldYearMonth, newYearMonth)}。
     * <p>触发路径 = 四向导航（prevMonth/nextMonth/prevYear/nextYear——跨年导航
     * YearMonth 变化同样回调）与 {@link #setDisplayedMonth(java.time.YearMonth)}，
     * 全路径汇入单点派发；{@link #setSelected(int, int, int)} 程序写值不回调。
     * {@link java.time.YearMonth} 不可变，无负载篡改面。监听器由组件强引用持有
     * （开发规范 §8.1），匿名 lambda 可以直接传入。</p>
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     * @throws IllegalArgumentException l 为 null
     */
    public void addMonthChangeListener(java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        monthListeners.add(l);
    }

    /**
     * 注销月份变化监听（W13-T5）。null/未注册无操作。
     *
     * @param l 要注销的监听器
     */
    public void removeMonthChangeListener(java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> l) {
        monthListeners.remove(l);
    }

    /**
     * 显示月变更单点（W13-T5）：四向导航与 {@link #setDisplayedMonth(java.time.YearMonth)}
     * 全路径汇入——换算回写裸 int 字段 + 清选中 + 淡入 + 月份回调；同值早退不触发。
     *
     * @param target 目标年月
     */
    private void changeDisplayedMonth(java.time.YearMonth target) {
        java.time.YearMonth old = getDisplayedYearMonth();
        if (target.equals(old)) return;
        year = target.getYear();
        month = target.getMonthValue() - 1;
        selDay = -1;
        anim.go("fade", 0f, 1f);
        fireMonthChange(old, target);
    }

    /**
     * 月份变化广播（快照多播 + 逐监听器异常隔离留痕——ThemeManager/AstRadio.Group
     * fireGroupChange 先例，不影响其余监听器与切换流程）。
     */
    private void fireMonthChange(java.time.YearMonth old, java.time.YearMonth now) {
        for (java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> l : monthListeners.snapshot()) {
            try {
                l.accept(old, now);
            } catch (RuntimeException e) {
                LOG.warn("month change listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 设置选中的日期。
     *
     * <p>程序化设置选中日期，如果月份发生变化会触发淡入动画。</p>
     *
     * @param y  年份（如 2026）
     * @param m0 月份（0-11，0 表示一月）
     * @param d  日期（1-31）
     * @throws IllegalArgumentException 如果月份超出 0-11 范围或日期超出 1-31 范围
     */
    public void setSelected(int y, int m0, int d) {
        if (m0 < 0 || m0 > 11) throw new IllegalArgumentException("month out of range: " + m0);
        if (d < 1 || d > 31) throw new IllegalArgumentException("day out of range: " + d);
        boolean monthChanged = (y != year || m0 != month);
        this.year = y; this.month = m0; this.selDay = d;
        if (monthChanged) { anim.go("fade", 0f, 1f); }
        else repaint();
    }
    /**
     * 获取当前选中的日期。
     *
     * @return 选中日期的数组 [year, month0, day]，如果未选中则返回 null
     */
    public int[] getSelected() {
        return selDay > 0 ? new int[]{ year, month, selDay } : null;
    }

    /**
     * 切换到上一个月。
     *
     * <p>如果当前是一月，则切换到上一年的十二月。切换后会清除选中日期、触发淡入动画，
     * 并通知月份变化监听（{@link #addMonthChangeListener}，W13-T5）。</p>
     */
    public void prevMonth() { changeDisplayedMonth(getDisplayedYearMonth().minusMonths(1)); }

    /**
     * 切换到下一个月。
     *
     * <p>如果当前是十二月，则切换到下一年的一月。切换后会清除选中日期、触发淡入动画，
     * 并通知月份变化监听（{@link #addMonthChangeListener}，W13-T5）。</p>
     */
    public void nextMonth() { changeDisplayedMonth(getDisplayedYearMonth().plusMonths(1)); }

    /**
     * 设置周起始日（W13-T5）：星期表头自该日起重排，网格首日偏移按新周起始重算
     * （既有选中为「日号」格位无关、hover 按下一次事件重算，均不破）。
     * <p>入参为 {@link Calendar} 星期常量口径（{@link Calendar#SUNDAY}=1..{@link Calendar#SATURDAY}=7）；
     * 默认 {@link Calendar#SUNDAY} 与旧版逐位一致。</p>
     *
     * @param weekStart 周起始日（Calendar.SUNDAY..Calendar.SATURDAY）
     * @throws IllegalArgumentException 超出 1..7 范围
     */
    public void setFirstDayOfWeek(int weekStart) {
        if (weekStart < Calendar.SUNDAY || weekStart > Calendar.SATURDAY)
            throw new IllegalArgumentException("firstDayOfWeek out of range: " + weekStart);
        if (this.firstDayOfWeek == weekStart) return;
        this.firstDayOfWeek = weekStart;
        repaint();
    }

    /**
     * 获取组件的首选大小。
     *
     * @return 包含边距的首选尺寸，宽度为 7 个单元格 + 16 像素，高度为标题栏 + 星期表头 + 6 行单元格 + 16 像素
     */
    @Override public Dimension getPreferredSize() { return new Dimension(7 * CELL_W + 16, HEADER_H + WEEK_H + 6 * CELL_H + 16); }

    /**
     * 获取组件的最小大小。
     *
     * @return 不含边距的最小尺寸，宽度为 7 个单元格，高度为标题栏 + 星期表头 + 6 行单元格
     */
    @Override public Dimension getMinimumSize() { return new Dimension(7 * CELL_W, HEADER_H + WEEK_H + 6 * CELL_H); }

    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 获取当前月份的网格信息。
     *
     * @return 数组 [firstWeekday, daysInMonth]，其中 firstWeekday 为本月第一天落在网格的列偏移
     *         （0=周起始列，随 {@link #setFirstDayOfWeek(int)} 重算；SUNDAY 默认下即旧口径 0=周日），
     *         daysInMonth 为本月总天数
     */
    private int[] gridInfo() {
        Calendar cal = new GregorianCalendar(year, month, 1);
        // W13-T5：首日偏移按可配置周起始重算（DAY_OF_WEEK 1=周日..7=周六；fdow=SUNDAY=1
        // 时本式与旧版 DAY_OF_WEEK-1 逐位一致——默认路径像素零变化）
        int firstWeekday = (cal.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7; // 0=周起始列
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        return new int[]{ firstWeekday, daysInMonth };
    }

    /**
     * 第 col 列（0..6）表头对应的 {@link Calendar} 星期常量（W13-T5，包私有：自检用
     * 表头重排映射断言，与 paintComponent 表头绘制同式）。
     *
     * @param col 列下标（0=周起始列）
     * @return Calendar 星期常量（1=周日..7=周六）
     */
    int weekdayOfColumn(int col) { return ((firstDayOfWeek - 1 + col) % 7) + 1; }

    /**
     * 获取指定月份的天数。
     *
     * @param m 月份（0-11）
     * @param y 年份
     * @return 指定月份的天数
     */
    private int daysInMonth(int m, int y) {
        return new GregorianCalendar(y, m, 1).getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /** 命中翻年/翻月按钮区域返回对应 nav 常量，否则 0。 */
    private int navAt(int x, int y) {
        if (y < NB_Y || y > NB_Y + NB_W) return 0;
        int w = getWidth();
        if (x >= NB_X && x <= NB_X + NB_W) return NAV_PREV_YEAR;
        if (x >= NB_X + 28 && x <= NB_X + 28 + NB_W) return NAV_PREV_MONTH;
        if (x >= w - NB_X - 28 - NB_W && x <= w - NB_X - 28) return NAV_NEXT_MONTH;
        if (x >= w - NB_X - NB_W && x <= w - NB_X) return NAV_NEXT_YEAR;
        return 0;
    }

    /**
     * 获取指定单元格上实际绘制的日期数字。
     *
     * <p>用于 self-check 校验，支持上月/本月/下月补位日期的计算。</p>
     *
     * @param cell 单元格索引（0-41）
     * @return 该单元格显示的日期数字（1-31）
     */
    int displayedDayForCell(int cell) {
        int[] grid = gridInfo();
        int firstWeekday = grid[0], daysInMonth = grid[1];
        int day = cell - firstWeekday + 1;
        if (day >= 1 && day <= daysInMonth) return day;
        if (day < 1) {
            int pm = month - 1, py = year; if (pm < 0) { pm = 11; py--; }
            return daysInMonth(pm, py) - (firstWeekday - 1 - cell);
        }
        return day - daysInMonth;
    }

    /**
     * 切换到上一年。
     *
     * <p>年份减 1，清除选中日期、触发淡入动画并通知月份变化监听（跨年导航
     * YearMonth 变化同样回调——W13-T5 单点派发）。</p>
     */
    public void prevYear() { changeDisplayedMonth(getDisplayedYearMonth().minusYears(1)); }

    /**
     * 切换到下一年。
     *
     * <p>年份加 1，清除选中日期、触发淡入动画并通知月份变化监听（跨年导航
     * YearMonth 变化同样回调——W13-T5 单点派发）。</p>
     */
    public void nextYear() { changeDisplayedMonth(getDisplayedYearMonth().plusYears(1)); }

    /**
     * 根据坐标获取单元格索引。
     *
     * @param x 像素 x 坐标
     * @param y 像素 y 坐标
     * @return 单元格索引（0-41），如果坐标不在网格内则返回 -1
     */
    private int cellAt(int x, int y) {
        int ox = 8, oy = HEADER_H + WEEK_H + 8;
        if (x < ox || y < oy) return -1;   // 2026-10-05 审查修复：整数除法向零截断，表头带误命中首行
        int cx = (x - ox) / CELL_W;
        int cy = (y - oy) / CELL_H;
        if (cx > 6 || cy > 5) return -1;
        return cy * 7 + cx;
    }

    /**
     * 绘制日历组件。
     *
     * <p>绘制标题栏、导航按钮、星期表头和日期网格。支持鼠标悬停高亮、
     * 当前日期高亮、选中日期边框等视觉效果。</p>
     *
     * @param g 图形上下文
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth();
        // 整面板 alpha 应用：用 ALPHAComposite
        java.awt.Composite oldComp = g2.getComposite();
        g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(Math.max(0.15f, anim.getProgress("fade"))));
        // 标题栏（i18n 批 2：calendar.month.title，与 AstDatePicker 共用；%02d 补零在参数侧、
        // 数值槽传字符串——keymap 契约 1，渲染结果与原 "2026 年 08 月" 逐字等价）
        String title = AstMessages.getFmt("calendar.month.title",
                String.valueOf(year), String.format("%02d", month + 1));
        g2.setFont(theme().getFontLarge().deriveFont(Font.BOLD));
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), getBackground0(), "AstCalendar title");
        int titleX = (w - fm.stringWidth(title)) / 2;
        g2.drawString(title, titleX, 26);
        // 翻年/翻月按钮：‹‹  ‹      ›  ››（AstIcon 双 V/单 V 细箭头）
        drawNavButton(g2, NB_X, NB_Y, AstIcon.Type.DOUBLE_CHEVRON_LEFT, hoverCell == NAV_PREV_YEAR);
        drawNavButton(g2, NB_X + 28, NB_Y, AstIcon.Type.CHEVRON_LEFT, hoverCell == NAV_PREV_MONTH);
        drawNavButton(g2, w - NB_X - 28 - NB_W, NB_Y, AstIcon.Type.CHEVRON_RIGHT, hoverCell == NAV_NEXT_MONTH);
        drawNavButton(g2, w - NB_X - NB_W, NB_Y, AstIcon.Type.DOUBLE_CHEVRON_RIGHT, hoverCell == NAV_NEXT_YEAR);
        // 星期表头
        int ox = 8, oy = HEADER_H + 8;
        g2.setFont(theme().getFontSmall());
        fm = g2.getFontMetrics();
        g2.setColor(theme().getTextRegular());
        assertContrast(theme().getTextRegular(), getBackground0(), "AstCalendar weekday");
        for (int i = 0; i < 7; i++) {
            // W13-T5：表头按周起始重排（fdow=SUNDAY=1 时 (fdow-1+i)%7==i 与旧版逐位一致）；
            // i18n 批 2：表头现取（en 下 Su/Mo/…，宽度按 FontMetrics 居中）
            String s = weekdayLabel((firstDayOfWeek - 1 + i) % 7);
            int sx = ox + i * CELL_W + (CELL_W - fm.stringWidth(s)) / 2;
            g2.drawString(s, sx, oy + fm.getAscent() + 4);
        }
        oy += WEEK_H;
        // 日期网格
        int[] grid = gridInfo();
        int firstWeekday = grid[0], daysInMonth = grid[1];
        int prevM = month - 1, prevY = year; if (prevM < 0) { prevM = 11; prevY--; }
        int nextM = month + 1, nextY = year; if (nextM > 11) { nextM = 0; nextY++; }
        int prevDim = daysInMonth(prevM, prevY);
        Calendar today = Calendar.getInstance();
        int todayY = today.get(Calendar.YEAR), todayM = today.get(Calendar.MONTH), todayD = today.get(Calendar.DAY_OF_MONTH);
        for (int i = 0; i < 42; i++) {
            int col = i % 7, row = i / 7;
            int x = ox + col * CELL_W, y = oy + row * CELL_H;
            int day = i - firstWeekday + 1;
            boolean inMonth = (day >= 1 && day <= daysInMonth);
            int shown = inMonth ? day : (day < 1 ? prevDim - (firstWeekday - 1 - i) : day - daysInMonth);
            boolean isToday = (year == todayY && month == todayM && day == todayD);
            // 选中判定必须带「本月」守卫：42 格全量计算时首格 day 可为负（如 firstWeekday=2
            // 时首格 day=-1），与缺省 selDay=-1 相等 → 上月末补位格被画成实心选中日；
            // setSelected(…,31) 只校验 1..31，30 天月尾格 day==31（下月补位）同理误高亮
            boolean isSel = selDay > 0 && inMonth && day == selDay;
            boolean isHover = (i == hoverCell);
            // W13-T5：自定义日渲染器受托整格绘制（背景/今日环/数字/标记全权——组件不再
            // 自绘该格，内建对比度断言随默认路径一并跳过：颜色为渲染器自有权）。
            // 该格显示日期 = 本月 1 日平移 (i - firstWeekday) 天（补位格自动落到前后月）
            if (dayRenderer != null) {
                dayRenderer.paintDay(g2, new Rectangle(x, y, CELL_W, CELL_H),
                        java.time.LocalDate.of(year, month + 1, 1).plusDays(i - firstWeekday),
                        inMonth, isSel, isToday, isHover);
                continue;
            }
            Color fg;
            Color bg = null;
            if (isToday) {
                // S-13/S-8：今日 = primary 描边圆框 + primary 派生文字（与 AstDatePicker 面板统一；
                // 原「实心加深 primary 白字」与选中日 info 边框的强弱倒挂一并消除）
                fg = todayInk();
                assertContrast(fg, getBackground0(), "AstCalendar today text");
            } else if (isSel) {
                // S-8/S-13：选中日 = primary 实心底白字（endpointBg，与 AstDatePicker 单值选中/区间端点同一语言；
                // 原 info 灰 2px 边框与全库「选中=primary 系」语言冲突）
                bg = endpointBg();
                fg = Color.WHITE;
                // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）——等值断言防派生回潮
                ElementTheme.check(bg.getRGB() == theme().getPrimary().getRGB(),
                        "AstCalendar 选中日底应为 primary 原色, got " + bg);
            } else if (isHover) { bg = theme().getFillBase(); fg = theme().getTextPrimary(); }
            else if (!inMonth) { fg = theme().getTextPlaceholder(); }
            else { fg = theme().getTextPrimary(); }
            if (!isSel && inMonth) {
                assertContrast(fg, bg != null ? bg : getBackground0(), "AstCalendar day " + day);
            }
            if (bg != null) {
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(x+2, y+2, CELL_W-4, CELL_H-4, 4, 4));
            }
            if (isToday) {
                Color p = theme().getPrimary();
                g2.setColor(p);
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Float(x + 2.5f, y + 2.5f, CELL_W - 5, CELL_H - 5, 4, 4));
            }
            g2.setColor(fg);
            g2.setFont(theme().getFontSmall());
            FontMetrics fm2 = g2.getFontMetrics();
            String s = String.valueOf(shown);
            int sx = x + (CELL_W - fm2.stringWidth(s)) / 2;
            int sy = y + (CELL_H - fm2.getHeight()) / 2 + fm2.getAscent();
            g2.drawString(s, sx, sy);
            // W13-T5：日期标记（默认路径叠加——LocalDate 键命中；自定义 renderer 整格受托时不自动叠加）
            if (markers != null) {
                Marker mk = markers.get(java.time.LocalDate.of(year, month + 1, 1).plusDays(i - firstWeekday));
                if (mk != null) {
                    g2.setColor(mk.getColor());
                    g2.fillOval(x + (CELL_W - 6) / 2, y + CELL_H - 11, 6, 6);   // 圆心=(格中心x, 格底-8)
                }
            }
        }
        g2.setComposite(oldComp);
        g2.dispose();
    }

    /**
     * 判断是否为切换模式。
     *
     * <p>日历不是切换型控件：selected 状态对日历无意义（日期选择由 setSelected(y,m,d) 维护）。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。</p>
     *
     * @return 始终返回 false
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 获取背景颜色（组件所贴面板底：主题 fillBlank）。
     *
     * @return 主题 fillBlank（light #FFFFFF 与旧硬编码白一致；dark 下随主题）
     */
    private Color getBackground0() { return theme().getFillBlank(); }

    /** 导航按钮内 AstIcon 箭头尺寸（px）：居中于 24px 按钮内。 */
    private static final int NAV_ICON = 16; // 评审批 D S-15：内嵌图标统一 12/16/20/24 栅格（14→16）

    /**
     * 绘制导航按钮：hover 时圆角底高亮 + AstIcon 细 V 形箭头
     * （CHEVRON_LEFT/RIGHT、DOUBLE_CHEVRON_LEFT/RIGHT，替代原 ‹/›/‹‹/›› 字符串字形）。
     *
     * @param g2    图形上下文
     * @param x     按钮 x 坐标
     * @param y     按钮 y 坐标
     * @param icon  箭头图标类型
     * @param hover 是否处于悬停状态
     */
    private void drawNavButton(Graphics2D g2, int x, int y, AstIcon.Type icon, boolean hover) {
        RoundRectangle2D r = new RoundRectangle2D.Float(x, y, 24, 24, 6, 6);
        g2.setColor(hover ? theme().getFillBase() : new Color(0, 0, 0, 0));
        if (hover) g2.fill(r);
        g2.setColor(theme().getTextRegular());
        assertContrast(theme().getTextRegular(), getBackground0(), "AstCalendar nav");
        Graphics2D ig = (Graphics2D) g2.create();
        ig.translate(x + (24 - NAV_ICON) / 2, y + (24 - NAV_ICON) / 2);
        AstIcon.paintIcon(ig, icon, theme().getTextRegular(), NAV_ICON, 0f);
        ig.dispose();
    }

    // ==================== W13-T5：DayRenderer / DateMarkers（最小接口 + 默认回退） ====================

    /**
     * 单日格自定义渲染器（W13-T5 最小接口）：设置后组件把整格绘制全权交给实现
     * ——背景/今日描边环/数字/标记都不再自绘（选中/今日/hover 状态旗标入参自决），
     * 内建对比度断言随默认路径一并跳过（颜色为渲染器自有权，可读性责任在使用方）。
     *
     * <p>坐标口径：{@code g} 为<b>组件坐标系</b>（未平移），{@code cell} 为该格边界
     * （CELL_W×CELL_H，组件坐标）；整面板淡入合成（fade）在委托前已生效，
     * 渲染器输出随之参与淡入。</p>
     *
     * <h3>用法示例：</h3>
     * <pre>{@code
     * cal.setDayRenderer(new AstCalendar.DayRenderer() {
     *     public void paintDay(Graphics2D g, Rectangle cell, LocalDate date,
     *                          boolean inMonth, boolean selected, boolean today, boolean hovered) {
     *         g.setColor(inMonth ? Color.BLACK : Color.LIGHT_GRAY);
     *         g.drawString(String.valueOf(date.getDayOfMonth()), cell.x + 8, cell.y + 20);
     *     }
     * });
     * }</pre>
     */
    public interface DayRenderer {
        /**
         * 渲染一个日期格（42 格全部委托，含前后月补位格）。
         *
         * @param g        组件坐标系图形上下文
         * @param cell     该格边界（组件坐标，CELL_W×CELL_H）
         * @param date     该格实际显示的日期（含前后月补位日期换算）
         * @param inMonth  是否属当前显示月（补位格 false）
         * @param selected 该格是否为选中日
         * @param today    该格是否为今日
         * @param hovered  该格是否处于悬停
         */
        void paintDay(Graphics2D g, Rectangle cell, java.time.LocalDate date,
                      boolean inMonth, boolean selected, boolean today, boolean hovered);
    }

    /**
     * 日期标记（W13-T5）：在指定日期格底部叠加彩色圆点（直径 6px、水平居中、圆心距格底 8px）。
     * 颜色为调用方自有权（不派生不内建断言——装饰性标记，可读性责任在使用方）。
     * 默认绘制路径自动叠加；设置了 {@link DayRenderer} 时整格受托、标记不自动叠加
     * （渲染器自绘时请自持标记数据）。
     */
    public static final class Marker {
        /** 圆点颜色。 */
        private final java.awt.Color color;

        /**
         * 创建标记。
         *
         * @param color 圆点颜色
         * @throws IllegalArgumentException color 为 null
         */
        public Marker(java.awt.Color color) {
            if (color == null) throw new IllegalArgumentException("marker color must not be null");
            this.color = color;
        }

        /**
         * 获取圆点颜色。
         *
         * @return 圆点颜色
         */
        public java.awt.Color getColor() { return color; }
    }

    /**
     * 设置单日格自定义渲染器（W13-T5）：null 回退默认三态绘制——选中/今日/hover
     * 既有语言，<b>默认路径像素零变化</b>（回归口径）。
     *
     * @param r 渲染器或 null（默认路径）
     */
    public void setDayRenderer(DayRenderer r) {
        this.dayRenderer = r;
        repaint();
    }

    /**
     * 设置日期标记表（W13-T5）：标记按 {@link java.time.LocalDate} 键命中——周起始切换
     * 导致格位变化时圆点随日期移位。防御性拷贝（后续调用方改动不影响组件）；null 清除全部标记。
     *
     * @param m 日期→标记映射，null 清除
     */
    public void setDateMarkers(java.util.Map<java.time.LocalDate, Marker> m) {
        this.markers = m == null ? null : new java.util.LinkedHashMap<java.time.LocalDate, Marker>(m);
        repaint();
    }

    /**
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括参数验证、网格信息、日期选择、月份/年份切换、
     * 补位日期计算、离屏绘制对比度断言等。</p>
     */

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中日实心底（S-8/S-13 统一）：主色沿"远离白字"方向加深到白字 ≥ 4.5:1
     * （与 {@link AstDatePicker#endpointBg} 同式同语言——「选中=primary 实心系」；
     * 原选中日为 info 灰 2px 边框，与全库「选中=primary 系」语言冲突且比今日格更不起眼）。
     */
    /** 端点底色：primary 原色（2026-11-28 提亮裁定；白字走实心填充豁免）。 */
    Color endpointBg() { return theme().getPrimary(); }

    /** 今日格文字墨（S-13 统一）：今日改 primary 描边圆框（非文字图形豁免），
     * 数字用 primary 派生到对面板底 fillBlank ≥ 4.5:1（与 {@link AstDatePicker#todayInk} 同式；
     * 原实现今日格实心 primary 加深底白字，与 DatePicker 的「今天=描边」互相冲突）。
     */
    Color todayInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 4.5f); }

    /** 统计矩形区域内接近选中实心底色（endpointBg）的不透明像素数
     * （评审严重-1 回归断言用，容差 10；只扫目标格——今日格数字墨 todayInk()
     * 与 endpointBg() 同式同色，全图扫描会把今日数字误计为选中底）。 */
    private static int countSelBgPixels(java.awt.image.BufferedImage img, Color selBg,
                                        int x0, int y0, int w, int h) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y0 + h); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x0 + w); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - selBg.getRed()) <= 10 && Math.abs(g - selBg.getGreen()) <= 10
                        && Math.abs(b - selBg.getBlue()) <= 10) n++;
            }
        }
        return n;
    }

    /**
     * 断言自检：null 监听器与非法年月日参数 IAE、网格信息（月首星期/天数）、选中
     * roundtrip、前后月切换跨年与渲染像素。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstCalendar().setDateListener(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null listener must throw"; threw = false;
        try { new AstCalendar().setSelected(2026, -1, 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "month<0 must throw"; threw = false;
        try { new AstCalendar().setSelected(2026, 12, 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "month>11 must throw"; threw = false;
        try { new AstCalendar().setSelected(2026, 0, 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "day<1 must throw"; threw = false;
        try { new AstCalendar().setSelected(2026, 0, 32); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "day>31 must throw";

        AstCalendar cal = new AstCalendar();
        // 网格信息校验：2026-08-01 是周六 → firstWeekday=6
        cal.year = 2026; cal.month = 7; // August
        int[] grid = cal.gridInfo();
        assert grid[0] == 6 : "2026-08-01 firstWeekday 应为 6（周六），实际=" + grid[0];
        assert grid[1] == 31 : "2026-08 共 31 天，实际=" + grid[1];

        cal.setSelected(2026, 7, 15);
        int[] sel = cal.getSelected();
        assert sel != null && sel[0] == 2026 && sel[1] == 7 && sel[2] == 15 : "getSelected roundtrip";

        // prevMonth / nextMonth
        cal.year = 2026; cal.month = 0; cal.selDay = 5;
        cal.prevMonth();
        assert cal.year == 2025 && cal.month == 11 : "prevMonth 跨年";
        cal.nextMonth();
        assert cal.year == 2026 && cal.month == 0 : "nextMonth 跨年";
        cal.month = 11; cal.nextMonth();
        assert cal.year == 2027 && cal.month == 0 : "nextMonth 跨年";

        // prevYear / nextYear
        cal.year = 2026; cal.month = 5; cal.prevYear();
        assert cal.year == 2025 && cal.month == 5 : "prevYear";
        cal.nextYear();
        assert cal.year == 2026 && cal.month == 5 : "nextYear";
        cal.year = 2020; cal.prevYear();
        assert cal.year == 2019 : "prevYear 跨年";
        cal.year = 2019; cal.nextYear();
        assert cal.year == 2020 : "nextYear 跨年";

        // 补位日期：2026-08 firstWeekday=6（周六），上月=7月31天
        cal.year = 2026; cal.month = 7; // August
        assert cal.displayedDayForCell(0) == 26 : "cell0 应为上月26，实际=" + cal.displayedDayForCell(0);
        assert cal.displayedDayForCell(5) == 31 : "cell5 应为上月31，实际=" + cal.displayedDayForCell(5);
        assert cal.displayedDayForCell(6) == 1 : "cell6 应为本月1";
        assert cal.displayedDayForCell(36) == 31 : "cell36 应为本月31";
        assert cal.displayedDayForCell(37) == 1 : "cell37 应为下月1";
        assert cal.displayedDayForCell(41) == 5 : "cell41 应为下月5，实际=" + cal.displayedDayForCell(41);

        final int[] fired = {0};
        final AstCalendar cal2 = new AstCalendar();
        cal2.setDateListener(new java.util.function.Consumer<int[]>() { public void accept(int[] d) { fired[0]++; }});

        // 离屏绘制校验对比度断言
        cal2.year = 2026; cal2.month = 7;
        cal2.setSize(cal2.getPreferredSize());
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                cal2.getWidth(), cal2.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { cal2.paint(gg); } finally { gg.dispose(); }
        // 扫描整图确认有非透明像素被绘制
        boolean anyPainted = false;
        outer:
        for (int y = 0; y < img.getHeight(); y += 4) {
            for (int x = 0; x < img.getWidth(); x += 4) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 100) { anyPainted = true; break outer; }
            }
        }
        assert anyPainted : "calendar 应绘制出非透明像素";

        // 回归（Bug 6 + S-8/S-13 重写）：选中态必须能真实绘制且可辨识。此前选中样式曾经历
        // 「主色文字 + 主色 30 alpha 底色」（assertContrast 忽略 alpha 后 fg/bg 相同，比率 1.0，
        // 真实重绘时在 paintComponent 内抛 AssertionError 中断绘制 → 用户看到"点击不选中"）
        // 与「info 灰 2px 边框」（与全库「选中=primary 系」语言冲突）。
        // 现选中态 = endpointBg 实心底白字（与 AstDatePicker 单值选中/区间端点同一语言），
        // 离屏绘制不得抛断言，且选中格中心像素必须 == endpointBg、格内存在白色数字笔画。
        java.util.Calendar todayCal = java.util.Calendar.getInstance();
        int selDayForTest = 15;
        if (todayCal.get(java.util.Calendar.YEAR) == 2026 && todayCal.get(java.util.Calendar.MONTH) == 7
                && todayCal.get(java.util.Calendar.DAY_OF_MONTH) == 15) selDayForTest = 16;
        cal2.selDay = selDayForTest;
        // 中和 setup 触发的翻月/setSelected 淡入：整面板 AlphaComposite 随 fade 进度走，
        // 快机上离屏采样常落在动画中段（实测 α≈0.7 混白），Windows 慢机冷启动恰好放完
        // 才全绿——setProgress 自带 stop，是库内确定性跳动画的既定通道
        cal2.anim.setProgress("fade", 1f);
        java.awt.image.BufferedImage selImg = new java.awt.image.BufferedImage(
                cal2.getWidth(), cal2.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = selImg.createGraphics();
        try { cal2.paint(sg); } finally { sg.dispose(); }
        int selCell = cal2.gridInfo()[0] + selDayForTest - 1;
        int bx = 8 + (selCell % 7) * CELL_W, by = HEADER_H + WEEK_H + 8 + (selCell / 7) * CELL_H;
        Color selExpected = cal2.endpointBg();
        // 采样点避开居中绘制的白色日期数字：其 AA 边缘可恰扫过格正中心（数字宽度/
        // 字距随平台字体浮动，macOS 实测中心=白蓝混色）。取数字带上方 (by+5) 与下方
        // (by+CELL_H-4) 两处——均在 (x+2,y+2,CELL_W-4,CELL_H-4) 圆角矩形实心区内，
        // 且与 fontSmall 数字带（fm 高 ≤ 20px）上下各留 ≥1px 隔离
        int[] probeYs = { by + 5, by + CELL_H - 4 };
        for (int probeY : probeYs) {
            Color selCenter = new Color(selImg.getRGB(bx + CELL_W / 2, probeY));
            int selDiff = Math.abs(selCenter.getRed() - selExpected.getRed())
                    + Math.abs(selCenter.getGreen() - selExpected.getGreen())
                    + Math.abs(selCenter.getBlue() - selExpected.getBlue());
            assert selDiff <= 6 : "选中日期格实心底应为 endpointBg（Bug 6 回归 + S-8/S-13）, y=" + probeY
                    + " px=" + selCenter + " expected=" + selExpected;
        }
        boolean whiteInk = false;
        for (int y = by + 4; y < by + CELL_H - 4 && !whiteInk; y++) {
            for (int x = bx + 4; x < bx + CELL_W - 4; x++) {
                Color wc = new Color(selImg.getRGB(x, y));
                if (wc.getRed() >= 250 && wc.getGreen() >= 250 && wc.getBlue() >= 250) { whiteInk = true; break; }
            }
        }
        assert whiteInk : "选中日期格内应存在白色数字笔画（S-8/S-13）";
        // 今日格：primary 描边圆框必须实际绘出（当月实例 + 描边环边缘采样存在接近 primary 的像素；
        // 容差 90 覆盖 1.5px 描边的抗锯齿边缘混色，仍远区别于 fillBase/白底）
        AstCalendar calToday = new AstCalendar();   // 默认即当月
        calToday.setSize(calToday.getPreferredSize());
        java.awt.image.BufferedImage todayImg = new java.awt.image.BufferedImage(
                calToday.getWidth(), calToday.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg2 = todayImg.createGraphics();
        try { calToday.paint(tg2); } finally { tg2.dispose(); }
        int tCell = calToday.gridInfo()[0] + todayCal.get(java.util.Calendar.DAY_OF_MONTH) - 1;
        int tbx = 8 + (tCell % 7) * CELL_W, tby = HEADER_H + WEEK_H + 8 + (tCell / 7) * CELL_H;
        Color pr = theme().getPrimary();
        boolean ringPainted = false;
        outerToday:
        for (int y = tby + 1; y < tby + CELL_H - 1 && !ringPainted; y++) {
            for (int x = tbx + 1; x < tbx + CELL_W - 1; x++) {
                boolean onEdge = (x <= tbx + 4 || x >= tbx + CELL_W - 5 || y <= tby + 4 || y >= tby + CELL_H - 5);
                if (!onEdge) continue;
                Color p = new Color(todayImg.getRGB(x, y));
                int d = Math.abs(p.getRed() - pr.getRed()) + Math.abs(p.getGreen() - pr.getGreen())
                        + Math.abs(p.getBlue() - pr.getBlue());
                if (d <= 90) { ringPainted = true; break outerToday; }
            }
        }
        assert ringPainted : "今日格应绘出 primary 描边圆框（S-13）";
        cal2.selDay = -1;

        // ---- 回归（评审严重-1）：选中判定带「本月」守卫——以下两种状态下任何格都不得出现
        //      endpointBg 实心选中底：① selDay 缺省 -1 且首格 day=-1（2026-09-01 周二 →
        //      firstWeekday=2），旧判定 -1==-1 把上月末补位格画成选中；② setSelected(…,31)
        //      落在 30 天月（2026-04 共 30 天），尾格 day==31 是下月补位，旧判定同样误高亮。
        AstCalendar calGuard = new AstCalendar();
        calGuard.setSize(calGuard.getPreferredSize());
        // ① 2026-09：firstWeekday=2，首格 day=-1 恰与缺省 selDay=-1 相等（命中面最大的月份）
        calGuard.year = 2026; calGuard.month = 8;
        assert calGuard.gridInfo()[0] == 2 : "2026-09-01 应为周二（firstWeekday=2），实际="
                + calGuard.gridInfo()[0];
        java.awt.image.BufferedImage guardImg1 = new java.awt.image.BufferedImage(
                calGuard.getWidth(), calGuard.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg1 = guardImg1.createGraphics();
        try { calGuard.paint(gg1); } finally { gg1.dispose(); }
        // 只扫首格（cell 0，day=-1 的上月末补位格）区域
        assert countSelBgPixels(guardImg1, calGuard.endpointBg(),
                8, HEADER_H + WEEK_H + 8, CELL_W, CELL_H) == 0
                : "未选中时上月末补位格不得画成实心选中底（评审严重-1 回归）";
        // ② 30 天月 setSelected(…,31)：day==31 落在下月补位格，不得高亮
        calGuard.setSelected(2026, 3, 31); // 2026-04 共 30 天，31 为越界日
        java.awt.image.BufferedImage guardImg2 = new java.awt.image.BufferedImage(
                calGuard.getWidth(), calGuard.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg2 = guardImg2.createGraphics();
        try { calGuard.paint(gg2); } finally { gg2.dispose(); }
        // day 31 所在格 = firstWeekday + 31 − 1 = cell 33（2026-04 firstWeekday=3，下月补位）
        assert calGuard.gridInfo()[1] == 30 && 3 + 31 - 1 == 33 : "2026-04 网格前提";
        assert countSelBgPixels(guardImg2, calGuard.endpointBg(),
                8 + (33 % 7) * CELL_W, HEADER_H + WEEK_H + 8 + (33 / 7) * CELL_H, CELL_W, CELL_H) == 0
                : "越界日（30 天月的 31）不得画成实心选中底（评审严重-1 回归）";
        assertKeyboardAccessible(this, "AstCalendar");

        // ---- 四主题对比度矩阵：今日格文字墨 on fillBlank、选中日白字 on endpointBg
        //      （S-13 统一语言后对绘制实际使用的色断言）----
        String savedCalTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(todayInk(), theme().getFillBlank(), tn + " AstCalendar 今日格文字 on fillBlank");
                // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）；endpointBg 等值断言见绘制处
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCalTheme);
        }
        assert savedCalTheme.equals(theme().getName()) : "Calendar 对比度矩阵后主题现场应恢复";

        // ---- dark 白底回归：面板底基线 token 化后，深色主题下文字/网格应随主题可读 ----
        // （面板底基线曾硬编码 Color.WHITE；日历本体不绘制底色、随宿主面板，dark 下宿主为
        //   fillBlank。切深色主题重跑对比度断言与离屏绘制，验证主题文字墨大量可见 →
        //   finally 恢复主题。注意：深色主题的 textPrimary 接近纯白，故不能以"纯白像素数"
        //   作为残留白面指标——白色在深色主题下是合法文字墨。）
        String savedCalDarkTheme = theme().getName();
        final Throwable[] calDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    Color ink = theme().getTextPrimary();
                    assertContrast(ink, dfb, "AstCalendar title (" + dark + ")");
                    AstCalendar dcal = new AstCalendar();
                    dcal.year = 2026; dcal.month = 7;
                    dcal.setSize(dcal.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            dcal.getWidth(), dcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dcal.paint(dgg); } finally { dgg.dispose(); }
                    // 主题文字墨可见性：日期网格应出现大量接近 textPrimary 的不透明像素
                    int inkPixels = 0;
                    for (int y = 0; y < dimg.getHeight(); y++)
                        for (int x = 0; x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            if (((p >>> 24) & 0xFF) < 200) continue;
                            if (Math.abs(((p >> 16) & 0xFF) - ink.getRed()) <= 24
                                    && Math.abs(((p >> 8) & 0xFF) - ink.getGreen()) <= 24
                                    && Math.abs((p & 0xFF) - ink.getBlue()) <= 24) inkPixels++;
                        }
                    assert inkPixels > 300 : dark + " 日期文字应可见（textPrimary 像素缺失）, inkPixels=" + inkPixels;
                }
            } catch (Throwable t) { calDarkErr[0] = t; }
        }}); } catch (Throwable t) { calDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedCalDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedCalDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (calDarkErr[0] != null) throw new RuntimeException(calDarkErr[0]);
        assert savedCalDarkTheme.equals(theme().getName()) : "Calendar dark 分支后主题现场应恢复";

        // ---- A5：监听器多播（dateListener；样板同 AstInputNumber/AstCascader）----
        // 触发走用户路径：点日格（合成 MOUSE_PRESSED；cellAt 纯坐标数学，无需可见窗）；
        // setSelected 程序写值不广播，legacy 口径不变
        {
            AstCalendar a5cal = new AstCalendar();
            a5cal.year = 2026; a5cal.month = 7;   // 2026-08：firstWeekday=6（周六）、31 天（文首网格前提）
            assert a5cal.gridInfo()[0] == 6 : "A5 前提：2026-08 firstWeekday=6";
            final java.util.List<String> a5calOrder = new java.util.ArrayList<String>();
            java.util.function.Consumer<int[]> a5calL1 = new java.util.function.Consumer<int[]>() {
                /** 收听并篡改（可变负载独立性探针）。 */
                public void accept(int[] d) { a5calOrder.add("一:" + d[0] + "-" + d[1] + "-" + d[2]); d[0] = -1; }
            };
            java.util.function.Consumer<int[]> a5calL2 = new java.util.function.Consumer<int[]>() {
                /** 收听。 */
                public void accept(int[] d) { a5calOrder.add("二:" + d[0] + "-" + d[1] + "-" + d[2]); }
            };
            a5cal.addDateListener(a5calL1);
            a5cal.addDateListener(a5calL2);
            // day → cell 反算：cell = firstWeekday + day - 1；格中心 = 8 + col*CELL_W + 18, 72 + row*CELL_H + 16
            // ① 双监听按注册序都触发 + 每监听器独立负载（l1 篡改不得影响 l2）
            a5cal.dispatchEvent(new java.awt.event.MouseEvent(a5cal, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 8 + 6 * 36 + 18, 40 + 24 + 8 + 2 * 32 + 16, 1, false));   // cell 20 = day 15
            assert a5calOrder.equals(java.util.Arrays.asList("一:2026-7-15", "二:2026-7-15"))
                    : "① 双监听注册序+独立负载: " + a5calOrder;
            assert a5cal.getSelected() != null && a5cal.getSelected()[2] == 15 : "① 点选应选中 day 15";
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            a5calOrder.clear();
            a5cal.removeDateListener(a5calL1);
            a5cal.removeDateListener(a5calL1);
            a5cal.removeDateListener(null);
            a5cal.removeDateListener(d -> {});
            a5cal.dispatchEvent(new java.awt.event.MouseEvent(a5cal, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 8 + 0 * 36 + 18, 40 + 24 + 8 + 3 * 32 + 16, 1, false));   // cell 21 = day 16
            assert a5calOrder.equals(java.util.Arrays.asList("二:2026-7-16"))
                    : "③ remove 幂等后仅 l2: " + a5calOrder;
            // ⑤ 旧 setter 回归：legacy 槽先/多播后（null IAE 已于文首断言）
            a5calOrder.clear();
            a5cal.setDateListener(new java.util.function.Consumer<int[]>() {
                /** 收听。 */
                public void accept(int[] d) { a5calOrder.add("旧:" + d[0] + "-" + d[1] + "-" + d[2]); }
            });
            a5cal.dispatchEvent(new java.awt.event.MouseEvent(a5cal, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 8 + 1 * 36 + 18, 40 + 24 + 8 + 3 * 32 + 16, 1, false));   // cell 22 = day 17
            assert a5calOrder.equals(java.util.Arrays.asList("旧:2026-7-17", "二:2026-7-17"))
                    : "⑤ legacy 先/多播后: " + a5calOrder;
            // 评审补钉（Important）：补位分支多播孪生行覆盖——上月/下月补位格合成点击
            //（2026-08 网格：cell 0 = 上月 2026-07-26、cell 37 = 下月 2026-09-01；
            //  补位点击会跳月改 year/month，两击之间复位回 2026-08 网格再算坐标）
            a5calOrder.clear();
            a5cal.dispatchEvent(new java.awt.event.MouseEvent(a5cal, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 8 + 0 * 36 + 18, 40 + 24 + 8 + 0 * 32 + 16, 1, false));   // cell 0 = 上月补位 26
            assert a5calOrder.equals(java.util.Arrays.asList("旧:2026-6-26", "二:2026-6-26"))
                    : "补位(上月)：legacy 先/多播后且 y/m/d 三元组正确: " + a5calOrder;
            int[] a5pm = a5cal.getSelected();
            assert a5pm != null && a5pm[0] == 2026 && a5pm[1] == 6 && a5pm[2] == 26
                    : "补位(上月)：点击应跳到 2026-07 并选中 26, got " + java.util.Arrays.toString(a5pm);
            a5cal.year = 2026; a5cal.month = 7;   // 复位回 2026-08 网格（上月补位点击已跳月）
            a5calOrder.clear();
            a5cal.dispatchEvent(new java.awt.event.MouseEvent(a5cal, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 8 + 2 * 36 + 18, 40 + 24 + 8 + 5 * 32 + 16, 1, false));   // cell 37 = 下月补位 1
            assert a5calOrder.equals(java.util.Arrays.asList("旧:2026-8-1", "二:2026-8-1"))
                    : "补位(下月)：legacy 先/多播后且 y/m/d 三元组正确: " + a5calOrder;
            // ④ add(null) IAE
            boolean a5calThrew = false;
            try { a5cal.addDateListener(null); } catch (IllegalArgumentException e) { a5calThrew = true; }
            assert a5calThrew : "④ addDateListener(null) 应抛 IAE";
        }

        // ===== W13-T5：月份监听（A5 多播）+ 显示月 YearMonth 口 + 周起始 + DayRenderer·DateMarkers =====
        {
            // ---- ① addMonthChangeListener：四向导航 + setDisplayedMonth 单点派发（old,new 载荷）----
            AstCalendar mcal = new AstCalendar();
            mcal.year = 2026; mcal.month = 6;   // 2026-07
            assert java.time.YearMonth.of(2026, 7).equals(mcal.getDisplayedYearMonth())
                    : "getDisplayedYearMonth 应换算 month 0-11 → YearMonth, got " + mcal.getDisplayedYearMonth();
            final java.util.List<String> mGot = new java.util.ArrayList<String>();
            final java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> mL1 =
                    new java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth>() {
                        public void accept(java.time.YearMonth o, java.time.YearMonth n) { mGot.add("一:" + o + "→" + n); }
                    };
            final java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth> mL2 =
                    new java.util.function.BiConsumer<java.time.YearMonth, java.time.YearMonth>() {
                        public void accept(java.time.YearMonth o, java.time.YearMonth n) { mGot.add("二:" + o + "→" + n); }
                    };
            mcal.addMonthChangeListener(mL1);
            mcal.addMonthChangeListener(mL2);
            // setSelected 程序写值不广播（brief 路径清单外——与 dateListeners「程序写值不广播」口径一致）
            int mCnt = mGot.size();
            mcal.setSelected(2026, 6, 20);
            assert mGot.size() == mCnt : "setSelected 不触发月份回调";
            assert mcal.getSelected() != null && mcal.getSelected()[2] == 20 : "选中前提";
            // 四向导航全路径回调（含跨年导航——YearMonth 变化即回调）
            mcal.prevMonth();
            assert mGot.equals(java.util.Arrays.asList("一:2026-07→2026-06", "二:2026-07→2026-06"))
                    : "prevMonth 应按注册序回调 (old,new), got " + mGot;
            assert java.time.YearMonth.of(2026, 6).equals(mcal.getDisplayedYearMonth()) : "prevMonth 后显示月应 2026-06";
            assert mcal.getSelected() == null : "翻月清选中（既有口径不变）";
            mcal.nextMonth();
            mcal.prevYear();
            mcal.nextYear();
            assert mGot.size() == 8 : "四向导航 ×2 监听器应 8 次回调, got " + mGot.size();
            assert "一:2026-06→2026-07".equals(mGot.get(2)) : "nextMonth 回调载荷";
            assert "一:2026-07→2025-07".equals(mGot.get(4)) : "prevYear 跨年导航 YearMonth 变化应回调";
            assert "一:2025-07→2026-07".equals(mGot.get(6)) : "nextYear 跨年导航应回调";
            // 同值早退：setDisplayedMonth(当前月) 不回调
            mCnt = mGot.size();
            mcal.setDisplayedMonth(mcal.getDisplayedYearMonth());
            assert mGot.size() == mCnt : "setDisplayedMonth 同值早退不回调";
            // setDisplayedMonth：int↔YearMonth 换算 + 网格切换 + 回调 (old,new)
            mcal.setDisplayedMonth(java.time.YearMonth.of(2024, 2));
            assert mcal.year == 2024 && mcal.month == 1 : "setDisplayedMonth 应换算为裸 int 字段, got "
                    + mcal.year + "/" + mcal.month;
            assert mcal.gridInfo()[1] == 29 : "显示月切换后网格应为 2024-02 闰月 29 天, got " + mcal.gridInfo()[1];
            assert mcal.getSelected() == null : "setDisplayedMonth 清选中（导航同口径）";
            assert mGot.size() == mCnt + 2 && "一:2026-07→2024-02".equals(mGot.get(mCnt))
                    && "二:2026-07→2024-02".equals(mGot.get(mCnt + 1)) : "setDisplayedMonth 回调 (old,new), got " + mGot;
            boolean mThrew = false;
            try { mcal.setDisplayedMonth(null); } catch (IllegalArgumentException e) { mThrew = true; }
            assert mThrew : "setDisplayedMonth(null) 应 IAE";
            // remove 幂等/null 无操作；注销后仅余 mL2
            mGot.clear();
            mcal.removeMonthChangeListener(mL1);
            mcal.removeMonthChangeListener(mL1);
            mcal.removeMonthChangeListener(null);
            mcal.nextMonth();
            assert mGot.equals(java.util.Arrays.asList("二:2024-02→2024-03")) : "注销后仅 mL2 收到, got " + mGot;
            mThrew = false;
            try { mcal.addMonthChangeListener(null); } catch (IllegalArgumentException e) { mThrew = true; }
            assert mThrew : "addMonthChangeListener(null) 应 IAE";

            // ---- ② setFirstDayOfWeek(MONDAY)：表头重排 + 首日偏移重算 + 既有选中/hover 不破 ----
            AstCalendar fcal = new AstCalendar();
            fcal.year = 2026; fcal.month = 7;   // 2026-08-01 = 周六
            assert fcal.gridInfo()[0] == 6 : "默认周日起始：2026-08-01 周六应落列 6, got " + fcal.gridInfo()[0];
            fcal.setSelected(2026, 7, 15);
            fcal.setSize(fcal.getPreferredSize());
            fcal.anim.setProgress("fade", 1f);
            java.awt.image.BufferedImage imgSUN = new java.awt.image.BufferedImage(
                    fcal.getWidth(), fcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gsun = imgSUN.createGraphics();
            try { fcal.paint(gsun); } finally { gsun.dispose(); }
            fcal.setFirstDayOfWeek(Calendar.MONDAY);
            assert fcal.gridInfo()[0] == 5 : "周一起始：周六应重算到列 5（首日偏移重算）, got " + fcal.gridInfo()[0];
            assert fcal.weekdayOfColumn(0) == Calendar.MONDAY && fcal.weekdayOfColumn(6) == Calendar.SUNDAY
                    : "表头应重排为 一…日（列 0=周一、列 6=周日）";
            assert fcal.displayedDayForCell(5) == 1 : "8/1 应落位 cell 5（周一起始）";
            assert fcal.displayedDayForCell(7) == 3 : "3 日格子落位断言：8/3 应落位 cell 7（行 1 列 0）, got "
                    + fcal.displayedDayForCell(7);
            assert fcal.displayedDayForCell(0) == 27 : "cell 0 应为上月补位 7/27（周一）, got " + fcal.displayedDayForCell(0);
            int[] fSel = fcal.getSelected();
            assert fSel != null && fSel[0] == 2026 && fSel[1] == 7 && fSel[2] == 15 : "setFirstDayOfWeek 既有选中不破";
            java.awt.image.BufferedImage imgMON = new java.awt.image.BufferedImage(
                    fcal.getWidth(), fcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gmon = imgMON.createGraphics();
            try { fcal.paint(gmon); } finally { gmon.dispose(); }
            // 表头带（HEADER_H..+WEEK_H 首列）像素必须变化——重排实际发生（像素级钉）
            boolean headerChanged = false;
            outerHdr:
            for (int y = HEADER_H; y < HEADER_H + WEEK_H && !headerChanged; y++) {
                for (int x = 8; x < 8 + CELL_W; x++) {
                    if (imgSUN.getRGB(x, y) != imgMON.getRGB(x, y)) { headerChanged = true; break outerHdr; }
                }
            }
            assert headerChanged : "setFirstDayOfWeek(MONDAY) 后首列表头像素必须变化（表头重排）";
            // 选中格随重排移位仍绘出实心底（选中格 15 → cell 19：列 5 行 2）
            int fSelCell = fcal.gridInfo()[0] + 15 - 1;
            assert countSelBgPixels(imgMON, fcal.endpointBg(),
                    8 + (fSelCell % 7) * CELL_W, HEADER_H + WEEK_H + 8 + (fSelCell / 7) * CELL_H, CELL_W, CELL_H) > 0
                    : "重排后选中日实心底应随偏移重算移位仍绘出";
            // hover 不破：重排后 mouseMoved 直派仍按网格命中（cell 19 中心）
            fcal.dispatchEvent(new java.awt.event.MouseEvent(fcal, java.awt.event.MouseEvent.MOUSE_MOVED,
                    System.currentTimeMillis(), 0, 8 + (fSelCell % 7) * CELL_W + CELL_W / 2,
                    HEADER_H + WEEK_H + 8 + (fSelCell / 7) * CELL_H + CELL_H / 2, 0, false));
            assert fcal.hoverCell == fSelCell : "重排后 hover 应按新网格命中 cell " + fSelCell + ", got " + fcal.hoverCell;
            // 越界 IAE + 状态不破坏
            boolean fThrew = false;
            try { fcal.setFirstDayOfWeek(0); } catch (IllegalArgumentException e) { fThrew = true; }
            assert fThrew : "setFirstDayOfWeek(0) 应 IAE";
            fThrew = false;
            try { fcal.setFirstDayOfWeek(8); } catch (IllegalArgumentException e) { fThrew = true; }
            assert fThrew : "setFirstDayOfWeek(8) 应 IAE";
            assert fcal.gridInfo()[0] == 5 : "IAE 后周起始状态不被破坏";
            fcal.setFirstDayOfWeek(Calendar.SUNDAY);
            assert fcal.gridInfo()[0] == 6 : "还原周日起始应回到列 6";
            fcal.anim.stopAll();

            // ---- ③ DayRenderer：委托被调 + 输出真实到达画布 + 默认回退像素零变化 ----
            AstCalendar rcal = new AstCalendar();
            rcal.year = 2026; rcal.month = 7; rcal.selDay = 15;
            rcal.setSize(rcal.getPreferredSize());
            rcal.anim.setProgress("fade", 1f);
            java.awt.image.BufferedImage imgA = new java.awt.image.BufferedImage(
                    rcal.getWidth(), rcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ga = imgA.createGraphics();
            try { rcal.paint(ga); } finally { ga.dispose(); }
            final java.util.List<String> rendCalls = new java.util.ArrayList<String>();
            AstCalendar.DayRenderer rec = new AstCalendar.DayRenderer() {
                public void paintDay(Graphics2D g, java.awt.Rectangle cell, java.time.LocalDate date,
                                     boolean inMonth, boolean selected, boolean today, boolean hovered) {
                    rendCalls.add(date + "@" + cell.x + "," + cell.y + "|in=" + inMonth + ",sel=" + selected
                            + ",today=" + today + ",hov=" + hovered);
                    g.setColor(java.awt.Color.MAGENTA);
                    g.fill(cell);   // 自定义可见墨——整格洋红
                }
            };
            rcal.setDayRenderer(rec);
            java.awt.image.BufferedImage imgB = new java.awt.image.BufferedImage(
                    rcal.getWidth(), rcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gb = imgB.createGraphics();
            try { rcal.paint(gb); } finally { gb.dispose(); }
            assert rendCalls.size() == 42 : "自定义 renderer 应受托 42 格全部绘制, got " + rendCalls.size();
            // 2026-08-15（周日起始 cell 20）：载荷 date/坐标/状态旗标逐项断言
            int rSelCell = rcal.gridInfo()[0] + 15 - 1;   // 6+14=20
            int rSelX = 8 + (rSelCell % 7) * CELL_W, rSelY = HEADER_H + WEEK_H + 8 + (rSelCell / 7) * CELL_H;
            String selCall = "2026-08-15@" + rSelX + "," + rSelY + "|in=true,sel=true,today=false,hov=false";
            assert rendCalls.contains(selCall)
                    : "选中日载荷应为 " + selCall + ", got " + rendCalls.get(rSelCell);
            // 委托输出真实到达画布：选中格中心应被 renderer 洋红覆盖（组件不再自绘该格）
            int magentaPx = imgB.getRGB(rSelX + CELL_W / 2, rSelY + CELL_H / 2);
            assert ((magentaPx & 0xFFFFFF) == (java.awt.Color.MAGENTA.getRGB() & 0xFFFFFF))
                    : "renderer 输出应真实到达画布（整格洋红）, got " + Integer.toHexString(magentaPx);
            // 默认回退：setDayRenderer(null) 后逐像素回到默认三态绘制（默认路径像素零变化——回归钉）
            rcal.setDayRenderer(null);
            java.awt.image.BufferedImage imgC = new java.awt.image.BufferedImage(
                    rcal.getWidth(), rcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gc = imgC.createGraphics();
            try { rcal.paint(gc); } finally { gc.dispose(); }
            int rDiff = 0;
            for (int y = 0; y < imgC.getHeight(); y++)
                for (int x = 0; x < imgC.getWidth(); x++)
                    if (imgA.getRGB(x, y) != imgC.getRGB(x, y)) rDiff++;
            assert rDiff == 0 : "默认回退应与 renderer 设置前逐像素一致（默认路径像素零变化）, diff=" + rDiff;
            assert rendCalls.size() == 42 : "回退后 renderer 不应再受调";
            rcal.anim.stopAll();

            // ---- ④ DateMarkers：日期键标记圆点（随周起始换格跟随）+ 清除 ----
            AstCalendar kcal = new AstCalendar();
            kcal.year = 2026; kcal.month = 7;
            kcal.setSize(kcal.getPreferredSize());
            kcal.anim.setProgress("fade", 1f);
            java.util.Map<java.time.LocalDate, AstCalendar.Marker> km =
                    new java.util.LinkedHashMap<java.time.LocalDate, AstCalendar.Marker>();
            km.put(java.time.LocalDate.of(2026, 8, 20), new AstCalendar.Marker(java.awt.Color.RED));
            kcal.setDateMarkers(km);
            int kCell = kcal.gridInfo()[0] + 20 - 1;   // 周日起始：8/20 → cell 25
            int kDx = 8 + (kCell % 7) * CELL_W + CELL_W / 2, kDy = HEADER_H + WEEK_H + 8 + (kCell / 7) * CELL_H + CELL_H - 8;
            java.awt.image.BufferedImage imgD = new java.awt.image.BufferedImage(
                    kcal.getWidth(), kcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gd = imgD.createGraphics();
            try { kcal.paint(gd); } finally { gd.dispose(); }
            java.awt.Color dotPx = new java.awt.Color(imgD.getRGB(kDx, kDy));
            assert dotPx.getRed() >= 200 && dotPx.getGreen() <= 80 && dotPx.getBlue() <= 80
                    : "标记日期格底部应绘出标记圆点（红）, got " + dotPx;
            // 标记按 LocalDate 键跟随：切周一起始后 8/20 换格，圆点随日期移位
            kcal.setFirstDayOfWeek(Calendar.MONDAY);
            int kCell2 = kcal.gridInfo()[0] + 20 - 1;   // 周一起始：cell 24
            int kDx2 = 8 + (kCell2 % 7) * CELL_W + CELL_W / 2, kDy2 = HEADER_H + WEEK_H + 8 + (kCell2 / 7) * CELL_H + CELL_H - 8;
            java.awt.image.BufferedImage imgD2 = new java.awt.image.BufferedImage(
                    kcal.getWidth(), kcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gd2 = imgD2.createGraphics();
            try { kcal.paint(gd2); } finally { gd2.dispose(); }
            java.awt.Color dotPx2 = new java.awt.Color(imgD2.getRGB(kDx2, kDy2));
            assert dotPx2.getRed() >= 200 && dotPx2.getGreen() <= 80 && dotPx2.getBlue() <= 80
                    : "周起始切换后标记应随 LocalDate 键移位到新格, got " + dotPx2;
            java.awt.Color oldDot = new java.awt.Color(imgD2.getRGB(kDx, kDy));
            assert !(oldDot.getRed() >= 200 && oldDot.getGreen() <= 80 && oldDot.getBlue() <= 80)
                    : "旧格（周日起始位）不应再绘标记";
            kcal.setDateMarkers(null);
            java.awt.image.BufferedImage imgE = new java.awt.image.BufferedImage(
                    kcal.getWidth(), kcal.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ge = imgE.createGraphics();
            try { kcal.paint(ge); } finally { ge.dispose(); }
            java.awt.Color dotGone = new java.awt.Color(imgE.getRGB(kDx2, kDy2));
            assert !(dotGone.getRed() >= 200 && dotGone.getGreen() <= 80 && dotGone.getBlue() <= 80)
                    : "setDateMarkers(null) 应清除标记圆点, got " + dotGone;
            kcal.anim.stopAll();
        }

        System.out.println("AstCalendar self-check OK");
    }
    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        new AstCalendar().selfCheck();
    }
}
