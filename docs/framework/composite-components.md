# 组合组件（Composite）

## 概述

组合组件（`org.swelement.composite` 包）是把多个基础组件按高频业务模式**预先组装、接线并校验**后的成品件——目标是把 demo 中反复手写的多组件拼装（表格+工具栏+筛选+分页+弹窗表单，统计卡+图表卡片墙等）收敛为一行级 API。

与基础组件（`org.swelement.ui`）的分工：

| | 基础组件（ui 包） | 组合组件（composite 包） |
|---|---|---|
| 粒度 | 单一控件（按钮/表格/图表） | 业务模式级组合件（工作台/看板/视图） |
| 定制 | 属性级（setColor/setXxx） | 声明级（Spec 链式/回调/listener） |
| 后缀 | 无固定后缀 | **封闭五后缀**：Page / Dialog / Bar / Board / View |
| 依赖 | ui ↔ core/framework | composite → ui/core/framework **单向**（依赖方向由 LayerBoundaryCheck 门禁把关——全包，含全限定名内联引用） |

**选型口诀**：需要控件级自由度 → 用 ui 包基础件自己拼；需要"开箱即用的业务模式" → 用 composite 包组合件；组合件的每个插槽仍可拿到基础组件本体做深度定制（各件 API 均暴露内部基础件或提供 escape hatch）。

## 场景后缀词表（封闭）

| 后缀 | 语义 | 组件 |
|---|---|---|
| `Page` | 整页工作台（自带布局与数据通道） | AstCrudPage、AstSpcAnalysisPage、AstWorkOrderReportPage、AstShellPage |
| `Dialog` | 模态弹窗聚合 | AstFormDialog |
| `Bar` | 嵌入式条状件 | AstFilterBar |
| `Board` | 看板/墙（N 列卡栅格/呼叫流转） | AstKpiBoard、AstAndonBoard |
| `View` | 视图区聚合（分栏联动/审批） | AstMasterDetailView、AstBomExplorerView、AstTraceabilityView、AstDeviceMonitorView、AstApprovalView |
| `Drawer` | 抽屉面板聚合 | AstFormDrawer |
| `Card` | 卡片聚合（折叠/页签/加载/描述编辑/来料检验） | AstSectionCard、AstDescCard、AstIqcCard |
| `List` | 同构条目组（动态增删）/ schema 富行列表 | AstFormList、AstRecordList |
| `Log` | 日志类聚合（交接班等） | AstHandoverLog |

后缀词表现为 v5（…+Card 批十 / +Log 批十八）。新增组合件必须使用词表内后缀；`tools/LayerBoundaryCheck`（已入门禁）会拒绝违规类名与依赖方向违规（全包，含全限定名内联引用）。

## 组件目录（22 件 + 1 契约）

### 列表与 CRUD

