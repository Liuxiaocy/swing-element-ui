package org.swelement.chart;

import java.util.ArrayList;
import java.util.List;

/**
 * 缩放窗口模型（V4 spec §7.1）：归一化 [0,1] 区间，最小窗口钳制，监听回调。
 * 纯模型无 UI；AstChart 内嵌滑块消费（EDT 约定同 Animator）。
 */
public final class ChartZoom {

    /** 最小窗口比例。 */
    public static final double MIN_WINDOW = 0.05;

    /** 区间变更监听。 */
    public interface ZoomListener { void zoomChanged(); }

    private double start, end = 1d;
    private final List<ZoomListener> listeners = new ArrayList<ZoomListener>();

    /**
     * 设置缩放区间：startFrac/endFrac 拒绝 NaN/±∞（IllegalArgumentException，消息含
     * "must be finite"，V5 T1——必须在钳制前，NaN 会污染 max/min 链静默漏过）；
     * 先钳制到 [0,1]，start&gt;end 时交换；
     * 窗宽不足 {@link #MIN_WINDOW} 时保持窗宽滑移钳制（优先保持 start，右边界越界则贴边左滑）。
     * 区间未变化时不通知监听器。
     */
    public void setRange(double startFrac, double endFrac) {
        if (Double.isNaN(startFrac) || Double.isInfinite(startFrac))
            throw new IllegalArgumentException("startFrac must be finite: " + startFrac);
        if (Double.isNaN(endFrac) || Double.isInfinite(endFrac))
            throw new IllegalArgumentException("endFrac must be finite: " + endFrac);
        double s = Math.max(0d, Math.min(1d, startFrac));
        double e = Math.max(0d, Math.min(1d, endFrac));
        if (s > e) { double t = s; s = e; e = t; }
        if (e - s < MIN_WINDOW) {
            e = s + MIN_WINDOW;
            if (e > 1d) { e = 1d; s = 1d - MIN_WINDOW; }
        }
        if (s == start && e == end) return; // 相同区间不通知
        start = s;
        end = e;
        // 遍历监听器副本，单个监听器异常不影响其他（约定同 ThemeManager）
        List<ZoomListener> snapshot = new ArrayList<ZoomListener>(listeners);
        for (ZoomListener l : snapshot) {
            try {
                l.zoomChanged();
            } catch (RuntimeException ex) {
                // 单个监听器异常不影响其他
            }
        }
    }

    /** 窗口起点（归一化，∈[0, 1−{@link #MIN_WINDOW}]）。 */
    public double getStart() { return start; }

    /** 窗口终点（归一化，∈[{@link #MIN_WINDOW}, 1]）。 */
    public double getEnd() { return end; }

    /** 窗宽 = end − start（≥ {@link #MIN_WINDOW}）。 */
    public double getWindowSize() { return end - start; }

    /** 是否为默认全窗 [0,1]（reset 后的状态）。 */
    public boolean isDefault() { return start <= 0d && end >= 1d; }

    /** 重置为全窗 [0,1]（经 {@link #setRange}；已处全窗时零通知——setRange 同区间不通知口径）。 */
    public void reset() { setRange(0d, 1d); }

    /** 注册区间变更监听（同一监听可重复注册，回调多次）。 */
    public void addListener(ZoomListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(ZoomListener l) { listeners.remove(l); }

    // ==================== 自检（关键断言） ====================

    static void selfCheck() {
        final int[] fired = {0};
        ChartZoom z = new ChartZoom();
        z.addListener(new ZoomListener() { public void zoomChanged() { fired[0]++; } });
        assert z.isDefault() : "初始全窗";
        z.setRange(0.2, 0.8);
        assert z.getStart() == 0.2 && z.getEnd() == 0.8 && fired[0] == 1 : "setRange 生效并通知";
        z.setRange(-0.5, 1.5); // 钳制
        assert z.getStart() == 0d && z.getEnd() == 1d : "越界钳制到全窗";
        z.setRange(0.6, 0.62); // 窗宽 < MIN_WINDOW → 滑移钳制保持 0.05
        assert Math.abs(z.getWindowSize() - MIN_WINDOW) < 1e-9 : "最小窗宽钳制";
        z.setRange(0.98, 0.3); // start>end → 交换
        assert z.getStart() == 0.3 && z.getEnd() == 0.98 : "start>end 应交换";
        z.setRange(0.99, 1.0); // 靠右边界 + 最小窗 → 左滑
        assert Math.abs(z.getStart() - (1.0 - MIN_WINDOW)) < 1e-9 : "右边界滑移";
        z.reset();
        assert z.isDefault() && fired[0] > 3 : "reset 回全窗并通知";
        // 相同区间不通知
        int before = fired[0];
        z.setRange(0d, 1d);
        assert fired[0] == before : "相同区间不应通知";
        // V5 T1：NaN/∞ 统一拒绝（在钳制逻辑前，消息含 must be finite）
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : bads) {
            boolean threw = false;
            try { z.setRange(bad, 0.5); } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "startFrac 非有限值应抛 must be finite, got " + bad;
            threw = false;
            try { z.setRange(0.5, bad); } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "endFrac 非有限值应抛 must be finite, got " + bad;
        }
        assert z.getStart() == 0d && z.getEnd() == 1d && fired[0] == before
                : "失败的 setRange 不应改变区间/通知";
        System.out.println("ChartZoom self-check OK");
    }

    /** 自检入口：钳制/交换/最小窗宽滑移/通知语义/非有限值拒绝等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
