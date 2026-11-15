# 长尾 Wave12 输入与选择收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 输入域收尾 37 主 API——轻中件批量+重件四项（TreeSelect 多选/DatePicker 粒度/InputNumber·TimePicker 可空/Cascader checkStrictly）+三硬坑契约裁定落地。

**Architecture:** 轻中件为既有通道补口/转发；可空语义两件统一模式「构造恒有值零破坏+clear 显式进空态+getFormValue("") 分支」；重件（TreeSelect 多选/DatePicker 三面板/Cascader checkStrictly）各配专任务读既有装配路径落位。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+dispatchEvent 直派交互钉）。

**Spec:** `docs/superpowers/specs/2026-11-15-w12-input-selection-design.md`

## Global Constraints

- 纯新增为主；两处契约变化（Cascader 空构造放开/TimePicker·InputNumber getFormValue 空态分支）+Select 占位断言更新，全部 CHANGELOG 声明（T6 落）
- 可空统一模式：**构造恒有值（既有调用方零破坏）→ clear() 显式进空态 → getFormValue("") 进空态 → placeholder 空态显示**；resetToInitial 语义不变（归构造初值非空）
- 交互钉一律 **dispatchEvent 直派**（W11 R4 口径——KeyEvent/MouseEvent 直派到组件触发绑定；真窗焦点授予+edtAwait 前置；勿用 java.awt.Robot——游戏反作弊吞合成输入）
- **变异日志落盘**（AssertionError 原文+md5 与 green 互异）；RED=编译红（钉先加→build.bat 记录首错→实现→转绿）；探针不入库
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- i18n 新键四源同步（AstMessages.java DEFAULTS+三份 properties——键集断言硬要求）；offline 扫描 Python 字节口径（勿 MSYS grep -o）
- 分支 `feat/w12-input-selection`；提交信息中文随库内先例；不改 progress.md（控制者维护）

---

### Task 1: Input/TextArea/InputNumber setter 组 + ScanField/SearchInput（~8 API）

**Files:**
- Modify: `src/org/swelement/ui/AstInput.java`（setEditable/isEditable）
- Modify: `src/org/swelement/ui/AstTextArea.java`（setMaxLength+字数统计/setEditable——抄 AstInput :831/:866/:884 DocumentFilter 先例）
- Modify: `src/org/swelement/ui/AstInputNumber.java`（setRange/setStep/getMin/getMax/getStep——字段 :54 已有）
- Modify: `src/org/swelement/ui/AstScanField.java`（signalError 转发 startPulse :183）
- Modify: `src/org/swelement/ui/AstSearchInput.java`（setEnabled 覆写级联 input+button——AstInput :1111 先例）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: 上述 8 API——T6 文档引用面。

- [ ] **Step 1: RED——钉先加（编译红）**：五件 selfCheck 各加两行式钉（setEditable(false) 后 isEditable==false+输入不生效（dispatchEvent KEY_TYPED 到 field 文本不变）；setMaxLength(5) 后输入 8 字符文本长==5+字数统计标签出现；setRange(0,10)/setStep(2) 读回；signalError 后 isPulseActive（读既有 :146 可观测口）为 true；SearchInput setEnabled(false) 后 input.isEnabled()==false && button.isEnabled()==false）。
- [ ] **Step 2: 实现**（锚点见 census：TextArea DocumentFilter 挂 area.getDocument()；InputNumber 纯补口子+min≥max IAE；ScanField 转发；SearchInput 双口级联）。
- [ ] **Step 3: 转绿+变异抽查**（TextArea 删 DocumentFilter→长度钉红，落盘）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-T1——Input/TextArea editable+maxLength 字数统计/InputNumber setRange·setStep+getters/ScanField signalError/SearchInput setEnabled 级联"`

### Task 2: AutoComplete + Mentions（~7 API）

