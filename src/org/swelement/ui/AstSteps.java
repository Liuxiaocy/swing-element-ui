package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstAbstractComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * 步骤条 — Element UI Steps 的 Java 实现。
 * 横向步骤：完成(WARNING 勾)/进行中(PROIMARY)/等待(边框灰)三种状态。
 *
 * 用法：
 *   List<String> steps = Arrays.asList("填写信息", "确认订单", "支付", "完成");
 *   AstSteps s = new AstSteps(steps);
 *   s.setCurrent(2); // 当前在"支付"
 *   s.setStepClickListener(idx -> System.out.println("点击第 " + idx));
 *
 * 设计：圆形节点(28px) + 标签 + 连接线。
 * - 已完成节点：SUCCESS 填充 + 白色对勾
 * - 进行中节点：PRIMARY 填充 + 高对比度数字（pickTextColorForBg 自动选择），外加 PRIMARY 描边光环
 * - 等待节点：白底 BORDER_BASE 描边 + TEXT_REGULAR 数字
 * 连接线：已完成段 SUCCESS 填充，未完成段 BORDER_BASE。
 * 标签：已完成/进行中 TEXT_PRIMARY，等待 TEXT_REGULAR。
 */
public class AstSteps extends AstAbstractComponent {
    public enum Direction { HORIZONTAL, VERTICAL }

    /** 单步状态（Element Plus 对齐）。显式设置后覆盖由 {@code current} 推导出的状态。 */
    public enum Status { WAIT, PROCESS, FINISH, ERROR, SUCCESS }

    private final List<String> steps = new ArrayList<String>();
    private final List<Status> statuses = new ArrayList<Status>();          // 与 steps 等长，元素可为 null
    private final List<AstIcon.Type> icons = new ArrayList<AstIcon.Type>();  // 与 steps 等长，元素可为 null
    private int current = 0;          // 当前进行中的步骤索引
    private Direction direction = Direction.HORIZONTAL;
    private boolean simple = false;   // 简洁风格：节点退化为小圆点，不画数字/对勾/图标
    private Consumer<Integer> stepClickListener;
    /** 切换动画的插值起点（上一次的 current）；-1 表示无需插值。 */
    private int switchFrom = -1;

    private static final int NODE_D = 28;      // 节点直径
    private static final int NODE_GAP = 8;       // 节点与连线间距
    private static final int LABEL_GAP = 8;      // 节点与标签间距
    private static final int FONT_NODE = 14;      // 节点数字
    private static final int FONT_LABEL = 14;    // 标签
    private static final int LINE_W = 2;          // 连接线宽
    private static final int SIMPLE_DOT_D = 8;        // 简洁风格圆点直径
    private static final int SIMPLE_DOT_ACTIVE_D = 10; // 简洁风格进行中圆点直径
    private static final int SIMPLE_LINE_W = 1;       // 简洁风格连线宽
    private static final int LABEL_H = 20;            // 标签行高（字号 14 的行高 + 余量），用于预留高度
    /** 步骤切换动画时长（ms）：节点底色与连接线在这段时间内从旧状态过渡到新状态。 */
    public static final int SWITCH_MS = 260;

    public AstSteps(List<String> steps) {
        setSteps0(steps);
    }

    @Override
    protected void initComponent() {
        super.initComponent();
        // 初值设为 1f = 「已完成过渡」，这样未发生切换时绘制的就是当前状态本身；
        // setCurrent 时 go(0→1)，绘制便在「旧 current 的配色」与「新 current 的配色」之间插值。
        anim.register("switch", SWITCH_MS, Easing::easeOut);
        anim.setProgress("switch", 1f);
    }

    private void setSteps0(List<String> steps) {
        if (steps == null) throw new IllegalArgumentException("steps must not be null");
        if (steps.isEmpty()) throw new IllegalArgumentException("steps must not be empty");
        for (String s : steps) if (s == null) throw new IllegalArgumentException("step must not be null");
        this.steps.clear();
        this.steps.addAll(steps);
        // 步骤列表整体替换 → 显式状态与图标一并清空（长度与 steps 对齐）
        this.statuses.clear();
        this.icons.clear();
        for (int i = 0; i < steps.size(); i++) { statuses.add(null); icons.add(null); }
    }

