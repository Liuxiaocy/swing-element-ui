# Table 表格

MES 最高频组件：批次表、参数录入表、报表共用的数据网格载体。`AstTable` 为门面
（JTable 内核 mac 渲染层 + 表尾合计行），配套 `AstTableColumn` 列定义与
`AstTableModel` 数据模型。**行号口径**：公开 API 的行参数一般为**数据视图行号**
（排序 + 筛选后的可见数据行序，展开详情行不占号）；例外为 **raw 原始行号**（排序/筛选下
稳定）：`setSpan`/`setRowStatus` 行锚点、`findRow` 查询与格/行着色族、`scrollToRow` 定位、
程序化增删改 `setValueAt`/`removeRows`（见[程序化增删改](#程序化增删改a4)）；视图行号 → raw 换算用
`rawRowOf(dataRow)` / `getSelectedRawRows()`（勿用 `getModel().rawRowOf`——未计表头漏斗筛选）；`getRowCount()` 含展开详情行
（1.x 既有口径，有展开行时可大于最大有效数据行号）。线程口径：所有公开方法仅 EDT。

## 快速开始

4 列批次表：列定义（含类型化编辑器）→ 建表 → 加数 → 档位 → 装窗。

```java
import java.time.LocalDate;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTableColumn[] cols = {
        new AstTableColumn("批次号", 140),
        new AstTableColumn("产品", 120),
        new AstTableColumn("数量", 90, AstTable.Align.RIGHT).editor(AstTableColumn.EditorType.NUMBER),
        new AstTableColumn("交期", 120).editor(AstTableColumn.EditorType.DATE)};
AstTable table = new AstTable(cols);
table.addRow("LOT-2601", "晶圆A", 500, LocalDate.of(2026, 10, 15));
table.addRow("LOT-2602", "晶圆B", 320, LocalDate.of(2026, 10, 18));
table.setSize(AstTable.SIZE_DEFAULT);            // 表头 36px / 数据行 32px（LARGE 44/40，SMALL 32/28）

JFrame frame = new JFrame("批次表");
frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
frame.getContentPane().add(new JScrollPane(table));
frame.setSize(640, 320);
frame.setVisible(true);
```

## 数据操作

```java
import java.util.Arrays;
import java.util.List;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("批次号", 140), new AstTableColumn("数量", 90)});

table.addRow("LOT-2601", 500);                   // 追加一行（值个数 = 叶子列数，不能含 null）
List<Object[]> snapshot = Arrays.asList(         // 整体替换：清编辑覆盖层与选择
        new Object[]{"LOT-2601", 500},
        new Object[]{"LOT-2602", 320});
table.setRows(snapshot);
int rows = table.getRowCount();                  // 视图口径：排序 + 筛选后的可见行
Object qty = table.getValueAt(0, 1);             // 编辑覆盖层优先——未提交编辑也读得到
table.clearRows();                               // 清空（覆盖层与选择一并清）
```

数据增删/排序/筛选请走门面 API（每次修改后门面自动刷新内核视图）；
`getModel()` 返回的模型是唯一数据源，但**直改模型不会刷新内核视图**
（模型无变更通知机制，契约同展开状态）。

## 排序与筛选

- **排序**：表头点击循环 ASC → DESC → NONE（仅 `sortable` 列；组列不支持排序）；
  程序化 `setSort`。排序按模型原始值比较——**编辑值不参与排序键**。排序/切换筛选清空选择。
- **筛选**：`setFilter` 列包含匹配、多列条件之间 AND；空 query 清该列；筛选到 0 行触发空态。
  表头每列带筛选漏斗入口（双色态：未筛选 placeholder 色 / 已筛选 primary 派生墨；
  窄列 < 44px 隐藏），点击弹出筛选面板（输入预填 + 确定/清除，ENTER 提交），
  与 `setFilter` 同源（`getColumnFilter` 可查）。

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("批次号", 140, true),                          // 三参 = 可筛选
        new AstTableColumn("数量", 90, AstTable.Align.RIGHT,
                true, AstTableColumn.Fixed.NONE, true, null)});           // 完整七参（可排序+可筛选）

