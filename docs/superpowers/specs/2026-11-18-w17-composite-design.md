# 长尾 Wave 17：composite 域收尾 设计

- **日期**：2026-11-18
- **状态**：已批准（范围裁定=方案 A 一波全量 66 API/18 组件/7 任务；两裁定随本 spec 落定：MasterDetail.setPageSize 不加登记/Traceability.setTimelineItems 加）
- **来源**：长尾六波分解（2026-11-14 批准）+W17 核实普查（2026-11-18，严格缺失 66/18 组件+部分 2 划出；2 处「W10 已交付 setTitle」标注与 src 不符已计入缺失）
- **分支**：`feat/w17-composite`（自 main@4d7baef）
- **性质**：composite 域收尾——长尾最后一波特大波（66 API/18 组件/7 任务）

## 0. 统一模式（横向纪律——各任务照抄先例）

| 模式 | 先例 | 要点 |
|---|---|---|
| setLoading(boolean) | composite 域先例 AstRecordList :546/AstSectionCard :400 | 覆盖式遮罩或状态切换——照抄两先例形态；javadoc 写死生命周期 |
| setReadOnly(boolean) | composite 域零先例——**本波首例**（ui 域 AstRate :298） | 与既有单向 submitted 锁语义调和（ChecklistCard/IqcCard：readOnly 比 submitted 更强——提交后仍 readOnly；javadoc 写死） |
| 回调型监听 | 已有私有监听器可暴露（BomExplorer/Spc/MasterDetail）照抄既有内部形态转公开；从零新建照 A5 四件套 | 广播逐监听器 try/catch 留痕（W13-T1 先例）；可变负载每监听器独立快照（W16 终审 M-1 先例） |

## 1. 任务分组（7 个/66 API）

### T1 数据视图页族 A（MasterDetailView 6 + ListPage 1 = 7）

| 组件 | API |
|---|---|
| AstMasterDetailView | `setOnSelectionChanged(Consumer<Row>)`（内部 ListSelectionListener :401→refreshDetailFromSelection :417 处挂公开回调）·`updateMasterRow/addMasterRow/removeMasterRow`·`setLoading(boolean)`（统一模式）·`refreshDetail()`（**公开化既有私有 refreshDetailFromSelection :417**——裁定：不另写） |
| AstListPage | `getSelectedRows()`——**已在**（:189 W11 交付），T1 只做 MasterDetail 六件 |

划出：setPageSize（两裁定①不加——文档化间接路径已足够，登记即可）。

### T2 数据视图页族 B（CrudPage 7 + ScheduleBoard 2 = 9）

| 组件 | API |
|---|---|
| AstCrudPage | `setFilterValues(Map)`·`resetFilter()`·`getFilterBar()`（**public 化包私有测试钩子 getFilterBarForTest :1945**——同源口径命名转正）·`setOnLoaded(Runnable)/setOnLoadError(BiConsumer<Throwable>)`（异步流程 onSuccess/onFailure 私有点挂公开回调）·`setLoading(boolean)`（**composite 域新概念**——统一模式首落 CrudPage：异步回填期遮罩/禁用）·`setRowActions(List<String>,BiConsumer<Integer,String>)`（行级操作扩展——与固定 CRUD 并存，javadoc 写死关系） |
| AstScheduleBoard | `removeOrder(String orderNo)`·`setLoading(boolean)`（findOrder W15 已交） |

### T3 流程卡片族（Approval 2 + Checklist 3 + DescCard 2 + Iqc 5 = 12）

| 组件 | API |
|---|---|
| AstApprovalView | `addRecord(ApprovalRecord)`·`setComment(String)`（getRecords/getComment 已在） |
| AstChecklistCard | `setOnItemChanged(BiConsumer<Item,Boolean>)`·`setReadOnly(boolean)`（**统一模式+与 submitted 锁调和**：readOnly 覆盖 submitted 两态均拒改；setItems 重置 submitted=false 后 readOnly 仍持续——javadoc 写死）·`loadResults(Map<String,Boolean>)` 回显 |
| AstDescCard | `setEditable(boolean)`（**隐藏编辑钮**——与 setEditing 进入/退出编辑态语义区分 javadoc 写死）·`setOnBeforeSave(Predicate)`（保存路径前置拦截——false 阻止） |
| AstIqcCard | `setResults(ItemResult[],concession,submitted)` 整态灌入·`reopen()`（**撤销提交单向锁**——submitted 回 false，javadoc 写死与 judge/setConcession 拒绝语义的关系）·`setOnItemJudged(BiConsumer)`·`setReadOnly(boolean)`（submitted 锁调和同 Checklist）·`setTitle(String)`（**核实发现：composite 未转发 ui/AstCard.setTitle**——补转发，非 W10 已交） |

