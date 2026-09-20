# swing-element-ui UI 设计评审报告（第三轮 · 2026-09-20）

## 评审说明

- **代码基线**：`main` 分支，`ef22a3d`（可视化 V8 台账清零），src 共 180 个源文件、约 78 个 UI 组件（含可视化 V4–V8 新增的 AstFunnel / AstCandlestickChart / AstBoxPlotChart / AstWaterfallChart / AstTreemap / AstSankey 与 dataZoom 内嵌滑块）。
- **评审维度**：仅视觉与交互设计（尺寸、圆角、间距、颜色与对比度、排版、交互状态、可读性/可用性/无障碍、视觉噪点），不评审渲染机制与代码结构。
- **对照基准**：Element Plus 视觉惯例（控件高 40/32/28、圆角 4、正文 14px）与 ECharts 图表惯例；WCAG 2.1 AA（正文 ≥4.5:1、非文本 ≥3:1、焦点可见 2.4.7）。
- **验证方式**：逐文件代码级核验（所有数值均取自当前源码实际实现，注明 文件:行号）；JDK 1.8 全量编译 exit=0；`tools/run-checks.py` 全量自检 **139 步全部通过**。
- **历史背景**：前两轮评审的体系级整改（深色模式 token 化、尺寸档位 40/32/28、圆角语义统一、热区 ≥24px、动画时长 token、选中态语言、INFO 语义色、月历统一等，代码内以 `S-1`~`S-15` 标记）经验证**已绝大部分落地**。本报告仅保留当前仍然成立的问题；已解决项不展开，汇总见文末「组件现状速查」。

---

## 一、整体结论

**组件库主体已达一致、可用的水准：前两轮 15 条体系级问题整改完成度约 80%，139 步像素级自检全绿。当前主要矛盾转移为两个：**

1. **「绘制常量改了、命中/布局/自检常量没同步」的半拉整改**——Slider 内缩、Switch 命中判定与自检尺寸、Select 清空钮、Rate 缝隙死区均属此类，产生可见的裁切、误命中或预览闪烁。
2. **新增可视化图表家族内部三档不齐**——入场动画 400ms（旧图）与 300ms（新图）并存、漏斗错峰公式漏改（与已修复的 K 线 T4 同款缺陷）、hover 反馈四种范式、tooltip 两套形态、三种命中口径；漏斗图是全家族最弱一环。

**当前问题分布：严重 2 条 / 中 13 条 / 轻微 16 条。** 严重 2 条均为「默认状态即可见的错误渲染」，建议最优先处理。

---

## 二、严重问题（默认状态可见，最优先处理）

### 【严重-1】AstCalendar 选中判定缺「本月」守卫 → 补位格被画成实心选中日

- **位置**：`src/org/swelement/ui/AstCalendar.java:386`（`boolean isSel = (day == selDay);`），配合 :51 `private int selDay = -1;`、:395-400 选中绘制分支。
- **问题**：42 格全量计算 `day = i - firstWeekday + 1`（:382），首格 `day` 可为负。`selDay` 默认为 `-1`，当 `firstWeekday == 2` 时首格 `day == -1 == selDay` → 该「上月末」补位格被画成 `endpointBg()` 实心底 + 白字。**7 种起始星期中 5 种命中——新建组件不做任何操作就有约 5/7 概率出现一个假选中日**。同理 `setSelected(y,m,31)`（:187-191 只校验 1..31，不校验当月天数）切到 30 天月时，尾格 `day==31` 也被高亮。对照：`AstDatePicker` 用 `LocalDate.equals`（:707-709）天然安全——两个日历组件参数统一了、判定口径却没统一。
- **建议**：`boolean isSel = selDay > 0 && inMonth && day == selDay;`，并复核 :404 断言条件；中长期把 `AstCalendar` 选中态也改为 `LocalDate` 比较，与 DatePicker 同口径。

### 【严重-2】AstFunnel 错峰相位固定 0.1 未归一 → 第 15 层起永久不绘制

