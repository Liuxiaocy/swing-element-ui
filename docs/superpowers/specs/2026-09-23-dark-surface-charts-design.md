# 暗色表面分层 + 图表演示恢复 设计

日期：2026-09-23
状态：已确认（用户裁定：范围=浮层+页面卡片；图表形态=每图一页）

---

## 1. 问题一：暗色浮层/卡片与背景同色

**根因**：P2"暗色白底回归"整改把浮层组件底色统一 token 化为 `fillBlank`（解决了暗色白底浅字），但暗色 `fillBlank = 0x141414` 与页面背景同值——浮层（对话框/抽屉/气泡/弹层）失去"抬高一级"的区分度。用户反馈"部分黑色组件颜色和背景黑色同色"。

受影响面（grep 实证）：AnimatedPopup（全部下拉弹层）、AstTooltip（plain 气泡）、AstDrawer（卡片+标题栏）、AstMessageBox、AstNotification（卡片）、AstPopover（卡片+头部）、AstDialog（DialogCardPanel）；另有页面内 AstCard 暗色底同问题。

## 2. 方案：浮层表面 token `getOverlaySurface()`

**Token 定义**（语义命名符合 guidelines 纪律）：

```java
// Theme 接口
/** 浮层/卡片表面色：浮在页面之上的表面（对话框、抽屉、气泡、下拉弹层、暗色卡片）。
 *  light = 0xFFFFFF（与浅色 fillBlank 等值，零视觉变化）；dark = 0x262727（提亮一级，
 *  Element Plus 暗色弹层标准色，与 fillLight 同源）。 */
default Color getOverlaySurface() { return new Color(0xFFFFFF); }
```

- `ElementDarkTheme` 覆写返回 `new Color(0x262727)`；`ElementLightTheme` 用默认（不覆写）。
- **浅色零变化**：0xFFFFFF 与浅色 fillBlank 逐像素等值。
- ThemeManager selfCheck token 断言矩阵补：light=0xFFFFFF、dark=0x262727。

**替换清单**（浮层底 fillBlank → overlaySurface，共 7 组件）：

| 组件 | 位置 | selfCheck 断言同步 |
|---|---|---|
| AnimatedPopup | 弹层面板底 | dark 弹层底断言 |
| AstTooltip | plain 气泡底 | dark 气泡底像素断言（dSample） |
| AstDrawer | 卡片+标题栏 | dark 卡片底/标题栏采样断言 |
| AstMessageBox | 卡片 | （同步核对） |
| AstNotification | 卡片（含 alpha 合成） | 对比度断言底 |
| AstPopover | 卡片+头部 | dark 卡片底像素断言（dSample） |
| AstDialog | DialogCardPanel + 标题/正文对比度底 | title/body on card bg 断言底 |

**AstCard 暗色底提亮**：AstCard 自绘底改读 `theme().getOverlaySurface()`（浅色等值零变化；暗色提亮一级，达成"页面更暗、卡片提亮"的 Element 分层）。hover 阴影/边框不动。

**验收**：全量绿；暗色下 Dialog/Drawer/Popover/Tooltip/下拉弹层/卡片 与页面背景色差可辨（selfCheck 像素断言底值改为 overlaySurface 即机器锚定）；浅色逐像素零变化（fillBlank 与 overlaySurface 同值论证 + 既有浅色断言全过）。

## 3. 问题二：图表演示恢复（CAT_CHART）

**根因**：15 个图表组件的演示仅存在于 AstChartDemo（692 行，五分类 JMenuBar 导航 + 对数色标开关 + 导出 PNG）；demo 收敛退役该 demo 时，Showcase 注册表口径（55 公开组件）未含图表族——可视化演示真空。

**方案**：ComponentShowcase 新增 `CAT_CHART = "图表"` 分类 + 15 个图表 entry（每图一页，用户已裁定）：

Bar / Line / Pie / Scatter / Radar / BoxPlot / Candlestick / Waterfall / Funnel / Gauge / Heatmap / CalendarHeatmap / Sankey / Treemap / Sparkline

- **素材**：`git show d582830:src/org/swelement/demo/AstChartDemo.java`（退役原文）逐页恢复改写为 showcase entry（Supplier 工厂 + 页面构建）。
- **V6/V7 能力回归**：热力/日历热力页内置对数色标开关（`setColorScale`）；每图表页内置"导出 PNG"按钮（`ChartExportUtil`）。
- **SampleCodeCheck 自动覆盖**：图表 entry 配 codeSample（每图 ≥8 行真实 API）→ 纳入既有编译级校验门禁。
- **注册表口径修正**：EXPECTED_COMPONENTS/MIN_REGISTRY/覆盖断言 55→70（+15 图表）；README 组件总览补图表行；"56 = 55+1"注释改"71 = 70+1"。
- **验收**：全量绿；15 个图表 entry 逐页可打开、暗色快照对照可用（图表已 token 化，themeCompare 直接适用）；SampleCodeCheck 编译校验含图表样本。

## 4. 任务划分

| 批次 | 任务 | 内容 | 验收 |
|---|---|---|---|
| T1 | overlaySurface token | Theme default + Dark 覆写 + ThemeManager 断言矩阵 | 单类自检 + 全量绿 |
| T2 | 7 浮层组件 + AstCard 替换与断言同步 | §2 清单 | 暗色像素断言新值 + 浅色零变化 + 全量绿 |
| T3 | CAT_CHART 15 entry + V6/V7 回归 | §3 | 15 页可开 + 编译校验 + 全量绿 |
| T4 | 文档 + 整分支终审 | README/CHANGELOG/progress + 终审修复波 | 终审通过 |
