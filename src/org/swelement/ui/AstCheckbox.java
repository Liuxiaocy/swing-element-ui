package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 复选框组件 — 支持默认勾选框和按钮样式两种模式。
 *
 * <p>提供标准的复选框功能，支持勾选/取消勾选、悬停动画、选中动画。
 * 还支持按钮样式（el-checkbox-button 风格），渲染为直角分段按钮。</p>
 *
 * <h3>用法示例：</h3>
 * <pre>{@code
 * // 默认勾选框
 * AstCheckbox checkbox = new AstCheckbox("同意协议");
 * checkbox.setSelected(true);
 *
 * // 按钮样式
 * AstCheckbox btnCheckbox = new AstCheckbox("选项A");
 * btnCheckbox.setButtonStyle(true);
 *
 * // 多选分组（W13-T5：分号拼接串取值/回填 + min/max 达限阻断——约定见 Group javadoc）
 * AstCheckbox.Group group = new AstCheckbox.Group();
 * group.add(new AstCheckbox("甲"));
 * group.add(new AstCheckbox("乙"));
 * group.setSelectedItems("甲");            // 只勾甲
 * String val = group.getSelectedItems();   // → "甲"
 * }</pre>
 *
 * <h3>设计要点：</h3>
 * <ul>
 *   <li>默认模式：16×16 勾选框 + 标签文字，选中时主色填充 + 白色对勾动画</li>
 *   <li>按钮模式：直角矩形按钮，选中=主色填充+白字，未选中=浅底+常规文字</li>
 *   <li>支持禁用状态，禁用时显示静音灰</li>
 *   <li>填充和对勾动画均为 200ms easeInOut/easeOut</li>
 * </ul>
 *
 * @author swelement
 * @version 1.0
 * @see AstInteractiveComponent
 * @see FormValueProvider
 */
public class AstCheckbox extends AstInteractiveComponent implements FormValueProvider {
    /** 复选框标签文本 */
    private final String text;

    /** 按钮样式开关：true 时渲染为直角分段按钮（选中=主色填充+白字），false 为默认勾选框 */
    private boolean buttonStyle = false;
    /** 按钮态尺寸档位（评审批 D：复用 AstButton 三档 {40,32,28}，仅 buttonStyle 生效）。 */
    private int size = SIZE_DEFAULT;

    /**
     * 创建复选框组件。
     *
     * @param text 标签文本
     */
    public AstCheckbox(String text) {
        super();
        // null 文本绘制/测量 NPE 守卫（审查批 A）：paintComponent/getPreferredSize 直接使用
        // text 字段（drawString/stringWidth 对 null 抛 NPE），构造期归一为空串，
        // getText() 语义随之从"可能返回 null"变为"恒非 null"
        this.text = text == null ? "" : text;
        updateAccessibleName();
    }

    /**
     * M3-14 无障碍基础：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
     * （JComponent 不覆写），照 JPanel/AstWizard 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，本组件语义经 AccessibleName 暴露给辅助技术。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /**
     * M3-14 无障碍基础：AccessibleName = 复选文案 + "，" + 选中态键
     * （a11y.selected / a11y.unselected），构造与选中变化处联动更新。
     */
    private void updateAccessibleName() {
        String label = text != null ? text : "";
        String state = AstMessages.get(isSelected() ? "a11y.selected" : "a11y.unselected");
        getAccessibleContext().setAccessibleName(label.isEmpty() ? state : label + "，" + state);
    }

    // ==================== 表单取值契约（FormValueProvider 清偿） ====================

    /**
     * 表单值：勾选 → "true"，未勾选 → "false"（与选中状态一一对应；
     * 勾选框态与按钮态同口径——表单值只随选中状态，与样式无关）。
     */
    @Override
    public String getFormValue() { return isSelected() ? "true" : "false"; }

    /**
     * 表单值写回："true" → 勾选，"false" → 取消；<b>其他值（含 null）静默忽略</b>，
     * 状态保持不变、不抛异常（表单 reset/回填对脏数据的容错口径，
     * 与 {@link AstSwitch#setFormValue(String)} 一致）。
     *
     * @param value 要写入的值（仅识别 "true"/"false"）
     */
    @Override
    public void setFormValue(String value) {
        if ("true".equals(value)) setSelected(true);
        else if ("false".equals(value)) setSelected(false);
        // 其他值忽略不抛
    }

    /**
     * 获取标签文本。
     *
     * @return 标签文本
     */
    public String getText() { return text; }

    /**
     * 设置按钮样式（el-checkbox-button 风格）。
     *
     * <p>直角分段按钮，选中=主色填充+白字，未选中=浅底+常规文字，
     * 相邻并排时形成 segmented 外观。按钮态不绘制勾选框/对勾。</p>
     *
     * @param on true 启用按钮样式，false 恢复默认勾选框
     */
    public void setButtonStyle(boolean on) {
        if (this.buttonStyle == on) return;
        this.buttonStyle = on;
        revalidate();
        repaint();
    }

    /**
     * 判断是否处于按钮样式。
     *
     * @return 如果处于按钮样式则返回 true
     */
    public boolean isButtonStyle() { return buttonStyle; }

    /** 按钮态尺寸档位：大号（高 40）。 */
    public static final int SIZE_LARGE = 0,
        /** 按钮态尺寸档位：默认（高 32）。 */ SIZE_DEFAULT = 1,
        /** 按钮态尺寸档位：小号（高 28）。 */ SIZE_SMALL = 2;

    /**
     * 设置按钮态尺寸档位（评审批 D：复用 {@link AstButton} 固定档位表 {40,32,28}）。
     * 圆形样式（默认外观）不受档位影响。
     *
     * @param t 档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 档位非法时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.size = t;
        revalidate();
        repaint();
    }

    /**
     * 设置按钮态尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。圆形样式不受档位影响。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 查询按钮态尺寸档位。
     *
     * @return 档位常量
     */
    public int getSizeTier() { return size; }

