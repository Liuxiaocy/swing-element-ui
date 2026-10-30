# Agent-Ready Phase 3（P2：MCP server + Showcase 拆分 + 质量收敛）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建成 stdio MCP server（权限分级+JSONL 日志）、Showcase 按分类拆分并补三缺口、assertContrast 收敛、渲染冒烟门禁，清偿 Phase 2 终审遗留（四点六 #1-#5）。

**Architecture:** mcp-server/ 独立目录（不进 jar、不进 src 门禁域，自带 build+挂 [215] 门禁项）；Showcase 拆分=reg() 调用组按八分类外移、门禁等价；其余为库内小收敛。

**Tech Stack:** Java 8 / 零依赖 / MiniJson（H3 spike 已实证 JSON-RPC 2.0 往返 OK，数字一律 Double）/ Python 3。

**Spec:** master plan（R7-R10 + §四点六 #1-#5）、design-points（D9 权限/D11 隔离/A6 日志滚动）。

**分支:** `feature/agent-ready-p2`（自 main e542bd3 切出）

**Spike 结论（2026-10-30）:** H3 ✓（RpcProbe 往返绿）；MCP stdio=换行分帧 JSON；H7 验证并入 Task 3（三门禁等价）。

## Global Constraints

- 零新增依赖（mcp-server 仅用 java.* + org.swelement.*[经 -cp out 引用]）
- MCP 工具面 v1 **不暴露任何 destructive 工具**（基线刷新保留 CLI 专属）；render 一律落白名单目录（server 端拒绝 args.out，强制 UiRenderTool 默认 tmpdir——双保险）
- Showcase 拆分行为等价：[76] ComponentShowcase --selfcheck、[173] ShowcaseSections、[174] SampleCodeCheck 三门禁 + 全量必须保持绿
- 每波次任务验证实跑留证；提交 `type(scope): 中文描述`

---

### Task 1: 质量收敛批（R9 + R10 + 四点六#6 前半）

**Files:**
- Modify `src/org/swelement/core/SelfCheckBase.java:21,34`、`src/org/swelement/framework/AstAbstractComponent.java:325,341`（assertContrast 两处重载改委托 `ElementTheme.assertContrast` public static——先 grep 核对参数签名兼容，保留 protected 签名不动调用方）
- Modify `src/org/swelement/demo/ComponentShowcase.java`（--selfcheck 离屏绘制循环，约 9338-9349 行区域）：每面板加**非空像素断言**（采样网格统计与背景色不同的像素数 >100，阈值口径同 VisualBaselineCheck 空渲染闸门；失败消息含 Entry 名）
- Modify `CHANGELOG.md`（"210 项对账/214 全绿"并列处补一句"对账时点为 T6（210 项），门禁挂载后为 214 项"）

- [ ] 1.1 assertContrast 委托改造 → 跑 5 个代表性组件自检（AstButton/AstSelect/AstTable/AstChart/ThemeManager）绿 → 全量编译 → commit `refactor(core): assertContrast 收敛为 ElementTheme 单实现（SelfCheckBase/AstAbstractComponent 委托）`
- [ ] 1.2 渲染冒烟断言 → `java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck` 绿（新断言对 126 面板全部生效，若抓出真实空渲染面板→如实报告分类，不要放宽阈值掩盖）→ commit `feat(demo): Showcase 自检增每面板非空像素断言（渲染冒烟门禁 R10）`
- [ ] 1.3 CHANGELOG 措辞 → commit `docs: CHANGELOG 补 210/214 计数口径说明`

### Task 2: 工具健壮性批（四点六 #2/#3/#4）

**Files:** `src/org/swelement/agent/UiVerifyTool.java`、`src/org/swelement/agent/UiRenderTool.java`（+ 可能把 resolve 提为包内共享类 `src/org/swelement/agent/CatalogRef.java`——两工具收敛单份）、`tools/run-checks.py`

