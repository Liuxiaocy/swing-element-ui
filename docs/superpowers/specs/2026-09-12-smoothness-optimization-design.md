# 流畅度与动效优化设计（含四框架技术借鉴）

> 状态：设计阶段（未排期实施）
> 日期：2026-09-12
> 背景：回答"macOS UI 为什么流畅"，将其感知层要素与本框架现状对照，形成可落地的优化清单；
> 并研究了 FlatLaf、Radiance、WebLaF、Material-UI-Swing 四个现代 Swing 外观框架的核心实现，
> 提炼可直接借鉴的机制。本文档是后续 writing-plans 的输入。

---

## 1. macOS 流畅感的底层来源（目标模型）

| 机制 | 说明 | 在 Swing 中的对应 |
|---|---|---|
| 内容与变换分离 | Core Animation 每个视图有层快照（纹理），移动/缩放/淡入淡出只是 GPU 合成现成纹理，**不重绘内容** | 离屏缓存（BufferedImage/VolatileImage）+ 每帧只做 `drawImage` 合成 |
| 帧同步（vsync + frame pacing） | 帧间隔均匀比帧率绝对值更重要；60fps 稳定 > 100fps 抖动 | 统一动画时钟；避免每组件一个 Timer 各自抢拍、合并丢帧 |
| 可中断弹簧动画 | 动画打断时**从当前值+当前速度续接**到新目标，永不闪回/重播 | 可重定目标（retarget）的 Animator；贡献度状态模型 |
| 输入永远优先 | 事件处理与渲染解耦，主线程不被绘制阻塞 | EDT 纪律；绘制轻量化；脏区重绘 |
| Retina/亚像素 | 浮点几何 + 亚像素文字渲染，边缘无毛刺 | 浮点绘制 + `STROKE_PURE`（已有）+ 系统文字 AA hints（缺） |

**Swing 天花板（明确不追）**：GPU 合成器、实时背景模糊（vibrancy）、跨窗口合成器动画。
毛玻璃只能用"半透明底色 + 预烘焙模糊快照"在低频场景（Dialog/Drawer）近似，禁止逐帧高斯模糊。

---

## 2. 现状盘点（优化落点）

### 已有的好基础
- `AstAbstractComponent.createGraphics()`：统一 AA + `TEXT_ANTIALIAS_ON` + `STROKE_PURE`。
- `AnimationManager`：按命名动画（HOVER/FOCUS/ACTIVE/PRESS/…）存进度值，paint 时多进度同时采样
  （`AstButton.java:626` 的 `lerp(lerp(base, hover, hover), active, active)`）——
  这已经是 Radiance "贡献度 map" 的雏形，多状态交叉淡化天然成立。
- `AnimationManager.start/stop()` 从当前进度续接（`go(current, …)`），hover 进/出半路反向不闪跳。
- `AnimatedPopup`：轻量弹层挂在 `JLayeredPane.POPUP_LAYER`，开/关淡入淡出，宿主移动/滚动自动关闭，监听器无泄漏。
- `selfCheck()` 体系 + WCAG 对比度断言。

### 差距（P0 级，直接影响手感）
1. **`Animator`（`Animator.java`）**：
   - `System.currentTimeMillis()` 计时 —— Windows 上精度 ~15ms 一跳，本身就是 jank 来源；
   - 每个 Animator 一个 `javax.swing.Timer(16)` 且 `setCoalesce(true)` —— 大量组件同时动画时，
     几十个 Timer 在 EDT 上各自抢拍，合并丢帧导致帧间隔不均；
   - `go(from, to)` 硬重启：easing 从 t=0 重跑，中途中断重启时有**速度不连续**（手感上的"顿一下"）。
2. **`AnimatedPopup`（`AnimatedPopup.java:130-134`）**：淡入时每帧
   `content.setBorder(new EmptyBorder(8*(1-v), 0, 0, 0))` —— 每帧触发整棵子树
   invalidate + relayout + repaint，文字每帧重新布局会"抖"，这是 Core Animation 模型的反面。
