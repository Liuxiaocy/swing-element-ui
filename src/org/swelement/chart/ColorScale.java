package org.swelement.chart;

import java.awt.Color;

/**
 * 连续色标（V3 spec §4）：归一化值 [0,1] → 颜色。热力图家族的颜色映射基础设施。
 */
public interface ColorScale {

    /**
     * 归一化值 → 颜色。
     *
     * @param normalized 归一化值 [0,1]；越界钳制，NaN 走 low 端
     * @return 颜色（不透明）
     */
    Color colorFor(double normalized);
}
