package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyAdapter;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 分体按钮 — Radiance CommandButton 双区模型的简化落地（mac 批 4 第二批）。
 *
 * <p>单一自绘组件分两个独立命中区：</p>
 * <ul>
 *   <li><b>主动作区</b>（左）：文字 + 回调，圆角左侧 6px；点击（按下并释放）触发
 *       {@code setAction(Runnable)} 与 {@code addActionListener} 注册的监听器</li>
 *   <li><b>次级下拉区</b>（右）：▾ 箭头，圆角右侧 6px；按下弹出
 *       {@code setMenuSupplier} 提供的菜单（JPopupMenu 原生弹出；
 *       AstMenu 等普通 JComponent 经 {@link AnimatedPopup} 弹出）</li>
 * </ul>
 *
 * <p>两区 hover / pressed / disabled 状态与回调完全独立；中间 1px 分隔线；
 * 三档尺寸 {40, 32, 28}（布局 T11 离群修复：原 {36,28,24} 归档进控件高度
 * 40/32/28 体系，默认档 32 与 AstButton 对齐），整体圆角 4px
 * （S-6 控件档）。菜单展开中再次按下次级区收起；
 * 键盘 Space / Enter 触发主区动作，↓ 打开/收起次级菜单。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstSplitButton sb = new AstSplitButton("保存");
 * sb.setAction(() -> save());
 * AstMenu menu = new AstMenu();            // MODE_VERTICAL
 * menu.addMenuItem("另存为...", () -> saveAs());
 * sb.setMenuSupplier(() -> menu);
 * }</pre>
 *
 * <p>结构照库内模式：自绘 JComponent（AstInteractiveComponent）+ theme() 取色 +
 * AnimationManager + AnimatedPopup + selfCheck + main。</p>
 */
public class AstSplitButton extends AstInteractiveComponent {

    /** 尺寸档位：大号。 */
    public static final int SIZE_LARGE = 0,
        /** 尺寸档位：默认（高 32，布局 T11 离群修复后与 AstButton 对齐；原 mac 紧凑密度基准档 28 已归档）。 */ SIZE_DEFAULT = 1,
        /** 尺寸档位：小号。 */ SIZE_SMALL = 2;

    /** 当前尺寸档位 */
    private int size = SIZE_DEFAULT;
    /** 圆角半径（主区左 / 次区右）：S-6 控件档收敛 6→4（与 AstButton 半径 4px 对齐；arc=直径语义绘制为 RADIUS*2） */
    static final int RADIUS = 4;
    /** 次级下拉区宽度（间距 S3：26→32，热区随慷慨化外扩；zone/paint/断言均引用本常量自动联动）。 */
    static final int SEC_W = 32;
    /** 主区文字左右内边距（间距 S3/R1：12→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    static final int PAD_X = 16;
    /** 命中区取值：无 */
    static final int ZONE_NONE = 0;
    /** 命中区取值：主动作区 */
    static final int ZONE_MAIN = 1;
    /** 命中区取值：次级下拉区 */
    static final int ZONE_SEC = 2;

    /** 按钮文字 */
    private String text;
    /** 主动作回调（可为 null 表示无动作） */
    private Runnable action;
    /** 次级菜单供给器（可为 null 表示无次级区动作，但区域仍渲染） */
    private Supplier<? extends JComponent> menuSupplier;
    /** 动作监听器 */
    private final List<ActionListener> actionListeners = new ArrayList<ActionListener>();
    /** 当前悬停区（ZONE_*） */
    private int hoverZone = ZONE_NONE;
    /** 当前按下区（ZONE_*） */
    private int pressZone = ZONE_NONE;
    /** 最近一次按下命中的区（基类 release 路径经 onActionPerformed 回调时判定主区） */
    private int lastPressZone = ZONE_NONE;
    /** 菜单是否展开 */
    private boolean menuOpen;
    /** AstMenu 等普通 JComponent 菜单的动画弹层（initComponent 中创建——基类构造器先于字段初始化调用它） */
    private AnimatedPopup popup;
    /** JPopupMenu 路径的当前弹出菜单 */
    private JPopupMenu swingPopup;

