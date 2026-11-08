# A1 输入族焦点与提交事件设计

- **日期**：2026-11-08
- **状态**：待审阅
- **来源**：《组件功能 API 完备性全局检查报告》（`docs/superpowers/2026-11-07-api-completeness-audit.md`）批次 A 第二个子项目（A3 已落地）
- **分支**：`feat/a1-input-focus`（自 main@8da6bca）
- **遵循**：`docs/superpowers/specs/component-design-guidelines.md`

## 1. 目标

七个输入组件（AstInput / AstTextArea / AstInputNumber / AstFloatField / AstScanField / AstSearchInput / AstAutoComplete）的焦点直达内层文本组件；AstFloatField 补文本变化监听；AstInput / AstFloatField 补回车提交（addActionListener）；清除库内三处「摸内层文本框」的消费端 workaround。

## 2. 现状与问题

| 组件 | 结构 | 焦点现状 |
|---|---|---|
| AstInput | 外层容器 + 内嵌 `field`（JTextField/JPasswordField） | 外层可聚焦（AWT 默认），Tab/点击停在外层空壳；requestFocusInWindow 不达内层 |
| AstTextArea | 外层 + JScrollPane(`area`) | 同上 |
| AstInputNumber | 外层 + `field` | 同上 |
| AstFloatField | 外层 + `field` | 已有「点击任意位置聚焦」（:138），但 requestFocusInWindow 仍停外层；无任何文本变化通知 |
| AstScanField | 继承 AstInput | 私有 `focusTarget()` + autoRefocus；外部无法编程拉回焦点 |
| AstSearchInput | 组合（内嵌 `input: AstInput`） | 转发需两级 |
| AstAutoComplete | 组合（内嵌 `input` + `editor`） | 同上 |

**根因已核实**：AstInput 系全部继承 `AstAbstractComponent`（非 AstInteractiveComponent，无「必须可聚焦」门禁）；光晕/占位符绘制本就由**内层** field 的 FocusListener 驱动（AstInput:267-282），外层自身可聚焦无任何视觉依赖——`setFocusable(false)` 安全。

**消费端 workaround（三处，生产路径）**：
- `AstFormDialog.focusLabel`（:571）与 `AstFormDrawer.focusLabel`（:601）：BFS `findTextComponent` 找内层再 requestFocusInWindow；
- `AstFilterBar.wireTextField`（:292-300）：BFS 找内层挂 DocumentListener（onParamsChanged）与回车 Action（onQuery）。

## 3. 范围

**做**：
- 七组件焦点转发统一配方（§4.1）
- AstFloatField `addChangeListener` / `removeChangeListener`（§4.2）
- AstInput / AstFloatField `addActionListener` / `removeActionListener`（§4.3）
- AstScanField `getFocusTarget()` / `refocus()`；`addActionListener` 覆写为不支持（§4.4）
- 消费端清理：FormDialog / FormDrawer focusLabel、FilterBar wireTextField 改新 API（§5.4）
- 文档七页 + `docs/api/input-select-tree.md` + CHANGELOG

**不做**：
- setEditable / addBlurListener / 焦点监听转发（挂外层的 addFocusListener 语义不变）
- InputNumber 空值 / setRange、placeholder 运行时修改、setClearable 等（后续批次）
- AstTextArea / AstInputNumber 的 addActionListener（Enter=换行 / 已有 setValueListener）
- 演示页与 i18n（焦点/回车无静态演示价值）
- 版本号（批次 A 发布时统一 1.12.0）

## 4. API 设计

### 4.1 焦点转发（七组件统一配方）

```java
@Override public void requestFocusInWindow()          { <inner>.requestFocusInWindow(); }
@Override public void requestFocus()                  { <inner>.requestFocus(); }
@Override public void requestFocus(boolean temporary) { <inner>.requestFocus(temporary); }
@Override public boolean isFocusOwner()               { return <inner>.isFocusOwner(); }
@Override public boolean hasFocus()                   { return <inner>.hasFocus(); }
// 构造期：setFocusable(false)（外层退出 Tab 停靠）；外层 mousePressed → <inner>.requestFocusInWindow()（点击装饰区即进入输入）
```