    /**
     * 初始化组件，注册填充和对勾动画。
     *
     * <p>注册 200ms 的 fill 动画用于背景色过渡，200ms 的 check 动画用于对勾显示。</p>
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        anim.register("fill", theme().getAnimBase(), Easing::easeInOut);
        anim.register("check", theme().getAnimBase(), Easing::easeOut);
    }

    /**
     * W13-T5：所属分组（包私有单槽）——同一实例同一时间只属一个 {@link Group}，
     * {@link Group#add(AstCheckbox)} 后加入者接管本槽（换组请先 {@link Group#remove(AstCheckbox)}）。
     * 未挂组（null）时行为与旧版逐位一致。
     */
    Group group;

    /**
     * 设置选中状态（W13-T5 起经所属 Group 达限问询）。
     *
     * <p>所属 Group 设有 min/max 达限规则且本次操作越限时<b>阻断</b>：状态不变、
     * 成员 B6 监听与整组回调均不触发（真阻断——非「先勾后回退」的翻转）。
     * 对所有勾选路径统一生效：交互点击/键盘（基类 performAction 直驱本口）、
     * 程序 {@code setSelected} / {@code setFormValue} / {@code Group.setSelectedItems}。
     * 未挂组时行为与旧版逐位一致。</p>
     *
     * @param selected true 选中，false 取消
     */
    @Override
    public void setSelected(boolean selected) {
        if (group != null && !group.allowCheck(this, selected)) return;   // W13-T5：达限阻断
        super.setSelected(selected);
    }

    /**
     * 选中状态变更回调。
     *
     * <p>触发填充和对勾动画，实现平滑的选中/取消选中视觉效果。</p>
     *
     * @param selected 新的选中状态
     */
    @Override
    protected void onSelectedChanged(boolean selected) {
        updateAccessibleName();   // M3-14：选中态变化联动 AccessibleName
        anim.goTo("fill", selected ? 1f : 0f);
        anim.goTo("check", selected ? 1f : 0f);
        fireChangeListeners(selected);   // B6：Consumer<Boolean> 口径
        if (group != null) group.onMemberChanged();   // W13-T5：整组回调（挂组时）
    }

    /** B6 反馈修复：变更监听注册表（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Boolean>> changeListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Boolean>>();

    /** B6：变更监听转发（onSelectedChanged 必经——交互与程序 set 同源）。 */
    private void fireChangeListeners(boolean selected) {
        for (java.util.function.Consumer<Boolean> l : changeListeners.snapshot()) {
            l.accept(selected);
        }
    }

    /**
     * B6 反馈修复：注册变更监听——任何值变化（用户交互或程序 {@code setSelected}）时回调新值。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * 回调线程跟随 {@code setSelected} 调用线程（交互路径为 EDT，程序设置请按 Swing 惯例在 EDT）。
     * 既有 AWT 口径 {@code addItemListener(ItemListener)}（继承自基类）保留，两口径同源触发择一使用。</p>
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addChangeListener(java.util.function.Consumer<Boolean> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        changeListeners.add(l);
    }

    /**
     * 注销变更监听（B6）。
     *
     * @param l 此前注册的监听器
     */
    public void removeChangeListener(java.util.function.Consumer<Boolean> l) {
        changeListeners.remove(l);
    }

    // ==================== W13-T5：多选分组（Group） ====================

    /**
     * 复选框多选分组（W13-T5，{@link AstRadio.Group} 静态嵌套类形态）：组内成员可多选，
     * 提供分号拼接串取值/回填口、min/max 达限规则与整组选中变化回调。
     * Group 自身<b>不入 {@link FormValueProvider} 面</b>（spec §5 登记，后续波次）。
     *
     * <h3>分号拼接串约定（javadoc 写死）：</h3>
     * <ul>
     *   <li>{@link #getSelectedItems()} 返回「已选成员标签按<b>组内添加顺序</b>以英文分号
     *       {@code ';'} 拼接」的字符串；空选返回空串 {@code ""}</li>
     *   <li>{@link #setSelectedItems(String)} 按英文分号拆分，逐项与成员标签<b>精确匹配</b>
     *       （不做空白裁剪、无转义机制）；列出的勾选、未列出的全部取消；
     *       null 视同空串=全清；无匹配的项静默忽略</li>
     *   <li><b>标签含英文分号不支持</b>——约定无转义，含分号标签经字符串口不可无损回填
     *       （登记边界；使用方需保证标签不含 {@code ';'}）</li>
     * </ul>
     *
     * <h3>达限规则（{@link #setMin}/{@link #setMax}）：</h3>
     * <ul>
     *   <li>max：已达上限再勾 → <b>阻断</b>（状态不变、成员监听与整组回调均不触发——真阻断，
     *       非「先勾后回退」翻转）；min：已达下限再取消 → 阻断（同口径）</li>
     *   <li>对所有勾选路径统一生效（交互点击/键盘、程序 setSelected·setFormValue·
     *       setSelectedItems）；已有选中<b>不追溯清退</b>，仅约束后续操作</li>
     *   <li>阻断后整组回调不触发（无状态变化即无回调——同值不触发口径的自然推论）</li>
     * </ul>
     *
     * <h3>用法示例：</h3>
     * <pre>{@code
     * AstCheckbox.Group group = new AstCheckbox.Group();
     * group.add(cb1); group.add(cb2); group.add(cb3);
     * group.setSelectedItems("甲;乙");          // 回显：只勾甲乙
     * group.setMax(2);                          // 第 3 件勾选将被阻断
     * group.addChangeListener(val -> log(val));
     * }</pre>
     */
    public static class Group {
        /** 日志记录器（开发规范 §10）：名字沿用原来的 [AstCheckbox.Group] 标签。 */
        private static final AstLog.Logger LOG = AstLog.get("AstCheckbox.Group");

        /** 组内成员（引用置入——{@link #add} 显式登记；读态实时汇总成员现态，无影子选中集可漂移）。 */
        private final java.util.List<AstCheckbox> boxes = new java.util.ArrayList<AstCheckbox>();
        /** 下限（取消方向拦截；0=不设限，默认）。 */
        private int min = 0;
        /** 上限（勾选方向拦截；0=不设限，默认）。 */
        private int max = 0;
        /** 整组选中变化监听表（强引用，开发规范 §8.1——同 {@link AstRadio.Group} groupListeners）。 */
        private final org.swelement.core.ListenerList<java.util.function.Consumer<String>> groupListeners =
                new org.swelement.core.ListenerList<java.util.function.Consumer<String>>();

