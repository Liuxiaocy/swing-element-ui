# A4 表格增删改 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** AstTable 门面补 `setValueAt`（覆盖层同路写格）/`removeRows·removeRow`（手术式删行：存活行编辑与撤销历史保留、键平移）/`setEditable·isEditable`；修复撤销栈死代码接线（setRows 后错格回写 bug）；CrudPage 内存删行改真删验证。

**Architecture:** T1 地基先行（撤销栈三处接线 + setEditable）；T2 setValueAt 经新内核入口 `applyProgrammaticEdit`（绕开 commitEdit 的 null 幻影守卫，复用 recordUndo/脏标记/重绘）；T3 手术复用并推广拖拽排序已有的 `remapKernelRawState`/`remapUndoStack`/`rawMoveMap` 机器（删除=map 哨兵+丢弃语义，补格/行背景两层）；T4 消费端+文档+全量门禁。

**Tech Stack:** Java 8、Swing、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-08-a4-table-mutations-design.md`（执行者两份都要读）

## Global Constraints

- Java 8 语法；新增公开 API + 三处行为变化（spec §5 钦定修复方向）。
- **手术完整性口径（T3 生命线）**：动手前 grep 两包出「raw 键控结构」全清单——`AstTableCore` 的 `<< 16` 使用点与 `Map<Long`/`Map<Integer`/`Set<Integer>` 字段（已知：editOverlay:242 / dirtyRawRows:1051 / undoStack·redoStack:263 / cellBgOverlay:1906 / rowBgOverlay:1908）；`AstTableModel` 的 parentRaw:177 / childRows / expanded:169 / selectedViewRows:213 / summaryCache 的 dataVersion 失效。清单写进报告，逐项对号。
- 模型无变更通知（读源结论 :95）——门面变更后 `core.refresh()` 是既定通知路径（addRow :529-530 同款）。
- selfCheck 新等待 `AwaitUtil.edtAwait`；RED 可为编译错或行为断言失败。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: 地基——撤销栈接线 + setEditable

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`AstTableCore.java`

**Interfaces:**
- Consumes: `core.clearUndoHistory()`（:1043-1045，包私有、现死代码）；内核 `setEditingEnabled(boolean)`（:888）；门面 `canUndo()`（既有）
- Produces: `public void setEditable(boolean)` / `public boolean isEditable()`；setRows/clearRows/discardDirtyRows 三路径撤销历史清空（T2/T3 断言依赖）

- [ ] **Step 1: 写失败断言（RED）**

AstTable.selfCheck 追加（锚点：既有撤销用例区）：

```java
        // ---- A4：整体换数据后撤销历史必须清空（错格回写 bug 钉）----
        AstTable tu = new AstTable(new AstTableColumn("列A"), new AstTableColumn("列B"));
        tu.addRows(new java.util.ArrayList<Object[]>(java.util.Arrays.asList(
                new Object[]{"a1", 1}, new Object[]{"a2", 2})));
        // 造一段历史：写格（T2 前用内核既有路径——直接编辑覆盖层不可行，此处用门面 undo 空栈现状先钉后半）
        tu.setRows(new java.util.ArrayList<Object[]>(java.util.Arrays.asList(
                new Object[]{"b1", 10}, new Object[]{"b2", 20})));   // 同量替换
        assert !tu.canUndo() : "setRows 同量换数据后撤销栈应清空（错格回写 bug）";
        tu.clearRows();
        assert !tu.canUndo() : "clearRows 后撤销栈应清空";
