# 聚合组件首期设计：组合层体系 + AstFormDialog + AstCrudPage

> 2026-09-30 · 脑暴五问结论 + §7 分层标识补充后的完整 spec。
> 决策记录：通用优先（MES 领域件后续吃地基）/ 双模式数据契约（内存 + DataLoader）/ 首批两件（CrudPage + FormDialog）/ AstListPage 进化迁移 / FormDialog 用 Spec 驱动。

## 1. 目标与非目标

**目标**：把 demo 中最高频的两类手工拼装（模式 1+2：表格+操作排+筛选+分页，16+3 处；模式 3+6：表单+弹窗，多处）收敛为一行级 API 的组合组件；同时建立组合层与基础层的物理边界（包/命名/依赖方向），让后续聚合件（Board/View/MES 件）有固定落位。

**非目标（YAGNI 留档）**：列设置面板、拖拽列序持久化、服务端排序/筛选协议（filterParams 只传原始值）、URL 状态同步、visibleIf 字段联动、栅格 span、JSON Schema 解析、i18n 运行时刷新。

## 2. 组合层标识体系

- **包**：`org.swelement.composite`（顶层包，与 ui/chart/core/framework 平级）；源码 `src/org/swelement/composite/`。
- **依赖方向**：`composite → ui/core/framework` 单向；反向禁止。门禁 grep 断言（新自检类 CompositeBoundaryCheck 或挂 AstMessages 类似静态检查，run-checks 接入）。
- **命名**：`Ast + 业务名词 + 场景后缀`；后缀词表 v1 封闭枚举 **Page / Dialog / Bar / Board / View**。ui 包（基础组件）禁用五后缀——现状核查零冲突。
- **AstListPage 迁移**：类整体迁入 composite 并进化（见 §5）；`ui/AstListPage` 留薄弃用别名 `extends org.swelement.composite.AstListPage`（@Deprecated，javadoc 指新址），bind() 等既有调用零破坏；下个大版本删除。
- **配套**：api-checklist 增「组合层」分区；ComponentShowcase 注册表加「聚合组件」分类；docs/components/ 平级收录。

## 3. 前置：AstDynamicForm 类型扩展（InputType 补齐 + FormValueProvider 清偿）

新增 InputType：`TEXTAREA`（AstTextArea）、`SWITCH`（AstSwitch）、`CHECKBOX`（AstCheckbox）、`RATE`（AstRate）、`UPLOAD`（AstUpload，值=文件名列表，分号连接）。

同步清偿 FormValueProvider 缺口：AstSwitch（"true"/"false"）、AstCheckbox（同）、AstRate（数字串）、AstUpload（上述列表串）各自实现接口——AstDynamicForm 内私造 ValueCheckbox 的临时包装删除，改用真组件。build() 失败永久冻结行为改为可重试（抛出前状态复位，javadoc 更新）。

## 4. AstFormDialog（composite 包，Spec 驱动弹窗表单）

**API**：
```java
// 快捷门面
AstFormDialog.show(owner, "新增物料", specs, new FormSubmitListener() {
    public boolean onSubmit(Map<String,String> values) { /* 返回 true 关窗；false/异常保窗 */ }
});
// 实例配置（编辑回填场景）
AstFormDialog d = new AstFormDialog("编辑", specs);
d.setInitialValues(map); d.setOkText("保存"); d.setWidth(480); d.setAsync(true /*onSubmit 内可异步，完成前按钮 loading*/);
d.show(owner, listener);
```

**内部结构**：build DynamicForm（扩展后类型系统）→ AstDialog 卡片承载 → 确定=validateForm（失败：首个错误字段抖动聚焦、不关窗；touched 校验/CrossFieldRule 联动全部白得）→ 通过后 onSubmit；取消/Esc/× = 直接关（onCancel 可选回调）。异步模式：按钮 loading（AstButton 既有），onSubmit 返回 false 或抛异常保窗。

**边界**：二次打开防吞卡（AstDialog 既有）；Enter=提交/Esc=取消既有；表单值/校验全权委托 DynamicForm，FormDialog 不重复造表单逻辑。

## 5. AstCrudPage（composite 包，AstListPage 进化）

**类关系（消除歧义）**：`composite/AstListPage` = 迁移后的四槽布局容器（本职不变：四槽 + bind 内存切片）；`AstCrudPage extends composite.AstListPage` 向上生长三通道；`ui/AstListPage` 薄弃用别名 extends composite 版（bind 语义原位）。即"同一类系进化"而非另起炉灶——纯布局用户可继续用 ListPage，CRUD 用户上 CrudPage。

**保留兼容**：四槽布局（filter/toolbar/table/pagination）；static `bind(table, pager, allRows, pageSize)` 内存模式原签名原语义。

**新增三通道**：

1. **DataLoader 双模式**：`setDataLoader(DataLoader)`，接口 `PageResult load(int page, int pageSize, Map<String,Object> filterParams)`（PageResult{List<Object[]> rows; int totalCount}）。设了 loader → 翻页/筛选/刷新均异步加载（AstAsyncTasks，失败走 AstNotification error 不炸页面；可选 loading 提示）；未设 → 内存全量+前端切片（bind 路径）。
2. **CRUD 操作通道**：
   - `onCreate(Runnable)`：工具栏自动出现「新增」主按钮（典型接法一行：`page.onCreate(() -> AstFormDialog.show(..., this::reload))`）。
   - `setRowEditor(BiConsumer<AstTable,Integer>)`：行双击/编辑入口 → 调用方拿表与 rawRow（典型接 FormDialog 回填编辑，提交后 reload）。
   - `setDeleteConfirm(Consumer<int[]>)`：内置 AstMessageBox.confirm → 回调拿选中 rawRows，完成后自动刷新当前页；未配则不出现删除按钮。
   - 行选择模式随 CRUD 配置自动启用（`setRowSelection(SINGLE/MULTI/NONE)`）。
3. **声明式筛选栏 AstFilterBar**（composite 包独立类，可单独用）：
   - `setFilterFields(FilterFieldSpec...)`（label + 控件类型 TEXT/SELECT/DATE/NUMBER + 可选 options/默认值）→ 自动生成控件行 + 「查询」「重置」按钮。
   - 接线自动化：查询/控件回车 → 收集 params（label→当前值）→ loader.load 回第 1 页（内存模式则对全量数据前端过滤：值包含匹配）；重置回默认值。声明式与自备 setFilter 互斥（后者供完全自定义场景，调用方自接线——兼容现状）。

