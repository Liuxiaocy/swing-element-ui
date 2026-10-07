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
    public static void main(String[] args) throws IOException { selfCheck(); }
}
