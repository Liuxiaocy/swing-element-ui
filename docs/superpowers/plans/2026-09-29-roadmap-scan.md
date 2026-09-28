# M2/M3 路线图对照现状盘点——下一阶段批次建议

> 2026-09-29 · 分支 chore/roadmap-scan · 方法：progress.md + enterprise-readiness-assessment.md 逐条 grep/读码核对（非引用 CHANGELOG 自述），辅以 src/ 滞留标记扫描与 [未发布] 段「留待」盘点。
> 基线：run-checks.bat 147 项门禁；50 篇组件文档；2026-09-28 已完成 P1 批/map token/AntD 对齐/P2/技术债/i18n 收尾。

## 一、结论摘要

M1 全清、M2 六成完成，且实际进度远超旧评估（MES 组件族、图表 V1-V7、i18n 三包、树表格、Upload 均已销账）。剩余缺口不是基础设施（护栏已极厚），而是**表单/表格功能面的最后缺口**与**使用者文档**。建议下一阶段：

- **批次 A「表单/表格收口」**（价值最高）：Form 校验规则补齐（数值范围/日期比较/跨字段）+ FormValueProvider 静默失败显式化 + Table 分页 + 编辑撤销/重做。全部是企业录入/后台刚需的收尾，纯增量、selfCheck 可验。
- **批次 B「高频文档 + 工程文档三件套」**：api-checklist 高频 5 页（Cascader/Form/Tree/Dialog·MessageBox·Message）+ README 已知限制节 + CONTRIBUTING + 从原生 Swing 迁移指南。DocSnippetCheck 护栏已就位，纯文档零代码风险。
- **批次 C「MES 增强（按真实客户排期）」**：Gantt 拖拽调度 / SPC MR 判异与 X̄-R / 打印预览——均有明确 V2 备忘与 spec 锚点，但价值随客户订单浮动，不抢 A/B 工期。

## 二、旧评估条目对照（M2/M3 + 组件缺口）

| 条目 | 状态 | 现状证据 |
|---|---|---|
| M2#6 Table 单元格编辑 | ✅ | AstTableColumn.java:74 `EditorType{TEXT,NUMBER,CHECKBOX,COMBO,DATE}`、:113 editorType；脏行/粘贴批量（editing-v2 批） |
| M2#6 Table 分页 | ⬜ | AstTable.java 无分页 API（grep Pagination/分页/setPage 零命中）；组合层已有 AstListPage.java:21 + AstPagination 可用 |
| M2#7 Upload | ✅ | ui/AstUpload.java:100 + :137 `UploadHandler`；docs/components/upload.md |
| M2#8 Form 校验增强 | 🔄 | AstForm.java:93-195 已有 7 规则（含 Regex/Type.DATE）；**缺数值范围/日期比较/跨字段/异步**（无 RangeRule/CrossField* 类）；错误文案已 i18n |
| M2#9 ShowcaseDemo | ✅ | ComponentShowcase 单入口，47 个独立 Demo 退役（Demo 收敛批）；SampleCodeCheck.java:34 已升编译级校验 |
| M2#10 README 重写/已知限制 | 🔄 | README 有组件总览 43+/构建/自检；**无「已知限制」「快速开始」「FAQ」节**（grep 零命中） |
| M2#11 AstTableModel selfCheck | ✅ | AstTableModel.java:989 selfCheck + :1174 main；AstTableBridgeModel.java:292；门禁 141→145（2e33f60） |
| 缺口·daterange | ✅ | DatePicker `setRangeMode`（progress P2.4，2026-09-10 前后） |
| 缺口·Table 虚拟滚动 | 🔄 | 无结构化虚拟滚动；性能以 addRows O(n)（0dc1406）+ Select 弹层窗口化 + UiLargeBench 缓解 |
| M3#12 AstSize/AstType 统一 | 🔄 | 高度档位已收敛 `Theme.getControlHeight(SizeTier)`；但 AstSize/AstType 枚举不存在，AstAvatar.java:55 像素常量 SIZE_*=32/40/64、AstCloseButton.java:162 `setButtonSize`、AstBadge.java:181 `setType(Type)` vs AstButton.java:231 `setType(int)` 漂移仍在 |
| M3#13 Javadoc 80% | 🔄(大体) | `javadoc -Xdoclint:all` RC=0（progress 阶段 7）；组件覆盖密（AstButton 79 块/AstTable 100 块 javadoc）；无量化台账 |
| M3#14 无障碍 | 🔄 | 最小 AccessibleName 五组件（AstSelect.java:1107、AstScanField.java:98、AstAlarmPanel.java:322、AstDescriptions.java:201、AstParetoChart.java:141）；全面 AccessibleContext 改造备案 V2 |
| M3#15 HiDPI | ⬜ | 备案 V2（[未发布] 杂项收尾 B4），需真机 |
| M3#16 脏矩形重绘 | ⬜ | AnimationManager.java:73/207 仍整组件 `owner.repaint()` |
| M3#17 JUnit/视觉回归 | ⬜ | pom.xml 无 junit 依赖；视觉靠 selfCheck 内联像素断言，无基线文件比对 |
| M3#18 CHANGELOG/CONTRIBUTING/迁移指南 | 🔄 | CHANGELOG ✅ 维护中；CONTRIBUTING 无文件；迁移指南 getting-started.md 无迁移/CellRenderer/L&F 内容（grep 零命中） |
| 4.2 圆角矩形双实现 | ⬜ | AstAbstractComponent.java:173/191 与 PaintingHelper.java:47/61 并存（WCAG 数学已单源化 cf66672，此项未动） |
| 4.3 Tree↔TreeModel 互通/增量更新 | ⬜ | AstTree.java 无 javax.swing.tree 引用；Transfer/Tree 增量 API 无 |
| 4.3 FormValueProvider 静默失败 | ⬜ | AstForm.java:1103 未知组件类型仍静默 `return "";` |
| 表格编辑撤销/重做 | ⬜ | [未发布] 编辑增强批明示 V1 边界；src 无 undo 实现 |
| progress.md T2 展示矩阵 | ✅ | 2026-09-22 rollout：52 themeCompare + 22 sizeTierRow，55/55 闭合（progress:346） |
| progress.md T3 示例代码 | 🔄 | 8 试点组件 codeSample（ComponentShowcase.java:334 清单），:243 明示「null = 非试点组件暂不配」 |