**脏行提交通道**：编辑态表格内置 DirtyBar——`getDirtyRows().length>0` 时表尾自动出现「N 行已修改 [提交] [放弃]」条（AstMessage 计数联动），提交/放弃走 AstMessageBox confirm → commitDirtyRows/discardDirtyRows + reload；`setDirtyBarEnabled(false)` 关闭回退手接（demo 现状路径保留）。

**刷新 API**：`reload()`（当前页重载，双模式通用）、`refreshTotals()`。

## 6. 文件清单

- 新建：`composite/AstListPage.java`（自 ui 迁移，四槽容器本职）、`composite/AstCrudPage.java`（extends 上者，三通道）、`composite/AstFormDialog.java`、`composite/AstFilterBar.java`、`composite/DataLoader.java`+`PageResult.java`（小契约类，可合并单文件）
- 修改：`ui/AstListPage.java` → 薄弃用别名；`ui/AstDynamicForm.java`（类型+可重试）；`ui/AstSwitch/AstCheckbox/AstRate/AstUpload`（FormValueProvider 实现）；`ui/AstButton`（不改动，仅引用其 loading）；ComponentShowcase 两个演示节（CrudPage 演示含双模式切换、FormDialog 演示含异步）；api-checklist/README/CHANGELOG；run-checks +2（FormDialog/CrudPage）+1（组合层边界 grep 自检）。

## 7. 测试策略（库规全套）

- selfCheck 像素/交互断言：FormDialog（校验失败不关窗+抖动聚焦/成功回调值/异步 loading 保窗/Esc 取消/回填正确）；CrudPage（双模式切换不串数据/filterParams 自动收集/重置回默认/脏行条计数与提交流程/DataLoader 异常 Notification 不抛/onCreate·rowEditor·delete 按钮出现与回调/bind 既有语义回归）；FilterBar（控件生成/收集/重置/回车触发）；DynamicForm 新类型（值往返/UPLOAD 列表串/可重试）。
- 兼容性证明：demo 三处 bind() 零改动编译+自检通过。
- 边界断言：composite 包零 ui→composite 反向 import（grep 进 run-checks）。
- 147 门禁全绿 + build.bat 全量。

## 8. 后续目录（本期不做，留档锚点）

AstKpiBoard（Board）、AstMasterDetailView（View）、MES 领域件（工单报工台/设备监控墙/SPC 分析页——吃本期 DataLoader+FormDialog 地基）、AstWizard 错误文案增强、AstUpload→FormDialog 深度联动（文件列展示）。

---

## 批二追加（2026-09-30 · §8 目录兑现）：AstKpiBoard + AstMasterDetailView

沿用 §2 组合层体系（composite 包/后缀/单向依赖），范式与门禁同批一。

### AstKpiBoard（Board 后缀）

```java
public class AstKpiBoard extends org.swelement.framework.AstContainerComponent {
    public static final class KpiCardSpec {          // 链式
        public KpiCardSpec(String title)
        public KpiCardSpec value(double v) / valueText(String s)   // 数值（可动画）或自定义串
        public KpiCardSpec unit(String u)             // 单位后缀
        public KpiCardSpec trend(double... points)    // sparkline（AstStatistic.attachSparkline 既有）
        public KpiCardSpec delta(double pct)          // 环比：正=success 色+▲、负=danger 色+▼（token 取色）
        public KpiCardSpec onClick(Runnable r)        // 卡片头部点击
    }
    public AstKpiBoard(int columns)                   // N 列栅格（AstGrid），列数 clamp 1..6
    public AstKpiBoard addKpi(KpiCardSpec spec)
    public void setKpis(java.util.List<KpiCardSpec>)  // 整组替换（看板刷新场景，重放动画可选参数）
}
```
内部 = AstCard×N + AstStatistic（value/delta/sparkline 聚合在 Statistic 既有能力上，读现状对齐——若 Statistic 无 delta/sparkline API 则本件内自绘小徽标，报告裁定）；卡片等高；空态（0 卡）占 Empty。selfCheck：列数/卡片装配、valueText 直显、delta 双向色向（像素断言）+对比度、sparkline attach、点击回调、setKpis 替换计数、列 clamp。

### AstMasterDetailView（View 后缀）

```java
public class AstMasterDetailView extends org.swelement.framework.AstContainerComponent {
    public AstMasterDetailView()                       // 左 master（AstTable 简列表）+ 右 detail，AstSplit 可拖分栏
    public void setMasterColumns(AstTableColumn... cols)
    public void setMasterData(java.util.List<Object[]> rows)        // V1 内存（loader 留批三）
    public void setDetailRenderer(BiFunction<Integer, Object[], JComponent> r)  // rawRow,行值→详情组件
    public void setDetailPlaceholder(JComponent c)     // 无选择占位（默认 AstEmpty 提示）
    public int getSelectedRawRow()                     // -1 无选择
    public void setSelectedRawRow(int rawRow)          // 程序选中→联动详情
}
```
选择联动：master 行选择变化 → renderer 渲染右侧（渲染失败兜底占位+System.err，不炸）；空选择回占位。selfCheck：初始占位、选中渲染联动（值正确）、切选更新、清选回占位、setSelectedRawRow 程序路、split 分栏存在与拖动不炸、i18n 占位文案键 `masterview.placeholder`。

### 批二不做（留档）

KpiBoard 的 loader/实时通道（setKpis 重放已覆盖）、master 侧 loader/分页（批三 MES 件评估）、虚拟滚动大 master。

---

## 批三追加（2026-09-30 · MES 领域件，吃批一/二地基）：AstSpcAnalysisPage + AstDeviceMonitorView

### AstSpcAnalysisPage（Page 后缀，SPC 质量分析工作台）

```java
public class AstSpcAnalysisPage extends org.swelement.framework.AstContainerComponent {
    public AstSpcAnalysisPage()                       // 布局：顶控制条 + 中控制图 + 底判异/能力面板
    public void setSamples(double[] samples)          // 主数据（I 图口径；X̄-R 由 setSubgroupSize 切）
    public void setSubgroupSize(int n)                // 透传 AstControlChart（0=I 模式）
    public void setShowMr(boolean b)                  // 透传（I-MR；与子组互斥由底层 IAE 兜底）
    public void setViolationRules(org.swelement.chart.SpcStatistics.SpcRule... rules)  // 透传
    public void setLslUsl(double lsl, double usl)     // 规格限 → 底部能力面板 Cp/Cpk + 直方图叠加参考线
    public void setSampleLabels(java.util.List<String> labels)  // 类目标签（时间戳/批次号）
    // 底部自动：判异清单表（AstTable：样本号/违规规则/Nelson 编号）+ 能力面板（AstDescriptions：Cp/Cpk/σ̂/均值）+ 违规点占比
}
```
组合：AstControlChart（主图全能力）+ AstSegmented（I-MR/X̄-R 模式切换）+ AstTable（判异清单）+ AstDescriptions（能力摘要）。**不重复实现统计**——全部经 SpcStatistics 既有公开口径（violatedRulesAt/getViolations/cp 等）。