    /**
     * 构造分体按钮。
     *
     * @param text 按钮文字，不能为 null
     * @throws IllegalArgumentException 当 text 为 null 时
     */
    public AstSplitButton(String text) {
        if (text == null) throw failConstruction("text must not be null");
        this.text = text;
    }

    /** 非切换型控件：主区点击触发回调，不翻转选中状态。 */
    @Override
    protected boolean isToggleMode() { return false; }

    /**
     * 初始化：注册 hover/press 过渡通道，创建次级弹层（全局 POPUP 层）并安装
     * 主按钮/次级箭头两区独立命中语义的鼠标监听。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        setFont(theme().getFontBase());
        // hover / press 动画：goTo 中断续接（区间切换速度连续、无闪回）
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
        anim.register("press", theme().getAnimFast(), Easing::easeInOut);
        // 次级弹层：AstMenu 等普通 JComponent 路径（基类构造期调用，此处才可安全赋值）
        popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() { public void run() { menuOpen = false; }});
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        // 鼠标：两区独立命中语义（基类监听只管 focus/瞬态视觉，动作语义在此）
        addMouseListener(new MouseAdapter() {
            /**
             * 按下（仅左键、启用态）：按 x 命中主 / 次区驱动 press 动画；次级区命中即开关菜单。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mousePressed(MouseEvent e) {
                if (!isEnabled() || !SwingUtilities.isLeftMouseButton(e)) return;
                int zone = zoneAt(e.getX());
                pressZone = zone;
                lastPressZone = zone;
                anim.goTo("press", zone != ZONE_NONE ? 1f : 0f);
                if (zone == ZONE_SEC) toggleMenu();
                repaint();
            }

            /**
             * 释放：撤销 press 态动画并重绘。
             *
             * @param e 鼠标事件（未使用）
             */
            @Override
            public void mouseReleased(MouseEvent e) {
                if (pressZone != ZONE_NONE) {
                    pressZone = ZONE_NONE;
                    anim.goTo("press", 0f);
                    repaint();
                }
            }

