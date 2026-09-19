# 数据可视化组件 V4 设计文档

日期：2026-09-19
状态：已批准（待实现计划）
前置：V1/V2/V3 已合入 main（94fd647）；V3 spec §13 路线图收窄后的子项目 + 用户记录的四个问题（2026-09-19）

## 1. 背景与目标

V1-V3 已交付 11 类图表组件。V4：① 修复用户记录的四个体验问题（AstChartDemo 信息过载、三处标签重叠）；② 新增金融/统计域三图（K 线、瀑布、箱线）；③ 交付 dataZoom 缩放滑块（内嵌形态）。沿用全部既有约束：JDK 8、零依赖、全自绘、`ui → chart → core` 单向依赖、动画走命名通道、WCAG AA 对比度最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V4 主范围 | 修复批次 + K 线 + 瀑布 + 箱线 + dataZoom 滑块；Treemap/Sankey/框选留 V5 |
| 修复安排 | 随 V4 先行（Demo 导航重构正好为新图准备分页骨架） |
| Demo 导航 | JMenuBar 分类菜单 + CardLayout 单页切换（每图一页，大展示位） |
| 瀑布归属 | 独立 AstWaterfallChart extends AstChart（不侵入 AstBarChart） |
| dataZoom 形态 | AstChart 内嵌滑块（绘图区下方 24px 缩略条+手柄），ChartZoom 模型与 UI 分离 |
| K 线涨跌色 | 红涨绿跌（中国习惯：涨=danger、跌=success）；`setColorMode` 可切国际 |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则 |

## 3. 修复批次（用户记录的四问题）

### 3.1 AstChartDemo 菜单栏导航重构

- JFrame 加 JMenuBar，按家族分组 JMenu：基础图表（柱/折/饼）、极坐标（雷达/仪表盘）、分布统计（散点/K线/瀑布/箱线）、热力日历（热力/日历）、集成展示（Sparkline+Statistic+表格趋势列）。
- 内容区 CardLayout：**每页一图**（展示位约 860×520 + 该图专属开关/参数控件行）；页注册表驱动（`LinkedHashMap<String, JComponent>`，菜单项 ↔ 卡片名），新图加页只改注册表。
- selfCheck 不变（离屏逐组件）；窗口默认 960×720（单页尺寸稳定）。
- 各分页保留原数据样本；12 维雷达目检页保留。

### 3.2 雷达环档数字与维度标签重叠

根因：环档数值沿第一轴（12 点钟）标注在 `(lp.x+2, lp.y-2)`，最外环数字（100）与维度 0 标签（R+spaceXs 外侧）同带。修复：环档数字沿第一轴**向圆心内侧偏移一个行高**（画在 `(lp.x+2, lp.y + capFm.getAscent())`，即环线下方内侧）；selfCheck 补「数字带整体位于维度标签带下方（带分离）+ 维度标签带无数字墨水泄漏的像素探针」断言。实现发现（终审补记）：设计期字面「最小间距 ≥ 行高」公式按字形盒计算为边缘接触级（恰好相切、无余量），实际验收以字形墨水分离与三尺寸 PNG 目检为准。

### 3.3 散点 Y 轴刻度与轴名重叠

根因：`paintAxisLabels` 的旋转轴名 x 取 `plot.x - gap - fm.getHeight() + fm.getAscent()`（假设紧贴绘图区），与右对齐的刻度数字同带重叠；axisInsets 已为轴名预留了 `capFm.getHeight()+spaceXs` 但绘制未使用。修复：轴名画在刻度带左侧——x = `plot.x - gap - 最宽刻度宽 - spaceXs - fm.getAscent() + 2`（旋转后文字带占 `fm.getAscent()` 宽，与刻度带间隔 spaceXs，与 axisInsets 的预留量一致）；selfCheck 补「轴名带与刻度带 x 区间分离」断言。

### 3.4 仪表盘刻度文字与色带重叠

根因：刻度标签中心半径 `r + STROKE/2 + spaceXs()`，距弧带外沿仅 4px，文字上半（ascent≈7px）侵入弧带。修复：刻度标签半径改 `r + STROKE/2 + spaceXs() + capFm.getAscent()/2`（中心外移半行高，文字完全在弧带外）；`getPreferredSize` 高度 130→142 适配；selfCheck 补「刻度文字带与弧带带不交叠」（半径区间分离断言）。实现修正（终审补记）：中心外移半行高需同步扩大基类半径预留，实际落地公式为 `r = min(w/2, h/2+10) - STROKE/2 - spaceXs - ascent/2`；且 preferredSize 高度 130→142 必须与外移同步落地，否则上部刻度被组件上缘裁切（三尺寸 PNG 证据）。