table.setSort(1, AstTableModel.SortDir.ASC);     // 程序化排序（ASC/DESC/NONE）
table.setFilter(0, "26");                        // 列包含匹配；多列之间 AND
String q = table.getColumnFilter(0);             // 该列当前筛选文本（无筛选 null）
table.clearFilter();                             // 清全部筛选
```

## 编辑（类型化编辑器 + 矩形粘贴 + 脏行）

- **双击单元格进入编辑**（Enter 提交 / Esc 取消）。1.x 的「双击切换展开」已让位——
  展开改为点击第一列行首 chevron。提交值写入内核编辑覆盖层，**不写回模型**
  （编辑通路不落模型）；取值口（渲染/`getValueAt`/导出）覆盖层优先，所见即所得。
- **列级类型化编辑器**（`AstTableColumn.EditorType`，构造后 `.editor(...)` 链式配置）：
  `TEXT` 文本（默认）/ `NUMBER` 数字（非法输入拒绝提交）/ `CHECKBOX` 布尔（翻转即提交）/
  `COMBO` 下拉（选项 = 列元数据，必须走 `editor(EditorType, String[])` 给定）/
  `DATE` 日期（复用 AstDatePicker 弹层，弹出即选）。编辑器配置属**配置期**设定，
  编辑会话进行中不得修改。
- **Ctrl+V 矩形粘贴**：以当前格为矩形左上角，系统剪贴板 TSV 逐格解析写入——
  **事务语义：任一格类型转换失败整批拒绝**（现场 WARNING 消息提示拒绝格位置），
  全部成功才写入；越界行列截断（越出表尾/表右、遇展开详情行整批截断）。
  类型转换与编辑器同一语义（NUMBER 数字字面量、CHECKBOX true/1）。**空串统一清格**
  （编辑 V2）：CHECKBOX/COMBO/DATE（及 NUMBER）的空格串（trim 后）= 清格——覆盖层写
  `""`（渲染为空），Excel 含空格往返不再整批拒绝；该语义仅粘贴路径生效（TEXT 列空串
  原样透传），编辑器提交路径不变。

```java
import java.time.LocalDate;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTableColumn[] cols = {
        new AstTableColumn("参数", 160),
        new AstTableColumn("设定值", 100, AstTable.Align.RIGHT).editor(AstTableColumn.EditorType.NUMBER),
        new AstTableColumn("启用", 80).editor(AstTableColumn.EditorType.CHECKBOX),
        new AstTableColumn("工位", 120).editor(AstTableColumn.EditorType.COMBO, new String[]{"WS-1", "WS-2"}),
        new AstTableColumn("生效日", 120).editor(AstTableColumn.EditorType.DATE)};
AstTable table = new AstTable(cols);
table.addRow("温度上限", 120, Boolean.TRUE, "WS-1", LocalDate.of(2026, 10, 1));

// 双击编辑、Ctrl+V 矩形粘贴后，脏行行首显示 3px primary 竖条：
boolean dirty = table.isRowDirty(0);             // 该行是否有未提交编辑
int[] dirtyRows = table.getDirtyRows();          // 全部脏行（升序；被筛选隐藏的脏行不出现）
table.commitDirtyRows();                         // 批量提交（见下）
table.discardDirtyRows();                        // 或：丢弃全部未提交编辑，值回模型原值
```

**脏行与批量提交**：`commitDirtyRows()` 按脏格升序逐格发出编辑通知
（old = 模型原值、new = 编辑值）——业务落库挂点（内核 CellEditListener，包内钩子），
随后清编辑覆盖层与脏标记，表格显示回模型值。两个口径注意：

1. **通知幂等**：粘贴格在粘贴时已「逐格 + 聚合（`onPasted`）」双通知过，`commitDirtyRows()`
   会再次通知同一载荷——通知处理按 update 型实现（幂等）；
2. **可见性**：`commitDirtyRows()` 连被筛选隐藏的脏行一起提交通知
   （`getDirtyRows()` 仅列可见脏行）。

**粘贴聚合通知（编辑 V2）**：`addPasteListener(PasteListener)` 注册聚合回调（监听器由组件
强引用持有，匿名 lambda 可直接传入）——一次粘贴事务成功后**单次**回调
`onPasted(rowCount, colCount, firstRow, lastRow)`（EDT；rowCount =
实际写入行数，colCount = 单行最大写入列数，firstRow/lastRow = 首末写入行的数据视图行号），
与逐格通知并存（先逐格、后聚合）；整批拒绝不回调。
业务可据此做一次性刷新/落库标记，不再被迫逐格幂等。旧单槽 `setPasteListener` 已弃用
（null 清除语义保留；内核单槽现为门面聚合点——桥常驻，旧 setter 改写门面 legacy 槽，不再顶掉已注册的多播监听）。

## 程序化增删改（A4）

门面写格 / 删行 / 只读开关。坐标一律 **raw 原始行号**（排序/筛选下稳定，由 `findRow` 取得，
或由 `rawRowOf(dataRow)` / `getSelectedRawRows()` 从数据视图行 / 选中行换算；与 `getValueAt` 的数据
视图行号不同）。

- **写格** `setValueAt(rawRow, leafCol, value)`：走编辑覆盖层，与用户编辑**同一提交链**——标脏、
  入撤销栈（可 `undo`/`redo`）、发出编辑通知（`CellEditListener` / 列值监听）、重绘；**不写回
  模型**（合计按模型原值的既有口径不变）。**同实效值写入、或 null 施于未编辑格：完全 no-op**（不写
  覆盖层、不标脏、不通知、不入撤销栈——后台同步循环反复写同值不会把整表标脏）；`value == null`
  = **清除该格编辑**（回模型原值，行内无残余编辑格时同步摘脏；该清除本身可撤销）。被筛选隐藏
  的行同样可写；不受 `setEditable(false)` 门控（只读限制的是用户编辑入口）。行/列越界抛
  `IndexOutOfBoundsException`（消息附界）。
- **删行** `removeRows(int... rawRows)` / `removeRow(rawRow)`：**手术式**——存活行的未提交编辑、
  脏标记与撤销/重做历史**随行保留**（键平移，不串行）；含被删行键的撤销/重做单元**整组丢弃**
  （一次粘贴跨被删行与存活行则整组丢）；格/行底色与墨色、展开标记、合并单元格、行状态随行平移，
  被删行的一并摘除。树模式删父行**级联删除全部子孙**。进行中的单元格编辑先**收口**：提交（按正确
  行落格，随行平移；被编辑行被删则随行摘除、不落邻行），提交被拒（如 NUMBER 非法输入）则取消。
  **原子性**：任一行号越界抛 `IndexOutOfBoundsException`（消息附界）且整体不动；空数组 no-op，
  `null` 抛 `IllegalArgumentException`；行号无须升序、重复自动去重。删后合计重算、分页当前页重切
  （页号越界钳到末页）、**选中清空**。
- **只读** `setEditable(false)` / `isEditable()`：禁双击 / F2 进入编辑与 Ctrl+V 粘贴写入；显示、
  选中、滚动不变；编辑会话进行中关闭 = **取消**（编辑器半成品不提交、不入撤销栈、不标脏）。

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("批次号", 140), new AstTableColumn("数量", 90)});
table.addRow("LOT-2601", 500);
table.addRow("LOT-2602", 320);
table.addRow("LOT-2603", 180);
table.setSort(1, AstTableModel.SortDir.DESC);    // 排序不改变 raw 行号

int raw = table.findRow(0, "LOT-2602");          // raw 原始行号（排序/筛选下稳定）
table.setValueAt(raw, 1, 300);                   // 写格：标脏、可撤销、发编辑通知
table.setValueAt(raw, 1, 300);                   // 同实效值：完全 no-op（不标脏/不通知/不入撤销栈）
table.setValueAt(raw, 1, null);                  // null = 清除该格编辑（回模型原值 320）
table.undo();                                    // 撤销「清除」→ 300 回来
table.setSelectedRow(0);                         // 选中视图行 0（降序首行 LOT-2601）
table.removeRows(table.getSelectedRawRows());    // 删所见选中行（视图行 → raw；其余行的编辑/撤销历史保留）
table.removeRow(table.findRow(0, "LOT-2603"));   // 单行便捷（树模式级联删子孙）；LOT-2602 的编辑随行保留
table.setEditable(false);                        // 只读：禁双击/F2 编辑与粘贴
boolean editable = table.isEditable();           // false
```