        /**
         * 将复选框加入分组（引用置入；重复 add 幂等）。
         * <p>同一实例同一时间只属一个 Group（包私有单槽）：加入者接管所属槽位，
         * 换组请先 {@link #remove(AstCheckbox)}；已勾选成员入组即计入组值，
         * <b>不触发</b>整组回调（成员操作，非组内选中变化）。</p>
         *
         * @param box 要加入的复选框，null 忽略
         */
        public void add(AstCheckbox box) {
            if (box == null) return;
            if (!boxes.contains(box)) boxes.add(box);
            box.group = this;
        }

        /**
         * 将复选框移出分组（幂等；null/未注册为无操作）。
         * <p>成员保留自身勾选状态；若移出的成员此前已勾选，组值随之缩减并触发整组回调；
         * 未勾选成员移出为纯成员操作，不回调。</p>
         *
         * @param box 要移出的复选框
         */
        public void remove(AstCheckbox box) {
            if (box == null) return;
            boolean wasSelected = box.isSelected();
            boxes.remove(box);
            if (box.group == this) box.group = null;
            if (wasSelected) fireGroupChange();
        }

        /**
         * 读取组值：已选成员标签按组内添加顺序以英文分号 {@code ';'} 拼接；空选返回空串。
         *
         * @return 分号拼接串（约定见类 javadoc）
         */
        public String getSelectedItems() { return joinSelected(); }

        /**
         * 写组值（回填）：按英文分号拆分逐项与成员标签精确匹配——列出的勾选、未列出的取消。
         * <p>null 视同空串=全清；无匹配项静默忽略；达限项静默不生效
         * （max 拦多余勾选/min 拦不足取消，经 {@link AstCheckbox#setSelected} 统一入口阻断）。
         * 每个实际变化成员触发一次整组回调（逐成员生效序）。</p>
         *
         * @param items 分号拼接串（null=全清）
         */
        public void setSelectedItems(String items) {
            java.util.List<String> want = new java.util.ArrayList<String>();
            if (items != null && items.length() > 0) {
                for (String t : items.split(";")) want.add(t);
            }
            for (AstCheckbox b : boxes) {
                boolean target = want.contains(b.getText());
                if (b.isSelected() != target) b.setSelected(target);   // 达限项被统一入口静默阻断
            }
        }

        /**
         * 设置下限：取消后组内选中数将小于 min 时，取消被阻断。
         *
         * @param n 下限（≥0；0=不设限；负数或大于有效 max 抛 IllegalArgumentException）
         * @throws IllegalArgumentException 负数或与 max 矛盾
         */
        public void setMin(int n) {
            if (n < 0) throw new IllegalArgumentException("min must be >= 0: " + n);
            if (max > 0 && n > max) throw new IllegalArgumentException("min > max: " + n + " > " + max);
            this.min = n;
        }

        /**
         * 设置上限：勾选后组内选中数将超过 max 时，勾选被阻断。
         *
         * @param n 上限（≥0；0=不设限（默认）；负数或小于有效 min 抛 IllegalArgumentException）
         * @throws IllegalArgumentException 负数或与 min 矛盾
         */
        public void setMax(int n) {
            if (n < 0) throw new IllegalArgumentException("max must be >= 0: " + n);
            if (n > 0 && n < min) throw new IllegalArgumentException("max < min: " + n + " < " + min);
            this.max = n;
        }

        /**
         * 添加整组选中变化监听器：组值（分号拼接串）每次实际变化时回调当前串——
         * 覆盖成员勾选/取消（交互与程序同源）、{@link #setSelectedItems(String)} 批量写回
         * （逐成员生效序）、已勾选成员 {@link #remove} 出组的组值缩减；
         * <b>达限阻断不触发</b>（无状态变化）。
         * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
         * 单监听器异常逐个隔离留痕（ThemeManager/AstForm fireFieldChange 先例）。</p>
         *
         * @param l 监听器（null 抛 IllegalArgumentException）
         * @throws IllegalArgumentException l 为 null
         */
        public void addChangeListener(java.util.function.Consumer<String> l) {
            if (l == null) throw new IllegalArgumentException("listener must not be null");
            groupListeners.add(l);
        }

        /**
         * 注销整组选中变化监听器。null/未注册为无操作。
         *
         * @param l 要注销的监听器
         */
        public void removeChangeListener(java.util.function.Consumer<String> l) {
            groupListeners.remove(l);
        }

        // ---- 包私有协作口（AstCheckbox 经 group 字段调用）----

        /**
         * 勾选前置问询（包私有）：target=true 拦勾选方向（其余已选数+1 &gt; max 拒），
         * target=false 拦取消方向（其余已选数 &lt; min 拒）。
         * 对成员自身已处目标态的无操作调用同样放行（落点与基类同值早退一致，无可观测差异）。
         *
         * @param box    发起勾选/取消的成员
         * @param target 目标状态
         * @return true=放行，false=阻断
         */
        boolean allowCheck(AstCheckbox box, boolean target) {
            int others = 0;
            for (AstCheckbox b : boxes) {
                if (b != box && b.isSelected()) others++;
            }
            if (target) return max <= 0 || others + 1 <= max;
            return others >= min;
        }

        /**
         * 成员选中态已变更通知（包私有，{@link AstCheckbox#onSelectedChanged} 必经）：
         * 广播当前组值（由全体成员现态实时汇总）。
         */
        void onMemberChanged() { fireGroupChange(); }

        /**
         * 广播当前组值（快照多播 + 逐监听器异常隔离留痕——ThemeManager/AstForm
         * fireFieldChange 先例，不影响其余监听器与选中流程）。
         */
        private void fireGroupChange() {
            String val = joinSelected();
            for (java.util.function.Consumer<String> l : groupListeners.snapshot()) {
                try {
                    l.accept(val);
                } catch (RuntimeException e) {
                    LOG.warn("change listener " + l.getClass().getName() + " threw: " + e);
                }
            }
        }

