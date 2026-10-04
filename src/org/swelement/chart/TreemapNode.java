package org.swelement.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 树图（Treemap）数据节点：不可变值对象，叶子携带正值，分组携带子节点（可视化 V5 spec §4.1）。
 * <p>校验口径（V5 T1 统一）：
 * <ul>
 *   <li>{@link #leaf(String, double)}：name 非 null 且 trim 后非空（IAE "name cannot be null or
 *       blank"，V6 T4 对齐 SankeyData 口径）；value &gt; 0 且有限——NaN/±∞ 统一拒绝，
 *       消息含 {@code "must be finite"}（IAE）。</li>
 *   <li>{@link #group(String, List)}：name 非 null 且 trim 后非空（IAE）；children 非 null 非空且元素非 null（IAE）；
 *       本节点值 = 子节点值之和（递归求和），和溢出为非有限值时拒绝（消息含 {@code "must be finite"}）。</li>
 * </ul>
 * 不可变：children 以防御性拷贝 + 不可修改视图持有；叶子 {@link #getChildren()} 返回空列表。
 * 纯数据类，无 Swing 依赖，selfCheck 可 headless 运行。
 */
public final class TreemapNode {

    private final String name;
    private final double value;
    private final List<TreemapNode> children; // 叶子为空列表

    private TreemapNode(String name, double value, List<TreemapNode> children) {
        this.name = name;
        this.value = value;
        this.children = children;
    }

    /** 叶子节点：value 必须 &gt; 0 且有限（NaN/±∞ → IAE "must be finite"，V5 T1 口径）。 */
    public static TreemapNode leaf(String name, double value) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name cannot be null or blank");
        }
        // V5 T1：先拒非有限值（NaN 会让 value <= 0 比较恒 false 静默漏过）
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException("value must be finite: " + value);
        }
        if (value <= 0) throw new IllegalArgumentException("value must be > 0: " + value);
        return new TreemapNode(name, value, Collections.<TreemapNode>emptyList());
    }

    /** 分组节点：children 非 null 非空且元素非 null（IAE）；本节点值 = 子值和（和非有限 → IAE）。 */
    public static TreemapNode group(String name, List<TreemapNode> children) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name cannot be null or blank");
        }
        if (children == null || children.isEmpty()) {
            throw new IllegalArgumentException("children cannot be null or empty");
        }
        double sum = 0;
        for (TreemapNode child : children) {
            if (child == null) throw new IllegalArgumentException("children element cannot be null");
            sum += child.value;
        }
        if (Double.isNaN(sum) || Double.isInfinite(sum)) {
            throw new IllegalArgumentException("sum of children values must be finite: " + sum);
        }
        return new TreemapNode(name, sum, Collections.unmodifiableList(new ArrayList<TreemapNode>(children)));
    }

    /** 节点名（叶子标签/分组标题）。 */
    public String getName() { return name; }

    /** 节点值：叶子为正值，分组 = 子节点值递归和。 */
    public double getValue() { return value; }

    /** 叶子返回空列表；分组返回不可修改视图（防御性拷贝构造）。 */
    public List<TreemapNode> getChildren() { return children; }

    /** 是否叶子（children 为空即叶子；无「空分组」形态——group 至少一个子节点）。 */
    public boolean isLeaf() { return children.isEmpty(); }

    // ==================== 自检 ====================

    static void selfCheck() {
        // TreemapNode：leaf/group 校验、值语义、不可变
        TreemapNode a = leaf("A", 100);
        TreemapNode b = leaf("B", 60);
        assert a.isLeaf() && b.isLeaf() : "leaf 应为叶子";
        assert "A".equals(a.getName()) && a.getValue() == 100d : "leaf getter";
        assert a.getChildren().isEmpty() : "叶子 children 为空列表";

        List<TreemapNode> kids = new ArrayList<TreemapNode>();
        kids.add(a);
        kids.add(b);
        TreemapNode root = group("root", kids);
        assert !root.isLeaf() : "group 非叶子";
        assert root.getValue() == 160d : "group 值 = 子值和";
        assert root.getChildren().size() == 2 && root.getChildren().get(0) == a : "group children 保序";
        boolean threw = false;
        try { root.getChildren().add(leaf("X", 1)); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "group children 应为不可修改视图";
        // 不可变：构造后再改源列表不影响节点
        kids.add(leaf("C", 5));
        assert root.getChildren().size() == 2 : "构造后源列表变更不影响节点";
        // 嵌套 group：值递归求和
        TreemapNode outer = group("outer", Arrays.asList(root, leaf("D", 40)));
        assert !outer.isLeaf() && outer.getValue() == 200d : "嵌套 group 值 = 递归求和";

        // IAE：leaf name 非空；value > 0
        threw = false;
        try { leaf(null, 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "leaf null name 应抛 IAE";
        // V6 T4：name 空串/纯空白同拒（对齐 SankeyData 口径）；V8：消息内容断言对齐 NaN 用例
        String[] blankNames = {"", "   "};
        for (String blank : blankNames) {
            threw = false;
            try { leaf(blank, 1); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("null or blank"); }
            assert threw : "leaf 空白 name 应抛含 null or blank 的 IAE: \"" + blank + "\"";
            threw = false;
            try { group(blank, kids); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("null or blank"); }
            assert threw : "group 空白 name 应抛含 null or blank 的 IAE: \"" + blank + "\"";
        }
        double[] nonPositive = {0d, -1d};
        for (double bad : nonPositive) {
            threw = false;
            try { leaf("x", bad); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "leaf value=" + bad + " 应抛 IAE";
        }
        // V5 T1 口径：NaN/±∞ 拒绝且消息含 must be finite
        double[] bads = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : bads) {
            threw = false;
            try { leaf("x", bad); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
            assert threw : "leaf 非有限 value 应抛 must be finite: " + bad;
        }
        // IAE：group name 非空 / children 非空非 null / 元素非 null
        threw = false;
        try { group(null, kids); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "group null name 应抛 IAE";
        threw = false;
        try { group("g", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "group null children 应抛 IAE";
        threw = false;
        try { group("g", new ArrayList<TreemapNode>()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "group 空 children 应抛 IAE";
        List<TreemapNode> withNull = new ArrayList<TreemapNode>();
        withNull.add(a);
        withNull.add(null);
        threw = false;
        try { group("g", withNull); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "group children 含 null 元素应抛 IAE";
        // 防御：子值和溢出为非有限值 → IAE must be finite
        List<TreemapNode> huge = Arrays.asList(leaf("p", Double.MAX_VALUE), leaf("q", Double.MAX_VALUE));
        threw = false;
        try { group("g", huge); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
        assert threw : "group 子值和溢出应抛 must be finite";

        System.out.println("TreemapNode self-check OK");
    }

    /** 自检入口：leaf/group 校验/递归求和/不可变视图等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
