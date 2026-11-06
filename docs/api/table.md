# AstTable 方法参考（API）

> 门面公共方法的**语义级**参考：参数约束、返回语义、边界行为、线程口径。
> 例子与视觉介绍见[组件页](../components/table.md)；内核实现见
> [表格内核](../deep-dive/table-internals.md)。

## 数据操作

| 方法 | 语义与边界 |
|---|---|
| `setRows(List<Object[]>)` | 整表替换（防御拷贝）。**副作用**：清编辑覆盖层与撤销栈（raw 键控语义失效）、清选择；diff 后触发行闪示 |
| `addRow(Object... values)` / `addRows(List)` | 尾部追加；列数不符抛 IAE |
| `clearRows()` | 清空（覆盖层/撤销同清） |
| `getValueAt(int row, int col)` | **实效值**：编辑覆盖层优先，回落模型值。行号为视图行（含详情行语义） |
| `setValueAt` 经编辑管线 | 无门面直设——写入走 `commitEdit`（覆盖层 + 标脏 + 监听 + 撤销单元）；程序化写值请经 `core.table.setValueAt` 或编辑器路径（测试口径） |

## 查询（2026-11 批一）

| 方法 | 语义与边界 |
|---|---|
| `findRow(int leafCol, Object value)` | 实效值 equals 匹配，返回**原始行号**（升序首个）；跨排序/过滤稳定；无匹配 -1；null 不匹配；列越界 IAE |
| `findRows(int leafCol, Object value)` | 同上返回全部（升序数组，无匹配空数组） |

**行号口径**：本组件有三套行号——`raw`（原始，跨排序/过滤/分页稳定）、
视图行（排序/过滤后的数据序）、桥行（含展开详情行）。查询与状态 API
（setRowStatus/setSpan/setRowBackground）统一用 **raw**；选择 API 用
视图行。

## 着色（批一底色 + 批三墨色）

| 方法 | 语义与边界 |
|---|---|
| `setCellBackground(raw, col, Color)` / `clearCellBackground` / `clearAllCellBackgrounds` / `getCellBackground` | 格底覆盖层。优先级 **格 > 行 > Status > 斑马纹**；选中/hover 瞬态反馈仍最高。选色须自保文字对比度 |
| `setRowBackground(raw, Color)` / `clearRowBackground` / `getRowBackground` | 行底覆盖层（整行生效）；写时失效行色 memo |
| `setCellForeground(raw, col, Color)` / `getCellForeground` / `setRowForeground(raw, Color)` / `getRowForeground` | 墨色族（批三）。优先级 格墨 > 行墨 > 主题墨；**不参与底色派生**——消费方选墨自保对比度 |

## 事件（批一/批二）

| 方法 | 语义与边界 |
|---|---|
| `addCellEditListener(CellEditListener)` / `removeCellEditListener` | 编辑提交回调 `(rawRow, leafCol, old, new)`；编辑提交与 `commitDirtyRows` 批量提交两路都触发；null IAE |
| `addColumnValueListener(int leafCol, BiConsumer<Object,Object>)` / `removeColumnValueListener` | 列值事件（该列任何提交回调 (old,new)）；列越界/null IAE；与上者同源广播 |
| `setRowClickListener` / `setRowDoubleClickListener` / `setRowContextMenuProvider` | 行交互（视图行口径） |
| `setPasteListener` / `addRowDragListener` / `setCellEditListener`（core 单槽） | 粘贴 / 拖排 / 旧单槽口（新代码用多播） |

## 定位与分页（批二）

| 方法 | 语义与边界 |
|---|---|
| `scrollToRow(int rawRow)` | 分页自动翻页 → 滚动可见 → 行闪示。被筛选隐藏 no-op；越界 IOOBE |
| `setPage(int)` / `getPage` / `getPageCount` / `setPageSize` | 1 基页号；切片在排序/筛选之后（详见内核篇 §3） |

## 选择 / 排序筛选 / 列

| 方法 | 语义与边界 |
|---|---|
| `setSelectedRow(int)` / `setSelectedRows(int[])` / `getSelectedRow(s)` / `clearRowSelection` / `setSelectionMode` | 视图行口径；SINGLE/MULTIPLE |
| `setSort(leafCol, SortDir)` / `setFilter(leafCol, query)` / `clearFilter` / `getColumnFilter` | 排序/筛选后 raw 行号不变（查询稳定性的来源） |
| `setColumnVisible(title, b)` / `isColumnVisible` / `setColumnRenderer(title, renderer)` / **`setColumnWidth(title, px)`**（批三） | 按标题定位叶子列；宽度走 Swing 列模型（<40 钳 COL_MIN_W） |
| `setSummary(leafCol, Aggregator)` / `clearSummary` | 表尾合计行 |

## 编辑与撤销

| 方法 | 语义与边界 |
|---|---|
| `isRowDirty(raw)` / `getDirtyRows()` / `commitDirtyRows()` / `discardDirtyRows()` | 脏行 = 覆盖层存在；提交 = 逐格 CellEditListener 回调 + 清覆盖层 |
| `undo()` / `redo()` / `canUndo()` / `canRedo()` | 撤销单元 = 单格；一次粘贴 = 一个单元 |
| `setSpan(raw, col, rowspan, colspan)` | 合并单元格；<1 抛 IAE；越界 IOOBE |
| `setRowStatus(raw, Status)` | 语义底色（被自定义行色压制——见着色优先级） |

## 导出与无头

| 方法 | 说明 |
|---|---|
| `exportCsv / exportTsv / exportExcel / exportHtml` | 可选全行（绕分页） |
| `copyTsvToClipboard()` / `toTsv()` | 剪贴板 TSV |

## 交互开关

| 方法 | 说明 |
|---|---|
| `setStripe` / `setHighlightOnHover` / `setRowFlashOnUpdate` / `setDragSortable` / `setRowExpandText` / `setRowExpandRenderer` / `setEmptyComponent` | 各开关语义见组件页「行外观开关」节 |