- **位置**：`src/org/swelement/ui/AstFunnel.java:117`（`float phase = clamp(enter * 1.4f - i * 0.1f);`），:124 `if (drawH <= 0) continue;`。
- **问题**：`i = 14` 时 `phase = 1.4 − 1.4 = 0` → 第 15 层及以后**永不绘制**；动画中途 `enter = 0.5` 时 `i >= 7` 即丢层。这正是 K 线图 T4 修复（提交 `9db1e4f`）针对的同一缺陷——`AstCandlestickChart:161`、`AstBoxPlotChart`、`AstWaterfallChart` 均已改为 `stagger = min(0.05f, 0.4f / n)`，且 K 线注释写着"（漏斗/T4 先例）"：**漏斗是这个错误的源头，本批漏改**。
- **建议**：`float stagger = Math.min(0.1f, 0.4f / Math.max(1, vals.size()));`（保留 0.1 上限维持现有 4-8 层观感）。

---

## 三、中等问题

### 【中-1】AstCandlestickChart 烛宽无下限 → 类目多时实体整体消失

- **位置**：`src/org/swelement/ui/AstCandlestickChart.java:157,276`——`int candleW = (int) Math.min(MAX_CANDLE_W, cs.bandExtent() * plot.width * CANDLE_BAND_RATIO);`
- **问题**：整数截断后 `candleW` 可为 0 → `fillRect(cx, yTop, 0, h)` 什么都不画，**只剩 1px 影线**；480 宽图约 n>290 触发，窄容器 n=60 时只剩 3px。`MIN_BODY_H = 2` 保证了实体"至少 2px 高"，宽度却没有对等保证，语义不一致。
- **建议**：`Math.max(1, …)` 包一层下限。

### 【中-2】AstFunnel.setData 只挂监听、从不解挂 → 监听器泄漏

- **位置**：`src/org/swelement/ui/AstFunnel.java:55-64`
- **问题**：`setData(a) → setData(b) → setData(a)` 同一数据叠两个监听（一次变更 repaint 两次）；旧 `ChartData` 被业务侧长期持有时，已换数据的组件无法被 GC。**同批新增的 `AstCandlestickChart` 已正确 `removeListener`**，漏斗没跟上。
- **建议**：匿名监听存为字段，`setData` 开头解挂旧监听，并允许 `setData(null)` 清空（与 K 线同范式）。

### 【中-3】AstFunnel bottomNorm 缺除零保护

- **位置**：`src/org/swelement/ui/AstFunnel.java:120`（`bottomNorm = vals.get(i+1) / max`）
- **问题**：`norm`（:115）有 `max > 0` 保护，`bottomNorm` 没有 → 全 0 数据集（0 是合法值）`0/0 = NaN` → `botW = (int) NaN = 0`，每层画成底宽 0 的三角形。
- **建议**：`double bottomNorm = max > 0 ? ((i+1 < vals.size()) ? vals.get(i+1)/max : norm * LAST_BOTTOM_RATIO) : 0d;`

### 【中-4】chart 系动画双轨制：基类 400/200 裸数字 vs 新图 300 token

- **位置**：`src/org/swelement/ui/AstChart.java:191-194`（`A_ENTER/A_TWEEN = 400`、`A_HOVER/A_LEGEND = 200`，裸数字）
- **问题**：`AstCandlestickChart:56`、`AstBoxPlotChart:59`、`AstWaterfallChart:56`、`AstTreemap:43`、`AstSankey`、`AstFunnel:38` 入场通道均已覆写为 `theme().getAnimSlow()`（300ms），但 tween/hover/legend 在所有图中始终是基类裸数字——**同库并存 300ms 与 400ms 两种入场节奏**（K 线与柱状图并排时观感不同步），且时长不随主题可调。这是 S-10 动画 token 化时"不碰 chart 系"留下的尾巴。
- **建议**：基类四通道改 `theme().getAnimSlow()/getAnimBase()/getAnimFast()`，一次性收敛。

