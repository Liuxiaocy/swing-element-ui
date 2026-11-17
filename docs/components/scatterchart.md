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
| `setSeriesAxis(XYSeries, int)` / `getSeriesAxis(XYSeries)` | 系列值轴登记：0=左主轴（默认）/1=右副轴；按 XYSeries 实例身份存储，add/remove 不串位；axis ∉ {0,1} 或系列 null 抛 IllegalArgumentException（见下节） |
| `setSecondaryAxisName(String)` / `getSecondaryAxisName()` | 副轴名称（null = 不显示，默认 null），继承 AstChart 基类；沿右缘旋转 +90° |
| `setAxisNames(String x, String y)` | 轴名称，继承 AstChart 基类（null = 该轴不显示；Y 名旋转 90° 绘制） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |
| `addReferenceLine(double)` 四重载 / `clearReferenceLines()` | 参考线（AstChart 基类，见下节） |

## 双 Y 轴

量纲差异大的两列 y 值（如产量 + 良率%）可分挂左右两根值轴：`setSeriesAxis(series, 1)`
把系列登记到右副轴（0 = 左主轴，默认），`setSecondaryAxisName` 为右轴加名称。
登记按 XYSeries 实例身份存储（系列增删/重排不串位）；axis 传其他值或系列为 null
抛 IllegalArgumentException（消息附违规值）。

副轴开启（存在可见副轴系列）时：外层绘图区不动、内层收缩一个右轴带宽，右缘出现
轴线/刻度/可选名称；主轴域 = 主轴可见系列 y 极值 ±8%，副轴域 = 副轴可见系列 y 极值
±8%（均不强制 0 基线）；参考线只并入主轴域。hover 与框选刷选按内层矩形与各自分域
命中；隐藏全部副轴系列后自动回落单轴（渲染逐值同旧）。

```java
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstScatterChart;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("产量", new double[]{1, 100}, new double[]{2, 800}, new double[]{3, 650}));
data.addXYSeries(new XYSeries("良率", new double[]{1, 92}, new double[]{2, 95}, new double[]{3, 89}));
AstScatterChart scatter = new AstScatterChart(data);
scatter.setSeriesAxis(data.getXYSeries().get(1), 1); // 良率 → 右副轴（0 = 左主轴，默认）
scatter.setSecondaryAxisName("良率%");               // 沿右缘旋转 +90°（AstChart 基类）
scatter.setAxisNames("月份", "产量");
```

## 参考线

横向数据坐标参考线（SPC 控制限、目标线、告警阈值）：值自动并入 y 域（x 域不受影响）、
不随缩放窗口跳动；默认主题 danger 派生色虚线（对图表表面保证 ≥3:1）+ 右端标签，
标签文字用次级文字色。

```java
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstScatterChart;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
AstScatterChart scatter = new AstScatterChart();
scatter.setXYData(data);
scatter.addReferenceLine(28d, "告警上限"); // 一行接入：值并入 y 域，默认 danger 虚线
```

自检：`java -ea -cp out org.swelement.ui.AstScatterChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元；brush 框选
  （setBrushEnabled 开启时）优先，拖选路径不派发点击。
- 事件载荷（Scatter 特化口径）：`getCategory()` = 命中点在系列内的索引 /
  `getSeries()` = XYSeries 全量绝对索引 / `getMouseEvent()` 原始鼠标事件——与 hover/tooltip
  命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstScatterChart;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}));
AstScatterChart scatter = new AstScatterChart();
scatter.setXYData(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中点：系列内序 " + e.getCategory() + " · 系列绝对序 " + e.getSeries());
    }
};
scatter.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```

## 轴域钉死与实时流/显隐门面（W16）

`setXRange(double, double)` / `setYRange(double, double)`——X/Y 域**精确**钉死（数据坐标
单位，取代可见点极值派生；Y 仅主轴；无解除口，恢复 auto 请新建实例）。钉死域外点不绘制、
不命中、不参与刷选（dataZoom 窗口过滤同源既有口径）。

`appendPoint(int series, double x, double y)`——向指定系列追加一个数据点（实时流门面）：
走 `XYSeries` 点集写入通道并**触发 `XYChartData` 变更通知**——tween 入场（新点直接落
终值）与重绘免调用方手动 `fireChanged()`；非有限值按既有口径跳过绘制与命中；dataZoom
窗口外新点不绘制/不命中。系列越界抛 IndexOutOfBoundsException。

`setXYSeriesVisible(int idx, boolean visible)`——XY 系列显隐**纯门面**：直写
`XYSeries.setVisible` 状态源，渲染/命中/图例全链过滤；**无「至少一个可见」守卫**
（图例点击通道保留守卫）。
**行为变化（随 W16 CHANGELOG 声明）**：基类 `setSeriesVisible` 对散点恒抛
`no chart data`（散点走 XYChartData、基类 data 恒 null）——本门面使组件级系列显隐对
散点可用。

```java
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;
import org.swelement.ui.AstScatterChart;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
AstScatterChart chart = new AstScatterChart(data);
chart.appendPoint(0, 45, 30);
chart.getXYData().getXYSeries().get(0).getPoints().size();   // -> 4（追加点已入点集并触发重绘）
chart.setXYSeriesVisible(0, false);
chart.getXYData().getXYSeries().get(0).isVisible();          // -> false（渲染/命中/图例全链隐藏）
chart.setXYSeriesVisible(0, true);                           // 恢复显示
chart.setXRange(5, 40);                                      // X 域精确钉死（无解除口）
```