### AstDeviceMonitorView（View 后缀，设备监控墙）

```java
public class AstDeviceMonitorView extends org.swelement.framework.AstContainerComponent {
    public static final class DeviceSpec {
        public DeviceSpec(String id, String name)
        public DeviceSpec metric(String label, double value, String unit)   // 可多次：多指标
        public DeviceSpec status(DeviceStatus s)             // RUNNING/IDLE/FAULT/OFFLINE
        public DeviceSpec trend(String metricLabel, double... points)      // 指标迷你趋势
    }
    public AstDeviceMonitorView(int columns)                  // 卡墙栅格（同 KpiBoard 列 clamp）
    public void addDevice(DeviceSpec spec) / setDevices(List<DeviceSpec>)   // 整组刷新
    public void updateMetric(String deviceId, String metricLabel, double value)  // 实时单点更新（不重建卡）
    public void setStatus(String deviceId, DeviceStatus s)
    public void setOnDeviceClick(java.util.function.Consumer<String> deviceId)
    public int getFaultCount()                                // FAULT 计数（顶部汇总徽标用）
}
```
组合：AstCard×N（设备卡：状态灯 token 色 + 名称 + 指标行 + sparkline）+ 卡头状态徽标（RUNNING=success 系/RUNNING 呼吸可选不做/FAULT=danger 系脉动/idle=info 系/offline=textSecondary）+ FAULT 卡自动置顶？不做（顺序保持）。**实时通道**：updateMetric 单点改 Statistic 值（400ms 滚动复用）+ trend 尾追。

两件均：组合层依赖单向；i18n 前缀 `spcpage.*`/`devicemonitor.*`；selfCheck 含像素与联动断言；demo/文档/门禁 +2（152→154）收尾批同前两批范式。

---

## 批四追加（2026-10-01 · MES 领域深水区，用户三选）：AstWorkOrderReportPage + AstBomExplorerView + AstTraceabilityView

### AstWorkOrderReportPage（Page 后缀，工单报工台）

```java
public class AstWorkOrderReportPage extends org.swelement.framework.AstContainerComponent {
    public static final class WorkOrder { /* 工单号/物料/计划数/已完成数/工艺路线 getters（纯数据类） */
        public WorkOrder(String id, String material, int planned, int completed) }
    public static final class ReportEntry { /* 报工记录：时间/工位/合格/不良/报废/班组 */
        public ReportEntry(String time, String station, int good, int defect, int scrap, String team) }
    public AstWorkOrderReportPage()
    public void setWorkOrder(WorkOrder wo)               // 顶部工单卡：Descriptions（单号/物料/进度 完成数/计划数 + 进度条）
    public void setStations(java.util.List<String> s)    // 工位下拉数据源
    public void setTeams(java.util.List<String> t)       // 班组下拉
    public interface ReportListener { void onReport(ReportEntry entry, ReportSummary summary); }
    public void setReportListener(ReportListener l)      // 报工提交回调（校验后）
    public void addReport(ReportEntry e)                 // 记录入列（今日列表 + 汇总重算）
    public static final class ReportSummary { int good, defect, scrap; /* getters + 合计 */ }
    public ReportSummary getSummary()
    // 内部：报工表单（内嵌 AstDynamicForm：工位 SELECT/班组 SELECT/合格 NUMBER/不良 NUMBER/报废 NUMBER）
    //      + 提交按钮（FormDialog 风格校验：数字≥0、三项不全为 0）+ 今日报工 AstTable + 汇总 Statistic 行
}
```
边界：不做与 MES 服务端对接（listener 由业务实现）；进度=完成数/计划数（只读展示）。

### AstBomExplorerView（View 后缀，BOM 浏览器）

```java
public class AstBomExplorerView extends org.swelement.framework.AstContainerComponent {
    public static final class BomNode { /* 物料号/名称/用量/单位/类型（原料/半成品/成品）+ 子节点 */
        public BomNode(String material, String name, double qty, String unit)
        public BomNode child(BomNode c)                  // 链式
        public java.util.List<BomNode> children() }
    public AstBomExplorerView()
    public void setBom(BomNode root)                    // 左侧树表（AstTable 树模式：物料/名称/用量/单位/类型五列）
    public void setDetailRenderer(java.util.function.Function<BomNode, JComponent> r)  // 右侧详情（默认 Descriptions 五项）
    public void expandAll() / collapseAll()
    public BomNode getSelected()                         // 当前选中节点（null=未选）
    // 布局：AstSplit 左树表右详情（MasterDetailView 思路但树模式 + BomNode 域类型）
}
```
边界：只读浏览（不做编辑/版本对比）；用量汇总不递归计算（各层用量即该层 BOM 用量，展开可见）。

### AstTraceabilityView（View 后缀，批次追溯）

```java
public class AstTraceabilityView extends org.swelement.framework.AstContainerComponent {
    public static final class TraceNode { /* 批次号/物料/工序/时间/类型（来料/工序/成品/出货）+ 子节点 */
        public TraceNode(String lot, String material, String process, String time, Kind kind)
        public TraceNode upstream(TraceNode n)           // 链式：添加来料/上工序
        public java.util.List<TraceNode> upstreams() }
    public AstTraceabilityView()
    public void setTrace(TraceNode currentLot)           // 中枢批次：上溯谱系（AstTree 展示，节点=批号+物料+工序）
    public void setTimeline(java.util.List<String> steps)// 底部工序时间线（AstTimeline：步骤文案）
    public TraceNode getSelected()
    // 布局：上 60% 谱系树 + 下 40% 时间线（AstSplit 纵向）；节点选中可选联动（详情由外部经 getSelected 拉取）
}
```
边界：上溯单向（正向追溯 = 反转谱系树由业务构造）；不做图数据库查询。

三件均：组合层依赖单向/场景后缀合规；统计零重复（复用基础件能力）；i18n 前缀 `woreport.*`/`bom.*`/`trace.*`；selfCheck 含像素与联动断言；demo/文档/门禁 154→157 收尾同前三批范式。

---

## 批五追加（2026-10-01 · 既有件 V2 深化，用户定向）：四路深化

### V2-1 AstCrudPage 列设置面板

