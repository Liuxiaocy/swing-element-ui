# 组件高级交互（一期基座 + 二期组件族）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 落地 spec 的 I1-I4 交互基座（焦点环/焦点陷阱/键盘导航混入/延迟去抖 token）与 II1-II5 组件族补齐（弹层元能力/方向键盘族/DatePicker 键盘化/滚轮族/双击右键协议）。

**Architecture:** 四个新基础件进 core/framework 层，一次建好后组件按清单流水线接入；三期（数据型）不在本计划。

**Tech Stack:** Java 8 Swing 自绘体系；Animator/AnimationManager 共享时钟；零第三方依赖。

**Spec:** `docs/superpowers/specs/2026-10-23-advanced-interactions-design.md`

## Global Constraints

- JDK 1.8 编译（`build.bat` 或 javac -encoding UTF-8）；每个新文件有 `selfCheck()` + `main`；run-checks.bat 挂项计数 bump。
- 对比度 AA 恒断言；焦点环走 1.4.11 非文字口径（token 色 ≥4.5:1 从严）。
- 动画一律 Animator/AnimationManager，禁 Thread.sleep/私建 Timer（Debouncer 的 javax.swing.Timer 是延迟非动画，不受限；GlassPane hideTimer 先例）。
- 开关命名三族：行为 → `setXxxEnabled`；显隐 → `setShowXxx`；样式 → `setXxx`。新增文案 `AstMessages` key 四份同源。
- 每任务：RED（selfCheck 断言先行，含至少一处反向验证）→ GREEN → 门禁 → 提交。

## File Structure

- Create: `src/org/swelement/core/KeyboardInputSource.java`（I1）
- Create: `src/org/swelement/core/ModalFocusTrap.java`（I2）
- Create: `src/org/swelement/framework/util/KeyboardNavSupport.java`（I3）
- Create: `src/org/swelement/framework/util/Debouncer.java`（I4）
- Modify: `src/org/swelement/core/theme/Theme.java`（I4 延迟 token + I1 getFocusRing）
- Modify: `src/org/swelement/core/theme/ThemeManager.java`（token 钉锚定）
- Modify: `src/org/swelement/framework/AstInteractiveComponent.java`（I1 paintBorder 焦点环）
- Modify: `src/org/swelement/ui/AstButton.java`（I1 焦点环 JButton 系）
- Modify: `src/org/swelement/ui/AstDialog.java`（I2 焦点陷阱 + II1 遮罩关闭/拖动）
- Modify: `src/org/swelement/ui/AstDrawer.java`（I2 + II1 拖宽）
- Modify: `src/org/swelement/ui/AstTooltip.java`、`AstPopover.java`、`AstMenu.java`（I4）
- Modify: `src/org/swelement/ui/AstSelect.java`、`AstAutoComplete.java`、`AstTreeSelect.java`、`AstSearchInput.java`、`AstTransfer.java`（I4 去抖 + II1）
- Modify: `src/org/swelement/ui/AstSlider.java`、`AstRate.java`、`AstTree.java`、`AstCascader.java`、`AstCarousel.java`、`AstSteps.java`（II2）
- Modify: `src/org/swelement/ui/AstDatePicker.java`、`AstInputNumber.java`（II3/II4）
- Modify: `src/org/swelement/ui/AstTable.java`、`AstTableCore.java`（II5）
- Modify: `src/org/swelement/resources/messages*.properties`（i18n）
- Modify: `run-checks.bat`（新自检挂项）、`CHANGELOG.md`、`docs/components/*.md`

---

### Task 1: I4-基础 延迟 token 族 + Debouncer + getFocusRing token

**Files:**
- Modify: `src/org/swelement/core/theme/Theme.java`（getAnimDrawIn 后追加）
- Modify: `src/org/swelement/core/theme/ThemeManager.java`（selfCheck 钉锚定）
- Create: `src/org/swelement/framework/util/Debouncer.java`