```

（造历史一步在 T2 落地前没有门面写格入口——本任务先钉 setRows/clearRows 两钉；「丢弃编辑清历史」钉放 T2 后补一条 discardDirtyRows 用例。）

setEditable 四断言（复用文件既有编辑器探针范式——双击/F2 合成、粘贴路径既有用例可参照）：

```java
        // ---- A4：setEditable ----
        AstTable te = new AstTable(new AstTableColumn("列A"));
        te.addRows(new java.util.ArrayList<Object[]>(java.util.Collections.singletonList(new Object[]{"x"})));
        assert te.isEditable() : "默认可编辑";
        te.setEditable(false);
        assert !te.isEditable();
        // 双击/粘贴禁（用文件既有合成编辑路径断言编辑器未开启）；选中/滚动不受影响（选中一行断言成立）
        te.setEditable(true);
        // 恢复后可编辑（既有编辑用例路径复跑一次）
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstTable
```
Expected: `canUndo` 断言失败（历史残留）或 setEditable 编译错——皆可作 RED。

- [ ] **Step 3: 实现**

(a) 撤销栈接线：AstTable `setRows`（:580）/`clearRows`（:592）/`discardDirtyRows`（:648）三处，在 `core.clearEditOverlay()` 旁加 `core.clearUndoHistory();`。**discardDirtyRows 语义裁定（controller）**：撤销单元与覆盖层同生共死（编辑器停表即提交+入栈，无中间态）——丢弃编辑后残留单元会经 undo 写回已丢弃的编辑，同清。core 的 `clearUndoHistory` javadoc 补一行「与 clearEditOverlay 同点接线（setRows/clearRows/discardDirtyRows）」。

(b) setEditable/isEditable：门面转发 `core.setEditingEnabled`；内核核实现状——编辑会话进行中置 false 是否停止当前编辑（CellEditor stopCellEditing），缺则在 setEditingEnabled 补（停止但**不提交**：cancelCellEditing）。默认值现状保持。

- [ ] **Step 4: 编译 + 运行（GREEN）+ 回归**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstTable && java8 -ea -cp out org.swelement.composite.AstCrudPage
```
关注既有撤销/重做/粘贴用例不回归（它们的历史在编辑后仍在——只有三路径清）。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstTable.java src/org/swelement/ui/AstTableCore.java
git commit -m "fix(ui): AstTable 撤销栈死代码接线——setRows/clearRows/discardDirtyRows 三路径清历史（同量换数据后 undo 错格回写 bug 根治）；setEditable/isEditable 门面公开化（编辑中取消不提交）"
```

---

### Task 2: setValueAt（覆盖层同路写格）

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`AstTableCore.java`

**Interfaces:**
- Consumes: 内核 `commitEdit`（:1880-1900——**null 幻影守卫**：value==null && old!=null 直接 return，程序化 null 语义不可直用）；`recordUndo`/`dirtyRawRows`/`editOverlay`；`cellEditListener` 通知
- Produces: 门面 `setValueAt(int rawRow, int leafCol, Object value)`；内核 `void applyProgrammaticEdit(int raw, int leafCol, Object value)`（T3 不依赖，但撤销单元格式一致）

- [ ] **Step 1: 写失败断言（RED）**

AstTable.selfCheck 追加六断言（spec §8；排序稳定断言用既有 setSort 用例范式）：

```java
        // ---- A4：setValueAt 六断言 ----
        AstTable ts = new AstTable(new AstTableColumn("名"), new AstTableColumn("值"));
        ts.addRows(...两行...);
        final int[] heard = {0};
        ts.addColumnValueListener(1, (r, ov, nv) -> heard[0]++);   // 以文件既有签名口径为准
        ts.setValueAt(0, 1, 99);
        assert Integer.valueOf(99).equals(ts.getValueAt(<raw0 的视图行>, 1)) : "实效值生效";
        assert heard[0] == 1 : "列值监听触发";
        assert ts.canUndo() : "程序写可撤销";
        int cu = 0; // 同值 no-op：canUndo 状态不变
        ts.setValueAt(0, 1, 99);
        // （断言撤销栈深度不变——经 undo 一次回旧值验证）
        ts.undo();
        assert Integer.valueOf(<原值>).equals(ts.getValueAt(..., 1)) : "undo 恢复";
        ts.redo();
        assert Integer.valueOf(99).equals(...) : "redo 重放";
        ts.setValueAt(0, 1, null);   // null=清编辑回原值
        assert <原值>.equals(...) : "null 清编辑回原值";
        // 越界 IOOBE ×2；排序稳定：setSort(0, ASC) 后 setValueAt(raw=1, 1, v) → findRow 还能找到该行该值（原数据行而非视图行）
