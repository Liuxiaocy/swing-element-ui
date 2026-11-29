# swing-element-ui 组件设计通用规范

日期：2026-08-23
状态：生效中
适用范围：本项目所有组件的新建、修改、重构

## 1. 可访问性与对比度（最高优先级）

### 1.1 文字对比度要求

**任何状态下，文字颜色与背景色的对比度必须满足 WCAG 2.1 AA 级（≥ 4.5:1）。**

适用状态包括但不限于：
- 默认、hover、active、focus
- disabled、loading
- plain、text、round、circle
- 尺寸变化（large/default/small）
- 任意组合状态

### 1.2 工具方法

项目已内置对比度工具，所有组件必须使用：

```java
// 断言对比度（java -ea 时生效，不满足抛 AssertionError）
ElementTheme.assertContrast(fgColor, bgColor, "component-state description");

// 计算相对亮度（WCAG 标准，范围 [0,1]）
float lum = ElementTheme.luminance(color);

// 自动选择对比度足够的文字色（WHITE / TEXT_MAIN #303133 / BLACK）
Color textColor = ElementTheme.pickTextColorForBg(bgColor);
```

**pickTextColorForBg 全库单源（2026-09-28 视觉轮统一）**：基类 `AstAbstractComponent.pickTextColorForBg`（AstAvatar/AstAlarmPanel/AstMessageBox/AstSteps/AstSegmented/AstTreemap 等消费）已委托 `ElementTheme.pickTextColorForBg`（白/textPrimary/黑三候选），旧白/黑二候选版删除；经全 2^24 色域 × 双主题扫描证明统一前后逐位等价（textPrimary 分支在两内置主题 textPrimary 亮度 #303133/#E5EAF3 下不可达），零像素变化。

### 1.3 对比度设计原则

1. **浅色背景配深色文字**：plain 模式、disabled 模式、text 按钮 hover 背景等浅色背景，文字必须使用深色版本（如 `#606266` 或各 type 的深色变体），禁止使用白色或浅色文字。
2. **深色背景配浅色文字**：实心彩色按钮等深色/彩色背景，可使用白色文字，但需验证对比度。
3. **半透明状态**：loading 等半透明状态，优先使用正常颜色降透明度，而非切换到低对比度的灰色。
4. **禁止"灰色文字+浅灰/浅蓝背景"组合**：disabled 状态禁止使用 `#C0C4CC` 文字配 `#A0CFFF`/`#F5F7FA` 背景（对比度仅 ~2:1）。

### 1.4 各 type 深色文字参考（plain 模式用）

在浅色背景上确保 ≥ 4.5:1 对比度的各 type 深色文字。**禁止组件直写这些字面值**：
深色变体必须经 `Theme` 派生（见 §2.1），组件按语义取 token——主色系已入 map token，
其余 type 的深文字变体由各组件走 `ElementTheme.ensureContrast(色, 参照底, 4.5f)` 现场派生，
参照底用实际绘制面（对照 ElementTheme.getDangerText() 范式）：

| type | 原色 | 深色文字（派生来源） | 对应浅色背景 |
|---|---|---|---|
| DEFAULT | `#606266` | `#606266` | `#FFFFFF` |
| PRIMARY | `#409EFF` | `Theme.getPrimaryTextDeep()`（light=`#1d6fb5` 字面值 / dark=ensureContrast 派生） | `Theme.getPrimaryFillTint()`（light=`#ECF5FF`） |
| SUCCESS | `#67C23A` | `ensureContrast` 现场派生（参考锚 `#2d6b18`） | `#F0F9EB` |
| WARNING | `#E6A23C` | `ensureContrast` 现场派生（参考锚 `#955d12`） | `#FDF6EC` |
| DANGER | `#F56C6C` | `Theme.getDangerText()` | `#FEF0F0` |
| INFO | `#909399` | `#606266` | `#F4F4F5` |

### 1.5 例外（2026-11-28 用户裁定「统一提亮」修订）

**实心填充白字豁免（视觉惯例例外）**：实心按钮/选中块（分页当前页、级联选中行、日期选中格、
时间选中行、命令面板选中行、步骤节点、悬浮球）/开关开态/勾选框/滑块已选段等实心填充统一用
**类型色原色**（primary #409EFF / success #67C23A / warning #E6A23C / danger #F56C6C /
info #909399）配白字/白符号——与 Element UI 观感一致；白字对原色约 2.2–3.1:1，不走 ≥4.5 断言。
防回潮契约：selfCheck 用「底色 = 类型色原色」**等值断言**（不再压暗派生）。朴素/plain 态不豁免，
仍全 AA。hover 提亮 0.2 / active 压暗 0.78（AstButton 口径），同走豁免。

**聚焦环**：对相邻填充可辨（RGB 距离 ≥60）为主判据（等亮异色下 WCAG 比值无判别力），
对页面底力争 ≥3:1——彩色按钮取类型色压暗 0.7 派生，DEFAULT 取 focusInk（primary 派生 ≥3:1）。

**进度填充对轨道 ≥2:1**：进度条/进度环/滑块未选轨用 `getProgressTrack()`（light #EBEEF5 /
dark #414243 浅灰底槽），填充用 primary 原色；fill-vs-track 契约 ≥2:1（Element 同款观感），
极端自定义主题（<2:1）仍走派生兜底。线图形（箱线图须值线/SPC 副图轴线）不适用本例，
仍用 `getTrackBg()` 对页面底 ≥3:1。

