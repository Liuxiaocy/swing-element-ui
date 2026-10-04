package org.swelement.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * squarify 矩形树图布局（Bruls/Huizing/van Wijk），纯函数类（可视化 V5 spec §4.2）。
 * <p>算法语义：容器内子节点按值<b>降序</b>处理；维护当前「行」，试探加入下一节点——
 * 若加入后该行的最差纵横比（行内矩形 max(宽/高, 高/宽) 的最大值）不劣于加入前则加入，
 * 否则定型当前行（行厚 = 行面积和 ÷ 容器短边长，行内节点沿短边堆叠，末项取余保证铺满），
 * 剩余区域换向继续，直到节点用尽（末行行厚取满剩余长边）。
 * <p>分组节点递归：定型矩形若对应分组节点，则在其矩形内对其子节点递归 squarify；
 * 输出仅含<b>叶子</b>矩形，顺序按定型序。
 * <p>{@link Rect#getPath()}：每层为该层分组节点 children（<b>原始顺序</b>，非排序后）中的下标链，
 * 与 {@link TreemapNode#getChildren()} 一致，供着色（path[0] = 顶层子树序号）与下钻定位；
 * 根本身为叶子时 path 为空数组。
 * <p>校验：w/h ≤ 0 或非有限（NaN/±∞ → 消息含 {@code "must be finite"}，V5 T1 口径）→ IAE；
 * root null → IAE；总值 ≤ 0 → IAE（防御性，公共工厂已保证正值）。
 * 极端悬殊值（如 10000:1）不抛异常，但不保证纵横比 ≤ 2（spec §7 注明，常见树形 ≤ 2）。
 */
public final class Squarify {

    private Squarify() { }

    /** squarify 布局：返回每个叶子的矩形与其路径（叶子顺序按定型序，不可修改列表）。 */
    public static List<Rect> layout(TreemapNode root, double w, double h) {
        if (root == null) throw new IllegalArgumentException("root cannot be null");
        // V5 T1 口径：先拒非有限尺寸（NaN 会让 w <= 0 比较恒 false 静默漏过）
        if (Double.isNaN(w) || Double.isInfinite(w) || Double.isNaN(h) || Double.isInfinite(h)) {
            throw new IllegalArgumentException("w and h must be finite: " + w + "x" + h);
        }
        if (w <= 0 || h <= 0) throw new IllegalArgumentException("w and h must be > 0: " + w + "x" + h);
        // 防御性（公共工厂已保证总值 > 0，经 API 不可达）
        if (!(root.getValue() > 0)) {
            throw new IllegalArgumentException("total value must be > 0: " + root.getValue());
        }
        List<Rect> out = new ArrayList<Rect>();
        place(root, 0, 0, w, h, new int[0], out);
        return Collections.unmodifiableList(out);
    }

    /** 叶子 → 输出矩形；分组 → 以其定型矩形为容器递归 squarify。 */
    private static void place(TreemapNode node, double x, double y, double w, double h,
                              int[] path, List<Rect> out) {
        if (node.isLeaf()) {
            out.add(new Rect(x, y, w, h, node, path));
        } else {
            squarify(node, x, y, w, h, path, out);
        }
    }

    /**
     * 单个容器域内的 squarify：子节点按值降序（稳定，并列保持原始顺序），逐行试探——
     * 加入下一节点若最差纵横比不劣化则保留，否则定型当前行并在剩余区域换向继续；
     * 节点用尽后末行取满剩余长边。
     */
    private static void squarify(TreemapNode container, double x, double y, double w, double h,
                                 int[] path, List<Rect> out) {
        final List<TreemapNode> children = container.getChildren();
        int n = children.size();
        // order[k] = 排序后第 k 个成员的原始下标（供 path 记录，与 getChildren() 原始顺序一致）
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = Integer.valueOf(i);
        Arrays.sort(order, new Comparator<Integer>() {
            /** 按节点值降序比较（i2 与 i1 逆置）；Arrays.sort 稳定，并列保持原始顺序。 */
            public int compare(Integer i1, Integer i2) {
                return Double.compare(children.get(i2.intValue()).getValue(),
                        children.get(i1.intValue()).getValue());
            }
        });
        List<TreemapNode> sorted = new ArrayList<TreemapNode>(n);
        for (int k = 0; k < n; k++) sorted.add(children.get(order[k].intValue()));

        double unitArea = w * h / container.getValue();
        List<Integer> row = new ArrayList<Integer>(); // 行内成员（排序后序列位置）
        double cx = x, cy = y, cw = w, ch = h;
        int i = 0;
        while (i < n) {
            if (row.isEmpty()) {
                row.add(Integer.valueOf(i));
                i++;
                continue;
            }
            double worstWithout = worstOf(rowRects(cx, cy, cw, ch, row, sorted, unitArea, false));
            row.add(Integer.valueOf(i));
            double worstWith = worstOf(rowRects(cx, cy, cw, ch, row, sorted, unitArea, false));
            if (worstWith <= worstWithout) {
                i++;
                continue;
            }
            row.remove(row.size() - 1);
            double[] rest = finalizeRow(row, sorted, order, cx, cy, cw, ch, unitArea, path, out, false);
            cx = rest[0];
            cy = rest[1];
            cw = rest[2];
            ch = rest[3];
            row.clear();
            // 不推进 i：被拒节点下一轮试探加入新行
        }
        if (!row.isEmpty()) {
            finalizeRow(row, sorted, order, cx, cy, cw, ch, unitArea, path, out, true);
        }
    }

    /**
     * 行在容器内的实际矩形：行厚 = 行面积和 ÷ 短边长，行内节点沿短边堆叠，
     * 末项取余保证无缝铺满；lastRow 时行厚取满剩余长边（消除浮点漂移缝隙）。
     */
    private static double[][] rowRects(double x, double y, double w, double h,
                                       List<Integer> row, List<TreemapNode> sorted,
                                       double unitArea, boolean lastRow) {
        double rowArea = 0;
        for (int m = 0; m < row.size(); m++) {
            rowArea += sorted.get(row.get(m).intValue()).getValue() * unitArea;
        }
        boolean vertical = w >= h; // 宽 ≥ 高：行沿左侧竖排，节点沿短边（y）堆叠；否则顶部横排
        double side = vertical ? h : w;
        double thickness = lastRow ? (vertical ? w : h) : rowArea / side;
        double[][] rects = new double[row.size()][];
        double offset = 0;
        for (int m = 0; m < row.size(); m++) {
            double area = sorted.get(row.get(m).intValue()).getValue() * unitArea;
            if (vertical) {
                double rh = (m == row.size() - 1) ? (side - offset) : area / thickness;
                rects[m] = new double[]{x, y + offset, thickness, rh};
                offset += rh;
            } else {
                double rw = (m == row.size() - 1) ? (side - offset) : area / thickness;
                rects[m] = new double[]{x + offset, y, rw, thickness};
                offset += rw;
            }
        }
        return rects;
    }

    /** 定型一行：按行几何输出/递归各成员（path 追加原始下标），返回剩余容器 {x,y,w,h}。 */
    private static double[] finalizeRow(List<Integer> row, List<TreemapNode> sorted, Integer[] order,
                                        double x, double y, double w, double h, double unitArea,
                                        int[] path, List<Rect> out, boolean lastRow) {
        double[][] rects = rowRects(x, y, w, h, row, sorted, unitArea, lastRow);
        for (int m = 0; m < row.size(); m++) {
            TreemapNode node = sorted.get(row.get(m).intValue());
            double[] r = rects[m];
            int[] childPath = append(path, order[row.get(m).intValue()].intValue());
            place(node, r[0], r[1], r[2], r[3], childPath, out);
        }
        boolean vertical = w >= h;
        double thickness = rects.length > 0 ? (vertical ? rects[0][2] : rects[0][3]) : 0;
        if (vertical) return new double[]{x + thickness, y, w - thickness, h};
        return new double[]{x, y + thickness, w, h - thickness};
    }

    /** 行内最差纵横比 = 各矩形 max(宽/高, 高/宽) 的最大值；退化矩形（极端悬殊下溢）视为 +∞。 */
    private static double worstOf(double[][] rects) {
        double worst = 0;
        for (int i = 0; i < rects.length; i++) {
            double rw = rects[i][2];
            double rh = rects[i][3];
            if (!(rw > 0) || !(rh > 0)) return Double.POSITIVE_INFINITY;
            double ratio = Math.max(rw / rh, rh / rw);
            if (ratio > worst) worst = ratio;
        }
        return worst;
    }

    private static int[] append(int[] path, int index) {
        int[] next = new int[path.length + 1];
        System.arraycopy(path, 0, next, 0, path.length);
        next[path.length] = index;
        return next;
    }

    /** 叶子矩形：位置/尺寸 + 对应叶子节点 + 路径链。不可变。 */
    public static final class Rect {
        private final double x;
        private final double y;
        private final double w;
        private final double h;
        private final TreemapNode node;
        private final int[] path;

        Rect(double x, double y, double w, double h, TreemapNode node, int[] path) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.node = node;
            this.path = path.clone();
        }

        /** 矩形左上角 x（容器坐标系）。 */
        public double getX() { return x; }

        /** 矩形左上角 y（容器坐标系）。 */
        public double getY() { return y; }

        /** 矩形宽（> 0，极端悬殊下溢退化除外）。 */
        public double getW() { return w; }

        /** 矩形高。 */
        public double getH() { return h; }

        /** 对应的叶子节点。 */
        public TreemapNode getNode() { return node; }

        /** 每层子索引（顶层子树序号 → …）；防御性拷贝。 */
        public int[] getPath() { return path.clone(); }
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        final double TOL = 1e-6;

        // —— 常规树 [100,60,30,20,15,10,5] @ 400×300：面积守恒 + 纵横比 ≤ 2（spec §4.2 selfCheck 口径）——
        double cw = 400, ch = 300;
        double[] vals = {100, 60, 30, 20, 15, 10, 5};
        List<TreemapNode> kids = new ArrayList<TreemapNode>();
        double total = 0;
        for (int i = 0; i < vals.length; i++) {
            kids.add(TreemapNode.leaf("v" + i, vals[i]));
            total += vals[i];
        }
        TreemapNode root = TreemapNode.group("root", kids);
        List<Rect> rects = layout(root, cw, ch);
        assert rects.size() == vals.length : "矩形数 = 叶子数";
        double sumArea = 0;
        double worst = 0;
        for (Rect r : rects) {
            assert r.getX() >= -TOL && r.getY() >= -TOL
                    && r.getX() + r.getW() <= cw + TOL && r.getY() + r.getH() <= ch + TOL : "矩形应在容器内";
            assert r.getNode().isLeaf() : "输出矩形应对应叶子";
            assert r.getPath().length == 1 : "一级树 path 长度 1";
            double area = r.getW() * r.getH();
            sumArea += area;
            double unit = area / r.getNode().getValue();
            assert Math.abs(unit - cw * ch / total) <= TOL * cw * ch / total : "面积 ∝ 值";
            double ratio = Math.max(r.getW() / r.getH(), r.getH() / r.getW());
            if (ratio > worst) worst = ratio;
        }
        assert Math.abs(sumArea - cw * ch) <= TOL * cw * ch : "面积守恒：Σ叶面积 = w×h, got " + sumArea;
        assert worst <= 2 : "常规树纵横比 ≤ 2, got " + worst;
        // 反向验证（spec §7）：单矩形 +1% 面积的守恒破坏必须被侦测
        Rect first = rects.get(0);
        double mutated = sumArea - first.getW() * first.getH() + first.getW() * first.getH() * 1.01;
        assert Math.abs(mutated - cw * ch) > TOL * cw * ch : "反向验证：守恒断言应对破坏敏感";
        // 叶子顺序按定型序：首矩形为最大值叶子
        assert rects.get(0).getNode().getValue() == 100d : "定型序首个矩形 = 最大值叶子";
        // path[0] 为原始 children 下标：沿原始 children 导航应回到矩形节点
        for (Rect r : rects) {
            TreemapNode n = root;
            for (int idx : r.getPath()) n = n.getChildren().get(idx);
            assert n == r.getNode() : "path 沿原始 children 导航应回到矩形节点";
        }
        // Rect 不可变：getPath 防御性拷贝；结果列表不可修改
        int[] p = rects.get(0).getPath();
        p[0] = 99;
        assert rects.get(0).getPath()[0] != 99 : "getPath 返回防御性拷贝";
        boolean threw = false;
        try { rects.add(first); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "layout 返回列表不可修改";

        // —— 单叶满铺 [0,0,w,h]（根叶 path 为空链）——
        TreemapNode solo = TreemapNode.leaf("solo", 42);
        List<Rect> single = layout(solo, 320, 240);
        assert single.size() == 1 : "单叶输出 1 矩形";
        Rect r0 = single.get(0);
        assert r0.getX() == 0 && r0.getY() == 0 && r0.getW() == 320 && r0.getH() == 240 : "单叶满铺 [0,0,w,h]";
        assert r0.getNode() == solo && r0.getPath().length == 0 : "根叶 path 为空链";

        // —— 手算基准例 [6,5,3,2] @ 4×4（报告附逐步手算；含末项取余与换向）——
        TreemapNode hand = TreemapNode.group("hand",
                Arrays.asList(TreemapNode.leaf("h6", 6), TreemapNode.leaf("h5", 5),
                        TreemapNode.leaf("h3", 3), TreemapNode.leaf("h2", 2)));
        List<Rect> hr = layout(hand, 4, 4);
        assert hr.size() == 4 : "手算例 4 矩形";
        double[][] expect = {
                {0, 0, 2.75, 2.1818181818181818},
                {0, 2.1818181818181818, 2.75, 1.8181818181818181},
                {2.75, 0, 1.25, 2.4},
                {2.75, 2.4, 1.25, 1.6}};
        double[] expectVals = {6, 5, 3, 2};
        for (int i = 0; i < hr.size(); i++) {
            Rect r = hr.get(i);
            assert r.getNode().getValue() == expectVals[i] : "手算例定型序：" + i;
            double[] e = expect[i];
            assert Math.abs(r.getX() - e[0]) <= 1e-9 && Math.abs(r.getY() - e[1]) <= 1e-9
                    && Math.abs(r.getW() - e[2]) <= 1e-9 && Math.abs(r.getH() - e[3]) <= 1e-9
                    : "手算例矩形 " + i + ": got (" + r.getX() + "," + r.getY() + "," + r.getW() + "," + r.getH() + ")";
        }

        // —— 两级树递归：path 两级 + 面积守恒 + 分组内无缝铺满 ——
        TreemapNode a = TreemapNode.leaf("a", 30);
        TreemapNode b = TreemapNode.leaf("b", 10);
        TreemapNode c = TreemapNode.leaf("c", 40);
        TreemapNode d = TreemapNode.leaf("d", 20);
        TreemapNode g1 = TreemapNode.group("g1", Arrays.asList(a, b));
        TreemapNode g2 = TreemapNode.group("g2", Arrays.asList(c, d));
        TreemapNode two = TreemapNode.group("two", Arrays.asList(g1, g2));
        List<Rect> rects2 = layout(two, 200, 200);
        assert rects2.size() == 4 : "两级树输出 4 叶子";
        double sum2 = 0;
        double s1 = 0;
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (Rect r : rects2) {
            assert r.getPath().length == 2 : "两级树 path 长度 2";
            double area = r.getW() * r.getH();
            sum2 += area;
            if (r.getPath()[0] == 0) {
                s1 += area;
                x0 = Math.min(x0, r.getX());
                y0 = Math.min(y0, r.getY());
                x1 = Math.max(x1, r.getX() + r.getW());
                y1 = Math.max(y1, r.getY() + r.getH());
            }
            TreemapNode n = two;
            for (int idx : r.getPath()) n = n.getChildren().get(idx);
            assert n == r.getNode() : "两级 path 沿原始 children 导航回叶子";
        }
        assert Math.abs(sum2 - 200 * 200) <= TOL * 200 * 200 : "两级树面积守恒";
        double bb1 = (x1 - x0) * (y1 - y0);
        assert Math.abs(bb1 - s1) <= TOL * 200 * 200 : "g1 叶子无缝铺满分组矩形（包围盒=面积和）";
        assert Math.abs(s1 - 40000 * 0.4) <= TOL * 40000 : "g1 分组面积 ∝ 子树值（40%）";

        // —— 退化悬殊比 [10000,1]：不抛 + 面积守恒（不保证 ≤2，spec §7 注明）——
        TreemapNode skew = TreemapNode.group("skew",
                Arrays.asList(TreemapNode.leaf("big", 10000), TreemapNode.leaf("tiny", 1)));
        List<Rect> rs = layout(skew, 400, 300);
        assert rs.size() == 2 : "退化树 2 矩形";
        double sskew = 0;
        for (Rect r : rs) {
            sskew += r.getW() * r.getH();
            assert r.getW() >= 0 && r.getH() >= 0 : "退化树矩形尺寸非负";
        }
        assert Math.abs(sskew - 400 * 300) <= TOL * 400 * 300 : "退化悬殊比仍面积守恒";

        // —— IAE：零/负尺寸、非有限尺寸（must be finite）、null root ——
        TreemapNode any = TreemapNode.leaf("x", 1);
        double[][] badDims = {{0, 100}, {100, 0}, {-5, 100}, {100, -5}};
        for (double[] bad : badDims) {
            threw = false;
            try { layout(any, bad[0], bad[1]); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "layout 非正尺寸 (" + bad[0] + "," + bad[1] + ") 应抛 IAE";
        }
        double[] nans = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : nans) {
            threw = false;
            try { layout(any, bad, 100); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
            assert threw : "layout 非有限 w 应抛 must be finite: " + bad;
            threw = false;
            try { layout(any, 100, bad); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("must be finite"); }
            assert threw : "layout 非有限 h 应抛 must be finite: " + bad;
        }
        threw = false;
        try { layout(null, 100, 100); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "layout null root 应抛 IAE";
        // 注：总值 ≤ 0 的防御检查经公共工厂不可达（leaf 强制 > 0、group 为正和），无法经 API 断言。

        System.out.println("Squarify self-check OK");
    }

    /** 自检入口：面积守恒/纵横比/手算基准/两级递归 path/退化悬殊/IAE 全套等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
