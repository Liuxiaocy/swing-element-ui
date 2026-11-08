# A2 选择器禁用生效与级联回填设计

- **日期**：2026-11-08
- **状态**：待审阅
- **来源**：《组件功能 API 完备性全局检查报告》批次 A 第三个子项目（A3/A1 已落地）
- **分支**：`feat/a2-picker-enablement`（自 main@01b3c7f）
- **遵循**：`docs/superpowers/specs/component-design-guidelines.md`

## 1. 目标

四个选择器（AstDatePicker / AstTimePicker / AstCascader / AstColorPicker）的 setEnabled 真正生效（级联内层触发件 + 弹层开合门 + 禁用视觉）；AstDatePicker 支持日期禁用（setDisabledDate + min/max 便捷重载）；AstCascader 支持编辑回填（setSelectedPath(s) + setFormValue 真回填）。连带修复 AstForm.setFieldEnabled 对四件的只读展示失效。

## 2. 现状与问题（已核实）

| 组件 | 触发结构 | 禁用现状 | 其他 |
|---|---|---|---|
| DatePicker | `invoker`（AstButton，:64/:123）ActionListener→toggle（:132） | 无 setEnabled 覆写：invoker 不级联、showDatePicker(:630)/toggle(:704) 无门——禁用后仍弹仍改值 | 无任何日期禁用机制；选择汇聚点 onDayClick(:772)（日格 :1129 / footer 今天 :1131 / 键盘 Enter :617 三路）+ applyShortcut(:1170/:1209) |
| TimePicker | 外层自身即触发框（mousePressed→toggle :107） | 同上无门 | — |
| Cascader | 内层 TriggerField，mousePressed→toggle（:636） | 交互无门 | `setFormValue(v) { clear(); }`（:570）忽略传入值——AstForm 回填/重置出错（审计 P0） |
| ColorPicker | 内层触发框 | **:355 的门查错对象**（`if (isEnabled())` 查的是内层触发件自己的 enabled，外层 setEnabled 未级联，门恒开） | — |

数据结构事实：Cascader 单选 `selectedPath: List<Option>`（:136）、多选 `checkedLeaves`（叶集合，collectCheckedPaths :333 遍历）；getFormValue（:553-564）单选 `" / "` 连接标签、多选路径内 `"/"` 连接、路径间 `","` 连接；clear()（:540-548）刷新链 = selectedPath/checkedLeaves 清空 + updateInvokerText + 弹层开着则 rebuildColumns/updatePopupSize/relayout + repaint。

AstForm.setFieldEnabled（:754）= 外层 setEnabled——本批修完，表单只读展示自动成立。

## 3. 范围

**做**：
- 四件 setEnabled 生效（§4.1）
- DatePicker setDisabledDate(Predicate) + setMinDate/setMaxDate（§4.2）
- Cascader setSelectedPath / setSelectedPaths / setFormValue 真回填（§4.3）
- 文档四页 + CHANGELOG；全量门禁

**不做**：
- TimePicker 表单集成（FormValueProvider/空值）——批次 C
- Cascader P1/P2 组（Option 值字段、setOptions、Option.setDisabled、setCheckStrictly、filterable 等）
- DatePicker setPickerType（月/年/周）、可输入触发框
- ColorPicker P2 组（showAlpha、拖动区分、清空按钮等）
- 演示页与 i18n
- 版本号（批次 A 发布时统一 1.12.0）

## 4. API 设计

### 4.1 setEnabled 真正生效（四件统一）

```java
@Override public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    <触发件>.setEnabled(enabled);        // 级联（TimePicker 无内层触发件，省此行）
    if (!enabled && open) hideXxx();     // 禁用瞬间弹层开着 → 立即收起
}
public void showXxx()  { if (!isEnabled()) return; ...原体... }
public void toggle()   { if (!isEnabled()) return; ...原体... }
```

| 组件 | 级联目标 | 门 | 附带 |
|---|---|---|---|
| DatePicker | invoker（AstButton） | showDatePicker/toggle | invoker 禁用视觉由 AstButton 既有渲染承担 |
| TimePicker | —（外层即触发框） | showPicker/toggle | — |
| Cascader | 内层 TriggerField | showCascader/toggle | — |
| ColorPicker | 内层触发框 | showColorPicker | **:355 门改查外层 isEnabled**（与级联双保险） |

**语义边界（沿 A3 口径）**：禁用只拦弹层开合（点击/程序 toggle/showXxx 全拦）；**值设置不受禁用影响**（setDate/setTime/setColor/setSelectedPath/setFormValue 照常）——表单只读回填场景。

### 4.2 DatePicker 日期禁用

```java
public void setDisabledDate(Predicate<LocalDate> p);   // null 清除
public void setMinDate(LocalDate min);                 // 便捷重载
public void setMaxDate(LocalDate max);
```

单一状态源 `disabledDatePredicate`；min/max 内部组合为谓词，与 setDisabledDate 混用时**后者被覆盖**（javadoc 写明）。五个生效点：

1. CalendarPanel 绘制：禁用日走既有禁用文字口径（textRegular 对面板底，AstButton 禁用态同款 AA 口径），无特殊底色；
2. onDayClick 入口门：禁用日 no-op（弹层保持开着）；
3. footer「今天」：被②覆盖；
4. applyShortcut：落点日被禁 → 整条快捷不应用；
5. 键盘 Enter：被②覆盖；导航可路过禁用日、不可选定（Element 同款）。

