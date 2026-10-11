package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;

/**
 * 吸顶条（批五十一，AntD Affix 对齐）——长滚动页顶部固定的操作/标题条：包装任意内容
 * （标题 + 按钮组等），配合 {@code JScrollPane.setColumnHeaderView(affix)} 获得原生吸顶
 * （Swing 列头机制——零侵入不劫持滚动内容）；滚动离开顶部时底缘出现投影线（滚动态
 * 视觉暗示），回顶消失。
 * <p>
 * <b>机制</b>：{@link #bind(JScrollPane)} 挂纵向滚动监听（滚动值 > 0 → 阴影态重绘）；
 * 吸顶定位本身由列头机制承担（本件只负责外观与滚动态——与 AstAnchor「定位归宿主、
 * 本件管联动」同口径）。未 bind 时为静态条（无阴影态）。
 * <p>
 * 用法：
 * <pre>
 *   JPanel bar = new JPanel(new BorderLayout(8, 0));   // 标题 + 操作钮
 *   bar.add(new JLabel("工单 WO-2601-001"), BorderLayout.CENTER);
 *   bar.add(btnRow, BorderLayout.EAST);
 *   AstAffix affix = new AstAffix(bar);
 *   affix.bind(scrollPane);
 *   scrollPane.setColumnHeaderView(affix);   // 原生吸顶
 * </pre>
 * <p>
 * V1 边界：吸顶（列头机制）；吸底不做（Swing 无对应原生机制）；无占位动画。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstAffix extends AstContainerComponent {

    /** 被包装内容。 */
    private final JComponent content;
    /** 已绑定的滚动窗格。 */
    private JScrollPane bound;
    /** 视口监听。 */
    private AdjustmentListener spy;
    /** 滚动态（离开顶部）。 */
    private boolean scrolled;

    /**
     * 构造吸顶条。
     *
     * @param content 内容，null 抛 IllegalArgumentException
     */
    public AstAffix(JComponent content) {
        if (content == null) throw new IllegalArgumentException("content must not be null");
        this.content = content;
        setLayout(new BorderLayout());
        add(content, BorderLayout.CENTER);
        syncBorder();
    }

    // ==================== API ====================

    /** @return 被包装内容 */
    public JComponent getContent() { return content; }

    /**
     * 绑定滚动窗格（挂纵向监听——滚动离开顶部即阴影态）。
     *
     * @param sp 滚动窗格，null 抛 IllegalArgumentException；重复 bind 幂等（先解旧）
     */
    public void bind(JScrollPane sp) {
        if (sp == null) throw new IllegalArgumentException("scrollPane must not be null");
        unbind();
        bound = sp;
        spy = new AdjustmentListener() {
            public void adjustmentValueChanged(AdjustmentEvent e) {
                setScrolled(bound.getVerticalScrollBar().getValue() > 0);
            }
        };
        sp.getVerticalScrollBar().addAdjustmentListener(spy);
        setScrolled(sp.getVerticalScrollBar().getValue() > 0);
    }

    /** 解绑（幂等）。 */
    public void unbind() {
        if (bound != null && spy != null) {
            bound.getVerticalScrollBar().removeAdjustmentListener(spy);
        }
        bound = null;
        spy = null;
    }

    /** 滚动态落地 + 重绘。 */
    private void setScrolled(boolean b) {
        if (b == scrolled) return;
        scrolled = b;
        syncBorder();
        repaint();
    }

    /** 滚动态（包私有供自检）。 */
    boolean isScrolled() { return scrolled; }

    /** 底缘边框：滚动态投影线 / 常规 hairline。 */
    private void syncBorder() {
        if (scrolled) {
            setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0,
                            theme().getBorderBase()),
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 2, 0,
                            new Color(0, 0, 0, 28))));
        } else {
            setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0,
                            theme().getBorderBase()),
                    javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0)));
        }
    }

    /** 首选尺寸：内容 + 左右 12px 内距。 */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = content.getPreferredSize();
        return new Dimension(d.width + 24, d.height + 8);
    }

    /** 绘制：内容底板 fillBlank（列头自带底色，滚动态阴影由边框承担）。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(theme().getFillBlank());
            g2.fillRect(0, 0, getWidth(), getHeight());
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（批五十一）：构造 IAE / 内容透传 / 首选尺寸公式 / bind-unbind 幂等 /
     * 滚动联动阴影态（离屏真滚动条置位触发监听）/ 未 bind 静态 / 双主题渲染烟雾。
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
        System.out.println("AstAffix self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造 IAE + 透传 + 尺寸 ----
        threw = false;
        try { new AstAffix(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 内容应 IAE";
        javax.swing.JLabel label = new javax.swing.JLabel("工单 WO-2601-001");
        AstAffix affix = new AstAffix(label);
        assert affix.getContent() == label : "内容透传";
        Dimension expect = label.getPreferredSize();
        Dimension pref = affix.getPreferredSize();
        assert pref.width == expect.width + 24 && pref.height == expect.height + 8
                : "首选尺寸 = 内容 + 内距, got " + pref + " vs " + expect;
        threw = false;
        try { affix.bind(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bind(null) 应 IAE";

        // ---- ② 滚动联动阴影态（离屏真滚动条）----
        JPanel longContent = new JPanel();
        longContent.setPreferredSize(new Dimension(400, 1200));
        JScrollPane sp = new JScrollPane(longContent);
        sp.setSize(420, 200);
        sp.doLayout();
        assert !affix.isScrolled() : "初始非滚动态";
        affix.bind(sp);
        assert !affix.isScrolled() : "顶部仍非滚动态";
        sp.getVerticalScrollBar().setValue(200);   // 离屏直设触发监听
        assert affix.isScrolled() : "滚离顶部应阴影态";
        sp.getVerticalScrollBar().setValue(0);
        assert !affix.isScrolled() : "回顶阴影消";
        // 幂等重绑
        affix.bind(sp);
        affix.unbind();
        affix.unbind();
        sp.getVerticalScrollBar().setValue(300);
        assert !affix.isScrolled() : "解绑后不再联动";

        // ---- ③ 双主题渲染烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstAffix probe = new AstAffix(new javax.swing.JLabel("AFFIX 烟雾"));
                probe.setSize(probe.getPreferredSize());
                probe.doLayout();
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(),
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                int basePx = 0;
                java.awt.Color fb = theme().getFillBlank();
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x += 2) {
                        int px = bi.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) > 200
                                && Math.abs(((px >> 16) & 0xFF) - fb.getRed()) < 10
                                && Math.abs(((px >> 8) & 0xFF) - fb.getGreen()) < 10
                                && Math.abs((px & 0xFF) - fb.getBlue()) < 10) basePx++;
                    }
                }
                assert basePx > 60 : tn + " 底板像素, got " + basePx;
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
        AstAffix host = new AstAffix(new JPanel());
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