### T4 状态面板族（KpiBoard 2 + RecordList 4 + SectionCard 3 + ShellPage 3 = 12）

| 组件 | API |
|---|---|
| AstKpiBoard | `removeKpi(String title)`·`setLoading(boolean)`（getKpis W15 已交） |
| AstRecordList | `setOnRecordClick(BiConsumer<Record,MouseEvent>)`·`setOnCheckedChanged(BiConsumer<Record,Boolean>)`·`addRecord(Record)`·`removeRecord(Record)`（内部 MouseAdapter :772/ItemListener :813 挂公开回调） |
| AstSectionCard | `setOnTabChanged(BiConsumer<Integer,Integer>)`·`setOnCollapsedChanged(Consumer<Boolean>)`·`setTitle(String)`（**核实发现：composite 未转发**——补转发+getTitle 已在） |
| AstShellPage | `addPage(String parentId,NavItem item)`·`removePage(String id)`·`setPageExtra(String id,JComponent)`（nav 静态树增删+extra 槽从零建） |

### T5 追溯与报工族（ToolLife 6 + Traceability 4 + WorkOrder 5 = 15）

| 组件 | API |
|---|---|
| AstToolLifeView | `addTool(ToolItem)`·`findTool(String)`·`setOnToolClicked(BiConsumer<ToolItem,MouseEvent>)`·`setReplaceGuard(Predicate<ToolItem>)`（replace 前置拦截——false 阻断）·`setReadOnly(boolean)`（**composite 域零先例——统一模式落 ToolLife 首例**：替换/报工路径拒改）·`setLoading(boolean)` |
| AstTraceabilityView | `setSelected(String lot)/selectLot(String lot)`·`clearTrace()`（**新开通道不走 setTrace(null) IAE**——树空态路径）·`setTimelineItems(List<AstTimeline.Item>)` 富 Item 重载（setTimeline(String) 既有保留）·`setLoading(boolean)` |
| AstWorkOrderReportPage | `removeReport/updateReport`·`setSubmitting(boolean)`+**异步通道**（`setOnReport(BiConsumer<ReportEntry,Consumer<Boolean>>)`——回调收尾后落列/拒绝；同步 onReport 既有保留——两通道共存 javadoc 写死）·`setReadOnly(boolean)`·`setFormValues(String station,String team,...)`（值填充≠选项列表 setter） |

### T6 导航与 SPC 族（Bom 3 + Handover 2 + Spc 7 = 12）

| 组件 | API |
|---|---|
| AstBomExplorerView | `setOnSelect(Consumer<BomNode>)`·`select(BomNode)`·`selectByMaterial(String)`（展开定位——既有 expandAll :252 通道+树定位） |
| AstHandoverLog | `setCurrentUser(String)`（from/to entry 级字段的班次级口——javadoc 写死关系）·`addTodo(TodoItem)`（setTodos 全量替换外的增量口） |
| AstSpcAnalysisPage | `clearSpecLimits()`（**javadoc :79 明文已知留白——立项即补**）·`appendSamples(double[])` 增量·`setOnViolationClicked(BiConsumer<Integer,Integer>)` 违规点点击回调·`isShowMr()/getSubgroupSize()` 透出·`setOnModeChanged(IntConsumer)`（segmented :131 私有接线暴露）·`setLoading(boolean)` |

### T7 交付面

demo 18 组件并入既有页一景（强持有+i18n 四源）；docs composite 域 ≈18 篇方法节（实际篇名；示例真编译+注释值实跑核对）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目置段首。

## 2. 不做

MasterDetail.setPageSize（裁定①不加登记）；Traceability.setTimelineItems 的 String 近似重复口（setTimeline 已覆盖纯文案）；Notification/Message.key 维度扩展（W14 已裁）；Candlestick OHLC 点击回传（W6 留长尾）。

## 3. 兼容性

纯新增为主；**无全局行为变化**（Loading/ReadOnly 逐组件新概念、回调纯新增）；IqcCard.reopen/CrudPage setLoading 为状态面新概念零破坏；AstIqcCard/AstSectionCard setTitle 为补转发（对齐 ui/AstCard 既有）；统二模式（Loading/ReadOnly）javadoc 与先例形态写死。
