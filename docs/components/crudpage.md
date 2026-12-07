# CrudPage 增删改查页

组合层（`org.swelement.composite` 包）聚合组件：在四槽列表页 `AstListPage`
（布局本职：filter / toolbar / table / pagination）之上向上生长的**三通道 CRUD
工作台**——表格 + 筛选 + 分页 + 增删改查场景的一行级收敛。

**组合层语义**：类名场景后缀 **Page** 属组合层封闭后缀词表（Page / Dialog /
Bar / Board / View）——四槽容器是 `AstListPage` 的本职（纯布局场景继续用它），
CRUD 通道生长在子类 `AstCrudPage`。依赖方向 composite → ui/core/framework
**单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

三条通道与一个附加件：

| 通道 | 入口 | 行为 |
|------|------|------|
| 数据双模式 | `setDataLoader(DataLoader)` / `setData(List<Object[]>)` | 异步分页装载 / 内存全量前端切片，后调者生效且页号回 1 |
| CRUD 操作 | `onCreate` / `setRowEditor` / `setDeleteConfirm` | 工具栏「新增」按钮 / 行双击编辑 / 勾选删除确认 |
| 声明式筛选 | `setFilterFields(FilterFieldSpec...)` | 自动建 `AstFilterBar` 占 filter 槽并接线查询链 |
| 脏行提交（附加） | DirtyBar（自动） | 表尾「N 行已修改 [提交][放弃]」随脏行数出现/消失 |

## 快速开始

内存模式三行起步：列定义 → 全量数据 → 分页器前端切片翻页。

```java
import java.util.Arrays;
import java.util.List;
import org.swelement.composite.AstCrudPage;
import org.swelement.ui.AstTableColumn;

AstCrudPage page = new AstCrudPage()
        .setColumns(new AstTableColumn("编码", 120), new AstTableColumn("名称", 200));
List<Object[]> allRows = Arrays.asList(          // 内存模式：全量交给分页器前端切片
        new Object[]{"M-001", "轴承座"},
        new Object[]{"M-002", "密封圈"},
        new Object[]{"M-003", "端铣刀 D20"});
page.setData(allRows);                           // 进入内存模式（loader 失效），页号回 1
page.getPagination().setPageSize(2);             // 内部驱动分页器（getPagination 可读）
```

构造即自动装配：table 槽建占位 `AstTable`（`setColumns` 重建换列并自动迁移
双击 / 脏行 / 选择接线），pagination 槽建「DirtyBar + 分页器」组合件并接翻页监听。

## 数据双模式（DataLoader）

`setDataLoader` 进入 **loader 模式**：翻页 / 查询 / 刷新均经 `AsyncTasks`
（SwingWorker 封装）在工作线程调 `load(page, pageSize, filterParams 快照)`，
回填与 `PageResult.totalCount` 驱动分页器在 EDT 完成。`setData` 进入**内存模式**：
全量数据由分页器前端切片，`filterParams` 对全量做**包含匹配**过滤
（参数键先按列标题定位列，命中则只对该列不区分大小写包含匹配；无同名列则对整行任意列匹配）。

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.DataLoader;
import org.swelement.ui.AstTableColumn;

final List<Object[]> allRows = new ArrayList<Object[]>();     // 此处以内存清单模拟服务端数据源
allRows.add(new Object[]{"M-001", "轴承座"});
allRows.add(new Object[]{"M-002", "密封圈"});
allRows.add(new Object[]{"M-003", "端铣刀 D20"});
AstCrudPage page = new AstCrudPage()
        .setColumns(new AstTableColumn("编码", 120), new AstTableColumn("名称", 200));
page.setDataLoader((pageNo, pageSize, params) -> {   // 函数式接口：lambda 直赋
    try { Thread.sleep(80); }                        // 模拟远程往返（工作线程执行，勿触碰 Swing）
    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    int from = Math.min((pageNo - 1) * pageSize, allRows.size());
    int to = Math.min(from + pageSize, allRows.size());
    return new DataLoader.PageResult(                // rows + totalCount（< 0 修正为 rows.size()）
            new ArrayList<Object[]>(allRows.subList(from, to)), allRows.size());
});
```

复杂查询 / 复用场景建议命名 loader 类（下方为类声明摘录块，DocSnippetCheck
对类块仅做类型存在性校验，不参与编译探针）：

```java
import java.util.List;
import java.util.Map;
import org.swelement.composite.DataLoader;

