# ChecklistCard 设备点检卡

班前 / 周期点检的执行记录面板（批二十九，新场景）：头部信息行（设备/编号/点检人）+
点检项目表（项目名 + 点检基准 + 周期 + [正常][异常] 互斥改判 + 异常备注）+ 结论区
（自动建议实时刷新 + 提交〔全部点检后才可，回调后全卡锁定〕）。与
[IqcCard](iqccard.md)（来料检验卡）**同构**（逐项判定 + 提交锁定），域差异：点检是
**执行记录**——正常/异常二值 + 异常备注（现场处置描述），无让步概念（异常即报修，
不存在「异常但接收」）。

```java
import org.swelement.composite.AstChecklistCard;

AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检");
card.setInfo("立式加工中心 VMC-850", "CNC-01", "张三");
card.setItems(
        new AstChecklistCard.CheckItem("液压油位").standard("两刻度线之间"),
        new AstChecklistCard.CheckItem("气压").standard("0.5±0.05 MPa").cycle("班前"));
card.setOnSubmit(new AstChecklistCard.SubmitListener() {
    public void onSubmit(AstChecklistCard.CheckResult r, java.util.List<Integer> abnormalIndexes) {
        // 异常项转报修单归业务
    }
});
card.okItem(0);
card.abnormalItem(1);
card.setAbnormalNote(1, "表压 0.32，低于下限");   // 异常备注（可选）
card.submit();              // 全点检才成功；成功后锁定
```

## 结论建议

有未检项 → PENDING；全正常 → ALL_OK；任一异常 → ABNORMAL（空集 vacuous-ALL_OK
排除——空点检单无结论、不可提交）。提交终值 = suggest；提交后全卡锁定（改判与
备注均拒）；`setItems` 重灌复位（新点检单语义）。

## 异常备注（域差异增量）

`setAbnormalNote(i, note)`——现场处置描述：

- **任意态可写**（现场记录先行——先记备注再改判定是真实操作序）；
- **仅异常态渲染**（danger 色次要文本）；改判正常后不再显示；
- **数据保留供追溯**（改正常不清备注——与判定态解耦的记录语义）；
- 空白归一清除；锁定后拒绝。

## 色档

结论：PENDING=WARNING（待检）/ ALL_OK=SUCCESS（全部正常）/ ABNORMAL=DANGER
（存在异常）；判定钮正常 = SUCCESS / 异常 = DANGER（选中实心、未选描边——
IqcCard 同口径）。

## ChecklistCard 方法

| 方法 | 说明 |
|---|---|
| `AstChecklistCard(String)` | 构造：标题（如「CNC-01 班前点检」）；null/空白 IAE |
| `setInfo(device, code, checker)` | 头部三字段（空串跳行；null 归一）；链式 |
| `setItems(CheckItem...)` | 项目全量写入（≥1、元素非 null；判定/备注/锁复位）；链式 |
| `okItem(i)` / `abnormalItem(i)` | 逐项点检（改判自由；越界/锁定 false） |
| `setAbnormalNote(i, note)` / `getAbnormalNote(i)` | 异常备注（见上节；越界/锁定 false / null） |
| `getItemResult(i)` / `getUncheckedCount()` | 点检态（越界 UNCHECKED）/ 未检数 |
| `suggestResult()` | 结论建议（实时三态） |
| `submit()` | 提交（全检才成功；回调终值 + 异常下标升序；锁定） |
| `isSubmitted()` / `setOnSubmit(l)` | 锁定态 / 提交回调（null 清除） |

## CheckItem schema（链式）

`new CheckItem(name)`——项目名 null/空白 IAE；`.standard(s)` 点检基准、
`.cycle(c)` 周期（如「班前」/「每周」，可空）。

## V1 边界

- **项目不可增删**（重灌 setItems 复位）；
- **异常备注纯文本**（无结构化处置流转——报修单归业务）；
- **提交无二次确认**（业务可自加 AstMessageBox.confirm）；
- **无让步概念**（域差异申报——异常即报修）。

自检：`java -ea -cp out org.swelement.composite.AstChecklistCard`

## 判定回调/结果回显/只读模式（W17-T3）

`setOnItemChanged(BiConsumer<CheckItem,Boolean>)`——判定变化公开回调（程序
`okItem`/`abnormalItem` 与行内钮同路统一覆盖；同值重判也通知、越界拒绝不通知；
`loadResults` 回显**不**触发）；负载为 (在档 CheckItem 规范引用, 勾选态)。
`loadResults(Map<String,Boolean>)`——按项目名回显历史点检态：未在档名/值 null 跳过、部分
命中合法；**submitted 拒（返回 false）、readOnly 不拒**（预灌通道）；状态恢复非判定动作。
`setReadOnly(boolean)`——统一只读模式：判定/备注/提交全拒；**比 submitted 更强**——
submitted 两态均拒，`setItems` 重灌复位 submitted=false 后仍持续，恢复需显式
`setReadOnly(false)`；幂等。

```java
import org.swelement.composite.AstChecklistCard;
import java.util.LinkedHashMap;
import java.util.Map;

final AstChecklistCard card = new AstChecklistCard("CNC-01 班前点检");
final AstChecklistCard.CheckItem lub = new AstChecklistCard.CheckItem("导轨润滑").cycle("每周");
card.setItems(new AstChecklistCard.CheckItem("液压油位"), lub);
final int[] judged = {0};
card.setOnItemChanged(new java.util.function.BiConsumer<AstChecklistCard.CheckItem, Boolean>() { public void accept(AstChecklistCard.CheckItem it, Boolean ok) {
    judged[0]++;   // 判定动作语义（同值重判也通知）；loadResults 回显不触发
} });
Map<String, Boolean> m = new LinkedHashMap<String, Boolean>();
m.put("导轨润滑", Boolean.TRUE);    // 未在档名跳过、部分命中合法
m.put("不在档项", Boolean.FALSE);
boolean ok = card.loadResults(m);   // -> true（readOnly 不拒——预灌通道；judged 不增）
card.okItem(0);                     // judged[0]==1（程序与行内钮同路）
card.setReadOnly(true);
card.okItem(0);                     // -> false（判定写路全拒）
card.setItems(new AstChecklistCard.CheckItem("液压油位"), lub);   // 重灌复位 submitted
card.okItem(0);                     // -> false（readOnly 重灌后仍持续）
card.setReadOnly(false);
card.okItem(0);                     // -> true（恢复可写；judged[0]==2）
```

自检：`java -ea -cp out org.swelement.composite.AstChecklistCard`
