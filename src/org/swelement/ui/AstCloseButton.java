package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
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
    /** M3-14：JComponent 默认 getAccessibleContext() 为 null，惰性创建（AstWizard B4 口径）。 */
    @Override public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {};
        return accessibleContext;
    }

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
        getAccessibleContext().setAccessibleName(
                org.swelement.framework.util.AstMessages.get("a11y.close"));   // M3-14 无障碍基础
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
     * 默认 hover 墨：整体迁 map token {@link org.swelement.core.theme.Theme#getPrimaryTextDeep}——
     * light=#1d6fb5 历史字面值（零变化硬约束，与原实现逐位一致）；dark 下原字面值对深底
     * 仅 ~2.9:1，派生 {@code ensureContrast(primary, fillBlank, 4.5)}（深色主题下向亮派生的
     * 浅变体）。宿主组件（AstTag/AstAlert 等）设置的颜色不受本默认值影响。
     */
    private Color defaultHoverInk() {
        return theme().getPrimaryTextDeep();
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
     * 键盘激活派发（W11-T2 键盘可达性）：Space/Enter 经基类
     * {@code ACTION_ACTIVATE → doClick → performAction → onActionPerformed} 通道到达本钩子，
     * 与鼠标按下路径（mousePressed → fireClicked）同源分发——键盘激活不再无响应。
     * <p>fireClicked 自带 interactive/enabled 守卫：不可交互或禁用时 no-op
     * （doClick 层的 {@code !isEnabled()} 早退为此处的双保险）。</p>
     */
    @Override
    protected void onActionPerformed() { fireClicked(); }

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
        // × 颜色：启用态在 color↔hoverColor 间插值；禁用态取主题禁用令牌（批次二 · 6）
        Color c = enabled ? lerp(color, hoverColor, hover) : theme().getTextDisabled();
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), a));
        // 2026-11-30 审计挂账清偿：× 字形统一走 AstIcon.CLOSE 单一语言（原自绘 1.2px/臂 0.34
        // 与 AstIcon.CLOSE 1.875px/臂 0.5 双语言并存）——以 0.72 盒宽居中绘制，臂长观感与旧版
        // 相近（0.45×0.72≈0.32）但描边/比例与库内 CLOSE 图标一致
        int eff = Math.min(w, h);
        int glyph = Math.min(64, Math.max(12, Math.round(eff * 0.72f)));   // AstIcon 合法域 [12,64]，上下限都钳
        float cx = w / 2f, cy = h / 2f;
        Graphics2D gg = (Graphics2D) g2.create();
        gg.translate(Math.round(cx - glyph / 2f), Math.round(cy - glyph / 2f));
        AstIcon.paintIcon(gg, AstIcon.Type.CLOSE,
                new Color(c.getRed(), c.getGreen(), c.getBlue(), a), glyph, 0f);
        gg.dispose();
        g2.dispose();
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
            for (String tn : new String[]{"element-dark"}) {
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
        // 禁用态绘制（离屏）不抛异常，且 × 中心命中当前主题 textDisabled 令牌（批次二 · 6）
        BufferedImage bi = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        dis.setEnabled(false);
        dis.setAlpha(1f);
        dis.paint(gx);
        gx.dispose();
        int px = bi.getRGB(12, 12);
        int r = (px >> 16) & 0xFF, gg = (px >> 8) & 0xFF, bb = px & 0xFF;
        Color want = theme().getTextDisabled();
        assert Math.abs(r - want.getRed()) <= 10 && Math.abs(gg - want.getGreen()) <= 10
                && Math.abs(bb - want.getBlue()) <= 10
                : "disabled × should match textDisabled " + want + ", got rgb=" + r + "," + gg + "," + bb;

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

        // ---- W11-T2 键盘激活派发钉（Ruling-4：本机 Robot 合成输入被反作弊钩子吞，
        //      一律走 dispatchEvent 直派先例——AstSelect selfCheck MouseEvent 直派同款，此为 KeyEvent 版：
        //      真窗 + requestFocusInWindow + 组件直派 KEY_PRESSED → 基类 ACTION_ACTIVATE 绑定 →
        //      doClick → performAction → onActionPerformed 钩子 → fireClicked）----
        final Throwable[] kbdErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (GraphicsEnvironment.isHeadless()) return;
                final JFrame[] kf = {null};
                try {
                    AstCloseButton kb = new AstCloseButton(20);
                    final int[] kFired = {0};
                    kb.addActionListener(e -> kFired[0]++);
                    JFrame f = new JFrame("AstCloseButton KBD SC");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    f.getContentPane().setLayout(new FlowLayout());
                    f.getContentPane().add(kb);
                    f.pack();
                    f.setVisible(true);
                    kf[0] = f;
                    kb.requestFocusInWindow();
                    AwaitUtil.edtAwait(() -> kb.isFocusOwner(), 3000, "CloseButton 键盘钉前置：应获焦点");
                    kb.dispatchEvent(new KeyEvent(kb, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                    assert kFired[0] == 1
                            : "[KEYBOARD FAIL AstCloseButton] SPACE 应经基类钩子派发 fireClicked, fired=" + kFired[0];
                    kb.dispatchEvent(new KeyEvent(kb, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                    assert kFired[0] == 2
                            : "[KEYBOARD FAIL AstCloseButton] ENTER 应经基类钩子派发 fireClicked, fired=" + kFired[0];
                    kb.setEnabled(false);
                    kb.dispatchEvent(new KeyEvent(kb, KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                    assert kFired[0] == 2
                            : "[KEYBOARD FAIL AstCloseButton] 禁用态键盘激活不得派发, fired=" + kFired[0];
                    kb.setEnabled(true);
                } finally {
                    if (kf[0] != null) kf[0].dispose();
                }
            }});
        } catch (Throwable t) { kbdErr[0] = t; }
        if (kbdErr[0] != null) throw new RuntimeException(kbdErr[0]);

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
