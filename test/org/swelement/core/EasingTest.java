package org.swelement.core;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * Easing 缓动函数数据层单测（首批 JUnit，2026-10-04）。
 * 基准值全部手算，不取自实现输出（防同义反复）。
 */
public class EasingTest {

    private static final float EPS = 1e-6f;

    @Test public void linearEndpointsAndMid() {
        assertEquals(0f, Easing.linear(0f), EPS);
        assertEquals(1f, Easing.linear(1f), EPS);
        assertEquals(0.5f, Easing.linear(0.5f), EPS);
    }

    @Test public void easeInCubic() {
        assertEquals(0f, Easing.easeIn(0f), EPS);
        assertEquals(0.125f, Easing.easeIn(0.5f), EPS);   // 0.5^3
        assertEquals(1f, Easing.easeIn(1f), EPS);
    }

    @Test public void easeOutCubic() {
        assertEquals(0f, Easing.easeOut(0f), EPS);
        assertEquals(0.875f, Easing.easeOut(0.5f), EPS);  // 1-(1-0.5)^3
        assertEquals(1f, Easing.easeOut(1f), EPS);
    }

    @Test public void easeInOutPiecewiseAndSymmetry() {
        assertEquals(0.0625f, Easing.easeInOut(0.25f), EPS);   // 4*0.25^3
        assertEquals(0.9375f, Easing.easeInOut(0.75f), EPS);   // 1-(2-2*0.75)^3/2
        // 对称性：easeInOut(t) + easeInOut(1-t) = 1
        for (float t = 0.1f; t < 1f; t += 0.1f) {
            assertEquals(1f, Easing.easeInOut(t) + Easing.easeInOut(1f - t), 1e-4f);
        }
    }

    @Test public void springEndpoints() {
        assertEquals(0f, Easing.spring(0f), 1e-4f);
        assertEquals(1f, Easing.spring(1f), 1e-4f);
    }
}
