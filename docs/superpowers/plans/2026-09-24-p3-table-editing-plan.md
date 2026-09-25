# P3-④ 表格类型化编辑器 + 粘贴录入 + 脏行标记实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** ①列级类型化编辑器（NUMBER/CHECKBOX/COMBO/DATE）②矩形区 Excel 粘贴批量录入 ③脏行标记与 commitDirty/discardDirty 批量提交约定 + 脏行视觉。

**Architecture:** 列元数据扩展（AstTableColumn.EditorType）驱动内核 ElementCellEditor 分派；粘贴 = 键绑定 + TSV 解析 + 逐格写编辑覆盖层（类型拒绝整批回滚）；脏行 = 内核 dirtyRawRows 集 + 门面 commit/discard API + 行首 3px primary 竖条视觉。覆盖层/CellEditListener 通路全程不变。

**Tech Stack:** Java 8 Swing / java.awt.datatransfer；零新依赖、零新文件（三文件改造）。

**Spec:** `docs/superpowers/specs/2026-09-24-table-editing-design.md`（§2-5；类型拒绝回滚与批量语义为其裁决）

## Global Constraints

- 零新文件、零脚本改动（三组件已在清单）；i18n 零新增（反馈消息经 AstMessage.show 现场口径，文案硬编码一处——**Ruling-1：粘贴拒绝消息本轮单语言直写，i18n 迁移随后续批次**，spec 标注）。
- 覆盖层/CellEditListener 通路不变（导出/取值口径零变化）；既有断言不回退（137 项）。
- 编辑器行为：NUMBER 非法输入拒绝提交（原值保留）；CHECKBOX 翻转即提交；COMBO 只能选选项；DATE 弹 AstDatePicker。
- 粘贴：矩形左上角锚定；越界行列截断；任一格类型转换失败 → **整批拒绝**（覆盖层无半写）；单次 revalidate。
- 剪贴板权限环境守卫（headless 口径，P1-C① 先例）。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T3 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstTableColumn.java`、`src/org/swelement/ui/AstTableCore.java`（T1 编辑器）
- Modify: `src/org/swelement/ui/AstTableCore.java`、`src/org/swelement/ui/AstTable.java`（T2 粘贴+脏行）
- Modify: `CHANGELOG.md`、组件页 `docs/components/…`（T3；AstTable 组件页欠账——本轮不补页，CHANGELOG 即可，spec §5 已注）

---

### Task 1: 列级类型化编辑器

**Files:**
- Modify: `src/org/swelement/ui/AstTableColumn.java`、`src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Produces:
  - `AstTableColumn.EditorType` 枚举：TEXT/NUMBER/CHECKBOX/COMBO/DATE；`AstTableColumn` 增 `editor(EditorType)` 链式与 `getEditorType()`（默认 TEXT；既有构造器不变）
  - 内核 ElementCellEditor 按 `src.getLeafColumns().get(leafCol).getEditorType()` 分派；COMBO 选项来源 = Column 元数据 `getComboOptions()`（String[]，editor(COMBO, options) 重载或同置字段——现场裁定实现形态）

- [ ] **Step 1: RED（行为断言先行）**

内核 selfCheck 追加：NUMBER 列双击编辑输入 "abc" 提交 → 值不变 + 编辑器未停止；CHECKBOX 列翻转 → 值翻转 + listener 通知；COMBO 列选项数断言；DATE 列双击 → 弹层打开断言。现实现全部为 TEXT → **RED**（记录实际输出）。

- [ ] **Step 2: 实现（GREEN）**

