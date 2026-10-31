# 第 6 章：图表系统

> ⏱ 25 分钟 · 先修：第 3 章

## 这章你将学到

- 21 种图表的使用
- Scale / dataZoom / Brush / Crosshair

---

## 6.1 基础图表

```java
ChartData data = new ChartData();
data.addCategory("1月", "2月", "3月");
data.addSeries("产量", 120, 150, 180);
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

---

## 下一章

→ [第 7 章：聚合业务件](07-business.md)