3. **文字渲染**：未读取 `Toolkit.getDesktopProperty("awt.font.desktophints")`，
   只有灰度 AA，缺亚像素（LCD）渲染，字体不够"润"。
4. **无全局动效规范**：时长/曲线/可中断性/reduce-motion 无统一约定。

---

## 3. 四框架技术借鉴（研究结论）

### 3.1 FlatLaf（最值得整体研究的现代 L&F）

| 机制 | 实现方式 | 对本框架的借鉴 |
|---|---|---|
| 主题热切换 | 全量 `setLaf + updateUI`，用 **`FlatAnimatedLafChange` 快照交叉淡化掩盖**：切换前对每个可见窗口的 JLayeredPane `createVolatileImage()` 截屏盖上 → 换 UI → 再截新图 → 160ms 旧图淡出（16ms Timer + `paintImmediately + Toolkit.sync`） | **直接搬**。我们不重装 UI，但"切换前截快照 → 换 Theme → 全组件 repaint → 旧图 160ms 淡出"完全适用，比逐组件颜色插值便宜一个数量级 |
| `updateUILater()` | `updateUIPending` 标志 + synchronized 去重，EDT 上只执行一次 | 直接搬（ThemeManager 的批量刷新去重） |
| 动画器 | `com.formdev.flatlaf.util.Animator`：仍是 `javax.swing.Timer`（**10ms resolution，setInitialDelay(0)**），但用 `System.nanoTime()/1e6`；`TimingTarget` + `Interpolator` 接口；全局开关 `-Dflatlaf.animation=false` | API 形态可参考；**nanoTime 必须学**；全局禁用开关建议提供（无障碍/远程桌面） |
| 反直觉发现 | **FlatButtonUI 的 hover/按下没有过渡动画**（静态选色 + 单次重绘）。FlatLaf 的"现代感"主要靠配色 | hover 过渡不是必需品，是锦上添花；优先把帧节奏和配色做好 |
| Styling | `FlatStylingSupport`：`putClientProperty("FlatLaf.style", "arc: 999; borderColor: $accentColor")` + `@Styleable` 反射写字段 + `[style]Class` 全局规则 + `joinStyles` 优先级链（内联 > 类规则 > 全局）；`getStyleableInfos()` 自描述 schema | 模式可借鉴（样式 = 组件 client property + 监听热应用 + `$key` 引用主题变量）；反射层不要（我们是自绘，直接落字段/状态） |
| HiDPI | `UIScale`：能靠 JRE 系统缩放就不自己缩放；**`HiDPIUtils.paintAtScale1x`**（1px 线条按物理像素画，保证锐利）；非整数缩放下逐帧动画改整组件重绘避免残影 | 三个技巧都可用；现阶段重点是"动画期间不要用非整数缩放的脏区重绘"这条坑 |
| Popup | `FlatPopupFactory` 接管全局 `PopupFactory`：防闪白（构造时 `popupWindow.setBackground`）、popup 窗口复用 + 延迟一个事件循环隐藏、**第二层透明窗口画投影**（Windows 上不依赖原生 API 的唯一正解）、双屏不同缩放 dispose 重试 | 我们是 lightweight 弹层（layeredPane 内），影子直接用**预烘焙 9-patch 阴影图**更简单；但"延迟隐藏防闪烁"、"窗口复用"思想适用于未来任何 heavyweight 浮层 |

### 3.2 Radiance（动画与主题引擎最深，最值得抄的部分）

