# AstPopconfirm 气泡确认框 设计文档（W1-1）

日期：2026-10-26 · 批次：W1 快赢件（路线图 F3）· 状态：已实现
规范依据：[component-design-guidelines.md](../component-design-guidelines.md)（对比度 AA / Token 纪律 / 阴影 / 动画与文案四节）

## 1. 背景与目标

Element/AntD 标配的气泡确认框——点击触发件弹出带【取消】【确定】两钮的小卡片，
确认后才执行危险操作（表格行删除、废弃单据等）。比 Dialog 轻（非模态、不打断上下文），
比"点了就删"安全。当前库内无此件（用户需自行拼 Popover + 双按钮）。

## 2. API 设计

```java
AstPopconfirm pc = new AstPopconfirm(deleteBtn, "确认删除该工单？"); // wrap 既有触发件
pc.setConfirmType(AstButton.Type.DANGER);   // 危险操作红色确认钮（默认 PRIMARY）
pc.setOnConfirm(() -> deleteRow());         // 仅点【确定】触发（EDT）
pc.setOnCancel(() -> logCancel());          // 可选；取消/Esc/外部关闭触发
pc.setDirection(AnimatedPopup.Direction.ABOVE); // 默认 ABOVE（Element 同款）
```

- 构造三入口：`wrap(JComponent, String)`（等价 `new AstPopconfirm(invoker, message)`）、
  `new AstPopconfirm(message, triggerText)`（自建 DEFAULT 触发钮）。
- setter：`setMessage` / `setConfirmType` / `setIconType`（null 恢复默认 QUESTION，隐藏图标）
  / `setConfirmText` / `setCancelText`（覆盖 i18n 默认文案）/ `setDirection`；null 入参全 IAE。
- 开合：`showPopconfirm` / `hidePopconfirm` / `toggle` / `isOpen`（EDT 约定）。

## 3. 视觉与对比度

- 卡片：`overlaySurface` 底 + `borderBase` 1px 边框 + `radiusBase*2` 圆角——与 AstPopover
  CardPanel 同款（light 下 = 白底零视觉差；dark 下 0x262727 与窗口底分层）。不自绘阴影
  （AnimatedPopup 自带 PopupShadow，符合「新组件禁止自绘阴影」）。
- 消息行：`AstIcon`（默认 QUESTION，primary 色，16px）+ 消息文字（`getFontBody()`，
  `textPrimary`）。图标与文字语义冗余（装饰性），WCAG 1.4.11 豁免；文字对比度断言
  `assertContrast(textPrimary, overlaySurface)` 双主题必过。
- 按钮行：右对齐【取消】（DEFAULT）【确定】（默认 PRIMARY，可 DANGER），SMALL 档
  （`SizeTier.SMALL`→28px，Element popconfirm 按钮同款小号）。按钮各状态对比度由
  AstButton 自身 selfCheck 覆盖（既定分工），本件不重复断言。
- 间距：`EmptyBorder(spaceSm, spaceMd, spaceSm, spaceMd)` + 行距 `spaceSm`——全 token，无字面量。
- 无标题栏（Element Popconfirm 形态即"图标+文案"，与 Popover 的 36px 标题栏卡片区分）。

## 4. 交互语义

| 路径 | 行为 |
|---|---|
| 点触发件 | toggle（再点关闭不触发任何回调） |
| 点【确定】 | onConfirm 回调 → 关闭 |
| 点【取消】 | onCancel 回调 → 关闭 |
| Esc / 弹层外点击 | 关闭，**不触发 onConfirm**（AnimatedPopup 内置外部点击关闭 + 全局 Esc 栈） |
| 确认回调内抛异常 | 向上传播（ActionListener 语义，与库内其他回调一致） |

仅 CLICK 触发（hover 触发的确认气泡误触风险高，V1 不做——见 §7 决策）。

## 5. 动画

开合动画与阴影完全由 `AnimatedPopup` 内置（fade + 位移），本件零自建 Timer / Animator，
天然满足「周期任务自熄」纪律。

## 6. 自检方案（selfCheck 断言清单）

1. IAE 家族：null invoker / null message / setMessage(null) / setConfirmType(null) /
   setDirection(null) / wrap(null, …)。
2. 默认语义：确认钮 PRIMARY、方向 ABOVE、按钮文案 = i18n 键值（popconfirm.confirm/cancel）。
3. EDT 实窗：showPopconfirm → isOpen、弹层挂 layeredPane、卡片按首选尺寸完整布局
   （+2×shadowPad 口径，Popover 同款断言）；确认钮 doClick() → onConfirm 计数 1、onCancel 0、
   已关闭；重开 → 取消钮 doClick() → onCancel 1、onConfirm 仍 1、关闭；
   重开 → 外部点击（postEvent 真实 MouseEvent 于弹层外坐标）→ 两回调计数不变、关闭。
4. 离屏绘制：卡片双主题角点采样 = overlaySurface（不透明）；textPrimary vs overlaySurface
   双主题 assertContrast；finally 恢复主题。
5. 触发件真实点击：向 invoker dispatch MOUSE_PRESSED/RELEASED → toggle 打开。
6. 反向验证：临时破坏（确认路径不关弹层 / 外部点击触发确认）必须真实 AssertionError。

## 7. 边界与决策记录

- **基于 AnimatedPopup 直建而非组合 AstPopover**：Popover 卡片结构固定为"36px 标题栏+分隔线+body"，
  Popconfirm 需紧凑"图标+文案+按钮行"；机制（懒注册/触发器接管/toggle/外部关闭）复刻 Popover 范式。
- **确认钮默认 PRIMARY 而非 DANGER**：对齐 Element（默认 primary，删除场景业务侧改 DANGER）；
  demo 同时展示两种。
- **图标装饰性豁免**：primary 色问号图标与文字语义冗余，不做非文本 3:1 断言（口径同 MessageBox 图标）。
- **V1 不做**：hover 触发、标题栏形态、富内容插槽（用 AstPopover）、确认按钮 loading 态
  （AstButton 自带 loading，业务可在 onConfirm 内自管）。
- **a11y 口径**：瞬时反馈类豁免覆写 getAccessibleContext（消息为 Swing JLabel 自带语义、
  按钮自带语义名），参照 accessibility-audit.md 瞬时反馈豁免类目。
- **i18n**：popconfirm.default-trigger / popconfirm.confirm / popconfirm.cancel 三键四源同步。
