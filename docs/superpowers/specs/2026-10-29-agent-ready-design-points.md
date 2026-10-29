# Agent 化设计点登记与可实现性验证（设计稿）

- 日期：2026-10-29
- 状态：**设计点登记稿 / 未批准 / 未实施**。上承 [2026-10-29-agent-ready-memo.md](2026-10-29-agent-ready-memo.md)，
  下接（未来）正式 brainstorming design 文档。
- 本文档两部分：§1 技术栈基线确认 → §2 设计点登记（目标/效果/来源）→ §3 逐条可实现性验证
  （A 可直接实现 / B 需调整实现方式 / C 无法实现或代价过高）→ §4 结论汇总。
- 原则：参考项目的底层技术（浏览器 dev server、RSC 流式渲染、宿主容器、设计工具协议）不照搬；
  每条替代方案均对应本库已有代码能力。

## 1. 当前技术栈基线（已确认，证据在案）

| 维度 | 结论 | 证据 |
|---|---|---|
| 语言/字节码 | Java 8（`maven.compiler.release=8`，企业环境 JDK 8 直消费） | `pom.xml:47` |
| UI 框架 | Java Swing 全自绘组件（无 HTML/浏览器层） | `src/org/swelement/**`，71 组件 |
| 运行时依赖 | **零依赖**（发版 jar 无任何第三方库） | `pom.xml:51-60` 唯一依赖为 junit 4.13.2（test scope） |
| JSON 能力 | 自带双向：`MiniJson.parse(String)` + `MiniJson.write(Object)`（零依赖手写） | `src/org/swelement/framework/util/MiniJson.java:30,46` |
| JSON↔UI 先例 | `DynamicFormSchema.validate/fromJson/toJson`（validate 不抛异常，错误消息可回喂模型） | `src/org/swelement/ui/DynamicFormSchema.java`、`docs/framework/llm-form-schema.md` |
| 离屏渲染 | `ChartExportUtil.writePNG(JComponent, File, scale, bg)`（任意组件→PNG，EDT） | `src/org/swelement/framework/util/ChartExportUtil.java` |
| 视觉比对 | `tools/VisualBaselineCheck.java`：同机像素基线 + 容差 + `--refresh` | `run-visual.bat` |
| 自检体系 | 208 项 `selfCheck`（`java -ea` 子进程逐项执行）+ 动态发现 | `run-checks.bat`、`tools/run-checks.py --discover` |
| 静态分析先例 | `tools/CompositeBoundaryCheck.java` 已实现 src 全量 import 扫描 | run-checks.bat 第 [158] 项 |
| 无障碍基础 | 47 个源文件设置/使用 `AccessibleContext` | `grep AccessibleContext src` 计数 |
| headless 意识 | `BenchRunner`/`PrintUtil` 已探测 `GraphicsEnvironment.isHeadless()` 并有分支 | `framework/BenchRunner.java:93`、`framework/util/PrintUtil.java:301` |
| 示例注册表 | Showcase 为 Entry 驱动（`buildSection(Entry)`），示例与组件映射可提取 | `demo/ComponentShowcase.java:1335` |
| 工具链 | bat（Windows 主链）+ `tools/run-checks.py`（跨平台）+ CI（JDK 8 全量 ×2 平台，11/17/21 冒烟） | `.github/workflows/ci.yml` |
| MCP | 无（库内零 MCP/AI 依赖，LLM 在库外） | 全库检索仅假阳性一处 |

**验证过程中新确认的两项事实**（此前是备忘 H1/H3 的部分内容）：
- MiniJson 同时具备序列化与解析 → components.json 生成、工具结果输出、JSON-RPC 报文三件事零依赖全部可做（H3 的序列化侧已证实，协议层仍待实测）。
- Showcase 存在 Entry 驱动的示例组织 → H1"示例注册表可复用为渲染工厂"方向正确，覆盖度盘点仍待做（H1 保留）。

## 2. 设计点登记

