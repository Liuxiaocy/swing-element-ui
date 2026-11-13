# 批次 C：表单集成（Wave 9）设计

- **日期**：2026-11-13
- **状态**：已批准（两节设计均经用户确认；含 DynamicForm 顺带范围裁定）
- **来源**：审计缺陷 #8/:171/:203/:280/:305-310/:321-322（docs/superpowers/2026-11-07-api-completeness-audit.md §五 批次 C）
- **分支**：`feat/c-form-integration`（自 main@575fcaf）
- **性质**：新增表单集成 API——四件 provider 化+AstForm 六口+DynamicForm 两口

## 1. 四件 FormValueProvider/FormInvalidMarker 实现（审计 P1——现放进 AstForm 直接抛 IAE）

两接口已在库（`ui/FormValueProvider.java:16`/`ui/FormInvalidMarker.java:15`），15 件已实现，本波补齐四件：

| 组件 | 实现要点 |
|---|---|
| AstFloatField | `getFormValue`/`setFormValue`（数值↔字符串口径与组件现值通道一致）+ `setInvalid`→既有 setError 红框 |
| AstAutoComplete | 双接口 + **setInvalid 同步内层输入框**；`setEnabled` 覆写连动内层（审计：现 setFieldEnabled 不生效） |
| AstTimePicker | `getFormValue` 返回 `"HH:mm[:ss]"`（秒可选时含秒）+ `setFormValue` 解析回填 + setInvalid |
| AstTriStateCheckBox | 三态值字符串口径（`"true"/"false"/"null"`——以组件三态语义定，javadoc 写死） |

钉：四件各「放进 AstForm→addField 不抛 IAE+取值回填往返+setInvalid 红框」钉。

## 2. AstForm 六口（P1×4+P2×2）

| API | 语义 |
|---|---|
| `validateField(String... labels)` | 部分字段校验——**范围外字段错误不亮**（审计：现全量校验殃及） |
| `removeField(String label)`/`clearFields()` | 运行时移除（收口 setFieldVisible 隐藏仍参与校验的坑） |
| `setFieldError(String label, String message)` | 服务端错误显示（el-form-item error 对应） |
| `focusField(String label)`/`scrollToField(String label)` | 校验失败聚焦/滚动（复用 A1 批 AstInput 焦点转发链路） |
| `getValues(): Map<String,String>`/`setValues(Map)` | 批量取值回填（v-model 对应） |

钉：六口各语义钉（validateField 范围隔离/removeField 后校验不参与/setFieldError 红框/focusField 焦点落内层框/getValues·setValues 往返）。

## 3. AstDynamicForm 两口（顺带裁定——:321/:322 P1）

| API | 语义 |
|---|---|
| `getValues()/setValues(Map)` | 与 AstForm 同签名同口径（AstFormDialog 自写循环痛点收口） |
| `removeFieldSpec(String label)/rebuild()` | 运行时增删字段行；既有 build 锁定语义零变化（rebuild 显式解锁重建） |

## 4. 不做

`registerValueSetter`（:314 P2 reset 复位覆盖面——留批次 E）；FormDialog.form 私有未包装（:119-7 组合层另议）。

## 5. 交付面

demo：表单页「动态增删+服务端错误+部分校验」实景一组+四件并入既有表单演示；docs：form/float-field/auto-complete/time-picker/tri-state-checkbox/dynamic-form 篇（实际篇名以目录为准）+offline 全量模式扫描；CHANGELOG [未发布] 段重建+feat 条目（1.14.0 后续统一发）。

## 6. 任务分组（3 个）

T1＝四件 provider 化+钉；T2＝AstForm 六口+DynamicForm 两口+钉；T3＝交付面收口。

## 7. 兼容性

纯新增 API；四件 provider 化使「放进 AstForm」从抛 IAE 变可用（缺陷修复口径）；DynamicForm build 锁定语义零变化；零视觉面变化。
