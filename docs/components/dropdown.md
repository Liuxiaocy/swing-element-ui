# Dropdown 下拉菜单

包装一个按钮作为触发器，点击展开 / 收起菜单项列表：PRIMARY 按钮 + 右置矢量下拉
caret，菜单行高 32px、行间 1px 分隔线、hover 主色淡染高亮。8 项以内显示为纯列表，
≥ 9 项自动包裹 JScrollPane 限高滚动；点击菜单项执行动作并自动收起，点击弹层外部
自动关闭。

## 基本用法

菜单项用 `AstDropdown.Item`（label + 可选 ActionListener）数组传入；action 传 null
表示无动作的占位项。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDropdown;

AstDropdown.Item[] items = new AstDropdown.Item[]{
        new AstDropdown.Item("刷新", null),
        new AstDropdown.Item("置顶", null),
        new AstDropdown.Item("导出 CSV", null)
};

AstDropdown dd = new AstDropdown("操作菜单", items);

JPanel title = new JPanel();
title.add(new JLabel("批次列表"));
title.add(dd);

JFrame frame = new JFrame();
frame.add(title);
frame.setSize(480, 320);
frame.setVisible(true);
```

## 菜单项动作

Item 的 action 为标准 ActionListener，点击菜单项时回调并自动收起菜单。

```java
import org.swelement.ui.AstDropdown;

AstDropdown.Item delete = new AstDropdown.Item("删除", new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { /* 执行删除 */ } });

AstDropdown.Item[] items = new AstDropdown.Item[]{ delete, new AstDropdown.Item("取消", null) };
AstDropdown dd = new AstDropdown("更多", items);
```

## 展开方向与程序化控制

三参构造指定展开方向（默认 BELOW）；`showDropdown` / `hideDropdown` / `toggle`
支持程序化开合，`setInvokerText` 修改触发按钮文字；`setEnabled(false)` 会级联禁用
内部触发按钮（禁用后不可再展开）。

```java
import org.swelement.ui.AstDropdown;

AstDropdown.Item[] items = new AstDropdown.Item[]{ new AstDropdown.Item("操作1", null), new AstDropdown.Item("操作2", null) };

AstDropdown ddUp = new AstDropdown("更多", items, org.swelement.core.AnimatedPopup.Direction.ABOVE);

ddUp.setInvokerText("更多操作");   // 修改触发按钮文字（不含 caret 图标）
ddUp.showDropdown();              // 程序化展开
ddUp.hideDropdown();              // 收起（带滑出动画）
boolean opened = ddUp.isOpen();

ddUp.setEnabled(false);           // 级联禁用触发按钮
```

## 键盘导航（W11）

弹层展开后菜单面板取得焦点（WHEN_FOCUSED 键位，AstContextMenu 同款交互）：**↑/↓ 循环
移动高亮**（跳过禁用项；↑ 从首项绕到末项）、**Enter 触发**高亮项动作并收起（action 为 null
的占位项仅收起；**禁用项不触发但仍收起**）、**Esc 收起**。展开即首项高亮（首个可导航行——
全禁用时无高亮）。触发器由内部 AstButton 承担焦点与 Space/Enter 激活（闭合态容器不参与
Tab 顺序，键位不变）。

## 动态项与禁用（W11）

运行时结构四口 + 禁用启停：`setItems`（整体替换，构造器同款校验）/ `addItem`（末尾追加）/
`removeItem`（摘除；**摘空且正展开直接收起**，空菜单 `showDropdown` 抛 IAE）/ `setItemEnabled`
（**等值替换**：位次与 label/action 原样，仅换 enabled）。禁用项（`new Item(label, action, false)`
或运行时禁用）：**静音灰渲染（对行底 ≥4.5:1 派生）、hover/键盘高亮跳过、鼠标点击不触发不
收起、Enter 不触发但仍收起**。结构变更后键盘高亮程序性复位；正展开时弹层按原锚点重装配
（重算首选尺寸 + 重新定位，不重播入场动画）。

```java
import org.swelement.ui.AstDropdown;

