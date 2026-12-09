package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * 级联选择器组件 — Element UI Cascader 的 Java 实现。
 *
 * <p>支持 N 级层级选择（省→市→区），点击后弹出 AnimatedPopup，
 * 内部多个 ColumnPanel 横向并排，每列滚动，选中项驱动下一列。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * AstCascader.Option root = new AstCascader.Option("广东");
 * AstCascader.Option gz = new AstCascader.Option("广州");
 * gz.addChild(new AstCascader.Option("天河区"));
 * gz.addChild(new AstCascader.Option("越秀区"));
 * root.addChild(gz);
 * AstCascader.Option sz = new AstCascader.Option("深圳");
 * sz.addChild(new AstCascader.Option("南山区"));
 * sz.addChild(new AstCascader.Option("福田区"));
 * root.addChild(sz);
 * List<AstCascader.Option> opts = new ArrayList<AstCascader.Option>();
 * opts.add(root);
 * AstCascader cascader = new AstCascader(opts, 3);
 * cascader.setPlaceholder("请选择城市");
 * cascader.addSelectionListener(path -> System.out.println("选中: " + path));
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>支持任意层级深度，通过 levels 参数指定最大级数</li>
 *   <li>弹出面板自动计算大小，超过 8 行时启用滚动</li>
 *   <li>支持表单集成（FormValueProvider、FormInvalidMarker）</li>
 *   <li>支持尺寸档位（SIZE_LARGE、SIZE_DEFAULT、SIZE_SMALL）</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstContainerComponent
 * @see FormValueProvider
 * @see FormInvalidMarker
 */
public class AstCascader extends AstContainerComponent implements FormValueProvider, FormInvalidMarker {
    /**
     * 级联选择器选项模型。
     *
     * <p>每个选项包含标签和子选项列表，支持任意层级嵌套。</p>
     */
    public static final class Option {
        /** 选项标签文本 */
        public final String label;

        /** 选项值（W12-T3，final）：null 允许 = 值即 label——getSelectedValues 值通道按 label 兜底
         *  （javadoc 写死口径）；单参构造 value 即取 label。 */
        public final Object value;

        /** 子选项列表 */
        private final List<Option> children = new ArrayList<Option>();

        /** 是否禁用（W12-T3）：true = 不可选（面板点击/键盘均拦截）且不高亮——兄弟先例
         *  AstSelect.setOptionDisabled 的单项语义（本类 Option 可变，就地置位无需实例替换）。 */
        private boolean disabled = false;

        /**
         * 创建选项（值即 label）。
         *
         * @param label 选项标签，不能为 null
         * @throws IllegalArgumentException 如果 label 为 null
         */
        public Option(String label) { this(label, label); }

        /**
         * 创建带值选项（W12-T3 值通道）。
         *
         * @param label 选项标签，不能为 null
         * @param value 选项值；<b>null 允许 = 值即 label</b>（getSelectedValues 值通道按 label 兜底）
         * @throws IllegalArgumentException 如果 label 为 null
         */
        public Option(String label, Object value) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            this.label = label;
            this.value = value;
        }

        /**
         * 设置禁用态（W12-T3）：true = 该项不可选（面板点击/键盘 Enter/→ 均拦截、hover 不高亮）；
         * 兄弟先例 AstSelect.setOptionDisabled 的单项语义口（本类 Option 可变——就地置位，
         * 无需实例替换）。禁用项仍可被程序回填（setSelectedPath(s)）置为选中（表单只读回填场景）。
         *
         * @param disabled true = 禁用
         */
        public void setDisabled(boolean disabled) { this.disabled = disabled; }

        /**
         * 是否禁用。
         *
         * @return true = 禁用（默认 false）
         */
        public boolean isDisabled() { return disabled; }

        /**
         * 添加子选项。
         *
         * @param c 子选项，不能为 null
         * @throws IllegalArgumentException 如果 c 为 null
         */
        public void addChild(Option c) {
            if (c == null) throw new IllegalArgumentException("child must not be null");
            children.add(c);
        }

        /**
         * 获取子选项列表。
         *
         * @return 子选项列表
         */
        public List<Option> getChildren() { return children; }