static final class MaterialDaoLoader implements DataLoader {
    @Override
    public DataLoader.PageResult load(int page, int pageSize, Map<String, Object> filterParams) {
        List<Object[]> rows = dao.query(page, pageSize, filterParams);   // 可阻塞（工作线程）
        return new DataLoader.PageResult(rows, dao.count(filterParams)); // totalCount 与页行数无关时直给
    }
}
// 接线：page.setDataLoader(new MaterialDaoLoader());
```

**契约要点**（逐条对应 `DataLoader` 类注释）：

- `page` 从 1 起；`filterParams` 为 `AstFilterBar.collectParams()` 快照
  （TEXT/SELECT → String，DATE → LocalDate，NUMBER → Double 或原始串；空值不含键），
  调用方按不可变对待；
- `load` 在工作线程执行——**实现不得在其中触碰 Swing 组件**；
- **load 抛异常 / 返回 null → `AstNotification.error`**（宿主 = 页面窗口祖先），
  当前数据与页号**不动**，恢复由业务再次 `reload()`；
- 在途回填被**序号作废**（快速翻页 / 查询不串页）；两 setter 后调者生效且页号回 1。

## CRUD 三通道 API

| 方法 / 常量 | 说明 |
|------|------|
| `setColumns(AstTableColumn... cols)` | 重建 table 槽（双击 / 脏行 / 选择接线自动迁移）；列标题登记为内存过滤的参数键定位表。IAE：null / 空数组 |
| `setTable(Component t)` | 覆写：换入 `AstTable` 自动迁移 CRUD 接线（双击 / 脏条监听 / 选择模式）；**非 AstTable 抛 IAE**（CRUD 通道按 AstTable 扩展 API 装配，构造期即拦——不再「装入但不接线」）；null 按基类语义抛 IAE |
| `setToolbar(Component b)` | 覆写：`AstRow` 工具行可被 CRUD 按钮复用追加；非 AstRow 自定义工具栏在首个 CRUD 通道配置时抛 `IllegalStateException` |
| `getTable()` / `getPagination()` | 当前 table 槽 AstTable / 内部驱动分页器（替换 pagination 槽将失去自动翻页） |
| `setData(List<Object[]> allRows)` | 内存模式（loader 置 null，防御性拷贝，页号回 1）。IAE：null |
| `setDataLoader(DataLoader l)` | loader 模式（页号回 1 立即首载）。IAE：null |
| `reload()` | 当前页重载（双模式通用） |
| `setFilterFields(AstFilterBar.FilterFieldSpec... specs)` | 声明式筛选（见下节）。IAE：null |
| `currentFilterParams()` | 最近一次查询的参数快照（无 FilterBar 或未查询过为空 Map，永不为 null） |
| `onCreate(Runnable r)` | 工具栏出现 PRIMARY「新增」按钮。IAE：null |
| `setRowEditor(BiConsumer<AstTable, Integer> ed)` | 表行**双击**回调 `(table, row)`；row 为数据视图行号（与 getValueAt / getSelectedRows 同索引空间；非 AstTable raw 行号，需 raw 时经门面 `getTable().rawRowOf(row)` 换算——表内排序 / 表头漏斗筛选下均正确；勿用 `getTable().getModel().rawRowOf`，其未计漏斗筛选）；单击不触发。IAE：null |
| `setDeleteConfirm(Consumer<int[]> cb)` | 自动启用 MULTI 选择 + 工具栏 DANGER「删除」按钮 → `AstMessageBox.confirm`「确认删除选中的 N 行？」→ 确认后回调收选中行号（= `getSelectedRows()`，数据视图行号，升序）、完成后自动 `reload`，取消不动。**数据源更新责任在回调方**（内存模式不更新则 reload 后被删行「复活」）。IAE：null |
| `removeMemoryRows(int[] rows)` | 内存模式删除便捷通道（A4 真删）：按数据视图行号删当前页的**所见行**——行号经门面 `getTable().rawRowOf` 换算（表内排序 / 表头漏斗筛选下均删所见行），删除对象取自本页切片身份快照；内存全量同步移除 + 表格经 `AstTable.removeRows` 手术式删行（存活行未提交编辑 / 脏标记 / 撤销历史保留，选中清空）；**页号不回 1**（当前页重切补位：末页整页删空退到新末页，中间页删空由后续行补满）；过滤语义漂移（如 FilterBar 参数命中的列被隐藏——所见即所筛使参数被忽略、表格仍是旧切片）时仍删所见行、表格整页重切（宁重切不错删，总数按当前过滤重算）；越界/重复忽略。闭环一行式 `setDeleteConfirm(rows -> page.removeMemoryRows(rows))`——**注意**：闭环下回调后的自动 `reload()` 会整页重灌（sliceMemory → setRows），**当前页未提交编辑 / 撤销历史随之清空**；「存活行编辑 / 历史保留」的手术语义只在**直调** `removeMemoryRows`（不经确认闭环）时可见；页不回 1、选中清空、排序下删所见行在闭环下照常成立。表格行须由本页切片灌入（直改 `getTable()` 行致快照脱钩时不删、重切复位并 stderr 告警）。IAE：null；ISE：loader 模式 |
| `setRowSelection(int mode)` | `SELECTION_NONE` / `SELECTION_SINGLE` / `SELECTION_MULTIPLE`（常量 0/1/2；NONE 经内层表 rowSelectionAllowed 实现）。IAE：未知模式 |
| `setDirtyBarEnabled(boolean b)` | 脏条开关（默认 true），见下节 |

三条操作通道的典型接线（lambda 形态）：

```java
import java.util.Map;
import javax.swing.JFrame;
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.AstFormDialog;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstTableColumn;

