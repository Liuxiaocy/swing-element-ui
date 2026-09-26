# 表格编辑 V2 小项打包实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** ①粘贴空串统一语义（CHECKBOX/COMBO/DATE 空串=清格）②onPasted 聚合通知 ③wafermap.md 巡检两句。

**Architecture:** ①扩展 convertEditorValue 粘贴分支的空串接受域（编辑器路径不变）②新 PasteListener 单回调（EDT，粘贴事务成功后单次）③纯文档两句。

**Tech Stack:** Java 8 Swing；零新依赖、零新文件。

**Spec:** `docs/superpowers/specs/2026-09-27-editing-v2-design.md`（§2-5；空串统一仅粘贴路径与其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有 140 项不回退（NUMBER/DATE 空串清格既有断言不回退）。
- 编辑器提交路径零变化（本项仅粘贴路径）；覆盖层清格写 ""（与 NUMBER/DATE 同款）。
- onPasted 单监听（null 清除）、EDT 回调、拒绝路径不触发、逐格通知并存。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstTableCore.java`（①②）
- Modify: `src/org/swelement/ui/AstTable.java`（②门面 API）
- Modify: `docs/components/wafermap.md`、`CHANGELOG.md`（③①②）

---

### Task 1: 空串统一语义 + onPasted 聚合通知

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`、`src/org/swelement/ui/AstTable.java`

**Interfaces:**
- Produces:
  - 粘贴空串：CHECKBOX/COMBO/DATE → 清格（覆盖层 ""）
  - `public interface PasteListener { void onPasted(int rowCount, int colCount, int firstRow, int lastRow); }`（内聚 AstTable）
  - `public void setPasteListener(PasteListener l)`（null 清除；EDT 单次回调）

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：CHECKBOX 列粘贴空串 → 清格不整批拒绝（现实现整批拒绝 → RED）；COMBO 同；onPasted 单次回调断言（现无 → RED）。

- [ ] **Step 2: 实现（GREEN）**

1. convertEditorValue 粘贴分支（ AstTableCore ~:1216 区）：CHECKBOX/COMBO/DATE 空串（trim 后）→ 返回 ""（清格）；javadoc 更新（空串统一语义仅粘贴路径——编辑器路径不变声明）。注意 convertEditorValue 是共享单源——**裁定：空串分支仅在 type 判断外由粘贴调用方先行处理**（粘贴循环内 `line[j].trim().isEmpty() && type != TEXT → 写 ""`），**不改 convertEditorValue 本体**（防编辑器路径语义漂移）——报告说明。
2. PasteListener：字段 + setPasteListener + 粘贴事务成功尾部单次回调（EDT；rowCount=实际行数/colCount/firstRow/lastRow 数据视图行号）。
3. selfCheck：空串三类型清格、混合矩形全落位、onPasted 单次计数/参数、拒绝路径不触发、逐格通知并存计数。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java src/org/swelement/ui/AstTable.java
git commit -m "feat(table): 粘贴空串统一清格与 onPasted 聚合通知（编辑 V2）"
```

---

### Task 2: 组件页巡检 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/wafermap.md`、`docs/components/table.md`、`CHANGELOG.md`

- [ ] **Step 1: wafermap.md 比对节补两句**（移除差异 die 不响应悬停；基线无 die tooltip 显示 code=-1 哨兵）。
- [ ] **Step 2: table.md 粘贴节更新**（空串统一清格语义；onPasted 聚合通知 + 幂等提示更新）。
- [ ] **Step 3: CHANGELOG**：

```markdown
- 表格编辑 V2 小项：粘贴空串统一语义——CHECKBOX/COMBO/DATE 空串=清格（与 NUMBER/DATE 统一，Excel 含空格往返不再整批拒绝；编辑器提交路径不变）；新增 PasteListener.onPasted 粘贴聚合通知（单次回调，与逐格通知并存）。
```

- [ ] **Step 4: `cmd //c run-checks.bat` → FAILED=0（140）**

- [ ] **Step 5: 提交**

```bash
git add docs/components/wafermap.md docs/components/table.md CHANGELOG.md
git commit -m "docs(table): 编辑 V2 小项文档与组件页巡检（收尾）"
```

## 验收标准（整计划）

1. 空串三类型清格 + 混合矩形全落位 + 拒绝路径 onPasted 不触发。
2. onPasted 单次回调参数断言；逐格通知并存。
3. 既有 140 项不回退；build.bat/run-checks.bat 全绿。
4. 每任务一提交，触及文件限定。
