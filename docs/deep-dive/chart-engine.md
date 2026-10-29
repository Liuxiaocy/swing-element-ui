# 图表引擎

## 绘制管线

```
AstChart.paintComponent(g)
  ├── computeLayout() → plot: Rectangle
  ├── paintPlot(g2, plot, enterP, tweenP)   ← 子类覆写
  ├── paintCrosshair(g2, plot)              ← F7-c 基类
  ├── paintZoomBand(g2)                     ← dataZoom 滑块
  └── paintBrushSelection(g2)               ← 框选选区
```

## Scale 抽象

```
Scale (interface)
  ├── LinearScale   — 数值轴（niceTicks 刻度）
  └── CategoryScale — 类目轴（bandCenter / bandExtent）
```

## 分层渲染优化

| 层 | 内容 | 缓存 |
|---|---|---|
| 静态 | 轴线/网格线/滑块轨道 | 离屏 BufferedImage，键不变帧 blit |
| 动态 | 数据系列/文字/hover/brush | 每帧直绘 |

实证依据：几何 blit 逐位一致；文字 AA 因 LCD 子像素合成不可缓存。

## 交互能力

| 能力 | API | 支持图型 |
|---|---|---|
| dataZoom | `setZoomEnabled(true)` | 折线/散点/K线/瀑布/箱线 |
| Brush | `setBrushEnabled(true)` | 全部 |
| Crosshair | `setCrosshairEnabled(true)` | 全部（柱状默认开） |
| 导出 | `ChartExportUtil.writePNG()` | 全部 |
