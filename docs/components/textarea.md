# TextArea 多行文本输入框

多行文本输入组件：透明滚动面板包裹 JTextArea（自动换行、按词折行），复用输入框家族的边框 / 聚焦描边 / 占位符视觉语言。

## 基本用法

指定占位符、显示行数与列数。

```java
import org.swelement.ui.AstTextArea;

AstTextArea memo = new AstTextArea("请输入备注信息", 3, 20);
memo.setText("第一行内容");
String text = memo.getText();
```

## 占位符与自动换行

无文本且未聚焦时在左上角显示占位符（顶对齐），输入内容后消失；内嵌 JTextArea 开启 `lineWrap` + `wrapStyleWord`，长文本按词折行。聚焦时边框变主题色（描边宽度不变，恒 1px——仅变色），hover 时背景过渡；最小高度钉在首选高度，父容器空间不足时不会被压成单行残条。

```java
AstTextArea desc = new AstTextArea("请输入详细描述", 5, 30);
desc.setText("设备异常描述……");
String value = desc.getFormValue();   // 等同 getText()，含换行
```

## 行数与尺寸档位

首选高度由 `rows` 驱动（行高 × rows + 档位上下内边距 10 / 8 / 6），`columns` 决定宽度基准；三档尺寸只调内边距与首选高。

```java
AstTextArea tall = new AstTextArea("请输入", 8, 20);   // 8 行比 3 行更高
tall.setSize(AstTextArea.SIZE_LARGE);                  // SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
int tier = tall.getSizeTier();
```

## 表单集成与禁用

组件实现 `FormValueProvider` / `FormInvalidMarker`：可直接 `AstForm.addField("备注", area, new AstForm.MaxLengthRule(200))` 参与校验与取值；校验失败红描边优先于 focus / hover 态。禁用时联动内嵌 JTextArea。

```java
AstTextArea remark = new AstTextArea("请输入备注", 3, 20);
remark.setFormValue("第一批次\n复检合格");   // null 视为空串
remark.setInvalid(true);                    // 校验失败红描边
remark.setEnabled(false);                   // 禁用（联动内嵌 JTextArea）
```

## 焦点直达（A1）

`requestFocusInWindow()` 等焦点五件套转发内层 JTextArea（`requestFocus()` 为 void，其余返回
boolean，同 Swing 原签名）；外层容器不再是 Tab 停靠点，Tab 直达文本区；点击边框 / 内边距等装饰区
即进入输入。Enter 在多行输入中是换行，故不提供 `addActionListener`；文本变化走既有
`addChangeListener`（见 [API 参考](../api/input-select-tree.md)）。

```java
AstTextArea note = new AstTextArea("请输入处理意见", 3, 20);
boolean requested = note.requestFocusInWindow();   // 焦点直达内层 JTextArea
boolean focused = note.isFocusOwner();             // 镜像内层焦点（外层自身不持焦）
```

## TextArea 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| placeholder | 占位符文本（构造时设定） | String | — | 构造参数 |
| rows | 显示行数（驱动首选高度） | int | &gt; 0 | 构造参数 |
| columns | 显示列数（字符数） | int | &gt; 0 | 构造参数 |
| sizeTier | 尺寸档位（上下内边距 10 / 8 / 6） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 字数上限与只读（W12-T1）

`setMaxLength(int)` 一旦传入正整数，立即对内嵌 JTextArea 挂 DocumentFilter 截断超长输入
（保留前缀），并在面板下方右对齐渲染 `当前/上限` 字数计数（`maxLength == 0` 时隐藏、布局零变化）；
`setEditable(false)` 只读停输入**不禁用**（文本仍可选中复制，与 `setEnabled(false)` 区分），
`isEditable()` 读回。

```java
import org.swelement.ui.AstTextArea;

AstTextArea remark = new AstTextArea("限 10 字备注", 3, 16);
remark.setMaxLength(10);             // 超限输入截为前缀；右下角出现字数计数
remark.setText("设备点检正常");       // 6 字 → 计数 "6/10"
remark.setEditable(false);           // 只读：停输入不禁用
boolean editable = remark.isEditable();
remark.setMaxLength(0);              // 解除限制并隐藏计数
```

## TextArea 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstTextArea | 构造多行文本输入框 | String placeholder, int rows, int columns | 构造器 |
| getText | 获取全部文本（含换行） | — | String |
| setText | 设置文本 | String t | void |
| setMaxLength | 最大长度（W12-T1）：>0 挂 DocumentFilter 截断超长输入（保留前缀）并在下方右对齐渲染字数计数；0 解除并隐藏 | int max | void |
| setEditable / isEditable | 只读开关（W12-T1）：false 停输入不禁用——文本仍可选中复制（与 setEnabled 禁用态区分）；isEditable 读回 | boolean editable / — | void / boolean |
| setSize / getSizeTier | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE）/ 查询档位 | int t 或 SizeTier tier / — | void / int |
| setEnabled | 启用 / 禁用（联动内嵌 JTextArea） | boolean enabled | void |
| getFormValue | 表单取值（等同 getText） | — | String |
| setFormValue | 表单值写回（null 视为空串） | String v | void |
| setInvalid | 校验失败红描边开关 | boolean inv | void |
| requestFocusInWindow / requestFocus / isFocusOwner / hasFocus | 焦点五件套转发内层文本组件（A1）；外层非 Tab 停靠点；点击装饰区即进入输入 | — / boolean temporary（requestFocus 重载） | boolean（`requestFocus()` 为 void） |
