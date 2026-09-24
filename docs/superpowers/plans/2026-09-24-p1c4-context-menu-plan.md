# P1-C④ AstContextMenu 右键菜单实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 新组件 `AstContextMenu`（自绘右键菜单：项/分隔线/禁用/危险，AnimatedPopup 承载，键盘可达）+ `AstTable.setContextMenu` 集成与漏斗带右键归属落裁。

**Architecture:** 自绘菜单组件（`AstDisplayComponent` 系）装入 `AnimatedPopup`（`show(invoker, x, y)` 翻转/贴边/阴影免费）；菜单条目数据内聚（label/action/enabled/danger + 分隔线标记）；表格集成走 popup-trigger 监听 + 命中行选中同步。零第三方依赖。

**Tech Stack:** Java 8 Swing；复用 AnimatedPopup/AstIcon 色板/ElementTheme token。

**Spec:** `docs/superpowers/specs/2026-09-24-context-menu-design.md`（§2-5；本计划的裁权来源）

## Global Constraints

- 新文件仅 1 个：`src/org/swelement/ui/AstContextMenu.java`；改动限于它 + `AstTable.java` + `AstTableCore.java`（漏斗左键守卫）+ `build.bat`/`run-checks.bat`（挂项 /125→/126）+ `CHANGELOG.md`。
- 全状态文字对比度 ≥4.5:1（含禁用项）——selfCheck 双主题断言；危险项用 `getDangerText()`。
- 动画/弹层走 AnimatedPopup 既有机制；禁止私建 Timer。
- 键盘可达：↑↓/Enter/Esc（设计理念 ⑤）。
- 行号锚为 2026-09-24 快照（main@1427b44），执行以内容锚为准；AnimatedPopup/AstPopover 的 show/close/焦点 API 现场对齐（Ruling-1），但 **§4 断言清单不可弱化**。
- 每任务一提交；快速循环 `-encoding UTF-8` + JDK8 绝对路径；门禁 `build.bat`；T3 收尾 `run-checks.bat`。

## File Structure

- Create: `src/org/swelement/ui/AstContextMenu.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 + 重编号 /125→/126）
- Modify: `src/org/swelement/ui/AstContextMenu.java`（T2 集成所需的 setContextMenu 支撑，如有）
- Modify: `src/org/swelement/ui/AstTable.java`（T2：setContextMenu + selfCheck）
- Modify: `src/org/swelement/ui/AstTableCore.java`（T2：漏斗命中左键守卫）
- Modify: `CHANGELOG.md`（T3）

---

### Task 1: AstContextMenu 组件 + 脚本挂项（125→126）

**Files:**
- Create: `src/org/swelement/ui/AstContextMenu.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T2/T3 消费）:
  - `public AstContextMenu()`；链式 `addItem(String, Runnable)` / `addItem(String, Runnable, boolean enabled)` / `addItemDanger(String, Runnable)` / `addDivider()`（均返回 this）
  - `public void show(Component invoker, int x, int y)`（空菜单 IAE；重复 show 幂等先收旧）
  - `public void close()`；`public int getItemCount()`；`public boolean isShowing()`
