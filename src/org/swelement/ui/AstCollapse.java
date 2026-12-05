package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 折叠面板 — Element UI Collapse 的 Java 实现。
 * 多个面板，点击标题展开/折叠内容；支持手风琴模式（同时仅一个展开）。
 *
 * 用法：
 *   AstCollapse c = new AstCollapse(true); // 手风琴
 *   c.addItem("标题一", createContentA());
 *   c.addItem("标题二", createContentB());
 *   c.addChangeListener(openIdx -&gt; System.out.println("open=" + java.util.Arrays.toString(openIdx)));  // 弱引用持有：匿名 lambda 需保持外部引用
 *
 * 设计：每个面板标题栏（44px，评审批 D 38→44）+ 内容区。标题栏：白底 + 底部 1px 分隔线，
 * 右侧 ▶/▼ 箭头，展开时旋转 90°（AnimationManager 220ms easeInOut）。
 * 内容区高度动画：折叠 0→contentH（easeInOut），内容 alpha 同步。
 * 手风琴模式：展开某项时自动折叠其他项。
 */
public class AstCollapse extends AstAbstractComponent {
    private final List<CollapseItem> items = new ArrayList<CollapseItem>();
    private boolean accordion;
    private Consumer<int[]> changeListener; // 当前展开项索引数组（legacy 单槽）
    /** A5：展开/折叠变化多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<int[]>> changeListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<int[]>>();

    /**
     * 使用默认模式（非手风琴）构造折叠面板。
     */
    public AstCollapse() { this(false); }

    /**
     * 使用指定模式构造折叠面板。
     *
     * @param accordion true 为手风琴模式（同时只展开一项），false 为普通模式
     */
    public AstCollapse(boolean accordion) {
        this.accordion = accordion;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    /**
     * 设置手风琴模式。
     *
     * @param a true 为手风琴模式，false 为普通模式
     */
    public void setAccordion(boolean a) { this.accordion = a; }

    /**
     * 获取当前是否为手风琴模式。
     *
     * @return true 表示手风琴模式
     */
    public boolean isAccordion() { return accordion; }

    /**
     * 添加折叠项。
     *
     * @param title   标题文字，不能为 null
     * @param content 内容组件，不能为 null
     * @throws IllegalArgumentException 如果 title 或 content 为 null
     */
    public void addItem(String title, JComponent content) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (content == null) throw new IllegalArgumentException("content must not be null");
        CollapseItem item = new CollapseItem(this, items.size(), title, content);
        items.add(item);
        add(item);
        add(Box.createVerticalStrut(0)); // 间距由 item 内分隔线处理
        revalidate(); repaint();
    }

    // ==================== 运行时项变更（W10-T1） ====================

    /**
     * 移除第 idx 个折叠项（W10-T1：私有 items 列表与 UI 面板同步逐项摘除——
     * 不用 removeAll：子组件里还混有 strut，与内部列表对不上）。
     * <p>展开状态挂在项本体上（isOpen 随项走）：删除后其余项的展开语义按新序自然
     * 重映射——原 idx 之后的项 {@code isOpen(newIdx-1)} 语义不变。项内捕获的构造期
     * index 随位移重标定（否则标题点击会 toggle 到错误索引甚至越界）。</p>
     * <p>程序性结构变更，<b>不发</b> change 事件（与 AstSegmented 选中钳制同口径：
     * 监听方按需主动读 {@link #getOpenIndices()} 取新序）。</p>
     *
     * @param idx 折叠项索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public void removeItem(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        CollapseItem it = items.remove(idx);
        // UI 同步：children 为 [item0, strut0, item1, strut1, ...] 交替——按身份摘项与其尾随 strut
        int ci = -1;
        for (int i = 0; i < getComponentCount(); i++) {
            if (getComponent(i) == it) { ci = i; break; }
        }
        if (ci >= 0) {
            remove(ci);                                    // 项面板
            if (ci < getComponentCount()
                    && !(getComponent(ci) instanceof CollapseItem)) {
                remove(ci);                                // 其尾随 strut（addItem 成对添加）
            }
        }
        // 位移重标定：标题点击监听读的是项内 index 字段（事件期取值），删除后必须重排
        for (int i = 0; i < items.size(); i++) items.get(i).index = i;
        revalidate(); repaint();
    }

    /**
     * 清空全部折叠项（W10-T1）：items 与 UI 子组件（项面板 + strut）一并全清；
     * 展开状态随项消失。程序性结构变更，不发 change 事件。
     */
    public void clearItems() {
        items.clear();
        removeAll();   // 本容器 children 只有 addItem 摆入的项与 strut，全清精确
        revalidate(); repaint();
    }

