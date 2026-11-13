package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * 三态复选框 — FlatLaf/Radiance TriStateCheckBox 的 Swing 自绘实现（mac 批 3）。
 * <p>
 * 三态循环：{@link State#UNSELECTED} → {@link State#INDETERMINATE} → {@link State#SELECTED} →
 * {@link State#UNSELECTED}。点击（鼠标释放 / Space / Enter / {@link #doClick()}）按此顺序循环；
 * 也可通过 {@link #setState(State)} 直接设置任意状态。
 * <p>
 * <b>视觉：</b>
 * <ul>
 *   <li>未选：主题 {@code fillBlank} 底 + {@code borderBase} 圆角描边，无符号</li>
 *   <li>半选（indeterminate）：填充"加深 primary"底 + 白色短横线（macOS 混选语义）</li>
 *   <li>选中：填充"加深 primary"底 + 白色对勾</li>
 *   <li>符号与填充走 180ms alpha 过渡（check/dash 双通道），切换无跳变</li>
 * </ul>
 * <p>
 * <b>对比度（WCAG 2.1 AA）：</b>对勾/横线为白色符号，若直接画在主题 primary 上
 * （如浅色主题 #409EFF 上白色仅 2.55:1）不达标，因此填充底色由
 * {@code theme().getPrimary()} 程序化加深（逐级 ×0.9）直至白符号对比度 ≥ 4.5:1，
 * 保持主题派生、跨主题（含 element-dark）成立；selfCheck 逐符号断言。
 * 禁用态灰化不画符号，属 WCAG 1.4.3 豁免的 disabled 场景（同 AstCloseButton）。
 * <p>
 * <b>交互：</b>继承 {@link AstInteractiveComponent} 复用 hover/active/focus 动画与键盘可达；
 * 非切换模式（{@link #isToggleMode()} = false，基类二值 selected 翻转不适用三态），
 * 状态循环在 {@link #onActionPerformed()} 中驱动。
 * <p><b>表单值契约（W9）：</b>{@code getFormValue()} 三态枚举字符串——"true"（SELECTED）/
 * "false"（UNSELECTED）/"null"（INDETERMINATE）；{@code setFormValue(String)} 按字符串映射
 * 三态，未知串（含 null）映射 null 态（INDETERMINATE），不抛。
 */
public class AstTriStateCheckBox extends AstInteractiveComponent implements FormValueProvider, FormInvalidMarker {

    /** 三态枚举：未选 / 半选（indeterminate）/ 选中 */
    public enum State { UNSELECTED, INDETERMINATE, SELECTED }

    /** 方框边长（px），与 AstCheckbox 一致 */
    static final int BOX = 16;
    /** 组件四周留白（px）。评审批 D S-14 热区：整体首选 24×24（框 16 + 透明垫 4），
     *  原 20×20 低于 WCAG 2.5.8 热区下限；视觉方框仍 16px 居中不变。 */
    private static final int INSET = 4;

    /** 当前状态 */
    private State state = State.UNSELECTED;
    /** W9 表单校验无效标志（setInvalid）：1px invalidInk 边框（DatePicker setInvalid 先例）。 */
    private boolean invalid = false;

    /**
     * 构造三态复选框，初始状态为 {@link State#UNSELECTED}。
     */
    public AstTriStateCheckBox() {
        super();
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
     * M3-14 无障碍基础：AccessibleName = 选中态键（无标签文案，三态各用
     * a11y.unselected / a11y.partial / a11y.selected），构造与 setState 处联动更新。
     */
    private void updateAccessibleName() {
        String key = state == State.SELECTED ? "a11y.selected"
                : state == State.INDETERMINATE ? "a11y.partial" : "a11y.unselected";
        getAccessibleContext().setAccessibleName(AstMessages.get(key));
    }

    /**
     * 初始化：注册对勾（check）与横线（dash）两条 alpha 过渡动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        // 自绘焦点描边即本组件焦点指示（S-3 锚定），关闭基类统一焦点环避免双环
        setFocusRingEnabled(false);
        anim.register("check", theme().getAnimFast(), Easing::easeInOut); // S-10：勾选微反馈=fast（原 180）
        anim.register("dash", theme().getAnimFast(), Easing::easeInOut);
    }

    /**
     * 三态复选框不走基类二值 selected 翻转：点击循环在
     * {@link #onActionPerformed()} 中按三态顺序推进。
     */
    @Override
    protected boolean isToggleMode() { return false; }

    // ==================== 状态 API ====================

    /**
     * 获取当前状态。
     *
     * @return 当前三态，不为 null
     */
    public State getState() { return state; }

    /**
     * 直接设置状态（绕过点击循环）。null 视为空操作。
     * 状态变化时对勾/横线做 alpha 过渡并通知 ItemListener
     * （SELECTED 映射为 ItemEvent.SELECTED，其余映射为 DESELECTED）。
     *
     * @param s 目标状态，null 忽略
     */
    public void setState(State s) {
        if (s == null || s == state) return;
        state = s;
        updateAccessibleName();   // M3-14：三态变化联动 AccessibleName
        syncMarkAnimations();
        fireItemStateChanged(s == State.SELECTED);
    }

    /**
     * 是否处于选中态。
     * 覆写基类二值语义：仅 {@link State#SELECTED} 返回 true。
     */
    @Override
    public boolean isSelected() { return state == State.SELECTED; }

    /**
     * 是否处于半选（indeterminate）态。
     *
     * @return true 表示半选
     */
    public boolean isIndeterminate() { return state == State.INDETERMINATE; }

    /**
     * 兼容基类二值 API：true 映射 {@link State#SELECTED}，false 映射 {@link State#UNSELECTED}。
     * 需要表达半选时请使用 {@link #setState(State)}。
     *
     * @param selected true 选中，false 取消选中
     */
    @Override
    public void setSelected(boolean selected) {
        setState(selected ? State.SELECTED : State.UNSELECTED);
    }

    /**
     * 点击循环推进：UNSELECTED → INDETERMINATE → SELECTED → UNSELECTED。
     * 鼠标释放与键盘激活（Space/Enter）共用基类 performAction 路径到达此处。
     */
    @Override
    protected void onActionPerformed() {
        State next = State.values()[(state.ordinal() + 1) % State.values().length];
        setState(next);
    }

    /** 同步符号动画通道：选中 → check 淡入，半选 → dash 淡入，其余淡出。 */
    private void syncMarkAnimations() {
        anim.goTo("check", state == State.SELECTED ? 1f : 0f);
        anim.goTo("dash", state == State.INDETERMINATE ? 1f : 0f);
    }

    // ==================== W9 表单集成（FormValueProvider / FormInvalidMarker） ====================

    /**
     * 获取表单值（W9 表单值契约）：三态枚举字符串——"true"（SELECTED）/"false"（UNSELECTED）/
     * "null"（INDETERMINATE）。
     *
     * @return 三态机器格式串
     */
    @Override public String getFormValue() {
        return state == State.SELECTED ? "true" : state == State.UNSELECTED ? "false" : "null";
    }

    /**
     * 设置表单值（W9）：按字符串映射三态——"true"→SELECTED、"false"→UNSELECTED、
     * 其余（"null"、null 与未知串）→INDETERMINATE（null 态），不抛
     * （reset 回填宽容口径——未知串→null 态）。
     *
     * @param v 表单值字符串
     */
    @Override public void setFormValue(String v) {
        if ("true".equals(v)) setState(State.SELECTED);
        else if ("false".equals(v)) setState(State.UNSELECTED);
        else setState(State.INDETERMINATE);
    }

    /** invalid 边框 ink（W9，DatePicker 同口径）：danger 派生到对 fillBlank ≥3.0:1（1.4.11）。 */
    private Color invalidInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getDanger(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 设置校验无效状态（W9，DatePicker setInvalid 先例）：1px invalidInk 边框，false 移除。
     *
     * @param inv true 亮红框，false 恢复正常
     */
    @Override public void setInvalid(boolean inv) {
        this.invalid = inv;
        setBorder(inv ? BorderFactory.createLineBorder(invalidInk(), 1) : null);
        repaint();
    }

    // ==================== 颜色 ====================

    /**
     * 计算符号底色：从主题 primary 出发逐级加深（×0.9），直至白色符号对比度 ≥ 4.5:1。
     * primary 本身达标（深色主题）时原样返回，不改变视觉。
     *
     * @return 加深后的填充底色
     */
    private Color checkedFill() {
        Color c = theme().getPrimary();
        int guard = 0;
        while (contrastRatio(Color.WHITE, c) < 4.5f && guard++ < 12) {
            c = new Color(Math.max(0, Math.round(c.getRed() * 0.9f)),
                    Math.max(0, Math.round(c.getGreen() * 0.9f)),
                    Math.max(0, Math.round(c.getBlue() * 0.9f)));
        }
        return c;
    }

    // ==================== 绘制 ====================

    /**
     * 返回首选尺寸：方框 16px + 四周 4px 透明垫 = 24×24（评审批 D S-14 热区下限）。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(BOX + INSET * 2, BOX + INSET * 2); }

    /**
     * 最小尺寸 = 首选尺寸（三态复选框不压缩）。
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    /**
     * 绘制三态复选框：圆角方框 + 状态符号（对勾/短横线），符号 alpha 随动画过渡。
     */
    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        int x = (w - BOX) / 2, y = (h - BOX) / 2;
        int arc = Math.max(4, theme().getRadiusSmall() * 2);
        RoundRectangle2D box = new RoundRectangle2D.Float(x, y, BOX, BOX, arc, arc);

        boolean enabled = isEnabled();
        float check = enabled ? anim.getProgress("check") : 0f;
        float dash = enabled ? anim.getProgress("dash") : 0f;

        // 底色：启用时按状态在 fillBlank ↔ 加深 primary 间插值（取 check/dash 较大者）；
        // 禁用态灰化（fillBase 底，同 AstCheckbox disabled 处理）
        float fill = Math.max(check, dash);
        Color bg = enabled
                ? lerp(theme().getFillBlank(), checkedFill(), fill)
                : theme().getFillBase();
        g2.setColor(bg);
        g2.fill(box);

        // 符号：仅启用且对应 alpha > 0 时绘制；禁用态不画符号（避免低对比度灰符号）
        if (enabled) {
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (check > 0f) {
                g2.setColor(new Color(255, 255, 255, Math.round(255 * check)));
                drawCheck(g2, x, y);
            }
            if (dash > 0f) {
                g2.setColor(new Color(255, 255, 255, Math.round(255 * dash)));
                drawDash(g2, x, y);
            }
        }

        // 描边：跟随底色（未选时 controlBorder 派生墨——Wave3 ⑥ N2：borderBase 原值对白底
        // 1.33:1 不达 1.4.11，与 AstCheckbox/AstTree 复选未选环同 token 收敛；选中/半选时随
        // 填充色保持锐利）；聚焦时 lerp 到焦点墨
        float focus = focusProgress(); // S-3 焦点可见性
        // hover 时边框向 checkedFill 过渡（评审轻微-7：同族 AstCheckbox 的 hover 反馈漏接）
        Color border = enabled
                ? lerp(theme().getControlBorder(), checkedFill(), Math.max(fill, hoverProgress()))
                : theme().getBorderBase();
        if (enabled && focus > 0.01f) border = lerp(border, focusInk(), focus);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(box);
        g2.dispose();
    }

    /**
     * 焦点描边 ink（S-3 焦点可见性）：primary 派生到对 fillBlank ≥3.0:1（WCAG 1.4.11
     * 非文字对比度）。聚焦时外框 lerp 到本墨。
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /** 画对勾（短臂折线，16px 盒内居中）。 */
    private void drawCheck(Graphics2D g2, int x, int y) {
        int[] px = { x + 4, x + 7, x + 12 };
        int[] py = { y + 8, y + 11, y + 5 };
        for (int i = 0; i < 2; i++) {
            g2.drawLine(px[i], py[i], px[i + 1], py[i + 1]);
        }
    }

    /**
     * 画半选短横线：2px 高圆角条（macOS 混选样式）。
     * 整数像素边界内填充保证符号核心为纯白（描边线落在像素边界上会因 AA 丢失纯白核心）。
     */
    private void drawDash(Graphics2D g2, int x, int y) {
        g2.fill(new RoundRectangle2D.Float(x + 4, y + BOX / 2 - 1, BOX - 8, 2, 2, 2));
    }

    // ==================== 自检 ====================

    /**
     * 自检（四组断言 + 对比度 + 键盘可达）：
     * ① 点击循环顺序 UNSELECTED → INDETERMINATE → SELECTED → UNSELECTED（doClick 真实动作路径）；
     * ② setState 直设 / isSelected / isIndeterminate / setSelected 兼容映射 / null 忽略 / ItemListener；
     * ③ 绘制级断言（离屏渲染：选中白对勾、半选白横线、未选无填充、禁用无符号）；
     * ④ 对比度（白对勾/白横线 vs 加深 primary 底 ≥ 4.5:1，含 element-dark 跨主题）。
     */
    @Override
    protected void selfCheck() {
        AstTriStateCheckBox cb = this;

        // ---- 组①：点击循环顺序 ----
        // M3-14 无障碍基础：AccessibleName = 三态键，setState/点击循环联动更新
        assert AstMessages.get("a11y.unselected").equals(cb.getAccessibleContext().getAccessibleName())
                : "TriState 初始 accessibleName 应为 未选中, got " + cb.getAccessibleContext().getAccessibleName();
        cb.setState(State.UNSELECTED);
        assert cb.getState() == State.UNSELECTED : "初始应为 UNSELECTED";
        cb.doClick();
        assert cb.getState() == State.INDETERMINATE
                : "第 1 次点击应为 INDETERMINATE, got " + cb.getState();
        assert AstMessages.get("a11y.partial").equals(cb.getAccessibleContext().getAccessibleName())
                : "半选后 accessibleName 应联动为 a11y.partial, got " + cb.getAccessibleContext().getAccessibleName();
        cb.doClick();
        assert cb.getState() == State.SELECTED
                : "第 2 次点击应为 SELECTED, got " + cb.getState();
        assert AstMessages.get("a11y.selected").equals(cb.getAccessibleContext().getAccessibleName())
                : "选中后 accessibleName 应联动为 a11y.selected, got " + cb.getAccessibleContext().getAccessibleName();
        cb.doClick();
        assert cb.getState() == State.UNSELECTED
                : "第 3 次点击应回到 UNSELECTED, got " + cb.getState();
        assert AstMessages.get("a11y.unselected").equals(cb.getAccessibleContext().getAccessibleName())
                : "回未选后 accessibleName 应联动为 a11y.unselected, got " + cb.getAccessibleContext().getAccessibleName();
        assert !cb.isSelected() && !cb.isIndeterminate() : "UNSELECTED 态两个布尔均 false";

        // ---- 组②：setState 直设与布尔语义 ----
        cb.setState(State.INDETERMINATE);
        assert cb.isIndeterminate() && !cb.isSelected()
                : "INDETERMINATE: isIndeterminate=true, isSelected=false";
        cb.setState(State.SELECTED);
        assert cb.isSelected() && !cb.isIndeterminate()
                : "SELECTED: isSelected=true, isIndeterminate=false";
        cb.setState(State.SELECTED); // 幂等
        assert cb.getState() == State.SELECTED : "setState 幂等";
        cb.setState(null);
        assert cb.getState() == State.SELECTED : "setState(null) 应忽略";
        cb.setSelected(false);
        assert cb.getState() == State.UNSELECTED : "setSelected(false) → UNSELECTED";
        cb.setSelected(true);
        assert cb.isSelected() : "setSelected(true) → SELECTED";

        // ItemListener 通知：进入 SELECTED → SELECTED 事件，离开 → DESELECTED 事件
        cb.setState(State.UNSELECTED); // 先回未选，保证后续 setState 均为真实状态变化
        final int[] selectedEvents = {0}, deselectedEvents = {0};
        ItemListener il = new ItemListener() {
            /**
             * 自检探针：按 SELECTED / DESELECTED 分别计数 ItemListener 通知。
             *
             * @param e 条目事件
             */
            public void itemStateChanged(ItemEvent e) {
                if (e.getStateChange() == ItemEvent.SELECTED) selectedEvents[0]++;
                else deselectedEvents[0]++;
            }
        };
        cb.addItemListener(il);
        cb.setState(State.SELECTED);
        cb.setState(State.INDETERMINATE);
        cb.setState(State.UNSELECTED);
        assert selectedEvents[0] == 1 && deselectedEvents[0] == 2
                : "ItemListener 事件数不符, selected=" + selectedEvents[0]
                + " deselected=" + deselectedEvents[0];
        cb.removeItemListener(il);
        cb.setState(State.UNSELECTED);

        // ---- 组③：绘制级断言（离屏渲染）----
        cb.setSize(cb.getPreferredSize());
        assert cb.getPreferredSize().width == 24 && cb.getPreferredSize().height == 24
                : "S-14 首选应为 24×24（框 16 + 透明垫 4）, got " + cb.getPreferredSize();
        BufferedImage bi = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Color fill = checkedFill();

        // SELECTED：白色对勾笔画存在 + 底色填充为加深 primary
        cb.setState(State.SELECTED);
        cb.anim.setProgress("check", 1f);
        cb.anim.setProgress("dash", 0f);
        paintOffscreen(cb, bi);
        assert countPureWhite(bi) >= 6
                : "SELECTED 应绘制白色对勾, white px=" + countPureWhite(bi);
        assert countNear(bi, fill, 8) >= 60
                : "SELECTED 底应为加深 primary 填充, near=" + countNear(bi, fill, 8);
        // 透明垫（S-14）：框外 2px 处不应有墨迹（垫透明，命中区靠组件Bounds 而非墨迹）
        assert (bi.getRGB(2, 2) >>> 24) == 0
                : "透明垫像素 (2,2) 不应被绘制, alpha=" + (bi.getRGB(2, 2) >>> 24);

        // INDETERMINATE：白色横线存在 + 同款填充
        cb.setState(State.INDETERMINATE);
        cb.anim.setProgress("check", 0f);
        cb.anim.setProgress("dash", 1f);
        paintOffscreen(cb, bi);
        assert countPureWhite(bi) >= 6
                : "INDETERMINATE 应绘制白色横线, white px=" + countPureWhite(bi);
        assert countNear(bi, fill, 8) >= 60 : "INDETERMINATE 底应为加深 primary 填充";

        // UNSELECTED：无 primary 填充（fillBlank 底）
        cb.setState(State.UNSELECTED);
        cb.anim.setProgress("dash", 0f);
        paintOffscreen(cb, bi);
        assert countNear(bi, fill, 8) == 0
                : "UNSELECTED 不应出现 primary 填充, near=" + countNear(bi, fill, 8);

        // 禁用态：不绘制白色符号（灰化，无 255 纯白像素）
        cb.setState(State.SELECTED);
        cb.setEnabled(false);
        paintOffscreen(cb, bi);
        assert countPureWhite(bi) == 0
                : "禁用态不应绘制白色对勾, white px=" + countPureWhite(bi);
        cb.setEnabled(true);

        // ---- 组④：对比度（白对勾/白横线 vs 加深 primary 底 ≥ 4.5:1）----
        assertContrast(Color.WHITE, fill, "AstTriStateCheckBox 白对勾 vs 加深 primary 底");
        assertContrast(Color.WHITE, fill, "AstTriStateCheckBox 白横线 vs 加深 primary 底");
        // Wave3 ⑥ N2：未选环（controlBorder 派生墨，1.4.11 ≥3:1——与 AstCheckbox/AstTree 同组）
        assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                "AstTriStateCheckBox 未选环 (1.4.11)", 3.0f);
        // W9：invalid 边框（danger 派生墨，1.4.11 ≥3:1——DatePicker 同口径）
        assertContrast(invalidInk(), theme().getFillBlank(),
                "AstTriStateCheckBox invalid 边框 (1.4.11)", 3.0f);
        // 跨主题（element-dark）：加深逻辑应自动成立
        String savedTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            assertContrast(Color.WHITE, checkedFill(), "AstTriStateCheckBox dark 主题白符号 vs 底");
            // Wave3 ⑥ N2：未选环（controlBorder 派生墨，1.4.11 ≥3:1——与 AstCheckbox/AstTree 同组）
            assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                "AstTriStateCheckBox dark 未选环 (1.4.11)", 3.0f);
            // W9：invalid 边框（danger 派生墨，1.4.11 ≥3:1——DatePicker 同口径）
            assertContrast(invalidInk(), theme().getFillBlank(),
                "AstTriStateCheckBox dark invalid 边框 (1.4.11)", 3.0f);
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "dark 自检应恢复原主题现场";

        // ---- 键盘可达（非切换模式：校验绑定；doClick 动作路径已由组①验证）----
        assertKeyboardAccessible(cb, "AstTriStateCheckBox");

        // ===== S-3 焦点可见性（真实焦点路径）：窗口显示 + requestFocusInWindow → 外框焦点描边 =====
        // 终审修复：JDK8 上合成 FocusEvent 会被 KeyboardFocusManager 吞掉（不派发给组件监听器），
        // dispatchEvent(FOCUS_GAINED) 不会驱动基类焦点通道 —— 改走真实焦点路径。
        final Throwable[] tcFocusErr = {null};
        final JFrame[] tcFocusHolder = {null};
        final AstTriStateCheckBox[] tcFocusTarget = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstTriStateCheckBox focus SC"); tcFocusHolder[0] = jf;
                    JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                    AstTriStateCheckBox fc = new AstTriStateCheckBox(); tcFocusTarget[0] = fc;
                    fc.setState(State.UNSELECTED);
                    fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 0f);
                    cp.add(fc); jf.pack(); jf.setVisible(true);
                } catch (Throwable t) { tcFocusErr[0] = t; }
            }});
            if (tcFocusErr[0] == null) {
                final BufferedImage[] t0 = {null};
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        t0[0] = new BufferedImage(tcFocusTarget[0].getWidth(), tcFocusTarget[0].getHeight(), BufferedImage.TYPE_INT_ARGB);
                        paintOffscreen(tcFocusTarget[0], t0[0]);
                    } catch (Throwable t) { tcFocusErr[0] = t; }
                }});
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try { tcFocusTarget[0].requestFocusInWindow(); }
                    catch (Throwable t) { tcFocusErr[0] = t; }
                }});
                if (tcFocusErr[0] == null) {
                    boolean gained = false;
                    for (int i = 0; i < 100 && !gained; i++) {
                        Thread.sleep(20);
                        final boolean[] g = {false};
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            g[0] = tcFocusTarget[0].isFocusedFlag();
                        }});
                        gained = g[0];
                    }
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstTriStateCheckBox fc = tcFocusTarget[0];
                            if (!fc.isFocusedFlag()) {
                                // 等待窗口（2s）内宿主窗口未获键盘焦点：后台进程窗口在 macOS
                                // 窗口管理器下常被拒（无用户手势）——环境性降级跳过焦点落地/
                                // 焦点墨断言而非误报回归；焦点可落地的平台（Windows）仍全量断言
                                System.err.println("[AstTriStateCheckBox] 自检降级：宿主窗口未获键盘焦点"
                                        + "（平台窗口管理器拒绝），跳过焦点落地/焦点墨断言");
                                return;
                            }
                            fc.anim.setProgress(org.swelement.core.AnimationManager.FOCUS, 1f);
                            BufferedImage t1 = new BufferedImage(fc.getWidth(), fc.getHeight(), BufferedImage.TYPE_INT_ARGB);
                            paintOffscreen(fc, t1);
                            assert countNear(t1, focusInk(), 60) > 0 : "聚焦后外框应出现焦点墨系描边, ink=" + focusInk();
                            assert t0[0].getRGB(10, 4) != t1.getRGB(10, 4) : "聚焦前后外框顶部像素必须变化（24px 下框顶 y=4）";
                        } catch (Throwable t) { tcFocusErr[0] = t; }
                    }});
                }
            }
        } catch (Throwable t) { tcFocusErr[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (tcFocusHolder[0] != null) { tcFocusHolder[0].dispose(); tcFocusHolder[0] = null; }
            }}); } catch (Throwable ignored) { /* 不掩盖原始断言 */ }
        }
        if (tcFocusErr[0] != null) throw new RuntimeException(tcFocusErr[0]);
        // 全主题：焦点墨对 fillBlank ≥3.0（非文本）
        String savedTcFocusTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " tristate 焦点描边", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTcFocusTheme);
        }
        assert savedTcFocusTheme.equals(theme().getName()) : "tristate 焦点矩阵后主题现场应恢复";

        // ---- W9 表单集成钉：放进 AstForm 不抛 IAE + 三态串往返 + setInvalid 红框 ----
        {
            AstTriStateCheckBox cb9 = new AstTriStateCheckBox();
            AstForm f9 = new AstForm();
            f9.addField("三态", cb9, new AstForm.RequiredRule());   // 修复前此行抛 IllegalArgumentException
            cb9.setFormValue("true");
            assert "true".equals(cb9.getFormValue()) && cb9.getState() == State.SELECTED
                    : "W9 true→SELECTED, got " + cb9.getFormValue();
            cb9.setFormValue("false");
            assert "false".equals(cb9.getFormValue()) && cb9.getState() == State.UNSELECTED
                    : "W9 false→UNSELECTED, got " + cb9.getFormValue();
            cb9.setFormValue("null");
            assert "null".equals(cb9.getFormValue()) && cb9.getState() == State.INDETERMINATE
                    : "W9 null→INDETERMINATE, got " + cb9.getFormValue();
            cb9.setFormValue("未知串");   // 未知串→null 态（INDETERMINATE），不抛
            assert cb9.getState() == State.INDETERMINATE && "null".equals(cb9.getFormValue())
                    : "W9 未知串应映射 null 态不抛";
            assert f9.validateForm() : "W9 值已填→validateForm 应通过";
            cb9.setInvalid(true);   // 红框可观测口：DatePicker 先例——setInvalid 加 1px 边框
            // 修复轮 1 ②b：色等式断言（getBorder()!=null 对换色变异无判别力）
            assert cb9.getBorder() instanceof javax.swing.border.LineBorder
                    && ((javax.swing.border.LineBorder) cb9.getBorder()).getLineColor().equals(cb9.invalidInk())
                    : "W9 setInvalid(true) 边框色应为 invalidInk, got " + cb9.getBorder();
            cb9.setInvalid(false);
            assert cb9.getBorder() == null : "W9 setInvalid(false) 应移除边框";
        }

        System.out.println("AstTriStateCheckBox self-check OK");
    }

    /** 离屏渲染组件到指定图像。 */
    private static void paintOffscreen(AstTriStateCheckBox cb, BufferedImage bi) {
        Graphics2D gx = bi.createGraphics();
        try { cb.paint(gx); } finally { gx.dispose(); }
    }

    /** 统计近纯白像素数（对勾/横线笔画核心）。 */
    private static int countPureWhite(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (((px >>> 24) & 0xFF) > 200 && r >= 250 && g >= 250 && b >= 250) n++;
            }
        return n;
    }

    /** 统计与目标色接近（通道容差内）且不透明像素数。 */
    private static int countNear(BufferedImage img, Color c, int tol) {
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
     * 程序入口：运行自检。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstTriStateCheckBox().selfCheck();
    }
}
