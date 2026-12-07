# Calendar 日历

月份网格日历组件：6 行 × 7 列日期格，支持前后翻月 / 翻年、点击选中日期、高亮「今日」与翻月淡入动画。

## 基本用法

创建后默认显示当前月份，点击日期格触发监听器（`addDateListener`：监听器由组件强引用持有，匿名 lambda 可直接传入；旧单槽 `setDateListener` 已弃用）。

```java
import org.swelement.ui.AstCalendar;

AstCalendar calendar = new AstCalendar();
java.util.function.Consumer<int[]> onDate = date -> { /* date = [年, 月(0-11), 日] */ };   // 监听器由组件强引用持有
calendar.addDateListener(onDate);
```

## 选中日期

点击本月日期格即选中并回调 `[year, month0, day]`（月份为 0-11，0 表示一月）；点击上月 / 下月补位日期会自动跳到对应月份并选中该日。今日日期以主题色描边圆框高亮，选中日期为实心底白字，非本月日期灰色显示。

```java
AstCalendar calendar = new AstCalendar();
calendar.setSelected(2026, 9, 1);      // 程序化选中 2026 年 10 月 1 日（月份 0-11）
int[] date = calendar.getSelected();  // [2026, 9, 1]；未选中返回 null
```

## 翻月与翻年

顶部标题栏提供 ‹ ›（翻月）与 ‹‹ ››（翻年）导航按钮；程序化翻页与按钮点击同路径，跨年自动进退（一月翻上一步到上年十二月）。翻页清除选中日期并触发 180ms 淡入动画。

```java
AstCalendar calendar = new AstCalendar();
calendar.prevMonth();   // 上一个月（一月 → 上年十二月）
calendar.nextMonth();   // 下一个月
calendar.prevYear();    // 上一年
calendar.nextYear();    // 下一年
```

## 嵌入窗口

日期格 36×32，网格 6 行 × 7 列；鼠标悬停高亮当前格。首选尺寸 268 × 272（含标题栏 40、星期表头 24 与四周 8px 留白），`pack()` 即得完整视图。

```java
import javax.swing.JFrame;

AstCalendar calendar = new AstCalendar();
JFrame frame = new JFrame("日历");
frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
frame.getContentPane().add(calendar);
frame.pack();
frame.setVisible(true);
```

## 显示月口与月份监听（W13-T5）

`getDisplayedYearMonth()` / `setDisplayedMonth(YearMonth)` 以 `java.time.YearMonth` 直读/直达显示月（裸 int 字段换算）；`addMonthChangeListener(BiConsumer<YearMonth, YearMonth>)` 在显示月变化时回调 `(old, new)`——四向导航按钮（‹ › ‹‹ ››）与 `setDisplayedMonth` 单点派发，跨年导航 YearMonth 变化同样回调（监听器由组件强引用持有，匿名 lambda 可直接传入；`removeMonthChangeListener` 注销）。

```java
import org.swelement.ui.AstCalendar;
import java.time.YearMonth;

AstCalendar cal = new AstCalendar();
java.util.function.BiConsumer<YearMonth, YearMonth> onMonth =
        (oldYm, newYm) -> System.out.println(oldYm + " → " + newYm);   // 监听器由组件强引用持有
cal.addMonthChangeListener(onMonth);
cal.setDisplayedMonth(YearMonth.now().plusMonths(1));   // 直达显示月（显示月变化 → 回调 (old, new)）
YearMonth shown = cal.getDisplayedYearMonth();          // 直读显示月
```

## 周起始与日期标记（W13-T5）

`setFirstDayOfWeek(int)` 设置周起始日（`Calendar.SUNDAY`=1..`Calendar.SATURDAY`=7；默认 SUNDAY 与旧版逐位一致；超出 1..7 抛 IAE）——星期表头自该日起重排、网格首日偏移按新周起始重算（既有选中为「日号」格位无关、不破）。`setDateMarkers(Map<LocalDate, Marker>)` 在指定日期格底部叠加彩色圆点（直径 6px、水平居中、圆心距格底 8px；`Marker(Color)` 颜色为调用方自有权）——标记按日期键命中，周起始切换导致格位变化时**随日期移位**；防御性拷贝（后续调用方改动不影响组件），null 清除全部标记。