| 机制 | 实现方式 | 对本框架的借鉴 |
|---|---|---|
| 单一心跳（pulse） | `TimelineEngine` 进程级单例：一个调度线程（脉冲间隔 = 所有屏幕最高刷新率，PulseSource 可插拔）+ 一个回调线程（BlockingQueue）→ EDT。按真实流逝时间算位置，卡顿跳帧不变慢；无活跃动画时零开销 | **照抄思想**：本框架做"全局共享 AnimationClock"，一个 `javax.swing.Timer` 驱动所有活跃 Animator（我们不必开后台线程，EDT Timer 已够用；保留 PulseSource 可插拔抽象以便将来接更高精度源） |
| 可中断状态机 | `Timeline.play()` 已在播放时**从当前进度反向继续**；`cancelAtCycleBreak()` 循环动画跑到周期边界再停 | Animator 增加 `playTo(target)` 语义；循环类动画（进度条 indeterminate）提供"到边界再停" |
| **贡献度 map**（核心） | `StateTransitionTracker.ModelStateInfo` 维护 `Map<ComponentState, 0..1 贡献度>`；状态变化时：新状态从**当前贡献值 → 1**，其余活跃状态从当前贡献值 → 0；**时长 = fullDuration × (1 - 当前贡献值)**（剩余路程缩放，速度恒定）；旧过渡 abort；动画 DONE 后清 map 只留终态 | **最高优先级借鉴**。我们的 per-name progress 已是雏形，需补：时长按剩余路程缩放（否则半路进入的过渡速度翻倍）、paint 采样统一走 `getFacetStrength()` 风格 API |
| facet 状态定义 | `ComponentState` = facet 组合（ENABLE/ROLLOVER/PRESS/ARM/SELECTION/FOCUS），皮肤只注册少数"宽状态"，按 facet 相似度找最近注册状态 | 我们的主题派生可参考"少注册宽状态 + 权重匹配"，避免状态爆炸 |
| 主题 token（新体系） | `ContainerColorTokens`（基于 Material HCT 色彩系统）：seed 色 → TonalPalette → 语义 token（surface/outline/onContainer + disabled/enabled alpha；active/muted/neutral 三种容器）。**hover/press 派生公式**：hover 未选中 = surface 上叠 20% `surfaceBright`；press 未选中 = 叠 50% `surfaceDim`；**outline 与文字 token 不动** —— hover/press 只变"体块感"，文字对比度永远稳定 | **强烈推荐**：把 `ElementTheme` 的散落色值升级为语义 token + 固定比例叠色公式。与我们的 WCAG `assertContrast` 体系天然契合（文字色不动 = 对比度不受 hover/press 影响），且 hover 色从"手调"变"可预测公式" |
| 性能方法论 | Substance 5 提速 3.7 倍的三大招：① 离屏位图缓存（渐变/纹理烘焙后复用）；② **删装饰纹理**（watermark 占了 20% 收益）；③ `tools/laf-benchmark`（LightBeam）：先跑 10 次填缓存，再对稳态帧计时；动态场景（hover/选择）比静态更值得优化 | 建一条"离屏缓存后计时"的性能基准任务（见 O7）；默认不做逐像素噪声/纹理装饰 |

### 3.3 WebLaF（组织模式可借鉴，实现路线不适用）

| 机制 | 实现方式 | 对本框架的借鉴 |
|---|---|---|
| Style 解耦 | 组件只持 `StyleId`（字符串标识），样式数据按 `(skin, styleId)` 键控缓存为共享只读 `StyleData`；换肤 = 替换 Skin + 失效缓存 + 存活组件 updateUI | `(Theme, styleKey)` 共享只读样式 + 组件持 key + 换肤换引用的模型，与我们 ThemeManager 路线契合（无需 XML） |
| 两级切换 | 初始化做重活（全量注册 + XML 解析），运行时 Skin 级切换只刷新 Style 层 | 我们的 Theme 常驻内存，切换应保持 O(存活组件 repaint)，永不重建组件 |
| AnimationBehavior | 把"事件 → 动画"粘合（hover enter→播 transition）做成可复用小对象 | 把各组件手写的 MouseListener+Animator 样板抽成 Behavior（如 `HoverFadeBehavior`） |
| **动画自动清理** | AnimationManager 监听 Hierarchy 事件，组件移出窗口自动注销动画监听 | **必须抄**：我们的组件销毁路径（dispose）之外，还要防"组件被 remove 但 Animator 还在跑"泄漏 |
| i18n | 注册式语言更新（切语言只回调改文本，不重建组件）；文本+助记符+tooltip 同一条目；更新合并去抖；RTL = `ComponentOrientation` 作为 paint 参数全链路镜像 | 列入远期（国际化是真实需求时再做）；核心结论：纯自绘下 RTL 可行，Painter 拿 orientation 做参数即可 |
| 浮层 | GlassPane 单例浮层底座；方向枚举（TooltipWay）+ 放不下自动 fallback；通知按窗口排队、上限、堆叠回落 | 通知排队/堆叠管理照搬到 AstNotification；弹层定位 fallback 算法对照 `PopupPositioner` 查缺 |

