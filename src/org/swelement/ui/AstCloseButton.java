package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 公共可点击关闭按钮：矢量 × 符号 + hover 颜色插值。
 * 设计变更（3e2f59f"优化关闭按钮大小"）：默认尺寸 24→20px；hover 圆形灰底绘制整体移除，
 * hover 反馈仅保留 × 颜色插值（color↔hoverColor）。
 * 所有可关闭组件（AstTag/AstAlert/AstInput/AstDialog 等）统一使用，替代"自绘 × + 坐标命中测试"。
 * 对比度：默认色取主题 textRegular（light #606266 对白底 ≈6.1:1，与旧硬编码逐位一致），
 * hover 色 light 保留历史 primary 深变体 0x1d6fb5、dark 派生 ensureContrast(primary, fillBlank, 4.5)（&gt;= 4.5:1）。
 * 禁用态：× 渲染为主题占位文字灰，不响应点击、不拦截父组件事件。
 *        禁用灰对比度低于 AA，但属于 WCAG 1.4.3 明确豁免的"disabled UI"场景，符合规范。
 */
public class AstCloseButton extends AstInteractiveComponent {
    // ---- mac 分支（isMacStyle=true；非 mac 逐像素零变化）----
    /** mac × 线宽：固定细线 1.2（非 mac 为 max(1.2, eff/16)，20px 时 1.25）。 */
    private static final float MAC_STROKE = 1.2f;
    /** mac hover 圆形灰底：rgba(0,0,0,0.08) → alpha 20（非 mac 约 6% 黑 = 16）。
     *  3e2f59f 起圆底绘制整体注释移除，常量保留备查；自检断言空白区 alpha==0 防止圆底回归。 */
    private static final int MAC_HOVER_BG_ALPHA = 20;

    private int size;
    private Color color;
    private Color hoverColor;
    private float alpha = 1f;
    private boolean interactive = true;
    private final List<ActionListener> listeners = new ArrayList<ActionListener>();

    /**
     * 使用默认尺寸（20px）构造关闭按钮。
     */
    public AstCloseButton() { this(20); }