`setDayRenderer(DayRenderer)` 单日格自定义渲染器（最小接口 `paintDay(g, cell, date, inMonth, selected, today, hovered)`，42 格全部委托含前后月补位格）：设置后整格绘制全权受托——背景/今日描边环/数字/标记都不再自绘（状态旗标入参自决），内建对比度断言随默认路径一并跳过（颜色可读性责任在使用方）；`g` 为组件坐标系（未平移），整面板淡入合成在委托前已生效。null 回退默认三态绘制——选中/今日/hover 既有语言，**默认路径像素零变化**（回归口径）。

```java
import org.swelement.ui.AstCalendar;

AstCalendar cal = new AstCalendar();
cal.setFirstDayOfWeek(java.util.Calendar.MONDAY);   // 表头自「一」起重排
java.util.Map<java.time.LocalDate, AstCalendar.Marker> marks =
        new java.util.LinkedHashMap<java.time.LocalDate, AstCalendar.Marker>();
marks.put(java.time.LocalDate.now(), new AstCalendar.Marker(java.awt.Color.GREEN));
marks.put(java.time.LocalDate.now().plusDays(3), new AstCalendar.Marker(java.awt.Color.RED));
cal.setDateMarkers(marks);   // 日期格底部圆点（null 清除）
cal.setDayRenderer(null);    // 回退默认三态绘制（像素零变化）
```

## Calendar 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| selected | 当前选中的日期 | int[]（[年, 月 0-11, 日]） | — | null（未选中） |
| dateListener | 日期选择监听器（A5 起经 addDateListener 多播注册） | Consumer&lt;int[]&gt; | — | null |

## Calendar 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCalendar | 创建日历，初始化为系统当前月份 | — | 构造器 |
| addDateListener / removeDateListener | 注册 / 注销日期选择监听（监听器由组件强引用持有，匿名 lambda 可直接传入，注册序触发；回调 `[year, month0, day]`，每监听器独立取值；仅点日格路径回调，setSelected 程序写值不广播；add(null) 抛 IAE、remove(null) 无操作） | Consumer&lt;int[]&gt; l | void |
| setDateListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addDateListener / removeDateListener | Consumer&lt;int[]&gt; l | void |
| setSelected | 设置选中日期（月份越界 0-11 或日期越界 1-31 抛 IAE；跨月触发淡入） | int y, int m0, int d | void |
| getSelected | 获取当前选中日期 | — | int[]（未选中为 null） |
| prevMonth / nextMonth | 切换到上一个 / 下一个月（清除选中，触发淡入） | — | void |
| prevYear / nextYear | 切换到上一年 / 下一年（清除选中，触发淡入） | — | void |
| addMonthChangeListener / removeMonthChangeListener | 显示月变化监听（W13-T5，监听器由组件强引用持有）：四向导航与 setDisplayedMonth 单点派发，回调 (old, new) YearMonth；add(null) 抛 IAE | BiConsumer&lt;YearMonth, YearMonth&gt; l | void |
| getDisplayedYearMonth | 直读显示月（W13-T5：裸 int 字段换算 YearMonth） | — | YearMonth |
| setDisplayedMonth | 直达显示月（W13-T5；经单点派发触发月份监听与淡入） | YearMonth ym | void |
| setFirstDayOfWeek | 周起始日（W13-T5：Calendar.SUNDAY=1..SATURDAY=7，默认 SUNDAY；表头重排+首日偏移重算；超出 1..7 抛 IAE） | int weekStart | void |
| setDayRenderer | 单日格自定义渲染器（W13-T5 最小接口，42 格全部委托；null 回退默认三态绘制——默认路径像素零变化） | DayRenderer r | void |
| setDateMarkers | 日期标记表（W13-T5：日期格底部 6px 圆点随日期键命中；防御性拷贝；null 清除） | Map&lt;LocalDate, Marker&gt; m | void |
