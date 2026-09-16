# 数据可视化组件 V1 设计文档

日期：2026-09-17
状态：已批准（待实现计划）
前置分析：对话内可行性分析（2026-09-17，结论：技术可行，并入现有框架，不新建项目）

## 1. 背景与目标

swing-element-ui 已有 60+ 表单/导航/反馈/数据展示组件，缺数据可视化（图表）类别。本设计在现有框架内新增图表组件家族，复用主题 token、动画引擎、弹层底座与自检方法论，保持「JDK 8、零依赖、全自绘」的项目约束不变。

对标：Element UI 本身无图表组件，其生态事实伙伴是 ECharts；本设计取 ECharts 常用图的 Swing 复刻子集，视觉血统保持 Element。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V1 范围 | 核心三图（柱状/折线/饼图环形）+ Sparkline + Statistic + 引擎基础设施 |
| 数据 API 风格 | 类型安全模型 + setter（对齐 AstTableModel 风格），不做 ECharts 式 option DSL |
| 包结构 | 引擎件新顶层包 `org.swelement.chart`，组件留在 `org.swelement.ui` |
| V1 交互 | hover tooltip + 图例点击显隐 + 数据过渡动画 + 入场动画（不含缩放/框选） |
| Demo 形态 | 单一 `AstChartDemo` 统一展示（含 `--selfcheck`），不每组件一个 Demo |
| 框架扩展授权 | 实现期现有设施不满足需求时（如帧率、使用方式），允许新增 core/framework 组件或做非破坏性优化 |

## 3. 总体架构

```
org.swelement.chart      新顶层包：引擎件（纯数学/模型/色板，不依赖 ui 包，不持有 JComponent）
  ChartData / Series     数据模型（POJO + listener，对齐 AstTableModel 风格）
  Scale / LinearScale / CategoryScale   比例尺（归一化映射，与像素解耦）
  ChartPalette           分类色板（从 Theme 派生，明暗两套）
org.swelement.ui         组件（与现有 60+ 组件同包）
  AstChart               图表基类：布局 / 轴渲染 / 动画通道 / hover / tooltip / 图例
  AstBarChart / AstLineChart / AstPieChart
  AstSparkline / AstStatistic
org.swelement.demo
  AstChartDemo           统一展示 Demo（柱/折线/饼/迷你图/统计卡分面板 + --selfcheck）
```

依赖方向单向：`ui → chart → core`，无环（对齐仓库现有「framework 不依赖 ui」的分层纪律）。引擎件不持有组件引用，可做纯逻辑自检。

### 3.1 框架扩展与优化原则

实现期若现有基础设施无法满足图表需求（性能如帧率、能力缺失、API 使用方式不顺），按以下边界处置：

- **允许直接做**：在 `core`/`framework` 层新增基础设施（如离屏缓存 helper、绘制加速工具）；对现有类做非破坏性扩展（新增方法/重载，不改变既有公开行为）。
- **需单独评审**：修改既有公开 API 的签名或行为（破坏性变更）——在实现计划中列为独立任务，说明理由后实施。
- 所有扩展遵循同一分层纪律与自检要求（新代码必须带 selfCheck），并在 progress.md 记录。

## 4. 数据模型

### 4.1 Series

```java
public final class Series {
    public Series(String name, double... values)
    public Series(String name, List<Double> values)
    public String getName() / setName(String)
    public List<Double> getValues()          // 防御性副本；元素可为 null（空缺）
    public void setValues(double... values)
    public Double getValue(int index)
    public boolean isVisible() / setVisible(boolean)   // 图例点击显隐
    public Color getOverrideColor() / setOverrideColor(Color)  // null = 用色板
}
```

### 4.2 ChartData

```java
public final class ChartData {
    public ChartData()
    public ChartData(List<String> categories)
    public void setCategories(List<String> categories)
    public List<String> getCategories()
    public void addSeries(Series s) / removeSeries(Series s) / clearSeries()
    public List<Series> getSeries()          // 防御性副本
    public int getSeriesCount() / Series getSeries(String name)
    public void addListener(ChartDataListener l) / removeListener(ChartDataListener l)
}
public interface ChartDataListener { void dataChanged(); }
```

