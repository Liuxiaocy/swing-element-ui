# 组件分类三方映射（layer · 演示分类 · 文档侧边栏）

同一组件在本仓库有三个分类归属，互相不等价：**目录分层**（`docs/generated/components.json` 的 `layer`）、**演示菜单分类**（Showcase 注册表 `CAT_*`）、**文档侧边栏分组**（[sidebar](../sidebar.md)）。本文把三者对齐到同一张表，用于回答三个问题：这个组件属于哪一层、文档页在哪、演示里点得到吗。

- 基线：2026-12-26（目录 140 条 = `ui` 116 / `composite` 24；演示注册表 139 条 Entry；组件文档页 137 篇）
- 数据来源：`docs/generated/components.json`（CatalogGen 生成，勿手改）、`src/org/swelement/demo/showcase/*.java` 的 `reg(...)` 调用、[sidebar](../sidebar.md)
- 清单口径裁定：**以目录 `layer` 字段为准**。分层口径下「基础组件」= `org.swelement.ui` 全部 116 条；演示菜单里的「基础组件」只有 11 件（Button/Icon/StyledLabel/Ellipsis/Tag/Divider/Card/Avatar/AvatarGroup/Badge/Container），是前者的子集，不能当作全集使用。

## 1. 三套口径

| 口径 | 定义位置 | 规模 | 用途 |
|---|---|---|---|
| 分层 `layer` | `docs/generated/components.json`（分层定义见 `docs/superpowers/specs/component-design-guidelines.md` §2.1） | 140 条（`ui` 116 / `composite` 24） | 机器可读的唯一分类轴；组件清单全集的依据 |
| 演示分类 | `ShowcaseKit.java` 的 `CAT_BASIC / CAT_INPUT / CAT_DATA / CAT_CHART / CAT_FEEDBACK / CAT_NAV / CAT_OTHER / CAT_COMPOSITE / CAT_LAYOUT / CAT_A11Y`，显示名在 `messages*.properties` 的 `demo.category.*` | 139 条 Entry（含 9 条非组件演示页） | 演示中心菜单分组；组件是否能被肉眼验收 |
| 文档侧边栏 | [sidebar](../sidebar.md) | 137 篇页面（覆盖目录 140 条：`crudpage.md` 一页共用覆盖 3 条聚合件，`AstProgressOverlay` 落在 framework 域；分组：表单 / 数据展示 / 导航 / 反馈 / 图表 / 布局 / 聚合业务件 / 其他） | 阅读导航；页面是否可达 |

三者是三种目的不同的切法：`layer` 表达代码依赖方向，演示分类表达交互族与页面形态，侧边栏表达阅读顺序。**不存在也不追求一一对应**，但任何一处新增/删除都必须在本表留下可见的差异说明。

## 2. 基础组件（`layer=ui`，116 条）映射表

按侧边栏分组排序，组内按类名字典序。「演示分类 —」表示该组件没有被单独注册进演示注册表（原因见 §3）。

