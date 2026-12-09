package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * 角标/徽标组件 — Element UI Badge 的 Java Swing 实现。
 *
 * <p>用于在其他组件右上角显示未读数量或红点提示。支持三种尺寸档位和五种配色类型。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>三种尺寸档位：大号（SIZE_LARGE）、默认（SIZE_DEFAULT）、小号（SIZE_SMALL）</li>
 *   <li>两种显示模式：数字模式（显示未读数，超出封顶值显示 "99+"）和红点模式（纯色圆点）</li>
 *   <li>五种配色类型：PRIMARY、SUCCESS、WARNING、DANGER、INFO</li>
 *   <li>设置数字时触发弹出动画（0.6→1.0 缩放）</li>
 *   <li>支持隐藏/显示切换，隐藏时保留状态</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 在按钮上添加未读角标
 * AstBadge badge = new AstBadge();
 * badge.setContent(button);
 * badge.setCount(12);
 *
 * // 红点模式
 * badge.setDot(true);
 *
 * // 超出封顶值显示 "99+"
 * badge.setMax(99);
 * badge.setCount(150); // 显示 "99+"
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>通过透明覆盖层（overlay）绘制角标，位于最上层，鼠标事件穿透到下层 content</li>
 *   <li>自定义 FillLayout 管理 content 和 overlay 的布局</li>
 *   <li>弹出动画通过 {@code pop} 动画器实现缩放效果（0.6→1.0）</li>
 *   <li>角标中心定位在 content 右上角顶点，宽文本左移避免裁剪</li>
 * </ul>
 */
public class AstBadge extends AstDisplayComponent {
    /** 当前未读数量。 */
    private int count;
    /** 是否显示为红点模式。 */
    private boolean dot;
    /** 被角标装饰的内容组件。 */
    private JComponent content;

    /**
     * 尺寸档位常量（与 AstInput/AstPagination 等一致）。
     */
    /** 大号档位。 */
    public static final int SIZE_LARGE = 0;
    /** 默认档位。 */
    public static final int SIZE_DEFAULT = 1;
    /** 小号档位。 */
    public static final int SIZE_SMALL = 2;

    /** 各档位角标高度（像素）。评审批 D：{22,20,18}→{20,18,16}（EP 惯例 18） */
    private static final int[] TIER_BADGE_H = {20, 18, 16};
    /** 各档位红点直径（像素）。评审批 D：{12,10,8}→{10,8,6}（EP 惯例 8） */
    private static final int[] TIER_DOT = {10, 8, 6};
    /** 内边距：角标偏移量（间距 S3/R5：外扩 12→16 = getSpaceMd() 尺码档，静态常量直取；
     *  与 AstAvatar BADGE_PAD 同值双文件联动——包可见供 AstAvatar 角标圆心公式引用）。
     *  角标高/点径尺寸域不动（红线）。 */
    static final int PAD = 16;

    /**
     * 徽标类型枚举，对应 Element 标准 5 种语义色。
     */
    public enum Type {
        /** 主题色（蓝色）。 */ PRIMARY,
        /** 成功色（绿色）。 */ SUCCESS,
        /** 警告色（橙色）。 */ WARNING,
        /** 危险色（红色）。 */ DANGER,
        /** 信息色（灰色）。 */ INFO
    }

    /** 当前尺寸档位。 */
    private int tier = SIZE_DEFAULT;
    /** 当前档位对应的角标高度。 */
    private int badgeH = TIER_BADGE_H[SIZE_DEFAULT];
    /** 当前档位对应的红点直径。 */
    private int dotSize = TIER_DOT[SIZE_DEFAULT];
    /** 徽标配色类型。 */
    private Type type = Type.DANGER;
    /** 数字封顶值：超过此值显示 "{@code max+}"。 */
    private int max = 99;
    /** 是否隐藏角标。 */
    private boolean hidden;

    /**
     * 透明覆盖层，负责绘制角标。作为 index 0 子组件，绘制顺序在 content 之后（最上层）。
     * <p>鼠标事件穿透（contains 返回 false），允许点击下层 content。</p>
     */
    private final JComponent overlay = new JComponent() {
        {
            setOpaque(false);
        }
        @Override
        protected void paintComponent(Graphics g) {
            paintBadge(g);
        }
        @Override
        public boolean contains(int x, int y) {
            return false; // 鼠标事件穿透到下层 content
        }
    };

