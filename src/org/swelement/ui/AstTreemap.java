package org.swelement.ui;

import org.swelement.chart.ChartPalette;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Squarify;
import org.swelement.chart.TreemapNode;
import org.swelement.core.AstLog;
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
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 矩形树图（V5 spec §4.3）：当前根经 {@link Squarify#layout} 铺满绘制区（四周 element 间距留白），
 * 叶色 = 色板按 path[0]（顶层子树序号）着色——下钻后按子树内序重新着色，保持色相对比；
 * 矩形间 1px 间隙露底色（各矩形宽高收 1px）；标签（名称 + formatTick 值）仅在矩形宽高均
 * ≥ 2×caption 行高时显示，文字色按底色黑/白择优（{@link #pickTextColorForBg}，保证 WCAG AA）。
 * <p>交互：hover 叶子 → tooltip「路径名链： 值」（ScreenLayer 模式，AstHeatmap 同款）；
 * 点击叶子矩形 → 其顶层子树节点（path[0]，非叶子时）下钻一级；{@link #drillDown(int...)} 支持
 * 任意相对当前根的路径，{@link #drillUp()} 沿栈恢复；下钻/上钻成功派发
 * {@link #addDrillListener}（W16-T4，叶点击/drillDown/drillUp 三路径全覆盖，换根不派发），
 * 配套 {@link #getCurrentNode()}/{@link #getDrillPath()}/{@link #canDrillUp()} 状态查询。
 * 下钻/上钻/换根走 "fade" 通道 alpha 渐入重布局。
 * <p>动画时长对齐批 D 现状（AstCandlestickChart/AstFunnel/AstCalendarHeatmap 同款
 * {@code getAnimSlow()} 慢档，AstHeatmap 的 "fade" 同源），Easing::easeOut。
 * 无 zoom/brush 语义，无拖拽；mouseDragged 仅随拖更新 hover。
 */
public class AstTreemap extends AstDisplayComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstTreemap.class);

    private static final String A_FADE = "fade";
    /** 标签文字与矩形边缘的最小留白（px，ellipsize 宽度预算）。 */
    private static final int LABEL_MARGIN = 6;
    /** tooltip 值格式化步长（最多 3 位小数，去尾零）。 */
    private static final double TICK_STEP = 0.001d;

    /** 当前显示根（初始 root；下钻后为子树）。 */
    private TreemapNode current;
    /** 下钻栈：逐级记录路径各级父根（W16-T4 跳级 drillDown 亦逐级入栈），drillUp 逆序逐级恢复。 */
    private final List<TreemapNode> drillStack = new ArrayList<TreemapNode>();
    /** 最近一次 paint 的叶子矩形（布局坐标，未含 pad 平移）；无布局时 null。 */
    private List<Squarify.Rect> lastRects;
    /** 布局缓存（批二十二性能清偿）：键 = current 引用 × 区域宽高——hover/淡入动画期间
     *  每帧全量重跑 Squarify（含装箱排序与单行退化 O(n²)）是 60fps 热点，命中即跳过。 */
    private List<Squarify.Rect> layoutCache;
    private TreemapNode cacheNode;
    private double cacheW, cacheH;
    /** 最近一次 paint 的绘制区留白。 */
    private int lastPad;
    /** hover 中的叶子矩形下标（lastRects 内）；无 hover 为 -1。 */
    private int hoverIndex = -1;
    private ScreenLayer tipLayer;
    /** 叶子点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point leafPressPoint;
    /** press 期解析的路径名链快照（W6 批次 B）：release 时 current 可能已被 press 下钻切换，
     *  路径链须在改根前解析；null = press 未命中叶 / 陈旧布局。 */
    private String[] leafPressChain;

    /** root null → IAE。 */
    public AstTreemap(TreemapNode root) {
        if (root == null) throw failConstruction("root cannot be null");
        anim.register(A_FADE, Math.max(1, theme().getAnimSlow()), Easing::easeOut);
        this.current = root;
        anim.go(A_FADE, 0f, 1f); // 首帧即全 alpha（禁动画时 go 同步完成）
        initInteractions();
    }

    /**
     * 换根：清空下钻栈与 hover/tooltip，fade 渐入。null → IAE。
     * <b>换根重置不派发 drill 监听</b>（W16-T4 javadoc 写死——换根是数据面替换而非
     * 下钻导航，{@link #addDrillListener} 三触发路径不含换根）。
     */
    public final void setRoot(TreemapNode root) {
        if (root == null) throw new IllegalArgumentException("root cannot be null");
        this.current = root;
        drillStack.clear();
        resetTransient();
    }

    /**
     * 下钻：path 为相对当前根的 children 下标链（如 drillDown(0, 2)）。
     * 空路径、负数/越界下标、中间穿过叶子节点 → IAE（状态不变、<b>不派发</b>）；
     * 成功后派发 drill 监听（W16-T4，负载 = 新当前根）。
     * <p>跳级语义（W16-T4 随 getDrillPath 落定）：<b>逐级入栈</b>——path 每一级的父节点都
     * 进下钻栈，跳级后 {@link #drillUp()} 每次「上钻一级」（跳级 drillDown(0,1) 后需两次
     * drillUp 回原根），{@link #getDrillPath()} 的 children 下标链对跳级同样精确可推导
     * （与 drillDown 入参同构往返）。
     */
    public void drillDown(int... path) {
        if (path == null || path.length == 0) throw new IllegalArgumentException("path cannot be empty");
        TreemapNode node = current;
        for (int idx : path) {
            if (node.isLeaf() || idx < 0 || idx >= node.getChildren().size()) {
                throw new IllegalArgumentException("illegal drill path: " + Arrays.toString(path));
            }
            drillStack.add(node);   // W16-T4：逐级入栈（跳级路径的中间根可 drillUp 逐级回溯）
            node = node.getChildren().get(idx);
        }
        current = node;
        fireDrillListeners();
        resetTransient();
    }

    /** 上钻一级（栈恢复）并派发 drill 监听（W16-T4）；空栈时 no-op（不派发）。 */
    public void drillUp() {
        if (drillStack.isEmpty()) return;
        current = drillStack.remove(drillStack.size() - 1);
        fireDrillListeners();
        resetTransient();
    }

    // ==================== drill 监听与状态查询（W16-T4，A5 四件套） ====================

    /** drill 监听注册表（多播监听（强引用，开发规范 §8.1））。 */
    private final org.swelement.core.ListenerList<
            java.util.function.Consumer<TreemapNode>> drillListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<TreemapNode>>();

    /**
     * 注册 drill 状态变更监听（W16-T4，强引用多播，开发规范 §8.1）：<b>三条触发路径全覆盖</b>——
     * 叶子点击（press 自动下钻，走 {@link #drillDown(int...)}）、{@link #drillDown(int...)}、
     * {@link #drillUp()} 成功后回调 {@code accept(新当前根节点)}（与
     * {@link #getCurrentNode()} 同引用）。非法路径 IAE 失败、空栈 drillUp no-op 均不派发；
     * <b>{@link #setRoot(TreemapNode) setRoot} 换根重置不派发</b>（javadoc 写死——换根是
     * 数据面替换而非下钻导航）。
     * <p><b>强引用注册</b>：监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     * 单监听器 RuntimeException 隔离留痕（AstLog）
     * 不阻断后续监听器（W13-T1 先例）。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addDrillListener(java.util.function.Consumer<TreemapNode> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        drillListeners.add(l);
    }

    /** 注销 drill 监听（未注册时无操作；null 忽略）。 */
    public void removeDrillListener(java.util.function.Consumer<TreemapNode> l) {
        drillListeners.remove(l);
    }

    /** drill 派发（drillDown/drillUp 成功后；内部）：负载 = 新当前根，逐监听器 try/catch 留痕。 */
    private void fireDrillListeners() {
        for (java.util.function.Consumer<TreemapNode> l : drillListeners.snapshot()) {
            try {
                l.accept(current);
            } catch (RuntimeException e) {
                LOG.warn("drill listener threw: " + e);
            }
        }
    }

    /**
     * 当前显示根节点（初始 root；下钻后为子树根，上钻/换根随之变化）。
     *
     * @return 当前根（构造后恒非 null）
     */
    public TreemapNode getCurrentNode() { return current; }

    /**
     * 当前根相对初始根的 children 下标链（W16-T4）——与 {@link #drillDown(int...)} 入参
     * <b>同构</b>：{@code drillDown(getDrillPath())}（在初始根态调用）可精确还原当前层级
     * （自 drillStack 推导，栈空返回空数组）。
     *
     * @return children 下标链（如 {@code [0, 1]}；根态为空数组）
     */
    public int[] getDrillPath() {
        int[] path = new int[drillStack.size()];
        for (int i = 0; i < path.length; i++) {
            TreemapNode parent = drillStack.get(i);
            TreemapNode child = (i + 1 < drillStack.size()) ? drillStack.get(i + 1) : current;
            path[i] = parent.getChildren().indexOf(child);
        }
        return path;
    }

    /** 是否可上钻（下钻栈非空，W16-T4）。 */
    public boolean canDrillUp() { return !drillStack.isEmpty(); }

    /** 自检用：最近一次 paint 的叶子矩形（未 paint 过为 null）。 */
    List<Squarify.Rect> currentRectsForTest() { return lastRects; }

    // ==================== 交互（AstHeatmap 模式：moved hover + pressed 下钻） ====================

    private void initInteractions() {
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                // W6 批次 B：叶子点击链在改根前的 press 期解析快照（onPressed 下钻会切 current，
                // release 时 lastRects/current 可能已换代）
                if (e.getButton() == MouseEvent.BUTTON1) {
                    leafPressPoint = e.getPoint();
                    int idx = rectAt(e.getX(), e.getY());
                    leafPressChain = idx < 0 ? null : leafPathChain(lastRects.get(idx));
                }
                onPressed(e);
            }
            @Override public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && leafPressPoint != null
                        && leafPressPoint.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                String[] chain = leafPressChain;
                leafPressPoint = null;
                leafPressChain = null;
                if (!plainClick || chain == null) return; // 间隙/留白或陈旧布局 press 不派发
                fireLeafClick(chain);
            }
            @Override public void mouseExited(MouseEvent e) { clearHover(); }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { onMoved(e); }
            @Override public void mouseDragged(MouseEvent e) { onMoved(e); } // 无拖拽语义：随拖更新 hover
        });
    }

    private void resetTransient() {
        hoverIndex = -1;
        hideTip();
        anim.go(A_FADE, 0f, 1f);
        repaint();
    }

    private void clearHover() {
        if (hoverIndex != -1) { hoverIndex = -1; repaint(); }
        hideTip();
    }

    private void onMoved(MouseEvent e) {
        int idx = rectAt(e.getX(), e.getY());
        if (idx == hoverIndex) return;
        hoverIndex = idx;
        if (idx < 0) {
            hideTip();
        } else {
            String title = pathTitle(lastRects.get(idx));
            if (title == null) {
                hideTip(); // 陈旧布局命中（下钻/换根后 repaint 前的 EDT 窗口）：按无 tooltip 处理
            } else {
                Squarify.Rect r = lastRects.get(idx);
                showTip(e.getX(), e.getY(), title,
                        LinearScale.formatTick(r.getNode().getValue(), TICK_STEP));
            }
        }
        repaint();
    }

    /** 点击叶子矩形 → 顶层子树节点（path[0]）非叶子时下钻一级；叶子/根叶 no-op。 */
    private void onPressed(MouseEvent e) {
        int idx = rectAt(e.getX(), e.getY());
        if (idx < 0) return;
        int[] p = lastRects.get(idx).getPath();
        if (p.length == 0) return; // 当前根本身为叶子：无子树可下钻
        // 陈旧布局设防：path 沿新根不可下行（下钻/换根后 repaint 前的 EDT 窗口）不处理
        if (p[0] >= current.getChildren().size()) return;
        if (current.getChildren().get(p[0]).isLeaf()) return; // 顶层子树为叶子：无下钻语义
        drillDown(p[0]);
    }

    /**
     * 路径名链：沿 path 从当前根逐层名称（当前根本身不含），如 "华东 / 上海"。
     * 逐层设防（T7 同类陈旧布局窗口）：path 沿新根不可下行（越层/落在叶子上）返回 null，
     * 不得在 Swing 监听器内抛 IndexOutOfBoundsException。
     */
    private String pathTitle(Squarify.Rect r) {
        TreemapNode n = current;
        StringBuilder sb = new StringBuilder();
        for (int idx : r.getPath()) {
            if (n.isLeaf() || idx < 0 || idx >= n.getChildren().size()) return null;
            n = n.getChildren().get(idx);
            if (sb.length() > 0) sb.append(" / ");
            sb.append(n.getName());
        }
        return sb.toString();
    }

    // ==================== 叶子点击回调（W6 批次 B，T2） ====================

    private final org.swelement.core.ListenerList<
            java.util.function.Consumer<String[]>> leafClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<String[]>>();

    /**
     * 注册叶子点击监听（W6 批次 B；监听器由组件强引用持有，开发规范 §8.1，匿名 lambda
     * 可以直接传入）。左键无拖拽（&lt;4px）单击命中叶子矩形时回调 {@code accept(路径名链)}：
     * <ul>
     *   <li>链 = 从当前根到被点叶子的名称序列（与 hover tooltip 路径名链同源走查，如
     *       {@code ["华东","上海"]}）；当前根本身为叶子（path 空）时为单名链 {@code [叶子名]}
     *       （tooltip 侧维持旧空串语义不动）。</li>
     *   <li>命中下标与 hover 同源（lastRects/drawnRect 几何）；块间隙与四周留白不派发。</li>
     *   <li>与既有 press 下钻语义并存：路径链在改根前的 press 期解析快照（release 时
     *       current 可能已切换），点击叶子会同时下钻并派发。</li>
     * </ul>
     *
     * @param l 监听器（Consumer&lt;路径名链&gt;）
     */
    public void addLeafClickListener(java.util.function.Consumer<String[]> l) { leafClickListeners.add(l); }

    /** 注销叶子点击监听。 */
    public void removeLeafClickListener(java.util.function.Consumer<String[]> l) { leafClickListeners.remove(l); }

    /** 叶子点击派发（mouseReleased 左键无拖拽且 press 期命中叶子时；内部）。 */
    private void fireLeafClick(String[] pathChain) {
        for (java.util.function.Consumer<String[]> l : leafClickListeners.snapshot()) l.accept(pathChain);
    }

    /**
     * 路径名链（叶子点击回调用）：沿 path 从当前根逐层节点名，链尾为被点叶子名
     * （pathTitle tooltip 同源走查）；path 空（当前根本身为叶子）→ 单名链 [叶子名]。
     * 逐层设防（T7 同类陈旧布局窗口）：path 沿新根不可下行（越层/落在叶子上）返回 null。
     */
    private String[] leafPathChain(Squarify.Rect r) {
        int[] path = r.getPath();
        List<String> names = new ArrayList<String>(path.length + 1);
        TreemapNode n = current;
        for (int idx : path) {
            if (n.isLeaf() || idx < 0 || idx >= n.getChildren().size()) return null;
            n = n.getChildren().get(idx);
            names.add(n.getName());
        }
        if (path.length == 0) names.add(r.getNode().getName());
        return names.toArray(new String[0]);
    }

    // ==================== 几何（paint/命中/自检共用） ====================

    /** 布局矩形 → 绘制矩形：pad 平移 + 宽高收 1px 露底色（矩形间 1px 间隙）。 */
    private Rectangle drawnRect(Squarify.Rect r) {
        int rx = lastPad + (int) Math.round(r.getX());
        int ry = lastPad + (int) Math.round(r.getY());
        int rw = Math.max(1, (int) Math.round(r.getW()) - 1);
        int rh = Math.max(1, (int) Math.round(r.getH()) - 1);
        return new Rectangle(rx, ry, rw, rh);
    }

    private int rectAt(int x, int y) {
        if (lastRects == null) return -1;
        for (int i = 0; i < lastRects.size(); i++) {
            if (drawnRect(lastRects.get(i)).contains(x, y)) return i;
        }
        return -1;
    }

    // ==================== 绘制 ====================

    /**
     * 固定首选尺寸 480×320。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(480, 320); }

    /**
     * 自绘矩形树图：Squarify 布局当前层级叶子（色按 path[0] 色板槽、随 fade 淡入），
     * hover 叶描边、放得下的叶画名称与值标签；绘制后登记矩形供命中与下钻。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || current == null) { lastRects = null; return; }
        int pad = theme().getSpaceElement();
        double areaW = w - pad * 2.0, areaH = h - pad * 2.0;
        if (areaW <= 0 || areaH <= 0) { lastRects = null; return; }
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress(A_FADE));
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            int capH = capFm.getHeight();
            ChartPalette palette = ChartPalette.resolve(theme());
            List<Squarify.Rect> rects = layoutCache;
            if (rects == null || cacheNode != current || cacheW != areaW || cacheH != areaH) {
                rects = Squarify.layout(current, areaW, areaH);
                layoutCache = rects; cacheNode = current; cacheW = areaW; cacheH = areaH;
            }
            lastRects = rects;
            lastPad = pad;
            for (int i = 0; i < rects.size(); i++) {
                Squarify.Rect r = rects.get(i);
                Rectangle d = drawnRect(r);
                int[] path = r.getPath();
                Color fill = palette.seriesColor(path.length > 0 ? path[0] : 0); // 根叶 path 空 → 槽 0
                g2.setColor(withAlpha(fill, alpha));
                g2.fillRect(d.x, d.y, d.width, d.height);
                if (i == hoverIndex) {
                    g2.setColor(theme().getBorderBase());
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawRect(d.x - 1, d.y - 1, d.width + 2, d.height + 2);
                }
                // 标签（名称 + 值）：宽高均 ≥ 2×caption 行高才显示，两行垂直居中，文字黑/白择优
                if (d.width >= capH * 2 && d.height >= capH * 2) {
                    g2.setFont(theme().getFontCaption());
                    g2.setColor(pickTextColorForBg(fill));
                    int maxTextW = d.width - LABEL_MARGIN * 2;
                    String name = ellipsize(capFm, r.getNode().getName(), maxTextW);
                    String value = ellipsize(capFm,
                            LinearScale.formatTick(r.getNode().getValue(), TICK_STEP), maxTextW);
                    int blockTop = d.y + (d.height - capH * 2) / 2;
                    g2.drawString(name, d.x + Math.max(LABEL_MARGIN, (d.width - capFm.stringWidth(name)) / 2),
                            blockTop + capFm.getAscent());
                    g2.drawString(value, d.x + Math.max(LABEL_MARGIN, (d.width - capFm.stringWidth(value)) / 2),
                            blockTop + capH + capFm.getAscent());
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /** 文本省略号截断（宽度足够时原样返回，AstHeatmap 同款）。 */
    private static String ellipsize(FontMetrics fm, String text, int maxW) {
        if (text == null || text.isEmpty()) return text;
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "…";
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + fm.stringWidth(ell) > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + ell;
    }

    private static Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }

    // ==================== tooltip（ScreenLayer 模式，AstHeatmap 同款） ====================

    /**
     * 在命中点右下偏移 12px 处显示叶子 tooltip 浮层（先销毁旧层再建；无 Window 祖先
     * 时早退）。
     *
     * @param px    命中点 x（组件坐标）
     * @param py    命中点 y（组件坐标）
     * @param title 标题（叶子名）
     * @param value 值文本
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
     * 立即销毁 tooltip 浮层（幂等）。
     */
    protected void hideTip() {
        if (tipLayer != null) { tipLayer.dispose(); tipLayer = null; }
    }

    /**
     * 组件离屏钩子：销毁 tooltip 浮层防止悬空引用，再交超类。
     */
    @Override
    public void removeNotify() {
        hideTip();
        super.removeNotify();
    }

    /**
     * 主题切换回调：隐藏 tooltip 并重绘（色板按新主题重解析）。
     *
     * @param oldTheme 切换前主题
     * @param newTheme 切换后主题
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        hideTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题（路径名链）+ 单值行（AstHeatmap TipPanel 同形态）。 */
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
         * tooltip 面板首选尺寸：标题与值同行共宽 + Element 档左右内距 + 20px 呼吸位，
         * 高 = caption 行高 + SM×2。
         */
        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = theme();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int w = fm.stringWidth(title) + fm.stringWidth(value) + t.getSpaceElement() * 2 + 20;
            return new Dimension(w, fm.getHeight() + t.getSpaceSm() * 2);
        }

        /**
         * 自绘 tooltip：fillBlank 圆角面板 + borderLight 描边，标题左对齐（textRegular）、
         * 值右对齐（textPrimary）。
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
     * 断言自检（禁动画确定性断言）：Squarify 全部叶子矩形与色板槽像素、标签只出现在
     * 足够大的矩形、hover 与下钻/上钻层级切换等契约。
     */
    @Override
    protected void selfCheck() {
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // —— 禁动画区内构造与全部断言（V5 口径）——
            // fixture：中国 → 华东{上海 60, 苏州 25, 三沙 0.5} / 华北{北京 45, 天津 20} / 海南 10
            TreemapNode china = demoTree();
            AstTreemap tm = new AstTreemap(china);
            tm.setSize(480, 320);
            BufferedImage img = render(tm);
            ChartPalette palette = ChartPalette.resolve(theme());
            Graphics2D fg = img.createGraphics(); // 仅取 caption 字体度量，即取即释
            int capH = fg.getFontMetrics(theme().getFontCaption()).getHeight();
            fg.dispose();

            // ① 叶子矩形与像素：paint 后应输出全部 6 叶，各叶角部（内缩 3px，避开标签与边缘）= path[0] 色板色
            List<Squarify.Rect> rects = tm.currentRectsForTest();
            assert rects != null && rects.size() == 6
                    : "paint 后应输出 6 个叶子矩形, got " + (rects == null ? -1 : rects.size());
            for (int i = 0; i < rects.size(); i++) {
                Rectangle d = tm.drawnRect(rects.get(i));
                Color c = palette.seriesColor(rects.get(i).getPath()[0]);
                assert colorNear(img, d.x + 3, d.y + 3, c, 40)
                        : "叶 " + i + " (" + rects.get(i).getNode().getName() + ") 应为色板槽 "
                        + rects.get(i).getPath()[0] + " 色";
            }

            // ② 标签条件：大矩形（上海）内有文字像素；微小矩形（三沙，宽或高 < 2×行高）无
            int shIdx = indexOfNode(rects, "上海");
            int ssIdx = indexOfNode(rects, "三沙");
            assert shIdx >= 0 && ssIdx >= 0 : "fixture 应含 上海/三沙";
            Rectangle dBig = tm.drawnRect(rects.get(shIdx));
            assert dBig.width >= capH * 2 && dBig.height >= capH * 2 : "上海 应满足标签条件";
            assert hasTextPixel(img, dBig, palette.seriesColor(rects.get(shIdx).getPath()[0]))
                    : "大矩形内应有标签文字像素";
            Rectangle dTiny = tm.drawnRect(rects.get(ssIdx));
            assert dTiny.width < capH * 2 || dTiny.height < capH * 2 : "三沙 应不满足标签条件";
            assert !hasTextPixel(img, dTiny, palette.seriesColor(rects.get(ssIdx).getPath()[0]))
                    : "微小矩形不应有标签文字像素";

            // ③ hover：命中 北京 → hover 状态 + tooltip 调用不抛（无 Window 祖先时 ScreenLayer 路径
            // 早退，浮层显示效果需人工目检——AstHeatmap 同款局限）；移出清除
            int bjIdx = indexOfNode(rects, "北京");
            Rectangle dBj = tm.drawnRect(rects.get(bjIdx));
            tm.onMovedForTest(dBj.x + dBj.width / 2, dBj.y + dBj.height / 2);
            assert tm.hoverIndex == bjIdx : "hover 应命中 北京 矩形";
            assert "华东 / 上海".equals(tm.pathTitleForTest(rects.get(shIdx))) : "tooltip 标题应为路径名链";
            tm.hideTipForTest();
            tm.onMovedForTest(1, 1);
            assert tm.hoverIndex == -1 : "移出应清除 hover";

            // ④ 点击 下钻：点 上海 → 下钻到 华东，子叶按子树内序重新着色（苏州 0→1 槽 = 子叶色出现）
            tm.onPressedForTest(dBig.x + dBig.width / 2, dBig.y + dBig.height / 2);
            BufferedImage imgDrill = render(tm);
            List<Squarify.Rect> drillRects = tm.currentRectsForTest();
            assert drillRects != null && drillRects.size() == 3
                    : "下钻 华东 后应 3 叶, got " + (drillRects == null ? -1 : drillRects.size());
            assert !hasRectNamed(drillRects, "北京") && !hasRectNamed(drillRects, "海南")
                    : "下钻后不得再含旧根其它子树叶子";
            int sh2 = indexOfNode(drillRects, "上海");
            int sz2 = indexOfNode(drillRects, "苏州");
            Rectangle dSh2 = tm.drawnRect(drillRects.get(sh2));
            assert colorNear(imgDrill, dSh2.x + 3, dSh2.y + 3, palette.seriesColor(0), 40)
                    : "下钻后 上海（子树内序 0）应为槽 0 色";
            Rectangle dSz2 = tm.drawnRect(drillRects.get(sz2));
            assert colorNear(imgDrill, dSz2.x + 3, dSz2.y + 3, palette.seriesColor(1), 40)
                    : "下钻后 苏州（子树内序 1）应为槽 1 色（子叶色出现）";

            // ⑤ 反向验证：注入「下钻后仍画旧根」的 stale 状态（① 的根布局），残留断言必须真实抛
            // AssertionError；随后还原无残留
            List<Squarify.Rect> goodRects = drillRects;
            tm.lastRects = rects; // 模拟 stale bug：lastRects 仍是根布局（含 北京/海南）
            boolean detected = false;
            try {
                assert !hasRectNamed(tm.currentRectsForTest(), "北京") : "旧根叶子不应残留: 北京";
                assert !hasRectNamed(tm.currentRectsForTest(), "海南") : "旧根叶子不应残留: 海南";
            } catch (AssertionError ex) {
                detected = true;
            }
            assert detected : "反向验证：下钻后仍画旧根叶子必须被真实 AssertionError 侦测";
            tm.lastRects = goodRects;
            assert !hasRectNamed(tm.currentRectsForTest(), "北京") : "还原后无旧根残留";

            // ⑥ 两级下钻（API）：华东 → 苏州（叶子目标：单矩形满铺，根叶 path 空 → 槽 0）；连退两级恢复
            tm.drillDown(1);
            BufferedImage imgLeaf = render(tm);
            List<Squarify.Rect> leafRects = tm.currentRectsForTest();
            assert leafRects != null && leafRects.size() == 1 : "下钻到叶子应单矩形";
            assert "苏州".equals(leafRects.get(0).getNode().getName()) : "叶子目标应为 苏州";
            assert leafRects.get(0).getPath().length == 0 : "叶子目标为当前根：path 空链";
            Rectangle dSolo = tm.drawnRect(leafRects.get(0));
            assert colorNear(imgLeaf, dSolo.x + 3, dSolo.y + 3, palette.seriesColor(0), 40)
                    : "叶子目标满铺（槽 0 色）";
            tm.drillUp();
            render(tm);
            assert tm.currentRectsForTest().size() == 3 : "退一级应回 华东 3 叶";
            tm.drillUp();
            BufferedImage imgBack = render(tm);
            List<Squarify.Rect> backRects = tm.currentRectsForTest();
            assert backRects != null && backRects.size() == 6 : "连退两级应回根 6 叶";
            int bj2 = indexOfNode(backRects, "北京");
            Rectangle dBj2 = tm.drawnRect(backRects.get(bj2));
            assert colorNear(imgBack, dBj2.x + 3, dBj2.y + 3, palette.seriesColor(1), 40)
                    : "还原后 北京 应恢复 path[0]=1 槽位色（无残留）";
            tm.drillUp(); // 空栈 no-op
            assert tm.current == china : "空栈 drillUp 应为 no-op";
            assert indexOfNode(tm.currentRectsForTest(), "北京") >= 0 : "空栈 drillUp 后布局不变";

            // ⑦ IAE：构造 null / setRoot null / 非法路径（空、负数、越界、穿过叶子），失败不改状态
            boolean threw = false;
            try { new AstTreemap(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "构造 null root 应抛 IAE";
            threw = false;
            try { tm.setRoot(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setRoot(null) 应抛 IAE";
            int[][] badPaths = {{}, {-1}, {9}, {2, 0}, {0, 5}};
            for (int[] bp : badPaths) {
                threw = false;
                try { tm.drillDown(bp); } catch (IllegalArgumentException e) { threw = true; }
                assert threw : "非法路径 " + Arrays.toString(bp) + " 应抛 IAE";
            }
            assert tm.current == china : "非法路径不得变更当前根";

            // ⑧ setRoot 重置下钻栈
            tm.drillDown(0);
            tm.setRoot(china);
            render(tm);
            assert tm.currentRectsForTest().size() == 6 : "setRoot 后应回新根全图";
            tm.drillUp();
            render(tm);
            assert tm.currentRectsForTest().size() == 6 : "setRoot 应清空下钻栈（drillUp no-op）";

            // ⑧-b 陈旧布局 EDT 窗口复现（终审 Important）：下钻后**不渲染**（lastRects 仍为根布局），
            // onMoved/onPressed 到旧布局位置——path 沿新根不可下行时逐层设防，不得抛
            // IndexOutOfBoundsException（T7 同类窗口：状态变更与 repaint 之间）
            render(tm);
            List<Squarify.Rect> staleRoot = tm.currentRectsForTest();
            int bjStale = indexOfNode(staleRoot, "北京");
            int hnStale = indexOfNode(staleRoot, "海南");
            Rectangle dBjStale = tm.drawnRect(staleRoot.get(bjStale));
            Rectangle dHnStale = tm.drawnRect(staleRoot.get(hnStale));
            tm.drillDown(0); // current = 华东（全叶）；不渲染 → lastRects 仍为根布局
            boolean staleThrew = false;
            try {
                tm.onMovedForTest(dBjStale.x + dBjStale.width / 2, dBjStale.y + dBjStale.height / 2);
            } catch (IndexOutOfBoundsException ex) {
                staleThrew = true;
            }
            assert !staleThrew : "陈旧布局 onMoved（北京 path [1,0] 沿全叶新根不可下行）不得抛越界异常";
            assert tm.hoverIndex == bjStale : "hover 状态安全登记（陈旧下标，随下次渲染自愈）";
            assert tm.pathTitleForTest(staleRoot.get(bjStale)) == null : "越层路径 pathTitle 应返回 null";
            tm.drillUp(); // 回根（不渲染，lastRects 仍为根布局）
            tm.drillDown(1); // current = 华北（children 2）
            staleThrew = false;
            try {
                tm.onPressedForTest(dHnStale.x + dHnStale.width / 2, dHnStale.y + dHnStale.height / 2);
            } catch (IndexOutOfBoundsException ex) {
                staleThrew = true;
            }
            assert !staleThrew : "陈旧布局 onPressed（海南 path[0]=2 越出 华北 2 子）不得抛越界异常";
            assert tm.current == china.getChildren().get(1) : "越层 onPressed 不得下钻";
            assert tm.pathTitleForTest(staleRoot.get(hnStale)) == null : "越层路径 pathTitle 应返回 null";
            tm.drillUp();
            render(tm);
            assert tm.current == china && tm.currentRectsForTest().size() == 6 : "⑧-b 后应恢复根布局";

            // ⑨ 标签文字对比度：全部 8 个色板槽位上黑/白择优文字 ≥ 4.5（非文字图形豁免，spec §4.3）
            for (int i = 0; i < ChartPalette.SIZE; i++) {
                Color fill = palette.seriesColor(i);
                assertContrast(pickTextColorForBg(fill), fill, "treemap 标签 slot " + i, 4.5f);
            }

            // ⑪ W16-T4 drill 监听四件：三触发路径全覆盖（叶点击/drillDown/drillUp）+
            //     getCurrentNode/getDrillPath（children 下标链，与 drillDown 入参同构）/canDrillUp
            //     + 换根重置不派发 + IAE 失败不派发 + 异常隔离 + remove（A5 四件套）
            {
                TreemapNode rootTd = demoTree();
                AstTreemap td = new AstTreemap(rootTd);
                td.setSize(480, 320);
                render(td);
                final java.util.List<String> drillLog = new ArrayList<String>();
                final java.util.function.Consumer<TreemapNode> heldTd =
                        new java.util.function.Consumer<TreemapNode>() {
                            public void accept(TreemapNode n) { drillLog.add(n.getName()); }
                        };
                td.addDrillListener(heldTd);
                assert td.getCurrentNode() == rootTd : "getCurrentNode 应为当前根";
                assert !td.canDrillUp() : "根态 canDrillUp 应 false";
                assert td.getDrillPath().length == 0 : "根态路径应为空链";
                // 路径 1：API drillDown 派发
                td.drillDown(0);
                assert td.canDrillUp() : "下钻后 canDrillUp 应 true";
                assert "华东".equals(td.getCurrentNode().getName()) : "getCurrentNode 应为新根 华东";
                assert java.util.Arrays.equals(td.getDrillPath(), new int[]{0})
                        : "getDrillPath 应为 children 下标链 [0], got "
                        + java.util.Arrays.toString(td.getDrillPath());
                assert drillLog.size() == 1 && "华东".equals(drillLog.get(0)) : "drillDown 应派发";
                // 路径 2：叶点击（onPressed 自动 drillDown）派发——先回根并重绘（lastRects
                // 随渲染刷新为根布局，陈旧布局窗口由 onPressed 既有设防兜底）
                td.drillUp();
                render(td);
                drillLog.clear();
                List<Squarify.Rect> rectsTd = td.currentRectsForTest();
                int shTd = indexOfNode(rectsTd, "上海");
                Rectangle dShTd = td.drawnRect(rectsTd.get(shTd));
                td.onPressedForTest(dShTd.x + dShTd.width / 2, dShTd.y + dShTd.height / 2);
                assert "华东".equals(td.getCurrentNode().getName()) : "叶点击应下钻 华东";
                assert drillLog.size() == 1 && "华东".equals(drillLog.get(0))
                        : "叶点击路径应派发, got " + drillLog;
                assert java.util.Arrays.equals(td.getDrillPath(), new int[]{0}) : "叶点击路径链 [0]";
                // 路径 3：drillUp 派发（新根 = 还原后的上级根）
                drillLog.clear();
                td.drillUp();
                assert td.getCurrentNode() == rootTd : "drillUp 应还原原根";
                assert drillLog.size() == 1 && "中国".equals(drillLog.get(0))
                        : "drillUp 应派发还原后的根, got " + drillLog;
                assert !td.canDrillUp() : "回根后 canDrillUp 应 false";
                // 两级：getDrillPath [0,1] 与 drillDown 入参同构（往返还原）
                td.drillDown(0, 1);
                assert java.util.Arrays.equals(td.getDrillPath(), new int[]{0, 1})
                        : "两级路径链 [0,1], got " + java.util.Arrays.toString(td.getDrillPath());
                int[] pathTd = td.getDrillPath();
                td.drillUp();
                td.drillUp();
                td.drillDown(pathTd);
                assert "苏州".equals(td.getCurrentNode().getName())
                        : "getDrillPath 应与 drillDown 入参同构（按链下钻还原 苏州）";
                td.drillUp();
                td.drillUp();
                // IAE 失败不派发、状态不变
                drillLog.clear();
                boolean threwTd = false;
                try { td.drillDown(9); } catch (IllegalArgumentException e) { threwTd = true; }
                assert threwTd && drillLog.isEmpty() : "非法路径 IAE 且不派发";
                assert td.getCurrentNode() == rootTd && !td.canDrillUp() : "失败 drillDown 状态不变";
                // 换根（setRoot）重置根+清栈——不派发（javadoc 写死）
                td.drillDown(1);
                drillLog.clear();
                td.setRoot(rootTd);
                assert drillLog.isEmpty() : "setRoot 换根重置不应派发, got " + drillLog;
                assert !td.canDrillUp() && td.getDrillPath().length == 0 : "setRoot 应清空下钻栈";
                // 异常隔离：bad 监听器抛 RuntimeException 留痕不阻断、后续监听器仍收到
                final java.util.List<String> drillLog2 = new ArrayList<String>();
                final java.util.function.Consumer<TreemapNode> badTd =
                        new java.util.function.Consumer<TreemapNode>() {
                            public void accept(TreemapNode n) { throw new RuntimeException("boom"); }
                        };
                final java.util.function.Consumer<TreemapNode> heldTd2 =
                        new java.util.function.Consumer<TreemapNode>() {
                            public void accept(TreemapNode n) { drillLog2.add(n.getName()); }
                        };
                td.addDrillListener(badTd);
                td.addDrillListener(heldTd2);
                td.drillDown(0);
                assert drillLog2.size() == 1 && "华东".equals(drillLog2.get(0))
                        : "bad 监听器异常应隔离不阻断后续监听器";
                td.drillUp();
                // remove 后不再派发
                td.removeDrillListener(heldTd);
                td.removeDrillListener(heldTd2);
                td.removeDrillListener(badTd);
                drillLog.clear();
                drillLog2.clear();
                td.drillDown(1);
                td.drillUp();
                assert drillLog.isEmpty() && drillLog2.isEmpty() : "remove 后不再派发";
                // null IAE
                threwTd = false;
                try { td.addDrillListener(null); } catch (IllegalArgumentException e) { threwTd = true; }
                assert threwTd : "addDrillListener(null) 应抛 IAE";
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(true);
        }
        // ⑩ W6 批次 B 点击钉（T2）：叶子点击回调——正钉（叶块中心 Robot 左键单击 → 恰派发一次，
        //     路径名链与独立走查 oracle 一致）；反钉1 块间隙/留白（rectAt -1）不派发；反钉2 右键
        //     不派发。真窗（JFrame+pack 宿主）+ java.awt.Robot 原生点击（AstChart ⑬ 先例形态，
        //     host/click helper 取 AstHeatmap 矩阵件共用静态版）；叶块/间隙由 4px 网格探针经
        //     rectAt 定位（不写死坐标）。注：正钉 press 触发既有下钻（本组件既有语义，任意键
        //     命中即钻），release 按 press 期链快照派发——钉后 drillUp 还原。headless / Robot
        //     不可用环境跳过（打印说明）。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot10 = null;
            try {
                robot10 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstTreemap click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot10 != null) {
                boolean animPrev10 = org.swelement.core.Animator.isAnimationsEnabled();
                javax.swing.JFrame pinFrame10 = null;
                final AstTreemap pin = new AstTreemap(demoTree());
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // fade 直接落终值——几何确定
                    robot10.setAutoDelay(40);
                    pin.setSize(480, 320);
                    pinFrame10 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑩ 宿主窗应完成显示";
                    robot10.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降（lastRects 就绪）
                    // 网格探针：4px 步进找首个命中叶（rectAt>=0）与首个间隙/留白点（rectAt<0）
                    int hitIdx10 = -1, gapX10 = -1, gapY10 = -1;
                    for (int y = 0; y < pin.getHeight() && (hitIdx10 < 0 || gapX10 < 0); y += 4) {
                        for (int x = 0; x < pin.getWidth(); x += 4) {
                            int idx = pin.rectAt(x, y);
                            if (hitIdx10 < 0 && idx >= 0) hitIdx10 = idx;
                            if (gapX10 < 0 && idx < 0) { gapX10 = x; gapY10 = y; }
                        }
                    }
                    assert hitIdx10 >= 0 : "⑩ 网格探针应找到命中叶";
                    assert gapX10 >= 0 : "⑩ 网格探针应找到间隙/留白点";
                    Squarify.Rect hitRect10 = pin.currentRectsForTest().get(hitIdx10);
                    Rectangle d10 = pin.drawnRect(hitRect10);
                    final int hitX10 = d10.x + d10.width / 2, hitY10 = d10.y + d10.height / 2;
                    // oracle：独立走查 demo 树（不经被测 leafPathChain）
                    TreemapNode root10 = demoTree();
                    int[] p10 = hitRect10.getPath();
                    List<String> exp10 = new ArrayList<String>();
                    TreemapNode n10 = root10;
                    for (int idx : p10) { n10 = n10.getChildren().get(idx); exp10.add(n10.getName()); }
                    assert !exp10.isEmpty() : "⑩ 前置：根层命中叶 path 非空";
                    final java.util.List<String[]> hits10 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<String[]>());
                    final java.util.function.Consumer<String[]> held10 =
                            new java.util.function.Consumer<String[]>() {
                                public void accept(String[] chain) { hits10.add(chain); }
                            };
                    pin.addLeafClickListener(held10);
                    // 正钉：叶块中心左键单击 → 恰派发一次，路径名链与 oracle 一致
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits10.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits10.size() == 1 : "⑩ 正钉：命中点击应恰派发一次, got " + hits10.size();
                    assert Arrays.equals(hits10.get(0), exp10.toArray(new String[0]))
                            : "⑩ 正钉：派发路径链应与 oracle 一致, got " + Arrays.toString(hits10.get(0))
                              + " exp " + exp10;
                    pin.drillUp(); // press 期既有下钻副作用还原
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 还原布局沉降
                    // 反钉1：间隙/留白点（rectAt -1）左键 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, gapX10, gapY10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩ 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉1：间隙/留白点击不应派发, got " + hits10.size();
                    // 反钉2：右键（BUTTON3）叶中心 → 不派发（press 期任意键下钻副作用同上，钉后还原）
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑩ 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉2：右键点击不应派发, got " + hits10.size();
                    pin.drillUp(); // 右键 press 下钻副作用还原
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 还原布局沉降
                    // 反钉3（W6 修复轮 1，评审 Important#2）：press 后拖出 40px 再 release（拖拽手势，
                    //     release 落命中叶邻块）→ 不派发（AstChart ⑬ 反钉3 同形态；press 期任意键
                    //     下钻副作用钉后还原）
                    int dragDx10 = hitX10 + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx10, 0)
                            : "⑩ 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉3：拖拽释放不应派发, got " + hits10.size();
                    pin.drillUp(); // 拖拽 press 下钻副作用还原
                } finally {
                    if (pinFrame10 != null) {
                        AstChart.selfCheckParkCursor(robot10, pinFrame10); // 光标停左下角——防残留位注入后续真窗探针
                        pinFrame10.dispose();
                    }
                    pin.hideTip();
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev10);
                }
            }
        }
        System.out.println("AstTreemap self-check OK");
    }

    /** 演示/自检共用树：中国 → 华东{上海, 苏州, 三沙} / 华北{北京, 天津} / 海南。 */
    static TreemapNode demoTree() {
        TreemapNode east = TreemapNode.group("华东", Arrays.asList(
                TreemapNode.leaf("上海", 60), TreemapNode.leaf("苏州", 25), TreemapNode.leaf("三沙", 0.5)));
        TreemapNode north = TreemapNode.group("华北", Arrays.asList(
                TreemapNode.leaf("北京", 45), TreemapNode.leaf("天津", 20)));
        return TreemapNode.group("中国", Arrays.asList(east, north, TreemapNode.leaf("海南", 10)));
    }

    // 自检辅助（转调私有）

    void onMovedForTest(int x, int y) {
        onMoved(new MouseEvent(this, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, y, 0, false));
    }

    void onPressedForTest(int x, int y) {
        onPressed(new MouseEvent(this, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, x, y, 1, false));
    }

    void hideTipForTest() { hideTip(); }

    String pathTitleForTest(Squarify.Rect r) { return pathTitle(r); }

    private static int indexOfNode(List<Squarify.Rect> rects, String name) {
        for (int i = 0; i < rects.size(); i++) {
            if (name.equals(rects.get(i).getNode().getName())) return i;
        }
        return -1;
    }

    private static boolean hasRectNamed(List<Squarify.Rect> rects, String name) {
        return indexOfNode(rects, name) >= 0;
    }

    private static BufferedImage render(AstTreemap c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 矩形内部（内缩 2px 避开边缘/间隙 AA）是否存在与填充色差 > 120 的文字像素。 */
    private static boolean hasTextPixel(BufferedImage img, Rectangle d, Color fill) {
        for (int y = d.y + 2; y <= d.y + d.height - 3; y++) {
            for (int x = d.x + 2; x <= d.x + d.width - 3; x++) {
                if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int dr = ((px >> 16) & 0xFF) - fill.getRed();
                int dg = ((px >> 8) & 0xFF) - fill.getGreen();
                int db = (px & 0xFF) - fill.getBlue();
                if (Math.sqrt(dr * dr + dg * dg + db * db) > 120) return true;
            }
        }
        return false;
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
     * 自检入口：确保默认主题后对演示树执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        new AstTreemap(demoTree()).selfCheck();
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
