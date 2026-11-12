# AstChart 基类方法参考（API）

> 全部图型（Line/Bar/Pie/Scatter/BoxPlot/Candlestick/Gantt/Treemap/Sankey/
> 日历热力等）共享的基类能力。图型特有方法见各组件页。

## 数据与系列

| 方法 | 语义与边界 |
|---|---|
| `setChartData(ChartData)` / `getChartData()` | 整表替换（原样返回，可能 null）。触发监听链（tween + repaint 恰好一次） |
| `setSeriesVisible(int idx, boolean)` / `isSeriesVisible(int)`（批二） | 数据层 `Series.setVisible` 的组件门面；渲染/命中/图例全链按可见性过滤。越界 IAE；无数据 IAE |
| `appendData(String category, double... values)`（批三） | 转发 `ChartData.append`：类目 + 各系列对位值，增量尾部追加（免整表重建）+ 超窗裁剪（`setWindowSize(max)`）。值数 ≠ 系列数 IAE；无数据 IAE。**例外（W7 批次 B）**：`AstControlChart` 覆写为恒抛 `UnsupportedOperationException`——该组件不走类目数据模型（直改 ChartData 绕过 rebuild 会致控制限缓存失真），请用 `appendSample(double)`（见控制图页） |

**ChartData 侧对偶 API**：`addSeries` / `removeSeries` / `append(category,
values...)` / `setWindowSize`（实时流保留最新 N 点）——图内通道与门面通道同源。

## 视觉

| 方法 | 语义与边界 |
|---|---|
| `setPalette(Color...)` / `clearPalette` / `isPaletteOverridden` | 组件级色板覆写。三级优先：Series.setOverrideColor（数据级）> 组件级 > 主题默认表。槽位 = 系列绝对序，超槽循环取模；主题热切后覆写仍生效 |
| `setTitle(String)` | 标题行（null 回收布局） |
| `setSmooth` / `setArea`（折线族） | 曲线平滑 / 面积填充 |
| `setCrosshairEnabled(boolean)` | 轴指针（{4,3} 虚线，textSecondary）；AstBarChart 默认开 |

## tooltip 与交互（批三）

| 方法 | 语义与边界 |
|---|---|
| `setTooltipFormatter(Function<HoverInfo, List<TipRow>>)` / `setTooltipFormatter(null)` | **tooltip 数据行定制**：命中图元时以 formatter 产出替换图型默认行（标题保留默认）；返回 null/空列表 = 隐藏数据行。替换点在 TipPanel 构造前统一收敛（`effectiveTipRows`），两处构造点共用。null 清除恢复默认 |
| 图例点击切换系列 | 内置（`legendItems` 的 onToggle → toggleSeries），无开关 API——盘点笔误更正记录 |
| zoom 框选 | 基类协议 + 子类 `hitTestBrush`/`brushPoints` 实现 |

**HoverInfo** 结构：`category`（类目索引）/ `series`（命中系列索引）/
`tipTitle`（空串 = 无标题行）/ `tipRows`（色点 + 名称 + 值行列表）——formatter
以 HoverInfo 为输入，可读命中上下文做行定制。

## 线程口径

所有 setter EDT 调用；`appendData` 内部 `fireChanged` 驱动监听链（tween +
repaint 恰好一次），非 EDT 调用请自行 invokeLater。

## 交叉引用

- 引擎机制（Scale 抽象 / 分层渲染 / 单帧 memo / hover 管道）→
  [图表引擎](../deep-dive/chart-engine.md)
- 各图型特有视觉（K 线影线 / Sankey 带宽 / 日历月份布局）→ 各组件页
