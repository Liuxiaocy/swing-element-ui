# 树表格实施计划（V2 备忘池·阶段三降 V2 正式项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** AstTable 行级树形层级——第一叶子列缩进+chevron、子行为真实数据行；纯平表零回归。

**Architecture:** 模型层平行父数组 + DFS 视图重建（兄弟递归排序、筛选自上而下裁剪、独立 treeExpanded 集合）；Core 镜像 C7 chevron 绘制/命中机制并让位互斥；Bridge 透传。视图 = 扁平化可见树，选择/导出/行状态管线零改动。

**Tech Stack:** Java 8；零新文件、零新依赖、零脚本改动。

**Spec:** `docs/superpowers/specs/2026-09-26-tree-table-design.md`（§2.3 视图口径、§3.3 冻结组合、§5 互斥裁定、§6 自检门禁为其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有全部检查项不回退。
- **零回归红线**：纯平表（无父登记）渲染/排序/筛选/选择逐值同旧（samePixels 字节级 + 既有断言不回退）。
- IAE 消息附违规值；父必须先行登记；treeExpanded 与 C7 expanded 状态绝不共享。
- 内容显示硬规则：列 0 文本省略号宽度随缩进收缩，禁止硬裁剪。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T4 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstTableModel.java`（T1）
- Modify: `src/org/swelement/ui/AstTableBridgeModel.java`、`src/org/swelement/ui/AstTableCore.java`（T2）
- Modify: `src/org/swelement/ui/AstTableCore.java`（T3）
- Modify: `docs/components/table.md`、`CHANGELOG.md`（T4）

---

### Task 1: AstTableModel 树结构与视图重建

**Files:**
- Modify: `src/org/swelement/ui/AstTableModel.java`

**Interfaces:**
- Produces（§2 全部）:
  - `public int addRow(int parentRaw, Object... values)`（父未先行登记 → IAE 附值；返回 raw 索引）
  - `isTreeMode()/parentOf/depthOf/hasChildren/isTreeExpanded`
  - `toggleTreeExpanded/setRowExpanded/expandAll/collapseAll`（越界 IAE 附值；无子 no-op）
  - `rebuildView()` 树分支：DFS + 兄弟递归排序 + 筛选自上而下裁剪（spec §2.3）

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加（模型级，spec §6-3/4/5 对应）：三层登记视图行数（收起=3 根；expand 后含子）；
兄弟排序父定子随；筛选裁剪双向用例；IAE 三例；viewGen 自增；纯平表 rebuild 逐值同旧
（对照实例）。现实现无 → **RED**（编译失败）。

- [ ] **Step 2: 实现（GREEN）**

1. `int[] parentRaw` 平行数组 + addRow(int,Object...) 校验登记；`isTreeMode` = 任一 parent ≥ 0。
2. children 懒构建（或即时刻）+ depthOf 沿父链；treeExpanded 独立 HashSet。
3. rebuildView 树分支（DFS/兄弟排序/筛选裁剪），平表分支逐值不动。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableModel.java
git commit -m "feat(table): 模型层树形登记与 DFS 视图重建（V2 树表格）"
```

---

### Task 2: Core 树形渲染、命中与冻结组合

**Files:**
- Modify: `src/org/swelement/ui/AstTableBridgeModel.java`、`src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Consumes: T1 全部（Bridge 透传 isTreeMode/depthOf/hasChildren/isTreeExpanded/toggle）。
- Produces: 树模式列 0 渲染（缩进+chevron+文本右移）、命中分流、C7 互斥、冻结带同墨。

- [ ] **Step 1: RED（像素断言先行）**

Core selfCheck 追加（spec §6-2/6/8/9）：树形像素断言（chevron 仅 hasChildren 行、缩进逐级
+16、文本起点右移且省略号不硬裁剪——构造窄列用例）；冻结首列+树组合像素断言（chevron
在冻结带可见）；互斥断言（树模式+expandTextFn → 详情区块高度不出现）；导出断言（可见子行
在 TSV、收起子树不在）；平表 samePixels 门禁。现实现无 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. Bridge 透传（最小面）。
2. 列 0 渲染：树模式分支画缩进+chevron（复用 drawExpandChevron :1968）+ 文本右移
   （TREE_INDENT=16 常量 + EXPAND_BTN_W；ellipsis 可用宽收缩）；平表分支逐值不动。
3. 命中：MOUSE_PRESSED 管线树模式分流（命中带 depth 偏移 + hasChildren 判定 → toggle）。
4. 互斥：isTreeMode() 时 expandable() 语义短路（详情区块不渲染不命中）。
5. 冻结带重绘路径覆盖树形墨（paintFrozenBand 惯例核对）。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableBridgeModel.java src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): 树形缩进渲染与 chevron 命中——冻结组合与 C7 互斥（V2 树表格）"
```

---

### Task 3: 键盘可达与组合门禁收尾

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Consumes: T1/T2。

- [ ] **Step 1: RED**：selfCheck 追加（spec §6-7/1）：lead 行 →/← 收展断言（有子生效、
  无子不吞既有语义——叶子行左右键行为与平表对照）；平表全键盘既有断言不回退。无 → **RED**。
- [ ] **Step 2: GREEN**：键绑定树模式分支（RIGHT=展开 lead 有子行；LEFT=收起）。
- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**
- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): 树形键盘收展——lead 行左右键（V2 树表格）"
```

---

### Task 4: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/table.md`、`CHANGELOG.md`

- [ ] **Step 1:** table.md 追加「树形层级」节：addRow(parent,...) 片段（可编译）+ BOM 场景
  示例 + V1 边界（固定首叶列/懒加载不做/筛选自上而下裁剪/C7 详情展开互斥/键盘收展）。
- [ ] **Step 2: CHANGELOG：**

```markdown
- 表格树形层级（V2 备忘池销账）：AstTableModel 树形登记与 DFS 视图（兄弟递归排序、筛选自上而下裁剪）；AstTable 第一叶列缩进+chevron、键盘收展、冻结列组合；纯平表渲染逐像素零变化。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**
- [ ] **Step 4: 提交**

```bash
git add docs/components/table.md CHANGELOG.md
git commit -m "docs(table): 树形层级组件页节与 CHANGELOG 条目（V2 树表格）"
```

## 验收标准（整计划）

1. 纯平表零回归（samePixels + 既有断言全绿）。
2. 树形几何/排序/筛选/展开 API/冻结组合/键盘/互斥/导出断言全绿（spec §6 全项）。
3. IAE 守卫附值全绿；内容硬规则（省略号不硬裁剪）断言绿。
4. build.bat / run-checks.bat 全绿（组件页片段真实编译）。
5. 每任务一提交，触及文件限定（T1 Model；T2 Bridge+Core；T3 Core；T4 两 docs）。
