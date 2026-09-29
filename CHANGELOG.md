# Changelog

本文件记录 swing-element-ui 的版本发布与重大变更。版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)（MAJOR.MINOR.PATCH）。

---

## [未发布]
- **表格 undo/redo 回原值即摘脏**（复审 P3，2026-09-29）：`applyUndoUnit` 此前无条件 `editOverlay.put` + `dirtyRawRows.add`——撤销/重做把值恢复到模型原值时行仍标脏，`commitDirtyRows` 产生 old==new 的空通知；现应用值等于模型原值（新增包私有 `AstTableModel.getValueAtRaw` 口径）时**删除该格覆盖层条目**（编辑值与模型一致 = 未编辑），行内已无任何覆盖层条目时同步摘除脏标记——同行另一格仍脏时行保持脏（交叉场景断言）；commitDirtyRows 不再产生空通知（事件计数断言）。表格族四自检（Model/Core/Table/BridgeModel）全绿，既有 120 次编辑栈上限等断言零改动通过（值未回原值的 undo 仍正常标脏）。
- **PrintUtil 分层依赖反转（复审 P2 备案兑现，refactor/print-inversion，2026-09-28）**：framework→ui 反向耦合收口——`framework/util/PrintUtil` 原引 ui 包 5 类（AstTable/AstDialog/AstButton/AstMessageBox/AstCloseButton）**清零**（`grep "import org.swelement.ui" src/org/swelement/framework/` 由 15 行降为 10 行，余量全为 BenchRunner/MemoryProbe/UiLargeBench 测试基建备案例外）。① **接口反转（表格打印）**：新 framework/util `PrintableTable` 接口——**零方法契约面**（实证 printTable/previewTable 对表格未调用任何表格专有方法，真实依赖 = 须为 `java.awt.Component` 且 preferred = 全表〔当前排序+过滤视图〕，契约入接口 javadoc；接口无法约束基类，入口 `asComponent` 运行期守卫非组件实现 → IAE 附类名）；`printTable`/`previewTable` 参数 AstTable→PrintableTable，`AstTable` implements 一行接入（javadoc 补打印契约段），**既有 `printTable(astTable, …)` 调用向上兼容零改动**。② **预览 UI 去 ui 化**：预览卡不再经 AstDialog——自绘 `PreviewCardPanel`（GlassPane.install/setActive/setEscapeAction 既有通道 + client-property 复用遮罩；overlaySurface 圆角底 + borderBase 描边 + 主题字体，绘制口径对齐 AstDialog.DialogCardPanel 先例，token 全走 ThemeManager 零硬编码色；core Animator 整卡淡入淡出；关闭三路 × /Esc/关闭按钮汇于 userClose + finished 防重入闸，重开取代走 supersede 同步清算——AstDialog F03 同款语义）+ 自绘 `PreviewButton`（JButton 派生保焦点遍历/空格·Enter 激活/doClick 编程触发，覆写 doClick 禁用态忽略对齐 AstButton 语义；取色对齐 AstButton 同档派生：DEFAULT fillBlank 底+borderBase 描边+hover/press 淡染（light）/主题 hover/press 面（dark）+主墨派生 ≥4.5:1、PRIMARY 主色加深白字、禁用 textSecondary 派生、焦点 2px 主墨描边，全状态随绘 assertContrast）与 `PreviewCloseButton`（标题栏 20px 矢量 ×，hover 主墨派生）；打印失败提示 AstMessageBox.alert → **卡内自绘错误条**（danger 对 overlaySurface 派生 ≥4.5:1，每次打印尝试前清除，预览保持打开）。③ **行为零变化硬约束**：翻页/页码/打印/关闭三路、Esc、LRU-3、条带渲染异步管线（EDT marshal、过时丢弃、回锅重排）原样保留；重开取代仍走同步清算 + 会话链最早原尺寸传递。selfCheck 既有断言全过（× 关闭钮 BFS 查找适配自绘类）；表格夹具 AstTable → 自检私有 `FakePrintableTable`（自检亦不再依赖 ui 包），新增非组件实现 IAE 断言。docs/framework/printing.md 签名表述同步（示例片段向上兼容零改动）。
- **AstForm 跨字段错误联动复检**（复审 P2，2026-09-28）：此前字段 B（如「开始日期」）变更只复检 B 自己，引用 B 的字段 A（「结束日期」带 `CrossFieldRule.dateAfter("开始日期")`）的错误在 B 修复后一直挂着（陈旧滞留）。修复 = AntD Form dependencies 联动语义的轻量版：`ContextualRule` 新增 `default String dependsOnLabel()`（默认 null 不参与联动；`CrossFieldRule` 覆写返回对侧标签，自定义构造扩展位保留），新私有入口 `validateFieldWithDependents(f)`——`validateField(f)` 执行后（无论通过与否）对所有含 ContextualRule 且 `dependsOnLabel() == f.label` 的其他字段追加 validateField；实时校验两入口（`onFocusLost` / `revalidateIfErrored`）改经此入口，失焦与变更路径自动获得联动。**防环：只做一级联动**——联动引发的复检不再级联（javadoc 记录；dependsOn 互指 A↔B 时一级联动已双向覆盖各自变更场景）。`validateForm()` 逐字段全量校验不经此入口；无跨字段规则的表单零追加复检（行为零变化）。selfCheck RED 先行（AssertionError 实证后实现）新增 6 条断言：B 修复后 A 错误联动清除 / 反向（B 违反约束后 A 错误联动浮现）/ 互指 equalsField 只修一侧双清，无跨字段规则零变化由既有 touched 断言回归覆盖。
- **AstForm 数字校验口径修复**（复审 P1+P3，2026-09-28）：① **NaN/Infinity 校验绕过（P1）**——`Double.parseDouble("NaN")` 成功且 NaN 与任何数比较均为 false，`RangeRule` 的 `d < min || d > max` 双双不成立直接放行，`TypeRule.NUMBER` 同样放行 "NaN"/"Infinity"；两处解析后统一 `Double.isNaN(d) || Double.isInfinite(d)` → 报既有 `form.validation.number` 键（不新增 i18n 键），正常数值不受影响；`DateRangeRule` 日期口径不涉及。② **trim 口径统一（P3）**——`RangeRule` 与 `TypeRule.NUMBER` 空判定用 trim 后、解析用原文，`" 5"` 误报「必须是数字」而非走范围判定；修复为解析前先 trim（局部变量重绑定，不动调用方原值语义）。selfCheck RED 先行各实证 AssertionError 后转绿，新增 12 条断言（NaN/±Infinity 双规则拒绝 + 数字错误键精确文案 + 科学计数法/负数零回归 + 带空白类型/范围通过 + 空白越界报范围键而非数字键）。
- **甘特图拖拽两项复审 P2 修复**（fix/review-gantt，2026-09-28）：① **拖拽中 resize 基准失真**——`dragGrabMs`（按下时刻）与 `onDragged` 的 `curMs`（拖动中）此前各用各的实时几何做像素→ms 换算，拖动中组件变宽/变窄（分割面板拖动）时两次换算比例尺不同 → shift 计算错误、条预览跳变；现按下时冻结全部换算输入（`dragFrozenW`/`dragFrozenLabelW`/`dragDomMinD`/`dragDomMaxD`——msAt 的全部输入清单，`msAtFrozen` 与 msAt 逐位同式，几何未变时恒等），拖动换算一律用冻结比例尺（e.getX() 仍为当前事件坐标 = 指针相对按下时刻的位移），拖拽结束清空；几何未变时行为逐位不变（既有 D2~D10 断言零改动全过）。② **拖拽中宿主窗口 dispose 的 ESC 监听器泄漏**——escListener 唯一摘除点在 endDragState，拖拽未松开时宿主 dispose 后无 release、无 ESC，Toolkit KEY_EVENT_MASK 全局监听器永久持有 AstGantt 子树（进程级泄漏，与 AnimatedPopup 构造期注册同型）；双保险收口：escListener `eventDispatched` 首行 `!isShowing()` 自愈摘除（任一事件到达即触发，隐藏路径唯一可达）+ 覆写 `removeNotify`（dragMode != NONE → cancelDrag；先 super 后清理的库内纪律）——容器 remove、整窗 dispose、窗口隐藏三路径全覆盖。自检新增 **D11**（拖动中 setSize 变窄 → 预览与提交像素按冻结比例尺手算一致、不跳变、提交值精确等于冻结 delta）与 **D12**（容器 remove / 整窗 dispose / 隐藏+后续非 ESC 键事件三路径 → 拖拽取消、数据还原、KEY_EVENT_MASK 计数逐路复原），两项均经 RED 实证（临时还原旧代码分别触发断言失败）。
- **表格斑马纹 / 行 hover 高亮开关（文档幽灵 API 兑现，复审 P1，2026-09-28）**：`AstTable.setStripe(boolean)` / `getStripe()` / `setHighlightOnHover(boolean)` / `getHighlightOnHover()`——docs/components.md §7.14 自 2026-08-21 设计 spec 起示例的两行承诺（src 零命中、DocSnippetCheck 只挑类声明片段拦不住）落为真实 API。**既有语义裁定**（grep 实证）：AstTableCore 渲染层本就<b>常开</b>斑马（奇数视图行 fillBase 淡底，`rowBackground` 奇偶分支）与 hover（`hoverRow` 追踪 + `hoverOverlay` 灰底叠加，评审中-7 口径）——按任务「有则对齐其口径做成开关」做成显式开关，**默认 true = 默认渲染逐位不变**（既有 selfCheck 斑马/hover 像素断言原样保留即为锁定值；spec 原文「偶数 FILL_BASE / 奇数白」的相位与实现相反，维持实现口径——交替观感等价，改相位即默认态回归）。`setStripe(false)`：常规行统一 fillBlank 且全行补画行底分隔线（无带状对比后相邻行仍可分）；`setHighlightOnHover(false)`：关叠加并停 MOUSE_MOVED 追踪（hoverRow 无其余消费点，整路旁路）。斑马按<b>视图行号</b>奇偶——排序/筛选/分页/展开后行色自动跟随（重建即重绘，零额外状态）；优先级 javadoc 注明：选中行底 > hover 叠加 > 斑马 > 常规（hover 对胜出底色做 90% 末态合成）。对比度：开关不引入新色对（fillBlank/fillBase/hoverOverlay 均既有达标组合），四主题矩阵补 stripe off / 双关两态 `rowInk` vs 实效底断言。自检 RED 先行（新断言编译失败实证）：默认态逐位（开关 round-trip 后 regionEquals 全区一致）、stripe off 奇行退 fillBlank + 分隔线补画像素、hover off 置位 hoverRow 无叠加 + MOUSE_MOVED 不追踪、hover on 合成 MOUSE_MOVED/MOUSE_EXITED 经监听器追踪、选中 > hover > 斑马优先级（`effectiveRowBg(选中+hover) == hoverOverlay(selectedBg)`）。
- **表格导出 allRows 重载与分页口径明示（复审 P2，2026-09-28）**：`exportCsv(File, boolean allRows)` / `exportTsv(File, boolean)`（TSV 落盘 = toTsv 同文本口径 UTF-8 无 BOM）——此前分页开启时 `exportCsv(File)`/`toTsv()` 走桥行数静默变「仅当前页」而 javadoc 只写「排序+过滤后的可见行」。现单参方法语义保持（当前页）但 javadoc 明示分页行为；`allRows=true` 遍历模型全量视图（筛选+排序后的全部行，绕过分页切片）。实现为<b>只读绕行</b>：按 raw 行快照选择 → `setPageSize(0)` 经桥惰性映射收集（期间不 refresh，UI 不见中间态）→ finally 恢复分页几何与页号 → 末尾一次 refresh——两处状态还原：① 模型分页重建的 selectionChanged 以 `syncingSelection` 守卫抑制「模型→UI」驱动；② refresh 的 `fireTableDataChanged()`（HEADER_ROW 事件）会清 JTable 选择（自检实证后修复）——恢复后视图行集一致，按快照 raw 行映射回桥行恢复内核选择、再回镜模型侧。自检双口径：25 行页 10 页 2 时单参/exportTsv(false) 各 11 行（表头+当前页）、exportTsv(true) 26 行 r0..r24、导出后页号/行数/行值/选择（内核+模型镜像）逐项不变。
- **打印预览渲染移出 EDT 长占**（复审 P2 卡顿修复，fix/review-print）：`PrintUtil` 预览翻页/打开原在 EDT 同步 `ensureCached(p-1/p/p+1)`——万行表 preferred 全高，`c.print(g2)` 每页整绘全组件、一次翻页连绘 3 整页致明显卡顿。修复为**单 daemon worker + 条带化 EDT 分片**：① 线程约束（修复的关键约束：`JComponent.paint` 族非线程安全）——图像分配/整页白底/页几何在 worker 线程（图像未发布前无并发访问），实际 `printable.print` 按横向条带（128px/条）每条带一次经 `SwingUtilities.invokeAndWait` 回 EDT 执行（clip 相交自动限定绘制范围，与整页渲染同源数学，自检逐像素一致断言实证），条带间让出 EDT（排队输入/重绘事件交错处理），页间再歇 10ms——EDT 占用从「3 整页连绘」降为「逐条带可交错」；**取舍**：条带化优于备选「串行逐页 + 页间 EDT 排空」——后者单个 EDT 事件仍是一整页渲染（大表单页即数百 ms 冻结），条带把冻结切成 ~1/6 页的小片，且实现成本低（clip 相交即可复用既有 Printable 单源数学）。② 请求调度：翻页按 当前→下一→上一 优先级入队（去重：已缓存/渲染中不入队）；翻页快于渲染时过时请求（非当前 ±1）条带间检查点丢弃；「中途变热」页（渲染中被放弃后用户又翻回）锁内回锅重排队（清 inFlight 与判热点同锁闭合互看窗口，防孤儿页）。③ 回填与占位：完成页经 invokeLater 回填 LRU-3 缓存 + 当前页就绪触发重绘；未就绪画轻量占位（白纸底 + 1px 边框，保持页面框架稳定，无新依赖/无文字面）。④ 生命周期：关闭（×/Esc/关闭按钮）`disposeCache` 停 worker（closed 标记 + 清 pending + 唤醒 + 中断）清缓存；**重开取代**——AstDialog 二次 show 对前卡走同步清算、前卡回调在「被取代」分支不清资源，故 `openPreviewOnEDT` 显式 `stopRenderer` 前会话（防线程泄漏）；daemon 线程不拖住自检 JVM 退出。⑤ 单页渲染失败不回锅不杀 worker（System.err 口径对齐 AsyncTasks，用户再翻页自然重试）。线程模型：缓存/pending 变更收口 EDT/renderLock，`current/closed/inFlight` volatile，worker 持锁仅取队从不持锁 invokeAndWait（防死锁）。自检适配：页缓存就绪改 4s 轮询（AstRichTooltip 先例，50ms 步进，EDT marshal 读）；新增非阻塞弱断言 ×2（EDT 持有期间 worker 不可能发布——构造后/远跳未缓存页后必不在缓存，反向证伪内联渲染）；条带页图 vs 整页直渲基准逐像素一致（基准也在 EDT 渲染）；重开后旧 worker 会话标记即停 + 线程终止轮询；关闭后 worker 终止（marshal 路径同）；LRU-3 与缓存计数不回归；尺寸恢复断言由固定 sleep 400ms 改 4s 轮询（门禁负载防抖）。既有同步渲染入口 `renderPageOffscreen` 保留为自检基准（javadoc 更新口径）。
- 甘特图拖拽调度（V2 备案兑现，feat/gantt-drag）：`AstGantt.setDragEnabled(boolean)`——**默认 false = 零变化硬约束**（渲染/事件/光标与未开启逐位一致，自检 D1 合成 press→drag→release 断言数据不动、零回调、光标不动）。开启后：条身按住水平拖动 = 整体平移（起止同移）；条两端 8px 热区 = 单端调整（最小条长 1ms，GanttBar endMs&gt;startMs 契约）；像素↔时间换算与绘制共用 `msAt`/`xAt` 同一比例尺（同源防漂移）；拖动中条实时预览（**不写数据**——domain 由数据派生，预览写数据会使钳制基准随拖动抖动成反馈环）且 hover 气泡抑制；越界钳制到按下时刻的时间域（±5% 边距域界）；松开提交——`GanttData.setBar`（新增唯一变更口：GanttBar 不可变 → 整实例替换，null IAE/越界 IOOBE 附 r/b，不派发通知）+ `ScheduleListener.onScheduled(bar, oldStart, oldEnd, newStart, newEnd)`（函数式接口，long 按 GanttBar 字段类型；恰好一次，原地点击/ESC/中途关闸/换数据不触发）+ `setScheduleListener`。ESC 取消还原（Toolkit KEY_EVENT_MASK 系统级键监听，焦点无关——AnimatedPopup Esc 同路径；拖拽期挂/结束即摘，KEY_EVENT_MASK 计数复原断言防泄漏）。光标反馈：条身 MOVE / 起点 W_RESIZE / 终点 E_RESIZE，离开还原。V1 边界 javadoc 更新：缩放平移/依赖箭头仍 V2+。i18n 裁定：拖拽交互全靠光标反馈，无新用户可见文案，`gantt.drag.*` 键免设。自检新增约 40 断言（D1 默认零变化 / D2 光标三态 / D3 整体平移——拖动中预览像素随动 + 提交后像素随新值 + 回调新旧值 + 标签类别保留 / D4 右端只动终点 / D5 左端拖过终点钳 end-1 / D6 整体双越界钳到域界 / D7 ESC 经系统事件队列真分发路径取消还原零回调 / D8 拖拽期 hover 抑制 / D9 中途关闸取消 / D10 中途换数据取消不写旧数据 / ESC 监听器零泄漏）。
- **SPC MR 副图判异 + hover（AstControlChart，V2 备案兑现，2026-09-28）**：I-MR 联图（setShowMr）的 MR 副图补齐判异与 hover——① **MR 判异内建规则**：MR_i &gt; UCL（D4·MR̄，SpcStatistics.mrLimits 既有口径）即违规，规则 id `"MR-UCL"` 与 Nelson 规则号/自定义规则 id 并轨（D3=0 下 LCL 无效不判）；随 setShowMr(true) 自动并入 getViolations 联合口径（无需新公开方法/API，与 setViolationRules 的 Nelson 子集互不干扰——MR 判异独立于规则集，setShowMr 即开关），呈现为副图超限柱 danger 标红（主图违规点同色）+ 主图违规点标红 + hover 归因（"Nelson R1+MR-UCL" 式，内建 id 衔接 Nelson 段后、自定义 id 前）；归属口径 mrRanges[i] 超限标类目 i+1（与「MR_i 绘于类目 i+1」一致）。② **MR hover**：副图柱带内最近带中心命中（半带宽界限，首类目无柱带域不命中），tooltip 三行=移动极差/MR 上限/判异（文案键 `spc.mr.value`/`spc.mr.ucl` 新增 2 键四份同源，判异行复用 controlchart.*；tipTitle=归属类目号与主图同式），series 哨兵 −2 使主图 hover 小圆不误绘、正常柱 hover 走 hoverSurface 提亮（AstBarChart 同款）。③ **硬约束**：showMr=false（默认）时 MR 判异退出并集、MR hover 不命中，主图行为与 V1 逐位一致（含纯 MR 违规数据的逐像素回归断言）；σ̂=0 平线 MR 判异一并跳过（既有降级口径延伸）。自检 ⑪ 新增样本 MR_SPIKE（Nelson 全四={5}、MR-UCL={5,6}——类目 6 为纯 MR 违规证独立增量）覆盖：并集接入/规则集独立性/超限柱与主图点像素探针/主图与柱 hover 归因/σ̂=0/默认态逐位一致；⑧ 副图 hover 断言由「不命中」改新语义。
- **打印预览 UI**（P2-F 边界第一半兑现，2026-09-28）：`PrintUtil.previewComponent(c, jobName)` / `previewTable(table, jobName)`——组件所在窗口弹出模态预览卡片（AstDialog 卡片 + GlassPane 遮罩，Esc/×/关闭按钮三路关闭）。渲染复用既有 `componentPrintable` 分页，各页在离屏 BufferedImage 上渲染（页几何与打印入口同源 `PrinterJob.defaultPage()`），适区缩放保持纵横比 + 1px 页边框线（阴影禁自绘规范）；底部工具条 = 上一页 /「第 x / n 页」/ 下一页 / 打印（复用 `printComponent`/`printTable` 同 jobName 路径弹系统打印对话框，预览不关闭可反复打印），翻页到边界按钮禁用；**只渲染当前页 ±1 邻接页**（访问序 LRU 缓存上限 3 页，不预渲染全部），页数上限 500 防呆。分页数学提为单源 `pageCount`（Printable 与预览共用）；尺寸管理与打印同口径（预览期 preferred、关闭恢复，重开链传递最早原尺寸防误恢复，WeakHashMap 会话表）。headless 调用抛 ISE 附语义消息（`AstChart.copyToClipboard` 同款防御）；非 EDT 调用参数校验同步、UI 装配 marshal 到 EDT。新键 5 枚（print.preview.prev/next/page-of/print/close）四份同源（三包 + DEFAULTS）。分层口径：PrintUtil 因表格打印历史上已依赖 ui 包（AstTable），预览复用 AstDialog/AstButton/AstMessageBox **无新增分层违规**。V1 边界同步更新：预览 UI 已兑现，页眉/页脚定制仍 V2+。selfCheck 预览相 RED 骨架先行（AssertionError 实证后实现）：页数数学 5 断言、离屏渲染尺寸+墨迹、IAE 三件、headless ISE 分支防御、UI 相（卡片出现/初始页态/翻页与 LRU-3/边界禁用/doClick 回退/二次打开防误恢复/× 关闭恢复尺寸/EDT marshal，窗口 dispose 收尾）。
- **文档**：高频组件文档页六篇（路线图批次 B）——`docs/components/form.md`（规则全家桶含本日新增 RangeRule/DateRangeRule/CrossFieldRule 跨字段与 ContextualRule 三参机制、touched 实时校验时机、registerValueExtractor 取值注册表与未知类型 IAE、重名 label 身份存储、错误展示/聚合口径、标签位置/多列/尺寸档位/按钮区）、`cascader.md`（Option 树、单选回调、B2 多选叶级勾选与 getSelectedPaths、弹层控制、表单集成）、`tree.md`（TreeNode 模型、展开折叠、单选、三态复选父子传播、虚线开关）、`dialog.md`（ResultCallback、按钮文字定制、2026-09-28 键位 Esc=取消/Enter=确认、二次 show 同步清算、GlassPane 模态）、`message.md`（show 三/四/五参与 key 合并、类型化门面 owner 版 + 全局无 owner 版、setMaxVisible 堆叠排队）、`messagebox.md`（alert/confirm 静态入口、ConfirmCallback 口径、与 AstDialog 关系）；api-checklist 台账同步（高频组清零，组件文档页 49→55）。全部方法表逐源码核对，示例片段经 DocSnippetCheck 真编译。
- 工程文档三件套（路线图批次 B 下半场，2026-09-28）：① 新增 CONTRIBUTING.md——环境要求（JDK 1.8 定向/bat 入口）、开发流程（单类自检 `java -ea -cp out <X>` → build.bat → run-checks.bat 全绿）、组件贡献检查清单（api-checklist 四覆盖维度 selfCheck/文档页/README 索引/Showcase + 对比度 AA 断言 + token 纪律 + 阴影禁自绘 + 动画/文案约定）、i18n 约定（用户可见文案零裸键/四份同源/键全小写连字符/en 非空门禁）、文档要求（DocSnippetCheck 编译兜底）与提交规范（`feat/fix/refactor/docs/chore(scope): 中文描述`）。② README 增补「快速开始」（run-demo.bat 一键演示 + pom 坐标 + 最小可运行片段，示例经 DocSnippetCheck 真编译）与「已知限制」节（树模式分页 IAE、AstMessage 全局门面无活动窗口 IAE、i18n 已渲染组件不自动刷新、demo CODE_SAMPLE_* 不随 locale 切换、HiDPI/视觉回归基线备案——逐条注明状态与去向）。③ 入门指南增补「从原生 Swing 迁移」节——JTextField/JTextArea/JTable/JOptionPane/System.out/手工双语/BoxLayout·GridBagLayout/LookAndFeel 八行对照表，AstTable（Column[] 列定义/分页/排序筛选/编辑粘贴/撤销重做/导出 + AstTableBridgeModel 桥模型概念）、AstMessageBox/AstDialog（Esc=取消/Enter=确认、非阻塞回调语义）、AstMessage（key 合并与无 owner 全局用法）、AstRow/AstColumn/AstGrid（Space 枚举与确定性四律）、ThemeManager.setCurrent（内置 element-light/element-dark）分节展开，附三条迁移注意事项（离层组件不投递焦点事件、AWT 监听器重复挂载不去重、字体族名枚举返回本地化名——均 2026-09-28 实证）。
- **行为变更**：AstForm 取值静默失败显式化（企业就绪评估 4.3 陷阱闭合，2026-09-28 路线图批次 A）——`extractValueStatic` 对未知组件类型（非 FormValueProvider/JTextField/JTextArea/JComboBox/注册表命中）由**静默返回空串改为抛 `IllegalArgumentException`**（开发者面向英文消息，附组件类名与注册指引 "no value extractor registered for \<class\> — register via AstForm.registerValueExtractor(...) or implement FormValueProvider"）；`addField` 在取初值时即刻暴露。新增 `AstForm.registerValueExtractor(Class<? extends JComponent>, Function<JComponent,String>)` 静态注册表：**精确类匹配**（不沿父类/接口回退，族级取值逐类注册或实现 FormValueProvider）、可覆盖内建 JTextField/JTextArea/JComboBox 取值、进程级全局、重复注册覆盖、ConcurrentHashMap 线程安全。查找顺序：FormValueProvider → 注册表 → 内建。**既有用法零影响**（全库 addField 调用点 grep 实证：demo ComponentShowcase 用 AstInput/AstSelect，AstDynamicForm 用 AstInput/AstInputNumber/AstDatePicker/AstSelect/ValueCheckbox——六者均实现 FormValueProvider；AstForm 自检用 JTextField/AstInput）。selfCheck 三组断言：注册命中/未注册抛 IAE（消息含类名与指引、addField 同口径、null 守卫、子类不回退）/既有四类取值零回归。
- AstForm 校验规则补齐（2026-09-28 路线图批次 A）：① `RangeRule(double min, double max)` 数值范围——空串通过与 TypeRule.NUMBER 组合，非数值沿用 form.validation.number 口径，双侧含边界，min&gt;max 构造 IAE，边界渲染传 String（整数值去小数点）规避 MessageFormat 千位分组。② `DateRangeRule(LocalDate min, LocalDate max)` 日期范围——null 边界跳过该侧，值解析复用 TypeRule.DATE 的 ISO yyyy-MM-dd 口径（非该格式报 form.validation.date），双侧 null / min 晚于 max 构造 IAE。③ **跨字段规则机制**——包级接口 `ContextualRule extends ValidationRule`：三参 `validate(value, fieldLabel, valueOfLabel)` 按 label 读其他字段当前值，二参签名保留（default 跳过，无上下文不误报），既有 ValidationRule 签名与存量七规则零改动；`validateField` 按 instanceof 注入 label→字段当前值查找（`valueByLabel`：重名取首个，与 getErrors 聚合口径一致）；便捷规则 `CrossFieldRule.dateAfter(otherLabel)`（本字段日期严格晚于对侧，空/不可解析跳过）与 `CrossFieldRule.equalsField(otherLabel)`（值相等，null 视同空串，对侧缺失按空串使笔误尽早暴露）。新键 4 枚（form.validation.range/date-range/cross.date-after/cross.equals，键规范全小写连字符）四份同源（三包 + DEFAULTS，1355→1359），AstMessages 增 BATCH3_KEYS 三包齐落 + en 非空门禁 + zh/en 精确锚点。selfCheck 各规则 RED 骨架先行（AssertionError 实证后实现），新增 60 条 assert。
- 表格编辑撤销/重做（AstTableCore 编辑路径埋点 + AstTable 门面 API，2026-09-28）：`undo()/redo()/canUndo()/canRedo()`。单格编辑提交（commitEdit）与粘贴事务（pasteFromClipboard）在写编辑覆盖层处同步记录撤销单元——<b>一次粘贴 = 一个单元</b>（粘贴事务的 old 值先于全部写入捕获），仅记录实际发生变化的格（值相同不入栈、不产生历史分叉）；键空间与 editOverlay 同源（`(raw<<16)|leafCol`），undo/redo 即对覆盖层的成对回写（写入即标脏，P3 口径）。栈语义：上限 100 单元超限丢最旧；新编辑提交清空重做栈（标准分叉）；`setRows`/`clearRows` 整体替换清空双栈（raw 键控语义失效，与 editOverlay 同口径；`commitDirtyRows`/`discardDirtyRows` 不清——撤销仍可恢复刚提交/丢弃的编辑值）；目标 raw 行/列越界的项撤销时跳过（行删除后幂等防御，尽力恢复不抛异常）。默认态零变化硬约束：撤销栈只在编辑后才非空，空栈 undo/redo 为 no-op。自检覆盖：单格编辑 undo 值还原→redo 值恢复、同值提交不入栈、新编辑分叉清重做栈、粘贴 3 格一次 undo 整批还原 + redo 恢复、setRows/clearRows 清栈、空栈 no-op 不抛、120 次编辑栈上限恰 100 且撤销到底回到最旧保留单元的 old 值。
- 表格客户端内建分页（AstTableModel 模型层切片 + AstTable 门面转发，2026-09-28）：`setPageSize(int)`（<=0 关闭 = 默认态，行为与未开启逐位一致）/`setPage(int)`（1 基，上界钳到最后一页、下界钳 1）/`getPage()`/`getPageCount()`/`getPageSize()`。重建序固定「筛选 → 排序 → 切片 `[(page-1)*size, page*size)`」，`viewRowCount()` 语义 = 当前页行数——桥模型/门面 `getRowCount`/取值/导出/表尾合计等视图派生物经 viewRowCount 自动跟随（桥无需适配）；筛选/排序/数据变化保持页号、越界末段统一钳制；setPage/setPageSize 触发 rebuildView 清空选择（与排序/筛选同口径）。V1 边界：树模式不支持分页（`setPageSize` 抛 IllegalArgumentException，AntD 分页也只对平表；分页开启后再登记树形行则切片防御性失效）；空表恒 1 页。自检覆盖：默认态零变化、25 行/页 10 的三页切片与末页 5 行、`setPage(2)` 首行 = raw 第 11 行、setPage(99)/setPage(0) 双向钳制、排序页内全序前 N、筛选收缩钳页 + 清筛选不回跳、setPageSize(0) 恢复全量、空表 1 页、树模式 IAE、门面转发（getRowCount 随页切换）与树模式 IAE 转发。
- demo 全量 i18n 键化批（demo 演示程序，2026-09-28）：库内「用户可见文案零裸键」口径延伸至 demo——ComponentShowcase/ShowcaseSections 约 1445 行硬编码中文全量迁移 `AstMessages.get/getFmt`（约 1050 处调用点，带参文案 {0} 槽位化）。新增 `demo.*` 命名空间 **1258 键**（组件显示名 84 / 搜索关键词 84 / 图标显示名 87——枚举名小写连字符派生键 / 骨架·导航·概览·详情页·代码查看器 / 展示矩阵三工厂 / 各组件页·MES 页·布局页·19 图表页样本数据），zh 值逐字保留原文案、en 值开发直写；四份同源（三包 + DEFAULTS，97→1355 键）由一次性脚本机械生成保同步。AstMessages completeness 自检泛化 **en 全键非空门禁**（白名单仅 pagination.page）。demo 随系统语言取值：类装载期 `setLocale(Locale.getDefault())` 一次定格（zh 环境观感零差异，无语言包 locale 回落基础包）；`--selfcheck` 锁 zh 后重建注册表，中文锚点断言与运行机语言解耦（en 机器跑自检实证通过）。例外保留不键化：CODE_SAMPLE_* 示例代码片段（SampleCodeCheck 编译级校验的真实 Java 源）、自检夹具/断言消息/搜索锚点、System.out 调试输出。
- 阴影 token 单源化（视觉轮安全半场 ②，值不变，2026-09-28）：AstCard 自绘阴影 baseAlpha 历史字面值 **HOVER=52 / ALWAYS=30 原值**提为 Theme 接口 default token——`getShadowAlphaSm()`=30（sm 档：卡片常态）、`getShadowAlphaMd()`=52（md 档：悬浮），javadoc 引 guidelines「阴影现状与目标档位」节；AstCard 改引 token，**渲染逐位不变**（30/52 字面值进 token，AstCard 既有阴影环带像素自检继续覆盖）；ThemeManager.selfCheck 照 map token 范式加双主题回归钉（light/dark 均返回 30/52，先 RED 后 GREEN：钉先行编译失败实证）。PopupShadow 分层烘焙实现不动（lg 档独立）。guidelines 阴影节同步记录 token 落位。
- pickTextColorForBg 策略统一（视觉轮安全半场 ①，2026-09-28）：基类 `AstAbstractComponent.pickTextColorForBg` 改为委托 `ElementTheme.pickTextColorForBg`（白/textPrimary/黑三候选）单源，旧白/黑二候选版删除，两处「策略差异显式化」注释同步改为「已统一」。**全 2^24 色域 × 双主题扫描证明两版逐位等价**（diffs=0；textPrimary 分支在两内置主题 textPrimary 亮度 #303133/#E5EAF3 下数学不可达——textPrimary 须同时胜过黑白两极对比度才被选中，而居中亮度永远办不到），故此前审核预期的「AstAvatar 中亮度底黑白→textPrimary」像素变化**不会发生**，全库（含基类版全部消费者 AstAvatar/AstAlarmPanel/AstMessageBox/AstSteps/AstSegmented/AstTreemap）零像素变化。AstAvatar 自检断言口径更新为统一后：调色板全色 × hover 三档实际绘制底上「委托契约逐位一致 + AA ≥4.5」双主题双钉。
- i18n 收尾批（审核 i18n 维度残留，2026-09-28）：① AstMessages 类级/自检 javadoc「三级回落」措辞修正为四级取值链（机制自 ed345f4 起实为四级，文档滞后）。② **五键 camelCase→连字符原子重命名**——`pagination.goTo→go-to`、`select.noMatch→no-match`、`upload.clearCompleted→clear-completed`、`dynamicform.rule.mustCheck→must-check`、`dynamicform.rule.invalidFormat→invalid-format`（三包 + DEFAULTS + 消费点同commit 原子迁移；键命名规范定为全小写、多词段连字符）。③ **AstRichTooltipManager 补最小自检**（原 152 行零断言，审核 #6）——IAE 守卫/注册注销计数幂等/监听器挂摘成对；**自检当场抓出真缺陷**：javadoc 声称「AWT 对同一实例重复 add 会去重」不实，重复 register 叠加监听器，已改「首次注册才挂载」。④ run-checks 记账修正——GanttBar/GanttData 双命令拆分为独立条目、全量重编号、新增 AstRichTooltipManager 条目，门禁 145→147。
- 令牌覆盖补全批（系统审核 §三.2 残留，2026-09-28）：① **字体族回退栈**——两内置主题字体曾硬编码 "Microsoft YaHei" 单名（非 Windows 机器静默回退 Dialog 逻辑字体，中文渲染不可控）；新增 `ElementTheme.resolveCjkFamily()/familyFont()`：偏好序 Microsoft YaHei → PingFang SC → Noto Sans CJK SC → Source Han Sans SC → SimHei → Dialog，**可用性判定用构造探针**（`new Font(f)` 未知名统一落 Dialog + `canDisplay('中')` CJK 兜底）——首版用 `getAvailableFontFamilyNames().contains(...)` 在 zh-CN locale 下整表落空（返回本地化名「微软雅黑」，6 项像素断言自检当场拦截，实证后即修）。YaHei 可用机器渲染逐位不变；两主题字体断言改「族名等于解析结果」口径（跨平台不再锁死字面值）。② **link/linkHover token**（审核补缺）——默认 primary 同源（Element 惯例）/ hover=primaryTextDeep，主题可覆写独立链接色；AstStyledLabel javadoc 示例改用 getLink 作迁移示范。③ **阴影现状盘点入规范**（guidelines 新增节）——绘制逻辑实际收敛为两处（PopupShadow 统一烘焙入口覆盖弹层全家 radius 8；AstCard Shadow 枚举 HOVER=52/ALWAYS=30），目标三级档位（sm≈α30/md≈α52/lg=PopupShadow 现值）与迁移原则（改像素须走视觉轮评审；新组件禁止自绘阴影，弹层经 AnimatedPopup、卡片复用 AstCard）记录在案。④ 行高/色板阶梯按 YAGNI 显式记录「留待首个消费者出现时再设 token」。
- 设计深化收官批（系统审核残留设计项，2026-09-28）：① **PopupLayer z-order 落地为真实层值**（审核 F8）——layerZ 改 {POPUP=POPUP_LAYER(300) / TOOL=350 / MODAL=400}，`lp.add` 去掉层内 position 参数（原实现把 0/100/200 当层内 position 用，三种模式 z-order 语义未落地）；TOOL/MODAL 浮于 POPUP_LAYER 之上；selfCheck 增层值回归钉（POPUP 默认 300、registerGlobal(TOOL) 后 350）。② **Message/Notification 全局挂载门面**（审核 F10 尾巴——AntD 无 owner 全局用法）：`info/success/warning/error` 无 owner 重载，自动解析活动窗口为宿主（KeyboardFocusManager 活动窗口优先退焦点窗口，均无抛 IAE）；自检含全局 info 落宿主窗口断言。③ **pickTextColorForBg 双策略差异显式化**——基类版（白/黑二候选，AstAvatar 头像字）与 ElementTheme 版（白/textPrimary/黑三候选，图表标签）javadoc 互相引用并写明差异；行为统一会改 AstAvatar 渲染像素，留待视觉轮决断（本批不做）。
- 技术债收尾批（系统审核残留项，2026-09-28）：① **WCAG 数学单源**——`ElementTheme.contrastRatio(Color,Color)` 提为 public（库内唯一实现），基类 `AstAbstractComponent.luminance/contrastRatio` 委托、`srgb` 私有副本删除（审核：双实现行为不一致风险消除）。② `Animator` 全局动画开关 volatile——后台线程（自动化测试）设置对 EDT 可见。③ **AnimationManager 销毁语义落地**——`register/start/go/goTo` 入口检查 `disposed` 抛 IllegalStateException（原标志只写不读），selfCheck 补 dispose 后调用断言。④ **GlassPane 焦点归还**——激活前记录焦点属主，遮罩隐藏后归还（审核 F13 抢焦点的归还半边；归还目标须仍可聚焦）。⑤ **AnimatedPopup.hideWithAnimation 双触发回调链式执行**——连续两次关闭的 afterHidden 不再互相覆盖。⑥ ChartExportUtil 零尺寸组件导出前置预检（裸 IAE 改带值消息）。⑦ **AstTooltip 注册表惰性清理**——attach 时摘除已脱离层级组件的 attached/mouseAdapters 强引用条目（审核 F18；注意：合并时曾误删 mouseEntered 侦听、当场发现即恢复）。⑧ `AnimatedPopup.setVisible(true)` 静默空操作显式化——-ea 断言抓内部误用 + javadoc 声明。⑨ **AstForm 校验错误按字段身份存储**（IdentityHashMap&lt;FormField,String&gt;）——重名 label 不再互相覆盖（自检含重名用例：A 空 B 填只 A 报错、聚合仅一条）；`getErrors()` 对外聚合口径兼容（按字段添加序、同 label 保留先出现字段）。
- P2 缺陷清理批（系统审核 2026-09-28，6 项）：① **多显示器**——AnimatedPopup 定位按宿主所在屏幕取 bounds（`screenBoundsFor`：按组件屏幕坐标命中 GraphicsDevice，未命中退主屏；单屏环境逐位一致），副屏宿主的方向/外部承载/兜底三条路径不再落到主屏。② **disabled 级联三处**——AstDropdown 新增 setEnabled 覆写级联 invoker（禁用后仍可展开菜单的缺口）；AstSelect 级联补 filterable 内嵌 field（禁用后仍可键入过滤）；AstInput 密码眼睛 mousePressed 加 isEnabled 守卫（禁用输入不可切换明文）。③ **AstMessage/AstNotification owner 关闭清理**（强引用泄漏修复）——show 时挂 `windowClosed` 钩子（防重复挂），owner dispose 即清空注册表与队列、停定时器、收起屏幕级窗口，不再依赖下次 show 惰性 purge；自检含 dispose 后可见数/队列清零断言。④ **AstDialog 二次 show 防吞卡**——同步清算前卡（读取顺序在覆盖 CARD_KEY 之前；立即回调取消结果并执行 onClosed，不走异步淡出——其 onClosed 会在新卡激活后误关 GlassPane）；`finalizeCancel` 带 finished 闸防重复结算；自检断言前卡回调到达 + GlassPane 仅一张卡 + 新卡确认正常。⑤ **AstPopover hover 计时守卫**——计时回调加 isShowing（宿主移出层级后不再弹陈旧锚点）；程序化 `showPopover` 不受限（表格筛选的零尺寸在屏锚点场景依赖它，首版误伤已修正）。⑥ **tooltip DARK 走 token**——Theme 新增 `getTooltipDarkBg/Fg`（明暗同取深底——AntD dark tooltip 惯例，light=#303133 历史字面值逐位不变），AstTooltip DARK 分支迁 token + ElementTheme.assertContrast AA 对比度钉。
- AntD 对齐批（系统审核 F05/F10/F12，2026-09-28）：① **弹层家族统一 Esc 关闭**——AnimatedPopup 的惰性 AWT 监听并入 KEY_EVENT_MASK（与外部点击同生命周期：show 挂 / hide 摘），按一次 Esc 关闭「存活栈顶」弹层（多弹层并存只关最上，复用 globalStack 治理后的栈语义）；Toast 类（dismissOnOutsideClick=false）不响应 Esc。AstPopover/AstDropdown/表格筛选面板（AstPopover 实例）等全家自动获得 Esc。② AstDialog 键位（AntD Modal 对齐）：**Esc=取消**——GlassPane 新增内置 Esc 通道 `setEscapeAction`（Toolkit 级键监听，激活期窗口级生效，`setActive(false)` 自动清除动作并摘监听；模态期 gp 抢焦点故卡片的 WHEN_IN_FOCUSED_WINDOW 注册不可靠——实测后弃用该路径）；**Enter=确认**——卡片层 WHEN_ANCESTOR（焦点在卡片内按钮时命中，刻意不装窗口级避免劫持正文输入框）；`finish` 增防重入闸（Esc/Enter/按钮多通道并发只结算一次）。自检键盘相移出 EDT 大块（invokeAndWait 占用 EDT 期间队列事件无法分发，实证）。③ AstSelect filterable 模式 Esc 收起失效修复——绑定 WHEN_FOCUSED→WHEN_ANCESTOR（与方向键同口径）。④ **AstMessage key 合并语义**：`show(owner, type, text, durationMs, key)` 五参重载——同 owner 同 key 已可见时更新文本、复位存活时长并置顶（不新增条目、不参与超限排队）；ToastCard 增 `setText`（窗口尺寸随新首选尺寸重设）；新增 `info/success/warning/error(owner, text)` 四个类型化静态门面。⑤ **AstForm 失焦/变更校验时机**（AntD Form touched 语义）：失焦且值较获焦基线变化（或已标错）才做单字段校验；已标错字段文档/Item 变更即时复检撤错；未触碰字段不主动报错。监听递归装到输入子树（AstInput 等容器的内嵌原生文本框才是事件源）；`validateField` 与既有 `validateForm` 共用单字段口径；无 peer 组件树不投递 FOCUS 事件（实证 gained=0/lost=0），自检经 `onFocusLost` 直接驱动判定并断言内嵌文本组件已挂实时 DocumentListener。
- map token 层落地（系统审核 §三，AntD seed→map→alias 派生链补课）：Theme 新增三个 map 派生 token——`getPrimaryFillTint()`（light=#ECF5FF / dark=α18 主色，主色淡染填充面）、`getPrimaryBorderTint()`（light=#C6E2FF / dark=fillBase 合成不透明淡染，主色淡染描边）、`getPrimaryTextDeep()`（light=#1d6fb5 / dark=ensureContrast，主色深文字变体）；**light 渲染逐位不变**（历史字面值进 token，ThemeManager.selfCheck 双主题回归钉）。组件迁移六处：AstButton（文字按钮淡染/对比参照面、plain DEFAULT hover 边 ×2、**dark 禁用态底/边走 fillBase/borderLight——修复 dark 下 1.4:1 不可读与刺眼浅蓝 hover 边**，新增暗色禁用像素探针）、AstMenu（activeFill light 分支，dark 的 getFillLight 既有选择不动；disabledInk light 分支迁 textDisabled 并修正「无逐位相等 token」的陈旧注释）、AstCloseButton（hover 墨整体迁 primaryTextDeep，既有逐位自检继续覆盖）、AstCheckbox（禁用墨/禁用底/禁用边 ×4 迁 textDisabled，dark 不再残留 light 字面值）。规范文档对齐：component-design-guidelines.md §2.1 已删除的 ElementTheme 静态常量段改写为实例令牌（含 map 三 token）、§1.4 深色变体表改指向派生来源、§3.1 与动效表时长矛盾统一为 fast/base/slow 三档 token 口径。AstRichTooltip 自检固定 sleep 改 4s 轮询（门禁持续负载下偶发超时，2026-09-28 实证）。
- P1 缺陷修复批（系统审核 2026-09-28，10 项）：① 主题监听 addNotify 幂等重挂 + ThemeManager 按 identity 去重——组件经 remove/re-add 一次（JTabbedPane 切页/动态表单重挂）后切主题永久失联的缺陷修复；构造期注册保留（离层组件缓存刷新契约不变）。② AnimatedPopup 全局 AWT 监听惰性注册——构造/未展示路径不再向 Toolkit 泄漏整棵弹层子树。③ globalStack 关闭路径统一出栈 + 注册去重 + 重 show 再入栈——消除静态弹层栈僵尸条目。④ AnimationClock.tickAll 单实例异常隔离——坏监听器只摘除自身（RuntimeException，与 AsyncTasks.safely 同口径），不再冻结进程内其余动画。⑤ 表格 addRows 批量接口（模型+门面）——视图一次重建，万行导入 O(n²)→O(n)，事务性校验整批拒绝。⑥ spanKey 改 long 键——rawRow ≥65536 高位截断与低行号碰撞互相覆盖（row 65536 覆盖 row 0）。⑦ **行为变更**：expanded 详情展开集随 setRows/clearRows 清空——raw 键残留会把详情行错挂到新数据行（桥模型自检的「先收起残余展开」变通补丁随之删除；1.x「不清」行为废止）。⑧ AstInputNumber.setValue 按 precision 归一——修复键入提交后显示≠取值（precision=0 输入 50.123 显示 "50" 但取值 50.123）。⑨ AstInput 禁用边框走 borderLight token——dark 下不再出现 light 字面值 #E4E7ED 刺眼浅边框（light 逐位不变）。⑩ AstTableCore ⑴b 回归探针修正（右对齐图标带避让断言原探针矩形圈进图标带恒假）。
- 自检门禁 141→145：AstTableCore / AstTableModel / AstTableBridgeModel / BoxPlotData 四个孤儿 selfCheck（约 2300 行断言）纳入 run-checks.bat——此前 a2a9204 的 ⑴b 断言带病提交未被发现即为盲区实证。
- i18n 批 2（V2+）：日期时间族与图表 tooltip 术语 64 处 key 化（45 新键 ×3 包）——星期表头三组件共用、图表「暂无数据」统一复用 empty.default（§1.4 一致性债务收口）、MessageFormat 数字槽 String 契约；至此 i18n 全量 114 处收口（批 1+2），completeness 自检覆盖 97 键。

