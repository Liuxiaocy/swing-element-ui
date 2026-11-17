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

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元；图例区命中
  优先（图例点击显隐语义不派发图表点击）。
- 事件载荷：`ChartClickEvent#getCategory()` 命中维度（类目）/ `getSeries()` 命中系列 /
  `getMouseEvent()` 原始鼠标事件——与 hover/tooltip 命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstChart;
import org.swelement.ui.AstRadarChart;

ChartData data = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
data.addSeries(new Series("A", 420, 300, 380, 350));
AstRadarChart radar = new AstRadarChart();
radar.setChartData(data);
radar.setMax(500);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中维度 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
radar.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```

## 分维值域上界（W16）

`setMax(int dim, double max)`——仅锁定第 `dim` 维的值域上界，其余维度不受影响。
**覆盖语义（显式优先三级）**：分维显式（本方法）> 全局锁定（`setMax(double)`）> 按数据
自适应 nice——该维设过分维值后全局与自适应均被覆盖；`clearMax(int dim)` 恢复该维回落
全局/自适应（`clearMax()` 无参版清全局，两通道互不牵连）。校验对齐全局版：NaN/≤0/±∞
抛 IAE；dim 越界（负数，或数据在位时 ≥ 类目数）抛 IndexOutOfBoundsException（dim 与值
同时非法先报 dim）；失败不改任何状态。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstRadarChart;

ChartData data = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
data.addSeries(new Series("A", 90, 75, 85, 80));
AstRadarChart chart = new AstRadarChart(data);
chart.setMax(100);         // 全局锁定各维上界 100
chart.setMax(0, 60);       // 仅第 0 维（产品）上界 60——显式优先级覆盖全局
chart.clearMax(0);         // 第 0 维回落全局 100
```
