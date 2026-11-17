# 长尾 Wave15 数据展示与布局收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 数据展示与布局域收尾 ~66 API/25 组件（特大波波内 8 任务，含四处新坑收口）。

**Architecture:** 轻中件按既有通道补口/解封；重件（Image 异步状态机/ChatList 五件/Split 折叠族/Progress 三件格式化/Statistic 倒计时/ScrollBarUI 全局安装/Gantt 六件）读既有装配路径落位；四处新坑（Typewriter 注释+stop/Gauge 尺寸尊重/ChatList 阈值常量化/Watermark origin+多行）随重件任务收口。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+dispatchEvent 直派交互钉+像素断言）。

**Spec:** `docs/superpowers/specs/2026-11-17-w15-data-display-layout-design.md`

## Global Constraints

- 纯新增为主；**四处行为变化 CHANGELOG 声明（T7 落）：Timeline setItems 空表容空（修正陷阱⑥）/Icon setColor(null) 推翻 IAE/Gauge 尊重 setPreferredSize（W14 Carousel 同款先例）/Skeleton active=false 尺寸行为**
- 语义 javadoc 写死清单：色彩显式覆盖优先默认主题派生零变化/Watermark 多行与 isPaintingOrigin/ChatList 阈值默认 40/Typewriter stop 保留已打文字·finishNow 立即完成·complete 既有语义不变/Split setInitialRatio 仅首显生效/Image 预览默认 true
- 交互钉一律 **dispatchEvent 直派**（MouseEvent 离屏可直派；KeyEvent 真窗焦点授予前置——W11 R4 口径；勿用 java.awt.Robot——游戏反作弊吞合成输入）；离屏绘制钉参照 W10-T1 Avatar 钉先例
- **变异日志落盘**（AssertionError 原文+md5 与 green 互异）；RED=编译红；探针不入库
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED；**GATE_EXIT 落盘**）；成片鼠标/键盘钉失败先 tasklist 查 UAGame.exe+全屏用户窗（在跑即环境致因按挂账口径报告）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- i18n 新键四源同步；offline 扫描 Python 字节口径（非捕获组正则）
- 分支 `feat/w15-data-display-layout`；提交信息中文随库内先例；不改 progress.md
- 后台线程纪律：Image 异步加载 worker 只跑加载、回填全经 SwingUtilities.invokeLater 路由（W12-T2 AutoComplete 先例）

---

### Task 1: 数据展示读回与单项族（Timeline/Collapse/Statistic/AlarmPanel）

**Files:**
- Modify: `src/org/swelement/ui/AstTimeline.java`（setItem(int,Item)/clearItems()/setItems 空表容空——修正陷阱⑥ :326 IAE+selfCheck :1156 断言随改）
- Modify: `src/org/swelement/ui/AstCollapse.java`（refreshItem(int idx) 内容高度重测）
- Modify: `src/org/swelement/composite/AstStatistic.java`（startCountdown(int)/stopCountdown()/setOnFinish(Runnable)——内部 Timer 驱动 setValue 递减+A5 finish 回调）
- Modify: `src/org/swelement/composite/AstAlarmPanel.java`（getAlarms() 快照/getAlarm(id)/isAcknowledged(id)）
- Test: 四文件 selfCheck

**Interfaces:**
- Produces: `AstTimeline.setItem(int,Item)/clearItems()`+setItems 容空；`AstCollapse.refreshItem(int)`；`AstStatistic.startCountdown(int)/stopCountdown()/setOnFinish(Runnable)`；`AstAlarmPanel.getAlarms()/getAlarm(id)/isAcknowledged(id)`。

- [ ] **Step 1: RED**——Timeline 钉（setItem(1,新项)→getItems(1) 更新+重绘；clearItems 后 getItemCount==0；**setItems(空表) 不抛且清空**——修正陷阱⑥钉，既有 :1156 IAE 断言随改）；Collapse 钉（refreshItem 后内容高度重测——懒加载扩内容后首选高变化断言；越界 IOOBE）；Statistic 倒计时钉（startCountdown(3)→每秒 setValue 递减→至 0 触发 onFinish；stopCountdown 中途停）——Timer 钉用短间隔实证或抽内部驱动口断言（报告注明取法）；AlarmPanel 读回钉（add 两件→getAlarms 快照等值+getAlarm(id) 定位+isAcknowledged 状态）。
- [ ] **Step 2: 实现**（census 锚点：Timeline setItems :326 IAE 守卫/removeItem 参照；Collapse items 列表+高度测量路径 :837 区域；Statistic setValue :308/setLabel 通道+Timer 用 javax.swing.Timer；AlarmPanel alarms 存储 :209 区）。
- [ ] **Step 3: 转绿+变异落盘**（Timeline 删容空分支→空表钉红；Statistic 删 finish 触发→onFinish 钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui,composite): W15-T1——Timeline 单项更新+clearItems+空表容空（修正陷阱⑥）/Collapse refreshItem 懒加载重测/Statistic 倒计时三件/AlarmPanel 读回三件"`

