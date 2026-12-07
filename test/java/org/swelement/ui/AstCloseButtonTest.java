package org.swelement.ui;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.Test;

/**
 * AstCloseButton 大尺寸离屏绘制回归（2026-12-07 冒烟分诊修复①）。
 * <p>
 * 缺陷：paintComponent 里 × 字号原来只有下限钳位 {@code Math.max(12, …)}，组件被布局到
 * 宽/高 ≥ 90px 时 glyph = round(eff×0.72) ≥ 65，超出 {@link AstIcon} 合法域 [12,64]，
 * paint 抛 IllegalArgumentException（离屏冒烟检查首跑发现：360×240 深布局下必现）。
 * 修复：补上限钳位 64（{@code Math.min(64, Math.max(12, …))}），大尺寸下 × 按 64px
 * 居中绘制；默认 20px 及一切 ≤89px 尺寸观感逐位不变。
 */
public class AstCloseButtonTest {

    /** 修复前：eff ≥ 90 时 glyph = round(eff*0.72) ≥ 65，超出 AstIcon 合法域 [12,64]，
     *  paint 抛 IllegalArgumentException。不开窗口、不依赖字体度量与像素。 */
    @Test
    public void paintDoesNotThrowWhenStretchedPast90px() {
        paintAt(90);   // 首个越界尺寸：round(90*0.72)=65
        paintAt(200);
    }

    private static void paintAt(int side) {
        AstCloseButton cb = new AstCloseButton();
        cb.setSize(side, side);
        BufferedImage img = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            cb.paint(g);   // 修复前此处抛 IAE: size must be in [12,64]
        } finally {
            g.dispose();
        }
    }
}
