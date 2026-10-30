# swing-element-ui MCP Server

stdio MCP（Model Context Protocol）server——把本仓库的 agent 四件套
（`CatalogTool` / `ThemeTool` / `UiRenderTool` / `UiVerifyTool`）以 7 个 MCP 工具的形式
暴露给 LLM 客户端（ZCode / Claude 等）。server 本体是**薄壳映射**：JSON-RPC 分帧、
参数白名单与日志在此，全部业务逻辑仍在四件套单份实现。

## 构建

```bat
cd mcp-server
build-mcp.bat
```

JDK8 回退链（与 `UiVerifyTool.defaultJava` / run-checks 门禁一致）：
`JAVA8_HOME` → `JAVA8` → `C:\Program Files\Java\jdk1.8.0_311` → PATH。
产物：`mcp-server\classes`。

**前置条件**：仓库根的 `build.bat` 需先跑过一次（或任何填充 `out\` 的门禁，如
run-checks.bat）——`out\` 是 gitignored 的预填充产物，全新克隆为空。build-mcp.bat 只
编译 mcp-server 自身并把 agent 四件套刷进 `..\out`，不复制 build.bat 的完整源集
（四件套依赖 core/framework/demo 类）；检测到 `..\out\org\swelement` 缺失时会提示
先跑 build.bat 并以 exit 2 退出。

## 启动与冒烟

**须从仓库根启动**（组件目录 `docs/generated/components.json` 与 verify 子进程的
`-cp out` 都按当前目录解析；`contrast` 等纯计算工具无此依赖）：

```bat
java -cp "out;mcp-server\classes" org.swelement.mcp.McpServer            :: stdio 服务
java -ea -cp "out;mcp-server\classes" org.swelement.mcp.McpServer --selfcheck
```

冒烟（三请求逐行进 stdin，每行回一个 JSON 响应）：

```bat
(echo {"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}
 echo {"jsonrpc":"2.0","id":2,"method":"tools/list"}
 echo {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"contrast","arguments":{"fg":"#000000","bg":"#ffffff"}}}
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

## 工具清单（7 个，映射四件套）

| 工具 | 参数 | tier | 转发实现 |
|---|---|---|---|
| `list_components` | `layer?`（ui\|composite） | read_only | `CatalogTool.catalog()` |
| `show_component` | `name`（短名或 FQCN） | read_only | `CatalogTool.resolve()` + `catalog()` |
| `theme_tokens` | `theme`（light\|dark） | read_only | `ThemeTokenExporter.toJson`（ThemeTool `--tokens` 同一实现） |
| `contrast` | `fg`、`bg`（#RRGGBB） | read_only | `ThemeTool.contrast`（WCAG AA 预检） |
| `render` | `target`、`w?`、`h?`、`theme?`、`scale?` | tmp_write | `UiRenderTool.render`（L1 反射工厂） |
| `example` | `name`、`w?`、`h?`、`theme?`、`scale?` | tmp_write | `UiRenderTool.render(--example …)`（L3 示例面板） |
| `verify` | `fqcn` | read_only | `UiVerifyTool.verify`（子进程 selfCheck） |

methods：`initialize` / `notifications/*`（静默）/ `ping` / `tools/list` / `tools/call`。
错误口径：未知 method → `-32601`；解析异常 → `-32700`；白名单外参数/未知工具 →
`-32602`；工具抛异常 → `-32603` 带 `data{message, hint}`。工具自身的结构化红
（如 `{ok:false, error:"HEADLESS_UNSUPPORTED"}`）是正常 result（`isError:true`），
不升级为 JSON-RPC error。

## 权限模型

- **tier 分级**：注册表每项标注 `read_only`（纯读/纯计算）或 `tmp_write`
  （render/example——产物只写系统临时目录）。
- **参数键白名单（server 端强制）**：白名单外的参数键一律 `-32602` 拒绝；
  `out` / `path` 类键额外回显「渲染产物固定写入系统临时目录，不可指定」。
  即 MCP 调用方**无法**指定输出目录——`UiRenderTool.outDir` 的仓库内拒绝白名单
  是第二道防线。
- **日志**：每次 `tools/call` 一行 JSONL 写 `.agent-logs/mcp-YYYYMMDD.jsonl`
  `{ts, id, tool, ok, ms, err?}`；启动时自动清理 >7 天旧文件。
  `render` / `example` 在无显示（headless）环境返回 `HEADLESS_UNSUPPORTED` 结构化红。
- **已知行为**：缺失必填参数（如 `contrast` 少 `fg`）当前按工具异常返回
  `-32603`（data 带「缺少必填参数」消息与 hint）；未来版本拟改按参数错 `-32602`。
