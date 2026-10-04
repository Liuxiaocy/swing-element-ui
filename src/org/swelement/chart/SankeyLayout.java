package org.swelement.chart;

import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 桑基图布局（纯数学，无 Swing，可视化 V5 spec §5.2）。
 * <p>算法：列分层（无入边节点 = 列 0，其余 = 最长入边路径深度，拓扑序 DP）→
 * 列 x 坐标均分（col i 的 x = i × (width − nodeWidth) / (C − 1)，单列时 0）→
 * 同列排序（初始按名称字典序，重心松弛 3 轮：每节点目标 y = 其全部连线对端节点 y 中心的均值，
 * 按目标 y 稳定排序重排本列，扫掠方向逐轮交替 L→R / R→L）→
 * 节点高 = throughput/maxThroughput × colAvail（colAvail = height − (本列节点数−1) × gap；
 * throughput 复用 {@link SankeyData#nodeThroughput}（入流+出流，T5 归一口径））→
 * 连线段：源侧 y 偏移按该源节点各出边按声明序累加值比例分配
 * （段上沿 = nodeY(src) + outOffset/nodeThroughput(src) × nodeHeight(src)），目标侧同理按入边序。
 * <p>守恒口径（重要）：throughput = 入 + 出 ⇒ 对中间节点恒有 Σ出段宽 = h·Σ出/thr &lt; h，
 * 「Σ入=Σ出=节点高」在数学上不可达（thr 增大的正是中间节点）；本实现保证的守恒不变量为——
 * 纯源节点 Σ出段宽 = 节点高、纯汇节点 Σ入段宽 = 节点高（其 thr 恰为单侧流量），
 * 任意节点两侧段宽均不越出节点 y 区间（Σ单侧流量 ≤ thr），平衡流样本中间节点 Σ入(本侧)=Σ出(本侧)。
 * <p>校验：data null / 无节点 → IAE；width/height/nodeWidth 非有限（NaN/±∞ → 消息含
 * {@code "must be finite"}，V5 T1 口径）或 ≤ 0 → IAE；gap 非有限或 &lt; 0 → IAE；
 * 结果查询未命中名 → IAE。输入数据无环由 SankeyData 层保证（防御性再检）。
 */
public final class SankeyLayout {

    private SankeyLayout() { }

    /** 布局：列分层 + 同列排序 + 3 轮重心松弛；输出各节点位置/高度与每条连线段（与 getLinks() 同序）。 */
    public static Result layout(SankeyData data, double width, double height, double nodeWidth, double gap) {
        return layout(data, width, height, nodeWidth, gap, 3);
    }

    /**
     * 带轮数参数的内部入口：{@code rounds} 仅供 selfCheck 取松弛前基线（0 轮），
     * 公共路径恒 3 轮（spec §5.2）。包私有，勿在 chart 包外依赖。
     */
    static Result layout(SankeyData data, double width, double height, double nodeWidth, double gap, int rounds) {
        // —— 校验：null → 空 → 非有限（NaN 参与比较恒 false，必须先拒，V5 T1 口径）→ 正性 / gap ≥ 0 ——
        if (data == null) throw new IllegalArgumentException("data cannot be null");
        if (data.nodeCount() == 0) throw new IllegalArgumentException("data must contain at least one node");
        if (Double.isNaN(width) || Double.isInfinite(width) || Double.isNaN(height) || Double.isInfinite(height)
                || Double.isNaN(nodeWidth) || Double.isInfinite(nodeWidth)
                || Double.isNaN(gap) || Double.isInfinite(gap)) {
            throw new IllegalArgumentException(
                    "width/height/nodeWidth/gap must be finite: " + width + "x" + height
                            + "x" + nodeWidth + " gap=" + gap);
        }
        if (width <= 0 || height <= 0 || nodeWidth <= 0) throw new IllegalArgumentException(
                "width/height/nodeWidth must be > 0: " + width + "x" + height + "x" + nodeWidth);
        if (gap < 0) throw new IllegalArgumentException("gap must be >= 0: " + gap);

        List<String> nodes = data.getNodes();
        List<SankeyData.Link> links = data.getLinks();

        // —— 吞吐预计算（与 SankeyData.nodeThroughput 同口径：入流 + 出流）——
        Map<String, Double> thr = new LinkedHashMap<String, Double>();
        for (String n : nodes) thr.put(n, Double.valueOf(0));
        for (SankeyData.Link l : links) {
            thr.put(l.getSrc(), Double.valueOf(thr.get(l.getSrc()).doubleValue() + l.getValue()));
            thr.put(l.getDst(), Double.valueOf(thr.get(l.getDst()).doubleValue() + l.getValue()));
        }

        // —— 列分层：最长入边路径深度 col(n) = max(col(src)+1) over 入边，拓扑序（Kahn）DP ——
        Map<String, Integer> indeg = new LinkedHashMap<String, Integer>();
        Map<String, List<SankeyData.Link>> outLinks = new LinkedHashMap<String, List<SankeyData.Link>>();
        for (String n : nodes) {
            indeg.put(n, Integer.valueOf(0));
            outLinks.put(n, new ArrayList<SankeyData.Link>());
        }
        for (SankeyData.Link l : links) {
            indeg.put(l.getDst(), Integer.valueOf(indeg.get(l.getDst()).intValue() + 1));
            outLinks.get(l.getSrc()).add(l);
        }
        Map<String, Integer> colOf = new LinkedHashMap<String, Integer>();
        Deque<String> queue = new ArrayDeque<String>();
        for (String n : nodes) {
            colOf.put(n, Integer.valueOf(0));
            if (indeg.get(n).intValue() == 0) queue.add(n);
        }
        int processed = 0;
        while (!queue.isEmpty()) {
            String u = queue.poll();
            processed++;
            int colU = colOf.get(u).intValue();
            for (SankeyData.Link l : outLinks.get(u)) {
                String v = l.getDst();
                if (colOf.get(v).intValue() < colU + 1) colOf.put(v, Integer.valueOf(colU + 1));
                int left = indeg.get(v).intValue() - 1;
                indeg.put(v, Integer.valueOf(left));
                if (left == 0) queue.add(v);
            }
        }
        if (processed < nodes.size()) throw new IllegalArgumentException(
                "data must be acyclic (defensive; SankeyData already rejects cycles)");
        int colCount = 0;
        for (Integer c : colOf.values()) {
            if (c.intValue() + 1 > colCount) colCount = c.intValue() + 1;
        }

        // —— 每列成员（声明序入列）→ 初始按名称字典序 ——
        List<List<String>> cols = new ArrayList<List<String>>();
        for (int i = 0; i < colCount; i++) cols.add(new ArrayList<String>());
        for (String n : nodes) cols.get(colOf.get(n).intValue()).add(n);
        for (List<String> col : cols) Collections.sort(col);

        // —— 节点高：全图统一 maxThroughput，节点高 = thr/maxThr × colAvail(col)（colAvail 不足时钳 0）——
        double maxThr = 0;
        for (Double t : thr.values()) {
            if (t.doubleValue() > maxThr) maxThr = t.doubleValue();
        }
        final Map<String, Double> hs = new LinkedHashMap<String, Double>();
        for (int i = 0; i < colCount; i++) {
            double colAvail = height - (cols.get(i).size() - 1) * gap;
            for (String n : cols.get(i)) {
                double h = maxThr > 0 ? Math.max(0, thr.get(n).doubleValue() / maxThr * colAvail) : 0;
                hs.put(n, Double.valueOf(h));
            }
        }

        // —— 节点连线对端表（按声明序，重复对端保留——重心按连线计均值）——
        final Map<String, List<String>> partners = new LinkedHashMap<String, List<String>>();
        for (String n : nodes) partners.put(n, new ArrayList<String>());
        for (SankeyData.Link l : links) {
            partners.get(l.getSrc()).add(l.getDst());
            partners.get(l.getDst()).add(l.getSrc());
        }

        // —— y：列内容垂直居中（V6 T2）——列内容总高 < height 时整体下移 (height−contentH)/2，超出维持顶对齐 ——
        final Map<String, Double> ys = new LinkedHashMap<String, Double>();
        for (List<String> col : cols) assignColumnY(col, hs, ys, gap, height);

        // —— 重心松弛：每轮每列按「全部连线对端 y 中心均值」稳定重排（并列保持名称序），
        //    扫掠方向逐轮交替 L→R / R→L；单节点列无可重排跳过 ——
        for (int r = 0; r < rounds && colCount >= 2; r++) {
            boolean l2r = r % 2 == 0;
            for (int i = 0; i < colCount; i++) {
                int c = l2r ? i : colCount - 1 - i;
                List<String> col = cols.get(c);
                if (col.size() < 2) continue;
                final Map<String, Double> bary = new LinkedHashMap<String, Double>();
                for (String n : col) {
                    List<String> ps = partners.get(n);
                    if (ps.isEmpty()) {
                        bary.put(n, Double.valueOf(ys.get(n).doubleValue() + hs.get(n).doubleValue() / 2));
                        continue;
                    }
                    double sum = 0;
                    for (String p : ps) {
                        sum += ys.get(p).doubleValue() + hs.get(p).doubleValue() / 2;
                    }
                    bary.put(n, Double.valueOf(sum / ps.size()));
                }
                Collections.sort(col, new Comparator<String>() {
                    /** 重心松弛排序：先按对端 y 中心均值（bary）升序，并列回退名称字典序（稳定）。 */
                    public int compare(String a, String b) {
                        int byBary = Double.compare(bary.get(a).doubleValue(), bary.get(b).doubleValue());
                        return byBary != 0 ? byBary : a.compareTo(b);
                    }
                });
                assignColumnY(col, hs, ys, gap, height);
            }
        }

        // —— 列 x 坐标：col i 的 x = i × (width − nodeWidth) / (C − 1)，单列 0 ——
        Map<String, Point2D.Double> positions = new LinkedHashMap<String, Point2D.Double>();
        for (int i = 0; i < colCount; i++) {
            double x = colCount == 1 ? 0 : i * (width - nodeWidth) / (colCount - 1);
            for (String n : cols.get(i)) {
                positions.put(n, new Point2D.Double(x, ys.get(n).doubleValue()));
            }
        }

        // —— 连线段：源侧按出边声明序累加 outOffset 比例分配，目标侧同理按入边序；
        //    有连线的节点 thr 必 > 0（吞吐含该链接值），无除零风险 ——
        Map<String, Double> outOff = new LinkedHashMap<String, Double>();
        Map<String, Double> inOff = new LinkedHashMap<String, Double>();
        for (String n : nodes) {
            outOff.put(n, Double.valueOf(0));
            inOff.put(n, Double.valueOf(0));
        }
        List<Segment> segments = new ArrayList<Segment>(links.size());
        for (SankeyData.Link l : links) {
            String src = l.getSrc();
            String dst = l.getDst();
            double ySrc = ys.get(src).doubleValue();
            double yDst = ys.get(dst).doubleValue();
            double hSrc = hs.get(src).doubleValue();
            double hDst = hs.get(dst).doubleValue();
            double tSrc = thr.get(src).doubleValue();
            double tDst = thr.get(dst).doubleValue();
            double sy0 = ySrc + outOff.get(src).doubleValue() / tSrc * hSrc;
            outOff.put(src, Double.valueOf(outOff.get(src).doubleValue() + l.getValue()));
            double sy1 = ySrc + outOff.get(src).doubleValue() / tSrc * hSrc;
            double ty0 = yDst + inOff.get(dst).doubleValue() / tDst * hDst;
            inOff.put(dst, Double.valueOf(inOff.get(dst).doubleValue() + l.getValue()));
            double ty1 = yDst + inOff.get(dst).doubleValue() / tDst * hDst;
            segments.add(new Segment(positions.get(src).x + nodeWidth, sy0, sy1,
                    positions.get(dst).x, ty0, ty1, sy1 - sy0));
        }
        return new Result(positions, hs, colOf, segments);
    }

    /**
     * 单列 y 重排（V6 T2 列垂直居中）：内容总高 contentH = Σh + (n−1)×gap，
     * contentH &lt; height 时首节点 y = (height − contentH) / 2（列内容垂直居中），否则 0（顶对齐）；
     * 列内自该基线向下累加 节点高 + gap（列内相对间距不变，整体平移，守恒不变量不受影响）。
     */
    private static void assignColumnY(List<String> col, Map<String, Double> hs, Map<String, Double> ys,
            double gap, double height) {
        double contentH = 0;
        for (String n : col) contentH += hs.get(n).doubleValue();
        contentH += (col.size() - 1) * gap;
        double y = Math.max(0, (height - contentH) / 2);
        for (String n : col) {
            ys.put(n, Double.valueOf(y));
            y += hs.get(n).doubleValue() + gap;
        }
    }

    // ==================== 结果对象 ====================

    /** 单条连线段：源/目标侧上下沿 y + 源侧宽（width = value/nodeThroughput(src) × nodeHeight(src)）。不可变。 */
    public static final class Segment {
        public final double sx;
        public final double sy0;
        public final double sy1;
        public final double tx;
        public final double ty0;
        public final double ty1;
        public final double width;

        /**
         * 创建连线段（布局内部按链接声明序逐段累积偏移构造，消费方通常经 {@link Result} 取段）。
         *
         * @param sx    源侧 x（源节点右沿）
         * @param sy0   源侧上沿 y
         * @param sy1   源侧下沿 y
         * @param tx    目标侧 x（目标节点左沿）
         * @param ty0   目标侧上沿 y
         * @param ty1   目标侧下沿 y
         * @param width 段宽 = value/nodeThroughput(src) × nodeHeight(src)
         */
        public Segment(double sx, double sy0, double sy1, double tx, double ty0, double ty1, double width) {
            this.sx = sx;
            this.sy0 = sy0;
            this.sy1 = sy1;
            this.tx = tx;
            this.ty0 = ty0;
            this.ty1 = ty1;
            this.width = width;
        }
    }

    /** 布局结果：节点位置（左上角）/高度/列号 + 连线段列表。查询不可变（Point2D 返回防御拷贝）。 */
    public static final class Result {
        private final Map<String, Point2D.Double> positions;
        private final Map<String, Double> heights;
        private final Map<String, Integer> columns;
        private final List<Segment> segments;

        Result(Map<String, Point2D.Double> positions, Map<String, Double> heights,
               Map<String, Integer> columns, List<Segment> segments) {
            this.positions = Collections.unmodifiableMap(new LinkedHashMap<String, Point2D.Double>(positions));
            this.heights = Collections.unmodifiableMap(new LinkedHashMap<String, Double>(heights));
            this.columns = Collections.unmodifiableMap(new LinkedHashMap<String, Integer>(columns));
            this.segments = Collections.unmodifiableList(new ArrayList<Segment>(segments));
        }

        /** 节点矩形左上角；未命中名 IAE。每次返回新拷贝（Point2D 可变，防外泄）。 */
        public Point2D.Double nodePosition(String name) {
            Point2D.Double p = positions.get(name);
            if (p == null) throw new IllegalArgumentException("unknown node: " + name);
            return new Point2D.Double(p.x, p.y);
        }

        /** 节点高（∝ throughput 归一）；未命中名 IAE。 */
        public double nodeHeight(String name) {
            Double h = heights.get(name);
            if (h == null) throw new IllegalArgumentException("unknown node: " + name);
            return h.doubleValue();
        }

        /** 节点所在列（0 起）；未命中名 IAE。供绘制层决定标签在节点左/右侧。 */
        public int columnOf(String name) {
            Integer c = columns.get(name);
            if (c == null) throw new IllegalArgumentException("unknown node: " + name);
            return c.intValue();
        }

        /** 全部连线段，与 {@link SankeyData#getLinks()} 同序；不可修改视图。 */
        public List<Segment> linkSegments() {
            return segments;
        }
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        final double TOL = 1e-6;

        // —— 样本 1：3 列能量流 2 源→1 中→2 目（4 链，中节点平衡流 in=30=out），gap=0 手算基准 ——
        SankeyData d1 = new SankeyData();
        d1.addNode("S1");
        d1.addNode("S2");
        d1.addNode("M");
        d1.addNode("T1");
        d1.addNode("T2");
        d1.addLink("S1", "M", 10);
        d1.addLink("S2", "M", 20);
        d1.addLink("M", "T1", 15);
        d1.addLink("M", "T2", 15);
        Result r1 = layout(d1, 600, 300, 20, 0);

        // 分层：S*=0、M=1、T*=2；x 均分 (600−20)/2 = 290
        assert r1.columnOf("S1") == 0 && r1.columnOf("S2") == 0 : "源节点列 0";
        assert r1.columnOf("M") == 1 : "中间节点列 1";
        assert r1.columnOf("T1") == 2 && r1.columnOf("T2") == 2 : "目标节点列 2";
        assert r1.nodePosition("S1").x == 0 : "列 0 x=0";
        assert Math.abs(r1.nodePosition("M").x - 290) <= TOL : "列 1 x=290, got " + r1.nodePosition("M").x;
        assert Math.abs(r1.nodePosition("T1").x - 580) <= TOL : "列 2 x=580";
        double step1 = r1.nodePosition("M").x - r1.nodePosition("S1").x;
        double step2 = r1.nodePosition("T1").x - r1.nodePosition("M").x;
        assert Math.abs(step1 - step2) <= TOL && Math.abs(step1 - 290) <= TOL
                : "x 严格分层：相邻列 x 差 = (width−nodeWidth)/(C−1) = 290, got " + step1 + "/" + step2;

        // 节点高（手算）：thr S1=10,S2=20,M=60,T1=T2=15，maxThr=60，colAvail 全列 300（gap=0）
        assert Math.abs(r1.nodeHeight("S1") - 50) <= TOL : "h(S1)=10/60×300=50, got " + r1.nodeHeight("S1");
        assert Math.abs(r1.nodeHeight("S2") - 100) <= TOL : "h(S2)=20/60×300=100, got " + r1.nodeHeight("S2");
        assert Math.abs(r1.nodeHeight("M") - 300) <= TOL : "h(M)=60/60×300=300, got " + r1.nodeHeight("M");
        assert Math.abs(r1.nodeHeight("T1") - 75) <= TOL && Math.abs(r1.nodeHeight("T2") - 75) <= TOL
                : "h(T*)=15/60×300=75";
        // y 列垂直居中（V6 T2）：S 列内容高 50+100+0 = 150 < 300 → offset = (300−150)/2 = 75：S1(75,125)、S2(125,225)；
        // M 列满高 contentH = 300 → offset = 0（顶对齐）：M(0,300)；T 列内容高 150 → offset = 75：T1(75,150)、T2(150,225)
        assert Math.abs(r1.nodePosition("S1").y - 75) <= TOL
                && Math.abs(r1.nodePosition("S2").y - 125) <= TOL : "列 0 居中 offset=75 后 y 累加";
        assert r1.nodePosition("M").y == 0 : "满高列 offset=0（居中断言：M 首节点 y ≈ 0）";
        assert Math.abs(r1.nodePosition("T1").y - 75) <= TOL
                && Math.abs(r1.nodePosition("T2").y - 150) <= TOL : "列 2 居中 offset=75 后 y 累加";
        // 居中对称：S 列末节点底 y+h ≈ height − offset = 300 − 75 = 225
        assert Math.abs(r1.nodePosition("S2").y + r1.nodeHeight("S2") - 225) <= TOL
                : "S 列居中对称：末节点底 ≈ height − offset, got " + (r1.nodePosition("S2").y + r1.nodeHeight("S2"));

        // 同列无重叠（含 gap）：区间不交（gap=0 时允许共边），全部列
        assertNoOverlap(r1, d1, TOL);

        // 连线段手算基准（width = value/thr(src)×h(src)，gap=0 时源/目标侧宽一致 = value×300/60）
        List<SankeyData.Link> links1 = d1.getLinks();
        List<Segment> segs1 = r1.linkSegments();
        assert segs1.size() == links1.size() : "段数 = 链接数";
        double[][] expect1 = {
                // sx, sy0, sy1, tx, ty0, ty1, width —— L0 S1→M10 / L1 S2→M20 / L2 M→T1 15 / L3 M→T2 15
                // V6 T2 居中平移：S 列各 sy +75（offset 75）、M 列 ty 不变（满高 offset 0）、T 列各 ty +75；段宽字段全部不变
                {20, 75, 125, 290, 0, 50, 50},
                {20, 125, 225, 290, 50, 150, 100},
                {310, 0, 75, 580, 75, 150, 75},
                {310, 75, 150, 580, 150, 225, 75}};
        for (int i = 0; i < segs1.size(); i++) {
            Segment s = segs1.get(i);
            // 段与链接同序：段 i 的 x 端点须对齐链接 i 的源右沿/目标左沿
            assert Math.abs(s.sx - (r1.nodePosition(links1.get(i).getSrc()).x + 20)) <= TOL
                    && Math.abs(s.tx - r1.nodePosition(links1.get(i).getDst()).x) <= TOL
                    : "段 " + i + " 与链接 " + i + " 端点未对齐";
            double[] e = expect1[i];
            double[] got = {s.sx, s.sy0, s.sy1, s.tx, s.ty0, s.ty1, s.width};
            for (int k = 0; k < e.length; k++) {
                assert Math.abs(got[k] - e[k]) <= TOL
                        : "段 " + i + " 字段 " + k + " 期望 " + e[k] + " got " + got[k];
            }
        }

        // 守恒不变量（详见类注释：thr=入+出 下「中间节点=节点高」不可达，此为可达口径）
        // (a) 纯源节点：Σ出段宽 = 节点高（thr = Σ出）；纯汇节点：Σ入段宽(目标侧) = 节点高（thr = Σ入）
        double s1Out = segs1.get(0).width;
        assert Math.abs(s1Out - r1.nodeHeight("S1")) <= TOL : "纯源 S1 Σ出段宽=h(S1)";
        double s2Out = segs1.get(1).width;
        assert Math.abs(s2Out - r1.nodeHeight("S2")) <= TOL : "纯源 S2 Σ出段宽=h(S2)";
        double t1In = segs1.get(2).ty1 - segs1.get(2).ty0;
        double t2In = segs1.get(3).ty1 - segs1.get(3).ty0;
        assert Math.abs(t1In - r1.nodeHeight("T1")) <= TOL && Math.abs(t2In - r1.nodeHeight("T2")) <= TOL
                : "纯汇 T* Σ入段宽=h(T*)";
        // (b) 平衡流中间节点 M：Σ入(本侧) = Σ出(本侧) = h(M)·Σ入/thr(M) = 300×30/60 = 150
        double mIn = (segs1.get(0).ty1 - segs1.get(0).ty0) + (segs1.get(1).ty1 - segs1.get(1).ty0);
        double mOut = segs1.get(2).width + segs1.get(3).width;
        assert Math.abs(mIn - mOut) <= TOL : "平衡流中间节点 Σ入(本侧)=Σ出(本侧), got " + mIn + "/" + mOut;
        assert Math.abs(mIn - 150) <= TOL : "中间节点单侧流量宽 = h×Σ入/thr = 150, got " + mIn;
        // (c) 任意段不越出两端节点 y 区间（流量不溢出节点边沿）
        assertSegmentWithin(r1, d1, TOL);
        // (d) gap=0 全局一致性：每段源侧宽 = 目标侧宽（h/thr 比值全图一致）
        for (int i = 0; i < segs1.size(); i++) {
            Segment s = segs1.get(i);
            assert Math.abs((s.sy1 - s.sy0) - (s.ty1 - s.ty0)) <= TOL
                    : "gap=0 段 " + i + " 源/目标侧宽一致";
        }
        // 反向验证：守恒断言对破坏敏感（若 mOut 少 1% 应被发现）
        assert Math.abs((mOut * 0.99) - mIn) > TOL : "反向验证：守恒断言应对破坏敏感";

        // —— 同列排序 + gap 精确累加：gap=10 时 y(next) = y(prev)+h(prev)+gap ——
        Result rg = layout(d1, 600, 300, 20, 10);
        assertNoOverlapExact(rg, d1, 300, 10, TOL);
        // 初始按名称序：S1 在 S2 上、T1 在 T2 上
        assert rg.nodePosition("S1").y < rg.nodePosition("S2").y : "名称序 S1 上 S2 下";
        assert rg.nodePosition("T1").y < rg.nodePosition("T2").y : "名称序 T1 上 T2 下";

        // —— 样本 2：单链退化（2 节点 1 链）——两节点满高、段宽=节点高 ——
        SankeyData d2 = new SankeyData();
        d2.addNode("A");
        d2.addNode("B");
        d2.addLink("A", "B", 7);
        Result r2 = layout(d2, 400, 200, 30, 5);
        assert r2.columnOf("A") == 0 && r2.columnOf("B") == 1 : "单链两列";
        assert Math.abs(r2.nodeHeight("A") - 200) <= TOL && Math.abs(r2.nodeHeight("B") - 200) <= TOL
                : "单链两节点满高, got " + r2.nodeHeight("A") + "/" + r2.nodeHeight("B");
        assert r2.nodePosition("A").y == 0 && r2.nodePosition("B").y == 0 : "单列单节点 y=0";
        assert Math.abs(r2.nodePosition("B").x - 370) <= TOL : "单链 x(B)=(400−30)/(2−1)=370";
        Segment s2 = r2.linkSegments().get(0);
        assert Math.abs(s2.sx - 30) <= TOL && Math.abs(s2.tx - 370) <= TOL : "单链段 x：源右沿/目标左沿";
        assert Math.abs(s2.sy0 - 0) <= TOL && Math.abs(s2.sy1 - 200) <= TOL
                && Math.abs(s2.ty0 - 0) <= TOL && Math.abs(s2.ty1 - 200) <= TOL : "单链段满高 y";
        assert Math.abs(s2.width - 200) <= TOL : "单链段宽 = 节点高";

        // —— 样本 3：重心松弛收敛——名称初始序交叉 2 处，松弛后 ≤ 初始（不要求最优）——
        SankeyData d3 = new SankeyData();
        for (String n : new String[] {"A1", "A2", "B1", "B2", "C1", "C2"}) d3.addNode(n);
        d3.addLink("A1", "B2", 1);
        d3.addLink("A2", "B1", 2);
        d3.addLink("B1", "C2", 1);
        d3.addLink("B2", "C1", 2);
        Result r3Before = layout(d3, 600, 400, 20, 0, 0); // 0 轮 = 松弛前基线
        Result r3After = layout(d3, 600, 400, 20, 0);     // 3 轮松弛
        assert r3Before.columnOf("B1") == 1 && r3After.columnOf("C2") == 2 : "样本 3 三列分层";
        int before = countCrossings(d3, r3Before);
        int after = countCrossings(d3, r3After);
        assert before == 2 : "基线（名称初始序）交叉数应为 2, got " + before;
        assert after <= before : "松弛后交叉 ≤ 初始, before=" + before + " after=" + after;

        // —— 样本 4：孤立节点退化（无链接）——零高、空段、无 NaN ——
        SankeyData d4 = new SankeyData();
        d4.addNode("X");
        d4.addNode("Y");
        Result r4 = layout(d4, 100, 100, 10, 4);
        assert r4.columnOf("X") == 0 && r4.columnOf("Y") == 0 : "无链接单列";
        assert r4.nodeHeight("X") == 0 && r4.nodeHeight("Y") == 0 : "零吞吐节点零高";
        assert !Double.isNaN(r4.nodeHeight("X")) && !Double.isNaN(r4.nodePosition("X").y) : "无 NaN";
        assert r4.linkSegments().isEmpty() : "无链接无段";
        assert r4.nodePosition("X").x == 0 : "单列 x=0";
        // V6 T2 居中：零高列 contentH = 0+0+gap = 4 < 100 → offset = (100−4)/2 = 48：y(X)=48、y(Y)=48+0+4=52
        assert Math.abs(r4.nodePosition("X").y - 48) <= TOL : "零高列居中 offset=48: y(X), got "
                + r4.nodePosition("X").y;
        assert Math.abs(r4.nodePosition("Y").y - 52) <= TOL : "零高节点仍占 gap 且列居中：y(Y)=48+0+4=52, got "
                + r4.nodePosition("Y").y;

        // —— 构造性：layout 两次结果一致（纯函数无状态）——
        Result ra = layout(d1, 600, 300, 20, 0);
        Result rb = layout(d1, 600, 300, 20, 0);
        for (String n : d1.getNodes()) {
            Point2D.Double pa = ra.nodePosition(n);
            Point2D.Double pb = rb.nodePosition(n);
            assert pa.x == pb.x && pa.y == pb.y : "两次布局位置一致: " + n;
            assert ra.nodeHeight(n) == rb.nodeHeight(n) : "两次布局高度一致: " + n;
            assert ra.columnOf(n) == rb.columnOf(n) : "两次布局列号一致: " + n;
        }
        assert ra.linkSegments().size() == rb.linkSegments().size() : "两次布局段数一致";
        for (int i = 0; i < ra.linkSegments().size(); i++) {
            Segment sa = ra.linkSegments().get(i);
            Segment sb = rb.linkSegments().get(i);
            assert sa.sx == sb.sx && sa.sy0 == sb.sy0 && sa.sy1 == sb.sy1
                    && sa.tx == sb.tx && sa.ty0 == sb.ty0 && sa.ty1 == sb.ty1
                    && sa.width == sb.width : "两次布局段一致: " + i;
        }

        // —— 结果对象防御：nodePosition 拷贝 / linkSegments 不可修改 / 未命中名 IAE ——
        Point2D.Double mut = r1.nodePosition("M");
        mut.x = 999;
        mut.y = 999;
        assert r1.nodePosition("M").x != 999 && r1.nodePosition("M").y != 999 : "nodePosition 返回防御拷贝";
        boolean threw = false;
        try {
            r1.linkSegments().add(new Segment(0, 0, 0, 0, 0, 0, 0));
        } catch (UnsupportedOperationException e) {
            threw = true;
        }
        assert threw : "linkSegments 不可修改";
        threw = false;
        try {
            r1.nodePosition("不存在");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "nodePosition 未命中名 IAE";
        threw = false;
        try {
            r1.nodeHeight("不存在");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "nodeHeight 未命中名 IAE";
        threw = false;
        try {
            r1.columnOf("不存在");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "columnOf 未命中名 IAE";

        // —— IAE 组：null data / 空节点 / 非有限 / ≤0 尺寸 / gap<0 ——
        threw = false;
        try {
            layout(null, 100, 100, 10, 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null data 应抛 IAE";
        threw = false;
        try {
            layout(new SankeyData(), 100, 100, 10, 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "空节点 data 应抛 IAE";
        double[] nans = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : nans) {
            threw = false;
            try {
                layout(d1, bad, 300, 20, 0);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "width 非有限应抛 must be finite: " + bad;
            threw = false;
            try {
                layout(d1, 600, bad, 20, 0);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "height 非有限应抛 must be finite: " + bad;
            threw = false;
            try {
                layout(d1, 600, 300, bad, 0);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "nodeWidth 非有限应抛 must be finite: " + bad;
            threw = false;
            try {
                layout(d1, 600, 300, 20, bad);
            } catch (IllegalArgumentException e) {
                threw = e.getMessage().contains("must be finite");
            }
            assert threw : "gap 非有限应抛 must be finite: " + bad;
        }
        double[][] badDims = {{0, 300}, {-5, 300}, {600, 0}, {600, -5}};
        for (double[] bad : badDims) {
            threw = false;
            try {
                layout(d1, bad[0], bad[1], 20, 0);
            } catch (IllegalArgumentException e) {
                threw = true;
            }
            assert threw : "width/height ≤0 应抛 IAE: " + bad[0] + "x" + bad[1];
        }
        for (double badNW : new double[] {0, -1}) {
            threw = false;
            try {
                layout(d1, 600, 300, badNW, 0);
            } catch (IllegalArgumentException e) {
                threw = true;
            }
            assert threw : "nodeWidth ≤0 应抛 IAE: " + badNW;
        }
        threw = false;
        try {
            layout(d1, 600, 300, 20, -1);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "gap < 0 应抛 IAE";

        System.out.println("SankeyLayout self-check OK");
    }

    /** 同列相邻节点 y 区间不交（gap 可为 0，允许共边）。 */
    private static void assertNoOverlap(Result r, SankeyData d, int column, double tol) {
        String prev = null;
        for (String n : d.getNodes()) {
            if (r.columnOf(n) != column) continue;
            if (prev != null) {
                double prevBottom = r.nodePosition(prev).y + r.nodeHeight(prev);
                assert r.nodePosition(n).y >= prevBottom - tol
                        : "列 " + column + " 节点重叠: " + prev + " 底 " + prevBottom + " vs " + n + " 顶 "
                        + r.nodePosition(n).y;
            }
            prev = n;
        }
    }

    /** 全部列做无重叠检查。 */
    private static void assertNoOverlap(Result r, SankeyData d, double tol) {
        for (String n : d.getNodes()) {
            int c = r.columnOf(n);
            assertNoOverlap(r, d, c, tol);
        }
    }

    /** 全部列 y 累加精确断言（V6 T2 居中后）：y(next) = y(prev)+h(prev)+gap，首节点 y = 列居中 offset。 */
    private static void assertNoOverlapExact(Result r, SankeyData d, double height, double gap, double tol) {
        Map<Integer, List<String>> byCol = new LinkedHashMap<Integer, List<String>>();
        for (String n : d.getNodes()) {
            List<String> col = byCol.get(Integer.valueOf(r.columnOf(n)));
            if (col == null) {
                col = new ArrayList<String>();
                byCol.put(Integer.valueOf(r.columnOf(n)), col);
            }
            col.add(n);
        }
        for (List<String> col : byCol.values()) {
            col.sort(new Comparator<String>() {
                /** 自检排序：按布局后的节点 y 升序整理列内顺序（供累加断言逐节点核对）。 */
                public int compare(String a, String b) {
                    return Double.compare(r.nodePosition(a).y, r.nodePosition(b).y);
                }
            });
            double contentH = 0;
            for (String n : col) contentH += r.nodeHeight(n);
            contentH += (col.size() - 1) * gap;
            double expectY = Math.max(0, (height - contentH) / 2);
            for (String n : col) {
                assert Math.abs(r.nodePosition(n).y - expectY) <= tol
                        : "y 累加期望 " + expectY + " got " + r.nodePosition(n).y;
                expectY += r.nodeHeight(n) + gap;
            }
        }
    }

    /** 每段源侧 y 区间 ⊆ 源节点区间、目标侧 ⊆ 目标节点区间（流量不溢出节点边沿）。 */
    private static void assertSegmentWithin(Result r, SankeyData d, double tol) {
        List<SankeyData.Link> links = d.getLinks();
        List<Segment> segs = r.linkSegments();
        for (int i = 0; i < links.size(); i++) {
            Segment s = segs.get(i);
            String src = links.get(i).getSrc();
            String dst = links.get(i).getDst();
            assert s.sy0 >= r.nodePosition(src).y - tol
                    && s.sy1 <= r.nodePosition(src).y + r.nodeHeight(src) + tol
                    : "段 " + i + " 源侧越出 " + src;
            assert s.ty0 >= r.nodePosition(dst).y - tol
                    && s.ty1 <= r.nodePosition(dst).y + r.nodeHeight(dst) + tol
                    : "段 " + i + " 目标侧越出 " + dst;
        }
    }

    /** 相邻列间链接对交叉计数：src 序与 dst 序相反的链接对数（同列内按 y 定序）。 */
    private static int countCrossings(SankeyData d, Result r) {
        int maxCol = 0;
        for (String n : d.getNodes()) {
            if (r.columnOf(n) > maxCol) maxCol = r.columnOf(n);
        }
        List<SankeyData.Link> links = d.getLinks();
        int crossings = 0;
        for (int c = 0; c < maxCol; c++) {
            List<SankeyData.Link> between = new ArrayList<SankeyData.Link>();
            for (SankeyData.Link l : links) {
                if (r.columnOf(l.getSrc()) == c && r.columnOf(l.getDst()) == c + 1) between.add(l);
            }
            for (int i = 0; i < between.size(); i++) {
                for (int j = i + 1; j < between.size(); j++) {
                    SankeyData.Link a = between.get(i);
                    SankeyData.Link b = between.get(j);
                    double sa = r.nodePosition(a.getSrc()).y;
                    double sb = r.nodePosition(b.getSrc()).y;
                    double da = r.nodePosition(a.getDst()).y;
                    double db = r.nodePosition(b.getDst()).y;
                    if ((sa - sb) * (da - db) < 0) crossings++;
                }
            }
        }
        return crossings;
    }

    /** 自检入口：列分层/x 均分/手算段基准/守恒不变量/重心松弛/防御与 IAE 全套等断言。 */
    public static void main(String[] args) {
        selfCheck();
    }
}
