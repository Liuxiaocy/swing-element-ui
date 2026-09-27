package org.swelement.ui;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 向导（阶段三收尾 B3）——步骤条（复用 {@link AstSteps}）+ 内容卡 + 上一步/下一步/完成
 * 导航。每步可选 {@link StepValidator} 校验回调，校验失败阻止 next（V1 仅阻止，不展示
 * 错误文案——错误展示由业务在步骤内容内自行承载）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstWizard wizard = new AstWizard();
 *   wizard.addStep("基本信息", step1Panel);
 *   wizard.addStep("确认信息", step2Panel, () -> !requiredMissing);   // 校验失败阻止 next
 *   wizard.setFinishAction(() -> submit());
 *   wizard.next();                       // 前进一步（校验通过才动）
 *   wizard.previous();                   // 回退（不做校验）
 * </pre>
 *
 * <p><b>设计要点</b>：
 * <ul>
 *   <li>步骤条复用 {@link AstSteps}（横向；首步添加时创建，后续 addStep 重建并
 *       {@code setCurrent} 到当前位置——AstSteps.setSteps 会重置 current，故重建）；</li>
 *   <li>内容卡 CardLayout 按步骤索引切换，切换与步骤条同步；</li>
 *   <li>末步「下一步」按钮变「完成」：点击触发 {@link #setFinishAction} 的动作
 *       （未设置则无操作）；{@link #next()} 在末步返回 false（不隐式完成）；</li>
 *   <li>前一步不做校验（标准向导语义）；</li>
 *   <li>步骤切换时给内容卡设置 AccessibleName = 步骤标题（最小语义，屏幕阅读器
 *       可感知当前步——B4 a11y 最小语义口径）。</li>
 * </ul>
 *
 * <p>文案经 {@link org.swelement.framework.util.AstMessages} 键化（i18n 批 1）。
 */
public class AstWizard extends AstContainerComponent {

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

    /** 步骤条（首个 addStep 时创建，后续重建）。 */
    private AstSteps stepsBar;
    /** 内容卡容器（CardLayout 按索引切换）。 */
    private final JPanel cardPanel = new JPanel(new CardLayout());
    /** 上一步/下一步按钮（文案随状态：末步「下一步」→「完成」）。 */
    private final AstButton prevBtn = new AstButton(AstMessages.get("wizard.prev"));
    private final AstButton nextBtn = new AstButton(AstMessages.get("wizard.next"));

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
        add(buttons, BorderLayout.SOUTH);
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
     * 添加带校验器的步骤（重载）：该步的 next() 前先执行校验，false 阻止前进。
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
     * 前进一步：当前步有校验器且校验失败 → 阻止（不动，返回 false）；
     * 已是末步 → 返回 false（不隐式完成，完成走「完成」按钮/finishAction）。
     *
     * @return 成功前进返回 true
     */
    public boolean next() {
        if (current >= titles.size() - 1) return false;
        StepValidator v = validators.get(current);
        if (v != null && !v.validateStep()) return false;
        showStep(current + 1);
        return true;
    }

    /**
     * 回退一步（不做校验）；已是第一步返回 false。
     *
     * @return 成功回退返回 true
     */
    public boolean previous() {
        if (current <= 0) return false;
        showStep(current - 1);
        return true;
    }

    /**
     * 触发完成动作（末步「完成」按钮路径）：finishAction 未设置为无操作。
     * 完成后不自动重置步骤（业务侧可自行 {@code showStep(0)} 或弃用组件）。
     */
    public void finish() {
        Runnable r = finishAction;
        if (r != null) r.run();
    }

    /** 步骤总数。 */
    public int getStepCount() { return titles.size(); }

    /** 当前步索引（0 起）。 */
    public int getCurrentStep() { return current; }

    // ==================== 内部 ====================

    /** 切换到指定步：内容卡 + 步骤条同步，AccessibleName = 步骤标题（最小语义）。 */
    private void showStep(int idx) {
        current = idx;
        ((CardLayout) cardPanel.getLayout()).show(cardPanel, String.valueOf(idx));
        cardPanel.getAccessibleContext().setAccessibleName(AstMessages.getFmt("wizard.step.accessible", titles.get(idx)));
        if (stepsBar != null) stepsBar.setCurrent(idx);
        updateButtons();
        repaint();
    }

    /** 「下一步/完成」按钮：末步触发完成动作，否则前进一步（校验失败由 next 阻止）。 */
    private void onNextButton() {
        if (current >= titles.size() - 1) finish();
        else next();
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

    // ==================== 自检 ====================

    /** 自检：addStep 守卫、导航（next/previous/边界/校验阻止）、完成回调、
     *  按钮状态与点击路径、步骤条复用、离屏绘制烟雾。 */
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

        System.out.println("AstWizard self-check OK");
    }

    public static void main(String[] args) {
        new AstWizard().selfCheck();
    }
}
