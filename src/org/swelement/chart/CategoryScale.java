package org.swelement.chart;

/**
 * 类目比例尺：count 个类目均分 [0,1]，第 i 带中心为 (i+0.5)/count。
 * <p>柱宽计算基于 {@link #bandExtent()}（带宽）与 {@link #bandCenter(int)}（带中心）。
 */
public class CategoryScale implements Scale {

    private final int count;

    /**
     * 创建 count 个类目的比例尺。
     *
     * @param count 类目数，&ge; 1（违者 IllegalArgumentException 附值）
     */
    public CategoryScale(int count) {
        if (count < 1) throw new IllegalArgumentException("count must be >= 1: " + count);
        this.count = count;
    }

    /** 类目数。 */
    public int getCount() { return count; }

    /** 带宽（归一化）= 1/count。 */
    public double bandExtent() {
        return 1.0 / count;
    }

    /** 第 i 带（0-based）中心归一化值。越界抛 IndexOutOfBoundsException。 */
    public double bandCenter(int i) {
        if (i < 0 || i >= count) throw new IndexOutOfBoundsException("category index: " + i);
        return (i + 0.5) / count;
    }

    /** 连续值语义：v∈[0,count] → [0,1]，越界钳制（类目外插值用）。 */
    @Override
    public double normalize(double v) {
        if (count == 0) return 0.5;
        return Math.max(0.0, Math.min(1.0, v / count));
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        CategoryScale c4 = new CategoryScale(4);
        assert c4.getCount() == 4 : "count 读写";
        assert Math.abs(c4.bandExtent() - 0.25d) < 1e-9 : "带宽 0.25";
        assert Math.abs(c4.bandCenter(0) - 0.125d) < 1e-9 : "第 0 带中心 0.125";
        assert Math.abs(c4.bandCenter(3) - 0.875d) < 1e-9 : "第 3 带中心 0.875";
        assert c4.bandCenter(0) < c4.bandCenter(1) : "带中心单调";
        assert Math.abs(c4.normalize(0) - 0d) < 1e-9 && Math.abs(c4.normalize(4) - 1d) < 1e-9
                : "normalize [0,count]→[0,1]";
        assert c4.normalize(9) == 1d : "normalize 越界钳制";
        boolean threw = false;
        try { new CategoryScale(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "count<1 应抛 IllegalArgumentException";
        threw = false;
        try { c4.bandCenter(4); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "bandCenter 越界应抛异常";
        System.out.println("CategoryScale self-check OK");
    }

    /** 自检入口：带宽/带中心/normalize 钳制/构造校验等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
