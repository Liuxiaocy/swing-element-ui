# 通用双 Y 轴设计（V2 备忘池）

日期：2026-09-26
状态：生效中
前置：P1-C 图标扩展 / P2-C 图表体系 V1 已合并；本设计为 MES 差距分析六大类之「行业专域可视化」收尾项之一。

## 1. 背景与目标

MES 场景最常见的双轴诉求：**柱=产量/不良数（左轴，绝对值）+ 线=良率%/CPK（右轴，百分比）**。
现状只有 `AstParetoChart` 内嵌了右轴（固定 0-100 累积%），无法复用；`AstLineChart`/`AstBarChart`
多系列时所有系列共用左轴，量纲差异大的系列（件数 vs %）必然压扁其一。

目标：把 Pareto 的「外层 plot 不动 + 内层收缩矩形」零风险方案提升为 **AstChart 基类通用副轴机制**，
Line/Bar 接入，系列可逐个登记到左主轴或右副轴。

### 非目标（V1 边界）

- Scatter/BoxPlot/Candlestick 等其余直角系图不接入（备忘池按需追加，基类机制已就绪）。
- 副轴自定义值域（`setSecondaryDomain`）、副轴参考线：不做。参考线仍只并入**左主轴**值域
  （`foldReferenceDomain` 仅主轴 `domain()` 调用），文档注明。
- tooltip 行不加轴归属标注（系列名已可区分量纲，YAGNI）。
- 横向条形图（`setHorizontal`）不支持副轴：横向模式值轴在 X，本设计只覆盖纵向值轴；
  横向+副轴登记组合行为 = 副轴系列按主轴渲染（不崩、文档注明）。

## 2. API 设计（AstChart 基类）

```java
/** 系列值轴登记：0=左主轴（默认，未登记系列恒主轴），1=右副轴；其他值 IAE 附值。
 *  按 Series 实例身份存储（IdentityHashMap）——系列增删/重排后登记不串位。 */
public void setSeriesAxis(Series s, int axis)
/** 便捷重载：seriesIndex 经 getChartData().getSeries() 解析后委托上者；越界 IAE。 */
public void setSeriesAxis(int seriesIndex, int axis)
/** 未登记 / null → 0。 */
public int getSeriesAxis(Series s)
/** 副轴名称（null=不显示，默认 null；沿右缘旋转 +90°，与左轴 -90° 镜像）。 */
public void setSecondaryAxisName(String name)
public String getSecondaryAxisName()

// —— 子类侧保护 API ——
protected boolean hasSecondarySeries()          // 存在可见且 getSeriesAxis==1 的系列
protected void paintSecondaryYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks)
protected int secondaryBandWidth(FontMetrics fm, double[] ticks)
```

- `setSeriesAxis` 任意变更 → `repaint()`。
- 登记按身份：`removeSeries` 后残留条目无害（查询恒走 `getSeriesAxis` 兜底 0）。
- `axis` 合法值仅 {0,1}（IAE），否决枚举——两轴已满，第三轴无语义。

## 3. 绘制管线（Pareto 零风险先例）

`axisInsets` 契约保持 `(left, bottom)` 不变（11 处子类覆写零波及）。副轴带宽在子类
`paintPlot` 内以内层收缩承载——**外层 plot 原样，内层矩形承载全部图元与 hover 几何**：

```
Rectangle inner = hasSecondarySeries()
        ? new Rectangle(plot.x, plot.y, max(1, plot.width - rightBand), plot.height)
        : plot;                                   // 关闭时 inner==plot，几何逐值相同
```

- `rightBand = secondaryBandWidth(capFm, secTicks)` = 最宽副轴刻度数字 + spaceXs
  （+ 副轴名称带 `capFm.getHeight() + spaceXs`，名称非空时）——与左轴 axisInsets 口径镜像。
- 子类缓存 `innerPlot` 字段（Pareto 同款）+ 包私有 `innerPlotRect()` 供 selfCheck 像素探针。
- **副轴开启时所有 plot 几何消费点一律改用 inner**（扫描清单见 §6）：`paintYAxis`（网格/左刻度/轴名）、
  `paintXLabels`/`paintXGridLines`、系列 x/y、crosshair、`locateHover` 包含与命中、
  `hitTestBrush`/`brushPoints`、`paintZoomThumb`。
- `paintSecondaryYAxis`：右缘竖轴线（`borderLighter`，与左轴轴线同档）+ 右侧刻度文字
  （`axisTextColor`，AA 由既有助手保证）+ 可选名称（旋转 +90°，位于刻度带外侧一格间距，
  垂直居中）。调用位次与左轴同层：轴/网格后、参考线与系列前。

