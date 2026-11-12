# 批次 B：实时数据流/增量更新族（Wave 7）设计

- **日期**：2026-11-12
- **状态**：已批准（范围=全量 13 件——范围菜单未获作答，按用户「按顺序处理遗留项」总指示与推荐口径执行；两节设计均经用户确认）
- **来源**：审计 F 组 4 项（P1）+缺陷清单 #5「整批重建代替增量更新」（docs/superpowers/2026-11-07-api-completeness-audit.md :68-74/:117/:1614 批次 B 定义）
- **分支**：`feat/b-live-data`（自 main@d3dbeac）
- **性质**：新增增量更新 API——图表监控核心 6 件+组合层 7 件；两处深水（ControlChart 缓存陷阱封闭/Sparkline tween 绕开）

## 1. 图表监控核心 6 件

| # | 组件 | API | 设计 | 验收钉 |
|---|---|---|---|---|
| 1 | AstSparkline | `appendValue(double v)`+`setMaxPoints(int)` | 追加+超窗滑出；**绕开 tween**（现 setValues tween 使滚动整线抖动——append 直接更新模型+repaint 不启插值通道）；setMaxPoints 默认 200，<1 IAE | 尾部正确/首部滑出/maxPoints 边界；无 tween 通道启动断言；连续 append 千次稳定 |
| 2 | AstControlChart | `appendSample(double v)`+`setMaxSamples(int)` | **不走基类 appendData**（陷阱：缓存失真）——追加+滚动窗口（默认 500）+控制限按窗口重算+Mr 链增量+缓存正确失效；appendData 误用封闭（覆写为正确行为或不可达+指引） | 控制限==窗口重算值（钉）；违例规则仍检出；陷阱封闭钉 |
| 3 | AstKpiBoard | `updateKpi(String title, double value)` | 按 title 单卡更新；**count-up 从当前值起步**（现 setKpis 整墙从 0 重滚——缺陷修复口径）；未命中 no-op（javadoc 注明） | 仅目标卡动画（他卡动画起点不动钉）；未命中 no-op |
| 4 | AstToolLifeView | `updateUsage(ToolItem t, int used)` | 更新+视图刷新+getCountByStatus 同步 | 计数与视图一致钉 |
| 5 | AstHeatmap | `setValue(int row, int col, double v)` | 单格更新+repaint（布局零重算）；越界 IOOBE | 单格生效+布局缓存不动+越界钉 |
| 6 | AstWaferMap | `setDieCode(int row, int col, int code)` | 单 die 更新+图例计数 rebucket+repaint；越界 IOOBE | 计数迁移钉（旧类 −1 新类 +1）+越界钉 |

## 2. 组合层 7 件

| # | 组件 | API | 设计 |
|---|---|---|---|
| 7 | AstTree | `appendChild(TreeNode parent, TreeNode child)`/`removeNode(TreeNode n)` | 模型变更触发 rebuildFlatRows+repaint（现仅 setRoot）；展开状态按节点身份保留；remove 根节点 IAE |
| 8 | AstDeviceMonitorView | `removeDevice(String deviceId)` | 单设备移除（setStatus 增量已有）；未命中 no-op |
| 9 | AstTransfer | `setData(List<Item> items)` | 全量重灌口（现仅构造注入——异步加载换列表场景）；选中态清空 |
| 10 | AstFilterBar | `setOptions(String label, List<String> options)` | 按 label 单字段重建 SELECT（非整 bar）；当前值不在新选项集→回落首项+onParamsChanged 触发；label 未命中 IAE |
| 11 | AstScheduleBoard | `addOrder(WorkOrder o)` | 单工单追加（现 setOrders 全量）；冲突/布局增量 |
| 12 | AstAndonBoard | `addCall(AndonCall c)` | 单呼叫追加（现 setCalls 全量）；onCallChanged **不**触发（程序灌入≠用户操作） |
| 13 | AstHandoverLog | `addEntry(HandoverEntry e)` | 单条目追加（现 setEntries 全量）；滚动到底 |

每件 selfCheck 钉：增量后模型/视图/计数一致；no-op/IAE 边界。

## 3. 交付面

demo：监控实景一页集中演示（Sparkline 滚动+ControlChart 采样 Timer 推送）+组合件并入各页。docs：13 篇方法/事件节（DocSnippetCheck 编译校验）。offline.html 同步+全量模式扫描收口（Wave4/W6 口径）。CHANGELOG [未发布] 段 feat 条目累积（1.13.0 与散项小波合并后统一发版）。

## 4. 任务分组（3 个）

T1＝图表监控核心 6 件（深水两件在内）；T2＝组合层 7 件；T3＝交付面收口。

## 5. 不做

批次 B 定义中的其余两项已随 Wave6 交付（图表族点击回调/HoverInfo 提 public）；批量口增强（如 Transfer 增删单项）——YAGNI，审计未点名。

## 6. 兼容性

纯新增 API；KpiBoard「从当前值起步」为缺陷修复（现整墙重滚 0 系缺陷）；零视觉面变化（既定动画语义修正除外）。
