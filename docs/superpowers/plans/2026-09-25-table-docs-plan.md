# AstTable 组件页欠账清偿实施计划（文档收尾）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 补写 `docs/components/table.md`——旗舰组件 AstTable 的完整文档页，闭合 api-checklist 最大缺口。

**Architecture:** 纯文档任务；片段必须过 DocSnippetCheck 真实编译（用真实 AstTableColumn/构造器/方法签名——52 个公开方法按组覆盖，允许代表性节选 + 方法表全列）。

**Tech Stack:** Markdown；零代码。

**Spec:** `docs/superpowers/specs/2026-09-24-stage3-cleanup-design.md` §4（组件页欠账裁定来源）+ 各里程碑 spec（编辑/导出/合并/窗口化语义以此为准）。

## Global Constraints

- 片段真实编译（DocSnippetCheck）：构造器 `new AstTable(new AstTableColumn[]{...})`、`addRow(Object...)`、`setRows(List<Object[]>)` 等签名以源码为准；泛型/JDK8 写法合规。
- 语义以各里程碑 spec 为准：编辑覆盖层/粘贴事务/脏行（table-editing-design）、合并（span 渲染语义/冻结带内不渲染）、导出（视图口径/BOM）、右键（命中行同步）。
- 结构照 docs/components/ 现有页（wafermap/gantt/controlchart 惯例）。
- api-checklist.md 同步：AstTable 缺口行闭合（"缺口只出不进"制度）。
- 触及文件：`docs/components/table.md`（新）、`docs/framework/api-checklist.md`、`CHANGELOG.md`。

---

### Task 1: docs/components/table.md + 台账闭合 + CHANGELOG

**Files:**
- Create: `docs/components/table.md`
- Modify: `docs/framework/api-checklist.md`、`CHANGELOG.md`

**Steps:**

1. **页面结构**（照现有页惯例）：
   - 导语：MES 最高频组件定位一句话。
   - 快速开始片段（可编译）：4 列批次表 + addRow + setSize + 窗口装配。
   - 数据操作节：addRow/setRows/clearRows/getRowCount（视图口径——排序+过滤后可见行）。
   - 排序与筛选节：表头点击/setSort/setFilter（列包含匹配、多列 AND）/getColumnFilter/清筛选。
   - 编辑节（P3-④）：双击编辑、EditorType 四类型（NUMBER 拒非法/CHECKBOX/COMBO/DATE）、Ctrl+V 矩形粘贴（事务语义：全成/全拒、越界截断）、脏行（isRowDirty/getDirtyRows/commitDirtyRows/discardDirtyRows——commit 语义=监听回调落库后显示回模型值；幂等提示）。
   - 导出节（P1-C①）：exportCsv（RFC 4180/BOM）/toTsv/copyTsvToClipboard（视图口径、首行叶子列标题）。
   - 合并与冻结节：setSpan（视图跟随/跳过展开行/冻结带内不渲染——引用 spec）、Fixed 列。
   - 行展开/合计行/右键菜单/空态节：各一段 + 代表 API。
   - 方法表：52 个公开方法按组全列（数据/选择/排序筛选/编辑/导出/合并状态/交互/其他）——允许一行一个、超简注释。
   - V1 边界：无撤销重做、粘贴含表头行语义、无 onPasted 聚合、冻结带打印按普通列。
2. **api-checklist.md**：AstTable 缺口行改"已闭合"（指向 table.md）。
3. **CHANGELOG**：补一条文档条目（跟随既有版式）。
4. **验证**：`cmd //c build.bat` → exit 0（DocSnippetCheck 真编译新页片段）；`cmd //c run-checks.bat` → FAILED=0（140）。
5. **提交**：

```bash
git add docs/components/table.md docs/framework/api-checklist.md CHANGELOG.md
git commit -m "docs(table): AstTable 组件页——闭合旗舰组件文档缺口（阶段三收尾）"
```

## 验收标准

1. table.md 覆盖 52 方法（方法表全列 + 分节语义），片段真实编译。
2. api-checklist 台账闭合；CHANGELOG 准确。
3. build.bat/run-checks.bat 全绿。
