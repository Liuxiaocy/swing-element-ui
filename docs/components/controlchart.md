# ControlChart 单值控制图

SPC 起步能力（I 图）：单值序列自动计算 I-MR 统计量（CL/UCL/LCL，σ̂ = MR̄/d₂，d₂=1.128），
组件自绘三控制线（CL 实线、UCL/LCL 虚线，danger 派生墨、与图表表面 ≥3:1）并入值域
（UCL 高于数据极值时图仍能看到线）；Nelson 1-4 判异点常显 danger 实心圆标红（整段 run
全标；规则集可配置，默认全四，见下节）；设规格限时左上角显示 Cp/Cpk 能力角标。hover 命中最近样本点（12px 内）显示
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
| `setViolationRules(Collection<SpcRule>)` / `getViolationRules()` | 判异规则集（SPC V2，默认全四；null/空/含 null 抛 IllegalArgumentException，消息附值；标红与 hover 归因只按启用规则，见下节） |
| `getCapabilitySummary()` | `"σ̂=1.5864 Cp=1.05 Cpk=1.04"` 式摘要；未设规格限/样本 <2/零变异为空串 |
| `setShowMr(boolean)` / `isShowMr()` | I-MR 联图开关（默认 false——关闭时渲染与单图逐像素一致；开启后主图下方追加 MR 副图，见下节） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

## 判异口径（Nelson 1-4）

| 规则 | 判异口径 | 标注范围 |
|---|---|---|
| Nelson R1 | 单点越限：&#124;x − CL&#124; > 3σ̂ | 该点 |
| Nelson R2 | 连续 ≥9 点在中心线同侧（=CL 断链） | 整段 run 全部点 |
| Nelson R3 | 连续 ≥6 点持续上升或下降（相邻相等断链） | 整段 run 全部点 |
| Nelson R4 | 连续 ≥14 点交替上下（相邻相等断链） | 整段 run 全部点 |

多规则命中合并升序去重（hover 归因形如"违规：Nelson R2+R3"）。

## 判异规则配置（SPC V2）

不同工厂/产品采用不同判异规则集：`setViolationRules` 任选 Nelson 1-4 非空子集
（默认全四，既有用法零变化）。判异点标红与 hover 归因均只按启用规则——例如仅 R1
时连续同侧 run 不再标注、hover 只报单点越限；规则变更即重算判异并重绘：

```java
import org.swelement.ui.AstControlChart;
import org.swelement.chart.SpcStatistics.SpcRule;
import java.util.EnumSet;

AstControlChart chart = new AstControlChart();
chart.setTitle("薄膜厚度 SPC（仅 R1）");
chart.setSamples(new double[]{9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04, 10.01, 10.02});
chart.setViolationRules(EnumSet.of(SpcRule.R1)); // 仅启用单点越限判异（MES 只关心超限的场合）
chart.getViolationRules();                        // 当前启用规则（不可变快照，默认全四）
```

| 规则 | 一句话口径 |
|---|---|
| `SpcRule.R1` | 单点越出 3σ̂ 即违规 |
| `SpcRule.R2` | 连续 ≥9 点中心线同侧 |
| `SpcRule.R3` | 连续 ≥6 点持续上升或下降 |
| `SpcRule.R4` | 连续 ≥14 点交替上下 |

- `null`/空集/含 null 元素 → IllegalArgumentException（消息附值）；重复元素无害；
- `getViolationRules()` 返回不可变快照（设置时快照语义，调用方集合后续变异不影响）；
- 零变异平线（σ̂=0）判异恒为空，与规则集无关（无变异无从判异）。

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

## I-MR 联图（showMr）

`setShowMr(true)` 开启 SPC 标准双图：主图（I 图，全部能力不变）高度压缩至原约 70%，
间隙 spaceSm 后下方约 22% 为 MR 副图——移动极差柱（primary 派生墨）+ MR UCL 虚线
（danger 派生墨，"MR UCL" 标签）+ 副图右上 "MR" 标注。两图共享类目 x 轴（带中心一致），
x 类目标签移至副图下方。默认关闭——`setShowMr(false)` 渲染与单图逐像素一致：

```java
import org.swelement.ui.AstControlChart;

AstControlChart chart = new AstControlChart();
chart.setTitle("晶圆厚度 SPC（I-MR）");
chart.setSamples(new double[]{9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04,
        10.01, 10.02, 10.05, 9.99});
chart.setShowMr(true);  // 主图下方追加 MR 副图（移动极差柱 + D4 控制上限线）
```

口径说明：

- MR_i = |x_i − x_{i−1}| 绘制在**类目 i+1 中心**（行业惯例：极差归属后点），首类目无柱；
- MR 值域 0..max(D4×MR̄, MR 极值)×1.05；零变异（σ̂=0，全等值）时 MR 全 0、
  MR UCL 线贴副图底；
- 统计口径 = `SpcStatistics.mrLimits(v)` → {LCL, UCL} = {D3×MR̄, D4×MR̄}
  （D3=0、D4=3.267，n=2 移动极差系数；MR̄=0 容忍为 {0,0}，与 imrLimits 的
  σ̂=0 口径一致）；
- 主图 hover/判异点/能力角标/参考线能力不变（hover 命中限定主图区）；MR 副图
  V1 无 hover、无判异。

## V1 边界

- I-MR 联图已入 V1（见上节）；MR 判异、MR hover、X̄-R 子组变体、联动缩放为 V2+
  （MR 序列仍可经 `SpcStatistics.movingRanges` 自行取用）；
- 样本须全有限（NaN/±∞ 抛 IllegalArgumentException），样本 <2 时不绘制序列且控制限为 null；
- 零变异平线（σ̂=0，如传感器平线/停线）为合法输入：判异为空（无变异无从判异）、
  控制限塌缩为 {CL, CL, CL}、能力摘要为空串，图退化为 CL 处平线；
- 判异规则集可配置已入 V1（见上节）；自定义规则谓词（用户注入）、Westgard 等其他
  规则族、每图多规则集为 V2+；
- 不做：X̄-R 等子组变体、规格线自动绘制、CL 线持久化选择。

自检：`java -ea -cp out org.swelement.ui.AstControlChart`
