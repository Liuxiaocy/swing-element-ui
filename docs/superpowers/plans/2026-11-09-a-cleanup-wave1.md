# 批次 A 收尾清理（Wave 1）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 五批终审遗留 13 项：正确性 3（setSort/setPage 编辑器收口、Cascader kbdLevel 钳制、moveRow 越界）+ 健壮性 3（setValueAt 反查缓存、syncBridgeMap 入口捕获、拖拽改调泛化 remap 修色层）+ 测试钉 6 + DocSnippetCheck 扩扫描。

**Architecture:** 修复方向均出自终审报告（已固化于 spec §1 表格——含锚点/方向/验收三列，本计划不再重复，以 spec 为单一事实源）；T3 零生产代码；T4 工具+收口。

**Tech Stack:** Java 8、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-09-a-cleanup-wave1-design.md`（执行者两份都要读——§1 表格即任务需求）

## Global Constraints

- Java 8；零公开 API 变化（缺陷态修复不算行为变化面）。
- selfCheck 新等待 `AwaitUtil.edtAwait`；RED 可为探针场景断言失败或编译错。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。
- 钉的判别力要求：对应变异（终审报告给出的失败模式）撤掉修复应红——凡 spec 验收列写了「钉/变异」字样的项，报告附变异验证。

---

### Task 1: 正确性三项（spec §① 1.1/1.2/1.3 + 钉）

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`（1.1：setSort:979/setPage:1048 入口 `closeEditSession(true)`——语义=stop 优先提交，raw 键排序/翻页下稳定）
- Modify: `src/org/swelement/ui/AstCascader.java`（1.2：kbdLevel 钳制——列重建收口处钳 [0, columns-1] 或 -1；moveKbd:450 入口/backKbd:484 再守卫）
- Modify: `src/org/swelement/ui/AstTableModel.java`（1.3：moveRow :429-439 rowStatus/spans 两处 `map[key]` → `k >= 0 && k < n ? map[k] : k`（n=raw.size()，对齐 core 语义）；remapRawSet 同核核查）

**钉**：1.1 编辑中排序→提交落原行（A4 终审探针场景：编辑 b→setSort→回车→b 得值非 c）；1.2 三列→回填单列→方向键合法；1.3 setRowStatus(越界)+moveRow 不抛且行序正常。

**Steps:** 钉→RED→修→GREEN（三件自检+AstTable 相关回归）→提交 `fix(ui): 批次A清理①——setSort/setPage 编辑器收口（stop 优先，提交落原行）+Cascader kbdLevel 列变少钳制+moveRow 色层越界键原样保留（core 语义对齐）`。

---

### Task 2: 健壮性三项（spec §② 2.1/2.2/2.3）

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`（2.1 raw→桥行缓存随 viewGen 失效——applyProgrammaticEdit:2041 反查 O(n)→缓存 O(1)，口径照桥缓存代数判；2.3 moveRowForDrag 改调 remapKernelStateForRemoval（置换无 -1→丢弃分支不可达），旧 remapKernelRawState:1746/remapUndoStack:1773 唯一调用方迁走后删除）
- Modify: `src/org/swelement/ui/AstTableBridgeModel.java`（2.2 syncBridgeMap:281-293 入口捕获 gen、构建后写捕获值——注释记录自愈论证）

**钉**：2.1 性能钉（2 万行×100 格循环 <100ms，阈值宽松）；2.3 色层随拖拽平移（着色→拖动→色随行走）+拖拽既有用例零回归。

**Steps:** 同 T1 形态→提交 `perf(ui): 批次A清理②——setValueAt raw→桥行缓存（批量 O(n²)→O(n)）+syncBridgeMap 入口代数捕获（跨线程自愈）+拖拽改调泛化 remap（色层四层随行平移，删旧重复）`。

---

### Task 3: 测试钉六项（spec §③——零生产代码）

**Files（仅 selfCheck）:** FloatField / TextArea / InputNumber / AstFormDialog / AstFormDrawer / AstTable / AstForm（3.1-3.6 各件——形态见 spec §③ 表）

**Steps:** 六钉（判别力变异验证各一）→GREEN→提交 `test(ui,composite): 批次A清理③——六钉补齐（FloatField Tab/装饰区点击/focusLabel 行为/混合撤销单元整组丢/多层级联/AstForm.reset 端到端）`。

---

### Task 4: DocSnippetCheck 扩扫描 + 收口（spec §⑤ 5.1）

**Files:**
- Modify: `tools/DocSnippetCheck.java`（:66-67 增 `docs/api`、`docs/deep-dive` 两 collectMd）
- fallout：扩扫后首次运行暴露的失效示例就地修复（api 页预期近零；deep-dive 摘录型走 FQCN 校验——失效即修文或补 FQCN 白名单口径，以工具既有规则为准）
- Modify: `CHANGELOG.md`（[未发布] 清理条目：①②③⑤ 汇总一句 + 拖拽色层平移修复声明）

**Steps:** 扩扫→首跑收集 fallout→修→`cmd //c build.bat` + `java -cp out DocSnippetCheck .`（OK，篇数增）+ `cmd //c run-checks.bat` 全量（末行抄报告）→提交 `feat(tools): 批次A清理⑤——DocSnippetCheck 扩扫 docs/api+deep-dive（fallout 修复）；CHANGELOG 清理波条目；全量门禁收口`。