AstCrudPage page = new AstCrudPage()
        .setColumns(new AstTableColumn("编码", 120), new AstTableColumn("名称", 200));
JFrame frame = new JFrame();
page.onCreate(() -> AstFormDialog.show(frame, "新增物料",       // ① 新增：一行接 FormDialog
        new AstDynamicForm.FieldSpec[]{
                new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true)},
        values -> { /* save(values); */ page.reload(); return true; }));
page.setRowEditor((table, row) -> {                             // ② 双击行：回填编辑（row 数据视图行号）
    Object code = table.getValueAt(row, 0);
    // 典型接法：new AstFormDialog("编辑", specs).setInitialValues(rowValues).show(frame, ...)
});
page.setDeleteConfirm(rows -> {                                 // ③ 勾选删除：确认后收选中行号，完成自动 reload
    for (int row : rows) { /* remove(page.getTable().getValueAt(row, 0)); */ }
});
// 内存模式（setData）闭环：page.setDeleteConfirm(rows -> page.removeMemoryRows(rows)); —— 停留当前页。
// 注意：回调后的自动 reload() 整页重灌（sliceMemory → setRows），当前页未提交编辑/撤销历史随之清空；
// 「存活行编辑/历史保留」只在直调 page.removeMemoryRows(rows)（不经确认闭环）时可见
```

未配置的通道不出现对应按钮。选择模式可经 `setRowSelection` 显式指定
（可覆盖 `setDeleteConfirm` 的自动 MULTI）。

## FilterBar 联动（声明式筛选）

`setFilterFields` 按规格自动建 `AstFilterBar` 占 filter 槽并接线：
**查询按钮 / TEXT 回车 / 重置**（FilterBar 自带）→ `collectParams()` 参数快照 →
页号回 1 → loader 模式重载第 1 页 / 内存模式重新过滤切片。与自备 `setFilter`
（继承自 AstListPage）互斥，后设者占槽。

```java
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.AstFilterBar;
import java.util.Arrays;
import java.util.Map;