## 4. K 线 AstCandlestickChart

### 4.1 CandleData（chart 包）

```java
public final class CandleData {
    public CandleData(List<String> categories)          // 类目（日期/时间标签）
    public void add(Candle c) / addAll(List<Candle>)    // Candle 与类目一一对应（数量校验 IAE）
    public List<String> getCategories()                  // 不可变视图
    public List<Candle> getCandles()                     // 不可变视图（Candle 不可变）
    public int size() / Candle get(int i)
    public double getMinLow() / getMaxHigh()             // 值域（空数据 0/0）
    public void addListener/removeListener(...)          // dataChanged()（同 ChartData 风格）
}
public final class Candle {                              // 不可变值对象
    public Candle(double open, double high, double low, double close)
    // 校验：high >= max(open,close) 且 low <= min(open,close)（违者 IAE）
    public double getOpen()/getHigh()/getLow()/getClose()
    public boolean isBull()                              // close >= open
}
```

### 4.2 AstCandlestickChart（extends AstChart 特化，同 scatter 路线）

- `setCandleData(CandleData)`（null=清空；listener → tween 通道）；构造时 `setLegendVisible(false)`（K 线单系列无图例语义，调用方可再开启）。
- 绘制：类目轴（paintXLabels 复用）+ Y 值轴（paintYAxis，域 = minLow/maxHigh ± 8% pad）；每烛：影线（high~low，1px，烛色）+ 实体（open~close 矩形，最小高 2px）；涨=danger 红、跌=success 绿（红涨绿跌默认；`setColorMode(ColorMode)` 切 CHINA/INTERNATIONAL/单色 `setColor`）；烛宽 = 带宽 × 0.6（上限 16px）；hover 类目 → tooltip 四行（开/高/低/收 + 涨跌幅%）。
- 动画：入场按烛序渐入（enter 相位错峰同漏斗）；dataZoom 适用（类目窗口）。

## 5. 瀑布 AstWaterfallChart

- `AstWaterfallChart(ChartData)`（单系列：类目=项、值=增量）；`setTotalItem(int idx)`（标记合计柱——该值作为绝对高度而非增量，默认 -1 无）。
- 绘制：Y 值轴（域 = [min(0, 累计谷底), max(累计峰)] nice）；浮动柱（running 累计：正项柱体 [run, run+v]、负项 [run+v, run]，合计柱 [0, v]）；柱间连接虚线（borderLighter, dash 2,2）；正=danger 红/负=success 绿（与 K 线 CHINA 模式一致，`setColorMode` 共用语义）；柱宽=带宽×0.6；hover tooltip（增量 + 当前累计）。
- 动画：入场自基线生长（enter，同柱状先例）；图例隐藏。

## 6. 箱线 AstBoxPlotChart

### 6.1 BoxPlotData（chart 包）

```java
public final class BoxPlotData {
    public void add(String category, double min, double q1, double median, double q3, double max)
    // 校验 min<=q1<=median<=q3<=max（违者 IAE）
    public void addOutlier(String category, double value)   // 异常点（挂到已有类目）
    public List<String> getCategories() / getItem(int) ...   // 不可变视图
    public double getMin()/getMax()                           // 全域（含异常点）
    // listener 同风格
}
```

### 6.2 AstBoxPlotChart（extends AstChart）

- 绘制：Y 值轴（域含异常点 ±8% pad）；每类目一箱：须线（min~Q1、Q3~max，1px borderLighter）+ 箱体（Q1~Q3，系列色 alpha 0.15 填充 + 2px 描边）+ 中位线（2.5px 系列色实线）+ 异常点（r=3 系列色空心圆）；箱宽 = 带宽 × 0.5；hover 箱 → tooltip 五数行（+异常点数）。
- 动画：入场箱体自中位线向两向展开（enter）；图例隐藏（单系列语义）。

## 7. dataZoom 内嵌滑块

### 7.1 ChartZoom（chart 包纯模型）

```java
public final class ChartZoom {
    public void setRange(double startFrac, double endFrac)  // [0,1]，钳制；start<end；窗宽 ≥ MIN_WINDOW(0.05)
    public double getStart()/getEnd()/getWindowSize()
    public void addListener/removeListener(...)             // 区间变更回调（EDT 约定同 Animator）
    public boolean isDefault()                              // [0,1] 全窗
}
```

### 7.2 AstChart 集成

