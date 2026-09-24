# SPC 统计工具 + AstControlChart 控制图设计（P1-D②③）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-D②③；消费 P1-D① 参考线/派生墨裁定
范围声明：V1 交付 I 图（单值控制图）+ Nelson 1-4 判异 + Cp/Cpk 角标；MR 联图 V2（数据经 SpcStatistics 暴露）。

## 1. 目标

硅片厂 SPC 起步能力：单值序列 → I-MR 统计量（CL/UCL/LCL，σ̂=MR̄/d₂）→ Nelson 1-4 判异标红 → Cp/Cpk 能力角标。两个新文件：`chart/SpcStatistics`（纯函数）+ `ui/AstControlChart`（组件）。

## 2. `chart/SpcStatistics`（final + 私有构造，全静态，零 UI 依赖）

```java
double mean(double[] v)
double[] movingRanges(double[] v)            // MR_i=|x_i−x_{i−1}|，长度 n−1
double meanMovingRange(double[] v)           // MR̄
double sigmaFromMR(double[] v)               // σ̂ = MR̄/D2，D2=1.128（n=2 组常量）
double[] imrLimits(double[] v)               // {CL, UCL, LCL}，UCL=CL+3σ̂，LCL=CL−3σ̂
double cp(double[] v, double usl, double lsl)
double cpk(double[] v, double usl, double lsl)
List<Integer> nelsonViolations(double[] v, double cl, double sigma)  // Nelson 1-4 合并升序去重
```

- 校验：v 含 NaN/±∞ → IAE（"values must be finite"）；σ/限值/cp/cpk 要求 n≥2（IAE "at least 2"）；cp/cpk 要求 usl > lsl（IAE，消息附值）。
- 判异（Nelson 1-4，点=单值，cl/σ 由调用方传）：
  - R1：|x−cl| > 3σ；R2：连续 ≥9 点同侧（=cl 断链）；R3：连续 ≥6 点单调升或降（相等断链）；R4：连续 ≥14 点交替上下。
  - **违规标注口径：整段 run 全部点标记**（操作员视角直观）；多规则命中合并升序去重。

## 3. `ui/AstControlChart`（extends AstChart）

```java
AstControlChart chart = new AstControlChart();
chart.setSamples(new double[]{...});      // 唯一数据入口（finite 校验；内部构造 ChartData 类目 1..n）
chart.setSpecLimits(1.05, 0.95);          // 可选；Cp/Cpk 角标依据；clearSpecLimits() 撤销
chart.getViolations();                    // 判异点索引（升序）
chart.getControlLimits();                 // {CL,UCL,LCL}（样本 <2 时 null）
```

- **三控制线组件自绘**（CL 实线 + UCL/LCL 虚线，墨 = `refLineInk` 同款派生——升 protected 或子类自派，现场裁定），**并入值域**（数据极值 ∪ 控制线，再 padding）；**不走用户 addReferenceLine**——规格限 USL/LSL 由用户以参考线自加（组件页示例），两组线互不干扰。
- **判异点常显标红**：danger 派生墨实心圆（r≈4）叠于违规点；hover TipRow 附"违规：Nelson R2"或"正常"。
- **能力角标**：设了规格限时绘图区左上角 caption 文本 `σ̂=…  Cp=…  Cpk=…`（textPrimary）；未设不画。
- hover = 最近点（阈值内）；`hitTestBrush/brushPoints` 空实现（brush V1 不启用）。
- **不做**（V2+）：MR 联图、X̄-R 等子组变体、判异规则可配置、规格线自动绘制、CL 线持久化选择。

## 4. 自检方案

- SpcStatistics：手算样例精确断言（v={10,11,12,10,11} → mean=10.8、MR̄=1.25、σ̂=1.25/1.128、UCL/LCL 对称；Cp/Cpk 手算）；判异四规则各构造专属序列断言违规索引集；IAE（NaN/±∞/n<2/usl≤lsl）。
- AstControlChart：像素断言——三控制线墨迹在位、违规点红标在位（构造含超限点序列）、角标文本墨迹（设规格限时）、无规格限无角标；hover TipRow 文本；对比度（角标/判异点 vs row 底）双主题。

## 5. 构建集成

两个新文件 → build.bat/run-checks.bat 各插两项，标签 /126→/127（T1 SpcStatistics）→/128（T2 AstControlChart），字节安全 python 重编号。