### 【中-5】AstTimePicker 触发框高 36，未纳入 40/32/28 档位体系

- **位置**：`src/org/swelement/ui/AstTimePicker.java:71`（`FIELD_H = 36`）、:227（首选 `(180, 36)`）
- **问题**：与 Input/Select/InputNumber 的 40/32/28 三档不对齐，同表单并排差 4px。
- **建议**：default 档改 32，`setSize(int)` 档位联动。

### 【中-6】AstForm 标签行高固定 28 不随字段档位 + 错误标签用 LAF 字体

- **位置**：`src/org/swelement/ui/AstForm.java:432`（`labelCell.setPreferredSize(new Dimension(labelWidth, 28))`）、:37（标签宽固定 100）、:401（错误标签 `UIManager.getFont("Label.font")`）
- **问题**：POS_LEFT 下标签与 large 档 40 高字段并排时标签偏上（顶对齐基准不统一）；错误标签字体绕开主题 token。
- **建议**：标签行高跟随字段档位（labelCell 高 = 字段高、文字垂直居中）；错误标签改 `theme().getFontSmall()`。

### 【中-7】表格行分隔线偏重 + hover 行为 primary 蓝叠底

- **位置**：`src/org/swelement/ui/AstTableCore.java:906`（`rowSeparator() = composite(borderBase, fillBlank)`）、:886-890（`hoverOverlay` = primary alpha 叠底）
- **问题**：分隔线用 borderBase `#DCDFE6`，EP 表格惯例 `#EBEEF5`（borderLighter）——整表线条偏重；hover 行 primary 7% 蓝色叠底，EP 为 `#F5F7FA` 灰底——密集表格长时间阅读蓝色底更刺眼。
- **建议**：分隔线改 `borderLighter`；hover 改 fillBase 系灰底。

### 【中-8】AstCard hover primary 光晕（过度装饰）

- **位置**：`src/org/swelement/ui/AstCard.java:448`（`int a = Math.round(36 * hover)`）、:410（边框 lerp 到 primary）
- **问题**：EP 卡片 hover 仅阴影加深（:427 的 α30→52 已正确实现），primary 描边 + α36 光晕属视觉噪点。
- **建议**：删掉 :446-451 光晕环与 :410 边框变色，hover 只保留阴影加深。

### 【中-9】AstCascader 触发器仍是按钮外观 + 文本箭头

- **位置**：`src/org/swelement/ui/AstCascader.java:121`（`private final AstButton invoker`）、:184（`new AstButton(placeholder + "  ▾", DEFAULT, false)`）、:327（重置文案同样带 "▾"）
- **问题**：与同表单 AstSelect（白底输入框外观 + 矢量 caret）风格断裂。对照：`AstDropdown:99` 已改为 `AstIcon(CARET_DOWN, …)` 矢量图标——**Dropdown 改了，Cascader 漏改**。
- **建议**：触发器改 AstSelect 同款输入框外观（白底 + 4px 圆角 + 右侧矢量 caret 图标 + 占位符色），去掉文本 "▾"。

### 【中-10】AstMenu 密度偏离 EP 惯例 30%，未做定位声明

- **位置**：`src/org/swelement/ui/AstMenu.java:64`（`HEADER_H = 40`）、:70（`SUB_ROW_H = 36`）
- **问题**：EP 菜单项高 56/50px，此处 40/36——紧凑 30%；与竖向 Tabs（行高 40）同为侧栏导航节奏却不一致。若为"紧凑密度"定位需在文档明示。
- **建议**：二选一——升 48/44 对齐 EP，或在 `docs/components/menu.md` 明确紧凑定位并与 Tabs 侧栏统一。

### 【中-11】AstSwitch 拖动自检仍用旧尺寸 44×22

- **位置**：`src/org/swelement/ui/AstSwitch.java:496`（`d.setSize(44, 22)`，:540 几何常量按旧尺寸写死）
- **问题**：首选尺寸已改 48×26（:306，:318-319 有断言），但拖动几何自检从未在新尺寸下验证（48×26 下 `maxX` 恰好同为 23，纯属巧合掩盖问题）。
- **建议**：`d.setSize(d.getPreferredSize())`，`knob/minX/maxX` 由 `getWidth()/getHeight()` 现算。

