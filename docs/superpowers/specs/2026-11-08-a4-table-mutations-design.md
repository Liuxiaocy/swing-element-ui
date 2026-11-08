# A4 表格增删改设计

- **日期**：2026-11-08
- **状态**：待审阅
- **来源**：《组件功能 API 完备性全局检查报告》批次 A 第四个子项目（A3/A1/A2 已落地）
- **分支**：`feat/a4-table-mutations`（自 main@f8aa58e）
- **遵循**：`docs/superpowers/specs/component-design-guidelines.md`

## 1. 目标

AstTable 补齐程序化增删改：`setValueAt`（写格，走编辑覆盖层与用户编辑同路）、`removeRows`（手术式删行——存活行的未提交编辑与撤销历史保留，仅键平移）、`setEditable`（只读开关公开化）；修复撤销栈在整体换数据后的残留 bug（clearUndoHistory 死代码接线）；CrudPage 内存删行改真删作端到端验证。

## 2. 现状与问题（已核实）

| 事实 | 位置 | 含义 |
|---|---|---|
| 模型 `raw: List<Object[]>` append-only（javadoc 明示） | AstTableModel:117/:174 | 无 removeRow；删行只能全量 setRows 重建（清覆盖层/脏行、页码回 1、O(n)） |
| 树形平行数组 `parentRaw` + `childRows` 登记 | :177-180/:295 | 删行须级联+索引平移 |
| 视图三段重建：筛选→排序→切片（分页） | :43-44/:1051 | `view`（页切片）/`fullView`（全量序） |
| 编辑覆盖层与撤销栈在**内核**，键空间 `(raw << 16) \| leafCol` | AstTableCore:242-265 | **删行 = 该行之后所有行键全变**——覆盖层/脏行集合/撤销单元三处都要手术 |
| 单格编辑提交入口（recordUndo :1890）/ 粘贴事务（:2073） | 同上 | setValueAt 可复用同链 |
| `clearUndoHistory()` 已在 setRows/clearRows 接线（eeee43e 起）；**discardDirtyRows 未接**（旧 javadoc 明写「不清」） | :1043-1045/AstTable:581/:593 | [2026-11-08 更正] 初判「死代码」系调查 grep 不全（漏 AstTable 侧）；实际缺口仅 discardDirtyRows——A4 按同一口径补接（undo 写回=复活已丢弃编辑） |
| `setEditingEnabled`（内核）包私有 | :888 | 门面未暴露 |
| 坐标系统混用：getValueAt 用视图行；findRow/scrollToRow 用 raw 行 | AstTable:821/:1000/:1309 | 增删改必须用 **raw 行**（排序/过滤下视图行号漂移） |
| 选中集合按视图行号存 | AstTableModel:213 | 结构性变更后视图行号失效 |
| CrudPage.removeMemoryRows 全量 setData 重建 | AstCrudPage:749+ | 页码回 1、绕开模型；消费端验证候选 |

## 3. 范围

**做**：
- 门面 `setValueAt(int rawRow, int leafCol, Object value)`（§4.1）
- 门面 `removeRows(int... rawRows)` / `removeRow(int rawRow)`（§4.2 手术式）
- 门面 `setEditable(boolean)` / `isEditable()`（§4.3）
- 撤销栈接线修复（setRows/clearRows 及 :648 语境核实后接线，§4.3③）
- CrudPage.removeMemoryRows 改真删（§4.3②）
- 文档 + CHANGELOG；全量门禁

**不做**：
- `insertRow`（对称平移另一方向——后续批次）
- 程序化展开族（setRowExpanded/expandAll/collapseAll，审计 P1——后续）
- 勾选列、setColumnEditor、getSortLeaf 读口（审计 P2）
- 演示页与 i18n
- 版本号（批次 A 发布统一 1.12.0）

## 4. API 设计

### 4.1 setValueAt（写格——覆盖层路径）

```java
/**
 * 程序化更新单元格（走编辑覆盖层——与用户编辑同一提交链：旧值捕获→覆盖层应用→
 * 撤销单元→脏行标记→重绘）。可撤销；同值 no-op。
 * @param rawRow 数据原始行号（排序/过滤稳定；由 findRow 取得）
 * @param leafCol 叶子列索引
 * @param value 新值；null = 清除该格编辑（回到模型原值）
 */
public void setValueAt(int rawRow, int leafCol, Object value)
```

**语义裁定**：
- 走覆盖层而非直写 raw——库的分层是「模型存原值+覆盖层存编辑+业务侧自行持久化」（合计按模型原值的既有口径）；程序写格若直写 raw 绕开分层且破坏 append-only；
- 复用内核 :1890 单格提交路径（一行代码复用全链：旧实效值捕获/recordUndo/脏标记/重绘）；
- **可撤销**：程序回写也是编辑事件（比「程序写不可撤销」的特例简单自洽）；
- 同值 no-op（recordUndo 既有空单元语义）；null=清编辑回原值（与 undo「回到原值即摘除」同语义）；
- rawRow/leafCol 越界抛 IOOBE（getValueAt 家族口径）。

### 4.2 removeRows（手术式删行）

```java
/** 删除数据行（raw 行号；树模式下级联删除登记的子孙行）。空数组 no-op；null IAE。 */
public void removeRows(int... rawRows)
/** 单行便捷。 */
public void removeRow(int rawRow)
```

**执行序**（原子性：任一入参越界则整体不动——先全量校验后手术）：