- i18n 批 1（评估 2026-09-27 §4；50 处/11 文件/34 新键 ×3 包）：MES 高频 chrome 文案全量 key 化——表格（筛选弹层/粘贴反馈/表尾合计）、上传（空态/状态/头部按钮/失败 tooltip）、向导（上一步/下一步/完成/步骤 a11y）、报警面板（标题/未确认徽标/空态/确认/a11y 概要）、Dialog 默认按钮（复用 messagebox.button.*）、MessageBox QUESTION「确认」与兜底「消息」（P1-E 漏网清偿）、Button「加载中」、Select（无匹配数据/已选 N 项）、Form 日期校验、DynamicForm（必须勾选/格式不正确）；en 值开发直写（交付前业务校订）。同批：R1 修复——AstAlarmPanel 3 处布局 stringWidth 与绘制同源取值（ackWidth/徽标/空态，换 locale 不再错位）；AstMessages.selfCheck 增三包 completeness 断言（键集两两相等 + 基础包值==zh 包值 + 批 1 键清单齐落）；受影响 selfCheck 断言 M2 化（与键取值比较，locale 无关）；Ruling-1 中文直写豁免废止入组件设计规范（新组件文案一律 key 化，存量按批迁移）。
- 实时数据 API（ChartData 滑动窗口追加）：`append`/`setWindowSize`/`getWindowSize`——类目名（时间戳）与各系列值按序追加、超窗自动移除最早采样（经既有 `Series.setValues` 重建，覆盖色/可见性保留，Series 零改动）、变更通知恰好一次（校验先于变更，失败不留半截状态）；`setWindowSize` 立即裁剪且仅确有裁剪时通知（负值 IAE 附值），上限持续生效于后续 append。折线图自检补实时场景节（连续 append × hover 悬停 × dataZoom 组合渲染不崩、窗口类目/系列对齐、zoom 窗口随 count 平移、窗口饱和后 lastPlotRect 几何稳定、hover 陈旧索引防御不崩）；组件页新增「实时数据」节（可编译示例）。V1 边界：库内不做采样定时器/节流（业务侧控制节拍，建议 30-50ms 一拍）；dataZoom 需锁定观察窗先关闭缩放。
- 散点图双 Y 轴接入（V2+）：AstScatterChart 子类镜像基类机制——XYSeries 轴登记、双域渲染、右轴名称；未登记零回归。
- SPC 自定义判异规则（V2+）：AstControlChart.addCustomRule/removeCustomRule——用户规则与 Nelson 并行判定合并归因（id 入 hover 标签），σ̂=0 平线一并跳过；事务性登记（试算通过才入表）。
- 图表图片导出（V2+）：AstChart.renderToImage/exportPng/copyToClipboard——离屏整图（与屏上同路径逐字节一致）、PNG（ImageIO，失败确定性 false）、剪贴板（headless ISE 附值）；家族全图继承。