    /**
     * 构造角标组件，初始化布局、字体和边距，添加覆盖层。
     */
    public AstBadge() {
        setLayout(new FillLayout());
        setFont(theme().getFontSmall()); // 评审批 D：字重 BOLD→PLAIN（EP 12 常规）
        setBorder(new EmptyBorder(PAD, 0, 0, PAD));
        add(overlay, 0); // index 0 = 最后绘制 = 最上层
    }

    /**
     * 初始化组件，注册弹出动画并设置默认进度为满尺寸。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("pop", theme().getAnimBase(), Easing::easeOut);
        anim.setProgress("pop", 1f); // 默认全显（对应原 scale=1f），dot/未触发 pop 时为满尺寸
    }

    /**
     * 禁用 Swing 绘制优化：角标浮层与内容组件有重叠，必须保证 Z 序绘制不被双缓冲
     * 优化跳过。
     */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    /**
     * 设置被角标装饰的内容组件。
     * <p>移除旧内容后添加新内容到末尾（index &gt; overlay），确保内容先绘制（底层）。</p>
     *
     * @param c 内容组件
     */
    public void setContent(JComponent c) {
        if (c == null) throw new IllegalArgumentException("content must not be null");
        if (content != null) remove(content);
        content = c;
        add(content); // 追加到末尾，index > overlay，先绘制（底层）
        revalidate();
    }

    /**
     * 设置未读数量，触发弹出动画。
     *
     * @param c 未读数量
     */
    public void setCount(int c) {
        count = c;
        // 从 0 弹出到 1，对应原 scale=0.6f→1f 的弹出动画（视觉 0.6→1.0）
        anim.go("pop", 0f, 1f);
        repaint();
    }

    /**
     * 设置是否显示为红点模式（纯色圆点，无数字）。
     *
     * @param b {@code true} 显示红点，{@code false} 显示数字
     */
    public void setDot(boolean b) { dot = b; repaint(); }

    /**
     * 设置徽标配色。白字彩底为 Element 标准实心样式。
     *
     * @param t 配色类型，不能为 {@code null}
     * @throws IllegalArgumentException 当 {@code t} 为 {@code null} 时抛出
     */
    public void setType(Type t) {
        if (t == null) throw new IllegalArgumentException("type must not be null");
        type = t;
        repaint();
    }

    /**
     * 获取当前徽标类型。
     *
     * @return 当前配色类型
     */
    public Type getType() { return type; }

    /**
     * 设置封顶值：count 超过 max 时显示 {@code max+}。
     *
     * @param m 封顶值，必须 &gt;= 1
     * @throws IllegalArgumentException 当 {@code m &lt; 1} 时抛出
     */
    public void setMax(int m) {
        if (m < 1) throw new IllegalArgumentException("max must be >= 1: " + m);
        max = m;
        repaint();
    }

    /**
     * 获取当前封顶值。
     *
     * @return 封顶值
     */
    public int getMax() { return max; }

    /**
     * 隐藏徽标（仍保留 count/dot 状态，切回即可恢复）。
     *
     * @param h {@code true} 隐藏，{@code false} 显示
     */
    public void setHidden(boolean h) { hidden = h; repaint(); }

    /**
     * 判断角标是否处于隐藏状态。
     *
     * @return {@code true} 表示隐藏
     */
    public boolean isHidden() { return hidden; }

    /**
     * 设置尺寸档位，联动更新角标高度与红点直径（字号统一取主题 small 档 14）。
     *
     * @param t 尺寸档位，使用 {@link #SIZE_LARGE}、{@link #SIZE_DEFAULT} 或 {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当档位值无效时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("size tier: " + t);
        tier = t;
        badgeH = TIER_BADGE_H[t];
        dotSize = TIER_DOT[t];
        setFont(theme().getFontSmall()); // 评审批 D：字重 BOLD→PLAIN（EP 12 常规）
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
     * 获取当前尺寸档位。
     *
     * @return 尺寸档位常量
     */
    public int getSizeTier() { return tier; }

    /**
     * 生成角标显示文本：count 未超过 max 时原样显示，超过则显示 {@code max+}。
     *
     * @param count 当前数量
     * @param max   封顶值
     * @return 角标显示文本
     */
    static String badgeText(int count, int max) {
        return count > max ? (max + "+") : String.valueOf(count);
    }

    /**
     * 根据徽标类型返回对应的语义色。
     *
     * @param type 徽标类型
     * @return 对应的语义色
     */
    private Color colorOf(Type type) {
        Theme t = theme();
        switch (type) {
            case PRIMARY: return t.getPrimary();
            case SUCCESS: return t.getSuccess();
            case WARNING: return t.getWarning();
            case DANGER:  return t.getDanger();
            default: return t.getInfo();
        }
    }

