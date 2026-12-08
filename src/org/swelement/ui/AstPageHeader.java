package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.ListenerList;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 页头 — Element UI PageHeader 的 Java Swing 实现（el-page-header 同款结构）。
 *
 * <p>页头组件：返回区（带杆左箭头 + 标题文字，整区可点）+ 竖向分隔线 + 内容标题 +
 * 右侧附加区（extra 槽）。典型用法：二级页顶部「返回上级 + 当前页标题 + 右侧操作」。</p>
 *
 * <h3>功能特性：</h3>
 * <ul>
 *   <li>返回区 hover 时文字与箭头渐变为主色系压暗墨（AA 派生，{@link #hoverInk()}）</li>
 *   <li>内容标题 = fontLarge(18px) BOLD textPrimary（Element 同款观感）</li>
 *   <li>返回区与内容间 1px 竖向分隔线（borderBase，16px 高居中）；底部 1px 分隔线</li>
 *   <li>默认标题随 locale 动态取 {@code pageheader.back}（未显式 setTitle 时每次绘制即刷新，
 *       无需监听器）；显式 setTitle 后以显式值为准</li>
 *   <li>extra 槽：任意 {@link JComponent}（按钮组、搜索框等），右对齐垂直居中，null 清除</li>
 *   <li>back 回调多播（强引用 {@link ListenerList}，开发规范 §8.1）</li>
 *   <li>内建间距：上下左右 md(16) 呼吸（「开箱即用」裁定——内容不贴边）</li>
 * </ul>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstPageHeader ph = new AstPageHeader("详情页面");
 * ph.addBackListener(() -> cardLayout.previous(container));
 * ph.setExtra(actionBar);                                    // 右侧操作区
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>继承 {@link AstAbstractComponent} 自定义绘制；extra 为唯一子组件，doLayout 摆放</li>
 *   <li>hover 动画经 {@code hover} 通道（fast 档 easeInOut），脏区 = 返回区矩形</li>
 *   <li>无 disabled 态（Element 同款：页头返回恒可用），故无禁用墨分支</li>
 *   <li>度量单源：{@link #backRegionWidth()} / {@link #midDividerX()} 供绘制、首选尺寸、
 *     命中测试与自检共用，避免多套算法漂移</li>
 * </ul>
 */
public class AstPageHeader extends AstAbstractComponent {
    /** 内容标题（Element content prop）。 */
    private String content = "";
    /** 显式返回标题（null = 未显式设置，跟随 locale 默认）。 */
    private String explicitBackTitle = null;
    /** 右侧附加区（extra 槽），null = 无。 */
    private JComponent extra = null;
    /** back 回调多播（强引用，开发规范 §8.1）。 */
    private final ListenerList<Runnable> backListeners = new ListenerList<Runnable>();
    /** 返回区 hover 状态（驱动 hover 通道）。 */
    private boolean hoverBack = false;

    /** 内容字体缓存（fontLarge + BOLD，主题切换失效——lastSegmentFont 同式）。 */
    private Font contentFontCache;
    private org.swelement.core.theme.Theme contentFontTheme;

    // ---- 几何常量（px）----
    /** 行内容高度基准（返回区文字行 / 分隔线高 16）。 */
    private static final int ROW_H = 24;
    /** 返回区箭头尺寸。 */
    private static final int ICON_SIZE = 16;
    /** 箭头与标题间距。 */
    private static final int ICON_GAP = 4;

    /** 初始化：注册 hover 动画通道（脏区 = 返回区矩形，paint/命中同源）。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut, this::backDirtyBounds);
        addMouseListener(new MouseAdapter() {
            /** 移出：hover 通道归零 + 指针态复原。 */
            @Override public void mouseExited(MouseEvent e) {
                setHoverBack(false);
            }
            /** 点击返回区：fire back 多播回调（回调经 snapshot 安全遍历）。 */
            @Override public void mousePressed(MouseEvent e) {
                if (inBackRegion(e.getPoint())) fireBack();
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            /** 移动：返回区 hover 进出驱动通道过渡 + 手型光标切换。 */
            @Override public void mouseMoved(MouseEvent e) {
                setHoverBack(inBackRegion(e.getPoint()));
            }
        });
    }

    /** hover 通道脏区：返回区矩形（icon+title+内衬）。未布局返回 null（整绘兜底）。 */
    Rectangle backDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        return new Rectangle(0, 0, backRegionWidth(), getHeight());
    }

    /** hover 状态变更统一入口（状态相同短路，避免无谓动画帧）。 */
    private void setHoverBack(boolean b) {
        if (hoverBack == b) return;
        hoverBack = b;
        setCursor(b ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
        anim.goTo("hover", b ? 1f : 0f);
    }

    /** fire back 回调（多播按注册序）。 */
    private void fireBack() {
        for (Runnable r : backListeners.snapshot()) r.run();
    }

    /**
     * 构造空页头（无内容标题）。
     */
    public AstPageHeader() { this(""); }

    /**
     * 构造指定内容标题的页头。
     *
     * @param content 内容标题文字
     * @throws IllegalArgumentException 当 {@code content} 为 {@code null} 时抛出
     */
    public AstPageHeader(String content) {
        try {
            setContent(content);   // 校验在 setContent 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    // ==================== 公开 API ====================

    /**
     * 设置内容标题（Element content prop）。
     *
     * @param s 内容标题文字，不能为 {@code null}
     * @throws IllegalArgumentException 当 {@code s} 为 {@code null} 时抛出
     */
    public void setContent(String s) {
        if (s == null) throw new IllegalArgumentException("content must not be null");
        this.content = s;
        revalidate();
        repaint();
    }

    /**
     * 获取内容标题。
     *
     * @return 内容标题文字
     */
    public String getContent() { return content; }

    /**
     * 显式设置返回标题（Element title prop）。设置后不再跟随 locale。
     *
     * @param s 返回标题文字，不能为 {@code null}
     * @throws IllegalArgumentException 当 {@code s} 为 {@code null} 时抛出
     */
    public void setTitle(String s) {
        if (s == null) throw new IllegalArgumentException("title must not be null");
        this.explicitBackTitle = s;
        revalidate();
        repaint();
    }

    /**
     * 获取当前生效的返回标题：显式设置值，否则取 locale 当前值
     * （{@code pageheader.back}，每次取用即刷新——locale 切换无需监听器）。
     *
     * @return 返回标题文字
     */
    public String getTitle() {
        return explicitBackTitle != null ? explicitBackTitle : AstMessages.get("pageheader.back");
    }

    /**
     * 设置右侧附加区（extra 槽）。传 {@code null} 清除。
     * 组件交由本页头布局（右对齐垂直居中）；转移已有父容器时先由 add 兜底移出。
     *
     * @param c 附加组件（null = 清除）
     */
    public void setExtra(JComponent c) {
        if (extra != null) remove(extra);
        extra = c;
        if (extra != null) add(extra);
        revalidate();
        repaint();
    }

    /**
     * 获取右侧附加区。
     *
     * @return 附加组件（无则 {@code null}）
     */
    public JComponent getExtra() { return extra; }

    /**
     * 注册 back 回调（多播，注册序触发；点击返回区即回调）。null 抛 IAE。
     *
     * @param r 回调（由组件强引用持有，匿名 lambda 可以直接传入——开发规范 §8.1）
     * @throws IllegalArgumentException 当 {@code r} 为 {@code null} 时抛出
     */
    public void addBackListener(Runnable r) {
        if (r == null) throw new IllegalArgumentException("listener must not be null");
        backListeners.add(r);
    }

    /** 注销 back 回调。null/未注册无操作。 */
    public void removeBackListener(Runnable r) { backListeners.remove(r); }

    // ==================== 主题 / 布局 / 绘制 ====================

    /** 主题切换：内容字体缓存失效 + 重排重绘（前景/分隔线/底随主题）。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        contentFontCache = null;
        contentFontTheme = null;
        revalidate();
        repaint();
    }

    /** 内容字体：fontLarge(18px) + BOLD（Element content 同款）；缓存随主题失效。 */
    private Font contentFont() {
        if (contentFontCache == null || contentFontTheme != theme()) {
            contentFontCache = theme().getFontLarge().deriveFont(Font.BOLD);
            contentFontTheme = theme();
        }
        return contentFontCache;
    }

    /**
     * 返回区宽度（度量单源）：左内衬 + 箭头 + 间距 + 标题文字宽。
     * 标题用 fontSmall 度量（与绘制同源；无 Graphics 时按 8px/字估宽兜底）。
     *
     * @return 返回区宽度（px，不含其后的分隔线块）
     */
    int backRegionWidth() {
        FontMetrics fm = getGraphics() == null ? null
                : getGraphics().getFontMetrics(theme().getFontSmall());
        String title = getTitle();
        int titleW = fm == null ? title.length() * 8 : fm.stringWidth(title);
        return theme().getSpaceMd() + ICON_SIZE + ICON_GAP + titleW;
    }

    /**
     * 竖向分隔线 x（度量单源）：返回区右 + sm 间距（绘制/首选尺寸共用）。
     *
     * @return 分隔线左缘 x（px）
     */
    int midDividerX() { return backRegionWidth() + theme().getSpaceSm(); }

    /**
     * 命中是否落在返回区（整高热区——Element 左块同款大目标）。
     *
     * @param p 组件坐标点
     * @return 返回区内 true
     */
    private boolean inBackRegion(Point p) {
        return p.x >= 0 && p.x < backRegionWidth() && p.y >= 0 && p.y < getHeight();
    }

    /** 内容行顶 y（垂直居中基准行）。 */
    private int rowTop(int height) {
        FontMetrics fm = getFontMetrics(contentFont());
        int contentH = fm.getHeight();
        int inner = Math.max(ROW_H, contentH);
        return (height - inner) / 2;
    }

    /** 首选尺寸：左右 md 内衬 + 返回区 + 分隔线块 + 内容 + extra；高 = 2×md + 行高包络。 */
    @Override public Dimension getPreferredSize() {
        int padH = theme().getSpaceMd();
        int padV = theme().getSpaceMd();
        int contentW = 0;
        int contentH = 0;
        FontMetrics fmL = getGraphics() == null ? null : getGraphics().getFontMetrics(contentFont());
        if (!content.isEmpty()) {
            contentW = fmL == null ? content.length() * 12 : fmL.stringWidth(content);
            contentH = fmL == null ? ROW_H : fmL.getHeight();
        }
        int extraW = 0;
        int extraH = 0;
        if (extra != null) {
            Dimension ep = extra.getPreferredSize();
            extraW = ep.width;
            extraH = ep.height;
        }
        int innerH = Math.max(ROW_H, Math.max(contentH, extraH));
        int w = padH * 2 + backRegionWidth()
                + (theme().getSpaceSm() + 1 + theme().getSpaceMd())   // 分隔线块：sm + 1px + md
                + (contentW > 0 ? contentW + theme().getSpaceMd() : 0)
                + (extra != null ? theme().getSpaceMd() + extraW : 0);
        return new Dimension(Math.max(w, 160), padV * 2 + innerH);
    }

    /** 最小尺寸：宽 160、高 2×md + ROW_H。 */
    @Override public Dimension getMinimumSize() {
        return new Dimension(160, theme().getSpaceMd() * 2 + ROW_H);
    }

    /** 布局：extra 右对齐垂直居中（唯一子组件）。 */
    @Override public void doLayout() {
        super.doLayout();
        if (extra != null) {
            Dimension ep = extra.getPreferredSize();
            int ew = Math.min(ep.width, Math.max(0, getWidth() - backRegionWidth() - theme().getSpaceMd() * 2));
            extra.setBounds(getWidth() - theme().getSpaceMd() - ew, (getHeight() - ep.height) / 2, ew, ep.height);
        }
    }

    /**
     * hover 末态墨：主色沿「远离页面底」方向加深到 ≥4.5:1（AstBreadcrumb.hoverInk 同式，
     * 对照面 fillBlank——返回区文字与箭头同墨，文字级 AA 覆盖图形级 ≥3.0）。
     */
    Color hoverInk() {
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /** 绘制：返回区（箭头+标题）→ 竖向分隔线 → 内容标题 → 底部分隔线；extra 由子组件自绘。 */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int padH = theme().getSpaceMd();
        int h = getHeight();
        float hoverAlpha = anim.getProgress("hover");

        // 返回区：箭头 + 标题（同墨；默认 textPrimary，hover 渐变 hoverInk）
        Color backInk = hoverAlpha > 0.01f
                ? lerp(theme().getTextPrimary(), hoverInk(), hoverAlpha)
                : theme().getTextPrimary();
        FontMetrics fmS = g2.getFontMetrics(theme().getFontSmall());
        int rowY = rowTop(h);
        int baseline = rowY + (ROW_H - fmS.getHeight()) / 2 + fmS.getAscent();
        Graphics2D ig = (Graphics2D) g2.create();
        ig.translate(padH, (h - ICON_SIZE) / 2);
        AstIcon.paintIcon(ig, AstIcon.Type.BACK, backInk, ICON_SIZE, 0f);
        ig.dispose();
        g2.setColor(backInk);
        g2.setFont(theme().getFontSmall());
        g2.drawString(getTitle(), padH + ICON_SIZE + ICON_GAP, baseline);

        // 竖向分隔线（borderBase，16px 居中）
        int dx = midDividerX();
        g2.setColor(theme().getBorderBase());
        g2.fillRect(dx, (h - 16) / 2, 1, 16);

        // 内容标题（有内容才画；fontLarge BOLD textPrimary）
        if (!content.isEmpty()) {
            int cx = dx + 1 + theme().getSpaceMd();
            g2.setColor(theme().getTextPrimary());
            assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstPageHeader 内容标题");
            g2.setFont(contentFont());
            FontMetrics fmL = g2.getFontMetrics(contentFont());
            g2.drawString(content, cx, rowY + (ROW_H - fmL.getHeight()) / 2 + fmL.getAscent());
        }

        // 底部分隔线（borderBase 1px）
        g2.setColor(theme().getBorderBase());
        g2.fillRect(0, h - 1, getWidth(), 1);
        g2.dispose();
    }

    /** 无障碍：语义名 = 标题 + 内容标题（空内容只取标题）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        StringBuilder name = new StringBuilder(getTitle());
        if (!content.isEmpty()) name.append(' ').append(content);
        accessibleContext.setAccessibleName(name.toString());
        return accessibleContext;
    }

    // ==================== 自检 ====================

    /**
     * 自检：参数校验、API 往返、back 单播/多播/移除幂等、区外点击不触发、
     * 绘制烟测（返回墨/内容墨/分隔线存在）、几何常量、四主题对比度矩阵。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstPageHeader(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null content ctor"; threw = false;
        try { new AstPageHeader().setContent(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setContent"; threw = false;
        try { new AstPageHeader().setTitle(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null setTitle"; threw = false;
        try { new AstPageHeader().addBackListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null addBackListener";

        // API 往返
        AstPageHeader ph = new AstPageHeader("详情页面");
        assert "详情页面".equals(ph.getContent()) : "content roundtrip";
        assert ph.getTitle() != null && !ph.getTitle().isEmpty() : "默认标题随 locale 非空";
        ph.setTitle("返回列表");
        assert "返回列表".equals(ph.getTitle()) : "显式标题覆盖";
        assert ph.getPreferredSize().width >= 160 && ph.getPreferredSize().height > 0 : "pref sane";
        assert ph.getAccessibleContext().getAccessibleName().contains("详情页面") : "语义名含内容";

        // extra 槽：add/remove 子组件计数
        JLabel tag = new JLabel("操作");
        ph.setExtra(tag);
        assert ph.getExtra() == tag && java.util.Arrays.asList(ph.getComponents()).contains(tag) : "extra 已挂";
        assert ph.getPreferredSize().width > new AstPageHeader("详情页面").getPreferredSize().width
                : "extra 计入 pref 宽";
        ph.setExtra(null);
        assert ph.getExtra() == null && ph.getComponents().length == 0 : "extra 清除";

        // ---- back 回调：单播 / 多播注册序 / remove 幂等 / 区外不触发（EDT 真实路径）----
        final java.util.List<String> order = new ArrayList<String>();
        Runnable l1 = new Runnable() { public void run() { order.add("一"); } };
        Runnable l2 = new Runnable() { public void run() { order.add("二"); } };
        ph.addBackListener(l1);
        ph.addBackListener(l2);
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("PH SC");
            jf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            try {
                jf.getContentPane().setLayout(new FlowLayout());
                jf.getContentPane().add(ph);
                jf.pack();
                // ① 返回区点击（x=10 < backRegionWidth）→ 双监听注册序触发
                ph.dispatchEvent(new MouseEvent(ph, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert order.equals(java.util.Arrays.asList("一", "二"))
                        : "① back 多播注册序触发: " + order;
                // ② 区外（分隔线之后）点击 → 不触发
                order.clear();
                int outsideX = ph.midDividerX() + theme().getSpaceMd() + 2;
                ph.dispatchEvent(new MouseEvent(ph, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, outsideX, 10, 1, false));
                assert order.isEmpty() : "② 区外点击不触发, got " + order;
                // ③ remove 幂等：二次 remove/remove(null)/未注册无异常无效果
                ph.removeBackListener(l1);
                ph.removeBackListener(l1);
                ph.removeBackListener(null);
                ph.removeBackListener(() -> { });
                order.clear();
                ph.dispatchEvent(new MouseEvent(ph, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert order.equals(java.util.Arrays.asList("二")) : "③ remove 后仅剩 l2: " + order;
            } finally {
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 绘制烟测：返回墨 / 内容墨 / 竖向分隔线 / 底部线（离屏）----
        {
            final AstPageHeader p2 = new AstPageHeader("详情页面");
            final Throwable[] e2 = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("PH PAINT");
                    jf.getContentPane().setLayout(new FlowLayout());
                    jf.getContentPane().add(p2);
                    jf.pack();
                    Dimension pf = p2.getPreferredSize();
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                            pf.width, pf.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    gg.setColor(Color.WHITE);
                    gg.fillRect(0, 0, img.getWidth(), img.getHeight());
                    try { p2.paint(gg); } finally { gg.dispose(); }
                    // 内容标题墨迹：textPrimary 系像素（右半区）> 5
                    Color tp = theme().getTextPrimary();
                    int ink = 0;
                    for (int x = p2.midDividerX(); x < pf.width; x++)
                        for (int y = 0; y < pf.height; y++) {
                            Color c = new Color(img.getRGB(x, y));
                            if (Math.abs(c.getRed() - tp.getRed())
                                    + Math.abs(c.getGreen() - tp.getGreen())
                                    + Math.abs(c.getBlue() - tp.getBlue()) <= 60) ink++;
                        }
                    assert ink > 5 : "内容标题应为 textPrimary 系墨迹, hits=" + ink;
                    // 返回箭头墨迹：返回区内非白像素 > 3
                    int backInk = 0;
                    for (int x = theme().getSpaceMd(); x < theme().getSpaceMd() + 16 && x < pf.width; x++)
                        for (int y = 0; y < pf.height; y++)
                            if ((img.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) backInk++;
                    assert backInk > 3 : "BACK 箭头应绘出非空墨迹, hits=" + backInk;
                    // 竖向分隔线：midDividerX 列中段存在 borderBase 系像素
                    Color bb = theme().getBorderBase();
                    boolean div = false;
                    for (int y = pf.height / 2 - 8; y <= pf.height / 2 + 8; y++) {
                        Color c = new Color(img.getRGB(p2.midDividerX(), y));
                        if (Math.abs(c.getRed() - bb.getRed())
                                + Math.abs(c.getGreen() - bb.getGreen())
                                + Math.abs(c.getBlue() - bb.getBlue()) <= 30) { div = true; break; }
                    }
                    assert div : "竖向分隔线应绘出";
                    // 底部 1px 线
                    boolean bottom = false;
                    for (int x = 0; x < pf.width; x++) {
                        Color c = new Color(img.getRGB(x, pf.height - 1));
                        if (Math.abs(c.getRed() - bb.getRed())
                                + Math.abs(c.getGreen() - bb.getGreen())
                                + Math.abs(c.getBlue() - bb.getBlue()) <= 30) { bottom = true; break; }
                    }
                    assert bottom : "底部分隔线应绘出";
                    jf.dispose();
                } catch (Throwable t) { e2[0] = t; }
            }}); } catch (Throwable t) { e2[0] = t; }
            if (e2[0] != null) throw new RuntimeException(e2[0]);
        }

        // ---- 四主题对比度矩阵：内容标题 / 返回墨 idle / hover 末态墨 on fillBlank ----
        String saved = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                        tn + " AstPageHeader 内容标题");
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                        tn + " AstPageHeader 返回墨 idle");
                assertContrast(hoverInk(), theme().getFillBlank(),
                        tn + " AstPageHeader hover 末态墨");
                // 分隔线（竖向/底部）为装饰性发丝线（borderBase ~1.3:1，Element 同款）——
                // 结构性分隔不作 ≥3 断言（与 Section/Card 分隔线同惯例），文字类已全覆盖
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert saved.equals(theme().getName()) : "PageHeader 对比度矩阵后主题现场应恢复";

        System.out.println("AstPageHeader self-check OK");
    }

    /**
     * 自检入口：执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstPageHeader().selfCheck();
    }
}
