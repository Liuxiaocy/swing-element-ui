# P1-C① 表格导出实施计划（CSV + 剪贴板 TSV）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 批次表一键导出——`TableExportUtil`（RFC 4180 CSV，UTF-8 BOM）+ `AstTable.exportCsv/copyTsvToClipboard`（当前排序+过滤视图口径）。

**Architecture:** 新静态工具类（与 ChartExportUtil 同包同风格）承载格式逻辑并独立自检；AstTable 三行薄接线提取视图数据后委托。零依赖纯 JDK（File IO + java.awt.datatransfer）。

**Tech Stack:** Java 8 Swing / java.awt.datatransfer；无新依赖。

**Spec:** `docs/superpowers/specs/2026-09-23-table-export-design.md`（§1-5；本计划的裁权来源）

## Global Constraints

- 零第三方依赖，JDK 8；CSV 规则 RFC 4180（引号转义、\r\n、UTF-8 BOM）；TSV 的 tab/换行替换为空格、\r\n 分行。
- 校验消息对齐库内惯例并附违规值（终审遗留教训：IAE 消息带 ": 值" 后缀）。
- 新文件仅 1 个：`src/org/swelement/framework/util/TableExportUtil.java`；AstTable 为修改。
- build.bat / run-checks.bat 各插 TableExportUtil 自检项，标签 /124→/125（字节安全 python 命令逐任务给出；两 bat 为 UTF-8）。
- 自检等待全有界；临时文件用 `File.createTempFile("texp", ".csv")` 并 `deleteOnExit()`。
- 行号锚为 2026-09-23 快照（main@194c9fd），执行以内容锚为准。
- 每任务一提交；快速循环：`"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out <改动文件...>` + 对应 main；门禁 `cmd //c build.bat`；T3 收尾 `cmd //c run-checks.bat`。

## File Structure

- Create: `src/org/swelement/framework/util/TableExportUtil.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 + 重编号 /124→/125）
- Modify: `src/org/swelement/ui/AstTable.java`（T2 三方法 + selfCheck）
- Modify: `CHANGELOG.md`（T3）

---

### Task 1: TableExportUtil + 脚本自检项（124→125）

**Files:**
- Create: `src/org/swelement/framework/util/TableExportUtil.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T2 消费的精确契约）:
  - `public static File exportCsv(File out, List<String> headers, List<List<String>> cells) throws IOException`
  - `public static String toTsv(List<String> headers, List<List<String>> cells)`
  - `static String csvField(String s)`（包私有，selfCheck 用）

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.framework.util.TableExportUtil` → `ClassNotFoundException`。

- [ ] **Step 2: 写类与自检（GREEN）**

`src/org/swelement/framework/util/TableExportUtil.java` 完整内容：

```java
package org.swelement.framework.util;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.List;

/**
 * 表格导出工具：CSV 文件（RFC 4180，UTF-8 带 BOM——中文 Excel 直开不乱码）与剪贴板 TSV。
 * <p>
 * 与 {@link ChartExportUtil} 同包同风格：全静态、final 类、私有构造。数据口径由调用方决定
 * （{@code AstTable.exportCsv/copyTsvToClipboard} 传当前排序+过滤视图）。
 * </p>
 * <p>
 * CSV：含逗号/引号/换行/回车的字段加引号、内部引号翻倍；行尾 {@code \r\n}。
 * TSV：{@code \t} 分列、{@code \r\n} 分行；单元格内 tab/换行/回车替换为单个空格
 * （剪贴板 TSV 无引号机制，替换保行列结构不破）。
 * </p>
 */
public final class TableExportUtil {
    private static final String UTF8_BOM = "\uFEFF";

    private TableExportUtil() {
    }