区间模式两端同谓词；已 setDate 的值落在禁用日**不回退**（程序设值不受禁用约束）。

### 4.3 Cascader 回填

```java
public boolean setSelectedPath(List<String> labels);      // 单选：整条命中→选中并 true；未命中→状态不变 false。多选模式下 IAE
public boolean setSelectedPaths(List<List<String>> paths); // 多选：逐条匹配到叶，命中至少一条→true。单选模式下 IAE
```

- 匹配：按标签从根逐级 equals 定位 Option 链；命中后走 clear() 同款刷新链。
- **setFormValue 从「只清空」改为真回填**（getFormValue 逆函数）：
  - 单选按 `" / "` 拆、多选按 `","` 拆路径+路径内 `"/"` 拆标签 → 委托 setSelectedPath(s)；
  - **替换语义（与 AstSelect :905-911 同款）**：先清空再置命中项；空串/null → 清空；未命中的路径忽略不抛。
  - **[与已确认设计的偏差，controller 修正]** 第 3 节口头确认时曾定「非空全未命中→不动现值」；核实 AstSelect 先例实为替换语义（清空+置命中，全未命中→空）——为家族一致性改为同款。往返恒等断言照常成立（getFormValue→setFormValue→getFormValue 不变）。

## 5. 行为

### 5.1 行为变化（四处，均修复方向，CHANGELOG 声明）

1. 四件禁用后弹层不可开（原可开是缺陷）；禁用瞬间开着的弹层自动收起；
2. ColorPicker :355 门从内层判断改为外层（禁用真生效）；
3. Cascader setFormValue 从无条件清空改为真回填；
4. DatePicker 新增禁用日后，原本可选的日期可能不可选（新能力，非破坏）。

### 5.2 线程与纪律

- 新 API 均为 EDT 约定（同 Swing）；谓词在绘制/点击时同步调用（EDT 上，javadoc 注明勿做耗时操作）；
- IAE 口径：setSelectedPath(s) 模式不符/null 参数 → IAE；setDisabledDate(null) = 清除（非 IAE，便捷清除语义）。

## 6. 颜色方案与对比度

零新增自创颜色：禁用触发框视觉=各触发件既有禁用渲染；禁用日文字= textRegular 对面板底（AstButton 禁用态既有口径）。selfCheck 断言：禁用日文字 AA、禁用触发框文字 AA（既有断言复用， DatePicker 补禁用日一条）。

## 7. 动画

零新增：弹层收起走既有 hideXxx 动画；禁用态切换无过渡（按钮既有行为）。

## 8. 自检方案（TDD）

- **四件禁用四路**（每件）：触发框点击不弹（合成点击或 invoker.doClick 后 isOpen()==false）、程序 toggle()/showXxx() 不弹、值设置照常（禁用下 setDate/setTime/setColor/setFormValue 改值成功）、禁用瞬间弹层收起（开着→setEnabled(false)→isOpen false）。DatePicker/TimePicker/ColorPicker/Cascader 各一组。
- **DatePicker 日期禁用八断言**：渲染采样（禁用日 vs 正常日文字色不同且禁用色 AA）、禁用日点击 no-op（值不变+弹层仍开）、今天禁用时 footer no-op、快捷落禁用日整条不应用、键盘 Enter 落禁用日 no-op、setMinDate 边界（min 当天可选/前一天禁）、setMaxDate 边界、null 清除恢复。
- **Cascader 回填九断言**：单选命中/未命中、多选全中/部分中/全不中（替换语义→空）、模式 IAE ×2、空串清空、往返恒等 ×2（单/多选）、AstForm 联动（setFieldEnabled(false)+setFormValue 回填成功且弹层打不开）。
- **回归**：四件既有选值/快捷/clear 用例、AstForm/AstDynamicForm 自检全绿。
- **全量门禁** run-checks ALL PASSED。

## 9. 文档

| 文件 | 改动 |
|---|---|
| datepicker.md | setDisabledDate/min/max + 禁用行为小节 |
| timepicker.md / colorpicker.md | 禁用行为小节 |
| cascader.md | setSelectedPath(s)/setFormValue 回填小节 + 禁用行为 |
| docs/api 相关页（执行时核对选择器归属页） | 同步条目 |
| CHANGELOG.md | [未发布] 新条目（含 §5.1 四处行为变化声明） |

示例过 DocSnippetCheck 真编译。

## 10. 演示页

无改动。

## 11. 兼容性

全部新增 API；§5.1 四处行为变化均属缺陷修复方向、CHANGELOG 如实声明。现有依赖「禁用仍可弹」的代码不存在（grep 验证时机：T1 落地时全库 grep setEnabled 对四件的调用点确认无依赖）。

## 12. 验收标准

- 四件禁用后：触发框灰、点击/程序开合全拦、值照常可设、开着的弹层自动收起；
- DatePicker setDisabledDate 五生效点全通、边界与清除正确、禁用日 AA；
- Cascader 单/多选回填与往返恒等、AstForm 只读回填联动成立；
- 第 8 节断言、全量门禁与文档门禁通过。
