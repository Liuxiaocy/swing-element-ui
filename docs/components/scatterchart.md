# ScatterChart 散点图

XY 双值轴散点图（nice 刻度 + 横竖网格、系列色实心点、hover 最近点提示、图例显隐），
可选气泡模式（第三维 size → 半径）。数据模型 XYSeries/XYChartData：
每点 `double[]{x, y}` 或 `double[]{x, y, size}`，非有限值（NaN/±∞）点跳过绘制与命中。

```java
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstScatterChart;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}));
data.addXYSeries(new XYSeries("B", new double[]{15, 30, 5}, new double[]{35, 10, 2}));
AstScatterChart scatter = new AstScatterChart();
scatter.setTitle("销售分布");
scatter.setXYData(data);
scatter.setBubbleEnabled(true);       // 可选：第三维 size → 气泡
scatter.setAxisNames("广告投入", "销量");   // 轴名称（AstChart 基类）
```

## ScatterChart 方法

| 方法 | 说明 |
|---|---|
| `AstScatterChart()` / `AstScatterChart(XYChartData)` | 构造，可直接传入数据集 |
| `setXYData(XYChartData)` | 设置数据（null = 清空并解挂变更监听） |
| `setBubbleEnabled(boolean)` / `isBubbleEnabled()` | 气泡模式开关（默认 false；size → 半径 4~14 线性映射） |
| `setAxisNames(String x, String y)` | 轴名称，继承 AstChart 基类（null = 该轴不显示；Y 名旋转 90° 绘制） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

自检：`java -ea -cp out org.swelement.ui.AstScatterChart`