**行为变化与缺陷修复（A4）**：

1. `discardDirtyRows()` 同时清空撤销/重做历史（原保留——撤销单元与覆盖层同生共死，残留单元会经
   `undo` 把已丢弃的编辑写回）；
2. `removeRows` 后选中清空（结构性变更后数据视图行号失效，宁清勿错——不做选中平移）；
3. [AstCrudPage](crudpage.md) 内存模式删行（`removeMemoryRows`）改经 `removeRows` 真删：不再回跳
   第 1 页（当前页重切补位）。（经 `setDeleteConfirm` 确认闭环时，回调后的自动 `reload()` 会整页
   重灌——当前页未提交编辑/撤销历史随之清空；手术式保留只在直调 `removeMemoryRows` 时可见。）
4. `setRows` / `clearRows` 时进行中的单元格编辑**取消不提交**（缺陷修复：原编辑器仍绑旧视图行号，
   事后提交会串到新数据的同号行）。

## 导出

当前视图一键导出（排序 + 筛选后的可见行 × 叶子列，首行为叶子列标题）；
行展开详情、合计行、行状态不参与；合并视觉不影响导出（被合并格各自导出自身值）；
编辑覆盖层优先——**导出包含未提交的编辑（所见即所得）**。

```java
import java.io.File;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("批次号", 140), new AstTableColumn("数量", 90)});
table.addRow("LOT-2601", 500);

File out = table.exportCsv(new File("lots.csv")); // RFC 4180 + UTF-8 BOM（中文 Excel 直开不乱码）
String tsv = table.toTsv();                       // TSV 文本（\t 分列、\r\n 分行；格内 tab/换行 → 空格）
table.exportExcel(new File("lots.xls"), true); // 批二十五：SpreadsheetML XML——Excel/WPS 双击直开，

table.exportHtml(new File("lots.html"), true); // 批三十四：自包含 HTML5——浏览器直开 + 打印友好
                                                   // 数字类型保留（Excel 内可计算）+ 表头加粗 + 列宽估算；true = 全量跨页
table.copyTsvToClipboard();                       // 复制到系统剪贴板（Excel 可直接粘贴）
```

## 合并与冻结

**合并单元格** `setSpan(rawRow, leafCol, rowspan, colspan)`：锚点 (raw 行, 叶子列)
向下跨 rowspan 行、向右跨 colspan 列（语义详见
`docs/superpowers/specs/2026-09-23-table-span-design.md`）：

- **视图跟随**：rowspan 从锚点当前视图位置向下数 rowspan 个**可见数据行**——跳过
  展开详情行、表尾截断；排序/过滤/展开后合并区域随视图自动重算（两遍绘制）。
- **colspan 截断**：叶子列末尾、冻结边界（跨边界 span 两侧各自截断互不越界）、
  自定义 renderer 列边界。锚点文本取值口数据（编辑覆盖层优先）。
- **冻结带内锚点不渲染合并视觉**（V1）——带内格照常渲染，滚动区锚点照常。

