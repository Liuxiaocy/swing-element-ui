# AstParetoChart 帕累托图设计（P2-C）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-C（阶段二；需求基线 spec §2.1：Pareto 柏拉图是硅片厂质量周报标配）
范围裁定：**V1 = AstParetoChart 自包含**（右轴固定 0-100% 累积刻度——帕累托行业标准，自绘右轴不依赖通用双轴机制）；**通用 series→axis 第二 Y 轴机制 V2 评估**（出现第二个真实消费者时立项，YAGNI——P1-D①/AstControlChart 先例：自治组件交付用户价值、零风险扩散）。

## 1. 目标

质量柏拉图：不良类别降序柱 + 累积百分比折线（右轴 0-100%）+ 80% 参考线——质量周报/不良分析的标配视图。

## 2. 数据与语义

```java
AstParetoChart chart = new AstParetoChart();
chart.setParetoData(new String[]{"划伤","崩边","沾污","异物"}, new double[]{42,27,18,7});
```

- **排序**：内部按值降序（稳定排序——同值保持调用序）；显示顺序即排序后顺序。
- 校验：names/values 非 null、等长（IAE 附长度）；值 finite 且 ≥ 0（Pareto 语义为频次/数量，负值无意义 → IAE 附下标与值）；至少 1 项。
- 累积%：按排序后顺序 `cum_i = Σ_{j≤i} v_j / Σv × 100`（合计 0 → 全部 0%，角标/线不画）。

## 3. 渲染（extends AstChart，paintPlot 自绘——AstControlChart 同款自治先例）

- **左轴（频次）**：数据最大值 ±5% 边距，niceTicks；**右轴（累积%）**：固定 0-100%，刻度 0/25/50/75/100。
- **柱**：降序柱（类目名 x 标签，超宽省略号）；**累积线**：柱顶中心连线（danger 派生墨，P2-A 同款 `ensureContrast(danger, fillBlank, 3.0)`）；**80% 线**：右轴 80% 高度横贯虚线 + 右端"80%"标签。
- **图例/轴标注**：左轴标注与图例"频次"、右轴标注"累积%"、80% 线标签——**经 P1-E AstMessages 键位**（`pareto.legend.count` / `pareto.legend.cumulative`，三包 16→18 键，i18n 框架首个消费者）。
- hover：最近柱 → tip（类目名、频次、占比、累积%）。
- 值域：左轴含最大值即可（柱从 0 起——Pareto 柱零基线）；右轴恒 0-100。
- **不做（V2+）**：通用 series→axis 双轴机制（出现第二个双轴消费者时立项）、"关键少数"高亮（≤80% 累积的前 N 类自动着色——V2 候选）、多系列 Pareto。

## 4. 自检方案（像素+数值）

- 数值：排序稳定性（同值保持调用序）、累积% 手算精确（1e-9）、IAE 全套（null/不等长/负值附下标/空数组）。
- 像素：降序柱高单调不增（首柱最高）；累积线终点触右轴顶（100%）；80% 线 y 位置 = 右轴 80% 高度（±2px）；右轴 100% 刻度文本在位；hover tip 三要素；对比度双主题（柱墨/累积线墨 vs fillBlank ≥3:1、x 标签 ≥4.5）。

## 5. 构建集成

一个新文件 → build.bat/run-checks.bat 挂项 /133→/134；i18n 三包各加 2 键（16→18）。
