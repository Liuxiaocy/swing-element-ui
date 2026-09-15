package org.swelement.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 表格列模型（P4-C）。
 *
 * <p>叶子列承载实际数据；父列通过 {@code children} 描述多级表头结构。
 * 支持冻结位置、排序、筛选等列元数据声明。</p>
 *
 * <h3>核心概念</h3>
 * <ul>
 *   <li><b>叶子列（Leaf）</b>：承载数据的最终列，children 为 null 或空</li>
 *   <li><b>父列（Group）</b>：多级表头的分组标题，通过 children 管理子列</li>
 *   <li><b>冻结列（Fixed）</b>：冻结位置元数据，支持 LEFT / RIGHT / NONE（2.0 渲染层
 *       未实现冻结视觉，见下文「2.0 边界」）</li>
 * </ul>
 *
 * <h3>2.0 边界：冻结列仅为元数据</h3>
 * <p>冻结位置（{@link Fixed}）在 2.0 <b>仅作为元数据保留</b>：门面构造时读取并存储，
 * 但 2.0 渲染层<b>未实现冻结视觉</b>——标记为 {@link Fixed#LEFT} / {@link Fixed#RIGHT}
 * 的列与普通列一样参与水平滚动，既不固定也不悬浮。{@link Fixed} 各常量及其它位置关于
 * 「水平滚动时固定/保持可见」的表述均属 1.x 语义，以本段口径为准。</p>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * // 单级列
 * AstTableColumn nameCol = new AstTableColumn("姓名", 120, Align.LEFT);
 * AstTableColumn ageCol  = new AstTableColumn("年龄", 80, Align.CENTER, true, Fixed.NONE, null);
 *
 * // 多级表头：「地址」下分「城市」和「街道」
 * AstTableColumn cityCol = new AstTableColumn("城市", 120);
 * AstTableColumn streetCol = new AstTableColumn("街道", 160);
 * AstTableColumn addrCol = new AstTableColumn("地址", Arrays.asList(cityCol, streetCol));
 *
 * // 冻结列（冻结位置元数据；2.0 渲染层未实现冻结视觉）
 * AstTableColumn opCol = new AstTableColumn("操作", 100, Align.CENTER, false, Fixed.RIGHT, false);
 * }</pre>
 *
 * <h3>向后兼容</h3>
 * <p>{@link AstTable.Column} 为本类的薄子类，保留旧的 2 参/3 参构造器。</p>
 *
 * @see AstTable
 * @see AstTableColumn.Fixed
 * @see AstTableModel
 */
public class AstTableColumn {

    /**
     * 列冻结位置。
     */
    public enum Fixed {
        /** 不冻结，跟随水平滚动 */
        NONE,
        /** 固定在表格左侧，水平滚动时保持可见 */
        LEFT,
        /** 固定在表格右侧，水平滚动时保持可见 */
        RIGHT
    }

    /** 列标题。 */
    public final String title;
    /** 列宽度（px），最小 24。 */
    public final int width;
    /** 单元格文本对齐方式。 */
    public final AstTable.Align align;
    /** 是否可排序。 */
    public final boolean sortable;
    /** 列冻结位置。 */
    public final Fixed fixed;
    /** 是否可筛选。 */
    public final boolean filterable;
    /**
     * 多级表头子列；叶子列为 null 或空。
     * 父列的宽度默认等于所有子列宽度之和。
     */
    public final List<AstTableColumn> children;

    /**
     * 创建单级叶子列，左对齐，不可排序/冻结/筛选。
     *
     * @param title 列标题
     * @param width 列宽度（≥ 24px）
     */
    public AstTableColumn(String title, int width) {
        this(title, width, AstTable.Align.LEFT, false, Fixed.NONE, false, null);
    }

    /**
     * 创建单级叶子列，不可排序/冻结/筛选。
     *
     * @param title 列标题
     * @param width 列宽度（≥ 24px）
     * @param align 对齐方式
     */
    public AstTableColumn(String title, int width, AstTable.Align align) {
        this(title, width, align, false, Fixed.NONE, false, null);
    }

