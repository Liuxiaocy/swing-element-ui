package org.swelement.chart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 批三十 JUnit：CandleData / Candle K 线数据层（容量上限 / 包络校验 / NaN 拒绝 /
 * 监听回调）。
 */
public class CandleDataTest {

    /** 容量：candle 数受类目数钳制，超容 IAE（消息附计数）。 */
    @Test
    public void capacityClamp() {
        CandleData d = new CandleData(Arrays.asList("周一", "周二", "周三"));
        d.add(new Candle(1, 2, 0.5, 1.5));
        d.add(new Candle(1.5, 2.5, 1, 2));
        d.add(new Candle(2, 3, 1.5, 2.5));
        assertEquals(3, d.size());
        try {
            d.add(new Candle(1, 2, 0.5, 1));
            fail("4th candle exceeds 3 categories");
        } catch (IllegalArgumentException expected) { }
    }

    /** Candle 包络：high ≥ max(open,close)、low ≤ min(open,close)，违者 IAE。 */
    @Test
    public void candleEnvelopeIae() {
        try {
            new Candle(2, 1.9, 1, 1.5);   // high < max(open,close)
            fail("high below body");
        } catch (IllegalArgumentException expected) { }
        try {
            new Candle(2, 3, 1.6, 1.5);   // low > min(open,close)
            fail("low above body");
        } catch (IllegalArgumentException expected) { }
        // 合法包络（影线可等身）
        Candle ok = new Candle(2, 3, 1, 2);
        assertEquals(3, ok.getHigh(), 0);
        assertEquals(1, ok.getLow(), 0);
    }

    /** NaN / ±∞ 逐一拒绝（V5 T1 口径）。 */
    @Test
    public void candleNonFiniteIae() {
        assertCandleIae(Double.NaN, 2, 1, 1.5);
        assertCandleIae(1, Double.POSITIVE_INFINITY, 0.5, 1);
        assertCandleIae(1, 2, Double.NaN, 1.5);
        assertCandleIae(1, 2, 0.5, Double.NEGATIVE_INFINITY);
    }

    /** null 家族 IAE。 */
    @Test
    public void nullArgsIae() {
        try {
            new CandleData(null);
            fail("null categories");
        } catch (IllegalArgumentException expected) { }
        CandleData d = new CandleData(Arrays.asList("a"));
        try {
            d.add(null);
            fail("null candle");
        } catch (IllegalArgumentException expected) { }
        try {
            d.addAll(null);
            fail("null list");
        } catch (IllegalArgumentException expected) { }
    }

    /** addAll 逐个透传 + 监听在 add 后回调。 */
    @Test
    public void addAllAndListener() {
        CandleData d = new CandleData(Arrays.asList("a", "b"));
        final int[] fires = {0};
        d.addListener(new CandleData.CandleDataListener() {
            public void dataChanged() { fires[0]++; }
        });
        List<Candle> batch = new ArrayList<Candle>();
        batch.add(new Candle(1, 2, 0.5, 1.5));
        batch.add(new Candle(1.5, 2, 1, 1.8));
        d.addAll(batch);
        assertEquals(2, d.size());
        assertEquals(2, fires[0]);   // 逐个 add——每根一次回调
        d.removeListener(new CandleData.CandleDataListener() {
            public void dataChanged() { }
        });
        assertEquals(2, d.size());
    }

    private static void assertCandleIae(double o, double h, double l, double c) {
        try {
            new Candle(o, h, l, c);
            fail("expected IAE: " + o + "," + h + "," + l + "," + c);
        } catch (IllegalArgumentException expected) { }
    }
}
