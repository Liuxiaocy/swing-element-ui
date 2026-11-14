# Mentions 提及输入

`@` 触发弹人选列表、键盘/鼠标选择、插入提及。

```java
import org.swelement.ui.AstMentions;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

AstMentions mentions = new AstMentions();
mentions.setItems("张三", "李四", "王五");
Consumer<List<String>> onMention = names -> System.out.println("提及: " + names);   // 强引用持有（弱引用多播）
mentions.addMentionListener(onMention);
new javax.swing.JPanel().add(mentions);
```

## 交互

- 键入 `@` 后紧跟文字 → 实时过滤候选（contains，大小写不敏感）
- ↑/↓ 移动 / Enter 选中 / Esc 关闭 / 鼠标点击同径
- 选中后替换 `@xx` 为 `@全名 `（含尾空格）

## 提及监听（A5 行为修复）

`addMentionListener` 为**真追加**的弱引用多播（按注册序触发，每监听器收独立名单拷贝），配对
`removeMentionListener` 注销（null/未注册无操作）。**弱引用持有**——监听器须保持强引用（实际工程存为
页面/控制器字段），匿名 lambda 直接传入且无外部引用会被 GC 后静默失效。

A5 前该方法名为 add 实为单槽直赋，三处行为随规范修正：① 二次调用由**覆盖**先前监听器改为**追加**
（两个监听器都收到）；② `addMentionListener(null)` 由「清除监听」改为抛 IllegalArgumentException
——注销改走 `removeMentionListener`；③ 引用强度由单槽**强持**改为**弱引用**——A5 前匿名 lambda
直传长期有效，A5 后无外部强引用者会在 GC 后静默失效，须改持有（其余组件旧 setter 的 legacy 槽
仍为强引用，不受影响）。

## Enter 提交（W11）

`setSubmitListener(Consumer<String>)`：内层文本区 **Enter（候选弹层关闭时）或 Ctrl+Enter
（恒提交，弹层开亦然）** 按下即回调当前全文；**Shift+Enter 插入换行不提交**（Element 惯例）；
**@ 候选弹层开时 Enter 仍为选中候选**（替换 `@xx` 为全名，既有语义优先，不提交）。
独占槽语义：重复 `set` 替换先前提交监听器（含经 `addSubmitListener` 追加的），
`setSubmitListener(null)` 清除全部（AstScanField.setScanListener(null) 同款）；多播需求用
`addSubmitListener` / `removeSubmitListener`。A5 持有纪律：弱引用多播——匿名 lambda 无外部
引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstMentions;
import java.util.function.Consumer;

AstMentions m = new AstMentions();
m.setItems("张三", "李四");
// 强持有（A5 弱引用纪律——匿名 lambda 无外部引用会被 GC 静默失效）
final Consumer<String> onSubmit = text -> System.out.println("已提交：" + text);
m.setSubmitListener(onSubmit);   // 独占槽：重复 set 替换、null 清除
m.setText("工单已下发");
// 聚焦内层文本区后：Enter → 已提交：工单已下发；Ctrl+Enter 同（弹层开亦然）；
// Shift+Enter → 插入换行不提交；键入 @张 后弹层开时 Enter → 选中候选（不提交）
m.setSubmitListener(null);       // 清除（此后 Enter 不再派发提交）
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstMentions()` | 构造 |
| `setItems(String...)` | 候选列表（null 元素 IAE） |
| `addMentionListener(Consumer<List<String>>)` | 注册提及变更监听（A5 真追加弱引用多播，注册序触发；null 抛 IAE——A5 前为覆盖式单槽强持、null 清除） |
| `removeMentionListener(Consumer<List<String>>)` | 注销提及变更监听（A5；null/未注册无操作） |
| `setSubmitListener(Consumer<String>)` | 设置提交监听（W11，独占槽——重复 set 替换、null 清除）：Enter（弹层关）/ Ctrl+Enter 提交当前全文 |
| `addSubmitListener(Consumer<String>)` | 追加提交监听（W11，A5 多播，注册序触发；null 抛 IAE） |
| `removeSubmitListener(Consumer<String>)` | 注销提交监听（W11；null/未注册无操作） |
| `getMentioned()` | 当前已提及名单 |
| `getText()` / `setText(String)` | 全文读写 |

自检：`java -ea -cp out org.swelement.ui.AstMentions`
