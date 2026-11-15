# Input 输入框

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

输入框组件，支持占位符、可清空、密码切换、前后缀图标、前后缀复合元素、最大长度与字数统计，以及输入建议（autocomplete）。

## 基本用法

基础的输入框用法。

```java
import org.swelement.ui.AstInput;

// 带占位符的输入框
AstInput input = new AstInput("请输入内容");
```

## 可清空

输入框右侧显示清空按钮。

```java
import org.swelement.ui.AstInput;

// 输入内容后，鼠标悬停显示清空按钮
AstInput clearableInput = new AstInput("请输入内容");
```

## 密码框

`AstInput(TEXT)` 第二个参数传 `AstInput.PASSWORD` 即为密码框，自带眼睛按钮可切换明文。

```java
import org.swelement.ui.AstInput;

AstInput pwd = new AstInput("请输入密码", AstInput.PASSWORD);
```

## 前后缀图标

`setPrefixIcon(int)` / `setSuffixIcon(int)` 接收 `AstIcon.Type` 常量。
重复设置会替换、不叠加。

```java
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstInput;

AstInput search = new AstInput("搜索");
search.setPrefixIcon(AstIcon.SEARCH);

AstInput config = new AstInput("");
config.setSuffixIcon(AstIcon.SETTING);
```

## 前后缀复合元素

`setPrefixComponent(JComponent)` / `setSuffixComponent(JComponent)` 接受任意 Swing 组件作为前缀/后缀，常用于：
URL 前缀（`Http://`）、单位后缀（`.com`）、表单校验图标、操作按钮等。

```java
import javax.swing.JLabel;
import org.swelement.ui.AstInput;

AstInput url = new AstInput("example");
url.setPrefixComponent(new JLabel("Http://"));
url.setSuffixComponent(new JLabel(".com"));
```

## 最大长度与字数统计

`setMaxLength(int)` 一旦传入正整数，立即启用 DocumentFilter 截断超长输入，
同时在右侧渲染 `当前长度/上限` 字数标签（`TEXT_REGULAR` 配色，对比度达标）。

```java
import org.swelement.ui.AstInput;

AstInput tweet = new AstInput("说点什么");
tweet.setMaxLength(140);
```

`setMaxLength(0)` 解除限制并隐藏字数。

## 输入建议（autocomplete）

通过 `setSuggestions(String...)` 注册候选项，浮层基于 `AnimatedPopup`：
- `setShowSuggestionsOnFocus(true)` 聚焦即展开全部候选；否则仅在用户键入后展示
- 输入文本与候选项**不区分大小写**做包含匹配
- 上下方向键 / 鼠标点击候选 → 回填文本
- 点击浮层外部自动收起

```java
import org.swelement.ui.AstInput;

AstInput fruit = new AstInput("输入水果名");
fruit.setSuggestions("apple", "apricot", "banana", "cherry");
fruit.setShowSuggestionsOnFocus(true);  // 聚焦即展示全部
// 或保留默认：仅在键入时按子串过滤
```

也可传入 List：

```java
import java.util.Arrays;
import org.swelement.ui.AstInput;

AstInput tag = new AstInput("添加标签");
tag.setSuggestions(Arrays.asList("java", "javascript", "python", "rust"));
```

## 焦点直达与回车提交（A1）

- **焦点直达**：`requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` /
  `isFocusOwner()` / `hasFocus()` 转发内层文本框——编程聚焦直调组件即可（如表单「聚焦首个错误」），
  无需遍历摸内层；返回值同 Swing 原签名（`requestFocus()` 为 void，其余 boolean）。
