# 公共 API 覆盖现状台账（工作台账）

阶段三收尾（B4）：公共 API（组件/框架类）的文档与门禁覆盖现状清单 + 待补列表。
**台账性质**——工作台账，非本轮全量补写；每完成一项就把对应行移入「已覆盖」。

> **2026-12-07 说明**：本台账是 2026-09 阶段三的工作快照，其中的数量已过期。现行组件与文档的覆盖情况以 `docs/generated/components.json` 为准。

## 覆盖维度

| 维度 | 说明 |
|------|------|
| selfCheck | 组件自带 `selfCheck()`，`java -ea` 下断言（build.bat 单项 + run-checks.bat 全量，项数以 run-checks.bat 清单为准） |
| 文档页 | `docs/components/<name>.md`（DocSnippetCheck 对示例代码真编译，防文档-代码漂移） |
| README 索引 | `README.md` 组件表行（链接文档页或「—」） |
| Showcase | `ComponentShowcase` 页内演示入口 |

## 已覆盖（组件文档页 75 = 46 既有 + 2 新增（B3）+ 1（Table 收尾）+ 6（批次 B：Form/Cascader/Tree/Dialog/Message/MessageBox）+ 2（组合层 CrudPage/FormDialog，2026-09-30）+ 2（组合层批二 KpiBoard/MasterDetailView，2026-09-30）+ 2（组合层批三 SpcAnalysisPage/DeviceMonitorView，2026-09-30）+ 3（组合层批四 WorkOrderReportPage/BomExplorerView/TraceabilityView，2026-10-01）+ 3（组合层批七 ShellPage/FormList/FormDrawer，2026-10-05——Skeleton 批八统一并入基础件页）+ 1（Skeleton 统一件页，2026-10-06 批八双骨架合一重写）+ 1（组合层批九 RecordList，2026-10-06）+ 1（组合层批十 SectionCard，2026-10-06）+ 1（组合层批十三 DescCard，2026-10-06）+ 1（组合层批十六 ApprovalView，2026-10-06）+ 1（组合层批十七 AndonBoard，2026-10-06）+ 1（组合层批十八 HandoverLog，2026-10-06）+ 1（组合层批十九 IqcCard，2026-10-06））；另有框架页 8 篇，含 README 索引）

图表族（19）：BarChart、LineChart、PieChart、Sparkline、RadarChart、ScatterChart、Gauge、
Funnel、Heatmap、CalendarHeatmap、Treemap、SankeyChart、CandlestickChart、BoxPlotChart、
WaterfallChart、ControlChart、ParetoChart、Gantt、WaferMap。

表单/选择族（13 + Upload）：Button、Input、DatePicker、TimePicker、Select、Slider、Checkbox、Radio、
Switch、ScanField、DynamicForm（B3 新增，建库即带文档页；**尾批 API 增补（2026-09-30 组合层复审）**：
InputType 九型齐全（TEXTAREA/SWITCH/RATE/UPLOAD 展开与值口径）、UPLOAD 字段队列摘要行
「N 个文件，M 个失败」、`getField` 解包返回 AstUpload 本体、build 失败可重试（无半构建残留））、
Upload（V2 备忘池销账新增，建库即带文档页；**尾批 API 增补（2026-09-30 组合层复审）**：队列摘要
三 API `getFileCount`/`getFailedCount`/`getFileNames` + `getFormValue`/`setFormValue`
待补文件名语义（分号串回显、不重建队列条目））、Form、Cascader
（批次 B 新增：Form 覆盖规则全家桶含 RangeRule/DateRangeRule/CrossFieldRule 跨字段、
touched 校验时机、registerValueExtractor 取值注册表、重名 label 身份存储；
Cascader 覆盖 B2 多选叶级勾选/getSelectedPaths）。

导航族（7）：Breadcrumb、Steps、Menu、Pagination、Tabs、Wizard（B3 新增，建库即带文档页；
**尾批 API 增补（2026-09-30 组合层复审）**：`StepValidator.validateMessage()` 错误文案
通道（default 方法零破坏扩展，兜底键 `wizard.validation-failed`）+ `finish()` /
`getCurrentStep()` 导航 API）、
Tree（批次 B 新增：TreeNode 模型/展开折叠/单选/三态复选传播）。

反馈族（8）：Alert、Notification、AlarmPanel、ContextMenu、Progress、Dialog、Message、
MessageBox（批次 B 新增三件套：Dialog 含 Esc/Enter 键位、二次 show 清算、GlassPane
模态；Message 含 key 合并/上限排队/全局门面；MessageBox 含 alert/confirm 口径）。

数据展示族（8）：Badge、Collapse、Descriptions、Empty、Statistic、Table（旗舰组件
AstTable 页，编辑/导出/合并冻结等全量语义，2026-09 收尾）、Tag、Timeline。

框架（8 篇，含 README 索引）：README、getting-started、theme-system、animation-system、
async-and-throttle、i18n、printing、custom-component。

组合层（composite 包，2026-09-30 建层 + demo 批；四维度按现状标注）：