AstDropdown dd = new AstDropdown("操作", new AstDropdown.Item[]{
        new AstDropdown.Item("添加", null),
        new AstDropdown.Item("删除", null)});
int n0 = dd.getItemCount();        // → 2
dd.setItems(new AstDropdown.Item[]{
        new AstDropdown.Item("启用项", null),
        new AstDropdown.Item("禁用项", null, false)});   // 构造期禁用：灰显、↑↓ 跳过、不触发
dd.addItem(new AstDropdown.Item("追加", null));          // → getItemCount() == 3
dd.removeItem(2);                                        // → getItemCount() == 2（越界抛 IOOBE）
dd.setItemEnabled(1, true);    // 运行时启用：等值替换（位次/label/action 原样，仅换 enabled）
dd.setItemEnabled(1, false);   // 运行时禁用：点击不触发不收起；Enter 不触发但仍收起
```

## Dropdown 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| invokerLabel | 触发按钮文字（矢量 caret 为图标，不拼进文字） | String | 非空 | —（必填） |
| items | 菜单项数组（构造时防御性拷贝） | Item[] | 至少 1 项、不含 null；≥ 9 项自动滚动 | —（必填） |
| dir | 展开方向 | AnimatedPopup.Direction | BELOW / ABOVE / LEFT / RIGHT | BELOW |

`Item` 字段：`label`（String，非空）、`action`（ActionListener，可为 null）与
`enabled`（boolean，W11——false 为禁用项，运行时经 `setItemEnabled` 等值替换）。

## Dropdown 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstDropdown | 创建下拉菜单（默认向下展开） | String invokerLabel, Item[] items | — |
| AstDropdown | 创建指定展开方向的下拉菜单 | String invokerLabel, Item[] items, AnimatedPopup.Direction dir | — |
| Item | 构造菜单项（label 为 null 抛 IAE） | String label, ActionListener action | — |
| Item | 构造菜单项并可指定可用态（W11：false = 禁用项——灰显、↑↓ 跳过、不触发） | String label, ActionListener action, boolean enabled | — |
| showDropdown | 手动展开（已展开则不操作；W11：空菜单抛 IAE；展开即首项高亮（跳过禁用项）且菜单面板获焦——↑↓/Enter/Esc 键盘导航） | 无 | void |
| hideDropdown | 手动收起（带动画；已收起则无操作；键盘高亮复位） | 无 | void |
| toggle | 切换展开 / 收起 | 无 | void |
| isOpen | 是否处于展开状态 | 无 | boolean |
| setInvokerText / getInvokerText | 触发按钮文字（null 抛 IAE） | String s | void / String |
| setEnabled | 启用 / 禁用（级联内部触发按钮） | boolean en | void |
| getItemCount | 菜单项数（W11；运行时结构口径） | 无 | int |
| setItems | 整体替换菜单项（W11：非 null、非空、不含 null 元素——同构造器口径；键盘高亮复位；正展开时弹层原锚点重装配） | Item... newItems | void |
| addItem | 追加一个菜单项（W11：末位；null 抛 IAE） | Item item | void |
| removeItem | 移除第 index 项（W11：越界抛 IndexOutOfBoundsException；摘空且正展开直接收起） | int index | void |
| setItemEnabled | 运行时启停第 index 项（W11：等值替换——位次与 label/action 原样，仅换 enabled；禁用项灰显、↑↓ 跳过、点击不触发、Enter 不触发但仍收起；越界抛 IndexOutOfBoundsException） | int index, boolean enabled | void |

弹层宽度跟随内容：菜单项首选宽超过触发器宽度时按内容加宽，长菜单项文字不截断。

自检：java -ea -cp out org.swelement.ui.AstDropdown
