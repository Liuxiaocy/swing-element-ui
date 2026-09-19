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
