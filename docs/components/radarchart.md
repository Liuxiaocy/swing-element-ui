# RadarChart 雷达图

N 维等角雷达（N≥3），数据复用 ChartData（类目=维度、系列=对象）；同心多边形网格
（borderBase 一档深灰，比轴线更明显）、入场生长、数据过渡、hover 维度提示与图例显隐；
hover 维度时该轴线加亮为 borderBase 作查看点位辅助线（配合 tooltip 与系列色点标记）。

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

## 负值语义（V6 定案）

负值维度按 0 绘制（钳圆心）且 tooltip 显示 0——与饼图/漏斗的 clamp-0 策略同族；负值不参与值域计算。该语义自 V1 起即为本组件行为，V6 正式定案。
