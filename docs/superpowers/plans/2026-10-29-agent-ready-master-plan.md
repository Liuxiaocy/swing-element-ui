# Agent-Ready 总体实施计划（Master Plan）

> **For agentic workers:** 本文档是跨四个阶段的总体路线图与流程规约。每个阶段启动时按
> writing-plans 产出该阶段的详细任务计划（Phase 1 已产出：[2026-10-29-agent-ready-p0.md](2026-10-29-agent-ready-p0.md)），
> 并以 superpowers:subagent-driven-development（推荐）或 superpowers:executing-plans 逐任务执行。

**Goal:** 把 swing-element-ui 建成 Agent 可理解、可驱动、可验证的 Swing 组件库——清单即数据、
渲染即反馈、自检即验收、Agent 操作可控可回滚。

**Architecture:** 不改库公共 API、不破坏零依赖。新增三层：生成器层（`tools/`，不进 jar）、
工具门面层（`src/org/swelement/agent/`，进 jar）、MCP 壳层（`mcp-server/` 独立目录，不进 jar）。
现有 selfCheck / all-gates / DocSnippetCheck 体系全程复用并扩展。

**Tech Stack:** Java 8（`--release 8`）/ Swing 自绘 / 零运行时依赖 / JUnit 4.13.2（仅 test）/ Python 3 工具链。

**Spec:** [2026-10-29-agent-ready-memo.md](../specs/2026-10-29-agent-ready-memo.md)（需求、待确认问题 Q、待验证假设 H）、
[2026-10-29-agent-ready-design-points.md](../specs/2026-10-29-agent-ready-design-points.md)（设计点 D1-D11、§5 全流程推演调整项 A1-A6/N1-N2）。

## Global Constraints（全阶段有效，每个任务隐含继承）

- Java 8 字节码；**运行时零依赖承诺不破**——新依赖只允许出现在 test/tools/mcp-server 侧
- 包名 `org.swelement.*` 稳定；公共 API 不破坏（发版前 `mvn -Papi-diff compile` japicmp 守护）
- WCAG 2.1 AA（≥4.5:1）对比度为一切 UI 相关产出的最高优先级规则
- 文档中文；提交 `type(scope): 中文描述`；每阶段收尾登记 `CHANGELOG.md` 与 `progress.md`
- `docs/generated/` 产物**只由生成器产出**（CatalogGen --verify 门禁），禁止手工编辑
- agent 工具文档放 `docs/framework/`（DocSnippetCheck 扫描范围内，示例真编译）

---

## 一、需求点总结（全量追溯）

| # | 需求点 | 来源 | 落点阶段 |
|---|---|---|---|
| R1 | 清障：删旧快照（CodeWiki.md、docs/components.md）+ 计数口径收敛 + 修 setup-idea.bat 转义 + 构建产物出库 | memo T1；design-points P-1 | **Phase 1** |
| R2 | 机器可读索引：`docs/generated/components.json` + `tokens-light/dark.json`，生成+门禁，含四覆盖校验 v1（doc 页 + bat 清单项） | memo T2；D1；A3（只存路径引用）；A5（校验）；H6（确定性） | **Phase 1** |
| R3 | AGENTS.md 增「机器可读入口」节（Agent 查组件先读 JSON） | memo T2 | **Phase 1** |
| R4 | `tools/run-checks.py` 增 `--single <FQCN>` 与 `--json`（秒级单项回路 + 结构化结果） | memo T3；D3 | **Phase 2** |
| R5 | Agent 工具门面 `org.swelement.agent`：UiVerifyTool（子进程 selfCheck→结构化结果）、UiRenderTool（三层工厂 L1 反射零参 / L2 PageSchema / L3 示例注册表；PNG + 结构化快照 + 树路径引用；输出白名单）、CatalogTool、ThemeTool；每类带 selfCheck 入 --discover | memo T4；D4/D8/D10/D11；A1（jar 边界三层工厂） | **Phase 2** |
| R6 | 示例工厂注册表从 Showcase 抽出（demo 包内公共访问层，开发环境可复用）——T6 拆分的第一步 | T6.1；A2（顺序重排） | **Phase 2** |
| R7 | MCP server：`mcp-server/` 独立目录，纯 Java 8 + MiniJson 手写 stdio JSON-RPC；权限三级（只读 / 写临时目录白名单 / 改库内状态需 confirm+单份 .bak）服务端强制；JSONL 日志按天滚动默认留 7 天 | memo T5；D9；A6 | **Phase 3** |
| R8 | Showcase 按八分类拆 `demo/showcase/` 包，SampleCodeCheck/demo 矩阵门禁等价迁移 | memo T6.2；H7 | **Phase 3** |
| R9 | `assertContrast` 收敛为 `ElementTheme.assertContrast` 单实现（另两处改委托） | memo T6.3 | **Phase 3** |
| R10 | 渲染冒烟门禁：`ComponentShowcase --selfcheck` 扩"每面板非空像素"断言（全组件渲染回归） | design-points §5.2 N2 | **Phase 3**（与 R6 同批可提前） |
| R11 | PageSchema（JSON→聚合三件套组装，严格校验+错误回喂+schemaVersion）+ SchemaRunner 入口（`java -cp jar org.swelement.agent.SchemaRunner page.json`） | memo T7；D5/D6/D7；N1 | **Phase 4** |
| R12 | 影响面工具：import 静态扫描（类→使用方反查），复用 CompositeBoundaryCheck 技术 | D2 替代方案 | **Phase 3/4**（随 MCP 工具面需要时插入） |

