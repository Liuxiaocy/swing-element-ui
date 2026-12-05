package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * TimePicker 时间选择器 — 点击触发框弹出三列（时/分/秒）可滚动选择面板。
 *
 * 用法：
 * <pre>{@code
 *   AstTimePicker tp = new AstTimePicker();
 *   tp.setTime(14, 30, 0);
 *   tp.addTimeChangeListener(hms -> System.out.println(hms[0]+":"+hms[1]+":"+hms[2]));  // 弱引用持有：匿名 lambda 需保持外部引用
 *   frame.add(tp);
 *
 *   // 关闭秒列（只选时:分）：
 *   AstTimePicker tp2 = new AstTimePicker(false);
 *
 *   // 可空语义（W12-T5）：构造恒有值（00:00:00，零破坏）→ clear() 显式进空态
 *   tp2.clear();
 *   tp2.isEmpty();                    // true：空态
 *   tp2.setPlaceholder("请选择时间");  // 空态触发框显示占位（默认 "--:--:--"/"--:--"）
 *
 *   // 区间模式（固定时间范围）：
 *   AstTimePicker rp = new AstTimePicker();
 *   rp.setRangeMode(true);
 *   rp.setTimeRange(9, 0, 0, 14, 30, 0);          // start 必须严格早于 end
 *   int[][] range = rp.getTimeRange();            // {{9,0,0},{14,30,0}}
 *   // 区间两面板选值广播（载荷区分起止侧）：
 *   rp.addTimeRangeChangeListener((side, hms) -> System.out.println(side + ":" + hms[0]));  // 弱引用持有：匿名 lambda 需保持外部引用
 * }</pre>
 *
 * 设计：
 *  - 触发框：自绘 AstInput 风格，显示 HH:mm:ss（关闭秒列显示 HH:mm），右侧时钟图标；
 *    区间模式显示 "HH:mm:ss ~ HH:mm:ss"（未选侧显示占位——默认 "--:--:--"/"--:--"，
 *    可经 {@link #setPlaceholder} 定制；DatePicker 区间未选侧先例）。
 *  - 弹出面板：AnimatedPopup BELOW，白底圆角。
 *    单值模式：三列（或两列）JList，每列 7 行可见，当前值高亮 PRIMARY，底部"确定"关闭。
 *    区间模式：左"起始" + 右"结束"两块时间面板并排；先选起始再选结束；
 *      双面板不自带确认栏，底部合并为全弹层唯一的单条操作栏（一个「确定」，缺陷 2② 修复）；
 *      结束面板按整时间戳严格比较级联置灰 ≤ 开始 的备选项（时/分/秒），且不可点选。
 *  - 键盘：上下箭头调整当前聚焦列的值。
 *  - 对比度：触发框文字 TEXT_MAIN on 白底；面板项文字 TEXT_MAIN，选中项白字 PRIMARY 底（按惯例跳过断言）；
 *    禁用项静音灰，WCAG 2.1 豁免 inactive 组件对比度，不做 AA 断言。
 *  - 表单值契约（W9）：{@code getFormValue()} 始终用机器格式——单值 "HH:mm[:ss]"（含秒构造含秒，
 *    同 displayText 单值格式化通道）、区间 "start~end"（ASCII 波浪号，未选侧省略——DatePicker 先例）；
 *    显示层的 " ~ " 分隔只用于绘制，不进表单值；{@code setFormValue(String)} 用
 *    DateTimeFormatter("HH:mm[:ss]") 解析回填，null/非法串按宽容口径复位初值（单值 00:00:00 /
 *    区间清空选择），不抛；空串例外进空态（W12-T5 可空语义——getFormValue() 返回 ""、
 *    isEmpty()==true、触发框显示占位）。
 *  - 可空语义（W12-T5 统一模式）：构造恒有值（单值 00:00:00，既有调用方 getValue 恒非空零破坏）
 *    → {@link #clear()} 显式进空态 → {@link #getFormValue()} 空态返回 "" → 触发框空态显示占位；
 *    单值模式以 hasValue 标志承载（setTime/弹层选值置 true，clear 置 false），区间模式沿用
 *    startSet/endSet 双标志（空态=两侧全未选）；{@link #getTime()} 恒非 null——空态返回构造初值
 *    00:00:00（判空以 {@link #isEmpty()} 为准）。
 */
public class AstTimePicker extends AstInteractiveComponent implements FormValueProvider, FormInvalidMarker {
    /** 当前选中的小时（0-23） */
    private int hour = 0, minute = 0, second = 0;
    /** W12-T5 可空语义：单值模式「已有选值」标志——构造恒有值 true（零破坏）；setTime/弹层选值置 true，
     *  {@link #clear()} 置 false（空态）。区间模式无此概念（空态=两侧全未选，沿用 startSet/endSet）。 */
    private boolean hasValue = true;
    /** 区间模式标志 */
    private boolean rangeMode = false;
    /** 区间模式：开始时间 */
    private int startHour = 0, startMinute = 0, startSecond = 0;
    /** 区间模式：结束时间 */
    private int endHour = 0, endMinute = 0, endSecond = 0;
    /** 区间模式：开始/结束时间是否已设置 */
    private boolean startSet = false, endSet = false;
    /** 各列最大值：时 24、分 60、秒 60 */
    private static final int[] HMS_MAX = { 24, 60, 60 };
    /** 是否显示秒列 */
    private final boolean showSeconds;
    /** W12-T5：空态占位文本（null = 默认 "--:--:--"/"--:--"，与区间未选侧既有文案同款——零 i18n 依赖）。 */
    private String placeholder;
    /** 时间变化监听器 */
    private Consumer<int[]> timeChangeListener;
    /** A5：时间变化多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<int[]>> timeChangeListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<int[]>>();
    /** W12-T5：区间选值多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.BiConsumer<RangeSide, int[]>> timeRangeChangeListeners =
            new org.swelement.core.WeakListenerList<java.util.function.BiConsumer<RangeSide, int[]>>();

    /**
     * W12-T5：区间选值侧别（区间监听载荷——javadoc 写死：{@link #addTimeRangeChangeListener}
     * 回调第一参为侧别、第二参为选中 {时,分,秒} 新数组；与单值路径
     * {@link #addTimeChangeListener} 的 {@code Consumer<int[]>} 口径不混用）。
     */
    public enum RangeSide {
        /** 起始侧面板选值 */
        START,
        /** 结束侧面板选值 */
        END
    }
    /** 弹出面板（AnimatedPopup） */
    private final AnimatedPopup popup;
    /** 弹层是否已懒注册到全局栈（首次 show 时）。 */
    private boolean popupRegistered;
    /** 弹出面板是否可见 */
    private boolean open;
    /** 大号尺寸档位常量。 */
    public static final int SIZE_LARGE = 0, /** 默认尺寸档位常量。 */ SIZE_DEFAULT = 1, /** 小号尺寸档位常量。 */ SIZE_SMALL = 2;
    /** 三档触发框高度（S-5 档位统一 + 评审中-5）：40/32/28，与 AstInput/AstSelect/AstDatePicker 同档等高。
     *  原固定 36px 游离于全库 40/32/28 档位体系之外，同表单并排差 4px。
     *  布局 T11 数组源迁移：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))，
     *  本类不再私有维护 {40,32,28} 字面量。 */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    /** 当前尺寸档位（默认 DEFAULT）。 */
    private int tier = SIZE_DEFAULT;
    /** W9 表单校验无效标志（setInvalid）：1px invalidInk 边框（DatePicker setInvalid 先例）。 */
    private boolean invalid = false;
    /** 图标尺寸 */
    private static final int ICON_SIZE = 16;

    /** 构造秒列开启的时间选择器。 */
    public AstTimePicker() { this(true); }

    /**
     * 构造时间选择器。
     *
     * @param showSeconds 是否显示秒列
     */
    public AstTimePicker(boolean showSeconds) {
        this.showSeconds = showSeconds;
        this.popup = new AnimatedPopup();
        this.popup.setDismissListener(new Runnable() { public void run() { open = false; }});
        // 懒注册（限制批修复）：同 AstPopover——构造期入静态栈钉住组件树
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
        setFont(theme().getFontSmall()); // S-9：触发框时间文字走主题字体（原 LAF 字体），small 档 14
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { anim.stop("hover"); anim.goTo("hover", 1f); }
            @Override public void mouseExited(MouseEvent e) { anim.stop("hover"); anim.goTo("hover", 0f); }
            @Override public void mousePressed(MouseEvent e) { toggle(); }
        });
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        updateAccessibleName();   // M3-14：构造期即确立 AccessibleName（默认 00:00:00）
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstButton 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，触发框语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：AccessibleName = 触发框当前显示值（{@link #displayText()} 同源；
     * W12-T5 空态=占位文本同源）。构造与全部选值写点（setTime / setTimeRange / setRangeMode /
     * clear / 弹层 onPick 即时写值）联动刷新。
     */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(displayText());
    }

    /**
     * 设置选中时间。写值通道解除空态（W12-T5：hasValue 置 true）。
     *
     * @param h 小时（0-23）
     * @param m 分钟（0-59）
     * @param s 秒（0-59）
     * @throws IllegalArgumentException 如果时间值超出合法范围
     */
    public void setTime(int h, int m, int s) {
        if (h < 0 || h > 23) throw new IllegalArgumentException("hour out of range: " + h);
        if (m < 0 || m > 59) throw new IllegalArgumentException("minute out of range: " + m);
        if (s < 0 || s > 59) throw new IllegalArgumentException("second out of range: " + s);
        this.hour = h; this.minute = m; this.second = s;
        this.hasValue = true;   // W12-T5：写值解除空态
        updateAccessibleName();   // M3-14：选值联动 AccessibleName
        repaint();
    }

    /**
     * 清除选中（W12-T5 可空语义）：显式进空态。单值模式置 hasValue=false 且模型复位构造初值
     * （{@link #getTime()} 仍返回 00:00:00 非 null——判空以 {@link #isEmpty()} 为准）；
     * 区间模式清空起止两侧选择（等价两侧全未选）。程序写值语义：不广播
     * {@link #addTimeChangeListener} / {@link #addTimeRangeChangeListener} 监听（与
     * setTime/setTimeRange 程序写值不广播口径一致）。
     */
    public void clear() {
        if (rangeMode) {
            startSet = false; endSet = false;
            startHour = 0; startMinute = 0; startSecond = 0;
            endHour = 0; endMinute = 0; endSecond = 0;
        } else {
            hour = 0; minute = 0; second = 0;
            hasValue = false;
        }
        updateAccessibleName();
        repaint();
    }

    /**
     * 判断是否处于空态（W12-T5 可空语义）。单值模式：构造后恒 false（构造恒有值零破坏）、
     * {@link #clear()} / {@code setFormValue("")} 后 true、再次写值（setTime / 弹层选值）后 false；
     * 区间模式：起止两侧全未选为 true（半选/全选为 false）。
     *
     * @return 空态返回 true
     */
    public boolean isEmpty() {
        return rangeMode ? (!startSet && !endSet) : !hasValue;
    }

    /**
     * 设置空态占位文本（W12-T5）：空态（含区间未选侧）触发框显示占位——textPlaceholder 墨
     * （提示文字豁免对比度断言，AstInput/AstCascader 同口径）；显示与触发框 AccessibleName
     * 同源（{@code displayText()} 单一来源）。
     *
     * @param s 占位文本，不能为 null；建议短文案（单值触发框宽固定 180，过长会被时钟图标裁切）
     * @throws IllegalArgumentException 如果 s 为 null
     */
    public void setPlaceholder(String s) {
        if (s == null) throw new IllegalArgumentException("placeholder must not be null");
        this.placeholder = s;
        updateAccessibleName();
        repaint();
    }

    /**
     * 获取生效占位文本（W12-T5 配对 getter）：显式 {@link #setPlaceholder} 值优先，
     * null 回落默认 "--:--:--"（含秒构造）/"--:--"（关秒构造）——与显示/a11y 同一来源。
     *
     * @return 当前生效占位文本
     */
    public String getPlaceholder() { return effectivePlaceholder(); }

    /** 生效占位文本单一来源（显示 + a11y 同源）：显式值优先，null 回落区间未选侧既有文案。 */
    private String effectivePlaceholder() {
        return placeholder != null ? placeholder : (showSeconds ? "--:--:--" : "--:--");
    }

    /**
     * W12-T5：注册区间选值监听（多播，注册序触发）。仅区间弹层两面板 onPick 路径回调，
     * 载荷第一参为侧别 {@link RangeSide}（START=起始面板 / END=结束面板）、第二参为选中
     * {时,分,秒} 新数组（每监听器独立负载）；{@code setTimeRange} 程序写值不广播，
     * 与单值路径 {@link #addTimeChangeListener}（{@code Consumer<int[]>}）口径不混用。
     * null 抛 IAE。弱引用持有：匿名 lambda 需保持外部引用。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addTimeRangeChangeListener(java.util.function.BiConsumer<RangeSide, int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        timeRangeChangeListeners.add(l);
    }

    /** W12-T5：注销区间选值监听。null/未注册无操作。 */
    public void removeTimeRangeChangeListener(java.util.function.BiConsumer<RangeSide, int[]> l) {
        timeRangeChangeListeners.remove(l);
    }

    /** W12-T5：区间选值广播单点收口（可变负载：每监听器独立 new int[]）。 */
    private void fireTimeRangeChange(RangeSide side, int h, int m, int s) {
        for (java.util.function.BiConsumer<RangeSide, int[]> l : timeRangeChangeListeners.snapshot())
            l.accept(side, new int[]{ h, m, s });
    }

    /**
     * 获取当前选中时间。
     *
     * @return 时/分/秒数组，区间模式下抛出 IllegalStateException
     * @throws IllegalStateException 如果处于区间模式
     */
    public int[] getTime() {
        if (rangeMode) throw new IllegalStateException("区间模式下请用 getTimeRange()");
        return new int[]{ hour, minute, second };
    }

    /**
     * 设置时间变化监听器。
     *
     * @param l 监听器，传入 int[] {小时, 分钟, 秒}
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addTimeChangeListener} /
     *     {@link #removeTimeChangeListener}。
     */
    @Deprecated
    public void setTimeChangeListener(Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.timeChangeListener = l;
    }

    /** A5：注册时间变化监听（多播，注册序触发；仅弹层选时路径回调，setTime 程序写值不广播——legacy 口径不变）。null 抛 IAE。 */
    public void addTimeChangeListener(java.util.function.Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        timeChangeListeners.add(l);
    }

    /** A5：注销时间变化监听。null/未注册无操作。 */
    public void removeTimeChangeListener(java.util.function.Consumer<int[]> l) { timeChangeListeners.remove(l); }

    // --- 区间模式 API ---

    /**
     * 开启/关闭区间模式。
     *
     * @param on true 开启区间模式
     */
    public void setRangeMode(boolean on) {
        this.rangeMode = on;
        if (on) { startSet = false; endSet = false; }
        // 首选宽随模式切换（单值 180 ↔ 区间文案宽），而本组件 preferred 是覆写 getter 型
        // ——变化不自动触发容器 revalidate，FlowLayout 仍按旧宽 180 布局，区间文字
        // （"HH:mm:ss ~ HH:mm:ss" 实测需 ~162px）右端压进时钟图标区（148px 起）。
        // 显式 revalidate 让容器按新 preferred 重排（用户反馈：区间模式秒位与图标重叠）
        updateAccessibleName();   // M3-14：单值/区间显示文案切换联动 AccessibleName
        revalidate();
        repaint();
    }

    /**
     * 判断是否处于区间模式。
     *
     * @return 区间模式返回 true，否则返回 false
     */
    public boolean isRangeMode() { return rangeMode; }

    /**
     * 设置区间模式的起止时间。
     *
     * @param sh 开始小时
     * @param sm 开始分钟
     * @param ss 开始秒
     * @param eh 结束小时
     * @param em 结束分钟
     * @param es 结束秒
     * @throws IllegalStateException 如果未开启区间模式
     * @throws IllegalArgumentException 如果结束时间不严格晚于开始时间
     */
    public void setTimeRange(int sh, int sm, int ss, int eh, int em, int es) {
        if (!rangeMode) throw new IllegalStateException("setTimeRange 需先 setRangeMode(true)");
        checkRange(sh, sm, ss); checkRange(eh, em, es);
        if (compare(eh, em, es, sh, sm, ss) <= 0)
            throw new IllegalArgumentException("结束时间必须严格晚于开始时间");
        startHour = sh; startMinute = sm; startSecond = ss; startSet = true;
        endHour = eh; endMinute = em; endSecond = es; endSet = true;
        updateAccessibleName();   // M3-14：区间选值联动 AccessibleName
        repaint();
    }

    /**
     * 获取区间模式的起止时间。
     *
     * @return 二维数组 {{startH, startM, startS}, {endH, endM, endS}}
     * @throws IllegalStateException 如果未开启区间模式
     */
    public int[][] getTimeRange() {
        if (!rangeMode) throw new IllegalStateException("getTimeRange 需先 setRangeMode(true)");
        return new int[][]{{ startHour, startMinute, startSecond }, { endHour, endMinute, endSecond }};
    }

    /** 校验时间值的合法性。 */
    private static void checkRange(int h, int m, int s) {
        if (h < 0 || h > 23 || m < 0 || m > 59 || s < 0 || s > 59)
            throw new IllegalArgumentException("time out of range: " + h + ":" + m + ":" + s);
    }

    // ==================== W9 表单集成（FormValueProvider / FormInvalidMarker） ====================

    /** 区间表单值分隔符（W9）：ASCII 波浪号保证机器可解析（DatePicker 先例）；显示层 " ~ " 仅绘制。 */
    private static final String RANGE_SEP_VALUE = "~";

    /** 表单值解析/回填格式（W9）：秒可选 "HH:mm[:ss]"。 */
    private static final java.time.format.DateTimeFormatter FORM_HMS =
            java.time.format.DateTimeFormatter.ofPattern("HH:mm[:ss]");

    /**
     * 获取表单值（W9 表单值契约）：机器格式——单值 "HH:mm[:ss]"（含秒构造含秒，
     * 与 {@code displayText()} 单值格式化同源）；区间 "start~end"（ASCII 波浪号，
     * 未选侧省略——""（全未选）/ "start~"（仅起始），DatePicker 先例）。
     * W12-T5 可空语义：空态返回 ""（单值 hasValue=false / 区间两侧全未选）。
     *
     * @return 机器格式时间串，空态为 ""
     */
    @Override public String getFormValue() {
        if (rangeMode) {
            if (!startSet) return "";
            if (!endSet) return fmtHMS(startHour, startMinute, startSecond) + RANGE_SEP_VALUE;
            return fmtHMS(startHour, startMinute, startSecond) + RANGE_SEP_VALUE
                    + fmtHMS(endHour, endMinute, endSecond);
        }
        if (!hasValue) return "";   // W12-T5：空态分支
        return fmtHMS(hour, minute, second);
    }

    /** 机器格式化一个时间（按构造是否含秒；与 displayText 单值通道同式）。 */
    private String fmtHMS(int h, int m, int s) {
        return showSeconds ? String.format("%02d:%02d:%02d", h, m, s) : String.format("%02d:%02d", h, m);
    }

    /**
     * 设置表单值（W9）：DateTimeFormatter 解析回填——单值 "HH:mm[:ss]"（秒缺省为 0）、
     * 区间 "start~end"（显示层 " ~ " 的两侧空白经 trim 吸收）。区间双侧走 {@link #setTimeRange}
     * 公开口（不变量收口：end≤start 其 IAE「结束严格晚于开始」落入下方 catch → 复位初值，
     * DatePicker 区间回填走 setDateRange 同式；仅起始侧 "start~" 无公开单侧口，直写与
     * DatePicker 半区间先例一致）。null/非法串按宽容口径复位初值（单值 00:00:00 /
     * 区间清空选择），不抛（reset 回填宽容口径——DatePicker 解析失败 clear() 先例）；
     * 空串例外进空态（W12-T5 可空语义新增分支——{@link #clear()}，DatePicker
     * {@code null/empty → clear()} 同族口径；区间模式空串行为不变：两侧全未选）。
     *
     * @param v 表单值字符串
     */
    @Override public void setFormValue(String v) {
        if (v == null) { resetToInitial(); return; }          // W9 口径不变：null 复位构造初值（非空）
        if (v.trim().isEmpty()) { clear(); return; }          // W12-T5 空串例外：显式进空态
        if (rangeMode) {
            String[] parts = v.trim().split("~");
            try {
                if (parts.length == 1) {
                    java.time.LocalTime t = java.time.LocalTime.parse(parts[0].trim(), FORM_HMS);
                    startHour = t.getHour(); startMinute = t.getMinute(); startSecond = t.getSecond();
                    startSet = true; endSet = false;
                    endHour = 0; endMinute = 0; endSecond = 0;
                    updateAccessibleName(); repaint();
                } else {
                    java.time.LocalTime s = java.time.LocalTime.parse(parts[0].trim(), FORM_HMS);
                    java.time.LocalTime e = java.time.LocalTime.parse(parts[1].trim(), FORM_HMS);
                    setTimeRange(s.getHour(), s.getMinute(), s.getSecond(),
                            e.getHour(), e.getMinute(), e.getSecond());   // W9 修复轮 1：公开口收口不变量
                }
            } catch (Exception parseFail) { resetToInitial(); }
            return;
        }
        try {
            java.time.LocalTime t = java.time.LocalTime.parse(v.trim(), FORM_HMS);
            setTime(t.getHour(), t.getMinute(), t.getSecond());
        } catch (Exception parseFail) { resetToInitial(); }
    }

    /** 表单回填宽容口径的「复位构造初值」（恒非空——W12-T5）：单值 00:00:00 且 hasValue=true、区间清空起止选择。 */
    private void resetToInitial() {
        if (rangeMode) {
            startSet = false; endSet = false;
            startHour = 0; startMinute = 0; startSecond = 0;
            endHour = 0; endMinute = 0; endSecond = 0;
        } else {
            hour = 0; minute = 0; second = 0;
            hasValue = true;   // W12-T5：复位构造初值=恒有值（与 clear() 空态区分）
        }
        updateAccessibleName();
        repaint();
    }

    /**
     * 设置校验无效状态（W9，DatePicker setInvalid 先例）：1px invalidInk 边框，false 移除。
     *
     * @param inv true 亮红框，false 恢复正常
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        setBorder(inv ? BorderFactory.createLineBorder(invalidInk(), 1) : null);
        repaint();
    }

    /** invalid 边框 ink（W9，DatePicker 同口径）：danger 派生到对 fillBlank ≥3.0:1
     *  （原生 danger 对白底 2.90:1 不达标，1.4.11）。 */
    private Color invalidInk() {
        return ElementTheme.ensureContrastMemo(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }


    /** 比较两个时间的先后（返回负数表示 h1<m1<s1 早于 h2<m2<s2）。 */
    private static int compare(int h1, int m1, int s1, int h2, int m2, int s2) {
        if (h1 != h2) return Integer.compare(h1, h2);
        if (m1 != m2) return Integer.compare(m1, m2);
        return Integer.compare(s1, s2);
    }

    /** 显示弹出选择面板。 */
    public void showPicker() {
        if (!isEnabled()) return;   // A2：禁用门——禁用下弹层不可开
        if (!popupRegistered) {
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        if (open) return;
        open = true;
        buildPanel();
        popup.show(this, AnimatedPopup.Direction.BELOW);
    }

    /** 隐藏弹出面板（带动画）。 */
    public void hidePicker() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /** 切换弹出面板的显示/隐藏。 */
    public void toggle() { if (!isEnabled()) return; if (open) hidePicker(); else showPicker(); }   // A2：禁用门
    /**
     * 判断弹出面板是否可见。
     *
     * @return 弹出面板可见返回 true，否则返回 false
     */
    public boolean isOpen() { return open; }

    // ==================== A2：禁用生效 ====================

    /** A2：外层自身即触发框（无级联子件）；禁用瞬间开着的弹层立即收起。
     *  值设置不受禁用影响（表单只读回填场景）。禁用视觉由 paintComponent 的禁用分支承担。 */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        repaint();   // 外层即触发件：禁用切换需重绘触发框（显式声明，不依赖 JComponent 变更重绘的实现细节）
        if (!enabled && open) hidePicker();
    }

    /**
     * 设置尺寸档位（AstDatePicker/AstInput 同款档位契约）。
     *
     * @param t 尺寸档位：{@link #SIZE_LARGE}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 如果档位不在 SIZE_LARGE~SIZE_SMALL 范围
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        setFont(t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall());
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

    /** 获取首选尺寸（高随档位 40/32/28）。 */
    @Override public Dimension getPreferredSize() {
        if (rangeMode) return new Dimension(Math.max(180, rangeTriggerWidth()), tierHeight(tier));
        return new Dimension(180, tierHeight(tier));
    }
    /** 获取最小尺寸（高随档位 40/32/28）。 */
    @Override public Dimension getMinimumSize() {
        if (rangeMode) return new Dimension(Math.max(140, rangeTriggerWidth()), tierHeight(tier));
        return new Dimension(140, tierHeight(tier));
    }

    /**
     * 区间触发框首选内容宽（缺陷 2① 修复）：左内边距 + 文字 + 间隙 + 图标 + 右内边距。
     * <p>首选宽此前固定 180（单值口径），区间文案 "HH:mm:ss ~ HH:mm:ss" 更宽，文字右端压进
     * 时钟图标区。文字宽取 max(当前文案, 最宽数字样本)——未选态 "--" 比数字窄，按当态
     * 文案测会欠预留、选满后再次压到图标；样本数字取当前字体 0-9 实测最宽者（2026-10-04
     * 修正：proportional 字体最宽数字不定，macOS 逻辑字体 '0' 宽于 '8'，全 8 样本欠
     * 7px；时/分/秒恒两位数字，最宽数字逐位填充兜住任意选定值）。</p>
     */
    private int rangeTriggerWidth() {
        FontMetrics fm = getFontMetrics(theme().getFontBase()); // 与 paintComponent 同字体
        // 样本数字取当前字体 0-9 实测最宽者（proportional 字体最宽数字不定——macOS 逻辑
        // 字体 '0' 宽于 '8'，全 8 样本欠 7px 致文字距时钟图标仅 1px；Windows 最宽仍 8，
        // 行为不变）。未选态 "--" 比数字窄，按当态文案测会欠预留，样本兜底口径保留。
        char widest = '8';
        int wmax = -1;
        for (char d = '0'; d <= '9'; d++) {
            int dw = fm.charWidth(d);
            if (dw > wmax) { wmax = dw; widest = d; }
        }
        String sample = (showSeconds ? "00:00:00 ~ 00:00:00" : "00:00 ~ 00:00").replace('0', widest);
        int textW = Math.max(fm.stringWidth(displayText()), fm.stringWidth(sample));
        return theme().getSpaceMd() + textW + theme().getSpaceSm() + ICON_SIZE + theme().getSpaceMd();
    }

    /**
     * 触发框显示文案（绘制与首选宽测量共用一源，避免两套口径漂移）。
     *
     * @return 单值 "HH:mm:ss"（关秒列 "HH:mm"），空态为占位（{@link #getPlaceholder()}——默认
     *         "--:--:--"/"--:--"）；区间 "start ~ end"，未选侧占位（同占位来源——DatePicker
     *         区间未选侧先例，默认值与历史 "--:--:--" 逐位一致）
     */
    private String displayText() {
        if (rangeMode) {
            String ph = effectivePlaceholder();   // W12-T5：未选侧占位单一来源（默认同历史文案）
            String sf = startSet
                ? (showSeconds ? String.format("%02d:%02d:%02d", startHour, startMinute, startSecond)
                               : String.format("%02d:%02d", startHour, startMinute))
                : ph;
            String ef = endSet
                ? (showSeconds ? String.format("%02d:%02d:%02d", endHour, endMinute, endSecond)
                               : String.format("%02d:%02d", endHour, endMinute))
                : ph;
            return sf + " ~ " + ef;
        }
        if (!hasValue) return effectivePlaceholder();   // W12-T5：空态显示占位
        return showSeconds
            ? String.format("%02d:%02d:%02d", hour, minute, second)
            : String.format("%02d:%02d", hour, minute);
    }
    /** 禁用优化绘制以确保动画过渡正确。 */
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /** 构建弹出面板内容：单值模式构建 TimePanel，区间模式构建 RangePanel。 */
    private void buildPanel() {
        Container cc = popup.getContent();
        cc.removeAll();
        if (rangeMode) {
            RangePanel rp = new RangePanel(showSeconds, this);
            cc.add(rp, BorderLayout.CENTER);
            // 弹层总尺寸 = 内容首选 + 2×shadowPad，由布局自动累加（AnimatedPopup 自带阴影外扩边框）。
            // 禁止 popup.setPreferredSize(内容首选)：AnimatedPopup.show 把该值当作含 2×8px
            // 阴影外扩的总 bounds，内容区被压缩 16px，FlowLayout 放不下最后一列/最后一块面板，
            // 会折行到不可见的第二行（秒列/分列丢失、区间结束面板丢失的根因）。
        } else {
            TimePanel tp = new TimePanel(showSeconds, hour, minute, second, new TimePanel.Callback() {
                /**
                 * 单值模式选值回调：写入当前时分秒、解除空态（W12-T5 hasValue=true）、
                 * 重绘并通知 timeChangeListener。
                 *
                 * @param h 选中的小时（0-23）
                 * @param m 选中的分钟（0-59）
                 * @param s 选中的秒（0-59）
                 */
                public void onPick(int h, int m, int s) {
                    hour = h; minute = m; second = s;
                    hasValue = true;   // W12-T5：弹层选值解除空态
                    updateAccessibleName();   // M3-14：弹层选值即时联动 AccessibleName
                    repaint();
                    if (timeChangeListener != null) timeChangeListener.accept(new int[]{ h, m, s });   // legacy 槽先（原体）
                    for (java.util.function.Consumer<int[]> l : timeChangeListeners.snapshot()) l.accept(new int[]{ h, m, s });   // A5 多播（可变负载：每监听器独立 new int[]）
                }
                /**
                 * 确认回调：关闭弹层（值已由 onPick 即时写入）。
                 */
                public void onConfirm() { hidePicker(); }
            });
            cc.add(tp, BorderLayout.CENTER);
        }
    }

    /** hover 描边 ink：primary 派生到对 fillBlank ≥3.0:1（Wave3 ⑥；AstInput.focusInk 同款，
     *  原生 primary #409EFF 对白底 2.78:1 不达 1.4.11，hover 末态不能以原生色收尾）。 */
    private Color hoverInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /** 自绘触发框：白底 + 边框 + 时间文字 + 时钟图标。 */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float hover = anim.getProgress("hover");
        int w = getWidth(), h = getHeight();
        // A2 禁用视觉（spec §12「触发框灰」；Cascader TriggerField 同口径、零新增配色）：
        // fillBase 底 + borderLight 边框（无 hover）+ textRegular 文字；启用态逐位不变
        boolean en = isEnabled();
        // 触发框：fillBlank 底 + controlBorder 边框（Wave3 ⑥ N1 派生墨 ≥3:1；hover 插值
        // 到 primary 派生 ink——原生 primary 对白底 2.78:1，hover 末态同样须达 1.4.11）
        Color borderC = !en ? theme().getBorderLight()
            : hover > 0.01f
            ? lerp(theme().getControlBorder(), hoverInk(), hover)
            : theme().getControlBorder();
        // S-6 圆角语义统一：控件档 arc=直径语义——radiusBase*2（半径 4px，与输入家族一致）
        int arc = theme().getRadiusBase() * 2;
        RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, w-1.5f, h-1.5f, arc, arc);
        g2.setColor(en ? theme().getFillBlank() : theme().getFillBase());
        g2.fill(rect);
        g2.setColor(borderC);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(rect);
        // 时间文字（displayText：与首选宽测量同源——修 2① 后两处不再各算一套）
        String text = displayText();
        if (en) {
            if (isEmpty()) {
                // W12-T5：空态占位 textPlaceholder 墨（提示文字豁免对比度断言，AstInput/AstCascader 同口径）
                g2.setColor(theme().getTextPlaceholder());
            } else {
                g2.setColor(theme().getTextPrimary());
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTimePicker field text");
            }
        } else {
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), theme().getFillBase(), "AstTimePicker 禁用态文字");
        }
        g2.setFont(theme().getFontBase());
        // metrics 与首选宽测量（rangeTriggerWidth）同源取组件口径，且绘制关闭
        // fractional metrics：glyph advance 由 Graphics 的 FRC 决定，createGraphics
        // 的桌面文字提示在 macOS（PingFang）下使 advance 比组件 integer metrics 宽
        // ~8%（19 字符实测差 12px），两套口径漂移把文字画进图标预留区（用户反馈：
        // 区间模式秒位与图标重叠/贴边）。OFF 仅取整 advance，文字 AA 不受影响。
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        int baseY = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, theme().getSpaceMd(), baseY); // S1：触发框文字左缘 12→16（md token）
        // 时钟图标（右侧）
        int ix = w - ICON_SIZE - theme().getSpaceMd(), iy = (h - ICON_SIZE) / 2; // S1：右缘 10→16（md token）
        drawClockIcon(g2, ix, iy, ICON_SIZE, theme().getTextRegular());   // A2：启用/禁用同为 textRegular
        g2.dispose();
    }

    /**
     * 时间选择器不是切换型控件：selected 状态对它无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     *
     * @return false
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 绘制时钟图标。
     *
     * @param g2  图形上下文
     * @param x   X 坐标
     * @param y   Y 坐标
     * @param s   图标尺寸
     * @param c   图标颜色
     */
    private static void drawClockIcon(Graphics2D g2, int x, int y, int s, Color c) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // 外圈圆
        g.drawOval(x, y, s, s);
        // 时针、分针
        int cx = x + s/2, cy = y + s/2;
        g.drawLine(cx, cy, cx, cy - s/4);
        g.drawLine(cx, cy, cx + s/3, cy);
        g.dispose();
    }

    // --- 弹出面板：三列可滚动列表 ---

    /** 时间选择弹出面板：包含三列（时/分/秒）JList + 底部确定按钮。 */
    static final class TimePanel extends AstContainerComponent {
        /** 选择回调接口 */
        interface Callback { void onPick(int h, int m, int s); void onConfirm(); }
        /** 是否显示秒列 */
        private final boolean showSeconds;
        /** 当前选中的时 */
        private int hour, minute, second;
        /** 回调对象 */
        private final Callback cb;
        /** 每行高度 */
        private static final int ROW_H = 28;
        /** 可见行数 */
        private static final int VISIBLE_ROWS = 7;
        /** 每列宽度 */
        private static final int COL_W = 56;
        /** 是否为区间模式的结束面板 */
        private final boolean endMode;
        /** 禁用遮罩矩阵 [列][值]；非结束面板为 null */
        private final boolean[][] disabled; // [col][value]；非结束面板为 null
        /** 当前选中的时 */
        private int curH, curM, curS;
        /** 各列的 JList 实例 */
        private final JList<String>[] lists = new JList[3];
        /** 是否抑制 selection 事件（回退选中时触发） */
        private boolean suppress = false;
        /** 区间模式下，获取开始时间的 supplier */
        private java.util.function.Supplier<int[]> startSupplier;

        /**
         * 构造单值模式的时间选择面板。
         *
         * @param showSeconds 是否显示秒列
         * @param h           初始小时
         * @param m           初始分钟
         * @param s           初始秒
         * @param cb          回调
         */
        TimePanel(boolean showSeconds, int h, int m, int s, Callback cb) {
            this(showSeconds, h, m, s, cb, false, null, true);
        }

        /**
         * 构造时间选择面板（支持区间模式结束面板）。
         *
         * @param showSeconds   是否显示秒列
         * @param h             初始小时
         * @param m             初始分钟
         * @param s             初始秒
         * @param cb            回调
         * @param endMode       是否为区间模式结束面板
         * @param startSupplier 开始时间 supplier（区间模式使用）
         */
        TimePanel(boolean showSeconds, int h, int m, int s, Callback cb, boolean endMode, java.util.function.Supplier<int[]> startSupplier) {
            this(showSeconds, h, m, s, cb, endMode, startSupplier, true);
        }

        /**
         * 构造时间选择面板（完整参数）。
         *
         * @param showSeconds   是否显示秒列
         * @param h             初始小时
         * @param m             初始分钟
         * @param s             初始秒
         * @param cb            回调
         * @param endMode       是否为区间模式结束面板
         * @param startSupplier 开始时间 supplier（区间模式使用）
         * @param ownFooter     是否自带底部确认栏。单值面板 true；区间双面板 false——
         *                      两块面板各带一个确认按钮会出现两个「确定」（用户实测缺陷 2②），
         *                      由 RangePanel 合并出全弹层唯一的单条操作栏。
         */
        TimePanel(boolean showSeconds, int h, int m, int s, Callback cb, boolean endMode,
                  java.util.function.Supplier<int[]> startSupplier, boolean ownFooter) {
            this.showSeconds = showSeconds;
            this.hour = h; this.minute = m; this.second = s;
            this.curH = h; this.curM = m; this.curS = s;
            this.cb = cb;
            this.endMode = endMode;
            this.startSupplier = startSupplier;
            this.disabled = endMode ? new boolean[3][60] : null;
            if (endMode) recomputeDisabled();
            setFont(theme().getFontSmall()); // S-9：时间列表行文字走主题字体（原 LAF 字体），small 档 14
            setLayout(new BorderLayout());
            add(buildColumns(), BorderLayout.CENTER);
            // 底部"确定"按钮（单值面板自用；区间双面板共用 RangePanel 的合并操作栏）
            if (ownFooter) add(buildConfirmFooter(cb), BorderLayout.SOUTH);
        }

        /**
         * 底部确认操作栏（右对齐「确定」）。
         * 单值面板自用；区间双面板经 RangePanel 共用一处——保证任一弹层内确认按钮恰好 1 个。
         *
         * @param cb 确认回调（onConfirm 被触发）
         * @return 操作栏组件
         */
        static JComponent buildConfirmFooter(final Callback cb) {
            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
            footer.setOpaque(false);
            AstButton confirm = new AstButton(AstMessages.get("messagebox.button.ok"), AstButton.Type.PRIMARY, false); // i18n 批 2 复用批 1 键
            confirm.setPreferredSize(new Dimension(64, 30));
            confirm.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { cb.onConfirm(); }});
            footer.add(confirm);
            return footer;
        }

        /**
         * 重新计算禁用遮罩：根据开始时间和当前已选值级联禁用结束面板的备选项。
         */
        void recomputeDisabled() {
            if (!endMode || startSupplier == null) return;
            int[] start = startSupplier.get();
            boolean sameH = (curH == start[0]);
            boolean sameHM = sameH && (curM == start[1]);
            for (int hh = 0; hh < HMS_MAX[0]; hh++) disabled[0][hh] = le(hh, curM, curS, start);
            for (int mm = 0; mm < HMS_MAX[1]; mm++) disabled[1][mm] = sameH && le(start[0], mm, curS, start);
            for (int ss = 0; ss < HMS_MAX[2]; ss++) disabled[2][ss] = sameHM && (ss <= start[2]);
            repaint();
        }

        // (h,m,s) <= start ?
        /** 判断时间 (h,m,s) 是否早于或等于 start。 */
        private static boolean le(int h, int m, int s, int[] start) {
            if (h < start[0]) return true;
            if (h > start[0]) return false;
            if (m < start[1]) return true;
            if (m > start[1]) return false;
            return s <= start[2];
        }

        /** 构建三列（或两列）JList 面板。 */
        private JComponent buildColumns() {
            JPanel cols = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 8));
            cols.setOpaque(false);
            // 2026-11-30 间距审计：列区原距弹层左右仅 4/5px 贴边——补 md(16) 内衬（对齐
            // DatePicker gridPad 口径）
            cols.setBorder(new javax.swing.border.EmptyBorder(0, theme().getSpaceMd(),
                    0, theme().getSpaceMd()));
            int cols2 = showSeconds ? 3 : 2;
            for (int c = 0; c < cols2; c++) {
                final int col = c;
                String lab = (col == 0) ? AstMessages.get("timepicker.hour") // i18n 批 2 key 化（en 下 Hour/Minute/Second）
                        : (col == 1) ? AstMessages.get("timepicker.minute")
                        : AstMessages.get("timepicker.second");
                int max = (col == 0) ? 24 : 60;
                int cur = (col == 0) ? hour : (col == 1) ? minute : second;
                cols.add(makeColumn(col, max, cur, lab, new ColumnCb() {
                    /**
                     * 列选择回调：把选定值应用到对应列（时/分/秒域）。
                     *
                     * @param v 选定的列值（时 0-23，分/秒 0-59）
                     */
                    public void onSel(int v) { applySelection(col, v); }
                }));
            }
            return cols;
        }

        /** 列选择回调接口。 */
        private interface ColumnCb { void onSel(int v); }

        /**
         * 构建单列 JList 组件（含列标题）。
         *
         * @param col       列索引（0=时, 1=分, 2=秒）
         * @param max       最大值（时=24, 分/秒=60）
         * @param current   当前选中值
         * @param label     列标题
         * @param cb        选择回调
         * @return 包含列标题和 JList 的面板
         */
        private JComponent makeColumn(final int col, int max, int current, String label, final ColumnCb cb) {
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.setOpaque(false);
            JLabel lbl = new JLabel(label, JLabel.CENTER);
            lbl.setFont(theme().getFontSmall());
            lbl.setForeground(theme().getTextRegular());
            lbl.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
            wrap.add(lbl, BorderLayout.NORTH);
            // 列表：ListModel + JList
            final DefaultListModel<String> model = new DefaultListModel<String>();
            for (int i = 0; i < max; i++) model.addElement(String.format("%02d", i));
            final JList<String> list = new JList<String>(model) {
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
            };
            lists[col] = list;
            list.setFont(theme().getFontSmall());
            list.setSelectionBackground(selectionBg()); // 主色加深变体：白字 ≥4.5:1
            list.setSelectionForeground(Color.WHITE);
            list.setForeground(theme().getTextPrimary());
            // 行底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
            list.setBackground(theme().getFillBlank());
            list.setFixedCellHeight(ROW_H);
            list.setVisibleRowCount(VISIBLE_ROWS);
            list.setSelectedIndex(current);
            list.setCellRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int index, boolean isSel, boolean cellHasFocus) {
                    Component c = super.getListCellRendererComponent(l, v, index, isSel, cellHasFocus);
                    if (endMode && disabled[col][index]) {
                        // 禁用项：token 派生静音灰（S-1：light 历史值 #BFBFBF，dark fadeUntilContrast 派生）
                        c.setForeground(TimePanel.disabledItemInk());
                        c.setEnabled(false);
                    } else {
                        c.setForeground(isSel ? Color.WHITE : theme().getTextPrimary());
                    }
                    return c;
                }
            });
            list.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
                /**
                 * 列 JList 选择变化：调整期与 suppress 守卫跳过，稳定选中即回调列选择。
                 *
                 * @param e 选择事件
                 */
                public void valueChanged(javax.swing.event.ListSelectionEvent e) {
                    if (e.getValueIsAdjusting() || suppress) return;
                    int idx = list.getSelectedIndex();
                    if (idx >= 0) cb.onSel(idx);
                }
            });
            JScrollPane sp = new JScrollPane(list);
            sp.setPreferredSize(new Dimension(COL_W, VISIBLE_ROWS * ROW_H));
            sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
            sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(null);
            sp.getViewport().setBackground(theme().getFillBlank());
            // 确保选中项可见
            int cell = current;
            if (cell >= 0) {
                int top = Math.max(0, cell - VISIBLE_ROWS/2);
                list.ensureIndexIsVisible(top);
                list.ensureIndexIsVisible(cell);
            }
            wrap.add(sp, BorderLayout.CENTER);
            return wrap;
        }

        /** 应用列选择：更新选中值，结束模式下列联重算禁用遮罩。 */
        private void applySelection(int col, int v) {
            if (endMode && disabled[col][v]) { revert(col); return; }
            if (col == 0) { hour = v; curH = v; }
            else if (col == 1) { minute = v; curM = v; }
            else { second = v; curS = v; }
            if (endMode) recomputeDisabled();
            cb.onPick(hour, minute, second);
        }

        /** 回退选中：将列恢复到最后的有效值。 */
        private void revert(int col) {
            int idx = (col == 0) ? curH : (col == 1) ? curM : curS;
            JList<String> l = lists[col];
            if (l != null) { suppress = true; l.setSelectedIndex(Math.max(0, idx)); suppress = false; }
        }

        /** 自检驱动：模拟点击某列某值；禁用项会被拦截（cur 不变）。 */
        void selectColumn(int col, int v) { applySelection(col, v); }
        /** 获取当前选中的时。 */
        int getSelectedHour() { return curH; }
        /** 获取当前选中的分。 */
        int getSelectedMinute() { return curM; }
        /** 获取当前选中的秒。 */
        int getSelectedSecond() { return curS; }

        /** 首选尺寸不手工指定：由 BorderLayout（列区 FlowLayout + 底部按钮）自动累加。
         *  旧手算值（3×(COL_W+4)+12 宽、274 高）小于布局实际需求（FlowLayout 自身 hgap/vgap 余量），
         *  曾与阴影外扩压缩叠加导致最后一列折行丢失。 */

        // ==================== 颜色派生（静态：TimePanel 为 static 类，自检跨类用同一公式断言）====================

        /**
         * 列表选区底色：主色沿"远离白字"方向加深到白字 ≥ 4.5:1（AstCascader/AstPagination 同式）。
         * <p>原实现 selectionBackground 直接用主色，选中行白字 2.78:1（light/dark），
         * 全不达 AA（列表选中行非按钮实心）。</p>
         */
        static Color selectionBg() {
            // 2026-11-28 提亮裁定：选中行底 = primary 原色（白字走实心填充白字豁免）
            return org.swelement.core.theme.ThemeManager.getCurrent().getPrimary();
        }

        /**
         * 禁用项文字墨（S-1 token 化）：light 主题保留历史值 #BFBFBF（零变化硬约束——
         * 无与之逐位相等的达标 token，fadeUntilContrast 直替会使 light 变深）；dark 派生
         * {@code fadeUntilContrast(textRegular, fillBlank, 4.5)} —— 原硬编码浅灰在深底
         * （#141414）上仅 ~1.9:1 不可辨，派生后保留禁用淡出语义且 ≥4.5:1。
         */
        static Color disabledItemInk() {
            org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
            if (!t.isDark()) return new Color(0xBFBFBF);
            return ElementTheme.fadeUntilContrast(t.getTextRegular(), t.getFillBlank(), 4.5f);
        }

        /** TimePanel 无需自检。 */
        @Override protected void selfCheck() { }
    }

    // --- 区间弹层：起始 + 结束 两块时间面板并排 ---

    /** 区间模式的弹出面板：起始 + 结束 两块时间面板并排。 */
    final class RangePanel extends AstContainerComponent {
        /** 起始时间选择面板 */
        private final TimePanel startPanel, endPanel;
        /**
         * 构造区间模式弹出面板。
         *
         * @param showSeconds 是否显示秒列
         * @param picker      父级 AstTimePicker 实例
         */
        RangePanel(boolean showSeconds, final AstTimePicker picker) {
            setLayout(new BorderLayout());
            setOpaque(false);
            // 双时间面板并排区（沿用原 FlowLayout 间距语义：md 横向 / sm 纵向）
            JPanel pair = new JPanel(new FlowLayout(FlowLayout.CENTER, theme().getSpaceMd(), theme().getSpaceSm()));
            pair.setOpaque(false);
            // 两块面板都不自带确认栏（ownFooter=false）——各带一个会出现两个「确定」（缺陷 2②）
            startPanel = new TimePanel(showSeconds, picker.startHour, picker.startMinute, picker.startSecond,
                new TimePanel.Callback() {
                    /**
                     * 区间起始面板选值回调：写入开始时分秒、标记 startSet、重绘并重算结束面板置灰；
                     * W12-T5 补触发框 AccessibleName 联动（此前区间面板路径漏刷——最小修复申报）
                     * 与区间选值广播（{@link RangeSide}#START 侧载荷）。
                     *
                     * @param h 选中的小时
                     * @param m 选中的分钟
                     * @param s 选中的秒
                     */
                    public void onPick(int h, int m, int s) {
                        picker.startHour = h; picker.startMinute = m; picker.startSecond = s; picker.startSet = true;
                        picker.updateAccessibleName();   // W12-T5：区间面板选值联动触发框 AccessibleName
                        picker.repaint(); endPanel.recomputeDisabled();
                        picker.fireTimeRangeChange(RangeSide.START, h, m, s);   // W12-T5：两面板广播
                    }
                    /**
                     * 区间起始面板确认回调：关闭弹层。
                     */
                    public void onConfirm() { picker.hidePicker(); }
                }, false, null, false);
            endPanel = new TimePanel(showSeconds, picker.endHour, picker.endMinute, picker.endSecond,
                new TimePanel.Callback() {
                    /**
                     * 区间结束面板选值回调：写入结束时分秒、标记 endSet、重绘；W12-T5 补触发框
                     * AccessibleName 联动（同起始侧最小修复申报）与区间选值广播
                     * （{@link RangeSide}#END 侧载荷）。
                     *
                     * @param h 选中的小时
                     * @param m 选中的分钟
                     * @param s 选中的秒
                     */
                    public void onPick(int h, int m, int s) {
                        picker.endHour = h; picker.endMinute = m; picker.endSecond = s; picker.endSet = true;
                        picker.updateAccessibleName();   // W12-T5：区间面板选值联动触发框 AccessibleName
                        picker.repaint();
                        picker.fireTimeRangeChange(RangeSide.END, h, m, s);   // W12-T5：两面板广播
                    }
                    /**
                     * 区间结束面板确认回调：关闭弹层。
                     */
                    public void onConfirm() { picker.hidePicker(); }
                }, true, new java.util.function.Supplier<int[]>() {
                    /**
                     * 开始时间供给器：供结束面板级联置灰比较（返回当前 start 时分秒）。
                     *
                     * @return 开始时间数组 [时, 分, 秒]
                     */
                    public int[] get() { return new int[]{ picker.startHour, picker.startMinute, picker.startSecond }; }
                }, false);
            pair.add(startPanel);
            pair.add(endPanel);
            add(pair, BorderLayout.CENTER);
            // 合并底部单条操作栏：整个区间弹层只有一个「确定」（确认语义不变：关闭弹层）
            add(TimePanel.buildConfirmFooter(new TimePanel.Callback() {
                /**
                 * 自检空回调（结构/像素探针，不消费选值）。
                 */
                public void onPick(int h, int m, int s) { }
                /**
                 * 区间底部合并操作栏确认回调：关闭弹层（onPick 空实现——footer 只承担确认）。
                 */
                public void onConfirm() { picker.hidePicker(); }
            }), BorderLayout.SOUTH);
        }
        /** 首选尺寸不手工指定：由 FlowLayout（起始 + 结束两块面板并排）自动累加，
         *  避免手算值小于布局需求导致结束面板折行到不可见的第二行。 */

        /** RangePanel 无需自检。 */
        @Override protected void selfCheck() { }
    }

    // --- Self-check ---

    /**
     * 递归统计容器子树内文案为「确定」的 AstButton 个数（确认按钮收敛断言：单值/区间弹层都应恰好 1 个）。
     *
     * @param root 子树根容器
     * @return 确认文案按钮数
     */
    private static int countConfirmButtons(Container root) {
        int n = 0;
        String ok = AstMessages.get("messagebox.button.ok");
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(root);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof AstButton && ok.equals(((AstButton) ch).getText())) n++;
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return n;
    }

    /**
     * 自检：验证参数合法性校验、get/set 往返、弹出面板挂载与结构、
     * 区间模式、禁用项拦截、离屏绘制与对比度断言等。
     */

    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstTimePicker().setTime(24, 0, 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "hour>23 must throw"; threw = false;
        try { new AstTimePicker().setTime(-1, 0, 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "hour<0 must throw"; threw = false;
        try { new AstTimePicker().setTime(0, 60, 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "minute>59 must throw"; threw = false;
        try { new AstTimePicker().setTime(0, 0, 60); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "second>59 must throw"; threw = false;
        try { new AstTimePicker().setTimeChangeListener(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null listener must throw";

        AstTimePicker tp = this;
        tp.setTime(9, 5, 30);
        int[] t = tp.getTime();
        assert t[0] == 9 && t[1] == 5 && t[2] == 30 : "getTime roundtrip";
        assert !tp.isRangeMode() : "默认应为非区间模式"; // demo 迁移：组件原未断默认档
        // M3-14 无障碍基础：AccessibleName 非空 + 选值联动（构造默认 00:00:00 → 选值 09:05:30）
        assert "00:00:00".equals(new AstTimePicker().getAccessibleContext().getAccessibleName())
                : "TimePicker 构造期 accessibleName 应为 00:00:00, got " + new AstTimePicker().getAccessibleContext().getAccessibleName();
        assert "09:05:30".equals(tp.getAccessibleContext().getAccessibleName())
                : "TimePicker 选值后 accessibleName 应联动为 09:05:30, got " + tp.getAccessibleContext().getAccessibleName();

        final int[] fired = {0};
        final int[] firedHour = {-1}; // demo 迁移：监听器应携带选中小时值（净覆盖保全）
        final AstTimePicker tp2 = new AstTimePicker();
        tp2.setTime(14, 30, 0);
        tp2.setTimeChangeListener(new java.util.function.Consumer<int[]>() {
            /**
             * 自检监听器探针：计数并记录最近一次回调携带的小时值。
             *
             * @param hms 回调时间 [时, 分, 秒]
             */
            public void accept(int[] hms) { fired[0]++; firedHour[0] = hms[0]; }
        });

        final Throwable[] err = {null};
        final JFrame[] holder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstTimePicker SC"); holder[0] = jf; jf.setSize(800, 600); jf.setVisible(true);
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(tp2); jf.validate(); // 不 pack：保留 800×600，弹层须能在窗口内承载
                    tp2.showPicker();
                    assert tp2.isOpen() : "showPicker 后 open=true";
                    try { Thread.sleep(60); } catch (Throwable ignore) {}
                    JLayeredPane lp = jf.getLayeredPane();
                    AnimatedPopup found = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        Component c = lp.getComponent(i);
                        if (c instanceof AnimatedPopup) { found = (AnimatedPopup) c; break; }
                    }
                    assert found != null : "popup 已挂载";
                    assert found != null;
                    // 查找 TimePanel 内的 JList（时列），改选 8
                    boolean listFound = false;
                    JList<?> hourList = null;
                    java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(found);
                    while (!q.isEmpty() && !listFound) {
                        Container cur = q.poll();
                        for (int i = 0; i < cur.getComponentCount(); i++) {
                            Component ch = cur.getComponent(i);
                            if (ch instanceof JList) {
                                listFound = true;
                                // 时列模型 24 项（分/秒列 60 项），据此定位（demo 迁移）
                                if (((JList<?>) ch).getModel() != null
                                        && ((JList<?>) ch).getModel().getSize() == 24
                                        && hourList == null) {
                                    hourList = (JList<?>) ch;
                                }
                            }
                            if (ch instanceof Container) q.add((Container) ch);
                        }
                    }
                    assert listFound : "面板内含 JList";
                    // 时列选中应回调监听（demo 迁移：组件注册 fired 但从未断言）
                    assert hourList != null : "应找到时列（模型 24 项）";
                    hourList.setSelectedIndex(15);
                    assert fired[0] == 1 : "选中时列应回调监听, fired=" + fired[0];
                    assert firedHour[0] == 15 : "监听器应携带选中小时值 15, got " + firedHour[0]; // demo 迁移（净覆盖保全）
                    // 回归断言（阴影外扩压缩）：3 列（时/分/秒）滚动区必须同排且完整落在
                    // 弹层内容区（阴影 pad 内侧）——修复前最后一列（秒）折行到不可见第二行
                    int pad = AnimatedPopup.shadowPad();
                    java.util.List<JScrollPane> cols = new java.util.ArrayList<JScrollPane>();
                    java.util.Queue<Container> qc = new java.util.LinkedList<Container>(); qc.add(found);
                    while (!qc.isEmpty()) {
                        Container cur = qc.poll();
                        for (int i = 0; i < cur.getComponentCount(); i++) {
                            Component ch = cur.getComponent(i);
                            if (ch instanceof JScrollPane) cols.add((JScrollPane) ch);
                            if (ch instanceof Container) qc.add((Container) ch);
                        }
                    }
                    assert cols.size() == 3 : "基本模式（含秒列）应有 3 个滚动列，实际=" + cols.size();
                    int rowY = -1;
                    for (JScrollPane spc : cols) {
                        Rectangle rb = javax.swing.SwingUtilities.convertRectangle(spc.getParent(), spc.getBounds(), found);
                        assert rb.x >= pad && rb.x + rb.width <= found.getWidth() - pad
                                : "列必须完整落在内容区: x=" + rb.x + " w=" + rb.width + " popupW=" + found.getWidth();
                        assert rb.y >= pad && rb.y + rb.height <= found.getHeight() - pad
                                : "列必须完整落在内容区(纵向): y=" + rb.y + " h=" + rb.height + " popupH=" + found.getHeight();
                        if (rowY < 0) rowY = rb.y; else assert rb.y == rowY : "三列必须同一排（不得折行）";
                    }
                    // 确认按钮收敛：单值弹层「确定」按钮恰好 1 个（回归守卫）
                    assert countConfirmButtons(found) == 1
                            : "单值弹层确认按钮应恰好 1 个，实际=" + countConfirmButtons(found);
                    tp2.hidePicker();
                    try { Thread.sleep(50); } catch (Throwable ignore) {}
                    assert !tp2.isOpen() : "hidePicker 后 open=false";
                    // toggle 测试
                    tp2.toggle();
                    assert tp2.isOpen();
                    tp2.toggle();
                    assert !tp2.isOpen();
                    // 不在此 dispose，交给 finally 兜底
                } catch (Throwable ex) { err[0] = ex; }
            }});
        } catch (Throwable ex2) { err[0] = ex2; }
        finally {
            // 断言失败也必须 dispose，否则 JVM 因残留非 daemon 的 AWT 线程挂死（掩盖真实错误）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder[0] != null) { holder[0].dispose(); holder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // 评审中-5 回归：档位高 40/32/28 与全库控件档位等高、单调、非法档抛异常
        AstTimePicker tpSz = new AstTimePicker();
        int tpHDef = tpSz.getPreferredSize().height;
        tpSz.setSize(AstTimePicker.SIZE_LARGE);
        int tpHL = tpSz.getPreferredSize().height;
        tpSz.setSize(AstTimePicker.SIZE_SMALL);
        int tpHS = tpSz.getPreferredSize().height;
        assert tpHL == 40 && tpHDef == 32 && tpHS == 28
                : "TimePicker 档位高应 40/32/28, got " + tpHL + "/" + tpHDef + "/" + tpHS;
        // 触发框首选宽 180（demo 迁移：组件原只断档位高）
        assert tpSz.getPreferredSize().width == 180
                : "TimePicker 首选宽应 180, got " + tpSz.getPreferredSize().width;
        boolean tpTierThrew = false;
        try { tpSz.setSize(3); } catch (IllegalArgumentException e) { tpTierThrew = true; }
        assert tpTierThrew : "TimePicker invalid tier throws";
        tpSz.setSize(AstTimePicker.SIZE_DEFAULT);

        // 最小高度不压缩（缺陷修复回归）：min.height == pref.height（档位高）
        AstTimePicker tpMin = new AstTimePicker();
        assert tpMin.getMinimumSize().height == tpMin.getPreferredSize().height
                : "TimePicker 最小高应等于首选高(不压缩), got " + tpMin.getMinimumSize()
                  + " vs " + tpMin.getPreferredSize();
        // 离屏绘制触发框校验对比度
        AstTimePicker tpv = new AstTimePicker();
        tpv.setTime(8, 8, 8);
        int tpvH = tpv.getPreferredSize().height;
        tpv.setSize(180, tpvH);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(180, tpvH, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { tpv.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(12, 10); int a = (px >>> 24) & 0xFF;
        assert a > 120 : "trigger field painted alpha=" + a;
        // 离屏绘制 TimePanel 校验布局（含三列 JList + 确定按钮）
        TimePanel panel = new TimePanel(true, 14, 30, 0, new TimePanel.Callback() {
            /**
             * 自检空回调（结构/像素探针，不消费选值）。
             */
            public void onPick(int h, int m, int s) {}
            /**
             * 自检空回调（离屏结构探针）。
             */
            public void onConfirm() {}
        });
        // 结构校验：递归查找应至少含 3 个 JList（时/分/秒）和 1 个 Button（确定）
        int listCount = 0, btnCount = 0;
        java.util.Queue<Container> q2 = new java.util.LinkedList<Container>(); q2.add(panel);
        while (!q2.isEmpty()) {
            Container cur = q2.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof JList) listCount++;
                if (ch instanceof AstButton) btnCount++;
                if (ch instanceof Container) q2.add((Container) ch);
            }
        }
        assert listCount == 3 : "TimePanel 应含 3 个 JList（时/分/秒），实际=" + listCount;
        assert btnCount == 1 : "TimePanel 应含 1 个确定按钮，实际=" + btnCount;
        assert panel.getPreferredSize().width > 0 && panel.getPreferredSize().height > 0 : "TimePanel preferredSize 合理";

        // 回归断言（hideSeconds）：关闭秒列后“分”列不得丢失——按首选尺寸离屏布局，
        // 2 列滚动区必须同排且完整落在面板内（修复前宽度被压缩 16px，分列折行丢失）
        TimePanel panel2col = new TimePanel(false, 14, 30, 0, new TimePanel.Callback() {
            /**
             * 自检空回调（结构/像素探针，不消费选值）。
             */
            public void onPick(int h, int m, int s) {}
            /**
             * 自检空回调（hideSeconds 两列回归探针）。
             */
            public void onConfirm() {}
        });
        panel2col.setSize(panel2col.getPreferredSize());
        panel2col.doLayout();
        java.util.List<JScrollPane> cols2h = new java.util.ArrayList<JScrollPane>();
        java.util.Queue<Container> q2h = new java.util.LinkedList<Container>(); q2h.add(panel2col);
        while (!q2h.isEmpty()) {
            Container cur = q2h.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof JScrollPane) cols2h.add((JScrollPane) ch);
                if (ch instanceof Container) q2h.add((Container) ch);
            }
        }
        assert cols2h.size() == 2 : "关闭秒列后应仍有 2 列（时/分），实际=" + cols2h.size();
        int rowY2 = -1;
        for (JScrollPane spc : cols2h) {
            assert spc.getX() >= 0 && spc.getX() + spc.getWidth() <= panel2col.getWidth()
                    : "分列必须完整落在面板内: x=" + spc.getX() + " w=" + spc.getWidth() + " panelW=" + panel2col.getWidth();
            if (rowY2 < 0) rowY2 = spc.getY(); else assert spc.getY() == rowY2 : "时/分两列必须同一排（不得折行）";
        }

        // --- 区间模式自检 ---
        AstTimePicker rp = new AstTimePicker(true);
        rp.setRangeMode(true);
        assert rp.isRangeMode() : "setRangeMode(true) 后应读回 true"; // demo 迁移
        boolean rangeGetThrew = false;
        try { rp.getTime(); } catch (IllegalStateException ise) { rangeGetThrew = true; }
        assert rangeGetThrew : "区间模式 getTime 必须抛 IllegalStateException"; // demo 迁移
        boolean rangeThrew = false;
        try { rp.setTimeRange(14, 30, 0, 9, 5, 30); } catch (IllegalArgumentException iae) { rangeThrew = true; }
        assert rangeThrew : "结束≤开始必须抛 IllegalArgumentException";
        rp.setTimeRange(9, 5, 30, 14, 30, 0);
        int[][] rg = rp.getTimeRange();
        assert rg[0][0] == 9 && rg[0][1] == 5 && rg[0][2] == 30 && rg[1][0] == 14 && rg[1][1] == 30 && rg[1][2] == 0 : "getTimeRange roundtrip";
        // M3-14 无障碍基础：区间选值联动（"start ~ end"，未选侧 --:--:--）
        assert "09:05:30 ~ 14:30:00".equals(rp.getAccessibleContext().getAccessibleName())
                : "TimePicker 区间选值后 accessibleName 应联动为区间文案, got " + rp.getAccessibleContext().getAccessibleName();
        boolean notRangeThrew = false;
        try { new AstTimePicker().getTimeRange(); } catch (IllegalStateException ise) { notRangeThrew = true; }
        assert notRangeThrew : "非区间模式 getTimeRange 必须抛 IllegalStateException";

        // ===== 区间触发框：时钟图标与时间文字并排不叠（用户实测缺陷 2①）=====
        // 首选宽此前固定 180（单值口径），区间文案 "HH:mm:ss ~ HH:mm:ss" 更宽，
        // 文字右端压进 x = w-ICON_SIZE-spaceMd 处的时钟图标区。
        AstTimePicker ov = new AstTimePicker(true);
        ov.setRangeMode(true);
        ov.setTimeRange(8, 0, 0, 17, 30, 0);
        Dimension ovp = ov.getPreferredSize();
        FontMetrics ovfm = ov.getFontMetrics(theme().getFontBase());
        // 公式断言（任务口径）：首选宽 ≥ 文字宽 + 图标宽 + 间距（左右内边距另计）。
        // 口径用全 8 样本（比例字体最宽数字）：未选 "--" 态更窄，若按当态文案测会欠预留。
        String ovSample = "88:88:88 ~ 88:88:88";
        int ovNeed = theme().getSpaceMd() + ovfm.stringWidth(ovSample)
                + theme().getSpaceSm() + ICON_SIZE + theme().getSpaceMd();
        assert ovp.width >= ovNeed
                : "区间触发框首选宽须容纳 文字(" + ovfm.stringWidth(ovSample) + ")+间距("
                  + theme().getSpaceSm() + ")+图标(" + ICON_SIZE + ")，需 " + ovNeed + " 实际 " + ovp.width;
        // 像素断言：图标左缘往左 spaceSm 带必须整列无墨迹（图标区与文字区墨迹不交叠）
        ov.setSize(ovp.width, ovp.height);
        java.awt.image.BufferedImage ovImg = new java.awt.image.BufferedImage(
                ovp.width, ovp.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ovg = ovImg.createGraphics();
        try { ov.paint(ovg); } finally { ovg.dispose(); }
        int iconLeft = ovp.width - ICON_SIZE - theme().getSpaceMd(); // 与 paintComponent 同一公式
        Color ovBg = theme().getFillBlank();
        // 探测带右端留 1px 图标描边出血余量（drawOval 1.6px 描边抗锯齿可左渗 1px，非文字墨迹）
        for (int gx = iconLeft - theme().getSpaceSm(); gx < iconLeft - 1; gx++) {
            for (int gy = ovp.height / 4; gy < ovp.height * 3 / 4; gy++) {
                int p = ovImg.getRGB(gx, gy);
                int dS = Math.abs(((p >> 16) & 0xFF) - ovBg.getRed())
                        + Math.abs(((p >> 8) & 0xFF) - ovBg.getGreen())
                        + Math.abs((p & 0xFF) - ovBg.getBlue());
                assert dS <= 6 : "图标左侧 " + theme().getSpaceSm() + "px 带不得有文字墨迹（x=" + gx
                        + " y=" + gy + " 墨迹压入图标区）";
            }
        }

        // 弹层区间：含 2 个 TimePanel（秒列 6 个 JList）；结束侧早于开始项被禁用且不可选
        final Throwable[] err2 = { null };
        final JFrame[] holder2 = { null };
        // W12-T5：区间两面板广播探针记录表（在 invokeAndWait 外声明，供广播钉断言）
        final java.util.List<String> a5rOrder = new java.util.ArrayList<String>();
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstTimePicker Range SC"); holder2[0] = jf; jf.setSize(800, 600); jf.setVisible(true);
                    JPanel cpn = (JPanel) jf.getContentPane(); cpn.setLayout(new FlowLayout());
                    final AstTimePicker rpp = new AstTimePicker(true);
                    rpp.setRangeMode(true);
                    rpp.setTimeRange(9, 0, 0, 14, 0, 0); // start=09:00:00 end=14:00:00
                    cpn.add(rpp); jf.validate(); // 不 pack：保留 800×600
                    // W12-T5：区间广播探针（载荷侧别区分起止侧；探针引用持至块尾——弱引用纪律）
                    final java.util.function.BiConsumer<AstTimePicker.RangeSide, int[]> rProbe =
                            new java.util.function.BiConsumer<AstTimePicker.RangeSide, int[]>() {
                        /** 广播探针：记录 侧别:小时。 */
                        public void accept(AstTimePicker.RangeSide side, int[] hms) { a5rOrder.add(side.name() + ":" + hms[0]); }
                    };
                    rpp.addTimeRangeChangeListener(rProbe);
                    rpp.showPicker();
                    try { Thread.sleep(60); } catch (Throwable ignore) {}
                    AnimatedPopup foundP = null;
                    JLayeredPane lp2 = jf.getLayeredPane();
                    for (int i = 0; i < lp2.getComponentCount(); i++) {
                        Component c = lp2.getComponent(i);
                        if (c instanceof AnimatedPopup) { foundP = (AnimatedPopup) c; break; }
                    }
                    assert foundP != null : "区间 popup 已挂载";
                    int listCount2 = 0; java.util.List<TimePanel> tps = new java.util.ArrayList<TimePanel>();
                    java.util.Queue<Container> q3 = new java.util.LinkedList<Container>(); q3.add(foundP);
                    while (!q3.isEmpty()) {
                        Container cur = q3.poll();
                        for (int i = 0; i < cur.getComponentCount(); i++) {
                            Component ch = cur.getComponent(i);
                            if (ch instanceof JList) listCount2++;
                            if (ch instanceof TimePanel) tps.add((TimePanel) ch);
                            if (ch instanceof Container) q3.add((Container) ch);
                        }
                    }
                    assert listCount2 == 6 : "区间(秒列)应含 6 个 JList，实际=" + listCount2;
                    assert tps.size() == 2 : "区间应含 2 个 TimePanel(起/止)，实际=" + tps.size();
                    // 回归断言（阴影外扩压缩）：起/止两块面板必须并排且完整落在内容区
                    // （修复前结束面板折行到不可见第二行，只看到起始面板）
                    int padR = AnimatedPopup.shadowPad();
                    int rowYR = -1;
                    for (TimePanel t : tps) {
                        Rectangle rb = javax.swing.SwingUtilities.convertRectangle(t.getParent(), t.getBounds(), foundP);
                        assert rb.x >= padR && rb.x + rb.width <= foundP.getWidth() - padR
                                : "区间面板必须完整落在内容区: x=" + rb.x + " w=" + rb.width + " popupW=" + foundP.getWidth();
                        assert rb.y >= padR && rb.y + rb.height <= foundP.getHeight() - padR
                                : "区间面板必须完整落在内容区(纵向): y=" + rb.y + " h=" + rb.height;
                        if (rowYR < 0) rowYR = rb.y; else assert rb.y == rowYR : "起/止面板必须并排（不得折行）";
                    }
                    assert javax.swing.SwingUtilities.convertRectangle(tps.get(0).getParent(), tps.get(0).getBounds(), foundP).x
                            < javax.swing.SwingUtilities.convertRectangle(tps.get(1).getParent(), tps.get(1).getBounds(), foundP).x
                            : "起始面板必须在左侧、结束面板在右侧";
                    // ===== 确认按钮收敛（用户实测缺陷 2②）：区间弹层「确定」必须恰好 1 个 =====
                    // 修复前起/止两块 TimePanel 各自带一个底部确认按钮 → 面板内出现两个「确定」。
                    assert countConfirmButtons(foundP) == 1
                            : "区间弹层确认按钮应恰好 1 个（双面板合并后单条操作栏），实际=" + countConfirmButtons(foundP);
                    TimePanel endTp = tps.get(1);
                    int beforeH = endTp.getSelectedHour(); // 14
                    endTp.selectColumn(0, 8); // h=8 ≤ start(09:00:00) 应禁用，不变
                    int afterH = endTp.getSelectedHour();
                    assert afterH == beforeH : "结束侧禁用项不应改变已选值 before=" + beforeH + " after=" + afterH;
                    // W12-T5：区间两面板 onPick 广播钉（载荷侧别区分起止侧——BiConsumer 第一参=RangeSide、第二参={时,分,秒}）
                    a5rOrder.clear();
                    tps.get(0).selectColumn(0, 11);   // 起始面板选 11 时 → START 侧广播
                    tps.get(1).selectColumn(0, 16);   // 结束面板选 16 时（晚于 start=11 合法）→ END 侧广播
                    assert a5rOrder.equals(java.util.Arrays.asList("START:11", "END:16"))
                            : "W12-T5 区间两面板应按侧别广播（载荷区分起止侧）, got " + a5rOrder;
                    rpp.removeTimeRangeChangeListener(rProbe);
                    rpp.removeTimeRangeChangeListener(rProbe);   // 幂等
                    a5rOrder.clear();
                    tps.get(0).selectColumn(0, 12);
                    assert a5rOrder.isEmpty() : "W12-T5 removeTimeRangeChangeListener 后不再广播";
                    rpp.hidePicker();
                    // 不在此 dispose，交给 finally 兜底
                } catch (Throwable ex) { err2[0] = ex; }
            }});
        } catch (Throwable ex2) { err2[0] = ex2; }
        finally {
            // 同上：断言失败也必须 dispose，避免 JVM 挂死
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (holder2[0] != null) { holder2[0].dispose(); holder2[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err2[0] != null) throw new RuntimeException(err2[0]);

        // W12-T5：addTimeRangeChangeListener(null) IAE（A5 样板同款）
        boolean a5rThrew = false;
        try { new AstTimePicker().addTimeRangeChangeListener(null); } catch (IllegalArgumentException e) { a5rThrew = true; }
        assert a5rThrew : "W12-T5 addTimeRangeChangeListener(null) 应抛 IAE";

        assertKeyboardAccessible(this, "AstTimePicker");

        // ---- 四主题对比度矩阵：选中行白字 on selectionBackground 主色（对绘制实际使用的色断言）----
        String savedTpTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）——等值断言防派生回潮
                assert TimePanel.selectionBg().getRGB()
                        == org.swelement.core.theme.ThemeManager.getCurrent().getPrimary().getRGB()
                        : tn + " AstTimePicker 选区底应为 primary 原色, got " + TimePanel.selectionBg();
                // Wave3 ⑥ N1：触发框默认描边（controlBorder）+ hover 末态墨，双主题 ≥3:1（1.4.11）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstTimePicker 默认描边 on fillBlank (1.4.11)", 3.0f);
                assertContrast(hoverInk(), theme().getFillBlank(),
                        tn + " AstTimePicker hover 描边末态 on fillBlank (1.4.11)", 3.0f);
                // W9：invalid 边框（danger 派生墨，1.4.11 ≥3:1——DatePicker 同口径）
                assertContrast(invalidInk(), theme().getFillBlank(),
                        tn + " AstTimePicker invalid 边框 on fillBlank (1.4.11)", 3.0f);
                // S-1：禁用项墨——light 保留历史值 #BFBFBF（零变化）；dark 派生且 ≥4.5:1、不残留浅灰
                if (!theme().isDark()) {
                    assert TimePanel.disabledItemInk().getRGB() == new Color(0xBFBFBF).getRGB()
                            : "light 禁用项墨必须保留历史值 #BFBFBF, got " + TimePanel.disabledItemInk();
                } else {
                    assertContrast(TimePanel.disabledItemInk(), theme().getFillBlank(),
                            tn + " AstTimePicker 禁用项墨");
                    assert (TimePanel.disabledItemInk().getRGB() & 0xFFFFFF) != 0xBFBFBF
                            : tn + " 禁用项墨不得残留 #BFBFBF";
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTpTheme);
        }
        assert savedTpTheme.equals(theme().getName()) : "TimePicker 对比度矩阵后主题现场应恢复";

        // ---- dark 白底回归：触发框/列表行底 token 化后，深色主题下底色像素应为 fillBlank ----
        // （触发框行底曾硬编码 Color.WHITE，dark 下白底浅字不可见；参照 AstTree 修复模式，
        //   setCurrent 深色主题 → 离屏绘制采样 == fillBlank + 对比度断言 → finally 恢复主题）
        String savedTpDarkTheme = theme().getName();
        final Throwable[] tpDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    assertContrast(theme().getTextPrimary(), dfb, "AstTimePicker field text (" + dark + ")");
                    // 触发框：离屏绘制统计（避开文字墨迹）：底色应大面积为 fillBlank。
                    // 不做"无纯白像素"扫描：dark 的 textPrimary 即纯白（合法文字墨）。
                    AstTimePicker dtv = new AstTimePicker();
                    dtv.setSize(dtv.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            Math.max(1, dtv.getWidth()), Math.max(1, dtv.getHeight()),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dtv.paint(dgg); } finally { dgg.dispose(); }
                    int fFb = 0, fTotal = 0;
                    for (int y = 0; y < dimg.getHeight(); y++)
                        for (int x = 0; x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            if ((p >>> 24) < 8) continue;
                            fTotal++;
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (dS <= 6) fFb++;
                        }
                    assert fFb * 2 > fTotal : dark + " 触发框底应大面积为 fillBlank, fFb=" + fFb + "/" + fTotal;
                    // 下拉列表面板：入窗布局（嵌套 JList 需 validate）后离屏绘制，
                    // 统计列表行底：应大面积为 fillBlank，且不残留纯白行底
                    TimePanel dtp = new TimePanel(false, 8, 30, 0, new TimePanel.Callback() {
                        /**
                         * 自检空回调（结构/像素探针，不消费选值）。
                         */
                        public void onPick(int h, int m, int s) {}
                        /**
                         * 自检空回调（暗色主题渲染探针）。
                         */
                        public void onConfirm() {}
                    });
                    JFrame dholder = new JFrame();
                    try {
                        dholder.getContentPane().add(dtp);
                        dholder.pack(); // 使层级 displayable 并递归 validate 布局
                        Dimension dtps = dtp.getSize();
                        java.awt.image.BufferedImage dpimg = new java.awt.image.BufferedImage(
                                Math.max(1, dtps.width), Math.max(1, dtps.height),
                                java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dpg = dpimg.createGraphics();
                        try { dtp.paint(dpg); } finally { dpg.dispose(); }
                        Color dfb2 = org.swelement.core.theme.ThemeManager.getCurrent().getFillBlank();
                        // 列表行底断言（两口径）：
                        // a) JList/viewport 的 background 属性 == fillBlank（空视口区域的实际底色）
                        int listCount = 0;
                        java.util.Queue<Container> dq = new java.util.LinkedList<Container>(); dq.add(dtp);
                        while (!dq.isEmpty()) {
                            Container cur = dq.poll();
                            for (int i = 0; i < cur.getComponentCount(); i++) {
                                Component ch = cur.getComponent(i);
                                if (ch instanceof JList) {
                                    JList<?> jl = (JList<?>) ch;
                                    assert jl.getBackground().equals(dfb2)
                                            : dark + " JList 底应为 fillBlank, got " + jl.getBackground();
                                    listCount++;
                                }
                                if (ch instanceof JScrollPane) {
                                    assert ((JScrollPane) ch).getViewport().getBackground().equals(dfb2)
                                            : dark + " viewport 底应为 fillBlank";
                                }
                                if (ch instanceof Container) dq.add((Container) ch);
                            }
                        }
                        assert listCount == 2 : dark + " 应有 2 个 JList, got " + listCount;
                        // b) 绘制级：行底应大面积为 fillBlank。注意选中行前景为白字（白字彩底
                        //    的合法语义墨），故不做"无纯白像素"扫描，避免误伤文字墨。
                        int fbCount = 0;
                        for (int y = 0; y < dpimg.getHeight(); y++)
                            for (int x = 0; x < dpimg.getWidth(); x++) {
                                int p = dpimg.getRGB(x, y);
                                if ((p >>> 24) < 8) continue;
                                int dS = Math.abs(((p >> 16) & 0xFF) - dfb2.getRed())
                                        + Math.abs(((p >> 8) & 0xFF) - dfb2.getGreen())
                                        + Math.abs((p & 0xFF) - dfb2.getBlue());
                                if (dS <= 6) fbCount++;
                            }
                        assert fbCount > 500 : dark + " 列表行底应大面积为 fillBlank, fbCount=" + fbCount;
                    } finally {
                        dholder.dispose();
                    }
                }
            } catch (Throwable dtp) { tpDarkErr[0] = dtp; }
        }}); } catch (Throwable dte) { tpDarkErr[0] = dte; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedTpDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedTpDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (tpDarkErr[0] != null) throw new RuntimeException(tpDarkErr[0]);
        assert savedTpDarkTheme.equals(theme().getName()) : "TimePicker dark 分支后主题现场应恢复";

        // ===== A2：禁用四路（setEnabled 真正生效）=====
        // ①程序开合被拦 ②值设置照常（表单只读回填场景）
        AstTimePicker tpA2 = new AstTimePicker();
        tpA2.setEnabled(false);
        tpA2.showPicker();
        assert !tpA2.isOpen() : "禁用下 showPicker 不应打开";
        tpA2.toggle();
        assert !tpA2.isOpen() : "禁用下 toggle 不应打开";
        tpA2.setTime(8, 30, 0);
        assert tpA2.getTime()[0] == 8 && tpA2.getTime()[1] == 30 : "禁用下 setTime 应照常";
        tpA2.setEnabled(true);

        // ③开着弹层时禁用→自动收起 ④触发框点击被拦（EDT 可见窗；TimePicker 无 invoker，
        // 外层自身即触发框——对外层投递 MOUSE_PRESSED 走 mousePressed→toggle 路径）
        final AstTimePicker tpA2e = new AstTimePicker();
        final Throwable[] tpA2Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("TimePicker A2 SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(tpA2e); jf.validate();
                        tpA2e.showPicker();
                        assert tpA2e.isOpen() : "前提：弹层开着";
                        tpA2e.setEnabled(false);
                        assert !tpA2e.isOpen() : "禁用应立即收起开着的弹层";
                        tpA2e.dispatchEvent(new MouseEvent(tpA2e, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                        assert !tpA2e.isOpen() : "禁用下触发框 MOUSE_PRESSED 不应打开弹层";
                        // 对照：恢复启用后同路径点击应可正常打开（防过度拦截）
                        tpA2e.setEnabled(true);
                        tpA2e.dispatchEvent(new MouseEvent(tpA2e, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 5, 5, 1, false, MouseEvent.BUTTON1));
                        assert tpA2e.isOpen() : "恢复启用后 MOUSE_PRESSED 应可正常打开";
                        tpA2e.hidePicker();
                        assert !tpA2e.isOpen();
                    } finally { jf.dispose(); }
                } catch (Throwable a2t) { tpA2Err[0] = a2t; }
            }});
        } catch (Throwable a2t) { tpA2Err[0] = a2t; }
        if (tpA2Err[0] != null) throw new RuntimeException(tpA2Err[0]);

        // ===== A2 修复轮：触发框禁用视觉（spec §12「触发框灰」；Cascader TriggerField 同口径）=====
        // ⑤ 离屏差分采样（DatePicker A2 ⑥ 范式）：禁用后底 fillBase、时间文字 textRegular；重新启用逐像素复原
        final Throwable[] visErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstTimePicker tv = new AstTimePicker();
                    tv.setTime(14, 30, 0);
                    int tvH = tv.getPreferredSize().height;
                    tv.setSize(180, tvH);
                    java.awt.image.BufferedImage en0 = paintTo(tv);
                    tv.setEnabled(false);
                    java.awt.image.BufferedImage dis = paintTo(tv);
                    tv.setEnabled(true);
                    java.awt.image.BufferedImage en1 = paintTo(tv);
                    // 文字区 x∈[spaceMd, 90)（"14:30:00" 约 70px，远离右侧时钟图标 148 起），纵向内缩 4px 避开边框
                    int tx0 = theme().getSpaceMd(), tx1 = 90, ty0 = 4, ty1 = tvH - 4;
                    Color inkP = theme().getTextPrimary(), inkR = theme().getTextRegular();
                    assert inkNear(en0, tx0, ty0, tx1, ty1, inkP, 30) : "启用态时间文字应为 textPrimary(" + inkP + ")";
                    int textDiff = countDiff(en0, dis, tx0, ty0, tx1, ty1);
                    assert textDiff > 20 : "禁用前后触发框文字区应有变化（禁用视觉）, diff=" + textDiff;
                    assert inkNear(dis, tx0, ty0, tx1, ty1, inkR, 30) : "禁用态时间文字应为 textRegular(" + inkR + ")";
                    assert !inkNear(dis, tx0, ty0, tx1, ty1, inkP, 30) : "禁用态时间文字不应仍为 textPrimary(" + inkP + ")";
                    // 底色：(90, 3) 位于边框内侧、文字与图标上方（纯底像素）
                    assert en0.getRGB(90, 3) == theme().getFillBlank().getRGB()
                            : "启用态底应为 fillBlank, got #" + Integer.toHexString(en0.getRGB(90, 3));
                    assert dis.getRGB(90, 3) == theme().getFillBase().getRGB()
                            : "禁用态底应为 fillBase, got #" + Integer.toHexString(dis.getRGB(90, 3));
                    // 复原：重新启用后逐像素回到启用态（无状态残留）
                    assert countDiff(en0, en1, 0, 0, 180, tvH) == 0 : "重新启用后应逐像素复原启用态";
                } catch (Throwable vt) { visErr[0] = vt; }
            }});
        } catch (Throwable vt2) { visErr[0] = vt2; }
        if (visErr[0] != null) throw new RuntimeException(visErr[0]);

        // ⑥ AA：禁用态文字（textRegular）对禁用底（fillBase）双主题达标（DatePicker A2 ⑦⑧ 范式；绘制点另有同名断言兜底）
        final String savedVisTheme = theme().getName();
        final Throwable[] aaErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    for (String tn : new String[]{"element-light", "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        assertContrast(theme().getTextRegular(), theme().getFillBase(), tn + " AstTimePicker 禁用态文字");
                    }
                } catch (Throwable at) { aaErr[0] = at; }
                finally { org.swelement.core.theme.ThemeManager.setCurrent(savedVisTheme); }
            }});
        } catch (Throwable at2) { aaErr[0] = at2; }
        if (aaErr[0] != null) throw new RuntimeException(aaErr[0]);
        assert savedVisTheme.equals(theme().getName()) : "禁用视觉 AA 矩阵后主题现场应恢复";

        // ---- A5：监听器多播（timeChangeListener；样板同 AstInputNumber/AstCascader）----
        // 触发走用户路径：弹层选时（既有合成范式——可见窗 showPicker + 时列 JList 改选；
        // setTime 程序写值不广播，legacy 口径不变）
        {
            final AstTimePicker a5tp = new AstTimePicker();
            a5tp.setTime(14, 30, 0);
            final java.util.List<String> a5tpOrder = new java.util.ArrayList<String>();
            java.util.function.Consumer<int[]> a5tpL1 = new java.util.function.Consumer<int[]>() {
                /** 收听并篡改（可变负载独立性探针）。 */
                public void accept(int[] hms) { a5tpOrder.add("一:" + hms[0]); hms[0] = -1; }
            };
            java.util.function.Consumer<int[]> a5tpL2 = new java.util.function.Consumer<int[]>() {
                /** 收听。 */
                public void accept(int[] hms) { a5tpOrder.add("二:" + hms[0]); }
            };
            a5tp.addTimeChangeListener(a5tpL1);
            a5tp.addTimeChangeListener(a5tpL2);
            final Throwable[] a5tpErr = {null};
            final JFrame[] a5tpF = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        JFrame jf = new JFrame("TimePicker A5 SC"); a5tpF[0] = jf;
                        jf.setSize(700, 500); jf.setVisible(true);
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                        cp.add(a5tp); jf.validate(); // 不 pack：保留 700×500，弹层须能在窗口内承载
                        a5tp.showPicker();
                        assert a5tp.isOpen() : "A5 前提：showPicker 后 open=true";
                        // 时列 = 模型 24 项的 JList（既有定位法；分/秒列 60 项）
                        JList<?> hourList = null;
                        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(jf.getLayeredPane());
                        while (!q.isEmpty() && hourList == null) {
                            Container cur = q.poll();
                            for (int i = 0; i < cur.getComponentCount(); i++) {
                                Component ch = cur.getComponent(i);
                                if (ch instanceof JList && ((JList<?>) ch).getModel().getSize() == 24) {
                                    hourList = (JList<?>) ch; break;
                                }
                                if (ch instanceof Container) q.add((Container) ch);
                            }
                        }
                        assert hourList != null : "A5 前提：应找到时列（模型 24 项）";
                        // ① 双监听按注册序都触发 + 每监听器独立负载（l1 篡改不得影响 l2）
                        hourList.setSelectedIndex(15);
                        assert a5tpOrder.equals(java.util.Arrays.asList("一:15", "二:15"))
                                : "① 双监听注册序+独立负载: " + a5tpOrder;
                        // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                        a5tpOrder.clear();
                        a5tp.removeTimeChangeListener(a5tpL1);
                        a5tp.removeTimeChangeListener(a5tpL1);
                        a5tp.removeTimeChangeListener(null);
                        a5tp.removeTimeChangeListener(hms -> {});
                        hourList.setSelectedIndex(16);
                        assert a5tpOrder.equals(java.util.Arrays.asList("二:16"))
                                : "③ remove 幂等后仅 l2: " + a5tpOrder;
                        // ⑤ 旧 setter 回归：legacy 槽先/多播后（null IAE 已于文首断言）
                        a5tpOrder.clear();
                        a5tp.setTimeChangeListener(new java.util.function.Consumer<int[]>() {
                            /** 收听。 */
                            public void accept(int[] hms) { a5tpOrder.add("旧:" + hms[0]); }
                        });
                        hourList.setSelectedIndex(17);
                        assert a5tpOrder.equals(java.util.Arrays.asList("旧:17", "二:17"))
                                : "⑤ legacy 先/多播后: " + a5tpOrder;
                        a5tp.hidePicker();
                    } catch (Throwable t) { a5tpErr[0] = t; }
                }});
            } catch (Throwable t2) { a5tpErr[0] = t2; }
            finally {
                // 断言失败也必须 dispose，否则 JVM 因残留非 daemon 的 AWT 线程挂死（掩盖真实错误）
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (a5tpF[0] != null) { a5tpF[0].dispose(); a5tpF[0] = null; }
                }}); } catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
            }
            if (a5tpErr[0] != null) throw new RuntimeException(a5tpErr[0]);
            // ④ add(null) IAE
            boolean a5tpThrew = false;
            try { a5tp.addTimeChangeListener(null); } catch (IllegalArgumentException e) { a5tpThrew = true; }
            assert a5tpThrew : "④ addTimeChangeListener(null) 应抛 IAE";
        }

        // ---- W9 表单集成钉：放进 AstForm 不抛 IAE + "HH:mm[:ss]" 机器格式往返 + setInvalid 红框 ----
        {
            AstTimePicker tp9 = new AstTimePicker();   // 含秒构造
            AstForm f9 = new AstForm();
            f9.addField("时间", tp9, new AstForm.RequiredRule());   // 修复前此行抛 IllegalArgumentException
            tp9.setFormValue("09:30:15");
            assert "09:30:15".equals(tp9.getFormValue()) : "W9 含秒构造往返, got " + tp9.getFormValue();
            assert tp9.getTime()[0] == 9 && tp9.getTime()[1] == 30 && tp9.getTime()[2] == 15
                    : "W9 回填应写入时间模型";
            assert f9.validateForm() : "W9 值已填→validateForm 应通过";
            AstTimePicker tp9m = new AstTimePicker(false);   // 关秒构造 → "HH:mm"
            tp9m.setFormValue("09:30");
            assert "09:30".equals(tp9m.getFormValue()) : "W9 关秒构造机器格式 HH:mm, got " + tp9m.getFormValue();
            assert tp9m.getTime()[1] == 30 : "W9 关秒回填分钟";
            tp9m.setFormValue("garbage");   // 非法回填：宽容口径（复位初值，不抛）
            assert "00:00".equals(tp9m.getFormValue()) : "W9 非法回填应复位 00:00 不抛";
            // 修复轮 1 ②a：区间机器格式三态 + end<start 不变量联动钉
            AstTimePicker tp9r = new AstTimePicker();
            tp9r.setRangeMode(true);
            assert "".equals(tp9r.getFormValue()) : "W9 区间三态①：全未选 → \"\"";
            tp9r.setFormValue("09:00:00");
            assert "09:00:00~".equals(tp9r.getFormValue())
                    : "W9 区间三态②：仅起始 → \"start~\", got " + tp9r.getFormValue();
            tp9r.setFormValue("09:00:00~17:30:00");
            assert "09:00:00~17:30:00".equals(tp9r.getFormValue())
                    : "W9 区间三态③：start~end 往返, got " + tp9r.getFormValue();
            int[][] r9 = tp9r.getTimeRange();
            assert r9[0][0] == 9 && r9[0][1] == 0 && r9[1][0] == 17 && r9[1][1] == 30
                    : "W9 区间回填应写入时间模型";
            // 联动钉（修复轮 1 Important-1 配套）：end<start 违反公开 API 不变量
            //（setTimeRange 抛 IAE）→ 回填必须走公开口并被宽容口径复位，不得直写绕过
            tp9r.setFormValue("10:00:00~09:00:00");
            assert "".equals(tp9r.getFormValue())
                    : "W9 end<start 应回位构造初值（走 setTimeRange 公开口）, got " + tp9r.getFormValue();
            // 修复轮 1 ②b：setInvalid 边框色等式（getBorder()!=null 对换色变异无判别力）
            tp9.setInvalid(true);   // 红框可观测口：DatePicker 先例——setInvalid 加 1px 边框
            assert tp9.getBorder() instanceof javax.swing.border.LineBorder
                    && ((javax.swing.border.LineBorder) tp9.getBorder()).getLineColor().equals(tp9.invalidInk())
                    : "W9 setInvalid(true) 边框色应为 invalidInk, got " + tp9.getBorder();
            tp9.setInvalid(false);
            assert tp9.getBorder() == null : "W9 setInvalid(false) 应移除边框";
        }

        // ---- W12-T5（2026-11-15）可空语义钉：构造恒有值零破坏 + clear/isEmpty/占位 + setFormValue("") 空态 ----
        {
            // ① 构造恒有值零破坏钉（两种构造均非空态——既有调用方 getValue 恒非空零破坏）
            assert !new AstTimePicker().isEmpty() : "W12-T5 构造恒有值：含秒构造 isEmpty 应 false";
            assert !new AstTimePicker(false).isEmpty() : "W12-T5 构造恒有值：关秒构造 isEmpty 应 false";

            // ② clear 钉：显式进空态——isEmpty + 表单值空串 + 占位显示（默认 "--:--:--"）
            AstTimePicker tp5 = new AstTimePicker();
            tp5.setTime(9, 30, 0);
            assert !tp5.isEmpty() && "09:30:00".equals(tp5.getFormValue())
                    : "W12-T5 前置：setTime 后非空";
            tp5.clear();
            assert tp5.isEmpty() : "W12-T5 clear 后 isEmpty 应 true";
            assert "".equals(tp5.getFormValue())
                    : "W12-T5 clear 后 getFormValue 应空串, got '" + tp5.getFormValue() + "'";
            assert "--:--:--".equals(tp5.getPlaceholder())
                    : "W12-T5 默认占位应为 --:--:--, got " + tp5.getPlaceholder();
            assert "--:--:--".equals(tp5.displayText())
                    : "W12-T5 空态触发框文案应与占位同源, got " + tp5.displayText();
            // 占位墨钉：离屏绘制文字带应出现 textPlaceholder 墨、不出现 textPrimary 墨（空态显示接线）
            int tp5H = tp5.getPreferredSize().height;
            tp5.setSize(180, tp5H);
            java.awt.image.BufferedImage img5 = paintTo(tp5);
            assert inkNear(img5, theme().getSpaceMd(), 4, 90, tp5H - 4, theme().getTextPlaceholder(), 60)
                    : "W12-T5 空态触发框应以 textPlaceholder 绘制占位";
            assert !inkNear(img5, theme().getSpaceMd(), 4, 90, tp5H - 4, theme().getTextPrimary(), 30)
                    : "W12-T5 空态触发框不应以 textPrimary 绘制";

            // ③ setTime 后非空（写值通道解除空态）+ 空态 getTime 口径（构造初值）
            tp5.setTime(9, 30, 0);
            assert !tp5.isEmpty() : "W12-T5 setTime 后 isEmpty 应 false";
            assert "09:30:00".equals(tp5.getFormValue()) : "W12-T5 setTime 后表单值恢复";
            AstTimePicker tp5z = new AstTimePicker();
            tp5z.clear();
            int[] gt5 = tp5z.getTime();
            assert gt5[0] == 0 && gt5[1] == 0 && gt5[2] == 0
                    : "W12-T5 空态 getTime 返回构造初值 00:00:00（判空以 isEmpty 为准）";

            // ④ setFormValue("") 进空态（新增分支）+ null/非法非空复位口径不变（W9 修复轮裁定）
            tp5.setFormValue("");
            assert tp5.isEmpty() && "".equals(tp5.getFormValue())
                    : "W12-T5 setFormValue(\"\") 应进空态, got '" + tp5.getFormValue() + "'";
            tp5.setFormValue("10:15:30");
            assert "10:15:30".equals(tp5.getFormValue()) : "W12-T5 非空回填不受空态分支影响";
            tp5.setFormValue("garbage");
            assert !tp5.isEmpty() && "00:00:00".equals(tp5.getFormValue())
                    : "W12-T5 非法非空仍复位构造初值（非空）";
            tp5.setFormValue(null);
            assert !tp5.isEmpty() && "00:00:00".equals(tp5.getFormValue())
                    : "W12-T5 null 口径不变（复位构造初值）";

            // ⑤ setPlaceholder 双口径（显式覆盖 / 默认 --:--）
            AstTimePicker tp5p = new AstTimePicker(false);
            assert "--:--".equals(tp5p.getPlaceholder()) : "W12-T5 关秒构造默认占位 --:--";
            tp5p.setPlaceholder("请选择时间");
            assert "请选择时间".equals(tp5p.getPlaceholder()) : "W12-T5 显式占位读回";
            boolean tp5threw = false;
            try { tp5p.setPlaceholder(null); } catch (IllegalArgumentException e) { tp5threw = true; }
            assert tp5threw : "W12-T5 setPlaceholder(null) 应抛 IAE（DatePicker 先例）";

            // ⑥ 区间模式 clear/isEmpty（区间空态即两侧全未选——区间无单值 hasValue 概念）
            AstTimePicker tp5r = new AstTimePicker();
            tp5r.setRangeMode(true);
            assert tp5r.isEmpty() : "W12-T5 区间未选即空态";
            tp5r.setTimeRange(9, 0, 0, 10, 0, 0);
            assert !tp5r.isEmpty() : "W12-T5 区间已选非空";
            tp5r.clear();
            assert tp5r.isEmpty() && "".equals(tp5r.getFormValue()) : "W12-T5 区间 clear 清两侧回空态";
        }

        System.out.println("AstTimePicker self-check OK");
    }

    /**
     * 离屏绘制组件（含子组件），返回图像供像素断言使用（自检用）。
     *
     * @param c 要绘制的组件
     * @return 渲染结果图像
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
     * 统计矩形区域（左上含、右下不含）内两张图像的差异像素数（自检用）。
     *
     * @param a  第一张图像
     * @param b  第二张图像
     * @param x0 左上 x
     * @param y0 左上 y
     * @param x1 右下 x（不含）
     * @param y1 右下 y（不含）
     * @return 差异像素数
     */
    private static int countDiff(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                                 int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(a.getHeight(), y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(a.getWidth(), x1); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) n++;
        return n;
    }

    /**
     * 矩形区域（左上含、右下不含）内是否存在与目标色足够接近的像素（自检采样文字墨色用；
     * 笔画核心像素与字色一致，容差 30 足以区分 textPrimary/textRegular）。
     *
     * @param img    图像
     * @param x0     左上 x
     * @param y0     左上 y
     * @param x1     右下 x（不含）
     * @param y1     右下 y（不含）
     * @param target 目标色
     * @param tol    三通道绝对差之和容差
     * @return 存在接近像素返回 true
     */
    private static boolean inkNear(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1,
                                   Color target, int tol) {
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                Color p = new Color(img.getRGB(x, y));
                if (Math.abs(p.getRed() - target.getRed()) + Math.abs(p.getGreen() - target.getGreen())
                        + Math.abs(p.getBlue() - target.getBlue()) <= tol) return true;
            }
        return false;
    }
    /**
     * 主入口：运行自检。
     *
     * @param args 命令行参数（本方法不使用）
     */
    public static void main(String[] args) {
        new AstTimePicker().selfCheck();
    }
}
