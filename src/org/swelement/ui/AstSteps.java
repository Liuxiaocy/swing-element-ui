package org.swelement.ui;

import org.swelement.core.AstLog;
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
 *   s.addStepClickListener(idx -> System.out.println("点击第 " + idx));
 *
 * 设计：圆形节点(28px) + 标签 + 连接线。
 * - 已完成节点：SUCCESS 填充 + 白色对勾
 * - 进行中节点：PRIMARY 填充 + 高对比度数字（pickTextColorForBg 自动选择），外加 PRIMARY 描边光环
 * - 等待节点：白底 BORDER_BASE 描边 + TEXT_REGULAR 数字
 * 连接线：已完成段 SUCCESS 填充，未完成段 BORDER_BASE。
 * 标签：已完成/进行中 TEXT_PRIMARY，等待 TEXT_REGULAR。
 */
/**
 * 步骤条组件 — Element UI / Element Plus Steps 的 Java 实现。
 *
 * <p>支持横向与纵向两种方向，三种标准状态（完成/进行中/等待），
 * 以及显式状态覆盖、自定义图标、简洁风格等特性。</p>
 *
 * <h3>设计要点</h3>
 * <ul>
 *   <li>圆形节点（28px 直径）+ 标签 + 连接线</li>
 *   <li>切换动画：节点底色与连接线在 base 档（getAnimBase()=220ms，S-10）内从旧状态过渡到新状态</li>
 *   <li>简洁风格（{@link #setSimple(boolean)}）：节点退化为小圆点，不画数字/对勾/图标</li>
 *   <li>显式状态可覆盖由 {@code current} 自动推导的状态</li>
 *   <li>对比度自检：进行中数字使用 {@link #pickTextColorForBg(Color)} 自动选择高对比度颜色</li>
 * </ul>
 *
 * <h3>用法示例</h3>
 * <pre>{@code
 * List<String> steps = Arrays.asList("填写信息", "确认订单", "支付", "完成");
 * AstSteps s = new AstSteps(steps);
 * s.setCurrent(2);                    // 当前在"支付"
 * s.addStepClickListener(idx -> System.out.println("点击第 " + idx));
 * s.addChangeListener(idx -> System.out.println("切步到 " + idx));     // 切步事件（setCurrent/next/prev/←/→ 同源）
 * s.setStepDescription(2, "请在下一步完成支付");  // 第 2 步描述（标签下方小字一行）
 * s.next();                           // 前进到第 3 步
 * s.prev();                           // 回退到第 2 步
 * s.setDirection(Direction.VERTICAL); // 切换为纵向
 * s.setSimple(true);                  // 切换为简洁风格
 * s.setStepStatus(0, AstSteps.Status.SUCCESS); // 显式设置第 0 步为已完成（对勾）
 * s.setStepIcon(1, AstIcon.Type.USER);       // 第 1 步使用用户图标替代序号
 * }</pre>
 *
 * @see AstAbstractComponent
 * @see AstIcon
 */
