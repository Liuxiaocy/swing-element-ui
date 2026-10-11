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
     * <p>行尾规则：空 cells 时末尾含一个行尾 CRLF；有数据行时末行不带行尾 CRLF（均 RFC 4180 允许）。</p>
     *
     * @param out     目标文件（非 null）
     * @param headers 表头（非 null）
     * @param cells   数据行（非 null；每行长度必须等于 headers.size()）
     * @return 目标文件（便于链式断言）
     * @throws IOException              写入失败
     * @throws IllegalArgumentException out/headers 为 null，或任一行列数不匹配
     */
    public static File exportCsv(File out, List<String> headers, List<List<String>> cells) throws IOException {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        validate(headers, cells);
        try (Writer w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(out), "UTF-8"))) {
            w.write(UTF8_BOM);
            w.write(row(headers, true));
            for (List<String> cellsRow : cells) {
                w.write("\r\n");
                w.write(row(cellsRow, true));
            }
            if (cells.isEmpty()) w.write("\r\n");   // 空 cells：仅写表头行（含行尾）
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
        validate(headers, cells);
        StringBuilder sb = new StringBuilder();
        sb.append(tsvRow(headers));
        for (List<String> cellsRow : cells) {
            sb.append("\r\n").append(tsvRow(cellsRow));
        }
        return sb.toString();
    }

    /**
     * 流式落盘 TSV（批二十二性能清偿）：行级 BufferedWriter 写出，免 toTsv 的整段
     * StringBuilder + toString + getBytes 两份全量拷贝（与 exportCsv 流式口径对齐；
     * cells 列表本身仍是调用方构建的快照——模型迭代取数属更大重构，不在本批）。
     *
     * @param out 目标文件（UTF-8 无 BOM、CRLF 行界——toTsv 同文本口径）
     * @param headers 表头
     * @param cells 数据行
     * @throws IOException 写入失败
     */
    public static void writeTsv(File out, List<String> headers, List<List<String>> cells) throws IOException {
        validate(headers, cells);
        try (java.io.BufferedWriter w = java.nio.file.Files.newBufferedWriter(
                out.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
            w.write(tsvRow(headers));
            for (List<String> row : cells) {
                w.write("\r\n");
                w.write(tsvRow(row));
            }
        }
    }

    /**
     * 写 Excel 打开友好的 SpreadsheetML 2003 XML（批二十五：导出家族第三路，零第三方依赖）。
     * <p>
     * 格式：{@code .xls} 扩展名的 XML 电子表格（Office 2003 SpreadsheetML）——Excel/WPS 双击
     * 直接打开（mso-application 处理指令）；UTF-8 编码；表头行加粗灰底；数字单元格按数值
     * 写出（Excel 内可再计算），纯文本按 String 写出（XML 转义）。列宽按表头/前 100 行抽样
     * 估算（字符 ×7+14 像素，钳 48..480）。行级流式（与 writeTsv 同口径）。
     * <p>
     * 与 CSV 差别：无 BOM/编码/字段转义三重歧义、类型保留（数字/文本）、带表头样式与列宽。
     *
     * @param out     目标文件（建议 .xls 扩展名）
     * @param headers 表头
     * @param cells   数据行
     * @return 目标文件
     * @throws IOException              写入失败
     * @throws IllegalArgumentException 同 exportCsv（out/headers null、列数不匹配）
     */
    public static File writeExcelML(File out, List<String> headers, List<List<String>> cells) throws IOException {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        validate(headers, cells);
        try (Writer w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(out), "UTF-8"))) {
            w.write("<?xml version=\"1.0\"?>\r\n");
            w.write("<?mso-application progid=\"Excel.Sheet\"?>\r\n");
            w.write("<Workbook xmlns=\"http://schemas.microsoft.com/office/spreadsheetml/2003/main\"");
            w.write(" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\r\n");
            w.write("<Styles><Style ss:ID=\"sHead\"><Font ss:Bold=\"1\"/>");
            w.write("<Interior ss:Color=\"#F2F3F5\" ss:Pattern=\"Solid\"/></Style></Styles>\r\n");
            w.write("<Worksheet ss:Name=\"Sheet1\"><Table>\r\n");
            int[] widths = estimateWidths(headers, cells);
            for (int width : widths) {
                w.write("<Column ss:AutoFitWidth=\"0\" ss:Width=\"" + width + "\"/>");
            }
            w.write("\r\n");
            w.write("<Row ss:Height=\"22\">");
            for (String h : headers) {
                w.write("<Cell ss:StyleID=\"sHead\"><Data ss:Type=\"String\">"
                        + xmlEscape(h) + "</Data></Cell>");
            }
            w.write("</Row>\r\n");
            for (List<String> row : cells) {
                w.write("<Row>");
                for (String v : row) {
                    String s = v == null ? "" : v;
                    String num = asPureNumber(s);
                    if (num != null) {
                        w.write("<Cell><Data ss:Type=\"Number\">" + num + "</Data></Cell>");
                    } else {
                        w.write("<Cell><Data ss:Type=\"String\">" + xmlEscape(s) + "</Data></Cell>");
                    }
                }
                w.write("</Row>\r\n");
            }
            w.write("</Table></Worksheet>\r\n");
            w.write("</Workbook>");
        }
        return out;
    }

    /**
     * HTML 报表导出（导出家族第五路）：自包含 HTML5——&lt;meta charset&gt; 保证中文直开、
     * 内联样式（无外链）、浏览器打印友好（Ctrl+P 即打印预览）。数字单元格右对齐
     * （asPureNumber 同口径分派）。行级流式（writeTsv 同款口径）。
     *
     * @param out     目标文件（建议 .html 扩展名）
     * @param title   页标题（escape 后入 &lt;title&gt; 与 &lt;h2&gt;；null 归一空串）
     * @param headers 表头
     * @param cells   数据行
     * @return 目标文件
     * @throws IOException 写入失败
     */
    public static File writeHtml(File out, String title, List<String> headers, List<List<String>> cells) throws IOException {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        validate(headers, cells);
        String safeTitle = xmlEscape(title == null ? "" : title);
        try (Writer w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(out), "UTF-8"))) {
            w.write("<!DOCTYPE html>\r\n");
            w.write("<html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">");
            w.write("<title>" + safeTitle + "</title>");
            w.write("<style>body{font-family:system-ui,sans-serif;margin:24px;");
            w.write("color:#303133}table{border-collapse:collapse;width:100%}");
            w.write("th,td{border:1px solid #dcdfe6;padding:6px 10px;text-align:left}");
            w.write("th{background:#f2f3f5}td.num{text-align:right}");
            w.write("h2{font-size:18px;margin:0 0 16px}");
            w.write("@media print{body{margin:8mm}}</style></head><body>\r\n");
            w.write("<h2>" + safeTitle + "</h2>\r\n<table>\r\n<thead><tr>");
            for (String h : headers) {
                w.write("<th>" + xmlEscape(h) + "</th>");
            }
            w.write("</tr></thead>\r\n<tbody>\r\n");
            for (List<String> row : cells) {
                w.write("<tr>");
                for (String v : row) {
                    String s = v == null ? "" : v;
                    String cls = asPureNumber(s) != null ? " class=\"num\"" : "";
                    w.write("<td" + cls + ">" + xmlEscape(s) + "</td>");
                }
                w.write("</tr>\r\n");
            }
            w.write("</tbody>\r\n</table>\r\n</body></html>");
        }
        return out;
    }

    /** XML 转义（&amp; &lt; &gt; &quot; &apos;——文本/属性双安全；XML 1.0 非法控制字符静默清洗）。 */
    static String xmlEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&') sb.append("&amp;");
            else if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else if (c == '"') sb.append("&quot;");
            else if (c == '\'') sb.append("&apos;");
            else if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') sb.append(c);
            // 其余控制字符丢弃（XML 1.0 非法——清洗优于整文件损坏）
        }
        return sb.toString();
    }

    /**
     * 纯数值判定与归一：整数字面/十进制小数（可带负号/千分位逗号/尾部百分号）→ Excel Number
     * 单元格可用串（百分号换算为值）；否则 null（按文本写）。
     */
    static String asPureNumber(String s) {
        if (s == null || s.isEmpty()) return null;
        String t = s.trim();
        boolean percent = t.endsWith("%");
        if (percent) t = t.substring(0, t.length() - 1).trim();
        if (t.isEmpty()) return null;
        if (t.contains(",")) {
            String noComma = t.replace(",", "");
            if (noComma.length() + countMatches(t, ',') != t.length()) return null;   // 逗号位置异常
            t = noComma;
        }
        if (!t.matches("-?\\d+(\\.\\d+)?")) return null;
        if (percent) return String.valueOf(Double.parseDouble(t) / 100.0);
        return t;
    }

    private static int countMatches(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    /** 列宽估算：max(表头, 前 100 行抽样) 字符数 → 像素宽（×7+14），钳 [48, 480]（CJK 宽字符 ×2 计）。 */
    private static int[] estimateWidths(List<String> headers, List<List<String>> cells) {
        int[] widths = new int[headers.size()];
        for (int c = 0; c < headers.size(); c++) {
            int max = displayWidth(headers.get(c) == null ? "" : headers.get(c));
            int sample = Math.min(cells.size(), 100);
            for (int r = 0; r < sample; r++) {
                String v = cells.get(r).get(c);
                if (v == null) continue;
                int len = displayWidth(v.length() > 60 ? v.substring(0, 60) : v);   // 长文本截断不计宽
                if (len > max) max = len;
            }
            widths[c] = Math.max(48, Math.min(480, max * 7 + 14));
        }
        return widths;
    }

    /** 显示宽度：CJK/全角字符计 2、其余计 1。 */
    static int displayWidth(String s) {   // 批五十八：包私有供 JUnit（xmlEscape 同口径）
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            n += s.charAt(i) > 0x2E80 ? 2 : 1;
        }
        return n;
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

    private static void validate(List<String> headers, List<List<String>> cells) {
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
    /** 批二十五自检：ExcelML 结构骨架 + 类型分派 + XML 转义（与 JUnit 同源，门禁链覆盖）。 */
    private static void selfCheckExcelML() throws IOException {
        File out = File.createTempFile("excelml-sc", ".xls");
        out.deleteOnExit();
        List<String> h = new java.util.ArrayList<String>(java.util.Arrays.asList("设备", "数量", "备注"));
        List<List<String>> c = new java.util.ArrayList<List<String>>();
        c.add(new java.util.ArrayList<String>(java.util.Arrays.asList("CNC-01", "42", "a<b>&c")));
        writeExcelML(out, h, c);
        String xml = new String(java.nio.file.Files.readAllBytes(out.toPath()), "UTF-8");
        assert xml.contains("mso-application progid=\"Excel.Sheet\"") : "mso 指令";
        assert xml.contains("sHead") && xml.contains("ss:Bold=\"1\"") : "表头样式";
        assert xml.contains("<Data ss:Type=\"Number\">42</Data>") : "数字类型保留";
        assert xml.contains("a&lt;b&gt;&amp;c") : "XML 转义";
        assert xmlEscape("x&y").equals("x&amp;y") : "xmlEscape 直测";
        assert "0.5".equals(asPureNumber("50%")) : "百分号换算";
        assert asPureNumber("CNC") == null : "非数字文本";
        writeExcelML(out, h, new java.util.ArrayList<List<String>>());   // 空数据合法（仅表头）
    }
    /** HTML 导出自检（批三十四）：骨架（DOCTYPE/charset/title/h2/thead/tbody）/ 转义 / 数字 class 分派。 */
    private static void selfCheckHtml() throws IOException {
        File f = File.createTempFile("swe-html", ".html");
        f.deleteOnExit();
        writeHtml(f, "报表<T>", java.util.Arrays.asList("h1", "h2"), java.util.Arrays.asList(
                java.util.Arrays.asList("a<b", "42"), java.util.Arrays.asList("中&文", "x")));
        String t2 = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        assert t2.startsWith("<!DOCTYPE html>") : "DOCTYPE 首行";
        assert t2.contains("<meta charset=\"UTF-8\">") : "charset meta";
        assert t2.contains("<title>报表&lt;T&gt;</title>") : "标题转义";
        assert t2.contains("<th>h1</th>") && t2.contains("<th>h2</th>") : "表头";
        assert t2.contains("<td>a&lt;b</td>") : "单元格转义";
        assert t2.contains("<td class=\"num\">42</td>") : "数字右对齐 class";
        assert t2.contains("中&amp;文") : "中文与实体转义";
        assert t2.trim().endsWith("</html>") : "文档闭合";
        System.out.println("TableExportUtil HTML self-check OK");
    }

    public static void main(String[] args) throws IOException { selfCheck(); selfCheckExcelML(); selfCheckHtml(); }
}
