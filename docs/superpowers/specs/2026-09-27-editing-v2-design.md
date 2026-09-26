# 表格编辑 V2 小项打包设计（空串统一语义 + onPasted 聚合 + 组件页巡检）

日期：2026-09-27
状态：生效中
来源：P3-④ 终审遗留（M2 空串统一语义 V2 / onPasted 聚合 V2 / AstTable 组件页已于 P3-⑥ 闭合）
范围裁定：V2 三小项——①**空串统一语义**（粘贴时 CHECKBOX/COMBO/DATE 空串 = 清格，与 NUMBER/DATE 既有口径统一，消除 Excel 往返整批拒绝）；②**onPasted 聚合通知**（新监听接口：粘贴完成单次回调，与既有逐格 cellEditListener 并存）；③**组件页巡检**（wafermap.md 补"移除差异 die 不响应悬停"与基线 NONE tooltip 说明；alarmpanel tooltip 无需——isBreathing 已清）。**不做**：编辑器自身空串语义变更（仅粘贴路径）、撤销/重做、SET 类型、校验规则引擎。

## 1. 目标

Excel 往返闭环（含空布尔/空下拉格不再整批拒绝）+ 粘贴批量的聚合回调（业务不再被迫逐格幂等）。

## 2. 机制

### 2.1 空串统一语义（仅粘贴路径）

- 粘贴转换对 CHECKBOX/COMBO/DATE 的空串（trim 后）→ **清格**（覆盖层写 ""，渲染为空——与 NUMBER/DATE 既有"空串 → 清格"口径统一）。
- **编辑器提交路径不变**（CHECKBOX 编辑器无空串输出；COMBO/DATE 编辑器输出类型化值——本项仅粘贴路径的 convertEditorValue 分支扩展，javadoc 更新）。
- note：清格写 `""` 进覆盖层（既有 NUMBER/DATE 清格同款，渲染为空），非写 null。

### 2.2 onPasted 聚合通知

- 新接口（内聚 AstTable）：`public interface PasteListener { void onPasted(int rowCount, int colCount, int firstRow, int lastRow); }`——粘贴事务成功后**单次**回调（EDT；rowCount=实际写入行数）。
- 门面 API：`setPasteListener(PasteListener l)`（null 清除；多播不做——单监听，javadoc 声明）。
- 既有逐格 cellEditListener 通知保留（兼容；幂等提示已写入 commitDirtyRows javadoc——本轮新增 onPasted 后该提示更新为"粘贴已逐格+聚合双通知，commit 再通知"）。

### 2.3 组件页巡检

- wafermap.md 比对节补两句：「移除差异 die（当前无 die/基线有）仅描边高亮，不响应悬停」；「基线无 die 的 tooltip 显示 code=-1（数据模型 NONE 哨兵）」。

## 3. 自检方案

- 空串统一：CHECKBOX/COMBO/DATE 列粘贴空串 → 清格（覆盖层 ""）+ 不整批拒绝；混合矩形（有值+空串）→ 全部成功逐格落位。
- onPasted：粘贴 → 单次回调（rowCount/firstRow/lastRow 断言）+ 逐格通知计数并存；拒绝路径 → onPasted 不触发。
- 组件页：wafermap.md 两句在位（文本检查）。

## 4. 构建集成

零新文件、零脚本改动。

## 5. i18n

拒绝消息仍单语言直写（Ruling-1 既有口径）。
