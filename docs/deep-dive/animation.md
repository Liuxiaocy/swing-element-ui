# 动画引擎：单时钟、通道化与空闲纪律

> 本文剖析动画三件套：`AnimationClock`（单例脉冲源，215 行）、
> `Animator`（单通道动画状态机，489 行）、`AnimationManager`（组件级
> 通道注册表，751 行）。设计目标一句话：**全库任意多动画，一个 Timer**。

## 1. 架构：单时钟 + 通道表

```
AnimationClock（单例）
  ├─ active: LinkedHashSet<Animator>   // 活跃动画注册
  └─ PulseSource: 10ms Swing Timer     // 第一个活跃动画启动，全空即停
        ↓ tick()
每个 Animator：cycleMs + Easing + Listener + (from,to) / goLoop(cycleMs)
每个组件一个 AnimationManager：name → Animator（hover/focus/slide/…）
```

**为什么 10ms 单 Timer 而非每动画一个 Timer**：N 个动画 N 个 Timer 时，
AWT TimerQueue 每帧调度 N 次且相互相位漂移；单时钟把 tick 收敛为一次，
各 Animator 从 `System.nanoTime` 推导自己的相位——**帧值不依赖帧增量**，
这是 §2 合并语义正确性的前提。

## 2. 丢帧合并：coalesce=true 的含义反转

`Timer.setCoalesce(true)` 让 EDT 拥堵时积压的多次到期**合并为一次投递**。
合并后单次 tick 必须直达最新相位——由 nanoTime 推导天然满足。若
coalesce=false，低配机帧间隔 30-60ms 时会排队 3-6 条回调逐条重算**同一
相位**（时间已流逝），纯浪费的 EDT 占用。旧注释「丢帧宁可后移」在帧值
改为绝对时间推导后失去依据，语义反转有据可查（perf-idle ③）。

## 3. 空闲纪律：无动画零开销

- 时钟停表条件：`active` 集空（最后一个动画结束/停止）
- **通道惰性注册**：`ensureChannel` 只在首次驱动某通道时建 Animator
  （perf2-lazy——纯展示组件零动画常驻；AstCheckbox 构造基座 3 通道，
  首次 setSelected 才补 SELECTED=4，selfCheck 逐字钉住）
- **循环动画是空闲 CPU 的真实漏点**（AstLoading spin / 呼吸类 goLoop
  永不自停）：宿主出层（removeNotify）即停表、重挂（addNotify）恢复——
  「pause on detach, resume on attach」语义在基类统一实现
- dispose 终局：停全部通道 + 出层（B1/B3/B4 各组件审查沉淀的
  `!isDisposed()` 门模式防「死而复生」）

## 4. 全局开关的分层语义

`Animator.setAnimationsEnabled(false)`（或系统属性
`swelement.animation=false`）：

- 过渡类（go）：跳到终点值（语义完成，视觉瞬时）
- 循环类（goLoop）：**已知问题**——tick 门控仅覆盖循环模式
  （`isLoopMode`），运行中的过渡不受全局开关即时打断（框架级共性，
  AstLoading 同款；视觉正确因为各组件在 paint 侧有 caretVisibleNow 类
  短路）。已记入债务池，收口点应在 AnimationClock.tick 统一检查。

## 5. Easing 家族

```
linear          匀速（自旋等循环）
easeOut         三次方缓出（淡入起步快收尾平滑）
easeInOut       对称缓入缓出（hover/focus 等状态过渡）
```

通道注册时绑定 Easing（`register(name, cycleMs, Easing::easeOut)`），
`go(from, to)` 驱动时按相位应用曲线。曲线选择纪律：状态过渡统一
easeInOut（对称）、出现类统一 easeOut（快进缓出）——不逐组件自定义，
保证全库动效语言一致（`find-animation-opportunities` 技能的审查基准）。

## 6. 通道语义：名字即契约

AnimationManager 的通道名是组件与其 selfCheck 之间的契约：
AstCheckbox 的 `fill`/`check`、AstSwitch 的 `slide`、AstTabs 的 `indH`、
AnimatedPopup 的 `A_HOVER`/`A_LEGEND`……selfCheck 直接断言通道注册数
（perf2-lazy 钉）与进度值（动画终态钉）。**测试动画的正确姿势是断言
通道状态而非像素**——像素受主题/抗锯齿影响，通道进度是确定性的。

## 7. 主题联动

动画时长全部走 token（`getAnimFast/Base/Slow` = 150/200/300ms）——
`theme()` 变化后新动画按新时长驱动，运行中动画不中断（时长在
register 时绑定）。GlassPane 的 hideTimer 与 alphaAnim 同源同档：
曾出现硬编码 220ms 在主题改档后比淡出更晚收尾、过早藏起未完成淡出
的错位（批 C 修复，同为「时长必须同源」的案例）。

## 8. 不变式清单

| 不变式 | 锚 |
|---|---|
| 全库单 Timer；无活跃动画时钟停表 | AnimationClock.add/remove + active 空判 |
| 帧值由 nanoTime 推导（合并不丢相位） | Animator.tick 首行 |
| 循环动画出层即停、重挂恢复 | 基类 removeNotify/addNotify |
| dispose 后通道不复活（!isDisposed 门） | B1~B4 审查沉淀模式 |
| 通道惰性注册；selfCheck 断言注册数 | perf2-lazy |

## 9. 小结

动画引擎把 Swing 动画的三大坑（Timer 风暴、相位漂移、资源泄漏）分别
收敛为：单时钟、绝对时间相位、生命周期钩子。它不提供补间语法糖——
`go(from, to)` + Easing 就是我们认为组件动画需要的全部表达力。