**Files:**
- Modify: `src/org/swelement/ui/AstAutoComplete.java`（setSuggestionProvider 防抖+后台/setSuggestions(List<T>,Function) 对象候选）
- Modify: `src/org/swelement/ui/AstMentions.java`（setItems(List<T>,Function)/getMentionedItems()/setEnabled 级联/setSearchListener）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: 上述 7 API。防抖器复用 framework `Debouncer`（AstSearchInput :56 用例）。

- [ ] **Step 1: RED**：AutoComplete 对象候选钉（setSuggestions(对象列表, 提炼函数)→输入前缀→弹层显示提炼文案→完成回调回**对象**）；provider 钉（设 provider→输入→防抖窗口后候选出现）；Mentions 四钉（对象 @提及→getMentionedItems 回对象；setEnabled(false) 级联 textArea；setSearchListener 输入时回调）。
- [ ] **Step 2: 实现**：AutoComplete 内部候选模型从 List<String> 泛化（String 走恒等提炼——既有两口零变化）；Mentions 对象载荷新通道（名单 key 不变，对象旁路存储）。
- [ ] **Step 3: 转绿+变异抽查**（AutoComplete 删防抖→provider 钉时序红，落盘）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-T2——AutoComplete 对象候选+setSuggestionProvider 防抖/Mentions 对象提及+search 监听+setEnabled 级联"`

### Task 3: Select/Cascader 值与选项族 + 两硬坑（~9 API）

**Files:**
- Modify: `src/org/swelement/ui/AstSelect.java`（setSelectedValues/getSelectedValues/setPlaceholder+selfCheck :2340 双口径）
- Modify: `src/org/swelement/ui/AstCascader.java`（Option.value+getSelectedValues/getCheckedOptions/Option.setDisabled/setOptions+空构造放开/setCheckStrictly——**构造契约变化+selfCheck :1283 断言随改**）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: 上述 9 API+两契约裁定落地——T5/T6 依赖面。

- [ ] **Step 1: RED**：Select 多选回显钉（setSelectedValues(两个 value)→getSelectedValues() 等值集合；占位钉：默认==i18n 键文本、显式 setter 后==自定义、null 回落）；Cascader 值钉（Option(value) 构造→勾选→getSelectedValues 回 value 集/getCheckedOptions 回对象）；禁用钉（setDisabled 项不可选不高亮——dispatchEvent 直派点击）；空构造钉（new AstCascader(空列表) 不抛→展开空面板→setOptions 后可用）；checkStrictly 钉（true 时父级可选且不联动子级）。
- [ ] **Step 2: 实现**：Select 占位新字段（null→i18n 回落 :1747）+显示+a11y 三处接线；Cascader Option 加 value（final Object，null 允许=值即 label）+disabled；面板勾选/回显/键盘三路径接 value；空构造进入「异步模式」（无选项空面板）+setOptions 灌入+重装配；checkStrictly 面板级父子联动开关。
- [ ] **Step 3: 转绿+变异抽查**（Select 删占位 a11y 接线→a11y 钉红；Cascader 删 strictly 分支→父级可选钉红，落盘）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-T3——Select 多选回显+占位（双口径断言）/Cascader Option.value·单项禁用·setOptions 空构造放开（异步模式）·setCheckStrictly——契约变化随 CHANGELOG 声明"`

### Task 4: TreeSelect 多选 + DatePicker 粒度（~5 API，最重组）

**Files:**
- Modify: `src/org/swelement/ui/AstTreeSelect.java`（setMultiple/setSelectedNodes/getSelectedNodes/setNodeSelectable/Node.disabled——选中存储单点→多点+渲染多标签）
- Modify: `src/org/swelement/ui/AstDatePicker.java`（PickerType 枚举 MONTH/YEAR/WEEK 三面板+键盘导航+setEditable 直输——值语义随粒度 javadoc 写死）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: 上述 5 API 组。**WEEK 面板体量失控可裁剪**（裁剪须报告申报留长尾；MONTH/YEAR 不可裁）。