| 步 | 动作 |
|---|---|
| 1 | 入参规整：null→IAE；去重；越界→IOOBE（全量校验后才动第一刀） |
| 2 | 树级联：待删行在 childRows 登记的子孙递归并入删除集 |
| 3 | **内核先清**（键仍是旧键）：覆盖层删行条目摘除+**存活行键平移**（被删索引后 raw 减偏移）；脏行集合同款；**撤销/重做栈含被删键的单元整组丢弃、其余键平移**（粒度完整性优先——一次粘贴跨删行+存活行则整组丢） |
| 4 | 模型拼接：raw 移除；parentRaw 平移+摘除；childRows 重建；**凡 raw 键控结构一个不漏**（展开状态集等——实现时以 grep `<<16` 与 parentRaw 使用点出清单） |
| 5 | 视图重建（筛选→排序→切片既有序） |
| 6 | 选中**清空**（宁清勿错——不做选中平移） |
| 7 | 通知刷新（对齐 addRow 既有通知路径）+ 内核 refresh |

**要点**：手术式而非清场式——**存活行的未提交编辑与可撤销历史全部保留**（仅键平移），这是对审计「删行只能全量重建清撤销栈」的增量价值；删除只减不增，键空间单调收缩无碰撞；删后再删同号=删新行（无 tombstone）。

### 4.3 setEditable + 消费端 + 撤销栈接线

```java
/** 只读开关：false 禁双击/F2 单元格编辑与粘贴（显示不变，仍可选中/滚动）。 */
public void setEditable(boolean editable)
public boolean isEditable()
```

① 转发内核 `setEditingEnabled`（:888 同包直调）；编辑会话进行中置 false→停止当前编辑（核实内核既有行为，缺则补）。

② **CrudPage.removeMemoryRows 改真删**：`removeRows(rawRows)` 替代全量 setData——当前页重切（**不回跳第 1 页**）、选中按 §4.2 清空；自检若有「删后回第 1 页」断言按新行为改写；`setDeleteConfirm` 回调参数口径核实（javadoc 现写「数据视图行号」形参名 rawRows——统一 raw 口径，文档有误则修）。

③ **撤销栈接线（[2026-11-08 更正] 范围收窄）**：setRows/clearRows 自 eeee43e 已接线（初判「死代码」系调查 grep 不全）；实际缺口为 `discardDirtyRows`（:651）——旧 javadoc 明写「不清」，按同一口径补接（残留单元会经 undo 把已丢弃的编辑写回）。断言钉：「discardDirtyRows 后 canUndo()==false」。

## 5. 行为变化（三处，CHANGELOG 声明）

1. discardDirtyRows 后撤销/重做历史清空（原保留——undo 会复活已丢弃的编辑）；
2. CrudPage 内存删行不再回跳第 1 页（当前页重切）；
3. removeRows 后选中清空（结构性变更后视图行号失效，宁清勿错）。

## 6. 颜色方案与对比度

零新增视觉状态（删行/写格/只读开关均不引入新绘制状态；只读=既有显示）。selfCheck 无新增对比度断言义务。

## 7. 动画

零新增（内核 refresh 走既有重绘路径）。

## 8. 自检方案（TDD：先写会失败的断言）

**setValueAt 六断言**：实效值变化+列值监听触发；同值 no-op（canUndo 不变）；undo 恢复/redo 重放；null 清编辑回原值；行/列越界 IOOBE；排序后 raw 坐标稳定（排序→setValueAt(raw=2)→断言改的是原数据行）。

**removeRows 组合自愈矩阵**：基本删（行数/视图重切/汇总按模型原值重算）；删中间行后**逐格比对存活行实效值不串行**；含被删键的撤销单元丢弃+存活单元保留且 undo 写回正确行；脏行平移后 commitDirtyRows 行号正确；树级联（删父子孙同删、childRows/parentRaw 无悬挂）；展开态平移；分页当前页重切；选中清空；越界原子性（合法+越界混合→整体不动）；空数组 no-op/null IAE。

**setEditable 四断言**：false 后双击/F2/粘贴全禁；滚动/选中不受影响；true 恢复；isEditable 读回。

**接线修复钉**：setRows 同量换数据→canUndo()==false；clearRows 同。

**消费端**：CrudPage 删行闭环真删+页不回 1。

**回归**：AstTable 既有大自检（编辑/粘贴/撤销/树/分页/汇总）+ AstCrudPage 全绿；全量 run-checks ALL PASSED。

## 9. 文档

| 文件 | 改动 |
|---|---|
| docs/components/table.md | 方法表 + 「程序化增删改」节（setValueAt/removeRows 手术语义/setEditable；行为变化声明） |
| docs/api/table.md | 同步条目 |
| AstTableModel 类 javadoc（:174 append-only 声明） | 改写（removeRows 手术路径 + 平移不变式） |
| CHANGELOG.md | [未发布] 新条目（含 §5 三处行为变化与 undo-after-setRows bug 修复声明） |

## 10. 演示页

无改动。

## 11. 兼容性

全部新增公开 API；模型内核结构调整不涉既有签名。三处行为变化均属修复/改进方向（§5）。下游依赖「删行回第 1 页」或「换数据后可撤销」的代码不存在（grep 验证于任务内）。

## 12. 验收标准

- setValueAt：写格生效、可撤销、排序下 raw 稳定、null 清编辑；
- removeRows：手术语义成立（存活行编辑/历史保留不串行）、树级联、分页重切、越界原子；
- setEditable 生效；setRows/clearRows 后 canUndo()==false（bug 钉死）；
- CrudPage 删行真删且页不回 1；
- 第 8 节全部断言、全量门禁与文档门禁通过。
