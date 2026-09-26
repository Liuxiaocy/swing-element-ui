# AstSelect 键盘导航实施计划（V2 备忘池·窗口化正交增量）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** AstSelect 窗口化弹层的键盘导航——UP/DOWN 循环移动激活行（自动滚动入窗→换窗）、Enter 选择/勾选，与实时筛选/鼠标共存。

**Architecture:** WHEN_ANCESTOR 绑定（field/组件层，`popupShown` 守卫——弹层未开不劫持方向键）；`activeIndex`（entries 坐标）+ 激活行高亮（hover 同款淡染）；滚动入窗 → 既有 ChangeListener 换窗；Enter 复用 choose 语义（单选收起/多选翻转保留滚动）。

**Tech Stack:** Java 8 Swing；零新依赖、零新文件（AstSelect 单文件）。

**Spec:** `docs/superpowers/specs/2026-09-26-select-kbd-design.md`（§2-5；激活索引/滚动入窗/Enter 语义为其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有 140 项不回退（P3-③ 窗口化/实时筛选断言全绿）。
- 弹层未开时 UP/DOWN 不劫持（`popupShown` 守卫——方向键在其他场景语义不变）。
- Enter 语义：单选=choose 激活项收起；多选=翻转勾选弹层保持滚动保留（round-1 语义）。
- 筛选变更 → activeIndex 重置 0；打开 → 当前选中项（不可见则 0）。
- IAE 消息附违规值（新校验若有）；自检有界轮询。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstSelect.java`（T1）
- Modify: `docs/components/select.md`、`CHANGELOG.md`（T2）

---

### Task 1: 键盘导航实现 + selfCheck 扩展

**Files:**
- Modify: `src/org/swelement/ui/AstSelect.java`

**Interfaces:**
- Produces:
  - UP/DOWN/ENTER 键盘导航（弹层开时）
  - `public int getActiveIndex()`（selfCheck/业务探针用；-1 = 无激活）

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：弹层开 → 合成 UP/DOWN（经 WHEN_ANCESTOR 绑定直驱 Action 或 KeyEvent 现场口径）→ 激活索引变化 + 激活行高亮墨迹；循环性；Enter 单选收起。现实现无导航 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. 绑定：UP/DOWN/ENTER → WHEN_ANCESTOR（field 与组件层——无 filterable 时 field 为 null，组件层绑定兜底；两处绑定或按 field 判空择一安装，报告说明）；Action 内 `popupShown` 守卫。
2. `moveActive(int delta)`：activeIndex = (active + delta + n) % n（循环，AstContextMenu 先例）；滚动入窗：激活行 y 越出视口 → setViewPosition（顶对齐/底对齐）→ 既有换窗。
3. Enter：单选 choose(active)；多选翻转勾选（round-1 保留滚动语义）。
4. 激活高亮：paint 时 activeIndex 行画 hover 同款淡染底（鼠标 hover 后到者优先——记录性）。
5. rebuild（筛选/打开）→ activeIndex 重置（筛选变更 0；打开=当前选中项）。
6. selfCheck：⑴ UP/DOWN 移动+循环 ⑵ 高亮墨迹 ⑶ Enter 单选 ⑷ Enter 多选翻转+滚动保留 ⑸ 筛选联动重置 ⑹ 10k 下滚动入窗+子组件数 ≤12 复验 ⑺ 弹层未开时 UP 不消费（现场判定）。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstSelect.java
git commit -m "feat(select): 弹层键盘导航——UP/DOWN 循环/Enter 选择/滚动入窗（V2 增量）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/select.md`、`CHANGELOG.md`

- [ ] **Step 1: select.md** 键盘导航节（键位表、循环语义、与筛选/鼠标共存）+ V1 边界更新（键盘导航入 V1；type-ahead/Tab 仍 V2）。
- [ ] **Step 2: CHANGELOG**：

```markdown
- AstSelect 键盘导航（V2 增量）：弹层打开时 ↑/↓ 循环移动激活行（自动滚动入窗换窗）、Enter 选择/勾选、与实时筛选/鼠标点击共存；激活行高亮。既有用法零变化（弹层未开不劫持方向键）。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add docs/components/select.md CHANGELOG.md
git commit -m "docs(select): 键盘导航组件页节与 CHANGELOG 条目（V2 增量）"
```

## 验收标准（整计划）

1. 键盘行为断言全绿（移动/循环/高亮/Enter 单选多选/筛选联动/滚动入窗不变量）。
2. 弹层未开不劫持方向键；既有 140 项不回退。
3. build.bat/run-checks.bat 全绿（组件页真实编译）。
4. 每任务一提交，触及文件限定。