```java
public AstCrudPage setColumnPanelEnabled(boolean b)   // 默认 false；true 时工具栏尾出现「列设置」按钮
// 面板（AstPopover 承载）：每列 AstCheckbox 勾选可见性 + 「恢复默认」；实时生效（列移除/恢复不丢数据）
```
内部经 AstTableColumn 可见性控制（读 AstTableCore 列隐藏现状——若无公开 API 则本批补最小 `setColumnVisible(String title, boolean)`）。

### V2-2 AstKpiBoard 实时通道

```java
public interface KpiValueSupplier { double currentValue(String cardTitle); }   // 单卡取值
public AstKpiBoard setLiveSource(KpiValueSupplier s, int intervalMs)          // 内部 javax.swing.Timer 周期拉取→定位卡→statistic.setValue（滚动复用）；setLiveSource(null) 停表
```
周期任务自熄规范（CONTRIBUTING 条款）：null/组件 removeNotify 停表。

### V2-3 AstMasterDetailView loader 模式

```java
public void setMasterLoader(DataLoader l)            // 代替/共存 setMasterData：异步装载 + AstPagination 底部翻页；detail 渲染契约不变（rawRow 语义=当前页内行号，javadoc 申报）
```
复用批一 DataLoader 契约与 CrudPage 装载范式（seq 防串页）。

### V2-4 AstFormDialog 分步表单（向导式）

```java
public AstFormDialog setSteps(java.util.List<java.lang.String> titles)   // 单页表单切多步：FieldSpec 按添加序分组（步骤分隔符 spec 或均分？——**设计裁定：新增 FieldSpec.step(String) 标记**，无标记归首步）；底部出现步骤指示（AstSteps 迷你）+ 上一步/下一步；每步独立校验（下一步=validateForm 对当前步字段），末步=提交
```
与 AstWizard 的差异（javadoc 申报）：FormDialog 分步=单弹窗内分组录入（无每步自定义内容）；Wizard=任意自定义步骤页。两者互补不合并。

四路均：兼容硬约束（既有 API/默认行为零变化）；i18n 键前缀 `crudpage.colpanel.*`/`kpiboard.live.*`/`masterview.load.*`/`formdialog.step.*`；selfCheck RED-GREEN；demo 增强既有四节（不新增节）；门禁 157 不增项（挂既有四件自检内）。

---

## 批六追加（2026-10-01 · 基础件缺口补齐，组合层绕行根因三处）

### B1 AstTree 节点级渲染定制

```java
public interface NodeStyler {                    // 每节点墨/类型点定制（null=默认）
    org.swelement.core.theme.Theme serverityTheme();  // 不需要——简化：
}
// 简化契约：
public void setNodeStyler(java.util.function.Function<Object, AstTag.Type> kindOf)  
// userObject→AstTag.Type（PRIMARY/INFO/SUCCESS/WARNING/DANGER/null默认）——树绘制时节点前置类型点着色 + 文字墨随类型 token 派生（ensureContrast AA）
public void setNodeLabelFormatter(java.util.function.Function<Object, String> labelOf)  // userObject→显示文案（默认 label 串现状）
```
TraceabilityView 的 Kind 四色即本通道的消费示范（回头接入由后续小批）。

### B2 AstSelect 选中变化监听

```java
public interface SelectionListener { void onSelectionChanged(String value, boolean selected) }  // 单选：value=选中项 value
public void addSelectionListener(SelectionListener l) / removeSelectionListener(SelectionListener l)
// 触发点：选项点击选中/清空选择/clearSelection/setFormValue 生效选择变化；同值重选不触发
```
FilterBar 的 SELECT onParamsChanged 缺口即消费方。

### B3 AstTimeline 可变 items

```java
public void setItems(java.util.List<Item> items)   // 整组替换（同构造守卫），重建内部布局+revalidate/repaint
public void addItem(Item item)                     // 追加（尾部）
```
TraceabilityView.setTimeline 的整体重建即改为 setItems 复用组件。

三处均：默认行为零变化；selfCheck RED-GREEN（含组合层消费方口径的接入断言——B1 树着色像素/B2 触发矩阵/B3 替换后渲染）；i18n 零新键预期。

---

## 批七追加（2026-10-02 · ProComponents 对齐批，用户定向"灵活用栅格/布局/间隔"）：四件

> 对照 ProComponents 缺口分析结论：本批后中后台「壳→表→表单→加载」全链路模板化。全程复用 Space 语义层与 AstGrid/AstRow/AstColumn 布局原语——组合件自身的内部间距**禁止裸数字**，一律走 token（getSpaceXs/Sm/Md/Lg/Xl/Section/Inline/Element/Group）与既有布局件，示范组合层规范。

### P1 AstShellPage（Page 后缀，工作台壳——ProLayout+PageContainer 对应）

```java
public class AstShellPage extends org.swelement.framework.AstContainerComponent {
    public static final class NavItem { /* 菜单项/页面：id/标题/图标键/内容组件/子项 */
        public NavItem(String id, String title, javax.swing.JComponent content)
        public NavItem child(NavItem c)                  // 链式：二级菜单
        public java.util.List<NavItem> children() }
    public AstShellPage()
    public AstShellPage setTitle(String t)               // 顶栏左标题（产品名）
    public AstShellPage setUserArea(javax.swing.JComponent c)  // 顶栏右区（用户头像/退出按钮自备）
    public AstShellPage setNav(java.util.List<NavItem> nav)    // 菜单树 → 侧边 AstMenu（可折叠）
    public AstShellPage setContent(javax.swing.JComponent c)   // 直接内容（不经菜单）
    public AstShellPage showPage(String id)              // 菜单选中 → 内容区换页 + 面包屑刷新
    public String getCurrentPageId()
    public void setOnPageChanged(java.util.function.Consumer<String> id)
    // 内部布局（全部复用布局原语）：
    //   外层 BorderLayout：NORTH=顶栏（AstRow: 标题+折叠钮+弹性+userArea，高度=getControlHeight(DEFAULT)+Space.SM×2 边距）
    //   CENTER=JSplitPane 水平（AstSplit）：左=折叠面板（NavMenu，折叠宽=图标列）右=内容栈（CardLayout）
    //   内容栈每页包 PageContainer 结构：面包屑（AstBreadcrumb，根=产品名）+ 标题行（AstRow: 页标题+弹性+操作区预留）+ 内容
    //   分隔线/间距全走 borderBase token 与 Space 语义档；页面切换动画不做（V1 即换）
}
```
面包屑 = 产品名 › 一级 › 二级（NavItem 树路径自动生成）。折叠 = 侧栏收成图标列（宽 getControlHeight(DEFAULT) 量级）。

