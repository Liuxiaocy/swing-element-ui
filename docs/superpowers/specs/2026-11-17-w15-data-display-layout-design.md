# 长尾 Wave 15：数据展示与布局收尾 设计

- **日期**：2026-11-17
- **状态**：已批准（范围裁定=方案 A 一波全量 ~66 API/8 任务；两节设计均经用户确认；四处新坑裁定随本 spec 落定）
- **来源**：长尾六波分解（2026-11-14 批准）+W15 核实普查（2026-11-17，~66 API/16 缺失行+7 部分行+2 已在划出/四处新坑）
- **分支**：`feat/w15-data-display-layout`（自 main@7b148d7）
- **性质**：新增数据展示与布局域 API 族——特大波（参照 W14 51 API/7 任务先例放大至 8 任务）

## 1. 轻中件（~24 API/16 组件）

| 组件 | API | 锚点/要点 |
|---|---|---|
| AstTimeline | `setItem(int,Item)`·`clearItems()` | **修正陷阱⑥**：setItems 空表容空（现 :326 抛 IAE——契约变化） |
| AstCollapse | `refreshItem(int idx)` | 内容高度重测（懒加载场景）；越界 IOOBE |
| AstAlarmPanel | `getAlarms()` 快照·`getAlarm(id)`·`isAcknowledged(id)` | 纯读回零逻辑 |
| AstMarkdown | `appendMarkdown(chunk)` 流式追加·`addLinkListener(Consumer<String>)` | link 现仅渲染标记（:101 明示）——补点击回调 |
| AstTypewriter | `stop()` 中止保留已打文字·`finishNow()` 立即完成 | **修正坑①**：:281 注释与实现不符随代码更新；complete() 既有语义不变 |
| AstEllipsis | setFont/setForeground 作基准（paint :76/:78 强制 fontBase/textPrimary 解除） | token 回落机制（未设置走主题） |
| AstStyledLabel | setFont/setForeground 作基准（ctor :170+onThemeUpdated :420 强制重置解除） | run 未指定 fg 回落组件 setForeground |
| AstIcon | `setColor(null)` 跟随主题（**推翻陷阱⑨ IAE**）·`setThemeColor()` 跟随 | null=每次 paint 现取主题色 |
| AstWatermark | `setWatermarkVisible/isWatermarkVisible`·`setText(String...)` 多行（\n 拆行）·覆写 `isPaintingOrigin()` | **修正坑④**：paint origin 隐患 |
| AstContainer | `setAsideCollapsed(boolean)/isAsideCollapsed()` | aside 宽度折叠态 |
| AstCard | `setHeader(JComponent)`·`setBodyPadding(Space/Insets)` | header 区替换/正文内边距 |
| AstSection | `setTitle(String)/setDescription(String)` | getTitle/getDescription W11 已交 |

钉：逐件行为钉+边界；交互钉 dispatchEvent 直派口径。

## 2. 重件（~30 API/9 组件）

| 件 | 设计 |
|---|---|
| AstImage 异步加载 | `setSource(URL)`（后台加载→EDT 回填；失败→errorPlaceholder）·`setErrorPlaceholder(Icon)`·`setLoadListener`（LOADED/FAILED 三态 A5 回调）·`setPreviewEnabled(boolean)`（默认 true 零变化）·`setPreviewImages(List,int)` 多图预览 |
| AstChatList 五件 | `scrollToBottom()` 公开·`setAutoScroll(boolean)`（**修正坑③**：贴底阈值 40px 常量化）·`removeMessage(int)/removeLastMessage()`·`setThinking(boolean)`·`addLinkListener(Consumer<String>)` |
| AstSplit 折叠族 | `setFirstCollapsed/setSecondCollapsed/isCollapsed`（JSplitPane 委托）·`setFirst/SecondMinimumSize`·`setInitialRatio(double)` 首显比例 |
| AstProgress 三件 | `setFormat(IntFunction<String>)`·`setStrokeWidth(int)`·`setColor/setColorStops`——**色彩显式覆盖优先，默认走主题派生零变化**（token 纪律） |
| AstCircularProgress | `setShowText(boolean)/setFormat(IntFunction<String>)`·`setStatus(Status)` 枚举（SUCCESS/EXCEPTION——语义 token 派生） |
| AstGauge 尺寸+格式 | `setGaugeSize(w,h)`（**修正坑②**：尊重 setPreferredSize——W14 Carousel 同款行为修正；未设置回退 200×180）·`setValueFormatter/setUnit/setDecimals` |
| AstModelStatus | `State.CANCELLED` 枚举值新增·`setState(State,String errorMessage)` 重载·`setErrorMessage(String)` |
| AstScrollBarUI | `static installGlobally()`（UIManager.put 全局替换）+`createUI` 公开（install(JScrollPane) :32 单实例已在） |
| AstGantt 六件 | `setSelectedBar(int)/getSelectedBar()/clearSelection()`·`scrollToBar(int)/getBarBounds(int)`·`setTimeRange(start,end)` |

## 3. 交付面

demo 各件并入既有页一景（强持有+i18n 四源）；docs 数据展示/布局域 ≈16 篇方法节（实际篇名为准；示例真编译+注释值实跑核对）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目（**四处行为变化声明：Timeline setItems 空表容空/Icon setColor(null) 推翻 IAE/Gauge 尊重 setPreferredSize/Skeleton active=false 尺寸行为**）。

## 4. 任务分组（8 个）

T1＝数据展示读回与单项族（Timeline/Collapse/Statistic/AlarmPanel ~9）；T2＝媒体与内容族（Image 异步/Markdown/ChatList/Typewriter ~15）；T3＝布局容器族（Ellipsis/StyledLabel/Icon/Watermark/Container/Grid/Split/Card/Section ~16）；T4＝进度仪表族（Progress/Circular/Gauge/ModelStatus ~14）；T5＝面板与滚动条（ScrollBarUI/Gantt 六件+AlarmPanel 读回归 T1 后余 ~12）；T6＝四处新坑收口（Typewriter 注释/Gauge 尺寸/ChatList 阈值/Watermark origin——随代码落位后专任务核+漏项补齐）；T7＝交付面。

## 5. 不做

#15 AstSpace/Row/Column glue 读口（窄形态已在——立项判无需补）；#14 Grid getColumns（已 W11 交付）；Skeleton active=false 的 getMaximumSize 联动若体量失控可裁（裁剪报告申报留长尾——getPreferredSize 不可裁）。

## 6. 兼容性

纯新增为主；**四处行为变化 CHANGELOG 声明：Timeline setItems 空表容空（修正陷阱⑥）/Icon setColor(null) 推翻 IAE/Gauge 尊重 setPreferredSize（W14 Carousel 同款先例）/Skeleton active=false 尺寸行为**；Watermark 多行与 origin、ChatList 阈值常量化默认 40、Image 预览默认 true 均零变化。
