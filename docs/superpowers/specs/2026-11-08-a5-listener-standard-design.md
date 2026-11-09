# A5 监听器注册规范统一设计

- **日期**：2026-11-08
- **状态**：待审阅
- **来源**：《组件功能 API 完备性全局检查报告》批次 A 第五个（最后一个）子项目（A3/A1/A2/A4 已落地）
- **分支**：`feat/a5-listener-standard`（自 main@e01f6d8）
- **遵循**：`docs/superpowers/specs/component-design-guidelines.md`（本批将新增「监听器注册规范」节）

## 1. 目标

20 个组件、25 个单槽监听器槽位统一为「add/remove 成对 + 弱引用多播」规范；旧 setter 保留原行为标弃用；规范写入组件设计指南与 listener-lifecycle 论文；顺带修复两处名实不符（Mentions 的伪 add、Steps 的未接线监听器）。

## 2. 现状与问题（已核实）

- 全库 25 个槽位为**单槽覆盖式**（直赋值字段 + 单 fire 点），二次注册互相顶掉、多模块订阅须自行聚合、部分传 null 抛 IAE 无法注销——审计共性模式 3「监听器单槽、不可多播、不可移除」。
- **AstMentions**：`addMentionListener`（:123）名为 add 实为单槽直赋（:52/:275）。
- **AstSteps**：`stepClickListener` 字段存在（:109）、setter 存在（:307），**但从未接线**（无命中检测派发——A1 批审计实测触发 0 次）。
- **AstTable**：行点击/双击/粘贴三槽在内核单槽（AstTableCore :229/:231/:272，setter :669 包私有），门面直通——`addCellEditListener`（批一）已有「门面多播聚合、内核单槽为聚合点」先例。
- 已合规不动：AstSelect/AstSegmented/AstSlider/AstCheckbox/AstSwitch/AstInput 族（TextFieldSupport）/AstMessage/Notification 等。

## 3. 范围

**做**：§4.2 清单 20 组件 25 槽位的统一；规范三处落地（§4.4）；Mentions/Steps 两处名实修复；文档与 CHANGELOG；全量门禁。

**不做**：动作型单回调（setOnFinished/setOnCancel/setOnQuery/setOnSubmit 等——规范中明确归 setOn 族）；已合规组件；新增监听（如图表点击——后续批次）；演示页与 i18n；版本号（批次 A 发布统一 1.12.0）。

## 4. API 设计

### 4.1 统一配方

```java
/** 注册监听（弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。null 抛 IAE。 */
public void addXxxListener(XxxListener l);
/** 注销监听。null/未注册 = 无操作幂等。 */
public void removeXxxListener(XxxListener l);
```

- 弱引用多播：`org.swelement.core.WeakListenerList`（库内既有）；fire 点 `snapshot()` 简单循环，**不逐个 try/catch**（组件级多播家族既有口径；全局资源广播才隔离——listener-lifecycle 论文分工不变）；
- **旧 setter 保留原语义 + `@Deprecated`**：分离双轨——旧单槽字段保留为 legacy 槽，fire 时 legacy 先于多播列表；旧 setter 的 null 行为**逐组件核实原样保留**（抛 IAE 的继续抛、清除的继续清）；
- **Mentions 特例**：旧名 `addMentionListener` 直接修正为真追加（原二次调用覆盖→追加，语义修复）+ 补 `removeMentionListener`；
- **Steps 特例**：顺带接线（命中检测派发——旧 setter 从不触发改真触发）。

### 4.2 组件清单（20 组件 25 槽位）

