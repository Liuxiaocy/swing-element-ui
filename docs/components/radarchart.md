# RadarChart 雷达图

N 维等角雷达（N≥3），数据复用 ChartData（类目=维度、系列=对象）；同心多边形网格、
入场生长、数据过渡、hover 维度提示与图例显隐。

```java
import java.util.Arrays;
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstRadarChart;

ChartData data = new ChartData(Arrays.asList("产品", "价格", "服务", "速度"));
data.addSeries(new Series("A", 420, 300, 380, 350));
data.addSeries(new Series("B", 350, 380, 300, 400));
AstRadarChart radar = new AstRadarChart();
radar.setTitle("能力雷达");
radar.setChartData(data);
radar.setMax(500); // 可选：全局锁定值域上界
```

## RadarChart 方法

| 方法 | 说明 |
|---|---|
| `AstRadarChart()` / `AstRadarChart(ChartData)` | 构造，可直接传入数据集 |
| `setChartData(ChartData)` | 设置数据（类目≥3，不足时绘制提示文字） |
| `setMax(double)` / `clearMax()` | 锁定/恢复各维值域上界（≤0/NaN/∞ 抛 IllegalArgumentException；默认取该维可见最大值向上 nice） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

自检：`java -ea -cp out org.swelement.ui.AstRadarChart`