### 【中-12】图表 tooltip 两套形态 + 命中口径三种并存

- **位置**：`AstChart.java:983-1044`（TipPanel：8px 圆角色点 + 名称左值右、padding spaceSm）vs `AstTreemap:271-283`、`AstSankey:205-227`（自绘单行"名称 值"、无圆角色点）；命中：K 线最近带中心（`AstCandlestickChart:178-182`，绘图区内任意 x 命中最近烛）、箱线带宽 0.7（`AstBoxPlotChart:201-206`，单类目时左右各 15% 死区）、漏斗层矩形（`AstFunnel:69-71`）
- **问题**：跨组件悬停体验不一致；箱线单类目时 hover 有 15% 横向死区。
- **建议**：tooltip 收敛为基类 TipPanel 一种（Treemap/Sankey 复用）；命中口径由 `CategoryScale` 统一提供 `hitIndex(px, plot, ratio)`。

### 【中-13】dataZoom 能力门限 + K 线缩略图无语义

- **位置**：`src/org/swelement/ui/AstChart.java:263-267`（`supportsZoom()` 仅折线/散点/K 线）、:896-900（默认缩略图 = primary alpha 0.3 色带）
- **问题**：ECharts 中 dataZoom 对所有直角系图表通用，此处瀑布/箱线不支持；K 线消费方沿用色带条而非微缩 K 线，缩略窗没有数据形状（折线已有微缩折线先例）。
- **建议**：能力门逐步放开到瀑布/箱线；K 线缩略图覆写为微缩阴阳烛。

---

## 四、轻微问题

### 【轻微-1】AstSlider 左内缩 6 与新滑块半径（8 / hover 10）不匹配，左端被裁

- **位置**：`src/org/swelement/ui/AstSlider.java:224`（`int left = 6, right = getWidth() - 16;`，与 :74/86 `setValueFrom` 共用）
- **问题**：值 = min 时圆心 `x = 6`，hover 时左边缘 `6 − 10 = −4` → 左端被组件边界裁掉 4px；且左内缩 6、右内缩 16，左右不对称（历史遗留）。
- **建议**：内缩统一 `Math.max(6, thumbRadius(1f) + 2)`（= 12）并左右对称；"绘制区间"与"命中映射区间"抽同一方法，避免两处常量各写一份。

### 【轻微-2】AstSwitch.inThumb 矩形判定 + y 上界越界

- **位置**：`src/org/swelement/ui/AstSwitch.java:177`（`mx >= tx && mx <= tx+knob && my >= 0 && my <= getHeight()`）
- **问题**：绘制端是 `fillOval(x, 2, knob, knob)` 的圆（:270），轨道高 `h = getHeight() - 1`（:259）；48×26 下圆的外接方框四角 + 轨道下缘 1-3px 都被判为命中，`setDraggable(true)` 时会误进拖动而不是切换。
- **建议**：改圆心距离判定 `Math.hypot(mx-(tx+knob/2f), my-(2+knob/2f)) <= knob/2f + 2`（+2 热区补偿），y 上界改 `h`。

### 【轻微-3】AstSelect 清空 × 命中半径是视觉尺寸的 2.4 倍

- **位置**：`src/org/swelement/ui/AstSelect.java:535`（命中半径 r=10）、:915-916（× 半臂仅 3，视觉半径约 4.24）
- **问题**：SMALL 档下 × 上下各 6px 空白也算清空热区，易误触清空；且与 `AstInput` 的 20×20 方形清空（`TIER_CLEAR={20,20,20}`、:87）形状口径不一。
- **建议**：× 半臂放大到 5（视觉直径 14）以匹配 r=10 热区，或与 Input 统一方形命中。

### 【轻微-4】AstRate 悬停缝隙把预览"清零"