| 组件 | 文档页 | 演示分类 | 侧边栏分组 |
|---|---|---|---|
| `AstAutoComplete` | [autocomplete.md](../components/autocomplete.md) | 输入组件 | 表单 |
| `AstButton` | [button.md](../components/button.md) | 基础组件 | 表单 |
| `AstCalendar` | [calendar.md](../components/calendar.md) | 输入组件 | 表单 |
| `AstCascader` | [cascader.md](../components/cascader.md) | 输入组件 | 表单 |
| `AstCheckbox` | [checkbox.md](../components/checkbox.md) | 输入组件 | 表单 |
| `AstColorPicker` | [colorpicker.md](../components/colorpicker.md) | 其他 | 表单 |
| `AstDatePicker` | [datepicker.md](../components/datepicker.md) | 输入组件 | 表单 |
| `AstDynamicForm` | [dynamicform.md](../components/dynamicform.md) | 输入组件 | 表单 |
| `AstFloatField` | [floatfield.md](../components/floatfield.md) | 输入组件 | 表单 |
| `AstForm` | [form.md](../components/form.md) | 输入组件 | 表单 |
| `AstInput` | [input.md](../components/input.md) | 输入组件 | 表单 |
| `AstInputNumber` | [inputnumber.md](../components/inputnumber.md) | 输入组件 | 表单 |
| `AstMentions` | [mentions.md](../components/mentions.md) | 输入组件 | 表单 |
| `AstRadio` | [radio.md](../components/radio.md) | 输入组件 | 表单 |
| `AstRate` | [rate.md](../components/rate.md) | 输入组件 | 表单 |
| `AstScanField` | [scanfield.md](../components/scanfield.md) | 输入组件 | 表单 |
| `AstSearchInput` | [searchinput.md](../components/searchinput.md) | 输入组件 | 表单 |
| `AstSelect` | [select.md](../components/select.md) | 输入组件 | 表单 |
| `AstSlider` | [slider.md](../components/slider.md) | 输入组件 | 表单 |
| `AstSwitch` | [switch.md](../components/switch.md) | 输入组件 | 表单 |
| `AstTextArea` | [textarea.md](../components/textarea.md) | 输入组件 | 表单 |
| `AstTimePicker` | [timepicker.md](../components/timepicker.md) | 输入组件 | 表单 |
| `AstTransfer` | [transfer.md](../components/transfer.md) | 输入组件 | 表单 |
| `AstTreeSelect` | [treeselect.md](../components/treeselect.md) | 输入组件 | 表单 |
| `AstTriStateCheckBox` | [tristatecheckbox.md](../components/tristatecheckbox.md) | 输入组件 | 表单 |
| `AstUpload` | [upload.md](../components/upload.md) | 数据展示 | 表单 |
| `AstAvatar` | [avatar.md](../components/avatar.md) | 基础组件 | 数据展示 |
| `AstAvatarGroup` | [avatargroup.md](../components/avatargroup.md) | 基础组件 | 数据展示 |
| `AstBadge` | [badge.md](../components/badge.md) | 基础组件 | 数据展示 |
| `AstBarcode` | [barcode.md](../components/barcode.md) | 数据展示 | 数据展示 |
| `AstCard` | [card.md](../components/card.md) | 基础组件 | 数据展示 |
| `AstCarousel` | [carousel.md](../components/carousel.md) | 数据展示 | 数据展示 |
| `AstCircularProgress` | [circularprogress.md](../components/circularprogress.md) | 数据展示 | 数据展示 |
| `AstCollapse` | [collapse.md](../components/collapse.md) | 数据展示 | 数据展示 |
| `AstDescriptions` | [descriptions.md](../components/descriptions.md) | 数据展示 | 数据展示 |
| `AstEllipsis` | [ellipsis.md](../components/ellipsis.md) | 基础组件 | 数据展示 |
| `AstEmpty` | [empty.md](../components/empty.md) | 其他 | 数据展示 |
| `AstIcon` | [icon.md](../components/icon.md) | 基础组件 | 数据展示 |
| `AstImage` | [image.md](../components/image.md) | 数据展示 | 数据展示 |
| `AstMarkdown` | [markdown.md](../components/markdown.md) | 数据展示 | 数据展示 |
| `AstProgress` | [progress.md](../components/progress.md) | 数据展示 | 数据展示 |
| `AstQrCode` | [qrcode.md](../components/qrcode.md) | 数据展示 | 数据展示 |
| `AstSkeleton` | [skeleton.md](../components/skeleton.md) | 反馈 | 数据展示 |
| `AstStatistic` | [statistic.md](../components/statistic.md) | 数据展示 | 数据展示 |
| `AstStyledLabel` | [styledlabel.md](../components/styledlabel.md) | 基础组件 | 数据展示 |
| `AstTable` | [table.md](../components/table.md) | 数据展示 | 数据展示 |
| `AstTag` | [tag.md](../components/tag.md) | 基础组件 | 数据展示 |
| `AstTimeline` | [timeline.md](../components/timeline.md) | 数据展示 | 数据展示 |
| `AstTree` | [tree.md](../components/tree.md) | 数据展示 | 数据展示 |
| `AstAffix` | [affix.md](../components/affix.md) | 导航 | 导航 |
| `AstAnchor` | [anchor.md](../components/anchor.md) | 导航 | 导航 |
| `AstBreadcrumb` | [breadcrumb.md](../components/breadcrumb.md) | 导航 | 导航 |
| `AstContextMenu` | [astcontextmenu.md](../components/astcontextmenu.md) | 导航 | 导航 |
| `AstDropdown` | [dropdown.md](../components/dropdown.md) | 导航 | 导航 |
| `AstMenu` | [menu.md](../components/menu.md) | 导航 | 导航 |
| `AstPageHeader` | [pageheader.md](../components/pageheader.md) | 导航 | 导航 |
| `AstPagination` | [pagination.md](../components/pagination.md) | 导航 | 导航 |
| `AstSegmented` | [segmented.md](../components/segmented.md) | 导航 | 导航 |
| `AstSplitButton` | [splitbutton.md](../components/splitbutton.md) | 导航 | 导航 |
| `AstSteps` | [steps.md](../components/steps.md) | 导航 | 导航 |
| `AstTabs` | [tabs.md](../components/tabs.md) | 导航 | 导航 |
| `AstWizard` | [wizard.md](../components/wizard.md) | 导航 | 导航 |
| `AstAlarmPanel` | [alarmpanel.md](../components/alarmpanel.md) | 反馈 | 反馈 |
| `AstAlert` | [alert.md](../components/alert.md) | 反馈 | 反馈 |
| `AstDialog` | [dialog.md](../components/dialog.md) | 反馈 | 反馈 |
| `AstDrawer` | [drawer.md](../components/drawer.md) | 反馈 | 反馈 |
| `AstLoading` | [loading.md](../components/loading.md) | 反馈 | 反馈 |
| `AstMessage` | [message.md](../components/message.md) | 反馈 | 反馈 |
| `AstMessageBox` | [messagebox.md](../components/messagebox.md) | 反馈 | 反馈 |
| `AstModelStatus` | [modelstatus.md](../components/modelstatus.md) | 反馈 | 反馈 |
| `AstNotification` | [notification.md](../components/notification.md) | 反馈 | 反馈 |
| `AstPopconfirm` | [popconfirm.md](../components/popconfirm.md) | 反馈 | 反馈 |
| `AstPopover` | [popover.md](../components/popover.md) | 反馈 | 反馈 |
| `AstResult` | [result.md](../components/result.md) | 反馈 | 反馈 |
| `AstRichTooltip` | [richtooltip.md](../components/richtooltip.md) | 反馈 | 反馈 |
| `AstTooltip` | [tooltip.md](../components/tooltip.md) | 反馈 | 反馈 |
| `AstTypewriter` | [typewriter.md](../components/typewriter.md) | 反馈 | 反馈 |
| `AstBarChart` | [barchart.md](../components/barchart.md) | 图表 | 图表 |
| `AstBoxPlotChart` | [boxplotchart.md](../components/boxplotchart.md) | 图表 | 图表 |
| `AstBulletChart` | [bulletchart.md](../components/bulletchart.md) | 图表 | 图表 |
| `AstCalendarHeatmap` | [calendarheatmap.md](../components/calendarheatmap.md) | 图表 | 图表 |
| `AstCandlestickChart` | [candlestickchart.md](../components/candlestickchart.md) | 图表 | 图表 |
| `AstControlChart` | [controlchart.md](../components/controlchart.md) | 图表 | 图表 |
| `AstFunnel` | [funnel.md](../components/funnel.md) | 图表 | 图表 |
| `AstGantt` | [gantt.md](../components/gantt.md) | 图表 | 图表 |
| `AstGauge` | [gauge.md](../components/gauge.md) | 图表 | 图表 |
| `AstHeatmap` | [heatmap.md](../components/heatmap.md) | 图表 | 图表 |
| `AstLineChart` | [linechart.md](../components/linechart.md) | 图表 | 图表 |
| `AstParetoChart` | [paretochart.md](../components/paretochart.md) | 图表 | 图表 |
| `AstPieChart` | [piechart.md](../components/piechart.md) | 图表 | 图表 |
| `AstRadarChart` | [radarchart.md](../components/radarchart.md) | 图表 | 图表 |
| `AstSankey` | [sankeychart.md](../components/sankeychart.md) | 图表 | 图表 |
| `AstScatterChart` | [scatterchart.md](../components/scatterchart.md) | 图表 | 图表 |
| `AstSparkline` | [sparkline.md](../components/sparkline.md) | 图表 | 图表 |
| `AstTreemap` | [treemap.md](../components/treemap.md) | 图表 | 图表 |
| `AstWaferMap` | [wafermap.md](../components/wafermap.md) | 图表 | 图表 |
| `AstWaterfallChart` | [waterfallchart.md](../components/waterfallchart.md) | 图表 | 图表 |
| `AstColumn` | [column.md](../components/column.md) | — | 布局 |
| `AstGrid` | [grid.md](../components/grid.md) | — | 布局 |
| `AstPanel` | [panel.md](../components/panel.md) | — | 布局 |
| `AstRow` | [row.md](../components/row.md) | — | 布局 |
| `AstSection` | [section.md](../components/section.md) | — | 布局 |
| `AstSpace` | [space.md](../components/space.md) | — | 布局 |
| `AstSplit` | [split.md](../components/split.md) | — | 布局 |
| `AstBacktop` | [backtop.md](../components/backtop.md) | 其他 | 其他 |
| `AstChatList` | [chatlist.md](../components/chatlist.md) | 其他 | 其他 |
| `AstCloseButton` | [closebutton.md](../components/closebutton.md) | 其他 | 其他 |
| `AstCommandPalette` | [commandpalette.md](../components/commandpalette.md) | 其他 | 其他 |
| `AstContainer` | [container.md](../components/container.md) | 基础组件 | 其他 |
| `AstDivider` | [divider.md](../components/divider.md) | 基础组件 | 其他 |
| `AstFloatButton` | [floatbutton.md](../components/floatbutton.md) | 其他 | 其他 |
| `AstRichTooltipManager` | [richtooltipmanager.md](../components/richtooltipmanager.md) | — | 其他 |
| `AstScrollBarUI` | [scrollbarui.md](../components/scrollbarui.md) | — | 其他 |
| `AstTour` | [tour.md](../components/tour.md) | 其他 | 其他 |
| `AstWatermark` | [watermark.md](../components/watermark.md) | 其他 | 其他 |
| `AstProgressOverlay` | [async-and-throttle.md](async-and-throttle.md) | 反馈 | 开发指南 |

