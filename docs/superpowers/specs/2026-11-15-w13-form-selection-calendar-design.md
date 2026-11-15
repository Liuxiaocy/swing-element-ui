# 长尾 Wave 13：表单/勾选/日历收尾 设计

- **日期**：2026-11-15
- **状态**：已批准（两节设计均经用户确认；三处推翻裁定随本 spec 落定）
- **来源**：长尾六波分解（2026-11-14 批准）+W13 核实普查（2026-11-15，31 API/3 推翻/3 薄封装/2 已在划出）
- **分支**：`feat/w13-form-selection-calendar`（自 main@7e3ea1a）
- **性质**：新增表单/勾选/日历域 API 族——三处 javadoc 裁定推翻+重件四项+轻中件批量

## 1. 轻中件+薄封装（~16 API/8 文件）

| 组件 | API | 锚点/要点 |
|---|---|---|
| AstForm | `setFieldRules(label, rules...)` | 规则整体替换+错误显示联动；DynamicForm 规格化字段走 spec 路径适配 |
| AstDynamicForm | `addFieldChangeListener(BiConsumer<String,String>)` | 异构 provider 件挂适配器；**非 provider 裸件不触发**（javadoc 写死） |
| AstRadio | `Group.addChangeListener(Consumer<AstRadio>)`·`Group.setSelectedIndex/getSelectedIndex` | 包私有钩子 :236 已备薄封装 |
| AstSlider | `setStep/getStep`·`getValueIsAdjusting()` | step 接键盘 :241/滚轮；dragging 字段 :77 已备（**仅鼠标拖拽置位** javadoc 写死） |
| AstCalendarHeatmap | `setTooltipFormatter(BiFunction<LocalDate,Integer,String>)`+悬浮提示·`dateAt(x,y)` 提公开 | 平移 AstHeatmap :286-363 机制；addCellClickListener 已在不计 |
| AstTriStateCheckBox | `(String text)` 构造·`setText` | text 字段+绘制+a11y 合成规则（「text+态名」javadoc 写死） |
| AstSwitch | `setBeforeChange(Predicate<Boolean>)` | 五路翻转入口拦截；**程序式 setSelected/setFormValue 不约束**（javadoc 写死）；veto≠禁用 |

钉：逐件行为钉+边界；交互钉 dispatchEvent 直派口径（W11 R4 延续）。

## 2. 三处推翻裁定 + 重件四项

### 推翻裁定（均 CHANGELOG 声明）

| 坑 | 裁定 |
|---|---|
| Upload onRemoved | 推翻「移除不触发」：`Listener.onRemoved(Item)` **default 空实现**（零破坏）+`addRemoveListener`——按钮/程序删除均回调；javadoc/selfCheck 同步改 |
| Upload addUploadedItem | 收窄「不伪造」：`addUploadedItem(name,size)` 造合成 SUCCESS 条目（**绕过 dispatch** 不触发 onChanged）；用例=回显服务端附件 |
| Slider setMin/setMax | 推翻「构造定格」（W11 javadoc 更新为文档义务）：value 重钳+thumb 重定位+repaint |

### 重件四项

| 件 | 设计 |
|---|---|
| AstUpload 拒绝语义 | `RejectReason` 枚举（OVER_LIMIT/FILTERED_OUT）+`addRejectListener(BiConsumer<File,RejectReason>)` 三路径接入；`setEnabled` 级联（pickBtn/clearBtn/拖入——压过 syncHeader 写回） |
| AstCheckbox.Group 全族 | Group（add/remove/getSelectedItems/setSelectedItems/setMin/setMax/addChangeListener）；取值/回填=分号拼接串（javadoc 写死）；达限拦截=阻断+回调不触发；**Group 不入 FormValueProvider 面（登记）** |
| AstCalendar 三件 | `addMonthChangeListener`+`getDisplayedYearMonth()/setDisplayedMonth()`（int↔YearMonth 换算；A5 照抄 dateListeners :59 先例）·`setFirstDayOfWeek`（表头重排+首日偏移重算）·`setDayRenderer/setDateMarkers`（最小 renderer 接口+默认实现回退既有三态绘制） |
| AstRate setDisplayValue | 只读展示值另立存储（绕过 setValue 精度断言）；显示串第三分支（任意小数）；setReadOnly 联动 |

## 3. 交付面

demo 各件并入既有页一景；docs 表单/勾选/日历域篇方法节（实际篇名为准）+**W11 Slider javadoc「构造定格」句更新**（文档义务）；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目（三处推翻声明）。

## 4. 任务分组（6 个）

T1＝Form setFieldRules+DynamicForm 联动监听；T2＝Radio Group 两件+Slider 四件（推翻裁定）；T3＝TriStateCheckBox text+Switch beforeChange+Rate displayValue；T4＝Upload 三件+级联（两处推翻）；T5＝Checkbox.Group 全族+Calendar 三件；T6＝交付面。

## 5. 不做

2a（DynamicForm 值口——W9 已交）；11b addCellClickListener（改名等价）；Slider setMinimum/setMaximum 命名（用 setMin/setMax 对齐既有 getter）；Checkbox.Group 入 FormValueProvider 面（登记后续）。

## 6. 兼容性

纯新增为主；Listener 接口加 default 方法（零破坏）；三处推翻均 CHANGELOG 声明；Group 不入 provider 面（登记）。
