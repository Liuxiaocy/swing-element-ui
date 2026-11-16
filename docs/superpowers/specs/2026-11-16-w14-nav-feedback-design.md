# 长尾 Wave 14：导航与弹窗反馈收尾 设计

- **日期**：2026-11-16
- **状态**：已批准（两节设计均经用户确认；范围裁定=一波全量 51 API/7 任务；三处设计裁决随本 spec 落定）
- **来源**：长尾六波分解（2026-11-14 批准）+W14 核实普查（2026-11-16，~51 API/22 候选全缺失零已在/成本梯度分层）
- **分支**：`feat/w14-nav-feedback`（自 main@7c5239f）
- **性质**：新增导航与弹窗反馈域 API 族——特大波（参照 W17 先例波内 7 任务）

## 1. 范围与三处设计裁定

范围=一波全量 51 API/20 组件。三处裁决：

| 坑 | 裁定 |
|---|---|
| Tour setMaskBlocking vs 洞内透传 | `setMaskBlocking(false)`=洞内透传（默认，零破坏——批四十二 V2 既定）；`true`=遮罩全拦截洞仅高亮 |
| Wizard setCurrentStep 过 validator？ | 不过（跳步=汇总页返回修改语义，与 next 校验区分，javadoc 写死）；`reset()`=回步 0+清完成态 |
| Tabs beforeLeave 多入口 | 拦截切换三入口（点击页签/键盘/编程 setSelectedIndex）；**× 关闭不拦**（关闭语义独立走 tab-remove） |

## 2. 轻中件（~24 API/13 组件）

| 组件 | API | 要点 |
|---|---|---|
| AstTable | `setRowExpanded(int,boolean)/expandAll()/collapseAll()`（门面委托 getModel——javadoc 写死详情/树形语义）·`insertRow(int,Object...)` | insertRow=**先校验后收口编辑会话**（W1-4 先例）+raw 键平移（remap 参考 model :452/:607）+排序筛选落位同 addRow |
| AstPagination | `addPageSizeChangeListener` | size 变更**重置回 1 后派发**（javadoc 写死） |
| AstTransfer | `moveToRight()/moveToLeft()/setCheckedKeys(Collection)` | move 私有解封走 fireChange 通路；setCheckedKeys=勾选态（≠setSelectedKeys 内容预设——普查陷阱已标） |
| AstTree | `filter(String)/setFilter(Predicate)` | rebuildFlatRows 挂谓词；**命中路径自动展开**（javadoc 写死） |
| AstMenu | `removeMenuItem(int)/clearMenuItems()/setItemEnabled(int,boolean)` | items 私有列表+rebuild 布局补 |
| AstTabs | `setTabTitle(int,String)`·`setBeforeLeaveListener` | 改题重排 indicator；拦截三入口、×不拦 |
| AstAnchor | `scrollTo(int)/scrollToAnchor(JComponent)` | 经绑定 JScrollPane viewport |
| AstSteps | `addChangeListener`·`setStepDescription(int,String)` | setCurrent+←/→ 两路汇入；描述槽位 UI 扩展 |
| AstWizard | `addStepChangeListener(BiConsumer)`·`setCurrentStep(int)`/`reset()` | 挂 showStep :237 单点全覆盖；跳步不过 validator |
| AstRadio 外 | — | — |

钉：逐件行为钉+边界；交互钉 dispatchEvent 直派口径。

## 3. 重件（~15 API/7 组件）

| 件 | 设计 |
|---|---|
| AstAvatar 解封+Fit | text/icon 去 final+`setText/setIcon`+repaint（paint 核实无 final 缓存依赖）；`Fit` 枚举从零建（CONTAIN 默认零变化/COVER 裁剪填满）·`setFit` |
| AstAvatarGroup | `setNameTooltipEnabled(boolean)`（默认 false 零变化）——hover 成员全名提示复用 AstTooltip 机制 |
| before-close veto 统一 | Dialog/Drawer 同名 `setBeforeCloseHandler(BooleanSupplier)`——仅用户路径（×/Esc/遮罩）触发 false 阻止；程序 close 不拦；Drawer 挂 close(userInitiated) 落点、Dialog 挂 triggerCancel（Esc 汇入点）；javadoc 写死统一契约 |
| AstMessageBox | `static prompt(...)`——复用 confirm 卡片形态+输入框 |
| AstMessage | `close(Window,String key)/closeAll()`——key 复用 show :114 入参；hide 动画 doHide :201 |
| AstNotification | 单条编程关闭（dismiss(Window,key)——Entry/Pending 加 key 维度） |
| AstAlert | `addCloseListener`——× 路径独立通知通路（**修 × 硬编码 close(()->{}) 覆盖清回调问题**——普查陷阱⑧确认） |
| AstTour 六件 | `goTo(int)`（挂 refreshStep :166）·`start(root,startIdx)` 重载·`setOnStepChange`·`setShowClose`·`setMaskBlocking`（默认 false 零破坏）·`setTargetAreaClickable` |
| AstLoading | `static service(Component,String)`——返回实例（生命周期归调用方 hideLoading） |
| AstProgressOverlay | `install(target,text)` 重载+`Handle.setText`（Overlay 加 text 字段渲染；既有 install(target) 幂等不变）·`static run(target,text,Runnable)` 自动卸载 |

## 4. 悬浮反馈族（~13 API/4 组件）

| 组件 | API | 要点 |
|---|---|---|
| AstTooltip | `static show(target,text)/hide()/isShowing()` manual 模式·五参 `attachDynamic` 提公开 | sharedPopup 单例复用；manual 与悬停互斥 javadoc 写死 |
| AstPopover | `addOpenChangeListener/setOnShow/setOnHide`·`showPopover(JComponent anchor,Rectangle area)` | hover 路径 :186 集中 fire；虚拟锚=逻辑锚+命中区 |
| AstPopconfirm | `showPopconfirm(JComponent anchor,Rectangle area)` | 与 Popover 统一虚拟锚 SPI |
| — | — | — |

## 5. 交付面

demo 各件并入既有页一景（强持有+i18n 四源）；docs 导航/弹窗/反馈域 ≈20 篇方法节（实际篇名为准；示例真编译+注释值实跑核对）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目（**三处行为声明：Avatar 解封/Tabs beforeLeave 拦截/Alert × 通知**）。

## 6. 任务分组（7 个）

T1＝Avatar 族（解封+Fit+Group tooltip，4）；T2＝Steps/Wizard 事件族（7）；T3＝Table 门面族+Pagination+Transfer+Tree（9）；T4＝Menu/Tabs/Anchor（7）；T5＝Dialog/Drawer veto+MessageBox+Message/Notification/Alert（9）；T6＝Tooltip/Popover/Popconfirm/Tour/Loading/ProgressOverlay（15）；T7＝交付面。

## 7. 不做

Notification 按 key 关闭（取单条 dismiss(Window,key) 形态后 key 索引面已覆盖，不再另做 Message.key 维度扩展）；Transfer 增删单项（YAGNI）；Avatar Fit 的其余枚举值（CONTAIN/COVER 两态足）；Wizard setCurrentStep 校验旁路开关。

## 8. 兼容性

纯新增为主；**三处 CHANGELOG 行为声明：Avatar 解封（不可变契约破）/Tabs beforeLeave（切换拦截）/Alert × 通知（硬编码→通知）**；Tooltip manual 与悬停互斥、Tour blocking 默认 false、Pagination 重置回 1 派发等 javadoc 写死；Popover/Popconfirm 虚拟锚 SPI 两件同款。
