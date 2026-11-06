# 第 13 章：Agent 编程

> ⏱ 25 分钟 · 先修：第 3 章核心概念

## 这章你将学到

- 什么是 Agent-Ready——让 AI Agent 理解、驱动、验证 Swing 组件库
- PageSchema：一句话 → JSON → 完整页面 → 可运行应用
- 六个 Agent 工具的使用
- 如何用 LLM 生成完整的工业管理页面

---

## 13.1 什么是 Agent-Ready？

传统 UI 库只服务于**人类开发者**——需要读文档、写代码、跑程序、看效果。Agent-Ready 把库升级为**AI Agent 可直接操作**的基础设施：

```
人类开发者路线：  读文档 → 写 Java 代码 → 编译 → 运行 → 目视验证
Agent 路线：      读组件清单（JSON）→ 生成页面 Schema → 渲染 → 截图验证 → 迭代
```

三层架构（不改公共 API、不破坏零依赖）：

| 层 | 位置 | 进 jar | 职责 |
|---|---|---|---|
| **工具门面** | `src/org/swelement/agent/` | ✅ | 六个可执行工具（CLI 入口） |
| **MCP 壳** | `tools/mcp-server/` | ❌ | stdio MCP Server（AI 对接协议） |
| **生成器** | `tools/` | ❌ | components.json 目录生成 |

---

## 13.2 六个 CLI Agent 工具（MCP 侧映射为 9 工具，见 13.5）

### ① CatalogTool——组件清单

```bash
java -cp out org.swelement.agent.CatalogTool --list
# 输出：每行 name fqcn layer doc
java -cp out org.swelement.agent.CatalogTool --show button
# 输出：该组件完整条目 JSON
```

Agent 通过它知道**有哪些组件、文档在哪、selfCheck 怎么跑**。

### ② UiRenderTool——离屏渲染

```bash
java -cp out org.swelement.agent.UiRenderTool org.swelement.ui.AstButton --theme dark --scale 2
# 输出 PNG 截图到临时目录 + 组件树快照 JSON
java -cp out org.swelement.agent.UiRenderTool --example AstChatList
# L3：渲染 Showcase 真实示例面板（业务级排版；必选构造参数组件走此路）
```

Agent 通过它**看到**组件长什么样（不用人眼）。

### ③ UiVerifyTool——自检验收

```bash
java -cp out org.swelement.agent.UiVerifyTool org.swelement.ui.AstButton
# 输出 {ok:true} 或 {ok:false, failures:[...]}
```

Agent 通过它验证代码变更**是否破坏了组件**。

### ④ ImpactTool——影响面反查

```bash
java -cp out org.swelement.agent.ImpactTool org.swelement.ui.AstButton
# 输出 {target, direct:[引用方 FQCN...], count}
```

Agent 重构前先查**哪些组件会受影响**。

### ⑤ ThemeTool——主题 token

```bash
java -cp out org.swelement.agent.ThemeTool --tokens dark
java -cp out org.swelement.agent.ThemeTool --tokens org.myapp.MyTheme   # 自定义主题 FQCN（A1/A4）
java -cp out org.swelement.agent.ThemeTool --contrast #409EFF #FFFFFF
# 输出 {ratio:2.78, aa:false}
```

Agent 选色前先跑对比度检查。

### ⑥ SchemaRunner——页面直出

```bash
java -cp out org.swelement.agent.SchemaRunner page.json
# 弹出完整窗口
java -cp out org.swelement.agent.SchemaRunner page.json --png
# 离屏渲染 PNG（不弹窗）
```

Agent 生成 JSON → 直接看到完整页面。

---

## 13.3 PageSchema——页面契约层

这是 Agent 编程的核心：**用封闭词汇表的 JSON 描述完整页面**。

### 词汇表 v1（四个节点类型）

```json
{
  "schemaVersion": 1,
  "page": {
    "type": "shell",
    "title": "设备管理",
    "nav": [
      {"id": "dash", "label": "指标总览", "icon": "SETTING"},
      {"id": "list", "label": "设备台账"}
    ],
    "pages": {
      "dash": {
        "type": "kpi",
        "columns": 3,
        "items": [
          {"label": "OEE", "value": "86.5", "unit": "%", "trend": "up", "delta": "+2.1"}
        ]
      },
      "list": {
        "type": "crud",
        "title": "设备台账",
        "columns": [
          {"key": "code", "label": "编号"},
          {"key": "name", "label": "名称"},
          {"key": "status", "label": "状态"}
        ],
        "filters": [
          {"key": "code", "label": "编号", "kind": "TEXT"},
          {"key": "status", "label": "状态", "kind": "SELECT", "options": ["运行", "停机"]}
        ],
        "rows": [
          ["CNC-01", "主轴", "运行"],
          ["CNC-02", "夹具", "停机"]
        ]
      }
    }
  }
}
```

