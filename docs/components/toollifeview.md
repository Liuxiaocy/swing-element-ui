# ToolLifeView 刀具寿命

数控加工刀具的寿命追踪面板（批四十九，新场景）：统计头（四状态计数）+ 刀具行
（状态 tag + 编号/名称/工位 + 累计/寿命分钟 + 寿命比进度条 + 行内换刀钮）+ 换刀
流转（replace → REPLACED，回调）。与 [DeviceMonitorView](devicemonitorview.md)
（设备监控墙）同族——**监控看设备状态、刀具寿命看消耗件额度**。

```java
import org.swelement.composite.AstToolLifeView;

AstToolLifeView view = new AstToolLifeView("一号车间 刀具寿命");
AstToolLifeView.ToolItem t1 =
        new AstToolLifeView.ToolItem("T01", "φ12 立铣刀", 460, 500).station("CNC-01");
view.setTools(t1, new AstToolLifeView.ToolItem("T02", "φ8 钻头", 120, 600).station("CNC-02"));
view.setOnReplaced(new AstToolLifeView.ToolListener() {
    public void onReplaced(AstToolLifeView.ToolItem tool) {
        dao.recordToolChange(tool.getCode());   // 换刀记录归业务
    }
});
view.replace(t1);   // ACTIVE/WARNING/EXPIRED → REPLACED（回调）
```

## 状态派生与流转

寿命比 = 累计 / 寿命额度：

| 状态 | 条件 | 色档 |
|---|---|---|
| ACTIVE 在用 | < 80% | INFO |
| WARNING 临期 | ≥ 80% | WARNING |
| EXPIRED 到期 | ≥ 100% | DANGER |
| REPLACED 已换 | `replace` 流转（终态） | SUCCESS |

**REPLACED 终态不可变**（`usage` 抛 IAE）；同型号新刀以新 ToolItem 实例入列，
历史刀留列追溯。

## ToolItem schema（链式）

`new ToolItem(code, name, [used,] life)`——编号空白 IAE、寿命 < 1 IAE、累计域
0..寿命×2（防溢出，超寿命运转由业务申报）；`.name/.station/.usage(used, life)`
链式（usage 域校验同构造，已换拒绝）。

## ToolLifeView 方法

| 方法 | 说明 |
|---|---|
| `AstToolLifeView(String)` | 构造（标题空白 IAE） |
| `setTools(ToolItem...)` | 全量写入（身份去重；null 元素 IAE）；链式 |
| `getToolCount()` / `getCountByStatus(s)` | 计数 |
| `getTools()` / `getToolsByStatus(s)` | 刀具快照（W11：防御性副本）/ 按状态过滤快照（null 状态 IAE） | |
| `getStatus(t)` | 指定刀具状态（面板外 / null → null） |
| `replace(t)` | 换刀流转（成功回调；面板外/已换 false） |
| `setOnReplaced(l)` | 换刀回调（null 清除） |

## V1 边界

- **寿命分钟由业务汇报**（`usage` 全量写入，无自动加工时长累计——机床数采归业务）；
- **行内仅换刀钮**（寿命调整 / 报废原因不做）；
- 无刀具分组 / 图形化寿命矩阵（矩阵视图可后续以图表族扩展）。

自检：`java -ea -cp out org.swelement.composite.AstToolLifeView`

## 增量更新（W7 批次 B）

`updateUsage(ToolItem t, int used)` 单刀增量用量更新：

- **防倒退**：`used` &lt; 当前累计抛 IAE（类注释申报的增量口径）；域校验（0..寿命×2）与
  状态重派生（REPLACED 拒绝）复用模型 `ToolItem.usage`；视图刷新走 `setTools` 同款
  syncSummary + renderRows 路径（统计头 / 行内分钟文案 / 寿命比进度条 / 状态 tag 全随
  寿命比重新派生）；
- 面板外 / null 入参 no-op 返回 false。

```java
import org.swelement.composite.AstToolLifeView;

AstToolLifeView view = new AstToolLifeView("一号车间 · 刀具寿命");
AstToolLifeView.ToolItem t1 = new AstToolLifeView.ToolItem("T01", "φ12 立铣刀", 460, 500);
view.setTools(t1);
view.updateUsage(t1, 475);       // 460 → 475（92% → 95%，状态随寿命比重新派生）
// view.updateUsage(t1, 400);    // 倒退 → IAE（防倒退口径）
```
