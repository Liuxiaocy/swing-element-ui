# IqcCard 来料检验

组合层（`org.swelement.composite` 包）：**来料检验卡**——新场景件（批十九），IQC 抽检判定面板：头部信息行（物料/批次/供应商）+ 检验项目表（[合格][不合格] 互斥改判）+ 结论区（自动建议实时刷新 + 让步接收 + 提交锁定）。聚合：壳 = AstCard、标签 = AstTag。

## 快速开始

```java
import org.swelement.composite.AstIqcCard;

AstIqcCard card = new AstIqcCard("IQC-20261006-01");
card.setInfo("轴承 6204ZZ", "B-2210", "华东轴承");
card.setItems(
        new AstIqcCard.IqcItem("外观").spec("无锈蚀划伤").method("目测"),
        new AstIqcCard.IqcItem("外径").spec("φ20+0/-0.01").method("千分尺"));
```

## 判定、让步与提交

```java
import org.swelement.composite.AstIqcCard;
import java.util.List;

AstIqcCard card = new AstIqcCard("IQC-01");
card.setItems(new AstIqcCard.IqcItem("外观"), new AstIqcCard.IqcItem("外径"));
card.setOnSubmit(new AstIqcCard.SubmitListener() {
    public void onSubmit(AstIqcCard.Verdict v, List<Integer> fails, boolean concession) {
        dao.save(v, fails, concession);
    }
});
card.passItem(0);            // 行内「合格」钮同路；改判自由
card.failItem(1);            // → 建议 FAIL
card.setConcession(true);    // 让步（仅建议 FAIL 可开；改判脱离 FAIL 自动关）
if (card.submit()) {         // 全判定才 true；成功后全卡锁定（判定/让步/重复提交全拒）
    // 回调终值 = concession ? CONCESSION : suggest
}
```

建议规则（`suggestVerdict()` 实时）：有未判 → PENDING；全合格 → PASS；任一不合格 → FAIL。

## 边界（V1）

- 无 AQL 抽样量计算（业务侧）；检验项目不可增删（重灌 `setItems` 复位判定并解除锁定）；提交无二次确认。

## 自检

`java -ea -cp out org.swelement.composite.AstIqcCard`——构造/IqcItem IAE/info 空字段跳行/判定与改判（越界/锁定拒绝）/建议三态实时/让步门禁（PENDING 不可开 + FAIL 可开 + 改判自动关 + 锁定拒）/提交（未判拒 → 全判成功 + 回调终值/失败索引/让步位 + 锁定全拒 + 重灌复位）/行内钮同路/双主题渲染烟雾。

## 整态灌入/撤销提交锁/判定回调/只读（W17-T3）

`setResults(ItemResult[],boolean,boolean)`——判定态+让步+提交锁三面一次落位（历史检验单
恢复）：**在档一致性契约**（长度==getItemCount、元素非 null、让步需有 FAIL 项、提交需无
UNTESTED 项，违者 IAE 且整卡不动）；整态恢复**覆盖提交锁**（newSubmitted=false 即解锁）；
**readOnly 不拒**（预灌通道）；**不触发 setOnItemJudged**。`reopen()`——撤销提交单向锁：
只撤锁不改数据（判定态与让步保留，judge/setConcession 恢复可用，复检改判后再 submit 重提）；
未提交态 no-op 返回 false；**不撤只读**。`setOnItemJudged(BiConsumer<IqcItem,ItemResult>)`——
判定回调（程序 pass/fail 与行内钮同路；setResults 整态恢复不触发）。`setReadOnly(boolean)`——
统一只读（判定/让步/提交全拒；submitted 两态均拒、重灌后持续、reopen 不撤）。
`setTitle(String)`——补转发 ui/AstCard 运行时改题口（null 归一空串）。

```java
import org.swelement.composite.AstIqcCard;

final AstIqcCard card = new AstIqcCard("来料检验");
card.setItems(new AstIqcCard.IqcItem("外观"), new AstIqcCard.IqcItem("尺寸"),
        new AstIqcCard.IqcItem("硬度"));
final int[] judged = {0};
card.setOnItemJudged(new java.util.function.BiConsumer<AstIqcCard.IqcItem, AstIqcCard.ItemResult>() { public void accept(AstIqcCard.IqcItem it, AstIqcCard.ItemResult r) {
    judged[0]++;   // 判定动作语义；setResults 整态恢复不触发
} });
card.setResults(new AstIqcCard.ItemResult[]{AstIqcCard.ItemResult.PASS,
        AstIqcCard.ItemResult.FAIL, AstIqcCard.ItemResult.PASS}, true, true);   // 整态恢复
card.reopen();      // -> true（撤提交锁；判定/让步保留）
card.passItem(2);   // -> true（judge 恢复可用；judged[0]==1）
card.reopen();      // -> false（本就未提交——no-op）
card.setReadOnly(true);
card.passItem(0);   // -> false（写路全拒）
card.setResults(new AstIqcCard.ItemResult[]{AstIqcCard.ItemResult.PASS,
        AstIqcCard.ItemResult.FAIL, AstIqcCard.ItemResult.PASS}, false, true);   // readOnly 不拒预灌
card.reopen();      // -> true（只撤锁——不撤只读）
card.passItem(0);   // -> false（readOnly 仍在）
card.setTitle("新题");   // 补转发 AstCard 运行时改题（null 归一空串）
```

自检：`java -ea -cp out org.swelement.composite.AstIqcCard`
