# RecordList 记录列表

组合层（`org.swelement.composite` 包）：**记录列表**——ProList 对应，schema 驱动的富记录行列表。每行经 `RecordSpec` 声明五要素（头像 / 标题+标签 / 多行描述 / 元信息 / 行操作），组件负责渲染、分页、选择、加载态与空态——替代业务侧反复手写的「行卡片拼装 + 翻页接线」。

> 与 AstListPage 的分工：ListPage 是四槽纯布局骨架（自备表格）；本件是「数据 → 富行」装配件。与 AstCrudPage 的分工：CrudPage 是表格型 CRUD 工作台；本件是卡片行型列表（行操作经 `actions` 逃生舱，无内建增删改通道）。

## 快速开始

```java
import org.swelement.composite.AstRecordList;
import org.swelement.ui.AstTag;
import java.util.Arrays;

AstRecordList list = new AstRecordList();
list.setPageSize(3);
list.setData(Arrays.asList(
        new AstRecordList.RecordSpec("CNC-01 加工中心").tag("运行中", AstTag.Type.SUCCESS)
                .description("主轴 8,400 rpm · 温度 82°C", "工单 WO-2211 · 工序 精铣")
                .avatar('C'),
        new AstRecordList.RecordSpec("AGV-02 搬运车").tag("充电", AstTag.Type.INFO)
                .description("电量 34% · 充电桩 P2")));
list.setSelectable(true);
```

## 数据双模式

```java
import org.swelement.composite.AstRecordList;

AstRecordList list = new AstRecordList();
// 内存模式：全量 + 本地分页切片（页号回 1）
java.util.List<AstRecordList.RecordSpec> allRecords = java.util.Arrays.asList(
        new AstRecordList.RecordSpec("CNC-01"), new AstRecordList.RecordSpec("CNC-02"));
list.setData(allRecords);
// loader 模式：AsyncTasks 工作线程取数，回填与 total 驱动在 EDT；在途请求按序号作废
list.setDataLoader((page, pageSize, params) -> new AstRecordList.RecordPage(
        java.util.Arrays.asList(new AstRecordList.RecordSpec("远程行-" + page)), 42));
list.refresh();   // 内存=重切片当前页 / loader=重取当前页
```

`RecordPage(records, totalCount)` 修正契约同 `DataLoader.PageResult`（null records → 空列表；totalCount<0 → records.size()）。取数期间自动进入加载态（AstSkeleton LIST 型占位——循环仅加载态期间运行，零空闲时钟）；装载失败经窗口祖先确定性挂载 AstNotification error（未入窗落 stderr 不炸回调链；复用 `crudpage.load-error-*` 键）。

## 选择与行渲染逃生舱

```java
import org.swelement.composite.AstRecordList;

AstRecordList list = new AstRecordList();
list.setData(java.util.Arrays.asList(new AstRecordList.RecordSpec("R1")));
list.setSelectable(true);                 // 头部全选行 + 行级勾选框
int[] idx = list.getCheckedIndices();     // 当前页行号（升序）
java.util.List<AstRecordList.RecordSpec> checked = list.getCheckedRecords();
list.setAllChecked(true);
list.setRowRenderer((record, rowInPage) -> new javax.swing.JLabel("★ " + record.getTitle()));   // 全自定义行；null 恢复默认
```

全选头与行勾选经同步卫兵防反馈环（行取消 → 头清 → 不反向广播全清）。

## 过滤通道与跨页选择（V2）

```java
import org.swelement.composite.AstRecordList;

AstRecordList list = new AstRecordList();
// loader 模式：过滤参数快照直通（外接 AstFilterBar 一行接线示意）
// bar.setOnQuery(() -> list.setFilterParams(bar.collectParams()));
list.setFilterParams(null);                        // 清空过滤
// 内存模式：谓词过滤（total 随过滤视图重算）
list.setRecordFilter(new java.util.function.Predicate<AstRecordList.RecordSpec>() {
    public boolean test(AstRecordList.RecordSpec r) { return r.getTitle().contains("CNC"); }
});
// 跨页选择：勾选经 RecordSpec 实例身份跨页持久（头部全选仍=当前页，AntD 口径）
list.setCrossPageSelection(true);
AstRecordList.RecordSpec record = new AstRecordList.RecordSpec("R1");
boolean on = list.isRecordChecked(record);
list.setRecordChecked(record, true);
java.util.List<AstRecordList.RecordSpec> all = list.getCheckedRecords();   // 全页并集
```

