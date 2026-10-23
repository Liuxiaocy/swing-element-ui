# 组件高级交互设计（一期交互基座 + 二期组件族补齐）

日期：2026-10-23
状态：已评审通过（用户 2026-10-23 批准路线 C）
范围：一期（交互基座 I1-I4）+ 二期（组件族补齐 II1-II5）。三期（数据型高级交互：窗口化推广/树懒加载/Table 大数据 spike）按评审约定**另立 spec**，不在本设计内。

## 1. 背景与目标

全库交互现状盘点（2026-10-23，26 个重点交互组件逐一核查）结论：动画/弹层/主题底座很强，
但四类「交互基座能力」缺位，导致组件层各自欠账：

| # | 缺口 | 证据 |
|---|------|------|
| 1 | 焦点不可见：FOCUS 动画通道存在（220ms）但无统一焦点环绘制 | AstSelect 明示不做焦点环；键盘用户无法定位焦点 |
| 2 | 焦点可逃逸：模态层无 FocusTraversalPolicy | GlassPane 只挡鼠标，Tab 可走出 Dialog 卡片 |
| 3 | 方向键覆盖残缺：基类 `installArrowKeyBindings` 钩子全库零实现 | Slider 无键盘调值；Cascader/TreeSelect/Tree/DatePicker/Carousel/Rate 零方向键 |
| 4 | 延迟/去抖硬编码 | Tooltip 300ms、Popover 200/120ms 为常量；部分搜索直刷无去抖 |
| 5 | 组件级元交互缺失 | Dialog 无点遮罩关闭/不可拖动；Select/Transfer 无全选；滚轮全库为零；无双击/右键行协议 |

目标：一次性建好四个基础件（焦点环/焦点陷阱/键盘导航混入/延迟 token），
再按清单流水线补齐组件族，兑现设计理念第 5 条「键盘可达（Tab/方向键/Space/Enter 全覆盖）」。

## 2. 一期：交互基座层

### I1 统一焦点环（FocusRing + KeyboardInputSource）

**新文件** `core/KeyboardInputSource.java`：进程级「最近输入源」探测器。
- `KeyEventDispatcher` 单例（惰性挂载到当前 KeyboardFocusManager），记录最近一次输入是键盘还是鼠标。
- `isLastInputKeyboard()` 静态查询；`resetForTest()` 自检复位。
- 语义：focus-visible——仅键盘获得焦点时显示焦点环，鼠标点击获得的焦点不画环（业界标准，
  避免鼠标用户全程被焦点环骚扰）。

**基类集成**（`framework/AstInteractiveComponent.java`）：
- 覆盖 `paintBorder(Graphics g)`：当 `hasFocus() && KeyboardInputSource.isLastInputKeyboard()`
  且 `focusRingEnabled` 时绘制焦点环——2px Primary 描边、外扩 2px 间隔、圆角 = `theme().getRadiusBase()+2`、
  alpha 乘 `focusProgress()`（220ms 淡入，与既有 FOCUS 通道同源）。
- 绘制入口选 `paintBorder` 的原因：JComponent.paint 流程固定调用（不受子类 paintComponent 影响）、
  Graphics 为未裁剪组件坐标、位于 paintChildren 之前不遮挡内容。注意 override 的是**方法**而非
  setBorder 装配（JComponent.paintBorder 检查 getBorder()!=null 才画 border，但 override 方法本身
  绕过该检查）。
- `setFocusRingEnabled(boolean)` / `isFocusRingEnabled()`（行为性开关 → Enabled 命名族，2026-09-29 裁定）。
  默认 true。
- JButton 系（AstButton extends JButton，不经 AstInteractiveComponent）：AstButton 覆盖同款
  `paintBorder` 委托静态绘制工具，保证按钮族一致。

**对比度**：焦点环为图形指示器（非文字），按 WCAG 1.4.11 非文字部件 3:1 论证
（Primary #409EFF 对白底 ≈ 2.77:1，未达 3:1 → 环色取 `theme().getPrimaryTextDeep()`（light=#1d6fb5，
对白底 ≈ 5.3:1）作为焦点环 token 化颜色；dark 主题走同 token 自动派生）。spec 登记为
「非文字部件 1.4.11」口径，不适用文字 4.5:1 条款（对照实心彩色按钮例外条款先例）。
→ 落地颜色：新增 `Theme.getFocusRing()`（light=#1d6fb5 / dark=派生），全主题钉锚定。

**selfCheck**：KeyboardInputSource 键/鼠翻转与复位；离屏绘制断言——键盘源聚焦后组件边缘 2px 处
出现 focusRing 色、鼠标源聚焦不出现；`setFocusRingEnabled(false)` 后不出现。

### I2 模态焦点陷阱（core/ModalFocusTrap.java）