### Task 2: 媒体与内容族（Image/Markdown/ChatList/Typewriter）

**Files:**
- Modify: `src/org/swelement/ui/AstImage.java`（setSource(URL) 后台加载→EDT 回填/setErrorPlaceholder/setLoadListener 三态 A5/setPreviewEnabled 默认 true/setPreviewImages(List,int)）
- Modify: `src/org/swelement/ui/AstMarkdown.java`（appendMarkdown(chunk) 流式+addLinkListener(Consumer<String>)）
- Modify: `src/org/swelement/ui/AstChatList.java`（scrollToBottom 公开/setAutoScroll(boolean)+阈值常量化/**修正坑③**/removeMessage(int)/removeLastMessage()/setThinking(boolean)/addLinkListener(Consumer<String>)）
- Modify: `src/org/swelement/ui/AstTypewriter.java`（stop() 保留已打文字/finishNow() 立即完成/**修正坑①** :281 注释随代码更新）
- Test: 四文件 selfCheck

**Interfaces:**
- Produces: `AstImage.setSource(URL)/setErrorPlaceholder(Icon)/setLoadListener/setPreviewEnabled(boolean)/setPreviewImages(List,int)`；`AstMarkdown.appendMarkdown(String)/addLinkListener(Consumer<String>)`；`AstChatList.scrollToBottom()/setAutoScroll(boolean)/removeMessage(int)/removeLastMessage()/setThinking(boolean)/addLinkListener(Consumer<String>)`；`AstTypewriter.stop()/finishNow()`。

- [ ] **Step 1: RED**——Image 钉（setSource→后台加载→EDT 回填 setImage（URL→ImageIO.read 或 ImageIcon 通道——离屏 fixture 用本地字节构造 URL）；失败→errorPlaceholder+FAILED 回调；成功→LOADED 回调；预览开关 false→点击不开预览）；Markdown 钉（appendMarkdown 增量渲染不重建；链接点击→回调收链接文本——dispatchEvent 直派）；ChatList 钉（scrollToBottom→视口贴底；setAutoScroll(false)→追加不贴底；removeMessage/removeLast→计数与渲染同步；setThinking(true)→思考态渲染；链接点击→回调）；Typewriter 钉（stop→打字停+已打文字保留；finishNow→全部文字立即出现）。
- [ ] **Step 2: 实现**（census 锚点：ChatList 内部贴底 :514-520/:514 阈值 40px 常量化/**坑③修正**；Typewriter typeAll Timer 通道+**坑① :281 注释更新**；Markdown link 渲染标记 :101；Image showPreview :144 加开关守卫；**后台线程纪律：worker 只加载、回填 invokeLater 路由**——W12-T2 AutoComplete 先例）。
- [ ] **Step 3: 转绿+变异落盘**（Image 删 EDT 路由→回填钉红或线程断言红；ChatList 删阈值常量引用→贴底钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W15-T2——Image 异步加载状态机（setSource/errorPlaceholder/loadListener/预览开关与多图）/Markdown 流式追加+链接回调/ChatList 五件（滚动/自动贴底开关+阈值常量化/删除/thinking/链接回调）/Typewriter stop·finishNow（坑①注释随修）"`

### Task 3: 布局容器族（Ellipsis/StyledLabel/Icon/Watermark/Container/Grid/Split/Card/Section）

**Files:**
- Modify: `src/org/swelement/ui/AstEllipsis.java`（setFont/setForeground 作基准——paint :76/:78 强制解除+token 回落）
- Modify: `src/org/swelement/ui/AstStyledLabel.java`（setFont/setForeground 作基准——ctor :170+onThemeUpdated :420 强制重置解除+run 回落组件 fg）
- Modify: `src/org/swelement/ui/AstIcon.java`（setColor(null) 跟随主题——**推翻陷阱⑨ IAE :515**·setThemeColor()）
- Modify: `src/org/swelement/ui/AstWatermark.java`（setWatermarkVisible/isWatermarkVisible/setText(String...) 多行/isPaintingOrigin 覆写——**修正坑④**）
- Modify: `src/org/swelement/ui/AstContainer.java`（setAsideCollapsed(boolean)/isAsideCollapsed()）
- Modify: `src/org/swelement/ui/AstSplit.java`（折叠族四 API——census :66/:70 getter W11 已交）
- Modify: `src/org/swelement/ui/AstCard.java`（setHeader(JComponent)/setBodyPadding(Space/Insets)）
- Modify: `src/org/swelement/ui/AstSection.java`（setTitle/setDescription）
- Test: 九文件 selfCheck

**Interfaces:**
- Produces: 上述 9 组件全部 W15 API（Split 折叠族四口/Icon setThemeColor 等——spec §1 表逐件）。

- [ ] **Step 1: RED**——九件逐件钉（Ellipsis setFont(大号)→渲染字体变化（像素/字体断言）+未设置回落主题；StyledLabel 同构+主题切换后用户基准保留（onThemeUpdated 不再强制重置钉）；Icon setColor(null)→跟随主题+setThemeColor 同效；Watermark 多行（\n→两行绘制断言）+visible false 不绘+isPaintingOrigin true；Container setAsideCollapsed(true)→aside 折叠（宽度 0 或收起态断言）；Split setFirstCollapsed(true)→JSplitPane 折叠+setInitialRatio 首显比例断言；Card setHeader 替换+setBodyPadding 间距断言；Section setTitle/setDescription 读回+渲染）。
- [ ] **Step 2: 实现**（census 锚点：Ellipsis paint :76/:78；StyledLabel :170/:420/:379；Icon :515 IAE 推翻；Watermark :94 setText 单行/:210 paint Graphics/:247 drawString；Container setAsideWidth :129；Split setResizeWeight 既有；Card addHeaderAction :295/:264 setContentGap；Section :76/:80 纯构造只读）。
- [ ] **Step 3: 转绿+变异落盘**（Icon 删 null 跟随分支→跟随钉红；Watermark 删 isPaintingOrigin→（如可断言）origin 钉红或行为钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W15-T3——布局容器族九件（Ellipsis/StyledLabel 字体基准/Icon setColor(null) 跟随主题（推翻 IAE 陷阱⑨）+setThemeColor/Watermark 可见性+多行+isPaintingOrigin（坑④）/Container aside 折叠/Split 折叠族/Card header·padding/Section 写口）"`

### Task 4: 进度仪表族（Progress/Circular/Gauge/ModelStatus）

**Files:**
- Modify: `src/org/swelement/ui/AstProgress.java`（setFormat(IntFunction<String>)/setStrokeWidth(int)/setColor/setColorStops——显式覆盖优先默认主题派生零变化）
- Modify: `src/org/swelement/ui/AstCircularProgress.java`（setShowText(boolean)/setFormat/setStatus(Status) 枚举 SUCCESS/EXCEPTION——语义 token 派生）
- Modify: `src/org/swelement/ui/AstGauge.java`（setValueFormatter/setUnit/setDecimals/**setGaugeSize(w,h)**——**修正坑②**：getPreferredSize :181 尊重 isPreferredSizeSet——W14 Carousel 同款；未设置回退 200×180）
- Modify: `src/org/swelement/ui/AstModelStatus.java`（State.CANCELLED 枚举值/setState(State,String)/setErrorMessage）
- Test: 四文件 selfCheck

**Interfaces:**
- Produces: `AstProgress.setFormat(IntFunction<String>)/setStrokeWidth(int)/setColor(Color)/setColorStops(Map<Float,Color>)`；`AstCircularProgress.setShowText(boolean)/setFormat(IntFunction<String>)/setStatus(Status)`+`Status` 枚举；`AstGauge.setValueFormatter/setUnit(String)/setDecimals(int)/setGaugeSize(int,int)`；`AstModelStatus.State.CANCELLED/setState(State,String)/setErrorMessage(String)`。

- [ ] **Step 1: RED**——Progress 钉（setFormat(自定义)→文案断言；setStrokeWidth→描边像素/宽度断言；setColor→条色断言+**默认零变化回归钉**（不调用时主题派生色不变））；Circular 钉（setShowText(false)→无文本；setStatus(SUCCESS)→语义色断言）；Gauge 钉（setGaugeSize(300,260)→getPreferredSize()==300×260+**isPreferredSizeSet 尊重钉**（setPreferredSize(100,100) 优先生效）+未设置回退 200×180 回归钉；setValueFormatter/setUnit/setDecimals→文案断言）；ModelStatus 钉（setState(ERROR,"消息")→文案渲染；CANCELLED 态渲染）。
- [ ] **Step 2: 实现**（census 锚点：Progress barInk/trackColor 主题私有派生 :292-298——显式覆盖字段优先分支+showText :113；Gauge getPreferredSize :181 写死 200×180/**坑②修正**；ModelStatus State :68 枚举 :158 setState 窄签名）。
- [ ] **Step 3: 转绿+变异落盘**（Progress 删显式覆盖优先分支→setColor 钉红；Gauge 删 isPreferredSizeSet 尊重→客户属性钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W15-T4——进度仪表族（Progress 格式化+描边+色彩显式覆盖/Circular 文本开关+Status 语义色/Gauge setGaugeSize 尊重客户属性（坑②修正）+格式化三件/ModelStatus CANCELLED+错误文案）"`

### Task 5: ScrollBarUI + Gantt 六件

**Files:**
- Modify: `src/org/swelement/ui/AstScrollBarUI.java`（static installGlobally()——UIManager.put UI 类全局替换；createUI 公开；install(JScrollPane) :32 单实例已在）
- Modify: `src/org/swelement/ui/AstGantt.java`（setSelectedBar(int)/getSelectedBar()/clearSelection()/scrollToBar(int)/getBarBounds(int)/setTimeRange(start,end)）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstScrollBarUI.installGlobally()/createUI`；`AstGantt.setSelectedBar(int)/getSelectedBar()/clearSelection()/scrollToBar(int)/getBarBounds(int)/setTimeRange(start,end)`。

- [ ] **Step 1: RED**——ScrollBarUI 钉（installGlobally→新 JScrollPane 的 UI 为 AstScrollBarUI 实例/restore 可回退——如实现；createUI 公开返回实例）；Gantt 钉（setSelectedBar(1)→选中态渲染+getSelectedBar()==1；clearSelection 清；scrollToBar(末条)→视口滚动；getBarBounds→命中矩形；setTimeRange 收窄→条裁剪+值钳制）。
- [ ] **Step 2: 实现**（census 锚点：AstScrollBarUI install(JScrollPane) :32；Gantt 无选择概念/timeRange 由 GanttData 派生——setTimeRange 重算裁剪；scrollToBar 经视口）。
- [ ] **Step 3: 转绿+变异落盘**（Gantt 删 timeRange 裁剪→钳制钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W15-T5——ScrollBarUI installGlobally 全局安装/Gantt 选择三件+滚动定位两件+时间范围"`

### Task 6: 四处新坑收口核验+漏项补齐

**Files:**
- 核验四处新坑已随 T2-T4 落位（Typewriter :281 注释/Gauge 尺寸/ChatList 阈值/Watermark origin）
- 补齐 T1-T5 发现的遗漏（实施时申报的交付面遗漏——按申报清单补）
- Modify: demo 各件并入既有页一景补漏（如有）
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T5 全部 Produces。

- [ ] **Step 1: 四坑核验**——逐坑读 src 确认已落位（Typewriter stop/finishNow 与注释同步/Gauge isPreferredSizeSet 尊重/ChatList 阈值常量/Watermark isPaintingOrigin）+漏项补齐（按 T1-T5 报告申报清单）。
- [ ] **Step 2: 核验后小修**（如有漏项——最小补+钉）。
- [ ] **Step 3: 门禁+（如无 src 改动则无需提交——报告注明）**：`git commit -m "fix(ui): W15-T6——四处新坑收口核验+漏项补齐（清单见报告）"`（仅在有改动时提交）。

### Task 7: 交付面收口

**Files:**
- Modify: demo 25 组件并入既有页一景（强持有+i18n 四源）；`docs/components/` ≈20 篇方法节（实际篇名；示例真编译+注释值实跑核对）+framework 篇（ProgressOverlay 归 async-and-throttle——W14-T7 先例）；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T5 全部 Produces。

- [ ] **Step 1: demo 实景**（各件一景）。
- [ ] **Step 2: docs 方法节**+offline 同步+Python 扫描（幽灵=0+新名全入）+CHANGELOG [未发布] 条目置段首（**四处行为变化声明：Timeline setItems 空表容空/Icon setColor(null) 推翻 IAE/Gauge 尊重 setPreferredSize/Skeleton active=false 尺寸行为**）。
- [ ] **Step 3: 门禁+Commit**：`git commit -m "docs(ui,demo): W15-T7——数据展示布局收尾交付面（demo 实景/docs 方法节四处行为声明/offline 扫描/CHANGELOG）"`