```

（`addColumnValueListener` 签名/`getColumnLeafCount` 等以文件实际为准展开。）

- [ ] **Step 2: 编译并运行，确认 RED**

Expected: 编译错含 `setValueAt`。

- [ ] **Step 3: 实现**

内核新增（放 commitEdit 旁；与 commitEdit 共享通知/重绘，绕开 null 幻影守卫）：

```java
    /**
     * A4：程序化写格（门面 setValueAt 落点）——与用户编辑同链（覆盖层/脏行/撤销/通知/重绘），
     * 但 null 为显式「清除该格编辑」（与 commitEdit 的 COMBO 幻影守卫区分：程序调用是明确意图）。
     */
    void applyProgrammaticEdit(int raw, int leafCol, Object value) {
        // 界内由门面保证；old = 覆盖层现值或模型原值（raw 直取：bridge/model 按 leafCol——实现以 cellValueAt 的 raw 版口径为准）
        // value == null → editOverlay.remove(key)；行内无残余条目 → dirtyRawRows.remove(raw)
        // 否则 put + dirty add；!Objects.equals(old, effectiveNew) → recordUndo（newEffective = value==null ? 模型原值 : value）
        // cellEditListener 通知 + 重绘（对齐 commitEdit 尾段）
    }
```

门面：

```java
    /** A4：程序化更新单元格（走编辑覆盖层——与用户编辑同一提交链；可撤销；同值 no-op；null=清编辑回原值）。raw 行排序/过滤稳定。 */
    public void setValueAt(int rawRow, int leafCol, Object value) {
        // 界校验：rawRow ∈ [0, model.rawRowCount())、leafCol ∈ [0, 列数) → IOOBE（消息附界）
        core.applyProgrammaticEdit(rawRow, leafCol, value);
    }
```

（模型原值取法：`bridge` 或 model 的 raw 取值口以文件为准——commitEdit 里 old 经 cellValueAt(bridgeRow)，此处需 raw→值的等价通道；若 bridge 有 rawRowOf 反查则复用，否则经 model 直取。）

- [ ] **Step 4: 编译 + 运行（GREEN）+ 补 discardDirtyRows 历史钉**

T1 留的补钉：造编辑历史（setValueAt 一次）→ `discardDirtyRows()` → `canUndo()==false`。

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstTable
```

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstTable.java src/org/swelement/ui/AstTableCore.java
git commit -m "feat(ui): AstTable.setValueAt——程序化写格走覆盖层（与用户编辑同链：可撤销/脏行/通知/重绘）；null=清编辑；排序下 raw 稳定；discardDirtyRows 历史钉补"
```

---

### Task 3: removeRows 手术（复用拖拽排序键平移机器）

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`AstTableCore.java`、`AstTableModel.java`

**Interfaces:**
- Consumes: 拖拽排序既有机器——core `remapKernelRawState(fromRaw,toRaw)`（:1746-1771）/`remapUndoStack`（:1773-1787）；model `rawMoveMap(from,to,n)`（静态）；模型 `expanded`:169/`parentRaw`:177/`childRows`/`selectedViewRows`:213/summaryCache dataVersion 失效 :203-207；门面 addRow 通知范式（model 变更 + core.refresh()）
- Produces: 门面 `removeRows(int...)`/`removeRow(int)`；model `static int[] rawRemoveMap(int[] removedSortedAsc, int n)`（old→new，删除=−1 哨兵）+ 包私有 `removeRowsInternal`；core `remapKernelStateForRemoval(int[] map, int n)`（推广版：新键 raw<0 的条目**摘除**、含被删键的撤销单元**整组丢弃**；并把 cellBgOverlay/rowBgOverlay 纳入平移——拖拽路径未覆盖的两层）

- [ ] **Step 0: 手术清单冻结（先于一切）**

grep 两包出「raw 键控结构」全清单（Global Constraints 口径），连同本计划已列九项对照，写入报告——**实现逐项对号，报告缺项即返工**。

- [ ] **Step 1: 写失败断言（RED）**

AstTable.selfCheck 追加组合自愈矩阵（spec §8 十项）。核心形态：

```java
        // ---- A4：removeRows 组合自愈 ----
        // 布置：5 行平表 + 3 格编辑（setValueAt raw0/2/4 各一列）+ 撤销历史 3 单元 + 树表独立一组
        // ①基本删：removeRows(1,3) → rawRowCount 3、视图重切、getSummary 重算（dataVersion 失效）
        // ②存活行实效值不串行：删前逐格记录 raw0/2/4 的实效值 → 删后（新 raw 0/1/2）逐格比对相等
        // ③撤销栈手术：删 raw1（含其编辑单元）→ 该单元丢弃、raw0/4 单元保留；undo 一次 → 写回的是 raw0 的旧值（非串行）
        // ④脏行平移：commitDirtyRows 提交的行号 = 存活三行（以文件通知口径断言）
        // ⑤树级联：父+两子 → removeRow(父) → 行数-3、childRows/parentRaw 无悬挂（hasChildren 全 false）
        // ⑥展开态平移：raw3 展开 → 删 raw1 → 展开态随行（isRowExpanded 语义以文件为准断言）
        // ⑦分页：pageSize=2 页 2 → 删 1 行 → 当前页重切（页内行数=2、总页数变化）
        // ⑧选中清空：选 2 行 → 删 1 行 → getSelectedRows() 空
        // ⑨越界原子性：removeRows(0, 99) → IOOBE 且行数不变（整体未动）
        // ⑩空数组 no-op；null IAE
