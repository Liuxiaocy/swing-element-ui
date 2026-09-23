# swing-element-ui 面向硅片半导体 MES 的差距分析（需求基线）

日期：2026-09-23
状态：已确认（作为 MES 行业化全部子计划的需求基线）
结论来源：全库探查（组件清单 / 主题体系 / 基础设施 / 性能 / 质量五维度）+ 半导体硅片 MES 领域需求对照

## 1. 现状定位

- 71 组件（56 widget + 15 图表），JDK 8，零第三方依赖，纯自绘。
- 主题体系：双主题 + 客户换肤（`Theme` 接口注册）+ 全状态 WCAG AA 对比度断言。
- 质量体系：`selfCheck()`（51 入口）+ `build.bat` / `run-checks.bat`（121 项）+ DocSnippetCheck。
- 底座可复用：`chart/` 的 Scale/ColorScale/ChartZoom 引擎、`AstListPage` 列表页模板、AstSteps/AstTimeline。

## 2. 六类缺口（按严重度）

### 2.1 行业专域可视化（最大空白，全部不存在）
- **Wafer Map 晶圆图**：die 网格、good/bad/edge 着色、notch 定位、die 悬停信息、批次比对。
- **SPC 控制图**：CL/UCL/LCL 参考线、判异规则标点、Cp/Cpk 标注。前置：折线图无参考线 API。
- **甘特图**：设备排程 / 工单工序时间轴，无任何现成基础。
- **双 Y 轴**：全库无（已验证）。Pareto 柏拉图（质量周报标配）依赖它。

### 2.2 实时数据基础设施（7×24 车间场景，目前为零支持）
- EDT 安全异步任务封装：全库零 `SwingWorker` 引用。
- 防抖/节流：全库零命中。
- 表格/图表增量刷新约定：无轮询/数据监听基础设施。

### 2.3 大数据表格（批次表是 MES 最高频界面）
- 导出：无 CSV/Excel 导出（仅图表 PNG）。
- 右键菜单：全库无 JPopupMenu 风格化封装（已验证）。
- 合并单元格：`setSpan` 数据 API 保留、2.0 内核不渲染合并视觉（AstTable.java:80）。
- 表头筛选漏斗 UI：筛选内核有、表头入口 UI 未重实现（AstTable.java:81-83）。
- 列宽运行时不可调：`AstTableColumn.width` 为 `public final int`（已验证），无列配置持久化。
- 虚拟化：Select 无远程搜索、Tree 无懒加载/过滤、表格无 10 万行级优化。

### 2.4 i18n（越晚做迁移成本越大）
- 无 ResourceBundle/资源文件，UI 文案硬编码中文；硅片行业台资/外资厂中英双语常为合同级硬需求。

### 2.5 车间输入效率
- 扫码输入：扫码枪为键盘仿真，无专用封装（自动聚焦/回车提交/连扫防抖/失败反馈）。
- Descriptions 描述列表缺失（批次/工单详情页高频）。
- 表格编辑器为纯文本覆盖层，无类型化编辑器（下拉/数字/日期）与 Excel 粘贴批量录入。
- 打印：`java.awt.print` 零引用（随工单 travel card、cassette 标签）。

### 2.6 工程化保障
- 无 JUnit、无 CI、javadoc 覆盖 22%；HiDPI 未实测（车间一体机分辨率杂）；触屏场景无指引。

## 3. 已确认存在的半成品（补齐即用）
- 冻结列（已实现，javadoc 76-77 行"暂不渲染"表述过时）、合计行、组列表头、行展开详情。
- 表单同步校验（跨字段/异步校验在官方路线图 M2/M3）。
- AstCascader（仅单选）、AstTransfer、日期/时间范围选择。

## 4. 优先级原则
1. P0 = 不做无法承载 MES 业务的：专域可视化（参考线 API→SPC 先行）、实时性基础设施、表格企业级补齐、i18n 框架、MES 图标。
2. P1 = 强烈建议：Descriptions、扫码封装、虚拟化、打印、跨字段校验、表格录入增强。
3. P2 = 体验深化：告警面板/看板、Wizard、动态表单、Upload、树表格、多选级联、可关闭 Tabs、列宽拖拽、工程化（JUnit/CI/HiDPI/触屏）。

## 5. 全局硬约束（所有子计划隐含遵守）
- 零第三方依赖、JDK 8 语法（`--release 8`）。
- 仅 EDT 绘制与状态变更；动画统一走 AnimationClock/Animator，禁止私建 `javax.swing.Timer`。
- WCAG AA 对比度（文字 ≥4.5:1，非文本 ≥3:1），selfCheck 全状态断言。
- 间距只用 `Space` 枚举/语义 token，尺寸档位只用 `SizeTier`（确定性四律）。
- 新组件必须有设计文档（specs/）+ 实施计划（plans/）+ selfCheck + build.bat 集成。
- 文档示例必须过 DocSnippetCheck（真实编译）。