**冻结列** `AstTableColumn.Fixed`：`LEFT` 固定视口左缘 / `RIGHT` 固定右缘，水平滚动
保持可见；冻结集合 = 按叶子列序带标记的最大连续前缀/后缀，拖宽不改变冻结集合。

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("车间", 120),
        new AstTableColumn("批次号", 140),
        new AstTableColumn("操作", 100, AstTable.Align.CENTER,
                false, AstTableColumn.Fixed.RIGHT, false, null)});   // 冻结在右缘
table.addRow("FAB-1", "LOT-2601", "详情");
table.addRow("FAB-1", "LOT-2602", "详情");
table.addRow("FAB-2", "LOT-2603", "详情");

table.setSpan(0, 0, 2, 1);                        // 「FAB-1」向下合并 2 行（视图跟随）
table.setRowStatus(2, AstTableModel.Status.WARNING); // 行状态底色（SUCCESS/WARNING/DANGER/INFO）
```

## 行展开 · 合计行 · 右键菜单 · 空态

- **行展开**：点击第一列行首 chevron 切换；详情渲染二选一——`setRowExpandText`
  文本 / `setRowExpandRenderer` 组件（优先级更高），按 raw 行索引取值。
  门面无程序化展开 API（直改 `model.toggleExpanded` 不会刷新视图）。
- **合计行**：`setSummary(leafCol, agg)` 注册后表尾出现独立合计行（非 JTable 行）；
  预置 `AstTableModel.SUM / AVG / COUNT`（agg = null 同 SUM），未注册聚合的首列显示
  「合计」标签。聚合对象为当前视图行（筛选联动）。
- **右键菜单**：`setContextMenu` 挂载 [AstContextMenu](astcontextmenu.md)——右键命中行
  同步选中后菜单在光标处弹出（展开详情行不可选不改选中）；action 里读
  `getSelectedRow()` / `getValueAt()` 即所见即所得。null 撤销挂载。
- **空态**：无可见数据（含筛选到 0 行）时，`setEmptyComponent` 的组件显示于视口中央
  （表头仍可见）；null 移除，空态显示中可随时更换组件。

```java
import org.swelement.ui.AstContextMenu;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("批次号", 140), new AstTableColumn("数量", 90)});
table.addRow("LOT-2601", 500);

table.setRowExpandText(raw -> "来料明细 #" + raw);          // 行展开：详情文本（按 raw 行）
table.setSummary(1, AstTableModel.SUM);                     // 合计行：数量列求和
table.setContextMenu(new AstContextMenu()                   // 右键菜单（可链式 addItem）
        .addItem("暂停批次", () -> { })
        .addItemDanger("报废批次", () -> { }));
table.setEmptyComponent(new AstEmpty("暂无批次数据"));        // 空态（视口中央）
```

## 树形层级（V2 备忘池销账）

行级树形层级：`AstTableModel` 登记父子关系（`addRow(parentRaw, values)`），第一叶子列
承载缩进（每层 16px）+ 展开 chevron（仅 `hasChildren` 行），子行是真实数据行——参与
选择/导出/行状态（区别于「行展开」的详情区块）。树形登记是**模型层 API**，推荐
「先登记后建表」（构造前完成全部 addRow）；默认全收起（视图 = 根集）；树展开状态
与「行展开」（C7 详情区块）状态相互独立、绝不共享。

```java
import java.util.Arrays;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTableColumn[] cols = {
        new AstTableColumn("物料", 160), new AstTableColumn("数量", 90, AstTable.Align.RIGHT)};