    /**
     * 写 CSV 文件（UTF-8 带 BOM，RFC 4180 引号转义，\r\n 行尾）。
     *
     * @param out     目标文件（非 null）
     * @param headers 表头（非 null）
     * @param cells   数据行（非 null；每行长度必须等于 headers.size()）
     * @return 目标文件（便于链式断言）
     * @throws IOException              写入失败
     * @throws IllegalArgumentException out/headers 为 null，或任一行列数不匹配
     */
    public static File exportCsv(File out, List<String> headers, List<List<String>> cells) throws IOException {
        validate(out, headers, cells);
        try (Writer w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(out), "UTF-8"))) {
            w.write(UTF8_BOM);
            w.write(row(headers, true));
            for (List<String> cellsRow : cells) {
                w.write("\r\n");
                w.write(row(cellsRow, false));
            }
        }
        return out;
    }

    /**
     * 生成剪贴板 TSV 文本（\t 分列、\r\n 分行；单元格内 tab/CR/LF 替换为单个空格）。
     *
     * @param headers 表头（非 null）
     * @param cells   数据行（非 null；每行长度必须等于 headers.size()）
     * @return TSV 文本
     * @throws IllegalArgumentException headers 为 null，或任一行列数不匹配
     */
    public static String toTsv(List<String> headers, List<List<String>> cells) {
        validate(null, headers, cells);
        StringBuilder sb = new StringBuilder();
        sb.append(tsvRow(headers));
        for (List<String> cellsRow : cells) {
            sb.append("\r\n").append(tsvRow(cellsRow));
        }
        return sb.toString();
    }

    /** CSV 字段转义：含逗号/引号/换行/回车则整体加引号，内部引号翻倍（RFC 4180）。 */
    static String csvField(String s) {
        boolean needQuote = s.indexOf(',') >= 0 || s.indexOf('"') >= 0
                || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        if (!needQuote) return s;
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    private static String row(List<String> fields, boolean csv) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(csv ? ',' : '\t');
            String v = fields.get(i) == null ? "" : fields.get(i);
            sb.append(csv ? csvField(v) : tsvField(v));
        }
        return sb.toString();
    }

    private static String tsvField(String s) {
        return s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
    }

    private static String tsvRow(List<String> fields) {
        return row(fields, false);
    }

    private static void validate(File out, List<String> headers, List<List<String>> cells) {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        if (headers == null) throw new IllegalArgumentException("headers must not be null");
        if (cells == null) throw new IllegalArgumentException("cells must not be null");
        for (int i = 0; i < cells.size(); i++) {
            List<String> r = cells.get(i);
            if (r == null || r.size() != headers.size())
                throw new IllegalArgumentException("cells[" + i + "] size " + (r == null ? -1 : r.size())
                        + " != headers.size() " + headers.size());
        }
    }

    /** 自检：CSV 往返（BOM/转义/\r\n）、TSV 精确串、空 cells、null 与列数校验。 */
    static void selfCheck() throws IOException {
        java.util.Arrays.asList("x").size(); // 占位防误删 import（无行为）
        File tmp = File.createTempFile("texp", ".csv");
        tmp.deleteOnExit();
        java.util.List<String> headers = java.util.Arrays.asList("批次", "备注");
        java.util.List<java.util.List<String>> cells = java.util.Arrays.asList(
                java.util.Arrays.asList("L001", "含,逗号"),
                java.util.Arrays.asList("L002", "含\"引号\""),
                java.util.Arrays.asList("L003", "含\n换行"));
        exportCsv(tmp, headers, cells);
        byte[] bytes = java.nio.file.Files.readAllBytes(tmp.toPath());
        assert bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF : "CSV must start with UTF-8 BOM";
        String text = new String(bytes, 3, bytes.length - 3, "UTF-8");
        String[] lines = text.split("\r\n", -1);
        assert lines.length == 4 && lines[0].equals("批次,备注") : "header line, got " + lines[0];
        assert lines[1].equals("L001,\"含,逗号\"") : "comma quoting, got " + lines[1];
        assert lines[2].equals("L002,\"含\"\"引号\"\"\"") : "quote doubling, got " + lines[2];
        assert lines[3].equals("L003,\"含\n换行\"") : "newline quoting, got " + lines[3];

        String tsv = toTsv(headers, java.util.Arrays.asList(
                java.util.Arrays.asList("L001", "a\tb\nc\rd")));
        assert tsv.equals("批次\t备注\r\nL001\ta b c d") : "tsv replaces tab/CR/LF, got " + tsv;

        File tmp2 = File.createTempFile("texp2", ".csv");
        tmp2.deleteOnExit();
        exportCsv(tmp2, headers, java.util.Collections.<List<String>>emptyList());
        String only = new String(java.nio.file.Files.readAllBytes(tmp2.toPath()), "UTF-8");
        assert only.equals("\uFEFF批次,备注\r\n") : "empty cells = header only, got " + only;

        boolean threw = false;
        try {
            exportCsv(null, headers, cells);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null file rejected";
        threw = false;
        try {
            toTsv(headers, java.util.Arrays.asList(java.util.Arrays.asList("只有一列")));
        } catch (IllegalArgumentException e) {
            assert e.getMessage().contains("cells[0]") : "mismatch message names row index";
            threw = true;
        }
        assert threw : "column mismatch rejected";
        assert csvField("plain").equals("plain") : "plain unquoted";
        assert csvField("a,b").equals("\"a,b\"") : "comma quoted";
        System.out.println("TableExportUtil self-check OK");
    }

    /** main：跑自检。 */
    public static void main(String[] args) throws IOException { selfCheck(); }
}
```

⚠️ 首行 `java.util.Arrays.asList("x").size(); // 占位` 是防止 import 误清理的丑写法——**删掉该行**，
改为在 `import java.util.List;` 之外按需补 `java.util.*` 的按需导入（类内其余处已用全限定名，无 import 负担）。