    /**
     * 重测第 idx 项内容首选高（W15-T1，懒加载场景）：内容组件就绪/变化后调用——
     * 内容高 {@code contentH} 在 addItem 时定格，懒加载扩内容后经本口按内容组件
     * 当前首选高重测（与构造同式钳 40px 下限），展开态首选高随之增长，收起态在
     * 下次展开时按新高生效；revalidate + repaint。程序性变更，不发 change 事件
     * （与 removeItem/clearItems 同口径）。
     *
     * @param idx 折叠项索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public void refreshItem(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        CollapseItem it = items.get(idx);
        // 与构造同式：内容首选高钳 40 下限 + 16 上下呼吸（间距审计，构造期同式）
        it.contentH = Math.max(it.content.getPreferredSize().height, 40) + 16;
        revalidate(); repaint();
    }

    /**
     * 展开指定索引的折叠项。手风琴模式下会自动折叠其他项。
     *
     * @param idx 折叠项索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public void expand(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        if (accordion) {
            for (int i = 0; i < items.size(); i++) {
                if (i == idx) items.get(i).setOpen(true);
                else items.get(i).setOpen(false);
            }
        } else {
            items.get(idx).setOpen(true);
        }
        fireChange();
    }

    /**
     * 折叠指定索引的折叠项。
     *
     * @param idx 折叠项索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public void collapse(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        items.get(idx).setOpen(false);
        fireChange();
    }

    /**
     * 切换指定索引折叠项的展开/折叠状态。手风琴模式下展开时会自动折叠其他项。
     *
     * @param idx 折叠项索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public void toggle(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        CollapseItem it = items.get(idx);
        boolean willOpen = !it.isOpen;
        if (accordion && willOpen) {
            for (int i = 0; i < items.size(); i++) {
                if (i == idx) items.get(i).setOpen(true);
                else items.get(i).setOpen(false);
            }
        } else {
            it.setOpen(willOpen);
        }
        fireChange();
    }

    /**
     * 展开全部折叠项（2026-11-06 批三）。手风琴模式下「全部展开」语义不成立
     * （一次只开一个），落为展开首项折叠其余——最接近的语义近似。
     */
    public void expandAll() {
        if (items.isEmpty()) return;
        if (accordion) {
            for (int i = 0; i < items.size(); i++) items.get(i).setOpen(i == 0);
        } else {
            for (CollapseItem it : items) it.setOpen(true);
        }
        fireChange();
    }

    /**
     * 折叠全部折叠项（2026-11-06 批三）。
     */
    public void collapseAll() {
        for (CollapseItem it : items) it.setOpen(false);
        fireChange();
    }

    /**
     * 查询指定索引的折叠项是否处于展开状态。
     *
     * @param idx 折叠项索引
     * @return true 表示展开
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    public boolean isOpen(int idx) {
        if (idx < 0 || idx >= items.size()) throw new IndexOutOfBoundsException("idx " + idx);
        return items.get(idx).isOpen;
    }

    /**
     * 获取折叠项总数。
     *
     * @return 折叠项数量
     */
    /** M3-14 无障碍基础（批四十七回填）：语义名 = 面板标题拼接（数据派生，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size() && i < 3; i++) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(items.get(i).title);   // 内部类私有字段外部类直访
        }
        accessibleContext.setAccessibleName(sb.toString());
        return accessibleContext;
    }

    public int getItemCount() { return items.size(); }

    /**
     * 获取当前所有展开项的索引数组。
     *
     * @return 展开项索引数组，若无展开项则返回空数组
     */
    public int[] getOpenIndices() {
        java.util.List<Integer> open = new java.util.ArrayList<Integer>();
        for (int i = 0; i < items.size(); i++) if (items.get(i).isOpen) open.add(i);
        int[] arr = new int[open.size()];
        for (int i = 0; i < open.size(); i++) arr[i] = open.get(i);
        return arr;
    }