### 1.6 非文字对比度（WCAG 1.4.11，≥ 3:1，Wave3 起生效）

「理解/操作组件所需的图形与边界」属 1.4.11 适用面，对相邻色**任何状态下 ≥ 3:1**（双主题）：

- **交互控件边界**：输入框/选择器/色块等默认描边、复选/单选（含按钮样式）未选环、分段外框；
- **状态指示图形**：选中/开关/步骤/徽点等状态载体（含选中底对页面底）；
- **滑轨与把手**：滑块轨道、进度底槽、滚动条 thumb、拖拽把手——操作范围的图形载体。

**豁免**（对照 Wave3 普查 E 族先例裁定）：纯装饰图形（表格行分隔线、图表网格/轴、
浮层边框、容器装饰边等——识别由内容/布局/阴影承载）与 inactive 组件（禁用态，
WCAG 明示豁免；库内按「淡出仍可辨」处理，如 AstTriStateCheckBox 禁用描边 borderBase）。
按钮样式 Checkbox/Radio 选中实心态属 §1.5 家族既有例外（W3-T4 裁定保留，防未来评审误判）。
邻外侧口径（Wave4 ⑨/C5 裁定，Button hover 边框豁免依据）：控件边界对比按**相邻外侧**
（页面/卡片底）判定；对内侧装饰性淡染底（如 hover 淡染）不构成操作边界缺失
（hover 底本身是对页底的装饰性淡染，边框对页面底恒 ≥3:1）。
滑块描边双约束不可兼得带（Wave5 ③ 量化，已知数学限制登记）：滑块圆点为白色硬约束
（Element 视觉），当已选填充相对亮度落于约 **(0.0667, 0.100)** 带内（灰阶 #49–#59）时，
「描边对白点 ≥3」与「描边对填充 ≥3」在数学上不可兼得——B-暗侧需 L_F ≥ 0.100 才有
非负解、B-亮侧需 L_F ≤ 0.0667 才不超白点上限（L_B ≤ 0.30）。取舍口径：**首要约束
对白点恒 ≥3，带内放弃对填充 ≥3**（AstSlider 描边派生公式 javadoc 有完整推导；
W4 B2⑦ 探针钉此行为）。

**取色口义务（禁止直用中性三档做适用面图形）**：borderBase/Light/Lighter 对浅色底仅
1.33/1.24/1.16:1，深色底 2.18/1.83/1.53:1——一律不达 3:1。新组件的适用面图形必须走：

- 控件边框：`theme().getControlBorder()`（`ensureContrast(borderBase, fillBlank, 3f)` 唯一取色口）；
- 轨道/底槽：`theme().getTrackBg()`（`ensureContrast(borderLighter, fillBlank, 3f)` 唯一取色口）；
- 特殊参照面（fillLight/fillBase 等实际相邻面）：就地带 `ensureContrast`/`ensureContrastMemo`
  派生（先例：AstSegmented.frameInk、AstScrollBarUI.thumbColor、AstInput.addonSeparatorInk）。

**selfCheck 断言要求**：每个适用面图形补 `ElementTheme.assertContrast(fg, bg, where, 3f)`
双主题断言（明暗各一），覆盖该图形的全部状态（默认/hover/选中/开关等；禁用态豁免不强制）；
绘制级取色的关键路径宜加像素钉（采样描边像素 == 期望 token，撤修即红）。

## 2. 颜色系统

### 2.1 主题色板

使用 `Theme` **实例令牌**（组件内 `theme().getXxx()`，明暗自动切换），禁止硬编码颜色值。
⚠️ `ElementTheme.PRIMARY`/`SUCCESS`/`FONT` 等静态色/字体常量**已删除**——旧文档/旧代码中出现即编译失败，勿再引用：

```java
theme().getPrimary()          // #409EFF（light）
theme().getSuccess()          // #67C23A
theme().getWarning()          // #E6A23C
theme().getDanger()           // #F56C6C；文字场景用 getDangerText()（AA 派生）
theme().getInfo()             // #909399
theme().getTextMain()         // #303133（light）
theme().getTextRegular()      // #606266
theme().getTextDisabled()     // #C0C4CC（light）/ #8D9095（dark）——禁用墨一律走此 token
theme().getBorderBase()       // #DCDFE6；浅边框 getBorderLight()=#E4E7ED
theme().getFillBlank()        // #FFFFFF；浅灰填充 getFillBase()=#F5F7FA
theme().getRadiusBase()       // 4
theme().getFontBase()         // 14px；小档 getFontSmall()/大档 getFontLarge()
// map 派生层（主色变体，组件禁止直写 #ECF5FF/#C6E2FF/#1d6fb5 字面值）：
theme().getPrimaryFillTint()  // light=#ECF5FF / dark=α18 主色（选中底、淡染面）
theme().getPrimaryBorderTint()// light=#C6E2FF / dark=fillBase 合成淡染（hover 描边）
theme().getPrimaryTextDeep()  // light=#1d6fb5 / dark=ensureContrast（主色深文字）
```

### 2.2 颜色插值

动画过渡使用 `ElementTheme.lerp()`：

