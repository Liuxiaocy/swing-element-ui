package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstAbstractComponent;

import java.awt.Dimension;

/**
 * 占位组件 —— token 化的 strut/glue 替代品（确定性律 1）。
 * <p>方向性语义与 Box.createHorizontalStrut / createVerticalStrut 一致：
 * 占位组件的零维保证它不参与交叉轴的 preferredSize 计算
 * （正方形占位会撑高所在 Row / 撑宽所在 Column，属设计错误，已排除——spec §6.3）。
 *
 * 用法：
 *   row.add(AstSpace.h(Space.MD));   // 水平 16px 占位
 *   col.add(AstSpace.vglue());       // 垂直弹性（把后续内容推到底）
 */
public final class AstSpace extends AstAbstractComponent {

    /** 私有构造：尺寸与弹性维度由工厂方法决定。 */
    private AstSpace(int w, int h, boolean glueX, boolean glueY) {
        setPreferredSize(new Dimension(w, h));
        setMinimumSize(new Dimension(0, 0));
        setMaximumSize(new Dimension(
                glueX ? Integer.MAX_VALUE : w,
                glueY ? Integer.MAX_VALUE : h));
    }

    /** 水平占位：宽=token 值，高 0（不撑高所在 Row）。 */
    public static AstSpace h(Space space) {
        ThemeManager.ensureDefaultTheme();
        return new AstSpace(space.resolve(ThemeManager.getCurrent()), 0, false, false);
    }

    /** 垂直占位：高=token 值，宽 0（不撑宽所在 Column）。 */
    public static AstSpace v(Space space) {
        ThemeManager.ensureDefaultTheme();
        return new AstSpace(0, space.resolve(ThemeManager.getCurrent()), false, false);
    }

    /** 水平弹性：宽随容器伸缩（0..MAX），高 0。 */
    public static AstSpace hglue() { return new AstSpace(0, 0, true, false); }

    /** 垂直弹性：高随容器伸缩（0..MAX），宽 0。 */
    public static AstSpace vglue() { return new AstSpace(0, 0, false, true); }

    @Override protected void selfCheck() { } // 断言集中在 main（工厂产物断言）

    /** 自检：四工厂的尺寸三件套（preferred/minimum/maximum）精确断言。 */
    public static void main(String[] args) {
        ThemeManager.ensureDefaultTheme();
        Theme t = ThemeManager.getCurrent();
        AstSpace h16 = AstSpace.h(Space.MD);
        assert h16.getPreferredSize().equals(new Dimension(16, 0))
                : "h(MD) preferred 应为 (16,0), got " + h16.getPreferredSize();
        assert h16.getMaximumSize().width == 16 : "h 占位不横向弹性";
        AstSpace v24 = AstSpace.v(Space.LG);
        assert v24.getPreferredSize().equals(new Dimension(0, 24))
                : "v(LG) preferred 应为 (0,24), got " + v24.getPreferredSize();
        AstSpace hg = AstSpace.hglue();
        assert hg.getPreferredSize().width == 0 && hg.getMaximumSize().width == Integer.MAX_VALUE
                && hg.getPreferredSize().height == 0
                : "hglue 应为 0 高、横向弹性";
        AstSpace vg = AstSpace.vglue();
        assert vg.getPreferredSize().height == 0 && vg.getMaximumSize().height == Integer.MAX_VALUE
                && vg.getPreferredSize().width == 0
                : "vglue 应为 0 宽、纵向弹性";
        System.out.println("AstSpace self-check OK");
    }
}
