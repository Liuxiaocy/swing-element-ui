package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 骨架屏 Skeleton — 内容加载前的灰色占位块动画（AntD Skeleton 对齐）。
 *
 * <p>替代裸 Loading 的场景：数据未到时先渲染与真实内容布局同构的灰色块，
 * 加载完成后骨架淡出、真实内容淡入（200ms 交叉过渡），比转圈遮罩更「内容在途」。
 *
 * <p>四种形态（{@link Shape}）：
 * <ul>
 *   <li>{@link Shape#PARAGRAPH} 段落骨架（默认）：rows 行圆角矩形条，
 *       末行收窄（AntD 100%/100%/60%/60%/30% 收尾模式，短段落截尾适配）；</li>
 *   <li>{@link Shape#AVATAR} 头像骨架：左侧圆形灰块 + 右侧两行矩形；</li>
 *   <li>{@link Shape#IMAGE} 图片骨架：单个大圆角矩形占位；</li>
 *   <li>{@link Shape#BUTTON} 按钮骨架：小圆角矩形。</li>
 * </ul>
 *
 * <p>动画：扫光（shimmer）——一条透明→高亮→透明的水平渐变带自左向右扫过全部骨架块
 * （{@code anim.register("pulse", 1500, Easing::easeInOut)} + {@link Animator#goLoop(int)}，
 * 周期 1500ms 对齐 AntD 1.4s 量级；块底色恒定 {@code theme().getFillBase()}，
 * 扫光带 light 下略深 / dark 下略浅，均在 fillBase 邻域抖动、非文字墨不断言对比度）。
 *
 * <p>用法：
 * <pre>
 *   AstSkeleton sk = new AstSkeleton();            // 段落骨架，默认 active=true（扫光运行）
 *   sk.setRows(5);
 *   sk.setContent(realContent);                   // 加载完成后要显示的组件
 *   // ... 数据到达后：
 *   sk.setActive(false);                          // 骨架淡出、content 200ms 淡入；扫光停止
 *   sk.setActive(true);                           // 重新进入加载态（骨架淡入盖回）
 * </pre>
 *
 * <p>设计：
 * <ul>
 *   <li>纯展示组件（{@link AstDisplayComponent} 子类，参照 AstEmpty/AstDivider 先例），
 *       默认箭头光标、不装交互监听。</li>
 *   <li>骨架块底色 {@code fillBase}、圆角半径 {@code radiusBase}（4px，arc 直径
 *       radiusBase*2）；无文字，WCAG 文字对比度不适用（装饰性占位，AstEmpty 插图同例）。</li>
 *   <li>「pulse」循环经 AnimationManager 注册（自动装配 isShowing 门控：隐藏页不逐帧驱动，
 *       重显按墙钟相位续播）；「reveal」通道 0=骨架 / 1=content，
 *       {@code setActive} 经 {@link Animator#go(float, float, Runnable)} 续接过渡
 *       （AstLoading fade 先例），content 可见性随终值收敛。</li>
 * </ul>
 */
public class AstSkeleton extends AstDisplayComponent {

    /** 骨架形态。 */
    public enum Shape { PARAGRAPH, AVATAR, IMAGE, BUTTON }

    /** 扫光循环通道名。 */
    private static final String PULSE = "pulse";
    /** 骨架↔内容交叉过渡通道名（0=骨架 / 1=内容）。 */
    private static final String REVEAL = "reveal";

    /** 段落行条高（px，AntD 段落行高 16）。 */
    static final int BAR_H = 16;
    /** 段落行距（px）。 */
    static final int BAR_GAP = 12;
    /** 段落骨架首选宽（px）。 */
    static final int PARAGRAPH_PREF_W = 240;
    /** 头像圆块直径（px，AntD 默认 40）。 */
    static final int AVATAR_SIZE = 40;
    /** 头像圆块与右侧两行文字块的横向间距（px）。 */
    static final int AVATAR_TEXT_GAP = 16;
    /** 头像骨架右侧两行的名义宽度（px，首选尺寸公式用）。 */
    static final int AVATAR_TEXT_W = 160;
    /** 图片骨架首选宽（px）。 */
    static final int IMAGE_PREF_W = 240;
    /** 图片骨架首选高（px）。 */
    static final int IMAGE_PREF_H = 160;
    /** 按钮骨架首选宽（px）。 */
    static final int BUTTON_PREF_W = 80;
    /** 按钮骨架首选高（px）。 */
    static final int BUTTON_PREF_H = 32;
    /** 扫光单周期（ms）：AntD 1.4s 量级取 1500。 */
    static final int PULSE_CYCLE_MS = 1500;
    /** 骨架↔内容交叉过渡时长（ms）。 */
    static final int REVEAL_MS = 200;
    /** 末行宽度比（AntD 收尾 30%）。 */
    static final float RATIO_TAIL = 0.30f;
    /** 次末行宽度比（AntD 收尾 60%）。 */
    static final float RATIO_MID = 0.60f;
    /** 单行段落兜底条宽（px）：极窄容器下短行不缩成一条竖线。 */
    static final int MIN_BAR_W = 12;

    /** 当前形态。 */
    private Shape shape;
    /** 段落行数（≥1，默认 3）。 */
    private int rows = 3;
    /** true=加载中（显示骨架 + 扫光）；false=显示 content。 */
    private boolean active = true;
    /** 扫光动画开关。 */
    private boolean animated = true;
    /** active=false 时显示的真实内容组件。 */
    private JComponent content;

    /** reveal 到 0（骨架全显）后隐藏 content 的收尾回调（setActive(true) / addNotify 装配）。 */
    private final Runnable hideContent = new Runnable() {
        public void run() {
            if (content != null && content.isVisible()) content.setVisible(false);
        }
    };

    /**
     * 初始化：注册扫光循环与交叉过渡两条通道。
     * 注意：扫光启动（{@link #updatePulse()}）在构造器体调用而非此处——initComponent
     * 在基类构造器内执行，此刻本类字段初始化器尚未运行（active/animated 仍为 false 默认值）。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(PULSE, PULSE_CYCLE_MS, Easing::easeInOut);
        anim.register(REVEAL, REVEAL_MS, Easing::easeInOut);
        setLayout(null);   // content 由 doLayout 铺满全域
    }

    /**
     * 创建默认段落骨架（3 行，active=true）。
     */
    public AstSkeleton() { this(Shape.PARAGRAPH); }

    /**
     * 创建指定形态的骨架。
     *
     * @param shape 骨架形态，不可为 null
     * @throws IllegalArgumentException shape 为 null 时抛出
     */
    public AstSkeleton(Shape shape) {
        if (shape == null) throw new IllegalArgumentException("shape must not be null");
        this.shape = shape;
        updatePulse();   // 构造器体：字段初始化器已完成（active/animated 已就位）
    }

    // ==================== 属性 API ====================

    /**
     * 设置骨架形态。
     *
     * @param s 骨架形态，null 抛 IllegalArgumentException
     */
    public void setShape(Shape s) {
        if (s == null) throw new IllegalArgumentException("shape must not be null");
        if (this.shape == s) return;
        this.shape = s;
        revalidate(); repaint();
    }

    /**
     * 获取当前骨架形态。
     *
     * @return 当前形态
     */
    public Shape getShape() { return shape; }

    /**
     * 设置段落骨架行数（其他形态忽略）。值钳制到 ≥1。
     *
     * @param n 行数
     */
    public void setRows(int n) {
        int v = Math.max(1, n);
        if (this.rows == v) return;
        this.rows = v;
        revalidate(); repaint();
    }

    /**
     * 获取段落行数。
     *
     * @return 当前行数（≥1）
     */
    public int getRows() { return rows; }

    /**
     * 切换加载态：true=骨架 + 扫光；false=骨架淡出、content 200ms 淡入并接管交互。
     *
     * @param a true 表示加载中
     */
    public void setActive(boolean a) {
        if (this.active == a) return;
        this.active = a;
        updatePulse();
        // 交叉过渡（go 从当前进度续接，AstLoading fade 先例）：
        //   false → reveal→1，content 立即可见（过渡期以 reveal alpha 绘制）；
        //   true  → reveal→0，落 0 后隐藏 content（回调被中途反向时随 go 清除，不会误藏）。
        Animator rev = anim.get(REVEAL);
        if (rev != null) {
            if (!a && content != null) content.setVisible(true);
            rev.go(anim.getProgress(REVEAL), a ? 0f : 1f, a ? hideContent : null);
        }
        revalidate(); repaint();
    }

    /**
     * 当前是否处于加载态（骨架 + 扫光）。
     *
     * @return true 表示加载中
     */
    public boolean isActive() { return active; }

    /**
     * 设置真实内容组件（active=false 时显示，铺满本组件全域）。传 null 移除。
     *
     * @param c 内容组件，null 移除
     */
    public void setContent(JComponent c) {
        if (this.content != null) remove(this.content);
        this.content = c;
        if (c != null) {
            c.setVisible(!active);   // 加载态下入层但不可见：不绘制、不接事件
            add(c);
        }
        revalidate(); repaint();
    }

    /**
     * 获取真实内容组件。
     *
     * @return 内容组件，未设置返回 null
     */
    public JComponent getContent() { return content; }

    /**
     * 扫光动画开关。关闭后骨架为静态灰块（active 语义不变）。
     *
     * @param b true 开启扫光
     */
    public void setAnimated(boolean b) {
        if (this.animated == b) return;
        this.animated = b;
        updatePulse();
        repaint();
    }

    /**
     * 当前扫光动画开关状态。
     *
     * @return true 表示扫光开启
     */
    public boolean isAnimated() { return animated; }

    // ==================== 动画生命周期 ====================

    /**
     * 扫光启停收敛（构造 / setActive / setAnimated / addNotify 后调用）：
     * active 且 animated → goLoop（已在跑则不重开，防止周期相位被无谓重置）；
     * 否则 stop。经 AnimationManager 注册的循环自动装配 isShowing 门控——
     * 未入显示层级时共享时钟跳帧（零空闲 CPU），入层后按墙钟相位续播。
     */
    private void updatePulse() {
        Animator p = anim.get(PULSE);
        if (p == null) return;
        if (active && animated) {
            if (!p.isRunning()) p.goLoop(PULSE_CYCLE_MS);
        } else if (p.isRunning()) {
            p.stop();
        }
    }

    /**
     * 入层：重挂主题监听（基类）+ 重启扫光（removeNotify 的 stopAll 停过的）
     * + 自愈 reveal（出层停摆在中途时向当前 active 目标续接并重新装配收尾回调）。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        updatePulse();
        Animator rev = anim.get(REVEAL);
        if (rev != null) {
            float target = active ? 0f : 1f;
            if (anim.getProgress(REVEAL) != target) {
                if (!active && content != null) content.setVisible(true);
                rev.go(anim.getProgress(REVEAL), target, active ? hideContent : null);
            } else if (active && content != null && anim.getProgress(REVEAL) == 0f) {
                content.setVisible(false);
            }
        }
    }

    // ==================== 尺寸与布局 ====================

    /**
     * 首选尺寸：形态相关（与 content 无关——骨架即占位，业务侧自行决定容器尺寸）。
     */
    @Override
    public Dimension getPreferredSize() {
        switch (shape) {
            case PARAGRAPH:
                return new Dimension(PARAGRAPH_PREF_W, rows * BAR_H + (rows - 1) * BAR_GAP);
            case AVATAR:
                return new Dimension(AVATAR_SIZE + AVATAR_TEXT_GAP + AVATAR_TEXT_W,
                        Math.max(AVATAR_SIZE, 2 * BAR_H + BAR_GAP));
            case IMAGE:
                return new Dimension(IMAGE_PREF_W, IMAGE_PREF_H);
            case BUTTON:
            default:
                return new Dimension(BUTTON_PREF_W, BUTTON_PREF_H);
        }
    }

    /**
     * 横向可拉伸（父容器变宽时条宽按比例重排），纵向不被拉伸（BoxLayout 读 max 分高）。
     * BUTTON 形态为固定小件：两个方向都钉在首选尺寸。
     */
    @Override
    public Dimension getMaximumSize() {
        Dimension p = getPreferredSize();
        if (shape == Shape.BUTTON) return new Dimension(p.width, p.height);
        return new Dimension(Integer.MAX_VALUE, p.height);
    }

    /** content 铺满全域。 */
    @Override
    public void doLayout() {
        super.doLayout();
        if (content != null) content.setBounds(0, 0, Math.max(0, getWidth()), Math.max(0, getHeight()));
    }

    // ==================== 骨架块几何（绘制与自检单一来源） ====================

    /**
     * 段落第 {@code row} 行（0 起）的宽度比：末行 30%，次末行 60%；
     * ≥5 行时再前一档也收 60%（AntD 100%/100%/60%/60%/30% 收尾），其余 100%。
     * 单行（rows=1）为整行。
     *
     * @param row  行下标（0 起）
     * @param rows 总行数
     * @return 宽度比 (0,1]
     */
    static float rowRatio(int row, int rows) {
        if (rows <= 1) return 1f;
        int d = rows - 1 - row;
        if (d == 0) return RATIO_TAIL;
        if (d == 1) return RATIO_MID;
        if (d == 2 && rows >= 5) return RATIO_MID;
        return 1f;
    }

    /** 一枚骨架块：圆角矩形或圆。 */
    static final class Block {
        /** 左上角 x。 */
        final int x;
        /** 左上角 y。 */
        final int y;
        /** 宽。 */
        final int w;
        /** 高。 */
        final int h;
        /** true=圆形（头像），false=圆角矩形。 */
        final boolean circle;

        Block(int x, int y, int w, int h, boolean circle) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.circle = circle;
        }

        /** 以当前 paint 填充本块（圆形走 fillOval，矩形走组件的圆角助手）。 */
        void fill(AstSkeleton host, Graphics2D g2) {
            if (w <= 0 || h <= 0) return;
            if (circle) g2.fillOval(x, y, w, h);
            else host.fillRoundRect(g2, x, y, w, h, host.radius());
        }
    }

    /**
     * 当前形态的全部骨架块（组件坐标系；未布局时按首选尺寸推算）。
     * 绘制与自检共用同一几何源，避免两套算法漂移。
     *
     * @return 骨架块列表
     */
    List<Block> blocks() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) {
            Dimension p = getPreferredSize();
            w = p.width; h = p.height;
        }
        List<Block> bs = new ArrayList<Block>();
        if (shape == Shape.PARAGRAPH) {
            for (int i = 0; i < rows; i++) {
                int bw = Math.min(w, Math.max(MIN_BAR_W, Math.round(w * rowRatio(i, rows))));
                bs.add(new Block(0, i * (BAR_H + BAR_GAP), bw, BAR_H, false));
            }
        } else if (shape == Shape.AVATAR) {
            int a = Math.max(MIN_BAR_W, Math.min(AVATAR_SIZE, h));
            bs.add(new Block(0, 0, a, a, true));
            int tx = a + AVATAR_TEXT_GAP;
            int avail = Math.max(0, w - tx);
            bs.add(new Block(tx, 0, Math.min(avail, Math.max(MIN_BAR_W, Math.round(avail * 0.66f))), BAR_H, false));
            bs.add(new Block(tx, BAR_H + BAR_GAP, Math.min(avail, Math.max(MIN_BAR_W, Math.round(avail * 0.40f))), BAR_H, false));
        } else {   // IMAGE / BUTTON：全域单块
            bs.add(new Block(0, 0, w, h, false));
        }
        return bs;
    }

    // ==================== 绘制 ====================

    /**
     * 扫光带高亮色：light 下比 fillBase 略深、dark 下略浅（均在 fillBase 邻域，
     * 与 AntD 明暗两套扫光方向一致）。
     */
    private Color sweepColor() {
        return theme().isDark()
                ? lerp(theme().getFillBase(), Color.WHITE, 0.18f)
                : lerp(theme().getFillBase(), Color.BLACK, 0.10f);
    }

    /**
     * 绘制骨架块：底色 fillBase，整体透明度 = 1-reveal（active=false 淡出）；
     * animated 时叠加自左向右的扫光渐变带（相位取 pulse 通道进度）。
     * 无文字墨，不做文字对比度断言（装饰性占位，WCAG 1.4.11 不适用于此）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        float reveal = anim.getProgress(REVEAL);
        float alpha = 1f - reveal;
        if (alpha <= 0.005f || getWidth() <= 0 || getHeight() <= 0) return;
        Graphics2D g2 = createGraphics(g);
        if (alpha < 0.995f) g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
        int radius = radius();
        Color base = theme().getFillBase();
        List<Block> bs = blocks();
        // 底色块
        g2.setColor(base);
        for (Block b : bs) b.fill(this, g2);
        // 扫光带：组件坐标系单一渐变，跨所有块统一扫过
        if (animated) {
            float phase = anim.getProgress(PULSE);
            float band = Math.max(60f, getWidth() * 0.6f);
            float cx = -band + phase * (getWidth() + 2f * band);
            Color hi = sweepColor();
            Color hi0 = new Color(hi.getRed(), hi.getGreen(), hi.getBlue(), 0);
            g2.setPaint(new java.awt.LinearGradientPaint(cx - band, 0f, cx + band, 0f,
                    new float[]{0f, 0.5f, 1f}, new Color[]{hi0, hi, hi0}));
            for (Block b : bs) b.fill(this, g2);
        }
        g2.dispose();
    }

    /**
     * content 按 reveal 透明度绘制（骨架↔内容交叉过渡的真实淡入）；
     * reveal≈0 时完全跳过。active 期间 content 已 setVisible(false)，本方法不会被走到。
     */
    @Override
    protected void paintChildren(Graphics g) {
        if (content == null || !content.isVisible()) return;
        float r = anim.getProgress(REVEAL);
        if (r >= 0.999f) { super.paintChildren(g); return; }
        if (r <= 0.001f) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(r));
        super.paintChildren(g2);
        g2.dispose();
    }

    // ==================== self-check ====================

    /** 离屏渲染（尺寸取组件当前 size）。 */
    private static BufferedImage renderOffscreen(AstSkeleton s) {
        int w = Math.max(1, s.getWidth()), h = Math.max(1, s.getHeight());
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { s.paint(gg); } finally { gg.dispose(); }
        return img;
    }

    /** 采样像素与期望色的 RGB 距离。 */
    private static int colorDist(int argb, Color c) {
        return Math.abs(((argb >> 16) & 0xFF) - c.getRed())
                + Math.abs(((argb >> 8) & 0xFF) - c.getGreen())
                + Math.abs((argb & 0xFF) - c.getBlue());
    }

    /**
     * 轮询等待条件成立（EDT 动画完成的确定性等待）。
     * 条件在 EDT 上求值（invokeAndWait）：与共享时钟的 Swing Timer 帧回调同队列串行，
     * 无跨线程读动画进度的可见性悬空（AstLoading setDelay 自检同款口径）。
     */
    private static boolean waitUntil(final Cond cond, long timeoutMs) throws InterruptedException {
        final boolean[] ok = {false};
        long deadline = System.currentTimeMillis() + timeoutMs;
        do {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { ok[0] = cond.test(); }});
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            if (ok[0]) return true;
            Thread.sleep(40);
        } while (System.currentTimeMillis() < deadline);
        return ok[0];
    }

    /** waitUntil 的条件接口（EDT 上求值）。 */
    interface Cond { boolean test(); }

    /**
     * 断言自检：四种形态首选尺寸、行数钳制与收窄模式、双主题离屏渲染（块色/圆形/末行收窄/
     * 扫光相位差）、reveal 交叉过渡与 content 可见性（含全局禁用动画的同步路径）、
     * 扫光循环启停矩阵、收尾无活跃循环（防 JVM 挂住，AstAlarmPanel 教训）。
     */
    @Override
    protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        final List<AstSkeleton> instances = new ArrayList<AstSkeleton>();
        try {
            runSelfCheck(instances);
        } finally {
            // 收尾：全部实例停止循环（goLoop 不停 JVM 挂住的 AstAlarmPanel 教训）——
            // 断言失败路径同样执行，避免真实错误被「进程不退出」掩盖。
            for (AstSkeleton s : instances) {
                s.setAnimated(false);
                s.anim.stopAll();
                Animator p = s.anim.get(PULSE);
                assert p == null || !p.isRunning() : "收尾后 " + s.getShape() + " 扫光循环不得残留";
            }
        }
    }

    /** selfCheck 主体（实例登记进 instances，由外层 finally 统一收口）。 */
    private void runSelfCheck(List<AstSkeleton> instances) {
        // ---- 构造与参数校验（全局禁用动画下进行：构造即 goLoop，IAE 半途实例无法持有，
        //      只能不让它进时钟）----
        boolean savedEnabled0 = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);
            boolean threw = false;
            try { new AstSkeleton(null); } catch (IllegalArgumentException iae) { threw = true; }
            assert threw : "null shape 构造应抛 IAE";
            threw = false;
            try { new AstSkeleton().setShape(null); } catch (IllegalArgumentException iae) { threw = true; }
            assert threw : "setShape(null) 应抛 IAE";
        } finally {
            Animator.setAnimationsEnabled(savedEnabled0);
        }

        // ---- 首选尺寸：各形态合理 ----
        AstSkeleton par = new AstSkeleton(Shape.PARAGRAPH);
        instances.add(par);
        assert par.getPreferredSize().equals(new Dimension(PARAGRAPH_PREF_W, 3 * BAR_H + 2 * BAR_GAP))
                : "段落首选应为 240x72, got " + par.getPreferredSize();
        par.setRows(5);
        assert par.getPreferredSize().height == 5 * BAR_H + 4 * BAR_GAP
                : "rows=5 高度应为 128, got " + par.getPreferredSize().height;
        par.setRows(0);
        assert par.getRows() == 1 : "rows 应钳制到 ≥1, got " + par.getRows();
        assert par.getPreferredSize().height == BAR_H : "rows=1 高度应为单行 16";
        par.setRows(3);

        AstSkeleton av = new AstSkeleton(Shape.AVATAR);
        instances.add(av);
        assert av.getPreferredSize().equals(
                new Dimension(AVATAR_SIZE + AVATAR_TEXT_GAP + AVATAR_TEXT_W, Math.max(AVATAR_SIZE, 2 * BAR_H + BAR_GAP)))
                : "头像首选尺寸不符, got " + av.getPreferredSize();
        AstSkeleton im = new AstSkeleton(Shape.IMAGE);
        instances.add(im);
        assert im.getPreferredSize().equals(new Dimension(IMAGE_PREF_W, IMAGE_PREF_H))
                : "图片首选应为 240x160, got " + im.getPreferredSize();
        AstSkeleton bt = new AstSkeleton(Shape.BUTTON);
        instances.add(bt);
        assert bt.getPreferredSize().equals(new Dimension(BUTTON_PREF_W, BUTTON_PREF_H))
                : "按钮首选应为 80x32, got " + bt.getPreferredSize();
        // 最大尺寸口径：横向可拉伸、纵向钉首选；BUTTON 双向钉
        assert par.getMaximumSize().width == Integer.MAX_VALUE
                && par.getMaximumSize().height == par.getPreferredSize().height
                : "段落 max 应横向可拉伸纵向钉首选";
        assert bt.getMaximumSize().equals(bt.getPreferredSize()) : "按钮 max 应双向钉首选";

        // ---- 行宽收窄模式（AntD 100/100/60/60/30 收尾）----
        assert rowRatio(0, 1) == 1f : "单行应为整行";
        assert rowRatio(0, 3) == 1f && rowRatio(1, 3) == RATIO_MID && rowRatio(2, 3) == RATIO_TAIL
                : "3 行应为 100/60/30";
        assert rowRatio(0, 5) == 1f && rowRatio(1, 5) == 1f
                && rowRatio(2, 5) == RATIO_MID && rowRatio(3, 5) == RATIO_MID && rowRatio(4, 5) == RATIO_TAIL
                : "5 行应为 100/100/60/60/30";

        // ---- 双主题离屏渲染：块色/几何/末行收窄 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                Color base = theme().getFillBase();
                // 骨架块对页面底（fillBlank）须可感知（ΔRGB ≥ 8；装饰性不断言 WCAG 对比度）
                assert Math.abs(base.getRed() - theme().getFillBlank().getRed())
                        + Math.abs(base.getGreen() - theme().getFillBlank().getGreen())
                        + Math.abs(base.getBlue() - theme().getFillBlank().getBlue()) >= 8
                        : tn + " fillBase 对 fillBlank 应可感知";
                // 扫光高亮色与底色显著不同（明暗两方向）
                assert Math.abs(sweepColor().getRed() - base.getRed())
                        + Math.abs(sweepColor().getGreen() - base.getGreen())
                        + Math.abs(sweepColor().getBlue() - base.getBlue()) >= 15
                        : tn + " 扫光色应与 fillBase 显著不同";

                AstSkeleton sp = new AstSkeleton(Shape.PARAGRAPH);
                instances.add(sp);
                sp.setAnimated(false);                    // 静态渲染，像素断言不被扫光污染
                sp.setSize(sp.getPreferredSize());
                BufferedImage img = renderOffscreen(sp);
                // 首行（100%）中点 = fillBase
                int px = img.getRGB(img.getWidth() / 2, BAR_H / 2);
                assert colorDist(px, base) <= 10
                        : tn + " 段落首行中点应为 fillBase, px=" + Integer.toHexString(px);
                // 末行（30%）右侧超出收窄宽 → 透明
                int tailW = Math.round(img.getWidth() * RATIO_TAIL);
                int alphaTail = (img.getRGB(Math.min(img.getWidth() - 1, tailW + 20),
                        2 * (BAR_H + BAR_GAP) + BAR_H / 2) >>> 24) & 0xFF;
                assert alphaTail < 30
                        : tn + " 末行收窄右侧应无墨迹, alpha=" + alphaTail;
                // 次行（60%）右端同样无墨
                int midW = Math.round(img.getWidth() * RATIO_MID);
                int alphaMid = (img.getRGB(Math.min(img.getWidth() - 1, midW + 20),
                        (BAR_H + BAR_GAP) + BAR_H / 2) >>> 24) & 0xFF;
                assert alphaMid < 30 : tn + " 次行收窄右侧应无墨迹, alpha=" + alphaMid;

                // 头像：圆块中心有墨，右侧两行矩形有墨
                AstSkeleton sa = new AstSkeleton(Shape.AVATAR);
                instances.add(sa);
                sa.setAnimated(false);
                sa.setSize(sa.getPreferredSize());
                BufferedImage imgA = renderOffscreen(sa);
                int center = AVATAR_SIZE / 2;
                assert colorDist(imgA.getRGB(center, center), base) <= 10
                        : tn + " 头像圆块中心应为 fillBase";
                int tx = AVATAR_SIZE + AVATAR_TEXT_GAP;
                assert colorDist(imgA.getRGB(tx + 10, BAR_H / 2), base) <= 10
                        : tn + " 头像右侧首行矩形应为 fillBase";
                // 圆块对角（圆外）应无墨：块 bounding box 的角落
                int cornerA = (imgA.getRGB(2, 2) >>> 24) & 0xFF;
                assert cornerA < 30 : tn + " 圆块 bounding 角落应在圆外无墨, alpha=" + cornerA;

                // 图片 / 按钮：中心 fillBase
                for (AstSkeleton s2 : new AstSkeleton[]{new AstSkeleton(Shape.IMAGE), new AstSkeleton(Shape.BUTTON)}) {
                    instances.add(s2);
                    s2.setAnimated(false);
                    s2.setSize(s2.getPreferredSize());
                    BufferedImage img2 = renderOffscreen(s2);
                    assert colorDist(img2.getRGB(img2.getWidth() / 2, img2.getHeight() / 2), base) <= 10
                            : tn + " " + s2.getShape() + " 中心应为 fillBase";
                }
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "AstSkeleton 自检应恢复原主题现场";

        // ---- 扫光：相位推进产生可见墨色变化（运动证明） ----
        AstSkeleton sw = new AstSkeleton(Shape.PARAGRAPH);
        instances.add(sw);
        sw.setSize(sw.getPreferredSize());
        sw.anim.get(PULSE).stop();
        sw.anim.setProgress(PULSE, 0.15f);            // 扫光带在画布左侧外/边缘
        BufferedImage sweepA = renderOffscreen(sw);
        sw.anim.setProgress(PULSE, 0.50f);            // 扫光带中心扫过画布中央
        BufferedImage sweepB = renderOffscreen(sw);
        int cxA = sweepA.getRGB(sweepA.getWidth() / 2, BAR_H / 2);
        int cxB = sweepB.getRGB(sweepB.getWidth() / 2, BAR_H / 2);
        assert Math.abs(((cxB >> 16) & 0xFF) - ((cxA >> 16) & 0xFF))
                + Math.abs(((cxB >> 8) & 0xFF) - ((cxA >> 8) & 0xFF))
                + Math.abs((cxB & 0xFF) - (cxA & 0xFF)) >= 10
                : "扫光不同相位首行中点墨色应有显著差异";

        // ---- 循环启停矩阵（同步状态断言，无需 EDT）----
        AstSkeleton an = new AstSkeleton();
        instances.add(an);
        assert an.anim.has(PULSE) && an.anim.has(REVEAL) : "pulse/reveal 通道应已注册";
        assert an.isActive() && an.isAnimated() : "默认应 active+animated";
        assert an.anim.get(PULSE).isRunning() : "默认 active 下扫光循环应运行";
        an.setActive(false);
        assert !an.anim.get(PULSE).isRunning() : "setActive(false) 后扫光应停止";
        an.setActive(true);
        assert an.anim.get(PULSE).isRunning() : "setActive(true) 后扫光应恢复";
        an.setAnimated(false);
        assert !an.anim.get(PULSE).isRunning() : "setAnimated(false) 后扫光应停止";
        an.setAnimated(true);
        assert an.anim.get(PULSE).isRunning() : "setAnimated(true) 后扫光应恢复";

        // ---- active 切换与 content 可见性（真实动画路径：EDT 时钟驱动，轮询等完成）----
        final AstLabelLike content = new AstLabelLike();
        an.setContent(content);
        assert !content.isVisible() : "active 期间 content 应不可见";
        assert an.getContent() == content : "getContent 应返回设置组件";
        an.setActive(false);
        assert content.isVisible() : "setActive(false) 后 content 应立即可见（过渡期按 reveal alpha 绘制）";
        try {
            assert waitUntil(new Cond() { public boolean test() { return an.anim.getProgress(REVEAL) >= 1f; } }, 2000)
                    : "reveal 应在 200ms 过渡后到达 1";
        } catch (InterruptedException e) { throw new RuntimeException(e); }
        // 骨架淡出后：块位不再有骨架墨迹（reveal=1 时 paintComponent 全跳过）
        an.setAnimated(false);
        an.setSize(an.getPreferredSize());
        an.doLayout();
        BufferedImage goneImg = renderOffscreen(an);
        assert ((goneImg.getRGB(goneImg.getWidth() / 2, BAR_H / 2) >>> 24) & 0xFF) < 30
                : "reveal=1 后骨架块位置应无墨迹";
        assert content.getBounds().equals(new Rectangle(0, 0, an.getWidth(), an.getHeight()))
                : "content 应铺满全域, bounds=" + content.getBounds();

        an.setActive(true);
        try {
            final AstSkeleton anRef = an;
            final AstLabelLike cRef = content;
            assert waitUntil(new Cond() { public boolean test() { return !cRef.isVisible(); } }, 2000)
                    : "reveal 落 0 后 content 应被隐藏";
            assert anRef.anim.getProgress(REVEAL) == 0f : "reveal 应回到 0";
        } catch (InterruptedException e) { throw new RuntimeException(e); }

        // ---- 全局禁用动画路径：切换同步生效（go 跳终值 + 回调即触发）----
        boolean savedEnabled = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);
            AstSkeleton dis = new AstSkeleton();
            instances.add(dis);
            assert !dis.anim.get(PULSE).isRunning() : "禁用模式下 goLoop 不进入播放态";
            AstLabelLike c2 = new AstLabelLike();
            dis.setContent(c2);
            assert !c2.isVisible() : "禁用模式 active 下 content 仍应不可见";
            dis.setActive(false);
            assert c2.isVisible() && dis.anim.getProgress(REVEAL) == 1f
                    : "禁用模式 setActive(false) 应同步完成淡入";
            dis.setActive(true);
            assert !c2.isVisible() && dis.anim.getProgress(REVEAL) == 0f
                    : "禁用模式 setActive(true) 应同步隐藏 content 并复位骨架";
        } finally {
            Animator.setAnimationsEnabled(savedEnabled);
        }

        // ---- setContent(null) 移除 ----
        an.setContent(null);
        assert an.getContent() == null : "setContent(null) 应清除 content";
        boolean stillChild = false;
        for (Component c : an.getComponents()) if (c == content) stillChild = true;
        assert !stillChild : "setContent(null) 后旧 content 不应再是子组件";

        System.out.println("AstSkeleton self-check OK");
    }

    /** 自检用轻量内容组件（不依赖 JLabel 文字度量，可见性/布局断言友好）。 */
    private static final class AstLabelLike extends JComponent {
        AstLabelLike() { setOpaque(false); }
    }

    /**
     * 自检入口：对默认骨架执行 {@code selfCheck}。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstSkeleton host = new AstSkeleton();
        try {
            host.selfCheck();
        } finally {
            host.anim.stopAll();   // 宿主实例的扫光循环同样收口（goLoop 不停 JVM 挂住）
        }
    }
}
