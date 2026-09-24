# AstDescriptions 描述列表设计（P2-D）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-D（需求基线 spec §2.5：批次/工单详情页高频）
范围裁定：V1 = 静态键值对列表（等宽列、跨列 span、边框/无边框、标签对齐）；**不做**：动态增删条目的局部刷新（数据变更走全量重设）、value 自定义 renderer、每项独立 loading（Element 语义远端特性，出现需求再议）。

## 1. 目标

批次详情/工单详情的高密度键值对展示：标题（可选）、N 列网格、条目可跨列、边框/无边框两形态、标签对齐可配——Element Descriptions 的 Swing 自绘对应物。

## 2. API（`ui/AstDescriptions` extends AstDisplayComponent，自绘）

```java
AstDescriptions d = new AstDescriptions(3);        // 列数 ≥1（IAE 附值）
d.setTitle("批次信息");                             // 可选（null = 无标题）
d.setBorderVisible(true);                          // 默认 true（边框形态）
d.setLabelAlign(AstDescriptions.Align.LEFT);       // LEFT/CENTER/RIGHT，默认 LEFT
d.addItem("批次号", "L2024-001");                  // 单列项
d.addItem("工艺路线", "切片→倒角→研磨", 2);         // 跨 2 列项（span ≥1，IAE 附值）
d.clearItems();
int n = d.getItemCount();
```

- 数据内聚：条目 = {label(非 null)，value(可 null → 空串)，span}；`clearItems` 后可重填；变更 → revalidate+repaint。
- **排布算法**：条目按加入序消费列槽——从当前行左起占用 span 个槽，超出本行剩余槽则换行（不拆分 span，跨列项至少占一行内连续槽；若 span > cols 则钳制为 cols，javadoc 声明）。行数 = 槽位消耗/cols 向上取整。
- **尺寸**：列宽 = 可用宽/cols 等分（确定性：等宽，不做内容测量）；行高 = default 档 32；标题带 = titleFont 高 + spaceSm；preferredSize 按内容计算。

## 3. 渲染

- **边框形态**（borderVisible=true）：整体外框 borderBase 1px；单元格分隔线（label/value 之间 1px borderBase；列间 1px）；label 单元底 fillBase、value 单元底 fillBlank；文本内边距 CELL_PAD_X 系（现场对齐 AstTableCore 口径）。
- **无边框形态**：无任何线；label textSecondary、value textPrimary；行间距 spaceSm、label 与 value 间距 spaceXs（Space 语义 token，确定性四律）。
- **标签对齐**：LEFT/CENTER/RIGHT 作用于 label 单元（value 恒 LEFT）。
- 超宽文本省略号（现场对齐 clipText 惯例）；无 hover/编辑（静态展示；截断项 tooltip 按内容显示硬规则保留——2026-09-24 实施裁定）。

## 4. 自检方案（像素）

- ⑴ 3 列 5 项：两行排布（第二行 2 项），各 label/value 墨迹位置与列槽一致（±2px）。
- ⑵ 跨列：span=2 项的 value 墨迹起点在第二列槽、宽度跨两列（对照单列项）。
- ⑶ 边框形态：外框/单元分隔线墨迹在位；无边框形态：无边框墨迹、label 色 = textSecondary。
- ⑷ 标题：有标题时标题墨迹 + 内容区下移；null 标题无标题带。
- ⑸ 对齐三档：RIGHT 时 label 墨迹靠右（±2px）。
- ⑹ 对比度：label/value vs 各自底 ≥4.5 双主题（label fillBase 底与无边框底分别断言）。
- ⑺ 超长值省略号：墨迹不出本格（对照短值）。

## 5. 构建集成

一个新文件 → build.bat/run-checks.bat 挂项 /134→/135（python 重编号）。i18n：组件无库内文案，零新增键。
