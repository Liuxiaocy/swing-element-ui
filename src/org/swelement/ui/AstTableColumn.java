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
 *   <li><b>冻结列（Fixed）</b>：冻结位置，支持 LEFT / RIGHT / NONE（2.0 特性补齐 T3
 *       起驱动内核冻结渲染，见下文「冻结列」）</li>
 * </ul>
 *
 * <h3>冻结列（2.0 特性补齐 T3 起）</h3>
 * <p>冻结位置（{@link Fixed}）驱动内核渲染：{@link Fixed#LEFT} 列固定在视口左缘、
 * {@link Fixed#RIGHT} 列固定在右缘，水平滚动时保持可见（内核经「冻结覆盖层 + 命中
 * 重定向」实现，见 {@code AstTableCore} 类 javadoc）。最小语义：</p>
 * <ul>
 *   <li>冻结集合 = 按<b>叶子列序</b>带 LEFT / RIGHT 标记的<b>最大连续前缀 / 后缀</b>，
 *       与边缘被非冻结列隔开的冻结标记列按普通滚动列处理；</li>
 *   <li>冻结列实际宽度可拖动，拖动不改变冻结集合；</li>
 *   <li>无冻结标记列时冻结路径整体旁路，逐像素零变化。</li>
 * </ul>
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
 * // 冻结列（LEFT 固定在左缘 / RIGHT 固定在右缘，水平滚动时保持可见）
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

    /**
     * 列编辑器类型（P3 阶段三）。内核单元格编辑器按此分派：
     * TEXT=文本框（默认，现状）、NUMBER=数字格式化文本框（非法输入不提交）、
     * CHECKBOX=复选框（翻转即提交）、COMBO=下拉框（选项 = 列元数据
     * {@link #getComboOptions()}）、DATE=日期选择弹层（复用 AstDatePicker，弹出即选）。
     * 提交通路不变：均写内核编辑覆盖层并经 CellEditListener 通知门面。
     */
    public enum EditorType {
        /** 文本编辑器（默认）。 */
        TEXT,
        /** 数字编辑器：数字字面量（整型优先 Integer/Long，其余 Double），非法输入拒绝提交。 */
        NUMBER,
        /** 布尔编辑器：Boolean，翻转即提交。 */
        CHECKBOX,
        /** 下拉编辑器：选项 = {@link #getComboOptions()}（须在配置期给定）。 */
        COMBO,
        /** 日期编辑器：{@link java.time.LocalDate}，复用 AstDatePicker 弹层。 */
        DATE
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
     * 编辑器类型（默认 {@link EditorType#TEXT}）。
     *
     * <p><b>可变性约定（Ruling-3）</b>：本字段与 {@link #comboOptions} 属<b>配置期</b>
     * 设定（构造后经 {@link #editor(EditorType)} 链式设置），刻意不声明 final 以支持
     * 配置期二次调整；<b>编辑会话进行中不得修改</b>——内核编辑器在进入编辑时读取一次，
     * 编辑期变更不保证生效，也不提供动态重载。</p>
     */
    private EditorType editorType = EditorType.TEXT;
    /** COMBO 选项（仅 {@link EditorType#COMBO} 使用；防御性拷贝存储，配置期设定）。 */
    private String[] comboOptions;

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

    // --- 编辑器类型（P3 阶段三：配置期链式设定，见 editorType 字段 javadoc 的可变性约定）---

    /**
     * 设置编辑器类型（链式）。默认 {@link EditorType#TEXT}，既有构造器行为不变。
     *
     * @param type 编辑器类型，不能为 null；{@link EditorType#COMBO} 必须走
     *             {@link #editor(EditorType, String[])} 重载给定选项
     * @return 本列（链式）
     * @throws IllegalArgumentException 如果 type 为 null，或 COMBO 未带选项
     */
    public AstTableColumn editor(EditorType type) {
        if (type == null) throw new IllegalArgumentException("editorType must not be null");
        if (type == EditorType.COMBO) throw new IllegalArgumentException(
            "editorType COMBO requires comboOptions, use editor(EditorType, String[]): " + type);
        return editor(type, null);
    }

    /**
     * 设置编辑器类型与 COMBO 选项（链式）。
     *
     * @param type         编辑器类型，不能为 null
     * @param comboOptions COMBO 选项（防御性拷贝存储；仅 COMBO 使用且不能为 null/空，
     *                     其余类型忽略并置空）
     * @return 本列（链式）
     * @throws IllegalArgumentException 如果 type 为 null，或 COMBO 的选项为 null/空
     */
    public AstTableColumn editor(EditorType type, String[] comboOptions) {
        if (type == null) throw new IllegalArgumentException("editorType must not be null");
        if (type == EditorType.COMBO && (comboOptions == null || comboOptions.length == 0))
            throw new IllegalArgumentException(
                "comboOptions must not be null or empty for editorType: " + type);
        this.editorType = type;
        this.comboOptions = type == EditorType.COMBO ? comboOptions.clone() : null;
        return this;
    }

    /**
     * 获取编辑器类型。
     *
     * @return 编辑器类型（默认 {@link EditorType#TEXT}）
     */
    public EditorType getEditorType() { return editorType; }

    /**
     * 获取 COMBO 选项（防御性拷贝返回）。
     *
     * @return 选项数组；非 COMBO 列为 null
     */
    public String[] getComboOptions() { return comboOptions == null ? null : comboOptions.clone(); }
}
