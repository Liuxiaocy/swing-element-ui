# API 缺口清单（2026-11-05 静态盘点）

> 背景：全库功能性方法审计（用户发起）。**批一（AstTable 三族）已落地**——本清单为后续批次的选做池，按组件族列出「现状 / 缺口 / 建议 API 形态 / 优先级建议」，每批独立设计确认 + 审查。
> 优先级：★★★ 高频刚需 · ★★ 常用 · ★ 按需。
> **批三（2026-11-06）已落地 ★★/★ 池全部有效项**：Tree `getNodeByPath`/`setNodeColor`（自定义色走 B1 类型点通道、墨色对行底派生 AA）；Select `setOptionDisabled`（final Option 实例替换 + 选中态保留）/`findOption`；Table 墨色族 `setCellForeground`/`setRowForeground`（格墨>行墨>默认）+ `setColumnWidth`（Swing 列模型口径）；Chart `setTooltipFormatter`/`appendData`（**图例点击切换与 ChartData.append 本就有**——清单笔误，appendData 为门面转发）；Input `setInputFilter`（键入粒度，与 validator 值粒度互补）；快赢组 Collapse `expandAll`/`collapseAll`、Notification `dismissAll`、Tabs `setTabEnabled`（灰显禁点）、Descriptions `setValue` 单字段热更。至此本清单全部条目落地或标注已有，清单归档。
> **批二（2026-11-05）已落地全部 ★★★ 项**：Table `scrollToRow`（全量序 fullView 机制入 model）；Tree `findNode`/`findNodeByUserObject`/`scrollToNode`/`checkAll`/`uncheckAll`（勾选单点 `setNodeChecked` 本就有——盘点笔误）；Select `removeOption`/`removeAllOptions`；Input 族 `addChangeListener`+`setValidator`（AstInput/AstTextArea，共享 TextFieldSupport；**AstInputNumber 已有 setValueListener(Consumer<Double>) 无需新增**——盘点笔误）；Charts `setSeriesVisible`/`isSeriesVisible`（数据层 Series.setVisible 本就有，补组件门面）；AstForm `setFieldVisible`/`setFieldEnabled`（**显隐纯视觉——隐藏字段仍参与全量校验**：AstDynamicForm 分步向导依赖此语义，末步校验须能抓非当前步首错；首版「隐藏即免校验」裁定被 FormDialog 向导回归否决后修正）。★★/★ 池仍待后续批次。

---

## AstTable（批一已落地 + 后续候选）

已落地（2026-11-05）：`findRow` / `findRows`（值查行）、`setCellBackground` / `clearCellBackground` / `clearAllCellBackgrounds` / `getCellBackground`（格色）、`setRowBackground` / `clearRowBackground` / `getRowBackground`（行色）、`addCellEditListener` / `removeCellEditListener`（编辑事件）、`addColumnValueListener` / `removeColumnValueListener`（列值事件）。

| 缺口 | 现状 | 建议 API | 优先级 |
|---|---|---|---|
| 滚动定位到行 | 只能手工操作视口；分页场景先 setPage 再无定位 | `scrollToRow(int rawRow)`（跨页自动翻页 + 滚动 + 可选闪示勾连既有 flash） | ★★★ |
| 动态列宽 | 列宽仅构造期 | `setColumnWidth(String title, int px)` | ★★ |
| 列冻结程序口 | 冻结列有（内部），无公共开关 | `setFrozenColumns(int n)` | ★★ |
| 行前景色对偶 | 行/格背景已有 | `setRowForeground` / `setCellForeground`（墨色族） | ★ |

## AstTree

现状：expand/collapse（单/全）、勾选族（addCheckListener/getCheckedRows）、getSelectedNode、懒装载（setLazyChildren + ChildLoader）。

| 缺口 | 建议 API | 优先级 |
|---|---|---|
| 按值找节点 | `findNode(Predicate<TreeNode>)` / `findNodeByUserObject(Object)`（返回 TreeNode 或 null；含未展开子树可选深搜标志） | ★★★ |
| 路径定位 | `getNodeByPath(String... labels)` | ★★ |
| 滚动/展开定位 | `scrollToNode(TreeNode)`（祖先链展开 + 滚动可见） | ★★★ |
| 节点自定义着色 | `setNodeColor(TreeNode, Color)`（NodeKind 语义色之外的手动口） | ★★ |
| 节点图标 | `setNodeIcon(TreeNode, AstIcon.Type)`（现有 NodeKind 色点之外） | ★ |
| 程序勾选 | `setChecked(TreeNode, boolean)` / `checkAll()` / `uncheckAll()` | ★★★ |

## AstSelect（含多选）

现状：addOption / addSelectionListener / clearSelection / 远程搜索 / allowCreate / maxTagCount。

| 缺口 | 建议 API | 优先级 |
|---|---|---|
| 动态删选项 | `removeOption(String value)` / `removeAllOptions()`（addOption 无对偶；联动清除已删选项的选中态） | ★★★ |
| 按文本找选项 | `findOption(String text)`（模糊/精确可选） | ★ |
| 选项禁用 | `setOptionDisabled(String value, boolean)`（灰显不可选） | ★★ |

## Input 族（AstInput / AstInputNumber / AstTextArea）

现状：值口（getText/setFormValue）、校验红框（setInvalid）、前缀/后缀、maxLength。

| 缺口 | 建议 API | 优先级 |
|---|---|---|
| 变更监听便利口 | `addChangeListener(Consumer<String>)`（现须自行 Document 监听——与 B6 同族一致性问题） | ★★★ |
| 校验器钩子 | `setValidator(Function<String, String> errMsgOrNull)`（失焦/提交时校验，非空消息自动 setInvalid + 提示） | ★★★ |
| 输入过滤 | `setInputFilter(Predicate<Character>)`（拦截式按键过滤） | ★ |

## Charts 族（AstLineChart / AstBarChart / …）

现状：setChartData / setSmooth / setArea / crosshair（基类）。

| 缺口 | 建议 API | 优先级 |
|---|---|---|
| 系列显隐 | `setSeriesVisible(int idx, boolean)`（图例联动高亮已有 hover——程序口缺失） | ★★★ |
| 图例点击切换 | `setLegendToggleEnabled(boolean)`（点图例切系列显隐） | ★★ |
| 数据点提示定制 | `setTooltipFormatter(Function<Series.Point, String>)` | ★★ |
| 追加数据 | `appendData(...)`（实时流场景，免整表 setChartData 重渲） | ★★ |

## 表单复合层（AstForm / AstFormDialog / DynamicForm）

| 缺口 | 建议 API | 优先级 |
|---|---|---|
| 字段级动态显隐/禁用 | `setFieldVisible(String key, boolean)` / `setFieldEnabled(String key, boolean)`（联动字段间依赖，DynamicForm schema 静态之外的运行时口） | ★★★ |
| 字段重置单点 | `resetField(String key)` | ★ |

## 其余（低频池）

- AstTimeline：`setItemCount` 未知——条目替换已有；`scrollToLatest`（贴底）★
- AstNotification：`dismissAll()`（一键清全部通知卡）★★
- AstTabs：`setTabEnabled(int, boolean)` ★
- AstCollapse：`expandAll()` / `collapseAll()` ★
- AstDescriptions：`setValue(String key, Object)`（单字段热更，免整表重建）★★

---

**批次建议**：批二 = ★★★ 项打包（Tree find/scroll/程序勾选 + Select 动态删选项 + Input 变更监听/校验器 + Charts 系列显隐 + Table scrollToRow + 表单字段显隐）；批三起按 ★★/★ 池按需。
