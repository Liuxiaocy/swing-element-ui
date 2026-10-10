package org.swelement.chart;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * SankeyData 数据契约——纯数据层 JUnit 单测（批二十三）。
 * 覆盖：成环检测（批二十二邻接表化后的行为锚——A→B 后 B→A 拒绝、长环拒绝、
 * 无环链放行）、节点/链接计数、变更监听。
 */
public class SankeyDataTest {

    /** 无环链：a→b→c 全部放行。 */
    @Test
    public void acyclicChainAccepted() {
        SankeyData d = new SankeyData();
        d.addNode("a");
        d.addNode("b");
        d.addNode("c");
        d.addLink("a", "b", 1);
        d.addLink("b", "c", 1);
        assertEquals(3, d.getNodes().size());
        assertEquals(2, d.getLinks().size());
    }

    /** 直接回环：a→b 后 b→a 拒绝。 */
    @Test
    public void directCycleRejected() {
        SankeyData d = new SankeyData();
        d.addNode("a");
        d.addNode("b");
        d.addLink("a", "b", 1);
        try {
            d.addLink("b", "a", 1);
            fail("直接回环应拒绝");
        } catch (IllegalArgumentException expected) { /* 成环守卫 */ }
        assertEquals("拒绝后链接数不变", 1, d.getLinks().size());
    }

    /** 长环：a→b→c 后 c→a 拒绝（邻接表 DFS 路径）。 */
    @Test
    public void transitiveCycleRejected() {
        SankeyData d = new SankeyData();
        d.addNode("a");
        d.addNode("b");
        d.addNode("c");
        d.addLink("a", "b", 1);
        d.addLink("b", "c", 1);
        try {
            d.addLink("c", "a", 1);
            fail("三节点传递回环应拒绝");
        } catch (IllegalArgumentException expected) { }
    }

    /** 分叉汇流（菱形无环）：a→b、a→c、b→d、c→d 全放行。 */
    @Test
    public void diamondAcyclicAccepted() {
        SankeyData d = new SankeyData();
        d.addNode("a");
        d.addNode("b");
        d.addNode("c");
        d.addNode("d");
        d.addLink("a", "b", 2);
        d.addLink("a", "c", 2);
        d.addLink("b", "d", 1);
        d.addLink("c", "d", 1);
        assertEquals(4, d.getLinks().size());
    }

    /** 变更监听：addNode/addLink 成功后回调（与 SankeyData.selfCheck 同源）。 */
    @Test
    public void changeListenerFired() {
        SankeyData d = new SankeyData();
        final int[] fired = {0};
        d.addListener(new SankeyData.SankeyDataListener() {
            public void dataChanged() { fired[0]++; }
        });
        d.addNode("x");
        d.addNode("y");
        d.addLink("x", "y", 1);
        assertEquals("3 次成功变更 3 次回调", 3, fired[0]);
        try {
            d.addLink("y", "x", 1);   // 被拒的变更不回调
            fail();
        } catch (IllegalArgumentException expected) { }
        assertEquals(3, fired[0]);
    }

    /** 未知端点守卫（视契约：addLink 要求两端已注册）。 */
    @Test
    public void unknownEndpointRejected() {
        SankeyData d = new SankeyData();
        d.addNode("a");
        try {
            d.addLink("a", "ghost", 1);
            fail("未注册端点应拒绝");
        } catch (Exception expected) {
            assertTrue(expected instanceof IllegalArgumentException
                    || expected instanceof IllegalStateException);
        }
    }
}