AstCrudPage page = new AstCrudPage();
page.setFilterFields(
        new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT),
        new AstFilterBar.FilterFieldSpec("类型", AstFilterBar.FilterFieldSpec.Type.SELECT)
                .options(Arrays.asList("原材料", "标准件")),
        new AstFilterBar.FilterFieldSpec("更新日期", AstFilterBar.FilterFieldSpec.Type.DATE));
Map<String, Object> snapshot = page.currentFilterParams();   // 最近查询快照（空 Map 起步）
```

字段规格四型与值类型（空值不含键）：TEXT → `AstInput`（去空白 String）、
SELECT → `AstSelect`（选中项 String）、DATE → `AstDatePicker`（`LocalDate`）、
NUMBER → `AstInput`（可解析为 `Double`，否则原始串透传——筛选宽松，强校验归表单）。
SELECT **不触发** `onParamsChanged`（`AstSelect` 无公开选中变化监听，库内既有
API 缺口），变更经查询按钮 / 回车收集。

## DirtyBar（脏行提交通道）

表尾「N 行已修改 [提交][放弃]」条随 `table.getDirtyRows()` 计数自动出现 / 消失；
提交 / 放弃各经 `AstMessageBox.confirm` 确认后 `commitDirtyRows()` /
`discardDirtyRows()` + `reload()`。`setDirtyBarEnabled(false)` 时永不出现
（业务手接 `AstTable` 脏行 API 的路径保留）。

可见性接线为三点混合（AstTable 无脏行变化监听，公开 API 无从感知编辑提交）：
① 内层 JTable 的 `"tableCellEditor"` 属性事件（编辑器装 / 卸必经）；② 桥模型
`TableModelEvent`（setRows / reload 等脏行清零路径）；③ CrudPage 自身动作路径
（提交 / 放弃按钮、删除完成、装载回填）后直调刷新。

## V1 边界

- **服务端排序协议不做**：loader 只收到 `page / pageSize / filterParams`；
  表头排序仅对已灌入的当前页行生效，跨页排序归业务查询实现；
- **表内 Ctrl+Z 撤销 / Ctrl+V 粘贴不产生接线事件**：脏条计数延迟到下一次编辑器
  或模型事件时校正（AstTable 公开 API 无从感知，最小侵入取舍——不为边界场景修改基础件）；
- load 抛异常 / 返回 null → Notification 且数据与页号不动，**无自动重试**；
- DirtyBar 提交 / 放弃**无业务持久化钩子**：确认后仅清脏 + reload，
  持久化由业务数据源在 reload 的 loader 侧自行对账；
- 行**双击与单元格编辑同源**：双击既进入单元格编辑也触发 `rowEditor`
  （两通道按需择一接线）；
- 工具栏槽被非 `AstRow` 自定义组件占用时，首个 CRUD 通道配置抛
  `IllegalStateException`（按钮落位需要行容器）；
- 分页器为内部驱动件（`getPagination` 可读），覆盖 pagination 槽将失去自动翻页；
- 内存过滤为包含匹配（非区间 / 多选协议）；DATE 参数在内存模式下按
  `LocalDate.toString()`（yyyy-MM-dd）与单元格文本做包含匹配。

自检：`java -ea -cp out org.swelement.composite.AstCrudPage`
（Showcase 演示：「聚合组件 → 增删改查页」，含切异步模式与模拟加载失败路）

## 基件 API 附录（FilterBar / ListPage）

CrudPage 之下两个组合层基件不设独立文档页（按台账裁定，经本页覆盖）——
核心 API 备查如下，完整契约与断言见各自源码 `selfCheck()`
（`java -ea -cp out org.swelement.composite.AstFilterBar` /
`java -ea -cp out org.swelement.composite.AstListPage`）。

### AstFilterBar（声明式筛选条）

| 方法 / 类型 | 说明 |
|------|------|
| `AstFilterBar(FilterFieldSpec... specs)` | 按规格声明式建条（TEXT/SELECT/DATE/NUMBER 四型控件自动展开 + 查询/重置按钮） |
| `FilterFieldSpec(label, type)` | 链式规格：`.options(List<String>)`（SELECT 选项，必填）、`.defaultValue(Object)`（初始值） |
| `collectParams()` | 参数快照（标签 → 当前值；空值不含键）：TEXT 去空白 String / SELECT 选中 String / DATE `LocalDate` / NUMBER `Double` 或原始串 |
| `reset()` | 重置为 defaultValue（无则清空）并触发收集回调 |
| `setOnQuery(Runnable)` | 查询按钮 / TEXT 回车触发 |
| `setOnParamsChanged(Runnable)` | 参数变化触发（SELECT 无选中监听 API，经查询按钮收集——既定边界） |

### AstListPage（四槽列表页，纯布局本职）

| 方法 | 说明 |
|------|------|
| `setFilter(Component f)` | 筛选区槽（建议 AstGrid；null 抛 IAE），与表格间距 GROUP(24) |
| `setToolbar(Component b)` | 可选工具行槽（建议 AstRow），与表格间距 INLINE(8) |
| `setTable(Component t)` | 表格槽（建议 AstTable），CENTER 拉伸填满剩余空间 |
| `setPagination(Component p)` | 可选分页器槽（建议 AstPagination），SOUTH 右对齐 |
| `bind(table, pager, allRows, pageSize)`（static） | 全量数据翻页样板：pager 总数/页大小接线 + 翻页切片灌表（防御性副本）；同一 pager 重复 bind 单槽语义（先移除旧切片闭包） |
| `getFilter()` / `getToolbar()` / `getTable()` / `getPagination()` | 四槽读回（W11：原引用直返；未设置 null） | |
| `getSelectedRows()` | 选中行（W11：table 槽为 AstTable 时委托其 getSelectedRows——数据视图行号；否则空数组） | |

`org.swelement.ui.AstListPage` 为迁移期薄弃用别名（extends 本类，下个大版本
删除）；纯布局场景继续用 ListPage，CRUD 通道用 [CrudPage](#crudpage-增删改查页)
（见页首「组合层语义」）。

## 选中行读回（W11）

`getSelectedRowData()`：当前选中行值（**数据视图行口径**，防御性副本）；无选择返回 null。

```java
import org.swelement.composite.AstCrudPage;

