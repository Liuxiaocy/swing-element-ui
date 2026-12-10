# swing-element-ui 组件设计与开发规范

日期：2026-08-23（2026-12-07 结构性修订）
状态：**现行规范**，本项目唯一有效的开发规范
适用范围：本项目所有组件的新建、修改、重构，以及构建、测试、发布各环节

## 0. 文档定位与修订流程

### 0.1 各文档的角色

| 文档 | 角色 | 放什么 |
|---|---|---|
| 本文件 | 现行规范 | 只放规则：规则是什么，必要时附一句原因 |
| `docs/decision-log.md` | 决策记录 | 每条裁定的取舍理由，以及被取代的旧规则和延期事项 |
| `docs/superpowers/specs/`、`docs/superpowers/plans/` | 历史设计稿与计划 | 各批次的设计与实施计划，不代表现状 |
| `docs/deep-dive/` | 原理阐述 | 实现机制的剖析，本文件引用它作为依据 |
| `CONTRIBUTING.md` | 贡献流程 | 环境、验证步骤、提交规范 |

规则需要取舍理由或历史背景时，写到决策日志里，这里只链接过去。待办事项、现状盘点、已兑现的备案不写进本文件。

### 0.2 修订流程

1. 先在 `docs/decision-log.md` 新增一条记录：裁定了什么、取代了哪一条、为什么。
2. 再改本文件里对应的规则，并在 `CHANGELOG.md` 记一笔。
3. 被取代的设计文档在顶部加「已被取代」标注，正文不改。

### 0.3 生效标注

新规则带以下标注之一：

- **生效**：立即对所有新增和修改的代码执行。
- **迁移中**：方向已定，但配套的工具或存量整改还没完成。标注里写明落地之前怎么做、落地之后怎么做。

## 1. 质量优先级与设计原则

### 1.1 质量优先级

多项要求冲突时按下面的先后取舍（2026-12-07 裁定）：

1. **正确性与线程安全**：数据不错、不丢，不产生线程竞争。
2. **可访问性**：键盘可达，对比度达标，读屏软件能拿到语义。
3. **内容完整**：内容不被截断或遮挡。
4. **视觉一致**：颜色、间距、排版、动效走统一的令牌。
5. **性能**：在前四项满足的前提下优化。

对比度在第 2 级，内容显示在第 3 级。不得以牺牲靠前的要求为代价满足靠后的要求。

### 1.2 设计理念（2026-09-14 确立，所有新组件与改动必须遵循）

1. **以内容为中心**：控件退后、内容前置。控件（边框/底色/装饰）用最低视觉重量表达状态，不与内容争夺注意力。
2. **以空间连续为叙事**：转场解释层级关系（弹层从触发元素原点展开 = 层级来源），方向全库一致（展开朝宿主、退场回宿主）。
3. **以可中断为交互契约**：用户始终能抓住、反向、恢复——状态动画一律中断续接（`goTo`/`playTo`），循环动画走 `goLoop` + 周期边界停止；禁止闪回重播。
4. **以语义系统为视觉语言**：颜色（primary/danger…）、字体（三档字级）、图标（SF 风格笔画公式）、材质（阴影三态）都有明确语义，禁止脱离 token 的即兴色值。
5. **以可访问性为底线**：键盘可达（Tab/方向键/Space/Enter 全覆盖）、对比度达标（selfCheck 断言）、减少动态（`swelement.animation=false` 全局降级）、读屏软件能拿到角色、状态、动作和名称（见 §3.8）。

## 2. 分层与依赖

### 2.1 包分层与依赖方向

一个包只能引用下表「可以引用」一列里的包，反过来不行：

| 包 | 可以引用 | 内容 |
|---|---|---|
| `org.swelement.core` | 无 | 主题、动画、弹层、监听器容器等底层设施 |
| `org.swelement.chart` | core | 图表数据与算法 |
| `org.swelement.framework` | core | 组件基类、工具类、异步与节流 |
| `org.swelement.ui` | core、chart、framework | 基础组件 |
| `org.swelement.composite` | 以上全部 | 场景级聚合组件 |

- 基础四包（core、chart、framework、ui）不得引用 `composite`；`framework` 不得引用 `ui`。
- 需要下层包不具备的能力时，把能力下沉到下层包，不做反向引用。
- 存量例外，不得再增加（2026-12-07 登记）：
  - `framework` 里的测试与基准工具 `BenchRunner`、`MemoryProbe`、`UiLargeBench` 引用 `ui`；
  - `framework` 的 `AstBindings` 引用 `ui` 包的 `FormValueProvider` 接口；
  - 已废弃的薄别名 `ui.AstListPage` 继承 `composite.AstListPage`，下个主版本删除。

依赖方向由门禁 `tools/LayerBoundaryCheck.java` 断言，范围是全部五个包的产品代码（含全限定名的内联引用；注释和字符串里的提及不算）。引用五个分层包之外的任何 `org.swelement.*`（如 `demo`、`agent`）同样算违规——它们不进产品 jar，产品代码引用它们在运行期必然出错。例外登记在工具的 `EXCEPTIONS` 里，例外消失后要从这里和那里一起删掉，否则门禁报 stale。

### 2.2 零第三方依赖

运行时只用 JDK 标准库，不引入任何外部 jar。JUnit 只在测试期使用。需要第三方能力时，在标准库上自己实现。

### 2.3 组合层规范（2026-09-30 建层钦定，所有组合层组件必须遵循）

组合层（`org.swelement.composite` 包）= 聚合组件层：把 ui 基础件组装成**场景级**
工作台（增删改查页 / 弹窗表单 / 筛选条 / 指标墙 / 主从视图 / 设备监控墙……），
与 ui/core/framework/chart 平级。先例与完整设计见
`docs/superpowers/specs/2026-09-30-composite-components-design.md`。

#### 标识与依赖（两条硬约束，门禁断言）

1. **场景后缀词表封闭**：composite 包内 `Ast*` 组件类名必须以场景后缀
   **Page / Dialog / Bar / Board / View** 之一结尾——后缀即「场景聚合」的语言学
   标记，禁止引入第六个后缀（扩词表须评审修订本节）。非 `Ast` 前缀的契约类型
   （如 `DataLoader`）不占场景后缀，豁免；
2. **依赖单向**：composite → ui/core/framework/chart **只进不出**——基础层四包
   源码零 `import org.swelement.composite`（含静态 import）。反向依赖 = 分层
   破坏，宁可把能力下沉基础件也不许反向引用。

两条约束由 `tools/LayerBoundaryCheck.java` 门禁断言（javac 编译到 out/、
run-checks 挂项、违规打印文件行号、退出码非 0 即红）。

#### 新组合件检查单（建件即过，缺一不算完成）

- [ ] 检查全量断言（含所有状态对比度，`java -ea` 下运行）并挂进门禁清单（见 §12.4）；
- [ ] 文档页 `docs/components/<name>.md`（示例代码会被 DocSnippetCheck 真编译，
      先写代码后写文档）；
- [ ] ComponentShowcase 演示节（「聚合组件」分类 + `demo.<name>.*` 文案键，语言包同步见 §11）；
- [ ] `tools/LayerBoundaryCheck` 通过（后缀词表 + 依赖方向两条均绿）。

#### 组合层语义约定

- **场景生长而非布局重来**：纯四槽布局用 `AstListPage`（布局本职），CRUD 等
  场景通道生长在其子类（`AstCrudPage` 先例）——继承层级承载「本职 vs 场景」
  的边界，不复制布局代码；
