# 模态栈：AstDialog、GlassPane 与帧内模态

> 本文剖析模态家族（AstDialog / AstDrawer / AstMessageBox 共用 GlassPane）
> 的实现：为什么用「帧内模态」而非 JDialog、模态卡的生命周期、焦点陷阱、
> 以及它对弹层体系（AnimatedPopup）的结构性影响（挂载面决策的成因端）。
> 姊妹篇：《弹层生命周期》§2。

## 1. 帧内模态：一个反直觉的选择

Swing 原生模态是 `JDialog.setModal(true)`——OS 级窗口模态。AstDialog
选择 glass pane 帧内模态：**模态卡片挂在宿主窗口的 glass pane 上**，
遮罩（α128 黑）+ 卡片同层绘制。

帧内模态买到的：

- **视觉完全可控**：遮罩透明度动画（淡入淡出走主题 animBase）、卡片
  圆角/阴影/入场动画（cardAnimator）、与宿主主题热切同帧生效——JDialog
  是独立窗口，这些全部要跨窗口同步
- **无任务栏项**：内嵌对话框语义（AntD Modal 的对齐目标），不会在
  任务栏闪现第二个窗口
- **单实例防吞卡**：CARD_KEY client property 记当前卡；二次 show 先
  `finalizeCancel()` 同步清算前卡（异步淡出的 onClosed 会在新卡激活后
  误关 GlassPane——必须同步路径）

付出的代价：模态的边界就是**宿主窗口边界**——这也是「dialog 内弹层
被遮挡」问题的结构性来源（详见《弹层生命周期》§2：glass pane 盖住
layered pane，弹层挂载面必须感知模态）。

## 2. GlassPane 的双重身份

同一个 GlassPane 类服务两种用途：

| 用途 | 挂载内容 | isHostForModal() |
|---|---|---|
| 模态（Dialog/Drawer/MessageBox） | 模态卡片（子组件） | true（可见且有卡） |
| 纯遮罩（AstLoading） | 无子组件 | false |

弹层体系据 `isHostForModal()` 决定挂载面；Loading 的遮罩语义（压住一切）
因此与模态语义（卡上交互要弹层）在同一类里并存而不冲突。

激活机制：`setActive(true)` → 淡入（alphaAnim，0→α128）→
`requestFocusInWindow()`（焦点被 gp 接管，为焦点陷阱铺垫）；
失活 → 淡出 → hideTimer（与淡出时长**同源同档**——曾硬编码 220ms 在
主题改档后错位，批 C 修复）→ 归还焦点给激活前属主（审核 F13）。

## 3. 模态卡生命周期

```
show(owner, title, body, cb)
  ├─ GlassPane.install(rpc)（幂等；client property 存单例）
  ├─ makeCard(...)（DialogCardPanel：圆角卡 + 标题 + body + 按钮组）
  ├─ 二次 show：前卡 finalizeCancel()（同步取消，不走异步淡出）
  ├─ gp.add(card)（卡在 gp 顶部 z；弹层挂 gp 时后加者更高）
  ├─ gp.setActive(true)（先 add 后激活——首帧 paint 看得到 children）
  ├─ 居中定位 + startFadeIn
  └─ ModalFocusTrap.install(card, owner, defaultFocusComponent)
```

关闭路径（OK/Cancel/Esc/遮罩点按）统一走：fade out → onClosed 回调 →
`gp.remove(card)` + `gp.setActive(false)` + CARD_KEY 清空。

## 4. 焦点陷阱（ModalFocusTrap）

帧内模态没有 OS 级焦点阻断——Tab 键可以走到模态外。焦点陷阱在卡片
子树内循环 Tab/Shift+Tab（KeyEventDispatcher 口径），初始焦点 = 确认
按钮；关闭时卸载。这是帧内模态必须自建的最重要机制——没有它，模态
只是视觉的而非行为的。

Esc 通道走 GlassPane 的 AWT 全局键监听（`setEscapeAction`）：
**窗口归属过滤**（按键窗口 ≠ gp 宿主窗口时忽略——A 窗 Esc 误关 B 窗
对话框的双窗齐关 bug）+ 激活期挂载/失活即摘（与 AnimatedPopup 的
Esc 监听同款生命周期）。弹层开着时先消费 Esc 的时序由两监听器的
注册顺序与弹层 own-window 过滤共同保证（模态期弹层丢输入的边界在
GlassPane javadoc 有明确记录）。

## 5. 遮罩点按关闭（II1）

默认关（AntD Modal 对齐：防误触丢表单）；开启时监听挂在 gp 上、
落点在卡片 bounds 外才触发。`GlassPane.processMouseEvent` 的 consume
不影响监听器通知（遮罩消费了事件但仍派发给MouseListener）——AstDrawer
maskCloser 同款。

## 6. 分步表单（V2-4）：FieldSpec.step 与全量校验的耦合

AstFormDialog 的向导模式把字段按 step 分组显隐（`setFieldVisible`），
但**校验始终全量**：末步提交 = `validateForm` 全量闸，首错落在非当前步
时自动跳回该步聚焦。这个设计依赖一个语义约定：`setFieldVisible` 是
纯视觉（隐藏字段仍参与校验）——批二曾错误裁定「隐藏即免校验」，被
分步向导回归（末步抓不住首步错误）当场否决，已修正并写入不变式。
**显隐语义与校验语义的耦合关系**是本家族最容易被想当然的点。

## 7. 异步提交与恢复（A3 重写）

确认通道（ConfirmHandler/Completion）接管提交：onConfirm 返回时未结算 → 处理中
（按钮 loading + 用户关闭锁定 + 重复确认忽略）；done.success()/fail(msg) 结算只生效
一次，卡片已关闭后到达的结算静默忽略。两把锁独立记录（开发者锁 / 处理中锁），处理结束
只解自己的锁。组合层（FormDialog/FormDrawer）经公开确认通道与 close 门面承载，反射已删
（CompositeBoundaryCheck 规则③守护）。无取消按钮 + 确认通道时 Esc 按取消（不再意外提交）。

## 8. 不变式清单

| 不变式 | 锚 |
|---|---|
| glass pane 结构上盖住 layered pane | 弹层挂载面决策（mountHost） |
| 隐藏字段仍参与全量校验 | AstFormDialog 分步回归钉 |
| 二次 show 同步清算前卡 | finalizeCancel（审核 F03） |
| 先 add 卡后 setActive | show 顺序注释 |
| hideTimer 与淡出时长同源 | 批 C 修复 |
| Esc 窗口归属过滤 | 2026-10-05 双窗齐关修复 |
| 焦点陷阱随卡卸载 | ModalFocusTrap.uninstall |
| 模态内弹层浮在卡上 | mountHost + ColorPicker 端到端断言 |
| Completion 结算只生效一次 | A3 selfCheck 钉 |
| 卡片已关闭后的过期结算静默忽略 | A3 selfCheck 钉 |
| 开发者锁与处理中锁独立（fail 只解处理中锁） | A3 selfCheck 钉 |
| 组合层零 setAccessible | CompositeBoundaryCheck 规则③ |

## 9. 小结

帧内模态把「对话框」从 OS 概念降维为「宿主窗口内的一个图层 + 焦点
陷阱 + 校验闸门」。代价是必须自建焦点/键盘/弹层协作机制（本文 §4-§6），
收益是视觉与主题的完全可控、以及与弹层体系在同一坐标系下的可组合性。
理解模态栈，是理解本库「组件协作发生在窗口内部」这一整体设计取向的
入口。
