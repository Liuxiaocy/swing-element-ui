# 长尾 Wave16 图表轴与状态控制收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 图表轴与状态控制域收尾 32 组件级 API/16 组件（轴范围×dataZoom 契约/固定限×Nelson σ 反推/Sankey 自动订阅/Pie·Scatter·Treemap·WaferMap 等全族），交互风险最高波。

**Architecture:** 轴范围=钉死域覆盖派生+dataZoom 分数相对钉死域；固定限=压制 rebuild 派生+σ 反推 (UCL−CL)/3；Sankey=订阅既有 addListener 惰性失效+单点 repaint；显隐/高亮/可见性=既有私有机制门面化（不另起状态源）。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+dispatchEvent 直派交互钉+像素断言）。

**Spec:** `docs/superpowers/specs/2026-11-17-w16-chart-axis-control-design.md`

## Global Constraints

- 纯新增为主；**一处行为变化 CHANGELOG 声明（T5 落）：Scatter setXYSeriesVisible 使基类门面对 scatter 可用（原抛 no chart data）**
- 语义 javadoc 写死清单：YRange=值域语义（horizontal 值轴是 X）/setXRange 钉死域为 dataZoom 分数基准/钉死域与 niceTicks=精确/ControlChart fixed 仅 I 模式+σ=(UCL−CL)/3 限不随 rebuild 重算/HighLight 优先于 hover/Sankey 重排后点击命中态随新布局/Treemap setChartData 换根不派发/QrCode requiredVersion EC 入签名
- 交互钉一律 **dispatchEvent 直派**（MouseEvent 离屏可直派；KeyEvent 真窗焦点授予前置——W11 R4 口径；勿用 java.awt.Robot——游戏反作弊吞合成输入）
- **变异日志落盘**（AssertionError 原文+md5 与 green 互异）；RED=编译红；探针不入库
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED；**GATE_EXIT 落盘**）；成片鼠标/键盘钉失败先 tasklist 查 UAGame.exe+全屏用户窗（在跑即环境致因按挂账口径报告）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- 分支 `feat/w16-chart-axis-control`；提交信息中文随库内先例；不改 progress.md

---

### Task 1: 轴范围族（Bar/Line/Scatter）

**Files:**
- Modify: `src/org/swelement/ui/AstBarChart.java`（setYRange/setAutoRange——domain() :436 派生加钉死覆盖；horizontal 值轴是 X :438；堆叠 pos/neg 累计被取代；副轴 secDm :157-162 不涉）
- Modify: `src/org/swelement/ui/AstLineChart.java`（setXRange/setYRange——**setXRange 钉死域为 dataZoom 分数基准**（AstChart.java:717-725 zoomStart/EndIndex 按 totalCount 分数相对钉死域）；关闭 zoom 不清窗口 :686；Y 仅主轴）
- Modify: `src/org/swelement/ui/AstScatterChart.java`（同款 setXRange/setYRange——zoom 窗口外点不命中/选区绝对索引 :609/:880-931 既有口径不变）
- Test: 三文件 selfCheck

**Interfaces:**
- Produces: `AstBarChart.setYRange(double,double)/setAutoRange()`；`AstLineChart.setXRange(double,double)/setYRange(double,double)`；`AstScatterChart.setXRange/setYRange`。

- [ ] **Step 1: RED**——Bar 钉（setYRange(0,50)→值域精确 0..50（tick 不复 nice）+horizontal 模式值轴同效+setAutoRange 恢复派生+min≥max IAE）；Line 钉（setXRange 后 zoom 分数相对钉死域（setZoomRange 既有口×固定域组合）+setYRange 值域+**关闭 zoom 不清窗口**既有 :686 交互）；Scatter 钉（同 Line+窗口外点不命中既有口径回归）。
- [ ] **Step 2: 实现**——三件域覆盖字段（null=auto 派生；min≥max IAE）+domain()/值域派生处覆盖优先+Line setXRange 与 zoomStart/EndIndex 换算通道对接（读 :717-725 落定基准=钉死域）。
- [ ] **Step 3: 转绿+变异落盘**（Line 删钉死域×zoom 对接→组合钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W16-T1——轴范围族（Bar setYRange·setAutoRange/Line·Scatter setXRange·setYRange——钉死域为 dataZoom 分数基准+精确 niceTicks+horizontal 值轴语义 javadoc 写死）"`

