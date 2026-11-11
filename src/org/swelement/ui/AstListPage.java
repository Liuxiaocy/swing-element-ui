package org.swelement.ui;

/**
 * <b>已弃用</b>：列表页模板已于 2026-09-30 迁入组合层——新址
 * {@link org.swelement.composite.AstListPage}（场景后缀 Page 属组合层封闭词表，
 * 四槽容器本职不变；CRUD 场景请用 {@link org.swelement.composite.AstCrudPage}）。
 *
 * <p>本类为薄别名：{@code extends org.swelement.composite.AstListPage}，全部槽位语义
 * （setFilter/setToolbar/setTable/setPagination）与 static {@code bind(table, pager, allRows,
 * pageSize)} 原签名原语义继承可用——既有调用零改动编译通过（demo 实景已于 Wave5 迁至新址，兼容基线现为空）。
 * 下个大版本删除，请尽早换用新址。</p>
 *
 * @see org.swelement.composite.AstListPage
 * @see org.swelement.composite.AstCrudPage
 */
@Deprecated
public class AstListPage extends org.swelement.composite.AstListPage {

    /** 薄别名构造：全部行为在新址父类。 */
    public AstListPage() { super(); }
}
