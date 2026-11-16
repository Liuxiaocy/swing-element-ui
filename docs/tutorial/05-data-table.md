# 第 5 章：表格与数据

> ⏱ 25 分钟 · 先修：第 3 章

## 这章你将学到

- AstTable 全家桶（导出 / 树形 / 行闪示 / 分页）
- Tree 懒装载
- CrudPage 一站式 CRUD

---

## 5.1 AstTable

```java
AstTableColumn col1 = new AstTableColumn("设备编号", 160);
AstTableColumn col2 = new AstTableColumn("状态", 100);
AstTable table = new AstTable(col1, col2);
table.setRows(rows);
```

### 五路导出

```java
table.exportCsv(file, false);     // 当前页
table.exportCsv(file, true);      // 全量跨页
table.exportExcel(file, true);    // SpreadsheetML（.xls 双击直开）
table.exportHtml(file, true);     // 自包含 HTML5
table.printTable();               // 系统打印
```

### 实时刷新 + 行闪示

```java
table.setRowFlashOnUpdate(true);   // 变化行蓝色渐隐闪示（~2s）
```

配合 `CrudPage.setRefreshInterval(5)` 定时刷新 = 活数据看板。

## 5.2 Tree 懒装载

```java
AstTree.TreeNode ws = new AstTree.TreeNode("车间A");
ws.setLazyChildren(true);          // 标记"有子未载"
tree.setChildLoader((node, callback) -> {
    // 首次展开时回调（可异步）
    callback.accept(queryChildLines(node));
});
```

## 5.3 CrudPage 一站式

```java
AstCrudPage page = new AstCrudPage()
    .setColumns(col1, col2, col3);
page.setDataLoader((p, size, filter) -> dao.page(p, size, filter));
page.onCreate(() -> showCreateDialog());
page.setRowEditor((table, row) -> showEditDialog(row));
```

## 功能 API 速查（2026-11 三批增补）

批一~批三为 AstTable 补齐了查询 / 着色 / 事件 / 定位四类功能方法：

| 能力 | API | 说明 |
|---|---|---|
| 值查行 | `findRow(col, value)` / `findRows(col, value)` | 实效值 equals 匹配（含编辑覆盖层），返回**原始行号**（跨排序/过滤稳定）；无匹配 -1 / 空数组 |
| 格/行底色 | `setCellBackground(row, col, Color)` / `setRowBackground(row, Color)` | 优先级 **格色 > 行色 > 行状态 > 斑马纹**（显式调用压过语义状态）；null 清除；配套 get/clear |
| 格/行墨色 | `setCellForeground(row, col, Color)` / `setRowForeground(row, Color)` | 优先级 格墨 > 行墨 > 主题墨；消费方选墨须自保对比度 |
| 编辑事件 | `addCellEditListener(l)` | 任意格编辑提交回调 `(rawRow, col, old, new)`（含批量提交脏行路径） |
| 列值事件 | `addColumnValueListener(col, (o,n) -> …)` | 「某列值一变就触发」的便捷口 |
| 滚动定位 | `scrollToRow(rawRow)` | 分页自动翻页 + 滚动 + 行闪示；被筛选隐藏时 no-op |
| 动态列宽 | `setColumnWidth(title, px)` | Swing 列模型即时生效（<40 钳最小宽） |

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import java.awt.Color;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("状态", 100), new AstTableColumn("数值", 100)});
table.setRows(java.util.Arrays.asList(
        new Object[]{"RUN", 1}, new Object[]{"IDLE", 2}));

int idleRow = table.findRow(0, "IDLE");                    // 1（原始行号，排序后仍稳定）
table.setRowBackground(idleRow, new Color(0xFD, 0xE7, 0xD9));
table.addColumnValueListener(1, (oldVal, newVal) ->        // 数值列一变就触发（A5 弱引用多播——lambda 请保持外部引用）
        System.out.println(oldVal + " -> " + newVal));
table.scrollToRow(0);                                       // 定位回首行（含翻页）
```

---


---

## 下一章

### 深入阅读

表格四层架构、编辑覆盖层、视图序与分页切片基准、竞态案例 →
[表格内核](../deep-dive/table-internals.md)

---

→ [第 6 章：图表系统](06-chart-system.md)
