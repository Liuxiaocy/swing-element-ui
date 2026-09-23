# 表格导出设计（P1-C①）：CSV 文件 + 剪贴板 TSV

日期：2026-09-23
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P1-C①（需求基线 spec §2.3：表格导出为零支持缺口）
范围声明：P1-C 按路线图顺序逐项独立交付，本设计仅覆盖 ①（②合并渲染 / ③筛选 UI / ④右键菜单另立项）。

## 1. 目标

批次表（MES 最高频界面）一键导出：CSV 文件（Excel 可开）+ 剪贴板 TSV（Excel 可粘）。零依赖纯 JDK。

## 2. API

### 2.1 新类 `org.swelement.framework.util.TableExportUtil`（与 ChartExportUtil 同包同风格）

```java
TableExportUtil.exportCsv(File out, List<String> headers, List<List<String>> cells); // throws IOException
TableExportUtil.toTsv(List<String> headers, List<List<String>> cells);               // → String
```

- **CSV**：RFC 4180——含逗号/引号/换行的字段加引号、内部引号翻倍；行尾 `\r\n`；
  **UTF-8 带 BOM**（EF BB BF，中文 Excel 直开不乱码——硅片厂Excel 环境的硬口径）。
- **TSV**：`\t` 分列、`\r\n` 分行；单元格内的 tab/换行替换为单个空格（剪贴板 TSV 无引号机制，替换是唯一无损上限内的选择）；不写 BOM。
- 校验：`out/headers` 为 null 抛 IAE；`cells` 任一行长度 ≠ headers.size() 抛 IAE（含行号的消息）。
- 空 cells：仅写表头行（合法）。
- `csvField(String)` 包私有暴露给 selfCheck（引号规则单测）。

### 2.2 `AstTable` 实例方法（薄接线，数据口径）

```java
File f  = table.exportCsv(new File("lots.csv")); // throws IOException
String s = table.toTsv();
table.copyTsvToClipboard();                      // 系统剪贴板；EDT 调用
```

- **数据口径 = 当前视图**：按 `getRowCount()`（排序+过滤后可见行）× `getValueAt(viewRow, leafCol)` 导出；
  多级组列表头导出叶子列标题；行展开详情、合计行、行状态不参与（数据导出，非快照打印）。
- 值字符串化：`String.valueOf`，null → 空串。
- `copyTsvToClipboard` 用 `Toolkit.getDefaultToolkit().getSystemClipboard()` + `StringSelection`。

## 3. 自检方案（`java -ea`）

- TableExportUtil：临时文件往返（写→按字节读回：断言 BOM 头、含逗号/引号/换行单元格的引号转义、\r\n 行尾、\r\n；
  TSV 精确串断言（含 tab/换行被替换为空格）；空 cells 仅表头；null/列数不匹配 IAE（消息含行号）。
- AstTable：现有自检样例表（含排序/过滤场景）——exportCsv 往返断言首行=叶子列标题、行数=可见行数、
  排序后顺序正确；toTsv 精确串；clearFilter 后导出行数恢复。

## 4. 明确不做（YAGNI）

Excel 二进制（.xlsx）/SpreadsheetML、列选择导出、选择行导出模式、CSV 注入防御（`=Cmd` 前缀转义——出现真实客户要求再议）、AstTable 文档页（表观欠账，非本轮引入）。

## 5. 构建集成

新类 1 个 → build.bat 自检块 + run-checks.bat 检查项各加一行，标签 /124→/125（沿用字节安全 python 重编号）。AstTable 已在两脚本清单内，无新增。
