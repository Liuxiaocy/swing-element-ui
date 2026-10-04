package org.swelement.chart;

/**
 * K 线涨跌配色模式（可视化 V4 spec）。
 * <ul>
 *   <li>{@link #CHINA} — 红涨绿跌（默认模式）；</li>
 *   <li>{@link #INTERNATIONAL} — 绿涨红跌。</li>
 * </ul>
 * 仅表达模式，不含具体颜色：色解析由组件侧经主题 token 完成（对比度由
 * ElementTheme.assertContrast 保证），枚举不携带 Color。
 */
public enum ColorMode {

    /** 红涨绿跌（默认，ordinal 0）。 */
    CHINA,

    /** 绿涨红跌。 */
    INTERNATIONAL;

    // ==================== 自检 ====================

    static void selfCheck() {
        assert ColorMode.values().length == 2 : "恰好两个模式";
        assert ColorMode.valueOf("CHINA") == ColorMode.CHINA : "CHINA 枚举";
        assert ColorMode.valueOf("INTERNATIONAL") == ColorMode.INTERNATIONAL : "INTERNATIONAL 枚举";
        assert ColorMode.CHINA.ordinal() == 0 : "CHINA 为默认（首个）";
        System.out.println("ColorMode self-check OK");
    }

    /** 自检入口：枚举成员/默认序（CHINA 为 ordinal 0）断言。 */
    public static void main(String[] args) { selfCheck(); }
}