RecordLoader 签名含 filterParams 第三参（`load(page, pageSize, filterParams)`，恒非 null 可为空 map）。

## 视觉与实现

- 默认行布局：`[checkbox?] [avatar?] [标题+标签 / 描述×n] ←拉伸→ [extra] [actions]`；标题 fontBase 加粗 textPrimary、描述 textRegular（W18-T1 AA 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用）、标签 AstTag、头像直径 = controlHeight(SMALL) 档。
- 间距全 token：行内边距 spaceSm 上下 / spaceMd 左右；行间 1px borderBase 分隔线（末行无）；分页器 SOUTH 右对齐，行区滚动（三态卡 rows/loading/empty）。
- 空态 AstEmpty（复用既有键）；i18n 组件级仅 `record-list.select-all` 一键。

## 边界

- ~~跨页选择 / 过滤通道~~：批十一 V2 已内建（见上节）——getCheckedIndices 仍为页内行号口径；
- ~~无 hover 行高亮~~：批十四 V2 已内建（默认开，fillBase 行底色，`setHighlightOnHover` 可关）；
- 内存模式过滤不消费 filterParams（字段异构，经 setRecordFilter 谓词自定义）。

## 自检

`java -ea -cp out org.swelement.composite.AstRecordList`——RecordSpec 链式与 IAE/构造装配/内存分页切片（3/3/1）/五要素默认渲染（含头像 token 直径）/选择与全选反馈环回归/loader 异步回填与在途作废/异常与 null 返回路径/加载态三态卡/自定义渲染器/**跨页选择（集持久·翻页恢复·并集·关闭回落）/过滤参数直通与清空/内存谓词 total 重算**/双主题渲染烟雾。

## 行点击/勾选回调与增量增删（W17-T4）

`setOnRecordClick(BiConsumer<RecordSpec,MouseEvent>)` / `setOnCheckedChanged(BiConsumer
<RecordSpec,Boolean>)`——内部行 MouseAdapter/ItemListener 既有形态转公开：整行可点（含
自定义渲染器行），负载为**在档 RecordSpec 规范引用**（非拷贝；MouseEvent 为 Swing 派发
对象不得复用改写）；勾选通道=AstCheckbox 状态实际变化（用户点击、程序
`setRecordChecked`/`setAllChecked`、全选头联动与跨页恢复回填逐行触发）。`addRecord`
/`removeRecord`——内存模式增量口（loader 模式与未初始化 IllegalStateException；remove 按
**引用同一性**定位首个命中、未命中静默 no-op、跨页勾选集同步清出；页收缩回夹末页）。

```java
import org.swelement.composite.AstRecordList;
import org.swelement.ui.AstTag;
import java.util.ArrayList;
import java.util.Arrays;

final AstRecordList list = new AstRecordList();
AstRecordList.RecordSpec cnc = new AstRecordList.RecordSpec("CNC-01")
        .tag("运行中", AstTag.Type.SUCCESS);
list.setData(new ArrayList<AstRecordList.RecordSpec>(Arrays.asList(cnc)));
list.setOnRecordClick(new java.util.function.BiConsumer<AstRecordList.RecordSpec, java.awt.event.MouseEvent>() { public void accept(AstRecordList.RecordSpec r, java.awt.event.MouseEvent e) {
    System.out.println(r.getTitle());   // 整行可点；事件对象不得复用改写
} });
list.setOnCheckedChanged(new java.util.function.BiConsumer<AstRecordList.RecordSpec, Boolean>() { public void accept(AstRecordList.RecordSpec r, Boolean checked) {
    System.out.println(r.getTitle() + " -> " + checked);
} });
AstRecordList.RecordSpec agv = new AstRecordList.RecordSpec("AGV-02");
list.addRecord(agv);
int total = list.getPagination().getTotalCount();   // -> 2（total 随过滤视图重算）
list.removeRecord(agv);   // 原引用命中 -> 1
list.removeRecord(new AstRecordList.RecordSpec("AGV-02"));   // 等值新实例未命中 no-op（引用同一性）
```

自检：`java -ea -cp out org.swelement.composite.AstRecordList`