AstTableModel model = new AstTableModel(Arrays.asList(cols));   // 树形登记是模型层 API
int bom = model.addRow(-1, new Object[]{"成品-整机", 1});       // BOM 根（-1 = 根；返回 raw 行索引）
model.addRow(bom, new Object[]{"部件-主板", 2});                // 父须先行登记（否则 IAE 附违规值）
model.addRow(bom, new Object[]{"部件-电源", 1});
model.addRow(1, new Object[]{"零件-电容", 24});                 // 挂在 raw 1「主板」下（第三层）
model.setRowExpanded(bom, true);                                // 默认全收起；按层展开可见子行
AstTable table = new AstTable(model);                           // 先登记后建表（构造读取当前视图）
```

- **展开 API**：`setRowExpanded(raw, on)`（越界 IAE 附值）/ `toggleTreeExpanded(raw)`
  （无子 no-op）/ `expandAll()` / `collapseAll()`；视图 = 自根 DFS 扁平化可见树
  （父定子随）；展开/收起变更清空选择（结构代数既有纪律）。
- **排序**：表头排序只重排**兄弟集合**（与平表同一比较器递归应用，子随父——全局扁平
  排序在树模式为禁用语义）。
- **导出**：`toTsv` 按可见视图行导出——展开的子行在、收起的子树不在。
- **冻结组合**：树列常配冻结首列；横向滚动后 chevron/缩进经冻结覆盖层同墨可见。
- **键盘**：lead 行有子时 `→` 展开 / `←` 收起（展开后 lead 保持，键盘焦点连续）；
  叶子行左右键交还既有列导航语义（不吞键）。
- **互斥**：树模式与「行展开」（C7 详情区块）互斥——树模式下详情展开不渲染不命中
  （API 不删除，V1 裁定）。

V1 边界：树列固定为**第一叶子列**（不可配置树列）；**懒加载不做**（子须随父先行登记，
父未先行登记 IAE 附值）；筛选为**自上而下裁剪**（父不匹配 → 整棵子树不入视图；
子匹配父不匹配 ⇒ 子随父隐藏）；构造后经 `getModel().addRow(parent, ...)` 增量登记沿用
「直改模型不刷新内核视图」既有契约（推荐先登记后建表）。

## 方法总表

AstTable 门面公开成员按功能分组列出（不含自检入口 `main`；高级交互、行闪示等后续批次方法
另见文末各专节），列定义 `AstTableColumn` 全 API 见下节。

### 构造与模型

| 方法 | 说明 |
|---|---|
| `AstTable(AstTableColumn[])` | 构造（列定义数组；null/空/含 null 抛 IllegalArgumentException） |
| `AstTable(Column[])` | 构造（旧版 `AstTable.Column` 薄子类，2/3 参构造器兼容 1.x） |
| `AstTable(AstTableModel)` | 构造（既有数据模型） |
| `getModel()` | 数据模型（直改不刷新内核视图——增删/排序/筛选走门面 API） |

### 尺寸与布局

| 方法 | 说明 |
|---|---|
| `setSize(int)` | 档位（`SIZE_LARGE`/`SIZE_DEFAULT`/`SIZE_SMALL`） |
| `setSize(SizeTier)` | 类型安全档位入口（推荐，序数与 int 一致） |
| `getTier()` | 当前档位（0/1/2） |
| `getHeaderHeight()` | 表头总高（组列两段式 = 2 × 行高） |
| `getRowHeight()` | 数据行行高 |
| `getTotalWidth()` | 叶子列总宽 |
| `getPreferredSize()` | 首选尺寸（自然公式；显式 setPreferredSize 优先） |
| `getMinimumSize()` | 最小尺寸（至少一列一行） |

### 数据操作

| 方法 | 说明 |
|---|---|
| `addRow(Object...)` | 追加一行（长度 = 叶子列数、不能含 null，否则 IAE） |
| `setRows(List<Object[]>)` | 整体替换（清编辑覆盖层、撤销/重做栈与选择；进行中的单元格编辑取消不提交） |
| `clearRows()` | 清空（同上） |
| `setValueAt(int rawRow, int leafCol, Object)` | 程序化写格（A4）：走编辑覆盖层——标脏、可撤销、发编辑通知；同实效值或 null 施于未编辑格：完全 no-op（不标脏/不通知/不入栈）；null = 清除该格编辑；越界 IOOBE |
| `removeRows(int... rawRows)` | 手术式删行（A4）：存活行编辑/撤销历史随行保留、含被删键的撤销单元整组丢弃；树模式级联子孙；进行中的编辑先提交收口（被拒则取消）；越界 IOOBE 且整体不动；空数组 no-op、null IAE；选中清空 |
| `removeRow(int rawRow)` | 单行便捷（同上） |
| `getRowCount()` | 行数（视图口径，含展开详情行） |
| `getColumnCount()` | 叶子列数 |
| `getValueAt(int, int)` | 单元格值（编辑覆盖层优先） |

### 选择

| 方法 | 说明 |
|---|---|
| `getSelectedRow()` | 首个选中数据视图行（-1 无） |
| `setSelectedRow(int)` | 设置选中（-1 取消；越界抛 IndexOutOfBoundsException） |
| `getSelectedRows()` | 全部选中行（升序；展开详情行/被筛选隐藏行不在其中） |
| `getSelectedRawRows()` | 选中行的 raw 原始行号（A4 终审；与 `getSelectedRows()` 逐位对应——可直接交 `removeRows`） |
| `rawRowOf(int dataRow)` | 数据视图行号 → raw（A4 终审；排序 / 表头漏斗筛选 / 展开行下与 `getValueAt` 同口径；越界 IOOBE）——勿用 `getModel().rawRowOf`（未计漏斗筛选，漏斗下错位） |
| `setSelectedRows(int[])` | 批量替换选中（null 抛 IAE；校验先于变更、批量原子；单选仅留最后一行） |
| `clearRowSelection()` | 清空选择 |
| `setSelectionMode(SelectionMode)` | 单选/多选（切换清空选择；多选 = 单击替换、Ctrl toggle、Shift 区间、Ctrl+A 全选） |

> **多选修饰键随平台**（Swing 内核按平台菜单快捷键掩码判定 toggle）：Windows/Linux 为 **Ctrl+单击**，macOS 为 **Cmd+单击**（Ctrl+单击在 macOS 是系统右键语义，不触发多选）。

### 排序与筛选

| 方法 | 说明 |
|---|---|
| `setSort(int, SortDir)` | 按叶子列升/降/无（清选择；编辑值不参与排序键）；排序前先收口进行中编辑——stop 优先提交落原 raw 行（批次A①；表头点击路径 Wave2 A1 同收口） |
| `setFilter(int, String)` | 列包含匹配筛选（多列 AND；空 query 清该列）；筛选前先收口进行中编辑——先提交保数据不丢（Wave2 A3+复审 I1：过滤可能滤隐藏被编辑行，含表头漏斗弹层路径，收口在内核校验后执行） |
| `getColumnFilter(int)` | 该列筛选文本（无筛选或列不存在返回 null） |
| `clearFilter()` | 清全部筛选（同样先收口进行中编辑——Wave2 A3+复审 I1：收口在内核 core.clearFilter 执行，含表头漏斗清除路径） |

### 编辑与脏行

| 方法 | 说明 |
|---|---|
| `isRowDirty(int)` | 该数据行是否有未提交编辑（越界抛 IndexOutOfBoundsException） |
| `getDirtyRows()` | 全部脏行（升序；被筛选隐藏的脏行不出现） |
| `commitDirtyRows()` | 批量提交（逐格通知 → 清覆盖层；含被筛选隐藏的脏行；不清撤销栈） |
| `discardDirtyRows()` | 丢弃全部未提交编辑（值回模型原值）；A4 起**同清撤销/重做历史**（原保留——undo 会复活已丢弃编辑） |
| `undo()` / `redo()` | 撤销/重做一个编辑单元（单格提交或整次粘贴 = 一单元；上限 100，超出丢最旧）；空栈 no-op |
| `canUndo()` / `canRedo()` | 撤销/重做栈是否非空 |
| `setEditable(boolean)` / `isEditable()` | 只读开关（A4；默认 true）：false 禁双击/F2 编辑与粘贴，编辑中关闭 = 取消不提交；显示/选中/滚动不变 |
| `addPasteListener(PasteListener)` / `removePasteListener(PasteListener)` | 粘贴聚合通知（编辑 V2：成功粘贴单次回调 `onPasted`；拒绝不回调；监听器由组件强引用持有，匿名 lambda 可直接传入；add(null) 抛 IAE、remove(null) 无操作） |
| `setPasteListener(PasteListener)` | **已弃用**（单槽遗留口）——改用 addPasteListener / removePasteListener；null 清除语义保留；R7 门面聚合：改写门面 legacy 槽，已注册多播不被顶掉 |

### 导出

| 方法 | 说明 |
|---|---|
| `exportCsv(File)` | 导出 CSV（RFC 4180 + UTF-8 BOM；throws IOException）——**分页开启时仅当前页** |
| `exportCsv(File, boolean allRows)` | allRows=true 时绕过分页切片导出全量视图（排序+筛选后全部行；导出后页号/选择不变） |
| `exportTsv(File, boolean allRows)` | 同口径 TSV 落盘（UTF-8 无 BOM） |
| `toTsv()` | TSV 文本（首行叶子列标题；分页开启时仅当前页） |
| `copyTsvToClipboard()` | TSV 复制到系统剪贴板（Excel 直接粘贴；分页开启时仅当前页） |

### 行外观开关（2026-09-29 兑现文档承诺）

| 方法 | 说明 |
|---|---|
| `setStripe(boolean)` / `getStripe()` | 斑马纹（默认 **true**——内核既有常开口径暴露为开关；按**视图行号**奇偶，排序/筛选/分页后自动跟随；false 时常规行统一 fillBlank 并全行补画分隔线） |
| `setHighlightOnHover(boolean)` / `getHighlightOnHover()` | 行 hover 高亮（默认 **true**；false 关闭叠加并停 MOUSE_MOVED 追踪） |

行底优先级：**选中行底 > hover 叠加 > 斑马 > 常规**（hover 对胜出底色做末态合成）。

### 合并与行状态

| 方法 | 说明 |
|---|---|
| `setSpan(int, int, int, int)` | 合并单元格（raw 行锚点；rowspan/colspan < 1 抛 IAE；rawRow/leafCol 越界抛 IndexOutOfBoundsException） |
| `setRowStatus(int, Status)` | 行状态底色（null 抛 IAE） |

### 功能 API 三族（2026-11-05 批一）

| 方法 | 说明 |
|---|---|
| `findRow(int leafCol, Object value)` | 按值查首个匹配行——实效值（编辑覆盖层优先）equals 匹配，返回**原始行号**（跨排序/过滤稳定）；无匹配 -1；列越界抛 IAE |
| `findRows(int leafCol, Object value)` | 同上，返回全部命中（升序数组；无命中空数组） |
| `setCellBackground(int raw, int leafCol, Color)` | 单元格自定义底色（null = 清除该格）；优先级 **格色 > 行色 > 行状态 > 斑马纹**——显式调用压过语义状态；选色须自保文字对比度 |
| `clearCellBackground(int, int)` / `clearAllCellBackgrounds()` | 清格色（单格 / 全部） |
| `getCellBackground(int, int)` | 格色读回（未设置 null） |
| `setRowBackground(int raw, Color)` | 行自定义底色（null = 清除）；整行生效，优先级同上 |
| `clearRowBackground(int)` / `getRowBackground(int)` | 清行色 / 读回 |
| `addCellEditListener(CellEditListener)` | 单元格编辑事件（`cellEdited(rawRow, leafCol, old, new)`）——编辑提交与批量提交脏行两路都回调；null 抛 IAE；有 remove 对偶 |
| `addColumnValueListener(int leafCol, BiConsumer<old,new>)` | **列值事件**——该列任何编辑提交时回调 (旧值, 新值)；列越界 / null 抛 IAE；有 remove 对偶 |

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import java.awt.Color;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("状态", 100), new AstTableColumn("数值", 100)});
table.setRows(java.util.Arrays.asList(
        new Object[]{"RUN", 1}, new Object[]{"IDLE", 2}));

int idleRow = table.findRow(0, "IDLE");            // 1（原始行号，排序后仍稳定）
table.setRowBackground(idleRow, new Color(0xFD, 0xE7, 0xD9));   // 整行警示底
table.setCellBackground(0, 1, new Color(0xDD, 0xEE, 0xFF));     // 单格高亮

// 「数值列一变就触发」：
table.addColumnValueListener(1, (oldVal, newVal) ->
        System.out.println("数值列变更: " + oldVal + " -> " + newVal));
```

