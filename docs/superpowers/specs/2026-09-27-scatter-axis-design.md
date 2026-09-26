# 散点图双 Y 轴接入 设计+实施计划（合并文档，V2+ 增量并行批 A）

日期：2026-09-27
状态：生效中
来源：双轴设计 §1 非目标「Scatter 等按需追加，基类机制已就绪」。
**并行批约束：仅触及 `src/org/swelement/ui/AstScatterChart.java` + `docs/components/scatterchart.md`；不碰 CHANGELOG/README/components.md（控制器合并时统一收口）。**

## 1. 现状与目标

Scatter 走 **XYChartData/XYSeries** 数据模型（非 ChartData/Series），基类
`setSeriesAxis(Series,int)` 不适用。本设计在 **AstScatterChart 子类内**镜像基类机制
（不改动 AstChart.java——与并行批 C 文件不相交）：

```java
/** XYSeries → 值轴登记：0=左主轴（默认），1=右副轴；其他值 IAE 附值；null → IAE。
 *  按 XYSeries 实例身份存储（IdentityHashMap，与基类 Series 登记语义一致）。 */
public void setSeriesAxis(XYSeries s, int axis)
public int getSeriesAxis(XYSeries s)   // 未登记/null → 0
/** 副轴名称（默认 null；沿右缘旋转 +90°，复用基类 protected 绘制）。 */
public void setSecondaryAxisName(String name) / getSecondaryAxisName()
```

复用基类 protected `paintSecondaryYAxis` / `secondaryBandWidth`（显式参传入，零基类改动）。

## 2. 渲染与值域（镜像 Line/Bar 先例）

- `isScatterSecondary()` = 存在可见且 axis==1 的 XYSeries。
- 副轴域 = 副轴可见系列 y 值极值（不强制 0 基线，±8% padding，退化 {0,1}，全等值
  ±10%+1——镜像 AstLineChart domain 惯例）；主轴域 = **其余可见系列**（axis-0）。
- `tickAlignedScale` 双域；`innerPlot` 内层收缩（Pareto 先例，rightBand =
  secondaryBandWidth(fm, secTicks)）。
- 副轴开启时 paintPlot/locateHover/命中几何全部 inner + 各自分域；关闭时逐值同旧
  （零回归红线）。
- 参考线（foldReferenceDomain）只并入主轴域（家族口径）。

## 3. 自检门禁（TDD）

1. 零回归：未登记 any → 渲染逐字节 samePixels（从未登记 vs 登记→清除回环）。
2. 分域：主 0..1000 / 副 0..100 → 副值 50 落 inner 垂直中点 ±1px（像素探针）。
3. 右脊线/刻度/名称出现；innerPlot.width = lastPlot.width − band。
4. hover 命中副轴系列点（hitSeries 正确）。
5. IAE（axis=2/null series）；身份语义（登记不随 add/remove 串位）。
6. 退化：副轴全 NaN；全部系列登记副轴。

## 4. 任务分解

### Task 1: 登记与渲染接入
- [ ] RED：selfCheck §3-1/2/3/5 全断言。
- [ ] GREEN：登记 API + 双域计算 + inner 收缩 + paintSecondaryYAxis 接线 + 命中分域。
- [ ] build.bat → 0。提交 `feat(chart): 散点图双 Y 轴接入（V2+ 并行批 A）`

### Task 2: hover/退化/文档
- [ ] RED：§3-4/6。
- [ ] GREEN：locateHover 分域收尾 + 退化路径 + scatterchart.md「双 Y 轴」节（片段可编译）。
- [ ] build.bat → 0。提交 `feat(chart): 散点双轴 hover 分域与退化闭合（V2+ 并行批 A）`