- `setZoomEnabled(boolean)`（默认 false）；启用时绘图区下方渲染 24px 滑块带（缩略条：当前数据微缩渲染——折线类画微缩折线、其他类画色带条；选中窗高亮 fillLight+borderBase、窗外 alpha 0.4；左右手柄 6px 竖条 pointer 手型）。
- 交互：手柄拖动（单边缩放）、窗内拖动（平移）、点击轨道跳转（窗宽保持居中）；drag 状态机（press→drag→release，EDT）；变更 → repaint（直接切换不做 tween）。
- 图表侧消费：类目轴子类（折线/K 线）按窗口过滤可见类目（`zoomVisibleCount/zoomStartIndex` 由基类提供查询）；值轴子类（散点）按窗口裁剪 X domain。V4 接入：折线、散点、K 线；柱状/饼/雷达/热力不接。
- `ChartZoom` 亦可外部持有引用编程设置（`getZoom()`）。

## 8. 交互与动画规范

新通道：K 线/瀑布/箱线用 "enter"（400ms easeOut，错峰先例）；dataZoom 无动画通道（直接 repaint）。涨跌色模式共用枚举 `org.swelement.chart.ColorMode { CHINA, INTERNATIONAL }`（红涨绿跌/绿涨红跌），K 线与瀑布共用。文字色策略沿用（axisTextColor/labelTextColor 先例）。

## 9. 可访问性与对比度

轴刻度/标签/tooltip 文字实际绘制色 ≥4.5:1（四主题矩阵）；烛体/柱/箱体非文字豁免；dataZoom 手柄与轨道对比（非文字 3:1 参考 WCAG 1.4.11，用 borderBase/textSecondary 系）。

## 10. 自检与验证策略

| 层 | 内容 |
|---|---|
| chart.CandleData/BoxPlotData/ChartZoom | 校验 IAE/防御拷贝/值域/监听/钳制与最小窗 |
| 修复三处 | 雷达环档带与标签带分离、散点轴名带与刻度带分离、仪表盘刻度带与弧带分离（几何断言） |
| K 线 | 烛体颜色（涨红/跌绿像素）、影线、OHLC 域、hover 四行、红涨绿跌/切换模式 |
| 瀑布 | 浮动几何（累计基线）、合计柱、虚线连接、正负色 |
| 箱线 | 五数几何（Q1/Q3/中位 y 坐标）、须线、异常点 |
| dataZoom | 模型钳制/最小窗/监听；手柄 press-drag-release 状态机（模拟事件序列断言窗口）；折线窗口过滤后类目数 |
| Demo | 页注册表完整性（菜单项数=卡片数）、全组件离屏 check 保持 |
| 反向验证 | ≥1 项（瀑布累计基线破坏或 K 线涨跌色反转得真实 AssertionError） |

## 11. 交付与接入清单

chart 新增（5）：`CandleData.java`、`Candle.java`、`BoxPlotData.java`、`ChartZoom.java`、`ColorMode.java`（枚举，K 线/瀑布共用）
ui 新增（3）：`AstCandlestickChart.java`、`AstWaterfallChart.java`、`AstBoxPlotChart.java`
ui 修改（5）：`AstChart.java`（zoom 内嵌）、`AstRadarChart.java`、`AstScatterChart.java`、`AstGauge.java`（三处重叠修复）、`AstLineChart.java`（zoom 接入）
demo：AstChartDemo 重构（菜单导航 + 新图分页）
docs（3+1）：candlestickchart/waterfallchart/boxplotchart 新建 + README（组件行 + Demo 说明改「菜单导航」）；bat 接入（新自检延续单调步号）；progress.md 台账
分支：`feature/data-visualization-v4`（自 main 切出；**若主工作区被并发会话占用则直接 worktree**）

## 12. V5 路线图（方向性）

Treemap、Sankey、框选刷选、热力图对数/分位色标、雷达负值产品决策落地。

## 13. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| Demo 重构后 selfCheck 的组件构建路径变化 | 页注册表复用同一 builder 工厂（UI 与 selfCheck 共源），计划期锁定 |
| dataZoom 手柄拖动与图表 hover 的鼠标事件竞争 | 滑块带独立命中区（y 区间判定），zoom 拖动期间抑制 hover tooltip |
| K 线最小实体高（2px）在 doji（开=收）时的可见性 | 影线承载信息；selfCheck 断言 doji 烛仍有影线像素 |
| 瀑布合计柱语义（绝对值 vs 增量）用户理解成本 | 默认 -1 关闭；文档注明 setTotalItem 用法 |
| 并发会话工作区冲突（V3 已发生） | 分支切出时检查主工作区状态，占用即 worktree（§11 已备案） |