## 二、默认决定（memo Q1-Q7，已定，可被用户推翻）

| Q | 决定 | 理由 |
|---|---|---|
| Q1 旧快照去留 | **直接删除**（git 历史即归档），同步清理全部引用 | 避免归档目录再次成为检索噪声 |
| Q2 agent 包进 jar？ | **进**（`src/**` 默认被打包；package-jar 验收断言只拦 Test/demo，不冲突） | 工具类零依赖、可 selfCheck；design-points §5.3 已论证 |
| Q3 MCP 宿主 | **纯 Java 8 + MiniJson 手写 stdio JSON-RPC**，`mcp-server/` 不进 jar | 保零依赖叙事；H3 前置实测 |
| Q4 PageSchema 范围 | **封闭词汇表 = 聚合三件套（ShellPage/CrudPage/KpiBoard）+ DynamicFormSchema 既有表单** | 业界先例均封闭词汇表；开放组合复杂度指数上升 |
| Q5 基线 --refresh | **允许 Agent 触发，但须 `confirm:true` + 单份 .bak 备份** | 可回滚前提下的受控变更 |
| Q6 工具层语言 | JSON key / 错误码英文；message 中文（双语并存） | key 供程序消费，message 与库 i18n 现状一致 |
| Q7 命令口径 | 跨平台规范口径 = `tools/run-checks.py`；bat 为 Windows 等价主链 | 文档统一指向 run-checks.py，bat 保持不动 |

## 三、假设验证（memo H1-H7 → 阶段入口 spike）

| H | 内容 | 验证落点 |
|---|---|---|
| H6 | 生成器确定性（连跑零 diff） | Phase 1 Task 5 内置验证步骤 |
| H1 | REGISTRY 覆盖全部组件可作渲染工厂 | **Phase 2 前置 spike**：盘点 `allEntries()` vs 组件清单 |
| H4 | AssertionError 消息可回喂定位 | Phase 2 Task（UiVerifyTool）内置验证 |
| H2/H5 | 像素基线同机稳定 / headless 离屏渲染 | **Phase 2 前置 spike**（T4.2 之前） |
| H7 | 拆 Showcase 后门禁等价迁移 | **Phase 3 前置 spike**（T6.2 之前） |
| H3 | MiniJson 撑起 JSON-RPC 2.0 | **Phase 3 前置 spike**（mcp-server 开工前） |

## 四、整体开发流程（确认）

```
阶段启动
  └─ writing-plans 产出该阶段详细计划（文件级任务 + 完整代码 + 验证步骤）
  └─ 前置 spike 验证该阶段入口假设（上表），失败则回设计文档修订后再排
逐任务执行（subagent-driven-development，推荐）
  └─ 每任务：RED（先写失败测试/反向验证）→ GREEN（最小实现）→ REFACTOR → 提交
  └─ 任务间：requesting-code-review（严重问题阻塞进度）
  └─ 工具类/脚本类任务采用项目既有的"断言自检 + reverse-verify 反向红"模式
阶段收尾
  └─ all-gates.bat 全绿（build → run-checks → run-tests；视觉回归按需另跑 run-visual）
  └─ verification-before-completion：证据先行，命令输出留档
  └─ CHANGELOG.md [未发布] 登记 + progress.md 记录（含 selfCheck 证据与提交哈希，沿用现有格式）
  └─ finishing-a-development-branch：合并 feature/agent-ready-pN → main
```

- **分支策略**：每阶段一分支 `feature/agent-ready-p0..p3`；任务内小步提交；**回滚 = git**（工具层不自造撤销）
- **验收门禁矩阵**：Phase 1 = all-gates + `CatalogGen --verify` + git 索引干净；Phase 2 = all-gates + `--single` 秒级回路演示 + agent 类进 `--discover`；Phase 3 = all-gates + MCP 工具面本地联调记录 + Showcase 拆分后全门禁绿 + 渲染冒烟上线；Phase 4 = all-gates + 「schema→校验→渲染 PNG→SchemaRunner 开窗」端到端演示 + 新文档进 DocSnippetCheck
- **发版**：全部阶段完成后随下次版本发布（agent 包随 jar 首次面世；发版前跑 `mvn -Papi-diff compile`）

## 四点五、Phase 1 终审遗留（转入 Phase 2+）

