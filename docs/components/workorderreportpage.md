# WorkOrderReportPage 工单报工台

组合层（`org.swelement.composite` 包）聚合组件：MES「领一张工单、连班报工、收班
看账」场景——三区上下（BorderLayout）：顶**工单卡**（[AstDescriptions](descriptions.md)
四项 + [AstProgress](progress.md) 完成百分比条）+ 中**报工表单**
（[AstDynamicForm](dynamicform.md) 五字段：工位 / 班组 SELECT + 合格 / 不良 / 报废
NUMBER，PRIMARY「报工」按钮）+ 底**今日报工**（[AstTable](table.md) 六列 + 汇总行三颗
[AstStatistic](statistic.md)）。

**组合层语义**：类名场景后缀 **Page** 属组合层封闭后缀词表（Page / Dialog / Bar /
Board / View）——五字段表单是 `AstDynamicForm` 的本职，工单卡 / 报工事务 / 今日
台账的**场景编排**生长在组合层 `AstWorkOrderReportPage`。依赖方向
composite → ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

## 快速开始

领单 → 配下拉数据源 → 挂报工回调 → 预置补录：

```java
import org.swelement.composite.AstWorkOrderReportPage;
import org.swelement.composite.AstWorkOrderReportPage.ReportEntry;
import org.swelement.composite.AstWorkOrderReportPage.ReportSummary;
import org.swelement.composite.AstWorkOrderReportPage.WorkOrder;

AstWorkOrderReportPage page = new AstWorkOrderReportPage();
page.setWorkOrder(new WorkOrder("WO-2026-0448", "铝合金支架", 500, 320));  // 工单卡+进度 64%
page.setStations(java.util.Arrays.asList("CNC-01", "CNC-02", "折弯", "焊接"));
page.setTeams(java.util.Arrays.asList("甲班", "乙班", "丙班"));
page.setReportListener(new AstWorkOrderReportPage.ReportListener() {   // 校验通过、入列前触发
    public void onReport(ReportEntry entry, ReportSummary summary) {  // summary 含本笔快照
        System.out.println("submit " + entry.getGood() + " / total " + summary.getTotal());
        // 抛 RuntimeException = 业务拒绝：本笔不入列、数字不清零（MES 服务端是唯一真相源）
    }
});
page.addReport(new ReportEntry("08:15:20", "CNC-01", 96, 3, 1, "甲班"));  // 程序补录路（不回调）
```

操作工连报：填五字段 →「报工」→ 回调 + 入列 + 数字清零（工位 / 班组保留）。

## 三区结构

| 区 | 内容 | 驱动 |
|------|------|------|
| 顶 · 工单卡 | AstDescriptions 四项（工单号 / 物料 / 计划数 / 已完成数）+ 进度条（showText 百分比模式） | `setWorkOrder`（null = [AstEmpty](empty.md) 占位 `woreport.wo-empty` + 按钮禁用） |
| 中 · 报工表单 | AstDynamicForm 五字段（工位 / 班组 SELECT + 合格 / 不良 / 报废 NUMBER）+ PRIMARY「报工」 | `setStations` / `setTeams`（整表重建，值回填保留） |
| 底 · 今日报工 | AstTable 六列（时间 / 工位 / 合格 / 不良 / 报废 / 班组，数量列右对齐）+ 汇总行三颗 Statistic | `addReport` 入列后重算（`getSummary` 单一数据源） |

## API