变更通知为粗粒度 `dataChanged()`（V1 不做细粒度 diff）；组件收到后触发 400ms 值过渡动画。饼图复用 ChartData：取第一个系列为各项值、类目名为各项名称，不另设数据类型。

## 5. 比例尺

```java
public interface Scale {
    /** domain 值 → 归一化 [0,1]；组件再映射到绘图区像素。 */
    double normalize(double v);
}
```

- `LinearScale(double domainMin, double domainMax)`：连续轴。含 nice-ticks 静态算法 `double[] niceTicks(double min, double max, int targetCount)`：步长取 1/2/5×10ⁿ，目标约 5 档。例：domain [0,95] → 刻度 0/20/40/60/80/100。
- `CategoryScale(int count)`：类目轴。`bandCenter(int i)` 返回带内中心归一化值，`bandExtent()` 返回带宽（柱宽计算的基础）。

domain 计算职责在组件/基类（如堆叠柱取同位求和的 min/max，含 0 基线），Scale 只负责映射。normalize 在 domain 退化（min==max）时返回 0.5，不抛异常。

## 6. 图表色板 ChartPalette

```java
public final class ChartPalette {
    public static ChartPalette resolve(Theme theme)   // 每次主题切换时重新 resolve
    public Color seriesColor(int seriesIndex)          // 超过 8 循环取模
    public int colorCount()                            // 8
}
```

- 解析顺序：`theme.getColor("chartSeries1..8")` 显式定义优先；未定义时用内置默认表。
- 内置浅色表 8 色（前 5 = 主题语义色，保持 Element 血统）：
  `#409EFF` `#67C23A` `#E6A23C` `#F56C6C` `#909399` `#36B8CE`(青) `#9D6FE8`(紫) `#EA7CCC`(粉)。
- 深色主题（`theme.isDark()`）：默认表逐色 `lighten(0.2)` 生成（语义色若深色主题本身定义了变体，则经 getColor 通道自然生效）。色值在实现期对照实际深色主题微调，以相邻色区分度断言为验收线。
- 扩展点：主题未来可通过 `getColor("chartSeriesN")` 覆写，接口无需改动。

## 7. AstChart 基类

`public abstract class AstChart extends AstDisplayComponent`。

### 7.1 布局

三段式：标题区（可选）→ 图例区（可选，顶部）→ 绘图区。尺寸规则：间距/圆角/字体/颜色一律从主题 token 派生；图形本体尺寸（色块边长、线宽、点径等主题不管的量）以组件内常量 + 注释承载（对齐 Theme 三层 token 约定中组件级的承载方式）。具体取值：

- 组件四周留白：`theme().getSpaceGroup()`（24）
- 图例项内部：色块 10×10（圆角 `getRadiusSmall()`）+ 项内间距 `getSpaceXs()`（4）+ 文字 `getFontCaption()`；项与项间距 `getSpaceInline()`（8）
- 图例区与绘图区间距：`getSpaceElement()`（16）
- 轴刻度文字：`getFontCaption()` + `getTextSecondary()`，文字与轴线间距 `getSpaceXs()`（4）
- 网格线 1px `getBorderLighter()`；轴线 1px `getBorderBase()`

### 7.2 动画通道（AnimationManager 命名通道）

| 通道 | 时长/缓动 | 语义 |
|---|---|---|
| `enter` | 400ms easeOut | 入场生长（可中断续接） |
| `tween` | 400ms easeInOut，playTo | 数据值过渡：paint 时对每个值 `lerp(oldV, newV, progress)`，可中断 |
| `hover` | 200ms easeOut | 命中高亮淡入 |
| `legend` | 200ms | 图例显隐的 alpha 过渡 |

全局动画开关（`Animator.setAnimationsEnabled` / 系统属性）经现有机制自动生效，禁用时直接落终值。

### 7.3 hover 与 tooltip

