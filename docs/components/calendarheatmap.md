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