### 3.4 Material-UI-Swing（以反面教材为主，个别技巧可用）

| 机制 | 实现方式 | 结论 |
|---|---|---|
| hover 渐变 | 每组件一个 `javax.swing.Timer`（30FPS、5 步固定步进）+ 预计算 RGB 增量数组，`setBackground` 驱动重绘 | **反例**：步进计数（非时间戳）在卡顿时动画拉长；每组件私有 Timer；setBackground 在自绘框架完全不需要。可取的只有"进入/退出共用一个状态机正反放" |
| Ripple | 该项目**没有实现**；社区标准做法是 `RadialGradientPaint`（中心 alpha 高、边缘 0）+ 圆角 clip + 时间驱动半径（leMaik/swing-material `RippleEffect.java`） | 若做 ripple（Button press），按此实现，塞进我们 paint 流程，200-300ms |
| 主题 | `MaterialTheme` 巨型 catalog 接口（几百个 getter/setter），拼写错误固化、魔法数字硬编码；运行时切换靠全量 `updateComponentTreeUI` | **主要反面教材**：验证了 UIDefaults/God-interface 路线的天花板，反衬我们"语义 token + 派生规则"决策正确 |
| 阴影 | `DropShadowBorder`（Sun 2004 代码）：黑色圆角矩形 box-blur 一次 → 切 9-patch → 按 shadowSize 静态缓存；但每帧 `getScaledInstance` 异步拉伸是持续热点 | **烘焙 + 缓存思路正确**：我们按 (radius, color, size) 预烘焙 9-patch VolatileImage，禁止运行时 `getScaledInstance` |
| 图标 | 字体图标（TTF + 名字→码点 + drawString），任意缩放/颜色/HiDPI 无损 | 备选方案记录（AstIcon 已是矢量路径方案，暂不需要） |
| 现状 | 2022-09 后停更；反射进 JDK 内部、父容器背景补角等 hack 在新 JDK/容器组合上爆炸 | 印证本框架"不碰 Swing 内部、纯自绘"路线 |

---

## 4. 优化清单（Backlog，按优先级）

> 每项含：问题 → 设计 → 验证。实施时按 writing-plans 流程拆任务。

### O1（P0）动画引擎升级：AnimationClock + nanoTime + 可重定目标

**问题**：§2 差距 1。

**设计**：
1. **`AnimationClock`（新类，`core` 包）**：进程级单例，持一个 `javax.swing.Timer`
   （period 10ms，`setInitialDelay(0)`，`setCoalesce(false)`；用 10ms 是 FlatLaf 的验证值，
   帧间隔更均匀且开销可忽略——活跃动画才 tick）。`Animator` 不再自建 Timer，
   改为向 Clock 注册/注销；Clock 每拍调用所有活跃 Animator 的 `tick()`。
   预留 `setPulseSource()` 可插拔抽象（Radiance 模式）。
2. **时间基准**：`System.nanoTime()/1_000_000` 替换 `currentTimeMillis()`。
3. **可重定目标**：`Animator.playTo(float target)` —— 捕获当前插值值作新 `from`，原 `to` 丢弃；
   **时长按剩余路程缩放**：`duration = baseDuration × |target - current| / |originalTo - originalFrom|`
   （Radiance 贡献度规则，保证速度连续）；`go(from, to)` 保留（语义 = 从头重放），现有 `AnimationManager.start/stop` 改调 `playTo`。