### 计数核对

| 按侧边栏分组 | 条数 | | 按演示分类 | 条数 |
|---|---|---|---|---|
| 表单 | 26 | | 输入组件 | 23 |
| 数据展示 | 23 | | 图表 | 20 |
| 图表 | 20 | | 反馈 | 17 |
| 反馈 | 15 | | 数据展示 | 14 |
| 导航 | 13 | | 导航 | 13 |
| 其他 | 11 | | 基础组件 | 11 |
| 布局 | 7 | | 其他 | 9 |
| 开发指南 | 1 | | 未单独注册 | 9 |
| **合计** | **116** | | **合计** | **116** |

## 3. 已知差异与例外（均为现状说明，不是待办清单）

| 差异 | 实例 | 现状与处置 |
|---|---|---|
| 同一组件演示分类 ≠ 侧边栏分组 | `AstUpload`（演示 数据展示 / 侧边栏 表单）、`AstColorPicker`（其他 / 表单）、`AstSkeleton`（反馈 / 数据展示）、`AstEmpty`（其他 / 数据展示）、`AstEllipsis` `AstStyledLabel`（基础组件 / 数据展示） | 接受：演示按交互族归类，侧边栏按阅读顺序归类；本表如实并列，不做统一 |
| 9 条 `ui` 组件未单独注册进演示 | 7 个布局件（`AstRow` `AstColumn` `AstGrid` `AstPanel` `AstSection` `AstSplit` `AstSpace`） | 由布局分类的 `LayoutSystem` 一个页面整体演示，不是单组件 `ExampleEntry`；因此它们不能加入 `ComponentShowcase.EXPECTED_COMPONENTS`（该清单按名逐项断言 Entry 存在） |
| 同上 | `AstRichTooltipManager`、`AstScrollBarUI` | 已文档化豁免：前者是管理器单例、经富文本提示演示页真实调用；后者是滚动条 UI 委托（`Scrollable` 体系的 UI 实现，非组件） |
| 文档页落在框架域 | `AstProgressOverlay` 的 `doc` 字段为 `docs/framework/async-and-throttle.md` | 由 CatalogGen 的映射产生，页面已挂在侧边栏「开发指南」；改路径须走生成器，本轮不动 |
| 文档页文件名不合规 | `docs/components/astcontextmenu.md`（生成器默认口径为「类名去 `Ast` 前缀小写」，即应为 `contextmenu.md`） | 该页在 `CatalogGen.DOC_ALIAS` 中显式登记（源码头注释注明「仅文件名带 ast 前缀」）；手工改名须同时改别名表并重生成目录，本轮仅在侧边栏以 `Contextmenu` 文案挂链，改名另行评估 |
| 目录不收但演示仍注册 | `AstListPage`（`org.swelement.ui` 内的弃用别名，`CatalogGen.EXCLUDED`） | 不计入 116 条；`ComponentShowcase.EXPECTED_COMPONENTS` 仍保留它（演示页真实存在） |
| 聚合层文档页复用 | `docs/components/crudpage.md` 同时服务 `AstCrudPage` / `AstFilterBar` / `AstListPage` | `composite` 24 条对应 22 篇独立页；其中 3 篇（FormDialog/FormDrawer/FormList）挂在侧边栏「表单」组 |
| 非组件演示页 | `A11yDemo`、`LayoutSystem`、`ThemeEditor`、`LLMForm`、`ChartClick`、`LiveMonitor`、`ContentAudit`、`AdvancedInteractions`、`KeyboardTour` | 注册表 139 条 Entry = 130 条组件 Entry + 9 条此类页面；它们没有组件类，因此不进 `components.json`，也不进本表 |

