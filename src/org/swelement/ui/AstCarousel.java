package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.core.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 走马灯组件 — 横向滑动展示多张幻灯片，支持前后切换、指示点、自动播放。
 *
 * <p>提供流畅的幻灯片切换体验，支持鼠标悬停暂停自动播放、左右箭头导航、
 * 底部指示点显示当前页码。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * List<AstCarousel.SlidePainter> slides = new ArrayList<>();
 * slides.add((g, w, h) -> {
 *     g.setColor(ThemeManager.getCurrent().getPrimary());
 *     g.fillRect(0, 0, w, h);
 *     g.setColor(Color.WHITE);
 *     g.setFont(AstCarousel.slideTitleFont());   // 幻灯片大标题：large 档 × 1.4（显示级）
 *     FontMetrics fm = g.getFontMetrics();
 *     String s = "第一张";
 *     g.drawString(s, (w - fm.stringWidth(s)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
 * });
 * AstCarousel c = new AstCarousel(slides);
 * c.setAutoplay(true); // 3 秒自动切换
 * frame.add(c);
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>容器：固定高度（默认 220），内部自绘所有 slides，通过 translateX 偏移当前可见区</li>
 *   <li>切换动画：Animator 300ms easeInOut，从当前 offset 滑到目标 offset</li>
 *   <li>左右箭头：hover 时显示圆形按钮（36px，fillBlank 底 + textRegular 矢量箭头，
 *       评审批 D 由深色圆角方块改 EP 白底圆形惯例），点击切换</li>
 *   <li>指示点：底部居中（幻灯片内侧——评审批 D 文档明示：EP 默认外侧，本组件保留内侧
 *       设计以贴合固定高容器；当前页 PRIMARY 长椭圆，其余 BORDER_BASE 圆点）</li>
 *   <li>自动播放：3 秒间隔切换到下一张，循环；鼠标 hover 容器时暂停</li>
 *   <li>对比度：箭头/指示点断言；幻灯片内容由调用方在 SlidePainter 中保证对比度</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstInteractiveComponent
 */
public class AstCarousel extends AstInteractiveComponent {
    /**
     * 幻灯片大标题字体（BOLD，主题族）：文字级「显示档」= 主题 large 档 × 1.4。
     * <p>幻灯片文案是整块画面的大标题，不属正文排版：原实现硬编码 {@code 28f}，按规则 A
     * 收编到 large 档（18pt）后在 640×300 幻灯片上仅占 25% 宽、观感退化成小字说明
     * （原 28pt 占 39%）；故按规则 B「以比例派生、不引入新固定字号」取 large 档的 1.4 倍
     * （≈25pt，占宽 35%），随主题档位缩放。调用方在 {@link SlidePainter#paint} 里直接用本方法
     * 即可与组件内建幻灯片（自检夹具）保持一致。</p>
     *
     * @return 幻灯片标题字体
     */
    public static Font slideTitleFont() {
        Font large = ThemeManager.getCurrent().getFontLarge();
        return large.deriveFont(Font.BOLD, large.getSize2D() * 1.4f);
    }

    /**
     * 幻灯片绘制器接口。
     *
     * <p>调用方实现此接口来绘制幻灯片内容。绘制区域为 (w,h) 大小的矩形。</p>
     */
    public interface SlidePainter {
        /**
         * 绘制幻灯片内容。
         *
         * @param g 图形上下文
         * @param w 绘制区域宽度
         * @param h 绘制区域高度
         */
        void paint(Graphics2D g, int w, int h);
    }

    /** 幻灯片列表（引用恒定、内容运行时可变——setSlides/addSlide/removeSlide，W10-T2）。 */
    private final List<SlidePainter> slides = new ArrayList<SlidePainter>();

    /** 当前显示的幻灯片索引（空列表空态为 -1）。 */
    private int current = 0;

    /** 是否启用自动播放 */
    private boolean autoplay = false;

    /** 鼠标悬停时是否暂停自动播放 */
    private boolean hoverPaused = false;

    /** 自动播放定时器 */
    private Timer autoTimer;

    /** 走马灯默认高度（220 像素） */
    private static final int HEIGHT = 220;

    /** 自动播放间隔（毫秒，默认 3000；{@link #setInterval} 运行时可改）。 */
    private int autoInterval = 3000;

    /** 显式首选高度（px；0 = 未设置，回退默认 {@link #HEIGHT}）。 */
    private int explicitHeight = 0;

    /**
     * 初始化组件，注册滑动和箭头动画。
     *
     * <p>注册 300ms 的 slide 动画用于幻灯片切换，180ms 的 arrow 动画用于箭头显示/隐藏。</p>
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("slide", theme().getAnimSlow(), Easing::easeInOut);
        anim.register("arrow", theme().getAnimFast(), Easing::easeInOut); // S-10：箭头 hover=fast（原 180）
    }

    /**
     * 创建走马灯组件。
     *
     * @param slides 幻灯片列表，不能为 null 或空，且不能包含 null 元素
     * @throws IllegalArgumentException 如果 slides 为 null、为空或包含 null 元素
     */
    public AstCarousel(List<SlidePainter> slides) {
        if (slides == null) throw new IllegalArgumentException("slides must not be null");
        if (slides.isEmpty()) throw new IllegalArgumentException("slides must not be empty");
        for (SlidePainter s : slides) if (s == null) throw new IllegalArgumentException("slide must not be null");
        this.slides.addAll(slides);
        // II4 滚轮切换：聚焦时上滚 prev / 下滚 next
        addMouseWheelListener(new java.awt.event.MouseWheelListener() {
            /** 滚轮：聚焦 + 启用 + 开关开才响应。 */
            @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                if (!wheelEnabled || !isEnabled() || !isFocusOwner()) return;
                if (e.getWheelRotation() < 0) prev(); else next();
                e.consume();
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { hoverPaused = true; anim.goTo("arrow", 1f); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { hoverPaused = false; anim.goTo("arrow", 0f); }
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) slideClickPress = e.getPoint();   // 点击起点（拖拽判据，W6 批次 B）
                int w = getWidth();
                if (e.getX() < 44) { prev(); return; }
                if (e.getX() > w - 44) { next(); return; }
                // II1/II2 指示点可点：底部点带（±8px 命中容差）→ 直达对应页
                int hit = dotIndexAt(e.getX(), e.getY());
                if (hit >= 0) goTo(hit);
            }
            // W6 批次 B（T4）：幻灯片点击 mouseReleased 左键无拖拽派发（AstHeatmap 统一口径）；
            // 箭头手势边带（x<44 / x>w-44，与既有 mousePressed 同判定）与指示点带
            // （dotIndexAt）不派发——既有手势语义照旧。
            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                boolean plainClick = e.getButton() == java.awt.event.MouseEvent.BUTTON1
                        && slideClickPress != null
                        && slideClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                slideClickPress = null;
                if (!plainClick) return;
                int w = getWidth();
                if (e.getX() < 44 || e.getX() > w - 44) return;   // 箭头边带不派发
                if (dotIndexAt(e.getX(), e.getY()) >= 0) return;  // 指示点带不派发
                fireSlideClick(current);
            }
        });
        // autoplay 可见性门控（perf-idle ⑤）：隐藏卡页/最小化窗口时停表，重显恢复——
        // 隐藏页无人注视，3s 定时器照转是纯 EDT 空转；重显 = 用户重新注视，节奏重臂可接受。
        addHierarchyListener(new java.awt.event.HierarchyListener() {
            public void hierarchyChanged(java.awt.event.HierarchyEvent e) {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
                if (isShowing()) {
                    if (autoplay && autoTimer == null) startAutoplay();
                } else {
                    stopAutoplay();   // 只停表不清 autoplay 语义位，重显按位恢复
                }
            }
        });
    }

    /**
     * 设置是否启用自动播放。
     *
     * @param on 如果为 true 则启用自动播放，否则禁用
     */
    public void setAutoplay(boolean on) {
        this.autoplay = on;
        if (on) startAutoplay(); else stopAutoplay();
    }

    /**
     * 判断是否启用自动播放。
     *
     * @return 如果启用自动播放则返回 true
     */
    public boolean isAutoplay() { return autoplay; }

    /**
     * 设置自动播放间隔（W10-T2）。不改变 autoplay 开关：计时器正在跑时按新间隔
     * <b>重臂</b>（停表再起，节奏自此刻重计；悬停暂停语义不变）；未在跑（autoplay 关，
     * 或组件隐藏被可见性门控停表）时只记录，下次起表生效。
     *
     * @param millis 间隔毫秒数（&gt; 0）
     * @throws IllegalArgumentException millis ≤ 0（抛出时间隔不变）
     */
    public void setInterval(int millis) {
        if (millis <= 0) throw new IllegalArgumentException("interval must be > 0: " + millis);
        autoInterval = millis;
        if (autoTimer != null) startAutoplay();
    }

    /**
     * 自动播放间隔。
     *
     * @return 间隔毫秒数（默认 3000）
     */
    public int getInterval() { return autoInterval; }

    /**
     * 设置首选高度（W10-T2）：首选/最小尺寸的高取本值（宽仍为 480 / 280）。
     * 显式 {@code setPreferredSize} / {@code setMinimumSize} 优先于本值。
     *
     * @param height 高度（px，&gt; 0）
     * @throws IllegalArgumentException height ≤ 0（抛出时高度不变）
     */
    public void setHeight(int height) {
        if (height <= 0) throw new IllegalArgumentException("height must be > 0: " + height);
        explicitHeight = height;
        revalidate();
        repaint();
    }

    /**
     * 切换到下一张幻灯片（循环播放）；空列表无操作。
     */
    public void next() {
        if (slides.isEmpty()) return;
        goTo((current + 1) % slides.size());
    }

    /**
     * II2 方向键盘（基类钩子接入）：←/→ 切换幻灯片（循环语义与 next/prev 一致）。
     */
    @Override
    protected void installArrowKeyBindings(javax.swing.InputMap im) {
        javax.swing.ActionMap am = getActionMap();
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "carousel-prev");
        am.put("carousel-prev", new javax.swing.AbstractAction() {
            /** ← 上一张（启用态）。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) prev(); }
        });
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "carousel-next");
        am.put("carousel-next", new javax.swing.AbstractAction() {
            /** → 下一张（启用态）。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (isEnabled()) next(); }
        });
    }

    /**
     * 切换到上一张幻灯片（循环播放）；空列表无操作。
     */
    public void prev() {
        if (slides.isEmpty()) return;
        goTo((current - 1 + slides.size()) % slides.size());
    }

    /**
     * 切换到指定索引的幻灯片。
     *
     * <p>W11-T3：成功切换（目标张 ≠ 当前张）后经 {@link #addChangeListener} 派发
     * {@code (oldCur, newCur)}。五路交互全汇入本方法单通道——箭头边带（x&lt;44 / x&gt;w-44）、
     * ←/→ 键位与聚焦滚轮走 {@link #next()}/{@link #prev()}（内部调 goTo）、自动播放走 next()、
     * 指示点点击与程序直达调 goTo——故仅此一处派发即全覆盖。{@code goTo(当前张)} 无张序变化，
     * 不派发。</p>
     *
     * <p><b>结构变更不派发</b>（程序性复位，非「用户可见张序变化」）：{@link #setSlides} 整体
     * 替换复位第 0 张、{@link #removeSlide} 的张序左移/钳制与空态、{@link #addSlide} 的空态复活
     * 归 0——这些操作中 current 的变化是内容重排的簿记结果（如删前张后张序减一仍指同一张
     * 幻灯片），{@code (old,new)} 索引对在此无「切换」语义，监听方按需在这些结构口自行处理。</p>
     *
     * @param idx 目标幻灯片索引（0-based）
     * @throws IndexOutOfBoundsException 如果索引超出范围
     */
    public void goTo(int idx) {
        if (idx < 0 || idx >= slides.size()) throw new IndexOutOfBoundsException("slide index out of range: " + idx);
        int old = current;
        current = idx;
        int w = getWidth() > 0 ? getWidth() : getPreferredSize().width;
        float from = -old * w;
        float to = -idx * w;
        anim.go("slide", from, to);
        if (old != idx) fireChange(old, idx);   // W11-T3：goTo 单通道成功切换后派发
    }

    // ==================== 幻灯片切换回调（W11-T3） ====================

    /** 切换监听注册表（A5 弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。
     *  负载 = (切换前张序, 切换后张序)；派发点唯一：{@link #goTo} 成功切换后。 */
    private final org.swelement.core.WeakListenerList<java.util.function.BiConsumer<Integer, Integer>> changeListeners =
            new org.swelement.core.WeakListenerList<java.util.function.BiConsumer<Integer, Integer>>();

    /**
     * 注册幻灯片切换监听（W11-T3）：{@link #goTo} 成功切换（含 next/prev/指示点/键盘 ←→/
     * 聚焦滚轮/自动播放五路入口与程序直调）后回调 {@code (oldCur, newCur)}。
     *
     * <p>结构变更（setSlides 复位 / removeSlide 张序钳制 / 空态）属程序性复位，<b>不派发</b>
     * （javadoc 详见 {@link #goTo}）；{@code goTo(当前张)} 不派发。</p>
     *
     * <p>A5 弱引用纪律：本表为弱引用多播——匿名 lambda/内部类监听器若无外部强引用，GC 后
     * 静默失效（不报错、不再回调）。请以业务字段、页面级 client property 等强持有监听器。</p>
     *
     * @param l 监听器（null 抛 IAE——本件 addSlideClickListener 同口径）
     * @throws IllegalArgumentException l 为 null
     */
    public void addChangeListener(java.util.function.BiConsumer<Integer, Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /** 注销幻灯片切换监听（W11-T3）。null/未注册无操作。 */
    public void removeChangeListener(java.util.function.BiConsumer<Integer, Integer> l) {
        changeListeners.remove(l);
    }

    /** 切换监听派发（goTo 成功切换后；内部）。 */
    private void fireChange(int oldIdx, int newIdx) {
        for (java.util.function.BiConsumer<Integer, Integer> l : changeListeners.snapshot()) {
            l.accept(Integer.valueOf(oldIdx), Integer.valueOf(newIdx));
        }
    }

    /** 自检探针：指定切换监听器是否在注册表（W11-T3 GC 反钉前置；包私有）。 */
    boolean containsChangeListenerForTest(java.util.function.BiConsumer<Integer, Integer> l) {
        return changeListeners.contains(l);
    }

    /**
     * 获取当前显示的幻灯片索引。
     *
     * @return 当前索引（0-based）；空列表（幻灯片被全部移除）时为 -1
     */
    public int getCurrent() { return current; }

    /**
     * 获取幻灯片总数。
     *
     * @return 幻灯片数量
     */
    /** M3-14 无障碍基础（批五十三回填）：语义名 = 当前页/总页（locale-neutral，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        accessibleContext.setAccessibleName(org.swelement.framework.util.AstMessages.getFmt(
                "carousel.accessible.name", current + 1, slides.size()));
        return accessibleContext;
    }

    public int getSlideCount() { return slides.size(); }

    /**
     * 整体替换幻灯片（W10-T2）：当前张复位到第 0 张（直接落位，不播滑动动画）。
     *
     * @param newSlides 新列表（非 null、非空、不含 null 元素——同构造器口径；内容被拷贝）
     * @throws IllegalArgumentException newSlides 为 null、为空或含 null 元素（抛出时原列表不变）
     */
    public void setSlides(List<SlidePainter> newSlides) {
        if (newSlides == null) throw new IllegalArgumentException("slides must not be null");
        if (newSlides.isEmpty()) throw new IllegalArgumentException("slides must not be empty");
        for (SlidePainter s : newSlides) if (s == null) throw new IllegalArgumentException("slide must not be null");
        List<SlidePainter> copy = new ArrayList<SlidePainter>(newSlides); // 先拷贝：入参即本列表视图时不被 clear 清空
        slides.clear();
        slides.addAll(copy);
        current = 0;
        anchorSlideOffset();
        repaint();
    }

    /**
     * 末尾追加一张幻灯片（W10-T2）：当前张不变；空列表空态下追加则当前张归 0。
     *
     * @param slide 幻灯片绘制器（非 null）
     * @throws IllegalArgumentException slide 为 null
     */
    public void addSlide(SlidePainter slide) {
        if (slide == null) throw new IllegalArgumentException("slide must not be null");
        slides.add(slide);
        if (current < 0) {
            current = 0;
            anchorSlideOffset();
        }
        repaint();
    }

    /**
     * 移除指定张（W10-T2）。当前张序随之校正（直接落位，不播滑动动画）：
     * 移除当前张之前的张 → 张序减一（仍指向同一张）；移除当前张 → 指向顺位补上的
     * 后一张，原为末张则钳到新末张；移除后列表为空 → <b>空态</b>：
     * {@link #getSlideCount()}==0、{@link #getCurrent()}==-1，next/prev 无操作、
     * goTo 抛 IOOBE、只绘空底，{@link #addSlide} 后恢复（当前张归 0）。
     *
     * @param index 待移除张序（0-based）
     * @throws IndexOutOfBoundsException index 越界
     */
    public void removeSlide(int index) {
        if (index < 0 || index >= slides.size()) throw new IndexOutOfBoundsException("slide index out of range: " + index);
        slides.remove(index);
        if (slides.isEmpty()) current = -1;
        else if (index < current) current--;
        else if (current >= slides.size()) current = slides.size() - 1;
        anchorSlideOffset();
        repaint();
    }

    /**
     * 把 slide 通道像素偏移直接锚到当前张（{@code -current × 宽}；空态锚 0）。
     * 零距离 go 立即落终值（同 {@link #reanchorSlideOffset} 口径）。
     */
    private void anchorSlideOffset() {
        int w = getWidth() > 0 ? getWidth() : getPreferredSize().width;
        float target = current <= 0 ? 0f : -(float) current * w;
        anim.go("slide", target, target);
    }

    /**
     * 启动自动播放定时器。
     */
    private void startAutoplay() {
        stopAutoplay();
        autoTimer = new Timer(autoInterval, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!hoverPaused) next();
            }
        });
        autoTimer.start();
    }

    /**
     * 停止自动播放定时器。
     */
    private void stopAutoplay() {
        if (autoTimer != null) { autoTimer.stop(); autoTimer = null; }
    }

    /**
     * autoplay 定时器是否在跑（包私有，自检断言用；perf-idle ⑤ 可见性门控的运行态探针）。
     *
     * @return autoTimer 已启动且未停返回 true
     */
    boolean isAutoplayTimerRunning() { return autoTimer != null; }

    /**
     * 自检探针（W10-T2）：当前已臂 autoplay 计时器的间隔毫秒数（未臂返回 -1）——
     * setInterval 重臂的可观测口。包私有。
     */
    int autoTimerDelayForTest() { return autoTimer != null ? autoTimer.getDelay() : -1; }

    /** 生效高度：显式 {@link #setHeight} 值，未设置回退默认 {@link #HEIGHT}。 */
    private int effectiveHeight() { return explicitHeight > 0 ? explicitHeight : HEIGHT; }

    /**
     * 获取组件的首选大小：显式 {@code setPreferredSize} 优先；否则 480 × 生效高度
     * （{@link #setHeight} 值，未设置为默认 220——即既有 480×220）。
     *
     * @return 首选尺寸
     */
    @Override public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        return new Dimension(480, effectiveHeight());
    }

    /**
     * 获取组件的最小大小：显式 {@code setMinimumSize} 优先；否则 280 × 生效高度
     * （未设置 {@link #setHeight} 时即既有 280×220）。
     *
     * @return 最小尺寸
     */
    @Override public Dimension getMinimumSize() {
        if (isMinimumSizeSet()) return super.getMinimumSize();
        return new Dimension(280, effectiveHeight());
    }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 宽度变化后重锚 slide 动画通道的像素偏移。
     *
     * <p>goTo 把「页索引 × 当时宽度」的像素偏移写入 slide 通道，paint 按当前宽度铺条带——
     * resize 后通道里的旧宽偏移按新宽换算即错位（可见区落在两页之间）。宽度变化时若
     * slide 动画在跑或当前偏移非零，直接跳到当前页的精确偏移 {@code -current × 新宽}。</p>
     *
     * <p>跳变经 {@code anim.go("slide", target, target)}（零距离动画）而非 setProgress：
     * 后者按 0..1 进度语义钳制，负像素偏移会被截为 0；零距离 go 立即落终值并经通道
     * update() 写回进度映射（动画禁用时同步落值）。</p>
     *
     * @param oldW 变更前宽度
     * @param newW 变更后宽度
     */
    private void reanchorSlideOffset(int oldW, int newW) {
        if (newW <= 0 || newW == oldW) return;
        org.swelement.core.Animator slide = anim.get("slide");
        float offset = anim.getProgress("slide");
        if ((slide != null && slide.isRunning()) || offset != 0f) {
            float target = -(float) current * newW;
            anim.go("slide", target, target);
        }
    }

    @Override public void setSize(int width, int height) {
        int oldW = getWidth();
        super.setSize(width, height);
        reanchorSlideOffset(oldW, getWidth());
    }

    @Override public void setBounds(int x, int y, int width, int height) {
        int oldW = getWidth();
        super.setBounds(x, y, width, height);
        reanchorSlideOffset(oldW, getWidth());
    }

    /**
     * 活动指示点 ink：primary 派生到对主题标准面 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>活动点是「当前页」状态的唯一图形载体；对照面取 fillBase（浅色主题最不利标准面），
     * 对 WHITE 自动达标。幻灯片内容为用户自绘（任意像素），不在组件可控范围内。
     * 未选指示点（borderBase）为结构/计数冗余（幻灯片条带可见全部页），豁免。</p>
     *
     * @return 派生后的活动点 ink
     */
    private Color activeDotInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBase(), 3.0f);
    }

    /**
     * 绘制走马灯组件。
     *
     * <p>绘制所有幻灯片（通过偏移量显示当前页）、左右箭头（悬停时显示）和底部指示点。</p>
     *
     * @param g 图形上下文
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        g2.setClip(0, 0, w, h);
        // 2026-11-30 审计挂账清偿：删空后原为纯空白——轻量占位提示（paint 级，零布局扰动）
        if (slides.isEmpty()) {
            g2.setColor(theme().getTextPlaceholder());
            g2.setFont(theme().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            String hint = org.swelement.framework.util.AstMessages.get("carousel.empty");
            g2.drawString(hint, (w - fm.stringWidth(hint)) / 2f, (h - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
            return;
        }
        // 绘制所有 slides（横向排列），整体偏移 offset
        float offset = anim.getProgress("slide");
        int sx = 0;
        for (int i = 0; i < slides.size(); i++) {
            Graphics2D sg = (Graphics2D) g2.create();
            sg.translate((int) offset + sx, 0);
            try { slides.get(i).paint(sg, w, h); } catch (Throwable ignore) {}
            sg.dispose();
            sx += w;
        }
        // 左右箭头（hover 时显示）：圆形 36px（评审批 D：原 32px 圆角方块 arc16）
        float arrowHover = anim.getProgress("arrow");
        if (arrowHover > 0.01f) {
            int aw = 36, ah = 36;
            int ay = (h - ah) / 2;
            int a = Math.round(180 * arrowHover);
            int arrowPad = theme().getSpaceMd();   // S2：箭头↔边缘 12→16（md 档）
            drawArrow(g2, arrowPad, ay, aw, ah, true, a);
            drawArrow(g2, w - aw - arrowPad, ay, aw, ah, false, a);
        }
        // 指示点
        int dotR = 4;
        int dotGap = theme().getSpaceSm();   // S2：指示点距 12→8（sm 档，点组收紧更精致）
        int dotsW = slides.size() * (dotR * 2) + (slides.size() - 1) * dotGap;
        int dx0 = (w - dotsW) / 2;
        int dy = h - theme().getSpaceMd();   // S2：点↔底缘字面 16 → md token（值不变）
        for (int i = 0; i < slides.size(); i++) {
            int cx = dx0 + i * (dotR * 2 + dotGap) + dotR;
            if (i == current) {
                g2.setColor(activeDotInk());
                g2.fillRoundRect(cx - dotR - 5, dy - dotR, dotR * 2 + 10, dotR * 2, dotR, dotR);
            } else {
                g2.setColor(theme().getBorderBase());
                g2.fillOval(cx - dotR, dy - dotR, dotR * 2, dotR * 2);
            }
        }
        g2.dispose();
    }

    /**
     * 指示点命中测试（II1/II2 指示点可点）：点带几何与绘制同源
     * （dotR=4、dotGap=spaceSm、底缘 spaceMd）；y 命中带 ±8px 容差。
     *
     * @param px 相对组件 x
     * @param py 相对组件 y
     * @return 命中的页索引；-1=不在点带
     */
    /** 自检探针：当前页索引（current 私有）。 */
    int currentIndexForTest() { return current; }

    /** II4 滚轮开关（默认 true；仅聚焦时响应）。 */
    private boolean wheelEnabled = true;

    // ==================== 幻灯片点击回调（W6 批次 B，T4） ====================

    /** 幻灯片点击监听注册表（A5 弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。
     *  负载 = 张序（点击时的当前页下标）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<Integer>> slideClickListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<Integer>>();

    /** 幻灯片点击起点（拖拽判据，W6 批次 B）。 */
    private java.awt.Point slideClickPress;

    /**
     * 注册幻灯片点击监听（W6 批次 B）：mouseReleased 左键、无拖拽（&lt;4px）且落点在
     * 幻灯片主体（非箭头手势边带、非指示点带——既有手势语义优先照旧）时回调当前张序。
     *
     * @param l 监听器（null 抛 IAE——本件无既有监听器先例，取 W6 批次 B 主流口径）
     * @throws IllegalArgumentException l 为 null
     */
    public void addSlideClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        slideClickListeners.add(l);
    }

    /** 注销幻灯片点击监听（未注册时无操作）。 */
    public void removeSlideClickListener(java.util.function.Consumer<Integer> l) {
        slideClickListeners.remove(l);
    }

    /** 幻灯片点击派发（mouseReleased 左键无拖拽且非箭头/指示点手势区时；内部）。 */
    private void fireSlideClick(int slide) {
        for (java.util.function.Consumer<Integer> l : slideClickListeners.snapshot()) {
            l.accept(Integer.valueOf(slide));
        }
    }

    /**
     * 设置滚轮切换开关（II4）：聚焦时上滚=上一张、下滚=下一张。默认 true；未聚焦不响应。
     *
     * @param enabled true 开启
     */
    public void setWheelEnabled(boolean enabled) { this.wheelEnabled = enabled; }

    /** 滚轮切换开关当前状态。 */
    public boolean isWheelEnabled() { return wheelEnabled; }

    int dotIndexAt(int px, int py) {
        int w = getWidth();
        if (w <= 0 || slides.isEmpty()) return -1;
        int dotR = 4;
        int dotGap = theme().getSpaceSm();
        int dotsW = slides.size() * (dotR * 2) + (slides.size() - 1) * dotGap;
        int dx0 = (w - dotsW) / 2;
        int dy = getHeight() - theme().getSpaceMd();
        if (Math.abs(py - dy) > 8) return -1;
        for (int i = 0; i < slides.size(); i++) {
            int cx = dx0 + i * (dotR * 2 + dotGap) + dotR;
            if (Math.abs(px - cx) <= dotR + 4) return i;
        }
        return -1;
    }

    /**
     * 判断是否为切换模式。
     *
     * <p>走马灯不是切换型控件：selected 状态对走马灯无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。</p>
     *
     * @return 始终返回 false
     */
    @Override
    protected boolean isToggleMode() { return false; }

    /** 箭头图标尺寸（px）：居中于 32px 圆角按钮内。 */
    private static final int ARROW_ICON = 20;

    /**
     * 绘制导航箭头按钮：半透明深色圆角底 + AstIcon 细 V 形箭头（CHEVRON_LEFT/RIGHT，
     * 替代原 ‹/› 字符串字形；白色符号对深色底为图形冗余——点击区域与幻灯片切换语义
     * 由键盘/滑动承载，豁免 1.4.11 文字对比度）。
     *
     * @param g2    图形上下文
     * @param x     按钮 x 坐标
     * @param y     按钮 y 坐标
     * @param w     按钮宽度
     * @param h     按钮高度
     * @param left  true 画左箭头（CHEVRON_LEFT），false 画右箭头（CHEVRON_RIGHT）
     * @param alpha 透明度（0-255）
     */
    private void drawArrow(Graphics2D g2, int x, int y, int w, int h, boolean left, int alpha) {
        // 评审批 D：EP 惯例白底圆形浅灰箭头——底 = fillBlank（light 白、dark 随主题深面），
        // 箭头墨 = textRegular（light #606266）；原 textPrimary 深色圆角方块改圆形 36px。
        Color bgc = theme().getFillBlank();
        g2.setColor(new Color(bgc.getRed(), bgc.getGreen(), bgc.getBlue(), alpha));
        g2.fillOval(x, y, w, h);
        // 细描边保证浅色幻灯片上白底圆可见——描边自述承载可见性（1.4.11 适用面），
        // Wave4 C2 随族：borderBase（light 对白底 1.33:1 不达）→ controlBorder 控件边框墨
        Color bc = theme().getControlBorder();
        g2.setColor(new Color(bc.getRed(), bc.getGreen(), bc.getBlue(), alpha));
        g2.setStroke(new BasicStroke(1f));
        g2.drawOval(x, y, w, h);
        Graphics2D ig = (Graphics2D) g2.create();
        ig.setComposite(java.awt.AlphaComposite.SrcOver.derive(alpha / 255f));
        ig.translate(x + (w - ARROW_ICON) / 2, y + (h - ARROW_ICON) / 2);
        AstIcon.paintIcon(ig, left ? AstIcon.Type.CHEVRON_LEFT : AstIcon.Type.CHEVRON_RIGHT,
                theme().getTextRegular(), ARROW_ICON, 0f);
        ig.dispose();
    }

    /**
     * 判断指定坐标是否在组件范围内。
     *
     * @param x x 坐标
     * @param y y 坐标
     * @return 如果坐标在组件内则返回 true
     */
    @Override public boolean contains(int x, int y) {
        return x >= 0 && x < getWidth() && y >= 0 && y < getHeight();
    }

    /**
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括参数验证、幻灯片切换、自动播放开关、
     * 离屏绘制校验等。</p>
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstCarousel(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null slides must throw"; threw = false;
        try { new AstCarousel(new ArrayList<SlidePainter>()); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "empty slides must throw"; threw = false;
        List<SlidePainter> bad = new ArrayList<SlidePainter>(); bad.add(null);
        try { new AstCarousel(bad); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null slide must throw"; threw = false;
        try { new AstCarousel(makeSlides(3)).goTo(-1); } catch (IndexOutOfBoundsException ioobe) { threw = true; }
        assert threw : "goTo(-1) must throw"; threw = false;
        try { new AstCarousel(makeSlides(3)).goTo(3); } catch (IndexOutOfBoundsException ioobe) { threw = true; }
        assert threw : "goTo(3) must throw";

        List<SlidePainter> slides = makeSlides(3);
        AstCarousel c = new AstCarousel(slides);
        assert c.getCurrent() == 0 : "初始 current=0";
        assert c.getSlideCount() == 3;
        c.next();
        assert c.getCurrent() == 1 : "next → 1";
        c.next();
        assert c.getCurrent() == 2 : "next → 2";
        c.next();
        assert c.getCurrent() == 0 : "next 循环回 0";
        c.prev();
        assert c.getCurrent() == 2 : "prev 从 0 循环回 2";
        c.goTo(1);
        assert c.getCurrent() == 1;
        // autoplay 开关
        c.setAutoplay(true);
        assert c.isAutoplay();
        c.setAutoplay(false);
        assert !c.isAutoplay();

        // ---- autoplay 可见性门控（perf-idle ⑤）：隐藏卡页停表、重显恢复 ----
        try {
            final AstCarousel gc = new AstCarousel(makeSlides(2));
            gc.setAutoplay(true);
            assert gc.isAutoplayTimerRunning() : "autoplay 开启应启动定时器";
            final javax.swing.JPanel cardHost = new javax.swing.JPanel(new java.awt.CardLayout());
            final javax.swing.JPanel otherPage = new javax.swing.JPanel();
            cardHost.add(gc, "carousel");
            cardHost.add(otherPage, "other");
            final javax.swing.JFrame gcf = new javax.swing.JFrame();
            gcf.getContentPane().add(cardHost);
            gcf.setSize(520, 280);
            gcf.setVisible(true);   // Window.show 同步 validate：首卡 carousel 显示中
            assert gc.isShowing() : "前置：走马灯应处于显示卡";
            ((java.awt.CardLayout) cardHost.getLayout()).show(cardHost, "other");
            // 层级事件（SHOWING_CHANGED）异步派发，invokeAndWait 冲刷队列保证监听已跑
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert !gc.isShowing() : "前置：切卡后走马灯应隐藏（隐藏但未 removeNotify）";
            assert !gc.isAutoplayTimerRunning() : "隐藏页 autoplay 必须停表（修复前 3s 空转）";
            assert gc.isAutoplay() : "autoplay 语义位应保留（重显恢复的依据）";
            ((java.awt.CardLayout) cardHost.getLayout()).show(cardHost, "carousel");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert gc.isShowing() : "前置：切回后走马灯应显示";
            assert gc.isAutoplayTimerRunning() : "重显应恢复 autoplay 定时器";
            gc.setAutoplay(false);
            assert !gc.isAutoplayTimerRunning() : "重显后关闭 autoplay 应停表";
            gcf.dispose();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        }

        // 离屏绘制校验：carousel paint() 应至少绘制出指示点等非透明像素
        c.goTo(0);
        c.setSize(c.getPreferredSize());
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                c.getWidth(), c.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { c.paint(gg); } finally { gg.dispose(); }
        boolean anyPainted = false;
        for (int y = 0; y < img.getHeight() && !anyPainted; y += 2) {
            for (int x = 0; x < img.getWidth() && !anyPainted; x += 2) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 100) anyPainted = true;
            }
        }
        assert anyPainted : "carousel paint 应绘制出非透明像素（指示点至少应绘制）";
        // 直接校验 SlidePainter：在独立 BufferedImage 上调用，确认 fillRect 生效
        java.awt.image.BufferedImage slideImg = new java.awt.image.BufferedImage(120, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = slideImg.createGraphics();
        try { makeSlides(1).get(0).paint(sg, 120, 120); } finally { sg.dispose(); }
        int spx = slideImg.getRGB(50, 60);
        int sa = (spx >>> 24) & 0xFF;
        assert sa > 120 : "SlidePainter 直接调用应绘制不透明 alpha=" + sa;
        int sred = (spx >> 16) & 0xFF;
        assert sred == ThemeManager.getCurrent().getPrimary().getRed() : "SlidePainter 应填 PRIMARY 红色分量=" + sred;

        // ---- 幻灯片大标题档位（P4 审查项：28 → large 档后观感偏小，按下述语义有意调整）----
        // 语义为「幻灯片大标题」（非正文），故取显示级：large 档 × 1.4，且随主题缩放、
        // 不引入固定字号字面量（规则 B）。此处守住档位与画布实况（自检夹具用同一字体）。
        float titleSize = slideTitleFont().getSize2D();
        assert titleSize > theme().getFontBase().getSize2D()
                : "幻灯片大标题应为显示级（> base 档）: " + titleSize;
        assert Math.abs(titleSize - theme().getFontLarge().getSize2D() * 1.4f) < 0.05f
                : "幻灯片大标题应由 large 档 × 1.4 派生: " + titleSize;
        assert slideTitleFont().getStyle() == Font.BOLD : "幻灯片大标题应为粗体";
        int titleInk = 0, titleTop = -1, titleBottom = -1;
        for (int y = 0; y < slideImg.getHeight(); y++) {
            boolean white = false;
            for (int x = 0; x < slideImg.getWidth(); x++) {
                int p = slideImg.getRGB(x, y);
                if (((p >> 16) & 0xFF) > 200 && ((p >> 8) & 0xFF) > 200 && (p & 0xFF) > 200) { white = true; break; }
            }
            if (white) { if (titleTop < 0) titleTop = y; titleBottom = y; }
        }
        titleInk = titleTop < 0 ? 0 : titleBottom - titleTop + 1;
        assert titleInk >= 20 : "幻灯片大标题墨迹高应达显示级（≥20px），got " + titleInk;
        assertKeyboardAccessible(this, "AstCarousel");

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：活动指示点（对绘制实际使用的色断言）----
        // 活动指示点是当前页状态的唯一图形载体 → 须 ≥3.0。
        // 未选指示点（borderBase）为结构/计数冗余：幻灯片条带本身可见全部页，状态由活动点 + 箭头承载（豁免）。
        // 幻灯片内容为用户自绘（任意像素），按主题标准面（fillBase/WHITE）作对照面。
        String savedCarouselTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(activeDotInk(), theme().getFillBase(), tn + " carousel 活动点 on fillBase", 3.0f);
                // fillBlank：light=白卡片，dark=暗卡片（标准卡面）
                assertContrast(activeDotInk(), theme().getFillBlank(), tn + " carousel 活动点 on 卡片面", 3.0f);
                // S-1：箭头底（textPrimary 半透明 scrim）vs 箭头墨（fillBlank）——满叠不透明口径 ≥3.0
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                        tn + " carousel 箭头底/墨（非文字 3.0）", 3.0f);
                // Wave4 C2：箭头圆盘描边（自述承载圆盘可见性，1.4.11 适用面）——
                // 控件边框墨 token 对圆盘底（fillBlank）≥3.0（修复前 borderBase 1.33:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " carousel 箭头圆盘描边 on 圆盘底 (1.4.11)", 3.0f);
                // S-1 light 零变化证据：element-light 下 textPrimary==#303133、fillBlank==白
                //（即箭头底/墨与旧硬编码 #303133/Color.WHITE 逐位一致）
                if ("element-light".equals(tn)) {
                    assert theme().getTextPrimary().getRGB() == new Color(0x303133).getRGB()
                            : "light textPrimary 必须等于旧硬编码 #303133, got " + theme().getTextPrimary();
                    assert theme().getFillBlank().getRGB() == Color.WHITE.getRGB()
                            : "light fillBlank 必须为白（旧箭头墨 Color.WHITE）";
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCarouselTheme);
        }
        assert savedCarouselTheme.equals(theme().getName()) : "AstCarousel 自检应恢复原主题现场";

        // ---- II2 ←/→ 键位 + 指示点命中 ----
        org.swelement.framework.util.KeyboardNavSupport.assertArrowNavigable(c,
                new int[]{java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT}, "AstCarousel");
        c.setSize(400, 200);
        int before = c.currentIndexForTest();
        Object kn = c.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0));
        c.getActionMap().get(kn).actionPerformed(new java.awt.event.ActionEvent(c, 0, "k"));
        assert c.currentIndexForTest() == (before + 1) % 3 : "→ 应下一张";
        // 指示点命中：第 2 个点中心 → 直达页 2
        int dotsW2 = 3 * 8 + 2 * 8;                      // dotR*2=8 ×3 + spaceSm(8) ×2
        int dot2Cx = (400 - dotsW2) / 2 + 2 * (8 + 8) + 4;   // dx0 + i*(dotR*2+gap)+dotR
        assert c.dotIndexAt(dot2Cx, 200 - 16) == 2 : "第 2 个指示点中心应命中页 2, got " + c.dotIndexAt(dot2Cx, 200 - 16);
        assert c.dotIndexAt(10, 20) == -1 : "点带外应不命中";

        // ---- W11-T3 切换回调钉：addChangeListener(BiConsumer<Integer,Integer>)——
        //      五路核实（箭头边带/键盘/滚轮/自动播放经 prev()/next()，指示点与程序直达经 goTo；
        //      next/prev 内部均调 goTo）→ 全部汇入 goTo 单通道，故 goTo 成功切换（old != new）后
        //      一处派发即可全覆盖。直接调 next()/goTo() 断言回调对 + 强持有；GC 反钉（A5 弱引用）。
        //      结构变更（setSlides 复位/removeSlide 张序钳制/空态）属程序性复位，不派发（javadoc 写死）。----
        {
            AstCarousel cc = new AstCarousel(makeSlides(3));
            final java.util.List<int[]> changes = new ArrayList<int[]>();
            // 强持有（局部 final 保命——A5 弱引用多播，匿名监听器无外部引用会被 GC 静默失效）
            final java.util.function.BiConsumer<Integer, Integer> held =
                    new java.util.function.BiConsumer<Integer, Integer>() {
                        public void accept(Integer o, Integer n) { changes.add(new int[]{o, n}); }
                    };
            cc.addChangeListener(held);
            assert changes.isEmpty() : "T3 前置：注册监听器本身不得派发";
            cc.next();
            assert changes.size() == 1 && changes.get(0)[0] == 0 && changes.get(0)[1] == 1
                    : "T3 next() 应派发 (0,1), got " + changes.size() + " 对";
            cc.next();
            assert changes.size() == 2 && changes.get(1)[0] == 1 && changes.get(1)[1] == 2
                    : "T3 next() 应派发 (1,2), got 第2对 [" + changes.get(1)[0] + "," + changes.get(1)[1] + "]";
            cc.next();
            assert changes.size() == 3 && changes.get(2)[0] == 2 && changes.get(2)[1] == 0
                    : "T3 next() 循环应派发 (2,0), got 第3对 [" + changes.get(2)[0] + "," + changes.get(2)[1] + "]";
            cc.prev();
            assert changes.size() == 4 && changes.get(3)[0] == 0 && changes.get(3)[1] == 2
                    : "T3 prev() 循环应派发 (0,2), got 第4对 [" + changes.get(3)[0] + "," + changes.get(3)[1] + "]";
            cc.goTo(1);
            assert changes.size() == 5 && changes.get(4)[0] == 2 && changes.get(4)[1] == 1
                    : "T3 goTo(1) 应派发 (2,1), got 第5对 [" + changes.get(4)[0] + "," + changes.get(4)[1] + "]";
            cc.goTo(1);
            assert changes.size() == 5 : "T3 goTo(当前张) 无切换不得派发, got " + changes.size();
            cc.removeChangeListener(held);
            cc.next();
            assert changes.size() == 5 : "T3 注销后 next() 不得派发, got " + changes.size();
            boolean clT = false;
            try { cc.addChangeListener(null); } catch (IllegalArgumentException e) { clT = true; }
            assert clT : "T3 addChangeListener(null) 必须抛 IAE";

            // 结构变更（程序性复位）不派发：removeSlide 张序左移/钳制 + setSlides 整体复位 + 空态无操作
            AstCarousel cs = new AstCarousel(makeSlides(3));
            cs.addChangeListener(held);
            cs.goTo(2);
            assert changes.size() == 6 : "T3 结构块前置：goTo(2) 应派发一次, got " + changes.size();
            cs.removeSlide(0);   // 当前 2→1（张序左移，仍指同一张幻灯片）
            cs.removeSlide(cs.getCurrent());   // 删当前张（原末位）→ 钳到新末张
            cs.setSlides(makeSlides(2));       // 整体替换复位第 0 张
            cs.removeSlide(1);
            cs.removeSlide(0);   // 空态
            cs.next();           // 空列表无操作
            cs.prev();
            assert changes.size() == 6
                    : "T3 结构变更/空态（removeSlide/setSlides/空 next）不得派发切换回调, got 增量 "
                      + (changes.size() - 6);

            // GC 反钉（A5 弱引用）：唯一强引用置 null + System.gc() 循环至 WeakReference 清空
            // → goTo 不再派发（弱引用多播出表，AstChart ⑬ 反钉4 同款形态）
            final java.util.List<int[]> gcHits = new ArrayList<int[]>();
            final java.util.function.BiConsumer<Integer, Integer>[] gslot =
                    new java.util.function.BiConsumer[1];
            gslot[0] = new java.util.function.BiConsumer<Integer, Integer>() {
                public void accept(Integer o, Integer n) { gcHits.add(new int[]{o, n}); }
            };
            java.lang.ref.WeakReference<java.util.function.BiConsumer<Integer, Integer>> gw =
                    new java.lang.ref.WeakReference<java.util.function.BiConsumer<Integer, Integer>>(gslot[0]);
            AstCarousel cg = new AstCarousel(makeSlides(2));
            cg.addChangeListener(gslot[0]);
            assert cg.containsChangeListenerForTest(gslot[0]) : "T3 GC 反钉前置：注册即在表";
            gslot[0] = null;
            boolean collectedT3 = gw.get() == null;
            for (int i = 0; i < 50 && !collectedT3; i++) {
                System.gc();
                collectedT3 = gw.get() == null;
                if (!collectedT3) { try { Thread.sleep(20); } catch (InterruptedException ignored) { } }
            }
            assert collectedT3 : "T3 GC 反钉前置：置 null + System.gc() 后监听器应被回收（A5 弱引用）";
            cg.goTo(1);
            assert gcHits.isEmpty() : "T3 GC 反钉：监听器回收后 goTo 不得派发, got " + gcHits.size();
        }

        // ---- ⑦ W6 批次 B 幻灯片点击钉（T4）：addSlideClickListener——正钉（主体中心
        //      Robot 左键单击 → 恰派发一次、张序=当前）；左箭头反钉（x&lt;44 手势边带 → 不
        //      派发且 prev 切页语义照旧）；指示点反钉（点带中心 → 不派发且 goTo 直达语义
        //      照旧）；右键反钉；拖拽反钉（±40px release 不派发）。真窗（JFrame+pack 宿主）
        //      + Robot 原生点击（AstChart ⑬ 先例形态，经 AstHeatmap 矩阵件共用 helper）；
        //      指示点命中点由 dotIndexAt 探针定位（不写死坐标）；finally 停泊光标
        //      （selfCheckParkCursor 纪律）。headless / Robot 不可用环境跳过（打印说明）。----
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot7 = null;
            try {
                robot7 = new java.awt.Robot();
            } catch (java.awt.AWTException ex) {
                System.out.println("AstCarousel click pin skipped: Robot unavailable (" + ex + ")");
            }
            if (robot7 != null) {
                boolean animPrev7 = org.swelement.core.Animator.isAnimationsEnabled();
                JFrame pinFrame7 = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // slide 通道直接落终值——张序确定
                    robot7.setAutoDelay(40);
                    AstCarousel pin = new AstCarousel(makeSlides(3));
                    assert !pin.isAutoplay() : "⑦ 前置：autoplay 默认关";
                    pin.goTo(1);   // 当前张序 1（动画禁用下立即落位）
                    pinFrame7 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "⑦ 宿主窗应完成显示";
                    robot7.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降
                    final int midX7 = pin.getWidth() / 2;
                    final int midY7 = pin.getHeight() / 2;
                    assert midX7 >= 44 && midX7 < pin.getWidth() - 44 && pin.dotIndexAt(midX7, midY7) < 0
                            : "⑦ 前置：主体中心应避开箭头边带与指示点带";
                    final java.util.List<Integer> hits7 = java.util.Collections.synchronizedList(
                            new ArrayList<Integer>());
                    final java.util.function.Consumer<Integer> held7 =
                            new java.util.function.Consumer<Integer>() {
                                public void accept(Integer slide) { hits7.add(slide); }
                            };
                    pin.addSlideClickListener(held7); // 强持有（局部 final 保命——A5）
                    // 正钉：主体中心左键单击 → 恰派发一次、张序=当前（1）
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, midX7, midY7,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑦ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits7.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits7.size() == 1 : "⑦ 正钉：幻灯片点击应恰派发一次, got " + hits7.size();
                    assert hits7.get(0).intValue() == 1
                            : "⑦ 正钉：张序应为当前 1, got " + hits7.get(0);
                    // 左箭头反钉：x<44 手势边带（箭头圆盘区）→ 不派发，prev 切页语义照旧（1→0）
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, 24, midY7,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑦ 左箭头反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 左箭头反钉：箭头区点击不应派发, got " + hits7.size();
                    assert pin.currentIndexForTest() == 0
                            : "⑦ 左箭头反钉：prev 切页语义应照旧（1→0）, got " + pin.currentIndexForTest();
                    // 指示点反钉：探针定位第 2 个指示点中心 → 不派发，goTo 直达语义照旧（0→2）
                    int dotY7 = pin.getHeight() - theme().getSpaceMd();
                    int dot2X7 = -1;
                    for (int x = 0; x < pin.getWidth(); x += 2) {
                        if (pin.dotIndexAt(x, dotY7) == 2) { dot2X7 = x; break; }
                    }
                    assert dot2X7 >= 0 : "⑦ 指示点探针应定位第 2 个点中心";
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, dot2X7, dotY7,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑦ 指示点反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 指示点反钉：指示点区点击不应派发, got " + hits7.size();
                    assert pin.currentIndexForTest() == 2
                            : "⑦ 指示点反钉：goTo 直达语义应照旧（→2）, got " + pin.currentIndexForTest();
                    // 右键反钉：主体中心 BUTTON3 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, midX7, midY7,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑦ 右键反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 右键反钉：右键点击不应派发, got " + hits7.size();
                    // 拖拽反钉：主体中心 press 后拖出 40px 再 release → 不派发
                    int dragDx7 = midX7 + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot7, pin, midX7, midY7,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx7, 0)
                            : "⑦ 拖拽反钉 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits7.size() == 1 : "⑦ 拖拽反钉：拖拽释放不应派发, got " + hits7.size();
                } finally {
                    if (pinFrame7 != null) {
                        AstChart.selfCheckParkCursor(robot7, pinFrame7); // 停泊纪律（AstChart ⑬）
                        pinFrame7.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev7);
                }
            }
        }

        // ---- W10-T2 运行时参数四口：setInterval（重臂）/setHeight（preferred 尊重）/
        //      setSlides/addSlide/removeSlide（索引钳制+空态）----
        {
            // setInterval：≤0 IAE；未开 autoplay 只存字段；开启后按新间隔起臂；
            // 运行中改间隔=重臂（不停表、新间隔生效、仍自动切页）
            AstCarousel sc = new AstCarousel(makeSlides(2));
            boolean ivT = false;
            try { sc.setInterval(0); } catch (IllegalArgumentException e) { ivT = true; }
            assert ivT : "setInterval(0) 必须抛 IAE"; ivT = false;
            try { sc.setInterval(-50); } catch (IllegalArgumentException e) { ivT = true; }
            assert ivT : "setInterval(-50) 必须抛 IAE";
            sc.setInterval(5000);
            assert !sc.isAutoplayTimerRunning() : "autoplay 未开时 setInterval 不得启表";
            assert sc.getInterval() == 5000 : "间隔读回, got " + sc.getInterval();
            sc.setAutoplay(true);
            assert sc.isAutoplayTimerRunning() && sc.autoTimerDelayForTest() == 5000
                    : "开启 autoplay 应按已设间隔 5000 起臂, got " + sc.autoTimerDelayForTest();
            sc.setInterval(10000);
            assert sc.isAutoplayTimerRunning() : "运行中改间隔不得停表";
            assert sc.autoTimerDelayForTest() == 10000
                    : "计时器应重臂为新间隔 10000, got " + sc.autoTimerDelayForTest();
            // 重臂功能性：缩到 120ms 后仍自动切页（EDT 冲刷 + 宽窗口兜底慢机）
            sc.setInterval(120);
            boolean flipped = false;
            try {
                long deadline = System.currentTimeMillis() + 10000;
                while (!flipped && System.currentTimeMillis() < deadline) {
                    javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
                    if (sc.currentIndexForTest() != 0) flipped = true;
                    else Thread.sleep(30);
                }
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            }
            assert flipped : "重臂后 120ms 间隔应触发自动切页";
            sc.setAutoplay(false);
            assert !sc.isAutoplayTimerRunning() : "收尾停表";

            // setHeight：≤0 IAE；未显式设置时回退既有 480×220（零破坏判据）；
            // setPreferredSize 亦被尊重（行为修正）；minimum 高随显式高度
            AstCarousel sh = new AstCarousel(makeSlides(2));
            assert sh.getPreferredSize().width == 480 && sh.getPreferredSize().height == 220
                    : "前置：未显式设置时应回退既有 480×220, got " + sh.getPreferredSize();
            boolean hT = false;
            try { sh.setHeight(0); } catch (IllegalArgumentException e) { hT = true; }
            assert hT : "setHeight(0) 必须抛 IAE"; hT = false;
            try { sh.setHeight(-1); } catch (IllegalArgumentException e) { hT = true; }
            assert hT : "setHeight(-1) 必须抛 IAE";
            sh.setPreferredSize(new Dimension(600, 400));
            assert sh.getPreferredSize().width == 600 && sh.getPreferredSize().height == 400
                    : "setPreferredSize 应被尊重（行为修正）, got " + sh.getPreferredSize();
            sh.setPreferredSize(null);
            sh.setHeight(300);
            assert sh.getPreferredSize().width == 480 && sh.getPreferredSize().height == 300
                    : "setHeight(300) 后首选高应为 300, got " + sh.getPreferredSize();
            assert sh.getMinimumSize().width == 280 && sh.getMinimumSize().height == 300
                    : "minimum 高应随显式高度, got " + sh.getMinimumSize();

            // setSlides/addSlide/removeSlide：解封列表、索引钳制、空态、越界 IOOBE
            AstCarousel ss = new AstCarousel(makeSlides(3));
            ss.goTo(2);
            ss.setSlides(makeSlides(3));
            assert ss.getSlideCount() == 3 && ss.getCurrent() == 0
                    : "setSlides 应整体替换并复位第 0 张, count=" + ss.getSlideCount()
                      + " current=" + ss.getCurrent();
            boolean slT = false;
            try { ss.setSlides(null); } catch (IllegalArgumentException e) { slT = true; }
            assert slT : "setSlides(null) 必须抛 IAE"; slT = false;
            try { ss.setSlides(new ArrayList<SlidePainter>()); } catch (IllegalArgumentException e) { slT = true; }
            assert slT : "setSlides(空列表) 必须抛 IAE（对齐构造器）"; slT = false;
            List<SlidePainter> badList = new ArrayList<SlidePainter>(); badList.add(null);
            try { ss.setSlides(badList); } catch (IllegalArgumentException e) { slT = true; }
            assert slT : "setSlides 含 null 元素必须抛 IAE"; slT = false;
            try { ss.addSlide(null); } catch (IllegalArgumentException e) { slT = true; }
            assert slT : "addSlide(null) 必须抛 IAE";
            ss.addSlide(makeSlides(1).get(0));
            assert ss.getSlideCount() == 4 && ss.getCurrent() == 0 : "addSlide 追加且不动当前张";
            boolean ioT = false;
            try { ss.removeSlide(4); } catch (IndexOutOfBoundsException e) { ioT = true; }
            assert ioT : "removeSlide(越界) 必须抛 IOOBE"; ioT = false;
            try { ss.removeSlide(-1); } catch (IndexOutOfBoundsException e) { ioT = true; }
            assert ioT : "removeSlide(-1) 必须抛 IOOBE";
            // 删当前张之前的张：张序随内容左移（仍指向同一张幻灯片）
            ss.goTo(2);
            ss.removeSlide(0);
            assert ss.getSlideCount() == 3 && ss.getCurrent() == 1
                    : "删前张后张序应左移, count=" + ss.getSlideCount() + " current=" + ss.getCurrent();
            // 删当前张（新末位之后）：钳到新末张
            ss.removeSlide(ss.getCurrent());
            assert ss.getSlideCount() == 2 && ss.getCurrent() == 1
                    : "删当前张后应钳到有效张, count=" + ss.getSlideCount() + " current=" + ss.getCurrent();
            // 空态：删光 → getSlideCount()==0 / getCurrent()==-1；next/prev 无操作不抛；
            // goTo IOOBE；空态渲染不抛；空态 addSlide 复活归 0
            ss.removeSlide(1);
            ss.removeSlide(0);
            assert ss.getSlideCount() == 0 && ss.getCurrent() == -1
                    : "空列表空态 getCurrent()==-1, count=" + ss.getSlideCount()
                      + " current=" + ss.getCurrent();
            ss.next(); ss.prev();
            ioT = false;
            try { ss.goTo(0); } catch (IndexOutOfBoundsException e) { ioT = true; }
            assert ioT : "空态 goTo 应 IOOBE";
            java.awt.image.BufferedImage emptyImg = new java.awt.image.BufferedImage(
                    100, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D eg = emptyImg.createGraphics();
            try { ss.paint(eg); } finally { eg.dispose(); }
            ss.addSlide(makeSlides(1).get(0));
            assert ss.getSlideCount() == 1 && ss.getCurrent() == 0 : "空态 addSlide 后当前张应归 0";

            // 增删后点击回调张序（W6 语义回归）：合成左键 press/release 于主体中心 →
            // 派发当前张序（箭头/指示点手势区不派发的既有钉见 ⑦）
            AstCarousel ck = new AstCarousel(makeSlides(3));
            ck.setSize(480, 220);
            ck.goTo(1);
            ck.removeSlide(0); // 当前 1→0（左移）
            final java.util.List<Integer> ckHits = new ArrayList<Integer>();
            // 强持有（弱引用多播表——匿名监听器无外部引用会被 GC 静默失效，同 ⑦ held7 纪律）
            final java.util.function.Consumer<Integer> ckHeld =
                    new java.util.function.Consumer<Integer>() {
                        public void accept(Integer slide) { ckHits.add(slide); }
                    };
            ck.addSlideClickListener(ckHeld);
            ck.dispatchEvent(new java.awt.event.MouseEvent(ck, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, 240, 90, 1, false, java.awt.event.MouseEvent.BUTTON1));
            ck.dispatchEvent(new java.awt.event.MouseEvent(ck, java.awt.event.MouseEvent.MOUSE_RELEASED,
                    System.currentTimeMillis(), 0, 240, 90, 1, false, java.awt.event.MouseEvent.BUTTON1));
            assert ckHeld != null && ckHits.size() == 1 && ckHits.get(0).intValue() == 0
                    : "增删后点击回调应派发当前张序 0, got " + ckHits;
        }

        System.out.println("AstCarousel self-check OK");
    }

    /**
     * 创建测试用幻灯片列表。
     *
     * @param n 幻灯片数量
     * @return 包含指定数量幻灯片的列表
     */
    private static List<SlidePainter> makeSlides(int n) {
        final Color[] colors = { ThemeManager.getCurrent().getPrimary(), ThemeManager.getCurrent().getSuccess(), ThemeManager.getCurrent().getWarning(), ThemeManager.getCurrent().getDanger(), ThemeManager.getCurrent().getInfo() };
        List<SlidePainter> out = new ArrayList<SlidePainter>();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            final Color c = colors[i % colors.length];
            out.add(new SlidePainter() {
                public void paint(Graphics2D g, int w, int h) {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(c);
                    g.fillRect(0, 0, w, h);
                    g.setColor(Color.WHITE);
                    g.setFont(slideTitleFont());   // 幻灯片大标题（显示级，见 slideTitleFont）
                    FontMetrics fm = g.getFontMetrics();
                    String s = "幻灯片 " + (idx + 1);
                    g.drawString(s, (w - fm.stringWidth(s)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
                }
            });
        }
        return out;
    }
    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        List<SlidePainter> slides = new ArrayList<SlidePainter>();
        slides.add(new SlidePainter() { public void paint(Graphics2D g, int w, int h) {} });
        new AstCarousel(slides).selfCheck();
    }
}
