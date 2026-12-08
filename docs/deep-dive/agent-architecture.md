# Agent-Ready 架构：三层拆分与工具契约

> 本文剖析 Agent-Ready 体系（Phase 1~3 + 后续增补）的实现与安全模型。
> 目标：AI（LLM）能像人类开发者一样「理解组件 → 生成页面 → 看到效果 →
> 修正 → 验收」，全程无需人工介入。

## 1. 三层架构与发布边界

```
MCP 壳层（mcp-server/，不进 jar）
  stdio JSON-RPC ↔ AI 工具
工具门面层（org.swelement.agent/，不进发布 jar）
  CatalogTool · UiRenderTool · UiVerifyTool · ImpactTool
  ThemeTool · SchemaRunner
既有库层（org.swelement.ui / composite / chart / core，发布 jar 本体）
  组件 + selfCheck 体系 + run-checks 门禁
```

发布边界是刻意的：壳层与门面层读 CWD 相对的 docs/generated、spawn
`java -cp out` 子进程、探 run-checks.bat——这些是**仓库开发环境能力**，
打包进 jar 对库使用者毫无价值且引入环境假设。pom 与 `tools/release.py` 双排除
（demo/agent 同口径）。

## 2. 九工具契约（MCP 面）

| 工具 | tier | 职责 | 关键契约 |
|---|---|---|---|
| list_components / show_component | read_only | 目录查询 | 139 组件，fqcn/doc/selfCheck 三元组 |
| theme_tokens | read_only | Figma tokens | theme = light/dark/**自定义 FQCN** |
| contrast | read_only | WCAG 预检 | {ratio, aa} |
| render | tmp_write | L1 反射渲染 | 短名/FQCN；必选构造参数自动采样合成 |
| example | tmp_write | L3 示例面板 | ShowcaseRegistry 真实排版 |
| verify | read_only | 子进程 selfCheck | {ok, failures[]}；failures 语义=疑似行宁滥勿缺 |
| page_preview | tmp_write | schema 校验+整页 PNG | 非法 schema failures 回喂不抛 |
| impact | read_only | import 影响面反查 | 静态近似超集（宁多勿漏） |

## 3. 安全模型：tier + 参数键白名单

两层防线：

1. **tier 分级**：read_only（纯读/纯计算）与 tmp_write（产物只写系统
   临时目录）——任何工具都不接受调用方指定输出路径，`out/path` 类参数
   键在 server 端**硬拒**（-32602，与白名单同一检查点）
2. **参数键白名单**：白名单外键一律拒绝；`required ⊆ whitelist` 不变式
   由 selfCheck 钉（必填键若不在白名单，合法调用会被白名单先拒——矛盾）

错误码语义分级：协议错（-32601 未知方法 / -32602 参数错 / -32700 解析错）
与业务错（工具结构化红 `{ok:false, error:...}` 作 isError:true 的正常
result）严格分离——消费方（Agent/CI）按 error 字段是否存在区分「协议
坏了」与「业务没成」。

## 4. 反射工厂的构造参数合成

L1 `render` 和离屏冒烟 `SmokeCheck` 共用 `UiRenderTool.instantiate`。组件没有公共无参构造时，
取参数最少的公共构造，按下面的顺序合成实参，前一步成了就不再往下走：

```
① 定向样本（工厂里为登记过的类手写的有效实参）
  > ② 稀疏默认值（false / 0 / "" / 首个枚举常量 / 库内类型采样 / null）
  > ③ 富默认值（"Sample" / 1 / true / 含一个元素的数组与列表 / 库内类型递归）
```

- **稀疏默认值**是第一层，库内类型走 `sampleOf`：接口注册表（`ColorScale` →
  `LinearColorScale.blueGreenRed()`）、跨参数一致性的定向样本（`HeatmapData` 1×1）、数组单元素
  （varargs 构造多拒绝空数组）、具体类无参构造优先、否则递归最短构造（深度上限 3，正在采样中的类
  不再递归）。
- **富默认值**只在构造器拒绝稀疏值之后才试：标题非空、数量为 1、开关为 true、列表和数组含一个按同样
  规则合成的元素。凡是稀疏值能构造成功的组件走不到这一层，行为不变。
- **定向样本**给参数之间有约束的组件用：`AstBulletChart`、`AstGauge`（`min < max`）、`AstCarousel`
  （带绘制行为的接口）、`AstImage`（JDK 的 `Image`）、`AstTable`、`AstTreemap`，以及空数据能构造、
  绘制才报错的 `AstSankey`。新组件的构造参数合不出来时在这里补一条，不往 `SmokeCheck.SKIP` 里加
  （JUnit 的 `UiRenderToolTest` 按这个口径检查那张表）。

三步都被拒时，报的是构造器针对稀疏默认值给出的校验消息——富默认值是尽力而为，它的失败原因对
调用方没有诊断价值。

**教训**：通用递归无法满足跨参数约束（`HeatmapData` 要求 values 严格 rows×cols，`BulletRow` 要求
`min < max`）——这类约束要么按类型登记样本，要么按组件登记定向样本。要看真实数据的样子用 L3 的
`example`，反射工厂给的只是「能构造、能绘制」的最小数据。

## 5. 主题注入通道（A1/A4）

`theme_tokens` / `render` / `example` 的 theme 参数解析单点在
`ThemeTool.resolveTheme`：light/dark 直通；FQCN 经系统类加载器查，
未命中走 `SWING_ELEMENT_EXTRA_CP`（env，MCP 客户端注入）或
`-Dswing.element.extra.cp`（属性，CLI/测试）的 URLClassLoader 回退。
两层通道的意义：env 在 JVM 内不可改，属性做测试与 CLI 直用通道——
**同一语义的两种注入介质，消费场景决定用哪种**。

## 6. verify 的结构化回喂

`UiVerifyTool` 子进程化组件 selfCheck：stdout 一行 JSON
`{ok, fqcn, exitCode, durationMs, failures[], hint}`。failures 是
「疑似失败行」（输出中含 Exception/AssertionError/FAILED 的行，前 20 条）
——**语义是宁滥勿缺，判定以 ok/exitCode 为准**（A5/A6 修复沉淀：
组件隔离吞掉的监听器异常只打不含异常类名的单行标记，预期异常因此
不进 failures）。AssertionError 消息可回喂模型自纠——这是「AI 编程
闭环」的最后一环。

## 7. 不变式清单

| 不变式 | 锚 |
|---|---|
| 渲染产物只写 tmpdir；out/path 参数硬拒 | server 白名单 + UiRenderTool 三态白名单 |
| required ⊆ whitelist | McpServer selfCheck |
| 协议错与业务错分离 | error 字段 vs isError |
| 主题解析单点 resolveTheme | ThemeTool，三处消费 |
| verify failures 语义 | UiVerifyTool javadoc（A5 澄清） |
| 发布 jar 不含 agent/demo 包 | pom 双排除 + `release.py` 验收 |

## 8. 小结

Agent-Ready 的架构判断有三：**能力即工具**（组件目录/渲染/校验/影响面
各成工具而非一个万能工具）、**产物即临时文件**（路径不可指定是安全
边界不是限制）、**回喂即接口**（failures 与 AssertionError 消息是给
模型读的，不是给人看的日志）。三层拆分让库本体保持纯净，AI 能力作为
开发环境的伴生层存在。