## 4. 维护约定

1. 增删组件：先重跑 `tools/CatalogGen.java` 生成器刷新 `docs/generated/components.json`（禁止手改生成物），再同步 [sidebar](../sidebar.md) 与本文表格。
2. 新增组件文档页：必须同时在 [sidebar](../sidebar.md) 的对应分组挂链。当前覆盖率为 137/137（组件页全集），由 `docs/components` 文件列表与 sidebar 链接集合比对得出。
3. 本页位于 `docs/framework`，会被 `DocSnippetCheck` 校验相对链接（链接目标必须真实存在）。改表时若组件文档改名/移动，链接要同步，否则 `python tools/run-checks.py` 会在文档一致性项报红。
4. 演示注册表规模基线登记在 `ComponentShowcase.MIN_REGISTRY`（当前 139 = 107 条 `ui` 已注册 + 22 条 `composite` + 1 条弃用别名 + 9 条非组件演示页）；增删演示页时该常量与本文 §3 的计数需一并更新。
5. 现状缺口：`run-checks` 里没有「侧边栏覆盖率」这一项门禁，覆盖率目前靠脚本比对得出（`docs/components` 文件集合 vs sidebar 链接集合）。若要防回归，需要在 `tools/` 增一项检查——本轮未做（超出 B0 范围）。
