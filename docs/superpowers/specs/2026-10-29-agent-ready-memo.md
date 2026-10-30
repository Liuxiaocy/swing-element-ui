# Agent 化改进备忘（预设计稿）

- 日期：2026-10-29
- 状态：**备忘 / 未批准 / 未排期**。本文只记录分析结论、待确认问题、待验证假设与后续方向，
  不构成实施计划；进入实施前应按 AGENTS.md 工作流先走 brainstorming 产出正式 design 文档。
- 来源：2026-10-29 全库分析（三路探索：代码结构 / 测试与工具链 / 文档体系）+ 外部框架调研
  （shadcn registry、Storybook MCP、Playwright MCP、Figma Code Connect、ChatGPT Apps SDK、
  Vercel AI SDK generative UI、Airbnb SDUI、v0、Vaadin Copilot、MCP tool annotations）。

## 一、已确认的现状结论（证据要点）

1. 库已具备 Agent 友好资产，但分散未成体系：
   - LLM 表单回路：`src/org/swelement/ui/DynamicFormSchema.java` +
     `framework/util/MiniJson.java` + `docs/framework/llm-form-schema.md`
     （validate 不抛异常、错误消息可直接回喂模型自纠——业界同款模式）
   - 208 项 selfCheck 自检体系（`run-checks.bat` 清单 + `tools/run-checks.py --discover` 动态发现）
   - 离屏渲染三处实现：`framework/util/ChartExportUtil.java`（任意组件→PNG）、
     `tools/DocScreenshotGen.java`、`tools/VisualBaselineCheck.java`（像素基线 + 容差 + --refresh）
   - 主题 token 导出：`core/theme/ThemeTokenExporter.java`（Figma Tokens JSON）
   - 文档防漂移门禁：`tools/DocSnippetCheck.java`（文档代码块真编译）
2. 信息陷阱（对 Agent 检索有害，属最高优先清障项）：
   - `CodeWiki.md`（1085 行，停更 2026-09-22，仅覆盖 15 组件）与 `docs/components.md`
     （1478 行旧快照）仍在库内，与现行 `docs/components/*.md`（114 篇、有编译级校验）混杂
   - 自检计数口径四处不一：`README.md:48`=168 / `CONTRIBUTING.md:21`=195 /
     `all-gates.bat` 头注释=183 / `run-checks.bat` 实际=208
   - `setup-idea.bat` 第 7-9 行（`\b`→退格）、34-35 行（`\r` 被吃，`resources` 拼错）转义损坏
   - 构建产物入库：`target/`（13 文件含 jar）、`manual-deploy/`（24 个签名二进制）、
     `out26/`（4 文件，`.gitignore` 的 `out/` 规则不匹配它）、`bin/`（203 class）、`build/tmp/`（死目录）
3. 结构与命名负担：
   - `demo/ComponentShowcase.java` 单文件 9815 行（Agent 定位示例的命中粒度太粗）
   - selfCheck 内嵌组件类尾（AstButton 约 460 行，占全文件约 30%）
   - `assertContrast` 三份定义：`core/SelfCheckBase.java:21,34`、
     `framework/AstAbstractComponent.java:325,341`、`core/ElementTheme.java:412,431`
   - `ui/` 120 文件平铺；两种 setter 风格与两种事件模式的约定分散在三处文档
4. 工具链缺口：`tools/run-checks.py` 无 `--single`、无 JSON 输出；无机器可读组件目录；
   无统一渲染/验证工具门面；无 MCP 层。

## 二、待办方向（T1–T7，均未实施、未排期）