## 4. 值域口径

- 副轴域 = **副轴可见系列**的极值，padding/退化规则逐子类镜像其主轴 `domain()` 惯例：
  - LineChart：不强制 0 基线，±8% padding；无有效值 → {0,1}；全等值 → ±10%+1。
  - BarChart：0 基线；分组=逐值极值，**堆叠=分轴独立 pos/neg 累计**（堆叠柱跨轴无语义，
    同轴内堆叠不变）。
- 实现方式：子类 `domain()` 参数化——`domain(List<double[]> arrays)`（或同构私有方法），
  主轴传全量可见系列数组、副轴传副轴系列数组，消除复制粘贴（审查红线：逐字重复逻辑块）。
- 比例尺统一 `tickAlignedScale`（域对齐 nice 刻度，首尾重叠修复同款）。
- 缩放（dataZoom）：副轴域同主轴——**全量数据域，y 轴不随窗口跳动**（与现有惯例一致）；
  `paintZoomThumb` 副轴系列按副域渲染（缩略条分域，不混轴）。

## 5. 系列绘制与 hover

- 系列循环按 `getSeriesAxis(series.get(si))` 选比例尺：主轴系列 `vs`+inner、副轴系列 `secVs`+inner。
- LineChart crosshair 横线、hover 数据点标记、BarChart enter 生长（`yFrom`=各自轴零点/起点）、
  堆叠累计 y 偏移，全部按各自轴比例尺计算。
- `locateHover`：包含判定与最近点距离按 inner + 各系列自分域（与 paintPlot 同源像素口径——
  V3 T6 一致性纪律）。tooltip 行为不变。
- 副轴开启时 hover/brush 一律以 inner 为界（Pareto 先例：右刻度带不命中）。

## 6. 几何消费点扫描清单（审查对照表，防「冻结列覆盖脏条」类回归）

AstLineChart：`paintPlot`、`paintZoomThumb`、`locateHover`、`hitTestBrush`、`brushPoints`。
AstBarChart：`paintPlot`、`locateHover`、`hitTestBrush`、`brushPoints`、`paintHorizontal?`（横向模式
维持主轴，见 §1 非目标）。
每处改造后自问：**关闭副轴时该点计算值与改造前逐值相同吗？**（samePixels 门禁兜底，见 §7）

## 7. 自检方案（TDD）

1. **默认零回归（最高优先）**：从未开启实例 vs `set→unset` 回环实例，渲染 BufferedImage
   `samePixels` 逐字节一致（AstControlChart :792/:798 同款断言，selfCheck 本地同构助手）。
2. **几何**：开启后 `innerPlotRect().width == lastPlotRect().width - rightBand`；左轴刻度像素位
   before/after 不变；右脊线/刻度/名称出现（像素差探针）。
3. **分域正确性**：主轴系列 0..1000、副轴系列 0..100：副值 50 落在 inner 垂直中点 ±1px
   （plotY 探针）；同值在两轴 y 坐标不同。
4. **hover**：像素构造命中副轴系列点 → `hitSeries` = 副轴系列绝对索引。
5. **堆叠分轴**：堆叠+混轴 → 主/副轴各自 pos/neg 累计、柱顶像素断言。
6. **守卫**：`axis=2`/index 越界/null series → IAE 附值；登记不串位（增删系列后重查）。
7. **退化**：副轴全 NaN（域 {0,1} 仍画）；副轴全等值（±10%+1）；全部系列登记副轴
   （主轴 {0,1} 照画）。
8. **对比度**：副轴文字走 `axisTextColor(theme())`，selfCheck 断言 AA（≥4.5:1）。
9. 每任务收尾 `build.bat` → 0；计划收尾 `run-checks.bat` → FAILED=0。

## 8. 兼容性

- 默认（未登记任何系列）渲染与布局**逐像素零变化**（§7-1 门禁背书）。
- 零新文件、零脚本改动、零新依赖；`build.bat` SOURCES 不动。
- Pareto/Control 等既有图表不触碰。

## 9. 文档

- `docs/components/linechart.md`、`barchart.md` 各追加「双 Y 轴（副轴）」节：API 片段（可编译）
  + MES 场景示例（不良数柱 × 良率% 线）+ V1 边界（横向模式/副轴参考线不做）。
- `CHANGELOG.md` 追加一条（V2 备忘池口径）。