- ① 4 个零文档组件补页（autocomplete/searchinput/circularprogress/segmented），补齐后将 tools/CatalogGen.java 的 KNOWN_DOC_GAPS 对应项移除——注意 --selfcheck 有 `docGap:true` 存在性断言，最后一项移除时该断言会红，属预期的强制人工介入；
- ② api-checklist.md 台账漂移（中频待补含已补页组件、SearchInput 未登记）；
- ③ bin/、build/ 是否补 .gitignore 的决策（现仅 *.class 覆盖 bin/，非 class 产物会显 untracked）；
- ④ run-checks.bat 新门禁项（[209][210]）的 javac 行补 `|| set /a FAILED+=1`（现为静默失败，继承 DocSnippetCheck 模式）；
- ⑤ all-gates.bat 头部中文 rem 被 cmd 误切 3 行噪声（改英文注释或前置 chcp 65001）。

## 四点六、Phase 2 终审遗留（转入 Phase 3+）

1. H1 三缺口：AstEllipsis/AstImage/AstMentions 无 Showcase Entry（F 批入册晚于 EXPECTED_COMPONENTS 冻结的纯遗漏）——补 3 个 Entry + 更新 EXPECTED_COMPONENTS + 修正 Showcase 头部过时计数注释（96/94 → 实际值）
2. UiVerifyTool 健壮性：读流线程化（令超时分支可达、防子进程挂起不关流）；--java 悬挂值给 usage 提示
3. UiRenderTool 健壮性：getConstructor() 替代 getDeclaredConstructor()（非 public 零参构造兜底）；最短构造并列选取稳定化；writeSnapshot 失败显式化（snapshotWritten:false 或省略路径）；resolve 与 CatalogTool 收敛为单份；EDT 上调用 render() 的防护；L1/L3 实例化时机统一（现 L1 在 EDT 外、L3 在 EDT 内）
4. run-checks.py：--single 分支循环体与 run_check_list 收敛；--junit --json 输出结构化结果；--all --json 的 idx 跨段连续化
5. 打包口径统一（pre-existing）：mvn package（Central 发布路径）会打入 demo 与 agent 而 package-jar.bat 排除两者——发布前须统一策略（Q2 由此定稿为"agent/demo 均不进发布产物"）
6. 文档措辞：CHANGELOG「210 项对账/214 全绿」并列易误读（补范围说明）；api-checklist 既有低优先缺口（EXCLUDED 内部件 5 件 + 布局族 7 件补页）
7. bat 中文 echo 的 GBK 控制台 mojibake（显示性、不影响退出码）——统一 chcp 65001 或英文标签的决策

## 四点七、Phase 3 终审遗留（转入 Phase 4+）

1. SelfCheckBase 的 protected luminance/contrastRatio 副本收敛（被 AstAlarmPanel/AstDescriptions/AstFloatField/AstGauge/AstStatistic/AstTree/AstTriStateCheckBox 七组件运行时引用，收敛需触组件路径——独立小批次）
2. 发版检查单补两项：SERVER_VERSION 常量与 pom 版本同步核验；javadoc jar 排除生效核验（mvn 环境下 `jar tf` 复查）
3. MCP v1 已知行为迁移意向：缺必填参数/未知短名改返回 -32602（现 -32603，README 已文档化）
4. Throttler 自检 wall-clock 时序敏感（已知偶发抖动，单独复跑即绿——若未来高频抖动再评估改虚拟时钟）

## 四点八、Phase 4 终审遗留（低优先，随发版/后续批次）

1. page-schema.md 补 trend 同款标注：crud 的 columns[].key 与 filters[].key 为"仅校验词汇，build 层不消费（无列↔筛选联动）"
2. page-schema.md exit code 表的 2 档补"--out 白名单拒绝"
3. PageSchema.unmodifiable() 私有方法名不副实（返回可变 LinkedHashSet），改名或注释
4. CHANGELOG Phase 4 条目"区块[统计卡/表格/表单/筛选/趋势]"中 trend 措辞（实为 kpi 项字段且 v1 仅校验）
5. validateFormNode 对 fields 非数组时不区分"类型错/缺失"（与 nav 错误索引精度同族）
6. W2 pngRender 根因解包 6 行与 UiRenderTool 重复（后续合并提取）

## 五、阶段范围与计划文件索引

| 阶段 | 范围（需求点） | 详细计划 |
|---|---|---|
| Phase 1（P0） | R1 R2 R3 | [2026-10-29-agent-ready-p0.md](2026-10-29-agent-ready-p0.md)（已产出） |
| Phase 2（P1） | R4 R5 R6 + spike H1/H2/H4/H5 | 阶段启动时产出 |
| Phase 3（P2） | R7 R8 R9 R10 + spike H3/H7 | 阶段启动时产出 |
| Phase 4（P3） | R11 R12 R19（PageSchema/SchemaRunner/ImpactTool/MCP 9 工具/-32602/luminance/文档） | [2026-10-30-agent-ready-p3.md](2026-10-30-agent-ready-p3.md)（已执行，all-gates 218 项全绿） |