- [ ] 2.1 UiVerifyTool：读流转后台线程（消费 stdout 防子进程挂起阻塞 readLine）、waitFor 主导超时（超时可达 + finally destroy）、--java 悬挂值给 usage 提示 exit 2。验证：正常绿/红不变 + 构造一个 sleep 长输出子进程（如 `--java` 指向 ping 或临时 java 程序，或用 `cmd /c ping` 等价物）实测 TIMEOUT 路径 exit 语义 → commit
- [ ] 2.2 UiRenderTool：getDeclaredConstructor→getConstructor；最短构造并列时按"参数类型名拼接"排序稳定化；writeSnapshot 失败时结果加 `snapshotWritten:false` 并省略 snapshot 路径；resolve 提取 CatalogRef 共享（CatalogTool 同步改）；render() 加 `SwingUtilities.isEventDispatchThread()` 防护（EDT 上调用抛 IllegalStateException 结构化）；L1 实例化时机统一到 EDT 外、L3 工厂保持 EDT 内并在 javadoc 说明理由 → 各 selfCheck 绿 + 快照/渲染回归三跑 → commit
- [ ] 2.3 run-checks.py：single 分支循环体收敛进 run_check_list（或小助手）；--junit --json 输出 `[{idx,cmd,status,elapsed_ms}]`（单元素，cmd=JUnitCore 命令）；--all --json 的 idx 跨段连续（偏移量传递）→ 三组合验证 + 四模式回归 → commit
- 提交信息：`fix(agent): UiVerifyTool 读流线程化与超时可达`、`refactor(agent): UiRenderTool 构造/快照/共享解析收敛与 EDT 防护`、`refactor(tools): run-checks.py 输出收敛与 idx 连续化`

### Task 3: Showcase 拆分 + 三缺口（R8 + 四点六#1，H7 门禁等价）

**Files:**
- Create `src/org/swelement/demo/showcase/` 包：按八分类（实际分类键以 REGISTRY 分类为准）每类一个注册类（如 `FormPages`/`DataDisplayPages`/`NavPages`/`FeedbackPages`/`ChartPages`/`LayoutPages`/`AggregatePages`/`OtherPages`，各含 `static void register()`，内容=原 ComponentShowcase 内该分类的 reg() 调用块**原样搬移**）
- Modify `src/org/swelement/demo/ComponentShowcase.java`：reg() 调用块移除，改为 buildRegistry 顺序调用各分类 register()；静态工具方法（vstack/row/section 等）被各分类页用到时 → 移到 `showcase/ShowcaseKit.java` 公共类
- Modify EXPECTED_COMPONENTS：补 AstEllipsis/AstImage/AstMentions 三项 + 各自新增 reg() 条目（示例面板按组件公共 API 写最小诚实示例，风格仿相邻条目）；修正文件头过时计数注释（96/94 → 实际值）
- 门禁等价（H7）：[76]/[173]/[174] 三项 + `--single org.swelement.demo.ComponentShowcase` 全绿 + 全量 214

- [ ] 3.1 拆分搬移（零行为变化）→ 三门禁绿 → commit `refactor(demo): Showcase 按分类拆分至 showcase 包（Agent 定位粒度）`
- [ ] 3.2 三缺口补 Entry + EXPECTED → 三门禁绿 + 新 Entry 出现在 `--example ellipsis` 等渲染中 → commit `feat(demo): 补 Ellipsis/Image/Mentions 三缺口示例（H1 清偿）`

### Task 4: MCP server + 打包口径（R7 + 四点六#5）