| # | 方向 | 涉及位置（预估） | 风险 |
|---|---|---|---|
| T1 | 清障与可信化：删/归档旧快照、计数口径收敛为"脚本动态计数"、修 setup-idea.bat、产物出库+补 ignore | `CodeWiki.md`、`docs/components.md`、`README.md`、`CONTRIBUTING.md`、`all-gates.bat`、`setup-idea.bat`、`.gitignore` | 极低 |
| T2 | 机器可读索引：CatalogGen 生成 `docs/generated/components.json` + `tokens-light/dark.json`，挂 run-checks 门禁防漂移 | 新增 `tools/CatalogGen.java`；产物 `docs/generated/` | 低 |
| T3 | 单项快速验证：`run-checks.py` 加 `--single <FQCN>` 与 `--json`（逐项结构化结果） | `tools/run-checks.py` | 低 |
| T4 | Agent 工具门面（纯新增包，不碰现有 API）：UiRenderTool / UiVerifyTool / CatalogTool / ThemeTool，各带 main 入口 | 新增 `src/org/swelement/agent/` | 低 |
| T5 | MCP server 与可控性：独立 `mcp-server/` 目录；权限三级（只读放行 / 写临时目录白名单 / 改库内状态需 confirm+备份）；JSONL 操作日志 `.agent-logs/`；回滚走 git 分支/worktree | 新增 `mcp-server/` | 中 |
| T6 | 结构微调：Showcase 按八分类拆 `demo/showcase/`；assertContrast 收敛为 ElementTheme 单实现；`ui/` 不物理分包（用 components.json 的 category 做逻辑分类）；大文件守"触碰即拆" | `demo/ComponentShowcase.java`、三处 assertContrast | 中 |
| T7 | 声明式页面 Schema：PageSchema（JSON → AstShellPage/AstCrudPage/AstKpiBoard），沿用 DynamicFormSchema 的可回喂错误消息设计与封闭词汇表策略 | 新增 `composite/PageSchema.java` 等 | 中高 |

优先级共识（上次讨论）：P0 = T1+T2；P1 = T3+T4（先 render/verify 两工具）；P2 = T5+T6 拆 Showcase；P3 = T7。

## 三、待确认的问题（需维护者拍板）

- Q1：`CodeWiki.md` 与 `docs/components.md` 直接删除还是移入 `docs/archive/`？
  （删除需同步 `README.md`、`docs/sidebar.md`、`docs/home.md` 引用，DocSnippetCheck 会校验死链）
- Q2：T4 的 `org.swelement.agent` 包是否进发版 jar？（`package-jar.bat` 现排除 demo；
  agent 工具类是排除还是作为库的正式能力发布——影响 Maven 产物与"零依赖"叙事）
- Q3：MCP server 宿主形态：纯 Java 8 + MiniJson 手写 stdio JSON-RPC（零依赖、与库同构，工量大），
  还是允许引第三方 MCP SDK（省工但破坏零依赖，需另立 module）？
- Q4：T7 PageSchema 范围：只覆盖聚合组件三件套，还是基础件任意组合？
  （业界先例均为封闭词汇表；开放组合的 schema 复杂度指数上升）
- Q5：视觉基线 `--refresh` 这类"改库内状态"操作是否允许 Agent 触发（即便带 confirm），
  还是保留为人工专属？
- Q6：agent 工具层（错误消息/日志/JSON 字段名）用中文还是英文？
  （库内注释中文为主；面向模型消费，英文 key + 中文 message 的混合方案待定）
- Q7：双托管源（gitee origin + github 镜像）下，agent 工具文档中的命令与 CI 入口以哪侧为准？

## 四、待验证的假设（实施前需实验证实）

- H1：`ComponentShowcase --selfcheck` 的示例注册表可直接复用为 render 工具的组件工厂——
  需确认注册表覆盖全部 71 组件、可无头构造（`java.awt.headless` 边界）。
- H2：VisualBaselineCheck 像素比对在 Agent 回路中默认同机同 JDK 前提下稳定（跨机不可用是既定口径）。
- H3：MiniJson 能力足以支撑 JSON-RPC 2.0 报文（数字精度、错误定位、嵌套深度）——协议结构简单，未实测。
- H4：进程内执行 selfCheck 并捕获 AssertionError 时，消息（现带 fg/bg/位置标签）足以拼出可回喂的失败定位。
- H5：无显示环境（CI/Linux 无 X）下离屏 BufferedImage 渲染链路可用
  （DocScreenshotGen 已在 CI 跑，预期成立；需确认 CI runner 是否真无显示）。
