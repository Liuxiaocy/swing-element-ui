# 批次 A 收尾清理（Wave 3）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ①编辑会话收口真全覆盖（展开箭头/拖拽/addRow 三条 opt-in 路径+leafCol 先校验+注记收口）；③散件四项；⑥非文字对比度专项两段式（普查→用户确认→修复）。

**Architecture:** spec §1 表格为单一事实源；T1/T2 机械修；T3 只读普查（产出报告停点——呈用户）；T4 按确认清单修复+收口。

**Tech Stack:** Java 8、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs\2026-11-11-a-cleanup-wave3-design.md`

## Global Constraints

- Java 8；①③零公开 API 变化；⑥遵守「无硬编码色值」（token 派生/元素级）。
- selfCheck 新等待 `AwaitUtil.edtAwait`；钉判别力=撤修复应红（报告附变异）。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: ①收口组五项

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`（1.1 toggleExpandedAtViewRow:1570/toggleTreeExpandedAtViewRow:1597 体首；1.2 moveRowForDrag:1774 体首；1.4 setSort:1327 leafCol 界校验前置——`if (leafCol < 0 || leafCol >= src.leafCount()) throw new IOOBE` 收口前）
- Modify: `src/org/swelement/ui/AstTable.java`（1.3 addRow:528/addRows:541 体首 closeEditSession(true)；1.5 注记）
- Modify: `docs/api/table.md`、`CHANGELOG.md`（1.5：opt-in 注记删/caveat 收——「全部结构变更路径」真成立）

**钉**：编辑中点展开箭头→落原行；编辑中拖拽→落原行；排序激活编辑中 addRow→落原行；非法 leafCol→IOOBE 且编辑会话不动。变异：撤各收口对应钉红。

**Steps:** 钉→RED→修→GREEN（AstTable 自检+CrudPage 回归）→提交 `fix(ui): 批次A清理Wave3 ①——展开箭头×2/拖拽重排/排序下 addRow·addRows 四路收口+setSort leafCol 先校验；编辑会话收口自此覆盖全部结构变更路径（真成立——注记收口）`。

---

### Task 2: ③散件四项

**Files:**
- Modify: `src/org/swelement/ui/AstScanField.java`（3.1：:63 javadoc/:152-153 UOE 消息两处改 addScanListener）
- Modify: demo/AstMessages 提示文字（3.2：grep 弃用口清单全改——报告列全）
- Modify: `src/org/swelement/ui/AstTable.java`（3.3：setPageSize IAE 文本——形态实施定：委托模型/注释锚定）
- Modify: `docs/components/table.md`（3.4：clearFilter 行归属句）

**Steps:** 改→build.bat+DocSnippetCheck→提交 `docs(ui,demo): 批次A清理Wave3 ③——ScanField 运行时指引改新口+demo 提示文字弃用口清扫+setPageSize IAE 文本去重+clearFilter 行归属`。

---

### Task 3: ⑥普查（只读——产出报告后停，呈用户确认）

**产出:** `D:\Program Files\code\swing-element-ui\.superpowers\sdd\2026-11-11-a-cleanup-wave3\contrast-survey.md`

普查规格（spec §⑥段一）：
- 枚举面：输入族/选择器边框描边、Empty/Result 占位图形轮廓、滑块轨道把手、进度条底槽、复选/单选图形、开关胶囊、Tabs/Steps 指示、表格网格线表头分隔、图表轴网格图例、ColorPicker 色块描边（已知候选）——**以 grep 全库 paint/setBorder 实测为准补全**，不只列这些
- 判据：WCAG 1.4.11 ≥3:1；适用=理解/操作所需图形与边界；豁免=纯装饰（理由逐件）
- 双主题测比（token 实际取值——可写临时探针类跑 JVM 取 `theme().getXxx()` 实值）
- 三列清单：达标 / 不达标（附建议修法：token 派生 or 元素改色）/ 豁免（理由）

**约束:** 零代码改动（探针在临时目录）。报告末尾给「建议修复清单」排序（用户可见性×修复成本）。

**Steps:** 普查→报告→**停：呈用户确认修复清单**（不自动进 T4）。

---

### Task 4: ⑥修复+收口（清单经用户确认后启动）

**Files:** 按确认清单（预期 Modify 若干 paint/border 所在文件+对应 selfCheck）

**修法纪律:** token 派生（`ElementTheme.ensureContrast`/`fadeUntilContrast` 先例）或元素级改色引用 theme token——禁硬编码字面值；每修一件 selfCheck 补 `assertContrast(fg, bg, where, 3f)` 断言。

**Steps:** 按清单修→逐件断言→build.bat+run-checks 全量→CHANGELOG Wave3 条目（①③⑥ 三组）→提交。
