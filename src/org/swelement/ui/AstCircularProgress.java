package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * 环形进度 — Radiance 风格 CircularProgress 的 Swing 自绘实现（mac 批 3）。
 * <p>
 * 两种模式：
 * <ul>
 *   <li><b>确定态</b>：{@link #setValue(int)} 设定 0~100，圆弧从 12 点钟方向顺时针
 *       按角度插值（300ms easeOut，走 {@code goTo/playTo} 可中断续接）</li>
 *   <li><b>不确定态</b>：{@link #setIndeterminate(boolean)} 开启后以 {@code goLoop}
 *       循环旋转一段固定弧（共享 AnimationClock 驱动，回调在 EDT）</li>
 * </ul>
 * <p>
 * <b>旋转不自停</b>：{@code goLoop} 是无限循环，组件不会自行停止，停止一律走组件 API
 * （{@link #setIndeterminate(boolean)} 关）。全局动画禁用时（{@code Animator.setAnimationsEnabled(false)}
 * 或系统属性 {@code swelement.animation=false}）循环只落静态首帧（相位 0）、不进入共享时钟，
 * 同样不会自停，仍须经组件 API 收口。</p>
 * <p>
 * 颜色全部取主题 token：弧段 {@code theme().getPrimary()}，轨道
 * {@code theme().getBorderLight()}；环无圆角概念。
 * 非文字图形（环弧），不做 WCAG 4.5:1 文字对比度断言（规范豁免，同 AstLoading 指示器）。
 * <p>
 * 绘制与布局解耦（同 AstCloseButton）：渲染以实际组件尺寸为准，
 * {@link #setDiameter(int)} / {@link #setStroke(int)} 只影响首选尺寸与描边宽度。
 */
public class AstCircularProgress extends AstDisplayComponent {

    /** 不确定态旋转周期（ms/圈） */
    private static final int SPIN_CYCLE_MS = 1000;
    /** 不确定态弧段跨度（度） */
    private static final float INDETERMINATE_SWEEP = 100f;
    /** 最小外径（px） */
    private static final int MIN_DIAMETER = 16;

    /** 目标进度值（0~100） */
    private int value;
    /** 是否不确定态 */
    private boolean indeterminate;
    /** 环外径（px） */
    private int diameter = 40;
    /** 描边宽度（px） */
    private int stroke = 4;

    /**
     * 初始化：注册弧段插值（fill）与不确定态旋转（spin，循环）动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("fill", theme().getAnimSlow(), Easing::easeOut); // S-10：弧段插值=slow（原 300）
        anim.register("spin", SPIN_CYCLE_MS, Easing::linear);
    }

    /**
     * 创建默认环形进度（外径 40、描边 4、值 0、确定态）。
     */
    public AstCircularProgress() {
        setPreferredSize(new Dimension(diameter + 4, diameter + 4));
    }

    // ==================== 公开 API ====================

    /**
     * 获取当前进度值。
     *
     * @return 进度值（0~100）
     */
    public int getValue() { return value; }

    /**
     * 设置进度值（0~100，超范围自动钳制），触发 300ms 角度插值动画。
     * 不确定态下只记录目标值（切换回确定态时生效），不驱动弧段。
     *
     * @param v 目标进度值
     */
    public void setValue(int v) {
        value = Math.max(0, Math.min(100, v));
        if (!indeterminate) anim.goTo("fill", value / 100f);
        repaint();
    }

    /**
     * 是否处于不确定态。
     *
     * @return true 表示不确定态
     */
    public boolean isIndeterminate() { return indeterminate; }

    /**
     * 切换确定/不确定态。
     * <ul>
     *   <li>开启：启动 {@code goLoop} 旋转循环（重复调用幂等）</li>
     *   <li>关闭：停止循环，弧段从当前插值续接回目标进度</li>
     * </ul>
     *
     * @param b true 进入不确定态
     */
    public void setIndeterminate(boolean b) {
        if (indeterminate == b) return;
        indeterminate = b;
        if (b) {
            anim.get("spin").goLoop(SPIN_CYCLE_MS);
        } else {
            anim.get("spin").stop();
            anim.goTo("fill", value / 100f);
        }
        repaint();
    }

    /**
     * 设置环外径（px），影响首选尺寸；最小 16，非法值抛 {@link IllegalArgumentException}。
     *
     * @param d 环外径
     */
    public void setDiameter(int d) {
        if (d < MIN_DIAMETER) {
            throw new IllegalArgumentException("diameter must be >= " + MIN_DIAMETER + ": " + d);
        }
        if (stroke > d / 2) stroke = d / 2; // 描边随直径收窄，保持环可见
        diameter = d;
        setPreferredSize(new Dimension(diameter + 4, diameter + 4));
        revalidate();
        repaint();
    }

    /**
     * 获取环外径（px）。
     *
     * @return 环外径
     */
    public int getDiameter() { return diameter; }

    /**
     * 设置描边宽度（px）。范围 [1, diameter/2]，越界抛 {@link IllegalArgumentException}。
     *
     * @param s 描边宽度
     */
    public void setStroke(int s) {
        if (s < 1 || s > diameter / 2) {
            throw new IllegalArgumentException("stroke must be in [1, " + (diameter / 2) + "]: " + s);
        }
        stroke = s;
        repaint();
    }

    /**
     * 获取描边宽度（px）。
     *
     * @return 描边宽度
     */
    public int getStroke() { return stroke; }

    // ==================== 绘制 ====================

    /** 轨道底色（Wave3 ⑥ N6，1.4.11 ≥3:1）：轨道族 token {@code getTrackBg()}——
     *  原 borderLighter 直用对白底仅 1.16:1（dark 1.53:1）；本组件无文字，轨道+弧段
     *  是进度的唯一载体。与 AstProgress 统一。 */
    private Color trackColor() { return theme().getTrackBg(); }

    /** 轨道对照面：轨道色合成到卡片面（fillBlank）后的实际可见色。 */
    private Color trackRef() {
        return org.swelement.core.ElementTheme.composite(trackColor(), theme().getFillBlank());
    }

    /**
     * 弧段 ink（Wave3 ⑥ N6 重派生）：primary 派生到对轨道 ≥3.0:1（WCAG 1.4.11）。
     * <p>弧段角度是进度值的唯一载体（本组件无文字）→ 图形必需元素。
     * N6 后轨道为中灰派生墨：light 下 ensureContrast 会推向白侧（近白弧段观感错误），
     * 唯一正确方向是向黑深化（×0.9 循环，checkedFill 先例，与 AstProgress.barInk
     * 同族观感）；dark 下轨道偏暗，ensureContrast 自动向白分支（亮蓝弧段）。</p>
     *
     * @return 派生后的弧段 ink
     */
    private Color arcInk() {
        if (theme().isDark()) {
            return org.swelement.core.ElementTheme.ensureContrastMemo(
                    theme().getPrimary(), trackRef(), 3.0f);
        }
        Color c = theme().getPrimary();
        int guard = 0;
        while (org.swelement.core.ElementTheme.contrastRatio(c, trackRef()) < 3.0f && guard++ < 16) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        return c;
    }

    /**
     * 返回首选尺寸：环外径 + 四周 2px 余量。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(diameter + 4, diameter + 4); }

    /**
     * 最小尺寸 = 首选尺寸（环形进度不压缩）。
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 绘制环形进度：轨道整圆 + 主色弧段（确定态按插值角度，不确定态旋转弧段）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        int eff = Math.min(w, h);
        if (eff <= 0) return;
        Graphics2D g2 = createGraphics(g);
        int cx = w / 2, cy = h / 2;
        float strokeW = Math.min(stroke, Math.max(1, eff / 4));
        float radius = eff / 2f - strokeW / 2f - 1f; // 留 1px 防 AA 裁边
        Rectangle2D.Float bounds = new Rectangle2D.Float(
                cx - radius, cy - radius, radius * 2f, radius * 2f);

        // 轨道整圆（getTrackBg 轨道族 token，Wave3 ⑥ N6：与 AstProgress 统一）
        g2.setColor(trackColor());
        g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height, 0, 360,
                Arc2D.OPEN));

        // 主色弧段（arcInk 派生色：对轨道 ≥3.0:1）
        g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(arcInk());
        if (indeterminate) {
            float phase = anim.getProgress("spin"); // [0,1) 循环相位
            float start = 90f - phase * 360f;       // 12 点钟起顺时针旋转
            g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height,
                    start, -INDETERMINATE_SWEEP, Arc2D.OPEN));
        } else {
            float sweep = anim.getProgress("fill") * 360f;
            if (sweep > 0.01f) { // 0 值不落笔（round cap 在 extent→0 时会画出圆点）
                g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height,
                        90f, -sweep, Arc2D.OPEN));
            }
        }
        g2.dispose();
    }

    // ==================== 自检 ====================

    /**
     * 自检（五组断言；非文字图形不做对比度）：
     * ① 值语义（钳制、getDiameter/getStroke）；
     * ② 确定态角度断言（禁用动画直接落值：value 0/50/100 → 弧角 0/180/360）；
     * ③ 不确定态（goLoop 播放/停止、重入幂等）；
     * ④ 绘制级（离屏渲染：0 无主色像素、50 < 100 的主色像素量、不确定态有主色像素）；
     * ⑤ 参数校验（setDiameter/setStroke 非法值抛异常）。
     */
    @Override
    protected void selfCheck() {
        AstCircularProgress cp = this;

        // ---- 组①：值语义 ----
        assert cp.getValue() == 0 : "初始值应为 0";
        assert !cp.isIndeterminate() : "初始应为确定态";
        assert cp.getPreferredSize().width == 44 : "默认首选 44x44, got " + cp.getPreferredSize();
        cp.setValue(150);
        assert cp.getValue() == 100 : "超上限应钳制为 100";
        cp.setValue(-5);
        assert cp.getValue() == 0 : "负值应钳制为 0";

        // ---- 组②：确定态角度断言（禁用动画 → goTo 同步落终值）----
        boolean prevEnabled = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            cp.setValue(0);
            assert fillSweep(cp) == 0f : "value=0 → 弧角 0, got " + fillSweep(cp);
            cp.setValue(50);
            assert fillSweep(cp) == 180f : "value=50 → 弧角 180, got " + fillSweep(cp);
            cp.setValue(100);
            assert fillSweep(cp) == 360f : "value=100 → 弧角 360, got " + fillSweep(cp);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
        }

        // ---- 组③：不确定态（动画启用下断言播放/停止）----
        cp.setValue(60);
        cp.setIndeterminate(true);
        assert cp.isIndeterminate() : "isIndeterminate 应为 true";
        assert cp.anim.get("spin").isRunning() : "不确定态应启动 goLoop 旋转";
        cp.setIndeterminate(true); // 重入幂等
        assert cp.anim.get("spin").isRunning() : "重复开启不应中断旋转";
        cp.setIndeterminate(false);
        assert !cp.isIndeterminate() && !cp.anim.get("spin").isRunning()
                : "关闭后旋转应停止";
        assert cp.anim.get("fill").isRunning() : "关闭后应续接回目标进度的角度插值";
        cp.anim.get("fill").stop();

        // ---- 组④：绘制级断言（离屏渲染）----
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            cp.setValue(0);
            cp.setSize(cp.getPreferredSize());
            BufferedImage b0 = render(cp);
            assert countPrimary(cp, b0) == 0 : "value=0 不应出现主色弧段像素, got " + countPrimary(cp, b0);
            cp.setValue(50);
            BufferedImage b50 = render(cp);
            int p50 = countPrimary(cp, b50);
            cp.setValue(100);
            BufferedImage b100 = render(cp);
            int p100 = countPrimary(cp, b100);
            assert p50 > 0 : "value=50 应有主色弧段";
            assert p100 > p50 * 1.5f : "value=100 主色像素应明显多于 50, p50=" + p50 + " p100=" + p100;
            // 主色取自主题 primary（token 断言：弧段像素应接近主题主色）
            assert p100 > 100 : "整环主色像素应充足, got " + p100;
            // 不确定态绘制
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
            cp.setIndeterminate(true);
            BufferedImage bInd = render(cp);
            assert countPrimary(cp, bInd) > 0 : "不确定态应绘制旋转弧段";
            cp.setIndeterminate(false);
            cp.anim.get("fill").stop();
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevEnabled);
        }

        // ---- 组⑤：参数校验 ----
        boolean threw = false;
        try { cp.setDiameter(MIN_DIAMETER - 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setDiameter(<16) 应抛异常";
        cp.setDiameter(64);
        assert cp.getDiameter() == 64 && cp.getPreferredSize().width == 68 : "setDiameter(64) 生效";
        threw = false;
        try { cp.setStroke(0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setStroke(0) 应抛异常";
        threw = false;
        try { cp.setStroke(cp.getDiameter() / 2 + 1); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "setStroke(>diameter/2) 应抛异常";
        cp.setStroke(6);
        assert cp.getStroke() == 6 : "setStroke(6) 生效";
        cp.setDiameter(40); // 恢复默认

        // ---- 双主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：主色弧段 vs 相邻轨道（对绘制实际使用的色断言）----
        // 轨道 token 带 alpha 时先合成到卡片面（fillBlank）再作对照面
        String savedCpTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                Color trackRef = cp.trackRef();
                assertContrast(cp.arcInk(), trackRef, tn + " progress 弧段 on 轨道", 3.0f);
                // Wave3 ⑥ N6：轨道本身对卡片面 ≥3:1（原 borderLighter 直用 1.16/1.53 不达标）
                assertContrast(cp.trackColor(), theme().getFillBlank(),
                        tn + " circular 轨道 on 卡片面 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCpTheme);
        }
        assert savedCpTheme.equals(theme().getName()) : "AstCircularProgress 自检应恢复原主题现场";

        System.out.println("AstCircularProgress self-check OK");
    }

    /** 当前弧段角度（度）：fill 插值 × 360。 */
    private static float fillSweep(AstCircularProgress cp) {
        return cp.anim.getProgress("fill") * 360f;
    }

    /** 离屏渲染组件。 */
    private static BufferedImage render(AstCircularProgress cp) {
        BufferedImage bi = new BufferedImage(Math.max(1, cp.getWidth()),
                Math.max(1, cp.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { cp.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 统计接近弧段实际绘制色（arcInk 派生色）且不透明的像素数（抗锯齿按容差计入）。 */
    private static int countPrimary(AstCircularProgress cp, BufferedImage img) {
        Color p = cp.arcInk();
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - p.getRed()) <= 30 && Math.abs(g - p.getGreen()) <= 30
                        && Math.abs(b - p.getBlue()) <= 30) n++;
            }
        return n;
    }

    /**
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstCircularProgress().selfCheck();
    }
}