```java
Color c = ElementTheme.lerp(colorA, colorB, progress); // progress 0~1
```

## 3. 动画系统

### 3.1 Animator 使用

- 所有动画使用 `Animator`（封装 `javax.swing.Timer`，16ms 帧间隔）
- 标准时长走 `Theme` 动效 token：hover/active 等瞬态 `getAnimFast()`=150ms，标准状态过渡 `getAnimBase()`=220ms，弹层/展开类 `getAnimSlow()`=300ms；loading 循环按组件语义设定（如 800ms/圈）
- 缓动函数：交互用 `Easing::easeInOut`，循环加载用 `Easing::linear`
- 每个动画状态独立一个 Animator 实例

### 3.2 动画状态模式

交互组件统一使用 `0~1` float 进度字段：

```java
private float hover, active; // 0=未激活, 1=完全激活
private final Animator hoverAnim = new Animator(200, Easing::easeInOut, v -> { hover = v; repaint(); });
```

鼠标事件启停动画，`paintComponent` 按进度插值。

## 4. 自绘组件规范

### 4.1 基本要求

- 继承 `JComponent` 或 `JPanel`（按钮继承 `JButton`）
- 覆盖 `paintComponent(Graphics g)`，使用 `Graphics2D`
- 开启抗锯齿：`g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)`
- 关闭默认绘制：`setOpaque(false)`、`setContentAreaFilled(false)`、`setFocusPainted(false)`
- 使用 `Graphics2D.create()` 创建副本，操作完成后 `dispose()`

### 4.2 尺寸计算

- 覆盖 `getPreferredSize()`，根据内容（文字、图标、内边距）计算
- 内边距按尺寸档位变化，禁止硬编码固定宽高
- circle 模式返回正方形

### 4.3 描边像素居中（2026-11-27 增，AstTag 修复先例）

- 抗锯齿画笔下画 1px 描边，形状必须取 .5 偏移：`RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, arc, arc)` + `BasicStroke(1f)`。
- 整像素坐标（`Graphics.drawRoundRect(0, 0, w - 1, h - 1, …)`）会让描边骑在像素边界上：左/上边缘一半落在组件外（单列半浓）、右/下摊成两列且末行/列半透明——四边不均匀。
- 把 `Arc2D` 用 `Path2D.append(arc, true)` 接进同一路径时注意：**`Arc2D` 的路径迭代自止角向起角遍历**（与 start→extent 的角度方向相反），连接线会先落到弧的另一端——首版撤销图标因此多出一条竖弦和一条斜线、丢掉底横杆。需要与前后线段相接时把弧**单独成一笔**（几何与遍历方向无关），接点处两段切线共线即无缝。

### 4.4 焦点/高亮只变色不变宽（2026-11-27 增，输入家族修复先例）

- 输入家族（Input/TextArea/FloatField/Select/Cascader/TreeSelect）聚焦或展开时描边宽度**恒 1px**，仅颜色自 controlBorder 插值到 focusInk；不叠加更粗的描边或半透明光环——线宽突变会让控件在点击瞬间「变粗」。
- text/link 型按钮平时无边框，聚焦时另画的 1px 焦点描边是其唯一焦点载体（与外缘形状同一条像素居中线）。

### 4.5 文字带 ≥ 字体行高（2026-11-27 增，AstInput 修复先例）

- 内嵌文本组件只在「边框 insets 之外的文字带」内绘制，且自带上沿起排：文字带高 = 组件高 − 上下 insets，必须 ≥ `getFontMetrics(字体).getHeight()`，否则下伸部（g/j/p/q/y）被带底裁掉。
- 上下 insets 由档位高度与字体行高派生（余量均分即垂直居中，`AstInput.textBandInsets` 先例），**不得写死像素值**——字体随主题/平台变化时定值必然失配；主题切换须重算。

### 4.6 文档监听里不可读光标位置（2026-11-27 增，AstMentions 修复先例）

- `AbstractDocument` 按「后注册先通知」派发 DocumentListener：组件自己的监听器**先于** Swing 的 caret 处理器被调用，此时 `getCaretPosition()` 仍是编辑前的值——直接读会每次按键慢一拍。
- 在 `insertUpdate` / `removeUpdate` 里需要光标时用事件推导：插入后 = `offset + length`，删除后 = `offset`；该回调内触发的任何连带重算同样不得回读 caret。只走 `setText` 的自检测不到这条路径，须按「只改文档 → 事后移 caret」复现真实键入时序。

## 5. 自检规范

### 5.1 必须包含 selfCheck

每个非平凡组件必须包含静态 `selfCheck()` 方法和 `main(String[] args)` 入口：

```java
static void selfCheck() {
    // 功能断言
    // 对比度断言（必须）
    System.out.println("Xxx self-check OK");
}
public static void main(String[] args) { selfCheck(); }
```

### 5.2 对比度断言（必须）

每个组件的 `selfCheck()` 必须包含所有状态的对比度断言：

```java
// 默认状态
ElementTheme.assertContrast(fg, bg, "Xxx default");
// hover 状态
ElementTheme.assertContrast(hoverFg, hoverBg, "Xxx hover");
// disabled 状态
ElementTheme.assertContrast(disabledFg, disabledBg, "Xxx disabled");
// plain 模式（如有）
// loading 状态（如有）
// text 模式（如有）
```

