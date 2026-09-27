# Demo 布局与表格交互打磨 设计+实施计划（合并文档，三路并行）

日期：2026-09-27
状态：生效中
来源：用户实测反馈六项。P1/P2/P3 三路文件互斥并行；内容显示硬规则与零回退红线全程有效。

## P1（生产，AstTableCore/AstTable）表格交互修复

### 1.1 表头文字避让操作图标（用户反馈：列宽小时筛选漏斗与文字重叠）
- 表头单元格文字可用宽 = 列宽 − CELL_PAD_X×2 − **图标带**（排序 chevron + 筛选漏斗，按列实际启用能力预留；图标带宽度=常量×个数+间距）。
- 超宽表头文字省略号截断（AstSelect.ellipsize 公式），不再压图标。
- tooltip/无障碍不变；selfCheck 像素断言：窄列（构造用例）表头文字墨迹与图标带无交叠。

### 1.2 行展开详情占整行（用户反馈：现仅占第一单元格宽）
- 展开详情（expandTextFn 文本 / expandRenderer 组件）绘制/定位横跨**滚动区全宽**（左冻结存在时从冻结右缘起，至表格右缘）。
- 实现路径自定（渲染器改造或子组件 setBounds 机制，需处理滚动/列宽/冻结联动与 EXPAND_H 行高重铺）；展开行行内其他列单元格留白。
- selfCheck：展开后详情墨迹/组件宽度 == 滚动区宽断言；冻结首列+展开组合像素断言（脏条教训防复发）；既有断言公式化同步。

## P2（生产，AstDescriptions[+AstTooltip 增强]）描述列表 tooltip 换 AstTooltip

- 移除原生 `setToolTipText("")+getToolTipText(MouseEvent)` 机制，改用库内 AstTooltip（样式统一）。
- AstTooltip 若不支持「悬停时动态解析文本」→ 最小增强：attach 支持文本 Provider（`() -> String`）或暴露动态 setText 钩子（生产增强须报告说明，签名向后兼容）。
- 仅截断条目出 tooltip（现行为语义保持）；内容显示硬规则不回退；selfCheck：挂载后 hover 语义探针（可用 AstTooltip 既有测试范式）。

## P3（demo，ComponentShowcase）页面布局与表格演示修复

1. **功能演示面板化**：新增 `section(String title, JComponent... rows)` 助手（带边框/标题的子面板 + 内容内边距），vstack 在子块间自动插入竖向间隔（MD 16 级）——所有 ≥2 个功能块的演示页用 section 包裹功能块（机械扫全量页面，--selfcheck 兜底）。
2. **Collapse 演示高度**：`fixed(c,300,160)` 钉死高度即压缩根源——改为按组件 preferred 高度自适应（或给足展开总高的动态高度），全展开不压缩。
3. **表格演示宽度**：demoTable 及表格族演示列宽/容器宽放大至页面可用宽（完整展示优先，不再窄列省略）。

## 约束（全局）

- P1/P2 生产改动：内容显示硬规则、141 项零回退、断言公式化同步（禁删禁放宽）；API 零破坏（新增方法向后兼容）。
- P3 demo-only：--selfcheck `registry entries=84 … 全部构建成功`；既有演示内容不删（组织重构除外）。
- 每路一提交；门禁 build.bat（P3 加 --selfcheck；P1 收尾 run-checks）。

## 提交与文件

- P1: `fix(table): 表头图标避让与行展开整行（用户反馈）` — AstTableCore/AstTable
- P2: `feat(descriptions): tooltip 迁移 AstTooltip（用户反馈）` — AstDescriptions[/AstTooltip]
- P3: `feat(demo): 演示页面板化与间隔、折叠/表格演示修复（用户反馈）` — ComponentShowcase
