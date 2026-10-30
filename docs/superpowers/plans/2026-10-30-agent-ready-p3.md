# Agent-Ready Phase 4（P3：PageSchema + SchemaRunner + 影响面工具 + 遗留清偿）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现"一句话→JSON→页面→可运行应用"最后一层：封闭词汇表 PageSchema（严格校验+错误回喂）、SchemaRunner 入口、影响面工具（R12/D2）；清偿四点七①③遗留。

**Architecture:** `composite/PageSchema.java`（纯数据层：validate/fromJson/toJson/build，零 Swing 依赖除 build 组装段）；`agent/SchemaRunner`（薄壳：文件→build→JFrame/离屏 PNG）；`agent/ImpactTool`（src import 静态扫描反查）；McpServer 增 page_preview/impact 两工具 + 参数错误 -32602 迁移。

**Tech Stack:** Java 8 / MiniJson / 既有四件套与 DynamicFormSchema。**Spec:** master plan R11/R12/N1 + design-points D5/D6/D7；§四点七 ①③。

**分支:** `feature/agent-ready-p3`（自 main 57fa475 切出）

## Global Constraints

- 零依赖；PageSchema 校验层不 import Swing（纯 MiniJson+集合），build 层才触组件——错误回喂与 UI 解耦
- **封闭词汇表**：未知键/未知 type 一律拒绝（D7），错误消息格式 `"<jsonPath>: <原因>"` 逐路径可回喂
- schemaVersion:1 必填；toJson 往返一致（selfCheck 断言）
- 渲染仍走白名单（SchemaRunner --png 复用 UiRenderTool 输出纪律）
- 长验证后台轮询；提交 `type(scope): 中文描述`

## PageSchema 词汇表 v1（四个节点类型）

```json
{"schemaVersion":1, "page":{
  "type":"shell",
  "title":"设备管理",
  "nav":[{"id":"dash","label":"指标总览","icon":"dashboard"},
         {"id":"list","label":"设备台账"}],
  "pages":{
    "dash":{"type":"kpi","columns":3,"items":[
      {"label":"OEE","value":"86.5","unit":"%","trend":"up","delta":"+2.1"}]},
    "list":{"type":"crud","title":"设备台账",
      "columns":[{"key":"code","label":"编号"},{"key":"name","label":"名称"},{"key":"status","label":"状态"}],
      "filters":[{"key":"code","label":"编号","kind":"TEXT"},
                 {"key":"status","label":"状态","kind":"SELECT","options":["运行","停机"]}],
      "rows":[["CNC-01","主轴","运行"],["CNC-02","夹具","停机"]]}
  }},
  "form":{"type":"form","fields":[...DynamicFormSchema 原样契约...]}
}
```

- **form 节点**：字段结构**原样复用** DynamicFormSchema 的契约与校验（其 validate 错误消息拼接进本层路径前缀）
- **kpi**：columns∈[1,6]；items 每项 label 必填，value/unit/trend(up|down|flat)/delta 可选——映射 `KpiCardSpec`（构造形态先 grep 其公共 API）
- **crud**：columns→`setColumns(AstTableColumn...)`（构造形态先 grep）；filters→`FilterFieldSpec`（kind 枚举 TEXT/SELECT/DATE/NUMBER，SELECT 需非空 options）；rows→`setData(List<Object[]>)` 静态模式（行长度=列数校验）；nav 内容不强制全部出现在 pages（nav 项必须有对应 page，pages 多余键拒绝）
- **shell**：nav 1-12 项；icon 取值先 grep `AstIcon.Type` 枚举名集合做白名单；pages 1-12 项且每项是 kpi/crud/form 之一（shell 不嵌套 shell——v1 边界）
- 顶层 page 必须是 shell 或 crud/kpi/form 之一（单页免壳直出）

---

### Task 1: PageSchema（composite 层，~500 行）

**Files:** Create `src/org/swelement/composite/PageSchema.java`；Create `test/java/org/swelement/composite/PageSchemaTest.java`（JUnit——本任务是纯数据层，回归项目 JUnit 数据层惯例）

**Interfaces:**
- `public static List<String> validate(String json)`（不抛；空=合法；错误逐路径回喂）
- `public static JComponent build(String json)`（合法前提下；残余问题 IAE）
- `public static String toJson(String json)`（规范化往返输出）
- `static void selfCheck()` + main（`--selfcheck`）

- [ ] 1.1 先 grep 三组件 spec 形态：`KpiCardSpec` 构造与字段、`AstTableColumn` 构造（key/label 怎么给）、`FilterFieldSpec` 迷你 builder、`AstIcon.Type` 枚举名——映射表写入报告
- [ ] 1.2 TDD（JUnit）：RED——每类节点的正/负用例（合法样例上文；负例：缺 schemaVersion/未知键/未知 type/kpi columns=7/crud 行长不齐/nav 无对应 page/SELECT 无 options/form 字段错误透传）先写测试跑红
- [ ] 1.3 GREEN：validate→build→toJson 实现；selfCheck（含 toJson 往返断言 + DynamicFormSchema 负例透传断言）
- [ ] 1.4 `cmd //c run-tests.bat` 全绿（新测试并入 117+）；`java -ea -cp out org.swelement.composite.PageSchema --selfcheck` 绿
- [ ] Commit `feat(composite): PageSchema——封闭词汇表页面 schema，严格校验与错误回喂（D5/D6/D7）`