- [ ] **Step 1: RED**：TreeSelect 多选钉（setMultiple(true)→setSelectedNodes 两节点→getSelectedNodes 等值+触发器多标签渲染+回调带集合）；节点禁用钉（disabled 节点不可选不高亮）；setNodeSelectable 谓词钉（谓词拒≠的节点不可选）；DatePicker 粒度钉（setPickerType(MONTH)→面板月网格+选月→getFormValue()=="YYYY-MM"；YEAR 同构；WEEK 若实施→"YYYY-Www"）；直输钉（setEditable(true)→触发框可输入→解析落值——复挂 :463-485 通道）。
- [ ] **Step 2: 实现**：TreeSelect 选中集合泛化（单选=集合 size 1 的既有形态收敛——零破坏）+触发器多标签+Node.disabled 渲染守卫；DatePicker 三面板按日网格既有装配形态缩放（月=12 格/年=12 格跨段/周=月内周行），键盘对齐 flipKbdMonth :629 形态；直输复挂解析。
- [ ] **Step 3: 转绿+变异抽查**（TreeSelect 删多标签渲染→渲染钉红；DatePicker 删月面板键盘→flip 钉红，落盘）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-T4——TreeSelect 多选+节点禁用·可选谓词/DatePicker setPickerType 月·年·周三面板+直输解析"`

### Task 5: TimePicker 可空 + 区间监听 + InputNumber 空态（~5 API）

**Files:**
- Modify: `src/org/swelement/ui/AstTimePicker.java`（clear/isEmpty/setPlaceholder/setTimeRangeChangeListener——单值加 set 标志；**getFormValue("") 进空态新增分支**；区间两面板 onPick 补广播）
- Modify: `src/org/swelement/ui/AstInputNumber.java`（clear/getValueOrNull/setPlaceholder/getFormValue("") 空态——T1 已触本文件）
- Test: 两文件 selfCheck

**Interfaces:**
- Consumes: T1 InputNumber setter 组。
- Produces: 可空语义两件（构造恒有值零破坏）——T6 文档+W9 文档更新义务面。

- [ ] **Step 1: RED**：TimePicker 钉（clear 后 isEmpty()==true+getFormValue()==""+placeholder 显示；setTime(9,30) 后 isEmpty()==false；setFormValue("") 进空态；区间监听钉——setTimeRangeChangeListener→startPanel onPick→回调收到（载荷区分起止侧）；**构造恒有值零破坏钉**：new 后 isEmpty()==false）。InputNumber 同款四钉（clear→getValueOrNull()==null+getFormValue()==""；setTimeValue 等价口后非空；构造恒有值钉）。
- [ ] **Step 2: 实现**：统一模式（构造恒有值→clear 置空态标志→getFormValue 空态分支返 ""→placeholder :573 token 空态显示→setFormValue("") 进空态）；TimePicker 单值 set 标志+区间监听广播（载荷带侧别枚举或起止标志——javadoc 写死）。
- [ ] **Step 3: 转绿+变异抽查**（TimePicker 删 set 标志→clear 钉红；InputNumber 删空态分支→getValueOrNull 钉红，落盘）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-T5——TimePicker 可空语义（构造恒有值零破坏+clear/isEmpty/占位）+区间两面板广播+InputNumber 可空（getValueOrNull/clear/占位）——getFormValue 空态分支随 CHANGELOG 声明"`

### Task 6: 交付面收口

**Files:**
- Modify: demo 各件并入既有页；`docs/components/` 输入域 11 篇（实际篇名 `ls docs/components/`）+**timepicker.md W9「无空态」句更新**；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T5 全部 Produces。

- [ ] **Step 1: demo 实景**（各件一景；强持有纪律；i18n 四源）。
- [ ] **Step 2: docs 11 篇方法节**（示例真编译+**注释值实跑核对**——W9 教训）+offline 同步+Python 扫描（幽灵=0+新名全入）+CHANGELOG [未发布] 条目（置段首；两处契约变化声明）。
- [ ] **Step 3: 门禁+Commit**：`git commit -m "docs(ui,demo): W12-T6——输入域收尾交付面（demo 实景/docs 11 篇含 W9 无空态句更新/offline 扫描/CHANGELOG 契约变化声明）"`