### 5.3 构建集成

- `build.bat` 编译后自动运行所有组件的自检
- 新增组件需在 `build.bat` 的 SOURCES 列表和自检列表中添加
- 自检失败则构建失败

## 6. 文档规范

### 6.1 设计文档

每个组件的新建或重大修改必须有设计文档：
- 路径：`docs/superpowers/specs/YYYY-MM-DD-<component>-design.md`
- 必须包含：目标、范围、API 设计、颜色方案（含对比度验证）、动画、自检方案
- 必须引用本文档的对比度要求

### 6.2 实施计划

复杂修改必须有实施计划：
- 路径：`docs/superpowers/plans/YYYY-MM-DD-<feature>-plan.md`
- 按任务分解，每个任务可独立测试和提交

## 7. 代码审查检查清单

代码审查时必须检查：

- [ ] 所有状态的文字对比度 ≥ 4.5:1（运行 `java -ea` 自检验证）
- [ ] 非文字适用面（控件边界/状态图形/滑轨把手）≥ 3:1 且走 `getControlBorder()`/`getTrackBg()` 或就地带派生，不直用 borderBase/Light/Lighter（§1.6，selfCheck 补 3f 双主题断言）
- [ ] 无硬编码颜色值（使用 ElementTheme 常量或定义在类顶部的常量数组）
- [ ] 动画使用 Animator，无 Thread.sleep 或手动 Timer
- [ ] selfCheck() 包含对比度断言
- [ ] paintComponent 使用 Graphics2D.create()/dispose()
- [ ] disabled 状态文字不是 `#C0C4CC` 浅灰（除非对比度验证通过）
- [ ] plain 模式文字不是白色（除非对比度验证通过）
- [ ] build.bat 已更新（新增文件时）
- [ ] 监听器：事件类 add/remove 弱引用多播（A5 规范，见「监听器注册规范」节；动作型单回调走 setOnXxx）

## 动效规范

| 维度 | 约定 |
|---|---|
| 时长 | 以 `Theme` 动效 token 为唯一口径：hover/press 等瞬态 `getAnimFast()`=150ms；focus/selected/标准过渡 `getAnimBase()`=220ms；弹层/下拉/展开 `getAnimSlow()`=300ms（Dialog/Drawer 亦取 slow 档） |
| 曲线 | 进场 easeOut / Easing.spring（临界阻尼）；退场 easeIn；循环 linear |
| 可中断 | 新代码的状态动画必须支持中途反向续接（`AnimationManager.start/stop` 已基于 `Animator.playTo`）；存量 anim.go 直驱调用点的迁移分期进行（Phase B backlog）；禁止新增闪回重播 |
| 帧节拍 | 所有动画统一走 AnimationClock 共享时钟，禁止组件私建 `javax.swing.Timer` 做动画 |
| 降级 | 全局开关：系统属性 `swelement.animation=false` 或 `Animator.setAnimationsEnabled(false)`，动画跳终值 |
| 资源 | 弹层动画用快照合成（规划中 O2），禁止逐帧改布局属性；阴影一律预烘焙缓存 |
| 对比度 | hover/press 不得降低文字对比度；WCAG AA（≥4.5:1）恒成立，selfCheck 必须断言 |

## HiDPI 注意事项（条件任务：症状出现时实施）

以下两条坑来自 spec O4.2（2026-09-12-smoothness-optimization-design.md），现阶段仅备案不实施；实际出现对应症状时按此防护落地：

- **动画残影**：HiDPI 非整数缩放（如 125%/150%）下，逐帧动画若做脏区重绘（`repaint(dirtyRect)`），小数像素映射会在旧帧边界留下残影——防护：动画期间改整组件重绘（`repaint()`），动画结束再恢复脏区优化。〔已落地（M3#16，perf/perf2-dirtyrect）：`AnimationManager.register` 四参重载的通道级脏区统一采用「自动回退整绘」案——`fractionalScreenScale()`（`Toolkit.getScreenResolution() % 96 != 0`，进程内缓存）判定非整数缩放或无法判定时，所有脏区通道每帧回退整绘，残影在源头不可达。〕
- **1px 线条发虚**：非整数缩放下逻辑 1px 线条落在两个物理像素之间，渲染发虚——防护：按物理像素画（FlatLaf `HiDPIUtils.paintAtScale1x` 思想：先平移到整数物理像素坐标再绘制边框/分隔线，保证锐利）。

## 设计理念（2026-09-14 确立，所有新组件与改动必须遵循）

1. **以内容为中心**：控件退后、内容前置。控件（边框/底色/装饰）用最低视觉重量表达状态，不与内容争夺注意力。
2. **以空间连续为叙事**：转场解释层级关系（弹层从触发元素原点展开 = 层级来源），方向全库一致（展开朝宿主、退场回宿主）。
3. **以可中断为交互契约**：用户始终能抓住、反向、恢复——状态动画一律中断续接（`goTo`/`playTo`），循环动画走 `goLoop` + 周期边界停止；禁止闪回重播。
4. **以语义系统为视觉语言**：颜色（primary/danger…）、字体（三档字级）、图标（SF 风格笔画公式）、材质（阴影三态）都有明确语义，禁止脱离 token 的即兴色值。
5. **以可访问性为底线**：键盘可达（Tab/方向键/Space/Enter 全覆盖）、对比度 AA 恒成立（selfCheck 断言）、减少动态（`swelement.animation=false` 全局降级）、屏幕阅读器基本语义（AccessibleName）。