**新文件** `core/ModalFocusTrap.java`：
- `install(Container scope, Window window)` → 返回 Trap 句柄（`uninstall()` 幂等）。
- 实现：自定义 `FocusTraversalPolicy`——`getComponentAfter/Before` 在 scope 子树内循环
  （尾→首环绕；scope 外组件一律钳回首组件）；`getFirstComponent` 返回初始焦点目标；
  安装到宿主 Window（policy 仅 Window 级生效），uninstall 恢复原 policy（保存/恢复）。
- 初始焦点策略：`defaultFocus` 显式指定 → 否则 scope 内首个可聚焦组件。
- 接入：AstDialog.show（scope=卡片，初始焦点=OK 按钮）、AstDrawer、AstMessageBox（继承 Dialog 通道）。
  卡片关闭（onClosed 通道）时 uninstall。
- 与 GlassPane 的 `previousFocusOwner` 归还通道不冲突：归还发生在 hideTimer 回调，uninstall 在其前
  也不会丢（归还走 requestFocusInWindow 直达）。

**selfCheck**：policy 级断言——安装后 `getComponentAfter(win, last) == first`、`getComponentBefore(win, first) == last`、
scope 外组件的 After 钳回首组件；uninstall 后 policy 恢复原引用；Dialog show 后宿主 window policy
为本陷阱、关闭后还原。

### I3 键盘导航混入（framework/util/KeyboardNavSupport.java）

- 静态工具 + 断言器，收敛四处各写各的方向键逻辑为同一契约：
  **方向键移动激活行 + clamp 不回绕 + 滚动入窗 + 激活行视觉与鼠标 hover 同款**。
- `KeyboardNavSupport.clamp(int idx, int delta, int count)`：环形禁止，越界保持（返回原 idx）。
- `assertArrowNavigable(JComponent target, int[] keys, String where)`：断言 WHEN_FOCUSED InputMap
  含指定键绑定（对齐 `assertKeyboardAccessible` 范式，供各组件 selfCheck 调用）。
- 各组件接入见二期清单；绑定一律走基类 `installArrowKeyBindings` 钩子（键装 WHEN_FOCUSED，
  不劫持弹层内键——弹层键由弹层自行装卸，先例：AstSelect）。

### I4 延迟与去抖 token 化

**Theme 新增延迟 token 族**（default 方法，独立于 getAnim* 动画档——延迟不是动画）：

| token | 值 | 语义 |
|---|---|---|
| `getDelayTooltipShow()` | 300 | Tooltip 显示延迟 |
| `getDelayPopoverShow()` | 200 | Popover hover 显示延迟 |
| `getDelayPopoverHide()` | 120 | Popover hover 隐藏延迟（grace 期） |
| `getDelayMenuOpen()` | 300 | 子菜单 hover 展开延迟 |
| `getDelayDebounce()` | 200 | 搜索类输入统一去抖 |

- ThemeManager.selfCheck 钉锚定（对齐 spacing token 断言范式）。
- 组件改造：AstTooltip/AstPopover 常量改 token；AstSelect(filterable)/AstAutoComplete/
  AstTreeSelect(filterable)/AstSearchInput/AstTransfer(搜索) 接 `framework/util/Debouncer`（新文件：
  javax.swing.Timer 单发封装，EDT 回调，`debounce(Runnable)` 惰性建、`cancel()` 幂等）。
- 组件级覆盖：AstTooltip/AstPopover 增 `setShowDelay(int)`/`setHideDelay(int)`（毫秒，`<0` 抛 IAE）。

## 3. 二期：组件族补齐

### II1 弹层元能力

| 组件 | 交互 | API（命名按三族裁定） | 备注 |
|---|---|---|---|
| AstDialog | 点遮罩关闭 | `setDismissOnMaskClick(boolean)` 静态配置入口 `AstDialog.setDefaultDismissOnMaskClick(boolean)` | AnimatedPopup 既有名是 setDismissOnOutsideClick（弹层语境）；Dialog 遮罩语境取名 MaskClick，默认 false（模态保守） |
| AstDialog | 标题栏拖动卡片 | `AstDialog.setDragEnabled(Window owner, boolean)` | 卡片 absolute 定位于 GlassPane，拖动改 location，clamp 在玻璃区内 |
| AstDrawer | 边缘拖宽 | `setResizeEnabled(boolean)` 默认 false | 边缘 4px 命中区 + E/W resize 光标，min=max 折叠宽钳制 |
| AstSelect | 全选/反选行 | `setSelectAllEnabled(boolean)` 默认 false，仅多选 | 弹层首行「全选」：无选中→全选，部分→全选，全→反选；文案 i18n key `select.selectAll` |
| AstSelect | 标签折叠 | `setMaxTagCount(int)`（0=不折叠，默认 0；`<0` IAE） | 超出折叠为 `+N` AstTag（INFO light，可点展开浮层列表） |
| AstTransfer | 全选/反选 | `setSelectAllEnabled(boolean)` 默认 false | 两面板标题栏复选框三态 |