4. **弹簧缓动（可选增强）**：`Easing.spring(damping)` —— 基于时间参数化的临界阻尼弹簧近似式
   （非逐步积分，保持 Animator 的时间驱动模型）；Switch 拨块等元素用轻微欠阻尼。
5. **全局开关**：`Animation.setAnimationsEnabled(false)`（读系统属性 + 运行时可设）；
   禁用时所有 Animator 直接跳到终值并触发 onComplete。

**验证**：`Animator.selfCheck` 增加——重定目标后值连续无跳变断言（旧 to 中途 playTo(newTo)，首帧值 == 打断时值）；时长缩放断言；Clock 单例注册/注销平衡（活跃数为 0）；禁用开关断言。

### O2（P0）弹层动画快照化：AnimatedPopup 摆脱逐帧重排版

**问题**：§2 差距 2（Core Animation 模型的直接类比）。

**设计**：
1. `show()` 时先把 content 离屏渲染成一张 `BufferedImage` 快照（`content.print(g)` 或
   `paint` 到 image），动画期间**不再改 border/布局**。
2. 每帧只做合成：`g2.drawImage(snapshot, x, y, w, h, null)` + `AlphaComposite.SrcOver(α)`
   + 朝宿主方向的微缩放/位移（scale 0.96→1.0，方向取 `Direction`，即 macOS 菜单"从原点展开"）。
3. 快照在动画结束（或 resize/内容变化）后丢弃，回落到正常 paint 路径。
4. 阴影：预烘焙 9-patch 圆角阴影图（key = radius+color+size，static 缓存，VolatileImage），
   绘制在快照合成时一并画出。
5. `hideWithAnimation` 同理用快照淡出。

**验证**：selfCheck 增加断言——动画期间 content 的 `getBorder()` 不变（无逐帧 setBorder）；快照尺寸 == content 尺寸；动画结束后快照引用置 null。

### O3（P1）主题热切换交叉淡化 + ThemeManager 批量刷新去重

**设计**（FlatLaf `FlatAnimatedLafChange` 平移）：
1. `ThemeManager.setTheme()` 流程：遍历 `Window.getWindows()` 中 showing 的 RootPaneContainer
   → 每个的 `JLayeredPane.createVolatileImage()` + `paint()` 截旧图 → 换 Theme（原子替换引用）
   → 通知所有组件 repaint（现有 ThemeChangeListener 机制）→ 旧图在 160ms 内 `alpha = 1-fraction` 淡出
   （走 O1 的 AnimationClock）→ flush VolatileImage。
2. 批量刷新去重：`onThemeUpdated` 若一拍内多个变更，`updateUIPending` 标志合并为一次 repaint（FlatLaf `updateUILater` 模式）。

**验证**：selfCheck —— 切换期间窗口上存在快照层；结束后 VolatileImage flush（无资源泄漏）；连续两次 setTheme 只触发一次动画。

### O4（P1）渲染质量：文字亚像素 + HiDPI 细节

**设计**：
1. `createGraphics()` 优先应用 `Toolkit.getDesktopProperty("awt.font.desktophints")`
   （取不到再回落 `TEXT_ANTIALIAS_ON`），实现文字 LCD 亚像素渲染。
2. 记录 FlatLaf 两条坑，在相关组件注释 + selfCheck 中防护：
   - HiDPI 非整数缩放下，逐帧动画区域改整组件重绘（防残影）；
   - 1px 线条在 HiDPI 下按物理像素画（`paintAtScale1x` 思想，仅在实际出现"线条发虚"时引入）。

**验证**：selfCheck 断言 desktopHints 存在时 createGraphics 应用了它们；Demo 目检（PNG 截图核验，沿用既有手段）。

### O5（P1）主题语义 token 化 + hover/press 派生公式

