# 表格类型化编辑器 + Excel 粘贴录入 + 脏行标记设计（阶段三·P3-④）

日期：2026-09-25
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` 阶段三录入增强（类型化编辑器/粘贴批量录入/脏行标记与批量提交约定）
范围裁定：V1 = ①列级类型化编辑器（数字/布尔/下拉/日期）②矩形区粘贴批量录入（TSV 剪贴板→编辑覆盖层）③脏行标记与批量提交约定。**不做**：单元格级撤销/重做、粘贴到非编辑表格、公式解析、数据校验规则复用 AstForm（列类型约束即校验）。

## 1. 目标

MES 参数录入的核心能力：规格列用正确类型的编辑器（数量=数字、启用=下拉、日期=日期）、Excel 粘贴一次填多格、脏行标记 + `commitDirty()` 批量持久化约定。

## 2. 机制

### 2.1 列级类型化编辑器

- `AstTableColumn` 增 `EditorType`（TEXT 默认/NUMBER/CHECKBOX/COMBO(String[] options)/DATE）——**列元数据扩展**（公开 API 增量，既有构造器不变）。
- 内核 `ElementCellEditor` 改为按列 EditorType 分派：NUMBER=JFormattedTextField（Integer/Decimal，非法输入不提交）；CHECKBOX=JCheckBox（翻转即提交）；COMBO=JComboBox（选项即 Column 元数据）；DATE=复用 `AstDatePicker` 弹层（弹出即选）；TEXT=现状。
- 覆盖层/CellEditListener 通路不变（提交仍写 editOverlay + 通知门面）。

### 2.2 矩形区粘贴录入

- 键绑定 `paste`（Ctrl+V，WHEN_FOCUSED，编辑态优先原编辑器粘贴）→ 当前格为矩形左上角 → 系统剪贴板 TSV 解析 → 逐格写编辑覆盖层（越界行列截断；类型转换失败 → 整次粘贴拒绝 + IAE 式反馈消息（AstMessage.show 现场口径））→ 单次 revalidate+repaint + 脏行标记更新 + 一次 cellEditListener 批量通知（`onPasted`? **裁定：复用 cellEditListener 逐格通知**——门面持久化语义不变，报告说明批量通知 V2）。

### 2.3 脏行标记与批量提交

- 内核维护 `dirtyRawRows`（编辑覆盖层写时标记；clearRows/setRows 清）。
- 门面 API：`isRowDirty(int row)` / `getDirtyRows()` / `commitDirtyRows()`（遍历脏行×脏格 → CellEditListener 通知 → 清覆盖层与标记）/ `discardDirtyRows()`（清覆盖层与标记）。
- **脏行视觉**：行首列前缘 3px primary 竖条（对照 P1-C② 行状态底色——不冲突，报告说明）。

## 3. 自检方案

- 类型化编辑器：NUMBER 非法输入提交被拒（值不变）；COMBO 选项断言；DATE 弹出断言；CHECKBOX 翻转提交。
- 粘贴：合成剪贴板（StringSelection）→ 矩形多格值逐格断言（含越界截断、类型拒绝整批回滚）；剪贴板访问权限环境守卫（headless 既有口径）。
- 脏行：编辑后 isRowDirty；commit 后清且 listener 通知计数；discard 后覆盖层清；setRows 后脏标记清。
- 视觉：脏条 3px 墨迹；既有断言不回退。
- 全量回归：既有 137 项不回退。

## 4. 明确不做（V2+）

单元格撤销/重做、粘贴撤销、批量通知聚合（onPasted 批量回调）、校验规则引擎、只读列编辑拦截（EditorType 之外由业务 CellEditListener 拒绝——javadoc 声明）、Excel 公式。

## 5. 构建集成

零新文件（AstTableColumn/AstTableCore/AstTable 改造）；build.bat/run-checks.bat 无脚本改动；UiLargeBench 不受影响。