- H6：`docs/generated/*.json` 生成器可做到确定性输出（稳定排序、无时间戳），进门禁不抖。
- H7：拆分 ComponentShowcase 后 `SampleCodeCheck`（示例编译级校验）与 Showcase demo 矩阵门禁可等价迁移。

## 五、外部调研要点（2026-10-29 检索，详见当轮讨论输出）

| 框架 | 核心设计 | 对本库的映射 |
|---|---|---|
| shadcn/ui registry | `registry.json`/`registry-item.json` 平面 JSON 组件清单（files/deps/registryDependencies），官方定位即服务代码生成与分发 | T2 components.json 的直接同构物 |
| Storybook MCP | addon-mcp 暴露 docs-show（props+stories）、stories-find-by-component（源文件→story 反向依赖图）、stories-changed（改动影响面）、test-run（含 a11y）→ self-healing loop；依赖 componentsManifest | T2+T3+T4 的整体形态参照；selfCheck≈story+test |
| Playwright MCP | 无障碍树文本快照 + ref 引用替代选择器/截图（省 token、确定性）；截图模式仅作补充 | T4 render 工具应同时产出"组件树结构化快照"，PNG 按需 |
| Figma Code Connect + MCP | 设计组件↔实现代码片段映射，agent 生成代码用真实组件而非臆造 | T2 目录必须含 FQCN+文档路径+示例，防幻觉 |
| ChatGPT Apps SDK | apps schema 声明式 manifest（entities/actions/events）；宿主容器托管状态；校验错误回喂 | T7 PageSchema 的状态归属与错误回路参照 |
| Vercel AI SDK generative UI | tool call ↔ 组件绑定，工具结果即 UI（RSC 流式） | UI 即工具结果；词汇表封闭在工具定义里 |
| Airbnb SDUI / FastUI | 服务端 JSON 组件树（section/判别联合）+ 客户端渲染注册表；schema 即契约，未知节点宽容降级 | T7 的 schema 分层与版本化参照 |
| v0 | 生成→live preview→（截图/文案）反馈→迭代；2025-08 起自带自查回路 | T4+T5 合起来即本库的"穷人版 v0 回路" |
| Vaadin Copilot | AI 观察**运行中应用**的 UI 层级，改源码+热替换（grounded on live app） | 长期方向：对运行中 Swing 实例做检视（远期，未列入 T 清单） |
| MCP tool annotations | readOnlyHint/destructiveHint/idempotentHint/openWorldHint 四注解；**是声明不是安全边界**（已实测注解可绕过） | T5 权限分级要做服务端强制，注解只做 UX 提示 |

## 六、通用模式与规避项

模式：清单优先（catalog first）｜示例即工具（可运行示例+自检=Agent 的文档与验收）｜
结构化快照先于像素｜错误即回路（validate-not-throw）｜权限分级+服务端强制｜执行隔离（临时目录）｜回滚靠 git。

规避：注解当权限边界｜开放词汇表 schema（未知键必须拒绝）｜像素基线跨机比较｜
文档双源漂移｜目录/清单手工维护（必须生成+门禁）｜渲染产物入库｜MCP 暴露任意 shell。

## 七、与现有工作流的衔接

- T1 属可直接执行的小任务；T4/T5/T7 进入实施前按 AGENTS.md 先 brainstorming 产出正式
  `YYYY-MM-DD-*-design.md`（本文件即其前身素材）。
- 每项改动完成后须过 all-gates（build → run-checks → run-tests）；T2/T3 需同步更新
  `run-checks.bat` 清单与 `tools/run-checks.py --discover` 的口径。
