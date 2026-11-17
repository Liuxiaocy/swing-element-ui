# LineChart 折线图

> 📖 方法级 API 参考（基类全家族共用）：[chart](../api/chart.md)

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

## 双 Y 轴（副轴）

多系列量纲差异大（如件数 vs 百分比）时共用左轴必然压扁其一。`setSeriesAxis` 把系列
逐个登记到左主轴（0，默认，未登记系列恒主轴）或右副轴（1）：副轴开启后绘图区按右轴
刻度带内层收缩（外层布局不动），副轴系列按独立值域渲染，缩略条同步分域；
默认未登记任何系列时渲染逐像素零变化。副轴名称用 `setSecondaryAxisName`
（null = 不显示；沿右缘旋转 +90°）。MES 场景：日产量（左轴，绝对值）× 良率%（右轴）。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData(java.util.Arrays.asList("1日", "2日", "3日", "4日", "5日"));
data.addSeries(new Series("产量", 1200, 1350, 980, 1420, 1100)); // 左主轴（默认，无需登记）
data.addSeries(new Series("良率", 98.2, 97.6, 99.1, 96.8, 98.5));
AstLineChart chart = new AstLineChart();
chart.setTitle("日产量 × 良率");
chart.setChartData(data);
chart.setSeriesAxis(1, 1);          // 系列下标 1（良率）→ 右副轴；0 = 左主轴，其他值抛 IAE
chart.setSecondaryAxisName("良率%"); // 副轴名称（null = 不显示）
```

登记按 Series 实例身份存储（系列增删/重排后不串位），也可传实例：
`setSeriesAxis(rateSeries, 1)`；`getSeriesAxis(series)` 未登记/null 返回 0。

V1 边界：副轴自定义值域与副轴参考线不做（`addReferenceLine` 仍只并入左主轴域）；
tooltip 行不加轴归属标注；Scatter/BoxPlot/Candlestick 等其余直角系图未接入
（基类机制已就绪，备忘池按需追加）。

自检：`java -ea -cp out org.swelement.ui.AstLineChart`

## 实时数据（滑动窗口追加）

MES 监控屏类场景（温度/压力/流量趋势）以固定节拍流式追加采样点：`ChartData.append`
把类目名（时间戳）与各系列值按序追加，超窗自动移除最早采样（滑动窗口，保留最新
windowSize 个；append 恰好触发一次变更通知，图表经既有监听链 tween 平滑过渡——
索引平移按原下标插值，曲线整体左移跟随）。`setWindowSize` 设置窗口上限（0 = 无限制，
默认；设置时立即裁剪且仅确有裁剪才通知，负值抛 IAE），上限持续生效于后续 append，
`clearSeries`/`setCategories` 等既有语义不变。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData();
data.addSeries(new Series("温度"));
data.addSeries(new Series("压力"));
data.setWindowSize(60); // 滑动窗口上限 60 个采样点（0 = 无限制，默认）
AstLineChart chart = new AstLineChart();
chart.setTitle("反应釜实时监控");
chart.setChartData(data);
// 业务侧节拍示意（javax.swing.Timer 回调天然在 EDT——append→变更监听→repaint 线程安全；
// 若用采集线程，须经 SwingUtilities.invokeLater 投递到 EDT 再 append）
final int[] seq = {0};
javax.swing.Timer timer = new javax.swing.Timer(40, new java.awt.event.ActionListener() {
    public void actionPerformed(java.awt.event.ActionEvent e) {
        int i = seq[0]++;
        data.append("t" + i, 80d + (i % 10), 0.4d + (i % 5) * 0.1d); // 类目名 = 时间戳
        if (seq[0] >= 100) ((javax.swing.Timer) e.getSource()).stop();
    }
});
timer.start(); // 采样定时器/节拍由业务侧控制（V1 边界：库内不做定时器与节流）
```

V1 边界：库内不做采样定时器/节流（节拍由业务控制，建议 30-50ms 一拍、一拍一个
append），不做内存预分配环形缓冲（规模以窗口上限兜底）。dataZoom 组合：窗口滑动时
缩放窗口按类目数照常换算（跟随 count 平移）；需要**锁定**观察窗请先
`setZoomEnabled(false)`（V1 口径）。

自检：`java -ea -cp out org.swelement.ui.AstLineChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族）。注册/注销：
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
import org.swelement.ui.AstChart;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData(java.util.Arrays.asList("周一", "周二", "周三"));
data.addSeries(new Series("活跃用户", 120, 200, 150));
AstLineChart chart = new AstLineChart();
chart.setChartData(data);
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中折点：类目 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```

## 轴域钉死（W16 轴范围族）

`setXRange(double min, double max)`——X 轴窗口**精确**钉死为 `[min, max)`（类目指数单位，
排他）。**钉死域为 dataZoom 分数基准**：缩放窗口 = 钉死域起点 + 分数 × 钉死域宽度（先设
范围后开 zoom 语义自洽；关闭 zoom 不清窗口状态）；窗外类目不绘线、不绘标签、不参与
hover/刷选；min/max 超出类目范围时钳到 [0, 类目数]（完全越界为空窗，渲染与交互安全）。
`setYRange(double min, double max)`——主轴值域**精确**钉死 `[min, max]`（取代极值统计、
参考线折叠与 ±8% padding；**钉死域与 niceTicks = 精确**不复对首末刻度；Y 仅主轴，副轴
独立派生域不涉）。两口均无解除门面——钉死随实例生命周期持续，恢复 auto 派生请新建实例
（Bar 同族以 `setAutoRange()` 解除；解除口已登记长尾候选）。非有限值或 min ≥ max 抛 IAE。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstLineChart;

ChartData data = new ChartData(java.util.Arrays.asList(
        "一月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月"));
data.addSeries(new Series("销量", 82, 78, 90, 86, 95, 102, 118, 112, 96, 88));
AstLineChart chart = new AstLineChart(data);
chart.setXRange(4, 9);     // X 窗口精确 [4,9)——仅五月..九月带位（dataZoom 分数以此为基准）
chart.setYRange(0, 150);   // 值域精确 [0,150]——不复对 nice 首末刻度
// 无解除口：恢复 auto 派生请新建实例（钉死随实例生命周期持续）
```
