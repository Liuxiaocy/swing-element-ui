# Calendar 日历

月份网格日历组件：6 行 × 7 列日期格，支持前后翻月 / 翻年、点击选中日期、高亮「今日」与翻月淡入动画。

## 基本用法

创建后默认显示当前月份，点击日期格触发监听器（`addDateListener`：A5 弱引用多播——监听器请保持外部引用；旧单槽 `setDateListener` 已弃用）。

```java
import org.swelement.ui.AstCalendar;

AstCalendar calendar = new AstCalendar();
java.util.function.Consumer<int[]> onDate = date -> { /* date = [年, 月(0-11), 日] */ };   // 强引用持有（弱引用多播）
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

## Calendar 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| selected | 当前选中的日期 | int[]（[年, 月 0-11, 日]） | — | null（未选中） |
| dateListener | 日期选择监听器（A5 起经 addDateListener 多播注册） | Consumer&lt;int[]&gt; | — | null |

## Calendar 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCalendar | 创建日历，初始化为系统当前月份 | — | 构造器 |
| addDateListener / removeDateListener | 注册 / 注销日期选择监听（A5 弱引用多播，注册序触发；回调 `[year, month0, day]`，每监听器独立取值；仅点日格路径回调，setSelected 程序写值不广播；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;int[]&gt; l | void |
| setDateListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addDateListener / removeDateListener | Consumer&lt;int[]&gt; l | void |
| setSelected | 设置选中日期（月份越界 0-11 或日期越界 1-31 抛 IAE；跨月触发淡入） | int y, int m0, int d | void |
| getSelected | 获取当前选中日期 | — | int[]（未选中为 null） |
| prevMonth / nextMonth | 切换到上一个 / 下一个月（清除选中，触发淡入） | — | void |
| prevYear / nextYear | 切换到上一年 / 下一年（清除选中，触发淡入） | — | void |
