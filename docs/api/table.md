# AstTable 方法参考（API）

> 门面公共方法的**语义级**参考：参数约束、返回语义、边界行为、线程口径。
> 例子与视觉介绍见[组件页](../components/table.md)；内核实现见
> [表格内核](../deep-dive/table-internals.md)。

## 数据操作

| 方法 | 语义与边界 |
|---|---|
| `setRows(List<Object[]>)` | 整表替换（防御拷贝）。**副作用**：进行中的单元格编辑先取消（不提交——A4 终审：原编辑器仍绑旧视图行号，事后提交串到新数据同号行）、清编辑覆盖层与撤销栈（raw 键控语义失效）、清选择；diff 后触发行闪示 |
| `addRow(Object... values)` / `addRows(List)` | 尾部追加；非法参数（null/元素 null/长度不匹配）抛 IAE 且**不动进行中的编辑会话**（先校验后收口，Wave3 ① M1）；空列表 no-op 直接返回（不结构变更不收口）。参数合法且非空时体首**无条件**收口进行中的编辑（stop 优先提交落原 raw 行、随排序保持，被拒则取消；Wave3 ①——**行为变化**：无排序时同样收口（提交或取消进行中编辑——后台轮询式追加会打断编辑）；排序/漏斗筛选激活时新行入排序位或过滤位置换视图行号，此收口防事后提交串行/静默丢失） |
| `clearRows()` | 清空（覆盖层/撤销同清；进行中的编辑取消不提交） |
| `getValueAt(int row, int col)` | **实效值**：编辑覆盖层优先，回落模型值。行号为视图行（含详情行语义） |
| `setValueAt(int rawRow, int leafCol, Object value)`（A4） | 程序化写格，**raw 行**坐标（排序/筛选稳定）。走编辑覆盖层——与用户编辑同链：标脏、入撤销栈、`CellEditListener`/列值监听通知、重绘；不写回模型。**同实效值写入、或 `null` 施于未编辑格（无覆盖条目）：完全 no-op**（不写覆盖层/不标脏/不通知/不入栈——A4 终审裁定，有意偏离用户编辑提交的边界行为：后台同步循环反复写同值不标脏）；`null` = 清除该格编辑（删覆盖条目、回模型原值，行内无残余编辑时摘脏；实效值有变时可撤销）；不受 `setEditable` 门控；行/列越界 IOOBE（消息附界） |
| `removeRows(int... rawRows)` / `removeRow(int rawRow)`（A4） | **手术式**删行（raw 行）：内核覆盖层/脏行/撤销重做栈/格行底墨色与模型展开集/合并/行状态/树登记按 old→new 映射平移，被删键条目摘除；撤销/重做单元任一键被删 → **整组丢弃**。树模式级联子孙。进行中的单元格编辑在校验后、手术前收口：`stopCellEditing` 按正确 raw 提交（随后随行平移/摘除），被拒（非法输入）则 cancel。原子：全量校验（含级联）后才动刀——越界 IOOBE 整体不动（编辑会话亦不动）；空数组 no-op、null IAE；去重、无序可。合计缓存失效（dataVersion）、分页重切（越界页钳末页）、选择清空（UI + 模型镜像） |

## 查询（2026-11 批一）

| 方法 | 语义与边界 |
|---|---|
| `findRow(int leafCol, Object value)` | 实效值 equals 匹配，返回**原始行号**（升序首个）；跨排序/过滤稳定；无匹配 -1；null 不匹配；列越界 IAE |
| `findRows(int leafCol, Object value)` | 同上返回全部（升序数组，无匹配空数组） |

**行号口径**：本组件有三套行号——`raw`（原始，跨排序/过滤/分页稳定）、
视图行（排序/过滤后的数据序）、桥行（含展开详情行）。查询与状态 API
（setRowStatus/setSpan、底色族 setCellBackground/setRowBackground、墨色族
setCellForeground/setRowForeground）、定位（scrollToRow）与程序化增删改
（setValueAt/removeRows）统一用 **raw**；选择 API 用视图行。视图行 → raw 用门面
`rawRowOf(dataRow)` / `getSelectedRawRows()`（计入表头漏斗筛选与展开行）；`getModel().rawRowOf`
是**模型**视图换算（未计漏斗筛选），不可用于门面行号。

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
| `addRowClickListener` / `removeRowClickListener`、`addRowDoubleClickListener` / `removeRowDoubleClickListener`（A5 弱引用多播） | 行点击 / 行双击（数据视图行口径，与旧口一致；弱引用持有——匿名 lambda 请保持外部引用；add(null) 抛 IAE、remove(null) 无操作）。旧单槽 `setRowClickListener` / `setRowDoubleClickListener` 已弃用（保行为） |
| `setRowContextMenuProvider` | 行级右键菜单（视图行口径） |
| `addPasteListener` / `removePasteListener`（A5 弱引用多播；门面聚合、内核单槽 = 聚合点） | 粘贴聚合回调；旧单槽 `setPasteListener` 已弃用（保行为；改写门面 legacy 槽，不再直写内核，已注册多播不被顶掉） |
| `addRowDragListener` / `setCellEditListener`（core 单槽） | 拖排多播 / 旧单槽口（新代码用门面 `addCellEditListener` 多播） |