- **AstCrudPage**：selfCheck ✓（`java -ea -cp out org.swelement.composite.AstCrudPage`，
  build.bat 挂项由主线补）/ 文档页 ✓（crudpage.md，双模式 + 三通道 + DirtyBar + V1 边界）/
  README 索引 ✓ / Showcase ✓（聚合组件·增删改查页）；
- **AstFormDialog**：selfCheck ✓（同上路径 formdialog）/ 文档页 ✓（formdialog.md，
  SubmitListener/AsyncSubmitListener 契约 + close/setOnCancel + 九类型清单（A3））/ README 索引 ✓ /
  Showcase ✓（聚合组件·弹窗表单）；
- **AstKpiBoard**（批二）：selfCheck ✓（同上路径 kpiboard，build.bat 挂项由主线补）/
  文档页 ✓（kpiboard.md，KpiCardSpec 链式 + delta AA 派生色 + setKpis 整组刷新 +
  V1 边界）/ README 索引 ✓ / Showcase ✓（聚合组件·指标墙，4 列×3 卡 + 刷新数据 +
  卡点击 toast）；
- **AstMasterDetailView**（批二）：selfCheck ✓（同上路径 masterview，build.bat
  挂项由主线补）/ 文档页 ✓（masterview.md，选择联动三路统一 + renderer 兜底契约 +
  V1 内存边界）/ README 索引 ✓ / Showcase ✓（聚合组件·主从视图，物料 12 行 +
  描述列表联动 + 清除选择）；
- **AstSpcAnalysisPage**（批三）：selfCheck ✓（同上路径 spcanalysispage，build.bat
  挂项由主线补）/ 文档页 ✓（spcanalysispage.md，三模式互斥切换 + 规格限参考线 +
  规则配置 API 表 + 底部双面板联动口径 + V1 边界）/ README 索引 ✓ /
  Showcase ✓（聚合组件·SPC 分析页，30 点含尖峰样本 + 三档样本/规则切换 + 规格限）；
- **AstDeviceMonitorView**（批三）：selfCheck ✓（同上路径 devicemonitorview，build.bat
  挂项由主线补）/ 文档页 ✓（devicemonitorview.md，DeviceSpec 链式 API 表 + 状态四色
  AA 语义表 + updateMetric 实时通道 + V1 边界）/ README 索引 ✓ /
  Showcase ✓（聚合组件·设备监控墙，8 设备 3 列 + 四态徽标 + 800ms 实时扰动 +
  FAULT 卡点击 toast）；
- **AstWorkOrderReportPage**（批四）：selfCheck ✓（同上路径 woreport）/ 文档页 ✓
  （workorderreportpage.md，三区结构 + API 表 + 校验与提交事务语义 + 未设工单行为 +
  V1 边界）/ README 索引 ✓ / Showcase ✓（聚合组件·工单报工台，示例工单
  WO-2026-0448 + 四工位三班组 + 预置三笔报工 + listener 回显 + 清空/重设工单切未设态）；
- **AstBomExplorerView**（批四）：selfCheck ✓（同上路径 bomexplorerview）/ 文档页 ✓
  （bomexplorerview.md，BomNode 链式 + 树表/详情/展开 API 表 + 类型推导语义 + V1
  只读/用量不递归边界）/ README 索引 ✓ / Showcase ✓（聚合组件·BOM 浏览器，三层
  7 节点树表 + 展开收起 + 自定义 renderer 回显 + 重灌 BOM）；
- **AstTraceabilityView**（批四）：selfCheck ✓（同上路径 traceabilityview）/ 文档页 ✓
  （traceabilityview.md，TraceNode 链式 + 谱系/时间线 API 表 + Kind 后缀语义 + V1
  上溯单向边界）/ README 索引 ✓ / Showcase ✓（聚合组件·批次追溯，三层谱系 4 节点 +
  五步时间线 + 节点选择回显）；
- **AstShellPage**（批七）：selfCheck ✓（同上路径 shellpage）/ 文档页 ✓（shellpage.md，
  NavItem 树 + setNav/setTitle/setUserArea/showPage/折叠 API 表 + 双态侧栏/面包屑
  接线裁定 + V1 两级菜单边界）/ README 索引 ✓ / Showcase ✓（聚合组件·工作台壳，
  三组菜单树 + userArea + 折叠切换 + 页回显）；
- **AstSkeleton**（批八统一件，ui 包）：selfCheck ✓（同上路径 skeleton）/ 文档页 ✓
  （skeleton.md，2026-10-06 批八双骨架合一重写：八型 Kind 表 + 双动画风格 SHIMMER/PULSE +
  setActive 交叉淡化 + 间距全 token + V1 边界；组合层类与 skeleton-composite.md 已撤除）/
  README 索引 ✓ / Showcase ✓（反馈分类·骨架屏，八型各一 + TABLE↔设备卡 setActive 切换 +
  扫光/呼吸风格与动画开关六钮）；
- **AstFormList**（批七）：selfCheck ✓（同上路径 formlist）/ 文档页 ✓（formlist.md，
  GroupSpec 模板 + 组管理/取值回填 API 表 + 结构契约 + V1 边界）/ README 索引 ✓ /
  Showcase ✓（聚合组件·动态字段组，预填 2 组 + 增删实操 + 收集值回显）；