**设计**（Radiance ContainerColorTokens 思想，适配 ElementTheme）：
1. token 分组：`surface`（容器底色）/ `outline`（边框）/ `onContainer`（文字/图标）/
   disabled·enabled alpha —— 每组 light/dark 各一套。
2. **hover/press 固定叠色公式**：hover = surface 叠 20% `surfaceBright`；
   press = surface 叠 50% `surfaceDim`（未选中态）；选中态 30%/40%。
   `onContainer` 与 `outline` **不参与 hover/press 派生**——文字对比度不受状态影响，
   与组件设计规范的 WCAG assertContrast 体系无缝衔接。
3. 过渡期兼容：ElementTheme 保留现有 getter 作为 token 的派生结果，
   组件代码逐步从"每组件手调 hover 色"迁到 `theme.overlay(surface, bright, 0.2f)`。
4. 借鉴 WebLaF `(Theme, styleKey)` 共享只读模型：token 按需派生后缓存在 Theme 实例内
   （Theme 不可变，缓存无并发问题）。

**验证**：所有叠色结果的 assertContrast 断言纳入各组件 selfCheck（文字 vs hover/press 背景）。

### O6（P2）动画与组件生命周期绑定 + Behavior 抽象

**设计**（WebLaF 思想 + 盘点 7.1 的修订）：
1. **修正现有清理语义**：`AstAbstractComponent.removeNotify()` 目前调 `anim.dispose()`（清空注册，
   组件移出再加回动画永久失效，`AstTag` 已在绕行），改为 `stopAll()` 保留注册与进度；
   `dispose()` 仅用于明确销毁。验收：remove → add 后 hover 动画仍工作。
2. 抽 `HoverFadeBehavior` 等可复用小对象：封装"MouseListener → anim.start/stop(HOVER)"
   样板，组件按需组合。（Phase B）

**验证**：selfCheck —— add/remove 多次后 Animator 活跃数为 0；Behavior 单测。

### O7（P2）性能基准 harness

**设计**（Radiance laf-benchmark / LightBeam 方法论）：
1. 新增 `benchmark/` 目录（不进 src 主包）：静态场景（整帧渲染 ms）+ 动态场景
   （hover 连续触发、表格滚动 + 行 hover 等高频路径）。
2. 方法：先渲染 10 帧填满离屏缓存，再对稳态帧计时；结果落 JSON 便于回归对比。
3. 覆盖重点：AstTable 行 hover（Radiance 的历史重灾区）、弹层开关、主题切换。

### O8（P3）浮层体系增强（远期）

- 通知排队/堆叠（按宿主窗口分组、上限、自动回落）——WebLaF NotificationManager。
- 弹层定位多方向 fallback（首选方向放不下时按优先级换向）——对照 PopupPositioner 查缺补齐。
- 循环动画（进度条 indeterminate）`cancelAtCycleBreak` 语义。
- i18n/RTL（注册式语言更新、orientation 作为 paint 参数）——国际化需求出现时启动。
- removeNotify 保留进度导致 re-add 半程 hover 底色：对 HOVER/ACTIVE/PRESS 通道做 setProgress(…,0) 硬复位，并同步修订 §7.1 措辞
- AstLoading/AstIcon 的私有 Timer 循环动画迁 AnimationClock（步进相位反模式，见 §3.4）

### 明确不做

- GPU 合成、vibrancy 实时毛玻璃、逐帧高斯模糊（Swing 天花板）。
- FlatLaf 式反射样式注入、UIManager 路线（与自绘架构冲突，Material-UI-Swing 已证其天花板）。
- heavyweight 窗口上的 alpha 动画（FlatLaf 自己都放弃了，闪烁严重）。

---

## 5. 动效规范（写入 component-design-guidelines.md 的补充章节）

