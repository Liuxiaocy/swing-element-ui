# 批次三 · 3b：展示/composite 件语义无障碍 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清退全部 17 处旧 `getAccessibleContext()` 覆写（顺带修复 4 处改名不刷新缺陷），展示件按族声明精确角色（composite 22 页面零声明），契约测试双向钉死（扩表 + 非 PANEL 白名单）。

**Architecture:** 全部经 3a 基类钩子（`accessibleRole()`/`accessibleName()`，显式写点优先于名称钩子）；A 类读时写回型迁名称钩子消覆盖缺陷；族级角色一处声明子类白得（AstChart→CANVAS）。

**Tech Stack:** Java 8（Swing `javax.accessibility`）、JUnit 4、Python 3（门禁脚本，主仓 `tmp-scratch/`）。

**Spec:** `docs/superpowers/specs/2026-12-09-accessibility-3b-design.md`

## Global Constraints

- 沿 3a 全部约束：存量 `selfCheck` 冻结（只改已有断言）；新检查全写 JUnit（零窗口、跨 JDK 8/11/17/21）；产品代码零运行期 `assert`；换行 CRLF；临时脚本走主仓 `tmp-scratch/`（Write 工具写盘，非 ASCII 不走 Bash 参数）。
- 编译/自检串行；全量门禁在最后一次跟踪文件变更之后、提交之前；提交格式 `<type>(<scope>): 中文描述`；提交落 main（工作树快进）；只在用户指令时推送。
- 迁移后全库 0 处 `getAccessibleContext()` 自覆写（基类两处除外）。
- i18n 现有键零新增（3b 名称全部来自既有键/数据派生）；若发现缺键先停下核对。

---

### Task 1: 契约测试先行（RED）

**Files:**
- Modify: `test/java/org/swelement/agent/AccessibilityContractTest.java`

- [ ] **Step 1: expectedRoles 扩表**——追加展示族条目（组件全限定名 → 角色）：
  LABEL：`AstStyledLabel/AstMarkdown/AstTypewriter/AstEllipsis/AstTag/AstBadge/AstStatistic`；
  SEPARATOR：`AstDivider`；ICON：`AstIcon/AstImage/AstAvatar`；PROGRESS_BAR：
  `AstProgress/AstCircularProgress/AstLoading/AstGauge`；TABLE：`AstTable`；
  PAGE_TAB_LIST：`AstTabs`；LIST：`AstChatList/AstTimeline/AstDescriptions/AstListPage`（ui）+
  `org.swelement.composite.AstListPage/AstRecordList/AstFormList`；ALERT：`AstAlert`；
  OPTION_PANE：`AstMessageBox`；TOOL_TIP：`AstTooltip/AstPopconfirm/AstRichTooltip`；
  CANVAS：`AstChart` 子类 10 个 + `AstBulletChart/AstFunnel/AstGantt/AstHeatmap/AstSankey/
  AstSparkline/AstTreemap/AstWaferMap/AstCalendarHeatmap/AstBarcode/AstQrCode`（继承关系
  实现期核实：挂 AstChart 的从基类白得也照常列入）；STATUS_BAR：`AstModelStatus`；
  TEXT：`AstInput/AstTextArea/AstSearchInput/AstScanField/AstFloatField/AstMentions/
  AstAutoComplete`；COLOR_CHOOSER：`AstColorPicker`
- [ ] **Step 2: 非 PANEL 白名单断言**——`catalogComponentsAllReportNonNullRole` 内加
  `PANEL_ALLOWED` 集合（ui 布局容器 `AstContainer/AstPanel/AstRow/AstColumn/AstGrid/
  AstSection/AstSplit/AstSpace/AstAffix/AstAnchor/AstCard` + `AstSkeleton/AstCollapse/
  AstTransfer/AstSteps/AstWizard/AstBreadcrumb/AstPageHeader/AstResult/AstEmpty/AstPopover/
  AstAvatarGroup/AstWatermark` + 3a 既定 `AstCalendar/AstCarousel/AstCascader/AstSelect/
  AstPagination` + composite 24 条目录条目动态取 FQCN 前缀 `org.swelement.composite.`，
  另排除 composite 例外 `AstListPage/AstRecordList/AstFormList`）；断言：非白名单条目
  `assertFalse(role == PANEL)`，附条目名
- [ ] **Step 3: 迁移件名称行为断言**（新 JUnit 用例 `displayNamesFollowDerivationHooks`）：
  `new AstBreadcrumb()`+addItem 两级 → 名称 = 路径 " / " 连接；`new AstTag("标签")` →
  setText("新") 后名称即时为「新」（刷新缺陷钉）；`new AstStatistic(...)` → setLabel 后
  名称即时更新；`new AstTabs()` → 无页签时名称 null、加页签选中后 = 选中页签名
- [ ] **Step 4: RED 确认**——两处编译 + 跑测试：扩表条目全红（现值 PANEL/SWING_COMPONENT）、
  白名单断言红、名称断言红（现行为不刷新）

