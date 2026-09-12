package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    /** 按钮宽高 / 字号随档位。 */
    private static final int[] TIER_BTN_H = {32, 28, 24};
    private static final int[] TIER_BTN_W = {32, 28, 24};
    private static final float[] TIER_FONT = {14f, 12f, 12f};
    private int tier = SIZE_DEFAULT;

    private int total, pageSize = 10, current = 1;
    private final List<IntConsumer> listeners = new ArrayList<>();
    private final javax.swing.event.EventListenerList swingListeners = new javax.swing.event.EventListenerList();
    private final JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
    private final JTextField jumper = new JTextField(3);

    /**
     * 默认构造器。
     * <p>使用默认 total=0、pageSize=10、current=1 初始化，需在后续调用 setTotal 等方法设置有效值。</p>
     */
    public AstPagination() {
        setLayout(new BorderLayout());
        row.setOpaque(false);
        add(row, BorderLayout.CENTER);
        jumper.setFont(theme().getFontBase().deriveFont(TIER_FONT[tier]));
        jumper.setBorder(new EmptyBorder(2, 4, 2, 4));
        jumper.addActionListener(this::onJump);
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
        jumper.setFont(theme().getFontBase().deriveFont(TIER_FONT[tier]));
        rebuild();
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
     * 设置每页条数并重新构建分页 UI。
     *
     * @param s 每页条数（自动修正为 ≥1）
     */
    public void setPageSize(int s) { pageSize = Math.max(1, s); rebuild(); }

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
        for (IntConsumer l : listeners) l.accept(current);
        ChangeListener[] ls = swingListeners.getListeners(ChangeListener.class);
        if (ls.length > 0) {
            javax.swing.event.ChangeEvent ev = new javax.swing.event.ChangeEvent(this);
            for (ChangeListener l : ls) l.stateChanged(ev);
        }
    }

    /**
     * 添加页码变更监听器（函数式接口）。
     * <p>当当前页码变化时，回调将接收新的页码值。</p>
     *
     * @param l 监听器，接收页码 int 值
     */
    public void addPageChangeListener(IntConsumer l) { listeners.add(l); }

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

    /**
     * 重新构建分页 UI 组件树。
     * <p>包括：上一页按钮、页码按钮（含省略号）、下一页按钮、总条数提示、跳页输入框。</p>
     */
    private void rebuild() {
        row.removeAll();
        row.add(new PageButton("\u2039", current > 1 ? current - 1 : -1));     // ‹
        for (int p : pageWindow(current, pages())) {
            if (p == -1) {
                JLabel dots = new JLabel("…");
                dots.setForeground(new Color(0x909399));
                row.add(dots);
            } else {
                row.add(new PageButton(String.valueOf(p), p));
            }
        }
        row.add(new PageButton("\u203a", current < pages() ? current + 1 : -1)); // ›
        row.add(new JLabel("共 " + total + " 条"));
        JLabel go = new JLabel("前往");
        go.setForeground(new Color(0x606266));
        row.add(go);
        row.add(jumper);
        JLabel page = new JLabel("页");
        page.setForeground(new Color(0x606266));
        row.add(page);
        row.revalidate();
        row.repaint();
    }

    /**
     * 分页按钮内部类，继承自 AstInteractiveComponent。
     * <p>支持 hover 渐变背景、当前页高亮、禁用状态（prev/next 不可用）。</p>
     */
    private class PageButton extends AstInteractiveComponent {
        private final int page;
        private final String text;

        /**
         * 创建分页按钮。
         *
         * @param text 按钮显示文本
         * @param page 目标页码，≤0 表示禁用按钮（如 prev/next 在首尾页）
         */
        PageButton(String text, int page) {
            this.text = text;
            this.page = page;
            setPreferredSize(new Dimension(page > 0 ? TIER_BTN_W[tier] : TIER_BTN_W[tier] - 4, TIER_BTN_H[tier]));
            setFont(theme().getFontBase().deriveFont(TIER_FONT[tier]));
            if (page > 0) {
                addMouseListener(new MouseAdapter() {
                    public void mousePressed(MouseEvent e) { if (!isEnabled()) return; setCurrentPage(page); }
                });
            }
        }

        @Override
        protected boolean isToggleMode() { return false; }

        @Override
        protected void selfCheck() {}

        /** 自定义绘制：hover 渐变背景 + 当前页高亮 + 居中文字。 */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float hover = hoverProgress();
            boolean active = page == current && page > 0;
            if (active || hover > 0) {
                g2.setColor(active ? theme().getPrimary() : lerp(Color.WHITE, new Color(0xF5F7FA), hover));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4);
            }
            g2.setFont(theme().getFontBase().deriveFont(TIER_FONT[tier]));
            g2.setColor(active ? Color.WHITE : (page > 0 ? new Color(0x606266) : new Color(0xC0C4CC)));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2f, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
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

    @Override
    protected void selfCheck() {
        assert pageWindow(1, 10).equals(java.util.Arrays.asList(1, 2, 3, -1, 10));
        assert pageWindow(5, 10).equals(java.util.Arrays.asList(1, -1, 3, 4, 5, 6, 7, -1, 10));
        assert pageWindow(9, 10).equals(java.util.Arrays.asList(1, -1, 7, 8, 9, 10));
        assert pageWindow(1, 1).equals(java.util.Arrays.asList(1));
        assert pageWindow(1, 3).equals(java.util.Arrays.asList(1, 2, 3));

        // --- 尺寸档位：分页按钮高度与跳页框字体随档位联动（32/28/24） ---
        AstPagination pg = new AstPagination(100, 10, 1);
        assert pg.getSizeTier() == SIZE_DEFAULT : "default tier";
        assert firstPageButton(pg).getPreferredSize().height == 28
            : "default btn h=" + firstPageButton(pg).getPreferredSize().height;
        pg.setSize(SIZE_LARGE);
        assert pg.jumper.getFont().getSize2D() == 14f : "large jumper font=" + pg.jumper.getFont().getSize2D();
        assert firstPageButton(pg).getPreferredSize().height == 32
            : "large btn h=" + firstPageButton(pg).getPreferredSize().height;
        pg.setSize(SIZE_SMALL);
        assert pg.jumper.getFont().getSize2D() == 12f : "small jumper font=" + pg.jumper.getFont().getSize2D();
        assert firstPageButton(pg).getPreferredSize().height == 24
            : "small btn h=" + firstPageButton(pg).getPreferredSize().height;
        boolean threw = false;
        try { pg.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "invalid tier must throw";

        // 对比度
        assertContrast(new Color(0x606266), Color.WHITE, "pagination btn text on white");

        System.out.println("AstPagination self-check OK");
    }

    private static PageButton firstPageButton(AstPagination pg) {
        for (Component c : pg.row.getComponents()) {
            if (c instanceof PageButton) return (PageButton) c;
        }
        throw new AssertionError("no PageButton found");
    }

    public static void main(String[] args) {
        new AstPagination(100, 10, 1).selfCheck();
    }
}