### 内容显示硬规则（最高优先级，覆盖一切布局便利）

**任何状态下内容不得被截断或遮挡**：
- 文本空间不足时用省略号截断 + tooltip 提供完整内容，禁止硬裁剪半个字；
- 文本与可点击附件（关闭 ×/箭头）之间必须有几何契约（预留边距，selfCheck 断言无交叠）；
- 组件首选高度必须容纳全部内容行（含 descender），面板分区高度计算含 padding；
- 点击命中区与绘制区必须一致；弹层快照动画期间点击不得被误关（已落地：几何判定豁免），也不得被吞（已落地：AnimatedPopup 在壳上把快照期的 PRESSED/RELEASED/CLICKED 按坐标透传给 content 子树中"假如 content 可见"的最深组件，开/关动画均覆盖，selfCheck 断言快照期点击一次命中）。

## 间距与排版 token（2026-09-15 增，设计原则落地轮 T1）

来源：`docs/设计原则.md` 留白/排版规范、`2026-09-16-principles-gap-analysis.md` §四。
落地接口：`org.swelement.core.theme.Theme` default 方法（间距取值全主题统一，不随明暗/mac 风格变化）。

### 间距 token 语义表

| token | 值 | 语义 | 典型场景 |
|---|---|---|---|
| `getSpaceXs()` | 4 | 图标与文字间隙 | 图标+文字组合、紧凑元素微调 |
| `getSpaceSm()` | 8 | 组内元素间距 | 标签与输入框、按钮组内部 |
| `getSpaceMd()` | 16 | 组件内边距基准 | 卡片/弹窗/面板内边距下限 |
| `getSpaceLg()` | 24 | 组间间距 | 表单两组之间、卡片与卡片之间 |
| `getSpaceXl()` | 32 | 区块间距 | 页面内相邻大区块之间 |
| `getSpaceXxl()` | 48 | 区块分隔 | 表单区块、页面一级分区之间 |

- 4/8pt 栅格对齐、Airbnb 式克制集：只提供这 6 档，不增加更密的选项（16 与 20 之间的选择没有信息量）。
- 全主题统一：间距不随明暗变化，任何主题不得覆写为栅格外取值；token 值由 ThemeManager selfCheck 精确断言。

### 三层架构（2026-09-16 增，spacing-semantic T1；方法论：design-tokens-structure + spacing-scale）

间距 token 分三层，引用方向单向向下：

| 层 | 承载 | 内容 | 消费方 |
|---|---|---|---|
| **尺码层**（primitive，原始值族） | `Theme` default 方法 | `getSpaceXs/Sm/Md/Lg/Xl/Xxl`：上下文无关的 4/8pt 栅格取值（T 恤命名只表达"尺码"，不表达用途） | 仅语义层引用；例外场景须说明理由 |
| **语义层**（semantic，用途命名） | `Theme` default 方法 | `getSpaceInline()`（组内元素间距）→ Sm、`getSpaceElement()`（组件内边距基准）→ Md、`getSpaceGroup()`（组间间距）→ Lg、`getSpaceSection()`（区块间距）→ Xxl——**只引用尺码层** | **组件消费的主入口** |
| **组件级**（component） | 组件内常量 + 注释 | 复杂组件的局部间距（引用语义层派生）；暂不设独立 `Theme` 方法，待出现跨组件复用需求再提升 | 组件自身 |

- 语义层映射关系（而非像素值）由 ThemeManager selfCheck 断言：`Inline==Sm`、`Element==Md`、`Group==Lg`、`Section==Xxl`，全主题统一继承、不得覆写。
- 语义名用用途命名，**不得泄露视觉信息**：`getSpaceGroup` 合法，`getSpace24px`/`getSpaceMedium` 式命名非法。
- 尺码层的 T 恤命名属"尺码层"记号（spacing-scale 方法论），不是语义：`sm` 不意味着"应该小"，只标记栅格第 2 档。

### 间距反模式表

| 反模式 | 为什么错 | 正确做法 |
|---|---|---|
| 组件直接用尺码层（`getSpaceMd()` 当内边距） | 组件耦合到"档位"而非"用途"，换主题/调档时无法按用途重映射；存量试点（AstForm/AstCard/AstMenu，T3 写入）已迁移，新代码禁止 | 用语义层 `getSpaceElement()` |
| 语义引用语义（如 `getSpaceGroup()` 返回 `getSpaceInline()`） | 引用链成环或串长后，改一处档位会级联不可控 | 语义层只引用尺码层 |
| 语义名泄露视觉信息（`getSpace24px`、`getSpaceMedium`） | 视觉信息变了名字就撒谎，用途命名永不撒谎 | 用途命名（inline/element/group/section） |
| 魔法数字间距（`13`、`7`、`42` 等栅格外字面量） | 绕过 token 体系，间距层级失去信息架构含义 | 取语义层 token；确无对应用途时取尺码层并注释说明 |

### 间距使用规则