### Task 2: PieChart 显隐高亮 + Scatter 补口

**Files:**
- Modify: `src/org/swelement/ui/AstPieChart.java`（setSliceVisible(int,boolean)/isSliceVisible(int)——私有 toggleItem :448 公开门面；setHighlightedSlice(int)——hover :512 之外持久态**优先于 hover**；「至少一个可见」守卫沿用）
- Modify: `src/org/swelement/ui/AstScatterChart.java`（appendPoint(int series,double x,double y)——XYSeries.addPoint :49 公开化通道+XYChartData dataListener :115 触发重绘入场；setXYSeriesVisible(int,boolean)——**纯门面**（XYSeries.setVisible :86 全链已过滤）——**行为变化：基类门面对 scatter 可用化随 T5 CHANGELOG**）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstPieChart.setSliceVisible(int,boolean)/isSliceVisible(int)/setHighlightedSlice(int)`；`AstScatterChart.appendPoint(int,double,double)/setXYSeriesVisible(int,boolean)`。

- [ ] **Step 1: RED**——Pie 钉（setSliceVisible(0,false)→切片消失+visibleTotal 重算+图例/标签点击三源一致（toggleItem 同通道）；全隐被「至少一个可见」守卫拒；setHighlightedSlice(2)→持久高亮**优先于 hover**（hover 其他切片时 2 仍高亮））；Scatter 钉（appendPoint→点出现+重绘+入场动画+dataListener 触发；setXYSeriesVisible(0,false)→系列隐藏全链（渲染/命中/图例）+**基类门面对 scatter 不再抛 no chart data**——行为变化钉）。
- [ ] **Step 2: 实现**（census 锚点：toggleItem :448 门面化；hover :512 与高亮字段并存规则；appendPoint 公开化+dataListener ;115）。
- [ ] **Step 3: 转绿+变异落盘**（Pie 另起状态源→三源一致钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W16-T2——Pie setSliceVisible·setHighlightedSlice 门面化（同一状态源/高亮优先于 hover）/Scatter appendPoint+setXYSeriesVisible 门面可用化（行为变化随 T5 CHANGELOG）"`

### Task 3: ControlChart 固定限+监听（设计最重）

**Files:**
- Modify: `src/org/swelement/ui/AstControlChart.java`（setControlLimitsFixed(cl,ucl,lcl)——**σ=(UCL−CL)/3 反推**；**仅 I 模式**（子组 IAE）；限不随 appendSample/setSamples rebuild 重算；getControlLimits :331 回传 fixed；Nelson :607/:202 吃反推 σ）+`clearControlLimitsFixed()` 恢复派生+`addViolationListener(Consumer<List<Integer>>)` A5 四件套（appendSample/setSamples 判异后派发快照）
- Test: 同文件 selfCheck

**Interfaces:**
- Produces: `AstControlChart.setControlLimitsFixed(double,double,double)/clearControlLimitsFixed()/addViolationListener(Consumer<List<Integer>>)`。

- [ ] **Step 1: RED**——fixed 钉（setControlLimitsFixed(10,16,4)→getControlLimits==fixed+appendSample 后**限不重算**（Nelson 判异用反推 σ=2）；σ=(UCL−CL)/3 反推判异钉（出界点检出）；子组模式 setControlLimitsFixed IAE；clear 恢复派生）；监听钉（appendSample 触发违例→快照派发）。
- [ ] **Step 2: 实现**（census 锚点：imrLimits :127 rebuild 重算/fixed 标志压制+violations :132/getControlLimits :331 回传/nelsonViolations(seq,cl,sigma) :607/:202/零变异 σ̂=0 判异空 :500 在 fixed 下不适用（σ 反推非零））。
- [ ] **Step 3: 转绿+变异落盘**（删 fixed 压制→appendSample 重算钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W16-T3——ControlChart setControlLimitsFixed（σ=(UCL−CL)/3 反推+仅 I 模式+限不随滚动重算）+clear+addViolationListener 违例快照监听"`

### Task 4: 杂项九组件（~16 API）