    /**
     * dot 模式底色 ink（Wave3 ⑥ N16，1.4.11 ≥3:1）：无文字 dot 是状态的唯一图形载体，
     * 语义色派生到对 fillBlank ≥3:1（light 下 danger 2.90 / success 2.24 / warning 2.19
     * 不达标；dark 原色达标派生原样返回，零视觉变化）。带文字 badge 由白字承载状态
     * （普查豁免），仍用 {@link #colorOf} 原色。
     */
    private Color dotInk(Type type) {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                colorOf(type), theme().getFillBlank(), 3.0f);
    }

    /**
     * 绘制角标：红点模式绘制实心圆，数字模式绘制胶囊形（badgeW == badgeH 时即正圆）。
     * <p>支持弹出动画缩放效果（0.6→1.0），角标中心定位在 content 右上角。</p>
     */
    private void paintBadge(Graphics g) {
        if (hidden) return;
        if (count <= 0 && !dot) return;
        Graphics2D g2 = createGraphics(g);
        Font badgeFont = theme().getFontSmall(); // 评审批 D：字重 BOLD→PLAIN
        g2.setFont(badgeFont);
        FontMetrics fm = g2.getFontMetrics();
        String text = badgeText(count, max);
        int textW = dot ? 0 : fm.stringWidth(text);

        // 徽标宽度：非 dot 模式取 max(badgeH, textW + 8)——文字宽 + 左右各 4px padding。
        // 修复：count ≤ max 的多位数字（如 100/999）此前画固定直径圆，文字溢出圆外；
        // 现统一胶囊形（badgeW > badgeH 时 radius=badgeH/2 圆角矩形，等宽时即正圆）。
        // 右缘防裁剪断言 (≤159) 随 cx=max(PAD, w/2+1) 左移公式结构自洽，不裁剪。
        int badgeW = dot ? dotSize : Math.max(badgeH, textW + 8);

        // 角标中心定位在 content 的右上角顶点；宽文本（如 "999+"）左移以避免右侧被裁剪
        int cx = getWidth() - Math.max(PAD, badgeW / 2 + 1);
        int cy = PAD;

        float s = 0.6f + 0.4f * anim.getProgress("pop");
        g2.translate(cx, cy);
        g2.scale(s, s);
        g2.translate(-cx, -cy);

        // Wave3 ⑥ N16：dot 模式底色走派生 ink（≥3:1 对 fillBlank）；带文字 badge 保持原色
        g2.setColor(dot ? dotInk(type) : colorOf(type));
        if (dot) {
            g2.fillOval(cx - dotSize / 2, cy - dotSize / 2, dotSize, dotSize);
        } else {
            // 数字模式统一胶囊路径：badgeW == badgeH 时 radius=h/2 的圆角矩形即正圆（视觉等价）
            g2.fillRoundRect(cx - badgeW / 2, cy - badgeH / 2, badgeW, badgeH, badgeH / 2, badgeH / 2);
        }

        if (!dot) {
            g2.setColor(Color.WHITE);
            g2.drawString(text, cx - textW / 2f, cy - fm.getHeight() / 2f + fm.getAscent());
        }
        g2.dispose();
    }

    /**
     * 计算首选尺寸：content 尺寸 + 边距。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        Insets ins = getInsets();
        if (content == null) return new Dimension(48 + ins.left + ins.right, 48 + ins.top + ins.bottom);
        Dimension d = content.getPreferredSize();
        return new Dimension(d.width + ins.left + ins.right, d.height + ins.top + ins.bottom);
    }

    /**
     * 获取最小尺寸，与首选尺寸相同。
     *
     * @return 最小尺寸
     */
    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    /**
     * 自定义布局管理器：content 填充 insets 内区域，overlay 填充整个 AstBadge（含 padding）以绘制角标。
     */
    private class FillLayout implements LayoutManager {
        /**
         * LayoutManager 空实现（本布局不按名约束，无操作）。
         */
        public void addLayoutComponent(String name, Component comp) {}
        /**
         * LayoutManager 空实现（无操作）。
         */
        public void removeLayoutComponent(Component comp) {}

        /**
         * 首选尺寸 = 宿主组件首选尺寸（内容撑起整体）。
         *
         * @param parent 宿主容器
         * @return 组件首选尺寸
         */
        public Dimension preferredLayoutSize(Container parent) {
            return getPreferredSize();
        }
        /**
         * 最小尺寸 = 宿主组件最小尺寸。
         *
         * @param parent 宿主容器
         * @return 组件最小尺寸
         */
        public Dimension minimumLayoutSize(Container parent) {
            return getMinimumSize();
        }

        /**
         * 布局：角标浮层铺满整个宿主（叠加层），内容组件填 insets 内区域（底层）。
         */
        public void layoutContainer(Container parent) {
            Insets ins = parent.getInsets();
            int cw = parent.getWidth() - ins.left - ins.right;
            int ch = parent.getHeight() - ins.top - ins.bottom;
            for (int i = 0; i < parent.getComponentCount(); i++) {
                Component c = parent.getComponent(i);
                if (c == overlay) {
                    c.setBounds(0, 0, parent.getWidth(), parent.getHeight());
                } else {
                    c.setBounds(ins.left, ins.top, cw, ch);
                }
            }
        }
    }

    // --- Self-check ---
    /**
     * 自检方法：验证尺寸档位、配色、封顶值、隐藏切换、绘制效果等。
     */
    @Override
    protected void selfCheck() {
        // 档位基础：默认档、字号恒为 small 档、非法档位抛异常
        AstBadge b = new AstBadge();
        assert b.getSizeTier() == SIZE_DEFAULT : "default tier";
        assert b.getFont().getSize2D() == 14f : "default font=" + b.getFont().getSize2D();
        boolean threw = false;
        try { b.setSize(5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "invalid tier must throw";
        b.setSize(SIZE_LARGE);
        assert b.getSizeTier() == SIZE_LARGE : "large tier";
        assert b.getFont().getSize2D() == 14f : "large font=" + b.getFont().getSize2D();
        b.setSize(SIZE_SMALL);
        assert b.getFont().getSize2D() == 14f : "small font=" + b.getFont().getSize2D();

        // 绘制级：dot 模式红点直径随档位变化（评审批 D {10,8,6}：10 / 6，允许 ±1 抗锯齿误差）
        int dLarge = dotDiameterPx(SIZE_LARGE);
        int dSmall = dotDiameterPx(SIZE_SMALL);
        assert Math.abs(dLarge - 10) <= 1 : "large dot ~10, got " + dLarge;
        assert Math.abs(dSmall - 6) <= 1 : "small dot ~6, got " + dSmall;
        assert dLarge > dSmall : "large dot must be bigger";

        // 绘制级：count 模式圆角标高度随档位变化（评审批 D {20,18,16}：20 / 16）
        int hLarge = countBadgeHeightPx(SIZE_LARGE);
        int hSmall = countBadgeHeightPx(SIZE_SMALL);
        assert Math.abs(hLarge - 20) <= 1 : "large count badge h ~20, got " + hLarge;
        assert Math.abs(hSmall - 16) <= 1 : "small count badge h ~16, got " + hSmall;
        // 字重 PLAIN（评审批 D）：角标字体不再 BOLD
        assert !b.getFont().isBold() : "badge 字重应为 PLAIN";

        // --- F2: max / hidden / type ---

        // max 溢出文本规则（含边界：count == max 不显示加号）
        assert badgeText(0, 99).equals("0") : "count 0";
        assert badgeText(99, 99).equals("99") : "count == max keeps plain number";
        assert badgeText(100, 99).equals("99+") : "over max → 99+";
        assert badgeText(1000, 999).equals("999+") : "over max → 999+";
        assert badgeText(11, 10).equals("10+") : "custom max";
        AstBadge bm = new AstBadge();
        assert bm.getMax() == 99 : "default max is 99 (Element 兼容)";
        boolean threwMax = false;
        try { bm.setMax(0); } catch (IllegalArgumentException e) { threwMax = true; }
        assert threwMax : "max < 1 must throw";

        // 绘制级：max 文本越长角标越宽，且宽文本不会被右边界裁剪
        int wNarrow = countBadgeBox(1000, 9)[2];    // "9+"
        int wWide = countBadgeBox(1000, 999)[2];    // "999+"
        assert wWide > wNarrow + 6 : "'999+' must be wider than '9+', got " + wNarrow + " vs " + wWide;
        int[] wideBox = countBadgeBox(1000, 999);
        assert wideBox[0] + wideBox[2] <= 159 : "wide badge must not be clipped at right edge, box="
            + wideBox[0] + "+" + wideBox[2];

        // 绘制级：count ≤ max 的三位数字不溢出徽标（胶囊形）——回归：旧实现固定直径圆，
        // "100" 文字宽于圆径时白字两端悬在圆外
        {
            AstBadge b3 = new AstBadge();
            b3.setMax(999);
            b3.setCount(100);
            b3.anim.setProgress("pop", 1f);
            b3.setContent(new JLabel("X"));
            java.awt.image.BufferedImage img3 = render(b3, 160, 60);
            int[] box3 = redBox(img3);
            int textW3 = img3.getGraphics().getFontMetrics(b3.getFont()).stringWidth("100");
            assert box3[2] >= textW3 + 6 : "三位数徽标宽应 ≥ 文字+padding（胶囊形）, box=" + box3[2] + " textW=" + textW3;
            assert box3[2] > box3[3] : "三位数徽标应为宽>高的胶囊形, w=" + box3[2] + " h=" + box3[3];
            // 白色数字像素必须完整落在徽标底色外接框内（不溢出）
            int wMinX = Integer.MAX_VALUE, wMaxX = -1;
            for (int y = 0; y < img3.getHeight(); y++)
                for (int x = 0; x < img3.getWidth(); x++) {
                    int p = img3.getRGB(x, y);
                    int pa = (p >>> 24) & 0xFF, pr = (p >> 16) & 0xFF, pgn = (p >> 8) & 0xFF, pbl = p & 0xFF;
                    if (pa > 200 && pr > 230 && pgn > 230 && pbl > 230) {
                        if (x < wMinX) wMinX = x;
                        if (x > wMaxX) wMaxX = x;
                    }
                }
            assert wMaxX >= 0 : "三位数应绘出白色数字";
            assert wMinX >= box3[0] && wMaxX <= box3[0] + box3[2] - 1
                    : "白字须完整落在徽标底色内, white=[" + wMinX + "," + wMaxX
                      + "] badge=[" + box3[0] + "," + (box3[0] + box3[2] - 1) + "]";
        }

        // 绘制级：hidden 切换后角标不落笔，取消隐藏后恢复
        AstBadge bh = new AstBadge();
        bh.setContent(new JLabel("X"));
        bh.setCount(5);
        bh.anim.setProgress("pop", 1f);
        int shown = countColor(render(bh), 0xF56C6C);
        assert shown > 20 : "count badge should paint red, got " + shown;
        bh.setHidden(true);
        assert bh.isHidden() : "isHidden";
        int hiddenPx = countColor(render(bh), 0xF56C6C);
        assert hiddenPx == 0 : "hidden badge must paint nothing, got " + hiddenPx;
        bh.setHidden(false);
        assert countColor(render(bh), 0xF56C6C) > 20 : "badge visible again after unhide";

        // 绘制级：5 种 type 各自只落笔 Element 语义色（dot 模式纯色圆，无白字干扰）
        AstBadge bt = new AstBadge();
        assert bt.getType() == Type.DANGER : "default type is DANGER (Element 兼容)";
        boolean threwType = false;
        try { bt.setType(null); } catch (IllegalArgumentException e) { threwType = true; }
        assert threwType : "null type must throw";
        for (Type t : Type.values()) {
            assert colorOf(t).getRGB() == (0xFF000000 | expectRgb(t)) : "colorOf(" + t + ") must match Theme";
            java.awt.image.BufferedImage img = renderDot(t);
            // Wave3 ⑥ N16：dot 底=派生 ink（≥3 对 fillBlank；dark 达标时=原色）
            Color ink = org.swelement.core.ElementTheme.ensureContrast(
                    colorOf(t), theme().getFillBlank(), 3.0f);
            assertContrast(ink, theme().getFillBlank(),
                    "AstBadge dot(" + t + ") on fillBlank (1.4.11)", 3.0f);
            int own = countColor(img, ink.getRGB() & 0xFFFFFF);
            assert own > 20 : "type " + t + " should paint its own dot ink, got " + own;
            for (Type o : Type.values()) {
                if (o == t) continue;
                int other = countColor(img, expectRgb(o));
                assert other == 0 : "type " + t + " must not paint " + o + " color, got " + other;
            }
        }
        System.out.println("AstBadge self-check OK");
    }

    /**
     * 根据徽标类型返回对应的 RGB 预期值，用于自检验证。
     *
     * @param t 徽标类型
     * @return 对应的 RGB 值
     */
    private static int expectRgb(Type t) {
        switch (t) {
            case PRIMARY: return 0x409EFF;
            case SUCCESS: return 0x67C23A;
            case WARNING: return 0xE6A23C;
            case DANGER:  return 0xF56C6C;
            case INFO:    return 0x909399;
            default: throw new AssertionError(t);
        }
    }

    /**
     * 离屏渲染 dot 角标，统计红色像素外接框宽度作为直径。
     *
     * @param tier 尺寸档位
     * @return 红点直径（像素）
     */
    private static int dotDiameterPx(int tier) {
        AstBadge b = new AstBadge();
        b.setSize(tier);
        b.setDot(true);
        b.setContent(new JLabel("X"));
        return redBox(render(b))[2];
    }

    /**
     * 离屏渲染 count 角标，统计红色像素外接框高度。
     *
     * @param tier 尺寸档位
     * @return 角标高度（像素）
     */
    private static int countBadgeHeightPx(int tier) {
        AstBadge b = new AstBadge();
        b.setSize(tier);
        b.setCount(5);
        b.anim.setProgress("pop", 1f); // 跳过弹出动画，确定态渲染
        b.setContent(new JLabel("X"));
        return redBox(render(b))[3];
    }

    /**
     * 离屏渲染 count 角标，返回红色像素外接框 {x, y, w, h}。
     *
     * @param count 数量
     * @param max   封顶值
     * @return 外接框坐标和尺寸数组
     */
    private static int[] countBadgeBox(int count, int max) {
        AstBadge b = new AstBadge();
        b.setMax(max);
        b.setCount(count);
        b.anim.setProgress("pop", 1f);
        b.setContent(new JLabel("X"));
        return redBox(render(b, 160, 60));
    }

    /**
     * 离屏渲染指定类型的 dot 角标，用于颜色验证。
     *
     * @param t 徽标类型
     * @return 渲染后的离屏图像
     */
    private static java.awt.image.BufferedImage renderDot(Type t) {
        AstBadge b = new AstBadge();
        b.setSize(SIZE_LARGE); // 大档圆点更大，取样像素更多
        b.setType(t);
        b.setDot(true);
        b.setContent(new JLabel("X"));
        return render(b);
    }

    /**
     * 离屏渲染角标组件（默认尺寸 120×60）。
     *
     * @param b 角标组件
     * @return 渲染后的离屏图像
     */
    private static java.awt.image.BufferedImage render(AstBadge b) {
        return render(b, 120, 60);
    }

    /**
     * 离屏渲染角标组件（指定尺寸），完成后停止弹出动画 Timer。
     *
     * @param b 角标组件
     * @param w 图像宽度
     * @param h 图像高度
     * @return 渲染后的离屏图像
     */
    private static java.awt.image.BufferedImage render(AstBadge b, int w, int h) {
        java.awt.image.BufferedImage img =
            new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            b.setBounds(0, 0, w, h);
            b.doLayout();
            b.paint(g);
        } finally {
            g.dispose();
            b.anim.get("pop").stop(); // 停掉 setCount 启动的弹出动画，否则 Timer 会让自检 JVM 无法退出
        }
        return img;
    }

    /**
     * 计算红色像素外接框 {minX, minY, w, h}，宽松红色判定以包含抗锯齿半透明边缘。
     *
     * @param img 离屏渲染图像
     * @return 外接框坐标和尺寸数组 {x, y, width, height}
     */
    private static int[] redBox(java.awt.image.BufferedImage img) {
        int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y);
                int a = (rgb >>> 24) & 0xFF, r = (rgb >>> 16) & 0xFF, g = (rgb >>> 8) & 0xFF;
                if (a > 0 && r > g + 30) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < 0) throw new AssertionError("badge not painted");
        return new int[]{minX, minY, maxX - minX + 1, maxY - minY + 1};
    }

    /**
     * 统计与给定 RGB 精确匹配（容差 6）的不透明像素数量，用于验证角标实心色。
     *
     * @param img 离屏渲染图像
     * @param rgb 目标 RGB 值（不含 alpha）
     * @return 匹配的像素数量
     */
    private static int countColor(java.awt.image.BufferedImage img, int rgb) {
        int tr = (rgb >>> 16) & 0xFF, tg = (rgb >>> 8) & 0xFF, tb = rgb & 0xFF;
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                int a = (p >>> 24) & 0xFF;
                if (a < 250) continue; // 跳过抗锯齿边缘
                int r = (p >>> 16) & 0xFF, g = (p >>> 8) & 0xFF, bl = p & 0xFF;
                if (Math.abs(r - tr) <= 6 && Math.abs(g - tg) <= 6 && Math.abs(bl - tb) <= 6) n++;
            }
        }
        return n;
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstBadge().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
    }
}