### P2 AstSkeleton（Bar 后缀，骨架屏——ProSkeleton 对应）

```java
public class AstSkeleton extends org.swelement.framework.AstAbstractComponent {
    public enum Kind { TEXT, TITLE, AVATAR, CARD, TABLE, LIST }
    public static AstSkeleton of(Kind k, int rows)      // 快捷：骨架行数（CARD/TABLE/LIST 组合内建）
    public AstSkeleton(Kind k) / setRows(int)
    @Override public void paintComponent(...)            // 灰块（fillBase token）+ 圆角(radiusBase)+呼吸动画
                                                        // （AnimationManager "pulse" 通道 alpha 0.55↔1.0，animBase 档，
                                                        //  disable 动画时静态 0.85——与库内动画开关口径一致）
}
```
灰块色 fillBase、行高=当前档位控件高、行距 Space.SM、头像圆、TABLE=表头带+斑马行、CARD=AstCard 尺寸灰壳。间隔全部 Space token。

### P3 AstFormList（Bar 后缀，动态字段组——ProFormList 对应）

```java
public class AstFormList extends org.swelement.framework.AstContainerComponent {
    public static final class GroupSpec {               // 一组的字段模板
        public GroupSpec(AstDynamicForm.FieldSpec... fields)
        public java.util.List<AstDynamicForm.FieldSpec> fields() }
    public AstFormList(String groupLabel, GroupSpec template)  // groupLabel 如「联系方式」→「联系方式 1/2…」行标题
    public void addGroup() / removeGroup(int idx) / getGroupCount()
    public java.util.List<java.util.Map<String,String>> getValues()  // 每组 label→值
    public void setValues(java.util.List<java.util.Map<String,String>> v)  // 回填（组数随之增减）
    // 内部：每组 = AstSection（标题=组标签+序号，头部右侧「删除」textStyle 小按钮）内嵌 AstDynamicForm（组内校验白得）
    //      组间间距 Space.LG（区块级）；底部「添加」DEFAULT 按钮（+ groupLabel）；空态「至少一组」由 min 参数控（V1 min=0）
}
```
组内校验复用 AstDynamicForm（validateForm 子表单级）；AstFormDialog 可直接嵌本件（FormValueProvider 暂不做——值经 getValues 由业务在 onSubmit 组装，V1 边界申报）。

### P4 AstFormDrawer（Dialog 后缀，抽屉表单——DrawerForm 对应；薄变体）

```java
public class AstFormDrawer {
    // 与 AstFormDialog 完全同构的 Spec/配置/SubmitListener 契约（共用内部构建逻辑或镜像实现——裁定：镜像薄壳，
    // 承载从 AstDialog.show 改为 AstDrawer.show，其余契约（校验/异步/分步 setSteps）不变，javadoc 交叉引用）
    public AstFormDrawer(String title, AstDynamicForm.FieldSpec... specs)
    同 setInitialValues/setOkText/setCancelText/setWidth/setAsync/setSteps 链式
    public void show(java.awt.Window owner, SubmitListener listener)
}
```
SubmitListener 复用 AstFormDialog 的接口（同包可见）。

四件均：组合层规范全项（后缀/单向/selfCheck RED-GREEN/文档页/demo 节/门禁 +4→162）；i18n 前缀 `shell.*`/`skeleton.*`/`formlist.*`（P4 零新键复用 formdialog.*）。

## 批九追加（2026-10-06 · ProComponents 对齐续，ProList 对应）：AstRecordList

ProComponents 剩余最大缺口——AstListPage 是纯布局四槽骨架（筛选/工具行/表格/分页），不覆盖
「schema 驱动的富记录行列表」（ProList：头像/标题/标签/描述/右侧操作 + 选择 + 分页）。本批建
`AstRecordList`（List 后缀，词表 v3 内，零词表改动）。

### API 契约

```java
public class AstRecordList extends AstContainerComponent {
    // 行 schema（链式，一实例一行）
    public static final class RecordSpec {
        public RecordSpec(String title)                       // title 必填（null/空 IAE）
        public RecordSpec tag(String text)                    // AstTag INFO（默认档）
        public RecordSpec tag(String text, AstTag.Type type)
        public RecordSpec description(String... lines)        // 0..n 行描述（textSecondary）
        public RecordSpec avatar(char c)                      // 直径 = controlHeight(SMALL) token
        public RecordSpec avatar(char c, java.awt.Color bg)
        public RecordSpec extra(javax.swing.JComponent c)     // 右侧附加区（元信息等）
        public RecordSpec actions(javax.swing.JComponent... cs) // 行操作区（按钮等）
    }
    // 数据双模式（CrudPage 同款语义：后设生效互斥；loader 走 AsyncTasks，回填 EDT + 在途作废 seq）
    public AstRecordList setData(java.util.List<RecordSpec> allRecords)  // 内存全量 + 本地分页
    public AstRecordList setDataLoader(RecordLoader l)                   // 异步分页
    public interface RecordLoader { RecordPage load(int page, int pageSize); }
    public static final class RecordPage {                                 // 修正契约同 DataLoader.PageResult
        public RecordPage(java.util.List<RecordSpec> records, int totalCount)
    }
    // 分页 / 状态
    public AstPagination getPagination()
    public void setPageSize(int n)                    // ≥1，默认 10；改后回页 1
    public void refresh()                             // 内存=重切片当前页 / loader=重取当前页
    public void setLoading(boolean b)                 // 手动加载态（loader 取数期间自动 true）
    public boolean isLoading()
    public int getRowCount()                          // 当前页行数
    public RecordSpec getRecord(int rowInPage)        // 当前页行
    // 选择（V1：勾选按当前页行索引，翻页重置——边界申报；头部全选行随 selectable 出现）
    public void setSelectable(boolean b)
    public boolean isSelectable()
    public int[] getCheckedIndices()                  // 当前页内升序
    public java.util.List<RecordSpec> getCheckedRecords()
    public void setAllChecked(boolean b)
    // 渲染逃生舱
    public interface RowRenderer { javax.swing.JComponent render(RecordSpec record, int rowInPage); }
    public void setRowRenderer(RowRenderer r)         // null = 恢复默认五要素渲染
}
```

### 默认行渲染与视觉

- 行布局：`[checkbox?] [avatar?] [标题+标签行 / 描述行×n] ←拉伸→ [extra] [actions]`；
  行内边距 = spaceSm 上下 / spaceMd 左右，行间 1px borderBase 分隔线（末行无）。