| 组件 | `<inner>` | 备注 |
|---|---|---|
| AstInput | `field` | ScanField 继承自动获益；建议弹层选完已有的 `field.requestFocusInWindow()` 内部路径不动 |
| AstTextArea | `area` | |
| AstInputNumber | `field` | |
| AstFloatField | `field` | 与既有「点击任意位置聚焦」合并为一套（去重，不双挂） |
| AstSearchInput | 委托 `input.requestFocus*()`（两级级联到 field） | 同组覆写五件套，委托内嵌 AstInput |
| AstAutoComplete | 委托 `input`（或 `editor`，实现取同对象） | 同上 |

`isFocusable()` 不覆写（外层返回 false 是真实状态）；`getFocusable`/遍历相关不新增。

### 4.2 AstFloatField 变化监听（接入 TextFieldSupport）

```java
public void addChangeListener(Consumer<String> l);   // 任何文本变化（键入或程序 setText）多播新文本；弱引用持有；null 抛 IAE
public void removeChangeListener(Consumer<String> l);
```

语义与 AstInput / AstTextArea 既有 addChangeListener 完全同款（`docs/api/input-select-tree.md` 口径）：弱引用多播（匿名 lambda 无外部引用会被 GC 后静默失效，javadoc 注明）；回调线程跟随 setText 调用线程。内部 fire 挂到既有 DocumentListener 插入点（现驱动浮动标签的同一处）。

### 4.3 回车提交（AstInput / AstFloatField）

```java
public void addActionListener(ActionListener l);     // Enter 触发（字段激活语义，Swing JTextField 原生通道）
public void removeActionListener(ActionListener l);
```

- 实现：内层 JTextField 原生 Enter→ActionEvent 通道桥接；外层自持 `WeakListenerList<ActionListener>` 多播（遵守库内监听器生命周期纪律，不裸委托强引用列表）。null 抛 IAE。
- **共存规则**：
  - 建议弹层打开且有高亮项：Enter=选中建议（现状已 consume），ActionEvent 不触发、addActionListener 不回调；
  - 密码框（JPasswordField）：同样触发；
  - actionCommand 不设（JTextField 默认行为）。

### 4.4 AstScanField

```java
public JComponent getFocusTarget();   // 原 private focusTarget() 公开化（内层文本域）
public void refocus();                // getFocusTarget().requestFocusInWindow()——弹窗操作后拉回扫码框
```

- `addActionListener` / `removeActionListener` **覆写为抛 UnsupportedOperationException**（javadoc 指向 `setScanListener`）：扫码枪 Enter 会同时走 scanListener（含去重窗口）与 action 通道，双回调是坑——保守裁定。
- autoRefocus / addNotify 既有逻辑不动（内部改用 getFocusTarget()）。

### 4.5 消费端清理

| 位置 | 改法 |
|---|---|
| AstFormDialog.focusLabel / AstFormDrawer.focusLabel | `field.requestFocusInWindow()` 一行；两者私有 `findTextComponent` 无他用则删除 |
| AstFilterBar.wireTextField | `in.addChangeListener(l -> onTextTouched())` + `in.addActionListener(e -> onQuery.run())` 整体替换 BFS 内层接线；其私有 findTextComponent 仍被自检使用（:650/:656），保留 |

## 5. 行为

### 5.1 行为变化（两处，改进性，CHANGELOG 如实声明）

1. **Tab 顺序**：外层容器不再是 Tab 停靠点——原先 Tab 先停外层空壳再停内层，改后直达内层文本框；
2. **点击外层装饰区**（边框/内边距/前后缀图标区）：原点击无反应或聚焦外层，改后点击即聚焦内层文本框（FloatField 既有行为统一到全家）。

### 5.2 线程与纪律

- addChangeListener / addActionListener 弱引用持有（WeakListenerList 语义）；remove 成对；null 抛 IAE；
- 回调线程：变化监听跟随 setText 调用线程（既有口径）；ActionEvent 在 EDT（Swing 原生通道）。

### 5.3 建议弹层与 action 的顺序

先选建议（consume 拦截 ActionEvent）、后提交——自然顺序，不额外加开关。

### 5.4 参数校验

| 方法 | null | 线程 |
|---|---|---|
| `requestFocus*` / `refocus()` | — | 任意（Swing 语义） |
| `addChangeListener` / `removeChangeListener` | add 抛 IAE；remove 忽略 | EDT 约定同 Swing |
| `addActionListener` / `removeActionListener` | add 抛 IAE；remove 忽略 | EDT |
| ScanField.`addActionListener` | 恒抛 UnsupportedOperationException | — |