- 基类安装 `mouseMoved/mouseExited`；子类实现 `locateHover(int px, int py)` 返回命中描述（类目索引 / 系列索引 / null）。
- 命中后显示图表 tooltip：**内容渲染自管**（类目名标题 + 每系列一行「色点 名称 值」，值用 `getFontCaption`/`getTextPrimary`），**弹层底座复用 `AnimatedPopup`/`ScreenLayer`**（TOOL 层、无阻焦、跟随命中点偏移 12px）。不套用 `AstRichTooltip`（其 title+paragraphs 静态模型不含色点行）。
- 隐藏时机：mouseExited、命中落空、组件 removeNotify。

### 7.4 图例交互

点击图例项切换对应 `Series.visible`；隐藏系列不参与 domain 计算与柱宽分配；过渡用 `legend` 通道 alpha，布局直接重排。至少保留一个可见系列（全部隐藏的点击被忽略）。

### 7.5 子类契约

```java
protected abstract void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP);
protected abstract HoverInfo locateHover(int px, int py);
```

旧值快照、色板缓存、主题切换重绘（`onThemeUpdated`）由基类统一管理。

## 8. 组件规格

### 8.1 AstBarChart

- `setChartData(ChartData)`；`setStacked(boolean)`（默认分组）；`setHorizontal(boolean)`（默认纵向）。
- 柱宽 = 类目带宽 × 0.6 ÷ 可见系列数（堆叠时为带宽 × 0.6），上限 48px；组内柱间隙 2px。
- 柱顶圆角 `getRadiusSmall()`（仅远端离基线角）；hover 提亮走 `theme().hoverSurface()`。
- 支持负值：零基线居中；堆叠时正负分段堆叠。domain 含 0。
- 入场动画：高度从基线生长（`enterP` 插值）；数值过渡：`tweenP` 插值新旧值。

### 8.2 AstLineChart

- `setSmooth(boolean)`（默认折线；平滑用二次贝塞尔中点法）；`setArea(boolean)`（默认 false；填充 `withAlpha(系列色, 0.15)` 渐变）。
- 线宽 2px（组件常量 + 注释）；数据点圆点仅在 hover 命中类目时显示（半径 4/6）。
- 入场动画：clip 从左到右揭示；空缺值（null）断线绘制。
- domain：数据 min/max 向外各留 8% padding；含 0 与否随数据（不强制基线）。

### 8.3 AstPieChart

- 数据取 ChartData 第一个系列（类目名 = 项名）；`setDonut(boolean)`（默认 false）；`setDonutRatio(float)`（默认 0.6，范围 0~0.9，越界钳制）。
- Arc2D 角度体系：起始 90°（12 点钟）顺时针，扇区间 1px 背景色分隔。
- 标签：图例 + tooltip 承载（引导线标签留 V2）；hover 扇区外扩 4px（`hover` 通道）。
- 入场动画：扫角从 0° 到目标（对齐 AstCircularProgress 弧插值模式）。

### 8.4 AstSparkline

- `enum SparklineType { LINE, BAR }`（默认 LINE）；`AstSparkline(double... values)`；`setValues(double...)`（触发 400ms 过渡）；`setColor(Color)`（默认 `theme().getPrimary()`）。
- 无轴无标签，尺寸跟随组件（建议 80×24~120×40）；LINE 含淡面积填充（alpha 0.15）。
- 主题切换、明暗主题自动适配（颜色来自主题或调用方显式色）。
- 设计目标场景：嵌入 AstTable 单元格、AstStatistic 底部。AstTable 单元格嵌入机制在实现计划阶段核对 AstTableCore 渲染机制后定案，本设计不预设。

### 8.5 AstStatistic

- `AstStatistic(String label, double value)`；`setLabel/setFormat(java.text.Format)`（默认千分位 NumberFormat）。
- `setValue(double)`：数字滚动动画 400ms easeOut（paint 时按进度插值显示值）。
- `setDelta(double percent)`：>0 ▲ success 色、<0 ▼ danger 色（图标 AstIcon caret + 百分比文字），0 或未设置不显示；`clearDelta()`。
- `attachSparkline(AstSparkline)`：卡底 40px 高度区（可 null 移除）。
- 布局：label（caption/textSecondary）→ 数值（fontTitle/textPrimary）+ delta 角标（caption）→ 可选 sparkline；内边距 `getSpaceElement()`。

## 9. 可访问性与对比度

