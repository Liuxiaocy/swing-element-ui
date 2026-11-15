# TriStateCheckBox 三态复选框

三态循环复选框：未选 → 半选（indeterminate）→ 选中 → 未选。半选表达「子级部分选中」
的混选语义（macOS 风格白色短横线），适合父子级联选择的父节点。

## 基本用法

```java
import java.awt.event.ItemEvent;
import org.swelement.ui.AstTriStateCheckBox;

AstTriStateCheckBox cb = new AstTriStateCheckBox();
cb.addItemListener(e -> {                      // 状态变化通知（基类继承 API）
    if (e.getStateChange() == ItemEvent.SELECTED) System.out.println("选中");
});
cb.setState(AstTriStateCheckBox.State.INDETERMINATE);   // 直接设为半选（null 忽略）
cb.doClick();   // 点击循环推进：INDETERMINATE → SELECTED（鼠标/Space/Enter 同径）
```

## 状态与视觉

| 状态 | 语义 | 视觉 |
|---|---|---|
| UNSELECTED | 未选 | fillBlank 底 + controlBorder 派生圆角描边（≥ 3.0:1，WCAG 1.4.11），无符号 |
| INDETERMINATE | 半选（子级部分选中） | 加深 primary 底 + 白色短横线 |
| SELECTED | 选中 | 加深 primary 底 + 白色对勾 |

- 对勾/横线走 180ms alpha 过渡（check/dash 双通道），切换无跳变；
- 对比度（WCAG 2.1 AA）：白色符号直接画在主题 primary 上不达标（如浅色主题 #409EFF 上
  仅 2.55:1），填充底色由 primary 程序化逐级加深（×0.9）直至白符号对比度 ≥ 4.5:1——
  主题派生、跨主题成立，selfCheck 逐符号断言；
- 禁用态灰化不画符号（WCAG 1.4.3 disabled 豁免场景）。

## 表单集成（W9）

`AstTriStateCheckBox` 实现 `FormValueProvider` / `FormInvalidMarker`——放进
`AstForm.addField` 参与统一取值/回填（W9 前未实现 provider，放进表单在取初值时抛 IAE）。
值契约：`getFormValue()` 三态枚举字符串——`"true"`（SELECTED）/ `"false"`（UNSELECTED）/
`"null"`（INDETERMINATE）；`setFormValue(String)` 按字符串映射三态。

**未知串回填口径（写死）**：`"true"`→SELECTED、`"false"`→UNSELECTED、其余（`"null"`、
null 与任意未知串）→ **INDETERMINATE（半选），不抛**——与 Checkbox / Switch 的
「未知串忽略不动」口径**不同**（三态件以半选表达「值不定」，未知输入归入半选而非维持
旧态）。`setInvalid(true)` 亮 1px invalidInk 边框（danger 派生 ≥3:1）。

```java
import org.swelement.ui.AstForm;
import org.swelement.ui.AstTriStateCheckBox;

AstForm form = new AstForm();
AstTriStateCheckBox done = new AstTriStateCheckBox();
form.addField("子项完成度", done);        // W9：不再抛 IAE
done.setFormValue("true");               // → SELECTED
done.setFormValue("null");               // → INDETERMINATE（半选）
done.setFormValue("未知串");              // → INDETERMINATE（不抛——与 Checkbox/Switch 忽略口径不同）
String v = done.getFormValue();          // "true" / "false" / "null"
java.util.Map<String, String> values = form.getValues();   // 含 "子项完成度"="null"
```

## 文本形态（W13-T3）

`AstTriStateCheckBox(String text)` 构造**带标签形态**——方框靠左 + 右侧标签文本（首选宽随文本拓宽、高度仍 24）；`setText(String)` 运行时换标签，null 归一空串即回无标签形态（既有 24×24 口径零变化；`getText()` 恒非 null）。AccessibleName 合成规则（W13-T3 写死）：无标签为纯三态状态键（与 W13-T3 之前口径零变化）；有标签合成「标签，状态名」（AstCheckbox 同款）——a11y 读屏同时获知语义与状态。

```java
import org.swelement.ui.AstTriStateCheckBox;

AstTriStateCheckBox cb = new AstTriStateCheckBox("子项完成");   // 带标签构造（null 归一空串）
cb.setState(AstTriStateCheckBox.State.INDETERMINATE);   // 标签与半选视觉并存
cb.setText("终检确认");   // 运行时换标签（联动 AccessibleName 重合成+重排版重绘）
cb.setText(null);         // null 归一空串：回无标签 24×24 形态
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstTriStateCheckBox(String text)` | 带标签构造（W13-T3；方框靠左+右侧文本，首选宽随文本拓宽；null 归一空串） |
| `getText()` | 标签文本（恒非 null——null 入参已归一空串） |
| `setText(String)` | 设置标签文本（W13-T3：null 归一空串回无标签形态；联动 AccessibleName 重合成；同值短路） |
| `getState()` | 当前三态（不为 null） |
| `setState(State)` | 直接设置（绕过点击循环；null 忽略；变化时通知 ItemListener） |
| `isSelected()` | 仅 SELECTED 为 true（覆写基类二值语义） |
| `isIndeterminate()` | 是否半选 |
| `setSelected(boolean)` | 兼容基类二值 API：true→SELECTED、false→UNSELECTED（半选须用 setState） |
| `addItemListener(l)` / `removeItemListener(l)` | 状态监听（继承 AstInteractiveComponent；SELECTED 映射 SELECTED 事件，其余 DESELECTED） |
| `getFormValue()` / `setFormValue(String)` | 表单值读写（W9 FormValueProvider）：三态机器串 "true"/"false"/"null"（半选）；回填 "true"→SELECTED、"false"→UNSELECTED、其余（"null"/null/未知串）→INDETERMINATE 不抛（与 Checkbox/Switch 忽略口径不同） |
| `setInvalid(boolean)` | 校验无效红框（W9 FormInvalidMarker）：1px invalidInk 边框（danger 派生 ≥3:1），false 移除 |
| `doClick()` | 程序推进循环 |

自检：`java -ea -cp out org.swelement.ui.AstTriStateCheckBox`
