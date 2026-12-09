package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Space;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 描述列表（P2-D，设计文档 2026-09-24-descriptions-design）：批次/工单详情页高频的
 * 高密度键值对展示——N 列等宽网格、条目可跨列（span）、边框/无边框两形态、
 * 标签三档对齐（LEFT/CENTER/RIGHT）、可选标题。Element Descriptions 的 Swing 自绘对应物。
 *
 * <p><b>排布算法（裁定 Ruling-1 简单换行）</b>：条目按加入序消费列槽——span 先钳制为
 * min(span, columns)，当前行剩余槽不足（col+span&gt;columns）即整条换到下一行
 * （不拆分 span，行尾留白允许）。行数由槽位消耗自然得出。
 *
 * <p><b>渲染</b>：边框形态（默认）= 整体外框 borderBase 1px + 单元分隔线
 * （label|value 之间与列间/行间 1px borderBase），label 单元底 fillBase、
 * value 单元底 fillBlank，文本内边距 CELL_PAD_X（对齐 AstTableCore 口径）；
 * 无边框形态 = 无任何线，label textSecondary、value textPrimary，行间距 spaceSm、
 * label 与 value 间距 spaceXs（Space 语义 token，确定性四律）。
 * label 文字色取 textSecondary，浅色主题下对 fillBase/fillBlank 仅约 2.9:1/3.1:1
 * 不达 WCAG AA（≥4.5:1 为最高优先级），回落 textRegular
 * （{@link AstStatistic#labelTextColor} 同一策略）。
 *
 * <p><b>确定性</b>：列宽 = 可用宽/cols 等分（不做内容测量）；行高 = default 档 32
 * （theme().getControlHeight(SizeTier.DEFAULT)，确定性律 2）；
 * 间距全部取 Space 枚举 token（律 1）；标题带 = titleFont 行高 + spaceSm；
 * preferredSize 按内容计算（宽 = 2×内边距 + columns×{@value #PREFERRED_COL_W}）。
 * 超宽文本省略号（AstTable.clipText 同式惯例；退化槽宽连省略号都放不下时返回空串、
 * 不越槽），截断项悬停显示完整内容（内容显示硬规则：省略号截断 + tooltip，文案按
 * 悬停条目动态解析——P2 起经库内 {@link AstTooltip#attachDynamic} 挂载，样式与库内
 * 自绘统一；悬停停驻时按当前宽度解析，条目/尺寸变更天然免失效；弹层锚定<b>悬停
 * 命中的格子</b>——BELOW 出现在该格下方、放不下翻 ABOVE，不随整组件定位）；
 * 无编辑交互（静态展示，spec §3——"无 hover/编辑"指 V1 无交互式编辑，截断项
 * tooltip 按 内容显示硬规则保留，2026-09-24 实施裁定）。
 *
 * <p>V1 范围裁定：静态键值对列表。动态增删条目的局部刷新（数据变更走
 * revalidate+repaint 全量重绘）、value 自定义 renderer、每项独立 loading 均不做。
 */
public class AstDescriptions extends AstDisplayComponent {

    /**
     * 标签对齐档：作用于边框形态的 label 单元（value 恒 LEFT）。
     * 无边框形态 label 内联于槽首，对齐档不适用（javadoc 声明）。
     */
    public enum Align { LEFT, CENTER, RIGHT }

    /**
     * 单元格文本水平内边距（px）：对齐 AstTableCore.CELL_PAD_X（16）口径
     * （裁定 Ruling-2；单元格内边距为组件级常量，语义层无对应用途 token）。
     * 间距 S2：12 系→16（四文件同源联动；边框格渲染/clip/墨迹探针公式自动跟随）。
     */
    static final int CELL_PAD_X = 16;

    /**
     * 首选列宽（px）：preferred 宽 = 2×内边距 + columns × 本值。
     * 确定性口径列宽按可用宽等分、不做内容测量，故 preferred 宽取每列固定基准。
     */
    static final int PREFERRED_COL_W = 160;

    /** 条目（数据内聚）：label 非 null；value 可 null（渲染空串）；span ≥1。
     *  批三：value 放开 final——{@code setValue(String,String)} 单字段热更通道。 */
    private static final class Item {
        final String label;
        String value;
        final int span;

        Item(String label, String value, int span) {
            this.label = label;
            this.value = value;
            this.span = span;
        }
    }

    /** 列数（≥1；构造设定，运行时可经 {@link #setColumns} 变更）。 */
    private int columns;
    /** 可选标题（null = 无标题）。 */
    private String title;
    /** 边框形态开关（默认 true = 边框形态）。 */
    private boolean borderVisible = true;
    /** 标签对齐档（默认 LEFT）。 */
    private Align labelAlign = Align.LEFT;
    /** 条目列表（加入序即排布序；clearItems 后可重填）。 */
    private final List<Item> items = new ArrayList<Item>();

    /**
     * 构造描述列表。
     *
     * @param columns 列数（≥1）
     * @throws IllegalArgumentException columns &lt; 1（消息附值）
     */
    public AstDescriptions(int columns) {
        if (columns < 1) throw failConstruction("columns must be >= 1: " + columns);
        this.columns = columns;
        // 截断项 tooltip（内容显示硬规则）：经库内 AstTooltip.attachDynamic 挂载（P2，
        // 样式与库内自绘统一）。文案按悬停点在停驻到期时动态解析（fullTextAt）——截断与否
        // 依赖当前宽度，只在悬停时计算，条目/尺寸变更天然免失效；未截断/悬停在条目外
        // provider 返回 null → 不弹（语义与原 ToolTipManager 机制等价）。
        // 锚点（用户实测缺陷修复）：弹层以<b>悬停命中的格子</b>为锚（cellRectAt 的槽矩形）
        // ——BELOW 出现在该格下方、放不下翻 ABOVE，不再以整组件 bounds 定位（此前悬停
        // 上排格子时 tooltip 出现在描述列表整体下方，锚点与格子脱钩）。
        AstTooltip.attachDynamic(this,
                new java.util.function.Function<Point, String>() {
                    public String apply(Point p) {
                        return p == null ? null : fullTextAt(p.x, p.y);
                    }
                },
                AnimatedPopup.Direction.BELOW, AstTooltip.Effect.DARK,
                new java.util.function.Function<Point, Rectangle>() {
                    public Rectangle apply(Point p) {
                        return p == null ? null : cellRectAt(p.x, p.y);
                    }
                });
    }

    // ==================== 公开 API ====================

    /** 列数。 */
    public int getColumns() { return columns; }

    /**
     * 运行时改列数（W10-T2）：条目数据不动，排布（简单换行）、列槽等分与首选宽全部
     * 按新列数在下一次布局/绘制时现算——重排复用既有装配路径，无重建。既有条目
     * span &gt; 新列数时按列数钳制（addItem 同口径，渲染占满整行）。变更 → revalidate+repaint。
     *
     * @param columns 新列数（≥1）
     * @throws IllegalArgumentException columns &lt; 1（消息附值，同构造器口径；抛出时列数不变）
     */
    public void setColumns(int columns) {
        if (columns < 1) throw new IllegalArgumentException("columns must be >= 1: " + columns);
        this.columns = columns;
        revalidate();
        repaint();
    }

    /** 设置标题（null = 无标题）。变更 → revalidate+repaint。 */
    public void setTitle(String title) {
        this.title = title;
        revalidate();
        repaint();
    }

    /** 当前标题（未设置为 null）。 */
    public String getTitle() { return title; }

    /** 设置边框/无边框形态（默认边框）。变更 → revalidate+repaint。 */
    public void setBorderVisible(boolean visible) {
        borderVisible = visible;
        revalidate();
        repaint();
    }

    /** 是否边框形态。 */
    public boolean isBorderVisible() { return borderVisible; }

    /**
     * 设置标签对齐档（作用于边框形态 label 单元；value 恒 LEFT）。
     *
     * @throws IllegalArgumentException align 为 null
     */
    public void setLabelAlign(Align align) {
        if (align == null) throw new IllegalArgumentException("align cannot be null");
        labelAlign = align;
        repaint();
    }

    /** 当前标签对齐档。 */
    public Align getLabelAlign() { return labelAlign; }

    /** 追加单列条目（span=1）。 */
    public void addItem(String label, String value) {
        addItem(label, value, 1);
    }

    /**
     * 追加跨列条目：占用 span 个等宽列槽；span &gt; 列数时按列数钳制（渲染占满整行）。
     * 变更 → revalidate+repaint（V1 全量重绘，无局部刷新）。
     *
     * @param label 标签（非 null）
     * @param value 值（可 null，渲染为空串）
     * @param span  跨列数（≥1；&gt; 列数钳制为列数）
     * @throws IllegalArgumentException label 为 null 或 span &lt; 1（消息附值）
     */
    public void addItem(String label, String value, int span) {
        if (label == null) throw new IllegalArgumentException("label cannot be null");
        if (span < 1) throw new IllegalArgumentException("span must be >= 1: " + span);
        items.add(new Item(label, value, span));
        // a11y 最小语义（B4）：条目变化同步 AccessibleName（tooltip 之外补屏幕阅读器语义）
        updateAccessibleName();
        revalidate();
        repaint();
    }

    /**
     * 单字段值热更（2026-11-06 批三）：按 label 首个 equals 匹配更新其值，免整表重建。
     *
     * @param label 条目标签（null / 无匹配抛 IllegalArgumentException）
     * @param value 新值（可 null，渲染空串）
     */
    public void setValue(String label, String value) {
        if (label == null) throw new IllegalArgumentException("label cannot be null");
        for (Item it : items) {
            if (it.label.equals(label)) {
                it.value = value;
                updateAccessibleName();
                revalidate();
                repaint();
                return;
            }
        }
        throw new IllegalArgumentException("no such item: " + label);
    }

    /** 清空全部条目（清空后可重填）。变更 → revalidate+repaint。 */
    public void clearItems() {
        items.clear();
        // a11y 最小语义（B4）：同步 AccessibleName（null 守卫在助手内，同 addItem）
        updateAccessibleName();
        revalidate();
        repaint();
    }

    /**
     * a11y 最小语义（B4）单一来源：AccessibleName = 「{0}：{1} 项」整串
     * （i18n 批 2 key 化：descriptions.accessible.name，全角冒号在包值内；
     * title 未设时 {0} 兜底 descriptions.title.default；条目数按 keymap 契约 1
     * 传字符串，防 MessageFormat 千位分组）。addItem/clearItems 共用。
     */
    private void updateAccessibleName() {
        javax.accessibility.AccessibleContext ac = getAccessibleContext();
        if (ac != null) ac.setAccessibleName(AstMessages.getFmt("descriptions.accessible.name",
                title == null ? AstMessages.get("descriptions.title.default") : title,
                String.valueOf(items.size())));
    }

    /** 当前条目数。 */
    public int getItemCount() { return items.size(); }

    // ==================== 几何（paint 与 selfCheck 单一来源） ====================

    /** 组件内边距：语义 group 档（Space.LG → 24，确定性律 1）。
     * 间距 S2：容器慷慨化 element(16)→group(24)；preferred 宽/高与全部墨迹探针经本方法公式自动跟随。 */
    int pad() { return Space.LG.resolve(theme()); }

    /** 行高：default 档 32（theme().getControlHeight(SizeTier.DEFAULT)，确定性律 2，全主题唯一）。 */
    int rowH() { return theme().getControlHeight(SizeTier.DEFAULT); }

    /** 行间距：无边框形态 spaceSm（spec §3），边框形态无缝。 */
    int rowGap() { return borderVisible ? 0 : Space.SM.resolve(theme()); }

    /** 标题带高：titleFont 行高 + spaceSm（未设标题为 0，spec §2）。 */
    int titleH() {
        if (title == null) return 0;
        return getFontMetrics(theme().getFontTitle()).getHeight() + Space.SM.resolve(theme());
    }

    /** 行数（排布后；空条目为 0）。 */
    int rowCount() {
        int[][] pos = layoutRows();
        return pos.length == 0 ? 0 : pos[pos.length - 1][0] + 1;
    }

    /** 网格区（边框形态 = 外框矩形；无边框形态 = 条目排布外接区）。 */
    Rectangle gridRect() {
        int rows = rowCount();
        int gh = rows == 0 ? 0 : rows * rowH() + (rows - 1) * rowGap();
        return new Rectangle(pad(), pad() + titleH(), Math.max(0, getWidth() - 2 * pad()), gh);
    }

    /** 第 slot 条列槽边界 x：gridW×slot/cols 等分整数取整（末槽吃满余数，确定性等分）。 */
    int colX(Rectangle grid, int slot) {
        return grid.x + (int) ((long) grid.width * slot / columns);
    }

    /**
     * 排布（裁定 Ruling-1 简单换行）：按加入序消费槽位——span 先钳制为
     * min(span, columns)；当前行剩余槽不足即整条换行（不拆分、行尾留白允许）。
     *
     * @return 每条 {row, col, span}
     */
    private int[][] layoutRows() {
        int[][] pos = new int[items.size()][3];
        int row = 0, col = 0;
        for (int i = 0; i < items.size(); i++) {
            int span = Math.min(items.get(i).span, columns); // 钳制（javadoc 声明）
            if (col + span > columns) {                      // 剩余槽不足 → 简单换行
                row++;
                col = 0;
            }
            pos[i][0] = row;
            pos[i][1] = col;
            pos[i][2] = span;
            col += span;
        }
        return pos;
    }

    /** 条目 i 所在行顶 y（grid 相对）。 */
    private int rowY(Rectangle grid, int row) {
        return grid.y + row * (rowH() + rowGap());
    }

    /**
     * 条目 i 的 label 矩形：边框形态 = label 子格（单元格宽半分，确定性：不做内容测量）；
     * 无边框形态 = 槽首起的内联文本矩形（自然宽，钳制在条目槽宽内）。
     */
    Rectangle labelRect(int i) {
        return labelRect(i, layoutRows(), gridRect());
    }

    private Rectangle labelRect(int i, int[][] pos, Rectangle grid) {
        int x0 = colX(grid, pos[i][1]);
        int x1 = colX(grid, pos[i][1] + pos[i][2]);
        int y = rowY(grid, pos[i][0]);
        if (borderVisible) {
            return new Rectangle(x0, y, (x1 - x0) / 2, rowH());
        }
        FontMetrics fm = getFontMetrics(theme().getFontCaption());
        int w = Math.min(fm.stringWidth(items.get(i).label), Math.max(0, x1 - x0));
        return new Rectangle(x0, y, w, rowH());
    }

    /**
     * 条目 i 的 value 矩形：边框形态 = label 子格右侧余量（span=2 时 value 起点
     * 恰在第二列槽左缘、宽度为一整槽——span 跨两列的确定性口径）；
     * 无边框形态 = label 右 spaceXs 起、至条目槽尾。
     */
    Rectangle valueRect(int i) {
        return valueRect(i, layoutRows(), gridRect());
    }

    private Rectangle valueRect(int i, int[][] pos, Rectangle grid) {
        Rectangle lr = labelRect(i, pos, grid);
        int x1 = colX(grid, pos[i][1] + pos[i][2]);
        if (borderVisible) {
            return new Rectangle(lr.x + lr.width, lr.y, Math.max(0, x1 - lr.x - lr.width), lr.height);
        }
        int vx = lr.x + lr.width + Space.XS.resolve(theme());
        return new Rectangle(vx, lr.y, Math.max(0, x1 - vx), lr.height);
    }

    /** 条目 i 的 label 文本基线 y（行内垂直居中）。 */
    int labelBaseline(int i) {
        Rectangle lr = labelRect(i);
        FontMetrics fm = getFontMetrics(theme().getFontCaption());
        return lr.y + (lr.height - fm.getHeight()) / 2 + fm.getAscent();
    }

    /** 条目 i 的 value 文本基线 y（行内垂直居中）。 */
    int valueBaseline(int i) {
        Rectangle vr = valueRect(i);
        FontMetrics fm = getFontMetrics(theme().getFontBody());
        return vr.y + (vr.height - fm.getHeight()) / 2 + fm.getAscent();
    }

    /**
     * label 文字色：textSecondary 对指定底达 AA（≥4.5:1）用之，否则回落 textRegular
     * （AstStatistic.labelTextColor 同一策略；spec §3 的 textSecondary 语义在浅色主题
     * 下不达 AA，可访问性为最高优先级）。
     */
    Color labelColorFor(Color bg) {
        Color secondary = theme().getTextSecondary();
        return contrastRatio(secondary, bg) >= 4.5f ? secondary : theme().getTextRegular();
    }

    // ==================== tooltip（内容显示硬规则；P2 迁移 AstTooltip） ====================

    /**
     * 悬停点所在条目的完整内容：label 或 value 被省略号截断时返回其完整文本
     * （两者均截断时拼接 "label：value"）；均未截断或悬停点不在条目行带上
     * 返回 null（不弹提示）。截断判据与 paint 的 clipText 入参同口径（isLabelClipped/
     * isValueClipped，单一来源）。
     *
     * <p>经构造器挂载的 {@link AstTooltip#attachDynamic} Provider 在悬停停驻到期时
     * 以当前悬停点调用本方法（按当下宽度解析——条目/尺寸变更天然免失效）；
     * 原 {@code getToolTipText(MouseEvent)} 原生机制已移除（P2 迁移）。
     */
    private String fullTextAt(int px, int py) {
        if (items.isEmpty()) return null;
        int[][] pos = layoutRows();
        Rectangle grid = gridRect();
        for (int i = 0; i < items.size(); i++) {
            int x0 = colX(grid, pos[i][1]);
            int x1 = colX(grid, pos[i][1] + pos[i][2]);
            int y = rowY(grid, pos[i][0]);
            if (px < x0 || px >= x1 || py < y || py >= y + rowH()) continue;
            Item it = items.get(i);
            boolean lt = isLabelClipped(i, pos, grid);
            boolean vt = isValueClipped(i, pos, grid);
            String value = it.value == null ? "" : it.value;
            if (lt && vt) return it.label + "：" + value;
            if (lt) return it.label;
            if (vt) return value;
            return null;
        }
        return null;
    }

    /**
     * 悬停点命中条目的<b>格子矩形</b>（该条目占用的整条槽：label 子格 ∪ value 子格，
     * 组件坐标；未命中返回 null）。省略 tooltip 的锚定格（用户实测缺陷修复）：弹层
     * 相对本矩形定向弹出（BELOW 在格下方、放不下翻 ABOVE），命中判定与
     * {@link #fullTextAt} 同一槽位口径（单一来源）。
     */
    Rectangle cellRectAt(int px, int py) {
        if (items.isEmpty()) return null;
        int[][] pos = layoutRows();
        Rectangle grid = gridRect();
        for (int i = 0; i < items.size(); i++) {
            int x0 = colX(grid, pos[i][1]);
            int x1 = colX(grid, pos[i][1] + pos[i][2]);
            int y = rowY(grid, pos[i][0]);
            if (px < x0 || px >= x1 || py < y || py >= y + rowH()) continue;
            return new Rectangle(x0, y, x1 - x0, rowH());
        }
        return null;
    }

    /** label 是否被省略号截断（与 paint 的 clipText maxW 同口径）。 */
    private boolean isLabelClipped(int i, int[][] pos, Rectangle grid) {
        FontMetrics fm = getFontMetrics(theme().getFontCaption());
        Rectangle lr = labelRect(i, pos, grid);
        int maxW = borderVisible ? lr.width - 2 * CELL_PAD_X : lr.width;
        return fm.stringWidth(items.get(i).label) > Math.max(0, maxW);
    }

    /** value 是否被省略号截断（与 paint 的 clipText maxW 同口径）。 */
    private boolean isValueClipped(int i, int[][] pos, Rectangle grid) {
        FontMetrics fm = getFontMetrics(theme().getFontBody());
        Rectangle vr = valueRect(i, pos, grid);
        int maxW = borderVisible ? vr.width - 2 * CELL_PAD_X : vr.width;
        String value = items.get(i).value == null ? "" : items.get(i).value;
        return fm.stringWidth(value) > Math.max(0, maxW);
    }

    // ==================== 绘制 ====================

    /**
     * 首选尺寸：宽 = columns × 列基准宽 + 内距、高 = 标题行 + 行数 × 行高 + 行距 +
     * 内距（无条目时高仅内距与标题）。
     */
    @Override
    public Dimension getPreferredSize() {
        int rows = rowCount();
        int gridH = rows == 0 ? 0 : rows * rowH() + (rows - 1) * rowGap();
        return new Dimension(2 * pad() + columns * PREFERRED_COL_W,
                2 * pad() + titleH() + gridH);
    }

    /**
     * 自绘描述列表：可选标题（fontTitle）+ 按边框模式（带分隔线网格/无边框留白）
     * 渲染 label-内容栅格。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            Rectangle grid = gridRect();
            if (title != null) {
                FontMetrics fmT = g2.getFontMetrics(theme().getFontTitle());
                g2.setFont(theme().getFontTitle());
                g2.setColor(theme().getTextPrimary());
                g2.drawString(title, grid.x, pad() + fmT.getAscent());
            }
            if (items.isEmpty()) return;
            if (borderVisible) paintBordered(g2, grid);
            else paintBorderless(g2, grid);
        } finally {
            g2.dispose();
        }
    }

    /**
     * 边框形态。绘制序（brief T1-2）：单元底（label fillBase / value fillBlank）→
     * 外框 + 分隔线（label|value、列间、行间 borderBase 1px；线压在底色之上保持 1px 纯色）→
     * label（对齐档）→ value（LEFT，省略号）。
     */
    private void paintBordered(Graphics2D g2, Rectangle grid) {
        int[][] pos = layoutRows();
        // 1) 单元底（先底后线：外框/分隔线画在底色之上，避免被贴边的单元格填充覆盖）
        for (int i = 0; i < items.size(); i++) {
            Rectangle lr = labelRect(i, pos, grid);
            Rectangle vr = valueRect(i, pos, grid);
            g2.setColor(theme().getFillBase());
            g2.fillRect(lr.x, lr.y, lr.width, lr.height);
            g2.setColor(theme().getFillBlank());
            g2.fillRect(vr.x, vr.y, vr.width, vr.height);
        }
        // 2) 外框 + 分隔线：label|value + 列间（非行末槽）1px；行间（非末行）1px。
        //    全部用 fillRect（像素精确 1px 纯色）——drawLine/drawRect 的 1px 描边在
        //    AA 下跨两像素各半覆盖（AstControlChart 自检同款教训），像素断言取不到纯色
        g2.setColor(theme().getBorderBase());
        g2.fillRect(grid.x, grid.y, grid.width, 1);                        // 外框上缘
        g2.fillRect(grid.x, grid.y + grid.height - 1, grid.width, 1);      // 外框下缘
        g2.fillRect(grid.x, grid.y, 1, grid.height);                       // 外框左缘
        g2.fillRect(grid.x + grid.width - 1, grid.y, 1, grid.height);      // 外框右缘
        for (int i = 0; i < items.size(); i++) {
            Rectangle lr = labelRect(i, pos, grid);
            g2.fillRect(lr.x + lr.width, lr.y, 1, lr.height);              // label|value
            int slotEnd = pos[i][1] + pos[i][2];
            if (slotEnd < columns) {
                int xEnd = colX(grid, slotEnd);
                g2.fillRect(xEnd, lr.y, 1, lr.height);                     // 列间
            }
        }
        for (int r = 0; r < rowCount() - 1; r++) {
            g2.fillRect(grid.x, rowY(grid, r) + rowH() - 1, grid.width, 1); // 行间
        }
        // 3) label（对齐档）+ value（恒 LEFT，超宽省略号）
        FontMetrics fmL = g2.getFontMetrics(theme().getFontCaption());
        FontMetrics fmV = g2.getFontMetrics(theme().getFontBody());
        Color labelInk = labelColorFor(theme().getFillBase());
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            Rectangle lr = labelRect(i, pos, grid);
            String label = clipText(fmL, it.label, Math.max(0, lr.width - 2 * CELL_PAD_X));
            g2.setFont(theme().getFontCaption());
            g2.setColor(labelInk);
            int lw = fmL.stringWidth(label);
            int lx;
            if (labelAlign == Align.CENTER) lx = lr.x + (lr.width - lw) / 2;
            else if (labelAlign == Align.RIGHT) lx = lr.x + lr.width - lw - CELL_PAD_X;
            else lx = lr.x + CELL_PAD_X;
            g2.drawString(label, lx, labelBaseline(i));

            Rectangle vr = valueRect(i, pos, grid);
            String value = clipText(fmV, it.value == null ? "" : it.value,
                    Math.max(0, vr.width - 2 * CELL_PAD_X));
            g2.setFont(theme().getFontBody());
            g2.setColor(theme().getTextPrimary());
            g2.drawString(value, vr.x + CELL_PAD_X, valueBaseline(i));
        }
    }

    /**
     * 无边框形态：无任何线；label textSecondary（AA 不达标主题回落 textRegular）、
     * value textPrimary；label 与 value 间距 spaceXs（spec §3）；
     * labelAlign 不适用（label 内联于槽首）。
     */
    private void paintBorderless(Graphics2D g2, Rectangle grid) {
        int[][] pos = layoutRows();
        FontMetrics fmL = g2.getFontMetrics(theme().getFontCaption());
        FontMetrics fmV = g2.getFontMetrics(theme().getFontBody());
        Color labelInk = labelColorFor(theme().getFillBlank());
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            Rectangle lr = labelRect(i, pos, grid);
            g2.setFont(theme().getFontCaption());
            g2.setColor(labelInk);
            g2.drawString(clipText(fmL, it.label, lr.width), lr.x, labelBaseline(i));
            Rectangle vr = valueRect(i, pos, grid);
            g2.setFont(theme().getFontBody());
            g2.setColor(theme().getTextPrimary());
            g2.drawString(clipText(fmV, it.value == null ? "" : it.value, vr.width),
                    vr.x, valueBaseline(i));
        }
    }

    /**
     * 超宽省略号（AstTable.clipText 同式惯例）。与 AstTable 的一处口径差异：
     * maxW 连一个省略号都放不下（退化槽宽）时返回空串而非"…"——无边框形态
     * value 起点可能已在本槽尾，画"…"会越过本格/本槽（内容显示硬规则：
     * 不截半字也不越界，无余地即不画）。
     */
    private static String clipText(FontMetrics fm, String text, int maxW) {
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "…";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return "";
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：构造/addItem/setLabelAlign 的 IAE 契约（消息附违规值）、空条目安全
     * 渲染与首选高、带边框/无边框像素与文字对比度（锚定浅色主题断言）。
     */
    @Override
    protected void selfCheck() {
        // ⓪ 构造/校验 IAE 全套（消息附 offending 值）
        expectIae(new Runnable() { public void run() { new AstDescriptions(0); } },
                "columns must be >= 1: 0");
        expectIae(new Runnable() { public void run() { new AstDescriptions(-1); } },
                "columns must be >= 1: -1");
        AstDescriptions probe = new AstDescriptions(2);
        expectIae(new Runnable() { public void run() { probe.addItem(null, "x"); } },
                "label cannot be null");
        expectIae(new Runnable() { public void run() { probe.addItem("a", "b", 0); } },
                "span must be >= 1: 0");
        expectIae(new Runnable() { public void run() { probe.setLabelAlign(null); } },
                "align cannot be null");
        // 空/边界渲染不抛
        AstDescriptions empty = new AstDescriptions(1);
        empty.setSize(200, 100);
        render(empty);
        assert empty.rowCount() == 0 && empty.getPreferredSize().height == 2 * empty.pad()
                : "空条目行数 0、preferred 高仅内边距";
        assert probe.getItemCount() == 0 : "IAE 探针不应已加入条目";
        assert new AstDescriptions(1).getColumns() == 1 : "getColumns";

        // 审查 M3：像素/墨迹探针统一定锚浅色主题——暗色主题墨色反转会令 maxRGB<150
        // 深墨探针落空；⑶ 边框线探针同块处理（borderBase 取实测主题色、位置与主题
        // 无关，统一定锚浅色最简确定）；⑹ 对比度块自带双主题保存/恢复，嵌套安全
        String savedInk = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            selfCheckProbes();
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedInk);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(savedInk)
                : "恢复探针主题现场";
        // ⑻ P2 tooltip 迁移：挂载后 hover 端到端语义探针（AstTooltip 既有测试范式）
        selfCheckTooltipProbe();
        // ⑼ 省略 tooltip 锚点（用户实测缺陷回归）：弹层须锚定悬停命中的格子（BELOW 带内、
        //     水平对中本格；下方放不下翻 ABOVE），而非整组件 bounds
        selfCheckTooltipAnchorProbe();
                // 批三：setValue 单字段热更（Item.value 包内可见）
        {
            AstDescriptions ds = new AstDescriptions(2);
            ds.addItem("k1", "v1");
            ds.addItem("k2", "v2");
            ds.setValue("k1", "hot");
            assert "hot".equals(ds.items.get(0).value) : "setValue 生效";
            boolean svT = false;
            try { ds.setValue("nope", "x"); } catch (IllegalArgumentException e) { svT = true; }
            assert svT : "未知 label IAE";
        }

        // W10-T2：setColumns 运行时重排——条目数据不动，排布/槽位/首选宽按新列数现算
        {
            final AstDescriptions dc = new AstDescriptions(3);
            dc.addItem("a", "1");
            dc.addItem("b", "2");
            dc.addItem("c", "3");
            dc.addItem("d", "4", 2);
            dc.addItem("e", "5");
            dc.setSize(496, 240);
            int[][] p3 = dc.layoutRows();
            assert p3[2][0] == 0 && p3[2][1] == 2 && p3[3][0] == 1 && dc.rowCount() == 2
                    : "前置：3 列排布（前三项同行、span=2 换行）";
            dc.setColumns(2);
            assert dc.getColumns() == 2 : "setColumns 读回, got " + dc.getColumns();
            int[][] p2 = dc.layoutRows();
            // 2 列：a(r0c0) b(r0c1) c(r1c0) d span=2 剩余槽不足整条换行(r2c0) e(r3c0)
            assert p2[0][0] == 0 && p2[0][1] == 0 : "item0 应在 r0c0";
            assert p2[1][0] == 0 && p2[1][1] == 1 : "item1 应在 r0c1";
            assert p2[2][0] == 1 && p2[2][1] == 0 : "item2 应换行至 r1c0, got r" + p2[2][0] + "c" + p2[2][1];
            assert p2[3][0] == 2 && p2[3][1] == 0 && p2[3][2] == 2
                    : "span=2 项应独占 r2, got r" + p2[3][0] + "c" + p2[3][1];
            assert p2[4][0] == 3 && p2[4][1] == 0 : "item4 应在 r3c0, got r" + p2[4][0] + "c" + p2[4][1];
            assert dc.rowCount() == 4 : "2 列重排后应 4 行, got " + dc.rowCount();
            Rectangle g2c = dc.gridRect();
            assert dc.colX(g2c, 1) - g2c.x == g2c.width / 2 : "2 列槽位应二等分";
            assert dc.valueRect(1).x + dc.valueRect(1).width == g2c.x + g2c.width
                    : "末列条目应抵内容区右缘（子项位置随列数重排）";
            assert dc.getPreferredSize().width == 2 * dc.pad() + 2 * PREFERRED_COL_W
                    : "首选宽应随新列数重算, got " + dc.getPreferredSize().width;
            assert dc.getItemCount() == 5 : "重排不动条目数据";
            // 收窄到 1 列：span 钳制为列数，逐项独占一行
            dc.setColumns(1);
            assert dc.rowCount() == 5 && dc.layoutRows()[3][2] == 1 : "1 列下 span 应钳制为 1、每项一行";
            render(dc); // 重排渲染不抛
            expectIae(new Runnable() { public void run() { dc.setColumns(0); } },
                    "columns must be >= 1: 0");
            expectIae(new Runnable() { public void run() { dc.setColumns(-3); } },
                    "columns must be >= 1: -3");
            assert dc.getColumns() == 1 : "被拒 setColumns 不得改动列数";
        }

System.out.println("AstDescriptions self-check OK");
    }

    /** ⑴-⑺ 像素/墨迹断言与补充排布用例（须在浅色主题下定锚执行；⑹ 自带双主题循环）。 */
    private void selfCheckProbes() {
        // 固定样例（brief）：3 列、5 项含一个 span=2 项、特征文本
        AstDescriptions d = new AstDescriptions(3);
        d.setTitle("批次信息");
        d.addItem("批次号", "L2024-001");           // 0 单列
        d.addItem("产品码", "P-77");                 // 1 单列
        d.addItem("工序", "切片");                    // 2 单列
        d.addItem("工艺路线", "切片→倒角→研磨", 2);   // 3 span=2
        d.addItem("状态", "OK");                     // 4 单列
        d.setSize(496, 240);
        assert d.getItemCount() == 5 : "getItemCount";
        assert d.getTitle().equals("批次信息") && d.isBorderVisible()
                && d.getLabelAlign() == Align.LEFT : "getter 自证";
        int[][] pos = d.layoutRows();
        // 排布口径（裁定 Ruling-1）：0-2 项占满第 0 行；span=2 项在 col=3 槽不足 → 整条换行
        // 至第 1 行 col0-1；第 5 项紧随 col2（行尾无留白）
        assert pos[3][0] == 1 && pos[3][1] == 0 && pos[3][2] == 2 : "span=2 项应换行至第 1 行 col0-1";
        assert pos[4][0] == 1 && pos[4][1] == 2 : "第 5 项应在第 1 行 col2";
        Rectangle grid = d.gridRect();
        int rh = d.rowH();
        assert d.rowCount() == 2 && grid.height == 2 * rh : "两行排布";
        assert grid.y == d.pad() + d.titleH() : "内容区随标题带下移";

        // ⑴ 3 列 5 项两行排布：label/value 墨迹起点与列槽一致（±2px，左对齐默认档）
        BufferedImage bordered = render(d);
        for (int i = 0; i < 5; i++) {
            Rectangle lr = d.labelRect(i);
            Rectangle vr = d.valueRect(i);
            int bandTop = lr.y + 2, bandBottom = lr.y + lr.height - 2;
            assert inkNearX(bordered, lr.x + CELL_PAD_X, bandTop, bandBottom) : "⑴ item" + i + " label 墨迹 ±2px";
            assert inkNearX(bordered, vr.x + CELL_PAD_X, bandTop, bandBottom) : "⑴ item" + i + " value 墨迹 ±2px";
        }
        // 行归属复核（span=2 项与第 5 项同在第 1 行）
        assert d.labelRect(3).y == grid.y + rh && d.labelRect(4).y == grid.y + rh : "⑴ 第 1 行行顶";

        // ⑵ span=2 项：value 墨迹起点在第二列槽左缘；value 子格宽 ≥ 1.5× 单列项（跨两列口径）
        Rectangle vr3 = d.valueRect(3);
        assert Math.abs(vr3.x - d.colX(grid, 1)) <= 0 : "⑵ span=2 value 起点应在第二列槽左缘";
        assert inkNearX(bordered, vr3.x + CELL_PAD_X, vr3.y + 2, vr3.y + vr3.height - 2)
                : "⑵ span=2 value 墨迹起点";
        Rectangle vr0 = d.valueRect(0);
        assert vr3.width * 2 > 3 * vr0.width : "⑵ span=2 value 子格应 ≥1.5× 单列项, "
                + vr3.width + " vs " + vr0.width;

        // ⑶ 边框形态：外框/分隔线墨迹在位（fillRect 像素精确 1px borderBase 纯色）
        Color bb = d.theme().getBorderBase();
        int cx = grid.x + grid.width / 2, cy0 = grid.y + rh / 2;
        assert hasNear(bordered, cx, grid.y, bb, 10) : "⑶ 外框上缘";
        assert hasNear(bordered, cx, grid.y + grid.height - 1, bb, 10) : "⑶ 外框下缘";
        assert hasNear(bordered, grid.x, cy0, bb, 10) : "⑶ 外框左缘";
        assert hasNear(bordered, grid.x + grid.width - 1, cy0, bb, 10) : "⑶ 外框右缘";
        assert hasNear(bordered, d.labelRect(0).x + d.labelRect(0).width, cy0, bb, 10) : "⑶ label|value 分隔线";
        assert hasNear(bordered, d.colX(grid, 1), cy0, bb, 10) : "⑶ 列间分隔线";
        assert hasNear(bordered, cx, grid.y + rh - 1, bb, 10) : "⑶ 行间分隔线";
        // 无边框形态：无任何 borderBase 墨迹；label 墨迹色 = 解析后 label 色（AA 回落策略）
        d.setBorderVisible(false);
        BufferedImage plain = render(d);
        assert countNear(plain, bb, 10) == 0 : "⑶ 无边框形态不应有任何边框墨迹";
        Color resolved = d.labelColorFor(d.theme().getFillBlank());
        assert inkNearRegion(plain, d.labelRect(0), resolved, 40) : "⑶ 无边框 label 墨迹色";
        d.setBorderVisible(true);

        // ⑷ 标题两态：有标题 → 标题墨迹 + 网格外框顶在 pad+titleH；null 标题 → 无标题带、外框顶回 pad
        assert anyInk(bordered, grid.x, d.pad() + 2, grid.x + 150, d.pad() + d.titleH() - 4)
                : "⑷ 标题墨迹";
        int gridYWithTitle = d.gridRect().y;
        d.setTitle(null);
        assert d.titleH() == 0 : "⑷ null 标题无标题带";
        BufferedImage noTitle = render(d);
        assert d.gridRect().y == d.pad() : "⑷ null 标题外框顶回 pad";
        assert gridYWithTitle > d.gridRect().y : "⑷ 有标题时内容区下移";
        assert !anyInk(noTitle, 0, 0, noTitle.getWidth(), d.pad() - 1) : "⑷ null 标题无标题墨迹";
        d.setTitle("批次信息");

        // ⑸ 对齐三档：RIGHT 时 label 墨迹靠右（±2px）；CENTER 居中（±2px）；LEFT 已由 ⑴ 覆盖
        Rectangle lr0 = d.labelRect(0);
        int bandTop = lr0.y + 2, bandBottom = lr0.y + lr0.height - 2;
        d.setLabelAlign(Align.RIGHT);
        BufferedImage rightImg = render(d);
        int rightEdge = lr0.x + lr0.width - CELL_PAD_X;
        int rm = rightmostInkX(rightImg, lr0.x + 1, lr0.x + lr0.width - 1, bandTop, bandBottom);
        assert rm >= 0 && Math.abs(rm - rightEdge) <= 2 : "⑸ RIGHT label 墨迹靠右 ±2px, got " + rm
                + " expect≈" + rightEdge;
        d.setLabelAlign(Align.CENTER);
        BufferedImage centerImg = render(d);
        int lm = leftmostInkX(centerImg, lr0.x + 1, lr0.x + lr0.width - 1, bandTop, bandBottom);
        rm = rightmostInkX(centerImg, lr0.x + 1, lr0.x + lr0.width - 1, bandTop, bandBottom);
        assert lm >= 0 && rm >= 0 && Math.abs((lm + rm) / 2 - (lr0.x + lr0.width / 2)) <= 2
                : "⑸ CENTER label 墨迹居中 ±2px";
        d.setLabelAlign(Align.LEFT);

        // ⑹ 对比度：label（fillBase 底 / 无边框 fillBlank 底两形态）与 value ≥4.5 双主题；
        //    无边框 label 解析色：暗色 = textSecondary（spec §3 字面色）、浅色 = textRegular（AA 回落）
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                AstDescriptions dd = new AstDescriptions(2);
                dd.addItem("标签", "值");
                dd.setSize(320, 140);
                assertContrast(dd.labelColorFor(t.getFillBase()), t.getFillBase(),
                        tn + " 边框 label", 4.5f);
                assertContrast(t.getTextPrimary(), t.getFillBlank(), tn + " value", 4.5f);
                dd.setBorderVisible(false);
                Color lbl = dd.labelColorFor(t.getFillBlank());
                assertContrast(lbl, t.getFillBlank(), tn + " 无边框 label", 4.5f);
                boolean dark = tn.equals("element-dark");
                assert lbl.equals(dark ? t.getTextSecondary() : t.getTextRegular())
                        : "⑹ 无边框 label 解析色 " + tn;
                render(dd);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

        // ⑺ 超长值省略号：墨迹不出本格（对照短值全量墨迹）
        AstDescriptions d3 = new AstDescriptions(1);
        d3.addItem("备注", "这是一条非常长的备注内容用于验证省略号裁剪不超过本格边界ABCDEFG");
        d3.setSize(240, 100);
        BufferedImage longImg = render(d3);
        Rectangle lvr = d3.valueRect(0);
        FontMetrics fmV = d3.getFontMetrics(d3.theme().getFontBody());
        String longText = "这是一条非常长的备注内容用于验证省略号裁剪不超过本格边界ABCDEFG";
        assert fmV.stringWidth(longText) > lvr.width - 2 * CELL_PAD_X : "⑺ 样例长值应确超宽";
        int maxInk = lvr.x + lvr.width - CELL_PAD_X + 2;
        int longRm = rightmostInkX(longImg, lvr.x + 1, lvr.x + lvr.width - 1,
                lvr.y + 2, lvr.y + lvr.height - 2);
        assert longRm >= 0 && longRm <= maxInk : "⑺ 省略号墨迹不出本格, got " + longRm + " max " + maxInk;
        assert longRm < lvr.x + CELL_PAD_X + fmV.stringWidth(longText) : "⑺ 长值应被裁剪（非全量渲染）";
        AstDescriptions d4 = new AstDescriptions(1);
        d4.addItem("备注", "OK");
        d4.setSize(240, 100);
        BufferedImage shortImg = render(d4);
        Rectangle svr = d4.valueRect(0);
        int shortRm = rightmostInkX(shortImg, svr.x + 1, svr.x + svr.width - 1,
                svr.y + 2, svr.y + svr.height - 2);
        int shortExpect = svr.x + CELL_PAD_X + fmV.stringWidth("OK") - 1;
        assert shortRm >= 0 && Math.abs(shortRm - shortExpect) <= 2
                : "⑺ 短值全量墨迹 ±2px, got " + shortRm + " expect≈" + shortExpect;

        // ⑺ 扩展（审查）：截断项 tooltip 提供完整内容——超长 value → 完整文本；
        // 短值未截断 → null（不提示）。P2 迁移后由构造器挂载的 AstTooltip.attachDynamic
        // provider 承接：按悬停点解析（provider 语义探针），端到端 hover 见 ⑻
        assert d3.fullTextAt(lvr.x + 4, lvr.y + rh / 2).equals(longText)
                : "截断 value 应有完整文本 tooltip";
        assert longText.equals(AstTooltip.resolveDynamicForTest(d3, new Point(lvr.x + 4, lvr.y + rh / 2)))
                : "挂载后 provider 应按悬停点返回截断条目完整文本";
        assert d4.fullTextAt(svr.x + 4, svr.y + rh / 2) == null : "未截断不应有 tooltip";
        assert AstTooltip.resolveDynamicForTest(d4, new Point(svr.x + 4, svr.y + rh / 2)) == null
                : "挂载后 provider 对未截断条目应返回 null（不弹 tooltip）";

        // 审查 M2：无边框 + 超长 label（自然宽 ≥ 槽宽）——label 省略号收于本槽内，
        // 退化 value 槽（宽 0）不画"…"，整行无任何墨迹越过本槽；tooltip = 完整 label
        AstDescriptions d8 = new AstDescriptions(2);
        String longLabel = "超长标签用于验证无边框形态退化槽宽下墨迹不越槽LongLabelForM2Probe";
        d8.addItem(longLabel, "x");
        d8.setBorderVisible(false);
        d8.setSize(360, 120);
        BufferedImage m2Img = render(d8);
        Rectangle m2grid = d8.gridRect();
        int m2rh = d8.rowH();
        int slot1 = d8.colX(m2grid, 1);
        assert rightmostInkX(m2Img, slot1, m2grid.x + m2grid.width,
                m2grid.y + 2, m2grid.y + m2rh - 2) == -1 : "M2 退化槽宽下无墨迹越过本槽";
        // value "x" 在退化槽（宽 0）同样计为截断 → 两字段均截断走拼接分支（设计行为）
        assert d8.fullTextAt(slot1 - 2, m2grid.y + m2rh / 2)
                .equals(longLabel + "：x") : "截断 label/value tooltip 应为完整内容拼接, got "
                + d8.fullTextAt(slot1 - 2, m2grid.y + m2rh / 2);
        d8.setBorderVisible(true);

        // 简单换行裁定补充：第 4 个单列项在槽满后整条换行至第 1 行 col0（行尾留白允许）
        AstDescriptions d5 = new AstDescriptions(3);
        d5.addItem("A", "1");
        d5.addItem("B", "2");
        d5.addItem("C", "3");
        d5.addItem("D", "4");
        d5.setSize(496, 200);
        int[][] pos5 = d5.layoutRows();
        assert pos5[3][0] == 1 && pos5[3][1] == 0 : "裁定 Ruling-1：槽满即换行、行尾留白允许";

        // span > columns 钳制为 columns（javadoc 口径）
        AstDescriptions d6 = new AstDescriptions(3);
        d6.addItem("全行", "x", 99);
        d6.setSize(496, 120);
        int[][] pos6 = d6.layoutRows();
        assert pos6[0][2] == 3 : "span 应钳制为 columns";
        assert d6.valueRect(0).width + d6.labelRect(0).width == d6.gridRect().width
                : "钳制后条目应占满整行宽";
        render(d6);

        // value=null → 空串渲染（value 单元无墨迹）；clearItems 后可重填
        AstDescriptions d7 = new AstDescriptions(2);
        d7.addItem("空值", null);
        d7.setSize(360, 120);
        BufferedImage nullImg = render(d7);
        Rectangle nvr = d7.valueRect(0);
        assert !anyInk(nullImg, nvr.x + 1, nvr.y + 1, nvr.x + nvr.width - 1, nvr.y + nvr.height - 1)
                : "null value 应渲染为空串（无墨迹）";
        assert d7.getItemCount() == 1;
        d7.clearItems();
        assert d7.getItemCount() == 0 : "clearItems";
        render(d7); // 空渲染不抛
        d7.addItem("重填", "ok");
        assert d7.getItemCount() == 1 : "clearItems 后可重填";
        render(d7);
    }

    /**
     * ⑻ P2 tooltip 迁移挂载后 hover 端到端探针（AstTooltip 既有测试范式：可见窗口 +
     * 合成鼠标事件 + 停驻延迟）：
     * ① 截断条目 hover → 共享弹层出现、文案 = 条目完整文本、气泡宽按文本放开
     *    （宽 − 2×16 ≥ 文本宽 ⇒ 气泡内不再省略号——内容显示硬规则，320 默认上限不钳制）；
     * ② 未截断条目 hover → 不弹（provider null 语义，行为与迁移前等价）。
     * 收尾强制同步收起共享弹层并 dispose 窗口（防悬挂 Timer 拖住自检 JVM）。
     */
    private static void selfCheckTooltipProbe() {
        final String longText = "这是一条非常长的备注内容用于验证省略号裁剪不超过本格边界ABCDEFG";
        final Throwable[] err = {null};
        final JFrame[] jfHolder = {null};
        final AstDescriptions[] dHolder = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDescriptions d = new AstDescriptions(1); // 构造即挂载 attachDynamic
                d.addItem("备注", longText);
                d.setSize(240, 100);
                JFrame jf = new JFrame("AstDescriptions tooltip self-check");
                jf.setSize(800, 600);
                jf.getContentPane().setLayout(null);
                d.setBounds(40, 40, 240, 100);
                jf.getContentPane().add(d);
                jfHolder[0] = jf;
                dHolder[0] = d;
                jf.setVisible(true);
                Rectangle vr = d.valueRect(0);
                d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, vr.x + 4, vr.y + vr.height / 2, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> { JLayeredPane lp0 = jfHolder[0].getLayeredPane(); for (int i = 0; i < lp0.getComponentCount(); i++) { if (lp0.getComponent(i) instanceof AnimatedPopup) return true; } return false; }, 3000, "descriptions tooltip mounted after dwell");
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JLayeredPane lp = jfHolder[0].getLayeredPane();
                    AnimatedPopup shown = null;
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        Component c = lp.getComponent(i);
                        if (c instanceof AnimatedPopup) { shown = (AnimatedPopup) c; break; }
                    }
                    assert shown != null : "⑻ 截断条目 hover 后应弹出 AstTooltip 共享弹层";
                    assert longText.equals(AstTooltip.currentTextForTest())
                            : "⑻ tooltip 文案应为悬停截断条目完整文本, got "
                              + AstTooltip.currentTextForTest();
                    // 气泡宽放开（P2 增强）：宽 = 文本宽 + 2×PAD_X(16)（省略判据同口径）
                    // → 气泡内不再省略号（内容显示硬规则；320 默认上限不钳制动态文案）
                    FontMetrics fm = dHolder[0].getFontMetrics(
                            org.swelement.core.theme.ThemeManager.getCurrent().getFontSmall());
                    int balloonW = shown.getWidth() - 2 * AnimatedPopup.shadowPad();
                    assert balloonW >= fm.stringWidth(longText) + 32
                            : "⑻ 气泡宽应容下完整文本（宽-32≥文本宽 ⇒ paint 不省略）, got " + balloonW
                              + " textW=" + fm.stringWidth(longText);
                    // ② 退出 → 收起；解绑本探针的一次性挂载
                    AstDescriptions d = dHolder[0];
                    d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, -1, -1, 0, false));
                    AstTooltip.detach(d);
                } finally {
                    AstTooltip.hideSharedForTest(); // 同步收起共享弹层（防悬挂 Timer 拖住 JVM）
                    jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ② 未截断条目 hover：停驻到期 provider 解析为 null → 不弹（语义保持）
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDescriptions d = new AstDescriptions(1);
                d.addItem("备注", "OK");
                d.setSize(240, 100);
                JFrame jf = new JFrame("AstDescriptions tooltip none self-check");
                jf.setSize(400, 300);
                jf.getContentPane().setLayout(null);
                d.setBounds(20, 20, 240, 100);
                jf.getContentPane().add(d);
                jfHolder[0] = jf;
                dHolder[0] = d;
                jf.setVisible(true);
                Rectangle vr = d.valueRect(0);
                d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, vr.x + 4, vr.y + vr.height / 2, 0, false));
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(AstTooltip.effectiveShowDelay() + 150); } catch (InterruptedException ignore) { }   // 负向：停驻到期后的"不弹"验证窗口
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JLayeredPane lp = jfHolder[0].getLayeredPane();
                    for (int i = 0; i < lp.getComponentCount(); i++) {
                        assert !(lp.getComponent(i) instanceof AnimatedPopup)
                                : "⑻ 未截断条目 hover 不应弹出任何 tooltip 弹层";
                    }
                    AstTooltip.detach(dHolder[0]);
                } finally {
                    AstTooltip.hideSharedForTest();
                    jfHolder[0].dispose();
                }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
    }

    /**
     * ⑼ 省略 tooltip 锚点探针（用户实测缺陷回归：弹层出现在「描述列表组件」相关位置
     * 而非悬停格子下方）。两行多列、末格省略 → 合成 mouseMoved 命中末格/首行格 →
     * 停驻到期后断言共享弹层<b>内容顶缘</b>（bounds.y + shadowPad）落在该格下缘
     * + 8px（PopupPositioner.MARGIN）带内、<b>内容水平中心</b>对齐该格中心 − shadowPad
     * （PopupPositioner 以含 2×阴影总尺寸居中、坐标模式落点内缩 shadowPad——与方向
     * 模式既有口径一致；±2px，lp 坐标独立换算比对）；窗口下方放不下 BELOW 时按方向
     * 语义翻转为 ABOVE（内容底缘 = 格子上缘 − MARGIN − 2×shadowPad，同口径推导）。锚定格 = 悬停条目的槽矩形（labelRect ∪ valueRect，
     * 探针独立换算，不依赖实现侧任何锚点 API）。几何前提：窗口/面板布局保证以格为锚
     * 的 BELOW 原始落点完整入窗（不触发回退链），而以整组件为锚的位置与格位错开
     * ——锚点回归的区分度所在。
     */
    private static void selfCheckTooltipAnchorProbe() {
        final String longText = "超长备注内容验证锚定格子AnchorText";
        final int margin = 8;   // PopupPositioner.MARGIN（BELOW/ABOVE 与锚格的间隙，同源常量）
        final int tol = 2;
        // 探针一/二：末格（第 1 行）与首行格 —— BELOW 带内 + 水平对中本格
        anchorProbeCase(longText, margin, tol, false);
        // 探针三：格子贴窗口下缘 —— BELOW 放不下翻转 ABOVE（内容底缘 = 格子上缘 − 8）
        anchorProbeCase(longText, margin, tol, true);
    }

    /**
     * ⑼ 单个锚点探针用例：3 条目 2 列（第 0/1 条第 0 行、第 2 条第 1 行），第 0/2 条值
     * 超宽省略（首行/末行各一个截断格）。主断言 hover 末格（第 1 行 col0）中心；
     * BELOW 用例追查首行格；assertAbove 时把面板压到窗口下缘使 BELOW 放不下。
     * 收尾（detach/hide/dispose）在外层 finally 的独立 EDT 任务——断言失败也必释放
     * （防可见窗口挂住自检 JVM，AstCollapse/AstTooltip 同款教训）。
     */
    private static void anchorProbeCase(final String longText, final int margin, final int tol,
                                        final boolean assertAbove) {
        final JFrame[] jfHolder = {null};
        final AstDescriptions[] dHolder = {null};
        edtInvoke(new Runnable() { public void run() {
            AstDescriptions d = new AstDescriptions(2);   // 构造即挂载 attachDynamic
            d.addItem("备注甲", longText);                 // 第 0 行 col0，窄槽必截断
            d.addItem("标签乙", "短值");
            d.addItem("备注", longText);                   // 第 1 行 col0，窄槽必截断
            d.setSize(528, 112);                           // 2×pad(24) + 2 列×240 + 2 行×32
            JFrame jf = new JFrame("AstDescriptions anchor probe");
            jf.setSize(1000, 600);
            jf.getContentPane().setLayout(null);
            // BELOW 用例居中放（格锚 BELOW 原始落点完整入窗）；ABOVE 用例压到窗口下缘
            d.setBounds(200, assertAbove ? 440 : 40, 528, 112);
            jf.getContentPane().add(d);
            jfHolder[0] = jf;
            dHolder[0] = d;
            jf.setVisible(true);
            hoverCellCenter(d, 2);
        }});
        try {
            dwellWait();
            edtInvoke(new Runnable() { public void run() {
                AstDescriptions d = dHolder[0];
                AnimatedPopup shown = findShownPopup(jfHolder[0]);
                assert shown != null : "⑼ 截断格 hover 后应弹出共享 tooltip 弹层";
                // 锚定格（lp 坐标，独立换算）与弹层内容 bounds（lp 坐标）
                Rectangle cell = SwingUtilities.convertRectangle(d, itemSlotRect(d, 2),
                        jfHolder[0].getLayeredPane());
                int contentTop = shown.getY() + AnimatedPopup.shadowPad();
                int contentCenterX = shown.getX() + AnimatedPopup.shadowPad()
                        + (shown.getWidth() - 2 * AnimatedPopup.shadowPad()) / 2;
                // 水平期望 = 格子中心 − shadowPad：PopupPositioner 以含 2×阴影的总尺寸居中、
                // 坐标模式落点内缩 shadowPad —— 与方向模式（既有全部 tooltip）同一口径
                int centerExpect = cell.x + cell.width / 2 - AnimatedPopup.shadowPad();
                if (assertAbove) {
                    // ABOVE 翻转：内容底缘 = 格子上缘 − MARGIN − 2×shadowPad（同口径推导）
                    int contentBottom = shown.getY() + shown.getHeight() - AnimatedPopup.shadowPad();
                    assert Math.abs(contentBottom - (cell.y - margin - 2 * AnimatedPopup.shadowPad())) <= tol
                            : "⑼ ABOVE 翻转：弹层内容底缘应在格子上缘下方带内（同 PopupPositioner 口径）, got "
                              + contentBottom + " cellTop=" + cell.y;
                    assert contentTop < cell.y : "⑼ ABOVE：弹层应在格子上方";
                } else {
                    assert Math.abs(contentTop - (cell.y + cell.height + margin)) <= tol
                            : "⑼ BELOW：弹层内容顶缘应在格子下缘+" + margin + " 带内, got "
                              + contentTop + " cellBottom=" + (cell.y + cell.height);
                    assert Math.abs(contentCenterX - centerExpect) <= tol
                            : "⑼ 弹层水平中心应与悬停格子中心对齐（不得锚到整组件中心）, got "
                              + contentCenterX + " expect=" + centerExpect;
                }
            }});
            if (!assertAbove) {
                // 首行截断格一例：换 hover → 重新停驻 → 同口径断言（BELOW 带内 + 对中本格）
                edtInvoke(new Runnable() { public void run() {
                    dHolder[0].dispatchEvent(new MouseEvent(dHolder[0], MouseEvent.MOUSE_EXITED,
                            System.currentTimeMillis(), 0, -1, -1, 0, false));
                    AstTooltip.hideSharedForTest();
                    hoverCellCenter(dHolder[0], 0);
                }});
                dwellWait();
                edtInvoke(new Runnable() { public void run() {
                    AstDescriptions d = dHolder[0];
                    AnimatedPopup shown = findShownPopup(jfHolder[0]);
                    assert shown != null : "⑼ 首行截断格 hover 后应弹出共享 tooltip 弹层";
                    Rectangle first = SwingUtilities.convertRectangle(d, itemSlotRect(d, 0),
                            jfHolder[0].getLayeredPane());
                    int contentTop = shown.getY() + AnimatedPopup.shadowPad();
                    int contentCenterX = shown.getX() + AnimatedPopup.shadowPad()
                            + (shown.getWidth() - 2 * AnimatedPopup.shadowPad()) / 2;
                    int centerExpect = first.x + first.width / 2 - AnimatedPopup.shadowPad();
                    assert Math.abs(contentTop - (first.y + first.height + margin)) <= tol
                            : "⑼ 首行格：弹层内容顶缘应在格子下缘+" + margin + " 带内（不得锚到整组件下缘）, got "
                              + contentTop + " firstCellBottom=" + (first.y + first.height);
                    assert Math.abs(contentCenterX - centerExpect) <= tol
                            : "⑼ 首行格：弹层水平中心应与格子中心对齐（同 PopupPositioner 口径）, got "
                              + contentCenterX + " expect=" + centerExpect;
                }});
            }
        } finally {
            edtInvoke(new Runnable() { public void run() {
                if (dHolder[0] != null) AstTooltip.detach(dHolder[0]);
                AstTooltip.hideSharedForTest();
                if (jfHolder[0] != null) jfHolder[0].dispose();
            }});
        }
    }

    /** ⑼ 探针辅助：合成 ENTERED+MOVED 停驻在条目 i 槽中心（首次进入即计时）。 */
    private static void hoverCellCenter(AstDescriptions d, int i) {
        Rectangle r = itemSlotRect(d, i);
        int px = r.x + r.width / 2, py = r.y + r.height / 2;
        d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_ENTERED,
                System.currentTimeMillis(), 0, px, py, 0, false));
        d.dispatchEvent(new MouseEvent(d, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, px, py, 0, false));
    }

    /** ⑼ 探针辅助：停驻等待（SHOW_DELAY_MS + 余量，AstTooltip 既有范式）。 */
    private static void dwellWait() {
        try { Thread.sleep(AstTooltip.effectiveShowDelay() + 150); } catch (InterruptedException ignore) {}
    }

    /** ⑼ 探针辅助：EDT 同步执行（异常包装上抛）。 */
    private static void edtInvoke(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Throwable t) {
            throw new RuntimeException(t.getCause() != null ? t.getCause() : t);
        }
    }

    /** ⑼ 探针辅助：分层窗格内当前显示的 AnimatedPopup（无则 null）。 */
    private static AnimatedPopup findShownPopup(JFrame jf) {
        JLayeredPane lp = jf.getLayeredPane();
        for (int i = 0; i < lp.getComponentCount(); i++) {
            Component c = lp.getComponent(i);
            if (c instanceof AnimatedPopup) return (AnimatedPopup) c;
        }
        return null;
    }

    /** ⑼ 探针用：条目 i 的槽矩形（label ∪ value，组件坐标）——tooltip 应锚定的「格子」。 */
    private static Rectangle itemSlotRect(AstDescriptions d, int i) {
        Rectangle lr = d.labelRect(i), vr = d.valueRect(i);
        int x0 = Math.min(lr.x, vr.x);
        int x1 = Math.max(lr.x + lr.width, vr.x + vr.width);
        return new Rectangle(x0, lr.y, x1 - x0, lr.height);
    }

    /** IAE 断言助手：应抛且消息含指定片段（house rule：消息附 offending 值）。 */
    private static void expectIae(Runnable r, String expectContains) {
        boolean threw = false;
        try {
            r.run();
        } catch (IllegalArgumentException e) {
            threw = e.getMessage() != null && e.getMessage().contains(expectContains);
        }
        assert threw : "应抛 IAE 且消息含 [" + expectContains + "]";
    }

    /**
     * 区域 [x0..x1)×[y0..y1) 内是否存在深色文本墨迹（maxRGB&lt;150；浅色主题
     * textPrimary/textRegular 均满足，fillBase/fillBase 系底色均不满足）。
     */
    private static boolean anyInk(BufferedImage img, int x0, int y0, int x1, int y1) {
        return leftmostInkX(img, x0, x1, y0, y1) >= 0;
    }

    /** 指定 x ±2px 窗口、行带内是否存在深色墨迹（⑴/⑵ 墨迹起点探针）。 */
    private static boolean inkNearX(BufferedImage img, int x, int y0, int y1) {
        return leftmostInkX(img, x - 2, x + 3, y0, y1) >= 0;
    }

    /** 区域内最靠左深色墨迹 x（无则 -1）。 */
    private static int leftmostInkX(BufferedImage img, int x0, int x1, int y0, int y1) {
        for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
            for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
                if (isDarkInk(img.getRGB(x, y))) return x;
            }
        }
        return -1;
    }

    /** 区域内最靠右深色墨迹 x（无则 -1）。 */
    private static int rightmostInkX(BufferedImage img, int x0, int x1, int y0, int y1) {
        for (int x = Math.min(img.getWidth(), x1) - 1; x >= Math.max(0, x0); x--) {
            for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
                if (isDarkInk(img.getRGB(x, y))) return x;
            }
        }
        return -1;
    }

    private static boolean isDarkInk(int p) {
        if (((p >>> 24) & 0xFF) < 200) return false;
        int mx = Math.max((p >> 16) & 0xFF, Math.max((p >> 8) & 0xFF, p & 0xFF));
        return mx < 150;
    }

    /** 区域内是否存在指定色像素（容差 tol；小图元探针，AstControlChart.hasColorNear 同式）。 */
    private static boolean inkNearRegion(BufferedImage img, Rectangle r, Color c, int tol) {
        for (int y = Math.max(0, r.y); y < Math.min(img.getHeight(), r.y + r.height); y++) {
            for (int x = Math.max(0, r.x); x < Math.min(img.getWidth(), r.x + r.width); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= tol
                        && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= tol
                        && Math.abs((p & 0xFF) - c.getBlue()) <= tol) return true;
            }
        }
        return false;
    }

    /** (x,y) 邻域 ±1 内是否存在指定色像素（1px 线纯色像素探针）。 */
    private static boolean hasNear(BufferedImage img, int x, int y, Color c, int tol) {
        return inkNearRegion(img, new Rectangle(x - 1, y - 1, 3, 3), c, tol);
    }

    /** 全图指定色像素计数（无边框形态零边框墨迹断言用）。 */
    private static int countNear(BufferedImage img, Color c, int tol) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 200) continue;
                if (Math.abs(((p >> 16) & 0xFF) - c.getRed()) <= tol
                        && Math.abs(((p >> 8) & 0xFF) - c.getGreen()) <= tol
                        && Math.abs((p & 0xFF) - c.getBlue()) <= tol) n++;
            }
        }
        return n;
    }

    /** 离屏渲染助手（AstControlChart/AstStatistic 式）。 */
    private static BufferedImage render(AstDescriptions c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /**
     * 自检入口：对 3 列实例执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstDescriptions(3).selfCheck();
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
