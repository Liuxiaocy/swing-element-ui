# AstChart 参考线 API 设计（P1-D①）

日期：2026-09-23
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-D①（需求基线 spec §2.1：SPC 控制图前置）
适用：AstLineChart / AstScatterChart / AstBarChart（路线图明确的三个值轴图表）

## 1. 目标

为值轴图表提供横向参考线（数据坐标）：SPC 控制限（CL/UCL/LCL）、目标线、告警阈值的前置能力。
SPC 控制图（P1-D③）直接消费本 API 标三线，无需再改绘制管线。

## 2. API（AstChart 基类）

```java
chart.addReferenceLine(1.2);                       // 默认：无标签、主题 danger 色、虚线
chart.addReferenceLine(1.2, "UCL");                // + 标签
chart.addReferenceLine(1.2, "UCL", Color);         // + 自定线色（null=跟随主题）
chart.addReferenceLine(1.2, "UCL", Color, false);  // + 实/虚线
chart.clearReferenceLines();
List<AstChart.ReferenceLine> lines = chart.getReferenceLines();  // 不可变快照
int n = chart.getReferenceLineCount();
```

- `ReferenceLine`：public static final 类，`public final double value / String label / Color color / boolean dashed`。
- 校验：`value` 非 finite（NaN/±∞）抛 IAE "value must be finite"（对齐 V5 数值契约）；`label` 允许 null。
- 多线允许（SPC 三线场景）；顺序即添加顺序。

## 3. 渲染

- 横向线（`plotY` 数据→像素），画在**网格之后、crosshair/系列之前**（家具层，不遮挡数据）。
- 默认色 = `refLineInk()`（danger 派生墨，见 §5 勘误）；虚线默认（4/4 dash，1px），可实线。
- 标签：caption 字号、`getTextSecondary()`（对比度由主题 token 保证，不随线色走），右对齐于绘图区右缘、线
  上方 `spaceXs` 处（贴顶时改画线下方）；随线裁剪在绘图区内。
- 入场：随 enterP 淡入（alpha 0.15 下限，与散点整体淡入同口径）；不参与折线的左→右 clip 揭示。
- 缩放：参考线用**全量域**（与"y 轴不随窗口跳动"一致），无 zoom 耦合。

## 4. 值域并入（关键设计）

参考线值必须参与 Y 域计算——UCL=1.2 而数据最大 0.9 时图必须能看到线。
基类提供 `protected double[] foldReferenceDomain(double[] dm)`（把全部线值并入 [lo,hi]），
三个子类在各自域计算的**数据扫描之后、padding/退化处理之前**折入：

| 子类 | 域方法 | 折入点 | 备注 |
|---|---|---|---|
| AstLineChart | `private double[] domain()` | `dmin>dmax` 早退之后 | 折入后 padding 照常 |
| AstScatterChart | `double[] domainForTest(boolean isX)` | 同上，仅 `!isX` 分支 | x 域不折入；x-zoom 窗口在其后，不受影响 |
| AstBarChart | `private double[] domain()` | 扫描循环后、退化检查前 | 零基线语义保留（dmin 初始 0d，负参考线可拉负域） |

## 5. 颜色与对比度

- 默认线色为语义色（非文本图形）：selfCheck 断言 light（`#FFFFFF` 表面）与 dark（`getOverlaySurface()`）下
  danger 色 ≥3:1（WCAG 非文本），使用项目现有非文本对比度断言入口。
- 标签文字色 `getTextSecondary()`：主题 token 自带 AA 保证，无需新断言。
- 调用方自定线色不做断言（与系列色同口径：自定色由调用方负责）。

> 勘误（2026-09-23 实施裁定）：light 下 danger #F56C6C 对白底仅 2.90:1，与 ≥3:1 互斥。落地为单点派生墨 `refLineInk() = ElementTheme.ensureContrast(getDanger(), fillBlank, 3.0f)`（light #EF6969 = 3.05:1，dark 原样 6.35:1），主题常量不动；selfCheck 断言有效墨双主题双表面。

## 6. 自检方案

- 基类 selfCheck（匿名桩）：IAE（NaN/±∞）、计数/清空/不可变快照、`foldReferenceDomain` 数学
  （并入/空表恒等）、默认线色双主题 3:1。
- 子类 selfCheck：域扩展断言（加 999 参考线后 `domain()[1] >= 999`，line/bar 用私有 domain()、scatter 用
  domainForTest(false)——selfCheck 同类可调）+ 离屏渲染含线墨迹（线色像素存在）+ 清空恢复。

## 7. 明确不做（YAGNI）

竖直参考线/事件标记、线的 hover 交互、标签防重叠布局、区间带（band）、SPC 判异逻辑（P1-D③ 的活）。

## 8. 文档

`docs/components/linechart.md`、`scatterchart.md`、`barchart.md` 各加"参考线"小节 + 可编译示例
（DocSnippetCheck 真实编译）；CHANGELOG [未发布] 加条目。基类 javadoc 补参考线说明。
