package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.event.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * 分页组件，模仿 Element UI 的分页器样式与行为。
 * <p>
 * 功能包括：
 * <ul>
 *   <li>显示页码按钮（当前页高亮、 prev/next 箭头按钮）</li>
 *   <li>智能页码窗口（当前页前后各显示 2 页，超出部分以省略号代替）</li>
 *   <li>跳页输入框（"前往 X 页"）</li>
 *   <li>总条数提示（"共 N 条"）</li>
 *   <li>三种尺寸：large / default / small</li>
 * </ul>
 *
 * 用法示例：
 * <pre>{@code
 * AstPagination pagination = new AstPagination(100, 10, 1);
 * pagination.addPageChangeListener(page -> System.out.println("当前页：" + page));
 * frame.add(pagination);
 * }</pre>
 *
 * 设计要点：
 * <ul>
 *   <li>内部使用 FlowLayout 居中排列页码按钮和跳页控件</li>
 *   <li>页码按钮继承自 AstInteractiveComponent，支持 hover 渐变背景</li>
 *   <li>通过 pageWindow() 静态方法计算可见页码范围，-1 表示省略号</li>
 *   <li>提供两种监听器：IntConsumer 函数式接口和标准 ChangeListener</li>
 * </ul>
 *
 * @see AstInteractiveComponent
 * @see AstAbstractComponent
 */