- **Tab 直达**：外层容器不再是 Tab 停靠点，Tab 一次即进入内层文本框（原先先停外层空壳）。
- **点击装饰区即输入**：点击边框 / 内边距 / 前后缀图标区，内层文本框直接获焦。
- **回车提交** `addActionListener(ActionListener)`：Enter 触发（字段激活语义），事件源为
  AstInput 自身；建议浮层打开且有高亮项时 Enter 先选中建议、**不触发**提交；密码框同样触发。
  **有人听才吞**（Swing JTextField 原语义）：未注册监听时 Enter 不被输入框拦截，窗口默认按钮、
  外层 Enter 绑定（如对话框 Enter=确认）照常生效；注册后 Enter 由监听器消费。
  **弱引用持有**——监听器须保持强引用（实际工程存为页面/控制器字段），匿名 lambda 直接传入
  且无外部引用会被 GC 后静默失效；`addActionListener(null)` 抛 IllegalArgumentException。

```java
import java.awt.event.ActionListener;
import org.swelement.ui.AstInput;

AstInput keyword = new AstInput("输入关键词后回车");
ActionListener onSubmit = e -> System.out.println("提交: " + keyword.getText());   // 强引用持有（弱引用多播）
keyword.addActionListener(onSubmit);      // Enter 触发；e.getSource() == keyword
boolean requested = keyword.requestFocusInWindow();   // 焦点直达内层文本框
keyword.removeActionListener(onSubmit);   // 成对注销
```

## 禁用状态

```java
import org.swelement.ui.AstInput;

AstInput disabledInput = new AstInput("请输入内容");
disabledInput.setEnabled(false);
```

## 只读编辑（W12-T1）

`setEditable(false)` 停输入**不禁用**：键盘输入被拦、外观保持常态、文本仍可选中复制——
与 `setEnabled(false)` 的禁用态（灰化、不响应）区分，适合「值由程序写入、操作员不可改」
的回显场景；`isEditable()` 读回（默认 true）。

```java
import org.swelement.ui.AstInput;

AstInput wo = new AstInput("工单号");
wo.setText("WO-2609-018");
wo.setEditable(false);              // 只读：停输入不禁用
boolean editable = wo.isEditable(); // false
wo.setEditable(true);               // 恢复可编辑
```

## Input 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| placeholder | 占位符文本 | String | — | — |
| tier | 尺寸档位（构造后 `setSize`） | int | `SIZE_LARGE`=0 / `SIZE_DEFAULT`=1 / `SIZE_SMALL`=2 | `SIZE_DEFAULT` |
| type | 输入框类型 | int | `TEXT`=0 / `PASSWORD`=1 | `TEXT` |

## Input 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getText | 获取输入框文本 | — | String |
| setText | 设置输入框文本 | String t | void |
| setPrefixIcon | 设置前缀图标（`AstIcon.Type`） | int iconType | void |
| setSuffixIcon | 设置后缀图标（`AstIcon.Type`） | int iconType | void |
| setPrefixComponent | 设置前缀复合元素 | JComponent c | void |
| setSuffixComponent | 设置后缀复合元素 | JComponent c | void |
| setMaxLength | 设置最大长度（>0 启用 DocumentFilter 与字数统计；0 解除） | int max | void |
| setSuggestions | 设置输入建议候选项（数组） | String... items | void |
| setSuggestions | 设置输入建议候选项（列表） | List&lt;String&gt; items | void |
| setShowSuggestionsOnFocus | 聚焦是否立即展开全部候选 | boolean | void |
| setEditable / isEditable | 只读开关（W12-T1）：false 停输入不禁用——文本仍可选中复制，外观保持常态（与 setEnabled 禁用态区分）；isEditable 读回 | boolean editable / — | void / boolean |
| setSize | 切换尺寸档位 | int tier | void |
| setEnabled | 启用/禁用 | boolean | void |
| addActionListener / removeActionListener | 回车提交监听（A1）：Enter 触发，事件源为 AstInput；建议浮层高亮期 Enter 选建议、不触发；有人听才吞（无存活监听时 Enter 照常落到默认按钮/外层绑定）；弱引用持有（须保持强引用），add(null) 抛 IAE | ActionListener l | void |
| requestFocusInWindow / requestFocus / isFocusOwner / hasFocus | 焦点五件套转发内层文本组件（A1）；外层非 Tab 停靠点；点击装饰区即进入输入 | — / boolean temporary（requestFocus 重载） | boolean（`requestFocus()` 为 void） |