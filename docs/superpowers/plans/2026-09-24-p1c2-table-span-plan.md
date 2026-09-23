# P1-C② 合并单元格渲染实施计划（setSpan 视觉补齐）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `AstTableCore` 补上 setSpan 的合并视觉（1.x 两遍绘制的 2.0 移植 + 展开行/冻结带适配），顺带清偿类 javadoc 两处文档债。

**Architecture:** 内核渲染层为「前置行底 → super 画格（透明 renderer）→ 行分隔线 → 冻结覆盖层」三明治；合并渲染以第三阶段 `paintSpans` 插在**行分隔线之后、冻结覆盖层之前**：先算覆盖集（可见数据行×叶子列的非锚点格），再把覆盖格以该行 `rowBackground(vr)` 同色盖掉（顺带抹除穿过合并区的行分隔线），最后手绘锚点文本于合并矩形（对齐+垂直居中+省略号）并在合并右缘画纵向分隔线。

**Tech Stack:** Java 8 Swing / Graphics2D；零新依赖、零新文件。

**Spec:** `docs/superpowers/specs/2026-09-23-table-span-design.md`（§2 语义逐条=测试规格；§5 文档债；§6 V1 限制）

## Global Constraints

- 零新文件、零新依赖；改动限于 `AstTableCore.java`、`AstTable.java`、`CHANGELOG.md`（两脚本不动——无新自检入口）。
- **遍历视图行遵守 P1-C① 裁定注记**：内核口径下用 `getRowCount()`（内表视图行，已含排序+RowFilter 过滤）+ `isExpandedDetailViewRow(vr)` 跳过展开详情行；**禁止**经门面 `getRowCount()`/`getValueAt`。
- span 存储/校验已在 `AstTableModel.setSpan/getSpan`（<1 抛 IAE），本轮不改模型。
- 锚点文本色 = 现场默认 renderer 文本色（读内核默认 renderer 用色后对齐）；`assertContrast(文本色, rowBackground, ≥4.5)` 进 selfCheck，light/dark 双主题。
- 行号锚为 2026-09-24 快照（main@9756c54），执行以内容锚为准；内核集成点允许现场对齐（Ruling-2），但**像素断言与语义规格不得弱化**。
- 每任务一提交；快速循环 `"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out src/org/swelement/ui/AstTableCore.java src/org/swelement/ui/AstTable.java` + 对应 main；门禁 `cmd //c build.bat`；T2 收尾 `cmd //c run-checks.bat`。

## File Structure

- Modify: `src/org/swelement/ui/AstTableCore.java`（T1：paintSpans 阶段 + 覆盖集 + 内核 selfCheck 像素断言）
- Modify: `src/org/swelement/ui/AstTable.java`（T2：类 javadoc 两处文档债 + setSpan javadoc 语义 + 门面 selfCheck 排序跟随断言）
- Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstTableCore 合并渲染 + 像素自检

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Consumes: 内表 `getRowCount()`（排序+过滤后视图行）、`isExpandedDetailViewRow(vr)`、`convertRowIndexToModel(vr)`（→桥行）、`getCellRect(vr, col, false)`、`rowBackground(vr)`、模型 `getSpan(桥行, leafCol)`、`cellValueAt(桥行, col)`；叶子列几何（现场：列宽访问/getCellRect）与冻结带边界（现场：`hasFrozen()`/左冻结列数/左带宽访问器）。
- Produces: 渲染层新增第四阶段 `paintSpans(Graphics2D)`（分隔线后、冻结覆盖层前，仅 `hasSpans()` 时工作，无 span 零开销零改动）。

- [ ] **Step 1: 渲染阶段接线（paintComponent，L996-1009 现场锚）**

在 `paintRowSeparators(gs)` 之后、`hasFrozen()` 块之前插入：

```java
            Graphics2D gp = (Graphics2D) g.create();
            paintSpans(gp);
            gp.dispose();
```

- [ ] **Step 2: paintSpans 实现（语义规格逐条对应 spec §2；方法名/访问器现场核对）**

算法骨架（现场补齐访问器与常量；CELL_PAD_X/省略号对齐内核现有文本绘制惯例）：

```java
        // ===== 合并单元格（P1-C②：两遍绘制；spec §2 语义） =====

        private boolean hasSpans() { /* 现场：模型层是否存在任意非 1x1 span（可由 model 暴露或缓存） */ }

        /** 覆盖集：可见数据视图行 × 叶子列的非锚点格（key = vr*L+col 或现场既有 cellKey 惯例）。 */
        private java.util.HashSet<Long> computeCovered() { /* 见下 */ }

        private void paintSpans(Graphics2D g2) {
            if (!hasSpans()) return;
            Rectangle clip = g2.getClipBounds();
            java.util.HashSet<Long> covered = computeCovered();
            if (covered.isEmpty()) return;
            // 1) 覆盖：被合并格以该行行底色盖字（顺带抹掉穿过合并区的横向分隔线）
            for (Long key : covered) { /* vr/col 反解；getCellRect；rowBackground(vr) fillRect；剪裁在 clip 内 */ }
            // 2) 锚点：按合并矩形重绘文本（对齐/垂直居中/省略号）+ 右缘纵向分隔线（上下缩 4px）
            /* … */
        }
```

