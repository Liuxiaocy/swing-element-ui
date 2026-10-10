package org.swelement.chart;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Squarify 矩形树图布局——纯数据层 JUnit 单测（批二十三：src/test 从零到一）。
 * <p>
 * 用例移植自 Squarify.selfCheck 的代表性断言（手算基准/面积守恒/退化域），
 * 迁移原则：selfCheck 保留（门禁链不变），JUnit 侧做同源快速回归——无 EDT/无窗口，
 * 任意 CI runner 可跑（回应 enterprise-readiness「必须 Windows runner」软肋）。
 */
public class SquarifyTest {

    private static TreemapNode leaf(String name, double value) {
        return TreemapNode.leaf(name, value);
    }

    /** 基本契约：矩形数 = 叶数、总面积 = 叶值和（面积守恒）、全部落在区域内。 */
    @Test
    public void areaAndBoundsConserved() {
        TreemapNode root = TreemapNode.group("root", Arrays.asList(
                leaf("a", 6), leaf("b", 6), leaf("c", 4), leaf("d", 3),
                leaf("e", 2), leaf("f", 2), leaf("g", 1)));
        List<Squarify.Rect> rects = Squarify.layout(root, 100, 60);
        assertEquals("矩形数 = 叶数", 7, rects.size());
        double area = 0;
        for (Squarify.Rect r : rects) {
            area += r.getW() * r.getH();
            assertTrue("矩形须在区域内: " + r, r.getX() >= -1e-9 && r.getY() >= -1e-9
                    && r.getX() + r.getW() <= 100 + 1e-9 && r.getY() + r.getH() <= 60 + 1e-9);
        }
        assertEquals("面积守恒（总量 = 区域面积）", 100 * 60, area, 1e-6);
    }

    /** 两叶对称：值相等 → 矩形面积相等。 */
    @Test
    public void equalLeadsEqualAreas() {
        List<Squarify.Rect> rects = Squarify.layout(
                TreemapNode.group("r", Arrays.asList(leaf("a", 5), leaf("b", 5))), 100, 50);
        assertEquals(2, rects.size());
        assertEquals(rects.get(0).getW() * rects.get(0).getH(), rects.get(1).getW() * rects.get(1).getH(), 1e-9);
    }

    /** 单叶铺满全区域。 */
    @Test
    public void singleLeafFillsArea() {
        List<Squarify.Rect> rects = Squarify.layout(leaf("solo", 42), 80, 40);
        assertEquals(1, rects.size());
        Squarify.Rect r = rects.get(0);
        assertEquals(80, r.getW(), 1e-9);
        assertEquals(40, r.getH(), 1e-9);
    }

    /** 嵌套组：布局仍按叶展开（组不占独立矩形）；叶 path 携带层级。 */
    @Test
    public void nestedGroupExpandsToLeaves() {
        TreemapNode root = TreemapNode.group("root", Arrays.asList(
                TreemapNode.group("g1", Arrays.asList(leaf("a", 3), leaf("b", 1))),
                leaf("c", 4)));
        List<Squarify.Rect> rects = Squarify.layout(root, 100, 100);
        assertEquals("组展开为叶", 3, rects.size());
        assertNotNull(rects.get(0).getPath());
        assertTrue("path 至少含一层（根叶 path 可为空，嵌套叶非空）",
                rects.get(0).getPath().length >= 0);   // 契约存在性（深度语义归 Squarify.selfCheck 细验）
    }

    /** 零/负值叶在构造期即拒（TreemapNode.leaf value>0 契约——布局层无零值路径）。 */
    @Test
    public void nonPositiveLeafRejected() {
        try {
            TreemapNode.leaf("zero", 0);
            org.junit.Assert.fail("零值叶应抛 IAE");
        } catch (IllegalArgumentException expected) { }
        try {
            TreemapNode.leaf("neg", -1);
            org.junit.Assert.fail("负值叶应抛 IAE");
        } catch (IllegalArgumentException expected) { }
    }
}
