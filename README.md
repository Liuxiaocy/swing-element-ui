# swing-element-ui

Element UI 风格的 Java Swing 组件库（JDK 8，零依赖）。

## 构建

```
.\build.bat        # 编译到 out/ 并跑全部组件自检
.\run-checks.bat   # 仅跑全部组件自检（含文档-代码一致性校验）
```

> **在 IDEA 中运行**：本项目源码根是 `src/`、编译输出是 `out/`，`pom.xml` 已显式声明
> `sourceDirectory` / `outputDirectory`（与上面命令行的 `-cp out` 一致）。
> 首次打开或改过 `pom.xml` 后，点 **Maven 面板 → Reload All Maven Projects**（或右上角刷新图标），
> 再 `Build → Rebuild Project`，然后对 Demo 的 `main` 右键 Run。
> 若报「找不到或无法加载主类」，通常是 IDEA 的模块输出还停在 `target/classes`（空目录）——
> Reload Maven 项目即可恢复为 `out/`。

## 运行 Demo

```
java -cp out org.swelement.demo.ButtonDemo
java -cp out org.swelement.demo.InputDemo
java -cp out org.swelement.demo.CheckboxDemo
java -cp out org.swelement.demo.RadioDemo
java -cp out org.swelement.demo.SwitchDemo
java -cp out org.swelement.demo.SliderDemo
java -cp out org.swelement.demo.SelectDemo
java -cp out org.swelement.demo.TabsDemo
java -cp out org.swelement.demo.AstTabsDemo
java -cp out org.swelement.demo.AstStepsDemo
java -cp out org.swelement.demo.AstTimelineDemo
java -cp out org.swelement.demo.AstRadioDemo
java -cp out org.swelement.demo.AstCheckboxDemo
java -cp out org.swelement.demo.AstBreadcrumbDemo
java -cp out org.swelement.demo.AstCollapseDemo
java -cp out org.swelement.demo.AstTimePickerDemo
java -cp out org.swelement.demo.AstDatePickerDemo
java -cp out org.swelement.demo.PaginationDemo
java -cp out org.swelement.demo.AstMenuDemo
java -cp out org.swelement.demo.TagDemo
java -cp out org.swelement.demo.ProgressDemo
java -cp out org.swelement.demo.BadgeDemo
java -cp out org.swelement.demo.AlertDemo
java -cp out org.swelement.demo.AstEmptyDemo
java -cp out org.swelement.demo.AstNotificationDemo
java -cp out org.swelement.demo.AstAvatarDemo
java -cp out org.swelement.demo.AstCardDemo
java -cp out org.swelement.demo.AstContainerDemo
java -cp out org.swelement.demo.AstFormDemo
java -cp out org.swelement.demo.AstIconDemo
java -cp out org.swelement.demo.AstLoadingDemo
java -cp out org.swelement.demo.AstPopupDemo
java -cp out org.swelement.demo.AstTableDemo
java -cp out org.swelement.demo.AstAdvancedDemo
java -cp out org.swelement.demo.AstChartDemo
java -cp out org.swelement.demo.FrameworkDemo
```

## 核心自检

```
java -ea -cp out org.swelement.core.Easing
java -ea -cp out org.swelement.core.ElementTheme
java -ea -cp out org.swelement.core.AnimationManager
java -ea -cp out org.swelement.core.theme.ThemeManager
java -ea -cp out org.swelement.ui.AstSelect
java -ea -cp out org.swelement.ui.AstPagination
```

## 设计

见 `docs/superpowers/specs/2026-08-19-swing-element-ui-design.md`

## 组件总览

> 文档列为组件说明页（`docs/components/` 下），Demo 列为可运行的演示类。
> 图表 Demo（`AstChartDemo`）为菜单导航（分类菜单 → 每图一页）。
> 未列出的组件已在 `AstAdvancedDemo` / `FrameworkDemo` 中展示。

