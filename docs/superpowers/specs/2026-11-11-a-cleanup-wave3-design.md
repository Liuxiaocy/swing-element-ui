# 批次 A 收尾清理（Wave 3）设计

- **日期**：2026-11-11
- **状态**：已批准（两项裁定经用户确认：①收口组机械修；⑥普查-确认-修两段式）
- **来源**：Wave2 终审台账（三条 opt-in 收口+散件）+ ⑥ 非文字对比度专项（各批终审遗留）
- **分支**：`feat/a-cleanup-wave3`（自 main@f4ec388）
- **性质**：①③ 机械修复；⑥ 视觉专项两段式

## 1. 范围与验收

### ① opt-in 收口组（5 项——编辑串行收官，八路径→真全覆盖）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| 1.1 | 展开箭头两路 | core toggleExpandedAtViewRow:1570 / toggleTreeExpandedAtViewRow:1597 | 体首 `closeEditSession(true)` | 编辑中点展开箭头→提交落原行（钉） |
| 1.2 | 拖拽重排 | core moveRowForDrag:1774 | 体首同款（raw 键重映射——stop 优先保提交后随键平移） | 编辑中拖拽→提交落原行（钉） |
| 1.3 | 排序下 addRow/addRows 行置换 | 门面 addRow:528 / addRows:541 | 体首同款 | 排序激活时编辑中 addRow→提交落原行（钉） |
| 1.4 | core.setSort leafCol 先校验 | core :1327（dir 校验后收口，leafCol 校验在 src.sort 内——收口后） | leafCol 界校验前置（与 setFilter 先例对齐） | 非法 leafCol→IOOBE 且编辑会话不动（钉） |
| 1.5 | Wave2 注记收口 | api/table.md opt-in 枚举/CHANGELOG caveat | 1.1-1.3 落地后注记删——「编辑会话收口自此覆盖全部结构变更路径」措辞真成立 | 三面一致 |

### ③ 散件（4 项）

| # | 项 | 修法 |
|---|---|---|
| 3.1 | ScanField 运行时消息（:63/:152-153 指弃用口 setScanListener） | 改指 addScanListener（javadoc+UOE 消息两处） |
| 3.2 | demo/AstMessages 弃用口提示文字（~10 处 setValueListener/setDateListener 等） | grep 清单全改新 API 名（纯文案） |
| 3.3 | setPageSize IAE 文本与模型重复 | 委托模型抛（门面预检改为调模型前不做重复文本——或注释锚定漂移风险），形态实施定 |
| 3.4 | table.md clearFilter 行归属句滞后 | 改为内核侧口径（一句） |

### ⑥ 非文字对比度专项（两段式——Wave3 主体）

**段一：普查（只读报告，经用户过目）**
- 枚举全部非文字交互元素：控件边框/描边（输入族/选择器/表格网格线）、占位图形（Empty/Result 插图轮廓）、滑块轨道/把手、进度条底槽、复选/单选图形、开关胶囊、Tabs/Steps 指示、图表轴/网格线/图例图形、ColorPicker 色块描边（Wave2 已知候选）等
- 判据：WCAG 1.4.11 非文字对比 ≥3:1——**适用面**=「理解/操作所需的图形与边界」（交互控件边界、状态指示图形）；**豁免**=纯装饰（不承载理解的分隔线/底纹）
- 双主题（element-light/element-dark）逐件测比，产出三列清单：达标 / 不达标（修什么） / 豁免（理由）
- 普查报告呈用户过目——修复清单以你确认为准（防 ballooming）

**段二：修复（清单确认后）**
- 不达标项逐件修（token 派生或元素级改色——遵守「无硬编码色值」规范）；selfCheck 补对应 3:1 断言（`assertContrast(fg, bg, where, 3f)`）；门禁全量

## 2. 不做

各批散落 minor 其余项（kbdIndex 悬空自愈/commitDirtyRows HashMap 去重等——低价值顺延）；Wave2 报告级锚点（不需修）。

## 3. 兼容性

①零公开 API 变化（缺陷态修复）；③纯文案/注释；⑥视觉修复（若涉及行为无变化——纯绘制色）。

## 4. 任务分组（4 个）

T1＝①收口组+钉；T2＝③散件；T3＝⑥普查（只读报告——**呈用户确认**）；T4＝⑥修复+CHANGELOG+全量门禁收口。
