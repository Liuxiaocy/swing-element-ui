package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * 主题安全的通用面板 —— 裸 Swing 组件接入 Ast* 体系的适配桥（spec §6.5）。
 * <p>裸 JPanel 不透明、用 L&amp;F 默认背景，暗色主题下是亮色补丁；Ast* 全家在基类
 * setOpaque(false) 并注册 ThemeManager 监听。本组件把第三方/JDK 组件包一层即获得正确主题行为。
 *
 * 用法：
 *   AstPanel p = new AstPanel();          // 透明分组（默认）：不绘制背景
 *   AstPanel card = new AstPanel(true);   // 面板模式：fillBlank 底+borderBase 边+主题圆角
 *   p.setPadding(Space.MD);               // 四边 16px 内边距（token 化 EmptyBorder）
 */
public class AstPanel extends AstContainerComponent {
    /** 是否绘制面板外观（透明模式零绘制）。 */
    private final boolean bordered;

    /**
     * 透明分组模式（默认，FlowLayout 与 JPanel 认知一致）："主题安全的 JPanel"。
     * <p>间距 S1：默认 FlowLayout() 的 5px 隐式间距 → (CENTER, sm, sm)=8/8（token 源；
     * this(...) 实参不可引用实例 theme()，走静态 ThemeManager 同一 token）。</p>
     */
    public AstPanel() { this(new FlowLayout(FlowLayout.CENTER,
            org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm(),
            org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm()), false); }

    /** 透明分组模式，指定布局管理器。 */
    public AstPanel(LayoutManager lm) { this(lm, false); }

    /** 面板模式：绘制基类 paintContainer（fillBlank 底 + borderBase 边 + 主题圆角）。间距 S1：默认间距同无参档 (sm, sm)。 */
    public AstPanel(boolean bordered) { this(new FlowLayout(FlowLayout.CENTER,
            org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm(),
            org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm()), bordered); }

    private AstPanel(LayoutManager lm, boolean bordered) {
        setLayout(lm);
        this.bordered = bordered;
        setOpaque(false);
    }

    /** 四边统一内边距（token 化 EmptyBorder，替代手写像素）。 */
    public void setPadding(Space space) {
        int p = space.resolve(theme());
        setBorder(BorderFactory.createEmptyBorder(p, p, p, p));
    }

    @Override protected void paintComponent(Graphics g) {
        if (!bordered) return; // 透明模式零绘制：背景由父级决定
        super.paintComponent(g);
        Graphics2D g2 = createGraphics(g);
        paintContainer(g2);    // 基类能力：fillBlank 底 + borderBase 边 + 主题圆角
        g2.dispose();
    }

    @Override protected void selfCheck() {
        // 透明模式：中心像素必须完全透明（不绘制任何背景）
        AstPanel t = new AstPanel(new BorderLayout());
        t.setSize(300, 200);
        BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { t.paint(gg); } finally { gg.dispose(); }
        int center = img.getRGB(150, 100);
        assert (center >>> 24) == 0
                : "透明模式中心像素应全透明, got " + Integer.toHexString(center);
        // setPadding：Insets 四边=token
        t.setPadding(Space.MD);
        assert t.getInsets().top == 16 && t.getInsets().left == 16
                && t.getInsets().bottom == 16 && t.getInsets().right == 16
                : "setPadding(MD) 四边应为 16, got " + t.getInsets();
        // 面板模式：中心像素=fillBlank（基类 paintContainer 填充）
        AstPanel b = new AstPanel(true);
        b.setSize(300, 200);
        BufferedImage img2 = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg2 = img2.createGraphics();
        try { b.paint(gg2); } finally { gg2.dispose(); }
        int c2 = img2.getRGB(150, 100);
        assert c2 == theme().getFillBlank().getRGB()
                : "面板模式中心像素应为 fillBlank, got " + Integer.toHexString(c2)
                  + " 期望 " + Integer.toHexString(theme().getFillBlank().getRGB());
        System.out.println("AstPanel self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstPanel(false).selfCheck(); }
}