1. **新组件一律优先语义层**（`getSpaceInline/Element/Group/Section`），按"用途"对号入座：紧邻元素用 inline、组件内边距用 element、组与组之间用 group、区块之间用 section。
2. **尺码层仅在语义层无对应用途时使用**（如 AstForm 错误行的"紧凑提示间距"用 xs），且必须在代码注释说明该用途语义，作为未来语义层扩充的候补清单。
3. 层级缩进（如菜单子项缩进）是结构关系而非间距，语义层不强行收编；暂以尺码层 + javadoc 备注承载，出现第二个消费方时再考虑 `getSpaceIndent()`。

### 邻近法则（间距即信息架构）

1. **组内间距 ≤ 组间间距的 50%**。彼此靠近的元素被感知为同一组，间距的层级差异本身就是信息架构。token 体系下的标准层级：组内 `sm`(8) / 组间 `lg`(24)（8 ≤ 24×50% ✓）/ 区块分隔 `xxl`(48)（24 ≤ 48×50% ✓）。若所有间距相等，用户将无法判断"哪些信息是一起的"。
2. **栏间距 > 行间距 > 字间距**。段落/组之间的距离必须大于行距，行距必须大于字距，形成从宏观到微观递减的清晰节奏；禁止倒挂（如行距大于组间距）。
3. **优先用留白分组，而非分割线**；留白量与信息密度匹配——内容密集处克制，内容稀疏处慷慨，不是越大越好。

### 排版预设

| 预设 | 派生 | 使用场景 | 字重约定 |
|---|---|---|---|
| `getFontTitle()` | `getFontLarge()`（18 档） | 页面主标题、弹窗主标题 | 跟随 large 档本色（Element 系 PLAIN / Mac 系 BOLD） |
| `getFontSubtitle()` | `getFontBase()` 加粗（16 档） | 区块标题、卡片标题、表单分组标题 | BOLD |
| `getFontBody()` | `getFontBase()`（16 档） | 正文、输入控件文字、列表行 | PLAIN |
| `getFontCaption()` | `getFontSmall()`（14 档） | 辅助说明、时间戳、占位提示 | PLAIN |

- 字号来源唯一：预设一律从三档（14/16/18）派生，禁止引入第四档字号。
- 强调层级靠字重而非新字号：需要区块级强调用 `getFontSubtitle()`，禁止在正文上就地 `deriveFont(Font.BOLD)` 造成字重语义漂移。

### 新组件硬规则

- **禁止魔法常量间距**：新组件的 padding/gap/margin 一律取间距语义 token（`ThemeManager.getCurrent().getSpaceInline()/getSpaceElement()/getSpaceGroup()/getSpaceSection()`，用途对号见上表；尺码层仅限语义层无对应用途时使用并说明），禁止 13、7、42 这类栅格外字面量；同一组件禁止不对称 padding（如 16/17）。
- 排版同理：文字一律从四个排版预设中选取，禁止手动组合字号与字重。
- **用户可见文案一律 `AstMessages` key 化**（2026-09-27 起，Ruling-1 中文直写豁免废止）：三包（messages/messages_zh_CN/messages_en）键位一致强约束，completeness 断言在 `AstMessages.selfCheck` 把关；文案参与布局测量时，测量与绘制必须取同一键取值（R1 同源，换 locale 不错位）。存量组件按评估报告批次迁移（批 1：MES 高频 chrome 50 处已落）；selfCheck 断言文案、assertContrast 标签、异常消息、demo/bench 数据不在此列，维持直写。
- 存量组件的魔法常量在改动时逐步 token 化（T3 起以 AstForm/AstCard/AstMenu 为样板，验证后全库推广）。

## 确定性四律（2026-09-21 增，布局体系）

> 完整设计见 `docs/superpowers/specs/2026-09-21-layout-system-design.md`。

1. **间距唯一定义**：布局类 API 的 gap/spacing 参数只接受 `Space` 枚举（XS..XXL → 4/8/16/24/32/48），不接受任意像素。任何两屏的间距语言必然一致。
2. **尺寸唯一定义**：`SizeTier` 枚举与 `Theme.getControlHeight(SizeTier)` 是控件高度唯一来源（40/32/28，全主题唯一）；同档同行控件中心线必然对齐。
3. **默认值即推荐值**：布局组件零参构造 = 规范正确布局（AstRow 默认 gap=SM(8)（语义 inline 档）且垂直居中；AstColumn 默认 gap=MD(16)（语义 element 档）且水平靠左）。不写参数就是对的；写了参数也只有 6 档可选。
4. **preferredSize 契约**：布局原语（AstRow/AstColumn/AstGrid）永不压缩子组件低于其 preferredSize（minimum=preferred），拉伸只发生在显式 FILL/FILL_WIDTH 声明。布局原语内部处理 maximumSize/alignmentX，业务代码不得再手写 setAlignmentX/setMaximumSize 防御。

新组件硬规则补充：布局类新组件间距参数一律 `Space` 枚举；尺寸档位一律 `setSize(SizeTier)`（枚举版为推荐入口，旧 int 版兼容保留）。

## 阴影现状与目标档位（2026-09-28 盘点，审核 §三.2）

**现状**（绘制逻辑实际收敛为两处，非审计初判的 10+ 处散画）：

