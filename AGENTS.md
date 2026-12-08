# Superpowers 开发方法论

本项目已安装 [Superpowers](https://github.com/obra/superpowers) 软件开发方法论技能集。

## 核心规则

在开始任何开发任务之前，**必须先调用 `using-superpowers` 技能**，它会指导你在合适的时机调用对应的方法论技能。

## 组件设计规范（所有组件必须遵循）

详细规范见 `docs/superpowers/specs/component-design-guidelines.md`。

### 可访问性与对比度（质量优先级第 2 位，排序见规范 §1.1）

**启用状态下，文字颜色与背景色的对比度必须满足 WCAG 2.1 AA 级（≥ 4.5:1）；禁用态为 ≥ 3:1。**

- 工具：`ElementTheme.assertContrast(fg, bg, where)` 在 `java -ea` 自检中断言
- 适用状态：默认、hover、active、loading、plain、text 等所有组合
- 禁用态（2026-12-07 用户裁定，已落地）：对底 ≥ 3:1，禁用墨只取 `theme().getTextDisabled()`（浅色 `#86898F` / 暗色 `#8D9095`）；loading 不算禁用态，仍按 ≥ 4.5:1
- 禁止：浅色背景配白色/浅色文字（如 plain 模式白字白底、disabled 浅灰字浅蓝底）
- 每个组件的 `selfCheck()` 必须包含所有状态的对比度断言

**例外（2026-11-28 用户裁定「统一提亮」，视觉惯例例外——细则见 guidelines §对比度）：**

- **实心填充白字豁免**：实心按钮/选中块/开关开态/勾选框等实心填充用类型色原色
  （primary #409EFF / success #67C23A / warning #E6A23C / danger #F56C6C / info #909399）
  配白字（Element 同款观感，白字对原色约 2.2–3.1:1，不走 ≥4.5 断言——用「底色=类型色原色」
  等值断言防派生回潮）；朴素/plain 态不豁免，仍全 AA。
- **聚焦环**：对相邻填充可辨（RGB 距离 ≥60）为主判据，对页面底力争 ≥3:1（类型色压暗派生）。
- **进度填充对轨道 ≥2:1**：进度条/环/滑块填充用 primary 原色、轨道用浅灰
  （`getProgressTrack()`），fill-vs-track 契约 ≥2:1（Element 同款观感）；线图形
  （箱线图须值线/SPC 轴线）仍用 `getTrackBg()` ≥3:1，不受此例影响。

## 机器可读入口（Agent 优先读这里）

- 组件目录（FQCN/分层/文档页/selfCheck 命令/截图路径）：`docs/generated/components.json`——
  由 `tools/CatalogGen.java` 生成，`run-checks.bat` 门禁防漂移，**禁止手工编辑**；刷新：`java -cp out CatalogGen`
- 主题 token（明/暗两份，Figma Tokens 兼容）：`docs/generated/tokens-light.json` / `tokens-dark.json`
- 查组件用法的顺序：`components.json` 定位 → 读 `docs/components/<name>.md`（示例经真编译校验）→ 需要实现细节再读 `src/org/swelement/**`
- 权威自检清单：`run-checks.bat`（跨平台等价入口 `python tools/run-checks.py`，macOS/Linux 用 `python3`）；**不要引用任何写死的项数**
- 开发迭代快检（小改动免全量）：`python tools/quick-checks.py`（默认未提交变更；
  `--since <ref>` 验证某基线以来；`--files` 显式指定）——增量编译 + 只跑变更类自身
  自检与文档/资源检查，秒级回路。**快检≠全量**：只覆盖变更类自身、不覆盖引用方，
  提交/合并/推送前仍必须跑全量 `run-checks.bat`
- **JUnit 通道**：新增检查写成 JUnit，放 `test/java/org/swelement/<包>/<类名>Test.java`，用 `org.junit.Assert` 断言、不开窗口；`run-tests.bat` 与 `python tools/run-checks.py --junit` 自动发现 `*Test`，不用登记，快检在 `test/java` 有变更时补跑整套。存量 `selfCheck` 冻结（只改已有断言）；产品代码不得有运行期 `assert`（门禁 `RuntimeAssertCheck` 把关）。详见规范 §12
- **现行开发规范**：`docs/superpowers/specs/component-design-guidelines.md`——所有开发、修改、重构必须遵循；改规则先记 `docs/decision-log.md`，再改规范正文
- 历史设计/计划存档在 `docs/superpowers/` 下除上述规范以外的文件（豁免文档门禁的历史稿，非现行 API 依据）

## 工作流

1. **brainstorming** — 写代码前先澄清需求，通过提问细化设计，分段展示设计方案供确认
2. **writing-plans** — 设计确认后，拆分成 2-5 分钟的小任务，每个任务包含精确文件路径、完整代码和验证步骤
3. **subagent-driven-development** 或 **executing-plans** — 按计划执行，每个任务派遣独立子 agent 并经过两阶段审查
4. **test-driven-development** — 严格 RED-GREEN-REFACTOR：先写失败测试，再写最小代码通过，最后重构
5. **requesting-code-review** — 任务间进行代码审查，按严重程度报告问题，严重问题阻塞进度
6. **verification-before-completion** — 声称完成前必须运行验证，证据先行
7. **finishing-a-development-branch** — 任务完成后验证测试，决定合并/PR/保留/丢弃

## 调试

遇到 bug 时使用 **systematic-debugging** 技能：四阶段根因定位法（定位→分析→假设→修复），而非猜测式调试。

## 技能优先级

当多个技能适用时，流程技能优先（设定方法），然后是实现技能。
- "构建 X" → 先 brainstorming，再实现技能
- "修复 bug" → 先 systematic-debugging，再领域技能

## 例外

用户明确指示跳过某个流程时可以跳过，但需确认用户理解后果。