### D1 组件清单即数据（catalog first）
- **设计目标**：全组件（含 API、示例、自检、截图入口）以单一机器可读文件描述，作为一切 Agent 工具的第一入口，杜绝模型臆造组件与 API。
- **期望效果**：Agent 一次读取即获得 71 组件的 FQCN/分类/文档路径/selfCheck 命令/截图路径；清单由生成器产出并进门禁，永不手工维护、永不漂移。
- **参考来源**：[shadcn/ui registry](https://www.shadcn-svelte.com/docs/registry/registry-json)（registry.json 平面清单，官方定位服务代码生成）；[Storybook componentsManifest](https://storybook.js.org/docs/ai/mcp/overview)（docs 工具依赖的组件清单）；[Figma Code Connect](https://help.figma.com/hc/en-us/articles/42495296821911-Code-Connect-and-MCP)（组件↔实现映射防幻觉）。

### D2 查询式组件知识工具（索引 / 详情 / 反查 / 影响面）
- **设计目标**：Agent 不靠全文检索源码获取组件知识，而靠结构化查询：按名查 API、按源文件反查受影响组件、按改动查影响面。
- **期望效果**：等效 Storybook MCP 的 `docs-list` / `docs-show` / `stories-find-by-component` / `stories-changed` 四类查询；token 省、命中准、无旧文档污染。
- **参考来源**：[Storybook MCP](https://storybook.js.org/docs/ai/mcp/overview)。

### D3 自检即验收回路（示例即文档 + self-healing loop）
- **设计目标**：Agent 生成的每个改动都能被机器验收：跑单组件自检拿结构化结果，失败消息直接回喂修复，形成无人介入的自愈回路。
- **期望效果**：等效 `test-run`（含可访问性——selfCheck 已内建 WCAG 对比度断言）+ `get-storybook-story-instructions`（生成规范的结构化下发）。
- **参考来源**：[Storybook MCP test-run](https://storybook.js.org/docs/ai/mcp/overview)；本项目 `SelfCheckBase` 体系。

### D4 结构化组件树快照 + 稳定引用（快照先于像素）
- **设计目标**：渲染反馈默认给模型**文本可解析**的组件树状态（类名/accessibleName/bounds/enabled/visible），像素图按需取，降低 token 与非确定性。
- **期望效果**：Agent 拿到的每个渲染结果都伴随一份可断言、可 diff 的结构化快照；节点带稳定树路径引用，可作断言目标与截图关注区定位。
- **参考来源**：[Playwright MCP snapshots](https://playwright.dev/mcp/snapshots)（无障碍树 + ref 优于截图/选择器）。

### D5 声明式页面 schema + 状态留宿主
- **设计目标**：模型只提交"页面应长什么样"的声明（封闭词汇表 JSON），校验通过后由库组装真实组件；运行期状态归组件实例所有，模型不持有、不直接操作状态。
- **期望效果**：模型获得"一句话→页面"能力而无任意代码执行权；等效 ChatGPT Apps 的 entities/actions/events 声明式能力清单与宿主托管状态。
- **参考来源**：[ChatGPT Apps SDK](https://agnost.ai/blog/openai-apps-sdk-technical-guide)；[Airbnb SDUI](https://medium.com/airbnb-engineering/a-deep-dive-into-airbnbs-server-driven-ui-system-842244c5f5)。

### D6 封闭词汇表 + UI 即工具结果
- **设计目标**：模型可表达的 UI 被约束在组件词汇表的合法组合内；工具调用的返回值直接就是可消费的 UI 表征（PNG + 快照）。
- **期望效果**：杜绝自由生成标记语言/臆造组件；每次 render 调用即产出"看得见"的结果，等效 generative UI 的"tool call→组件"绑定。
- **参考来源**：[Vercel AI SDK streamUI](https://ai-sdk.dev/docs/reference/ai-sdk-rsc/stream-ui)（tool↔组件绑定）。

### D7 严格校验优先于宽容降级
- **设计目标**：schema 校验失败必须显式拒绝并逐字段报错，绝不静默降级渲染占位组件。
- **期望效果**：模型错误在回路内暴露并自纠，而不是被降级掩盖后产出"看起来对"的错误 UI。
- **参考来源**：[Airbnb SDUI 宽容降级](https://medium.com/airbnb-engineering/a-deep-dive-into-airbnbs-server-driven-ui-system-842244c5f5)（**反向修正**：其宽容策略解决的是新旧客户端版本偏斜，本项目生产者是 LLM，策略须反转）；本项目 `DynamicFormSchema` 未知键拒绝已是此哲学。

### D8 生成 → 渲染 → 反馈闭环（离屏渲染替代 live preview）
- **设计目标**：Agent 每轮改动后能"看见"结果：渲染为 PNG + 快照 + 自检三通道反馈，grounded on 真实渲染而非模型想象。
- **期望效果**：等效 v0 的"生成→预览→反馈→迭代"回路与自查；等效 Vaadin Copilot 的"对真实运行状态做编辑"的 grounding。
- **参考来源**：[v0](https://vercel.com/blog/v0-app)（2025-08 起自带自查回路）；[Vaadin Copilot](https://vaadin.com/blog/introducing-vaadin-copilot)（观察运行中应用 + 热替换）。

### D9 权限分级：声明注解 + 服务端强制
- **设计目标**：工具面分三级——只读放行 / 写临时目录白名单 / 改库内状态需显式 confirm 且自动备份；注解仅做 UX 提示，强制一律在服务端代码层。
- **期望效果**：Agent 操作可控、可预期、可审计；杜绝"注解声明只读实际写文件"的越界。
- **参考来源**：[MCP tool annotations](https://blog.modelcontextprotocol.io/posts/2026-03-16-tool-annotations)（readOnlyHint/destructiveHint 四注解）；[注解非权限边界的实测](https://www.accessallgpt.com/research/mcp-tool-annotations-permission-boundary)。

### D10 错误即回路（validate-not-throw）
- **设计目标**：一切面向模型的校验接口不抛裸异常，返回逐项错误列表，消息可直接回喂下一轮。
- **期望效果**：模型自纠不需人工翻译错误；错误消息带字段定位（如 `fields[2] type 非法` 级别）。
- **参考来源**：[ChatGPT Apps schema 校验反馈](https://sunpeak.ai/blogs/chatgpt-apps-what-i-wish-i-knew)；本项目 `DynamicFormSchema.validate` 已生产验证。

### D11 执行与渲染隔离
- **设计目标**：验证类操作在独立子进程执行（崩溃不污染调用方）；渲染产物只写白名单临时目录，永不入库。
- **期望效果**：Agent 的任何渲染/验证操作对工作区零副作用；回滚天然由 git 承担，工具层不自造撤销。
- **参考来源**：[Playwright MCP 浏览器沙箱](https://playwright.dev/mcp/snapshots)（隔离的执行环境思想）；computer-use VM 隔离。

## 3. 逐条可实现性验证（基于 §1 技术栈基线）

结论分三类：**A** 可直接实现（现有能力足够）；**B** 需调整实现方式（目标等效，手段不同）；
**C** 技术上无法实现或代价过高（给折中方案与影响范围）。

### D1 — A 可直接实现
序列化用现成 `MiniJson.write`；数据源三处现成：`run-checks.bat` 清单（组件全集）、`docs/components/*.md`（API 表）、`ShowcaseSections`/Entry 注册表（分类与示例映射）。生成器形态完全复制 `tools/DocSnippetCheck.java` 的先例（default package 工具类、编译进 `out/`、挂 run-checks 门禁）。唯一注意：输出须确定性（键排序、无时间戳），否则门禁抖动（备忘 H6 保留）。

### D2 — B 需调整实现方式
**差异原因**：Storybook 的四类查询依赖 bundler 实时模块依赖图与 dev server；本项目无 dev server，也无运行中组件图。
**替代方案（等效）**：
- `docs-show`/`docs-list` → 读 `docs/components/<name>.md` + D1 清单元数据返回（零调整，这半边本身是 A）；
- `find-by-component` / `stories-changed`（源文件→使用方 / 改动影响面）→ 用**静态 import 扫描**构建映射：`tools/CompositeBoundaryCheck.java` 已实现同款技术（全量扫描 src 的 import 并做依赖判定），扩展为"类→引用它的类集合"反查即可。224 文件规模下静态扫描的完备性等同于实时依赖图（Swing 库无反射式 UI 依赖）。

### D3 — A 可直接实现
`test-run` ≈ 单组件 selfCheck 子进程执行 + 结果结构化捕获：`run-checks.bat`/`run-checks.py` 已是"逐项起 JVM"的既有模式，缺的只是 `--single`/`--json` 参数（备忘 T3）。可访问性维度 selfCheck 已内建（WCAG 对比度断言是 selfCheck 必含项，见设计规范）。`story-instructions` ≈ 把 `CONTRIBUTING.md` 四覆盖维度 + 组件设计规范提炼为工具可下发的结构化文本。失败回喂：assert 消息已带定位信息（fg/bg/位置标签），可拼装回喂（备忘 H4 待实测消息完备度，方向无风险）。

### D4 — A（快照本体）+ B（引用语义）
**快照本体 A**：JComponent 树递归遍历 + `AccessibleContext`（47 文件已覆盖）+ bounds/enabled/visible → `MiniJson.write` 输出。纯 JDK 能力，零新增依赖。
**引用语义 B**：**差异原因**：Playwright 的 ref 用于"对常驻运行中的页面二次操作"；本项目 Agent 不驱动运行中的 GUI，无常驻会话模型。**替代方案（等效）**：ref 语义调整为"快照内的稳定树路径"（如 `0/3/1` 索引路径），用途从"操作句柄"变为**断言目标 + 截图关注区定位**（按该节点 bounds 裁剪 PNG 给多模态模型）。断言定位能力等价；"实时交互驱动"超出本项目场景（离线生成回路），不追求、无损失。

### D5 — B（schema→页面构建）+ C（会话内实时事件回传）
**B 部分**：**差异原因**：Apps SDK 有宿主容器持有会话状态、以 action 事件增量驱动 UI；本项目是库不是宿主应用。**替代方案（等效）**：PageSchema 全量校验→fluent API 组装（`AstShellPage`/`AstCrudPage`/`AstKpiBoard` 的链式 API 现成）；状态天然留在组件实例（宿主 = 用户的 Swing 应用）；增量修改 = "改 schema→重建页面"（Showcase i18n 监听整体重建是既有先例）。
**C 部分**：长驻会话中"用户在页面上做了什么"实时回传模型（Apps 的 events）——在库内无宿主消息通道，实现需自建事件总线 + 反向通道，代价高且生成回路场景收益低。**折中**：事件走 JSONL 日志事后回放，或未来 MCP notification 通道（server→client 推送）。**影响范围**：仅损失"对话中实时感知用户操作"类场景，页面生成/迭代回路不受影响。

### D6 — A 可直接实现
封闭词汇表 = PageSchema 键白名单（`DynamicFormSchema` 已示范未知键拒绝的完整实现）。"UI 即工具结果" = render 工具返回 `{png 路径, 快照 JSON}` 作为工具 output。**差异说明**：streamUI 的"流式"是 web 实时性产物，桌面离屏渲染无"边流边渲染"需求，舍弃流式不损失目标效果（工具调用产出可消费 UI 表征）。

### D7 — A 可直接实现（对参考设计的主动修正）
SDUI 宽容降级解决"旧客户端 vs 新服务端"版本偏斜；本项目生产者（LLM）与消费者（同版本库）无版本偏斜，静默降级只会掩盖模型错误、破坏 D10 自纠回路。故采纳"严格拒绝 + 逐字段错误"，该策略已在 `DynamicFormSchema` 生产验证。保留 `schemaVersion` 字段以备未来演进。此项不新增任何实现负担。

### D8 — B（秒级离屏回路）+ C（常驻 live preview / 热替换）
**B 部分**：**差异原因**：v0 的 live preview 与 Vaadin Copilot 的热替换依赖 web dev server / JVM devmode；本项目零依赖 Java 8 下无热替换（HotSwap agent 类方案引入 Instrumentation 依赖，破坏零依赖，不采纳）。**替代方案（等效）**：改源码 → `javac` 单类重编（秒级）→ `ChartExportUtil.writePNG` 离屏渲染 → 快照/像素基线/多模态三通道反馈 → selfCheck。反馈延迟从"即时"变"秒级"，对 Agent 迭代回路无实质影响（Agent 每轮推理本身秒级以上）。**注意点**：对话框/弹层类组件（`AstDialog` 等需 owner window 的）无显示环境离屏渲染受限——`BenchRunner`/`PrintUtil` 已有 headless 探测分支先例，此类组件走"show 前状态截图"或保留有显示环境执行（CI windows/macos runner 有桌面会话）。
**C 部分**：v0 式常驻预览窗 + 逐帧刷新。**折中**：每轮生成新 PNG（带序号）供比对。**影响范围**：仅人类开发体验（无逐帧预览），回路正确性不受影响。

### D9 — A 可直接实现
注解是 MCP 层概念，但"服务端强制"原则在 T4 CLI 阶段即落地：工具级权限常量（只读/写白名单/需 confirm）+ 输出路径白名单校验（Java 8 IO 全套可做）+ 改库内状态前自动备份（复制 `.bak`，VisualBaselineCheck `--refresh` 场景）。MCP 阶段照搬注解做 UX 提示，强制仍留代码层。零新增依赖。

### D10 — A 可直接实现
`DynamicFormSchema.validate` 已是生产验证的同款（错误带字段索引与原因；`MiniJson` 语法错误带 行:列 定位）。推广为 PageSchema 校验器与 `UiVerifyTool` 结果结构 `{ok, failures[], hint}` 的统一约定即可。零新增依赖。

### D11 — A 可直接实现
子进程隔离 = `run-checks` 逐项起 JVM 的既有模式（`UiVerifyTool` 直接复用）；渲染隔离 = 输出路径白名单（仅 `java.io.tmpdir` 或显式指定且已存在的目录）。回滚交 git（工作流层面，AGENTS.md 已有 worktree 约定），工具层零副作用。零新增依赖。

## 4. 结论汇总

| 设计点 | 结论 | 关键替代/折中 |
|---|---|---|
| D1 组件清单即数据 | **A** | — |
| D2 查询式知识工具 | **B** | import 静态扫描替代 dev-server 依赖图（复用 CompositeBoundaryCheck 技术） |
| D3 自检即验收回路 | **A** | — |
| D4 结构化快照+引用 | **A** 本体 / **B** 引用 | ref 语义改为快照内树路径（断言+截图定位），非交互句柄 |
| D5 声明式页面+宿主状态 | **B** 构建 / **C** 事件回传 | 全量校验+重建替代增量事件；事件折中 JSONL 回放/未来 MCP notification |
| D6 封闭词汇表+UI即结果 | **A** | 舍弃流式（对本场景无意义） |
| D7 严格校验优于降级 | **A** | 对 SDUI 的主动策略反转，理由如 §3 |
| D8 渲染反馈闭环 | **B** 回路 / **C** live preview | 秒级"重编+离屏 PNG"替代热替换；对话框类组件走 headless 分支 |
| D9 权限分级+服务端强制 | **A** | — |
| D10 错误即回路 | **A** | — |
| D11 执行与渲染隔离 | **A** | — |

**C 类合计两处，均为参考项目"宿主/热替换"能力的边界外推，不影响核心回路**：
1. 会话内实时 UI 事件回传模型（D5 局部）——折中后损失实时性，生成回路不受影响；
2. 常驻 live preview / 热替换（D8 局部）——折中后损失逐帧预览体验，回路正确性不受影响。

**全量结论**：11 项设计点中 8 项（D1/D3/D6/D7/D9/D10/D11 + D4 本体）在 Java 8 + Swing + 零依赖栈下
可直接实现且无需引入任何新依赖；3 项（D2/D5/D8）以静态扫描、全量重建、秒级离屏回路的方式等效达成；
仅 2 处局部能力（实时事件回传、热替换预览）无等效实现，折中方案影响范围限于体验而非正确性。

## 5. 全流程推演与调整项（2026-10-29 补充）

推演四条链路：A（Agent 消费库开发页面）、B（Agent 开发库本身，走 Superpowers 工作流）、
C（一句话→可运行应用端到端）、D（MCP 工具面运维）。结论：**四条链路均可走通**，发现 6 处需调整、
2 项新增建议。推演中新证实的代码事实：Showcase 的 `REGISTRY`
（`LinkedHashMap<分类, List<Entry>>`，Entry 含 `Supplier<JComponent> factory` 与 codeSample，
包级可见、带 `allEntries()`/`findEntry()` 访问器，ComponentShowcase.java:285,329,356,366）
结构完整可复用——memo H1"示例注册表可复用"进一步证实，仅覆盖度盘点待做。

### 5.1 需要调整的 6 处

| # | 流程场景 | 冲突/缺口 | 调整方案 |
|---|---|---|---|
| A1 | A+C：UiRenderTool 需要示例工厂 | 注册表在 demo 包，`package-jar.bat:41,72-73` 把 demo 类排除出 jar 并做验收断言——发布形态下工具无示例可用 | 渲染工厂分三层：**L1 反射零参构造**（全组件可用含 jar；设计规范"零参构造即推荐布局"背书）＋ **L2 PageSchema 构建**（聚合三件套）＋ **L3 完整示例注册表**（仅开发环境 `-cp out`，复用 REGISTRY）。工具按环境降级选择工厂层 |
| A2 | B：T6 拆 Showcase 与 T4 渲染工具 | 示例注册表抽取本来就是拆 Showcase 的第一步，原 T6 描述未识别该顺序依赖 | T6 重排：第一步先抽"示例工厂注册表"（agent 可复用、可独立测试），之后再拆分类页面文件 |
| A3 | B：catalog 生成 | 若 components.json 复制 API 表/代码片段全文，与 docs md 形成双源（本项目 CodeWiki 老坑） | D1 补内容纪律：**只存路径引用**（文档路径、截图路径、REGISTRY Entry 名、selfCheck 命令），内容一律回源读取 |
| A4 | B：agent 工具文档落点 | 新建 `docs/agent/` 不在 `DocSnippetCheck` 扫描范围（仅 components/framework/README），失去示例真编译门禁 | agent 工具文档放 `docs/framework/`（天然进门禁）；确需独立目录则须同步扩 DocSnippetCheck 扫描清单 |
| A5 | B：新组件入库 | 四覆盖（selfCheck+文档页+README+Showcase）+ run-checks.bat 清单 = **5 个手工触点**，Agent 漏一即漂移 | CatalogGen 从"生成器"升级为"生成+**校验**"：逐组件验证四覆盖完整性，缺一即门禁失败（把 CONTRIBUTING 人规变机器门禁）；`run-checks.py --discover` 增 `--fix` 输出清单补丁 |
| A6 | D：MCP 运维 | `.agent-logs/` 无滚动策略会无限增长；基线 `.bak` 会累积 | T5 补：日志按天分文件、默认保留 7 天；`.bak` 单份覆盖 |

### 5.2 新增建议 2 项

- **N1 SchemaRunner 入口**（链路 C 收尾缺口）：`java -cp swing-element-ui.jar org.swelement.agent.SchemaRunner
  page.json` 直接开窗展示。没有它，"一句话→页面"止步于 PNG，无法向最终用户交付可运行物。
  归入 T7 范围；实现上只是 PageSchema→fluent API 组装 + JFrame 展示的薄壳。
- **N2 渲染冒烟门禁**（链路 B 的 UI 回归空白）：`ComponentShowcase --selfcheck` 已无头构建全部示例面板
  并离屏绘制，但只验证"不炸"；补**每面板非空像素断言**即成全组件渲染冒烟门禁。填补"改主题/基类后
  UI 层无自动化回归"的空白（现有像素基线仅 18 个静态组件）；与 D2 影响面联动即"改 X → 渲染受影响
  组件全部冒烟"。成本极低（扩展现有检查）。

### 5.3 走通的部分（依据）

- 链路 B 与现有 Superpowers 工作流、all-gates、`--discover` 防漏机制完全兼容，无结构性阻塞；
  新增 agent 包的工具类带 selfCheck 即自动纳入动态发现与 CI（`ci.yml` 跑 `run-checks.py --all`）。
- 链路 D 无并发问题：MCP server 单实例串行处理，Swing EDT 本身单线程，天然匹配（记录为约束而非问题）。
- Q2（agent 包是否进 jar）由此得出**推荐方向**：进——`package-jar.bat` 按 `src/**` 打包默认会包含
  `org.swelement.agent`（验收断言只拦 Test/demo 类，不冲突），工具类零依赖且可带 selfCheck；
  `mcp-server/`（独立目录）与 `tools/`（default package，不在 src）天然不进 jar。
- D9 权限分级在链路 D 的具体化：只读=目录/清单/快照查询；写白名单=render 出 PNG（L1/L2/L3 工厂
  均无库内写）；需 confirm=基线刷新（`.bak` 单份）。三级与三条链路无交叉冲突。
