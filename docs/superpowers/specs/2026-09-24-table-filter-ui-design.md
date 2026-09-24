# 表头筛选漏斗 UI 设计（P1-C③）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-C③；筛选内核已有（RowFilter 列包含匹配、多列 AND、`filterQueries` 按列存储），本设计只补可视入口
范围声明：P1-C 逐项交付；本设计仅 ③（④AstContextMenu 另立项）。

## 1. 目标

给 2.0 已有的列筛选内核接上表头可视入口：漏斗图标（状态着色）→ 点击弹 AstPopover 筛选面板（输入+确定/清除）。操作员无需知道 API 即可筛选——MES 查询页标配。

## 2. 渲染（ElementHeaderRenderer 扩展）

- **漏斗图标**：`AstIcon.paintIcon(Type.FILTER_FILLED, …, 12)`，位于表头叶子行带右缘 `x = w − 30`（为排序 chevron 的 `w − 14` 让位，间距 16）。
- **双色态**：该列有筛选 query（`filterQueries` 非空）→ `getPrimary()`；无 → `getTextPlaceholder()`（WCAG inactive 豁免，同既有中性 chevron 裁定）。（勘误 2026-09-24 实施裁定：已筛选色为 getPrimary() 经 ElementTheme.ensureContrast(…, 3.0f) 派生墨——raw primary 浅色主题对表头底仅 2.59:1，不达 §5 的 3:1，同 P1-D① refLineInk 惯例；§5 中"primary"均指该派生墨。）
- **空间守卫**：列宽 < 44px 时不绘制漏斗、不响应命中（24 最小列宽下 44 以下空间不足，文档声明）。
- **组列表头**：漏斗画在叶子行带（cy 口径与 chevron 一致）。

## 3. 命中与面板

- 表头 `mousePressed` **现有排序分支之前**插入漏斗判定：点击 x ∈ [w−40, w−12]（图标区+容差）→ 打开该列筛选面板并 `return`（排序循环不受影响）；组行点击（既有早退）仍最优先。
- **面板**（AstPopover 组装，方向 DOWN）：
  - 内容 = AstInput（预填该列当前 query，placeholder"包含…"）+ 按钮行（AstButton 主色"确定"、AstButton 默认"清除"）。
  - 确定 → `setFilter(leaf, 输入文本)`（空文本即清除，内核既有语义）并关闭面板；清除 → `setFilter(leaf, null)` 并关闭；ENTER 提交 = 确定。
  - 打开时 AstInput 获得焦点并全选（便于直接输入）。
- AstPopover 具体 show/close/焦点 API 以现场为准（Ruling-1）。

注：漏斗命中带 [w−40, w−12] 占用表头 mousePressed 且不区分鼠标按键（与既有排序分支同构）——P1-C④ 表头右键菜单立项时须裁定漏斗带内右键的归属（让位菜单或面板优先），本设计不预设。

## 4. 门面 API 增量（最小）

- `public String getColumnFilter(int leafCol)`：返回该列当前 query（无则 null）——漏斗状态渲染用（内核内读 `filterQueries`），业务侧亦可用于状态展示。

## 5. 自检方案

- 渲染：设 query 后该列漏斗图标区出现 primary 色墨迹、无 query 列为 placeholder 色墨迹（像素）。
- 命中分流：合成表头 mousePressed 于漏斗区 → 面板打开且排序态不变；点击标题区 → 排序循环照常（基线对照）。
- 面板行为：面板输入"关键字"→ 确定 → 行数按包含匹配变化；清除 → 恢复全量。
- 组列表头/窄列：组列头漏斗在叶子行带；窄列（<44）无漏斗墨迹、命中不触发面板。
- 对比度：已筛选漏斗 primary vs headerBg 按 3:1 非文本断言；双主题。

## 6. 明确不做（V1 限制，文档明示）

值域勾选列表筛选（Excel 式 distinct checklist）、跨列联合筛选面板、漏斗 hover tooltip（与 popover hover 机制冲突，V1 跳过）、键盘直达漏斗（API 为无障碍路径）、日期/数值专用筛选面板。
