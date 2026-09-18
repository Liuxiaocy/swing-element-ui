package org.swelement.ui;

import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/**
 * macOS 窗口交通灯组件：红黄绿三色圆点，per-lamp 回调，hover 显语义符号。
 * <p>
 * 供 AstDialog / AstNotification 等 mac 风格窗口头部使用，替代"右侧关闭按钮"。
 * <p>
 * <b>视觉规格（macOS 标准灯色）：</b>
 * <ul>
 *   <li>灯直径 12px，灯间距 8px，默认三灯全亮（RED → YELLOW → GREEN 从左到右）</li>
 *   <li>灯填充色：红 {@code #FF5F57}、黄 {@code #FEBC2E}、绿 {@code #28C840}</li>
 *   <li>非 hover 时为各色实心圆点；hover 时整组显示语义符号：
 *       RED = ×（关闭）、YELLOW = −（最小化）、GREEN = ⤢（对角双向箭头，全屏/扩大，
 *       简化为「斜线 + 两端箭头」的矢量画法）。符号跨距半幅 = 灯径 ×0.25，
 *       含笔画墨迹后外缘距灯心 ≤ R−1 —— 符号与圆外缘恒有 ≥1px 空隙（不得贴边/超出）</li>
 * </ul>
 * <p>
 * <b>hover 符号色调整记录：</b>简报给定的深色系 {@code #99201B / #9A6700 / #1A7F37}
 * 对各自灯底色的对比度仅 2.3~2.9:1，不满足 WCAG 2.1 AA（≥ 4.5:1）。
 * 保持同色相加深微调为 {@code #5C100C}（红底 4.6:1）、{@code #6B4400}（黄底 5.1:1）、
 * {@code #0E4A16}（绿底 4.7:1），selfCheck 中逐组断言。
 * <p>
 * <b>灰点模式（setInactiveGray）：</b>模拟 macOS 非聚焦窗口——非 hover 时三灯均为
 * 灰点 {@code #D0D0D0} 且不显符号；hover 时恢复彩色 + 符号（与 macOS 行为一致）。默认关闭。
 * <p>
 * <b>交互：</b>
 * <ul>
 *   <li>鼠标按下（左键）命中灯位槽（每灯 20px：12px 灯 + 尾随间距，末灯透明垫补足，
 *       评审批 D S-14 热区）即触发对应灯回调；
 *       隐藏灯的槽位不触发。回调在 EDT 上执行。</li>
 *   <li>键盘可达：Space / Enter 触发主操作 RED（关闭语义）；RED 隐藏时不触发。
 *       本组件无动画，hover 切换为纯重绘。</li>
 * </ul>
 */
public class MacTrafficLights extends AstInteractiveComponent {

    /** 交通灯枚举：RED = 关闭（×），YELLOW = 最小化（−），GREEN = 全屏（⤢） */
    public enum Lamp { RED, YELLOW, GREEN }

    private static final Lamp[] LAMP_ORDER = { Lamp.RED, Lamp.YELLOW, Lamp.GREEN };

    /** 灯直径（px） */
    static final int DIAMETER = 12;
    /** 灯间距（px） */
    static final int SPACING = 8;
    /** 命中槽宽（px）= 灯径 + 尾随间距。评审批 D（S-14 热区）：每灯命中槽扩足 20px 宽，
     *  末灯以 8px 透明垫补足（原末灯仅灯径 12px 可点）；组件首选宽度按 n×HIT_SLOT 计。 */
    static final int HIT_SLOT = DIAMETER + SPACING;

    /** 灰点模式灰值。平台色豁免（评审批 D 记录）：#D0D0D0 为 macOS 非聚焦窗口系统灯色，
     *  属平台惯例色而非主题 token，不随主题派生——评审 MacTrafficLights 视觉项裁定豁免。 */
    private static final Color INACTIVE_GRAY = new Color(0xD0D0D0);

    /** 各灯填充色：macOS 标准灯色（红/黄/绿） */
    private static final Color[] FILLS = {
            new Color(0xFF5F57), new Color(0xFEBC2E), new Color(0x28C840)
    };