## 三、下一阶段任务清单（按批次建议）

### 批次 A：表单/表格收口（价值高，S-M/项）
1. **AstForm 数值范围规则** `RangeRule(min,max)`（配合 InputNumber/FloatField 数值域）
   - 证据：AstForm.java:93-195 规则族无范围校验；AstInputNumber.java grep setMin/setMax 零命中（组件层也缺）
   - 验收：selfCheck 含边界值（min-ε 拒/min/中/max/max+ε 拒）+ 错误文案 i18n 三包键 + 反向验证
2. **日期比较规则 + 跨字段规则** `DateCompareRule(field,op)` / `SameAsRule(field)`（确认密码类）
   - 证据：TypeRule.Kind.DATE（AstForm.java:197/215）只验格式不验关系；无跨字段钩子
   - 验收：跨字段用例（结束<开始拒、两次密码不一致拒）+ 失焦/变更校验时机（ebe7115 touched 语义）不回归
3. **FormValueProvider 静默失败显式化**：未知字段类型提取值时告警/抛异常（至少 -ea 断言或 System.err 一次性提示）
   - 证据：AstForm.java:1103 静默空串——评估文档 4.3 判定的「危险静默 bug」至今未修
   - 验收：自定义未实现接口的字段在 validateForm 时产生可观察信号；既有四类支持零回归
4. **AstTable 分页**：`setPagination(AstPagination)` 内建联动（或 ListPage 样板文档化裁决）
   - 证据：AstTable.java 零分页 API；AstListPage.java:21 已有组合式
   - 验收：切页→setRows 事务、分页状态与排序/筛选共存语义入 table.md；门禁+1
5. **表格编辑撤销/重做**：粘贴与手编共享的 undo 栈（Ctrl+Z/Ctrl+Y）
   - 证据：src/org/swelement/ui/AstTable*.java grep undo 撤销 仅命中监听措辞（AstTable.java:212/788 为右键挂载语义）
   - 验收：连续编辑/粘贴后撤销逐格回滚、commitDirtyRows 后栈清空；V1 备案兑现

### 批次 B：高频文档 + 工程文档三件套（价值高，S/项）
6. **api-checklist 高频 5 页**：cascader.md（含 B2 多选语义）、form.md、tree.md、dialog.md、message.md（MessageBox/Message 合并或拆分按惯例）
   - 证据：docs/components/ 50 篇中无上述文件；api-checklist.md:34-44 列为高频待补
   - 验收：DocSnippetCheck 真编译通过 + README 索引行 +（如适用）Showcase 入口；api-checklist 行移入已覆盖
