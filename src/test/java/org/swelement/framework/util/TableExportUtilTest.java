package org.swelement.framework.util;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * TableExportUtil 导出口径——纯数据层 JUnit 单测（批二十三）。
 * 覆盖：CSV RFC4180 转义、TSV 单元格清洗、批二十二新增 writeTsv 流式与
 * toTsv 文本口径一致性、输入守卫（列数不匹配 IAE）。
 */
public class TableExportUtilTest {

    private static List<String> headers(String... cols) {
        return Arrays.asList(cols);
    }

    private static List<List<String>> rows(List<String>... rs) {
        return Arrays.asList(rs);
    }

    /** RFC 4180：含逗号/引号/换行的字段整体加引号、内部引号翻倍；普通字段裸写。 */
    @Test
    public void csvEscaping() {
        List<List<String>> cells = rows(
                headers("plain", "with,comma", "with\"quote", "multi\nline", ""));
        StringBuilder sb = new StringBuilder();
        sb.append("plain,\"with,comma\",\"with\"\"quote\",\"multi\nline\",");
        String expected = sb.toString();
        // 逐字段转义断言（csvField 包私有 → 经导出文件内容间接断言）
        try {
            File out = File.createTempFile("csvtest", ".csv");
            out.deleteOnExit();
            TableExportUtil.exportCsv(out, headers("a", "b", "c", "d", "e"), cells);
            String content = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
            // BOM 后首行是表头，第二行是转义后的数据行
            assertTrue("含逗号字段须加引号", content.contains("\"with,comma\""));
            assertTrue("内部引号翻倍", content.contains("\"with\"\"quote\""));
            assertTrue("含换行字段整体引号", content.contains("\"multi\nline\""));
        } catch (IOException e) {
            fail("IO: " + e);
        }
    }

    /** TSV：单元格内 tab/CR/LF 替换为单个空格（剪贴板口径）。 */
    @Test
    public void tsvCellSanitization() {
        List<List<String>> cells = rows(
                new ArrayList<String>(Arrays.asList("a\tb", "c\r\nd", "ok")));
        String tsv = TableExportUtil.toTsv(headers("h1", "h2", "h3"), cells);
        // 数据行内 CR/LF 已清洗 → 全文恰一处 CRLF 行界（split 限两段）
        String[] lines = tsv.split("\r\n", -1);
        assertEquals("清洗后无内嵌行界", 2, lines.length);
        assertEquals("a b\tc  d\tok", lines[1]);   // CR、LF 各替换一个空格（逐字符口径，CRLF→两空格）
    }

    /** 批二十二 writeTsv：与 toTsv 落盘字节完全一致（流式与文本口径同源）。 */
    @Test
    public void writeTsvMatchesToTsv() throws IOException {
        List<List<String>> cells = rows(
                headers("v1", "v2"), headers("x,y", "行2"), headers("", "tab\tclean"));
        File out = File.createTempFile("tsvtest", ".tsv");
        out.deleteOnExit();
        TableExportUtil.writeTsv(out, headers("h1", "h2"), cells);
        String streamed = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertEquals(TableExportUtil.toTsv(headers("h1", "h2"), cells), streamed);
    }

    /** 列数不匹配 IAE（headers 长度 vs 行长度）。 */
    @Test
    public void columnMismatchRejected() {
        try {
            TableExportUtil.toTsv(headers("a", "b"), rows(headers("only-one")));
            fail("列数不匹配应抛 IAE");
        } catch (IllegalArgumentException expected) { }
    }
}