- [ ] **Step 3: 运行快速循环（GREEN）**

Run: `"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out src/org/swelement/framework/util/TableExportUtil.java && "/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.framework.util.TableExportUtil`
Expected: `TableExportUtil self-check OK`

- [ ] **Step 4: 脚本挂项 + 重编号 /124→/125**

build.bat：AsyncTasks 块后插同构三行块（FQCN `org.swelement.framework.util.TableExportUtil`）。
run-checks.bat：AsyncTasks 检查后插 `echo [NN/125] Checking TableExportUtil...` + `"%JRUN%" ... || set /a FAILED+=1`，随后：

```bash
python -c "
import re
p = 'run-checks.bat'
data = open(p, 'rb').read()
c = [0]
def sub(m):
    c[0] += 1
    return b'[%d/125]' % c[0]
data = re.sub(rb'\[[0-9]+/124\]', sub, data)
open(p, 'wb').write(data)
print('renumbered:', c[0])
"
```

Expected: `renumbered: 125`；`grep -ac "/124]" run-checks.bat` → 0。

- [ ] **Step 5: 门禁 + 提交**

`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 125 CHECKS PASSED`

```bash
git add src/org/swelement/framework/util/TableExportUtil.java build.bat run-checks.bat
git commit -m "feat(table): TableExportUtil——RFC 4180 CSV（UTF-8 BOM）与剪贴板 TSV（P1-C①）"
```

---

### Task 2: AstTable 接线（exportCsv / toTsv / copyTsvToClipboard）+ selfCheck

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`

**Interfaces:**
- Consumes: T1 的 `TableExportUtil.exportCsv/toTsv`（精确签名见上）。
- Produces:
  - `public File exportCsv(File out) throws IOException`
  - `public String toTsv()`
  - `public void copyTsvToClipboard()`

- [ ] **Step 1: RED**——`javac` AstTable 前先写一个临时断言？此处 RED = 调用不存在的方法编译失败：在 selfCheck 里先加 T2 Step 3 的调用（javac 报找不到符号）再实现。按 brief 顺序：先加 selfCheck 调用段 → 快速编译 → 确认"找不到符号 exportCsv"（RED）→ 实现 → GREEN。

- [ ] **Step 2: 实现三方法（放在 `getTotalWidth` 等 public API 区之后）**

```java
    // ==================== 导出（P1-C①） ====================

    /**
     * 导出当前视图为 CSV 文件（RFC 4180、UTF-8 带 BOM）：排序+过滤后的可见行 × 叶子列，
     * 首行为叶子列标题；行展开详情/合计行/行状态不参与。
     *
     * @param out 目标文件（非 null）
     * @return 目标文件
     * @throws IOException 写入失败
     */
    public File exportCsv(File out) throws IOException {
        return org.swelement.framework.util.TableExportUtil.exportCsv(out, leafTitles(), exportCells());
    }

    /** 生成当前视图的 TSV 文本（剪贴板口径，见 {@link #copyTsvToClipboard()}）。 */
    public String toTsv() {
        return org.swelement.framework.util.TableExportUtil.toTsv(leafTitles(), exportCells());
    }

    /** 把当前视图以 TSV 复制到系统剪贴板（EDT 调用；Excel 可直接粘贴）。 */
    public void copyTsvToClipboard() {
        java.awt.datatransfer.StringSelection sel =
                new java.awt.datatransfer.StringSelection(toTsv());
        java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
    }

    private java.util.List<String> leafTitles() {
        java.util.List<String> titles = new java.util.ArrayList<String>();
        for (AstTableColumn c : model.getLeafColumns()) titles.add(c.title);
        return titles;
    }

    private java.util.List<java.util.List<String>> exportCells() {
        int cols = getColumnCount();
        int rows = getRowCount();
        java.util.List<java.util.List<String>> cells =
                new java.util.ArrayList<java.util.List<String>>(rows);
        for (int r = 0; r < rows; r++) {
            java.util.List<String> row = new java.util.ArrayList<String>(cols);
            for (int c = 0; c < cols; c++) {
                Object v = getValueAt(r, c);
                row.add(v == null ? "" : String.valueOf(v));
            }
            cells.add(row);
        }
        return cells;
    }