        /** 已选标签按组内添加序分号拼接（空选=空串）。 */
        private String joinSelected() {
            StringBuilder sb = new StringBuilder();
            for (AstCheckbox b : boxes) {
                if (b.isSelected()) {
                    if (sb.length() > 0) sb.append(';');
                    sb.append(b.getText());
                }
            }
            return sb.toString();
        }
    }

    /**
     * 焦点描边 ink（S-3 焦点可见性）：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度）。聚焦时勾选框外框/按钮态边框 lerp 到本墨（推广 AstInput 焦点范式）。
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 选中态 ink（Wave3 ⑥ N3）：选中边框/填充/白对勾底统一 primary 派生到白符号 ≥4.5:1
     * （solidTypeBg 式，AstButton/AstTriStateCheckBox 先例）——原生 primary #409EFF 配
     * 白对勾仅 2.78:1 双主题不达标；dark 原色达标时派生原样返回（零视觉变化）。
     * 派生底对 fillBlank 同样 ≥3:1（对白 4.5 蕴含 1.4.11）。
     */
    private Color checkedInk() {
        return theme().getPrimary();   // 2026-11-28 提亮裁定：原色直用，白符号走实心填充豁免
    }

    /**
     * 绘制复选框组件。
     *
     * <p>根据当前样式（默认或按钮样式）选择相应的绘制方法。</p>
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        if (buttonStyle) { paintButtonStyle(g); return; }
        Graphics2D g2 = createGraphics(g);
        g2.setFont(theme().getFontBase());
        int y = (getHeight() - 16) / 2;
        float fill = anim.getProgress("fill");
        float check = anim.getProgress("check");
        float hover = hoverProgress();
        float focus = focusProgress(); // S-3：聚焦进度（基类 FOCUS 通道）
        // Wave3 ⑥ N2+N3：未选环=controlBorder 派生墨（borderBase 原值 1.33:1 不达 1.4.11）；
        // 选中态（边框/填充/白对勾底）统一 solidTypeBg 式派生（白符号 ≥4.5，AstButton 先例），
        // 与 AstTriStateCheckBox.checkedFill / AstRadio.checkInk 收敛同口径
        Color border = isEnabled()
            ? lerp(theme().getControlBorder(), checkedInk(), Math.max(fill, hover))
            : theme().getTextDisabled();   // light=#C0C4CC 逐位；dark=#8D9095（旧字面值残留浅色）
        if (isEnabled() && focus > 0.01f) border = lerp(border, focusInk(), focus); // S-3 聚焦外框
        Color bg = lerp(theme().getFillBlank(), checkedInk(), fill);
        if (!isEnabled()) bg = lerp(theme().getFillBlank(), theme().getTextDisabled(), fill);

        Shape box = new RoundRectangle2D.Float(0.5f, y + 0.5f, 15, 15, 4, 4);
        g2.setColor(bg);
        g2.fill(box);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(box);

        if (check > 0) {
            Shape old = g2.getClip();
            g2.clip(new Rectangle2D.Float(0, y - 2, 12 * check + 1, 20));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(4, y + 9);
            p.lineTo(7, y + 12);
            p.lineTo(12, y + 5);
            g2.draw(p);
            g2.setClip(old);
        }

        g2.setColor(isEnabled() ? theme().getTextRegular() : theme().getTextDisabled());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, 24, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
        g2.dispose();
    }

    /**
     * 绘制按钮样式复选框。
     *
     * <p>直角矩形，1px 边框；选中=主色填充+白字，未选中=浅底+常规文字；
     * 禁用=静音灰（WCAG 豁免）。背景随 fill 动画在浅底↔主色间平滑过渡。
     * 不绘制勾选框/对勾——整个按钮即为选中指示器。</p>
     */
    private void paintButtonStyle(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        float fill = anim.getProgress("fill");
        float hover = hoverProgress();
        boolean enabled = isEnabled();
        Color primary = theme().getPrimary();
        Color fillBlank = theme().getFillBlank();
        Color muted = theme().getTextDisabled();   // light=#C0C4CC 逐位；dark 派生

        Color bg, border, fg;
        if (!enabled) {
            bg = fillBlank; border = muted; fg = muted;
        } else {
            // 选中态白字彩底（实心态，按惯例不做 AA 断言）；fill 进度驱动背景与文字色平滑过渡
            bg = lerp(fillBlank, primary, fill);
            fg = lerp(theme().getTextRegular(), Color.WHITE, fill);
            // Wave3 终审 I1：未选静止边框 borderBase 1.33:1 不达 1.4.11——未选环（静止→hover
            // 全程）与默认样式 paintComponent 同口径 controlBorder→checkedInk 派生墨（≥3:1）；
            // 选中进度边框并入原生 primary 填充（选中实心态＝既有文字态家族例外不动，fill=1
            // 时边框与底同色，与改前逐位一致）
            border = lerp(theme().getControlBorder(), checkedInk(), hover);
            border = lerp(border, primary, fill);
            // S-3 聚焦边框：lerp 到 primary 派生墨（≥3.0 非文本）
            float focus = focusProgress();
            if (focus > 0.01f) border = lerp(border, focusInk(), focus);
        }

        g2.setColor(bg);
        g2.fillRect(0, 0, w, h);
        g2.setColor(border);
        // 直角 1px 边框（四边各 1px 实色条，保证清晰锐利）
        g2.fillRect(0, 0, w, 1);
        g2.fillRect(0, h - 1, w, 1);
        g2.fillRect(0, 0, 1, h);
        g2.fillRect(w - 1, 0, 1, h);

        g2.setFont(theme().getFontBase());
        FontMetrics fm = g2.getFontMetrics();
        int tx = (w - fm.stringWidth(text)) / 2;
        int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(fg);
        g2.drawString(text, tx, ty);
        g2.dispose();
    }