- **AstFormDrawer**（批七）：selfCheck ✓（同上路径 formdrawer）/ 文档页 ✓（formdrawer.md，
  FormDialog 同构差异项表 + 承载层差异 + V1 薄变体边界）/ README 索引 ✓ /
  Showcase ✓（聚合组件·抽屉表单，提交/校验失败/Esc 三路回显）；
- **AstFilterBar**：selfCheck ✓ / 文档页 —（无独立页，经 crudpage.md「FilterBar 联动」
  节覆盖规格/值类型/事件边界）/ README 索引 —/ Showcase ✓（经 CrudPage 节
  setFilterFields 声明接线真实实例化，TEXT/SELECT/DATE 三控件）；
- **DataLoader**：selfCheck ✓（PageResult 修正契约 + lambda 形态）/ 文档页 —
  （契约类型，经 crudpage.md「数据双模式」节覆盖线程/参数契约）/ README 索引 —/
  Showcase ✓（经 CrudPage 节「切异步模式」内置示例 loader，80ms 延迟 + 偶发失败路）；
- **AstListPage（迁移注记）**：2026-09-30 自 `org.swelement.ui` 迁入 composite
  （内容零行为改动，四槽布局本职保留）；`org.swelement.ui.AstListPage` 留薄弃用
  别名 extends 本类（bind 等既有调用零破坏，下个大版本删除）——文档/Showcase
  落位沿用既有口径（Showcase·数据展示「列表页」实景）。

**docGap 首批清偿（2026-10-29）**：AutoComplete、SearchInput、CircularProgress、Segmented
四页落地；CatalogGen 的 KNOWN_DOC_GAPS 同日清空，四覆盖校验恢复严格 ERROR 门禁。

**内部件清偿（2026-10-30 遗留清偿批次）**：13 个内部件补独立文档页并入目录
（components.json 121→134，CatalogGen EXCLUDED 同步移出）：RichTooltip、
RichTooltipManager、FloatField、SplitButton、TriStateCheckBox、StyledLabel、
Row、Column、Grid、Panel、Section、Split、Space——selfCheck 此前已在 run-checks.bat
清单（逐项 grep 核实，无补行），DocSnippetCheck 真编译通过（134→147 篇）。

**后续批次补登（2026-10-29 对账 components.json 121 项，此前台账未逐件登记；均已有
文档页且 selfCheck 在 run-checks.bat 清单）**：Affix、Anchor、AvatarGroup、Backtop、
Barcode、BulletChart、ChecklistCard、ColorPicker、CommandPalette、Ellipsis、FloatButton、
Image、Mentions、Popconfirm、QrCode、ScheduleBoard、ToolLifeView、Tour、TreeSelect、
Watermark（SearchInput 见上「docGap 首批清偿」）。

## 待补列表（缺文档页，按用户感知优先级分组）

### 高频（建议先补）

——已清零（批次 B 闭合）：Cascader、Form、Tree 与 Dialog / MessageBox / Message
三件套六篇文档页全部落地；Table 已于收尾批闭合。

### 中频

——已清零（2026-10-29 对账）：InputNumber、TextArea、Transfer、Dropdown、Drawer、
Tooltip、Popover、Loading、Progress、Rate、Calendar、Carousel 均已有文档页；
ProgressOverlay 经 async-and-throttle.md 别名覆盖（CatalogGen DOC_ALIAS）；ListPage
经 crudpage.md 覆盖（2026-09-30 迁入 composite 包，见上方「组合层」迁移注记）；
AutoComplete、CircularProgress、Segmented 本批补齐（见上方「docGap 首批清偿」）。
RichTooltip、FloatField、SplitButton 独立页 2026-10-30 补齐（见上方「内部件清偿」）。

### 低频 / 基础

——已清零（2026-10-29 对账）：Icon（矢量图标目录）、Avatar、Card、Divider、Container、
CloseButton 均已有文档页。StyledLabel、TriStateCheckBox 独立页 2026-10-30 补齐
（见上方「内部件清偿」）。

### 布局族

——已清零（2026-10-30 遗留清偿批次）：Row、Column、Grid、Panel、Section、Split、
Space 七页落地（见上方「内部件清偿」）；体系设计稿仍在
`docs/superpowers/specs/2026-09-21-layout-system-design.md`（过程稿，不校验）。

### 框架类

- 探针/基准三件套（`BenchRunner` / `UiLargeBench` / `MemoryProbe`）——运行口径散落在
  类 javadoc 与 `docs/benchmarks/`，缺汇总页；
- 组件基类四件套（`AstAbstractComponent` / `AstInteractiveComponent` /
  `AstDisplayComponent` / `AstContainerComponent`）——custom-component.md 部分覆盖。

## 约定

1. 新组件自 B3 起建库即带文档页（DynamicForm/Wizard 先例）——缺口只出不进；
2. 补文档时示例代码会被 DocSnippetCheck 真编译——先写代码后写文档，以编译兜底；
3. 每补一页：`docs/components/<name>.md` + README 索引行 + （如适用）Showcase 入口。
