package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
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
    /** 色环档位数（成员索引取模轮换）：5 类型色槽 + 1 补充紫。 */
    private static final int RING_SLOTS = org.swelement.core.ElementTheme.TYPE_SLOTS + 1;

    /**
     * 色环第 {@code i} 档颜色（成员索引取模轮换——白底文字 AA 由色环承担）。
     * <p>B2 令牌纪律：槽 0..4 = {@code ElementTheme.typeColor(0..4)}（primary/success/warning/
     * danger/info，主题切换即时跟随），槽 5 = {@code ElementTheme.chipRingAccent()}（身份紫）。
     * element 系主题下与原字面量逐位相同（#409EFF/#67C23A/#E6A23C/#F56C6C/#909399/#8E71D1）。</p>
     *
     * @param i 成员索引（负数取模仍落合法槽）
     * @return 该档色环色
     */
    private static Color ringColor(int i) {
        int slot = ((i % RING_SLOTS) + RING_SLOTS) % RING_SLOTS;
        return slot < org.swelement.core.ElementTheme.TYPE_SLOTS
                ? org.swelement.core.ElementTheme.typeColor(slot)
                : org.swelement.core.ElementTheme.chipRingAccent();
    }

    /** 成员全名（每枚头像取首字符绘制；W14-T1 起存全名供全名提示）。 */
    private final List<String> members = new ArrayList<String>();
    /** 超出计数（&gt; 0 时渲染 +N 尾枚）。 */
    private int overflow;
    /** 直径。 */
    private int size = DEFAULT_SIZE;
    /** 成员全名提示开关（W14-T1；默认 false——不挂任何监听，行为与旧版零变化）。 */
    private boolean nameTooltipEnabled;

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
            members.add(n);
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
     * 开关成员全名提示（W14-T1）：启用后悬停成员枚停驻即显示其<b>完整名单</b>（非头像
     * 单字）——复用库内 {@link AstTooltip#attachDynamic} 悬停机制（共享弹层 + 停驻延迟 +
     * 移动即收起重计），命中检测由 {@link #memberNameAt} 提供：悬停 +N 尾枚 / 组外空白
     * → null 不弹。默认 false：不挂载任何监听，行为与旧版逐位一致（零变化）。
     * <p>须在 EDT 上调用（库内一致口径）；重复设置同值幂等。</p>
     *
     * @param b {@code true} 启用 / {@code false} 关闭
     */
    public void setNameTooltipEnabled(boolean b) {
        if (b == nameTooltipEnabled) return;
        nameTooltipEnabled = b;
        if (b) {
            AstTooltip.attachDynamic(this, new java.util.function.Function<Point, String>() {
                @Override public String apply(Point p) { return memberNameAt(p); }
            });
        } else {
            AstTooltip.detach(this);
        }
    }

    /** @return 成员全名提示是否启用（默认 false） */
    public boolean isNameTooltipEnabled() { return nameTooltipEnabled; }

    /**
     * 悬停点 → 成员全名命中检测（包私有供自检）：自后往前遍历（后枚左压——上层优先）
     * 圆内命中即返回该成员全名；不落任何成员圆内（含 +N 尾枚/空白）返回 null（不弹语义）。
     */
    String memberNameAt(Point p) {
        if (p == null) return null;
        int r = size / 2;
        int cy = 1 + r;   // paintComponent 成员圆起点 y=1
        for (int i = members.size() - 1; i >= 0; i--) {
            int cx = i * pitch() + r;
            int dx = p.x - cx, dy = p.y - cy;
            if (dx * dx + dy * dy <= r * r) return members.get(i);
        }
        return null;
    }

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
                drawAvatar(g2, x, 1, members.get(i).charAt(0), ringColor(i));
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
        selfCheckTooltipProbe();   // W14-T1：端到端 hover 探针（AstTooltip 既有范式）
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
                        for (int slot = 0; slot < RING_SLOTS; slot++) {
                            Color ring = ringColor(slot);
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

        // ---- ③c 对比度 ----
        // (a) +N 尾枚是文字件：textRegular on fillBase ≥4.5:1（AGENTS 规范，明暗双主题都跑）；
        // (b) 色环（叠压分界）为图形件：与底色可辨即可——沿用聚焦环口径（RGB 距离 ≥60，
        //     而非 3:1；类型色原色对浅灰底天然只有 2~3:1，属 Element 同款观感）。
        for (String tn : new String[]{"element-light", "element-dark"}) {
            String pick = theme().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.ElementTheme.assertContrast(
                        theme().getTextRegular(), theme().getFillBase(), tn + " AvatarGroup +N 文字 on fillBase");
                Color fb2 = theme().getFillBase();
                for (int slot = 0; slot < RING_SLOTS; slot++) {
                    Color ring = ringColor(slot);
                    int dist = Math.abs(ring.getRed() - fb2.getRed())
                            + Math.abs(ring.getGreen() - fb2.getGreen())
                            + Math.abs(ring.getBlue() - fb2.getBlue());
                    assert dist >= 60 : tn + " 色环对底色可辨距离须 ≥60, got " + dist + " ring=" + ring;
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(pick);
            }
        }

        // ---- ④ W14-T1 成员全名提示：默认 false 零变化 + 命中检测（后枚左压 topmost-wins）----
        AstAvatarGroup tg = new AstAvatarGroup();
        assert !tg.isNameTooltipEnabled() : "全名提示默认应关闭（零变化锚）";
        assert AstTooltip.resolveDynamicForTest(tg, new Point(1, 1)) == null
                : "默认不应挂载动态 tooltip provider";
        tg.addMembers("张三丰", "李四");
        int ccy = 1 + tg.getDiameter() / 2;   // 圆心 y = 17（直径 32，y 起点 1）
        assert "张三丰".equals(tg.memberNameAt(new Point(6, ccy)))
                : "首枚独立区命中应返回全名, got " + tg.memberNameAt(new Point(6, ccy));
        assert "李四".equals(tg.memberNameAt(new Point(tg.pitch() + 16, ccy)))
                : "次枚圆心应命中次枚全名, got " + tg.memberNameAt(new Point(tg.pitch() + 16, ccy));
        assert "李四".equals(tg.memberNameAt(new Point(16, ccy)))
                : "叠压区应按后枚左压命中上层（topmost-wins）, got "
                  + tg.memberNameAt(new Point(16, ccy));
        assert tg.memberNameAt(new Point(60, ccy)) == null : "组外不应命中";
        assert tg.memberNameAt(new Point(16, 1 + 32 + 6)) == null : "圆外不应命中";
    }

    /**
     * ⑤ W14-T1 全名提示端到端探针（AstTooltip 既有范式：可见窗口 + 合成鼠标事件 +
     * 停驻延迟，AstDescriptions 同款）：
     * a. 启用 → hover 首枚独立区 → 共享弹层出现、文案 = 成员<b>全名</b>（非头像单字）；
     *    MOUSE_EXITED → 收起；
     * b. 默认关闭 → hover 停驻到期 → 不弹（零变化回归钉）。
     * 收尾强制同步收起共享弹层并 dispose 窗口（防悬挂 Timer 拖住自检 JVM）。
     */
    private static void selfCheckTooltipProbe() {
        final Throwable[] err = {null};
        final JFrame[] jfHolder = {null};
        final AstAvatarGroup[] gHolder = {null};
        // ---- a. 启用 → hover 成员 → 全名弹层 ----
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstAvatarGroup g2 = new AstAvatarGroup();
                g2.addMembers("张三丰", "李四");
                g2.setNameTooltipEnabled(true);
                JFrame jf = new JFrame("AstAvatarGroup tooltip self-check");
                jf.setSize(600, 400);
                jf.getContentPane().setLayout(null);
                g2.setBounds(40, 40, g2.getPreferredSize().width, g2.getPreferredSize().height);
                jf.getContentPane().add(g2);
                jfHolder[0] = jf;
                gHolder[0] = g2;
                jf.setVisible(true);
                // hover 首枚独立区 (6,17)（叠压区按 topmost 归次枚——见 ④ 命中检测钉）；
                // 交互钉口径：MOUSE_ENTERED + MOUSE_MOVED 直派到成员位置（W11 R4 / AstDescriptions ⑨ 同款）
                g2.dispatchEvent(new MouseEvent(g2, MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, 6, 17, 0, false));
                g2.dispatchEvent(new MouseEvent(g2, MouseEvent.MOUSE_MOVED,
                        System.currentTimeMillis(), 0, 6, 17, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> {
            JLayeredPane lp0 = jfHolder[0].getLayeredPane();
            for (int i = 0; i < lp0.getComponentCount(); i++) {
                if (lp0.getComponent(i) instanceof AnimatedPopup) return true;
            }
            return false;
        }, 3000, "avatar group tooltip mounted after dwell");
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert "张三丰".equals(AstTooltip.currentTextForTest())
                            : "tooltip 文案应为成员全名（非头像单字）, got "
                              + AstTooltip.currentTextForTest();
                    gHolder[0].dispatchEvent(new MouseEvent(gHolder[0], MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, -1, -1, 0, false));
                    AstTooltip.detach(gHolder[0]);
                } finally {
                    AstTooltip.hideSharedForTest();   // 同步收起共享弹层（防悬挂 Timer 拖住 JVM）
                    jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // ---- b. 默认关闭 → 停驻到期不弹（零变化回归钉）----
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstAvatarGroup g3 = new AstAvatarGroup();
                g3.addMembers("张三丰", "李四");
                JFrame jf = new JFrame("AstAvatarGroup tooltip none self-check");
                jf.setSize(400, 300);
                jf.getContentPane().setLayout(null);
                g3.setBounds(20, 20, g3.getPreferredSize().width, g3.getPreferredSize().height);
                jf.getContentPane().add(g3);
                jfHolder[0] = jf;
                gHolder[0] = g3;
                jf.setVisible(true);
                g3.dispatchEvent(new MouseEvent(g3, MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, 6, 17, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(AstTooltip.effectiveShowDelay() + 150); } catch (InterruptedException ignore) { }
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JLayeredPane lp = jfHolder[0].getLayeredPane();
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        assert !(lp.getComponent(i) instanceof AnimatedPopup)
                                : "默认关闭时 hover 不应弹出任何 tooltip 弹层";
                    }
                    AstTooltip.detach(gHolder[0]);
                } finally {
                    AstTooltip.hideSharedForTest();
                    jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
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