- **位置**：`src/org/swelement/ui/AstRate.java:338`（`if (within >= starSize) return 0f;`）、:231（`hoverValue >= 0` 把 0 当有效 hover）
- **问题**：缝隙死区返回 `0`，而 `0` 是合法分值 → 鼠标横向划过评分条必然经过 6px 缝隙，**每次预览从当前分闪回 0 分（五颗全空）**再跳到下一颗。点击侧（:94 `v <= 0 return`）不受影响。
- **建议**：死区返回 `-1f`。

### 【轻微-5】AstTree hover 行半透明底未做"合成后"对比度断言

- **位置**：`src/org/swelement/ui/AstTree.java:582-583`
- **问题**：hover 底 = primary alpha 18 叠加行底色，但自检只对 `fillBlank` 断言，未对 `ElementTheme.composite()` 合成后的实际底色断言 → 深色下对比度跌破 4.5 也不被自检发现。
- **建议**：合成后再 `assertContrast`（参照 `AstSegmented:658,700` 的 composite 断言先例）。

### 【轻微-6】AstDatePicker 导航图标 14 未随图标栅格统一

- **位置**：`src/org/swelement/ui/AstDatePicker.java:647`（`int navSize = 14;`）vs `AstCalendar.java:448`（`NAV_ICON = 16`，S-15 已统一）
- **问题**：两个日历组件导航箭头一大一小。
- **建议**：抽共享常量 `CalendarMetrics.NAV_ICON = 16`。

### 【轻微-7】AstTriStateCheckBox 仍无 hover 视觉反馈

- **位置**：`src/org/swelement/ui/AstTriStateCheckBox.java`（全文件无 `hoverProgress()` 消费；:211 边框只随 `fill` 插值）
- **问题**：同族 `AstCheckbox:164,210` 有 hover，TriState 没有——尺寸已按 S-14 改 24×24，交互反馈漏接。
- **建议**：hover 时边框 lerp 到 `checkedFill`（基类通道已存在，只需在 paint 消费）。

### 【轻微-8】AstHeatmap 行标题带固定 40px 无裁剪；AstCalendarHeatmap 缺 hover/tooltip/图例

- **位置**：`src/org/swelement/ui/AstHeatmap.java`（行标题带 40px）；`src/org/swelement/ui/AstCalendarHeatmap.java`（无 hover、无 tooltip、无 Less/More 图例，与 AstHeatmap 能力不齐）
- **建议**：行标题省略号截断；CalendarHeatmap 补 hover 描边与图例（或文档明示为"静态概览"组件）。

### 【轻微-9】图表族 hover 反馈四种范式

- **位置**：漏斗 = 提亮 20%（`AstFunnel:129`）；Treemap = borderBase 描边外扩 1px（`AstTreemap:230`）；Sankey = 仅 tooltip 无视觉反馈（`AstSankey:205-227`）；K 线/箱线/瀑布 = 基类 A_HOVER 通道存在但子类 `paintPlot` 不消费 → 只有 tooltip 没有图元高亮
- **建议**：统一为"图元级高亮（提亮或描边）+ tooltip"双通道；至少让 K 线/箱线消费 hoverCategory 高亮命中图元。

### 【轻微-10】Sankey 节点宽 14px 偏小 + hover 缎带无高亮

- **位置**：`src/org/swelement/ui/AstSankey.java:53-56`（`NODE_W = 14`，ECharts 默认 nodeWidth 20）；hover 节点/连线仅 tooltip
- **建议**：节点宽改 18-20px；hover 节点时其关联缎带提亮（ECharts emphasis 先例）。

### 【轻微-11】dataZoom 选中窗 / brush 虚线边框深一档灰

- **位置**：`src/org/swelement/ui/AstChart.java:860-886`（选中窗 1px borderBase）、:114-119（brush 虚线 borderBase），而网格线/轴线已统一 borderLighter
- **问题**：同图内出现两档灰，选中窗边框比网格线深。
- **建议**：dataZoom 窗边框与 brush 虚线改 borderLight（介于两档之间）或与网格同色。

