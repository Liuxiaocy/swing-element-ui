# CalendarHeatmap 日历热力图

GitHub 贡献图风格的日历热力图：列 = ISO 周（左→右递增）、行 = 星期一~日（上→下），
月份标签在顶部、星期标签在左侧；未来日期（相对数据最大日期）不画。数据模型
`CalendarHeatmapData` 为日期 → 值（TreeMap 有序），与 AstHeatmap 共享同一 `ColorScale`
抽象（示例采用 `LinearColorScale.blueGreenRed()` 三段线性预设）。入场 getAnimSlow() 慢档整体淡入。

**组件定位（评审轻微-8）：本组件为「静态概览」视图** —— 不提供单元格 hover 描边、
tooltip 与 Less/More 图例（与 AstHeatmap 能力不齐是有意取舍）；需要逐格交互查值请用
AstHeatmap。

```java
import java.time.LocalDate;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstCalendarHeatmap;

CalendarHeatmapData data = new CalendarHeatmapData();
for (int i = 0; i < 28; i++) {
    data.put(LocalDate.of(2026, 1, 5).plusDays(i), i % 7);
}
AstCalendarHeatmap calendar = new AstCalendarHeatmap(data, LinearColorScale.blueGreenRed());
```

## CalendarHeatmapData 方法

| 方法 | 说明 |
|---|---|
| `CalendarHeatmapData()` | 构造（空数据集） |
| `put(LocalDate, double)` | 写入某日值（date 为 null 抛 IllegalArgumentException） |
| `get(LocalDate)` | 取某日值（未命中/null 日期返回 null） |
| `getMinDate()` / `getMaxDate()` | 日期范围（空数据返回 null） |
| `getMin()` / `getMax()` | 值域极值（空数据返回 0/0） |
| `size()` / `entries()` | 条目数 / 有序只读条目视图 |

## CalendarHeatmap 方法

| 方法 | 说明 |
|---|---|
| `AstCalendarHeatmap(CalendarHeatmapData, ColorScale)` | 构造（data/scale 为 null 抛 IllegalArgumentException） |
| `setData(CalendarHeatmapData)` | 设置数据（重放入场动画） |
| `setColorScale(ColorScale)` | 更换色标（null 抛 IllegalArgumentException） |

自检：`java -ea -cp out org.swelement.ui.AstCalendarHeatmap`（数据模型另见 `java -ea -cp out org.swelement.chart.CalendarHeatmapData`）

## 点击事件（W6 批次 B）

`addCellClickListener(BiConsumer<LocalDate, Integer>)` / `removeCellClickListener(...)`：
mouseReleased 左键、无拖拽（<4px）单击<b>已绘制</b>日历格时回调 `accept(日期, 值)`。
值口径（模型 Double → 回调 Integer）：无数据/零值日回调 0（灰底格为一等公民，点击查值
语义 = 该日计数缺省 0）；有值日四舍五入取整。未来日期格（相对数据最大日期，绘制侧
不画）与格间隙/标签带不派发。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被
GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import java.time.LocalDate;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstCalendarHeatmap;

CalendarHeatmapData data = new CalendarHeatmapData();
data.put(LocalDate.of(2026, 1, 5), 3);
data.put(LocalDate.of(2026, 1, 6), 7.4);
AstCalendarHeatmap calendar = new AstCalendarHeatmap(data, LinearColorScale.blueGreenRed());
final java.util.function.BiConsumer<LocalDate, Integer> onCell =
        new java.util.function.BiConsumer<LocalDate, Integer>() {
    public void accept(LocalDate date, Integer value) {
        System.out.println("命中 " + date + " · 值 " + value);   // 7.4 → 7（四舍五入）
    }
};
calendar.addCellClickListener(onCell);   // onCell 须保持外部引用（A5 弱引用纪律）
```