### 合计行

| 方法 | 说明 |
|---|---|
| `setSummary(int, Aggregator)` | 注册列聚合器（null 默认 SUM；表尾合计行随之可见） |
| `clearSummary()` | 清全部合计并隐藏表尾 |

### 行展开与自定义渲染

| 方法 | 说明 |
|---|---|
| `setRowExpandText(Function<Integer, String>)` | 展开详情文本（按 raw 行；null 抛 IAE） |
| `setRowExpandRenderer(Function<Integer, ? extends JComponent>)` | 展开详情组件（优先于文本；null 抛 IAE） |
| `setColumnRenderer(String, TableCellRenderer)` | 按列标题注入自定义 renderer（未命中抛 IAE；null 恢复默认；生效于滚动主区） |

### 交互

| 方法 | 说明 |
|---|---|
| `addRowClickListener(Consumer<Integer>)` / `removeRowClickListener(Consumer<Integer>)` | 注册 / 注销行点击监听（监听器由组件强引用持有，匿名 lambda 可直接传入；注册序触发；数据视图行号；展开详情行/表头不触发——口径与旧口一致；add(null) 抛 IAE、remove(null) 无操作） |
| `setRowClickListener(Consumer<Integer>)` | **已弃用**（单槽遗留口；null 抛 IAE 原样保留）——改用 addRowClickListener / removeRowClickListener；R7 门面聚合：改写门面 legacy 槽，已注册多播不被顶掉 |
| `addRowDoubleClickListener(Consumer<Integer>)` / `removeRowDoubleClickListener(Consumer<Integer>)` | 注册 / 注销行双击监听（监听器由组件强引用持有，匿名 lambda 可直接传入；注册序触发；双击数据行触发一次，数据视图行号；单击不触发；同上 null 语义）。**remove 清空本槽（legacy 空 + 无活多播）即卸载内核桥**，恢复未注册的落穿语义——双击手势第二击重新落穿到行点击（未注册双击时行点击收 2 次）；再 add/set 重装。旧 `setRowDoubleClickListener(null)` 不卸桥（历史行为：null 即内核空操作回调、第二击不落穿，逐字保留） |
| `setContextMenu(AstContextMenu)` | 表体右键菜单（命中行同步选中；null 撤销挂载） |

