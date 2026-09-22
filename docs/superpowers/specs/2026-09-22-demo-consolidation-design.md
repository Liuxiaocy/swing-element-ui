# Demo 收敛设计（§13 落地）：ComponentShowcase 单一入口 + 展示矩阵 + 示例代码查看

日期：2026-09-22
状态：待评审
决策记录：方向沿用 2026-09-21 布局体系 spec §13（已评审批准的三点——单一入口/多功能展示矩阵/示例代码查看）；本 spec 补齐"届时单独设计"的示例代码方案与退役路径。随批落地三处档位字面量收尾（P3 终审遗留）。

---

## 1. 现状与问题

- `src/org/swelement/demo/` 48 个文件（47 个 *Demo + ComponentShowcase），同一组件演示逻辑维护两处——改组件要改两次 demo；10 个 demo 还各自复制私有 `section()`（P1 已库化为 AstSection）。
- run-checks.bat 以 `--selfcheck` 参数调用 47 个 demo（分母 145 中的 50 条），demo 内合计 **290 条 assert**——退役前必须逐条判定去向，禁止静默丢弃测试覆盖。
- ComponentShowcase（唯一总览）已有 55 entry/7 分类注册表、selfCheck 覆盖 55/55、Robot 实测可用；布局分类页（P2）已示范"实景页"模式。

## 2. 目标与非目标

**目标**：ComponentShowcase 成为唯一 demo 入口；每组件页具备"多功能展示矩阵 + 示例代码查看"；290 条断言全部有去向；run-checks 收编后全绿。

**非目标**：不追求 55 个组件页一次性全部矩阵化（分期，见 §5.2）；不改任何组件行为；不引入第三方代码高亮库（零依赖，纯 Swing TextPane 着色可后置）。

## 3. 三处档位字面量收尾（随批）

AstSegmented:61 / AstSplitButton:61 私有 `{40,32,28}` 与 AstPagination `TIER_BTN_H` 迁 `theme().getControlHeight(SizeTier.of(tier))`（Pagination 按钮宽 36→40 已是裁定值，宽度来源维持本地常量并注释"宽度非控件档语义"）。数值零变化。

## 4. 断言审计与迁移规则（290 条逐条判定）

| 判定 | 去向 | 预估主体 |
|---|---|---|
| 组件行为覆盖，且组件 selfCheck 已有等价断言 | 随 demo 删除 | 多数 |
| 组件行为的**独有**覆盖（组件 selfCheck 缺失） | **迁回组件 selfCheck**（java -ea 门禁最强处） | 少数 |
| 组合/交互级价值（跨组件、动态交互时序） | **迁入 ComponentShowcase selfCheck** | 少数 |
| 纯视觉摆设无断言 | 直接删 | — |

执行方式：逐 demo 审计表（demo、断言数、三类去向计数、迁移落点 file:line），存 spec 附录并随提交。**验收硬线**：退役后全库 `grep -c "assert " 总数不得低于退役前减去已删除 demo 内的重复覆盖数`——即"净损失 = 0 允许，重复覆盖删除需逐条列出依据"。

## 5. ComponentShowcase 增强

### 5.1 展示矩阵机制（标准分区件）

新增 `ComponentShowcase` 私有静态帮手 `section(...)` 已有——补三个标准分区工厂，供各组件页复用：

- `sizeTierRow(JComponent... controls)`：一行同档控件（Row 组装），标注 LARGE/DEFAULT/SMALL 档位切换按钮（setSize(SizeTier) 实时切换）；
- `themeCompare(...)`：明暗主题对照双栏（利用既有主题切换器机制，同页双面板各锁一个主题）；
- `interactionArea(...)`：典型交互演示区（各组件自带）。

**分期**：本 spec 落地机制 + 8 个核心组件试点（Button/Input/Select/DatePicker/Dialog/Table/Pagination/Form——企业软件高频面）；其余组件页维持现状，矩阵化属后续渐进（不设期限）。

### 5.2 示例代码查看（设计定案）

**方案：内嵌代码常量 + 双击/按钮弹出查看器。**

