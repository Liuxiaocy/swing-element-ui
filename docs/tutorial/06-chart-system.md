# 第 6 章：图表系统

> ⏱ 25 分钟 · 先修：第 3 章

## 这章你将学到

- 21 种图表的使用
- Scale / dataZoom / Brush / Crosshair

---

## 6.1 基础图表

```java
ChartData data = new ChartData();
data.setCategories(java.util.Arrays.asList("1月", "2月", "3月"));
data.addSeries(new org.swelement.chart.Series("产量", 120, 150, 180));
AstBarChart chart = new AstBarChart();
chart.setChartData(data);
```

## 6.2 交互能力

```java
chart.setZoomEnabled(true);      // dataZoom 滑块（折线/散点/K线/瀑布/箱线）
chart.setBrushEnabled(true);    // 框选刷选
chart.addBrushListener((indices, points) -> {
    System.out.println("选中 " + indices.length + " 个点");
});
chart.setCrosshairEnabled(true); // hover 十字虚线（柱状默认开）
```

## 6.3 工业图表

```java
// SPC 控制图
AstControlChart spc = new AstControlChart();
spc.setData(values);   // 自动计算 CL/UCL/LCL + Nelson 判异

// K 线
CandleData candles = new CandleData();
candles.add(new Candle(open, high, low, close));
AstCandlestickChart kline = new AstCandlestickChart();
kline.setCandleData(candles);
```

## 6.4 导出

```java
ChartExportUtil.writePNG(chart, file, 2, null);   // 2× 分辨率 PNG
```

## 交互增补（2026-11 批二/批三）

```java
import org.swelement.ui.AstChart;
import org.swelement.ui.AstLineChart;
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import java.util.Arrays;

ChartData data = new ChartData(Arrays.asList("t0", "t1"));
data.addSeries(new Series("S1", 1.0, 2.0));
AstLineChart chart = new AstLineChart(data);

chart.setSeriesVisible(0, false);          // 系列显隐（图例点击切换本就内置——此为程序口）
chart.setTooltipFormatter(h ->             // tooltip 数据行定制（单位附加/格式化）
        Arrays.asList(new AstChart.TipRow(java.awt.Color.RED, "定制", "9")));
chart.appendData("t2", 3.5);               // 实时流追加（ChartData.append 门面，超窗裁剪内置）
```

---


---

## 下一章

### 深入阅读

Scale 抽象、分层渲染与单帧 memo、hover→tooltip 管道、色板三级优先 →
[图表引擎](../deep-dive/chart-engine.md)

---

→ [第 7 章：聚合业务件](07-business.md)
