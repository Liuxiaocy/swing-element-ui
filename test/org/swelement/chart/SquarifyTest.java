package org.swelement.chart;

import static org.junit.Assert.assertTrue;
import org.junit.Test;

import java.util.List;

/**
 * Squarify 铺砖算法数据层单测（首批 JUnit，2026-10-04）。
 * 不断言具体坐标（算法分块策略允许等价解），钉死三条不变量：
 * 面积守恒、两两无重叠、全部落在边界内。
 */
public class SquarifyTest {

    @Test public void threeLeavesInvariants() {
        TreemapNode root = TreemapNode.group("root", java.util.Arrays.asList(
                TreemapNode.leaf("a", 1), TreemapNode.leaf("b", 2), TreemapNode.leaf("c", 3)));
        double w = 100, h = 50;
        List<Squarify.Rect> rects = Squarify.layout(root, w, h);
        assertTrue("叶数应等于矩形数", rects.size() == 3);
        // 面积守恒（叶值和 6 归一化到 100×50=5000）
        double area = 0;
        for (Squarify.Rect r : rects) area += r.getW() * r.getH();
        assertTrue("面积和应=wh，got " + area, Math.abs(area - w * h) < 1e-6);
        // 边界内
        for (Squarify.Rect r : rects) {
            assertTrue("x≥0", r.getX() >= -1e-9);
            assertTrue("y≥0", r.getY() >= -1e-9);
            assertTrue("x+w≤W", r.getX() + r.getW() <= w + 1e-6);
            assertTrue("y+h≤H", r.getY() + r.getH() <= h + 1e-6);
            assertTrue("非零宽", r.getW() > 0);
            assertTrue("非零高", r.getH() > 0);
        }
        // 两两无重叠
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                Squarify.Rect a = rects.get(i), b = rects.get(j);
                boolean overlap = a.getX() < b.getX() + b.getW() - 1e-9 && b.getX() < a.getX() + a.getW() - 1e-9
                        && a.getY() < b.getY() + b.getH() - 1e-9 && b.getY() < a.getY() + a.getH() - 1e-9;
                assertTrue("矩形 " + i + " 与 " + j + " 不得重叠", !overlap);
            }
        }
    }

    @Test public void singleLeafFillsWholeArea() {
        TreemapNode root = TreemapNode.group("root",
                java.util.Collections.singletonList(TreemapNode.leaf("only", 10)));
        List<Squarify.Rect> rects = Squarify.layout(root, 80, 40);
        assertTrue(rects.size() == 1);
        Squarify.Rect r = rects.get(0);
        assertTrue("单叶应铺满", Math.abs(r.getW() - 80) < 1e-6 && Math.abs(r.getH() - 40) < 1e-6);
    }
}