- **[AstCrudPage](../components/crudpage.md)** — CRUD 工作台：AstTable + 工具栏 + 声明式筛选 + 分页 + 弹窗表单 + 脏行提交通道 + 列设置面板。数据双模式：内存 `setData`（前端切片）或 `setDataLoader`（异步分页）。
- **[AstFormDialog](../components/formdialog.md)** — Spec 驱动弹窗表单：FieldSpec 列表一步生成录入弹窗（校验失败抖动聚焦不关窗、异步提交 loading、`FieldSpec.step` 分步表单）。
- **[AstFilterBar](../components/crudpage.md#filterbar)** — 声明式筛选条：TEXT/SELECT/DATE/NUMBER 字段自动装配 + 查询/重置 + 参数收集（`collectParams()`）。

### 看板与视图

- **[AstKpiBoard](../components/kpiboard.md)** — KPI 指标墙：KpiCardSpec 链式（数值滚动/sparkline/±delta 徽标 AA 派生/卡片点击）+ N 列栅格 + `setLiveSource` 实时通道。
- **[AstMasterDetailView](../components/masterview.md)** — 主从视图：左表选择 → 右详情渲染器联动（AstSplit 可拖分栏；V2 支持异步分页装载）。
- **[AstDeviceMonitorView](../components/devicemonitorview.md)** — 设备监控墙：设备卡（状态四色徽标 AA/多指标/sparkline）+ `updateMetric` 实时单点更新（任意线程可调）。

### MES 领域

- **[AstSpcAnalysisPage](../components/spcanalysispage.md)** — SPC 质量分析工作台：控制图（I-MR/X̄-R 切换）+ 判异清单 + Cp/Cpk 能力面板 + 规格限参考线，联动自动刷新。
- **[AstWorkOrderReportPage](../components/workorderreportpage.md)** — 工单报工台：工单信息卡 + 报工录入表单（连续报工语义）+ 今日报工列表 + 合格/不良/报废汇总。
- **[AstBomExplorerView](../components/bomexplorerview.md)** — BOM 浏览器：多阶树表 + 节点详情联动 + 展开收起。
- **[AstTraceabilityView](../components/traceabilityview.md)** — 批次追溯：谱系树（上溯递归）+ 工序时间线。

### 契约与基座

- **DataLoader / PageResult** — 列表类组件的异步数据契约：`load(page, pageSize, filterParams)` 返回 `PageResult(rows, totalCount)`；实现可在任意线程执行耗时部分（组件经 AsyncTasks 包装调度）。

### 批十九：新场景（AstIqcCard）

- **[AstIqcCard](../components/iqccard.md)** — 来料检验（IQC）：检验项目逐项判定（互斥改判）+
  结论建议实时（待检/合格/不合格）+ 让步接收（仅不合格可开，改判自动关）+ 提交（全判才可，
  回调终值/失败索引，全卡锁定）。

### 批十八：新场景（AstHandoverLog）

- **[AstHandoverLog](../components/handoverlog.md)** — 交接班日志：待办移交（勾选即完成 +
  第 N 班滚班警示）+ 交接记录（班次流向 + 待确认→已确认落确认人）；合法流转仅两条，
  持久化归业务。

### 批十七：新场景（AstAndonBoard）

- **[AstAndonBoard](../components/andonboard.md)** — 安灯看板（工位异常呼叫）：统计头 + 呼叫行
  （类型/状态双 tag + 行内响应/解决/升级，按状态显隐）+ 流转 API（非法迁移拒绝，合法迁移
  回调；持久化归业务）+ 状态过滤视图。

### 批十六：新场景（AstApprovalView）

- **[AstApprovalView](../components/approvalview.md)** — 审批视图（报工/变更/放行审批）：状态徽标
  + 记录时间线（五动作节点色）+ 操作区（意见 + 同意/驳回，驳回必填意见门禁）；回调后状态/
  记录归业务驱动（组件不自动改）。

### 批十三：ProComponents 对齐续（AstDescCard）

- **[AstDescCard](../components/desccard.md)** — 描述卡（ProDescriptions 对应）：键值 ItemSpec
  schema + 浏览（AstDescriptions 列数可配）↔编辑（AstDynamicForm 必填校验白得）切换；保存
  落值+SaveListener 回调，失败留编辑态；值取已提交口径；编辑控件类型可选
  （批十四 V2 SELECT/DATE 等）+ 取消编辑。

### 批十：ProComponents 对齐续（AstSectionCard）

- **[AstSectionCard](../components/sectioncard.md)** — 区块卡（ProCard 对应）：AstCard 壳 +
  折叠（批十二 V2 展开动画——collapse 通道随进度收缩；钮文案双态）+ 页签体（AstTabs 逐页装配）+
  加载覆盖（AstSkeleton，循环仅加载期间）+ 头部附加区 + split 分栏（批十二 V2，AstSplit；批十四垂直方向）；
  三内容模式互斥后设生效。

### 批九：ProComponents 对齐续（AstRecordList）

- **[AstRecordList](../components/recordlist.md)** — 记录列表（ProList 对应）：RecordSpec 五要素富行
  （头像/标题+标签/描述/元信息/操作）+ 数据双模式（内存分页 / RecordLoader 异步 + 在途作废）+
  选择（全选头防反馈环；批十一 V2 跨页勾选持久）+ 加载态（AstSkeleton 协同，循环仅加载期间运行）
  + 过滤通道（setFilterParams 直通 loader / setRecordFilter 内存谓词）+ hover 行高亮
  （批十四 V2，默认开）+ setRowRenderer 逃生舱。

### 批七：ProComponents 对齐（ShellPage/FormList/FormDrawer）

- **[AstShellPage](../components/shellpage.md)** — 工作台壳（ProLayout 对齐）：NavItem 树三区布局（可折叠侧栏/面包屑/userArea）+ `showPage` 页路由 + 折叠记忆。
- **[AstFormList](../components/formlist.md)** — 动态字段组（ProForm 对齐）：GroupSpec 模板生成同构条目组，动态增删/序号重排/按组收集回填。
- **[AstFormDrawer](../components/formdrawer.md)** — 抽屉表单（ProForm 对齐）：FieldSpec 复用 AstFormDialog 语义，抽屉形态（ESC 队列/提交校验门/异步提交恢复）。
- **AstListPage** — 四槽布局容器（filter/toolbar/table/pagination）+ 内存切片 `bind()`；AstCrudPage 的布局基座，简单只读列表页可直接用。

## 快速开始

```java
import org.swelement.composite.*;

// ── 1) CRUD 工作台：表格 + 筛选 + 弹窗表单 + 分页，约十行 ──
AstCrudPage page = new AstCrudPage();
page.setColumns(new AstTableColumn("物料", 120), new AstTableColumn("数量", 80, AstTable.Align.RIGHT));
page.setFilterFields(
        new AstFilterBar.FilterFieldSpec("物料", AstFilterBar.FilterFieldSpec.Type.TEXT),
        new AstFilterBar.FilterFieldSpec("类型", AstFilterBar.FilterFieldSpec.Type.SELECT).options(Arrays.asList("原料", "半成品")));
page.setDataLoader((pg, size, params) ->
        new DataLoader.PageResult(loadFromDb(pg, size, params), countFromDb(params)));   // 你的查询
page.onCreate(() -> AstFormDialog.show(
        frame, "新增物料", newSpecs(), values -> { insertDb(values); return true; }));
page.setRowEditor((table, rawRow) -> editDialogFor(table, rawRow));
page.setDeleteConfirm(rows -> deleteDb(rows));          // 确认弹窗内置
frame.add(page);

// ── 2) KPI 指标墙 ──
AstKpiBoard board = new AstKpiBoard(4);
board.addKpi(new AstKpiBoard.KpiCardSpec("今日产量").value(12864).unit("件")
        .trend(history).delta(8.2).onClick(() -> showDetail()));
frame.add(board);

// ── 3) 弹窗表单（分步）──
AstFormDialog dialog = new AstFormDialog("物料录入", specs);
dialog.setSteps(Arrays.asList("基本信息", "数量与单位"));
dialog.show(owner, values -> { save(values); return true; });
```

## 组合层开发规范

新增组合件遵循 `component-design-guidelines.md`「组合层规范」节，检查单：

1. 类名 = `Ast + 业务名词 + 词表后缀`，放入 `composite` 包；
2. 依赖单向（不 import 回 composite 的基础层组件），`LayerBoundaryCheck` 门禁通过；
3. selfCheck 含像素/交互断言（默认行为逐位不变 + 新特性 RED-GREEN）；
4. `docs/components/` 文档页（片段经 DocSnippetCheck 真编译）+ README 索引 + demo 演示节（i18n 四份同源）+ run-checks 门禁条目。

各件 V1 边界与深化通道（loader/实时/分步等）见各自文档页「V1 边界」节。