- **不重造基础件**：组合层聚合 ui 件的能力（表格/表单/弹窗），不 fork 基础件
  行为；基础件缺能力时下沉到基础件再消费（如 `AstDynamicForm` UPLOAD 字段
  经 `AstUpload` 队列摘要 API 取数，而非组合层自算）；
- **契约类型轻量化**：非 UI 的数据契约（如 `DataLoader`）为接口 + 值对象，
  不带 Swing 依赖面（实现侧的线程/参数契约在 javadoc 钉死）。

## 3. 可访问性与对比度

### 3.1 键盘可达

交互组件必须能用键盘完成全部操作：Tab 进入，方向键移动，Space 或 Enter 激活，Esc 关闭弹层。自检用 `assertKeyboardAccessible` 断言。

### 3.2 文字对比度要求

**启用状态下，文字颜色与背景色的对比度必须满足 WCAG 2.1 AA 级（≥ 4.5:1）。**

适用状态包括但不限于：
- 默认、hover、active、focus
- disabled（按 3:1，见下文）
- loading
- plain、text、round、circle
- 尺寸变化（large/default/small）
- 任意组合状态

**禁用态（2026-12-07 裁定）**：禁用态的文字和图标按对底 ≥ 3:1 执行，不按 4.5:1 断言。WCAG 1.4.3 豁免非活动组件，这里取 3:1 是为了让禁用内容仍然可读，同时与启用态有区分。禁用墨只能取 `theme().getTextDisabled()`，不得手写色值，也不得由各组件自行派生。loading 不算禁用态，仍按 4.5:1。

**生效**（批次二 · 6 落地，见决策日志 2026-12-09 条目）：浅色主题 `getTextDisabled()` 为 `#86898F`（由 `#C0C4CC` 经 `ensureContrast(..., FILL_BLANK, 3.3f)` 派生，覆盖全部浅色禁用底面 ≥ 3:1），暗色主题为 `#8D9095`（覆盖全部暗色状态面 ≥ 3:1）。内嵌 Swing `JTextComponent` 的组件必须在构造器与 `onThemeUpdated` 中同步设置 `setDisabledTextColor(theme().getTextDisabled())`，避免禁用态落回 LAF 默认色。

### 3.3 工具方法

项目已内置对比度工具，所有组件必须使用：

```java
// 断言对比度（java -ea 时生效，不满足抛 AssertionError）
ElementTheme.assertContrast(fgColor, bgColor, "component-state description");

// 计算相对亮度（WCAG 标准，范围 [0,1]）
float lum = ElementTheme.luminance(color);

// 自动选择对比度足够的文字色（WHITE / TEXT_MAIN #303133 / BLACK）
Color textColor = ElementTheme.pickTextColorForBg(bgColor);
```

**pickTextColorForBg 全库单源**：基类 `AstAbstractComponent.pickTextColorForBg` 和各组件一律委托 `ElementTheme.pickTextColorForBg`（白、textPrimary、黑三候选），不另写候选表。

### 3.4 对比度设计原则

1. **浅色背景配深色文字**：plain 模式、text 按钮 hover 背景等浅色背景，文字必须使用深色版本（如 `#606266` 或各 type 的深色变体），禁止使用白色或浅色文字。
2. **深色背景配浅色文字**：实心彩色按钮等深色/彩色背景，可使用白色文字，但需验证对比度。
3. **半透明状态**：loading 等半透明状态，优先使用正常颜色降透明度，而非切换到低对比度的灰色。
4. **禁止"灰色文字+浅灰/浅蓝背景"组合**：disabled 状态禁止使用 `#C0C4CC` 文字配 `#A0CFFF`/`#F5F7FA` 背景（对比度仅 ~2:1）。

### 3.5 各 type 深色文字参考（plain 模式用）

在浅色背景上确保 ≥ 4.5:1 对比度的各 type 深色文字。**禁止组件直写这些字面值**：
深色变体必须经 `Theme` 派生（见 §4.1），组件按语义取 token——主色系已入 map token，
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

### 3.6 对比度例外（2026-11-28 用户裁定「统一提亮」修订）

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

### 3.7 非文字对比度（WCAG 1.4.11，≥ 3:1，Wave3 起生效）

「理解/操作组件所需的图形与边界」属 1.4.11 适用面，对相邻色**任何状态下 ≥ 3:1**（双主题）：

- **交互控件边界**：输入框/选择器/色块等默认描边、复选/单选（含按钮样式）未选环、分段外框；
- **状态指示图形**：选中/开关/步骤/徽点等状态载体（含选中底对页面底）；
- **滑轨与把手**：滑块轨道、进度底槽、滚动条 thumb、拖拽把手——操作范围的图形载体。

**豁免**（对照 Wave3 普查 E 族先例裁定）：纯装饰图形（表格行分隔线、图表网格/轴、
浮层边框、容器装饰边等——识别由内容/布局/阴影承载）与 inactive 组件（禁用态，
WCAG 明示豁免；库内按「淡出仍可辨」处理，如 AstTriStateCheckBox 禁用描边 borderBase）。
按钮样式 Checkbox/Radio 选中实心态属 §3.6 家族既有例外（W3-T4 裁定保留，防未来评审误判）。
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

### 3.8 语义无障碍（2026-12-07 新增；2026-12-09 批次三 · 3a 基类落地、3b 展示件角色落地）

对比度只是无障碍的一部分。读屏软件还需要知道每个组件是什么、处于什么状态、能做什么。

- **上下文**：`AstAbstractComponent` 覆写 `getAccessibleContext()` 惰性创建 `AccessibleAstComponent`。**组件禁止再自覆写 `getAccessibleContext()`**——JDK 8 的 `JComponent` 并未覆写它（继承 `Component` 的字段直返 null），旧覆写会遮蔽基类的角色/名称/动作/状态通道。
- **角色**：覆写 `protected accessibleRole()` 钩子（基类默认 PANEL）。按钮、复选框、单选、页签、菜单项等交互组件声明对应角色（映射表钉在 `AccessibilityContractTest`）。JDK 8 无 SWITCH 角色，开关用 TOGGLE_BUTTON。
- **状态**：`AstInteractiveComponent` 的 StateSet 自动补 pressing→PRESSED、selected→`selectedAccessibleState()`（默认 SELECTED，勾选族覆写 CHECKED）；ENABLED/FOCUSED 由 Swing 自动维护。
- **动作**：交互组件的 `AccessibleAction` 由基类提供：count=1、描述 `a11y.action.activate`、执行等价 `doClick()`。
- **名称**：有可见文字的控件，无障碍名称与文字一致——覆写 `accessibleName()` 钩子或走 `setAccessibleName` 写点（显式值优先于钩子；写点每次读上下文都回写的旧模式禁止，见 `AstChart` 教训）。没有文字的控件（图标按钮、纯图标步进/分页箭头）必须显式设置名称。选中/开关态不进名称（经 CHECKED 暴露）；三态半选无对应 AccessibleState，保留 `a11y.partial` 名称后缀。
- 测试断言角色非空、交互组件至少有一个动作（JUnit：`AccessibilityContractTest` / `AccessibilityInnerRowTest`；存量 `selfCheck` 冻结，见 §12）。NVDA 人工验收清单见 `docs/testing/nvda-checklist.md`。

