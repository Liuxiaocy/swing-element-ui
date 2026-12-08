# swing-element-ui MCP Server

stdio MCP（Model Context Protocol）server——把本仓库的 agent 工具集
（`CatalogTool` / `ThemeTool` / `UiRenderTool` / `UiVerifyTool` / `ImpactTool`，
以及 `PageSchema`×`SchemaRunner` 的页面预检链路）以 9 个 MCP 工具的形式
暴露给 LLM 客户端（ZCode / Claude 等）。server 本体是**薄壳映射**：JSON-RPC 分帧、
参数白名单与日志在此，全部业务逻辑仍在上述工具的单份实现里。

## 构建

```bat
cd mcp-server
build-mcp.bat
```

JDK8 回退链（与 `UiVerifyTool.defaultJava` / run-checks 门禁一致）：
`JAVA8_HOME` → `JAVA8` → `JAVA_HOME`（须为 JDK 8）→ `%ProgramFiles%\Java\jdk1.8*`（也扫 `%ProgramFiles(x86)%`）→ PATH（由 `tools/jdk8.bat` 统一实现）。
产物：`mcp-server\classes`。

**前置条件**：仓库根的 `build.bat` 需先跑过一次（或任何填充 `out\` 的门禁，如
run-checks.bat）——`out\` 是 gitignored 的预填充产物，全新克隆为空。build-mcp.bat 只
编译 mcp-server 自身并把 agent 工具集（含 `ImpactTool` / `SchemaRunner` / `PageSchema`）
刷进 `..\out`，不复制 build.bat 的完整源集（工具集依赖 core/framework/demo 类）；
检测到 `..\out\org\swelement` 缺失时会提示先跑 build.bat 并以 exit 2 退出。

## 启动与冒烟

**须从仓库根启动**（组件目录 `docs/generated/components.json` 与 verify 子进程的
`-cp out` 都按当前目录解析；`contrast` 等纯计算工具无此依赖）：

```bat
java -cp "out;mcp-server\classes" org.swelement.mcp.McpServer            :: stdio 服务
java -ea -cp "out;mcp-server\classes" org.swelement.mcp.McpServer --selfcheck
```

冒烟（三请求逐行进 stdin，每行回一个 JSON 响应：tools/list 应 9 工具、
page_preview 合法样例 ok、缺参 contrast 回 -32602）：

```bat
(echo {"jsonrpc":"2.0","id":1,"method":"tools/list"}
 echo {"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"page_preview","arguments":{"schema":"{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}"}}}
 echo {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"contrast","arguments":{"bg":"#ffffff"}}}
) | java -cp "out;mcp-server\classes" org.swelement.mcp.McpServer
```

## 客户端配置示例

ZCode（支持 `cwd`）：

```json
{
  "mcpServers": {
    "swing-element-ui": {
      "command": "java",
      "args": ["-cp", "out;mcp-server\\classes", "org.swelement.mcp.McpServer"],
      "cwd": "D:/code/swing-element-ui"
    }
  }
}
```

Claude Desktop（无 `cwd` 字段，用 `cmd /c` 先落仓库根）：

```json
{
  "mcpServers": {
    "swing-element-ui": {
      "command": "cmd",
      "args": ["/c", "cd /d D:\\code\\swing-element-ui && java -cp out;mcp-server\\classes org.swelement.mcp.McpServer"]
    }
  }
}
```

Claude Desktop 无 `cwd` 也无 `env` 字段——自定义主题类路径注入用 JVM 参数等价形式：
`args` 中 `java` 后追加 `-Dswing.element.extra.cp=D:\code\my-app\out`（与下方 A4 节的
`SWING_ELEMENT_EXTRA_CP` 环境变量同通道）。

### 消费方自定义主题预览（A4）

`theme_tokens` / `render` / `example` 的 `theme` 参数支持自定义主题 FQCN（公共无参构造、实现 Theme）——但消费方主题类不在 server 启动 classpath 上时，须经环境变量注入消费方类路径（目录或 jar，多条 `;` 分隔）：

```json
{
  "mcpServers": {
    "swing-element-ui": {
      "command": "java",
      "args": ["-cp", "out;mcp-server\\classes", "org.swelement.mcp.McpServer"],
      "cwd": "D:/code/swing-element-ui",
      "env": { "SWING_ELEMENT_EXTRA_CP": "D:/code/my-app/out;D:/code/my-app/lib/theme.jar" }
    }
  }
}
```

注入后 `theme_tokens(theme="com.myapp.HubTheme")` 即可导出 tokens、`render(target="button", theme="com.myapp.HubTheme")` 按该主题渲染。CLI 等价通道：`java -Dswing.element.extra.cp=<路径> -cp out org.swelement.agent.ThemeTool --tokens com.myapp.HubTheme`（系统属性优先于环境变量）。

## 工具清单（9 个，映射 agent 工具集）

| 工具 | 参数 | tier | 转发实现 |
|---|---|---|---|
| `list_components` | `layer?`（ui\|composite） | read_only | `CatalogTool.catalog()` |
| `show_component` | `name`（短名或 FQCN） | read_only | `CatalogTool.resolve()` + `catalog()` |
| `theme_tokens` | `theme`（light\|dark\|自定义主题 FQCN） | read_only | `ThemeTool.resolveTheme` → `ThemeTokenExporter.toJson`（A1：FQCN 反射实例化，公共无参构造） |
| `contrast` | `fg`、`bg`（#RRGGBB） | read_only | `ThemeTool.contrast`（WCAG AA 预检） |
| `render` | `target`、`w?`、`h?`、`theme?`、`scale?` | tmp_write | `UiRenderTool.render`（L1 反射工厂；必选构造参数自动合成：定向样本、稀疏默认值、富默认值依次尝试；theme 未注册名按 FQCN 反射实例化） |
| `example` | `name`、`w?`、`h?`、`theme?`、`scale?` | tmp_write | `UiRenderTool.render(--example …)`（L3 示例面板） |
| `verify` | `fqcn` | read_only | `UiVerifyTool.verify`（子进程 selfCheck） |
| `page_preview` | `schema`（页面 JSON 字符串） | tmp_write | `PageSchema.validate` → `SchemaRunner.pngRender`（离屏 tmpdir） |
| `impact` | `target`（短名或 FQCN） | read_only | `ImpactTool.impact`（import 静态扫描反查）。结果为静态近似超集：import 精确匹配 + 同包词边界 token（注释/javadoc 文字会计入，宁多勿漏） |

methods：`initialize` / `notifications/*`（静默）/ `ping` / `tools/list` / `tools/call`。
错误口径：未知 method → `-32601`；解析异常 → `-32700`；白名单外参数/未知工具/
**缺必填参数** → `-32602`；工具抛异常 → `-32603` 带 `data{message, hint}`。工具自身的
结构化红（如 `{ok:false, error:"HEADLESS_UNSUPPORTED"}`）是正常 result（`isError:true`），
不升级为 JSON-RPC error。

## 权限模型

- **tier 分级**：注册表每项标注 `read_only`（纯读/纯计算）或 `tmp_write`
  （render/example/page_preview——产物只写系统临时目录）。
- **参数键白名单（server 端强制）**：白名单外的参数键一律 `-32602` 拒绝；
  `out` / `path` 类键额外回显「渲染产物固定写入系统临时目录，不可指定」。
  即 MCP 调用方**无法**指定输出目录——`UiRenderTool.outDir` 的仓库内拒绝白名单
  是第二道防线。
- **日志**：每次 `tools/call` 一行 JSONL 写 `.agent-logs/mcp-YYYYMMDD.jsonl`
  `{ts, id, tool, ok, ms, err?}`；启动时自动清理 >7 天旧文件。
  `render` / `example` 在无显示（headless）环境返回 `HEADLESS_UNSUPPORTED` 结构化红。
- **已知行为**：缺失必填参数（如 `contrast` 少 `fg`）按**参数错 `-32602`**返回
  （data 带「缺少必填参数」消息与 hint，dispatch 在调用工具前按注册表 required 键
  拦截）——agent-ready P4 迁移，此前版本按工具异常 `-32603`。业务空结果**不是**协议错：
  `page_preview` 的 schema 校验失败回 `{ok:false, failures:[…逐行…]}`、`impact` 的
  未知短名回 `{ok:false, error:"TARGET_NOT_FOUND"}`，均为正常 result（`isError:true`）。
  `page_preview` 的 PNG/快照固定写系统临时目录（无路径参数可传）。
