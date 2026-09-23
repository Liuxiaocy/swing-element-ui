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
| `addReferenceLine(double)` 四重载 / `clearReferenceLines()` | 参考线（AstChart 基类，见下节） |

## 参考线

`addReferenceLine` 系列添加横向数据坐标参考线（SPC 控制限、目标线、告警阈值）：
值自动并入 y 域（线值在数据极值之外时图仍能看到线）、不随缩放窗口跳动（始终用全量域）；
默认主题 danger 派生色虚线（1px，对图表表面保证 ≥3:1）+ 右端标签，标签文字用次级文字色，
右对齐绘图区右缘、线上方一格间距处。`getReferenceLines()` 返回只读实时视图。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData(java.util.Arrays.asList("9:00", "10:00", "11:00", "12:00", "13:00"));
data.addSeries(new Series("浓度", 0.8, 1.1, 0.9, 1.05, 0.95));
AstLineChart chart = new AstLineChart();
chart.setTitle("浓度监控");
chart.setChartData(data);
chart.addReferenceLine(1.2, "UCL"); // 上控制限：默认 danger 派生色、虚线
chart.addReferenceLine(0.4, "LCL"); // 下控制限；四重载可另指定线色/虚实
```

自检：`java -ea -cp out org.swelement.ui.AstLineChart`
