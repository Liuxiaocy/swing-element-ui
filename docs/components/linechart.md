# LineChart 折线图

直线/平滑曲线/面积填充三态可叠加的折线图；空缺值（null）断线不跨连，
值域不强制零基线；入场自左向右揭示、数据变更平滑过渡，hover 显示各系列数据点。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData(java.util.Arrays.asList("周一", "周二", "周三", "周四", "周五"));
data.addSeries(new Series("活跃用户", 120, 200, 150, 80, 270));
AstLineChart chart = new AstLineChart();
chart.setTitle("本周活跃用户");
chart.setChartData(data);
chart.setSmooth(true); // true = 平滑曲线（二次贝塞尔中点法）
chart.setArea(true);   // true = 面积填充（系列色 15% alpha）
```

## LineChart 方法

| 方法 | 说明 |
|---|---|
| `AstLineChart()` / `AstLineChart(ChartData)` | 构造，可直接传入数据集 |
| `setChartData(ChartData)` | 设置数据集（挂监听，变更自动过渡动画） |
| `setTitle(String)` | 标题（null 无标题） |
| `setLegendVisible(boolean)` | 图例显隐 |
| `setSmooth(boolean)` / `isSmooth()` | 平滑曲线（默认 false，直线） |
| `setArea(boolean)` / `isArea()` | 面积填充（默认 false） |

自检：`java -ea -cp out org.swelement.ui.AstLineChart`
