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
import java.util.ArrayList;
import java.util.List;

/**
 * 悬浮按钮（批四十六，AntD FloatButton 对齐）——悬浮于内容之上的圆形快捷动作钮：
 * 40px 圆形底（primary 填充）+ 白色图标（{@link AstIcon} 复用），hover 微放大 +
 * 影深动画；固定于宿主容器的角位（默认右下，四角可配）。回到顶部 / 快捷报工 /
 * 新建工单等全局动作。
 * <p>
 * <b>形态</b>：非模态锚定件——加入任意容器后按 {@link #setCorner(Corner)} 与边距
 * 独立定位（Absolute 布局由宿主承担：本件只负责画与交互，不劫持宿主布局——V1
 * 申报：以 {@code getPreferredSize()} 52×52（40 圆底 + 四周 6px hover 放大与投影
 * 余量）参与宿主布局，角位吸附需要宿主给
 * Absolute 定位或 JLayer 层；demo 给出右下角定位实例）。
 * <p>
 * <b>视觉</b>：圆底 primary（hover 派生加亮）+ 图标白（对 primary 的对比度经
 * {@code ElementTheme.ensureContrast} 既有口径保证——图标为字形非文本）；hover
 * 放大 1.0→1.08 + 影深（animBase 通道，全局禁用直落终值）。
 * <p>
 * 用法：
 * <pre>
 *   AstFloatButton top = new AstFloatButton(AstIcon.Type.CARET_UP, "回到顶部");
 *   top.addActionListener(e -&gt; scrollPane.getVerticalScrollBar().setValue(0));
 *   layeredPane.add(top, Integer.valueOf(100));   // 悬浮层
 * </pre>
 * <p>
 * V1 边界：单钮（无成组 FloatGroup / 气泡菜单展开——V2）；无拖拽换位；无
 * tooltip 悬浮卡（title 提示走原生 tooltip）。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstFloatButton extends AstInteractiveComponent {

    /** 角位。 */
    public enum Corner { BOTTOM_RIGHT, BOTTOM_LEFT, TOP_RIGHT, TOP_LEFT }

    /** 直径（px）。 */
    private static final int D = 40;
    /** 四周余量（px）：hover 放大 ×1.08（每侧 ~1.6）+ 投影偏移（+2/+3）+ AA 边——
     *  组件无余量则放大圆与投影被自身 bounds 截断（demo 实证四边被裁）。 */
    private static final int PAD = 6;
    /** 图标型。 */
    private AstIcon.Type icon;
    /** 原生 tooltip。 */
    private final String tooltip;
    /** 角位（视觉语义申报——定位归宿主）。 */
    private Corner corner = Corner.BOTTOM_RIGHT;
    /** 监听器。 */
    private final List<ActionListener> listeners = new ArrayList<ActionListener>();
    /** hover 缩放进度（0..1）。 */
    private float hoverT;

    /**
     * 构造悬浮钮。
     *
     * @param icon    图标型，null 抛 IllegalArgumentException
     * @param tooltip 原生 tooltip（可 null）
     */
    public AstFloatButton(AstIcon.Type icon, String tooltip) {
        if (icon == null) throw new IllegalArgumentException("icon must not be null");
        this.icon = icon;
        this.tooltip = tooltip;
        if (tooltip != null && !tooltip.trim().isEmpty()) setToolTipText(tooltip);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        anim.register("hover", theme().getAnimBase(), Easing::easeOut);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                anim.goTo("hover", 1f);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                anim.goTo("hover", 0f);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                fireClicked();
            }
        });
    }

    // ==================== 属性 API ====================

    /**
     * 换图标。
     *
     * @param i 图标型，null 抛 IllegalArgumentException
     */
    public void setIcon(AstIcon.Type i) {
        if (i == null) throw new IllegalArgumentException("icon must not be null");
        if (i == icon) return;
        this.icon = i;
        repaint();
    }

    /** @return 图标型 */
    public AstIcon.Type getIcon() { return icon; }

    /** @return tooltip（构造入参，可能 null） */
    public String getTooltip() { return tooltip; }

    /**
     * 角位（视觉语义；实际定位由宿主布局承担）。
     *
     * @param c 角位，null 抛 IllegalArgumentException
     */
    public void setCorner(Corner c) {
        if (c == null) throw new IllegalArgumentException("corner must not be null");
        if (c == corner) return;
        this.corner = c;
        repaint();
    }

    /** @return 角位 */
    public Corner getCorner() { return corner; }

    /**
     * 注册点击监听（幂等去重）。
     *
     * @param l 监听器，null 抛 IllegalArgumentException
     */
    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        if (!listeners.contains(l)) listeners.add(l);
    }

    /**
     * 注销监听。
     *
     * @param l 监听器
     */
    public void removeActionListener(ActionListener l) {
        listeners.remove(l);
    }

    /** 点击触发（监听器快照遍历）。 */
    private void fireClicked() {
        for (ActionListener l : new ArrayList<ActionListener>(listeners)) {
            l.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "click"));
        }
    }

    /**
     * 键盘激活派发（W11-T2 键盘可达性）：Space/Enter 经基类
     * {@code ACTION_ACTIVATE → doClick → performAction → onActionPerformed} 通道到达本钩子，
     * 与鼠标点击路径（mouseClicked → fireClicked）同源分发。
     * <p>fireClicked 本身无守卫（鼠标路径依赖基类监听层的 isEnabled 守卫），故此处显式加
     * isEnabled 守卫——禁用态键盘激活 no-op（doClick 层的 {@code !isEnabled()} 早退为双保险）。
     * 子类（AstBacktop）经构造注册的 ActionListener 同通道受益。</p>
     */
    @Override
    protected void onActionPerformed() {
        if (!isEnabled()) return;
        fireClicked();
    }

    /** M3-14：惰性 AccessibleJComponent + 语义名 = tooltip。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() { };
            accessibleContext.setAccessibleName(tooltip != null ? tooltip : icon.name());
        }
        return accessibleContext;
    }

    // ==================== 尺寸与绘制 ====================

    /** 首选尺寸：52×52（40 圆底 + 四周 6px 余量）。 */
    @Override
    public Dimension getPreferredSize() { return new Dimension(D + 2 * PAD, D + 2 * PAD); }

    /** 绘制：圆形 primary 底（hover 加亮 + 放大 + 影）+ 白色图标。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            hoverT = anim.getProgress("hover");
            float scale = 1f + 0.08f * hoverT;
            int d = Math.round(D * scale);
            int cx = getWidth() / 2, cy = getHeight() / 2;
            int half = d / 2;
            // 影（hover 加深）
            g2.setColor(new Color(0, 0, 0, Math.round(40 + 50 * hoverT)));
            g2.fillOval(cx - half + 2, cy - half + 3, d, d);
            // 圆底：primary 派生 ink（Wave3 ⑥ N3，solidTypeBg 式：白图标 ≥4.5——生 primary
            // #409EFF 配白图标仅 2.78:1 双主题不达标）→ hover 加亮（RGB 各向白拉 12%×hoverT，
            // 末态白图标仍 ≥3:1）。
            Color base = solidBaseInk();
            Color fill = new Color(
                    lerp(base.getRed(), 255, 0.12f * hoverT),
                    lerp(base.getGreen(), 255, 0.12f * hoverT),
                    lerp(base.getBlue(), 255, 0.12f * hoverT));
            g2.setColor(fill);
            g2.fillOval(cx - half, cy - half, d, d);
            // 图标白（对派生底 ≥4.5 常态 / ≥3.0 hover 末态，selfCheck 断言）。
            // paintIcon 画在图形原点——先平移到圆心减半尺寸（此前画在 (0,0) 偏左上）。
            g2.setColor(Color.WHITE);
            int s = d - 12;
            g2.translate(cx - s / 2, cy - s / 2);
            AstIcon.paintIcon(g2, icon, Color.WHITE, s, 0f);
        } finally {
            g2.dispose();
        }
    }

    private static int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    /**
     * 圆底实心 ink（Wave3 ⑥ N3）：primary 派生到白图标 ≥4.5:1（solidTypeBg 式，
     * AstButton/AstCheckbox.checkedInk 同款先例）；hover 向白 12% 提亮末态仍 ≥3:1。
     */
    private Color solidBaseInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), Color.WHITE, 4.5f);
    }

    // ==================== 自检 ====================

    /**
     * 自检（批四十六建、批六十七修居中/余量）：构造/参数 IAE / 首选尺寸 52×52 / 角位语义 /
     * 监听注册去重与注销 / 点击触发 / tooltip 联动 / 双主题渲染烟雾（primary 圆底像素 +
     * 白图标像素存在 + 图标中心=圆心 ±2px + hover 满态放大圆全在 bounds 内不截断）。
     * EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstFloatButton self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① IAE 家族 ----
        threw = false;
        try { new AstFloatButton(null, "t"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 图标应 IAE";
        AstFloatButton fb = new AstFloatButton(AstIcon.Type.CARET_UP, "回到顶部");
        threw = false;
        try { fb.setIcon(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setIcon(null) 应 IAE";
        threw = false;
        try { fb.setCorner(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCorner(null) 应 IAE";
        threw = false;
        try { fb.addActionListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 监听应 IAE";

        // ---- ② 基础属性 ----
        assert fb.getIcon() == AstIcon.Type.CARET_UP && "回到顶部".equals(fb.getTooltip()) : "基础访问器";
        assert fb.getPreferredSize().equals(new Dimension(52, 52))
                : "首选 52×52（40 圆底 + 四周 6px 余量）";
        assert fb.getCorner() == Corner.BOTTOM_RIGHT : "默认右下";
        fb.setCorner(Corner.TOP_LEFT);
        assert fb.getCorner() == Corner.TOP_LEFT : "换角位";
        fb.setIcon(AstIcon.Type.PLUS);
        assert fb.getIcon() == AstIcon.Type.PLUS : "换图标";
        assert "回到顶部".equals(fb.getToolTipText()) : "原生 tooltip 联动";

        // ---- ③ 监听：注册去重 / 点击触发 / 注销 ----
        final int[] fired = {0};
        ActionListener l = new ActionListener() {
            public void actionPerformed(ActionEvent e) { fired[0]++; }
        };
        fb.addActionListener(l);
        fb.addActionListener(l);   // 重复注册幂等去重
        fb.fireClickedForTest();
        assert fired[0] == 1 : "注册去重后单次点击恰一次回调, got " + fired[0];
        fb.removeActionListener(l);
        fb.fireClickedForTest();
        assert fired[0] == 1 : "注销后不再回调";

        // ---- ④ 双主题渲染烟雾 + 图标居中 + hover 满态不截断 ----
        String savedTheme = theme().getName();
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);   // hover 直落终态可测
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstFloatButton probe = new AstFloatButton(AstIcon.Type.CARET_UP, "top");
                probe.setSize(probe.getPreferredSize());
                int[] bbox = renderCircleBbox(probe, 0f);   // {minX,minY,maxX,maxY,primaryPx,whiteMinX,whiteMinY,whiteMaxX,whiteMaxY}
                Color p = theme().getPrimary();
                assert bbox[4] > 300 : tn + " primary 圆底像素, got " + bbox[4];
                // Wave3 ⑥ N3（1.4.11）：圆底=白图标 ≥4.5 派生 ink；hover 向白 12% 末态白图标 ≥3.0
                assertContrast(Color.WHITE, probe.solidBaseInk(), tn + " FloatButton 白图标 on 圆底");
                Color hoverFill = new Color(
                        lerp(probe.solidBaseInk().getRed(), 255, 0.12f),
                        lerp(probe.solidBaseInk().getGreen(), 255, 0.12f),
                        lerp(probe.solidBaseInk().getBlue(), 255, 0.12f));
                assertContrast(Color.WHITE, hoverFill, tn + " FloatButton 白图标 on hover 圆底 (1.4.11)", 3.0f);
                assertContrast(probe.solidBaseInk(), theme().getFillBlank(),
                        tn + " FloatButton 圆底 on 页面底 (1.4.11)", 3.0f);
                // 图标居中回归：白图标 bbox 中心 == 圆底 bbox 中心（±2px）
                int wcX = (bbox[5] + bbox[7]) / 2, wcY = (bbox[6] + bbox[8]) / 2;
                int pcX = (bbox[0] + bbox[2]) / 2, pcY = (bbox[1] + bbox[3]) / 2;
                assert Math.abs(wcX - pcX) <= 2 && Math.abs(wcY - pcY) <= 2
                        : tn + " 图标应居中: icon(" + wcX + "," + wcY + ") vs circle(" + pcX + "," + pcY + ")";
                // hover 满态（×1.08 放大 + 投影）全部落在组件 bounds 内——不截断
                int[] hb = renderCircleBbox(probe, 1f);
                assert hb[0] >= 1 && hb[1] >= 1 && hb[2] <= 50 && hb[3] <= 50
                        : tn + " hover 满态圆底应在 bounds 内, bbox=" + hb[0] + "," + hb[1] + "," + hb[2] + "," + hb[3];
                assert hb[2] - hb[0] >= 41 && hb[3] - hb[1] >= 41
                        : tn + " hover 放大圆应有 ~43px 宽, got " + (hb[2] - hb[0]) + "x" + (hb[3] - hb[1]);
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";

        // ---- ⑤ W11-T2 键盘激活派发钉（Ruling-4 dispatchEvent 直派形态：真窗 + 焦点 +
        //      KEY_PRESSED 直派 → 基类 ACTION_ACTIVATE → doClick → onActionPerformed 钩子 →
        //      fireClicked；禁用态守卫（isEnabled）下不得派发）----
        if (!GraphicsEnvironment.isHeadless()) {
            final JFrame[] kf = {null};
            try {
                JFrame f = new JFrame("AstFloatButton KBD SC");
                f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                f.getContentPane().setLayout(new FlowLayout());
                AstFloatButton kfb = new AstFloatButton(AstIcon.Type.CARET_UP, "键盘");
                final int[] kFired = {0};
                kfb.addActionListener(e -> kFired[0]++);
                f.getContentPane().add(kfb);
                f.pack();
                f.setVisible(true);
                kf[0] = f;
                kfb.requestFocusInWindow();
                AwaitUtil.edtAwait(() -> kfb.isFocusOwner(), 3000, "FloatButton 键盘钉前置：应获焦点");
                kfb.dispatchEvent(new KeyEvent(kfb, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                assert kFired[0] == 1
                        : "[KEYBOARD FAIL AstFloatButton] SPACE 应经基类钩子派发 fireClicked, fired=" + kFired[0];
                kfb.dispatchEvent(new KeyEvent(kfb, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                assert kFired[0] == 2
                        : "[KEYBOARD FAIL AstFloatButton] ENTER 应经基类钩子派发 fireClicked, fired=" + kFired[0];
                kfb.setEnabled(false);
                kfb.dispatchEvent(new KeyEvent(kfb, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                assert kFired[0] == 2
                        : "[KEYBOARD FAIL AstFloatButton] 禁用态键盘激活不得派发, fired=" + kFired[0];
                kfb.setEnabled(true);
            } finally {
                if (kf[0] != null) kf[0].dispose();
            }
        }
    }

    /**
     * 自检辅助：按指定 hover 进度渲染 52×52，返回圆底与白图标像素 bbox。
     * 返回 {minX,minY,maxX,maxY,primaryPx, wMinX,wMinY,wMaxX,wMaxY}（无匹配像素时对应 -1）。
     * 圆底匹配容差 45：Wave3 ⑥ N3 起圆底=primary 派生 ink（白图标 ≥4.5，solidBaseInk
     * 同公式），hover 满态圆底是该 ink 向白拉 12% 的加亮色。
     */
    private static int[] renderCircleBbox(AstFloatButton fb, float hoverTo) {
        if (hoverTo >= 0f) fb.anim.goTo("hover", hoverTo);   // 动画全局禁用 → 直落
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                52, 52, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { fb.paint(g); } finally { g.dispose(); }
        Color p = org.swelement.core.ElementTheme.ensureContrast(
                org.swelement.core.theme.ThemeManager.getCurrent().getPrimary(), Color.WHITE, 4.5f);
        int minX = -1, minY = -1, maxX = -1, maxY = -1, primaryPx = 0;
        int wMinX = -1, wMinY = -1, wMaxX = -1, wMaxY = -1;
        for (int y = 0; y < 52; y++) {
            for (int x = 0; x < 52; x++) {
                int px = bi.getRGB(x, y);
                if (Math.abs(((px >> 16) & 0xFF) - p.getRed()) < 45
                        && Math.abs(((px >> 8) & 0xFF) - p.getGreen()) < 45
                        && Math.abs((px & 0xFF) - p.getBlue()) < 45) {
                    primaryPx++;
                    if (minX < 0 || x < minX) minX = x;
                    if (minY < 0 || y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
                if (((px >>> 24) & 0xFF) > 200
                        && ((px >> 16) & 0xFF) > 235
                        && ((px >> 8) & 0xFF) > 235
                        && ((px & 0xFF) > 235)) {
                    if (wMinX < 0 || x < wMinX) wMinX = x;
                    if (wMinY < 0 || y < wMinY) wMinY = y;
                    if (x > wMaxX) wMaxX = x;
                    if (y > wMaxY) wMaxY = y;
                }
            }
        }
        return new int[]{minX, minY, maxX, maxY, primaryPx, wMinX, wMinY, wMaxX, wMaxY};
    }

    /** 自检辅助：直触点击（私有 fireClicked 的包私有桥）。 */
    void fireClickedForTest() { fireClicked(); }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstFloatButton host = new AstFloatButton(AstIcon.Type.CARET_UP, "自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含动画通道 + EDT 的重量级自检显式退出——库内既定口径
    }
}
