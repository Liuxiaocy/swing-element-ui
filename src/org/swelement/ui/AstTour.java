package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Area;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 新手引导（批三十九）——步骤化遮罩高亮引导：半透明暗幕 + 目标组件周界圆角镂空 +
 * 洞旁浮动说明卡（标题/描述/步号 + 上一步/下一步/完成导航）。91 组件演示页与复杂
 * 业务页的首次使用引导。
 * <p>
 * <b>机制</b>：{@link #start(JRootPane)} 换装 RootPane 的 glassPane 为自绘遮罩（对鼠标
 * 全拦截——引导期防误操作，AntD 同口径）；目标无（null）= 居中说明步骤（纯文字引导）。
 * 每帧重算目标 bounds（窗口缩放自适应）；{@link #end()} 还原 glassPane。
 * <p>
 * 用法：
 * <pre>
 *   AstTour tour = new AstTour(
 *           new AstTour.TourStep(filterPanel, "筛选", "按产线/日期过滤工单"),
 *           new AstTour.TourStep(table, "工单表", "双击行进入详情"),
 *           new AstTour.TourStep(null, "完成", "开始使用吧"));
 *   tour.setOnFinished(new Runnable() { public void run() { prefs.markTourDone(); } });
 *   tour.start(frame.getRootPane());
 * </pre>
 * <p>
 * <b>V2（批四十二）</b>：洞内鼠标透传（交互式引导——引导期可直接操作目标）；键盘导航
 * （→/Enter 下一步、← 上一步、Esc 结束——窗口级绑定不依赖焦点）。V1 边界：无自动定位探测（目标由业务
 * 显式给）；单实例（同 RootPane 重入 start 即重建）；无键盘导航（Tab/Enter V2）。
 * <p>
 * <b>W14-T6 扩展</b>：{@link #goTo(int)} 跳步 / {@link #start(JRootPane, int)} 指定起始步 /
 * {@link #setOnStepChange} 步切换回调 / {@link #setShowClose} 步卡 × 关闭钮 /
 * {@link #setMaskBlocking}·{@link #setTargetAreaClickable} 遮罩拦截语义。
 * <p>
 * <b>洞内点击组合语义矩阵</b>（{@code contains} 命中判定，即时生效）：
 * <table border="1">
 *   <tr><th>maskBlocking</th><th>targetAreaClickable</th><th>洞内鼠标</th></tr>
 *   <tr><td>false（默认）</td><td>任意</td><td>透传可点（批四十二 V2 零破坏现状）</td></tr>
 *   <tr><td>true</td><td>false（默认）</td><td>遮罩全拦截，洞仅高亮（引导期防误操作）</td></tr>
 *   <tr><td>true</td><td>true</td><td>洞内恢复透传可点（暗幕仍拦截——两开关互补）</td></tr>
 * </table>
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstTour extends AstDisplayComponent {

    /** 单步引导（target null = 居中说明步骤）。 */
    public static final class TourStep {
        /** 目标组件（null = 居中卡）。 */
        private final JComponent target;
        /** 标题（必填）。 */
        private final String title;
        /** 描述（可空）。 */
        private final String desc;

        /**
         * 构造单步。
         *
         * @param target 目标（null = 居中说明步骤）
         * @param title  标题，null/空白抛 IllegalArgumentException
         * @param desc   描述，可空
         */
        public TourStep(JComponent target, String title, String desc) {
            if (title == null || title.trim().isEmpty()) {
                throw new IllegalArgumentException("title must not be null or empty");
            }
            this.target = target;
            this.title = title;
            this.desc = desc;
        }

        /** @return 目标（null = 居中步骤） */
        public JComponent getTarget() { return target; }
        /** @return 标题 */
        public String getTitle() { return title; }
        /** @return 描述（null = 未设） */
        public String getDesc() { return desc; }
    }

    /** 引导步骤（数据源）。 */
    private final List<TourStep> steps = new ArrayList<TourStep>();
    /** 当前步下标。 */
    private int index;
    /** 遮罩（挂 glassPane 的自绘面板）。 */
    private Overlay overlay;
    /** 被换下的原 glassPane（end 还原）。 */
    private Component originalGlass;
    /** 缩放监听（start 挂 / end 摘——批五十四审查 R1：反复引导不泄漏）。 */
    private java.awt.event.ComponentListener resizeSpy;
    /** 宿主 RootPane。 */
    private JRootPane root;
    /** 完成回调。 */
    private Runnable onFinished;
    /** 进行中。 */
    private boolean active;
    /** 步切换回调（W14-T6）：每次实际展示步变化（start/goTo/next/previous）以新下标触发；null 无回调。 */
    private java.util.function.Consumer<Integer> onStepChange;
    /** 步卡 × 关闭钮显隐（W14-T6，默认 false——不挂零变化）。 */
    private boolean showClose;
    /**
     * 遮罩全拦截（W14-T6，默认 false）。false = 洞内透传（批四十二 V2 既有零破坏）；
     * true = 遮罩全拦截、洞仅高亮（配合 {@link #targetAreaClickable} 见组合语义矩阵）。
     */
    private boolean maskBlocking;
    /**
     * 洞内目标可点（W14-T6，默认 false）。与 {@link #maskBlocking} 互补：
     * blocking=true 且本开关 true 时洞内恢复透传可点（组合语义矩阵见类 javadoc）。
     */
    private boolean targetAreaClickable;

    /**
     * 构造引导（≥1 步）。
     *
     * @param tourSteps 步骤，null 数组/空数组/含 null 元素抛 IllegalArgumentException
     */
    public AstTour(TourStep... tourSteps) {
        if (tourSteps == null || tourSteps.length == 0) {
            throw new IllegalArgumentException("steps must not be null or empty");
        }
        for (TourStep s : tourSteps) {
            if (s == null) throw new IllegalArgumentException("step must not be null");
        }
        steps.addAll(java.util.Arrays.asList(tourSteps));
    }

    /** @return 步数 */
    public int getStepCount() { return steps.size(); }

    /** @return 当前步下标 */
    public int getCurrentIndex() { return index; }

    /** @return 进行中 */
    public boolean isActive() { return active; }

    /**
     * 设完成回调（完成或 {@link #end()} 中止均触发；null 清除）。
     *
     * @param r 回调
     */
    public void setOnFinished(Runnable r) {
        this.onFinished = r;
    }

    /**
     * 开始引导（换装 glassPane 遮罩；进行中重复调用即重建）。从第 0 步起步。
     *
     * @param rootPane 宿主 RootPane，null 抛 IllegalArgumentException
     */
    public void start(JRootPane rootPane) {
        start(rootPane, 0);
    }

    /**
     * 开始引导并指定起始步（W14-T6）：换装与 {@link #start(JRootPane)} 完全同链，
     * 区别仅首屏直接落在 {@code startIdx} 步（说明卡/洞/步号按该步装配）。
     *
     * @param rootPane 宿主 RootPane，null 抛 IllegalArgumentException
     * @param startIdx 起始步下标（[0, 步数)；越界抛 IllegalArgumentException）
     * @throws IllegalArgumentException rootPane 为 null 或 startIdx 越界
     */
    public void start(JRootPane rootPane, int startIdx) {
        if (rootPane == null) throw new IllegalArgumentException("rootPane must not be null");
        if (startIdx < 0 || startIdx >= steps.size()) {
            throw new IllegalArgumentException("startIdx out of range [0," + steps.size() + "): " + startIdx);
        }
        if (active) end();
        root = rootPane;
        index = startIdx;
        originalGlass = rootPane.getGlassPane();
        overlay = new Overlay();
        rootPane.setGlassPane(overlay);
        overlay.setVisible(true);
        overlay.setBounds(0, 0, rootPane.getWidth(), rootPane.getHeight());   // 首步布局前显式落界（glassPane 布局前 0×0 会让卡走钳位分支）
        resizeSpy = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (overlay != null) overlay.refresh();
            }
        };
        rootPane.addComponentListener(resizeSpy);
        active = true;
        refreshStep();
    }

    // ==================== 步导航扩展（W14-T6） ====================

    /**
     * 跳转到指定步（立即重挂说明卡/洞）。未进行中或下标越界为 no-op（与 next/previous
     * 边界静默同口径）；跳转触发 {@link #setOnStepChange} 回调。
     *
     * @param idx 目标步下标
     */
    public void goTo(int idx) {
        if (!active || idx < 0 || idx >= steps.size() || idx == index) return;
        index = idx;
        refreshStep();
    }

    /**
     * 设步切换回调（W14-T6）：每次实际展示步变化（start/goTo/next/previous）以
     * <b>新下标</b>触发；end 不触发（完成走 {@link #setOnFinished}）。null 清除。
     *
     * @param r 回调（payload = 新步下标）
     */
    public void setOnStepChange(java.util.function.Consumer<Integer> r) {
        this.onStepChange = r;
    }

    /**
     * 设步卡 × 关闭钮显隐（W14-T6，默认 false）。true 时每步说明卡右上角挂 ×，
     * 点击 = {@link #end()}（触发 onFinished）。下次步卡装配生效（start/切步时）。
     *
     * @param b 是否显示 × 关闭钮
     */
    public void setShowClose(boolean b) {
        this.showClose = b;
    }

    /**
     * 设遮罩是否全拦截（W14-T6）。默认 false = 洞内透传（批四十二 V2 既有行为，零破坏）；
     * true = 遮罩全拦截、洞仅高亮，但 {@link #setTargetAreaClickable(boolean)} 为 true 时
     * 洞内恢复可点（组合语义矩阵见类 javadoc）。即时生效。
     *
     * @param b 是否全拦截
     */
    public void setMaskBlocking(boolean b) {
        this.maskBlocking = b;
    }

    /**
     * 设洞内目标是否可点（W14-T6，默认 false）。与 {@link #setMaskBlocking(boolean)} 互补：
     * blocking=true 时本开关 true 让洞内恢复透传可点（引导期既拦截暗幕又放行目标交互）。
     * 即时生效。
     *
     * @param b 洞内是否可点
     */
    public void setTargetAreaClickable(boolean b) {
        this.targetAreaClickable = b;
    }

    /** 步切换刷新（重挂说明卡 + 步切换回调）。 */
    private void refreshStep() {
        overlay.showStep(steps.get(index), index, steps.size());
        java.util.function.Consumer<Integer> r = onStepChange;
        if (r != null) r.accept(index);
    }

    /** 下一步（末步 = 完成收口）。 */
    public void next() {
        if (!active) return;
        if (index < steps.size() - 1) {
            index++;
            refreshStep();
        } else {
            end();
        }
    }

    /** 上一步（首步无效）。 */
    public void previous() {
        if (!active || index == 0) return;
        index--;
        refreshStep();
    }

    /** 结束引导（还原 glassPane + 触发完成回调；幂等）。 */
    public void end() {
        if (!active) return;
        active = false;
        if (overlay != null) {
            overlay.setVisible(false);
            overlay = null;
        }
        if (root != null) {
            if (resizeSpy != null) {
                root.removeComponentListener(resizeSpy);   // R1：成对摘除
                resizeSpy = null;
            }
            root.setGlassPane(originalGlass != null ? originalGlass : new JPanel());
            if (originalGlass != null) {
                originalGlass.setVisible(false);   // R2：空引用防护（原 glass 为 null 的窗）
            }
            root = null;
        }
        if (onFinished != null) onFinished.run();
    }

    // ==================== 遮罩 ====================

    /** 遮罩面板：暗幕 + 镂空 + 说明卡（鼠标全拦截）。 */
    private class Overlay extends JPanel {
        /** 镂空外扩（px）。 */
        private static final int HOLE_PAD = 8;
        /** 镂空圆角。 */
        private static final int HOLE_ARC = 10;
        /** 卡宽。 */
        private static final int CARD_W = 300;
        /** 卡与洞间距。 */
        private static final int CARD_GAP = 14;

        /** 当前步说明卡（null = 未挂）。 */
        private JPanel card;

        Overlay() {
            setLayout(null);
            setOpaque(false);
            // V2 键盘导航（批四十二）：窗口级绑定（不依赖焦点——洞内透传后焦点可在目标上）
            javax.swing.InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
            javax.swing.ActionMap am = getActionMap();
            im.put(javax.swing.KeyStroke.getKeyStroke("RIGHT"), "tour-next");
            im.put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "tour-next");
            im.put(javax.swing.KeyStroke.getKeyStroke("LEFT"), "tour-prev");
            im.put(javax.swing.KeyStroke.getKeyStroke("ESCAPE"), "tour-end");
            am.put("tour-next", new javax.swing.AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { next(); }
            });
            am.put("tour-prev", new javax.swing.AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { previous(); }
            });
            am.put("tour-end", new javax.swing.AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { end(); }
            });
        }

        /** V2 洞内透传（批四十二）：洞内返回 false（鼠标落到目标组件——交互式引导）；
         *  说明卡区域恒 true（卡上按钮可点）。
         *  W14-T6 组合语义矩阵：默认（blocking=false）洞内透传零破坏；blocking=true 洞内
         *  全拦截（仅高亮）；blocking=true 且 targetAreaClickable=true 洞内恢复透传可点。 */
        @Override
        public boolean contains(int x, int y) {
            if (card != null && card.getBounds().contains(x, y)) return true;
            Rectangle hole = holeBounds(steps.isEmpty() ? null : steps.get(index));
            if (hole != null && hole.contains(x, y) && (!maskBlocking || targetAreaClickable)) return false;
            return super.contains(x, y);
        }

        /** 步展示：重挂说明卡。 */
        void showStep(TourStep step, int idx, int total) {
            removeAll();
            card = buildCard(step, idx, total);
            add(card);
            layoutCard(step);
            repaint();
        }

        void refresh() {
            if (card != null && getComponentCount() > 0) {
                layoutCard(steps.isEmpty() ? null : steps.get(index));
                repaint();
            }
        }

        /** 说明卡定位：洞下方优先，放不下转上方（钳入视口）；目标 null = 居中。
         *  描述行高由 buildCard 的显式 <br> 折行保证（偏好尺寸一步到位）。 */
        private void layoutCard(TourStep step) {
            Rectangle hole = holeBounds(step);
            int ch = card.getPreferredSize().height;
            int x, y;
            if (hole == null) {   // 居中
                x = (getWidth() - CARD_W) / 2;
                y = (getHeight() - ch) / 2;
            } else {
                x = hole.x + (hole.width - CARD_W) / 2;
                y = hole.y + hole.height + CARD_GAP;
                if (y + ch > getHeight()) y = hole.y - ch - CARD_GAP;
                if (y < 0) y = CARD_GAP;
                x = Math.max(CARD_GAP, Math.min(x, getWidth() - CARD_W - CARD_GAP));
            }
            card.setBounds(x, y, CARD_W, ch);
            layoutDeep(card);
        }

        /** 目标在遮罩坐标系的 bounds（外扩 + null 处理）。 */
        private Rectangle holeBounds(TourStep step) {
            if (step == null || step.getTarget() == null || !step.getTarget().isShowing()) return null;
            Rectangle b = step.getTarget().getBounds();
            Rectangle r = SwingUtilities.convertRectangle(
                    step.getTarget().getParent(), b, this);
            r.grow(HOLE_PAD, HOLE_PAD);
            return r;
        }

        /** 暗幕 + 圆角镂空。 */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                Area mask = new Area(new Rectangle(0, 0, getWidth(), getHeight()));
                Rectangle hole = holeBounds(steps.isEmpty() ? null : steps.get(index));
                if (hole != null) {
                    mask.subtract(new Area(new RoundRectangle2D.Double(
                            hole.x, hole.y, hole.width, hole.height, HOLE_ARC, HOLE_ARC)));
                }
                g2.setColor(new Color(0, 0, 0, 115));
                g2.fill(mask);
                if (hole != null) {   // 洞描边（高亮）
                    g2.setColor(new Color(255, 255, 255, 90));
                    g2.draw(new RoundRectangle2D.Double(
                            hole.x, hole.y, hole.width, hole.height, HOLE_ARC, HOLE_ARC));
                }
            } finally {
                g2.dispose();
            }
        }

        /** 说明卡：标题 + 描述 + 步号 + 导航钮。 */
        private JPanel buildCard(final TourStep step, final int idx, final int total) {
            JPanel p = new JPanel(new BorderLayout(0, 6));
            p.setBackground(theme().getFillBlank());
            p.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(theme().getBorderBase()),
                    javax.swing.BorderFactory.createEmptyBorder(12, 14, 10, 14)));
            // 头：标题 + 步号（+ × 关闭钮——setShowClose(true) 时，W14-T6）
            JPanel head = new JPanel(new BorderLayout(8, 0));
            head.setOpaque(false);
            JLabel title = new JLabel(step.getTitle());
            title.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
            title.setForeground(theme().getTextPrimary());
            head.add(title, BorderLayout.CENTER);
            JLabel no = new JLabel(AstMessages.getFmt("tour.step-of", idx + 1, total));
            no.setFont(theme().getFontBase());
            no.setForeground(theme().getTextSecondary());
            JPanel headEast = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            headEast.setOpaque(false);
            headEast.add(no);
            if (showClose) {
                AstCloseButton closeBtn = new AstCloseButton();
                closeBtn.setOnClose(new Runnable() { public void run() { end(); } });
                headEast.add(closeBtn);
            }
            head.add(headEast, BorderLayout.EAST);
            p.add(head, BorderLayout.NORTH);
            // 描述：<html> 自动换行的视图是 paint 时才建的——布局阶段偏好尺寸恒为单行
            // 口径，两行文本会被压进单行高（上下截断，目标三实证）。构建时按字体度量
            // 显式折行（<br>），偏好尺寸一步到位、与 paint 时序解耦。
            if (step.getDesc() != null && !step.getDesc().isEmpty()) {
                JLabel desc = new JLabel("<html>" + wrapDescHtml(step.getDesc(),
                        CARD_W - 2 * 15, getFontMetrics(theme().getFontBase())) + "</html>");
                desc.setFont(theme().getFontBase());
                desc.setForeground(theme().getTextRegular());
                p.add(desc, BorderLayout.CENTER);
            }
            // 导航
            JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            nav.setOpaque(false);
            if (idx > 0) {
                AstButton prev = new AstButton(AstMessages.get("tour.btn-prev"),
                        AstButton.Type.DEFAULT, true);
                prev.addActionListener(new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) { previous(); }
                });
                nav.add(prev);
            }
            AstButton next = new AstButton(idx == total - 1
                            ? AstMessages.get("tour.btn-done") : AstMessages.get("tour.btn-next"),
                    AstButton.Type.PRIMARY, false);
            next.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { next(); }
            });
            nav.add(next);
            p.add(nav, BorderLayout.SOUTH);
            return p;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(1, 1);   // glassPane 布局不受限
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检（批三十九）：TourStep IAE / 构造 IAE / 真窗 start（glassPane 换装 + 遮罩可见）/
     * 说明卡装配（标题/步号/导航钮显隐）/ next·previous 游标 / 末步 next = 完成收口回调 /
     * end 还原 glassPane + 幂等。EDT 岛（真窗）。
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
        System.out.println("AstTour self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① IAE 家族 ----
        threw = false;
        try { new TourStep(null, null, "d"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 标题应 IAE";
        threw = false;
        try { new TourStep(null, " ", "d"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空白标题应 IAE";
        threw = false;
        try { new AstTour(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空步骤集应 IAE";
        threw = false;
        try { new AstTour(new TourStep(null, "t", null), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "含 null 步应 IAE";
        AstTour tour = new AstTour(
                new TourStep(null, "一步", null),
                new TourStep(null, "二步", "描述"),
                new TourStep(null, "三步", null));
        assert tour.getStepCount() == 3 && !tour.isActive() : "基础访问器";

        // ---- ② 真窗 start/end 全流程 ----
        JFrame frame = new JFrame("tour-selfcheck");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        javax.swing.JLabel target = new javax.swing.JLabel("内容区");
        frame.getContentPane().add(target, BorderLayout.CENTER);
        frame.setSize(480, 320);
        frame.setLocationRelativeTo(null);
        Component originalGlass = frame.getRootPane().getGlassPane();
        try {
            final boolean[] finished = {false};
            tour.setOnFinished(new Runnable() { public void run() { finished[0] = true; } });
            tour.start(frame.getRootPane());
            assert tour.isActive() : "start 后进行中";
            Component glassNow = frame.getRootPane().getGlassPane();
            assert glassNow != originalGlass && glassNow.isVisible() : "glassPane 换装且可见";
            // 步 1：首步无「上一步」，有「下一步」
            assert tour.getCurrentIndex() == 0 : "首步";
            int btns1 = countDescendants(glassNow, AstButton.class);
            assert btns1 == 1 : "首步恰一导航钮, got " + btns1;
            // 游标
            tour.next();
            assert tour.getCurrentIndex() == 1 : "next 前进";
            int btns2 = countDescendants(glassNow, AstButton.class);
            assert btns2 == 2 : "中间步两钮（上一步+下一步）, got " + btns2;
            assert descendantsLaid(firstCard(glassNow))
                    : "步 2 卡子件应全部布局（非 0×0）——换卡后无验证通道回归（demo 白卡空白实证）";
            tour.previous();
            assert tour.getCurrentIndex() == 0 : "previous 回退";
            tour.previous();
            assert tour.getCurrentIndex() == 0 : "首步 previous 无效";
            // 末步 next = 完成收口
            tour.next();
            tour.next();
            assert tour.getCurrentIndex() == 2 : "到末步";
            int btns3 = countDescendants(frame.getRootPane().getGlassPane(), AstButton.class);
            assert btns3 == 2 : "末步两钮（上一步+完成）";
            assert descendantsLaid(firstCard(frame.getRootPane().getGlassPane())) : "末步卡子件布局";
            tour.next();   // 末步 → end
            assert !tour.isActive() : "末步 next 完成";
            assert finished[0] : "完成回调触发";
            Component glassAfter = frame.getRootPane().getGlassPane();
            assert glassAfter == originalGlass : "glassPane 还原";
            // 幂等
            tour.end();
            assert !tour.isActive() && finished[0] : "end 幂等";
        } finally {
            frame.dispose();
        }

        // ---- ③ V2（批四十二）：洞内透传 + 键盘导航 ----
        JFrame frame2 = new JFrame("tour-v2");
        frame2.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        final javax.swing.JLabel focus = new javax.swing.JLabel("目标");
        focus.setPreferredSize(new Dimension(120, 40));
        // FlowLayout 包一层保小尺寸（裸 NORTH/CENTER 会被 BorderLayout 拉满致洞≈全窗、
        // 卡钳位后盖洞——语义上卡优先可点，但测试需要洞与卡分离的干净布局）
        JPanel north = new JPanel(new FlowLayout(FlowLayout.LEFT));
        north.setOpaque(false);
        north.add(focus);
        frame2.getContentPane().add(north, BorderLayout.NORTH);
        frame2.setSize(400, 260);
        frame2.setLocationRelativeTo(null);
        frame2.setVisible(true);
        try {
            AstTour t2 = new AstTour(new TourStep(focus, "目标步", "d"));
            t2.start(frame2.getRootPane());
            java.awt.Rectangle hole = t2.overlay.holeBounds(t2.steps.get(0));
            assert hole != null && hole.width > 0 : "目标可见时洞非空";
            // 洞中心透传（contains=false——事件落到目标）；说明卡区域恒 true
            assert !t2.overlay.contains(hole.x + hole.width / 2, hole.y + hole.height / 2)
                    : "洞内应透传（洞心不在卡上时）";
            // 洞外暗幕拦截：右下角（洞在左上、卡在上方带）
            assert t2.overlay.contains(t2.overlay.getWidth() - 10, t2.overlay.getHeight() - 10)
                    : "洞外暗幕拦截";
            // 键盘绑定四键（窗口级）
            javax.swing.InputMap im = t2.overlay.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
            assert im.keys() != null && im.keys().length >= 4 : "四键绑定, got "
                    + (im.keys() == null ? 0 : im.keys().length);
            // Esc 动作直调 = end
            t2.overlay.getActionMap().get("tour-end").actionPerformed(null);
            assert !t2.isActive() : "Esc 动作收口";
        } finally {
            frame2.dispose();
        }

        // ---- ②c 长描述折行（批六十七回归）：<br> 显式折行 → 卡高自适应，不再上下截断 ----
        JFrame frame4 = new JFrame("tour-wrap");
        frame4.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame4.setSize(400, 300);
        AstTour t4 = new AstTour(new TourStep(null, "导出",
                "CSV / TSV / Excel / HTML / 打印五路导出与打印预览说明文本"));
        t4.start(frame4.getRootPane());
        JLabel html4 = findHtmlLabel(firstCard(frame4.getRootPane().getGlassPane()));
        assert html4 != null && html4.getPreferredSize().height > 30
                : "长描述应折为多行, got " + (html4 == null ? -1 : html4.getPreferredSize().height);
        assert html4.getHeight() >= html4.getPreferredSize().height
                : "描述行高应容纳折行文本（不上下截断）: " + html4.getHeight()
                + " < pref " + html4.getPreferredSize().height;
        t4.end();
        frame4.dispose();
        // 折行器纯函数锚：超宽断行 + HTML 转义
        java.awt.FontMetrics fm4 = new JLabel().getFontMetrics(theme().getFontBase());
        assert wrapDescHtml("AAAA BBBB", 40, fm4).contains("<br>") : "超宽应断行";
        assert wrapDescHtml("<b>&", 4000, fm4).equals("&lt;b&gt;&amp;") : "应转义";

        // ---- ②b R1 复审断言：反复 start/end 监听成对（rootPane 监听数不增长）----
        JFrame frame3 = new JFrame("tour-leak");
        frame3.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame3.getContentPane().add(new JPanel(), BorderLayout.CENTER);
        frame3.setSize(300, 200);
        AstTour t3 = new AstTour(new TourStep(null, "s", null));
        int before3 = frame3.getRootPane().getComponentListeners().length;
        for (int i = 0; i < 5; i++) {
            t3.start(frame3.getRootPane());
            t3.end();
        }
        int after3 = frame3.getRootPane().getComponentListeners().length;
        assert after3 == before3 : "R1 反复引导监听不泄漏, before=" + before3 + " after=" + after3;
        frame3.dispose();

        // ---- W14-T6：goTo / start(root,startIdx) / setOnStepChange / setShowClose / setMaskBlocking / setTargetAreaClickable ----
        JFrame frame6 = new JFrame("tour-t6");
        frame6.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        final javax.swing.JLabel focus6 = new javax.swing.JLabel("目标");
        focus6.setPreferredSize(new Dimension(120, 40));
        // 与 frame2 同构布局（NORTH FlowLayout 保小尺寸）——洞心不落说明卡的干净几何前提同款
        JPanel north6 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        north6.setOpaque(false);
        north6.add(focus6);
        frame6.getContentPane().add(north6, BorderLayout.NORTH);
        frame6.setSize(400, 260);
        frame6.setLocationRelativeTo(null);
        frame6.setVisible(true);
        try {
            AstTour t6 = new AstTour(new TourStep(focus6, "步一", "d"),
                    new TourStep(null, "步二", null), new TourStep(focus6, "步三", null));
            final java.util.List<Integer> stepEvents6 = new java.util.ArrayList<Integer>();
            t6.setOnStepChange(new java.util.function.Consumer<Integer>() {
                public void accept(Integer idx) { stepEvents6.add(idx); }
            });
            t6.start(frame6.getRootPane());
            assert stepEvents6.size() == 1 && stepEvents6.get(0) == 0 : "start 应以起始步触发 onStepChange";
            t6.goTo(2);
            assert t6.getCurrentIndex() == 2 : "goTo 应跳步并挂 refreshStep";
            assert stepEvents6.get(stepEvents6.size() - 1) == 2 : "goTo 应触发 onStepChange";
            t6.goTo(-1);
            t6.goTo(3);
            assert t6.getCurrentIndex() == 2 : "goTo 越界应 no-op";
            t6.previous();
            assert t6.getCurrentIndex() == 1 : "previous 照常";
            assert stepEvents6.get(stepEvents6.size() - 1) == 1 : "previous 应触发 onStepChange";
            t6.end();
            // start(root, startIdx) 起始步
            t6.start(frame6.getRootPane(), 1);
            assert t6.isActive() && t6.getCurrentIndex() == 1 : "start(root,startIdx) 起始步生效";
            boolean sidxThrew = false;
            try { t6.start(frame6.getRootPane(), 3); } catch (IllegalArgumentException e) { sidxThrew = true; }
            assert sidxThrew : "start 越界起始步应 IAE";
            sidxThrew = false;
            try { t6.start(frame6.getRootPane(), -1); } catch (IllegalArgumentException e) { sidxThrew = true; }
            assert sidxThrew : "start 负起始步应 IAE";
            t6.end();
            // setShowClose：步卡 × 钮 → 直派监听（= 用户点击）→ end + onFinished
            final boolean[] fin6 = {false};
            AstTour t6c = new AstTour(new TourStep(null, "s", null));
            t6c.setShowClose(true);
            t6c.setOnFinished(new Runnable() { public void run() { fin6[0] = true; } });
            t6c.start(frame6.getRootPane());
            Component glass6 = frame6.getRootPane().getGlassPane();
            int closeBtns = countDescendants(glass6, AstCloseButton.class);
            assert closeBtns >= 1 : "showClose(true) 步卡应挂 × 钮, got " + closeBtns;
            AstCloseButton cb6 = findCloseButton(glass6);
            assert cb6 != null && cb6.getActionListeners().length >= 1 : "× 钮应挂关闭回调";
            cb6.getActionListeners()[0].actionPerformed(null);
            assert !t6c.isActive() && fin6[0] : "× 点击 = end + onFinished";
            // 对照：默认不挂 ×（零变化）
            AstTour t6d = new AstTour(new TourStep(null, "s", null));
            t6d.start(frame6.getRootPane());
            assert countDescendants(frame6.getRootPane().getGlassPane(), AstCloseButton.class) == 0
                    : "默认步卡不挂 ×（零变化）";
            t6d.end();
            // maskBlocking × targetAreaClickable 组合语义矩阵（洞内判定）
            AstTour t6m = new AstTour(new TourStep(focus6, "s", "d"));
            t6m.start(frame6.getRootPane());
            java.awt.Rectangle hole6 = t6m.overlay.holeBounds(t6m.steps.get(0));
            assert hole6 != null && hole6.width > 0 : "目标可见洞非空";
            int hcx6 = hole6.x + hole6.width / 2, hcy6 = hole6.y + hole6.height / 2;
            assert !t6m.overlay.contains(hcx6, hcy6) : "默认 blocking=false 洞内透传（零破坏）";
            t6m.setMaskBlocking(true);
            assert t6m.overlay.contains(hcx6, hcy6) : "blocking=true 洞内全拦截（仅高亮）";   // 变异删分支在此红
            t6m.setTargetAreaClickable(true);
            assert !t6m.overlay.contains(hcx6, hcy6) : "blocking+targetAreaClickable 洞内可点（互补）";
            t6m.setTargetAreaClickable(false);
            t6m.setMaskBlocking(false);
            assert !t6m.overlay.contains(hcx6, hcy6) : "复位默认透传";
            t6m.end();
        } finally {
            frame6.dispose();
        }

        // ---- ③ 窗外 start IAE ----
        threw = false;
        try { tour.start(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null rootPane 应 IAE";
    }

    /** 递归 doLayout：showStep 换卡后无验证通道（glassPane 安装验证只在首步发生一次），
     *  不补布局则子件 0×0——卡只剩白底，标题 / 步号 / 描述 / 导航钮全不可见（demo 实证
     *  步 2 起白卡空白）。peer-free：离屏 / 已显示同口径，refresh() 缩放路径同享。 */
    private static void layoutDeep(Component c) {
        if (c instanceof java.awt.Container) {
            ((java.awt.Container) c).doLayout();
            for (Component ch : ((java.awt.Container) c).getComponents()) layoutDeep(ch);
        }
    }

    /** 描述预折行：按可用宽与字体度量贪心断行（&lt;&gt;&amp; 转义、&lt;br&gt; 连接）；
     *  单字符超宽也强制落行防死循环；行首不吞空格。 */
    static String wrapDescHtml(String text, int wrapWidth, java.awt.FontMetrics fm) {
        StringBuilder out = new StringBuilder();
        int lineW = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            String esc;
            int w;
            if (cp == '<') { esc = "&lt;"; w = fm.stringWidth("<"); }
            else if (cp == '>') { esc = "&gt;"; w = fm.stringWidth(">"); }
            else if (cp == '&') { esc = "&amp;"; w = fm.stringWidth("&"); }
            else { esc = new String(java.lang.Character.toChars(cp)); w = fm.stringWidth(esc); }
            if (lineW > 0 && lineW + w > wrapWidth) {
                out.append("<br>");
                lineW = 0;
                if (cp == ' ') { i += java.lang.Character.charCount(cp); continue; }
            }
            out.append(esc);
            lineW += w;
            i += java.lang.Character.charCount(cp);
        }
        return out.toString();
    }

    /** 自检辅助：glassPane 上首件（= 说明卡）。 */
    private static Component firstCard(Component glass) {
        if (glass instanceof java.awt.Container
                && ((java.awt.Container) glass).getComponentCount() > 0) {
            return ((java.awt.Container) glass).getComponent(0);
        }
        return null;
    }

    /** 自检辅助：首个 <html> 文本标签（描述标签）。 */
    private static JLabel findHtmlLabel(Component c) {
        if (c instanceof JLabel) {
            String s = ((JLabel) c).getText();
            if (s != null && s.startsWith("<html>")) return (JLabel) c;
        }
        if (c instanceof java.awt.Container) {
            for (Component ch : ((java.awt.Container) c).getComponents()) {
                JLabel r = findHtmlLabel(ch);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 自检辅助：子孙全部非 0×0（换卡布局回归——此前只数结构不断言 bounds 的漏洞）。 */
    private static boolean descendantsLaid(Component c) {
        if (c == null) return false;
        if (c instanceof java.awt.Container) {
            for (Component ch : ((java.awt.Container) c).getComponents()) {
                if (ch.getWidth() <= 0 || ch.getHeight() <= 0) return false;
                if (!descendantsLaid(ch)) return false;
            }
        }
        return true;
    }

    /** 自检辅助：统计子孙中指定类实例数。 */
    private static int countDescendants(Component c, Class<? extends Component> type) {
        int n = 0;
        if (type.isInstance(c)) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countDescendants(child, type);
            }
        }
        return n;
    }

    /** 自检辅助：首个 AstCloseButton 实例（showClose × 钮直派用）。 */
    private static AstCloseButton findCloseButton(Component c) {
        if (c instanceof AstCloseButton) return (AstCloseButton) c;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                AstCloseButton r = findCloseButton(child);
                if (r != null) return r;
            }
        }
        return null;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstTour host = new AstTour(new TourStep(null, "自检", null));
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含真窗的重量级自检显式退出——库内既定口径
    }
}