### Task 2: SchemaRunner（agent 薄壳）

**Files:** Create `src/org/swelement/agent/SchemaRunner.java`（~150 行）

**Interfaces:** `java -cp out org.swelement.agent.SchemaRunner <page.json> [--png]`——默认：validate→build→JFrame 展示（EDT，窗口关闭退出）；`--png`：离屏渲染（复用 UiRenderTool 的渲染/快照/白名单纪律，落 tmpdir，结构化输出 {ok,png,snapshot}，不弹窗）；`--selfcheck`

- [ ] 2.1 实现 + selfCheck（--png 模式渲染计划 Task1 样例 → PNG 非空+快照可解析；非法 json → 结构化 failures 列表回喂）；端到端：临时写样例 json 文件 → `--png` → ok:true
- [ ] 2.2 Commit `feat(agent): SchemaRunner——schema 直出窗口与离屏 PNG 双模式`

### Task 3: ImpactTool + MCP 增补（R12 + 四点七③）

**Files:** Create `src/org/swelement/agent/ImpactTool.java`（~120 行）；Modify `mcp-server/src/org/swelement/mcp/McpServer.java`

**Interfaces:**
- ImpactTool：`java -cp out org.swelement.agent.ImpactTool <FQCN|短名>` → stdout JSON `{target, direct:[fqcn...], count}`（扫 src/**/*.java 的 import 语句精确匹配 + 同包免 import 引用按类名 token 匹配——两种都算 direct）；`--selfcheck`（AstButton 被引用数>0；幽灵类 count=0）
- MCP：新增 `page_preview{schema}`（字符串直传 → PageSchema.validate→build→UiRenderTool 离屏 → {ok,png,snapshot,failures?}）与 `impact{target}` 两工具（tier read_only）；**-32602 迁移**：缺必填参数/未知短名从 -32603 改为 -32602（README 已文档化的迁移意向兑现，README 措辞同步更新）
- [ ] 3.1 ImpactTool + selfCheck + 端到端（AstTable 影响 ≥1；`--example` 同款冒烟）
- [ ] 3.2 McpServer 两工具 + -32602 + --selfcheck 增断言（page_preview 合法样例 ok/非法样例 failures 回喂/缺参数 -32602）+ README 更新；端到端冒烟三响应
- [ ] 3.3 Commits：`feat(agent): ImpactTool——import 静态扫描影响面反查`、`feat(mcp): page_preview 与 impact 工具 + 参数错误 -32602 迁移`

### Task 4: luminance 收敛（四点七①）+ page-schema 文档

**Files:** Modify `src/org/swelement/core/SelfCheckBase.java`（protected luminance/contrastRatio/srgb 委托 ElementTheme）+ 7 个引用组件（AstAlarmPanel/AstDescriptions/AstFloatField/AstGauge/AstStatistic/AstTree/AstTriStateCheckBox——改调 ElementTheme 公共版或经基类委托，**最小 diff**）；Create `docs/framework/page-schema.md`（仿 llm-form-schema.md：契约+给 LLM 的 prompt 模板+SchemaRunner 用法+错误回喂示例）

- [ ] 4.1 luminance 委托 → 7 组件相关自检 + 全量编译绿 → Commit `refactor(core): luminance/contrastRatio 收敛为 ElementTheme 单实现（七组件路径）`
- [ ] 4.2 文档 → `java -cp out DocSnippetCheck .` 绿（示例真编译）→ Commit `docs: page-schema 契约文档——面向 LLM 的页面生成 prompt 模板`

### Task 5: 门禁挂载 + 阶段收尾

- [ ] 5.1 run-checks.bat 追加 [216][217][218]（PageSchema/SchemaRunner/ImpactTool 各一，分母 215→218 批量替换）→ 全量 218 绿；all-gates 三段绿
- [ ] 5.2 CHANGELOG + **根 progress.md** 登记（含全部哈希与门禁证据）
- [ ] 5.3 Commit `docs(changelog): Agent-Ready Phase 4 登记（all-gates 218 项全绿）`（合并交收尾流程）

## Self-Review 记录

- 覆盖：R11=T1+T2、N1=T2、R12=T3.1、D2 MCP 化=T3.2、四点七③=T3.2、四点七①=T4.1、文档=T4.2；四点七②（发版检查单）与④（Throttler）不属代码阶段——留发版时
- 已知边界：shell 不嵌套（v1）；form 复用 DynamicFormSchema 不扩词汇；api-checklist 低优先补页（四点六尾项）继续挂账 Phase 5+/按需
- T1 走 JUnit（项目数据层惯例），T2/T3 走 selfCheck（UI/工具惯例）