    /**
     * 创建单级叶子列，支持筛选。
     *
     * @param title       列标题
     * @param width       列宽度（≥ 24px）
     * @param filterable  是否可筛选
     */
    public AstTableColumn(String title, int width, boolean filterable) {
        this(title, width, AstTable.Align.LEFT, false, Fixed.NONE, filterable, null);
    }

    /**
     * 创建单级叶子列，支持自定义对齐、排序和冻结。
     *
     * @param title       列标题
     * @param width       列宽度（≥ 24px）
     * @param align       对齐方式
     * @param sortable    是否可排序
     * @param fixed       冻结位置
     * @param children    多级表头子列；叶子列为 null 或空
     */
    public AstTableColumn(String title, int width, AstTable.Align align, boolean sortable, Fixed fixed, List<AstTableColumn> children) {
        this(title, width, align, sortable, fixed, false, children);
    }

    /**
     * 创建列的完整构造器。
     *
     * @param title       列标题，不能为 null
     * @param width       列宽度（≥ 24px）
     * @param align       对齐方式，不能为 null
     * @param sortable    是否可排序
     * @param fixed       冻结位置，不能为 null
     * @param filterable  是否可筛选
     * @param children    多级表头子列；叶子列为 null 或空
     * @throws IllegalArgumentException 如果 title 为 null、width &lt; 24、align 为 null 或 fixed 为 null
     */
    public AstTableColumn(String title, int width, AstTable.Align align, boolean sortable, Fixed fixed, boolean filterable, List<AstTableColumn> children) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (width < 24) throw new IllegalArgumentException("width must be >= 24");
        if (align == null) throw new IllegalArgumentException("align must not be null");
        if (fixed == null) throw new IllegalArgumentException("fixed must not be null");
        this.title = title;
        this.width = width;
        this.align = align;
        this.sortable = sortable;
        this.fixed = fixed;
        this.filterable = filterable;
        this.children = children;
    }

    /**
     * 多级表头构造器：父列横跨其子列宽度之和。
     * 自动计算宽度为所有子列宽度之和，对齐方式为 LEFT，不可排序。
     *
     * @param title    父列标题
     * @param children 子列列表，不能为 null
     */
    public AstTableColumn(String title, List<AstTableColumn> children) {
        this(title, sumWidth(children), AstTable.Align.LEFT, false, Fixed.NONE, children);
    }

    /**
     * 计算子列宽度之和。
     *
     * @param children 子列列表
     * @return 所有子列宽度之和
     */
    private static int sumWidth(List<AstTableColumn> children) {
        int w = 0;
        for (AstTableColumn c : children) w += c.width;
        return w;
    }

    /**
     * 判断当前列是否为叶子列。
     *
     * @return true 如果 children 为 null 或空
     */
    public boolean isLeaf() { return children == null || children.isEmpty(); }

    /**
     * 深度优先遍历，将该列及其子树中的所有叶子列拍平为一个列表。
     * 保持视觉从左到右的顺序。
     *
     * @return 叶子列列表
     */
    public List<AstTableColumn> getLeafColumns() {
        List<AstTableColumn> out = new ArrayList<AstTableColumn>();
        if (isLeaf()) out.add(this);
        else for (AstTableColumn ch : children) out.addAll(ch.getLeafColumns());
        return out;
    }

    /**
     * 获取该列及其子树的最大层级深度。
     * 叶子列深度为 1。
     *
     * @return 子树最大深度
     */
    public int getDepth() {
        if (isLeaf()) return 1;
        int d = 0;
        for (AstTableColumn ch : children) d = Math.max(d, ch.getDepth());
        return d + 1;
    }

    /**
     * 获取该列及其子树中的叶子列数量。
     *
     * @return 叶子列数量
     */
    public int getLeafCount() { return getLeafColumns().size(); }
}