    public void setSteps(List<String> steps) {
        setSteps0(steps);
        // 步骤列表整体替换 → 当前步进含义已变，重置为 0
        this.current = 0;
        this.switchFrom = -1;
        revalidate(); repaint();
    }

    public void setCurrent(int idx) {
        if (idx < 0 || idx >= steps.size())
            throw new IndexOutOfBoundsException("current out of range: " + idx);
        if (idx != this.current) {
            this.switchFrom = this.current;
            this.current = idx;
            anim.go("switch", 0f, 1f);   // 0=旧状态配色，1=新状态配色
        }
        repaint();
    }

    /** 前进到下一步。已经是最后一步时不做任何事并返回 false。 */
    public boolean next() {
        if (current >= steps.size() - 1) return false;
        setCurrent(current + 1);
        return true;
    }

    /** 回退到上一步。已经是第一步时不做任何事并返回 false。 */
    public boolean prev() {
        if (current <= 0) return false;
        setCurrent(current - 1);
        return true;
    }

    /** 步骤总数。 */
    public int getStepCount() { return steps.size(); }

    /** 是否还有下一步 / 上一步（便于 Demo 控制按钮可用性）。 */
    public boolean hasNext() { return current < steps.size() - 1; }
    public boolean hasPrev() { return current > 0; }

    public int getCurrent() { return current; }

    public void setDirection(Direction d) {
        if (d == null) throw new IllegalArgumentException("direction must not be null");
        this.direction = d;
        revalidate(); repaint();
    }