        /**
         * 判断是否有子选项。
         *
         * @return 如果有子选项则返回 true
         */
        public boolean hasChildren() { return !children.isEmpty(); }
    }

    /** 根选项列表 */
    private final List<Option> rootOptions;

    /** 最大级联层级数 */
    private final int levels;

    /** 多选模式（B2）：叶级勾选，getSelectedPaths 返回多条完整路径；单选 API 行为见各方法 javadoc。 */
    private boolean multiple = false;

    /** W12-T3 checkStrictly：任意级可选（父子勾选互不联动）——仅多选勾选模式生效（默认 false）。 */
    private boolean checkStrictly = false;

    /** 多选已勾选叶节点集合（Option 同一实例身份；clear/setMultiple(false) 清空）。 */
    private final java.util.Set<Option> checkedLeaves = new java.util.LinkedHashSet<Option>();

    /** 叶级勾选框边长（px，自绘——AstCheckbox 同款 14px 视觉语言）。 */
    static final int CB_SIZE = 14;
    /** 勾选框与标签文字间距（间距 S1：6→8 = getSpaceSm() 尺码档，静态常量直取）。 */
    static final int CB_GAP = 8;
    /** 多选显示区 pill 左右内边距（px，Tag 样式简化直绘）。 */
    static final int TAG_PAD_X = 8;
    /** 多选显示区 pill 间距（px）。 */
    static final int TAG_GAP = 4;

    /** 占位符文本（i18n 批 2 key 化：cascader.placeholder） */
    private String placeholder = AstMessages.get("cascader.placeholder");

    /** 选择变更监听器 */
    private Consumer<List<String>> selectionListener;
    /** A5：选择变更多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<List<String>>> selectionListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<List<String>>>();

    /** 当前选中的路径 */
    private final List<Option> selectedPath = new ArrayList<Option>();

    /** 触发框（AstSelect 同款输入框外观，评审中-9）。 */
    private final TriggerField invoker;

    /** 弹出面板 */
    private final AnimatedPopup popup;

    /** 列容器面板 */
    private final JPanel columnsContainer;

    /** 列面板列表 */
    private final List<ColumnPanel> columns = new ArrayList<ColumnPanel>();

    /** 弹出面板是否打开 */
    private boolean open;
    /** W3-3b 键盘导航：激活列（-1 = 未启用/已关闭）。 */
    private int kbdLevel = -1;
    /** W3-3b 键盘导航：激活行索引（-1 = 无）。 */
    private int kbdIndex = -1;

    /** 是否处于无效状态 */
    private boolean invalid = false;

    /** 尺寸档位：大号（对齐 Element UI，与 AstInput 一致） */
    public static final int SIZE_LARGE = 0;

    /** 尺寸档位：默认 */
    public static final int SIZE_DEFAULT = 1;

    /** 尺寸档位：小号 */
    public static final int SIZE_SMALL = 2;

    /** 当前尺寸档位 */
    private int tier = SIZE_DEFAULT;
    /** 触发框三档高（40/32/28，与 AstSelect/AstInput 同档；评审中-9 自绘后不再借 AstButton 档位）。
     *  布局 T11 数组源迁移：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))，
     *  本类不再私有维护 {40,32,28} 字面量。 */
    private int triggerTierH(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    /** 列宽度（160 像素） */
    private static final int COL_W = 160;

    /** 行内文字区高度（32 像素，对齐 Element Plus 级联节点行高） */
    private static final int ROW_TEXT_H = 32;

    /** 行上下留白：S-12 选项行高统一 32 —— ROW_H = 32 + 2×0，原 42（32+2×5）收敛到与 Select 选项一致的 32；
     *  留白公式保留（间距结构不变），文字仍由 {@link #rowTextBaselineY} 在行内垂直居中。 */
    static final int ROW_V_PAD = 0;

    /**
     * 行高（文字区 + 上下留白 = 32 像素，S-12 行高档）。
     *
     * <p>行组件边界即点击命中区间，绘制（行内基线/箭头定位）与布局（列高/弹层高）
     * 共用本常量 —— 同一套几何，点击不会与所见错位。</p>
     */
    static final int ROW_H = ROW_TEXT_H + 2 * ROW_V_PAD;

    /** 最大可见行数（超过时启用滚动） */
    private static final int MAX_VISIBLE_ROWS = 8;

    /**
     * 创建级联选择器组件。
     *
     * @param options 根选项列表，不能为 null，且不能包含 null 元素；<b>空列表允许</b>
     *                （W12-T3 契约变化：进入「异步模式」——无选项空面板，
     *                {@link #setOptions(List)} 灌入后可用；供选项异步加载场景）
     * @param levels  最大级联层级数（必须 &gt;= 1）
     * @throws IllegalArgumentException 如果参数不满足要求
     */
    public AstCascader(List<Option> options, int levels) {
        if (options == null) throw failConstruction("options must not be null");
        if (levels < 1) throw failConstruction("levels must be >= 1");
        for (Option o : options) if (o == null) throw failConstruction("option must not be null");
        this.rootOptions = new ArrayList<Option>(options);
        this.levels = levels;
        // 评审中-9：触发器由 AstButton 按钮外观（文本 "▾" 字符箭头）改为 AstSelect 同款
        // 输入框外观（fillBlank 底 + borderBase 边框 + 右侧矢量 caret + 占位符色）
        this.invoker = new TriggerField();
        this.popup = new AnimatedPopup();
        popup.setDismissListener(new Runnable() { public void run() { open = false; }});
        this.columnsContainer = new JPanel();
        columnsContainer.setLayout(new BoxLayout(columnsContainer, BoxLayout.X_AXIS));
        columnsContainer.setOpaque(false);
        AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
        setLayout(new BorderLayout());
        add(invoker, BorderLayout.CENTER);
        applyTier();
        // M3-14 无障碍基础：构造期即确立触发框 AccessibleName（未选 → 占位符）
        updateInvokerAccessibleName();
    }

    /**
     * 设置尺寸档位（对齐 Element UI）。
     *
     * <p>触发框高度由 TriggerField 档位（40/32/28）驱动。</p>
     *
     * @param t 尺寸档位（SIZE_LARGE、SIZE_DEFAULT 或 SIZE_SMALL）
     * @throws IllegalArgumentException 如果档位无效
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        applyTier();
        revalidate();
        repaint();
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
     * 应用尺寸档位到触发框（TriggerField 首选高随档位 40/32/28）。
     */
    private void applyTier() {
        invoker.repaint();
        revalidate();
    }

    /**
     * 设置占位符文本。
     *
     * @param s 占位符文本，不能为 null
     * @throws IllegalArgumentException 如果 s 为 null
     */
    public void setPlaceholder(String s) {
        if (s == null) throw new IllegalArgumentException("placeholder must not be null");
        this.placeholder = s;
        updateInvokerText();
    }

    /**
     * 全量替换根选项（W12-T3，空构造「异步模式」配套）：防御拷贝替换 rootOptions 并重装配——
     * <b>清空既有选中/勾选状态</b>（旧树 Option 引用不再属于新选项集，值/标签通道随之失效）；
     * 弹层开着时立即重建列并重算尺寸。程序写值语义（不广播 selectionListener）。
     *
     * @param options 新根选项列表
     * @throws IllegalArgumentException options 为 null 或含 null 元素（与构造同口径）
     */
    public void setOptions(List<Option> options) {
        if (options == null) throw new IllegalArgumentException("options must not be null");
        for (Option o : options) if (o == null) throw new IllegalArgumentException("option must not be null");
        selectedPath.clear();
        checkedLeaves.clear();
        rootOptions.clear();
        rootOptions.addAll(options);
        refreshAfterBackfill();
    }

    /**
     * 设置选择变更监听器。
     *
     * @param l 选择监听器，接收选中路径的标签列表
     * @throws IllegalArgumentException 如果 l 为 null
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addSelectionListener} /
     *     {@link #removeSelectionListener}。
     */
    @Deprecated
    public void setSelectionListener(Consumer<List<String>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        this.selectionListener = l;
    }

    /** A5：注册选择变化监听（多播，注册序触发；仅用户交互路径回调，程序写值不广播——A2 口径不变）。null 抛 IAE。 */
    public void addSelectionListener(java.util.function.Consumer<List<String>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.add(l);
    }

    /** A5：注销选择变化监听。null/未注册无操作。 */
    public void removeSelectionListener(java.util.function.Consumer<List<String>> l) { selectionListeners.remove(l); }

    /**
     * 设置多选模式（B2）。切换模式会<b>清空当前选中/勾选状态</b>（单选路径与多选勾选）；
     * 弹层开着时立即重建列。
     *
     * @param multiple true = 多选（叶级勾选），false = 单选（默认）
     */
    public void setMultiple(boolean multiple) {
        if (this.multiple == multiple) return;
        this.multiple = multiple;
        selectedPath.clear();
        checkedLeaves.clear();
        refreshAfterBackfill();
    }

    /**
     * 判断是否多选模式。
     *
     * @return 多选模式返回 true（默认 false）
     */
    public boolean isMultiple() { return multiple; }

    /**
     * 设置 checkStrictly 开关（W12-T3）：true = <b>任意级可选、父子勾选互不联动</b>——
     * 面板点击父级 = 勾选该项并展开下一列（非严格下父级仅导航）、回显接受父级路径、
     * 键盘 Enter 父级同面板勾选；勾选父级不自动勾选子级，勾选子级也不影响父级。
     * 勾选父级照常触发 selectionListener（仅新增勾选广播，与叶级勾选同口径）。
     * <p>仅多选（{@link #setMultiple(boolean)}）勾选模式生效——单选模式无父子联动概念，
     * 设置保留但无效果。切换回 false 时清理父级勾选残留（勾选集不变量：非严格模式全为叶级）；
     * 弹层开着时立即重建列（父级行补画勾选框）。</p>
     *
     * @param strictly true = 任意级可选（父子不联动）
     */
    public void setCheckStrictly(boolean strictly) {
        if (this.checkStrictly == strictly) return;
        this.checkStrictly = strictly;
        if (!strictly) {
            // 勾选集不变量恢复：非严格模式勾选集全为叶级——清理父级勾选残留
            java.util.Iterator<Option> it = checkedLeaves.iterator();
            while (it.hasNext()) if (it.next().hasChildren()) it.remove();
        }
        refreshAfterBackfill();
    }

    /** checkStrictly 开关回读（默认 false）。 */
    public boolean isCheckStrictly() { return checkStrictly; }

    /**
     * 获取当前全部选中路径（B2）。
     * <ul>
     *   <li>多选：每条勾选叶节点一条完整路径（树先序），如 {@code [["广东","广州","天河区"], ...]}；</li>
     *   <li>单选：当前单选路径一条（未选为空表）。</li>
     * </ul>
     *
     * @return 选中路径列表（防御性新集合，可变）
     */
    public List<List<String>> getSelectedPaths() {
        List<List<String>> out = new ArrayList<List<String>>();
        if (!multiple) {
            if (!selectedPath.isEmpty()) {
                List<String> p = new ArrayList<String>();
                for (Option o : selectedPath) p.add(o.label);
                out.add(p);
            }
            return out;
        }
        collectCheckedPaths(rootOptions, new ArrayList<String>(), out);
        return out;
    }

    /**
     * 当前选中值列表（W12-T3 值通道，getSelectedPaths 的对象通道延伸）：
     * {@link #getCheckedOptions()} 各项的 value（null 允许 = 值即 label——按 label 兜底）。
     * <ul>
     *   <li>单选：当前路径末级 Option 的 value（未选为空表；程序回填父级路径时即该父级）；</li>
     *   <li>多选：每条勾选项一条（树先序，与 {@link #getSelectedPaths()} 同序）。</li>
     * </ul>
     *
     * @return 选中值列表（防御性新集合）
     */
    public List<Object> getSelectedValues() {
        List<Object> out = new ArrayList<Object>();
        for (Option o : getCheckedOptions()) out.add(o.value != null ? o.value : o.label);
        return out;
    }

    /**
     * 当前选中项对象（W12-T3 对象通道，getSelectedPaths 的对象通道延伸）：
     * <ul>
     *   <li>单选：当前路径末级 Option（未选为空表）；</li>
     *   <li>多选：勾选集（树先序，checkStrictly 下父级勾选同样在列——父子各自独立）。</li>
     * </ul>
     *
     * @return 选中 Option 列表（防御性新集合，元素为树内同实例）
     */
    public List<Option> getCheckedOptions() {
        List<Option> out = new ArrayList<Option>();
        if (!multiple) {
            if (!selectedPath.isEmpty()) out.add(selectedPath.get(selectedPath.size() - 1));
            return out;
        }
        collectCheckedOptions(rootOptions, out);
        return out;
    }

    /** 先序收集勾选项的完整标签路径（多选；W12-T3 checkStrictly 下父级勾选同样入路径——父子各自独立成路径；
     *  非严格模式勾选集全为叶级，行为与旧「仅叶」口径逐位一致）。 */
    private void collectCheckedPaths(List<Option> opts, List<String> prefix, List<List<String>> out) {
        for (Option o : opts) {
            prefix.add(o.label);
            if (checkedLeaves.contains(o)) out.add(new ArrayList<String>(prefix));   // 勾选（叶或 strictly 父级）→ 整条路径
            if (o.hasChildren()) collectCheckedPaths(o.getChildren(), prefix, out);
            prefix.remove(prefix.size() - 1);
        }
    }

    /** 先序收集勾选 Option 实例（多选；与 collectCheckedPaths 同一遍历口径——getCheckedOptions 数据源）。 */
    private void collectCheckedOptions(List<Option> opts, List<Option> out) {
        for (Option o : opts) {
            if (checkedLeaves.contains(o)) out.add(o);
            if (o.hasChildren()) collectCheckedOptions(o.getChildren(), out);
        }
    }

    /** 多选已勾选叶节点标签（树先序；显示区 pill 数据源）。 */
    private List<String> checkedLeafLabels() {
        List<String> out = new ArrayList<String>();
        for (List<String> p : getSelectedPaths()) out.add(p.get(p.size() - 1));
        return out;
    }

    /**
     * 多选显示区 pill 布局（B2，绘制与 selfCheck 共用同一公式）：给定可用宽度，
     * 返回 {@code [可见 pill 数, 折叠数]}。首个 pill 放不下时省略号截断仍占满可用宽
     * （至少显示一个）；其余放不下折叠为 "+N"。
     *
     * @param availWidth 可用宽度（px）
     * @return {@code [visible, hidden]}
     */
    int[] tagLayout(int availWidth) {
        FontMetrics fm = getFontMetrics(theme().getFontSmall());
        List<String> labels = checkedLeafLabels();
        int x = 0, visible = 0;
        for (int i = 0; i < labels.size(); i++) {
            int pw = 2 * TAG_PAD_X + fm.stringWidth(labels.get(i));
            if (i == 0) {
                if (pw > availWidth) pw = availWidth;   // 首个省略号截断
                x = pw + TAG_GAP;
                visible = 1;
                continue;
            }
            if (x + pw > availWidth) break;
            x += pw + TAG_GAP;
            visible++;
        }
        return new int[]{visible, labels.size() - visible};
    }

    /**
     * 叶级勾选框边界墨（非文本元素 ≥3:1）：textRegular 派生到对 fillBlank ≥3:1
     * （双主题自动定向，borderInk 同式派生口径）。
     */
    Color checkboxInk() {
        return ElementTheme.ensureContrastMemo(theme().getTextRegular(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 获取当前选中路径的标签列表。
     *
     * @return 单选：选中路径的标签列表，如 ["广东", "广州", "天河区"]；
     *         <b>多选：返回首条勾选路径（无勾选为空表）</b>——多条路径用 {@link #getSelectedPaths()}
     */
    public List<String> getSelectedPath() {
        if (multiple) {
            List<List<String>> all = getSelectedPaths();
            return all.isEmpty() ? new ArrayList<String>() : new ArrayList<String>(all.get(0));
        }
        List<String> labels = new ArrayList<String>();
        for (Option o : selectedPath) labels.add(o.label);
        return labels;
    }

    /**
     * 显示级联选择器弹出面板。
     */
    // ==================== W3-3b 弹层键盘（↑↓ 移动 · → 展开/选定 · ← 回级 · Enter 选定/勾选） ====================

    /** 键位动作名（装卸成对；WHEN_IN_FOCUSED_WINDOW）。 */
    private static final String[] KBD_ACTIONS = {"csc-up", "csc-down", "csc-right", "csc-left", "csc-enter"};
    /** 键位 → 动作名（装卸同表）。 */
    private static final int[] KBD_KEYS = {java.awt.event.KeyEvent.VK_UP, java.awt.event.KeyEvent.VK_DOWN,
            java.awt.event.KeyEvent.VK_RIGHT, java.awt.event.KeyEvent.VK_LEFT, java.awt.event.KeyEvent.VK_ENTER};

    /** 弹层打开装键位（随弹层装卸——AstDatePicker W3-3 同款口径）。 */
    private void installKbdBindings() {
        javax.swing.InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = getActionMap();
        for (int i = 0; i < KBD_KEYS.length; i++) {
            final int idx = i;
            im.put(javax.swing.KeyStroke.getKeyStroke(KBD_KEYS[i], 0), KBD_ACTIONS[i]);
            am.put(KBD_ACTIONS[i], new javax.swing.AbstractAction() {
                /** 键位分发。 */
                public void actionPerformed(java.awt.event.ActionEvent e) { runKbdAction(idx); }
            });
        }
    }

    /** 弹层关闭摘键位（幂等）。 */
    private void uninstallKbdBindings() {
        javax.swing.InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = getActionMap();
        for (int i = 0; i < KBD_KEYS.length; i++) {
            im.remove(javax.swing.KeyStroke.getKeyStroke(KBD_KEYS[i], 0));
            am.remove(KBD_ACTIONS[i]);
        }
    }

    /** 键位分发（未开静默；1.2：kbdLevel 上界再守卫——钳制后正常不可达，防御悬空态）。 */
    private void runKbdAction(int idx) {
        if (!open || kbdLevel < 0 || kbdLevel >= columns.size()) return;
        if (idx == 0) moveKbd(-1);
        else if (idx == 1) moveKbd(1);
        else if (idx == 2) expandKbd();
        else if (idx == 3) backKbd();
        else enterKbd();
    }

    /** ↑/↓ 移动激活行（clamp 不环绕，Menu 先例）。 */
    private void moveKbd(int delta) {
        ColumnPanel col = columns.get(kbdLevel);
        int n = col.optionCount();
        int next = kbdIndex + delta;
        if (next < 0) next = 0;
        if (next > n - 1) next = n - 1;
        kbdIndex = next;
        columnsContainer.repaint();
    }

    /** → 展开（有子且未到最深级）或选定/勾选（叶子）。 */
    private void expandKbd() {
        Option o = kbdActiveOption();
        if (o == null || o.disabled) return;   // W12-T3：禁用项键盘不可达（Enter/→ 均无效果，光标不前跳）
        if (o.hasChildren() && kbdLevel < levels - 1) {
            onColumnClick(kbdLevel, o);   // 展开路径（重建列 + relayout）
            kbdLevel++;
            kbdIndex = 0;
        } else {
            onColumnClick(kbdLevel, o);   // 叶级：单选定收起 / 多选勾选
        }
    }

    /** ← 回上一级（激活行回位到该级路径项）。 */
    private void backKbd() {
        if (kbdLevel <= 0) return;
        kbdLevel--;
        kbdIndex = Math.max(0, columns.get(kbdLevel).selectedRowIndex());
        columnsContainer.repaint();
    }

    /** Enter = 激活项点击（有子展开、叶子选定/勾选——Element 同款）。 */
    private void enterKbd() { expandKbd(); }

    /** 当前激活选项（越界守卫 null）。 */
    Option kbdActiveOption() {
        if (kbdLevel < 0 || kbdLevel >= columns.size()) return null;
        List<Option> opts = columns.get(kbdLevel).options;
        if (kbdIndex < 0 || kbdIndex >= opts.size()) return null;
        return opts.get(kbdIndex);
    }

    /** 行是否为键盘激活（行高亮探针；包内）。 */
    boolean isKbdActive(int level, int index) {
        return open && level == kbdLevel && index == kbdIndex;
    }

    /**
     * 键盘激活列/行（探针/selfCheck 用；弹层关闭后 -1）。
     *
     * @return {level, index}；未激活返回 null
     */
    public int[] getKeyboardActive() {
        return kbdLevel < 0 ? null : new int[]{kbdLevel, kbdIndex};
    }

    /** showCascader 原体。 */
    public void showCascader() {
        if (!isEnabled()) return;   // A2：禁用门——禁用下弹层不可开
        if (open) return;
        open = true;
        rebuildColumns();
        updatePopupSize();
        kbdLevel = 0; kbdIndex = 0;      // W3-3b：游标初始化
        installKbdBindings();            // W3-3b：随弹层装卸
        popup.show(this, AnimatedPopup.Direction.BELOW);
    }

    /**
     * 隐藏级联选择器弹出面板。
     */
    public void hideCascader() {
        if (!open) return;
        open = false;
        kbdLevel = -1; kbdIndex = -1;   // W3-3b：游标清
        uninstallKbdBindings();          // W3-3b：键位摘
        popup.hideWithAnimation(null);
    }

    /**
     * 切换弹出面板的显示/隐藏状态。
     */
    public void toggle() { if (!isEnabled()) return; if (open) hideCascader(); else showCascader(); }   // A2：禁用门

    /**
     * 判断弹出面板是否打开。
     *
     * @return 如果弹出面板打开则返回 true
     */
    public boolean isOpen() { return open; }

    /**
     * 清除选中状态，重置为占位符文本（多选时同时清空全部勾选）。
     */
    public void clear() {
        selectedPath.clear();
        checkedLeaves.clear();
        refreshAfterBackfill();
    }

    /** 选中态变化后的统一刷新链（clear/setMultiple/setSelectedPath(s)/setFormValue 共用，单一来源防漂移）：
     *  触发框文本+AccessibleName 联动；弹层开着则重建列/重算尺寸/relayout（列随新选中态增减）；重绘。 */
    private void refreshAfterBackfill() {
        updateInvokerText();
        if (open) { rebuildColumns(); updatePopupSize(); popup.relayout(); }
        repaint();
    }

    /**
     * 获取表单值。
     *
     * @return 单选：选中路径的字符串表示，用 " / " 分隔，如 "广东 / 广州 / 天河区"；
     *         多选：每条勾选路径用 "/" 连接、路径间用 "," 连接，如 "广东/广州/天河区,广东/广州/越秀区"
     */
    @Override public String getFormValue() {
        if (multiple) {
            StringBuilder sb = new StringBuilder();
            for (List<String> p : getSelectedPaths()) {
                if (sb.length() > 0) sb.append(",");
                sb.append(String.join("/", p));
            }
            return sb.toString();
        }
        List<String> p = getSelectedPath();
        return (p == null || p.isEmpty()) ? "" : String.join(" / ", p);
    }
    /**
     * 设置表单值（A2：真回填——{@link #getFormValue()} 的逆函数，替换语义对齐 AstSelect：
     * 先清空再置命中项；空串/null 清空；未命中的路径忽略不抛，全未命中→空）。
     *
     * <p>单选按 {@code " / "}（三字符）拆分；多选按 {@code ","} 拆路径、路径内按 {@code "/"} 拆标签。
     * <b>标签本身含 {@code "/"} 或 {@code ","}、或标签首尾空白/空标签的场景不支持字符串回填</b>
     * （逐段 trim、空段丢弃——trim 边界与 AstSelect 同款）——请改用
     * {@link #setSelectedPath(List)} / {@link #setSelectedPaths(List)} 显式 API（equals 精确匹配）。
     * 程序写值不广播 selectionListener（与 setDate/clear 家族口径一致，监听器仅由用户交互触发）；
     * 禁用状态下照常可用（表单只读回填场景）。</p>
     *
     * @param v 表单值（null 或空串 → 清空）
     */
    @Override public void setFormValue(String v) {
        if (v == null || v.isEmpty()) { clear(); return; }
        if (multiple) {
            List<List<String>> paths = new ArrayList<List<String>>();
            for (String tok : v.split(",")) {
                List<String> labels = new ArrayList<String>();
                for (String seg : tok.split("/")) if (!seg.trim().isEmpty()) labels.add(seg.trim());
                if (!labels.isEmpty()) paths.add(labels);
            }
            setSelectedPaths(paths);   // 替换语义：内部先清空
        } else {
            List<String> labels = new ArrayList<String>();
            for (String seg : v.split(" / ")) if (!seg.trim().isEmpty()) labels.add(seg.trim());
            if (!setSelectedPath(labels)) {   // 全未命中→空（替换语义）
                selectedPath.clear();
                refreshAfterBackfill();
            }
        }
    }

    // ==================== A2：编辑回填（setSelectedPath(s) 标签路径匹配） ====================

    /**
     * 单选回填（A2）：按标签路径从根逐级整条匹配——命中→置为当前选中并返回 true；
     * 未命中→状态不变返回 false。仅单选模式（多选模式抛 IllegalArgumentException）。
     *
     * <p><b>接受父级路径</b>（末级 Option 带子项的路径同样整条置为选中）——交互不可达态：
     * 单选弹层点父级只展开下一列、选中仅能达叶级，此为程序回填侧的放宽；多选侧
     * {@link #setSelectedPaths(List)} 严守叶级（父级路径按未命中忽略；checkStrictly 下父级
     * 路径同样命中，W12-T3）——两侧不对称为已知语义。</p>
     *
     * <p>程序写值不广播 selectionListener（与 setDate/clear 家族口径一致）；
     * 禁用状态下照常可用（表单只读回填场景）。标签按 equals 精确匹配（不 trim）——
     * 标签含首尾空白/空标签或含分隔符时用本 API 回填，而非 {@link #setFormValue(String)}
     * （字符串回填逐段 trim、空段丢弃）。</p>
     *
     * @param labels 标签路径（根级在前，如 {@code ["广东", "广州", "天河区"]}；null 元素视为该级未命中）
     * @return 整条命中返回 true；任一级未命中或路径为空返回 false（状态不变）
     * @throws IllegalArgumentException labels 为 null，或多选模式下调用（多选用 {@link #setSelectedPaths(List)}）
     */
    public boolean setSelectedPath(List<String> labels) {
        if (labels == null) throw new IllegalArgumentException("labels must not be null");
        if (multiple) throw new IllegalArgumentException("单选回填仅单选模式——多选用 setSelectedPaths");
        List<Option> chain = matchPath(labels);
        if (chain == null || chain.isEmpty()) return false;
        selectedPath.clear();
        selectedPath.addAll(chain);
        refreshAfterBackfill();
        return true;
    }

    /**
     * 多选回填（A2）：逐条路径匹配到叶级，命中至少一条返回 true（未命中的路径忽略）。
     * 替换语义：先清空现勾选再置命中项（全部未命中→勾选清空、返回 false）。
     * 仅多选模式（单选模式抛 IllegalArgumentException）。
     *
     * <p>叶级口径与交互勾选/collectCheckedPaths 一致：末级 Option 有子项的父级路径
     * 视为未命中忽略（getSelectedPaths 仅收叶，父级不参与往返恒等）——
     * <b>W12-T3 checkStrictly(true) 下父级路径同样命中入勾选集</b>（任意级可选、父子不联动）。
     * 标签按 equals 精确匹配（不 trim）——标签含首尾空白/空标签或含分隔符时用本 API 回填，
     * 而非 {@link #setFormValue(String)}（字符串回填逐段 trim、空段丢弃）。
     * 程序写值不广播 selectionListener（与 setDate/clear 家族口径一致）；禁用状态下照常可用。</p>
     *
     * @param paths 标签路径列表（每条根级在前；内层 null 路径按未命中忽略）
     * @return 至少命中一条返回 true；全部未命中返回 false
     * @throws IllegalArgumentException paths 为 null，或单选模式下调用（单选用 {@link #setSelectedPath(List)}）
     */
    public boolean setSelectedPaths(List<List<String>> paths) {
        if (paths == null) throw new IllegalArgumentException("paths must not be null");
        if (!multiple) throw new IllegalArgumentException("多选回填仅多选模式——单选用 setSelectedPath");
        checkedLeaves.clear();
        boolean any = false;
        for (List<String> labels : paths) {
            if (labels == null) continue;                     // 内层 null 路径：按未命中忽略（matchPath null 元素同口径）
            List<Option> chain = matchPath(labels);
            if (chain == null || chain.isEmpty()) continue;   // 未命中：忽略
            Option last = chain.get(chain.size() - 1);
            // 父级：非严格按叶级口径忽略（原口径）；W12-T3 checkStrictly 下任意级可选——父级路径同样入勾选集
            if (last.hasChildren() && !checkStrictly) continue;
            checkedLeaves.add(last);
            any = true;
        }
        refreshAfterBackfill();
        return any;
    }

    /** 按标签路径从根逐级 equals 匹配定位 Option 链（null 元素视为该级未命中）；未命中返回 null。 */
    private List<Option> matchPath(List<String> labels) {
        List<Option> chain = new ArrayList<Option>();
        List<Option> level = rootOptions;
        for (String label : labels) {
            Option hit = null;
            for (Option o : level) if (o.label.equals(label)) { hit = o; break; }   // o.label 构造期非 null，null 安全
            if (hit == null) return null;
            chain.add(hit);
            level = hit.getChildren();
        }
        return chain;
    }

    /**
     * 设置无效状态。
     *
     * @param inv 如果为 true 则显示红色边框，否则清除边框
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        setBorder(inv ? BorderFactory.createLineBorder(theme().getDanger(), 1) : null);
        repaint();
    }

    /**
     * 更新触发框文本显示（TriggerField 绘制时实时取 {@link #displayText()}，此处只需重绘）。
     */
    private void updateInvokerText() {
        updateInvokerAccessibleName();   // M3-14：AccessibleName 与显示刷新同点联动（选值/清空/切模式/改占位）
        invoker.repaint();
    }

    /**
     * M3-14 无障碍基础：触发框 AccessibleName 单一来源。
     * <p>单选 = 显示文案（路径或占位符，与 {@link #displayText()} 同源）；多选有勾选 =
     * 勾选叶标签「，」连接（显示区 pill 的语义等价物），无勾选 = 占位符。
     * 构造期与 {@link #updateInvokerText()} 全部调用点（onColumnClick 选值 / clear /
     * setMultiple / setPlaceholder）联动刷新。</p>
     */
    private void updateInvokerAccessibleName() {
        String name;
        if (multiple && !checkedLeaves.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String lb : checkedLeafLabels()) {
                if (sb.length() > 0) sb.append("，");
                sb.append(lb);
            }
            name = sb.toString();
        } else {
            name = displayText();
        }
        invoker.getAccessibleContext().setAccessibleName(name);
    }

    /** 触发框显示文本：未选择 = 占位符，已选择 = 路径标签 " / " 连接（不含箭头字符）。
     *  多选（B2）：pill 由 paint 直绘——无勾选返回占位符（导航路径不进显示文本），有勾选返回空串。 */
    private String displayText() {
        if (multiple) return checkedLeaves.isEmpty() ? placeholder : "";
        if (selectedPath.isEmpty()) return placeholder;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < selectedPath.size(); i++) {
            if (i > 0) sb.append(" / ");
            sb.append(selectedPath.get(i).label);
        }
        return sb.toString();
    }

    /**
     * 触发框（评审中-9）：AstSelect 同款输入框外观——fillBlank 底 + borderBase 1px 边框
     * （open 时描边变 borderInk，恒 1px）+ 右侧矢量 caret 图标 + 占位符 textPlaceholder 色。
     * 替代旧 AstButton 按钮外观与文本 "▾"（同表单与 AstSelect 风格断裂、Dropdown 已改
     * 矢量 caret 而本组件漏改）。
     */
    private class TriggerField extends AstInteractiveComponent {

        TriggerField() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { toggle(); }
            });
        }

        /**
         * 无障碍角色（规范 §3.8，批次三 · 3a 设计 §4 映射表）：组合框（展开选择）。
         * 上下文由基类统一提供（角色/名称钩子 + 交互动作/状态），本组件只声明角色。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.COMBO_BOX;
        }

        @Override public Dimension getPreferredSize() { return new Dimension(200, triggerTierH(tier)); }
        @Override public Dimension getMinimumSize() { return new Dimension(140, triggerTierH(tier)); }
        @Override protected boolean isToggleMode() { return false; }
        @Override protected void selfCheck() { /* 内部类：由 AstCascader 自检覆盖 */ }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            boolean highlighted = open;
            // AstSelect 同款边框语言：默认 controlBorder（Wave3 ⑥ N1 派生墨）、展开 borderInk（焦点/展开，恒 1px 仅变色）、禁用 borderLight
            Color border = isEnabled() ? (highlighted ? borderInk() : theme().getControlBorder())
                                       : theme().getBorderLight();
            if (invalid) border = invalidInk();
            int radius = theme().getRadiusBase() * 2;
            Shape shape = new java.awt.geom.RoundRectangle2D.Float(
                    0.5f, 0.5f, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.setColor(isEnabled() ? theme().getFillBlank() : theme().getFillBase());
            g2.fill(shape);
            g2.setColor(border);
            // 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现展开时切 2px，
            // 展开/聚焦瞬间边框变粗。高亮态仅靠描边色（controlBorder→borderInk）表达。
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
            // 文本：占位符 textPlaceholder（提示文字豁免对比度断言，AstInput 同口径）；
            // 已选路径 textRegular（AstSelect 单选显示同语言）；
            // B2 多选：Tag 样式简化直绘 pill 标签（放不下折叠 "+N"，首个超宽省略号截断）
            boolean has = multiple ? !checkedLeaves.isEmpty() : !selectedPath.isEmpty();
            g2.setFont(tier == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            int textX = theme().getSpaceMd(); // S1：触发框文字左缘 12→16（md token）
            int caretReserve = 28;
            if (multiple && !checkedLeaves.isEmpty()) {
                int avail = Math.max(0, getWidth() - textX - caretReserve);
                int[] lay = tagLayout(avail);
                List<String> labels = checkedLeafLabels();
                int x = textX;
                int pillH = Math.min(getHeight() - 8, 24);
                int pillY = (getHeight() - pillH) / 2;
                Color pillBg = selectedBg();
                int baseY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                for (int i = 0; i < lay[0]; i++) {
                    String lb = labels.get(i);
                    int pw = 2 * TAG_PAD_X + fm.stringWidth(lb);
                    if (i == 0 && pw > avail) {
                        lb = AstSelect.ellipsize(fm, lb, avail - 2 * TAG_PAD_X);
                        pw = avail;
                    }
                    g2.setColor(pillBg);
                    g2.fillRoundRect(x, pillY, pw, pillH, pillH, pillH);
                    // 白字豁免（2026-11-28 裁定修订）：等值断言
                    ElementTheme.check(pillBg.getRGB() == theme().getPrimary().getRGB(),
                            "AstCascader pill 底应为主色原色, got " + pillBg);
                    g2.setColor(Color.WHITE);
                    g2.drawString(lb, x + TAG_PAD_X, baseY);
                    x += pw + TAG_GAP;
                }
                if (lay[1] > 0) {
                    Color ovInk = isEnabled() ? theme().getTextRegular() : theme().getTextDisabled();
                    g2.setColor(ovInk);
                    assertContrast(ovInk,
                            isEnabled() ? theme().getFillBlank() : theme().getFillBase(),
                            "AstCascader multiple overflow count",
                            isEnabled() ? 4.5f : 3.0f);
                    g2.drawString("+" + lay[1], x + TAG_PAD_X, baseY);
                }
                g2.dispose();
                return;
            }
            String text = displayText();
            int maxW = Math.max(0, getWidth() - textX - caretReserve);
            String s = AstSelect.ellipsize(fm, text, maxW);
            Color trigInk = !isEnabled() ? theme().getTextDisabled()
                    : (has ? theme().getTextRegular() : theme().getTextPlaceholder());
            g2.setColor(trigInk);
            if (!isEnabled()) {
                assertContrast(trigInk, theme().getFillBase(), "AstCascader trigger disabled text", 3.0f);
            } else if (has) {
                assertContrast(trigInk, theme().getFillBlank(), "AstCascader trigger path text");
            }
            g2.drawString(s, textX, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            // 右侧矢量 caret（AstDropdown 批 D 同款矢量语言，占位符色）
            int isz = 12;
            Graphics2D ig = (Graphics2D) g2.create();
            ig.translate(getWidth() - 18, (getHeight() - isz) / 2f);
            AstIcon.paintIcon(ig, AstIcon.Type.CARET_DOWN, isEnabled() ? theme().getTextPlaceholder() : theme().getTextDisabled(), isz, 0f);
            ig.dispose();
            g2.dispose();
        }
    }

    /** 展开/焦点描边 ink（AstSelect 同式）：primary 派生到对 fillBlank ≥3.0:1（非文本）。 */
    Color borderInk() { return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 3.0f); }

    /** invalid 描边 ink（AstSelect 同式）：danger 派生到对 fillBlank ≥3.0:1。 */
    Color invalidInk() { return ElementTheme.ensureContrastMemo(theme().getDanger(), theme().getFillBlank(), 3.0f); }

    /**
     * 重建所有列面板。
     *
     * <p>根据当前选中路径重新构建列结构，第一列为根选项，
     * 后续列根据选中项的子选项动态添加。</p>
     */
    private void rebuildColumns() {
        columnsContainer.removeAll();
        columns.clear();
        // Column 0: root options
        ColumnPanel col0 = new ColumnPanel(0, rootOptions);
        columns.add(col0);
        columnsContainer.add(col0);
        // Subsequent columns based on selectedPath
        List<Option> currentChildren = rootOptions;
        for (int level = 1; level < levels; level++) {
            int selIdx = -1;
            if (selectedPath.size() >= level) {
                Option parent = selectedPath.get(level - 1);
                // find parent in currentChildren to get its children
                for (int i = 0; i < currentChildren.size(); i++) {
                    if (currentChildren.get(i) == parent) { selIdx = i; break; }
                }
            }
            if (selIdx >= 0 && currentChildren.get(selIdx).hasChildren()) {
                currentChildren = currentChildren.get(selIdx).getChildren();
                ColumnPanel col = new ColumnPanel(level, currentChildren);
                columns.add(col);
                columnsContainer.add(col);
            } else {
                break;
            }
        }
        // 批次A①1.2：列变少钳制——弹层开着程序回填/清空（refreshAfterBackfill）与展开路径
        // 共用本重建口，列数可能少于当前键盘激活列（kbdLevel 悬空），方向键 columns.get(kbdLevel)
        // 会越界——钳回合法域（kbdLevel ∈ [0, columns-1]；-1 未激活不动；columns 重建后恒 ≥1，空为防御）
        if (columns.isEmpty()) kbdLevel = -1;
        else if (kbdLevel >= columns.size()) kbdLevel = columns.size() - 1;
        // Add separator between columns
        columnsContainer.revalidate();
        columnsContainer.repaint();
    }

    /**
     * 更新弹出面板的大小。
     *
     * <p>根据列数和选项数量计算弹出面板大小，超过最大可见行数时启用滚动。</p>
     *
     * <p><b>注意</b>：不得对 popup 本身 {@code setPreferredSize} ——
     * {@link AnimatedPopup#show} 把弹层首选尺寸当作含 2×阴影外扩（8px）的总 bounds 使用，
     * 显式设置会把内容区每边压缩 {@code AnimatedPopup.shadowPad()}，列内容右/下截断。
     * 弹层总尺寸由布局自动累加：内容首选尺寸（totalW × viewH）+ 2×阴影外扩。</p>
     */
    private void updatePopupSize() {
        int numCols = columns.size();
        int totalW = numCols * COL_W + (numCols - 1) * 1; // 1px separators
        int totalRows = 0;
        for (ColumnPanel c : columns) totalRows = Math.max(totalRows, c.optionCount());
        int visibleRows = Math.min(MAX_VISIBLE_ROWS, totalRows);
        int viewH = visibleRows * ROW_H + 8; // padding
        boolean useScroll = totalRows > MAX_VISIBLE_ROWS;
        Container cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout());
        if (useScroll) {
            JScrollPane sp = new JScrollPane(columnsContainer, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setBorder(null); sp.setOpaque(false); sp.getViewport().setOpaque(false);
            sp.setPreferredSize(new Dimension(totalW, viewH));
            cc.add(sp, BorderLayout.CENTER);
        } else {
            columnsContainer.setPreferredSize(new Dimension(totalW, viewH));
            cc.add(columnsContainer, BorderLayout.CENTER);
        }
    }

    /**
     * 处理列点击事件。
     *
     * <p>更新选中路径，如果点击项有子选项则重建列面板，否则完成选择并关闭弹出面板。</p>
     *
     * @param level   点击项所在的层级
     * @param clicked 被点击的选项
     */
    void onColumnClick(int level, Option clicked) {
        // W12-T3：禁用项不可选——面板点击/键盘 Enter（expandKbd）/直驱单点收口，不导航不勾选不高亮
        if (clicked.disabled) return;
        // Truncate selectedPath to this level
        while (selectedPath.size() > level) selectedPath.remove(selectedPath.size() - 1);
        selectedPath.add(clicked);
        if (multiple) {
            // W12-T3 checkStrictly：任意级可选——父级同样进勾选分支（勾选+展开，父子不联动）；
            // 非严格维持叶级勾选语义（父级仅导航）
            boolean checkable = !clicked.hasChildren() || checkStrictly;
            if (checkable) {
                // 叶级勾选（B2）/ strictly 父级勾选：切换勾选态，弹层保持打开，单选完成语义不触发
                boolean nowChecked;
                if (checkedLeaves.contains(clicked)) {
                    checkedLeaves.remove(clicked);
                    nowChecked = false;
                } else {
                    checkedLeaves.add(clicked);
                    nowChecked = true;
                }
                updateInvokerText();
                columnsContainer.repaint();
                if (nowChecked) {
                    if (selectionListener != null) {
                        List<String> path = new ArrayList<String>();
                        for (Option o : selectedPath) path.add(o.label);
                        selectionListener.accept(path);                                  // legacy 槽先（原体）
                    }
                    for (java.util.function.Consumer<List<String>> l : selectionListeners.snapshot()) {   // A5 多播（可变负载：每监听器独立 new ArrayList）
                        List<String> path = new ArrayList<String>();
                        for (Option o : selectedPath) path.add(o.label);
                        l.accept(path);
                    }
                }
                // strictly 父级：勾选同时保持导航展开（叶级走不进此分支——无子项）
                if (clicked.hasChildren() && level < levels - 1) {
                    rebuildColumns();
                    updatePopupSize();
                    popup.relayout();
                    popup.revalidate();
                    popup.repaint();
                }
                return;
            }
            // 有子项：继续导航展开（同单选展开分支）
            if (level < levels - 1) {
                rebuildColumns();
                updatePopupSize();
                popup.relayout();
                popup.revalidate();
                popup.repaint();
            }
            return;
        }
        // If clicked has children and level < levels-1, rebuild to show next column
        if (clicked.hasChildren() && level < levels - 1) {
            rebuildColumns();
            updatePopupSize();
            // 弹层窗口 bounds 在 show() 时按当时首选尺寸固化（绝对定位组件不参与上层布局），
            // 新增列只改内容首选尺寸不会撑宽窗口 → 必须 relayout 重算并重新定位。
            popup.relayout();
            popup.revalidate();
            popup.repaint();
        } else {
            // Leaf or max level reached → selection complete
            updateInvokerText();
            if (selectionListener != null) selectionListener.accept(getSelectedPath());                                  // legacy 槽先（原体）
            for (java.util.function.Consumer<List<String>> l : selectionListeners.snapshot()) l.accept(getSelectedPath());   // A5 多播（可变负载：每监听器独立取 getSelectedPath() 新表）
            hideCascader();
        }
    }

    /**
     * 获取组件的首选大小。
     *
     * @return 触发器按钮的首选大小
     */
    @Override public Dimension getPreferredSize() { return invoker.getPreferredSize(); }

    /**
     * 获取组件的最小大小。
     *
     * @return 触发器按钮的最小大小
     */
    @Override public Dimension getMinimumSize() { return invoker.getMinimumSize(); }
    @Override public boolean isOptimizedDrawingEnabled() { return false; }

    /**
     * 列面板内部类。
     *
     * <p>表示级联选择器中的一个垂直选项列表，包含层级信息和选项列表。</p>
     */
    private final class ColumnPanel extends AstContainerComponent {
        /** 当前列的层级 */
        private final int level;

        /** 当前列的选项列表 */
        private final List<Option> options;

        /**
         * 创建列面板。
         *
         * @param level 层级索引
         * @param opts  选项列表
         */
        ColumnPanel(int level, List<Option> opts) {
            this.level = level;
            this.options = opts;
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setPreferredSize(new Dimension(COL_W, Math.min(MAX_VISIBLE_ROWS, opts.size()) * ROW_H + 8));
            for (int i = 0; i < opts.size(); i++) {
                add(new CascaderRow(this, opts.get(i), i));
            }
        }

        /**
         * 获取选项数量。
         *
         * @return 选项数量
         */
        int optionCount() { return options.size(); }

        /**
         * 判断指定选项是否被选中。
         *
         * @param o 要检查的选项
         * @return 如果该选项在当前层级被选中则返回 true
         */
        boolean isOptionSelected(Option o) {
            if (selectedPath.size() > level) return selectedPath.get(level) == o;
            return false;
        }

        /**
         * 获取当前层级选中项的行索引。
         *
         * @return 选中项的索引，如果未选中则返回 -1
         */
        int selectedRowIndex() {
            if (selectedPath.size() <= level) return -1;
            Option sel = selectedPath.get(level);
            for (int i = 0; i < options.size(); i++) if (options.get(i) == sel) return i;
            return -1;
        }

        @Override protected void selfCheck() { }
    }

    /**
     * 级联选择器行内部类。
     *
     * <p>表示级联选择器中的一个选项行，包含悬停动画和点击事件处理。</p>
     */
    private final class CascaderRow extends AstInteractiveComponent {
        /** 所属列面板 */
        private final ColumnPanel parent;

        /** 对应的选项 */
        private final Option option;

        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：列表项。语义名 = 选项文字。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.LIST_ITEM;
        }

        @Override
        protected String accessibleName() {
            return option != null ? option.label : null;
        }

        /** 行索引 */
        private final int index;

        /**
         * 创建级联选择器行。
         *
         * @param parent 所属列面板
         * @param option 对应的选项
         * @param index  行索引
         */
        CascaderRow(ColumnPanel parent, Option option, int index) {
            this.parent = parent;
            this.option = option;
            this.index = index;
            // 不设布局管理器：本组件零子组件、整行自绘。
            // 此前设 BorderLayout（无子组件 → 默认 minimum 0x0），BoxLayout Y_AXIS 的
            // 对齐宽度算法把行钳到半宽 80px —— 行背景/文字只画了左半列，
            // 右半列点击无响应（命中区与视觉错位）。min=pref=max 同一几何常量，布局确定。
            setMinimumSize(new Dimension(COL_W, ROW_H));
            setPreferredSize(new Dimension(COL_W, ROW_H));
            setMaximumSize(new Dimension(COL_W, ROW_H));
            anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
            setFont(theme().getFontSmall()); // S-9：选项行文字走主题字体（原 LAF 字体），small 档 14
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    if (isEnabled() && !option.disabled) { anim.stop("hover"); anim.goTo("hover", 1f); }   // W12-T3：禁用行不高亮
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (isEnabled() && !option.disabled) { anim.stop("hover"); anim.goTo("hover", 0f); }
                }
                @Override public void mousePressed(MouseEvent e) {
                    if (!isEnabled() || option.disabled) return;   // W12-T3：禁用项不可选（onColumnClick 顶层守卫同口径双保险）
                    onColumnClick(parent.level, option);
                }
            });
        }

        /**
         * 绘制选项行。
         *
         * <p>绘制背景色、标签文本和子选项指示箭头。支持悬停高亮和选中状态。</p>
         *
         * @param g 图形上下文
         */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float hover = anim.getProgress("hover");
            boolean selected = parent.isOptionSelected(option);
            // 行底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
            Color bg = theme().getFillBlank();
            Color textColor = theme().getTextPrimary();
            boolean rowCheckable = multiple && (checkStrictly || !option.hasChildren());
            boolean leafChecked = rowCheckable && checkedLeaves.contains(option);
            if (option.disabled) {
                // W12-T3 禁用行：不可选不高亮——无 hover 淡染、无选中底，文字走禁用墨
                //（AstSelect.OptionRow 同语言：light 历史值 #C0C4CC 零变化 / dark 派生 ≥4.5；
                //  禁用态豁免对比度断言，兄弟组件同口径）
                textColor = disabledInk();
            } else if (leafChecked) {
                // 多选已勾选行（2026-11-28 排查发现）：原走 selected 分支画实心 selectedBg 底——
                // 勾选框底色同为 selectedBg，勾选框在行底上不可见（只剩一枚白勾悬着）。改主色淡染底
                //（与 hover 同款 α18 合成）+ textPrimary 文字 + selectedBg 勾选框，勾选状态由框承载。
                Color p = theme().getPrimary();
                bg = org.swelement.core.ElementTheme.composite(
                        new Color(p.getRed(), p.getGreen(), p.getBlue(), 18), theme().getFillBlank());
                assertContrast(theme().getTextPrimary(), bg, "AstCascader multiple checked row");
            } else if (selected) {
                bg = selectedBg();
                textColor = Color.WHITE;
                // 白字走「实心填充白字豁免」（2026-11-28 裁定修订）——等值断言防派生回潮
                ElementTheme.check(bg.getRGB() == theme().getPrimary().getRGB(),
                        "AstCascader 选中底应为主色原色, got " + bg);
            } else if (hover > 0.01f) {
                int a = Math.round(18 * hover);
                Color p = theme().getPrimary();
                bg = new Color(p.getRed(), p.getGreen(), p.getBlue(), a);
                textColor = lerp(theme().getTextPrimary(), hoverInk(), hover);
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstCascader hover row");
            } else {
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstCascader idle row");
            }
            g2.setColor(bg);
            g2.fillRect(0, 0, getWidth(), getHeight());
            // W3-3b 键盘激活行：focusRing 2px 圆角环（focus-visible 同视觉语言）
            if (AstCascader.this.isKbdActive(parent.level, index)) {
                g2.setColor(theme().getFocusRing());
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new java.awt.geom.RoundRectangle2D.Float(4f, 4f, getWidth() - 8, getHeight() - 8, 4f, 4f));
            }
            // Label: left padding = md token（间距 S1：顺手 token 化，值 16 不变），vertically centered (shared baseline geometry, see rowTextBaselineY)
            g2.setColor(textColor);
            g2.setFont(theme().getFontSmall()); // S-9：级联选项行文字 → small 档 14
            FontMetrics fm = g2.getFontMetrics();
            int baseY = rowTextBaselineY(getHeight(), fm);
            int textX = theme().getSpaceMd();
            // B2：多选叶级行首自绘勾选框（AstCheckbox 同款 14px 视觉语言）；
            // W12-T3 checkStrictly：父级行同样可勾（任意级可选——勾选框随行渲染）
            //（rowCheckable / leafChecked 在底色分支前已算——见上）
            if (rowCheckable) {
                int cbY = (getHeight() - CB_SIZE) / 2;
                if (leafChecked) {
                    Color cbFill = selectedBg();
                    g2.setColor(cbFill);
                    g2.fillRoundRect(textX, cbY, CB_SIZE, CB_SIZE, 4, 4);
                    // 白勾豁免（2026-11-28 裁定修订）：等值断言
                    ElementTheme.check(cbFill.getRGB() == theme().getPrimary().getRGB(),
                            "AstCascader 勾选框底应为主色原色, got " + cbFill);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int l = textX + 3, m = textX + CB_SIZE / 2 - 1, r = textX + CB_SIZE - 3;
                    int cy = cbY + CB_SIZE / 2, by = cbY + CB_SIZE - 4, ty = cbY + 3;
                    g2.drawLine(l, cy, m, by);
                    g2.drawLine(m, by, r, ty);
                } else {
                    // W12-T6 抛光（T3 评审台账④）：禁用行未勾选框墨随文字走 disabledInk——
                    // 勾选框与行文字同一禁用视觉（AstCheckbox 禁用环同语言，light 仍 #C0C4CC）；
                    // 禁用态豁免对比度断言（WCAG inactive，同行文字口径）
                    g2.setColor(option.disabled ? disabledInk() : checkboxInk());
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRoundRect(textX + 1, cbY + 1, CB_SIZE - 2, CB_SIZE - 2, 4, 4);
                }
                textX = theme().getSpaceMd() + CB_SIZE + CB_GAP;
            }
            String label = option.label;
            int maxW = getWidth() - textX - theme().getSpaceMd();
            if (fm.stringWidth(label) > maxW) {
                String ell = "\u2026";
                int ellW = fm.stringWidth(ell);
                while (label.length() > 0 && fm.stringWidth(label) + ellW > maxW) label = label.substring(0, label.length() - 1);
                label = label + ell;
            }
            g2.drawString(label, textX, baseY);
            // If has children: draw right chevron (AstIcon 矢量，替代原 ">" 字符串字形)
            if (option.hasChildren()) {
                int isz = 12;
                int ax = getWidth() - isz - theme().getSpaceMd(); // S1：chevron 右缘 12→16（md token）
                int ay = (getHeight() - isz) / 2;
                Graphics2D ag = (Graphics2D) g2.create();
                ag.translate(ax, ay);
                AstIcon.paintIcon(ag, AstIcon.Type.CHEVRON_RIGHT, textColor, isz, 0f);
                ag.dispose();
            }
            g2.dispose();
        }

        @Override public boolean isOptimizedDrawingEnabled() { return false; }

        /** hover 动画进度探针（W12-T3 禁用行钉用：anim 为基类 protected，外部类经本口读取）。 */
        float hoverAnimProgress() { return anim.getProgress("hover"); }

        @Override protected void selfCheck() { }
    }

    // ==================== 行几何（包私有：绘制与 selfCheck 断言共用同一公式，避免两套算法漂移）====================

    /**
     * 行内文字基线 y：按字体 ascent+descent 在行内垂直居中。
     *
     * <p>忽略 leading —— 部分字体（尤其中文字体）leading 偏大，直接用
     * {@code fm.getHeight()} 居中会让墨迹整体偏上、视觉贴顶。绘制
     * （{@link CascaderRow#paintComponent}）与 selfCheck 墨迹居中断言共用本公式；
     * 点击命中区间即行组件 bounds（{@link #ROW_H}），与绘制同一套几何。</p>
     *
     * @param rowHeight 行高（px）
     * @param fm        行内文字的字体度量
     * @return drawString 使用的基线 y
     */
    static int rowTextBaselineY(int rowHeight, FontMetrics fm) {
        int textH = fm.getAscent() + fm.getDescent();
        return (rowHeight - textH) / 2 + fm.getAscent();
    }

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中行底色：主色原色（2026-11-28 用户裁定「统一提亮」，AstButton solidTypeBg 同步）。
     * <p>原实现沿"远离白字"方向加深到 ≥4.5:1（#409EFF→#3077BF）已随「实心填充白字豁免」
     * 规则修订废弃（选中行实心底 + 白字同属该例外）；白字在原色上走豁免。</p>
     */
    Color selectedBg() { return theme().getPrimary(); }

    /**
     * hover 末态墨：主色对"满 hover 淡染合成面"（α18 主色叠 fillBlank 行底，light ≈ #F2F8FF）派生到 ≥ 4.5:1。
     * <p>原实现 hover 文字 lerp 终点为生主色（对白 2.78:1，light/dark 不达 AA）；
     * lerp 两端点（textPrimary 与本墨）均达标时整条渐变路径单调可达标。</p>
     */
    Color hoverInk() {
        Color p = theme().getPrimary();
        Color hoverFill = ElementTheme.composite(new Color(p.getRed(), p.getGreen(), p.getBlue(), 18), theme().getFillBlank());
        return ElementTheme.ensureContrastMemo(p, hoverFill, 4.5f);
    }

    /**
     * 禁用项文字墨（批次二 · 6 收口）：直接取主题禁用令牌 {@code theme().getTextDisabled()}
     * （明暗两主题均 >= 3:1，见规范 §3.2）。
     */
    Color disabledInk() {
        return theme().getTextDisabled();
    }

    /**
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括参数验证、级联选择、表单值获取、尺寸档位等。</p>
     */
    /** 二审修复注在 javadoc 内（去重复 @Override）。 */
    /** A2：禁用级联触发框（二审修复保留，同 AstDropdown F13 模式——Swing setEnabled 不传染子组件）；
     *  禁用瞬间开着的弹层立即收起。值设置不受禁用影响（表单只读回填场景）。 */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (invoker != null) invoker.setEnabled(enabled);
        if (!enabled && open) hideCascader();
    }

    protected void selfCheck() {
        // ---- 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前展开态描边切到 2px（输入家族同族缺陷）。契约：展开态左缘中点处恰 1 列边框墨、
        // 第 2 列即底色（宽度与收起态相同，仅颜色 controlBorder→borderInk）。
        {
            java.util.List<Option> copts = new java.util.ArrayList<Option>();
            copts.add(new Option("甲"));
            AstCascader hc = new AstCascader(copts, 1);
            hc.setSize(hc.getPreferredSize());
            hc.doLayout();   // 边框由内层触发器子组件绘制——离屏整绘前须布局出子组件 bounds
            hc.open = true;
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    hc.getWidth(), hc.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            try { hc.paint(g2); } finally { g2.dispose(); }
            hc.open = false;
            int y = hc.getHeight() / 2;
            int edge = img.getRGB(0, y), inner = img.getRGB(1, y), inner2 = img.getRGB(2, y);
            assert (edge & 0xFFFFFF) != theme().getFillBlank().getRGB()
                    : "展开态左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
            assert inner == theme().getFillBlank().getRGB() && inner2 == inner
                    : "展开描边应保持 1px（第 2 列起应为底色）, got " + Integer.toHexString(inner)
                      + " / " + Integer.toHexString(inner2);
        }
        // S-12 行高统一：级联选项行 = 32（原 42），与 Select 选项同档；文字居中公式不变
        assert ROW_H == 32 : "级联选项行高应为 32, got " + ROW_H;
        // Constructor null guards
        boolean threw = false;
        try { new AstCascader(null, 3); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null options"; threw = false;
        // W12-T3 契约变化（CHANGELOG 声明归 T6）：空列表构造不再抛 IAE——进入「异步模式」
        // （无选项空面板），setOptions 灌入后可用；行为钉见尾部 W12-T3 块（原「empty options 抛 IAE」钉随改）
        AstCascader emptyCtor = new AstCascader(new ArrayList<Option>(), 3);
        assert emptyCtor != null : "空构造应可用（异步模式）";
        try { new AstCascader(Arrays.asList((Option)null), 3); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null option entry"; threw = false;
        try { new AstCascader(Arrays.asList(new Option("x")), 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "levels < 1";
        // setPlaceholder null guard
        AstCascader c0 = new AstCascader(Arrays.asList(new Option("x")), 1);
        threw = false;
        try { c0.setPlaceholder(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null placeholder"; threw = false;
        try { c0.setSelectionListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

        // Build test tree: 广东→广州→天河区 / 深圳→南山区
        Option gd = new Option("广东");
        Option gz = new Option("广州");
        gz.addChild(new Option("天河区"));
        gz.addChild(new Option("越秀区"));
        gd.addChild(gz);
        Option sz = new Option("深圳");
        sz.addChild(new Option("南山区"));
        sz.addChild(new Option("福田区"));
        gd.addChild(sz);
        // 上海→浦东新区 (no children)
        Option sh = new Option("上海");
        sh.addChild(new Option("浦东新区"));
        List<Option> roots = new ArrayList<Option>();
        roots.add(gd); roots.add(sh);
        AstCascader cascader = new AstCascader(roots, 3);
        cascader.setPlaceholder("请选择城市");
        // M3-14 无障碍基础：未选态触发框 AccessibleName = 占位符
        assert "请选择城市".equals(cascader.invoker.getAccessibleContext().getAccessibleName())
                : "Cascader 未选态 accessibleName 应为占位符, got " + cascader.invoker.getAccessibleContext().getAccessibleName();

        final Throwable[] err = {null};
        final List<String> selected = new ArrayList<String>();
        cascader.setSelectionListener(path -> { selected.clear(); selected.addAll(path); });
        final JFrame[] scFrame = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame jf = new JFrame("Cascader SC"); jf.setSize(800, 600); jf.setVisible(true);
            scFrame[0] = jf;
            JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
            cp.add(cascader); jf.validate(); // 不 pack：保留 800×600，弹层须能在窗口内承载
            // Open cascader
            cascader.showCascader();
            assert cascader.isOpen() : "cascader open";
            // Find popup in layered pane
            JLayeredPane lp = jf.getLayeredPane();
            AnimatedPopup popup = null;
            for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) { popup = (AnimatedPopup) lp.getComponent(i); break; }
            assert popup != null : "popup found";
            // --- 回归：弹层尺寸 = 内容首选 + 2×阴影外扩（阴影外扩不得压缩内容区，列内容不截断）---
            int pad = AnimatedPopup.shadowPad();
            Dimension colPref = cascader.columnsContainer.getPreferredSize();
            assert popup.getWidth() == colPref.width + 2 * pad && popup.getHeight() == colPref.height + 2 * pad
                    : "Cascader popup size should be content pref + 2×shadowPad; got "
                      + popup.getWidth() + "x" + popup.getHeight()
                      + ", expected " + (colPref.width + 2 * pad) + "x" + (colPref.height + 2 * pad);
            assert cascader.columnsContainer.getWidth() == colPref.width && cascader.columnsContainer.getHeight() == colPref.height
                    : "Cascader columns laid out at full pref size (no shadow squeeze); got "
                      + cascader.columnsContainer.getSize() + ", pref " + colPref;
            final int initialPopupW = popup.getWidth(); // 备案项 3：初始（单列）弹层宽基线
            // Find first column's first row (广东)
            Component row0 = findChildByName(popup, "AstCascader$CascaderRow", 0);
            assert row0 != null : "first row found";
            // Click 广东
            clickRow(row0);
            AwaitUtil.edtAwait(() -> cascader.columns.size() == 2, 3000, "cascader column 2 expanded");
            // --- 回归：新增列必须立即撑宽弹层 ---
            // 此前弹层 bounds 在 show() 时按单列首选尺寸固化（分层窗格里的绝对定位组件不参与上层布局），
            // 第 2 列被压缩在旧窗口里（列内容截断）；现由 AnimatedPopup.relayout() 重算 bounds。
            assert cascader.columns.size() == 2 : "点击 广东 后应有 2 列, got " + cascader.columns.size();
            int expectW = 2 * COL_W + 1; // 两列 + 1px 分隔
            assert cascader.columnsContainer.getPreferredSize().width == expectW
                    : "列容器首选宽度应为 " + expectW + ", got " + cascader.columnsContainer.getPreferredSize().width;
            assert popup.getWidth() == expectW + 2 * pad
                    && popup.getHeight() == cascader.columnsContainer.getPreferredSize().height + 2 * pad
                    : "relayout 后弹层宽度应随列数撑开: got " + popup.getWidth() + "x" + popup.getHeight()
                      + ", expect " + (expectW + 2 * pad) + "x"
                      + (cascader.columnsContainer.getPreferredSize().height + 2 * pad);
            assert cascader.columnsContainer.getWidth() == expectW
                    : "新增列后列容器应铺满新宽度（不被旧 bounds 压缩）, got "
                      + cascader.columnsContainer.getWidth();
            // --- 备案项 3 断言口径补强：弹层宽 > 初始宽；新列完整可见（不被旧 bounds 裁掉）---
            // （relayout 不重播入场动画由 AnimatedPopup selfCheck Phase 9/10 既有断言守护。）
            assert popup.getWidth() > initialPopupW
                    : "展开第二列后弹层宽应大于初始宽: " + popup.getWidth() + " vs " + initialPopupW;
            Component col1 = cascader.columns.get(1);
            assert col1.getX() + col1.getWidth() <= cascader.columnsContainer.getWidth()
                    : "第二列右缘应落在列容器宽度内（容器不被裁切）: col1.x+w="
                      + (col1.getX() + col1.getWidth()) + " containerW=" + cascader.columnsContainer.getWidth();
            assert pad + col1.getX() + col1.getWidth() <= popup.getWidth()
                    : "第二列右缘应完整落在弹层窗口内（不被裁）: right="
                      + (pad + col1.getX() + col1.getWidth()) + " popupW=" + popup.getWidth();
            // Now column 1 should show 广东's children (广州, 深圳)
            // Click 广州 (find 2nd column's first row)
            Component row1 = findChildByName(popup, "AstCascader$CascaderRow", 2); // after column0's 2 rows
            assert row1 != null : "广州 row found after clicking 广东";
            clickRow(row1);
            AwaitUtil.edtAwait(() -> cascader.columns.size() == 3, 3000, "cascader column 3 expanded");
            // Click 天河区
            Component row2 = findChildByName(popup, "AstCascader$CascaderRow", 4); // after col0(2) + col1(2) rows
            assert row2 != null : "天河区 row found";
            clickRow(row2);
            AwaitUtil.edtAwait(() -> !cascader.isOpen() && selected.size() == 3, 3000, "cascader leaf selected and closed");
            // Check selected path
            assert selected.size() == 3 : "selected path has 3 elements; actual=" + selected.size();
            assert "广东".equals(selected.get(0)) : "level 0 = 广东";
            assert "广州".equals(selected.get(1)) : "level 1 = 广州";
            assert "天河区".equals(selected.get(2)) : "level 2 = 天河区";
            assert cascader.getFormValue().equals("广东 / 广州 / 天河区") : "Cascader getFormValue, got " + cascader.getFormValue();
            assert !cascader.isOpen() : "cascader closed after leaf selection";
            // Verify invoker text updated
            String invokerText = cascader.getSelectedPath().toString();
            assert invokerText.contains("广东") : "invoker shows selected path";
            // M3-14 无障碍基础：选中后触发框 AccessibleName 已更新为选中路径
            String a11yName = cascader.invoker.getAccessibleContext().getAccessibleName();
            assert a11yName != null && a11yName.contains("广东") && a11yName.contains("天河区")
                    : "Cascader 选中后 accessibleName 应含完整路径, got " + a11yName;

            // Off-screen paint a CascaderRow to trigger assertContrast
            AstCascader c2 = new AstCascader(roots, 3);
            c2.showCascader();
            AnimatedPopup p2 = null;
            for (int i = 0; i < lp.getComponentCount(); i++) if (lp.getComponent(i) instanceof AnimatedPopup) { p2 = (AnimatedPopup) lp.getComponent(i); break; }
            Component r = findChildByName(p2, "AstCascader$CascaderRow", 0);
            r.setBounds(0, 0, COL_W, ROW_H);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(COL_W, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { r.paint(gg); } finally { gg.dispose(); }
            int px = img.getRGB(10, 16); int a = (px >>> 24) & 0xFF;
            assert a > 100 : "row painted opaque";
            // ---- 交互打磨：行内文字垂直居中 + 选项行间距（断言与绘制共用 rowTextBaselineY/ROW_H 同一几何）----
            // 离屏绘制首列（广东 / 上海 两行），逐扫描线找文字墨迹（x 限定文字区 [16, COL_W-40)，避开右侧箭头；
            // 墨迹 = 与 fillBlank 色差和 > 24 的像素）：
            // ① 首行墨迹在 ROW_H 行区间内垂直居中：上下留白各 ≥3px（不贴行缘/不贴顶）且对称（允差 ≤4px）；
            // ② 相邻两行墨迹区间之间有 ≥2px 纯背景带（行间距可见，墨迹不贴连）。
            java.awt.image.BufferedImage colImg = new java.awt.image.BufferedImage(
                    COL_W, 2 * ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            ColumnPanel col0 = c2.columns.get(0);
            col0.setSize(COL_W, 2 * ROW_H);
            col0.doLayout();
            Graphics2D cg = colImg.createGraphics();
            try { col0.paint(cg); } finally { cg.dispose(); }
            // 行组件必须铺满整列宽、按 ROW_H 顺序紧密堆叠（命中区=绘制区同一几何，点击不与所见错位；
            // 回归：行曾有 BorderLayout 空布局致默认 minimum 0x0，被 BoxLayout 钳到半宽 80px）
            for (int ri = 0; ri < col0.getComponentCount(); ri++) {
                Component rc = col0.getComponent(ri);
                assert rc.getWidth() == COL_W
                        : "行组件必须铺满列宽（命中区=整列，避免点击错位）: row" + ri + "=" + rc.getBounds();
                assert rc.getHeight() == ROW_H && rc.getY() == ri * ROW_H
                        : "行组件应按 ROW_H 顺序堆叠: row" + ri + "=" + rc.getBounds();
            }
            Color fb = theme().getFillBlank();
            boolean[] inkLine = new boolean[2 * ROW_H];
            for (int y = 0; y < 2 * ROW_H; y++)
                for (int x = 16; x < COL_W - 40; x++) {
                    int p = colImg.getRGB(x, y);
                    int d = Math.abs(((p >> 16) & 0xFF) - fb.getRed())
                            + Math.abs(((p >> 8) & 0xFF) - fb.getGreen())
                            + Math.abs((p & 0xFF) - fb.getBlue());
                    if (d > 24) { inkLine[y] = true; break; }
                }
            int b0Top = -1, b0Bot = -1, b1Top = -1, b1Bot = -1;
            for (int y = 0; y < ROW_H; y++) if (inkLine[y]) { if (b0Top < 0) b0Top = y; b0Bot = y; }
            for (int y = ROW_H; y < 2 * ROW_H; y++) if (inkLine[y]) { if (b1Top < 0) b1Top = y; b1Bot = y; }
            assert b0Top >= 0 && b1Top >= 0
                    : "两行都应检出文字墨迹: b0Top=" + b0Top + " b1Top=" + b1Top;
            int gapTop = b0Top, gapBot = ROW_H - 1 - b0Bot;
            assert gapTop >= 3 && gapBot >= 3
                    : "首行文字墨迹不应贴行缘: topGap=" + gapTop + " botGap=" + gapBot;
            assert Math.abs(gapTop - gapBot) <= 4
                    : "首行文字墨迹应垂直居中于行区间（上下留白允差±4px）: topGap=" + gapTop + " botGap=" + gapBot;
            int bandGap = b1Top - b0Bot - 1;
            assert bandGap >= 2
                    : "相邻两行墨迹间应有可见行间距（≥2px 纯背景，不贴连）: gap=" + bandGap
                      + " [b0=" + b0Top + ".." + b0Bot + " b1=" + b1Top + ".." + b1Bot + "]";
            c2.hideCascader();
            jf.dispose();
        }}); } catch (Throwable t) { err[0] = t; }
        finally { // 断言失败也必须释放窗口，否则 AWT 非守护线程会撑住 JVM（表现为假挂起）
            final JFrame f = scFrame[0];
            if (f != null) try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); } }); } catch (Throwable ignored) { }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // FormValueProvider 取值契约（A2 T3：setFormValue 真回填——旧「只清空」断言按替换语义改写，spec §5.1-3）
        AstCascader cc2 = new AstCascader(java.util.Arrays.asList(new AstCascader.Option("x")), 1);
        assert cc2.getFormValue().isEmpty() : "Cascader empty getFormValue";
        cc2.setFormValue("x");
        assert "x".equals(cc2.getFormValue()) : "Cascader setFormValue 回填命中, got " + cc2.getFormValue();
        cc2.setFormValue("y");   // 旧断言意图保留：未命中即清空（替换语义）
        assert cc2.getFormValue().isEmpty() : "Cascader setFormValue 未命中即清空, got " + cc2.getFormValue();

        // 尺寸档位（R1）：触发框高度随档位单调变化（由 TriggerField 档位驱动）
        AstCascader cz = new AstCascader(java.util.Arrays.asList(new AstCascader.Option("x")), 1);
        int czDef = cz.getPreferredSize().height;
        cz.setSize(AstCascader.SIZE_LARGE);
        int czL = cz.getPreferredSize().height;
        cz.setSize(AstCascader.SIZE_SMALL);
        int czS = cz.getPreferredSize().height;
        assert czL > czDef && czDef > czS : "Cascader tier height monotonic LARGE>DEFAULT>SMALL, got " + czL + "/" + czDef + "/" + czS;
        boolean czT = false;
        try { cz.setSize(9); } catch (IllegalArgumentException e) { czT = true; }
        assert czT : "Cascader invalid tier throws";

        // ---- 四主题对比度矩阵：选中行白字 / hover 末态墨（对绘制实际使用的色断言）----
        String savedCascTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                // 2026-11-28 裁定修订：选中底 = 主色原色（白字走「实心填充白字豁免」），
                // 契约从 ≥4.5 对比断言改为原色等值断言（防派生回潮再压暗）
                assert selectedBg().getRGB() == theme().getPrimary().getRGB()
                        : tn + " Cascader 选中底应为主色原色（提亮裁定）, got " + selectedBg();
                assertContrast(hoverInk(), theme().getFillBlank(), tn + " Cascader hover 末态墨 on fillBlank 行底");
                // Wave3 ⑥ N1：默认描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstCascader 默认描边 on fillBlank (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCascTheme);
        }
        assert savedCascTheme.equals(theme().getName()) : "Cascader 自检应恢复原主题现场";

        // ---- dark 白底回归：行底 token 化后，深色主题下行底像素应为 fillBlank ----
        final String savedCascDarkTheme = theme().getName();
        final Throwable[] cascDarkErr = {null};
        try { javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            JFrame dcf = null;
            try {
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                            "AstCascader idle row (" + dark + ")");
                    // 真实弹层行离屏绘制：行底应大面积为 fillBlank，且不再出现旧硬编码的纯白行底
                    AstCascader dc = new AstCascader(roots, 3);
                    dcf = new JFrame("Cascader dark SC"); dcf.setSize(800, 600); dcf.setVisible(true);
                    JPanel dcp = (JPanel) dcf.getContentPane(); dcp.setLayout(new FlowLayout());
                    dcp.add(dc); dcf.validate(); // 不 pack：保留 800×600
                    dc.showCascader();
                    JLayeredPane dlp = dcf.getLayeredPane();
                    AnimatedPopup dp2 = null;
                    for (int i = 0; i < dlp.getComponentCount(); i++) if (dlp.getComponent(i) instanceof AnimatedPopup) { dp2 = (AnimatedPopup) dlp.getComponent(i); break; }
                    assert dp2 != null : dark + " popup found";
                    Component dr = findChildByName(dp2, "AstCascader$CascaderRow", 0);
                    assert dr != null : dark + " row found";
                    dr.setBounds(0, 0, COL_W, ROW_H);
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            COL_W, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dr.paint(dgg); } finally { dgg.dispose(); }
                    Color dfb = theme().getFillBlank();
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
                    dc.hideCascader();
                    dcf.dispose(); dcf = null;
                }
            } catch (Throwable t) { cascDarkErr[0] = t; }
            finally {
                if (dcf != null) dcf.dispose();
            }
        }}); } catch (Throwable t) { cascDarkErr[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedCascDarkTheme);
        if (cascDarkErr[0] != null) throw new RuntimeException(cascDarkErr[0]);
        assert savedCascDarkTheme.equals(theme().getName()) : "Cascader dark 分支后主题现场应恢复";

        // ---- B2 多选级联：setMultiple 叶级勾选 / getSelectedPaths 多路径 / 标签显示 ----
        AstCascader mc = new AstCascader(roots, 3);
        assert !mc.isMultiple() : "默认单选";
        mc.setMultiple(true);
        assert mc.isMultiple() : "setMultiple(true)";
        assert mc.getSelectedPaths().isEmpty() : "初始无多选路径";
        assert mc.getSelectedPath().isEmpty() : "multiple 时 getSelectedPath 无勾选应空（javadoc 口径）";
        final List<String> multiLast = new ArrayList<String>();
        mc.setSelectionListener(new java.util.function.Consumer<List<String>>() {
            public void accept(List<String> p) { multiLast.clear(); multiLast.addAll(p); }
        });
        final Throwable[] merr = {null};
        final JFrame[] mcFrame = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame mjf = new JFrame("Cascader multi SC"); mjf.setSize(800, 600); mjf.setVisible(true);
                mcFrame[0] = mjf;
                JPanel mcp = (JPanel) mjf.getContentPane(); mcp.setLayout(new FlowLayout());
                mcp.add(mc); mjf.validate(); // 不 pack：保留 800×600，弹层须能在窗口内承载
                mc.showCascader();
                // 点击 广东（父）→ 仅导航（不产生勾选）
                Component mrow0 = findChildByName(mc.popup, "AstCascader$CascaderRow", 0);
                assert mrow0 != null : "multi: 广东 row found";
                clickRow(mrow0);
                AwaitUtil.edtAwait(() -> mc.columns.size() == 2, 3000, "multi cascader column 2 expanded");
                assert mc.columns.size() == 2 : "点击父节点应展开下一列, got " + mc.columns.size();
                assert mc.getSelectedPaths().isEmpty() : "父节点不产生勾选";
                // 点击 广州（父）→ 导航到第三列
                Component mrow1 = findChildByName(mc.popup, "AstCascader$CascaderRow", 2);
                clickRow(mrow1);
                AwaitUtil.edtAwait(() -> mc.columns.size() == 3, 3000, "multi cascader column 3 expanded");
                assert mc.columns.size() == 3 : "三级列展开, got " + mc.columns.size();
                assert mc.getSelectedPaths().isEmpty() : "父节点不产生勾选";
                // 点击 天河区（叶）→ 勾选 ON，弹层保持打开
                Component mrow2 = findChildByName(mc.popup, "AstCascader$CascaderRow", 4);
                clickRow(mrow2);
                AwaitUtil.edtAwait(() -> mc.getSelectedPaths().size() == 1, 3000, "multi cascader leaf checked");
                assert mc.isOpen() : "多选叶点击后弹层应保持打开";
                List<List<String>> paths = mc.getSelectedPaths();
                assert paths.size() == 1 : "一条勾选路径, got " + paths.size();
                assert "广东".equals(paths.get(0).get(0)) && "广州".equals(paths.get(0).get(1))
                        && "天河区".equals(paths.get(0).get(2)) : "完整路径, got " + paths.get(0);
                assert multiLast.size() == 3 && "天河区".equals(multiLast.get(2))
                        : "勾选应触发监听器（完整路径）, got " + multiLast;
                assert "广东/广州/天河区".equals(mc.getFormValue())
                        : "multiple getFormValue=路径 / 拼接, got " + mc.getFormValue();
                // ---- 多选已勾选行的勾选框可见性（2026-11-28 排查发现）----
                // 修复前已勾选行走 selected 分支画实心 selectedBg 行底，勾选框底色同为 selectedBg——
                // 勾选框在行底上不可见。契约：已勾选行底 = 主色淡染（α18 合成 fillBlank），
                // 勾选框底 = selectedBg 且与行底色差大（可见），白勾仍在框内。
                {
                    mrow2.setBounds(0, 0, COL_W, ROW_H);
                    java.awt.image.BufferedImage rimg = new java.awt.image.BufferedImage(
                            COL_W, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D rg = rimg.createGraphics();
                    try { mrow2.paint(rg); } finally { rg.dispose(); }
                    Color pr = theme().getPrimary();
                    Color expectBg = org.swelement.core.ElementTheme.composite(
                            new Color(pr.getRed(), pr.getGreen(), pr.getBlue(), 18), theme().getFillBlank());
                    int bgPx = rimg.getRGB(COL_W - 12, ROW_H / 2) & 0xFFFFFF;
                    int cbX = theme().getSpaceMd() + 2, cbY = (ROW_H - CB_SIZE) / 2 + 2;
                    int cbPx = rimg.getRGB(cbX, cbY) & 0xFFFFFF;
                    Color sBg = mc.selectedBg();
                    int dBg = Math.abs(((bgPx >> 16) & 0xFF) - expectBg.getRed())
                            + Math.abs(((bgPx >> 8) & 0xFF) - expectBg.getGreen())
                            + Math.abs((bgPx & 0xFF) - expectBg.getBlue());
                    int dBox = Math.abs(((cbPx >> 16) & 0xFF) - (sBg.getRed() & 0xFF))
                            + Math.abs(((cbPx >> 8) & 0xFF) - sBg.getGreen())
                            + Math.abs((cbPx & 0xFF) - sBg.getBlue());
                    int dContrast = Math.abs(((cbPx >> 16) & 0xFF) - ((bgPx >> 16) & 0xFF))
                            + Math.abs(((cbPx >> 8) & 0xFF) - ((bgPx >> 8) & 0xFF))
                            + Math.abs((cbPx & 0xFF) - (bgPx & 0xFF));
                    assert dBg <= 6 : "已勾选行底应为主色淡染, got #" + Integer.toHexString(bgPx)
                            + " expect " + expectBg;
                    assert dBox <= 6 : "勾选框底应为 selectedBg, got #" + Integer.toHexString(cbPx);
                    assert dContrast > 60 : "勾选框应明显区别于行底（可见）: 色差=" + dContrast;
                }
                // 点击 越秀区（叶）→ 第二条路径
                Component mrow3 = findChildByName(mc.popup, "AstCascader$CascaderRow", 5);
                clickRow(mrow3);
                AwaitUtil.edtAwait(() -> mc.getSelectedPaths().size() == 2, 3000, "multi cascader second path checked");
                assert mc.getSelectedPaths().size() == 2 : "两条勾选路径, got " + mc.getSelectedPaths().size();
                // M3-14 无障碍基础：多选勾选后触发框 AccessibleName = 勾选叶标签「，」连接
                String mA11y = mc.invoker.getAccessibleContext().getAccessibleName();
                assert "天河区，越秀区".equals(mA11y)
                        : "Cascader 多选 accessibleName 应为勾选叶标签连接, got " + mA11y;
                assert mc.isOpen() : "弹层仍开";
                // 标签显示：两条勾选 → 显示区 pill 布局可见 2 条；离屏绘制有墨迹
                assert mc.tagLayout(280)[0] == 2
                        : "宽 280 应容纳两条 pill, got " + java.util.Arrays.toString(mc.tagLayout(280));
                mc.invoker.setSize(300, triggerTierH(SIZE_DEFAULT));
                java.awt.image.BufferedImage timg = new java.awt.image.BufferedImage(
                        300, triggerTierH(SIZE_DEFAULT), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D tg = timg.createGraphics();
                try { mc.invoker.paint(tg); } finally { tg.dispose(); }
                Color mfb = theme().getFillBlank();
                boolean pillInk = false;
                for (int y = 0; y < timg.getHeight() && !pillInk; y++)
                    for (int x = 0; x < timg.getWidth(); x++) {
                        int p = timg.getRGB(x, y);
                        int dS = Math.abs(((p >> 16) & 0xFF) - mfb.getRed())
                                + Math.abs(((p >> 8) & 0xFF) - mfb.getGreen())
                                + Math.abs((p & 0xFF) - mfb.getBlue());
                        if (dS > 24) { pillInk = true; break; }
                    }
                assert pillInk : "多选显示区应绘制 pill 标签墨迹";
                // 再次点击 天河区 → 取消勾选
                Component mrow2b = findChildByName(mc.popup, "AstCascader$CascaderRow", 4);
                clickRow(mrow2b);
                AwaitUtil.edtAwait(() -> mc.getSelectedPaths().size() == 1, 3000, "multi cascader path unchecked");
                assert mc.getSelectedPaths().size() == 1 : "取消勾选后剩一条, got " + mc.getSelectedPaths().size();
                assert "越秀区".equals(mc.getSelectedPaths().get(0).get(2)) : "剩越秀区路径";
                // 单选 API 口径：multiple 时 getSelectedPath 返回首条
                List<String> first = mc.getSelectedPath();
                assert first.size() == 3 && "越秀区".equals(first.get(2))
                        : "multiple 时 getSelectedPath=首条, got " + first;
                // 父节点点击不产生勾选（点击 上海 → 导航）
                Component mrowP = findChildByName(mc.popup, "AstCascader$CascaderRow", 1);
                clickRow(mrowP);
                AwaitUtil.edtAwait(() -> mc.columns.size() == 2, 3000, "multi cascader navigated to shanghai");
                assert mc.getSelectedPaths().size() == 1 : "父节点点击不影响勾选";
                assert mc.columns.size() == 2 : "上海导航展开 2 列, got " + mc.columns.size();
                // clear 清空多选
                mc.clear();
                assert mc.getSelectedPaths().isEmpty() : "clear 应清空多选";
                // M3-14：清空后 AccessibleName 回落到占位符
                assert AstMessages.get("cascader.placeholder").equals(mc.invoker.getAccessibleContext().getAccessibleName())
                        : "Cascader clear 后 accessibleName 应回落占位符, got " + mc.invoker.getAccessibleContext().getAccessibleName();
                // 切回单选：选中态清空，单选路径回归（multiple=false 零行为变化）
                mc.setMultiple(false);
                assert !mc.isMultiple() : "setMultiple(false)";
                assert mc.getSelectedPath().isEmpty() : "切回单选选中清空";
                mc.showCascader();
                Component s0 = findChildByName(mc.popup, "AstCascader$CascaderRow", 0);
                clickRow(s0);
                AwaitUtil.edtAwait(() -> mc.columns.size() == 2, 3000, "single cascader column 2 expanded");
                Component s1 = findChildByName(mc.popup, "AstCascader$CascaderRow", 2);
                clickRow(s1);
                AwaitUtil.edtAwait(() -> mc.columns.size() == 3, 3000, "single cascader column 3 expanded");
                Component s2 = findChildByName(mc.popup, "AstCascader$CascaderRow", 4);
                clickRow(s2);
                AwaitUtil.edtAwait(() -> !mc.isOpen() && mc.getSelectedPath().size() == 3, 3000, "single cascader leaf selected and closed");
                assert !mc.isOpen() : "单选叶点击后弹层关闭";
                assert mc.getSelectedPath().size() == 3 : "单选路径回归, got " + mc.getSelectedPath();
                assert "广东 / 广州 / 天河区".equals(mc.getFormValue())
                        : "单选 getFormValue 回归, got " + mc.getFormValue();
                mc.hideCascader();
            } catch (Throwable t) { merr[0] = t; }
            finally {
                if (mcFrame[0] != null) mcFrame[0].dispose();
            }
        }}); } catch (Throwable t) { merr[0] = t; }
        if (merr[0] != null) throw new RuntimeException(merr[0]);
        // pill 白字 / 勾选框边界墨 双主题对比度
        String savedMcTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                // 2026-11-28 裁定修订：pill 底 = 主色原色（白字豁免），等值断言防派生回潮
                assert mc.selectedBg().getRGB() == mc.theme().getPrimary().getRGB()
                        : tn + " Cascader pill 底应为主色原色（提亮裁定）, got " + mc.selectedBg();
                assertContrast(mc.checkboxInk(), theme().getFillBlank(),
                        tn + " Cascader 勾选框边界墨 on fillBlank", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMcTheme);
        }
        assert savedMcTheme.equals(theme().getName()) : "Cascader 多选分支后主题现场应恢复";

        // ===== W3-3b 弹层键盘：↑↓ 移动 / → 展开 / ← 回级 / Enter 选定（单值）/ 关闭装卸 =====
        // W3-3b fixture：浙江（宁波/杭州，宁波为叶）/ 广东（广州（天河区））——三层树
        final Option zj = new Option("浙江");
        zj.addChild(new Option("宁波"));
        final Option hz = new Option("杭州"); hz.addChild(new Option("西湖区")); zj.addChild(hz);
        final Option gd2 = new Option("广东");
        final Option gz2 = new Option("广州"); gz2.addChild(new Option("天河区")); gd2.addChild(gz2);
        final AstCascader kc = new AstCascader(java.util.Arrays.asList(zj, gd2), 3);
        final java.util.List<java.util.List<String>> kbPaths =
                java.util.Collections.synchronizedList(new ArrayList<java.util.List<String>>());
        kc.setSelectionListener(new java.util.function.Consumer<List<String>>() {
            /** 收集路径。 */
            public void accept(List<String> path) { kbPaths.add(new ArrayList<String>(path)); }
        });
        final Throwable[] kbErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Cascader kbd SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(kc); jf.validate();
                        kc.showCascader();
                        assert kc.isOpen();
                        assert java.util.Arrays.equals(kc.getKeyboardActive(), new int[]{0, 0}) : "游标初始 {0,0}";
                        javax.swing.InputMap kim = kc.getInputMap(WHEN_IN_FOCUSED_WINDOW);
                        assert kim.get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0)) != null
                                : "弹层开：↑ 绑定就位";
                        kc.getActionMap().get("csc-down").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-down"));
                        assert java.util.Arrays.equals(kc.getKeyboardActive(), new int[]{0, 1}) : "↓ 移动到行 1";
                        kc.getActionMap().get("csc-up").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-up"));
                        assert java.util.Arrays.equals(kc.getKeyboardActive(), new int[]{0, 0}) : "↑ 回行 0（clamp 不环绕）";
                        // → 展开根级行 0（浙江 有子）→ 列 1 出现，游标 {1,0}
                        kc.getActionMap().get("csc-right").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-right"));
                        assert java.util.Arrays.equals(kc.getKeyboardActive(), new int[]{1, 0}) : "→ 展开进列 1";
                        assert kc.columns.size() == 2 : "展开后应有两列";
                        // 列 1 行 0 = 宁波（叶）→ Enter → 单值完成收起 + 路径回调
                        kc.getActionMap().get("csc-enter").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-enter"));
                        assert !kc.isOpen() : "叶级 Enter 应收起（单值）";
                        assert kbPaths.size() == 1 && kbPaths.get(0).size() == 2
                                && "浙江".equals(kbPaths.get(0).get(0)) && "宁波".equals(kbPaths.get(0).get(1))
                                : "Enter 走既有路径回调, got " + kbPaths;
                        assert kc.getKeyboardActive() == null : "关闭清游标";
                        assert kim.get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0)) == null
                                : "弹层关：绑定应摘除";
                        // ← 回级：重开 → 展开 → 回级游标回位
                        kc.showCascader();
                        kc.getActionMap().get("csc-right").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-right"));
                        kc.getActionMap().get("csc-left").actionPerformed(new java.awt.event.ActionEvent(kc, 0, "csc-left"));
                        assert java.util.Arrays.equals(kc.getKeyboardActive(), new int[]{0, 0}) : "← 回级 0 且游标回位";
                    } finally { jf.dispose(); }
                } catch (Throwable t) { kbErr[0] = t; }
            }});
        } catch (Throwable t) { kbErr[0] = t; }
        if (kbErr[0] != null) throw new RuntimeException(kbErr[0]);

        // ===== 批次A清理① 1.2：列变少键盘游标钳制——弹层开着程序回填/清空后列数可能少于当前
        // 激活列（kbdLevel 悬空），方向键 columns.get(kbdLevel) 越界（现状 IOOBE）。钳制后
        // 游标 ∈ 合法域（kbdLevel ∈ [0, columns-1]；未激活 -1 不动）=====
        final AstCascader c12 = new AstCascader(java.util.Arrays.asList(zj, gd2), 3);
        final Throwable[] a12Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Cascader clamp SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(c12); jf.validate();
                        c12.showCascader();
                        // 浙江 →（列 1）↓ 杭州 →（列 2）：三层展开 3 列、游标 {2,0}
                        c12.getActionMap().get("csc-right").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-right"));
                        c12.getActionMap().get("csc-down").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-down"));
                        c12.getActionMap().get("csc-right").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-right"));
                        assert c12.columns.size() == 3 : "1.2 前置：三层展开 3 列";
                        assert java.util.Arrays.equals(c12.getKeyboardActive(), new int[]{2, 0}) : "1.2 前置：游标 {2,0}";
                        // 回填单列路径（弹层开着——程序回填场景）：列缩为 2，原 level 2 悬空
                        assert c12.setSelectedPath(java.util.Arrays.asList("浙江")) : "1.2 回填命中";
                        assert c12.columns.size() == 2 : "1.2 回填后列变少（根 + 浙江子列）";
                        // 方向键不抛且游标 ∈ 合法域（现状：columns.get(2) IOOBE）
                        c12.getActionMap().get("csc-down").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-down"));
                        int[] cur = c12.getKeyboardActive();
                        assert cur != null && cur[0] >= 0 && cur[0] < c12.columns.size()
                                && cur[1] >= 0 && cur[1] < c12.columns.get(cur[0]).optionCount()
                                : "1.2 ↓ 后游标合法, got " + java.util.Arrays.toString(cur);
                        c12.getActionMap().get("csc-up").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-up"));
                        c12.getActionMap().get("csc-left").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-left"));
                        cur = c12.getKeyboardActive();
                        assert cur != null && cur[0] >= 0 && cur[0] < c12.columns.size()
                                : "1.2 ← 回级后游标合法, got " + java.util.Arrays.toString(cur);
                        // 清空 → 单列（根列）：↓/← 均不抛、游标钳 0 级行合法
                        c12.clear();
                        assert c12.columns.size() == 1 : "1.2 clear 后单列";
                        c12.getActionMap().get("csc-down").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-down"));
                        c12.getActionMap().get("csc-left").actionPerformed(new java.awt.event.ActionEvent(c12, 0, "csc-left"));
                        cur = c12.getKeyboardActive();
                        assert cur != null && cur[0] == 0 && cur[1] >= 0
                                && cur[1] < c12.columns.get(0).optionCount()
                                : "1.2 clear 后游标钳 0 级行合法, got " + java.util.Arrays.toString(cur);
                        c12.hideCascader();
                        assert c12.getKeyboardActive() == null : "1.2 关闭清游标";
                    } finally { jf.dispose(); }
                } catch (Throwable t) { a12Err[0] = t; }
            }});
        } catch (Throwable t) { a12Err[0] = t; }
        if (a12Err[0] != null) throw new RuntimeException(a12Err[0]);

        // ===== A2：禁用四路（setEnabled 真正生效）=====
        // ①程序开合被拦 ②值设置照常（表单只读回填场景；此处用 clear，setFormValue/setSelectedPath
        // 禁用照常断言由尾部 A2 T3 回填块覆盖）
        AstCascader cA2 = new AstCascader(Arrays.asList(new Option("x")), 1);
        cA2.setEnabled(false);
        cA2.showCascader();
        assert !cA2.isOpen() : "禁用下 showCascader 不应打开";
        cA2.toggle();
        assert !cA2.isOpen() : "禁用下 toggle 不应打开";
        cA2.clear();
        assert cA2.getFormValue().isEmpty() : "禁用下 clear 应照常（值设置不受禁用影响）";
        cA2.setEnabled(true);

        // ③开着弹层时禁用→自动收起 ④触发框点击被拦（EDT 可见窗，复用本文件弹层用例范式；
        // 触发框 = 内层 TriggerField，mousePressed→toggle 路径）
        final AstCascader cA2e = new AstCascader(Arrays.asList(new Option("x")), 1);
        final Throwable[] a2Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Cascader A2 SC"); jf.setSize(700, 500); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(cA2e); jf.validate();
                        cA2e.showCascader();
                        assert cA2e.isOpen() : "前提：弹层开着";
                        cA2e.setEnabled(false);
                        assert !cA2e.isOpen() : "禁用应立即收起开着的弹层";
                        assert !cA2e.invoker.isEnabled() : "禁用应级联触发框（Swing setEnabled 不传染子组件）";
                        cA2e.invoker.dispatchEvent(new MouseEvent(cA2e.invoker, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 10, 10, 1, false, MouseEvent.BUTTON1));
                        assert !cA2e.isOpen() : "禁用下触发框 MOUSE_PRESSED 不应打开弹层";
                        // 对照：恢复启用后同路径点击应可正常打开（防过度拦截）
                        cA2e.setEnabled(true);
                        cA2e.invoker.dispatchEvent(new MouseEvent(cA2e.invoker, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 10, 10, 1, false, MouseEvent.BUTTON1));
                        assert cA2e.isOpen() : "恢复启用后 MOUSE_PRESSED 应可正常打开";
                        cA2e.hideCascader();
                        assert !cA2e.isOpen();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { a2Err[0] = t; }
            }});
        } catch (Throwable t) { a2Err[0] = t; }
        if (a2Err[0] != null) throw new RuntimeException(a2Err[0]);

        // ===== A2 T3：回填九断言（选项树复用上方三级树 roots：广东/广州/天河区…）=====
        AstCascader rc = new AstCascader(roots, 3);
        java.util.List<String> p1 = java.util.Arrays.asList("广东", "广州", "天河区");
        assert rc.setSelectedPath(p1) : "单选命中";
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "命中后 getFormValue";
        assert !rc.setSelectedPath(java.util.Arrays.asList("广东", "不存在")) : "未命中返回 false";
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "未命中状态不变";
        // 模式 IAE ×2
        AstCascader mc3 = new AstCascader(roots, 3);
        mc3.setMultiple(true);
        boolean t3Iae1 = false;
        try { mc3.setSelectedPath(p1); } catch (IllegalArgumentException e) { t3Iae1 = true; }
        assert t3Iae1 : "多选模式下 setSelectedPath 应 IAE";
        boolean t3Iae2 = false;
        try { rc.setSelectedPaths(java.util.Arrays.asList(p1)); } catch (IllegalArgumentException e) { t3Iae2 = true; }
        assert t3Iae2 : "单选模式下 setSelectedPaths 应 IAE";
        // setFormValue 替换语义（单选）：命中回填 / 全未命中→空 / 空串与 null 清空
        rc.setFormValue("广东 / 广州 / 越秀区");
        assert "广东 / 广州 / 越秀区".equals(rc.getFormValue()) : "setFormValue 回填替换, got " + rc.getFormValue();
        rc.setFormValue("无效 / 路径");
        assert rc.getFormValue().isEmpty() : "全未命中→空（替换语义）";
        rc.setFormValue("广东 / 广州 / 天河区");
        rc.setFormValue("");
        assert rc.getFormValue().isEmpty() : "空串清空";
        rc.setFormValue(null);
        assert rc.getFormValue().isEmpty() : "null 清空";
        // 往返恒等 ×2：单选
        rc.setFormValue("广东 / 广州 / 天河区");
        rc.setFormValue(rc.getFormValue());
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "单选往返恒等";
        // 多选全中 + 往返恒等
        java.util.List<java.util.List<String>> twoPaths = java.util.Arrays.asList(
                java.util.Arrays.asList("广东", "广州", "天河区"),
                java.util.Arrays.asList("广东", "深圳", "南山区"));
        assert mc3.setSelectedPaths(twoPaths) : "多选全中";
        assert "广东/广州/天河区,广东/深圳/南山区".equals(mc3.getFormValue())
                : "多选 getFormValue, got " + mc3.getFormValue();
        mc3.setFormValue(mc3.getFormValue());
        assert "广东/广州/天河区,广东/深圳/南山区".equals(mc3.getFormValue()) : "多选往返恒等";
        // 多选部分命中：两条中一条有效→true 且仅命中那条在选
        assert mc3.setSelectedPaths(java.util.Arrays.asList(
                java.util.Arrays.asList("广东", "广州", "越秀区"),
                java.util.Arrays.asList("无效", "路径"))) : "多选部分命中→true";
        assert mc3.getSelectedPaths().size() == 1
                && "广东".equals(mc3.getSelectedPaths().get(0).get(0))
                && "越秀区".equals(mc3.getSelectedPaths().get(0).get(2))
                : "部分命中仅命中那条在选, got " + mc3.getSelectedPaths();
        // 多选全不中：替换语义→空
        assert !mc3.setSelectedPaths(java.util.Arrays.asList(
                java.util.Arrays.asList("无效", "路径"),
                java.util.Arrays.asList("广东", "不存在"))) : "多选全不中→false";
        assert mc3.getFormValue().isEmpty() && mc3.getSelectedPaths().isEmpty() : "全不中替换语义→空";
        // 内层 null 路径：按未命中忽略（与 matchPath「null 元素算没命中」同口径）——不抛、其余照常命中、刷新链执行
        boolean t3NullThrew = false, t3NullHit = false;
        try { t3NullHit = mc3.setSelectedPaths(java.util.Arrays.asList(p1, null)); }
        catch (RuntimeException e) { t3NullThrew = true; }
        assert !t3NullThrew : "setSelectedPaths 内层 null 路径不应抛";
        assert t3NullHit && mc3.getSelectedPaths().size() == 1 && "天河区".equals(mc3.getSelectedPaths().get(0).get(2))
                : "内层 null 路径忽略、p1 照常命中, got " + mc3.getSelectedPaths();
        assert "天河区".equals(mc3.invoker.getAccessibleContext().getAccessibleName())
                : "内层 null 路径后刷新链应执行（AccessibleName 同步）, got "
                  + mc3.invoker.getAccessibleContext().getAccessibleName();
        // 程序写值不广播 selectionListener（与 setDate/clear 家族口径一致）——单/多选挂同一监听器，
        // 四路（单选 setFormValue/setSelectedPath、多选 setSelectedPaths/setFormValue）逐一断言；
        // 每路均为真实值变化（非同值空写），防断言空转
        final List<String> t3Heard = new ArrayList<String>();
        java.util.function.Consumer<List<String>> t3L = new java.util.function.Consumer<List<String>>() {
            /** 收听。 */
            public void accept(List<String> p) { t3Heard.addAll(p); }
        };
        rc.setSelectionListener(t3L);
        mc3.setSelectionListener(t3L);
        rc.setFormValue("广东 / 广州 / 越秀区");
        assert "广东 / 广州 / 越秀区".equals(rc.getFormValue()) : "前提：单选 setFormValue 确有变化";
        assert t3Heard.isEmpty() : "单选 setFormValue 不应广播, heard=" + t3Heard;
        rc.setSelectedPath(p1);
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "前提：单选 setSelectedPath 确有变化";
        assert t3Heard.isEmpty() : "单选 setSelectedPath 不应广播, heard=" + t3Heard;
        assert mc3.setSelectedPaths(twoPaths) && mc3.getSelectedPaths().size() == 2 : "前提：多选 setSelectedPaths 确有变化";
        assert t3Heard.isEmpty() : "多选 setSelectedPaths 不应广播, heard=" + t3Heard;
        mc3.setFormValue("广东/广州/越秀区");
        assert "广东/广州/越秀区".equals(mc3.getFormValue()) : "前提：多选 setFormValue 确有变化, got " + mc3.getFormValue();
        assert t3Heard.isEmpty() : "多选 setFormValue 不应广播, heard=" + t3Heard;
        // AstForm 联动：禁用字段下回填照常 + 弹层打不开（T1 门）
        AstForm a2Form = new AstForm();
        AstCascader fc = new AstCascader(roots, 3);
        a2Form.addField("地区", fc);
        a2Form.setFieldEnabled("地区", false);
        fc.setFormValue("广东 / 广州 / 天河区");
        assert "广东 / 广州 / 天河区".equals(fc.getFormValue()) : "禁用字段 setFormValue 回填照常";
        fc.showCascader();
        assert !fc.isOpen() : "禁用字段 showCascader 不开（T1 门）";

        // ---- A5：监听器多播（selectionListener；样板同 AstInputNumber）----
        // 触发走用户路径：onColumnClick 合成（R9 裁定——CascaderRow mousePressed 的同一入口）；
        // 程序路径（setSelectedPath/setFormValue）不广播，见尾部 R9 回归断言
        {
            final Option a5a = new Option("甲");
            final Option a5b = new Option("乙");
            final AstCascader a5cs = new AstCascader(java.util.Arrays.asList(a5a, a5b), 1);
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            // 可变负载独立性探针：l1 收到即清空自己的表（交叉篡改靶），l2 的表须不受影响
            java.util.function.Consumer<List<String>> a5l1 = new java.util.function.Consumer<List<String>>() {
                /** 收听并篡改。 */
                public void accept(List<String> p) { a5order.add("一:" + p.size() + ":" + p.get(0)); p.clear(); }
            };
            java.util.function.Consumer<List<String>> a5l2 = new java.util.function.Consumer<List<String>>() {
                /** 收听。 */
                public void accept(List<String> p) { a5order.add("二:" + p.size() + ":" + p.get(0)); }
            };
            a5cs.addSelectionListener(a5l1);
            a5cs.addSelectionListener(a5l2);
            // ① 双监听按注册序都触发 + 每监听器独立负载（共享同一表则 l2 收到空表）
            a5cs.onColumnClick(0, a5a);
            assert a5order.equals(java.util.Arrays.asList("一:1:甲", "二:1:甲"))
                    : "① 双监听注册序+独立负载: " + a5order;
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            a5order.clear();
            a5cs.removeSelectionListener(a5l1);
            a5cs.removeSelectionListener(a5l1);
            a5cs.removeSelectionListener(null);
            a5cs.removeSelectionListener(p -> {});
            a5cs.onColumnClick(0, a5b);
            assert a5order.equals(java.util.Arrays.asList("二:1:乙")) : "③ remove 幂等后仅 l2: " + a5order;
            // ④ add(null) IAE
            boolean a5Threw = false;
            try { a5cs.addSelectionListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
            assert a5Threw : "④ addSelectionListener(null) 应抛 IAE";
            // ⑤ 旧 setter 回归：legacy 槽先/多播后（null IAE 已于文首断言）
            a5order.clear();
            a5cs.setSelectionListener(new java.util.function.Consumer<List<String>>() {
                /** 收听。 */
                public void accept(List<String> p) { a5order.add("旧:" + p.size() + ":" + p.get(0)); }
            });
            a5cs.onColumnClick(0, a5a);
            assert a5order.equals(java.util.Arrays.asList("旧:1:甲", "二:1:甲"))
                    : "⑤ legacy 先/多播后: " + a5order;
            // R9 回归：程序路径不广播（setSelectedPath 真值变化 甲→乙，legacy/多播均静默）
            a5order.clear();
            a5cs.setSelectedPath(java.util.Arrays.asList("乙"));
            assert "乙".equals(a5cs.getFormValue()) : "R9 前提：程序写值确有变化";
            assert a5order.isEmpty() : "R9 程序路径 setSelectedPath 不应广播: " + a5order;
            // 评审补钉：多选叶勾选分支（偏差②重构处——每监听器独立 new ArrayList）多播覆盖 +
            // 交叉篡改独立性；此前 ①-⑤/R9 全跑单选分支，多选分支未经多播注册执行
            a5cs.setMultiple(true);   // 切换清空单选选中（乙）；勾选集空
            a5order.clear();
            java.util.function.Consumer<List<String>> a5m1 = new java.util.function.Consumer<List<String>>() {
                /** 收听并篡改。 */
                public void accept(List<String> p) { a5order.add("m一:" + p.size() + ":" + p.get(0)); p.clear(); }
            };
            java.util.function.Consumer<List<String>> a5m2 = new java.util.function.Consumer<List<String>>() {
                /** 收听。 */
                public void accept(List<String> p) { a5order.add("m二:" + p.size() + ":" + p.get(0)); }
            };
            a5cs.addSelectionListener(a5m1);
            a5cs.addSelectionListener(a5m2);
            a5cs.onColumnClick(0, a5a);   // 多选叶勾选（nowChecked=true 才 fire；再点同叶为取消不 fire）
            assert a5order.equals(java.util.Arrays.asList(
                    "旧:1:甲", "二:1:甲", "m一:1:甲", "m二:1:甲"))
                    : "多选勾选：legacy 先/多播注册序 + 每监听器独立负载（m一 clear 不得影响 m二）: " + a5order;
        }

        // ===== W12-T3：Option.value 值通道 / getSelectedValues / getCheckedOptions / Option.setDisabled
        //      / setOptions+空构造放开（异步模式） / setCheckStrictly（任意级可选父子不联动）=====
        {
            // 值树：广东(prov-gd) → 广州(city-gz) → [天河区(th)/越秀区(yx)]；上海(value null) → 浦东新区(value null)
            final Option vGd = new Option("广东", "prov-gd");
            final Option vGz = new Option("广州", "city-gz");
            final Option vTh = new Option("天河区", "th");
            final Option vYx = new Option("越秀区", "yx");
            vGz.addChild(vTh); vGz.addChild(vYx); vGd.addChild(vGz);
            final Option vSh = new Option("上海", null);      // value null = 值即 label（javadoc 写死口径）
            final Option vPd = new Option("浦东新区", null);  // null 值叶：通道回落 label
            vSh.addChild(vPd);
            final List<Option> vRoots = new ArrayList<Option>();
            vRoots.add(vGd); vRoots.add(vSh);

            // --- 值钉（面板勾选路径）：叶勾选 → getSelectedValues 回 value 集 / getCheckedOptions 回同实例对象 ---
            AstCascader vc = new AstCascader(vRoots, 3);
            vc.setMultiple(true);
            vc.onColumnClick(0, vGd);
            vc.onColumnClick(1, vGz);
            vc.onColumnClick(2, vTh);
            vc.onColumnClick(2, vYx);
            assert vc.getSelectedValues().equals(java.util.Arrays.asList("th", "yx"))
                    : "W12-T3 叶勾选值通道应回 value 集, got " + vc.getSelectedValues();
            List<Option> cos = vc.getCheckedOptions();
            assert cos.size() == 2 && cos.get(0) == vTh && cos.get(1) == vYx
                    : "W12-T3 对象通道应回同实例 Option, got " + cos;
            // null 值叶：通道回落 label
            vc.onColumnClick(0, vSh);
            vc.onColumnClick(1, vPd);
            assert vc.getSelectedValues().equals(java.util.Arrays.asList("th", "yx", "浦东新区"))
                    : "null 值应回落 label, got " + vc.getSelectedValues();

            // --- 值钉（回显路径）：setSelectedPath 单选 → 值/对象同源 ---
            AstCascader vs = new AstCascader(vRoots, 3);
            assert vs.setSelectedPath(java.util.Arrays.asList("广东", "广州", "越秀区")) : "单选回显命中";
            assert vs.getSelectedValues().equals(java.util.Collections.singletonList("yx"))
                    : "单选值通道, got " + vs.getSelectedValues();
            assert vs.getCheckedOptions().size() == 1 && vs.getCheckedOptions().get(0) == vYx
                    : "单选对象通道应回同实例";

            // --- setOptions(null) IAE ---
            AstCascader ec3 = new AstCascader(new ArrayList<Option>(), 3);
            boolean optNull = false;
            try { ec3.setOptions(null); } catch (IllegalArgumentException e) { optNull = true; }
            assert optNull : "setOptions(null) 应 IAE";
            // setOptions 应清空旧选中（旧树引用失效——值/标签通道不得残留）
            AstCascader ec4 = new AstCascader(java.util.Arrays.asList(new Option("x", "xv")), 1);
            ec4.setSelectedPath(java.util.Arrays.asList("x"));
            ec4.setOptions(java.util.Arrays.asList(new Option("y", "yv")));
            assert ec4.getSelectedValues().isEmpty() && ec4.getSelectedPath().isEmpty()
                    : "setOptions 应清空旧选中（旧引用失效）";

            // --- strictly 钉（面板勾选/回显路径）：true 时父级可选且不联动子级 ---
            AstCascader sc3 = new AstCascader(vRoots, 3);
            sc3.setMultiple(true);
            assert !sc3.isCheckStrictly() : "默认非严格";
            sc3.setCheckStrictly(true);
            assert sc3.isCheckStrictly() : "开关回读";
            sc3.onColumnClick(0, vGd);   // strictly：根父级点击 = 勾选 + 展开列
            assert sc3.getCheckedOptions().size() == 1 && sc3.getCheckedOptions().get(0) == vGd
                    : "strictly 根父级点击应勾选, got " + sc3.getCheckedOptions();
            assert sc3.columns.size() == 2
                    : "strictly 父级点击应仍展开导航（应到 2 列）, got " + sc3.columns.size();
            sc3.onColumnClick(1, vGz);   // strictly：二级父级点击 = 勾选 + 展开列（非严格下父级仅导航）
            assert sc3.columns.size() == 3
                    : "strictly 二级父级点击应仍展开导航（应到 3 列）, got " + sc3.columns.size();
            assert sc3.getCheckedOptions().size() == 2 && sc3.getCheckedOptions().get(0) == vGd
                    && sc3.getCheckedOptions().get(1) == vGz
                    : "strictly 父级应可勾选（逐级累积）, got " + sc3.getCheckedOptions();
            assert sc3.getSelectedValues().equals(java.util.Arrays.asList("prov-gd", "city-gz"))
                    : "strictly 父级值通道, got " + sc3.getSelectedValues();
            List<List<String>> sp = sc3.getSelectedPaths();
            assert sp.size() == 2 && sp.get(0).size() == 1 && sp.get(1).size() == 2
                    && "广州".equals(sp.get(1).get(1))
                    : "strictly 父级路径应入 getSelectedPaths（先序）, got " + sp;
            assert !sc3.getCheckedOptions().contains(vTh) && !sc3.getCheckedOptions().contains(vYx)
                    : "勾选父级不得联动子级";
            sc3.onColumnClick(2, vTh);   // 子级独立勾选（父子互不联动）
            assert sc3.getCheckedOptions().size() == 3 && sc3.getCheckedOptions().get(2) == vTh
                    : "父子应各自独立勾选, got " + sc3.getCheckedOptions();
            sc3.onColumnClick(0, vSh);   // null 值父级勾选 → label 回落
            assert sc3.getSelectedValues().equals(java.util.Arrays.asList("prov-gd", "city-gz", "th", "上海"))
                    : "strictly null 值父级应回落 label, got " + sc3.getSelectedValues();

            // strictly（回显路径）：父级路径接受
            AstCascader sc4 = new AstCascader(vRoots, 3);
            sc4.setMultiple(true);
            sc4.setCheckStrictly(true);
            assert sc4.setSelectedPaths(java.util.Arrays.asList(
                    java.util.Arrays.asList("广东", "广州"),
                    java.util.Arrays.asList("广东", "广州", "天河区"))) : "strictly 回显父级+叶均命中";
            assert sc4.getCheckedOptions().size() == 2 && sc4.getCheckedOptions().get(0) == vGz
                    && sc4.getCheckedOptions().get(1) == vTh
                    : "strictly 回显父级对象应入列, got " + sc4.getCheckedOptions();
            assert "广东/广州,广东/广州/天河区".equals(sc4.getFormValue())
                    : "strictly 多选 getFormValue 应含父级路径, got " + sc4.getFormValue();
            // 非 strictly 回显父级路径仍按叶级口径忽略（原口径回归）
            AstCascader sc5 = new AstCascader(vRoots, 3);
            sc5.setMultiple(true);
            assert !sc5.setSelectedPaths(java.util.Arrays.asList(java.util.Arrays.asList("广东", "广州")))
                    : "非严格父级路径仍应忽略";
            assert sc5.getCheckedOptions().isEmpty() : "非严格父级回显不入勾选集";
            // 切回非严格：父级勾选残留清理（勾选集不变量——非严格全为叶级）
            sc4.setCheckStrictly(false);
            assert sc4.getCheckedOptions().size() == 1 && sc4.getCheckedOptions().get(0) == vTh
                    : "关闭 strictly 应清理父级勾选残留（叶保留）, got " + sc4.getCheckedOptions();

            // --- 真窗块：禁用钉（dispatchEvent 直派点击）+ strictly 键盘路径 + 空构造异步模式行为钉 ---
            final Throwable[] w3Err = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Cascader W12T3 SC"); jf.setSize(800, 600); jf.setVisible(true);
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    try {
                    // --- 禁用钉：setDisabled 项不可选不高亮——dispatchEvent 直派点击 ---
                    Option dGd = new Option("粤", "D0");
                    Option dCity = new Option("穗", "D1");
                    Option dDis = new Option("禁", "D2");
                    dCity.addChild(dDis); dGd.addChild(dCity);
                    AstCascader dc3 = new AstCascader(java.util.Arrays.asList(dGd), 3);
                    dc3.setMultiple(true);
                    dDis.setDisabled(true);
                    assert dDis.isDisabled() : "isDisabled 回读";
                    cp.add(dc3); jf.validate();
                    dc3.showCascader();
                    JLayeredPane lp3 = jf.getLayeredPane();
                    AnimatedPopup dp3 = null;
                    for (int i = 0; i < lp3.getComponentCount(); i++)
                        if (lp3.getComponent(i) instanceof AnimatedPopup) { dp3 = (AnimatedPopup) lp3.getComponent(i); break; }
                    assert dp3 != null : "禁用钉前置：popup found";
                    Component drow0 = findChildByName(dp3, "AstCascader$CascaderRow", 0);
                    clickRow(drow0);
                    AwaitUtil.edtAwait(() -> dc3.columns.size() == 2, 3000, "禁用钉导航列 2");
                    Component drow1 = findChildByName(dp3, "AstCascader$CascaderRow", 1);
                    clickRow(drow1);
                    AwaitUtil.edtAwait(() -> dc3.columns.size() == 3, 3000, "禁用钉导航列 3");
                    Component drow2 = findChildByName(dp3, "AstCascader$CascaderRow", 2);
                    assert drow2 != null : "禁用行应在列 3";
                    clickRow(drow2);   // dispatchEvent 直派点击禁用行
                    assert dc3.getCheckedOptions().isEmpty() && dc3.getSelectedValues().isEmpty()
                            : "禁用项点击不得勾选, got " + dc3.getCheckedOptions();
                    assert dc3.getSelectedPath().isEmpty()
                            : "禁用项点击不得导航（无选中高亮态）, got " + dc3.getSelectedPath();
                    // 不高亮：hover 不启动 + 行底保持 fillBlank
                    drow2.dispatchEvent(new MouseEvent(drow2, MouseEvent.MOUSE_ENTERED,
                            System.currentTimeMillis(), 0, 10, 10, 0, false));
                    try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                    CascaderRow dRowCast = (CascaderRow) drow2;
                    assert dRowCast.hoverAnimProgress() == 0f
                            : "禁用行 hover 不得启动（不高亮）, got " + dRowCast.hoverAnimProgress();
                    java.awt.image.BufferedImage dimg2 = new java.awt.image.BufferedImage(
                            COL_W, ROW_H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dg2 = dimg2.createGraphics();
                    try { drow2.paint(dg2); } finally { dg2.dispose(); }
                    int dpx = dimg2.getRGB(5, ROW_H / 2) & 0xFFFFFF;
                    assert dpx == (theme().getFillBlank().getRGB() & 0xFFFFFF)
                            : "禁用行底应为 fillBlank（无选中/无 hover 淡染）, px=" + Integer.toHexString(dpx);
                    dc3.hideCascader();

                    // --- strictly（键盘路径）：Enter 父级 = 勾选 + 展开进列 ---
                    AstCascader skc = new AstCascader(vRoots, 3);
                    skc.setMultiple(true);
                    skc.setCheckStrictly(true);
                    cp.add(skc); jf.validate();
                    skc.showCascader();
                    assert java.util.Arrays.equals(skc.getKeyboardActive(), new int[]{0, 0}) : "游标 {0,0}";
                    skc.getActionMap().get("csc-enter").actionPerformed(new java.awt.event.ActionEvent(skc, 0, "csc-enter"));
                    assert java.util.Arrays.equals(skc.getKeyboardActive(), new int[]{1, 0})
                            : "Enter 父级应展开进列 1（光标前跳）, got " + java.util.Arrays.toString(skc.getKeyboardActive());
                    assert skc.getCheckedOptions().size() == 1 && skc.getCheckedOptions().get(0) == vGd
                            : "键盘 Enter 父级应勾选, got " + skc.getCheckedOptions();
                    skc.getActionMap().get("csc-enter").actionPerformed(new java.awt.event.ActionEvent(skc, 0, "csc-enter"));
                    assert skc.getCheckedOptions().size() == 2 && skc.getCheckedOptions().get(1) == vGz
                            : "键盘 Enter 二级父级应勾选, got " + skc.getCheckedOptions();
                    assert skc.getKeyboardActive()[0] == 2 : "二级父级 Enter 应进列 2";
                    skc.hideCascader();

                    // --- 空构造钉（异步模式）：空面板可开 → setOptions 灌入 → 可用 ---
                    AstCascader ec = new AstCascader(new ArrayList<Option>(), 3);
                    cp.add(ec); jf.validate();
                    ec.showCascader();
                    assert ec.isOpen() : "空构造（异步模式）弹层应可开";
                    assert ec.columns.size() == 1 && ec.columns.get(0).optionCount() == 0
                            : "空面板应仅一列且零选项, got " + ec.columns.size()
                              + "列/" + (ec.columns.isEmpty() ? -1 : ec.columns.get(0).optionCount()) + "行";
                    ec.setOptions(new ArrayList<Option>(vRoots));
                    assert ec.columns.get(0).optionCount() == 2 : "setOptions 灌入应重装配根列";
                    Component erow = findChildByName(ec.popup, "AstCascader$CascaderRow", 0);
                    assert erow != null : "灌入后行组件应在";
                    clickRow(erow);
                    AwaitUtil.edtAwait(() -> ec.columns.size() == 2, 3000, "setOptions 后可导航列 2");
                    Component erow1 = findChildByName(ec.popup, "AstCascader$CascaderRow", 2);   // col0 两行（广东/上海）之后 = 广州
                    clickRow(erow1);
                    AwaitUtil.edtAwait(() -> ec.columns.size() == 3, 3000, "setOptions 后三级展开");
                    Component erow2 = findChildByName(ec.popup, "AstCascader$CascaderRow", 3);   // col0(2)+col1(1) 之后 = 天河区
                    clickRow(erow2);
                    AwaitUtil.edtAwait(() -> !ec.isOpen(), 3000, "setOptions 后可选定收起");
                    assert ec.getSelectedValues().equals(java.util.Collections.singletonList("th"))
                            : "setOptions 后选定值通道, got " + ec.getSelectedValues();
                    assert ec.getCheckedOptions().size() == 1 && ec.getCheckedOptions().get(0) == vTh
                            : "setOptions 后选定对象通道, got " + ec.getCheckedOptions();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { w3Err[0] = t; }
            }}); } catch (Throwable t) { w3Err[0] = t; }
            if (w3Err[0] != null) throw new RuntimeException(w3Err[0]);
        }

        System.out.println("AstCascader self-check OK");
    }

    /**
     * 按类名部分查找子组件。
     *
     * @param c        要搜索的容器
     * @param namePart 类名部分（用于匹配）
     * @param idx      返回第几个匹配的组件（0-based）
     * @return 匹配的组件，如果未找到则返回 null
     */
    private static Component findChildByName(Container c, String namePart, int idx) {
        if (c == null) return null;
        java.util.ArrayList<Component> out = new java.util.ArrayList<Component>();
        java.util.Queue<Container> q = new java.util.LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch.getClass().getName().contains(namePart)) out.add(ch);
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return idx < out.size() ? out.get(idx) : null;
    }

    /**
     * 模拟点击行组件。
     *
     * @param c 要点击的组件
     */
    private static void clickRow(Component c) {
        if (c == null) return;
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0, 10, 10, 0, false));
        try { Thread.sleep(20); } catch (Throwable ignore) {}
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 10, 10, 1, false));
        try { Thread.sleep(20); } catch (Throwable ignore) {}
    }

    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        new AstCascader(java.util.Arrays.asList(new Option("x")), 1).selfCheck();
    }
}
