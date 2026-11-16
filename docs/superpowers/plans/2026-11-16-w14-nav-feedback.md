# 长尾 Wave14 导航与弹窗反馈收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 导航与弹窗反馈域收尾 ~51 API/20 组件（特大波波内 7 任务），含三处行为声明（Avatar 解封/Tabs beforeLeave/Alert × 通知）。

**Architecture:** 轻中件按既有通道补口/解封；veto 统一形态（Dialog/Drawer 同名 setBeforeCloseHandler 仅用户路径）；虚拟锚 SPI（Popover/Popconfirm 同款签名）；关闭反馈族修 × 硬编码通路。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+dispatchEvent 直派交互钉）。

**Spec:** `docs/superpowers/specs/2026-11-16-w14-nav-feedback-design.md`

## Global Constraints

- 纯新增为主；**三处 CHANGELOG 行为声明（T7 落）：Avatar 解封（不可变契约破）/Tabs beforeLeave（切换拦截）/Alert × 通知（硬编码→通知）**
- 语义 javadoc 写死清单：Tour blocking 默认 false 洞内透传/Wizard 跳步不过 validator/Tabs ×不拦/Pagination 重置回 1 派发/Tooltip manual 与悬停互斥/Tree filter 命中路径自动展开/Box Group 达限（如涉）
- 交互钉一律 **dispatchEvent 直派**（MouseEvent 离屏可直派；KeyEvent 真窗焦点授予前置——W11 R4 口径；勿用 java.awt.Robot——游戏反作弊吞合成输入）
- **变异日志落盘**（AssertionError 原文+md5 与 green 互异）；RED=编译红；探针不入库
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED；**GATE_EXIT 落盘**）；成片鼠标/键盘钉失败先 tasklist 查 UAGame.exe（在跑即环境致因按挂账口径报告）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- i18n 新键四源同步；offline 扫描 Python 字节口径（非捕获组正则）
- 分支 `feat/w14-nav-feedback`；提交信息中文随库内先例；不改 progress.md

---

### Task 1: Avatar 族（解封+Fit+Group tooltip）

**Files:**
- Modify: `src/org/swelement/ui/AstAvatar.java`（text/icon :82/:84 去 final+setText/setIcon+Fit 枚举从零建 CONTAIN/COVER+setFit——paint 核实无 final 缓存依赖后落位）
- Modify: `src/org/swelement/ui/AstAvatarGroup.java`（setNameTooltipEnabled(boolean)——hover 成员全名提示复用 AstTooltip 机制，默认 false 零变化）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstAvatar.setText(String)/setIcon(ImageIcon)/setFit(Fit)`+`Fit` 枚举（CONTAIN 默认/COVER）；`AstAvatarGroup.setNameTooltipEnabled(boolean)`。

- [ ] **Step 1: RED**——钉：setIcon(新图) 后 paint 路径用新图（像素/引用断言）+setText 后渲染文本变化；setFit(COVER) 后圆形裁剪路径生效（像素断言）；默认 CONTAIN 零变化（既有像素回归钉）；Group tooltip 钉（setEnabled(true)→hover 成员→提示出现；false→不出现）。
- [ ] **Step 2: 实现**——paint 核实（census：渲染 paint 按 final 假设，解除后字段现读）；Fit 绘制两模式；Group tooltip 读 drawAvatar :175 命中检测现状落位。
- [ ] **Step 3: 转绿+变异落盘**（Avatar 删 setText 重绘→文本钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T1——Avatar 解封（不可变契约破——setText/setIcon）+Fit 枚举（CONTAIN 默认/COVER 裁剪）+AvatarGroup 成员全名提示"`

### Task 2: Steps/Wizard 导航事件族

