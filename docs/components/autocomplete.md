# Autocomplete 自动完成

包装既有输入框，按当前文本包含匹配候选并在输入框下方弹出候选列表。

## 基本用法

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

// 组合而非继承：构造时传入任意既有 AstInput（null 抛 IllegalArgumentException）
AstInput input = new AstInput("请输入框架名");
AstAutoComplete ac = new AstAutoComplete(input);

// 候选列表（自动去重，null 单项忽略）
ac.setSuggestions("swing", "swt", "javafx", "spring");

// 确认选择回调（Enter 或点击候选触发）
ac.addCompletionListener(v -> System.out.println("选中: " + v));
```

## 匹配与交互

- 包含匹配：候选包含当前输入文本即命中（先 trim、忽略大小写），最多展示 8 条，按候选原顺序截断；
- 键盘 ↑/↓ 移动高亮、Enter 确认回写文本、Esc 关闭；鼠标点击候选同径回写；
- 命中片段加粗 + 主题色高亮（对弹层底对比度 ≥ 4.5:1，WCAG AA）；
- 空文本 / 无匹配不弹浮层；失焦自动收起。

## 尺寸档位

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

AstInput input = new AstInput("档位");
AstAutoComplete ac = new AstAutoComplete(input);
ac.setSize(AstAutoComplete.SIZE_LARGE);    // 高 40
ac.setSize(AstAutoComplete.SIZE_DEFAULT);  // 高 32（默认档）
ac.setSize(AstAutoComplete.SIZE_SMALL);    // 高 28
```

## 表单集成（W9）

`AstAutoComplete` 实现 `FormValueProvider` / `FormInvalidMarker`——放进 `AstForm.addField`
参与统一校验/取值/回填（W9 前未实现 provider，放进表单在取初值时抛 IAE）。
值契约：`getFormValue()` = 内嵌输入框当前文本——确认候选（Enter/点击）的值即回写进文本，
故**选中项值与当前输入文本两态同一通道**（未选中时为当前输入文本，空态 `""`，机器格式 =
文本本身）；`setFormValue(String)` 经 updatingText 守卫写回文本——**程序回填不刷新候选
浮层**（表单 reset 不弹建议层）。`setInvalid(true)` 委托内层 AstInput 的 invalidInk 红框；
`setEnabled` 覆写连动内层输入框（`AstForm.setFieldEnabled` 对本组件真正生效——W9 前只置
外层 enabled 位、内层仍可编辑）。

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstForm;
import org.swelement.ui.AstInput;

AstForm form = new AstForm();
AstInput stationIn = new AstInput("输入 SMT / AOI / ASM");
AstAutoComplete station = new AstAutoComplete(stationIn);
station.setSuggestions("SMT-01", "SMT-02", "AOI-01", "ASM-03");
form.addField("负责工位", station, new AstForm.RequiredRule());   // W9：不再抛 IAE
String value = station.getFormValue();   // 确认候选后 = 候选文本；未选中时 = 当前输入
station.setFormValue("AOI-01");          // 回填：不弹建议层
boolean ok = form.validateField("负责工位");
```

## 对象候选（W12-T2）

`setSuggestions(List<T>, Function<T, String>)` 注册**对象候选**：弹层显示提炼文案（Function 提炼），
完成回调回**对象本体**——`addObjectCompletionListener(Consumer<Object>)` 是对象通道，
既有 `addCompletionListener(Consumer<String>)` 字符串通道**同存双轨**（两条通道各自收齐；
纯字符串候选时对象通道回调的即原字符串）。移除用 `removeObjectCompletionListener`。

**如实口径（过滤不变）**：无论静态候选还是 provider 取回的候选，结果仍按既有 contains
口径过滤（先 trim、忽略大小写，至多 8 条）——对象候选只扩展载荷新通道，不改变匹配管线。

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

AstInput in = new AstInput("输入设备名");
AstAutoComplete ac = new AstAutoComplete(in);
java.util.List<org.swelement.ui.AstTransfer.Item> eqs = new java.util.ArrayList<>();
eqs.add(new org.swelement.ui.AstTransfer.Item("EQ-001", "SMT 贴片机-01"));
eqs.add(new org.swelement.ui.AstTransfer.Item("EQ-010", "AOI 检测机-01"));
ac.setSuggestions(eqs, it -> it.label);   // 弹层显示提炼文案
// 监听器由组件强引用持有
final java.util.function.Consumer<Object> onObj = v -> {
    org.swelement.ui.AstTransfer.Item it = (org.swelement.ui.AstTransfer.Item) v;
    System.out.println("选中对象: " + it.key + " / " + it.label);   // 回对象本体
};
ac.addObjectCompletionListener(onObj);
ac.removeObjectCompletionListener(onObj);   // 成对注销
```