- 轴刻度文字、图例文字、tooltip 文字：`getTextSecondary()`/`getTextPrimary()` on `getFillBlank()`，自检断言 `ElementTheme.assertContrast` ≥ 4.5:1（WCAG 2.1 AA，规范最高优先级）。
- 系列色块为非文字图形，按既有惯例豁免 4.5:1（同 AstCircularProgress 注释先例），但色板做**相邻色区分度断言**：浅色、深色两套默认表各自相邻系列色 RGB 欧氏距离 ≥ 60。
- 全局动画禁用（无障碍/远程桌面）后图表直接落终值，信息不丢失（动画只承载过渡，不承载数据）。

## 10. 自检与验证策略（对齐仓库方法论）

| 层 | 自检内容 |
|---|---|
| `chart.Scale` | normalize 单调性与边界；niceTicks 具体用例（[0,95]→步长 20；[0,1]→0.2 步长；[-50,50]）；退化 domain 返回 0.5 |
| `chart.ChartData` | 增删系列/类目、listener 回调计数、null 防御、副本隔离 |
| `chart.ChartPalette` | 8 色非 null；相邻距离阈值断言（明/暗两套）；resolve(浅主题) 前 5 色 = 语义色 |
| 组件 | 离屏 BufferedImage 绘制像素断言：柱中心像素=系列色；折线经过数据点坐标附近；饼图 12 点钟起弧、donut 中心镂空；sparkline/statistic 关键像素 |
| 反向验证 | 至少一项（如破坏柱 x 坐标计算，得真实 AssertionError 后还原）——沿 progress.md 记录的方法论 |
| 对比度 | 上述 9 节全部 assertContrast 断言进组件 selfCheck |

验证入口：引擎件与组件以 `java -ea -cp out <类名>` 自检（SelfCheckBase 模式）；`AstChartDemo --selfcheck` 做五组件联合离屏自检。

## 11. 交付与接入清单

新增 Java 文件（13 个）：

```
src/org/swelement/chart/ChartData.java
src/org/swelement/chart/Series.java
src/org/swelement/chart/Scale.java
src/org/swelement/chart/LinearScale.java
src/org/swelement/chart/CategoryScale.java
src/org/swelement/chart/ChartPalette.java
src/org/swelement/ui/AstChart.java
src/org/swelement/ui/AstBarChart.java
src/org/swelement/ui/AstLineChart.java
src/org/swelement/ui/AstPieChart.java
src/org/swelement/ui/AstSparkline.java
src/org/swelement/ui/AstStatistic.java
src/org/swelement/demo/AstChartDemo.java
```

（合计 13 个 Java 文件：引擎 6 + 组件 6 + Demo 1，另加 5 篇文档。）

文档与登记（5 篇 + 3 处登记）：

```
docs/components/barchart.md
docs/components/linechart.md
docs/components/piechart.md
docs/components/sparkline.md
docs/components/statistic.md
```

- `build.bat`：接入 6 项组件/引擎自检 + AstChartDemo --selfcheck
- `run-checks.bat`：同步接入；`DocSnippetCheck` 强制 5 篇文档代码块可编译
- `README.md`：组件总览表 5 行 + Demo 列表 1 行（AstChartDemo）

## 12. V2 / V3 路线图（方向性，非本设计承诺）

- **V2**：极坐标系引擎 + 散点图、雷达图、仪表盘 Gauge；漏斗图、热力图（含日历热力图）；饼图引导线标签。
- **V3**：K 线、瀑布、箱线、Treemap、Sankey；dataZoom 缩放与框选刷选；AstTable 单元格嵌入 sparkline 的正式 API。

## 13. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| AstTable 单元格嵌入 sparkline 的机制未知 | V1 不承诺；实现计划阶段核对 AstTableCore 后定案（8.4 节） |
| 深色主题色板观感 | lighten(0.2) 为初值，实现期对照实际深色主题微调，区分度断言为验收线 |
| tooltip 底座 AnimatedPopup 的跟随刷新频率 | 实现期验证；若拖拽跟随卡顿，退化为命中变更时重定位（不逐像素跟随） |
| 文档代码块可编译（DocSnippetCheck） | 文档示例以本 spec 8 节 API 签名为准编写，实现后即时校验 |
