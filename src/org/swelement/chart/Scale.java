package org.swelement.chart;

/**
 * 比例尺：把数据域的值归一化到 [0,1]，与像素解耦。
 * <p>组件拿到归一化值后再映射到绘图区宽高（详见设计文档 §5）。
 */
public interface Scale {

    /**
     * 数据值 → 归一化 [0,1]。
     *
     * @param v 数据值
     * @return 归一化值，钳制到 [0,1]
     */
    double normalize(double v);
}