**Files:**
- Modify: `src/org/swelement/ui/AstSteps.java`（addChangeListener——setCurrent :242+←/→ :151-157 两路汇入；setStepDescription(int,String) 描述槽位 UI 扩展）
- Modify: `src/org/swelement/ui/AstWizard.java`（addStepChangeListener 挂 showStep :237 单点；setCurrentStep(int) 不过 validator；reset() 回步 0+清完成态）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstSteps.addChangeListener(Runnable 或 Consumer<Integer>——按 setCurrent 载荷落定，报告注明)`/`setStepDescription(int,String)`；`AstWizard.addStepChangeListener(BiConsumer<Integer,Integer>)`（old,new）/`setCurrentStep(int)`/`reset()`。

- [ ] **Step 1: RED**——Steps 事件钉（setCurrent→回调；←/→ dispatchEvent→回调；**←/→ 触发路径也发**）；描述钉（setStepDescription(1,"说明")→渲染含文本）；Wizard 钉（next→回调 (0,1)；setCurrentStep(2) **不过 validator**（validator 拒绝态跳步仍成功——javadoc 口径钉）；reset→回步 0+完成态清）。
- [ ] **Step 2: 实现**（census 锚点：Steps 事件源新建/描述槽位 UI 扩展；Wizard showStep :237 单点挂载/reset 无校验旁路语义）。
- [ ] **Step 3: 转绿+变异落盘**（Wizard 删单点挂载→旁路 next 钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T2——Steps 切步事件+步骤描述槽位/Wizard 切步通知+跳步（不过 validator javadoc 写死）+reset"`

### Task 3: Table 门面族 + Pagination + Transfer + Tree

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`（三委托 getModel——javadoc 写死 setRowExpanded 详情/expandAll·collapseAll 树形语义；insertRow(int,Object...)——**先校验后收口编辑会话**（W1-4 先例）+raw 键平移（remap 参考 model :452/:607）+排序筛选落位同 addRow）
- Modify: `src/org/swelement/ui/AstPagination.java`（addPageSizeChangeListener——setPageSize :208 补 fire；**重置回 1 后派发** javadoc 写死）
- Modify: `src/org/swelement/ui/AstTransfer.java`（moveToRight/moveToLeft 解封走 fireChange 通路；setCheckedKeys(Collection) 勾选态——≠setSelectedKeys 内容预设）
- Modify: `src/org/swelement/ui/AstTree.java`（filter(String)/setFilter(Predicate)——rebuildFlatRows 挂谓词；命中路径自动展开 javadoc 写死）
- Test: 四文件 selfCheck

**Interfaces:**
- Produces: `AstTable.setRowExpanded(int,boolean)/expandAll()/collapseAll()/insertRow(int,Object...)`；`AstPagination.addPageSizeChangeListener`；`AstTransfer.moveToRight()/moveToLeft()/setCheckedKeys(Collection)`；`AstTree.filter(String)/setFilter(Predicate)`。

- [ ] **Step 1: RED**——Table 展开钉（树形节点 setRowExpanded/expandAll→视图行数变化——C7 详情/树形两套语义 javadoc 各归各）；insertRow 钉（中间插行后该行数据正确+raw 键控状态（编辑/脏行/展开）随行平移（W1 铁律）+**编辑中 insertRow→收口**（W1-4 铁律））；Pagination 钉（setPageSize→回调收 page==1）；Transfer 钉（moveToRight 后右面板含勾选项+fireChange 通路回调；setCheckedKeys→左面板勾选态）；Tree filter 钉（filter("关键字")→仅命中节点可见+命中路径自动展开；setFilter(null) 清除）。
- [ ] **Step 2: 实现**（census 锚点：门面 getModel :428 委托；insertRow raw 平移参考 model :452/:607+排序筛选同 addRow；Pagination setPageSize :208 补 fire；Transfer moveRight/moveLeft :542/:551 解封+leftChecked/rightChecked :230；Tree rebuildFlatRows 挂谓词）。
- [ ] **Step 3: 转绿+变异落盘**（insertRow 删 raw 平移→状态随行钉红；Tree 删命中展开→自动展开钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T3——Table 展开门面三委托+insertRow 定位插行（先校验后收口+raw 平移）/Pagination size-change 事件/Transfer move 解封+勾选态回显/Tree 搜索过滤"`

### Task 4: Menu/Tabs/Anchor

**Files:**
- Modify: `src/org/swelement/ui/AstMenu.java`（removeMenuItem(int)/clearMenuItems()/setItemEnabled(int,boolean)——items 私有列表+rebuild 布局补；越界 IOOBE）
- Modify: `src/org/swelement/ui/AstTabs.java`（setTabTitle(int,String) 改题重排 indicator；setBeforeLeaveListener——拦截点击页签/键盘/编程 setSelectedIndex 三入口、**× 关闭不拦**）
- Modify: `src/org/swelement/ui/AstAnchor.java`（scrollTo(int)/scrollToAnchor(JComponent)——经绑定 JScrollPane viewport）
- Test: 三文件 selfCheck