            /**
             * 移出：清 hover 区并淡出（禁用时忽略）。
             *
             * @param e 鼠标事件（未使用）
             */
            @Override
            public void mouseExited(MouseEvent e) {
                if (!isEnabled()) return;
                hoverZone = ZONE_NONE;
                anim.goTo("hover", 0f);
                repaint();
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            /**
             * 移动：hover 区变化时更新 hover 动画（禁用时视为无命中区）。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mouseMoved(MouseEvent e) {
                int zone = isEnabled() ? zoneAt(e.getX()) : ZONE_NONE;
                if (zone != hoverZone) {
                    hoverZone = zone;
                    anim.goTo("hover", zone != ZONE_NONE ? 1f : 0f);
                    repaint();
                }
            }
        });
        // 键盘：↓ 打开/收起次级菜单（Space/Enter 由基类绑定走 doClick → 主区动作）
        addKeyListener(new KeyAdapter() {
            /**
             * ↓ 键开关次级菜单并消耗事件（Space / Enter 由基类绑定走主区动作）。
             *
             * @param e 按键事件
             */
            @Override
            public void keyPressed(KeyEvent e) {
                if (!isEnabled() || e.getKeyCode() != KeyEvent.VK_DOWN) return;
                toggleMenu();
                e.consume();
            }
        });
    }

    /** 主题切换：刷新字号 token 并重绘。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        setFont(newTheme.getFontBase());
        revalidate();
        repaint();
    }

    // ==================== 公开 API ====================

    /**
     * 设置按钮文字。
     *
     * @param s 新文字，不能为 null
     * @throws IllegalArgumentException 当 s 为 null 时
     */
    public void setText(String s) {
        if (s == null) throw new IllegalArgumentException("text must not be null");
        text = s;
        revalidate();
        repaint();
    }

    /**
     * 获取按钮文字。
     *
     * @return 按钮文字
     */
    public String getText() { return text; }

    /**
     * 设置主动作回调（EDT 上执行）。传 null 清除。
     *
     * @param r 主动作回调，可为 null
     */
    public void setAction(Runnable r) { action = r; }

    /**
     * 添加主区动作监听器。
     *
     * @param l 监听器，不能为 null
     */
    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        actionListeners.add(l);
    }

    /**
     * 移除主区动作监听器。
     *
     * @param l 监听器
     */
    public void removeActionListener(ActionListener l) { actionListeners.remove(l); }

    /**
     * 设置次级区菜单供给器。点击次级区时调用：
     * <ul>
     *   <li>返回 {@link JPopupMenu} → 原生弹出（右对齐到按钮右缘、弹层顶贴按钮底）；</li>
     *   <li>返回 {@link AstMenu} 等普通 JComponent → 经 {@link AnimatedPopup}
     *       在按钮下方弹出（带阴影 + 缩放淡入动画）。</li>
     * </ul>
     * 传 null 表示次级区无弹出内容（按下仅呈按压态）。
     *
     * @param s 菜单供给器，可为 null
     */
    public void setMenuSupplier(Supplier<? extends JComponent> s) { menuSupplier = s; }

    /**
     * 查询次级菜单是否展开。
     *
     * @return true 展开中
     */
    public boolean isMenuOpen() { return menuOpen; }

    /**
     * 键盘激活（Space / Enter）触发主区动作（与点击主动作区一致）。
     */
    @Override
    public void doClick() {
        if (!isEnabled()) return;
        lastPressZone = ZONE_MAIN;
        super.doClick();
        lastPressZone = ZONE_NONE;
    }

    /**
     * 设置尺寸档位并刷新布局与绘制。
     *
     * @param size 尺寸档位，使用 {@link #SIZE_LARGE}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_SMALL}
     */
    public void setSize(int size) {
        if (size < SIZE_LARGE || size > SIZE_SMALL) throw new IllegalArgumentException("invalid size: " + size);
        this.size = size;
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 当前档位高度（px）。布局 T11 数组源迁移（demo 收敛 T0）：高度唯一来源 =
     * {@code theme().getControlHeight(SizeTier.of(t))}，本类不再私有维护 {40,32,28} 字面量。
     */
    private int tierHeight() { return theme().getControlHeight(SizeTier.of(size)); }

    /**
     * 查询当前尺寸档位。
     *
     * @return 尺寸档位常量
     */
    public int getSizeTier() { return size; }

    /**
     * 首选尺寸：主区（文字 + 2 × PAD_X）+ 次级区 SEC_W × 当前档位高。
     */
    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 2 * PAD_X + SEC_W, tierHeight());
    }

    /**
     * 最小尺寸 = 首选尺寸（按钮不压缩）。
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    // ==================== 命中与语义 ====================

    /**
     * x 坐标 → 命中区（ZONE_MAIN / ZONE_SEC / ZONE_NONE）。
     * 包私有：命中边界（纯几何）供自检独立验证。
     */
    int zoneAt(int x) {
        int w = getWidth();
        if (x < 0 || x >= w || w <= SEC_W) return ZONE_NONE;
        return x >= w - SEC_W ? ZONE_SEC : ZONE_MAIN;
    }

    /** 主动作区与次级区的分界 x（次级区左边界）。 */
    private int splitX() { return getWidth() - SEC_W; }

    /** 触发主区动作：Runnable 回调 + ActionListener 通知。 */
    private void fireMainAction() {
        if (action != null) action.run();
        ActionEvent ev = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, text);
        for (ActionListener l : actionListeners.toArray(new ActionListener[0])) {
            l.actionPerformed(ev);
        }
    }

    /**
     * 基类 release 路径（pressStarted → performAction）的动作钩子：
     * 仅当按下发生在主动作区时触发主区动作 —— 次级区按下已在
     * mousePressed 中弹出菜单，不得重复触发主区回调。
     */
    @Override
    protected void onActionPerformed() {
        if (lastPressZone == ZONE_MAIN && isEnabled()) fireMainAction();
    }

    /** 打开/收起次级菜单（次级区按下 / ↓ 键）。 */
    private void toggleMenu() {
        if (menuOpen) { hideMenu(); return; }
        if (menuSupplier == null) return;
        JComponent menu = menuSupplier.get();
        if (menu == null) return;
        if (menu instanceof JPopupMenu) {
            JPopupMenu pm = (JPopupMenu) menu;
            int x = Math.max(0, getWidth() - pm.getPreferredSize().width);
            pm.show(this, x, getHeight());
            swingPopup = pm;
        } else {
            Container cc = popup.getContent();
            cc.removeAll();
            cc.add(menu, BorderLayout.CENTER);
            popup.show(this, AnimatedPopup.Direction.BELOW);
        }
        menuOpen = true;
        repaint();
    }

    /** 收起次级菜单（再次按下次级区 / ↓ 键）。 */
    private void hideMenu() {
        if (!menuOpen) return;
        menuOpen = false;
        if (swingPopup != null) {
            swingPopup.setVisible(false);
            swingPopup = null;
        }
        popup.hideWithAnimation(null);
        repaint();
    }

    /**
     * 启停按钮：禁用时清空两区 hover/press 状态、动画进度归零并收起次级弹层。
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hoverZone = ZONE_NONE;
            pressZone = ZONE_NONE;
            lastPressZone = ZONE_NONE;
            anim.setProgress("hover", 0f);
            anim.setProgress("press", 0f);
            hideMenu();
        }
        repaint();
    }

    // ==================== 色彩派生 ====================

    /** 不透明底色上叠加半透明色的合成结果（与 AstSegmented 同公式，供断言共用）。 */
    static Color composite(Color overlay, Color base) {
        float a = overlay.getAlpha() / 255f;
        int r = Math.round(overlay.getRed() * a + base.getRed() * (1 - a));
        int g = Math.round(overlay.getGreen() * a + base.getGreen() * (1 - a));
        int b = Math.round(overlay.getBlue() * a + base.getBlue() * (1 - a));
        return new Color(r, g, b);
    }

    /** 按钮表面基准色（fillBlank token：light 白、dark 面板灰）。 */
    private Color surface() { return theme().getFillBlank(); }

    /** 指定区当前底色：基准 → hover 提亮 → press 压暗（Phase C 派生公式）。 */
    private Color zoneBg(int zone) {
        Color base = surface();
        if (!isEnabled()) return theme().getFillLight();
        if (zone != ZONE_NONE && pressZone == zone) {
            float p = anim.getProgress("press");
            return lerp(base, theme().pressSurface(base), p);
        }
        if (zone != ZONE_NONE && hoverZone == zone) {
            float h = anim.getProgress("hover");
            return lerp(base, theme().hoverSurface(base), h);
        }
        return base;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3a 设计 §4 映射表）：按钮（可激活，次级展开菜单）。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.PUSH_BUTTON;
    }

    /**
     * 语义名：主区文字（无文字时由子组件/tooltip 承担）。
     */
    @Override
    protected String accessibleName() {
        return text != null && !text.isEmpty() ? text : null;
    }

    /** 主区文字色（禁用态直取主题禁用令牌，对 fillLight >= 3:1，批次二 · 6 收口）。 */
    private Color textColor() {
        return isEnabled() ? theme().getTextPrimary() : theme().getTextDisabled();
    }

    /** ▾ 箭头色：随文字色（稍淡）。 */
    private Color caretColor() {
        Color c = textColor();
        return isEnabled() ? lerp(c, zoneBg(ZONE_SEC), 0.25f) : c;
    }

    // ==================== 绘制 ====================

    /** 左侧圆角（右直角）矩形路径。 */
    private static Path2D leftRounded(int x, int y, int w, int h, int r) {
        Path2D p = new Path2D.Float();
        p.moveTo(x + w, y);
        p.lineTo(x + r, y);
        p.quadTo(x, y, x, y + r);
        p.lineTo(x, y + h - r);
        p.quadTo(x, y + h, x + r, y + h);
        p.lineTo(x + w, y + h);
        p.closePath();
        return p;
    }

    /** 右侧圆角（左直角）矩形路径。 */
    private static Path2D rightRounded(int x, int y, int w, int h, int r) {
        Path2D p = new Path2D.Float();
        p.moveTo(x, y);
        p.lineTo(x + w - r, y);
        p.quadTo(x + w, y, x + w, y + r);
        p.lineTo(x + w, y + h - r);
        p.quadTo(x + w, y + h, x + w - r, y + h);
        p.lineTo(x, y + h);
        p.closePath();
        return p;
    }

    /**
     * 自绘分隔按钮：主按钮区 + 分隔缝 + 次级箭头区（各自 hover/press 过渡态、
     * 禁用降alpha），次级弹层打开时箭头区高亮。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            // 宽度不足以分出次级区时整体按主区处理
            int sx = w > SEC_W ? splitX() : w;

            // 整体胶囊以次级区底色填充，再裁剪出主区矩形盖主区底色 → 左右各自圆角
            g2.setColor(zoneBg(ZONE_SEC));
            g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, RADIUS * 2f, RADIUS * 2f));
            Shape oldClip = g2.getClip();
            g2.setClip(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, RADIUS * 2f, RADIUS * 2f));
            g2.setColor(zoneBg(ZONE_MAIN));
            g2.fill(leftRounded(0, 0, sx, h, RADIUS));
            g2.setClip(oldClip);

            // 中间 1px 分隔线（上下内缩；W3-T4 评审：controlBorder token——
            // borderBase 原值 light 对 fillBlank 仅 1.33:1 不达 1.4.11）
            g2.setColor(theme().getControlBorder());
            g2.drawLine(sx - 1, 4, sx - 1, h - 5);

            // 主区文字（水平垂直居中）
            FontMetrics fm = g2.getFontMetrics();
            Color tc = textColor();
            g2.setColor(tc);
            float tx = (sx - fm.stringWidth(text)) / 2f;
            float baseline = (h - fm.getHeight()) / 2f + fm.getAscent();
            g2.drawString(text, tx, baseline);

            // 次级区 ▾ 箭头
            int iconSize = 12;
            int ix = sx + (SEC_W - iconSize) / 2;
            int iy = (h - iconSize) / 2;
            Graphics2D gi = (Graphics2D) g2.create();
            gi.translate(ix, iy);
            AstIcon.paintIcon(gi, AstIcon.Type.CARET_DOWN, caretColor(), iconSize, 0f);
            gi.dispose();

            // 胶囊描边（W3-T4 评审：controlBorder token——borderBase 原值 light 对
            // fillBlank 仅 1.33:1 不达 1.4.11；AstSegmented 外框同口径）
            g2.setColor(theme().getControlBorder());
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, RADIUS * 2f - 1, RADIUS * 2f - 1));

            // 焦点环（primary 派生 ink，随 focus 动画淡入至全不透明）
            // 本组件唯一焦点指示（胶囊描边不随焦点变化）→ 满环对胶囊底须 ≥3.0（WCAG 1.4.11）
            float focus = focusProgress();
            if (focus > 0.01f) {
                Color ink = org.swelement.core.ElementTheme.ensureContrast(
                        theme().getPrimary(), theme().getFillBlank(), 3.0f);
                g2.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(),
                        Math.round(255 * focus)));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2, h - 2, RADIUS * 2f - 1, RADIUS * 2f - 1));
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（五组断言 + 对比度矩阵 + 主题分支）：
     * ① 构造守卫与命中分区（zoneAt 边界：主区 / 次级区 / 范围外）；
     * ② 主区回调（按下并释放触发 Runnable + ActionListener / doClick / 禁用不触发）；
     * ③ 次级区回调（AstMenu → AnimatedPopup 弹出与收起；JPopupMenu 原生弹出与收起；
     *    无供给器静默；禁用不弹）；
     * ④ 绘制（离屏像素：主区底色 / 次级区底色 / 分隔线；首选尺寸）；
     * ⑤ 对比度（正常 / hover / press / disabled 文字 × 默认主题 + element-dark）。
     */
    @Override
    protected void selfCheck() {
        AstSplitButton sb = this;

        // ---- 组①：守卫与命中分区 ----
        boolean threw = false;
        try { new AstSplitButton(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null text 必须抛 IllegalArgumentException";
        threw = false;
        try { sb.setSize(99); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法尺寸档位必须抛 IllegalArgumentException";
        sb.setSize(100, theme().getControlHeight(SizeTier.DEFAULT));
        assert sb.zoneAt(0) == ZONE_MAIN : "x=0 应命中主区";
        assert sb.zoneAt(100 - SEC_W - 1) == ZONE_MAIN : "次级区前一像素应命中主区";
        assert sb.zoneAt(100 - SEC_W) == ZONE_SEC : "次级区首像素应命中次级区";
        assert sb.zoneAt(99) == ZONE_SEC : "x=w-1 应命中次级区";
        assert sb.zoneAt(100) == ZONE_NONE && sb.zoneAt(-1) == ZONE_NONE : "范围外应 ZONE_NONE";

        // ---- 文字 API 与首选宽构成（demo 迁移：组件原无 getText/setText 往返与首选宽断言）----
        AstSplitButton tb = new AstSplitButton("保存");
        assert "保存".equals(tb.getText()) : "构造文字应可读回";
        tb.setText("提交");
        assert "提交".equals(tb.getText()) : "setText 应生效";
        assert tb.getPreferredSize().width > SEC_W
                : "首选宽应含主区 + 次级区, got " + tb.getPreferredSize().width;

        // ---- 尺寸档位（布局 T11 离群修复）：三档 {40,32,28}，默认档 32 与 AstButton 对齐 ----
        assert sb.getPreferredSize().height == 32 : "默认档高应为 32, got " + sb.getPreferredSize().height;
        sb.setSize(AstSplitButton.SIZE_LARGE);
        assert sb.getPreferredSize().height == 40 : "LARGE 档高应为 40, got " + sb.getPreferredSize().height;
        sb.setSize(AstSplitButton.SIZE_SMALL);
        assert sb.getPreferredSize().height == 28 : "SMALL 档高应为 28, got " + sb.getPreferredSize().height;
        sb.setSize(AstSplitButton.SIZE_DEFAULT);
        assert sb.getSizeTier() == SIZE_DEFAULT : "档位应恢复默认";

        // ---- 组②：主区回调 ----
        final int[] runnable = { 0 };
        final int[] listener = { 0 };
        sb.setAction(() -> runnable[0]++);
        sb.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { listener[0]++; }});
        int mainX = (100 - SEC_W) / 2;
        pressAndRelease(sb, mainX);
        assert runnable[0] == 1 && listener[0] == 1 : "主区点击应触发 Runnable 与 ActionListener";
        // 次级区释放不得触发主区回调（供给器为 null：静默）
        pressAndRelease(sb, 100 - SEC_W / 2);
        assert runnable[0] == 1 && listener[0] == 1 : "次级区点击不得触发主区回调";
        sb.setEnabled(false);
        pressAndRelease(sb, mainX);
        assert runnable[0] == 1 && listener[0] == 1 : "禁用时主区点击不得触发";
        sb.setEnabled(true);
        // 键盘路径：Space / Enter → doClick → 主区动作
        assertDoClickFiresAction(sb, "AstSplitButton", listener);
        assert runnable[0] == 2 : "doClick 应同时触发 Runnable, got " + runnable[0];

        // ---- 组③：次级区回调 ----
        final Throwable[] perr = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame jf = new JFrame("AstSplitButton popup SC");
                try {
                    jf.getContentPane().setLayout(new FlowLayout());
                    jf.getContentPane().add(sb);
                    jf.setSize(400, 300);
                    jf.setLocation(-3000, -3000);
                    jf.setVisible(true);
                    int secX = sb.getWidth() - SEC_W / 2;   // 次级区中心（按实际宽度）
                    // 3a. AstMenu → AnimatedPopup
                    AstMenu menu = new AstMenu();
                    menu.setMode(AstMenu.Mode.VERTICAL);
                    menu.addMenuItem("另存为...", null);
                    sb.setMenuSupplier(() -> menu);
                    pressAndRelease(sb, secX);
                    assert sb.isMenuOpen() : "次级区按下应展开菜单";
                    AnimatedPopup found = findPopup(jf);
                    assert found != null : "AstMenu 菜单应经 AnimatedPopup 弹出";
                    sleep(260); // 收起动画（180ms）完成
                    pressAndRelease(sb, secX);
                    sleep(260);
                    assert !sb.isMenuOpen() : "再次按下次级区应收起菜单";
                    // 3b. JPopupMenu → 原生弹出
                    final JPopupMenu jpm = new JPopupMenu();
                    jpm.add(new JMenuItem("导出"));
                    sb.setMenuSupplier(() -> jpm);
                    pressAndRelease(sb, secX);
                    assert jpm.isVisible() : "JPopupMenu 应原生弹出";
                    pressAndRelease(sb, secX);
                    assert !jpm.isVisible() : "再次按下应收起 JPopupMenu";
                    // 3c. 无供给器：静默
                    sb.setMenuSupplier(null);
                    pressAndRelease(sb, secX);
                    assert !sb.isMenuOpen() : "无供给器次级区按下应静默";
                    // 3d. 禁用：不弹
                    sb.setMenuSupplier(() -> new AstMenu());
                    sb.setEnabled(false);
                    pressAndRelease(sb, secX);
                    assert !sb.isMenuOpen() : "禁用次级区不得弹菜单";
                    sb.setEnabled(true);
                } finally {
                    if (sb.isMenuOpen()) sb.hideMenuPublic();
                    jf.getContentPane().remove(sb);
                    jf.dispose();
                }
            }});
        } catch (Throwable t) { perr[0] = t; }
        if (perr[0] != null) throw new RuntimeException("弹层自检异常", perr[0]);

        // ---- 组④：绘制 ----
        int hDef = theme().getControlHeight(SizeTier.DEFAULT);
        Dimension pd = sb.getPreferredSize();
        assert pd.height == hDef : "首选高应为 " + hDef + ", got " + pd;
        sb.setSize(pd.width, hDef);
        int sx = pd.width - SEC_W;
        BufferedImage bi = snap(sb);
        Color blank = theme().getFillBlank();
        // 主区底色（左缘内 3px，避开文字与圆角）
        int[] mainPx = rgb(bi, 3, hDef / 2);
        assert near(mainPx, rgbOf(blank), 12)
                : "主区底色应为 fillBlank, expect " + hex(rgbOf(blank)) + " got " + hex(mainPx);
        // 次级区底色
        int[] secPx = rgb(bi, sx + 3, hDef / 2);
        assert near(secPx, rgbOf(blank), 12)
                : "次级区底色应为 fillBlank, got " + hex(secPx);
        // 分隔线（次级区左边界前一像素，应比底色深）
        int[] sepPx = rgb(bi, sx - 1, 4);
        assert sepPx[0] < blank.getRed() : "分隔线应比底色深, got " + hex(sepPx);

        // ---- 组⑤：对比度矩阵（默认主题）----
        Color hoverBg = theme().hoverSurface(blank);
        Color pressBg = theme().pressSurface(blank);
        assertContrast(theme().getTextPrimary(), blank, "AstSplitButton text/surface");
        assertContrast(theme().getTextPrimary(), hoverBg, "AstSplitButton text/hover");
        assertContrast(theme().getTextPrimary(), pressBg, "AstSplitButton text/press");
        assertContrast(sb.textColor(), theme().getFillLight(), "AstSplitButton disabled-text/fillLight", 3.0f);

        // element-dark 分支
        String saved = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            Color darkSurface = theme().getFillBlank();
            assertContrast(theme().getTextPrimary(), darkSurface, "AstSplitButton[dark] text/surface");
            assertContrast(theme().getTextPrimary(), theme().hoverSurface(darkSurface), "AstSplitButton[dark] text/hover");
            assertContrast(theme().getTextPrimary(), theme().pressSurface(darkSurface), "AstSplitButton[dark] text/press");
            assertContrast(sb.textColor(), theme().getFillLight(), "AstSplitButton[dark] disabled-text/fillLight", 3.0f);
        } finally {
            if (!theme().getName().equals(saved)) {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        }

        // ---- 双主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点环 + 胶囊外框/分隔线（对绘制实际使用的色断言）----
        // 焦点环是本组件唯一的焦点指示（胶囊描边不随焦点变化）→ 满环须 ≥3.0。
        // 胶囊底面为 fillBlank。
        String savedSbRingTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(
                        org.swelement.core.ElementTheme.ensureContrast(
                                theme().getPrimary(), theme().getFillBlank(), 3.0f),
                        theme().getFillBlank(), tn + " AstSplitButton 焦点环 on 胶囊底", 3.0f);
                // W3-T4 评审（普查 N1 同组漏列）：胶囊外框与段分隔线 = controlBorder token，
                // 对胶囊底面（fillBlank）≥3:1（AstSegmented frameInk 同口径）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstSplitButton 外框/分隔线 on 胶囊底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSbRingTheme);
        }
        assert savedSbRingTheme.equals(theme().getName()) : "AstSplitButton 非文字矩阵后主题现场应恢复";

        System.out.println("AstSplitButton self-check OK");
    }

    /** 包私有收起菜单入口（自检 finally 清理用）。 */
    void hideMenuPublic() { hideMenu(); }

    // ==================== 自检辅助 ====================

    /** 在窗口 layered pane 中查找 AnimatedPopup（模式同 AstDropdown 自检）。 */
    private static AnimatedPopup findPopup(JFrame jf) {
        JLayeredPane lp = jf.getLayeredPane();
        for (int i = 0; i < lp.getComponentCount(); i++) {
            Component c = lp.getComponent(i);
            if (c instanceof AnimatedPopup) return (AnimatedPopup) c;
        }
        return null;
    }

    private static BufferedImage snap(AstSplitButton sb) {
        BufferedImage bi = new BufferedImage(Math.max(1, sb.getWidth()), Math.max(1, sb.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        sb.paint(gx);
        gx.dispose();
        return bi;
    }

    private static int[] rgb(BufferedImage bi, int x, int y) {
        int px = bi.getRGB(x, y);
        return new int[] { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
    }

    private static int[] rgbOf(Color c) {
        return new int[] { c.getRed(), c.getGreen(), c.getBlue() };
    }

    private static boolean near(int[] a, int[] b, int tol) {
        return Math.abs(a[0] - b[0]) <= tol && Math.abs(a[1] - b[1]) <= tol && Math.abs(a[2] - b[2]) <= tol;
    }

    private static String hex(int[] c) {
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }

    private static void pressAndRelease(AstSplitButton sb, int x) {
        sb.dispatchEvent(new MouseEvent(sb, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, sb.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
        sb.dispatchEvent(new MouseEvent(sb, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, sb.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSplitButton("保存").selfCheck();
    }
}
