package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.RowSorterEvent;
import javax.swing.event.RowSorterListener;
import javax.swing.text.JTextComponent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.AWTEventListener;
import java.awt.event.InputEvent;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EventObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * AstTable 2.0 内核：真实 {@link JTable} + TableRowSorter 装配 + mac 渲染层（Task 2/4）。
 *
 * <p>包私有组件（extends JComponent，内含 {@link JScrollPane} 包裹 {@link JTable}）。
 * 门面（Task 3 的 AstTable）持本内核对外提供数据 API。数据通路：
 * {@link AstTableModel}（src，唯一数据源）→ {@link AstTableBridgeModel}（桥）→ JTable。</p>
 *
 * <h3>行号语义（控制器裁定，全内核统一）</h3>
 * <p>本内核内 viewRow 一律指<b>桥的交错行号</b>（数据行与展开详情行交错；无筛选时等于
 * JTable 视图行号，有筛选时经 {@code convertRowIndexToModel} 换算）；
 * {@code getValueAt(row,col)} 走桥。公开的行参数（选择/监听回调）均为桥行号。</p>
 *
 * <h3>排序（控制器裁定：排序走 src.sort）</h3>
 * <p>TableRowSorter 装配但所有列 {@code setSortable(false)}——防止展开详情行被 sorter
 * 拆散（Task 1 报告结论 1）。表头点击由内核自管监听器处理：走本内核
 * {@link #setSort(int, AstTableModel.SortDir)} 循环 升→降→无，内部经
 * {@code src.sort} + 桥 {@code syncFromSource()}；表头箭头由自定义 header renderer
 * 绘制（读 AstTableModel 当前排序状态）。RowFilter 仅用于<b>列过滤</b>
 * （旧 filterQueries 语义：列包含匹配、多列 AND）。</p>
 *
 * <h3>展开详情行（控制器裁定）</h3>
 * <ul>
 *   <li>数据行高按 tier（40/32/28），展开行 {@code setRowHeight(viewRow, 80)} 对齐旧 EXPAND_H；</li>
 *   <li>展开详情（{@code expandTextFn} 文本 / {@code expandRenderer} 组件）由绘制层
 *       {@code CoreTable.paintExpandDetails} 横跨<b>滚动区全宽</b>绘制（P1 §1.2：起点 =
 *       左冻结带右缘的视觉位置（无冻结 = 视口左缘），终点 = 表格右缘；组件仍为直绘、
 *       不入组件层级、不接收鼠标事件——与旧机制同口径）；展开行 renderer 全列渲染空白
 *       （column 0 不再承担详情内容——旧实现详情被钉在第一列宽内）；</li>
 *   <li><b>选择层排除展开行</b>：覆写 {@code changeSelection}（键盘导航按方向跳过）+
 *       守卫 ListSelectionModel（区间选择拆段）+ 吞掉展开区鼠标按下
 *       （旧 {@code viewRowAtPoint} 对展开区返回 -1 的语义）。</li>
 * </ul>
 *
 * <h3>mac 渲染层（Radiance 分层纪律：行底统一画，渲染器只画内容）</h3>
 * <ul>
 *   <li>表 setOpaque(false)；paintComponent 先铺底色与行底（斑马/状态/选中/hover），
 *       再 super.paintComponent 画单元格（renderer 透明），随后展开详情整行（P1 §1.2）、
 *       脏行条、行分隔线；合并单元格两遍绘制阶段插在行分隔线之后、冻结覆盖层之前
 *       （P1-C②，模型无 span 时零开销旁路）；</li>
 *   <li>表头：无边框、fillBase 底、底部 1px 分隔 token、排序 chevron；有组列时
 *       两段式（组行跨子列居中 + 叶子行标题/chevron，行间 1px 分隔 token，T2），
 *       无组列时单行且绘制路径与默认 JTableHeader 一致；</li>
 *   <li>无竖网格线（{@code setShowGrid(false)} + 0 间距）；表头拖宽列 min 40
 *       （列实际宽度因此 ≥ 40，即使声明宽更小）。</li>
 * </ul>
 *
 * <h3>编辑（2.0 新增能力，默认开启）</h3>
 * <p>双击进入编辑（DefaultCellEditor，clickCountToStart=2），Enter 提交、Esc 取消为
 * JTable 原生行为。AstTableModel 无单元格写 API 且本体不可改（Task 约束），提交值写入
 * 内核<b>编辑覆盖层</b>（raw 行 × 叶子列 → 值），本内核所有取值口（渲染/过滤取值/
 * {@code getValueAt}）覆盖层优先；另经 {@link CellEditListener} 通知门面做持久化。</p>
 * <p>编辑提交与粘贴事务同时记录<b>撤销/重做单元</b>（一次粘贴 = 一个单元；仅记录实际
 * 发生变化的格；上限 100 单元超限丢最旧；门面 undo/redo/canUndo/canRedo 落点见
 * {@link #undoEdit()} / {@link #redoEdit()}）。setRows/clearRows 整体替换与
 * discardDirtyRows 丢弃编辑时随编辑覆盖层同口径清空（{@link #clearUndoHistory()}，
 * 撤销单元与覆盖层同生共死）；越界项（目标行已删除）撤销时跳过（幂等防御）。</p>
 *
 * <h3>列冻结（2.0 特性补齐 T3：冻结覆盖层 + 事件平移命中重定向）</h3>
 * <p>{@code Fixed.LEFT/RIGHT} 列在水平滚动时固定在视口左/右缘。冻结集合 = 按叶子列序
 * 带 LEFT/RIGHT 标记的<b>最大连续前缀/后缀</b>（最小语义：与边缘被非冻结列隔开的冻结
 * 标记列按普通滚动列处理）；冻结列实际宽度可拖，拖动不改变冻结集合。</p>
 * <p>实现路径（Task 3 两方案评估后择优，评估见 {@code .superpowers/report-t3.md}）：
 * 内核仍是<b>单表单模型单选择单编辑器</b>，按底层列几何正常滚动；正常绘制完成后把左右
 * 冻结带在<b>视觉位置</b>整带重绘（行底/斑马/选中/hover/行分隔/单元格内容与滚动列同
 * token 同口径，冻结带与滚动带之间画 1px 分隔线，非文本对比度 ≥3.0）；鼠标事件在进入
 * UI 与监听器前<b>平移回底层列几何</b>，因此选择/编辑/排序/拖宽全部命中测试与无冻结
 * 时同口径。编辑器经 {@code editCellAt} 重定位到冻结列视觉位置并随横向滚动跟随。冻结
 * 列全语义参与：排序/过滤/展开/选择/编辑/hover/斑马纹与滚动列完全一致；垂直滚动共用
 * 同一组件天然同步。全部钩子以 {@link #hasFrozen()} 门控——<b>无 Fixed 列时冻结路径
 * 整体旁路，像素与交互零变化（回归口径）</b>。</p>
 *
 * <h3>线程模型</h3>
 * <p>仅 EDT（与 AstTableModel/JTable 一致）。</p>
 *
 * @see AstTableBridgeModel
 * @see AstTableModel
 */
class AstTableCore extends JComponent {

    // --- 常量（对齐旧 AstTable）---
    /** 展开详情行区块高度（旧 EXPAND_H）。 */
    static final int EXPAND_H = 80;
    /** 展开指示按钮宽度（第一列行首 chevron 命中区）。 */
    private static final int EXPAND_BTN_W = 16;
    /**
     * 树形层级缩进步长（V2 树表格，spec §3.1）。层级缩进是结构关系而非间距——按规范
     * 「层级缩进暂以常量承载」先例（AstMenu 同款）用常量，不走 space token。
     */
    private static final int TREE_INDENT = 16;
    /** 单元格水平内边距（旧 CELL_PAD_X）。 */
    // 间距 S2：12 系→16（spaceMd 口径，文字↔边框主拔高）；渲染/表尾/合并格 clip（2*CELL_PAD_X）/
    // 编辑器边框（CELL_PAD_X-2）全部走本常量，公式自动跟随。纵向行高不动（红线）。
    private static final int CELL_PAD_X = 16;
    /** 表头拖宽列下限（plan 全局约束）。 */
    private static final int COL_MIN_W = 40;
    /** 表头漏斗启用下限列宽（P1-C③：低于此宽不画漏斗、漏斗命中带不开面板）。 */
    private static final int FUNNEL_MIN_W = 44;
    /**
     * 表头右侧操作图标带槽宽（P1 §1.1，文字避让）：漏斗图标 12px（绘制于 [w−30, w−18)）、
     * 排序 chevron 8px（绘制于 [w−18, w−10)，笔画端点 cx±4）。表头文字可用宽 =
     * 列宽 − 2×CELL_PAD_X − 槽宽×启用个数 − {@link #HEADER_ICON_GAP}（与
     * {@code ElementHeaderRenderer} 的图标绘制坐标同源，公式化同步）。
     */
    private static final int HEADER_FUNNEL_SLOT = 12;
    /** 表头排序 chevron 槽宽（见 {@link #HEADER_FUNNEL_SLOT}）。 */
    private static final int HEADER_CHEVRON_SLOT = 8;
    /** 表头文字与图标带的间距（任一图标启用时预留，避免文字贴图标）。 */
    private static final int HEADER_ICON_GAP = 6;
    /** 表头行高（large/default/small）。 */
    private static final int[] TIER_HEADER_H = {44, 36, 32};
    /** 数据行高。 */
    private static final int[] TIER_ROW_H = {40, 32, 28};
    /** 各档位字体（S-9）：单元格为正文行文字 → 统一 small(14)（表头同档 BOLD），与 EP 表格 14px 对齐。 */
    private static Font tierFont(int t) {
        Theme th = ThemeManager.getCurrent();
        return th.getFontSmall();
    }
    /** 选中行淡 accent 底的 primary alpha（源自 mac 全行 accent 淡底设计；全主题实测 ≥8.9:1）。 */
    private static final int SELECT_ALPHA = 51;      // 0.20
    /** 状态行淡染比例（旧 0.85，基色从硬编码 WHITE 改为主题 fillBlank）。 */
    private static final float STATUS_FADE = 0.85f;

    // --- 单元格共享边框（F08 性能修复）---
    // 内边距值恒定（pad / pad+按钮位 / pad+缩进×深度），EmptyBorder 无状态可跨格/跨表
    // 共享；修复前每格 getTableCellRendererComponent 分配一个新实例（30 行×12 列 ≈ 每帧
    // 360 次纯垃圾分配），共享后归零。内部类不可持非编译期常量 static 字段，故置本类。
    /** 常规格：左 CELL_PAD_X。 */
    private static final Border CELL_BORDER_PAD = new EmptyBorder(0, CELL_PAD_X, 0, CELL_PAD_X);
    /** 行首 chevron 格：左 CELL_PAD_X + EXPAND_BTN_W（C7 指示位 / 树 depth 0 同值）。 */
    private static final Border CELL_BORDER_PAD_BTN =
        new EmptyBorder(0, CELL_PAD_X + EXPAND_BTN_W, 0, CELL_PAD_X);
    /**
     * 树模式列 0 按深度共享的缩进边框（索引 = depth，left = CELL_PAD_X + depth×TREE_INDENT
     * + EXPAND_BTN_W）。仅 EDT 渲染路径访问，惰性扩长无并发；初始仅 depth 0（= 按钮位），
     * 首见更深层级时一次性补齐——深树登记一次后逐帧零分配。
     */
    private static Border[] TREE_CELL_BORDERS = { CELL_BORDER_PAD_BTN };

    /** 树模式列 0 的 depth 级共享边框（越界时按深度补齐扩长后返回）。 */
    private static Border treeCellBorder(int depth) {
        if (depth >= TREE_CELL_BORDERS.length) {
            Border[] grown = new Border[depth + 1];
            System.arraycopy(TREE_CELL_BORDERS, 0, grown, 0, TREE_CELL_BORDERS.length);
            for (int d = TREE_CELL_BORDERS.length; d <= depth; d++)
                grown[d] = new EmptyBorder(0, CELL_PAD_X + d * TREE_INDENT + EXPAND_BTN_W, 0, CELL_PAD_X);
            TREE_CELL_BORDERS = grown;
        }
        return TREE_CELL_BORDERS[depth];
    }

    // --- 状态 ---
    /** 数据源模型（唯一数据源）。 */
    final AstTableModel src;
    /** Swing TableModel 桥。 */
    final AstTableBridgeModel bridge;
    /** 内核表格（mac 渲染层覆写点）。 */
    final CoreTable table;
    /** 排序/过滤装配（所有列 setSortable(false)，仅用其 RowFilter）。 */
    private final TableRowSorter<AstTableBridgeModel> sorter;
    /** 滚动容器。 */
    private final JScrollPane scroll;
    /** 尺寸档位（0=large, 1=default, 2=small）。 */
    private int tier = AstTable.SIZE_DEFAULT;
    /** 单元格字体。 */
    private Font cellFont;
    /** 表头字体（加粗）。 */
    private Font headerFont;

    /** S-9：单元格字体（small 档 14，正文行文字；供 selfCheck 断言，与绘制同一 tierFont 公式）。 */
    Font cellFont() { return cellFont; }
    /** 行点击回调（参数 = 桥行号）。 */
    private Consumer<Integer> rowClickListener;
    /** II5 行双击回调（模型行号；null=未设置）。 */
    private java.util.function.IntConsumer rowDoubleClickListener;
    /** II5 行右键菜单提供器（模型行号 → AstContextMenu；null=未设置且右键透传）。 */
    private java.util.function.IntFunction<AstContextMenu> rowContextMenuProvider;
    /** II5 行级菜单最近弹出时刻（ms）：行级优先窗口，组件级 setContextMenu 在窗口内让位。 */
    private long rowMenuShownAt;
    /** 展开文本函数（按 raw 行）。 */
    private Function<Integer, String> expandTextFn;
    /** 展开组件函数（按 raw 行，优先于文本）。 */
    private Function<Integer, JComponent> expandRenderer;
    /** 列筛选查询缓存：叶子列 → 包含文本（多列 AND）。 */
    private final Map<Integer, String> filterQueries = new HashMap<Integer, String>();
    /** 编辑覆盖层：(raw 行 << 16) | 叶子列 → 编辑提交值。 */
    private final Map<Long, Object> editOverlay = new HashMap<Long, Object>();
    /**
     * 撤销/重做单元：一次单格编辑提交或一次粘贴事务 = 一个单元（仅含<b>实际发生变化的格</b>，
     * 值相同的跳过——空单元不入栈）。键空间与 {@link #editOverlay} 同源
     * （{@code (raw 行 << 16) | 叶子列}），撤销/重做即对覆盖层的成对回写。
     */
    private static final class UndoUnit {
        /** 变更格键（(raw << 16) | leafCol），与 oldValues/newValues 逐位对应。 */
        final long[] keys;
        /** 各格变更前值（覆盖层 + 桥合成口径，提交时刻捕获）。 */
        final Object[] oldValues;
        /** 各格变更后值。 */
        final Object[] newValues;

        UndoUnit(long[] keys, Object[] oldValues, Object[] newValues) {
            this.keys = keys;
            this.oldValues = oldValues;
            this.newValues = newValues;
        }
    }
    /** 撤销栈（栈顶 = 最近单元）；新编辑提交入栈并清空重做栈（标准分叉语义）。 */
    private final java.util.ArrayDeque<UndoUnit> undoStack = new java.util.ArrayDeque<UndoUnit>();
    /** 重做栈（栈顶 = 最近撤销的单元）；新编辑提交后失效清空。 */
    private final java.util.ArrayDeque<UndoUnit> redoStack = new java.util.ArrayDeque<UndoUnit>();
    /** 撤销栈上限（单元数；超出丢最旧）。 */
    private static final int UNDO_LIMIT = 100;
    /** 单元格编辑提交监听（门面持久化钩子）。 */
    private CellEditListener cellEditListener;
    /** 粘贴聚合监听（编辑 V2；单监听 null 清除；首/末行参数为桥行号，门面翻译数据视图行号）。 */
    private AstTable.PasteListener pasteListener;
    /** 是否允许编辑（2.0 默认开启）。 */
    private boolean editingEnabled = true;
    /** 当前 hover 的表格视图行；-1 无。 */
    int hoverRow = -1;
    /**
     * 斑马纹开关（门面 {@code AstTable.setStripe} 落点）。默认 true = 既有常开口径
     * （奇数视图行 fillBase 淡底，1.x/2.0 以来默认渲染如此——默认态逐位不变）；
     * false 常规行统一 fillBlank。
     */
    private boolean stripe = true;
    /**
     * 行 hover 高亮开关（门面 {@code AstTable.setHighlightOnHover} 落点）。默认 true =
     * 既有常开口径（鼠标所在视图行 hoverOverlay 叠加）；false 关闭叠加与 MOUSE_MOVED
     * 追踪重绘（hoverRow 无其余消费点，关闭即整路旁路）。
     */
    private boolean highlightOnHover = true;

    // --- 行拖拽排序（AntD Table drag-sort 对齐；默认禁用 = 手势路径整体旁路，零变化口径）---
    /** 拖拽启动阈值（px）：按下后位移超过该值（平方口径比较）才升级为拖拽——单击选中不受干扰。 */
    private static final int DRAG_START_THRESHOLD_PX = 5;
    /** 拖拽排序开关（门面 {@code AstTable.setDragSortable} 落点）。 */
    private boolean dragSortable = false;
    /** 行拖拽完成回调（fromRaw/toRaw，重排后触发；门面多播 RowDragListener）。 */
    private AstTable.RowDragListener rowDragCallback;
    /** 手势按下候选桥行（-1 无；阈值升级前只记录不激活）。 */
    private int dragPressBridge = -1;
    /** 按下点（阈值判定基准）。 */
    private int dragPressX, dragPressY;
    /** 拖拽已激活（阈值已过，MOUSE_DRAGGED 由本内核接管）。 */
    private boolean dragActive = false;
    /** 被拖行 raw / 桥行索引。 */
    private int dragFromRaw = -1, dragFromBridge = -1;
    /** 当前插入间隙（可见数据行序口径 0..可见数据行数；-1 无）。 */
    private int dragGapData = -1;
    /** 拖拽落位后紧随的合成 CLICKED 吞除标记（release 已被吞，点击不再派发）。 */
    private boolean dragSwallowClick = false;

    /**
     * ESC 取消监听（拖拽期挂 Toolkit KEY_EVENT_MASK——焦点无关，AstGantt 拖拽同式）：
     * ESC 按下 → 取消拖拽还原（不写模型、不回调）；任一系统事件到达时宿主已离显示层级
     * （窗口 dispose/移出）则直接收口摘监听（防 Toolkit 全局监听器泄漏）。
     */
    private final AWTEventListener dragEscListener = new AWTEventListener() {
        /**
         * 拖拽期系统键监听：ESC 取消；宿主离层自愈。
         *
         * @param ev 系统事件
         */
        public void eventDispatched(AWTEvent ev) {
            if (!dragActive) return;
            if (!AstTableCore.this.isShowing()) { endDragSortState(false); return; }
            if (ev instanceof KeyEvent && ev.getID() == KeyEvent.KEY_PRESSED
                    && ((KeyEvent) ev).getKeyCode() == KeyEvent.VK_ESCAPE) {
                cancelDragSort();
            }
        }
    };

    /** 自检访问器：macOS 等平台向无焦点窗口 post 的 KeyEvent 不经 Toolkit 监听器分发，
     *  自检直接向监听器喂同一 KeyEvent（AstGantt escListenerForTest 同式）。 */
    AWTEventListener dragEscListenerForTest() { return dragEscListener; }

    /** 自检访问器：拖拽是否激活。 */
    boolean dragActiveForTest() { return dragActive; }

    /** 自检访问器：当前插入间隙（可见数据行序口径）。 */
    int dragGapForTest() { return dragGapData; }

    /**
     * 单元格编辑提交监听（编辑覆盖层写入后回调，门面可做持久化）。
     * 2026-11-05 批一：升 public——经门面 {@code AstTable.addCellEditListener} 暴露
     * （多播聚合）；编辑提交与批量提交脏行两路都会回调。
     */
    public interface CellEditListener {
        /**
         * 单元格编辑提交。
         *
         * @param rawRow  数据源原始行号
         * @param leafCol 叶子列索引
         * @param oldVal  编辑前值（覆盖层 + 桥合成口径）
         * @param newVal  编辑后值
         */
        void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal);
    }

    /**
     * 创建内核。
     *
     * @param src 数据源模型，不能为 null
     * @throws IllegalArgumentException 如果 src 为 null
     */
    AstTableCore(AstTableModel src) {
        if (src == null) throw new IllegalArgumentException("src must not be null");
        this.src = src;
        this.bridge = new AstTableBridgeModel(src);
        this.table = new CoreTable();
        this.sorter = new TableRowSorter<AstTableBridgeModel>(bridge);
        for (int i = 0; i < bridge.getColumnCount(); i++) sorter.setSortable(i, false);
        table.setRowSorter(sorter);
        sorter.addRowSorterListener(new RowSorterListener() {
            @Override public void sorterChanged(RowSorterEvent e) {
                if (e.getType() == RowSorterEvent.Type.SORTED) applyRowHeights();
            }
        });
        configureColumns();
        this.scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(fillBlank());
        setLayout(new java.awt.BorderLayout());
        add(scroll, java.awt.BorderLayout.CENTER);
        applyTier();
        installTableListeners();
        installFrozenSync();   // T3：横向滚动时冻结带全量重绘 + 冻结编辑器跟随（无冻结时监听体为空操作）
    }

    // --- 装配 ---

    /** 按叶子列定义配置 TableColumn（宽度 / 拖宽 min 40 / 渲染器走 table 默认）。 */
    private void configureColumns() {
        List<AstTableColumn> leaves = src.getLeafColumns();
        for (int i = 0; i < table.getColumnCount() && i < leaves.size(); i++) {
            TableColumn tc = table.getColumnModel().getColumn(i);
            tc.setPreferredWidth(leaves.get(i).width);
            tc.setMinWidth(COL_MIN_W);
            tc.setResizable(true);
        }
    }

    /** 表格级监听：hover 追踪 + 行点击回调 + 表头点击排序 + 选中变化全量重绘（P1-C② 终审 I1）。 */
    private void installTableListeners() {
        // I1：JTable 选中变化的局部重绘只标首/末行脏区，跨行合并区的被覆盖段会短暂残留
        // 旧的未选中底（两色）。合并底随选中语义走（rowBackground → selectedBg），选中变化
        // 远稀于 hover 移动，全量重绘不引入新成本量级，也不必逐次重算合并几何取并集脏区
        // ——选中维持整绘。hover 行变化则改为行带并集脏区（F08，见 repaintHoverChange）：
        // hover 像素效应只落在旧行/新行两条行带内（hoverOverlay 仅叠加 hover 行、行墨
        // 只在 hover 行变），行带 = 变化像素全集，免整表重绘。
        table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            @Override public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) table.repaint();
            }
        });
        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                if (!highlightOnHover) {
                    // 开关关：摘除现挂 hover（若有）即返回——不追踪、不重绘（hoverRow 无其余消费点）
                    if (hoverRow != -1) { int old = hoverRow; hoverRow = -1; repaintHoverChange(old, -1); }
                    return;
                }
                int r = rowAtPointClamped(e.getPoint());
                if (r >= 0 && isExpandedDetailViewRow(r)) r = -1;  // 旧语义：展开区无 hover
                if (r != hoverRow) { int old = hoverRow; hoverRow = r; repaintHoverChange(old, r); }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) {
                if (hoverRow != -1) { int old = hoverRow; hoverRow = -1; repaintHoverChange(old, -1); }
            }
            @Override public void mousePressed(MouseEvent e) {
                // II5 右键：有 provider 才拦截弹出（模型行号），否则透传默认行为
                if (SwingUtilities.isRightMouseButton(e)) {
                    if (rowContextMenuProvider == null) return;
                    int rm = rowAtPointClamped(e.getPoint());
                    if (rm < 0 || isExpandedDetailViewRow(rm)) return;
                    AstContextMenu menu = rowContextMenuProvider.apply(table.convertRowIndexToModel(rm));
                    if (menu != null) {
                        rowMenuShownAt = System.currentTimeMillis();
                        menu.show(table, e.getX(), e.getY());
                    }
                    return;
                }
                // II5 双击（左键、clickCount==2）
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
                        && rowDoubleClickListener != null) {
                    int rd = rowAtPointClamped(e.getPoint());
                    if (rd < 0 || isExpandedDetailViewRow(rd)) return;
                    rowDoubleClickListener.accept(table.convertRowIndexToModel(rd));
                    return;
                }
                if (rowClickListener == null) return;
                int r = rowAtPointClamped(e.getPoint());
                if (r < 0 || isExpandedDetailViewRow(r)) return;
                rowClickListener.accept(table.convertRowIndexToModel(r));
            }
        });
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                JTableHeader h = (JTableHeader) e.getSource();
                if (h.getResizingColumn() != null || h.getDraggedColumn() != null) return; // 拖宽/拖列优先
                if (e.getY() < groupRowHeight()) return;   // T2：组行点击无排序效果（组列不可排序，最小语义）
                int viewCol = h.columnAtPoint(e.getPoint());
                if (viewCol < 0) return;
                // 漏斗命中（P1-C③）：先于排序分流；叶子行带内 x∈[w−40, w−12]（图标区+容差）。
                // 组行早退（上方）与 resize/drag 早退（最上方）仍最优先——既有交互零回归。
                java.awt.Rectangle hr = h.getHeaderRect(viewCol);
                int localX = e.getX() - hr.x;
                if (e.getY() >= groupRowHeight() && hr.width >= FUNNEL_MIN_W
                        && localX >= hr.width - 40 && localX <= hr.width - 12) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return; // 漏斗带右键让位（P1-C④ 落裁）：面板=左键语义
                    openFilterPopover(viewCol, hr);
                    return;
                }
                int leaf = h.getTable().convertColumnIndexToModel(viewCol);
                if (leaf < 0 || leaf >= src.leafCount() || !src.getLeafColumns().get(leaf).sortable) return;
                AstTableModel.SortDir cur =
                    (src.getSortLeaf() == leaf) ? src.getSortDir() : AstTableModel.SortDir.NONE;
                AstTableModel.SortDir next = (cur == AstTableModel.SortDir.NONE) ? AstTableModel.SortDir.ASC
                    : (cur == AstTableModel.SortDir.ASC) ? AstTableModel.SortDir.DESC : AstTableModel.SortDir.NONE;
                setSort(leaf, next);
            }
        });
    }

    /**
     * hover 行迁移的行带并集脏区重绘（F08 性能修复，替代整表 {@code table.repaint()}）。
     *
     * <p><b>像素不变论证</b>：hoverOverlay 仅叠加在 hover 行带上（paintRowBackgrounds /
     * paintFrozenBand），行墨（rowInk → effectiveRowBg）只在 hover 行变，展开详情行恒无
     * hover——旧行带 ∪ 新行带即两帧变化像素的<b>全集</b>（其余行像素逐位不变）。
     * {@link #spansPresent} 时按 paintSpans 同款 {@link #maxSpanRows} 回看界把上方跨行
     * 合并段整段并入：跨行段矩形底色锚定锚点行（rowBackground(锚点)，不含 hover 叠加），
     * 覆盖行 hover 迁移不改锚矩形像素，并入为冗余安全边（顺带保证锚点行 hover 迁移时
     * 整个合并矩形一致重绘）。选中变化（稀疏）维持整表重绘（I1 先例）。</p>
     *
     * @param oldRow 迁移前 hover 视图行；-1 无
     * @param newRow 迁移后 hover 视图行；-1 无
     */
    private void repaintHoverChange(int oldRow, int newRow) {
        Rectangle dirty = hoverBandRect(oldRow);
        Rectangle fresh = hoverBandRect(newRow);
        if (dirty == null) dirty = fresh;
        else if (fresh != null) dirty = dirty.union(fresh);
        if (dirty != null) table.repaint(dirty);
    }

    /**
     * 视图行的行带矩形（全表宽，与 paintRowBackgrounds 的填充区同口径）；
     * {@link #spansPresent} 时向上并入 {@link #maxSpanRows} 回看界内全部行带
     * （镜像 paintSpans 的回看扫描：跨行段锚点必在其中）。
     *
     * @param viewRow 视图行号；无效（-1/越界）返回 null
     */
    private Rectangle hoverBandRect(int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return null;
        Rectangle r = table.getCellRect(viewRow, 0, false);
        int top = r.y;
        if (spansPresent) {
            for (int counted = 0, i = viewRow - 1; i >= 0 && counted < maxSpanRows; i--) {
                if (!isExpandedDetailViewRow(i)) counted++;
                top = table.getCellRect(i, 0, false).y;
            }
        }
        return new Rectangle(0, top, table.getWidth(), r.y + r.height - top);
    }

    /** 应用尺寸档位（行高/字体/表头高度）。 */
    private void applyTier() {
        Theme th = ThemeManager.getCurrent();
        cellFont = tierFont(tier);
        headerFont = tierFont(tier).deriveFont(Font.BOLD);
        table.setFont(cellFont);
        table.setRowHeight(TIER_ROW_H[tier]);
        table.getTableHeader().setPreferredSize(
            new Dimension(Math.max(1, totalLeafWidth()), headerHeight()));   // T2：有组列时两行高
        table.getTableHeader().setBackground(fillBase());
        table.getTableHeader().setForeground(headerInk());
        applyRowHeights();
    }

    /** 全部叶子列宽之和。 */
    private int totalLeafWidth() {
        int w = 0;
        for (AstTableColumn c : src.getLeafColumns()) w += c.width;
        return w;
    }

    /**
     * 重铺行高：数据行 = tier 行高，展开详情行 = {@link #EXPAND_H}。
     * 每次 src 变更 / 排序 / 过滤后调用（行序变化后逐行覆写，覆盖 JTable 残留的旧行高）。
     */
    private void applyRowHeights() {
        int data = TIER_ROW_H[tier];
        boolean c7 = !src.isTreeMode();   // 树模式互斥（spec §5）：详情区块高度让位，全部行高 = 数据行
        int n = table.getRowCount();
        for (int vr = 0; vr < n; vr++) {
            int mr = table.convertRowIndexToModel(vr);
            int h = (c7 && bridge.isExpandedRow(mr)) ? EXPAND_H : data;
            if (table.getRowHeight(vr) != h) table.setRowHeight(vr, h);
        }
    }

    /**
     * src 变更后的统一刷新口（门面在每次修改 src 之后调用，时机等价旧各写方法末尾的
     * {@code revalidate(); repaint();}）：桥 syncFromSource + 重铺行高 + 重绘。
     */
    void refresh() {
        bridge.syncFromSource();
        applyRowHeights();
        rescanSpans();   // P1-C②：span 存在性缓存随刷新重算（门面 setSpan 亦经此处刷新）
        hoverRow = -1;   // M2-2：结构变更后行集/行序变化，旧 hover 行号会错挂到别的行，统一重置
        invalidateRowColorMemo();   // F08：行→raw 映射随结构变更，行级颜色 memo 失效
        revalidate();
        repaint();
    }

    /**
     * 模型层是否存在任意非 1x1 span（{@link CoreTable#paintSpans} 的零开销门控缓存）。
     * 初始 false（无 span 表格渲染路径整体旁路，与基线逐像素一致）；refresh 时重算——
     * 与行高同步同一契约：src 变更（含门面 {@code setSpan}）后必经 {@link #refresh()}。
     */
    private boolean spansPresent;

    /**
     * 全模型最大 rowspan（≥1；{@link CoreTable#paintSpans} 的视口回看界）。
     * refresh 时 {@link #rescanSpans()} 顺带统计（该扫描仅在数据变更时进行，非逐帧路径）；
     * 逐帧的 span 扫描/绘制据此把成本限定在「视口行 + 回看界」内（spec §2-5 同量级承诺）。
     */
    private int maxSpanRows = 1;

    /**
     * 重算 {@link #spansPresent} 与 {@link #maxSpanRows}：遍历<b>桥行</b>（全量交错行序，
     * 跳过展开详情行）× 叶子列探测非 1x1 span 并取最大 rowspan。
     *
     * <p>桥行口径 = RowSorter 过滤前的全量行集（RowFilter 只作用于 view），故计数
     * <b>过滤无关</b>——被过滤隐藏的行上的 span 照常计入，clearFilter 后立即正确
     * （终审 I2：applyFilter 不经 refresh，若按视图行扫描，隐藏行的 setSpan 会在
     * 清过滤后漏渲染且无自愈路径）。仅 refresh（数据变更）时执行；逐帧的 span 扫描
     * 经 paintSpans 的 clip 窗口界定，不重复本遍历。</p>
     */
    private void rescanSpans() {
        spansPresent = false;
        maxSpanRows = 1;
        int cols = src.leafCount();
        int rows = bridge.getRowCount();
        for (int br = 0; br < rows; br++) {
            if (bridge.isExpandedRow(br)) continue;
            int raw = bridge.rawRowOf(br);
            for (int c = 0; c < cols; c++) {
                int[] sp = src.getSpan(raw, c);
                if (sp[0] > 1 || sp[1] > 1) {
                    spansPresent = true;
                    if (sp[0] > maxSpanRows) maxSpanRows = sp[0];
                }
            }
        }
    }

    // --- 门面 API ---

    /** 获取内核 JTable（门面只读用途）。 */
    JTable getTable() { return table; }

    /** 获取当前尺寸档位。 */
    int getTier() { return tier; }

    /**
     * 设置尺寸档位。
     *
     * @param t 档位（AstTable.SIZE_LARGE/SIZE_DEFAULT/SIZE_SMALL）
     * @throws IllegalArgumentException 如果 t 超出范围
     */
    void setTier(int t) {
        if (t < AstTable.SIZE_LARGE || t > AstTable.SIZE_SMALL)
            throw new IllegalArgumentException("tier out of range: " + t);
        tier = t;
        applyTier();
        revalidate();
        repaint();
    }

    /** 当前数据行行高（tier 行高）。 */
    int rowHeight() { return TIER_ROW_H[tier]; }

    /**
     * 当前表头总高度（2.0 特性补齐 T2）：有组列时为 2 × 表头行高（组行 + 叶子行），
     * 无组列时为表头行高（与单行表头一致）。门面 {@code getHeaderHeight()} 与
     * 首选/最小尺寸公式均经本方法取值，自动同步。
     *
     * @return 表头总高度（px）
     */
    int headerHeight() { return hasGroups() ? 2 * TIER_HEADER_H[tier] : TIER_HEADER_H[tier]; }

    /** 组行高度：有组列时 = 表头行高，否则 0（叶子行内容相对表头顶部的偏移量）。 */
    int groupRowHeight() { return hasGroups() ? TIER_HEADER_H[tier] : 0; }

    /** 是否有组列（任一顶层列有子列）→ 表头渲染为两段式。 */
    boolean hasGroups() {
        for (AstTableColumn c : src.getColumns()) if (!c.isLeaf()) return true;
        return false;
    }

    /**
     * 设置行点击回调（参数 = 桥行号；展开指示点击与展开区点击不触发，旧行为）。
     *
     * @param l 回调；null 清除
     */
    void setRowClickListener(Consumer<Integer> l) { this.rowClickListener = l; }

    /**
     * II5 行双击回调（内核层模型行号口径；门面 AstTable 负责数据视图行翻译）。
     *
     * @param l 双击回调，null 清除
     */
    void setRowDoubleClickListener(java.util.function.IntConsumer l) { this.rowDoubleClickListener = l; }

    /**
     * II5 行右键菜单提供器（内核层模型行号口径）：右键按下时在事件坐标弹出提供的
     * AstContextMenu；返回 null 不弹。null provider = 右键透传默认行为。
     *
     * @param p 菜单提供器，null 清除
     */
    void setRowContextMenuProvider(java.util.function.IntFunction<AstContextMenu> p) { this.rowContextMenuProvider = p; }

    /** II5 行级菜单是否在优先窗口内（200ms）——组件级右键菜单在此窗口内让位。 */
    boolean rowMenuShownRecently() {
        return System.currentTimeMillis() - rowMenuShownAt < 200;
    }

    /**
     * 设置选择模式（SINGLE↔SINGLE_SELECTION、MULTIPLE↔MULTIPLE_INTERVAL_SELECTION）。
     * 同步镜像到 src（保持 src 选择状态口径一致）；切换清空选择（旧语义）。
     *
     * @param m 选择模式，不能为 null
     * @throws IllegalArgumentException 如果 m 为 null
     */
    void setSelectionMode(AstTableModel.SelectionMode m) {
        if (m == null) throw new IllegalArgumentException("mode must not be null");
        src.setSelectionMode(m);
        table.clearSelection();
        table.setSelectionMode(m == AstTableModel.SelectionMode.MULTIPLE
            ? ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            : ListSelectionModel.SINGLE_SELECTION);
        repaint();
    }

    /** 当前选中行（桥行号）；无选中返回 -1。多选模式返回最小桥行号。 */
    int getSelectedRow() {
        int r = table.getSelectedRow();
        return r < 0 ? -1 : table.convertRowIndexToModel(r);
    }

    /** 全部选中行（桥行号，升序）。 */
    int[] getSelectedRows() {
        int[] vr = table.getSelectedRows();
        int[] out = new int[vr.length];
        for (int i = 0; i < vr.length; i++) out[i] = table.convertRowIndexToModel(vr[i]);
        Arrays.sort(out);
        return out;
    }

    /**
     * 选中指定桥行（-1 清空）。展开详情行不可选（静默忽略，旧展开区点击语义）；
     * 被筛选隐藏的行不可见也不选。
     *
     * @param bridgeRow 桥行号；-1 清空
     * @throws IndexOutOfBoundsException 如果 bridgeRow 越界
     */
    void setSelectedRow(int bridgeRow) {
        if (bridgeRow < -1 || bridgeRow >= bridge.getRowCount())
            throw new IndexOutOfBoundsException("row " + bridgeRow);
        if (bridgeRow == -1) { table.clearSelection(); return; }
        if (bridge.isExpandedRow(bridgeRow)) return;
        int vr = viewRowOfBridge(bridgeRow);
        if (vr >= 0) table.setRowSelectionInterval(vr, vr);
    }

    /**
     * 批量选中桥行（2.0 特性补齐 T1，替换式：先清空再逐行加入）。
     * 展开详情行跳过（不可选，旧语义）；被筛选隐藏的行跳过（不可见）。
     * 单选模式下仅保留最后一行（Swing 单选语义：SINGLE_SELECTION 只保留 lead）。
     *
     * @param bridgeRows 桥行号数组；null 抛 IllegalArgumentException；空数组清空选择
     * @throws IllegalArgumentException 如果 bridgeRows 为 null
     * @throws IndexOutOfBoundsException 如果任一桥行号越界（与 {@link #setSelectedRow(int)} 同口径）
     */
    void setSelectedRows(int[] bridgeRows) {
        if (bridgeRows == null) throw new IllegalArgumentException("rows must not be null");
        for (int br : bridgeRows) {
            if (br < 0 || br >= bridge.getRowCount())
                throw new IndexOutOfBoundsException("row " + br);
        }
        table.clearSelection();
        for (int br : bridgeRows) {
            if (bridge.isExpandedRow(br)) continue;
            int vr = viewRowOfBridge(br);
            if (vr >= 0) table.addRowSelectionInterval(vr, vr);
        }
    }

    /** 判断桥行是否被选中（展开详情行恒 false）。 */
    boolean isRowSelected(int bridgeRow) {
        int vr = viewRowOfBridge(bridgeRow);
        return vr >= 0 && table.isRowSelected(vr);
    }

    /** 清空选择。 */
    void clearSelection() { table.clearSelection(); }

    /** 桥行 → 当前表格视图行；被筛选隐藏返回 -1。 */
    int viewRowOfBridge(int bridgeRow) {
        for (int vr = 0; vr < table.getRowCount(); vr++)
            if (table.convertRowIndexToModel(vr) == bridgeRow) return vr;
        return -1;
    }

    /** 可见行数（含展开详情行；筛选后口径）。 */
    int getVisibleRowCount() { return table.getRowCount(); }

    /**
     * 取单元格值（桥行号寻址；编辑覆盖层优先，其余走桥）。
     *
     * @param bridgeRow 桥行号
     * @param leafCol   叶子列索引
     * @return 单元格值
     */
    Object getValueAt(int bridgeRow, int leafCol) { return cellValueAt(bridgeRow, leafCol); }

    /**
     * 按列标题注入自定义 renderer（title 匹配 identifier 或 headerValue）。
     * <p>内核列由桥模型自动建出（{@code createDefaultColumnsFromModel}）：
     * headerValue = {@code AstTableColumn.title}，identifier 未显式设置（取值回落 headerValue），
     * 两口径均按列标题命中。冻结带的绘制走专用 {@code ElementCellRenderer}
     * （见 {@code paintFrozenBand}），不受本注入影响。
     *
     * @param title    列标题（AstTableColumn.title）
     * @param renderer 自定义 renderer；null 恢复默认
     * @throws IllegalArgumentException 如果 title 为 null 或未命中任何叶子列
     */
    void setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer) {
        if (title == null) throw new IllegalArgumentException("title cannot be null");
        java.util.Enumeration<TableColumn> cols = table.getColumnModel().getColumns();
        while (cols.hasMoreElements()) {
            TableColumn c = cols.nextElement();
            if (title.equals(c.getIdentifier()) || title.equals(c.getHeaderValue())) {
                c.setCellRenderer(renderer);
                table.repaint();
                return;
            }
        }
        throw new IllegalArgumentException("no column titled: " + title);
    }

    // --- 列可见性（V2-1 最小通道：TableColumn 移出/回插，数据不动）---

    /** 被隐藏列：叶子索引 → 移出的 TableColumn（保留对象与注入的 renderer，恢复即回）。 */
    private final java.util.Map<Integer, TableColumn> hiddenColumns =
            new java.util.LinkedHashMap<Integer, TableColumn>();

    /**
     * 叶子列可见性内核落点（门面 {@code AstTable.setColumnVisible} 转发）：
     * {@code false} 把该叶子列的 {@code TableColumn} 从视图列模型移出并暂存（表头/单元格
     * 即时消失，<b>数据模型与编辑覆盖层不动——数据不丢</b>）；{@code true} 暂存列按
     * <b>叶子序</b>回插（本库表格默认关闭列拖动重排，视图序=叶子序，回插位=视图中
     * 模型索引更小的可见列数）。重复隐藏/恢复幂等。移出/回插后重算表头首选宽并重排重绘。
     * <p>
     * 编辑会话前置条件（Wave4 B1）：本方法触发的 {@code JTable.columnRemoved/columnAdded}
     * 内自 {@code removeEditor}——进行中的编辑会被静默丢弃。收口由调用方（门面，唯一
     * 入口）在校验与幂等判定之后、调用本方法之前执行（{@link #closeEditSession(boolean)}
     * stop 优先）；新增内核直达调用点须同样先收口。
     *
     * @param leaf    叶子列索引（0..leafCount-1）
     * @param visible true 恢复可见；false 隐藏
     * @throws IllegalArgumentException leaf 越界
     */
    void setColumnVisible(int leaf, boolean visible) {
        if (leaf < 0 || leaf >= src.leafCount()) {
            throw new IllegalArgumentException("leaf column index " + leaf + " out of range 0.." + (src.leafCount() - 1));
        }
        TableColumnModel cm = table.getColumnModel();
        if (!visible) {
            if (hiddenColumns.containsKey(leaf)) return;          // 已隐藏：幂等
            for (int vc = 0; vc < table.getColumnCount(); vc++) {
                if (table.convertColumnIndexToModel(vc) == leaf) {
                    TableColumn tc = cm.getColumn(vc);
                    cm.removeColumn(tc);
                    hiddenColumns.put(leaf, tc);
                    afterColumnVisibilityChanged();
                    return;
                }
            }
            return;   // 视图列模型中未找到（防御：理论不可达——列模型与桥同源建出）
        }
        TableColumn tc = hiddenColumns.remove(leaf);
        if (tc == null) return;                                    // 本就可见：幂等
        cm.addColumn(tc);                                          // 先追加到尾
        int insertAt = 0;                                          // 再按叶子序移回应在位
        for (int vc = 0; vc < table.getColumnCount(); vc++) {
            if (table.convertColumnIndexToModel(vc) < leaf) insertAt++;
        }
        int last = table.getColumnCount() - 1;
        if (insertAt != last) cm.moveColumn(last, insertAt);
        afterColumnVisibilityChanged();
    }

    /** 叶子列是否可见（门面 isColumnVisible 读侧；未隐藏即 true）。 */
    boolean isLeafColumnVisible(int leaf) {
        return leaf >= 0 && leaf < src.leafCount() && !hiddenColumns.containsKey(leaf);
    }

    /** 可见性变更后的几何收尾：表头首选宽按可见列重算（无隐藏 = 既有 totalLeafWidth 口径）+ 重排重绘。 */
    private void afterColumnVisibilityChanged() {
        table.getTableHeader().setPreferredSize(
            new Dimension(Math.max(1, headerPrefWidth()), headerHeight()));
        revalidate();
        repaint();
    }

    /** 表头首选宽：无隐藏列 = 全叶子定义宽（既有口径逐位不变）；有隐藏列 = 可见 TableColumn 首选宽和。 */
    private int headerPrefWidth() {
        if (hiddenColumns.isEmpty()) return totalLeafWidth();
        TableColumnModel cm = table.getColumnModel();
        int w = 0;
        for (int i = 0; i < cm.getColumnCount(); i++) w += cm.getColumn(i).getPreferredWidth();
        return w;
    }

    /**
     * 设置编辑开关（2.0 默认开启；关闭后双击/F2 不再进入编辑、粘贴不写入）。
     * 编辑会话进行中关闭时取消当前编辑（取消不提交，半成品值不落覆盖层、不入撤销栈；
     * 与 Esc 取消同路径——复审 Minor3：统一走 {@link #closeEditSession(boolean)} 公共入口，
     * 附 removeEditor 兜底）。
     *
     * @param on true 允许编辑
     */
    void setEditingEnabled(boolean on) {
        this.editingEnabled = on;
        if (!on) closeEditSession(false);
    }

    /** 编辑开关当前值（门面 {@code isEditable} 读侧；默认 true）。 */
    boolean isEditingEnabled() { return editingEnabled; }

    /**
     * 斑马纹开关（门面 {@code AstTable.setStripe} 落点）。默认 true = 既有常开口径：
     * 奇数视图行 fillBase 淡底、偶数行 fillBlank 且画行底分隔线；false 关闭带状底色
     * （常规行统一 fillBlank，全部常规行底画分隔线——无带状对比后相邻行仍可分）。
     * 斑马按<b>视图行号</b>奇偶取底——排序/筛选/分页/展开变化后行色自动跟随当前视图
     * （重建即重绘，无额外状态）。行底取舍优先级不变：选中 &gt; 展开行 fillBase &gt;
     * 状态淡染 &gt; 斑马 fillBase &gt; fillBlank。
     *
     * @param on true 开启斑马纹（默认）；false 关闭
     */
    void setStripe(boolean on) {
        if (this.stripe == on) return;
        this.stripe = on;
        invalidateRowColorMemo();   // F08：斑马参与行底取舍，开关变更 memo 失效
        table.repaint();
    }

    /** 获取斑马纹开关（默认 true，见 {@link #setStripe(boolean)}）。 */
    boolean getStripe() { return stripe; }

    /**
     * 行 hover 高亮开关（门面 {@code AstTable.setHighlightOnHover} 落点）。默认 true =
     * 既有常开口径：鼠标所在视图行以 {@code hoverOverlay} 灰底叠加（fillBase 系 4% 偏移、
     * 对行底 90% 合成，评审中-7 口径；对选中/状态/斑马底均保持 10% 底色可辨）；
     * false 关闭叠加与 MOUSE_MOVED 追踪。
     * 优先级（javadoc 口径）：选中行底 &gt; hover 叠加 &gt; 斑马 &gt; 常规——hover
     * 对胜出底色做末态合成（选中行 hover 时 = hoverOverlay(selectedBg)）。
     *
     * @param on true 开启行 hover 高亮（默认）；false 关闭
     */
    void setHighlightOnHover(boolean on) {
        if (this.highlightOnHover == on) return;
        this.highlightOnHover = on;
        if (!on) hoverRow = -1;   // 关闭即摘除现挂 hover（消费点已门控，此处求语义干净）
        invalidateRowColorMemo();   // F08：hover 参与实效底/墨合成，开关变更 memo 失效
        table.repaint();
    }

    /** 获取行 hover 高亮开关（默认 true，见 {@link #setHighlightOnHover(boolean)}）。 */
    boolean getHighlightOnHover() { return highlightOnHover; }

    /** 设置单元格编辑提交监听。 */
    void setCellEditListener(CellEditListener l) { this.cellEditListener = l; }

    /** 设置粘贴聚合监听（编辑 V2；null 清除；重复设置覆盖——单监听不做多播）。 */
    void setPasteListener(AstTable.PasteListener l) { this.pasteListener = l; }

    /**
     * 清空编辑覆盖层并重绘。门面在整体替换数据（setRows/clearRows）后调用——
     * 覆盖层按 raw 行键控，数据整体替换后残留值会错挂到同号新行上
     * （与旧模型 expanded/spans 按 raw 行残留的怪癖同族，门面显式清理）。
     */
    void clearEditOverlay() {
        editOverlay.clear();
        dirtyRawRows.clear();   // P3：数据整体替换/批量提交/丢弃后脏标记随覆盖层清
        table.repaint();
    }

    // --- 编辑撤销/重做（undo 栈；门面 undo/redo/canUndo/canRedo 落点）---

    /**
     * 记录一个撤销单元：入撤销栈（超 {@link #UNDO_LIMIT} 丢最旧）并清空重做栈
     * （标准分叉语义——新编辑后既有重做分支失效）。空单元（键数为 0）不入栈、
     * 不清重做栈（无变化即无历史分叉）。
     */
    private void recordUndo(long[] keys, Object[] oldValues, Object[] newValues) {
        if (keys.length == 0) return;
        redoStack.clear();
        undoStack.addLast(new UndoUnit(keys, oldValues, newValues));
        while (undoStack.size() > UNDO_LIMIT) undoStack.removeFirst();
    }

    /**
     * 应用一个单元到编辑覆盖层（undo = 回写 oldValues，redo = 回写 newValues）。
     * 越界防御（幂等）：目标 raw 行或叶子列已越出当前模型（行被删除 / 列结构变更 /
     * 数据整体替换后残留单元）时<b>跳过该项</b>，其余项照常应用——撤销/重做在边界
     * 场景下降级为「尽力恢复」，不抛异常。
     * <p>回到原值即摘除（复审 P3 修复）：应用值等于模型原值时删除该格覆盖层条目
     * （编辑值与模型一致 = 未编辑），行内已无任何覆盖层条目时同步摘除脏标记——
     * commitDirtyRows 不再产生 old==new 的空通知。
     */
    private void applyUndoUnit(UndoUnit u, boolean undo) {
        int rawRows = src.rawRowCount(), leaves = src.leafCount();
        java.util.Set<Integer> touchedRaw = new java.util.HashSet<Integer>();
        for (int i = 0; i < u.keys.length; i++) {
            long key = u.keys[i];
            int raw = (int) (key >> 16), leaf = (int) (key & 0xFFFF);
            if (raw < 0 || raw >= rawRows || leaf < 0 || leaf >= leaves) continue;   // 越界项跳过
            Object applied = undo ? u.oldValues[i] : u.newValues[i];
            // A4 null 加固：单元值可为 null（程序化清编辑的 new = 模型原值可能为 null；编辑器
            // 提交路径 old 也可能为 null——模型原值 null 的格被编辑后 undo）。Objects.equals
            // 与「回到原值即摘除」语义一致（null == 模型 null → 无编辑）。
            if (java.util.Objects.equals(applied, src.getValueAtRaw(raw, leaf))) {
                editOverlay.remove(key);   // 回到模型原值 = 未编辑
            } else {
                editOverlay.put(key, applied);
                dirtyRawRows.add(raw);
            }
            touchedRaw.add(raw);
        }
        // 行内已无覆盖层条目 → 摘脏（同格回原值或全格回原值时）
        for (Integer raw : touchedRaw) {
            if (!dirtyRawRows.contains(raw)) continue;
            boolean anyOverlay = false;
            for (long k : editOverlay.keySet()) {
                if ((int) (k >> 16) == raw) { anyOverlay = true; break; }
            }
            if (!anyOverlay) dirtyRawRows.remove(raw);
        }
        table.revalidate();
        table.repaint();
    }

    /**
     * 撤销最近一个编辑单元（单格编辑或整次粘贴事务）：值回 oldValues，单元转入重做栈。
     * 空栈返回 false（无操作）。行/列越界的项跳过（见 {@link #applyUndoUnit}）。
     *
     * @return true 如果应用了一个单元
     */
    boolean undoEdit() {
        UndoUnit u = undoStack.pollLast();
        if (u == null) return false;
        applyUndoUnit(u, true);
        redoStack.addLast(u);
        return true;
    }

    /**
     * 重做最近撤销的编辑单元：值回 newValues，单元转回撤销栈。
     * 空栈返回 false（无操作）。行/列越界的项跳过（见 {@link #applyUndoUnit}）。
     *
     * @return true 如果应用了一个单元
     */
    boolean redoEdit() {
        UndoUnit u = redoStack.pollLast();
        if (u == null) return false;
        applyUndoUnit(u, false);
        undoStack.addLast(u);
        return true;
    }

    /** 是否存在可撤销单元（栈非空即 true；单元内项可能因越界全部跳过——见 applyUndoUnit）。 */
    boolean canUndoEdit() { return !undoStack.isEmpty(); }

    /** 是否存在可重做单元。 */
    boolean canRedoEdit() { return !redoStack.isEmpty(); }

    /** 撤销栈当前单元数（自检栈上限断言口）。 */
    int undoUnitCount() { return undoStack.size(); }

    /**
     * 清空撤销/重做栈（无重绘）。门面与 {@link #clearEditOverlay()} 同点接线
     * （setRows/clearRows/discardDirtyRows 三路径）——单元按 raw 行键控，数据整体替换后
     * 残留单元会错挂到同号新行；discardDirtyRows 下撤销单元与覆盖层同生共死（编辑停表
     * 即提交+入栈，无「未提交」中间态——丢弃后残留单元会经 undo 写回已丢弃的编辑）。
     * 批量提交（commitDirtyRows）<b>不清</b>：撤销仍可恢复/重做刚提交的编辑值。
     */
    void clearUndoHistory() {
        undoStack.clear();
        redoStack.clear();
    }

    // --- P3-T2 脏行标记与批量提交 ---

    /** 脏行集合（编辑覆盖层写入过的 raw 行；clearEditOverlay 清 = setRows/clearRows/批量提交/丢弃路径）。 */
    private final java.util.TreeSet<Integer> dirtyRawRows = new java.util.TreeSet<Integer>();
    /** 最近一次粘贴拒绝原因（门面 Toast 文本与自检断言口；null = 无拒绝）。 */
    String lastPasteRejection = null;

    /** raw 行是否脏（编辑覆盖层写入过）。 */
    boolean isRawRowDirty(int raw) { return dirtyRawRows.contains(raw); }

    /**
     * 批量提交脏行（门面 {@code commitDirtyRows} 落点）：遍历脏格（raw 行 × 覆盖格，
     * 按行/列升序）→ CellEditListener 通知（old = 模型原值、new = 编辑值）→
     * 清编辑覆盖层与脏标记（覆盖层 = 未提交编辑，spec §2.3）。
     *
     * <p><b>oldVal 口径</b>：old 恒取<b>模型原值</b>（bridge 口径，不读编辑覆盖层），
     * 与单格编辑事件 old = 覆盖层合成口径存在差异场景：同格二次编辑后提交（单格事件
     * old = 覆盖层合成值，本批量通知 old 仍 = 模型原值）；被筛选隐藏行 rawToBridge
     * 未命中时 old = null（new 仍为编辑值，照常通知）。</p>
     */
    void commitDirtyRows() {
        if (dirtyRawRows.isEmpty()) return;
        if (cellEditListener != null) {
            java.util.Map<Integer, Integer> rawToBridge = new HashMap<Integer, Integer>();
            for (int br = 0, n = bridge.getRowCount(); br < n; br++) {
                if (!bridge.isExpandedRow(br)) rawToBridge.put(bridge.rawRowOf(br), br);
            }
            java.util.List<Long> keys = new java.util.ArrayList<Long>(editOverlay.keySet());
            java.util.Collections.sort(keys);
            for (Long k : keys) {
                int raw = (int) (k >> 16), leaf = (int) (k & 0xFFFF);
                Integer br = rawToBridge.get(raw);
                Object old = br != null ? bridge.getValueAt(br, leaf) : null;
                cellEditListener.cellEdited(raw, leaf, old, editOverlay.get(k));
            }
        }
        clearEditOverlay();
    }

    // --- 主题/视口同步（门面 Task 3 装配用）---

    /**
     * 主题切换后的内核同步（门面 {@code onThemeUpdated} 调用）：
     * viewport 背景与表头底色在构造时只设一次，主题切换必须显式重置，
     * 否则滞留旧色（T2 审查强制项 2），最后整内核重绘。
     */
    void themeSync() {
        scroll.getViewport().setBackground(fillBlank());
        table.getTableHeader().setBackground(fillBase());
        invalidateRowColorMemo();   // F08：主题 token 变更，行级颜色 memo 失效
        revalidate();
        repaint();
    }

    /**
     * 切换内核滚动视口内容（门面空状态装配用：rows==0 时把视口内容换成空状态宿主）。
     *
     * @param c 新的视口内容组件
     */
    void setViewportView(Component c) { scroll.getViewport().setView(c); }

    /**
     * 获取当前滚动视口内容（门面空状态同步/断言用）。
     *
     * @return 当前视口内容组件
     */
    Component getViewportView() { return scroll.getViewport().getView(); }

    /**
     * 获取滚动视口当前背景色（门面四主题断言用：主题切换后不滞留旧色）。
     *
     * @return 视口背景色
     */
    Color scrollViewportBackground() { return scroll.getViewport().getBackground(); }

    // ===================== 列冻结（2.0 特性补齐 T3）=====================

    /**
     * 左侧冻结叶子列数：叶子列序中带 {@link AstTableColumn.Fixed#LEFT} 标记的
     * <b>最大连续前缀</b>（最小语义：与左缘被非冻结列隔开的冻结标记列按普通滚动列处理）。
     *
     * @return 左冻结叶子列数（0 = 无左冻结带）
     */
    int frozenLeftCount() {
        int n = 0;
        for (AstTableColumn c : src.getLeafColumns()) {
            if (c.fixed != AstTableColumn.Fixed.LEFT) break;
            n++;
        }
        return n;
    }

    /**
     * 右侧冻结叶子列数：叶子列序倒序中带 {@link AstTableColumn.Fixed#RIGHT} 标记的
     * <b>最大连续后缀</b>（口径同左）。
     *
     * @return 右冻结叶子列数（0 = 无右冻结带）
     */
    int frozenRightCount() {
        List<AstTableColumn> leaves = src.getLeafColumns();
        int n = 0;
        for (int i = leaves.size() - 1; i >= 0; i--) {
            if (leaves.get(i).fixed != AstTableColumn.Fixed.RIGHT) break;
            n++;
        }
        return n;
    }

    /** 是否有冻结列。覆盖绘制/命中重定向/滚动同步全部以此门控：无 Fixed 列时冻结路径整体旁路。 */
    boolean hasFrozen() { return frozenLeftCount() > 0 || frozenRightCount() > 0; }

    /** 左冻结带实际总宽（读 TableColumn 当前宽，随拖宽变化；拖宽不改变冻结集合）。 */
    int frozenLeftWidth() { return bandWidth(0, frozenLeftCount()); }

    /** 右冻结带实际总宽。 */
    int frozenRightWidth() {
        int n = frozenRightCount();
        return n == 0 ? 0 : bandWidth(table.getColumnCount() - n, table.getColumnCount());
    }

    /** TableColumn 当前宽求和（[from, to) 视图列）。 */
    private int bandWidth(int from, int to) {
        TableColumnModel cm = table.getColumnModel();
        int w = 0;
        for (int i = from; i < to; i++) w += cm.getColumn(i).getWidth();
        return w;
    }

    /** 全部叶子列当前实际总宽（底层列几何总宽）。 */
    private int totalColumnsWidth() {
        TableColumnModel cm = table.getColumnModel();
        int w = 0;
        for (int i = 0; i < cm.getColumnCount(); i++) w += cm.getColumn(i).getWidth();
        return w;
    }

    /**
     * 内核表头/表格<b>局部坐标 x → 底层列几何 x</b> 的平移增量（命中重定向核心）。
     * 事件坐标平移回底层几何后再派发给 UI 与监听器，选择/编辑/排序/拖宽的命中测试
     * 全部与无冻结同口径；视觉位置由冻结覆盖层保证。约定：左带内 视觉 x = 底层 x
     * （delta = -dx）；中带 delta = 0；右带按其底层位置反推。
     *
     * @param localX 表头或表格局部坐标 x
     * @return 平移增量（底层 x = localX + delta）
     */
    int underlyingDelta(int localX) {
        if (!hasFrozen() || localX < 0) return 0;
        Rectangle vis = table.getVisibleRect();
        int dx = vis.x, vw = vis.width;
        int visualX = localX - dx;                       // 视口相对 x
        int lw = frozenLeftWidth();
        if (lw > 0 && visualX < lw) return -dx;          // 左冻结带
        int rw = frozenRightWidth();
        if (rw > 0 && visualX >= vw - rw)                // 右冻结带
            return (totalColumnsWidth() - rw) - (dx + vw - rw);
        return 0;                                        // 中间滚动列
    }

    /**
     * 单元格<b>视觉矩形</b>（表局部坐标；冻结列移位到冻结带的视觉位置，滚动列与底层
     * 一致）。编辑器定位/提交重绘区域统一走本口径。
     *
     * @param viewRow 表格视图行
     * @param viewCol 表格视图列
     * @return 表局部坐标下的视觉矩形
     */
    Rectangle visualRect(int viewRow, int viewCol) {
        Rectangle r = table.getCellRect(viewRow, viewCol, false);
        if (!table.isFrozenViewColumn(viewCol)) return r;
        Rectangle vis = table.getVisibleRect();
        if (viewCol < frozenLeftCount())
            return new Rectangle(r.x + vis.x, r.y, r.width, r.height);
        int rw = frozenRightWidth();
        int bandX = vis.x + vis.width - rw;              // 右带起点（局部坐标）
        int rightStartX = totalColumnsWidth() - rw;      // 右带起点（底层坐标）
        return new Rectangle(bandX + (r.x - rightStartX), r.y, r.width, r.height);
    }

    /**
     * 冻结带横向滚动同步：冻结带视觉内容依赖滚动偏移，滚动条步进只重绘暴露区
     * （viewport blit），带内会滞留旧像素，故滚动时整表 + 表头重绘；编辑中的冻结
     * 单元格编辑器跟随视觉位置。以 {@link #hasFrozen()} 门控（无 Fixed 列空操作）。
     * P1 §1.2：展开详情起点锚定视口（视口左缘/左冻结右缘），横向 blit 会把详情墨迹
     * 随内容平移出位——可展开表格同样全量重绘联动（仅表体重绘即可，表头/编辑器跟随
     * 仍以冻结门控）。
     */
    private void installFrozenSync() {
        scroll.getHorizontalScrollBar().addAdjustmentListener(new AdjustmentListener() {
            @Override public void adjustmentValueChanged(AdjustmentEvent e) {
                if (!hasFrozen() && !expandable()) return;
                table.repaint();
                if (hasFrozen()) {
                    table.getTableHeader().repaint();
                    repositionFrozenEditor();
                }
            }
        });
    }

    /** 编辑冻结列时编辑器随横向滚动跟随视觉位置（视觉锚定不随内容滚动）。 */
    private void repositionFrozenEditor() {
        if (!table.isEditing()) return;
        int er = table.getEditingRow(), ec = table.getEditingColumn();
        if (er < 0 || ec < 0 || !table.isFrozenViewColumn(ec)) return;
        Component ed = table.getEditorComponent();
        if (ed != null) ed.setBounds(visualRect(er, ec));
    }

    /** 横向滚动到指定偏移（selfCheck 断言用）。 */
    void scrollHorizontalTo(int dx) { scroll.getHorizontalScrollBar().setValue(dx); }

    /** 当前横向滚动偏移（selfCheck 断言用）。 */
    int horizontalScroll() { return scroll.getHorizontalScrollBar().getValue(); }

    /**
     * 冻结/滚动带 1px 分隔线 token（WCAG 1.4.11 非文本 ≥3.0）：行文字墨向素行底
     * 轻度混色作基调，经 {@link ElementTheme#ensureContrast} 对 fillBlank 兜底推进，
     * 并以 assertContrast 断言对 fillBlank / fillBase 两类行底全部达标（四主题矩阵
     * 在 selfCheck 显式复核）。
     */
    Color freezeSeparator() {
        Color bg = fillBlank();
        Color ink = ElementTheme.composite(th().getTextPrimary(), bg);
        Color c = ElementTheme.lerp(ink, bg, 0.30f);
        c = ElementTheme.ensureContrast(c, bg, 3.0f);
        ElementTheme.assertContrast(c, bg, "AstTableCore 冻结分隔线 vs fillBlank", 3.0f);
        ElementTheme.assertContrast(c, fillBase(), "AstTableCore 冻结分隔线 vs fillBase", 3.0f);
        return c;
    }


    // --- 排序（控制器裁定：走 src.sort）---

    /**
     * 结构变更前收口进行中的单元格编辑会话——core 侧公共包私有入口（Wave2 A1 抽出，
     * 门面 {@code AstTable.closeEditSession} 委托本方法，两侧共用同一实现）。排序在模型侧、
     * 内核 RowSorter 恒无排序键，无列筛选时 JDK8 {@code DefaultRowSorter.sort()} 早退不发
     * SORTED 事件——JTable 不重定位也不取消编辑器，编辑器仍绑旧视图行号，事后提交串到
     * 同号新行（有列筛选时 JTable 按桥行号重定位，删行后同号桥行亦已换人）。
     * {@code commit=true}：stop 优先（按当前正确 raw 提交），被拒（NUMBER 非法输入等）则
     * cancel；{@code commit=false}：直接 cancel。编辑器不让出控制权时强制 removeEditor
     * （JDK {@code JTable.restoreSortingEditingRow} 同款兜底）。
     * editingStopped 再入守卫（T1 评审 I1）：CellEditListener 回调内触发结构变更入口时
     * （setValueAt 先于 removeEditor——isEditing 仍 true）见 {@code stoppingEdit} 标志即
     * return（提交已落、removeEditor 紧随；再 stop 即重复提交 + 无限递归）。
     *
     * @param commit true 先尝试提交（removeRows/setSort/setPage/setPageSize/setFilter/clearFilter/
     *                展开箭头两路/拖拽重排/门面 addRow·addRows 路径/门面 setColumnVisible 列结构
     *                变更——Wave4 B1）；false 只取消（setRows/clearRows/
     *                setEditable(false) 关编辑）
     */
    void closeEditSession(boolean commit) {
        if (!table.isEditing()) return;
        if (table.stoppingEdit) return;   // T1 评审 I1：editingStopped 置位窗口内早退（提交已落，removeEditor 紧随）
        javax.swing.table.TableCellEditor ed = table.getCellEditor();
        if (commit && ed.stopCellEditing()) return;
        ed.cancelCellEditing();
        if (table.isEditing()) table.removeEditor();
    }

    /**
     * 按叶子列排序（表头点击循环的落点；门面 setSort 委托本方法）。
     * 走 {@code src.sort} + 桥 {@code syncFromSource}；切换排序清空选择（旧语义）。
     * 进行中的单元格编辑先收口（stop 优先提交落原 raw 行、随换位保持；Wave2 A1——
     * 表头点击的内核直达路径自此同门面一致收口）。leafCol 界校验前置（Wave3 ① 1.4：
     * 原校验在 {@code src.sort} 内——收口之后，非法调用会先提交再抛；现与 setFilter 先例
     * 对齐，先校验后收口——越界不动编辑会话）。
     *
     * @param leafCol 叶子列索引
     * @param dir     排序方向，不能为 null
     * @throws IllegalArgumentException 如果 dir 为 null
     * @throws IndexOutOfBoundsException 如果 leafCol 越界
     */
    void setSort(int leafCol, AstTableModel.SortDir dir) {
        if (dir == null) throw new IllegalArgumentException("dir must not be null");
        if (leafCol < 0 || leafCol >= src.leafCount())   // Wave3 ① 1.4：先校验（消息同 src.sort 旧口径）
            throw new IndexOutOfBoundsException("leafCol " + leafCol);
        closeEditSession(true);   // Wave2 A1：表头点击路径收口（门面 setSort 经此汇入单点收口——
                                  // 755d549 起门面侧无独立关闭）；stop 优先按正确 raw 提交
        src.sort(leafCol, dir);
        sortApplyCount++;
        refresh();
        hoverRow = -1;   // M2-2：显式保持「结构变更即重置 hover」不变式（refresh 已重置，防将来改道）
        table.clearSelection();
        if (table.getTableHeader() != null) table.getTableHeader().repaint();
    }

    /** 经 {@link #setSort} 应用的排序次数（门面 selfCheck 用，口径同旧 sortApplyCount）。 */
    int sortApplyCount = 0;

    // --- 过滤（RowFilter 列过滤，filterQueries 语义）---

    /**
     * 按叶子列文本子串筛选；空查询清空该列条件；多列 AND。
     * 展开详情行跟随其数据行（数据行被滤掉则展开行同隐）。
     * 进行中的单元格编辑先收口（stop 优先提交落原 raw——过滤可能滤隐藏被编辑行，先提交
     * 保数据不丢；Wave2 复审 I1——表头漏斗弹层确定/清除走本内核直达路径，收口在此覆盖）。
     *
     * @param leafCol 叶子列索引
     * @param query   筛选文本；null 或空 = 清除该列条件
     * @throws IndexOutOfBoundsException 如果 leafCol 越界
     */
    void setFilter(int leafCol, String query) {
        if (leafCol < 0 || leafCol >= bridge.getColumnCount())
            throw new IndexOutOfBoundsException("leafCol " + leafCol);
        closeEditSession(true);   // 复审 I1：先校验后收口（越界不动编辑会话，removeRows 先例）
        if (query == null || query.isEmpty()) filterQueries.remove(leafCol);
        else filterQueries.put(leafCol, query);
        applyFilter();
        revalidate();
        repaint();
    }

    /**
     * 清除全部筛选条件。进行中的单元格编辑先收口（复审 I1：同 {@link #setFilter(int, String)}
     * ——解除过滤重建视图前先提交，数据不丢）。
     */
    void clearFilter() {
        closeEditSession(true);   // 复审 I1：同 setFilter——先收口再解除过滤
        filterQueries.clear();
        applyFilter();
        revalidate();
        repaint();
    }

    /** 是否有筛选条件生效。 */
    boolean isFilterActive() { return !filterQueries.isEmpty(); }

    /**
     * 该列当前筛选 query（无筛选返回 null；P1-C③ 漏斗状态渲染与业务状态展示用）。
     *
     * @param leafCol 叶子列索引
     * @return 该列筛选文本；无该列条件返回 null
     */
    public String getColumnFilter(int leafCol) {
        return filterQueries.get(leafCol);
    }

    /** 当前打开的列筛选面板（P1-C③ 表头漏斗入口）；null = 未打开。内核 selfCheck 断言用。 */
    AstPopover filterPopover;
    /** 面板内输入框（预填当前 query）；面板未打开为 null。内核 selfCheck 驱动面板行为用。 */
    AstInput filterInput;

    /**
     * 打开列筛选面板（P1-C③）：AstPopover(BELOW) + AstInput（预填当前 query，placeholder
     * 「包含…」）+ 确定（primary）/清除（default）按钮行。
     *
     * <p>行为契约（spec §3）：① 输入预填 {@code filterQueries.get(leaf)}（无则空串），
     * 打开即聚焦并全选；② 确定 = {@code setFilter(leaf, 输入文本)}（空文本 = 清除，内核
     * 既有语义）并关闭；③ 清除 = {@code setFilter(leaf, null)} 并关闭；ENTER 等价确定
     * （真实按键经 AWT 焦点冒泡自内层 field 到 AstInput 容器监听）；④ 面板宿主 = 表头该列
     * 漏斗图标位，方向 DOWN（{@link AnimatedPopup.Direction#BELOW}），关闭后表头重绘
     * （漏斗双色态更新）。</p>
     *
     * <p>装配说明（Ruling-1，按 AstPopover 实际 API）：AstPopover 以自身组件边界为弹层锚点，
     * 故把面板实例以 <b>零尺寸</b>锚点挂到表头、定位在漏斗图标中心——0×0 组件不绘制、
     * 不拦截任何鼠标事件（表头排序/拖宽路径零侵入），弹层定位仅取其屏幕坐标（水平居中于
     * 图标、垂直 BELOW）；AstPopover 有直接关闭 API {@code hidePopover()}，配合本方法摘锚。
     * 面板外部点击由 AnimatedPopup 内置 AWT dismiss 收层（open=false），残挂的零尺寸锚点
     * 待下次漏斗命中经 {@link #closeFilterPopover()} 幂等清除。键盘直达漏斗不做（V1，
     * API 为无障碍路径，spec §6）。</p>
     *
     * @param viewCol    表格视图列
     * @param headerRect 该列表头矩形（表头坐标系）
     */
    private void openFilterPopover(int viewCol, java.awt.Rectangle headerRect) {
        final int leaf = table.convertColumnIndexToModel(viewCol);
        closeFilterPopover();   // 幂等：先收旧面板（含外部 dismiss 后的残挂零尺寸锚点）
        final AstInput input = new AstInput(AstMessages.get("table.filter.contains"));
        String cur = filterQueries.get(leaf);
        input.setText(cur == null ? "" : cur);   // ① 预填当前 query
        final AstButton ok = new AstButton(AstMessages.get("messagebox.button.ok"), AstButton.Type.PRIMARY, false);
        final AstButton clear = new AstButton(AstMessages.get("table.filter.clear"), AstButton.Type.DEFAULT, false);
        Runnable commit = new Runnable() { public void run() {
            setFilter(leaf, input.getText());   // ② 空文本 = 清除该列条件（内核既有语义）
            closeFilterPopover();
        }};
        ok.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            commit.run();
        }});
        // ③ ENTER = 确定：绑定挂在 AstInput 容器的 WHEN_ANCESTOR_OF_FOCUSED_COMPONENT——
        // 焦点宿主是内层 field，JComponent 按键绑定沿祖先链解析到本绑定（真实按键路径）；
        // A1 后口径：内层 notify-field-accept 仅在真有人听时启用（AstInput 外层回车提交监听或直挂
        // 字段监听），本处两者皆不注册 → 恒禁用 → 不截停本绑定
        input.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "filterCommit");
        input.getActionMap().put("filterCommit", new javax.swing.AbstractAction() {
            /**
             * 过滤弹层 ENTER 提交动作：执行 commit（应用过滤并关闭弹层）。
             *
             * @param e 动作事件（未使用）
             */
            public void actionPerformed(java.awt.event.ActionEvent e) { commit.run(); }
        });
        clear.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
            setFilter(leaf, null);
            closeFilterPopover();
        }});
        JPanel body = new JPanel(new java.awt.BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(input, java.awt.BorderLayout.CENTER);
        JPanel btns = new JPanel(new java.awt.GridLayout(1, 2, 8, 0));
        btns.setOpaque(false);
        btns.add(clear);
        btns.add(ok);
        body.add(btns, java.awt.BorderLayout.SOUTH);
        final AstPopover pop = new AstPopover(AstMessages.get("table.filter.title"), body, AnimatedPopup.Direction.BELOW);
        JTableHeader h = table.getTableHeader();
        h.add(pop);
        // 零尺寸锚点定位于漏斗图标中心（x = w−30+6, 叶子行带内图标垂直中点）。
        // 冻结列：命中经 T3 平移取的是底层坐标，锚点须换算回覆盖层的视觉带位（同 visualRect 口径），
        // 否则弹层挂到视口外的滚动位置。
        java.awt.Rectangle vis7 = table.getVisibleRect();
        int anchorX = headerRect.x + headerRect.width - 24;
        if (hasFrozen() && table.isFrozenViewColumn(viewCol)) {
            if (viewCol < frozenLeftCount()) {
                anchorX = headerRect.x + vis7.x + headerRect.width - 24;          // 左带视觉位
            } else {
                int bandX = vis7.x + vis7.width - frozenRightWidth();
                int rightStartX = totalColumnsWidth() - frozenRightWidth();
                anchorX = bandX + (headerRect.x - rightStartX) + headerRect.width - 24;   // 右带视觉位
            }
        }
        pop.setBounds(anchorX,
            groupRowHeight() + (headerRect.height - groupRowHeight() - 12) / 2 + 6, 0, 0);
        filterPopover = pop;
        filterInput = input;
        pop.showPopover();   // ④ 弹层挂宿主窗口 layered pane，锚点矩形 BELOW（DOWN）
        // ① 打开即聚焦并全选：AstInput 未公开内层 field 入口，按布局遍历取其 JTextComponent 子件
        for (Component c : input.getComponents()) {
            if (c instanceof JTextComponent) {
                c.requestFocusInWindow();
                ((JTextComponent) c).selectAll();
                break;
            }
        }
    }

    /**
     * 关闭并摘除筛选面板（幂等）；表头重绘使漏斗双色态立即反映最新 query。
     * <p><b>锚点移除推迟到淡出完成</b>（2026-11-28 用户实测缺陷修复）：弹层关闭是 220ms 淡出，
     * 摘壳发生在完成回调。原实现启动淡出的同时把 0×0 锚点从表头移除——锚点 removeNotify 触发
     * 核心侧「宿主树拆除」守卫，淡出被停、摘壳回调被取消，弹层壳连同全强度阴影贴图残留在原地
     * （用户所见：关闭后遗留一个半透明黑色框）。改经 {@code hidePopover(afterHidden)} 把锚点
     * 摘除与表头重绘移入完成回调。</p>
     */
    void closeFilterPopover() {
        final AstPopover pop = filterPopover;
        if (pop == null) return;
        filterPopover = null;
        filterInput = null;
        pop.hidePopover(new Runnable() {
            @Override public void run() {
                Container p = pop.getParent();
                if (p != null) {
                    p.remove(pop);
                    p.repaint();   // 关闭后表头重绘（漏斗态更新）
                }
            }
        });
    }

    /** 自检辅助：筛选锚点（0×0 AstPopover）仍挂在表头的数量（0 = 已摘除）。 */
    int filterPopoverAnchorParentCount() {
        int n = 0;
        for (Component c : table.getTableHeader().getComponents()) if (c instanceof AstPopover) n++;
        return n;
    }

    /** 自检辅助：递归统计容器子树内的 AnimatedPopup 实例数（残留黑框断言用）。 */
    private static void countAnimatedPopups(Container c, int[] out) {
        for (Component k : c.getComponents()) {
            if (k instanceof org.swelement.core.AnimatedPopup) out[0]++;
            if (k instanceof Container) countAnimatedPopups((Container) k, out);
        }
    }

    private void applyFilter() {
        sorter.setRowFilter(buildRowFilter());
        applyRowHeights();
        hoverRow = -1;   // M2-2：过滤改变可见行集，重置 hover（本方法不经 refresh）
        invalidateRowColorMemo();   // F08：过滤改行→raw 映射（本方法不经 refresh，需自失效）
        table.clearSelection();   // 旧 setFilter → model.filter → rebuildView 清空选择
        table.repaint();
    }

    /** 构造列过滤 RowFilter（多列 AND；展开详情行并入其数据行判定）。 */
    private RowFilter<AstTableBridgeModel, Integer> buildRowFilter() {
        if (filterQueries.isEmpty()) return null;
        final Map<Integer, String> qs = new HashMap<Integer, String>(filterQueries);
        return new RowFilter<AstTableBridgeModel, Integer>() {
            @Override public boolean include(Entry<? extends AstTableBridgeModel, ? extends Integer> entry) {
                int row = entry.getIdentifier();
                if (bridge.isExpandedRow(row)) return match(row - 1);   // 展开行紧随其数据行
                return match(row);
            }
            private boolean match(int row) {
                if (row < 0 || row >= bridge.getRowCount()) return false;
                for (Map.Entry<Integer, String> q : qs.entrySet()) {
                    if (!String.valueOf(cellValueAt(row, q.getKey())).contains(q.getValue())) return false;
                }
                return true;
            }
        };
    }

    // --- 展开 ---

    /**
     * 设置展开行文本渲染函数（等价旧 setRowExpandText；按 raw 行）。
     *
     * @param fn 展开文本函数，不能为 null
     * @throws IllegalArgumentException 如果 fn 为 null
     */
    void setRowExpandText(Function<Integer, String> fn) {
        if (fn == null) throw new IllegalArgumentException("fn must not be null");
        this.expandTextFn = fn;
        this.expandRenderer = null;
        bridge.setExpandText(fn);
        refresh();
    }

    /**
     * 设置展开行组件渲染函数（优先于文本；等价旧 setRowExpandRenderer）。
     *
     * @param fn 展开组件函数，不能为 null
     * @throws IllegalArgumentException 如果 fn 为 null
     */
    @SuppressWarnings("unchecked")
    void setRowExpandRenderer(Function<Integer, ? extends JComponent> fn) {
        if (fn == null) throw new IllegalArgumentException("fn must not be null");
        this.expandRenderer = (Function<Integer, JComponent>) fn;
        this.expandTextFn = null;
        bridge.setExpandText(null);
        refresh();
    }

    /**
     * 是否配置了展开内容（决定第一列行首 chevron 显示）。
     * 树模式互斥让位（spec §5，V1 裁定）：树 chevron 占据列 0 按钮位，C7 详情展开
     * 在树模式下不渲染不命中（API 不删除）；平表语义逐值不变。
     */
    boolean expandable() { return !src.isTreeMode() && (expandTextFn != null || expandRenderer != null); }

    /**
     * 切换指定表格视图行的展开状态。
     * 进行中的单元格编辑先收口（Wave3 ①：展开插详情行会置换其后的视图行号——stop 优先提交
     * 按当前正确 raw 落格、随详情行插入保持；提交被拒则 cancel）。chevron 点击在
     * {@code MOUSE_PRESSED} 管线被吞（BasicTableUI 不可达），编辑会话不经 UI 收口——体首补口。
     */
    void toggleExpandedAtViewRow(int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return;
        int mr = table.convertRowIndexToModel(viewRow);
        if (mr < 0 || bridge.isExpandedRow(mr)) return;
        closeEditSession(true);   // Wave3 ①：先校验（无效行/详情行 no-op 不动编辑会话）后收口
        src.toggleExpanded(bridge.rawRowOf(mr));
        refresh();
    }

    /**
     * 树形命中（spec §3.2）：列 0 的 {@code [depth×TREE_INDENT, +EXPAND_BTN_W)} 命中带
     * 且该行 hasChildren。树模式判定优先于 C7（互斥 §5）——树模式下 {@link #expandable()}
     * 恒 false，C7 指示带天然失活，本判定在既有 MOUSE_PRESSED 管线同位分流。
     */
    boolean hitTreeExpandIndicator(int viewRow, Point p) {
        if (!src.isTreeMode() || viewRow < 0 || viewRow >= table.getRowCount()) return false;
        int mr = table.convertRowIndexToModel(viewRow);
        if (mr < 0 || bridge.isExpandedRow(mr)) return false;
        int raw = bridge.rawRowOf(mr);
        if (!src.hasChildren(raw)) return false;
        Rectangle r = table.getCellRect(viewRow, 0, false);
        int bx = src.depthOf(raw) * TREE_INDENT;
        return p.x >= r.x + bx && p.x < r.x + bx + EXPAND_BTN_W;
    }

    /** 切换指定表格视图行的树形展开状态（写 {@code treeExpanded}，与 C7 集合无涉）。
     *  收展重建视图后恢复焦点行（父行视图位次稳定：子层插拔在其后）——鼠标 chevron 点击
     *  与键盘 RIGHT/LEFT 共用本方法，选择语义一致（审查 Minor ③：点击不清选中）。
     *  进行中的单元格编辑先收口（Wave3 ①：子层插拔置换其后的视图行号——stop 优先提交
     *  按当前正确 raw 落格、随展开保持；提交被拒则 cancel）。 */
    void toggleTreeExpandedAtViewRow(int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return;
        int mr = table.convertRowIndexToModel(viewRow);
        if (mr < 0 || bridge.isExpandedRow(mr)) return;
        closeEditSession(true);   // Wave3 ①：先校验（无效行/详情行 no-op 不动编辑会话）后收口
        src.toggleTreeExpanded(bridge.rawRowOf(mr));
        refresh();
        if (viewRow < table.getRowCount()) setSelectedRow(viewRow);
    }

    // --- 行拖拽排序（AntD Table drag-sort 对齐；手势判定/视觉/落位/取消）---

    /**
     * 拖拽排序开关（门面 {@code AstTable.setDragSortable} 落点）。默认 false = 手势路径整体
     * 旁路（按下候选不记录、拖动直过 BasicTableUI，渲染与交互零变化）。开启后：普通左键按住
     * 数据行移动超过 {@link #DRAG_START_THRESHOLD_PX} 进入拖拽（MOVE 光标 + 被拖行淡染 +
     * 插入指示线），松开落位（{@link AstTableModel#moveRow} 重排 + {@code RowDragCallback}
     * 回调），Esc 取消还原。排序/筛选激活或树模式下手势不可用（可用性在按下时实时判定，
     * 开关不被开启后的状态变化破坏）。
     *
     * @param on true 开启行拖拽排序
     */
    void setDragSortable(boolean on) {
        this.dragSortable = on;
        if (!on) cancelDragSort();
    }

    /** 获取拖拽排序开关（默认 false）。 */
    boolean isDragSortable() { return dragSortable; }

    /** 设置行拖拽完成回调（单监听；门面注册多播桥，null 清除）。 */
    void setRowDragCallback(AstTable.RowDragListener l) { this.rowDragCallback = l; }

    /**
     * 拖拽手势可用性（按下时实时判定）：开关开启 + 平表 + 无排序 + 无筛选（内核列筛与
     * 模型行筛双路）——排序/筛选激活时 viewRow↔rawRow 映射不连续，行重排无意义。
     *
     * @return true 如果当前可开始拖拽手势
     */
    private boolean dragSortAvailable() {
        return dragSortable && !src.isTreeMode()
            && src.getSortLeaf() < 0 && !src.getFilterActive() && !isFilterActive();
    }

    /**
     * 按下候选记录（{@code CoreTable.processMouseEvent} 的 PRESSED 分支落点；row 为表格
     * 视图行）。仅普通左键、无修饰键、单击（count 1）、命中数据行且拖拽可用时记录；
     * 展开详情行/展开指示区/树形指示区的按下已在其上游早退（不达此处）。
     *
     * @param viewRow 按下命中的表格视图行；-1 = 行区域外（清理候选）
     * @param e       按下事件
     */
    void recordDragPressCandidate(int viewRow, MouseEvent e) {
        dragPressBridge = -1;
        if (!dragSortAvailable()) return;
        if (viewRow < 0 || viewRow >= table.getRowCount()) return;
        if (!SwingUtilities.isLeftMouseButton(e) || e.isPopupTrigger()) return;
        if (e.getClickCount() != 1) return;   // 双击（编辑启动）不进拖拽
        if ((e.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK
                | InputEvent.ALT_DOWN_MASK | InputEvent.META_DOWN_MASK)) != 0) return;   // 修饰键 = 多选语义
        int br = table.convertRowIndexToModel(viewRow);
        if (br < 0 || bridge.isExpandedRow(br)) return;
        dragPressBridge = br;
        dragPressX = e.getX();
        dragPressY = e.getY();
    }

    /**
     * 拖动更新（{@code CoreTable.processMouseMotionEvent} 的 DRAGGED 接管落点）：
     * 位移超过阈值升级为拖拽（锁定被拖行 + MOVE 光标 + 挂 ESC 监听）；激活期间按指针 y
     * 更新插入间隙并重绘。阈值前无视觉（普通点击不受干扰）。
     *
     * @param e 拖动事件
     */
    void updateDragSortGesture(MouseEvent e) {
        if (dragPressBridge < 0) return;
        if (!dragActive) {
            int dx = e.getX() - dragPressX, dy = e.getY() - dragPressY;
            if (dx * dx + dy * dy <= DRAG_START_THRESHOLD_PX * DRAG_START_THRESHOLD_PX) return;
            // 升级为拖拽：重校验候选行仍有效（防御结构变化窗口）
            if (dragPressBridge >= bridge.getRowCount() || bridge.isExpandedRow(dragPressBridge)) {
                dragPressBridge = -1;
                return;
            }
            dragActive = true;
            dragFromBridge = dragPressBridge;
            dragFromRaw = bridge.rawRowOf(dragFromBridge);
            dragGapData = dataOrdinalOfBridge(dragFromBridge);   // 指示线先落原位
            table.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            Toolkit tk = Toolkit.getDefaultToolkit();
            tk.removeAWTEventListener(dragEscListener);   // 幂等重挂（AstGantt 同式）
            tk.addAWTEventListener(dragEscListener, AWTEvent.KEY_EVENT_MASK);
        }
        dragGapData = dragGapAtY(e.getY());
        table.repaint();
    }

    /**
     * 鼠标 y → 插入间隙（可见数据行序 0..可见数据行数）：过半即越行。
     * 展开详情行<b>不可作为拖拽目标</b>（跳过）——其区域归属「其数据行之后」的间隙
     * （详情块随其数据行整体移动，插入线落在详情块与下一数据行之间）。
     *
     * @param y 表格局部坐标 y
     * @return 插入间隙（可见数据行序）
     */
    private int dragGapAtY(int y) {
        int gap = 0;
        for (int vr = 0, n = table.getRowCount(); vr < n; vr++) {
            int mr = table.convertRowIndexToModel(vr);
            if (bridge.isExpandedRow(mr)) continue;
            Rectangle r = table.getCellRect(vr, 0, false);
            if (y < r.y + r.height / 2) return gap;
            gap++;
        }
        return gap;
    }

    /** 桥行的可见数据行序（其之前可见数据行个数；展开详情行不计）。 */
    private int dataOrdinalOfBridge(int bridgeRow) {
        int d = 0;
        for (int br = 0; br < bridgeRow && br < bridge.getRowCount(); br++)
            if (!bridge.isExpandedRow(br)) d++;
        return d;
    }

    /**
     * 拖拽松开落位（{@code CoreTable.processMouseEvent} 的 RELEASED 接管落点）：
     * 目标有效（≠原位）→ {@link #moveRowForDrag} 重排 + 回调；原位/无效 → 取消语义
     * （不写模型、不回调，与 ESC 同收尾）。
     */
    void finishDragSort() {
        if (!dragActive) { dragPressBridge = -1; return; }
        int fromRaw = dragFromRaw;
        int gap = dragGapData;
        endDragSortState(true);   // 先清态（回调里状态干净，紧随 CLICKED 被吞）
        Integer toRaw = dropTargetRaw(fromRaw, gap);
        if (toRaw == null || toRaw.intValue() == fromRaw) return;   // 原位：不重排不回调
        moveRowForDrag(fromRaw, toRaw.intValue());
        if (rowDragCallback != null) rowDragCallback.onRowDragged(fromRaw, toRaw.intValue());
    }

    /**
     * 插入间隙 → 目标 raw 位（{@code DefaultTableModel.moveRow} 坐标系：先移除 from 再
     * 在 to 插入）。落位计算基于「无排序无筛选 = 可见数据行序 == raw 升序」的手势前置
     * （{@link #dragSortAvailable()}）。间隙为<b>全量</b>可见数据行序（含被拖行，
     * 0..可见数据行数），换算到「其余行序列」的插入位后再映射 raw。
     *
     * @param fromRaw 被拖行 raw 索引
     * @param gap     插入间隙（可见数据行序，含被拖行）
     * @return 目标 raw 位；间隙越界返回 null
     */
    private Integer dropTargetRaw(int fromRaw, int gap) {
        java.util.List<Integer> others = new java.util.ArrayList<Integer>();
        int fromOrdinal = -1, seen = 0;
        for (int br = 0, m = bridge.getRowCount(); br < m; br++) {
            if (bridge.isExpandedRow(br)) continue;
            int raw = bridge.rawRowOf(br);
            if (raw == fromRaw) fromOrdinal = seen;
            else others.add(Integer.valueOf(raw));
            seen++;
        }
        if (fromOrdinal < 0 || gap < 0 || gap > seen) return null;
        int p = gap > fromOrdinal ? gap - 1 : gap;   // 全量间隙 → 其余行序列插入位
        if (others.isEmpty()) return Integer.valueOf(fromRaw);   // 单行：恒原位
        if (p == others.size()) return Integer.valueOf(src.rawRowCount() - 1);   // 末位
        int rawAfter = others.get(p);   // 插到该行之前（换算移除 from 后的坐标）
        return Integer.valueOf(rawAfter > fromRaw ? rawAfter - 1 : rawAfter);
    }

    /**
     * 行重排执行：{@link AstTableModel#moveRow}（数据 + 模型侧 raw 键控状态随行移动，
     * 视图重建清空选择）→ 内核 raw 键控状态重排（编辑覆盖层/脏行/撤销栈 + 色层四层，
     * {@link #remapKernelStateForRemoval} 置换映射）→ 桥行级轻量通知
     * （fireTableRowsUpdated——非结构变更，列宽不重算）→ 重选被拖行（AntD 口径）。
     *
     * @param fromRaw 被拖行 raw 索引
     * @param toRaw   目标 raw 位
     */
    private void moveRowForDrag(int fromRaw, int toRaw) {
        closeEditSession(true);   // Wave3 ①：拖拽落位是结构变更（视图行随平移换人）——stop 优先
                                  // （提交按当前 raw 落格，随后经下方 remapKernelStateForRemoval 随
                                  // 行平移到新 raw，同 removeRows 论证）；stop 被拒（NUMBER 非法输入
                                  // ——press 期 BasicTableUI 的 stop 已被拒、手势候选先于 UI 记录仍
                                  // 激活）则 cancel 兜底
        src.moveRow(fromRaw, toRaw);
        // 批次A② 2.3：改调泛化 remap（自建置换映射传入，替换拖拽专用 remapKernelRawState）。
        // rawMoveMap 是纯置换（无 -1 哨兵）→ 删行语义的丢弃分支不可达，对编辑覆盖层/脏行/
        // 撤销重做栈与旧专用版逐位等价；moveRow 只重排不改行数（键空间不变），满足
        // 「n = 键空间行数」契约。顺带修复：色层四层（格/行底色与墨色）自此随拖拽平移
        // ——着色随行走（状态属于行业务记录的既有口径，此前拖拽不动色层是覆盖面缺口）。
        int n = src.rawRowCount();
        remapKernelStateForRemoval(AstTableModel.rawMoveMap(fromRaw, toRaw, n), n);
        bridge.syncRowsMoved();   // 行级 UPDATE 事件：JTable 保留列结构（列宽不重算）
        applyRowHeights();
        rescanSpans();
        hoverRow = -1;
        invalidateRowColorMemo();   // 行→raw 映射随重排变化，行级颜色 memo 失效
        revalidate();
        repaint();
        int br = bridgeRowOfRaw(toRaw);   // 被拖行保持选中（AntD 口径；选择已被模型重建清空）
        if (br >= 0) setSelectedRow(br);
    }

    /**
     * 内核 raw 键控状态随行结构手术的泛化重排（A4 删行引入；批次A② 2.3 起拖拽重排同用，
     * 拖拽专用版已删）。两种映射共用一套语义：映射后 raw &lt; 0（删行 -1 哨兵）的条目
     * <b>摘除</b>（被删行的业务状态随行消失；{@link AstTableModel#rawMoveMap} 的置换映射
     * 无 -1 → 拖拽下丢弃分支不可达，行为与重排等价）；覆盖面为编辑覆盖层
     * （{@link #editOverlay}）、脏行集合（{@link #dirtyRawRows}）、撤销/重做栈与格/行底色
     * 墨色四层（{@link #cellBgOverlay}/{@link #rowBgOverlay}/{@link #cellFgOverlay}/
     * {@link #rowFgOverlay}）——色层自此随拖拽平移（着色随行走）。越界键（raw ≥ n）原样
     * 保留、不平移不摘除（防御口径），可达性分层如实：编辑覆盖层/脏行/撤销重做栈——写入口均
     * 界内校验、setRows/clearRows 整清，正常路径不可达；格/行底色与墨色四层——门面 setter
     * 只校验叶子列、<b>不校验行界</b>，且 setRows/clearRows（{@link #clearEditOverlay}）
     * <b>不清色层</b>，越界写入与行数缩减后的残留键均<b>可达</b>（保留即与整换数据后的
     * 既有残留口径一致；行数回涨后重新落到同号行——色层生命周期归调用方，行结构手术不代清）。
     *
     * <p>时序契约：{@code n} 与 {@code map} 同键空间（删行 = 删除前行数、在模型 raw 拼接
     * <b>之前</b>调用；拖拽 = 当前行数，moveRow 只重排不改行数、拼接前后行数恒等）；
     * 撤销/重做单元任一键命中被删行 → <b>整组丢弃</b>（A4 裁定：残留单元会经 undo 把
     * 已删行的编辑写回到错挂的同号新行）。</p>
     *
     * @param map old raw → new raw（删除位 -1；{@link AstTableModel#rawRemoveMap} 或
     *            置换版 {@link AstTableModel#rawMoveMap}）
     * @param n   键空间行数
     */
    void remapKernelStateForRemoval(int[] map, int n) {
        if (!editOverlay.isEmpty()) {
            Map<Long, Object> out = new HashMap<Long, Object>(editOverlay.size());
            for (Map.Entry<Long, Object> en : editOverlay.entrySet()) {
                int raw = (int) (en.getKey() >> 16);
                if (raw >= 0 && raw < n && map[raw] < 0) continue;   // 被删行条目摘除
                out.put(((long) (raw >= 0 && raw < n ? map[raw] : raw) << 16) | (en.getKey() & 0xFFFFL),
                    en.getValue());
            }
            editOverlay.clear();
            editOverlay.putAll(out);
        }
        if (!dirtyRawRows.isEmpty()) {
            java.util.TreeSet<Integer> out = new java.util.TreeSet<Integer>();
            for (Integer raw : dirtyRawRows) {
                if (raw >= 0 && raw < n && map[raw] < 0) continue;   // 被删行脏标记摘除
                out.add(Integer.valueOf(raw >= 0 && raw < n ? map[raw] : raw));
            }
            dirtyRawRows.clear();
            dirtyRawRows.addAll(out);
        }
        remapUndoStackForRemoval(undoStack, map, n);
        remapUndoStackForRemoval(redoStack, map, n);
        remapLongColorMapForRemoval(cellBgOverlay, map, n);
        remapLongColorMapForRemoval(cellFgOverlay, map, n);
        remapIntColorMapForRemoval(rowBgOverlay, map, n);
        remapIntColorMapForRemoval(rowFgOverlay, map, n);
    }

    /** 撤销/重做栈单元的删行手术：单元任一键命中被删行 → 整组丢弃；否则平移（越界键原样保留）。 */
    private static void remapUndoStackForRemoval(java.util.ArrayDeque<UndoUnit> stack, int[] map, int n) {
        if (stack.isEmpty()) return;
        java.util.ArrayDeque<UndoUnit> out = new java.util.ArrayDeque<UndoUnit>(stack.size());
        for (UndoUnit u : stack) {
            long[] keys = new long[u.keys.length];
            boolean dropped = false;
            for (int i = 0; i < u.keys.length; i++) {
                int raw = (int) (u.keys[i] >> 16);
                if (raw >= 0 && raw < n && map[raw] < 0) { dropped = true; break; }   // 任一键被删 → 整组丢
                keys[i] = ((long) (raw >= 0 && raw < n ? map[raw] : raw) << 16) | (u.keys[i] & 0xFFFFL);
            }
            if (!dropped) out.addLast(new UndoUnit(keys, u.oldValues, u.newValues));
        }
        stack.clear();
        stack.addAll(out);
    }

    /** 格级颜色覆盖层（Long 键 raw&lt;&lt;16|leafCol）的删行手术：被删行条目摘除、存活平移。 */
    private static void remapLongColorMapForRemoval(java.util.HashMap<Long, Color> m, int[] map, int n) {
        if (m.isEmpty()) return;
        java.util.HashMap<Long, Color> out = new java.util.HashMap<Long, Color>(m.size());
        for (Map.Entry<Long, Color> en : m.entrySet()) {
            int raw = (int) (en.getKey() >> 16);
            if (raw >= 0 && raw < n && map[raw] < 0) continue;
            out.put(((long) (raw >= 0 && raw < n ? map[raw] : raw) << 16) | (en.getKey() & 0xFFFFL),
                en.getValue());
        }
        m.clear();
        m.putAll(out);
    }

    /** 行级颜色覆盖层（Integer 键 raw）的删行手术：被删行条目摘除、存活平移。 */
    private static void remapIntColorMapForRemoval(java.util.HashMap<Integer, Color> m, int[] map, int n) {
        if (m.isEmpty()) return;
        java.util.HashMap<Integer, Color> out = new java.util.HashMap<Integer, Color>(m.size());
        for (Map.Entry<Integer, Color> en : m.entrySet()) {
            int raw = en.getKey().intValue();
            if (raw >= 0 && raw < n && map[raw] < 0) continue;
            out.put(Integer.valueOf(raw >= 0 && raw < n ? map[raw] : raw), en.getValue());
        }
        m.clear();
        m.putAll(out);
    }

    /** Esc 取消 / 开关关闭：取消拖拽还原（不写模型、不回调）。 */
    void cancelDragSort() {
        if (!dragActive) return;
        endDragSortState(false);
    }

    /**
     * 清拖拽态 + 摘 ESC 监听 + 光标复位 + 重绘（落位/取消共用收尾）。
     *
     * @param swallowNextClick true = 紧随的合成 CLICKED 吞除（落位路径——release 已被吞）
     */
    private void endDragSortState(boolean swallowNextClick) {
        boolean wasActive = dragActive;
        dragActive = false;
        dragPressBridge = -1;
        dragFromRaw = -1;
        dragFromBridge = -1;
        dragGapData = -1;
        dragSwallowClick = swallowNextClick;
        Toolkit.getDefaultToolkit().removeAWTEventListener(dragEscListener);
        Cursor def = Cursor.getDefaultCursor();
        if (table.getCursor() != def) table.setCursor(def);
        if (wasActive) {
            // release 被吞 → BasicTableUI 按下时开启的选择调整括弧（valueIsAdjusting）不会
            // 由其收尾关闭，须在此闭合——否则后续选择事件恒 adjusting=true，门面镜像监听
            // 永不触发（拖拽落位后的重选镜像不到模型侧）。闭合自身派发末次 adjusting=false 事件。
            ListSelectionModel sm = table.getSelectionModel();
            if (sm.getValueIsAdjusting()) sm.setValueIsAdjusting(false);
            table.repaint();
        }
    }

    /** raw → 桥行反查缓存（长度 = {@code src.rawRowCount()}，-1 = 不在桥即模型视图之外；批次A② 2.1）。 */
    private int[] rawBridgeRowCache = new int[0];

    /** {@link #rawBridgeRowCache} 构建时的 {@code src.viewGen}；不等即失效（口径同桥缓存 bridgeMapGen）。 */
    private int rawBridgeRowGen = -1;

    /**
     * raw 行当前的桥行（拖拽重排后重选被拖行 / 程序化写格重绘定位用）；不可达返回 -1。
     * 批次A② 2.1：反查经 {@link #rawBridgeRowCache} 缓存，以 {@code src.viewGen} 代数判失效、
     * 读时惰性重建——失效口径与桥缓存（{@link AstTableBridgeModel} 的 {@code bridgeMapGen}）
     * 完全一致：viewGen 自增点覆盖 view 顺序/expanded/treeMode 的全部改写点，也覆盖一切行数
     * 变化（addRow/setRows/clearRows/删行手术均经 rebuildView/clearRows 自增），缓存长度与
     * 键空间不漂移；代数入口捕获、检查与盖戳同用（同 {@code syncBridgeMap} 的 2.2 口径）。
     * 修复前每次 O(view) 线扫，2 万行表批量 100 格程序写合计 O(n²)（终审实测 661ms）；现每
     * 结构代一次 O(view) 重建 + 单次 O(1)。first-wins（首个数据桥行），与线扫逐位一致。
     * 存的是<b>桥行</b>（展开详情行占号），非模型视图行。
     *
     * @param rawRow raw 行号
     * @return 其数据桥行；不在模型视图（模型级 filter / 分页切出 / 树收起）或越界返回 -1。
     *         内核列筛选（{@link #setFilter}，JTable RowFilter）隐藏的行<b>仍在桥中</b>——返回其
     *         桥行（与旧线扫同答），可见性由调用方 {@code convertRowIndexToView} 判定
     */
    private int bridgeRowOfRaw(int rawRow) {
        int gen = src.viewGen;   // 入口捕获：检查与盖戳同源（同 syncBridgeMap 2.2 口径）
        if (rawBridgeRowGen != gen) {
            int[] cache = new int[src.rawRowCount()];
            Arrays.fill(cache, -1);
            for (int br = 0, m = bridge.getRowCount(); br < m; br++) {
                if (bridge.isExpandedRow(br)) continue;
                int raw = bridge.rawRowOf(br);
                if (raw >= 0 && raw < cache.length && cache[raw] < 0) cache[raw] = br;
            }
            rawBridgeRowCache = cache;
            rawBridgeRowGen = gen;
        }
        return rawRow >= 0 && rawRow < rawBridgeRowCache.length ? rawBridgeRowCache[rawRow] : -1;
    }

    /**
     * 拖拽中宿主窗口 dispose / 本组件移出显示层级：既无 release 也无 Esc 可达——在此收口
     * （还原 + 摘 Toolkit 全局监听，防进程级泄漏；AstGantt.removeNotify 同式），与
     * {@link #dragEscListener} 的 isShowing 自愈守卫构成双保险。
     */
    @Override public void removeNotify() {
        super.removeNotify();
        if (dragActive) cancelDragSort();
    }

    // --- 行映射 / 取值（桥行号口径）---

    /** 表格视图行是否为展开详情行。 */
    boolean isExpandedDetailViewRow(int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return false;
        int mr = table.convertRowIndexToModel(viewRow);
        return mr >= 0 && bridge.isExpandedRow(mr);
    }

    /** 命中展开指示区（第一列行首 {@link #EXPAND_BTN_W} 像素，仅 expandable 时）。 */
    boolean hitExpandIndicator(int viewRow, Point p) {
        if (!expandable() || viewRow < 0 || viewRow >= table.getRowCount()) return false;
        Rectangle r = table.getCellRect(viewRow, 0, false);
        return p.x >= r.x && p.x < r.x + EXPAND_BTN_W;
    }

    /**
     * {@code table.rowAtPoint} 的负坐标钳制：JDK 8 的 rowAtPoint 对 y&lt;0 不设防、
     * 返回行 0，会误触发 hover/行点击/选中（旧 AstTable 语义：行区域外的点击
     * 不产生任何行事件，1.x {@code viewRowAtPoint} 对 y&lt;0 返回 -1）。
     *
     * @param p 表格局部坐标
     * @return 行号；坐标越界返回 -1
     */
    private int rowAtPointClamped(Point p) {
        if (p.y < 0 || p.x < 0) return -1;
        return table.rowAtPoint(p);
    }

    /** 桥行 × 叶子列取值（编辑覆盖层优先）。 */
    Object cellValueAt(int bridgeRow, int leafCol) {
        if (bridge.isExpandedRow(bridgeRow)) return bridge.getValueAt(bridgeRow, leafCol);
        Object v = editOverlay.get(((long) bridge.rawRowOf(bridgeRow) << 16) | leafCol);
        return v != null ? v : bridge.getValueAt(bridgeRow, leafCol);
    }

    /** 编辑提交（JTable setValueAt 落点）：写覆盖层 + 标脏 + 通知监听 + 记撤销单元（值变化时）。 */
    void commitEdit(int viewRow, int leafCol, Object value) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return;
        int mr = table.convertRowIndexToModel(viewRow);
        if (mr < 0 || bridge.isExpandedRow(mr)) return;
        Object old = cellValueAt(mr, leafCol);
        // COMBO null 幻影编辑守卫（批 C 修复）：单元格现值不在选项中时编辑器不预选
        // （getTableCellEditorComponent 里 convertEditorValue 失败 → setSelectedItem(null)），
        // 用户不做任何选择直接停表（Enter/点击他处）会把 null 经本方法写入——而覆盖层的
        // null 本就被 cellValueAt 视作"无编辑"（回落模型原值），写它只会留下脏行标记 +
        // old→null 的撤销单元 + null 值监听通知的幻影。现值非 null 时按无操作取消编辑。
        if (value == null && old != null) return;
        int raw = bridge.rawRowOf(mr);
        editOverlay.put(((long) raw << 16) | leafCol, value);
        dirtyRawRows.add(raw);   // P3：写覆盖层即脏
        if (!java.util.Objects.equals(old, value)) {   // 仅记录实际发生变化的格
            recordUndo(new long[]{((long) raw << 16) | leafCol},
                new Object[]{old}, new Object[]{value});
        }
        if (cellEditListener != null) cellEditListener.cellEdited(raw, leafCol, old, value);
        int vc = table.convertColumnIndexToView(leafCol);
        if (vc >= 0) table.repaint(visualRect(viewRow, vc));   // T3：冻结列按视觉口径重绘（底层矩形已滚出视口）
        else table.repaint();
    }

    /**
     * A4：程序化写格（门面 {@code AstTable.setValueAt} 落点）——写路径与用户编辑同链（覆盖层/
     * 脏行/撤销/通知/重绘，{@link #commitEdit} 的 raw 行版），坐标为 raw 行（排序/过滤下
     * 稳定；被筛选隐藏的行同样可写——old 实效值经 {@code src.getValueAtRaw} 直取，
     * 不依赖 {@link #bridgeRowOfRaw} 反查）。{@code value == null} 为显式「清除该格编辑」
     * （删除该格覆盖条目、实效值回模型原值，行内无残余编辑格时同步摘脏）——与 {@link #commitEdit}
     * 的 COMBO 幻影 null 守卫不同：程序调用是明确意图，null 不按取消编辑吞掉。
     * <p><b>真 no-op 边界（A4 终审裁定，有意偏离 commitEdit 的边界行为）</b>：同实效值写入
     * （value 非 null 且等于当前实效值），或 null 施于未编辑格（无覆盖条目）时早退——不写覆盖层、
     * 不标脏、不通知、不入撤销栈（后台同步循环反复写同值不把整表标脏、不虚增脏条/空提交）。
     * null 清除一个「编辑值恰等模型原值」的冗余条目时照常删条目并摘脏，但实效值未变——不入栈、
     * 不通知。界内由门面保证（IOOBE 前置），本方法不复查。</p>
     */
    void applyProgrammaticEdit(int raw, int leafCol, Object value) {
        long key = ((long) raw << 16) | leafCol;
        Object model = src.getValueAtRaw(raw, leafCol);
        Object cur = editOverlay.get(key);
        Object old = cur != null ? cur : model;   // 实效值（与 cellValueAt 同合成口径）
        Object newEffective = value != null ? value : model;
        // 真 no-op 早退（A4 终审裁定）：同实效值写入 / null 施于未编辑格——任何状态都不动
        if (value != null ? java.util.Objects.equals(old, value) : cur == null) return;
        if (value == null) {
            editOverlay.remove(key);
            boolean anyOverlay = false;   // 行内残余编辑格？（摘脏口径同 applyUndoUnit）
            for (long k : editOverlay.keySet()) {
                if ((int) (k >> 16) == raw) { anyOverlay = true; break; }
            }
            if (!anyOverlay) dirtyRawRows.remove(raw);
        } else {
            editOverlay.put(key, value);
            dirtyRawRows.add(raw);   // P3：写覆盖层即脏
        }
        if (!java.util.Objects.equals(old, newEffective)) {   // 实效值变化才入栈与通知（单元格式同 commitEdit：old/new 为实效值）
            recordUndo(new long[]{key}, new Object[]{old}, new Object[]{newEffective});
            if (cellEditListener != null) cellEditListener.cellEdited(raw, leafCol, old, newEffective);
        }
        int br = bridgeRowOfRaw(raw);   // 重绘（对齐 commitEdit 尾段；行被筛选隐藏/列被隐藏时全量重绘）
        int vr = br >= 0 ? table.convertRowIndexToView(br) : -1;
        int vc = table.convertColumnIndexToView(leafCol);
        if (vr >= 0 && vc >= 0) table.repaint(visualRect(vr, vc));
        else table.repaint();
    }

    // ===================== 功能 API 覆盖层（2026-11-05 批一）=====================
    // 格/行自定义底色：格键与 editOverlay 同口径（raw<<16 | leafCol）。优先级裁定：
    // 格色 > 行色 > Status 色斑 > 斑马纹 > 默认（显式调用=最后意图，压过语义状态）；
    // 选中/hover/闪示等瞬态交互色仍最高（自定义色不抢占瞬态反馈）。消费方选色须自保
    // 文字对比度（文字色仍走主题 ink 派生链，库不代选色）。

    /** 格级自定义底色（raw&lt;&lt;16 | leafCol → Color）。 */
    private final java.util.HashMap<Long, Color> cellBgOverlay = new java.util.HashMap<Long, Color>();
    /** 行级自定义底色（raw → Color）。 */
    private final java.util.HashMap<Integer, Color> rowBgOverlay = new java.util.HashMap<Integer, Color>();

    /** 格键（与 editOverlay 同口径）。 */
    private static long cellBgKey(int raw, int leafCol) { return ((long) raw << 16) | leafCol; }

    /** 格底色写入（null = 清除该格）；重绘对应视觉格。 */
    void setCellBackground(int raw, int leafCol, Color bg) {
        if (bg == null) cellBgOverlay.remove(cellBgKey(raw, leafCol));
        else cellBgOverlay.put(cellBgKey(raw, leafCol), bg);
        table.repaint();
    }

    /** 格底色读回（未设置 null）。 */
    Color cellBackgroundColor(int raw, int leafCol) { return cellBgOverlay.get(cellBgKey(raw, leafCol)); }

    /** 清全部格底色。 */
    void clearAllCellBackgrounds() { cellBgOverlay.clear(); table.repaint(); }

    /** 行底色写入（null = 清除该行）；重绘。 */
    void setRowBackground(int raw, Color bg) {
        if (bg == null) rowBgOverlay.remove(raw);
        else rowBgOverlay.put(raw, bg);
        table.repaint();
    }

    /** 行底色读回（未设置 null）。 */
    Color rowBackgroundColor(int raw) { return rowBgOverlay.get(raw); }

    // ===== 墨色族（2026-11-06 批三）：与底色族平行的前景覆盖层 =====

    /** 格级自定义墨色（raw&lt;&lt;16 | leafCol → Color；键同 cellBgOverlay）。 */
    private final java.util.HashMap<Long, Color> cellFgOverlay = new java.util.HashMap<Long, Color>();
    /** 行级自定义墨色（raw → Color）。 */
    private final java.util.HashMap<Integer, Color> rowFgOverlay = new java.util.HashMap<Integer, Color>();

    /** 格墨写入（null = 清除该格）；重绘。 */
    void setCellForeground(int raw, int leafCol, Color fg) {
        if (fg == null) cellFgOverlay.remove(cellBgKey(raw, leafCol));
        else cellFgOverlay.put(cellBgKey(raw, leafCol), fg);
        table.repaint();
    }

    /** 格墨读回（未设置 null）。 */
    Color cellForegroundColor(int raw, int leafCol) { return cellFgOverlay.get(cellBgKey(raw, leafCol)); }

    /** 行墨写入（null = 清除该行）；重绘。 */
    void setRowForeground(int raw, Color fg) {
        if (fg == null) rowFgOverlay.remove(raw);
        else rowFgOverlay.put(raw, fg);
        table.repaint();
    }

    /** 行墨读回（未设置 null）。 */
    Color rowForegroundColor(int raw) { return rowFgOverlay.get(raw); }

    /**
     * 按值查行（2026-11-05 批一）：在<b>实效值</b>（编辑覆盖层优先，同 getValueAt 口径）
     * 上 equals 匹配指定列，返回全部命中的<b>原始行号</b>（升序；跨排序/过滤稳定，
     * 与 setRowStatus/setSpan 同口径）。展开详情行不参与。
     *
     * @param leafCol 叶子列索引
     * @param value   目标值（null 不匹配——覆盖层 null 语义即"无编辑"）
     * @return 升序原始行号数组；无命中为空数组
     */
    int[] findRows(int leafCol, Object value) {
        if (value == null) return new int[0];
        java.util.List<Integer> hits = new java.util.ArrayList<Integer>();
        for (int br = 0, n = bridge.getRowCount(); br < n; br++) {
            if (bridge.isExpandedRow(br)) continue;
            Object v = cellValueAt(br, leafCol);
            if (value.equals(v)) hits.add(bridge.rawRowOf(br));
        }
        java.util.Collections.sort(hits);
        int[] out = new int[hits.size()];
        for (int i = 0; i < out.length; i++) out[i] = hits.get(i);
        return out;
    }

    // ===================== P3-T2 矩形粘贴（Ctrl+V → TSV → 覆盖层事务写入）=====================

    /**
     * 粘贴动作（WHEN_FOCUSED Ctrl+V 落点）：系统剪贴板 TSV → 共享类型转换逐格校验
     * （{@link #convertEditorValue}，Ruling-2 与编辑器同一转换语义）→ <b>全部成功才写
     * editOverlay（事务：任一转换失败整批拒绝，无半写）</b> → 脏行标记 → 单次
     * revalidate+repaint → 逐格 CellEditListener 通知 → onPasted 聚合单次回调（编辑 V2）。
     * 越界行列截断（越出表尾/表右、展开详情行起截断）；空剪贴板/无文本为空操作。
     *
     * <p>编辑 V2 空串统一语义：非 TEXT 列的空串格（trim 后）由<b>本粘贴调用方先行处理</b>
     * 为清格（覆盖层写 {@code ""}，与 NUMBER/DATE 既有口径统一），<b>不进</b>
     * {@link #convertEditorValue}——后者本体不变，编辑器提交路径零语义漂移（Ruling-2）。</p>
     */
    void pasteFromClipboard() {
        lastPasteRejection = null;
        if (!editingEnabled || table.isEditing()) return;   // 编辑态让位编辑器原生粘贴；编辑关闭不写
        String text;
        try {
            java.awt.datatransfer.Clipboard cb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
            Object d = cb.getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            text = d == null ? null : String.valueOf(d);
        } catch (Throwable e) {
            lastPasteRejection = AstMessages.get("table.paste.unavailable");
            showPasteRejection();
            return;
        }
        if (text == null || text.trim().isEmpty()) return;
        java.util.List<String[]> grid = parseTsvGrid(text);
        if (grid.isEmpty()) return;
        int anchorRow = Math.max(0, table.getSelectedRow());   // 当前格为矩形左上角（无选中回落 0）
        int anchorCol = table.convertColumnIndexToModel(Math.max(0, table.getSelectedColumn()));   // 视图列 → 叶子列（与编辑器 setValueAt 通路对称，防列重排语义漂移）
        // 事务预转换：全部格先转换，任一失败整批拒绝
        java.util.List<int[]> targets = new java.util.ArrayList<int[]>();   // {viewRow, rawRow, leafCol}
        java.util.List<Object> olds = new java.util.ArrayList<Object>();
        java.util.List<Object> values = new java.util.ArrayList<Object>();
        int rows = Math.min(grid.size(), table.getRowCount() - anchorRow);   // 行越界截断
        for (int i = 0; i < rows; i++) {
            String[] line = grid.get(i);
            int vr = anchorRow + i;
            int mr = table.convertRowIndexToModel(vr);
            if (bridge.isExpandedRow(mr)) break;   // 展开详情行起整批截断（V1 口径）
            int raw = bridge.rawRowOf(mr);
            int cols = Math.min(line.length, table.getColumnCount() - anchorCol);   // 列越界截断
            for (int j = 0; j < cols; j++) {
                AstTableColumn col = src.getLeafColumns().get(anchorCol + j);
                Object converted;
                if (line[j].trim().isEmpty() && col.getEditorType() != AstTableColumn.EditorType.TEXT) {
                    // 编辑 V2 空串统一语义：非 TEXT 列空串格（trim 后）由粘贴调用方先行处理为
                    // 清格（覆盖层 ""，与 NUMBER/DATE 既有口径统一），不进 convertEditorValue
                    // ——后者本体不变，编辑器提交路径零语义漂移（Ruling-2）；TEXT 原样透传不在此列。
                    converted = "";
                } else {
                    try {
                        converted = convertEditorValue(col.getEditorType(), line[j], col);
                    } catch (java.text.ParseException e) {
                        lastPasteRejection = AstMessages.getFmt("table.paste.rejected",
                            (i + 1), (j + 1), line[j], col.title);
                        showPasteRejection();
                        return;   // 整批拒绝（事务）
                    }
                }
                targets.add(new int[]{vr, raw, anchorCol + j});
                olds.add(cellValueAt(mr, anchorCol + j));
                values.add(converted);
            }
        }
        if (targets.isEmpty()) return;
        // 事务写：覆盖层 + 脏行 + 逐格通知；实际变化的格聚合为<b>一个</b>撤销单元（一个粘贴 = 一个单元，
        // olds 在事务预转换阶段已先于全部写入捕获——单元内 old = 粘贴前合成值）
        long[] undoKeys = new long[targets.size()];
        Object[] undoOlds = new Object[targets.size()];
        Object[] undoNews = new Object[targets.size()];
        int undoN = 0;
        for (int k = 0; k < targets.size(); k++) {
            int vr = targets.get(k)[0], raw = targets.get(k)[1], leaf = targets.get(k)[2];
            editOverlay.put(((long) raw << 16) | leaf, values.get(k));
            dirtyRawRows.add(raw);
            if (!java.util.Objects.equals(olds.get(k), values.get(k))) {   // 值相同的格不入单元
                undoKeys[undoN] = ((long) raw << 16) | leaf;
                undoOlds[undoN] = olds.get(k);
                undoNews[undoN] = values.get(k);
                undoN++;
            }
            if (cellEditListener != null) {
                cellEditListener.cellEdited(raw, leaf, olds.get(k), values.get(k));
            }
        }
        if (undoN > 0) recordUndo(Arrays.copyOf(undoKeys, undoN),
            Arrays.copyOf(undoOlds, undoN), Arrays.copyOf(undoNews, undoN));
        table.revalidate();   // 单次重排+重绘
        table.repaint();
        // 编辑 V2：onPasted 聚合通知——粘贴事务成功尾部单次回调（EDT 粘贴动作路径；逐格通知
        // 并存；拒绝路径不达此处）。rowCount=实际写入行数；colCount=单行最大写入列数（TSV 各行
        // 列数取最大）；firstRow/lastRow 为桥行号（门面 setPasteListener 翻译数据视图行号）。
        if (pasteListener != null) {
            int firstVr = targets.get(0)[0];
            int lastVr = targets.get(targets.size() - 1)[0];
            int rowCount = 1, colCount = 0, prevVr = firstVr, runCols = 0;
            for (int k = 0; k < targets.size(); k++) {
                int vr = targets.get(k)[0];
                if (vr != prevVr) {
                    colCount = Math.max(colCount, runCols);
                    rowCount++;
                    prevVr = vr;
                    runCols = 0;
                }
                runCols++;
            }
            colCount = Math.max(colCount, runCols);
            pasteListener.onPasted(rowCount, colCount,
                table.convertRowIndexToModel(firstVr), table.convertRowIndexToModel(lastVr));
        }
    }

    /**
     * 粘贴拒绝反馈（Ruling-1：本期拒绝文案中文硬编码，i18n 迁移后续批次）：Toast 反馈。
     * 表不在窗口层级（离屏自检）时静默——拒绝结果经 {@link #lastPasteRejection} 断言。
     */
    private void showPasteRejection() {
        java.awt.Window w = SwingUtilities.getWindowAncestor(table);
        if (w instanceof javax.swing.RootPaneContainer && w.isShowing()) {
            AstMessage.show(w, AstMessage.MessageType.WARNING, lastPasteRejection);
        }
    }

    /**
     * TSV 逆解析（{@code TableExportUtil.toTsv} 语义逆运算）：\t 分列、\r\n / \n / \r 分行；
     * 尾部换行伪影（自身导出口径末尾 CRLF）丢弃。
     */
    static java.util.List<String[]> parseTsvGrid(String text) {
        String[] lines = text.split("\r\n|\n|\r", -1);
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        for (int i = 0; i < lines.length; i++) {
            if (i == lines.length - 1 && lines[i].isEmpty()) break;   // 尾部换行伪影
            out.add(lines[i].split("\t", -1));
        }
        return out;
    }

    // ===================== P3 共享类型转换（A4 提取 → TableCellConverter）=====================

    /**
     * 列类型值转换（Ruling-2 单一来源）——实现已提取到 {@link TableCellConverter}（A4 试点）。
     * 语义见 TableCellConverter.convert javadoc。
     */
    static Object convertEditorValue(AstTableColumn.EditorType type, Object v, AstTableColumn col)
            throws java.text.ParseException {
        return TableCellConverter.convert(type, v, col);
    }

    // ===================== mac 渲染层颜色派生（绘制与断言同一口径）=====================

    private static Theme th() { return ThemeManager.getCurrent(); }
    Color fillBlank() { return th().getFillBlank(); }
    Color fillBase() { return th().getFillBase(); }

    /** 选中行底：primary 淡 accent 叠 fillBlank（mac 全行 accent 淡底）。 */
    Color selectedBg() {
        Color p = th().getPrimary();
        return ElementTheme.composite(
            new Color(p.getRed(), p.getGreen(), p.getBlue(), SELECT_ALPHA), fillBlank());
    }

    /**
     * hover 叠加末态（对当前行底合成）。评审中-7：改 fillBase 系灰底（EP 表格 hover 灰惯例），
     * 替代旧 primary 7% 蓝 tint——密集表格长时间阅读蓝底刺眼。目标灰 = fillBase 沿明暗方向
     * 偏移 4%（浅色主题压暗、深色主题 lighten 向白即提亮），保证与斑马纹 fillBase（同素
     * 常开）和 plain fillBlank 都拉开可辨一档；对行底保留 10% 合成让状态淡染 hover 时仍有
     * 状态色可辨。注：不可用 borderLighter——mac 系主题它是带 alpha 的边框 token（曾致
     * 行文字对比度 2.75:1 断言失败）。
     */
    Color hoverOverlay(Color base) {
        Color fb = th().getFillBase();
        boolean darkBg = ElementTheme.luminance(fb) > ElementTheme.luminance(th().getFillBlank());
        Color target = darkBg ? ElementTheme.lighten(fb, 0.04f) : ElementTheme.darken(fb, 0.96f);
        return ElementTheme.lerp(base, target, 0.9f);
    }

    /** 状态行淡染底（向 fillBlank 淡 85%，替代旧硬编码 WHITE，深色主题同样成立）。 */
    Color statusBg(AstTableModel.Status st) {
        Color c;
        switch (st) {
            case SUCCESS: c = th().getSuccess(); break;
            case WARNING: c = th().getWarning(); break;
            case DANGER:  c = th().getDanger(); break;
            case INFO:    c = th().getInfo(); break;
            default:      c = th().getPrimary(); break;
        }
        return ElementTheme.lerp(c, fillBlank(), STATUS_FADE);
    }

    /** 行分隔线 token（borderLighter 对 fillBlank 半透明合成；评审中-7：EP 表格惯例
     *  borderLighter 系 #EBEEF5，原 borderBase 整表线条偏重；表头分隔线仍 borderBase 保持分区分量）。 */
    Color rowSeparator() { return ElementTheme.composite(th().getBorderLighter(), fillBlank()); }

    /**
     * 脏行条墨（P3-T2）：primary 的非文本 3:1 派生墨（已筛选漏斗/冻结分隔线同款
     * {@code ensureContrast} 惯例）。以 fillBase（斑马底，两主题的中间明度面）为派生参照、
     * 双底断言：浅色主题素底 fillBlank 更亮、深色主题素底更暗，对 fillBase 达标的墨
     * 对素底只增不减。
     */
    Color dirtyBarInk() {
        Color c = ElementTheme.ensureContrast(th().getPrimary(), fillBase(), 3.0f);
        ElementTheme.assertContrast(c, fillBlank(), "AstTableCore 脏行条 vs 素行底", 3.0f);
        ElementTheme.assertContrast(c, fillBase(), "AstTableCore 脏行条 vs 斑马底", 3.0f);
        return c;
    }

    /**
     * 被拖行淡染底（行拖拽排序视觉）：primary 20% 半透明（与选中行 {@link #SELECT_ALPHA}
     * 同口径，被拖行「离面」半透明感）。叠于实效行底之上——行墨对比度在 selfCheck 四主题
     * 矩阵对「淡染 ∘ {素底, 斑马底, 选中底}」三态显式断言。
     */
    Color dragRowVeil() {
        Color p = th().getPrimary();
        return new Color(p.getRed(), p.getGreen(), p.getBlue(), SELECT_ALPHA);
    }

    /**
     * 拖拽插入指示线墨（行拖拽排序视觉）：primary 的非文本 3:1 派生墨——脏行条同款
     * {@code ensureContrast} 惯例，对素行底/斑马底双底断言（浅色主题 raw primary 对素底
     * 不足 3:1 时自动加深，深色原色已达标则原样）。
     */
    Color dragInsertInk() {
        Color c = ElementTheme.ensureContrast(th().getPrimary(), fillBase(), 3.0f);
        ElementTheme.assertContrast(c, fillBlank(), "AstTableCore 拖拽插入线 vs 素行底", 3.0f);
        ElementTheme.assertContrast(c, fillBase(), "AstTableCore 拖拽插入线 vs 斑马底", 3.0f);
        return c;
    }

    /** 表头底 token。 */
    Color headerBg() { return fillBase(); }

    /** 表头文字墨（textPrimary 带 alpha 时先合成再断言）。 */
    Color headerInk() {
        Color ink = ElementTheme.composite(th().getTextPrimary(), headerBg());
        ElementTheme.assertContrast(ink, headerBg(), "AstTableCore 表头文字 vs 表头底");
        return ink;
    }

    /**
     * 已筛选漏斗墨（P1-C③）：primary 的非文本 3:1 派生墨——浅色主题 raw primary
     * #409EFF 对表头底仅 2.59:1，按冻结分隔线/图表参考线同款 {@code ensureContrast}
     * 惯例加深达标（暗色原色已达标则原样返回）；placeholder 未筛选态为 inactive 豁免。
     */
    Color filterFunnelInk() {
        Color c = ElementTheme.ensureContrast(th().getPrimary(), headerBg(), 3.0f);
        ElementTheme.assertContrast(c, headerBg(), "AstTableCore 已筛选漏斗 vs 表头底", 3.0f);
        return c;
    }

    /**
     * 表头底部分隔 token（Wave3 ⑥ B1，用户裁定适用，1.4.11 ≥3:1）：表头底 fillBase 与
     * 白底仅 1.07:1 几乎不可辨，分隔线实际承担表头/表体区分——borderBase 复合基调对
     * headerBg 派生达标（原值 1.24/1.56 不达）。freezeSeparator 同款「派生+就地断言」。
     */
    Color headerSeparator() {
        Color c = ElementTheme.ensureContrast(
                ElementTheme.composite(th().getBorderBase(), headerBg()), headerBg(), 3.0f);
        ElementTheme.assertContrast(c, headerBg(), "AstTableCore 表头分隔线 vs 表头底", 3.0f);
        return c;
    }

    /**
     * 表格视图行的行底（选中 &gt; 展开行 fillBase &gt; 状态淡染 &gt; 斑马 fillBase &gt; fillBlank）。
     * 斑马纹按<b>可见行序</b>（当前表格视图行号，含展开详情行占位）奇偶——筛选/排序后
     * 可见行的斑马纹仍逐行交替（若按 src 视图行号取奇偶，筛掉若干行后会出现连续同色行）。
     * 斑马可经 {@link #setStripe(boolean)} 关闭（默认开；关闭时本方法常规行统一 fillBlank，
     * 分隔线由 {@link #hasRowSeparator(int)} 全行补画）。
     *
     * <p><b>单行 memo（F08 性能修复）</b>：渲染热路径每格经 configureDataCell →
     * {@link #rowInk(int)} 连锁到本方法（每格 convertRowIndexToModel + 选中/状态查询 +
     * composite/lerp 分配）；同行多格共享行级常量——键 =（视图行号，选中态，hover 态）
     * 命中即复用。失效：键中动态态（选中/hover）变化自然失配；结构（行→raw 映射）、
     * 主题、斑马/hover 开关变化经 {@link #invalidateRowColorMemo()} 显式失效
     * （refresh/applyFilter/themeSync/setStripe/setHighlightOnHover 全覆盖）。</p>
     */
    // ==================== N2-2 行变更闪示（W2-5 · 2026-10-26）====================

    /** 闪示行集合（模型行号；空 = 无闪示）。 */
    final java.util.Set<Integer> flashingRows = new java.util.HashSet<Integer>();   // 包内可见：门面自检探针
    /** 闪示起始纳秒。 */
    private long flashStartNanos;
    /** 闪示渐隐驱动（一次性 Animator，完成自释放）。 */
    private Animator flashAnim;
    /** 闪示开关（AstTable 门面持有转发；默认关）。 */
    private boolean flashEnabled;

    /** 闪示开关（门面转发）。 */
    void setRowFlashEnabled(boolean b) {
        this.flashEnabled = b;
        if (!b) {
            flashingRows.clear();
            if (flashAnim != null) { flashAnim.stop(); flashAnim = null; }
            repaint();
        }
    }

    /** 闪示开关。 */
    boolean isRowFlashEnabled() { return flashEnabled; }

    /**
     * 记录闪示行并驱动渐隐（EDT；AstTable.setRows 差异计算后调用）。
     * 渐隐 = 行底向 primaryFillTint 线性回落（ink 派生链随行底联动，AA 自动保持）。
     */
    void flashRows(java.util.List<Integer> modelRows) {
        flashingRows.clear();
        if (modelRows == null || modelRows.isEmpty()) { repaint(); return; }
        flashingRows.addAll(modelRows);
        flashStartNanos = System.nanoTime();
        if (flashAnim != null) flashAnim.stop();
        flashAnim = new Animator(Math.max(200, th().getRowFlashMs()), Easing::easeOut, new Animator.Listener() {
            /** 逐帧重绘（渐隐视觉驱动）。 */
            public void update(float v) { repaint(); }
        });
        flashAnim.go(0f, 1f, new Runnable() {
            /** 完成清集。 */
            public void run() { flashingRows.clear(); repaint(); }
        });
        repaint();
    }

    /** 行的闪示剩余系数（0..1；无闪示 0）。 */
    private float flashFraction(int modelRow) {
        if (flashingRows.isEmpty() || !flashingRows.contains(modelRow)) return 0f;
        float f = 1f - (System.nanoTime() - flashStartNanos) / 1_000_000f / Math.max(200, th().getRowFlashMs());
        return Math.max(0f, Math.min(1f, f));
    }

        Color rowBackground(int viewRow) {
        boolean sel = viewRow >= 0 && viewRow < table.getRowCount() && table.isRowSelected(viewRow);
        boolean hov = viewRow == hoverRow;
        if (flashingRows.isEmpty()
                && viewRow == rowColorMemoRow && sel == rowColorMemoSelected && hov == rowColorMemoHover)
            return rowColorMemoBg;
        Color bg = computeRowBackground(viewRow, sel);
        rowColorMemoRow = viewRow;
        rowColorMemoSelected = sel;
        rowColorMemoHover = hov;
        rowColorMemoBg = bg;
        rowColorMemoEffBg = null;   // 派生值随之失效，待下次查询惰性重算
        rowColorMemoInk = null;
        return bg;
    }

    /** rowBackground 的实际计算体（memo 未命中时执行；sel 为预取的选中态）。 */
    private Color computeRowBackground(int viewRow, boolean sel) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return fillBlank();
        int mr = table.convertRowIndexToModel(viewRow);
        if (sel) return selectedBg();
        float ff = flashFraction(mr);
        if (ff > 0f) {
            // N2-2 闪示：常规行底向 primaryFillTint 渐隐回落（ink 派生链随实效底联动，AA 保持）
            Color base;
            if (bridge.isExpandedRow(mr)) base = fillBase();
            else {
                int rawT = bridge.rawRowOf(mr);
                base = plainRowBase(rawT, viewRow);
            }
            Color flashTarget = new Color(th().getPrimary().getRed(), th().getPrimary().getGreen(), th().getPrimary().getBlue(), 80);
            return ElementTheme.composite(flashTarget, ElementTheme.lerp(base, th().getPrimaryFillTint(), ff));
        }
        if (bridge.isExpandedRow(mr)) return fillBase();
        int raw = bridge.rawRowOf(mr);
        return plainRowBase(raw, viewRow);
    }

    /**
     * 常规行底决策链（2026-11-05 批一收敛为单点）：自定义行色 > Status 色斑 >
     * 斑马纹 > 默认（显式调用=最后意图，压过语义状态；选中/hover/闪示在调用方更高层）。
     */
    private Color plainRowBase(int raw, int viewRow) {
        Color custom = rowBgOverlay.get(raw);
        if (custom != null) return custom;
        AstTableModel.Status st = src.getRowStatus(raw);
        if (st != AstTableModel.Status.DEFAULT) return statusBg(st);
        if (stripe && viewRow % 2 == 1) return fillBase();
        return fillBlank();
    }

    /** 行底 + hover 叠加的实效底色（hover 开关关或非 hover 行 = 行底原样；memo 同 {@link #rowBackground(int)}）。 */
    Color effectiveRowBg(int viewRow) {
        boolean sel = viewRow >= 0 && viewRow < table.getRowCount() && table.isRowSelected(viewRow);
        boolean hov = viewRow == hoverRow;
        if (viewRow == rowColorMemoRow && sel == rowColorMemoSelected && hov == rowColorMemoHover
                && rowColorMemoEffBg != null)
            return rowColorMemoEffBg;
        Color bg = rowBackground(viewRow);   // 未命中时先填 memo 槽（键与本方法一致）
        Color eff = highlightOnHover && viewRow == hoverRow ? hoverOverlay(bg) : bg;
        rowColorMemoEffBg = eff;
        return eff;
    }

    /** 行文字墨：textPrimary 对实效行底合成（含断言；所有状态的对比度在此统一把关；memo 同 {@link #rowBackground(int)}）。 */
    Color rowInk(int viewRow) {
        Color bg = effectiveRowBg(viewRow);
        if (rowColorMemoInk != null) return rowColorMemoInk;   // 键已由 effectiveRowBg 校验命中
        Color ink = ElementTheme.composite(th().getTextPrimary(), bg);
        ElementTheme.assertContrast(ink, bg, "AstTableCore 行文字 vs 行底");
        rowColorMemoInk = ink;
        return ink;
    }

    // --- 行级颜色单行 memo 状态（F08；见 rowBackground javadoc 的键与失效论证）---
    /** memo 键：视图行号（{@code Integer.MIN_VALUE} = 未缓存）。 */
    private int rowColorMemoRow = Integer.MIN_VALUE;
    /** memo 键：缓存时该行选中态。 */
    private boolean rowColorMemoSelected;
    /** memo 键：缓存时该行 hover 态（= hoverRow）。 */
    private boolean rowColorMemoHover;
    /** rowBackground 结果。 */
    private Color rowColorMemoBg;
    /** effectiveRowBg 结果（行底 + hover 末态；null = 该行此派生值未算）。 */
    private Color rowColorMemoEffBg;
    /** rowInk 结果（null = 该行此派生值未算）。 */
    private Color rowColorMemoInk;

    /**
     * 行级颜色 memo 失效：行→raw 映射（结构）、主题 token、斑马/hover 开关变化时调用。
     * 覆盖点：{@link #refresh()}（src 数据/排序/树展开等全部结构变更的统一漏斗）、
     * {@link #applyFilter()}（内核列筛不经 refresh 的唯一结构变更路径）、
     * {@link #themeSync()}（主题切换）、{@link #setStripe(boolean)}、
     * {@link #setHighlightOnHover(boolean)}。
     */
    void invalidateRowColorMemo() { rowColorMemoRow = Integer.MIN_VALUE; }   // 包私有：门面 setRowStatus 经此失效行色 memo（e1c518f 落地补口；远端/本地双线同位修复合并去重取一）

    /**
     * 数据行是否画底部分隔线（旧规则：非选中、非状态、非斑马行；斑马口径同
     * {@link #rowBackground(int)}。斑马关闭（{@code setStripe(false)}）时全部常规行画
     * 分隔线——无带状底色对比后相邻行靠分隔线区分）。
     */
    boolean hasRowSeparator(int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) return false;
        if (table.isRowSelected(viewRow)) return false;
        int mr = table.convertRowIndexToModel(viewRow);
        if (bridge.isExpandedRow(mr)) return false;
        if (src.getRowStatus(bridge.rawRowOf(mr)) != AstTableModel.Status.DEFAULT) return false;
        return !stripe || viewRow % 2 == 0;
    }

    // ===================== CoreTable（渲染层 + 交互覆写点）=====================

    /** 内核表格：mac 绘制层 + 选择守卫 + 编辑回写 + 展开交互 + 冻结覆盖层（T3）。 */
    class CoreTable extends JTable {
        /** 冻结带单元格绘制面板（自身不画，T3）。 */
        private final CellRendererPane overlayPane = new CellRendererPane();
        /** 冻结带专用单元格渲染器实例（与默认渲染器分离，避免父容器在两 pane 间反复漂移）。 */
        private final ElementCellRenderer frozenCellRenderer = new ElementCellRenderer();

        CoreTable() {
            super(AstTableCore.this.bridge);
            setOpaque(false);                                   // 行底由本类 paintComponent 前置绘制
            setShowGrid(false);
            setIntercellSpacing(new Dimension(0, 0));
            setAutoResizeMode(JTable.AUTO_RESIZE_OFF);          // 列宽固定 + 横向滚动（旧表格语义）
            setFillsViewportHeight(true);
            setDefaultRenderer(Object.class, new ElementCellRenderer());
            setDefaultEditor(Object.class, new ElementCellEditor());
            setSelectionModel(new GuardedSelectionModel());
            setTableHeader(new CoreHeader(getColumnModel()));   // T2：两段式表头（无组列时绘制与默认 JTableHeader 一致）
            JTableHeader hd = getTableHeader();
            hd.setReorderingAllowed(false);                     // 旧表格无列拖动重排
            hd.setDefaultRenderer(new ElementHeaderRenderer());
            add(overlayPane);                                   // T3：冻结带单元格绘制面板（自身不画）
            // P3-T2：矩形粘贴（WHEN_FOCUSED Ctrl+V）。编辑态焦点在编辑器组件上，本绑定不触发
            // ——编辑器原生粘贴优先；action 内再以 isEditing 守卫兜底（编辑态触发即空操作）。
            getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("control V"), "astPaste");
            getActionMap().put("astPaste", new javax.swing.AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { pasteFromClipboard(); }
            });
            installTreeNavBindings();   // V2 树表格：RIGHT/LEFT 收展包装（叶子/平表交还默认语义）
        }

        /** 收展包装安装幂等标记：updateUI 重装默认绑定后重置（重捕获一次）。 */
        private boolean treeNavBound;

        /**
         * V2 树表格键盘收展绑定（spec §3.2/§6-7）：把 RIGHT/LEFT 包装为「lead 行有子 →
         * 收展；叶子 → 交还既有列导航」的分流 Action。包装恒安装（一次间接），行为分流
         * 在触发时按 {@code src.isTreeMode()} 判定——平表逐值走 fallback，零改动口径。
         * 默认 Action 按<b>安装时</b>捕获进包装闭包（每包装一份，不共享字段——共享字段会
         * 被重装覆盖成包装自身，产生自递归）；幂等标记防重复捕获，updateUI（主题切换）
         * 重装 UI 默认绑定后重置重捕获。
         */
        /** 树形键包装捕获的 UI 默认回退（审查 Minor ①：提为字段供自检断言「回退非自家包装」）。 */
        private javax.swing.Action treeNavRightFallback, treeNavLeftFallback;

        private void installTreeNavBindings() {
            if (treeNavBound) return;
            javax.swing.InputMap im = getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
            javax.swing.ActionMap am = getActionMap();
            KeyStroke rk = KeyStroke.getKeyStroke("RIGHT");
            KeyStroke lk = KeyStroke.getKeyStroke("LEFT");
            // 先摘自家旧键再捕获回退：应用级 InputMap 键经 updateUI 仍存活（标准 Swing 重
            // 父化），直接 get 会把自家包装解析成「默认」——主题切换一次委托链就长一环。
            // 摘除后 get 沿父链解析到真默认动作，委托链长度恒一（审查 Minor ① 修复）。
            im.remove(rk);
            im.remove(lk);
            Object rok = im.get(rk);
            Object lok = im.get(lk);
            treeNavRightFallback = rok == null ? null : am.get(rok);
            treeNavLeftFallback = lok == null ? null : am.get(lok);
            am.put("astTreeNavRight", new javax.swing.AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    if (!treeToggleAtLead(true) && treeNavRightFallback != null) treeNavRightFallback.actionPerformed(e);
                }
            });
            am.put("astTreeNavLeft", new javax.swing.AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    if (!treeToggleAtLead(false) && treeNavLeftFallback != null) treeNavLeftFallback.actionPerformed(e);
                }
            });
            im.put(rk, "astTreeNavRight");
            im.put(lk, "astTreeNavLeft");
            treeNavBound = true;
        }

        @Override public void updateUI() {
            treeNavBound = false;   // UI 重装会替换默认 InputMap/ActionMap，包装须重捕获
            super.updateUI();
            installTreeNavBindings();
        }

        /**
         * lead 行树形收展（spec §6-7，键盘可达底线）：树模式且 lead 为有子数据行时生效——
         * RIGHT 展开 / LEFT 收起（状态已满足则消耗按键不做变更，不跳列导航）；叶子行、
         * 无选择、平表一律返回 false 交还既有左右语义（不吞键红线）。
         * 收展后焦点恢复由 {@link AstTableCore#toggleTreeExpandedAtViewRow} 统一处理
         * （鼠标/键盘共用，审查 Minor ③ 一致性）。
         *
         * @param expand true = RIGHT（展开）；false = LEFT（收起）
         * @return true 表示本键已被树语义消耗
         */
        boolean treeToggleAtLead(boolean expand) {
            if (!src.isTreeMode()) return false;
            int lead = getSelectionModel().getLeadSelectionIndex();
            if (lead < 0 || lead >= getRowCount()) return false;
            int mr = convertRowIndexToModel(lead);
            if (mr < 0 || bridge.isExpandedRow(mr)) return false;
            int raw = bridge.rawRowOf(mr);
            if (!src.hasChildren(raw)) return false;   // 叶子行交还既有语义
            boolean on = src.isTreeExpanded(raw);
            if ((expand && !on) || (!expand && on)) toggleTreeExpandedAtViewRow(lead);
            return true;   // 有子行：按键由树语义消耗（含状态不变情形）
        }

        /** 渲染层：底色 → 行底（斑马/状态/选中/hover）→ super 画单元格 → 展开详情整行（P1 §1.2）
         *  → 脏行条 → 行分隔线 → 合并单元格 → 冻结覆盖层。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            paintRowBackgrounds(g2);
            g2.dispose();
            super.paintComponent(g);   // setOpaque(false)：UI 只画单元格，不铺自己的底
            Graphics2D gx = (Graphics2D) g.create();
            paintExpandDetails(gx);    // P1 §1.2：展开详情横跨滚动区全宽（旧实现钉在第一列宽内）
            gx.dispose();
            Graphics2D gd = (Graphics2D) g.create();
            paintDirtyBars(gd);        // P3-T2：脏行行首 3px 竖条（单元格内容之后，行分隔线之前）
            gd.dispose();
            Graphics2D gs = (Graphics2D) g.create();
            paintRowSeparators(gs);
            gs.dispose();
            Graphics2D gp = (Graphics2D) g.create();
            paintSpans(gp);            // P1-C②：合并单元格两遍绘制（行分隔线后、冻结覆盖层前）
            gp.dispose();
            if (hasFrozen()) {   // T3：冻结带最后整带重绘（门控：无 Fixed 列零改动）
                Graphics2D gf = (Graphics2D) g.create();
                paintFrozenOverlay(gf);
                gf.dispose();
            }
            if (dragActive) {   // 行拖拽排序视觉叠加（末段：冻结覆盖层之上，指示线全宽可见）
                Graphics2D gds = (Graphics2D) g.create();
                paintDragSortOverlay(gds);
                gds.dispose();
            }
        }

        /**
         * 拖拽排序视觉叠加（paintComponent 末段、冻结覆盖层之上）：
         * ① 被拖行 primary 淡染底（{@link AstTableCore#dragRowVeil()} 半透明高亮）；
         * ② 插入位置 2px {@link AstTableCore#dragInsertInk()} 横线（间隙上缘，AntD 指示线口径）。
         * 未激活拖拽时零开销旁路（paintComponent 门控）。
         */
        private void paintDragSortOverlay(Graphics2D g2) {
            if (dragFromBridge >= 0 && dragFromBridge < getRowCount()) {
                Rectangle r = getCellRect(dragFromBridge, 0, false);
                g2.setColor(AstTableCore.this.dragRowVeil());
                g2.fillRect(0, r.y, getWidth(), r.height);
            }
            int raw = dragInsertLineY();
            if (raw >= 0) {
                int lineY = Math.min(raw, getHeight() - 2);   // 表尾间隙钳制在可视下缘
                g2.setColor(AstTableCore.this.dragInsertInk());
                g2.fillRect(0, lineY, getWidth(), 2);
            }
        }

        /**
         * 插入指示线 y（表局部坐标）：间隙 g = 目标数据行<b>上缘</b>；g == 可见数据行数 =
         * 末桥行下缘（表尾间隙）；无效（-1）返回 -1。展开详情行不占间隙（其区域归入
         * 「其数据行之后」的间隙——插入线画在详情块下缘与下一数据行上缘的同一位置）。
         */
        private int dragInsertLineY() {
            int dataCount = 0;
            int lastBottom = -1;
            for (int vr = 0, n = getRowCount(); vr < n; vr++) {
                Rectangle r = getCellRect(vr, 0, false);
                lastBottom = r.y + r.height;
                if (bridge.isExpandedRow(convertRowIndexToModel(vr))) continue;
                if (dataCount == dragGapData) return r.y;
                dataCount++;
            }
            return dragGapData == dataCount ? lastBottom : -1;
        }

        /** 脏行行首 3px primary 派生墨竖条（仅数据行；展开详情行不画；左冻结带内由
         *  {@code paintFrozenBand} 步骤 2.5 同墨补画——本层先于冻结覆盖层执行）。 */
        private void paintDirtyBars(Graphics2D g2) {
            if (dirtyRawRows.isEmpty()) return;
            Rectangle clip = g2.getClipBounds();
            g2.setColor(dirtyBarInk());
            int n = getRowCount();
            for (int vr = 0; vr < n; vr++) {
                if (isExpandedDetailViewRow(vr)) continue;
                Rectangle r = getCellRect(vr, 0, false);
                if (r.y + r.height < clip.y) continue;
                if (r.y > clip.y + clip.height) break;
                if (!dirtyRawRows.contains(bridge.rawRowOf(convertRowIndexToModel(vr)))) continue;
                g2.fillRect(0, r.y, 3, r.height);
            }
        }

        /**
         * 展开详情整行绘制（P1 §1.2，渲染器改造路径）：详情（{@code expandTextFn} 文本 /
         * {@code expandRenderer} 组件）横跨<b>滚动区全宽</b>——详情矩形起点 = 左冻结带右缘的
         * <b>视觉位置</b>（{@code vis.x + frozenLeftWidth()}，无冻结 = 视口左缘），终点 =
         * 表格右缘（{@link #getWidth()}；视口宽于表时由视口背景补足，越出可见区部分被裁剪）。
         * 起点锚定视觉位置故横向滚动时详情始终铺满滚动区可见宽（冻结带右缘除外，裁定口径）；
         * 右冻结带下方的详情尾部被冻结覆盖层覆盖（裁定：终点 = 表格右缘，接受让位）。
         *
         * <p>组件仍为<b>直绘</b>（{@code inner.paint}，不入组件层级、不接收鼠标事件）——与旧
         * ExpandContent 机制同口径，滚动平移/列宽变化/行高重铺/主题重装全部经逐帧重读几何与
         * token 天然联动，无子组件生命周期需清理。锚定视口 + 视口 blit 滚动会出位，故
         * {@link #installFrozenSync} 对可展开表格在横向滚动时同样全量重绘（与冻结带同款）。</p>
         *
         * <p>无展开内容（{@code expandable() == false}，含树模式互斥）零开销旁路——像素与
         * 基线逐帧一致（回归口径）。</p>
         */
        private void paintExpandDetails(Graphics2D g2) {
            if (!expandable()) return;
            Rectangle clip = g2.getClipBounds();
            if (clip == null) clip = getVisibleRect();
            Rectangle vis = getVisibleRect();
            int detailX = vis.x + frozenLeftWidth();
            int detailW = Math.max(0, getWidth() - detailX);
            if (detailW <= 0) return;
            int n = getRowCount();
            int start = Math.max(0, rowAtPoint(new Point(0, clip.y)));
            for (int vr = start; vr < n; vr++) {
                Rectangle r = getCellRect(vr, 0, false);
                if (r.y > clip.y + clip.height) break;
                if (!bridge.isExpandedRow(convertRowIndexToModel(vr))) continue;
                Graphics cg = g2.create(detailX, r.y, detailW, r.height);
                try {
                    if (expandRenderer != null) {
                        JComponent inner = expandRenderer.apply(bridge.rawRowOf(convertRowIndexToModel(vr)));
                        int w = Math.max(0, detailW - 2 * CELL_PAD_X);
                        int h = Math.max(0, r.height - 8);
                        inner.setBounds(CELL_PAD_X, 4, w, h);
                        Graphics ci = cg.create(CELL_PAD_X, 4, w, h);
                        try {
                            inner.paint(ci);   // 原点 = 内层组件位（旧 ExpandContent 同式）
                        } finally {
                            ci.dispose();
                        }
                    } else {
                        String text = expandTextFn != null
                            ? expandTextFn.apply(bridge.rawRowOf(convertRowIndexToModel(vr))) : "";
                        if (text != null && !text.isEmpty()) {
                            cg.setFont(cellFont);
                            cg.setColor(rowInk(vr));
                            java.awt.FontMetrics fm = cg.getFontMetrics();
                            String clipped = clipText(fm, text, Math.max(0, detailW - 2 * CELL_PAD_X));
                            int ty = (r.height - fm.getHeight()) / 2 + fm.getAscent();
                            cg.drawString(clipped, CELL_PAD_X, ty);
                        }
                    }
                } finally {
                    cg.dispose();
                }
            }
        }

        private void paintRowBackgrounds(Graphics2D g2) {
            Rectangle clip = g2.getClipBounds();
            g2.setColor(fillBlank());
            g2.fillRect(clip.x, clip.y, clip.width, clip.height);
            int n = getRowCount();
            if (n == 0) return;
            int start = Math.max(0, rowAtPoint(new Point(0, clip.y)));
            for (int vr = start; vr < n; vr++) {
                Rectangle r = getCellRect(vr, 0, false);
                if (r.y > clip.y + clip.height) break;
                Color bg = rowBackground(vr);
                g2.setColor(bg);
                g2.fillRect(0, r.y, getWidth(), r.height);
                if (highlightOnHover && vr == hoverRow) {
                    g2.setColor(hoverOverlay(bg));
                    g2.fillRect(0, r.y, getWidth(), r.height);
                }
            }
        }

        private void paintRowSeparators(Graphics2D g2) {
            Rectangle clip = g2.getClipBounds();
            int n = getRowCount();
            g2.setColor(rowSeparator());
            for (int vr = 0; vr < n; vr++) {
                Rectangle r = getCellRect(vr, 0, false);
                if (r.y + r.height < clip.y) continue;
                if (r.y > clip.y + clip.height) break;
                boolean expanded = bridge.isExpandedRow(convertRowIndexToModel(vr));
                if (expanded || hasRowSeparator(vr))
                    g2.drawLine(0, r.y + r.height - 1, getWidth(), r.y + r.height - 1);
            }
        }

        // --- 合并单元格（P1-C②：两遍绘制；spec §2 语义，docs/superpowers/specs/2026-09-23-table-span-design.md）---

        /**
         * 合并单元格渲染阶段（行分隔线之后、冻结覆盖层之前调用；{@link #spansPresent}
         * 门控——模型无任何非 1x1 span 时零开销旁路，渲染与基线逐像素一致）。
         *
         * <p>两遍绘制（spec §2-1）：先按当前视图重算覆盖集（可见数据行 × 叶子列中的非锚点格，
         * 排序/过滤/展开后每次绘制重算，O(可见行×列)，与行绘制同量级），以行底色盖掉被合并格
         * 文本、顺带抹掉穿过合并区的横向分隔线；再对每个锚点按合并矩形填充行底色并重绘文本
         * （对齐锚点列 Align、CELL_PAD_X 内边距、合并矩形垂直居中、超宽省略号，spec §2-2），
         * 右缘画上下缩 4px 的纵向分隔线（spec §2-3）。</p>
         *
         * <p>边界语义（spec §2-4/6/7）：rowspan 从锚点视图位置向下数可见数据行（跳过展开详情行、
         * 表尾截断）；colspan 在叶子列末尾/冻结边界/相邻自定义 renderer 列截断；锚点列带自定义
         * renderer（{@code setColumnRenderer} 注入口，{@code TableColumn.getCellRenderer() != null}
         * 判定）时整个 span 不渲染；冻结带内锚点 V1 不渲染（冻结覆盖层整带重绘会覆盖之，
         * 见 {@link AstTableCore#setSpan} 文档）。</p>
         *
         * <p>视口界定（spec §2-5 同量级承诺）：扫描与绘制均限于「视口首行向上回看至多
         * {@link #maxSpanRows} 个可见数据行」起的窗口——行顶越过 clip 下缘即 break
         * （镜像 {@code paintRowSeparators} 先例）；回看界为 refresh 时 rescanSpans 顺带
         * 统计的全模型最大 rowspan，保证「锚点在视口上方、合并矩形伸入视口」的锚点不漏画
         * （锚点与视口之间的可见数据行数 ≤ 其有效 rowspan）。滚动/hover 重绘成本为
         * O((视口行 + 回看界) × 列)，与行底/分隔线绘制同量级；全表遍历仅留在 refresh 时的
         * rescanSpans（数据变更路径，非逐帧）。</p>
         */
        private void paintSpans(Graphics2D g2) {
            if (!spansPresent) return;
            Rectangle clip = g2.getClipBounds();
            if (clip == null) clip = getVisibleRect();
            int rows = getRowCount(), cols = getColumnCount();
            java.util.HashSet<Long> covered = new java.util.HashSet<Long>();
            java.util.ArrayList<int[]> anchors = new java.util.ArrayList<int[]>();   // {vr, col, cs, lastVr}
            // 扫描窗口起点：视口首行向上回看至多 maxSpanRows 个可见数据行（详情行经过但不计数）
            int start = Math.max(0, rowAtPoint(new Point(0, clip.y)));
            for (int counted = 0, r = start - 1; r >= 0 && counted < maxSpanRows; r--) {
                if (!isExpandedDetailViewRow(r)) counted++;
                start = r;
            }
            for (int vr = start; vr < rows; vr++) {
                if (getCellRect(vr, 0, false).y > clip.y + clip.height) break;   // 行顶越过视口下缘即止
                if (isExpandedDetailViewRow(vr)) continue;          // spec §2-1/4：展开详情行不计数
                int raw = bridge.rawRowOf(convertRowIndexToModel(vr));
                for (int c = 0; c < cols; c++) {
                    int[] sp = src.getSpan(raw, c);
                    if (sp[0] <= 1 && sp[1] <= 1) continue;
                    if (isFrozenViewColumn(c)) continue;            // spec §2-6：冻结带内锚点 V1 不渲染
                    if (getColumnModel().getColumn(c).getCellRenderer() != null)
                        continue;                                    // spec §2-7：锚点列自定义 renderer → 整个 span 不渲染
                    int cs = 1;                                     // colspan 钳制：冻结边界 / 叶子列末尾 / 自定义 renderer 列
                    int boundary = spanColBoundary(c);
                    while (cs < sp[1] && c + cs < boundary
                            && getColumnModel().getColumn(c + cs).getCellRenderer() == null) cs++;
                    int rs = 1, lastVr = vr;                        // rowspan 钳制：向下数可见数据行，表尾截断
                    for (int r = vr + 1; r < rows && rs < sp[0]; r++) {
                        if (isExpandedDetailViewRow(r)) continue;
                        rs++;
                        lastVr = r;
                    }
                    if (cs <= 1 && rs <= 1) continue;               // 钳制后无合并视觉（相邻自定义 renderer 列/表尾）
                    for (int r = vr; r <= lastVr; r++) {            // spec §2-1：非锚点格进覆盖集
                        if (r > vr && isExpandedDetailViewRow(r)) continue;
                        for (int dc = r > vr ? 0 : 1; dc < cs; dc++)
                            covered.add((long) r << 16 | (c + dc));
                    }
                    anchors.add(new int[]{vr, c, cs, lastVr});
                }
            }
            if (anchors.isEmpty()) return;
            // 1) 覆盖：被合并格以行底色盖字（顺带抹掉穿过合并区的横向分隔线，spec §2-1/3）。
            //    注（终审 M2）：被覆盖格恒在本锚点合并矩形之内，第 2 遍的矩形整片填充已像素级
            //    覆盖本遍——保留为 spec §2-1「覆盖集」的结构落点与锚点填充语义未来窄化时的安全网。
            for (Long key : covered) {
                int r = (int) (key >> 16), c = (int) (key & 0xFFFF);
                Rectangle cr = getCellRect(r, c, false);
                if (cr.y > clip.y + clip.height || cr.y + cr.height < clip.y) continue;
                g2.setColor(rowBackground(r));
                g2.fillRect(cr.x, cr.y, cr.width, cr.height);
            }
            // 2) 锚点：合并矩形填行底色（抹锚点原文本与矩形内分隔线）→ 重绘文本 → 右缘纵向分隔线
            for (int[] a : anchors) {
                int vr = a[0], c = a[1], cs = a[2], lastVr = a[3];
                Rectangle ar = getCellRect(vr, c, false);
                Rectangle lr = getCellRect(lastVr, c + cs - 1, false);
                int mx = ar.x, my = ar.y;
                int mw = (lr.x + lr.width) - ar.x;
                int mh = (lr.y + lr.height) - ar.y;
                if (my > clip.y + clip.height || my + mh < clip.y) continue;
                g2.setColor(rowBackground(vr));
                g2.fillRect(mx, my, mw, mh);
                Object v = cellValueAt(convertRowIndexToModel(vr), c);   // spec §2-2：数据 API 值（覆盖层优先）
                String text = clipText(g2, v == null ? "" : String.valueOf(v), mw - 2 * CELL_PAD_X);   // null → 空串（同默认 renderer 口径）
                g2.setFont(cellFont);
                g2.setColor(rowInk(vr));                                 // 默认 renderer 文本色同源
                FontMetrics fm = g2.getFontMetrics();
                int tx;
                int align = swingAlign(src.getLeafColumns().get(c));
                if (align == SwingConstants.CENTER) tx = mx + (mw - fm.stringWidth(text)) / 2;
                else if (align == SwingConstants.RIGHT) tx = mx + mw - fm.stringWidth(text) - CELL_PAD_X;
                else tx = mx + CELL_PAD_X + (c == 0 && expandable() ? EXPAND_BTN_W : 0);
                int ty = my + (mh - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, tx, ty);
                if (mx + mw < getWidth()) {                              // spec §2-3：右缘纵向分隔线（上下缩 4px）
                    g2.setColor(rowSeparator());
                    int sx = mx + mw - 1;
                    g2.drawLine(sx, my + 4, sx, my + mh - 4);
                }
            }
        }

        /**
         * 合并 colspan 的右边界叶子列号（不跨冻结边界，spec §2-6）：锚点在左冻结带内 =
         * 左冻结列数（带内截断）；右冻结带内 = 叶子列数（带内截断）；滚动区 = 右冻结带
         * 左缘（不越入右带）。跨边界 span 两侧各自截断、互不越界。
         *
         * <p>注（终审 M3）：前两个带内分支当前不可达——调用方对 {@code isFrozenViewColumn}
         * 的锚点已整格跳过（V1 冻结带内不渲染合并视觉）；带内分支为 V2 在冻结带内落地
         * 合并渲染时的既定回退口径，保留。</p>
         *
         * @param anchorCol 锚点叶子列号
         * @return colspan 右边界（exclusive）
         */
        private int spanColBoundary(int anchorCol) {
            int cols = getColumnCount();
            int lf = frozenLeftCount(), rf = frozenRightCount();
            if (anchorCol < lf) return lf;
            if (rf > 0 && anchorCol >= cols - rf) return cols;
            return cols - rf;
        }

        @Override public Object getValueAt(int viewRow, int viewCol) {
            if (viewRow < 0 || viewRow >= getRowCount()) throw new IndexOutOfBoundsException("row " + viewRow);
            return cellValueAt(convertRowIndexToModel(viewRow), convertColumnIndexToModel(viewCol));
        }

        @Override public boolean isCellEditable(int viewRow, int viewCol) {
            if (!editingEnabled) return false;
            if (viewRow < 0 || viewRow >= getRowCount()) return false;
            return !isExpandedDetailViewRow(viewRow);
        }

        @Override public void setValueAt(Object value, int viewRow, int viewCol) {
            commitEdit(viewRow, convertColumnIndexToModel(viewCol), value);
        }

        /**
         * 选择守卫（键盘导航）：展开详情行不可选。按导航方向跳过——<b>方向以 lead 为准</b>
         * （JDK 的扩展动作以 {@code lead ± 1} 计算目标行，见 {@link GuardedSelectionModel}
         * 的 lead 语义）：目标行在前导上方则向上找最近数据行，下方则向下找；目标行与前导
         * 同一行（理论不可达，防御）时按锚点判定。
         *
         * <p>修复前按 anchor 判方向：上行收缩时 anchor 恒在区间起点（如 0），
         * {@code anchor <= rowIndex} 判成「向下」→ 永远 nextDataRow 回到展开行下方同一行，
         * Shift+Up 在展开行处永久卡死（H1）。</p>
         *
         * 鼠标按下在展开行已被 processMouseEvent 吞掉，不经此路。
         */
        @Override public void changeSelection(int rowIndex, int columnIndex, boolean toggle, boolean extend) {
            if (isExpandedDetailViewRow(rowIndex)) {
                ListSelectionModel sm = getSelectionModel();
                int lead = sm.getLeadSelectionIndex();
                int target;
                if (rowIndex < lead) target = prevDataRow(rowIndex);
                else if (rowIndex > lead) target = nextDataRow(rowIndex);
                else target = (rowIndex >= sm.getAnchorSelectionIndex()) ? nextDataRow(rowIndex) : prevDataRow(rowIndex);
                if (target >= 0) super.changeSelection(target, columnIndex, toggle, extend);
                return;
            }
            super.changeSelection(rowIndex, columnIndex, toggle, extend);
        }

        /** row 起（含）向下第一个数据行；无则 -1。 */
        private int nextDataRow(int row) {
            for (int r = row; r < getRowCount(); r++) if (!isExpandedDetailViewRow(r)) return r;
            return -1;
        }

        /** row 起（含）向上第一个数据行；无则 -1。 */
        private int prevDataRow(int row) {
            for (int r = row; r >= 0; r--) if (!isExpandedDetailViewRow(r)) return r;
            return -1;
        }

        /**
         * editingStopped 再入守卫（T1 评审 I1）：JDK {@code JTable.editingStopped} 内
         * {@code setValueAt}（→ commitEdit → CellEditListener 回调）先于 {@code removeEditor}
         * ——回调内再触发收口（门面 addRow 等结构变更入口）时 {@code isEditing()} 仍 true，
         * {@code closeEditSession} 再调 {@code stopCellEditing} 即二次 editingStopped（重复
         * 提交 + 无限递归 StackOverflowError）。置位窗口 = 整个 editingStopped（finally 清），
         * {@code closeEditSession} 见标志即 return——提交已落、removeEditor 紧随，无需再动。
         */
        boolean stoppingEdit;

        /** 见 {@link #stoppingEdit}（T1 评审 I1）：置位窗口内收口早退。 */
        @Override public void editingStopped(javax.swing.event.ChangeEvent e) {
            stoppingEdit = true;
            try { super.editingStopped(e); }
            finally { stoppingEdit = false; }
        }

        /**
         * 展开区/展开指示区的鼠标按下拦截（旧 viewRowAtPoint 展开区 -1 语义 + 指示点击切换）：
         * 吞掉事件不派发给 UI 监听器（不选、不编辑），保持焦点。
         *
         * <p>T3 冻结命中重定向：按下/释放/点击事件先按 {@link #underlyingDelta} 平移回
         * 底层列几何再处理与派发——本类的展开拦截与 BasicTableUI 的选择/编辑命中测试
         * 全部与无冻结同口径（视觉位置由冻结覆盖层保证）。无冻结时平移增量为 0、事件
         * 原样（零改动口径）。</p>
         */
        @Override protected void processMouseEvent(MouseEvent e) {
            int id0 = e.getID();
            if (id0 == MouseEvent.MOUSE_RELEASED) {
                if (dragActive) { AstTableCore.this.finishDragSort(); return; }   // 拖拽落位：release 被吞（UI 点击收尾让位）
                dragPressBridge = -1;   // 未升级为拖拽的按下候选随释放清理
            } else if (id0 == MouseEvent.MOUSE_CLICKED && dragSwallowClick) {
                dragSwallowClick = false;   // 落位后紧随的合成点击吞除
                return;
            }
            MouseEvent te = e;
            int id = e.getID();
            if (id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED
                    || id == MouseEvent.MOUSE_CLICKED) {
                int d = underlyingDelta(e.getX());
                if (d != 0) te = shiftEvent(e, d);
            }
            if (te.getID() == MouseEvent.MOUSE_PRESSED) {
                Point p = te.getPoint();
                if (p.x < 0 || p.y < 0) return;   // 行区域外的按下整体吞掉（含 BasicTableUI 的负 y 误选，见 rowAtPointClamped）
                int row = rowAtPoint(p);
                if (row >= 0) {
                    if (isFocusable()) requestFocusInWindow();
                    if (isExpandedDetailViewRow(row)) return;
                    if (hitExpandIndicator(row, p)) { toggleExpandedAtViewRow(row); return; }
                    // 树形命中分流（spec §3.2）：C7 带之后同位判定——树模式优先（互斥让位），
                    // 平表 src.isTreeMode()=false 零开销旁路（零改动口径）。
                    if (hitTreeExpandIndicator(row, p)) { toggleTreeExpandedAtViewRow(row); return; }
                }
                // 行拖拽手势候选（普通左键数据行按下；不可用/非候选时清理——row 可为 -1）
                AstTableCore.this.recordDragPressCandidate(row, te);
            }
            super.processMouseEvent(te);
        }

        /**
         * 行拖拽排序手势接管：存在按下候选或拖拽激活时，MOUSE_DRAGGED 全部由本内核消费
         * （不进 super——BasicTableUI 的拖动扩选让位于行拖拽；阈值未过时无视觉）。
         * 无候选（拖拽关闭/不可用）时零改动直过（回归口径）。
         */
        @Override protected void processMouseMotionEvent(MouseEvent e) {
            if (e.getID() == MouseEvent.MOUSE_DRAGGED && (dragActive || dragPressBridge >= 0)) {
                AstTableCore.this.updateDragSortGesture(e);
                return;
            }
            super.processMouseMotionEvent(e);
        }

        /** 事件坐标平移（同组件同事件类型，仅改 x；仅 EDT 单线程使用，无共享状态）。 */
        private MouseEvent shiftEvent(MouseEvent e, int dx) {
            return new MouseEvent(e.getComponent(), e.getID(), e.getWhen(), e.getModifiers(),
                e.getX() + dx, e.getY(), e.getClickCount(), e.isPopupTrigger());
        }

        // --- 列冻结（T3）：冻结带判定 / 编辑器视觉定位 / 滚动进可见抑制 / 覆盖层绘制 ---

        /** 视图列是否在冻结集合内（左前缀或右后缀）。 */
        boolean isFrozenViewColumn(int viewCol) {
            if (!hasFrozen() || viewCol < 0 || viewCol >= getColumnCount()) return false;
            return viewCol < frozenLeftCount() || viewCol >= getColumnCount() - frozenRightCount();
        }

        /**
         * 编辑开始后把编辑器定位到冻结列视觉矩形（super 落在底层矩形，横向滚动后
         * 偏离视口；无冻结时两者一致）。编辑器为子组件，天然绘制在冻结覆盖层之上。
         */
        @Override public boolean editCellAt(int row, int column, EventObject e) {
            boolean ok = super.editCellAt(row, column, e);
            if (ok && isFrozenViewColumn(column)) {
                Component ed = getEditorComponent();
                if (ed != null) ed.setBounds(visualRect(row, column));
            }
            return ok;
        }

        /**
         * 冻结感知的滚动进可见：目标单元格在冻结带内时水平方向恒可见，保持横向滚动
         * 不变只做纵向滚动（否则键盘导航进冻结列会把横向滚动吸回其底层位置）。
         */
        @Override public void scrollRectToVisible(Rectangle aRect) {
            if (aRect != null && hasFrozen()
                    && isFrozenViewColumn(getColumnModel().getColumnIndexAtX(aRect.x))) {
                Rectangle vis = getVisibleRect();
                aRect = new Rectangle(vis.x, aRect.y, vis.width, aRect.height);
            }
            super.scrollRectToVisible(aRect);
        }

        /**
         * 冻结覆盖层：正常绘制完成后把左/右冻结带在视觉位置整带重绘（行底 → 单元格
         * 内容 → 带内脏行条补画（P3 审查）→ 冻结分隔线），盖住滚入带内的中间列。
         * 带内行底/斑马/选中/hover/行分隔与滚动列同 token 同口径（冻结列全语义参与）。
         */
        private void paintFrozenOverlay(Graphics2D g2) {
            Rectangle clip = g2.getClipBounds();
            if (clip == null) clip = getVisibleRect();
            if (frozenLeftWidth() > 0) paintFrozenBand(g2, clip, true);
            if (frozenRightWidth() > 0) paintFrozenBand(g2, clip, false);
        }

        /**
         * 绘制一条冻结带。@param left true = 左带（锚视口左缘），false = 右带（锚可见
         * 区右缘；无横向溢出时即底层位置，覆盖层与默认绘制重合）。
         * 全程绝对坐标（不做外层 create 平移嵌套）：单元格交给 rendererPane 后其内部
         * 单级 {@code g.create(x, y, w, h)} 裁剪到单元格，与默认绘制路径完全同式
         * （嵌套 create 在 JDK8 SunGraphics2D 下 clip 语义错乱，实测修复项）。
         */
        private void paintFrozenBand(Graphics2D g2, Rectangle clip, boolean left) {
            int bandW = left ? frozenLeftWidth() : frozenRightWidth();
            Rectangle vis = getVisibleRect();
            int bandX = left ? vis.x : vis.x + vis.width - bandW;   // 带起点（局部坐标）
            int colFrom = left ? 0 : getColumnCount() - frozenRightCount();
            int colTo = left ? frozenLeftCount() : getColumnCount();
            int y1 = clip.y + clip.height;
            int n = getRowCount();
            int start = Math.max(0, rowAtPoint(new Point(0, clip.y)));
            // 1) 行底 + hover + 行分隔（与滚动区同 token）
            for (int vr = start; vr < n; vr++) {
                Rectangle r = getCellRect(vr, 0, false);
                if (r.y > y1) break;
                Color bg = rowBackground(vr);
                g2.setColor(bg);
                g2.fillRect(bandX, r.y, bandW, r.height);
                if (highlightOnHover && vr == hoverRow) {
                    g2.setColor(hoverOverlay(bg));
                    g2.fillRect(bandX, r.y, bandW, r.height);
                }
                boolean expanded = bridge.isExpandedRow(convertRowIndexToModel(vr));
                if (expanded || hasRowSeparator(vr)) {
                    g2.setColor(rowSeparator());
                    g2.drawLine(bandX, r.y + r.height - 1, bandX + bandW - 1, r.y + r.height - 1);
                }
            }
            // 2) 冻结单元格内容：与滚动列同一渲染器口径（含展开行 column 0 内容/指示 chevron）
            TableColumnModel cm = getColumnModel();
            int cx = bandX;
            for (int vc = colFrom; vc < colTo; vc++) {
                TableColumn tc = cm.getColumn(vc);
                int w = tc.getWidth();
                for (int vr = start; vr < n; vr++) {
                    Rectangle r = getCellRect(vr, 0, false);
                    if (r.y > y1) break;
                    Component comp = prepareRenderer(frozenCellRenderer, vr, vc);
                    paintOverlayCell(g2, comp, cx, r.y, w, r.height);
                }
                cx += w;
            }
            // 2.5) P3 审查：带内补画脏行条（左带前缘 bandX..+3 = 行首视觉位置）。步骤 1 的
            //      整带行底填充会盖掉 paintDirtyBars 已画的条（Fixed.LEFT 首列表中视觉静默
            //      失效），此处同 dirtyBarInk() 补画闭合；右带不画（行首条只属表格左缘）。
            if (left && !dirtyRawRows.isEmpty()) {
                g2.setColor(dirtyBarInk());
                for (int vr = start; vr < n; vr++) {
                    Rectangle r = getCellRect(vr, 0, false);
                    if (r.y > y1) break;
                    if (isExpandedDetailViewRow(vr)) continue;
                    if (!dirtyRawRows.contains(bridge.rawRowOf(convertRowIndexToModel(vr)))) continue;
                    g2.fillRect(bandX, r.y, 3, r.height);
                }
            }
            // 3) 冻结/滚动带 1px 分隔线（带内侧边缘，非文本对比度 ≥3.0 token）
            g2.setColor(freezeSeparator());
            int sx = left ? bandX + bandW - 1 : bandX;
            g2.drawLine(sx, clip.y, sx, y1);
        }

        /**
         * 冻结带单元格安全绘制：显式 {@code create() + translate + clipRect} 后直绘渲染器
         * （不经过 {@link CellRendererPane#paintComponent}——其内部 {@code g.create(x, y, w, h)}
         * 走 SunGraphics2D.constrain 语义，实测在部分几何组合下产出负宽裁剪区导致单元格
         * 丢失；显式三步组合为 Swing 全域使用的可靠路径）。
         */
        private void paintOverlayCell(Graphics g, Component comp, int x, int y, int w, int h) {
            if (comp.getParent() != overlayPane) overlayPane.add(comp);
            comp.setBounds(x, y, w, h);
            boolean db = comp instanceof JComponent && ((JComponent) comp).isDoubleBuffered();
            if (db) ((JComponent) comp).setDoubleBuffered(false);
            Graphics cg = g.create();
            cg.translate(x, y);
            cg.clipRect(0, 0, w, h);
            try {
                comp.paint(cg);
            } finally {
                cg.dispose();
            }
            if (db) ((JComponent) comp).setDoubleBuffered(true);
        }

        // --- 文本对齐映射 ---
        int swingAlign(AstTableColumn c) {
            if (c.align == AstTable.Align.CENTER) return SwingConstants.CENTER;
            if (c.align == AstTable.Align.RIGHT) return SwingConstants.RIGHT;
            return SwingConstants.LEFT;
        }

        // --- 文本裁剪（同旧 clipText）---
        String clipText(Graphics2D g2, String text, int maxW) {
            return clipText(g2.getFontMetrics(), text, maxW);
        }

        /** 度量注入版 clipText（渲染器无 Graphics 上下文时复用同一算法——树形列 0 省略号收缩）。 */
        String clipText(java.awt.FontMetrics fm, String text, int maxW) {
            if (text == null) text = "";
            if (fm.stringWidth(text) <= maxW) return text;
            String ell = "\u2026";
            int ellW = fm.stringWidth(ell);
            if (maxW <= ellW) return ell;
            String t = text;
            while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW)
                t = t.substring(0, t.length() - 1);
            return t + ell;
        }

        /** 守卫选择模型：任何区间选择拆掉展开详情行（区间两端/中间均不落选）。
         *  拆段后把 anchor 恢复为区间原起点、把 lead 落到区间终点对应的数据行——
         *  JDK 8 JTable 的 Shift 扩展走 {@code setSelectionInterval(anchor, lead)}（替换式区间），
         *  且扩展动作以 {@code lead ± 1} 计算下一步目标行（BasicTableUI.Actions）：
         *  anchor 若被拆段挪到最后一个数据段末尾，后续 Shift 扩展会以错误基点重选；
         *  lead 若停在「最后派发的数据段末尾」，上行收缩/上行扩展时 lead 不再随扩展端移动，
         *  下一步目标行恒为同一行 → Shift+Up 在展开行处卡死（H1）。
         *  lead 一律落可选数据行：不指向不可选行，绘制焦点框不落在展开详情行上。
         *  （{@code setLeadSelectionIndex} 会按 anchor..lead 重铺选择把展开行选回去，禁用；
         *  {@code moveLeadSelectionIndex} 只移动 lead/anchor、不动选中集合，用它。） */
        class GuardedSelectionModel extends DefaultListSelectionModel {
            @Override public void setSelectionInterval(int index0, int index1) {
                splitRuns(index0, index1, true);
            }
            @Override public void addSelectionInterval(int index0, int index1) {
                splitRuns(index0, index1, false);
            }

            /** 把 [i0,i1]（保方向）拆成数据行极大段：首段 set、其余 add；无数据行则不动。 */
            private void splitRuns(int i0, int i1, boolean set) {
                boolean any = false, first = true;
                if (i0 <= i1) {
                    int run = -1;
                    for (int i = i0; i <= i1 + 1; i++) {
                        boolean data = i <= i1 && selectable(i);
                        if (data && run < 0) run = i;
                        if (!data && run >= 0) { dispatch(set, first, run, i - 1); first = false; any = true; run = -1; }
                    }
                } else {
                    int run = -1;
                    for (int i = i0; i >= i1 - 1; i--) {
                        boolean data = i >= i1 && selectable(i);
                        if (data && run < 0) run = i;
                        if (!data && run >= 0) { dispatch(set, first, i + 1, run); first = false; any = true; run = -1; }
                    }
                }
                if (any) {
                    super.setAnchorSelectionIndex(i0);                          // anchor = 区间原起点
                    int lead = leadOnDataRow(i0, i1);                           // lead = 区间终点侧最近数据行
                    if (lead >= 0 && lead != getLeadSelectionIndex()) super.moveLeadSelectionIndex(lead);
                }
            }

            private void dispatch(boolean set, boolean first, int a, int b) {
                if (set && first) super.setSelectionInterval(a, b);
                else super.addSelectionInterval(a, b);
            }

            private boolean selectable(int viewRow) {
                return viewRow >= 0 && viewRow < getRowCount() && !isExpandedDetailViewRow(viewRow);
            }

            /**
             * 区间终点 i1 侧的最近数据行（lead 落点）：i1 为数据行即自身；为展开详情行时
             * 沿区间方向回退一个数据行——上行区间（i0 &gt; i1，终点在下）向下找、
             * 下行区间（i0 ≤ i1，终点在上）向上找；无数据行返回 -1。
             */
            private int leadOnDataRow(int i0, int i1) {
                if (selectable(i1)) return i1;
                return (i0 > i1) ? nextDataRow(i1) : prevDataRow(i1);
            }
        }

        /** 展开指示 chevron（旧三角：收起 ▶ / 展开 ▼）。 */
        void drawExpandChevron(Graphics2D g, int x, int cy, boolean expanded, Color c) {
            g.setColor(c);
            if (expanded) {
                g.drawLine(x, cy - 3, x + 8, cy - 3);
                g.drawLine(x, cy - 3, x + 4, cy + 3);
                g.drawLine(x + 8, cy - 3, x + 4, cy + 3);
            } else {
                g.drawLine(x, cy - 4, x + 6, cy);
                g.drawLine(x + 6, cy, x, cy + 4);
                g.drawLine(x, cy - 4, x, cy + 4);
            }
        }
    }

    // ===================== CoreHeader（两段式表头，2.0 特性补齐 T2）=====================

    /**
     * 内核表头：有组列时在叶子行之上绘制<b>组行</b>（组单元格跨其全部子列宽、标题居中），
     * 无组列时绘制路径与默认 {@link JTableHeader} 完全一致（单行，零像素差异）。
     *
     * <p>两段式布局（T2 契约）：</p>
     * <ul>
     *   <li><b>组行</b>（高 = 表头行高）：组列标题居中画在其子列宽范围内；顶层叶子列
     *       上方留白（不重复画任何标题）；组行与叶子行之间画 1px 分隔 token；</li>
     *   <li><b>叶子行</b>（高 = 表头行高）：全部叶子列标题 + 排序 chevron
     *       （组列所在叶子位置画其<b>子列自身标题</b>，不重复画组标题）；</li>
     *   <li>组行点击无排序效果（组列不可排序，最小语义）；叶子行点击排序循环不变。</li>
     * </ul>
     *
     * <p>视觉边界：仅支持两级视觉（组行 + 叶子行）；更深层嵌套组不渲染独立行，
     * 其叶子照常拍平到叶子行（本组件列模型暂无三级以上用法）。</p>
     */
    class CoreHeader extends JTableHeader {
        /** 冻结带表头单元格绘制面板（自身不画，T3）。 */
        private final CellRendererPane headerPane = new CellRendererPane();
        /** 冻结带专用表头渲染器实例（与默认渲染器分离，避免父容器在两 pane 间反复漂移）。 */
        private final ElementHeaderRenderer frozenHeaderRenderer = new ElementHeaderRenderer();
        /** 冻结事件平移增量：按下时按按下点所在带锁定，拖动期间保持（拖宽相对位移口径一致）。 */
        private int gestureDelta;

        /** @param cm 内核表格列模型（与表格共享同一实例，JTable.createDefaultTableHeader 同口径） */
        CoreHeader(TableColumnModel cm) {
            super(cm);
            setReorderingAllowed(false);
            add(headerPane);
        }

        /**
         * T3 冻结命中重定向（表头）：鼠标事件平移回底层列几何后再进入 UI 与监听器——
         * 表头点击排序与 BasicTableHeaderUI 的拖宽命中/光标反馈全部与无冻结同口径。
         * 按下时按按下点所在带重算增量并在手势期间保持；悬停按事件点所在带平移
         * （边缘光标反馈）。无冻结时增量为 0、事件原样（零改动口径）。
         */
        @Override protected void processMouseEvent(MouseEvent e) {
            super.processMouseEvent(translateEvent(e, e.getID() == MouseEvent.MOUSE_PRESSED));
        }

        @Override protected void processMouseMotionEvent(MouseEvent e) {
            super.processMouseMotionEvent(translateEvent(e, e.getID() != MouseEvent.MOUSE_DRAGGED));
        }

        /** 按增量平移表头事件坐标（recompute = 是否按事件点所在带重算增量）。 */
        private MouseEvent translateEvent(MouseEvent e, boolean recompute) {
            int d = recompute ? AstTableCore.this.underlyingDelta(e.getX()) : gestureDelta;
            gestureDelta = d;
            if (d == 0) return e;
            return new MouseEvent(e.getComponent(), e.getID(), e.getWhen(), e.getModifiers(),
                e.getX() + d, e.getY(), e.getClickCount(), e.isPopupTrigger());
        }

        /**
         * 绘制：先走默认 UI 画叶子行（renderer 组件铺满全高底色、文字/chevron 经顶部
         * 边距 {@link ElementHeaderRenderer} 偏移到叶子行带内），再叠加组行
         * （底色已由 renderer 铺好，此处补行间分隔线与组标题），最后叠加冻结带
         * （T3：冻结列在视觉位置整带重绘；无冻结列时此步旁路）。
         *
         * @param g 图形上下文
         */
        @Override public void paint(Graphics g) {
            super.paint(g);
            int groupH = groupRowHeight();
            if (groupH == 0) {                             // 无组列：单行路径零改动（回归口径）
                if (hasFrozen()) paintFrozenOverlay(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setColor(headerSeparator());
                g2.drawLine(0, groupH - 1, getWidth(), groupH - 1);   // 组行/叶子行 1px 分隔 token
                g2.setFont(headerFont);
                g2.setColor(headerInk());
                FontMetrics fm = g2.getFontMetrics();
                int ty = (groupH - fm.getHeight()) / 2 + fm.getAscent();
                TableColumnModel cm = getColumnModel();
                int leaf = 0, x = 0;
                for (AstTableColumn top : src.getColumns()) {
                    int span = 0;
                    for (int k = 0; k < top.getLeafCount() && leaf < cm.getColumnCount(); k++)
                        span += cm.getColumn(leaf++).getWidth();      // 实际列宽（可被拖宽，非声明宽）
                    if (!top.isLeaf() && span > 0) {
                        String text = AstTableCore.this.table.clipText(g2, top.title, span - 2 * CELL_PAD_X);
                        int tx = x + (span - fm.stringWidth(text)) / 2;   // 组标题在子列范围内居中
                        g2.drawString(text, tx, ty);
                    }
                    x += span;
                }
            } finally {
                g2.dispose();
            }
            if (hasFrozen()) paintFrozenOverlay(g);
        }

        /**
         * 冻结表头覆盖层：把左/右冻结带在视觉位置整带重绘——叶子表头单元格
         * （同一 {@link ElementHeaderRenderer}：底色/底部 1px 分隔/排序 chevron 同口径）、
         * 带内完整组列的组标题（与正常组遍历同式）、组/叶子行分隔线、冻结分隔线。
         * 全程绝对坐标（不做外层 create 平移嵌套，单元格由 pane 内部单级 create
         * 裁剪，与默认绘制路径同式；见本文件 {@code paintFrozenBand} 同款实测注记）。
         */
        private void paintFrozenOverlay(Graphics g) {
            Rectangle clip = g.getClipBounds();
            if (clip == null) clip = getVisibleRect();
            Rectangle vis = AstTableCore.this.table.getVisibleRect();
            for (int side = 0; side < 2; side++) {
                boolean left = side == 0;
                int bandW = left ? frozenLeftWidth() : frozenRightWidth();
                if (bandW <= 0) continue;
                int bandX = left ? vis.x : vis.x + vis.width - bandW;
                int colFrom = left ? 0 : getColumnModel().getColumnCount() - frozenRightCount();
                int colTo = left ? frozenLeftCount() : getColumnModel().getColumnCount();
                // 叶子表头单元格（视觉位置重绘，与滚动列同一渲染器口径）
                TableColumnModel cm = getColumnModel();
                int cx = bandX;
                for (int vc = colFrom; vc < colTo; vc++) {
                    TableColumn col = cm.getColumn(vc);
                    // 先铺单元格底：DefaultTableCellRenderer.isOpaque() 在背景色与表头一致时
                    // 返回 false（省底优化），偏移重绘时其下的滚动列内容会透出
                    g.setColor(headerBg());
                    g.fillRect(cx, 0, col.getWidth(), getHeight());
                    Component comp = frozenHeaderRenderer.getTableCellRendererComponent(
                        getTable(), col.getHeaderValue(), false, false, -1, vc);
                    paintHeaderCell(g, comp, cx, 0, col.getWidth(), getHeight());
                    cx += col.getWidth();
                }
                int groupH = groupRowHeight();
                if (groupH > 0) {
                    // 带内完整组列的组标题（叶子范围全部落在带内的组；跨带组按最小语义留在滚动区）
                    g.setFont(headerFont);
                    g.setColor(headerInk());
                    FontMetrics fm = g.getFontMetrics();
                    int ty = (groupH - fm.getHeight()) / 2 + fm.getAscent();
                    int leafCursor = 0;
                    for (AstTableColumn top : src.getColumns()) {
                        int leafStart = leafCursor, span = 0;
                        for (int k = 0; k < top.getLeafCount() && leafCursor < cm.getColumnCount(); k++)
                            span += cm.getColumn(leafCursor++).getWidth();
                        boolean inBand = !top.isLeaf() && span > 0
                            && leafStart >= colFrom && leafCursor <= colTo;
                        if (inBand) {
                            int bx = bandX;
                            for (int i = colFrom; i < leafStart; i++) bx += cm.getColumn(i).getWidth();
                            String text = AstTableCore.this.table.clipText((Graphics2D) g, top.title,
                                span - 2 * CELL_PAD_X);
                            int tx = bx + (span - fm.stringWidth(text)) / 2;
                            g.drawString(text, tx, ty);
                        }
                    }
                    g.setColor(headerSeparator());
                    g.drawLine(bandX, groupH - 1, bandX + bandW - 1, groupH - 1);   // 组行/叶子行分隔（带内）
                }
                // 冻结/滚动带 1px 分隔线（带内侧边缘）
                g.setColor(freezeSeparator());
                int sx = left ? bandX + bandW - 1 : bandX;
                g.drawLine(sx, clip.y, sx, clip.y + clip.height);
            }
        }

        /** 冻结带表头单元格安全绘制（同表体 {@code paintOverlayCell} 的规避口径）。 */
        private void paintHeaderCell(Graphics g, Component comp, int x, int y, int w, int h) {
            if (comp.getParent() != headerPane) headerPane.add(comp);
            comp.setBounds(x, y, w, h);
            boolean db = comp instanceof JComponent && ((JComponent) comp).isDoubleBuffered();
            if (db) ((JComponent) comp).setDoubleBuffered(false);
            Graphics cg = g.create();
            cg.translate(x, y);
            cg.clipRect(0, 0, w, h);
            try {
                comp.paint(cg);
            } finally {
                cg.dispose();
            }
            if (db) ((JComponent) comp).setDoubleBuffered(true);
        }
    }

    // ===================== 内容渲染器（只画内容，行底在 UI 层）=====================

    /** Element 单元格渲染器：透明底 + 行墨 + 对齐 + 省略号/tooltip + 指示列；
     *  展开详情行全列空白（详情由 {@code CoreTable.paintExpandDetails} 整行绘制，P1 §1.2）。 */
    private class ElementCellRenderer extends DefaultTableCellRenderer {
        private boolean paintChevron;
        private boolean chevronExpanded;
        /** chevron 绘制 x（组件局部）：C7 恒 2（命中带 [0,16) 内缩）；树模式 = depth×TREE_INDENT + 2。 */
        private int chevronX;

        ElementCellRenderer() {
            setOpaque(false);
            setBorder(CELL_BORDER_PAD);
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            CoreTable ct = (CoreTable) t;
            int mr = ct.convertRowIndexToModel(row);
            int mc = ct.convertColumnIndexToModel(column);
            paintChevron = false;
            // 树模式互斥（spec §5）：详情行语义整体让位——树模式下 C7 状态行按数据行渲染
            // （该状态仅剩直改模型可达，树交互路径不写 C7 集合）。
            // P1 §1.2：展开详情行全列渲染空白——详情内容（expandTextFn/expandRenderer）由
            // CoreTable.paintExpandDetails 横跨滚动区全宽绘制（含冻结覆盖层带外），column 0
            // 不再承担（旧实现被钉在第一列宽内，列窄时详情被压缩）。
            if (!src.isTreeMode() && bridge.isExpandedRow(mr)) {
                super.getTableCellRendererComponent(t, "", false, false, row, column);
                configureDataCell(ct, row, mc);
                setText("");
                setToolTipText(null);
                return this;
            }
            String text = displayText(value);   // 审计修复（#15）：日期值格式化，杜绝英文 toString 长串
            super.getTableCellRendererComponent(t, text, isSelected, hasFocus, row, column);
            configureDataCell(ct, row, mc);
            // 树模式列 0（spec §3.1）：缩进 + chevron 位 + 文本右移；省略号可用宽同步收缩
            // （内容显示硬规则：文本不得硬裁剪）。叶子行恒留按钮位——同列文本起点一致。
            if (src.isTreeMode() && mc == 0) {
                int raw = bridge.rawRowOf(mr);
                int indent = src.depthOf(raw) * TREE_INDENT;
                int availW = Math.max(0, t.getColumnModel().getColumn(column).getWidth()
                    - CELL_PAD_X - indent - EXPAND_BTN_W - CELL_PAD_X);
                java.awt.FontMetrics fm = getFontMetrics(getFont());
                setText(ct.clipText(fm, text, availW));
                setToolTipText(fm.stringWidth(text) > availW ? text : null);
                paintChevron = src.hasChildren(raw);
                chevronExpanded = paintChevron && src.isTreeExpanded(raw);
                chevronX = indent + 2;   // 镜像 C7 指示 chevron 的 +2 内缩（命中带内）
                setBorder(treeCellBorder(src.depthOf(raw)));   // F08：按深度共享（同深度恒同值）
                return this;
            }
            setText(text);
            paintChevron = expandable() && mc == 0;
            chevronExpanded = paintChevron && src.isExpanded(bridge.rawRowOf(mr));
            chevronX = 2;
            setBorder(paintChevron ? CELL_BORDER_PAD_BTN : CELL_BORDER_PAD);   // F08：共享实例
            setToolTipText(getPreferredSize().width > t.getColumnModel().getColumn(column).getWidth()
                - 2 * CELL_PAD_X - (paintChevron ? EXPAND_BTN_W : 0) ? text : null);
            return this;
        }

        private void configureDataCell(CoreTable ct, int row, int mc) {
            setOpaque(false);
            setBackground(null);
            // 格级自定义底色（2026-11-05 批一）：行底由行绘制层承担（plainRowBase 链），
            // 格色经 renderer 不透明化自绘——优先级最高（格色 > 行色 > Status > 斑马纹），
            // 选中/hover 行底在格底下不可见属裁定内（显式格色=最后意图）
            int mr = ct.convertRowIndexToModel(row);
            int raw = bridge.isExpandedRow(mr) ? -1 : bridge.rawRowOf(mr);
            if (raw >= 0) {
                Color cb = cellBgOverlay.get(cellBgKey(raw, mc));
                if (cb != null) {
                    setOpaque(true);
                    setBackground(cb);
                }
            }
            setFont(cellFont);
            // 墨色族（2026-11-06 批三）：格墨 > 行墨 > 默认主题墨；自定义墨不对底派生——
            // 消费方选墨须自保对比度（AA 注释级要求，同批一底色族口径）
            Color fg = null;
            if (raw >= 0) {
                fg = cellFgOverlay.get(cellBgKey(raw, mc));
                if (fg == null) fg = rowFgOverlay.get(raw);
            }
            setForeground(fg != null ? fg : rowInk(row));
            setHorizontalAlignment(ct.swingAlign(src.getLeafColumns().get(mc)));
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (paintChevron)
                table.drawExpandChevron((Graphics2D) g, chevronX, getHeight() / 2, chevronExpanded, getForeground());
        }
    }

    /**
     * 单元格编辑器（双击进入；按列 {@link AstTableColumn.EditorType} 分派——P3 阶段三）：
     * TEXT=主题化 JTextField（现状）、NUMBER=JFormattedTextField（共享转换，非法输入不提交）、
     * CHECKBOX=JCheckBox（翻转即提交）、COMBO=JComboBox（选项 = 列元数据，选择即提交）、
     * DATE=AstDatePicker 弹层（编辑开始即弹，选即提交）。
     * 提交通路不变：Enter/Esc 为原生行为，提交仍写编辑覆盖层 + 通知 CellEditListener。
     */
    private class ElementCellEditor extends DefaultCellEditor {
        /** 当前编辑列类型（每次进入编辑按列元数据刷新）。 */
        private AstTableColumn.EditorType currentType = AstTableColumn.EditorType.TEXT;
        /** NUMBER 编辑组件（懒建复用；Enter 提交经 delegate，与 DefaultCellEditor(JTextField) 同装配）。 */
        private JFormattedTextField numberField;
        /** CHECKBOX 编辑组件（懒建复用；翻转即提交经 delegate，与 DefaultCellEditor(JCheckBox) 同装配）。 */
        private JCheckBox checkbox;
        /** COMBO 编辑组件（懒建复用；选择即提交经 delegate，与 DefaultCellEditor(JComboBox) 同装配）。 */
        private JComboBox combo;
        /** DATE 编辑组件（懒建复用；AstDatePicker 弹层，选即提交）。 */
        private AstDatePicker datePicker;

        ElementCellEditor() { super(new JTextField()); setClickCountToStart(2); }

        @Override public Component getTableCellEditorComponent(JTable t, Object value,
                boolean isSelected, int row, int column) {
            int leaf = t.convertColumnIndexToModel(column);
            AstTableColumn col = (leaf >= 0 && leaf < src.leafCount())
                ? src.getLeafColumns().get(leaf) : null;
            currentType = col != null ? col.getEditorType() : AstTableColumn.EditorType.TEXT;
            Theme theme = th();
            switch (currentType) {
                case NUMBER: {
                    if (numberField == null) {
                        numberField = new JFormattedTextField();
                        numberField.setFormatterFactory(new javax.swing.text.DefaultFormatterFactory(
                            new ColumnNumberFormatter()));
                        numberField.addActionListener(delegate);
                    }
                    numberField.setText(value == null ? "" : String.valueOf(value));
                    styleEditorField(numberField, theme);
                    return numberField;
                }
                case CHECKBOX: {
                    if (checkbox == null) checkbox = new JCheckBox();
                    checkbox.removeItemListener(delegate);   // 装配期先摘：setSelected 不误触发提交
                    checkbox.setSelected(Boolean.TRUE.equals(value));
                    checkbox.setHorizontalAlignment(SwingConstants.CENTER);
                    checkbox.setFont(cellFont);
                    checkbox.setOpaque(false);
                    checkbox.addItemListener(delegate);      // 翻转即提交
                    return checkbox;
                }
                case COMBO: {
                    if (combo == null) combo = new JComboBox();
                    combo.removeActionListener(delegate);    // 装配期先摘：setSelectedItem 不误触发提交
                    combo.removeAllItems();
                    String[] opts = col.getComboOptions();
                    for (String o : opts) combo.addItem(o);
                    Object curSel;                            // 当前值不在选项中则不预选（装配期不抛）
                    try { curSel = convertEditorValue(AstTableColumn.EditorType.COMBO, value, col); }
                    catch (java.text.ParseException e) { curSel = null; }
                    combo.setSelectedItem(curSel);
                    combo.setFont(cellFont);
                    combo.setBackground(theme.getFillBlank());
                    combo.setForeground(ElementTheme.composite(theme.getTextPrimary(), theme.getFillBlank()));
                    combo.addActionListener(delegate);       // 选择即提交
                    return combo;
                }
                case DATE: {
                    if (datePicker == null) {
                        datePicker = new AstDatePicker();
                        datePicker.setDateChangeListener(new Consumer<LocalDate>() {
                            /**
                             * DATE 编辑器选即提交：日期选定即停止编辑器（回写值并结束编辑）。
                             *
                             * @param d 选定的日期（未使用）
                             */
                            public void accept(LocalDate d) { stopCellEditing(); }   // 选即提交
                        });
                    }
                    datePicker.clear();
                    if (value instanceof LocalDate) datePicker.setDate((LocalDate) value);
                    else {
                        String s = String.valueOf(value == null ? "" : value).trim();
                        if (!s.isEmpty()) {
                            try { datePicker.setDate(LocalDate.parse(s)); } catch (Exception ignore) { }
                        }
                    }
                    // 弹层延迟一拍打开：getTableCellEditorComponent 时组件尚未 add（AnimatedPopup
                    // 的 show 需窗口锚点），而 add 后紧接着的 validate/repaint 产生的层级事件会被
                    // 弹层上下文监听当作「宿主移动」误判 dismiss——等编辑器落位后的下一事件拍再弹。
                    // 已摘除（父为 null）则跳过（取消/提交先于本拍到达的收尾守卫）。
                    SwingUtilities.invokeLater(new Runnable() {
                        /**
                         * 编辑器落位后下一事件拍弹开日期选择弹层（规避层级事件误判 dismiss；组件已摘除或弹层已打开则跳过）。
                         */
                        public void run() {
                            if (datePicker.getParent() != null && !datePicker.isOpen()) {
                                datePicker.showDatePicker();   // 离屏自检：无窗口，open 置位、弹层本体静默跳过
                            }
                        }
                    });
                    return datePicker;
                }
                default: {
                    JTextField tf = (JTextField) super.getTableCellEditorComponent(t, value, isSelected, row, column);
                    styleEditorField(tf, theme);
                    return tf;
                }
            }
        }

        /** 编辑文本框主题化（TEXT/NUMBER 共用；现状样式原样保留）。 */
        private void styleEditorField(JTextField tf, Theme theme) {
            tf.setFont(cellFont);
            tf.setBackground(theme.getFillBlank());
            tf.setForeground(ElementTheme.composite(theme.getTextPrimary(), theme.getFillBlank()));
            tf.setCaretColor(ElementTheme.composite(theme.getTextPrimary(), theme.getFillBlank()));
            tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.getPrimary(), 1),
                BorderFactory.createEmptyBorder(0, CELL_PAD_X - 2, 0, CELL_PAD_X - 2)));
        }

        /**
         * 提交值类型化：NUMBER=共享转换数值（commitEdit 已在 stopCellEditing 校验）、
         * CHECKBOX=Boolean、COMBO=选中选项（String）、DATE=LocalDate（未选回落空串）、
         * TEXT=现状（原值为 Number 时按构造器重建，模型值类型稳定）。
         */
        @Override public Object getCellEditorValue() {
            switch (currentType) {
                case NUMBER:  return numberField.getValue();
                case CHECKBOX: return Boolean.valueOf(checkbox.isSelected());
                case COMBO:   return combo.getSelectedItem();
                case DATE:
                    LocalDate d = datePicker.getDate();
                    return d != null ? d : "";
                default:
                    Object v = super.getCellEditorValue();   // String
                    try {
                        int er = table.getEditingRow(), ec = table.getEditingColumn();
                        if (er >= 0 && ec >= 0 && v instanceof String) {
                            Object cur = table.getValueAt(er, ec);
                            if (cur != null && cur instanceof Number) {
                                java.lang.reflect.Constructor<?> ctor =
                                    cur.getClass().getConstructor(String.class);
                                Object rebuilt = ctor.newInstance((String) v);
                                if (rebuilt != null) return rebuilt;
                            }
                        }
                    } catch (Exception ignore) {
                        // 转换失败按原字符串提交（GenericEditor 宽松版）
                    }
                    return v;
            }
        }

        /**
         * 提交闸门：NUMBER 非法输入（共享转换 parse 失败）返回 false 拒绝提交——
         * 编辑器未停止、值不变（JTable 原生不提交语义）；其余类型直接提交。
         */
        @Override public boolean stopCellEditing() {
            if (currentType == AstTableColumn.EditorType.NUMBER && numberField != null) {
                try {
                    numberField.commitEdit();
                } catch (java.text.ParseException e) {
                    return false;   // 非法输入不提交（编辑器未停止、值不变）
                }
            }
            return super.stopCellEditing();
        }

        /** Esc 取消：DATE 弹层随编辑取消一并收起（其余类型原生行为）。 */
        @Override public void cancelCellEditing() {
            if (currentType == AstTableColumn.EditorType.DATE && datePicker != null) {
                datePicker.hideDatePicker();
            }
            super.cancelCellEditing();
        }
    }

    /**
     * NUMBER 列编辑格式器（P3 阶段三）：字符串解析走共享类型转换
     * {@link #convertEditorValue}（Ruling-2 单一来源——与矩形粘贴校验同一语义）；
     * 允许编辑中间态（不逐键校验），提交时由 {@code stopCellEditing} 统一闸门。
     */
    private static final class ColumnNumberFormatter extends javax.swing.text.NumberFormatter {
        ColumnNumberFormatter() {
            super();
            setAllowsInvalid(true);          // 允许编辑中间态，提交时统一校验
            setCommitsOnValidEdit(false);    // 不逐键提交，仅 stopCellEditing 时
        }
        @Override public Object stringToValue(String text) throws java.text.ParseException {
            if (text == null || text.trim().isEmpty()) return "";   // 空串 = 清格（与粘贴口径一致）
            return convertEditorValue(AstTableColumn.EditorType.NUMBER, text, null);
        }
    }

    /** Element 表头渲染器：无边框、fillBase 底、底 1px 分隔、排序 chevron（读 src 排序态）；
     *  有组列时标题与 chevron 下移到叶子行带（组行由 {@link CoreHeader} 叠加绘制）；
     *  标题文字避让右侧操作图标带（P1 §1.1：超宽省略号截断 + tooltip 完整标题）。 */
    private class ElementHeaderRenderer extends DefaultTableCellRenderer {
        private int leafForPaint = -1;

        ElementHeaderRenderer() {
            setOpaque(true);
            setBorder(BorderFactory.createEmptyBorder(0, CELL_PAD_X, 0, CELL_PAD_X));
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
            setFont(headerFont);
            setBackground(headerBg());
            setForeground(headerInk());
            leafForPaint = t.convertColumnIndexToModel(column);
            setHorizontalAlignment(((CoreTable) t).swingAlign(src.getLeafColumns().get(leafForPaint)));
            // T2：有组列时顶部让出组行高度，默认垂直居中的标题/文字落位到叶子行带
            // P1 §1.1 R1 快修：非左对齐的锚点在右缘——右边距必须加上图标带宽，否则
            // 省略后的串仍锚在 w−CELL_PAD_X，尾部压进图标带（RIGHT 对齐必现；CENTER
            // 极端情况下 ~1px）。左对齐锚点在左缘，带宽度已由 availW 扣除，无需加。
            int band = headerIconBandWidth(leafForPaint,
                    t.getColumnModel().getColumn(column).getWidth());
            int rightPad = CELL_PAD_X
                    + (((CoreTable) t).swingAlign(src.getLeafColumns().get(leafForPaint))
                       != SwingConstants.LEFT ? band : 0);
            setBorder(BorderFactory.createEmptyBorder(groupRowHeight(), CELL_PAD_X, 0, rightPad));
            // P1 §1.1：文字可用宽避让右侧操作图标带（漏斗 + 排序 chevron，按列实际启用能力
            // 预留）；超宽省略号截断（AstSelect.ellipsize 同式 clipText），截断时 tooltip 提供
            // 完整标题（内容显示硬规则：不硬裁剪、全名可达）。
            int w = t.getColumnModel().getColumn(column).getWidth();
            int availW = Math.max(0, w - 2 * CELL_PAD_X - headerIconBandWidth(leafForPaint, w));
            String full = value == null ? "" : String.valueOf(value);
            java.awt.FontMetrics fm = getFontMetrics(getFont());
            if (availW <= 0) {
                setText("");   // 图标带 ≥ 文字区（极窄列）：图标优先，标题整体经 tooltip 可达
                setToolTipText(full.isEmpty() ? null : full);
            } else {
                String clipped = AstTableCore.this.table.clipText(fm, full, availW);
                setText(clipped);
                setToolTipText(fm.stringWidth(full) > availW ? full : null);
            }
            return this;
        }

        /**
         * 表头右侧操作图标带宽（P1 §1.1，按列实际启用能力预留）：漏斗恒启用（列宽 ≥
         * {@link #FUNNEL_MIN_W}，P1-C③ 口径），排序 chevron 按列 sortable；带宽 =
         * 槽宽×启用个数 + {@link #HEADER_ICON_GAP}（槽宽与 {@code paintComponent} 的
         * 图标绘制坐标同源）。
         */
        private int headerIconBandWidth(int leaf, int w) {
            int slots = 0;
            if (w >= FUNNEL_MIN_W) slots += HEADER_FUNNEL_SLOT;
            if (src.getLeafColumns().get(leaf).sortable) slots += HEADER_CHEVRON_SLOT;
            return slots == 0 ? 0 : slots + HEADER_ICON_GAP;
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            int w = getWidth(), h = getHeight();
            g2.setColor(headerSeparator());
            g2.drawLine(0, h - 1, w, h - 1);
            if (leafForPaint < 0 || leafForPaint >= src.leafCount()) return;
            AstTableColumn leaf = src.getLeafColumns().get(leafForPaint);
            // 漏斗入口（P1-C③）：右缘 w−30，为排序 chevron（w−14）让位；窄列（<44）不画。
            // 置于 sortable 早退之前——漏斗为每列入口，与该列可否排序无关。
            // 双色态：该列有筛选 query → primary，无 → placeholder（inactive 豁免，同中性 chevron 裁定）。
            // 组列表头 cy 口径与 chevron 一致（叶子行带内垂直居中）。
            if (w >= FUNNEL_MIN_W) {
                String q = filterQueries.get(leafForPaint);
                Color fc = (q != null) ? filterFunnelInk() : th().getTextPlaceholder();
                Graphics2D gi = (Graphics2D) g2.create();
                gi.translate(w - 30, groupRowHeight() + (h - groupRowHeight() - 12) / 2);
                AstIcon.paintIcon(gi, AstIcon.Type.FILTER_FILLED, fc, 12, 0f);
                gi.dispose();
            }
            if (!leaf.sortable) return;
            AstTableModel.SortDir d = (src.getSortLeaf() == leafForPaint)
                ? src.getSortDir() : AstTableModel.SortDir.NONE;
            int cy = groupRowHeight() + (h - groupRowHeight()) / 2;   // T2：chevron 画在叶子行带内
            int cx = w - 14;
            if (d == AstTableModel.SortDir.ASC) {
                g2.setColor(headerInk());
                g2.drawLine(cx - 4, cy + 2, cx, cy - 2);
                g2.drawLine(cx, cy - 2, cx + 4, cy + 2);
            } else if (d == AstTableModel.SortDir.DESC) {
                g2.setColor(headerInk());
                g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
            } else {
                // 中性 chevron（非活动态；WCAG inactive 组件豁免，与旧表头浅箭头同裁定）
                g2.setColor(ElementTheme.lerp(headerInk(), headerBg(), 0.55f));
                g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
            }
        }
    }

    // ===================== Self-check =====================

    /** 四主题矩阵。 */
    private static final String[] ALL_THEMES = {
        "element-light", "element-dark"
    };

    /**
     * 运行内核自检（需 {@code java -ea}，EDT 上执行）。
     * 覆盖：构造守卫、基础装配、键盘导航（合成方向键）、Ctrl/Shift 多选（合成事件）、
     * 双击编辑 + Enter 回写 + Esc 取消、排序（表头点击循环 + setSort API +
     * 排序后展开行仍紧跟其数据行）、过滤（可见行数 + RowFilter 语义 + 展开行跟随）、
     * 展开（指示点击 → 展开行出现且行高 80、展开行不可选）、
     * 斑马纹/选中/分隔线/表头像素断言、多级表头装配（有组两行高/无组单行，T2）、
     * 表头文字避让图标带（P1 §1.1：省略号截断 + 无交叠 + tooltip 完整标题）、
     * 行展开详情整行（P1 §1.2：详情宽 == 滚动区宽、冻结组合像素、滚动联动）、
     * 行拖拽排序（开关闭环、5px 阈值防误触、重排+回调、原位 no-op、筛选门控、
     * 展开详情行跳过、被拖行淡染 + 插入线像素、光标复位；对比度随四主题矩阵）、
     * 四主题对比度矩阵 + 深色主题离屏绘制。
     */
    /**
     * 单元格值展示文本（2026-11-30 审计 #15）：java.util.Date / java.time.temporal.Temporal
     * 按 ISO 日期（或日期时间）格式化——原 String.valueOf 对 Date 渲染英文长串
     * （"Thu Jan 01 08:00:00 CST 1970"，窄列硬裁）；其余类型维持 String.valueOf。
     */
    private static String displayText(Object value) {
        if (value == null) return "";
        if (value instanceof java.util.Date) {
            return new java.text.SimpleDateFormat("yyyy-MM-dd").format((java.util.Date) value);
        }
        if (value instanceof java.time.LocalDate) return value.toString();
        if (value instanceof java.time.LocalDateTime) return value.toString().replace('T', ' ');
        return String.valueOf(value);
    }

    static void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try { runSelfCheck(); } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 筛选弹层残留回归（2026-11-28 用户实测：关闭后遗留半透明黑色框）----
        // 修复前 closeFilterPopover 启动 220ms 淡出的同时把 0×0 锚点从表头移除——锚点 removeNotify
        // 触发 AnimatedPopup「宿主树拆除」守卫，摘壳回调被取消，弹层壳连同全强度阴影贴图残留原地。
        // 本块在主线程自包含运行（EDT 内无法边等动画边断言：EDT 阻塞会冻结动画时钟）：
        // 真窗开面板 → 关闭 → 主线程等待 + EDT 泵 → 分层窗格无 AnimatedPopup 残留 + 锚点已摘除。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            final Throwable[] rErr = {null};
            final AstTableCore[] coreH = {null};
            final JFrame[] frameH = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstTableModel m = new AstTableModel(Arrays.asList(
                            new AstTableColumn("N", 120), new AstTableColumn("A", 120)));
                    m.addRow("a", "28");
                    m.addRow("b", "22");
                    AstTableCore core = new AstTableCore(m);
                    core.refresh();
                    JFrame f = new JFrame("filter residue SC");
                    f.getContentPane().add(core);
                    f.setSize(640, 480);
                    f.setVisible(true);
                    coreH[0] = core;
                    frameH[0] = f;
                }});
                final AstTableCore core = coreH[0];
                final JFrame f = frameH[0];
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    java.awt.Rectangle hr = core.table.getTableHeader().getHeaderRect(1);
                    press(core.table.getTableHeader(), hr.x + hr.width - 24, 18, 1, 0);   // 漏斗中心命中
                }});
                assert core.filterPopover != null && core.filterPopover.isOpen()
                        : "残留钉前置：漏斗命中应打开筛选面板";
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { core.closeFilterPopover(); }});
                long deadline = System.currentTimeMillis() + 1500;
                int left;
                do {
                    Thread.sleep(25);
                    final int[] cnt = {0};
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        countAnimatedPopups(f.getRootPane().getLayeredPane(), cnt);
                    }});
                    left = cnt[0];
                } while (left != 0 && System.currentTimeMillis() < deadline);
                assert left == 0
                        : "残留钉：淡出完成后分层窗格不得残留 AnimatedPopup 壳（半透明黑框根因）, 残留 " + left;
                Thread.sleep(60);   // afterHidden（拆锚点）同拍落地
                final int[] anchors = {0};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    anchors[0] = core.filterPopoverAnchorParentCount();
                }});
                assert anchors[0] == 0 : "残留钉：淡出完成后 0×0 锚点应已从表头摘除, 残留 " + anchors[0];
            } catch (Throwable t) {
                rErr[0] = t;
            } finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (frameH[0] != null) frameH[0].dispose();
                } }); } catch (Throwable ignored) { }
            }
            if (rErr[0] != null) throw new RuntimeException(rErr[0]);
        }
        System.out.println("AstTableCore self-check OK");
    }

    private static void runSelfCheck() {
        // --- 构造守卫 ---
        boolean threw = false;
        try { new AstTableCore(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null src 应抛 IllegalArgumentException";
        threw = false;
        try { new AstTableCore(m1()).setSort(0, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null dir 应抛";
        threw = false;
        try { new AstTableCore(m1()).setSelectionMode(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null mode 应抛";
        threw = false;
        try { new AstTableCore(m1()).setRowExpandText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null expandText 应抛";
        threw = false;
        try { new AstTableCore(m1()).setRowExpandRenderer(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null expandRenderer 应抛";
        threw = false;
        try { new AstTableCore(m1()).setFilter(9, "x"); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setFilter 越界应抛";
        threw = false;
        try { new AstTableCore(m1()).setSelectedRow(99); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setSelectedRow 越界应抛";

        // --- 基础装配 ---
        AstTableModel m = m3();
        final AstTableCore core = new AstTableCore(m);
        CoreTable t = core.table;
        core.refresh();
        assert t.getRowCount() == 3 : "3 数据行, got " + t.getRowCount();
        assert t.getColumnCount() == 3 : "3 列";
        assert "张三".equals(t.getValueAt(0, 0)) && Integer.valueOf(34).equals(t.getValueAt(1, 1))
            : "值经桥";
        assert t.getRowHeight() == 32 && t.getRowHeight(0) == 32 : "默认档行高 32";
        assert !t.getShowHorizontalLines() && !t.getShowVerticalLines() : "无网格线";
        assert t.getIntercellSpacing().width == 0 && t.getIntercellSpacing().height == 0 : "0 间距";
        assert t.getFillsViewportHeight() : "fillsViewportHeight";
        assert core.getSelectedRow() == -1 : "初始无选中";
        assert t.getTableHeader().getDefaultRenderer() != null : "Element 表头渲染器已装";
        for (int c = 0; c < 3; c++) assert !core.sorterIsSortable(c) : "所有列 sorter setSortable(false)";
        // T2 回归口径：无组列表头单行（高度 = tier 行高，组行高 0）
        assert !core.hasGroups() && core.headerHeight() == 36 && core.groupRowHeight() == 0
            : "T2 无组列表头单行（高度 = 行高 36）, got " + core.headerHeight();

        // --- T2: 多级表头内核装配（组列 → 表头两行高；像素/交互断言在门面 selfCheck）---
        AstTableModel gm = new AstTableModel(Arrays.asList(
            new AstTableColumn("N", 100),
            new AstTableColumn("G", Arrays.asList(new AstTableColumn("a", 100), new AstTableColumn("b", 80)))));
        AstTableCore gc = new AstTableCore(gm);
        gc.refresh();
        assert gc.hasGroups() : "T2 组列识别";
        assert gc.headerHeight() == 72 && gc.groupRowHeight() == 36
            : "T2 有组表头高度 = 2×行高, got " + gc.headerHeight();
        assert gc.table.getTableHeader().getPreferredSize().height == 72 : "T2 表头 preferred 高度同步";
        assert gc.table.getTableHeader() instanceof CoreHeader : "T2 内核装配 CoreHeader";
        gc.setSort(1, AstTableModel.SortDir.ASC);   // 组子列排序照常（叶子列口径不变）
        assert gm.getSortLeaf() == 1 : "T2 组子列经 setSort 可排序（叶子口径不变）";

        // 尺寸/布局（像素与鼠标事件的前提）
        t.setSize(500, 96);
        t.doLayout();
        JTableHeader hd = t.getTableHeader();
        hd.setSize(500, 36);

        // --- 键盘导航（合成方向键 → 同一 Action 路径）---
        core.setSelectedRow(0);
        assert core.getSelectedRow() == 0;
        key(t, "DOWN", "selectNextRow");
        assert core.getSelectedRow() == 1 : "DOWN 后选中桥行 1, got " + core.getSelectedRow();
        key(t, "UP", "selectPreviousRow");
        assert core.getSelectedRow() == 0 : "UP 后回桥行 0";
        key(t, "ctrl DOWN", "selectNextRowChangeLead");
        assert core.getSelectedRow() == 0 : "Ctrl+Down 移动前导不改选中";

        // --- Ctrl/Shift 多选（合成事件）---
        core.setSelectionMode(AstTableModel.SelectionMode.MULTIPLE);
        assert t.getSelectionModel().getSelectionMode() == ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
            : "MULTIPLE 映射 MULTIPLE_INTERVAL_SELECTION";
        core.setSelectionMode(AstTableModel.SelectionMode.SINGLE);
        assert t.getSelectionModel().getSelectionMode() == ListSelectionModel.SINGLE_SELECTION
            : "SINGLE 映射 SINGLE_SELECTION";
        core.setSelectionMode(AstTableModel.SelectionMode.MULTIPLE);
        core.setSelectedRow(0);
        key(t, "shift DOWN", "selectNextRowExtendSelection");
        key(t, "shift DOWN", "selectNextRowExtendSelection");
        assert Arrays.equals(core.getSelectedRows(), new int[]{0, 1, 2})
            : "Shift+Down 连续扩展到全选, got " + Arrays.toString(core.getSelectedRows());
        // Ctrl/Cmd+点击（合成鼠标事件，toggle 语义；修饰键按平台菜单快捷键掩码，见 multiSelectMods）
        press(t, 460, 2 * 32 + 16, 1, multiSelectMods());
        assert Arrays.equals(core.getSelectedRows(), new int[]{0, 1})
            : "Ctrl/Cmd 点已选行 2 = 取消勾选, got " + Arrays.toString(core.getSelectedRows());
        press(t, 460, 2 * 32 + 16, 1, multiSelectMods());
        assert Arrays.equals(core.getSelectedRows(), new int[]{0, 1, 2}) : "Ctrl/Cmd 再点行 2 恢复勾选";
        core.clearSelection();

        // --- 批量选择 setSelectedRows（2.0 特性补齐 T1）---
        core.setSelectedRows(new int[]{0, 2});
        assert Arrays.equals(core.getSelectedRows(), new int[]{0, 2})
            : "批量选择 {0,2}, got " + Arrays.toString(core.getSelectedRows());
        core.setSelectedRows(new int[]{});
        assert core.getSelectedRow() == -1 && core.getSelectedRows().length == 0 : "空数组清空选择";
        threw = false;
        try { core.setSelectedRows(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSelectedRows(null) 应抛 IAE";
        threw = false;
        try { core.setSelectedRows(new int[]{0, 99}); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setSelectedRows 越界应抛";
        core.clearSelection();

        // --- 编辑：双击进入 + Enter 回写 + Esc 取消 ---
        final int[] editEvents = {0};
        final Object[] editArgs = new Object[4];
        core.setCellEditListener(new CellEditListener() {
            /**
             * 自检探针：记录编辑事件计数与最近一次参数（rawRow/leafCol/oldVal/newVal）。
             *
             * @param rawRow 数据行 raw 下标
             * @param leafCol 叶列下标
             * @param oldVal 编辑前值
             * @param newVal 编辑后值
             */
            public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                editEvents[0]++;
                editArgs[0] = rawRow; editArgs[1] = leafCol; editArgs[2] = oldVal; editArgs[3] = newVal;
            }
        });
        press(t, 260, 1 * 32 + 16, 1, 0);
        assert !t.isEditing() : "单击不进入编辑";
        press(t, 260, 1 * 32 + 16, 2, 0);
        assert t.isEditing() : "双击进入编辑";
        assert t.getEditorComponent() instanceof JTextField : "默认编辑器为文本框";
        JTextField etf = (JTextField) t.getEditorComponent();
        assert "34".equals(etf.getText()) : "编辑器显示当前值, got " + etf.getText();
        etf.setText("36");
        t.getCellEditor().stopCellEditing();   // Enter 的提交路径（DefaultCellEditor.stopCellEditing）
        assert !t.isEditing() : "Enter 后退出编辑";
        assert Integer.valueOf(36).equals(t.getValueAt(1, 1)) : "提交后取值 = 新值（覆盖层）";
        assert Integer.valueOf(34).equals(m.getValueAtView(1, 1))
            : "AstTableModel 本体不变（无写 API，覆盖层语义）";
        assert editEvents[0] == 1 && Integer.valueOf(1).equals(editArgs[0])
            && Integer.valueOf(1).equals(editArgs[1]) && Integer.valueOf(34).equals(editArgs[2])
            && Integer.valueOf(36).equals(editArgs[3]) : "编辑监听收到 raw 行/列/新旧值";
        // Esc 取消
        press(t, 260, 1 * 32 + 16, 2, 0);
        assert t.isEditing() : "再次双击进入编辑";
        etf = (JTextField) t.getEditorComponent();
        etf.setText("999");
        t.getCellEditor().cancelCellEditing();  // Esc 的取消路径
        assert !t.isEditing() : "Esc 后退出编辑";
        assert Integer.valueOf(36).equals(t.getValueAt(1, 1)) : "Esc 不回写";
        assert editEvents[0] == 1 : "Esc 不触发提交监听";
        core.setEditingEnabled(false);
        assert !t.isCellEditable(0, 0) : "编辑开关关闭";
        core.setEditingEnabled(true);

        // --- 排序：表头点击循环 升→降→无 ---
        int col1Center = 300;   // 列 1（age，200..400）中部
        press(hd, col1Center, 18, 1, 0);
        assert m.getSortLeaf() == 1 && m.getSortDir() == AstTableModel.SortDir.ASC
            : "表头点击 1 次 → 升序, got " + m.getSortLeaf() + "/" + m.getSortDir();
        assert Integer.valueOf(22).equals(t.getValueAt(0, 1)) : "升序首行年龄 22";
        assert core.sortApplyCount == 1 : "sortApplyCount 经表头点击累计";
        press(hd, col1Center, 18, 1, 0);
        assert m.getSortDir() == AstTableModel.SortDir.DESC : "第 2 次 → 降序";
        assert Integer.valueOf(36).equals(t.getValueAt(0, 1)) : "降序首行年龄 36（李四，已编辑值参与排序视图）";
        press(hd, col1Center, 18, 1, 0);
        assert m.getSortDir() == AstTableModel.SortDir.NONE : "第 3 次 → 无排序";
        assert "张三".equals(t.getValueAt(0, 0)) : "无序还原插入序";
        // setSort API（门面路径）
        core.setSort(1, AstTableModel.SortDir.ASC);
        assert core.sortApplyCount == 4 && Integer.valueOf(22).equals(t.getValueAt(0, 1));
        // 不可排序列点击无效
        press(hd, 100, 18, 1, 0);
        assert m.getSortLeaf() == 1 : "不可排序列（列 0）点击不改变排序";

        // --- 展开：指示点击 → 展开行出现、行高 80、不可选（全新内核，隔离排序/编辑副作用）---
        AstTableModel m2 = m3();
        final AstTableCore core2 = new AstTableCore(m2);
        CoreTable t2 = core2.table;
        core2.refresh();
        t2.setSize(500, 96);
        t2.doLayout();
        core2.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（文本 renderer 路径）：「展开#raw行号」。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "展开#" + r; }
        });
        assert core2.expandable();
        press(t2, 4, 16, 1, 0);   // 桥行 0（张三）列 0 行首指示区
        assert t2.getRowCount() == 4 : "展开后 4 行, got " + t2.getRowCount();
        assert core2.bridge.isExpandedRow(1) : "桥行 1 为展开详情行";
        assert t2.getRowHeight(1) == 80 : "展开行高 80, got " + t2.getRowHeight(1);
        assert t2.getRowHeight(0) == 32 && t2.getRowHeight(2) == 32 : "数据行高仍 32";
        assert "展开#0".equals(t2.getValueAt(1, 0)) : "展开文本经桥取值";
        assert "".equals(t2.getValueAt(1, 2)) : "展开行非 0 列空白";
        assert core2.getSelectedRow() == -1 : "指示点击不产生选中（旧语义）";
        // 点击展开区：吞掉（不选不编辑）
        core2.setSelectedRow(0);
        press(t2, 100, 32 + 40, 1, 0);
        assert core2.getSelectedRow() == 0 : "展开区点击不改选中";
        // 展开行不可选：直接选/区间选/键盘按方向跳过
        core2.clearSelection();
        core2.setSelectedRow(1);
        assert core2.getSelectedRow() == -1 : "选中展开详情行被忽略";
        core2.setSelectedRow(0);
        key(t2, "DOWN", "selectNextRow");
        assert core2.getSelectedRow() == 2 : "DOWN 跳过展开行到桥行 2, got " + core2.getSelectedRow();
        key(t2, "UP", "selectPreviousRow");
        assert core2.getSelectedRow() == 0 : "UP 向上跳过展开行回桥行 0";
        core2.setSelectionMode(AstTableModel.SelectionMode.MULTIPLE);
        t2.addRowSelectionInterval(0, 2);
        assert Arrays.equals(core2.getSelectedRows(), new int[]{0, 2})
            : "区间选择拆掉展开行, got " + Arrays.toString(core2.getSelectedRows());
        core2.clearSelection();
        // 批量选择跳过展开详情行（2.0 T1）
        core2.setSelectedRows(new int[]{0, 1, 3});
        assert Arrays.equals(core2.getSelectedRows(), new int[]{0, 3})
            : "批量选择跳过展开详情行(桥行1), got " + Arrays.toString(core2.getSelectedRows());
        assert !core2.isRowSelected(1) : "批量选择后展开详情行仍未选中";
        core2.clearSelection();
        // Ctrl+A 全选：数据行全选、展开行仍被排除（M3-5）
        key(t2, "ctrl A", "selectAll");
        assert Arrays.equals(core2.getSelectedRows(), new int[]{0, 2, 3})
            : "Ctrl+A 全选数据行且排除展开行, got " + Arrays.toString(core2.getSelectedRows());
        assert !core2.isRowSelected(1) : "Ctrl+A 后展开详情行不可被选中";
        core2.clearSelection();
        // Shift 跨展开行区间：数据行连续选中、展开行被排除（M3-5，经真实 Action 路径）
        core2.setSelectedRow(0);
        key(t2, "shift DOWN", "selectNextRowExtendSelection");
        assert Arrays.equals(core2.getSelectedRows(), new int[]{0, 2})
            : "Shift 跨展开行区间选中 {0,2}, got " + Arrays.toString(core2.getSelectedRows());
        key(t2, "shift DOWN", "selectNextRowExtendSelection");
        assert Arrays.equals(core2.getSelectedRows(), new int[]{0, 2, 3})
            : "Shift 继续扩展到 {0,2,3}, got " + Arrays.toString(core2.getSelectedRows());
        core2.clearSelection();
        // 排序后展开行仍紧跟其数据行
        core2.setSort(1, AstTableModel.SortDir.DESC);
        assert expandAdjacencyHolds(core2) : "排序后展开详情行必须紧跟其数据行";
        core2.setSort(1, AstTableModel.SortDir.NONE);
        assert expandAdjacencyHolds(core2) : "无序时展开详情行紧跟其数据行";
        // 组件 renderer 路径
        core2.setRowExpandRenderer(new Function<Integer, JComponent>() {
            /**
             * 自检展开详情组件（renderer 路径）：返回占位 JLabel。
             *
             * @param r 数据行 raw 下标
             * @return 占位组件
             */
            public JComponent apply(Integer r) { return new JLabel("组件#" + r); }
        });
        assert t2.getRowCount() == 4 && core2.bridge.isExpandedRow(1) : "组件 renderer 下展开行仍在";
        core2.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（指示点击收起/再展开回归探针）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "展开#" + r; }
        });
        press(t2, 4, 16, 1, 0);   // 收起
        assert t2.getRowCount() == 3 : "指示点击收起";

        // --- Shift 扩展/收缩跨展开详情行（H1 终审修复回归；4 数据行 + raw1 展开 → 详情行在桥行 2）---
        // 失败现场（修复前）：内核把 lead 钉在「最后一个数据段末尾」且 changeSelection 按 anchor
        // 判方向，JTable 的 selectPreviousRowExtendSelection 用 lead-1 定位，故 Shift+Up 收缩
        // 永远撞回同一行（[0,1,3,4] → [0,1,3] 后卡死）。
        AstTableModel m4 = m4();
        final AstTableCore core4 = new AstTableCore(m4);
        CoreTable t4 = core4.table;
        core4.refresh();
        t4.setSize(500, 5 * 32);
        t4.doLayout();
        core4.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（H1 Shift 扩展/收缩跨详情行回归探针）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "D" + r; }
        });
        m4.toggleExpanded(1);
        core4.refresh();
        assert t4.getRowCount() == 5 && core4.bridge.isExpandedRow(2)
            : "4 数据行 + raw1 展开：详情行在桥行 2, got rows=" + t4.getRowCount();
        core4.setSelectionMode(AstTableModel.SelectionMode.MULTIPLE);
        core4.setSelectedRow(0);
        key(t4, "shift DOWN", "selectNextRowExtendSelection");
        key(t4, "shift DOWN", "selectNextRowExtendSelection");
        key(t4, "shift DOWN", "selectNextRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0, 1, 3, 4})
            : "Shift+Down ×3 跨展开行到 {0,1,3,4}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0, 1, 3})
            : "Shift+Up 收缩到 {0,1,3}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0, 1})
            : "Shift+Up 继续收缩跨展开行到 {0,1}（不得卡死）, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0})
            : "Shift+Up 收缩到 {0}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0}) : "Shift+Up 顶部钳制不动";
        // 从下方上行扩展跨展开行（lead 须随扩展端上移，否则每步都重算回同一区间）
        core4.clearSelection();
        core4.setSelectedRow(4);
        assert Arrays.equals(core4.getSelectedRows(), new int[]{4})
            : "选中桥行 4, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{3, 4})
            : "Shift+Up 上行扩展到 {3,4}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{1, 3, 4})
            : "Shift+Up 跨展开行扩展到 {1,3,4}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0, 1, 3, 4})
            : "Shift+Up 扩展到 {0,1,3,4}, got " + Arrays.toString(core4.getSelectedRows());
        key(t4, "shift UP", "selectPreviousRowExtendSelection");
        assert Arrays.equals(core4.getSelectedRows(), new int[]{0, 1, 3, 4}) : "Shift+Up 顶部钳制不越界";
        // 展开行仍不可选（新 lead 语义下不变量保持）
        assert !core4.isRowSelected(2) : "展开详情行仍不可选";
        core4.clearSelection();

        // --- 过滤：可见行数 + RowFilter 语义（列包含、多列 AND、展开行跟随）---
        press(t2, 4, 16, 1, 0);   // 重新展开桥行 0（张三 28）
        assert t2.getRowCount() == 4;
        core2.setFilter(1, "2");
        assert t2.getRowCount() == 3 : "年龄含 2 = 张三28/王五22 + 张三展开行, got " + t2.getRowCount();
        assert "张三".equals(t2.getValueAt(0, 0)) && "展开#0".equals(t2.getValueAt(1, 0))
            && "王五".equals(t2.getValueAt(2, 0)) : "过滤后行序与展开行位置";
        core2.setFilter(0, "王");
        assert t2.getRowCount() == 1 : "多列 AND：只剩王五, got " + t2.getRowCount();
        assert !core2.bridge.isExpandedRow(t2.convertRowIndexToModel(0)) : "可见行为数据行（张三展开行随隐）";
        core2.setFilter(0, "张");
        assert t2.getRowCount() == 2 : "只留张三 + 其展开行";
        assert core2.bridge.isExpandedRow(t2.convertRowIndexToModel(1)) : "展开详情行随数据行可见";
        core2.setFilter(0, null);
        assert core2.isFilterActive() && t2.getRowCount() == 3 : "null 查询清除该列条件后仍按年龄过滤";
        core2.clearFilter();
        assert !core2.isFilterActive() && t2.getRowCount() == 4 : "清筛选还原 4 行";
        assert expandAdjacencyHolds(core2) : "过滤解除后展开行仍紧跟";

        // --- 斑马纹 / 选中 / 分隔线 / 表头 像素断言（element-light）---
        AstTableModel pm = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 200), new AstTableColumn("B", 200)));
        pm.addRow("r0", "x");
        pm.addRow("r1", "x");
        pm.addRow("r2", "x");
        AstTableCore pc = new AstTableCore(pm);
        pc.refresh();
        CoreTable pt = pc.table;
        pt.setSize(400, 96);
        pt.doLayout();
        Color blank = pc.fillBlank(), zebra = pc.fillBase();
        BufferedImage img = new BufferedImage(400, 96, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        pt.paint(g2);
        assert rgbNear(img.getRGB(180, 16), blank) : "行 0 底 = fillBlank（斑马偶数行）";
        assert rgbNear(img.getRGB(180, 48), zebra) : "行 1 底 = fillBase（斑马纹）";
        Color sep = pc.rowSeparator();
        assert rgbNear(img.getRGB(180, 31), sep) : "行底 1px 分隔线";
        assert !rgbNear(img.getRGB(180, 63), sep) : "斑马行底无分隔线（旧规则）";
        // 选中行淡 accent 底
        pc.setSelectedRow(1);
        pt.paint(g2);
        assert rgbNear(img.getRGB(180, 48), pc.selectedBg()) : "选中行底 = primary 淡 accent";
        // hover 叠加
        pc.hoverRow = 0;
        pt.paint(g2);
        assert rgbNear(img.getRGB(180, 16), pc.hoverOverlay(blank)) : "hover 行底叠加";
        pc.hoverRow = -1;
        // --- 斑马纹 / 行 hover 高亮开关（门面承诺兑现：默认 true = 既有常开渲染——
        //     上方 4 条断言即默认态锁定值；setStripe(false)/setHighlightOnHover(false) 退素底/关叠加）---
        pc.setSelectedRow(-1);                        // 上方选中/hover 断言遗留，先清
        assert pc.getStripe() && pc.getHighlightOnHover()
            : "开关默认 true（= 既有常开渲染，默认态逐位不变）";
        BufferedImage swOn = shot(pt, 400, 96);       // 默认（开关全开）渲染基线
        pc.setStripe(false);
        assert !pc.getStripe() && pc.rowBackground(1).equals(pc.fillBlank())
            : "stripe off：奇数视图行底退 fillBlank";
        assert pc.hasRowSeparator(1) : "stripe off：行 1 补画行底分隔线（无带状对比后相邻行仍可分）";
        BufferedImage swOff = shot(pt, 400, 96);
        assert rgbNear(swOff.getRGB(180, 48), blank) : "stripe off：行 1 像素 = fillBlank";
        assert rgbNear(swOff.getRGB(180, 63), sep) : "stripe off：行 1 底分隔线像素";
        assert rgbNear(swOff.getRGB(180, 16), blank) && rgbNear(swOff.getRGB(180, 31), sep)
            : "stripe off：行 0（偶数）底与分隔线不变";
        // hover off：hoverRow 置位不再叠加；MOUSE_MOVED 追踪关闭（置位即清）
        pc.setHighlightOnHover(false);
        pc.hoverRow = 1;
        assert pc.effectiveRowBg(1).equals(pc.rowBackground(1)) : "hover off：实效底 = 行底（无叠加）";
        assert rgbNear(shot(pt, 400, 96).getRGB(180, 48), blank) : "hover off：置位 hover 行像素无叠加";
        pt.dispatchEvent(new MouseEvent(pt, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 180, 48, 0, false));
        assert pc.hoverRow == -1 : "hover off：MOUSE_MOVED 不更新追踪（置位即清）";
        // hover on：追踪恢复 + 叠加像素（对 stripe off 的 fillBlank 底，与既有 hover 口径同式）
        pc.setHighlightOnHover(true);
        pt.dispatchEvent(new MouseEvent(pt, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 180, 48, 0, false));
        assert pc.hoverRow == 1 : "hover on：MOUSE_MOVED 追踪视图行 1";
        assert rgbNear(shot(pt, 400, 96).getRGB(180, 48), pc.hoverOverlay(blank))
            : "hover on：行 1 = hoverOverlay(fillBlank)";
        // 优先级（javadoc 口径）：选中 > hover > 斑马 > 常规——hover 对胜出底色做末态合成
        pc.setSelectedRow(1);
        pc.hoverRow = 1;
        assert pc.effectiveRowBg(1).equals(pc.hoverOverlay(pc.selectedBg()))
            : "优先级：选中行底胜出，hover 叠加在选中底之上";
        pc.hoverRow = -1;
        pc.setSelectedRow(-1);
        // 开关回位默认值：渲染与基线逐位一致（round-trip 零状态泄漏）
        pc.setStripe(true);
        assert pc.getStripe() && pc.getHighlightOnHover() : "开关回位";
        assert regionEquals(swOn, shot(pt, 400, 96), 0, 0, 399, 95)
            : "开关 round-trip 后默认渲染逐位一致（默认态零变化）";

        // --- F08 项2：行级颜色单行 memo——同行同引用；选中/hover 态变化重算；结构变更失效 ---
        Color f08Bg1 = pc.rowBackground(1);
        assert pc.rowBackground(1) == f08Bg1 && f08Bg1 == zebra
            : "F08 memo：同行重复查询同引用（斑马行底 = fillBase 实例）";
        Color f08Ink1 = pc.rowInk(1);
        assert pc.rowInk(1) == f08Ink1 : "F08 memo：行墨同行重复查询同引用（免重复 convert/合成）";
        pc.setSelectedRow(1);   // 选中态变化 → 键失配重算
        assert pc.rowBackground(1).equals(pc.selectedBg()) && pc.rowBackground(1) != f08Bg1
            : "F08 memo：同行选中态变化重算（选中底胜出）";
        pc.setSelectedRow(-1);
        assert pc.rowBackground(1) == zebra : "F08 memo：取消选中后重算回斑马底";
        pc.hoverRow = 1;   // hover 态变化 → 键失配重算
        assert pc.effectiveRowBg(1).equals(pc.hoverOverlay(zebra))
            : "F08 memo：同行 hover 态变化重算（叠加末态）";
        pc.hoverRow = -1;
        assert pc.effectiveRowBg(1) == zebra : "F08 memo：hover 摘除后实效底回行底";
        // 结构/行状态变更经 refresh 统一失效（不失效则命中旧 memo 返回错色）
        assert pc.rowBackground(0) == blank : "F08 memo 前置：行 0 素底（seed 槽）";
        pm.setRowStatus(0, AstTableModel.Status.SUCCESS);
        pc.refresh();
        assert pc.rowBackground(0).equals(pc.statusBg(AstTableModel.Status.SUCCESS))
            : "F08 memo：refresh 后行状态变更正确反映（缓存失效全覆盖）";
        pm.setRowStatus(0, AstTableModel.Status.DEFAULT);
        pc.refresh();
        assert pc.rowBackground(0) == blank : "F08 memo：状态复位后还原";

        // --- F08 项3：单元格共享边框——常规/chevron/树缩进格恒同引用（零每格分配）---
        AstTableModel fbm = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 100), new AstTableColumn("B", 100)));
        fbm.addRow("x", "y");
        AstTableCore fbc = new AstTableCore(fbm);
        fbc.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（F08 单元格共享边框探针）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案「E」
             */
            public String apply(Integer r) { return "E"; }
        });
        fbc.refresh();
        fbc.table.setSize(200, 32);
        fbc.table.doLayout();
        ElementCellRenderer fcr = fbc.new ElementCellRenderer();
        fcr.getTableCellRendererComponent(fbc.table, "x", false, false, 0, 0);
        Border f08Chevron = fcr.getBorder();
        fcr.getTableCellRendererComponent(fbc.table, "x", false, false, 0, 0);
        assert f08Chevron == CELL_BORDER_PAD_BTN && fcr.getBorder() == f08Chevron
            : "F08 边框：行首 chevron 格共享 CELL_BORDER_PAD_BTN（重复配置同引用）";
        fcr.getTableCellRendererComponent(fbc.table, "x", false, false, 0, 1);
        Border f08Plain = fcr.getBorder();
        fcr.getTableCellRendererComponent(fbc.table, "y", false, false, 0, 1);
        assert f08Plain == CELL_BORDER_PAD && fcr.getBorder() == f08Plain
            : "F08 边框：常规格共享 CELL_BORDER_PAD（重复配置同引用）";
        assert treeCellBorder(0) == CELL_BORDER_PAD_BTN : "F08 边框：树 depth 0 = 按钮位";
        Border f08Tree3 = treeCellBorder(3);
        assert treeCellBorder(3) == f08Tree3 : "F08 边框：同深度共享同引用（惰性扩长后稳定）";
        java.awt.Insets f08Ins = f08Tree3.getBorderInsets(null);
        assert f08Ins.left == CELL_PAD_X + 3 * TREE_INDENT + EXPAND_BTN_W
            : "F08 边框：depth 3 左内边距 = pad + 3×缩进 + 按钮位";

        // --- F08 项4：hover 行迁移行带脏区——两帧差分仅行带并集内有墨迹变化 ---
        // 无 span 现场：-1→行 1 差分限于行 1 带 [32,64)；行 1→行 2 限于两带并集 [32,96)
        BufferedImage h4a = shot(pt, 400, 96);
        pt.dispatchEvent(new MouseEvent(pt, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 300, 48, 0, false));
        assert pc.hoverRow == 1 : "F08 脏区：MOUSE_MOVED 追踪行 1";
        BufferedImage h4b = shot(pt, 400, 96);
        assert diffConfined(h4a, h4b, 0, 32, 399, 63) && anyDiff(h4a, h4b, 0, 32, 399, 63)
            : "F08 脏区：hover -1→行 1 两帧差分仅行 1 带内（带外逐位不变）";
        assert rgbNear(h4b.getRGB(300, 48), pc.hoverOverlay(zebra)) : "F08 脏区：新行叠加像素正确";
        Rectangle h4Band = pc.hoverBandRect(1);
        assert h4Band != null && h4Band.x == 0 && h4Band.y == 32
            && h4Band.width == pt.getWidth() && h4Band.height == 32
            : "F08 脏区：无 span 行带 = 全表宽 × 单行高";
        assert pc.hoverBandRect(-1) == null : "F08 脏区：无 hover 行 null";
        pt.dispatchEvent(new MouseEvent(pt, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 300, 80, 0, false));
        assert pc.hoverRow == 2 : "F08 脏区：MOUSE_MOVED 迁移行 2";
        BufferedImage h4c = shot(pt, 400, 96);
        assert diffConfined(h4b, h4c, 0, 32, 399, 95) && anyDiff(h4b, h4c, 0, 32, 399, 95)
            : "F08 脏区：行 1→行 2 差分仅两行带并集内（旧行恢复 + 新行叠加）";
        assert rgbNear(h4c.getRGB(300, 48), zebra) : "F08 脏区：旧行 1 恢复非 hover 底";
        assert rgbNear(h4c.getRGB(300, 80), pc.hoverOverlay(blank)) : "F08 脏区：新行 2 叠加（偶行素底）";
        // span 现场：跨行段回看界并入——行 3（带+回看 = 行 1..3）迁移后行 0（跨行段锚点带）不变
        AstTableModel sm4 = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 200), new AstTableColumn("B", 200)));
        for (int i = 0; i < 6; i++) sm4.addRow("s" + i, "v" + i);
        sm4.setSpan(0, 0, 2, 1);   // (raw0, col0) rowspan 2：行 0-1 的列 0 跨行合并
        AstTableCore sc4 = new AstTableCore(sm4);
        sc4.refresh();
        sc4.table.setSize(400, 192);
        sc4.table.doLayout();
        BufferedImage s4a = shot(sc4.table, 400, 192);
        sc4.table.dispatchEvent(new MouseEvent(sc4.table, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 300, 104, 0, false));   // 行 3
        assert sc4.hoverRow == 3 : "F08 脏区：span 现场 hover 追踪行 3";
        BufferedImage s4b = shot(sc4.table, 400, 192);
        assert diffConfined(s4a, s4b, 0, 32, 399, 127) && anyDiff(s4a, s4b, 0, 32, 399, 127)
            : "F08 脏区：span 现场 -1→行 3 差分限于行带+回看界 [32,128)（锚点行 0 带不变）";
        sc4.table.dispatchEvent(new MouseEvent(sc4.table, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0, 300, 136, 0, false));   // 行 4
        assert sc4.hoverRow == 4 : "F08 脏区：span 现场 hover 迁移行 4";
        BufferedImage s4c = shot(sc4.table, 400, 192);
        assert diffConfined(s4b, s4c, 0, 32, 399, 159) && anyDiff(s4b, s4c, 0, 32, 399, 159)
            : "F08 脏区：span 现场 行 3→行 4 差分限于两带（含回看界）并集 [32,160)";
        Rectangle s4Band = sc4.hoverBandRect(3);
        assert s4Band.y == 32 && s4Band.height == 96
            : "F08 脏区：span 回看界并入行带（行 3 带 = 行 1..3 共 96 高）";
        assert regionEquals(s4a, s4b, 0, 0, 199, 31)
            : "F08 脏区：跨行合并段（锚 raw0，y<32）hover 迁移后逐位不变";

        // 表头像素：fillBase 底 + 底部 1px 分隔 token
        JTableHeader ph = pt.getTableHeader();
        ph.setSize(400, 36);
        BufferedImage himg = new BufferedImage(400, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D hg = himg.createGraphics();
        ph.paint(hg);
        assert rgbNear(himg.getRGB(10, 10), pc.headerBg()) : "表头底 = fillBase";
        assert rgbNear(himg.getRGB(10, 35), pc.headerSeparator()) : "表头底 1px 分隔 token";
        // 整内核（scroll 装配）离屏冒烟
        pc.setSize(400, 150);
        layoutTree(pc);
        BufferedImage cimg = new BufferedImage(400, 150, BufferedImage.TYPE_INT_ARGB);
        Graphics2D cg = cimg.createGraphics();
        pc.paint(cg);
        assert rgbNear(cimg.getRGB(200, 10), pc.headerBg()) : "scroll 装配后表头可见";
        assert rgbNear(cimg.getRGB(200, 50), pc.fillBlank()) : "scroll 装配后行区可见";
        // 展开行像素：fillBase 底 + 底线
        pm.clearRows();
        pm.addRow("e0", "x");
        pc.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（展开行像素探针：fillBase 底 + 底线）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "EXPAND-CONTENT"; }
        });
        pc.refresh();
        pt.setSize(400, 32 + 80);
        pt.doLayout();
        pc.toggleExpandedAtViewRow(0);
        BufferedImage eimg = new BufferedImage(400, 112, BufferedImage.TYPE_INT_ARGB);
        Graphics2D eg = eimg.createGraphics();
        pt.paint(eg);
        assert rgbNear(eimg.getRGB(200, 40), zebra) : "展开区块底 = fillBase";
        assert rgbNear(eimg.getRGB(200, 111), sep) : "展开区块底线";
        g2.dispose(); hg.dispose(); cg.dispose(); eg.dispose();

        // --- P1 §1.2: 行展开详情整行（渲染器改造路径：column 0 渲染器全列空白，详情由
        //     CoreTable.paintExpandDetails 横跨滚动区全宽绘制；起点 = 左冻结带右缘（视觉位，
        //     无冻结 = 视口左缘），终点 = 表格右缘；组件仍直绘、不入层级（不接收事件，旧口径））---
        // ⑴ 无冻结 + 组件 renderer：实色详情组件墨迹铺满详情矩形 [0, 表宽) − 2×CELL_PAD_X
        //    （详情矩形宽 == 滚动区宽断言；旧实现组件被钉在第一列宽内——本断言防复发）
        AstTableModel em12 = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 100), new AstTableColumn("B", 100)));
        em12.addRow("e0", "x");
        final AstTableCore ec12 = new AstTableCore(em12);
        ec12.refresh();
        final Color det12 = new Color(0x11, 0x77, 0x44);   // 实色探针（与主题 token 均不同）
        ec12.setRowExpandRenderer(new Function<Integer, JComponent>() {
            /**
             * 自检展开详情组件：实色渲染器探针（P1 §1.2⑴ 详情矩形跨滚动区全宽断言）。
             *
             * @param r 数据行 raw 下标
             * @return 实色探针组件
             */
            public JComponent apply(Integer r) { return new SolidColorRenderer(det12); }
        });
        ec12.toggleExpandedAtViewRow(0);
        ec12.setSize(200, 190);   // 视口 = 表宽 200：无横向滚动（vis.x = 0）
        layoutTree(ec12);
        ec12.table.setSize(200, 32 + EXPAND_H);
        ec12.table.doLayout();
        BufferedImage eimg12 = shot(ec12.table, 200, 32 + EXPAND_H);
        int dLeft12 = leftmostColorInk(eimg12, 0, 36, 199, 106, det12);
        int dRight12 = rightmostColorInk(eimg12, 0, 36, 199, 106, det12);
        assert dLeft12 == CELL_PAD_X
            : "P1 §1.2⑴ 详情组件墨迹左缘 = 详情矩形左缘+CELL_PAD_X, got " + dLeft12;
        assert dRight12 == 200 - 1 - CELL_PAD_X
            : "P1 §1.2⑴ 详情组件墨迹右缘 = 表右缘−CELL_PAD_X, got " + dRight12;
        assert (dRight12 - dLeft12 + 1) == 200 - 2 * CELL_PAD_X
            : "P1 §1.2⑴ 详情矩形宽 == 滚动区宽（无冻结 = 全表宽 200）, got "
              + (dRight12 - dLeft12 + 1);
        // ⑵ 无冻结 + 文本 renderer：文本墨迹跨出第一列边界（旧实现被钉在第一列宽内）+
        //    按滚动区全宽省略号截断（可用宽 = 200−2×CELL_PAD_X = 168 → 墨迹 ≤ x=184）
        ec12.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案：超长文本探针（P1 §1.2⑵ 跨列 + 滚动区全宽省略号截断断言）。
             *
             * @param r 数据行 raw 下标
             * @return 超长详情文本
             */
            public String apply(Integer r) {
                return "整行详情文本跨度断言-THIS-DETAIL-TEXT-MUST-SPAN-ACROSS-THE-FIRST-COLUMN";
            }
        });
        BufferedImage eimg12b = shot(ec12.table, 200, 32 + EXPAND_H);
        Color ebg12 = ec12.rowBackground(1);   // 展开行底 = fillBase
        assert hasInk(eimg12b, 100, 36, 170, 106, ebg12)
            : "P1 §1.2⑵ 详情文本墨迹跨出第一列（x>100；旧实现被钉在第一列宽内）";
        assert !hasInk(eimg12b, 185, 36, 199, 106, ebg12)
            : "P1 §1.2⑵ 详情文本按滚动区全宽省略号截断（可用宽 168 → 墨迹 < x=185）";
        // ⑶ 冻结首列 + 展开组合像素断言（脏条教训防复发）：详情不越入左冻结带、自冻结
        //    右缘起画至表格右缘（可见区）；横向滚动后详情起点跟随视口、左冻结带逐像素稳定
        AstTableModel fm12 = new AstTableModel(Arrays.asList(
            new AstTableColumn("F0", 120, AstTable.Align.LEFT, true, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("M1", 200), new AstTableColumn("M2", 200)));
        fm12.addRow("f0", "M1-SCROLL-PROBE-CONTENT-0123456789-XYZ", "n");
        final AstTableCore fc12 = new AstTableCore(fm12);
        fc12.refresh();
        fc12.setRowExpandRenderer(new Function<Integer, JComponent>() {
            /**
             * 自检展开详情组件：实色渲染器探针（P1 §1.2⑶ 冻结列组合：详情不越入左冻结带断言）。
             *
             * @param r 数据行 raw 下标
             * @return 实色探针组件
             */
            public JComponent apply(Integer r) { return new SolidColorRenderer(det12); }
        });
        fc12.toggleExpandedAtViewRow(0);
        fc12.setSize(440, 190);   // 高度容纳表头+2 行+横向滚动条（表宽 520 > 视口 440 必现滚动条）
        layoutTree(fc12);
        int flw12 = fc12.frozenLeftWidth();
        assert flw12 == 120 && fc12.table.getVisibleRect().width == 440
            : "P1 §1.2⑶ 前置：左冻结带 120 + 视口 440, got " + flw12;
        BufferedImage f12a = new BufferedImage(440, 190, BufferedImage.TYPE_INT_ARGB);
        Graphics2D f12ga = f12a.createGraphics();
        fc12.paint(f12ga);
        f12ga.dispose();
        // 展开行带 = 表头 36 + 数据行 32 → y ∈ [68, 148)；详情组件 y ∈ [72, 144)
        assert !hasColorInk(f12a, 0, 72, flw12 - 1, 144, det12)
            : "P1 §1.2⑶ 详情不越入左冻结带（起点 = 左冻结右缘，裁定口径）";
        assert rgbNear(f12a.getRGB(60, 84), fc12.rowBackground(1))
            : "P1 §1.2⑶ 左冻结带展开行 = 展开行底（无详情残留，脏条教训防复发）";
        assert leftmostColorInk(f12a, flw12, 72, 439, 144, det12) == flw12 + CELL_PAD_X
            : "P1 §1.2⑶ 详情墨迹自左冻结右缘+CELL_PAD_X 起, got "
              + leftmostColorInk(f12a, flw12, 72, 439, 144, det12);
        assert rightmostColorInk(f12a, flw12, 72, 439, 144, det12) == 439
            : "P1 §1.2⑶ 详情墨迹达表格右缘（可见区右缘；终点 = 表格右缘）";
        fc12.scrollHorizontalTo(60);
        assert fc12.horizontalScroll() == 60 : "P1 §1.2⑶ 前置：横向滚动到位";
        BufferedImage f12b = new BufferedImage(440, 190, BufferedImage.TYPE_INT_ARGB);
        Graphics2D f12gb = f12b.createGraphics();
        fc12.paint(f12gb);
        f12gb.dispose();
        assert regionEquals(f12a, f12b, 0, 0, flw12 - 1, 170)
            : "P1 §1.2⑶ 滚动后左冻结带（含展开行段）逐像素不变";
        // 视口锚定像素证明：滚动后详情视觉位置逐像素不变（始终紧跟左冻结右缘，裁定口径）
        assert regionEquals(f12a, f12b, flw12 + 2, 70, 439, 145)
            : "P1 §1.2⑶ 滚动后详情区（视觉位）逐像素不变（起点锚定视口，不随内容平移）";
        assert leftmostColorInk(f12b, flw12, 72, 439, 144, det12) == flw12 + CELL_PAD_X
            : "P1 §1.2⑶ 滚动后详情视觉起点仍 = 左冻结右缘+CELL_PAD_X, got "
              + leftmostColorInk(f12b, flw12, 72, 439, 144, det12);
        // 滚动真实发生（对照：中带数据行内容随滚动移动，防止上面两组「不变」断言退化为空转）
        assert !regionEquals(f12a, f12b, flw12 + 20, 40, flw12 + 80, 64)
            : "P1 §1.2⑶ 中带数据行内容随滚动移动（滚动真实发生）";

        // 斑马纹按可见行序奇偶（M2-3）：筛掉中间行后可见行仍逐行交替，不出现连续同色行
        AstTableModel zm = new AstTableModel(Arrays.asList(
            new AstTableColumn("K", 100), new AstTableColumn("V", 100)));
        zm.addRow("a", "x");
        zm.addRow("b", "");
        zm.addRow("c", "x");
        zm.addRow("d", "");
        AstTableCore zc = new AstTableCore(zm);
        zc.refresh();
        zc.setFilter(1, "x");   // 可见 = src 视图行 0、2（同奇偶）
        assert zc.getVisibleRowCount() == 2 : "斑马前置：筛选后可见 2 行";
        assert zc.rowBackground(0).equals(zc.fillBlank()) : "斑马：可见行 0 = fillBlank";
        assert zc.rowBackground(1).equals(zc.fillBase())
            : "斑马：筛选后可见行 1 仍为斑马底（可见行序奇偶，非 src 视图行号奇偶）";
        assert zc.hasRowSeparator(0) && !zc.hasRowSeparator(1) : "分隔线口径与斑马一致";
        zc.clearFilter();

        // --- P1-C③: 表头筛选漏斗（渲染/命中分流/面板行为/窄列/组列/对比度，spec §2-§5）---
        AstTableModel fm7 = m3();
        final AstTableCore fc7 = new AstTableCore(fm7);
        fc7.refresh();
        CoreTable ft7 = fc7.table;
        ft7.setSize(500, 96);
        ft7.doLayout();
        JTableHeader fh7 = ft7.getTableHeader();
        fh7.setSize(500, 36);
        final Color phInk7 = th().getTextPlaceholder(), prInk7 = fc7.filterFunnelInk();
        BufferedImage fimg7 = new BufferedImage(500, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fg7 = fimg7.createGraphics();
        // ⑴ 无 query：漏斗图标（w−30 起 12px）区存在 placeholder 色墨迹（rgbNear 精确匹配）；
        //    不可排序列（列 0 姓名）同样有漏斗；有 query 后该列变 primary 色墨迹（同法）
        fh7.paint(fg7);
        assert hasColorInk(fimg7, 166, 8, 186, 28, phInk7)
            : "P1-C③⑴ 无 query 列表头 w−30 附近应有 placeholder 色漏斗墨迹";
        assert !hasColorInk(fimg7, 166, 8, 186, 28, prInk7)
            : "P1-C③⑴ 未筛选漏斗不应为 primary 色";
        fc7.setFilter(0, "张");
        fh7.paint(fg7);
        assert hasColorInk(fimg7, 166, 8, 186, 28, prInk7)
            : "P1-C③⑴ 有 query 后漏斗变 primary 色墨迹";
        assert !hasColorInk(fimg7, 166, 8, 186, 28, phInk7)
            : "P1-C③⑴ 已筛选漏斗不应再是 placeholder 色";
        assert "张".equals(fc7.getColumnFilter(0)) : "P1-C③⑴ getColumnFilter 与内核 setFilter 同源";
        fc7.clearFilter();
        assert ft7.getRowCount() == 3 && fc7.getColumnFilter(0) == null : "P1-C③⑴ 清筛选还原 3 行";

        // ⑵ 命中分流：漏斗区点击（图标中心 w−24 ∈ [w−40,w−12]）→ 面板打开且排序不变；
        //    标题区点击排序循环照常（基线 NONE→ASC）；resize/drag 早退仍最优先（既有交互回归口径）
        press(fh7, 300, 18, 1, 0);   // 列 1 标题区
        assert fm7.getSortLeaf() == 1 && fm7.getSortDir() == AstTableModel.SortDir.ASC
            : "P1-C③⑵ 标题区点击排序照常（基线 NONE→ASC）, got "
              + fm7.getSortLeaf() + "/" + fm7.getSortDir();
        press(fh7, 376, 18, 1, 0);   // 列 1 漏斗区（w−24 图标中心）
        assert fc7.filterPopover != null && fc7.filterPopover.isOpen()
            : "P1-C③⑵ 漏斗命中应打开筛选面板";
        assert fm7.getSortLeaf() == 1 && fm7.getSortDir() == AstTableModel.SortDir.ASC
            : "P1-C③⑵ 漏斗命中分流后排序不变";
        assert "".equals(fc7.filterInput.getText()) : "P1-C③ 无 query 列打开预填空文本";
        fc7.closeFilterPopover();
        assert fc7.filterPopover == null : "P1-C③ 面板关闭即摘除";
        // resize/drag 早退优先（真实路径回归口径）：JDK8 BasicTableHeaderUI.mousePressed 先清
        // 拖态再判 resize pad（列右缘 3px）——按 pad 时 UI 先置 resizingColumn，内核监听后于 UI
        // 执行即早退；拖列因 setReorderingAllowed(false) 不产生 dragged 态，同一守卫短路。
        press(fh7, 399, 18, 1, 0);   // 列 1 右缘 resize pad
        assert fc7.filterPopover == null : "P1-C③⑵ resize pad 按压不开面板（拖宽优先）";
        assert fm7.getSortLeaf() == 1 && fm7.getSortDir() == AstTableModel.SortDir.ASC
            : "P1-C③⑵ resize pad 按压不改排序（拖宽优先，既有语义）";

        // ⑶ 面板行为（离屏状态机断言；焦点/全选随后以真实窗口补断言）：
        //    输入"2" → 确定 → 行数按包含匹配（年龄 28/22 → 2 行）且 getColumnFilter 返回子串
        press(fh7, 376, 18, 1, 0);
        assert fc7.filterPopover != null && fc7.filterPopover.isOpen() : "P1-C③⑶ 面板重开";
        fc7.filterInput.setText("2");
        java.awt.Container fbtns7 = (java.awt.Container) fc7.filterPopover.getBody().getComponent(1);
        AstButton pok7 = (AstButton) fbtns7.getComponent(1);   // 按钮行按构造序 = [清除, 确定]
        pok7.doClick();
        assert ft7.getRowCount() == 2 : "P1-C③⑶ 确定后按包含匹配过滤, got " + ft7.getRowCount();
        assert "2".equals(fc7.getColumnFilter(1)) : "P1-C③⑶ getColumnFilter 返回输入子串";
        assert fc7.filterPopover == null : "P1-C③⑶ 确定后面板关闭";
        // 重开预填当前 query；清除 → 行数恢复、getColumnFilter 为 null
        press(fh7, 376, 18, 1, 0);
        assert "2".equals(fc7.filterInput.getText()) : "P1-C③ 重开预填当前 query";
        AstButton pclr7 = (AstButton) ((java.awt.Container)
            fc7.filterPopover.getBody().getComponent(1)).getComponent(0);
        pclr7.doClick();
        assert ft7.getRowCount() == 3 && fc7.getColumnFilter(1) == null
            : "P1-C③⑶ 清除后行数恢复且 query 为 null";
        assert fc7.filterPopover == null : "P1-C③⑶ 清除后面板关闭";
        // ENTER 等价确定（与既有键盘导航自检同式：按键绑定 Action 直驱——
        // 绑定挂 AstInput 容器 WHEN_ANCESTOR_OF_FOCUSED_COMPONENT，真实按键自内层 field 沿祖先链解析）
        press(fh7, 376, 18, 1, 0);
        fc7.filterInput.setText("3");
        Object ekm7 = fc7.filterInput.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
            .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        javax.swing.Action eka7 = ekm7 == null ? null : fc7.filterInput.getActionMap().get(ekm7);
        assert eka7 != null : "P1-C③⑶ ENTER 按键绑定存在";
        eka7.actionPerformed(new ActionEvent(fc7.filterInput, ActionEvent.ACTION_PERFORMED, "enter"));
        assert ft7.getRowCount() == 1 && "3".equals(fc7.getColumnFilter(1))
            : "P1-C③⑶ ENTER 等价确定（年龄 34 含\"3\" → 1 行）";
        assert fc7.filterPopover == null : "P1-C③⑶ ENTER 后面板关闭";

        // ⑷ P1-C④ 落裁：漏斗带右键让位——右键不开面板（面板=左键语义）；左键漏斗行为不变；
        //    标题区右键维持既有排序语义（现状不改，文档声明——排序本不分按键）
        fc7.setSort(1, AstTableModel.SortDir.NONE);
        rightPress(fh7, 376, 18);   // 列 1 漏斗带右键
        assert fc7.filterPopover == null : "P1-C④ 漏斗带右键不得打开筛选面板（让位）";
        assert fm7.getSortLeaf() == -1 : "P1-C④ 漏斗带右键不得触发排序, got " + fm7.getSortLeaf();
        rightPress(fh7, 300, 18);   // 列 1 标题区右键
        assert fm7.getSortLeaf() == 1 && fm7.getSortDir() == AstTableModel.SortDir.ASC
            : "P1-C④ 表头标题区右键维持既有排序语义（现状不改）, got "
              + fm7.getSortLeaf() + "/" + fm7.getSortDir();
        fc7.setSort(1, AstTableModel.SortDir.NONE);
        press(fh7, 376, 18, 1, 0);  // 对照：左键漏斗照常开面板
        assert fc7.filterPopover != null && fc7.filterPopover.isOpen() : "P1-C④ 左键漏斗行为不变";
        fc7.closeFilterPopover();
        assert fc7.filterPopover == null : "P1-C④ 左键漏斗面板照常关闭";
        fc7.setSort(1, AstTableModel.SortDir.ASC);   // 恢复 ⑵ 标题点击基线（后续"排序基线全程未被面板路径干扰"断言依赖）

        // ① 打开即聚焦+全选：需真实显示窗口（AstPopover selfCheck 同例建窗；离屏无焦点体系）。
        // try/finally 拆窗：断言失败不得残留可见窗（AWT 线程会挂住 JVM）
        fc7.clearFilter();
        JFrame ff7 = new JFrame("P1-C③ 面板焦点");
        try {
            ff7.getContentPane().add(fc7);
            ff7.setSize(640, 480);
            ff7.setVisible(true);
            ff7.toFront();
            ff7.requestFocus();
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {} }); }
            catch (Throwable ignored) {}   // 泵一拍：宿主窗先取得焦点态
            java.awt.Rectangle fr7 = fh7.getHeaderRect(1);   // 真窗内列宽随视口拉伸，命中点按实矩形取
            press(fh7, fr7.x + fr7.width - 24, 18, 1, 0);
            assert fc7.filterPopover != null && fc7.filterPopover.isOpen()
                : "P1-C③⑵ 真实窗口漏斗点击打开面板（弹层挂 layered pane）";
            fc7.closeFilterPopover();
            fc7.setFilter(1, "22");   // 预填非空才能断言全选
            press(fh7, fr7.x + fr7.width - 24, 18, 1, 0);
            assert "22".equals(fc7.filterInput.getText()) : "P1-C③ 真实窗口重开预填当前 query";
            JTextComponent pin7 = null;
            for (Component c : fc7.filterInput.getComponents())
                if (c instanceof JTextComponent) { pin7 = (JTextComponent) c; break; }
            assert pin7 != null : "P1-C③① 面板输入框内层文本组件就绪";
            // 原生焦点落位异步：嵌套 invokeAndWait 泵事件一拍再断言（runSelfCheck 本身运行于 EDT）。
            // 环境容差（记录于报告）：后台/无交互桌面会话中 OS 禁止窗口激活（toFront/requestFocus/
            // Robot 真实点击均无法使宿主窗 isActive），OS 级焦点落位仅可在交互桌面成立——宿主窗
            // isActive 时严格断言焦点；被禁时以「聚焦请求与全选同块执行 + 全选断言」为该行为的证据。
            for (int i = 0; i < 5
                    && KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != pin7; i++)
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {} }); }
                catch (Throwable ignored) {}
            assert KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() == pin7 || !ff7.isActive()
                : "P1-C③① 打开即聚焦输入框（宿主窗激活时 OS 落位）";
            assert pin7.getSelectedText() != null && "22".equals(pin7.getSelectedText())
                && pin7.getSelectionStart() == 0 && pin7.getSelectionEnd() == 2
                : "P1-C③① 打开即全选预填文本";
            fc7.closeFilterPopover();
            fc7.clearFilter();
            try { Thread.sleep(220); } catch (Throwable ignore) {}   // 关闭动画收尾再拆窗（AstPopover selfCheck 同例）
        } finally {
            ff7.dispose();
        }
        assert ft7.getRowCount() == 3 && fc7.filterPopover == null : "P1-C③ 焦点窗收尾还原";

        // ⑷ 窄列（<44）与组列表头：窄列无漏斗墨迹、漏斗区命中不开面板（守卫不破坏既有排序路径）；
        //    组列表头漏斗画在叶子行带、组行早退优先
        AstTableModel nm7 = new AstTableModel(Arrays.asList(
            new AstTableColumn("窄", 40, AstTable.Align.LEFT, true, AstTableColumn.Fixed.NONE, null),
            new AstTableColumn("宽", 200)));
        nm7.addRow("a", "b");
        AstTableCore nc7 = new AstTableCore(nm7);
        nc7.refresh();
        nc7.table.setSize(240, 96);
        nc7.table.doLayout();   // 列宽就位（40+200）：未布局时列均回退 75px 默认宽
        JTableHeader nh7 = nc7.table.getTableHeader();
        nh7.setSize(240, 36);
        BufferedImage nimg7 = new BufferedImage(240, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D ng7 = nimg7.createGraphics();
        nh7.paint(ng7);
        assert !hasColorInk(nimg7, 0, 8, 28, 28, phInk7) : "P1-C③⑷ 窄列（<44）无漏斗墨迹";
        assert hasColorInk(nimg7, 206, 8, 226, 28, phInk7) : "P1-C③⑷ 宽列漏斗照常（同图对照）";
        press(nh7, 16, 18, 1, 0);   // x=16 ∈ 窄列漏斗命中区间 [w−40,w−12]=[0,28]
        assert nc7.filterPopover == null : "P1-C③⑷ 窄列漏斗区命中不开面板";
        assert nm7.getSortLeaf() == 0 && nm7.getSortDir() == AstTableModel.SortDir.ASC
            : "P1-C③⑷ 窄列点击走既有排序路径（守卫只挡面板）";
        ng7.dispose();
        gc.setSort(1, AstTableModel.SortDir.NONE);   // 复用前段 T2 组表内核（复位其排序副作用）
        gc.table.setSize(280, 96);
        gc.table.doLayout();   // 列宽就位（100+100+80=280）：未布局时列均回退 75px 默认宽
        JTableHeader gh7 = gc.table.getTableHeader();
        gh7.setSize(280, 72);
        BufferedImage gimg7 = new BufferedImage(280, 72, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg7 = gimg7.createGraphics();
        gh7.paint(gg7);
        // 叶子列 a（视图列 1，x∈[100,200)）漏斗在叶子行带（y = 36+12 .. 36+24）
        assert hasColorInk(gimg7, 166, 44, 181, 64, phInk7)
            : "P1-C③⑷ 组列表头漏斗画在叶子行带（placeholder 色墨迹）";
        assert !hasColorInk(gimg7, 166, 6, 181, 34, phInk7)
            : "P1-C③⑷ 组行带无漏斗墨迹";
        gg7.dispose();
        press(gh7, 176, 18, 1, 0);   // 漏斗 x 落在组行带（y<36）
        assert gc.filterPopover == null : "P1-C③⑷ 组行早退优先（漏斗命中不触发）";
        assert gm.getSortLeaf() == -1 : "P1-C③⑷ 组行点击不排序（既有语义不变）";
        assert fm7.getSortLeaf() == 1 : "P1-C③⑵ 排序基线全程未被面板路径干扰";
        fg7.dispose();

        // --- P1 §1.1: 表头文字避让右侧操作图标带（漏斗 + 排序 chevron 按列实际启用能力预留；
        //     文字可用宽 = 列宽 − 2×CELL_PAD_X − 槽宽×个数 − 间距）：超宽省略号截断
        //     （AstSelect.ellipsize 同式 clipText）且墨迹与图标带无交叠（墨迹探针）；
        //     截断时 tooltip 提供完整标题（内容显示硬规则）---
        // ⑴ 窄列表头（100 列，sortable → 漏斗 12 + chevron 8 + 间距 6 = 图标带 26 →
        //    可用宽 = 100−32−26 = 42；图标带漏斗 [70, 82)、chevron [86, 94]）
        AstTableModel hm12 = new AstTableModel(Arrays.asList(
            new AstTableColumn("超长表头标题文字避让断言XYZ", 100, AstTable.Align.LEFT, true,
                AstTableColumn.Fixed.NONE, null),
            new AstTableColumn("B", 200)));
        hm12.addRow("a", "b");
        final AstTableCore hc12 = new AstTableCore(hm12);
        hc12.refresh();
        hc12.table.setSize(300, 96);
        hc12.table.doLayout();   // 列宽就位（100+200）：未布局时列均回退 75px 默认宽
        JTableHeader hh12 = hc12.table.getTableHeader();
        hh12.setSize(300, 36);
        BufferedImage bimg12 = new BufferedImage(300, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D bg12g = bimg12.createGraphics();
        hh12.paint(bg12g);
        bg12g.dispose();
        javax.swing.JLabel hlb12 = (javax.swing.JLabel) hh12.getDefaultRenderer()
            .getTableCellRendererComponent(hc12.table, "超长表头标题文字避让断言XYZ", false, false, -1, 0);
        assert hlb12.getText().endsWith("…")
            : "P1 §1.1⑴ 窄列表头文字省略号截断, got " + hlb12.getText();
        assert "超长表头标题文字避让断言XYZ".equals(hlb12.getToolTipText())
            : "P1 §1.1⑴ 截断表头 tooltip 提供完整标题（内容显示硬规则）";
        Color hbg12 = hc12.headerBg();
        assert hasInk(bimg12, 16, 8, 55, 28, hbg12)
            : "P1 §1.1⑴ 表头文字墨迹存在于可用宽内（文字自 x=16 起）";
        assert !hasInk(bimg12, 59, 8, 69, 28, hbg12)
            : "P1 §1.1⑴ 文字墨迹与图标带无交叠（可用宽 42 → 文字 ≤ x=58；漏斗 [70, 82)）";
        assert hasInk(bimg12, 70, 8, 96, 28, hbg12)
            : "P1 §1.1⑴ 图标带墨迹照常（漏斗 + 中性 chevron，避让不删图标）";
        // ⑴b 审查 R1：右对齐表头同场景避让——右边距加带宽后，省略串锚点左移，
        //    文字墨迹不得压进图标带 [70, 96)（锚点修复对非 LEFT 对齐生效的回归钉）
        AstTableModel hr12 = new AstTableModel(Arrays.asList(
            new AstTableColumn("超长表头标题文字避让断言XYZ", 100, AstTable.Align.RIGHT, true,
                AstTableColumn.Fixed.NONE, null),
            new AstTableColumn("B", 200)));
        hr12.addRow("a", "b");
        final AstTableCore hrc12 = new AstTableCore(hr12);
        hrc12.refresh();
        hrc12.table.setSize(300, 96);
        hrc12.table.doLayout();
        JTableHeader hh12r = hrc12.table.getTableHeader();
        hh12r.setSize(300, 36);
        BufferedImage bimg12r = new BufferedImage(300, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D bg12r = bimg12r.createGraphics();
        hh12r.paint(bg12r);
        bg12r.dispose();
        // ⑴b 探针取文字/图标带间隙 [59,69]（与 ⑴ 无交叠断言同口径）：原矩形 [70,96)
        // 圈进漏斗/chevron 图标带自身——图标与对齐无关恒绘制（见 ⑴ 图标带断言），恒假。
        // 右对齐锚点 = w−CELL_PAD_X−band = 58；避让若回退（锚点回 w−CELL_PAD_X=84），
        // 省略串尾部进入 [59,69]，本断言即红。
        assert !hasInk(bimg12r, 59, 8, 69, 28, hbg12)
            : "P1 §1.1⑴b 右对齐表头文字墨迹不压图标带（探针为间隙 [59,69]）";
        // ⑵ 极窄列（40 < 44：无漏斗、仅 chevron 槽 8 + 间距 6 → 可用宽 = 40−32−14 < 0）：
        //    文字整体让位（空文本，图标优先），标题经 tooltip 可达
        AstTableModel tn12 = new AstTableModel(Arrays.asList(
            new AstTableColumn("窄", 40, AstTable.Align.LEFT, true, AstTableColumn.Fixed.NONE, null),
            new AstTableColumn("宽", 200)));
        tn12.addRow("a", "b");
        final AstTableCore tc12 = new AstTableCore(tn12);
        tc12.refresh();
        tc12.table.setSize(240, 96);
        tc12.table.doLayout();
        JTableHeader th12 = tc12.table.getTableHeader();
        th12.setSize(240, 36);
        BufferedImage timg12 = new BufferedImage(240, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg12 = timg12.createGraphics();
        th12.paint(tg12);
        tg12.dispose();
        javax.swing.JLabel tlb12 = (javax.swing.JLabel) th12.getDefaultRenderer()
            .getTableCellRendererComponent(tc12.table, "窄", false, false, -1, 0);
        assert "".equals(tlb12.getText())
            : "P1 §1.1⑵ 极窄列（图标带 ≥ 文字区）文字整体让位, got " + tlb12.getText();
        assert "窄".equals(tlb12.getToolTipText()) : "P1 §1.1⑵ 极窄列 tooltip 提供完整标题";
        assert !hasInk(timg12, 0, 8, 21, 28, tc12.headerBg())
            : "P1 §1.1⑵ 极窄列 chevron（[22, 30]）之前无文字墨迹";

        // --- T3: 列冻结（冻结覆盖层 + 命中重定向；冻结带像素/交互/回归断言）---
        AstTableModel fsm = new AstTableModel(Arrays.asList(
            new AstTableColumn("F0", 120, AstTable.Align.LEFT, true, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("F1", 100, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("M2", 200),
            new AstTableColumn("M3", 200),
            new AstTableColumn("M4", 200),
            new AstTableColumn("F5", 120, AstTable.Align.LEFT, true, AstTableColumn.Fixed.RIGHT, null)));
        fsm.addRow("a0", "b0", "c0", "d0", "e0", "f0");
        fsm.addRow("a1", "b1", "c1", "d1", "e1", "f1");
        fsm.addRow("a2", "b2", "c2", "d2", "e2", "f2");
        final AstTableCore fc = new AstTableCore(fsm);
        fc.refresh();
        assert fc.hasFrozen() && fc.frozenLeftCount() == 2 && fc.frozenRightCount() == 1
            : "T3 冻结集合 = 左前缀 2 + 右后缀 1";
        assert !fc.table.isFrozenViewColumn(2) && fc.table.isFrozenViewColumn(5)
            : "T3 冻结列判定（中列否 / 右冻结列是）";
        // 滚动装配：视口宽 440 < 表宽 940 → 可横向滚动；高 170 保证无竖滚动条干扰
        fc.setSize(440, 170);
        layoutTree(fc);
        JTableHeader fh = fc.table.getTableHeader();
        int vw = fc.table.getVisibleRect().width;
        int sepL = fc.frozenLeftWidth() - 1;             // 左带内缘（视觉 x）
        int bandR = vw - fc.frozenRightWidth();          // 右带视觉起点
        assert fc.frozenLeftWidth() == 220 && fc.frozenRightWidth() == 120 : "T3 冻结带宽 = 声明宽";
        assert vw < 940 && vw > 300 : "T3 前置：视口宽 440（实际 " + vw + "）";
        BufferedImage imgA = new BufferedImage(440, 170, BufferedImage.TYPE_INT_ARGB);
        BufferedImage imgB = new BufferedImage(440, 170, BufferedImage.TYPE_INT_ARGB);
        BufferedImage imgC = new BufferedImage(440, 170, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fgg = imgA.createGraphics();
        fc.paint(fgg);   // dx = 0
        fgg.dispose();
        assert rgbNear(imgA.getRGB(sepL, 60), fc.freezeSeparator()) : "T3 左冻结分隔线像素";
        assert rgbNear(imgA.getRGB(bandR, 60), fc.freezeSeparator()) : "T3 右冻结分隔线像素";
        // 横向滚动 → 冻结带逐像素不变（像素断言范围避开底部滚动条区）+ 中带确实滚动
        fc.scrollHorizontalTo(200);
        assert fc.horizontalScroll() == 200 : "T3 横向滚动到位";
        fgg = imgB.createGraphics();
        fc.paint(fgg);   // dx = 200
        fgg.dispose();
        assert regionEquals(imgA, imgB, 0, 0, sepL, 131) : "T3 滚动后左冻结带逐像素不变（含表头）";
        assert regionEquals(imgA, imgB, bandR, 0, 439, 131) : "T3 滚动后右冻结带逐像素不变（含表头）";
        assert !regionEquals(imgA, imgB, 240, 40, 300, 100) : "T3 中间滚动列随滚动移动（滚动真实发生）";
        // 滚到底右冻结带仍稳定
        fc.scrollHorizontalTo(500);
        fgg = imgC.createGraphics();
        fc.paint(fgg);
        fgg.dispose();
        assert regionEquals(imgB, imgC, bandR, 0, 439, 131) : "T3 右冻结带在滚动全程逐像素不变";
        // 选择联动：冻结区/滚动区/右冻结区点击同一选择口径（事件局部坐标 = 视觉 + dx）
        fc.scrollHorizontalTo(200);
        press(fc.table, 100 + 200, 32 + 16, 1, 0);          // 视觉 100 ∈ 左带，y=48 = 桥行 1
        assert fc.getSelectedRow() == 1 : "T3 冻结区点击选中桥行 1, got " + fc.getSelectedRow();
        press(fc.table, 260 + 200, 2 * 32 + 16, 1, 0);      // 视觉 260 ∈ 中带，y=80 = 桥行 2
        assert fc.getSelectedRow() == 2 : "T3 滚动区点击选中桥行 2（跨区联动）";
        BufferedImage imgS = new BufferedImage(440, 170, BufferedImage.TYPE_INT_ARGB);
        fgg = imgS.createGraphics();
        fc.paint(fgg);
        fgg.dispose();
        // 行区采样按内核坐标（+36 表头偏移）：桥行 2 的行底在冻结带与滚动带同为选中底
        assert rgbNear(imgS.getRGB(100, 36 + 2 * 32 + 16), fc.selectedBg()) : "T3 选中行底覆盖冻结带";
        assert rgbNear(imgS.getRGB(260, 36 + 2 * 32 + 16), fc.selectedBg()) : "T3 选中行底覆盖滚动带";
        press(fc.table, bandR + 60 + 200, 32 + 16, 1, 0);   // 视觉 bandR+60 ∈ 右带
        assert fc.getSelectedRow() == 1 : "T3 右冻结区点击选中桥行 1";
        fc.clearSelection();
        // 冻结列编辑：双击（视觉坐标）→ 编辑器落在视觉矩形 → 提交回写
        press(fc.table, 100 + 200, 32 + 16, 2, 0);
        assert fc.table.isEditing() && fc.table.getEditingColumn() == 0 : "T3 冻结列双击进入编辑";
        Rectangle edb = fc.table.getEditorComponent().getBounds();
        assert edb.x == 200 && edb.width == 120 : "T3 编辑器位于冻结列视觉矩形, got " + edb;
        JTextField ftf = (JTextField) fc.table.getEditorComponent();
        ftf.setText("A9");
        fc.table.getCellEditor().stopCellEditing();
        assert "A9".equals(fc.table.getValueAt(1, 0)) : "T3 冻结列编辑回写（覆盖层）";
        assert "a1".equals(fsm.getValueAtView(1, 0)) : "T3 模型本体不变（覆盖层语义）";
        // P3 审查：冻结带内脏条补画（左带前缘 = 行首；整带行底填充会盖掉底层脏条，
        // paintFrozenBand 步骤 2.5 同墨补画——Fixed.LEFT 首列组合视觉闭合）
        assert fc.isRawRowDirty(1) : "P3 冻结组合前置：编辑冻结列 (1,0) 已标脏";
        BufferedImage dimgF = new BufferedImage(440, 170, BufferedImage.TYPE_INT_ARGB);
        Graphics2D dfg = dimgF.createGraphics();
        fc.paint(dfg);
        dfg.dispose();
        assert rgbNear(dimgF.getRGB(1, 36 + 32 + 16), fc.dirtyBarInk())
            : "P3 冻结组合：冻结带内脏条（x=1 墨迹）";
        assert rgbNear(dimgF.getRGB(10, 36 + 32 + 16), fc.rowBackground(1))
            : "P3 冻结组合：条宽 3px（x=10 行底）";
        assert rgbNear(dimgF.getRGB(1, 36 + 16), fc.rowBackground(0))
            : "P3 冻结组合：非脏行无条";
        // 编辑冻结列时横向滚动 → 编辑器跟随视觉位置
        press(fc.table, 100 + 200, 32 + 16, 2, 0);
        assert fc.table.isEditing() : "T3 再次进入冻结列编辑";
        fc.scrollHorizontalTo(0);
        assert fc.table.getEditorComponent().getX() == 0 : "T3 冻结编辑器随滚动跟随视觉位置";
        fc.table.getCellEditor().cancelCellEditing();
        // 冻结列表头点击排序（左带 / 右带）；P1-C③ 起点击点取标题区（x=60），避开冻结列
        // 漏斗命中带 [w−40,w−12]=[80,108]——漏斗区点击现在打开筛选面板（新语义），不排序
        fc.scrollHorizontalTo(200);
        press(fh, 60 + 200, 18, 1, 0);                      // 视觉 60 = F0 表头标题区
        assert fsm.getSortLeaf() == 0 && fsm.getSortDir() == AstTableModel.SortDir.ASC
            : "T3 冻结列表头点击升序";
        press(fh, bandR + 60 + 200, 18, 1, 0);              // 视觉 bandR+60 = F5 表头
        assert fsm.getSortLeaf() == 5 : "T3 右冻结列表头点击排序";
        fc.setSort(0, AstTableModel.SortDir.NONE);
        // 冻结列行首展开指示（视觉坐标）
        fc.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（T3 冻结列行首展开指示视觉坐标探针）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "X" + r; }
        });
        press(fc.table, 4 + 200, 16, 1, 0);
        assert fc.table.getRowCount() == 4 : "T3 冻结列 0 行首指示点击展开";
        press(fc.table, 4 + 200, 16, 1, 0);
        assert fc.table.getRowCount() == 3 : "T3 冻结列 0 行首指示点击收起";
        // 冻结列滚动进可见不吸走横向滚动
        fc.scrollHorizontalTo(200);
        fc.table.scrollRectToVisible(new Rectangle(50, 0, 10, 10));   // 底层矩形落在冻结列内
        assert fc.horizontalScroll() == 200 : "T3 冻结列 scrollRectToVisible 不改变横向滚动";

        // 无 Fixed 列回归口径：冻结路径整体旁路
        AstTableModel nfm = m3();
        AstTableCore nfc = new AstTableCore(nfm);
        nfc.refresh();
        assert !nfc.hasFrozen() && nfc.frozenLeftCount() == 0 && nfc.frozenRightCount() == 0
            && !nfc.table.isFrozenViewColumn(0)
            : "T3 无 Fixed 列：冻结路径旁路（零变化回归口径）";

        // --- V2 树表格：平表零回归门禁 / 树形几何像素 / 命中分流 / C7 互斥 / 导出 / 冻结组合
        //     （spec 2026-09-26-tree-table-design §6-1/2/6/8/9；测试即规格）---
        // ⑴ 平表零回归门禁（spec §6-1）：全 -1 树登记实例（语义 = 平表）与平表实例逐字节 samePixels
        AstTableModel pxm = new AstTableModel(Arrays.asList(
            new AstTableColumn("P0", 160), new AstTableColumn("P1", 120)));
        pxm.addRow("r0", 1);
        pxm.addRow("r1", 2);
        pxm.addRow("r2", 3);
        AstTableCore pxc = new AstTableCore(pxm);
        pxc.refresh();
        pxc.table.setSize(280, 3 * 32);
        pxc.table.doLayout();
        BufferedImage pxImg = shot(pxc.table, 280, 3 * 32);
        AstTableModel txm = new AstTableModel(Arrays.asList(
            new AstTableColumn("P0", 160), new AstTableColumn("P1", 120)));
        txm.addRow(-1, new Object[]{"r0", 1});
        txm.addRow(-1, new Object[]{"r1", 2});
        txm.addRow(-1, new Object[]{"r2", 3});
        AstTableCore txc = new AstTableCore(txm);
        txc.refresh();
        txc.table.setSize(280, 3 * 32);
        txc.table.doLayout();
        BufferedImage txImg = shot(txc.table, 280, 3 * 32);
        assert regionEquals(pxImg, txImg, 0, 0, 279, 3 * 32 - 1)
            : "V2 §6-1 全 -1 树登记实例与平表实例逐字节 samePixels（零回归红线）";

        // ⑵ 树形几何/像素（spec §6-2）：收起=根集 → expand 后子行入视图；chevron 仅 hasChildren
        //    行；缩进逐级 +TREE_INDENT(16)；文本起点右移
        AstTableModel trm = new AstTableModel(Arrays.asList(
            new AstTableColumn("物料", 160), new AstTableColumn("数量", 80)));
        trm.addRow(-1, new Object[]{"成品总装", 1});
        trm.addRow(0, new Object[]{"部件机加", 2});
        trm.addRow(1, new Object[]{"零件螺栓", 24});
        trm.addRow(-1, new Object[]{"成品包装", 1});
        int tGreat = trm.addRow(2, new Object[]{"超长零件名称工单层级文本断言XYZ", 99});   // depth3（先行登记）
        final AstTableCore trc = new AstTableCore(trm);
        trc.refresh();
        CoreTable trt = trc.table;
        trt.setSize(240, 4 * 32);
        trt.doLayout();
        assert trt.getRowCount() == 2 : "V2 树默认全收起（视图 = 根集）, got " + trt.getRowCount();
        trm.setRowExpanded(0, true);
        trc.refresh();
        assert trt.getRowCount() == 3 : "V2 expand 后子行入视图, got " + trt.getRowCount();
        trm.setRowExpanded(1, true);
        trc.refresh();
        assert trt.getRowCount() == 4 : "V2 孙层入视图, got " + trt.getRowCount();
        trm.setRowExpanded(2, true);
        trc.refresh();
        assert trm.depthOf(tGreat) == 3 && trt.getRowCount() == 5 : "V2 depth3 行入视图";
        // DFS 前序（节点先于子树）：raw0→raw1→raw2→raw4(孙之子，depth3)→raw3（后登记根）
        assert "成品总装".equals(trt.getValueAt(0, 0)) && "部件机加".equals(trt.getValueAt(1, 0))
            && "零件螺栓".equals(trt.getValueAt(2, 0))
            && "超长零件名称工单层级文本断言XYZ".equals(trt.getValueAt(3, 0))
            && "成品包装".equals(trt.getValueAt(4, 0))
            : "V2 视图 = DFS 扁平化可见树";
        BufferedImage tim = shot(trt, 240, 4 * 32);
        Color tBg0 = trc.rowBackground(0);
        assert hasInk(tim, 1, 10, 13, 22, tBg0) : "V2 hasChildren 根行行首 chevron 墨迹";
        assert !hasInk(tim, 1, 3 * 32 + 10, 13, 3 * 32 + 22, trc.rowBackground(3)) : "V2 叶子行无 chevron";
        assert hasInk(tim, 17, 32 + 10, 27, 32 + 22, trc.rowBackground(1))
            : "V2 depth1 chevron 位于 +TREE_INDENT";
        assert !hasInk(tim, 1, 32 + 10, 13, 32 + 22, trc.rowBackground(1))
            : "V2 depth1 行首 [0,16) 无 chevron（缩进真实发生）";
        assert hasInk(tim, 33, 2 * 32 + 10, 43, 2 * 32 + 22, trc.rowBackground(2))
            : "V2 depth2 chevron 位于 +2×TREE_INDENT";
        assert !hasInk(tim, 28, 32 + 8, 42, 32 + 24, trc.rowBackground(1))
            : "V2 depth1 文本起点右移（[28,42) 无墨）";
        assert hasInk(tim, 44, 32 + 8, 100, 32 + 24, trc.rowBackground(1)) : "V2 depth1 文本位于 44+";
        // 深缩进窄可用宽 → 省略号截断 + tooltip 完整内容（内容显示硬规则：不硬裁剪）
        javax.swing.table.TableCellRenderer tcr = trt.getDefaultRenderer(Object.class);
        javax.swing.JLabel tlb = (javax.swing.JLabel) tcr.getTableCellRendererComponent(
            trt, trt.getValueAt(3, 0), false, false, 3, 0);
        assert tlb.getText().endsWith("…")
            : "V2 深缩进窄可用宽 → 省略号截断（不硬裁剪）, got " + tlb.getText();
        assert "超长零件名称工单层级文本断言XYZ".equals(tlb.getToolTipText())
            : "V2 截断时 tooltip 提供完整内容";
        javax.swing.JLabel tlbShort = (javax.swing.JLabel) tcr.getTableCellRendererComponent(
            trt, trt.getValueAt(0, 0), false, false, 0, 0);
        assert "成品总装".equals(tlbShort.getText()) && tlbShort.getToolTipText() == null
            : "V2 未截断格文本原样、无 tooltip";

        // ⑶ 命中分流（spec §3.2）：chevron 带（[depth×16, +16)）点击收展；带外/叶子行不收展
        press(trt, 40, 80, 1, 0);   // depth2 孙行 chevron 带
        assert trt.getRowCount() == 4 : "V2 depth2 chevron 命中收起孙层, got " + trt.getRowCount();
        assert !trm.isTreeExpanded(2) : "V2 命中写树展开集（独立于 C7）";
        press(trt, 40, 80, 1, 0);
        assert trt.getRowCount() == 5 && trm.isTreeExpanded(2) : "V2 再次命中展开孙层";
        press(trt, 4, 80, 1, 0);   // depth2 缩进带前缘（chevron 带外）
        assert trt.getRowCount() == 5 : "V2 缩进带 chevron 区外点击不收展";
        press(trt, 8, 3 * 32 + 16, 1, 0);   // 叶子根行行首
        assert trt.getRowCount() == 5 && trc.getSelectedRow() == 3
            : "V2 叶子行行首点击不收展（交还选择语义）";

        // ⑷ C7 互斥（spec §5/§6-8）：树模式 expandable() 短路——详情不渲染不命中
        trc.setRowExpandText(new java.util.function.Function<Integer, String>() {
            /**
             * 自检展开详情文案（V2 C7 互斥探针：树模式 expandable 让位、树命中优先）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "DETAIL#" + r; }
        });
        assert !trc.expandable() : "V2 树模式 expandable() 语义让位（互斥）";
        press(trt, 8, 16, 1, 0);   // 行 0 chevron 带：树命中优先（非 C7 +1 详情行）
        // 收起 raw0 子树：视图 = [raw0, raw3]（收起隐藏子孙、保留本行）= 2 行；
        // 若 C7 抢占命中则此处为 5+1 详情行 = 6（互斥裁定由行数钉死）
        assert trt.getRowCount() == 2 : "V2 树命中优先：收起 raw0 子树（C7 详情行不出现）, got " + trt.getRowCount();
        press(trt, 8, 16, 1, 0);
        assert trt.getRowCount() == 5 : "V2 再点恢复展开";
        for (int vr = 0; vr < trt.getRowCount(); vr++)
            assert trt.getRowHeight(vr) == 32 : "V2 树模式全部行高 = 数据行（无 EXPAND_H 区块）";
        trm.toggleExpanded(0);   // 直改 C7 状态（树用户不可达路径；断言渲染口径让位）
        trc.refresh();
        assert trt.getRowCount() == 5 : "V2 互斥：C7 直改状态不产出详情行（桥行 = 纯视图行）, got " + trt.getRowCount();
        assert trt.getRowHeight(0) == 32 : "V2 互斥：C7 直改状态不产生 EXPAND_H 高度";
        trm.toggleExpanded(0);
        trc.refresh();

        // ⑸ 导出（spec §6-9）：管线零改动——可见子行在 TSV、收起子树不在
        AstTable trex = new AstTable(new AstTableColumn[]{
            new AstTableColumn("物料", 120), new AstTableColumn("数量", 80)});
        trex.getModel().addRow(-1, new Object[]{"总装", 1});
        trex.getModel().addRow(0, new Object[]{"部件", 2});
        trex.getModel().addRow(0, new Object[]{"备件", 3});
        assert trex.toTsv().split("\r\n").length == 2 : "V2 收起子树不导出（表头+根）, got " + trex.toTsv();
        trex.getModel().setRowExpanded(0, true);
        String tsvT = trex.toTsv();
        assert tsvT.split("\r\n").length == 4 && tsvT.contains("部件") && tsvT.contains("备件")
            : "V2 可见子行随视图导出, got " + tsvT;

        // ⑹ 冻结首列 + 树组合（spec §3.3/§6-6）：横向滚动后 chevron/缩进经冻结覆盖层同墨可见
        //    （构造：冻结列底层几何已滚出视口，渲染遗漏即 chevron 消失 → 红）
        AstTableModel ftm = new AstTableModel(Arrays.asList(
            new AstTableColumn("F0", 140, AstTable.Align.LEFT, true, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("M1", 160), new AstTableColumn("M2", 200)));
        ftm.addRow(-1, new Object[]{"F根", 1, "x"});
        ftm.addRow(0, new Object[]{"F子", 2, "y"});
        ftm.addRow(1, new Object[]{"F孙", 4, "w"});   // depth2：F子 须有子才有 depth1 chevron
        ftm.addRow(-1, new Object[]{"F叶", 3, "z"});
        final AstTableCore ftc = new AstTableCore(ftm);
        ftm.setRowExpanded(0, true);   // 展开 F根 → depth1 行入视图（默认全收起无子行可断言）
        ftm.setRowExpanded(1, true);   // 展开 F子 → depth1 chevron 生效（hasChildren）+ depth2 对照行
        ftc.refresh();
        ftc.setSize(440, 220);   // 高度须容纳表头+4 行+横向滚动条（内容 500 > 视口 440 必现滚动条）
        layoutTree(ftc);
        ftc.scrollHorizontalTo(200);
        BufferedImage fimT = new BufferedImage(440, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fgt = fimT.createGraphics();
        ftc.paint(fgt);
        fgt.dispose();
        int tHdr = 36;   // default 档表头高（行区采样偏移）
        assert hasInk(fimT, 1, tHdr + 10, 13, tHdr + 22, ftc.rowBackground(0))
            : "V2 冻结带：根行 chevron 可见";
        assert hasInk(fimT, 17, tHdr + 32 + 10, 27, tHdr + 32 + 22, ftc.rowBackground(1))
            : "V2 冻结带：depth1 缩进 + chevron 同墨可见";
        assert !hasInk(fimT, 33, tHdr + 2 * 32 + 10, 43, tHdr + 2 * 32 + 22, ftc.rowBackground(2))
            : "V2 冻结带：depth2 叶子行自身命中带无 chevron（对照）";
        assert !hasInk(fimT, 1, tHdr + 3 * 32 + 10, 13, tHdr + 3 * 32 + 22, ftc.rowBackground(3))
            : "V2 冻结带：根级叶子行行首无 chevron（对照）";
        ftc.scrollHorizontalTo(0);

        // ⑺ 键盘收展（spec §3.2/§6-7）：lead 行 →/← 收展（有子行生效）；叶子行交还既有
        //    左右列导航语义（与平表实例对照——不吞键红线）
        AstTableModel km = new AstTableModel(Arrays.asList(
            new AstTableColumn("K0", 120), new AstTableColumn("K1", 80)));
        km.addRow(-1, new Object[]{"父", 1});
        km.addRow(0, new Object[]{"子", 2});
        km.addRow(-1, new Object[]{"叶", 3});
        final AstTableCore kc = new AstTableCore(km);
        kc.refresh();
        CoreTable kt = kc.table;
        kt.setSize(220, 4 * 32);
        kt.doLayout();
        kc.setSelectedRow(0);
        key(kt, "RIGHT", "selectNextColumn");
        assert kt.getRowCount() == 3 : "V2 lead 行 RIGHT 展开子层（收起=双根 2 行）, got " + kt.getRowCount();
        assert kc.getSelectedRow() == 0 : "V2 RIGHT 展开后 lead 保持（键盘焦点连续性）";
        key(kt, "LEFT", "selectPreviousColumn");
        assert kt.getRowCount() == 2 : "V2 lead 行 LEFT 收起子层, got " + kt.getRowCount();
        assert kc.getSelectedRow() == 0 : "V2 LEFT 收起后 lead 保持";
        km.setRowExpanded(0, true);
        kc.refresh();
        assert kt.getRowCount() == 3 : "V2 展开复位（叶子行用例前提）";
        kc.setSelectedRow(2);   // 视图行 2 = 叶（无子）——左右键须交还列导航
        kt.setColumnSelectionInterval(0, 0);   // 列选择基线（默认 -1，首个 RIGHT 会先落到 0）
        key(kt, "RIGHT", "selectNextColumn");
        assert kt.getRowCount() == 3 && kt.getSelectedColumn() == 1
            : "V2 叶子行 RIGHT 不吞键：列导航右移、树状态不变, got rows=" + kt.getRowCount()
              + " col=" + kt.getSelectedColumn();
        key(kt, "LEFT", "selectPreviousColumn");
        assert kt.getSelectedColumn() == 0 : "V2 叶子行 LEFT 交还列导航左移";
        // 平表对照：同构平表实例叶子行左右键行为逐值一致（零改动口径）
        AstTableModel kfm = new AstTableModel(Arrays.asList(
            new AstTableColumn("K0", 120), new AstTableColumn("K1", 80)));
        kfm.addRow("父", 1);
        kfm.addRow("子", 2);
        kfm.addRow("叶", 3);
        final AstTableCore kfc = new AstTableCore(kfm);
        kfc.refresh();
        CoreTable kft = kfc.table;
        kft.setSize(220, 4 * 32);
        kft.doLayout();
        kfc.setSelectedRow(2);
        kft.setColumnSelectionInterval(0, 0);   // 列选择基线（与树实例同口径）
        key(kft, "RIGHT", "selectNextColumn");
        assert kft.getSelectedColumn() == 1 : "V2 平表对照 RIGHT 列导航右移";
        key(kft, "LEFT", "selectPreviousColumn");
        assert kft.getSelectedColumn() == 0 : "V2 平表对照 LEFT 列导航左移";
        assert kft.getRowCount() == 3 : "V2 平表键盘不产生结构变化";

        // ⑻ 审查 Minor ③：鼠标 chevron 点击与键盘共用 toggle——收展不清选中（一致性）
        kc.setSelectedRow(0);
        press(kt, 8, 16, 1, 0);   // 行 0 chevron 带（收起 raw0 子树）
        assert kt.getRowCount() == 2 && kc.getSelectedRow() == 0
            : "V2 鼠标 chevron 收展保留选中（与键盘一致）, got rows=" + kt.getRowCount()
              + " sel=" + kc.getSelectedRow();
        press(kt, 8, 16, 1, 0);   // 再展开（状态复位）
        assert kt.getRowCount() == 3 && kc.getSelectedRow() == 0 : "V2 鼠标再展开选中保持";

        // ⑼ 审查 Minor ①：updateUI 重装后重捕获——回退须解析到 UI 默认动作而非自家包装
        //    （委托链恒一；若无摘键重捕获，回退=上一代包装 → 此断言红）
        javax.swing.Action wrapBefore = kft.getActionMap().get("astTreeNavRight");
        kft.updateUI();
        kfc.refresh();
        assert kft.treeNavRightFallback != null
            && kft.treeNavRightFallback != kft.getActionMap().get("astTreeNavRight")
            && kft.treeNavRightFallback != wrapBefore
            : "V2 updateUI 重捕获：回退 = UI 默认动作（非自家包装/上一代包装）";
        kfc.setSelectedRow(2);
        kft.setColumnSelectionInterval(0, 0);
        key(kft, "RIGHT", "selectNextColumn");
        assert kft.getSelectedColumn() == 1 : "V2 updateUI 后叶子 RIGHT 仍列导航右移";
        key(kft, "LEFT", "selectPreviousColumn");
        assert kft.getSelectedColumn() == 0 : "V2 updateUI 后叶子 LEFT 仍列导航左移";

        // ⑽ spec §4 正交共存（审查 Minor ②）：列组×树 / spans×树 / 汇总×树——列维度与
        //    行维度互不干涉（渲染不崩 + 各自语义照常；汇总走可见视图 = C8 口径延伸）
        AstTableModel gcm = new AstTableModel(Arrays.asList(
            new AstTableColumn("组一", Arrays.asList(
                new AstTableColumn("G0", 100), new AstTableColumn("G1", 100))),
            new AstTableColumn("G2", 100)));
        int gRoot = gcm.addRow(-1, new Object[]{"根", 1, "x"});
        gcm.addRow(gRoot, new Object[]{"子", 2, "y"});
        final AstTableCore gcc = new AstTableCore(gcm);
        gcc.refresh();
        CoreTable gct = gcc.table;
        gct.setSize(300, 3 * 32);
        gct.doLayout();
        assert gct.getColumnCount() == 3 : "V2 列组×树：叶子列照常拍平, got " + gct.getColumnCount();
        assert gct.getRowCount() == 1 : "V2 列组×树：树默认收起";
        gcm.setRowExpanded(gRoot, true);
        gcc.refresh();
        assert gct.getRowCount() == 2 : "V2 列组×树：树收展照常";
        BufferedImage gim = shot(gct, 300, 3 * 32);
        assert hasInk(gim, 1, 10, 13, 22, gcc.rowBackground(0)) : "V2 列组×树：首叶列 chevron 照常";
        gcm.setSpan(gRoot, 0, 2, 1);
        gcm.setSummary(1, null);   // null → 默认求和
        gcc.refresh();
        assert Arrays.equals(gcm.getSpan(gRoot, 0), new int[]{2, 1}) : "V2 spans×树：合并登记照常";
        assert (Integer) gcm.getSummary(1) == 3 : "V2 汇总×树：可见视图求和(1+2)照常";
        shot(gct, 300, 3 * 32);   // 合并+汇总+树共存渲染不崩（合并视觉语义已钉死于 P1-C② 族）
        gcm.setRowExpanded(gRoot, false);
        gcc.refresh();
        assert (Integer) gcm.getSummary(1) == 1 : "V2 汇总随可见视图收起变化（视图口径）";

        // --- P1-C② 合并渲染像素断言（spec §2 九条语义逐条钉死；
        //     设计文档 docs/superpowers/specs/2026-09-23-table-span-design.md §2，测试即规格）---
        // 样例：4 行 × 3 列（列宽 100，锚点文本含特征字）；每条先渲染基线再渲染加 span 对比墨迹。
        AstTableModel spm = new AstTableModel(Arrays.asList(
            new AstTableColumn("C0", 100), new AstTableColumn("C1", 100), new AstTableColumn("C2", 100)));
        spm.addRow("锚点跨列合并渲染像素断言ABCDEF", "b0", "c0");
        spm.addRow("a1", "b1", "c1");
        spm.addRow("a2", "b2", "c2");
        spm.addRow("a3", "b3", "c3");
        final AstTableCore spc = new AstTableCore(spm);
        CoreTable spt = spc.table;
        spc.refresh();
        spt.setSize(300, 4 * 32);
        spt.doLayout();
        Color spBg0 = spc.rowBackground(0);   // fillBlank（偶数素行）
        Color spBg1 = spc.rowBackground(1);   // fillBase（斑马行）
        BufferedImage spBase = shot(spt, 300, 4 * 32);
        // ① 跨列：span(0,0,1,2) → 锚点文本跨出 col0（col1 深部区间出现墨迹，基线该区间无；
        //    col0 内墨迹右缘 ≥ col0 宽的 80%）
        spm.setSpan(0, 0, 1, 2);
        spc.refresh();   // 门面契约：src 变更后必经 refresh（span 存在性缓存随之重算）
        BufferedImage imgSpan = shot(spt, 300, 4 * 32);
        assert rightmostInk(imgSpan, 0, 8, 99, 24, spBg0) >= 80 : "P1-C②① col0 内墨迹右缘 ≥ col0 宽的 80%, got "
            + rightmostInk(imgSpan, 0, 8, 99, 24, spBg0);
        assert !hasInk(spBase, 150, 8, 190, 24, spBg0) : "P1-C②① 前置：基线 col1 深部区间无墨迹";
        assert hasInk(imgSpan, 150, 8, 190, 24, spBg0) : "P1-C②① 锚点墨迹跨入 col1（跨出 col0）";
        spm.clearSpans();
        spc.refresh();
        // ② 覆盖：span(0,0,2,1) → 被覆盖格 (vr=1,c=0) 无文本墨迹（基线有）、填充 = 锚点行行底色
        spm.setSpan(0, 0, 2, 1);
        spc.refresh();
        imgSpan = shot(spt, 300, 4 * 32);
        assert hasInk(spBase, 14, 38, 96, 58, spBg1) : "P1-C②② 前置：基线被覆盖格 (1,0) 有文本墨迹";
        // 探针带起点 38→44：锚点文本在合并区（高 64）垂直居中，墨迹下缘 = 32+字高/2——
        // macOS CJK 逻辑字体替换后字高更高（实测下缘 y38），38 起点会扫到锚点自身墨迹。
        // 44 起点容忍锚点字高 ≤ 24px（再高必顶破 32px 行高契约）；回归时被覆盖格自身
        // 文本带仍以行 1 中心 y≈48 成带（约 [42,54]），与 [44,58] 必相交，检出能力不减。
        assert !hasInk(imgSpan, 14, 44, 96, 58, spBg0) : "P1-C②② span 后被覆盖格无文本墨迹";
        assert rgbNear(imgSpan.getRGB(50, 48), spBg0) : "P1-C②② 被覆盖格填充 = 合并区底色";
        // ③ 跨行：锚点墨迹垂直中心 ≈ r0+r1 中点 32（±行高/4 = ±8）；r0/r1 分隔线在锚点列区间
        //    被覆盖填色抹除（合并区外 col2 分隔线保持）
        int cy3 = inkCenterY(imgSpan, 2, 2, 98, 62, spBg0);
        assert cy3 >= 24 && cy3 <= 40 : "P1-C②③ 锚点墨迹垂直中心 ≈ 32(±8), got " + cy3;
        assert hasInk(spBase, 2, 31, 98, 31, spBg0) : "P1-C②③ 前置：基线 r0/r1 分隔线在锚点列有墨迹";
        assert !hasInk(imgSpan, 2, 31, 10, 31, spBg0) : "P1-C②③ 合并区内横向分隔线被抹除（锚点列区间，探针避开锚文本 x≥12 墨带）";
        assert hasInk(imgSpan, 202, 31, 298, 31, spBg0) : "P1-C②③ 合并区外分隔线保持（col2）";
        spm.clearSpans();
        spc.refresh();
        // ④ 边界钳制（专用样例：锚点 col1 值为长文本）：span(0,1,1,3)（colspan 越界，锚点非末列
        //    ——钳制 while 体真正执行）→ 不抛异常、模型原样、colspan 钳为 2 后锚文本伸入 col2、墨迹不出表宽
        AstTableModel cm4 = new AstTableModel(Arrays.asList(
            new AstTableColumn("D0", 100), new AstTableColumn("D1", 100), new AstTableColumn("D2", 100)));
        cm4.addRow("x0", "钳制锚点长文本跨列断言XYZ", "z0");
        cm4.addRow("x1", "y1", "z1");
        cm4.addRow("x2", "y2", "z2");
        cm4.addRow("x3", "y3", "z3");
        AstTableCore cc4 = new AstTableCore(cm4);
        CoreTable ct4 = cc4.table;
        cc4.refresh();
        ct4.setSize(300, 4 * 32);
        ct4.doLayout();
        Color bg4 = cc4.rowBackground(0);
        BufferedImage cBase4 = shot(ct4, 300, 4 * 32);
        cm4.setSpan(0, 1, 1, 3);
        cc4.refresh();
        int[] spClamp = cm4.getSpan(0, 1);
        assert spClamp[0] == 1 && spClamp[1] == 3 : "P1-C②④ 前置：模型 span 原样存储（钳制仅在渲染层）";
        BufferedImage cImg4 = shot(ct4, 300, 4 * 32);   // 渲染不抛异常
        assert !hasInk(cBase4, 240, 8, 285, 24, bg4) : "P1-C②④ 前置：基线 col2 深部区间无墨迹（z0 止于 ~230）";
        assert hasInk(cImg4, 240, 8, 285, 24, bg4) : "P1-C②④ 锚点墨迹伸入 col2（colspan 钳为 2 后跨列）";
        assert rightmostInk(cImg4, 200, 8, 296, 24, bg4) <= 290
            : "P1-C②④ 墨迹不出表宽（文本钳到合并宽 176 → ≤288；探针 x≤296 避开 x=299 纵向分隔线）, got "
            + rightmostInk(cImg4, 200, 8, 296, 24, bg4);
        // ⑤ 展开行跳过：展开 vr=0 详情 + span(0,0,2,1) → 锚点墨迹垂直中心 ≈ r0+r2 中点 72（±8，
        //    详情行不计数）；被覆盖数据行（vr=2）无墨迹（基线有）
        spc.setRowExpandText(new Function<Integer, String>() {
            /**
             * 自检展开详情文案（P1-C②⑤ 展开行跳过 span 渲染探针）。
             *
             * @param r 数据行 raw 下标
             * @return 详情文案
             */
            public String apply(Integer r) { return "详情#" + r; }
        });
        spc.toggleExpandedAtViewRow(0);
        assert spt.getRowCount() == 5 : "P1-C②⑤ 前置：展开后 5 行, got " + spt.getRowCount();
        spt.setSize(300, 32 + 80 + 3 * 32);
        spt.doLayout();
        BufferedImage spExpBase = shot(spt, 300, 208);
        spm.setSpan(0, 0, 2, 1);
        spc.refresh();
        imgSpan = shot(spt, 300, 208);
        int cy5 = inkCenterY(imgSpan, 2, 2, 98, 142, spBg0);
        assert cy5 >= 64 && cy5 <= 80 : "P1-C②⑤ 锚点墨迹垂直中心 ≈ 72(±8，详情行不计数), got " + cy5;
        assert hasInk(spExpBase, 14, 116, 96, 140, spBg0) : "P1-C②⑤ 前置：基线 vr2 col0（a1）有墨迹";
        assert !hasInk(imgSpan, 14, 116, 96, 140, spBg0) : "P1-C②⑤ 被覆盖数据行（vr=2，跳过详情行）无墨迹";
        spm.clearSpans();
        spc.refresh();
        spc.toggleExpandedAtViewRow(0);   // 收起，恢复 4 行
        assert spt.getRowCount() == 4 : "P1-C②⑥ 前置：收起恢复 4 行";
        // ⑥a 过滤掉锚点行：span 不渲染（幸存行文本照常，不再被覆盖）
        spm.setSpan(0, 0, 2, 1);
        spc.refresh();
        spc.setFilter(0, "a1");
        assert spt.getRowCount() == 1 : "P1-C②⑥a 前置：只剩 a1, got " + spt.getRowCount();
        imgSpan = shot(spt, 300, 4 * 32);
        assert hasInk(imgSpan, 14, 8, 96, 24, spBg0) : "P1-C②⑥a 幸存行文本照常渲染（span 不再覆盖）";
        spc.clearFilter();
        // ⑥b 过滤掉被覆盖行（非锚点行）：合并仍渲染，覆盖集按剩余可见行钳制重算
        AstTableModel fm6 = new AstTableModel(Arrays.asList(
            new AstTableColumn("C0", 100), new AstTableColumn("C1", 100)));
        fm6.addRow("k0", "m0");
        fm6.addRow("k1", "skip");
        fm6.addRow("k2", "m2");
        fm6.addRow("k3", "m3");
        AstTableCore fc6 = new AstTableCore(fm6);
        CoreTable ft6 = fc6.table;
        fc6.refresh();
        ft6.setSize(200, 4 * 32);
        ft6.doLayout();
        BufferedImage fBase6 = shot(ft6, 200, 4 * 32);
        assert hasInk(fBase6, 112, 70, 196, 90, fc6.rowBackground(2)) : "P1-C②⑥b 前置：m2（未覆盖）有墨迹";
        fm6.setSpan(0, 1, 2, 1);
        fc6.refresh();
        fBase6 = shot(ft6, 200, 4 * 32);
        assert !hasInk(fBase6, 112, 38, 196, 58, fc6.rowBackground(0)) : "P1-C②⑥b 前置：未过滤时 skip 格被覆盖";
        fc6.setFilter(1, "m");
        assert ft6.getRowCount() == 3 : "P1-C②⑥b 前置：skip 行被滤除, got " + ft6.getRowCount();
        imgSpan = shot(ft6, 200, 4 * 32);
        assert !hasInk(imgSpan, 112, 38, 196, 58, fc6.rowBackground(0))
            : "P1-C②⑥b 过滤后 m2 被合并覆盖（覆盖集随视图钳制重算）";
        int cy6 = inkCenterY(imgSpan, 102, 2, 198, 62, fc6.rowBackground(0));
        assert cy6 >= 24 && cy6 <= 40 : "P1-C②⑥b 锚点墨迹中心 ≈ 32(±8), got " + cy6;
        fc6.clearFilter();
        // ⑦ 排序跟随：翻转排序 → 锚点墨迹随锚点数据行移动到新位置
        spm.setSpan(0, 0, 2, 1);
        spc.refresh();
        imgSpan = shot(spt, 300, 4 * 32);
        int cy7a = inkCenterY(imgSpan, 2, 2, 98, 62, spBg0);
        assert cy7a >= 24 && cy7a <= 40 : "P1-C②⑦ 前置：无排序锚点中心 ≈ 32, got " + cy7a;
        spc.setSort(1, AstTableModel.SortDir.DESC);   // b3..b0 → 锚点 raw0 移到 vr3
        assert "b3".equals(spt.getValueAt(0, 1)) : "P1-C②⑦ 前置：降序首行 b3";
        imgSpan = shot(spt, 300, 4 * 32);
        int cy7b = inkCenterY(imgSpan, 2, 98, 98, 126, spBg1);
        assert cy7b >= 104 && cy7b <= 120 : "P1-C②⑦ 排序后锚点墨迹随行移动到 vr3（中心 ≈112）, got " + cy7b;
        spc.setSort(1, AstTableModel.SortDir.NONE);
        spm.clearSpans();
        spc.refresh();
        // ⑧ 自定义 renderer 列：col1 注入 renderer + span(0,0,1,2) → col1 内容保持（不被覆盖）、
        //    col0 锚点不越入 col1
        final Color solid = new Color(0x22, 0x66, 0xCC);
        spt.getColumnModel().getColumn(1).setCellRenderer(new SolidColorRenderer(solid));
        spm.setSpan(0, 0, 1, 2);
        spc.refresh();
        imgSpan = shot(spt, 300, 4 * 32);
        assert rgbNear(imgSpan.getRGB(150, 16), solid) : "P1-C②⑧ 自定义 renderer 列内容保持（不被覆盖）";
        assert allNear(imgSpan, 104, 4, 196, 28, solid) : "P1-C②⑧ col0 锚点不越入 col1（col1 区域全为 renderer 色）";
        spt.getColumnModel().getColumn(1).setCellRenderer(null);
        spm.clearSpans();
        spc.refresh();
        // ⑩ 视口回看（clip 界定回归）：锚点行在 clip 上缘之上、合并矩形伸入 clip → 合并段仍画
        //    （回看界 = 全模型最大 rowspan；若无回看，合并区在 clip 内的段漏画、露出被覆盖行自身底色）
        AstTableModel lm10 = new AstTableModel(Arrays.asList(
            new AstTableColumn("L0", 100), new AstTableColumn("L1", 100)));
        for (int i = 0; i < 24; i++) lm10.addRow("r" + i, "s" + i);
        lm10.setSpan(18, 0, 4, 1);
        AstTableCore lc10 = new AstTableCore(lm10);
        CoreTable lt10 = lc10.table;
        lc10.refresh();
        lt10.setSize(200, 24 * 32);
        lt10.doLayout();
        Color lbg18 = lc10.rowBackground(18);   // fillBlank（偶数素行 = 锚点行底）
        Color lbg21 = lc10.rowBackground(21);   // fillBase（斑马行 = 被覆盖行自身底）
        BufferedImage limg10 = new BufferedImage(200, 24 * 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D lg10 = limg10.createGraphics();
        lg10.setClip(0, 20 * 32, 200, 2 * 32);   // clip 只覆盖行 20-21（锚点行 18 在其上方）
        lt10.paint(lg10);
        lg10.dispose();
        assert rgbNear(limg10.getRGB(50, 21 * 32 + 16), lbg18)
            : "P1-C②⑩ 视口回看：合并区伸入 clip 的段按锚点行底填充, got 被覆盖行自身底色（未回看漏画）";
        assert rgbNear(limg10.getRGB(50, 21 * 32 + 16), lbg21) == false
            : "P1-C②⑩ 前置：行 21 自身底 = 斑马 fillBase（与锚点行底可区分）";
        // ⑪ 过滤路径 span 缓存一致性（终审 I2 回归）：过滤隐藏行 → 对隐藏锚点行 setSpan →
        //    clearFilter → 合并必须立即渲染（桥行口径计数使 rescan 过滤无关；applyFilter 不经
        //    refresh，若按视图行扫描此处将漏渲染且无自愈）
        AstTableModel hm11 = new AstTableModel(Arrays.asList(
            new AstTableColumn("H0", 100), new AstTableColumn("H1", 100)));
        hm11.addRow("h0", "k0");
        hm11.addRow("h1", "k1");
        hm11.addRow("h2", "k2");
        AstTableCore hc11 = new AstTableCore(hm11);
        CoreTable ht11 = hc11.table;
        hc11.refresh();
        ht11.setSize(200, 96);
        ht11.doLayout();
        hc11.setFilter(0, "h2");
        assert ht11.getRowCount() == 1 : "P1-C②⑪ 前置：过滤后只剩 h2, got " + ht11.getRowCount();
        hm11.setSpan(0, 0, 2, 1);   // 对被隐藏的锚点行 setSpan
        hc11.refresh();
        hc11.clearFilter();
        assert ht11.getRowCount() == 3 : "P1-C②⑪ 前置：清过滤还原 3 行, got " + ht11.getRowCount();
        BufferedImage himg11 = shot(ht11, 200, 96);
        assert hasInk(himg11, 12, 24, 96, 44, hc11.rowBackground(0))
            : "P1-C②⑪ 锚点墨迹按合并矩形重绘（垂直居中于 r0+r1）";
        assert !hasInk(himg11, 14, 38, 96, 58, hc11.rowBackground(0))
            : "P1-C②⑪ 清过滤后被覆盖格无墨迹（合并渲染立即出现，非残留普通文本）";

        // --- P3-T1: 列级类型化编辑器（NUMBER/CHECKBOX/COMBO/DATE；覆盖层/CellEditListener 通路不变）---
        {
            // 配置期 API：默认 TEXT、链式 editor、comboOptions 防御性拷贝、非法配置 IAE
            AstTableColumn t1Plain = new AstTableColumn("默认", 80);
            assert t1Plain.getEditorType() == AstTableColumn.EditorType.TEXT : "P3-T1 默认编辑器类型 TEXT";
            String[] t1Opts = {"早", "中", "晚"};
            AstTableColumn t1ComboCol = new AstTableColumn("班次", 100)
                .editor(AstTableColumn.EditorType.COMBO, t1Opts);
            t1Opts[0] = "外部改动";   // 外部数组后改不影响列（防御性拷贝）
            assert "早".equals(t1ComboCol.getComboOptions()[0]) : "P3-T1 comboOptions 防御性拷贝";
            assert t1ComboCol.getComboOptions().length == 3 : "P3-T1 COMBO 选项数 = 3";
            boolean t1Threw = false;
            try { new AstTableColumn("x", 80).editor(null); } catch (IllegalArgumentException e) { t1Threw = true; }
            assert t1Threw : "P3-T1 editor(null) 应抛 IAE";
            t1Threw = false;
            try { new AstTableColumn("x", 80).editor(AstTableColumn.EditorType.COMBO); } catch (IllegalArgumentException e) { t1Threw = true; }
            assert t1Threw : "P3-T1 editor(COMBO) 无选项应抛 IAE";
            t1Threw = false;
            try { new AstTableColumn("x", 80).editor(AstTableColumn.EditorType.COMBO, null); } catch (IllegalArgumentException e) { t1Threw = true; }
            assert t1Threw : "P3-T1 editor(COMBO, null) 应抛 IAE";

            // 行为：四类型编辑器（内核 dispatch）
            AstTableColumn t1Num = new AstTableColumn("数量", 100).editor(AstTableColumn.EditorType.NUMBER);
            AstTableColumn t1Chk = new AstTableColumn("启用", 80).editor(AstTableColumn.EditorType.CHECKBOX);
            AstTableColumn t1Com = new AstTableColumn("班次", 100)
                .editor(AstTableColumn.EditorType.COMBO, new String[]{"早", "中", "晚"});
            AstTableColumn t1Dat = new AstTableColumn("日期", 140).editor(AstTableColumn.EditorType.DATE);
            AstTableModel t1m = new AstTableModel(Arrays.asList(t1Num, t1Chk, t1Com, t1Dat));
            // (Object) 消歧：树形 addRow(int,Object...) 重载落地后，数值首参会在
            // addRow(Object...) 与 addRow(int,Object...) 间歧义（JLS 15.12.2.5 双向均不
            // 子类型），显式装箱锁定平表口径——行为与消歧前逐值一致。
            t1m.addRow((Object) 12, true, "早", LocalDate.of(2026, 9, 1));
            final AstTableCore t1c = new AstTableCore(t1m);
            CoreTable t1t = t1c.table;
            t1c.refresh();
            t1t.setSize(420, 96);   // 表宽 = Σ preferred（420）：离屏 doLayout 下列宽才落在声明值
            t1t.doLayout();
            final int[] t1Events = {0};
            t1c.setCellEditListener(new CellEditListener() {
                /**
                 * 自检探针：编辑 V2 之前置——P3-T1 编辑器类型化提交事件计数。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) { t1Events[0]++; }
            });

            // ⑴ NUMBER：非法输入拒绝提交（值不变 + 编辑器未停止）；合法输入类型化提交
            press(t1t, 50, 16, 2, 0);
            assert t1t.isEditing() : "P3-T1⑴ NUMBER 列双击进入编辑";
            assert t1t.getEditorComponent() instanceof JFormattedTextField
                : "P3-T1⑴ NUMBER 编辑器为 JFormattedTextField, got "
                  + t1t.getEditorComponent().getClass().getSimpleName();
            JFormattedTextField t1nf = (JFormattedTextField) t1t.getEditorComponent();
            t1nf.setText("abc");
            assert !t1t.getCellEditor().stopCellEditing() : "P3-T1⑴ 非法输入 abc 提交被拒";
            assert t1t.isEditing() : "P3-T1⑴ 拒绝后编辑器未停止";
            assert Integer.valueOf(12).equals(t1t.getValueAt(0, 0))
                : "P3-T1⑴ 拒绝后值不变, got " + t1t.getValueAt(0, 0);
            assert t1Events[0] == 0 : "P3-T1⑴ 拒绝不通知监听, got " + t1Events[0];
            t1nf.setText("15");
            assert t1t.getCellEditor().stopCellEditing() : "P3-T1⑴ 合法输入提交成功";
            assert !t1t.isEditing() : "P3-T1⑴ 提交后退出编辑";
            Object t1v = t1t.getValueAt(0, 0);
            assert Integer.valueOf(15).equals(t1v)
                : "P3-T1⑴ NUMBER 类型化提交 Integer 15, got " + t1v
                  + " (" + (t1v == null ? "null" : t1v.getClass().getSimpleName()) + ")";
            assert t1Events[0] == 1 : "P3-T1⑴ 合法提交通知 1 次, got " + t1Events[0];

            // ⑵ CHECKBOX：进入编辑 + 翻转即提交（值翻转 + 监听通知）。
            //    进入编辑只派发 PRESS：双击 RELEASE 会被 BasicTableUI 重派发到编辑组件直接
            //    翻转提交（真实交互 = 双击一次即翻转落格），这里改为组件级 doClick 走同一提交通路。
            t1EditStart(t1t, 0, 1);
            assert t1t.isEditing() && t1t.getEditorComponent() instanceof JCheckBox
                : "P3-T1⑵ CHECKBOX 编辑器为 JCheckBox, got "
                  + (t1t.isEditing() ? t1t.getEditorComponent().getClass().getSimpleName() : "未进入编辑");
            JCheckBox t1cb = (JCheckBox) t1t.getEditorComponent();
            assert Boolean.TRUE.equals(t1cb.isSelected()) : "P3-T1⑵ 编辑器反映当前值 true";
            t1cb.doClick();   // 真实翻转路径：ItemEvent → 立即提交
            assert !t1t.isEditing() : "P3-T1⑵ 翻转即提交（退出编辑）";
            assert Boolean.FALSE.equals(t1t.getValueAt(0, 1))
                : "P3-T1⑵ 值翻转 false, got " + t1t.getValueAt(0, 1);
            assert t1Events[0] == 2 : "P3-T1⑵ 通知累计 2 次, got " + t1Events[0];

            // ⑶ COMBO：选项 = 列元数据（选项数断言）；选择即提交（PRESS-only 进入，同上口径）
            t1EditStart(t1t, 0, 2);
            assert t1t.isEditing() && t1t.getEditorComponent() instanceof JComboBox
                : "P3-T1⑶ COMBO 编辑器为 JComboBox, got "
                  + (t1t.isEditing() ? t1t.getEditorComponent().getClass().getSimpleName() : "未进入编辑");
            JComboBox t1combo = (JComboBox) t1t.getEditorComponent();
            assert t1combo.getItemCount() == 3 : "P3-T1⑶ COMBO 选项数 = 3, got " + t1combo.getItemCount();
            assert "早".equals(t1combo.getSelectedItem()) : "P3-T1⑶ 编辑器反映当前值 早";
            t1combo.setSelectedIndex(2);   // 真实选择路径：ActionEvent → 立即提交
            assert !t1t.isEditing() : "P3-T1⑶ 选择即提交";
            assert "晚".equals(t1t.getValueAt(0, 2)) : "P3-T1⑶ 提交值 = 选项 晚, got " + t1t.getValueAt(0, 2);
            assert t1Events[0] == 3 : "P3-T1⑶ 通知累计 3 次, got " + t1Events[0];

            // ⑷ DATE：双击进入编辑 → 弹层打开（延迟一拍，SecondaryLoop 泵事件队列）→
            //    选择日期即提交（LocalDate 类型化）
            t1EditStart(t1t, 0, 3);
            assert t1t.isEditing() && t1t.getEditorComponent() instanceof AstDatePicker
                : "P3-T1⑷ DATE 编辑器为 AstDatePicker, got "
                  + (t1t.isEditing() ? t1t.getEditorComponent().getClass().getSimpleName() : "未进入编辑");
            final AstDatePicker t1dp = (AstDatePicker) t1t.getEditorComponent();
            t1PumpEvents();   // 弹层延迟一拍打开：泵到 showDatePicker 落位后的事件拍
            assert t1dp.isOpen() : "P3-T1⑷ 编辑开始即弹出日期选择层";
            t1dp.onDayClick(LocalDate.of(2026, 9, 15), null);   // 包内可见：真实「选日」路径（listener → 提交）
            assert !t1t.isEditing() : "P3-T1⑷ 选择日期即提交";
            assert LocalDate.of(2026, 9, 15).equals(t1t.getValueAt(0, 3))
                : "P3-T1⑷ 提交值 = LocalDate 2026-09-15, got " + t1t.getValueAt(0, 3);
            assert t1Events[0] == 4 : "P3-T1⑷ 通知累计 4 次, got " + t1Events[0];
        }

        // --- P3-T2: 矩形粘贴（Ctrl+V 事务写入）+ 脏行标记/批量提交 ---
        {
            // 绑定存在性：WHEN_FOCUSED Ctrl+V → astPaste（编辑态让位编辑器原生粘贴，action 内守卫）
            KeyStroke p3ks = KeyStroke.getKeyStroke("control V");
            Object p3key = t.getInputMap(JComponent.WHEN_FOCUSED).get(p3ks);
            Action p3paste = p3key == null ? null : t.getActionMap().get(p3key);
            assert p3paste != null : "P3-T2 WHEN_FOCUSED Ctrl+V 绑定存在";

            // 剪贴板环境守卫（P1-C① 先例口径）：无系统剪贴板环境该粘贴块跳过（其余断言照常）
            boolean p3cb = false;
            try { p3cb = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (p3cb) {
                AstTableColumn p3n = new AstTableColumn("数量", 100).editor(AstTableColumn.EditorType.NUMBER);
                AstTableColumn p3s = new AstTableColumn("名称", 100);
                AstTableModel p3m = new AstTableModel(Arrays.asList(p3n, p3s));
                p3m.addRow((Object) 0, "r0");   // (Object) 消歧树形 addRow(int,...) 重载（同上注）
                p3m.addRow((Object) 0, "r1");
                p3m.addRow((Object) 0, "r2");
                final AstTableCore p3c = new AstTableCore(p3m);
                CoreTable p3t = p3c.table;
                p3c.refresh();
                p3t.setSize(200, 96);   // = Σ preferred：离屏 doLayout 下列宽落在声明值
                p3t.doLayout();
                final int[] p3cnt = {0};
                p3c.setCellEditListener(new CellEditListener() {
                    /**
                     * 自检探针：P3-T2 粘贴往返逐格编辑事件计数。
                     *
                     * @param rawRow 数据行 raw 下标
                     * @param leafCol 叶列下标
                     * @param oldVal 编辑前值
                     * @param newVal 编辑后值
                     */
                    public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) { p3cnt[0]++; }
                });
                // 粘贴动作取自 p3t 自身的绑定（Action 落点 = 所属内核的 pasteFromClipboard）
                Action p3tPaste = p3t.getActionMap().get(p3t.getInputMap(JComponent.WHEN_FOCUSED).get(p3ks));
                assert p3tPaste != null : "P3-T2 p3t 自身 Ctrl+V 绑定存在";

                // M5 往返：toTsv → parseTsvGrid 无损（copyTsvToClipboard → 粘贴同数据往返语义）
                java.util.List<String> p3hdr = Arrays.asList("数量", "名称");
                java.util.List<java.util.List<String>> p3cells =
                    new java.util.ArrayList<java.util.List<String>>();
                p3cells.add(Arrays.asList("11", "甲"));
                p3cells.add(Arrays.asList("22", "乙"));
                java.util.List<String[]> p3grid = parseTsvGrid(
                    org.swelement.framework.util.TableExportUtil.toTsv(p3hdr, p3cells));
                assert p3grid.size() == 3
                    && "数量".equals(p3grid.get(0)[0]) && "名称".equals(p3grid.get(0)[1])
                    && "11".equals(p3grid.get(1)[0]) && "甲".equals(p3grid.get(1)[1])
                    && "22".equals(p3grid.get(2)[0]) && "乙".equals(p3grid.get(2)[1])
                    : "P3-T2 M5 toTsv→parseTsvGrid 往返无损, got " + p3grid.size() + " 行";

                // ⑴ 合成剪贴板 TSV（3 行 × 2 列）→ 粘贴 → 逐格值 + 脏行 {0,1,2} + 逐格通知 6 次
                setClipboardText("11\t甲\r\n22\t乙\r\n33\t丙\r\n");
                p3tPaste.actionPerformed(new ActionEvent(p3t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert Integer.valueOf(11).equals(p3t.getValueAt(0, 0)) : "P3-T2⑴ (0,0)=11, got " + p3t.getValueAt(0, 0);
                assert "甲".equals(p3t.getValueAt(0, 1)) : "P3-T2⑴ (0,1)=甲, got " + p3t.getValueAt(0, 1);
                assert Integer.valueOf(22).equals(p3t.getValueAt(1, 0)) : "P3-T2⑴ (1,0)=22, got " + p3t.getValueAt(1, 0);
                assert "乙".equals(p3t.getValueAt(1, 1)) : "P3-T2⑴ (1,1)=乙, got " + p3t.getValueAt(1, 1);
                assert Integer.valueOf(33).equals(p3t.getValueAt(2, 0)) : "P3-T2⑴ (2,0)=33, got " + p3t.getValueAt(2, 0);
                assert "丙".equals(p3t.getValueAt(2, 1)) : "P3-T2⑴ (2,1)=丙, got " + p3t.getValueAt(2, 1);
                assert p3c.isRawRowDirty(0) && p3c.isRawRowDirty(1) && p3c.isRawRowDirty(2)
                    : "P3-T2⑴ 粘贴 3 行全标脏";
                assert p3cnt[0] == 6 : "P3-T2⑴ 逐格通知 6 次, got " + p3cnt[0];
                assert p3c.lastPasteRejection == null : "P3-T2⑴ 成功粘贴无拒绝信息";

                // ⑵ 越界截断：剪贴板 4 列（表 2 列）只取 2 列；4 行（表 3 行）只写 3 行
                setClipboardText("1\t2\t3\t4\r\n5\t6\t7\t8\r\n9\t10\t11\t12\r\n13\t14\t15\t16\r\n");
                p3tPaste.actionPerformed(new ActionEvent(p3t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert p3t.getColumnCount() == 2 && Integer.valueOf(1).equals(p3t.getValueAt(0, 0))
                    && "2".equals(p3t.getValueAt(0, 1)) : "P3-T2⑵ 4 列截断为 2 列";
                assert Integer.valueOf(5).equals(p3t.getValueAt(1, 0)) && Integer.valueOf(9).equals(p3t.getValueAt(2, 0))
                    : "P3-T2⑵ 4 行截断为 3 行";
                assert p3c.lastPasteRejection == null : "P3-T2⑵ 截断不拒绝（合法写入）";

                // ⑶ 类型拒绝回滚（事务）：NUMBER 列塞 "abc" → 整批不变（无半写）
                setClipboardText("abc\tX\r\n77\tY\r\n");
                int p3before = p3cnt[0];
                p3tPaste.actionPerformed(new ActionEvent(p3t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert p3c.lastPasteRejection != null && p3c.lastPasteRejection.contains("abc")
                    : "P3-T2⑶ 拒绝信息含原值, got " + p3c.lastPasteRejection;
                assert Integer.valueOf(1).equals(p3t.getValueAt(0, 0)) : "P3-T2⑶ 拒绝后 (0,0) 不变";
                assert "2".equals(p3t.getValueAt(0, 1)) : "P3-T2⑶ 拒绝后 (0,1) 不变（整批无半写）";
                assert p3cnt[0] == p3before : "P3-T2⑶ 拒绝不通知监听";

                // ⑷ 编辑态让位：编辑中触发粘贴动作 → 不写覆盖层（编辑器原生粘贴优先）
                MouseEvent p3ev = new MouseEvent(p3t, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK, 0, 0, 2, false);
                assert p3t.editCellAt(1, 0, p3ev) : "P3-T2⑷ 前置：进入 (1,0) 编辑";
                ((JFormattedTextField) p3t.getEditorComponent()).setText("999");
                setClipboardText("555\tZ\r\n");
                p3tPaste.actionPerformed(new ActionEvent(p3t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert Integer.valueOf(5).equals(p3t.getValueAt(1, 0)) : "P3-T2⑷ 编辑态粘贴不写覆盖层";
                assert p3t.isEditing() : "P3-T2⑷ 编辑保持（让位编辑器）";
                assert p3cnt[0] == p3before : "P3-T2⑷ 编辑态粘贴不通知";
                p3t.getCellEditor().cancelCellEditing();

                // ⑸ clearEditOverlay（setRows/clearRows 门面路径）清脏
                assert p3c.isRawRowDirty(0) : "P3-T2⑸ 前置：行 0 脏";
                p3c.clearEditOverlay();
                assert !p3c.isRawRowDirty(0) && !p3c.isRawRowDirty(1) && !p3c.isRawRowDirty(2)
                    : "P3-T2⑸ clearEditOverlay 清脏";
            } else {
                System.out.println("[SKIP] P3-T2 paste selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }

            // ⑹ 脏条视觉 + commitEdit 标记（离屏，无剪贴板依赖）
            AstTableColumn p3a = new AstTableColumn("A", 200);
            AstTableColumn p3b = new AstTableColumn("B", 200);
            AstTableModel p3dm = new AstTableModel(Arrays.asList(p3a, p3b));
            p3dm.addRow("d0", "x");
            p3dm.addRow("d1", "x");
            AstTableCore p3dc = new AstTableCore(p3dm);
            p3dc.refresh();
            CoreTable p3dt = p3dc.table;
            p3dt.setSize(400, 96);   // = Σ preferred：列宽落在声明值
            p3dt.doLayout();
            p3dc.commitEdit(1, 0, "edited");   // 内核写覆盖层即标记
            assert p3dc.isRawRowDirty(1) && !p3dc.isRawRowDirty(0) : "P3-T2⑹ commitEdit 写覆盖层即脏";
            BufferedImage p3img = shot(p3dt, 400, 96);
            Color p3ink = p3dc.dirtyBarInk();
            assert rgbNear(p3img.getRGB(1, 48), p3ink) : "P3-T2⑹ 脏行行首 3px 竖条（x=1 墨迹）";
            assert rgbNear(p3img.getRGB(10, 48), p3dc.rowBackground(1)) : "P3-T2⑹ 条宽 3px（x=10 仍行底）";
            assert rgbNear(p3img.getRGB(1, 16), p3dc.rowBackground(0)) : "P3-T2⑹ 非脏行无竖条";
        }

        // --- 编辑 V2（T1）：粘贴空串统一清格（CHECKBOX/COMBO/DATE）+ onPasted 聚合通知 ---
        {
            AstTableColumn v2cb = new AstTableColumn("启用", 80).editor(AstTableColumn.EditorType.CHECKBOX);
            AstTableColumn v2co = new AstTableColumn("类别", 80)
                .editor(AstTableColumn.EditorType.COMBO, new String[]{"甲", "乙"});
            AstTableColumn v2dt = new AstTableColumn("日期", 120).editor(AstTableColumn.EditorType.DATE);
            AstTableColumn v2nm = new AstTableColumn("数量", 80).editor(AstTableColumn.EditorType.NUMBER);
            AstTableColumn v2tx = new AstTableColumn("名称", 80);
            AstTableModel v2m = new AstTableModel(Arrays.asList(v2cb, v2co, v2dt, v2nm, v2tx));
            v2m.addRow(Boolean.TRUE, "甲", LocalDate.of(2026, 1, 1), Integer.valueOf(1), "r0");
            v2m.addRow(Boolean.FALSE, "乙", LocalDate.of(2026, 2, 2), Integer.valueOf(2), "r1");
            v2m.addRow(Boolean.TRUE, "甲", LocalDate.of(2026, 3, 3), Integer.valueOf(3), "r2");
            final AstTableCore v2core = new AstTableCore(v2m);
            CoreTable v2t = v2core.table;
            v2core.refresh();
            v2t.setSize(440, 96);   // = Σ preferred：离屏 doLayout 下列宽落在声明值
            v2t.doLayout();
            final int[] v2cellCnt = {0};   // 逐格通知计数（与聚合通知并存口径）
            v2core.setCellEditListener(new CellEditListener() {
                /**
                 * 自检探针：编辑 V2 逐格通知计数（与 onPasted 聚合通知并存的口径断言）。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) { v2cellCnt[0]++; }
            });
            final int[] v2fires = {0};     // onPasted 聚合回调计数
            final int[][] v2args = {{-1}, {-1}, {-1}, {-1}};   // 最近一次 rowCount/colCount/firstRow/lastRow
            v2core.setPasteListener(new AstTable.PasteListener() {
                /**
                 * 自检探针：编辑 V2 粘贴聚合回调计数并记录最近一次 rowCount/colCount/firstRow/lastRow。
                 *
                 * @param rowCount 本次粘贴的行数
                 * @param colCount 本次粘贴的列数
                 * @param firstRow 受影响首行（桥行）
                 * @param lastRow 受影响末行（桥行）
                 */
                public void onPasted(int rowCount, int colCount, int firstRow, int lastRow) {
                    v2fires[0]++;
                    v2args[0][0] = rowCount; v2args[1][0] = colCount;
                    v2args[2][0] = firstRow; v2args[3][0] = lastRow;
                }
            });
            KeyStroke v2ks = KeyStroke.getKeyStroke("control V");
            Action v2paste = v2t.getActionMap().get(v2t.getInputMap(JComponent.WHEN_FOCUSED).get(v2ks));
            assert v2paste != null : "编辑V2 v2t 自身 Ctrl+V 绑定存在";

            boolean v2cbOk = false;
            try { v2cbOk = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard() != null; }
            catch (Throwable headless) { }
            if (v2cbOk) {
                // ⑴ CHECKBOX 空串（空格往返「 」）→ 清格不整批拒绝；同行合法格照常写入
                setClipboardText(" \t甲\r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection == null
                    : "编辑V2⑴ CHECKBOX 空串不整批拒绝, got " + v2core.lastPasteRejection;
                assert "".equals(v2t.getValueAt(0, 0))
                    : "编辑V2⑴ CHECKBOX 空串清格（覆盖层 \"\"）, got " + v2t.getValueAt(0, 0);
                assert "甲".equals(v2t.getValueAt(0, 1)) : "编辑V2⑴ 同行合法格照常写入";
                assert v2cellCnt[0] == 2 : "编辑V2⑴ 逐格通知 2 次, got " + v2cellCnt[0];
                assert v2fires[0] == 1 : "编辑V2⑴ onPasted 单次回调, got " + v2fires[0];
                assert v2args[0][0] == 1 && v2args[1][0] == 2 && v2args[2][0] == 0 && v2args[3][0] == 0
                    : "编辑V2⑴ onPasted 参数 行=1/列=2/首=0/末=0, got "
                      + v2args[0][0] + "/" + v2args[1][0] + "/" + v2args[2][0] + "/" + v2args[3][0];

                // ⑵ COMBO 空串 → 清格；同行 CHECKBOX "0"→FALSE、DATE 合法值照常类型化
                setClipboardText("0\t\t2026-09-27\r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection == null
                    : "编辑V2⑵ COMBO 空串不整批拒绝, got " + v2core.lastPasteRejection;
                assert Boolean.FALSE.equals(v2t.getValueAt(0, 0)) : "编辑V2⑵ CHECKBOX 0→FALSE";
                assert "".equals(v2t.getValueAt(0, 1))
                    : "编辑V2⑵ COMBO 空串清格（覆盖层 \"\"）, got " + v2t.getValueAt(0, 1);
                assert LocalDate.of(2026, 9, 27).equals(v2t.getValueAt(0, 2)) : "编辑V2⑵ DATE 合法值类型化";
                assert v2cellCnt[0] == 5 : "编辑V2⑵ 逐格通知累计 5 次, got " + v2cellCnt[0];
                assert v2fires[0] == 2 && v2args[0][0] == 1 && v2args[1][0] == 3
                    && v2args[2][0] == 0 && v2args[3][0] == 0
                    : "编辑V2⑵ onPasted 累计 2 次参数 1/3/0/0, got " + v2fires[0] + " 次 "
                      + v2args[0][0] + "/" + v2args[1][0] + "/" + v2args[2][0] + "/" + v2args[3][0];

                // ⑶ DATE 空串（空格往返）→ 清格（与 NUMBER 既有清格口径一致的回归钉）
                setClipboardText("1\t乙\t \r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection == null
                    : "编辑V2⑶ DATE 空串不整批拒绝, got " + v2core.lastPasteRejection;
                assert Boolean.TRUE.equals(v2t.getValueAt(0, 0)) : "编辑V2⑶ CHECKBOX 1→TRUE";
                assert "乙".equals(v2t.getValueAt(0, 1)) : "编辑V2⑶ COMBO 合法值照常写入";
                assert "".equals(v2t.getValueAt(0, 2))
                    : "编辑V2⑶ DATE 空串清格（覆盖层 \"\"）, got " + v2t.getValueAt(0, 2);
                assert v2cellCnt[0] == 8 : "编辑V2⑶ 逐格通知累计 8 次, got " + v2cellCnt[0];
                assert v2fires[0] == 3 : "编辑V2⑶ onPasted 累计 3 次, got " + v2fires[0];

                // ⑷ 混合矩形（3×5，有值 + 空串交错，含全空行）→ 全部逐格落位
                setClipboardText("true\t甲\t2026-01-02\t10\t甲行\r\n"
                    + "\t\t\t\t\r\n"
                    + "0\t乙\t\t20\t\r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection == null
                    : "编辑V2⑷ 混合矩形不整批拒绝, got " + v2core.lastPasteRejection;
                assert Boolean.TRUE.equals(v2t.getValueAt(0, 0)) && "甲".equals(v2t.getValueAt(0, 1))
                    && LocalDate.of(2026, 1, 2).equals(v2t.getValueAt(0, 2))
                    && Integer.valueOf(10).equals(v2t.getValueAt(0, 3)) && "甲行".equals(v2t.getValueAt(0, 4))
                    : "编辑V2⑷ 首行有值格类型化落位";
                assert "".equals(v2t.getValueAt(1, 0)) && "".equals(v2t.getValueAt(1, 1))
                    && "".equals(v2t.getValueAt(1, 2)) && "".equals(v2t.getValueAt(1, 3))
                    && "".equals(v2t.getValueAt(1, 4)) : "编辑V2⑷ 全空行五格全清";
                assert Boolean.FALSE.equals(v2t.getValueAt(2, 0)) && "乙".equals(v2t.getValueAt(2, 1))
                    && "".equals(v2t.getValueAt(2, 2)) && Integer.valueOf(20).equals(v2t.getValueAt(2, 3))
                    && "".equals(v2t.getValueAt(2, 4)) : "编辑V2⑷ 末行混合落位（空串格清格）";
                assert v2cellCnt[0] == 23 : "编辑V2⑷ 逐格通知累计 23 次, got " + v2cellCnt[0];
                assert v2fires[0] == 4 && v2args[0][0] == 3 && v2args[1][0] == 5
                    && v2args[2][0] == 0 && v2args[3][0] == 2
                    : "编辑V2⑷ onPasted 累计 4 次参数 行=3/列=5/首=0/末=2, got " + v2fires[0] + " 次 "
                      + v2args[0][0] + "/" + v2args[1][0] + "/" + v2args[2][0] + "/" + v2args[3][0];

                // ⑸ 拒绝路径：NUMBER 塞 "abc" → 整批拒绝、无半写、逐格通知不增
                setClipboardText("abc\t甲\t2026-01-01\t1\tX\r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection != null && v2core.lastPasteRejection.contains("abc")
                    : "编辑V2⑸ 类型不符整批拒绝, got " + v2core.lastPasteRejection;
                assert v2cellCnt[0] == 23 : "编辑V2⑸ 拒绝路径逐格通知不增, got " + v2cellCnt[0];
                assert v2fires[0] == 4 : "编辑V2⑸ 拒绝路径 onPasted 不触发, got " + v2fires[0];
                assert Boolean.TRUE.equals(v2t.getValueAt(0, 0)) && "甲行".equals(v2t.getValueAt(0, 4))
                    : "编辑V2⑸ 拒绝后现场不变（无半写）";

                // ⑹ setPasteListener(null) 清除：再粘贴仍成功写入但不再聚合回调（逐格通知照常）
                v2core.setPasteListener(null);
                setClipboardText("1\t乙\t2026-01-03\t1\tY\r\n");
                v2paste.actionPerformed(new ActionEvent(v2t, ActionEvent.ACTION_PERFORMED, "paste"));
                assert v2core.lastPasteRejection == null : "编辑V2⑹ 清除监听后粘贴仍成功";
                assert "Y".equals(v2t.getValueAt(0, 4)) : "编辑V2⑹ 清除监听后值照常写入";
                assert v2fires[0] == 4 : "编辑V2⑹ 清除后 onPasted 不再回调, got " + v2fires[0];
                assert v2cellCnt[0] == 28 : "编辑V2⑹ 逐格通知并存累计 28 次, got " + v2cellCnt[0];
            } else {
                System.out.println("[SKIP] 编辑V2 paste selfCheck: 系统剪贴板不可用（headless/受限环境）");
            }
        }

        // --- 行拖拽排序（内核：阈值防误触 / 重排+回调 / 原位 no-op / 展开行跳过 / 筛选门控 / 视觉像素）---
        {
            AstTableModel dm = new AstTableModel(Arrays.asList(
                new AstTableColumn("A", 200), new AstTableColumn("B", 200)));
            dm.addRow("r0", 10);
            dm.addRow("r1", 11);
            dm.addRow("r2", 12);
            final AstTableCore dc = new AstTableCore(dm);
            dc.refresh();
            CoreTable dt = dc.table;
            int rhD = dc.rowHeight();
            dt.setSize(400, 3 * rhD);
            dt.doLayout();
            assert !dc.isDragSortable() : "拖拽默认禁用";
            dc.setDragSortable(true);
            assert dc.isDragSortable() : "开关闭环（内核）";
            final int[] fired = {0, -1, -1};
            dc.setRowDragCallback(new AstTable.RowDragListener() {
                /**
                 * 自检探针：内核拖拽回调计数与最近一次参数。
                 *
                 * @param fromRaw 拖拽起始 raw 行
                 * @param toRaw 拖拽落位 raw 行
                 */
                public void onRowDragged(int fromRaw, int toRaw) {
                    fired[0]++; fired[1] = fromRaw; fired[2] = toRaw;
                }
            });
            // ① 阈值防误触：按下 + 2px 位移 + 原位释放 = 普通点击（不激活、不重排、不回调）
            selfCheckDrag(dt, 40, rhD / 2, 42, rhD / 2 + 1);
            assert !dc.dragActiveForTest() && fired[0] == 0 && dc.getSelectedRow() == 0
                : "内核：2px 位移不进入拖拽（点击选中照常）";
            assert "r0".equals(dm.getValueAtView(0, 0)) : "内核：阈值内不重排";
            // ② 行 0 拖到行 2 中心（间隙 3）：激活 + 指示线像素 + 重排 [r1,r2,r0] + 回调 (0,2)
            selfCheckDrag(dt, 40, rhD / 2, 40, 2 * rhD + rhD / 2);
            assert fired[0] == 1 && fired[1] == 0 && fired[2] == 2
                : "内核：回调 (0,2), got " + fired[0] + " 次 (" + fired[1] + "," + fired[2] + ")";
            assert "r1".equals(dm.getValueAtView(0, 0)) && "r2".equals(dm.getValueAtView(1, 0))
                && "r0".equals(dm.getValueAtView(2, 0)) : "内核：重排后 [r1,r2,r0]";
            assert dc.getSelectedRow() == 2
                : "内核：重排后被拖行保持选中（r0 = raw2 → 桥行 2，AntD 口径）, got " + dc.getSelectedRow();
            // ③ 原位释放（拖行 0 到自身上方间隙 0）：no-op 不回调
            int firedBefore = fired[0];
            selfCheckDrag(dt, 40, 3, 40, 6);   // 位移 3px < 阈值 → 不激活（click 语义）
            selfCheckDrag(dt, 40, rhD / 2, 40, 4);   // 行 0 上缘 → 间隙 0 = 原位
            assert fired[0] == firedBefore && "r1".equals(dm.getValueAtView(0, 0))
                : "内核：原位释放 no-op（不重排不回调）";
            // ④ 筛选门控：开启筛选后手势不可用（viewRow↔rawRow 映射不连续）
            dc.setFilter(0, "r");
            selfCheckDrag(dt, 40, rhD / 2, 40, 2 * rhD + rhD / 2);
            assert fired[0] == firedBefore && "r1".equals(dm.getValueAtView(0, 0))
                : "内核：筛选激活时拖拽不可用";
            dc.clearFilter();
            // ⑤ 展开行跳过：raw0 展开（桥行 [r1,详情,r2,r0]）——详情区上间隙归其数据行后（no-op）；
            //    拖 r0 到末位（间隙 4 == 可见数据行数）为有效落位
            dm.toggleExpanded(0);
            dc.refresh();
            dt.setSize(400, 3 * rhD + AstTableCore.EXPAND_H);
            dt.doLayout();
            int firedDetail = fired[0];
            selfCheckDrag(dt, 40, rhD + AstTableCore.EXPAND_H / 2, 40, rhD + AstTableCore.EXPAND_H / 2 + 6);
            // 按下点在详情行上：展开详情行的按下被 processMouseEvent 上游拦截（无候选 → 不激活）
            assert fired[0] == firedDetail : "内核：展开详情行上按下不产生拖拽";
            // r0（raw2，末行）拖到首行上方 → 间隙 0 → 重排到 raw0（r1 随移到 raw1，展开标记随行）
            int bottomY = 2 * rhD + AstTableCore.EXPAND_H + rhD / 2;
            selfCheckDrag(dt, 40, bottomY, 40, 3);
            assert fired[0] == firedDetail + 1 && fired[1] == 2 && fired[2] == 0
                : "内核：展开组合下拖拽照常（回调 (2,0)）, got " + fired[0] + " 次";
            assert "r0".equals(dm.getValueAtView(0, 0)) && dm.isExpanded(1) && !dm.isExpanded(0)
                : "内核：重排后展开标记随行移动（r1: raw0 → raw1）";
            // ⑥ 拖拽视觉像素：激活期间离屏绘制——被拖行淡染底 + 2px 插入线
            dm.clearRows();
            dm.addRow("a", 1); dm.addRow("b", 2); dm.addRow("c", 3);
            dc.refresh();
            dt.setSize(400, 3 * rhD);
            dt.doLayout();
            long t0 = System.currentTimeMillis();
            int modsD = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_PRESSED, t0, modsD, 40, rhD / 2, 1, false));
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_DRAGGED, t0 + 10, modsD, 40, 2 * rhD + rhD / 2, 1, false));
            assert dc.dragActiveForTest() && dc.dragGapForTest() == 3 : "内核：激活且间隙 3（表尾）";
            assert dt.getCursor() == Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : "内核：拖拽中 MOVE 光标";
            BufferedImage dimg = new BufferedImage(400, 3 * rhD, BufferedImage.TYPE_INT_ARGB);
            Graphics2D dg2 = dimg.createGraphics();
            dt.paint(dg2);
            dg2.dispose();
            // 被拖行（桥行 0）淡染：行首留白区像素 = dragRowVeil ∘ 实效行底（选中行）
            Color veiled = ElementTheme.composite(dc.dragRowVeil(), dc.effectiveRowBg(0));
            assert rgbNear(dimg.getRGB(10, rhD / 2), veiled) : "内核：被拖行淡染底像素";
            // 表尾插入线（钳制到下缘 2px）：dragInsertInk 全宽横线
            assert rgbNear(dimg.getRGB(200, 3 * rhD - 1), dc.dragInsertInk())
                : "内核：插入指示线像素（表尾钳制）";
            // 未拖到过的对照列（无拖拽时该像素为行底/分隔线，此处只需线上两像素同墨）
            assert rgbNear(dimg.getRGB(10, 3 * rhD - 1), dc.dragInsertInk()) : "内核：指示线全宽";
            dt.dispatchEvent(new MouseEvent(dt, MouseEvent.MOUSE_RELEASED, t0 + 20, modsD, 40, 2 * rhD, 1, false));
            assert !dc.dragActiveForTest() && dt.getCursor() == Cursor.getDefaultCursor()
                : "内核：释放后拖拽态清空、光标复位";
            assert fired[0] == firedDetail + 2 && fired[1] == 0 && fired[2] == 2
                : "内核：⑥ 的拖拽回调 (0,2)";
        }

        // --- 批次A② 2.1（T2 评审补钉）：raw→桥行缓存语义/失效——存桥行（详情行占号）/同代复用/
        //     代数失效重键/不在桥与越界 -1（「首建后永不重建」「存视图行非桥行」两种回归均会红）---
        {
            AstTableModel bm = new AstTableModel(Arrays.asList(
                new AstTableColumn("A", 100), new AstTableColumn("B", 100)));
            bm.addRow("r0", 10);
            bm.addRow("r1", 11);
            bm.addRow("r2", 12);
            AstTableCore bc = new AstTableCore(bm);
            bc.refresh();
            // ① 桥行口径：raw0 展开 → 桥行 [r0, 详情, r1, r2]——raw1 的桥行是 2（视图行口径会得 1）
            bm.toggleExpanded(0);
            bc.refresh();
            assert bc.bridgeRowOfRaw(0) == 0 && bc.bridgeRowOfRaw(1) == 2 && bc.bridgeRowOfRaw(2) == 3
                : "2.1 缓存存桥行（展开详情行占号）, got raw1→" + bc.bridgeRowOfRaw(1);
            //    缓存实建钉（终审 I-1）：撤回线扫旁路时代数恒 -1、数组恒空即红——不依赖机器快慢
            //    （热 JIT 下线扫 2 万行仅数 ms，性能钉阈值抓不住回退）
            assert bc.rawBridgeRowGen == bm.viewGen && bc.rawBridgeRowCache.length == bm.rawRowCount()
                : "2.1 缓存实建（非线扫旁路）";
            // ② 同代复用：无结构变更时不重建（缓存数组同一引用）
            int[] sameGen = bc.rawBridgeRowCache;
            bc.bridgeRowOfRaw(2);
            assert bc.rawBridgeRowCache == sameGen : "2.1 同代复用缓存（不逐次重建）";
            // ③ 代数失效重键：setSort（src.sort → viewGen++）后桥行 [r2, r1, r0, 详情]——
            //    首建后永不重建的缓存会答旧位 (raw2→3, raw1→2, raw0→0)
            bc.setSort(1, AstTableModel.SortDir.DESC);
            assert bc.bridgeRowOfRaw(2) == 0 && bc.bridgeRowOfRaw(1) == 1 && bc.bridgeRowOfRaw(0) == 2
                : "2.1 setSort 后代数失效重键, got raw0→" + bc.bridgeRowOfRaw(0);
            bc.setSort(1, AstTableModel.SortDir.NONE);
            // ④ 不在桥 / 越界双 -1：模型级 filter（src.filter → viewGen++，行出桥）隐藏 r1 →
            //    桥行 [r0, 详情, r2]；缓存缺省须为 -1（缺省 0 会把隐藏行错答成桥行 0）
            bm.filter(row -> !"r1".equals(row[0]));
            bc.refresh();
            assert bc.bridgeRowOfRaw(1) == -1 && bc.bridgeRowOfRaw(2) == 2
                : "2.1 模型级筛选隐藏行 -1, got raw1→" + bc.bridgeRowOfRaw(1);
            assert bc.bridgeRowOfRaw(-1) == -1 && bc.bridgeRowOfRaw(3) == -1 : "2.1 越界 raw -1";
            bm.clearFilter();
            bc.refresh();
            //    对照：内核列筛选（setFilter = JTable RowFilter）不改桥——隐藏行仍答其桥行
            //    （与旧线扫同答），可见性归 convertRowIndexToView 判 -1
            bc.setFilter(0, "r0");
            assert bc.bridgeRowOfRaw(1) == 2 && bc.table.convertRowIndexToView(2) == -1
                : "2.1 内核列筛选隐藏行仍在桥（可见性归 convertRowIndexToView）";
            bc.clearFilter();
        }

        // --- 批次A② 2.3：拖拽色层随行平移（着色→拖动→色随行走；泛化 remap 接管拖拽路径，
        //     旧专用版仅平移编辑覆盖层/脏行/撤销栈四层，色层四层不动）---
        {
            AstTableModel cm = new AstTableModel(Arrays.asList(
                new AstTableColumn("A", 200), new AstTableColumn("B", 200)));
            cm.addRow("r0", 10);
            cm.addRow("r1", 11);
            cm.addRow("r2", 12);
            AstTableCore cc = new AstTableCore(cm);
            cc.refresh();
            CoreTable ct = cc.table;
            int rhC = cc.rowHeight();
            ct.setSize(400, 3 * rhC);
            ct.doLayout();
            cc.setDragSortable(true);
            Color cellBgC = new Color(200, 220, 255);
            Color rowBgC = new Color(255, 230, 200);
            Color shiftFgC = new Color(90, 30, 30);
            cc.setCellBackground(0, 0, cellBgC);   // r0（raw0，被拖行）格色 + 行色 + 编辑覆盖层三态随行
            cc.setRowBackground(0, rowBgC);
            cc.setRowForeground(2, shiftFgC);   // r2（raw2）只位移不被拖：拖后落 raw1——抓 map 方向/n 错误
            cc.applyProgrammaticEdit(0, 1, "改");
            selfCheckDrag(ct, 40, rhC / 2, 40, 2 * rhC + rhC / 2);   // r0 拖到表尾：[r1,r2,r0]
            assert "r1".equals(cm.getValueAtView(0, 0)) : "2.3 前置：重排后 [r1,r2,r0]";
            assert cc.cellBackgroundColor(2, 0) == cellBgC && cc.cellBackgroundColor(0, 0) == null
                : "2.3：格色随拖拽平移（raw0 → raw2），原位无残留";
            assert cc.rowBackgroundColor(2) == rowBgC && cc.rowBackgroundColor(0) == null
                : "2.3：行色随拖拽平移（raw0 → raw2）";
            assert cc.rowForegroundColor(1) == shiftFgC && cc.rowForegroundColor(2) == null
                : "2.3：只位移行的行墨随行平移（raw2 → raw1，map 方向）";
            assert "改".equals(cc.cellValueAt(2, 1)) && Integer.valueOf(11).equals(cc.cellValueAt(0, 1))
                : "2.3：编辑覆盖层随拖拽平移（旧专用 remap 语义等价保留）";
            assert cc.isRawRowDirty(2) && !cc.isRawRowDirty(0) : "2.3：脏行标记随拖拽平移（raw0 → raw2）";
            cc.undoEdit();   // 撤销单元键随行：回写 r0 新位 raw2 的原值 10，不串写 raw0（现为 r1）
            assert Integer.valueOf(10).equals(cc.cellValueAt(2, 1)) && Integer.valueOf(11).equals(cc.cellValueAt(0, 1))
                : "2.3：撤销栈随拖拽平移——undo 后 (2,1) 回原值 10, got " + cc.cellValueAt(2, 1)
                + " / (0,1)=" + cc.cellValueAt(0, 1);
        }

        // --- Wave3 终审 M7：COMBO 列单击起编（clickCountToStart=1）+拖拽的「stop 成功提交落位」钉 ---
        //     单击起编的按下同拍「记录拖拽候选 + 起编」（内核候选先于 UI），未做选择直接拖走——
        //     落位时收口 stop 成功提交（提交记 raw 0——先于重排的顺序判别力在脏行断言：脏行
        //     随行平移到 raw 2。事件 raw=0 本身无判别力，与「重排后提交且带陈旧下标」同观测）。纯鼠标全程可达的
        //     stop 成功提交路径（stop 被拒的 NUMBER 非法输入须键盘先行产生）。
        //     判别力：撤 moveRowForDrag 的 closeEditSession(true)（收口）即红——编辑器悬挂
        //     （isEditing 仍 true）、无提交通知、无脏行。
        {
            AstTableModel m7m = new AstTableModel(Arrays.asList(
                new AstTableColumn("A", 100),
                new AstTableColumn("班次", 100)
                    .editor(AstTableColumn.EditorType.COMBO, new String[]{"早", "中", "晚"})));
            m7m.addRow("r0", "早");
            m7m.addRow("r1", "早");
            m7m.addRow("r2", "早");
            AstTableCore m7c = new AstTableCore(m7m);
            m7c.refresh();
            CoreTable m7t = m7c.table;
            int rh7 = m7c.rowHeight();
            m7t.setSize(300, 3 * rh7);
            m7t.doLayout();
            m7c.setDragSortable(true);
            final int[] m7Events = {0};
            final int[] m7Raw = {-1};
            final Object[] m7New = {null};
            m7c.setCellEditListener(new CellEditListener() {
                /**
                 * 自检探针：M7 拖拽收口提交通知计数与参数（提交记 raw 0——先于重排的
                 * 顺序判别力在脏行断言，见收口后注释）。
                 *
                 * @param rawRow 数据行 raw 下标
                 * @param leafCol 叶列下标
                 * @param oldVal 编辑前值
                 * @param newVal 编辑后值
                 */
                public void cellEdited(int rawRow, int leafCol, Object oldVal, Object newVal) {
                    m7Events[0]++; m7Raw[0] = rawRow; m7New[0] = newVal;
                }
            });
            Rectangle m7Cell = m7t.getCellRect(0, 1, false);
            int m7x = m7Cell.x + m7Cell.width / 2, m7y = m7Cell.y + m7Cell.height / 2;
            int m7Mods = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
            long m7Now = System.currentTimeMillis();
            MouseEvent m7Single = new MouseEvent(m7t, MouseEvent.MOUSE_PRESSED,
                m7Now, m7Mods, m7x, m7y, 1, false);
            // 前置对照：默认 clickCountToStart=2，单击不进编辑（驱动同款单击事件）
            assert !m7t.editCellAt(0, 1, m7Single) : "M7 前置：默认双击门槛下单击不进编辑";
            // 单击起编配置（宿主合法配置：COMBO 单击开下拉），真实按下驱动
            ((DefaultCellEditor) m7t.getDefaultEditor(Object.class)).setClickCountToStart(1);
            // 离屏环境 BasicTableUI 起编后 repostEvent 把该按下转交 COMBO 编辑器误开下拉抛
            // IllegalComponentStateException（t1EditStart 注记同因）——拖拽候选与编辑器均已
            // 就绪（候选在 super 之前记录），捕获伪影后继续驱动拖拽段；有窗环境无异常亦成立
            try {
                m7t.dispatchEvent(m7Single);
            } catch (java.awt.IllegalComponentStateException repostOffscreen) {
                // 离屏重派发伪影，见上注
            }
            assert m7t.isEditing() && m7t.getEditorComponent() instanceof JComboBox
                : "M7：单击起编（clickCountToStart=1 真实按下路径）";
            JComboBox m7Combo = (JComboBox) m7t.getEditorComponent();
            assert "早".equals(m7Combo.getSelectedItem()) : "M7：编辑器反映当前值 早";
            // 同一按住的手势拖到表尾（间隙 3）再释放：落位收口
            m7t.dispatchEvent(new MouseEvent(m7t, MouseEvent.MOUSE_DRAGGED, m7Now + 10,
                m7Mods, m7x, 2 * rh7 + rh7 / 2, 1, false));
            assert m7c.dragActiveForTest() : "M7：起编的按下同拍升级为拖拽（候选仍活）";
            m7t.dispatchEvent(new MouseEvent(m7t, MouseEvent.MOUSE_RELEASED, m7Now + 20,
                m7Mods, m7x, 2 * rh7, 1, false));
            // 收口-提交-落位三联：编辑器关、提交通知记 raw 0、脏行/覆盖层随行平移到 raw 2。
            // 提交先于重排的顺序判别力在末条脏行断言：事件 raw=0 与「重排后提交且未换算
            // 下标」同观测，无判别力；唯有「提交已落账 → 脏行随行平移到 raw 2（raw 0 净）」
            // 才能分辨两条路径
            assert !m7t.isEditing() : "M7：拖拽落位收口关闭编辑器（stop 成功）";
            assert m7Events[0] == 1 && m7Raw[0] == 0 && "早".equals(m7New[0])
                : "M7：stop 提交记 raw 0（1 次, 早；先于重排由脏行断言判别）, got " + m7Events[0] + " 次 raw="
                + m7Raw[0] + " val=" + m7New[0];
            assert "r1".equals(m7m.getValueAtView(0, 0)) && "r0".equals(m7m.getValueAtView(2, 0))
                : "M7：重排后 [r1,r2,r0]";
            assert m7c.isRawRowDirty(2) && !m7c.isRawRowDirty(0)
                : "M7：提交覆盖层/脏行随行平移（raw0 → raw2）——顺序判别力在此断言";
        }

        // --- 四主题对比度矩阵（绘制同口径派生方法）---
        String saved = ThemeManager.getCurrent().getName();
        try {
            for (String tn : ALL_THEMES) {
                ThemeManager.setCurrent(tn);
                AstTableModel tm = new AstTableModel(Arrays.asList(
                    new AstTableColumn("N", 100, AstTable.Align.LEFT, true, AstTableColumn.Fixed.NONE, null),
                    new AstTableColumn("V", 100)));
                tm.addRow("a", "1");
                tm.addRow("b", "2");
                tm.addRow("c", "3");
                tm.setRowStatus(2, AstTableModel.Status.WARNING);
                AstTableCore tc = new AstTableCore(tm);
                tc.refresh();
                tc.table.setSize(200, 96);
                tc.table.doLayout();
                // 选中行文字 vs 选中底 / 表头文字 vs 表头底（brief 指定两项）
                tc.setSelectedRow(0);
                ElementTheme.assertContrast(tc.rowInk(0), tc.effectiveRowBg(0), tn + " 选中行文字 vs 选中底");
                ElementTheme.assertContrast(tc.headerInk(), tc.headerBg(), tn + " 表头文字 vs 表头底");
                // P1-C③⑤：已筛选漏斗墨 vs 表头底 ≥3:1（非文本，WCAG 1.4.11；漏斗墨为 primary
                // 的 3:1 派生墨，浅色主题加深、暗色原样。placeholder 色 inactive 豁免不作断言，
                // 同中性 chevron 裁定）
                ElementTheme.assertContrast(tc.filterFunnelInk(), tc.headerBg(),
                    tn + " P1-C③⑤ 已筛选漏斗墨 vs 表头底", 3.0f);
                // P3-T2：脏行条墨 vs 素行底/斑马底 ≥3:1（primary 派生墨，双主题）
                ElementTheme.assertContrast(tc.dirtyBarInk(), tc.fillBlank(),
                    tn + " P3-T2 脏行条 vs 素行底", 3.0f);
                ElementTheme.assertContrast(tc.dirtyBarInk(), tc.fillBase(),
                    tn + " P3-T2 脏行条 vs 斑马底", 3.0f);
                // 行拖拽：插入指示线墨（dragInsertInk 内部双底断言）+ 被拖行淡染底上的行墨
                // （veil 20% primary 叠加素底/斑马底/选中底三态——文字对比度统一把关）
                tc.dragInsertInk();
                Color veil = tc.dragRowVeil();
                Color vBlank = ElementTheme.composite(veil, tc.fillBlank());
                ElementTheme.assertContrast(
                    ElementTheme.composite(ThemeManager.getCurrent().getTextPrimary(), vBlank),
                    vBlank, tn + " 拖拽行文字 vs 淡染素底");
                Color vBase = ElementTheme.composite(veil, tc.fillBase());
                ElementTheme.assertContrast(
                    ElementTheme.composite(ThemeManager.getCurrent().getTextPrimary(), vBase),
                    vBase, tn + " 拖拽行文字 vs 淡染斑马底");
                Color vSel = ElementTheme.composite(veil, tc.selectedBg());
                ElementTheme.assertContrast(
                    ElementTheme.composite(ThemeManager.getCurrent().getTextPrimary(), vSel),
                    vSel, tn + " 拖拽行文字 vs 淡染选中底");
                // 斑马/hover/状态行（rowInk 内部亦断言；此处显式留矩阵失败信息）
                ElementTheme.assertContrast(tc.rowInk(1), tc.effectiveRowBg(1), tn + " 斑马行文字");
                tc.hoverRow = 1;
                ElementTheme.assertContrast(tc.rowInk(1), tc.effectiveRowBg(1), tn + " hover 行文字");
                tc.hoverRow = -1;
                // 斑马纹/hover 开关关闭组合（stripe off 素底 / 双关）：行文字 vs 实效底——
                // 关闭态行底均为既有色对（fillBlank），rowInk 内部断言之外显式留矩阵失败信息
                tc.setStripe(false);
                ElementTheme.assertContrast(tc.rowInk(0), tc.effectiveRowBg(0), tn + " 素底行文字（stripe off）");
                tc.setHighlightOnHover(false);
                tc.hoverRow = 1;
                ElementTheme.assertContrast(tc.rowInk(1), tc.effectiveRowBg(1), tn + " stripe+hover 双关行文字");
                tc.setStripe(true);
                tc.setHighlightOnHover(true);
                tc.hoverRow = -1;
                // P1-C② ⑨：合并锚点文字（默认 renderer 同源 rowInk）vs 合并区底色（rowBackground）
                ElementTheme.assertContrast(tc.rowInk(0), tc.rowBackground(0), tn + " 合并锚点文字 vs 合并区底色");
                ElementTheme.assertContrast(tc.rowInk(2), tc.effectiveRowBg(2), tn + " 状态行文字");
                // 深色主题离屏绘制（触发绘制路径内全部断言 + 各状态行底采样）
                if (tn.equals("element-dark")) {
                    tc.setSelectedRow(-1);   // 采样行底前清选中：行0 素底/行1 斑马/行2 状态
                    BufferedImage dimg = new BufferedImage(200, 96, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dg = dimg.createGraphics();
                    tc.table.paint(dg);
                    assert rgbNear(dimg.getRGB(100, 16), tc.fillBlank()) : "dark 素行底 = fillBlank";
                    assert rgbNear(dimg.getRGB(100, 48), tc.fillBase()) : "dark 斑马底 = fillBase";
                    assert rgbNear(dimg.getRGB(100, 80), tc.statusBg(AstTableModel.Status.WARNING))
                        : "dark 状态行底 = 淡染 token";
                    dg.dispose();
                    // P1-C③⑤：dark 主题已筛选漏斗 primary 派生墨（绘制走实时主题 token）
                    tc.setFilter(0, "a");
                    JTableHeader dh = tc.table.getTableHeader();
                    dh.setSize(200, 36);
                    BufferedImage dhimg = new BufferedImage(200, 36, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dhg = dhimg.createGraphics();
                    dh.paint(dhg);
                    dhg.dispose();
                    assert hasColorInk(dhimg, 66, 8, 82, 28, tc.filterFunnelInk())
                        : "dark P1-C③⑤ 已筛选漏斗 primary 派生墨墨迹";
                    tc.clearFilter();
                }
                tc.setSelectedRow(-1);
                // T3：冻结分隔线对比度（vs 素行底/斑马底/选中底）+ 冻结绘制路径离屏触发
                AstTableModel tfm = new AstTableModel(Arrays.asList(
                    new AstTableColumn("FL", 80, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null),
                    new AstTableColumn("V", 100),
                    new AstTableColumn("FR", 80, AstTable.Align.LEFT, false, AstTableColumn.Fixed.RIGHT, null)));
                tfm.addRow("l0", "1", "r0");
                tfm.addRow("l1", "2", "r1");
                tfm.addRow("l2", "3", "r2");
                AstTableCore tfc = new AstTableCore(tfm);
                tfc.refresh();
                ElementTheme.assertContrast(tfc.freezeSeparator(), tfc.fillBlank(),
                    tn + " 冻结分隔线 vs fillBlank", 3.0f);
                ElementTheme.assertContrast(tfc.freezeSeparator(), tfc.fillBase(),
                    tn + " 冻结分隔线 vs fillBase", 3.0f);
                tfc.setSelectedRow(0);
                ElementTheme.assertContrast(tfc.freezeSeparator(), tfc.selectedBg(),
                    tn + " 冻结分隔线 vs 选中底", 3.0f);
                tfc.setSize(180, 190);
                layoutTree(tfc);
                BufferedImage fim = new BufferedImage(180, 190, BufferedImage.TYPE_INT_ARGB);
                Graphics2D fgd = fim.createGraphics();
                tfc.paint(fgd);
                fgd.dispose();
                assert rgbNear(fim.getRGB(tfc.frozenLeftWidth() - 1, 60), tfc.freezeSeparator())
                    : tn + " 左冻结分隔线像素";
                assert rgbNear(fim.getRGB(tfc.table.getVisibleRect().width - tfc.frozenRightWidth(), 60),
                    tfc.freezeSeparator()) : tn + " 右冻结分隔线像素";
                tfc.setSelectedRow(-1);
            }
        } finally {
            ThemeManager.setCurrent(saved);
        }
        assert saved.equals(ThemeManager.getCurrent().getName()) : "对比度矩阵后主题现场应恢复";
    }

    /** 断言：每个展开详情行的前一视图行都是其数据行（raw 一致）。 */
    private static boolean expandAdjacencyHolds(AstTableCore core) {
        CoreTable t = core.table;
        for (int vr = 1; vr < t.getRowCount(); vr++) {
            int mr = t.convertRowIndexToModel(vr);
            if (core.bridge.isExpandedRow(mr)) {
                if (core.bridge.isExpandedRow(mr - 1)) return false;
                if (core.bridge.rawRowOf(mr) != core.bridge.rawRowOf(mr - 1)) return false;
            }
        }
        return true;
    }

    /** 单列小模型（构造守卫用）。 */
    private static AstTableModel m1() {
        return new AstTableModel(Arrays.asList(new AstTableColumn("N", 100)));
    }

    /** 3 行测试模型（姓名/年龄/地址；仅年龄列可排序）。 */
    private static AstTableModel m3() {
        AstTableModel m = new AstTableModel(Arrays.asList(
            new AstTableColumn("姓名", 200),
            new AstTableColumn("年龄", 200, AstTable.Align.CENTER, true, AstTableColumn.Fixed.NONE, null),
            new AstTableColumn("地址", 100)));
        m.addRow("张三", 28, "北京");
        m.addRow("李四", 34, "上海");
        m.addRow("王五", 22, "深圳");
        return m;
    }

    /** 4 行测试模型（H1 键盘导航回归用：展开 raw1 后详情行落在桥行 2，两侧都有数据行）。 */
    private static AstTableModel m4() {
        AstTableModel m = new AstTableModel(Arrays.asList(
            new AstTableColumn("A", 200), new AstTableColumn("B", 200)));
        m.addRow("r0", 10);
        m.addRow("r1", 11);
        m.addRow("r2", 12);
        m.addRow("r3", 13);
        return m;
    }

    /** 供 selfCheck 检查 sorter 列排序开关。 */
    private boolean sorterIsSortable(int col) { return sorter.isSortable(col); }

    /** 合成按键：按 InputMap 解析 stroke 对应 Action 并执行（与真实按键同一路径）。 */
    private static void key(JTable t, String stroke, String fallbackAction) {
        KeyStroke ks = KeyStroke.getKeyStroke(stroke);
        Object k = t.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(ks);
        Action a = k == null ? null : t.getActionMap().get(k);
        if (a == null) a = t.getActionMap().get(fallbackAction);
        assert a != null : "无按键动作: " + stroke;
        int mods = 0;
        if (stroke.contains("ctrl")) mods |= InputEvent.CTRL_DOWN_MASK;
        if (stroke.contains("shift")) mods |= InputEvent.SHIFT_DOWN_MASK;
        a.actionPerformed(new ActionEvent(t, ActionEvent.ACTION_PERFORMED, stroke, mods));
    }

    /** 合成鼠标左键按下/释放/点击（组件局部坐标；并入 BUTTON1 与新旧修饰位 = 真实 AWT 口径）。 */
    private static void press(Component c, int x, int y, int clickCount, int modifiers) {
        int mods = modifiers | InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
        long now = System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, now, mods, x, y, clickCount, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, now + 10, mods, x, y, clickCount, false));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, now + 10, mods, x, y, clickCount, false));
    }

    /** 多选合成修饰键（新旧位并集 = 真实 AWT 口径）：JDK 的 BasicTableUI 按平台菜单快捷键
     *  掩码判定多选 toggle（Windows=Ctrl、macOS=Cmd/META），合成事件必须同口径——
     *  Windows 上恒等旧硬编码 CTRL；macOS 上 Cmd 才触发 toggle（Ctrl+单击是平台右键语义）。 */
    private static int multiSelectMods() {
        int mask = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
        int mods = 0;
        if ((mask & InputEvent.CTRL_MASK) != 0) mods |= InputEvent.CTRL_DOWN_MASK | InputEvent.CTRL_MASK;
        if ((mask & InputEvent.META_MASK) != 0) mods |= InputEvent.META_DOWN_MASK | InputEvent.META_MASK;
        return mods != 0 ? mods : InputEvent.CTRL_DOWN_MASK | InputEvent.CTRL_MASK;
    }

    /** 合成剪贴板文本（P3-T2 粘贴自检用；与 copyTsvToClipboard 同一系统剪贴板通道）。
     *  瞬时锁重试去抖（Windows 剪贴板全系统单例，并发进程持锁时 OpenClipboard 短暂失败；
     *  2026-09-29 门禁两次环境性失败实证后加固，与 AstTable.setClipboardText 同款）。 */
    private static void setClipboardText(String s) {
        java.awt.datatransfer.StringSelection sel = new java.awt.datatransfer.StringSelection(s);
        IllegalStateException last = null;
        for (int i = 0; i < 5; i++) {
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
                return;
            } catch (IllegalStateException e) {
                last = e;
                // 验证式降级（批十九 2026-10-06，与 AstTable.setClipboardText 同款）：读回期望
                // 文本即视为写入成功（悬挂剪贴板锁下 setContentsNative 抛但数据实际生效实证）
                try {
                    Object got = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                            .getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                    if (s.equals(got)) return;
                } catch (Exception ignore) { }
                try { Thread.sleep(250); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw last;
    }

    /**
     * 合成双击进入编辑（P3-T1 自检专用）：直呼 {@code editCellAt(row, col, 双击事件)}——
     * 与 BasicTableUI 同一编辑入口，但不经鼠标重派发（repostEvent 会把按下事件转交编辑
     * 组件：CHECKBOX 直接翻转提交、COMBO 误开下拉——离屏环境后者直接抛
     * IllegalComponentStateException）。
     */
    private static void t1EditStart(JTable t, int row, int col) {
        MouseEvent e = new MouseEvent(t, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
            InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK, 0, 0, 2, false);
        assert t.editCellAt(row, col, e) : "P3-T1 editCellAt(" + row + "," + col + ") 应进入编辑";
    }

    /**
     * 泵一拍事件队列（P3-T1 自检专用）：嵌套 {@code invokeAndWait} 在 JDK 8 的
     * 事件派发线程上直接抛 Error，用 {@link java.awt.SecondaryLoop} 在当前派发中
     * 继续处理已入队事件（DATE 弹层延迟一拍打开的落位等待）。
     */
    private static void t1PumpEvents() {
        final java.awt.SecondaryLoop loop =
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        SwingUtilities.invokeLater(new Runnable() { public void run() { loop.exit(); } });
        assert loop.enter() : "P3-T1 事件泵应正常退出";
    }

    /** 合成右键按下/释放（BUTTON3 + popupTrigger，Windows 真实触发口径：popup 在 release）。 */
    private static void rightPress(Component c, int x, int y) {
        int mods = InputEvent.BUTTON3_DOWN_MASK | InputEvent.BUTTON3_MASK;
        long now = System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, now, mods, x, y, 1, true));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, now + 10, mods, x, y, 1, true));
    }

    /** 采样色与期望色的通道差 ≤ 6 视为一致。 */
    private static boolean rgbNear(int rgb, Color c) {
        return Math.abs(((rgb >> 16) & 0xFF) - c.getRed())
            + Math.abs(((rgb >> 8) & 0xFF) - c.getGreen())
            + Math.abs((rgb & 0xFF) - c.getBlue()) <= 6;
    }

    /** 离屏渲染内核表格（P1-C② span 像素断言用；斑马纹像素断言同式）。 */
    private static BufferedImage shot(CoreTable t, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { t.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 矩形内是否存在异于底色的墨迹像素（文字/线条判定；rgbNear 同容差，抗锯齿边缘即算命中）。 */
    private static boolean hasInk(BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!rgbNear(img.getRGB(x, y), bg)) return true;
        return false;
    }

    /** 区域内是否存在近于给定色的像素（P1-C③ 漏斗双色态判定：图标实心填充色采样）。 */
    private static boolean hasColorInk(BufferedImage img, int x0, int y0, int x1, int y1, Color c) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (rgbNear(img.getRGB(x, y), c)) return true;
        return false;
    }

    /** 区域内最右侧墨迹 x（无墨迹返回 x0-1；①④「墨迹右缘/不出表宽」判据用）。 */
    private static int rightmostInk(BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        for (int x = x1; x >= x0; x--)
            for (int y = y0; y <= y1; y++)
                if (!rgbNear(img.getRGB(x, y), bg)) return x;
        return x0 - 1;
    }

    /** 区域内最左侧墨迹 x（无墨迹返回 x1+1；P1 §1.2 详情起点判据用）。 */
    private static int leftmostInk(BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                if (!rgbNear(img.getRGB(x, y), bg)) return x;
        return x1 + 1;
    }

    /** 区域内给定色墨迹的最左 x（无则返回 x1+1；语义同 {@link #hasColorInk}，P1 §1.2 详情矩形判据用）。 */
    private static int leftmostColorInk(BufferedImage img, int x0, int y0, int x1, int y1, Color c) {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                if (rgbNear(img.getRGB(x, y), c)) return x;
        return x1 + 1;
    }

    /** 区域内给定色墨迹的最右 x（无则返回 x0-1；语义同 {@link #hasColorInk}，P1 §1.2 详情矩形判据用）。 */
    private static int rightmostColorInk(BufferedImage img, int x0, int y0, int x1, int y1, Color c) {
        for (int x = x1; x >= x0; x--)
            for (int y = y0; y <= y1; y++)
                if (rgbNear(img.getRGB(x, y), c)) return x;
        return x0 - 1;
    }

    /** 区域内墨迹的垂直中心（最上/最下墨迹行中点；无墨迹返回 Integer.MIN_VALUE）。 */
    private static int inkCenterY(BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!rgbNear(img.getRGB(x, y), bg)) {
                    if (y < top) top = y;
                    if (y > bottom) bottom = y;
                    break;
                }
        return bottom == Integer.MIN_VALUE ? Integer.MIN_VALUE : (top + bottom) / 2;
    }

    /** 矩形内全部像素近于给定色（⑧ 自定义 renderer 实色保持断言用）。 */
    private static boolean allNear(BufferedImage img, int x0, int y0, int x1, int y1, Color c) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!rgbNear(img.getRGB(x, y), c)) return false;
        return true;
    }

    /** 实色渲染器（⑧ 自定义 renderer 列断言用：整格实色，与主题 token 均不同）。 */
    private static final class SolidColorRenderer extends JComponent
            implements javax.swing.table.TableCellRenderer {
        private final Color c;
        SolidColorRenderer(Color c) { this.c = c; setOpaque(true); }
        @Override public Component getTableCellRendererComponent(JTable t, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) { return this; }
        @Override protected void paintComponent(Graphics g) {
            g.setColor(c);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    /** 两图指定区域（含端点）逐像素一致（T3 冻结带像素稳定断言；门面 selfCheck 复用）。 */
    static boolean regionEquals(BufferedImage a, BufferedImage b, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    /**
     * F08 脏区语义断言辅助：两帧差异是否<b>完全限于</b> [x0..x1]×[y0..y1] 矩形内
     * （矩形外逐位相同）——hover 行带并集 repaint 的像素不变论证（带外无墨迹变化）。
     */
    private static boolean diffConfined(BufferedImage a, BufferedImage b, int x0, int y0, int x1, int y1) {
        int w = Math.min(a.getWidth(), b.getWidth()), h = Math.min(a.getHeight(), b.getHeight());
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((x < x0 || x > x1 || y < y0 || y > y1) && a.getRGB(x, y) != b.getRGB(x, y))
                    return false;
        return true;
    }

    /** F08 脏区语义断言辅助：[x0..x1]×[y0..y1] 矩形内是否存在任一像素差异（防空转断言）。 */
    private static boolean anyDiff(BufferedImage a, BufferedImage b, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return true;
        return false;
    }

    /** 无窗口递归布局（自检离屏绘制用）。 */
    private static void layoutTree(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layoutTree((Container) ch);
    }

    /** 自检合成拖拽手势：按下 (x0,y0) → 拖到 (x1,y1) → 释放 + 点击（与真实 AWT 事件序一致）。 */
    private static void selfCheckDrag(JTable t, int x0, int y0, int x1, int y1) {
        long now = System.currentTimeMillis();
        int mods = InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON1_MASK;
        t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_PRESSED, now, mods, x0, y0, 1, false));
        t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_DRAGGED, now + 10, mods, x1, y1, 1, false));
        t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_RELEASED, now + 20, mods, x1, y1, 1, false));
        t.dispatchEvent(new MouseEvent(t, MouseEvent.MOUSE_CLICKED, now + 20, mods, x1, y1, 1, false));
    }

    /** 自检入口（{@code java -ea -cp out org.swelement.ui.AstTableCore}）。 */
    public static void main(String[] args) {
        selfCheck();
    }
}
