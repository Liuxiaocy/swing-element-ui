package org.swelement.framework.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 JSON 解析/序列化（W4-2/N3 · 2026-10-26）——零依赖承诺下的 LLM×DynamicForm 契约层。
 * <p>手写递归下降解析器（项目手写 QR/条码编码器同款哲学，不引第三方库）。支持 JSON 全集：
 * 对象（LinkedHashMap 保序）、数组、字符串（引号/反斜杠/斜杠/控制字符/u 十六进制转义）、
 * 数值（整数/小数/科学计数，解析为 Double——表单域值都是字符串化消费，精度口径足够）、
 * true/false/null、空白容忍。</p>
 *
 * <p>错误契约：语法错误抛 {@link IllegalArgumentException}，消息含 1 基行:列定位
 * （LLM 返回诊断场景的关键——直接可贴回给模型修正）。写入端 {@link #write}：
 * String/Number/Boolean/null/Map/List 递归序列化，Map 键 String 化，字符串转义齐全。</p>
 */
public final class MiniJson {
    private MiniJson() {
    }

    /**
     * 解析 JSON 文本。
     *
     * @param text JSON 文本
     * @return Map&lt;String,Object&gt; / List&lt;Object&gt; / String / Double / Boolean / null
     * @throws IllegalArgumentException 语法错误（消息含 行:列）
     */
    public static Object parse(String text) {
        if (text == null) throw new IllegalArgumentException("json text must not be null");
        P p = new P(text);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.pos < p.len) throw p.err(" trailing content");
        return v;
    }

    /**
     * 序列化为 JSON 文本（紧凑；Map 保序；String/Number/Boolean/null/Map/List 递归）。
     *
     * @param v 值
     * @return JSON 文本
     */
    public static String write(Object v) {
        StringBuilder sb = new StringBuilder();
        writeValue(v, sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeValue(Object v, StringBuilder sb) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String) { writeString((String) v, sb); return; }
        if (v instanceof Boolean) { sb.append(v.toString()); return; }
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
                sb.append(Long.toString((long) d));   // 整数值去 .0（LLM 对照友好）
            } else {
                sb.append(Double.toString(d));
            }
            return;
        }
        if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                writeString(String.valueOf(e.getKey()), sb);
                sb.append(':');
                writeValue(e.getValue(), sb);
            }
            sb.append('}');
            return;
        }
        if (v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object o : (List<Object>) v) {
                if (!first) sb.append(',');
                first = false;
                writeValue(o, sb);
            }
            sb.append(']');
            return;
        }
        throw new IllegalArgumentException("unsupported json type: " + v.getClass().getName());
    }

    private static void writeString(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    /** 解析游标。 */
    private static final class P {
        final String s;
        final int len;
        int pos;

        P(String s) { this.s = s; this.len = s.length(); }

        IllegalArgumentException err(String msg) {
            int line = 1, col = 1;
            for (int i = 0; i < Math.min(pos, len); i++) {
                if (s.charAt(i) == '\n') { line++; col = 1; } else col++;
            }
            return new IllegalArgumentException("json error at line " + line + ":" + col + " —" + msg);
        }

        void ws() {
            while (pos < len) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') pos++;
                else break;
            }
        }

        Object value() {
            if (pos >= len) throw err(" unexpected end of input");
            char c = s.charAt(pos);
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (c == 't' || c == 'f') return bool();
            if (c == 'n') return nullLiteral();
            if (c == '-' || (c >= '0' && c <= '9')) return number();
            throw err(" unexpected character '" + c + "'");
        }

        Map<String, Object> object() {
            expect('{');
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            ws();
            if (peek() == '}') { pos++; return m; }
            while (true) {
                ws();
                if (peek() != '"') throw err(" expected string key");
                String k = string();
                ws();
                if (peek() != ':') throw err(" expected ':' after key");
                pos++;
                ws();
                m.put(k, value());
                ws();
                char c = peek();
                if (c == ',') { pos++; continue; }
                if (c == '}') { pos++; return m; }
                throw err(" expected ',' or '}' in object");
            }
        }

        List<Object> array() {
            expect('[');
            List<Object> l = new ArrayList<Object>();
            ws();
            if (peek() == ']') { pos++; return l; }
            while (true) {
                ws();
                l.add(value());
                ws();
                char c = peek();
                if (c == ',') { pos++; continue; }
                if (c == ']') { pos++; return l; }
                throw err(" expected ',' or ']' in array");
            }
        }

        String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= len) throw err(" unterminated string");
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (pos >= len) throw err(" unterminated escape");
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > len) throw err(" incomplete \\u escape");
                            try {
                                sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            } catch (NumberFormatException nfe) {
                                throw err(" bad \\u escape");
                            }
                            pos += 4;
                            break;
                        default: throw err(" bad escape '\\" + e + "'");
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        Boolean bool() {
            if (s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            throw err(" bad literal");
        }

        Object nullLiteral() {
            if (s.startsWith("null", pos)) { pos += 4; return null; }
            throw err(" bad literal");
        }

        Double number() {
            int start = pos;
            if (peek() == '-') pos++;
            while (pos < len && "0123456789+-.eE".indexOf(s.charAt(pos)) >= 0) pos++;
            String num = s.substring(start, pos);
            try {
                return Double.valueOf(Double.parseDouble(num));
            } catch (NumberFormatException e) {
                throw err(" bad number '" + num + "'");
            }
        }

        char peek() {
            if (pos >= len) throw err(" unexpected end of input");
            return s.charAt(pos);
        }

        void expect(char c) {
            if (pos >= len || s.charAt(pos) != c) throw err(" expected '" + c + "'");
            pos++;
        }
    }

    /**
     * 自检：全集字面量锚 / 转义往返 / 嵌套保序 / 整数化写出 / 错误定位（行:列）/ 往返一致。
     */
    public static void selfCheck() {
        // 字面量锚
        Object v = parse(" { \"a\" : 1 , \"b\" : [ true , false , null , -2.5e2 ] , \"c\" : \"x\" } ");
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) v;
        assert m.size() == 3 : "三键";
        assert Double.valueOf(1).equals(m.get("a")) : "整数";
        @SuppressWarnings("unchecked")
        List<Object> arr = (List<Object>) m.get("b");
        assert Boolean.TRUE.equals(arr.get(0)) && Boolean.FALSE.equals(arr.get(1))
                && arr.get(2) == null && Double.valueOf(-250.0).equals(arr.get(3))
                : "数组四元（布尔/null/科学计数）";
        // 保序
        assert write(m).startsWith("{\"a\":1,\"b\":") : "LinkedHashMap 保序写出";
        // 转义往返
        String tricky = "引\"反\\斜/\n换行\t制表\u4e2d\u6587";
        assert tricky.equals(parse(write(java.util.Collections.singletonMap("k", tricky))).toString()
                .replaceAll("^\\{k=", "").replaceAll("\\}$", "")) : "转义往返（\\u4e2d 等含中文）";
        // 整数化写出
        assert write(java.util.Collections.singletonMap("n", 42.0)).equals("{\"n\":42}")
                : "整数值去 .0, got " + write(java.util.Collections.singletonMap("n", 42.0));
        // 错误定位
        boolean threw = false;
        try { parse("{\n  \"a\": ,\n}"); } catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("line 2"); }
        assert threw : "错误消息含行号";
        threw = false;
        try { parse("[1, 2,]"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "尾逗号拒绝";
        threw = false;
        try { parse("{\"a\":1}x"); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("trailing"); }
        assert threw : "尾内容拒绝";
        threw = false;
        try { parse("\"unterminated"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "未闭合字符串拒绝";
        threw = false;
        try { parse("tru"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "残缺字面量拒绝";
        // 深嵌套
        Object deep = parse("[[[[{\"k\":[1,2,{\"j\":null}]}]]]]");
        assert deep != null : "深嵌套";
        System.out.println("MiniJson self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
