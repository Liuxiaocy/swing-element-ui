# AstContextMenu 右键菜单设计（P1-C④）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-C④（风格化右键菜单：项/分隔线/disabled/danger）；
P1-C③ 勘误遗留裁定：漏斗命中带 [w−40, w−12] 占用表头 mousePressed 且不区分按键——本轮落裁。
范围声明：P1-C 收官项。

## 1. 目标

Element 风格的右键菜单组件（自绘，走库内 AnimatedPopup 弹层基建——与 AstPopover/AstMenu 子菜单同架构），供批次表等业务面挂右键操作（暂停/恢复/跳站/报废）。

## 2. 组件 API（`org.swelement.ui.AstContextMenu`）

```java
AstContextMenu menu = new AstContextMenu();
menu.addItem("暂停批次", action);              // 常规项
menu.addItem("恢复批次", action, false);       // 禁用项（可见、灰、不可触发）
menu.addDivider();                             // 分隔线
menu.addItemDanger("报废", action);            // 危险项（dangerText 色）
menu.show(invoker, x, y);                      // 在宿主 (x,y) 弹出（AnimatedPopup：翻转/贴边/阴影免费）
menu.close();
int n = menu.getItemCount();
```

- 链式（返回 this）；重复 `show` 先收旧（幂等）；空菜单 show 抛 IAE。
- 键盘（设计理念 ⑤）：弹出即首项激活；↑↓ 循环移动激活项；Enter 触发激活项并关闭；Esc 关闭并归还焦点（AnimatedPopup 既有 Esc 机制现场核对）。
- 视觉：行高 32（default 档控件高）；文本 body 字号；hover/激活 = primary 8% 底（库内 hover 库存色现场对齐）；分隔线 = borderBase 1px；危险项文本 = `getDangerText()`（AA 派生红字）。
- 禁用项：`getTextPlaceholder()` 系（遵守 §1.4 禁"灰字浅底"——最终以 selfCheck 对比度断言为准，全部状态 ≥4.5:1）。
- 不做（YAGNI）：子菜单、图标列、加速键显示、多级、滚屏超长列表（>9 项的滚动交给 V2，AstDropdown 先例现场参考）。

## 3. AstTable 集成 + 漏斗带右键归属落裁（P1-C③ 遗留）

- `AstTable.setContextMenu(AstContextMenu menu)`：表体右键（popup trigger）→ 命中行同步选中（标准表格 UX，getSelectedRow 即当前行）→ `menu.show(table, x, y)`；null 撤销挂载。**表体右键不再触发排序类行为（表体本无）**；表头右键维持既有（排序不分按键的现状不改，文档声明）。
- **漏斗带右键归属落裁（spec 2026-09-24-table-filter-ui §3 遗留）**：漏斗带内**右键不开面板**（面板=左键语义）；该右键让位给表头后续挂载的菜单/系统行为。实现 = 漏斗命中分流加 `SwingUtilities.isLeftMouseButton(e)` 守卫。表头左键漏斗行为不变。
- 命中按几何列（P1-C② 注记沿用）：业务在 action 里读 `getSelectedRow()/getValueAt` 即所见即所得（编辑覆盖层优先）。

## 4. 自检方案

- 渲染像素：常规/危险/禁用三项 + 分隔线的墨迹与色断言；无障碍（三态文字 vs 弹层底 ≥4.5，light/dark 双主题）。
- 键盘：弹出→↓→Enter 触发对应 action（计数断言）；Esc 关闭。
- 交互：show 幂等（二次 show 先收旧）；空菜单 IAE；禁用项点击/Enter 不触发。
- 表格集成：表体 BUTTON3 → 行选中同步 + 菜单显示；漏斗带右键不开面板（对照：左键开）；表头左键漏斗行为不变。

## 5. 构建集成

新文件 `src/org/swelement/ui/AstContextMenu.java` → build.bat 自检块 + run-checks.bat 检查项各加一行，标签 /125→/126（字节安全 python 命令沿用）。
