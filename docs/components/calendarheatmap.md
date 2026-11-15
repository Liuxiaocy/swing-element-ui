# CalendarHeatmap 日历热力图

GitHub 贡献图风格的日历热力图：列 = ISO 周（左→右递增）、行 = 星期一~日（上→下），
月份标签在顶部、星期标签在左侧；未来日期（相对数据最大日期）不画。数据模型
`CalendarHeatmapData` 为日期 → 值（TreeMap 有序），与 AstHeatmap 共享同一 `ColorScale`
抽象（示例采用 `LinearColorScale.blueGreenRed()` 三段线性预设）。入场 getAnimSlow() 慢档整体淡入。

**组件定位（评审轻微-8 → 已收口）**：hover 单元格描边与 Less/More 图例（评审批 D）、
tooltip 悬浮提示与 `dateAt` 位点查询（W13 终审 I-1 平移姊妹件 AstHeatmap）均已补齐；
逐格查值可悬停读提示，或经 `dateAt` 编程查询、`addCellClickListener` 回调。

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
| `setData(CalendarHeatmapData)` | 设置数据（重放入场动画；tooltip 浮层随旧数据作废即销毁） |
| `setColorScale(ColorScale)` | 更换色标（null 抛 IllegalArgumentException） |
| `setLegendEnabled(boolean)` / `isLegendEnabled()` | Less/More 图例开关（评审批 D，默认 true） |
| `setTooltipFormatter(BiFunction<LocalDate,Integer,String>)` | 定制悬浮提示文案（W13 终审 I-1）：入参 (日期, 值) 与点击回调同 Integer 口径（无数据/零值 0、有值四舍五入），返回串为整条文案；null 回默认「ISO 日期 + 取整值」双列；formatter 异常不捕获（随被平移件 AstHeatmap 口径） |
| `dateAt(Point)` | 组件坐标 → 命中日期（W13 终审 I-1 提公开，审计：点击位置查询）：网格外/格间隙/未来日期格（不画）返回 null，灰底格正常命中 |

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

## 悬浮提示与位点查询（W13 终审 I-1）

hover 日历格时在命中点右下偏移 12px 浮出提示浮层（ScreenLayer 屏幕级浮层——平移姊妹件
AstHeatmap 同款机制，不被窗口边界裁剪）：默认文案为「ISO 日期（标题列）+ 取整值（值列）」
双列；移出、更换数据（setData）、主题切换或组件离屏（removeNotify）即销毁。
`setTooltipFormatter` 可定制整条文案（null 恢复默认）；未来日期格（相对数据最大日期，
绘制侧不画）不提示——与点击派发同口径。

`dateAt(Point)` 将内部命中几何提为公开查询（审计：点击位置查询——W12-T2 AstHeatmap
cellAt 提公开同款）：返回该点命中的日期，网格外、格间隙与未来日期格返回 null，
零值/无数据灰底格正常命中。

```java
import java.awt.Point;
import java.time.LocalDate;
import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstCalendarHeatmap;

CalendarHeatmapData data = new CalendarHeatmapData();
data.put(LocalDate.of(2026, 1, 5), 3);
AstCalendarHeatmap calendar = new AstCalendarHeatmap(data, LinearColorScale.blueGreenRed());
calendar.setTooltipFormatter(new java.util.function.BiFunction<LocalDate, Integer, String>() {
    public String apply(LocalDate date, Integer value) {
        return date.getMonthValue() + "月" + date.getDayOfMonth() + "日：" + value + " 次";
    }
});
// dateAt：命中格日期；未 paint（无网格几何）或格间隙返回 null
LocalDate hit = calendar.dateAt(new Point(24, 24));
```

tooltip/dateAt 行为钉在组件自检内：⑨ 离屏文案口径（默认/定制/清除）+ ⑧ 真窗
ScreenLayer 浮层出现/移出隐藏（dispatchEvent 直派）。
