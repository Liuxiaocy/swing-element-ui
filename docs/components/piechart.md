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

## 引导线标签（默认关闭）

`setLabelEnabled(true)` 后：饼半径收缩至原值的 0.72 腾出标签带，每个可见扇区沿角分线
向外延伸引导线（外点 → 水平折点的单斜段），端点绘制「类目名 百分比」标签；同侧标签按
y 步进压缩防重叠（左右分侧）。点击标签可切换该项显隐（与图例联动）。引导线延伸长度由
`setLabelLineLength` 控制（px，钳制 [6, 40]，默认 14）。

```java
import org.swelement.ui.AstPieChart;

AstPieChart chart = new AstPieChart();
chart.setLabelEnabled(true);    // 开启引导线标签（默认关闭）
chart.setLabelLineLength(20);   // 可选：引导线延伸长度 px（钳制 6~40，默认 14）
```

## 引导线标签方法

| 方法 | 说明 |
|---|---|
| `setLabelEnabled(boolean)` / `isLabelEnabled()` | 开关引导线标签（默认 false） |
| `setLabelLineLength(int)` / `getLabelLineLength()` | 引导线延伸长度 px（钳制 6~40，默认 14） |

自检：`java -ea -cp out org.swelement.ui.AstPieChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元；图例区命中
  优先（图例点击显隐语义不派发图表点击）。
- 事件载荷（Pie 特化口径）：`getCategory()` 命中扇区序 / `getSeries()` 恒 -1（饼图单系列）/
  `getMouseEvent()` 原始鼠标事件——与 hover/tooltip 命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstPieChart;

ChartData data = new ChartData(java.util.Arrays.asList("直接访问", "邮件营销", "搜索引擎"));
data.addSeries(new Series("访问来源", 335, 310, 234));
AstPieChart chart = new AstPieChart();
chart.setChartData(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中扇区：" + e.getCategory());   // 系列槽恒 -1（单系列）
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```
