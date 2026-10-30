# 遗留清偿批次（四点八全量 + 四点六尾项 + 四点七检查项）实施计划

> **For agentic workers:** 单波次小批次，一个实现者多提交、一次任务审查。按 subagent-driven-development 执行。

**Goal:** 清完四点八 6 条 + 四点六"13 个内部件补页"挂账 + 四点七#2 当下可验项，仓库遗留清单归零（发版期项除外）。

**分支:** `feature/agent-ready-followup`（自 main f25e394 切出）

**Spec:** master plan §四点六尾项 / §四点七#2 / §四点八。

## Global Constraints

- 零依赖；文档示例真编译（DocSnippetCheck）；CatalogGen 产物只由生成器刷新；提交 `type(scope): 中文描述`；JDK8 显式；长验证后台轮询。

## 任务（4 提交 + 1 登记提交）

### Commit 1（docs）：四点八 #1/#2/#4
- `docs/framework/page-schema.md`：①crud 词汇表 columns[].key/filters[].key 补"仅校验词汇，build 层不消费（无列↔筛选联动）"（trend 同款标注风格）；②exit code 表 2 档补"--out 白名单拒绝（目录不存在/仓库内）"
- `CHANGELOG.md`：Phase 4 条目"区块[统计卡/表格/表单/筛选/趋势]"措辞修正（trend 为 kpi 项字段且 v1 仅校验不渲染）
- 验证：`java -cp out DocSnippetCheck .` 绿

### Commit 2（code）：四点八 #3/#5/#6
- `PageSchema.java`：#3 unmodifiable() 改名 allowedKeys()（或保留名但改返回 Collections.unmodifiableSet——二选一，倾向改名并保持单份）；#5 validateFormNode 对 fields 缺失/非数组分报两种错误
- `SchemaRunner.java`：#6 pngRender 根因解包 6 行与 UiRenderTool 重复——提取共享（包内小工具方法或调用 UiRenderTool 的既有分类方法，取最小 diff 方案）
- 验证：PageSchema --selfcheck + SchemaRunner --selfcheck + `cmd //c run-tests.bat`（134 全绿，含新增分报断言用例）

### Commit 3（docs+catalog）：四点六尾项——13 个内部件补页并入目录
- 新建 13 篇 `docs/components/<name>.md`：richtooltip、richtooltipmanager、floatfield、splitbutton、tristatecheckbox、styledlabel、row、column、grid、panel、section、split、space（模板照基础件最小页：中英标题/一句话/基本用法 java 块[真编译]/属性或方法表/自检命令行；内容逐项对源码公共 API，无截图可缺）
- `tools/CatalogGen.java`：上述 13 项从 EXCLUDED 移除（注释随页更新归属）；重新生成 components.json（count 121→134）
- 13 项的 selfCheck 必须在 run-checks.bat（逐项核对，缺则补行，TOTAL 相应增加——**先 grep 实况再定**）
- `docs/framework/api-checklist.md` 对账同步
- 验证：CatalogGen 三命令绿（--selfcheck/--verify/生成）；DocSnippetCheck 绿；全量 run-checks（数量以实况为准）绿

### Commit 4（评估）：四点七#2 当下可验项
- SERVER_VERSION 与 pom.xml version 一致性：grep 实测并把结果写入本批报告（若不一致→修）；javadoc jar 排除项标注"发版时 mvn 环境执行核验命令"（命令已在 master plan，无 mvn 本机跳过如实记录）

### Commit 5（登记）
- CHANGELOG [未发布] + 根 progress.md 批次段（含上述哈希与验证证据）

## Self-Review

- 13 页是同形批量工作（单实现者一批）符合 SDD 批量派发原则；#6 的共享提取取最小 diff 方案避免动 UiRenderTool 公共面。