**Interfaces（Produces）:**
- `default int getDelayTooltipShow()`=300 / `getDelayPopoverShow()`=200 / `getDelayPopoverHide()`=120 / `getDelayMenuOpen()`=300 / `getDelayDebounce()`=200 / `default Color getFocusRing()`=委托 `getPrimaryTextDeep()`
- `public final class Debouncer`：`Debouncer(int delayMs, Runnable action)`（delayMs<0 抛 IAE）、`void call()`（EDT 重置重启）、`void cancel()`、`boolean isPendingForTest()`

- [ ] Step 1: RED——ThemeManager.selfCheck 追加五 token 精确值断言 + getFocusRing==getPrimaryTextDeep（双主题）；Debouncer 独立 selfCheck：delayMs<0 IAE、call 后 delay 内不触发、超时后单次触发、cancel 幂等、重复 call 只触发末次。
- [ ] Step 2: GREEN——实现 token（default 方法，javadoc 注明「延迟非动画，独立于 getAnim* 档」）与 Debouncer（javax.swing.Timer(REPEAT=false)，EDT 断言）。
- [ ] Step 3: 编译 + ThemeManager/Debouncer 自检 → run-checks 挂 Debouncer（计数 bump）。
- [ ] Step 4: 提交 `feat(theme): 延迟/去抖 token 族 + Debouncer 工具 + getFocusRing 语义 token`

### Task 2: I1 KeyboardInputSource + 基类/AstButton 焦点环

**Files:**
- Create: `src/org/swelement/core/KeyboardInputSource.java`
- Modify: `src/org/swelement/framework/AstInteractiveComponent.java`
- Modify: `src/org/swelement/ui/AstButton.java`

**Interfaces（Produces）:**
- `KeyboardInputSource.isLastInputKeyboard()`（进程级，默认 false=假定鼠标）、`markKeyboardInputForTest()`/`markMouseInputForTest()`/`listenerForTest()`（自检通道）
- 基类：`setFocusRingEnabled(boolean)`/`isFocusRingEnabled()`（默认 true）、`protected void paintBorder(Graphics)` 绘制 2px `theme().getFocusRing()` 圆角环（alpha×focusProgress()，arc=`theme().getRadiusBase()+2`）、`protected int focusRingArc()` 子类钩子（circle 组件覆写半宽）
- AstButton 同款（JButton 系）

- [ ] Step 1: RED——KeyboardInputSource.selfCheck：键事件→true、鼠事件→false、复位；AstSwitch/AstButton selfCheck 追加：键盘源+hasFocus 离屏绘制边缘 1px 内出现 focusRing 色、鼠标源不出现、setEnabled(false) 环消失、setFocusRingEnabled(false) 不绘制（paint 前 setProgress(fade)=1 或真实聚焦驱动）。
- [ ] Step 2: GREEN——实现（KeyEventDispatcher+AWTEventListener 单例惰性挂载 KEY|MOUSE 两 mask，GlassPane 同款挂摘卫生；组件绘制走 paintBorder override，Graphics2D.create()/dispose()）。
- [ ] Step 3: 编译 + 三个自检 → run-checks 挂 KeyboardInputSource；反向验证（注释绘制行复现 AssertionError）后还原。
- [ ] Step 4: 提交 `feat(a11y): 统一焦点环——KeyboardInputSource 键鼠源探测 + 基类/AstButton paintBorder 绘制`

### Task 3: I2 ModalFocusTrap + Dialog/Drawer 接入

**Files:**
- Create: `src/org/swelement/core/ModalFocusTrap.java`
- Modify: `src/org/swelement/ui/AstDialog.java`（show 装/闭卸 + initialFocus=OK 钮）
- Modify: `src/org/swelement/ui/AstDrawer.java`

