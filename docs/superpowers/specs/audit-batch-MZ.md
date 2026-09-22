# 断言审计表——M-Z 批（T1/2）

判定 rubric：`.superpowers/sdd/2026-09-22-demo-consolidation/audit-rubric.md`。
计数口径与 A-L 批一致：每条 `assert` 语句计 1 条（复合条件不拆分）。S-5 豁免沿用。

| Demo | 断言数 | DUP | UNIQUE(迁至) | STALE | 备注 |
|---|---|---|---|---|---|
| AstMenuDemo | 2 | 1 | 1 → AstMenu.selfCheck | — | DUP：竖向高 3*40 逐字等价于 AstMenu.selfCheck"vertical height = 3*ROW_H"（paint 不抛错两条无 assert 不计）。UNIQUE 迁移：setSidebarWidth(200) 后 pref 宽 200——组件只断默认宽 DEFAULT_SIDEBAR_W，无 setter 传播断言；迁入竖向节并回设默认宽 |
| AstNotificationDemo | 0 | 0 | — | — | 有 selfCheck 但无 assert（仅面板构建+离屏绘制冒烟），DUP 0 条 |
| AstP2P3Demo | 0 | 0 | — | — | 无 selfCheck（复合 P2/P3 展示页），DUP 0 条 |
| AstPopupDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstProgressOverlayDemo | 13 | 13 | — | — | install(null) IAE、install 后 isInstalled、幂等 install 返回同句柄、遮罩入 JLayeredPane（demo findOverlay 扫描 ↔ 组件 overlay().getParent()==lp 同一契约）、覆盖 target 边界、fade=1 底 alpha>120、中心指示器像素>0、remove 后 isInstalled=false、遮罩离开层级、remove 后可重装、dark 重装（等价组⑤重装+组③绘制；dark 配色由组件四主题对比度矩阵覆盖）、dark 遮罩在层、主题现场恢复（demo 守卫 ↔ 组件矩阵 finally 同一恢复契约）——与 AstProgressOverlay.selfCheck 组①~⑤逐组等价（组件另有动画 dispose/client property 清空/SPIN_CYCLE_MS 断言，为组件超集） |
| AstRadioDemo | 9 | 5 | 4 → AstRadio.selfCheck | — | DUP：buttonStyle 默认/setButtonStyle true/false、按钮态高 32、宽=文字+40（组件 P4.1 同名断言；选中态主色像素断言本就在组件，demo 注释自认）。UNIQUE 迁移：①Group 初始 selected==先加者 ②Group 互斥（y 选中后 x 自动取消——组件无任何 Group 契约断言）③未选中按钮态背景不透明 alpha==255 ④未选中不得主色填充（组件只断选中态==PRIMARY）——均迁入 AstRadio.selfCheck P4.1 节 |
| AstRichTooltipDemo | 20 | 14 | 6 → AstRichTooltip.selfCheck | — | DUP：null title/description/invoker/register 双 null/unregister(null) IAE×6（组件参数校验节同名）、初始无弹层（等价组件 shownInvoker==null/弹层 parent==null 未显示契约）、悬停 500ms 弹层挂载、面板标题一致、面板段数、离开脱离层级、手动 show 弹层/标题、hide 脱离（组件 3)~7) 节逐条等价）。UNIQUE 迁移：①getTitle 读回 ②\\n 拆段+空行过滤剩 3 段（组件输入无空行，未覆盖过滤契约）③段落顺序保留 ④getParagraphs 克隆数组 ⑤⑥面板段落**内容**一致（悬停+手动 show 两路——组件只断段数）：迁入组件 selfCheck 组 0) 内容模型节 + 悬停/手动 show 块 |
| AstSegmentedDemo | 14 | 12 | 2 → AstSegmented.selfCheck | — | DUP：段数 3、首选高 32、首选宽>3*24（组件断精确段宽和，更强等价）、setSelectedIndex 往返+监听、同值去重、-1 取消并通知、按下段 0、doClick 重发、图标段选中、主题恢复（组件矩阵 finally）。UNIQUE 迁移：①setSelectedIndex(99) 越界被忽略读回 2（组件该处**只有注释无断言**）②纯图标段计入段数（组件只断 addItem 返回非 null）——迁入组①/组③ |
| AstSplitButtonDemo | 14 | 11 | 3 → AstSplitButton.selfCheck | — | DUP：主区点击双回调、次级区不误触、无供给器静默、AstMenu 弹出/收起、JPopupMenu 弹出/收起、禁用两区不触发、doClick、主题恢复——组件组②③逐条等价；高 32 等价"默认档高应为 32"。UNIQUE 迁移：①构造文字读回 ②setText 生效 ③首选宽>26（含主区+次级区，组件 zoneAt 用手设宽 100、无 prefSize 构成断言）——迁入组① |
| AstStepsDemo | 14 | 12 | — | 2 | DUP：setCurrent 读回、setStepStatus ERROR/SUCCESS 读回、setStepIcon 读回+未设为 null、simple 开关+高度更矮、nav 初始 0、下一步推进/末步不越界/上一步回退（组件 B8 next/prev 节含钳制全矩阵）——同一契约。STALE：①"buildNav 应返回被驱动的步骤条"②"应挂上一步/下一步两个按钮 found==2"——均为 demo 导航面板结构断言（buildNav/clickFirst 为 demo 专有帮手），随 demo 退役；导航契约由组件 next()/prev() 断言覆盖 |
| AstStyledLabelDemo | 14 | 10 | — | 4 | DUP：构造读回、setText(null) 空串、负 start/零 length/null style IAE、addStyleRange 计数（组件 count==1 同契约）、clearStyleRanges 清空、单行高=字体高+2*PAD_Y、窄容器不折行、主题恢复——组件组①⑤及 dark 节等价。STALE：①②readable(primary) 强调色对比度两条（readable/contrastRatio 为 demo 专有帮手，且组件 javadoc 明示"调用方自选 fg 的对比度由调用方负责"）；③④demo 行/标签不被压缩两条（buildContent 页面布局守卫，随 demo 退役）；反白徽标对与默认文字对比度已由组件组⑥（含 dark）覆盖 |
| AstTableDemo | 23 | 18 | 1 → AstTable.selfCheck | 4 | DUP：C3 树表叶子数/顺序/双层表头（组件 1175-1178 同契约）、C4 选择全矩阵（TableCore 1833-1854 覆盖单选/多选/读回/清空/viewRows）、C2 冻结不滚动（组件 T3 横向滚动+冻结 scrollRectToVisible 断言同契约，demo regionsEqual 为同契约像素实现）、rowCount/setRows（组件 1074-1079）。UNIQUE 迁移：rawRowCount 与 setRows 一致（已落 AstTable:1080，自检绿）。STALE：sections==10/t2f 定位/sp2 定位/t7 桩定位——demo 页面结构断言随退役 |
| AstTabsDemo | 2 | 1 | 1 → AstTabs.selfCheck | — | DUP：高度公式 max(3*ROW_H,200) 与侧宽无关（组件 602 已有同式断言）。UNIQUE：自定义侧栏宽传播（demo 断 200+280，组件原只断默认档）——迁移为自定义宽断言块（已落 AstTabs:603-607，现场恢复默认宽，自检绿）。【评审整改：原表误标 2 UNIQUE】 |
| AstTimePickerDemo | 17 | 11 | 6 → AstTimePicker.selfCheck | — | DUP：档位三高/触发框高/禁用/监听注册（组件同契约）。UNIQUE 迁移（代理中断前已落组件，控制器核验自检绿）：默认非区间 isRangeMode、setRangeMode 读回、区间 getTime ISE、时列选中回调 fired（评审整改：补载荷断言 firedHour==15）、触发框首选宽 180、时列定位 hourList!=null（原表第 6 项误写"非区间 getDate 默认值"，实际无此 demo 断言） |
| AstTimelineDemo | 3 | 3 | — | — | DUP：无图标 null（组件 615/617 断 3/4 参默认 null）、USER/CIRCLE_CHECK setIcon（组件 612-619 断 STAR/CHECK set+getIcon 同契约） |
| AstTriStateCheckBoxDemo | 17 | 17 | — | — | DUP：三态循环/布尔语义/幂等/setState(null) 忽略（组件 284）/setSelected 转换/事件计数（组件 292-304 同数字）/首选 24×24（组件 311）/像素与主题恢复（组件矩阵） |
| BadgeDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| ButtonDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| CheckboxDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| FrameworkDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页；框架演示归 showcase 已有框架节） |
| InputDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| MenuDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| PaginationDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| ProgressDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| RadioDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| SelectDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| SliderDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| SwitchDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| TabsDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
| TagDemo | 0 | 0 | — | — | 无 selfCheck（纯目视页） |
