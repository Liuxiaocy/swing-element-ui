# 长尾 Wave13 表单/勾选/日历收尾 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 表单/勾选/日历域收尾 31 API——三处 javadoc 裁定推翻（Upload×2/Slider）+重件四项（Upload 拒绝语义/Checkbox.Group/Calendar 三件/Rate displayValue）+轻中件批量。

**Architecture:** 三推翻均按 spec 裁定落（接口 default 方法零破坏/合成条目绕过 dispatch/setter 重钳）；重件读既有装配路径落位（Radio 钩子已备/AstHeatmap tooltip 平移/Calendar int↔YearMonth 换算）。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+dispatchEvent 直派交互钉）。

**Spec:** `docs/superpowers/specs/2026-11-15-w13-form-selection-calendar-design.md`

## Global Constraints

- 纯新增为主；三处推翻均 CHANGELOG 声明（T6 落）；Listener 接口加 **default 空实现**（零破坏）
- 可空/拦截类语义 javadoc 写死（非 provider 裸件不触发/程序式不约束/达限阻断回调不触发/仅鼠标拖拽置位）
- 交互钉一律 **dispatchEvent 直派**（真窗焦点授予前置；勿用 java.awt.Robot——游戏反作弊吞合成输入）
- **变异日志落盘**（AssertionError 原文+md5 与 green 互异）；RED=编译红；探针不入库
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED；**GATE_EXIT 落盘**）；成片鼠标/键盘钉失败先 tasklist 查 UAGame.exe（在跑即环境致因按挂账口径报告）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- i18n 新键四源同步；offline 扫描 Python 字节口径（非捕获组 `(?:set|add|remove|clear)[A-Z]\w*`）
- 分支 `feat/w13-form-selection-calendar`；提交信息中文随库内先例；不改 progress.md

---

### Task 1: Form setFieldRules + DynamicForm 联动监听

**Files:**
- Modify: `src/org/swelement/ui/AstForm.java`（setFieldRules——规则替换+错误显示联动；字段适配器挂载点 :445 区域）
- Modify: `src/org/swelement/ui/AstDynamicForm.java`（addFieldChangeListener 转发/继承）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstForm.setFieldRules(String,AstForm.Rule...)`；`AstForm.addFieldChangeListener(BiConsumer<String,String>)`（label,新值；DynamicForm 继承）。

- [ ] **Step 1: RED**——setFieldRules 钉（替换后 validate 按新规则判定+旧错误清除+label 未命中 IAE 随先例）；联动监听钉（provider 件 setValue→回调 (label,newValue)；非 provider 裸件 setText 不触发——javadoc 口径钉）。
- [ ] **Step 2: 实现**——setFieldRules 复用 addField 的规则存储路径整体替换；联动=A5 WeakListenerList+addField 时逐 provider 类型挂适配器（AstInput addChangeListener/AstSwitch/Checkbox/TriState/AutoComplete/Rate/AstTextArea getDocument——读各件既有监听口落适配表；**裸 JTextField 不挂**）。
- [ ] **Step 3: 转绿+变异落盘**（删适配表一类型→联动钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W12-W13——AstForm setFieldRules 规则整体替换+addFieldChangeListener 异构适配器（裸件不触发 javadoc 写死）"`

### Task 2: Radio Group 两件 + Slider 四件（推翻裁定）

**Files:**
- Modify: `src/org/swelement/ui/AstRadio.java`（Group.addChangeListener :179 区/setSelectedIndex/getSelectedIndex）
- Modify: `src/org/swelement/ui/AstSlider.java`（setStep/getStep 接键盘 :241/滚轮；setMin/setMax——**推翻「构造定格」**：value 重钳+thumb 重定位+repaint；getValueIsAdjusting 暴露 dragging :77；**W11 javadoc「构造定格」句随改**）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `Group.addChangeListener(Consumer<AstRadio>)/setSelectedIndex(int)/getSelectedIndex()`；`AstSlider.setStep(double)/getStep()/setMin(double)/setMax(double)/getValueIsAdjusting()`。

