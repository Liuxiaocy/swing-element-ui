package org.swelement.composite;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分页数据加载契约（组合层）——{@code AstCrudPage} 双模式数据源的服务端/内存异步侧接口。
 *
 * <p><b>组合层语义</b>：本接口位于 {@code org.swelement.composite}（聚合组件层，
 * 与 ui/core/framework/chart 平级），依赖方向 composite → ui/core/framework 单向，
 * 依赖方向（全部五个包的产品代码，含全限定名内联引用）由 {@code tools/LayerBoundaryCheck.java} 门禁断言。
 * 契约类型不占场景后缀词表（Page/Dialog/Bar/Board/View 仅约束 {@code Ast*} 组件类名）。</p>
 *
 * <p><b>线程契约</b>：实现可在任意线程执行耗时部分（查询数据库/远程调用等）——
 * 推荐实现内自行做异步并返回已就绪结果，或同步返回；
 * {@code AstCrudPage} 经 {@code org.swelement.framework.AsyncTasks}（SwingWorker 封装）
 * 包装调用本接口：{@link #load} 在工作线程执行，返回的 {@link PageResult} 在 EDT 消费。
 * 因此实现<b>不得</b>在 {@code load} 内触碰 Swing 组件。运行时异常（含实现主动包装的
 * 受查异常）由 AstCrudPage 捕获并经 AstNotification error 呈现，不炸页面。</p>
 *
 * <p><b>参数契约</b>：{@code page} 从 1 起（1-based，当前页码）；{@code pageSize} 为页大小；
 * {@code filterParams} 为 {@code AstFilterBar.collectParams()} 收集的「字段标签 → 当前值」
 * 快照（TEXT/SELECT → String，DATE → LocalDate，NUMBER → Double 或原始串；可为空 Map，
 * 不为 null——实现不得对其做写入假设，调用方按不可变对待）。</p>
 *
 * <p><b>用法</b>：
 * <pre>
 *   page.setDataLoader((page, pageSize, params) -&gt; {
 *       List&lt;Object[]&gt; rows = dao.query(page, pageSize, params);   // 可阻塞
 *       return new DataLoader.PageResult(rows, dao.count(params));
 *   });
 * </pre></p>
 */
public interface DataLoader {

    /**
     * 加载一页数据。
     *
     * @param page         页码（从 1 起）
     * @param pageSize     页大小（&gt; 0）
     * @param filterParams 筛选参数（标签 → 当前值，可为空 Map；见类注释参数契约）
     * @return 分页结果（非 null；实现返回 null 由调用方按异常路径处理）
     */
    PageResult load(int page, int pageSize, Map<String, Object> filterParams);

    /**
     * 分页结果承载（不可变值对象）。
     *
     * <p><b>构造期修正契约</b>：</p>
     * <ul>
     *   <li>{@code rows == null} → 视为空列表（无数据页）；</li>
     *   <li>{@code totalCount < 0} → 视为 {@code rows.size()}（典型用途：内存全量切片
     *       时懒算总数，或「总数即本页行数」的直通实现）；</li>
     *   <li>其余值原样保留（服务端分页的总数可能与本页行数无关）。</li>
     * </ul>
     * {@code rows} 保持实现传入的列表引用（防御性拷贝由实现按需自理）；
     * 行数组元素由业务侧解释（与 {@code AstTable} 的 Object[] 行同构）。
     */
    public static final class PageResult {
        /** 本页数据行（经构造器修正后恒非 null；可为空列表）。 */
        public final List<Object[]> rows;
        /** 总行数（经构造器修正后恒 ≥ 0）。 */
        public final int totalCount;

        /**
         * 构造分页结果（修正规则见类注释）。
         *
         * @param rows       本页数据行（null → 空列表）
         * @param totalCount 总行数（&lt; 0 → 按 rows.size() 修正）
         */
        public PageResult(List<Object[]> rows, int totalCount) {
            this.rows = rows == null ? new ArrayList<Object[]>() : rows;
            this.totalCount = totalCount < 0 ? this.rows.size() : totalCount;
        }
    }

    // ==================== 自检（java -ea）====================

    /** 自检：PageResult 构造期修正契约（null rows→空列表 / totalCount&lt;0→rows.size() /
     *  正常值保留 / rows 引用原样）+ lambda 可赋值（单抽象方法形态）+ 参数透传。 */
    static void selfCheck() {
        // ⑴ null rows + 负 totalCount → 空列表 + 0
        PageResult empty = new PageResult(null, -1);
        assert empty.rows != null && empty.rows.isEmpty() : "null rows 应修正为空列表";
        assert empty.totalCount == 0 : "空页 totalCount 应为 0, got " + empty.totalCount;

        // ⑵ 负 totalCount → rows.size()
        List<Object[]> three = new ArrayList<Object[]>();
        three.add(new Object[]{"a"});
        three.add(new Object[]{"b"});
        three.add(new Object[]{"c"});
        PageResult corrected = new PageResult(three, -5);
        assert corrected.totalCount == 3 : "totalCount<0 应修正为 rows.size()=3, got " + corrected.totalCount;
        assert corrected.rows.size() == 3 : "rows 应原样保留 3 行";

        // ⑶ 正常 totalCount 原样保留（服务端总数与页行数无关）
        PageResult server = new PageResult(three, 42);
        assert server.totalCount == 42 : "非负 totalCount 应原样保留, got " + server.totalCount;

        // ⑷ rows 引用原样（不拷贝；子列表切片路径同样保持引用语义）
        assert server.rows == three : "rows 应保持实现传入的引用";
        PageResult sliced = new PageResult(three.subList(0, 1), 42);
        assert sliced.rows.size() == 1 : "子列表行数";

        // ⑸ 空页显式 0（非负不触发修正）
        PageResult zero = new PageResult(new ArrayList<Object[]>(), 0);
        assert zero.totalCount == 0 && zero.rows.isEmpty() : "显式空页";

        // ⑹ 接口为函数式形态：lambda 可赋值，load 参数/返回值透传正确
        DataLoader probe = new DataLoader() {
            public PageResult load(int page, int pageSize, Map<String, Object> filterParams) {
                assert page == 2 : "page 应透传, got " + page;
                assert pageSize == 20 : "pageSize 应透传, got " + pageSize;
                assert filterParams != null && "启用".equals(filterParams.get("状态"))
                        : "filterParams 应透传, got " + filterParams;
                return new PageResult(null, -1);
            }
        };
        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("状态", "启用");
        PageResult r = probe.load(2, 20, params);
        assert r != null && r.rows.isEmpty() : "lambda 实现返回值应透传";

        System.out.println("DataLoader self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }
}
