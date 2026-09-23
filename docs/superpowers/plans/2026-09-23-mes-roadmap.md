# MES 行业化改造路线图（计划总纲）

> 本文件是"计划的总计划"：把需求基线拆成可独立交付的子计划清单与依赖关系。
> **它本身不可直接执行**——每个子计划启动时按 superpowers 工作流各自产出详细实施计划
> （brainstorming（如需）→ 设计文档（新组件必须）→ writing-plans → subagent-driven-development）。

**Goal:** 让 swing-element-ui 具备承载硅片半导体厂商 MES 前端的能力。

**Spec（需求基线）:** `docs/superpowers/specs/2026-09-23-mes-industry-gap-analysis.md`

## 全局约束（所有子计划隐含遵守）

见 spec §5：零依赖、JDK 8、仅 EDT、AnimationClock 统一动画、WCAG AA 对比度 selfCheck 断言、
Space/SizeTier token 硬规则、新组件必备设计文档+selfCheck+build.bat 集成、文档示例过 DocSnippetCheck。
每个子计划的验证门禁统一为：`build.bat`（编译+全组件 selfCheck）与 `run-checks.bat`（121 项+DocSnippetCheck）全绿。

## 阶段一（打地基）：5 个子计划

| 编号 | 子计划 | 范围摘要 | 前置依赖 |
|---|---|---|---|
| P1-A | 实时性基础设施 | `org.swelement.util.Debouncer` / `Throttler`（防抖/节流工具，`java -ea` 可测）；`org.swelement.framework.AsyncTasks`（SwingWorker 封装：后台取数→EDT 回调→异常统一处理→与 AstLoading/AstProgressOverlay 对接约定）；`docs/framework/` 增补使用页 | 无 |
| P1-B | **MES 图标扩展**（已详规，可立即执行） | `AstIcon.Type` 追加 27 枚 MES 图标（设备状态/晶圆物料/工艺参数/批次操作/扫码流转五组），全部矢量自绘 | 无 |
| P1-C | 表格企业级补齐 | ① CSV 导出 + 剪贴板 TSV 复制；② 合并单元格渲染补齐（`setSpan` 落到 AstTableCore 绘制）；③ 表头筛选漏斗 UI（FILTER_FILLED 图标 + AstPopover 筛选面板）；④ `AstContextMenu` 右键菜单组件（风格化 JPopupMenu：项/分隔线/disabled/danger）；⑤（可选）列宽拖拽 + 列配置持久化。建议按 ①→②→③→④ 顺序，各自独立提交 | ③ 可复用 AstPopover（已有）；④ 独立新组件 |
| P1-D | 折线图参考线 + SPC 控制图 | ① `AstChart` 参考线 API（`addReferenceLine(value, label, 样式)`：虚线/颜色 token/标签位置，散点/折线/柱状通用）；② `chart/` 统计工具（均值/σ/移动极差/UCL/LCL/Cp/Cpk）；③ `AstControlChart`（I-MR 图：CL/UCL/LCL 三线、判异点标红（先做 Nelson 1-4 规则）、Cp/Cpk 摘要角标） | 无（建议最先做 ①，独立可交付） |
| P1-E | i18n 框架 + 首批迁移 | `AstMessages`（ResourceBundle 承载 + Locale 切换 + 缺 key 回落 zh-CN）；首批提取公共文案：AstMessage/AstMessageBox/AstPagination/AstForm 内置校验文案/AstTable 空态；全量 88 文件迁移另列后续批次 | 无 |

**阶段一验收**：门禁全绿；MES 试点两页（批次列表页、SPC 图页）可用现有组件 + 新能力拼出；
新公开 API 均有文档示例且过 DocSnippetCheck；benchmark-results.json 无性能回退（表格静态帧 <1ms 量级不劣化）。

## 阶段二（行业化）：6 个里程碑（每项立项时先 brainstorming + 新组件设计文档）

| 编号 | 里程碑 | 范围摘要 | 前置 |
|---|---|---|---|
| P2-A | Wafer Map 晶圆图 | die 网格布局（矩形 die + notch/flat 标记 + 圆形轮廓裁剪）、ColorScale 着色、die 悬停 tooltip（复用图表 TipRow）、双 map 叠加比对模式；底座复用 `chart/ColorScale` + HeatmapData 思路 | P1-D 的图表改造经验 |
| P2-B | 甘特图（只读版） | 资源行 × 时间轴模型（GanttData/GanttRow）、状态色块、今日线、hover 提示；拖拽调度后置 | 无 |
| P2-C | 双 Y 轴 + Pareto 图 | `AstChart` 第二 Y 轴（右侧、独立 Scale、图例归属）、AstParetoChart（柱 + 累积折线 + 80% 线） | 建议 P1-D 先行（同图表基类改造） |
| P2-D | Descriptions 描述列表 | 键值对高密度展示：边框/无边框两形态、多列、跨列 span、label 对齐 | 遵守确定性四律（Space 枚举） |
| P2-E | 扫码输入封装 | 基于 AstInput 的 `AstScanField`：自动聚焦、回车提交、连扫防抖（复用 P1-A Debouncer）、失败反馈（shake + Message） | P1-A |
| P2-F | 打印封装 | `PrintUtil`：组件转 Printable（表格分页打印）、travel card/标签模板约定 | P1-C（合并单元格渲染，汇总表打印需要） |

## 阶段三（体验深化）：里程碑池（按 MES 试点反馈排序，逐项立项）

- 虚拟化：AstSelect 远程搜索 + 大列表窗口化、AstTree 懒加载 + 过滤、表格 10 万行级基准（BenchRunner 探针先行）。
- 表单：跨字段/异步校验（官方路线图 M2/M3 提前）、动态表单（specs JSON 驱动）。
- 表格录入：类型化编辑器（下拉/数字/日期）、Excel 粘贴批量录入、脏行标记与批量提交约定。
- 看板：告警面板组件（等级色 + 呼吸动画 + 确认交互）、设备状态看板模板。
- 导航：Wizard 向导模板（AstSteps + 内容区 + 状态管理，仿 AstListPage 模板先例）、可关闭 Tabs。
- 其他：Upload 组件、树形表格、多选级联、`AccessibleContext` 评估、HiDPI/触屏真机实测、
  headless 回归（selfCheck 挂 CI）、长时运行内存探针（7×24 挂机）、javadoc 补公共 API 至全覆盖。

## 执行方式

- 每个子计划独立分支/worktree（`using-git-worktrees`），任务级派遣子代理（`subagent-driven-development`），
  任务间两阶段审查（spec 审查 + 代码审查），严重问题阻塞进度。
- 提交节奏：每任务一提交（TDD：RED→GREEN→REFACTOR→commit），门禁脚本全绿才合入 main。
- 顺序建议：P1-B（图标，零依赖速赢）→ P1-D①（参考线 API）→ P1-A → P1-C → P1-D②③ → P1-E；
  阶段二在阶段一验收后滚动立项。