| 组件 | 旧 → 新 | 特记 |
|---|---|---|
| AstInputNumber | setValueListener → add/removeValueListener(Consumer&lt;Double&gt;) | |
| AstRate | setValueListener → add/removeValueListener(Consumer&lt;Float&gt;) | null 抛 IAE 原样 |
| AstCollapse | setChangeListener → add/removeChangeListener(Consumer&lt;int[]&gt;) | null 抛 IAE 原样 |
| AstMentions | addMentionListener → 真追加 + removeMentionListener | 语义修复 |
| AstTransfer | setChangeListener → add/removeChangeListener | |
| AstShellPage | setOnPageChanged → add/removePageChangeListener(Consumer&lt;String&gt;) | setOn 名但事件类 |
| AstTree ×3 | setNodeClick/Double/Toggle → add/removeNodeClick(Double/Toggle)Listener | |
| AstTreeSelect | selectionListener → add/removeSelectionListener(Consumer&lt;String&gt;) | |
| AstColorPicker | setColorListener → add/removeColorListener | |
| AstCascader | setSelectionListener → add/removeSelectionListener(Consumer&lt;List&lt;String&gt;&gt;) | |
| AstDatePicker | setDateChangeListener → add/removeDateChangeListener | |
| AstTimePicker | setTimeChangeListener → add/removeTimeChangeListener | |
| AstCalendar | setDateListener → add/removeDateListener(Consumer&lt;int[]&gt;) | |
| AstBreadcrumb | setItemClickListener → add/removeItemClickListener | |
| AstSearchInput | setSearchListener → add/removeSearchListener | |
| AstScanField | setScanListener → add/removeScanListener | 去重窗口语义不动 |
| AstGantt | setScheduleListener → add/removeScheduleListener(ScheduleListener) | 接口型 |
| AstAlarmPanel | setAlarmListener → add/removeAlarmListener(AlarmListener) | 接口型三回调 |
| AstSteps | setStepClickListener → add/removeStepClickListener | **含接线修复** |
| AstTable ×3 | setRowClick/RowDoubleClick/Paste → add/remove 三对 | 门面聚合、内核单槽=聚合点（addCellEditListener 先例） |

### 4.3 任务分组（同形批量）

T1 定配方（InputNumber/Rate/Collapse/Mentions/Transfer——含 GC 哨兵钉样板全套）；T2（Tree×3/TreeSelect/ColorPicker/Cascader/DatePicker）；T3（TimePicker/Calendar/Breadcrumb/SearchInput/ScanField）；T4（Gantt/AlarmPanel/Steps 含接线/Table 三槽/ShellPage）。T2-T4 复制配方跑标准四断言+旧 setter 回归。

### 4.4 规范落地

1. `component-design-guidelines.md` 新增「监听器注册规范（A5）」节：事件类=add/remove 成对 + WeakListenerList + add(null) IAE/remove 幂等；动作型单回调=setOnXxx；**新组件检查单加一行**；
2. `docs/deep-dive/listener-lifecycle.md` 补「组件级注册规范（A5 统一）」小节；
3. 各组件文档页方法表补新 API + 旧 setter 弃用标注。

## 5. 行为

- 新 API：EDT 约定随各组件现状（不新增承诺）；fire 顺序=legacy 槽先、多播列表按注册序；
- 兼容：旧 setter 行为逐字不变（含 null 语义）。

### 5.1 行为变化（两处，均名实修复，CHANGELOG 声明）

1. AstMentions `addMentionListener` 二次调用从覆盖改为追加；
2. AstSteps `setStepClickListener` 从不触发改为真实触发（点击命中检测派发）。

## 6. 颜色方案与对比度

零新增视觉状态。无新增对比度断言义务。

## 7. 动画

零新增。

## 8. 自检方案（TDD）

- **T1 样板全套**（每槽位）：双监听都触发（按注册序）；后注册不覆盖；remove 幂等（null/未注册）；add(null) IAE；旧 setter 行为逐字回归（含 null 语义分支）；**GC 哨兵钉一条**（无强引用监听器回收后不再触发——哨兵法，确认发生过 GC）；
- T2-T4：标准四断言 + 旧 setter 回归；
- 特例钉：Mentions 二次 add 追加（两监听都收）；Steps 点击真触发（合成点击 + 命中索引正确）；Table 三槽门面多播（双监听都收、内核聚合点行为不变）；
- 回归：20 组件既有自检 + 消费方（CrudPage/ShellPage/各演示消费点）全绿；全量 run-checks ALL PASSED。

## 9. 文档

| 文件 | 改动 |
|---|---|
| 20 个组件文档页 | 方法表补 add/remove 对 + 旧 setter 弃用标注 |
| docs/superpowers/specs/component-design-guidelines.md | 新增「监听器注册规范（A5）」节 + 新组件检查单一行 |
| docs/deep-dive/listener-lifecycle.md | 补「组件级注册规范（A5 统一）」小节 |
| docs/api 相关页（执行时核对） | 同步 |
| CHANGELOG.md | [未发布] A5 条目（含两处行为修复声明） |

## 10. 演示页

无改动（旧 API 全保留，演示零改动）。

## 11. 兼容性

全部新增 API；旧 setter 保留原行为标弃用——下游零改动。两处行为变化均属名实修复（§5.1）。

## 12. 验收标准

- 20 组件 25 槽位全部具备 add/remove 弱引用多播；旧 setter 行为逐字不变；
- Mentions/Steps 名实修复落地且各配钉；
- 规范三处落地（指南节/检查单/论文小节）；
- 第 8 节断言、全量门禁与文档门禁通过。