**Interfaces（Produces）:**
- `ModalFocusTrap.install(Container scope, Window window, Component initialFocus)` → 句柄；`uninstall()` 幂等（恢复原 policy 含 null）；policy：scope 子树循环（尾→首环绕、scope 外钳首）、getFirstComponent=initialFocus 失效回落首个可聚焦
- DialogCardPanel：`Component defaultFocusComponent()`（OK 钮）

- [ ] Step 1: RED——ModalFocusTrap.selfCheck：三可聚焦子面板的循环断言（after(last)==first / before(first)==last / after(外部件)==first）、uninstall 恢复原 policy 引用；AstDialog.selfCheck 追加：show 后宿主 policy 为陷阱、关闭后还原、initialFocus 断言。
- [ ] Step 2: GREEN——实现（accept 判定 visible+enabled+focusable+showing；collect 递归；install 后 invokeLater 请求初始焦点）；Dialog 在 onClosed 通道 uninstall；Drawer 同款。
- [ ] Step 3: 编译 + 自检 + 反向验证 → run-checks 挂 ModalFocusTrap。
- [ ] Step 4: 提交 `feat(a11y): 模态焦点陷阱——Dialog/Drawer Tab 循环不可逃逸 + 初始焦点定位`

### Task 4: I3 KeyboardNavSupport + I4 组件去抖/延迟改接

**Files:**
- Create: `src/org/swelement/framework/util/KeyboardNavSupport.java`
- Modify: `AstTooltip.java`（300→token + setShowDelay/setHideDelay，<0 IAE）
- Modify: `AstPopover.java`（200/120→token + setShowDelay/setHideDelay）
- Modify: `AstSelect.java`/`AstAutoComplete.java`/`AstTreeSelect.java`/`AstSearchInput.java`/`AstTransfer.java`（搜索接 Debouncer(getDelayDebounce())）
- Modify: `AstMenu.java`（横向子菜单 hover 展开 → getDelayMenuOpen() 延迟）

**Interfaces（Produces）:**
- `KeyboardNavSupport.clamp(int idx, int delta, int count)`（无环绕，越界保持）、`assertArrowNavigable(JComponent, int[] keyCodes, String where)`
- Tooltip/Popover：`setShowDelay(int)`/`setHideDelay(int)`（0=立即；负数 IAE）

- [ ] Step 1: RED——KeyboardNavSupport.selfCheck（clamp 边界 6 例 + assertArrowNavigable 对裸 JPanel 抛 AssertionError 的反向验证）；Tooltip/Popover selfCheck：非默认 delay 生效断言 + 负数 IAE；Select/AutoComplete selfCheck：连续输入 3 次仅末次触发过滤（计数断言，sleep 越 debounce 窗）。
- [ ] Step 2: GREEN——实现与改接（常量→token；DocumentListener 直刷 → debouncer.call()）。
- [ ] Step 3: 编译 + 受影响自检全跑 → run-checks 挂 KeyboardNavSupport。
- [ ] Step 4: 提交 `feat(framework): 键盘导航混入工具 + 延迟/去抖 token 全库改接`

