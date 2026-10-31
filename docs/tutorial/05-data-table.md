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

---

## 下一章

→ [第 6 章：图表系统](06-chart-system.md)