### 附件上传面板（V2 备忘池销账）
- 新组件 AstUpload 附件上传面板（V2 备忘池销账）：选择/拖入 → 队列状态机（等待/上传/成功/失败/取消，终态封印）→ 进度与终态 → 移除/重试；真实传输由业务 UploadHandler 回报（库零网络依赖）；门禁 140→141。
### 表格树形层级（V2 备忘池销账）
- 表格树形层级（V2 备忘池销账）：AstTableModel 树形登记与 DFS 视图（兄弟递归排序、筛选自上而下裁剪）；AstTable 第一叶列缩进+chevron、键盘收展、冻结列组合；纯平表渲染逐像素零变化。

### 通用双 Y 轴（V2 备忘池）
- 图表通用双 Y 轴（V2 备忘池）：AstChart 新增系列轴登记 setSeriesAxis 与副轴名称/右轴通用绘制；折线图、柱状图接入（堆叠分轴独立累计、缩略条分域）；默认未登记渲染逐像素零变化。

### 表格编辑 V2（粘贴空串统一 + 聚合通知）
- 表格编辑 V2 小项：粘贴空串统一语义——CHECKBOX/COMBO/DATE 空串=清格（与 NUMBER/DATE 统一，Excel 含空格往返不再整批拒绝；编辑器提交路径不变）；新增 PasteListener.onPasted 粘贴聚合通知（单次回调，与逐格通知并存）。