### 【轻微-12】ChartPalette 深色仅扩展槽提亮 + Sankey 深色节点分界弱

- **位置**：`src/org/swelement/chart/ChartPalette.java:36`（仅第 6-8 扩展槽 `lighten 0.2`）；`AstSankey:319-320`（节点描边 fillBlank，深色下 = 面板色，节点间分界消失）
- **建议**：深色主题的语义色在主题定义层面保证 5 槽对比度；Sankey 深色下描边改 borderBase。

### 【轻微-13】AstMessageBox / AstForm 错误标签 LAF 字体残留

- **位置**：`src/org/swelement/ui/AstMessageBox.java:106`（`setFont(UIManager.getFont("Label.font"))`）；`src/org/swelement/ui/AstForm.java:401`
- **说明**：MessageBox 图标尺寸已按评审批 D 修复（48→28px、面板 64×48），仅剩字体来源未 token 化。
- **建议**：两处改 `theme().getFontBase()/getFontSmall()`。

### 【轻微-14】常量多点写死（可维护性，S-5/S-6/S-15 未收敛）

- `TIER_HEIGHT = {40,32,28}` 三份（`AstInput:79` / `AstInputNumber:77` / `AstSelect:145`）；`MAC_HEIGHT = 28` 三份（`AstButton:93` / `AstInput:93` / `AstSelect:152`）；`MAC_RADIUS = 6` 五份；`isMacStyle()?MAC_RADIUS:radiusBase*2` 五份；日历几何两套（`AstCalendar:72-81` 与 `AstDatePicker:66-71` 数值已统一、常量未共享）
- **建议**：抽 `ControlMetrics.radius(theme)/height(tier,theme)` 与 `CalendarMetrics`，一次修改全库生效（严重-1 这类"两处口径"问题即可根除）。

### 【轻微-15】派生色 `ensureContrast` 30+ 处重复且每次 paint 重算

- 全库 `ensureContrast(` 出现在 42 个文件；`Color.WHITE,4.5` / `fillBlank,3.0` / `fillBlank,4.5` 三种组合分布在 27 个文件；内部是 40 步 lerp 全量计算。
- **建议**：抽 `Theme.selectedSolidFill()/focusInk()/accentOnBlank()` 并按 Theme 实例缓存。

### 【轻微-16】图表每帧重复分配

- `AstBoxPlotChart:186` 每箱每帧 `new BasicStroke(2f)`（60 类目 → 120 个/帧，一次入场约 7200 个）；`AstFunnel:90-91,131,138,69` 每帧 `new ArrayList`×2 + 每层 `new Path2D.Float()` + `new Rectangle` + 每次 `mouseMoved` `toArray(new Rectangle[0])`；`AstCandlestickChart` 每帧 4 次 O(n) 极值扫描（`domainForTest` 被 `axisInsets`/`paintPlot` 各调一次）。
- **建议**：`BasicStroke` 静态共享；`Path2D.reset()` 复用；`CandleData/BoxPlotData` 缓存极值（数据变更时失效）。

---

## 五、组件现状速查

> 「✔」= 当前实现规范（前两轮意见已落地，本轮无新增问题）；「⚠」= 存在上文编号的问题。

### 基础组件
| 组件 | 状态 | 说明 |
|---|---|---|
| AstButton | ✔ | 固定高度 40/32/28、字号 14 档、disabled token 化、focus 描边 |
| AstSplitButton | ✔ | 全 token 派生、focus 环、150/120ms 动画 |
| AstIcon | ✔ | 线宽 `max(1.5, s×0.075)`、状态图标接受传色、栅格 12/16/20/24 |
| AstCloseButton | ✔ | dark 派生 hover 色、focus 支持 |
| MacTrafficLights | ✔ | 命中槽扩至 20px |
| AstContainer | ✔ | 主区 padding 四边统一 16（批 D 已修） |
| AstDivider | ✔ | 文字 fontSmall |
| AstStyledLabel | ✔ | — |

