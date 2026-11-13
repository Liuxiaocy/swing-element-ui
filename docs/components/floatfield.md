# FloatField 浮动标签输入框

Material 浮动 label 惯例的单行输入框：无焦点且无内容时 label 以正常字号垂直居中占位，
获得焦点或已有内容时 label 上浮到顶部并缩小字号（y + 字号双通道 150ms 插值）。

## 基本用法

```java
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstIcon;

AstFloatField field = new AstFloatField("用户名");
field.setLeadingIcon(AstIcon.Type.USER);   // 前导图标（静态装饰，颜色随主题 token）
field.setText("ast");                      // 有内容 → label 上浮
field.setError("用户名不能为空");            // 错误态：红描边 + 底部红字（首选高度自动加一行）
field.clearError();                        // 清除错误态
String v = field.getText();
```

## 交互与视觉

- 点击组件任意区域（含 label 占位区）聚焦输入框；
- 错误态走 danger 系 token（描边 + 底部文字，对比度满足 WCAG AA，selfCheck 断言）；
- label 上浮动画走 anim.goTo 中断续接——快速点击进出不闪回重播。

## 变化监听、回车提交与焦点（A1）

- **变化监听** `addChangeListener(Consumer<String>)`：任何文本变化（键入或程序 `setText`）回调新文本，
  按 Document 事件逐次回调——与 AstInput / AstTextArea 同款 TextFieldSupport、同口径；回调线程跟随
  setText 调用线程。
- **回车提交** `addActionListener(ActionListener)`：Enter 触发（字段激活语义），事件源为 AstFloatField 自身。
  **有人听才吞**：未注册监听时 Enter 不被拦截，窗口默认按钮、外层 Enter 绑定照常生效；注册后由监听器消费。
- **焦点直达**：`requestFocusInWindow()` 等焦点五件套转发内层输入框（`requestFocus()` 为 void，其余返回
  boolean）；外层容器不再是 Tab 停靠点，Tab 直达输入框；点击任意区域聚焦（上文既有行为）与之合并为一套。
- 两个监听通道均**弱引用持有**：监听器须保持强引用（实际工程存为字段），匿名 lambda 直接传入且无外部
  引用会被 GC 后静默失效；add(null) 抛 IllegalArgumentException。

```java
import java.awt.event.ActionListener;
import java.util.function.Consumer;
import org.swelement.ui.AstFloatField;

AstFloatField account = new AstFloatField("账号");
Consumer<String> onChange = text -> System.out.println("当前: " + text);        // 强引用持有（弱引用多播）
ActionListener onSubmit = e -> System.out.println("提交: " + account.getText());
account.addChangeListener(onChange);    // 键入或程序 setText 均回调新文本
account.addActionListener(onSubmit);    // Enter 触发；e.getSource() == account
boolean requested = account.requestFocusInWindow();   // 焦点直达内层输入框
account.removeChangeListener(onChange); // 成对注销
account.removeActionListener(onSubmit);
```

## 尺寸档位

```java
import org.swelement.ui.AstFloatField;

AstFloatField f = new AstFloatField("备注");
f.setSize(AstFloatField.SIZE_LARGE);    // 总高 48
f.setSize(AstFloatField.SIZE_DEFAULT);  // 总高 44（默认档，S-5 豁免独立规格）
f.setSize(AstFloatField.SIZE_SMALL);    // 总高 40
```

44px 是浮动标签字段（含 label 行）的独立规格，不并入普通输入家族的 40/32/28 三档
（档位只在其上下各推一档 48/40，label 行/输入行/错误行随档位内边距联动）。

## 表单集成（W9）

`AstFloatField` 实现 `FormValueProvider` / `FormInvalidMarker`——放进 `AstForm.addField`
参与统一校验/取值/回填（W9 前未实现 provider，放进表单在取初值时抛 IAE）。
值契约：`getFormValue()` 机器格式 = 输入文本本身（与 `getText()` 同一通道，空态 `""`，
无显示格式转换）；`setFormValue(String)` 写回文本通道，label 浮动状态随内容联动；文本
通道无解析失败路径，回填恒不抛。`setInvalid(true)` 复用组件既有错误态红描边
（danger 派生 ≥3:1）但不占错误文字行——表单错误文案由 AstForm 错误标签承担，本件只亮框，
与 `setError(String)` 相互独立。

```java
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
AstFloatField equip = new AstFloatField("设备编号");
form.addField("设备编号", equip, new AstForm.RequiredRule());   // W9：不再抛 IAE
String value = equip.getFormValue();   // 机器格式 = 输入文本（空态 ""）
equip.setFormValue("EQ-2609");         // 回填：label 随内容上浮
boolean ok = form.validateField("设备编号");   // 部分校验（失败时红框走 setInvalid）
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstFloatField(placeholder)` | 构造（placeholder 为浮动 label 文字） |
| `getText()` / `setText(t)` | 文本读写（null 按 "" 处理） |
| `setPlaceholder(p)` / `getPlaceholder()` | 浮动 label 文字 |
| `setLeadingIcon(AstIcon.Type)` / `getLeadingIcon()` | 前导图标 |
| `setError(msg)` / `clearError()` / `getError()` | 错误态（null 清除） |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（非法档抛 IAE；SizeTier 为类型安全入口） |
| `getSizeTier()` | 查询当前尺寸档位 |
| `addChangeListener(Consumer<String>)` / `removeChangeListener(Consumer<String>)` | 文本变化监听（A1，与 Input 族同款 TextFieldSupport）：键入或程序 setText 均回调新文本；弱引用持有（须保持强引用），add(null) 抛 IAE |
| `addActionListener(ActionListener)` / `removeActionListener(ActionListener)` | 回车提交监听（A1）：Enter 触发，事件源为 AstFloatField；有人听才吞（无存活监听时 Enter 照常落到默认按钮/外层绑定）；弱引用持有（须保持强引用），add(null) 抛 IAE |
| `requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` / `isFocusOwner()` / `hasFocus()` | 焦点五件套转发内层文本组件（A1）：`requestFocus()` 为 void，其余返回 boolean；外层非 Tab 停靠点；点击装饰区即进入输入 |
| `getFormValue()` / `setFormValue(String)` | 表单值读写（W9 FormValueProvider）：机器格式 = 输入文本（与 getText 同通道，空态 ""），回填联动 label 浮动，恒不抛 |
| `setInvalid(boolean)` | 校验无效红框（W9 FormInvalidMarker）：复用错误态红描边但不占错误文字行、不改首选高度；与 setError 相互独立 |

自检：`java -ea -cp out org.swelement.ui.AstFloatField`
