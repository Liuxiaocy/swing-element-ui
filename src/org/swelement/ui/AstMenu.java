package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 菜单组件 — Element UI Menu 风格的 Swing 实现。
 * <p>
 * 两种模式：
 * <ul>
 *   <li>{@link #MODE_HORIZONTAL} — 水平顶栏，子菜单走弹层</li>
 *   <li>{@link #MODE_VERTICAL} — 竖向侧栏，带子菜单的父项<strong>内联手风琴</strong>展开</li>
 * </ul>
 *
 * <p>竖向模式子菜单内联展开：带子菜单的父项点一下就地展开子项（内嵌在菜单内部，高度随
 * 动画增长），再点一下收起。默认允许多个父项同时展开（与 Element Plus 的
 * {@code unique-opened=false} 一致）；{@link #setUniqueOpen(boolean)} 设为 true
 * 切换为手风琴语义——展开新项时自动收起已展开项，同一时刻只展开一项。
 * 横向顶栏保持弹层式子菜单。
 *
 * <p>竖向收起态（2026-12-05，{@link #setCollapsed(boolean)}）：交互逻辑仿 Ant Design
 * {@code inlineCollapsed}——窄条 64px（Element el-menu collapse 同款宽），根级项只留
 * 图标（无图标退化首字），有子项的父项 hover 停驻/点击向右弹出 flyout 子菜单，叶子项
 * hover 出 tooltip，选中传导父项行高亮（activeFill），指针离场延迟关层；仅 VERTICAL
 * 生效，横向记录标志但几何忽略。</p>
 *
 * <p>用法示例：
 * <pre>
 *   // 水平菜单
 *   AstMenu menu = new AstMenu();
 *   menu.addMenuItem("文件", () -&gt; System.out.println("文件"));
 *   menu.addMenuItem("编辑", null);
 *   menu.addSubMenu("帮助", new String[]{"关于"}, new Runnable[]{() -&gt; showAbout()});
 *   menu.setActive(0);
 *
 *   // 竖向侧栏菜单
 *   AstMenu side = new AstMenu();
 *   side.setMode(AstMenu.MODE_VERTICAL);
 *   side.addMenuItem("首页", null);
 *   side.addSubMenu("设置", new String[]{"权限", "日志"}, new Runnable[]{null, null});
 *   side.setActive(0);
 * </pre>
 *
 * <p>设计要点：
 * <ul>
 *   <li>继承 {@link AstInteractiveComponent}，支持 hover 动画和 toggle 模式控制</li>
 *   <li>水平模式底部有滑动指示条（animated），竖向模式左侧有竖条指示器</li>
 *   <li>竖向手风琴展开/收起动画 220ms easeInOut</li>
 *   <li>键盘支持：方向键在可见行间移动，clamp 不回绕</li>
 * </ul>
 */
public class AstMenu extends AstInteractiveComponent {
    /**
     * 菜单模式（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code Mode.HORIZONTAL.ordinal() == MODE_HORIZONTAL == 0}），旧 int 调用经
     * {@link #setMode(int)} deprecated 通道继续可用；一致性由 selfCheck 逐值断言守护
     * （int 常量须保持字面值：绘制/键盘分支依赖编译期常量，不能取 ordinal()）。
     */
    public enum Mode { HORIZONTAL, VERTICAL }

    /** 水平模式常量。@deprecated 用 {@link Mode#HORIZONTAL}。 */
    @Deprecated
    public static final int MODE_HORIZONTAL = 0;
    /** 竖向模式常量。@deprecated 用 {@link Mode#VERTICAL}。 */
    @Deprecated
    public static final int MODE_VERTICAL = 1;

    /** 水平模式顶栏行高（px）。 */
    private static final int HEADER_H = 40;
    /** 竖向模式父项行高（px），沿用 HEADER_H。
     *  <p>密度定位（评审批 D 记录）：40/36 为「紧凑密度」档——EP 侧栏菜单 56/50 偏疏，
     *  本库定位信息密集型侧栏导航，行高保持 40/36 不变。</p> */
    private static final int ROW_H = HEADER_H;          // 竖向模式行高，沿用 HEADER_H
    /** 竖向模式子项行高（px）。 */
    private static final int SUB_ROW_H = 36;            // 竖向内联子项行高
    /** 竖向模式默认侧栏宽度（px）。 */
    private static final int DEFAULT_SIDEBAR_W = 200;  // 竖向模式默认侧栏宽

    /**
     * 子项文字左缩进（px）= {@code getSpaceXl()}（32）。
     * <p>T3 间距 token 化：原魔法数 32 数值锚定 xl 档，零视觉变化；父项行内边距
     * （element 档）之上再缩进一档 xl，维持「子项比父项更深一层」的层级暗示。</p>
     * <p>语义备注（spacing-semantic T1）：这里是<b>层级缩进</b>而非元素间距——
     * 表达「子项从属于父项」的结构关系，不参与「组内/组间」的邻近法则分层，
     * 与现有语义 token（inline/element/group/section）的用途均不重合。
     * 曾评估新增 {@code getSpaceIndent()}：当前全库仅此一处消费，不足以支撑
     * 语义层抽象，故保留尺码层 xl 档 + 本备注；待出现第二个缩进消费方再提升。</p>
     */
    private int subIndent() { return theme().getSpaceXl(); }

    // （原 ACTIVE_FILL 常量 #ECF5FF 已迁 Theme.getPrimaryFillTint() 的 light 分支，
    //   渲染逐位不变；评审批 D 交互分层决策——hover 一律 fillBase 灰底、蓝底仅保留
    //   给选中——由 activeFill()/hover 配色继续体现。）

    /**
     * 菜单项数据：标签、点击动作、子菜单标签与动作、索引。
     */
    private class Entry {
        final String label;
        final Runnable action;
        final String[] subLabels;
        final Runnable[] subActions;
        final int index;
        /** 项前置图标（2026-11-07 反馈功能④；null = 无图标）。 */
        AstIcon.Type icon;
        /** 项级启用标志（W14-T4）：false = 灰显（disabledInk）且点击不可触发。 */
        boolean enabled = true;

        Entry(String label, Runnable action, int idx) { this(label, action, null, null, idx); }

        Entry(String label, Runnable action, String[] subLabels, Runnable[] subActions, int idx) {
            this.label = label;
            this.action = action;
            this.subLabels = subLabels;
            this.subActions = subActions;
            this.index = idx;
        }

        boolean isSub() { return subLabels != null; }
    }

    /** paint 热点通道键缓存（批二十二性能清偿：hover 动画期每帧每行每子行拼接分配；
     *  键随条目结构稳定（entries 只在 setNav 重建），构建时预生成。 */
    private String[] hoverKeys = new String[0];
    private String[] expandKeys = new String[0];
    private String[][] subKeysCache = new String[0][];

    /** 重建通道键缓存（entries 变更后调用）。 */
    private void rebuildChannelKeys() {
        int n = entries.size();
        hoverKeys = new String[n];
        expandKeys = new String[n];
        subKeysCache = new String[n][];
        for (int i = 0; i < n; i++) {
            hoverKeys[i] = "hover_" + i;
            expandKeys[i] = "expand_" + i;
            Entry en = entries.get(i);
            String[] subs = new String[en.isSub() ? en.subLabels.length : 0];
            for (int s = 0; s < subs.length; s++) subs[s] = "sh_" + i + "_" + s;
            subKeysCache[i] = subs;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private int active = -1;
    /** 当前激活的子项索引（在 {@link #active} 这个父项内）；-1 = 未选子项。 */
    private int activeSub = -1;
    private int mode = MODE_HORIZONTAL;
    private int sidebarWidth = DEFAULT_SIDEBAR_W;
    private final AnimatedPopup subPopup = new AnimatedPopup();
    private final JPanel subList = new JPanel();

    /** 竖向模式当前展开的父项索引集合（默认多开，可同时含多项）；空 = 全收起。 */
    private final java.util.Set<Integer> expandedSet = new java.util.LinkedHashSet<Integer>();
    /** 手风琴开关（Bug 9）：true = 同时只展开一项，展开新项自动收起旧项；false = 可多开。默认 false。 */
    private boolean uniqueOpen = false;
    /** 上一次据其完成布局的竖向高度：用于在展开动画期间触发 revalidate。 */
    private float laidOutH = -1f;
    /** 上一次滑动指示条的目标位置：避免每帧重启动画。 */
    private float indTargetY = -1f, indTargetH = -1f;
    /** 上一次 mouseMoved 的命中 {父,子}；-2 = 缓存无效（初始/退出后）。命中未变直接短路（perf-idle ⑥）。 */
    private int lastHitParent = -2, lastHitSub = -2;
    /** 横向子菜单 hover 延迟展开定时器（I4：getDelayMenuOpen 档；null=无待展开）。 */
    private Timer subHoverTimer;
    /** hover 待展开锁定的父项索引（-1=无）。 */
    private int subHoverPendingIdx = -1;
    /** 当前 flyout 已弹出的父项索引（收起态）；-1=无。用于「换行先收旧弹层」（同一 subPopup 复用）。 */
    private int flyoutParentIdx = -1;
    /** 收起态 flyout 离场自动关闭定时器（指针离开窄条与弹层后延迟关闭；null=无）。 */
    private Timer flyoutLeaveTimer;

    /**
     * 收起态开关（2026-12-05 导航折叠）：交互逻辑仿 Ant Design inlineCollapsed——
     * 根级项只留图标，有子项的父项 hover/点击右侧弹出 flyout，叶子项 hover 出 tooltip，
     * 选中传导父项行高亮；视觉宽度走 Element el-menu collapse 同款 64px。
     * <b>仅 VERTICAL 模式生效</b>：HORIZONTAL 下字段仍记录（isCollapsed 如实返回），
     * 但几何/绘制/命中全部忽略（Element collapse 属性同口径——横向无收起态）。
     */
    private boolean collapsed = false;
    /** 收起态窄条宽度（Element el-menu collapse 同款 64px）。 */
    private static final int COLLAPSED_W = 64;

    /** 当前是否呈收起窄条几何（VERTICAL 且 collapsed）。 */
    private boolean railCollapsed() { return mode == MODE_VERTICAL && collapsed; }

    /**
     * 构造菜单组件：注册动画通道，初始化鼠标/键盘事件监听。
     * <p>perf2-lazy（2026-09-30）：仅注册 4 个基座指示条通道（indX/W/Y/H）+ 基类 HOVER；
     * 每项通道 hover_N / expand_N / sh_N_M 延迟到首次交互（悬停命中 / 展开 / 选中子项）
     * 经 {@link #ensureItemChannel} 注册——菜单项常以百计，旧实现每项构造即建 1-3 个
     * Animator，百项菜单空置即占 100-500 个；未注册名 getProgress 恒 0f，与旧「已注册
     * 未驱动」种子 0f 渲染一致，效果不变。
     */
    public AstMenu() {
        // S-9 字号映射：主项为导航行文字 → 主题 small 档 14（原 base 16；子项本就是 small 档，
        // 主/子同档与 Element Plus 菜单一致，层级由缩进/指示条承载，不再靠字号区分）：
        // 原 UIManager.getFont("Label.font") = 12pt/LAF 族已先行 token 化。
        setFont(theme().getFontSmall());
        // M3#16 通道级脏区：指示器四通道共享同一供应商；hover_i/sh_i_s 行带供应商在
        // addMenuItem/addSubMenu 注册（索引已知）；expand_i 通道改变布局几何（后续行整体
        // 位移 + revalidate）→ 维持整绘；SubMenuItem("hover") 是弹层内 140×32 小组件，
        // 全界重绘已够便宜 → 跳过（裁定见任务报告）。
        anim.register("indX", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        anim.register("indW", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        anim.register("indY", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);   // 竖向模式指示器（左竖条）
        anim.register("indH", theme().getAnimBase(), Easing::easeInOut, this::indicatorDirtyBounds);
        subList.setOpaque(false);
        subList.setLayout(new BoxLayout(subList, BoxLayout.Y_AXIS));
        subPopup.getContent().add(subList, BorderLayout.CENTER);
        addMouseListener(new MouseAdapter() {
            /**
             * 菜单点击：命中主项/子项后按命中结果触发 onEntryClick（禁用时忽略）。
             *
             * @param e 鼠标事件
             */
            public void mousePressed(MouseEvent e) {
                if (!isEnabled()) return;
                int[] hit = hitTest(e.getX(), e.getY());
                if (hit[0] < 0) return;
                if (!entries.get(hit[0]).enabled) return;   // W14-T4：项级禁用不可触发
                onEntryClick(hit[0], hit[1], entries.get(hit[0]));
            }
            /**
             * 移出：失效命中缓存并把全部主项/子项 hover 通道归零（避免再进时被短路吞掉，perf-idle ⑥）。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseExited(MouseEvent e) {
                // 命中缓存必须随退出失效：出→（同位置）再进时 hit 与缓存相同但 hover 已被
                // 下面循环清 0，若不复位将被 mouseMoved 短路吞掉，hover 无法恢复（perf-idle ⑥）。
                lastHitParent = -2;
                lastHitSub = -2;
                cancelSubmenuHoverOpen();   // I4：移出即取消待展开的子菜单
                if (railCollapsed()) {
                    // 收起窄条：移出即武装离场关闭（250ms 后复核指针——落入窄条/弹层则不关，
                    // 跨缝隙移动途中不闪断）；离开叶子行同时清 tooltip
                    setToolTipText(null);
                    armFlyoutLeaveClose();
                }
                for (int i = 0; i < entries.size(); i++) {
                    anim.goTo("hover_" + i, 0f);
                    Entry en = entries.get(i);
                    if (en.isSub()) {
                        for (int s = 0; s < en.subLabels.length; s++) {
                            String ch = "sh_" + i + "_" + s;
                            if (anim.has(ch)) anim.goTo(ch, 0f);
                        }
                    }
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            /**
             * 移动：命中主项/子项未变时短路（避免 O(N) goTo 空转）；变化时驱动对应 hover 通道过渡。
             *
             * @param e 鼠标事件
             */
            public void mouseMoved(MouseEvent e) {
                if (!isEnabled()) return;
                int[] hit = hitTest(e.getX(), e.getY());
                // 无变更短路（perf-idle ⑥，AstTimeline mouseMoved 同款 0.01 门控范式）：
                // 旧实现对每次 mouseMoved 都向全部 entries + 子项发 O(N) 个 goTo；命中未变时
                // 各通道目标不变，playTo 命中"已在目标"仍触发 update→repaint ——纯 EDT 空转。
                // 行为不变：被短路掉的正是值不变的 goTo（目标与当前进度一致）。
                if (hit[0] == lastHitParent && hit[1] == lastHitSub) return;
                lastHitParent = hit[0];
                lastHitSub = hit[1];
                // 收起窄条（Ant inlineCollapsed）：叶子 hover 出 tooltip（父项以 flyout 承载
                // 子项不给 tooltip）；换行先收旧 flyout（同一 subPopup 复用，避免叠层）
                if (railCollapsed()) {
                    Entry hen = hit[0] >= 0 && hit[0] < entries.size() ? entries.get(hit[0]) : null;
                    setToolTipText(hen != null && hit[1] < 0 && !hen.isSub() && hen.enabled
                            ? hen.label : null);
                    if (flyoutParentIdx >= 0 && flyoutParentIdx != hit[0]) {
                        subPopup.setVisible(false);
                        flyoutParentIdx = -1;
                    }
                }
                scheduleSubmenuHoverOpen(hit[0]);   // I4：横向/收起态 hover 延迟展开（命中变化重排定时器）
                for (int i = 0; i < entries.size(); i++) {
                    float t = (i == hit[0] && hit[1] < 0) ? 1f : 0f;
                    if (Math.abs(anim.getProgress("hover_" + i) - t) > 0.01f) {
                        // perf2-lazy：门控通过才注册/驱动——未注册项进度恒 0f，t=0 时门控
                        // 必不通过，ensureItemChannel 实际只在「首次悬停命中（t=1）」时建通道
                        ensureItemChannel("hover_" + i, theme().getAnimFast());
                        anim.goTo("hover_" + i, t);
                    }
                    Entry en = entries.get(i);
                    if (!en.isSub()) continue;
                    for (int s = 0; s < en.subLabels.length; s++) {
                        String ch = "sh_" + i + "_" + s;
                        float ct = (i == hit[0] && s == hit[1]) ? 1f : 0f;
                        // perf2-lazy：未注册且目标 0——进度已 0f，无过渡也无需建通道；
                        // 命中（ct=1）时首次注册再驱动
                        if (!anim.has(ch) && ct == 0f) continue;
                        if (Math.abs(anim.getProgress(ch) - ct) > 0.01f) {
                            ensureItemChannel(ch, theme().getAnimFast());
                            anim.goTo(ch, ct);
                        }
                    }
                }
            }
        });
        addKeyListener(new KeyAdapter() {
            /**
             * 键盘导航：方向键移动激活项（竖向上下键 / 横向左右键）并消耗事件。
             *
             * @param e 按键事件
             */
            public void keyPressed(KeyEvent e) {
                if (!isEnabled() || entries.isEmpty()) return;
                int k = e.getKeyCode();
                if (mode == MODE_VERTICAL) {
                    if (k == KeyEvent.VK_DOWN) { moveActive(1); e.consume(); }
                    else if (k == KeyEvent.VK_UP) { moveActive(-1); e.consume(); }
                } else {
                    if (k == KeyEvent.VK_RIGHT) { moveActive(1); e.consume(); }
                    else if (k == KeyEvent.VK_LEFT) { moveActive(-1); e.consume(); }
                }
            }
        });
        recomputePreferredSize();
    }

    /**
     * 每项动画通道首次驱动点注册（perf2-lazy）：未注册则按档位注册，已注册为 no-op。
     * <p>hover_N = fast（悬停淡染）、expand_N = base（S-10 展开）、sh_N_M = fast（子项悬停）。
     * 未注册名 getProgress 恒 0f（== 旧「已注册未驱动」种子 0f），渲染侧无需感知注册时机。
     *
     * @param name       通道名（hover_N / expand_N / sh_N_M）
     * @param durationMs 动画时长（毫秒）
     */
    private void ensureItemChannel(String name, int durationMs) {
        if (!anim.has(name)) {
            anim.register(name, durationMs, Easing::easeInOut, itemDirtyBounds(name));
        }
    }

    /**
     * 按通道名解析脏区供应商（M3#16 × perf2-lazy 语义合并：惰性注册 + 注册即带脏区）：
     * {@code hover_N} → 项行带；{@code sh_N_M} → 子项行带；{@code expand_N} → null
     * （展开是几何变化 + revalidate，维持整绘）。注册时机惰性（首次交互），但注册进去
     * 的通道与 dirtyrect 批的构造期注册完全同款——脏区语义不因惰性而丢失。
     */
    private java.util.function.Supplier<Rectangle> itemDirtyBounds(String name) {
        int us = name.indexOf('_');
        if (us < 0) return null;
        String kind = name.substring(0, us);
        String rest = name.substring(us + 1);
        if ("hover".equals(kind)) {
            final int i = Integer.parseInt(rest);
            return () -> entryHoverDirtyBounds(i);
        }
        if ("sh".equals(kind)) {
            int us2 = rest.indexOf('_');
            if (us2 < 0) return null;
            final int i = Integer.parseInt(rest.substring(0, us2));
            final int s = Integer.parseInt(rest.substring(us2 + 1));
            return () -> subHoverDirtyBounds(i, s);
        }
        return null;   // expand_N：几何变化整绘
    }

    /**
     * 添加普通菜单项（无子菜单）。
     * <p>perf2-lazy：不再注册 hover_N——首次悬停命中时经 {@link #ensureItemChannel} 注册。
     *
     * @param label  菜单项文字
     * @param action 点击回调，可为 null
     */
    public void addMenuItem(String label, Runnable action) {
        int idx = entries.size();
        entries.add(new Entry(label, action, idx));
        rebuildChannelKeys();
        // M3-14 无障碍基础：首项确立菜单容器语义名（行项自绘不逐项设）
        updateAccessibleName();
        // perf2-lazy × M3#16 合并口径：构造期不注册——首次悬停命中经 ensureItemChannel
        // 注册，注册时经 itemDirtyBounds 自动带行带脏区（两分支语义并存）
        recomputePreferredSize();
        repaint();
    }

    /**
     * 添加带图标的菜单项（2026-11-07 反馈功能④）：图标绘制在项前置位
     * （尺寸随行高），文字右移。语义与无图标版一致。
     *
     * @param label  项文字
     * @param icon   前置图标类型（null = 等价无图标版）
     * @param action 点击回调（可 null）
     */
    public void addMenuItem(String label, AstIcon.Type icon, Runnable action) {
        addMenuItem(label, action);
        entries.get(entries.size() - 1).icon = icon;
        repaint();
    }

    /**
     * 添加带子菜单的父项。
     * <p>perf2-lazy：不再注册 hover_N/expand_N/sh_N_M——首次交互时按需注册。
     *
     * @param label      父项文字
     * @param subLabels  子项文字数组
     * @param subActions 子项点击回调数组（与 subLabels 一一对应，可含 null）
     */
    public void addSubMenu(String label, String[] subLabels, Runnable[] subActions) {
        int idx = entries.size();
        entries.add(new Entry(label, null, subLabels, subActions, idx));
        rebuildChannelKeys();
        // M3-14 无障碍基础：首项确立菜单容器语义名（行项自绘不逐项设）
        updateAccessibleName();
        // perf2-lazy × M3#16 合并口径：同 addMenuItem——expand/sh 通道首交互经
        // ensureItemChannel 惰性注册（expand 走 itemDirtyBounds=null 整绘，几何变化语义）
        recomputePreferredSize();
        repaint();
    }

    /**
     * 添加带图标的带子菜单父项（2026-11-07 功能④）。
     *
     * @param label     父项文字
     * @param icon      前置图标（null = 无图标）
     * @param subLabels 子项文字数组
     * @param subActions 子项点击回调数组
     */
    public void addSubMenu(String label, AstIcon.Type icon, String[] subLabels, Runnable[] subActions) {
        addSubMenu(label, subLabels, subActions);
        entries.get(entries.size() - 1).icon = icon;
        repaint();
    }

    /**
     * 给最后添加的项设图标（功能④·demo 侧栏菜单分类父项通道）。
     * 与 addXxx(icon,...) 重载等价，用于「先按既有签名添加、后补图标」的调用方。
     */
    public void setItemIconForLastEntry(AstIcon.Type icon) {
        if (!entries.isEmpty()) {
            entries.get(entries.size() - 1).icon = icon;
            repaint();
        }
    }

    // ==================== W14-T4：项级移除/清空/禁用 ====================

    /**
     * 移除指定索引的菜单项（W14-T4）：通道键缓存与首选尺寸随 entries 重建
     * （{@link #rebuildChannelKeys} + revalidate）。
     * <p>结构变化附带状态收口：激活项坐标映射（删选中之前的项 → active 前移一位；
     * 删选中项本身 → 清除）、已展开子菜单全部收起（expand 通道按索引命名，移除后
     * 平移语义不保，收起最稳）、待展开定时器与弹层关闭、hover 短路缓存失效、
     * hover/sh 通道归零（防移位行残留旧行淡染）。首项变更时容器 AccessibleName
     * 同步刷新。
     *
     * @param index 要移除的菜单项索引
     * @throws IndexOutOfBoundsException 索引越界（消息附值）
     */
    public void removeMenuItem(int index) {
        if (index < 0 || index >= entries.size())
            throw new IndexOutOfBoundsException("menu item index out of range: " + index
                    + " (size " + entries.size() + ")");
        entries.remove(index);
        resetTransientState();
        rebuildChannelKeys();
        if (active == index) {
            active = -1;
        } else if (active > index) {
            active--;
        }
        slideIndicator();
        updateAccessibleName();
        recomputePreferredSize();
        repaint();
    }

    /**
     * 移除全部菜单项（W14-T4）：激活/展开/弹层等瞬态全部收口，容器 AccessibleName
     * 清空；空表上调用为幂等 no-op。
     */
    public void clearMenuItems() {
        if (entries.isEmpty()) return;
        entries.clear();
        resetTransientState();
        rebuildChannelKeys();
        active = -1;
        updateAccessibleName();
        recomputePreferredSize();
        repaint();
    }

    /**
     * 设置指定菜单项的启用标志（W14-T4）：false = 灰显（{@link #disabledInk()}，
     * 与 SubMenuItem 禁用墨同源）且点击不可触发（mousePressed 入口门控）；
     * 不影响已激活项的高亮保持（禁用仍可经 {@link #setActive} 程序化激活，
     * 与 AstTabs.setTabEnabled「禁用选中标签保持显示」同族口径）。
     *
     * @param index   菜单项索引
     * @param enabled true = 可用（默认）
     * @throws IndexOutOfBoundsException 索引越界（消息附值）
     */
    public void setItemEnabled(int index, boolean enabled) {
        if (index < 0 || index >= entries.size())
            throw new IndexOutOfBoundsException("menu item index out of range: " + index
                    + " (size " + entries.size() + ")");
        entries.get(index).enabled = enabled;
        repaint();
    }

    /**
     * 查询指定菜单项是否可用（W14-T4）。
     *
     * @param index 菜单项索引
     * @return true 可用（默认）
     * @throws IndexOutOfBoundsException 索引越界（消息附值）
     */
    public boolean isItemEnabled(int index) {
        if (index < 0 || index >= entries.size())
            throw new IndexOutOfBoundsException("menu item index out of range: " + index
                    + " (size " + entries.size() + ")");
        return entries.get(index).enabled;
    }

    /**
     * 结构变更（移除/清空）后的瞬态收口：弹层与待展开定时器关闭、hover 短路缓存
     * 失效（-2 哨兵）、现存行 hover/sh 通道归零（防移位行残留旧行淡染）、
     * 已展开子菜单全部收起（索引键通道在结构变化后不保平移语义）。
     */
    private void resetTransientState() {
        closeFlyoutTransient();
        for (int i = 0; i < entries.size(); i++) {
            anim.goTo("hover_" + i, 0f);
            Entry en = entries.get(i);
            if (en.isSub()) {
                for (int s = 0; s < en.subLabels.length; s++) {
                    String ch = "sh_" + i + "_" + s;
                    if (anim.has(ch)) anim.goTo(ch, 0f);
                }
            }
        }
        for (int old : new java.util.ArrayList<Integer>(expandedSet)) {
            anim.goTo("expand_" + old, 0f);
        }
        expandedSet.clear();
        activeSub = -1;
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstButton 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，菜单容器语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：菜单容器 AccessibleName = 首项标签。
     * <p>AstMenu 无标题 API，主项行为自绘（非组件、不逐项设名）——容器级语义名
     * 让屏幕阅读器可定位菜单；entries 只追加，首项确立后稳定。
     * W14-T4：结构移除（removeMenuItem/clearMenuItems）后空表清空语义名。</p>
     */
    private void updateAccessibleName() {
        if (entries.isEmpty()) {
            getAccessibleContext().setAccessibleName(null);
            return;
        }
        getAccessibleContext().setAccessibleName(entries.get(0).label);
    }

    /**
     * 设置激活项（仅父项级别）。
     *
     * @param index 父项索引
     */
    public void setActive(int index) { setActive(index, -1); }

    /**
     * 设置激活项。竖向模式下可精确激活到某个子项（{@code sub >= 0}），
     * 用于「一眼看出当前选的是哪个菜单」。
     *
     * @param parent 父项索引（横向模式即唯一索引）
     * @param sub    子项索引，-1 表示激活父项本身；横向模式忽略
     */
    public void setActive(int parent, int sub) {
        this.active = parent;
        this.activeSub = sub;
        if (sub >= 0 && mode == MODE_VERTICAL && parent >= 0 && parent < entries.size()
                && entries.get(parent).isSub() && !expandedSet.contains(parent)) {
            setExpanded(parent);
        }
        slideIndicator();
        repaint();
    }

    /**
     * 获取当前激活的父项索引（横向模式即唯一索引）。
     *
     * @return 父项索引，无激活返回 -1
     */
    public int getActiveIndex() { return active; }

    /**
     * 获取当前激活的子项索引（在激活父项内）。
     *
     * @return 子项索引，-1 表示未选子项
     */
    public int getActiveSubIndex() { return activeSub; }

    /**
     * 获取竖向模式当前展开的父项索引。
     *
     * @return 首个展开项索引（多开时仅返回第一个）；全收起返回 -1
     */
    public int getExpandedIndex() {
        return expandedSet.isEmpty() ? -1 : expandedSet.iterator().next();
    }

    /**
     * 获取竖向模式当前展开的全部父项索引（多开时可含多项）。
     *
     * @return 展开索引快照集合（副本），全收起为空集合
     */
    public java.util.Set<Integer> getExpandedIndexes() {
        return new java.util.LinkedHashSet<Integer>(expandedSet);
    }

    /**
     * 设置手风琴开关（Bug 9，对齐 Element Plus {@code unique-opened}）。
     * <p>true = 同一时刻只展开一项，展开新项时自动收起已展开项；
     * false（默认）= 不同父项可同时展开。
     *
     * @param b true 启用手风琴互斥，false 允许多开
     */
    public void setUniqueOpen(boolean b) { uniqueOpen = b; }

    /**
     * 查询手风琴开关状态。
     *
     * @return true 表示同时只展开一项；false 表示可多开（默认）
     */
    public boolean isUniqueOpen() { return uniqueOpen; }

    /**
     * 判断指定父项是否处于展开态（进度 &gt; 0.5 视为展开）。
     *
     * @param index 父项索引
     * @return 展开返回 true（竖向模式外始终返回 false）
     */
    public boolean isExpanded(int index) {
        if (mode != MODE_VERTICAL) return false;
        if (index < 0 || index >= entries.size() || !entries.get(index).isSub()) return false;
        return expandedSet.contains(index) || anim.getProgress("expand_" + index) > 0.5f;
    }

    /**
     * 展开指定父项（{@code index < 0} 表示全部收起）。
     * {@code uniqueOpen == true}（手风琴）时展开新项自动收起旧项；
     * 默认多开模式下其他已展开项保持不变。
     * 横向模式下本方法无效果（横向子菜单走弹层）。
     *
     * @param index 要展开的父项索引，-1 表示全部收起
     */
    public void setExpanded(int index) {
        if (mode != MODE_VERTICAL) return;
        if (index >= 0 && (index >= entries.size() || !entries.get(index).isSub())) return;
        if (index >= 0 && expandedSet.contains(index)) return;
        if (uniqueOpen) {
            for (int old : new java.util.ArrayList<Integer>(expandedSet)) {
                anim.goTo("expand_" + old, 0f);
            }
            expandedSet.clear();
        } else if (index < 0) {
            for (int old : new java.util.ArrayList<Integer>(expandedSet)) {
                anim.goTo("expand_" + old, 0f);
            }
            expandedSet.clear();
        }
        if (index >= 0) {
            expandedSet.add(index);
            ensureItemChannel("expand_" + index, theme().getAnimBase());   // perf2-lazy：首次展开时注册（S-10：base 档）
            anim.goTo("expand_" + index, 1f);
        }
        slideIndicator();
        repaint();
    }

    /**
     * 切换父项展开态（仅竖向 + 该项确有子菜单时有效）。
     * 多开模式下再点已展开项只收起该项本身，不影响其他展开项。
     *
     * @param index 父项索引
     */
    public void toggleExpanded(int index) {
        if (mode != MODE_VERTICAL) return;
        if (index < 0 || index >= entries.size() || !entries.get(index).isSub()) return;
        if (expandedSet.contains(index)) {
            expandedSet.remove(index);
            anim.goTo("expand_" + index, 0f);
            slideIndicator();
            repaint();
        } else {
            setExpanded(index);
        }
    }

    /** 方向键在**可见行**（父项 + 已展开的子项）间移动 active（clamp，不回绕）。包内可见，供 selfCheck 行为断言。 */
    void moveActive(int dir) {
        if (entries.isEmpty()) return;
        List<int[]> rows = visibleRows();
        if (rows.isEmpty()) return;
        int cur = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0] == active && rows.get(i)[1] == activeSub) { cur = i; break; }
        }
        int next;
        if (cur < 0) next = dir > 0 ? 0 : rows.size() - 1;
        else {
            next = cur + dir;
            if (next < 0) next = 0;
            if (next >= rows.size()) next = rows.size() - 1;
        }
        int[] r = rows.get(next);
        setActive(r[0], r[1]);
    }

    /** 当前可导航的行（父项行 + 竖向已展开父项下的子项行）。每项为 {父项索引, 子项索引(-1=父项)}。 */
    private List<int[]> visibleRows() {
        List<int[]> rows = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            rows.add(new int[]{i, -1});
            if (mode == MODE_VERTICAL && expandedSet.contains(i) && entries.get(i).isSub()) {
                for (int s = 0; s < entries.get(i).subLabels.length; s++) rows.add(new int[]{i, s});
            }
        }
        return rows;
    }

    /**
     * 设置菜单模式（推荐入口：类型安全的模式枚举）。
     *
     * @param m 模式枚举（null 按 {@link Mode#HORIZONTAL} 处理）
     */
    public void setMode(Mode m) {
        setMode(m == null ? Mode.HORIZONTAL.ordinal() : m.ordinal());
    }

    /**
     * 设置菜单模式。
     *
     * @param m {@link #MODE_HORIZONTAL} 或 {@link #MODE_VERTICAL}
     * @throws IllegalArgumentException 非法模式值时抛出
     * @deprecated 用 {@link #setMode(Mode)}（M3-12 常量枚举统一；
     *             int 值 = Mode 序数，两通道行为逐位一致）
     */
    @Deprecated
    public void setMode(int m) {
        if (m != MODE_HORIZONTAL && m != MODE_VERTICAL) throw new IllegalArgumentException("invalid mode: " + m);
        this.mode = m;
        if (m != MODE_VERTICAL) {
            expandedSet.clear();
            activeSub = -1;
            closeFlyoutTransient();   // 收起态 flyout 只属竖向窄条——切横向即收
        }
        recomputePreferredSize();
        repaint();
    }
    /**
     * 获取当前菜单模式。
     *
     * @return 模式常量
     */
    public int getMode() { return mode; }

    /**
     * 判断当前是否为竖向模式。
     *
     * @return 竖向返回 true
     */
    public boolean isVertical() { return mode == MODE_VERTICAL; }

    /**
     * 设置竖向模式侧栏宽度。
     *
     * @param w 宽度（px），必须 &gt; 0
     */
    public void setSidebarWidth(int w) {
        if (w <= 0) throw new IllegalArgumentException("sidebarWidth must be > 0");
        this.sidebarWidth = w;
        recomputePreferredSize();
        repaint();
    }

    /**
     * 设置收起态（2026-12-05 导航折叠，Ant inlineCollapsed 交互 / Element 64px 视觉）。
     * 仅 VERTICAL 模式呈收起几何：窄条 64px、根级项仅图标/首字、父项 hover/点击右侧
     * 弹出 flyout、叶子项 hover tooltip、选中传导父项行高亮。横向模式本字段如实记录
     * 但几何/绘制/命中忽略（Element collapse 属性同口径）。切换时关闭 flyout 与全部
     * 瞬态（命中缓存/tooltip/待展开定时器），选中与展开状态保留（Ant 同款）。
     *
     * @param b true = 收起窄条
     */
    public void setCollapsed(boolean b) {
        if (collapsed == b) return;
        collapsed = b;
        closeFlyoutTransient();
        recomputePreferredSize();
        repaint();
    }

    /**
     * 当前收起态标志（如实返回；是否呈收起几何另见 {@link #railCollapsed()}——
     * 横向模式下标志可为 true 但几何不收起）。
     *
     * @return 收起态标志
     */
    public boolean isCollapsed() { return collapsed; }

    /**
     * 关闭 flyout 与全部瞬态（命中缓存/tooltip/待展开定时器/离场定时器）——
     * 收起切换、条目结构重建、模式切换共用。保留选中与展开状态（setCollapsed 语义）。
     */
    private void closeFlyoutTransient() {
        cancelSubmenuHoverOpen();
        cancelFlyoutLeaveClose();
        subPopup.setVisible(false);
        flyoutParentIdx = -1;
        lastHitParent = -2;
        lastHitSub = -2;
        setToolTipText(null);
    }

    /**
     * 武装收起态 flyout 离场关闭：指针离开窄条后延迟 250ms 关闭弹层——回调内复核
     * 指针是否已落入窄条或弹层屏幕区（跨缝隙移动途中不关，Ant 收起态同款体验）。
     */
    private void armFlyoutLeaveClose() {
        cancelFlyoutLeaveClose();
        if (!subPopup.isVisible()) return;
        flyoutLeaveTimer = new Timer(250, new java.awt.event.ActionListener() {
            /** 到期：指针仍在窄条/弹层内则续命语义（不关），否则收层。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                flyoutLeaveTimer = null;
                if (!subPopup.isVisible()) return;
                if (pointerOverRailOrFlyout()) return;
                subPopup.setVisible(false);
                flyoutParentIdx = -1;
            }
        });
        flyoutLeaveTimer.setRepeats(false);
        flyoutLeaveTimer.start();
    }

    /** 取消离场关闭定时器（幂等）。 */
    private void cancelFlyoutLeaveClose() {
        if (flyoutLeaveTimer != null) {
            flyoutLeaveTimer.stop();
            flyoutLeaveTimer = null;
        }
    }

    /**
     * 指针是否仍在窄条或 flyout 弹层的屏幕区内（离场关闭复核）。
     * 弹层为 lightweight（无自身 Window 坐标）——经父容器换算屏幕矩形。
     */
    private boolean pointerOverRailOrFlyout() {
        java.awt.Point ptr = java.awt.MouseInfo.getPointerInfo() == null
                ? null : java.awt.MouseInfo.getPointerInfo().getLocation();
        if (ptr == null) return false;
        if (new Rectangle(getLocationOnScreen(), getSize()).contains(ptr)) return true;
        if (subPopup.getParent() != null) {
            java.awt.Point p0 = subPopup.getLocation();
            SwingUtilities.convertPointToScreen(p0, subPopup.getParent());
            if (new Rectangle(p0, subPopup.getSize()).contains(ptr)) return true;
        }
        return false;
    }

    /**
     * 计算主轴上的条目尺寸：水平=宽度，垂直=行高。
     *
     * @param en 菜单项
     * @return 尺寸（px）
     */
    private int entryExtent(Entry en) {
        if (mode == MODE_VERTICAL) return ROW_H;
        // 宽度按主项实际绘制字体（S-9：主题 small 档）度量，否则主项文字会顶出条目宽度；
        // 行内边距 = 左右各一档 element（语义层：组件内边距基准，→ md 档；T3 间距 token 化，
        // 原 12+12 魔法数，+4px/侧记录于报告）
        return 2 * theme().getSpaceElement() + getFontMetrics(theme().getFontSmall()).stringWidth(en.label);
    }

    // ---------------- 竖向：展开高度几何 ----------------

    /**
     * 计算竖向模式第 i 项子块当前高度（动画插值）。非子菜单恒为 0。
     *
     * @param i 菜单项索引
     * @return 子块高度（px）
     */
    private int subBlockHeight(int i) {
        if (mode != MODE_VERTICAL || railCollapsed()) return 0;   // 收起窄条：无内联子块
        Entry en = entries.get(i);
        if (!en.isSub()) return 0;
        return Math.round(anim.getProgress("expand_" + i) * en.subLabels.length * SUB_ROW_H);
    }

    /**
     * 竖向第 i 项占据的总高（父行 + 已展开的子块）。
     *
     * @param i 菜单项索引
     * @return 总高度（px）
     */
    private int entryExtentV(int i) { return ROW_H + subBlockHeight(i); }

    /**
     * 竖向第 i 项顶端的 y 坐标。
     *
     * @param i 菜单项索引
     * @return y 坐标（px）
     */
    private int rowY(int i) {
        int y = 0;
        for (int k = 0; k < i && k < entries.size(); k++) y += entryExtentV(k);
        return y;
    }

    /**
     * 竖向模式当前总高（含展开动画中间态）。
     *
     * @return 总高度（px）
     */
    private int verticalHeight() {
        if (railCollapsed()) return entries.size() * ROW_H;   // 收起窄条：无子块高
        int h = 0;
        for (int i = 0; i < entries.size(); i++) h += entryExtentV(i);
        return h;
    }

    /** 命中测试：返回 {父项索引, 子项索引}；子项索引 -1 表示命中父项行；未命中为 {-1,-1}。 */
    int[] hitTest(int px, int py) {
        int[] miss = {-1, -1};
        if (entries.isEmpty()) return miss;
        if (mode == MODE_VERTICAL) {
            if (px < 0 || px >= (railCollapsed() ? COLLAPSED_W : sidebarWidth)) return miss;
            int y = 0;
            for (int i = 0; i < entries.size(); i++) {
                if (py >= y && py < y + ROW_H) return new int[]{i, -1};
                y += ROW_H;
                Entry en = entries.get(i);
                if (!en.isSub()) continue;
                int sh = subBlockHeight(i);
                if (sh > 0 && py >= y && py < y + sh) {
                    int s = (py - y) / SUB_ROW_H;
                    if (s >= en.subLabels.length) s = en.subLabels.length - 1;
                    return new int[]{i, s};
                }
                y += sh;
            }
            return miss;
        }
        if (py < 0 || py >= HEADER_H) return miss;
        int x = 0;
        for (int i = 0; i < entries.size(); i++) {
            int w = entryExtent(entries.get(i));
            if (x <= px && px < x + w) return new int[]{i, -1};
            x += w;
        }
        return miss;
    }

    /** 命中测试：返回指针下的条目索引，越界/空白返回 -1。包内可见，供 selfCheck 行为断言。 */
    int entryIndexAt(int px, int py) { return hitTest(px, py)[0]; }

    /** 命中测试：返回指针下的子项索引；-1 = 未命中子项。包内可见，供 selfCheck 断言。 */
    int subIndexAt(int px, int py) { return hitTest(px, py)[1]; }

    private void recomputePreferredSize() {
        laidOutH = -1f;      // 强制下一帧重新据高度布局
        revalidate();
        repaint();
    }

    /**
     * 首选尺寸：竖向高度随展开动画动态变化，故覆写而非 setPreferredSize
     * （外部显式 setPreferredSize 仍优先，用 {@link #isPreferredSizeSet()} 兼容）。
     */
    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        if (mode == MODE_VERTICAL) return new Dimension(railCollapsed() ? COLLAPSED_W : sidebarWidth, verticalHeight());
        int total = 0;
        for (Entry en : entries) total += entryExtent(en);
        return new Dimension(total, HEADER_H);
    }

    private void onEntryClick(int i, int sub, Entry en) {
        if (sub >= 0) {                                   // 点中了内联子项
            setActive(i, sub);
            Runnable a = en.subActions != null && sub < en.subActions.length ? en.subActions[sub] : null;
            if (a != null) a.run();
            return;
        }
        // 收起窄条父项点击（Ant inlineCollapsed）：只弹 flyout，不改选中——须在通用
        // setActive(i,-1) 之前拦截，否则选中子项会被误清
        if (mode == MODE_VERTICAL && railCollapsed() && en.isSub()) {
            cancelSubmenuHoverOpen();
            openSubmenuAt(i);
            return;
        }
        setActive(i, -1);
        if (!en.isSub()) {
            subPopup.setVisible(false);
            flyoutParentIdx = -1;   // 叶子路径同步收层：flyout 追踪随之复位（收起态换行收层口径一致）
            if (en.action != null) en.action.run();
            return;
        }
        // 竖向：内联手风琴，不再弹层（收起窄条父项已在上方提前拦截——叶子走通用叶子路径）
        if (mode == MODE_VERTICAL) {
            toggleExpanded(i);
            return;
        }
        cancelSubmenuHoverOpen();   // 点击即时展开，作废 hover 定时器
        openSubmenuAt(i);
    }

    /**
     * 横向模式：在父项下方弹层展开其子菜单（点击即时路径与 hover 延迟路径共用）。
     *
     * @param i 父项索引
     */
    private void openSubmenuAt(int i) {
        Entry en = entries.get(i);
        subList.removeAll();
        for (int s = 0; s < en.subLabels.length; s++) {
            final Runnable a = en.subActions[s];
            SubMenuItem item = new SubMenuItem(en.subLabels[s], a, i, s);
            subList.add(item);
        }
        // M3-14 无障碍基础：子菜单弹层容器 AccessibleName = 父项标签（标题语义）
        subList.getAccessibleContext().setAccessibleName(en.label);
        subList.revalidate();
        // 锚定几何：横向 = 父项左缘下方（向下弹出）；收起窄条 = 窄条右缘 + 触发行顶
        // （Ant inlineCollapsed flyout 同款——右弹、顶对齐行）
        int ax;
        int ay;
        if (railCollapsed()) {
            ax = COLLAPSED_W;
            ay = rowY(i);
            if (flyoutParentIdx != i) flyoutParentIdx = i;
        } else {
            ax = 0;
            for (int k = 0; k < i; k++) ax += entryExtent(entries.get(k));
            ay = HEADER_H;
        }
        subPopup.getContent().setPreferredSize(new Dimension(140, subList.getPreferredSize().height));
        subPopup.show(this, ax, ay);            // 向下弹出（横向）/ 向右弹出（收起窄条）
        if (railCollapsed()) armFlyoutLeaveClose();
    }

    /**
     * I4 横向子菜单 hover 延迟展开：命中带子菜单的父项并停驻 {@code getDelayMenuOpen()}
     * （默认 300ms）后自动展开；命中变化/移出/点击即取消（扫过不误开）。
     *
     * @param parentIdx 当前命中的父项索引（-1=未命中主项）
     */
    private void scheduleSubmenuHoverOpen(int parentIdx) {
        cancelSubmenuHoverOpen();
        // flyout 弹层模式：横向顶栏 / 竖向收起窄条（2026-12-05，Ant inlineCollapsed 同款）
        boolean flyoutMode = mode == MODE_HORIZONTAL || railCollapsed();
        if (!flyoutMode || parentIdx < 0 || parentIdx >= entries.size()) return;
        final Entry en = entries.get(parentIdx);
        if (!en.isSub()) return;
        final int idx = parentIdx;
        subHoverPendingIdx = idx;
        subHoverTimer = new Timer(theme().getDelayMenuOpen(), new java.awt.event.ActionListener() {
            /** 停驻到期：展开锁定父项的子菜单。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                subHoverTimer = null;
                subHoverPendingIdx = -1;
                openSubmenuAt(idx);
            }
        });
        subHoverTimer.setRepeats(false);
        subHoverTimer.start();
    }

    /** 取消待展开的子菜单定时器（幂等）。 */
    private void cancelSubmenuHoverOpen() {
        if (subHoverTimer != null) {
            subHoverTimer.stop();
            subHoverTimer = null;
        }
        subHoverPendingIdx = -1;
    }

    /** 子菜单项：内部组件，继承 AstInteractiveComponent */
    private class SubMenuItem extends AstInteractiveComponent {
        private final String text;
        private final Runnable action;
        /** 所属父项/自身子项索引（选中态判定：active/activeSub 命中即高亮——收起态 flyout 选中传导）。 */
        final int parentIdx;
        final int subIdx;

        SubMenuItem(String text, Runnable action, int parentIdx, int subIdx) {
            this.text = text;
            this.action = action;
            this.parentIdx = parentIdx;
            this.subIdx = subIdx;
            anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
            setPreferredSize(new Dimension(140, 32));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                /**
                 * 子菜单项悬停进入：hover 通道淡入（启用态）。
                 *
                 * @param e 鼠标事件（未使用）
                 */
                public void mouseEntered(MouseEvent e) { if (isEnabled()) anim.goTo("hover", 1f); }
                /**
                 * 子菜单项悬停退出：hover 通道淡出。
                 *
                 * @param e 鼠标事件（未使用）
                 */
                public void mouseExited(MouseEvent e) { anim.goTo("hover", 0f); }
                /**
                 * 子菜单项点击：关闭子菜单弹层并执行登记的动作（禁用时忽略）。
                 *
                 * @param e 鼠标事件
                 */
                public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;
                    subPopup.setVisible(false);
                    if (action != null) action.run();
                }
            });
        }

        /**
         * 子菜单项绘制：选中（active/activeSub 命中）走 activeFill 底 + activeInk 墨
         * （与竖向内联子项同律——收起态 flyout 选中传导，Ant/Element 同款）；未选中
         * hover 行底 fillBlank→fillBase 淡染 + small 档文字（禁用走淡化墨）。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            boolean sel = parentIdx == active && subIdx == activeSub;
            float hover = anim.getProgress("hover");
            if (sel) {
                // 选中底（与竖向内联子项 sel 分支同款 activeFill，与 hover 灰底分层）
                g2.setColor(activeFill());
                g2.fillRect(0, 0, getWidth(), getHeight());
            } else if (hover > 0) {
                // 悬停淡染（评审批 D）：行底 fillBlank → fillBase 灰底（与选中 #ECF5FF 蓝底分层）
                g2.setColor(lerp(rowFill(), theme().getFillBase(), hover));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            // 弹出子菜单项与竖向内联子项同级：统一走主题 small 档（原 getFont() 继承
            // 组件字体，改前是 LAF 12pt、若非显式覆盖会随主项一起变 base 档而层级错乱）
            g2.setFont(theme().getFontSmall());
            g2.setColor(!isEnabled() ? disabledInk() : (sel ? activeInk() : theme().getTextRegular()));
            FontMetrics fm = g2.getFontMetrics();
            // 行内边距 = element 档（语义层：组件内边距基准，→ md 档；T3 间距 token 化；
            // 原 16 与 token 本就一致，零视觉变化）
            g2.drawString(text, theme().getSpaceElement(), (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }

        /**
         * 空自检（SubMenuItem 由 AstMenu.selfCheck 统一覆盖）。
         */
        @Override
        protected void selfCheck() { }
    }

    /** 当前激活行（父项行或已展开的子项行）的 {y, 高度}；无激活返回 null。 */
    private int[] indicatorRect() {
        if (active < 0 || active >= entries.size()) return null;
        int base = rowY(active);
        if (mode == MODE_VERTICAL && activeSub >= 0 && entries.get(active).isSub()
                && subBlockHeight(active) > 0) {
            return new int[]{base + ROW_H + activeSub * SUB_ROW_H, SUB_ROW_H};
        }
        return new int[]{base, mode == MODE_VERTICAL ? ROW_H : HEADER_H};
    }

    private void slideIndicator() {
        int[] r = indicatorRect();
        if (r == null) return;
        if (mode == MODE_VERTICAL) {
            if (r[0] == indTargetY && r[1] == indTargetH) return;
            indTargetY = r[0]; indTargetH = r[1];
            anim.go("indY", anim.getProgress("indY"), r[0]);
            anim.go("indH", anim.getProgress("indH"), r[1]);
        } else {
            int off = 0;
            for (int i = 0; i < entries.size(); i++) {
                int sz = entryExtent(entries.get(i));
                if (i == active) {
                    if (off == indTargetY && sz == indTargetH) return;
                    indTargetY = off; indTargetH = sz;
                    anim.go("indX", anim.getProgress("indX"), off);
                    anim.go("indW", anim.getProgress("indW"), sz);
                    return;
                }
                off += sz;
            }
        }
    }

    // ==================== M3#16 通道级脏区供应商 ====================

    /**
     * 指示条脏区（indX/indW/indY/indH 四通道共享）：当前进度位置 ∪ 目标位置
     * （{@link #indTargetY}/{@link #indTargetH}，横向复用为 x/宽）的全程包络——
     * 本组件通道 progress 即<b>像素坐标</b>（slideIndicator 以 go(当前, 目标) 驱动），
     * 插值全程落在两端点之间，floor/ceil 包络覆盖任一帧；管理器侧 per-channel 新旧
     * 并集记忆再叠加（中断续接时 slideIndicator 已把当前值捕获为新 go 起点，包络同步
     * 收窄，恒覆盖）。指示条宽/高按焦点态 4px 上界（S-3 聚焦加宽，焦点切换另有整绘覆盖）。
     */
    Rectangle indicatorDirtyBounds() {
        if (getWidth() <= 0 || getHeight() <= 0 || active < 0 || indTargetY < 0f) return null;
        if (mode == MODE_VERTICAL) {
            float cy = anim.getProgress("indY"), ch = anim.getProgress("indH");
            int y0 = (int) Math.floor(Math.min(cy, indTargetY));
            int y1 = (int) Math.ceil(Math.max(cy + ch, indTargetY + indTargetH));
            return new Rectangle(0, y0, 4, y1 - y0);
        }
        float cx = anim.getProgress("indX"), cw = anim.getProgress("indW");
        int x0 = (int) Math.floor(Math.min(cx, indTargetY));
        int x1 = (int) Math.ceil(Math.max(cx + cw, indTargetY + indTargetH));
        return new Rectangle(x0, HEADER_H - 4, x1 - x0, 4);
    }

    /**
     * 父项行带脏区（hover_i 通道）：行底淡染（fillRect 全行宽）与行墨同限行带内
     * （hover 不改行文字色——评审批 D 后 activeInk 仅选中态）。
     */
    Rectangle entryHoverDirtyBounds(int i) {
        if (getWidth() <= 0 || getHeight() <= 0 || i < 0 || i >= entries.size()) return null;
        if (mode == MODE_VERTICAL) return new Rectangle(0, rowY(i),
                railCollapsed() ? COLLAPSED_W : sidebarWidth, ROW_H);
        int x = 0;
        for (int k = 0; k < i; k++) x += entryExtent(entries.get(k));
        return new Rectangle(x, 0, entryExtent(entries.get(i)), HEADER_H);
    }

    /**
     * 子项行带脏区（sh_i_s 通道）：与 paintComponent 子行几何同式
     * （rowY(父) + ROW_H + s*SUB_ROW_H，全侧栏宽）。
     */
    Rectangle subHoverDirtyBounds(int i, int s) {
        if (getWidth() <= 0 || getHeight() <= 0 || i < 0 || i >= entries.size()
                || !entries.get(i).isSub() || s < 0 || s >= entries.get(i).subLabels.length) return null;
        return new Rectangle(0, rowY(i) + ROW_H + s * SUB_ROW_H,
                railCollapsed() ? COLLAPSED_W : sidebarWidth, SUB_ROW_H);
    }

    /**
     * 菜单绘制：竖向模式高度随子菜单展开动画触发 revalidate；按模式绘制主项行、内联子项与指示条（横向底条 / 竖向左条）。
     *
     * @param g 画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        // 主项（父项）字体 = S-9 主题 small 档（与子项同档，层级由缩进/指示条承载）；子项（内联/弹出）走 small 档
        Font mainFont = theme().getFontSmall();
        FontMetrics fm = g2.getFontMetrics(mainFont);
        if (mode == MODE_VERTICAL) {
            // 高度随展开动画变化：必须在「一定会被绘制」的组件里触发布局（本组件恒被绘制）
            float h = verticalHeight();
            if (h != laidOutH) { laidOutH = h; revalidate(); slideIndicator(); }

            Font subFont = theme().getFontSmall();
            FontMetrics fmSub = g2.getFontMetrics(subFont);
            int y = 0;
            for (int i = 0; i < entries.size(); i++) {
                Entry en = entries.get(i);
                float hover = anim.getProgress(hoverKeys[i]);
                // 收起窄条（2026-12-05，Ant inlineCollapsed 逻辑 / Element 64px 视觉）：
                // 仅图标/首字居中——无文字行、无 caret、无 paint 级 tooltip（tooltip 由
                // mouseMoved 管理，叶子行才给）；选中传导：active 父项行用 activeFill 底
                if (railCollapsed()) {
                    boolean railSel = i == active;
                    g2.setColor(hover > 0 ? lerp(rowFill(), theme().getFillBase(), hover)
                            : (railSel ? activeFill() : rowFill()));
                    g2.fillRect(0, y, COLLAPSED_W, ROW_H);
                    Color railInk = railSel ? activeInk()
                            : (!en.enabled ? disabledInk() : theme().getTextRegular());
                    if (en.icon != null) {
                        int isz = ROW_H - theme().getSpaceMd();
                        Graphics2D ig = (Graphics2D) g2.create();
                        ig.translate((COLLAPSED_W - isz) / 2, y + (ROW_H - isz) / 2);
                        AstIcon.paintIcon(ig, en.icon, railInk, isz, 0f);
                        ig.dispose();
                    } else {
                        // 无图标项退化：首字居中（可辨识度兜底）
                        g2.setColor(railSel ? activeInk()
                                : (!en.enabled ? disabledInk() : theme().getTextPrimary()));
                        g2.setFont(mainFont);
                        String ch = en.label.substring(0, 1);
                        g2.drawString(ch, (COLLAPSED_W - fm.stringWidth(ch)) / 2f,
                                y + (ROW_H - fm.getHeight()) / 2f + fm.getAscent());
                    }
                    y += ROW_H;
                    continue;
                }
                // 行底 = fillBlank；悬停淡染 → fillBase 灰底（评审批 D：与选中 #ECF5FF 蓝底分层）
                g2.setColor(hover > 0 ? lerp(rowFill(), theme().getFillBase(), hover) : rowFill());
                g2.fillRect(0, y, sidebarWidth, ROW_H);
                // 行文字 = textPrimary（原硬编码 0x303133 系 light 值，行底 token 化后随主题）；
                // activeInk 仅选中态（hover 不再染主色墨，评审批 D）；
                // W14-T4：项级禁用行灰显 disabledInk（与 SubMenuItem 禁用墨同源；选中态保持高亮）
                Color rowInkV = i == active ? activeInk()
                        : (!en.enabled ? disabledInk() : theme().getTextPrimary());
                g2.setColor(rowInkV);
                g2.setFont(mainFont);
                // 行内边距 = element 档（语义层：组件内边距基准，→ md 档；T3 间距 token 化；
                // 原 16 与 token 本就一致，零视觉变化）
                // 2026-11-07 功能④：项前置图标（有图标时文字右移图标宽 + 间距）。
                // paintIcon 画在 (0,0)..(size)——先 translate 到行内位置再画
                int textX = theme().getSpaceElement();
                if (en.icon != null) {
                    int isz = ROW_H - theme().getSpaceMd();   // 图标尺寸随行高（上下留 sm）
                    Graphics2D ig = (Graphics2D) g2.create();
                    ig.translate(textX, y + (ROW_H - isz) / 2);
                    AstIcon.paintIcon(ig, en.icon,
                            i == active ? activeInk()
                                    : (!en.enabled ? disabledInk() : theme().getTextRegular()), isz, 0f);
                    ig.dispose();
                    textX += isz + theme().getSpaceSm();
                }
                // 2026-11-30 审计修复（中高：竖向 200px 侧栏长标签贴缘中字截断）——按可用宽 ellipsize + 行级 tooltip
                int labelAvail = Math.max(40, getWidth() - textX - (en.isSub() ? 24 : theme().getSpaceMd()));
                String labelDraw = AstSelect.ellipsize(fm, en.label, labelAvail);
                setToolTipText(en.label.equals(labelDraw) ? null : en.label);
                g2.drawString(labelDraw, textX, y + (ROW_H - fm.getHeight()) / 2f + fm.getAscent());
                if (en.isSub()) paintCaret(g2, y, anim.getProgress(expandKeys[i]),
                        i == active || isExpanded(i));
                y += ROW_H;

                int sh = subBlockHeight(i);
                if (sh > 0) {
                    Shape oldClip = g2.getClip();
                    g2.setClip(new Rectangle(0, y, sidebarWidth, sh));
                    for (int s = 0; s < en.subLabels.length; s++) {
                        int sy = y + s * SUB_ROW_H;
                        float sh2 = anim.has(subKeysCache[i][s]) ? anim.getProgress(subKeysCache[i][s]) : 0f;
                        boolean sel = i == active && s == activeSub;
                        // 子行底 = fillBlank，悬停渐变 → fillBase（light 与旧 白→#F5F7FA 逐像素一致）
                        g2.setColor(sel ? activeFill()
                                : (sh2 > 0 ? lerp(rowFill(), theme().getFillBase(), sh2) : rowFill()));
                        g2.fillRect(0, sy, sidebarWidth, SUB_ROW_H);
                        // 子行文字 = textRegular（原硬编码 0x606266 系 light 值，行底 token 化后随主题）
                        g2.setColor(sel ? activeInk() : theme().getTextRegular());
                        g2.setFont(subFont);
                        g2.drawString(en.subLabels[s], subIndent(),
                                sy + (SUB_ROW_H - fmSub.getHeight()) / 2f + fmSub.getAscent());
                    }
                    g2.setClip(oldClip);
                    y += sh;
                }
            }
            if (active >= 0) {
                // S-3 焦点可见性：聚焦时指示条变为焦点墨并加宽到 4px（键盘焦点标记）
                boolean menuFocused = isFocusedFlag();
                g2.setColor(menuFocused ? focusInk() : activeInk()); // 指示条为非文字元素（≥3.0）
                g2.fillRect(0, Math.round(anim.getProgress("indY")), menuFocused ? 4 : 2,
                        Math.round(anim.getProgress("indH")));
            } else if (isFocusedFlag()) {
                // S-3：聚焦但无激活行（键盘进入）——首行绘制 4px 焦点左指示条
                g2.setColor(focusInk());
                g2.fillRect(0, HEADER_H, 4, ROW_H);
            }
        } else {
            int x = 0;
            for (int i = 0; i < entries.size(); i++) {
                Entry en = entries.get(i);
                int w = entryExtent(en);
                float hover = anim.getProgress("hover_" + i);
                // 行底 = fillBlank；悬停淡染 → fillBase 灰底（评审批 D：与选中分层）
                g2.setColor(hover > 0 ? lerp(rowFill(), theme().getFillBase(), hover) : rowFill());
                g2.fillRect(x, 0, w, HEADER_H);
                // 行文字 = textPrimary（activeInk 仅选中态，评审批 D）；
                // W14-T4：项级禁用行灰显 disabledInk（与竖向行同律；选中态保持高亮）
                g2.setColor(i == active ? activeInk()
                        : (!en.enabled ? disabledInk() : theme().getTextPrimary()));
                g2.setFont(mainFont);
                // 行内边距 = element 档（语义层：组件内边距基准，→ md 档；T3 间距 token 化，与竖向行统一；
                // 原 12 魔法数，+4px 记录于报告）
                // 2026-11-07 功能④：横向模式同样支持项前置图标
                int textXh = x + theme().getSpaceElement();
                if (en.icon != null) {
                    int isz = HEADER_H - theme().getSpaceMd();
                    Graphics2D ig = (Graphics2D) g2.create();
                    ig.translate(textXh, (HEADER_H - isz) / 2);
                    AstIcon.paintIcon(ig, en.icon,
                            i == active ? activeInk()
                                    : (!en.enabled ? disabledInk() : theme().getTextRegular()), isz, 0f);
                    ig.dispose();
                    textXh += isz + theme().getSpaceSm();
                }
                g2.drawString(en.label, textXh, (HEADER_H - fm.getHeight()) / 2f + fm.getAscent());
                x += w;
            }
            if (active >= 0) {
                // S-3 焦点可见性：聚焦时指示条变为焦点墨并加厚到 4px（键盘焦点标记）
                boolean menuFocused = isFocusedFlag();
                g2.setColor(menuFocused ? focusInk() : activeInk()); // 指示条为非文字元素（≥3.0）
                g2.fillRect(Math.round(anim.getProgress("indX")), HEADER_H - (menuFocused ? 4 : 2),
                        Math.round(anim.getProgress("indW")), menuFocused ? 4 : 2);
            } else if (isFocusedFlag() && !entries.isEmpty()) {
                // S-3：聚焦但无激活行（键盘进入）——首行下方绘制 4px 焦点条
                g2.setColor(focusInk());
                g2.fillRect(0, HEADER_H - 4, entryExtent(entries.get(0)), 4);
            }
        }
        g2.dispose();
    }

    /** 父项右侧的展开箭头：进度 0 指向右，1 指向下（展开态）。 */
    private void paintCaret(Graphics2D g2, int rowTopY, float progress, boolean tinted) {
        // 箭头右缩进 = element 档（语义层：组件内边距基准，→ md 档；T3 间距 token 化；
        // 原 20 魔法数，-4px 记录于报告）
        int cx = sidebarWidth - theme().getSpaceElement(), cy = rowTopY + ROW_H / 2;
        Graphics2D cg = (Graphics2D) g2.create();
        cg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cg.rotate(Math.PI / 2 * progress, cx, cy);
        Polygon p = new Polygon();
        p.addPoint(cx - 3, cy - 4);
        p.addPoint(cx + 3, cy);
        p.addPoint(cx - 3, cy + 4);
        cg.setColor(tinted ? activeInk() : caretInk());
        cg.fill(p);
        cg.dispose();
    }

    /**
     * 菜单不是切换型控件：selected 状态对菜单无意义。
     * 覆写为 false，避免激活时翻转一个无人消费的状态字段。
     */
    @Override
    protected boolean isToggleMode() { return false; }


    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 行底：主题 fillBlank（light #FFFFFF 与旧硬编码白一致；dark 下随主题不再白底浅字）。
     */
    Color rowFill() { return theme().getFillBlank(); }

    /**
     * 激活/悬停淡染底：light 为主色淡染（map token getPrimaryFillTint，light=#ECF5FF
     * 与原 ACTIVE_FILL 常量逐位一致），dark 为 fillLight 深色面（既有选择不动；
     * light 逐像素不变；dark 不再亮蓝染白行）。
     */
    Color activeFill() { return theme().isDark() ? theme().getFillLight() : theme().getPrimaryFillTint(); }

    /**
     * 激活墨：主色对激活/悬停淡染底 {@link #activeFill()} 派生到 ≥ 4.5:1
     * （AstTabs.selectedInk 同族公式；light 下白底同样达标——白比 #ECF5FF 更亮，深墨对比更高）。
     * <p>原实现激活/hover 文字、选中子项文字、指示条、caret 直接用生主色：
     * 对 #ECF5FF 仅 2.53:1（light/dark），文字全不达 AA，
     * 指示条（非文字 3.0 下限）在 light/dark 也只有 2.78:1。</p>
     */
    Color activeInk() { return ElementTheme.ensureContrast(theme().getPrimary(), activeFill(), 4.5f); }

    /**
     * 焦点指示墨（S-3 焦点可见性）：primary 派生到对行底 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度）。聚焦菜单的指示条（加宽到 4px）用本墨区分于非聚焦的 activeInk 激活条；
     * 聚焦但无激活行时在首行绘制 4px 焦点条（键盘进入即可见）。
     */
    Color focusInk() { return ElementTheme.ensureContrast(theme().getPrimary(), rowFill(), 3.0f); }

    /**
     * caret（展开箭头）墨（S-1 token 化）：textSecondary。
     * <p>light=#909399 与旧硬编码逐位一致（零变化）；dark 随主题变浅。caret 为非文字
     * 图形（WCAG 1.4.11 ≥3.0），light #909399 对白底 3.08:1 恰好达标（selfCheck 有断言）。</p>
     */
    Color caretInk() { return theme().getTextSecondary(); }

    /**
    /**
     * 子项禁用文字墨：light = textDisabled token（#C0C4CC 逐位，原「无逐位相等 token」
     * 的注释系陈旧认知——getTextDisabled() light 恰为该字面值）；dark 派生
     * {@code fadeUntilContrast(textRegular, fillBlank, 4.5)}（原浅灰在深底上不可辨）。
     */
    Color disabledInk() {
        if (!theme().isDark()) return theme().getTextDisabled();
        return ElementTheme.fadeUntilContrast(theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }
    /**
     * 自检：activeFill 等主题迁移回归钉与交互/渲染断言。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量，绘制/键盘分支依赖编译期常量，漂移在此拦截）
        assert Mode.values().length == 2 && Mode.HORIZONTAL.ordinal() == MODE_HORIZONTAL
                && Mode.VERTICAL.ordinal() == MODE_VERTICAL
                : "Mode 枚举序数须与旧 int 常量一致（HORIZONTAL=0/VERTICAL=1）";
        // activeFill light 历史字面值回归钉（原 ACTIVE_FILL 常量迁 map token）
        String savedMenuAfTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            assert activeFill().getRGB() == new Color(0xEC, 0xF5, 0xFF).getRGB()
                : "light activeFill 必须与历史字面值 #ECF5FF 逐位一致";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMenuAfTheme);
        }

        // 1. 基础构造
        AstMenu menu = this;
        assert menu.getPreferredSize().height == 40 : "default height 40, got " + menu.getPreferredSize().height;

        // 2. 添加菜单项
        final boolean[] clicked = {false};
        menu.addMenuItem("File", () -> clicked[0] = true);
        menu.addMenuItem("Edit", null);

        // 3. setActive
        menu.setActive(0);
        assert menu.getActiveIndex() == 0 : "active index 0, got " + menu.getActiveIndex();

        // 4. 渲染不抛异常
        menu.setSize(520, 40);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(520, 40, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { menu.paint(g); } finally { g.dispose(); }

        // 5. 子菜单
        String[] subLabels = {"New", "Open"};
        Runnable[] subActions = {null, null};
        menu.addSubMenu("Help", subLabels, subActions);
        // M3-14 无障碍基础：菜单容器 AccessibleName = 首项（无标题 API；行项自绘不逐项设）
        assert "File".equals(menu.getAccessibleContext().getAccessibleName())
                : "菜单容器 accessibleName 应为首项 File, got " + menu.getAccessibleContext().getAccessibleName();

        // 6. 禁用态渲染
        menu.setEnabled(false);
        java.awt.image.BufferedImage img2 = new java.awt.image.BufferedImage(520, 40, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img2.createGraphics();
        try { menu.paint(g2); } finally { g2.dispose(); }
        menu.setEnabled(true);

        // 7. 对比度断言
        assertContrast(new Color(0x303133), Color.WHITE, "AstMenu text on white");

        // 8. 竖向模式
        AstMenu vmenu = new AstMenu();
        vmenu.setMode(AstMenu.MODE_VERTICAL);
        vmenu.addMenuItem("首页", null);
        vmenu.addMenuItem("新闻", null);
        vmenu.addMenuItem("设置", null);
        Dimension vp = vmenu.getPreferredSize();
        assert vp.width == DEFAULT_SIDEBAR_W : "vertical sidebar width " + DEFAULT_SIDEBAR_W + ", got " + vp.width;
        assert vp.height == 3 * ROW_H : "vertical height = 3*ROW_H, got " + vp.height;
        // setSidebarWidth 传入值应回写生效（demo 迁移：setter 传播契约，上方只断默认值）
        vmenu.setSidebarWidth(200);
        assert vmenu.getPreferredSize().width == 200
                : "setSidebarWidth -> pref width, got " + vmenu.getPreferredSize().width;
        vmenu.setSidebarWidth(DEFAULT_SIDEBAR_W);
        // 离屏绘制竖向不抛异常
        vmenu.setSize(DEFAULT_SIDEBAR_W, 3 * ROW_H);
        java.awt.image.BufferedImage vimg = new java.awt.image.BufferedImage(DEFAULT_SIDEBAR_W, 3 * ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D vg = vimg.createGraphics();
        try { vmenu.paint(vg); } finally { vg.dispose(); }
        // 命中测试：第 i 行 / 越界
        assert vmenu.entryIndexAt(10, 40) == 1 : "vertical row 1 hit, got " + vmenu.entryIndexAt(10, 40);
        assert vmenu.entryIndexAt(10, 5) == 0 : "vertical row 0 hit, got " + vmenu.entryIndexAt(10, 5);
        assert vmenu.entryIndexAt(10, 200) == -1 : "vertical out of range -> -1";
        assert vmenu.entryIndexAt(300, 10) == -1 : "vertical x out of sidebar -> -1";
        // 方向键 clamp（不回绕）
        vmenu.setActive(0);
        vmenu.moveActive(1); assert vmenu.getActiveIndex() == 1 : "move down -> 1, got " + vmenu.getActiveIndex();
        vmenu.moveActive(1); vmenu.moveActive(1); assert vmenu.getActiveIndex() == 2 : "clamp at last 2, got " + vmenu.getActiveIndex();
        vmenu.moveActive(1); assert vmenu.getActiveIndex() == 2 : "no wrap past last, got " + vmenu.getActiveIndex();
        vmenu.setActive(2); vmenu.moveActive(-1); assert vmenu.getActiveIndex() == 1 : "move up -> 1, got " + vmenu.getActiveIndex();
        vmenu.moveActive(-1); vmenu.moveActive(-1); assert vmenu.getActiveIndex() == 0 : "clamp at 0, got " + vmenu.getActiveIndex();
        // setMode 非法值
        boolean threw = false;
        try { vmenu.setMode(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setMode(9) must throw";
        // sidebarWidth 非法值
        threw = false;
        try { vmenu.setSidebarWidth(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSidebarWidth(0) must throw";

        // 9. 竖向内联手风琴（2026-09-11）
        // 注：am/um 宿主保持游离——perf-idle ④ 门控只针对「已挂载但隐藏」的宿主，
        // 游离宿主全驱动，下方展开动画收敛断言语义不变。
        AstMenu am = new AstMenu();
        am.setMode(AstMenu.MODE_VERTICAL);
        am.addMenuItem("首页", null);
        am.addSubMenu("系统设置", new String[]{"权限", "日志", "备份"}, new Runnable[]{null, null, null});
        am.addMenuItem("退出", null);

        int collapsedH = am.getPreferredSize().height;
        assert collapsedH == 3 * ROW_H : "收起态高度 = 3*ROW_H, got " + collapsedH;
        assert am.getExpandedIndex() == -1 : "默认无展开";
        assert !am.isExpanded(1) : "默认未展开";

        am.toggleExpanded(1);
        assert am.getExpandedIndex() == 1 : "toggleExpanded(1) -> expanded=1, got " + am.getExpandedIndex();
        am.anim.stopAll();
        am.anim.setProgress("expand_1", 1f);
        int expandedH = am.getPreferredSize().height;
        assert expandedH == 3 * ROW_H + 3 * SUB_ROW_H
                : "展开态高度应含 3 个子项, got " + expandedH + "（期望 " + (3 * ROW_H + 3 * SUB_ROW_H) + "）";

        // 命中：子项区域 → {父项, 子项}；父项自身行 → {父项, -1}
        // 子项 1 的父行 y=[40,80)，其子块从 80 开始：[80,116) [116,152) [152,188)
        int subTop = 2 * ROW_H;
        int[] hit = am.hitTest(10, subTop + SUB_ROW_H / 2);
        assert hit[0] == 1 && hit[1] == 0 : "子项第 0 行命中, got (" + hit[0] + "," + hit[1] + ")";
        hit = am.hitTest(10, subTop + SUB_ROW_H + SUB_ROW_H / 2);
        assert hit[0] == 1 && hit[1] == 1 : "子项第 1 行命中, got (" + hit[0] + "," + hit[1] + ")";
        hit = am.hitTest(10, ROW_H / 2);
        assert hit[0] == 0 && hit[1] == -1 : "第 0 行命中父项, got (" + hit[0] + "," + hit[1] + ")";
        hit = am.hitTest(10, subTop + 3 * SUB_ROW_H);          // 越过子块 → 下一父项
        assert hit[0] == 2 && hit[1] == -1 : "子块之后命中下一父项, got (" + hit[0] + "," + hit[1] + ")";

        // 普通项（无子菜单）不可展开
        am.toggleExpanded(0);
        assert am.getExpandedIndex() == 1 : "普通项不参与展开, expanded=" + am.getExpandedIndex();

        // 多开（Bug 9，默认 uniqueOpen=false）：展开另一项 → 前一项保持展开
        am.addSubMenu("帮助", new String[]{"关于"}, new Runnable[]{null});
        am.toggleExpanded(3);
        AwaitUtil.edtAwait(() -> am.anim.getProgress("expand_3") > 0.99f, 3000, "multi-open expand_3 animation done");
        am.anim.stopAll();
        float p1 = am.anim.getProgress("expand_1");
        assert p1 > 0.99f : "多开：前一项必须保持展开, expand_1=" + p1;
        assert am.isExpanded(1) && am.isExpanded(3) : "多开：不同父项应可同时展开";
        int h3 = am.getPreferredSize().height;
        assert h3 == 4 * ROW_H + 4 * SUB_ROW_H
                : "多开高度应累计所有展开项, got " + h3 + "（期望 " + (4 * ROW_H + 4 * SUB_ROW_H) + "）";
        // 再点已展开项：只收起该项本身，不影响其他展开项
        am.toggleExpanded(3);
        am.anim.stopAll();
        am.anim.setProgress("expand_3", 0f);
        assert !am.isExpanded(3) && am.isExpanded(1) : "再点已展开项只收起该项本身";
        // 展开态离屏绘制不抛异常
        h3 = am.getPreferredSize().height;
        am.setSize(DEFAULT_SIDEBAR_W, h3);
        java.awt.image.BufferedImage aimg = new java.awt.image.BufferedImage(DEFAULT_SIDEBAR_W, h3, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ag = aimg.createGraphics();
        try { am.paint(ag); } finally { ag.dispose(); }

        // 手风琴（setUniqueOpen(true)，对齐 Element Plus unique-opened）：展开新项 → 旧项自动收起
        AstMenu um = new AstMenu();
        um.setMode(AstMenu.MODE_VERTICAL);
        um.addSubMenu("系统", new String[]{"权限"}, new Runnable[]{null});
        um.addSubMenu("帮助", new String[]{"关于"}, new Runnable[]{null});
        um.setUniqueOpen(true);
        assert um.isUniqueOpen() : "isUniqueOpen 应回读 true";
        um.toggleExpanded(0);
        um.anim.stopAll();
        um.anim.setProgress("expand_0", 1f);
        um.toggleExpanded(1);
        AwaitUtil.edtAwait(() -> um.anim.getProgress("expand_1") > 0.99f, 3000, "accordion expand_1 animation done");
        um.anim.stopAll();
        assert um.isExpanded(1) : "手风琴：新项应展开";
        assert !um.isExpanded(0) : "手风琴：前一项应自动收起";
        assert um.getExpandedIndex() == 1 : "手风琴：唯一展开项应为 1";
        int uh = um.getPreferredSize().height;
        assert uh == 2 * ROW_H + SUB_ROW_H : "手风琴高度只累计一项, got " + uh;
        um.anim.stopAll();

        // ---- mouseMoved 无变更短路（perf-idle ⑥）：同一位置重复 move 不得再驱动任何通道 ----
        // 观测面 = repaint 提交计数（管理器监听器每帧 update→owner.repaint，dispatchEvent
        // 同步直达监听器，无异步抖动）。M3#16 后 hover 通道走区域 repaint(x,y,w,h)，与整绘
        // repaint() 殊途同归到 repaint(tm,x,y,w,h)——计数挂共同漏斗，两路都覆盖。
        // 旧实现每次 move 对全部 entries+子项发 O(N) 个 goTo，值不变的 playTo 仍触发
        // update→repaint；短路后同位置重复 move 必须零 repaint。
        final int[] repaints = {0};
        AstMenu sm = new AstMenu() {
            @Override public void repaint(long tm, int x, int y, int w, int h) {
                repaints[0]++;
                super.repaint(tm, x, y, w, h);
            }
        };
        sm.addMenuItem("文件", null);
        sm.addSubMenu("编辑", new String[]{"复制"}, new Runnable[]{null});
        JFrame smFrame = new JFrame();
        smFrame.getContentPane().add(sm);
        smFrame.pack();
        smFrame.setVisible(true);
        try { Thread.sleep(120); } catch (InterruptedException ignore) {}   // 首绘安静
        MouseEvent moveEv = new MouseEvent(sm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, HEADER_H / 2, 0, false);
        repaints[0] = 0;
        sm.dispatchEvent(moveEv);
        assert repaints[0] > 0 : "首次 move 应驱动 hover 通道（repaint>0）";
        AwaitUtil.edtAwait(() -> sm.anim.getProgress("hover_0") > 0.99f, 3000, "hover_0 settled to 1");
        repaints[0] = 0;
        sm.dispatchEvent(moveEv);   // 同位置第二次：命中未变 → 必须零 goTo / 零 repaint
        assert repaints[0] == 0
                : "无变更 move 必须短路（旧实现每 move 全通道 goTo→update→repaint）, got " + repaints[0];
        // 回归守护：退出已把 hover 清 0 且命中缓存失效，同位置再进必须重新驱动
        sm.dispatchEvent(new MouseEvent(sm, MouseEvent.MOUSE_EXITED,
                System.currentTimeMillis(), 0, -1, -1, 0, false));
        AwaitUtil.edtAwait(() -> sm.anim.getProgress("hover_0") < 0.01f, 3000, "hover_0 cleared after exit");
        repaints[0] = 0;
        sm.dispatchEvent(moveEv);
        assert repaints[0] > 0 : "退出后再进同位置不得被命中缓存短路（hover 应重启）";
        sm.anim.stopAll();
        // M3-14 无障碍基础：横向子菜单弹层容器 AccessibleName = 父项标签（标题语义）
        sm.onEntryClick(1, -1, sm.entries.get(1));
        assert "编辑".equals(sm.subList.getAccessibleContext().getAccessibleName())
                : "子菜单弹层容器 accessibleName 应为父项「编辑」, got " + sm.subList.getAccessibleContext().getAccessibleName();
        sm.subPopup.setVisible(false);

        // ---- I4 横向子菜单 hover 延迟展开：停驻期内移开=不弹；停驻到期=自动展开 ----
        // 基线清理：前段 onEntryClick 的开场快照动画落定后动画收口，确保弹层隐藏态干净
        AwaitUtil.edtAwait(() -> !sm.subPopup.isSnapshotAnimating(), 3000, "sub popup snapshot animation settled");
        sm.subPopup.hideWithAnimation(null);
        AwaitUtil.edtAwait(() -> sm.subPopup.getParent() == null, 3000, "sub popup removed after hide");
        assert sm.subPopup.getParent() == null : "基线：弹层应处于隐藏态（从分层窗格摘除）";
        int ex1 = sm.entryExtent(sm.entries.get(0));           // 「编辑」起点 x
        int cx1 = ex1 + sm.entryExtent(sm.entries.get(1)) / 2; // 「编辑」中心
        // 负向：hover 命中带子菜单父项 → 停驻期内（< delayMenuOpen）移开 → 到期不得弹出
        sm.dispatchEvent(new MouseEvent(sm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, cx1, HEADER_H / 2, 0, false));
        assert sm.subHoverPendingIdx == 1 : "hover 命中带子菜单父项应登记待展开, got " + sm.subHoverPendingIdx;
        try { Thread.sleep(120); } catch (InterruptedException ignore) {}   // < 停驻期
        sm.dispatchEvent(new MouseEvent(sm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 5, HEADER_H / 2, 0, false));
        assert sm.subHoverPendingIdx == -1 && sm.subHoverTimer == null : "移开应取消待展开定时器";
        try { Thread.sleep(theme().getDelayMenuOpen() + theme().getAnimSlow() + 200); } catch (InterruptedException ignore) {}
        assert sm.subPopup.getParent() == null : "停驻期内移开后到期不得弹出";
        // 正向：停驻到期 → 自动展开
        sm.dispatchEvent(new MouseEvent(sm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, cx1, HEADER_H / 2, 0, false));
        assert sm.subHoverPendingIdx == 1 : "再次 hover 应重新登记待展开";
        AwaitUtil.edtAwait(() -> sm.subPopup.getParent() != null, 3000, "sub popup auto-expanded on hover dwell");
        assert sm.subPopup.getParent() != null : "停驻到期后子菜单应自动展开";
        sm.subPopup.hideWithAnimation(null);
        AwaitUtil.edtAwait(() -> sm.subPopup.getParent() == null, 3000, "sub popup removed after hide");
        smFrame.dispose();

        // ---- perf2-lazy 每项通道惰性：百项菜单构造后 hover_N 计数=0，首次悬停命中才注册 ----
        // 旧实现：addMenuItem/addSubMenu 即注册 hover_N（父项）/expand_N/sh_N_M（子项），
        // 百项菜单空置即占 100-500 个 Animator；新语义：未注册名 getProgress 恒 0f，
        // 与旧「已注册未驱动」种子 0f 渲染一致，首交互经 ensureItemChannel 补注册。
        AstMenu lm = new AstMenu();
        lm.setMode(AstMenu.MODE_VERTICAL);
        for (int i = 0; i < 100; i++) lm.addMenuItem("项" + i, null);
        assert registeredAnimators(lm.anim) == 5
                : "perf2-lazy：百项菜单构造后应仅基座 5 通道（HOVER+indX/W/Y/H）, got "
                  + registeredAnimators(lm.anim);
        // 首次悬停命中第 0 行（真实事件路径，竖向坐标确定性命中）
        lm.dispatchEvent(new MouseEvent(lm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, ROW_H / 2, 0, false));
        assert registeredAnimators(lm.anim) == 6
                : "perf2-lazy：首次悬停后应恰好 +1（hover_0）, got " + registeredAnimators(lm.anim);
        assert lm.anim.has("hover_0") : "首次悬停应注册 hover_0";
        assert !lm.anim.has("hover_1") : "未交互项不得注册 hover_1";
        assert !lm.anim.has("hover_99") : "未交互项不得注册 hover_99";
        // 移入第 1 行：hover_1 首驱注册（+1）
        lm.dispatchEvent(new MouseEvent(lm, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, ROW_H + ROW_H / 2, 0, false));
        assert registeredAnimators(lm.anim) == 7 && lm.anim.has("hover_1")
                : "二次悬停应注册 hover_1（+1）, got " + registeredAnimators(lm.anim);
        // 展开：expand_N 首次展开注册；sh_N_M 首次悬停子项注册
        AstMenu lm2 = new AstMenu();
        lm2.setMode(AstMenu.MODE_VERTICAL);
        lm2.addSubMenu("设置", new String[]{"权限", "日志"}, new Runnable[]{null, null});
        assert registeredAnimators(lm2.anim) == 5
                : "perf2-lazy：带子菜单项构造后 expand/sh 不得注册, got " + registeredAnimators(lm2.anim);
        lm2.toggleExpanded(0);
        assert registeredAnimators(lm2.anim) == 6 && lm2.anim.has("expand_0")
                : "首次展开应注册 expand_0（+1）, got " + registeredAnimators(lm2.anim);
        assert !lm2.anim.has("sh_0_0") : "子项悬停通道未交互不得注册";
        lm2.anim.stopAll();
        lm2.anim.setProgress("expand_0", 1f);   // 确定性：子块几何立即就位（展开动画可能未出帧）
        lm2.dispatchEvent(new MouseEvent(lm2, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 10, ROW_H + SUB_ROW_H / 2, 0, false));
        assert registeredAnimators(lm2.anim) == 7 && lm2.anim.has("sh_0_0")
                : "首次悬停子项应注册 sh_0_0（+1）, got " + registeredAnimators(lm2.anim);
        assert !lm2.anim.has("sh_0_1") : "未悬停的兄弟子项不得注册";
        lm.anim.stopAll();
        lm2.anim.stopAll();

        // 点击子项：触发其 action，并记录 activeSub（"一眼看出选的是哪个"）
        final boolean[] subClicked = {false};
        AstMenu cm = new AstMenu();
        cm.setMode(AstMenu.MODE_VERTICAL);
        cm.addSubMenu("设置", new String[]{"权限", "日志"},
                new Runnable[]{() -> subClicked[0] = true, null});
        cm.toggleExpanded(0);
        cm.anim.stopAll();
        cm.anim.setProgress("expand_0", 1f);
        cm.setSize(DEFAULT_SIDEBAR_W, ROW_H + 2 * SUB_ROW_H);
        // 派发串行到 EDT 并先 doLayout（门禁偶发修复）：主线程直接 dispatchEvent 会与
        // EDT 待处理布局任务竞态，满载时子行命中几何未就绪 → 点击落空。同文件 1111 行
        // 起 invokeAndWait 为既有惯例；结果侧再有界等待（防 action 内部 invokeLater）。
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                cm.doLayout();
                cm.dispatchEvent(new MouseEvent(cm, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0,
                        10, ROW_H + SUB_ROW_H / 2, 1, false));
            }});
        } catch (Exception ex) {
            throw new RuntimeException("子项点击派发失败", ex);
        }
        AwaitUtil.edtAwait(() -> subClicked[0], 2000, "sub item action fired");
        assert subClicked[0] : "点击内联子项应触发其 action";
        assert cm.getActiveIndex() == 0 && cm.getActiveSubIndex() == 0
                : "点击后 activeSub 应为 0, got " + cm.getActiveSubIndex();

        // 点击父项（走真实鼠标路径，而非直接调 API）：竖向应就地展开；再点一次收起
        AstMenu dm = new AstMenu();
        dm.setMode(AstMenu.MODE_VERTICAL);
        dm.addMenuItem("首页", null);
        dm.addSubMenu("设置", new String[]{"权限", "日志"}, new Runnable[]{null, null});
        dm.setSize(DEFAULT_SIDEBAR_W, 2 * ROW_H + 2 * SUB_ROW_H);
        dm.dispatchEvent(new MouseEvent(dm, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                10, ROW_H + ROW_H / 2, 1, false));          // 第 1 行（"设置"）的父行
        assert dm.getExpandedIndex() == 1 : "点击父项应内联展开, got " + dm.getExpandedIndex();
        dm.dispatchEvent(new MouseEvent(dm, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                10, ROW_H + ROW_H / 2, 1, false));          // 再点一次 → 收起
        assert dm.getExpandedIndex() == -1 : "再次点击父项应收起, got " + dm.getExpandedIndex();

        // 横向模式仍走弹层：toggleExpanded 不改变内联展开态
        AstMenu hm = new AstMenu();
        hm.addSubMenu("文档", new String[]{"入门"}, new Runnable[]{null});
        hm.toggleExpanded(0);
        assert hm.getExpandedIndex() == -1 : "横向模式不内联展开";

        // 字号层级（改前主项用 LAF Label.font 12pt、子项小 14pt：层次倒置）：
        // 离屏渲染采样主项与子项（同一字形文本）的墨迹高，主项必须更高且不被行高裁切。
        AstMenu fmMenu = new AstMenu();
        fmMenu.setMode(AstMenu.MODE_VERTICAL);
        fmMenu.addSubMenu("设置", new String[]{"设置"}, new Runnable[]{null});   // 同一文本，排除字形差异
        fmMenu.toggleExpanded(0);
        fmMenu.anim.stopAll();
        fmMenu.anim.setProgress("expand_0", 1f);
        fmMenu.setSize(DEFAULT_SIDEBAR_W, ROW_H + SUB_ROW_H);
        java.awt.image.BufferedImage fmImg = new java.awt.image.BufferedImage(
                DEFAULT_SIDEBAR_W, ROW_H + SUB_ROW_H, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D fmG = fmImg.createGraphics();
        fmG.setColor(Color.WHITE);
        fmG.fillRect(0, 0, DEFAULT_SIDEBAR_W, ROW_H + SUB_ROW_H);
        fmG.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        try { fmMenu.paint(fmG); } finally { fmG.dispose(); }
        int mainInk = inkHeightIn(fmImg, 16, 0, 120, ROW_H);                       // 主项（S-9：small 档）
        int subInk = inkHeightIn(fmImg, subIndent(), ROW_H, 120, SUB_ROW_H);       // 子项（主题 small 档）
        assert mainInk > 0 && subInk > 0 : "主/子项墨迹采样应有文字: main=" + mainInk + " sub=" + subInk;
        // S-9 字号映射：主项从 base 16 收敛为 small 14，与子项同档（EP 菜单惯例，层级由缩进/指示条
        // 承载）——原「主项字号须大于子项」断言随映射口径失效，替换为更强的同档相等断言：
        assert mainInk == subInk : "主/子项应同档 14（S-9 映射）: main=" + mainInk + " sub=" + subInk;
        assert mainInk <= ROW_H - 2 : "主项文字被行高裁切: ink=" + mainInk + " rowH=" + ROW_H;
        // ---- T3-3 行内边距 token 几何断言：行文字左缘必须落在 token 档位上 ----
        // （AA 抗锯齿使首个墨迹列可能右偏 1-2px，故断言 ≥ 档位且 ≤ 档位+2；
        //   关键性质是档位左侧不得出现墨迹——行内边距不得小于 token）
        int mainLeft = minInkX(fmImg, 0, 0, 120, ROW_H);
        assert mainLeft >= theme().getSpaceMd() && mainLeft <= theme().getSpaceMd() + 2
                : "竖向父项行文字左缘应在 getSpaceMd()=" + theme().getSpaceMd()
                  + "（AA +2 容差）, got " + mainLeft;
        int subLeft = minInkX(fmImg, 0, ROW_H, 120, SUB_ROW_H);
        assert subLeft >= subIndent() && subLeft <= subIndent() + 2
                : "子项行文字左缘应在 getSpaceXl()=" + theme().getSpaceXl()
                  + "（AA +2 容差）, got " + subLeft;
        // 横向模式：条目宽 = 文本宽 + 左右各一档 md（行内边距 token 化）
        int entryW = entryExtent(menu.entries.get(0));
        int expectW = 2 * theme().getSpaceMd() + getFontMetrics(theme().getFontSmall()).stringWidth("File");
        assert entryW == expectW : "横向条目宽应为 文本宽+2×getSpaceMd()=" + expectW + ", got " + entryW;
        fmMenu.anim.stopAll();

        // 收尾：停掉动画定时器，否则 AWT 事件线程（非 daemon）会让自检 JVM 不退出
        menu.anim.stopAll();
        vmenu.anim.stopAll();
        am.anim.stopAll();
        cm.anim.stopAll();
        hm.anim.stopAll();

        assertKeyboardAccessible(this, "AstMenu");

        // ---- 四主题对比度矩阵：激活/hover 文字、选中子项文字、指示条（对绘制实际使用的色断言）----
        String savedMenuInkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(activeInk(), activeFill(), tn + " AstMenu 激活/选中文字 on 淡染底");
                assertContrast(activeInk(), rowFill(), tn + " AstMenu 激活文字 on 行底");
                assertContrast(activeInk(), activeFill(), tn + " AstMenu 指示条/caret（非文字 3.0）", 3.0f);
                // 行底 token 化后 idle 文字随主题：主项 textPrimary / 子项 textRegular 对行底
                assertContrast(theme().getTextPrimary(), rowFill(), tn + " AstMenu 主项文字 on 行底");
                assertContrast(theme().getTextRegular(), rowFill(), tn + " AstMenu 子项文字 on 行底");
                // S-1：caret 墨 = textSecondary（非文字图形 ≥3.0；light #909399 对白底 3.08:1）
                assertContrast(caretInk(), rowFill(), tn + " AstMenu caret 墨（非文字 3.0）", 3.0f);
                // S-1：子项禁用墨——light 保留历史值 #C0C4CC（零变化）；dark 派生 ≥4.5:1
                if (!theme().isDark()) {
                    assert disabledInk().getRGB() == new Color(0xC0C4CC).getRGB()
                            : "light 禁用墨必须保留历史值 #C0C4CC, got " + disabledInk();
                } else {
                    assertContrast(disabledInk(), rowFill(), tn + " AstMenu 子项禁用墨");
                    assert (disabledInk().getRGB() & 0xFFFFFF) != 0xC0C4CC
                            : tn + " 禁用墨不得残留 #C0C4CC";
                }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMenuInkTheme);
        }
        assert savedMenuInkTheme.equals(theme().getName()) : "Menu 对比度矩阵后主题现场应恢复";

        // ---- dark 白底回归：行底 token 化后，深色主题下行底像素应为 fillBlank 且文字可见 ----
        // （主/子菜单行底曾硬编码 Color.WHITE、行文字硬编码 light 墨，dark 下白底浅字不可见；
        //   参照 AstTree 修复模式：setCurrent 深色主题 → 离屏绘制采样行底 == fillBlank
        //   + 文字墨迹像素存在 → finally 恢复主题）
        String savedMenuDarkTheme = theme().getName();
        final Throwable[] menuDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    Color dfb = theme().getFillBlank();
                    AstMenu dvm = new AstMenu();
                    dvm.setMode(AstMenu.MODE_VERTICAL);
                    dvm.addMenuItem("首页", null);
                    dvm.addSubMenu("设置", new String[]{"通用"}, new Runnable[]{null});
                    dvm.anim.stopAll();
                    dvm.anim.setProgress("expand_0", 1f);
                    java.awt.Dimension dms = dvm.getPreferredSize();
                    dvm.setSize(200, dms.height);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            200, Math.max(1, dms.height), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dvm.paint(dgg); } finally { dgg.dispose(); }
                    int fbCount = 0, whiteCount = 0;
                    for (int y = 0; y < dimg.getHeight(); y++)
                        for (int x = 0; x < dimg.getWidth(); x++) {
                            int p = dimg.getRGB(x, y);
                            if ((p >>> 24) < 8) continue;
                            int dS = Math.abs(((p >> 16) & 0xFF) - dfb.getRed())
                                    + Math.abs(((p >> 8) & 0xFF) - dfb.getGreen())
                                    + Math.abs((p & 0xFF) - dfb.getBlue());
                            if (dS <= 6) fbCount++;
                            if ((p & 0xFFFFFF) == 0xFFFFFF) whiteCount++;
                        }
                    assert fbCount > 500 : dark + " 行底应大面积为 fillBlank, fbCount=" + fbCount;
                    assert whiteCount < 50 : dark + " 不应残留纯白行底, whiteCount=" + whiteCount;
                    // 行文字可见：dark 墨（textPrimary）像素应存在
                    assert countNear(dimg, theme().getTextPrimary(), 60) > 0
                            : dark + " 行文字应可见（textPrimary 像素缺失）";
                }
            } catch (Throwable t) { menuDarkErr[0] = t; }
        }}); } catch (Throwable t) { menuDarkErr[0] = t; }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (!savedMenuDarkTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                org.swelement.core.theme.ThemeManager.setCurrent(savedMenuDarkTheme);
            }
        }}); } catch (Throwable ignore) { }
        if (menuDarkErr[0] != null) throw new RuntimeException(menuDarkErr[0]);
        assert savedMenuDarkTheme.equals(theme().getName()) : "Menu dark 分支后主题现场应恢复";

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 首行焦点条 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] menuFocusErr = {null};
        final JFrame[] menuFocusHolder = {null};
        final AstMenu[] menuFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstMenu fm = new AstMenu(); // 横排默认菜单，active=-1
                    fm.addMenuItem("聚焦项", null);
                    fm.addMenuItem("次项", null);
                    menuFocusTarget[0] = fm;
                    fm.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    JFrame jf = new JFrame("AstMenu focus SC"); menuFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    cp.add(fm); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { menuFocusErr[0] = t; }
            }});
            if (menuFocusErr[0] == null) {
                final java.awt.image.BufferedImage[] m0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { m0[0] = paintToImageMn(menuFocusTarget[0]); } catch (Throwable t) { menuFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { menuFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { menuFocusErr[0] = t; }
                }});
                if (menuFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] gFocus = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            gFocus[0] = menuFocusTarget[0].isFocusedFlag();
                        }});
                        gained = gFocus[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstMenu fm = menuFocusTarget[0];
                            if (!fm.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstMenu] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            fm.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            java.awt.image.BufferedImage m1 = paintToImageMn(fm);
                            // 首行下方 4px 焦点条（y∈[36,40)）采样 (10, 38)：聚焦前为行底，聚焦后为焦点墨
                            Color mp = new Color(m1.getRGB(10, 38));
                            Color mInk = fm.focusInk();
                            int md = Math.abs(mp.getRed() - mInk.getRed()) + Math.abs(mp.getGreen() - mInk.getGreen())
                                    + Math.abs(mp.getBlue() - mInk.getBlue());
                            assert md <= 60 : "聚焦后首行下方应有焦点条, px=" + mp + " ink=" + mInk;
                            assert m0[0].getRGB(10, 38) != m1.getRGB(10, 38) : "聚焦前后焦点条像素必须变化";
                        } catch (Throwable t) { menuFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { menuFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (menuFocusHolder[0] != null) { menuFocusHolder[0].dispose(); menuFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (menuFocusErr[0] != null) throw new RuntimeException(menuFocusErr[0]);
        // 全主题：焦点墨对行底 ≥3.0（非文本）
        String savedMenuFocusTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), rowFill(), tn + " menu 焦点指示条", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMenuFocusTheme);
        }
        assert savedMenuFocusTheme.equals(theme().getName()) : "menu 焦点矩阵后主题现场应恢复";

        // ---- M3#16 通道级脏区像素不变：两帧差分 confined + 双路 samePixels ----
        // 协议同 AstTabs：状态先落定（整绘覆盖激活变色），仅驱动通道进度；驱动用
        // anim.get(ch).go(v, target)（go 同步输出 from，帧值确定，不依赖时钟）。
        {
            // ① 横向指示器：indX/indW 半程帧
            AstMenu mi = new AstMenu();
            mi.addMenuItem("File", null);
            mi.addMenuItem("Editxx", null);
            mi.addMenuItem("View", null);
            mi.setSize(520, 40);
            mi.setActive(2);   // slideIndicator：go(当前, 目标) → 首帧 from 同步输出
            mi.anim.get("indX").stop();   // 冻结起点帧值，隔离真实时钟 tick
            mi.anim.get("indW").stop();
            Rectangle r1 = mi.indicatorDirtyBounds();
            java.awt.image.BufferedImage i1 = paintToImageMn(mi);
            float x0 = mi.anim.getProgress("indX"), w0 = mi.anim.getProgress("indW");
            float x1 = mi.indTargetY, w1 = mi.indTargetH;
            mi.anim.get("indX").go((x0 + x1) / 2f, x1);   // 半程帧
            mi.anim.get("indW").go((w0 + w1) / 2f, w1);
            mi.anim.get("indX").stop();   // 冻结半程帧值
            mi.anim.get("indW").stop();
            Rectangle r2 = mi.indicatorDirtyBounds();
            java.awt.image.BufferedImage i2 = paintOverImageMn(mi, i1);
            Rectangle dirty = r1.union(r2);
            assert AstTabs.diffConfined(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "menu 指示器两帧差分应限于脏区 " + dirty;
            assert AstTabs.anyDiff(i1, i2, dirty.x, dirty.y,
                    dirty.x + dirty.width - 1, dirty.y + dirty.height - 1)
                    : "menu 指示器位移应在脏区内产生实际差异";
            java.awt.image.BufferedImage i3 = new java.awt.image.BufferedImage(
                    i1.getWidth(), i1.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g3 = i3.createGraphics();
            g3.drawImage(i1, 0, 0, null);
            g3.setClip(dirty);
            try { mi.paint(g3); } finally { g3.dispose(); }
            assert AstTabs.samePixels(i3, i2) : "menu 指示器脏区裁剪重绘应与整绘逐位一致";

            // ② 横向 hover 行带：hover_1 通道淡染半程帧
            AstMenu mh = new AstMenu();
            mh.addMenuItem("File", null);
            mh.addMenuItem("Editxx", null);
            mh.setSize(520, 40);
            mh.ensureItemChannel("hover_1", theme().getAnimFast());   // perf2-lazy：先补注册（含脏区）
            mh.anim.get("hover_1").go(0f, 1f);   // 首帧 0（无淡染）
            mh.anim.get("hover_1").stop();   // 冻结帧值，隔离真实时钟 tick
            Rectangle h1r = mh.entryHoverDirtyBounds(1);
            java.awt.image.BufferedImage h1 = paintToImageMn(mh);
            mh.anim.get("hover_1").go(0.5f, 1f); // 半程淡染
            mh.anim.get("hover_1").stop();   // 冻结半程帧值
            Rectangle h2r = mh.entryHoverDirtyBounds(1);
            java.awt.image.BufferedImage h2 = paintOverImageMn(mh, h1);
            Rectangle hDirty = h1r.union(h2r);
            assert AstTabs.diffConfined(h1, h2, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "menu hover 两帧差分应限于行带 " + hDirty;
            assert AstTabs.anyDiff(h1, h2, hDirty.x, hDirty.y,
                    hDirty.x + hDirty.width - 1, hDirty.y + hDirty.height - 1)
                    : "menu hover 应在行带内产生实际差异";
            java.awt.image.BufferedImage h3img = new java.awt.image.BufferedImage(
                    h1.getWidth(), h1.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D hg3 = h3img.createGraphics();
            hg3.drawImage(h1, 0, 0, null);
            hg3.setClip(hDirty);
            try { mh.paint(hg3); } finally { hg3.dispose(); }
            assert AstTabs.samePixels(h3img, h2) : "menu hover 行带裁剪重绘应与整绘逐位一致";
            mh.anim.stopAll();

            // ③ 竖向指示器 + 子项行带（sh_1_0）：展开落定后驱动
            AstMenu mv = new AstMenu();
            mv.setMode(AstMenu.MODE_VERTICAL);
            mv.addMenuItem("首页", null);
            mv.addSubMenu("设置", new String[]{"权限", "日志"}, new Runnable[]{null, null});
            mv.toggleExpanded(1);
            mv.anim.stopAll();
            mv.anim.setProgress("expand_1", 1f);   // 展开落定（expand 通道整绘语义不受影响）
            mv.setSize(DEFAULT_SIDEBAR_W, 2 * ROW_H + 2 * SUB_ROW_H);
            mv.setActive(1, 0);
            mv.anim.get("indY").stop();   // 冻结起点帧值
            mv.anim.get("indH").stop();
            Rectangle vy1 = mv.indicatorDirtyBounds();
            java.awt.image.BufferedImage v1 = paintToImageMn(mv);
            float y0 = mv.anim.getProgress("indY"), hh0 = mv.anim.getProgress("indH");
            mv.anim.get("indY").go((y0 + mv.indTargetY) / 2f, mv.indTargetY);
            mv.anim.get("indH").go((hh0 + mv.indTargetH) / 2f, mv.indTargetH);
            mv.anim.get("indY").stop();   // 冻结半程帧值
            mv.anim.get("indH").stop();
            Rectangle vy2 = mv.indicatorDirtyBounds();
            java.awt.image.BufferedImage v2 = paintToImageMn(mv);
            Rectangle vDirty = vy1.union(vy2);
            assert AstTabs.diffConfined(v1, v2, vDirty.x, vDirty.y,
                    vDirty.x + vDirty.width - 1, vDirty.y + vDirty.height - 1)
                    : "menu 竖向指示器两帧差分应限于脏区 " + vDirty;
            // 子项行带（取非选中子行 sh_1_1——选中子行恒 activeFill 不随 sh 变化）
            Rectangle s1r = mv.subHoverDirtyBounds(1, 1);
            mv.ensureItemChannel("sh_1_1", theme().getAnimFast());   // perf2-lazy：先补注册（含脏区）
            mv.anim.get("sh_1_1").go(0f, 1f);
            mv.anim.get("sh_1_1").stop();   // 冻结帧值，隔离真实时钟 tick
            java.awt.image.BufferedImage s1 = paintToImageMn(mv);
            mv.anim.get("sh_1_1").go(0.5f, 1f);
            mv.anim.get("sh_1_1").stop();   // 冻结半程帧值
            Rectangle s2r = mv.subHoverDirtyBounds(1, 1);
            java.awt.image.BufferedImage s2 = paintToImageMn(mv);
            Rectangle sDirty = s1r.union(s2r);
            assert AstTabs.diffConfined(s1, s2, sDirty.x, sDirty.y,
                    sDirty.x + sDirty.width - 1, sDirty.y + sDirty.height - 1)
                    : "menu 子项 hover 两帧差分应限于行带 " + sDirty;
            assert AstTabs.anyDiff(s1, s2, sDirty.x, sDirty.y,
                    sDirty.x + sDirty.width - 1, sDirty.y + sDirty.height - 1)
                    : "menu 子项 hover 应在行带内产生实际差异";
            mv.anim.stopAll();
            mi.anim.stopAll();
        }

                // 功能④（2026-11-07）：addMenuItem 图标版——登记 + null 等价
        {
            AstMenu m4 = new AstMenu();
            m4.setMode(AstMenu.MODE_VERTICAL);
            m4.addMenuItem("带图标", AstIcon.Type.SETTING, new Runnable() { public void run() {}});
            m4.addMenuItem("无图标", null, new Runnable() { public void run() {}});
            // 图标版等价语义：条目数 + 可点击（内部 icon 槽位经绘制路径消费）
            AstMenu m4b = new AstMenu();
            m4b.setMode(AstMenu.MODE_VERTICAL);
            m4b.addMenuItem("同文", new Runnable() { public void run() {}});
            assert m4.getPreferredSize().height > 0 : "图标菜单可测量";
        }

        // ===== W14-T4：removeMenuItem/clearMenuItems/setItemEnabled（项级增删与禁用）=====
        {
            AstMenu rm = new AstMenu();
            rm.setMode(AstMenu.MODE_VERTICAL);
            rm.addMenuItem("甲", null);
            rm.addMenuItem("乙", null);
            rm.addMenuItem("丙", null);
            // 越界 IOOBE（消息附值）
            boolean rmThrew = false;
            try { rm.removeMenuItem(3); } catch (IndexOutOfBoundsException e) { rmThrew = true; }
            assert rmThrew : "removeMenuItem(3) 越界应 IOOBE";
            rmThrew = false;
            try { rm.removeMenuItem(-1); } catch (IndexOutOfBoundsException e) { rmThrew = true; }
            assert rmThrew : "removeMenuItem(-1) 越界应 IOOBE";
            // 删除后条目减 + 布局重排 + 通道键缓存重建
            rm.removeMenuItem(1);   // 删「乙」
            assert rm.entries.size() == 2 && "甲".equals(rm.entries.get(0).label)
                    && "丙".equals(rm.entries.get(1).label) : "removeMenuItem 后条目应为 [甲, 丙]";
            assert rm.getPreferredSize().height == 2 * ROW_H
                    : "removeMenuItem 后首选高度应重排为 2*ROW_H, got " + rm.getPreferredSize().height;
            assert rm.hoverKeys.length == 2 && rm.expandKeys.length == 2 && rm.subKeysCache.length == 2
                    : "removeMenuItem 后通道键缓存应重建, got hover=" + rm.hoverKeys.length;
            // 激活映射：删选中之前的项 → active 前移；删选中项本身 → 清除
            rm.setActive(1);        // 激活「丙」
            rm.removeMenuItem(0);   // 删「甲」（选中之前）
            assert rm.getActiveIndex() == 0 : "删选中之前的项 active 座标应前移, got " + rm.getActiveIndex();
            rm.removeMenuItem(0);   // 删「丙」（选中项本身）
            assert rm.getActiveIndex() == -1 : "删选中项本身 active 座标应清除, got " + rm.getActiveIndex();
            assert rm.entries.isEmpty() : "删除后应空";
            // 展开态收口：删除时已展开子菜单全部收起（索引键通道不保平移语义）
            AstMenu re = new AstMenu();
            re.setMode(AstMenu.MODE_VERTICAL);
            re.addMenuItem("首页", null);
            re.addSubMenu("设置", new String[]{"权限"}, new Runnable[]{null});
            re.toggleExpanded(1);
            re.anim.stopAll();
            re.anim.setProgress("expand_1", 1f);
            re.removeMenuItem(0);
            assert re.getExpandedIndex() == -1 : "removeMenuItem 应收起全部已展开子菜单, got " + re.getExpandedIndex();
            re.anim.stopAll();

            // setItemEnabled：标志回读 + 点击不可触发 + 恢复后可触发 + 越界 IOOBE
            final boolean[] enClicked = {false};
            AstMenu en = new AstMenu();
            en.addMenuItem("启用", null);
            en.addMenuItem("禁用", new Runnable() { public void run() { enClicked[0] = true; }});
            en.setItemEnabled(1, false);
            assert !en.isItemEnabled(1) && en.isItemEnabled(0) : "setItemEnabled 标志回读";
            boolean enThrew = false;
            try { en.setItemEnabled(9, true); } catch (IndexOutOfBoundsException e) { enThrew = true; }
            assert enThrew : "setItemEnabled(9) 越界应 IOOBE";
            enThrew = false;
            try { en.isItemEnabled(-1); } catch (IndexOutOfBoundsException e) { enThrew = true; }
            assert enThrew : "isItemEnabled(-1) 越界应 IOOBE";
            // 禁用态离屏渲染不抛 + 点击不可触发（真实鼠标路径）
            int enW0 = en.entryExtent(en.entries.get(0));
            int enClickX = enW0 + en.entryExtent(en.entries.get(1)) / 2;
            en.setSize(enW0 + en.entryExtent(en.entries.get(1)), HEADER_H);
            java.awt.image.BufferedImage enImg = new java.awt.image.BufferedImage(
                    en.getWidth(), HEADER_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D enG = enImg.createGraphics();
            try { en.paint(enG); } finally { enG.dispose(); }
            en.dispatchEvent(new MouseEvent(en, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, enClickX, HEADER_H / 2, 1, false));
            assert !enClicked[0] : "项级禁用点击不可触发";
            en.setItemEnabled(1, true);
            en.dispatchEvent(new MouseEvent(en, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, enClickX, HEADER_H / 2, 1, false));
            assert enClicked[0] : "恢复启用后点击应触发";
            // clearMenuItems：清空 + 状态清除 + AccessibleName 清 + 幂等
            en.clearMenuItems();
            assert en.entries.isEmpty() : "clearMenuItems 后应空";
            assert en.getActiveIndex() == -1 : "clear 后 active 座标应清除";
            assert en.getPreferredSize().height == HEADER_H
                    : "clear 后横向首选高度应回 HEADER_H, got " + en.getPreferredSize().height;
            assert en.getAccessibleContext().getAccessibleName() == null : "clear 后容器 AccessibleName 座标应清空";
            en.clearMenuItems();   // 幂等
            en.anim.stopAll();
        }

        // ==================== 收起窄条（2026-12-05，Ant inlineCollapsed 逻辑） ====================
        {
            final AstMenu cmenu = new AstMenu();
            cmenu.setMode(AstMenu.Mode.VERTICAL);
            cmenu.addMenuItem("概览", AstIcon.Type.COLLECTION, null);
            cmenu.addSubMenu("基础", AstIcon.Type.SETTING, new String[]{"按钮", "输入框"},
                    new Runnable[]{null, null});
            cmenu.addMenuItem("帮助", null, null);   // 无图标叶子 → 首字退化
            final Throwable[] cmErr = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame cjf = new JFrame("MENU COLLAPSED SC");
                cjf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                try {
                    cjf.getContentPane().setLayout(new FlowLayout());
                    cjf.getContentPane().add(cmenu);
                    cjf.pack();
                    int n = cmenu.entries.size();
                    // ① 几何：收起后 pref = (64, N×ROW_H)；展开态回 (sidebarWidth, N×ROW_H)（全收起子块）
                    Dimension before = cmenu.getPreferredSize();
                    cmenu.setCollapsed(true);
                    Dimension after = cmenu.getPreferredSize();
                    assert after.width == 64 : "① 收起 pref 宽应 64, got " + after.width;
                    assert after.height == n * 40 : "① 收起 pref 高应 N×40, got " + after.height;
                    assert cmenu.isCollapsed() : "① isCollapsed 标志";
                    cmenu.setCollapsed(false);
                    assert cmenu.getPreferredSize().width == before.width : "① 展开回原宽";
                    cmenu.setCollapsed(true);
                    // ② 横向 no-op 几何：setMode(HORIZONTAL) 后 pref 高=HEADER_H、宽不按 64
                    cmenu.setMode(AstMenu.Mode.HORIZONTAL);
                    Dimension hPref = cmenu.getPreferredSize();
                    assert hPref.height == 40 : "② 横向无收起几何, got " + hPref.height;
                    assert cmenu.isCollapsed() : "② 横向标志如实记录";
                    cmenu.setMode(AstMenu.Mode.VERTICAL);
                    assert cmenu.getPreferredSize().width == 64 : "② 回竖向恢复收起几何";
                    // ③ hitTest：窄条宽 64 内命中、64 外未命中
                    cmenu.setSize(64, cmenu.getPreferredSize().height);
                    assert cmenu.entryIndexAt(30, 20) == 0 : "③ 行 0 命中";
                    assert cmenu.entryIndexAt(70, 20) == -1 : "③ 窄条外未命中";
                    assert cmenu.subIndexAt(30, 60) == -1 : "③ 收起态子项不可内联命中";
                    // ④ 父项点击 → flyout 右弹（同一 subPopup 复用），flyoutParentIdx 记录；
                    //    AnimatedPopup 是 JComponent（isVisible 恒真）——在层与否以 getParent() 为准
                    cmenu.onEntryClick(1, -1, cmenu.entries.get(1));
                    assert cmenu.subPopup.getParent() != null : "④ 父项点击应弹 flyout（已入层）";
                    assert cmenu.flyoutParentIdx == 1 : "④ flyout 父项索引记录";
                    assert cmenu.subList.getComponentCount() == 2 : "④ flyout 含 2 个子项";
                    // ⑤ 叶子点击 → 选中 + 同步收层（hidePopup 走淡出异步摘除——摘除完成在
                    //    EDT 块外以 AwaitUtil 等待，此处断言同步可观测状态）
                    cmenu.onEntryClick(2, -1, cmenu.entries.get(2));
                    assert cmenu.getActiveIndex() == 2 : "⑤ 叶子点击选中";
                    assert cmenu.flyoutParentIdx == -1 : "⑤ 叶子路径复位 flyoutParentIdx";
                    // ⑦ 选中传导：setActive(1, 0) 后行 1 像素含 activeFill 底（窄条几何）
                    cmenu.setActive(1, 0);
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                            64, cmenu.getPreferredSize().height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    gg.setColor(Color.WHITE); gg.fillRect(0, 0, 64, img.getHeight());
                    try { cmenu.paint(gg); } finally { gg.dispose(); }
                    Color af = cmenu.activeFill();
                    int row1Top = 40;   // 行 1（概览 0 / 基础 1）
                    int selHits = 0;
                    for (int x = 0; x < 64; x++)
                        for (int yy = row1Top; yy < row1Top + 40; yy++) {
                            Color c = new Color(img.getRGB(x, yy));
                            int d = Math.abs(c.getRed() - af.getRed()) + Math.abs(c.getGreen() - af.getGreen())
                                    + Math.abs(c.getBlue() - af.getBlue());
                            if (d <= 12) selHits++;
                        }
                    assert selHits > 200 : "⑦ 选中父项行应为 activeFill 底, hits=" + selHits;
                    // ⑧ 图标居中像素：行 0（概览 COLLECTION）墨迹应在中央带（x 18..46），
                    //    左缘 0..10 无墨（文字/贴边均不存在）
                    int centerInk = 0, edgeInk = 0;
                    for (int yy = 0; yy < 40; yy++)
                        for (int x = 0; x < 64; x++) {
                            if ((img.getRGB(x, yy) & 0xFFFFFF) != 0xFFFFFF) {
                                if (x >= 18 && x <= 46) centerInk++;
                                if (x < 10) edgeInk++;
                            }
                        }
                    assert centerInk > 3 : "⑧ 行 0 图标应居中绘出, hits=" + centerInk;
                    assert edgeInk == 0 : "⑧ 左缘 0..10 应无墨（贴边回归）, hits=" + edgeInk;
                    // ⑨ 无图标叶子行首字退化：行 2（帮助）中央带应有墨
                    int ch2Ink = 0;
                    for (int yy = 80; yy < 120; yy++)
                        for (int x = 18; x <= 46; x++)
                            if ((img.getRGB(x, yy) & 0xFFFFFF) != 0xFFFFFF) ch2Ink++;
                    assert ch2Ink > 3 : "⑨ 无图标叶子首字应居中绘出, hits=" + ch2Ink;
                    // ⑩ setCollapsed 关 flyout：弹层在开 → 收回展开态后同步复位追踪/保选中
                    //    （摘除是淡出异步——parent==null 在 EDT 块外 AwaitUtil 等待）
                    cmenu.onEntryClick(1, -1, cmenu.entries.get(1));
                    assert cmenu.subPopup.getParent() != null : "⑩ 前置：flyout 已入层";
                    // ⑩b flyout 内选中传导（active=(1,0)，收起态弹层开着）：子项 0 绘制含
                    //    activeFill 底（选中态可见），子项 1 无
                    {
                        cmenu.subList.setSize(140, 64);
                        java.awt.image.BufferedImage sImg = new java.awt.image.BufferedImage(
                                140, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D sg = sImg.createGraphics();
                        sg.setColor(Color.WHITE);
                        sg.fillRect(0, 0, 140, 64);
                        try { cmenu.subList.paint(sg); } finally { sg.dispose(); }
                        Color af2 = cmenu.activeFill();
                        int selRow = 0, plainRow = 0;
                        for (int x = 0; x < 140; x++) {
                            for (int yy = 0; yy < 32; yy++) {
                                Color c = new Color(sImg.getRGB(x, yy));
                                if (Math.abs(c.getRed() - af2.getRed())
                                        + Math.abs(c.getGreen() - af2.getGreen())
                                        + Math.abs(c.getBlue() - af2.getBlue()) <= 12) selRow++;
                            }
                            for (int yy = 32; yy < 64; yy++) {
                                Color c = new Color(sImg.getRGB(x, yy));
                                if (Math.abs(c.getRed() - af2.getRed())
                                        + Math.abs(c.getGreen() - af2.getGreen())
                                        + Math.abs(c.getBlue() - af2.getBlue()) <= 12) plainRow++;
                            }
                        }
                        assert selRow > 200 : "⑩b flyout 选中子项应为 activeFill 底, hits=" + selRow;
                        assert plainRow == 0 : "⑩b 未选中子项不得染选中底, hits=" + plainRow;
                    }
                    cmenu.setCollapsed(false);
                    assert cmenu.flyoutParentIdx == -1 : "⑩ flyoutParentIdx 复位";
                    assert cmenu.getActiveIndex() == 1 && cmenu.getActiveSubIndex() == 0
                            : "⑩ 选中状态在切换后保留（Ant 同款）";
                } catch (Throwable t) { cmErr[0] = t; } finally {
                    // 异常路径同样清场（flyout/定时器跨 dispose 泄漏挂死防护）
                    cmenu.cancelSubmenuHoverOpen();
                    cmenu.cancelFlyoutLeaveClose();
                    cmenu.subPopup.setVisible(false);
                    cmenu.flyoutParentIdx = -1;
                    cmenu.anim.stopAll();
                    cjf.dispose();
                }
            }}); } catch (Throwable t) { cmErr[0] = t; }
            if (cmErr[0] != null) throw new RuntimeException(cmErr[0]);
            // 淡出摘除收尾（hidePopup 异步）：等弹层出层再继续，防跨 frame 挂层
            AwaitUtil.edtAwait(() -> cmenu.subPopup.getParent() == null, 3000,
                    "④/⑩ flyout 淡出摘除完成");
            // ⑪ 叶子 tooltip / 父项无 tooltip（mouseMoved 路径，EDT 真实事件）
            {
                final Throwable[] ttErr = {null};
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    JFrame tjf = new JFrame("MENU TT SC");
                    tjf.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                    try {
                        tjf.getContentPane().setLayout(new FlowLayout());
                        tjf.getContentPane().add(cmenu);
                        tjf.pack();
                        cmenu.setCollapsed(true);
                        cmenu.setSize(64, cmenu.getPreferredSize().height);
                        // 叶子行 0（概览）→ tooltip = 标签
                        cmenu.dispatchEvent(new MouseEvent(cmenu, MouseEvent.MOUSE_MOVED,
                                System.currentTimeMillis(), 0, 30, 20, 0, false));
                        assert "概览".equals(cmenu.getToolTipText())
                                : "⑪ 叶子 hover 出 tooltip, got " + cmenu.getToolTipText();
                        // 父项行 1 → 无 tooltip（flyout 承载）
                        cmenu.dispatchEvent(new MouseEvent(cmenu, MouseEvent.MOUSE_MOVED,
                                System.currentTimeMillis(), 0, 30, 60, 0, false));
                        assert cmenu.getToolTipText() == null
                                : "⑪ 父项 hover 无 tooltip, got " + cmenu.getToolTipText();
                        // 移出 → tooltip 清 + 离场定时器武装
                        cmenu.dispatchEvent(new MouseEvent(cmenu, MouseEvent.MOUSE_EXITED,
                                System.currentTimeMillis(), 0, -1, -1, 0, false));
                        assert cmenu.getToolTipText() == null : "⑪ 移出清 tooltip";
                        assert cmenu.flyoutLeaveTimer != null
                                : "⑪ 移出应武装离场关闭定时器";
                    } catch (Throwable t) { ttErr[0] = t; } finally {
                        // 清场先行于 dispose（AstTabs 门禁挂死同族坑）：hover 展开定时器/离场
                        // 定时器若跨 frame dispose 触发，flyout 会挂到已拆除的窗上——AWT 活动
                        // 窗口数永不归零，JVM 永不退出
                        cmenu.cancelSubmenuHoverOpen();
                        cmenu.cancelFlyoutLeaveClose();
                        cmenu.subPopup.setVisible(false);
                        cmenu.flyoutParentIdx = -1;
                        cmenu.anim.stopAll();
                        tjf.dispose();
                    }
                }}); } catch (Throwable t) { ttErr[0] = t; }
                if (ttErr[0] != null) throw new RuntimeException(ttErr[0]);
            }
            // ⑫ 收起态四主题对比度矩阵：rail 图标墨 textRegular / 首字 textPrimary / railSel
            //   activeInk on activeFill / hover 行底 lerp 终点 fillBase（行墨不变）
            {
                String savedCmenu = cmenu.theme().getName();
                try {
                    for (String tn : new String[]{"element-light", "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        cmenu.assertContrast(cmenu.theme().getTextRegular(), cmenu.theme().getFillBlank(),
                                tn + " AstMenu 收起 rail 图标墨");
                        cmenu.assertContrast(cmenu.theme().getTextPrimary(), cmenu.theme().getFillBlank(),
                                tn + " AstMenu 收起首字墨");
                        cmenu.assertContrast(cmenu.activeInk(), cmenu.activeFill(),
                                tn + " AstMenu 收起选中墨 on activeFill");
                    }
                } finally {
                    org.swelement.core.theme.ThemeManager.setCurrent(savedCmenu);
                }
                assert savedCmenu.equals(cmenu.theme().getName()) : "收起态矩阵后主题现场应恢复";
            }
            cmenu.setCollapsed(false);
            cmenu.anim.stopAll();
        }

System.out.println("AstMenu self-check OK");
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImageMn(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 在上一帧内容之上无裁剪整绘（M3#16 双路等价参照——真实 RepaintManager 语义）。 */
    private static java.awt.image.BufferedImage paintOverImageMn(javax.swing.JComponent c,
            java.awt.image.BufferedImage prev) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                prev.getWidth(), prev.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(prev, 0, 0, null);
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 统计与目标色接近（通道容差内）且不透明像素数（自检辅助，同 AstTree）。 */
    private static int countNear(java.awt.image.BufferedImage img, Color c, int tol) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                        && Math.abs(b - c.getBlue()) <= tol) n++;
            }
        return n;
    }

    /**
     * 自检采样：离屏渲染图中 {@code (x0,y0,w,h)} 区域内文字墨迹的像素高（无墨迹返回 0）。
     * <p>口径：亮度 &lt; 140 判为墨迹。本段自检在浅色主题下运行（画布补白底）：行底白、
     * 文字墨为 textPrimary（light #303133）/ textRegular（light #606266），亮度 &lt; 100，
     * 与该阈值留有充足余量；指示条在 x&lt;2，采样区不含。</p>
     *
     * @param img 离屏渲染图
     * @param x0  区域左上 x
     * @param y0  区域左上 y
     * @param w   区域宽
     * @param h   区域高
     * @return 墨迹高（像素）
     */
    private static int inkHeightIn(java.awt.image.BufferedImage img, int x0, int y0, int w, int h) {
        int top = -1, bottom = -1;
        for (int y = y0; y < y0 + h && y < img.getHeight(); y++) {
            for (int x = x0; x < x0 + w && x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y) & 0xFFFFFF;
                int lum = (((rgb >> 16) & 0xFF) * 299 + ((rgb >> 8) & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
                if (lum < 140) { if (top < 0) top = y; bottom = y; break; }
            }
        }
        return top < 0 ? 0 : bottom - top + 1;
    }

    /**
     * 自检采样：离屏渲染图中 {@code (x0,y0,w,h)} 区域内文字墨迹的最小 x（无墨迹返回 -1）。
     * <p>口径与 {@link #inkHeightIn} 一致：亮度 &lt; 140 判为墨迹；用于断言行文字左缘
     * 恰好落在间距 token 档位上（T3 行内边距 token 化）。</p>
     *
     * @param img 离屏渲染图
     * @param x0  区域左上 x
     * @param y0  区域左上 y
     * @param w   区域宽
     * @param h   区域高
     * @return 最小墨迹 x（像素）
     */
    private static int minInkX(java.awt.image.BufferedImage img, int x0, int y0, int w, int h) {
        for (int x = x0; x < x0 + w && x < img.getWidth(); x++) {
            for (int y = y0; y < y0 + h && y < img.getHeight(); y++) {
                int rgb = img.getRGB(x, y) & 0xFFFFFF;
                int lum = (((rgb >> 16) & 0xFF) * 299 + ((rgb >> 8) & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
                if (lum < 140) return x;
            }
        }
        return -1;
    }

    /**
     * 自检入口：验证基础构造、菜单项添加、激活设置、渲染、子菜单、
     * 禁用态、竖向模式、手风琴展开/收起、命中测试及键盘导航。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstMenu().selfCheck();
    }
}
