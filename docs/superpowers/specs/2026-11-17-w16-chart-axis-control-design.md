# 长尾 Wave 16：图表轴与状态控制收尾 设计

- **日期**：2026-11-17
- **状态**：已批准（两节设计均经用户确认；五处关键契约裁定随本 spec 落定）
- **来源**：长尾六波分解（2026-11-14 批准）+W16 核实普查（2026-11-17，32 组件级 API/16 候选：缺失 14 行+部分 3 行+已在 1 行）
- **分支**：`feat/w16-chart-axis-control`（自 main@00cd707）
- **性质**：新增图表轴与状态控制域 API 族——交互风险最高波（轴×dataZoom/固定限×Nelson/refresh×点击命中态）

## 1. 轴范围族（5 API/3 组件）

| 组件 | API | 契约裁定 |
|---|---|---|
| AstBarChart | `setYRange(min,max)/setAutoRange()` | 「YRange」=值域语义（horizontal 模式值轴是 X——javadoc 写死）；只锚主轴（副轴 secDm 独立域不涉）；**钉死域与 niceTicks=精确**（不复对 nice）；setAutoRange=清除恢复派生；堆叠 pos/neg 累计域被钉死域取代 |
| AstLineChart | `setXRange(min,max)/setYRange(min,max)` | **setXRange 钉死域为 dataZoom 分数基准**（zoom 窗口相对钉死域——先设范围后开 zoom 语义自洽）；关闭 zoom 不清窗口状态（模型独立 :686 既有）；Y 轴仅主轴 |
| AstScatterChart | 同款 setXRange/setYRange | zoom 窗口外点不命中/选区索引保持全量绝对（:609/:880-931 已钉死口径勿破坏） |

钉：设域后渲染断言+setAutoRange 恢复派生钉+zoom×固定域组合钉。

## 2. PieChart 显隐高亮 + Scatter 补口（4 API/2 组件）

| 组件 | API | 契约裁定 |
|---|---|---|
| AstPieChart | `setSliceVisible(int,boolean)/isSliceVisible(int)`·`setHighlightedSlice(int)` | setSliceVisible=私有 toggleItem（:448）的公开门面（同一状态源）；「至少一个可见」守卫沿用；setHighlightedSlice=hover（:512）之外持久态（**高亮优先于 hover** javadoc 写死） |
| AstScatterChart | `appendPoint(int series,double x,double y)`（XYSeries.addPoint 私有 :49 公开化——触发 XYChartData dataListener :115 重绘+入场）·`setXYSeriesVisible(int,boolean)` | 纯门面——XYSeries.setVisible 已公开全链过滤（:183/:252）；**基类 setSeriesVisible 对 scatter 抛 no chart data 的门面可用化（行为变化随 T7 CHANGELOG）**；zoom 窗口外点不命中既有口径不变 |

钉：显隐与图例/标签点击三源一致钉；高亮与 hover 并存钉；appendPoint 后重绘+入场动画钉。

## 3. ControlChart 固定限+监听（2 API，设计最重）

| API | 契约裁定 |
|---|---|
| `setControlLimitsFixed(double cl,double ucl,double lcl)` | 三参全固定（精确值）；**σ 反推=(UCL−CL)/3**（Nelson 规则 :607 吃 σ 保判异可用）；**仅 I 模式**（子组 X̄-R 模式调用 IAE——javadoc 写死）；getControlLimits :331 回传 fixed 值；**appendSample 滚动窗口下限不随 rebuild 重算**（限固定、数据滚动） |
| `clearControlLimitsFixed()` | 恢复派生（rebuild 重算） |
| `addViolationListener(Consumer<List<Integer>>)` | A5 四件套——appendSample/setSamples 判异后派发违例索引快照 |

钉：fixed 后 getControlLimits==fixed+appendSample 不重算钉+σ 反推判异钉+子组 IAE 钉+监听钉；变异落盘（删 fixed 压制→重算钉红）。

## 4. 杂项九组件（~16 API）

| 组件 | API | 要点 |
|---|---|---|
| CandleData | `append(Candle)`·`removeOldest()` | **类目同步契约**：append 同步新增类目名/removeOldest 同步移除首类目——两列表长度耦合 javadoc 写死 |
| Funnel | `setPalette(Color...)` | 自建覆写字段（非 AstChart）——updateTheme :271 重解析**保留覆写**；AA 逐槽位断言 |
| RadarChart | `setMax(int dim,double max)` | 分维覆盖全局（显式优先/未设走全局——单源 axisMaxForTest 保持）；NaN/≤0 IAE 对齐全局；类注释 :20 随改 |
| Sankey | `refresh()`+自动订阅 SankeyData.addListener（:125 已在未被订阅） | 惰性失效布局缓存+**单次 repaint 合并去抖**；重排后 W6 点击命中态随新布局（lastLayout 同步重建 javadoc 写死） |
| Sparkline | `setValueRange(min,max)/clearValueRange()` | **BAR 零基线钳画布**（固定域不含 0 时 zeroY 钳内）；越界值钳画布；全等值守防改用域宽 |
| Heatmap | `setValueRange/clearValueRange()`·`setValueFormatter(Function)` | 固定域同时驱动**着色+色条 min/max 标注**（同源一致性）；formatter 作用 tooltip+色条；W10 setValue「重归一」注释固定域下更新 |
| Treemap | `addDrillListener`·`getCurrentNode()`/`getDrillPath()`/`canDrillUp()` | A5——三触发路径全覆盖（叶点击 :188/drillDown/drillUp）；getDrillPath=children 下标链；setChartData 换根**不派发**（javadoc 写死） |
| QrCode | `static requiredVersion(String content,int ecLevel)` | **EC 入签名**（版本容量依赖 EC+mode——与 canEncode 默认 EC 的口径差 javadoc 写死） |
| BoxPlotData | `fromSamples(String,double[])`·`addSampleGroup(String,double[])` | Tukey 四分位（定义 javadoc 写死）+**1.5·IQR 自动异常点**；样本→五数压缩 |

钉：逐件行为钉+边界；交互钉 dispatchEvent 直派口径；变异落盘（删 Sankey 去抖→合并钉红或增删多变异单 repaint 钉红）。

## 5. 交付面

demo 各件并入既有页一景（强持有+i18n 四源）；docs 图表域 ≈16 篇方法节（实际篇名；示例真编译+注释值实跑核对）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目（**一处行为变化声明：Scatter setXYSeriesVisible 门面可用化**）。

## 6. 任务分组（5 个）

T1＝轴范围族（Bar/Line/Scatter）；T2＝Pie 显隐高亮+Scatter appendPoint·setXYSeriesVisible；T3＝ControlChart 固定限+监听；T4＝杂项九组件；T5＝交付面。

## 7. 不做

Candlestick 点击回传 OHLC 增强（W6 评审独立项——留长尾）；Pie 高亮动画通道（静态高亮足）；轴范围持久化/序列化。

## 8. 兼容性

纯新增为主；**一处行为变化 CHANGELOG 声明：Scatter setXYSeriesVisible 使基类门面对 scatter 可用（原抛 no chart data）**；轴钉死域、Sankey 自动重排、Pie 显隐门面化、Treemap drill 监听均为纯增强零破坏。