### 表单组件
| 组件 | 状态 | 说明 |
|---|---|---|
| AstInput | ✔ | 40/32/28、图标 token 化、清空钮 20px、focus 范式最佳 |
| AstTextArea | ✔ | 占位符顶对齐、字号 14、已补 FormInvalidMarker |
| AstInputNumber | ✔ | 圆角外框、档位、禁用断开交互 |
| AstAutoComplete | ✔ | 行高 32、BOLD 前缀高亮 |
| AstSelect | ⚠ | 轻微-3（× 命中/视觉比例） |
| AstCascader | ⚠ | 中-9（触发器外观） |
| AstTransfer | ✔ | 圆角、主题字体 |
| AstDatePicker | ⚠ | 轻微-6（导航图标 14）；S-2 单值选中高亮已落地 |
| AstTimePicker | ⚠ | 中-5（触发框 36） |
| AstForm | ⚠ | 中-6 + 轻微-13 |
| AstCheckbox / AstRadio | ✔ | disabled token 化、focus、hover 全 |
| AstTriStateCheckBox | ⚠ | 轻微-7（无 hover） |
| AstSwitch | ⚠ | 中-11 + 轻微-2（自检/命中） |
| AstSlider | ⚠ | 轻微-1（左端裁切） |
| AstRate | ⚠ | 轻微-4（缝隙清零预览） |
| AstSegmented | ✔ | 选中滑动动画、hover composite 断言 |
| AstFloatField | ✔ | 标签浮动画、focus 支持 |

### 数据展示
| 组件 | 状态 | 说明 |
|---|---|---|
| AstTable 系列 | ⚠ | 中-7（分隔线/hover）；冻结列/斑马纹/空状态规范 |
| AstTag | ✔ | dark 深底浅字派生、PLAIN 芯片底 token 化 |
| AstBadge | ✔ | 档位 {20,18,16}、字重 PLAIN（批 D 已修） |
| AstAvatar | ✔ | 三档 32/40/64；hover primary 描边属轻度过度装饰（可不改） |
| AstEmpty | ✔ | 插图 token 化、整块居中 |
| AstCard | ⚠ | 中-8（hover 光晕） |
| AstCollapse | ✔ | 头高 44、内容白底、标题 BOLD |
| AstTree | ⚠ | 轻微-5（hover 断言）；选中浅底+左指示条已落地 |
| AstTimeline | ✔ | 卡片改可选、默认无卡片 |
| AstStatistic | ✔ | 数值 ≈25px BOLD、趋势三角 |
| AstProgress / AstCircularProgress | ✔ | 轨道 token 化（两组件轨道档一致） |
| AstCalendar | ⚠ | **严重-1**（补位格假选中） |
| AstHeatmap | ⚠ | 轻微-8（行标题无裁剪） |
| AstCalendarHeatmap | ⚠ | 轻微-8（无 hover/tooltip/图例） |

### 导航组件
| 组件 | 状态 | 说明 |
|---|---|---|
| AstTabs | ✔ | 指示条 = 文字宽 + 8（有断言） |
| AstBreadcrumb | ✔ | 末段 textPrimary BOLD、对比度断言 |
| AstPagination | ✔ | 当前页实心 primary、跳页框、禁用淡出 |
| AstSteps | ✔ | FINISH 改 primary 系、光环、260ms |
| AstMenu | ⚠ | 中-10（密度 40/36）；hover/选中分层、字体 token 已落地 |
| AstDropdown | ✔ | 触发器已改矢量 caret 图标（批 D 已修） |

