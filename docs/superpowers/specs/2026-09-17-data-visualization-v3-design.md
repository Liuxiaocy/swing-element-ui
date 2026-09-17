# 数据可视化组件 V3 设计文档

日期：2026-09-17
状态：范围已确认（设计待评审）
前置：V1/V2 已合入 main（1b97567）；V2 spec §14 路线图收窄后的子项目

## 1. 背景与目标

V1/V2 已交付直角系三图、极坐标家族与散点/仪表盘。V3 补全常用可视化能力：饼图引导线标签（两次延后的高频预期）、漏斗图、热力图（类目网格 + 日历两种形态，含 ColorScale 连续色标新基础设施），并清账 V2 遗留表态三项。沿用全部既有约束：JDK 8、零依赖、全自绘、`ui → chart → core` 单向依赖、动画走命名通道、WCAG AA 对比度最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V3 主范围 | 饼图引导线标签 + 漏斗图 + 热力图（含日历形态） |
| 日历热力图 | 做（与类目网格同批） |
| V2 遗留表态 | 随 V3 清账：雷达负值语义、散点大点集性能探针、雷达多维目检 |
| dataZoom | V3 不做（等真实需求再做专项） |
| 引导线排版 | 外部角分线 + 左右分侧防重叠（ECharts labelLine 简化版）；内部标签不做 |
| 热力图归属 | AstHeatmap extends AstDisplayComponent 独立轻量（单矩阵无系列语义），自带色条图例与单元格 tooltip |
| 日历热力图 | 独立 AstCalendarHeatmap，与 AstHeatmap 共享 ColorScale |
| 漏斗数据 | 复用 ChartData 第一系列（与饼图同模式，零新模型） |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则 |

## 3. 总体架构

```
org.swelement.chart      新增：ColorScale（接口）/ LinearColorScale（实现+预设）/ HeatmapData / CalendarHeatmapData
org.swelement.ui         新增：AstHeatmap / AstCalendarHeatmap / AstFunnel
                         增强：AstPieChart（引导线标签）、AstRadarChart（负值语义清账）、AstScatterChart（性能探针）
org.swelement.demo       扩展：AstChartDemo（漏斗/热力/日历/12 维雷达/引导线标签面板）
```

依赖方向不变：`ui → chart → core`。三个新组件均 extends AstDisplayComponent（独立轻量路线，同 Sparkline/Gauge 先例）。

## 4. ColorScale（chart 包新基础设施）

```java
public interface ColorScale {
    /** 归一化值 [0,1] → 颜色。越界钳制；NaN 返回 low 端。 */
    Color colorFor(double normalized);
}

public final class LinearColorScale implements ColorScale {
    public LinearColorScale(Color low, Color mid, Color high)   // 三段线性插值（low→mid→high）
    public LinearColorScale(Color low, Color high)              // 两段
    public static LinearColorScale blueGreenRed()               // 预设：#409EFF → #67C23A → #F56C6C（Element 语义色系）
}
```

纯数学 selfCheck：端点恒等、中点插值、单调性、越界钳制、NaN 走 low 端。明暗主题：色标颜色由调用方（组件）按主题传入（ColorScale 本身无主题感知）。

## 5. HeatmapData + AstHeatmap

### 5.1 HeatmapData（chart 包）

```java
public final class HeatmapData {
    public HeatmapData(List<String> rowNames, List<String> colNames, double[][] values)
    // 行列名非空非 null（IAE）；values 尺寸须 = rows×cols（IAE）；元素可 null（空格）
    public List<String> getRowNames() / getColNames()   // 不可变视图
    public double[][] getValues()                        // 深拷贝
    public Double getValue(int row, int col)             // null=空格；越界抛 IndexOutOfBoundsException
    public double getMin() / getMax()                    // 非空格值极值（全空返回 0/0）
}
```

### 5.2 AstHeatmap（extends AstDisplayComponent）

