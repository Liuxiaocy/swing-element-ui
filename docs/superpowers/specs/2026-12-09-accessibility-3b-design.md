# 批次三 · 3b：展示/composite 件语义无障碍（角色清退与族级声明）

- **日期**：2026-12-09
- **状态**：已获用户设计确认（composite 零声明 / 图表 CANVAS / 输入族 TEXT / 浮层面板不动 四项裁定），待实施
- **关联**：`docs/superpowers/specs/2026-12-09-accessibility-3a-design.md`（3a 基类钩子机制）；
  规范 §3.8；决策日志 2026-12-09「语义无障碍基类与交互件角色」

## 1. 普查结论（main=091c5392 只读普查）

- 存量旧 `getAccessibleContext()` 自覆写**恰好 17 处**，宿主全部继承 AstAbstractComponent
  （直接或经 AstDisplayComponent/AstContainerComponent），删覆写即吃到基类钩子。分三类：
  - **A 类 · 读时写回型 7 处**（与 AstChart 旧缺陷同型——每次读取都把派生名写回显式名，
    覆盖业务写点）：AstBreadcrumb:240、AstCollapse:239、AstPageHeader:369、AstTable:976、
    AstTransfer:263、AstSteps:303、AstTabs:561。
  - **B 类 · 读时派生型 3 处**（匿名 getAccessibleName，不写回不冲突）：AstEllipsis:136、
    AstImage:394、AstDatePicker 内层 ShortcutItem:2044。
  - **C 类 · 写点型 7 处**（惰性空上下文 + 构造/方法写点）：AstAlert:260、AstBarcode:398、
    AstQrCode:945、AstTag:333、AstStatistic:187、AstWizard 内层 ErrorRow:432、AstSkeleton:692。
    其中 4 处存在「改名不刷新」旧缺陷：AstBarcode/AstQrCode/AstTag 的 setText、
    AstStatistic 的 setLabel/setValue——写点只在构造期执行一次。
- composite 包 22 个页面容器全部 `extends AstContainerComponent`（能吃基类钩子）；
  AstFormDialog/AstFormDrawer 与 ui 侧浮层宿主（Dialog/Drawer/Message/Notification/
  ProgressOverlay/RichTooltip）是静态窗口 API（非 JComponent），角色落点在内层面板。
- JDK 8 `AccessibleRole` 共 63 常量，**无 CHART**；自绘组件标准角色为 CANVAS。

## 2. 裁定记录（2026-12-09 AskUserQuestion）

1. composite 22 页面容器：**统一 PANEL 零声明**（基类默认即 PANEL，白名单断言钉住）。
2. 图表/图形族：**CANVAS，AstChart 基类一处声明**（10 子类 + 图形近似族白得）。
3. 输入例外族（非交互基类但可输入）：宿主声明 **TEXT**（内层 JTextComponent 本就是
   Swing 原生 TEXT，宿主对齐一致）。
4. 浮层内层面板（Dialog$DialogCardPanel/Message$ToastCard/Drawer$DrawerPanel/
   RichTooltip$TooltipPanel/ProgressOverlay$Overlay）：**不动，留 PANEL**（3b 面收窄，
   容器角色收益有限）。

## 3. 清退设计（17 处 → 0 处）

- **A 类 7 处**：删覆写，名称派生逻辑平移进 `accessibleName()` 钩子（数据派生、每次取用
  即刷新——写回覆盖缺陷随迁移消除）。AstTabs 无选中时钩子返回 null（清名语义保留）。
- **B 类 3 处**：删覆写，getAccessibleName 匿名逻辑平移进钩子。
- **C 类 7 处**：删覆写，名称改钩子（Alert title、Barcode/QrCode/Tag text、Statistic
  label+格式化值、ErrorRow 保留 show() 写点亦可改钩子 msg 派生、Skeleton i18n 键）。
  **顺带修复 4 处刷新缺陷**：钩子每次取用即刷新，setText/setLabel/setValue 后名称自动跟上。
- 迁移后全库 0 处自覆写，规范 §3.8 的「存量 17 处过渡豁免」句删除。

## 4. 角色映射表（族级声明，子类白得）