## 远程候选供给器（W12-T2）

`setSuggestionProvider(Function<String, List<String>>)` 进入远程候选模式：文本变化经 Debouncer
防抖（主题 delayDebounce 档，窗口内连续输入只取末次）后在**后台守护线程**调用 provider，
结果 EDT 回填并按既有 contains 口径过滤展示（与静态候选同管线）。

- provider 在后台线程执行——须自行保证线程安全；回调抛异常本次取数作废（不弹层）；
- 收敛：慢查询返回前输入已变（代次不匹配）或 provider 已取消，陈旧结果丢弃；
  空文本（trim 后）不取数并收层；
- 共存：provider 非空期间 `setSuggestions` 仍可预置候选，但每次取数结果会覆盖之；
- `setSuggestionProvider(null)` 取消远程模式并放弃未决取数，回到纯静态候选。

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

AstInput in = new AstInput("输入工单号");
AstAutoComplete ac = new AstAutoComplete(in);
ac.setSuggestionProvider(keyword -> {
    // 后台线程执行：替换为远程检索；返回 null/空列表 = 无候选
    return java.util.Arrays.asList("WO-2609-018", "WO-2609-021");
});
ac.setSuggestionProvider(null);   // 取消远程模式
```

## Autocomplete 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| input | 被包装的输入框（构造必填，null 抛 IAE） | AstInput | — | — |
| suggestions | 候选列表（去重；null/空清空并收起浮层） | List / String... | — | 空 |
| size | 尺寸档位（透传内嵌输入框） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 方法

| 方法 | 说明 |
|---|---|
| `setSuggestions(List<String>)` / `setSuggestions(String...)` | 设置候选列表（null 单项忽略） |
| `setSuggestions(List<T>, Function<T, String>)` | 对象候选（W12-T2）：弹层显示提炼文案、完成回调回对象本体（经 addObjectCompletionListener）；String 候选走恒等提炼零变化 |
| `addCompletionListener(Consumer<String>)` | 确认选择回调（null 抛 IAE）——字符串通道，与对象通道双轨同存 |
| `removeCompletionListener(Consumer<String>)` | 移除回调 |
| `addObjectCompletionListener(Consumer<Object>)` | 对象完成回调（W12-T2）：确认候选回对象本体（纯字符串候选即原字符串）；null 抛 IAE；监听器由组件强引用持有，匿名 lambda 可直接传入 |
| `removeObjectCompletionListener(Consumer<Object>)` | 注销对象完成回调（null/未注册无操作） |
| `setSuggestionProvider(Function<String, List<String>>)` | 远程候选供给器（W12-T2）：防抖 + 后台线程取候选，EDT 按 contains 过滤回填；null 取消远程模式 |
| `getInput()` | 取被包装的输入框 |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（非法档抛 IAE，SizeTier 为类型安全入口） |
| `getSizeTier()` | 查询当前尺寸档位 |
| `getFormValue()` / `setFormValue(String)` | 表单值读写（W9 FormValueProvider）：= 内嵌输入框文本（确认候选即文本，未选中时为当前输入，空态 ""）；回填经 updatingText 守卫不弹建议层，恒不抛 |
| `setInvalid(boolean)` | 校验无效红框（W9 FormInvalidMarker）：委托内层 AstInput 的 invalidInk 描边，包装容器自身不绘制 |
| `setEnabled(boolean)` | 覆写连动内层输入框（W9）：AstForm.setFieldEnabled 对本组件真正生效（此前内层仍可编辑） |
| `requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` / `isFocusOwner()` / `hasFocus()` | 焦点五件套转发内层文本组件（A1）：委托被包装的 AstInput，两级级联直达内层文本框；`requestFocus()` 为 void，其余返回 boolean；外层非 Tab 停靠点；点击装饰区即进入输入 |

焦点委托（A1）：外层包装容器不是 Tab 停靠点，`ac.requestFocusInWindow()` 经被包装的 AstInput
级联到内层文本框（`ac.isFocusOwner()` / `ac.hasFocus()` 镜像内层焦点），编程聚焦直调组件即可，
无需经 `getInput()` 再摸内层。

自检：`java -ea -cp out org.swelement.ui.AstAutoComplete`