- `AstHeatmap(HeatmapData data, ColorScale scale)`；`setData`/`setScale`（null 抛 IAE）。
- 绘制：单元格矩形网格（间隙 1px 露 fillBlank 底色），颜色 = `scale.colorFor((v−min)/(max−min))`；空格画空。
- 色条图例：右侧垂直渐变条（宽 14px）+ 上下 min/max 数值标注（caption/axisTextColor 本地策略，同 AstGauge 先例）。
- 可选行列标题：`setShowHeaders(boolean)` 默认 true（顶部列名、左侧行名，caption 字体）。
- hover：命中单元格 → tooltip「行名 × 列名： 值」（ScreenLayer 模式，同 V1 图表 tooltip；空格不命中）。
- 动画："fade" 通道 400ms easeOut 入场整体 alpha。
- 主题切换自适应（onThemeUpdated 重绘；色标颜色若依赖主题由调用方重设——预设为固定语义色不需重设）。

## 6. CalendarHeatmapData + AstCalendarHeatmap

### 6.1 CalendarHeatmapData（chart 包）

```java
public final class CalendarHeatmapData {
    public void put(java.time.LocalDate date, double value)   // null date 抛 IAE
    public Double get(java.time.LocalDate date)
    public java.time.LocalDate getMinDate() / getMaxDate()    // 无数据返回 null
    public double getMin() / getMax()                          // 值域极值（空数据 0/0）
    public int size()
}
```

内部 `java.util.TreeMap<LocalDate, Double>`（JDK 8 java.time 可用）。

### 6.2 AstCalendarHeatmap（extends AstDisplayComponent）

- `AstCalendarHeatmap(CalendarHeatmapData data, ColorScale scale)`（对齐到周：起始平移到当周周一，结束补齐到周末）。
- 布局（GitHub 贡献图风格）：列 = ISO 周（左→右时间递增）、行 = 星期一~星期日（上→下）；格子 `CELL = 12px`、间隙 2px、圆角 `getRadiusSmall()`；月份标签顶部（当月第一周列上方，caption）；星期标签左侧（一/三/五 标注，caption）。
- 未来日期（相对数据最大日期）不画；越出范围日期忽略。
- ColorScale/hover/动画同 AstHeatmap（hover tooltip「yyyy-MM-dd： 值」）。
- 尺寸：`getPreferredSize` 按 (周数×14 + 标签带宽, 7×14 + 标签带高) 计算。

## 7. AstFunnel（extends AstDisplayComponent）

- `AstFunnel(ChartData data)`（取第一系列：类目=阶段名、值=数值；负值/NaN 项跳过并计入提示？——与饼图 clamp-0 同策略：跳过不画不命中）；`setChartData`。
- 绘制：居中对称梯形序列，自上而下；第 i 项顶宽 = 归一(vᵢ)×W、底宽 = 归一(vᵢ₊₁)×W（末项底宽 = 顶宽×0.6）；归一基准 = 可见项最大值；层间距 `LAYER_GAP = 6px`；层色 = 色板按序（色板来自 ChartPalette.resolve）。
- 内部标签常显：「阶段名 值」（数值 formatTick 0.001 口径，同饼图 tooltip）；文字色按底色自动选（`pickTextColorForBg` 先例）；层高不足（< caption 行高）时不画标签。
- hover：命中层提亮（`hoverSurface` 同款 lighten）+ tooltip「阶段名： 值」。
- 动画："enter" 通道 400ms 逐层落下（每层高度 × enterP 的错峰相位：层 i 相位 = clamp(enterP×1.4 − i×0.1)）。

## 8. AstPieChart 引导线标签（增强）

- `setLabelEnabled(boolean)`（默认 false，不改变现状）；`setLabelLineLength(int)`（默认 `LABEL_LINE = 14`，范围 [6, 40] 钳制）。
- 启用后：饼图半径收缩至 `R × 0.72` 腾出标签带；每扇区沿角分线方向外延伸 LABEL_LINE，再水平折向左/右侧（按扇区角分线所在半区），水平段终点即标签锚点。
- 标签文字：「类目名 百分比」（百分比 %.1f%%，同 tooltip 口径；axisTextColor）。
- 防重叠：同侧标签按 y 排序后步进压缩（最小间距 = caption 行高，越界向图形带外侧顺延）。
- 扇区过薄（sweep < `MIN_LABELED_SWEEP = 6°`）不画标签（避免挤压）。
- 标签命中：点击标签切换对应项显隐（与图例联动语义一致）。
- 关闭标签时（setLabelEnabled(false)）行为与 V1 完全一致。

