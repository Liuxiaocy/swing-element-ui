package org.swelement.chart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 桑基图数据集：节点 + 无环链接 + 变更监听（可视化 V5 spec §5.1），风格镜像 {@link ChartData}。
 * <p>约束：节点名非空（null/空串/全空白拒绝）且唯一；链接两端必须为已注册节点；
 * 值必须有限且 &gt; 0（NaN/±∞ 统一拒绝，消息含 "must be finite"，V5 T1 裁定口径）；
 * 拒绝自环（src==dst）与成环——addLink 前在既有链接上从 dst 出发 DFS 检查可达 src，
 * 可达则新链接首尾相接成环（消息含 "link would create a cycle"）。
 * <p>吞吐 {@link #nodeThroughput(String)} = 入流 + 出流之和（布局归一口径，与 SankeyLayout 共享）。
 */
public final class SankeyData {

    /** 数据变更监听。 */
    public interface SankeyDataListener { void dataChanged(); }

    /** 单条链接的不可变值对象。 */
    public static final class Link {
        private final String src;
        private final String dst;
        private final double value;

        Link(String src, String dst, double value) {
            this.src = src;
            this.dst = dst;
            this.value = value;
        }

        /** 源节点名（须已注册）。 */
        public String getSrc() { return src; }

        /** 目标节点名（须已注册）。 */
        public String getDst() { return dst; }

        /** 链接流量值（> 0，布局按此分配带宽）。 */
        public double getValue() { return value; }
    }

    private final List<String> nodes = new ArrayList<String>();
    private final Set<String> nodeSet = new HashSet<String>();
    private final List<Link> links = new ArrayList<Link>();
    private final java.util.Map<String, java.util.List<String>> adjacency = new java.util.HashMap<String, java.util.List<String>>();   // src→dst 邻接表（成环检测用）
    private final List<SankeyDataListener> listeners = new ArrayList<SankeyDataListener>();

    /** null/空串（含全空白）抛 IAE；重名抛 IAE。 */
    public void addNode(String name) {
        if (name == null || name.trim().length() == 0) throw new IllegalArgumentException(
                "node name cannot be null or blank");
        if (!nodeSet.add(name)) throw new IllegalArgumentException("duplicate node: " + name);
        nodes.add(name);
        fireChanged();
    }

    /**
     * 校验顺序：端点非 null → 节点命中 → 值有限（NaN/±∞ 统一拒绝 "must be finite"，V5 T1 口径；
     * NaN 会让 ≤0 比较恒 false 静默漏过，故必须在最前）→ 值 &gt; 0 → 非自环 → 非成环。
     */
    public void addLink(String src, String dst, double value) {
        if (src == null || dst == null) throw new IllegalArgumentException("link endpoints cannot be null");
        if (!nodeSet.contains(src)) throw new IllegalArgumentException("unknown node: " + src);
        if (!nodeSet.contains(dst)) throw new IllegalArgumentException("unknown node: " + dst);
        if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException(
                "value must be finite: " + value);
        if (value <= 0d) throw new IllegalArgumentException("value must be > 0: " + value);
        if (src.equals(dst)) throw new IllegalArgumentException("self loop not allowed: " + src);
        if (reaches(dst, src)) throw new IllegalArgumentException(
                "link would create a cycle: " + src + " -> " + dst);
        links.add(new Link(src, dst, value));
        java.util.List<String> adj = adjacency.get(src);
        if (adj == null) { adj = new java.util.ArrayList<String>(); adjacency.put(src, adj); }
        adj.add(dst);
        fireChanged();
    }

    /** 不可变节点视图。 */
    public List<String> getNodes() { return Collections.unmodifiableList(nodes); }

    /** 不可变链接视图（{@link Link} 本身不可变，视图即防御边界）。 */
    public List<Link> getLinks() { return Collections.unmodifiableList(links); }

    /** 节点数（含孤立节点）。 */
    public int nodeCount() { return nodes.size(); }

    /** 链接数。 */
    public int linkCount() { return links.size(); }

    /** 入流 + 出流之和；未命中节点抛 IAE。孤立节点（无任何链接）返回 0。 */
    public double nodeThroughput(String name) {
        if (name == null || !nodeSet.contains(name)) throw new IllegalArgumentException(
                "unknown node: " + name);
        double sum = 0d;
        for (Link l : links) {
            if (l.src.equals(name) || l.dst.equals(name)) sum += l.value;
        }
        return sum;
    }

    /**
     * 成环检测：从 {@code from} 沿既有链接正向 DFS，判断能否到达 {@code target}。
     * addLink(src→dst) 前以 {@code reaches(dst, src)} 判定——dst 可达 src 时，
     * 新链接 src→dst 与既有路径 dst→…→src 首尾相接成环。迭代栈避免深图递归溢出。
     */
    private boolean reaches(String from, String target) {
        Set<String> visited = new HashSet<String>();
        Deque<String> stack = new ArrayDeque<String>();
        stack.push(from);
        while (!stack.isEmpty()) {
            String cur = stack.pop();
            if (cur.equals(target)) return true;
            if (!visited.add(cur)) continue;
            java.util.List<String> next = adjacency.get(cur);   // 邻接表（批二十二：原全量扫描 links → O(V·E²)）
            if (next != null) stack.addAll(next);
        }
        return false;
    }

    /** 注册数据变更监听（addNode/addLink 成功后回调；同一监听可重复注册，回调多次）。 */
    public void addListener(SankeyDataListener l) { listeners.add(l); }

    /** 注销监听（未注册时无操作）。 */
    public void removeListener(SankeyDataListener l) { listeners.remove(l); }

    private void fireChanged() {
        for (SankeyDataListener l : new ArrayList<SankeyDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // 建图：4 节点 3 链，吞吐 = 入流 + 出流
        SankeyData d = new SankeyData();
        final int[] fired = {0};
        d.addListener(new SankeyData.SankeyDataListener() { public void dataChanged() { fired[0]++; } });
        d.addNode("甲");
        d.addNode("乙");
        d.addNode("丙");
        d.addNode("丁");
        assert d.nodeCount() == 4 : "节点数";
        d.addLink("甲", "乙", 10);
        d.addLink("乙", "丙", 20);
        d.addLink("乙", "丁", 30);
        assert d.linkCount() == 3 : "链接数";
        assert d.nodeThroughput("甲") == 10d : "源节点吞吐 = 出流";
        assert d.nodeThroughput("乙") == 60d : "中间节点吞吐 = 入 + 出 (10+20+30), got " + d.nodeThroughput("乙");
        assert d.nodeThroughput("丙") == 20d && d.nodeThroughput("丁") == 30d : "叶节点吞吐 = 入流";
        assert fired[0] == 7 : "addNode/addLink 均应通知, got " + fired[0];
        assert d.getNodes().equals(java.util.Arrays.asList("甲", "乙", "丙", "丁")) : "节点内容";
        assert d.getLinks().get(0).getSrc().equals("甲") && d.getLinks().get(0).getDst().equals("乙")
                && d.getLinks().get(0).getValue() == 10d : "Link 不可变三元组";

        // 五组 IAE：重复节点 / null·空串·全空白节点 / 节点未命中 / 自环 / 值 ≤0 + 非有限
        boolean threw = false;
        try { d.addNode("甲"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复节点应抛 IAE";
        threw = false;
        try { d.addNode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 节点应抛 IAE";
        threw = false;
        try { d.addNode(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空串节点应抛 IAE";
        threw = false;
        try { d.addNode("   "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "全空白节点应抛 IAE";
        threw = false;
        try { d.addLink("甲", "不存在", 5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "节点未命中应抛 IAE";
        threw = false;
        try { d.addLink("甲", "甲", 5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "自环应抛 IAE";
        double[] bads = {0d, -1d, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : bads) {
            threw = false;
            try { d.addLink("甲", "丙", bad); } catch (IllegalArgumentException e) {
                threw = (bad == 0d || bad == -1d) || e.getMessage().contains("must be finite");
            }
            assert threw : "值 " + bad + " 应拒绝（非有限消息含 must be finite）";
        }
        assert d.linkCount() == 3 : "失败 addLink 不应落库";
        assert d.nodeCount() == 4 : "失败 addNode 不应落库";
        assert fired[0] == 7 : "失败变更不应通知, got " + fired[0];

        // 成环 DFS：A→B 后 B→A 抛（消息含 cycle）
        SankeyData c1 = new SankeyData();
        c1.addNode("A");
        c1.addNode("B");
        c1.addLink("A", "B", 1);
        threw = false;
        try { c1.addLink("B", "A", 1); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("cycle"); }
        assert threw : "B→A 应判成环, got " + c1.linkCount() + " links";
        assert c1.linkCount() == 1 : "成环链接不应落库";
        // A→B→C 后 C→A 抛
        SankeyData c2 = new SankeyData();
        c2.addNode("A");
        c2.addNode("B");
        c2.addNode("C");
        c2.addLink("A", "B", 1);
        c2.addLink("B", "C", 1);
        threw = false;
        try { c2.addLink("C", "A", 1); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("cycle"); }
        assert threw : "C→A 应判成环";
        assert c2.linkCount() == 2 : "成环链接不应落库";
        // 菱形（A→B→D、A→C→D 两条并行路径）无环，不得误报
        c2.addNode("D");
        c2.addLink("C", "D", 1);
        c2.addLink("A", "C", 1);
        assert c2.linkCount() == 4 : "菱形无环应合法, got " + c2.linkCount();
        // 环口再挂边仍被拒：D→B 会闭合成环
        threw = false;
        try { c2.addLink("D", "B", 1); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("cycle"); }
        assert threw : "D→B 闭合成环应拒";

        // 汇合链（visited-continue 分支覆盖，T5 Minor 回归保护）：X→Y、X→Z、Y→W、Z→W
        // 两路在 W 汇合——addLink("U","X") 触发 reaches("X","U") 时 W 被二次弹栈走
        // visited-continue，须正确返回 false（汇合不误报成环）
        SankeyData f = new SankeyData();
        for (String n : new String[] {"U", "X", "Y", "Z", "W"}) f.addNode(n);
        f.addLink("X", "Y", 1);
        f.addLink("X", "Z", 1);
        f.addLink("Y", "W", 1);
        f.addLink("Z", "W", 1);
        f.addLink("U", "X", 1);
        assert f.linkCount() == 5 : "汇合链 + U→X 应合法入链, got " + f.linkCount();

        // 无环多级链合法（L0→L1→L2→L3 + 跳层 L0→L3）
        SankeyData m = new SankeyData();
        for (String n : new String[] {"L0", "L1", "L2", "L3"}) m.addNode(n);
        m.addLink("L0", "L1", 1);
        m.addLink("L1", "L2", 1);
        m.addLink("L2", "L3", 1);
        m.addLink("L0", "L3", 1);
        assert m.linkCount() == 4 : "无环多级链 + 跳层应合法";
        assert m.nodeThroughput("L1") == 2d && m.nodeThroughput("L3") == 2d
                : "多级链吞吐（L3 入流 = L2 1 + L0 跳层 1）, got " + m.nodeThroughput("L1") + "/" + m.nodeThroughput("L3");
        threw = false;
        try { m.addLink("L3", "L0", 1); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("cycle"); }
        assert threw : "多级链闭合应成环";

        // 不可变视图 + 防御：getNodes/getLinks 均拒改
        List<String> nv = d.getNodes();
        threw = false;
        try { nv.add("戊"); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getNodes 应为不可变视图";
        List<SankeyData.Link> lv = d.getLinks();
        threw = false;
        try { lv.add(d.getLinks().get(0)); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getLinks 应为不可变视图";
        assert d.nodeCount() == 4 && d.linkCount() == 3 : "视图篡改不影响内部";
        threw = false;
        try { d.nodeThroughput("不存在"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "吞吐未命中应抛 IAE";

        // listener：remove 后不再通知
        SankeyData.SankeyDataListener l = new SankeyData.SankeyDataListener() {
            /** 自检监听：以 100 为步进计数，与主监听（步进 1）区分注销效果。 */
            public void dataChanged() { fired[0] += 100; }
        };
        d.addListener(l);
        d.addNode("戊");
        assert fired[0] == 108 : "addListener 生效, got " + fired[0];
        d.removeListener(l);
        d.addNode("己");
        assert fired[0] == 109 : "removeListener 后不再通知（基础监听 +1 仍生效）, got " + fired[0];
        System.out.println("SankeyData self-check OK");
    }

    /** 自检入口：成环检测/吞吐口径/唯一性校验/监听注销等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
