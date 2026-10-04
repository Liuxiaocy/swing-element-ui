package org.swelement.core;

/**
 * 缓动函数接口，定义时间插值映射。
 * <p>
 * 输入 {@code t} 的范围为 {@code [0, 1]}，表示动画的线性进度；
 * 输出同样在 {@code [0, 1]} 范围内，经过缓动曲线变换后的实际进度值。
 * 本接口同时提供四个静态工厂方法作为内置缓动实现，可直接通过方法引用使用：
 * <pre>{@code
 * Animator anim = new Animator(200, Easing::easeOut, v -> { ... });
 * }</pre>
 * <p>
 * 实现类必须保证：单调递增、{@code apply(0) == 0}、{@code apply(1) == 1}。
 *
 * @see Animator
 */
public interface Easing {

    /**
     * 根据线性进度 {@code t} 计算缓动后的值。
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值，范围 {@code [0, 1]}
     */
    float apply(float t);

    /**
     * 线性缓动：输出等于输入，无加减速效果。
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 始终返回 {@code t}
     */
    static float linear(float t) { return t; }

    /**
     * 先慢后快（三次方缓入）：动画开始时缓慢，随后加速。
     * 公式：{@code t³}
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值
     */
    static float easeIn(float t) { return t * t * t; }

    /**
     * 先快后慢（三次方缓出）：动画开始时快速，随后减速。
     * 公式：{@code 1 - (1-t)³}
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值
     */
    static float easeOut(float t) { return 1f - (float) Math.pow(1 - t, 3); }

    /**
     * 先慢后快再慢（三次方缓入缓出）：动画两端缓慢，中间快速。
     * 前半段使用 easeIn，后半段使用 easeOut 拼接。
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值
     */
    static float easeInOut(float t) { return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f; }

    /**
     * 临界阻尼弹簧缓动：无过冲、末端平滑收敛。
     * 公式：{@code s(t) = 1 - e^(-6t)(1 + 6t)}，按 {@code s(1) = 1 - 7e^-6} 归一化到 [0,1]。
     * <p>
     * 故意只提供临界阻尼：欠阻尼（过冲回弹）会违反本接口
     * "单调递增、值域 [0,1]" 的契约；Switch 拨块等需要回弹的元素
     * 应等后续基于物理积分的动画器，而不是放宽此契约。
     *
     * @param t 线性进度，范围 {@code [0, 1]}
     * @return 缓动后的值
     */
    static float spring(float t) {
        double s = 1.0 - Math.exp(-6.0 * t) * (1.0 + 6.0 * t);
        double norm = 1.0 - 7.0 * Math.exp(-6.0);
        return (float) (s / norm);
    }

    /** 自检：验证所有内置缓动函数的值域、单调性和端点正确性。 */
    static void selfCheck() {
        for (Easing e : new Easing[]{Easing::linear, Easing::easeIn, Easing::easeOut, Easing::easeInOut, Easing::spring}) {
            float prev = -1f;
            for (int i = 0; i <= 100; i++) {
                float v = e.apply(i / 100f);
                assert v >= 0f && v <= 1f : e + " out of range at " + i;
                assert v >= prev - 1e-6f : e + " not monotonic at " + i;
                prev = v;
            }
            assert Math.abs(e.apply(0f)) < 1e-4f : e + " apply(0) != 0";
            assert Math.abs(e.apply(1f) - 1f) < 1e-4f : e + " apply(1) != 1";
        }
        System.out.println("Easing self-check OK");
    }

    /** 自检入口：全部内置曲线的值域/单调性/端点断言。 */
    public static void main(String[] args) { selfCheck(); }
}
