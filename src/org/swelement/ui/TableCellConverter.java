package org.swelement.ui;

import java.time.LocalDate;

/**
 * 表格列类型值转换器（A4 试点 · 从 AstTableCore 提取）——Ruling-2 单一来源：
 * 类型化编辑器提交（NUMBER 格式器解析）与矩形粘贴逐格校验共用本方法，
 * 保证两通路同一转换语义。
 *
 * <p>语义：</p>
 * <ul>
 *   <li>TEXT：原样返回（字符串不过滤）；</li>
 *   <li>NUMBER：Number 原样；数字字面量（首尾空白容忍）→ Integer / Long / Double
 *       （整型优先）；空串 → {@code ""}（清格语义，渲染为空）；其余拒绝；</li>
 *   <li>CHECKBOX：Boolean 原样；{@code "true"/"1"} → TRUE、{@code "false"/"0"} → FALSE
 *       （忽略大小写）；其余拒绝；</li>
 *   <li>COMBO：与列选项精确匹配的字符串原样返回；其余拒绝；</li>
 *   <li>DATE：LocalDate 原样；ISO-8601（yyyy-MM-dd）文本 → LocalDate；空串 → {@code ""}；其余拒绝。</li>
 * </ul>
 */
public final class TableCellConverter {
    private TableCellConverter() {
    }

    /**
     * 列类型值转换（编辑器提交 + 粘贴校验共用）。
     *
     * @param type 列编辑器类型（null 按 TEXT）
     * @param v    待转换值
     * @param col  列元数据（COMBO 选项来源；可为 null）
     * @return 转换后的类型化值
     * @throws java.text.ParseException 转换失败（消息含原值）
     */
    public static Object convert(AstTableColumn.EditorType type, Object v, AstTableColumn col)
            throws java.text.ParseException {
        if (type == null) type = AstTableColumn.EditorType.TEXT;
        if (v == null) return "";
        switch (type) {
            case NUMBER: {
                if (v instanceof Number) return v;
                String s = String.valueOf(v).trim();
                if (s.isEmpty()) return "";
                try { return Integer.valueOf(s); } catch (NumberFormatException e) { }
                try { return Long.valueOf(s); } catch (NumberFormatException e) { }
                try { return Double.valueOf(s); } catch (NumberFormatException e) {
                    throw new java.text.ParseException("不是有效数字: " + s, 0);
                }
            }
            case CHECKBOX: {
                if (v instanceof Boolean) return v;
                String s = String.valueOf(v).trim();
                if (s.equalsIgnoreCase("true") || s.equals("1")) return Boolean.TRUE;
                if (s.equalsIgnoreCase("false") || s.equals("0")) return Boolean.FALSE;
                throw new java.text.ParseException("不是有效布尔值: " + s, 0);
            }
            case COMBO: {
                String s = String.valueOf(v).trim();
                String[] opts = col == null ? null : col.getComboOptions();
                if (opts != null) {
                    for (String o : opts) if (s.equals(o)) return s;
                }
                throw new java.text.ParseException("不是有效选项: " + s, 0);
            }
            case DATE: {
                if (v instanceof LocalDate) return v;
                String s = String.valueOf(v).trim();
                if (s.isEmpty()) return "";
                try {
                    return LocalDate.parse(s);
                } catch (java.time.format.DateTimeParseException e) {
                    throw new java.text.ParseException("不是有效日期: " + s, 0);
                }
            }
            default:
                return v;   // TEXT：原样
        }
    }
}