### II2 方向键盘族（全部走 I3 契约 + assertArrowNavigable）

| 组件 | 键位 | 行为 |
|---|---|---|
| AstSlider | ←/→ 步进 ±step；↑/↓ 步进 ±step*10；Home/End 到 min/max；PgUp/PgDn ±10*step | 修 Space/Enter doClick 语义错位：Slider 非切换组件，override `isToggleMode()`=false |
| AstRate | ←/→ ±1 星（钳 0~max） | 键盘预览与 hover 同款 |
| AstTree | ↑/↓ 移动可见行选中；← 折叠/去父；→ 展开/去首子 | Swing JTree 惯例键位 |
| AstCascader | ↑/↓ 当前列行间；←/→ 列间；Backspace 回上级 | 弹层开时键在弹层、关时在触发框（对齐 AstSelect 装卸范式） |
| AstCarousel | ←/→ 切换（循环） | 焦点可达 + 指示点可点（DOT 点击=goto） |
| AstSteps | hover 行反馈 + ←/→ 移动 current（可点击步时） | 展示件轻量键位 |
| AstMenu | 横向子菜单 hover 延迟展开（getDelayMenuOpen()） | 行为改进，随 I4 token 落地 |

### II3 DatePicker 键盘化

- 弹层开：方向键移高亮日（跨周/跨月翻月）、PgUp/PgDn 翻月、Enter 选定、Home/End 周First/Last。
- 触发框手输：`setEditableTrigger(true)`（默认 false）——聚焦可直接键入 `yyyy-MM-dd`（区间 `d1~d2`），
  Enter 解析生效（非法输入恢复显示 + 短暂红框 150ms），Esc 还原。
- 翻月箭头从隐形点击区（x<40）改为可见箭头按钮（AstIcon 左右箭头，可发现性缺陷顺手修）。
- 键位经 `assertArrowNavigable` 断言；解析器复用既有 getDateRange 格式。

### II4 滚轮族

- AstInputNumber / AstSlider / AstDatePicker（弹层开时翻月）/ AstCarousel（切换）。
- 统一 `setWheelEnabled(boolean)` 默认 **true**，仅组件聚焦（isFocusOwner）时响应——未聚焦不误触。
- 滚轮方向语义：上=增值/上月/前一页，下=减值/下月/后一页。

### II5 双击与右键行协议（Table/Tree 先落）

- 协议接口（ui 包内轻量，无 Swing 依赖面以外的东西）：
  - `setRowDoubleClickListener(BiConsumer<...>)` —— 双击行回调（getClickCount()==2 且左键）。
  - `setRowContextMenuProvider(Function<row, JComponent/AstContextMenu>)` —— 右键按下时弹出
    AstContextMenu 于事件坐标；无 provider 则右键不拦截（透传默认行为）。
- 落地消费方：AstTable（行级，经 AstTableCore 事件层）、AstTree（节点级）。

## 4. 横切规范（全部沿用既有约定）

- 对比度：所有新增状态过 assertContrast；焦点环按 1.4.11 非文字 3:1（token 色实际 ≥4.5，从严）。
- 动画：一律 AnimationManager/Animator + 共享时钟；焦点环淡入走 FOCUS 通道（animBase）；
  `swelement.animation=false` 降级跳终值。
- 延迟 token 独立于动画档；组件级覆盖 API 命名 `setShowDelay/setHideDelay`。
- 开关命名：行为能力 → `setXxxEnabled`；内容显隐 → `setShowXxx`（2026-09-29 三族裁定）。
- i18n：新增用户可见文案（「全选」`select.selectAll`、`transfer.selectAll`、`+N` 格式
  `select.moreTags`、拖动提示等）四份同源（DEFAULTS+zh_CN+en+BATCH 键数组）。
- 每项：selfCheck 断言 + 反向验证（至少一处真实 AssertionError 复现）+ docs/components/*.md 同步
  （示例代码可编译，DocSnippetCheck 把关）+ run-checks.bat 挂项计数 bump。
- Demo：ComponentShowcase 各组件节补交互演示（键盘提示文案）；新增独立 Demo 仅在 Showcase 不够时。

## 5. 明确不做（YAGNI）

全局快捷键注册系统、多点触控手势、Tooltip 跟随光标、Popover manual 触发、Table 虚拟化引擎
（三期 spike 另立项）、焦点环主题定制 API（token 唯一）。

## 6. 验收

- 全量 JDK 1.8 编译零错误；run-checks.bat 全绿（新增自检项逐个挂入，计数 bump）；
  DocSnippetCheck OK。
- 交付物含「测试详情列表」：每项修改/新增 → demo 测试位置 / 测试方法 / 预期正常结果。
