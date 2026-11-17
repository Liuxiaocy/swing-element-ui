# BoxPlotChart 箱线图

每类目一箱的五数统计图：须线 1px（端帽 4px）+ 箱体（Q1~Q3 系列色 alpha 0.15 填充 +
2px 描边）+ 中位线 2.5px + 异常点（r=3 空心圆）；箱宽 = 类目带宽 × 0.5，值域 =
数据全域（含异常点）±8% padding。hover 命中箱体/须线带（带宽 × 0.7 区域）显示
「最小值 / Q1 / 中位数 / Q3 / 最大值 / 异常点数」六行 tooltip。数据模型
BoxPlotData：类目 → 五数（min ≤ Q1 ≤ median ≤ Q3 ≤ max，违者抛
IllegalArgumentException）+ 异常点列表，极值含异常点。

```java
import org.swelement.chart.BoxPlotData;
import org.swelement.ui.AstBoxPlotChart;

BoxPlotData data = new BoxPlotData();
data.add("甲组", 12, 18, 25, 32, 40);
data.add("乙组", 8, 15, 22, 28, 36);
data.addOutlier("甲组", 55);
data.addOutlier("乙组", 2);
AstBoxPlotChart chart = new AstBoxPlotChart(data);
```

## BoxPlotChart 方法

| 方法 | 说明 |
|---|---|
| `AstBoxPlotChart()` / `AstBoxPlotChart(BoxPlotData)` | 构造，可直接传入数据集（默认隐藏图例） |
| `setBoxPlotData(BoxPlotData)` / `getBoxPlotData()` | 设置数据集（挂监听，变更自动过渡动画；null = 清空并解挂监听） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

## BoxPlotData 数据集

| 方法 | 说明 |
|---|---|
| `add(String category, min, q1, median, q3, max)` | 加一个类目的五数（须满足 min ≤ q1 ≤ median ≤ q3 ≤ max；同类目重复抛 IllegalArgumentException），自动通知过渡动画 |
| `addOutlier(String category, double value)` | 异常点挂到已有类目（类目未命中抛 IllegalArgumentException），自动通知 |
| `size()` / `getItem(int)` | 数量 / 按索引取 BoxItem（越界抛 IndexOutOfBoundsException） |
| `getCategories()` | 类目名不可变视图（按 add 顺序） |
| `getMin()` / `getMax()` | 全域极值（含异常点；空数据返回 0） |
| `BoxItem.getMin()/getQ1()/getMedian()/getQ3()/getMax()/getOutliers()` | 五数与异常点不可变视图读回 |

自检：`java -ea -cp out org.swelement.ui.AstBoxPlotChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元。
- 事件载荷：`ChartClickEvent#getCategory()` 命中类目（箱组）/ `getSeries()` 命中系列 /
  `getMouseEvent()` 原始鼠标事件——与 hover/tooltip 命中几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.BoxPlotData;
import org.swelement.ui.AstBoxPlotChart;
import org.swelement.ui.AstChart;

BoxPlotData data = new BoxPlotData();
data.add("甲组", 12, 18, 25, 32, 40);
AstBoxPlotChart chart = new AstBoxPlotChart(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中箱组 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```

## 样本组压缩（W16）

`static BoxPlotData fromSamples(String category, double[] samples)`——样本组工厂：对样本
（防御拷贝后）升序排序，按 **Tukey 四分位（hinges）**压缩为单类目五数箱线装入新建数据集
返回。`addSampleGroup(String, double[])`——同口径压缩入箱（可累计多组）。分位口径：
median = 全体中位数（偶数 n 取中间两值均值）；奇数 n 中位数归入两半（Q1/Q3 = 各半的
中位数）、偶数 n 对半切分。**1.5·IQR 自动异常点**：IQR = Q3 − Q1，样本低于 Q1 − 1.5·IQR
或高于 Q3 + 1.5·IQR 者进 outliers（升序）；五数 min/max 取**栅栏内（非异常）样本**的
极值（经典箱线须尖口径）。整组恰通知一次；category null/重复、samples null/空或含
NaN/±∞ 抛 IAE。

```java
import org.swelement.chart.BoxPlotData;

BoxPlotData data = BoxPlotData.fromSamples("样本组",
        new double[]{52, 60, 65, 70, 72, 75, 78, 85, 102});
BoxPlotData.BoxItem it = data.getItem(0);
it.getMin();      // -> 52.0（须尖取栅栏内极值）
it.getQ1();       // -> 65.0（Tukey hinges：下半含中位）
it.getMedian();   // -> 72.0
it.getQ3();       // -> 78.0
it.getMax();      // -> 85.0（原始 max 102 为异常点不作须尖）
it.getOutliers(); // -> [102.0]（> Q3 + 1.5·IQR = 97.5 自动检出）
```