| 方法 / 嵌套类型 | 说明 |
|------|------|
| `setWorkOrder(WorkOrder wo)` | 设置工单：工单卡四项 + 进度百分比（已完成/计划，plan ≤ 0 → 0%、超产钳 100%）刷新并启用报工按钮；`null` = 清回未设占位态（按钮禁用）。报工**不自动回写**完成数——业务侧在 listener 内累计后经本方法重设 |
| `getWorkOrder()` | 当前工单（null = 未设） |
| `setStations(List<String> s)` | 工位下拉数据源（**整表重建** SELECT 字段，五字段当前值回填保留；未配置时单占位项 `woreport.option.placeholder`）。IAE：null / 含 null 元素（消息附下标） |
| `setTeams(List<String> t)` | 班组下拉数据源（同上重建语义）。IAE：null / 含 null 元素 |
| `setReportListener(ReportListener l)` | 报工提交回调（校验通过、入列前触发，EDT 上执行；收到 entry + **含本笔**的汇总快照）；链式返回 this，null = 清除 |
| `addReport(ReportEntry e)` | 记录入列（今日表追加一行 + 汇总重算 + Statistic 刷新）——表单提交链路与业务补录路共用；**不触发 listener**。IAE：null |
| `getSummary()` | 今日汇总快照（`ReportSummary`：累计合格 / 不良 / 报废 + `getTotal()` 合计；无记录三零） |
| `getEntryCount()` | 今日报工笔数（入列记录数） |
| `WorkOrder(id, material, planned, completed)` | 工单纯数据类（getters 只读） |
| `ReportEntry(time, station, good, defect, scrap, team)` | 报工记录纯数据类（时间 HH:mm:ss 口径由提交方保证，本件只透传展示） |
| `ReportListener.onReport(entry, summary)` | 抛 RuntimeException = 业务拒绝：本笔不入列、数字不清零（带栈迹记 error 日志，AstLog） |

## 校验与提交语义

- **数字 ≥ 0（字段规则）**：三个 NUMBER 字段挂正则 `\d+`——负值提交时
  `validateForm()` 拦截，错误行呈现在字段下方（AstForm 既有机制），**不弹任何窗**；
  错误文案复用 DynamicForm 既有消息通道 `dynamicform.rule.invalid-format`。
- **三项不全为 0（提交时判断）**：全零报工无业务意义——校验通过后三值全 0 则
  [AstMessage](message.md) warning toast（`woreport.warn-all-zero`「合格/不良/报废不能
  全为 0」，宿主 = 页面窗口祖先）后中止：不回调、不入列、不弹模态窗、表单常驻不关。
- **提交次序（事务语义）**：合法笔**先回调后入列**——回调抛 RuntimeException 则本笔
  不入列、数字不清零（业务回调如 MES 服务端提交失败即本地不记账）；回调通过后
  `addReport` 入列（今日表 + 汇总重算，数值与回调收到的快照一致）。
- **连续报工惯例**：提交成功后三个数字字段清零（回 "0"），工位 / 班组**保留**——
  同工位同班组连报是产线常态，避免每笔重选。

## 未设工单行为（裁定）

未设工单（初态或 `setWorkOrder(null)` 后）：顶部显示 `AstEmpty` 占位，报工按钮
**禁用**（`doClick()` 即拒，`onSubmitReport` 内另有判空双保险）；表单字段**保持
可编辑可预填**——开班先填数、领单后一键提交的产线节奏。`setStations` /
`setTeams` 照常可用。

## 表单重建（读源裁定）

AstSelect 无选项重置 API、AstDynamicForm build 一次性冻结——`setStations` /
`setTeams` 走**整表重建**：新建 DynamicForm（SELECT 选项 = 当前快照），旧表单连同
字段级校验状态一并丢弃，但**五字段当前值原样回填**（重建不吞操作工已填内容）。
报工按钮为单一实例跨重建复用（组件复父自动迁移）。

## 报工台账读回（W11）

`getReports()`：今日台账条目快照（防御性副本；`addReport` 程序补录路同入列）。

```java
import org.swelement.composite.AstWorkOrderReportPage;

AstWorkOrderReportPage page = new AstWorkOrderReportPage();
page.addReport(new AstWorkOrderReportPage.ReportEntry("09:30:00", "OP10", 60, 2, 1, "甲班"));
int n = page.getReports().size();   // → 1（防御性快照；清外部副本不伤台账）
```

## V1 边界

- 不做与 MES 服务端对接（listener 由业务实现；工单卡只读，服务端是唯一真相源）；
- 工位 / 班组不强制必填（校验只有数字 ≥ 0 + 三项不全 0——未配置数据源时报工值
  可能为空串，业务侧自行约束）；
- 今日列表不跨日清仓（「今日」语义由调用方装载时机决定）；
- 无 loader / 实时通道；
- i18n 前缀 `woreport.*`（标签在构造 / 重建期解析，V1 已渲染组件不随 locale 切换
  自动刷新）；时间列格式 `HH:mm:ss`（locale 中性）。

