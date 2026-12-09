package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AsyncTasks;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstAvatar;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstNotification;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstTag;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 记录列表（ProList 对应，批九）——schema 驱动的富记录行列表：每行 = 头像 / 标题+标签 /
 * 多行描述 / 右侧附加区与操作区，加选择（头部全选 + 行级勾选）、分页（内建 {@link AstPagination}）、
 * 加载占位（{@link AstSkeleton#of(AstSkeleton.Kind, int) LIST 型}——批八统一件协同）与空态
 * （{@link AstEmpty}）。
 *
 * <p><b>与 {@link AstListPage} 的分工</b>：ListPage 是四槽纯布局骨架（业务自备表格行）；
 * 本件是「数据 → 富行」的装配件——RecordSpec 声明行内容，组件负责渲染/分页/选择/加载态。
 * 与 {@link AstCrudPage} 的分工：CrudPage 是表格型 CRUD 工作台；本件是卡片行型只读列表
 * （行操作经 RecordSpec.actions 逃生舱，无内建增删改通道）。
 *
 * <p><b>数据双模式</b>（CrudPage 同款语义，后设生效互斥）：
 * <ul>
 *   <li>{@link #setData(List)}——内存全量 + 本地分页切片；</li>
 *   <li>{@link #setDataLoader(RecordLoader)}——异步分页：{@link AsyncTasks} 工作线程调
 *       {@code load(page, pageSize)}，回填与分页器 total 驱动在 EDT；在途请求经序号作废
 *       （翻页/刷新/模式切换后旧回填丢弃）；取数期间自动进入加载态（骨架占位）。</li>
 * </ul>
 *
 * <p>用法：
 * <pre>
 *   AstRecordList&lt;无泛型&gt; list = new AstRecordList();
 *   list.setData(java.util.Arrays.asList(
 *           new AstRecordList.RecordSpec("CNC-01 运行中").tag("正常", AstTag.Type.SUCCESS)
 *                   .description("主轴 8,400 rpm · 温度 82°C", "负责工位 T3"),
 *           new AstRecordList.RecordSpec("CNC-02 待机").tag("停机", AstTag.Type.WARNING)
 *                   .avatar('C')));
 *   // 或异步：list.setDataLoader((page, pageSize, filterParams) -&gt; dao.page(page, pageSize, filterParams));
 *   list.setSelectable(true);
 * </pre>
 *
 * <p><b>视觉</b>（间距全 token）：行内边距 = spaceSm 上下 / spaceMd 左右；行间 1px
 * borderBase 分隔线（末行无）；标题 fontBase 加粗 + textPrimary；描述 textSecondary；
 * 头像直径 = controlHeight(SMALL) 档。
 *
 * <p><b>边界现状</b>（批十一/十四 V2 清偿后）：跨页选择可选（默认页内）；hover 行高亮默认开；
 * 双过滤通道（setFilterParams 直通 loader / setRecordFilter 内存谓词）；getCheckedIndices 恒为
 * 页内行号口径。loader 错误经 {@link AstNotification} error 呈现（复用 crudpage.load-error-* 键）。
 *
 * <p><b>W17-T4 增补</b>：行交互公开回调 {@link #setOnRecordClick}/{@link #setOnCheckedChanged}
 * （内部行包装件 MouseAdapter / 行勾选框 ItemListener 既有形态转公开，单槽、异常留痕）
 * 与内存模式增量口 {@link #addRecord}/{@link #removeRecord}（setData 全量替换外；
 * loader 模式 ISE 守卫——AstMasterDetailView 增量口同款裁定）。</p>
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstRecordList extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstRecordList.class);

    // ==================== 公共类型 ====================

    /** 行 schema（链式）：一实例描述一行记录的展示内容。 */
    public static final class RecordSpec {
        /** 标题（必填非空）。 */
        private final String title;
        /** 标签文案（null = 无）。 */
        private String tag;
        /** 标签色档（默认 INFO）。 */
        private AstTag.Type tagType = AstTag.Type.INFO;
        /** 描述行（0..n）。 */
        private String[] description = new String[0];
        /** 头像字符（0 = 无头像）。 */
        private char avatarChar = 0;
        /** 头像底色（null = 组件默认主题色）。 */
        private Color avatarBg;
        /** 右侧附加区（元信息等；null = 无）。 */
        private JComponent extra;
        /** 行操作区（按钮等；空 = 无）。 */
        private JComponent[] actions = new JComponent[0];

        /**
         * 构造行 schema。
         *
         * @param title 标题，null 或空串抛 IllegalArgumentException
         */
        public RecordSpec(String title) {
            if (title == null || title.trim().isEmpty()) {
                throw new IllegalArgumentException("title must not be null or empty");
            }
            this.title = title;
        }

        /** @return 标题 */
        public String getTitle() { return title; }
        /** @return 标签文案，未设返回 null */
        public String getTag() { return tag; }
        /** @return 标签色档（默认 INFO） */
        public AstTag.Type getTagType() { return tagType; }
        /** @return 描述行（恒非 null） */
        public String[] getDescription() { return description; }
        /** @return 头像字符（0 = 无） */
        public char getAvatarChar() { return avatarChar; }
        /** @return 头像底色（null = 默认） */
        public Color getAvatarBg() { return avatarBg; }
        /** @return 右侧附加区（null = 无） */
        public JComponent getExtra() { return extra; }
        /** @return 行操作区（恒非 null） */
        public JComponent[] getActions() { return actions; }

        /** 设标签（INFO 色档，链式）。 */
        public RecordSpec tag(String text) { return tag(text, AstTag.Type.INFO); }

        /** 设标签与色档（链式）。 */
        public RecordSpec tag(String text, AstTag.Type type) {
            this.tag = text;
            this.tagType = type == null ? AstTag.Type.INFO : type;
            return this;
        }

        /** 设描述行（链式；lines 为空即无描述）。 */
        public RecordSpec description(String... lines) {
            this.description = lines == null ? new String[0] : lines;
            return this;
        }

        /** 设头像字符（默认主题底色，链式）。 */
        public RecordSpec avatar(char c) { return avatar(c, null); }

        /** 设头像字符与底色（链式）。 */
        public RecordSpec avatar(char c, Color bg) {
            this.avatarChar = c;
            this.avatarBg = bg;
            return this;
        }

        /** 设右侧附加区（链式）。 */
        public RecordSpec extra(JComponent c) {
            this.extra = c;
            return this;
        }

        /** 设行操作区（链式）。 */
        public RecordSpec actions(JComponent... cs) {
            this.actions = cs == null ? new JComponent[0] : cs;
            return this;
        }
    }

    /** 异步分页装载器（双模式之一；实现可在任意线程执行耗时部分）。
     *  批十一：签名扩 filterParams（setFilterParams 快照直通——外接 AstFilterBar 一行接线）。 */
    public interface RecordLoader {
        /**
         * 取一页记录。
         *
         * @param page 页码（1 起）
         * @param pageSize 页大小
         * @param filterParams 过滤参数快照（恒非 null，可为空 map）
         * @return RecordPage（null 按装载失败处理）
         */
        RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams);
    }

    /** 一页记录（修正契约同 {@link DataLoader.PageResult}：null records → 空列表；totalCount&lt;0 → records.size()）。 */
    public static final class RecordPage {
        /** 本页记录（恒非 null）。 */
        public final List<RecordSpec> records;
        /** 总记录数（恒 ≥ 0）。 */
        public final int totalCount;

        /**
         * 构造一页。
         *
         * @param records 本页记录（null 修正为空列表）
         * @param totalCount 总数（&lt;0 修正为 records.size()）
         */
        public RecordPage(List<RecordSpec> records, int totalCount) {
            this.records = records == null ? new ArrayList<RecordSpec>() : records;
            this.totalCount = totalCount < 0 ? this.records.size() : totalCount;
        }
    }

    /** 自定义行渲染逃生舱（null = 恢复默认五要素渲染）。 */
    public interface RowRenderer {
        /**
         * 渲染一行。
         *
         * @param record 行 schema
         * @param rowInPage 当前页内行号（0 起）
         * @return 行组件（返回 null 按空面板处理）
         */
        JComponent render(RecordSpec record, int rowInPage);
    }

    // ==================== 状态 ====================

    /** 内存模式全量数据（loader 模式为 null）。 */
    private List<RecordSpec> memory;
    /** loader 模式装载器（内存模式为 null）。 */
    private RecordLoader loader;
    /** 在途请求序号（翻页/刷新/模式切换递增作废旧回填）。 */
    private int loadSeq;
    /** 过滤参数快照（loader 模式直通；批十一）。 */
    private java.util.Map<String, Object> filterParams = new java.util.LinkedHashMap<String, Object>();
    /** 内存模式谓词过滤器（null = 不过滤；批十一）。 */
    private java.util.function.Predicate<RecordSpec> recordFilter;
    /** 跨页选择开关（默认 false = 页内语义；批十一）。 */
    private boolean crossPageSelection;
    /** 跨页勾选集（RecordSpec 实例身份；批十一）。 */
    private final java.util.Set<RecordSpec> checkedRecords = new java.util.LinkedHashSet<RecordSpec>();
    /** 当前页行（渲染快照）。 */
    private List<RecordSpec> currentRows = new ArrayList<RecordSpec>();
    /** 选择模式开关。 */
    private boolean selectable;
    /** 加载态。 */
    private boolean loading;
    /** 自定义行渲染器（null = 默认）。 */
    private RowRenderer rowRenderer;
    /** 行点击公开回调（W17-T4 单槽；null = 未配/清除）。 */
    private java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent> onRecordClick;
    /** 行勾选变化公开回调（W17-T4 单槽；null = 未配/清除）。 */
    private java.util.function.BiConsumer<RecordSpec, Boolean> onCheckedChanged;

    /** 三态内容卡：rows / loading / empty。 */
    private final JPanel cards = new JPanel(new CardLayout());
    /** 行列面板（含可选全选头）。 */
    private final JPanel rowsPanel = new JPanel();
    /** 加载占位（LIST 型骨架 ×3）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
    /** 空态。 */
    private final AstEmpty emptyView = new AstEmpty();
    /** 分页器（SOUTH 右对齐）。 */
    private final AstPagination pager = new AstPagination();
    /** 当前页行勾选框（渲染快照，与 currentRows 同长）。 */
    private final List<AstCheckbox> rowChecks = new ArrayList<AstCheckbox>();
    /** 全选头勾选框（selectable 时在 rowsPanel 顶部）。 */
    private AstCheckbox selectAllCheck;
    /** 全选头程序化同步卫兵（行勾选变化回填头状态期间，头监听不反向广播）。 */
    private boolean syncingSelectAll;

    // ==================== 构造与装配 ====================

    /** 构造记录列表：滚动行区（三态卡）+ 分页器（右对齐）。 */
    public AstRecordList() {
        loadingSkeleton.setAnimated(false);   // 仅加载态期间开动画（零空闲时钟，构造即 goLoop 的教训）
        // D6（2026-11-30）：骨架行数随数据行数（同步见 syncLoadingSkeletonRows）
        setLayout(new BorderLayout(0, Space.SM.resolve(theme())));
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        rowsPanel.setOpaque(false);
        cards.setOpaque(false);
        cards.add(wrapScroll(rowsPanel), CARD_ROWS);
        cards.add(wrapScroll(centerPanel(loadingSkeleton)), CARD_LOADING);
        cards.add(wrapScroll(centerPanel(emptyView)), CARD_EMPTY);
        add(cards, BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.setOpaque(false);
        south.add(pager);
        add(south, BorderLayout.SOUTH);
        pager.addPageChangeListener(new java.util.function.IntConsumer() {
            public void accept(int page) { renderCurrentPage(); }
        });
        showCard(CARD_EMPTY);
    }

    /** 三态卡键。 */
    private static final String CARD_ROWS = "rows";
    /** 三态卡键。 */
    private static final String CARD_LOADING = "loading";
    /** 三态卡键。 */
    private static final String CARD_EMPTY = "empty";

    /** 滚动包装（透明滚动区，主题边框色由 LAF/主题决定）。 */
    private static JScrollPane wrapScroll(JComponent c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        return sp;
    }

    /** 居中容器（空态/骨架水平居中）。 */
    private static JComponent centerPanel(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, Space.MD.resolve(
                ThemeManager.getCurrent())));
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    /** 切换三态卡。 */
    private void showCard(String key) {
        ((CardLayout) cards.getLayout()).show(cards, key);
    }

    // ==================== 数据双模式 ====================

    /**
     * 内存模式：全量记录 + 本地分页切片（页号回 1）。进入内存模式（loader 失效置 null）。
     *
     * @param allRecords 全量记录，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstRecordList setData(List<RecordSpec> allRecords) {
        if (allRecords == null) throw new IllegalArgumentException("allRecords must not be null");
        this.memory = new ArrayList<RecordSpec>(allRecords);
        this.loader = null;
        loadSeq++;                                  // 作废在途 loader 回填
        setLoadingInternal(false);                  // 在途回填被作废后无人复位加载态——此处兜底（审查 R1）
        checkedRecords.clear();                     // 跨数据集：旧勾选滞留=错值+引用泄漏（审查 R3）
        pager.setTotal(effectiveMemory().size());
        if (pager.getCurrentPage() != 1) {
            pager.setCurrentPage(1);                // 触发监听 → 渲染
        } else {
            renderCurrentPage();
        }
        return this;
    }

    /**
     * loader 模式：异步分页（页号回 1 后取第 1 页）。进入 loader 模式（内存数据失效置 null）。
     *
     * @param l 装载器，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstRecordList setDataLoader(RecordLoader l) {
        if (l == null) throw new IllegalArgumentException("loader must not be null");
        this.loader = l;
        this.memory = null;
        loadSeq++;
        checkedRecords.clear();                     // 跨数据源：旧勾选滞留=错值+引用泄漏（审查 R3）
        if (pager.getCurrentPage() != 1) {
            pager.setCurrentPage(1);
        } else {
            renderCurrentPage();
        }
        return this;
    }

    /** 当前模式渲染入口：内存=切片重绘 / loader=异步取当前页。 */
    private void renderCurrentPage() {
        if (loader != null) {
            fetchCurrent();
        } else if (memory != null) {
            List<RecordSpec> view = effectiveMemory();
            if (pager.getTotalCount() != view.size()) pager.setTotal(view.size());
            int from = (pager.getCurrentPage() - 1) * pager.getPageSize();
            int to = Math.min(view.size(), from + pager.getPageSize());
            currentRows = new ArrayList<RecordSpec>(
                    from >= view.size() ? view.subList(0, 0) : view.subList(from, to));
            renderRows();
        }
    }

    /** loader 模式取当前页（AsyncTasks 工作线程 + EDT 回填 + 在途作废）。 */
    private void fetchCurrent() {
        final RecordLoader l = loader;
        final int page = pager.getCurrentPage();
        final int size = pager.getPageSize();
        final java.util.Map<String, Object> params =
                new java.util.LinkedHashMap<String, Object>(filterParams);   // 快照
        final int seq = ++loadSeq;
        setLoadingInternal(true);
        AsyncTasks.run(
                new AsyncTasks.BackgroundTask<RecordPage>() {
                    public RecordPage run() { return l.load(page, size, params); }
                },
                new AsyncTasks.SuccessCallback<RecordPage>() {
                    public void onSuccess(RecordPage result) {
                        if (seq != loadSeq) return;            // 在途作废
                        setLoadingInternal(false);
                        if (result == null) {                  // 契约：null 按失败路径
                            notifyLoadError(new IllegalStateException("loader returned null RecordPage"));
                            return;
                        }
                        currentRows = new ArrayList<RecordSpec>(result.records);
                        pager.setTotal(result.totalCount);
                        if (pager.getCurrentPage() > pager.getTotalPages()
                                && pager.getTotalPages() >= 1) {
                            // 服务端总数收缩：回夹到末页（触发监听再取该页，非一致窗口修正——审查 R5）
                            pager.setCurrentPage(pager.getTotalPages());
                            return;
                        }
                        renderRows();
                    }
                },
                new AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) {
                        if (seq != loadSeq) return;
                        setLoadingInternal(false);
                        notifyLoadError(e);
                    }
                });
    }

    /** 装载失败呈现（窗口祖先为宿主确定性挂载——不依赖活动窗口解析；未入窗〔自检/无头〕
     *  无处挂载则落 stderr 不炸回调链；复用 crudpage.load-error-* 通用文案键）。 */
    private void notifyLoadError(Exception e) {
        String detail = e.getMessage() == null || e.getMessage().isEmpty() ? e.toString() : e.getMessage();
        String title = AstMessages.get("crudpage.load-error-title");
        String message = AstMessages.getFmt("crudpage.load-error", detail);
        java.awt.Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null) {
            AstNotification.show(w, AstNotification.NotificationType.ERROR, title, message);
        } else {
            LOG.warn(title + ": " + message);
        }
    }

    // ==================== 分页与状态 API ====================

    /** @return 内建分页器（翻页驱动重渲染；total 由数据模式维护） */
    public AstPagination getPagination() { return pager; }

    /**
     * 设页大小（≥1；改后页号回 1 并重渲染）。
     *
     * @param n 页大小，&lt; 1 抛 IllegalArgumentException
     */
    public void setPageSize(int n) {
        if (n < 1) throw new IllegalArgumentException("pageSize must be >= 1, got " + n);
        pager.setPageSize(n);
        if (pager.getCurrentPage() != 1) {
            pager.setCurrentPage(1);
        } else {
            renderCurrentPage();
        }
    }

    /** 刷新当前页：内存=重切片 / loader=重取（翻页序号作废旧在途）。 */
    public void refresh() {
        renderCurrentPage();
    }

    // ==================== 过滤通道（批十一 V2） ====================

    /**
     * 过滤参数快照（loader 模式直通 RecordLoader.load 第三参；页号回 1 后重取）。
     * 外接 AstFilterBar 一行接线：{@code bar.setOnQuery(() -> list.setFilterParams(bar.collectParams()))}。
     *
     * @param params 参数 map；null = 清空过滤（等价空 map）
     */
    public void setFilterParams(java.util.Map<String, Object> params) {
        this.filterParams = params == null
                ? new java.util.LinkedHashMap<String, Object>()
                : new java.util.LinkedHashMap<String, Object>(params);
        loadSeq++;
        if (pager.getCurrentPage() != 1) {
            pager.setCurrentPage(1);                // 触发监听 → 重取
        } else {
            renderCurrentPage();
        }
    }

    /**
     * 内存模式谓词过滤器（null = 清空；total 随过滤视图重算、页号回 1）。
     * RecordSpec 字段异构，不照搬 CrudPage 的参数包含匹配——常见谓词：
     * {@code r -> r.getTitle().contains(q)}。
     *
     * @param p 谓词，null 清空
     */
    public void setRecordFilter(java.util.function.Predicate<RecordSpec> p) {
        this.recordFilter = p;
        if (pager.getCurrentPage() != 1) {
            pager.setCurrentPage(1);
        } else {
            renderCurrentPage();
        }
    }

    /** 内存全量的过滤视图（无谓词即全量）。 */
    private List<RecordSpec> effectiveMemory() {
        if (memory == null || recordFilter == null) return memory == null
                ? new ArrayList<RecordSpec>() : memory;
        List<RecordSpec> out = new ArrayList<RecordSpec>();
        for (RecordSpec r : memory) {
            if (recordFilter.test(r)) out.add(r);
        }
        return out;
    }

    // ==================== 行交互回调与内存增量口（W17-T4） ====================

    /**
     * 设行点击公开回调（W17-T4，内部行包装件 MouseAdapter 既有形态转公开）：整行可点
     * （含自定义渲染器行——回调挂行外包装层，与 hover 高亮同层）。负载为
     * <b>(在档 {@link RecordSpec} 规范引用, Swing 派发 {@link java.awt.event.MouseEvent}
     * 原对象)</b>：record 非拷贝（业务以引用同一性对位在档记录）；事件对象为 Swing 派发
     * 对象，消费方<b>不得复用或改写</b>。回调异常经 AstLog 留痕不外抛（渲染状态
     * 不受扰，AstIqcCard 广播留痕先例）。传 {@code null} 清除回调。
     * <p><b>按键口径（W18-T6 裁定落地，写死现状）</b>：行包装层 {@code mouseClicked}
     * 直派本回调——<b>任意鼠标按键（含右键/中键）均算行点击</b>，修饰符不过滤（回调
     * 不做 button/modifier 检查）；负载即 Swing 派发原事件，需过滤的消费方（如仅左键）
     * 可自行检查 {@link java.awt.event.MouseEvent#getButton()} 与修饰符位。未来内置
     * 按键/修饰符过滤属行为变化，不在现状申报内。</p>
     *
     * @param cb 点击回调（null = 清除）
     */
    public void setOnRecordClick(java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent> cb) {
        this.onRecordClick = cb;
    }

    /**
     * 设行勾选变化公开回调（W17-T4，内部行勾选框 ItemListener 既有形态转公开）：负载为
     * <b>(在档 {@link RecordSpec} 规范引用, 勾选态)</b>。触发通道 = 行勾选框 ItemEvent
     * （AstCheckbox 仅状态<b>实际变化</b>触发——同态重复设置不回调），因此用户点击、
     * 程序 {@link #setRecordChecked}/{@link #setAllChecked}、全选头联动（逐行级联）与
     * 翻页跨页勾选恢复回填均逐行触发。回调异常经 AstLog 留痕不外抛。传 {@code null}
     * 清除回调。
     *
     * @param cb 勾选回调（null = 清除）
     */
    public void setOnCheckedChanged(java.util.function.BiConsumer<RecordSpec, Boolean> cb) {
        this.onCheckedChanged = cb;
    }

    /**
     * 内存模式增量口：末尾追加一条记录（W17-T4，{@link #setData} 全量替换外）。total 随
     * 过滤视图重算、当前页重渲染（追加落在重渲染后的页切片位，页号保持）；经
     * {@link #setRecordFilter} 过滤时，不匹配谓词的追加记录不入过滤视图（total 不变，
     * 清除谓词后可见）。<b>仅内存模式可用</b>：loader 模式数据为页内切片，直改将被翻页
     * 回填覆写——抛 IllegalStateException（AstMasterDetailView 增量口同款裁定；loader 侧
     * 请在数据源修改后翻页/重载）。从未 setData 的未初始化件同样 ISE（内存全量不在档）。
     *
     * @param r 记录（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException r 为 null
     * @throws IllegalStateException loader 模式或未初始化（内存全量不在档）
     */
    public AstRecordList addRecord(RecordSpec r) {
        requireMemoryMode("addRecord");
        if (r == null) throw new IllegalArgumentException("record must not be null");
        memory.add(r);
        resyncMemoryView();
        return this;
    }

    /**
     * 内存模式增量口：移除一条记录（W17-T4，{@link #setData} 全量替换外）。按
     * <b>引用同一性</b>定位首个命中（RecordSpec 无 equals 重载，List.indexOf 即恒等
     * 语义）；跨页勾选集同步清出该记录（滞留=错值+引用泄漏，setData 清勾选同口径）。
     * <b>未命中静默 no-op</b>（composite 增量口惯例，写死语义）；页收缩致当前页越界时
     * 回夹末页（fetchCurrent 服务端总数收缩同款口径）。<b>仅内存模式可用</b>（裁定与
     * 未初始化 ISE 口径见 {@link #addRecord}）。
     *
     * @param r 记录（非 null；未命中 no-op）
     * @return this（链式）
     * @throws IllegalArgumentException r 为 null
     * @throws IllegalStateException loader 模式或未初始化（内存全量不在档）
     */
    public AstRecordList removeRecord(RecordSpec r) {
        requireMemoryMode("removeRecord");
        if (r == null) throw new IllegalArgumentException("record must not be null");
        int i = memory.indexOf(r);
        if (i < 0) return this;             // 未命中静默 no-op（composite 增量口惯例）
        memory.remove(i);
        checkedRecords.remove(r);           // 跨页集合滞留=错值+引用泄漏（审查 R3 口径）
        resyncMemoryView();
        return this;
    }

    /** 增量口内存模式守卫（AstMasterDetailView.requireMemoryMode 同款裁定：loader 页内
     *  切片不可直改；未初始化（从未 setData）内存全量同样不在档）。 */
    private void requireMemoryMode(String op) {
        if (loader != null || memory == null) {
            throw new IllegalStateException(op
                    + " 仅内存模式可用（先 setData；loader 模式请在数据源侧修改后重载）");
        }
    }

    /** 增量口后内存视图再同步：total 按过滤视图重算 + 页收缩回夹末页（触发监听渲染）/
     *  当前页重渲染。 */
    private void resyncMemoryView() {
        pager.setTotal(effectiveMemory().size());
        if (pager.getCurrentPage() > pager.getTotalPages() && pager.getTotalPages() >= 1) {
            pager.setCurrentPage(pager.getTotalPages());   // 回夹末页（触发监听 → 渲染）
        } else {
            renderCurrentPage();
        }
    }

    /** 行点击回调通知（W17-T4）：负载为 (在档规范引用, Swing 派发原事件对象)；回调异常
     *  AstLog 留痕不外抛（渲染状态不受扰，AstIqcCard 广播留痕先例）。 */
    private void notifyRecordClick(RecordSpec r, java.awt.event.MouseEvent e) {
        java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent> cb = onRecordClick;
        if (cb == null) return;
        try {
            cb.accept(r, e);
        } catch (RuntimeException ex) {
            LOG.warn("onRecordClick listener threw: " + ex);
        }
    }

    /** 行勾选回调通知（W17-T4）：负载为 (在档规范引用, 勾选态)；回调异常 AstLog
     *  留痕不外抛（同 {@link #notifyRecordClick} 口径）。 */
    private void notifyCheckedChanged(RecordSpec r, boolean checked) {
        java.util.function.BiConsumer<RecordSpec, Boolean> cb = onCheckedChanged;
        if (cb == null) return;
        try {
            cb.accept(r, checked);
        } catch (RuntimeException ex) {
            LOG.warn("onCheckedChanged listener threw: " + ex);
        }
    }

    // ==================== 跨页选择（批十一 V2） ====================

    /**
     * 跨页选择开关（默认 false = 批九页内语义）。开启后勾选经 RecordSpec 实例身份跨页
     * 持久（翻页恢复当前页勾选态；getCheckedRecords 返回全页并集）；头部全选仍=当前页
     * （AntD 表格口径）；关闭时清空集合并回落页内语义。
     *
     * @param b true 开启
     */
    public void setCrossPageSelection(boolean b) {
        if (this.crossPageSelection == b) return;
        this.crossPageSelection = b;
        if (!b) checkedRecords.clear();
        renderRows();
    }

    /** @return 是否跨页选择模式 */
    public boolean isCrossPageSelection() { return crossPageSelection; }

    /**
     * 指定记录勾选态查询（跨页模式；页内模式等价当前页内查询，不在当前页返回 false）。
     *
     * @param r 记录
     * @return true 已勾选
     */
    public boolean isRecordChecked(RecordSpec r) {
        if (r == null) return false;
        if (crossPageSelection) return checkedRecords.contains(r);
        int i = currentRows.indexOf(r);
        return i >= 0 && i < rowChecks.size() && rowChecks.get(i).isSelected();
    }

    /**
     * 勾选/取消指定记录（跨页模式直接落集合并同步当前页勾选框；页内模式仅当前页记录有效）。
     *
     * @param r 记录
     * @param b true 勾选
     */
    public void setRecordChecked(RecordSpec r, boolean b) {
        if (r == null) return;
        if (crossPageSelection) {
            if (b) checkedRecords.add(r); else checkedRecords.remove(r);
        }
        int i = currentRows.indexOf(r);
        if (i >= 0 && i < rowChecks.size()) rowChecks.get(i).setSelected(b);
        syncSelectAll();
    }

    /**
     * 手动加载态开关（loader 取数期间自动 true；手动 true 展示骨架占位卡）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        setLoadingInternal(b);
    }

    /** 加载态内部落地（不改语义，幂等）。 */
    private void setLoadingInternal(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        if (b) {
            showCard(CARD_LOADING);
        } else {
            showCard(currentRows.isEmpty() ? CARD_EMPTY : CARD_ROWS);
        }
        revalidate();
        repaint();
    }

    /** @return 当前是否处于加载态 */
    public boolean isLoading() { return loading; }

    /** @return 当前页行数 */
    public int getRowCount() { return currentRows.size(); }

    /**
     * 取当前页行 schema。
     *
     * @param rowInPage 页内行号（0 起）
     * @return 行 schema，越界抛 IndexOutOfBoundsException
     */
    public RecordSpec getRecord(int rowInPage) {
        return currentRows.get(rowInPage);
    }

    // ==================== 选择 ====================

    /**
     * 选择模式开关（开启后头部出现全选行、行首出现勾选框；重渲染）。
     *
     * @param b true 开启
     */
    public void setSelectable(boolean b) {
        if (this.selectable == b) return;
        this.selectable = b;
        renderRows();
    }

    /** @return 是否选择模式 */
    public boolean isSelectable() { return selectable; }

    /**
     * 勾选状态（当前页行索引升序；V1：翻页后重置——跨页选择 V2 申报）。
     *
     * @return 勾选的页内行号数组
     */
    public int[] getCheckedIndices() {
        List<Integer> idx = new ArrayList<Integer>();
        for (int i = 0; i < rowChecks.size(); i++) {
            if (rowChecks.get(i).isSelected()) idx.add(i);
        }
        int[] arr = new int[idx.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = idx.get(i);
        return arr;
    }

    /**
     * 勾选记录列表：跨页模式 = 全页勾选并集（内存序）；页内模式 = 当前页勾选
     * （与 getCheckedIndices 同序）。
     *
     * @return 勾选的 RecordSpec 列表
     */
    public List<RecordSpec> getCheckedRecords() {
        if (crossPageSelection) {
            List<RecordSpec> out = new ArrayList<RecordSpec>();
            if (memory != null) {
                for (RecordSpec r : effectiveMemory()) {          // 内存序（稳定）
                    if (checkedRecords.contains(r)) out.add(r);
                }
            }
            for (RecordSpec r : checkedRecords) {                 // 集合余量（loader 页或乱序）
                if (!out.contains(r)) out.add(r);
            }
            return out;
        }
        List<RecordSpec> out = new ArrayList<RecordSpec>();
        for (int i = 0; i < rowChecks.size(); i++) {
            if (rowChecks.get(i).isSelected() && i < currentRows.size()) out.add(currentRows.get(i));
        }
        return out;
    }

    /** 全选/全不选当前页（同步头部全选框；跨页模式落集合——仍=当前页口径，AntD 表格语义）。 */
    public void setAllChecked(boolean b) {
        for (int i = 0; i < rowChecks.size(); i++) {
            rowChecks.get(i).setSelected(b);
            if (crossPageSelection && i < currentRows.size()) {
                if (b) checkedRecords.add(currentRows.get(i));
                else checkedRecords.remove(currentRows.get(i));
            }
        }
        if (selectAllCheck != null && selectAllCheck.isSelected() != b) selectAllCheck.setSelected(b);
        repaint();
    }

    /** 头部全选框状态同步（行勾选变化后调用；经卫兵防反馈环广播）。 */
    private void syncSelectAll() {
        if (selectAllCheck == null || rowChecks.isEmpty()) return;
        boolean all = true;
        for (AstCheckbox c : rowChecks) if (!c.isSelected()) { all = false; break; }
        if (selectAllCheck.isSelected() != all) {
            syncingSelectAll = true;
            try {
                selectAllCheck.setSelected(all);
            } finally {
                syncingSelectAll = false;
            }
        }
    }

    // ==================== hover 行高亮（批十四 V2） ====================

    /**
     * hover 行高亮开关（默认 true——ProList 对齐；行 hover 时底色 fillBase）。
     *
     * @param b true 开启
     */
    public void setHighlightOnHover(boolean b) {
        if (this.highlightOnHover == b) return;
        this.highlightOnHover = b;
        repaint();
    }

    /** @return hover 行高亮是否开启 */
    public boolean isHighlightOnHover() { return highlightOnHover; }

    /** 自检探针：直接置 hover 行（绕过鼠标事件；生产路径 = wrapRow 鼠标监听）。 */
    void hoverProbe(int row) {
        hoverRow = row;
        repaint();
    }

    // ==================== 渲染 ====================

    /**
     * 自定义行渲染逃生舱（null = 恢复默认五要素渲染；重渲染当前页）。
     *
     * @param r 渲染器
     */
    public void setRowRenderer(RowRenderer r) {
        this.rowRenderer = r;
        renderRows();
    }

    /** 当前行渲染器（null = 默认）。 */
    RowRenderer getRowRenderer() { return rowRenderer; }

    /** 重绘行区（三态卡切换 + 全选头 + 行装配；勾选状态重置——V1 申报）。 */
    private void renderRows() {
        rowsPanel.removeAll();
        rowChecks.clear();
        selectAllCheck = null;
        hoverRow = -1;
        restoreCrossPageChecks();   // 跨页模式：先建集快照，行构建时恢复勾选态（批十一）
        Theme t = theme();
        if (selectable && !currentRows.isEmpty()) {
            rowsPanel.add(buildSelectAllHeader(t));
        }
        for (int i = 0; i < currentRows.size(); i++) {
            boolean last = i == currentRows.size() - 1;
            rowsPanel.add(buildRow(currentRows.get(i), i, last));
        }
        syncSelectAll();   // 行构建期 setSelected 触发的头同步只见部分 rowChecks——终态统一再同步（审查 R4）
        showCard(loading ? CARD_LOADING : (currentRows.isEmpty() ? CARD_EMPTY : CARD_ROWS));
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    /** hover 行高亮开关（默认 true——ProList 对齐；批十四 V2）。 */
    private boolean highlightOnHover = true;
    /** 当前 hover 行（页内行号；-1 = 无）。 */
    private int hoverRow = -1;

    /** 跨页勾选恢复快照（restoreCrossPageChecks 建，buildDefaultRow 行勾选框初值用）。 */
    private java.util.Set<RecordSpec> pendingRestore;

    /** 跨页模式恢复当前页勾选态（翻页后行重建时勾选框按集合勾选；非跨页无操作）。 */
    private void restoreCrossPageChecks() {
        pendingRestore = crossPageSelection
                ? new java.util.LinkedHashSet<RecordSpec>(checkedRecords) : null;
    }

    /** 全选头（selectable 时置顶）：全选框 + i18n 文案。 */
    private JComponent buildSelectAllHeader(Theme t) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, Space.SM.resolve(t), 0));
        p.setOpaque(false);
        selectAllCheck = new AstCheckbox(AstMessages.get("record-list.select-all"));
        selectAllCheck.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent e) {
                if (syncingSelectAll) return;   // 程序化回填不广播（防全选反馈环：行取消→头清→广播全清）
                boolean b = selectAllCheck.isSelected();
                for (AstCheckbox c : rowChecks) c.setSelected(b);
                rowsPanel.repaint();
            }
        });
        p.add(selectAllCheck);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, t.getBorderBase()),
                BorderFactory.createEmptyBorder(Space.XS.resolve(t), Space.MD.resolve(t),
                        Space.XS.resolve(t), Space.MD.resolve(t))));
        return p;
    }

    /** 行外包装：hover 底色（fillBase）+ 鼠标进出置 hoverRow（页内行号）+ 行点击公开回调
     *  （W17-T4——回调挂包装层，自定义渲染器行同样覆盖）。 */
    private JComponent wrapRow(final JComponent inner, final RecordSpec r, final int idx) {
        JPanel wrap = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(java.awt.Graphics g) {
                if (highlightOnHover && hoverRow == idx) {
                    g.setColor(theme().getFillBase());
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
                super.paintComponent(g);
            }
        };
        wrap.setOpaque(false);
        wrap.add(inner, BorderLayout.CENTER);
        // hover 进出两个入口共用：包装层自身是叶子（行内空白处）走 mouseEntered/Exited；
        // 行内勾选框 / 头像 / 操作钮 / extra 各自是叶子——JDK 只把 enter/exit 发给光标下最深的
        // 叶子、不发给祖先，光标移到它们上时包装层只收 EXITED、收不到后续 ENTERED，行高亮在
        // 行内控件上消失（2026-11-28 排查发现，HoverRelay 说明）——走叶子悬停接力。
        final Runnable clearIfMine = new Runnable() {
            @Override public void run() {
                if (hoverRow == idx) {
                    hoverRow = -1;
                    rowsPanel.repaint();
                }
            }
        };
        wrap.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                hoverRow = idx;
                rowsPanel.repaint();
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { clearIfMine.run(); }
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                notifyRecordClick(r, e);   // W17-T4：负载=Swing 派发原事件对象
            }
        });
        org.swelement.framework.HoverRelay.track(wrap, new org.swelement.framework.HoverRelay.Host() {
            @Override public void descendantEntered() {
                hoverRow = idx;
                rowsPanel.repaint();
            }
            @Override public void descendantExited() { clearIfMine.run(); }
        });
        return wrap;
    }

    private JComponent buildRow(RecordSpec r, int idx, boolean last) {
        JComponent custom = rowRenderer == null ? null : rowRenderer.render(r, idx);
        JComponent row;
        if (custom != null) {
            row = custom;
        } else {
            row = buildDefaultRow(r);
        }
        Theme t = theme();
        int sm = Space.SM.resolve(t), md = Space.MD.resolve(t);
        row.setBorder(BorderFactory.createCompoundBorder(
                last ? BorderFactory.createEmptyBorder(0, 0, 0, 0)
                     : BorderFactory.createMatteBorder(0, 0, 1, 0, t.getBorderBase()),
                BorderFactory.createEmptyBorder(sm, md, sm, md)));
        return wrapRow(row, r, idx);
    }

    /** 默认行：[checkbox?] [avatar?] [标题+标签 / 描述×n] ←拉伸→ [extra] [actions]。 */
    private JComponent buildDefaultRow(RecordSpec r) {
        Theme t = theme();
        int sm = Space.SM.resolve(t), md = Space.MD.resolve(t);
        JPanel row = new JPanel(new BorderLayout(sm, 0));
        row.setOpaque(false);
        // 行首勾选框（选择模式）
        if (selectable) {
            final AstCheckbox check = new AstCheckbox("");   // 行勾选框：无标签纯方框
            check.addItemListener(new java.awt.event.ItemListener() {
                public void itemStateChanged(java.awt.event.ItemEvent e) {
                    if (crossPageSelection && r != null) {
                        if (check.isSelected()) checkedRecords.add(r);
                        else checkedRecords.remove(r);
                    }
                    syncSelectAll();
                    notifyCheckedChanged(r, check.isSelected());   // W17-T4：勾选变化公开回调
                }
            });
            if (pendingRestore != null && r != null && pendingRestore.contains(r)) {
                check.setSelected(true);
            }
            rowChecks.add(check);
            JPanel cw = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            cw.setOpaque(false);
            cw.add(check);
            row.add(cw, BorderLayout.WEST);
        }
        // 中部：头像 + 文本列
        JPanel lead = new JPanel(new BorderLayout(sm, 0));
        lead.setOpaque(false);
        if (r.getAvatarChar() != 0) {
            int d = t.getControlHeight(org.swelement.core.theme.SizeTier.SMALL);
            lead.add(r.getAvatarBg() != null
                    ? new AstAvatar(r.getAvatarBg(), String.valueOf(r.getAvatarChar()), d,
                            AstAvatar.AvatarShape.CIRCLE)
                    : new AstAvatar(r.getAvatarChar(), d, AstAvatar.AvatarShape.CIRCLE),
                    BorderLayout.WEST);
        }
        JPanel textCol = new JPanel();
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        textCol.setOpaque(false);
        // 2026-11-30 间距审计：BoxLayout 下 JLabel 默认 alignmentX=0.5 被水平居中、无界
        // maximumSize 被均分（标题→描述纵向涂抹 ~70px）——统一左对齐 + 自然高
        textCol.setAlignmentX(Component.LEFT_ALIGNMENT);
        // 标题行：标题（加粗）+ 标签
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, sm, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = new JLabel(r.getTitle());
        title.setFont(t.getFontBase().deriveFont(Font.BOLD));
        title.setForeground(t.getTextPrimary());
        titleRow.add(title);
        if (r.getTag() != null && !r.getTag().isEmpty()) {
            titleRow.add(new AstTag(r.getTag(), r.getTagType(), false));
        }
        textCol.add(titleRow);
        // 描述行
        for (String line : r.getDescription()) {
            if (line == null || line.isEmpty()) continue;
            JLabel d = new JLabel(line);
            d.setFont(t.getFontBase());
            // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
            d.setForeground(t.getTextRegular());
            d.setAlignmentX(Component.LEFT_ALIGNMENT);
            textCol.add(d);
        }
        lead.add(textCol, BorderLayout.CENTER);
        row.add(lead, BorderLayout.CENTER);
        // 尾部：extra + actions
        boolean hasExtra = r.getExtra() != null;
        boolean hasActions = r.getActions().length > 0;
        if (hasExtra || hasActions) {
            JPanel tail = new JPanel(new FlowLayout(FlowLayout.RIGHT, sm, 0));
            tail.setOpaque(false);
            if (hasExtra) tail.add(r.getExtra());
            for (JComponent a : r.getActions()) tail.add(a);
            row.add(tail, BorderLayout.EAST);
        }
        return row;
    }

    // ==================== 自检 ====================

    /** 自检辅助：主线程休眠（等 AsyncTasks 回填 EDT）。 */
    private static void ms(long t) {
        try { Thread.sleep(t); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** 自检辅助：EDT 屏障。 */
    private static void edt(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 自检辅助：向下找指定类的子孙。 */
    private static <T extends Component> T findDescendant(Component c, Class<T> type) {
        if (type.isInstance(c)) return type.cast(c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                T found = findDescendant(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 自检辅助：统计子孙中指定类实例数。 */
    private static int countDescendants(Component c, Class<? extends Component> type) {
        int n = 0;
        if (type.isInstance(c)) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countDescendants(child, type);
            }
        }
        return n;
    }

    /**
     * 自检（批九 RED 先行——renderRows 留桩跑红后实现转绿）：装配/IAE/内存分页/翻页切片/
     * 选择与全选/翻页勾选重置/加载态三态卡/loader 异步回填与在途作废/自定义渲染器/头像
     * token 直径/双主题烟雾。
     */
    protected void selfCheck() {
        // 主线程直跑（CrudPage 同款口径）：loader 异步回填在 EDT，主线程 ms() 等待不堵 EDT
        runSelfCheck();
        System.out.println("AstRecordList self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        Theme t = ThemeManager.getCurrent();
        boolean threw;

        // ---- ① RecordSpec：链式 + getter + IAE ----
        threw = false;
        try { new RecordSpec(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "RecordSpec(null) 应 IAE";
        threw = false;
        try { new RecordSpec("  "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "RecordSpec(空白) 应 IAE";
        RecordSpec spec = new RecordSpec("设备 A")
                .tag("运行", AstTag.Type.SUCCESS)
                .description("主轴 8,400 rpm", "温度 82°C")
                .avatar('A')
                .extra(new JLabel("META"));
        assert "设备 A".equals(spec.getTitle()) : "title getter";
        assert "运行".equals(spec.getTag()) && spec.getTagType() == AstTag.Type.SUCCESS : "tag 链式";
        assert spec.getDescription().length == 2 : "description 两行";
        assert spec.getAvatarChar() == 'A' : "avatar 链式";
        assert spec.getExtra() != null && spec.getActions() != null : "extra/actions 恒非 null";
        assert new RecordSpec("x").tag(null).getTag() == null
                && new RecordSpec("x").tag(null).getTagType() == AstTag.Type.INFO
                : "tag(null) 文案 null 色档回落 INFO";

        // ---- ② 构造装配 + IAE ----
        assert getPagination() != null : "分页器应内建";
        assert getPagination().getPageSize() == 10 : "默认页大小 10";
        assert !isSelectable() && !isLoading() && getRowCount() == 0 : "默认态";
        threw = false;
        try { setData(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setData(null) 应 IAE";
        threw = false;
        try { setDataLoader(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setDataLoader(null) 应 IAE";
        threw = false;
        try { setPageSize(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setPageSize(0) 应 IAE";

        // ---- ③ 内存模式分页：7 条 size 3 → 3/3/1 + total 回填 ----
        setPageSize(3);
        List<RecordSpec> seven = new ArrayList<RecordSpec>();
        for (int i = 1; i <= 7; i++) seven.add(new RecordSpec("R" + i));
        setData(seven);
        assert getRowCount() == 3 : "页 1 应 3 行, got " + getRowCount();
        assert getRecord(0).getTitle().equals("R1") && getRecord(2).getTitle().equals("R3")
                : "页 1 行序 R1..R3";
        getPagination().setCurrentPage(2);
        assert getRowCount() == 3 && getRecord(0).getTitle().equals("R4")
                : "页 2 应 R4..R6";
        getPagination().setCurrentPage(3);
        assert getRowCount() == 1 && getRecord(0).getTitle().equals("R7") : "页 3 应 1 行 R7";
        threw = false;
        try { getRecord(1); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "getRecord 越界应 IOOBE";
        // 空数据 → 空态卡（AstEmpty 子孙存在、行区不可见）
        setData(new ArrayList<RecordSpec>());
        assert getRowCount() == 0 : "空数据 0 行";
        assert findDescendant(this, AstEmpty.class) != null : "空态应出现 AstEmpty";
        assert countDescendants(rowsPanel, AstTag.class) == 0 : "空数据无行组件";

        // ---- ④ 五要素默认渲染：标签/描述/头像/extra 均在行区 ----
        List<RecordSpec> rich = new ArrayList<RecordSpec>();
        rich.add(new RecordSpec("CNC-01").tag("正常", AstTag.Type.SUCCESS)
                .description("主轴 8,400 rpm", "温度 82°C").avatar('C')
                .extra(new JLabel("META-1")));
        rich.add(new RecordSpec("CNC-02").tag("待机", AstTag.Type.WARNING));
        setData(rich);
        assert getRowCount() == 2 : "富行 2 条";
        assert countDescendants(rowsPanel, AstTag.class) == 2 : "两行各一标签";
        assert countDescendants(rowsPanel, AstAvatar.class) == 1 : "仅行 1 有头像";
        assert countDescendants(rowsPanel, JLabel.class) >= 5 : "标题/描述/extra 标签存在";
        AstAvatar av = findDescendant(rowsPanel, AstAvatar.class);
        int expectD = t.getControlHeight(org.swelement.core.theme.SizeTier.SMALL);
        // AstAvatar 首选尺寸 = 直径 + 2×BADGE_PAD（角标留白，AstAvatar 契约）
        assert av != null && av.getPreferredSize().width == expectD + 2 * AstAvatar.BADGE_PAD
                : "头像直径应 = controlHeight(SMALL)=" + expectD + "（+2×BADGE_PAD 角标留白）, got "
                  + (av == null ? "null" : av.getPreferredSize().width);

        // ---- ⑤ 选择：行勾选 / 全选 / 翻页重置 ----
        setSelectable(true);
        assert countDescendants(rowsPanel, AstCheckbox.class) == 3 : "全选头 + 2 行勾选框";
        setAllChecked(true);
        int[] all = getCheckedIndices();
        assert all.length == 2 && all[0] == 0 && all[1] == 1 : "全选后 indices [0,1], got "
                + java.util.Arrays.toString(all);
        assert getCheckedRecords().size() == 2
                && getCheckedRecords().get(1).getTitle().equals("CNC-02") : "勾选记录对应";
        // 行级取消一行（第二个行勾选框）
        java.util.List<AstCheckbox> boxes = new ArrayList<AstCheckbox>();
        collectCheckboxes(rowsPanel, boxes);
        boxes.get(2).setSelected(false);   // 行 2 取消（boxes[0]=全选头）
        assert getCheckedIndices().length == 1 && getCheckedIndices()[0] == 0 : "取消后仅行 1";
        // ---- ⑤b 叶子悬停接力（2026-11-28）：光标落在行内控件上行高亮不得消失 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：监听只挂在行包装层上时，光标移到
        // 行内勾选框/头像上即 EXITED → hoverRow=-1，行高亮消失。按真实派发语义（包装层 EXITED +
        // 勾选框 ENTERED）验证 hoverRow 保持；勾选框 EXITED 且无后继进入才清除。
        {
            java.awt.Component wrap0 = rowsPanel.getComponent(1);   // [全选头, 行 1 包装, 行 2 包装]
            AstCheckbox box0 = boxes.get(1);
            long ht = System.currentTimeMillis();
            assert wrap0 instanceof javax.swing.JComponent && box0.getParent() != null : "行 1 包装/勾选框应就位";
            wrap0.dispatchEvent(new java.awt.event.MouseEvent(wrap0, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
            assert hoverRow == 0 : "悬停行 1 包装层应置 hoverRow=0, got " + hoverRow;
            wrap0.dispatchEvent(new java.awt.event.MouseEvent(wrap0, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
            box0.dispatchEvent(new java.awt.event.MouseEvent(box0, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
            assert hoverRow == 0 : "光标落在行内勾选框上应保持行高亮, got hoverRow=" + hoverRow;
            box0.dispatchEvent(new java.awt.event.MouseEvent(box0, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
            assert hoverRow == -1 : "离开整行后应清除行高亮, got hoverRow=" + hoverRow;
        }
        // 翻页 → 勾选重置（V1 申报）
        setData(seven);
        assert getCheckedIndices().length == 0 : "翻页/重灌后勾选应重置";
        setSelectable(false);
        assert countDescendants(rowsPanel, AstCheckbox.class) == 0 : "关闭选择后无勾选框";

        // ---- ⑥ 加载态三态卡：骨架可见 ↔ 行区恢复 ----
        setLoading(true);
        assert isLoading() : "loading 标志";
        assert findDescendant(this, AstSkeleton.class) != null : "加载态应出现骨架占位";
        setLoading(false);
        assert !isLoading() && findDescendant(this, AstSkeleton.class) != null
                : "骨架常驻卡内（三态卡切换显示，实例复用）";
        assert getRowCount() == 3 : "退出加载态行数恢复";

        // ---- ⑦ loader 模式：异步回填 / total / refresh / 异常路径 loading 复位 ----
        final int[] calls = {0};
        setDataLoader(new RecordLoader() {
            public RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams) {
                calls[0]++;
                if (page == 1) {
                    List<RecordSpec> rs = new ArrayList<RecordSpec>();
                    for (int i = 1; i <= 2; i++) rs.add(new RecordSpec("L" + page + "-" + i));
                    return new RecordPage(rs, 5);
                }
                if (page == 2) {
                    return new RecordPage(java.util.Arrays.asList(new RecordSpec("L2-1")), 5);
                }
                throw new IllegalStateException("boom-page-" + page);   // 页 3 = 异常路径
            }
        });
        ms(400);
        assert getRowCount() == 2 && getRecord(0).getTitle().equals("L1-1")
                : "loader 页 1 应回填 2 行, got " + getRowCount();
        assert getPagination().getTotalCount() == 5 : "loader total 应回填 5";
        int callsAfterFirst = calls[0];
        refresh();
        ms(400);
        assert calls[0] == callsAfterFirst + 1 : "refresh 应重取当前页";
        assert getRowCount() == 2 : "refresh 后行数不变";
        getPagination().setCurrentPage(2);
        ms(400);
        assert getRowCount() == 1 && getRecord(0).getTitle().equals("L2-1") : "loader 页 2";
        // 异常路径（独立 loader 直接抛）：loading 复位、行保持、无未捕获异常
        //（原页 3 写法是死码——total=5 两页 clamp 到 2，boom 分支永不触达；审查 R6）
        setDataLoader(new RecordLoader() {
            public RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams) {
                throw new IllegalStateException("boom-loader");
            }
        });
        ms(400);
        assert !isLoading() : "异常路径 loading 应复位";
        assert getRowCount() == 1 : "异常路径行保持（不动数据）";
        // null 返回按失败路径（loading 复位）
        setDataLoader(new RecordLoader() {
            public RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams) { return null; }
        });
        ms(400);
        assert !isLoading() : "null 返回应按失败路径复位 loading";
        // RecordPage 修正契约
        RecordPage fixed = new RecordPage(null, -3);
        assert fixed.records.isEmpty() && fixed.totalCount == 0 : "RecordPage null/-负修正";
        RecordPage keep = new RecordPage(java.util.Arrays.asList(new RecordSpec("k")), 9);
        assert keep.totalCount == 9 && keep.records.size() == 1 : "RecordPage 原样保留";

        // ---- ⑧ 自定义渲染器：渲染次数 = 行数、组件出现、null 恢复默认 ----
        final int[] renders = {0};
        setRowRenderer(new RowRenderer() {
            public JComponent render(RecordSpec record, int rowInPage) {
                renders[0]++;
                return new JLabel("X" + rowInPage + record.getTitle());
            }
        });
        assert renders[0] == getRowCount() : "renderer 调用次数 = 行数";
        assert countDescendants(rowsPanel, AstTag.class) == 0 : "自定义渲染无默认标签";
        setRowRenderer(null);
        assert getRowRenderer() == null && countDescendants(rowsPanel, AstTag.class) == 0
                : "恢复默认（当前 loader 数据无标签行——L2-1 无 tag）";

        // ---- ⑪ 跨页选择（批十一 V2）：Set 持久 + 翻页恢复 + 并集 + 关闭回落 ----
        List<RecordSpec> six = new ArrayList<RecordSpec>();
        for (int i = 1; i <= 6; i++) six.add(new RecordSpec("X" + i));
        setData(six);                       // pageSize 3 → 两页
        setSelectable(true);
        setCrossPageSelection(true);
        assert isCrossPageSelection() : "跨页开关";
        setAllChecked(true);                // 页 1 全选（X1..X3 落集合）
        assert getCheckedRecords().size() == 3 : "页 1 全选并集 3 条";
        getPagination().setCurrentPage(2);
        assert getCheckedIndices().length == 0 : "页 2 行勾选初始空";
        assert getCheckedRecords().size() == 3 : "翻页后并集保持页 1 的 3 条";
        RecordSpec x5 = getRecord(1);
        setRecordChecked(x5, true);
        assert isRecordChecked(x5) && getCheckedRecords().size() == 4 : "页 2 补选 → 并集 4";
        getPagination().setCurrentPage(1);
        assert getCheckedIndices().length == 3 : "回页 1 勾选应恢复（跨页集）";
        assert isRecordChecked(x5) : "跨页记录查询仍选中";
        setCrossPageSelection(false);
        assert getCheckedRecords().size() == 0 : "关闭跨页回落页内（行重建未选）";

        // ---- ⑫ 过滤通道（批十一 V2）：params 快照直通 + null 清空 ----
        final java.util.Map<String, Object> seenParams = new java.util.LinkedHashMap<String, Object>();
        setDataLoader(new RecordLoader() {
            public RecordPage load(int page, int pageSize, java.util.Map<String, Object> params) {
                seenParams.clear();
                seenParams.putAll(params);
                return new RecordPage(java.util.Arrays.asList(new RecordSpec("F" + page)), 1);
            }
        });
        ms(400);
        assert seenParams.isEmpty() : "初始 loader 应收到空参数";
        java.util.Map<String, Object> q = new java.util.LinkedHashMap<String, Object>();
        q.put("kw", "CNC");
        setFilterParams(q);
        ms(400);
        assert "CNC".equals(seenParams.get("kw")) : "params 应直通 loader, got " + seenParams;
        setFilterParams(null);
        ms(400);
        assert seenParams.isEmpty() : "null 应清空过滤";

        // ---- ⑬ 内存谓词（批十一 V2）：过滤视图 total 重算 + null 恢复 ----
        List<RecordSpec> mixed = new ArrayList<RecordSpec>();
        mixed.add(new RecordSpec("CNC-01"));
        mixed.add(new RecordSpec("AGV-02"));
        mixed.add(new RecordSpec("CNC-03"));
        setData(mixed);
        assert getPagination().getTotalCount() == 3 : "全量 3 条";
        setRecordFilter(new java.util.function.Predicate<RecordSpec>() {
            public boolean test(RecordSpec r) { return r.getTitle().contains("CNC"); }
        });
        assert getPagination().getTotalCount() == 2 && getRowCount() == 2
                : "谓词过滤后应 2 条, total=" + getPagination().getTotalCount()
                  + " rows=" + getRowCount();
        assert getRecord(0).getTitle().equals("CNC-01") && getRecord(1).getTitle().equals("CNC-03")
                : "过滤视图行序";
        setRecordFilter(null);
        assert getPagination().getTotalCount() == 3 && getRowCount() == 3 : "清空谓词恢复全量";

        // ---- ⑭ W17-T4：行点击/勾选公开回调 + add/removeRecord 增量口 ----
        //（点击钉走 dispatchEvent 直派——T2 评审 Important 先例；回调负载事件对象为
        //  Swing 派发原对象，消费方不得复用改写）
        List<RecordSpec> w17rows = new ArrayList<RecordSpec>();
        w17rows.add(new RecordSpec("W17-R1"));
        w17rows.add(new RecordSpec("W17-R2"));
        setData(w17rows);
        setSelectable(false);
        final List<Object[]> clicks17 = new ArrayList<Object[]>();
        setOnRecordClick(new java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent>() {
            public void accept(RecordSpec r, java.awt.event.MouseEvent e) {
                clicks17.add(new Object[]{r, e});
            }
        });
        java.awt.Component rowWrap17 = rowsPanel.getComponent(0);
        final java.awt.event.MouseEvent me17 = new java.awt.event.MouseEvent(rowWrap17,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false);
        rowWrap17.dispatchEvent(me17);
        assert clicks17.size() == 1 : "行点击应回调一次, got " + clicks17.size();
        assert ((RecordSpec) clicks17.get(0)[0]).getTitle().equals("W17-R1") : "点击回调负载应为行记录";
        assert clicks17.get(0)[1] == me17 : "点击回调应携带 Swing 派发原事件对象";
        // 异常留痕不炸：抛异常监听器后渲染状态不受扰、重挂回调照常
        setOnRecordClick(new java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent>() {
            public void accept(RecordSpec r, java.awt.event.MouseEvent e) {
                throw new RuntimeException("boom-click");
            }
        });
        rowWrap17.dispatchEvent(new java.awt.event.MouseEvent(rowWrap17,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert getRowCount() == 2 : "回调异常不得扰渲染状态";
        clicks17.clear();
        setOnRecordClick(new java.util.function.BiConsumer<RecordSpec, java.awt.event.MouseEvent>() {
            public void accept(RecordSpec r, java.awt.event.MouseEvent e) { clicks17.add(new Object[]{r}); }
        });
        rowWrap17.dispatchEvent(new java.awt.event.MouseEvent(rowWrap17,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks17.size() == 1 : "重挂回调应生效";
        setOnRecordClick(null);
        rowWrap17.dispatchEvent(new java.awt.event.MouseEvent(rowWrap17,
                java.awt.event.MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks17.size() == 1 : "null 清除后不再回调";

        // 勾选回调：行勾选（程序 setSelected——ItemEvent 同源触发，⑤ 既有口径）+ 全选头逐行级联
        setSelectable(true);
        final List<Object[]> checks17 = new ArrayList<Object[]>();
        setOnCheckedChanged(new java.util.function.BiConsumer<RecordSpec, Boolean>() {
            public void accept(RecordSpec r, Boolean b) { checks17.add(new Object[]{r, b}); }
        });
        java.util.List<AstCheckbox> boxes17 = new ArrayList<AstCheckbox>();
        collectCheckboxes(rowsPanel, boxes17);
        boxes17.get(2).setSelected(true);   // 行 2 勾选（boxes17[0]=全选头）
        assert checks17.size() == 1 && "W17-R2".equals(((RecordSpec) checks17.get(0)[0]).getTitle())
                && Boolean.TRUE.equals(checks17.get(0)[1]) : "行勾选应回调 (记录, true)";
        boxes17.get(2).setSelected(true);
        assert checks17.size() == 1 : "同态重复设置不得回调（仅实际变化触发）";
        boxes17.get(2).setSelected(false);
        assert checks17.size() == 2 && Boolean.FALSE.equals(checks17.get(1)[1]) : "取消勾选应回调 false";
        checks17.clear();
        setAllChecked(true);
        assert checks17.size() == 2 : "全选头应逐行级联回调, got " + checks17.size();
        setOnCheckedChanged(null);
        setCrossPageSelection(false);
        setSelectable(false);

        // add/removeRecord（内存模式增量口；loader/未初始化 ISE 守卫——MasterDetail 先例）
        setPageSize(3);
        List<RecordSpec> six17 = new ArrayList<RecordSpec>();
        for (int i = 1; i <= 6; i++) six17.add(new RecordSpec("S" + i));
        setData(six17);                      // 两页：S1..S3 / S4..S6
        getPagination().setCurrentPage(2);
        assert getRowCount() == 3 : "前置：页 2 三行";
        removeRecord(getRecord(1));          // 删 S5（页内行号 1）
        assert getPagination().getTotalCount() == 5 : "removeRecord 命中后 total 应 5";
        assert getRowCount() == 2 && getRecord(0).getTitle().equals("S4")
                && getRecord(1).getTitle().equals("S6") : "页 2 应收缩为 S4,S6";
        removeRecord(new RecordSpec("S5"));  // 不同实例：RecordSpec 恒等语义
        assert getPagination().getTotalCount() == 5 : "未命中（不同实例）应静默 no-op";
        threw = false;
        try { removeRecord(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "removeRecord(null) 应 IAE";
        addRecord(new RecordSpec("S7"));
        assert getPagination().getTotalCount() == 6 : "addRecord 后 total 应 6";
        assert getRowCount() == 3 && getRecord(2).getTitle().equals("S7") : "页 2 应为 S4,S6,S7";
        // 页收缩回夹：逐删页 2 全部行 → 回夹末页（页 1）
        removeRecord(getRecord(0));          // 删 S4 → 页 2 = S6,S7
        assert getRowCount() == 2 && getPagination().getCurrentPage() == 2 : "total 5 仍两页，页号保持";
        removeRecord(getRecord(1));          // 删 S7 → 页 2 = S6
        assert getRowCount() == 1 : "页 2 剩 S6";
        removeRecord(getRecord(0));          // 删 S6 → total 3 单页 → 回夹页 1
        assert getPagination().getCurrentPage() == 1 && getRowCount() == 3
                && getRecord(0).getTitle().equals("S1") : "页收缩应回夹末页（页 1: S1..S3）";
        // 增量口未初始化/loader 模式 ISE 守卫（MasterDetail requireMemoryMode 先例）
        AstRecordList fresh17 = new AstRecordList();
        threw = false;
        try { fresh17.addRecord(new RecordSpec("F")); } catch (IllegalStateException e) { threw = true; }
        assert threw : "未初始化（无 setData）addRecord 应 ISE";
        threw = false;
        try { fresh17.removeRecord(new RecordSpec("F")); } catch (IllegalStateException e) { threw = true; }
        assert threw : "未初始化 removeRecord 应 ISE";
        setDataLoader(new RecordLoader() {
            public RecordPage load(int page, int pageSize, java.util.Map<String, Object> filterParams) {
                return new RecordPage(java.util.Arrays.asList(new RecordSpec("L1")), 1);
            }
        });
        ms(400);
        threw = false;
        try { addRecord(new RecordSpec("X")); } catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 addRecord 应 ISE";
        threw = false;
        try { removeRecord(getRecord(0)); } catch (IllegalStateException e) { threw = true; }
        assert threw : "loader 模式 removeRecord 应 ISE";
        setData(six17);                      // 回内存模式
        // 跨页勾选集随移除清理（R3 滞留泄漏口径）
        setSelectable(true);
        setCrossPageSelection(true);
        getPagination().setCurrentPage(1);
        setAllChecked(true);                 // 页 1 全选：S1..S3 落集合
        assert getCheckedRecords().size() == 3 : "前置：3 条勾选";
        removeRecord(six17.get(1));          // 删 S2
        assert getCheckedRecords().size() == 2 : "移除记录应同步清出跨页勾选集";
        setCrossPageSelection(false);
        setSelectable(false);
        getPagination().setCurrentPage(1);

        // ---- ⑧c hover 行高亮（批十四 V2）：fillBase 底 + 开关 ----
        setSelectable(false);   // ⑪ 留下的选择态先关——首子件须是行包装件而非全选头
        List<RecordSpec> hoverData = new ArrayList<RecordSpec>();
        hoverData.add(new RecordSpec("H1"));
        hoverData.add(new RecordSpec("H2"));
        setData(hoverData);
        assert isHighlightOnHover() : "默认开启（ProList 对齐）";
        java.awt.Color fb = ThemeManager.getCurrent().getFillBase();
        // 行包装件直渲（整树经 JScrollPane 离屏不铺开——子树单渲口径，AstSkeleton render 同法）
        JComponent rowWrap = (JComponent) rowsPanel.getComponent(0);
        rowWrap.setSize(320, 60);
        rowWrap.doLayout();
        hoverProbe(0);
        int hot = countFillBase(renderSub(rowWrap), fb);
        assert hot > 200 : "hover 行应有 fillBase 底色像素, got " + hot;
        hoverProbe(-1);
        int calm = countFillBase(renderSub(rowWrap), fb);
        assert calm < hot / 2 : "取消 hover 底色应消退, " + calm + " vs " + hot;
        setHighlightOnHover(false);
        hoverProbe(0);
        assert countFillBase(renderSub(rowWrap), fb) < hot / 2 : "开关关闭后无底色";
        setHighlightOnHover(true);
        hoverProbe(-1);

        // ---- ⑨ 双主题烟雾：两主题构建 + 离屏渲染无异常、行标签墨色非底色 ----
        String savedTheme = t.getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstRecordList smoke = new AstRecordList();
                smoke.setData(java.util.Arrays.asList(
                        new RecordSpec("A").tag("T", AstTag.Type.SUCCESS).description("d"),
                        new RecordSpec("B").avatar('B')));
                // W18-T1 清偿钉：逐行描述行墨色（textSecondary light 卡面 3.08 不达 AA
                // 禁用——textRegular 双主题达标；theme() 动态取当前主题，循环内安全）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "recordlist 描述行墨色", 4.5f);
                smoke.setSize(400, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        400, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
                assert findDescendant(smoke, AstTag.class) != null : tn + " 烟雾行渲染";
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(ThemeManager.getCurrent().getName()) : "自检应恢复主题现场";
    }

    /** 自检辅助：单组件离屏渲染（子树直渲，不经滚动链）。 */
    private static java.awt.image.BufferedImage renderSub(JComponent c) {
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：fillBase 近似色像素计数（±3）。 */
    private static int countFillBase(java.awt.image.BufferedImage img, java.awt.Color fb) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (Math.abs(((px >> 16) & 0xFF) - fb.getRed()) <= 3
                        && Math.abs(((px >> 8) & 0xFF) - fb.getGreen()) <= 3
                        && Math.abs((px & 0xFF) - fb.getBlue()) <= 3) n++;
            }
        }
        return n;
    }

    /** 自检辅助：收集行区勾选框（含全选头，按加入序）。 */
    private static void collectCheckboxes(Component c, List<AstCheckbox> out) {
        if (c instanceof AstCheckbox) out.add((AstCheckbox) c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                collectCheckboxes(child, out);
            }
        }
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstRecordList().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：列表。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LIST;
    }
}
