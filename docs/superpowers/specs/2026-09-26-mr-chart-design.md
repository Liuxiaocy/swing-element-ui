# I-MR 联图设计（SPC V2 首项）

日期：2026-09-26
状态：生效中
来源：P1-D③ spec §7 V2 备忘「MR 联图」+ 终审建议（补 D3/D4 常数即可，零签名改动）
范围裁定：V1 = I 图下方 MR 副图（共享 x 轴：MR 柱 + MR UCL 线 + "MR" 标注）；**不做**：MR 判异（Nelson 仅 I 图）、X̄-R 子组变体、MR 交互 hover（主图 hover 不变）、联动缩放（AstControlChart 无 zoom）。

## 1. 目标

I-MR 标准双图：主图（单值 I 图，既有全部能力不变）下方追加 MR 副图（移动极差柱 + 控制上限），共享类目 x 轴——SPC 标准呈现。

## 2. 统计与 API

### 2.1 SpcStatistics 增量（P1-D② 契约扩展，既有签名零改动）

```java
public static final double D3 = 0.0;      // n=2 子组（移动极差）下限系数
public static final double D4 = 3.267;    // n=2 子组（移动极差）上限系数
public static double[] mrLimits(double[] v)   // {LCL, UCL} = {D3×MR̄, D4×MR̄}（v 全 finite，n≥2）
```

- 校验同族："values must be finite"（复用既有私有校验）；`imrLimits` 对 σ̂=0 的容忍口径（P3-④ 裁定）同样适用于 mrLimits（MR̄=0 → {0,0}，javadoc 声明）。

### 2.2 AstControlChart 增量

```java
public void setShowMr(boolean b)    // 默认 false（既有用法零变化）；true → 主图下方追加 MR 副图
public boolean isShowMr()
```

- 布局：主图高度 = 原高的 ~70%，MR 副图占下方 ~22%（间隙 spaceSm），共享 x 映射（类目带中心一致）。
- MR 副图：极差柱（primary 派生墨，柱顶=|x_i−x_{i−1}|，首柱无）、MR UCL 横线（danger 派生墨虚线 + "MR UCL" 标签）、MR 值域 0..max(MR̄×D4, MR 极值) ±5%；副图右上角 "MR" 标注（textSecondary）。
- 交互：主图 hover/capability/参考线/判异全部不变（仅主图高度变化）；MR 副图无 hover（V1）。
- showMr 时 setSamples 重算 MR 与 mrLimits（σ̂=0 → MR 全 0、UCL 线 y 在副图底——javadoc 声明）。

## 3. 自检方案

- SpcStatistics：mrLimits 手算精确（复用 P1-D② 样例 {10,11,12,10,11}：MR̄=1.25 → UCL=1.25×3.267，LCL=0）；IAE；σ̂=0 容忍。
- 组件像素：showMr=true → MR 柱墨迹在位（首柱位无墨）、UCL 虚线在位、"MR" 标注墨迹；showMr=false → 布局与基线逐像素一致（默认回归）；主图 hover/判异点在 showMr=true 下照常（裁剪到主图区）。
- 对比度：MR 柱墨 vs fillBlank ≥3:1 双主题。

## 4. 明确不做（V2+）

MR 判异、X̄-R 子组变体、MR hover、联动缩放、MR 独立组件化。

## 5. 构建集成

零新文件（SpcStatistics/AstControlChart 改造）；脚本无改动（两组件已在清单）。
