# LLM × PageSchema：一句话生成整页应用（Agent-Ready P4 · 2026-10-30）

让 LLM 按**封闭词汇表 JSON 契约**产出整页 schema，[PageSchema](../../src/org/swelement/composite/PageSchema.java)
严格校验（未知键/未知 type 一律拒绝，错误消息 `<jsonPath>: 原因` 逐路径可回喂，绝不静默
降级），合法后组装既有聚合组件，「一句话 → JSON → 页面 → 可运行应用」。表单字段契约与
[llm-form-schema.md](llm-form-schema.md) 同源（form 节点原样复用 DynamicFormSchema）；
本页是页面级契约与工具层，库本身零 AI 依赖（LLM 在库外调用）。

## 给 LLM 的 Prompt 模板

```
你是页面生成助手。{这里放业务需求一句话，如"生成设备管理页面：指标总览 KPI 墙 +
设备台账 CRUD 表 + 一张报修表单"}。

输出一个 JSON 对象，形如 {"schemaVersion":1,"page":{...}}。规则：
- 顶层仅两个键：schemaVersion（必须为 1）与 page；page.type ∈ shell/kpi/crud/form
  （单页可免壳直出，不必先套 shell）；
- shell：title 必填非空；nav 1-12 项，每项仅 id（唯一非空）/label（非空）/icon（可选，
  取 AstIcon.Type 枚举名，大小写不敏感）；pages 1-12 项，每项为 kpi/crud/form 之一
  （不得嵌套 shell）；nav 的 id 与 pages 的键必须一一对应（双向：不多不少）；
  form 可选（shell 级附属表单）；
- kpi：columns 可选（1-6 整数，缺省 3）；items 至少 1 项，每项仅 label（必填）/
  value/unit（可选字符串）/trend（up/down/flat）/delta（带符号数值字符串，如 "+2.1"）；
- crud：columns 至少 1 列（仅 key/label 两键，key 唯一、两值非空）；filters 可选
  （仅 key/label/kind/options，kind ∈ TEXT/SELECT/DATE/NUMBER，SELECT 必带非空
  字符串数组 options，其余 kind 禁带 options）；rows 每行长度 = 列数，单元格为标量
  （字符串/数值/布尔）；
- form：仅 type/fields 两键，fields 原样复用 DynamicFormSchema 字段契约（label/type/
  required/regex/defaultValue/step/options，type ∈ TEXT/NUMBER/DATE/SELECT/CHECKBOX/
  TEXTAREA/SWITCH/RATE/UPLOAD）。
不得输出任何上述之外的键。只输出 JSON 本体，不要包裹 markdown 代码块或解释文字。
```

## 契约（词汇表 v1，四节点封闭键清单）

| 节点 | 允许的键（封闭，未知键一律报错） | 关键规则 |
|---|---|---|
| 顶层 | `schemaVersion`、`page` | schemaVersion 必填且 = 1；page 必填为对象 |
| `shell` | `type`、`title`、`nav`、`pages`、`form` | title 必填非空；nav/pages 各 1-12 项；nav↔pages 双向匹配；不嵌套 shell |
| `kpi` | `type`、`columns`、`items` | columns∈[1,6] 缺省 3；items ≥1；trend ∈ up/down/flat（v1 仅校验不渲染） |
| `crud` | `type`、`title`、`columns`、`filters`、`rows` | title 可选；key 全页唯一；行长 = 列数；单元格标量；columns[].key 与 filters[].key 仅校验词汇，build 层不消费（v1 无列↔筛选联动） |
| `form` | `type`、`fields` | 字段契约/校验/错误消息原样复用 DynamicFormSchema |
| nav 项 | `id`、`label`、`icon` | icon 白名单 = AstIcon.Type 枚举名（87 项，大小写不敏感，规范化输出统一大写） |
| kpi 指标项 | `label`、`value`、`unit`、`trend`、`delta` | value/unit 必须是字符串（数字也要加引号）；delta 须可解析为带符号数值 |
| crud 列 | `key`、`label` | — |
| crud 筛选 | `key`、`label`、`kind`、`options` | kind ∈ TEXT/SELECT/DATE/NUMBER；仅 SELECT 允许且必须带 options |

组装映射：shell → [AstShellPage](../components/shellpage.md)（带附属表单时下挂组合容器）、
kpi → [AstKpiBoard](../components/kpiboard.md)、crud → [AstCrudPage](../components/crudpage.md)
（有 title 时外包 SectionCard）、form → [AstDynamicForm](../components/dynamicform.md)。

## 使用

