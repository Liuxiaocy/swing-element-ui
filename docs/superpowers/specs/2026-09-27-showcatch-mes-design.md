# Demo Showcase 新增内容全量补齐 设计+实施计划（合并文档）

日期：2026-09-27
状态：生效中
来源：用户需求「所有新增内容的 demo 演示」。盘点：showcase 注册 71 组件，但近期里程碑新增的 11 个组件**全部未注册**，且已注册图表缺双轴/实时能力演示。
**文件纪律：仅触及 `src/org/swelement/demo/ComponentShowcase.java`（+必要 ShowcaseSections 只读复用）；零生产代码改动；build.bat/run-checks.bat 不动。**

## 1. 缺口清单与演示设计

### 1.1 新组件单元（11 个 reg 项）

| 组件 | 类目 | 演示设计 |
|---|---|---|
| AstControlChart | CAT_CHART | 单值样本 + CL/UCL；**开关**：显示 MR 副图（setShowMr）、判异规则组合（全四/仅 R1）、**自定义规则按钮**（如「连续 3 点递增」addCustomRule）→ hover 归因演示 |
| AstParetoChart | CAT_CHART | 不良项帕累托（柱+累积线+80% 线），样本贴近 MES 不良分类 |
| AstWaferMap | CAT_CHART | 晶圆图 + **比对模式开关**（双晶圆 die 级差异） |
| AstGantt | CAT_CHART | 工单工序甘特（并行工序/依赖），导出按钮 |
| AstDescriptions | CAT_DATA | 工单详情描述列表（含 badge/时间等变体） |
| AstUpload | CAT_DATA | 附件上传：UploadHandler 模拟传输（随机进度/成败），取消/重试/移除全交互 |
| AstContextMenu | CAT_NAV | 表格行右键菜单（复制/导出/详情） |
| AstScanField | CAT_INPUT | 扫码录入（回车解析 → 追加行演示） |
| AstDynamicForm | CAT_FORM | MES 开柜检点表（schema 驱动 + 校验） |
| AstWizard | CAT_FORM | 设备点检向导（步骤校验 + 完成） |
| AstAlarmPanel | CAT_FEEDBACK | 报警面板（级别/确认/静音交互） |
| AstListPage | CAT_DATA | 检查是否已有等价列表演示；若无 → 工单列表页单元 |

### 1.2 已注册组件的能力扩展

- **双轴**：demoLineChart / demoBarChart / demoScatterChart 各加「副轴」开关——第二系列
  `setSeriesAxis(s, 1)` + `setSecondaryAxisName`（样本量纲分离：件数 vs %），默认关（零回归不影响既有观感）。
- **实时跟随**：demoLineChart 加「实时」开关——`javax.swing.Timer` 100ms `append(时间戳, 值)`
  + `setWindowSize(40)`，窗口滑动曲线平滑左移（ChartData 实时 API 展示）；开关关时停止定时器。
- 树表格：AstTable 单元内加「树形层级」样本区（BOM 三层 addRow(parent,...) + 展开交互）。

## 2. 约定与验证

- 严格匹配既有范式：`reg(CAT_x, "类名", "中文名", "中英 keywords", factory)`（keywords 含
  MES 检索词：晶圆/比对/SPC/判异/帕累托/甘特/上传/扫码/报警/描述/向导/点检）、
  `vstack/caption/row/lbl/fixed/chartCompare/exportPngButton` 助手；图表单元配 `chartCompare`
  明暗对照；匿名内部类风格与周边一致（Java 8）。
- 样本数据 MES 化（工单/批次/产线语义），数据在单元内自建，不引生产代码。
- **smoke 验证（本任务新增，不进 build.bat）**：`main` 支持 `smoke` 参数——headless 遍历
  全部 reg 项工厂构建面板断言非 null（捕获样本数据/NPE 类错误）；实现者与审查者必跑，
  报告附输出。
- 每任务收尾 `cmd //c build.bat` → 0（编译门禁 + SampleCodeCheck/DocSnippetCheck 不回退）。

## 3. 任务分解

### Task 1: 图表家族（4 新单元 + 3 双轴扩展 + 实时）
- [ ] ControlChart/Pareto/WaferMap/Gantt 单元 + Line/Bar/Scatter 双轴开关 + Line 实时跟随。
- [ ] build.bat → 0 + smoke 全绿。提交 `feat(demo): 图表家族新增能力演示——SPC/双轴/实时（showcase 补齐 1/3）`

### Task 2: 数据/表单/反馈/导航（7 新单元 + 树表格）
- [ ] Descriptions/Upload/ContextMenu/ScanField/DynamicForm/Wizard/AlarmPanel/ListPage + 树表格区。
- [ ] build.bat → 0 + smoke 全绿。提交 `feat(demo): MES 组件演示补齐——上传/扫码/向导/报警（showcase 补齐 2/3）`

### Task 3: smoke 收口与巡检
- [ ] smoke 覆盖断言增强（单位数统计输出「共 N 项全部构建成功」）；全量 smoke + 既有搜索过滤
  回归（新项可按关键词检出——断言 registry 关键词命中）。
- [ ] build.bat → 0。提交 `feat(demo): showcase smoke 验证入口与检索断言（showcase 补齐 3/3）`
