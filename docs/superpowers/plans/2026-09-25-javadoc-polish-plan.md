# P3-④ 收尾：javadoc 精修小提交实施计划（终审遗留清偿）

> 本计划为终审建议的"合并后首个小提交"——纯文档/javadoc 零行为，四条终审 Minor 一次清偿。

**Goal:** 清偿 P3-④ 终审 Minor 1/2/3（三条 javadoc 精修）+ Minor 4（CHANGELOG V1/V2 尾注）。

**Scope ruling:** 纯文档/javadoc 零行为变化；触及 AstTableCore.java（javadoc）+ AstTable.java（javadoc）+ CHANGELOG.md；门禁 build.bat 一次（DocSnippetCheck 覆盖文档风险）。

## Task 1（单任务）

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`（javadoc）
- Modify: `src/org/swelement/ui/AstTable.java`（javadoc）
- Modify: `CHANGELOG.md`（尾注）

**Steps:**

1. **Minor 1（commitDirtyRows oldVal 口径）**：`AstTableCore.java` commitDirtyRows 批量通知处（~:595-612 区）javadoc 补明——old 取**模型原值**（bridge 口径），与单格编辑事件 old=覆盖层合成口径的差异场景（同格二次编辑后提交、被筛选隐藏行 rawToBridge 未命中 old=null）。
2. **Minor 2（隐藏行 commit 范围声明）**：`AstTable.java` commitDirtyRows javadoc 补一句——"commit 会连被筛选隐藏的脏行一起提交通知（getDirtyRows 仅列可见脏行）"。
3. **Minor 3（粘贴二次通知）**：`AstTable.java` 粘贴相关 javadoc 或 commitDirtyRows 处补——"粘贴格在粘贴时已逐格通知过（old=模型原值, new=编辑值）；commitDirtyRows 将再次通知同一载荷——业务回调应幂等（update 型）"。
4. **Minor 4（CHANGELOG 尾注）**：P3-④ 条目尾注补"V1 边界：无撤销/重做、无 onPasted 批量通知聚合（V2）"。
5. **验证**：`cmd //c build.bat` → exit 0（DocSnippetCheck 覆盖）；`cmd //c run-checks.bat` → FAILED=0（137）。
6. **提交**：

```bash
git add src/org/swelement/ui/AstTableCore.java src/org/swelement/ui/AstTable.java CHANGELOG.md
git commit -m "docs(table): 编辑增强 javadoc 精修与 V1/V2 尾注（终审遗留清偿）"
```

## 验收标准

1. 四条 Minor 全清偿；零行为变化（纯 javadoc/文档）。
2. build.bat/run-checks.bat 全绿。