- 标题 fontBase+textPrimary；描述 textSecondary；标签 AstTag；空态 AstEmpty（复用既有键）；
  加载态 = AstSkeleton.of(LIST, 3) 占位（批八统一件协同——loader 取数期间自动进入）。
- 间距全 token；V1 无 hover 高亮 / 无内建筛选（外接 AstFilterBar，V2 通道）。

### 边界与验收

- selfCheck RED-GREEN 全项（装配/IAE/双模式翻页/在途作废/选择/加载/空态/renderer/token/双主题烟雾）；
- 门禁 +1（org.swelement.composite.AstRecordList）→ 171；demo 节入「聚合组件」分类；
  文档页 recordlist.md；i18n 批 25（record-list.select-all 1 键）；README/api-checklist/composite-components 台账同步（组合层 15→16 件）。

## 批十追加（2026-10-06 · ProComponents 对齐续，ProCard 对应）：AstSectionCard

ProCard 是 ProComponents 未覆盖的最后一块常用拼图（卡片壳 + 折叠 + 页签 + 加载态）。组合件
`AstSectionCard`（业务词 Section + 场景后缀 Card——**词表 v3→v4 扩 +Card**），聚合既有基础件：
壳 = AstCard（bordered + hover shadow，头右侧附加区），页签体 = AstTabs，加载覆盖 = AstSkeleton
（批八统一件，循环仅加载期间运行——批九口径），折叠钮 = textStyle 小钮（tooltip 双态 i18n）。

### API 契约

```java
public class AstSectionCard extends AstContainerComponent {
    public AstSectionCard(String title)                       // null/空 IAE
    // 内容模式（互斥，后设生效）
    public AstSectionCard setContent(javax.swing.JComponent c)      // 单内容（IAE null）
    public AstSectionCard setTabs(String... titles)                // 页签模式（空/含 null IAE）
    public AstSectionCard setTabContent(int index, JComponent c)   // 页签内容（无页签/越界/null IAE）
    public int getTabCount()                                        // 单内容模式 0
    public int getSelectedTab() / setSelectedTab(int)               // 委托 AstTabs（无页签 IAE）
    // 头部与折叠
    public AstSectionCard addExtra(JComponent c)                    // 头右侧（折叠钮左侧；IAE null）
    public AstSectionCard setCollapsible(boolean b)
    public boolean isCollapsible() / isCollapsed() / setCollapsed(boolean)   // 非 collapsible 时 IAE
    // 加载
    public void setLoading(boolean b) / isLoading()                 // 内容区骨架覆盖（动画仅加载期间）
    public String getTitle()
}
```

### 边界与验收

- 折叠 V1 瞬时（revalidate 收缩首选高度；展开动画 V2 通道）；折叠态切 loading = body 整体隐藏；
- 间距全沿用 AstCard/AstTabs 自身 token（本件零裸数字）；V1 无 split 分栏（V2）；
- selfCheck RED-GREEN 全项；门禁 +1 → 172；词表 v4；demo 节；i18n 批 27（折叠钮双态 2 键）
  + 批 28（demo 键）；文档 sectioncard.md；台账 70 篇 / 组合层 17 件。

## 批十一追加（2026-10-06 · 批九 V1 边界还债）：AstRecordList V2——过滤通道 + 跨页选择

批九申报的两条 V1 边界本批清偿（SectionCard 折叠动画/split 另批）。

### 过滤通道（loader 直通 / 内存谓词）

```java
public interface RecordLoader {                       // 签名变更（未发布态，自由改）
    RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams);
}
public AstRecordList setFilterParams(java.util.Map<String, Object> params)  // null=清空；快照语义，
                                                                                // 页号回 1 后 loader 模式带参重取
public void setRecordFilter(java.util.function.Predicate<RecordSpec> p)     // 内存模式谓词过滤
                                                                            //（null=清空；total 随过滤视图重算）
```

- RecordSpec 字段异构（title/tag/description），不照搬 CrudPage 的「参数包含匹配」——内存模式经
  Predicate 全自定义（常见：title contains 查询词）；loader 模式 params 直通（外接 AstFilterBar：
  `bar.setOnQuery(() -> list.setFilterParams(bar.collectParams()))` 一行接线）。

### 跨页选择

```java
public void setCrossPageSelection(boolean b)          // 默认 false（V1 页内语义不变）
public boolean isCrossPageSelection()
public boolean isRecordChecked(RecordSpec r) / setRecordChecked(RecordSpec r, boolean b)
public java.util.List<RecordSpec> getCheckedRecords() // 跨页模式=全页勾选并集（内存序）；页内模式=当前页
```

- 勾选经 RecordSpec 实例身份（Set）跨页持久；翻页恢复当前页勾选态；头部全选仍=当前页
  （AntD 表格口径）；关闭跨页模式清空集合并回落页内语义。

## 批十二追加（2026-10-06 · 批十 V1 边界还债）：AstSectionCard V2——折叠展开动画 + split 分栏

### 折叠展开动画（AstCollapse 同款机制）

- 通道 `collapse`（progress 1=展开 0=收起；animBase 档 + easeInOut，构造体置初值 1）；
- bodyCards 外包 bodyWrap（匿名 JPanel）：preferred/maximum 高 = round(bodyFullH × progress)、
  宽 0 交父容器、isOptimizedDrawingEnabled false；
- revalidate 钩挂本件 paintComponent（`p != laidOutProgress → revalidate`——收起态 wrap 零高不绘，
  钩必须挂恒绘的卡体）；AstCard 隐藏内容不计首选的批十补丁 + wrap 零高共同完成收缩；
- setCollapsed 经 `anim.go(collapse, cur, target)`；全局禁动画直接跳终值（瞬时路径保留）；
  旧行为差异申报：setCollapsed 现为异步动画，状态语义（isCollapsed）即时、视觉随动画收敛。

### split 分栏

```java
public AstSectionCard setSplit(javax.swing.JComponent first, javax.swing.JComponent second)
```

第三内容模式（与 setContent/setTabs 互斥，后设生效）：AstSplit 水平分栏（V2 仅水平，垂直 V3）。

### 验收

selfCheck 增：动画进度中值高度（setProgress 0.5 → wrap 高=半）/折叠展开收敛（go 后等完成断言高度）/
禁动画瞬时/split 装配与互斥 IAE；既有 ⑥ 折叠断言改等动画完成口径。门禁条数不变（172）。

## 批十三追加（2026-10-06 · ProDescriptions 对应）：AstDescCard 描述卡

