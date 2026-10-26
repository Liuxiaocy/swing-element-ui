package org.swelement.framework.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

/** MiniJson 数据层单测（无 EDT）。 */
public class MiniJsonTest {

    /** 全类型解析与保序写出。 */
    @Test
    public void parseFullAndWrite() {
        Object v = MiniJson.parse("{\"a\":1,\"b\":[true,null,\"s\"],\"c\":{\"d\":-1.5e1}}");
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) v;
        assertEquals(3, m.size());
        @SuppressWarnings("unchecked")
        List<Object> b = (List<Object>) m.get("b");
        assertEquals(Boolean.TRUE, b.get(0));
        assertEquals(null, b.get(1));
        assertTrue(MiniJson.write(m).startsWith("{\"a\":1,\"b\":"));
    }

    /** 转义往返。 */
    @Test
    public void escapeRoundTrip() {
        String tricky = "a\"b\\c\nd\te";
        assertEquals(tricky, MiniJson.parse(MiniJson.write(java.util.Collections.singletonList(tricky)))
                .toString().replace("[", "").replace("]", ""));
    }

    /** 语法错误抛 IAE（消息含定位）。 */
    @Test
    public void syntaxErrorThrows() {
        try {
            MiniJson.parse("{\"a\":}");
            org.junit.Assert.fail("must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("json error"));
        }
    }
}