全库组件级自覆写已清零（2026-12-09 批次三 · 3b），角色一律经 `accessibleRole()` 钩子声明。
3b 范围（已完成）：展示/composite 件的具体角色已按族声明（LABEL、SEPARATOR、ICON、
PROGRESS_BAR、TABLE、PAGE_TAB_LIST、LIST、ALERT、TOOL_TIP、CANVAS、STATUS_BAR、TEXT、
COLOR_CHOOSER、MENU——映射表钉在 `AccessibilityContractTest`）；composite 页面容器与布局
容器为有意 PANEL 零声明（基类默认即 PANEL，经「非 PANEL 白名单」断言钉住，见
`docs/superpowers/specs/2026-12-09-accessibility-3b-design.md` §4）。

### 3.9 减少动态

提供全局降级：系统属性 `swelement.animation=false` 或 `Animator.setAnimationsEnabled(false)` 让动画直接跳到终值。新增动画必须经 `Animator`，以受这个开关控制。

## 4. 设计令牌：颜色、间距、排版、动效

颜色、间距、字号、动画时长一律取 `Theme` 令牌，不写字面值。

### 4.1 主题色板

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
theme().getTextDisabled()     // #86898F（light）/ #8D9095（dark）——禁用墨唯一来源，对底 ≥3:1（见 §3.2）
theme().getBorderBase()       // #DCDFE6；浅边框 getBorderLight()=#E4E7ED
theme().getFillBlank()        // #FFFFFF；浅灰填充 getFillBase()=#F5F7FA
theme().getRadiusBase()       // 4
theme().getFontBase()         // 14px；小档 getFontSmall()/大档 getFontLarge()
// map 派生层（主色变体，组件禁止直写 #ECF5FF/#C6E2FF/#1d6fb5 字面值）：
theme().getPrimaryFillTint()  // light=#ECF5FF / dark=α18 主色（选中底、淡染面）
theme().getPrimaryBorderTint()// light=#C6E2FF / dark=fillBase 合成淡染（hover 描边）
theme().getPrimaryTextDeep()  // light=#1d6fb5 / dark=ensureContrast（主色深文字）
```

### 4.2 颜色插值

动画过渡使用 `ElementTheme.lerp()`：

```java
Color c = ElementTheme.lerp(colorA, colorB, progress); // progress 0~1
```

### 4.3 间距与排版 token（2026-09-15 增，设计原则落地轮 T1）

落地接口：`org.swelement.core.theme.Theme` default 方法（间距取值全主题统一，不随明暗/mac 风格变化）。

#### 间距 token 语义表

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

#### 三层架构（2026-09-16 增，spacing-semantic T1；方法论：design-tokens-structure + spacing-scale）

间距 token 分三层，引用方向单向向下：

| 层 | 承载 | 内容 | 消费方 |
|---|---|---|---|
| **尺码层**（primitive，原始值族） | `Theme` default 方法 | `getSpaceXs/Sm/Md/Lg/Xl/Xxl`：上下文无关的 4/8pt 栅格取值（T 恤命名只表达"尺码"，不表达用途） | 仅语义层引用；例外场景须说明理由 |
| **语义层**（semantic，用途命名） | `Theme` default 方法 | `getSpaceInline()`（组内元素间距）→ Sm、`getSpaceElement()`（组件内边距基准）→ Md、`getSpaceGroup()`（组间间距）→ Lg、`getSpaceSection()`（区块间距）→ Xxl——**只引用尺码层** | **组件消费的主入口** |
| **组件级**（component） | 组件内常量 + 注释 | 复杂组件的局部间距（引用语义层派生）；暂不设独立 `Theme` 方法，待出现跨组件复用需求再提升 | 组件自身 |

- 语义层映射关系（而非像素值）由 ThemeManager selfCheck 断言：`Inline==Sm`、`Element==Md`、`Group==Lg`、`Section==Xxl`，全主题统一继承、不得覆写。
- 语义名用用途命名，**不得泄露视觉信息**：`getSpaceGroup` 合法，`getSpace24px`/`getSpaceMedium` 式命名非法。
- 尺码层的 T 恤命名属"尺码层"记号（spacing-scale 方法论），不是语义：`sm` 不意味着"应该小"，只标记栅格第 2 档。

#### 间距反模式表

| 反模式 | 为什么错 | 正确做法 |
|---|---|---|
| 组件直接用尺码层（`getSpaceMd()` 当内边距） | 组件耦合到"档位"而非"用途"，换主题/调档时无法按用途重映射；存量试点（AstForm/AstCard/AstMenu，T3 写入）已迁移，新代码禁止 | 用语义层 `getSpaceElement()` |
| 语义引用语义（如 `getSpaceGroup()` 返回 `getSpaceInline()`） | 引用链成环或串长后，改一处档位会级联不可控 | 语义层只引用尺码层 |
| 语义名泄露视觉信息（`getSpace24px`、`getSpaceMedium`） | 视觉信息变了名字就撒谎，用途命名永不撒谎 | 用途命名（inline/element/group/section） |
| 魔法数字间距（`13`、`7`、`42` 等栅格外字面量） | 绕过 token 体系，间距层级失去信息架构含义 | 取语义层 token；确无对应用途时取尺码层并注释说明 |

#### 间距使用规则

1. **新组件一律优先语义层**（`getSpaceInline/Element/Group/Section`），按"用途"对号入座：紧邻元素用 inline、组件内边距用 element、组与组之间用 group、区块之间用 section。
2. **尺码层仅在语义层无对应用途时使用**（如 AstForm 错误行的"紧凑提示间距"用 xs），且必须在代码注释说明该用途语义，作为未来语义层扩充的候补清单。
3. 层级缩进（如菜单子项缩进）是结构关系而非间距，语义层不强行收编；暂以尺码层 + javadoc 备注承载，出现第二个消费方时再考虑 `getSpaceIndent()`。

#### 邻近法则（间距即信息架构）

1. **组内间距 ≤ 组间间距的 50%**。彼此靠近的元素被感知为同一组，间距的层级差异本身就是信息架构。token 体系下的标准层级：组内 `sm`(8) / 组间 `lg`(24)（8 ≤ 24×50% ✓）/ 区块分隔 `xxl`(48)（24 ≤ 48×50% ✓）。若所有间距相等，用户将无法判断"哪些信息是一起的"。
2. **栏间距 > 行间距 > 字间距**。段落/组之间的距离必须大于行距，行距必须大于字距，形成从宏观到微观递减的清晰节奏；禁止倒挂（如行距大于组间距）。
3. **优先用留白分组，而非分割线**；留白量与信息密度匹配——内容密集处克制，内容稀疏处慷慨，不是越大越好。

#### 排版预设

| 预设 | 派生 | 使用场景 | 字重约定 |
|---|---|---|---|
| `getFontTitle()` | `getFontLarge()`（18 档） | 页面主标题、弹窗主标题 | 跟随 large 档本色（Element 系 PLAIN / Mac 系 BOLD） |
| `getFontSubtitle()` | `getFontBase()` 加粗（16 档） | 区块标题、卡片标题、表单分组标题 | BOLD |
| `getFontBody()` | `getFontBase()`（16 档） | 正文、输入控件文字、列表行 | PLAIN |
| `getFontCaption()` | `getFontSmall()`（14 档） | 辅助说明、时间戳、占位提示 | PLAIN |

- 字号来源唯一：预设一律从三档（14/16/18）派生，禁止引入第四档字号。
- 强调层级靠字重而非新字号：需要区块级强调用 `getFontSubtitle()`，禁止在正文上就地 `deriveFont(Font.BOLD)` 造成字重语义漂移。

#### 新组件硬规则

- **禁止魔法常量间距**：新组件的 padding/gap/margin 一律取间距语义 token（`ThemeManager.getCurrent().getSpaceInline()/getSpaceElement()/getSpaceGroup()/getSpaceSection()`，用途对号见上表；尺码层仅限语义层无对应用途时使用并说明），禁止 13、7、42 这类栅格外字面量；同一组件禁止不对称 padding（如 16/17）。
- 排版同理：文字一律从四个排版预设中选取，禁止手动组合字号与字重。
- 存量组件的魔法常量在改动时逐步 token 化（T3 起以 AstForm/AstCard/AstMenu 为样板，验证后全库推广）。

### 4.4 动画系统：Animator 使用

- 所有动画使用 `Animator`（封装 `javax.swing.Timer`，16ms 帧间隔）
- 标准时长走 `Theme` 动效 token：hover/active 等瞬态 `getAnimFast()`=150ms，标准状态过渡 `getAnimBase()`=220ms，弹层/展开类 `getAnimSlow()`=300ms；loading 循环按组件语义设定（如 800ms/圈）
- 缓动函数：交互用 `Easing::easeInOut`，循环加载用 `Easing::linear`
- 每个动画状态独立一个 Animator 实例

### 4.5 动画状态模式

交互组件统一使用 `0~1` float 进度字段：

```java
private float hover, active; // 0=未激活, 1=完全激活
private final Animator hoverAnim = new Animator(200, Easing::easeInOut, v -> { hover = v; repaint(); });
```

鼠标事件启停动画，`paintComponent` 按进度插值。

### 4.6 动效规范

| 维度 | 约定 |
|---|---|
| 时长 | 以 `Theme` 动效 token 为唯一口径：hover/press 等瞬态 `getAnimFast()`=150ms；focus/selected/标准过渡 `getAnimBase()`=220ms；弹层/下拉/展开 `getAnimSlow()`=300ms（Dialog/Drawer 亦取 slow 档） |
| 曲线 | 进场 easeOut / Easing.spring（临界阻尼）；退场 easeIn；循环 linear |
| 可中断 | 新代码的状态动画必须支持中途反向续接（`AnimationManager.start/stop` 已基于 `Animator.playTo`）；存量 anim.go 直驱调用点的迁移分期进行（Phase B backlog）；禁止新增闪回重播 |
| 帧节拍 | 所有动画统一走 AnimationClock 共享时钟，禁止组件私建 `javax.swing.Timer` 做动画 |
| 降级 | 全局开关：系统属性 `swelement.animation=false` 或 `Animator.setAnimationsEnabled(false)`，动画跳终值 |
| 资源 | 弹层动画用快照合成（规划中 O2），禁止逐帧改布局属性；阴影一律预烘焙缓存 |
| 对比度 | hover/press 不得降低文字对比度；WCAG AA（≥4.5:1）恒成立，selfCheck 必须断言 |

## 5. 绘制与布局

### 5.1 基类与基本要求

组件按类型继承框架基类，不直接继承 `JComponent`、`JPanel` 或 `JButton`：

| 基类 | 用于 | 已有能力 |
|---|---|---|
| `AstAbstractComponent` | 顶层基类 | 主题与语言变更的自动接入和刷新、动画生命周期、抗锯齿 `Graphics2D`、通用绘制辅助 |
| `AstInteractiveComponent` | 按钮、开关、输入等可交互组件 | 悬停、按下、聚焦三种状态的动画，`doClick()`，键盘激活，焦点环 |
| `AstDisplayComponent` | 标签、进度等只读展示组件 | 不装交互监听，不注册状态动画 |
| `AstContainerComponent` | 卡片、面板等容器 | 圆角配置与标准容器绘制（底色填充加边框描边） |

绘制的基本要求：

- 覆盖 `paintComponent(Graphics g)`，使用 `Graphics2D`
- 开启抗锯齿：`g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)`
- 关闭默认绘制：`setOpaque(false)`、`setContentAreaFilled(false)`、`setFocusPainted(false)`
- 使用 `Graphics2D.create()` 创建副本，操作完成后 `dispose()`

### 5.2 尺寸计算

- 覆盖 `getPreferredSize()`，根据内容（文字、图标、内边距）计算
- 内边距按尺寸档位变化，禁止硬编码固定宽高
- circle 模式返回正方形

### 5.3 描边像素居中（2026-11-27 增，AstTag 修复先例）

- 抗锯齿画笔下画 1px 描边，形状必须取 .5 偏移：`RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, arc, arc)` + `BasicStroke(1f)`。
- 整像素坐标（`Graphics.drawRoundRect(0, 0, w - 1, h - 1, …)`）会让描边骑在像素边界上：左/上边缘一半落在组件外（单列半浓）、右/下摊成两列且末行/列半透明——四边不均匀。
- 把 `Arc2D` 用 `Path2D.append(arc, true)` 接进同一路径时注意：**`Arc2D` 的路径迭代自止角向起角遍历**（与 start→extent 的角度方向相反），连接线会先落到弧的另一端——首版撤销图标因此多出一条竖弦和一条斜线、丢掉底横杆。需要与前后线段相接时把弧**单独成一笔**（几何与遍历方向无关），接点处两段切线共线即无缝。

### 5.4 焦点/高亮只变色不变宽（2026-11-27 增，输入家族修复先例）

- 输入家族（Input/TextArea/FloatField/Select/Cascader/TreeSelect）聚焦或展开时描边宽度**恒 1px**，仅颜色自 controlBorder 插值到 focusInk；不叠加更粗的描边或半透明光环——线宽突变会让控件在点击瞬间「变粗」。
- text/link 型按钮平时无边框，聚焦时另画的 1px 焦点描边是其唯一焦点载体（与外缘形状同一条像素居中线）。

### 5.5 文字带 ≥ 字体行高（2026-11-27 增，AstInput 修复先例）

- 内嵌文本组件只在「边框 insets 之外的文字带」内绘制，且自带上沿起排：文字带高 = 组件高 − 上下 insets，必须 ≥ `getFontMetrics(字体).getHeight()`，否则下伸部（g/j/p/q/y）被带底裁掉。
- 上下 insets 由档位高度与字体行高派生（余量均分即垂直居中，`AstInput.textBandInsets` 先例），**不得写死像素值**——字体随主题/平台变化时定值必然失配；主题切换须重算。

### 5.6 文档监听里不可读光标位置（2026-11-27 增，AstMentions 修复先例）

- `AbstractDocument` 按「后注册先通知」派发 DocumentListener：组件自己的监听器**先于** Swing 的 caret 处理器被调用，此时 `getCaretPosition()` 仍是编辑前的值——直接读会每次按键慢一拍。
- 在 `insertUpdate` / `removeUpdate` 里需要光标时用事件推导：插入后 = `offset + length`，删除后 = `offset`；该回调内触发的任何连带重算同样不得回读 caret。只走 `setText` 的自检测不到这条路径，须按「只改文档 → 事后移 caret」复现真实键入时序。

### 5.7 内容显示硬规则

优先级见 §1.1：内容完整高于布局便利和视觉一致。

**任何状态下内容不得被截断或遮挡**：
- 文本空间不足时用省略号截断 + tooltip 提供完整内容，禁止硬裁剪半个字；
- 文本与可点击附件（关闭 ×/箭头）之间必须有几何契约（预留边距，selfCheck 断言无交叠）；
- 组件首选高度必须容纳全部内容行（含 descender），面板分区高度计算含 padding；
- 点击命中区与绘制区必须一致；弹层快照动画期间点击不得被误关（已落地：几何判定豁免），也不得被吞（已落地：AnimatedPopup 在壳上把快照期的 PRESSED/RELEASED/CLICKED 按坐标透传给 content 子树中"假如 content 可见"的最深组件，开/关动画均覆盖，selfCheck 断言快照期点击一次命中）。

### 5.8 确定性四律（2026-09-21 增，布局体系）

> 完整设计见 `docs/superpowers/specs/2026-09-21-layout-system-design.md`。

1. **间距唯一定义**：布局类 API 的 gap/spacing 参数只接受 `Space` 枚举（XS..XXL → 4/8/16/24/32/48），不接受任意像素。任何两屏的间距语言必然一致。
2. **尺寸唯一定义**：`SizeTier` 枚举与 `Theme.getControlHeight(SizeTier)` 是控件高度唯一来源（40/32/28，全主题唯一）；同档同行控件中心线必然对齐。
3. **默认值即推荐值**：布局组件零参构造 = 规范正确布局（AstRow 默认 gap=SM(8)（语义 inline 档）且垂直居中；AstColumn 默认 gap=MD(16)（语义 element 档）且水平靠左）。不写参数就是对的；写了参数也只有 6 档可选。
4. **preferredSize 契约**：布局原语（AstRow/AstColumn/AstGrid）永不压缩子组件低于其 preferredSize（minimum=preferred），拉伸只发生在显式 FILL/FILL_WIDTH 声明。布局原语内部处理 maximumSize/alignmentX，业务代码不得再手写 setAlignmentX/setMaximumSize 防御。

新组件硬规则补充：布局类新组件间距参数一律 `Space` 枚举；尺寸档位一律 `setSize(SizeTier)`（枚举版为推荐入口，旧 int 版兼容保留）。

### 5.9 阴影

- 新组件禁止自绘阴影。弹层类直接经 `AnimatedPopup`（自动获得 `PopupShadow` 预烘焙阴影），容器卡片类复用 `AstCard` 的 `Shadow` 枚举。
- 改任何阴影参数都会改渲染像素，必须走视觉评审。
- 卡片阴影透明度只取 `Theme.getShadowAlphaSm()`（常态）和 `Theme.getShadowAlphaMd()`（悬停）。弹层阴影的参数在 `PopupShadow` 里，不经 `Theme` 令牌。

## 6. 线程模型（2026-12-07 新增，生效）

Swing 是单线程的工具包：组件的状态只能在事件派发线程（EDT）上读写。本库对此的约定如下。

### 6.1 组件

- 组件实例的所有方法都在 EDT 上调用。上屏之前的构造和初始化可以在主线程做，这是 Swing 的通行惯例。
- 事件回调在触发它的线程上同步执行，也就是 EDT。库内不得擅自把回调改成异步，javadoc 另有说明的除外。

### 6.2 进程级管理器

`ThemeManager` 和 `AstMessages` 的设计目标是可以在任意线程调用。

`ThemeManager.setCurrent`、`setDensity` 和 `AstMessages.setLocale` 走同一条规则（`org.swelement.core.GlobalSwitch`）：

- 调用线程是 EDT，或者没有窗口正在显示（离屏自检、报表导出、渲染工具）：切换在调用线程上同步执行。
- 有窗口正在显示而从别的线程调用：整个切换投递到 EDT，调用立即返回、稍后才生效，并每个入口每个进程告警一次（带调用位置）。
  「有没有窗口显示」看 `Window.getWindows()` 里有没有 `isShowing()` 的窗口，任何 `Window` 都算。
- 参数校验留在调用线程上（`null`、未注册的主题照旧抛）；「与当前值相同则不切换」和旧值的捕获在真正执行时判断。
- 投递之后、EDT 执行之前的读取拿到的是旧值；要「切完再继续」就把切换放进 `invokeAndWait`。
- `getCurrent`、`getDensity`、`getLocale`、`AstMessages.get` 可在任意线程调用，读到的一定是某一次完整切换之前或之后的值。

### 6.3 耗时操作

- EDT 上禁止阻塞等待和耗时计算。后台取数、导出、大计算用 `AsyncTasks`，高频事件用 `Debouncer` 或 `Throttler`。
- 耗时随数据量增长的接口要在 javadoc 里标明，例如十万行级别的表格数据设置。

## 7. 生命周期与资源（2026-12-07 新增，生效）

### 7.1 四个阶段

| 阶段 | 组件做什么 |
|---|---|
| 构造 | 向 `ThemeManager`、`AstMessages` 注册监听，表示需要刷新 |
| `addNotify` | 进入组件树时重新挂上监听；已 `dispose()` 的组件不重挂 |
| `removeNotify` | 离开组件树时摘掉监听，停掉动画 |
| `dispose()` | 终局。注销监听、释放资源，之后不可再使用 |

基类 `AstAbstractComponent` 实现了这四个阶段。持有定时器、弹层、后台任务的组件覆盖 `onDispose()` 做清理。使用方丢弃不再使用的组件时调用 `dispose()`。

### 7.2 周期任务

新增任何 `javax.swing.Timer` 循环或 `Animator.goLoop` 常驻动画，必须二选一（2026-09-29 起）：

- **自熄**：到达目标或宿主隐藏时自停。范本是 `AstChart.tipMoveTimer`，位移到达即 `stop()`，`tipLayer` 不显示时也 `stop()`。
- **可见性门控**：经 `AnimationManager.register` 创建的动画已按宿主是否显示统一门控。独立的 Swing Timer 照 `AstCarousel` autoplay 的做法挂 `HierarchyListener`，隐藏时停表，重新显示时按语义位重启。

每个周期任务的自检必须附停点断言：隐藏或结束后 `isRunning()==false`，重新显示后恢复。否则组件在隐藏的页面上常驻空转，空闲 CPU 永不回收。

### 7.3 弹层

- 显示弹层一律用 `AnimatedPopup.show(...)`。关闭用 `setVisible(false)`，或让它随宿主滚动、关闭自动回收。
- 判断弹层是否在显示用 `getParent() != null`。

### 7.4 检查代码的清理

自检和测试里创建的窗口、定时器、弹层必须在 `finally` 里清理：`frame.dispose()`、停定时器、关弹层。否则 AWT 事件线程不退出，门禁会挂起而不是报错。

## 8. 监听器注册规范（2026-12-07 修订，取代 2026-11-08 的 A5 规则）

回调 API 分两族，命名与语义不得混用。判断口诀：**多模块都想收到的是事件（add/remove）；组件只请一个执行者的是动作（setOnXxx）**。

### 8.1 事件类（多观察者）：add/remove 成对，强引用

```java
/** 注册监听。传 null 抛 IllegalArgumentException。 */
public void addXxxListener(XxxListener l);
/** 注销监听。传 null 或未注册的监听器时什么也不做。 */
public void removeXxxListener(XxxListener l);
```

- **组件级事件一律用 `org.swelement.core.ListenerList`**（强引用、按实例查重、快照迭代）。监听器由组件持有，组件被回收时一起回收。不得退回用单个字段保存回调：第二次注册会顶掉第一次，也无法注销。
- **传 null**：`add(null)` 抛 `IllegalArgumentException`；`remove(null)` 和 `remove(未注册的监听器)` 什么也不做。
- **存量注册口保持各自的 null 口径**（2026-12-07 之前已有的注册口）：文档写「null 忽略」的继续忽略，写「抛 `IllegalArgumentException`」的继续抛。上一条只约束新增注册口。
- **广播**：取 `snapshot()` 后简单循环调用，不逐个捕获异常。监听器是使用方自己的代码，异常应当沿着调用栈冒出来。隔离异常并记录类名的做法只用于进程级广播，见 §8.2。
- **可变负载**（`int[]`、`List` 等需要防御拷贝的类型）给每个监听器各自新建一份，防止监听器之间互相篡改。
- **使用方的义务**：短命对象监听长命组件时（例如对话框监听单例表格），在销毁时调用 `remove`。这与原生 Swing 相同。

**为什么用强引用**：`input.addChangeListener(text -> refresh(text))` 这样的匿名写法最自然。弱引用会让它在垃圾回收之后静默失效，而且取决于回收时机，开发机正常，生产环境跑久了才坏。

### 8.2 弱引用只用于进程级注册表

组件在构造时就向 `ThemeManager`、`AstMessages` 注册监听。这两个注册表是静态的，与进程同寿。如果持强引用，从未上屏也从未 `dispose()` 的组件永远不会被回收。所以只有它们用 `WeakListenerList`，其余场合不得新用。进程级广播取快照逐个调用，并隔离异常、记录抛异常的类名。其它形式的进程级弱引用表遵守同一条，例如 `HoverRelay` 的悬停接力登记：注册表对宿主、对回调都只留弱引用，回调必须另有一个随持有者生灭的强引用。登记方不能保证调用方会持有回调时，由登记方把回调挂到持有者身上（`HoverRelay.track` 挂到宿主的 client property）。被持有的回调不会自行消失，覆盖注册或注销时必须显式摘掉旧回调。

### 8.3 动作型单回调（单观察者）：setOnXxx

「把一段行为外包给调用方」的语义（`setOnFinished`、`setOnCancel`、`setOnQuery`、`setOnSubmit` 等）用 `setOnXxx`：不提供 add/remove，后设置的覆盖先设置的。新组件不得用 `setOn` 的名字承载事件语义。

### 8.4 回调类型

- 优先用 Java 标准函数式接口（`Consumer`、`BiConsumer`、`Runnable`、`IntConsumer`）或 Swing 标准监听器（`ActionListener`、`ChangeListener`）。
- 回调里需要事件源、旧值等信息时，定义带 `getSource()` 的事件对象，不为单一回调新增单方法接口。
- 需要携带结构化负载的（如图表数据变更）可以用自定义接口。

### 8.5 已废弃的单槽接口

早期用 `setXxxListener` 注册单个回调的接口保留原行为，标 `@Deprecated`，废弃规则见 §9.3。这些旧接口持强引用。新代码一律用 add/remove。

## 9. API 设计约定

### 9.1 开关命名族裁定（2026-09-29 复审钦定；二轮检验补第三族）

布尔开关 setter 三族并存，按语义选定（新组件禁止再混用）：
- **`setShowXxx(boolean)`**——显示性/内容性开关：控制某块 UI 是否渲染（`setShowText`/`setShowHeaders`/`setShowGuideLines`/`setShowMr`/`setShowSuggestionsOnFocus`）。
- **`setXxxEnabled(boolean)`**——行为能力开关：控制交互能力是否可用（`setDragEnabled`/`setSpinEnabled`/`setBrushEnabled`/`setDismissOnOutsideClick` 类）。
- **`setXxx(boolean)`（样式性，二轮检验 2026-09-29 补族）**——改变既有内容的呈现样式，既不增删内容块也不增删交互（`setStripe` 斑马纹/`setBordered` 类）。
判断口诀：关掉后"少一块内容"走 Show，关掉后"少一种交互"走 Enabled，关掉后"内容仍在、样式变了"直接 setXxx。
**特例登记**：`setHighlightOnHover`——语义是行为性（关掉停 hover 追踪=少一种交互反馈，按口诀应名 setHoverHighlightEnabled），但"触发条件后缀"写法在 Swing 生态惯见（setHighlightOnFocus 类），特批保留原名，登记为下轮大版本更名候选（改名成本＞收益，二轮检验裁定）。

### 9.2 null 与异常

- 必填参数为 null 时抛 `IllegalArgumentException`，消息里带参数名。
- 构造器里的校验失败用基类的 `failConstruction` 抛，不直接 `new IllegalArgumentException`（2026-12-08 起）：
  基类构造器先登记主题、语言监听，再跑子类构造体，直接抛会把构造了一半的对象留在注册表里。校验直接写在
  构造器里，用 `throw failConstruction(message)`；校验写在 setter 或辅助方法里、构造器只是调用它，就在调用处写
  `try { … } catch (RuntimeException e) { throw failConstruction(e); }`——先摘监听，再把异常原样抛出。
  异常在 `this(…)` 的实参表达式里抛出的不用改：那时基类构造器还没跑，对象还没登记。
  `AstAbstractComponentTest` 对全部后代类的带参公共构造器做普查。
- 可选属性的 setter 接受 null，表示恢复默认值，javadoc 必须写明。
- javadoc 里标注「永不抛」的方法在任何启动参数下都不抛异常，开了 `-ea` 也一样。

### 9.3 兼容性与废弃

- 版本号按语义化版本：兼容的新增升次版本号，破坏兼容才升主版本号。公共方法的删除和签名更改只在主版本号里做。
- 废弃的公共方法标 `@Deprecated`，javadoc 的 `@deprecated` 说明里写明起始版本和替代方法。Java 8 的注解没有 `since` 属性，版本写在文字里。
- 发版前做 API 差异对比：`mvn -Papi-diff compile`（`pom.xml` 的 `api-diff` profile），基线取 `api.diff.baseline`，即上一个已发布到 Maven Central 的版本。出现二进制或源码不兼容的变更时该 profile 的构建失败，兼容的新增不算。CI 上先以只出报告的方式运行它，存量差异分诊之后再转为阻断。
- 修 bug 默认保持向后兼容。确需改变行为时，在 CHANGELOG 里单列「行为变更」。

### 9.4 体积

单文件超过约 3000 行时（`AstTableCore`、`AstChart`、`AstTable`、`AstSelect`、`AstIcon`），逢触碰批次顺手抽出一个内聚类（渲染器、手势、导出协调等）。纯内部重构，公共 API 不变，由自检和视觉基线守护。

## 10. 日志（2026-12-07 新增，2026-12-08 生效）

- 产品代码只经 `org.swelement.core.AstLog` 输出日志，不直接调用 `System.out`、`System.err`，也不调用不带参数的 `printStackTrace()`。门禁 `tools/LogDirectWriteCheck.java` 检查第一个顶层 `selfCheck` 或 `main` 之前的产品代码（§12.4）。自检代码不受此限：截获 `System.err` 做断言、往控制台打诊断都可以。
- `AstLog` 零依赖。每个类取一个记录器当静态字段：`private static final AstLog.Logger LOG = AstLog.get(本类.class);`，嵌套类用带点号的名字（`AstLog.get("AstCheckbox.Group")`）。
- 级别：库兜住了一个异常、替使用方做了降级决定的，打 `warn`；工作丢了（后台任务失败、上报的条目没有入列）打 `error` 并带上异常。被隔离的单个监听器异常只打一行，不带栈轨迹。调试输出走 `debug`，拼消息有代价时先问 `LOG.isDebugEnabled()`。
- 默认输出到 `System.err`，每条一行：`[级别] 来源: 消息`，带异常时后面跟栈轨迹。使用方要接到自己的日志框架，实现 `AstLog.Sink` 并调一次 `AstLog.setSink`。默认输出端每次都现取 `System.err`，自检和 JUnit 截获它的做法照旧有效。
- 阈值在 `AstLog` 类初始化时读系统属性 `swing.element.log.level`（四个级别名，不分大小写），缺省 `info`；`AstLog.setLevel` 可以在运行期改。
- 目标编码编不了的字符转义输出，不变问号。编码取 `System.err` 自己的编码，系统属性 `swing.element.log.encoding` 可以指定。
- 绘制路径里不打日志。

## 11. 国际化

- **用户可见文案一律经 `AstMessages` 取值**（2026-09-27 起，中文直写豁免已废止）。文案参与布局测量时，测量和绘制必须取同一个键的值，换语言时才不会错位。自检断言文案、对比度断言的标签、异常消息、演示和基准数据不在此列。
- **键命名**：全小写，多词段用连字符，`组件前缀.用途段`（如 `messagebox.button.ok`）。参数化文案用 `{0}`、`{1}` 占位。
- **界面上不得出现键名字符串**。英文包全键非空，由 `AstMessages` 的自检把关。
- **新增语言**：照基础包的键位提供 `messages_<语言>.properties`，文件一律 UTF-8 无 BOM。
- **语言包同步**：新增或修改键时，各语言包必须同步。
  - 2026-12-08 起两处同步：文案只放在 `messages.properties`（中文）和 `messages_en.properties` 两处，新增或修改键时一起改。代码里不内嵌默认表，与基础包同内容的 `messages_zh_CN.properties` 已删除（中文直接读基础包）。基础包与英文包的键集相等由 `AstMessages` 的自检把关。
- **字面量键必须有定义**：`AstMessages.get("…")`、`getFmt("…")` 实参上直接写的键必须存在于 `messages.properties`，由门禁 `tools/I18nKeyCheck.java` 检查。缺键时 `get` 返回键名并每键告警一次，不抛异常；告警进自检输出即门禁失败（§12.4）。资源包整个不在类路径上时 `get` 同样返回键名，并每个进程打一条 `error` 说明原因——那是打包或部署的错误，要让使用方看见。

## 12. 测试与自检规范

### 12.1 检查放在哪里

- **存量类内 `selfCheck` 冻结**（2026-12-07 起）：已有的 `selfCheck()` 和 `main` 可以修改已有断言，不再往里加新的检查。它们随产品 jar 一起发布，是测试代码和产品代码耦合的来源。
- **新增检查写成 JUnit**（2026-12-07 起）：放在 `test/java/org/swelement/<包>/` 下，与被测类同包，类名用 `<类名>Test`。`run-tests.bat` 和 `python tools/run-checks.py --junit` 都自动发现 `test/java` 下的 `*Test`；快检在 `test/java` 有变更时补跑整套 JUnit。
- **产品代码不得有改变行为的 `assert`**。断言只在 `-ea` 下生效，应用若因自身需要开着 `-ea`，库的行为就会变。必须生效的检查用显式的异常或日志。运行期 `assert` 由门禁 `tools/RuntimeAssertCheck.java` 把关：自检入口（第一个顶层 `selfCheck` 或 `main`）之前的产品代码不得出现 `assert`，嵌套类型里重写的 `selfCheck()` 的方法体除外（分界的认定见 §12.4）；只在自检里调用的测试辅助方法以 `assert` 开头命名；开发期检查用 `ElementTheme.check(...)`，不用 `assert` 关键字。
- **对比度断言写在检查代码里**，先渲染出状态再断言，不写在绘制方法里。绘制路径里现有的对比度检查（`ElementTheme.assertContrast`）和规则检查（`ElementTheme.check`）保留，默认跟随 `-ea`，`-Dswing.element.checks=false` 关闭；之后逐步移出。门禁运行时不要设置这个属性：自检里的 `assertContrast` 会全部空过，对比度覆盖悄悄变成零。

### 12.2 检查必须覆盖什么

- **行为**：公共 API 的正常路径、边界和异常路径。
- **键盘**：交互组件用 `assertKeyboardAccessible` 断言方向键、Space、Enter。
- **对比度**：每个组件的所有状态都要断言，明暗主题各一遍，禁用态按 §3.2。
- **清理**：见 §7.4。

### 12.3 断言的写法

- 等待条件用 `AwaitUtil.edtAwait(condition, timeoutMs, what)`，不许新增 `Thread.sleep`。条件满足即返回，超时抛 `AssertionError`，在 EDT 内外都不阻塞事件派发。
- 像素断言依赖字体栅格，只能在 JDK 8 的基准环境里执行。其余断言必须能在 JDK 11、17、21 上通过。
- **自检不依赖运行机器的默认设置**（2026-12-07 起，CI 的 Windows runner 首次跑全量门禁时实证）：系统语言、
  默认字符集、JDK 8 的小版本都会变，runner 用的是最新的 JDK 8。断言不依赖 JVM 的默认语言；截获 `System.out` 或
  `System.err` 做中文断言时显式用 UTF-8 编解码，并且截获期间把系统属性 `swing.element.log.encoding` 设成 UTF-8、
  截获完复原——日志行经 `AstLog` 输出，JDK 17 及更早的版本上它取不到流的编码，会按平台默认字符集把中文转义
  （§10；2026-12-08 三个自检在模拟的英文 Windows 上实证）。按像素硬阈值做的断言要给 JDK 小版本之间的抗锯齿
  差异留容差，改动这类断言时在本机的 JDK 8 和最新的 JDK 8 上各跑一遍。
- 需要真实窗口才触发的行为（例如循环动画要宿主可见才推进），把组件放进 `JFrame`，并在 `finally` 里 `dispose()`。
- 不依赖字体栅格的绘制检查写成离屏冒烟：在 `BufferedImage` 上布局、绘制，只断言不抛异常。全库级的离屏冒烟是 `org.swelement.agent.SmokeCheck`：把组件目录逐个实例化、绘制，再切主题、切语言各绘制一遍；不参与的目录条目登记在工具的 `SKIP` 里并写明原因。它在 JDK 8、11、17、21 上运行。

### 12.4 门禁

- 每个检查都要挂进门禁清单 `run-checks.bat`（跨平台等价入口 `tools/run-checks.py`，Windows 用 `python` 启动，macOS 和 Linux 用 `python3`）。检查失败则门禁失败。
- 迭代时用快检 `tools/quick-checks.py`：增量编译，只跑改动类自身的检查和文档、资源检查，秒级反馈。
- 提交、合并、推送前必须跑全量门禁。快检不覆盖引用方，不能代替全量。
- 静态门禁在产品源码有任何变更时都会重跑（快检同样）：`RuntimeAssertCheck`（产品代码零运行期 `assert`）、`LogDirectWriteCheck`（产品代码零控制台直写，§10）、`I18nKeyCheck`（字面量文案键必须有定义）、`LayerBoundaryCheck`（依赖方向，见 §2.1）。
- 「产品代码」的边界由 `tools/SourceScan.java` 统一认定，几个静态门禁共用：第一个**顶层**的 `selfCheck` 或 `main` 声明之前（方法体为空的不算），嵌套类型里重写的 `selfCheck()` 的方法体除外——它不是测试入口，后面的代码仍可能是产品代码。这条规则改坏了几个门禁会一起变瞎，它的回归用例内置在 `LogDirectWriteCheck` 里，每次运行先过用例再扫真树。
  测试入口之后才定义的类型和方法不在扫描范围内，靠评审把关；新写的产品代码（包括内部类）排在测试入口之前。
- 自检的退出码是 0、但输出里出现 `AstMessages` 的缺键告警（`[WARN] AstMessages: …` 这样的行）时，门禁同样判失败。键由变量拼出来的调用静态查不到，靠这一条在自检里拦住。自检里故意查一个不存在的键时，把标准错误输出接住并在 `finally` 里恢复，不要让告警漏到控制台。语言监听器自己抛异常的告警（`locale listener threw`）不在此列——自检里故意注入抛异常的监听器是容错用例。

## 13. 文档与示例

### 13.1 设计文档

每个组件的新建或重大修改必须有设计文档：
- 路径：`docs/superpowers/specs/YYYY-MM-DD-<component>-design.md`
- 必须包含：目标、范围、API 设计、颜色方案（含对比度验证）、动画、自检方案
- 必须引用本文档的对比度要求

### 13.2 实施计划

复杂修改必须有实施计划：
- 路径：`docs/superpowers/plans/YYYY-MM-DD-<feature>-plan.md`
- 按任务分解，每个任务可独立测试和提交

### 13.3 文档页与示例

- 新组件随代码同批交付文档页 `docs/components/<name>.md`，文件名全小写、不带连字符。页面参照既有结构（快速开始、用法、方法表）。
- 示例代码会被 `DocSnippetCheck` 真编译，所以先写代码后写文档。文档里的 `java -cp out <类>` 命令和相对链接必须真实存在。
- 组件目录 `docs/generated/components.json` 由 `tools/CatalogGen.java` 生成，不手工编辑。刷新用 `java -cp out CatalogGen`。
- **文档里的数量一律引用目录或脚本输出，不手写数字**。要说明有多少组件、多少篇文档时，指向 `docs/generated/components.json`。

## 14. 发布与 CI（2026-12-07 新增，生效）

### 14.1 发布

- 签名的前置条件先于一切（2026-12-08，1.16.0 发布时实证）：`build` 在清空 `dist/`、编译之前，带版本号的用法在改版本号之前，先确认 gpg、私钥和口令环境变量都在，缺任何一项就以退出码 2 退出，不动版本号，不产出任何东西。gpg 依次从环境变量 `GPG`、PATH、Git for Windows 自带的 `usr/bin` 里找——写进系统 PATH 的只有 Git 的 cmd 目录，只查 PATH 的话 PowerShell 和 cmd 里签不了名。发布脚本的这些行为由 `ReleaseSigningPrereqsTest` 用 gpg 桩检查，不接触真实钥匙串；改动 `tools/release.py`、`tools/make-central-bundle.py` 或 `tools/run-checks.py` 时让它保持通过。
- 用一条命令发布：`python tools/release.py <版本号>`。它先改版本号（pom、README、CHANGELOG），再干净编译、打 jar（带全部资源文件）、出 sources 和 javadoc jar、签名、生成校验和、打包、本地校验。上传 Central Portal 和点 Publish 是手工步骤，脚本会打印出来；发布后用 `python tools/release.py verify <版本号>` 核对。
- 版本号一致：`pom.xml` 的工程版本、`README.md` 的引入片段、`CHANGELOG.md` 最新的版本标题、`pom.xml` 的 scm tag 四处一致，由门禁的 `VersionCheck` 检查。改版本号只用 `python tools/release.py bump <版本号>`。
- 版本号只在准备发布时才改：`bump` 之后紧接着发布，所以 `README.md` 的引入片段写的就是已发布或即将发布的版本。没有发布计划时不要改版本号。
- `CHANGELOG.md` 的每个版本分五类记录：新增、修复、行为变更、废弃、性能。
- 发布后打 tag，用 `verify` 确认新版本能从 Maven Central 拉取，再把 `pom.xml` 的 `api.diff.baseline` 改成刚发布的版本，跑一遍门禁后提交。基线可以等于工程版本，但不能比它新。

### 14.2 CI

- `main` 分支的门禁全绿才能合并。
- JDK 8 + Windows 跑全量门禁（像素断言按 JDK 8 的字体栅格校准）。JDK 11、17、21（Windows）与 Linux（JDK 8、17）只跑编译、JUnit 快速通道与离屏冒烟。macOS 在 Apple Silicon runner 上用 Zulu 8 跑同一通道，放在单独的工作流（`.github/workflows/ci-macos.yml`）里，只观察，不影响 CI 的结论和徽章：
  放在矩阵里时，runner 排不上被平台取消会让整次运行判失败（2026-12-07 实证）。另有一个 Maven 任务验证 `pom.xml` 能打包、manifest 的关键条目在、资源齐全。配置在 `.github/workflows/ci.yml` 和 `ci-macos.yml`。
- 脚本不依赖 runner 或开发机的区域与环境变量设置：仓库里会打印中文的 Python 脚本（`tools/` 下的六个与
  `docs/generate-offline.py`）在启动时把标准输出和标准错误切到 UTF-8（需要 Python 3.7 或更高）。输出被管道
  或重定向接走时 Python 默认按系统区域选编码，英文 Windows
  上是 cp1252，打印中文会直接崩溃。本仓库 CI 的 Windows 作业首跑即败就是这个原因，而开发机因为全局设了
  `PYTHONUTF8=1` 一直看不出来。
- 徽章反映真实的 CI 状态，不用固定图片。

## 15. 代码审查检查清单

**正确性**

- [ ] 组件方法只在 EDT 上调用，后台线程没有直接改动组件（§6）
- [ ] 窗口、定时器、弹层、监听器在销毁时都释放了（§7）

**可访问性**

- [ ] 所有启用状态的文字对比度 ≥ 4.5:1，禁用态 ≥ 3:1，运行 `java -ea` 自检验证（§3.2）
- [ ] 非文字适用面（控件边界、状态图形、滑轨把手）≥ 3:1，走 `getControlBorder()`、`getTrackBg()` 或就地带派生，不直用 borderBase、borderLight、borderLighter（§3.7）
- [ ] 交互组件键盘可达（§3.1）
- [ ] plain 模式文字不是白色，浅色背景上不用白色或浅色文字（§3.4）
- [ ] 组件有角色和名称，交互组件有动作（§3.8）

**令牌与绘制**

- [ ] 无硬编码颜色值，一律取 `theme()` 实例令牌（§4.1）
- [ ] 间距和字号走令牌（§4.3）
- [ ] 动画使用 Animator，没有 `Thread.sleep` 或手写 Timer（§4.4）
- [ ] `paintComponent` 使用 `Graphics2D.create()` 和 `dispose()`（§5.1）

**API 与事件**

- [ ] 事件用 add/remove 成对注册（§8.1），动作用 `setOnXxx`（§8.3）
- [ ] 切换主题、密度、语言放在 EDT 上，或在没有窗口显示时做；有窗口显示的后台调用会被投递到 EDT 并告警（§6.2）
- [ ] 必填参数为 null 时抛异常，废弃标注的说明里写了替代方法（§9）
- [ ] 产品代码没有改变行为的 `assert`（§12.1），没有直接写控制台，日志一律经 `AstLog`（§10）

**检查与交付**

- [ ] 检查覆盖了全部状态的对比度和键盘操作，并在 `finally` 里清理（§12）
- [ ] 用户可见文案都走 `AstMessages`，各语言包已同步（§11）
- [ ] 新增的检查已挂进门禁清单（§12.4）
- [ ] 文档页已更新，示例能编译（§13）
- [ ] CHANGELOG 已记录，行为变更和废弃已单列（§14）
