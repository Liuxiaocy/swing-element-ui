# 图表引擎：Scale 抽象、分层渲染与 tooltip 管道

> 本文剖析图表族（AstChart 基类 + Line/Bar/Pie/Scatter/BoxPlot/Candlestick/
> Gantt/Treemap/Sankey/日历热力等十余图型）的公共引擎。核心问题：十余种
> 图型如何共享一套坐标轴/hover/图例/zoom 基础设施而不互相污染。

## 1. Scale 抽象：值 → 像素的唯一通道

```java
public interface Scale {
    double normalize(double v);   // 值 → [0,1]，越界钳制，NaN→0.5，退化域→0.5
}
```

所有图型的坐标换算都收敛到 normalize 的 [0,1] 语义，再乘以 plot 区域宽高
——「值到像素」没有第二套公式。边界语义三个判定值得展开：

- **NaN → 0.5**：空缺值落中点而非抛错（热力图空格、折线断点的承载方式；
  批二十一复审统一，Log/Quantile 色标同款）
- **退化域 → 0.5**：max−min < 1e-12（全系列同值）时恒中点——避免除零
- **越界钳制**：轴外值不产生屏外坐标（配合 formatter 的步长感知格式化：
  `formatTick(v, step)` 整数步长无小数、0.2 步长一位小数——刻度文本与
  步长语义绑定）

## 2. 分层渲染与单帧 memo

一次 paint 的调用链：`axisInsets`（测轴带）→ domain 快照 → `paintSeries`
（图元）→ 轴/网格/图例。批 2026-09-29 的性能修复把这条链上的**重复计算**
收敛为单帧 memo（AstChart:895 注释）：

- 一次 paint 内 axisInsets → domain 与 paintPlot / paintZoomThumb 各取
  一次快照（此前 2-3 次全量拆箱拷贝）
- `visibleSeries()` 与 paintSeries 同序——hover 命中、图例、tooltip 三处
  消费同一可见序，索引语义不会漂移

绘制顺序（paintPlotLayers）：plot 图元 → crosshair 轴指针（{4,3} 虚线，
F7-c 下沉基类后 AstBarChart 默认开）→ zoomBand 框选带 → 冻结覆盖层。
**分层顺序即 z 序契约**：线在图元之上、滑块带之下。

## 3. hover → tooltip 管道

```
mouseMoved → locateHover(px,py) → HoverInfo{category, series, tipTitle, tipRows}
           → showChartTip(带 ScreenLayer 跟随 + 16ms move 定时器平滑趋近)
```

三个设计点：

1. **locateHover 是子类唯一职责**——基类不知道图元形状，只知道 HoverInfo
   结构；tooltip 面板（ScreenLayer 逐像素透明浮层）完全通用
2. **离开宽限期**：鼠标移出图元不立即消失（scheduleTipHide）——抖动鼠标
   不会闪灭
3. **formatter 钩子**（批三 `setTooltipFormatter`）：HoverInfo → TipRow 列表
   的替换点在 TipPanel 构造前统一收敛（`effectiveTipRows` 两处构造点共用
   一个函数），formatter 返回 null/空 = 隐藏数据行

## 4. 交互能力矩阵（基类下沉 vs 子类特有）

| 能力 | 层 | 说明 |
|---|---|---|
| crosshair 轴指针 | 基类（F7-c） | `setCrosshairEnabled(true)`；AstBarChart 默认开 |
| zoom 框选 | 基类协议 + 子类实现 | `hitTestBrush`/`brushPoints` 两个抽象点（散点=点索引、折线=类目索引） |
| 系列显隐 | 数据层 Series.visible + 基类门面 | `setSeriesVisible(idx,b)`；图例点击切换内置（legendItems 的 onToggle → toggleSeries） |
| appendData 实时流 | ChartData.append | 增量尾部追加（Series 包私有 appendValue 免全量重建）+ 超窗裁剪 setWindowSize |
| 副轴 | 内层收缩协议 | 外层 plot 不动，带宽收缩由子类 paintPlot 承载（paintYAxis 与 paintSecondaryYAxis 共享绘制） |

## 5. 色板三级优先

```
Series.setOverrideColor（数据级）> chart.setPalette(...)（组件级）> 主题默认表
```

组件级色板槽位语义 = 系列绝对序，超槽位循环取模；主题热切后覆写仍生效
（覆写存组件字段而非主题派生）。effectiveColor 是唯一解析点。

## 6. 不变式清单

| 不变式 | 锚 |
|---|---|
| 值→像素唯一经 Scale.normalize | 各图型 paintPlot |
| NaN/退化域 → 0.5 | LinearScale.normalize（Log/Quantile 同口径） |
| 可见系列序 = paintSeries 序 = 图例序 | visibleSeries 单帧 memo |
| tooltip 行经 effectiveTipRows 单点 | setTooltipFormatter |
| append 后监听链恰好一次 fireChanged | ChartData.append javadoc + 自检双路径比对 |

## 7. 小结

图表引擎的复杂度控制靠「抽象点最小化」：子类只实现 paintPlot / locateHover /
axisInsets 三个点，其余（轴、图例、hover 管道、tooltip 面板、crosshair、
zoom 协议、色板）全部基座化。新增一个图型的成本是「画图元 + 定义命中」，
而不是「重新实现一遍图表」。
