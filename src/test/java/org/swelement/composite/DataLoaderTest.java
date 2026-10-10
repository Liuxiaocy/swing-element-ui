package org.swelement.composite;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * DataLoader/PageResult 契约——纯数据层 JUnit 单测（批二十三）。
 * 覆盖：PageResult 构造期修正（null rows→空列表 / totalCount<0→rows.size）、
 * loader 函数式契约（page/pageSize/params 透传）、异常路径（业务实现抛错原样传播）。
 */
public class DataLoaderTest {

    /** PageResult 修正契约（与 DataLoader.selfCheck 同源）。 */
    @Test
    public void pageResultCorrection() {
        DataLoader.PageResult empty = new DataLoader.PageResult(null, -1);
        assertTrue("null rows 修正为空列表", empty.rows != null && empty.rows.isEmpty());
        assertEquals("totalCount<0 修正为 rows.size()=0", 0, empty.totalCount);

        List<Object[]> three = new ArrayList<Object[]>();
        three.add(new Object[]{"a"});
        three.add(new Object[]{"b"});
        three.add(new Object[]{"c"});
        DataLoader.PageResult corrected = new DataLoader.PageResult(three, -5);
        assertEquals(3, corrected.totalCount);
        assertEquals(3, corrected.rows.size());

        DataLoader.PageResult server = new DataLoader.PageResult(three, 42);
        assertEquals("非负 totalCount 原样保留", 42, server.totalCount);
        assertTrue("rows 保持实现传入的引用", server.rows == three);
    }

    /** loader 函数式契约：page/pageSize/filterParams 三参透传（批十一扩参后的签名）。 */
    @Test
    public void loaderParamPassThrough() {
        final int[] got = {-1, -1};
        final Map<String, Object>[] gotParams = new Map[1];
        DataLoader loader = new DataLoader() {
            public DataLoader.PageResult load(int page, int pageSize, Map<String, Object> params) {
                got[0] = page;
                got[1] = pageSize;
                gotParams[0] = params;
                return new DataLoader.PageResult(
                        new ArrayList<Object[]>(), 0);
            }
        };
        Map<String, Object> q = new java.util.LinkedHashMap<String, Object>();
        q.put("kw", "CNC");
        loader.load(3, 25, q);
        assertEquals(3, got[0]);
        assertEquals(25, got[1]);
        assertEquals("CNC", gotParams[0].get("kw"));
    }

    /** 业务实现抛错：经 loader 接口原样传播（组件侧按装载失败路径处理）。 */
    @Test
    public void loaderFailurePropagates() {
        DataLoader failing = new DataLoader() {
            public DataLoader.PageResult load(int page, int pageSize, Map<String, Object> params) {
                throw new IllegalStateException("dao down");
            }
        };
        try {
            failing.load(1, 10, new java.util.HashMap<String, Object>());
            fail("实现抛错应原样传播");
        } catch (IllegalStateException expected) {
            assertEquals("dao down", expected.getMessage());
        }
    }
}