**Interfaces:**
- Produces: `AstMenu.removeItemMenuItem...`（按 brief 命名）；`AstTabs.setTabTitle(int,String)/setBeforeLeaveListener`；`AstAnchor.scrollTo(int)/scrollToAnchor(JComponent)`。

- [ ] **Step 1: RED**——Menu 钉（removeItem 后菜单项减+clear 后空+setItemEnabled(false) 项不可触发）；Tabs 钉（setTabTitle 后标题与 indicator 重排；beforeLeave 返回 false→三入口切换均被阻；× 关闭不受拦——独立 tab-remove 通路）；Anchor 钉（scrollToAnchor(底部组件)→viewport 位置变化）。
- [ ] **Step 2: 实现**（census 锚点：Menu items 私有 :339 区/rebuild 布局；Tabs titles List 私有+setSelectedIndex :552 主路径+×关闭独立 :222 区；Anchor bind :122 存 JScrollPane 引用）。
- [ ] **Step 3: 转绿+变异落盘**（Tabs 删键盘入口拦截→三入口一致钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T4——Menu 动态增删+项级禁用/Tabs 标题 setter+beforeLeave 三入口拦截（×不拦）/Anchor 编程滚动"`

### Task 5: Dialog/Drawer veto + 关闭反馈族

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`（setBeforeCloseHandler(BooleanSupplier)——挂 DialogCardPanel.triggerCancel（Esc GlassPane 通道汇入点）+遮罩 :204-214；程序 close 不拦）
- Modify: `src/org/swelement/ui/AstDrawer.java`（同款——挂 DrawerPanel.close(boolean userInitiated) :487 现成落点）
- Modify: `src/org/swelement/ui/AstMessageBox.java`（static prompt(...)——复用 confirm 卡片形态 :251 makeCard+输入框）
- Modify: `src/org/swelement/ui/AstMessage.java`（close(Window,String key)/closeAll()——key 复用 show :114 入参；hide 动画 doHide :201）
- Modify: `src/org/swelement/ui/AstNotification.java`（dismiss(Window,String key) 单条关闭——Entry/Pending 加 key 维度）
- Modify: `src/org/swelement/ui/AstAlert.java`（addCloseListener A5 多播——**修 × 硬编码 close(()->{}) 覆盖清回调**（:198——独立通知通路）；行为变化随 T7 CHANGELOG）
- Test: 六文件 selfCheck

**Interfaces:**
- Produces: `AstDialog.setBeforeCloseHandler(BooleanSupplier)`/`AstDrawer.setBeforeCloseHandler(BooleanSupplier)`（同名同契约统一形态）；`AstMessageBox.prompt(...)`（签名随 confirm 形态+回调带输入值，报告注明）；`AstMessage.close(Window,String)/closeAll()`；`AstNotification.dismiss(Window,String)`；`AstAlert.addCloseListener(Runnable 或 A5 口——按库内惯例定，报告注明)`。

- [ ] **Step 1: RED**——veto 钉（Dialog/Drawer 各：handler 返回 false→×/Esc/遮罩三路均不关闭；程序 close 不受拦——javadoc 写死）；prompt 钉（prompt 显示→输入→回调带值）；Message 钉（show 带 key→close(owner,key) 关单条+closeAll 全关+hide 动画走 doHide）；Notification 钉（dismiss(owner,key) 关单条）；Alert 钉（× 点击→closeListener 收到通知——独立通路，**且不清既有 onClosed 回调**（陷阱⑧修复实证））。
- [ ] **Step 2: 实现**（census 锚点见 brief；Drawer userInitiated 形参现成；MessageBox 复用 makeCard :251；Message key 入参 :114 复用；Alert × :198 独立通路改造）。
- [ ] **Step 3: 转绿+变异落盘**（Alert 删独立通路→×通知钉红且 onRemoved 类回归钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T5——Dialog/Drawer beforeClose veto 统一形态（仅用户路径）/MessageBox prompt/Message close·closeAll/Notification 单条关闭/Alert addCloseListener（修 × 覆盖清回调——行为变化 T7 声明）"`