| 维度 | 约定 |
|---|---|
| 时长 | 微交互（hover/focus/press）100–150ms；弹层/下拉 180–250ms；Dialog/Drawer 250–300ms |
| 曲线 | 进场 easeOut（或临界阻尼弹簧）；退场 easeIn； 循环 linear |
| 可中断 | 所有状态动画必须支持中途反向续接（O1 playTo），禁止闪回重播 |
| 帧节拍 | 所有动画统一走 AnimationClock，禁止组件私建 Timer |
| 降级 | 全局 reduce-motion 开关（O1.5）：动画跳终值 |
| 资源 | 弹层动画用快照合成（O2），禁止逐帧改布局属性；阴影一律预烘焙缓存 |
| 对比度 | hover/press 只叠 surface 亮暗层（O5 公式），文字/边框 token 不动，WCAG AA 恒成立 |

---

## 6. 实施分期建议（供 writing-plans 输入）

- **Phase A（动效内核）**：O1 → O6 → 动效规范落文档。收益：全框架手感统一提升，是后续一切动画的地基。
- **Phase B（弹层 + 主题切换）**：O2 → O3。收益：最容易被用户感知的两处"卡/闪"消失。
- **Phase C（主题架构）**：O5 → O4。收益：配色可维护性 + 渲染细腻度。
- **Phase D（基建与远期）**：O7 → O8。

依赖关系：O2/O3 依赖 O1（共享时钟）；O5 独立可先行；O7 依赖 A/B 完成后有可比基线。

---

## 7. 组件侧盘点（2026-09-12，只读扫描结论）

> 目的：在框架优化动工前摸清组件侧的真实改动面。以下全部来自源码扫描，作为各期组件迁移设计的直接输入。

### 7.1 发现：removeNotify 清理语义过重（需修订 O6）

`AstAbstractComponent.removeNotify()`（`framework/AstAbstractComponent.java:294`）已做清理，
但调的是 `anim.dispose()` —— dispose 会**清空 animations/progress 两个 map**。
组件被移出显示层级再加回（JTabbedPane 切换、动态表单重挂、容器复用）时，所有动画注册永久丢失，hover 等从此失效。

佐证：`AstTag.java:385` 注释"基类 removeNotify 会 dispose 动画管理器，故需在动画完成后再 dispose 窗口"——组件已在绕这个行为。

**O6 修订**：`removeNotify` 改为 `anim.stopAll()`（保留注册与进度），`addNotify` 时恢复可用；
`dispose()` 仅在明确销毁语义（如 Tag 关闭）时调用。验收用例：remove → add 后 hover 动画仍工作。

> 注：Phase A 实施后已知取舍——保留进度意味着 re-add 时可能残留半程 hover 底色，复位方案见 O8。

### 7.2 发现：绕过 AnimationManager 的直接 Animator（4 处）

| 位置 | 用途 | 迁移动作 |
|---|---|---|
| `AnimatedPopup.java:55,130` | closeAnim/openAnim | 随 O2 重做，直接接 AnimationClock |
| `GlassPane.java:32` | alphaAnim | 随 O1 接 AnimationClock |
| `AstDrawer.java:214` | slide（240ms） | ui 层唯一一处，迁到 `anim.register` |

### 7.3 发现：时长/曲线不一致（动效规范的现状基线）

- **基类**（`AstInteractiveComponent.java:60-63`）：HOVER **200ms**、ACTIVE **120ms**、FOCUS 200ms、SELECTED 200ms，全部 easeInOut。
- **item 级 hover**（表格行、菜单项、面包屑等子项）：**150ms** × 14 处，easeInOut 为主，`AstRate` 用 easeOut。
- `AstInput`/`AstTextArea` 用小写 "hover" 重新注册（与基类常量 `HOVER = "hover"` 同名**覆盖**，同为 200ms，行为未变但属于重复注册隐患）。
- 其余命名动画命名随意且时长散：slide 有 300/260/220 三种，fade 220/180，fill 200/300，open 220，pop 200，shake 300，load 800 等。

