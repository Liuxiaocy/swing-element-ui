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
| `addReferenceLine(double)` 四重载 / `clearReferenceLines()` | 参考线（AstChart 基类，见下节） |

## 参考线

横向数据坐标参考线（SPC 控制限、目标线、告警阈值）：值自动并入值域（零基线语义保留，
负参考线可拉负域）、不随缩放窗口跳动；默认主题 danger 派生色虚线（对图表表面保证 ≥3:1）
+ 右端标签，标签文字用次级文字色。仅纵向柱状图绘制参考线（横向条形值轴在 X，不适用）。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;

ChartData data = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
data.addSeries(new Series("产量", 120, 200, 150));
AstBarChart bar = new AstBarChart();
bar.setChartData(data);
bar.addReferenceLine(180d, "目标线"); // 一行接入：值并入值域，默认 danger 虚线
```

自检：`java -ea -cp out org.swelement.ui.AstBarChart`