AstCrudPage page = new AstCrudPage();
Object[] none = page.getSelectedRowData();   // → null（无选择）
// setMasterData + 选中行 1 后：getSelectedRowData() → 该行值副本（改副本不伤视图）
```

## 定时刷新（W2-5 · 2026-10-26）

`setRefreshInterval(int seconds)`（仅 loader 模式）：周期到期自动 reload 当前页——设备监控/
排产看板的"活数据"入口。**可见性门控**（perf-idle）：页面切走隐藏时到期跳过，回显自然恢复；
`dispose()` 终局停表；负值 IAE、0 关闭。在途与串台由既有世代号守卫；配合表格
`setRowFlashOnUpdate` 即得"变化行渐隐"的看板体验（demo 见表格页）。

## FilterBar setOptions 选项热替换（W7 批次 B）

`setOptions(String label, List<String> options)` 运行时替换 SELECT 字段选项（数据源
级联刷新场景）：

- 按标签定位字段——未命中或非 SELECT 字段抛 IAE；选项校验与构造装配同源（null / 空 /
  含 null 元素 IAE）；
- **单字段重建**：只换该字段的控件实例与复位值，其余字段控件不动、不重排整 bar；
- 值语义：当前选中值在新集内 → 静默保留（不触发 onParamsChanged）；不在 → 回落首项并
  触发 onParamsChanged **恰一次**（程序灌入路径的唯一一次通知——值实际变了）；旧默认值
  不在新集随旧选项退役（复位值回落空态）；
- 注意：会改写共享 `FilterFieldSpec` 的选项集——同一 spec 对象跨多个 FilterBar 复用时
  须各持副本。

```java
import java.util.Arrays;
import org.swelement.composite.AstFilterBar;

