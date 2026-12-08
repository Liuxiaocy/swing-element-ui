package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * 向导（阶段三收尾 B3）——步骤条（复用 {@link AstSteps}）+ 内容卡 + 上一步/下一步/完成
 * 导航。每步可选 {@link StepValidator} 校验回调，校验失败阻止 next 并在按钮栏上方展示
 * 错误行（dangerText 图标 + 文案 + 抖动；文案取 {@link StepValidator#validateMessage()}，
 * 未提供时兜底 {@code wizard.validation-failed}；下一步成功或回退时收起）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstWizard wizard = new AstWizard();
 *   wizard.addStep("基本信息", step1Panel);
 *   wizard.addStep("确认信息", step2Panel, new AstWizard.StepValidator() {
 *       public boolean validateStep() { return !requiredMissing; }   // 校验失败阻止 next
 *       public String validateMessage() { return "必填项未填齐"; }    // 可选：错误行文案（缺省兜底）
 *   });
 *   wizard.setFinishAction(() -> submit());
 *   wizard.addStepChangeListener((oldStep, newStep) ->
 *           System.out.println("切步 " + oldStep + "→" + newStep));
 *   wizard.next();                       // 前进一步（校验通过才动）
 *   wizard.previous();                   // 回退（不做校验，并收起错误行）
 *   wizard.setCurrentStep(2);            // 直接跳步（不过 validator——定位跳转语义）
 *   wizard.reset();                      // 回到第 0 步并收起错误行
 * </pre>
 *
 * <p><b>设计要点</b>：
 * <ul>
 *   <li>步骤条复用 {@link AstSteps}（横向；首步添加时创建，后续 addStep 重建并
 *       {@code setCurrent} 到当前位置——AstSteps.setSteps 会重置 current，故重建）；</li>
 *   <li>内容卡 CardLayout 按步骤索引切换，切换与步骤条同步；</li>
 *   <li>末步「下一步」按钮变「完成」：点击先过<b>当前步（末步）校验器</b>（与 next()
 *       同款口径，含错误行展示），通过才触发 {@link #setFinishAction} 的动作
 *       （未设置则无操作）；{@link #next()} 在末步返回 false（不隐式完成）；
 *       {@link #finish()} 为程序直连入口不做校验；</li>
 *   <li>前一步不做校验（标准向导语义）；</li>
 *   <li>校验失败错误行（内部件 {@code ErrorRow}，按钮栏上方）：dangerText 图标 + 文案
 *       （fillBlank 底 AA ≥4.5:1 双主题断言）+ 展开动画与一次性抖动（AstForm 错误行
 *       同构先例）；「阻止即可见」——错误行持续展示至下一步成功或回退时收起，抖动位移
 *       在通道结束（~animSlow）自动归零；</li>
 *   <li>步骤切换时给内容卡设置 AccessibleName = 步骤标题、错误行 AccessibleName =
 *       错误文案（最小语义，屏幕阅读器可感知当前步与失败原因——B4 a11y 最小语义口径）。</li>
 * </ul>
 *
 * <p>文案经 {@link org.swelement.framework.util.AstMessages} 键化（i18n 批 1/14）。
 */
public class AstWizard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstWizard.class);

    /**
     * 步骤校验回调（可选）：next() 前调用当前步的校验器，返回 false 阻止前进
     * （previous 不校验）。回调在调用线程（EDT）执行。
     */
    public interface StepValidator {
        /**
         * 校验当前步骤内容。
         *
         * @return true = 放行；false = 阻止 next
         */
        boolean validateStep();

        /**
         * 错误文案通道（双轨兼容扩展）：{@link #validateStep()} 返回 false 后调用，
         * 返回值展示在向导底部错误行（按钮栏上方）；返回 null / 不覆写 → 兜底文案
         * {@code wizard.validation-failed}（「校验未通过，请检查当前步骤」）。
         * 只实现 {@code validateStep()} 的既有校验器零改动兼容（default 扩展，
         * 接口仍为单抽象方法、lambda 可用）。
         *
         * @return 错误文案；null = 使用兜底文案
         */
        default String validateMessage() { return null; }
    }

    /** 步骤标题列表（与 contents/validators 平行）。 */
    private final List<String> titles = new ArrayList<String>();
    /** 步骤内容列表。 */
    private final List<JComponent> contents = new ArrayList<JComponent>();
    /** 每步校验器（可为 null = 不校验）。 */
    private final List<StepValidator> validators = new ArrayList<StepValidator>();
    /** 当前步索引。 */
    private int current = 0;
    /** 完成回调；null = 未设置。 */
    private Runnable finishAction;
    /** W14-T2：切步多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.BiConsumer<Integer, Integer>> stepChangeListeners =
            new org.swelement.core.ListenerList<java.util.function.BiConsumer<Integer, Integer>>();

    /** 步骤条（首个 addStep 时创建，后续重建）。 */
    private AstSteps stepsBar;
    /** 内容卡容器（CardLayout 按索引切换）。 */
    private final JPanel cardPanel = new JPanel(new CardLayout());
    /** 上一步/下一步按钮（文案随状态：末步「下一步」→「完成」）。 */
    private final AstButton prevBtn = new AstButton(AstMessages.get("wizard.prev"));
    private final AstButton nextBtn = new AstButton(AstMessages.get("wizard.next"));
    /** 校验错误行（按钮栏上方；校验失败展开，成功/回退收起——实现见类底部）。 */
    private final ErrorRow errorRow = new ErrorRow();

    /** 创建空向导：步骤经 {@link #addStep} 添加（首步创建步骤条）。 */
    public AstWizard() {
        setLayout(new BorderLayout(0, 0)); // 三区 0 gap：区间距由内容/按钮区自身边框承载（AstForm.setActions 模式）
        setOpaque(false);
        cardPanel.setOpaque(false);
        // 间距 S1：内容区上边距 md(16)（步骤条→内容）；三区拔高为纯容器边距，不改任何高度档
        cardPanel.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceMd(), 0, 0, 0));
        add(cardPanel, BorderLayout.CENTER);
        prevBtn.setEnabled(false);
        prevBtn.addActionListener(e -> previous());
        nextBtn.addActionListener(e -> onNextButton());
        AstRow buttons = new AstRow();
        buttons.setOpaque(false);
        buttons.add(prevBtn);
        buttons.add(nextBtn);
        // 间距 S1：按钮区上边距 group(24)（内容→按钮，照 AstForm.setActions 模式）
        buttons.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceGroup(), 0, 0, 0));
        // 南区两行：校验错误行（NORTH，默认收起 0 高）+ 按钮行（SOUTH）——
        // 错误行展开时出现在按钮栏上方，BorderLayout 0 gap 使收起态高度恒 0（零视觉变化）
        JPanel south = new JPanel(new BorderLayout(0, 0));
        south.setOpaque(false);
        south.add(errorRow, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);
    }

    // ==================== 公开 API ====================

    /**
     * 添加一步（追加到末尾；导航中途添加允许，当前步不变）。
     *
     * @param title   步骤标题（非 null；步骤条显示）
     * @param content 该步内容组件（非 null；CardLayout 切换显示）
     * @throws IllegalArgumentException title 或 content 为 null
     */
    public void addStep(String title, JComponent content) {
        addStep(title, content, null);
    }

    /**
     * 添加带校验器的步骤（重载）：该步的 next() 前先执行校验，false 阻止前进并在
     * 按钮栏上方展示错误行（文案取 {@link StepValidator#validateMessage()}，缺省兜底
     * {@code wizard.validation-failed}；下一步成功或回退时收起）。
     *
     * @param title     步骤标题（非 null）
     * @param content   该步内容组件（非 null）
     * @param validator 校验器（null = 不校验）
     * @throws IllegalArgumentException title 或 content 为 null
     */
    public void addStep(String title, JComponent content, StepValidator validator) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (content == null) throw new IllegalArgumentException("content must not be null");
        titles.add(title);
        contents.add(content);
        validators.add(validator);
        cardPanel.add(content, String.valueOf(titles.size() - 1));
        rebuildStepsBar();
        updateButtons();
        repaint();
    }

    /**
     * 设置完成回调（末步「完成」按钮触发）。传 null 清除。
     *
     * @param r 完成动作（EDT 上执行；可为 null 清除）
     */
    public void setFinishAction(Runnable r) { this.finishAction = r; }

    /**
     * 前进一步：当前步有校验器且校验失败 → 阻止（不动，返回 false）并在按钮栏上方
     * 展示错误行（文案取 {@link StepValidator#validateMessage()}，null 时兜底
     * {@code wizard.validation-failed}；下一步成功或回退时收起）；
     * 已是末步 → 返回 false（不隐式完成，完成走「完成」按钮/finishAction）。
     *
     * @return 成功前进返回 true
     */
    public boolean next() {
        if (current >= titles.size() - 1) return false;
        if (!validateCurrentStep()) return false;
        showStep(current + 1);
        return true;
    }

    /** 当前步校验（next 与末步完成共用）：失败展示错误行（validateMessage 缺省兜底）返回
     *  false；通过收起错误行返回 true。 */
    private boolean validateCurrentStep() {
        StepValidator v = validators.get(current);
        if (v != null && !v.validateStep()) {
            String msg = v.validateMessage();
            showValidationError(msg != null ? msg : AstMessages.get("wizard.validation-failed"));
            return false;
        }
        clearValidationError();
        return true;
    }

    /**
     * 回退一步（不做校验）；已是第一步返回 false。回退时收起错误行——错误随步骤
     * 离开而失效（回退本身不受校验影响）。
     *
     * @return 成功回退返回 true
     */
    public boolean previous() {
        if (current <= 0) return false;
        clearValidationError();
        showStep(current - 1);
        return true;
    }

    /**
     * 触发完成动作（末步「完成」按钮路径经 {@code onNextButton} 先过末步校验器后调用；
     * 本方法为程序直连入口，不做校验——需要同款校验闸时请走按钮路径或先自行校验）：
     * finishAction 未设置为无操作。完成后不自动重置步骤（业务侧可自行
     * {@link #reset()}（W14-T2 公开口，回步 0 并收起错误行）或弃用组件——
     * W14-T7 勘误：原句指 {@code showStep(0)} 系内部方法，业务侧不可达）。
     */
    public void finish() {
        Runnable r = finishAction;
        if (r != null) r.run();
    }

    /** 步骤总数。 */
    public int getStepCount() { return titles.size(); }

    /** 当前步索引（0 起）。 */
    public int getCurrentStep() { return current; }

    // ==================== W14-T2：切步通知 / 跳步 / 重置 ====================

    /**
     * 注册切步监听（多播，注册序触发）：所有切步路径——{@link #next()} 校验放行、
     * {@link #previous()}、「上一步/下一步」按钮、{@link #setCurrentStep(int)} 跳步、
     * {@link #reset()} 回零——经 {@code showStep} 单点汇入广播，回调 (old, new) 步索引
     * （均从 0 开始）；同值不触发（无步进）；<b>校验阻止不触发</b>（next 被当前步
     * 校验器挡下时步进未发生）。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * 单监听器异常逐个隔离留痕（ThemeManager/AstForm fireFieldChange 先例——不影响
     * 其余监听器，也不窜出切步调用链）。</p>
     *
     * @param l 切步回调，接收 (旧步索引, 新步索引)，不能为 null
     * @throws IllegalArgumentException l 为 null
     */
    public void addStepChangeListener(java.util.function.BiConsumer<Integer, Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        stepChangeListeners.add(l);
    }

    /** 注销切步监听。null/未注册为无操作。 */
    public void removeStepChangeListener(java.util.function.BiConsumer<Integer, Integer> l) {
        stepChangeListeners.remove(l);
    }

    /**
     * 直接跳步（程序直连入口）：<b>不过 validator</b>——与 {@link #next()} 的逐步
     * 校验闸完全无关，当前步校验器返回 false 的拒绝态下跳步同样成功（校验只约束
     * next()/「下一步」按钮的逐步前进路径，不约束定位跳转）。跳步同时收起校验
     * 错误行（错误随步骤离开而失效，{@link #previous()} 同口径）；同值跳转为无操作
     * （不触发切步事件）。切步通知照常广播（showStep 单点）。
     *
     * @param idx 目标步索引（从 0 开始）
     * @throws IndexOutOfBoundsException 如果 idx 超出 [0, {@link #getStepCount()} - 1]
     */
    public void setCurrentStep(int idx) {
        if (idx < 0 || idx >= titles.size())
            throw new IndexOutOfBoundsException("step index out of range: " + idx);
        if (idx == current) return;
        clearValidationError();
        showStep(idx);
    }

    /**
     * 重置向导：回到第 0 步（经 {@code showStep} 单点——切步通知照常触发 (last, 0)）
     * 并收起校验错误行；上一步按钮禁用态与末步「完成」文案随 current 重算自动还原
     * （完成态清）。完成回调（{@link #setFinishAction}）不在重置范围内——已完成事务
     * 无法撤销，业务侧自行处理。已在第 0 步时步进不动（无切步事件），错误行仍收起。
     */
    public void reset() {
        clearValidationError();
        if (current != 0) showStep(0);
    }

    // ==================== 内部 ====================

    /**
     * 切换到指定步：内容卡 + 步骤条同步，AccessibleName = 步骤标题（最小语义）。
     * W14-T2：本方法是所有切步路径的唯一汇点（next/previous/按钮/setCurrentStep/reset
     * 全走此方法）——全部内态同步完毕后经 {@link #fireStepChange} 广播 (old,new)，
     * 监听器观察到一致终态。
     */
    private void showStep(int idx) {
        int old = current;
        current = idx;
        ((CardLayout) cardPanel.getLayout()).show(cardPanel, String.valueOf(idx));
        cardPanel.getAccessibleContext().setAccessibleName(AstMessages.getFmt("wizard.step.accessible", titles.get(idx)));
        if (stepsBar != null) stepsBar.setCurrent(idx);
        updateButtons();
        repaint();
        fireStepChange(old, idx);   // W14-T2：内态同步完毕后广播（单点汇入）
    }

    /**
     * 广播切步事件（快照多播 + 逐监听器异常隔离留痕——ThemeManager/AstForm
     * fireFieldChange 先例，不影响其余监听器与切步流程）。
     */
    private void fireStepChange(int oldIdx, int newIdx) {
        for (java.util.function.BiConsumer<Integer, Integer> l : stepChangeListeners.snapshot()) {
            try {
                l.accept(oldIdx, newIdx);
            } catch (RuntimeException e) {
                // 单个监听器异常不影响其他——但留痕（ThemeManager 批二十一复审同款：
                // 空 catch 零日志禁止；B7 附监听器类名，半构造僵尸/真缺陷一眼定位）
                LOG.warn("step change listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /** 「下一步/完成」按钮：非末步前进一步（校验失败由 next 阻止）；末步（按钮=「完成」）
     *  先过当前步校验器（与 next() 同款口径，含 validateMessage 错误行）——通过才 finish。 */
    private void onNextButton() {
        if (current >= titles.size() - 1) {
            if (validateCurrentStep()) finish();
        } else {
            next();
        }
    }

    /** 按钮状态：上一步启用 = 非首步；下一步文案 = 末步「完成」。 */
    private void updateButtons() {
        prevBtn.setEnabled(current > 0);
        nextBtn.setText(current >= titles.size() - 1
                ? AstMessages.get("wizard.finish") : AstMessages.get("wizard.next"));
    }

    /** 重建步骤条（addStep 时）：AstSteps.setSteps 会重置 current，直接重建并 setCurrent。 */
    private void rebuildStepsBar() {
        if (stepsBar != null) remove(stepsBar);
        stepsBar = new AstSteps(new ArrayList<String>(titles));
        stepsBar.setOpaque(false);
        stepsBar.setCurrent(current);
        add(stepsBar, BorderLayout.NORTH);
        revalidate();
    }

    // ==================== 校验错误行 ====================

    /**
     * 展示校验错误（next 被校验阻止时调用，按钮栏上方）。
     *
     * @param msg 错误文案（null 不展示文案，仅图标位——由调用方保证非 null）
     */
    private void showValidationError(String msg) {
        errorRow.show(msg);
    }

    /** 收起校验错误行（下一步成功 / 回退时——错误随步骤离开而失效）。 */
    private void clearValidationError() {
        errorRow.clear();
    }

    /**
     * 校验错误行（AstForm 错误行同构先例）：实心 dangerText 圆底叉号图标 + dangerText
     * 文案，展开动画（0→{@link #EXPANDED_H}px，animBase/easeOut）+ 一次性抖动
     * （animSlow/easeInOut，3px 衰减正弦位移——AstForm FormField.paintComponent 同式，
     * 动画结束位移自动归零）。
     *
     * <p><b>展示语义（裁定）</b>：错误行<b>持续展示</b>至「下一步成功」或「回退」时收起
     * ——「阻止即可见」，不闪现即隐（AstForm 错误行同口径：错误持续可见直至被解决）；
     * 抖动为一次性感测提示，通道结束（~animSlow，200ms 量级）位移自动清除。
     *
     * <p><b>对比度</b>：文案 dangerText on fillBlank 全主题 AA ≥4.5:1（构造与主题切换
     * 双断言，light 下 dangerText 为 danger 深化派生 #BE5454=4.58:1）；图标为实心圆底 +
     * 白色叉的图形（WCAG 1.4.11 ≥3:1 达标），语义由文案冗余承载——AstAlert.paintTypeIcon
     * 同论证。
     */
    private final class ErrorRow extends org.swelement.framework.AstAbstractComponent {

        /** 展开后的行高（fontSmall 档，与 AstForm 错误行同高）。 */
        private static final int EXPANDED_H = 20;
        /** 图标边长（px；AstIcon.paintIcon 合法域 [12,64] 内）。 */
        private static final int ICON_SIZE = 14;

        /** 错误文案；null = 从未展示。收起动画期间保留（alpha 渐隐载体）。 */
        private String text;
        /** 上次已据其布局过的展开进度：只在变化时 revalidate，避免每帧重排（AstForm 同式守卫）。 */
        private float laidOutProgress = -1f;

        /** 创建收起态（0 高）错误行。 */
        ErrorRow() {
            setPreferredSize(new Dimension(0, 0));
        }

        /**
         * 错误行初始化：注册 error（基速档）/shake（慢速档）动画通道并断言 dangerText 对 fillBlank 对比度。
         */
        @Override
        protected void initComponent() {
            anim.register("error", theme().getAnimBase(), Easing::easeOut);
            anim.register("shake", theme().getAnimSlow(), Easing::easeInOut);
            assertContrast(theme().getDangerText(), theme().getFillBlank(), "AstWizard error text");
        }

        /**
         * 空自检（ErrorRow 由 AstWizard.selfCheck 统一覆盖）。
         */
        @Override
        protected void selfCheck() { }

        /**
         * B4 最小语义：{@code java.awt.Component.getAccessibleContext()} 默认返回 null
         * （JComponent 不覆写，JPanel/JLabel 等各自自带——cardPanel 先例是 JPanel 才可用），
         * 照 JPanel 口径惰性创建 {@link JComponent.AccessibleJComponent}，错误文案经
         * AccessibleName 暴露给辅助技术。
         */
        @Override
        public javax.accessibility.AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new JComponent.AccessibleJComponent() { };
            }
            return accessibleContext;
        }

        /** 当前展开进度（自检口径）。 */
        float errorProgress() { return anim.getProgress("error"); }

        /** 当前文案（自检口径；null = 从未展示）。 */
        String errorText() { return text; }

        /** 展示错误：置文案、展开（从当前进度续接）并触发一次性抖动。 */
        void show(String msg) {
            text = msg;
            getAccessibleContext().setAccessibleName(msg);   // 最小语义（B4 口径；AccessibleContext 见覆写说明）
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 1f);
            anim.go("shake", 0f, 1f);
            revalidate();
            repaint();
        }

        /** 收起错误（文案保留至动画归零——渐隐载体，AstForm clearError 同式）。 */
        void clear() {
            anim.stop("error");
            anim.go("error", anim.getProgress("error"), 0f);
        }

        /**
         * 主题切换后重断言 dangerText 对 fillBlank 对比度（双主题 AA）。
         *
         * @param oldTheme 切换前主题（未使用）
         * @param newTheme 切换后主题
         */
        @Override
        protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                      org.swelement.core.theme.Theme newTheme) {
            super.onThemeUpdated(oldTheme, newTheme);
            assertContrast(newTheme.getDangerText(), newTheme.getFillBlank(), "AstWizard error text");
        }

        /**
         * 错误行绘制：高度随展开进度变化（仅进度变化时 revalidate，避免每帧重排）；归零收起为 0 高；展开态绘制 danger 图标 + 文案（随进度渐隐）。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            float p = anim.getProgress("error");
            if (p <= 0f) {
                if (laidOutProgress != 0f) {   // 动画归零：收起（一次）
                    laidOutProgress = 0f;
                    setPreferredSize(new Dimension(0, 0));
                    revalidate();
                }
                return;
            }
            // 高度随展开进度（0→20）；只在进度变化时重排（AstForm FormField 同式守卫——
            // setPreferredSize 不触发布局，不显式 revalidate 展开永远不发生）
            if (p != laidOutProgress) {
                laidOutProgress = p;
                setPreferredSize(new Dimension(0, Math.round(EXPANDED_H * p)));
                revalidate();
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // 抖动位移：3px 衰减正弦（AstForm FormField 同式）；通道结束（进度 1）位移恒 0
            float shake = anim.getProgress("shake");
            if (shake > 0f && shake < 1f) {
                g2.translate((int) (3 * (1 - shake) * Math.sin(shake * Math.PI * 4)), 0);
            }
            int rowH = Math.round(EXPANDED_H * p);
            g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(Math.min(1f, p)));
            Color c = theme().getDangerText();
            // 图标：实心 dangerText 圆底 + 白叉（传入色契约——paintIcon 只在传 null 时回落主题色）
            AstIcon.paintIcon(g2, AstIcon.Type.ERROR, c, ICON_SIZE, 0f);
            // 文案：fontSmall，垂直居中于当前展开高度
            g2.setFont(theme().getFontSmall());
            g2.setColor(c);
            FontMetrics fm = g2.getFontMetrics();
            if (text != null) {
                g2.drawString(text, ICON_SIZE + theme().getSpaceXs(),
                        (rowH - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /** 自检：addStep 守卫、导航（next/previous/边界/校验阻止）、完成回调、
     *  按钮状态与点击路径、步骤条复用、离屏绘制烟雾、校验错误行（兜底/自定义文案/
     *  成功与回退清除/像素与 AA 双主题）。 */
    @Override
    protected void selfCheck() {
        // ---- ⑴ addStep 守卫 ----
        AstWizard g = new AstWizard();
        boolean threw = false;
        try { g.addStep(null, new JPanel()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null title";
        threw = false;
        try { g.addStep("t", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null content";
        assert g.getStepCount() == 0 : "空向导 0 步";
        assert !g.next() && !g.previous() : "空向导 next/previous 均不动";
        assert g.getCurrentStep() == 0 : "空向导 current 0";

        // ---- ⑵ 导航 + 校验 + 完成 ----
        AstWizard w = new AstWizard();
        final int[] finished = {0};
        w.setFinishAction(new Runnable() { public void run() { finished[0]++; } });
        JPanel p0 = new JPanel(), p1 = new JPanel(), p2 = new JPanel();
        w.addStep("步骤一", p0);
        w.addStep("步骤二", p1, new AstWizard.StepValidator() {
            /**
             * 自检 ⑵ 探针：恒返回失败的校验器（阻止 next 断言）。
             *
             * @return 恒 false
             */
            public boolean validateStep() { return false; }   // 恒阻止
        });
        w.addStep("步骤三", p2);
        assert w.getStepCount() == 3 : "3 步, got " + w.getStepCount();
        assert w.getCurrentStep() == 0 : "current 0";
        assert !w.previous() : "首步 previous false";
        // 步骤一校验器为 null → next 放行
        assert w.next() : "next 到步骤二";
        assert w.getCurrentStep() == 1 : "current 1";
        // 步骤二校验器恒 false → next 阻止
        assert !w.next() : "校验失败阻止 next";
        assert w.getCurrentStep() == 1 : "校验阻止后 current 不变";
        assert w.previous() : "previous 不做校验，可回退";
        assert w.getCurrentStep() == 0 : "回退到 0";
        assert w.next() : "0→1 放行（检查步骤一，无校验器）";
        assert w.getCurrentStep() == 1 : "current 1";
        assert !w.next() : "1→2 应被步骤二校验器阻止";
        assert w.getCurrentStep() == 1 : "阻止后 current 仍 1";

        // ---- ⑶ 末步：next false / 完成按钮触发 finish ----
        // 0→1 后 current=1（末步为 2，未到末步）。换一个无校验向导验证末步语义。
        AstWizard wf = new AstWizard();
        final int[] finCount = {0};
        wf.setFinishAction(new Runnable() { public void run() { finCount[0]++; } });
        wf.addStep("一", new JPanel());
        wf.addStep("二", new JPanel());
        wf.next();
        assert wf.getCurrentStep() == 1 : "到末步";
        assert !wf.next() : "末步 next false";
        assert finCount[0] == 0 : "next() 不隐式完成";
        assert AstMessages.get("wizard.finish").equals(wf.nextBtn.getText())
                : "末步按钮文案=完成, got " + wf.nextBtn.getText();
        wf.finish();
        assert finCount[0] == 1 : "finish() 触发完成回调";
        // 完成按钮点击路径（AstButton.doClick → onNextButton → finish）
        wf.nextBtn.doClick();
        assert finCount[0] == 2 : "完成按钮触发完成回调";
        // 非末步按钮点击 → next
        AstWizard wn = new AstWizard();
        wn.addStep("一", new JPanel());
        wn.addStep("二", new JPanel());
        wn.nextBtn.doClick();
        assert wn.getCurrentStep() == 1 : "下一步按钮点击前进";
        assert AstMessages.get("wizard.finish").equals(wn.nextBtn.getText()) : "到末步后按钮变完成";
        wn.prevBtn.doClick();
        assert wn.getCurrentStep() == 0 : "上一步按钮点击回退";
        assert !wn.prevBtn.isEnabled() : "首步上一步禁用";
        assert AstMessages.get("wizard.next").equals(wn.nextBtn.getText()) : "非末步按钮=下一步";
        // 未设置完成回调 → finish 无操作
        AstWizard wnf = new AstWizard();
        wnf.addStep("一", new JPanel());
        wnf.finish();   // 无回调，不应抛异常
        assert wnf.getStepCount() == 1 : "完成回调为空时 finish 安全";

        // ---- ⑷ 步骤条复用：步数与当前位置同步 ----
        AstWizard ws = new AstWizard();
        ws.addStep("甲", new JPanel());
        ws.addStep("乙", new JPanel());
        ws.addStep("丙", new JPanel());
        assert ws.stepsBar != null : "首步创建步骤条";
        assert ws.stepsBar.getStepCount() == 3 : "步骤条 3 步, got " + ws.stepsBar.getStepCount();
        assert ws.stepsBar.getCurrent() == 0 : "步骤条 current 0";
        ws.next(); ws.next();
        assert ws.getCurrentStep() == 2 : "到步骤三";
        assert ws.stepsBar.getCurrent() == 2 : "步骤条跟随 current, got " + ws.stepsBar.getCurrent();
        // 中途加步：current 不变
        ws.addStep("丁", new JPanel());
        assert ws.getCurrentStep() == 2 : "加步后 current 不变";
        assert ws.getStepCount() == 4 && ws.stepsBar.getStepCount() == 4 : "加步后步数同步";
        assert ws.stepsBar.getCurrent() == 2 : "重建后步骤条仍在 current";

        // ---- ⑸ 内容卡切换 + AccessibleName（最小语义）----
        ws.previous();   // current 2 → 1（乙）
        assert ws.getCurrentStep() == 1 : "回退到步骤二";
        assert ws.cardPanel.getAccessibleContext().getAccessibleName() != null
                && ws.cardPanel.getAccessibleContext().getAccessibleName().contains("乙")
                : "内容卡 AccessibleName 应为当前步标题, got "
                  + ws.cardPanel.getAccessibleContext().getAccessibleName();

        // ---- ⑹ 离屏绘制烟雾（双主题）----
        String savedTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                final Throwable[] err = {null};
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstWizard wp = new AstWizard();
                    wp.addStep("填写信息", new JPanel());
                    wp.addStep("确认订单", new JPanel());
                    wp.next();
                    wp.setSize(420, 320);
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                            420, 320, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    try { wp.paint(gg); } finally { gg.dispose(); }
                }}); } catch (Throwable t) { err[0] = t; }
                if (err[0] != null) throw new RuntimeException(err[0]);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                : "Wizard 自检后主题现场应恢复";

        // ---- ⑦ 校验错误行（校验失败 → 错误文案展示：兜底/自定义/成功清除/回退清除/像素/AA）----
        // 禁动画：go 直接落终值，展开/收起同步确定（Animator 全局禁用语义；AstStatistic
        // 数值滚动自检同口径），避免展开进度依赖 EDT 时钟推进的非确定性。
        boolean animSaved = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // 初始态：无错误行
            AstWizard w0 = new AstWizard();
            w0.addStep("一", new JPanel());
            assert w0.errorRow.errorText() == null && w0.errorRow.errorProgress() == 0f
                    : "初始应无错误行";

            // a) 兜底路：validator 只返回 false（validateMessage 未覆写 → default null）
            AstWizard we = new AstWizard();
            final boolean[] pass = {false};
            we.addStep("一", new JPanel(), new AstWizard.StepValidator() {
                /**
                 * 自检 ⑷a 探针：由 pass 标志控制的校验器（先失败后放行）。
                 *
                 * @return pass 标志当前值
                 */
                public boolean validateStep() { return pass[0]; }
            });
            we.addStep("二", new JPanel());
            assert !we.next() : "校验失败仍应阻止 next";
            assert we.getCurrentStep() == 0 : "阻止后 current 不变";
            assert AstMessages.get("wizard.validation-failed").equals(we.errorRow.errorText())
                    : "兜底文案应为 wizard.validation-failed, got " + we.errorRow.errorText();
            assert AstMessages.get("wizard.validation-failed")
                    .equals(we.errorRow.getAccessibleContext().getAccessibleName())
                    : "错误行 AccessibleName 应同步文案（B4 最小语义）";
            assert we.errorRow.errorProgress() == 1f
                    : "禁动画下错误行展开进度应立即 1, got " + we.errorRow.errorProgress();

            // b) 下一步成功 → 错误行清除
            pass[0] = true;
            assert we.next() : "校验通过后应放行";
            assert we.getCurrentStep() == 1 : "放行后 current 1";
            assert we.errorRow.errorProgress() == 0f : "下一步成功应收起错误行";

            // c) 带文案路：validateMessage 自定义文案原样展示
            AstWizard wc = new AstWizard();
            wc.addStep("一", new JPanel(), new AstWizard.StepValidator() {
                /**
                 * 自检 ⑷c 探针：恒失败的校验器（自定义文案路断言）。
                 *
                 * @return 恒 false
                 */
                public boolean validateStep() { return false; }
                /**
                 * 自检 ⑷c 探针：自定义校验失败文案（原样展示断言）。
                 *
                 * @return 自定义文案
                 */
                public String validateMessage() { return "两项安全确认未勾齐"; }
            });
            wc.addStep("二", new JPanel());
            assert !wc.next() : "带文案 validator 同样阻止";
            assert "两项安全确认未勾齐".equals(wc.errorRow.errorText())
                    : "自定义文案应原样展示, got " + wc.errorRow.errorText();

            // d) 按钮点击路径（校验失败 → 阻止 + 错误行）+ 回退不受校验影响且清除错误行
            AstWizard wb = new AstWizard();
            wb.addStep("一", new JPanel());
            wb.addStep("二", new JPanel(), new AstWizard.StepValidator() {
                /**
                 * 自检 ⑷d 探针：恒失败的校验器（按钮点击路径断言）。
                 *
                 * @return 恒 false
                 */
                public boolean validateStep() { return false; }   // 恒阻止
            });
            wb.addStep("三", new JPanel());   // 三步：被阻止步非末步，按钮文案仍为「下一步」
            assert wb.next() : "步骤一无校验器放行";
            wb.nextBtn.doClick();   // 按钮路径：校验失败 → 阻止 + 错误行
            assert wb.getCurrentStep() == 1 : "按钮路径校验失败应阻止";
            assert wb.errorRow.errorText() != null : "按钮路径同样展示错误行";
            assert wb.previous() : "上一步不受校验影响";
            assert wb.getCurrentStep() == 0 : "回退到步骤一";
            assert wb.errorRow.errorProgress() == 0f : "回退应收起错误行";

            // f) 末步校验闸（P2）：完成按钮先过末步校验器（同 next() 口径）——false 阻止
            //    finish + 错误行（validateMessage 文案）；通过才触发 finishAction 且收起错误行
            AstWizard wfin = new AstWizard();
            final int[] finGated = {0};
            wfin.setFinishAction(new Runnable() { public void run() { finGated[0]++; } });
            final boolean[] lastOk = {false};
            wfin.addStep("一", new JPanel());
            wfin.addStep("二", new JPanel(), new AstWizard.StepValidator() {
                /**
                 * 自检 ⑷d 探针：由 lastOk 标志控制的末步门校验器。
                 *
                 * @return lastOk 标志当前值
                 */
                public boolean validateStep() { return lastOk[0]; }
                /**
                 * 自检 ⑷d 探针：末步校验失败文案。
                 *
                 * @return 自定义文案
                 */
                public String validateMessage() { return "末步校验未通过"; }
            });
            assert wfin.next() : "到末步（步骤一无校验器）";
            wfin.nextBtn.doClick();   // 末步按钮 = 「完成」：须先过末步校验器
            assert finGated[0] == 0 : "P2：末步校验失败应阻止完成（不旁路触发 finishAction）";
            assert wfin.getCurrentStep() == 1 : "P2：阻止后仍在末步";
            assert "末步校验未通过".equals(wfin.errorRow.errorText())
                    : "P2：末步校验失败应展示错误行, got " + wfin.errorRow.errorText();
            lastOk[0] = true;
            wfin.nextBtn.doClick();
            assert finGated[0] == 1 : "P2：末步校验通过后应触发完成";
            assert wfin.errorRow.errorProgress() == 0f : "P2：通过后错误行应收起";

            // e) 像素 + AA 双主题（错误行唯一视觉状态：dangerText 文案/图标 on fillBlank）
            final String savedThemeErr = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                for (final String tn : new String[]{"element-light", "element-dark"}) {
                    final Throwable[] perr = {null};
                    try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        assertContrast(theme().getDangerText(), theme().getFillBlank(),
                                "AstWizard error text [" + tn + "]");
                        AstWizard wpx = new AstWizard();
                        wpx.addStep("一", new JPanel(), new AstWizard.StepValidator() {
                            /**
                             * 自检 ⑷e 探针：恒失败的校验器（错误行像素/对比度探针）。
                             *
                             * @return 恒 false
                             */
                            public boolean validateStep() { return false; }
                        });
                        wpx.addStep("二", new JPanel());
                        wpx.next();   // 失败 → 错误行展开（禁动画 → 同步进度 1）
                        wpx.errorRow.setBounds(0, 0, 420, 20);   // 展开态高度，离屏直接绘制错误行
                        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                                420, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        try { wpx.errorRow.paint(gg); } finally { gg.dispose(); }
                        Color want = theme().getDangerText();
                        int hits = 0;
                        for (int y = 0; y < 20; y++) {
                            for (int x = 0; x < 420; x++) {
                                int rgb = img.getRGB(x, y);
                                if (((rgb >>> 24) & 0xFF) < 200) continue;   // 跳过透明/抗锯齿边缘
                                int d = Math.abs(((rgb >> 16) & 0xFF) - want.getRed())
                                        + Math.abs(((rgb >> 8) & 0xFF) - want.getGreen())
                                        + Math.abs((rgb & 0xFF) - want.getBlue());
                                if (d <= 24) hits++;
                            }
                        }
                        assert hits >= 40 : "[" + tn + "] 错误行应含 dangerText 系像素（图标实心圆底+文案）, got " + hits;
                    }}); } catch (Throwable t) { perr[0] = t; }
                    if (perr[0] != null) throw new RuntimeException(perr[0]);
                }
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(savedThemeErr);
            }
            assert savedThemeErr.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                    : "错误行自检后主题现场应恢复";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animSaved);
        }

        // ---- ⑧ W14-T2：切步通知 addStepChangeListener(old,new)（showStep 单点汇入）+
        //      setCurrentStep 跳步（不过 validator——javadoc 口径钉）+ reset（回步 0+清
        //      错误行/完成态）----
        // 禁动画：错误行展开/收起进度断言需同步确定（⑦ 同口径）
        boolean animSaved8 = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // ① next() 校验放行 → (0,1)；② 校验阻止不触发
            final java.util.List<String> wchHits = new ArrayList<String>();
            AstWizard wch = new AstWizard();
            wch.addStepChangeListener(new java.util.function.BiConsumer<Integer, Integer>() {
                /** 收听。 */
                public void accept(Integer oldIdx, Integer newIdx) { wchHits.add(oldIdx + ">" + newIdx); }
            });
            wch.addStep("一", new JPanel());
            wch.addStep("二", new JPanel(), new AstWizard.StepValidator() {
                /** 自检 ⑧ 探针：恒失败校验器（阻止 next，跳步旁路对照）。 */
                public boolean validateStep() { return false; }
            });
            wch.addStep("三", new JPanel());
            assert wch.next() : "步骤一无校验器放行";
            assert wchHits.equals(java.util.Arrays.asList("0>1"))
                    : "① next 触发 (old,new), got " + wchHits;
            assert !wch.next() : "恒失败校验器阻止 next";
            assert wchHits.size() == 1 : "② 校验阻止不触发（无步进）, got " + wchHits;
            // ③ setCurrentStep 不过 validator：拒绝态跳步仍成功（javadoc 口径钉）
            wch.setCurrentStep(2);
            assert wch.getCurrentStep() == 2 : "③ 拒绝态跳步仍成功（不过 validator）";
            assert wchHits.equals(java.util.Arrays.asList("0>1", "1>2"))
                    : "③ 跳步触发 (1,2), got " + wchHits;
            // 同值跳转：无操作
            wch.setCurrentStep(2);
            assert wchHits.size() == 2 : "③ 同值 setCurrentStep 无操作, got " + wchHits;
            // ④ previous 同汇入
            assert wch.previous() : "回退放行";
            assert wchHits.equals(java.util.Arrays.asList("0>1", "1>2", "2>1"))
                    : "④ previous 触发 (2,1), got " + wchHits;
            // ⑤ 越界 IOOB + add(null) IAE + remove 幂等
            try { wch.setCurrentStep(3); assert false; } catch (IndexOutOfBoundsException e) {}
            try { wch.setCurrentStep(-1); assert false; } catch (IndexOutOfBoundsException e) {}
            try { wch.addStepChangeListener(null); assert false; } catch (IllegalArgumentException e) {}
            wch.removeStepChangeListener(null);   // null 无操作
            assert wchHits.size() == 3 : "⑤ remove(null) 无操作, got " + wchHits;
            // ⑥ 单监听器异常隔离留痕（ThemeManager/AstForm fireFieldChange 先例）：
            //    第一监听器抛 RuntimeException 不吞第二监听器、不窜出 next 调用链
            final java.util.List<String> wIso = new ArrayList<String>();
            AstWizard wi = new AstWizard();
            wi.addStepChangeListener(new java.util.function.BiConsumer<Integer, Integer>() {
                /** 收听即炸（隔离钉探针）。 */
                public void accept(Integer o, Integer n) {
                    wIso.add("boom");
                    throw new RuntimeException("wizard-listener-boom");
                }
            });
            wi.addStepChangeListener(new java.util.function.BiConsumer<Integer, Integer>() {
                /** 收听。 */
                public void accept(Integer o, Integer n) { wIso.add(o + ">" + n); }
            });
            wi.addStep("一", new JPanel());
            wi.addStep("二", new JPanel());
            try {
                wi.next();
            } catch (RuntimeException e) {
                throw new AssertionError("Wizard 切步监听器异常应被隔离，不得窜出 next 调用链", e);
            }
            assert wIso.equals(java.util.Arrays.asList("boom", "0>1"))
                    : "⑥ 第一监听器抛异常后第二监听器仍应收到回调, got " + wIso;

            // ⑦ reset：回步 0 + 清错误行/完成态（末步「完成」文案还原）+ 经 showStep 触发 (last,0)
            final java.util.List<String> rHits = new ArrayList<String>();
            AstWizard wr = new AstWizard();
            wr.addStepChangeListener(new java.util.function.BiConsumer<Integer, Integer>() {
                /** 收听。 */
                public void accept(Integer o, Integer n) { rHits.add(o + ">" + n); }
            });
            wr.addStep("一", new JPanel());
            wr.addStep("二", new JPanel(), new AstWizard.StepValidator() {
                /** 自检 ⑧ 探针：恒失败校验器（制造错误行态）。 */
                public boolean validateStep() { return false; }
            });
            wr.addStep("三", new JPanel());
            wr.next();                      // 0→1
            wr.next();                      // 校验阻止 → 错误行展开
            assert wr.errorRow.errorProgress() == 1f : "⑦ 错误行应处展开态";
            wr.setCurrentStep(2);           // 跳步旁路（错误行随步骤离开收起）
            assert wr.errorRow.errorProgress() == 0f : "⑦ setCurrentStep 跳步应收起错误行";
            assert AstMessages.get("wizard.finish").equals(wr.nextBtn.getText())
                    : "⑦ 末步按钮=完成（完成态前置）, got " + wr.nextBtn.getText();
            wr.reset();
            assert wr.getCurrentStep() == 0 : "⑦ reset 回步 0";
            assert rHits.equals(java.util.Arrays.asList("0>1", "1>2", "2>0"))
                    : "⑦ reset 经 showStep 触发 (2,0), got " + rHits;
            assert wr.errorRow.errorProgress() == 0f : "⑦ reset 清错误/完成态";
            assert !wr.prevBtn.isEnabled() : "⑦ reset 后首步上一步禁用";
            assert AstMessages.get("wizard.next").equals(wr.nextBtn.getText())
                    : "⑦ reset 后按钮还原「下一步」（完成态清）, got " + wr.nextBtn.getText();
            // 已在 0 步：reset 无事件、无状态抖动
            rHits.clear();
            wr.reset();
            assert rHits.isEmpty() && wr.getCurrentStep() == 0 : "⑦ 已在 0 步 reset 无事件";
            assert wr.errorRow.errorProgress() == 0f : "⑦ 0 步 reset 不重新展示错误行";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(animSaved8);
        }

        System.out.println("AstWizard self-check OK");
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstWizard().selfCheck();
    }
}