- [ ] **Step 1: RED**——Group 索引钉（setSelectedIndex(1)→getSelected()==radios[1]+getSelectedIndex()==1；越界 IOOBE）；组回调钉（选择变化→Consumer 收到选中件）；Slider 钉（setStep(5)→键盘 ↑ 步进 5；setMin(20)→value<20 钳 20+thumb 重定位；setMin>max IAE；拖拽中 getValueIsAdjusting()==true/释放后 false——dispatchEvent MOUSE 直派）。
- [ ] **Step 2: 实现**（census 锚点：Radio hook :236 薄封装；Slider step 双处接入+min/max 重钳——**W11 javadoc「构造定格」句更新**）。
- [ ] **Step 3: 转绿+变异落盘**（Slider 删重钳→钳制钉红；删 step 接入→步进钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W13-T2——Radio Group 索引口+整组回调/Slider setStep·setMin·setMax（推翻构造定格口径——value 重钳）+getValueIsAdjusting"`

### Task 3: TriStateCheckBox text + Switch beforeChange + Rate displayValue

**Files:**
- Modify: `src/org/swelement/ui/AstTriStateCheckBox.java`（text 字段+绘制+`(String text)` 构造/setText——a11y 合成「text+态名」）
- Modify: `src/org/swelement/ui/AstSwitch.java`（setBeforeChange——五路翻转入口拦截；程序式不约束）
- Modify: `src/org/swelement/ui/AstRate.java`（setDisplayValue 只读展示值另立存储+显示串第三分支+setReadOnly 联动）
- Test: 三文件 selfCheck

**Interfaces:**
- Produces: `AstTriStateCheckBox(String text)/setText(String)`；`AstSwitch.setBeforeChange(Predicate<Boolean>)`；`AstRate.setDisplayValue(float)`。

- [ ] **Step 1: RED**——TriState text 钉（构造带 text→绘制含文本+首选宽度变化+a11y 合成「标签, 状态名」）；Switch 拦截钉（beforeChange 返回 false→点击/拖拽/键盘三路均不翻转、程序 setSelected 不受约束；null predicate=无拦截）；Rate 钉（setDisplayValue(3.7f)→显示 3.7 且只读态；setValue(3.7) 仍 IAE——精度断言未破）。
- [ ] **Step 2: 实现**（census 锚点：TriState 无 text 字段纯方框——加字段+绘制参照 AstCheckbox 文本形态；Switch 五路=点击/拖拽落定/键盘空格/程序/表单——前三路拦截后两路不拦；Rate 存储分离）。
- [ ] **Step 3: 转绿+变异落盘**（Switch 删拖拽拦截→三路一致钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W13-T3——TriStateCheckBox 文本形态/Switch setBeforeChange 五路拦截（程序式不约束）/Rate setDisplayValue 只读展示（绕过精度断言另立存储）"`

### Task 4: Upload 三件 + setEnabled 级联（两处推翻裁定）

**Files:**
- Modify: `src/org/swelement/ui/AstUpload.java`（Listener.onRemoved **default 空实现**+addRemoveListener；RejectReason 枚举+addRejectListener 三路径；addUploadedItem 合成 SUCCESS 条目绕过 dispatch；setEnabled 级联压过 syncHeader）
- Test: 同文件 selfCheck

**Interfaces:**
- Produces: `Listener.onRemoved(Item)`（default）；`addRemoveListener(Listener 或独立口——按库内惯例定，报告注明)`；`RejectReason` 枚举（OVER_LIMIT/FILTERED_OUT）+`addRejectListener(BiConsumer<File,RejectReason>)`；`addUploadedItem(String,long)`；setEnabled 级联。

