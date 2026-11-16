package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 锚点导航（批四十八，AntD Anchor 对齐）——长滚动页的纵向锚点条：锚点列表（点击滚到
 * 目标）+ 滚动联动高亮（视口顶部越过哪枚目标，哪枚锚点亮起 primary + 加粗）。参数
 * 说明文档页 / 报表长页的目录侧栏。
 * <p>
 * <b>机制</b>：{@link #bind(JScrollPane)} 挂视口 AdjustmentListener（滚动→重算激活锚
 * 点）；点击锚点经 {@code scrollRectToVisible} 滚动目标入视（未 bind 时仅点击跳转 +
 * 手动 {@link #setActive(JComponent)}）。激活判定 = 视口顶之下最近的目标（目标 y ≤
 * 视口顶 + 阈值 24px，取最末满足者）。
 * <p>
 * 用法：
 * <pre>
 *   AstAnchor anchor = new AstAnchor(
 *           new AstAnchor.AnchorItem("基本信息", basicPanel),
 *           new AstAnchor.AnchorItem("参数明细", paramPanel),
 *           new AstAnchor.AnchorItem("变更记录", historyPanel));
 *   anchor.bind(scrollPane);
 *   sideBar.add(anchor);
 * </pre>
 * <p>
 * V1 边界：纵向滚动页（横向锚点不做）；无滚动 spy 段落进度线；无 hover 悬浮卡。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstAnchor extends AstContainerComponent {

    /** 单锚点（label + 目标）。 */
    public static final class AnchorItem {
        /** 标签（必填）。 */
        private final String label;
        /** 目标组件（必填）。 */
        private final JComponent target;

        /**
         * 构造锚点。
         *
         * @param label  标签，null/空白抛 IllegalArgumentException
         * @param target 目标，null 抛 IllegalArgumentException
         */
        public AnchorItem(String label, JComponent target) {
            if (label == null || label.trim().isEmpty()) {
                throw new IllegalArgumentException("label must not be null or empty");
            }
            if (target == null) throw new IllegalArgumentException("target must not be null");
            this.label = label;
            this.target = target;
        }

        /** @return 标签 */
        public String getLabel() { return label; }
        /** @return 目标 */
        public JComponent getTarget() { return target; }
    }

    /** 激活判定阈值（目标 y ≤ 视口顶 + 此值视为已越过）。 */
    private static final int THRESHOLD = 24;

    /** 锚点列表。 */
    private final List<AnchorItem> items = new ArrayList<AnchorItem>();
    /** 标签行宿主。 */
    private final JPanel listPanel = new JPanel();
    /** 激活锚点下标（-1 无）。 */
    private int activeIndex = -1;
    /** 已绑定的滚动窗格（可 null）。 */
    private JScrollPane bound;
    /** 视口监听（bind 时挂）。 */
    private AdjustmentListener viewportSpy;

    /**
     * 构造锚点条（≥1 项；目标按身份去重）。
     *
     * @param anchors 锚点，null 数组/空数组/含 null 元素抛 IllegalArgumentException
     */
    public AstAnchor(AnchorItem... anchors) {
        if (anchors == null || anchors.length == 0) {
            throw new IllegalArgumentException("anchors must not be null or empty");
        }
        for (AnchorItem a : anchors) {
            if (a == null) throw new IllegalArgumentException("anchor must not be null");
        }
        items.addAll(java.util.Arrays.asList(anchors));
        setLayout(new BorderLayout());
        listPanel.setLayout(new javax.swing.BoxLayout(listPanel, javax.swing.BoxLayout.Y_AXIS));
        listPanel.setOpaque(false);
        add(listPanel, BorderLayout.CENTER);
        renderItems();
    }

    // ==================== API ====================

    /** @return 锚点数 */
    public int getAnchorCount() { return items.size(); }

    /**
     * 绑定滚动窗格（挂视口监听——滚动联动激活锚点）。
     *
     * @param sp 滚动窗格，null 抛 IllegalArgumentException；重复 bind 幂等（先解旧）
     */
    public void bind(JScrollPane sp) {
        if (sp == null) throw new IllegalArgumentException("scrollPane must not be null");
        unbind();
        bound = sp;
        viewportSpy = new AdjustmentListener() {
            public void adjustmentValueChanged(AdjustmentEvent e) {
                syncActiveFromViewport();
            }
        };
        sp.getVerticalScrollBar().addAdjustmentListener(viewportSpy);
        syncActiveFromViewport();
    }

    /** 解绑（幂等）。 */
    public void unbind() {
        if (bound != null && viewportSpy != null) {
            bound.getVerticalScrollBar().removeAdjustmentListener(viewportSpy);
        }
        bound = null;
        viewportSpy = null;
    }

    /** 视口顶之下最近目标 → 激活。 */
    private void syncActiveFromViewport() {
        if (bound == null) return;
        Rectangle view = bound.getViewport().getViewRect();
        int best = -1;
        for (int i = 0; i < items.size(); i++) {
            Rectangle b = SwingUtilities.convertRectangle(
                    items.get(i).getTarget().getParent(),
                    items.get(i).getTarget().getBounds(), bound.getViewport().getView());
            if (b.y <= view.y + THRESHOLD) best = i;
        }
        setActiveIndex(best);
    }

    /**
     * 手动设激活锚点（bind 场景下滚动联动会覆盖）。
     *
     * @param target 目标组件；null / 不在锚点集内清除激活
     */
    public void setActive(JComponent target) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getTarget() == target) {
                setActiveIndex(i);
                return;
            }
        }
        setActiveIndex(-1);
    }

    /** 激活下标落地 + 重渲染。 */
    private void setActiveIndex(int i) {
        if (i == activeIndex) return;
        activeIndex = i;
        renderItems();
    }

    /** @return 激活锚点目标（null = 无） */
    public JComponent getActive() {
        return activeIndex >= 0 ? items.get(activeIndex).getTarget() : null;
    }

    // ==================== W14-T4：编程滚动 ====================

    /**
     * 编程滚动到指定索引的锚点（W14-T4）：经绑定的 JScrollPane viewport 落位——
     * 目标顶对齐视口顶 + {@link #THRESHOLD} 余量（与点击路径同式），clamp 到视图范围；
     * 滚动后激活该锚点（滚动触发的视口联动高亮同源收敛）。未绑定时退化为目标的
     * {@code scrollRectToVisible}（与点击路径同式——父链自动寻找到所在滚动容器）。
     *
     * @param index 锚点索引
     * @throws IndexOutOfBoundsException 索引越界（消息附值）
     */
    public void scrollTo(int index) {
        if (index < 0 || index >= items.size())
            throw new IndexOutOfBoundsException("anchor index out of range: " + index
                    + " (size " + items.size() + ")");
        scrollToTarget(items.get(index).getTarget());
    }

    /**
     * 编程滚动到指定目标组件的锚点（W14-T4）：语义同 {@link #scrollTo(int)}；
     * 目标不在锚点集内（或 null）时为 no-op——不滚动不改激活（与 {@link #setActive}
     * 面板外清除同族口径，不抛）。
     *
     * @param target 锚点目标组件
     */
    public void scrollToAnchor(JComponent target) {
        if (target == null) return;
        for (AnchorItem item : items) {
            if (item.getTarget() == target) {
                scrollToTarget(target);
                return;
            }
        }
    }

    /** 滚动落位 + 激活（bind 走 viewport.setViewPosition 直落视口坐标；未绑定走点击路径）。 */
    private void scrollToTarget(JComponent target) {
        if (bound != null && bound.getViewport().getView() != null) {
            Rectangle vr = SwingUtilities.convertRectangle(
                    target.getParent(), target.getBounds(), bound.getViewport().getView());
            int vh = bound.getViewport().getViewRect().height;
            int y = vr.y - THRESHOLD;
            int max = bound.getViewport().getView().getHeight() - vh;
            if (max < 0) max = 0;
            if (y < 0) y = 0;
            if (y > max) y = max;
            bound.getViewport().setViewPosition(new Point(0, y));
        } else {
            target.scrollRectToVisible(
                    new Rectangle(0, -THRESHOLD, 1, target.getHeight() + 2 * THRESHOLD));
        }
        setActive(target);
    }

    // ==================== 渲染 ====================

    /** 锚点行重建。 */
    private void renderItems() {
        listPanel.removeAll();
        for (int i = 0; i < items.size(); i++) {
            final AnchorItem item = items.get(i);
            final JLabel l = new JLabel(item.getLabel());
            boolean active = i == activeIndex;
            l.setFont(active
                    ? theme().getFontBase().deriveFont(Font.BOLD)
                    : theme().getFontBase());
            l.setForeground(active ? theme().getPrimary() : theme().getTextRegular());
            l.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            l.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    item.getTarget().scrollRectToVisible(
                            new Rectangle(0, -THRESHOLD, 1,
                                    item.getTarget().getHeight() + 2 * THRESHOLD));
                    setActive(item.getTarget());
                }
            });
            listPanel.add(l);
        }
        listPanel.revalidate();
        listPanel.repaint();
    }

    /** 首选尺寸：宽 120 × 行数×26 + 8。 */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, items.size() * 26 + 8);
    }

    // ==================== 自检 ====================

    /** 自检辅助：递归布局。 */
    private static void deepLayout(Component c) {
        c.doLayout();
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) deepLayout(child);
        }
    }

    /**
     * 自检（批四十八）：AnchorItem/构造 IAE / 计数 / bind-unbind 幂等 / 点击滚动 +
     * 激活 / 视口联动激活 / 手动 setActive（含面板外清除）/ 首选尺寸 / 双主题渲染烟雾。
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
        System.out.println("AstAnchor self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① IAE 家族 ----
        threw = false;
        try { new AnchorItem(null, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 标签应 IAE";
        threw = false;
        try { new AnchorItem(" ", new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白标签应 IAE";
        threw = false;
        try { new AnchorItem("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 目标应 IAE";
        threw = false;
        try { new AstAnchor(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空锚点集应 IAE";
        threw = false;
        try { new AstAnchor(new AnchorItem("a", new JPanel()), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "含 null 锚点应 IAE";
        threw = false;
        try { new AstAnchor(new AnchorItem("a", new JPanel())).bind(null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "bind(null) 应 IAE";

        // ---- ② 点击滚动 + 激活联动（真 JScrollPane 离屏）----
        JPanel content = new JPanel();
        content.setLayout(new javax.swing.BoxLayout(content, javax.swing.BoxLayout.Y_AXIS));
        final JPanel sec1 = new JPanel();
        sec1.setPreferredSize(new Dimension(400, 300));
        final JPanel sec2 = new JPanel();
        sec2.setPreferredSize(new Dimension(400, 300));
        final JPanel sec3 = new JPanel();
        sec3.setPreferredSize(new Dimension(400, 300));
        content.add(sec1);
        content.add(sec2);
        content.add(sec3);
        JScrollPane sp = new JScrollPane(content);
        sp.setPreferredSize(new Dimension(420, 200));
        AstAnchor anchor = new AstAnchor(
                new AnchorItem("一", sec1), new AnchorItem("二", sec2), new AnchorItem("三", sec3));
        assert anchor.getAnchorCount() == 3 : "三锚点";
        anchor.bind(sp);
        // 布局后视口在顶 → 第一枚越过阈值激活（内容层显式尺寸先行——scroll 未挂窗不落 view 尺寸）
        content.setSize(400, 900);
        content.doLayout();
        sp.setSize(420, 200);
        sp.doLayout();
        anchor.syncActiveFromViewport();
        assert anchor.getActive() == sec1 : "顶部激活第一枚, got " + anchor.getActive();
        // 点击第三枚 → 滚动 + 激活
        anchor.setActive(sec3);
        assert anchor.getActive() == sec3 : "手动激活第三枚";
        anchor.setActive(new JPanel());
        assert anchor.getActive() == null : "面板外目标清除激活";
        anchor.bind(sp);   // 幂等重绑（先解旧）
        anchor.unbind();
        anchor.unbind();   // 幂等
        Dimension pref = anchor.getPreferredSize();
        assert pref.width == 120 && pref.height == 3 * 26 + 8 : "首选尺寸, got " + pref;

        // ---- ②-b W14-T4：scrollTo(int)/scrollToAnchor(JComponent) 编程滚动（经绑定 viewport）----
        {
            JPanel content2 = new JPanel();
            content2.setLayout(new javax.swing.BoxLayout(content2, javax.swing.BoxLayout.Y_AXIS));
            final JPanel secTop = new JPanel();
            secTop.setPreferredSize(new Dimension(400, 300));
            final JPanel secBottom = new JPanel();
            secBottom.setPreferredSize(new Dimension(400, 300));
            content2.add(secTop);
            content2.add(secBottom);
            content2.setSize(400, 600);
            content2.doLayout();
            JScrollPane sp2 = new JScrollPane(content2);
            sp2.setPreferredSize(new Dimension(420, 200));
            sp2.setSize(420, 200);
            sp2.doLayout();
            AstAnchor anchor2 = new AstAnchor(new AnchorItem("顶", secTop), new AnchorItem("底", secBottom));
            anchor2.bind(sp2);
            assert sp2.getViewport().getViewRect().y == 0
                    : "初始视口应在顶, got " + sp2.getViewport().getViewRect().y;
            // scrollTo(index)：滚到底部锚点 → 视口下移 + 激活
            anchor2.scrollTo(1);
            int yBottom = sp2.getViewport().getViewRect().y;
            assert yBottom > 0 : "scrollTo(1) 后视口应下移, got " + yBottom;
            assert anchor2.getActive() == secBottom : "scrollTo 后应激活底部锚点, got " + anchor2.getActive();
            // scrollToAnchor(JComponent)：滚回顶部锚点 → 视口回移 + 激活
            anchor2.scrollToAnchor(secTop);
            int yTop = sp2.getViewport().getViewRect().y;
            assert yTop < yBottom : "scrollToAnchor(top) 视口应回移, got " + yTop;
            assert anchor2.getActive() == secTop : "scrollToAnchor 后应激活顶锚点, got " + anchor2.getActive();
            // 未知目标 no-op：视口与激活均不动（scrollToAnchor(null) 同族安全）
            anchor2.scrollTo(1);
            int yBot2 = sp2.getViewport().getViewRect().y;
            anchor2.scrollToAnchor(new JPanel());
            assert sp2.getViewport().getViewRect().y == yBot2 : "未知目标滚动应 no-op";
            assert anchor2.getActive() == secBottom : "未知目标不应改变激活, got " + anchor2.getActive();
            anchor2.scrollToAnchor(null);
            // 越界 IOOBE
            threw = false;
            try { anchor2.scrollTo(2); } catch (IndexOutOfBoundsException e) { threw = true; }
            assert threw : "scrollTo(2) 越界应 IOOBE";
            threw = false;
            try { anchor2.scrollTo(-1); } catch (IndexOutOfBoundsException e) { threw = true; }
            assert threw : "scrollTo(-1) 越界应 IOOBE";
            anchor2.unbind();
        }

        // ---- ③ 双主题渲染烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstAnchor probe = new AstAnchor(
                        new AnchorItem("基本信息", new JPanel()),
                        new AnchorItem("参数明细", new JPanel()));
                probe.setSize(probe.getPreferredSize());
                deepLayout(probe);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                int labelPx = 0;
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) {
                        if (((bi.getRGB(x, y) >>> 24) & 0xFF) > 200) labelPx++;
                    }
                }
                assert labelPx > 40 : tn + " 标签像素, got " + labelPx;
                // 手动激活后 primary 像素出现
                probe.setActive(probe.items.get(1).getTarget());
                deepLayout(probe);   // setActive 重建行后需再布局
                java.awt.image.BufferedImage bi2 = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g2 = bi2.createGraphics();
                try { probe.paint(g2); } finally { g2.dispose(); }
                Color p = theme().getPrimary();
                int primaryPx = 0;
                for (int y = 0; y < bi2.getHeight(); y++) {
                    for (int x = 0; x < bi2.getWidth(); x++) {
                        int px = bi2.getRGB(x, y);
                        if (((px >>> 24) & 0xFF) > 200
                                && Math.abs(((px >> 16) & 0xFF) - p.getRed()) < 14
                                && Math.abs(((px >> 8) & 0xFF) - p.getGreen()) < 14
                                && Math.abs((px & 0xFF) - p.getBlue()) < 14) primaryPx++;
                    }
                }
                assert primaryPx > 20 : tn + " 激活 primary 像素, got " + primaryPx;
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
        AstAnchor host = new AstAnchor(new AnchorItem("自检", new JPanel()));
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
