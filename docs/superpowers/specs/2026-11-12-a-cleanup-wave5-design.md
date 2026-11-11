# 批次 A 收尾清理（Wave 5）设计

- **日期**：2026-11-12
- **状态**：已批准（两节设计均经用户确认；范围裁定＝甲组全量+1.12.0 发布，批次 B 点击回调族留 Wave6 立项）
- **来源**：Wave1-4 各终审遗留库级项 + Wave4 合并前门禁复验新发现（时序探针 flake）
- **分支**：`feat/a-cleanup-wave5`（自 main@50476b9）
- **性质**：框架根治一处/工具加固/迁移/文档/基线/发布——清账收官波

## 1. 范围与验收（5 散件 + 发布）

### ① 门禁时序探针 flake 加固

| 项 | 修法 | 验收 |
|---|---|---|
| edtAwait/hover 探针在满载门禁下偶发超时（Wave4 合并前 3 轮实证：每轮各失败 1 项且每次不同——AstInput 焦点 3s 超时/AstDescriptions tooltip hover，两项单独复跑各 3/3 绿） | **run-checks 门禁级重试一次**：`run_one` 失败（rc≠0）时标注 `RETRY` 复跑一次，以末次结果计（两次均失败才算失败）；探针超时参数不动（3s 对真实失败仍快速暴露，34 处 edtAwait 调用点零改动） | 人为注入一次瞬时失败（临时探针）→门禁输出含 RETRY 且终态绿、注入持续失败→终态红（重试不吞真失败）；2 轮全量门禁零 flake |

### ② AstListPage 11 处弃用 import 迁移

| 项 | 修法 | 验收 |
|---|---|---|
| 11 个 demo 文件 `import org.swelement.ui.AstListPage`（弃用薄别名）：DataPages:953 工单模板**真使用**；其余 10 处待核（真用改 `composite.AstListPage`，纯残留删除）；弃用垫片 javadoc「demo 三处实景即兼容基线」句随迁更新 | 逐文件核用改删 | 全库 demo 零 `ui.AstListPage` 引用（grep 收口）；showcase 功能不回归 |

### ③ dark 窄带 0.30–0.50 文档量化（不加代码）

| 项 | 修法 | 验收 |
|---|---|---|
| Wave4 T2 遗留「库级缺口」——核实结论：**数学不可兼得带，非启发式可修**（填充亮度落带内时「描边对白点 ≥3」与「对填充 ≥3」无解；Wave4 B2⑦ 探针已钉「首要约束保持」） | 公共 `AstSlider.deriveTrackInk/deriveThumbBorderInk` javadoc 量化带界与保证语义；guidelines §1.6 补注一句 | 两处落地；**不加代码**（带不可修，加代码即骗探针） |

### ④ 框架 addNotify 补发（本波唯一行为风险项）

| 项 | 修法 | 验收 |
|---|---|---|
| 组件出层期间切主题→重新入层只重挂监听不补发回调→29 文件 onThemeUpdated 派生缓存陈旧（Wave4 B2 以主题身份键修了 3 件，余 26 件仍潜在） | `AstAbstractComponent` 记录 `lastThemeSeen`（updateTheme 时更新）；`addNotify` 重挂监听后若 `ThemeManager.current != lastThemeSeen`→补发一次 `onThemeUpdated(lastThemeSeen, current)`。dispose 终态既有拦截不动 | 新探针钉（先红后绿+变异验证）：组件出层→切主题→重新入层→派生缓存取新主题值；全量门禁回归；29 文件受益方抽查（如 AstProgress/AstCircularProgress/AstSlider 之外任一 onThemeUpdated 缓存件） |

### ⑤ C1-C4 像素基线扩容

| 项 | 修法 | 验收 |
|---|---|---|
| Wave4 C1-C4 四件视觉变化（Transfer 圆角边框/Carousel 箭头描边/Table 合计线/AstForm 兜底边框）无基线看守 | VisualBaselineCheck 清单扩容 4 条场景（场景构造以组件实景可渲染为准） | 门禁含 4 新基线项且绿；`--refresh` 入基线后漂移可检出 |

### ⑥ 1.12.0 发布（T4）

| 步骤 | 内容 |
|---|---|
| 1 | pom.xml `1.11.0`→`1.12.0` |
| 2 | CHANGELOG `[未发布]`→`[1.12.0] - 2026-11-12`（九批条目转正；本波五散件条目并入） |
| 3 | 全量门禁 1 轮绿（重试机制已在 T2 验证） |
| 4 | commit + tag **v1.12.0**（恢复打 tag 纪律——v1.10.0 有、v1.11.0 漏打）+ push main & tag |

不含 Maven Central 发布（未请求；后续另立任务）。

## 2. 任务分组（4 个，依赖有序）

T1＝④框架补发+探针+回归（唯一行为风险先做）；T2＝①门禁重试+②AstListPage 迁移（重试先于后续所有门禁运行）；T3＝③文档量化+⑤基线扩容；T4＝⑥发布收官。

## 3. 兼容性

④零公开 API 变化（protected 回调既有签名；补发仅在「出层期间主题确实变了」时发生，old≠new 保证），29 文件受益方零改动；①纯 tools；②纯 demo；③⑤纯文档/基线；发布即版本坐标变化（交付本体）。