`computeCovered` 与锚点绘制必须实现的语义（**测试规格**，Task 1 Step 3 逐条断言）：
1. 遍历内表视图行 `vr ∈ [0, getRowCount())`，跳过 `isExpandedDetailViewRow(vr)`。
2. 桥行 = `convertRowIndexToModel(vr)`；逐列 `sp = getSpan(桥行, col)`，1x1 跳过。
3. colspan 钳制：`min(sp[1], 叶子列数 - col, 到下一个自定义 renderer 列的距离, 冻结边界距离)`——锚点在左冻结区内则边界=左冻结列数，否则=叶子列数（不跨冻结边界；跨边界 span 两侧各自截断）。
4. rowspan 钳制：从 vr 向下数**可见数据行**（跳过展开详情行）至多 `sp[0]` 个，到表尾截断。
5. 非锚点格（dr>0 或 dc>0）标记进覆盖集。
6. 锚点绘制：合并矩形 = 锚点 CellRect 宽度扩展 Σ(colspan 列宽) × 高度 Σ(rowspan 行高)；文本 = `cellValueAt(桥行, col)` 的 String.valueOf，按锚点列 Align 水平对齐（CELL_PAD_X 内边距）、合并矩形垂直居中、超宽省略号；右缘纵向分隔线（BORDER 色系现场对齐，上下缩 4px）。
7. 锚点列带自定义 renderer（`setColumnRenderer` 注入口现场判定）→ 整个 span 不渲染；被覆盖列带自定义 renderer → 该列不进覆盖集且 colspan 在其边界截断。
8. 锚点文本色 = 现场默认 renderer 文本色；底色 = `rowBackground(锚点 vr)`（选中/状态语义随行）。

- [ ] **Step 3: 内核 selfCheck 像素断言（语义规格的逐条钉死；挂进内核现有 selfCheck，离屏渲染助手现场复用/内备）**

构造 4 行 × 3 列样例（列宽现场可配，文本含特征字），逐条：

```java
        // P1-C②：合并渲染像素断言（每条先渲染基线再渲染加 span，对比墨迹）
        // ① 跨列：span(0,0,1,2) → 锚点行 col1 x 区间内出现墨迹（跨出 col0）；col0 内墨迹右缘 ≥ col0 宽的 80%
        // ② 覆盖：span 后 (vr=0,c=1) 区域无文本墨迹（基线有）
        // ③ 跨行：span(0,0,2,1) → 锚点列墨迹垂直中心 ≈ r0+r1 中点（±行高/4）；r0/r1 分隔线在锚点列区间无墨迹
        // ④ 边界钳制：span(0,2,1,3)（末列 colspan 越界）→ 不抛异常，墨迹不出表宽
        // ⑤ 展开行跳过：展开 vr=0 详情 + span(0,0,2,1) → 锚点墨迹垂直中心仍在 r0（详情行不计数）
        // ⑥ 过滤：过滤掉锚点行 → 锚点列区域无墨迹；过滤非锚点行 → 合并仍渲染（钳制后）
        // ⑦ 排序跟随：翻转排序 → 锚点墨迹随锚点行移动到新位置
        // ⑧ 自定义 renderer 列：col1 注入 renderer + span(0,0,1,2) → col1 墨迹保持（不被覆盖）、col0 锚点不越入 col1
        // ⑨ 对比度：锚点文本色 vs rowBackground ≥4.5（light/dark 双主题，ElementTheme.assertContrast）
```

每条断言给出实际像素判据（区间/容差）写进实现；允许现场调整判据的**容差**但不允许删条目（某条与现场现实冲突 → BLOCKED 上报）。

- [ ] **Step 4: 快速循环（GREEN）→ `cmd //c build.bat` → 0**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): 内核合并单元格渲染——两遍绘制/展开行跳过/冻结截断（P1-C②）"
```

---

### Task 2: 门面语义文档 + 排序跟随断言 + CHANGELOG + 收尾

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`CHANGELOG.md`

- [ ] **Step 1: 文档债清偿（类 javadoc L76-81 区域 + setSpan javadoc L680 区域）**

1. 类 javadoc"冻结列……暂不渲染冻结带"→"冻结列：Fixed 元数据生效，内核冻结带渲染（T3 落地）；合并视觉在冻结边界截断（P1-C②）"。
2. 类 javadoc"合并单元格……暂不渲染合并视觉"→"合并单元格：setSpan 合并视觉已实现（两遍绘制；rowspan 跟随视图行序、跳过展开详情行、冻结/自定义 renderer 列截断——见 setSpan）"。
3. setSpan javadoc 按设计 §2 重写全部语义 + §6 V1 限制（编辑命中按几何列、自定义 renderer 列不支持）。

- [ ] **Step 2: 门面 selfCheck 排序跟随断言**

在 AstTable selfCheck 合并相关段落（现场：setSpan 断言区）追加：样例表 3 行、span(0,0,2,1)，排序翻转前后离屏渲染，断言锚点墨迹所在行随锚点数据行移动（判据现场对齐 T1 的 ⑦）。

- [ ] **Step 3: CHANGELOG**（[未发布]，风格照抄前两条目）：

```markdown
- 合并单元格渲染（P1-C②）：setSpan 合并视觉落地——两遍绘制（覆盖被合并格+锚点扩展），rowspan 跟随视图行序并跳过展开详情行，colspan 在冻结边界/自定义 renderer 列截断；类 javadoc 同步清偿"暂不渲染冻结带/合并视觉"两处过时表述。
```

- [ ] **Step 4: 快速循环 → `cmd //c build.bat` → 0 → `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstTable.java CHANGELOG.md
git commit -m "feat(table): setSpan 合并视觉语义文档与排序跟随断言，清偿两处 javadoc 文档债（P1-C②）"
```

## 验收标准（整计划）

1. spec §2 九条语义全部有对应实现 + selfCheck 断言（像素级；无 span 时渲染零改动）。
2. 类 javadoc 两处过时表述清偿；setSpan javadoc 完整语义。
3. `build.bat`/`run-checks.bat` 全绿；无 span 表格的渲染与基线逐像素一致（回归保证）。
4. 每任务一提交，触及文件限定（T1：AstTableCore；T2：AstTable+CHANGELOG）。