### 空状态

| 方法 | 说明 |
|---|---|
| `setEmptyComponent(JComponent)` | 空态组件（视口中央；null 移除；传表格内核自身抛 IAE） |
| `getEmptyComponent()` | 当前空态组件（可能 null） |

### 继承（容器基类）

| 方法 | 说明 |
|---|---|
| `setRadius(int)` / `getRadius()` | 容器圆角（AstContainerComponent） |

## 列定义（AstTableColumn）

公开字段：`title` / `width`（最小 24）/ `align` / `sortable` / `fixed` /
`filterable` / `children`。多级表头：父列以 `children` 挂子列，宽度 = 子列宽之和，
组行点击不排序。

| 方法 | 说明 |
|---|---|
| `AstTableColumn(String, int)` | 叶子列（左对齐，不可排序/冻结/筛选） |
| `AstTableColumn(String, int, Align)` | 指定对齐 |
| `AstTableColumn(String, int, boolean)` | 指定可筛选 |
| `AstTableColumn(String, int, Align, boolean, Fixed, List)` | 对齐 + 可排序 + 冻结 + 子列 |
| `AstTableColumn(String, int, Align, boolean, Fixed, boolean, List)` | 完整构造器 |
| `AstTableColumn(String, List)` | 多级表头父列（宽度 = 子列宽之和） |
| `editor(EditorType)` | 编辑器类型（链式；COMBO 必须走双参重载） |
| `editor(EditorType, String[])` | 编辑器类型 + COMBO 选项（防御性拷贝） |
| `getEditorType()` / `getComboOptions()` | 读编辑器类型 / COMBO 选项（拷贝返回） |
| `isLeaf()` / `getLeafColumns()` / `getDepth()` / `getLeafCount()` | 叶子判定 / 拍平叶子 / 层级深度 / 叶子数 |

常量与嵌套类型：`AstTable.Align {LEFT, CENTER, RIGHT}`、`AstTable.Column`（旧版薄子类）、
`AstTableColumn.Fixed {NONE, LEFT, RIGHT}`、`AstTableColumn.EditorType {TEXT, NUMBER,
CHECKBOX, COMBO, DATE}`、`AstTableModel.SelectionMode {SINGLE, MULTIPLE}`（门面另有
`SELECTION_SINGLE` / `SELECTION_MULTIPLE` 别名）、`AstTableModel.SortDir {ASC, DESC, NONE}`、
`AstTableModel.Status {DEFAULT, SUCCESS, WARNING, DANGER, INFO}`。