```

- [ ] **Step 2: 编译并运行，确认 RED**

Expected: 编译错含 `removeRows`。

- [ ] **Step 3: 实现**

(a) model：`rawRemoveMap`（`rawMoveMap` 姊妹）+ `removeRowsInternal(int[] removedSortedAsc)`——raw 拼接、parentRaw 重建（删条目+索引平移）、childRows 重建、expanded 摘除+平移、**dataVersion++**（summaryCache 失效）、rebuildView；树级联 `collectDescendants(int raw, Set<Integer> out)`（childRows 递归）。

(b) core：`remapKernelStateForRemoval(int[] map, int n)`——照 `remapKernelRawState` 主体推广：editOverlay/dirtyRawRows 新键 raw<0 摘除；`remapUndoStackForRemoval`：单元任一键被删 → 整组丢，否则平移；**cellBgOverlay（Long 键）与 rowBgOverlay（Integer 键）同款平移+摘除**。

(c) 门面编排（原子性在此保证）：

```java
    /** A4：删除数据行（raw 行号；树模式级联删子孙）。空数组 no-op；null IAE；任一越界 IOOBE 且整体不动。 */
    public void removeRows(int... rawRows) {
        if (rawRows == null) throw new IllegalArgumentException("rawRows must not be null");
        // 1 全量校验（界+去重+升序）→ IOOBE 先于一切改动
        // 2 级联：model.collectDescendants 并入集合
        // 3 int[] map = AstTableModel.rawRemoveMap(removedAsc, n)
        // 4 core.remapKernelStateForRemoval(map, n)   ← 旧键空间下手术
        // 5 model.removeRowsInternal(removedAsc)      ← 拼接+重建+dataVersion++
        // 6 选中清空（model 既有清选口；缺则补 clearSelectionInternal）
        // 7 core.refresh()
    }
    public void removeRow(int rawRow) { removeRows(rawRow); }