| 族 | 组件 | 角色 |
|---|---|---|
| 文本/标签 | AstStyledLabel、AstMarkdown、AstTypewriter、AstEllipsis、AstTag、AstBadge、AstStatistic | LABEL |
| 分隔/图标 | AstDivider / AstIcon | SEPARATOR / ICON |
| 进度 | AstProgress、AstCircularProgress、AstLoading、AstGauge | PROGRESS_BAR |
| 占位 | AstSkeleton | PANEL（纯装饰占位，名 = i18n「加载中」） |
| 表格 | AstTable | TABLE |
| 页签 | AstTabs | PAGE_TAB_LIST（AstSegmented 先例） |
| 列表语义 | AstChatList、AstTimeline、AstListPage（ui+composite）、AstRecordList、AstFormList | LIST |
| 键值对 | AstDescriptions | LIST |
| 反馈 | AstAlert → ALERT；AstMessageBox → OPTION_PANE；AstTooltip、AstPopconfirm、AstRichTooltip → TOOL_TIP | 见左（实现期核实：AstMessageBox/AstTooltip/AstRichTooltip 为静态窗口 API 非组件，移出扩表；见决策日志 2026-12-09 3b 条目） |
| 右键菜单 | AstContextMenu | MENU（AstMenu 先例；2026-12-10 终审补钉进契约测试精确角色表） |
| 图表/图形 | **AstChart 基类 → CANVAS**（10 子类白得）；AstBulletChart、AstFunnel、AstGantt、AstHeatmap、AstSankey、AstSparkline、AstTreemap、AstWaferMap、AstCalendarHeatmap 若不挂 AstChart 则各自声明 CANVAS | CANVAS |
| 图形件 | AstImage、AstAvatar → ICON；AstBarcode、AstQrCode → CANVAS（名 = 码值） | 见左 |
| 状态 | AstModelStatus → STATUS_BAR；AstResult、AstEmpty → PANEL | 见左 |
| 输入例外族 | AstInput、AstTextArea、AstSearchInput、AstScanField、AstFloatField、AstMentions、AstAutoComplete | TEXT |
| 取色 | AstColorPicker | COLOR_CHOOSER（JDK 原生） |
| 手风琴/穿梭/步骤/向导/面包屑/页头 | AstCollapse、AstTransfer、AstSteps、AstWizard、AstBreadcrumb、AstPageHeader | PANEL（名称已携带进度/路径语义） |
| composite 22 页面 + ui 布局容器（Container/Panel/Row/Column/Grid/Section/Split/Space/Affix/Anchor/Card）+ AvatarGroup/Watermark/Popover | — | PANEL 零声明（基类默认） |

注：图形近似族与 AstChart 的继承关系以实现期核实为准（普查未逐一确认 Heatmap/Sankey 等
是否 extends AstChart；不挂者各自一处 CANVAS 声明，语义不变）。

## 5. 测试钉法（混合式，双向钉死）

1. `AccessibilityContractTest.expectedRoles` 从 23 条扩到约 55–65 条，收编强语义族
   （LABEL/SEPARATOR/ICON/PROGRESS_BAR/TABLE/PAGE_TAB_LIST/LIST/ALERT/OPTION_PANE/
   TOOL_TIP/CANVAS/TEXT/COLOR_CHOOSER/STATUS_BAR）。
2. `catalogComponentsAllReportNonNullRole` 加**非 PANEL 白名单**断言：白名单（约 30–35 条：
   ui 布局容器族、composite 22 页面、Skeleton/Collapse/Transfer/Steps/Wizard/Breadcrumb/
   PageHeader/Result/Empty/Popover/AvatarGroup/Watermark + 3a 既定 PANEL 的 Calendar/Carousel/
   Cascader 容器/Select/Pagination 宿主）之外的目录条目 role **不得等于 PANEL**——漏声明
   钩子自动回落 PANEL 立即红，遗漏与漂移双向钉死，且不受工厂 SKIP 条目影响。
3. 内层行类不动（3a 已钉 9 个）；A/B/C 类 17 处迁移件的名称行为由既有/新增断言覆盖
   （AstBreadcrumb 等 A 类件的名称派生断言随迁移平移或新增 JUnit 断言）。

## 6. 文档

- 规范 §3.8：删「存量 17 处……过渡豁免」句（3b 落地后全库 0 自覆写）。
- 决策日志新条目（3b 裁定 + 清退 + 顺带修复的 4 处刷新缺陷）。
- CHANGELOG 一条 feat(ui,composite)。
- NVDA 清单增补「E. 展示件」章节（LABEL/PROGRESS_BAR/TABLE/CANVAS 到达播报抽查）。

## 7. 验收

- 两套契约测试 + 新增断言 GREEN；快检 + 全量四阶段门禁 ALL PASSED；
  三 JDK（8u311/8u514/26）复验；EOL 全 CRLF；两路只读审查修齐后合入 main（不推送）。