### 反馈与浮层
| 组件 | 状态 | 说明 |
|---|---|---|
| AstAlert | ✔ | 圆角 4、tint 底派生、info 灰、标题 14 BOLD |
| AstMessage | ✔ | info 灰、正文 14、220ms |
| AstMessageBox | ⚠ | 轻微-13（LAF 字体）；图标 48→28 已修 |
| AstNotification | ✔ | 330 宽、圆角 8、260ms + 16px 滑入 |
| AstDialog | ✔ | 遮罩 50%、圆角 8、规格最接近 EP |
| AstDrawer | ✔ | 贴边直角（批 D 已修）、240ms |
| AstPopover | ✔ | 圆角 8、hover 200/120ms |
| AstTooltip / AstRichTooltip | ✔ | 字号 14（批 D 已修） |
| AstLoading | ✔ | 深纱 88% 为有意保留（暗页面压内容需要） |
| AstProgressOverlay | ✔ | 遮罩 70% |
| AstCarousel | ✔ | 箭头 token 化 scrim、活动点胶囊 |

### 图表组件
| 组件 | 状态 | 说明 |
|---|---|---|
| AstChart 基类 | ⚠ | 中-4（动画裸数字）、中-12/13、轻微-11 |
| AstBarChart | ✔ | 组内间隙 0.2、柱顶圆角 4 |
| AstLineChart | ✔ | 面积 α0.2、值域退化保护 |
| AstPieChart | ✔ | hover 外扩 150ms 过渡 |
| AstRadarChart | ✔ | 4 环、填充 0.15 |
| AstScatterChart | ✔ | hover 命中点放大、值域退化保护 |
| AstGauge | ✔ | 指针基座圆钮、计数动画 |
| AstSparkline | ✔ | 嵌入式设计合理 |
| AstCandlestickChart | ⚠ | 中-1（烛宽下限）；涨跌 token、错峰归一、NaN 校验、退化保护均已落地 |
| AstBoxPlotChart | ⚠ | 轻微-16（BasicStroke）；错峰/退化保护已落地 |
| AstWaterfallChart | ✔ | 升降 token 色、连接虚线、错峰归一 |
| AstTreemap | ⚠ | 轻微-9/12（hover 范式、深色分界） |
| AstSankey | ⚠ | 轻微-9/10/12（hover 无反馈、节点宽、深色分界） |
| AstFunnel | ⚠⚠ | **严重-2** + 中-2/3 + 轻微-9/16（全家族最弱） |

---

## 六、修复优先级建议

| 优先级 | 事项 | 工作量 |
|---|---|---|
| P0 | 严重-1（AstCalendar 一行守卫）、严重-2（AstFunnel 一行 stagger） | 各 1 行 + 回归断言 |
| P0 | 中-1（烛宽下限）、中-2/3（漏斗监听器 + 除零） | 各 2-5 行 |
| P1 | 中-4（chart 动画 token）、中-9（Cascader 触发器）、中-5~8（TimePicker / Form / Table / Card 四条首轮遗留） | 小-中 |
| P1 | 中-12/13（tooltip 与 dataZoom 家族收敛） | 中 |
| P2 | 轻微-1~10（命中/布局/自检同步类 + 图表 hover 范式 + LAF 字体） | 小 |
| P3 | 轻微-14~16（常量收敛、派生色缓存、每帧分配） | 中，可独立批次 |

**总评**：库的视觉底座（主题 token、WCAG 断言、深色回归、像素级自检）已相当稳固，新增图表也延续了「涨红跌绿走 token、错峰归一、值域退化保护、NaN 校验」的正确范式（K 线/箱线/瀑布质量最高，且全部接入 demo 可目检）。当前最优先的不是新增能力，而是：① 修掉 2 条守卫级严重缺陷；② 把漏斗图拉齐到同批水准；③ 建立「整改时命中区/布局/自检常量必须与绘制常量同步修改」的检查清单——这是本轮 2 条严重 + 大部分中轻微问题的共同根因。

---

## 七、验证证据（2026-09-20）

- JDK 1.8 全量编译（180 源文件）：`javac exit=0`，零错误。
- `tools/run-checks.py` 全量自检：**total commands: 139，ALL 139 CHECKS PASSED**（含 DocSnippetCheck 文档一致性检查）。
- 本报告所有行号与数值均取自当前工作区源码（`main @ ef22a3d`）逐文件核验。
