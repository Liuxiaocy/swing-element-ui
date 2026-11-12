# 批次 B：点击回调族（Wave 6）设计

- **日期**：2026-11-12
- **状态**：已批准（范围=全量 18 件一波；方案 A=基类统一事件+独立件按语义签名；三节设计均经用户确认）
- **来源**：审计报告 G 组+域 11/12 P1/P2 点击缺口（docs/superpowers/2026-11-07-api-completeness-audit.md :79/:118/:1129/:1226/:1236/:1254/:1275/:644/:652/:701/:942）
- **分支**：`feat/b-click-callbacks`（自 main@e82a81b，1.12.0 后）
- **性质**：新增交互 API 子系统——基类一处基建+17 处逐件 API+1 处接线修复

## 1. 基建层（AstChart 一处，覆盖 9 子类）

| 项 | 设计 |
|---|---|
| 事件类型 | `ChartClickEvent`（public 静态内部类）：`getCategory()/getSeries()/getMouseEvent()`——几何语义取自命中时 `locateHover` 结果；MouseEvent 原件随附（右键/修饰键/坐标用户可查） |
| 分派点 | 既有 MouseAdapter 的 **mouseReleased**：`dragMode==NONE`（未发生 brush 拖拽）+ 非 zoomBand + 非 legend 区 + `locateHover(x,y)` 非空 → 派发；**仅左键**（BUTTON1） |
| 监听器 | `addChartClickListener(ChartClickListener)/removeChartClickListener`——A5 弱引用多播（WeakListenerList）+持有纪律 javadoc。既有 BrushListener 强引用存量**不动**（guidelines 存量登记先例） |
| HoverInfo 提 public | `HoverInfo`（:282 protected static final）与 `TipRow` 同步评估提 public（tooltipFormatter 的 Function 入参类型已是公开 API 面，内部类可见性是缺口——审计批次 B 内项） |
| 子类覆盖 | Bar/Line/Pie/Scatter/Radar/Waterfall/Pareto/BoxPlot/Candlestick **零改动**获得点击回调（locateHover 已实现；Control 继承 Line 系覆盖）；子类抽查钉 2-3 件（如 Pie 扇区/Bar 柱/Radar 顶点） |
| 验收钉 | selfCheck：注册监听（强持有）→ Robot 合成 click 于已知命中点 → 断言回调收到正确 category/series；拖拽后不派发；zoomBand/legend 区不派发；右键不派发；匿名监听 GC 后不派发（A5 钉） |

## 2. 独立件 10 件逐件 API（A5 弱引用多播成对+持有纪律 javadoc 同款）

| # | 组件 | 新 API | 命中复用 | 回调参数语义 |
|---|---|---|---|---|
| 1 | AstGantt | `addTaskClickListener(BiConsumer<Integer,Integer>)` | hoverRow/hoverBar 既有判定 | (行序, 行内条序) |
| 2 | AstTimeline | `addItemClickListener(Consumer<Integer>)` | :229 mouseMoved 行命中 | 条目序 |
| 3 | AstWaferMap | `addDieClickListener(BiConsumer<Integer,Integer>)` | `dieAt(x,y)` 直用 | (行, 列)——die 码用户自查 |
| 4 | AstHeatmap | `addCellClickListener(CellClickListener)`；`cellAt(Point)` 提 public | 格几何 | (行, 列, 值, MouseEvent) |
| 5 | AstCalendarHeatmap | `addCellClickListener(BiConsumer<LocalDate,Integer>)` | `cellAt(x,y)` 直用 | (该格日期, 该格值) |
| 6 | AstFunnel | `addStageClickListener(Consumer<Integer>)` | hoverIndex | 段序 |
| 7 | AstSankey | `addNodeClickListener(Consumer<String>)`；`addLinkClickListener(Consumer<SankeyData.Link>)` | 命中测试+布局缓存（:43/:70） | 节点名 / 流向对象 |
| 8 | AstTreemap | `addLeafClickListener(Consumer<String[]>)` | hover 叶子矩形索引 | 路径名链（与 hover tooltip 同源） |
| 9 | AstCarousel | `addSlideClickListener(Consumer<Integer>)` | slide 区命中 | 张序；箭头/指示点区**不派发**（既有手势优先） |
| 10 | AstAlarmPanel | `addRowClickListener(Consumer<Integer>)` | 行高模型（ROW_H=32 口径） | 行序；行右缘「确认」按钮区**不派发**（既有 mousePressed 命中优先） |

**通用约束**：分派统一 mouseReleased+左键+无拖拽（既有手势优先仲裁）；每件 selfCheck 补 Robot 合成 click 钉（命中→正确参数派发；非命中区/右键/既有手势区→不派发）。

## 3. 散件 3 件 + Steps 接线修复

| # | 组件 | 设计 |
|---|---|---|
| 1 | AstStyledLabel（P1） | `int getCharIndexAt(Point)` 提公开（computeRuns 包私有能力包装）+ `addRangeClickListener(BiConsumer<Integer, StyleRange>)`（StyleRange 已 public :81） |
| 2 | AstNotification（P1） | **追加 7 参 overload** `show(owner,type,title,message,durationMs,pos,Runnable onClick)`——既有 3 签名零改动；卡片正文点击→run()+关卡；关闭按钮/超时→不回调 |
| 3 | AstTabs（P2） | 核实 `addChangeListener`（:29）接线真实性；新增 `addTabClickListener(Consumer<Integer>)`（点表头即派发——含重复点同页的 @tab-click 口径；closeListeners 强引用存量不动） |
| 4 | AstSteps 接线 | A5 多播字段+注册 API 已在（:109-112），缺命中→fire 分派（审计「实测 0 次」）——只补接线与钉，不加 API |

## 4. 交付面

- demo：18 件各一处实景（图表族集中一页演示基类回调下钻；独立件并入各自页）
- docs：`docs/components/<name>.md` 18+ 篇补事件节（DocSnippetCheck 编译校验）；docs/api 若涉及
- offline.html：手工维护同步——**全量模式扫描收口**（`set[A-Za-z]*Listener`/`add[A-Za-z]*Listener` 模式比对实际公开 API，不靠名单 grep——Wave4 幽灵 API 教训）
- CHANGELOG：新建 `[未发布]` 空段置顶（补 Wave5 遗留 minor）+ 本波 feat 条目累积（1.13.0 后续统一发版——发布时统一升版惯例）
- components.json 经 CatalogGen 门禁自动刷新（禁手工编辑）

## 5. 任务分组（5 个）

T1＝基建层；T2＝矩阵件 4（WaferMap/Heatmap/CalendarHeatmap/Treemap）；T3＝流程序件 4（Gantt/Timeline/Funnel/Sankey）；T4＝面板与散件 6（AlarmPanel/Carousel/StyledLabel/Notification/Tabs/Steps 接线）；T5＝交付面收口（demo/docs/offline 全量扫描/CHANGELOG/全量门禁）。

## 6. 不做

实时数据流 append 族（Sparkline.appendValue 等——批次 B 另一半，后续波次）；AstChart.HoverInfo 之外的全局 hover API 化；既有强引用监听器迁移（存量登记先例）；右键点击派发（留给各件 contextMenu 语义）。

## 7. 兼容性

纯新增 API（18 件零破坏）；Steps 接线与 Tabs changeListener（若核出未接线）=缺陷修复口径（既有注册者自此收到事件）；零视觉变化（不加光标改动）；版本留 [未发布]。