```java
import org.swelement.composite.PageSchema;

import java.util.List;
import javax.swing.JComponent;

String json = "{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}";
List<String> errs = PageSchema.validate(json);   // 空 = 合法
if (errs.isEmpty()) {
    JComponent page = PageSchema.build(json);    // 组装真实组件（建议 EDT 上调用）
    String canonical = PageSchema.toJson(json);  // 规范化输出（键序固定、icon 归一大写、幂等）
} else {
    for (String e : errs) System.out.println(e); // 错误逐行回喂模型修正
}
```

## 错误回喂示例（非法 → failures 逐行 → 贴回修正）

错误消息格式固定为 **`<jsonPath>: 原因`**——路径直达叶子（数组带下标），可直接整段贴回
对话让模型自纠。喂给模型这份 page.json：

```json
{"schemaVersion":1,"page":{
  "type":"shell","title":"设备管理",
  "nav":[{"id":"dash","label":"指标总览"}],
  "pages":{
    "dash":{"type":"kpi","items":[{"label":"OEE","value":86.5,"trend":"rising"}]},
    "list":{"type":"crud","columns":[{"key":"code","label":"编号"}],"rows":[["CNC-01"]]}}}}
```

SchemaRunner 回 3 行 failures（exit 1）：

```
page.pages.dash.items[0].value: value 必须是字符串
page.pages.dash.items[0].trend: trend 必须为 [up, down, flat]（当前 "rising"）
page.pages.list: 多余页（无 nav 项引用）
```

把这几行原样贴回 → 模型修正（value 加引号成 `"86.5"`、trend 改 `"up"`、nav 补
`{"id":"list",...}` 项）→ 重跑零输出 exit 0。form 字段错误同样透传并拼路径前缀，如
`page.fields[1]: label 必填且非空`；JSON 本身写坏则是单行 `JSON 语法错误: …`（含 行:列 定位）。

## SchemaRunner：双模式（窗口 / 离屏 PNG）

`SchemaRunner` 是 PageSchema 的 agent 薄壳，两种模式共享同一份「validate → 错误逐行回喂 →
build」纪律：

```bat
java -cp out org.swelement.agent.SchemaRunner page.json           :: 窗口模式：validate → build → JFrame 展示（关窗退出）
java -cp out org.swelement.agent.SchemaRunner page.json --png     :: 离屏：渲染 PNG + 组件树快照，不弹窗
```

- `--png` 输出落 **tmpdir 白名单**（缺省系统临时目录；`--out` 须为仓库外已存在目录），
  stdout 回单行 JSON：`{"outDir":"…\\Temp","ok":true,"png":"…\\page.png",`
  `"snapshot":"…\\page.snapshot.json","nodeCount":6}`（nodeCount 与快照内 count 一致，
  供模型核对组件树）。
- exit code：`0` 成功；`1` schema 非法（failures 逐行）/ 文件缺失（单行
  `{ok:false,error:"FILE_READ_FAILED: …"}`）/ 渲染失败（`RENDER_FAILED`，headless 环境为
  `HEADLESS_UNSUPPORTED`）；`2` 参数缺失（usage）/ `--out` 白名单拒绝（目录不存在/仓库内）。

## MCP 工具 `page_preview`

MCP server（见 [mcp-server/README.md](../../mcp-server/README.md)）把上述链路暴露为
`page_preview` 工具——`validate → build → 离屏 PNG+快照（写系统临时目录）` 的单份实现
（server 只做参数分发）。tier `tmp_write`（产物只写系统临时目录，无路径参数可传）：

```json
{"jsonrpc":"2.0","id":1,"method":"tools/call",
 "params":{"name":"page_preview","arguments":{"schema":"{\"schemaVersion\":1,\"page\":{\"type\":\"kpi\",\"items\":[{\"label\":\"OEE\"}]}}"}}}
```

- 合法 → 正常 result `{ok:true, png, snapshot, nodeCount}`；**schema 非法是业务空结果**
  `{ok:false, failures:[…逐行…]}`（`isError:true`，不升级为 JSON-RPC error）；
  缺 `schema` 参数 → 协议错 `-32602`。错误回喂节奏与 SchemaRunner 完全一致。

## 方法

| 方法 | 说明 |
|---|---|
| `validate(json)` | 校验（错误列表，空 = 合法；每条 `<jsonPath>: <原因>`，不抛） |
| `build(json)` | 组装页面组件（合法前提下；残余问题 IAE；建议 EDT 调用） |
| `toJson(json)` | 规范化输出（键序固定、icon 归一大写；幂等不动点） |

自检：`java -ea -cp out org.swelement.composite.PageSchema --selfcheck`、
`java -ea -cp out org.swelement.agent.SchemaRunner --selfcheck`