    /** A5：注册展开/折叠变化监听（多播，注册序触发）。null 抛 IAE。 */
    public void addChangeListener(java.util.function.Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /** A5：注销展开/折叠变化监听。null/未注册无操作。 */
    public void removeChangeListener(java.util.function.Consumer<int[]> l) { changeListeners.remove(l); }

    /**
     * 设置展开/折叠状态变化监听器。
     *
     * @param l 监听器，接收当前展开项索引数组，不能为 null
     * @throws IllegalArgumentException 如果 listener 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addChangeListener} /
     *     {@link #removeChangeListener}。
     */
    @Deprecated
    public void setChangeListener(Consumer<int[]> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.changeListener = l;
    }

    /**
     * 触发状态变化事件，通知监听器当前展开项索引（legacy 槽先、A5 多播后）。
     */
    void fireChange() {
        if (changeListener != null) changeListener.accept(getOpenIndices());          // legacy 槽先（原体）
        for (java.util.function.Consumer<int[]> l : changeListeners.snapshot()) l.accept(getOpenIndices());  // A5 多播（每监听独立快照数组）
    }

    // --- CollapseItem ---
    /**
     * 折叠面板的内部项组件，包含标题栏和内容区。
     * 标题栏包含标题文字和右侧箭头图标，点击可切换展开/折叠状态。
     * 内容区高度随动画平滑变化（0 → contentH）。
     * <p>
     * 首选宽度取「标题文字 + 箭头 + 内边距」与内容宽度的较大者，不能返回
     * {@code Short.MAX_VALUE}，否则父级 BoxLayout 会把它当首选宽度撑到 32767 px。
     * 横向允许被父容器拉伸，但纵向上限必须等于当前首选高度，避免收起项被拉伸。
     */
    private static final class CollapseItem extends AstAbstractComponent {
        private final AstCollapse parent;
        /** 当前项在父面板中的索引（W10-T1 去 final：removeItem 后随位移重标定，
         *  标题点击监听在事件期读此字段——构造期捕获会 toggle 到错误索引）。 */
        private int index;
        private final String title;
        private final JComponent content;
        private boolean isOpen;

        private static final int HEADER_H = 44; // 评审批 D：38→44（EP 48，取 44 平衡紧凑密度）
        private int contentH = 100; // 内容首选高度
        private final int prefW;    // 首选宽度：由标题文字与内容算出，绝不用 Short.MAX_VALUE
        private float laidOutProgress = -1f; // 上次已据此布局过的 "open" 进度

        /**
         * 折叠项初始化：注册内容展开（open）与箭头旋转（arrow）两个过渡通道。
         */
        @Override
        protected void initComponent() {
            super.initComponent();
            anim.register("open", theme().getAnimBase(), Easing::easeInOut);
            anim.register("arrow", theme().getAnimBase(), Easing::easeInOut);
        }

        /**
         * 折叠项无独立自检（AstCollapse 类级 selfCheck 覆盖）。
         */
        @Override
        protected void selfCheck() {
            // CollapseItem 的自检由 AstCollapse.selfCheck() 覆盖
        }

        /**
         * 构造折叠项组件。
         *
         * @param parent  父折叠面板
         * @param index   当前项在父面板中的索引
         * @param title   标题文字
         * @param content 内容组件
         */
        CollapseItem(AstCollapse parent, int index, String title, JComponent content) {
            this.parent = parent;
            this.index = index;
            this.title = title;
            this.content = content;
            setLayout(new BorderLayout());
            // 内容高度
            // 2026-11-30 间距审计（用户点名：展开内容文字贴左右缘）：内容区包
            // spaceLg(24) 左右边距 + spaceSm(8) 上下呼吸（左缘对齐标题文字），
            // contentH 同步计入上下呼吸防裁底
            contentH = Math.max(content.getPreferredSize().height, 40) + 16;
            // 标题栏作为 NORTH
            JPanel header = new JPanel(new BorderLayout()) {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    // 标题栏底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
                    g2.setColor(theme().getFillBlank());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    // 底部分隔线（除展开状态顶部有内容外）
                    g2.setColor(theme().getBorderBase());
                    g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                    g2.dispose();
                }
            };
            // 只约束高度（BorderLayout 的 NORTH 取首选高度）；宽度交给父容器决定。
            // 这里**不能**再写 Short.MAX_VALUE —— 它会顺着 BorderLayout 的首选宽度
            // 一路把 CollapseItem / AstCollapse 的首选宽度撑到 32767。
            header.setPreferredSize(new Dimension(0, HEADER_H));
            header.setOpaque(false);
            JLabel lbl = new JLabel(title);
            lbl.setFont(theme().getFontSmall().deriveFont(Font.BOLD)); // S-9 small 14 + 评审批 D：标题 BOLD（EP 14/500）
            lbl.setForeground(theme().getTextPrimary());
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstCollapse header title");
            lbl.setBorder(new EmptyBorder(0, theme().getSpaceLg(), 0, 0)); // 归档：16→spaceMd（spec §9.3）；间距 S2：标题左缘 md=16→lg=24（R5 裁定）
            header.add(lbl, BorderLayout.CENTER);
            // 箭头图标面板（自绘）
            JPanel arrowPanel = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    g2.setColor(theme().getTextRegular());
                    g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int aw = 8, ah = 8;
                    int cx = getWidth() / 2, cy = getHeight() / 2;
                    float angle = (float) (Math.PI / 2 * anim.getProgress("arrow")); // 0→90°
                    // ▶ 形状旋转 angle
                    Path2D p = new Path2D.Float();
                    double s = 4.5;
                    p.moveTo(cx + s, cy);
                    p.lineTo(cx - s, cy - s);
                    p.lineTo(cx - s, cy + s);
                    p.closePath();
                    java.awt.geom.AffineTransform at = java.awt.geom.AffineTransform.getRotateInstance(angle, cx, cy);
                    p.transform(at);
                    g2.fill(p);
                    g2.dispose();
                }
            };
            arrowPanel.setPreferredSize(new Dimension(28, HEADER_H));
            arrowPanel.setOpaque(false);
            arrowPanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            // 整条标题栏（含标题文字与箭头）都要可点击。
            // 注意：Swing **不做鼠标事件冒泡** —— 事件只派给最深的那个组件，点在标题文字上时
            // 命中的是 JLabel 而不是 header，所以监听器必须同时装在 lbl 上，
            // 否则只有箭头（以及标题栏空白处）能点，点文字毫无反应。
            // W10-T1：事件期读**字段**（CollapseItem.this.index）而非构造参数——参数被匿名类
            // 捕获即固化，removeItem 后的重标定将失效（点击会 toggle 到错误索引/越界）。
            MouseAdapter toggle = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { parent.toggle(CollapseItem.this.index); }
            };
            arrowPanel.addMouseListener(toggle);
            header.addMouseListener(toggle);
            lbl.addMouseListener(toggle);
            header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            header.add(arrowPanel, BorderLayout.EAST);
            // 首选宽度：标题（已含左侧 16px 内边距）+ 箭头 28 + 右侧留白 16，再与内容取较大者
            this.prefW = Math.max(lbl.getPreferredSize().width + 44,
                    content.getPreferredSize().width + 48);   // 间距审计：+左右 spaceLg×2
            add(header, BorderLayout.NORTH);
            // 内容区
            JPanel contentWrap = new JPanel(new BorderLayout()) {
                {
                    // 间距审计：左缘对齐标题文字（spaceLg=24），上下 spaceSm(8) 呼吸，右 spaceLg
                    setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceLg(),
                            theme().getSpaceSm(), theme().getSpaceLg()));
                }
                @Override public Dimension getPreferredSize() {
                    int h = Math.round(contentH * anim.getProgress("open"));
                    return new Dimension(0, h); // 宽度交给父容器（避免 Short.MAX_VALUE 污染首选宽度）
                }
                @Override public Dimension getMaximumSize() { return getPreferredSize(); }
                @Override public boolean isOptimizedDrawingEnabled() { return false; }
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = createGraphics(g);
                    float p = anim.getProgress("open");
                    // 内容背景（评审批 D：fillBase 灰补丁→fillBlank 与标题同白底，仅保留 1px 分隔线）
                    g2.setColor(theme().getFillBlank());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    // 内容 alpha
                    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, p))));
                    g2.setColor(theme().getFillBlank());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    // 内容区与标题同白底（fillBlank），与标题栏间 1px 分隔线由标题栏底部承载
                    g2.dispose();
                }
            };
            contentWrap.setOpaque(false);
            contentWrap.add(content, BorderLayout.CENTER);
            add(contentWrap, BorderLayout.CENTER);
        }

        /**
         * 首选高度 = 标题高 + 当前展开进度对应的内容高。
         * <p>
         * 首选宽度取「标题文字 + 箭头 + 内边距」与内容宽度的较大者，**不能**返回
         * {@code Short.MAX_VALUE}：父级 BoxLayout / JScrollPane 会拿它当首选宽度，
         * 把整块撑到 32767 px —— 撑出巨型横向滚动区，并把右侧箭头推到屏幕外。
         */
        @Override public Dimension getPreferredSize() {
            return new Dimension(prefW, HEADER_H + Math.round(contentH * anim.getProgress("open")));
        }

        /**
         * 横向允许被父容器拉伸到任意宽度（撑满），但**纵向上限必须等于当前首选高度**。
         * <p>
         * 否则父级 BoxLayout 会把多余高度按 maximumSize 分配给收起项，把它拉到
         * 「展开态」的高度，BorderLayout 又把 CENTER 撑满 → 收起项内容区高度不为 0，
         * 视觉上就是"默认全部展开"。
         */
        @Override public Dimension getMaximumSize() {
            return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
        }

        /**
         * 展开高度由 "open" 通道驱动，进度每变一次都必须重新布局。
         * <p>
         * 这个钩子要挂在本项上、而不是内容区上：收起时内容区高度为 0、**不会被绘制**，
         * 挂在内容区上会导致「从收起态开始展开」时永远触发不了重新布局（面板展不开）。
         */
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            float p = anim.getProgress("open");
            if (p != laidOutProgress) {
                laidOutProgress = p;
                revalidate();
            }
        }

        /**
         * 设置展开/折叠状态，并驱动相应的动画。
         *
         * @param open true 为展开，false 为折叠
         */
        void setOpen(boolean open) {
            this.isOpen = open;
            anim.go("open", anim.getProgress("open"), open ? 1f : 0f);
            anim.goTo("arrow", open ? 1f : 0f);
        }
    }

    // --- Self-check ---
    /**
     * 自检方法：验证折叠面板的添加、展开、折叠、手风琴模式、监听器、回归测试等功能。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        AstCollapse c0 = new AstCollapse();
        try { c0.addItem(null, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null title"; threw = false;
        try { c0.addItem("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null content"; threw = false;
        try { c0.expand(0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "expand OOB"; threw = false;
        try { c0.collapse(0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "collapse OOB"; threw = false;
        try { c0.toggle(0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "toggle OOB"; threw = false;
        try { c0.isOpen(0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "isOpen OOB"; threw = false;
        try { c0.setChangeListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

        AstCollapse c = new AstCollapse(false);
        c.addItem("面板一", makeContent("内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一"));
        c.addItem("面板二", makeContent("内容二"));
        c.addItem("面板三", makeContent("内容三"));
        assert c.getItemCount() == 3 : "3 items";
        assert !c.isOpen(0) : "0 closed default";
        assert !c.isOpen(1) : "1 closed default";
        assert c.getOpenIndices().length == 0 : "no open default";
        // toggle
        c.toggle(1);
        assert c.isOpen(1) : "1 open after toggle";
        assert !c.isOpen(0) : "0 still closed";
        assert c.getOpenIndices().length == 1 : "1 open";
        assert c.getOpenIndices()[0] == 1 : "open idx 1";
        // toggle again → close
        c.toggle(1);
        assert !c.isOpen(1) : "1 closed after toggle again";
        // expand + accordion off → multiple open
        c.expand(0); c.expand(2);
        assert c.isOpen(0) && c.isOpen(2) : "both open (non-accordion)";
        assert c.getOpenIndices().length == 2 : "2 open";
        // collapse
        c.collapse(0);
        assert !c.isOpen(0) : "0 closed";

        // accordion mode
        AstCollapse ca = new AstCollapse(true);
        ca.addItem("A", makeContent("aaa"));
        ca.addItem("B", makeContent("bbb"));
        ca.addItem("C", makeContent("ccc"));
        ca.expand(0);
        assert ca.isOpen(0) : "A open";
        ca.expand(1); // accordion → A closes
        assert ca.isOpen(1) : "B open";
        assert !ca.isOpen(0) : "A closed (accordion)";
        assert ca.getOpenIndices().length == 1 : "accordion 1 open";

        // listener
        final int[] lastCount = {-1};
        ca.setChangeListener(arr -> lastCount[0] = arr.length);
        ca.toggle(2);
        try { Thread.sleep(50); } catch (Throwable ignore) {}
        assert ca.isOpen(2) : "C open";
        assert !ca.isOpen(1) : "B closed";
        assert lastCount[0] == 1 : "listener fired";

        // ---- A5：监听器多播样板全套（照抄 AstInputNumber 形态，Consumer<int[]>）----
        AstCollapse ca5 = new AstCollapse(false);
        ca5.addItem("甲", new JPanel());
        ca5.addItem("乙", new JPanel());
        final java.util.List<String> a5order = new java.util.ArrayList<String>();
        java.util.function.Consumer<int[]> l1 = arr -> a5order.add("一:" + java.util.Arrays.toString(arr));
        java.util.function.Consumer<int[]> l2 = arr -> a5order.add("二:" + java.util.Arrays.toString(arr));
        ca5.addChangeListener(l1);
        ca5.addChangeListener(l2);
        ca5.expand(0);   // 经 fire 点
        assert a5order.equals(java.util.Arrays.asList("一:[0]", "二:[0]"))
                : "① 双监听注册序触发: " + a5order;
        a5order.clear();
        ca5.removeChangeListener(l1);
        ca5.removeChangeListener(l1);
        ca5.removeChangeListener(null);
        ca5.removeChangeListener(arr -> {});
        ca5.toggle(0);   // 收起 → []
        assert a5order.equals(java.util.Arrays.asList("二:[]"))
                : "③ remove 幂等后仅 l2: " + a5order;
        boolean a5threw = false;
        try { ca5.addChangeListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "④ add(null) 应抛 IAE";
        java.util.function.Consumer<int[]> l3 = arr -> a5order.add("三:" + java.util.Arrays.toString(arr));
        ca5.setChangeListener(l3);
        a5threw = false;
        try { ca5.setChangeListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "⑤ 旧 setter null 仍抛 IAE（原行为原样）";
        a5order.clear();
        ca5.expand(0);   // 再展开 → [0]
        assert a5order.equals(java.util.Arrays.asList("三:[0]", "二:[0]"))
                : "⑤ legacy 先/多播后: " + a5order;

        // 对比度
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "collapse header title on fillBlank");
        // 评审批 D：头高 44。标题 BOLD 改在下方真实窗口里探真实 header 内的 JLabel 字体
        //（旧断言 new JLabel 后再断 bold 属同义反复，验不了真实组件）。
        assert CollapseItem.HEADER_H == 44 : "头高应为 44（评审批 D 38→44）";

        // ===== 回归（2026-09-11）：折叠项必须"真的收起"，且点击标题必须能切换 =====
        // 复现 Demo 的容器嵌套 JScrollPane > root(BoxLayout Y) > 分组(BoxLayout Y) > AstCollapse：
        // 视口明显高于内容时，父级 BoxLayout 会把多余高度分配给子项（最多到 maximumSize）。
        // 若 CollapseItem 的 maximumSize 不随展开状态变化，收起项也会被拉到 38+contentH，
        // 而 BorderLayout 又会把 CENTER 撑满 → 内容区实际高度 50（视觉上像"默认展开"）。
        final AstCollapse[] rc = {null};
        final JFrame[] rf = {null};
        final Throwable[] e2 = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstCollapse cp = new AstCollapse(false);
                    cp.addItem("标题一", makeContent("内容一内容一内容一内容一"));
                    cp.addItem("标题二", makeContent("内容二"));
                    JPanel grp = new JPanel();
                    grp.setLayout(new BoxLayout(grp, BoxLayout.Y_AXIS));
                    grp.setOpaque(false);
                    grp.add(new JLabel("分组"));
                    grp.add(cp);
                    JPanel rt = new JPanel();
                    rt.setLayout(new BoxLayout(rt, BoxLayout.Y_AXIS));
                    rt.setBorder(new EmptyBorder(theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd())); // 归档：14→spaceMd（就近 token +2px，spec §9.3）、16→spaceMd
                    rt.add(grp);
                    JFrame f = new JFrame("AstCollapse 回归");
                    f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    f.setContentPane(new JScrollPane(rt));
                    f.setSize(520, 420);   // 视口远高于内容 → 触发多余高度分配
                    f.setVisible(true);
                    f.validate();
                    rc[0] = cp; rf[0] = f;
                } catch (Throwable t) { e2[0] = t; }
            }});
        } catch (Throwable t) { e2[0] = t; }
        if (e2[0] != null) throw new RuntimeException(e2[0]);
        try { Thread.sleep(400); } catch (Throwable ignore) {}   // 主线程 sleep：让 220ms 动画跑完
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstCollapse cp = rc[0];
                    assert cp.getOpenIndices().length == 0 : "默认应全部收起";
                    CollapseItem it0 = (CollapseItem) cp.getComponents()[0];
                    // BorderLayout 按加入顺序保存：先 add(header, NORTH)，再 add(contentWrap, CENTER)
                    Container hd0 = (Container) it0.getComponents()[0];
                    Container cw0 = (Container) it0.getComponents()[1];
                    assert hd0.getHeight() == CollapseItem.HEADER_H : "标题栏高度应为 " + CollapseItem.HEADER_H;
                    // 评审批 D：标题 BOLD —— 探真实组件字体（真实 header 内的 JLabel，非 new JLabel 同义反复）
                    javax.swing.JLabel realTitle = findHeaderLabel(hd0);
                    assert realTitle != null : "标题栏内应存在标题 JLabel";
                    assert realTitle.getFont().isBold()
                            : "标题字重应为 BOLD（真实组件字体）, got " + realTitle.getFont();
                    assert realTitle.getFont().getSize() == theme().getFontSmall().getSize()
                            : "标题字号应为 small 档（评审批 D EP 14/500）, got " + realTitle.getFont();
                    assert cw0.getHeight() == 0
                            : "收起项的内容区高度必须为 0，实际=" + cw0.getHeight();
                    assert it0.getHeight() == CollapseItem.HEADER_H
                            : "收起项的真实高度必须等于标题高 " + CollapseItem.HEADER_H + "，实际=" + it0.getHeight()
                              + "（被父容器拉伸 → 视觉上像展开）";
                    assert it0.getPreferredSize().width != Short.MAX_VALUE
                            : "首选宽度不得为 Short.MAX_VALUE（会把 JScrollPane 撑到 32767 宽，"
                              + "右侧箭头被推到屏幕外）";
                    assert cp.getPreferredSize().width < 2000
                            : "AstCollapse 首选宽度不应被撑到超大值，实际=" + cp.getPreferredSize().width;

                    // 点击标题文字必须能切换：真实 AWT 把事件派给**最深**组件，
                    // 若最深的 JLabel 没有监听器，点击就完全没反应（Swing 不做事件冒泡）。
                    CollapseItem it1 = (CollapseItem) cp.getComponents()[2];
                    Container hd1 = (Container) it1.getComponents()[0];
                    int cx = 40, cy = hd1.getHeight() / 2;
                    Component hit = SwingUtilities.getDeepestComponentAt(hd1, cx, cy);
                    assert hit != null : "标题栏上应有可命中的组件";
                    Point hp = SwingUtilities.convertPoint(hd1, cx, cy, hit);
                    long now = System.currentTimeMillis();
                    hit.dispatchEvent(new MouseEvent(hit, MouseEvent.MOUSE_PRESSED, now, 0,
                            hp.x, hp.y, 1, false, MouseEvent.BUTTON1));
                    assert cp.isOpen(1)
                            : "点击标题文字应展开该项；事件实际派给了 " + hit.getClass().getName()
                              + "，而它没有处理 → 点击无响应";
                    hit.dispatchEvent(new MouseEvent(hit, MouseEvent.MOUSE_PRESSED, now, 0,
                            hp.x, hp.y, 1, false, MouseEvent.BUTTON1));
                    assert !cp.isOpen(1) : "再次点击标题文字应收起该项";
                } catch (Throwable t) { e2[0] = t; }
            }});
        } catch (Throwable t) { e2[0] = t; }

        // 展开后必须真的长高：验证「高度随 open 通道逐帧重新布局」这条链路没断。
        // （收起时内容区高 0 且不被绘制，所以 revalidate 不能挂在内容区上。）
        try { Thread.sleep(400); } catch (Throwable ignore) {}
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try { rc[0].expand(1); } catch (Throwable t) { e2[0] = t; }
            }});
        } catch (Throwable t) { e2[0] = t; }
        try { Thread.sleep(400); } catch (Throwable ignore) {}
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstCollapse cp = rc[0];
                    CollapseItem it1 = (CollapseItem) cp.getComponents()[2];
                    Container cw1 = (Container) it1.getComponents()[1];
                    assert it1.getHeight() > CollapseItem.HEADER_H + 20
                            : "展开后该项必须长高，实际高度=" + it1.getHeight()
                              + "（说明高度没有跟随 open 通道重新布局）";
                    assert cw1.getHeight() > 20 : "展开后内容区应有高度，实际=" + cw1.getHeight();
                    cp.collapse(1);   // 收起，别留下动画在跑
                } catch (Throwable t) { e2[0] = t; }
            }});
        } catch (Throwable t) { e2[0] = t; }

        // 无论断言成败都必须 dispose：留下可见窗口会让 AWT 事件线程（非 daemon）一直存活，
        // selfCheck 就永不退出（批量自检表现为超时挂死），断言失败的原因反而看不到。
        try { Thread.sleep(400); } catch (Throwable ignore) {}
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (rf[0] != null) rf[0].dispose();
            }});
        } catch (Throwable t) { if (e2[0] == null) e2[0] = t; }
        if (e2[0] != null) throw new RuntimeException(e2[0]);

        // Paint test on EDT
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Collapse SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            try {
                AstCollapse cp = new AstCollapse(true);
                cp.addItem("面板一", makeContent("内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一内容一"));
                cp.addItem("面板二", makeContent("内容二"));
                jf.getContentPane().setLayout(new BorderLayout());
                jf.getContentPane().add(cp, BorderLayout.NORTH);
                jf.pack();
                cp.expand(0);
                try { Thread.sleep(60); } catch (Throwable ignore) {}
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(Color.WHITE); gg.fillRect(0, 0, 300, 200);
                try { cp.paint(gg); } finally { gg.dispose(); }
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- dark 白底回归：标题栏底 token 化后，深色主题下标题栏底像素应为 fillBlank ----
        // （标题栏底曾硬编码 Color.WHITE，dark 下白底浅字；离屏绘制统计 → finally 恢复主题）
        String savedColTheme = theme().getName();
        final Throwable[] colDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    assertContrast(theme().getTextPrimary(), dfb, "AstCollapse header title (" + dark + ")");
                    AstCollapse dcp = new AstCollapse(true);
                    dcp.addItem("面板一", makeContent("内容一"));
                    JFrame djf = new JFrame();
                    djf.getContentPane().setLayout(new BorderLayout());
                    djf.getContentPane().add(dcp, BorderLayout.NORTH);
                    djf.pack();
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            Math.max(1, dcp.getWidth()), Math.max(1, dcp.getHeight()),
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dcp.paint(dgg); } finally { dgg.dispose(); }
                    djf.dispose();
                    // 标题栏左缘 0..8px 为留白：逐行采样应 == fillBlank。
                    // 首行为容器顶边、末两行为标题栏 1px 分隔线（borderBase 边框墨，非白底回归对象）。
                    int fbCount = 0, sampled = 0;
                    for (int y = 1; y < Math.min(CollapseItem.HEADER_H - 2, dimg.getHeight()); y++) {
                        for (int x = 0; x < 8 && x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            sampled++;
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (dS <= 6) fbCount++;
                        }
                    }
                    assert sampled > 0 && fbCount == sampled
                            : dark + " 标题栏左缘应为 fillBlank, fbCount=" + fbCount + "/" + sampled;
                }
            } catch (Throwable t) { colDarkErr[0] = t; }
        }}); } catch (Throwable t) { colDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedColTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedColTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (colDarkErr[0] != null) throw new RuntimeException(colDarkErr[0]);
        assert savedColTheme.equals(theme().getName()) : "Collapse dark 分支后主题现场应恢复";

                // 批三：expandAll / collapseAll（accordion 近似=开首项）
        {
            AstCollapse cb2 = new AstCollapse(false);
            cb2.addItem("A", new javax.swing.JPanel());
            cb2.addItem("B", new javax.swing.JPanel());
            cb2.expandAll();
            assert cb2.isOpen(0) && cb2.isOpen(1) : "expandAll 后全开";
            cb2.collapseAll();
            assert !cb2.isOpen(0) && !cb2.isOpen(1) : "collapseAll 后全关";
            AstCollapse ac2 = new AstCollapse(true);
            ac2.addItem("A", new javax.swing.JPanel());
            ac2.addItem("B", new javax.swing.JPanel());
            ac2.expandAll();
            assert ac2.isOpen(0) && !ac2.isOpen(1) : "accordion expandAll=开首项";
        }

        // ---- W10-T1：removeItem / clearItems + 展开索引重映射 ----
        {
            AstCollapse cr = new AstCollapse(false);
            cr.addItem("一", makeContent("内容一"));
            cr.addItem("二", makeContent("内容二"));
            cr.addItem("三", makeContent("内容三"));
            assert cr.getComponentCount() == 6 : "钉前提：3 项×(面板+strut)=6, got " + cr.getComponentCount();
            cr.expand(2);
            assert cr.isOpen(2) : "钉前提：index 2 展开";
            // removeItem(0)：计数减 + 对应面板从 UI 消失（逐面板摘除，strut 同步）
            cr.removeItem(0);
            assert cr.getItemCount() == 2 : "removeItem(0) 后应剩 2, got " + cr.getItemCount();
            assert cr.getComponentCount() == 4
                    : "项面板与其 strut 应同步摘除, got " + cr.getComponentCount();
            // 展开索引重映射：原展开 index 2 删 index 0 后 isOpen(1)==true
            assert cr.isOpen(1) : "删 0 后原展开 2 应重映射为 isOpen(1)";
            assert !cr.isOpen(0) : "新 index 0（原「二」）保持收起";
            // 点击重映射（真实标题点击 → toggle 走重映射后的索引；变异锚点：删重映射时
            // 「三」内部残留构造期 index=2 → toggle(2) 越界抛）
            CollapseItem third = (CollapseItem) cr.getComponent(2);   // 新 index 1 = 「三」
            Container hd3 = (Container) third.getComponents()[0];
            javax.swing.JLabel lbl3 = findHeaderLabel(hd3);
            assert lbl3 != null : "「三」标题栏内应存在标题 JLabel";
            Throwable clickErr = null;
            try {
                lbl3.dispatchEvent(new java.awt.event.MouseEvent(lbl3, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 5, 5, 1, false, java.awt.event.MouseEvent.BUTTON1));
            } catch (Throwable t) { clickErr = t; }
            assert clickErr == null : "重映射后点击标题不应抛（索引重映射失效）: " + clickErr;
            assert !cr.isOpen(1) : "点击「三」应切其自身（toggle 走对项）";
            assert !cr.isOpen(0) : "「二」不受牵连";
            // 越界 IOOBE
            boolean crThrew = false;
            try { cr.removeItem(9); } catch (IndexOutOfBoundsException e) { crThrew = true; }
            assert crThrew : "removeItem 越界应 IOOBE";
            // clearItems：空 + UI 全清
            cr.clearItems();
            assert cr.getItemCount() == 0 && cr.getComponentCount() == 0
                    : "clearItems 后应空, count=" + cr.getItemCount() + " comps=" + cr.getComponentCount();
            assert cr.getOpenIndices().length == 0 : "clearItems 后无展开";
        }

        // ---- W15-T1：refreshItem 内容高度重测（懒加载场景） ----
        // 断言口径（JDK8 源级核查，2026-11-17）：容器级 preferred 走 BoxLayout 的
        // SizeRequirements 缓存（preferredLayoutSize→checkRequests），缓存仅经
        // invalidateLayout 清除——而 invalidateIfValid 对从未 validate 的离屏组件
        // no-op（peerless 链断），故离屏钉在「项自身 preferred」（新鲜计算无缓存）
        // 上断；attached 真实场景 invalidateIfValid 链成立（regression 块真窗已证
        // expand 布局链），容器级行为随之成立，不在此重复真窗钉。
        {
            // contentH 构造期定格：懒加载内容就绪（首选高变化）后须显式 refreshItem 才生效
            javax.swing.JPanel lazy = new javax.swing.JPanel();
            lazy.setPreferredSize(new Dimension(200, 40));
            AstCollapse cl = new AstCollapse(false);
            cl.addItem("懒加载", lazy);
            assert cl.getItemCount() == 1 : "钉前提：1 项";
            CollapseItem w15item = (CollapseItem) cl.getComponent(0);   // [item, strut] 交替
            boolean animPrevW15 = org.swelement.core.Animator.isAnimationsEnabled();
            org.swelement.core.Animator.setAnimationsEnabled(false);   // expand/collapse 同步落终值（确定性断言）
            try {
                cl.expand(0);
                int hOpenBefore = w15item.getPreferredSize().height;
                assert hOpenBefore == CollapseItem.HEADER_H + 40 + 16
                        : "钉前提：展开态 = 头高+40+16（上下 spaceSm 呼吸）, got " + hOpenBefore;
                // 懒加载内容就绪：内容首选高 40 → 180
                lazy.setPreferredSize(new Dimension(200, 180));
                int hStale = w15item.getPreferredSize().height;
                assert hStale == hOpenBefore
                        : "refreshItem 前应保持旧测高（contentH 构造期定格）, got " + hStale
                          + " expect " + hOpenBefore;
                cl.refreshItem(0);
                int hAfter = w15item.getPreferredSize().height;
                assert hAfter == hOpenBefore + (180 - 40)
                        : "refreshItem 后首选高应按新内容高重测, got " + hAfter
                          + " expect " + (hOpenBefore + 140);
                // 收起态重测：下次展开按新内容高生效
                cl.collapse(0);
                lazy.setPreferredSize(new Dimension(200, 260));
                cl.refreshItem(0);
                cl.expand(0);
                assert w15item.getPreferredSize().height == CollapseItem.HEADER_H + 260 + 16
                        : "收起态重测后再展开应按 260 生效, got " + w15item.getPreferredSize().height;
                // 40px 下限钳（与构造同式）：内容首选高 10 → 钳 40
                lazy.setPreferredSize(new Dimension(200, 10));
                cl.refreshItem(0);
                assert w15item.getPreferredSize().height == CollapseItem.HEADER_H + 40 + 16
                        : "refreshItem 应与构造同式钳 40 下限 + 16 呼吸, got " + w15item.getPreferredSize().height;
                cl.collapse(0);
                // 越界 IOOBE
                boolean clThrew = false;
                try { cl.refreshItem(9); } catch (IndexOutOfBoundsException e) { clThrew = true; }
                assert clThrew : "refreshItem 越界应 IOOBE";
                clThrew = false;
                try { cl.refreshItem(-1); } catch (IndexOutOfBoundsException e) { clThrew = true; }
                assert clThrew : "refreshItem 负索引应 IOOBE";
            } finally {
                org.swelement.core.Animator.setAnimationsEnabled(animPrevW15);
            }
        }

System.out.println("AstCollapse self-check OK");
    }

    /**
     * 创建测试用的内容组件。
     *
     * @param text 显示的文字
     * @return 包装了文字的 JLabel 组件
     */
    private JComponent makeContent(String text) {
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontSmall()); // S-9：折叠内容为正文行文字 → small 档 14
        l.setBorder(new EmptyBorder(theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd(), theme().getSpaceMd())); // 归档：16→spaceMd（spec §9.3）
        return l;
    }

    /**
     * 在标题栏容器内查找标题 JLabel（自检辅助：探真实组件字体用；
     * 标题栏内仅标题 JLabel 与自绘箭头 JPanel，按类型过滤即得）。
     *
     * @param header 标题栏容器
     * @return 标题 JLabel，不存在时返回 null
     */
    private static javax.swing.JLabel findHeaderLabel(Container header) {
        for (Component c : header.getComponents()) {
            if (c instanceof javax.swing.JLabel) return (javax.swing.JLabel) c;
        }
        return null;
    }

    /**
     * 程序入口：运行自检方法。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstCollapse().selfCheck();
    }
}