    /**
     * 使用指定尺寸构造关闭按钮。
     *
     * @param size 按钮的宽度和高度（像素），必须为正数
     */
    public AstCloseButton(int size) {
        this.size = size;
        // S-1 token 化：默认墨在构造期从当前主题派生（此后仍可被宿主组件 setColor/setHoverColor 覆盖）。
        this.color = theme().getTextRegular();
        this.hoverColor = defaultHoverInk();
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // hover（进入/离开）由基类 AstInteractiveComponent.installInteractionListeners()
        // 统一驱动 HOVER 通道（start/stop 语义与 goTo(1/0) 等价），此处不再重复挂监听；
        // 只保留本组件特有的点击语义。
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { fireClicked(); }
        });
    }

    /**
     * 默认 hover 墨（S-1 token 化）：light 主题保留历史值 #1d6fb5（零变化硬约束——
     * 该值为 primary 深变体字面量，无逐位相等的派生 token；dark 下该色对深底仅 ~2.9:1，
     * 改派生 {@code ensureContrast(primary, fillBlank, 4.5)}（深色主题下向亮派生的浅变体）。
     * 宿主组件（AstTag/AstAlert 等）设置的颜色不受本默认值影响。
     */
    private Color defaultHoverInk() {
        if (!theme().isDark()) return new Color(0x1d6fb5);
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 注册关闭事件监听器。当用户点击关闭按钮时触发。
     *
     * @param l 要添加的监听器，不能为 null
     */
    public void addActionListener(ActionListener l) { listeners.add(l); }

    /**
     * 移除指定的关闭事件监听器。
     *
     * @param l 要移除的监听器
     */
    public void removeActionListener(ActionListener l) { listeners.remove(l); }

    /**
     * 移除全部已注册的关闭事件监听器。
     */
    public void removeAllActionListeners() { listeners.clear(); }

    /**
     * 获取当前已注册的全部关闭事件监听器。
     * 遵循 Swing 惯例，返回数组副本以便安全遍历和自检。
     *
     * @return 关闭事件监听器数组
     */
    public ActionListener[] getActionListeners() { return listeners.toArray(new ActionListener[0]); }

    /**
     * 设定唯一的关闭回调。先清空所有已有监听器，再注册新的。
     * 适用于 AstTabs/AstSelect 等组件的清空按钮场景。
     *
     * @param r 关闭时执行的回调，传 null 表示清除所有回调
     */
    public void setOnClose(Runnable r) {
        removeAllActionListeners();
        if (r != null) addActionListener(e -> r.run());
    }

    /**
     * 关闭按钮不是切换型控件：selected 状态无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 设置 × 符号的默认颜色。
     *
     * @param c 默认颜色，不能为 null
     */
    public void setColor(Color c) { this.color = c; repaint(); }

    /**
     * 设置鼠标悬停时 × 符号的颜色。
     *
     * @param c 悬停颜色，不能为 null
     */
    public void setHoverColor(Color c) { this.hoverColor = c; repaint(); }

    /**
     * 设置整体透明度，范围 0.0~1.0。供父组件淡入淡出动画驱动。
     *
     * @param a 透明度值，自动限制在 [0, 1] 范围内
     */
    public void setAlpha(float a) {
        this.alpha = Math.max(0f, Math.min(1f, a));
        repaint();
    }

    /**
     * 设置交互状态。false 时不响应点击且不拦截父组件鼠标事件（contains 返回 false）。
     *
     * @param b true 为可交互，false 为不可交互
     */
    public void setInteractive(boolean b) {
        this.interactive = b;
        if (!b) anim.goTo("hover", 0f);
        repaint();
    }

    /**
     * 查询当前是否处于可交互状态。
     *
     * @return true 表示可交互
     */
    public boolean isInteractive() { return interactive; }

    /**
     * 运行时调整按钮的设计尺寸（首选/最小尺寸），并触发重新布局。
     * 即使父容器拉伸，渲染仍以实际尺寸为准。
     *
     * @param s 按钮的宽度和高度（像素），必须为正数
     */
    public void setButtonSize(int s) {
        if (s <= 0) return;
        this.size = s;
        revalidate();
        repaint();
    }

    /**
     * 启用或禁用按钮。禁用时自动取消 hover 高亮。
     *
     * @param b true 为启用，false 为禁用
     */
    @Override
    public void setEnabled(boolean b) {
        super.setEnabled(b);
        if (!b) anim.goTo("hover", 0f); // 禁用时取消 hover 高亮
        repaint();
    }

    /**
     * 触发关闭事件，通知所有已注册的监听器。
     * 仅在可交互且启用状态下生效。
     */
    private void fireClicked() {
        if (!interactive || !isEnabled()) return;
        ActionEvent ev = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "close");
        for (ActionListener l : new ArrayList<ActionListener>(listeners)) l.actionPerformed(ev);
    }

    /**
     * 判断指定坐标是否命中按钮区域。禁用或不可交互时始终返回 false，
     * 避免鼠标事件被父组件捕获后仍触发关闭行为。
     *
     * @param x x 坐标
     * @param y y 坐标
     * @return true 表示命中
     */
    @Override
    public boolean contains(int x, int y) {
        return interactive && isEnabled() ? super.contains(x, y) : false;
    }

    /**
     * 返回首选尺寸，等于当前设定的按钮尺寸。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(size, size); }

    /**
     * 返回最小尺寸，与首选尺寸相同。
     *
     * @return 最小尺寸
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 绘制关闭按钮：绘制 × 符号（hover 仅做 × 颜色插值，圆形底色绘制已随 3e2f59f 移除）。
     * 启用态在默认色与 hover 色之间插值；禁用态使用主题占位灰色。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        float hover = anim.getProgress("hover");
        int a = Math.round(255 * alpha);
        if (a <= 0) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        boolean enabled = isEnabled();
        boolean mac = theme().isMacStyle();
//        if (enabled && hover > 0) { // hover 圆形底色淡入（mac 8% 黑 / 非 mac 约 6% 黑），禁用态不画
//            g2.setColor(new Color(0, 0, 0, Math.round((mac ? MAC_HOVER_BG_ALPHA : 16) * hover * alpha)));
//            g2.fillOval(0, 0, w - 1, h - 1);
//        }
        // × 颜色：启用态在 color↔hoverColor 间插值；禁用态用主题占位灰
        Color c = enabled ? lerp(color, hoverColor, hover) : theme().getTextPlaceholder();
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), a));
        // 字形以实际尺寸为准，绘制与布局解耦（父组件拉伸也不变形/不偏心）
        int eff = Math.min(w, h);
        float len = eff * 0.34f; // × 半臂长，约占盒子 1/3，留白克制
        float cx = w / 2f, cy = h / 2f;
        g2.setStroke(new BasicStroke(mac ? MAC_STROKE : Math.max(1.2f, eff / 16f)));
        g2.drawLine(Math.round(cx - len), Math.round(cy - len), Math.round(cx + len), Math.round(cy + len));
        g2.drawLine(Math.round(cx - len), Math.round(cy + len), Math.round(cx + len), Math.round(cy - len));
        g2.dispose();
    }

    /**
     * 统计图像 alpha 通道总覆盖（≈绘制墨量，抗锯齿按比例计入）。
     * 用于 × 线宽的面积级断言（线宽 1.2 vs 1.5 → 覆盖差约 20%）。
     *
     * @param img 离屏渲染结果
     * @return alpha 通道总和（0~255×像素数）
     */
    private static int inkCoverage(BufferedImage img) {
        int sum = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                sum += (img.getRGB(x, y) >>> 24); // 3e2f59f 误改为 >>>20（混入蓝色通道），随断言同步修正
        return sum;
    }

    /**
     * 自检方法：验证按钮的尺寸、点击事件、交互状态、透明度、禁用态绘制等功能。
     */
    @Override
    protected void selfCheck() {
        AstCloseButton cb = this;
        Dimension pd = cb.getPreferredSize();
        assert pd.width == 20 && pd.height == 20 : "default 20x20, got " + pd;
        AstCloseButton cb2 = new AstCloseButton(18);
        assert cb2.getPreferredSize().width == 18 : "custom size 18";

        // 点击触发监听
        final int[] fired = {0};
        cb.addActionListener(e -> fired[0]++);
        cb.addMouseListener(new MouseAdapter() {});
        cb.setSize(20, 20);
        cb.dispatchEvent(new MouseEvent(cb, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 12, 12, 1, false));
        assert fired[0] == 1 : "click should fire listener, fired=" + fired[0];

        // setInteractive(false)：contains false + 点击不触发
        cb.setInteractive(false);
        assert !cb.contains(12, 12) : "non-interactive contains must be false";
        cb.dispatchEvent(new MouseEvent(cb, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 12, 12, 1, false));
        assert fired[0] == 1 : "non-interactive click must not fire";
        cb.setInteractive(true);
        assert cb.contains(12, 12) : "interactive contains true";

        // setAlpha 边界
        cb.setAlpha(2f); assert true; // 不抛异常即通过（内部 clamp）
        cb.setAlpha(-1f);

        // 对比度：默认墨/hover 墨对页面底 fillBlank（S-1 token 化后对绘制实际使用的色断言）
        assertContrast(cb.color, theme().getFillBlank(), "AstCloseButton default on fillBlank");
        assertContrast(cb.hoverColor, theme().getFillBlank(), "AstCloseButton hover on fillBlank");
        // light 零变化证据：默认墨 == textRegular（light #606266 与旧硬编码一致）、hover 墨保留历史 #1d6fb5
        String savedCbTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            AstCloseButton cbLight = new AstCloseButton();
            assert cbLight.color.getRGB() == theme().getTextRegular().getRGB()
                    && cbLight.color.getRGB() == new Color(0x606266).getRGB()
                    : "light 默认墨必须等于旧硬编码 #606266（textRegular 直替）, got " + cbLight.color;
            assert cbLight.hoverColor.getRGB() == new Color(0x1d6fb5).getRGB()
                    : "light hover 墨必须保留历史值 #1d6fb5（零变化）, got " + cbLight.hoverColor;
            // dark：默认墨 == textRegular（浅色）；hover 墨派生且 ≥4.5:1
            for (String tn : new String[]{"element-dark", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstCloseButton cbDark = new AstCloseButton();
                assert cbDark.color.getRGB() == theme().getTextRegular().getRGB()
                        : tn + " 默认墨应为 textRegular 派生, got " + cbDark.color;
                assert org.swelement.core.ElementTheme.luminance(cbDark.color) > 0.5f
                        : tn + " 默认墨应为浅色墨, got " + cbDark.color;
                assertContrast(cbDark.hoverColor, theme().getFillBlank(), tn + " hover 墨 on fillBlank");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbTheme);
        }
        assert savedCbTheme.equals(theme().getName()) : "CloseButton 主题矩阵后现场应恢复";

        // --- 新增：setButtonSize / 移除监听 / setOnClose / 禁用灰化 ---
        AstCloseButton sz = new AstCloseButton(20);
        sz.setButtonSize(18);
        assert sz.getPreferredSize().width == 18 : "setButtonSize(18) updates preferred size";

        final int[] f2 = {0};
        AstCloseButton rl = new AstCloseButton();
        rl.setSize(20, 20);
        ActionListener a1 = e -> f2[0]++;
        ActionListener a2 = e -> f2[0]++;
        rl.addActionListener(a1);
        rl.addActionListener(a2);
        assert rl.getActionListeners().length == 2 : "two listeners registered, got " + rl.getActionListeners().length;
        rl.removeActionListener(a1);
        assert rl.getActionListeners().length == 1 : "after remove one, got " + rl.getActionListeners().length;
        rl.dispatchEvent(new MouseEvent(rl, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 12, 12, 1, false));
        assert f2[0] == 1 : "only remaining listener fires, fired=" + f2[0];

        final int[] f3 = {0};
        rl.setOnClose(() -> f3[0]++);
        assert rl.getActionListeners().length == 1 : "setOnClose replaces listeners, got " + rl.getActionListeners().length;
        rl.dispatchEvent(new MouseEvent(rl, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 12, 12, 1, false));
        assert f3[0] == 1 : "setOnClose callback fires, fired=" + f3[0];

        // 禁用灰化：contains false + 点击不触发 + 中心像素为禁用灰
        final int[] f4 = {0};
        AstCloseButton dis = new AstCloseButton();
        dis.setSize(20, 20);
        dis.addActionListener(e -> f4[0]++);
        dis.setEnabled(false);
        assert !dis.contains(12, 12) : "disabled contains must be false";
        dis.dispatchEvent(new MouseEvent(dis, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 12, 12, 1, false));
        assert f4[0] == 0 : "disabled click must not fire";
        dis.setEnabled(true);
        assert dis.contains(12, 12) : "re-enabled contains true";
        // 禁用态绘制（离屏）不抛异常，且 × 中心为禁用灰 ~0xC0C4CC
        BufferedImage bi = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        dis.setEnabled(false);
        dis.setAlpha(1f);
        dis.paint(gx);
        gx.dispose();
        int px = bi.getRGB(12, 12);
        int r = (px >> 16) & 0xFF, gg = (px >> 8) & 0xFF, bb = px & 0xFF;
        assert Math.abs(r - 0xC0) <= 10 && Math.abs(gg - 0xC4) <= 10 && Math.abs(bb - 0xCC) <= 10
                : "disabled × should be gray ~0xC0C4CC, got rgb=" + r + "," + gg + "," + bb;

        // 拉伸渲染（布局解耦）不抛异常
        AstCloseButton stretch = new AstCloseButton(16);
        stretch.setSize(40, 40);
        Graphics2D sg = bi.createGraphics();
        stretch.paint(sg);
        sg.dispose();

        assertKeyboardAccessible(this, "AstCloseButton");

        // ---- hover 回归：基类统一接管（组件内重复的 mouseEntered/Exited 已删除）----
        // 断言确定性：临时关闭全局动画 → go/playTo 直接落终值，无需等时钟（同 HoverFadeBehavior 自检）。
        // 注：非交互态经 contains()==false 不参与命中测试，基类无 interactive 守卫不影响可达路径。
        boolean animPrev = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            AstCloseButton hb = new AstCloseButton(20);
            hb.setSize(20, 20);
            hb.dispatchEvent(new MouseEvent(hb, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 12, 12, 0, false));
            assert hb.anim.getProgress("hover") == 1f
                    : "MOUSE_ENTERED 应驱动 hover=1（基类接管），got " + hb.anim.getProgress("hover");
            hb.dispatchEvent(new MouseEvent(hb, MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, 12, 12, 0, false));
            assert hb.anim.getProgress("hover") == 0f
                    : "MOUSE_EXITED 应回落 hover=0，got " + hb.anim.getProgress("hover");
            hb.setEnabled(false);
            hb.dispatchEvent(new MouseEvent(hb, MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 12, 12, 0, false));
            assert hb.anim.getProgress("hover") == 0f
                    : "禁用时 enter 不应驱动 hover，got " + hb.anim.getProgress("hover");
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animPrev);
        }

        // ---- hover 视觉（3e2f59f 设计变更申报）：hover 圆形灰底绘制已整体移除，反馈仅剩 × 颜色插值 ----
        // 断言口径（均为 20px 默认尺寸）：
        //   a) hover=1 渲染时空白采样点 (2,10) alpha==0 —— 该点位于原圆底（椭圆 0,0~19,19）覆盖范围内、
        //      又远离 × 笔画，若圆底绘制回归（fillOval）此处立即非 0，断言失败；
        //   b) × 中心 (10,10) 颜色：hover=0 ≈ color(0x606266)、hover=1 ≈ hoverColor(0x1d6fb5) —— 插值仍生效。
        // 注：24px 时代的底色采样点 (6,12) 在 20px 下已落入反对角线 × 的抗锯齿边缘（实测 alpha≈99），
        //     无法再作空白区采样，故更换为 (2,10)。
        AstCloseButton hOff = new AstCloseButton(20);
        hOff.setSize(20, 20);
        BufferedImage imgOff = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gOff = imgOff.createGraphics();
        try { hOff.paint(gOff); } finally { gOff.dispose(); }
        assert (imgOff.getRGB(2, 10) >>> 24) == 0 : "hover=0 时空白采样区不应有墨";
        int cOff = imgOff.getRGB(10, 10);
        assert Math.abs(((cOff >> 16) & 0xFF) - hOff.color.getRed()) <= 10
                && Math.abs(((cOff >> 8) & 0xFF) - hOff.color.getGreen()) <= 10
                && Math.abs((cOff & 0xFF) - hOff.color.getBlue()) <= 10
                : "hover=0 时 × 中心应为默认墨 " + hOff.color + "，got " + Integer.toHexString(cOff);

        AstCloseButton hOn = new AstCloseButton(20);
        hOn.setSize(20, 20);
        hOn.anim.setProgress("hover", 1f);
        BufferedImage imgOn = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gOn = imgOn.createGraphics();
        try { hOn.paint(gOn); } finally { gOn.dispose(); }
        assert (imgOn.getRGB(2, 10) >>> 24) == 0
                : "hover 时不应绘制圆形底色（3e2f59f 已移除），(2,10) alpha=" + (imgOn.getRGB(2, 10) >>> 24);
        int cOn = imgOn.getRGB(10, 10);
        assert Math.abs(((cOn >> 16) & 0xFF) - hOn.hoverColor.getRed()) <= 10
                && Math.abs(((cOn >> 8) & 0xFF) - hOn.hoverColor.getGreen()) <= 10
                && Math.abs((cOn & 0xFF) - hOn.hoverColor.getBlue()) <= 10
                : "hover=1 时 × 中心应为 hoverColor " + hOn.hoverColor + "（颜色插值保留），got " + Integer.toHexString(cOn);

        // ---- mac 分支（element-mac）：× 线宽 1.2（细于非 mac 20px 档的 max(1.2, 20/16)=1.25）、无 hover 圆底 ----
        String savedMacTheme = theme().getName();
        try {
            // 非 mac 基线：无 hover（仅 ×）的总覆盖面积（alpha 通道累计，抗锯齿按比例计入）
            AstCloseButton base0 = new AstCloseButton(20);
            base0.setSize(20, 20);
            BufferedImage bimg0 = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
            Graphics2D bg0 = bimg0.createGraphics();
            try { base0.paint(bg0); } finally { bg0.dispose(); }
            int baseInk = inkCoverage(bimg0);

            org.swelement.core.theme.ThemeManager.setCurrent("element-mac");
            assert theme().isMacStyle() : "should switch to element-mac";
            // 线宽 1.2 vs 非 mac 1.25：覆盖差约 4%（实测 macInk=12528 / baseInk=13000 ≈ 0.96）。
            // 24px 时代的 0.8 倍口径（macInk*10 < baseInk*9）在 20px 下不再成立（1.2/1.25≈0.96），
            // 改为严格更小：mac 误用非 mac 尺寸比例公式或更粗线宽时即失败。
            AstCloseButton mcb0 = new AstCloseButton(20);
            mcb0.setSize(20, 20);
            BufferedImage mimg0 = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
            Graphics2D mg0 = mimg0.createGraphics();
            try { mcb0.paint(mg0); } finally { mg0.dispose(); }
            int macInk = inkCoverage(mimg0);
            assert macInk < baseInk
                    : "mac × 线宽应细于非 mac（1.2 vs 1.25），macInk=" + macInk + " baseInk=" + baseInk;
            // hover 圆形灰底已随 3e2f59f 移除：mac hover=1 同样只允许 × 墨，空白区必须为 0
            AstCloseButton mcbH = new AstCloseButton(20);
            mcbH.setSize(20, 20);
            mcbH.anim.setProgress("hover", 1f);
            BufferedImage mimgH = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
            Graphics2D mgH = mimgH.createGraphics();
            try { mcbH.paint(mgH); } finally { mgH.dispose(); }
            assert (mimgH.getRGB(2, 10) >>> 24) == 0
                    : "mac hover 不应绘制圆形底色（3e2f59f 已移除），(2,10) alpha=" + (mimgH.getRGB(2, 10) >>> 24);
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMacTheme);
        }
        assert savedMacTheme.equals(theme().getName()) : "mac 自检应恢复原主题现场";

        System.out.println("AstCloseButton self-check OK");
    }

    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstCloseButton().selfCheck();
    }
}