## V1 边界

- **矩形粘贴不识别表头行**：含表头的剪贴板会把表头文字写入格中，业务侧自行裁除；
- **无中间插行**：增行仅尾部 `addRow`/`addRows`（与 `removeRows` 对称的 `insertRow` 键平移不在 A4 范围）；
- **冻结带打印按普通列**：打印封装（PrintUtil）不保留冻结语义；
- 合并为纯渲染：点击/编辑命中仍按几何列；锚点在第一列且开启展开时合并底色覆盖 chevron；
  hover 不延伸进合并区；自定义 renderer 列不支持合并视觉；
- 表头筛选：无值域勾选列表、无跨列联合筛选面板、无漏斗 hover tooltip、键盘直达漏斗不做
  （`setFilter` API 为无障碍路径）；
- 展开详情行不可选、不可编辑；门面无程序化展开 API；
- 直改 `AstTableModel`（addRow/sort/filter/toggleExpanded 等）不刷新内核视图——一律走门面 API。

自检：`java -ea -cp out org.swelement.ui.AstTable`


## 高级交互（2026-10-23）

- **行双击**：`addRowDoubleClickListener(Consumer<Integer>)`（监听器由组件强引用持有，匿名 lambda 可直接传入）——双击数据行触发一次（数据视图行号；单击不触发，与行点击语义分流）；旧单槽 `setRowDoubleClickListener` 已弃用（null 清除语义保留）。
- **行级右键菜单**：`setRowContextMenuProvider(Function<Integer, AstContextMenu>)`——右键数据行弹出菜单（数据视图行号）；行级优先于组件级 `setContextMenu`（同击 200ms 窗内让位）；null 清除后右键透传。

## 实时刷新行闪示（W2-5 · 2026-10-26）

监控看板场景：`setRowFlashOnUpdate(true)` 后，`setRows` 对**同长度**差异行做 token 化渐隐闪示
（时长 `Theme.getRowFlashMs()` 默认 2000ms；行底向 primaryFillTint 回落，文字墨色随实效底
派生、AA 自动保持）——刷新后用户一眼看到"刚才什么变了"。行数变化（增删行）不闪（V1 边界）；
开关默认关。配合 `AstCrudPage.setRefreshInterval(seconds)` 定时刷新构成实时看板契约。

```java
import org.swelement.ui.AstTable;
import java.util.ArrayList;
import java.util.List;

AstTable monitor = new AstTable(new org.swelement.ui.AstTableColumn[]{new org.swelement.ui.AstTableColumn("设备", 160)});
monitor.setRowFlashOnUpdate(true);
monitor.setRows(new java.util.ArrayList<Object[]>());   // 换成你的实时行数据——变化行自动闪示
```

## 门面展开与定位插行（W14-T3）

此前「程序化展开仅模型层 API」——W14-T3 起门面补齐：`setRowExpanded(int rawRow, boolean on)` / `expandAll()` / `collapseAll()` **委托模型 treeExpanded 系统**（语义与上文「树形层级」同口径：越界 IAE 附值、展开/收起变更清空选择、与 C7 详情行展开两套状态各归各；平表 expand/collapse no-op）。`insertRow(int rawRow, Object... values)` 平表定位插行：**先校验后收口**（null values / 长度不匹配 IAE、负位/越上界 IOOBE，全部先于收口——原子性）+ **raw 键控状态平移**（编辑覆盖层/脏行/撤销重做栈/格行底色墨全平移——undo 仍命中原实效值、新行不被误写；编辑中插入先收口编辑会话）；排序/筛选激活下落**视图位**（与 addRow 同管道自动成立）；**树模式 IAE 拒绝**（平表专用，同 moveRow V1 边界）。

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTable flat = new AstTable(new AstTableColumn[]{
        new AstTableColumn("物料", 160), new AstTableColumn("数量", 90, AstTable.Align.RIGHT)});
flat.addRow("工单-A", 10);
flat.addRow("工单-C", 30);
flat.insertRow(1, "工单-B", 20);   // 定位插行：新行落位 1、原行顺移（raw 键控状态全平移）
```

```java
import java.util.Arrays;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

AstTableColumn[] cols = {
        new AstTableColumn("物料", 160), new AstTableColumn("数量", 90, AstTable.Align.RIGHT)};
AstTableModel model = new AstTableModel(Arrays.asList(cols));
int root = model.addRow(-1, new Object[]{"成品-整机", 1});
model.addRow(root, new Object[]{"部件-主板", 2});
AstTable table = new AstTable(model);   // 默认全收起（视图 = 根集）
table.setRowExpanded(root, true);       // 门面三委托（W14-T3）：同 model.setRowExpanded
table.expandAll();
table.collapseAll();
```

## 筛选弹层（2026-11-28 修复）

表头漏斗打开的筛选面板关闭（确定 / 清除 / ENTER / 重开）后**不再残留弹层阴影**
（此前关闭瞬间的锚点拆除会取消弹层的摘壳回调，留下一块半透明黑框在原地；现锚点随淡出
完成后摘除）。筛选值、列过滤语义不变。