### Wafer Map 比对模式（V2 首项）
- Wafer Map 比对模式（V2）：AstWaferMap 新增 setCompareAgainst——基线差分可视化（同码 die 降饱和、异码 die 全彩 + danger 描边、悬停显示基线值），尺寸不符自动退出比对。既有用法零变化（默认关闭）。连续值 ColorScale/双 map 同屏 V2+。

### Select 键盘导航（V2 增量）
- AstSelect 键盘导航（V2 增量）：弹层打开时 ↑/↓ 循环移动激活行（自动滚动入窗换窗）、Enter 选择/勾选、与实时筛选/鼠标点击共存；激活行高亮。既有用法零变化（弹层未开不劫持方向键）。

### SPC 判异规则可配置（SPC V2）
- SPC 判异规则可配置（V2）：SpcStatistics 新增 SpcRule 枚举与规则集重载/单点归因 violatedRulesAt（显示层复刻收编单源）；AstControlChart 新增 setViolationRules/getViolationRules（默认全四规则，既有用法零变化）。

### I-MR 联图（SPC V2）
- I-MR 联图（SPC V2）：AstControlChart 新增 setShowMr——主图下方 MR 副图（移动极差柱 + D4 控制上限线，共享类目轴，MR_i 归属类目 i+1）；SpcStatistics 补 D3/D4 系数与 mrLimits（σ̂=0 容忍口径对齐）。既有用法零变化（默认关闭）。