### Task 2: A 类 7 处读时写回型迁移

**Files:**
- Modify: `src/org/swelement/ui/{AstBreadcrumb,AstCollapse,AstPageHeader,AstTable,AstTransfer,AstSteps,AstTabs}.java`

- [ ] **Step 1: 逐处删 `getAccessibleContext()` 覆写**，名称派生逻辑平移进
  `accessibleName()` 钩子（javadoc 注明「批次三 · 3b：读时写回型迁移，写点覆盖缺陷随迁移消除，
  3a AstChart 先例」）
- [ ] **Step 2: 角色顺带声明**——AstTable 加 `accessibleRole()→TABLE`；AstTabs 加
  `accessibleRole()→PAGE_TAB_LIST`；其余 5 件零声明（PANEL）
- [ ] **Step 3: 部分转 GREEN**——编译 + 契约测试：Table/Tabs 两族条目转绿、A 类名称断言中
  Breadcrumb/Tabs 转绿

### Task 3: B 类 3 处 + C 类 7 处迁移

**Files:**
- Modify: `src/org/swelement/ui/{AstEllipsis,AstImage,AstDatePicker,AstAlert,AstBarcode,AstQrCode,AstTag,AstStatistic,AstWizard,AstSkeleton}.java`

- [ ] **Step 1: B 类平移**——AstEllipsis（text 全文钩子）、AstImage（image.accessible 键钩子）、
  AstDatePicker 内层 ShortcutItem（sc.label() 派生平移）
- [ ] **Step 2: C 类改钩子**——AstAlert（title）、AstBarcode/AstQrCode（text，**修复 setText
  不刷新**）、AstTag（text，**修复 setText 不刷新**）、AstStatistic（label+格式化值，
  **修复 setLabel/setValue 不刷新**）、AstSkeleton（skeleton.accessible.name 键）；AstWizard
  内层 ErrorRow 保留 show() 写点、只删覆写（显式名优先语义生效）
- [ ] **Step 3: 角色顺带声明**——AstEllipsis/AstTag/AstStatistic→LABEL（含 Task 2 前置可一起）、
  AstImage→ICON、AstAlert→ALERT、AstBarcode/AstQrCode→CANVAS、AstSkeleton 零声明（PANEL）
- [ ] **Step 4: 部分转 GREEN**——编译 + 测试：Tag/Statistic 刷新钉、相关扩表条目转绿

### Task 4: 族级角色声明（其余展示件）

**Files:**
- Modify: `src/org/swelement/ui/{AstStyledLabel,AstMarkdown,AstTypewriter,AstBadge,AstDivider,AstIcon,AstProgress,AstCircularProgress,AstLoading,AstGauge,AstChatList,AstTimeline,AstDescriptions,AstListPage,AstMessageBox,AstTooltip,AstPopconfirm,AstRichTooltip,AstChart,AstModelStatus,AstInput,AstTextArea,AstSearchInput,AstScanField,AstFloatField,AstMentions,AstAutoComplete,AstColorPicker}.java` + composite `{AstRecordList,AstFormList}.java` + 图形近似族（`AstBulletChart/AstFunnel/AstGantt/AstHeatmap/AstSankey/AstSparkline/AstTreemap/AstWaferMap/AstCalendarHeatmap` 中不挂 AstChart 者）

- [ ] **Step 1: 每件一处 `accessibleRole()` 覆写**（javadoc 一句「批次三 · 3b 设计 §4 映射表：
  XX」）；AstChart 一处 CANVAS，先核实图形近似族的 extends 关系（挂者跳过、不挂者各自声明）
- [ ] **Step 2: 全部转 GREEN**——编译 + 契约测试全绿（扩表 + 白名单断言）+ 快检受影响组件
  selfCheck

### Task 5: 文档

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md` §3.8、`docs/decision-log.md`、`CHANGELOG.md`、`docs/testing/nvda-checklist.md`

- [ ] **Step 1: 规范 §3.8 删「存量 17 处……过渡豁免」句**（改为「全库已 0 自覆写」）；
  决策日志新条目（3b 四裁定 + 清退 + 4 处刷新缺陷修复）；CHANGELOG 一条
  `feat(ui,composite)`；NVDA 清单增补「E. 展示件」章节（LABEL/PROGRESS_BAR/TABLE/CANVAS
  到达播报抽查）

### Task 6: 验证 + 审查 + 门禁 + 合入

- [ ] **Step 1: 三 JDK（8u311/8u514/26）跑契约测试**
- [ ] **Step 2: 两路只读审查（正确性 / 规范质量），修齐全部阻塞与应改**
- [ ] **Step 3: EOL 复核 + 回填执行记录 + 全量四阶段门禁 ALL PASSED**
- [ ] **Step 4: 提交合入 main（不推送）**

---

## 执行记录

- 审查发现：（待填）。
- 门禁与收尾：（待填）。
- 提交号：（待填）。