```

- [ ] **Step 3: selfCheck 扩展（AstTable 现有 selfCheck 末尾、成功打印之前）**

用该文件自检里现成的样例表构建方式（读现场；含既有 setSort/setFilter 用法则复用其变量）：

```java
        // 导出（P1-C①）：视图口径 + 往返
        AstTable ex = new AstTable(new AstTableColumn[]{
                new AstTableColumn("批次", 80), new AstTableColumn("备注", 120)});
        ex.addRow("L002", "x");
        ex.addRow("L001", "y");
        ex.setSort(0, AstTableModel.SortDir.ASC); // 视图顺序：L001, L002
        File exCsv = File.createTempFile("atexp", ".csv");
        exCsv.deleteOnExit();
        ex.exportCsv(exCsv);
        String csvText = new String(java.nio.file.Files.readAllBytes(exCsv.toPath()), "UTF-8");
        String[] exLines = csvText.split("\r\n", -1);
        assert exLines[0].equals("批次,备注") : "csv header, got " + exLines[0];
        assert exLines.length == 3 && exLines[1].startsWith("L001,") && exLines[2].startsWith("L002,")
                : "sorted view rows exported, got " + exLines[1] + " | " + exLines[2];
        assert ex.toTsv().equals("批次\t备注\r\nL001\ty\r\nL002\tx") : "tsv view, got " + ex.toTsv();
        ex.setFilter(0, "L001");
        assert ex.toTsv().split("\r\n").length == 2 : "filter respected in export";
        ex.clearFilter();
        assert ex.getRowCount() == 2 : "filter cleared";
```

⚠️ 变量名/式样（`AstTableColumn` 数组构造、`SortDir` 全限定、既有导入）按该文件 selfCheck 现场对齐；
若自检内不能直接 `new AstTableColumn`（可见性）则用现场既有构造式样。`SortDir` 枚举名以 `AstTableModel` 现场为准。

- [ ] **Step 4: 快速循环（javac 同时编 TableExportUtil + AstTable，跑 `org.swelement.ui.AstTable`）→ GREEN；`cmd //c build.bat` → 0；`cmd //c run-checks.bat` → `ALL 125 CHECKS PASSED`**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstTable.java
git commit -m "feat(table): AstTable exportCsv/toTsv/copyTsvToClipboard——当前视图口径（P1-C①）"
```

---

### Task 3: CHANGELOG + 全量门禁

**Files:**
- Modify: `CHANGELOG.md`

- [ ] **Step 1: CHANGELOG 条目**（先读文件确认 [未发布] 结构，追加）：

```markdown
- 表格导出（P1-C①）：AstTable 新增 exportCsv（RFC 4180 CSV，UTF-8 带 BOM，中文 Excel 直开）与 copyTsvToClipboard/toTsv（剪贴板，Excel 可直接粘贴）——导出当前排序+过滤视图，首行为叶子列标题；新静态工具 framework.util.TableExportUtil。自检 124→125 项。
```

- [ ] **Step 2: 全量门禁**：`cmd //c run-checks.bat` → `FAILED=0`。

- [ ] **Step 3: 提交**

```bash
git add CHANGELOG.md
git commit -m "docs(changelog): 表格导出条目（P1-C①）"
```

## 验收标准（整计划）

1. `TableExportUtil`：RFC 4180 转义逐字正确（逗号/引号/换行）、UTF-8 BOM、\r\n、TSV 替换语义、空 cells 仅表头、null/列数 IAE（消息含行号）。
2. `AstTable`：导出 = 当前排序+过滤视图（排序顺序、过滤行数、clearFilter 恢复均有断言）；剪贴板路径无异常。
3. 脚本 124→125 推进一致；`build.bat`/`run-checks.bat` 全绿。
4. 每任务一提交，触及文件限定（T1：类+两脚本；T2：AstTable；T3：CHANGELOG）。

## 实施裁定注记（终审 2026-09-23）

凡遍历 AstTable 视图行，禁止以 `getRowCount()`（含展开详情行）为上界逐格调 `getValueAt`（其行映射按"展开行不占号"且为 O(桥行) 线性扫描）：展开行存在时越界抛 IOOBE，大数据量时 O(行²) 病态。正确式样：单遍桥行循环 + `bridgeRowVisible(br)` + 展开行跳过 + 内核取值口（见 exportCells 终版）。P1-C②③④ 实施前必读。