public class AstSteps extends AstAbstractComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstSteps.class);

    /** BOLD 派生字缓存（批二十二性能清偿：原每处调用 new Font；主题切换经键失效）。 */
    private Font boldFontCache;
    private org.swelement.core.theme.Theme boldFontTheme;

    Font cachedBoldFont() {
        if (boldFontCache == null || boldFontTheme != theme()) {
            boldFontCache = theme().getFontBase().deriveFont(Font.BOLD);
            boldFontTheme = theme();
        }
        return boldFontCache;
    }


    /** 步骤条方向：横向或纵向。 */
    public enum Direction { HORIZONTAL, VERTICAL }

    /**
     * 单步状态（与 Element Plus 对齐）。
     * 显式设置的状态会覆盖由 {@code current} 自动推导的状态。
     */
    public enum Status {
        /** 等待：白底 + BORDER_BASE 描边 + TEXT_REGULAR 数字 */
        WAIT,
        /** 进行中：PRIMARY 填充 + 高对比度数字 + PRIMARY 描边光环 */
        PROCESS,
        /** 已完成：SUCCESS 填充 + 白色对勾 */
        FINISH,
        /** 步骤出错：DANGER 填充 + 白色叉 */
        ERROR,
        /** 成功（同 FINISH 但绘制为对勾） */
        SUCCESS
    }

    private final List<String> steps = new ArrayList<String>();
    private final List<Status> statuses = new ArrayList<Status>();          // 与 steps 等长，元素可为 null
    private final List<AstIcon.Type> icons = new ArrayList<AstIcon.Type>();  // 与 steps 等长，元素可为 null
    /** 当前进行中的步骤索引。 */
    private int current = 0;
    /** 步骤条方向，默认为横向。 */
    private Direction direction = Direction.HORIZONTAL;
    /** 简洁风格标志：为 true 时节点退化为小圆点，不画数字/对勾/图标。 */
    private boolean simple = false;
    /** 步骤点击事件回调。 */
    private Consumer<Integer> stepClickListener;
    /** A5：步骤点击多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> stepClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();
    /** W14-T2：切步多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> changeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();
    /** 步骤点击起点（拖拽判据，W6 批次 B——press 记点 / release 派发）。 */
    private java.awt.Point stepClickPress;
    /** 切换动画的插值起点索引（上一次的 current 值）；-1 表示无需插值。 */
    private int switchFrom = -1;
    /** 每步描述文本（与 steps 等长，元素可为 null=无描述；W14-T2 描述槽位）。 */
    private final List<String> descriptions = new ArrayList<String>();

    /** 节点直径（px）。 */
    private static final int NODE_D = 28;
    /** 节点与连接线之间的间距（px）。 */
    private static final int NODE_GAP = 8;
    /** 节点与标签文字之间的间距（px）。 */
    private static final int LABEL_GAP = 8;
    /** 连接线默认线宽（px）。 */
    private static final int LINE_W = 2;
    /** 简洁风格圆点直径（px）。 */
    private static final int SIMPLE_DOT_D = 8;
    /** 简洁风格进行中圆点直径（px），比等待状态略大。 */
    private static final int SIMPLE_DOT_ACTIVE_D = 10;
    /** 简洁风格连接线宽（px）。 */
    private static final int SIMPLE_LINE_W = 1;
    /** 标签行高预留（px），字号 14 的行高 + 余量。 */
    private static final int LABEL_H = 20;
    /** 标签带与描述行之间的间距（px，W14-T2 描述槽位）。 */
    private static final int DESCRIPTION_GAP = 4;
    // S-10：步骤切换动画走主题 base 档（原 SWITCH_MS=260 → 220）；SWITCH_MS 常量随之移除。

    /**
     * 创建步骤条组件。
     *
     * @param steps 步骤名称列表，不能为 null、不能为空、不能包含 null 元素
     * @throws IllegalArgumentException 如果 steps 为 null、为空或包含 null 元素
     */
    public AstSteps(List<String> steps) {
        // II2 方向键盘：←/→ 移动 current（clamp 不环绕）；键盘可达需要显式可聚焦
        setFocusable(true);
        getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "steps-next");
        getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "steps-prev");
        getActionMap().put("steps-next", new javax.swing.AbstractAction() {
            /** →：current+1（钳尾）。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isEnabled()) setCurrent(org.swelement.framework.util.KeyboardNavSupport.clamp(getCurrent(), 1, steps.size()));
            }
        });
        getActionMap().put("steps-prev", new javax.swing.AbstractAction() {
            /** ←：current-1（钳首）。 */
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isEnabled()) setCurrent(org.swelement.framework.util.KeyboardNavSupport.clamp(getCurrent(), -1, steps.size()));
            }
        });
        // A5 接线修复（spec §5.1）：stepClickListener 此前只存不触发——挂命中检测派发
        // legacy+多播（AstBreadcrumb 命中派发同式）。W6 批次 B（T4）手势升级：press 只记
        // 起点，release 左键无拖拽（<4px）才派发（AstHeatmap 统一口径——拖拽/右键不派发）。
        addMouseListener(new java.awt.event.MouseAdapter() {
            /** 左键 press 记点击起点（拖拽判据，W6 批次 B）。 */
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getButton() != java.awt.event.MouseEvent.BUTTON1) return;
                stepClickPress = e.getPoint();
            }
            /** 左键无拖拽命中步骤（节点圆/标签带）→ 派发 legacy 先、多播后；间隙不触发。 */
            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                boolean plainClick = e.getButton() == java.awt.event.MouseEvent.BUTTON1
                        && stepClickPress != null
                        && stepClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                stepClickPress = null;
                if (!plainClick) return;
                int idx = stepIndexAt(e.getPoint());
                if (idx < 0) return;
                if (stepClickListener != null) stepClickListener.accept(idx);   // legacy 槽先（原体）
                for (java.util.function.Consumer<Integer> l : stepClickListeners.snapshot()) l.accept(idx);   // A5 多播
            }
        });
        try {
            setSteps0(steps);   // 校验在 setSteps0 里：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    /**
     * 初始化组件，注册步骤切换动画。
     * 动画初始进度设为 1f（已完成过渡），这样未发生切换时绘制当前状态本身；
     * {@link #setCurrent(int)} 将进度重置为 0f 并驱动至 1f，实现平滑过渡。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 初值设为 1f = 「已完成过渡」，这样未发生切换时绘制的就是当前状态本身；
        // setCurrent 时 go(0→1)，绘制便在「旧 current 的配色」与「新 current 的配色」之间插值。
        anim.register("switch", theme().getAnimBase(), Easing::easeOut); // S-10：步骤切换=base（原 260）
        anim.setProgress("switch", 1f);
    }

    /**
     * 设置步骤列表的底层实现。
     * 整体替换步骤列表时会清空显式状态、图标与描述，长度与新的 steps 对齐。
     *
     * @param steps 步骤名称列表
     * @throws IllegalArgumentException 如果 steps 为 null、为空或包含 null 元素
     */
    private void setSteps0(List<String> steps) {
        if (steps == null) throw new IllegalArgumentException("steps must not be null");
        if (steps.isEmpty()) throw new IllegalArgumentException("steps must not be empty");
        for (String s : steps) if (s == null) throw new IllegalArgumentException("step must not be null");
        this.steps.clear();
        this.steps.addAll(steps);
        // 步骤列表整体替换 → 显式状态/图标/描述一并清空（长度与 steps 对齐）
        this.statuses.clear();
        this.icons.clear();
        this.descriptions.clear();
        for (int i = 0; i < steps.size(); i++) { statuses.add(null); icons.add(null); descriptions.add(null); }
    }

    /**
     * 设置步骤条的步骤列表。
     * 整体替换步骤列表后，当前步进重置为 0。
     *
     * @param steps 步骤名称列表，不能为 null、不能为空、不能包含 null 元素
     * @throws IllegalArgumentException 如果 steps 为 null、为空或包含 null 元素
     * @throws IndexOutOfBoundsException 如果步骤数量不足以维持当前 current 值
     */
    public void setSteps(List<String> steps) {
        setSteps0(steps);
        // 步骤列表整体替换 → 当前步进含义已变，重置为 0
        this.current = 0;
        this.switchFrom = -1;
        revalidate(); repaint();
    }

    /**
     * 设置当前步骤索引，触发切换动画。
     * 切换动画期间，节点底色与连接线在「旧状态配色」和「新状态配色」之间平滑过渡。
     * W14-T2：本方法是所有切步路径的唯一汇点——程序调用、{@link #next()}/{@link #prev()}、
     * ←/→ 键盘动作（actionPerformed 内同样调本方法）实际改变 current 时广播切步事件
     * （同值调用无状态变化不触发，见 {@link #addChangeListener}）。
     *
     * @param idx 当前步骤索引（从 0 开始）
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public void setCurrent(int idx) {
        if (idx < 0 || idx >= steps.size())
            throw new IndexOutOfBoundsException("current out of range: " + idx);
        if (idx != this.current) {
            this.switchFrom = this.current;
            this.current = idx;
            anim.go("switch", 0f, 1f);   // 0=旧状态配色，1=新状态配色
            fireChange(idx);   // W14-T2：状态落定后广播（监听器经 getCurrent 观察到新值）
        }
        repaint();
    }

    /**
     * 前进到下一步。
     *
     * @return 如果成功前进返回 true；如果已经是最后一步则返回 false，不改变状态
     */
    public boolean next() {
        if (current >= steps.size() - 1) return false;
        setCurrent(current + 1);
        return true;
    }

    /**
     * 回退到上一步。
     *
     * @return 如果成功回退返回 true；如果已经是第一步则返回 false，不改变状态
     */
    public boolean prev() {
        if (current <= 0) return false;
        setCurrent(current - 1);
        return true;
    }

    /**
     * 获取步骤总数。
     *
     * @return 步骤数量
     */
    /** M3-14 无障碍基础（批四十七回填）：语义名 = 步号进度（locale-neutral，每次取用即刷新）。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() { };
        }
        accessibleContext.setAccessibleName(org.swelement.framework.util.AstMessages.getFmt(
                "steps.accessible.name", current + 1, steps.size()));
        return accessibleContext;
    }

    public int getStepCount() { return steps.size(); }

    /**
     * 判断是否还有下一步。
     *
     * @return 如果当前不是最后一步则返回 true
     */
    public boolean hasNext() { return current < steps.size() - 1; }

    /**
     * 判断是否还有上一步。
     *
     * @return 如果当前不是第一步则返回 true
     */
    public boolean hasPrev() { return current > 0; }

    /**
     * 获取当前步骤索引。
     *
     * @return 当前步骤索引（从 0 开始）
     */
    public int getCurrent() { return current; }

    // ---------- W14-T2：切步事件 ----------

    /**
     * 注册切步监听（多播，注册序触发）：任何<b>实际改变 current</b> 的路径都触发——
     * 程序 {@link #setCurrent(int)}、{@link #next()}/{@link #prev()}（内部走 setCurrent）、
     * ←/→ 键盘动作（II2 输入映射，actionPerformed 内同样调 setCurrent）同一汇点单点广播。
     * 回调载荷为<b>新 current 索引</b>（{@code Consumer<Integer>} 口径，W14-T2 裁定——
     * setCurrent 的状态载荷即新步进，旧值业务侧可自行持有）；同值 setCurrent 无状态
     * 变化不触发；{@link #setSteps(List)} 整表重置回 0 属列表重建语义，不触发。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * 单监听器异常逐个隔离留痕（ThemeManager/AstForm fireFieldChange 先例——不影响
     * 其余监听器，也不窜出 setCurrent 调用链）。</p>
     *
     * @param l 切步回调，接收新 current 索引（从 0 开始），不能为 null
     * @throws IllegalArgumentException l 为 null
     */
    public void addChangeListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /** 注销切步监听。null/未注册为无操作。 */
    public void removeChangeListener(java.util.function.Consumer<Integer> l) { changeListeners.remove(l); }

    /**
     * 广播切步事件（快照多播 + 逐监听器异常隔离留痕——ThemeManager/AstForm
     * fireFieldChange 先例，不影响其余监听器与切步流程）。
     */
    private void fireChange(int newIdx) {
        for (java.util.function.Consumer<Integer> l : changeListeners.snapshot()) {
            try {
                l.accept(newIdx);
            } catch (RuntimeException e) {
                // 单个监听器异常不影响其他——但留痕（ThemeManager 批二十一复审同款：
                // 空 catch 零日志禁止；B7 附监听器类名，半构造僵尸/真缺陷一眼定位）
                LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 设置步骤条方向。
     *
     * @param d 方向，不能为 null
     * @throws IllegalArgumentException 如果 direction 为 null
     */
    public void setDirection(Direction d) {
        if (d == null) throw new IllegalArgumentException("direction must not be null");
        this.direction = d;
        revalidate(); repaint();
    }

    /**
     * 设置步骤点击事件回调。
     *
     * @param l 点击回调，接收被点击的步骤索引（从 0 开始），不能为 null
     * @throws IllegalArgumentException 如果 listener 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addStepClickListener} /
     *     {@link #removeStepClickListener}。null 抛 IAE 语义原样保留；A5 接线修复后本回调
     *     真实触发（spec §5.1：此前只存不触发）。
     */
    @Deprecated
    public void setStepClickListener(Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.stepClickListener = l;
    }

    /** A5：注册步骤点击监听（多播，注册序触发；命中检测同 legacy 口径——节点圆/标签带）。null 抛 IAE。 */
    public void addStepClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        stepClickListeners.add(l);
    }

    /** A5：注销步骤点击监听。null/未注册无操作。 */
    public void removeStepClickListener(java.util.function.Consumer<Integer> l) { stepClickListeners.remove(l); }

    // ---------- P3.3：状态 / 图标 / 简洁风格 ----------

    /**
     * 设置第 idx 步的显式状态。
     * 显式状态覆盖由 {@code current} 自动推导的状态。传入 null 清空显式状态，回落到推导。
     *
     * @param idx 步骤索引（从 0 开始）
     * @param s   状态；为 null 时清空显式状态，后续由 current 推导
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public void setStepStatus(int idx, Status s) {
        checkIndex(idx);
        statuses.set(idx, s);
        repaint();
    }

    /**
     * 获取第 idx 步的显式状态。
     *
     * @param idx 步骤索引（从 0 开始）
     * @return 显式状态；未设置时返回 null
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public Status getStepStatus(int idx) {
        checkIndex(idx);
        return statuses.get(idx);
    }

    /**
     * 设置第 idx 步的自定义图标。
     * 图标优先于默认内容（序号/对勾/叉）绘制。传入 null 还原为默认内容。
     *
     * @param idx 步骤索引（从 0 开始）
     * @param t   图标类型；为 null 时还原为序号/对勾/叉
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public void setStepIcon(int idx, AstIcon.Type t) {
        checkIndex(idx);
        icons.set(idx, t);
        revalidate();
        repaint();
    }

    /**
     * 获取第 idx 步的自定义图标。
     *
     * @param idx 步骤索引（从 0 开始）
     * @return 图标类型；未设置时返回 null
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public AstIcon.Type getStepIcon(int idx) {
        checkIndex(idx);
        return icons.get(idx);
    }

    // ---------- W14-T2：描述槽位 ----------

    /**
     * 设置第 idx 步的描述文本（标签下方 fontSmall 一行：横向以节点为中心居中，
     * 纵向跟随标签左对齐；简洁风格同画——与标签口径一致）。任一步有描述时横向
     * 首选高追加一行描述带（见 {@link #getPreferredSize()}）。
     * 描述墨为 textSecondary 派生墨（对 fillBlank ≥4.5:1 AA——Element 原生 #909399
     * 对白底仅 ~3:1 不达，双主题自检断言）。
     *
     * @param idx  步骤索引（从 0 开始）
     * @param desc 描述文本；null 清空该步描述
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public void setStepDescription(int idx, String desc) {
        checkIndex(idx);
        descriptions.set(idx, desc);
        revalidate();
        repaint();
    }

    /**
     * 获取第 idx 步的描述文本。
     *
     * @param idx 步骤索引（从 0 开始）
     * @return 描述文本；未设置时返回 null
     * @throws IndexOutOfBoundsException 如果 idx 超出有效范围
     */
    public String getStepDescription(int idx) {
        checkIndex(idx);
        return descriptions.get(idx);
    }

    /** 是否存在任一步描述（首选高是否含描述行）。 */
    private boolean hasDescription() {
        for (String d : descriptions) if (d != null) return true;
        return false;
    }

    /**
     * 描述墨：textSecondary 派生到对 fillBlank ≥4.5:1（AA——Element 原生 #909399
     * 对白底 3.08:1 不达，字号更小的描述行更需要达标；memo 化——solidNodeInk 同式）。
     * 包私有，自检像素钉/对比度断言共用。
     */
    Color descInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getTextSecondary(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 设置简洁风格。
     * 简洁风格下节点退化为小圆点，连线变细，不画数字/对勾/图标。
     *
     * @param b true 启用简洁风格，false 关闭
     */
    public void setSimple(boolean b) {
        this.simple = b;
        revalidate();
        repaint();
    }

    /**
     * 判断是否启用了简洁风格。
     *
     * @return true 如果启用了简洁风格
     */
    public boolean isSimple() { return simple; }

    /**
     * 解析第 idx 步的最终状态。
     * 显式设置的 status 优先（覆盖 current 推导），
     * 否则：i &lt; current → FINISH、i == current → PROCESS、i &gt; current → WAIT。
     * 包内可见，供 selfCheck 中的行为断言使用。
     *
     * @param idx 步骤索引
     * @return 该步骤的解析后状态
     */
    Status resolveStatus(int idx) { return resolveStatus(idx, current); }

    /**
     * 按指定的 current 值推导第 idx 步的状态。
     * 切换动画绘制时，需要以旧 current 值再算一次作为插值起点。
     *
     * @param idx 步骤索引
     * @param cur 当前步进值
     * @return 该步骤的解析后状态
     */
    Status resolveStatus(int idx, int cur) {
        Status s = statuses.get(idx);
        if (s != null) return s;
        if (idx < cur) return Status.FINISH;
        if (idx == cur) return Status.PROCESS;
        return Status.WAIT;
    }

    /**
     * 获取步骤切换动画的当前进度值。
     * 初始为 1f（未发生切换时绘制当前状态本身），
     * {@link #setCurrent(int)} 触发后将动画从 0f 驱动至 1f。
     *
     * @return 动画进度，0=旧状态配色，1=新状态配色
     */
    float switchP() { return anim.getProgress("switch"); }

    /**
     * PROCESS（及完成态）标签墨：primary 派生到对 fillBlank ≥4.5:1（评审批 D：
     * 原 textPrimary BOLD，EP process 标签为 primary 加粗；waiting 标签仍 textRegular）。
     */
    Color processLabelInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 根据状态获取节点圆底色。
     * FINISH → PRIMARY 色（评审批 D：EP 完成态是 primary 色勾，绿/蓝/灰三色节点并存时
     * 色相跳跃；显式 SUCCESS 语义保留 success 绿）、PROCESS → PRIMARY 色、
     * ERROR → DANGER 色、WAIT → fillBlank。
     *
     * @param st 步骤状态
     * @return 节点填充颜色
     */
    private Color nodeFill(Status st) {
        switch (st) {
            case FINISH:               return solidNodeInk(theme().getPrimary());
            case SUCCESS:              return solidNodeInk(theme().getSuccess());
            case PROCESS:              return solidNodeInk(theme().getPrimary());
            case ERROR:                return solidNodeInk(theme().getDanger());
            default:                   return theme().getFillBlank(); // light #FFFFFF 与旧白一致；dark 随主题
        }
    }

    /**
     * 实心节点底 ink（Wave3 ⑥ N7，solidTypeBg 式先例）：语义色派生到白符号（对勾/叉/
     * 数字反白）≥4.5:1——生 primary #409EFF 配白符号仅 2.78:1、success 2.24、danger
     * 2.90 双主题不达标；dark 下白符号同样需要派生（白对 #409EFF 恒 2.78）。
     * 派生底对 fillBlank 页面底同样 ≥3:1（4.5 蕴含 1.4.11）。
     */
    private Color solidNodeInk(Color c) {
        return c;   // 2026-11-28 提亮裁定：语义色原色直用，白符号走「实心填充白字豁免」
    }

    /**
     * 获取节点底色（含切换动画过渡）。
     * 当存在有效切换时，在「旧 current 推导的配色」和「新 current 的配色」之间线性插值。
     *
     * @param i  步骤索引
     * @param st 该步骤的状态
     * @return 考虑了动画进度的节点底色
     */
    private Color nodeFillFor(int i, Status st) {
        Color now = nodeFill(st);
        if (switchFrom < 0 || switchFrom == current) return now;
        float p = switchP();
        if (p >= 1f) return now;
        return lerp(nodeFill(resolveStatus(i, switchFrom)), now, p);
    }

    /**
     * 根据状态获取连接线颜色。
     * 已完成（FINISH→primary 系 / SUCCESS→success 绿）→ 对应色，其他 → BORDER_BASE 色。
     *
     * @param st 步骤状态
     * @return 连接线颜色
     */
    private Color lineColor(Status st) {
        boolean done = st == Status.FINISH || st == Status.SUCCESS;
        // 评审批 D：FINISH 节点已入 primary 系，连接线随节点色（显式 SUCCESS 仍为绿）；
        // Wave3 ⑥ N7：完成线随节点走 solidNodeInk 派生（≥3 对页面底），未完成线 =
        // controlBorder 派生墨（borderBase 原值 1.33:1 不达 1.4.11）
        return done ? (st == Status.SUCCESS ? solidNodeInk(theme().getSuccess()) : solidNodeInk(theme().getPrimary()))
                    : theme().getControlBorder();
    }

    /**
     * 获取连接线颜色（含切换动画过渡）。
     *
     * @param i 步骤索引
     * @return 考虑了动画进度的连接线颜色
     */
    private Color lineColorFor(int i) {
        Color now = lineColor(resolveStatus(i));
        if (switchFrom < 0 || switchFrom == current) return now;
        float p = switchP();
        if (p >= 1f) return now;
        return lerp(lineColor(resolveStatus(i, switchFrom)), now, p);
    }

    /**
     * 校验步骤索引是否在有效范围内。
     *
     * @param idx 步骤索引
     * @throws IndexOutOfBoundsException 如果索引越界
     */
    private void checkIndex(int idx) {
        if (idx < 0 || idx >= steps.size())
            throw new IndexOutOfBoundsException("step index out of range: " + idx);
    }

    @Override public Dimension getPreferredSize() {
        int n = steps.size();
        if (direction == Direction.HORIZONTAL) {
            // 横向：两端标签边距 + 所有节点宽 + 所有连线段宽 + 节点间隙。
            // 宽度随实际标签自适应（hLabelEdgePad），保证首/末标签不越出组件边界。
            int w = 2 * hLabelEdgePad() + n * NODE_D + (n - 1) * (60 + 2 * NODE_GAP); // 连线 60px
            // 高度必须容得下「节点 + LABEL_GAP + 一行标签」。
            // 此前写死 `NODE_D + 24`（52）与 `SIMPLE_H`（24），而标签基线算到 40 还要再加字高，
            // 于是标签被容器裁掉；简洁风格 24px 更是把文字整个画到组件外面。
            // LABEL_H 是 token 常量，标签实际占高 = 平台字体 ascent+descent——macOS 逻辑
            // 字体替换后可比 Windows 高 1px+（2026-10-04 自检实证 63 > 62 裁掉下缘），
            // 取两者较大值：Windows 尺寸不变，字体更高的平台自适应撑开（hLabelBandH 同式）。
            int h = labelTopY() + hLabelBandH() + 2;
            // 描述槽位（W14-T2）：任一步有描述 → 追加「间隙 + fontSmall 一行」+ 2px 呼吸
            if (hasDescription()) {
                h += DESCRIPTION_GAP + getFontMetrics(theme().getFontSmall()).getHeight() + 2;
            }
            return new Dimension(w, h);
        } else {
            int node = simple ? SIMPLE_DOT_D : NODE_D;
            int seg = simple ? 20 : 28;
            int h = n * node + (n - 1) * (seg + 2 * NODE_GAP);
            return new Dimension(200, h);
        }
    }

    /**
     * 获取横向布局下的节点半径（简洁风格为小圆点半径）。
     */
    private int hNodeRadius() { return simple ? SIMPLE_DOT_ACTIVE_D / 2 : NODE_D / 2; }

    /**
     * 获取横向布局下节点中心的 Y 坐标。
     */
    private int hNodeCenterY() { return hNodeRadius() + 4; }

    /**
     * 获取横向布局下标签文字顶端 Y 坐标。
     * 等于节点底端 + LABEL_GAP，注意不是文字基线。
     */
    private int labelTopY() { return hNodeCenterY() + hNodeRadius() + LABEL_GAP; }

    /**
     * 标签带高（横向）：预留 LABEL_H 与实际字高取大（首选高与描述行定位同式——
     * 绘制与首选高同源，W14-T2 描述槽位从 getPreferredSize 拆出共用）。
     */
    private int hLabelBandH() {
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        return Math.max(LABEL_H, fm.getAscent() + fm.getDescent());
    }

    /**
     * 描述行顶端 Y（横向）：标签带底 + DESCRIPTION_GAP（与首选高同式，
     * 自检像素钉按此圈定描述带）。
     */
    int descTopY() { return labelTopY() + hLabelBandH() + DESCRIPTION_GAP; }

    /**
     * 横向布局两端预留的标签边距：标签以节点为中心绘制，两端必须各留出
     * 「最大标签宽的一半 + 2px 呼吸边距」与节点半径的较大者 —— 此前首节点中心
     * 固定在 NODE_D/2=14，任何宽于 28px 的标签左半都溢出组件边界被裁
     * （demo 里「填写信息」只显示「写信息」）。包私有：自检断言共用同一公式。
     */
    int hLabelEdgePad() {
        FontMetrics fm = getFontMetrics(cachedBoldFont());
        int maxW = 0;
        for (String s : steps) maxW = Math.max(maxW, fm.stringWidth(s));
        return Math.max(NODE_D / 2, (maxW + 1) / 2 + 2);
    }

    /**
     * 横向布局第 i 个节点中心的 X 坐标（绘制 / 自检断言共用，避免两套公式漂移）。
     * 首个节点中心 = hLabelEdgePad() + NODE_D/2，末个对称 —— 保证所有标签完整落在组件内。
     *
     * @param i     步骤索引
     * @param width 组件当前宽度
     * @return 节点中心 x
     */
    int hNodeCenterX(int i, int width) {
        int n = steps.size();
        int pad = hLabelEdgePad();
        int segW = (n > 1) ? Math.max(0, (width - 2 * pad - n * NODE_D) / (n - 1)) : 0;
        return pad + i * (NODE_D + segW) + NODE_D / 2;
    }

    /**
     * 获取横向布局下标签文字基线 Y 坐标。
     * 等于标签顶端 Y + 字体上延（ascent），确保文字不与节点圆重叠。
     *
     * @param fm 字体度量信息
     * @return 标签文字基线 Y 坐标
     */
    int hLabelBaseline(FontMetrics fm) { return labelTopY() + fm.getAscent(); }

    /**
     * 命中检测（A5 接线修复）：点击点 → 步骤索引。几何与绘制同源推算
     * （{@link #paintHorizontal}/{@link #paintVertical} 同式，AstBreadcrumb.itemIndexAt 先例）：
     * 命中任一步骤的<b>节点圆</b>（简洁风格按当前状态圆点直径）或<b>标签带</b>返回该步索引；
     * 步骤间隙（连线/空白）返回 -1（不触发）。
     *
     * @param p 组件坐标点击点
     * @return 命中的步骤索引；未命中 -1
     */
    private int stepIndexAt(Point p) {
        if (p == null) return -1;
        // 标签带度量取 BOLD 派生（非等待态绘制字体，宽于 PLAIN——命中带按较宽者计，两种渲染都覆盖）
        FontMetrics fm = getFontMetrics(cachedBoldFont());
        int n = steps.size();
        if (direction == Direction.HORIZONTAL) {
            int centerY = hNodeCenterY();
            int labelTop = labelTopY();
            int labelH = Math.max(LABEL_H, fm.getAscent() + fm.getDescent());
            for (int i = 0; i < n; i++) {
                int cx = hNodeCenterX(i, getWidth());
                // 节点圆（光环是装饰，不参与命中）
                int d = simple ? (resolveStatus(i) == Status.PROCESS ? SIMPLE_DOT_ACTIVE_D : SIMPLE_DOT_D) : NODE_D;
                int dx = p.x - cx, dy = p.y - centerY;
                if (dx * dx + dy * dy <= (d / 2) * (d / 2)) return i;
                // 标签带（以节点为中心绘制：labelTopY 起、宽=标签宽）
                int tw = fm.stringWidth(steps.get(i));
                if (p.y >= labelTop && p.y < labelTop + labelH
                        && p.x >= cx - tw / 2 && p.x < cx - tw / 2 + tw) return i;
            }
        } else {
            int cx = NODE_D / 2 + 4;
            int startY = NODE_D / 2 + 4;
            int segH = simple ? 24 : 36;   // 与 paintVertical 同源
            for (int i = 0; i < n; i++) {
                int cy = startY + i * (NODE_D + segH);
                int d = simple ? (resolveStatus(i) == Status.PROCESS ? SIMPLE_DOT_ACTIVE_D : SIMPLE_DOT_D) : NODE_D;
                int dx = p.x - cx, dy = p.y - cy;
                if (dx * dx + dy * dy <= (d / 2) * (d / 2)) return i;
                // 标签（节点右侧：paintNodeAndLabel 纵向参数同源）
                int tw = fm.stringWidth(steps.get(i));
                int lx = cx + NODE_D / 2 + LABEL_GAP;
                int ly = cy - NODE_D / 2 + 2;
                if (p.x >= lx && p.x < lx + tw && p.y >= ly && p.y < ly + fm.getAscent() + fm.getDescent()) return i;
            }
        }
        return -1;
    }

    @Override public Dimension getMinimumSize() { return new Dimension(NODE_D, NODE_D); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 绘制步骤条组件。
     * 根据方向选择横向或纵向绘制路径。
     *
     * @param g 图形上下文
     */
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        if (direction == Direction.HORIZONTAL) paintHorizontal(g2);
        else paintVertical(g2);
        g2.dispose();
    }

    /**
     * 绘制横向步骤条。
     * 遍历所有步骤，依次绘制节点、标签和连接线。
     *
     * @param g2 图形上下文
     */
    private void paintHorizontal(Graphics2D g2) {
        int w = getWidth();
        int n = steps.size();
        int centerY = hNodeCenterY();
        int labelTop = labelTopY();
        for (int i = 0; i < n; i++) {
            int cx = hNodeCenterX(i, w);
            // 2026-11-30 审计修复（Important：长标签居中绘制越出槽位与相邻标签重叠）——
            // 槽宽 = 组件宽/步数，标签/描述按槽宽 ellipsize（含边距钳制）
            int slotW = Math.max(NODE_D, (getWidth() - 2 * hLabelEdgePad()) / Math.max(1, steps.size()));
            String lbl = steps.get(i);
            String lblDraw = ellipsizeFm(getFontMetrics(theme().getFontBase()), lbl, slotW - 8);
            String descDraw = hasDescription() && descriptions.get(i) != null
                    ? ellipsizeFm(getFontMetrics(theme().getFontSmall()), descriptions.get(i), slotW - 8)
                    : null;
            paintNodeAndLabel(g2, i, cx, centerY, cx, labelTop, true, lblDraw, descDraw);
            // 连接线（到下一节点）
            if (i < n - 1) {
                int x1 = cx + NODE_D / 2 + NODE_GAP;
                int x2 = hNodeCenterX(i + 1, w) - NODE_D / 2 - NODE_GAP;
                g2.setColor(lineColorFor(i));
                g2.setStroke(new BasicStroke(simple ? SIMPLE_LINE_W : LINE_W));
                g2.drawLine(x1, centerY, x2, centerY);
            }
        }
    }

    /**
     * 绘制纵向步骤条。
     * 遍历所有步骤，依次绘制节点、标签（位于节点右侧）和竖向连接线。
     *
     * @param g2 图形上下文
     */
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

    /**
     * 绘制单个步骤的节点与标签。
     * 根据 simple 标志选择简洁风格或标准风格绘制节点。
     *
     * @param g2         图形上下文
     * @param i          步骤索引
     * @param cx         节点中心 X 坐标
     * @param cy         节点中心 Y 坐标
     * @param lx         标签起始 X 坐标
     * @param ly         标签起始 Y 坐标
     * @param labelCenter 标签是否居中（横向布局时为 true）
     */
    /** FontMetrics 省略号截断（审计修复辅助；AstAlert.truncate 同式）。 */
    private static String ellipsizeFm(FontMetrics fm, String text, int maxW) {
        if (text == null) return null;
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "…";
        int ellW = fm.stringWidth(ell);
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    private void paintNodeAndLabel(Graphics2D g2, int i, int cx, int cy, int lx, int ly, boolean labelCenter) {
        paintNodeAndLabel(g2, i, cx, cy, lx, ly, labelCenter, null, null);
    }

    /** 带槽宽截断文本的绘制（2026-11-30 审计：横向长标签重叠修复；null = 用原 label/description）。 */
    private void paintNodeAndLabel(Graphics2D g2, int i, int cx, int cy, int lx, int ly, boolean labelCenter,
            String labelOverride, String descOverride) {
        Status st = resolveStatus(i);
        boolean waiting = st == Status.WAIT;
        if (simple) {
            paintSimpleDot(g2, i, st, cx, cy);
        } else {
            paintFullNode(g2, i, st, cx, cy);
        }
        // 标签
        g2.setFont(theme().getFontBase().deriveFont(waiting ? Font.PLAIN : Font.BOLD));
        FontMetrics fmL = g2.getFontMetrics();
        String label = labelOverride != null ? labelOverride : steps.get(i);
        // 评审批 D：PROCESS/完成态标签 = primary 派生 BOLD（EP process 标签 primary 加粗）
        Color labelCol = waiting ? theme().getTextRegular() : processLabelInk();
        // 标签贴宿主面板底（fillBlank；light #FFFFFF 与旧白一致）
        if (waiting) assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstSteps waiting label");
        else assertContrast(processLabelInk(), theme().getFillBlank(), "AstSteps active label");
        g2.setColor(labelCol);
        if (labelCenter) {
            // ly 是标签文字的**顶端**，不是基线：必须补 getAscent()，
            // 否则基线落在节点圆内 → 文字与圆形重叠（本次修复的核心）。
            int tw = fmL.stringWidth(label);
            g2.drawString(label, lx - tw / 2, hLabelBaseline(fmL));
        } else {
            g2.drawString(label, lx, ly + fmL.getAscent());
        }
        // 描述槽位（W14-T2）：标签下方 fontSmall 一行，null 不画；横向以节点为中心
        // 居中（descTopY 同首选高公式），纵向跟随标签左对齐（标签文字底 + GAP）。
        // 简洁风格同画——与标签口径一致。
        String desc = descOverride != null ? descOverride : descriptions.get(i);
        if (desc != null) {
            g2.setFont(theme().getFontSmall());
            FontMetrics fmD = g2.getFontMetrics();
            assertContrast(descInk(), theme().getFillBlank(), "AstSteps description");
            g2.setColor(descInk());
            if (labelCenter) {
                int dw = fmD.stringWidth(desc);
                g2.drawString(desc, cx - dw / 2, descTopY() + fmD.getAscent());
            } else {
                g2.drawString(desc, lx, ly + fmL.getAscent() + fmL.getDescent()
                        + DESCRIPTION_GAP + fmD.getAscent());
            }
        }
    }

    /**
     * 绘制简洁风格节点：彩色小圆点，不画数字/对勾/图标。
     * 进行中圆点（SIMPLE_DOT_ACTIVE_D）比等待状态略大。
     *
     * @param g2 图形上下文
     * @param i  步骤索引
     * @param st 步骤状态
     * @param cx 中心 X 坐标
     * @param cy 中心 Y 坐标
     */
    private void paintSimpleDot(Graphics2D g2, int i, Status st, int cx, int cy) {
        int d = (st == Status.PROCESS) ? SIMPLE_DOT_ACTIVE_D : SIMPLE_DOT_D;
        g2.setColor(nodeFillFor(i, st));
        g2.fill(new Ellipse2D.Float(cx - d / 2f, cy - d / 2f, d, d));
    }

    /**
     * 绘制标准节点：圆形底色 +（自定义图标 / 对勾 / 叉 / 序号）。
     * 绘制顺序：光环（进行中）→ 圆形底色（含切换过渡）→ 描边（等待态）→ 内容。
     *
     * @param g2 图形上下文
     * @param i  步骤索引
     * @param st 步骤状态
     * @param cx 中心 X 坐标
     * @param cy 中心 Y 坐标
     */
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
            // Wave3 ⑥ N7：等待环 = controlBorder 派生墨（borderBase 原值 1.33:1 不达 1.4.11）
            g2.setColor(theme().getControlBorder());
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
            // 进行中节点数字：在派生节点底上使用高对比度文字（Wave3 ⑥ N7：底=solidNodeInk）
            Color numColor = pickTextColorForBg(fill);
            g2.setFont(cachedBoldFont());
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(i + 1);
            int tx = cx - fm.stringWidth(num) / 2;
            int ty = cy - fm.getHeight() / 2 + fm.getAscent();
            g2.setColor(numColor);
            assertContrast(numColor, fill, "AstSteps active node");
            g2.drawString(num, tx, ty);
        } else {
            // 等待态节点数字（白底圆内）：用 TEXT_REGULAR 保证对比度（TEXT_PLACEHOLDER 过淡）
            g2.setFont(cachedBoldFont());
            FontMetrics fm = g2.getFontMetrics();
            String num = String.valueOf(i + 1);
            int tx = cx - fm.stringWidth(num) / 2;
            int ty = cy - fm.getHeight() / 2 + fm.getAscent();
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstSteps waiting node");
            g2.drawString(num, tx, ty);
        }
    }

    // --- Self-check ---
    /**
     * 断言自检：null/空步骤与 null 监听器 IAE、current 越界 IOOB、setSteps 重置
     * 当前步、进行中/等待节点文字对比度。
     */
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

        // 对比度：进行中节点文字 vs 派生节点底（Wave3 ⑥ N7：底=solidNodeInk 派生墨）
        assertContrast(pickTextColorForBg(solidNodeInk(theme().getPrimary())),
                solidNodeInk(theme().getPrimary()), "Steps active node text on derived fill");
        // 对比度：等待节点文字 vs fillBlank 节点底（light #FFFFFF 与旧白一致）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "Steps waiting text on fillBlank");

        // ---- Wave3 ⑥ N7 双主题矩阵（1.4.11 ≥3:1）：等待环/未完成线 + 节点底/白符号 ----
        String savedStepsTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " Steps 等待环/未完成线 on 页面底 (1.4.11)", 3.0f);
                // 2026-11-28 裁定修订：节点底 = 语义色原色（白符号走「实心填充白字豁免」），
                // 契约从 ≥4.5/≥3.0 对比断言改为原色等值断言（防派生回潮再压暗）
                assert solidNodeInk(theme().getPrimary()).getRGB() == theme().getPrimary().getRGB()
                        : tn + " Steps FINISH/PROCESS 节点底应为 primary 原色";
                assert solidNodeInk(theme().getSuccess()).getRGB() == theme().getSuccess().getRGB()
                        : tn + " Steps SUCCESS 节点底/连线应为 success 原色";
                assert solidNodeInk(theme().getDanger()).getRGB() == theme().getDanger().getRGB()
                        : tn + " Steps ERROR 节点底应为 danger 原色";
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedStepsTheme);
        }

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

        // ===== 内容完整可见（2026-09-13）：横向步骤标签必须带 padding 完整落在组件内 =====
        // 复现：首节点中心固定在 NODE_D/2=14，标签以节点为中心绘制，任何宽于 28px 的
        // 标签左半都溢出组件边界被裁 —— demo 里「填写信息」只显示「写信息」。
        java.util.List<String> fitLabels = Arrays.asList("填写信息", "确认订单", "支付", "完成");
        AstSteps fit = new AstSteps(fitLabels);
        FontMetrics fmFit = fit.getFontMetrics(cachedBoldFont());
        int[] fitWidths = { fit.getPreferredSize().width, 736 }; // 首选宽 + demo BoxLayout 拉伸宽
        for (int wt : fitWidths) {
            for (int i = 0; i < fit.getStepCount(); i++) {
                int cx = fit.hNodeCenterX(i, wt);
                int tw = fmFit.stringWidth(fitLabels.get(i));
                assert cx - tw / 2 >= 2
                        : "步骤 " + i + " 标签左缘 " + (cx - tw / 2) + " 越出组件左边界（w=" + wt + "）";
                assert cx + tw - tw / 2 <= wt - 2
                        : "步骤 " + i + " 标签右缘 " + (cx + tw - tw / 2) + " 越出组件右边界（w=" + wt + "）";
            }
        }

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
        //   Wave3 ⑥ N7 后节点填充亦为 solidNodeInk 派生墨（#3077BF 级，亮度 ≈0.18 落进
        //   <0.25 扫描窗，与 PROCESS 标签墨同色无法按亮度区分）——改为按**几何排除**
        //   节点圆域（中心±(r+6)，含光环 4px 余量）后再扫文字像素。
        AstSteps sh = new AstSteps(Arrays.asList("步骤一"));
        sh.setCurrent(0);
        sh.setStepIcon(0, AstIcon.Type.STAR);   // 圆内画白色图标，避免序号干扰像素扫描

        // (a) 标签必须"装得下"：基线 + 下延 不得超出首选高度。
        //     不能用像素扫描做这件事 —— 画布就是按首选高开的，溢出部分会被画布裁掉、扫不到
        //     （简洁风格以前首选高 24 而基线算到 40，文字整个画到容器外，像素扫描却看不出）。
        FontMetrics fmL = sh.getFontMetrics(theme().getFontBase());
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
        int ncx = sh.hNodeCenterX(0, sh.getWidth());
        int ncy = sh.hNodeCenterY();
        int nskip = sh.hNodeRadius() + 6;   // 节点圆域（含 PROCESS 光环 4px）按几何排除
        int topDark = -1;
        for (int y = 0; y < simg.getHeight(); y++) {
            for (int x = 0; x < simg.getWidth(); x++) {
                if (Math.abs(x - ncx) <= nskip && Math.abs(y - ncy) <= nskip) continue;
                int argb = simg.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) < 8) continue;              // 全透明：跳过
                if (luminance(new Color(argb, true)) < 0.25f) {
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
        // 评审批 D 后 FINISH 与 PROCESS 同为 primary 系节点，节点 0 的填充过渡不可见；
        // 改锁节点 1：setCurrent(2) 后由 WAIT(fillBlank) 变为 FINISH(primary)，p=0 与 p=1 圆心必不同色。
        int nodeX = an.hNodeCenterX(1, 400);          // 第 1 个节点中心 x
        int nodeY = an.hNodeCenterY() - 11;           // 圆心上方一点：避开圆内数字/对勾笔画
        int c0 = p0.getRGB(nodeX, nodeY), c1 = p1.getRGB(nodeX, nodeY);
        assert c0 != c1
                : "节点必须参与切换过渡：p=0 与 p=1 的节点颜色相同（0x"
                  + Integer.toHexString(c0) + "）";
        // 连线（第 0→1 段）由 BORDER_BASE 变为 FINISH primary（评审批 D：连线随节点色）→ 段上取样点必不同色
        int lineY = an.hNodeCenterY();
        int lineStartX = an.hNodeCenterX(0, 400) + NODE_D / 2 + NODE_GAP;
        int lineEndX   = an.hNodeCenterX(1, 400) - NODE_D / 2 - NODE_GAP;
        int lineX = (lineStartX + lineEndX) / 2;               // 第 0 段连线中段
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

        // ---- dark 白底回归：WAIT 节点底 token 化后，深色主题下节点圆底应为 fillBlank ----
        // （WAIT 节点圆底曾硬编码 Color.WHITE，dark 下白色圆点刺眼；离屏采样圆心上方
        //   避开数字笔画验证 → finally 恢复主题）
        String savedStTheme = theme().getName();
        final Throwable[] stDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    AstSteps ds = new AstSteps(Arrays.asList("一", "二", "三"));
                    ds.setBounds(0, 0, 400, 60);
                    java.awt.image.BufferedImage dimg = renderAt(ds, 400, 60, 0f);
                    int wx = ds.hNodeCenterX(2, 400);      // 末步（WAIT）节点圆心 x
                    int wy = ds.hNodeCenterY() - 11;       // 圆心上方：避开数字笔画
                    int dpx = dimg.getRGB(wx, wy);
                    int dSample = Math.abs(((dpx >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((dpx >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((dpx & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " WAIT 节点底应为 fillBlank, px=" + dpx;
                }
            } catch (Throwable t) { stDarkErr[0] = t; }
        }}); } catch (Throwable t) { stDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedStTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedStTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (stDarkErr[0] != null) throw new RuntimeException(stDarkErr[0]);
        assert savedStTheme.equals(theme().getName()) : "Steps dark 分支后主题现场应恢复";

        // ---- II2 方向键盘：←/→ 移动 current（clamp 不环绕） ----
        AstSteps ks = new AstSteps(java.util.Arrays.asList("一", "二", "三"));
        org.swelement.framework.util.KeyboardNavSupport.assertArrowNavigable(ks,
                new int[]{java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_RIGHT}, "AstSteps");
        ks.setCurrent(1);
        Object kn = ks.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0));
        ks.getActionMap().get(kn).actionPerformed(new java.awt.event.ActionEvent(ks, 0, "k"));
        assert ks.getCurrent() == 2 : "→ 应 current+1, got " + ks.getCurrent();
        ks.getActionMap().get(kn).actionPerformed(new java.awt.event.ActionEvent(ks, 0, "k"));
        assert ks.getCurrent() == 2 : "尾步 → 应保持（无环绕）";
        Object kp = ks.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0));
        ks.getActionMap().get(kp).actionPerformed(new java.awt.event.ActionEvent(ks, 0, "k"));
        ks.getActionMap().get(kp).actionPerformed(new java.awt.event.ActionEvent(ks, 0, "k"));
        assert ks.getCurrent() == 0 : "← 两次应到 0, got " + ks.getCurrent();
        ks.getActionMap().get(kp).actionPerformed(new java.awt.event.ActionEvent(ks, 0, "k"));
        assert ks.getCurrent() == 0 : "首步 ← 应保持（无环绕）";

        // ---- A5：步骤点击多播 + 接线修复（spec §5.1：旧 setter 从不触发 → 真触发；
        //      命中检测=私有布局几何推算，节点圆/标签带命中，间隙不触发）----
        {
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            final AstSteps s5 = new AstSteps(Arrays.asList("一步", "二步", "三步"));
            s5.setBounds(0, 0, 400, 60);
            java.util.function.Consumer<Integer> a5l1 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer idx) { a5order.add("一:" + idx); }
            };
            java.util.function.Consumer<Integer> a5l2 = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer idx) { a5order.add("二:" + idx); }
            };
            s5.addStepClickListener(a5l1);
            s5.addStepClickListener(a5l2);
            // 特例钉①：合成点击命中第 2 步节点圆心 → 双监听都收且索引正确（A1 审计 0 次问题根治）
            final int c2x = s5.hNodeCenterX(2, 400), c2y = s5.hNodeCenterY();
            clickAt(s5, c2x, c2y);
            assert a5order.equals(Arrays.asList("一:2", "二:2"))
                    : "① 双监听注册序+点击真触发且索引正确: " + a5order;
            // 特例钉②：命中间隙（第 1/2 步连线中点，同 y）→ 不触发
            final int gapX = (s5.hNodeCenterX(1, 400) + s5.hNodeCenterX(2, 400)) / 2;
            clickAt(s5, gapX, c2y);
            assert a5order.size() == 2 : "② 间隙点击不得触发: " + a5order;
            // 特例钉③：标签带命中（第 0 步标签中心）→ 0
            clickAt(s5, s5.hNodeCenterX(0, 400), s5.labelTopY() + 5);
            assert a5order.equals(Arrays.asList("一:2", "二:2", "一:0", "二:0"))
                    : "③ 标签带命中第 0 步: " + a5order;
            // 特例钉④：纵向布局命中（第 1 步节点）→ 1
            final AstSteps s5v = new AstSteps(Arrays.asList("V一", "V二"));
            s5v.setDirection(Direction.VERTICAL);
            s5v.setBounds(0, 0, 200, 150);
            final java.util.List<String> a5vOrder = new java.util.ArrayList<String>();
            s5v.addStepClickListener(idx -> a5vOrder.add("v:" + idx));
            clickAt(s5v, NODE_D / 2 + 4, NODE_D / 2 + 4 + (NODE_D + 36));
            assert a5vOrder.equals(Arrays.asList("v:1")) : "④ 纵向命中第 1 步: " + a5vOrder;
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            a5order.clear();
            s5.removeStepClickListener(a5l1);
            s5.removeStepClickListener(a5l1);
            s5.removeStepClickListener(null);
            s5.removeStepClickListener(idx -> {});
            clickAt(s5, c2x, c2y);
            assert a5order.equals(Arrays.asList("二:2")) : "③ remove 幂等后仅 l2: " + a5order;
            // ④ add(null) IAE
            boolean a5threw = false;
            try { s5.addStepClickListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
            assert a5threw : "④ addStepClickListener(null) 应抛 IAE";
            // ⑤ 旧 setter 回归：null IAE 原样（文首已断言）；接线修复后 legacy 真触发、legacy 先/多播后
            a5order.clear();
            s5.setStepClickListener(idx -> a5order.add("旧:" + idx));
            clickAt(s5, c2x, c2y);
            assert a5order.equals(Arrays.asList("旧:2", "二:2"))
                    : "⑤ legacy 真触发且先于多播（旧 setter 从不触发已修复）: " + a5order;
        }

        // ---- W14-T2：切步事件（setCurrent 单点汇入：程序 / next()/prev() / ←/→ 键盘
        //      动作同源触发，载荷=新 current）+ 描述槽位（setStepDescription 渲染含文本）----
        {
            // ① setCurrent 路：Consumer<Integer> 载荷=新 current（W14-T2 口径裁定）
            final java.util.List<Integer> chHits = new ArrayList<Integer>();
            AstSteps cs = new AstSteps(Arrays.asList("一", "二", "三"));
            java.util.function.Consumer<Integer> chl = new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer idx) { chHits.add(idx); }
            };
            cs.addChangeListener(chl);
            cs.setCurrent(2);
            assert chHits.equals(Arrays.asList(2))
                    : "⑥ setCurrent 触发且载荷=新 current, got " + chHits;
            cs.setCurrent(2);   // 同值：无状态变化不触发
            assert chHits.size() == 1 : "⑥ 同值 setCurrent 不触发（无状态变化）, got " + chHits;
            // ② ←/→ 键盘路（II2 输入映射动作，经 setCurrent 同一汇点）：尾步 → 钳尾不触发、
            //    ← 触发；next()/prev() 内部走 setCurrent 同汇入
            Object knW = cs.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                    .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0));
            Object kpW = cs.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
                    .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0));
            cs.getActionMap().get(knW).actionPerformed(new java.awt.event.ActionEvent(cs, 0, "k"));
            assert chHits.size() == 1 : "⑥ 尾步 → 钳尾无状态变化不触发, got " + chHits;
            cs.getActionMap().get(kpW).actionPerformed(new java.awt.event.ActionEvent(cs, 0, "k"));
            assert chHits.equals(Arrays.asList(2, 1))
                    : "⑥ ←/→ 键盘路同汇入触发（载荷=新 current）, got " + chHits;
            assert cs.next() && chHits.equals(Arrays.asList(2, 1, 2))
                    : "⑥ next() 同汇入触发, got " + chHits;
            assert cs.prev() && chHits.equals(Arrays.asList(2, 1, 2, 1))
                    : "⑥ prev() 同汇入触发, got " + chHits;
            // ③ remove 幂等 + add(null) IAE
            cs.removeChangeListener(chl);
            cs.removeChangeListener(chl);
            cs.removeChangeListener(null);
            cs.setCurrent(0);
            assert chHits.size() == 4 : "⑥ remove 后不再触发, got " + chHits;
            boolean chThrew = false;
            try { cs.addChangeListener(null); } catch (IllegalArgumentException e) { chThrew = true; }
            assert chThrew : "⑥ addChangeListener(null) 应抛 IAE";
            // ④ 单监听器异常隔离留痕（ThemeManager/AstForm fireFieldChange 先例）：
            //    第一监听器抛 RuntimeException 不吞第二监听器、不窜出 setCurrent 调用链
            final java.util.List<String> chIso = new ArrayList<String>();
            AstSteps ci = new AstSteps(Arrays.asList("一", "二", "三"));
            ci.addChangeListener(new java.util.function.Consumer<Integer>() {
                /** 收听即炸（隔离钉探针）。 */
                @Override public void accept(Integer idx) {
                    chIso.add("boom");
                    throw new RuntimeException("steps-listener-boom");
                }
            });
            ci.addChangeListener(new java.util.function.Consumer<Integer>() {
                /** 收听。 */
                @Override public void accept(Integer idx) { chIso.add("next:" + idx); }
            });
            try {
                ci.setCurrent(1);
            } catch (RuntimeException e) {
                throw new AssertionError("Steps 切步监听器异常应被隔离，不得窜出 setCurrent 调用链", e);
            }
            assert chIso.equals(Arrays.asList("boom", "next:1"))
                    : "⑥ 第一监听器抛异常后第二监听器仍应收到回调, got " + chIso;

            // ⑤ 描述槽位：setStepDescription → 渲染含文本（绘制级像素断言）+ 高度撑开
            AstSteps ds = new AstSteps(Arrays.asList("步骤甲", "步骤乙", "步骤丙"));
            int hNoDesc = ds.getPreferredSize().height;
            ds.setStepDescription(1, "第二步说明");
            assert "第二步说明".equals(ds.getStepDescription(1)) : "⑥ getStepDescription 应回读";
            assert ds.getStepDescription(0) == null : "⑥ 未设置步描述应为 null";
            int hWithDesc = ds.getPreferredSize().height;
            assert hWithDesc > hNoDesc
                    : "⑥ 描述行应撑开首选高, got " + hWithDesc + " vs " + hNoDesc;
            java.awt.Dimension pd = ds.getPreferredSize();
            ds.setBounds(0, 0, pd.width, pd.height);
            java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                    pd.width, pd.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D dgg = dimg.createGraphics();
            dgg.setColor(Color.WHITE);
            dgg.fillRect(0, 0, pd.width, pd.height);
            try { ds.paint(dgg); } finally { dgg.dispose(); }
            Color wantDesc = ds.descInk();
            int descHits = 0;
            int descTop = ds.descTopY();
            int descBottom = Math.min(pd.height,
                    descTop + ds.getFontMetrics(theme().getFontSmall()).getHeight());
            for (int y = descTop; y < descBottom; y++) {
                for (int x = 0; x < pd.width; x++) {
                    int rgb = dimg.getRGB(x, y);
                    if (((rgb >>> 24) & 0xFF) < 200) continue;   // 跳过透明/抗锯齿边缘
                    int dd = Math.abs(((rgb >> 16) & 0xFF) - wantDesc.getRed())
                            + Math.abs(((rgb >> 8) & 0xFF) - wantDesc.getGreen())
                            + Math.abs((rgb & 0xFF) - wantDesc.getBlue());
                    if (dd <= 24) descHits++;
                }
            }
            assert descHits >= 10
                    : "⑥ 描述带内应含描述文字像素（渲染含文本）, got " + descHits;
            // 清除还原
            ds.setStepDescription(1, null);
            assert ds.getStepDescription(1) == null : "⑥ null 清除描述";
            assert ds.getPreferredSize().height == hNoDesc : "⑥ 清除后高度还原";
            // 越界
            chThrew = false;
            try { ds.setStepDescription(9, "x"); } catch (IndexOutOfBoundsException e) { chThrew = true; }
            assert chThrew : "⑥ setStepDescription 越上界 IOOB";
            chThrew = false;
            try { ds.setStepDescription(-1, "x"); } catch (IndexOutOfBoundsException e) { chThrew = true; }
            assert chThrew : "⑥ setStepDescription 负索引";
            // setSteps 整表替换清空描述
            ds.setStepDescription(2, "丙说明");
            ds.setSteps(Arrays.asList("x", "y"));
            assert ds.getStepDescription(0) == null && ds.getStepDescription(1) == null
                    : "⑥ setSteps 整表替换应清空描述";
            // 双主题描述墨对比度（descInk 派生墨 on fillBlank ≥4.5 AA）
            String savedDescTheme = theme().getName();
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(tn);
                    assertContrast(ds.descInk(), theme().getFillBlank(),
                            tn + " Steps 描述墨 on fillBlank");
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedDescTheme);
            }
            assert savedDescTheme.equals(theme().getName()) : "⑥ 描述对比度自检后主题现场应恢复";
            // 描述态双方向离屏绘制烟雾（纵向布局描述行不越界炸绘）
            final Throwable[] descErr = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstSteps dh = new AstSteps(Arrays.asList("甲", "乙", "丙"));
                dh.setStepDescription(0, "甲的说明");
                dh.setStepDescription(2, "丙的说明");
                dh.setCurrent(1);
                dh.setBounds(0, 0, 400, dh.getPreferredSize().height);
                paintTo(dh, 400, dh.getPreferredSize().height);
                AstSteps dv = new AstSteps(Arrays.asList("甲", "乙", "丙"));
                dv.setDirection(Direction.VERTICAL);
                dv.setStepDescription(1, "乙的说明");
                dv.setBounds(0, 0, 200, 240);
                paintTo(dv, 200, 240);
                AstSteps dsimple = new AstSteps(Arrays.asList("甲", "乙"));
                dsimple.setSimple(true);
                dsimple.setStepDescription(1, "简洁风格描述");
                dsimple.setBounds(0, 0, 300, dsimple.getPreferredSize().height);
                paintTo(dsimple, 300, dsimple.getPreferredSize().height);
            }}); } catch (Throwable t) { descErr[0] = t; }
            if (descErr[0] != null) throw new RuntimeException(descErr[0]);
        }

        // ---- W6 批次 B（T4）：Steps 接线 Robot 钉——死链诊断结论：注册→命中→fire 三段
        //      已在 a6affc8（A5 T4 批次）修复，合成链路/真实链路均通（探针实证）；本钉升级
        //      手势仲裁——正钉（Robot 左键单击节点 → 恰派发一次序号）；间隙反钉（节点间
        //      连线中点 → 不派发）；右键反钉；拖拽反钉（press 后 ±40px release → 不派发，
        //      press 派发式升级为 release+拖拽判据的判别钉）。真窗（JFrame+pack 宿主）+
        //      Robot 原生点击（AstChart ⑬ 先例形态，经 AstHeatmap 矩阵件共用 helper）；
        //      锚点按 pack 后实际 getWidth() 重算（几何漂移教训——探针实证 pack 重排会改
        //      节点 X 布点，写死坐标必漂移）；finally 停泊光标。headless / Robot 不可用
        //      环境跳过（打印说明）。----
        if (!GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot6 = null;
            try {
                robot6 = new java.awt.Robot();
            } catch (java.awt.AWTException ex) {
                System.out.println("AstSteps click pin skipped: Robot unavailable (" + ex + ")");
            }
            if (robot6 != null) {
                boolean animPrev6 = org.swelement.core.Animator.isAnimationsEnabled();
                JFrame pinFrame6 = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // switch 直接落终值——几何确定
                    robot6.setAutoDelay(40);
                    final AstSteps pin = new AstSteps(Arrays.asList("一步", "二步", "三步"));
                    pinFrame6 = AstHeatmap.selfCheckMatrixHostFrame(pin);
                    for (int i = 0; i < 20 && !pin.isShowing(); i++) AstChart.pumpEdt();
                    assert pin.isShowing() : "宿主窗应完成显示";
                    robot6.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降
                    // pack 后按实际宽度重锚节点几何（几何漂移教训）
                    final int node2X6 = pin.hNodeCenterX(2, pin.getWidth());
                    final int nodeY6 = 14 + 4;   // hNodeCenterY 同式（NODE_D/2 + 4）
                    final int gapX6 = (pin.hNodeCenterX(1, pin.getWidth()) + node2X6) / 2;
                    final java.util.List<Integer> hits6 = java.util.Collections.synchronizedList(
                            new ArrayList<Integer>());
                    final java.util.function.Consumer<Integer> held6 =
                            new java.util.function.Consumer<Integer>() {
                                public void accept(Integer step) { hits6.add(step); }
                            };
                    pin.addStepClickListener(held6);
                    // 正钉：节点 2 圆心左键单击 → 恰派发一次、序号 2
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot6, pin, node2X6, nodeY6,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits6.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits6.size() == 1 && hits6.get(0).intValue() == 2
                            : "正钉：节点点击应恰派发一次且序号 2, got " + hits6;
                    // 间隙反钉：节点 1/2 连线中点 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot6, pin, gapX6, nodeY6,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "间隙反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "间隙反钉：连线间隙点击不应派发, got " + hits6.size();
                    // 右键反钉：节点 2 圆心 BUTTON3 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot6, pin, node2X6, nodeY6,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "右键反钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "右键反钉：右键点击不应派发, got " + hits6.size();
                    // 拖拽反钉：节点 2 press 后拖出 40px 再 release → 不派发（方向按组件内余量）
                    int dragDx6 = node2X6 + 40 < pin.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot6, pin, node2X6, nodeY6,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx6, 0)
                            : "拖拽反钉 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits6.size() == 1 : "拖拽反钉：拖拽释放不应派发, got " + hits6.size();
                } finally {
                    if (pinFrame6 != null) {
                        AstChart.selfCheckParkCursor(robot6, pinFrame6); // 停泊纪律（AstChart ⑬）
                        pinFrame6.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev6);
                }
            }
        }

        System.out.println("AstSteps self-check OK");
    }

    /** 自检辅助：合成左键点击（PRESSED+RELEASED 同点——W6 批次 B release 派发式口径）。 */
    private static void clickAt(javax.swing.JComponent c, int x, int y) {
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
        c.dispatchEvent(new java.awt.event.MouseEvent(c, java.awt.event.MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
    }

    /**
     * 将组件画到离屏画布，并强制把切换动画通道设为指定进度。
     * 用于 selfCheck 中验证动画起点和终态的画面差异。
     *
     * @param s        步骤条组件
     * @param w        画布宽度
     * @param h        画布高度
     * @param progress 动画进度（0=旧状态，1=新状态）
     * @return 离屏图像
     */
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

    /**
     * 将指定组件绘制到离屏画布。
     *
     * @param c 要绘制的组件
     * @param w 画布宽度
     * @param h 画布高度
     */
    private static void paintTo(JComponent c, int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        gg.setColor(Color.WHITE); gg.fillRect(0, 0, w, h);
        try { c.paint(gg); } finally { gg.dispose(); }
    }

    /**
     * 入口方法：运行 selfCheck 自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSteps(java.util.Arrays.asList("a", "b")).selfCheck();
    }
}