**Files:**
- Create `mcp-server/src/org/swelement/mcp/McpServer.java`（约 260 行，核心骨架如下）+ `mcp-server/build-mcp.bat`（javac -cp ..\out -d classes，JDK8 回退链同 UiVerifyTool）+ `mcp-server/README.md`（用法/工具清单/权限模型）
- Modify `pom.xml`（compiler 与 source 两插件加 excludes：org/swelement/demo/** 与 org/swelement/agent/**——发布物与 package-jar 口径统一）
- Modify `run-checks.bat`（追加 [215]：编译 mcp-server + 跑 `--selfcheck`，分母 214→215）

**McpServer 核心契约：**
- 传输：stdin 每行一个 JSON-RPC 2.0 请求（UTF-8），stdout 每行一个响应（MiniJson.write 单行）；notifications（无 id）不回包
- methods：`initialize`→{protocolVersion:"2025-06-18",capabilities:{tools:{}},serverInfo:{name:"swing-element-ui",version:从 pom 或常量}}；`notifications/initialized`→静默；`ping`→{}；`tools/list`→7 工具清单（name/description/inputSchema[最小 JSON Schema]）；`tools/call`→dispatch
- 7 工具（全部映射既有四件套，无新逻辑）：list_components{layer?}/show_component{name}/theme_tokens{theme:"light"|"dark"}/contrast{fg,bg}/render{target,w?,h?,theme?,scale?}[**拒绝 out 参数**，走 UiRenderTool 默认 tmpdir]/example{name}/verify{fqcn}
- 工具注册表每项带 tier 标注（read_only / tmp_write）；server 端强制：tmp_write 工具的参数白名单不含 out/path 类键；未知 method→JSON-RPC error -32601；工具异常→error{code:-32603,data:{message,hint}}（validate-not-throw）
- 日志：`.agent-logs/mcp-YYYYMMDD.jsonl` 每调用一行 {ts,id,tool,ok,ms,err?}；启动时清理 >7 天旧文件
- `--selfcheck`：JSON-RPC 往返（initialize/tools/list/contrast 调用各断言）+ 注册表 tier 完整性 + 日志写入/清理路径可测

```java
// 骨架（完整实现按上述契约展开）
public final class McpServer {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        LogRotator.purgeOld(7);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintStream out = new PrintStream(System.out, true, "UTF-8");
        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String resp = dispatch(line);          // null=notification 无响应
            if (resp != null) { out.println(resp); out.flush(); }
        }
    }
    static String dispatch(String line) { /* MiniJson.parse → id/method/params → 路由 → MiniJson.write */ }
}
```

- [ ] 4.1 McpServer + build-mcp.bat + README → --selfcheck 绿 + 端到端冒烟（printf 两行请求管进 stdin，断言响应 JSON 可解析且工具结果正确，Windows 下用 `cmd //c` 或临时文件重定向）→ commit `feat(mcp): stdio MCP server——7 工具映射四件套，权限分级与 JSONL 日志`
- [ ] 4.2 pom excludes → `mvn -q compile`（或 javadoc 烧缓存可跳）验证编译过 + `mvn -q package -DskipTests` 产物 jar 无 demo/agent 类（有 mvn 则跑，无 mvn 环境如实报告跳过并给手工核验命令）→ commit `build(pom): 发布物排除 demo 与 agent 包（与 package-jar 口径统一）`
- [ ] 4.3 run-checks.bat [215] 挂载（分母 214→215 批量替换照 Phase 1/2 模式）→ 全量 215 绿 → commit `feat(gates): run-checks 挂载 McpServer 编译与自检（214→215 项）`

### Task 5: 阶段收尾

- [ ] 5.1 `cmd //c all-gates.bat` 三段全绿（build 编译 src 含 showcase 包；run-checks 215；JUnit）
- [ ] 5.2 CHANGELOG [未发布] + **根 progress.md**（注意：仓库根 progress.md，非 SDD 账本）登记，含全部提交哈希与门禁证据
- [ ] 5.3 commit `docs(changelog): Agent-Ready Phase 3 登记（all-gates 215 项全绿）`（合并交收尾流程）

## Self-Review 记录

- 覆盖：R7=T4.1、R8=T3.1、R9=T1.1、R10=T1.2、四点六#1=T3.2、#2/#3/#4=T2、#5=T4.2、#6=T1.3（后半"api-checklist 低优先补页"留 Phase 4——EXCLUDED 内部件补页非本阶段必要）；#7 GBK mojibake **裁定不改**（显示性、UTF-8 终端正常，避免 214 项标签大 diff）
- 接口一致：MCP 工具名与四件套 CLI 参数语义一一对应；CatalogRef 收敛后两工具共用
- H7 等价验收在 T3 显式三门禁+全量；mcp-server 不进 src → 不进 build.bat → 由 [215] 自带编译闭环
