# ContextMenu 右键菜单

Element 风格的右键菜单（P1-C④）：自绘条目 / 分隔线 / 禁用项 / 危险项，弹层由库内 AnimatedPopup 承载（阴影、贴边、宿主移动/滚动联动关闭免费），供批次表等业务面挂右键操作。

## 基本用法

链式构建菜单，在宿主组件的 popup trigger 处调用 `show`：

```java
import org.swelement.ui.AstContextMenu;
import javax.swing.JPanel;

JPanel host = new JPanel();

AstContextMenu menu = new AstContextMenu();
menu.addItem("复制", () -> System.out.println("复制"))
    .addItem("粘贴", () -> System.out.println("粘贴"), false)  // 禁用项：可见、灰、不可触发
    .addDivider()                                              // 分隔线：borderBase 1px 全宽
    .addItemDanger("删除", () -> System.out.println("删除"));   // 危险项：dangerText 色

// 在宿主 (x,y) 处弹出（坐标相对宿主；通常挂在 mousePressed/MouseReleased 的 isPopupTrigger 分支）
// host.addMouseListener(e -> { if (e.isPopupTrigger()) menu.show(host, e.getX(), e.getY()); });
menu.show(host, 20, 20);
```

- 重复 `show` 先收旧弹层（幂等）；空菜单 `show` 抛 `IllegalArgumentException`（"menu must have at least one item"，分隔线不计入条目数）。
- `close()` 立即关闭（菜单语义，无淡出）；`isShowing()` 反映弹层状态；点击弹层外部自动关闭（AnimatedPopup 内建）。

## 键盘可达

| 按键 | 行为 |
|------|------|
| ↑ / ↓ | 循环移动激活项（跳过分隔线；激活可落在禁用项上，但 Enter 不触发） |
| Enter | 触发激活项（仅 enabled）并关闭 |
| Esc | 关闭菜单 |

弹出即首项激活；菜单面板取得焦点后按键生效。

## 表格集成

`AstTable.setContextMenu` 挂载表体右键菜单：popup trigger → 命中行同步选中（标准表格 UX）→ 菜单在光标处弹出；action 里读 `getSelectedRow()` / `getValueAt` 即所见即所得。传 `null` 撤销挂载。

```java
import org.swelement.ui.AstContextMenu;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTable table = new AstTable(new AstTableColumn[]{
    new AstTableColumn("批次", 120),
    new AstTableColumn("状态", 80) });
table.addRow("B-2026-001", "运行中");
table.addRow("B-2026-002", "已暂停");

AstContextMenu batchMenu = new AstContextMenu();
batchMenu.addItem("暂停批次", () -> {
    int row = table.getSelectedRow();            // 右键命中行已同步选中
    if (row >= 0) System.out.println("暂停 " + table.getValueAt(row, 0));
}).addItem("恢复批次", () -> { }, false)
  .addDivider()
  .addItemDanger("报废", () -> { });

table.setContextMenu(batchMenu);   // 挂载；table.setContextMenu(null) 撤销
```

行为边界：

- 命中按几何行列；右键展开详情行不改选中（详情行不可选）。
- 表头行为不变：右键维持既有排序语义；漏斗带右键不开面板（面板 = 左键语义，P1-C③ 勘误落裁）。

## 视觉规格

| 元素 | 规格 |
|------|------|
| 条目行高 | 32px（default 档控件高） |
| 文本 | body 字号（fontBase 16px）；常规 textRegular、hover/激活 textMain |
| hover/激活底 | primary 8% 淡染 |
| 分隔线 | borderBase 1px 全宽 |
| 危险项 | `getDangerText()`（AA 派生红字） |
| 禁用项 | 静音灰（AA 派生，≥4.5:1） |

全部文字状态（常规 / hover / 危险 / 禁用）对弹层底与 hover 底均满足 WCAG AA（≥4.5:1），light/dark 双主题由 selfCheck 断言背书。

## 运行时条目变更（W10）

`removeItem` / `clear` / `setItemEnabled` 运行时变更条目序列。菜单面板与弹层是常驻装配
（每次 paint/getPreferredSize 直读条目序列），摘除即自动反映；正显示时经 relayout 按原锚点
重装配（重算首选尺寸 + 重新定位，不重播入场动画）；摘除后为空且正显示时直接关闭
（空菜单 show 本就 IAE，同口径）。程序性结构变更：激活行复位为无，不发任何事件（菜单无事件面）。

```java
import org.swelement.ui.AstContextMenu;

AstContextMenu menu = new AstContextMenu();
menu.addItem("复制", () -> { })
    .addItem("导出", () -> { }, false)   // 禁用项：可见、灰、不可触发
    .addDivider()
    .addItemDanger("报废", () -> { });
int n = menu.getItemCount();             // → 3（分隔线不计入条目序）
menu.setItemEnabled(1, true);            // 启停「导出」：等值替换（位次与其余字段原样，仅换 enabled）
menu.removeItem(2);                      // 摘「报废」（条目序 2；n → 2）
menu.clear();                            // 清空全部条目与分隔线（键盘绑定保留；正显示则关闭）
menu.addItem("复制", () -> { });         // clear 后再 addItem 即可照常 show（空菜单 show 仍抛 IAE）
```

## ContextMenu 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addItem | 追加常规条目 | String label, Runnable action | this（链式） |
| addItem | 追加条目并可指定可用态 | String label, Runnable action, boolean enabled | this（链式） |
| addItemDanger | 追加危险项（dangerText 色） | String label, Runnable action | this（链式） |
| addDivider | 追加分隔线 | — | this（链式） |
| removeItem | 移除第 index 个条目（W10：条目序不含分隔线；正显示时弹层原锚点重装配；越界抛 IndexOutOfBoundsException） | int index | void |
| clear | 清空全部条目与分隔线（W10：键盘绑定保留；正显示则关闭） | — | void |
| setItemEnabled | 运行时启停条目（W10：等值替换，仅换 enabled——与构造期 addItem(label, action, false) 同语义；越界抛 IndexOutOfBoundsException） | int index, boolean enabled | void |
| getItemCount | 条目数（不含分隔线） | — | int |
| show | 在宿主 (x,y) 处弹出；空菜单抛 IAE | Component invoker, int x, int y | void |
| close | 立即关闭（未显示时幂等） | — | void |
| isShowing | 是否正在显示 | — | boolean |

## V1 限制

不做（V2 再议）：子菜单、图标列、加速键显示、多级菜单、超长列表滚屏（>9 项）。
