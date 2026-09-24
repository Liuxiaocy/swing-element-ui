# ControlChart 单值控制图

SPC 起步能力（I 图）：单值序列自动计算 I-MR 统计量（CL/UCL/LCL，σ̂ = MR̄/d₂，d₂=1.128），
组件自绘三控制线（CL 实线、UCL/LCL 虚线，danger 派生墨、与图表表面 ≥3:1）并入值域
（UCL 高于数据极值时图仍能看到线）；Nelson 1-4 判异点常显 danger 实心圆标红（整段 run
全标）；设规格限时左上角显示 Cp/Cpk 能力角标。hover 命中最近样本点（12px 内）显示
值与判异归因（"违规：Nelson R2"或"正常"）。统计内核 = `org.swelement.chart.SpcStatistics`
纯函数（零 UI 依赖，可单独复用）。

```java
import org.swelement.ui.AstControlChart;

double[] thickness = {9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04, 10.01, 10.02,
        10.05, 9.99, 10.0, 10.01, 9.98, 10.02, 10.03, 10.0, 9.99, 10.01};
AstControlChart chart = new AstControlChart();
chart.setTitle("晶圆厚度 SPC");
chart.setSamples(thickness);  // 唯一数据入口：统计量与判异自动计算
chart.getControlLimits();     // {CL, UCL, LCL}
chart.getViolations();        // Nelson 1-4 判异点索引（升序）
```

## ControlChart 方法

| 方法 | 说明 |
|---|---|
| `AstControlChart()` | 构造 |
| `setSamples(double[])` | 唯一数据入口：全有限校验（NaN/±∞ 抛 IllegalArgumentException，附越界值）；内部构造 ChartData（类目 "1".."n"、单系列 "I"） |
| `getSamples()` | 当前单值样本副本（未设置过为 null） |
| `setSpecLimits(double usl, double lsl)` / `clearSpecLimits()` | Cp/Cpk 角标依据（usl ≤ lsl 或非有限抛 IllegalArgumentException；仅统计口径不绘制线） |
| `getControlLimits()` | {CL, UCL, LCL}（样本 <2 时 null） |
| `getViolations()` | 判异点索引（升序只读视图） |
| `getCapabilitySummary()` | `"σ̂=1.5864 Cp=1.05 Cpk=1.04"` 式摘要；未设规格限/样本 <2/零变异为空串 |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

## 判异口径（Nelson 1-4）

| 规则 | 判异口径 | 标注范围 |
|---|---|---|
| Nelson R1 | 单点越限：&#124;x − CL&#124; > 3σ̂ | 该点 |
| Nelson R2 | 连续 ≥9 点在中心线同侧（=CL 断链） | 整段 run 全部点 |
| Nelson R3 | 连续 ≥6 点持续上升或下降（相邻相等断链） | 整段 run 全部点 |
| Nelson R4 | 连续 ≥14 点交替上下（相邻相等断链） | 整段 run 全部点 |

多规则命中合并升序去重（hover 归因形如"违规：Nelson R2+R3"）。

## 规格限与用户参考线

`setSpecLimits` 只作 Cp/Cpk 统计依据、不绘制线；USL/LSL 规格线由用户经基类
`addReferenceLine` 自加（值自动并入 y 域），与组件自绘的 CL/UCL/LCL 互不干扰：

```java
import org.swelement.ui.AstControlChart;

AstControlChart chart = new AstControlChart();
chart.setSamples(new double[]{0.99, 1.01, 1.0, 1.02, 0.98, 1.01, 1.03, 1.0, 0.99, 1.02});
chart.setSpecLimits(1.05, 0.95);     // 能力角标依据
chart.addReferenceLine(1.05, "USL"); // 上规格限：用户参考线（默认 danger 派生色虚线 + 右端标签）
chart.addReferenceLine(0.95, "LSL"); // 下规格限
```

## V1 边界

- MR 联图为 V2（移动极差序列可经 `SpcStatistics.movingRanges` 自行取用）；
- 样本须全有限（NaN/±∞ 抛 IllegalArgumentException），样本 <2 时不绘制序列且控制限为 null；
- 零变异平线（σ̂=0，如传感器平线/停线）为合法输入：判异为空（无变异无从判异）、
  控制限塌缩为 {CL, CL, CL}、能力摘要为空串，图退化为 CL 处平线；
- 不做：X̄-R 等子组变体、判异规则可配置、规格线自动绘制、CL 线持久化选择。

自检：`java -ea -cp out org.swelement.ui.AstControlChart`