- [ ] **Step 1: RED**——onRemoved 钉（按钮删除/程序 remove(Item) 双路回调）；reject 钉（超限文件→OVER_LIMIT 回调+acceptFilter 滤除→FILTERED_OUT 回调——三路径各一钉）；addUploadedItem 钉（回显条目出现 SUCCESS 态+**不触发 onChanged**——绕过 dispatch 实证）；级联钉（setEnabled(false)→pickBtn/clearBtn/拖入均禁——**syncHeader 写回后仍禁**）。
- [ ] **Step 2: 实现**（census 锚点：Listener :188 接口加 default；remove(Item) :458 挂回调；addFiles :348-388 三拒绝点接入；合成条目 :211 构造器路径；syncHeader :732 加 enabled 门）。
- [ ] **Step 3: 转绿+变异落盘**（删合成条目绕 dispatch 守卫→onChanged 误触发钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W13-T4——Upload onRemoved（推翻移除不触发裁定）+RejectReason 拒绝三路径+addUploadedItem 合成回显（收窄不伪造裁定）+setEnabled 级联压过 syncHeader"`

### Task 5: Checkbox.Group 全族 + Calendar 三件

**Files:**
- Modify: `src/org/swelement/ui/AstCheckbox.java`（Checkbox.Group 静态嵌套类：add/remove/getSelectedItems/setSelectedItems/setMin/setMax/addChangeListener——分号拼接串约定；达限阻断+回调不触发）
- Modify: `src/org/swelement/ui/AstCalendar.java`（addMonthChangeListener A5+getDisplayedYearMonth/setDisplayedMonth int↔YearMonth；setFirstDayOfWeek 表头重排+偏移重算；setDayRenderer/setDateMarkers 最小接口+默认回退）
- Test: 两文件 selfCheck

**Interfaces:**
- Produces: `AstCheckbox.Group` 全族；`AstCalendar.addMonthChangeListener(BiConsumer<YearMonth,YearMonth>)/getDisplayedYearMonth()/setDisplayedMonth(YearMonth)/setFirstDayOfWeek(int)/setDayRenderer(DayRenderer)/setDateMarkers(Map<LocalDate,Marker>)`（接口形态实施时以最小面落定，报告注明）。

- [ ] **Step 1: RED**——Group 钉（add 两件→setSelectedItems("甲;乙") 回显→getSelectedItems()=="甲;乙"；达限钉：setMax(1) 已选 1 再勾第 2 件→阻断+回调不触发计数==0；整组回调钉）；Calendar 钉（setDisplayedMonth(YearMonth)→网格切换+回调收到 (old,new)；setFirstDayOfWeek(MONDAY)→表头「一 二 … 日」+首日偏移重算——3 日格子落位断言；renderer/marker 钉——自定义 paint 委托被调+默认回退既有三态）。
- [ ] **Step 2: 实现**（census 锚点：Radio Group :179 形态参照；Calendar :46 裸 int 字段换算+dateListeners :59 A5 先例+表头 :32 硬编码重排）。
- [ ] **Step 3: 转绿+变异落盘**（Calendar 删偏移重算→周一起始钉红；Group 删达限阻断→计数钉红）。
- [ ] **Step 4: 门禁+Commit**：`git commit -m "feat(ui): W13-T5——Checkbox.Group 多选族（分号串约定+达限阻断）/Calendar 月份监听+显示月口+周起始+DayRenderer·DateMarkers（默认回退既有三态）"`

### Task 6: 交付面收口

**Files:**
- Modify: demo 各件并入既有页（强持有+i18n 四源）；`docs/components/` 表单/勾选/日历域篇（实际篇名 `ls docs/components/`）+**W11 Slider javadoc「构造定格」句更新核对**（T2 已随代码落——T6 核 docs 同步）；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1-T5 全部 Produces。

- [ ] **Step 1: demo 实景**（各件一景）。
- [ ] **Step 2: docs 方法节**（示例真编译+注释值实跑核对——W9 教训；三推翻声明与 src javadoc 更新核对一致）+offline 同步+Python 扫描（幽灵=0+新名全入）+CHANGELOG [未发布] 条目置段首（三处推翻声明）。
- [ ] **Step 3: 门禁+Commit**：`git commit -m "docs(ui,demo): W13-T6——表单勾选日历收尾交付面（demo 实景/docs 方法节三推翻声明/offline 扫描/CHANGELOG）"`
