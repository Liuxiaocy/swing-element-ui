# ScheduleBoard 排产看板

产线 × 时段的工单排布网格（批二十八，新场景）：统计头（四状态计数）+ 产线行
（行名 + 行负载 + 时段槽位列，槽内工单卡：状态 tag / 单号 / 产品 / 数量进度）+
状态流转 API + 点击选中回调。与 [AndonBoard](andonboard.md)（安灯看板）同族的
Board 聚合件，视角互补——**安灯看异常、排产看计划**。

```java
import org.swelement.composite.AstScheduleBoard;

AstScheduleBoard board = new AstScheduleBoard("十月上旬 排产", "早班", "中班", "夜班");
AstScheduleBoard.WorkOrder first =
        new AstScheduleBoard.WorkOrder("WO-2601-001", "L1 一号线", "早班", 500).product("XF-300 变速箱");
board.setOrders(first, new AstScheduleBoard.WorkOrder("WO-2601-002", "L1 一号线", "中班", 400));
board.setOnOrderChanged(new AstScheduleBoard.OrderListener() {
    public void onOrderChanged(AstScheduleBoard.WorkOrder o,
                               AstScheduleBoard.OrderStatus from, AstScheduleBoard.OrderStatus to) {
        // 持久化归业务（EDT 回调）
    }
});
board.start(first);                 // PLANNED→RUNNING
board.updateProgress(first, 180);   // 执行中增量汇报（进度条刷新）
board.complete(first);              // RUNNING→DONE（完成量落满位）
```

## 流转矩阵

| 迁移 | API | 说明 |
|---|---|---|
| PLANNED→RUNNING | `start(o)` | 开工 |
| RUNNING→DONE | `complete(o)` | 完工（done = planned 落满位） |
| PLANNED/RUNNING→DELAYED | `delay(o)` | 延误 |
| DELAYED→RUNNING | `resume(o)` | 恢复执行（完成量保留——中断恢复语义） |

DONE 为终态；**DELAYED 不可直接 complete**（须先 resume——「延误中」是执行中断
语义）。非法迁移返回 false、不回调、不变更；合法迁移触发 `OrderListener`。

## 进度汇报

RUNNING 态 `updateProgress(o, done)`：完成量 0..计划量（**越界抛
IllegalArgumentException** 消息附值与域；负值同理）；非 RUNNING 或面板外实例
返回 false 不变更。进度非状态迁移，不触发回调。

## 网格语义

- **时段列构造即定**（`new AstScheduleBoard(title, slots...)`——重复 / 空白 /
  null 槽位 IAE）；工单槽位须在列内（`setOrders` 时校验，否则 IAE）；
- **产线行按工单 `line` 字段派生**（插入序）；行负载 = 单数 + 计划量合计；
- 空槽位画虚线占位（排产版位可视化）；
- **点击工单卡** = 选中（primary 描边）+ `OrderClickListener` 回调；
  `setSelected(o)` 程序化选中不触发点击回调，面板外实例 = 清除。

## 色档

状态：PLANNED=INFO（已排产）/ RUNNING=PRIMARY（执行中，含进度条）/
DONE=SUCCESS（已完成，文字淡化）/ DELAYED=DANGER（延误，卡描边 danger）。

## ScheduleBoard 方法

| 方法 | 说明 |
|---|---|
| `AstScheduleBoard(String, String...)` | 构造：标题 + 时段槽位列（列序即展示序）；IAE 家族见上 |
| `setOrders(WorkOrder...)` | 全量写入（身份去重；null 元素 / 槽位不在列内 IAE）；链式 |
| `getOrderCount()` / `getLineCount()` | 工单总数 / 产线行数 |
| `findOrder(String orderNo)` | 按工单号查工单（W11：命中原引用；未命中 null；null 入参 IAE） | |
| `getCountByStatus(s)` / `getOrdersByStatus(s)` | 按状态计数 / 快照列表 |
| `getStatus(o)` | 指定工单状态（面板外 / null 返回 null） |
| `start/complete/delay/resume(o)` | 流转 API（见矩阵；非法返回 false） |
| `updateProgress(o, done)` | 执行中增量汇报（域 IAE / 态拒绝） |
| `setSelected(o)` / `getSelected()` | 选中管理（面板外 = 清除） |
| `setOnOrderChanged(l)` / `setOnOrderClicked(l)` | 流转 / 点击回调（null 清除） |

## WorkOrder schema（链式）

`new WorkOrder(orderNo, line, slot, plannedQty)`——单号 / 产线 / 槽位 null 或
空白 IAE，计划量 < 1 IAE；`.product(p)` 链式；status 与 doneQty 由面板管理
（默认 PLANNED / 0）。

## V1 边界

- **时段列构造即定**（不随单变更重排列）；
- **无排产编辑 / 拖拽调整**（数据由业务写入；持久化与撤销归业务）；
- **行内无流转钮**（流转走 API——排产调整是计划员操作，非看板浏览操作）；
- **无状态过滤视图**（网格语义下过滤意义弱，安灯看板已有该形态）；
- **时段为文本槽位**（非时间轴刻度——时间轴视图见图表族 AstGantt）。

自检：`java -ea -cp out org.swelement.composite.AstScheduleBoard`

## 增量更新（W7 批次 B）

`addOrder(WorkOrder o)` 追加一张工单：

- 校验与 `setOrders` 同源（null / 槽位不在面板列内 IAE）；重复实例静默丢弃（一格镜像
  双计是身份语义冲突——setOrders 同口径）；
- 与格内已有工单同产线同槽位时**竖排堆叠**（冲突布局语义与 setOrders 装配一致）；新
  产线即时派生新行、统计头同步刷新；既有选中保持。

```java
import org.swelement.composite.AstScheduleBoard;

AstScheduleBoard board = new AstScheduleBoard("十月上旬 · 一车间排产", "早班", "中班", "夜班");
board.addOrder(new AstScheduleBoard.WorkOrder("WO-2601-006", "L2 二号线", "中班", 260)
        .product("端盖法兰"));   // 空槽入位；同格再追加则竖排堆叠
```

## 移除与加载态（W17-T2）

`removeOrder(String orderNo)`——按单号移除：命中即从数据源移除（行区全量重建 + 统计头刷新），
被移除的恰是选中单时清除选中（setOrders 口径：不在板内即无选中）；**未命中 no-op**（计数/
选中/渲染均不动）；null 单号 IAE（findOrder 同源守卫）。`setLoading(boolean)`——统一加载态
（LIST 型骨架只遮行区，统计头在卡外不被遮；本件无 loader 通道，纯手动开关需显式退出）。

```java
import org.swelement.composite.AstScheduleBoard;

AstScheduleBoard board = new AstScheduleBoard("十月排产", "早班", "中班");
board.setOrders(new AstScheduleBoard.WorkOrder("WO-001", "L1", "早班", 100),
        new AstScheduleBoard.WorkOrder("WO-002", "L1", "中班", 200));
board.findOrder("WO-002");       // 命中原引用 / 未命中 null（W11 读口）
board.removeOrder("WO-002");     // -> getOrderCount()==1；移除选中单即清除选中
board.removeOrder("WO-999");     // 未命中 no-op（仍 1 单）
board.setLoading(true);          // 行区骨架（统计头不遮；纯手动开关）
board.setLoading(false);
```

自检：`java -ea -cp out org.swelement.composite.AstScheduleBoard`
