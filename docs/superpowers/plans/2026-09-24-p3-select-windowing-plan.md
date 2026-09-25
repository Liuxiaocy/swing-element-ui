# P3-③ AstSelect 弹层窗口化 + 实时筛选实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** AstSelect 弹层虚拟行渲染（10k 选项打开/筛选/滚动数百 ms 内，子组件数恒 ≤ 可见窗口）+ 实时筛选缺陷修复（document listener）。

**Architecture:** rebuildList 拆两段——数据段（O(n) 过滤扫描产 entries 列表，零组件）+ 布局段（null 布局手动定位，仅实例化视口相交条目 ±ROW_H 缓冲）；viewport ChangeListener 驱动换窗；field DocumentListener 驱动实时筛选（窗口化后 rebuild 便宜，V1 同步无去抖）。交互（点击/多选/分组/空态）保持。

**Tech Stack:** Java 8 Swing；零新依赖、零新文件（改 AstSelect.java 单文件）。

**Spec:** `docs/superpowers/specs/2026-09-24-select-windowing-design.md`（§2-5；窗口化不变量与实时筛选为其裁决）

## Global Constraints

- 零新文件、零脚本改动（AstSelect 已在两脚本清单）；i18n 零新增（select.nomatch 迁移裁定不迁——spec §5）。
- 结构性不变量：弹层打开后 optionList 子组件数 ≤ MAX_VISIBLE_ROWS+缓冲（selfCheck 核心新增断言，10k 选项实证）。
- 交互回归：点击选择/多选勾选/空态/组标题既有 selfCheck 断言不回退（适配窗口化口径，报告说明）。
- 实时筛选：document listener → rebuildList 同步（V1 无去抖，javadoc 声明口径）。
- 像素/行为断言不可弱化；IAE 消息附违规值（新校验若有）。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstSelect.java`（T1）
- Modify: `docs/benchmarks/ui-large.md`（T2 窗口化前后对照小节）
- Modify: `CHANGELOG.md`（T2）

---

### Task 1: 弹层窗口化 + 实时筛选 + selfCheck 扩展

**Files:**
- Modify: `src/org/swelement/ui/AstSelect.java`

**Interfaces:**
- Consumes: 现有 OptionRow（组件行）、ROW_H=32、MAX_VISIBLE_ROWS=6、optionScroll/optionList/field 字段、rebuildList(filter) 公开语义。
- Produces:
  - 实时筛选：field document listener → rebuildList(field.getText())
  - 窗口化：entries 数据通路 + viewport ChangeListener → 窗口布局
  - 行为不变：点击选择/多选/分组/空态

- [ ] **Step 1: RED（结构性断言先行）**

在 AstSelect selfCheck 追加窗口化断言（小样本即可暴露结构性缺陷）：2,000 选项 + filterable → 打开弹层后 `optionList.getComponentCount() ≤ 12`——现实现为 2,000+ 全量子组件 → **RED**（记录实际数字）。同时追加实时筛选断言：弹层开着 setText("关")（不重开）→ 首个可见子组件 label 变为匹配项——现实现 **RED**（document listener 不存在）。

- [ ] **Step 2: 实现（数据段/布局段/实时监听；现场对齐 OptionRow/组标题构造）**

1. entries 数据段：`rebuildList(filter)` 重写——过滤扫描产 `List<Object> entries`（Option 或 group 标记字符串），计算总高（OPTION=ROW_H；GROUP=现场组标题首选高）；optionList.removeAll + setLayout(null) + setPreferredSize(总高)。
2. 布局段 `layoutWindow()`：读 optionScroll viewport 的 viewPosition.y/height（±ROW_H 缓冲）→ 二分/线性定位相交条目区间（V1 线性扫描 entries 可——一次 O(n) 每滚动事件，10k 线性 ~0.1ms 可接受；javadoc 记录）→ 实例化/定位相交条目组件（OptionRow/组 JLabel，setBounds），越窗移除。
3. 触发：optionScroll.getViewport().addChangeListener(e -> layoutWindow())；弹层打开与 rebuild 后各调一次。
4. 实时筛选：field.getDocument().addDocumentListener（insert/remove/changed → rebuildList(field.getText())）；组标题/空态逻辑保持。
5. 选中态：OptionRow 构造读选中态（现有行为），窗口重建自然反映。

- [ ] **Step 3: selfCheck 扩展（GREEN）**

新增/扩展断言：
- ⑴ 2,000 选项弹层子组件数 ≤ 12（结构性不变量）
- ⑵ 实时筛选：setText 后不重开即生效（可见首行 label 变化）
- ⑶ 滚动换窗：滚至中段子组件对应中段条目
- ⑷ 交互回归：点击选择/多选勾选/空态/组标题既有断言全绿（照现场既有断言式样）
- ⑸ 10k 冒烟：打开 ≤1s（结构性保证下应数十 ms）
既有断言凡依赖全量子组件口径的，适配为窗口化口径（逐条报告说明，不可删除语义）。

- [ ] **Step 4: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstSelect.java
git commit -m "feat(select): 弹层窗口化虚拟行渲染 + 实时筛选（P3-③，含筛选实时性缺陷修复）"
```

---

### Task 2: 前后对照 + 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/benchmarks/ui-large.md`（追加"窗口化后对照"小节：UiLargeBench 复跑 open.10k/filter.10k/build.10k 前后数字）
- Modify: `docs/components/…`（AstSelect 组件页若存在则更新实时筛选/性能口径——现场核对文件名）
- Modify: `CHANGELOG.md`

- [ ] **Step 1: UiLargeBench 复跑**（前后对照数据进报告/CHANGELOG 小节；预期 open.10k 196-205→数十 ms、filter.10k 149→数十 ms）
- [ ] **Step 2: 组件页更新**（实时筛选语义 + 性能口径 + V1 边界：键盘导航 V2）
- [ ] **Step 3: CHANGELOG**：

```markdown
- AstSelect 弹层窗口化（P3-③）：10k 选项弹层打开/筛选/滚动全链数百 ms 内（探针基线 196-205/149ms），弹层子组件数恒 ≤ 可见窗口（结构性断言）；筛选输入框补 document listener——键入实时过滤（修复与 Element filterable 语义偏差的缺陷）。UiLargeBench 前后对照见 docs/benchmarks/ui-large.md。
```

- [ ] **Step 4: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 5: 提交**

```bash
git add docs/benchmarks/ui-large.md CHANGELOG.md <组件页文件>
git commit -m "docs(select): 窗口化前后对照与 CHANGELOG 条目（P3-③）"
```

## 验收标准（整计划）

1. 窗口化不变量结构性断言（10k 选项子组件数 ≤12）+ 实时筛选断言 + 滚动换窗断言。
2. 既有交互回归全绿（点击/多选/空态/组标题）。
3. UiLargeBench 前后对照：open.10k/filter.10k 显著下降（预期数十 ms 量级）。
4. 脚本零改动；`build.bat`/`run-checks.bat` 全绿（组件页/报告真实编译/链接）。
5. 每任务一提交，触及文件限定。