- Consumes: `AnimatedPopup`（show/visible/dismiss API 现场读，AstPopover 用法为样板）。

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.ui.AstContextMenu` → `ClassNotFoundException`。

- [ ] **Step 2: 实现组件 + selfCheck（GREEN；完整契约如下，视觉常量现场对齐 token）**

组件要点（selfCheck 即规格，逐条断言）：
1. 数据：条目 = {label, action, enabled, danger}；divider 独立标记。
2. 绘制：宽 = max(label 宽) + 2×CELL_PAD（现场对齐 CELL_PAD_X 口径）；常规项 body 字号 textRegular、hover/激活 primary 8% 底 + textMain、危险项 `getDangerText()`、禁用项禁用口径灰字（对比度断言背书）；分隔线 borderBase 全宽 1px；弹层底/圆角/阴影由 AnimatedPopup 承载。
3. 交互：鼠标 hover 置激活；点击项：enabled 才触发 action 且关闭；禁用项点击无效果。
4. 键盘：show 后首项激活；↑↓ 循环；Enter 触发激活项（enabled）并关闭；Esc 关闭。
5. show：空菜单 IAE（"menu must have at least one item"）；重复 show 先 `close()`（幂等）；isShowing 反映弹层状态。
6. selfCheck 像素断言：常规/危险/禁用/分隔线各自墨迹与色判定；**三态文字 + hover 底对比度 light/dark 双主题 ≥4.5**（ElementTheme.assertContrast）。
7. selfCheck 交互断言：键盘 ↓→Enter 计数；禁用项 Enter/点击不触发；二次 show 幂等；空菜单 IAE；Esc 关闭。

（键盘合成事件若被焦点管理器吞掉——沿用 P1-C③ 的绑定存在 + Action 直驱口径，报告说明。）

- [ ] **Step 3: 脚本挂项 + 重编号 /125→/126**

build.bat：AsyncTasks/TableExportUtil 块区之后插 AstContextMenu 三行式块。run-checks.bat：插检查项后跑 python 重编号（`/125]`→`/126]`、`b'[%d/126]'`），Expected `renumbered: 126`。

- [ ] **Step 4: 门禁 + 提交**

`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 126 CHECKS PASSED`

```bash
git add src/org/swelement/ui/AstContextMenu.java build.bat run-checks.bat
git commit -m "feat(menu): AstContextMenu 右键菜单——项/分隔线/禁用/危险，AnimatedPopup 承载键盘可达（P1-C④）"
```

---

### Task 2: AstTable 集成 + 漏斗带右键归属

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Consumes: T1 的 AstContextMenu 全契约。
- Produces:
  - `public void setContextMenu(AstContextMenu menu)`（null 撤销）
  - 漏斗带左键守卫（右键不开面板）

- [ ] **Step 1: AstTableCore 漏斗命中分流加左键守卫（漏斗带右键归属落裁）**

漏斗命中分支（`localX >= hr.width - 40 && localX <= hr.width - 12` 处）前置：

```java
                if (!SwingUtilities.isLeftMouseButton(e)) return; // 漏斗带右键让位（P1-C④ 落裁）：面板=左键语义
```

表头标题区右键维持既有排序行为不变（既有现状，文档声明）。

- [ ] **Step 2: AstTable.setContextMenu（setColumnRenderer 等 API 区附近）**

```java
    /**
     * 挂载表体右键菜单（P1-C④）：popup trigger → 命中行同步选中（标准表格 UX）→ 菜单在光标处弹出；
     * null 撤销挂载。命中按几何行列（合并区被覆盖格命中为其自身格，P1-C② 注记沿用）；
     * 表头行为不变（右键维持既有排序语义，漏斗带右键不开面板——见 P1-C③ 勘误落裁）。
     */
    public void setContextMenu(AstContextMenu menu) { /* 现场：内表 popup-trigger 监听安装/移除 + 行选中同步 + menu.show(table, x, y) */ }
```

行为契约（selfCheck 断言）：BUTTON3 在数据行上 → 该行成为选中行（`getSelectedRow`）+ 菜单 isShowing；BUTTON3 在展开详情行上 → 不改选中（详情行不可选，现场守卫）；再次挂载替换旧菜单；null 撤销后右键无菜单。

- [ ] **Step 3: selfCheck + 门禁 + 提交**

AstTable selfCheck 追加上述集成断言；快速循环两文件同编；`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → FAILED=0。

```bash
git add src/org/swelement/ui/AstContextMenu.java src/org/swelement/ui/AstTable.java src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): setContextMenu 表体右键集成与漏斗带右键让位落裁（P1-C④）"
```

---

### Task 3: 文档 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/astcontextmenu.md`（新公开组件补组件页——片段须过 DocSnippetCheck，风格照 docs/components/ 现有页）
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**：API 表（链式构建/show/close）+ 可编译示例（构建→表体挂载→action 读选中行）；V1 限制（无子菜单/图标/加速键/滚屏）。

- [ ] **Step 2: CHANGELOG**（[未发布]，照抄前两条目风格）：

```markdown
- AstContextMenu 右键菜单（P1-C④）：自绘 Element 风格菜单（项/分隔线/禁用/危险项），AnimatedPopup 承载（翻转/贴边/键盘 ↑↓·Enter·Esc 可达）；AstTable.setContextMenu 表体右键集成（命中行选中同步），漏斗带右键让位落裁（面板=左键语义）。自检 125→126 项。
```

- [ ] **Step 3: 全量门禁**：`cmd //c run-checks.bat` → FAILED=0。

- [ ] **Step 4: 提交**

```bash
git add docs/components/astcontextmenu.md CHANGELOG.md
git commit -m "docs(menu): AstContextMenu 组件页与 CHANGELOG 条目（P1-C④）"
```

## 验收标准（整计划）

1. 组件 API 与 spec §2 逐字一致；空菜单 IAE、show 幂等、禁用/危险/分隔线/键盘全部有断言。
2. 对比度：三态文字 + hover 底双主题 ≥4.5。
3. 表格集成三断言（行选中同步/详情行不改选中/漏斗右键让位）；既有表头交互零回归。
4. 脚本 125→126 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
5. 每任务一提交，触及文件限定。