```

- [ ] **Step 4: 编译 + 运行（GREEN）+ 回归**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstTable
```
关注：既有拖拽排序用例（remap 原路径零改动——推广为新增方法不动旧签名）、树/分页/汇总/粘贴既有用例全绿。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstTable.java src/org/swelement/ui/AstTableCore.java src/org/swelement/ui/AstTableModel.java
git commit -m "feat(ui): AstTable.removeRows/removeRow——手术式删行（级联子孙/覆盖层脏行撤销栈格行背景四层键平移+被删键单元整组丢弃/树登记展开态重建/dataVersion 失效/选中清空/越界原子）；复用并推广拖拽排序 remap 机器"
```

---

### Task 4: CrudPage 真删 + 文档 + 全量门禁收口

**Files:**
- Modify: `src/org/swelement/composite/AstCrudPage.java`、`docs/components/table.md`、`docs/api/table.md`、`src/org/swelement/ui/AstTableModel.java`（:174 javadoc）、`CHANGELOG.md`

**Interfaces:**
- Consumes: T3 的 removeRows；CrudPage.removeMemoryRows 现全量 setData（:749+）；setDeleteConfirm 回调（:733）

- [ ] **Step 1: CrudPage 改真删**

`removeMemoryRows` 内部改 `table.removeRows(rawRows)`（全量 setData 绕路删除）；`setDeleteConfirm` 回调参数 javadoc 口径核实统一为 raw 行号（现写「数据视图行号」形参名 rawRows——有误则修）；CrudPage 自检「删后回第 1 页」类断言按新行为改写（当前页重切）。

- [ ] **Step 2: 文档**

1. table.md 方法表 + 「程序化增删改」节（setValueAt 语义/removeRows 手术语义（存活行编辑与历史保留、级联、原子性）/setEditable；三处行为变化声明）。
2. docs/api/table.md 同步条目。
3. AstTableModel :174「append-only 无 removeRow」javadoc 改写（手术路径 + 平移不变式）。
4. CHANGELOG `[未发布]` 顶部（spec §9.4 内容为骨架，四处变化如实：撤销历史随整体换数据/丢弃编辑清空=bug 修复、CrudPage 删行不回第 1 页、删除清选中）。

- [ ] **Step 3: 验证**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.composite.AstCrudPage && java8 -cp out DocSnippetCheck . && cmd //c run-checks.bat
```
Expected: CrudPage 自检过（新删行为）；DocSnippetCheck exit=0；run-checks 末行 `ALL n CHECKS PASSED`。任何红：修复后重跑全量。

- [ ] **Step 4: Commit**

```bash
git add src/org/swelement/composite/AstCrudPage.java docs/ CHANGELOG.md src/org/swelement/ui/AstTableModel.java
git commit -m "feat(composite,docs): CrudPage 内存删行改真删（页不回1）+A4 文档同步——table.md/api 参考程序化增删改节/模型 javadoc 去 append-only 旧口径/CHANGELOG 四处行为变化；全量门禁收口"
```

---

## Self-Review 记录

1. **Spec 覆盖**：§4.1（T2）§4.2（T3）§4.3①（T1b）②（T4）③（T1a）§5 三处变化（T1/T4 CHANGELOG）§6/§7 零新增 §8（T1/T2/T3 断言+T4 全量）§9（T4）§10 无 §11 §12（T4 收口）——无缺口。
2. **占位符扫描**：T2/T3 断言块的「以文件实际为准」展开项（addColumnValueListener 签名/模型原值 raw 通道/清选口/展开态断言口径）均为防偏差护栏+锚点，骨架代码完整；T3 Step 0 清单冻结是硬门槛。
3. **类型一致性**：applyProgrammaticEdit(raw,leafCol,value)/rawRemoveMap/ remapKernelStateForRemoval(map,n)/removeRowsInternal 签名在 Produces/引用处一致；门面 setValueAt/removeRows/removeRow/setEditable 与 spec §4 逐字一致。
4. **任务边界**：T1 地基（T2/T3 断言依赖）→T2 写格（含 T1 补钉）→T3 手术（最大，独立评审面）→T4 消费端+收口；每任务独立 GREEN 与提交。
