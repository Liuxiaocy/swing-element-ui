# 批次 A 收尾清理（Wave 2）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 编辑器收口全覆盖（core.setSort 表头路径/setPageSize/setFilter/clearFilter——Wave1 终审遗留最后用户可达串行路径）；光标基类统一（24 件交互件禁用态去手型）；javadoc 清扫 16 文件+存量登记两处+文档化一处；CHANGELOG+全量门禁。

**Architecture:** spec §1 表格为单一事实源（锚点/方向/验收三列）；T1 修 A 组+删 Wave1 注记；T2 光标基类+全库回归；T3 纯文档清扫+收口。

**Tech Stack:** Java 8、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-10-a-cleanup-wave2-design.md`

## Global Constraints

- Java 8；A 组零公开 API 变化；B1 全库行为变化（CHANGELOG 声明）。
- selfCheck 新等待 `AwaitUtil.edtAwait`；RED 可为探针断言失败。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。
- 钉的判别力：撤修复应红（报告附变异验证）。

---

### Task 1: A 组——表头收口四项

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`（A1：setSort:1302 体首 `closeEditSession(true)`——**注意 core 内无 closeEditSession（那是门面方法）**；core 侧等价实现：`if (table.isEditing() && !table.getCellEditor().stopCellEditing()) table.getCellEditor().cancelCellEditing();` 或经桥回调门面——**以 Wave1 门面 closeEditSession(:1243) 的实现形态为准，抽公共包私有入口供两侧共用**，形态自定报告说明）
- Modify: `src/org/swelement/ui/AstTable.java`（A2：setPageSize:1036 体首；A3：setFilter:996/clearFilter:1005 体首——均 closeEditSession(true)；A4：删 table.md/api/table.md 两处「未收口」注记）
- Modify: `docs/components/table.md`、`docs/api/table.md`（A4）

**钉**：编辑中**表头点击**排序→提交落原行（合成点击表头区——Wave1 终审探针 c/b改/b 场景）；编辑中 setPageSize→落原行；编辑中 setFilter（行被过滤隐藏）→数据不丢（编辑值在、undo 可回）。变异：撤 core.setSort 收口→表头钉红；撤 setPageSize→页钉红。

**Steps:** 钉→RED→修→GREEN（AstTable 自检+CrudPage 回归）→提交 `fix(ui): 批次A清理Wave2 A组——core.setSort 收口（表头点击+门面全覆盖）/setPageSize/setFilter/clearFilter 收口；编辑会话收口自此覆盖全部结构变更路径；Wave1 注记删除`。

---

### Task 2: B1——光标基类统一

**Files:**
- Modify: `src/org/swelement/framework/AstInteractiveComponent.java`（setEnabled:510 覆写内加光标切换——`setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR))`；javadoc 一句）

**钉**（放 AstButton.selfCheck——最直接交互件）：禁用后 `getCursor() != HAND`；启用恢复 HAND；**已自设光标组件不冲突抽验**（任选一件自设光标的交互件核 getCursor 随 setEnabled 正确切换）。变异：撤光标切换→禁用钉红。

**回归**：24 件交互件自检全绿（build.bat 覆盖）+ `grep -rl 'extends AstInteractiveComponent' src/org/swelement/ui | wc -l` 清单入报告。

**Steps:** 钉→RED→修→GREEN→提交 `feat(framework): 批次A清理Wave2 B1——交互基类光标随启用态切换（24 件交互件禁用态去手型；ColorPicker A2 先例对齐；全库行为变化 CHANGELOG 声明）`。

---

### Task 3: B2-B4 清扫 + 收口

**Files:**
- Modify: 16 个组件类 javadoc（B2——A5 弃用 setter 示例改新 API+弱引用纪律句；清单以 `grep -l` 实测为准，报告列全）
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（B3：监听器注册规范节存量登记表补 AstPagination 行）
- Modify: `src/org/swelement/ui/AstCascader.java` javadoc + `docs/components/cascader.md`（B4：父级路径语义句）
- B5：结论记录于报告（dispose 迟到结算现状确认；Enter 再入登记不修）
- Modify: `CHANGELOG.md`（Wave2 条目：A 组收口全覆盖 + B1 光标行为变化 + B2-B4）

**验证**：build.bat + DocSnippetCheck（168 篇）+ `cmd //c run-checks.bat` 全量（末行抄报告）。

**Steps:** 清扫→验证→提交 `docs(a5,cleanup): 批次A清理Wave2 T3——16 文件 javadoc 弃用示例清扫+AstPagination 存量登记+Cascader 父级路径文档化；CHANGELOG Wave2 条目；全量门禁收口`。
