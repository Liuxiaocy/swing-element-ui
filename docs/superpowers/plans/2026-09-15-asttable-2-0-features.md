# AstTable 2.0 特性补齐（列冻结/多级表头/模型侧多选）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox syntax.
> **Worktree:** `.worktrees/asttable-features`，分支 `feature/asttable-freeze-multihdr-multiselect`

**Goal:** 补齐 2.0 缺失的三项能力——列冻结视觉、多级表头渲染、模型侧多选 API——并在 demo/截图/规范中同步。

**Architecture:** 多选 = 门面批量 API + UI 选择双向镜像到模型（恢复 getSelectedViewRows/toggleSelectAll 语义）；多级表头 = 自定义两段式表头（组行跨列 + 叶子行，无组时单行）；列冻结 = Fixed.LEFT/RIGHT 列在水平滚动时固定（架构由实现者评估：双表拼接 vs 冻结区覆盖绘制 + 命中重定向，择优并论证）。

**Tech Stack/管线:** 同主计划；worktree 内验证 = 编译 worktree src 到 worktree out + `java -ea -cp out <类>`（run-checks.py 校验主仓，worktree 内以单项自检+最终合并后主仓全量为准）。

**Spec:** `docs/superpowers/specs/2026-09-13-macos-style-design.md` §5 + 用户反馈（三能力缺失）

## Global Constraints

- 公开 API 只增（门面新增批量多选/冻结/分组便利 API）；`AstTableModel` 允许最小扩展（仅新增方法/字段，不改既有行为）。
- 既有行为零回归：AstTable/AstTableCore/AstTableBridgeModel/AstTableDemo 全部自检 + 98 项主仓回归（合并前在主仓跑）。
- 内容硬规则与对比度纪律不变（组表头文字 ≥4.5、冻结区分隔线 ≥3.0）。
- 每特性独立提交 + selfCheck；Java 8；EDT；动画回调只在 EDT。

### Task 1: 模型侧多选恢复 + 门面批量 API
- 模型侧 `getSelectedViewRows()/toggleSelectAll()/isSelectedView(row)` 恢复 1.x 语义（UI 选择双向镜像：门面监听内核选择 → 写模型状态；模型 API 变更 → 驱动内核选择）。
- 门面新增 `getSelectedRows(): int[]`（多选数据视图行）、`setSelectedRows(int[])`、`clearRowSelection()`。
- selfCheck：UI 多选 → 模型读数一致；模型 toggleSelectAll → UI 选择一致；批量 set/get 往返；展开行排除语义保持。
- 提交 `feat(ui): AstTable 模型侧多选恢复与门面批量 API（2.0 特性补齐 T1）`

### Task 2: 多级表头
- `AstTableColumn` 组列（有子列）在表头渲染为跨子列的组单元格（两段式：组行 + 叶子行；无组列叶子行即单行，组列所在叶子行不重复画标题）；表头高度 = 有组 ? 2×headerH : headerH。
- 排序 chevron 画在叶子行；组列不支持排序（点击无效果或展开/收起组，实现者按最小语义选择并申报）。
- selfCheck：含组表的表头像素断言（组单元格跨列范围、叶子标题位置、排序 chevron 在叶子行）、四主题对比度、无组表零变化（单行表头回归）。
- 提交 `feat(ui): AstTable 多级表头渲染（2.0 特性补齐 T2）`

### Task 3: 列冻结
- Fixed.LEFT/RIGHT 列水平滚动时固定。实现者先读 AstTableCore 现结构评估两方案并报告选择：
  a) 双表拼接（左/右冻结表 + 中间滚动表，垂直滚动/选择/行高同步）；
  b) 冻结覆盖层（滚动表之上重绘冻结列 + 表头同步覆盖 + 命中重定向）。
- 语义：冻结列不随横向滚动移动、与滚动列间画 1px 分隔（≥3.0 对比度）、冻结列参与排序/过滤/展开/选择/编辑全语义、拖列宽跨冻结边界时的处理（最小语义：冻结列宽可拖但不改变冻结集合）。
- selfCheck：水平滚动前后冻结区像素不变（像素断言）、冻结/滚动列交互（选择/编辑/排序）、四主题对比度；无 Fixed 列时零变化。
- 提交 `feat(ui): AstTable 列冻结（2.0 特性补齐 T3）`

### Task 4: demo/截图/收口
- AstTableDemo 补三能力演示页（selfCheck 同步）；DocScreenshotGen 出冻结/多级表头截图（三主题）；合并回主仓后在主仓跑 98 项全量 + 抽样。
- 提交 `feat(demo): AstTable 冻结/多级表头/多选演示与截图（2.0 特性补齐 T4）`

## Self-Review
- 用户三项诉求全覆盖（T1 多选/T2 多级表头/T3 列冻结）。
- 风险：列冻结是三件中最重——若双表/覆盖两方案实现评估都超过可控范围，实现者 BLOCKED 报告并给出推荐与工作量，不得交付半成品。