### Task 6: Tooltip/Popover/Popconfirm/Tour/Loading/ProgressOverlay

**Files:**
- Modify: `src/org/swelement/ui/AstTooltip.java`（static show(target,text)/hide()/isShowing() manual 模式——sharedPopup :83 单例复用；**manual 与悬停互斥** javadoc 写死；五参 attachDynamic :321 提 public）
- Modify: `src/org/swelement/ui/AstPopover.java`（addOpenChangeListener/setOnShow/setOnHide——hover 路径 :186 集中 fire；showPopover(JComponent anchor,Rectangle area) 虚拟锚）
- Modify: `src/org/swelement/ui/AstPopconfirm.java`（showPopconfirm(JComponent anchor,Rectangle area)——与 Popover 统一 SPI）
- Modify: `src/org/swelement/ui/AstTour.java`（goTo(int)/start(root,startIdx)/setOnStepChange/setShowClose/setMaskBlocking（默认 false 洞内透传零破坏）/setTargetAreaClickable——洞内可点击与 blocking 互补语义）
- Modify: `src/org/swelement/ui/AstLoading.java`（static service(Component,String) 返回实例——生命周期归调用方 hideLoading）
- Modify: `src/org/swelement/ui/AstProgressOverlay.java`（install(target,text) 重载+Handle.setText——Overlay 加 text 字段渲染；既有 install(target) 幂等不变；static run(target,text,Runnable) 自动卸载）
- Test: 六文件 selfCheck

**Interfaces:**
- Produces: `AstTooltip.show/hide/isShowing/attachDynamic(五参 public)`；`AstPopover.addOpenChangeListener/setOnShow/setOnHide/showPopover(anchor,area)`；`AstPopconfirm.showPopconfirm(anchor,area)`；`AstTour.goTo/start(root,startIdx)/setOnStepChange/setShowClose/setMaskBlocking/setTargetAreaClickable`；`AstLoading.service`；`AstProgressOverlay.install(target,text)/Handle.setText/run(...)`。

- [ ] **Step 1: RED**——Tooltip manual 钉（show→提示出现+isShowing true；hide→隐藏；悬停驱动互斥）；Popover 虚拟锚钉（showPopover(锚,区)→弹层锚定该区+open 事件三口）；Popconfirm 同构；Tour 钉（goTo(i)→refreshStep；setMaskBlocking(true)→洞内点击不透传；start(root,startIdx) 起始步）；Loading 钉（service→全屏遮罩+文案）；ProgressOverlay 钉（install(target,text)→文案渲染+Handle.setText 更新；run→执行后自动卸载）。
- [ ] **Step 2: 实现**（census 锚点见 brief 逐件：sharedPopup 单例 :83、dismissListener :123、showPopover :259/:329 注释自认、start :144、Overlay :159 无 text 字段）。
- [ ] **Step 3: 转绿+变异落盘**（Tooltip 删互斥守卫→互斥钉红；Tour 删 blocking 分支→拦截钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W14-T6——Tooltip manual 模式+五参 attachDynamic 公开/Popover·Popconfirm 虚拟锚+open 事件/Tour 六件（blocking 默认透传）/Loading service/ProgressOverlay 文案槽+run 自动卸载"`

### Task 7: 交付面收口

**Files:**
- Modify: demo 20 组件并入既有页一景（强持有+i18n 四源）；`docs/components/` ≈20 篇方法节（实际篇名 `ls docs/components/`；示例真编译+注释值实跑核对）；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T6 全部 Produces。

- [ ] **Step 1: demo 实景**（各件一景）。
- [ ] **Step 2: docs 方法节**+offline 同步+Python 扫描（幽灵=0+新名全入）+CHANGELOG [未发布] 条目置段首（**三处行为声明：Avatar 解封/Tabs beforeLeave/Alert × 通知**）。
- [ ] **Step 3: 门禁+Commit**：`git commit -m "docs(ui,demo): W14-T7——导航弹窗反馈收尾交付面（demo 实景/docs 方法节三处行为声明/offline 扫描/CHANGELOG）"`