## 定位与分页（批二）

| 方法 | 语义与边界 |
|---|---|
| `scrollToRow(int rawRow)` | 分页自动翻页 → 滚动可见 → 行闪示。被筛选隐藏 no-op；越界 IOOBE。跨页翻页经 `setPage`——翻页前同样先收口进行中编辑（批次A①；目标行在本页时不翻页、编辑不动） |
| `setPage(int)` / `getPage` / `getPageCount` / `setPageSize` | 1 基页号；切片在排序/筛选之后（详见内核篇 §3）；`setPage` / `setPageSize` 前先收口进行中编辑——stop 优先提交落原 raw 行（批次A①；Wave2 A2 补 `setPageSize`） |

## 选择 / 排序筛选 / 列

| 方法 | 语义与边界 |
|---|---|
| `setSelectedRow(int)` / `setSelectedRows(int[])` / `getSelectedRow(s)` / `clearRowSelection` / `setSelectionMode` | 视图行口径；SINGLE/MULTIPLE |
| `rawRowOf(int dataRow)` / `getSelectedRawRows()`（A4 终审） | 视图行 → raw：前者单行（越界 IOOBE），后者与 `getSelectedRows()` 逐位对应（同长同序）；排序 + 表头漏斗筛选 + 展开详情行下均与 `getValueAt` 同一索引空间 |
| `setSort(leafCol, SortDir)` / `setFilter(leafCol, query)` / `clearFilter` / `getColumnFilter` | 排序/筛选后 raw 行号不变（查询稳定性的来源）；`setSort` / `setFilter` / `clearFilter` 前先收口进行中编辑——stop 优先提交落原 raw 行（批次A①；表头点击路径 Wave2 A1、`setFilter`/`clearFilter` Wave2 A3+复审 I1 收口——**含表头漏斗弹层内核直达路径**，收口在内核校验后执行；`setSort` 的 leafCol 界校验前置——越界 IOOBE 不动编辑会话，Wave3 ① 1.4）。编辑会话收口自此覆盖**全部行结构变更路径**（removeRows/setRows/clearRows/setSort/setPage/setPageSize/setFilter/clearFilter + 展开箭头两路（C7 详情/树形）/拖拽重排/排序下 `addRow`·`addRows`——Wave2 登记的三条 opt-in 未收口面已于 Wave3 ① 清零）；列结构变更 `setColumnVisible` 亦已收口（Wave4 B1，见下行） |
| `setColumnVisible(title, b)` / `isColumnVisible` / `setColumnRenderer(title, renderer)` / **`setColumnWidth(title, px)`**（批三） | 按标题定位叶子列；宽度走 Swing 列模型（<40 钳 COL_MIN_W）。`setColumnVisible` 前先收口进行中编辑——stop 优先提交落原 raw 行、提交被拒则取消（Wave4 B1：JDK `JTable.columnRemoved`/`columnAdded` 自 `removeEditor`，此前隐藏/恢复任一列都会静默丢弃进行中的编辑值）；先校验后收口（null/未知标题 IAE 不动编辑会话），可见性未变化的幂等调用为 no-op 不收口 |
| `setSummary(leafCol, Aggregator)` / `clearSummary` | 表尾合计行 |

## 编辑与撤销

| 方法 | 语义与边界 |
|---|---|
| `isRowDirty(row)` / `getDirtyRows()` / `commitDirtyRows()` / `discardDirtyRows()` | 视图行口径；脏行 = 覆盖层存在；提交 = 逐格 CellEditListener 回调 + 清覆盖层（不清撤销栈）；**丢弃同清撤销/重做栈**（A4：撤销单元与覆盖层同生共死，残留单元经 undo 会复活已丢弃编辑） |
| `undo()` / `redo()` / `canUndo()` / `canRedo()` | 撤销单元 = 单格；一次粘贴 = 一个单元；上限 100。`setRows`/`clearRows`/`discardDirtyRows` 清空；`removeRows` 手术（含被删键单元整组丢弃、其余平移） |
| `setEditable(boolean)` / `isEditable()`（A4） | 只读开关（默认 true）：false 禁双击/F2 编辑与 Ctrl+V 粘贴写入，编辑会话中关闭 = 取消（不提交、不入栈、不标脏）；显示/选中/滚动不变；程序化 `setValueAt` 不受门控 |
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