### 表格组件页（文档收尾）
- 文档：新增 AstTable 组件页（docs/components/table.md）——快速开始/数据操作/排序筛选/编辑（类型化编辑器、Ctrl+V 矩形粘贴事务语义、脏行批量提交）/导出（CSV/TSV/剪贴板）/合并与冻结/行展开·合计·右键·空态全量语义 + 公开成员全列方法表（3 构造器 + 43 方法，列定义 AstTableColumn 全 API 一并列入），api-checklist 台账同步闭合旗舰组件文档缺口；示例片段经 DocSnippetCheck 真编译把关。

### 可关闭 Tabs / 多选级联（阶段三收尾 B1/B2）
- AstTabs 可关闭标签：`setTabClosable(index, closable)` + `removeTab(index)` + 多关闭监听器（`addTabCloseListener`）；可关闭标签标题尾部自绘 ×（AstIcon.CLOSE，命中区 = 标题尾部 16px，报警面板自绘命中先例）；关闭选中标签焦点移相邻（优先后继、末位取前驱）。单选/选中/键盘回归不回退。
- AstCascader 多选级联：`setMultiple(true)` 叶级自绘勾选（仅叶子，父节点仍导航）、`getSelectedPaths()` 返回多条完整路径、显示区 Tag 样式简化直绘 pill（放不下折叠 +N、首个超宽省略号截断）；multiple=false 单选 API/渲染零变化（multiple 时 getSelectedPath 返回首条或空——javadoc 声明）。