输入族最后一块聚合位——键值对 schema + 浏览↔编辑切换。聚合既有件：壳 = AstCard（头右侧 =
业务附加区 + 编辑钮）、展示态 = AstDescriptions（columns 可配）、编辑态 = AstDynamicForm
（FieldSpec TEXT 全量机制：必填校验/错误行呈现白得）。后缀 Card ∈ 词表 v4。

### API 契约

```java
public class AstDescCard extends AstContainerComponent {
    public static final class ItemSpec {
        public ItemSpec(String label)                     // IAE null/空
        public ItemSpec value(String v)                   // 初始值（null→""）
        public ItemSpec required(boolean b)               // 编辑态必填校验
    }
    public AstDescCard(String title)                      // IAE
    public AstDescCard setItems(ItemSpec... items)        // IAE 空/含 null
    public int getItemCount()
    public AstDescCard setColumns(int n)                  // ≥1；重建展示（默认 2）
    public int getColumns()
    /** true 进编辑（以当前值建表单）；false = 保存路径：validateForm 通过→落值+切展示+返 true，
        失败→保持编辑态返 false（错误行机制自带呈现）。 */
    public boolean setEditing(boolean b)
    public boolean isEditing()
    public java.util.Map<String, String> getValues()      // label→已提交值（未保存编辑不落）
    public String getValue(String label)
    public AstDescCard addExtra(JComponent c)             // 头部附加区（编辑钮左侧；IAE null）
    public interface SaveListener { void onSaved(java.util.Map<String, String> newValues); }
    public void setOnSaved(SaveListener l)                // 保存成功回调（持久化钩子）
    public String getTitle()
}
```

### 边界与验收

- 编辑控件 V1 恒 TEXT（AstInput）；SELECT/DATE 编辑 V2；无取消钮（V2 申报——保存失败留编辑态）；
- 重复标签未防（后写覆盖，getValues 语义即 map；V1 申报）；i18n 批 30（编辑钮双态 2 键）+ 批 31 demo；
- selfCheck RED-GREEN（buildEditForm 留桩跑红）；门禁 +1 → 173；docs desccard.md；台账 71 篇/18 件。

## 批十六追加（2026-10-06 · 新场景：审批流）：AstApprovalView

工厂高频场景（报工审批/变更审批/放行审批）——审批状态 + 记录时间线 + 操作区三合一。聚合：
壳 = AstCard（头部状态徽标 AstTag）、记录 = AstTimeline（动作→节点色映射）、操作区 =
AstTextArea 意见 + 同意/驳回双钮（驳回必填意见可配，校验失败意见区红字提示不回调）。
View 后缀 ∈ 词表 v4。

### API 契约

```java
public class AstApprovalView extends AstContainerComponent {
    public enum Action { SUBMITTED, APPROVED, REJECTED, RETURNED, TRANSFERRED }
    public enum Status { PENDING, APPROVED, REJECTED }
    public static final class ApprovalRecord {           // 链式
        public ApprovalRecord(String actor)              // 审批人（IAE null/空）
        public ApprovalRecord action(Action a)           // 默认 SUBMITTED
        public ApprovalRecord time(String t)             // 时间文本（字符串口径，V1）
        public ApprovalRecord comment(String c)          // 意见（可空）
    }
    public AstApprovalView(String title)                 // IAE
    public AstApprovalView setStatus(Status s)           // 头部徽标 + 操作区显隐（PENDING 才显示）
    public Status getStatus()
    public AstApprovalView setRecords(ApprovalRecord... records)   // 时间线重建（IAE 含 null）
    public int getRecordCount()
    public AstApprovalView setActionsEnabled(boolean b)  // 操作区开关（默认 true；false 恒不显示）
    public AstApprovalView setRejectCommentRequired(boolean b)     // 默认 true
    public interface ActionListener { void onAction(boolean approved, String comment); }
    public void setOnAction(ActionListener l)           // 同意/驳回回调（校验通过才触发）
    public String getComment()                          // 意见输入当前值
}
```

### 视觉与边界

- 动作→时间线色：SUBMITTED=PRIMARY / APPROVED=SUCCESS / REJECTED=DANGER / RETURNED=WARNING /
  TRANSFERRED=INFO；节点 title=「审批人 动作名」，description=意见，timestamp=time。
- 操作区点击后不自动改状态/追加记录——由业务在回调内 setStatus/setRecords（持久化语义归业务，
  javadoc 示意）；同意按钮无意见校验。
- V1：时间字符串口径；无转交按钮（TRANSFERRED 仅历史记录枚举）；无会签。

### 验收

selfCheck RED-GREEN（buildTimeline 留桩跑红）；门禁 +1 → 174；i18n 批 33（组件 12 键）+
批 34（demo）；docs approvalview.md；台账 72 篇 / 组合层 19 件。

## 批十七追加（2026-10-06 · 新场景：安灯）：AstAndonBoard

Andon 呼叫看板——工位异常呼叫（设备故障/质量异常/物料短缺/求助）的状态流转面板：统计头
（四状态计数）+ 呼叫行列表（类型/状态双 tag + 工位 + 描述 + 时间 + 按状态显隐的行内操作钮）
+ 流转 API（非法迁移拒绝）。Board 后缀 ∈ 词表 v4。

### API 契约

```java
public class AstAndonBoard extends AstContainerComponent {
    public enum CallType { EQUIPMENT, QUALITY, MATERIAL, HELP }        // 设备/质量/物料/求助
    public enum CallStatus { OPEN, RESPONDING, RESOLVED, ESCALATED }   // 待响应/处理中/已解决/已升级
    public static final class AndonCall {
        public AndonCall(CallType type, String station)                 // IAE null
        public AndonCall line(String l) / description(String d) / reporter(String r) / time(String t)
        // status 面板流转管理（默认 OPEN；包内可写）；getters
    }
    public AstAndonBoard(String title)                                  // IAE
    public AstAndonBoard setCalls(AndonCall... calls)                   // 全量（IAE 含 null）
    public int getCallCount() / getCountByStatus(CallStatus s)
    public java.util.List<AndonCall> getCallsByStatus(CallStatus s)
    public AstAndonBoard statusFilter(CallStatus... visible)            // null=全部（过滤视图）
    public boolean respond(AndonCall c, String responder)               // OPEN→RESPONDING
    public boolean resolve(AndonCall c)                                 // RESPONDING→RESOLVED
    public boolean escalate(AndonCall c)                                // OPEN/RESPONDING→ESCALATED
    public interface CallListener { void onCallChanged(AndonCall call, CallStatus from, CallStatus to); }
    public void setOnCallChanged(CallListener l)                        // 合法迁移才回调
    public CallStatus getStatus(AndonCall c)                            // 未知/null → null
}
```