1. AstTableColumn：EditorType 枚举 + `editor(EditorType)` / `editor(EditorType, String[] comboOptions)` 链式 + getter（字段 final 语义保持——可变性走"新建列"？**裁定：字段非 final 可变**，列元数据属配置期设定，javadoc 声明编辑期不可变约定）。
2. ElementCellEditor 分派：按列类型创建对应编辑组件（JFormattedTextField NumberFormatter/ JCheckBox/ JComboBox/ AstDatePicker 弹层包装/ JTextField）；getCellEditorValue 类型化返回（NUMBER 数值、CHECKBOX Boolean）；非法输入 NumberFormatter parse 拒绝 → JTable 原生不提交语义。
3. 内核 selfCheck 新断言（编辑器四类型行为 + 提交通路 cellEditListener 计数）。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（137）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableColumn.java src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): 列级类型化编辑器——NUMBER/CHECKBOX/COMBO/DATE（阶段三）"
```

---

### Task 2: 矩形粘贴 + 脏行标记与批量提交

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`、`src/org/swelement/ui/AstTable.java`

**Interfaces:**
- Produces（门面）:
  - 粘贴：Ctrl+V（非编辑态）→ TSV 矩形批量录入
  - `public boolean isRowDirty(int row)` / `public int[] getDirtyRows()` / `public void commitDirtyRows()` / `public void discardDirtyRows()`

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：合成剪贴板 TSV（3 行 × 2 列）→ 合成 Ctrl+V 于 (0,0) → 逐格值断言 + 脏行 {0,1,2}；越界截断（剪贴板 4 列 → 只取 2）；类型拒绝回滚（NUMBER 列塞 "abc" → 整批不变）；commit 后覆盖层清 + listener 通知 + isRowDirty false；discard 后值回原；setRows 后脏清。现实现全无 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. 内核粘贴：WHEN_FOCUSED Ctrl+V 绑定（非编辑态优先级——编辑态编辑器原生粘贴）→ `Toolkit.getSystemClipboard()` → TSV 解析（\t 分列、\r\n 分行，沿用 TableExportUtil 的 TSV 语义逆运算）→ 逐格校验类型（EditorType 转换）→ **全部成功才写 editOverlay（事务）**→ dirtyRawRows 标记 → 单次 revalidate+repaint → 逐格 cellEditListener 通知。
2. 内核脏行：commitEdit 写覆盖层时标记；`getDirtyRawRows()` 内部口。
3. 门面：isRowDirty/getDirtyRows/commitDirtyRows/discardDirtyRows（commit 遍历通知 + 清；discard 仅清）；覆盖层清点对齐 clearRows/setRows 既有语义。
4. 视觉：paintRowBackgrounds 后置（或行分隔线前）画行首 3px primary 派生墨竖条（脏行）——对比度断言双主题 ≥3:1。
5. selfCheck：T1 之外全部新行为断言（剪贴板权限 headless 守卫——环境不可用则该块 skipped 报告说明）。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（137）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java src/org/swelement/ui/AstTable.java
git commit -m "feat(table): 矩形区 Excel 粘贴录入与脏行标记/批量提交（阶段三）"
```

---

### Task 3: CHANGELOG + 组件文档 + 收尾

**Files:**
- Modify: `CHANGELOG.md`、`docs/components/…`（AstTable 无组件页——**补一个轻量 editing 小节？裁定：CHANGELOG 足够，AstTable 组件页欠账不本轮还**——spec §5 已注）

- [ ] **Step 1: CHANGELOG**（[未发布]）：

```markdown
- 表格编辑增强（阶段三）：列级类型化编辑器（NUMBER/CHECKBOX/COMBO/DATE，AstTableColumn.editor 配置）、矩形区 Excel 粘贴批量录入（TSV 事务写入，类型拒绝整批回滚）、脏行标记与 commitDirtyRows/discardDirtyRows 批量提交约定 + 行首脏条视觉。
```

- [ ] **Step 2: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 3: 提交**

```bash
git add CHANGELOG.md
git commit -m "docs(changelog): 表格编辑增强条目（阶段三）"
```

## 验收标准（整计划）

1. 四类编辑器行为断言全绿；粘贴事务语义（全成/全拒）断言；脏行全生命周期断言。
2. 既有 137 项不回退；对比度双主题（脏条）。
3. 每任务一提交，触及文件限定（T1：Column+Core；T2：Core+Table；T3：CHANGELOG）。
4. 零脚本改动。