### 动态表单 + 向导（阶段三收尾 B3）
- AstDynamicForm 动态表单（新组件，extends AstForm）：`FieldSpec`{label, inputType TEXT/NUMBER/DATE/SELECT/CHECKBOX, required, regex, defaultValue} 声明式规格，`addFieldSpec`/`clearFieldSpecs` + `build()` 构建期一次性展开为 addField（MES specs JSON 驱动录入的落地基础；JSON 解析不做——业务侧供 spec 列表，零依赖）；校验复用 validateForm。
- AstWizard 向导（新组件）：步骤条复用 AstSteps + 内容卡 + 上一步/下一步/完成导航；`addStep(title, content[, validator])`/`setFinishAction`/`next()`/`previous()`/`getStepCount()`；`StepValidator` 校验失败阻止 next（previous 不校验）；末步按钮变「完成」，next() 不隐式完成。
- 两组件均 selfCheck + 组件页（docs/components/dynamicform.md、wizard.md）+ 门禁挂项，自检 138→140 项。

### 杂项收尾（阶段三收尾 B4）
- a11y 最小语义巡检（五组件 AccessibleName 补齐；全面 AccessibleContext 改造 V2）：AstParetoChart 数据摘要、AstSelect 单选显示区/多选已选概要、AstScanField 内层文本域扫码语义、AstAlarmPanel 未确认/总条目数、AstDescriptions 标题与条目数。
- MemoryProbe 内存探针（framework 手动 runner，照 UiLargeBench 惯例、不在门禁脚本）：面板装配/表格构建/弹层开合 500 轮后 gc×2 堆对照（指示性口径，7×24 挂机口径起步版）。
- 文档：docs/framework/ci.md（GitHub Actions/Jenkins 挂 run-checks.bat 最小样例，非仓库 CI 配置——零基础设施承诺）、docs/framework/api-checklist.md（公共 API 覆盖台账 + 待补列表）。
- **Upload 上传 / 树表格 V2 备忘（本轮不做，理由备案）**：Upload 与核心表单/表格场景耦合弱、独立文件管理语义（多文件队列/分片/进度/预览）自成体系，降 V2 单独立项；树表格为 AstTable 大改造（树形展开列 + 表格列族正交组合，牵动模型/渲染/选择三层），收益/风险比不支持本轮收尾内实施，降 V2。HiDPI 真机实测与 a11y AccessibleContext 全面改造同样降 V2（本轮无真机环境/需外部评审）。

