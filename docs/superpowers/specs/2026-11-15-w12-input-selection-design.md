# 长尾 Wave 12：输入与选择收尾 设计

- **日期**：2026-11-15
- **状态**：已批准（六波分解经用户确认；W12 两节设计均经确认；三处硬坑裁定随本 spec 落定）
- **来源**：长尾收官分解方案（2026-11-14 批准）+W12 核实普查（2026-11-15，37 主 API/11 组件/2 条已在划出/3 硬坑 2 次坑）
- **分支**：`feat/w12-input-selection`（自 main@4eb9b0d）
- **性质**：新增输入域 API 族——轻中件批量+重件四项+三处契约裁定

## 1. 轻中件（机械批量，~22 API/11 文件）

| 组件 | API | 锚点/要点 |
|---|---|---|
| AstInput | `setEditable(boolean)/isEditable()` | 转发内层 field.setEditable |
| AstTextArea | `setMaxLength(int)`（DocumentFilter+字数统计）·`setEditable(boolean)` | 抄 AstInput 先例 :831/:866/:884 |
| AstInputNumber | `setRange/setStep`+`getMin/getMax/getStep` | 字段已有 :54 纯补口子 |
| AstScanField | `signalError()` | 公开转发私有 startPulse :183 |
| AstSearchInput | `setEnabled` 覆写级联（input+button） | AstInput :1111 先例 |
| AstAutoComplete | `setSuggestionProvider(Function<String,List<String>>)`（Debouncer 防抖+后台线程）·`setSuggestions(List<T>,Function<T,String>)` 对象候选 | 2 参重载与既有 1 参无冲突；完成回调提炼值广播 |
| AstMentions | `setItems(List<T>,Function)/getMentionedItems()`·`setEnabled` 级联·`setSearchListener(BiConsumer)` | 对象载荷新通道；getMentioned() 保留 |
| AstSelect | `setSelectedValues(Collection)/getSelectedValues()` | 勿复用 setSelectedValue（多选清空语义）；经 getSelected()→Option.value |
| AstCascader | `Option.value`+`getSelectedValues/getCheckedOptions`·`Option.setDisabled(boolean)` | AstSelect.Option :89 形态；setOptionDisabled :653 先例 |
| AstTreeSelect | `setNodeSelectable(Predicate)`·`Node.disabled` | 与多选改造同批 |
| AstDatePicker | `setEditable(true)` 直输解析 | 复挂 setFormValue 解析 :463-485 |
| AstTimePicker | `setTimeRangeChangeListener`（区间两面板 onPick 补广播） | 修正审计缺口：区间路径现不广播 |

钉：逐件「写入→读回/行为一致」两行式+边界；交互钉 dispatchEvent 直派（W11 R4 口径）。

## 2. 三处硬坑裁定 + 重件四项

### 硬坑裁定（契约/文档变化——均 CHANGELOG 声明）

| 坑 | 裁定 |
|---|---|
| TimePicker 可空 | 构造保持恒有值（零破坏）；`clear()` 显式进空态、`isEmpty()`、`setFormValue("")` 进空态（新增分支）、placeholder 空态显示。**W9「无空态」文档随本波更新（文档义务）** |
| Cascader 空列表构造 | 允许空构造（异步加载模式）+`setOptions` 后灌；构造契约放宽=行为变化（selfCheck :1283 断言随改） |
| Select setPlaceholder | 新字段（null→回落 i18n 键 :1747 零破坏）；覆盖显示+a11y；selfCheck :2340 改双口径断言 |

### 重件四项（各配专任务）

| 件 | 设计 |
|---|---|
| AstInputNumber 可空 | 构造恒有值（空→0 零破坏）、`clear()` 进空态、`getValueOrNull()`、`setPlaceholder`（:573 token）、`setFormValue("")` 进空态 |
| AstTreeSelect 多选 | `setMultiple(boolean)`（存储/渲染/回调三面）；`getSelectedNodes()/setSelectedNodes(Collection)`；Node.disabled 渲染守卫 |
| AstDatePicker setPickerType | 枚举 MONTH/YEAR/WEEK 三面板+键盘导航对齐日面板；值语义随粒度（MONTH→"YYYY-MM" 等 javadoc 写死） |
| AstCascader setCheckStrictly | 任意级可选（父子不联动）；勾选/回显/键盘全路径适配 |

## 3. 交付面

demo 各件并入既有页一景；docs 输入域 11 篇方法节（实际篇名为准）+**W9 文档更新义务**（timepicker.md「无空态」句随可空语义更新）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目（两处契约变化+键盘无关的纯新增说明）。

## 4. 任务分组（6 个）

T1＝Input/TextArea/InputNumber setter 组+ScanField/SearchInput（~8）；T2＝AutoComplete+Mentions（~7）；T3＝Select/Cascader 值与选项族+两硬坑（~9）；T4＝TreeSelect 多选+DatePicker 粒度（~5，最重组）；T5＝TimePicker 可空+区间监听+InputNumber 空态（~5）；T6＝交付面。

## 5. 不做

1b（内层 focus 已生效——普查实证）；W13-W17 各域条目；DatePicker setPickerType 的 WEEK 面板如实施中发现体量失控可裁剪（裁剪须报告申报并留长尾，MONTH/YEAR 不可裁）。

## 6. 兼容性

纯新增为主；两处契约变化（Cascader 空构造/TimePicker·InputNumber getFormValue 空态分支）+Select 占位断言更新，全部 CHANGELOG 声明；W9 文档义务登记。
