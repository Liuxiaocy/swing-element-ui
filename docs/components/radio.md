# Radio 单选框

一组备选项中进行单选。

## 基本用法

基础的单选框用法。

![基本用法](../screenshots/radio-default.png)

```java
import org.swelement.ui.AstRadio;

// 创建单选框
AstRadio radio1 = new AstRadio("选项A");
AstRadio radio2 = new AstRadio("选项B");
AstRadio radio3 = new AstRadio("选项C");
```

## 禁用状态

禁用状态的单选框。

![禁用状态](../screenshots/radio-disabled.png)

```java
import org.swelement.ui.AstRadio;

// 禁用单选框
AstRadio disabledRadio = new AstRadio("禁用选项");
disabledRadio.setEnabled(false);
```

## 按钮样式

将单选框渲染为 Element 风格的「分段按钮」（segmented）。选中项填满主色、文字为白色；
未选中为浅底 + 常规文字；相邻并排时形成连成一体的分段控件外观。

```java
import org.swelement.ui.AstRadio;

// 按钮样式：直角分段按钮，选中=主色填充+白字
AstRadio r1 = new AstRadio("上海");
AstRadio r2 = new AstRadio("北京");
AstRadio r3 = new AstRadio("广州");
r1.setButtonStyle(true);
r2.setButtonStyle(true);
r3.setButtonStyle(true);
r2.setSelected(true);   // 默认选中项（填满主色）

// 组互斥：同一 Group 内最多一个被选中
AstRadio.Group g = new AstRadio.Group();
g.add(r1); g.add(r2); g.add(r3);
```

## 整组回调与索引口（W13-T2）

`Group.addChangeListener` 在组内任一成员**成为选中件**时回调新选中的单选按钮（互斥落定后触发——覆盖成员自身 `setSelected(true)` 与 `setSelectedIndex` 两条路径；`clearSelection` 与取消选中因无「新选中件」不回调；重复选中同一件不重复触发）。`setSelectedIndex(index)` 经成员既有 `setSelected(true)` 通道——互斥与整组回调同源；索引越界抛 `IndexOutOfBoundsException` 且不改组状态。`getSelectedIndex()` 返回当前选中件索引（add 顺序），无选中 -1（与 `getSelected()` 的 null 口径互补）。回调入参与监听器均为弱引用纪律（匿名 lambda 请保持外部引用；null 监听器抛 IAE）。

```java
import org.swelement.ui.AstRadio;

AstRadio.Group g = new AstRadio.Group();
g.add(new AstRadio("白班"));
g.add(new AstRadio("中班"));
g.add(new AstRadio("夜班"));
java.util.function.Consumer<AstRadio> onShift =
        r -> System.out.println(r.getText() + " · 索引 " + g.getSelectedIndex());   // 强引用持有（弱引用多播）
g.addChangeListener(onShift);
g.setSelectedIndex(0);              // 索引口：互斥与回调同源（回调 r=白班）
int idx = g.getSelectedIndex();     // 0；无选中时 -1
g.removeChangeListener(onShift);    // 注销（null/未注册无操作）
```

## Radio 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| text | 单选框文字 | String | — | — |
| buttonStyle | 是否启用按钮样式（分段按钮） | boolean | `true` / `false` | `false` |

## Radio 方法

| 方法 | 说明 |
|------|------|
| `void setButtonStyle(boolean on)` | 启用/关闭按钮样式 |
| `boolean isButtonStyle()` | 是否处于按钮样式 |
| `void addChangeListener(Consumer<AstRadio> l)` | 整组选中变化监听（W13-T2）：成员成为选中件时回调新选中件（互斥落定后；clearSelection/取消不回调；null 抛 IAE；弱引用——匿名 lambda 请保持外部引用） |
| `void removeChangeListener(Consumer<AstRadio> l)` | 注销整组监听（null/未注册无操作） |
| `void setSelectedIndex(int index)` | 按索引选中（W13-T2；经成员 setSelected(true) 通道——互斥与回调同源；越界抛 IndexOutOfBoundsException 且不改组状态） |
| `int getSelectedIndex()` | 当前选中件索引（add 顺序）；无选中 -1（与 getSelected() 的 null 口径互补） |