### 报警面板（阶段三）
- AstAlarmPanel 报警面板（阶段三）：常驻报警墙——等级条目（INFO/WARNING/CRITICAL 派生墨）、未确认 CRITICAL 呼吸（Animator goLoop，动画开关降级静态）、acknowledge/acknowledgeAll 确认语义、未确认徽标与自动排序（未确认在前、同级时间倒序）、三回调。自检 137→138 项。声光/事件总线 V2。

### 表格编辑增强（阶段三）
- 表格编辑增强（阶段三）：列级类型化编辑器（NUMBER/CHECKBOX/COMBO/DATE，AstTableColumn.editor 配置）、矩形区 Excel 粘贴批量录入（TSV 事务写入，类型拒绝整批回滚）、脏行标记与 commitDirtyRows/discardDirtyRows 批量提交约定 + 行首脏条视觉。V1 边界：无撤销/重做、无 onPasted 批量通知聚合（V2）。

### Select 弹层窗口化 + 实时筛选（P3-③）
- AstSelect 弹层窗口化（P3-③）：10k 选项弹层打开/筛选/滚动全链数百 ms 内（探针基线 196-205/149ms），弹层子组件数恒 ≤ 可见窗口（结构性断言）；筛选输入框补 document listener——键入实时过滤（修复与 Element filterable 语义偏差的缺陷）。UiLargeBench 前后对照见 docs/benchmarks/ui-large.md。

### 打印封装（P2-F）
- 打印封装（P2-F）：新增 framework.util.PrintUtil——组件适宽缩放 + 纵向分页切片可打印（无头可测），printComponent/printTable 便捷入口（PrinterJob + 可选系统对话框，尺寸 finally 恢复）。自检 136→137 项。打印预览/页眉页脚/PDF V2。

### ScanField 扫码输入框（P2-E）
- AstScanField 扫码框（P2-E）：extends AstInput——WHEN_ANCESTOR ENTER 提交（trim 非空回调+清空+自动重聚焦）、同码时间窗连扫去重（即时判定）、空码 danger 派生墨边框脉冲反馈（Animator）。自检 135→136 项。位移式 shake/声光 V2。

### Descriptions 描述列表（P2-D）
- AstDescriptions 描述列表（P2-D）：N 列等宽网格键值对展示——跨列 span、边框/无边框两形态、标签三档对齐、可选标题；间距/尺寸全 token（确定性四律）。自检 134→135 项。

### Pareto 帕累托图（P2-C）
- AstParetoChart 帕累托图（P2-C）：降序柱 + 累积%折线（右轴固定 0-100%）+ 80% 参考线 + hover 三要素；文案经 AstMessages 新键 pareto.legend.*（i18n 框架首个消费者，三包 16→18 键）。自检 133→134 项。通用双轴机制 V2 评估。

### Gantt 甘特图（只读版）（P2-B）
- AstGantt 只读甘特（P2-B）：新增 chart.GanttBar/GanttData 与 ui.AstGantt——资源行×时间轴、状态色块（类别注册表，派生墨 ≥3:1 双主题）、当前线、条悬停气泡（时长自适应时间刻度）。自检 131→133 项。拖拽调度/缩放平铺/依赖箭头 V2。

### Wafer Map 晶圆图（P2-A）
- Wafer Map 晶圆图（P2-A）：新增 chart.WaferMapData（die 码矩阵）与 ui.AstWaferMap——圆形轮廓裁剪（die 中心判据）、notch/flat 缺口（四方位）、PASS/FAIL/EDGE 默认类别 + 业务覆盖色、die 悬停气泡（键盘/时序纪律同库内先例）。自检 129→131 项。比对模式 V2。

### 国际化框架（P1-E）
- i18n 框架（P1-E）：新增 framework.util.AstMessages——ResourceBundle 承载（UTF-8 Control 适配 JDK 8）、Locale 切换、三级回落（目标语言→基础包 zh-CN→key）；首批四组件文案迁移（MessageBox/Pagination/Form/Empty），中英双包 16 键。自检 128→129 项。V1 语义：setLocale 后新取值生效，已渲染组件不自动刷新（V2 全局监听）。

### SPC 控制图（P1-D②③）
- SPC 控制图（P1-D②③）：新增 chart.SpcStatistics（I-MR 统计量/Nelson 1-4 判异/Cp-Cpk 纯函数）与 ui.AstControlChart（单值控制图：CL/UCL/LCL 自绘、判异点标红、Cp/Cpk 能力角标、最近点 hover；规格限经 addReferenceLine 自加）。自检 126→128 项。

### 右键菜单（P1-C④）
- AstContextMenu 右键菜单（P1-C④）：自绘 Element 风格菜单（项/分隔线/禁用/危险项），AnimatedPopup 承载（翻转/贴边/键盘 ↑↓·Enter·Esc 可达）；AstTable.setContextMenu 表体右键集成（命中行选中同步），漏斗带右键让位落裁（面板=左键语义）。自检 125→126 项。

### 表头筛选漏斗（P1-C③）
- 表头筛选漏斗（P1-C③）：表头每列漏斗图标（未筛选 placeholder 色/已筛选 primary 派生墨色（3:1））→ AstPopover 筛选面板（输入预填+确定/清除，ENTER 提交），走既有 RowFilter 列包含匹配、多列 AND 内核；命中分流不干扰表头排序；窄列（<44px）隐藏入口。门面新增 getColumnFilter(leafCol)。类 javadoc 同步清偿"漏斗 UI 未重实现"过时表述。

### 合并单元格渲染（P1-C②）
- 合并单元格渲染（P1-C②）：setSpan 合并视觉落地——两遍绘制（覆盖被合并格+锚点扩展），rowspan 跟随视图行序并跳过展开详情行，colspan 在自定义 renderer 列截断，冻结带内锚点不渲染合并视觉（V1）、滚动区锚点在冻结带边界钳制；类 javadoc 同步清偿"暂不渲染冻结带/合并视觉"两处过时表述。

### 表格导出（P1-C①）
- 表格导出（P1-C①）：AstTable 新增 exportCsv（RFC 4180 CSV，UTF-8 带 BOM，中文 Excel 直开）与 copyTsvToClipboard/toTsv（剪贴板，Excel 可直接粘贴）——导出当前排序+过滤视图，首行为叶子列标题；新静态工具 framework.util.TableExportUtil。自检 124→125 项。

### 实时性基础设施（P1-A）
- 实时性基础设施（P1-A）：新增 framework.util.Debouncer（trailing 防抖）/ Throttler（leading+trailing 节流，状态机冷却不读墙钟）与 framework.AsyncTasks（SwingWorker 封装——后台执行、回调必在 EDT、异常解包、可取消）；docs/framework 新增《异步与节流》页（含 AstProgressOverlay/AstLoading 对接模式）。自检 121→124 项。

