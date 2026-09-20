# 数据可视化组件 V6 设计文档

日期：2026-09-19
> 实现修订（V6 T3）：ChartPalette 实为 final class（非本稿 §5 所述接口），匿名包装不可行，
> 改为 ChartPalette.overlay 静态工厂逐槽合成——语义与本稿等价，已获裁定（见 progress.md）。
状态：已批准（已实现）
前置：V1-V5 已合入 main（dcdc63e）；V5 spec §9 路线图 + 终审汇总遗留收口

## 1. 背景与目标

V1-V5 已交付 16 类图表组件。V6 为打磨批次：色标家族扩展（对数/分位）、Sankey 列垂直居中、组件级色板覆写 API、name 空串口径对齐、雷达负值语义定案。沿用全部既有约束：JDK 8、零依赖、全自绘、`ui → chart → core` 单向依赖、动画走命名通道、WCAG AA 对比度最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V6 主范围 | 打磨批次（不做 3D 图表——新渲染管线留独立立项） |
| 雷达负值 | 维持现状（负值绘钳圆心+tooltip 显 0），javadoc/文档定案为正式语义 |
| 色板覆写形态 | `AstChart.setPalette(Color...)` 整体替换（palette() 单点拦截全家族生效）；细粒度由既有 Series.setOverrideColor（数据级）覆盖 |
| 色板优先级 | 数据级（Series.overrideColor）> 组件级（setPalette）> 默认表 |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则 |

## 3. LogColorScale / QuantileColorScale（chart 包）

### 3.1 LogColorScale

```java
public final class LogColorScale implements ColorScale {
    public LogColorScale(Color low, Color high)                    // base 默认 10
    public LogColorScale(Color low, Color high, double base)       // base ≥ 2（IAE）；null 色 IAE
    public Color colorFor(double normalized)                       // log 空间线性插值
}
```

- 插值：`t' = log(1 + (base−1)·t) / log(base)`（t ∈ [0,1] 归一后的 log 感知重映射，t'=t 当 base→1 极限），再线性 lerp(low, high, t')。数学上即「对数感知」重映射，端点精确（t=0→low、t=1→high），单调。
- 语义说明（javadoc）：本类是**感知重映射**（对已归一化的 t 做 log 变换），非「值域取对数」——热力图消费方仍先做 `(v−min)/(max−min)` 归一。适用数据分布右偏（少数大值主导线性色标分辨率）的场景。
- selfCheck：端点精确、单调、base 校验、null 色 IAE、base→1 附近与线性近似（容差）、NaN 走 low（ColorScale 契约）。

### 3.2 QuantileColorScale

```java
public final class QuantileColorScale implements ColorScale {
    /** 分位色标：断点递增（IAE），colors.length == breakpoints.length + 1（分段线性）。 */
    public QuantileColorScale(double[] breakpoints, Color[] colors)
    public Color colorFor(double normalized)                       // 断点落段线性插值，越界钳制
}
```

- 断点校验：严格递增（相等/逆序 IAE）、数量匹配 IAE、null IAE。
- selfCheck：断点边界精确（t=断点值→该段终点色）、段内插值、越界钳制、NaN 走首段 low、IAE 组。

### 3.3 热力图消费

AstHeatmap 零改动（ColorScale 接口不变）；Demo 热力图页加「线性/对数」AstSwitch 展示；文档 heatmap.md 增补「色标扩展」节。

## 4. Sankey 列垂直居中

`SankeyLayout` 节点 y 定位从顶对齐改为**列内容垂直居中**：列内容总高（Σ节点高 + (n−1)×gap）< 列可用高（height）时，首节点 y 偏移 `(height − 内容高) / 2`；超出时维持顶对齐（现行为）。守恒不变量不受影响（列内相对间距不变，整体平移）。

selfCheck 更新：居中断言（样本列内容高 < height → 首节点 y > 0 且 (首 y + 内容高 + 末 gap) ≈ height 对称）；既有手算基准若依赖顶对齐需同步平移更新（报告说明）。AstSankey 零改动。

## 5. AstChart.setPalette 组件级色板

```java
/** 组件级色板覆写：null/空参清除覆写；数组元素 null 表示该槽回落默认表。
 *  优先级：数据级（Series.setOverrideColor）> 组件级（本方法）> 主题默认表。
 *  槽位语义 = 系列绝对序（各图自解释）；超槽位循环取模同默认表。 */
public void setPalette(Color... colors)
public void clearPalette()
public boolean isPaletteOverridden()
```

- 实现：`private Color[] paletteOverride`；`palette()` 现有懒解析后，若覆写存在则逐槽 `override[i] != null ? override[i] : resolved.seriesColor(i)` 包装（新建轻量匿名 ChartPalette 或包装类——实现取「包装 resolve 结果」最小形态，ChartPalette 不改）。
- 全家族自动生效（palette() 是唯一色板入口——V1 T3 契约）；`Series.setOverrideColor`（数据级）优先级更高：AstChart.effectiveColor(Series) 现序为 overrideColor > palette——不变，即数据级仍最优先，符合决策表。
- selfCheck（AstBarChart 代表）：setPalette 后柱色像素 = 覆写色；null 槽回落；clearPalette 恢复默认；数据级 overrideColor 仍最优先（混用断言）。

## 6. name 空串口径对齐 + 雷达负值定案

- `TreemapNode.leaf/group`：name 为 null 或 trim 后空 → IAE（对齐 SankeyData 口径）；selfCheck 补空串断言。
- `AstRadarChart` javadoc + `docs/components/radarchart.md`：明确「负值按 0 绘制与提示」为正式语义（V1-V5 现状定案，无代码变更）。

## 7. 自检与验证策略

| 层 | 内容 |
|---|---|
| LogColorScale | 端点/单调/base 校验/NaN/感知重映射性质（中点色偏 high 侧——log 感知） |
| QuantileColorScale | 断点边界/段内/钳制/NaN/IAE 组 |
| SankeyLayout | 居中平移断言 + 既有手算基准平移更新 + 守恒回归 |
| AstChart.setPalette | 覆写像素/null 槽/clear/数据级优先混用 |
| TreemapNode | 空串 IAE |
| Demo | 热力图页线性/对数开关 |

## 8. 交付与接入清单

chart 新增（2）：`LogColorScale.java`、`QuantileColorScale.java`
chart 修改（2）：`SankeyLayout.java`（居中）、`TreemapNode.java`（空串）
ui 修改（1）：`AstChart.java`（setPalette/clearPalette/isPaletteOverridden）
demo：热力图页色标开关
docs：`heatmap.md` 增补色标节、`radarchart.md` 负值语义定案、README 1 行（色标扩展）、progress.md V6 段
bat：build.bat/run-checks.bat 接入 2 项新自检（步号延续 137-138、分母 138）
分支：`feature/data-visualization-v6`

## 9. V7 路线图（方向性）

3D 图表（独立立项）、主题化图表色板全局覆写 UI、热力图日历模式色标联动、图表导出（BufferedImage 高分辨率）。

## 10. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| Sankey 居中更新既有手算基准 | 基准整体平移更新（列内相对量不变），报告逐值说明 |
| setPalette 与四主题切换的交互 | onThemeUpdated 重解析默认表后覆写仍生效（覆写槽独立于主题）——selfCheck 覆盖 |
| LogColorScale 对负值/零数据的适用性 | javadoc 明确正值域语义；热力图消费方归一后 t∈[0,1] 无影响 |
