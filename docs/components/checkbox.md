# Checkbox 多选框

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

一组备选项中进行多选。

## 基本用法

基础的多选框用法。

![基本用法](../screenshots/checkbox-default.png)

```java
import org.swelement.ui.AstCheckbox;

// 创建多选框
AstCheckbox checkbox1 = new AstCheckbox("选项A");
AstCheckbox checkbox2 = new AstCheckbox("选项B");
AstCheckbox checkbox3 = new AstCheckbox("选项C");
```

## 禁用状态

禁用状态的多选框。

![禁用状态](../screenshots/checkbox-disabled.png)

```java
import org.swelement.ui.AstCheckbox;

// 禁用多选框
AstCheckbox disabledCheckbox = new AstCheckbox("禁用选项");
disabledCheckbox.setEnabled(false);
```

## 按钮样式

将多选框渲染为 Element 风格的「分段按钮」（segmented）。选中项填满主色、文字为白色；
未选中为浅底 + 常规文字；相邻并排时形成连成一体的分段控件外观。与勾选框不同，按钮样式下
不绘制独立勾选框——整个按钮即为选中指示器，且组内各项可独立多选。

```java
import org.swelement.ui.AstCheckbox;

// 按钮样式：直角分段按钮，选中=主色填充+白字（可多选）
AstCheckbox b1 = new AstCheckbox("苹果");
AstCheckbox b2 = new AstCheckbox("香蕉");
AstCheckbox b3 = new AstCheckbox("橙子");
b1.setButtonStyle(true);
b2.setButtonStyle(true);
b3.setButtonStyle(true);
b1.setSelected(true);
b3.setSelected(true);   // 多个可同时选中
```

## Group 多选族（W13-T5）

`AstCheckbox.Group` 管理一组多选框：取值/回填为**分号拼接串**约定（javadoc 写死）——`getSelectedItems()` 返回已选成员标签按组内添加序以英文分号 `';'` 拼接（空选返回空串）；`setSelectedItems(String)` 按分号拆分逐项与成员标签精确匹配（列出的勾选、未列出的取消；null 视同空串=全清；无匹配项静默忽略）。`setMin` / `setMax` 达限拦截（≥0，0=不设限；矛盾入参抛 IAE）：取消后选中数将小于 min / 勾选后超过 max 时该次操作被**静默阻断**——无状态变化，整组回调不触发。`addChangeListener(Consumer<String>)` 组值每次实际变化时回调当前分号串——覆盖成员勾选/取消（交互与程序同源）、`setSelectedItems` 批量写回（逐成员生效序）、已勾选成员 `remove` 出组的组值缩减；**达限阻断不触发**（弱引用持有——匿名 lambda 请保持外部引用；null 抛 IAE；单监听器异常逐个隔离留痕）。

**Group 不入 FormValueProvider 面（登记）**：AstForm 取值不收 Group——表单场景按成员逐一 `addField` 或业务侧自行聚合分号串。同一实例同一时间只属一个 Group（换组请先 `remove`）；已勾选成员入组即计入组值（成员操作，不触发整组回调）。

```java
import org.swelement.ui.AstCheckbox;

AstCheckbox.Group grp = new AstCheckbox.Group();
AstCheckbox a = new AstCheckbox("点检");
AstCheckbox b = new AstCheckbox("测量");
AstCheckbox c = new AstCheckbox("包装");
grp.add(a); grp.add(b); grp.add(c);
grp.setMax(2);   // 达限：已选 2 件再勾第 3 件被静默阻断（组值不变、回调不触发）
java.util.function.Consumer<String> onGrp = items ->
        System.out.println("组值 " + items);   // 强引用持有（弱引用多播）
grp.addChangeListener(onGrp);
grp.setSelectedItems("点检;包装");   // 分号串回填（列出的勾选、未列出的取消）
String v = grp.getSelectedItems();   // "点检;包装"
```

## Checkbox 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| text | 多选框文字 | String | — | — |
| buttonStyle | 是否启用按钮样式（分段按钮） | boolean | `true` / `false` | `false` |

## Checkbox 方法

| 方法 | 说明 |
|------|------|
| `void setButtonStyle(boolean on)` | 启用/关闭按钮样式 |
| `boolean isButtonStyle()` | 是否处于按钮样式 |
| `void addChangeListener(Consumer<Boolean> l)` | 注册变更监听（B6 反馈补）——任何值变化（用户交互或程序 `setSelected`/`setFormValue`）回调新值；弱引用持有（匿名 lambda 请保持外部引用）；EDT 约定同 Swing |
| `void removeChangeListener(Consumer<Boolean> l)` | 注销变更监听 |
| `Group.add(AstCheckbox)` / `Group.remove(AstCheckbox)` | 组成员登记/移出（引用置入；重复 add 幂等；已勾选成员 remove 出组触发组值缩减回调；成员保留自身勾选态） |
| `Group.getSelectedItems()` | 组值：已选标签按添加序分号拼接（空选空串——W13-T5 分号串约定） |
| `Group.setSelectedItems(String)` | 分号串回填（列出的勾选、未列出的取消；null=全清；达限项静默不生效） |
| `Group.setMin(int)` / `Group.setMax(int)` | 达限拦截（0=不设限；负数或 min/max 矛盾抛 IAE）——超额操作静默阻断、回调不触发 |
| `Group.addChangeListener(Consumer<String>)` | 整组监听：组值每次实际变化回调当前分号串（达限阻断不触发；null 抛 IAE；弱引用） |
| `Group.removeChangeListener(Consumer<String>)` | 注销整组监听（null/未注册无操作） |

```java
import org.swelement.ui.AstCheckbox;
import java.util.function.Consumer;

AstCheckbox cb = new AstCheckbox("自动保存");
Consumer<Boolean> onChange = v -> System.out.println("开关: " + v);   // 持有引用（弱引用防泄漏）
cb.addChangeListener(onChange);
cb.setSelected(true);   // 回调 v=true（交互点击同源触发）
```