### 图表参考线 API（P1-D①）
- 图表参考线 API（P1-D①）：AstLineChart/AstScatterChart/AstBarChart 新增 addReferenceLine/clearReferenceLines——横向数据坐标线（默认主题 danger 派生墨虚线 + 右端标签），值自动并入 y 域，不随缩放窗口跳动；SPC 控制图（P1-D③）前置。默认线色取主题 danger 的非文本 3:1 派生墨（浅色 #F56C6C→#EF6969、暗色原色不变；AstRate warning 墨同款 ensureContrast 惯例——浅色 danger 原色对白底仅 2.90:1，未达 WCAG 1.4.11 非文本线）。

### 图表轴名称与 Y 轴刻度重叠修复
- **新增**：`AstChart` 轴名称 API `setAxisNames(String xName, String yName)` + `getXAxisName()`/`getYAxisName()`——X 名称水平居中于绘图区下方（类目文字带之下）、Y 名称沿左缘旋转 -90° 垂直居中（刻度文字带外侧），文字走 axisTextColor + caption 字体，名称带空间自动计入布局；任一参数 null 表示该轴不显示，默认双 null 向后兼容（不设置时渲染与布局逐像素零变化）。全部直角系轴图（柱状/箱线/K 线/折线/散点/瀑布）经基类 `paintYAxis` 统一获得；`AstScatterChart.setAxisLabels` 上收为基类 `setAxisNames`（同义迁移）。
- **修复**：六类直角系轴图 Y 轴首尾刻度重叠（用户实测折线图 30/40、120/130 粘连）——`niceTicks` 按 floor/ceil 生成的域外首末刻度此前被 `LinearScale.normalize` 钳制到绘图区边缘、与相邻刻度字形间距小于文字高；现各图比例尺域对齐为 niceTicks 首末刻度域（首尾刻度恰落绘图区上下边、间距均匀，网格/数据覆盖随之到边属缺陷修复的正确行为），`paintYAxis` 另加域外刻度跳过防御。

### 修复（无障碍 / 遗留清理）
- **无障碍**：浅色主题"红字文本"WCAG AA 修复——新增 `Theme.getDangerText()` 语义 token（默认按 `ElementTheme.ensureContrast(danger, fillBlank, 4.5)` 向黑派生，浅色 = `#BE5454`，对白底 4.58:1；暗色 = 别名 `getDanger()`，本已 6.36:1）。`AstForm` 错误提示文字 `#F56C6C`（2.90:1）→ `#BE5454`（视觉变化：浅色表单红字加深；按钮/徽章等 danger 底色与边框用途不变）。
- **修复**：`AstChart` 内部 tooltip 底色收编浮层表面 token `getOverlaySurface()`——暗色下 tooltip 底 `#141414` → `#262727`（提亮一级，与弹层/下拉同源；浅色 0xFFFFFF 等值零变化）。
- **Demo**：`ComponentShowcase` carouselCompareUnit 滑块文字白字（2.78:1）→ 深墨 `#303133`（4.68:1），对两块固定色板底达标 WCAG AA。
- **无障碍**：`AstForm` 必填星号 `#F56C6C`（对白底 2.90:1，连非文本 3.0 线都不达）→ `getDangerText()` `#BE5454`（4.58:1，文本 AA 达标；暗色零变化），主题切换同步刷新；demoCarousel 主展示三张幻灯文字白字（2.78/2.25/2.19:1）→ 深墨 `#303133`（4.68/5.80/5.95:1）（视觉变化：浅色必填星号与幻灯文字加深，均为无障碍修复）。

### Demo 收敛（BREAKING，开发面）
- 47 个独立 `*Demo` 类退役：`ComponentShowcase` 成为唯一演示入口（七大分类 + 布局体系实景页）。
- 300 条 demo selfCheck 断言完成审计迁移（DUP 241 删除 / UNIQUE 38 迁回组件 selfCheck / STALE 21 随页退役），净测试覆盖损失为零（审计表见 docs/superpowers/specs/2026-09-22-demo-consolidation-design.md 附录）。
- `build.bat` / `run-checks.bat` 收编：自检条目 145 → 121（demo 级联移除，组件 selfCheck 全保留）。
- 迁移建议：脚本中引用 `org.swelement.demo.*Demo` 的调用改指向 `org.swelement.demo.ComponentShowcase`；组件级行为验证改用各组件 `selfCheck`（`java -ea -cp out org.swelement.ui.<组件>`）。


### BREAKING CHANGES
- `AstScatterChart.setAxisLabels(x, y)` 上收为基类 `setAxisNames(x, y)`（同义迁移，2026-09-23 轴名称批次）。

**Mac 主题退役（布局体系 T10b，v1.0 breaking change）**

- **移除** `element-mac` 与 `element-mac-dark` 两个内置主题（`ElementMacTheme` / `ElementMacDarkTheme`）。内置主题收编为 `element-light` / `element-dark` 双主题；`ThemeManager.getAvailableThemes()` 不再返回 mac 两项。
  - 迁移：使用 `ThemeManager.setCurrent("element-mac")` 的代码改用 `setCurrent("element-light")`；使用 `"element-mac-dark"` 的改用 `setCurrent("element-dark")`。
- **移除** `Theme.isMacStyle()` 标记方法与全部 33 处组件视觉分支。mac 密度（28px 压平高度、6px 圆角、12px 按钮内边距、按下缩放）不再存在；控件高度回归确定性律 2 —— `SizeTier`/`getControlHeight` 三档 {40, 32, 28} 全主题唯一。
- **移除** `MacTrafficLights` 交通灯组件（`org.swelement.ui.MacTrafficLights`）及 `MacTrafficLightsDemo`。`AstDialog` / `AstNotification` 标题栏回归标准关闭 ×（`AstCloseButton`）。
  - 迁移：仍需三色圆点交互的项目请自行实现或复制 v1.0.0 的 `MacTrafficLights` 源码。

### 新增（MES 行业图标）
- AstIcon 新增 27 枚 MES 行业图标：EQUIPMENT/RUN/STOP/IDLE/DOWN/MAINTENANCE（设备状态）、WAFER/DIE/CASSETTE/LOT/MATERIAL/WAREHOUSE（晶圆物料）、TEMPERATURE/PRESSURE/FLOW/POWER/RECIPE/THICKNESS（工艺参数）、SPLIT/MERGE/BYPASS/REWORK（批次操作）、BARCODE/QRCODE/SCAN/ROUTE/TRAVEL_CARD（扫码流转）。

---

## [1.0.0] — 2026-09-04（首个企业可交付版 / M1）

首个达到"可交付企业团队长期使用与二次开发"状态的版本。补齐了 5 个 P0 阻塞项。

### 新增（M1 可用性基础设施）
- **P0-1 键盘可达性**：`AstInteractiveComponent` 基类统一 `setFocusable(true)` 并注册 Space/Enter 键绑定；浮层统一 Esc 关闭并归还焦点；各交互组件 `selfCheck()` 断言可聚焦与键绑定存在。**按视觉优先决策不绘制焦点环**（焦点环在大面积组件上会破坏显示效果；焦点状态仍驱动 FOCUS 动画，子类可通过 `focusProgress()` 取用）。
- **P0-2 弹层跟随**：`AnimatedPopup` 新增宿主 `ComponentListener` / `HierarchyListener` 与祖先 `JViewport` 的 `ChangeListener`，滚动、宿主移动、窗口缩放时自动关闭浮层并卸载监听器（无泄漏）。
- **P0-5 主题体系统一**：保留 `ThemeManager` 运行时体系，`ElementTheme` 降级为默认值提供者，全局引用切到 `ThemeManager.getCurrent()`，换肤全量生效。

### 文档与工程化
- **P0-3 文档-代码一致性**：14 篇组件文档全面改用 `Ast*` API；新增 `tools/DocSnippetCheck.java` 抽取文档中的 Java 示例编译校验 + 命令/链接存在性校验，并接入 `build.bat` / `run-checks.bat`（永久防止再次漂移）；新增 `tools/DocScreenshotGen.java` 生成 32 张文档截图；`README.md` 补全 43 组件总览与全部 Demo。
- **P0-4 工程化与发版**：新增 `pom.xml`（Java 8，`maven-compiler-plugin` release=8，附带 sources/javadoc jar）；新增 `LICENSE`（Apache-2.0）；确定版本号 `1.0.0` 并打首个 git tag `v1.0.0`；`.gitignore` 增加 `.idea/` 并清理已提交的 IDE 配置。

### 修复（M1 后补丁）
- **抽屉点击遮罩关闭**：`AstDrawer` 原实现点卡片外黑半透明遮罩无反应（根因为 `GlassPane` 未挂 `MouseListener`，AWT 静默丢弃遮罩上的 `MOUSE_PRESSED`）。现已在 `openNew` 给 `GlassPane` 挂 `MouseAdapter`，仅当落点在卡片 bounds 之外才关闭；并就 `GlassPane` 复用的特性在两条关闭路径卸载该监听器，避免旧监听器残留触发重复 `onClosed`。`selfCheck` 新增负向/正向断言。

### 已知限制（M1 仍存，见评估文档 M2/M3）
- 不支持 LookAndFeel 切换、无障碍（AccessibleContext）、JTable/JTree CellRenderer 内嵌。
- HiDPI 未实测；无 JUnit 数据层单测；常量体系（`AstSize`/`AstType`）尚未统一（计划在 Breaking Change 中处理）。
- 企业刚需缺口：Table 分页/单元格编辑、Upload、日期范围选择、表单跨字段/异步校验等（见 M2/M3 路线图）。