    public void setStepClickListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.stepClickListener = l;
    }

    // ---------- P3.3：状态 / 图标 / 简洁风格 ----------

    /** 设置第 idx 步的显式状态；传 {@code null} 表示清空，回落到由 {@code current} 推导。 */
    public void setStepStatus(int idx, Status s) {
        checkIndex(idx);
        statuses.set(idx, s);
        repaint();
    }

    /** 获取第 idx 步的显式状态；未设置返回 {@code null}。 */
    public Status getStepStatus(int idx) {
        checkIndex(idx);
        return statuses.get(idx);
    }

    /** 设置第 idx 步的图标；传 {@code null} 还原为序号/对勾。图标优先于默认内容绘制。 */
    public void setStepIcon(int idx, AstIcon.Type t) {
        checkIndex(idx);
        icons.set(idx, t);
        revalidate();
        repaint();
    }

    /** 获取第 idx 步的图标；未设置返回 {@code null}。 */
    public AstIcon.Type getStepIcon(int idx) {
        checkIndex(idx);
        return icons.get(idx);
    }

    /** 简洁风格：节点退化为小圆点、连线为细线，不画数字/对勾/图标。 */
    public void setSimple(boolean b) {
        this.simple = b;
        revalidate();
        repaint();
    }
    public boolean isSimple() { return simple; }

    /**
     * 解析第 idx 步的最终状态：显式 status 优先（覆盖 current 推导），
     * 否则 i&lt;current→FINISH、i==current→PROCESS、i&gt;current→WAIT。
     * 包内可见，供 selfCheck 行为断言。
     */
    Status resolveStatus(int idx) { return resolveStatus(idx, current); }

    /** 按指定的 current 推导状态（切换动画需要用旧 current 再算一次，作为插值起点）。 */
    Status resolveStatus(int idx, int cur) {
        Status s = statuses.get(idx);
        if (s != null) return s;
        if (idx < cur) return Status.FINISH;
        if (idx == cur) return Status.PROCESS;
        return Status.WAIT;
    }

    /**
     * 切换动画进度：0=旧状态，1=新状态。
     * 初始为 1f（未发生切换时绘制当前状态本身），setCurrent 后由 anim 驱动 0→1。
     */
    float switchP() { return anim.getProgress("switch"); }

    /** 节点圆底色（按状态）。WAIT 为白底 + 边框，由调用方另行描边。 */
    private Color nodeFill(Status st) {
        switch (st) {
            case FINISH: case SUCCESS: return theme().getSuccess();
            case PROCESS:              return theme().getPrimary();
            case ERROR:                return theme().getDanger();
            default:                   return Color.WHITE;
        }
    }

    /** 节点底色（含切换过渡）：从「旧 current 推导的配色」插值到「新 current 的配色」。 */
    private Color nodeFillFor(int i, Status st) {
        Color now = nodeFill(st);
        if (switchFrom < 0 || switchFrom == current) return now;
        float p = switchP();
        if (p >= 1f) return now;
        return lerp(nodeFill(resolveStatus(i, switchFrom)), now, p);
    }

    private Color lineColor(Status st) {
        boolean done = st == Status.FINISH || st == Status.SUCCESS;
        return done ? theme().getSuccess() : theme().getBorderBase();
    }

    /** 连接线颜色（含切换过渡）。 */
    private Color lineColorFor(int i) {
        Color now = lineColor(resolveStatus(i));
        if (switchFrom < 0 || switchFrom == current) return now;
        float p = switchP();
        if (p >= 1f) return now;
        return lerp(lineColor(resolveStatus(i, switchFrom)), now, p);
    }

    private void checkIndex(int idx) {
        if (idx < 0 || idx >= steps.size())
            throw new IndexOutOfBoundsException("step index out of range: " + idx);
    }

    @Override public Dimension getPreferredSize() {
        int n = steps.size();
        if (direction == Direction.HORIZONTAL) {
            int w = n * NODE_D + (n - 1) * (60 + 2 * NODE_GAP); // 连线 60px
            // 高度必须容得下「节点 + LABEL_GAP + 一行标签」。
            // 此前写死 `NODE_D + 24`（52）与 `SIMPLE_H`（24），而标签基线算到 40 还要再加字高，
            // 于是标签被容器裁掉；简洁风格 24px 更是把文字整个画到组件外面。
            return new Dimension(Math.max(w, n * (NODE_D + 80)), labelTopY() + LABEL_H + 2);
        } else {
            int node = simple ? SIMPLE_DOT_D : NODE_D;
            int seg = simple ? 20 : 28;
            int h = n * node + (n - 1) * (seg + 2 * NODE_GAP);
            return new Dimension(200, h);
        }
    }

    /** 横向布局：节点半径（简洁风格是小圆点，半径更小）。 */
    private int hNodeRadius() { return simple ? SIMPLE_DOT_ACTIVE_D / 2 : NODE_D / 2; }

    /** 横向布局：节点中心 Y。 */
    private int hNodeCenterY() { return hNodeRadius() + 4; }

    /** 横向布局：标签文字**顶端** Y（= 节点底 + LABEL_GAP）。注意不是基线。 */
    private int labelTopY() { return hNodeCenterY() + hNodeRadius() + LABEL_GAP; }

    /**
     * 横向标签基线 Y。paint 与自检共用同一个来源，保证「文字不与节点圆重叠」这条
     * 不变量可被断言 —— 之前 paint 直接把「标签顶端」当基线用（漏了 {@code getAscent()}），
     * 14px 字的上沿落在节点底之上，所以文字压住了圆形。
     */
    int hLabelBaseline(FontMetrics fm) { return labelTopY() + fm.getAscent(); }
    @Override public Dimension getMinimumSize() { return new Dimension(NODE_D, NODE_D); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        if (direction == Direction.HORIZONTAL) paintHorizontal(g2);
        else paintVertical(g2);
        g2.dispose();
    }

    private void paintHorizontal(Graphics2D g2) {
        int w = getWidth();
        int n = steps.size();
        int segW = (n > 1) ? (w - n * NODE_D) / (n - 1) : 0;
        int centerY = hNodeCenterY();
        int labelTop = labelTopY();
        for (int i = 0; i < n; i++) {
            int cx = i * (NODE_D + segW) + NODE_D / 2;
            paintNodeAndLabel(g2, i, cx, centerY, cx, labelTop, true);
            // 连接线（到下一节点）
            if (i < n - 1) {
                int x1 = cx + NODE_D / 2 + NODE_GAP;
                int x2 = (i + 1) * (NODE_D + segW) + NODE_D / 2 - NODE_D / 2 - NODE_GAP;
                g2.setColor(lineColorFor(i));
                g2.setStroke(new BasicStroke(simple ? SIMPLE_LINE_W : LINE_W));
                g2.drawLine(x1, centerY, x2, centerY);
            }
        }
    }

    private void paintVertical(Graphics2D g2) {
        int n = steps.size();
        int cx = NODE_D / 2 + 4;
        int segH = simple ? 24 : 36;
        int startY = NODE_D / 2 + 4;
        for (int i = 0; i < n; i++) {
            int cy = startY + i * (NODE_D + segH);
            paintNodeAndLabel(g2, i, cx, cy, cx + NODE_D / 2 + LABEL_GAP, cy - NODE_D / 2 + 2, false);
            // 竖向连线
            if (i < n - 1) {
                int y1 = cy + NODE_D / 2 + NODE_GAP;
                int y2 = startY + (i + 1) * (NODE_D + segH) - NODE_D / 2 - NODE_GAP;
                g2.setColor(lineColorFor(i));
                g2.setStroke(new BasicStroke(simple ? SIMPLE_LINE_W : LINE_W));
                g2.drawLine(cx, y1, cx, y2);
            }
        }
    }

    private void paintNodeAndLabel(Graphics2D g2, int i, int cx, int cy, int lx, int ly, boolean labelCenter) {
        Status st = resolveStatus(i);
        boolean waiting = st == Status.WAIT;
        if (simple) {
            paintSimpleDot(g2, i, st, cx, cy);
        } else {
            paintFullNode(g2, i, st, cx, cy);
        }
        // 标签
        g2.setFont(theme().getFontBase().deriveFont(waiting ? Font.PLAIN : Font.BOLD, (float) FONT_LABEL));
        FontMetrics fmL = g2.getFontMetrics();
        String label = steps.get(i);
        Color labelCol = waiting ? theme().getTextRegular() : theme().getTextPrimary();
        if (waiting) assertContrast(theme().getTextRegular(), Color.WHITE, "AstSteps waiting label");
        else assertContrast(theme().getTextPrimary(), Color.WHITE, "AstSteps active label");
        g2.setColor(labelCol);
        if (labelCenter) {
            // ly 是标签文字的**顶端**，不是基线：必须补 getAscent()，
            // 否则基线落在节点圆内 → 文字与圆形重叠（本次修复的核心）。
            int tw = fmL.stringWidth(label);
            g2.drawString(label, lx - tw / 2, hLabelBaseline(fmL));
        } else {
            g2.drawString(label, lx, ly + fmL.getAscent());
        }
    }

    /** 简洁风格节点：彩色小圆点，不画数字/对勾/图标。 */
    private void paintSimpleDot(Graphics2D g2, int i, Status st, int cx, int cy) {
        int d = (st == Status.PROCESS) ? SIMPLE_DOT_ACTIVE_D : SIMPLE_DOT_D;
        g2.setColor(nodeFillFor(i, st));
        g2.fill(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f, d, d));
    }

    /** 标准节点：圆底 +（图标 / 对勾 / 叉 / 序号）。 */
    private void paintFullNode(Graphics2D g2, int i, Status st, int cx, int cy) {
        float r = NODE_D / 2f;
        // 光环（仅进行中）：切换时随进度「弹出」，让当前步骤的变化看得见
        if (st == Status.PROCESS) {
            Color primary = theme().getPrimary();
            // switchFrom 有效且动画未跑完时，光环从 0 长到满；其余情况恒为满
            float grow = 4f * ((switchFrom >= 0 && switchFrom != current) ? switchP() : 1f);
            g2.setColor(new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 60));
            g2.fill(new Ellipse2D.Float(cx - r - grow, cy - r - grow,
                    NODE_D + 2 * grow, NODE_D + 2 * grow));
        }
        // 节点圆（底色带切换过渡）
        Color fill = nodeFillFor(i, st);
        g2.setColor(fill);
        g2.fill(new Ellipse2D.Float(cx - r, cy - r, NODE_D, NODE_D));
        if (st == Status.WAIT) {
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new Ellipse2D.Float(cx - r, cy - r, NODE_D, NODE_D));
        }
        // 内容：图标优先，其次按状态画对勾 / 叉 / 序号
        AstIcon.Type ic = icons.get(i);
        if (ic != null) {
            int size = 16;
            Graphics2D ig = (Graphics2D) g2.create();
            ig.translate(cx - size / 2, cy - size / 2);
            AstIcon.paintIcon(ig, ic, st == Status.WAIT ? theme().getTextRegular() : Color.WHITE, size, 0f);
            ig.dispose();
            return;
        }
        if (st == Status.FINISH || st == Status.SUCCESS) {
            // 对勾
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int s = NODE_D;
            int ox = cx - Math.round(s * 0.02f);
            g2.drawLine(ox - 5, cy, ox - 1, cy + 4);
            g2.drawLine(ox - 1, cy + 4, ox + 6, cy - 4);
        } else if (st == Status.ERROR) {
            // 叉
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - 5, cy - 5, cx + 5, cy + 5);
            g2.drawLine(cx + 5, cy - 5, cx - 5, cy + 5);
        } else if (st == Status.PROCESS) {
            // 进行中节点数字：在主色背景上使用高对比度文字
            Color numColor = pickTextColorForBg(theme().getPrimary());
            g2.setFont(theme().getFontBase().deriveFont(Font.BOLD, (float) FONT_NODE));
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(i + 1);
            int tx = cx - fm.stringWidth(num) / 2;
            int ty = cy - fm.getHeight() / 2 + fm.getAscent();
            g2.setColor(numColor);
            assertContrast(numColor, theme().getPrimary(), "AstSteps active node");
            g2.drawString(num, tx, ty);
        } else {
            // 等待态节点数字（白底圆内）：用 TEXT_REGULAR 保证对比度（TEXT_PLACEHOLDER 过淡）
            g2.setFont(theme().getFontBase().deriveFont(Font.BOLD, (float) FONT_NODE));
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(i + 1);
            int tx = cx - fm.stringWidth(num) / 2;
            int ty = cy - fm.getHeight() / 2 + fm.getAscent();
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), Color.WHITE, "AstSteps waiting node");
            g2.drawString(num, tx, ty);
        }
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try { new AstSteps(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null steps"; threw = false;
        try { new AstSteps(new ArrayList<String>()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "empty steps"; threw = false;
        try { new AstSteps(Arrays.asList("a", null)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null step"; threw = false;
        try { new AstSteps(Arrays.asList("a")).setCurrent(1); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "current OOB"; threw = false;
        try { new AstSteps(Arrays.asList("a")).setDirection(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null direction"; threw = false;
        try { new AstSteps(Arrays.asList("a")).setStepClickListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

        AstSteps s = new AstSteps(Arrays.asList("填写", "确认", "支付", "完成"));
        assert s.getCurrent() == 0 : "current 0 default";
        s.setCurrent(2);
        assert s.getCurrent() == 2 : "current 2";
        try { s.setCurrent(4); assert false; } catch (IndexOutOfBoundsException e) {}
        // setSteps resets current if needed
        s.setSteps(Arrays.asList("x", "y"));
        assert s.getCurrent() == 0 : "current reset";

        // 对比度：进行中节点文字 vs 主色背景
        assertContrast(pickTextColorForBg(theme().getPrimary()), theme().getPrimary(), "Steps active node text on primary");
        // 对比度：等待节点文字 vs 白色背景
        assertContrast(theme().getTextRegular(), Color.WHITE, "Steps waiting text on white");

        // paint both directions
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstSteps sh = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
            sh.setCurrent(2);
            sh.setBounds(0, 0, 400, 40);
            paintTo(sh, 400, 40);
            AstSteps sv = new AstSteps(Arrays.asList("步骤一", "步骤二", "步骤三"));
            sv.setDirection(Direction.VERTICAL);
            sv.setCurrent(1);
            sv.setBounds(0, 0, 200, 200);
            paintTo(sv, 200, 200);
            // current at 0 and last
            AstSteps s0 = new AstSteps(Arrays.asList("a", "b"));
            s0.setCurrent(0); s0.setBounds(0,0,200,40); paintTo(s0, 200, 40);
            s0.setCurrent(1); paintTo(s0, 200, 40);
            AstSteps sLast = new AstSteps(Arrays.asList("a", "b", "c"));
            sLast.setCurrent(2); sLast.setBounds(0,0,300,40); paintTo(sLast, 300, 40);
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ===== P3.3：状态 / 图标 / 简洁风格 =====
        AstSteps st = new AstSteps(Arrays.asList("步骤一", "步骤二", "步骤三", "步骤四"));
        st.setCurrent(2);
        // 未设显式状态时按 current 推导
        assert st.resolveStatus(0) == Status.FINISH : "derived FINISH, got " + st.resolveStatus(0);
        assert st.resolveStatus(2) == Status.PROCESS : "derived PROCESS, got " + st.resolveStatus(2);
        assert st.resolveStatus(3) == Status.WAIT : "derived WAIT, got " + st.resolveStatus(3);
        // 显式 status 覆盖 current 推导
        st.setStepStatus(0, Status.ERROR);
        assert st.resolveStatus(0) == Status.ERROR : "explicit ERROR must override derived FINISH";
        st.setStepStatus(3, Status.SUCCESS);
        assert st.resolveStatus(3) == Status.SUCCESS : "explicit SUCCESS must override derived WAIT";
        // 清空后回落到推导
        st.setStepStatus(0, null);
        assert st.resolveStatus(0) == Status.FINISH : "cleared status falls back to derived";
        assert st.getStepStatus(0) == null : "cleared status is null";
        threw = false;
        try { st.setStepStatus(9, Status.WAIT); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setStepStatus OOB";
        threw = false;
        try { st.setStepStatus(-1, Status.WAIT); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setStepStatus negative";

        // 图标
        AstSteps si = new AstSteps(Arrays.asList("a", "b"));
        si.setStepIcon(0, AstIcon.Type.USER);
        assert si.getStepIcon(0) == AstIcon.Type.USER : "icon set";
        si.setStepIcon(0, null);
        assert si.getStepIcon(0) == null : "icon cleared";
        threw = false;
        try { si.setStepIcon(5, AstIcon.Type.USER); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "setStepIcon OOB";

        // 简洁风格尺寸
        AstSteps ss = new AstSteps(Arrays.asList("a", "b", "c"));
        assert !ss.isSimple() : "default not simple";
        int hNormal = ss.getPreferredSize().height;
        ss.setSimple(true);
        assert ss.isSimple() : "simple on";
        int hSimple = ss.getPreferredSize().height;
        assert hSimple < hNormal : "simple height smaller, got " + hSimple + " vs " + hNormal;

        // 回归（2026-09-11）：横向标签不得压住节点圆，也不得溢出组件。
        //   成因：paint 把「标签顶端」当基线用（漏了 getAscent()）→ 文字上沿落进圆内；
        //   简洁风格更严重（基线算到 40，而首选高只有 24）→ 文字整个画到容器外。
        //   用**绘制级像素断言**：给节点设一个图标（图标按白色画），这样圆内不会再有
        //   pickTextColorForBg 算出的深色序号，图里唯一"文字级深色"像素就只剩标签。
        //   阈值取 0.15 区分「文字深色」与「品牌色」：TEXT_PRIMARY(#303133)≈0.03、
        //   PRIMARY(#409EFF)≈0.33（WCAG 线性化后）、SUCCESS≈0.42、DANGER≈0.31，界线清晰。
        AstSteps sh = new AstSteps(Arrays.asList("步骤一"));
        sh.setCurrent(0);
        sh.setStepIcon(0, AstIcon.Type.STAR);   // 圆内画白色图标，避免深色序号干扰像素扫描

        // (a) 标签必须"装得下"：基线 + 下延 不得超出首选高度。
        //     不能用像素扫描做这件事 —— 画布就是按首选高开的，溢出部分会被画布裁掉、扫不到
        //     （简洁风格以前首选高 24 而基线算到 40，文字整个画到容器外，像素扫描却看不出）。
        FontMetrics fmL = sh.getFontMetrics(theme().getFontBase().deriveFont((float) FONT_LABEL));
        int needH = sh.hLabelBaseline(fmL) + fmL.getDescent();
        assert needH <= sh.getPreferredSize().height
                : "标签必须容得下：需要 " + needH + "px，而首选高=" + sh.getPreferredSize().height;
        AstSteps shSimple = new AstSteps(Arrays.asList("步骤一"));
        shSimple.setSimple(true);
        int needHS = shSimple.hLabelBaseline(fmL) + fmL.getDescent();
        assert needHS <= shSimple.getPreferredSize().height
                : "简洁风格标签必须容得下：需要 " + needHS + "px，而首选高="
                  + shSimple.getPreferredSize().height;

        // (b) 标签不得压住节点圆（绘制级像素断言）
        sh.setSize(sh.getPreferredSize());
        java.awt.image.BufferedImage simg = new java.awt.image.BufferedImage(
                sh.getWidth(), sh.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D shg = simg.createGraphics();
        shg.setColor(Color.WHITE);
        shg.fillRect(0, 0, sh.getWidth(), sh.getHeight());
        try { sh.paint(shg); } finally { shg.dispose(); }
        int nodeBottom = sh.hNodeCenterY() + sh.hNodeRadius();
        int topDark = -1;
        for (int y = 0; y < simg.getHeight(); y++) {
            for (int x = 0; x < simg.getWidth(); x++) {
                int argb = simg.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) < 8) continue;              // 全透明：跳过
                if (luminance(new Color(argb, true)) < 0.15f) {
                    if (topDark < 0) topDark = y;
                }
            }
        }
        assert topDark >= 0 : "应能探测到标签文字（文字级深色）像素";
        assert topDark >= nodeBottom
                : "标签文字不得压住节点圆：最上文字行=" + topDark + "，节点底=" + nodeBottom;

        // 五种状态 + 图标 + 简洁风格 的离屏绘制（横 / 竖 两套）
        final Throwable[] err2 = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            Status[] all = {Status.WAIT, Status.PROCESS, Status.FINISH, Status.ERROR, Status.SUCCESS};
            for (Status s : all) {
                AstSteps t = new AstSteps(Arrays.asList("a", "b", "c"));
                t.setCurrent(1);
                for (int i = 0; i < 3; i++) t.setStepStatus(i, s);
                t.setBounds(0, 0, 400, 60);
                paintTo(t, 400, 60);
                AstSteps tv = new AstSteps(Arrays.asList("a", "b", "c"));
                tv.setDirection(Direction.VERTICAL);
                for (int i = 0; i < 3; i++) tv.setStepStatus(i, s);
                tv.setBounds(0, 0, 200, 200);
                paintTo(tv, 200, 200);
            }
            // 图标渲染
            AstSteps ti = new AstSteps(Arrays.asList("a", "b"));
            ti.setStepIcon(0, AstIcon.Type.USER);
            ti.setStepIcon(1, AstIcon.Type.EDIT);
            ti.setBounds(0, 0, 300, 60);
            paintTo(ti, 300, 60);
            // 简洁风格（横 + 竖）
            AstSteps ts = new AstSteps(Arrays.asList("a", "b", "c"));
            ts.setSimple(true);
            ts.setCurrent(1);
            ts.setBounds(0, 0, 400, ts.getPreferredSize().height);
            paintTo(ts, 400, ts.getPreferredSize().height);
            AstSteps tsv = new AstSteps(Arrays.asList("a", "b", "c"));
            tsv.setDirection(Direction.VERTICAL);
            tsv.setSimple(true);
            tsv.setBounds(0, 0, 200, 150);
            paintTo(tsv, 200, 150);
            // 简洁 + 状态 + 图标（简洁下图标不画，节点退化为圆点）
            AstSteps tsi = new AstSteps(Arrays.asList("a", "b"));
            tsi.setSimple(true);
            tsi.setStepStatus(0, Status.ERROR);
            tsi.setStepIcon(1, AstIcon.Type.STAR);
            tsi.setBounds(0, 0, 300, tsi.getPreferredSize().height);
            paintTo(tsi, 300, tsi.getPreferredSize().height);
        }}); } catch (Throwable t) { err2[0] = t; }
        if (err2[0] != null) throw new RuntimeException(err2[0]);

        // --- B8：next/prev 导航 + 步骤切换动画 ---
        AstSteps nv = new AstSteps(Arrays.asList("一", "二", "三"));
        assert nv.getStepCount() == 3 : "getStepCount, got " + nv.getStepCount();
        assert nv.getCurrent() == 0 : "初始 current 应为 0, got " + nv.getCurrent();
        assert !nv.hasPrev() && nv.hasNext() : "首步：无上一步、有下一步";
        assert !nv.prev() : "首步 prev() 应返回 false";
        assert nv.getCurrent() == 0 : "首步 prev() 不得改变 current, got " + nv.getCurrent();
        assert nv.next() && nv.getCurrent() == 1 : "next() 后应为 1, got " + nv.getCurrent();
        assert nv.next() && nv.getCurrent() == 2 : "next() 后应为 2, got " + nv.getCurrent();
        assert !nv.hasNext() : "末步无下一步";
        assert !nv.next() : "末步 next() 应返回 false";
        assert nv.getCurrent() == 2 : "末步 next() 不得越界, got " + nv.getCurrent();
        assert nv.prev() && nv.getCurrent() == 1 : "prev() 后应为 1, got " + nv.getCurrent();

        // 切换动画：通道初值必须为 1（否则未切换时画的是「旧状态」，整体配色会错）
        AstSteps an = new AstSteps(Arrays.asList("一", "二", "三"));
        an.setBounds(0, 0, 400, 60);
        assert an.switchP() == 1f : "未发生切换时 switch 进度应为 1f, got " + an.switchP();
        an.setCurrent(2);
        assert an.switchP() < 1f : "setCurrent 后应开始播放切换动画, got " + an.switchP();

        // 绘制级断言：动画起点（p=0，旧状态配色）与终点（p=1，新状态配色）画面必须不同，
        // 否则说明「切换动画」根本没参与绘制（例如忘了在 paint 里读 switch 进度）。
        java.awt.image.BufferedImage p0 = renderAt(an, 400, 60, 0f);
        java.awt.image.BufferedImage p1 = renderAt(an, 400, 60, 1f);
        int diff = 0;
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 400; x++) {
                if (p0.getRGB(x, y) != p1.getRGB(x, y)) diff++;
            }
        }
        assert diff > 0
                : "步骤切换必须产生可见的画面变化（p=0 与 p=1 应不同），实际差异像素=" + diff;

        // 两条**定点**断言，分别锁住「节点过渡」与「连线过渡」：
        // 只用上面那条整体 diff 的话，两条路径里任意一条失效都还能被另一条掩盖。
        // 节点 0 在 setCurrent(2) 后由 PROCESS(主色) 变为 FINISH(成功色) → p=0 与 p=1 圆心必不同色。
        int nodeX = NODE_D / 2;                       // 第 0 个节点中心 x = 14
        int nodeY = an.hNodeCenterY() - 11;           // 圆心上方一点：避开圆内数字/对勾笔画
        int c0 = p0.getRGB(nodeX, nodeY), c1 = p1.getRGB(nodeX, nodeY);
        assert c0 != c1
                : "节点必须参与切换过渡：p=0 与 p=1 的节点颜色相同（0x"
                  + Integer.toHexString(c0) + "）";
        // 连线（第 0→1 段）由 BORDER_BASE 变为 SUCCESS → 段上取样点必不同色
        int lineY = an.hNodeCenterY();
        int lineX = NODE_D / 2 + NODE_D / 2 + NODE_GAP + 40;   // 第 0 段连线中段
        int l0 = p0.getRGB(lineX, lineY), l1 = p1.getRGB(lineX, lineY);
        assert l0 != l1
                : "连接线必须参与切换过渡：p=0 与 p=1 的连线颜色相同（0x"
                  + Integer.toHexString(l0) + "）";

        // 切换完成后（p=1）配色必须与「直接 setCurrent 到该步」一致 —— 动画不得改变终态
        AstSteps ref = new AstSteps(Arrays.asList("一", "二", "三"));
        ref.setBounds(0, 0, 400, 60);
        ref.setCurrent(2);
        ref.anim.stopAll();
        java.awt.image.BufferedImage ref1 = renderAt(ref, 400, 60, 1f);
        int diffEnd = 0;
        for (int y = 0; y < 60; y++) {
            for (int x = 0; x < 400; x++) {
                if (p1.getRGB(x, y) != ref1.getRGB(x, y)) diffEnd++;
            }
        }
        assert diffEnd == 0 : "动画终态必须与静止态完全一致，实际差异像素=" + diffEnd;

        System.out.println("AstSteps self-check OK");
    }

    /** 把组件画到离屏画布，并强制把切换动画通道设为指定进度。 */
    private static java.awt.image.BufferedImage renderAt(AstSteps s, int w, int h, float progress) {
        s.anim.stopAll();
        s.anim.setProgress("switch", progress);
        java.awt.image.BufferedImage img =
                new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        gg.setColor(Color.WHITE); gg.fillRect(0, 0, w, h);
        try { s.paint(gg); } finally { gg.dispose(); }
        return img;
    }

    private static void paintTo(JComponent c, int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        gg.setColor(Color.WHITE); gg.fillRect(0, 0, w, h);
        try { c.paint(gg); } finally { gg.dispose(); }
    }

    public static void main(String[] args) {
        new AstSteps(java.util.Arrays.asList("a", "b")).selfCheck();
    }
}
