# Demo 收敛实施计划（Demo Consolidation）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 落地 Demo 收敛 spec（docs/superpowers/specs/2026-09-22-demo-consolidation-design.md）：三处档位字面量收尾（T0）、290 条 demo 断言审计迁移（T1）、展示矩阵机制+8 组件试点（T2）、示例代码查看+签名校验工具（T3）、47 demo 退役与 run-checks/README 收编（T4）。

**Architecture:** 断言先行（迁移完成才允许删 demo）；showcase 增强在退役前合入（新入口先立，旧入口后撤）；示例代码防漂移靠编译类反射签名校验挂 build 门禁；最后一次性退役 + 脚本收编。

**Tech Stack:** Java 8 Swing，零依赖；门禁 `cmd //c build.bat` + `cmd //c run-checks.bat`（当前 145 条，T4 后 ~95）。

**Spec:** `docs/superpowers/specs/2026-09-22-demo-consolidation-design.md`。

## Global Constraints

- JDK 8，零依赖；不新建"独立组件 demo"类，但 demo 包内允许新增 showcase 的辅助类（分区工厂/查看器）。
- run-checks.bat 过 sed 后必须 `unix2dos`；单类自检 JDK 8 路径；测试窗口 setVisible(true)+dispose。
- 断言净损失硬线：退役的 demo 断言中，"独有覆盖"必须迁回组件 selfCheck 或 showcase selfCheck，逐条列审计表；重复覆盖删除需列依据。
- 视觉零变化（T0 数值零变化；T2/T3 为 showcase 页面内容新增，不改既有页面）。
- 每任务一个提交，全量绿后才提交。

---

### Task 0: 三处档位字面量迁移（spec §3）

**Files:**
- Modify: `src/org/swelement/ui/AstSegmented.java:61`、`AstSplitButton.java:61`（私有 {40,32,28} → `theme().getControlHeight(SizeTier.of(tier))`，SizeTier import 增加）
- Modify: `src/org/swelement/ui/AstPagination.java:55-56`（TIER_BTN_H → getControlHeight；TIER_BTN_W 保留本地常量并注释"宽度非控件档语义，36→40 已随 T11 裁定"）

**Interfaces:** Produces: 数值零变化；`grep -rn "{40, 32, 28}\|{40,32,28}" src` 仅剩 getControlHeight 默认实现处。

- [ ] 实现 → 三组件单类自检 → 全量 → `refactor(layout): Segmented/SplitButton/Pagination 档位数组迁移 getControlHeight（demo 收敛 T0）`

### Task 1: 断言审计与迁移（spec §4，290 条逐 demo）

**Files:**
- Modify: 组件 selfCheck（独有覆盖迁入）、`ComponentShowcase.java` selfCheck（组合级迁入）
- Create: `docs/superpowers/specs/2026-09-22-demo-assertion-audit.md`（审计表：demo、断言数、三类去向计数、迁移落点 file:line / 删除依据）

**Interfaces:**
- Produces: 47 个 demo 全部审计完毕；"独有覆盖"100% 迁移；审计表完整。

- [ ] 逐 demo：读 selfCheck 断言 → 三类判定 → 迁移/标记删除 → 每 10 个跑一次全量防漂移
- [ ] 审计表落盘（净损失 = 0 校验式列出）
- [ ] 全量绿 → `test(demo): 290 条 demo 断言审计迁移——独有覆盖迁回组件/showcase selfCheck（demo 收敛 T1）`

### Task 2: 展示矩阵机制 + 8 组件试点（spec §5.1）

**Files:**
- Create: `src/org/swelement/demo/ShowcaseSections.java`（static 工厂：sizeTierRow/themeCompare/interactionArea）
- Modify: `src/org/swelement/demo/ComponentShowcase.java`（8 试点组件页接入：Button/Input/Select/DatePicker/Dialog/Table/Pagination/Form）

**Interfaces:**
- Produces: 三个标准分区工厂（sizeTierRow 一行同档控件+档位切换按钮组、themeCompare 明暗双栏、interactionArea 容器）；8 个试点页每页含尺寸档位区+主题对照区（+各组件交互区）。

- [ ] 实现工厂 → 逐试点接入 → build + showcase selfCheck → `feat(demo): 展示矩阵机制+8 组件试点——尺寸档位/主题对照/交互分区（demo 收敛 T2）`

### Task 3: 示例代码查看 + 签名校验（spec §5.2）

**Files:**
- Modify: `src/org/swelement/demo/ComponentShowcase.java`（entry 注册表加 codeSample 字段；查看器：AstDialog + 只读等宽 JTextArea + 复制按钮；8 试点组件页配 8-20 行 codeSample）
- Create: `src/org/swelement/demo/SampleCodeCheck.java`（main：扫描 ComponentShowcase 注册表 codeSample，反射 out/ 编译类校验代码中出现的 Ast* 类型存在 + 提及的方法名在类公开方法中存在；失败列明细 exit 1）
- Modify: `build.bat`（末尾挂 `java -cp out org.swelement.demo.SampleCodeCheck`）

**Interfaces:**
- Produces: codeSample 查看入口（每试点页一个"示例代码"按钮）；签名校验挂 build 门禁（漂移即红）。

- [ ] 实现 → build（含新校验）+ 全量 → `feat(demo): 示例代码查看器+签名校验工具挂 build（demo 收敛 T3）`

### Task 4: 47 demo 退役 + 收编（spec §6）

**Files:**
- Delete: 47 个 `src/org/swelement/demo/*Demo.java`
- Modify: `run-checks.bat`（删 50 条 demo 条目，分母 145→95，sed+unix2dos）
- Modify: `build.bat`（若 demo 特判存在则清理）、`tools/DocSnippetCheck`（demo 文档扫描范围核查）
- Modify: `README.md`/`progress.md`/`CHANGELOG.md`

**Interfaces:** Produces: demo 包仅剩 ComponentShowcase + ShowcaseSections + SampleCodeCheck；run-checks ~95 全绿。

- [ ] 审计表复核（T1 迁移确实完成）→ git rm → 脚本收编 → 全量 → README/CHANGELOG → `refactor(demo): 47 个独立 demo 退役——ComponentShowcase 单一入口（demo 收敛 T4）`

### Task 5: 整分支终审 + finishing

- [ ] review-package 全分支 → 终审（重点：断言净损失、退役后 showcase 自足性、签名校验有效性）→ 修复波（如有）→ finishing

---

## 依赖与顺序

T0 → T1 → T2 → T3 → T4 → T5 串行（T1 是 T4 的硬前置；T2/T3 在 T4 前合入保证新入口先立）。

## 风险

| 风险 | 缓解 |
|---|---|
| 290 条断言误判"重复"实为独有 | 双人核对（实施审计表 + 评审抽查）；净损失硬线 |
| 分区工厂与 showcase 既有 section() 帮手职责重叠 | T2 先读 ComponentShowcase 既有帮手，扩展而非平行造轮子 |
| 签名校验误报（示例中的伪代码） | codeSample 规范：只写真实可编译 API 用法；校验器白名单机制（注释标记 `// sample: skip`） |
| 删 demo 后 DocSnippetCheck/文档引用悬空 | T4 内 grep 全仓 *Demo 引用清扫 |