自检：`java -ea -cp out org.swelement.composite.AstWorkOrderReportPage`
（Showcase 演示：「聚合组件 → 工单报工台」，示例工单 WO-2026-0448 + 四工位三班组 +
预置三笔报工 + listener 回显 + 清空/重设工单切未设态）

## 账本删改/异步报工/只读/提交中/表单回填（W17-T5）

`removeReport(ReportEntry)` / `updateReport(ReportEntry target, ReportEntry updated)`——
已入列账本删改通道：按**引用同一性**定位首个命中（ReportEntry 不可变，故 update 收
(target,updated) 引用对位），今日表对应行同步重写 + 汇总重算；未命中静默 no-op；只读态
拒改。`setSubmitting(boolean)`——提交中态：报工按钮禁用防重 + 程序提交路静默拒（纯手动
开关需显式退出；与「未设工单禁用」「只读禁用」**并联调和**——任一即禁用）。
`setOnReport(BiConsumer<ReportEntry,Consumer<Boolean>>)`——**异步报工通道**：校验/全零判断
通过后收 (entry, finish)，落列/拒绝由收尾消费者负责（`finish.accept(true)` 落列清零 /
`false` 拒绝保留数字；收尾可任意线程调用——内部 marshal 回 EDT；重复调用忽略首个生效；
异步回调自身抛异常按业务拒绝处理）；**两通道共存写死：异步配置期同步 ReportListener 挂起，
null 清除后恢复**。`setReadOnly(boolean)`——统一只读：提交/删改拒，addReport/setFormValues
预灌不拒（与并联禁用调和；重灌后仍持续）。`setFormValues(String,String,String,String,String)`
——五字段值填充（**值填充≠选项列表 setter**：不动 setStations/setTeams 维护的 SELECT 选项
集，重设数据源时已填值保留；null 保留现值；数值串不做域校验——提交时表单规则统一把关）。

```java
import org.swelement.composite.AstWorkOrderReportPage;
import java.util.Arrays;

final AstWorkOrderReportPage page = new AstWorkOrderReportPage();
page.setWorkOrder(new AstWorkOrderReportPage.WorkOrder("WO-2026-0448", "铝合金支架", 500, 320));
page.setStations(Arrays.asList("CNC-01", "CNC-02"));
page.setTeams(Arrays.asList("甲班", "乙班"));
final AstWorkOrderReportPage.ReportEntry e1 =
        new AstWorkOrderReportPage.ReportEntry("08:15", "CNC-01", 96, 3, 1, "甲班");
final AstWorkOrderReportPage.ReportEntry e2 =
        new AstWorkOrderReportPage.ReportEntry("09:40", "CNC-02", 88, 2, 0, "乙班");
page.addReport(e1);
page.addReport(e2);
int sum = page.getSummary().getTotal();   // -> 190
page.updateReport(e1, new AstWorkOrderReportPage.ReportEntry(
        e1.getTime(), e1.getStation(), e1.getGood() + 10, e1.getDefect(), e1.getScrap(), e1.getTeam()));
int good = page.getSummary().getGood();   // -> 194（汇总重算；entries 换新引用）
page.removeReport(e2);                    // -> getEntryCount()==1；未命中 no-op
page.setOnReport(new java.util.function.BiConsumer<AstWorkOrderReportPage.ReportEntry, java.util.function.Consumer<Boolean>>() { public void accept(AstWorkOrderReportPage.ReportEntry entry, java.util.function.Consumer<Boolean> finish) {
    finish.accept(Boolean.TRUE);   // 收尾可任意线程（内部 marshal 回 EDT）；false=拒绝保留数字
} });   // 异步配置期同步 ReportListener 挂起
page.setOnReport(null);            // 清除异步 -> 同步通道恢复
page.setSubmitting(true);          // 报工按钮禁用防重（需显式退出）
page.setSubmitting(false);
page.setReadOnly(true);            // 提交/删改拒；addReport/setFormValues 预灌不拒
page.setFormValues("CNC-01", "甲班", "120", "2", "0");   // 值填充不动选项列表；null 保留现值
page.setReadOnly(false);
```

自检：`java -ea -cp out org.swelement.composite.AstWorkOrderReportPage`