- 每个 entry 注册表增加可选 `String codeSample` 字段；试点组件页提供与页面内容一致的用法代码（8-20 行精华片段，非全页源码）。
- 查看器：模态 AstDialog + JTextArea（等宽字体、只读）+ "复制到剪贴板"按钮。
- **防漂移**：扩展 `tools/DocSnippetCheck`（或新 `tools/SampleCodeCheck`）——校验每段 codeSample 中出现的 `Ast*` 类型名在 src 真实存在且其展示的构造器/方法签名与组件公开 API 匹配（FQCN+签名级校验，照 DocSnippetCheck 既有模式），挂入 build.bat。
- 选择理由：内嵌与页面同处维护（改组件页时顺手改示例），运行期读取 src 则把发布物与源码树耦合；签名级校验兜住漂移。

## 6. 退役路径

1. 断言迁移完成（§4）且 showcase 增强（§5）合入后，`git rm` 47 个 *Demo（MacTrafficLightsDemo 已于 P2 删除）。
2. run-checks.bat 删 50 条 demo 条目，分母 145→95（145−50；showcase 单条保留）；`sed + unix2dos`。
3. `build.bat` 若引用 demo 源码收集（argfile 收 src 全部）自动收窄，无需改；`tools/DocSnippetCheck` 的 demo 文档扫描范围同步核查。
4. README.md/progress.md/CHANGELOG.md：demo 入口说明改 showcase 唯一；progress 记批次。
5. demo 包仅剩 ComponentShowcase。

**验收硬线**：全量绿（分母 ~95）；`ls src/org/swelement/demo` 仅 ComponentShowcase.java；README 无 *Demo 引用。

## 7. 任务划分（供 writing-plans 拆解）

| 批次 | 任务 | 内容 | 验收 |
|---|---|---|---|
| 收尾 | T0 | 三处档位字面量迁移 getControlHeight（§3） | 数值零变化；grep 字面量数组零命中 |
| P4 | T1 | 断言审计与迁移（§4，47 demo 逐个过） | 审计表 + 净损失为零 |
| P4 | T2 | 展示矩阵机制 + 8 组件试点（§5.1） | 试点页 Robot/目视 + selfCheck 绿 |
| P4 | T3 | 示例代码查看 + 签名校验工具（§5.2） | 试点组件 codeSample + 校验挂 build |
| P4 | T4 | 47 demo 退役 + run-checks/README 收编（§6） | 分母 ~95 全绿；demo 包单文件 |
| P4 | T5 | 整分支终审 + finishing | — |

T1 → T2/T3（并行）→ T4 → T5。

## 8. 风险

| 风险 | 缓解 |
|---|---|
| 290 条断言审计遗漏独有覆盖 | 逐 demo 审计表 + 净损失硬线 + 双人（实施/评审）核对 |
| run-checks 分母大改引发脚本错误 | sed 后 unix2dos；分母与条目数一致性断言入报告 |
| codeSample 漂移 | 签名校验工具挂 build 门禁 |
| showcase 单文件膨胀（已 2400+ 行） | 分区工厂/查看器独立文件（demo 包内新辅助类允许——非"独立组件 demo"） |


---

## 附录：断言审计表（2026-09-22 实际执行结果，随 T4 入库）

- 附录 A：A-L 批（17 demo，138 条：DUP 113 / UNIQUE 14 / STALE 11）—— [audit-batch-AL.md](audit-batch-AL.md)
- 附录 B：M-Z 批（30 demo，162 条：DUP 128 / UNIQUE 24 / STALE 10；其中 14 demo 为零断言纯目视页）—— [audit-batch-MZ.md](audit-batch-MZ.md)
- 合计 300 条，净损失 0（UNIQUE 38 条迁移落点明细见各表"UNIQUE(迁至)"列与终审核验记录）。
- 附注：audit-batch-MZ.md 的 AstTabs/AstTimePicker 行含 T1-MZ 评审整改标注；AstTable 行为控制器接手补记。


## 跟进项（2026-09-22 T2/T3 交付时记录）

- **codeSample 校验升级**：SampleCodeCheck 当前为名称级（类型存在 + 方法名并集），参数个数/顺序不受检（DIALOG 案例实证漏报）。跟进方案：样本均为语句型片段，加 owner 声明前导即可接入 DocSnippetCheck 式真实编译校验。已在其 javadoc 声明漏报面。
- **themeCompare 生产化**：暗色快照方案（全局 ThemeManager 单例下双主题锁不可行的替代），isCapturing 守卫不可重入、无自动化覆盖——转 T2 全量矩阵化时一并处理。