| 组件 | 文档 | Demo |
|------|------|------|
| Alert 提示 | [文档](docs/components/alert.md) | AlertDemo |
| Avatar 头像 | — | AstAvatarDemo |
| Badge 角标 | [文档](docs/components/badge.md) | BadgeDemo |
| BarChart 柱状图 | [文档](docs/components/barchart.md) | AstChartDemo |
| BoxPlotChart 箱线图 | [文档](docs/components/boxplotchart.md) | AstChartDemo |
| Breadcrumb 面包屑 | [文档](docs/components/breadcrumb.md) | AstBreadcrumbDemo |
| Button 按钮 | [文档](docs/components/button.md) | ButtonDemo |
| Calendar 日历 | — | — |
| CalendarHeatmap 日历热力图 | [文档](docs/components/calendarheatmap.md) | AstChartDemo |
| CandlestickChart K 线图 | [文档](docs/components/candlestickchart.md) | AstChartDemo |
| Card 卡片 | — | AstCardDemo |
| Carousel 走马灯 | — | — |
| Cascader 级联选择 | — | — |
| Checkbox 多选框 | [文档](docs/components/checkbox.md) | AstCheckboxDemo |
| CloseButton 关闭按钮 | — | — |
| Collapse 折叠面板 | [文档](docs/components/collapse.md) | AstCollapseDemo |
| Container 布局容器 | — | AstContainerDemo |
| DatePicker 日期选择 | [文档](docs/components/datepicker.md) | AstDatePickerDemo |
| Dialog 对话框 | — | — |
| Divider 分割线 | — | — |
| Drawer 抽屉 | — | — |
| Dropdown 下拉菜单 | — | — |
| Funnel 漏斗图 | [文档](docs/components/funnel.md) | AstChartDemo |
| Form 表单 | — | AstFormDemo |
| Gauge 仪表盘 | [文档](docs/components/gauge.md) | AstChartDemo |
| Heatmap 热力图 | [文档](docs/components/heatmap.md) | AstChartDemo |
| Icon 图标 | — | AstIconDemo |
| Input 输入框 | [文档](docs/components/input.md) | InputDemo |
| InputNumber 数字输入 | — | — |
| LineChart 折线图 | [文档](docs/components/linechart.md) | AstChartDemo |
| Loading 加载 | — | AstLoadingDemo |
| Menu 导航菜单 | [文档](docs/components/menu.md) | AstMenuDemo |
| Message 消息 | — | — |
| MessageBox 弹框 | — | — |
| Pagination 分页 | [文档](docs/components/pagination.md) | PaginationDemo |
| PieChart 饼图 | [文档](docs/components/piechart.md) | AstChartDemo |
| Popover 弹出框 | — | AstPopupDemo |
| Progress 进度条 | [文档](docs/components/progress.md) | ProgressDemo |
| RadarChart 雷达图 | [文档](docs/components/radarchart.md) | AstChartDemo |
| Radio 单选框 | [文档](docs/components/radio.md) | AstRadioDemo |
| Rate 评分 | — | — |
| SankeyChart 桑基图 | [文档](docs/components/sankeychart.md) | AstChartDemo |
| ScatterChart 散点图 | [文档](docs/components/scatterchart.md) | AstChartDemo |
| Select 选择器 | [文档](docs/components/select.md) | SelectDemo |
| Slider 滑块 | [文档](docs/components/slider.md) | SliderDemo |
| Sparkline 迷你图 | [文档](docs/components/sparkline.md) | AstChartDemo |
| Statistic 统计数值 | [文档](docs/components/statistic.md) | AstChartDemo |
| Steps 步骤条 | [文档](docs/components/steps.md) | AstStepsDemo |
| Switch 开关 | [文档](docs/components/switch.md) | SwitchDemo |
| Table 表格 | — | AstTableDemo |
| Tabs 标签页 | [文档](docs/components/tabs.md) | AstTabsDemo |
| Tag 标记 | [文档](docs/components/tag.md) | TagDemo |
| TextArea 多行输入 | — | — |
| TimePicker 时间选择 | [文档](docs/components/timepicker.md) | AstTimePickerDemo |
| Timeline 时间线 | [文档](docs/components/timeline.md) | AstTimelineDemo |
| Tooltip 文字提示 | — | AstPopupDemo |
| Transfer 穿梭框 | — | — |
| Tree 树形控件 | — | — |
| Treemap 矩形树图 | [文档](docs/components/treemap.md) | AstChartDemo |
| WaterfallChart 瀑布图 | [文档](docs/components/waterfallchart.md) | AstChartDemo |

## 数据可视化 V5 变更注记

- 新增矩形树图（Treemap：squarify 布局 + 点击下钻）与桑基图（SankeyChart：列分层 + 流量连线）；
  `AstChart` 基类新增框选刷选（`setBrushEnabled` / `addBrushListener`，与 dataZoom 缩放并存，
  散点/折线已消费；柱状等不支持 zoom 的图型 `setZoomEnabled(true)` 抛 IAE）。
- **破坏性收紧**：数值入参对 NaN/±∞ 从静默接受改为拒绝（IAE，消息含 "must be finite"）——
  涉及 Candle（OHLC）、BoxPlotData、ChartZoom、CalendarHeatmapData、HeatmapData（±∞；NaN
  仍为空格语义）、TreemapNode、Squarify、SankeyData、SankeyLayout。完整清单见
  [progress.md](progress.md) V5 段。

## 数据可视化 V6 变更注记

- 色标扩展：新增 `LogColorScale`（对数感知重映射，右偏数据）与 `QuantileColorScale`（分位断点分段线性），
  经 `AstHeatmap.setColorScale` 热切换使用（Demo 热力图页有「对数色标」开关）。

## 数据可视化 V7 变更注记

- 图表导出：`ChartExportUtil.writePNG(component, file, scale, background)` 将任意组件（含全部图表）渲染为高分辨率 PNG（EDT 上调用；Demo「数据可视化」页菜单「导出当前页 PNG」）。

## 文档-代码一致性

`run-checks.bat` 内含 `DocSnippetCheck`：抽取文档中的 ```java 代码块并对照 `out/` 真正编译，
校验 markdown 链接、命令引用真实存在，从机制上防止文档与代码再次漂移。
截图由 `tools/DocScreenshotGen.java` 离屏渲染生成，主题更新后重跑即可刷新。