    /**
     * hover 语义符号色（深色，对各自灯底 ≥ 4.5:1）。
     * 由简报建议色 #99201B/#9A6700/#1A7F37 加深微调而来，见类 javadoc 记录。
     */
    private static final Color[] SYMBOLS = {
            new Color(0x5C100C), new Color(0x6B4400), new Color(0x0E4A16)
    };

    /** 各灯可见性（默认全亮） */
    private final boolean[] visible = { true, true, true };
    /** 各灯点击回调（null 表示无动作） */
    private final Runnable[] actions = new Runnable[3];
    /** 灰点模式（macOS 非聚焦窗口风格），默认 false */
    private boolean inactiveGray = false;
    /** 当前是否 hover（无动画，纯重绘） */
    private boolean hovering = false;

    /**
     * 构造默认三灯（红黄绿，直径 12、间距 8）的交通灯组件。
     */
    public MacTrafficLights() {
        // 结构照 AstCloseButton 模式：基类构造器已注册标准动画/键盘/手型光标，
        // 这里只补 per-lamp 坐标命中（基类 pressStarted 路径拿不到坐标）
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                fireLampAt(e.getX());
            }
        });
    }

    /** 非切换型控件：点击触发回调，不翻转选中状态。 */
    @Override
    protected boolean isToggleMode() { return false; }

    /** hover 切换：无动画，直接置位并重绘（基类交互监听驱动，回调在 EDT）。 */
    @Override
    protected void onHoverChanged(boolean h) {
        hovering = h;
        repaint();
    }

    // ==================== 公开 API ====================

    /**
     * 设置指定灯的可见性。隐藏后不绘制、不命中、不参与首选宽度计算。
     *
     * @param lamp 灯，不能为 null
     * @param b    true 显示，false 隐藏
     */
    public void setLampVisible(Lamp lamp, boolean b) {
        visible[lamp.ordinal()] = b;
        revalidate();
        repaint();
    }

    /**
     * 查询指定灯当前是否可见。
     *
     * @param lamp 灯，不能为 null
     * @return true 可见
     */
    public boolean isLampVisible(Lamp lamp) { return visible[lamp.ordinal()]; }

    /**
     * 设置指定灯的点击回调（在 EDT 上执行）。传 null 清除该灯回调。
     *
     * @param lamp    灯，不能为 null
     * @param action  点击回调，null 表示清除
     */
    public void setLampAction(Lamp lamp, Runnable action) {
        actions[lamp.ordinal()] = action;
        repaint();
    }

    /**
     * 设置灰点模式（macOS 非聚焦窗口风格）：非 hover 时三灯均为灰点 #D0D0D0，
     * hover 时恢复彩色 + 语义符号。默认 false。
     *
     * @param b true 启用灰点模式
     */
    public void setInactiveGray(boolean b) {
        inactiveGray = b;
        repaint();
    }

    /**
     * 查询灰点模式是否启用。
     *
     * @return true 灰点模式
     */
    public boolean isInactiveGray() { return inactiveGray; }

    /**
     * 首选尺寸按可见灯数量计算：宽 = n × 20（每灯 20px 命中槽，末灯含透明垫），
     * 高 = 12（灯径，视觉尺寸不变）。
     */
    @Override
    public Dimension getPreferredSize() {
        int n = visibleCount();
        return new Dimension(n == 0 ? 0 : n * HIT_SLOT, DIAMETER);
    }

    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 键盘激活（Space / Enter）触发主操作 RED（关闭语义）；RED 隐藏时为空操作。
     * 鼠标路径不走此方法（鼠标按下按坐标直接命中灯位）。
     */
    @Override
    public void doClick() {
        if (!isEnabled() || !visible[Lamp.RED.ordinal()]) return;
        fireLamp(Lamp.RED);
    }

    // ==================== 命中与触发 ====================

    /** 当前可见灯数量 */
    private int visibleCount() {
        int n = 0;
        for (boolean v : visible) if (v) n++;
        return n;
    }

    /**
     * x 坐标 → 可见灯槽位下标（0 起）。命中区为 20px 命中槽（评审批 D S-14，
     * 末灯含透明垫补足）；落在所有可见槽位之外（含隐藏灯的槽位）返回 -1。
     */
    int lampIndexAt(int x) {
        if (x < 0) return -1;
        int idx = x / HIT_SLOT;
        int count = visibleCount();
        return idx < count ? idx : -1;
    }

    private void fireLampAt(int x) {
        if (!isEnabled()) return;
        int idx = lampIndexAt(x);
        if (idx >= 0) fireLamp(LAMP_ORDER[idx]);
    }

    private void fireLamp(Lamp lamp) {
        Runnable r = actions[lamp.ordinal()];
        if (r != null) r.run();
    }

    // ==================== 绘制 ====================

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        boolean showSymbols = hovering && isEnabled();
        int top = Math.max(0, (h - DIAMETER) / 2);
        int x = 0;
        for (int i = 0; i < LAMP_ORDER.length; i++) {
            if (!visible[i]) continue;
            g2.setColor(inactiveGray && !showSymbols ? INACTIVE_GRAY : FILLS[i]);
            g2.fillOval(x, top, DIAMETER, DIAMETER);
            if (showSymbols) drawSymbol(g2, i, x, top);
            x += DIAMETER + SPACING;
        }
        g2.dispose();
    }

    /**
     * 绘制 hover 语义符号：RED = ×、YELLOW = −、GREEN = ⤢（斜线 + 两端外向箭头）。
     * <p>
     * 几何约束（mac 批反馈：符号不得与圆点贴边/超出）：跨距半幅取灯径 ×0.25，
     * × 端点距灯心 = 3.0×√2 ≈ 4.24，加 1.2f 笔画的圆头端帽半径 0.6，
     * 墨迹外缘 ≈ 4.84 ≤ R−1 = 5 —— 符号墨迹与圆外缘恒有 ≥1px 空隙
     * （半幅再大如 0.30 时墨迹外缘 ≈ 6.29 > R=6，会贴边甚至溢出，selfCheck 像素断言护栏）。
     */
    private void drawSymbol(Graphics2D g2, int i, int lampX, int top) {
        g2.setColor(SYMBOLS[i]);
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float cx = lampX + DIAMETER / 2f, cy = top + DIAMETER / 2f;
        float half = DIAMETER * 0.25f;
        if (i == 0) { // ×
            g2.drawLine(Math.round(cx - half), Math.round(cy - half), Math.round(cx + half), Math.round(cy + half));
            g2.drawLine(Math.round(cx - half), Math.round(cy + half), Math.round(cx + half), Math.round(cy - half));
        } else if (i == 1) { // −
            g2.drawLine(Math.round(cx - half), Math.round(cy), Math.round(cx + half), Math.round(cy));
        } else { // ⤢ 左下 → 右上斜线，两端各加外向箭头
            int x1 = Math.round(cx - half), y1 = Math.round(cy + half);
            int x2 = Math.round(cx + half), y2 = Math.round(cy - half);
            g2.drawLine(x1, y1, x2, y2);
            g2.drawLine(x1, y1, x1 + 3, y1);
            g2.drawLine(x1, y1, x1, y1 - 3);
            g2.drawLine(x2, y2, x2 - 3, y2);
            g2.drawLine(x2, y2, x2, y2 + 3);
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（五组断言 + 对比度 + 键盘可达）：
     * ① 绘制尺寸（默认/逐灯隐藏的首选尺寸 + 离屏填充像素）；
     * ② 回调触发（各灯鼠标按下 / 隐藏灯不触发 / 禁用不触发 / 键盘 doClick 走 RED）；
     * ③ 灰点模式（非 hover 灰点像素、hover 恢复彩色 + 符号）；
     * ④ 可见性开关（isLampVisible、尺寸联动、隐藏槽位不命中、无回调不抛异常）；
     * ⑤ hover 符号墨迹与圆外缘 ≥1px 空隙（逐灯像素断言）。
     */
    @Override
    protected void selfCheck() {
        MacTrafficLights tl = this;

        // ---- 组①：绘制尺寸 ----
        Dimension pd = tl.getPreferredSize();
        assert pd.width == 3 * HIT_SLOT && pd.height == DIAMETER
                : "默认首选尺寸应为 60x12（每灯 20px 命中槽，评审批 D S-14）, got " + pd;
        tl.setSize(pd.width, pd.height);
        assertFillColors(tl, DIAMETER / 2, "默认三灯实心填充");

        tl.setLampVisible(Lamp.YELLOW, false);
        assert tl.getPreferredSize().width == 2 * HIT_SLOT
                : "隐藏 YELLOW 后宽度应为 40, got " + tl.getPreferredSize();
        tl.setLampVisible(Lamp.GREEN, false);
        assert tl.getPreferredSize().width == HIT_SLOT
                : "仅剩 RED 时宽度应为 20, got " + tl.getPreferredSize();
        tl.setLampVisible(Lamp.YELLOW, true);
        tl.setLampVisible(Lamp.GREEN, true);
        assert tl.getPreferredSize().width == 3 * HIT_SLOT : "恢复后宽度应回到 60";

        // ---- 组②：回调触发 ----
        final int[] red = { 0 }, yellow = { 0 }, green = { 0 };
        tl.setLampAction(Lamp.RED, () -> red[0]++);
        tl.setLampAction(Lamp.YELLOW, () -> yellow[0]++);
        tl.setLampAction(Lamp.GREEN, () -> green[0]++);
        tl.setSize(tl.getPreferredSize().width, DIAMETER);
        press(tl, 6);   // RED 灯心
        assert red[0] == 1 : "按下 RED 灯应触发回调, red=" + red[0];
        press(tl, 26);  // YELLOW 灯心
        assert yellow[0] == 1 : "按下 YELLOW 灯应触发回调";
        press(tl, 46);  // GREEN 灯心
        assert green[0] == 1 : "按下 GREEN 灯应触发回调";
        // 末灯透明垫命中（评审批 D S-14）：x=52..59 落在末灯 20px 命中槽内
        press(tl, 58);
        assert green[0] == 2 : "末灯透明垫（x=58）应命中 GREEN 槽位";

        tl.setEnabled(false);
        press(tl, 6);
        assert red[0] == 1 : "禁用时按下不得触发";
        tl.setEnabled(true);

        // 键盘激活走 RED 主操作
        assertDoClickFiresAction(tl, "MacTrafficLights", red);

        // ---- 组③：灰点模式 ----
        tl.setInactiveGray(true);
        assert tl.isInactiveGray() : "isInactiveGray 应为 true";
        assertGrayDots(tl, "灰点模式非 hover 应为灰点 #D0D0D0");
        // hover：恢复彩色 + 显符号（灯心被符号笔画覆盖，应为深色）
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_ENTERED,
                System.currentTimeMillis(), 0, 6, 6, 0, false));
        assertColoredNotGray(tl, "灰点模式 hover 应恢复彩色");
        assertSymbolAt(tl, 6, "RED hover 灯心应为深色 × 符号");
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, -1, -1, 0, false));
        assertGrayDots(tl, "退出 hover 应回到灰点");
        tl.setInactiveGray(false);

        // ---- 组④：可见性开关 ----
        tl.setLampVisible(Lamp.GREEN, false);
        assert !tl.isLampVisible(Lamp.GREEN) : "isLampVisible(GREEN) 应为 false";
        assert tl.isLampVisible(Lamp.RED) && tl.isLampVisible(Lamp.YELLOW) : "其余灯不受影响";
        assert tl.getPreferredSize().width == 2 * HIT_SLOT : "隐藏 GREEN 后宽度 40";
        int gBefore = green[0];
        press(tl, 46); // 原 GREEN 槽位已隐藏，46/20=2 超出可见槽位数
        assert green[0] == gBefore : "点击隐藏灯槽位不得触发";
        tl.setLampVisible(Lamp.GREEN, true);
        assert tl.isLampVisible(Lamp.GREEN) && tl.getPreferredSize().width == 3 * HIT_SLOT : "恢复 GREEN";

        // 无回调灯：点击不抛异常
        tl.setLampAction(Lamp.GREEN, null);
        press(tl, 46);
        assert green[0] == gBefore : "无回调点击应静默";

        // ---- 组⑤：hover 符号与圆外缘空隙（mac 批反馈：符号不得贴边/超出）----
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_ENTERED,
                System.currentTimeMillis(), 0, 6, 6, 0, false));
        assertSymbolGap(tl, "hover 符号墨迹须完全在圆内且与圆外缘有 ≥1px 空隙");
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, -1, -1, 0, false));

        // ---- 对比度：hover 符号色对各自灯底色 ≥ 4.5:1 ----
        for (int i = 0; i < 3; i++) {
            assertContrast(SYMBOLS[i], FILLS[i], "MacTrafficLights " + LAMP_ORDER[i] + " 符号/灯底");
        }

        assertKeyboardAccessible(tl, "MacTrafficLights");
        System.out.println("MacTrafficLights self-check OK");
    }

    /** 离屏绘制并断言三个可见灯在纵向 y 采样处为各自标准灯色（采样点需避开符号笔画）。 */
    private void assertFillColors(MacTrafficLights tl, int sampleY, String where) {
        int[][] expect = { { 255, 95, 87 }, { 254, 188, 46 }, { 40, 200, 64 } };
        int[][] got = sampleLampCenters(tl, sampleY);
        for (int i = 0; i < 3; i++) {
            assert near(got[i], expect[i], 12)
                    : where + "：灯 " + LAMP_ORDER[i] + " 应为 " + hex(expect[i]) + ", got " + hex(got[i]);
        }
    }

    /**
     * 断言三灯在 hover 下已恢复彩色：逐灯扫描 12x12 灯盒，
     * 不允许残留灰点像素（#D0D0D0 ±10），且灯色像素须占圆面主体（≥ 30）。
     */
    private void assertColoredNotGray(MacTrafficLights tl, String where) {
        BufferedImage bi = snap(tl);
        int[][] fill = { { 255, 95, 87 }, { 254, 188, 46 }, { 40, 200, 64 } };
        int[] gray = { 208, 208, 208 };
        for (int i = 0; i < 3; i++) {
            int x0 = i * (DIAMETER + SPACING);
            int grayCount = 0, fillCount = 0;
            for (int y = 0; y < DIAMETER; y++) {
                for (int x = 0; x < DIAMETER; x++) {
                    int px = bi.getRGB(x0 + x, y);
                    int[] c = { (px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF };
                    if (near(c, gray, 10)) grayCount++;
                    if (near(c, fill[i], 12)) fillCount++;
                }
            }
            assert grayCount == 0
                    : where + "：灯 " + LAMP_ORDER[i] + " 仍残留 " + grayCount + " 个灰点像素";
            assert fillCount >= 30
                    : where + "：灯 " + LAMP_ORDER[i] + " 灯色像素不足, got " + fillCount;
        }
    }

    /** 离屏绘制并断言三个灯均为灰点 #D0D0D0 且无符号。 */
    private void assertGrayDots(MacTrafficLights tl, String where) {
        int[][] expect = { { 208, 208, 208 }, { 208, 208, 208 }, { 208, 208, 208 } };
        int[][] got = sampleLampCenters(tl, DIAMETER / 2);
        for (int i = 0; i < 3; i++) {
            assert near(got[i], expect[i], 10)
                    : where + "：灯 " + LAMP_ORDER[i] + " 应为 #D0D0D0, got " + hex(got[i]);
        }
    }

    /** 断言指定 x（组件坐标）处灯心像素为深色符号笔画（hover 显符号）。 */
    private void assertSymbolAt(MacTrafficLights tl, int lampCenterX, String where) {
        BufferedImage bi = snap(tl);
        int px = bi.getRGB(lampCenterX, DIAMETER / 2);
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        assert r + g + b < 300
                : where + "，got rgb=" + r + "," + g + "," + b;
    }

    /**
     * 断言 hover 符号墨迹与圆外缘有 ≥1px 空隙（逐灯扫描 12×12 灯盒）。
     * <p>
     * 墨迹判定：不透明（α≥250）且颜色更接近符号色而非灯底色（50% 混合为中点，
     * 排除符号笔画与灯底间的抗锯齿过渡像素）。几何保证：× 端点距灯心 3.0×√2 ≈ 4.24，
     * 加圆头端帽 0.6 → 墨迹外缘 ≈ 4.84 ≤ R−1 = 5；断言再加 0.5px 抗锯齿/像素取整容差
     * （旧实现半幅 0.30 时墨迹外缘 ≈ 6.29，检测值 ≥5.7，必被本断言拦截）。
     */
    private void assertSymbolGap(MacTrafficLights tl, String where) {
        BufferedImage bi = snap(tl);
        int[][] fill = { { 255, 95, 87 }, { 254, 188, 46 }, { 40, 200, 64 } };
        double limit = (DIAMETER / 2.0) - 1 + 0.5;
        for (int i = 0; i < 3; i++) {
            int x0 = i * (DIAMETER + SPACING);
            double cx = x0 + DIAMETER / 2.0, cy = DIAMETER / 2.0;
            double max = 0;
            for (int y = 0; y < DIAMETER; y++) {
                for (int x = x0; x < x0 + DIAMETER; x++) {
                    int px = bi.getRGB(x, y);
                    if (((px >>> 24) & 0xFF) < 250) continue;
                    int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                    double dSym = sq(r - SYMBOLS[i].getRed()) + sq(g - SYMBOLS[i].getGreen())
                            + sq(b - SYMBOLS[i].getBlue());
                    double dFill = sq(r - fill[i][0]) + sq(g - fill[i][1]) + sq(b - fill[i][2]);
                    if (dSym < dFill) {
                        double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
                        if (d > max) max = d;
                    }
                }
            }
            assert max <= limit : where + "：" + LAMP_ORDER[i]
                    + " 符号墨迹外缘距灯心 " + String.format("%.2f", max)
                    + " 超过限值 " + limit;
        }
    }

    private static double sq(double v) { return v * v; }

    /** 离屏绘制，返回三灯在纵向 y 采样处的 RGB（组件需已 setSize 且三灯可见）。 */
    private int[][] sampleLampCenters(MacTrafficLights tl, int sampleY) {
        BufferedImage bi = snap(tl);
        int[][] out = new int[3][3];
        for (int i = 0; i < 3; i++) {
            int x = i * (DIAMETER + SPACING) + DIAMETER / 2;
            int px = bi.getRGB(x, sampleY);
            out[i][0] = (px >> 16) & 0xFF;
            out[i][1] = (px >> 8) & 0xFF;
            out[i][2] = px & 0xFF;
        }
        return out;
    }

    private BufferedImage snap(MacTrafficLights tl) {
        BufferedImage bi = new BufferedImage(
                Math.max(1, tl.getWidth()), Math.max(1, tl.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gx = bi.createGraphics();
        tl.paint(gx);
        gx.dispose();
        return bi;
    }

    private static boolean near(int[] a, int[] b, int tol) {
        return Math.abs(a[0] - b[0]) <= tol && Math.abs(a[1] - b[1]) <= tol && Math.abs(a[2] - b[2]) <= tol;
    }

    private static String hex(int[] c) {
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }

    private static void press(MacTrafficLights tl, int x) {
        tl.dispatchEvent(new MouseEvent(tl, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK,
                x, DIAMETER / 2, 1, false, MouseEvent.BUTTON1));
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new MacTrafficLights().selfCheck();
    }
}
