# 批次 A 收尾清理（Wave 4）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 终审台账收官 15 项——demo 弃用调用迁移（字段持有纪律）/setColumnVisible 列收口/派生 memo 化/边角视觉四件/规范三句/基线重生成。

**Architecture:** spec §1 表格为单一事实源；T1 迁移纪律密集独立；T2 功能+性能；T3 视觉+文档；T4 基线+收口。

**Tech Stack:** Java 8、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8\jdk1.8.0_311` 实际路径 `C:\Program Files\Java\jdk1.8.0_311`）、VisualBaselineCheck --refresh。

**Spec:** `docs/superpowers/specs/2026-11-11-a-cleanup-wave4-design.md`

## Global Constraints

- Java 8；零公开 API 变化（B1 缺陷态修复除外——不改签名）。
- A1 迁移**每处字段持有**（匿名内部类直传即 GC 失效——A5 纪律）；字段命名 `xxxListener`/`onXxx` 随文件惯例。
- selfCheck 新等待 edtAwait；钉判别力=撤修复应红。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: A 迁移（demo 22 处 + ShowcaseKit 串 + docs/api:11）

**Files:**
- Modify: `src/org/swelement/demo/showcase/InputPages.java`（11 处）、`DataPages.java`（4）、`OtherPages.java`（4）、`NavPages.java`（1）、`FeedbackPages.java`（1）、`CompositePages.java`（1）、`ShowcaseKit.java`（:266 串）
- Modify: `docs/api/input-select-tree.md`（:11 两处）

**方法**：逐文件 grep 弃用 setter 名清单（Wave3-T2 报告有 7 名基础表）→ 每处：声明字段（如 `private final Consumer<LocalDate> onDate = ...`）→ `addXxxListener(onDate)` → 删旧 `setXxxListener(...)`。局部匿名类在方法内场景：提为方法内 final 局部变量亦可（生命周期随面板即够）——**关键是不悬空**（不直接内联到 add 参数）。ShowcaseKit:266 串改写为「先存引用再 addDateChangeListener(onDate)」教学式。docs/api:11 两处改新口径。

**验收**：全库 demo 零弃用 setter 调用（grep）；ComponentShowcase 可启动无异常（冒烟）；build.bat 全量。

**Steps:** 迁移→grep 验证→build+冒烟→提交 `refactor(demo,docs): Wave4 A——demo 22 处弃用监听迁移（字段持有纪律）+ShowcaseKit 示例串改写+docs/api:11 两处滞后`。

---

### Task 2: B 收口 + 性能

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`（B1 门面 setColumnVisible:1338 体首 closeEditSession(true)+Wave3 台账注记删）+钉（编辑中隐藏列→提交落原行）+变异
- Modify: `src/org/swelement/ui/AstProgress.java`、`AstCircularProgress.java`、`AstSlider.java`（B2 派生 memo——缓存字段+失效点；兜底 ensureContrast）

**Steps:** 钉→RED→修→GREEN（AstTable+三组件自检）→提交 `fix(ui): Wave4 B——setColumnVisible 列收口（编辑值不再静默丢）+barInk/arcInk/trackInk 派生 memo 化（paint 期零分配+主题失效+兜底）`。

---

### Task 3: C 边角视觉 + D 规范文档

**Files:**
- Modify: `src/org/swelement/ui/AstTransfer.java`（C1 边框 controlBorder）、`AstCarousel.java`（C2 描边+断言）、`AstForm.java`（C3 兜底或锚定）、`AstTableCore.java`（C4 合计分隔线）
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（D1 例外登记+D3 邻外侧句）、`CHANGELOG.md`（D2 clickCount 措辞）

**Steps:** 修→三件自检→提交 `fix(ui,docs): Wave4 C+D——Transfer/Carousel/Table 合计线边角四件随族+§1.6 例外登记与邻外侧口径+CHANGELOG 措辞收窄`。

---

### Task 4: E 基线 + 收口

**Files:**
- Modify: `docs/screenshots-baseline/`（E1 --refresh 重生成）、`docs/offline.html`（E2 滞后段手工更或锚定手工维护）、`src/org/swelement/ui/AstTableCore.java`（E3-a M7 注释）、`docs/components/circularprogress.md`（E3-b）、`src/org/swelement/ui/AstCheckbox.java`（E3-c 选中端边框钉一行）
- Modify: `CHANGELOG.md`（E4 Wave4 条目）

**Steps:** E3 三微修→E1 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -cp out tools.VisualBaselineCheck --refresh`（需 Showcase 可离屏跑——若工具需真实窗口则报告说明）→E2 核查更新→E4 CHANGELOG→`cmd //c run-checks.bat` 全量（末行抄报告）→提交 `chore(docs,ui): Wave4 E——基线 18 张重生成+offline 滞后段+复核 nit 三处；Wave4 收官+全量门禁`。