## 9. V2 遗留清账

1. **雷达负值语义**：与饼图一致——负值按 0 绘制（现状已是）且 **tooltip 显示 0**（消除「绘制钳圆心、tooltip 显原值」的不一致）；类 javadoc 注明策略。
2. **散点大点集性能探针**：AstScatterChart selfCheck 追加 2000 点渲染（断言完成 + 总耗时 < 500ms 上限 + 耗时打印到 stdout 供观测）；若超限，按 V1 spec §3.1 授权做缓存点图层（本期不做，探针先立）。
3. **雷达多维目检**：AstRadarChart selfCheck 追加 8/12 维离屏渲染断言（不抛异常 + 维度标签像素存在）；AstChartDemo 增 12 维雷达面板供人工目检。

## 10. 交互与动画规范

新组件通道：AstHeatmap/AstCalendarHeatmap 用 "fade"（400ms easeOut）；AstFunnel 用 "enter"（400ms easeOut 错峰）。文字色统一 axisTextColor 本地策略（非 AstChart 子类按 AstGauge/AstStatistic 先例本地实现）。对比度：内部标签/色条标注 assertContrast ≥4.5（实际绘制色）；色块/格子非文字豁免。

## 11. 自检与验证策略

| 层 | 内容 |
|---|---|
| `chart.ColorScale/LinearColorScale` | 端点/中点/单调/钳制/NaN |
| `chart.HeatmapData/CalendarHeatmapData` | 尺寸校验/深拷贝/极值/空数据/put-null 防御 |
| AstHeatmap | 单元格颜色像素断言（已知值→预期色）、色条存在、hover 命中、空格不命中、fade 落终值 |
| AstCalendarHeatmap | 周对齐（首列周一）、格子像素、月份/星期标签、未来日期不画 |
| AstFunnel | 梯形几何（顶/底宽按归一值）、标签像素、hover 提亮、负值跳过 |
| AstPieChart 标签 | 标签像素（启用后）、防重叠（同侧多标签最小间距）、关闭后与 V1 行为一致、薄扇区不画标签 |
| 清账 | 雷达负值 tooltip 显 0；散点 2000 点探针；雷达 8/12 维 |
| 反向验证 | ≥1 项（引导线标签防重叠步进破坏得真实 AssertionError） |

## 12. 交付与接入清单

chart 新增（4）：`ColorScale.java`、`LinearColorScale.java`、`HeatmapData.java`、`CalendarHeatmapData.java`
ui 新增（3）：`AstHeatmap.java`、`AstCalendarHeatmap.java`、`AstFunnel.java`
ui 增强（3）：`AstPieChart.java`（引导线）、`AstRadarChart.java`（负值语义 + 多维断言）、`AstScatterChart.java`（性能探针）
demo：AstChartDemo 扩展（漏斗/热力/日历/12 维雷达/引导线标签面板，窗口相应增高）
docs（4）：`funnel.md`、`heatmap.md`、`calendarheatmap.md` 新建 + `piechart.md` 增补引导线标签节
登记：README 3 行 + bat 接入（新自检延续单调步号）+ progress.md 台账
分支：`feature/data-visualization-v3`（自 main 切出）

## 13. V4 路线图（方向性）

K 线图（OHLC）、瀑布图、箱线图、Treemap、Sankey；dataZoom 缩放/框选专项；雷达负值如有产品新决策再迭代。

## 14. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| 引导线标签防重叠算法在极端数据（多薄扇区同侧）下的观感 | selfCheck 用构造样本断言最小间距；实现期目检 Demo；观感不佳时压缩策略迭代不阻塞交付 |
| 日历热力图月份标签在窄容器下的重叠 | 标签隔列跳过策略（同 V2 雷达多维先例）；实现期定案 |
| 漏斗末项底宽 0.6 与单层漏斗（只有 1 项）的几何 | 单层退化为矩形；selfCheck 覆盖 |
| 大值域热力图（极值悬殊）色标分辨率 | 线性色标 V1 策略（不做对数/分位）；文档注明适用场景 |