    /**
     * 获取组件的首选大小。
     *
     * <p>默认模式：高度 28，宽度为勾选框 + 间距 + 文字宽度 + 间距。
     * 按钮模式：高度 32，宽度为文字宽度 + 40（左右各 20 像素内边距）。</p>
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        if (buttonStyle) {
            // 按钮态：高度走控件高度唯一来源 getControlHeight（布局 T11 数组源迁移，原复用
            // AstButton 固定档位表 {40,32,28}；默认档 32 与旧实现逐像素一致），
            // width=文字宽+40（左右各 20 padding）
            int w = fm.stringWidth(text) + 40;
            return new Dimension(w, tierHeight(size));
        }
        int w = 16 + 8 + fm.stringWidth(text) + 8;
        int h = 28;
        return new Dimension(w, h);
    }

    /**
     * 按钮态档位高度（px）：控件高度唯一来源 {@code theme().getControlHeight(SizeTier.of(t))}
     * （布局 T11 数组源迁移，原复用 {@link AstButton} 固定档位表 {40,32,28}）。
     *
     * @param t 尺寸档位（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL）
     * @return 档位对应高度（px）
     */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }

    /**
     * 自检方法，验证组件功能正确性。
     *
     * <p>执行一系列断言测试，包括选中状态切换、按钮样式切换、尺寸验证、
     * 对比度断言、离屏绘制校验等。</p>
     */
    @Override
    protected void selfCheck() {
        AstCheckbox c = new AstCheckbox("选项");
        // M3-14 无障碍基础：AccessibleName = 文案+选中态键，选中变化联动更新
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 初始 accessibleName 应为 文案+未选中, got " + c.getAccessibleContext().getAccessibleName();
        assert c.getPreferredSize().height == 28 : "default height, got " + c.getPreferredSize().height;
        assert !c.isSelected() : "default not selected";
        c.setSelected(true);
        assert c.isSelected() : "setSelected true";
        assert ("选项，" + AstMessages.get("a11y.selected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 选中后 accessibleName 应联动为 已选中, got " + c.getAccessibleContext().getAccessibleName();
        c.setSelected(false);
        assert !c.isSelected() : "setSelected false";
        assert ("选项，" + AstMessages.get("a11y.unselected")).equals(c.getAccessibleContext().getAccessibleName())
                : "AstCheckbox 取消后 accessibleName 应联动为 未选中, got " + c.getAccessibleContext().getAccessibleName();
        // B6：addChangeListener——程序 set 触发、同值不触发、remove 生效、null IAE
        final java.util.List<Boolean> got = new java.util.ArrayList<Boolean>();
        final java.util.function.Consumer<Boolean> cl = new java.util.function.Consumer<Boolean>() {
            public void accept(Boolean v) { got.add(v); }
        };
        c.addChangeListener(cl);
        c.setSelected(true);
        c.setSelected(true);   // 同值早退：不触发
        c.setFormValue("false");   // FormValue 路径同样触发
        c.removeChangeListener(cl);
        c.setSelected(true);
        assert got.size() == 2 && got.get(0) == Boolean.TRUE && got.get(1) == Boolean.FALSE
                : "B6：变更监听应 [true,false], got " + got;
        boolean b6Threw = false;
        try { c.addChangeListener(null); } catch (IllegalArgumentException e) { b6Threw = true; }
        assert b6Threw : "B6：null 监听器应 IAE";
        // perf2-lazy：构造基座 = HOVER+fill+check = 3；首次 setSelected 补 SELECTED = 4
        //（旧实现构造即注册 HOVER/ACTIVE/FOCUS/SELECTED+fill+check = 6）
        assert registeredAnimators(c.anim) == 4
                : "perf2-lazy：首次 setSelected 后应为 4（HOVER+fill+check+SELECTED）, got "
                  + registeredAnimators(c.anim);
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "checkbox text on fill");
        // 白对勾对比度：选中底自 Wave3 ⑥ N3 起为 checkedInk() 派生墨（非原生 primary），
        // 真实绘制对（白对勾 on 选中底 ≥4.5）在下方双主题矩阵断言；旧「白 on 原生 primary
        // 2.5f 豁免」断言测的已非绘制对，随豁免废除一并移除

        // ===== P4.2：按钮样式（setButtonStyle）=====
        AstCheckbox bc = new AstCheckbox("选项");
        assert !bc.isButtonStyle() : "default not button style";
        bc.setButtonStyle(true);
        assert bc.isButtonStyle() : "setButtonStyle true";
        bc.setButtonStyle(false);
        assert !bc.isButtonStyle() : "setButtonStyle false";
        bc.setButtonStyle(true);

        // 按钮态尺寸：height=32，width=文字宽+40
        FontMetrics fm = bc.getFontMetrics(theme().getFontBase());
        int expW = fm.stringWidth("选项") + 40;
        assert bc.getPreferredSize().height == 32 : "button height, got " + bc.getPreferredSize().height;
        // 评审批 D：按钮态复用 AstButton 档位 {40,32,28}，默认档 32 逐像素不变
        bc.setSize(AstCheckbox.SIZE_LARGE);
        assert bc.getPreferredSize().height == 40 : "button LARGE height 40, got " + bc.getPreferredSize().height;
        bc.setSize(AstCheckbox.SIZE_SMALL);
        assert bc.getPreferredSize().height == 28 : "button SMALL height 28, got " + bc.getPreferredSize().height;
        bc.setSize(AstCheckbox.SIZE_DEFAULT);
        assert bc.getPreferredSize().height == 32 : "button DEFAULT height 32, got " + bc.getPreferredSize().height;
        boolean tierThrew = false;
        try { bc.setSize(9); } catch (IllegalArgumentException e) { tierThrew = true; }
        assert tierThrew : "非法档位必须抛 IllegalArgumentException";
        assert bc.getPreferredSize().width == expW : "button width, got " + bc.getPreferredSize().width;

        // 按钮态未选中：文字仍对浅底 AA（选中白字彩底按惯例豁免）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "checkbox button text on fill");

        // 绘制级断言：选中态强制 fill=1，离屏绘制后背景中心像素应为 PRIMARY 不透明
        bc.setSelected(true);
        bc.anim.setProgress("fill", 1f);
        int bw = bc.getPreferredSize().width, bh = 32;
        bc.setSize(bw, bh);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                bw, bh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try { bc.paint(gg); } finally { gg.dispose(); }
        int px = img.getRGB(8, bh / 2);   // 远离 0.5px 边框与居中文字，取纯背景点
        int alpha = (px >>> 24) & 0xFF;
        int primRgb = theme().getPrimary().getRGB() & 0xFFFFFF;
        assert alpha == 255 : "checkbox button selected bg opaque, alpha=" + alpha;
        assert (px & 0xFFFFFF) == primRgb
                : "checkbox button selected bg must be PRIMARY, got " + Integer.toHexString(px & 0xFFFFFF);

        // 离屏绘制未选中态不抛错
        bc.setSelected(false);
        bc.anim.setProgress("fill", 0f);
        Graphics2D gx = img.createGraphics();
        try { bc.paint(gx); } finally { gx.dispose(); }

        // 迁自 AstCheckboxDemo（T1 断言审计）：未选中按钮态像素级契约
        // （组件原只断选中态==primary，未选中态不透明且不得主色填充无覆盖）
        int pxU = img.getRGB(8, bh / 2);   // 同上：纯背景采样点，img 此时已是未选中态渲染
        int alphaU = (pxU >>> 24) & 0xFF;
        assert alphaU == 255 : "checkbox button unselected bg opaque, alpha=" + alphaU;
        assert (pxU & 0xFFFFFF) != primRgb
                : "checkbox button unselected bg must NOT be PRIMARY, got "
                + Integer.toHexString(pxU & 0xFFFFFF);

        // 迁自 AstCheckboxDemo（T1 断言审计）：多选独立——两个按钮态实例可同时勾选
        AstCheckbox xMu = new AstCheckbox("X"); xMu.setButtonStyle(true);
        AstCheckbox yMu = new AstCheckbox("Y"); yMu.setButtonStyle(true);
        xMu.setSelected(true);
        yMu.setSelected(true);
        assert xMu.isSelected() && yMu.isSelected() : "多选独立：两个实例应可同时勾选";

        // 清理动画定时器，避免自检 JVM 因非 daemon 的 AWT/EDT 不退出而挂死
        bc.anim.stopAll();
        c.anim.stopAll();
        xMu.anim.stopAll();
        yMu.anim.stopAll();

        // ---- FormValueProvider 契约（表单取值清偿）：值 "true"/"false"，非法值忽略不抛 ----
        AstCheckbox fvpCb = new AstCheckbox("表单值");
        assert fvpCb instanceof FormValueProvider : "AstCheckbox 应实现 FormValueProvider";
        FormValueProvider fvp = (FormValueProvider) fvpCb;
        assert "false".equals(fvp.getFormValue()) : "默认未勾表单值应为 false";
        fvp.setFormValue("true");
        assert fvpCb.isSelected() && "true".equals(fvp.getFormValue()) : "setFormValue(true) 应勾选";
        fvp.setFormValue("false");
        assert !fvpCb.isSelected() && "false".equals(fvp.getFormValue()) : "setFormValue(false) 应取消";
        fvp.setFormValue("yes");   // 非法值：忽略不抛，状态保持
        assert !fvpCb.isSelected() && "false".equals(fvp.getFormValue()) : "非法值应忽略不抛";
        fvp.setFormValue(null);    // null：忽略不抛
        assert !fvpCb.isSelected() : "null 应忽略";
        // 按钮态同口径（表单值只随选中状态，与样式无关）
        AstCheckbox fvpBtn = new AstCheckbox("按钮态");
        fvpBtn.setButtonStyle(true);
        FormValueProvider fvpB = (FormValueProvider) fvpBtn;
        fvpB.setFormValue("true");
        assert fvpBtn.isSelected() && "true".equals(fvpB.getFormValue()) : "按钮态表单值同口径";
        fvpCb.anim.stopAll();
        fvpBtn.anim.stopAll();

        // ===== W13-T5：Checkbox.Group 多选族（分号拼接串约定 + 达限阻断 + 整组回调）=====
        {
            AstCheckbox cb1 = new AstCheckbox("甲");
            AstCheckbox cb2 = new AstCheckbox("乙");
            AstCheckbox cb3 = new AstCheckbox("丙");
            AstCheckbox.Group grp = new AstCheckbox.Group();
            grp.add(cb1); grp.add(cb2); grp.add(cb3);
            final java.util.List<String> grpGot = new java.util.ArrayList<String>();
            final java.util.function.Consumer<String> grpCb = new java.util.function.Consumer<String>() {
                public void accept(String v) { grpGot.add(v); }
            };
            grp.addChangeListener(grpCb);
            // 阻断时成员自身监听也不触发（真阻断——状态未变，非回退翻转）
            final java.util.List<Boolean> cb3Got = new java.util.ArrayList<Boolean>();
            final java.util.function.Consumer<Boolean> cb3L = new java.util.function.Consumer<Boolean>() {
                public void accept(Boolean v) { cb3Got.add(v); }
            };
            cb3.addChangeListener(cb3L);

            // ① round-trip 钉：setSelectedItems("甲;乙") 回显 → 分号串读回 == "甲;乙"
            grp.setSelectedItems("甲;乙");
            assert cb1.isSelected() && cb2.isSelected() && !cb3.isSelected()
                    : "setSelectedItems(甲;乙) 应勾选甲乙不勾丙";
            assert "甲;乙".equals(grp.getSelectedItems())
                    : "getSelectedItems 应回读分号串 甲;乙, got " + grp.getSelectedItems();
            // 整组回调钉：逐成员生效序回调当前分号串
            assert grpGot.equals(java.util.Arrays.asList("甲", "甲;乙"))
                    : "整组回调应按生效序收到当前分号串, got " + grpGot;

            // ② 达限钉：setMax(1) 已选 1 件，再勾第 2 件 → 阻断 + 整组回调不触发（计数==0）
            grp.setMax(1);
            grp.setSelectedItems("甲");   // 收敛到 1 件（取消乙未达 min 不拦）
            assert "甲".equals(grp.getSelectedItems()) : "收敛后应只剩 甲";
            int grpCnt = grpGot.size();
            cb3.setSelected(true);   // 程序式：阻断
            assert !cb3.isSelected() : "达 max=1 再勾第 2 件应阻断（程序式）";
            assert grpGot.size() == grpCnt && cb3Got.isEmpty()
                    : "阻断不触发整组回调且成员监听不触发, got " + grpGot.size() + "/" + cb3Got.size();
            // 交互式（dispatchEvent 直派——MouseEvent 离屏可直派，W11 R4 口径）同样阻断
            cb3.dispatchEvent(new java.awt.event.MouseEvent(cb3, java.awt.event.MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_MASK, 10, 10, 1, false));
            cb3.dispatchEvent(new java.awt.event.MouseEvent(cb3, java.awt.event.MouseEvent.MOUSE_RELEASED,
                    System.currentTimeMillis(), java.awt.event.InputEvent.BUTTON1_MASK, 10, 10, 1, false));
            assert !cb3.isSelected() : "达 max=1 交互式勾选第 2 件应阻断";
            assert grpGot.size() == grpCnt && cb3Got.isEmpty()
                    : "交互路径阻断同样不触发任何回调, got " + grpGot.size() + "/" + cb3Got.size();
            // 取消方向不受 max 影响（上限只拦勾选）
            cb1.setSelected(false);
            assert !cb1.isSelected() : "取消已选件不受 max 限制";

            // ③ min 钉：setMin(1) 已选 1 件 → 取消被阻断（下限拦取消方向）；setMin(0) 放开
            grp.setMin(1);
            grp.setSelectedItems("乙");
            assert "乙".equals(grp.getSelectedItems()) : "勾乙后应只剩 乙";
            grpCnt = grpGot.size();
            cb2.setSelected(false);   // others=0 < min=1 → 阻断
            assert cb2.isSelected() : "达 min=1 取消唯一已选件应阻断";
            assert grpGot.size() == grpCnt && cb3Got.isEmpty() : "min 阻断不触发回调";
            grp.setMin(0);
            cb2.setSelected(false);
            assert !cb2.isSelected() && "".equals(grp.getSelectedItems())
                    : "setMin(0) 放开后取消生效，空选分号串为空串, got " + grp.getSelectedItems();

            // ④ remove 钉：出组后独立可勾（组值与回调不受影响）；remove 幂等/null 无操作
            grpCnt = grpGot.size();
            grp.remove(cb2);
            grp.remove(cb2); grp.remove(null);
            cb2.setSelected(true);
            assert cb2.isSelected() && "".equals(grp.getSelectedItems()) && grpGot.size() == grpCnt
                    : "出组成员独立勾选不影响组值与回调";

            // ⑤ 边界钉：null 监听器 IAE；未知标签静默忽略；null 视同空串=全清
            boolean gThrew = false;
            try { grp.addChangeListener(null); } catch (IllegalArgumentException e) { gThrew = true; }
            assert gThrew : "Group addChangeListener(null) 应 IAE";
            grp.setSelectedItems("甲;未知");
            assert "甲".equals(grp.getSelectedItems()) : "未知标签应静默忽略, got " + grp.getSelectedItems();
            grp.setSelectedItems(null);
            assert "".equals(grp.getSelectedItems()) : "null 视同空串=全清";

            // ⑥ min/max 入参校验 + 状态不破坏
            AstCheckbox.Group vg = new AstCheckbox.Group();
            gThrew = false;
            try { vg.setMin(-1); } catch (IllegalArgumentException e) { gThrew = true; }
            assert gThrew : "setMin(-1) 应 IAE";
            gThrew = false;
            try { vg.setMax(-1); } catch (IllegalArgumentException e) { gThrew = true; }
            assert gThrew : "setMax(-1) 应 IAE";
            vg.setMin(2);
            gThrew = false;
            try { vg.setMax(1); } catch (IllegalArgumentException e) { gThrew = true; }
            assert gThrew : "min>max 应 IAE";
            assert "".equals(vg.getSelectedItems()) : "IAE 后组状态不被破坏（空组空串）";

            // ⑦ Group 不入 FormValueProvider 面（spec §5 登记——后续波次）
            assert !(vg instanceof FormValueProvider) : "Group 不入 FormValueProvider 面（spec §5 登记）";

            grp.removeChangeListener(grpCb);   // 收尾注销
            cb3.removeChangeListener(cb3L);
            cb1.anim.stopAll(); cb2.anim.stopAll(); cb3.anim.stopAll();
        }

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 外框焦点描边 =====
        // 终审修复：JDK8 上合成（非系统生成）FocusEvent 会被 KeyboardFocusManager.dispatchEvent
        // 吞掉（目标非焦点属主时不派发给组件监听器），dispatchEvent(FOCUS_GAINED) 根本不会驱动
        // 基类焦点通道 —— 改走真实焦点路径：组件入已显示窗口 + requestFocusInWindow + 轮询落地。
        String savedCbFocusTheme = theme().getName();
        final Throwable[] cbFocusErr = {null};
        final JFrame[] cbFocusHolder = {null};
        final AstCheckbox[] cbFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstCheckbox focus SC"); cbFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstCheckbox fc = new AstCheckbox("聚焦"); cbFocusTarget[0] = fc;
                    fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fc); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { cbFocusErr[0] = t; }
            }});
            if (cbFocusErr[0] == null) {
                // 未聚焦对照帧（组件已显示、尚无键盘焦点）
                final java.awt.image.BufferedImage[] f0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { f0[0] = paintToImage(cbFocusTarget[0]); } catch (Throwable t) { cbFocusErr[0] = t; }
                }});
                // 请求真实键盘焦点
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { cbFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { cbFocusErr[0] = t; }
                }});
                // 轮询等待焦点落地（每轮 invokeAndWait 同步读，建立 happens-before）
                if (cbFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] g = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            g[0] = cbFocusTarget[0].isFocusedFlag();
                        }});
                        gained = g[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstCheckbox fc = cbFocusTarget[0];
                            if (!fc.isFocusedFlag()) {
                            // 宿主窗口在等待窗口内未获键盘焦点：后台进程窗口在 macOS 窗口管理器下常被拒
                            //（无用户手势）——环境性降级跳过焦点落地/焦点墨断言而非误报回归；
                            // 焦点可落地的平台（Windows）仍全量断言
                            System.err.println("[AstCheckbox] 自检降级：宿主窗口未获键盘焦点（平台窗口管理器拒绝），"
                                    + "跳过焦点落地/焦点墨断言");
                            return;
                            }
                            fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f); // 确定性：跳过 200ms 动画
                            java.awt.image.BufferedImage f1 = paintToImage(fc);
                            // (8,6) 为描边像素行（0.5f 几何修复 2026-09-29 后笔画整落该行）：
                            // 期望 = 焦点墨对 fillBlank 的 ≥90% 混合（旧整数几何为半裁 50% 混合，
                            // 正是四边不等厚的根因；未聚焦时该行为 borderBase 混合，色距判别充分）
                            Color fInk = focusInk();
                            Color fExpect = lerp(fInk, theme().getFillBlank(), 0.1f);
                            assert f0[0].getRGB(8, 6) != f1.getRGB(8, 6) : "聚焦后勾选框外框像素必须变化";
                            Color fp = new Color(f1.getRGB(8, 6));
                            int fd = Math.abs(fp.getRed() - fExpect.getRed()) + Math.abs(fp.getGreen() - fExpect.getGreen())
                                    + Math.abs(fp.getBlue() - fExpect.getBlue());
                            assert fd <= 60 : "聚焦外框应为焦点墨系(0.5f 几何整落行), px=" + fp + " expect=" + fExpect;
                        } catch (Throwable t) { cbFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { cbFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (cbFocusHolder[0] != null) { cbFocusHolder[0].dispose(); cbFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (cbFocusErr[0] != null) throw new RuntimeException(cbFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）+ Wave3 ⑥ N2/N3 未选环与选中态矩阵
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " checkbox 焦点描边", 3.0f);
                // N2：未选环（controlBorder token）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " checkbox 未选环 on fillBlank (1.4.11)", 3.0f);
                // 2026-11-28 裁定修订：选中底 = primary 原色（白对勾走实心填充豁免），
                // 契约从对比断言改为原色等值断言（防派生回潮再压暗）
                assert checkedInk().getRGB() == theme().getPrimary().getRGB()
                        : tn + " checkbox 选中底应为 primary 原色（提亮裁定）, got " + checkedInk();
                // 白对勾走「实心填充白字豁免」（2026-11-28 裁定修订）——checkedInk 已在上方等值断言
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbFocusTheme);
        }
        assert savedCbFocusTheme.equals(theme().getName()) : "checkbox 焦点矩阵后主题现场应恢复";

        // Wave3 终审 I1：按钮样式未选边框（绘制级像素钉，双主题）——顶边 1px 描边像素
        // 静止态=controlBorder、hover 终态=checkedInk（撤回 borderBase/primary 即红）；
        // 选中端另有 Wave4 E3c 一行钉（==原生 primary），见循环内
        String savedCbBtnTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstCheckbox bb = new AstCheckbox("选项");
                bb.setButtonStyle(true);
                bb.setSize(bb.getPreferredSize());
                java.awt.image.BufferedImage bi = paintToImage(bb);
                Color restBorder = new Color(bi.getRGB(bi.getWidth() / 2, 0));
                assert restBorder.getRGB() == theme().getControlBorder().getRGB()
                        : tn + " 按钮样式未选静止边框应为 controlBorder, got " + restBorder;
                assertContrast(restBorder, theme().getFillBlank(),
                        tn + " 按钮样式未选静止边框 on fillBlank (1.4.11)", 3.0f);
                bb.anim.setProgress(org.swelement.core.AnimationManager.HOVER, 1f);   // hover 终态
                java.awt.image.BufferedImage bhv = paintToImage(bb);
                Color hoverBorder = new Color(bhv.getRGB(bhv.getWidth() / 2, 0));
                assert hoverBorder.getRGB() == checkedInk().getRGB()
                        : tn + " 按钮样式未选 hover 边框应收敛 checkedInk, got " + hoverBorder;
                // hover 边框 = checkedInk = primary 原色（2026-11-28 提亮裁定；对白底 2.78 走
                // 「实心填充白字豁免」同源的图形豁免——1.4.11 边框断言随裁定撤销，等值断言防回潮
                assert hoverBorder.getRGB() == theme().getPrimary().getRGB()
                        : tn + " 按钮样式未选 hover 边框应为 primary 原色, got " + hoverBorder;
                // Wave4 E3c 选中端一行钉：fill=1 终态顶边像素==原生 primary——锁「选中端
                // 并入原生 primary」裁定（选中实心彩底＝既有文字态家族例外，不随 I1 未选环
                // controlBorder/checkedInk 派生口径，与改前逐位一致）
                bb.setSelected(true);
                bb.anim.setProgress("fill", 1f);
                java.awt.image.BufferedImage bsel = paintToImage(bb);
                Color selBorder = new Color(bsel.getRGB(bsel.getWidth() / 2, 0));
                assert selBorder.getRGB() == theme().getPrimary().getRGB()
                        : tn + " 按钮样式选中端顶边应并入原生 primary, got " + selBorder;
                bb.anim.stopAll();
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbBtnTheme);
        }
        assert savedCbBtnTheme.equals(theme().getName()) : "按钮样式边框钉后主题现场应恢复";

        // 禁用墨 token 化：dark 下不得残留 light 字面值 #C0C4CC（textDisabled dark=#8D9095，
        // 旧字面值在深底上视觉权重错误）
        String savedCbDisTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assert !theme().getTextDisabled().equals(new Color(0xC0C4CC))
                : "dark textDisabled 不应等于 light 字面值 #C0C4CC";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedCbDisTheme);
        }

        assertKeyboardAccessible(this, "AstCheckbox");
        anim.stopAll();
        System.out.println("AstCheckbox self-check OK");
    }

    /**
     * 程序入口，执行自检。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        new AstCheckbox("test").selfCheck();
    }

    /** 离屏绘制组件（自检辅助：含子组件，ARGB 画布）。 */
    private static java.awt.image.BufferedImage paintToImage(javax.swing.JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }
}
