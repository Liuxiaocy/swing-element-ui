# Agent-Ready 架构

## 三层架构

```
┌─────────────────────────────────────────────────────────┐
│ MCP 壳层（tools/mcp-server/，不进 jar）                │
│   stdio JSON-RPC ↔ AI 工具（Claude / Cursor / 自建）   │
├─────────────────────────────────────────────────────────┤
│ 工具门面层（src/org/swelement/agent/，进 jar）         │
│   CatalogTool · UiRenderTool · UiVerifyTool            │
│   ImpactTool · ThemeTool · SchemaRunner               │
├─────────────────────────────────────────────────────────┤
│ 既有库层（org.swelement.ui / composite / core）       │
│   AstShellPage · AstKpiBoard · AstCrudPage · ...      │
│   selfCheck 体系 · all-gates 门禁                    │
└─────────────────────────────────────────────────────────┘
```

## PageSchema 设计决策

| 决策 | 方向 | 原因 |
|---|---|---|
| 封闭词汇表 | 四个节点类型（shell/kpi/crud/form） | LLM 输出可控、校验可穷举 |
| 严格校验 | 未知键/未知 type 一律拒绝 | 防模型幻觉——绝不静默降级 |
| 错误路径化 | `page.pages.list.columns[2].key: 重复` | 逐字段可回喂 LLM 自纠 |
| 组装而非新渲染 | 复用 AstShellPage/KpiBoard/CrudPage | Agent 页面 = 真实组件，零双轨维护 |

## SchemaRunner 双模式

| 模式 | 用途 | 输出 |
|---|---|---|
| 窗口模式（默认） | 人类查看 | 弹 JFrame |
| `--png` | Agent 查看 | 离屏 PNG + JSON |

## 工具调用契约

所有工具以 **stdout 单行 JSON** 为输出契约（退出码 0=成功、1=失败、2=参数错误），Agent 解析无歧义。

## 复用体系

Agent 工具不另建质量体系——完全复用既有：
- selfCheck 208 项 → UiVerifyTool 直接调用
- all-gates 门禁 → Agent 变更验收跑同一条链
- components.json 目录 → CatalogTool 的数据源（CatalogGen --verify 防漂移）