| 入口 | 覆盖面 | 参数 |
|---|---|---|
| `core/PopupShadow.get(w, h, radius)` | 弹层全家（经 `AnimatedPopup`：Popover / Dropdown / Select / DatePicker / TimePicker / Cascader / Toast / 通知等） | 预烘焙、LRU 缓存、radius 8、分层黑 α18→3（外扩约 8px） |
| `AstCard` 自绘 | 卡片（Shadow 枚举 NEVER/HOVER/ALWAYS） | pad 10、baseAlpha HOVER=52 / ALWAYS=30（2026-09-28 起经 `Theme.getShadowAlphaMd()/getShadowAlphaSm()` token 取值，历史字面值原值入 token、渲染逐位不变）、随 hover 进度淡入 |

**目标档位（AntD boxShadow 三级对应物，迁移留待视觉轮统一评审）**：
- sm（卡片常态）：blur ≈ 8、α ≈ 30——AstCard ALWAYS 现值即此档（**已入 `Theme.getShadowAlphaSm()` token**，ThemeManager.selfCheck 双主题回归钉锚定 30）；
- md（悬浮/hover）：blur ≈ 10、α ≈ 52——AstCard HOVER 现值即此档（**已入 `Theme.getShadowAlphaMd()` token**，回归钉锚定 52）；
- lg（弹层/模态）：PopupShadow 现烘焙参数即此档（分层烘焙实现独立，不经 Theme token）。

**迁移原则**：改任何阴影参数都会改渲染像素，必须走视觉轮评审（对照 pickTextColorForBg 策略统一的同款约束——该项已于 2026-09-28 视觉轮完成，全色域扫描证明零像素变化）；在视觉轮之前，新组件禁止自绘阴影——弹层类直接经 `AnimatedPopup`（自动获得 PopupShadow），容器卡片类复用 `AstCard` 的 Shadow 枚举。

## 行高与色板阶梯：留待消费者设计（2026-09-28 记录）

- **行高**：多行文本当前由 JTextArea 默认行距承载，无组件消费显式行高 token——按 YAGNI 不预设 token；首个需要可控行距的组件（如富文本/表格多行单元格）出现时，再以 `getLineHeight()`（默认 1.5 倍字号）入 Theme。
- **色板阶梯（每色 10-12 阶）**：当前 map 层仅主色三变体（fillTint/borderTint/textDeep）+ dangerText；success/warning/info 的浅深变体按 `getDangerText()` 范式在首个消费组件出现时增补，勿预铺全色板。

## 开关命名族裁定（2026-09-29 复审钦定；二轮检验补第三族）

布尔开关 setter 三族并存，按语义选定（新组件禁止再混用）：
- **`setShowXxx(boolean)`**——显示性/内容性开关：控制某块 UI 是否渲染（`setShowText`/`setShowHeaders`/`setShowGuideLines`/`setShowMr`/`setShowSuggestionsOnFocus`）。
- **`setXxxEnabled(boolean)`**——行为能力开关：控制交互能力是否可用（`setDragEnabled`/`setSpinEnabled`/`setBrushEnabled`/`setDismissOnOutsideClick` 类）。
- **`setXxx(boolean)`（样式性，二轮检验 2026-09-29 补族）**——改变既有内容的呈现样式，既不增删内容块也不增删交互（`setStripe` 斑马纹/`setBordered` 类）。
判断口诀：关掉后"少一块内容"走 Show，关掉后"少一种交互"走 Enabled，关掉后"内容仍在、样式变了"直接 setXxx。
**特例登记**：`setHighlightOnHover`——语义是行为性（关掉停 hover 追踪=少一种交互反馈，按口诀应名 setHoverHighlightEnabled），但"触发条件后缀"写法在 Swing 生态惯见（setHighlightOnFocus 类），特批保留原名，登记为下轮大版本更名候选（改名成本＞收益，二轮检验裁定）。

备案已兑现（2026-09-29 refactor/print-inversion）：PrintUtil 对 ui 包的 import 已清零——表格打印经零方法接口 `PrintableTable`（契约：实现须为 Component、preferredSize=全表视图、普通渲染）反转，预览外壳改 core 自绘卡（GlassPane + token 化绘制）；AstTable 经接口正当保留为唯一服务对象（非 import 依赖）。framework→ui 反向依赖仅剩 BenchRunner/MemoryProbe/UiLargeBench 测试基建例外。

## 监听器注册规范（2026-11-08 A5 钦定，所有组件必须遵循）

回调 API 分两族，命名与语义不得混用。判断口诀：**多模块都想收到的是事件（add/remove）；组件只请一个执行者的是动作（setOnXxx）**。

### 事件类（多观察者）——add/remove 成对 + 弱引用多播

「发生了什么」的通知（值变化/选择变化/展开折叠/扫码提交……）可能有多方订阅，
必须按监听器族注册：

```java
/** 注册监听（弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。null 抛 IAE。 */
public void addXxxListener(XxxListener l);
/** 注销监听。null/未注册 = 无操作幂等。 */
public void removeXxxListener(XxxListener l);
```

- **容器一律 `org.swelement.core.WeakListenerList`**（弱引用 + 身份查重 + 快照迭代，
  语义剖析见 `docs/deep-dive/listener-lifecycle.md`）；禁止新监听口落回裸单槽字段
  （二次注册互相顶掉、不可注销）；