**结论**：规范统一时 hover 以 **150ms** 为准 → 基类 200ms 改一处即可覆盖全部 interactive 组件；item 级已达标，只需把 AstRate 的 easeOut 对齐。

### 7.4 O5 迁移范围确认（工作量可控）

- 手调 hover 色集中在 **7 个文件**：AstButton（11 处方法）、AstCloseButton（4）、AstRadio（2）、AstCheckbox（2）、AstSelect（1）、AstPagination（1）、AstInputNumber（1）。
- `hoverProgress()` 使用者共 21 个组件——大部分经 `AstInteractiveComponent` 基类获得进度，迁移时组件 paint 代码不用动，只换颜色来源。

### 7.5 O2 组件侧零改动确认

AnimatedPopup 的使用方共 **11 个组件**（DatePicker/Notification/Menu/Dropdown/Message/Popover/Input/Cascader/Select/Tooltip/TimePicker），
全部只走 `show/hide` API，快照化对它们完全透明。逐帧改布局问题目前仅在 AnimatedPopup 内部确认（ui 层 52 处 setBorder 均为静态初始化，无动画回调内改布局的同类问题）。

### 7.6 全组件重绘

`AnimationManager` 的动画回调固定 `owner.repaint()`（整组件），ui 层 `repaint()` 共 178 处。小组件可接受；
**AstTable/AstTree** 这类大面积列表在 O1 时为 Animator 引入可选脏区重绘（`repaint(dirtyRect)`），作为性能项单列。

## 8. 参考链接

- FlatLaf：`FlatAnimatedLafChange`、`util/Animator`、`ui/FlatStylingSupport`、`ui/FlatPopupFactory`、`util/UIScale`
  （https://github.com/JFormDesigner/FlatLaf ；主题切换讨论 issue #847、动画讨论 issue #66/#282）
- Radiance：`animation/api/Timeline(.Engine)`、`internal/swing/AWTDefaultPulseSource`、
  `theming/internal/animation/StateTransitionTracker`、`api/ContainerColorTokens`、
  `internal/utils/CoreColorTokenUtils`（hover/press 叠色公式）、`tools/laf-benchmark`
  （https://github.com/kirill-grouchnikov/radiance ；性能系列：pushing-pixels.org 2008-05/2009-01）
- WebLaF：`managers/style/StyleManager(+StyleData)`、`managers/animation/AnimationManager`、
  `extended/behavior/AnimationBehavior`、`managers/language/UILanguageManager`、
  `managers/notification/NotificationManager`（https://github.com/mgarin/weblaf wiki）
- Material-UI-Swing：`animation/MaterialUIMovement`（反例）、`shadows/DropShadowBorder`（烘焙思路，
  注意其为 LGPL 源码，只借鉴思路不抄码）、`themes/MaterialTheme`（God-interface 反例）；
  ripple 参考 leMaik/swing-material `RippleEffect.java`；低延迟绘制综述：pavelfatin.com/low-latency-painting-in-awt-and-swing/

## 9. 实施状态（2026-09-13 收官）

| 项 | 状态 |
|---|---|
| O1 动画引擎 / O2 弹层快照 / O3 主题淡化 / O5 派生公式 / O6 生命周期 / O7 基准 / O8.1-8.3 | ✅ Phase A-D 落地 |
| 状态过渡类 go 直驱迁移 / O6.2 Behavior / dark 主题 | ✅ Phase E 落地 |
| O4.2 HiDPI 两条坑（paintAtScale1x、非整数缩放整组件重绘） | ⏸ 关闭为条件任务：仅在实际出现"1px 线条发虚/动画残影"症状时启动（spec 原注） |
| i18n / RTL | ⏸ 关闭为条件任务：国际化需求出现时启动（spec 原注）；启动时按 WebLaF 注册式方案（§3.3） |
| O5 剩余组件（AstCloseButton 等） | ✅ 已裁定：常量 token 带对比度断言，保留不迁 |
| 90 处 go 直驱 | ✅ Phase E：状态类迁移 goTo，效果重放类保留并登记 |