### 视觉与流转矩阵

- 类型色：EQUIPMENT=WARNING / QUALITY=DANGER / MATERIAL=INFO / HELP=PRIMARY；
  状态色：OPEN=WARNING「待响应」/ RESPONDING=PRIMARY「处理中」/ RESOLVED=SUCCESS「已解决」/
  ESCALATED=DANGER「已升级」。
- 合法迁移：OPEN→RESPONDING/ESCALATED；RESPONDING→RESOLVED/ESCALATED；RESOLVED/ESCALATED 终态
  （respond/resolve/escalate 对非法源态返回 false 不回调）。
- 行内操作钮按当前状态显隐：OPEN=[响应][升级]；RESPONDING=[解决][升级]；终态无钮。
- V1：无分页（实时少量场景，纵向滚动）；呼叫数即业务写入；升级无自动定时（手动 API）。

### 验收

selfCheck RED-GREEN（buildRows 留桩跑红）；门禁 +1 → 175；i18n 批 35（组件 14 键）+ 批 36（demo）；
docs andonboard.md；台账 73 篇 / 组合层 20 件。

## 批十八追加（2026-10-06 · 新场景：交接班）：AstHandoverLog

班次交接面板——两段式：① 待办池（跨班次移交核心：未完成项 checkbox 行 + 完成置灰划线 +
连续班次警示——同一待办滚入第 N 班加「第 N 班」WARNING tag）；② 交接记录（交班→接班信息行 +
确认流转：待确认→已确认落确认人）。List 后缀 ∈ 词表 v4。

### API 契约

```java
public class AstHandoverLog extends AstContainerComponent {
    public static final class TodoItem {
        public TodoItem(String text)              // IAE null/空
        public TodoItem carried(int shifts)       // 连续班次数（默认 1；≥2 警示展示）
        public boolean isDone()                   // 默认未完成；完成经 completeTodo
    }
    public static final class HandoverEntry {
        public HandoverEntry(String fromShift)    // 交班班次 IAE
        public HandoverEntry toShift(String s) / from(String p) / to(String p)
        public HandoverEntry time(String t) / note(String n)
        // confirmed 经 confirm API 落位（默认待确认）；getters
    }
    public AstHandoverLog(String title)                    // IAE
    public AstHandoverLog setTodos(TodoItem... items)      // 待办池全量（IAE 含 null）
    public int getTodoCount() / getOpenTodoCount()
    public boolean completeTodo(TodoItem t)                // 未完成→完成（回调；已完成/池外 false）
    public interface TodoListener { void onTodoCompleted(TodoItem t); }
    public void setOnTodoCompleted(TodoListener l)
    public AstHandoverLog setEntries(HandoverEntry... es)  // 交接记录全量（IAE 含 null）
    public int getEntryCount() / getPendingEntryCount()
    public boolean confirm(HandoverEntry e, String by)     // 待确认→已确认落确认人（已确认/池外/空人 false）
    public interface ConfirmListener { void onConfirmed(HandoverEntry e, String by); }
    public void setOnConfirmed(ConfirmListener l)
}
```

### 视觉与边界

- 待办行：checkbox（勾选即完成）+ 文本（完成置灰划线）+ carried≥2 时「第 N 班」WARNING tag；
  交接行：交班班次→接班班次 加粗 + 交/接人 + 时间 + note + 状态 tag（待确认 WARNING/已确认
  SUCCESS+确认人）+ 待确认行内「确认」textStyle 钮。
- 合法流转仅两条：todo 未完成→完成；entry 待确认→已确认；其余 false 不回调。
- V1：无内建新建交接表单（业务写入）；待办移交流转（滚班）由业务改 carried 后重灌；无分页。

### 验收

selfCheck RED-GREEN（renderBody 留桩跑红）；门禁 +1 → 176；i18n 批 37（组件 10 键）+ 批 38（demo）；
docs handoverlog.md；台账 74 篇 / 组合层 21 件。

## 批十九追加（2026-10-06 · 新场景：来料检验）：AstIqcCard

IQC 来料检验——头部信息行（物料/批次/供应商）+ 检验项目表（项目名+规格+方法+[合格][不合格]
双钮互斥改判）+ 结论区（自动建议：全合格→PASS / 任一不合格→FAIL / 有未判→PENDING；FAIL 时可
让步）+ 提交（全部判定才可提交，回调后锁定）。Card 后缀 ∈ 词表 v5。

### API 契约

```java
public class AstIqcCard extends AstContainerComponent {
    public enum Verdict { PENDING, PASS, FAIL, CONCESSION }     // 待检/合格/不合格/让步接收
    public enum ItemResult { UNTESTED, PASS, FAIL }
    public static final class IqcItem {
        public IqcItem(String name)                              // IAE null/空
        public IqcItem spec(String s) / method(String m)         // 规格/检验方法
    }
    public AstIqcCard(String title)                              // IAE
    public AstIqcCard setInfo(String material, String batch, String supplier)  // 空串跳过行
    public AstIqcCard setItems(IqcItem... items)                 // IAE 空/含 null
    public int getItemCount() / getUntestedCount()
    public boolean passItem(int i) / failItem(int i)             // 行内钮同路；submitted 后 false
    public ItemResult getItemResult(int i)                       // 越界 UNTESTED
    public Verdict suggestVerdict()
    public boolean setConcession(boolean b)                      // 仅建议 FAIL 时可 true
    public boolean isConcession()
    public interface SubmitListener {
        void onSubmit(Verdict v, java.util.List<Integer> failIndexes, boolean concession);
    }
    public void setOnSubmit(SubmitListener l)
    public boolean submit()                                      // 有未判 false；成功回调+锁定
    public boolean isSubmitted()
}
```

### 视觉与边界

- 结论区三钮：提交（PRIMARY；有未判禁用文案提示）、让步接收（仅 suggest=FAIL 可用，toggle 态），
  建议文案 tag 随判定实时刷新（PENDING=WARNING/PASS=SUCCESS/FAIL=DANGER/CONCESSION=INFO）；
- 提交后全卡锁定（项目判定与让步均拒），verdict 终值 = concession?CONCESSION:suggest；
- V1：无 AQL 抽样量计算（业务侧）；检验项目无增删（重灌 setItems）。

### 验收

selfCheck RED-GREEN（renderItems 留桩跑红）；门禁 +1 → 177；i18n 批 39（组件 14 键）+ 批 40（demo）；
docs iqccard.md；台账 75 篇 / 组合层 22 件。