### 四个节点类型

| 类型 | 说明 | 组装的组件 |
|---|---|---|
| `shell` | 工作台壳（多页 + 左侧导航） | AstShellPage + AstMenu |
| `kpi` | 指标墙 | AstKpiBoard |
| `crud` | 增删改查页 | AstCrudPage + AstTable |
| `form` | 表单页 | AstDynamicForm |

### 严格校验

```java
List<String> errs = PageSchema.validate(json);
// 未知键/未知 type → "page.type: 未知值 'xxx'（合法：shell/kpi/crud/form）"
// 路径精确到字段级 → "page.pages.list.columns[2].key: 与第 0 列重复"
```

错误消息**逐路径可回喂**给 LLM 自纠。

---

## 13.4 实战：LLM 生成完整页面

给 LLM 的 Prompt：

```
你是工业管理页面生成助手。用户需求：{一句话描述}。

按以下封闭词汇表输出 JSON：
{PageSchema 的词汇表描述}

规则：
- schemaVersion 必须为 1
- page.type 只能是 shell/kpi/crud/form 之一
- 只输出 JSON 本体，不要 markdown 代码块
```

LLM 返回 JSON 后：

```java
// 1. 校验
List<String> errs = PageSchema.validate(json);
if (!errs.isEmpty()) {
    // 把错误回喂给 LLM 让它修正
}

// 2. 构建
JComponent page = PageSchema.build(json);

// 3. 显示
frame.add(page);
```

或者用 SchemaRunner 一条命令：

```bash
java -cp out org.swelement.agent.SchemaRunner device-page.json
```

---

## 13.5 MCP Server 对接

项目内置 stdio MCP Server（Model Context Protocol），可直接接入支持 MCP 的 AI 工具。
Server 主类是 `org.swelement.mcp.McpServer`（mcp-server 子工程，编译产物在
`mcp-server\classes`），**须在仓库根启动**（components.json 按 cwd 相对解析）：

```json
// ZCode / Claude Desktop 等 MCP 客户端配置（cwd 指向仓库根）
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

接入后 AI 自动获得 **9 个工具**：

| 工具 | 能力 | 备注 |
|---|---|---|
| `list_components` / `show_component` | 组件目录查询（139 组件） | 可按 layer 过滤 |
| `theme_tokens` | 导出主题 tokens（Figma 格式） | **支持自定义主题 FQCN**（如 `com.myapp.HubTheme`） |
| `contrast` | WCAG AA 对比度预检 | 选色第一道门 |
| `render` / `example` | 离屏渲染组件 / Showcase 示例面板 | PNG + 组件树快照 |
| `verify` | 子进程跑单组件 selfCheck | `{ok, failures[]}` 结构化回喂 |
| `page_preview` | PageSchema 校验 + 离屏整页 PNG | 非法 schema failures 逐行回喂 |
| `impact` | import 静态影响面反查 | 重构前查「砸到谁」 |

**消费自定义主题**（A4）：消费方主题类不在 server classpath 上时，经 env 注入类路径：

```json
"env": { "SWING_ELEMENT_EXTRA_CP": "D:/code/my-app/out" }
```

注入后 `theme_tokens(theme="org.myapp.HubTheme")` / `render(target="button", theme="org.myapp.HubTheme")` 直接可用（CLI 等价：`-Dswing.element.extra.cp=…`）。

---

## 13.6 Agent 工作流闭环

```
① CatalogTool --list          → 知道有哪些组件
② PageSchema.validate(json)   → 校验页面描述
③ SchemaRunner --png          → 离屏渲染看效果
④ ThemeTool --contrast        → 检查配色 AA
⑤ 修改 JSON → 回到 ②          → 迭代
⑥ UiVerifyTool                → 最终验收
```

**闭环**：Agent 不需要人类介入就能完成「理解组件 → 生成页面 → 看到效果 → 修正 → 验收」全流程。

### 深入阅读

三层架构、tier 安全模型、反射工厂采样合成、主题注入通道、verify 回喂语义 →
[Agent-Ready 架构](../deep-dive/agent-architecture.md)

---

## 下一章

→ [第 10 章：🔧 扩展指南](10-custom-component.md)
