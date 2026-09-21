# 布局体系 P3 实施计划（Layout System P3）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 落地 spec §10 P3 批次：SizeTier 统一入口与离群高度修复（T11）、档位补齐（T12）、AstChart preferredSize 自治（T14）、存量硬编码 EmptyBorder token 化（T13），外加 P1/P2 终审遗留的全部可行动 deferred 项（bind 监听器堆积、Column/Grid insets 收口、防御/javadoc/钉住小项打包）。

**Architecture:** 离群修复先行（SplitButton/Pagination/Segmented 高度归入 {40,32,28}，spec §9.4 风险表已裁定）；随后 SizeTier 重载覆盖全部档位控件并把 8 个文本控件的档位数组源迁移到 `Theme.getControlHeight`（高度唯一来源落地）；token 化按"就近取 token、等距向上"归档；insets 收口后 AstListPage 的透明包装变通可简化。

**Tech Stack:** Java 8 Swing，零依赖；门禁 = `cmd //c build.bat`（级联 105 自检）+ `cmd //c run-checks.bat`（当前 145 条）。

**Spec:** `docs/superpowers/specs/2026-09-21-layout-system-design.md`（§9.2/§9.3/§9.5/§5.3/§10 T11-T14 + 终审 deferred triage）。

## Global Constraints

- JDK 8，零依赖；间距只经 Space/Theme token；高度只经 SizeTier/getControlHeight。
- **视觉变更集（spec §9.4 已裁定）**：SplitButton 三档 {36,28,24}→{40,32,28}；Pagination large 36→40；Segmented 24→档位化默认 32。其余像素零变化（token 化等值替换或就近向上已列 per-task）。
- demo 断言引用旧高度的必须同步更新（SplitButtonDemo 28、SegmentedDemo 24 等，执行时 grep）。
- run-checks.bat 过 sed 后必须 `unix2dos`；单类自检 `C:\Program Files\Java\jdk1.8.0_311\bin\java.exe -ea -cp out <类>`；测试窗口 setVisible(true)+dispose。
- 不新建 demo 类；Mac*Renderer 更名等纯内部更名不触 API。
- 每任务一个提交，全量绿后才提交。

---

### Task 1: 离群高度修复 + Segmented/Radio 档位化（T11 核心）

**Files:**
- Modify: `src/org/swelement/ui/AstSplitButton.java`（SIZE_HEIGHT {36,28,24}→{40,32,28}）
- Modify: `src/org/swelement/ui/AstPagination.java`（TIER_BTN_H large 36→40；TIER_BTN_W 同步）
- Modify: `src/org/swelement/ui/AstSegmented.java`（HEIGHT=24 → 三档 {40,32,28} + setSize(int)/getSizeTier，跟随 AstSwitch 同类改造模式；选中段绘制随高度适配）
- Modify: `src/org/swelement/ui/AstRadio.java`（固定 32 → 档位化 {40,32,28}，参照 AstCheckbox 借用 AstButton 尺寸的做法）
- Modify: 相关 demo 断言（SplitButtonDemo "28"、SegmentedDemo "24" 等，grep `28\|24` 核对）

**Interfaces:**
- Produces: 四组件高度 ∈ {40,32,28}；Segmented/Radio 获得 `setSize(int)`/`getSizeTier()`（序数 LARGE=0/DEFAULT=1/SMALL=2 与全库一致）。
- 验收：全量绿；`grep -rn "36, 28, 24\|{36,32,28}" src` 零命中；demo 断言更新后语义正确。

- [ ] 实现（先 grep 各组件内 HEIGHT 引用点与 demo 断言）→ 单类自检 → 全量 → `fix(layout): 离群高度归档——SplitButton/Pagination/Segmented/Radio 进入 40/32/28 档位（布局 T11）`

### Task 2: SizeTier 统一入口 + 数组源迁移（T11）

**Files:**
- Modify: 17 个拥有 `setSize(int)` 的组件 + Task 1 新档位化的 Segmented/Radio —— 每个增加 `public void setSize(SizeTier tier)` 重载（内部 `setSize(tier.ordinal())` 转发，javadoc 标注枚举为推荐入口）；旧 int API 保留不弃用
- Modify: 8 个文本控件（Button/Input/Select/InputNumber/TimePicker/Cascader/Checkbox/Form）的 `SIZE_HEIGHT`/`TIER_CELL_H` 数组源改为读 `theme().getControlHeight(SizeTier.of(tier))`（高度唯一来源落地；数值不变）
- Modify: `src/org/swelement/core/theme/Theme.java`（getControlHeight javadoc 补"null 入参抛 NullPointerException"或入参防御——终审 M-6）

**Interfaces:**
- Produces: `setSize(SizeTier)` 在全部档位控件可用；8 控件高度数组不再私有维护 40/32/28 字面量。

- [ ] 实现 → 抽 3 组件单类自检 + 全量 → `feat(layout): setSize(SizeTier) 统一入口全覆盖+档位数组源迁移 getControlHeight（布局 T11）`

### Task 3: 档位补齐（T12）

**Files:**
- Modify: `AstTextArea`（档位 = 行高×rows + 档位内边距）、`AstAutoComplete`（透传内嵌 AstInput.setSize）、`AstFloatField`（自绘，档位高度数组 {40,32,28}，ERROR_ROW 等结构随档位内边距）

**Interfaces:** Produces: 三组件 `setSize(int)` + `setSize(SizeTier)`；默认档行为零变化。