AstFilterBar bar = new AstFilterBar(
        new AstFilterBar.FilterFieldSpec("类型", AstFilterBar.FilterFieldSpec.Type.SELECT)
                .options(Arrays.asList("原料", "标准件", "辅材")));
bar.setOptions("类型", Arrays.asList("标准件", "备件"));
// 当前值「原料」不在新集 → 回落首项「标准件」+ onParamsChanged 恰一次
```

## 筛选回填/行级操作/装载回调（W17-T2）

- `setFilterValues(Map<String,Object>)`——程序化回填筛选值并**走与查询按钮同一链路**（参数
  快照 → 页号回 1 → 双模式重载）；未命中标签静默 no-op、缺席字段保持原值；DATE 字段收
  `LocalDate` 或 `yyyy-MM-dd` 串（其余类型 IAE）；未配筛选通道 IllegalStateException。
- `resetFilter()`——全字段回规格默认并经 FilterBar reset → onQuery 同语义联动。
- `getFilterBar()`——声明式筛选条读回（本版由包私有测试钩子转正，**同一字段同源实例**，
  未配返回 null）；字段值回填优先 `setFilterValues`（自带查询链路）。
- `setOnLoaded(Runnable)` / `setOnLoadError(Consumer<Throwable>)`——loader 异步装载成功/
  失败公开回调：**仅异步装载触发**（内存切片同步落表不触发；总数收缩回夹路径不触发）；失败
  收原 Throwable（load 返回 null 按异常路径收 IllegalStateException）；Notification 呈现
  照旧并行（旁路监听不替代呈现）。
- `setLoading(boolean)`——统一加载态首落本件（table 槽 CONTENT ↔ LOADING 骨架遮罩；
  loader 取数期自动进出，setData/setColumns 重灌兜底退出）。
- `setRowActions(List<String>, BiConsumer<Integer,String>)`——行级操作扩展：每行行尾操作钮
  （内层表子件覆盖层，钮区消费点击、其余区域穿透——行选择/双击编辑不受遮罩），回调收
  **数据视图行号**（所见即所点：排序/漏斗/翻页下钮位恒随行重排）；与工具栏 CRUD 三通道
  **正交并存**；再次调用整体替换；labels 非空且互不重复。

```java
import org.swelement.composite.AstCrudPage;
import org.swelement.composite.AstFilterBar;
import org.swelement.ui.AstTableColumn;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final AstCrudPage page = new AstCrudPage()
        .setColumns(new AstTableColumn("编码", 120), new AstTableColumn("名称", 180));
page.setFilterFields(new AstFilterBar.FilterFieldSpec("名称", AstFilterBar.FilterFieldSpec.Type.TEXT));
List<Object[]> data = new ArrayList<Object[]>();
data.add(new Object[]{"M-001", "铝锭"});
page.setData(data);
Map<String, Object> v = new LinkedHashMap<String, Object>();
v.put("名称", "轴承");
page.setFilterValues(v);                            // 走查询链路：页号回 1 + 重载
Object got = page.getFilterBar().collectParams().get("名称");   // -> "轴承"
page.resetFilter();                                 // 全字段回规格默认（FilterBar reset 同语义）
Object back = page.getFilterBar().collectParams().get("名称");  // -> null（默认空）
page.setRowActions(java.util.Arrays.asList("详情"), new java.util.function.BiConsumer<Integer, String>() { public void accept(Integer row, String label) {
    System.out.println(row + " -> " + label);       // 数据视图行号（所见即所点）
} });
page.setOnLoaded(new Runnable() { public void run() {
    System.out.println("loaded");                   // 仅 loader 异步装载成功触发
} });
page.setOnLoadError(new java.util.function.Consumer<Throwable>() { public void accept(Throwable t) {
    System.out.println(t.getMessage());             // 收原 Throwable；Notification 照旧并行
} });
page.setLoading(true);   // table 槽骨架遮罩（loader 取数期自动进出——同一开关）
page.setLoading(false);
```

自检：`java -ea -cp out org.swelement.composite.AstCrudPage`
