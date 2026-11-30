package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstDatePicker;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstInput;
import org.swelement.ui.AstSelect;
import org.swelement.ui.FormValueProvider;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 声明式筛选条（组合层，场景后缀 <b>Bar</b>）：按 {@link FilterFieldSpec} 列表自动生成
 * 「标签 + 控件」行并附「查询 / 重置」按钮——表格+筛选场景（demo 手工拼装模式 1）的一行级收敛。
 * 可单独使用，也是 {@code AstCrudPage.setFilterFields} 的筛选槽实现。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstFilterBar bar = new AstFilterBar(
 *           new AstFilterBar.FilterFieldSpec("关键字", FilterFieldSpec.Type.TEXT),
 *           new AstFilterBar.FilterFieldSpec("状态", FilterFieldSpec.Type.SELECT)
 *                   .options(java.util.Arrays.asList("启用", "停用")),
 *           new AstFilterBar.FilterFieldSpec("日期", FilterFieldSpec.Type.DATE));
 *   bar.setOnQuery(() -&gt; reload(bar.collectParams()));
 *   bar.setOnParamsChanged(() -&gt; liveFilter(bar.collectParams()));
 * </pre></p>
 *
 * <p><b>控件装配与值类型</b>（{@link #collectParams} 返回「标签 → 当前值」，空值不含该键）：
 * <ul>
 *   <li>TEXT → {@link AstInput}，值 = 去空白后的 String（空白视为空）；</li>
 *   <li>SELECT → {@link AstSelect}（单选、未选即空），值 = 选中项 String；</li>
 *   <li>DATE → {@link AstDatePicker}，值 = {@link LocalDate}（未选即空）；</li>
 *   <li>NUMBER → {@link AstInput}（数字文本），值 = 可解析时 Double，否则原始 String
 *       （数字型参数供服务端查询直用；非数字输入不拦截——筛选宽松，强校验归表单）。</li>
 * </ul></p>
 *
 * <p><b>事件接线</b>：</p>
 * <ul>
 *   <li>{@link #setOnQuery}：查询按钮点击、TEXT/NUMBER 控件回车（A1 公开通道
 *       {@code AstInput.addActionListener}，FilterBar 输入未启用建议弹层）、
 *       {@link #reset()} 复位完成后触发；</li>
 *   <li>{@link #setOnParamsChanged}：TEXT/NUMBER 文本变化（A1 公开通道
 *       {@code AstInput.addChangeListener}，程序写值经 mutating 守卫抑制）、DATE 用户
 *       选值（{@code addDateChangeListener}，程序写值不触发）、<b>SELECT 选中变化</b>
 *       （批六 B2 通道 {@code AstSelect.addSelectionListener}——选择集实际变化时按值回调，
 *       同值重选不触发；程序写值同样通知，故 reset 的批量复位经内部 mutating 守卫抑制
 *       逐字段回调，仍只触发一次 onQuery 不触发 N 次 onParamsChanged）时触发。</li>
 * </ul>
 *
 * <p><b>默认值</b>：{@link FilterFieldSpec#defaultValue}（链式）在构造与 {@link #reset()}
 * 时写入控件；DATE 接受 LocalDate 或 yyyy-MM-dd 串、NUMBER 接受 Number 或数字串、
 * SELECT 默认值须在 options 内，违反即 {@link IllegalArgumentException}（构造期暴露，消息附标签与值）。</p>
 */
public class AstFilterBar extends AstContainerComponent {

    /**
     * 筛选字段规格：标签 + 控件类型 + 可选 SELECT 选项/默认值。setter 链式返回 this，
     * 便于声明式组装；规格在 {@link AstFilterBar} 构造时快照装配，构造后改规格不生效。
     */
    public static final class FilterFieldSpec {
        /** 控件类型：TEXT 文本 / SELECT 下拉单选 / DATE 日期 / NUMBER 数字文本。 */
        public enum Type { TEXT, SELECT, DATE, NUMBER }

        private final String label;
        private final Type type;
        private List<String> options;
        private Object defaultValue;

        /**
         * 创建筛选字段规格。
         *
         * @param label 字段标签（非 null，同时作为 collectParams 的键）
         * @param type  控件类型（非 null；SELECT 需经 {@link #options} 提供选项）
         * @throws IllegalArgumentException label 或 type 为 null
         */
        public FilterFieldSpec(String label, Type type) {
            if (label == null) throw new IllegalArgumentException("label must not be null");
            if (type == null) throw new IllegalArgumentException("type must not be null");
            this.label = label;
            this.type = type;
        }

        /**
         * 设置 SELECT 选项（标签即值；整体替换既有选项）。
         *
         * @param vals 选项列表（非 null、非空、不含 null 元素）
         * @return this（链式）
         * @throws IllegalArgumentException vals 为 null/空或含 null 元素
         */
        public FilterFieldSpec options(List<String> vals) {
            if (vals == null || vals.isEmpty()) throw new IllegalArgumentException("options must not be empty");
            for (String v : vals) if (v == null) throw new IllegalArgumentException("option must not be null");
            this.options = new ArrayList<String>(vals);
            return this;
        }

        /**
         * 设置默认值（构造与 reset 时写入控件；类型约束见类注释「默认值」段）。
         *
         * @param v 默认值（null = 无默认，控件空态）
         * @return this（链式）
         */
        public FilterFieldSpec defaultValue(Object v) {
            this.defaultValue = v;
            return this;
        }

        /** 字段标签（collectParams 的键）。 */
        public String getLabel() { return label; }
        /** 控件类型。 */
        public Type getType() { return type; }
        /** SELECT 选项（防御性拷贝；未设置为 null）。 */
        public List<String> getOptions() { return options == null ? null : new ArrayList<String>(options); }
        /** 默认值（未设置为 null）。 */
        public Object getDefaultValue() { return defaultValue; }
    }

    /** 单字段装配结果：控件 + 复位值（默认值经类型解析归一）。 */
    private static final class ControlBuilt {
        final Component control;
        final Object resetValue;
        ControlBuilt(Component control, Object resetValue) {
            this.control = control;
            this.resetValue = resetValue;
        }
    }

    // ==================== 状态 ====================

    /** 字段规格快照（构造序）。 */
    private final List<FilterFieldSpec> specs;
    /** 标签 → 控件（构造序）。 */
    private final Map<String, Component> controls = new LinkedHashMap<String, Component>();
    /** 标签 → 复位值（构造期解析归一后的默认值）。 */
    private final Map<String, Object> resetValues = new LinkedHashMap<String, Object>();
    /** 查询回调（查询按钮/回车/reset 后触发）。 */
    private Runnable onQuery;
    /** 值变化回调（TEXT/NUMBER 文本、DATE 用户选值、SELECT 选中变化触发——程序写值
     *  经 mutating 守卫抑制，见类注释「事件接线」）。 */
    private Runnable onParamsChanged;
    /** 程序写值守卫：构造应用默认值与 reset 期间抑制 onParamsChanged。 */
    private boolean mutating;
    /** 查询按钮（PRIMARY；自检/测试定位用字段，树内 DatePicker 另有内嵌按钮不可按类型 BFS）。 */
    private final AstButton queryButton;
    /** TEXT/NUMBER 接线监听强持（A1：AstInput 两通道弱引用持有，无名 lambda 随 GC 出表——
     *  FilterBar 常驻组件经两公开 setter 纯动态接线，回调链不落任何强引用字段，须钉死
     *  生命周期；SELECT/DATE 通道本就是强引用持有，无此问题）。 */
    private final List<Object> textWiredListeners = new ArrayList<Object>();
    /** 重置按钮（DEFAULT）。 */
    private final AstButton resetButton;

    // ==================== 构造与装配 ====================

    /**
     * 创建筛选条：按 specs 顺序生成「标签+控件」栅格（每行至多 4 字段，超出换行）+
     * 查询（PRIMARY）/重置（DEFAULT）按钮。
     *
     * @param specs 字段规格（可变参数；元素非 null；SELECT 须已 options）
     * @throws IllegalArgumentException specs 为 null、元素为 null、SELECT 缺 options、
     *                                  <b>标签重复</b>（附重复标签——标签是 collectParams
     *                                  的键与控件寻址键，重复会使首个控件被静默覆盖成死控件）、
     *                                  或默认值与类型不符（消息附标签与值）
     */
    public AstFilterBar(FilterFieldSpec... specs) {
        if (specs == null) throw new IllegalArgumentException("specs must not be null");
        this.specs = new ArrayList<FilterFieldSpec>();
        java.util.Set<String> seenLabels = new java.util.HashSet<String>();
        for (FilterFieldSpec s : specs) {
            if (s == null) throw new IllegalArgumentException("spec must not be null");
            if (!seenLabels.add(s.getLabel())) {
                throw new IllegalArgumentException("duplicate filter label: " + s.getLabel());
            }
            this.specs.add(s);
        }
        setLayout(new BorderLayout());
        setOpaque(false);

        // 标签统一宽度：取最宽标签（含全角冒号）度量，行内左对齐、随控件高垂直居中。
        // 2026-11-30 用户实测缺陷修复：原以「默认 LAF 字体」的 JLabel 度量，而实际标签用
        // fontBase（微软雅黑 14，更宽）——labelCell 比文字窄，FlowLayout 裁掉尾字（如
        // 「物料名称」的「称」被截半）。度量字体与渲染字体同源。
        int labelWidth = 0;
        for (FilterFieldSpec s : this.specs) {
            JLabel probe = new JLabel(s.getLabel() + "：");
            probe.setFont(theme().getFontBase());
            labelWidth = Math.max(labelWidth, probe.getPreferredSize().width);
        }
        if (!this.specs.isEmpty()) {
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstFilterBar label");
        }

        AstGrid grid = new AstGrid(Math.max(1, Math.min(this.specs.size(), 4)));
        for (FilterFieldSpec s : this.specs) {
            ControlBuilt built = createControl(s);
            controls.put(s.getLabel(), built.control);
            resetValues.put(s.getLabel(), built.resetValue);

            JLabel lbl = new JLabel(s.getLabel() + "：");
            lbl.setFont(theme().getFontBase());
            lbl.setForeground(theme().getTextRegular());
            JPanel labelCell = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            labelCell.setOpaque(false);
            labelCell.setPreferredSize(new Dimension(labelWidth, built.control.getPreferredSize().height));
            labelCell.add(lbl);

            JPanel unit = new JPanel(new BorderLayout(theme().getSpaceInline(), 0));
            unit.setOpaque(false);
            unit.add(labelCell, BorderLayout.WEST);
            unit.add(built.control, BorderLayout.CENTER);
            grid.add(unit);
        }

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, theme().getSpaceInline(), 0));
        buttons.setOpaque(false);
        buttons.setBorder(new EmptyBorder(0, theme().getSpaceMd(), 0, 0));
        AstButton queryBtn = new AstButton(AstMessages.get("filterbar.query"), AstButton.Type.PRIMARY, false);
        queryBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { fireQuery(); }
        });
        AstButton resetBtn = new AstButton(AstMessages.get("filterbar.reset"), AstButton.Type.DEFAULT, false);
        resetBtn.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { reset(); }
        });
        buttons.add(queryBtn);
        buttons.add(resetBtn);
        this.queryButton = queryBtn;
        this.resetButton = resetBtn;

        add(grid, BorderLayout.CENTER);
        add(buttons, BorderLayout.EAST);

        // 默认值落位（构造期 onParamsChanged 尚未注册；守卫为语义完备而设）
        applyDefaults();
    }

    /** 按规格创建控件并接线（值变化/回车查询），解析默认值为复位形态。 */
    private ControlBuilt createControl(FilterFieldSpec spec) {
        switch (spec.getType()) {
            case TEXT:
            case NUMBER: {
                AstInput in = new AstInput("");
                wireTextField(in);
                String resetText = "";
                if (spec.getDefaultValue() != null) {
                    resetText = spec.getType() == FilterFieldSpec.Type.NUMBER
                            ? normalizeNumberDefault(spec) : String.valueOf(spec.getDefaultValue());
                }
                return new ControlBuilt(in, resetText);
            }
            case SELECT: {
                if (spec.getOptions() == null || spec.getOptions().isEmpty()) {
                    throw new IllegalArgumentException("SELECT spec needs options: " + spec.getLabel());
                }
                AstSelect sel = new AstSelect(spec.getOptions().toArray(new String[0]));
                // 批六 B2 通道消费方：选中变化 → onParamsChanged（程序写值也通知——reset 的
                // 批量复位经 mutating 守卫抑制，见 onSelectTouched；同值重选 B2 自带不触发）
                sel.addSelectionListener(new AstSelect.SelectionListener() {
                    public void onSelectionChanged(String value, boolean selected) { onSelectTouched(); }
                });
                String resetSel = null;
                if (spec.getDefaultValue() != null) {
                    resetSel = String.valueOf(spec.getDefaultValue());
                    if (!spec.getOptions().contains(resetSel)) {
                        throw new IllegalArgumentException("SELECT defaultValue must be one of options: "
                                + spec.getLabel() + " = " + resetSel);
                    }
                }
                return new ControlBuilt(sel, resetSel);
            }
            case DATE: {
                AstDatePicker dp = new AstDatePicker();
                dp.setDateChangeListener(new java.util.function.Consumer<LocalDate>() {
                    public void accept(LocalDate d) { fireParamsChanged(); }
                });
                LocalDate resetDate = spec.getDefaultValue() == null ? null : normalizeDateDefault(spec);
                return new ControlBuilt(dp, resetDate);
            }
            default:
                throw new IllegalArgumentException("unknown filter type: " + spec.getType());
        }
    }

    /** TEXT/NUMBER 控件接线（A1：经 AstInput 公开通道——BFS 摸内层已废弃；
     *  两通道弱引用持有，lambda 经 textWiredListeners 强持防 GC 出表）。 */
    private void wireTextField(AstInput in) {
        java.util.function.Consumer<String> onChange = t -> onTextTouched();
        ActionListener onSubmit = e -> fireQuery();
        textWiredListeners.add(onChange);
        textWiredListeners.add(onSubmit);
        in.addChangeListener(onChange);
        in.addActionListener(onSubmit);
    }

    /** 文本变化统一入口：程序写值守卫（构造默认值/reset 不触发 onParamsChanged）。 */
    private void onTextTouched() {
        if (!mutating) fireParamsChanged();
    }

    /** SELECT 选中变化统一入口（批六 B2）：程序写值守卫同文本路——B2 对程序写值同样
     *  通知（clearSelection/setSelectedValue 均触发），reset 批量复位期间由 mutating 抑制
     *  逐字段 onParamsChanged（仍只 fire 一次 onQuery）。 */
    private void onSelectTouched() {
        if (!mutating) fireParamsChanged();
    }

    /** BFS 定位容器子树中首个文本组件（AstInput 内嵌 JTextField 才是文档/动作事件源）。 */
    private static JTextComponent findTextComponent(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JTextComponent) return (JTextComponent) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    // ==================== 默认值解析 ====================

    /** NUMBER 默认值归一为文本：Number → 干净数字串；String → 校验可解析（IAE 附值）。 */
    private static String normalizeNumberDefault(FilterFieldSpec spec) {
        Object v = spec.getDefaultValue();
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
                return String.valueOf((long) d);
            }
            return String.valueOf(d);
        }
        String s = String.valueOf(v);
        try {
            Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "NUMBER defaultValue must be numeric: " + spec.getLabel() + " = " + s);
        }
        return s;
    }

    /** DATE 默认值归一：LocalDate 原样；String 须 yyyy-MM-dd（IAE 附值）。 */
    private static LocalDate normalizeDateDefault(FilterFieldSpec spec) {
        Object v = spec.getDefaultValue();
        if (v instanceof LocalDate) return (LocalDate) v;
        if (v instanceof String) {
            try {
                return LocalDate.parse(((String) v).trim());
            } catch (Exception e) {
                throw new IllegalArgumentException(
                        "DATE defaultValue must be yyyy-MM-dd: " + spec.getLabel() + " = " + v);
            }
        }
        throw new IllegalArgumentException(
                "DATE defaultValue must be LocalDate or yyyy-MM-dd String: " + spec.getLabel() + " = " + v);
    }

    /** 按复位值批量写回控件（构造/reset 共用；mutating 守卫抑制逐字段变更事件）。 */
    private void applyDefaults() {
        mutating = true;
        try {
            for (FilterFieldSpec s : specs) {
                applyResetValue(s, resetValues.get(s.getLabel()));
            }
        } finally {
            mutating = false;
        }
    }

    private void applyResetValue(FilterFieldSpec s, Object v) {
        Component c = controls.get(s.getLabel());
        switch (s.getType()) {
            case TEXT:
            case NUMBER:
                ((AstInput) c).setText(v == null ? "" : (String) v);
                break;
            case SELECT:
                if (v == null) ((AstSelect) c).clearSelection();
                else ((AstSelect) c).setSelectedValue(v);
                break;
            case DATE:
                if (v == null) ((AstDatePicker) c).clear();
                else ((AstDatePicker) c).setDate((LocalDate) v);
                break;
            default:
                throw new IllegalArgumentException("unknown filter type: " + s.getType());
        }
    }

    // ==================== 公共 API ====================

    /**
     * 收集当前筛选参数（标签 → 当前值；值类型见类注释「控件装配与值类型」）。
     * 空值（TEXT/NUMBER 空白、SELECT 未选、DATE 未选）不含该键。
     *
     * @return 参数快照（构造序 LinkedHashMap；永不为 null）
     */
    public Map<String, Object> collectParams() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        for (FilterFieldSpec s : specs) {
            Component c = controls.get(s.getLabel());
            switch (s.getType()) {
                case TEXT: {
                    String v = ((FormValueProvider) c).getFormValue().trim();
                    if (!v.isEmpty()) out.put(s.getLabel(), v);
                    break;
                }
                case NUMBER: {
                    String t = ((FormValueProvider) c).getFormValue().trim();
                    if (t.isEmpty()) break;
                    try {
                        out.put(s.getLabel(), Double.valueOf(Double.parseDouble(t)));
                    } catch (NumberFormatException e) {
                        out.put(s.getLabel(), t);   // 非数字：原始串透传（宽松筛选，见类注释）
                    }
                    break;
                }
                case SELECT: {
                    Object v = ((AstSelect) c).getSelectedValue();
                    if (v != null) out.put(s.getLabel(), v);
                    break;
                }
                case DATE: {
                    LocalDate d = ((AstDatePicker) c).getDate();
                    if (d != null) out.put(s.getLabel(), d);
                    break;
                }
                default:
                    throw new IllegalArgumentException("unknown filter type: " + s.getType());
            }
        }
        return out;
    }

    /**
     * 复位：全部控件回默认值（无默认即空态）并触发一次 {@code onQuery}
     * （批量复位不逐字段触发 onParamsChanged——见类注释「事件接线」）。
     */
    public void reset() {
        applyDefaults();
        fireQuery();
    }

    /**
     * 运行时替换 SELECT 字段选项（W7-T2 增量口）：按标签定位字段——未命中或非
     * SELECT 字段抛 IAE；选项校验与 {@link FilterFieldSpec#options} 同源
     * （null/空/含 null 元素 IAE）。<b>单字段重建</b>（只换该字段的控件实例与复位值，
     * 其余字段控件不动、不重排整 bar）。值的语义：
     * <ul>
     *   <li>旧默认值不在新集 → 随旧选项退役（复位值回落空态——运行时替换非构造期契约）；</li>
     *   <li>当前选中值在新集内 → 静默保留（值未变，不触发 onParamsChanged）；</li>
     *   <li>当前选中值不在新集 → 回落首项并触发 onParamsChanged <b>恰一次</b>
     *       （程序灌入路径的唯一一次通知——值实际变了）。</li>
     * </ul>
     *
     * @param label   字段标签（collectParams 的键）
     * @param options 新选项列表（非 null、非空、不含 null 元素）
     * @throws IllegalArgumentException label 为 null/未命中、字段非 SELECT，
     *                                  或 options 为 null/空/含 null 元素
     */
    public void setOptions(String label, List<String> options) {
        if (label == null) throw new IllegalArgumentException("label must not be null");
        FilterFieldSpec spec = null;
        for (FilterFieldSpec s : specs) {
            if (s.getLabel().equals(label)) { spec = s; break; }
        }
        if (spec == null) throw new IllegalArgumentException("no filter field: " + label);
        if (spec.getType() != FilterFieldSpec.Type.SELECT) {
            throw new IllegalArgumentException("setOptions only applies to SELECT field: " + label);
        }
        spec.options(options);   // null/空/含 null 元素 → IAE（与 builder 同源）
        String cur = (String) ((AstSelect) controls.get(label)).getSelectedValue();
        // 旧默认值随旧选项退役（defaultValue 不在新集 → 复位值回落空态）
        if (spec.getDefaultValue() != null
                && !spec.getOptions().contains(String.valueOf(spec.getDefaultValue()))) {
            spec.defaultValue(null);
        }
        ControlBuilt built = createControl(spec);   // 与构造装配同源（含 B2 监听接线）
        Component old = controls.get(label);
        Container unit = old.getParent();   // 构造装配的「标签+控件」单元（WEST 标签 + CENTER 控件）
        unit.remove(old);
        unit.add(built.control, BorderLayout.CENTER);
        unit.revalidate();
        unit.repaint();
        controls.put(label, built.control);
        resetValues.put(label, built.resetValue);
        // 值回填：在集内同值静默（mutating 抑制程序写值通知）；不在 → 回落首项 + 显式触发恰一次
        boolean fallback = cur != null && !spec.getOptions().contains(cur);
        mutating = true;
        try {
            if (cur != null) {
                ((AstSelect) built.control).setSelectedValue(
                        fallback ? spec.getOptions().get(0) : cur);
            }
        } finally {
            mutating = false;
        }
        if (fallback) fireParamsChanged();
    }

    /**
     * 设置查询回调：查询按钮点击、TEXT/NUMBER 回车、{@link #reset()} 完成后触发。
     *
     * @param r 回调（null = 清除）
     */
    public void setOnQuery(Runnable r) { this.onQuery = r; }

    /**
     * 设置值变化回调：TEXT/NUMBER 文本变化、DATE 用户选值、SELECT 选中变化（批六 B2
     *  {@code AstSelect.SelectionListener} 接入；同值重选不触发）时触发；reset 批量复位
     *  不逐字段触发（mutating 守卫抑制，见类注释「事件接线」）。
     *
     * @param r 回调（null = 清除）
     */
    public void setOnParamsChanged(Runnable r) { this.onParamsChanged = r; }

    private void fireQuery() {
        if (onQuery != null) onQuery.run();
    }

    private void fireParamsChanged() {
        if (onParamsChanged != null) onParamsChanged.run();
    }

    // ==================== 自检（java -ea）====================

    /** 自检入口：规格守卫、控件装配数与类型、collectParams 值类型与空值排除、
     *  reset 回默认并触发 onQuery（mutating 守卫下不逐字段触发 onParamsChanged——
     *  含 SELECT 程序写值抑制）、查询/重置按钮路径、回车触发、onParamsChanged 文本变化
     *  与 SELECT 选中变化触发（B2 接入 + 同值重选不触发）、A1 接线强持（GC 后文本变化/
     *  回车仍触发）、i18n 双语、离屏绘制烟雾。 */
    public static void main(String[] args) {
        new AstFilterBar(new FilterFieldSpec("自检", FilterFieldSpec.Type.TEXT)).selfCheck();
    }

    /** 自检主体（{@code AstForm} 同款范式：断言用例现场自建实例，不依赖宿主 this）。 */
    @Override
    protected void selfCheck() {
        selfCheckBody();
    }

    /** 自检辅助：收集筛选条里的标签 cell（FlowLayout 单 JLabel 子件的 JPanel）。 */
    private static void collectFlowCells(java.awt.Container c, java.util.List<Component> out) {
        if (c instanceof JPanel && c.getLayout() instanceof FlowLayout
                && ((JPanel) c).getComponentCount() == 1
                && ((JPanel) c).getComponent(0) instanceof JLabel
                && ((JLabel) ((JPanel) c).getComponent(0)).getText().endsWith("：")) {
            out.add(c);
        }
        for (Component k : c.getComponents()) {
            if (k instanceof java.awt.Container) collectFlowCells((java.awt.Container) k, out);
        }
    }

    private void selfCheckBody() {
        // ---- ⓪ 标签宽度 ≥ 渲染字体需要宽（2026-11-30 用户实测：标签尾字被截半）----
        // 契约：labelCell 首选宽（取最宽标签）≥ 任一标签以 fontBase 渲染的需要宽——
        // 修复前以默认 LAF 字体度量，cell 比文字窄，FlowLayout 裁尾。
        {
            AstFilterBar fb = new AstFilterBar(
                    new FilterFieldSpec("物料名称", FilterFieldSpec.Type.TEXT),
                    new FilterFieldSpec("类型", FilterFieldSpec.Type.SELECT)
                            .options(java.util.Arrays.asList("a", "b")),
                    new FilterFieldSpec("更新日期", FilterFieldSpec.Type.DATE));
            java.util.List<Component> cells = new ArrayList<Component>();
            collectFlowCells(fb, cells);
            assert !cells.isEmpty() : "⓪ 前置：应找到标签 cell";
            for (Component cell : cells) {
                Component lbl = ((Container) cell).getComponent(0);
                java.awt.FontMetrics fm = lbl.getFontMetrics(lbl.getFont());
                int need = fm.stringWidth(((JLabel) lbl).getText());
                assert cell.getPreferredSize().width >= need
                        : "⓪ 标签 cell 首选宽 " + cell.getPreferredSize().width + " 应 ≥ 渲染需要宽 " + need;
            }
        }

        // ---- ⑴ 规格守卫 ----
        boolean threw = false;
        try { new AstFilterBar((FilterFieldSpec[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null specs"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("a", FilterFieldSpec.Type.TEXT), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null spec 元素"; threw = false;
        try { new FilterFieldSpec(null, FilterFieldSpec.Type.TEXT); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null label"; threw = false;
        try { new FilterFieldSpec("a", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null type"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("s", FilterFieldSpec.Type.SELECT)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "SELECT 缺 options"; threw = false;
        try { new FilterFieldSpec("s", FilterFieldSpec.Type.SELECT).options(new ArrayList<String>()); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空 options"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("d", FilterFieldSpec.Type.DATE).defaultValue("2026/01/01")); }
        catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("2026/01/01"); }
        assert threw : "DATE 坏默认值应 IAE 附值"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("n", FilterFieldSpec.Type.NUMBER).defaultValue("abc")); }
        catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("abc"); }
        assert threw : "NUMBER 坏默认值应 IAE 附值"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("s", FilterFieldSpec.Type.SELECT)
                .options(java.util.Arrays.asList("甲", "乙")).defaultValue("丙")); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "SELECT 默认值不在 options 应 IAE"; threw = false;
        // P2：重复标签（标签是 collectParams 键与 controls 寻址键——重复即静默覆盖，
        // 首个控件成为死控件）构造期 IAE 附重复值
        try { new AstFilterBar(new FilterFieldSpec("重复", FilterFieldSpec.Type.TEXT),
                new FilterFieldSpec("重复", FilterFieldSpec.Type.SELECT)
                        .options(java.util.Arrays.asList("甲", "乙"))); }
        catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("重复"); }
        assert threw : "重复标签应 IAE 附标签值"; threw = false;
        try { new AstFilterBar(new FilterFieldSpec("甲", FilterFieldSpec.Type.TEXT),
                new FilterFieldSpec("乙", FilterFieldSpec.Type.SELECT)
                        .options(java.util.Arrays.asList("1", "2")),
                new FilterFieldSpec("甲", FilterFieldSpec.Type.DATE)); }
        catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("甲"); }
        assert threw : "跨类型重复标签同样应 IAE";

        // ---- ⑵ 装配：控件数与类型（含默认值落位） ----
        final AstFilterBar bar = new AstFilterBar(
                new FilterFieldSpec("关键字", FilterFieldSpec.Type.TEXT).defaultValue("轴承"),
                new FilterFieldSpec("状态", FilterFieldSpec.Type.SELECT)
                        .options(java.util.Arrays.asList("启用", "停用")).defaultValue("停用"),
                new FilterFieldSpec("日期", FilterFieldSpec.Type.DATE),
                new FilterFieldSpec("数量", FilterFieldSpec.Type.NUMBER));
        assert countInstances(bar, AstInput.class) == 2
                : "TEXT+NUMBER 应装配 2 个 AstInput, got " + countInstances(bar, AstInput.class);
        assert countInstances(bar, AstSelect.class) == 1 : "SELECT 应装配 1 个 AstSelect";
        assert countInstances(bar, AstDatePicker.class) == 1 : "DATE 应装配 1 个 AstDatePicker";
        assert bar.queryButton != null && bar.queryButton.getType() == AstButton.Type.PRIMARY.ordinal()
                : "查询按钮应为 PRIMARY";
        assert bar.resetButton != null && bar.resetButton.getType() == AstButton.Type.DEFAULT.ordinal()
                : "重置按钮应为 DEFAULT";
        assert AstMessages.get("filterbar.query").equals(bar.queryButton.getText())
                : "查询按钮文案应走 i18n: " + bar.queryButton.getText();
        assert AstMessages.get("filterbar.reset").equals(bar.resetButton.getText())
                : "重置按钮文案应走 i18n";

        // ---- ⑶ collectParams：默认态（TEXT/SELECT 有默认，DATE/NUMBER 空） ----
        Map<String, Object> p0 = bar.collectParams();
        assert p0.size() == 2 : "默认态应收集 2 键（关键字/状态）, got " + p0;
        assert "轴承".equals(p0.get("关键字")) : "TEXT 默认值, got " + p0.get("关键字");
        assert "停用".equals(p0.get("状态")) : "SELECT 默认值, got " + p0.get("状态");

        // ---- ⑷ collectParams：全类型赋值与值类型 ----
        ((FormValueProvider) controlOf(bar, "关键字")).setFormValue("  SKF  ");
        ((AstSelect) controlOf(bar, "状态")).setSelectedValue("启用");
        ((AstDatePicker) controlOf(bar, "日期")).setDate(LocalDate.of(2026, 9, 30));
        ((FormValueProvider) controlOf(bar, "数量")).setFormValue("18");
        Map<String, Object> p1 = bar.collectParams();
        assert p1.size() == 4 : "全赋值应收集 4 键, got " + p1;
        assert "SKF".equals(p1.get("关键字")) : "TEXT 应去空白, got '" + p1.get("关键字") + "'";
        assert "启用".equals(p1.get("状态")) : "SELECT 选值";
        assert LocalDate.of(2026, 9, 30).equals(p1.get("日期")) : "DATE 值应为 LocalDate, got " + p1.get("日期");
        assert Double.valueOf(18.0).equals(p1.get("数量")) : "NUMBER 可解析应为 Double, got " + p1.get("数量");

        // 空值排除与宽松 NUMBER
        ((FormValueProvider) controlOf(bar, "关键字")).setFormValue("   ");
        ((FormValueProvider) controlOf(bar, "数量")).setFormValue("abc");
        Map<String, Object> p2 = bar.collectParams();
        assert !p2.containsKey("关键字") : "TEXT 空白应不含键";
        assert "abc".equals(p2.get("数量")) : "NUMBER 非数字应原串透传, got " + p2.get("数量");

        // ---- ⑸ reset：回默认 + onQuery 恰一次 + onParamsChanged 不触发 ----
        final int[] queryCount = {0};
        final int[] changeCount = {0};
        bar.setOnQuery(new Runnable() { public void run() { queryCount[0]++; } });
        bar.setOnParamsChanged(new Runnable() { public void run() { changeCount[0]++; } });
        int beforeQuery = queryCount[0];
        int beforeChange = changeCount[0];
        bar.reset();
        assert "轴承".equals(bar.collectParams().get("关键字")) : "reset 应回 TEXT 默认";
        assert "停用".equals(bar.collectParams().get("状态")) : "reset 应回 SELECT 默认";
        assert !bar.collectParams().containsKey("日期") : "reset 应清空无默认 DATE";
        assert queryCount[0] == beforeQuery + 1
                : "reset 应触发 onQuery 恰一次, got +" + (queryCount[0] - beforeQuery);
        assert changeCount[0] == beforeChange
                : "reset 不应逐字段触发 onParamsChanged, got +" + (changeCount[0] - beforeChange);

        // 查询/重置按钮路径（AstButton.doClick 同步触发）+ onParamsChanged 文本变化。
        // 口径：onParamsChanged 按文档事件触发（setText 换串 = remove+insert 两个事件），
        // 去抖归调用方（Task C 可选接 Debouncer）——此处断言「有触发」而非精确次数。
        ((FormValueProvider) controlOf(bar, "关键字")).setFormValue("X");
        assert changeCount[0] - beforeChange >= 1
                : "文本变化应触发 onParamsChanged, got +" + (changeCount[0] - beforeChange);
        // B2 接入（批六消费方）：SELECT 选中变化触发 onParamsChanged（单选切换 = 旧值 false +
        // 新值 true 两次回调，断言「有触发」口径同文本路）；同值重选 B2 自带守卫不触发
        int beforeSel = changeCount[0];
        ((AstSelect) controlOf(bar, "状态")).setSelectedValue("启用");
        assert changeCount[0] - beforeSel >= 1
                : "SELECT 选中变化应触发 onParamsChanged（B2 接入）, got +" + (changeCount[0] - beforeSel);
        int beforeSame = changeCount[0];
        ((AstSelect) controlOf(bar, "状态")).setSelectedValue("启用");
        assert changeCount[0] == beforeSame
                : "SELECT 同值重选不应触发 onParamsChanged（B2 同值守卫）, got +" + (changeCount[0] - beforeSame);
        bar.queryButton.doClick();
        assert queryCount[0] == beforeQuery + 2 : "查询按钮应触发 onQuery";
        bar.resetButton.doClick();
        assert queryCount[0] == beforeQuery + 3 : "重置按钮应触发 onQuery（经 reset）";
        assert "轴承".equals(bar.collectParams().get("关键字")) : "重置按钮应回默认";
        assert "停用".equals(bar.collectParams().get("状态"))
                : "重置按钮应回 SELECT 默认（B2 程序写值经 mutating 抑制仍落值）";

        // ---- ⑸b A1 接线强持：AstInput 两通道弱引用持有，无名 lambda 无外部引用即随 GC 出表
        // （ThemeManager 测试17 同款 GC 循环；哨兵出表 = 确有清弱引用的 GC 发生），
        // GC 后 TEXT 文本变化/回车仍须触发 ----
        java.lang.ref.WeakReference<Object> canary = newGcCanary();
        for (int i = 0; i < 50 && canary.get() != null; i++) {
            System.gc();
            try { Thread.sleep(10); } catch (InterruptedException ignore) { }
        }
        assert canary.get() == null : "哨兵应随 GC 出表（System.gc 未生效则本用例失去意义）";
        int beforeGcChange = changeCount[0];
        ((FormValueProvider) controlOf(bar, "关键字")).setFormValue("GC");
        assert changeCount[0] - beforeGcChange >= 1
                : "GC 后文本变化仍应触发 onParamsChanged（接线 lambda 须强持）";
        int beforeGcQuery = queryCount[0];
        ((javax.swing.JTextField) findTextComponent((Container) controlOf(bar, "关键字"))).postActionEvent();
        assert queryCount[0] == beforeGcQuery + 1
                : "GC 后回车仍应触发 onQuery 恰一次（接线 lambda 须强持）, got +" + (queryCount[0] - beforeGcQuery);

        // ---- ⑹ i18n 英文（新构造现场解析） ----
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            AstFilterBar en = new AstFilterBar(new FilterFieldSpec("kw", FilterFieldSpec.Type.TEXT));
            assert "Query".equals(en.queryButton.getText())
                    : "en 查询文案, got " + en.queryButton.getText();
            assert "Reset".equals(en.resetButton.getText()) : "en 重置文案";
        } finally {
            AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        }

        // ---- ⑺ 离屏绘制烟雾（触发控件主题绘制路径） ----
        bar.setSize(640, 64);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                640, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { bar.paint(gg); } finally { gg.dispose(); }

        // ---- ⑻ 回车触发 onQuery（真实按键事件路径，AstDialog selfCheck 同款投递） ----
        final Throwable[] err = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("FilterBar SC");
                f.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                f.getContentPane().setLayout(new BorderLayout());
                f.getContentPane().add(bar, BorderLayout.CENTER);
                f.setSize(700, 120);
                f.setVisible(true);
            }});

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JTextComponent inner = findTextComponent((Container) controlOf(bar, "关键字"));
                assert inner != null : "应能定位 TEXT 内嵌文本框";
                inner.requestFocusInWindow();
            }});
            Thread.sleep(150);
            int beforeEnter = queryCount[0];
            JTextComponent inner2 = findTextComponent((Container) controlOf(bar, "关键字"));
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new java.awt.event.KeyEvent(inner2, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
            Thread.sleep(250);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            if (queryCount[0] == beforeEnter) {
                // 自适应回退：无焦点窗口的合成 KeyEvent 在 macOS 不经派发（Windows 正常），
                // 直发 postActionEvent——与 Enter 内置 notify-field-accept 绑定同一出口
                System.err.println("[AstFilterBar] 自检降级：Enter 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直发 postActionEvent");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (inner2 instanceof javax.swing.JTextField) {
                        ((javax.swing.JTextField) inner2).postActionEvent();
                    }
                }});
                try { Thread.sleep(150); } catch (InterruptedException ignore) { }
            }
            assert queryCount[0] > beforeEnter : "TEXT 回车应触发 onQuery（+" + (queryCount[0] - beforeEnter) + "）";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                java.awt.Window w = javax.swing.SwingUtilities.windowForComponent(bar);
                if (w != null) w.dispose();
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- ⑨ W7-T2（2026-11-12）setOptions：单字段重建 + 回落触发恰一次 ----
        final AstFilterBar obar = new AstFilterBar(
                new FilterFieldSpec("关键字", FilterFieldSpec.Type.TEXT).defaultValue("kw"),
                new FilterFieldSpec("状态", FilterFieldSpec.Type.SELECT)
                        .options(java.util.Arrays.asList("启用", "停用")).defaultValue("停用"));
        final int[] oq = {0};
        final int[] oc = {0};
        obar.setOnQuery(new Runnable() { public void run() { oq[0]++; }});
        obar.setOnParamsChanged(new Runnable() { public void run() { oc[0]++; }});
        Component textCtl = controlOf(obar, "关键字");
        Component selCtl = controlOf(obar, "状态");
        assert "停用".equals(((AstSelect) selCtl).getSelectedValue()) : "前置：默认值已选";
        // ① 当前值在新集内 → 静默保留（不触发 onParamsChanged）
        obar.setOptions("状态", java.util.Arrays.asList("全部", "启用", "停用"));
        Component newSel = controlOf(obar, "状态");
        assert newSel != selCtl : "SELECT 控件应重建（新实例）";
        assert controlOf(obar, "关键字") == textCtl : "其他字段控件不得重建（单字段重建）";
        assert countInstances(obar, AstSelect.class) == 1 : "整 bar 不重建";
        assert "停用".equals(((AstSelect) newSel).getSelectedValue()) : "当前值在新集内应保留";
        assert ((AstSelect) newSel).findOption("全部") != null
                && ((AstSelect) newSel).findOption("启用") != null
                && ((AstSelect) newSel).findOption("停用") != null : "SELECT 选项应==新集";
        assert oc[0] == 0 : "当前值保留时不应触发 onParamsChanged, got " + oc[0];
        // reset 语义：默认仍在集内 → 复位回默认
        obar.reset();
        assert "停用".equals(((AstSelect) controlOf(obar, "状态")).getSelectedValue())
                : "reset 应回仍有效默认";
        // ② 当前值不在新集 → 回落首项 + onParamsChanged 恰一次（变异抽查靶：误触/漏触即红）
        int oFall = oc[0];
        int oqBase = oq[0];   // reset 已按契约触发过 onQuery，基线在 reset 后取
        obar.setOptions("状态", java.util.Arrays.asList("甲", "乙"));
        assert "甲".equals(((AstSelect) controlOf(obar, "状态")).getSelectedValue())
                : "当前值不在新集应回落首项, got "
                + ((AstSelect) controlOf(obar, "状态")).getSelectedValue();
        assert oc[0] - oFall == 1 : "回落应触发 onParamsChanged 恰一次, got +" + (oc[0] - oFall);
        assert oq[0] == oqBase : "setOptions 不应触发 onQuery, got +" + (oq[0] - oqBase);
        // ③ 旧默认随旧选项退役：reset 后 SELECT 空态（collectParams 无该键）
        obar.reset();
        assert !obar.collectParams().containsKey("状态") : "退役默认 reset 应回空态";
        // ④ IAE 家族：label 未命中/null、options null/空/含 null（builder 同口径）、非 SELECT 字段
        boolean othrew = false;
        try { obar.setOptions("鬼字段", java.util.Arrays.asList("a")); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "label 未命中应 IAE"; othrew = false;
        try { obar.setOptions(null, java.util.Arrays.asList("a")); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "null label 应 IAE"; othrew = false;
        try { obar.setOptions("状态", null); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "null options 应 IAE（builder 同口径）"; othrew = false;
        try { obar.setOptions("状态", new ArrayList<String>()); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "空 options 应 IAE（builder 同口径）"; othrew = false;
        try { obar.setOptions("状态", java.util.Arrays.asList("a", null)); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "含 null 元素应 IAE（builder 同口径）"; othrew = false;
        try { obar.setOptions("关键字", java.util.Arrays.asList("a")); } catch (IllegalArgumentException e) { othrew = true; }
        assert othrew : "非 SELECT 字段应 IAE";

        System.out.println("AstFilterBar self-check OK");
    }

    /** 自检辅助：子树内某类型实例计数（含嵌套容器）。 */
    private static int countInstances(Container root, Class<?> type) {
        int n = 0;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (type.isInstance(c)) n++;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }

    /** 自检辅助：按标签取控件。 */
    private static Component controlOf(AstFilterBar bar, String label) {
        return bar.controls.get(label);
    }

    /** 自检辅助：GC 哨兵（独立方法内创建——帧弹出即无强引用；内联 new 有栈槽驻留风险）。 */
    private static java.lang.ref.WeakReference<Object> newGcCanary() {
        return new java.lang.ref.WeakReference<Object>(new Object());
    }
}
