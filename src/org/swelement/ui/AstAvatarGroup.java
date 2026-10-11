package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * 头像组（批五十二，AntD AvatarGroup 对齐）——成员头像叠加横排（后枚左压 -12px，
 * 圆形描边分隔）+ 超出计数「+N」尾枚：班组 / 审批链 / 值班表的人员集合展示。
 * 头像枚复用 {@link AstAvatar}（char 型文字头像，色环自动轮换六色档）。
 * <p>
 * <b>视觉</b>：直径 32px（{@link #setSize(int)} 统一调节）；叠加节距 = 直径 × 0.4；
 * 枚间 fillBlank 2px 描边环（叠加可分）；+N 尾枚 = fillBase 底 textRegular 字
 * （计数非身份——弱化为次要色）；总宽 = 首枚 + (n-1)×节距 + 尾枚。
 * <p>
 * 用法：
 * <pre>
 *   AstAvatarGroup group = new AstAvatarGroup();
 *   group.addMembers("张三", "李四", "王五");
 *   group.setOverflow(3);        // 另有 3 人未展示 → +3 尾枚
 *   panel.add(group);
 * </pre>
 * <p>
 * V1 边界：char 文字头像（图片头像走 AstAvatar 单枚自组）；不可交互（点击成员
 * 回调 V2）；上限无硬钳（业务自控——超 8 枚建议用 overflow）。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstAvatarGroup extends AstContainerComponent {

    /** 默认直径（px）。 */
    private static final int DEFAULT_SIZE = 32;
    /** 色环六色档（成员索引取模轮换——白底文字 AA 由色环承担）。 */
    private static final Color[] RING = new Color[]{
            new Color(0x40, 0x9E, 0xFF), new Color(0x67, 0xC2, 0x3A),
            new Color(0xE6, 0xA2, 0x3C), new Color(0xF5, 0x6C, 0x6C),
            new Color(0x90, 0x93, 0x99), new Color(0x8E, 0x71, 0xD1)};

    /** 成员名单字（每枚一字符）。 */
    private final List<Character> members = new ArrayList<Character>();
    /** 超出计数（&gt; 0 时渲染 +N 尾枚）。 */
    private int overflow;
    /** 直径。 */
    private int size = DEFAULT_SIZE;

    /**
     * 构造空头像组。
     */
    public AstAvatarGroup() {
        setOpaque(false);
    }

    // ==================== API ====================

    /**
     * 批量追加成员（每名取首字符为头像字）。
     *
     * @param names 名单，null 数组 / 含 null 或空串元素抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstAvatarGroup addMembers(String... names) {
        if (names == null) throw new IllegalArgumentException("names must not be null");
        for (String n : names) {   // 先全量校验再添加（原子——IAE 不留半态）
            if (n == null || n.isEmpty()) {
                throw new IllegalArgumentException("name must not be null or empty");
            }
        }
        for (String n : names) {
            members.add(n.charAt(0));
        }
        revalidate();
        repaint();
        return this;
    }

    /** 清空成员与超出计数。 */
    public void clear() {
        members.clear();
        overflow = 0;
        revalidate();
        repaint();
    }

    /**
     * 超出计数（&gt; 0 渲染 +N 尾枚）。
     *
     * @param n 计数，&lt; 0 抛 IllegalArgumentException
     */
    public void setOverflow(int n) {
        if (n < 0) throw new IllegalArgumentException("overflow must be >= 0, got " + n);
        if (n == overflow) return;
        this.overflow = n;
        revalidate();
        repaint();
    }

    /** @return 超出计数 */
    public int getOverflow() { return overflow; }

    /** @return 成员数 */
    public int getMemberCount() { return members.size(); }

    /**
     * 直径（px，24..48）。
     *
     * @param px 直径，越界抛 IllegalArgumentException
     */
    public void setSize(int px) {
        if (px < 24 || px > 48) {
            throw new IllegalArgumentException("size must be 24..48, got " + px);
        }
        if (px == size) return;
        this.size = px;
        revalidate();
        repaint();
    }

    /** @return 直径（px） */
    public int getDiameter() { return size; }

    /** 叠加节距（包私有供自检）：直径 × 0.4。 */
    int pitch() { return Math.round(size * 0.4f); }

    /** 首选尺寸：总宽 = 直径 + (枚数-1)×节距 +（overflow>0）直径×0.7；高 = 直径 + 2。 */
    @Override
    public Dimension getPreferredSize() {
        int n = members.size() + (overflow > 0 ? 1 : 0);
        int width = n <= 0 ? size : size + (n - 1) * pitch() + (overflow > 0 ? size * 7 / 10 - pitch() : 0);
        return new Dimension(Math.max(width, size), size + 2);
    }

    // ==================== 绘制 ====================

    /** 绘制：成员枚叠加（色环轮换 + fillBlank 描边）+ +N 尾枚。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int x = 0;
            for (int i = 0; i < members.size(); i++) {
                drawAvatar(g2, x, 1, members.get(i), RING[i % RING.length]);
                x += pitch();
            }
            if (overflow > 0) {
                String label = "+" + overflow;
                g2.setColor(theme().getFillBase());
                g2.fillOval(x, 1, size, size);
                g2.setColor(theme().getBorderBase());
                g2.drawOval(x, 1, size, size);
                g2.setColor(theme().getTextRegular());
                Font f = theme().getFontCaption();
                g2.setFont(f);
                int w = g2.getFontMetrics().stringWidth(label);
                g2.drawString(label, x + (size - w) / 2,
                        1 + size / 2 + g2.getFontMetrics().getAscent() / 2 - 2);
            }
        } finally {
            g2.dispose();
        }
    }

    /** 单枚：色环底 + 白字 + fillBlank 描边环。 */
    private void drawAvatar(Graphics2D g2, int x, int y, char c, Color ring) {
        g2.setColor(ring);
        g2.fillOval(x, y, size, size);
        g2.setColor(Color.WHITE);
        Font f = theme().getFontBase().deriveFont(Font.BOLD, size * 0.45f);
        g2.setFont(f);
        int w = g2.getFontMetrics().charWidth(c);
        g2.drawString(String.valueOf(c), x + (size - w) / 2,
                y + size / 2 + g2.getFontMetrics().getAscent() / 2 - 2);
        g2.setColor(theme().getFillBlank());
        g2.setStroke(new java.awt.BasicStroke(2f));
        g2.drawOval(x + 1, y + 1, size - 2, size - 2);
    }

    // ==================== 自检 ====================

    /**
     * 自检（批五十二）：addMembers IAE / setOverflow 域 / setSize 域 / 计数与清空 /
     * 首选尺寸公式（空组/单枚/叠加/+N）/ 双主题渲染烟雾（色环像素 + +N 尾枚像素）。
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
        System.out.println("AstAvatarGroup self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① IAE 家族 ----
        AstAvatarGroup g = new AstAvatarGroup();
        threw = false;
        try { g.addMembers((String[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 名单应 IAE";
        threw = false;
        try { g.addMembers("张三", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 名元素应 IAE";
        threw = false;
        try { g.addMembers(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空名应 IAE";
        threw = false;
        try { g.setOverflow(-1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "负计数应 IAE";
        threw = false;
        try { g.setSize(23); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "size < 24 应 IAE";
        threw = false;
        try { g.setSize(49); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "size > 48 应 IAE";

        // ---- ② 计数 / 尺寸公式 ----
        assert g.getMemberCount() == 0 && g.getPreferredSize().width == 32 : "空组宽 = 直径";
        g.addMembers("张三");
        assert g.getMemberCount() == 1 && g.getPreferredSize().width == 32 : "单枚宽 = 直径";
        g.addMembers("李四", "王五");
        assert g.getMemberCount() == 3 : "三成员";
        assert g.getPreferredSize().width == 32 + 2 * g.pitch() : "叠加宽公式";
        assert g.pitch() == Math.round(32 * 0.4f) : "节距 0.4×直径";
        g.setOverflow(5);
        assert g.getOverflow() == 5 : "超出计数";
        int expect = 32 + 3 * g.pitch() + 32 * 7 / 10 - g.pitch();
        assert g.getPreferredSize().width == expect : "+N 尾枚宽公式, got "
                + g.getPreferredSize().width + " vs " + expect;
        g.setSize(40);
        assert g.getDiameter() == 40 && g.pitch() == 16 : "尺寸联动节距";
        g.setSize(32);
        g.clear();
        assert g.getMemberCount() == 0 && g.getOverflow() == 0 : "清空";

        // ---- ③ 双主题渲染烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstAvatarGroup probe = new AstAvatarGroup();
                probe.addMembers("张", "李", "王");
                probe.setOverflow(2);
                probe.setSize(probe.getPreferredSize());
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getPreferredSize().width, probe.getPreferredSize().height,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = bi.createGraphics();
                try { probe.paint(gg); } finally { gg.dispose(); }
                int ringPx = 0, overflowPx = 0;
                Color fb = theme().getFillBase();
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) {
                        int px = bi.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) > 200
                                && Math.abs(((px >> 16) & 0xFF) - fb.getRed()) < 10
                                && Math.abs(((px >> 8) & 0xFF) - fb.getGreen()) < 10
                                && Math.abs((px & 0xFF) - fb.getBlue()) < 10) overflowPx++;
                        for (Color ring : RING) {
                            if (((px >>> 24) & 0xFF) > 200
                                    && ((px >> 16) & 0xFF) == ring.getRed()
                                    && ((px >> 8) & 0xFF) == ring.getGreen()
                                    && ((px & 0xFF)) == ring.getBlue()) { ringPx++; break; }
                        }
                    }
                }
                assert ringPx > 100 : tn + " 色环像素, got " + ringPx;
                assert overflowPx > 50 : tn + " +N 尾枚像素, got " + overflowPx;
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstAvatarGroup host = new AstAvatarGroup();
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
