# PieChart 饼图

饼图/环形图。数据取第一个系列的值为各项值、类目名为各项名；扇区色按类目序
取主题图表色板；图例为类目项，可逐项点击开关（至少保留一项）。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstPieChart;

ChartData data = new ChartData(java.util.Arrays.asList("直接访问", "邮件营销", "搜索引擎"));
data.addSeries(new Series("访问来源", 335, 310, 234));
AstPieChart chart = new AstPieChart();
chart.setTitle("访问来源");
chart.setChartData(data);
chart.setDonut(true);      // true = 环形图
chart.setDonutRatio(0.6f); // 环形内径占比（钳制 0~0.9，默认 0.6）
```

## PieChart 方法

| 方法 | 说明 |
|---|---|
| `AstPieChart()` / `AstPieChart(ChartData)` | 构造，可直接传入数据集 |
| `setChartData(ChartData)` | 设置数据集（取第一个系列为各项值） |
| `setTitle(String)` | 标题（null 无标题） |
| `setLegendVisible(boolean)` | 图例显隐（图例为类目项，逐项开关） |
| `setDonut(boolean)` / `isDonut()` | 环形模式（默认 false） |
| `setDonutRatio(float)` / `getDonutRatio()` | 环形内径占比（钳制 0~0.9，默认 0.6） |

自检：`java -ea -cp out org.swelement.ui.AstPieChart`