7. **README 补「已知限制」节**（L&F 不跟随/不建议 CellRenderer/HiDPI 未实测/a11y 最小语义/无数据绑定）+ 快速开始 30 秒示例
   - 证据：README.md grep 已知限制/快速开始 零命中；评估 §三表格素材现成
   - 验收：README 节落成；限制条目与代码事实一一对应（无过时表述）
8. **CONTRIBUTING.md**：selfCheck 编写规范（含反向验证纪律）、对比度断言要求、命名约定、i18n key 规范（连字符命名，075b18e 已定）
   - 证据：根目录无文件；素材散于 AGENTS.md 与 component-design-guidelines.md
   - 验收：新组件 checklist 可照做；与 guidelines 无冲突表述
9. **迁移指南**（docs/framework/migration.md 或并入 getting-started）：原生 Swing→Ast 组件对照表 + 三条硬约束（评估 §三）+ 常见坑（AnimatedPopup 滚动关闭、JLabel 事件不冒泡等 progress 既有结论）
   - 证据：getting-started.md/custom-component.md grep 迁移/CellRenderer/L&F 零命中
   - 验收：文档页过 DocSnippetCheck；对照表覆盖 README 组件总览全量

### 批次 C：MES 增强（按客户订单排期，M/项）
10. Gantt 拖拽调度/缩放平铺/依赖箭头 — 证据：AstGantt.java:53 V1 边界备案；spec 无
11. SPC MR 判异+MR hover、X̄-R 子组变体、Westgard — 证据：AstControlChart.java:49-50 「不做（V2+）」
12. 打印预览/页眉页脚/PDF — 证据：PrintUtil V1（[未发布] 打印封装批「V2」）
13. AlarmPanel 声光/事件总线、ScanField shake/声光 — 证据：[未发布] 各自条目「V2」
14. 文档中频/低频补页（InputNumber/TextArea/Transfer 等 21+8 项）与布局族用户页（Row/Column/Grid/Panel/Section/Split/Space）— 证据：api-checklist.md:48-61；按「缺口只出不进」约定滚动消化

## 四、代码/CHANGELOG 滞留标记盘点（grep 结论）

- src/ 无 TODO/FIXME/XXX/HACK 命中（唯一命中为正则示例文案 ComponentShowcase.java:2853）。
- 显式「留待」三处：pickTextColorForBg 双策略统一留待视觉轮（AstAbstractComponent.java:283、ElementTheme.java:395）；组件级间距 token 暂不设 Theme 方法（Theme.java:395）；getControlVPad 待按钮/输入框试点迁移（Theme.java:504）。
- [未发布] 段「V2/V2+」备案中**已销账**：Upload、树表格、通用双轴、WaferMap 比对、onPasted 聚合、散点双 Y 轴、SPC 自定义规则/判异可配置、I-MR、实时 append、图表导出 API、Gantt/表头筛选等——旧评估引用这些缺口时均已过时。
- 仍开着的备案：HiDPI、a11y 全面改造、Gantt 交互、打印 PDF、撤销/重做、声光/事件总线、i18n 运行时切语言自动刷新（评估裁决：真实场景出现再立项，3-5 人日）、registerBundle 第三语言包 API（同前）。

## 五、不建议做（YAGNI / 窗口已过）

- **图表 3D / SVG 导出 / 主题化色板 UI / 日历色标联动**（V7 备注 V8 留项）：无消费者信号，PNG 导出已够；3D 与自绘 2D 体系架构不匹配。
- **JUnit 全量迁移 + 视觉基线文件比对**：147 项 `-ea` 门禁 + doclint + 像素断言已覆盖同等风险面；JUnit 引入是流程偏好而非缺口，收益不抵改造面。若要 CI 化，docs/framework/ci.md 已给 run-checks.bat 挂法。
- **AstSize/AstType 全库 breaking 统一**：评估原设想「配合 1.0.0 一次做完」，窗口已过（v1.0.0 已发 tag）；高度档位已由 SizeTier 收敛，剩余漂移以新组件守规范 + 文档注明差异即可，攒到 2.0 再议。
- **脏矩形重绘优化**：桌面单机 MES 场景无实测性能投诉（UiLargeBench 探针在位），先有证据再动手。
- **圆角矩形双实现合并**：两处各 ~20 行、语义稳定，合并属纯整洁性改动，随手搭车可做，不立项。
- **i18n 运行时自动刷新 / 第三语言包**：评估已裁决「真实需求出现再立项」，维持。
