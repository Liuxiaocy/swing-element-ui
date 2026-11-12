# WaterfallChart 瀑布图

增量分解图：取第一个可见系列的值为各项增量、类目名为各项名，running 累计画浮动柱
（正项柱体 [run, run+v]、负项 [run+v, run]，负值合法是「减少」语义，不跳过）；
柱间连接虚线（合计柱/缺失项断链），柱色 = 增/减色（CHINA 增=danger、减=success，
与 K 线红涨绿跌同构，`setColorMode` 共用 ColorMode 枚举）。合计柱经 `setTotalItem`
标记：按绝对高度 [0, v] 绘制、不推进累计，色取色板按项序。hover 命中显示
「项名 / 增量 / 当前累计」tooltip。数据复用基类 ChartData/Series。

```java
import java.util.Arrays;

import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstWaterfallChart;

ChartData data = new ChartData(Arrays.asList("一季度", "二季度", "三季度", "四季度", "全年"));
data.addSeries(new Series("增减", 120, 80, -40, 60, 220));
AstWaterfallChart chart = new AstWaterfallChart(data);
chart.setTotalItem(4); // 末项为合计柱（绝对值）
```

## WaterfallChart 方法

| 方法 | 说明 |
|---|---|
| `AstWaterfallChart()` / `AstWaterfallChart(ChartData)` | 构造，可直接传入数据集（默认隐藏图例） |
| `setTotalItem(int)` / `getTotalItem()` | 标记合计柱索引（默认 -1 = 无）；越界（< -1 或 ≥ 类目数）抛 IllegalArgumentException |
| `setColorMode(ColorMode)` / `getColorMode()` | 增/减配色模式：`ColorMode.CHINA` 增=danger、减=success（默认）/ `ColorMode.INTERNATIONAL` 反之；null 回退 CHINA |
| `setChartData(ChartData)` / `getChartData()` | 同 AstChart 基类（第一可见系列为增量值） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

自检：`java -ea -cp out org.swelement.ui.AstWaterfallChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元。
- 事件载荷：`ChartClickEvent#getCategory()` 命中类目（增减项/合计柱）/ `getSeries()` 命中
  系列 / `getMouseEvent()` 原始鼠标事件——与 hover/tooltip 命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstWaterfallChart;

ChartData data = new ChartData(java.util.Arrays.asList("一季度", "二季度", "全年"));
data.addSeries(new Series("增减", 120, 80, 200));
AstWaterfallChart chart = new AstWaterfallChart(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中瀑布柱：类目 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```
