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

## 双 Y 轴（副轴）

多系列量纲差异大（如不良数 vs 不良率%）时共用左轴必然压扁其一。`setSeriesAxis` 把系列
逐个登记到左主轴（0，默认，未登记系列恒主轴）或右副轴（1）：副轴开启后绘图区按右轴
刻度带内层收缩（外层布局不动），副轴系列按独立值域渲染（零基线）；堆叠模式混轴时
主/副各自独立 pos/neg 累计（不同轴间不互堆）。默认未登记任何系列时渲染逐像素零变化。
副轴名称用 `setSecondaryAxisName`（null = 不显示；沿右缘旋转 +90°）。
MES 场景：产线不良数（左轴柱）× 不良率%（右轴）。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;

ChartData data = new ChartData(java.util.Arrays.asList("A线", "B线", "C线", "D线"));
data.addSeries(new Series("不良数", 32, 18, 25, 9)); // 左主轴（默认，无需登记）
Series rate = new Series("不良率", 2.4, 1.3, 1.9, 0.7);
data.addSeries(rate);
AstBarChart chart = new AstBarChart();
chart.setTitle("产线不良数 × 不良率");
chart.setChartData(data);
chart.setSeriesAxis(rate, 1);        // 按系列实例登记到右副轴；0 = 左主轴，其他值抛 IAE
chart.setSecondaryAxisName("不良率%"); // 副轴名称（null = 不显示）
```

登记按 Series 实例身份存储（系列增删/重排后不串位），也可传下标：
`setSeriesAxis(1, 1)`；`getSeriesAxis(series)` 未登记/null 返回 0。

V1 边界：横向条形图（`setHorizontal`）不支持副轴——横向模式下副轴系列按主轴渲染
（不崩，值域回全量可见）；副轴自定义值域与副轴参考线不做（`addReferenceLine` 仍只并入
左主轴域）；Scatter/BoxPlot/Candlestick 等其余直角系图未接入（基类机制已就绪，
备忘池按需追加）。

自检：`java -ea -cp out org.swelement.ui.AstBarChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 九系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元；brush 框选、
  zoomBand 缩放带、图例区命中优先（既有交互态不派发点击）。
- 事件载荷：`ChartClickEvent#getCategory()` 命中类目 / `getSeries()` 命中系列 /
  `getMouseEvent()` 原始鼠标事件（修饰键/坐标可查）——与 hover/tooltip 命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstChart;

ChartData data = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
data.addSeries(new Series("收入", 120, 200, 150));
AstBarChart chart = new AstBarChart(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中柱：类目 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```
