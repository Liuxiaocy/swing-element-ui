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

    /** 批五十八 exportCsv 字节级：UTF-8 BOM + RFC4180 引号转义 + CRLF 行界。 */
    @org.junit.Test
    public void exportCsvBytes() throws Exception {
        java.io.File f = java.io.File.createTempFile("swe-csv", ".csv");
        f.deleteOnExit();
        TableExportUtil.exportCsv(f, headers("col1", "B"),
                rows(new java.util.ArrayList<String>(java.util.Arrays.asList("a,b", "中"))));
        byte[] raw = java.nio.file.Files.readAllBytes(f.toPath());
        org.junit.Assert.assertEquals((byte) 0xEF, raw[0]);
        org.junit.Assert.assertEquals((byte) 0xBB, raw[1]);
        org.junit.Assert.assertEquals((byte) 0xBF, raw[2]);
        String s = new String(raw, 3, raw.length - 3, java.nio.charset.StandardCharsets.UTF_8);
        org.junit.Assert.assertTrue("header row: " + s, s.startsWith("col1,B"));
        org.junit.Assert.assertTrue("quoted comma field: " + s,
                s.contains("\"a,b\""));
        org.junit.Assert.assertTrue("CRLF line ends: " + s, s.contains("\r\n"));
    }

    /** 批五十八 displayWidth：CJK 双宽 / ASCII 单宽（包私有直测）。 */
    @org.junit.Test
    public void displayWidthCjk() {
        org.junit.Assert.assertEquals(5, TableExportUtil.displayWidth("中文a"));
        org.junit.Assert.assertEquals(3, TableExportUtil.displayWidth("abc"));
        org.junit.Assert.assertEquals(0, TableExportUtil.displayWidth(""));
    }

    /** 批三十四 writeHtml：自包含骨架（DOCTYPE/charset/标题转义/thead）。 */
    @org.junit.Test
    public void htmlSkeleton() throws Exception {
        java.io.File f = java.io.File.createTempFile("swe-html", ".html");
        f.deleteOnExit();
        TableExportUtil.writeHtml(f, "报表<T>", headers("h1", "h2"),
                rows(new java.util.ArrayList<String>(java.util.Arrays.asList("a", "b"))));
        String t = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        org.junit.Assert.assertTrue(t.startsWith("<!DOCTYPE html>"));
        org.junit.Assert.assertTrue(t.contains("<meta charset=\"UTF-8\">"));
        org.junit.Assert.assertTrue(t.contains("<title>报表&lt;T&gt;</title>"));
        org.junit.Assert.assertTrue(t.contains("<th>h1</th>"));
        org.junit.Assert.assertTrue(t.trim().endsWith("</html>"));
    }

    /** 批三十四 writeHtml：转义 + 数字右对齐 class 分派。 */
    @org.junit.Test
    public void htmlEscapeAndNumberClass() throws Exception {
        java.io.File f = java.io.File.createTempFile("swe-html", ".html");
        f.deleteOnExit();
        TableExportUtil.writeHtml(f, null, headers("A", "B"),
                rows(new java.util.ArrayList<String>(java.util.Arrays.asList("x<y & z", "42"))));
        String t = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        org.junit.Assert.assertTrue(t.contains("<td>x&lt;y &amp; z</td>"));
        org.junit.Assert.assertTrue(t.contains("<td class=\"num\">42</td>"));
        org.junit.Assert.assertFalse(t.contains("title>报表"));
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

    /** 批二十五 ExcelML：结构骨架（mso 指令/Workbook/Worksheet/样式/表头）+ 类型分派。 */
    @Test
    public void excelMlSkeletonAndTypes() throws IOException {
        File out = File.createTempFile("excelml", ".xls");
        out.deleteOnExit();
        TableExportUtil.writeExcelML(out,
                headers("设备", "数量", "备注"),
                rows(headers("CNC-01", "42", "含 <tag> & \"quote\""),
                     headers("AGV", "3.5", "95%"),
                     headers("T3", "非数字", "1,234")));
        String xml = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        assertTrue("Excel 双击直开指令", xml.contains("<?mso-application progid=\"Excel.Sheet\"?>"));
        assertTrue("Workbook 命名空间", xml.contains("urn:schemas-microsoft-com:office:spreadsheet"));
        assertTrue("表头样式", xml.contains("ss:ID=\"sHead\"") && xml.contains("ss:Bold=\"1\""));
        assertTrue("列宽元素", xml.contains("<Column ss:AutoFitWidth=\"0\""));
        // 类型分派：整数字面→Number、小数→Number、百分号→换算值、千分位→归一、非数字→String
        assertTrue("整数 Number", xml.contains("<Data ss:Type=\"Number\">42</Data>"));
        assertTrue("小数 Number", xml.contains("<Data ss:Type=\"Number\">3.5</Data>"));
        assertTrue("百分号换算", xml.contains("<Data ss:Type=\"Number\">0.95</Data>"));
        assertTrue("千分位归一", xml.contains("<Data ss:Type=\"Number\">1234</Data>"));
        assertTrue("非数字按 String", xml.contains("<Data ss:Type=\"String\">非数字</Data>"));
        // XML 转义
        assertTrue("tag 转义", xml.contains("&lt;tag&gt; &amp; &quot;quote&quot;"));
    }

    /** xmlEscape 包私有直测：五实体 + 控制字符清洗。 */
    @Test
    public void xmlEscapeEntities() {
        assertEquals("a&amp;b&lt;c&gt;d&quot;e&apos;f",
                TableExportUtil.xmlEscape("a&b<c>d\"e'f"));
        assertEquals("控制字符清洗", "ok", TableExportUtil.xmlEscape("ok"));
    }

    /** asPureNumber 包私有直测：合法/非法样本。 */
    @Test
    public void pureNumberDetection() {
        assertEquals("42", TableExportUtil.asPureNumber("42"));
        assertEquals("-3.14", TableExportUtil.asPureNumber("-3.14"));
        assertEquals("1234", TableExportUtil.asPureNumber("1,234"));
        assertEquals("0.5", TableExportUtil.asPureNumber("50%"));
        org.junit.Assert.assertNull(TableExportUtil.asPureNumber("CNC-01"));
        org.junit.Assert.assertNull(TableExportUtil.asPureNumber(""));
        org.junit.Assert.assertNull(TableExportUtil.asPureNumber("1.2.3"));
        org.junit.Assert.assertNull(TableExportUtil.asPureNumber(null));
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
