package org.swelement.ui;

import org.swelement.chart.ChartPalette;
import org.swelement.chart.LinearScale;
import org.swelement.chart.SankeyData;
import org.swelement.chart.SankeyLayout;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 桑基图（V5 spec §5.3）：{@link SankeyLayout#layout} 列分层布局平移 (pad,pad) 绘制——
 * 节点矩形（色板按节点声明序着色，1px fillBlank 描边）；节点名标签（caption 字体 +
 * {@link #labelTextColor()} 本地策略：首列在节点右侧、末列在左侧、中列右侧，垂直居中）；
 * 流量连线「带状贝塞尔」——每段上下沿各一条三次贝塞尔（moveTo(sx,sy0) → ctrl (midX,sy0)/(midX,ty0)
 * → lineTo(tx,ty0)，下沿反向）Path2D 围合填充（midX = (sx+tx)/2），颜色 = 源节点色板色
 * alpha 0.35（withAlpha）。
 * <p>T6 注意项（消费侧重排）：布局对目标侧 attach 按入边声明序分配，重心松弛后声明序可能
 * 与源节点视觉序相反导致缎带交叉——本组件在消费前按源侧 y 中心对同一目标节点的各段重排
 * （保持各段目标侧宽不变、从节点顶无缝平铺），{@link SankeyLayout} 输出不被修改。
 * <p>交互：hover 节点 → tooltip「名称 + 吞吐」；hover 连线 → 「src → dst + 值」；命中测试
 * 节点优先，连线取鼠标 x 处缎带 y 带（源/目标端中心与半宽线性插值，x=midX 时恰为贝塞尔
 * 中点带）；列内 Σh 可超组件高（T6 已知）按布局输出直接绘制。
 * <p><b>数据变更自动重排（W16-T4）</b>：本组件订阅 {@link SankeyData#addListener}——
 * {@code dataChanged} 每变异一发，消费侧<b>惰性失效</b>（置脏标志不立即重排）+ EDT
 * <b>合并去抖</b>（javax.swing.Timer 单发 restart——连续多变异合并为一次重排 + 恰一次
 * repaint）；{@link #refresh()} 为手动立即重排口。重排后 W6 点击/hover 命中态随新布局
 * <b>同步重建</b>（缓存清除后单次 repaint 的 paint 期重登 lastLayout/lastRibbons/
 * lastNodeNames，缓存未重建的陈旧窗口由 hitNode/hitRibbon 既有陈旧布局守卫兜底，
 * 不得在 Swing 监听器内派发失配节点/链接）。
 * <p>动画："fade" 通道（{@code theme().getAnimSlow()} 慢档，AstTreemap/AstFunnel 同源，
 * Easing::easeOut）alpha 渐入；文字不参与 alpha（非文字豁免先例，AstTreemap 同款）。
 * 无 zoom/brush 语义。
 */
public class AstSankey extends AstDisplayComponent {

    private static final String A_FADE = "fade";
    /** 节点矩形宽（评审轻微-10：spec §5.3 原 14px 偏小，18px 对齐 ECharts nodeWidth 20 惯例量级）。 */
    private static final int NODE_W = 18;
    /** 同列节点间距（spec §5.3 固定 8，与 layout 调用共用）。 */
    private static final int LINK_GAP = 8;
    /** 缎带填充 alpha（spec：源色 alpha 0.35）。 */
    private static final float RIBBON_ALPHA = 0.35f;
    /** 标签与节点边缘的最小留白（px）。 */
    private static final int LABEL_MARGIN = 6;
    /** 连线命中容差（px）。 */
    private static final int HIT_TOL = 2;
    /** tooltip 值格式化步长（最多 3 位小数，去尾零）。 */
    private static final double TICK_STEP = 0.001d;
    /** 数据变更重排合并去抖窗口（ms，W16-T4）：单发 javax.swing.Timer restart 合并连发变异。 */
    private static final int RELAYOUT_DEBOUNCE_MS = 30;

    /** 当前数据（构造后非 null）。 */
    private SankeyData data;
    /** 布局缓存脏标志（W16-T4 惰性失效）：dataChanged 置位，重排（去抖到期/refresh/paint 重建）清除。 */
    private boolean layoutDirty;
    /**
     * 数据变更监听（W16-T4 自动订阅）：惰性失效（置脏标志——fireDataChanged 每变异一发，
     * 不立即重排）+ EDT 合并去抖（javax.swing.Timer 单发 restart()，连续多变异合并为一次
     * 重排 + 恰一次 repaint）。
     */
    private final SankeyData.SankeyDataListener dataListener = new SankeyData.SankeyDataListener() {
        public void dataChanged() {
            layoutDirty = true;
            relayoutTimer.restart();   // 单发 Timer restart = 连发变异合并为一次触发
        }
    };
    /** 重排合并去抖定时器（W16-T4；EDT 触发，removeNotify 停表防孤儿）。 */
    private final javax.swing.Timer relayoutTimer = new javax.swing.Timer(RELAYOUT_DEBOUNCE_MS,
            new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (layoutDirty) relayoutNow();
                }
            });
    /** 最近一次 paint 的布局（未 paint / 尺寸不足为 null）。 */
    private SankeyLayout.Result lastLayout;
    /** 布局缓存（批二十二性能清偿）：键 = data 引用 × 区域宽高——hover/淡入每帧重跑
     *  3 轮重心松弛 + 重建全部缎带 Path2D 是 60fps 热点，命中即跳过。 */
    private SankeyLayout.Result layoutCache;
    private List<Ribbon> ribbonCache;
    private SankeyData cacheData;
    private double cacheW, cacheH;
    /** 最近一次 paint 的消费侧缎带（重排后）。 */
    private List<Ribbon> lastRibbons;
    /** 最近一次 paint 的节点名快照（与 lastLayout 同源；命中测试防陈旧布局窗口）。 */
    private List<String> lastNodeNames;
    /** 最近一次 paint 的绘制区留白。 */
    private int lastPad;
    /** hover 中的节点下标（data.getNodes() 内）；无 hover 为 -1。 */
    private int hoverNode = -1;
    /** hover 中的连线缎带下标（lastRibbons 内）；无 hover 为 -1（与 hoverNode 互斥）。 */
    private int hoverLink = -1;
    /** 最近一次 hover 计算出的 tooltip 标题/值（自检断言用；无 hover 为 null）。 */
    private String tipTitle;
    private String tipValue;
    private ScreenLayer tipLayer;

    /** 反向验证注入：绘制时缎带宽恒取 1px（破坏连线宽计算，仅自检使用）。 */
    private static boolean breakRibbonWidthForTest = false;

    /** data null → IAE。构造即订阅 {@link SankeyData#addListener}（W16-T4 自动重排）。 */
    public AstSankey(SankeyData data) {
        if (data == null) throw failConstruction("data cannot be null");
        relayoutTimer.setRepeats(false);   // 单发（W16-T4 合并去抖——restart 合并连发变异）
        anim.register(A_FADE, Math.max(1, theme().getAnimSlow()), Easing::easeOut);
        this.data = data;
        data.addListener(dataListener);
        anim.go(A_FADE, 0f, 1f); // 首帧即全 alpha（禁动画时 go 同步完成）
        initInteractions();
    }

    /**
     * 换数据：旧数据解挂监听、新数据订阅（W16-T4 自动重排随换数据迁移），并取消挂起的
     * 去抖定时器/脏标志；清空 hover/tooltip，fade 渐入。null → IAE。
     */
    public final void setSankeyData(SankeyData data) {
        if (data == null) throw new IllegalArgumentException("data cannot be null");
        if (this.data != null) this.data.removeListener(dataListener);
        this.data = data;
        layoutDirty = false;
        relayoutTimer.stop();
        data.addListener(dataListener);
        resetTransient();
    }

    /**
     * 手动立即重排（W16-T4）：清布局/缎带缓存与 W6 点击/hover 命中态并重绘——与去抖到期
     * 共用 {@code relayoutNow}，不经去抖窗口（调用后恰一次 repaint）。重排后命中态随新布局
     * 同步重建（类注释「数据变更自动重排」节，javadoc 写死）。
     */
    public void refresh() {
        relayoutNow();
    }

    /**
     * 重排共用段（refresh() 手动口与去抖到期）：清布局/缎带缓存 + 清 hover/tooltip 命中态
     * （W6 lastLayout 命中态随新布局同步重建——单次 repaint 后 paint 期重登
     * lastLayout/lastRibbons/lastNodeNames），repaint 恰一次（内部）。
     */
    private void relayoutNow() {
        layoutDirty = false;
        layoutCache = null;
        ribbonCache = null;
        hoverNode = -1;
        hoverLink = -1;
        tipTitle = null;
        tipValue = null;
        hideTip();
        repaint();
    }

    /** 自检用：最近一次 paint 的布局（未 paint 过为 null）。 */
    SankeyLayout.Result lastLayoutForTest() { return lastLayout; }

    /** 自检用：布局缓存脏标志（W16-T4 惰性失效探针）。 */
    boolean layoutDirtyForTest() { return layoutDirty; }

    // ==================== 消费侧缎带（T6 注意项：目标侧 attach 按对端 y 重排） ====================

    /** 单条缎带：布局段 + 源节点色板下标 + 链接三元组（tooltip 文案用）。 */
    private static final class Ribbon {
        final SankeyLayout.Segment seg;
        final int srcIndex;
        final String src;
        final String dst;
        final double value;

        Ribbon(SankeyLayout.Segment seg, int srcIndex, String src, String dst, double value) {
            this.seg = seg;
            this.srcIndex = srcIndex;
            this.src = src;
            this.dst = dst;
            this.value = value;
        }
    }

    /**
     * 消费布局段：与 getLinks() 同序构造缎带 → 同一目标节点的各段按源侧 y 中心升序重排
     * 目标侧 attach（保持各段目标侧宽不变，从 nodePosition(dst).y 起无缝平铺；段集总宽
     * 与布局输出一致，不越出节点区间）。布局输出对象本身不被修改。
     */
    private List<Ribbon> buildRibbons(SankeyLayout.Result layout, SankeyData d) {
        List<String> nodes = d.getNodes();
        List<SankeyData.Link> links = d.getLinks();
        List<SankeyLayout.Segment> segs = layout.linkSegments();
        Map<String, Integer> indexOf = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < nodes.size(); i++) indexOf.put(nodes.get(i), Integer.valueOf(i));
        final List<Ribbon> out = new ArrayList<Ribbon>(links.size());
        for (int i = 0; i < links.size(); i++) {
            SankeyData.Link l = links.get(i);
            out.add(new Ribbon(segs.get(i), indexOf.get(l.getSrc()).intValue(), l.getSrc(), l.getDst(), l.getValue()));
        }
        Map<String, List<Integer>> byDst = new LinkedHashMap<String, List<Integer>>();
        for (int i = 0; i < out.size(); i++) {
            List<Integer> g = byDst.get(out.get(i).dst);
            if (g == null) { g = new ArrayList<Integer>(); byDst.put(out.get(i).dst, g); }
            g.add(Integer.valueOf(i));
        }
        for (Map.Entry<String, List<Integer>> en : byDst.entrySet()) {
            List<Integer> ids = en.getValue();
            if (ids.size() < 2) continue;
            Collections.sort(ids, new Comparator<Integer>() {
                /**
                 * 同目标入边排序：按源侧中点纵坐标升序（消交叉的重排依据）。
                 *
                 * @param a 边下标 a
                 * @param b 边下标 b
                 * @return 源侧中点纵坐标差符号
                 */
                public int compare(Integer a, Integer b) {
                    SankeyLayout.Segment sa = out.get(a.intValue()).seg;
                    SankeyLayout.Segment sb = out.get(b.intValue()).seg;
                    double ma = (sa.sy0 + sa.sy1) / 2.0;
                    double mb = (sb.sy0 + sb.sy1) / 2.0;
                    return Double.compare(ma, mb);
                }
            });
            double ty = layout.nodePosition(en.getKey()).y;
            for (Integer id : ids) {
                Ribbon r = out.get(id.intValue());
                SankeyLayout.Segment s = r.seg;
                double w = s.ty1 - s.ty0;
                out.set(id.intValue(), new Ribbon(new SankeyLayout.Segment(
                        s.sx, s.sy0, s.sy1, s.tx, ty, ty + w, s.width),
                        r.srcIndex, r.src, r.dst, r.value));
                ty += w;
            }
        }
        return out;
    }

    // ==================== 交互（AstTreemap 模式：moved hover） ====================

    private void initInteractions() {
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { clearHover(); }
            // W6 批次 B（T3）：节点/连线点击手势仲裁（AstHeatmap 统一口径：左键 + 无拖拽 <4px）
            @Override public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) sankeyClickPress = e.getPoint();
            }
            @Override public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && sankeyClickPress != null
                        && sankeyClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                sankeyClickPress = null;
                if (!plainClick) return;
                // 命中顺序与 hover 同序：节点优先于连线（重叠容差带内）
                int n = hitNode(e.getX(), e.getY());
                if (n >= 0) {
                    fireNodeClick(data.getNodes().get(n));
                    return;
                }
                int l = hitRibbon(e.getX(), e.getY());
                if (l >= 0) fireLinkClick(linkForRibbon(l));
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
    }

    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point sankeyClickPress;

    /**
     * 缎带下标 → 当前数据 {@link SankeyData.Link} 实例（src/dst/值与缎带三元组一致者）。
     * 缎带与 {@code getLinks()} 同序构造（消费侧重排原位替换），常态即同下标；换数据未
     * 重绘的陈旧窗口内三元组已不在当前数据 → 返回 null 不派发（{@link #hitNode} 陈旧
     * 布局守卫同语义——不得在 Swing 监听器内派发失配链接）。
     */
    private SankeyData.Link linkForRibbon(int ribbonIndex) {
        if (lastRibbons == null || data == null) return null;
        Ribbon r = lastRibbons.get(ribbonIndex);
        for (SankeyData.Link lk : data.getLinks()) {
            if (lk.getSrc().equals(r.src) && lk.getDst().equals(r.dst)
                    && lk.getValue() == r.value) {
                return lk;
            }
        }
        return null;
    }

    // ==================== 节点/连线点击回调（W6 批次 B，T3） ====================

    /** 节点点击监听注册表（多播监听，强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<String>> nodeClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<String>>();

    /** 连线点击监听注册表（多播监听，强引用，开发规范 §8.1——同上）。 */
    private final org.swelement.core.ListenerList<
            java.util.function.Consumer<SankeyData.Link>> linkClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<SankeyData.Link>>();

    /**
     * 注册节点点击监听（mouseReleased 左键、无拖拽（&lt;4px）且 {@code hitNode} 命中
     * 节点矩形时回调节点名；节点命中优先于连线（重叠容差带内））。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addNodeClickListener(java.util.function.Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        nodeClickListeners.add(l);
    }

    /** 注销节点点击监听（未注册时无操作）。 */
    public void removeNodeClickListener(java.util.function.Consumer<String> l) {
        nodeClickListeners.remove(l);
    }

    /**
     * 注册连线点击监听（mouseReleased 左键、无拖拽（&lt;4px）且未命中节点而
     * {@code hitRibbon} 命中缎带时回调 {@link SankeyData.Link} 实例（src/dst/值）；
     * 连中点取样在缎带 y 带内（源/目标端线性插值），节点矩形区不达此路径）。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addLinkClickListener(java.util.function.Consumer<SankeyData.Link> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        linkClickListeners.add(l);
    }

    /** 注销连线点击监听（未注册时无操作）。 */
    public void removeLinkClickListener(java.util.function.Consumer<SankeyData.Link> l) {
        linkClickListeners.remove(l);
    }

    /** 节点点击派发（mouseReleased 左键无拖拽且 hitNode 命中时；内部）。 */
    private void fireNodeClick(String node) {
        for (java.util.function.Consumer<String> l : nodeClickListeners.snapshot()) l.accept(node);
    }

    /** 连线点击派发（mouseReleased 左键无拖拽且 hitRibbon 命中时；内部；link null 不派发）。 */
    private void fireLinkClick(SankeyData.Link link) {
        if (link == null) return;
        for (java.util.function.Consumer<SankeyData.Link> l : linkClickListeners.snapshot()) l.accept(link);
    }

    private void resetTransient() {
        hoverNode = -1;
        hoverLink = -1;
        tipTitle = null;
        tipValue = null;
        hideTip();
        anim.go(A_FADE, 0f, 1f);
        repaint();
    }

    private void clearHover() {
        boolean had = hoverNode != -1 || hoverLink != -1;
        hoverNode = -1;
        hoverLink = -1;
        tipTitle = null;
        tipValue = null;
        if (had) repaint();
        hideTip();
    }

    private void onMoved(MouseEvent e) {
        int n = hitNode(e.getX(), e.getY());
        int l = n >= 0 ? -1 : hitRibbon(e.getX(), e.getY()); // 命中顺序：节点优先
        if (n == hoverNode && l == hoverLink) return;
        hoverNode = n;
        hoverLink = l;
        if (n >= 0) {
            String name = data.getNodes().get(n);
            tipTitle = name;
            tipValue = LinearScale.formatTick(data.nodeThroughput(name), TICK_STEP);
            showTip(e.getX(), e.getY(), tipTitle, tipValue);
        } else if (l >= 0) {
            Ribbon r = lastRibbons.get(l);
            tipTitle = r.src + " → " + r.dst;
            tipValue = LinearScale.formatTick(r.value, TICK_STEP);
            showTip(e.getX(), e.getY(), tipTitle, tipValue);
        } else {
            tipTitle = null;
            tipValue = null;
            hideTip();
        }
        repaint();
    }

    /**
     * 节点命中：矩形含点（组件坐标，含 pad 平移；左右/下沿均含含端不对称已消除——右/下开区间）。
     * 遍历绘制时快照 {@link #lastNodeNames}（与 lastLayout 同源）——换数据未重绘的 EDT 窗口内，
     * 陈旧布局中已不在当前 data 的名字跳过（不得在 Swing 监听器内抛 unknown node IAE），
     * 仍存在的名字按当前 data 下标报告（tooltip 吞吐按名字取自当前数据）。
     */
    private int hitNode(int x, int y) {
        if (lastNodeNames == null || lastLayout == null || data == null) return -1;
        List<String> current = data.getNodes();
        for (int i = 0; i < lastNodeNames.size(); i++) {
            String n = lastNodeNames.get(i);
            Point2D.Double p = lastLayout.nodePosition(n);
            int rx = lastPad + (int) Math.round(p.x);
            int ry = lastPad + (int) Math.round(p.y);
            int rh = Math.max(1, (int) Math.round(lastLayout.nodeHeight(n)));
            if (x >= rx && x < rx + NODE_W && y >= ry && y < ry + rh) {
                int cur = current.indexOf(n);
                if (cur >= 0) return cur;
            }
        }
        return -1;
    }

    /**
     * 连线命中：鼠标 x 处缎带 y 带（源/目标端中心与半宽线性插值——x=midX 时恰为贝塞尔
     * 中点带，spec「取 x 中点处 y 带」的连续化），外扩 {@link #HIT_TOL} 容差。
     */
    private int hitRibbon(int x, int y) {
        if (lastRibbons == null) return -1;
        double mx = x - lastPad;
        double my = y - lastPad;
        for (int i = 0; i < lastRibbons.size(); i++) {
            SankeyLayout.Segment s = lastRibbons.get(i).seg;
            double x0 = Math.min(s.sx, s.tx);
            double x1 = Math.max(s.sx, s.tx);
            if (mx < x0 || mx > x1) continue;
            double t = s.tx == s.sx ? 0 : (mx - s.sx) / (s.tx - s.sx);
            double cy = (s.sy0 + s.sy1) / 2.0 * (1 - t) + (s.ty0 + s.ty1) / 2.0 * t;
            double half = (s.sy1 - s.sy0) / 2.0 * (1 - t) + (s.ty1 - s.ty0) / 2.0 * t;
            if (Math.abs(my - cy) <= half + HIT_TOL) return i;
        }
        return -1;
    }

    // ==================== 绘制 ====================

    /**
     * 首选尺寸：固定 480×320。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(480, 320); }

    /**
     * 桑基图绘制：尺寸/数据无效时清空命中缓存；执行 SankeyLayout 布局与缎带构建，按「缎带（源色 alpha 0.35×fade）→ 节点矩形（1px 描边）→ 节点名标签」顺序绘制，并缓存布局结果供命中判定。
     *
     * @param g 画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null) {
            lastLayout = null; lastRibbons = null; lastNodeNames = null; return;
        }
        int pad = theme().getSpaceElement();
        double areaW = w - pad * 2.0, areaH = h - pad * 2.0;
        if (areaW < NODE_W || areaH <= 0) {
            lastLayout = null; lastRibbons = null; lastNodeNames = null; return;
        }
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress(A_FADE));
            ChartPalette palette = ChartPalette.resolve(theme());
            lastPad = pad;
            if (layoutDirty || layoutCache == null || cacheData != data
                    || cacheW != areaW || cacheH != areaH) {
                layoutCache = SankeyLayout.layout(data, areaW, areaH, NODE_W, LINK_GAP);
                ribbonCache = buildRibbons(layoutCache, data);
                cacheData = data; cacheW = areaW; cacheH = areaH;
                layoutDirty = false;   // paint 期重建即清除脏标志（W16-T4 惰性失效闭环）
            }
            lastLayout = layoutCache;
            lastRibbons = ribbonCache;
            // 缎带（节点下层）：源色 alpha 0.35 × fade 进度
            for (Ribbon r : lastRibbons) {
                g2.setColor(withAlpha(palette.seriesColor(r.srcIndex), RIBBON_ALPHA * alpha));
                g2.fill(ribbonPath(r.seg, breakRibbonWidthForTest));
            }
            // 节点矩形（色板按序）+ 1px fillBlank 描边 + 名称标签（首列右 / 末列左 / 中列右）
            List<String> nodes = data.getNodes();
            lastNodeNames = new ArrayList<String>(nodes); // 绘制时快照：命中测试与 lastLayout 同源
            int maxCol = 0;
            for (String n : nodes) maxCol = Math.max(maxCol, lastLayout.columnOf(n));
            FontMetrics fm = g2.getFontMetrics(theme().getFontCaption());
            g2.setFont(theme().getFontCaption());
            g2.setStroke(new BasicStroke(1f));
            Color labelColor = labelTextColor();
            for (int i = 0; i < nodes.size(); i++) {
                String n = nodes.get(i);
                Point2D.Double p = lastLayout.nodePosition(n);
                int x = lastPad + (int) Math.round(p.x);
                int y = lastPad + (int) Math.round(p.y);
                int nh = Math.max(1, (int) Math.round(lastLayout.nodeHeight(n)));
                g2.setColor(withAlpha(palette.seriesColor(i), alpha));
                g2.fillRect(x, y, NODE_W, nh);
                // 节点描边（评审轻微-12）：浅色下 fillBlank 提供分界；深色下 fillBlank 即
                // 面板底 → 相邻节点分界消失，改 borderBase 保持节点轮廓可辨
                g2.setColor(theme().isDark() ? theme().getBorderBase() : theme().getFillBlank());
                g2.drawRect(x, y, NODE_W, nh);
                // 标签：垂直居中（baseline = 中心 + (ascent − descent)/2），文字不参与 fade alpha
                int col = lastLayout.columnOf(n);
                int by = y + (int) Math.round(nh / 2.0 + (fm.getAscent() - fm.getDescent()) / 2.0);
                g2.setColor(labelColor);
                if (col == maxCol && maxCol > 0) {
                    g2.drawString(n, x - LABEL_MARGIN - fm.stringWidth(n), by);
                } else {
                    g2.drawString(n, x + NODE_W + LABEL_MARGIN, by);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /** 带状贝塞尔路径：上下沿各一条三次贝塞尔围合（midX 控制点）；onePx 时带宽破坏为 1px（反向验证）。 */
    private static Path2D ribbonPath(SankeyLayout.Segment s, boolean onePx) {
        double sy1 = onePx ? s.sy0 + 1 : s.sy1;
        double ty1 = onePx ? s.ty0 + 1 : s.ty1;
        double midX = (s.sx + s.tx) / 2.0;
        Path2D.Double p = new Path2D.Double();
        p.moveTo(s.sx, s.sy0);
        p.curveTo(midX, s.sy0, midX, s.ty0, s.tx, s.ty0);
        p.lineTo(s.tx, ty1);
        p.curveTo(midX, ty1, midX, sy1, s.sx, sy1);
        p.closePath();
        return p;
    }

    /** 非 AstChart 子类的文字色策略（AstHeatmap 先例：textSecondary ≥4.5 else textRegular）。 */
    private Color labelTextColor() {
        org.swelement.core.theme.Theme t = theme();
        Color sec = t.getTextSecondary();
        float l1 = org.swelement.core.ElementTheme.luminance(sec);
        float l2 = org.swelement.core.ElementTheme.luminance(t.getFillBlank());
        float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
        return ratio >= 4.5f ? sec : t.getTextRegular();
    }

    private static Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== tooltip（ScreenLayer 模式，AstTreemap 同款） ====================

    /**
     * 显示 tooltip（ScreenLayer 模式）：在锚点右下偏移 12px 的屏幕位置展示标题 + 单值行。
     *
     * @param px 锚点 x（组件坐标）
     * @param py 锚点 y（组件坐标）
     * @param title 标题（节点名）
     * @param value 值文案
     */
    protected void showTip(int px, int py, String title, String value) {
        hideTip();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        JComponent panel = new TipPanel(title, value);
        Dimension pref = panel.getPreferredSize();
        tipLayer = ScreenLayer.forOwner(w);
        tipLayer.setContent(panel, pref.width, pref.height);
        Point loc = new Point(px + 12, py + 12);
        SwingUtilities.convertPointToScreen(loc, this);
        tipLayer.setScreenLocation(loc.x, loc.y);
        tipLayer.show();
    }

    /**
     * 关闭并释放当前 tooltip 层（无 tooltip 时空操作）。
     */
    protected void hideTip() {
        if (tipLayer != null) { tipLayer.dispose(); tipLayer = null; }
    }

    /**
     * 组件移除显示层级时停掉重排去抖定时器并关闭 tooltip（防孤儿浮层/定时器）。
     */
    @Override
    public void removeNotify() {
        relayoutTimer.stop();
        hideTip();
        super.removeNotify();
    }

    /**
     * 主题切换：关闭 tooltip 并重绘。
     *
     * @param oldTheme 切换前主题（未使用）
     * @param newTheme 切换后主题（未使用）
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        hideTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题 + 单值行（AstTreemap/AstHeatmap TipPanel 同形态）。 */
    private static final class TipPanel extends JComponent {
        private final String title;
        private final String value;

        TipPanel(String title, String value) {
            this.title = title;
            this.value = value;
            setOpaque(false);
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
        }

        /**
         * tooltip 面板首选尺寸：标题与值文案宽 + 水平内边距，高 = caption 行高 + 垂直内边距。
         *
         * @return 首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = theme();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int w = fm.stringWidth(title) + fm.stringWidth(value) + t.getSpaceElement() * 2 + 20;
            return new Dimension(w, fm.getHeight() + t.getSpaceSm() * 2);
        }

        /**
         * tooltip 面板绘制：fillBlank 圆角底 + 浅边框 + 标题/值文案。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                org.swelement.core.theme.Theme t = theme();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.getFillBlank());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setColor(t.getBorderLight());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setFont(t.getFontCaption());
                FontMetrics fm = g2.getFontMetrics();
                int pad = t.getSpaceSm();
                g2.setColor(t.getTextRegular());
                g2.drawString(title, pad, pad + fm.getAscent());
                g2.setColor(t.getTextPrimary());
                g2.drawString(value, getWidth() - pad - fm.stringWidth(value), pad + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检：禁动画后对布局、缎带无缝平铺、命中与渲染执行断言。
     */
    @Override
    protected void selfCheck() {
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // —— 禁动画区内构造与全部断言（V5 口径）——
            // fixture：甲→乙 30 / 甲→丙 10 / 乙→丙 20 / 乙→丁 10 / 丙→丁 30
            // 4 列单链不分叉（每列单节点 → 无松弛重排，全确定性）；
            // thr：甲40 乙60 丙60 丁40，max=60
            SankeyData d = demoData();
            AstSankey sk = new AstSankey(d);
            sk.setSize(480, 320);
            BufferedImage img = render(sk);
            ChartPalette palette = ChartPalette.resolve(theme());
            int pad = theme().getSpaceElement();
            List<String> nodes = d.getNodes();
            SankeyLayout.Result lay = sk.lastLayoutForTest();

            // ① fade 通道注册与时长对齐（getAnimSlow 慢档，AstTreemap/AstFunnel 现状）
            assert anim.has(A_FADE) : "应注册 fade 通道";
            assert sk.anim.get(A_FADE).getBaseDurationMs() == Math.max(1, theme().getAnimSlow())
                    : "fade 时长应对齐 getAnimSlow, got " + sk.anim.get(A_FADE).getBaseDurationMs();

            // ② 布局消费：lastLayoutForTest 复算对照（首节点高 = thr/max × colAvail，gap=8）
            assert lay != null : "paint 后应有布局";
            double areaH = 320 - pad * 2.0;
            double maxThr = 0;
            for (String n : nodes) maxThr = Math.max(maxThr, d.nodeThroughput(n));
            int col0Count = 0;
            for (String n : nodes) if (lay.columnOf(n) == 0) col0Count++;
            double colAvail0 = areaH - (col0Count - 1) * LINK_GAP;
            double expectH = d.nodeThroughput(nodes.get(0)) / maxThr * colAvail0;
            assert Math.abs(lay.nodeHeight(nodes.get(0)) - expectH) <= 1e-6
                    : "首节点高应 = thr/max × colAvail, got " + lay.nodeHeight(nodes.get(0))
                    + " expect " + expectH;
            assert lay.nodePosition(nodes.get(0)).x == 0d : "首列节点 x = 0（pad 平移前）";
            // V6 T2 列垂直居中后首列不再顶对齐：首节点 y = 列居中 offset = max(0, (areaH − 内容高)/2)，
            // 内容高按布局节点高（与 y 定位无关）重算——基准平移更新，组件消费逻辑零改动
            double contentH0 = 0;
            for (String n : nodes) if (lay.columnOf(n) == 0) contentH0 += lay.nodeHeight(n);
            contentH0 += (col0Count - 1) * LINK_GAP;
            double expectY0 = Math.max(0, (areaH - contentH0) / 2.0);
            assert Math.abs(lay.nodePosition(nodes.get(0)).y - expectY0) <= 1e-6
                    : "首列首节点 y = 列居中 offset, got " + lay.nodePosition(nodes.get(0)).y
                    + " expect " + expectY0;
            assert lay.linkSegments().size() == d.linkCount() : "段数 = 链接数";

            // ③ 消费侧重排不变量：同一目标的缎带按源侧 y 升序、目标带自节点顶无缝平铺
            assertRibbonsTiled(sk.lastRibbons, lay);

            // ④ 节点像素：首节点中心 = 色板 0 色
            Point2D.Double p0 = lay.nodePosition(nodes.get(0));
            int nh0 = (int) Math.round(lay.nodeHeight(nodes.get(0)));
            int ncx = pad + (int) Math.round(p0.x) + NODE_W / 2;
            int ncy = pad + (int) Math.round(p0.y) + nh0 / 2;
            assert colorNear(img, ncx, ncy, palette.seriesColor(0), 40)
                    : "首节点中心应为色板 0 色";

            // ⑤ 连线像素：缎带中点（x=midX、y=贝塞尔中点）采样——alpha 0.35 直绘透明画布
            //    → alpha ≈ 89（门限 ≥40）且 RGB = 源色；反向验证：带宽破坏为 1px → 断言真实
            //    AssertionError → 还原无残留
            sk.assertLinkPixel(img);
            breakRibbonWidthForTest = true;
            try {
                BufferedImage broken = render(sk);
                boolean detected = false;
                try { sk.assertLinkPixel(broken); } catch (AssertionError ex) { detected = true; }
                assert detected : "反向验证：连线宽破坏（width 恒 1px）必须被真实 AssertionError 侦测";
            } finally {
                breakRibbonWidthForTest = false; // 中途断言失败也必须还原，防污染后续断言
            }
            sk.assertLinkPixel(render(sk)); // 还原无残留

            // ⑥ 标签像素：首列节点（甲）右侧、末列节点（丁）左侧有文字像素；反向侧无
            BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D tg = tmp.createGraphics();
            FontMetrics fm = tg.getFontMetrics(theme().getFontCaption());
            tg.dispose();
            int by0 = pad + (int) Math.round(p0.y + nh0 / 2.0
                    + (fm.getAscent() - fm.getDescent()) / 2.0);
            int lx0 = pad + NODE_W + LABEL_MARGIN;
            assert hasOpaquePixel(img, lx0 - 2, by0 - fm.getHeight(), lx0 + fm.stringWidth("甲") + 2,
                    by0 + 2) : "首列节点应有右侧标签像素";
            assert !hasOpaquePixel(img, pad - LABEL_MARGIN - fm.stringWidth("甲") - 2, by0 - fm.getHeight(),
                    pad - 2, by0 + 2) : "首列节点左侧不应有标签像素";
            Point2D.Double pEnd = lay.nodePosition("丁");
            int nhEnd = (int) Math.round(lay.nodeHeight("丁"));
            int byEnd = pad + (int) Math.round(pEnd.y + nhEnd / 2.0
                    + (fm.getAscent() - fm.getDescent()) / 2.0);
            int rxEnd = pad + (int) Math.round(pEnd.x) - LABEL_MARGIN; // 右对齐文字右沿
            int wEnd = fm.stringWidth("丁");
            assert hasOpaquePixel(img, rxEnd - wEnd - 2, byEnd - fm.getHeight(), rxEnd + 2, byEnd + 2)
                    : "末列节点应有左侧标签像素";
            assert !hasOpaquePixel(img, pad + (int) Math.round(pEnd.x) + NODE_W + LABEL_MARGIN - 2,
                    byEnd - fm.getHeight(), 478, byEnd + 2) : "末列节点右侧不应有标签像素";

            // ⑦ hover：节点优先（甲 中心）→ 名称 + 吞吐；移出清除；
            //    连线（乙→丙 缎带中点）→ "src → dst" + 值。
            //    局限：无 Window 祖先时 ScreenLayer 路径早退（AstTreemap/AstHeatmap 同款），
            //    浮层显示效果需人工目检，此处断言 hover 状态机与 tooltip 文案。
            sk.onMovedForTest(ncx, ncy);
            assert sk.hoverNode == 0 && sk.hoverLink == -1 : "hover 应命中首节点（节点优先）";
            assert "甲".equals(sk.tipTitle) : "节点 tooltip 标题应为节点名";
            assert "40".equals(sk.tipValue) : "节点 tooltip 值应为吞吐 40, got " + sk.tipValue;
            sk.onMovedForTest(1, 1);
            assert sk.hoverNode == -1 && sk.hoverLink == -1 && sk.tipTitle == null : "移出应清除 hover";
            SankeyLayout.Segment s1 = sk.lastRibbons.get(0).seg; // 甲→乙（声明序下标 0，水平缎带）
            int lmx = pad + (int) Math.round((s1.sx + s1.tx) / 2.0);
            int lmy = pad + (int) Math.round(((s1.sy0 + s1.sy1) / 2.0 + (s1.ty0 + s1.ty1) / 2.0) / 2.0);
            sk.onMovedForTest(lmx, lmy);
            assert sk.hoverLink == 0 && sk.hoverNode == -1 : "hover 应命中甲→乙缎带中点";
            assert "甲 → 乙".equals(sk.tipTitle) : "连线 tooltip 标题应为 src → dst, got " + sk.tipTitle;
            assert "30".equals(sk.tipValue) : "连线 tooltip 值应为 30, got " + sk.tipValue;
            sk.hideTipForTest();
            sk.onMovedForTest(1, 1);
            assert sk.hoverLink == -1 : "移出应清除连线 hover";

            // ⑧ IAE：构造 null / setSankeyData null（失败不改状态）；换数据 → 布局随新数据
            boolean threw = false;
            try { new AstSankey(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "构造 null data 应抛 IAE";
            threw = false;
            try { sk.setSankeyData(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setSankeyData(null) 应抛 IAE";
            assert sk.data == d : "失败的 setSankeyData 不得改状态";
            SankeyData d2 = new SankeyData();
            d2.addNode("X");
            d2.addNode("Y");
            d2.addLink("X", "Y", 5);
            sk.setSankeyData(d2);
            render(sk);
            assert sk.lastLayoutForTest() != null && sk.lastLayoutForTest().linkSegments().size() == 1
                    : "换数据后布局应随新数据（1 段）";
            assert sk.lastLayoutForTest().nodeHeight("X") > 0 : "换数据后节点高有效";
            sk.setSankeyData(d);
            render(sk);
            assert sk.lastLayoutForTest().linkSegments().size() == 5 : "换回后布局随原数据（5 段）";

            // ⑧-b 陈旧布局守卫（评审 Important）：换数据后**不渲染**直接 mouseMoved 到旧布局节点位置——
            //    hitNode 遍历绘制时快照 lastNodeNames（与 lastLayout 同源），新数据已不存在的名字跳过，
            //    不得在 Swing 监听器内抛 unknown node IAE（EDT 上 setSankeyData 与 repaint 之间的窗口）
            sk.setSankeyData(d2); // 不渲染：lastLayout/lastNodeNames 仍是 d 的 4 节点布局
            // V6 T2 列居中后 y 原点不再是 0：探针取旧布局（陈旧快照）自身节点 y，保证确实命中节点矩形
            sk.onMovedForTest(pad + (int) Math.round(lay.nodePosition("乙").x) + NODE_W / 2,
                    pad + (int) Math.round(lay.nodePosition("乙").y) + 10);
            assert sk.hoverNode == -1 && sk.hoverLink == -1
                    : "陈旧布局位置不得命中（名字已不在新数据），且不得抛 IAE";
            SankeyData d3 = new SankeyData();
            d3.addNode("甲");
            d3.addNode("戊");
            d3.addLink("甲", "戊", 3);
            sk.setSankeyData(d3);
            sk.onMovedForTest(pad + (int) Math.round(lay.nodePosition("甲").x) + NODE_W / 2,
                    pad + (int) Math.round(lay.nodePosition("甲").y) + 10);
            assert sk.hoverNode == 0 && "甲".equals(sk.tipTitle) && "3".equals(sk.tipValue)
                    : "新旧同名节点在旧布局位置命中应报告当前数据下标与吞吐, got "
                    + sk.hoverNode + "/" + sk.tipTitle + "/" + sk.tipValue;
            sk.hideTipForTest();
            sk.setSankeyData(d);
            render(sk);
            assert sk.lastLayoutForTest().linkSegments().size() == 5 : "数据还原后布局随原数据（5 段）";

            // ⑨ 标签文字对比度（实际绘制色 vs 画布底色，AstHeatmap 先例）
            assertContrast(labelTextColor(), theme().getFillBlank(), "sankey 标签", 4.5f);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(true);
        }
        // ⑩-a 节点优先钉（W6 批次 B T3，合成事件离屏）：「乙」节点矩形左缘与甲→乙缎带
        //     x 上界（tx，HIT_TOL 容差带）同点双命中（hitNode≥0 且 hitRibbon≥0）→
        //     只派发节点、不派发连线（与 hover 命中顺序同序）。
        {
            AstSankey pp = new AstSankey(demoData());
            pp.setSize(480, 320);
            render(pp);   // lastLayout/lastRibbons/lastNodeNames 就绪（离屏）
            Point2D.Double pb = pp.lastLayout.nodePosition("乙");
            int rx = pp.lastPad + (int) Math.round(pb.x);
            int cy = pp.lastPad + (int) Math.round(pb.y)
                    + Math.max(1, (int) Math.round(pp.lastLayout.nodeHeight("乙"))) / 2;
            int dualX = -1;
            for (int dx = 0; dx <= 2; dx++) {
                int x = rx + dx;
                if (pp.hitNode(x, cy) >= 0 && pp.hitRibbon(x, cy) >= 0) { dualX = x; break; }
            }
            assert dualX >= 0 : "⑩-a 前提：乙 左缘容差带应存在节点/缎带双命中点";
            final java.util.List<String> pNodes = java.util.Collections.synchronizedList(
                    new java.util.ArrayList<String>());
            final java.util.List<SankeyData.Link> pLinks = java.util.Collections.synchronizedList(
                    new java.util.ArrayList<SankeyData.Link>());
            final java.util.function.Consumer<String> heldPN = new java.util.function.Consumer<String>() {
                public void accept(String n) { pNodes.add(n); }
            };
            final java.util.function.Consumer<SankeyData.Link> heldPL =
                    new java.util.function.Consumer<SankeyData.Link>() {
                        public void accept(SankeyData.Link l) { pLinks.add(l); }
                    };
            pp.addNodeClickListener(heldPN);
            pp.addLinkClickListener(heldPL);
            syntheticClick(pp, dualX, cy);
            assert pNodes.size() == 1 && "乙".equals(pNodes.get(0)) && pLinks.isEmpty()
                    : "⑩-a 双命中点应只派发节点（优先）, nodes=" + pNodes + " links=" + pLinks.size();
            pp.removeNodeClickListener(heldPN);
            pp.removeLinkClickListener(heldPL);
        }
        // ⑩-b Robot 钉（真窗，AstChart ⑬ 先例形态，经 AstHeatmap 矩阵件共用 helper）：
        //     正钉1 节点（网格探针命中节点中心 → 恰派发一次节点名）；正钉2 连线（甲→乙缎带
        //     中点——取样避开节点重叠带 → Link 断言 src/dst/值）；反钉1 空白（左上角 pad 外）
        //     不派发；反钉2 右键不派发；反钉3 拖拽（±40px release）不派发。子钉间 EDT 收起
        //     tooltip（onMoved 即时 showTip，防弹层遮挡后续点击）；finally 停泊光标
        //     （selfCheckParkCursor 纪律）。headless / Robot 不可用环境跳过（打印说明）。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot10 = null;
            try {
                robot10 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstSankey click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot10 != null) {
                javax.swing.JFrame pinFrame10 = null;
                try {
                    robot10.setAutoDelay(40);
                    AstSankey pin = new AstSankey(demoData());
                    pin.setSize(480, 320);
                    pinFrame10 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑩-b 宿主窗应完成显示";
                    robot10.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降
                    // 网格探针：4px 步进扫 hitNode 找首个命中节点 → 节点矩形中心为点击点
                    int pn = -1;
                    for (int y = 0; y < pin.getHeight() && pn < 0; y += 4) {
                        for (int x = 0; x < pin.getWidth(); x += 4) {
                            if (pin.hitNode(x, y) >= 0) { pn = pin.hitNode(x, y); break; }
                        }
                    }
                    assert pn >= 0 : "⑩-b 网格探针应找到命中节点";
                    String probeName = pin.data.getNodes().get(pn);
                    Point2D.Double p10 = pin.lastLayout.nodePosition(probeName);
                    final int ncx10 = pin.lastPad + (int) Math.round(p10.x) + NODE_W / 2;
                    final int ncy10 = pin.lastPad + (int) Math.round(p10.y)
                            + Math.max(1, (int) Math.round(pin.lastLayout.nodeHeight(probeName))) / 2;
                    // 注：探针节点（乙，全高列首命中）中心 x 带恰有跨列缎带（甲→丙）经过
                    // （缎带绘于节点下层）——正钉1 即真实的「重叠带节点优先」场景，不断言
                    // 纯节点命中，由 nodes=1 且 links 空承担优先级判定。
                    // 连线点击点：甲→乙（缎带 0，水平缎带）中点——取样避开节点重叠带
                    SankeyLayout.Segment s10 = pin.lastRibbons.get(0).seg;
                    final int lmx10 = pin.lastPad + (int) Math.round((s10.sx + s10.tx) / 2.0);
                    final int lmy10 = pin.lastPad + (int) Math.round(
                            ((s10.sy0 + s10.sy1) / 2.0 + (s10.ty0 + s10.ty1) / 2.0) / 2.0);
                    assert pin.hitNode(lmx10, lmy10) == -1 : "⑩-b 前提：连中点应避开节点带";
                    assert pin.hitRibbon(lmx10, lmy10) == 0
                            : "⑩-b 前提：连中点应命中缎带 0, got " + pin.hitRibbon(lmx10, lmy10);
                    final java.util.List<String> nodeHits = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<String>());
                    final java.util.List<SankeyData.Link> linkHits = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<SankeyData.Link>());
                    final java.util.function.Consumer<String> heldNode =
                            new java.util.function.Consumer<String>() {
                                public void accept(String n) { nodeHits.add(n); }
                            };
                    final java.util.function.Consumer<SankeyData.Link> heldLink =
                            new java.util.function.Consumer<SankeyData.Link>() {
                                public void accept(SankeyData.Link l) { linkHits.add(l); }
                            };
                    pin.addNodeClickListener(heldNode);
                    pin.addLinkClickListener(heldLink);
                    // 正钉1：节点中心左键单击 → 恰派发一次节点名
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, ncx10, ncy10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩-b 正钉1 Robot 点击应执行";
                    for (int i = 0; i < 25 && nodeHits.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert nodeHits.size() == 1 && linkHits.isEmpty()
                            : "⑩-b 正钉1：节点点击应恰派发一次且不派发连线, nodes=" + nodeHits.size()
                              + " links=" + linkHits.size();
                    assert probeName.equals(nodeHits.get(0))
                            : "⑩-b 正钉1：派发节点名应与探针一致, got " + nodeHits.get(0) + " exp " + probeName;
                    cancelPinTip(pin);
                    // 正钉2：缎带中点左键单击 → 恰派发一次 Link（src/dst/值）
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, lmx10, lmy10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩-b 正钉2 Robot 点击应执行";
                    for (int i = 0; i < 25 && linkHits.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert linkHits.size() == 1 && nodeHits.size() == 1
                            : "⑩-b 正钉2：连线点击应恰派发一次且不派发节点, links=" + linkHits.size()
                              + " nodes=" + nodeHits.size();
                    SankeyData.Link lk = linkHits.get(0);
                    assert "甲".equals(lk.getSrc()) && "乙".equals(lk.getDst()) && lk.getValue() == 30d
                            : "⑩-b 正钉2：Link 应为 甲→乙 值 30, got " + lk.getSrc() + "→"
                              + lk.getDst() + " " + lk.getValue();
                    cancelPinTip(pin);
                    // 反钉1：空白（左上角 pad 带外）→ 双监听器均不派发
                    assert pin.hitNode(1, 1) == -1 && pin.hitRibbon(1, 1) == -1
                            : "⑩-b 反钉1 前提：空白点应无命中";
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, 1, 1,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩-b 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert nodeHits.size() == 1 && linkHits.size() == 1
                            : "⑩-b 反钉1：空白点击不应派发, nodes=" + nodeHits.size() + " links=" + linkHits.size();
                    cancelPinTip(pin);
                    // 反钉2：右键（BUTTON3）节点中心 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, ncx10, ncy10,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑩-b 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert nodeHits.size() == 1 && linkHits.size() == 1
                            : "⑩-b 反钉2：右键点击不应派发, nodes=" + nodeHits.size() + " links=" + linkHits.size();
                    cancelPinTip(pin);
                    // 反钉3（W6 T3，评审 Important#2 口径）：press 后拖出 40px 再 release → 不派发
                    int dragDx10 = ncx10 + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, ncx10, ncy10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx10, 0)
                            : "⑩-b 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert nodeHits.size() == 1 && linkHits.size() == 1
                            : "⑩-b 反钉3：拖拽释放不应派发, nodes=" + nodeHits.size() + " links=" + linkHits.size();
                } finally {
                    if (pinFrame10 != null) {
                        AstChart.selfCheckParkCursor(robot10, pinFrame10); // 光标停左下角（AstChart ⑬ 纪律）
                        pinFrame10.dispose();
                    }
                }
            }
        }
        // ⑪ W16-T4 自动订阅 + 惰性失效 + 单次 repaint 合并去抖 + refresh 手动口 + 点击命中随新布局
        //     （全程禁动画：fade 通道动画帧 repaint 会污染 repaint 计数；单发 Timer 到期经
        //     EDT 派发，pumpEdt 驱动）
        {
            boolean animPrev11 = org.swelement.core.Animator.isAnimationsEnabled();
            org.swelement.core.Animator.setAnimationsEnabled(false);
            try {
                SankeyData dAuto = demoData();
                final int[] repaints11 = {0};
                AstSankey auto11 = new AstSankey(dAuto) {
                    @Override public void repaint() { repaints11[0]++; }
                };
                auto11.setSize(480, 320);
                render(auto11);   // 首绘：布局缓存就绪（禁动画 fade 同步落终值）
                assert auto11.lastLayoutForTest() != null : "⑪ 首绘应有布局";
                repaints11[0] = 0;
                dAuto.addNode("戊");
                dAuto.addLink("甲", "戊", 5);
                dAuto.addLink("乙", "戊", 5);   // 连续三变异（addNode + 两 addLink 各发一次 dataChanged）
                // 惰性失效：变异后置脏标志（去抖窗口内不立即重排）
                assert auto11.layoutDirtyForTest() : "⑪ 变异后布局缓存应置脏（惰性失效）";
                assert repaints11[0] == 0 : "⑪ 惰性失效窗口内不得立即 repaint";
                // EDT 合并去抖到期：恰一次 repaint（重排+repaint 合并为单次）
                long deadline11 = System.currentTimeMillis() + 2000;
                while (repaints11[0] == 0 && System.currentTimeMillis() < deadline11) {
                    AstChart.pumpEdt();
                    AstChart.nap(20);
                }
                assert repaints11[0] == 1 : "⑪ 连续多变异应合并为单次 repaint, got " + repaints11[0];
                assert !auto11.layoutDirtyForTest() : "⑪ 去抖到期后脏标志应清除";
                // 点击命中随新布局：render 后 lastLayout 同步重建（含 戊），dispatchEvent 直派
                // 点击「戊」新布局位置 → 恰派发一次节点名（W6 点击命中态随新布局 javadoc 写死）
                render(auto11);
                SankeyLayout.Result lay11 = auto11.lastLayoutForTest();
                assert lay11.linkSegments().size() == 7
                        : "⑪ 去抖重排应含新链接（5+2=7 段）, got " + lay11.linkSegments().size();
                Point2D.Double pw11 = lay11.nodePosition("戊");
                int wx11 = auto11.lastPad + (int) Math.round(pw11.x) + NODE_W / 2;
                int wy11 = auto11.lastPad + (int) Math.round(pw11.y)
                        + Math.max(1, (int) Math.round(lay11.nodeHeight("戊"))) / 2;
                final java.util.List<String> nodeHits11 =
                        java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
                final java.util.function.Consumer<String> held11 = new java.util.function.Consumer<String>() {
                    public void accept(String n) { nodeHits11.add(n); }
                };
                auto11.addNodeClickListener(held11);
                auto11.dispatchEvent(new MouseEvent(auto11, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                        wx11, wy11, 1, false, MouseEvent.BUTTON1));
                auto11.dispatchEvent(new MouseEvent(auto11, MouseEvent.MOUSE_RELEASED,
                        System.currentTimeMillis(), 0, wx11, wy11, 1, false, MouseEvent.BUTTON1));
                assert nodeHits11.size() == 1 && "戊".equals(nodeHits11.get(0))
                        : "⑪ 重排后点击命中态应随新布局（戊 新位置命中）, got " + nodeHits11;
                auto11.removeNodeClickListener(held11);
                // refresh() 手动口 = 立即重排（恰一次 repaint，不等去抖）
                repaints11[0] = 0;
                auto11.refresh();
                assert repaints11[0] == 1 : "⑪ refresh 手动口应立即恰一次 repaint, got " + repaints11[0];
                // 二次变异又合并去抖（refresh 不破坏订阅）
                dAuto.addNode("己");
                deadline11 = System.currentTimeMillis() + 2000;
                while (repaints11[0] == 1 && System.currentTimeMillis() < deadline11) {
                    AstChart.pumpEdt();
                    AstChart.nap(20);
                }
                assert repaints11[0] == 2 : "⑪ refresh 后自动订阅应仍生效（又合并一次）, got " + repaints11[0];
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(animPrev11);
            }
        }
        System.out.println("AstSankey self-check OK");
    }

    /** T3 钉辅助：合成单击（press→release 同点，BUTTON1）派发给组件（离屏优先级探针用，
     *  AstChart.drag 先例形态）。 */
    private static void syntheticClick(AstSankey c, int x, int y) {
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
                x, y, 1, false, MouseEvent.BUTTON1));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
    }

    /** T3 钉辅助：EDT 上收起 tooltip 浮层——onMoved 即时 showTip（无延时），弹层若先于
     *  下一钉出现会遮挡其原生点击（门禁防 flake）。 */
    private static void cancelPinTip(final AstSankey pin) {
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() { pin.hideTip(); }
            });
        } catch (Throwable ignored) { }
    }

    /** 消费侧重排不变量：同一目标的缎带按源侧 y 中心升序，目标带自节点顶无缝平铺、不越出节点。 */
    private static void assertRibbonsTiled(List<Ribbon> ribbons, SankeyLayout.Result lay) {
        Map<String, List<Ribbon>> byDst = new LinkedHashMap<String, List<Ribbon>>();
        for (Ribbon r : ribbons) {
            List<Ribbon> g = byDst.get(r.dst);
            if (g == null) { g = new ArrayList<Ribbon>(); byDst.put(r.dst, g); }
            g.add(r);
        }
        for (Map.Entry<String, List<Ribbon>> en : byDst.entrySet()) {
            List<Ribbon> g = en.getValue();
            if (g.size() < 2) continue;
            Collections.sort(g, new Comparator<Ribbon>() {
                /**
                 * 自检探针：按目标带起点纵坐标排序入边（无缝平铺断言的比较器）。
                 *
                 * @param a 缎带 a
                 * @param b 缎带 b
                 * @return 目标带起点纵坐标差符号
                 */
                public int compare(Ribbon a, Ribbon b) { return Double.compare(a.seg.ty0, b.seg.ty0); }
            });
            double expect = lay.nodePosition(en.getKey()).y;
            double prevSrcMid = Double.NEGATIVE_INFINITY;
            for (Ribbon r : g) {
                assert Math.abs(r.seg.ty0 - expect) <= 1e-6
                        : en.getKey() + " 目标带应无缝平铺: expect " + expect + " got " + r.seg.ty0;
                expect = r.seg.ty1;
                double srcMid = (r.seg.sy0 + r.seg.sy1) / 2.0;
                assert srcMid >= prevSrcMid - 1e-9 : en.getKey() + " 目标带应按源侧 y 升序";
                prevSrcMid = srcMid;
            }
            assert expect <= lay.nodePosition(en.getKey()).y + lay.nodeHeight(en.getKey()) + 1e-6
                    : en.getKey() + " 目标带总宽不得越出节点区间";
        }
    }

    /**
     * 连线像素断言：取甲→乙（水平缎带，声明序下标 0）x=midX、y=贝塞尔中点采样——该点
     * 周围 ≥50px 无相邻缎带、且跳层缎带（甲→丙）与中列节点均不覆盖；组件非不透明
     * （画布透明），alpha 0.35 直绘 → 像素 alpha ≈ 89（门限 ≥40）且 RGB = 源色
     * （SrcOver 对透明底保 RGB）。
     */
    private void assertLinkPixel(BufferedImage img) {
        SankeyLayout.Segment s = lastRibbons.get(0).seg; // 甲→乙：水平缎带
        ChartPalette palette = ChartPalette.resolve(theme());
        int pad = theme().getSpaceElement();
        int mx = pad + (int) Math.round((s.sx + s.tx) / 2.0);
        int my = pad + (int) Math.round(((s.sy0 + s.sy1) / 2.0 + (s.ty0 + s.ty1) / 2.0) / 2.0);
        assert mx >= 0 && mx < img.getWidth() && my >= 0 && my < img.getHeight() : "连线采样点越界";
        int px = img.getRGB(mx, my);
        int a = (px >>> 24) & 0xFF;
        assert a >= 40 : "连线中点像素 alpha 应 ≥40, got " + a;
        Color c = new Color(px, true);
        Color src = palette.seriesColor(lastRibbons.get(0).srcIndex);
        assert Math.abs(c.getRed() - src.getRed()) <= 40 && Math.abs(c.getGreen() - src.getGreen()) <= 40
                && Math.abs(c.getBlue() - src.getBlue()) <= 40
                : "连线中点 RGB 应 ≈ 源色（alpha 0.35 直绘）, got " + c + " src " + src;
    }

    // 自检辅助（转调私有）

    void onMovedForTest(int x, int y) {
        onMoved(new MouseEvent(this, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, y, 0, false));
    }

    void hideTipForTest() { hideTip(); }

    /** 演示/自检共用数据：甲→乙 30 / 甲→丙 10 / 乙→丙 20 / 乙→丁 10 / 丙→丁 30。 */
    static SankeyData demoData() {
        SankeyData d = new SankeyData();
        d.addNode("甲");
        d.addNode("乙");
        d.addNode("丙");
        d.addNode("丁");
        d.addLink("甲", "乙", 30);
        d.addLink("甲", "丙", 10);
        d.addLink("乙", "丙", 20);
        d.addLink("乙", "丁", 10);
        d.addLink("丙", "丁", 30);
        return d;
    }

    private static boolean hasOpaquePixel(BufferedImage img, int x0, int y0, int x1, int y1) {        for (int y = Math.max(0, y0); y <= Math.min(img.getHeight() - 1, y1); y++) {
            for (int x = Math.max(0, x0); x <= Math.min(img.getWidth() - 1, x1); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) >= 200) return true;
            }
        }
        return false;
    }

    private static BufferedImage render(AstSankey c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private static boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    /**
     * 自检入口（确保默认主题后用演示数据执行自检）。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        new AstSankey(demoData()).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 图形近似件直挂 AstDisplayComponent（不挂 AstChart），基类声明不覆盖，须各自声明。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }
}
