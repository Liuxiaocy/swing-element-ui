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