## 6. 颜色方案与对比度

零新增视觉状态：焦点光晕/占位符绘制路径不动（仍由内层 FocusListener 驱动）；外层 setFocusable(false) 不影响任何绘制分支（已核实无 `isFocusable()` 绘制依赖）。selfCheck 不需新增对比度断言（无新颜色）。

## 7. 动画

零新增：光晕动画既有（focusProgress 通道）；本设计不触碰动画层。

## 8. 自检方案（TDD：先写会失败的断言）

**断言形态裁定**：
- 焦点类断言在**可见 JFrame** 内做（库内 AstDialog/AstDrawer selfCheck 同款先例）：`requestFocusInWindow()` → `edtAwait(() -> field.isFocusOwner())`；
- Tab 停靠点经 `FocusTraversalPolicy` 离屏计算（`getComponentAfter(container, someComponent)` 序列），断言外层不在其中——离屏稳定，避免真实 Tab 事件平台差异；
- 键盘事件投递复用 AstDialog `pressKey` 范式（postEvent 到队列）。

**各组件新增断言**：
- **AstInput**：①requestFocusInWindow → field.isFocusOwner，外层 isFocusOwner()==false；②hasFocus() 镜像内层；③Tab 序列不含外层、含 field；④点击外层装饰区（bounds 内非 field 区投点）→ field 获焦；⑤addActionListener：聚焦投 ENTER → 计数回调，remove 后不再；⑥建议弹层高亮时 ENTER → 选建议、action 计数为 0；⑦addActionListener(null) IAE。
- **AstTextArea / AstInputNumber**：①③（焦点转发 + Tab）+ 点击装饰区。
- **AstFloatField**：①③④；addChangeListener：setText → 回调新值（两次 setText 两次回调）、remove 生效、null IAE；addActionListener 同 Input⑤；既有「点击任意位置聚焦」用例不回归。
- **AstScanField**：getFocusTarget() instanceof JTextComponent（既有断言迁移）；refocus() 代码在位（离屏不可断言真实聚焦——沿用 ScanField Ruling-2 口径）；addActionListener 抛 UOE。
- **AstSearchInput / AstAutoComplete**：requestFocusInWindow 委托断言（外层调用后内层 AstInput 的 field.isFocusOwner）。
- **消费端回归**：AstFormDialog（校验失败首错聚焦既有用例）、AstFormDrawer、AstFilterBar（onParamsChanged/onQuery 触发既有用例）全绿。
- **全量门禁**：`run-checks.bat` ALL PASSED。

## 9. 文档

| 文件 | 改动 |
|---|---|
| `docs/components/input.md` | 方法表 + addActionListener + 焦点直达小节 |
| `docs/components/textarea.md` / `inputnumber.md` | 方法表 + 焦点直达 |
| `docs/components/floatfield.md` | 方法表 + addChangeListener/addActionListener + 焦点 |
| `docs/components/scanfield.md` | getFocusTarget/refocus + 「addActionListener 不支持」裁定 |
| `docs/components/searchinput.md` / `autocomplete.md` | 焦点委托说明 |
| `docs/api/input-select-tree.md` | 焦点/回车条目（FloatField 补进清单） |
| `docs/deep-dive/listener-lifecycle.md` | 消费方举例补 FloatField/ActionListener（一句） |
| `CHANGELOG.md` | `[未发布]` 新条目（含两处行为改进声明） |

示例过 DocSnippetCheck 真编译。

## 10. 演示页

无改动（无新 i18n 键）。

## 11. 兼容性

- 全部新增 API；无既有签名变化。
- 两处行为改进（Tab 直达内层、点击装饰区聚焦）在 CHANGELOG 声明——均为审计确认的缺陷修复方向。
- 弱引用监听器纪律与库内既有组件一致，下游若用匿名 lambda 需保持引用（javadoc 注明，与 Input 家族同款提示）。

## 12. 验收标准

- 七组件 requestFocusInWindow 焦点直达内层文本组件；Tab 顺序不含外层空壳；
- FloatField 具备文本变化通知；Input/FloatField 具备回车提交；
- 库内生产代码零「摸内层文本框」workaround（FormDialog/FormDrawer/FilterBar 清理完成，自检代码除外）；
- 第 8 节全部断言、全量门禁与文档门禁通过。
