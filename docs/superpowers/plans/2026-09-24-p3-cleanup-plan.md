# 阶段三收尾批量实施计划（四批）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 四批收尾——B1 可关闭 Tabs、B2 多选级联、B3 动态表单+Wizard（两新组件）、B4 杂项（Upload/树表格 V2 备忘、a11y 巡检、内存探针、CI 样例、javadoc 清单）。

**Architecture:** B1/B2 为既有组件交互增强（自绘命中先例）；B3 两新组件（AstDynamicForm 复用 AstForm 校验、AstWizard 复用 AstSteps）；B4 零代码或纯文档（MemoryProbe 手动 runner 惯例）。

**Tech Stack:** Java 8 Swing；B3 两新文件，其余零新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-stage3-cleanup-design.md`（§1-5；范围裁定与降级决定为其裁决）

## Global Constraints

- B3 挂项 /138→/139（AstDynamicForm）→/140（AstWizard）——python 字节安全重编号；B1/B2/B4 零脚本改动。
- 新组件派生墨/对比度双主题断言（P2-A 口径）；IAE 附值；文案中文直写（Ruling-1）；自检有界轮询+收尾防挂。
- 交互回归：B1/B2 既有断言不回退。
- a11y 巡检范围：P2-C（AstParetoChart）/P3-③（AstSelect 窗口化）/P3-④（AstScanField/AstAlarmPanel/（AstDescriptions 已有 tooltip））AccessibleName 缺口——补最小语义（标题/状态文本），不做全面 AccessibleContext。
- 每批一提交；门禁 build.bat 每批；B4 后 run-checks.bat 收尾。

## File Structure

- Modify: `src/org/swelement/ui/AstTabs.java`（B1）
- Modify: `src/org/swelement/ui/AstCascader.java`（B2）
- Create: `src/org/swelement/ui/AstDynamicForm.java`、`src/org/swelement/ui/AstWizard.java`（B3）
- Modify: `build.bat`、`run-checks.bat`（B3 挂项 ×2）
- Modify: `src/org/swelement/ui/AstParetoChart.java` 等（B4 a11y 补丁，仅 accessibleName 一行级）
- Create: `src/org/swelement/framework/MemoryProbe.java`、`docs/framework/ci.md`、`docs/framework/api-checklist.md`（B4）
- Modify: `docs/components/…`（B1/B2/B3 组件页）、`CHANGELOG.md`（各批）

---

### Batch B1: 可关闭 Tabs

**Files:** Modify `src/org/swelement/ui/AstTabs.java`；Modify 组件页 tabs.md（存在则更新）、CHANGELOG.md

- [ ] RED：`setTabClosable(0, true)` + `removeTab(0)` + 关闭监听断言（现实现无此 API → 编译失败 RED）
- [ ] GREEN：API 三件 + 标题 × 自绘（CLOSE 图标 hit 区 = 标题尾部 ~16px）+ 关闭选中 tab 焦点移相邻 + 多监听器列表；selfCheck：closable 标记/关闭计数/焦点迁移/不可关闭 tab 无 ×；交互回归。
- [ ] build.bat → 0；提交 `feat(tabs): 可关闭 Tabs——× 命中/removeTab/关闭监听（阶段三收尾）`
- [ ] 组件页 + CHANGELOG 顺带本批（tabs 段）。

### Batch B2: 多选级联

**Files:** Modify `src/org/swelement/ui/AstCascader.java`；组件页 + CHANGELOG 顺带

- [ ] RED：`setMultiple(true)` + `getSelectedPaths()` 断言（现实现无 → RED）
- [ ] GREEN：叶级勾选（自绘 CHECKBOX 视觉）+ 多选显示（标签直绘，超宽省略）+ `getSelectedPaths()` 多路径（叶级勾选集合 → 完整路径枚举）；multiple=false 全兼容（单选 API/渲染零变化）。
- [ ] build.bat → 0；提交 `feat(cascader): 多选级联——叶级勾选/多路径（阶段三收尾）`
- [ ] 组件页 + CHANGELOG。

### Batch B3: AstDynamicForm + AstWizard

**Files:** Create 两组件；Modify 两脚本（挂项 ×2，/138→/139→/140）；组件页两新页 + CHANGELOG

- [ ] RED（各组件 ClassNotFoundException）
- [ ] GREEN AstDynamicForm：FieldSpec（inputType 五种/required/regex/defaultValue）→ 构建期展开为 AstForm.addField（TEXT=JTextField/NUMBER=格式化校验规则/DATE=日期格式校验/SELECT=JComboBox/CHECKBOX=JCheckBox+required 语义）；validateForm 继承 AstForm 全套。selfCheck：specs→字段数/类型断言 + 校验触发 + clearFieldSpecs。
- [ ] GREEN AstWizard：AstSteps 导航 + 内容卡 CardLayout/手动切换 + next/previous/finish 生命周期 + StepValidator（返回 false 阻止 next）；selfCheck：步骤推进/校验拦截/完成回调/边界（首步 previous 无效）。
- [ ] 挂项两批 + build.bat → 0 → run-checks → ALL 140 PASSED；提交 ×2（各组件一提交）。
- [ ] 组件页两页 + CHANGELOG。

### Batch B4: 杂项收尾

**Files:** Modify 五组件 a11y 行级；Create MemoryProbe.java、docs/framework/ci.md、api-checklist.md；Modify README.md（索引）、CHANGELOG.md

- [ ] a11y：P2-C/P3-③/P3-④ 组件 AccessibleName 补丁（getAccessibleContext().setAccessibleName 于关键状态变化点——最小语义，逐组件报告）。
- [ ] MemoryProbe：手动 runner（面板/表格/弹层 500 轮开合 → gc×2 → used heap 对照——对照数据仅控制台/json，指示性口径）。
- [ ] ci.md + api-checklist.md + README 索引。
- [ ] CHANGELOG 尾注：Upload/树表格 V2 备忘理由 + 本批内容。
- [ ] `cmd //c run-checks.bat` → FAILED=0（140）。
- [ ] 提交 `chore(cleanup): a11y 巡检/内存探针/CI 样例/API 清单与 V2 备忘（阶段三收尾）`

## 验收标准（整计划）

1. B1/B2 交互增强 + 回归全绿；B3 两新组件挂项 138→139→140 + selfCheck 全绿；B4 杂项齐。
2. 全量 run-checks FAILED=0；CHANGELOG/组件页/清单文档齐。
3. 每批一提交，触及文件限定。