- **null 语义**：`add(null)` 抛 IAE；`remove(null)` / `remove(未注册)` 无操作幂等；
- **fire = `snapshot()` 简单循环**（组件级多播家族既有口径，不逐个 try/catch——
  异常隔离 + 可定位日志属**全局资源广播**（ThemeManager/AstMessages）的纪律，
  见 listener-lifecycle 论文分工）；
- **可变负载（`int[]`/`List` 等防御拷贝型）每监听器独立取值**——在多播循环内各自
  新建载荷（如 `getOpenIndices()`、`new ArrayList<>(mentioned)`），防监听间交叉篡改；
- **legacy 双轨过渡**：迁移已有单槽 setter 时，旧口原行为逐字保留（含各自 null 语义：
  抛 IAE 的继续抛、清除的继续清）+ `@Deprecated`；fire 恒 **legacy 槽先、多播列表按注册序后**
  ——下游零改动，新代码一律走 add/remove（双轨为过渡期形态，收口留下个大版本）。
  **legacy 槽须保持强引用**：不得把既有强持口原地改成弱引用通道——旧调用方的匿名直传会静默失效
  （A5 Mentions 教训：旧名 `addMentionListener` 直接改弱引用表，库内演示页回显即中招）。

### 动作型单回调（单观察者）——setOnXxx，不属监听器族

「把一段行为外包给调用方」的语义（`setOnFinished`/`setOnCancel`/`setOnQuery`/`setOnSubmit` 等）
用 `setOnXxx`：不实现 add/remove、不进弱引用表——后设覆盖就是意图本身。

**存量登记**：AstShellPage 旧 `setOnPageChanged` 名为 setOn 实为事件类，A5 已补
`addPageChangeListener`/`removePageChangeListener` 归位、旧口保行为弃用；组合层另有事件语义的
setOn 口（`setOnCallChanged`/`setOnParamsChanged`/`setOnOrderChanged`/`setOnOrderClicked`/
`setOnDeviceClick` 等）未入 A5 范围，按单回调存量保留（是否迁移留后续批次评估）。
AstPagination `addPageChangeListener`/`removePageChangeListener` 名为 add 实为**强引用
ArrayList**（非 WeakListenerList；`add(null)` 无 IAE）——A5 前遗留形态，存量登记不迁移
（改弱引用会令既有匿名直传静默失效），**新代码勿学**：新监听口一律按本节
WeakListenerList + `add(null)` 抛 IAE。
**新组件不得再以 setOn 名承载事件。**

## 组合层规范（2026-09-30 建层钦定，所有组合层组件必须遵循）

组合层（`org.swelement.composite` 包）= 聚合组件层：把 ui 基础件组装成**场景级**
工作台（增删改查页 / 弹窗表单 / 筛选条 / 指标墙 / 主从视图 / 设备监控墙……），
与 ui/core/framework/chart 平级。先例与完整设计见
`docs/superpowers/specs/2026-09-30-composite-components-design.md`。

### 标识与依赖（两条硬约束，门禁断言）

1. **场景后缀词表封闭**：composite 包内 `Ast*` 组件类名必须以场景后缀
   **Page / Dialog / Bar / Board / View** 之一结尾——后缀即「场景聚合」的语言学
   标记，禁止引入第六个后缀（扩词表须评审修订本节）。非 `Ast` 前缀的契约类型
   （如 `DataLoader`）不占场景后缀，豁免；
2. **依赖单向**：composite → ui/core/framework/chart **只进不出**——基础层四包
   源码零 `import org.swelement.composite`（含静态 import）。反向依赖 = 分层
   破坏，宁可把能力下沉基础件也不许反向引用。

两条约束由 `tools/CompositeBoundaryCheck.java` 门禁断言（javac 编译到 out/、
run-checks 挂项、违规打印文件行号、退出码非 0 即红）。

### 新组合件检查单（建件即过，缺一不算完成）

- [ ] `selfCheck()` 全量断言（含所有状态对比度 AA，`java -ea` 下运行）并挂入
      build.bat / run-checks.bat 自检列表（门禁计数同步 bump）；
- [ ] 文档页 `docs/components/<name>.md`（示例代码会被 DocSnippetCheck 真编译，
      先写代码后写文档）；
- [ ] ComponentShowcase 演示节（「聚合组件」分类 + `demo.<name>.*` i18n 键
      **四份同源**：DEFAULTS + messages / messages_zh_CN / messages_en.properties，
      BATCH 键数组齐落断言）；
- [ ] `tools/CompositeBoundaryCheck` 通过（后缀词表 + 依赖单向两条均绿）。

### 组合层语义约定

- **场景生长而非布局重来**：纯四槽布局用 `AstListPage`（布局本职），CRUD 等
  场景通道生长在其子类（`AstCrudPage` 先例）——继承层级承载「本职 vs 场景」
  的边界，不复制布局代码；
- **不重造基础件**：组合层聚合 ui 件的能力（表格/表单/弹窗），不 fork 基础件
  行为；基础件缺能力时下沉到基础件再消费（如 `AstDynamicForm` UPLOAD 字段
  经 `AstUpload` 队列摘要 API 取数，而非组合层自算）；
- **契约类型轻量化**：非 UI 的数据契约（如 `DataLoader`）为接口 + 值对象，
  不带 Swing 依赖面（实现侧的线程/参数契约在 javadoc 钉死）。