- [ ] 实现+自检（默认档逐像素不变断言 + 两档切换断言）→ 全量 → `feat(layout): TextArea/AutoComplete/FloatField 档位补齐（布局 T12）`

### Task 4: AstChart preferredSize 自治（T14）

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`（:257 构造期 setPreferredSize 与 :614 getPreferredSize 固定 480×320 → 有界父容器时返回可用区（下限 240×160），否则 480×320；显式 setPreferredSize 优先于覆写计算）

**Interfaces:** Produces: 图表放入有界容器自动填满；demo 不再需要手动双设（既有 demo 双设代码保留不冲突）。

- [ ] 实现+自检（无父=480×320、有界父=填充、下限兜底三断言）→ 全量 → `feat(layout): AstChart preferredSize 自治——有界容器自动填充（布局 T14）`

### Task 5: 存量硬编码 EmptyBorder token 化（T13）

**Files:**
- Modify（26 处，"就近取 token、等距向上"）：`AstSelect`(10)、`AstTransfer`(4)、`AstPagination`(3)、`AstCollapse`(3)、`AstTextArea`/`AstTabs`/`AstPopover`/`AstInputNumber`/其余(6)
- 归档示例：10→8、12→16、14→16、6→8；4/8/16/24 直取等值 token

**Interfaces:** Produces: `grep -rn "new EmptyBorder([0-9]" src/org/swelement/ui | grep -v theme()` 零命中（或仅剩确属结构尺寸并逐处注释豁免理由）。

- [ ] 逐文件替换（每处列出原值→token 值对照表进报告）→ 全量绿 → `refactor(layout): 存量 EmptyBorder token 化——26 处魔法数归档（布局 T13）`

### Task 6: bind 监听器堆积 + Column/Grid insets 收口（终审 I-1 同族 + P1 遗留）

**Files:**
- Modify: `src/org/swelement/ui/AstPagination.java`（新增 `removePageChangeListener(IntConsumer)`）
- Modify: `src/org/swelement/ui/AstListPage.java`（bind 持有上次 slice 引用，re-bind 先移除旧监听器——单槽语义）
- Modify: `src/org/swelement/ui/AstColumn.java`/`AstGrid.java`（布局管理器处理 insets：preferred +insets、布局从 insets 起——照 AstRow 修复轮同款公式）+ 各自 selfCheck 补边框几何断言 + 删除 javadoc"勿 setBorder"警示
- Modify: `src/org/swelement/ui/AstListPage.java`（头部透明包装可保留——收口后包装面板不再承担边框职责，评估简化但不强制，报告说明）

**Interfaces:** Produces: `removePageChangeListener(IntConsumer)`；Column/Grid 带 Border 时几何正确（preferred 含 insets、子项从 insets 起）；重复 bind 不积累监听器。

- [ ] 实现+自检（Column/Grid 边框断言照 AstRow 模式；bind 双次调用监听器计数断言——经 getContentCount 或行为断言）→ 全量 → `fix(layout): bind 单槽化+Column/Grid insets 收口（P3 遗留清理）`

### Task 7: 小项打包（终审 deferred 可行动项）

**Files:**
- `AstContainer`：selfCheck 首块补 `assert headerHeight==HEADER_H && asideWidth==ASIDE_W && footerHeight==FOOTER_H`（默认值钉住）；新自检块组件创建包进 invokeAndWait（EDT 纪律）
- `AstGrid`：preferredLayoutSize 的列距累加加 visible 守卫（全 invisible 时 preferred=0）；selfCheck 补 columns=9 IAE、全 invisible、行中 span 换行三用例
- `AstSection`：标题/说明字体改 `getFontSubtitle()`/既有说明预设（先 grep Theme 确认 Subtitle/说明预设方法名，注释同步；数值不变的等价替换若预设与现值有差异则入报告列为视觉变更）
- `AstRow`/`AstColumn` javadoc：FILL 压缩口径统一说明（Row FILL 不压缩、Column FILL_WIDTH 压到容器宽，各自 javadoc 明示差异）
- `AstTableCore`：MacCellRenderer/MacCellEditor/MacHeaderRenderer → ElementCellRenderer/ElementCellEditor/ElementHeaderRenderer（private 内部类更名，~10 处）
- `AstListPage` javadoc：筛选能力说明不夸大（查询/重置行为属业务层）
- 注释级 mac 对比度历史残留（AstBreadcrumb:304/AstDropdown:381/AstMenu:810/AstButton:523,577/AstDatePicker:822/AstTabs:38/AstPagination 多处）：改为双主题表述

- [ ] 逐项实现（每项独立可回退）→ 全量绿 → `chore(layout): P3 小项打包——默认值钉住/守卫/预设/更名/注释清扫`

---

## 依赖与顺序

T1 → T2（重载覆盖含 T1 新档位组件）→ T3 → T4 → T5 → T6 → T7。T1/T2/T3 触同一批组件需串行；T5/T6/T7 相互独立。

## 风险

| 风险 | 缓解 |
|---|---|
| 离群高度变更破坏 demo 断言 | T1 先 grep 全部引用点；断言更新随实现同提交 |
| Segmented/Radio 档位化改绘制 | selfCheck 三档高度断言 + 选中态绘制断言 |
| 数组源迁移遗漏 private 引用 | 每组件 grep SIZE_HEIGHT/TIER_ 残留 |
| EmptyBorder 归档改变视觉 | 每处对照表入报告；非等值替换逐处标注（10→8 等 §9.3 已裁定） |
| insets 收口改变 Column/Grid 既有几何 | 无边框场景 insets=0 逐位不变；带边框新断言 |