public class AstPagination extends AstAbstractComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstPagination.class);

    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    /**
     * 页码按钮高度（布局 T11 数组源迁移，demo 收敛 T0）：高度唯一来源 =
     * {@code theme().getControlHeight(SizeTier.of(t))}，本类不再私有维护 {40,32,28} 高度字面量。
     * 评审批 D：default 档 28→32（EP 32×32）；布局 T11 离群修复：large 档 36→40（与输入家族同档等高）。
     */
    private int tierBtnH(int t) { return theme().getControlHeight(SizeTier.of(t)); }
    /** 页码按钮方形宽（非控件档语义，36→40 已随 T11 裁定与控件高度同步；demo 收敛 T0 保留本地常量）。 */
    private static final int[] TIER_BTN_W = {40, 32, 28};
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }
    private int tier = SIZE_DEFAULT;

    private int total, pageSize = 10, current = 1;
    private final org.swelement.core.ListenerList<IntConsumer> listeners = new org.swelement.core.ListenerList<IntConsumer>();
    /** W14-T3：每页条数变更多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<IntConsumer> pageSizeListeners =
            new org.swelement.core.ListenerList<IntConsumer>();
    private final javax.swing.event.EventListenerList swingListeners = new javax.swing.event.EventListenerList();
    /** 按钮间水平间隙（间距 S3/R5：4→8 = getSpaceSm() 尺码档，静态常量直取；
     *  纵向 vgap 4 不动——红线：不撑高分页行高）。 */
    private static final int BLOCK_GAP = 8;
    private final JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, BLOCK_GAP, 4));
    /**
     * 跳页输入框。
     * <p>
     * 自绘底色与边框：LAF 默认外观的 {@code TextField.background/foreground} 是固定白底
     * {@code #333333} 字（与主题无关），在深色主题下是一块刺眼白框，且 {@code #333333}
     * 对深色卡片底 {@code #282828} 仅 1.17:1。底色/文字/边框分别走 fillBlank / textRegular /
     * borderBase token，随主题实时切换。</p>
     */
    private final JTextField jumper = new JTextField(3) {
        /**
         * 跳页输入框自绘：paintJumper 绘制边框 / 底色（字段已透明，LAF 仅画文字）。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            paintJumper(g, this);
            super.paintComponent(g); // 字段已 setOpaque(false)：UI 只画文字，不再铺 LAF 白底
        }
    };

    /**
     * 默认构造器。
     * <p>使用默认 total=0、pageSize=10、current=1 初始化，需在后续调用 setTotal 等方法设置有效值。</p>
     */
    public AstPagination() {
        setLayout(new BorderLayout());
        row.setOpaque(false);
        add(row, BorderLayout.CENTER);
        jumper.setOpaque(false);
        jumper.setBorder(new EmptyBorder(theme().getSpaceXs(), theme().getSpaceXs(), theme().getSpaceXs(), theme().getSpaceXs())); // 归档：2→spaceXs（就近 token +2px，spec §9.3）、4→spaceXs
        applyJumperTokens();
        jumper.addActionListener(this::onJump);
        // 批次三 · 3a：内嵌原生输入件构造期显式设名（跳页框与「前往/页」标签无 labelFor 绑定）
        jumper.getAccessibleContext().setAccessibleName(AstMessages.get("pagination.jumper.accessible"));
    }

    /** 跳页框 token 应用：字体随档位，前景/光标走 textRegular（主题切换后须重新 apply）。 */
    private void applyJumperTokens() {
        jumper.setFont(tierFont(tier));
        jumper.setForeground(regularInk());
        jumper.setDisabledTextColor(theme().getTextDisabled());
        jumper.setCaretColor(regularInk());
    }

    /** 跳页框自绘：fillBlank 底 + borderBase 1px 圆角边框（评审批 D：直角 drawRect→圆角 4，
     *  与输入家族圆角一致；LAF 固定白底黑字与主题脱钩，见字段注释）。 */
    private void paintJumper(Graphics g, JComponent c) {
        Graphics2D g2 = createGraphics(g);
        g2.setColor(cardBg());
        g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1,
                theme().getRadiusBase(), theme().getRadiusBase());
        g2.setColor(jumperBorder());
        g2.drawRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1,
                theme().getRadiusBase(), theme().getRadiusBase());
        g2.dispose();
    }

    /**
     * 设置分页组件尺寸档位，同时更新按钮大小和跳页框字体。
     *
     * @param t 尺寸档位，可选值：{@link #SIZE_LARGE}、{@link #SIZE_DEFAULT}、{@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当 t 不在有效范围内时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("tier out of range: " + t);
        tier = t;
        rebuild();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 获取当前尺寸档位。
     *
     * @return 当前档位：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return tier; }

    /**
     * 带初始参数的构造器。
     *
     * @param totalCount  数据总条数（≥0）
     * @param pageSize    每页条数（≥1）
     * @param initialPage 初始页码（将从 1 开始自动修正）
     */
    public AstPagination(int totalCount, int pageSize, int initialPage) {
        this();
        this.total = Math.max(0, totalCount);
        this.pageSize = Math.max(1, pageSize);
        this.current = 1;
        rebuild();
        setCurrentPage(initialPage);
    }

    /**
     * 获取数据总条数。
     *
     * @return 总条数
     */
    public int getTotalCount() { return total; }

    /**
     * 获取每页条数。
     *
     * @return 每页条数
     */
    public int getPageSize() { return pageSize; }

    /**
     * 获取总页数。
     *
     * @return 总页数（至少为 1）
     */
    public int getTotalPages() { return pages(); }

    /**
     * 设置数据总条数并重新构建分页 UI。
     *
     * @param t 总条数（自动修正为 ≥0）
     */
    public void setTotal(int t) { total = Math.max(0, t); rebuild(); }

    /**
     * 设置每页条数并重新构建分页 UI（W14-T3 起：同时把当前页<b>重置回第 1 页</b>，
     * 随后派发每页条数变更回调——「重置回 1 后派发」，监听器观察到一致终态）。
     * <p><b>行为变化申报</b>：此前本方法不重置页号（页号越界时可能滞留失效页码），
     * 现统一重置回 1（每次调用均重置——含同值重复设置，与页码变更派发「每次调用均通知」
     * 口径一致）；页码变更监听器（{@link #addPageChangeListener(IntConsumer)}）不因重置
     * 触发——单一 {@code pageSize} 回调通知，业务侧由本回调感知变更并按第 1 页刷新数据。</p>
     *
     * @param s 每页条数（自动修正为 ≥1）
     */
    public void setPageSize(int s) {
        pageSize = Math.max(1, s);
        current = 1;   // W14-T3：size 变更重置回 1（先于派发——回调内 getCurrentPage()==1）
        rebuild();
        firePageSizeChange(pageSize);   // 内态同步完毕后广播（showStep 单点汇入同式）
    }

    /**
     * 注册每页条数变更监听（W14-T3；多播，注册序触发）：{@link #setPageSize(int)} 每次调用
     * <b>重置回第 1 页并重建 UI 之后</b>派发，回调接收新 pageSize（≥1）——回调内
     * {@link #getCurrentPage()} 恒为 1。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * 单监听器异常逐个隔离留痕（AstWizard fireStepChange 先例——不影响其余监听器，
     * 也不窜出 setPageSize 调用链）。</p>
     *
     * @param l 监听器，接收新每页条数 int 值，不能为 null
     * @throws IllegalArgumentException l 为 null
     */
    public void addPageSizeChangeListener(IntConsumer l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        pageSizeListeners.add(l);
    }

    /** 注销每页条数变更监听。null/未注册为无操作。 */
    public void removePageSizeChangeListener(IntConsumer l) { pageSizeListeners.remove(l); }

    /**
     * 广播每页条数变更（快照多播 + 逐监听器异常隔离留痕——AstWizard fireStepChange 同款；
     * 空 catch 零日志禁止，附监听器类名定位）。
     *
     * @param newSize 新每页条数
     */
    private void firePageSizeChange(int newSize) {
        for (IntConsumer l : pageSizeListeners.snapshot()) {
            try {
                l.accept(newSize);
            } catch (RuntimeException e) {
                LOG.warn("page size listener " + l.getClass().getName()
                        + " threw: " + e);
            }
        }
    }

    /**
     * 获取当前页码。
     *
     * @return 当前页码（从 1 开始）
     */
    public int getCurrentPage() { return current; }

    /**
     * 设置当前页码，触发页码变更事件并重新构建 UI。
     * <p>页码会自动修正到有效范围 [1, totalPages]。</p>
     *
     * @param v 目标页码
     */
    public void setCurrentPage(int v) {
        int pages = pages();
        current = Math.max(1, Math.min(pages, v));
        rebuild();
        for (IntConsumer l : listeners.snapshot()) l.accept(current);
        ChangeListener[] ls = swingListeners.getListeners(ChangeListener.class);
        if (ls.length > 0) {
            javax.swing.event.ChangeEvent ev = new javax.swing.event.ChangeEvent(this);
            for (ChangeListener l : ls) l.stateChanged(ev);
        }
    }

    /**
     * 添加页码变更监听器（函数式接口；监听器由组件强引用持有，匿名 lambda 可以直接传入）。
     * <p>当当前页码变化时，回调将接收新的页码值。</p>
     *
     * @param l 监听器，接收页码 int 值
     * @throws IllegalArgumentException l 为 null
     */
    public void addPageChangeListener(IntConsumer l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        listeners.add(l);
    }

    /**
     * 移除页码变更监听器（与 {@link #addPageChangeListener(IntConsumer)} 成对）。
     * <p>供"单槽"接线方使用：重复接线前先移除旧监听器，避免闭包在分页器上积累
     * （如 {@link AstListPage#bind} 的 re-bind——旧闭包 pin 着旧 table/数据源不放）。
     * 移除未注册的监听器为无害空操作。</p>
     *
     * @param l 要移除的监听器
     */
    public void removePageChangeListener(IntConsumer l) { listeners.remove(l); }

    /**
     * 添加标准 Swing ChangeListener。
     *
     * @param l 变更监听器
     */
    public void addChangeListener(ChangeListener l) { swingListeners.add(ChangeListener.class, l); }

    /**
     * 移除 ChangeListener。
     *
     * @param l 要移除的变更监听器
     */
    public void removeChangeListener(ChangeListener l) { swingListeners.remove(ChangeListener.class, l); }

    /**
     * 计算总页数。
     *
     * @return 总页数（total=0 时返回 1）
     */
    private int pages() { return total == 0 ? 1 : (total + pageSize - 1) / pageSize; }

    /**
     * 计算可见页码窗口。
     * <p>算法：始终显示第一页和最后一页，当前页前后各 2 页，其余以省略号（-1）代替。</p>
     *
     * @param cur   当前页码
     * @param pages 总页数
     * @return 页码列表，其中 -1 表示省略号（…）
     */
    static List<Integer> pageWindow(int cur, int pages) {
        List<Integer> out = new ArrayList<>();
        for (int p = 1; p <= pages; p++) {
            if (p == 1 || p == pages || Math.abs(p - cur) <= 2) out.add(p);
            else if (out.isEmpty() || out.get(out.size() - 1) != -1) out.add(-1);
        }
        return out;
    }

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /** 行/卡片底色基准：fillBlank token（跳页框自绘底色，也是全部文字块的对比度基准面）。 */
    Color cardBg() { return theme().getFillBlank(); }

    /**
     * 常规墨：textRegular token —— 页码按钮文字与跳页框文字共用。
     * <p>原页码按钮文字硬编码 {@code #606266}：对深色卡片底 {@code #282828} 不达 AA
     * （element-dark 仅 3.01:1），必须随主题取 token。</p>
     */
    Color regularInk() { return theme().getTextRegular(); }

    /**
     * 当前页底色：主色原色（2026-11-28 用户裁定「统一提亮」，AstButton solidTypeBg 同步）。
     * <p>原实现沿"远离白字"方向加深到 ≥4.5:1（#409EFF→#3077BF）已随「实心填充白字豁免」
     * 规则修订废弃；白字在原色上走豁免（视觉惯例例外）。</p>
     */
    Color activeFill() { return theme().getPrimary(); }

    /** 当前页文字色：白（底色为主色原色，白字走「实心填充白字豁免」）。 */
    Color activeInk() { return Color.WHITE; }

    /**
     * prev/next 在首尾页的禁用墨（批次二 · 6 收口）：直接取主题禁用令牌
     * {@code theme().getTextDisabled()}（明暗两主题均 >= 3:1，见规范 §3.2）。
     */
    Color disabledInk() { return theme().getTextDisabled(); }

    /**
     * 页码按钮 hover 底色：从卡片底渐变到主题 hover 面。
     * <p>原实现硬编码 {@code white → #F5F7FA}：深色主题下是"白底浅灰"，hover 时文字
     * 对比度掉到 1.4:1（深色白字墨落在浅灰上几乎不可见）。</p>
     *
     * @param progress hover 动画进度 [0,1]
     */
    Color hoverFill(float progress) {
        Color hover = theme().isDark() ? theme().hoverSurface(theme().getFillBase()) : theme().getFillBase();
        return lerp(cardBg(), hover, progress);
    }

    /** 跳页框边框色：controlBorder 派生墨（Wave3 ⑥ N1，对 fillBlank ≥3:1）。 */
    Color jumperBorder() { return theme().getControlBorder(); }

    /**
     * 重新构建分页 UI 组件树。
     * <p>包括：上一页按钮、页码按钮（含省略号）、下一页按钮、总条数提示、跳页输入框。</p>
     * <p>所有文字块（省略号 / "共 N 条" / "前往" / "页"）的前景与字体均取自当前主题 token：
     * 硬编码浅色文字在深色主题下对比度不足，且"共 N 条"沿用 LAF 默认前景会
     * 与背景同色（≈1.2:1），视觉上被误读为与相邻文字块重叠。</p>
     * <p>字体取 {@link #tierFont(int)}（LARGE→base 16、其余 small 14），与同排页码按钮、
     * 跳页框保持同档：此前四个 JLabel 只设前景未设字体，落 LAF 默认 12pt，与 14pt 页码
     * 数字在同一行内不一致。</p>
     */
    private void rebuild() {
        row.removeAll();
        row.add(new PageButton(AstIcon.Type.CHEVRON_LEFT, current > 1 ? current - 1 : -1));     // ‹ prev
        for (int p : pageWindow(current, pages())) {
            if (p == -1) {
                JLabel dots = new JLabel("…");
                dots.setForeground(theme().getTextRegular());
                dots.setFont(tierFont(tier));
                row.add(dots);
            } else {
                row.add(new PageButton(String.valueOf(p), p));
            }
        }
        row.add(new PageButton(AstIcon.Type.CHEVRON_RIGHT, current < pages() ? current + 1 : -1)); // › next
        // 信息簇：左侧 spaceSm 分区间隙（计入首选宽度），前景走主题 textPrimary
        JLabel info = new JLabel(AstMessages.getFmt("pagination.total", total));
        info.setForeground(theme().getTextPrimary());
        info.setFont(tierFont(tier));
        info.setBorder(new EmptyBorder(0, theme().getSpaceSm(), 0, 0)); // 分区间隙：原常量 INFO_GAP=8 与 spaceSm 同值，归档为 token（spec §9.3）
        row.add(info);
        JLabel go = new JLabel(AstMessages.get("pagination.go-to"));
        go.setForeground(theme().getTextRegular());
        go.setFont(tierFont(tier));
        go.setBorder(new EmptyBorder(0, theme().getSpaceSm(), 0, 0)); // 分区间隙：原常量 INFO_GAP=8 与 spaceSm 同值，归档为 token（spec §9.3）
        row.add(go);
        applyJumperTokens();
        row.add(jumper);
        JLabel page = new JLabel(AstMessages.get("pagination.page"));
        page.setForeground(theme().getTextRegular());
        page.setFont(tierFont(tier));
        row.add(page);
        // M3-14 无障碍基础：组件级 AccessibleName = 「第{0}页，共{1}页」——翻页/改总数/改页大小
        // 均经 rebuild() 收口，屏幕阅读器可感知当前分页状态（a11y.page）
        getAccessibleContext().setAccessibleName(AstMessages.getFmt("a11y.page", current, pages()));
        if (!isEnabled()) cascadeEnabled(false);   // 重建后的新行继承当前禁用态
        row.revalidate();
        row.repaint();
    }

    /**
     * 禁用级联（批次三 · 3a 审查修复，{@code AstInputNumber#setEnabled} 先例）：
     * Swing 容器灰化不自动传播——跳页框与页码/箭头按钮在禁用后必须同样不可交互
     * （Tab 不可聚焦、读屏「不可用」）；rebuild() 重建行后按当前态重放。
     */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        cascadeEnabled(enabled);
    }

    /** 把启用态传播到行内全部子件（重建与 setEnabled 共用写点）。 */
    private void cascadeEnabled(boolean enabled) {
        for (java.awt.Component c : row.getComponents()) c.setEnabled(enabled);
    }

    /**
     * 主题切换：按新主题 token 重建文字块（前景/字体），使"共 N 条"/"前往"/"页"等
     * 在运行时切到深色主题后依然对比度达标、间距正确。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        rebuild();
    }

    /**
     * 分页按钮内部类，继承自 AstInteractiveComponent。
     * <p>支持 hover 渐变背景、当前页高亮、禁用状态（prev/next 不可用）。</p>
     */
    private class PageButton extends AstInteractiveComponent {
        private final int page;
        private final String text;
        /** 箭头图标（prev/next）：非 null 时绘制 AstIcon 矢量箭头而非 {@link #text}。 */
        private final AstIcon.Type icon;

        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：分页按钮。语义名 = 箭头时取
         * 上一页/下一页键，数字页码取页文本。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.PUSH_BUTTON;
        }

        @Override
        protected String accessibleName() {
            if (icon != null) {
                return AstMessages.get(page < 0
                        ? (icon == AstIcon.Type.CHEVRON_LEFT ? "pagination.prev-disabled" : "pagination.next-disabled")
                        : (icon == AstIcon.Type.CHEVRON_LEFT ? "pagination.prev" : "pagination.next"));
            }
            return text;
        }

        /**
         * 创建分页按钮。
         *
         * @param text 按钮显示文本
         * @param page 目标页码，≤0 表示禁用按钮（如 prev/next 在首尾页）
         */
        PageButton(String text, int page) {
            this.text = text;
            this.icon = null;
            this.page = page;
            setPreferredSize(new Dimension(page > 0 ? TIER_BTN_W[tier] : TIER_BTN_W[tier] - 4, tierBtnH(tier)));
            setFont(tierFont(tier));
            if (page > 0) {
                addMouseListener(new MouseAdapter() {
                    /**
                     * 页码按钮点击：启用时跳转到该按钮的目标页。
                     *
                     * @param e 鼠标事件（未使用）
                     */
                    public void mousePressed(MouseEvent e) { if (!isEnabled()) return; setCurrentPage(page); }
                });
            }
        }

        /**
         * 创建箭头按钮（prev/next）：AstIcon 细 V 形矢量图标替代 ‹/› 字符串字形。
         *
         * @param icon 箭头图标类型（CHEVRON_LEFT / CHEVRON_RIGHT）
         * @param page 目标页码，≤0 表示禁用按钮（prev/next 在首尾页）
         */
        PageButton(AstIcon.Type icon, int page) {
            this.text = null;
            this.icon = icon;
            this.page = page;
            setPreferredSize(new Dimension(page > 0 ? TIER_BTN_W[tier] : TIER_BTN_W[tier] - 4, tierBtnH(tier)));
            if (page > 0) {
                addMouseListener(new MouseAdapter() {
                    /**
                     * 箭头按钮（prev/next）点击：启用时跳转到目标页（首尾页按钮禁用）。
                     *
                     * @param e 鼠标事件（未使用）
                     */
                    public void mousePressed(MouseEvent e) { if (!isEnabled()) return; setCurrentPage(page); }
                });
            }
        }

        /**
         * 页码按钮非 toggle 语义（active 由当前页判定，不锁按下态）。
         */
        @Override
        protected boolean isToggleMode() { return false; }

        /**
         * 按钮无独立自检（分页级 selfCheck 覆盖；空实现防基类断言重复执行）。
         */
        @Override
        protected void selfCheck() {}

        /** 自定义绘制：hover 渐变背景 + 当前页高亮 + 居中文字/箭头图标。 */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float hover = hoverProgress();
            boolean active = page == current && page > 0;
            if (active || hover > 0) {
                g2.setColor(active ? activeFill() : hoverFill(hover));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4);
            }
            // 全部走 token 派生：硬编码 #606266 / #C0C4CC 与 white/primary 对在深色主题下均不达 AA
            Color ink = active ? activeInk() : (page > 0 ? regularInk() : disabledInk());
            if (icon != null) {
                // prev/next 箭头：AstIcon 细 V 形矢量，墨色与页码文字同 token（含禁用态派生）
                int isz = 16; // 评审批 D S-15：内嵌图标统一 12/16/20/24 栅格（14→16）
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate((getWidth() - isz) / 2, (getHeight() - isz) / 2);
                AstIcon.paintIcon(ig, icon, ink, isz, 0f);
                ig.dispose();
            } else {
                g2.setFont(tierFont(tier));
                g2.setColor(ink);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2f, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            }
            g2.dispose();
        }
    }

    /**
     * 处理跳页输入框的回车事件。
     *
     * @param e 动作事件
     */
    private void onJump(ActionEvent e) {
        try {
            int p = Integer.parseInt(jumper.getText().trim());
            setCurrentPage(p);
            jumper.setText("");
        } catch (NumberFormatException ignore) { }
    }

    /**
     * 断言自检：页窗省略算法（首尾恒显、当前页邻域、-1 占位省略号）、尺寸档位与
     * 按钮高/跳页框字体联动、跳页框圆角与回调契约。
     */
    @Override
    protected void selfCheck() {
        assert pageWindow(1, 10).equals(java.util.Arrays.asList(1, 2, 3, -1, 10));
        assert pageWindow(5, 10).equals(java.util.Arrays.asList(1, -1, 3, 4, 5, 6, 7, -1, 10));
        assert pageWindow(9, 10).equals(java.util.Arrays.asList(1, -1, 7, 8, 9, 10));
        assert pageWindow(1, 1).equals(java.util.Arrays.asList(1));
        assert pageWindow(1, 3).equals(java.util.Arrays.asList(1, 2, 3));

        // --- 尺寸档位：分页按钮高度与跳页框字体随档位联动（布局 T11：{40,32,28}，default 32=EP） ---
        AstPagination pg = new AstPagination(100, 10, 1);
        assert pg.getSizeTier() == SIZE_DEFAULT : "default tier";
        assert firstPageButton(pg).getPreferredSize().height == 32
            : "default btn h=" + firstPageButton(pg).getPreferredSize().height;
        pg.setSize(SIZE_LARGE);
        assert pg.jumper.getFont().getSize2D() == 16f : "large jumper font=" + pg.jumper.getFont().getSize2D();
        assert firstPageButton(pg).getPreferredSize().height == 40
            : "large btn h=" + firstPageButton(pg).getPreferredSize().height;
        pg.setSize(SIZE_SMALL);
        assert pg.jumper.getFont().getSize2D() == 14f : "small jumper font=" + pg.jumper.getFont().getSize2D();
        assert firstPageButton(pg).getPreferredSize().height == 28
            : "small btn h=" + firstPageButton(pg).getPreferredSize().height;
        // 跳页框圆角 4（评审批 D：直角→radiusBase）
        assert theme().getRadiusBase() == 4 : "前提：radiusBase=4";
        boolean threw = false;
        try { pg.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "invalid tier must throw";

        // 布局 T11：setSize(SizeTier) 统一入口与 int API 等价
        pg.setSize(SizeTier.LARGE);
        assert pg.getSizeTier() == SIZE_LARGE : "setSize(SizeTier) 应转发 ordinal";
        assert firstPageButton(pg).getPreferredSize().height == 40 : "枚举 LARGE 档按钮高应 40";
        pg.setSize(SizeTier.DEFAULT);

        // --- removePageChangeListener：移除后不再回调、重复移除无异常（bind 单槽语义的底层支撑）---
        final int[] fired = {0};
        AstPagination lr = new AstPagination(30, 10, 1);
        IntConsumer counting = new IntConsumer() { public void accept(int page) { fired[0]++; } };
        lr.addPageChangeListener(counting);
        lr.setCurrentPage(2);
        assert fired[0] == 1 : "移除前翻页应回调 1 次, got " + fired[0];
        lr.removePageChangeListener(counting);
        lr.setCurrentPage(3);
        assert fired[0] == 1 : "移除后翻页不应再回调, got " + fired[0];
        lr.removePageChangeListener(counting); // 幂等：重复移除/移除未注册监听器不抛异常

        // --- M3-14 无障碍：accessibleName 非空 + 翻页后已更新（a11y.page = 第{0}页，共{1}页）---
        String n1 = lr.getAccessibleContext().getAccessibleName();
        assert n1 != null && n1.contains("第3页") && n1.contains("共3页")
                : "分页 accessibleName 应为「第3页，共3页」, got " + n1;
        lr.setCurrentPage(1);
        String n2 = lr.getAccessibleContext().getAccessibleName();
        assert n2 != null && n2.contains("第1页") && !n2.equals(n1)
                : "翻页后 accessibleName 应联动更新为「第1页…」, got " + n2;

        // --- 文字块（… / 共 N 条 / 前往 / 页）字体随档位、且四个都在行上 ---
        // 改前四个 JLabel 只设前景未设字体 → 落 LAF 默认 12pt，与同排 14pt 页码数字不一致
        for (int t : new int[]{SIZE_LARGE, SIZE_DEFAULT, SIZE_SMALL}) {
            pg.setSize(t);
            float want = tierFont(t).getSize2D();
            int n = 0;
            for (Component c : pg.row.getComponents()) {
                if (!(c instanceof JLabel)) continue;
                JLabel l = (JLabel) c;
                n++;
                assert l.getFont().getSize2D() == want
                    : "文字块「" + l.getText() + "」字体未随档位 " + t + ": "
                      + l.getFont().getSize2D() + " != " + want;
            }
            assert n == 4 : "档位 " + t + " 应有 4 个文字块（…/共 N 条/前往/页），got " + n;
        }
        pg.setSize(SIZE_DEFAULT);

        // 对比度（历史断言：浅色下 0x606266 对白底 6.11:1）—— 现按主题 token 派生，见下方双主题矩阵
        assertContrast(new Color(0x606266), Color.WHITE, "pagination btn text on white (light 基线)");

        // --- 主题矩阵：文字块对比度达标 + 各区块 bounds 不交叠（深色主题下 "共 100 条"/"前往"重叠回归）---
        // 背景：深色主题下信息文字曾沿用 LAF 默认前景 0x333333（对 #282828 仅 1.17:1，视觉上与
        // 相邻"前往"糊成一块，被报为"重叠"），"前往"/"页" 的硬编码 0x606266 对深色卡片底亦不达 AA。
        // 根因：文字块未走主题 token，且行总宽度未计入信息簇与页码簇之间的分区间隙。
        String savedTheme = theme().getName();
        try {
            for (String themeName : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(themeName);
                AstPagination t = new AstPagination(100, 10, 1);
                Dimension tp = t.getPreferredSize();
                t.setSize(tp.width, tp.height);
                t.doLayout();
                JComponent r = (JComponent) t.getComponent(0);
                r.doLayout();
                Component[] blocks = r.getComponents();

                // ① 行首选宽度必须计入每个区块 + 区块间 hgap（"总宽度未计入某段"回归防护；
                //    间距 S3：hgap 4→8，公式随 BLOCK_GAP 常量源同步）
                int sum = 0;
                for (Component c : blocks) sum += c.getPreferredSize().width;
                int need = sum + (blocks.length - 1) * BLOCK_GAP;
                assert r.getPreferredSize().width >= need
                        : "[" + themeName + "] 行首选宽度未计入全部区块与间隙: row="
                          + r.getPreferredSize().width + " need=" + need;

                // ② 各区块 bounds 两两不交叠
                for (int i = 0; i < blocks.length; i++) {
                    for (int j = i + 1; j < blocks.length; j++) {
                        assert !blocks[i].getBounds().intersects(blocks[j].getBounds())
                                : "[" + themeName + "] 区块 bounds 交叠: [" + i + "]"
                                  + blocks[i].getBounds() + " x [" + j + "]" + blocks[j].getBounds();
                    }
                }

                // ③ 文字块之间留出分区间隙（"共 N 条"与"前往"曾仅隔 4px hgap，墨迹贴死）。
                //    分区间隙由后续块的左边距承载（计入首选宽度但不改变 bounds 间距），故按"文字起点"计。
                JLabel info = labelByText(r, "共 100 条");
                JLabel goL = labelByText(r, "前往");
                int infoToGo = (goL.getBounds().x + leftInset(goL)) - (info.getBounds().x + info.getBounds().width);
                assert infoToGo >= theme().getSpaceSm()
                        : "[" + themeName + "] \"共 N 条\"与\"前往\"视觉间隙不足: " + infoToGo;
                Component lastBtn = null;
                for (Component c : blocks) if (c instanceof PageButton) lastBtn = c;
                int idxToInfo = (info.getBounds().x + leftInset(info))
                        - (lastBtn.getBounds().x + lastBtn.getBounds().width);
                assert idxToInfo >= theme().getSpaceSm()
                        : "[" + themeName + "] 页码簇与信息簇视觉间隙不足: " + idxToInfo;

                // ④ 文字块对比度（底色取主题 fillBlank）——四主题全覆盖。
                //    主题文字 token 带 alpha 时须先按底色合成（否则亮度计算忽略 alpha，虚高 21:1）。
                Color bg = theme().getFillBlank();
                assertContrast(ElementTheme.composite(info.getForeground(), bg), bg, themeName + " 共 N 条");
                assertContrast(ElementTheme.composite(goL.getForeground(), bg), bg, themeName + " 前往");
                assertContrast(ElementTheme.composite(labelByText(r, "页").getForeground(), bg), bg, themeName + " 页");
                assertContrast(ElementTheme.composite(labelByText(r, "\u2026").getForeground(), bg), bg, themeName + " 省略号");

                // ④b 文字块字体：四个 JLabel 均与同排页码/跳页框同档（改前只设前景未设字体 → LAF 12pt）；
                //     按当前主题重建后仍须成立（onThemeUpdated → rebuild 内重新取 tierFont）
                float wantSize = t.tierFont(t.getSizeTier()).getSize2D();
                for (String txt : new String[]{"共 100 条", "前往", "页", "\u2026"}) {
                    JLabel block = labelByText(r, txt);
                    assert block.getFont().getSize2D() == wantSize
                            : "[" + themeName + "] 文字块「" + txt + "」字体未随档位: "
                              + block.getFont().getSize2D() + " != " + wantSize;
                }

                // ⑤ 跳页框 / 页码按钮 / 当前页：token 派生 + 全状态对比度（本批 B：三处 AA 违规回归）---
                org.swelement.core.theme.Theme th = org.swelement.core.theme.ThemeManager.getCurrent();
                Color blank = t.cardBg();
                assert blank.equals(th.getFillBlank()) : "[" + themeName + "] 底色基准应取 fillBlank token";

                // ① 跳页框：LAF 默认外观是固定白底 #333333 字（TextField.background/foreground 与主题无关），
                //    在深色主题里是一块刺眼白框、文字对 #282828 仅 1.17:1 →
                //    底色/文字/边框分别改走 fillBlank / textRegular / borderBase。
                assert !t.jumper.isOpaque() : "[" + themeName + "] 跳页框须自绘底色（否则铺 LAF 白底）";
                assert t.jumper.getForeground().equals(t.regularInk())
                        : "[" + themeName + "] 跳页框文字应取 textRegular token";
                assert t.jumper.getCaretColor().equals(t.regularInk())
                        : "[" + themeName + "] 跳页框光标应与文字同 token（深色底上黑光标不可见）";
                assert t.jumperBorder().equals(th.getControlBorder())
                        : "[" + themeName + "] 跳页框边框应取 controlBorder token（Wave3 ⑥ 派生墨）";
                assertContrast(t.jumperBorder(), blank, themeName + " 跳页框边框 (1.4.11)", 3.0f);
                assertContrast(ElementTheme.composite(t.regularInk(), blank), blank, themeName + " 跳页框文字");

                // ② 页码按钮文字：硬编码 0x606266 对深色卡片底不达 AA（element-dark 3.01:1）→ textRegular
                assertContrast(ElementTheme.composite(t.regularInk(), blank), blank, themeName + " 页码文字");

                // ③ prev/next 禁用墨（批次二 · 6 收口）：textDisabled 令牌对底 >= 3.0:1
                assertContrast(t.disabledInk(), blank, themeName + " 禁用箭头", 3.0f);

                // ④ hover 面：硬编码 white→#F5F7FA 在深色主题下是"浅底浅字"（hover 文字对比度仅 1.4:1）
                assertContrast(ElementTheme.composite(t.regularInk(), t.hoverFill(1f)), t.hoverFill(1f),
                        themeName + " 页码 hover");

                // ⑤ 当前页（2026-11-28 裁定修订）：底色 = 主色原色（白字走「实心填充白字豁免」），
                // 契约从 ≥4.5 对比断言改为原色等值断言（防派生回潮再压暗）
                assert t.activeFill().getRGB() == t.theme().getPrimary().getRGB()
                        : themeName + " 当前页底色应为主色原色（提亮裁定）, got " + hex(rgbOf(t.activeFill()));

                // 像素级印证：跳页框不再残留 LAF 白底、当前页块确为派生底色
                BufferedImage shot = snap(t);
                int[] jpx = rgbAt(shot, t, t.jumper, 3, 3);
                assert jpx[0] == 255 : "[" + themeName + "] 跳页框底色应已绘制, alpha=" + jpx[0];
                assert near(jpx, rgbOf(blank), 6)
                        : "[" + themeName + "] 跳页框底色应为 fillBlank " + hex(rgbOf(blank)) + ", got " + hex(jpx);
                Component activeBtn = null;
                for (Component c : blocks) if (c instanceof PageButton && ((PageButton) c).page == 1) activeBtn = c;
                assert activeBtn != null : "[" + themeName + "] 未找到当前页按钮";
                int[] apx = rgbAt(shot, t, activeBtn, activeBtn.getWidth() / 2, 2);
                assert near(apx, rgbOf(t.activeFill()), 6)
                        : "[" + themeName + "] 当前页底色应为加深主色 " + hex(rgbOf(t.activeFill()))
                          + ", got " + hex(apx);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "主题自检应恢复原主题现场";

        // ---- P1-E i18n 探针：信息簇取资源包；EN 下 rebuild 后取英文包值（V1 语义：新取值生效）----
        java.util.Locale savedLoc = AstMessages.getLocale();
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            pg.setSize(SIZE_DEFAULT); // 触发 rebuild：标签文案按当前 locale 重新取包
            JComponent ren = (JComponent) pg.getComponent(0);
            labelByText(ren, "Total 100");  // pagination.total EN（找不到即抛 AssertionError）
            labelByText(ren, "Go to");      // pagination.go-to EN
            labelByText(ren, "");           // pagination.page EN 为空串（spec §3）
        } finally {
            AstMessages.setLocale(savedLoc);
            pg.setSize(SIZE_DEFAULT); // 恢复 zh 现场
        }

        // ==================== W14-T3：addPageSizeChangeListener（size 回调；重置回 1 后派发）====================
        // 契约：setPageSize 每次调用先重置当前页回 1、重建 UI，随后派发 size 回调（回调内
        // getCurrentPage() 已是 1——监听器观察到一致终态）；页码变更监听器不因重置触发（单一通知）。
        AstPagination pz = new AstPagination(250, 10, 3);
        assert pz.getCurrentPage() == 3 : "前置：初始页 3";
        final java.util.List<Integer> szFired = new ArrayList<Integer>();
        final java.util.List<Integer> szPageAtFire = new ArrayList<Integer>();
        IntConsumer szL = new IntConsumer() {
            public void accept(int s) {
                szFired.add(Integer.valueOf(s));
                szPageAtFire.add(Integer.valueOf(pz.getCurrentPage()));
            }
        };
        pz.addPageSizeChangeListener(szL);
        pz.setPageSize(50);
        assert szFired.equals(java.util.Arrays.asList(Integer.valueOf(50)))
                : "size 回调收新 pageSize, got " + szFired;
        assert szPageAtFire.equals(java.util.Arrays.asList(Integer.valueOf(1)))
                : "重置回 1 后派发（回调内 getCurrentPage()==1）, got " + szPageAtFire;
        assert pz.getCurrentPage() == 1 : "setPageSize 后当前页回 1";
        pz.removePageSizeChangeListener(szL);
        pz.setPageSize(20);
        assert szFired.size() == 1 : "removePageSizeChangeListener 后不再回调";
        boolean szIae = false;
        try { pz.addPageSizeChangeListener(null); } catch (IllegalArgumentException e) { szIae = true; }
        assert szIae : "addPageSizeChangeListener(null) 应 IAE";
        pz.removePageSizeChangeListener(null);   // null/未注册无操作
        // 同值重复设置：照常派发（口径同 setCurrentPage——每次调用均通知）
        pz.addPageSizeChangeListener(szL);
        pz.setPageSize(20);
        assert szFired.equals(java.util.Arrays.asList(Integer.valueOf(50), Integer.valueOf(20)))
                : "同值重复设置照常派发, got " + szFired;
        assert pz.getCurrentPage() == 1 : "同值设置同样重置回 1";

        System.out.println("AstPagination self-check OK");
    }

    private static PageButton firstPageButton(AstPagination pg) {
        for (Component c : pg.row.getComponents()) {
            if (c instanceof PageButton) return (PageButton) c;
        }
        throw new AssertionError("no PageButton found");
    }

    /** 按文本查找行内 JLabel（自检用，兼作"该文字块确实挂在行上"的结构断言）。 */
    private static JLabel labelByText(JComponent row, String text) {
        for (Component c : row.getComponents()) {
            if (c instanceof JLabel && text.equals(((JLabel) c).getText())) return (JLabel) c;
        }
        throw new AssertionError("row 上找不到文字块: " + text);
    }

    /** 组件左边距（承载分区间隙；已计入首选宽度，但落在 bounds 之内）。 */
    private static int leftInset(Component c) {
        javax.swing.border.Border b = c instanceof JComponent ? ((JComponent) c).getBorder() : null;
        return b == null ? 0 : b.getBorderInsets(c).left;
    }

    /** 离屏渲染整棵树（ARGB：未绘制处 alpha=0，可与"真画了该色"区分开）。 */
    private static BufferedImage snap(Component root) {
        BufferedImage img = new BufferedImage(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            root.paint(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 取 {@code child} 内 (x,y) 点在整树快照中的像素，返回 {a, r, g, b}。 */
    private static int[] rgbAt(BufferedImage img, Component root, Component child, int x, int y) {
        Point p = SwingUtilities.convertPoint(child, x, y, root);
        int v = img.getRGB(p.x, p.y);
        return new int[]{(v >>> 24) & 0xFF, (v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF};
    }

    /** 颜色 → {r, g, b}。 */
    private static int[] rgbOf(Color c) { return new int[]{c.getRed(), c.getGreen(), c.getBlue()}; }

    /** 逐通道容差比较（自检：绘制像素 vs 期望色）。 */
    private static boolean near(int[] a, int[] b, int tol) {
        return Math.abs(a[1] - b[0]) <= tol && Math.abs(a[2] - b[1]) <= tol && Math.abs(a[3] - b[2]) <= tol;
    }

    /** {a,r,g,b} → 可读串（失败信息用）。 */
    private static String hex(int[] c) { return String.format("#%02X%02X%02X", c[1], c[2], c[3]); }

    /**
     * 自检入口：执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        new AstPagination(100, 10, 1).selfCheck();
    }
}