### Task 5: II1 弹层元能力（Dialog 遮罩关闭/拖动、Drawer 拖宽）

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`（`setDefaultDismissOnMaskClick(boolean)` 默认 false、`setDefaultDragEnabled(boolean)` 默认 false：gp.addMouseListener 点击落在卡外→triggerCancel；titleBar 按下拖动改卡 location clamp 玻璃区、MOVE 光标）
- Modify: `src/org/swelement/ui/AstDrawer.java`（`setResizeEnabled(boolean)` 默认 false：边缘 4px 命中区、E/W_RESIZE 光标、宽度 clamp[min,max]、拖动期禁滑出动画）

- [ ] Step 1: RED——AstDialog.selfCheck：默认开关 false 时点遮罩不关；开后点 (10,10)（卡外）→ RESULT_CANCEL；拖动标志开后 titleBar 拖事件序列 → 卡 location 变化且 clamp；AstDrawer.selfCheck：边缘命中光标/宽度 clamp 断言。
- [ ] Step 2: GREEN——实现。
- [ ] Step 3: 编译 + 自检 + 反向验证。
- [ ] Step 4: 提交 `feat(dialog): 点遮罩关闭 + 标题栏拖动；feat(drawer): 边缘拖宽`

### Task 6: II1 AstSelect 全选/反选 + maxTagCount 折叠

**Files:**
- Modify: `src/org/swelement/ui/AstSelect.java`
- Modify: `src/org/swelement/resources/messages.properties`（+zh_CN/+en/+DEFAULTS：`select.selectAll`=全选/Select all、`select.moreTags`=+{0} 项）

**Interfaces:** `setSelectAllEnabled(boolean)`（默认 false，仅 multiple 生效，单选静默无效 + javadoc）、`setMaxTagCount(int)`（0=不折叠默认，<0 IAE；折叠 +N AstTag(INFO,light) 点击弹 AnimatedPopup 列出全部，卡内 × 可移除）

- [ ] Step 1: RED——selfCheck：三态切换（无→全 / 部分→全 / 全→反）、formValue 同步、maxTagCount=2 时 5 选中渲染 2 tag + 1 折叠 tag、展开浮层 × 移除后计数联动、档位/禁用联动。
- [ ] Step 2: GREEN——实现（弹层首行插入全选行，窗口化路径豁免渲染计数不破坏；折叠在 tagsPanel 布局层）。
- [ ] Step 3: 编译 + 自检 + 反向验证 + i18n 四份 completeness。
- [ ] Step 4: 提交 `feat(select): 多选全选/反选 + maxTagCount 标签折叠`

### Task 7: II1 AstTransfer 全选/反选

**Files:** Modify: `src/org/swelement/ui/AstTransfer.java`、messages（`transfer.selectAll`）

**Interfaces:** `setSelectAllEnabled(boolean)` 默认 false——两面板标题栏三态 AstTriStateCheckBox（无→全 / 部分→全 / 全→清），与既有复选框选择模型共源

- [ ] Step 1: RED——selfCheck：三态断言、与搜索过滤共存（全选只选可见项）、X/Y 计数联动。
- [ ] Step 2: GREEN——实现。Step 3: 门禁。Step 4: 提交 `feat(transfer): 面板全选/反选三态头`

### Task 8: II2 方向键盘族（Slider/Rate/Carousel/Steps/Tree/Cascader）

**Files:** Modify: `AstSlider.java`（←/→ ±step、↑/↓ ±10step、Home/End min/max、PgUp/PgDn ±10step；`isToggleMode()`→false 修 doClick 语义；走 installArrowKeyBindings）、`AstRate.java`（←/→ ±1 钳 0~max）、`AstCarousel.java`（←/→ 循环切换 + 指示点可点）、`AstSteps.java`（hover 行反馈 + ←/→ 移 current）、`AstTree.java`（↑/↓ 可见行、← 折叠/去父、→ 展开/去首子）、`AstCascader.java`（↑/↓ 当前列、←/→ 列间、Backspace 回上级——弹层开时弹层内、关时触发框）

- [ ] Step 1: RED——每组件 selfCheck 追加：`assertArrowNavigable` 结构断言 + 行为断言（Slider ←/→ 值变、Home=0、End=max、clamp 不越界；Tree ↑/↓ 可见行序列、← 折叠语义；Cascader 列间/回级）。
- [ ] Step 2: GREEN——逐组件实现（键走 WHEN_FOCUSED；与既有 hover 视觉同款激活行；clamp 走 KeyboardNavSupport）。
- [ ] Step 3: 编译 + 六组件自检 + 反向验证。
- [ ] Step 4: 提交 `feat(kbd): 方向键盘族六组件接入（Slider/Rate/Carousel/Steps/Tree/Cascader）`

### Task 9: II3 DatePicker 键盘化 + 可见翻月箭头

**Files:** Modify: `src/org/swelement/ui/AstDatePicker.java`

**Interfaces:** 弹层开：方向键移高亮日（跨月自动翻）、PgUp/PgDn 翻月、Enter 选定、Home/End 周 First/Last；触发框 `setEditableTrigger(boolean)` 默认 false（`yyyy-MM-dd`，区间 `d1~d2`，Enter 生效/非法恢复+红框 150ms/Esc 还原）；翻月可见箭头钮（AstIcon，替隐形点击区，保留点击区兼容）

- [ ] Step 1: RED——selfCheck：键位结构断言 + 行为（→ 跨周边界翻月、Enter 选定 getFormValue、手输合法/非法路径、Home/End）；箭头按钮存在性断言（组件树含两钮）。
- [ ] Step 2: GREEN——实现（activeDay 状态 + 绘制高亮与 hover 同款）。
- [ ] Step 3: 门禁 + 反向验证。Step 4: 提交 `feat(datepicker): 全键盘操作 + 手输解析 + 可见翻月箭头`

### Task 10: II4 滚轮族

**Files:** Modify: `AstInputNumber.java`/`AstSlider.java`/`AstDatePicker.java`（弹层开翻月）/`AstCarousel.java`

**Interfaces:** `setWheelEnabled(boolean)` 默认 true；仅 `isFocusOwner()` 响应；上滚=增/上月/前一切换

- [ ] Step 1: RED——selfCheck：聚焦分发 MouseWheelEvent 值变；未聚焦分发不变；setEnabled(false) 后 wheel 不响应；禁用组件不响应。
- [ ] Step 2: GREEN——实现。Step 3: 门禁。Step 4: 提交 `feat(wheel): 滚轮族四组件（聚焦响应，默认开）`

### Task 11: II5 双击与右键行协议（Table/Tree）

**Files:** Modify: `src/org/swelement/ui/AstTable.java`+`AstTableCore.java`、`src/org/swelement/ui/AstTree.java`

**Interfaces:** `setRowDoubleClickListener(RowActionListener)`（行/节点双击，getClickCount()==2 且左键，null 清除）、`setRowContextMenuProvider(RowContextMenuProvider)`（右键按下弹 AstContextMenu 于事件坐标；无 provider 右键透传）；接口内聚各组件（`interface RowActionListener { void onRowDoubleClicked(int row); }`）

- [ ] Step 1: RED——selfCheck：dispatchEvent 双击序列触发一次、单击不触发、右键有 provider 弹出坐标断言、无 provider 不消费；Tree 节点级同款。
- [ ] Step 2: GREEN——实现。Step 3: 门禁 + 反向验证。Step 4: 提交 `feat(table/tree): 双击行与右键上下文菜单协议`

### Task 12: 文档 + Showcase 演示 + CHANGELOG + 全量收尾

**Files:** Modify: `docs/components/*.md`（button/dialog/drawer/select/transfer/slider/rate/tree/cascader/carousel/steps/datepicker/inputnumber/table/tooltip/popover/menu）、`ComponentShowcase.java`（各节补键盘/滚轮演示与提示）、`CHANGELOG.md`、`README.md`（如需）

- [ ] Step 1: 各组件文档补交互表（键位表/滚轮/右键协议 + 示例代码可编译）。
- [ ] Step 2: Showcase 各节补演示控件 + i18n 四份（BATCH 键断言）。
- [ ] Step 3: `cmd //c build.bat` 全量 → `cmd //c run-checks.bat` FAILED=0（计数 bump 后总数）→ DocSnippetCheck OK。
- [ ] Step 4: 提交 `docs(interactions): 全量文档/演示/CHANGELOG 收尾`
- [ ] Step 5: 交付测试详情列表（每项 → demo 位置/操作步骤/预期结果）
