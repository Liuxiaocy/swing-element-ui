# DescCard 描述卡

组合层（`org.swelement.composite` 包）：**描述卡**——ProDescriptions 对应，键值对 schema + 浏览↔编辑切换。聚合既有件：壳 = AstCard（头右侧 = 业务附加区 + 编辑钮）；浏览态 = AstDescriptions（列数可配，默认 2）；编辑态 = AstDynamicForm（FieldSpec TEXT——必填校验、错误行呈现全量机制白得）。

## 快速开始

```java
import org.swelement.composite.AstDescCard;

AstDescCard card = new AstDescCard("设备档案");
card.setItems(
        new AstDescCard.ItemSpec("设备编号").value("CNC-01").required(true),
        new AstDescCard.ItemSpec("负责人").value("王工"),
        new AstDescCard.ItemSpec("安装位置").value("T3 工位"));
```

## 浏览↔编辑与保存语义

```java
import org.swelement.composite.AstDescCard;
import java.util.Map;

AstDescCard card = new AstDescCard("设备档案");
card.setItems(new AstDescCard.ItemSpec("编号").value("CNC-01").required(true),
        new AstDescCard.ItemSpec("位置").value("T3"));
card.setEditing(true);            // 以当前已提交值新建表单（恒成功）
boolean ok = card.setEditing(false);   // 提交：校验通过→落值+切回浏览+返回 true；
                                      // 失败→保持编辑态返回 false（错误行自带呈现）
Map<String, String> values = card.getValues();   // label→已提交值（编辑中未保存不落）
card.setOnSaved(new AstDescCard.SaveListener() {
    public void onSaved(Map<String, String> newValues) { System.out.println("persist: " + newValues); }
});
```

卡头「编辑/保存」钮与 setEditing 同路；`addExtra(JComponent)` 头部附加区（编辑钮左侧）。

## 视觉与实现

- 三层聚合零自绘：卡壳/浏览/编辑全部复用基础件既有 token；i18n 组件级仅编辑钮双态 2 键；
- 每次进编辑以当前值新建 AstDynamicForm（编辑中状态不污染展示值）；
- 值取「已提交」口径——保存成功才落入 items/getValues。

## 编辑控件类型与取消（V2）

```java
import org.swelement.composite.AstDescCard;
import org.swelement.ui.AstDynamicForm;

AstDescCard card = new AstDescCard("档案");
card.setItems(
        new AstDescCard.ItemSpec("类型").value("生产")
                .editor(AstDynamicForm.InputType.SELECT).options("生产", "质检", "维修"),
        new AstDescCard.ItemSpec("日期").value("2026-03-12").editor(AstDynamicForm.InputType.DATE));
card.setEditing(true);
card.cancelEditing();   // 丢弃未保存输入回浏览态（卡头取消钮，编辑态可见）
```

编辑控件默认 TEXT，可经 editor(InputType) 换 SELECT（配 options）/DATE 等全类型（映射
AstDynamicForm.FieldSpec——校验机制不变）。

## 边界

- ~~SELECT/DATE 编辑、取消钮~~：批十四 V2 已内建；
- 重复标签后写覆盖（getValues 即 map 语义）。

## 自检

`java -ea -cp out org.swelement.composite.AstDescCard`——构造/ItemSpec IAE/浏览态装配与取值/列数重建/编辑表单与默认值落位/保存成功路径（收值+回调+切回浏览）/校验失败留编辑态与已提交口径/修正后再保存/附加区 IAE/空态编辑守卫/双主题渲染烟雾。

## 编辑钮开关与保存拦截（W17-T3）

`setEditable(boolean)`——false 隐藏卡头编辑钮（**挡的是 UI 入口钮**：与 `setEditing` 语义
分工写死——setEditable(false) 后程序 `setEditing(true)` 仍可进入编辑，编辑态取消钮照常；
仅隐藏钮不改变任何编辑/保存行为）；幂等。`setOnBeforeSave(Predicate<Map<String,String>>)`——
保存前置拦截：挂 `setEditing(false)` 提交路径上，**表单结构校验通过后、值落 items 前**触发，
收待落候选值快照（label→编辑器当前值）；返回 false 阻止（值不落、保持编辑态、SaveListener
不发；拒绝提示归业务自呈现）；拦截器抛异常按拒绝处理（fail-closed）；取消编辑不经拦截；
null 清除（保存直通）。

```java
import org.swelement.composite.AstDescCard;
import java.util.Map;

final AstDescCard card = new AstDescCard("设备档案");
card.setItems(new AstDescCard.ItemSpec("位置").value("一车间"));
final int[] saved = {0};
card.setOnSaved(new AstDescCard.SaveListener() { public void onSaved(Map<String, String> v) {
    saved[0]++;
} });
card.setEditing(true);
card.setOnBeforeSave(new java.util.function.Predicate<Map<String, String>>() { public boolean test(Map<String, String> candidate) {
    String loc = candidate.get("位置");
    return loc != null && !loc.trim().isEmpty();   // 位置清空即拒（校验过后触发）
} });
card.setEditable(false);   // 隐藏编辑钮（程序 setEditing 通道不受影响）
card.setEditable(true);
card.setOnBeforeSave(null);   // 清除拦截 -> 保存直通
card.setEditing(false);
int n = saved[0];   // -> 1（拦截返回 false 时保持编辑态且 onSaved 不发——守卫语义）
```

自检：`java -ea -cp out org.swelement.composite.AstDescCard`