**Files:**
- Modify: `src/org/swelement/chart/CandleData.java`（append(Candle) 同步新增类目名/removeOldest() 同步移除首类目——两列表长度耦合 javadoc 写死）
- Modify: `src/org/swelement/ui/AstFunnel.java`（setPalette(Color...) 自建覆写字段——updateTheme :271 重解析保留覆写+AA 逐槽位）
- Modify: `src/org/swelement/ui/AstRadarChart.java`（setMax(int dim,double)——分维覆盖全局（显式优先/未设走全局——单源 axisMaxForTest :316 保持）；NaN/≤0 IAE 对齐 :425-429；类注释 :20 随改）
- Modify: `src/org/swelement/ui/AstSankey.java`（订阅 SankeyData.addListener :125——惰性失效布局缓存 :415 + ribbonCache :417 + **单次 repaint 合并去抖**；refresh() 手动口；重排后 W6 点击命中态随新布局（lastLayout 同步重建 javadoc 写死））
- Modify: `src/org/swelement/ui/AstSparkline.java`（setValueRange(min,max)/clearValueRange()——BAR 零基线 :188 钳画布+越界值钳+全等值守防改用域宽）
- Modify: `src/org/swelement/ui/AstHeatmap.java`（setValueRange/clearValueRange——着色+色条标注 :240-241 同源；setValueFormatter——tooltip :324+色条；W10 setValue 注释固定域下更新）
- Modify: `src/org/swelement/ui/AstTreemap.java`（addDrillListener A5 三路径全覆盖（叶点击 :188/drillDown :97/drillUp :107）+getCurrentNode/getDrillPath（children 下标链）/canDrillUp；setChartData :83 换根不派发 javadoc 写死）
- Modify: `src/org/swelement/ui/AstQrCode.java`（static requiredVersion(String,int ecLevel)——**EC 入签名**；与 canEncode 默认 EC 口径差 javadoc 写死）
- Modify: `src/org/swelement/chart/BoxPlotData.java`（fromSamples(String,double[]) Tukey 四分位 javadoc 写死+**1.5·IQR 自动异常点**；addSampleGroup(String,double[]) 压缩）
- Test: 九文件 selfCheck

**Interfaces:**
- Produces: 上述九组件全部 W16 API。

- [ ] **Step 1: RED**——九件逐件钉（CandleData append/removeOldest 后两列表长度耦合断言；Funnel setPalette→槽位色断言+换主题保留；Radar 分维覆盖全局钉+NaN IAE；Sankey 同引用 addNode→自动重排钉（布局缓存失效）+连续多变异单 repaint 钉+refresh 手动等价+点击命中随新布局；Sparkline 固定域 BAR 零基线钳画布钉+越界钳；Heatmap 固定域着色+色条同源钉+formatter 双处钉；Treemap 三路径监听钉+换根不派发钉+getDrillPath 断言；QrCode requiredVersion 边界钉（EC 差异口径）；BoxPlotData fromSamples 五数+IQR 异常点断言）。
- [ ] **Step 2: 实现**（逐件按 spec §4 要点+普查锚点落位）。
- [ ] **Step 3: 转绿+变异落盘**（Sankey 删合并去抖→多变异单 repaint 钉红；Treemap 删 drillUp 派发→路径钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui,chart): W16-T4——杂项九组件（CandleData 滚动窗口类目同步/Funnel setPalette 覆写保留/Radar 分维 max/Sankey 自动订阅+refresh/Sparkline·Heatmap 固定域+formatter/Treemap drill 监听四件/QrCode requiredVersion EC 签名/BoxPlotData fromSamples Tukey+IQR 自动异常点）"`

### Task 5: 交付面收口

**Files:**
- Modify: demo 16 组件并入既有页一景（强持有+i18n 四源）；`docs/components/` ≈16 篇方法节（实际篇名；示例真编译+注释值实跑核对）；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T4 全部 Produces。

- [ ] **Step 1: demo 实景**（各件一景）。
- [ ] **Step 2: docs 方法节**+offline 同步+Python 扫描（幽灵=0+新名全入）+CHANGELOG [未发布] 条目置段首（**一处行为变化声明：Scatter setXYSeriesVisible 门面可用化**）。
- [ ] **Step 3: 门禁+Commit**：`git commit -m "docs(ui,demo): W16-T5——图表轴与状态控制收尾交付面（demo 实景/docs 方法节行为变化声明/offline 扫描/CHANGELOG）"`
