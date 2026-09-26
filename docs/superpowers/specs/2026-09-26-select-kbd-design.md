# AstSelect 键盘导航设计（V2 备忘池·窗口化正交增量）

日期：2026-09-26
状态：生效中
来源：select-windowing spec §4 V2 备注「键盘导航（↑↓/Enter 选择——与窗口化正交）」；操作员工位键盘操作高频需求
范围裁定：V1 = 弹层打开时的键盘导航（↑↓ 移动激活项、Enter 选择/勾选、与筛选联动）；**不做**：关闭弹层的独立键（ESC 既有）、Tab 导航、首字符跳转、type-ahead、组件未开弹层时的下拉快捷键。

## 1. 目标

窗口化弹层的键盘操作：↑↓ 移动激活行（循环），Enter 选择/勾选激活项，激活行高亮，自动滚动入窗——与实时筛选/鼠标点击完全共存。

## 2. 机制

- **绑定**：`field`（filterable）与无 filter 时的组件层，WHEN_ANCESTOR_OF_FOCUSED_COMPONENT（弹层开 → 键盘事件可达；AstScanField/ElementCellEditor 同款层级先例）；UP/DOWN/ENTER 三键，弹层开着才消费（`popupShown` 守卫——弹层未开时 UP/DOWN 不劫持）。
- **激活索引**：`activeIndex`（entries 坐标，非组件索引——窗口化下组件是窗口切片）；↑↓ 循环移动（AstContextMenu 先例）；重建（筛选/开弹层）→ 激活索引重置为 0 或当前选中项（裁定：筛选变更 → 0；打开 → 当前选中项若可见）。
- **滚动入窗**：激活行越出当前窗口 → setViewPosition 调整（顶部越出 → 行顶对齐；底部越出 → 行底对齐 viewport 下缘）→ 既有 ChangeListener 换窗（P3-③ 机制）。
- **Enter**：单选 = 选择激活项并收起（同点击）；多选 = 翻转激活项勾选（弹层保持、滚动保留——round-1 语义）。
- **激活行视觉**：与 hover 同款高亮底（primary 淡染）；鼠标 hover 与键盘激活互斥简化（后到者优先——报告说明）。
- 无 filterable（field==null）时键盘同样可用（绑定在组件层 WHEN_ANCESTOR，弹层开即生效）。

## 3. 自检方案

- 弹层开 → 合成 UP/DOWN → 激活索引断言（经包内探针）+ 激活行高亮墨迹；循环性（首项 UP → 末项）。
- Enter 单选：激活项选择 + 弹层收起；Enter 多选：勾选翻转 + 弹层保持 + 滚动保留。
- 筛选联动：键入筛选 → activeIndex 重置 0 → Enter 选首项。
- 滚动入窗：10k 选项 DOWN ×N → 激活行始终在窗口内（子组件数恒 ≤12 不变量复验）。
- 交互回归：既有 140 项不回退（含 P3-③ 全部窗口化/实时筛选断言）。

## 4. 明确不做（V2+）

Tab 循环、首字符 type-ahead、关闭弹层快捷键变更、无障碍 live region 播报。

## 5. 构建集成

零新文件（AstSelect.java 单文件）；脚本无改动。
