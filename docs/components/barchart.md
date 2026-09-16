# BarChart 柱状图

分组/堆叠/横向条形柱状图，支持负值（零基线）、入场生长动画、数据过渡动画、
hover 提示与图例点击显隐。颜色取自主题图表色板。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;

ChartData data = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
data.addSeries(new Series("收入", 120, 200, 150));
data.addSeries(new Series("支出", 90, 130, 110));
AstBarChart chart = new AstBarChart();
chart.setTitle("月度收支");
chart.setChartData(data);
chart.setStacked(false);   // true = 堆叠柱状图
chart.setHorizontal(false); // true = 横向条形图
```

## BarChart 方法

| 方法 | 说明 |
|---|---|
| `AstBarChart()` / `AstBarChart(ChartData)` | 构造，可直接传入数据集 |
| `setChartData(ChartData)` | 设置数据集（挂监听，变更自动过渡动画） |
| `setTitle(String)` | 标题（null 无标题） |
| `setLegendVisible(boolean)` | 图例显隐 |
| `setStacked(boolean)` / `isStacked()` | 堆叠模式（默认 false） |
| `setHorizontal(boolean)` / `isHorizontal()` | 横向条形（默认 false） |

自检：`java -ea -cp out org.swelement.ui.AstBarChart`
