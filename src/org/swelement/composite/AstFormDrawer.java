package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDrawer;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstMessage;
import org.swelement.ui.AstSteps;
import org.swelement.ui.FormValueProvider;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Spec 驱动抽屉表单（组合层，场景后缀 <b>Dialog</b>；ProComponents {@code DrawerForm}
 * 对应）：与 {@link AstFormDialog} <b>完全同构</b>的 Spec/配置/SubmitListener 契约，
 * 承载从 {@code AstDialog.show}（居中卡片弹窗）改为 {@link AstDrawer#show}（右侧
 * 滑出抽屉）——其余契约（校验闸/异步 loading/分步 setSteps/取消-Esc 不回调）不变，
 * 详见 {@link AstFormDialog} 类注释（本类 javadoc 与其交叉引用，不重复展开）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   new AstFormDrawer("编辑物料",
 *           new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true))
 *           .setInitialValues(rowValues)
 *           .show(frame, new AstFormDialog.AsyncSubmitListener() {
 *               public void onSubmit(Map&lt;String, String&gt; values, AstDialog.Completion done) {
 *                   saveInBackground(values, done);   // done.success() 关抽屉 / done.fail(msg) 保抽屉恢复
 *               }});
 * </pre></p>
 *
 * <p><b>与 AstFormDialog 的差异（仅承载层）</b>：</p>
 * <ul>
 *   <li>方向固定 {@link AstDrawer.Direction#RIGHT}（薄变体 V1；宽度经 {@link #setWidth}
 *       控制，AstDrawer 钳制 [240, 宿主宽 × 0.6]，默认 480）；</li>
 *   <li>按钮行为本类自持：AstDrawer 无卡片页脚（仅标题栏 + 滚动 body），故
 *       取消/上一步/确定按钮行随 body 组装（右对齐，按钮间距 Space token）——
 *       <b>复用/镜像裁定</b>：{@link AstFormDialog} 的构建逻辑闭死在其私有
 *       {@code openOnEdt}（AstDialog 卡片页脚 + 确认通道挂闸），跨承载不可
 *       复用且本批不可改其源（并行域边界），故按 spec 批七 P4 裁定取<b>镜像薄壳</b>：
 *       构建表单 → 自组按钮行 → {@code AstDrawer.show} 承载，校验闸/异步/分步逻辑
 *       与 FormDialog 逐句同款。按钮自持的副产品：校验闸为直连 ActionListener，
 *       <b>无需</b> FormDialog 的确认通道；程序化关抽屉（提交成功/取消按钮收口）经
 *       A3 {@link AstDrawer#close(Window)}（程序路径，越用户锁走完整滑出+收口）
 *       承载——<b>零反射</b>（A3 起弃批七「单点反射 {@code DrawerPanel.close}」旧路）；</li>
 *   <li><b>A3</b>：{@link AstFormDialog.AsyncSubmitListener} 提交（抽屉版处理中态
 *       <b>自持</b>——无 AstDialog 卡片托管：确定按钮 loading + 用户关闭锁 + 自带
 *       取消按钮禁用 + 防重复闸；进入前快照开发者锁，fail 恢复到快照〔保留开发者
 *       锁〕，后台 {@code done.success()}/{@code fail()}/{@code fail(msg)} 结算，
 *       过期〔本会话卡片已开始关闭/已关/被顶替——按会话捕获判属，同实例再 show 不串扰〕
 *       忽略）；{@link #setOnCancel} 注册取消回调（未提交
 *       成功而关闭时触发：取消/Esc/×/遮罩/{@link #close()}/被顶替）；
 *       {@link #close()} 编程式关闭本实例抽屉（不误关被顶替后的他人卡片）、
 *       {@link #isShowing()} 查询本实例抽屉是否在显示；</li>
 *   <li>Enter = 提交（body 窗口级按键绑定，非末步 = 下一步——FormDialog 确认通道
 *       两路语义对齐；文本组件自身消费 Enter 时不受影响）；</li>
 *   <li>取消按钮/Esc/× /点遮罩：AstDrawer 既有关闭契约（不回调 onSubmit）；
 *       {@link #setCancelText("")} 传空串隐藏取消按钮（FormDialog 同语义）；</li>
 *   <li>V1 申报：AstDrawer 将整个 body 置入滚动视口，超长表单时按钮行随内容
 *       滚动（无固定页脚位）；抽屉高度恒为宿主全高（AstDrawer 既有口径）。</li>
 * </ul>
 *
 * <p>线程：{@link #show} 可在任意线程调用（非 EDT 自动 invokeLater，组装全在 EDT）。
 * i18n 零新键——复用 {@code formdialog.*} 与 {@code messagebox.button.cancel}。</p>
 */
public class AstFormDrawer {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstFormDrawer.class);

    // ==================== 状态 ====================

    private final String title;
    private final AstDynamicForm.FieldSpec[] specs;
    /** 构造期即构建的表单（可先取值/回填再 show；重复 show 复用同一表单实例，用户输入保留）。 */
    private final AstDynamicForm form;
    private String okText;
    private String cancelText;
    /** 抽屉宽（AstDrawer 钳制 [240, ownerW×0.6]；默认 480）。 */
    private int width = 480;
    private boolean async;

    // ---- 分步模式状态（镜像 AstFormDialog；stepTitles == null = 单页模式） ----
    private List<String> stepTitles;
    private int[] specStepIdx;
    private int currentStep;

    // ---- 每次 show 装配/重置的会话态 ----
    /** 本次 show 的抽屉卡片（提交成功关抽屉用；卸载/被顶替后 getParent()==null 即失效判据）。 */
    private JComponent card;
    /** 一次结算闸：slide-out 期间二次点击不重复回调。 */
    private boolean settled;
    private AstSteps stepsBar;
    private AstButton prevButton;
    private AstButton submitButton;
    /** 本次 show 自带取消按钮引用（A3：进入处理中禁用、fail 恢复随开发者锁快照；无取消按钮为 null）。 */
    private AstButton cancelButtonRef;

    // ---- A3 会话态（每次 show 刷新；close()/isShowing()/处理中锁判属依据） ----
    /** 本次 show 的宿主窗口（close() 经 AstDrawer.close(activeOwner) 按窗口定位当前抽屉）。 */
    private Window activeOwner;
    /** 取消回调（未提交成功而关闭时触发：取消/Esc/×/遮罩/close()/被顶替；null = 无）。 */
    private Runnable onCancel;
    /** 异步处理中标记（防重复提交闸：进入异步处理中置 true、结算清 false——Enter 通道亦受闸）。 */
    private boolean processing;
    /** 进入处理中前的开发者锁快照（A3 fail 恢复用——恢复到快照，保留开发者锁）。 */
    private boolean closableBeforeProcessing = true;

    // ==================== 构造与配置 ====================

    /**
     * 创建抽屉表单（构造期即按 specs 构建 {@link AstDynamicForm}；抽屉在 {@link #show} 时创建）。
     *
     * @param title 抽屉标题栏文字（非 null）
     * @param specs 字段规格（可变参数；可为空数组；元素 null 由 AstDynamicForm 拒绝）
     * @throws IllegalArgumentException title 或 specs 为 null
     */
    public AstFormDrawer(String title, AstDynamicForm.FieldSpec... specs) {
        if (title == null) throw new IllegalArgumentException("title must not be null");
        if (specs == null) throw new IllegalArgumentException("specs must not be null");
        this.title = title;
        this.specs = specs;
        this.form = new AstDynamicForm();
        for (AstDynamicForm.FieldSpec s : specs) {
            this.form.addFieldSpec(s);
        }
        this.form.build();
    }

    /**
     * 回填初始值（编辑场景；对已构建表单立即生效——构造后、show 前调用）。
     * 未知标签静默忽略；null 值条目跳过（与 {@code AstFormDialog.setInitialValues} 同语义）。
     *
     * @param values 标签 → 表单值串（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException values 为 null
     */
    public AstFormDrawer setInitialValues(Map<String, String> values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            Component field = form.getField(e.getKey());
            if (field instanceof FormValueProvider) {
                ((FormValueProvider) field).setFormValue(e.getValue());
            }
        }
        return this;
    }

    /**
     * 自定义确定按钮文字（默认 {@code formdialog.submit}=提交；分步模式末步文案同此）。
     *
     * @param t 按钮文字（非 null、非空）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null 或空串
     */
    public AstFormDrawer setOkText(String t) {
        if (t == null || t.isEmpty()) throw new IllegalArgumentException("okText must not be null or empty");
        this.okText = t;
        return this;
    }

    /**
     * 自定义取消按钮文字（默认复用 {@code messagebox.button.cancel}=取消）；
     * 传空串隐藏取消按钮（Esc/×/点遮罩仍可关闭——AstDrawer 既有契约）。
     *
     * @param t 按钮文字（null 非法；"" = 隐藏）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null
     */
    public AstFormDrawer setCancelText(String t) {
        if (t == null) throw new IllegalArgumentException("cancelText must not be null (empty string hides it)");
        this.cancelText = t;
        return this;
    }

    /**
     * 设置抽屉宽度（DrawerPanel 卡宽口径：钳制 [240, 宿主宽 × 0.6]，默认 480）。
     *
     * @param w 宽度像素（&gt; 0）
     * @return this（链式）
     * @throws IllegalArgumentException w ≤ 0
     */
    public AstFormDrawer setWidth(int w) {
        if (w <= 0) throw new IllegalArgumentException("width must be positive: " + w);
        this.width = w;
        return this;
    }

    /**
     * 异步提交模式（默认 false）：提交时确定按钮 loading（文案 {@code formdialog.saving}），
     * listener 返回 true 后关抽屉恢复，false/异常恢复按钮保抽屉（FormDialog 同款）。
     *
     * @param async true 开启
     * @return this（链式）
     * @deprecated A3（spec §4.3）：SubmitListener 在 EDT 上同步执行，listener 不返回 loading
     *         就转不起来（阻塞 EDT，spec §5.5）——新代码请用
     *         {@link #show(Window, AstFormDialog.AsyncSubmitListener)}（组件托管 loading/关闭锁/防重复，
     *         后台 {@code done.success()}/{@code fail()} 结算）。行为兼容保留：存量同步契约
     *         逐字不变，自检 ⑺ 旧外观用例仍全量回归。
     */
    @Deprecated
    public AstFormDrawer setAsync(boolean async) {
        this.async = async;
        return this;
    }

    /**
     * A3：注册取消回调——未提交成功而关闭时触发（取消按钮/Esc/×/点遮罩/{@link #close()}/被顶替；
     * 提交成功关抽屉不触发）。异常不外泄（单行 warn 日志，A6 口径）。
     *
     * @param r 回调（传 null 清除）
     * @return this（链式）
     */
    public AstFormDrawer setOnCancel(Runnable r) { this.onCancel = r; return this; }

    /**
     * 启用<b>分步表单模式</b>（与 {@code AstFormDialog.setSteps} 逐句同契约）：
     * {@code FieldSpec.step(标题)} 按标题等值归组（无标记归首步，标记不在 titles 内
     * 构造期 IAE）；body 底部出现 {@link AstSteps} 迷你指示 + 按钮行加入「上一步」
     * （首步禁用）；确定按钮非末步 =「下一步」（每步独立校验 {@code validateFields}，
     * 失败停留 + 错误行 + 聚焦首错）、末步 = 提交文案；末步提交 = 全量校验闸
     * （首错落非当前步时自动跳回聚焦）。未 setSteps = 单页原样。<b>须在 show 前调用</b>。
     *
     * @param titles 步骤标题（非 null、非空、不含 null 元素）
     * @return this（链式）
     * @throws IllegalArgumentException titles 为 null/空/含 null 元素，或存在 step 标记
     *                                  不在 titles 内（消息附字段标签与标记）
     */
    public AstFormDrawer setSteps(List<String> titles) {
        if (titles == null) throw new IllegalArgumentException("titles must not be null");
        if (titles.isEmpty()) throw new IllegalArgumentException("titles must not be empty");
        for (String t : titles) {
            if (t == null) throw new IllegalArgumentException("step title must not be null");
        }
        int[] idx = new int[specs.length];
        for (int i = 0; i < specs.length; i++) {
            String marker = specs[i].getStep();
            if (marker == null) { idx[i] = 0; continue; }
            int at = titles.indexOf(marker);
            if (at < 0) {
                throw new IllegalArgumentException("field step marker not found in titles (field \""
                        + specs[i].getLabel() + "\", marker \"" + marker + "\")");
            }
            idx[i] = at;
        }
        this.stepTitles = new ArrayList<String>(titles);
        this.specStepIdx = idx;
        return this;
    }

    // ==================== 显示与提交闸 ====================

    /**
     * 显示抽屉（同步提交：任意线程可调，非 EDT 自动 marshal 到 EDT；方向固定 RIGHT）。
     *
     * @param owner   宿主窗口（JFrame/JDialog 等 RootPaneContainer，非 null）
     * @param listener 提交监听（非 null；复用 {@link AstFormDialog.SubmitListener}）
     * @throws IllegalArgumentException owner/listener 为 null，或 owner 不是 RootPaneContainer
     */
    public void show(final Window owner, final AstFormDialog.SubmitListener listener) {
        showImpl(owner, listener);
    }

    /** A3：异步提交显示（组件托管 loading/用户关闭锁/防重复）。守卫与线程语义同同步版。 */
    public void show(final Window owner, final AstFormDialog.AsyncSubmitListener listener) {
        showImpl(owner, listener);
    }

    /** 显示公共底座：守卫（owner null → 非 RPC → listener null，同步版历史顺序）+ EDT marshal。 */
    private void showImpl(final Window owner, final Object listener) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (!(owner instanceof RootPaneContainer)) {
            throw new IllegalArgumentException("owner must be a RootPaneContainer (JFrame/JDialog/...)");
        }
        if (listener == null) throw new IllegalArgumentException("listener must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            openOnEdt(owner, listener);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { openOnEdt(owner, listener); }
            });
        }
    }

    /** EDT 上组装抽屉：body（表单 + 步骤指示 + 按钮行）→ AstDrawer.show 承载 → 定位卡片 → Enter 绑定。 */
    private void openOnEdt(final Window owner, final Object listener) {
        currentStep = 0;                       // 每次 show 从首步开始（表单实例/已输入值复用）
        settled = false;
        processing = false;                    // A3：防重复闸随会话重置
        // A3：本会话「已提交成功」旗标——会话局部（非实例字段）：onClosed 闭包与本会话两条成功路
        // 共享同一数组；同实例滑出窗口内再 show 时新会话另起一份，旧会话 onClosed 读的仍是自己的旗标
        final boolean[] sessionSubmitted = {false};
        stepsBar = null;
        prevButton = null;
        cancelButtonRef = null;

        // 按钮行：右对齐（取消 | 上一步 | 下一步/提交——FormDialog 卡片页脚同序）
        JPanel footer = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT,
                org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm(), 0));
        footer.setOpaque(false);
        if (cancelText == null || !cancelText.isEmpty()) {
            AstButton cancel = new AstButton(
                    cancelText != null ? cancelText : AstMessages.get("messagebox.button.cancel"),
                    AstButton.Type.DEFAULT, false);
            cancel.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    // A3：开发者锁/处理中锁统一经 isUserCloseEnabled 判（AstDrawer.close 程序路径
                    // 本身越锁，闸须在 listener 前置）——RESULT_CANCEL 路径：关，不回调 onSubmit
                    if (isUserCloseBlocked()) return;
                    AstDrawer.close(activeOwner);
                }
            });
            footer.add(cancel);
            cancelButtonRef = cancel;          // A3：处理中禁用/恢复引用
        }
        if (stepTitles != null) {
            prevButton = new AstButton(AstMessages.get("formdialog.step.prev"), AstButton.Type.DEFAULT, false);
            prevButton.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    if (currentStep > 0) applyStep(currentStep - 1);   // 回退不校验，数据保留
                }
            });
            footer.add(prevButton);
        }
        submitButton = new AstButton(
                stepTitles != null ? stepOkText()
                        : (okText != null ? okText : AstMessages.get("formdialog.submit")),
                AstButton.Type.PRIMARY, false);
        submitButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { runConfirmGate(listener, sessionSubmitted); }
        });
        footer.add(submitButton);

        // 南区：步骤指示（分步模式）+ 按钮行
        JPanel south = new JPanel(new BorderLayout(0, 0));
        south.setOpaque(false);
        if (stepTitles != null) {
            stepsBar = new AstSteps(new ArrayList<String>(stepTitles));
            stepsBar.setSimple(true);
            JPanel stepsLine = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
            stepsLine.setOpaque(false);
            stepsLine.setBorder(new EmptyBorder(
                    org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm(), 0, 0, 0));
            stepsLine.add(stepsBar);
            south.add(stepsLine, BorderLayout.NORTH);
        }
        south.add(footer, BorderLayout.SOUTH);

        final JPanel body = new JPanel(new BorderLayout(0,
                org.swelement.core.theme.ThemeManager.getCurrent().getSpaceMd()));   // 表单 ↔ 南区 = md
        body.setOpaque(false);
        body.add(form, BorderLayout.CENTER);
        body.add(south, BorderLayout.SOUTH);

        // 承载：AstDrawer.show（右抽屉；onClosed 挂 A3 onCancel——取消/Esc/×/遮罩/close()/被顶替路径
        // 未提交成功时触发取消回调；提交成功路经会话局部 sessionSubmitted 短路——读本会话旗标而非
        // 实例字段：成功关后滑出窗口内同实例再 show，新会话重置不波及旧会话 onClosed 的判定）
        AstDrawer.show(owner, AstDrawer.Direction.RIGHT, title, body, width, new Runnable() { public void run() {
            if (sessionSubmitted[0]) return;   // 本会话提交成功路不触发
            if (onCancel != null) {
                try {
                    onCancel.run();
                } catch (Throwable t) {
                    // A6 同口径：单行标记附消息、不打栈，异常不外泄到抽屉收口内部
                    LOG.warn("onCancel threw: "
                            + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
                }
            }
        }});
        card = findDrawerCard(owner);
        if (card == null) {
            throw new IllegalStateException("AstFormDrawer: 未找到 AstDrawer 卡片（抽屉结构异常）");
        }
        activeOwner = owner;                   // A3 会话态：close()/isShowing()/锁闸判属（每次 show 刷新）
        if (stepTitles != null) applyStep(0);

        // Enter = 确认闸（body 窗口级绑定；抽屉关闭随组件树摘除自动失效）
        body.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "ast-formdrawer-confirm");
        body.getActionMap().put("ast-formdrawer-confirm", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { runConfirmGate(listener, sessionSubmitted); }
        });
    }

    /**
     * 确认闸：分步推进校验 / 末步全量校验 → 同步 {@link AstFormDialog.SubmitListener} 或异步
     * {@link AstFormDialog.AsyncSubmitListener}（经 instanceof 分派）→ 关抽屉或保抽屉
     * （FormDialog 同构；异步分支处理中态<b>自持</b>——抽屉无 AstDialog 卡片托管）。
     *
     * @param listener         提交监听（SubmitListener 同步 / AsyncSubmitListener 异步）
     * @param sessionSubmitted 本会话「已提交成功」旗标（openOnEdt 会话局部；两条成功路置位，onClosed 读）
     */
    private void runConfirmGate(final Object listener, final boolean[] sessionSubmitted) {
        if (settled || processing) return;     // A3：slide-out 二次点击/异步处理中（含 Enter 通道）防重复
        if (stepTitles != null) {
            if (currentStep < stepTitles.size() - 1) {
                List<String> labels = labelsOfStep(currentStep);
                if (!form.validateFields(labels)) {
                    focusFirstError(labels);
                    return;                     // 当前步校验失败：停留，不回调不关
                }
                form.clearAllErrors();          // 推进前净场（子集外连带错误行清除）
                applyStep(currentStep + 1);
                return;
            }
            if (!form.validateForm()) {
                jumpToFirstErrorStep();
                return;                         // 末步全量校验失败：保抽屉
            }
        } else {
            if (!form.validateForm()) {
                focusFirstError();
                return;                         // 校验失败：保抽屉
            }
        }
        if (listener instanceof AstFormDialog.AsyncSubmitListener) {
            // A3 异步：处理中态自持（不依赖 AstDialog 卡片的 enterProcessing）——快照开发者锁 →
            // 上用户关闭锁 → 确定 loading → 取消禁用，不结算即返，后台 done.success()/fail() 结算
            processing = true;
            closableBeforeProcessing = AstDrawer.isUserCloseEnabled(activeOwner);
            AstDrawer.setUserCloseEnabled(activeOwner, false);
            submitButton.setLoadingText(AstMessages.get("formdialog.saving"));
            submitButton.setLoading(true);
            if (cancelButtonRef != null) cancelButtonRef.setEnabled(false);
            ((AstFormDialog.AsyncSubmitListener) listener).onSubmit(collectValues(), drawerCompletion(sessionSubmitted));
            return;
        }
        AstFormDialog.SubmitListener sync = (AstFormDialog.SubmitListener) listener;
        boolean close = false;
        try {
            if (async) {
                submitButton.setLoadingText(AstMessages.get("formdialog.saving"));
                submitButton.setLoading(true);
            }
            close = sync.onSubmit(collectValues());
        } catch (Throwable t) {
            // A6（A5 同口径）：单行标记附消息、不打栈——异常首行会被 UiVerifyTool
            // 的疑似失败行扫描误收进 failures[]（负向自检的预期异常污染判定列表）
            LOG.warn("SubmitListener threw (drawer kept open): "
                    + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
        } finally {
            if (async && !close) submitButton.setLoading(false);
        }
        if (close) {
            settled = true;
            sessionSubmitted[0] = true;        // A3：本会话成功关抽屉，onClosed 不误报取消
            AstDrawer.close(activeOwner);      // 滑出关闭（程序路径；onClosed 经本会话旗标短路）
        }
    }

    /**
     * A3：抽屉版 Completion——自实现（无 AstDialog 卡片托管）：处理中态自持、只结算一次/EDT 化/过期忽略。
     * <b>会话捕获</b>（T5 confirmGateFor 的 cardRef 同款）：创建时（本会话确认事件内同步调用）把
     * 卡片/宿主/按钮/锁快照固化为局部 final，结算闭包只读这些会话局部量——同一实例 close() 后再
     * show 时 openOnEdt 会把实例字段重指到新会话，旧句柄迟到结算若读实例字段即串扰新会话。
     *
     * @param sessionSubmitted 本会话「已提交成功」旗标（success 结算置位，本会话 onClosed 据此不报取消）
     */
    private AstDialog.Completion drawerCompletion(final boolean[] sessionSubmitted) {
        final JComponent sCard = card;
        final Window sOwner = activeOwner;
        final AstButton sSubmit = submitButton;
        final AstButton sCancel = cancelButtonRef;
        final boolean sClosable = closableBeforeProcessing;
        return new AstDialog.Completion() {
            /** 一次性闸：CAS 判重（T3 CompletionHandle 同款）——任意线程并发结算只放行第一次；fail 后重试=新句柄，天然成立。 */
            private final java.util.concurrent.atomic.AtomicBoolean settledOnce =
                    new java.util.concurrent.atomic.AtomicBoolean(false);
            public void success() { settle(true, null); }
            public void fail() { settle(false, null); }
            public void fail(String message) { settle(false, message); }
            private void settle(final boolean ok, final String msg) {
                if (!settledOnce.compareAndSet(false, true)) return;   // 只第一次生效（T3 教训：一次性语义每句柄一次）
                Runnable edt = new Runnable() { public void run() {
                    // 过期忽略（spec §5.3）：本会话卡片已卸载（外部 close/被顶替后 parent==null）或已开始关闭
                    //（滑出窗口内仍挂载但 closing——AstDrawer.isShowing 口径即 false；T3 卡片级 finished
                    //「已开始关闭即忽略」同口径）即静默返回——谓词全用会话捕获量，同实例再 show 后旧句柄
                    // 看到的仍是旧卡，不会把锁恢复/关闭/成功旗标作用到新会话；处理中 close() 后迟到的
                    // success 亦被忽略，onCancel 照常触发（close() = 按取消结算）。挂载即为该宿主当前卡
                    //（顶替路径同步摘旧卡），故 isShowing(sOwner) 判的必是本卡；sCard 非 null ⇒ sOwner 非 null。
                    if (sCard == null || sCard.getParent() == null || !AstDrawer.isShowing(sOwner)) return;
                    processing = false;                      // 解除防重复闸（fail 后可重试）
                    sSubmit.setLoading(false);
                    AstDrawer.setUserCloseEnabled(sOwner, sClosable);  // 恢复开发者锁快照（保留开发者锁）
                    if (sCancel != null) sCancel.setEnabled(sClosable);
                    if (ok) {
                        settled = true;
                        sessionSubmitted[0] = true;          // 本会话成功关抽屉，onClosed 不误报取消
                        AstDrawer.close(sOwner);
                    } else if (msg != null && !msg.isEmpty()) {
                        AstMessage.error(sOwner, msg);
                    }
                }};
                if (SwingUtilities.isEventDispatchThread()) edt.run();
                else SwingUtilities.invokeLater(edt);
            }
        };
    }

    // ==================== A3：编程式关闭与状态查询 ====================

    /**
     * A3：编程式关闭本实例抽屉（按取消结算：触发 onCancel；处理中也可关——过期结算由句柄忽略）。
     * 已关/被顶替（card 已卸载）时无操作，不误关他人抽屉。非 EDT 自动 invokeLater。
     */
    public void close() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { close(); }});
            return;
        }
        if (card == null || card.getParent() == null) return;   // 已关/被顶替：无操作
        AstDrawer.close(activeOwner);   // 按窗口关 = 本实例的抽屉（card 仍挂载时必是本实例）
    }

    /** A3：本实例抽屉是否显示（EDT 上查询；卡片卸载/被顶替即 false）。 */
    public boolean isShowing() {
        return card != null && card.getParent() != null;
    }

    /** A3：用户关闭是否被闸（开发者锁/处理中锁统一经 isUserCloseEnabled 判；无抽屉时视为可用）。 */
    private boolean isUserCloseBlocked() {
        return activeOwner != null && !AstDrawer.isUserCloseEnabled(activeOwner);
    }

    // ==================== 分步模式内部装配（镜像 AstFormDialog） ====================

    /** 当前步确定按钮文案：非末步 =「下一步」，末步 = 提交文案（okText 优先）。 */
    private String stepOkText() {
        if (stepTitles != null && currentStep < stepTitles.size() - 1) {
            return AstMessages.get("formdialog.step.next");
        }
        return okText != null ? okText : AstMessages.get("formdialog.submit");
    }

    /** 指定步的字段标签集合（规格序；无字段的步骤为空集合）。 */
    private List<String> labelsOfStep(int stepIdx) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < specs.length; i++) {
            if (specStepIdx[i] == stepIdx) out.add(specs[i].getLabel());
        }
        return out;
    }

    /** 应用步骤态：指示条步进 + 字段行分组显隐 + 确定/上一步按钮文案与可用性。 */
    private void applyStep(int idx) {
        currentStep = idx;
        if (stepsBar != null) stepsBar.setCurrent(idx);
        for (int i = 0; i < specs.length; i++) {
            form.setFieldVisible(specs[i].getLabel(), specStepIdx[i] == idx);
        }
        if (submitButton != null) {
            submitButton.setText(stepOkText());
            submitButton.revalidate();
        }
        if (prevButton != null) prevButton.setEnabled(idx > 0);
    }

    /** 末步全量校验失败落点：首错标签归哪步跳回哪步，再聚焦首错（FormDialog 同款）。 */
    private void jumpToFirstErrorStep() {
        String first = firstErrorLabel(null);
        if (first == null) return;
        int target = -1;
        for (int i = 0; i < specs.length; i++) {
            if (specs[i].getLabel().equals(first)) { target = specStepIdx[i]; break; }
        }
        if (target >= 0 && target != currentStep) applyStep(target);
        focusLabel(first);
    }

    private void focusFirstError() { focusFirstError(null); }

    /** 校验失败时聚焦首个错误字段（scope 非空 = 规格序内首个属 scope 的错误；经 focusLabel 直调
     *  字段 requestFocusInWindow——A1 输入族已转发焦点到内层文本组件）。 */
    private void focusFirstError(Collection<String> scope) {
        String firstLabel = firstErrorLabel(scope);
        if (firstLabel == null) return;
        focusLabel(firstLabel);
    }

    /** 按标签聚焦字段（A1：输入族容器已转发焦点到内层文本组件，直调即可）。 */
    private void focusLabel(String label) {
        JComponent field = form.getField(label);
        if (field == null) return;
        field.requestFocusInWindow();
    }

    /** 规格序内首个错误标签（scope 非空时限定该集合；无匹配 null）。 */
    private String firstErrorLabel(Collection<String> scope) {
        Map<String, String> errors = form.getErrors();
        if (errors.isEmpty()) return null;
        if (scope == null) return errors.keySet().iterator().next();
        for (AstDynamicForm.FieldSpec s : specs) {
            if (scope.contains(s.getLabel()) && errors.containsKey(s.getLabel())) return s.getLabel();
        }
        return null;
    }

    /** 收集全部字段值（FieldSpec 构造序；FormValueProvider 优先，JTextField 兜底）。 */
    private Map<String, String> collectValues() {
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (AstDynamicForm.FieldSpec s : specs) {
            JComponent field = form.getField(s.getLabel());
            if (field instanceof FormValueProvider) {
                out.put(s.getLabel(), ((FormValueProvider) field).getFormValue());
            } else if (field instanceof JTextComponent) {
                out.put(s.getLabel(), ((JTextComponent) field).getText());
            }
        }
        return out;
    }

    // ==================== 抽屉定位（A3 判属用；关闭经 AstDrawer.close 承载，零反射） ====================

    /**
     * 宿主 GlassPane 子树 BFS 定位 AstDrawer 卡片（A3 仅定位判属用——关闭不再反射
     * {@code DrawerPanel.close}，统一走 {@link AstDrawer#close(Window)}）。
     * {@code AstDrawer.DrawerPanel} 为 ui 包包私有类（跨包不可 instanceof），按类名
     * 匹配（AstFormDialog.findDialogCard BFS 同范式）。
     */
    private static JComponent findDrawerCard(Window owner) {
        Component gp = ((RootPaneContainer) owner).getGlassPane();
        if (!(gp instanceof Container)) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(gp);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if ("org.swelement.ui.AstDrawer$DrawerPanel".equals(c.getClass().getName())) {
                return (JComponent) c;
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    // ==================== 自检（java -ea）====================

    /** 自检入口。 */
    public static void main(String[] args) { selfCheck(); }

    /** 自检主体（AstFormDialog.selfCheck 同构缩样）：守卫/回填/校验失败保抽屉/成功回调关抽屉/
     *  Esc 不回调/抽屉承载与宽度/异步异常恢复/分步缩样。 */
    static void selfCheck() {
        // ---- ⑴ 守卫（与 FormDialog 同款） ----
        boolean threw = false;
        try { new AstFormDrawer(null, new AstDynamicForm.FieldSpec("a", AstDynamicForm.InputType.TEXT)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null title"; threw = false;
        try { new AstFormDrawer("t", (AstDynamicForm.FieldSpec[]) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null specs"; threw = false;
        try { new AstFormDrawer("t").setOkText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null okText"; threw = false;
        try { new AstFormDrawer("t").setOkText(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "empty okText"; threw = false;
        try { new AstFormDrawer("t").setCancelText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null cancelText"; threw = false;
        try { new AstFormDrawer("t").setWidth(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "width 0"; threw = false;
        try { new AstFormDrawer("t").setInitialValues(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null initialValues"; threw = false;
        try { new AstFormDrawer("t").show(null, noopListener()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null owner"; threw = false;
        try { new AstFormDrawer("t").show(new Window((java.awt.Frame) null) { }, noopListener()); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "non-RPC owner"; threw = false;
        try { new AstFormDrawer("t").show(new javax.swing.JFrame(), (AstFormDialog.SubmitListener) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener"; threw = false;
        // A3：异步 show 的 null listener（显式转型消歧——同参位两个重载都收 null）
        try { new AstFormDrawer("t").show(new javax.swing.JFrame(), (AstFormDialog.AsyncSubmitListener) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "A3 async show null listener"; threw = false;
        try { new AstFormDrawer("t").setSteps(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSteps(null) 应 IAE"; threw = false;
        try { new AstFormDrawer("t").setSteps(new ArrayList<String>()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSteps(空) 应 IAE"; threw = false;
        try { new AstFormDrawer("t").setSteps(java.util.Arrays.asList("甲", null)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSteps(含 null) 应 IAE"; threw = false;
        try {
            new AstFormDrawer("t", new AstDynamicForm.FieldSpec("名称",
                    AstDynamicForm.InputType.TEXT).step("不存在步")).setSteps(java.util.Arrays.asList("甲"));
        } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "step 标记不在 titles 应 IAE";

        // ---- ⑵ 回填（未知标签静默忽略） ----
        final AstFormDrawer drawer = new AstFormDrawer("编辑物料",
                new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
                new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
                        .options("生产部", "质检部"));
        Map<String, String> init = new LinkedHashMap<String, String>();
        init.put("名称", "轴承座");
        init.put("部门", "质检部");
        init.put("不存在字段", "忽略");
        drawer.setInitialValues(init);
        assert "轴承座".equals(((FormValueProvider) drawer.form.getField("名称")).getFormValue())
                : "TEXT 回填";
        assert "质检部".equals(((FormValueProvider) drawer.form.getField("部门")).getFormValue())
                : "SELECT 回填";

        final Throwable[] err = {null};
        final javax.swing.JFrame[] fh = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("FormDrawer SC");
                f.setSize(1000, 700);   // 0.6 钳制 = 600：setWidth(560) 可达
                f.setVisible(true);
                fh[0] = f;
            }});
            final javax.swing.JFrame f = fh[0];

            // ---- ⑶ 校验失败不关 + 抽屉承载断言（打开态可见） ----
            final boolean[] called = {false};
            @SuppressWarnings("unchecked") final Map<String, String>[] received = new Map[]{null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) drawer.form.getField("名称")).setFormValue("");
                drawer.show(f, new AstFormDialog.SubmitListener() {
                    public boolean onSubmit(Map<String, String> values) {
                        called[0] = true;
                        received[0] = values;
                        return true;
                    }
                });
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null && findDrawerCard(f).getWidth() > 0 && findDrawerCard(f).getHeight() > 0, 3000, "form drawer card mounted and laid out");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                assert card != null : "抽屉卡片应已挂载";
                assert card.isVisible() && card.getWidth() > 0 && card.getHeight() > 0
                        : "抽屉打开态应可见且已布局, " + card.getWidth() + "x" + card.getHeight();
                assert card.getWidth() == 480 : "默认抽屉宽应 480, got " + card.getWidth();
                AstButton ok = findPrimaryButton(card);
                assert ok != null : "应找到 PRIMARY 确定按钮";
                assert AstMessages.get("formdialog.submit").equals(ok.getText())
                        : "确定按钮默认文案 formdialog.submit（零新键）, got " + ok.getText();
                ok.doClick();                                   // 校验失败路径（名称空）
                assert !called[0] : "校验失败不应回调 onSubmit";
                assert findDrawerCard(f) != null : "校验失败不关抽屉（卡片仍在）";
                assert drawer.form.getErrors().containsKey("名称") : "错误应呈现（getErrors 含名称）";
            }});
            // ---- ⑶-b 批次A清理③ 3.3：focusLabel 行为钉——校验失败 → 首错字段获焦 ----
            // （FormDialog ⑶-b 同款：焦点先移出首错字段并确认未聚焦，再提交断内层文本组件获焦；
            //   名称仍空——⑷ 前不改值，二次提交仍失败路径）
            final javax.swing.text.JTextComponent[] nameInner = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                nameInner[0] = firstTextComponent(drawer.form.getField("名称"));
                assert nameInner[0] != null : "名称字段应含内层文本组件";
                drawer.form.getField("部门").requestFocusInWindow();   // 焦点移出首错字段
            }});
            AwaitUtil.edtAwait(() -> !nameInner[0].isFocusOwner(), 3000,
                    "⑶-b 前置：名称字段未聚焦（焦点在部门字段/别处）");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                findPrimaryButton(findDrawerCard(f)).doClick();   // 再次提交（名称仍空 → 校验失败）
            }});
            AwaitUtil.edtAwait(() -> nameInner[0].isFocusOwner(), 3000,
                    "⑶-b 校验失败首错字段应获焦（focusLabel→requestFocusInWindow→内层文本组件）");
            assert !called[0] : "⑶-b 二次失败提交仍不应回调 onSubmit";

            // ---- ⑷ 补值提交关抽屉 + listener 值正确 ----
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) drawer.form.getField("名称")).setFormValue("轴承座");
                findPrimaryButton(findDrawerCard(f)).doClick();
                assert called[0] : "补值后提交应回调 onSubmit";
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "form drawer card removed");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert received[0] != null && "轴承座".equals(received[0].get("名称"))
                        : "listener 值正确（名称）, got " + received[0];
                assert "质检部".equals(received[0].get("部门")) : "listener 值正确（部门）";
                assert findDrawerCard(f) == null : "listener 返回 true 后应关抽屉（卡片已摘除）";
            }});

            // ---- ⑸ Esc 关闭不回调（AstDrawer 既有关闭契约） ----
            final boolean[] calledEsc = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDrawer("Esc 用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) { calledEsc[0] = true; return true; }
                        });
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null && findDrawerCard(f).getWidth() > 0 && findDrawerCard(f).getHeight() > 0, 3000, "form drawer card mounted and laid out");
            // EDT 外投递按键（AstFormDialog selfCheck 同款；KeyboardManager 全局键监听分派）
            EventQueue.invokeLater(new Runnable() { public void run() {
                java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                        new java.awt.event.KeyEvent(f, java.awt.event.KeyEvent.KEY_PRESSED,
                                System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ESCAPE, '\u001b'));
            }});
            Thread.sleep(400);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            // 自适应回退：合成键事件未达（平台焦点细节）时直喂 gp 的 Esc 动作（AstDrawer 注册态）
            if (findDrawerCard(f) != null) {
                System.err.println("[AstFormDrawer] 自检降级：ESC 队列投递未达，改为直喂 GlassPane esc 动作");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    Component gp = f.getGlassPane();
                    if (gp instanceof JComponent) {
                        javax.swing.Action a = ((JComponent) gp).getActionMap().get("ast-drawer-close");
                        if (a != null) a.actionPerformed(new ActionEvent(gp, ActionEvent.ACTION_PERFORMED, ""));
                    }
                }});
                AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "form drawer card removed");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            }
            assert !calledEsc[0] : "Esc 关闭不应回调 onSubmit";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert findDrawerCard(f) == null : "Esc 后抽屉应已关闭";
            }});

            // ---- ⑹ 宽度：setWidth(560) → DrawerPanel 宽 560（1000 宽宿主钳制上限 600） ----
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDrawer("宽度用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT)).setWidth(560)
                        .show(f, noopListener());
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null && findDrawerCard(f).getWidth() > 0 && findDrawerCard(f).getHeight() > 0, 3000, "form drawer card mounted and laid out");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                assert card != null : "宽度用例卡片";
                assert card.getWidth() == 560
                        : "setWidth(560) 抽屉宽应 560, got " + card.getWidth();
                AstDrawer.close(f);                            // A3 编程式关闭收尾（弃反射路径）
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "form drawer card removed");

            // ---- ⑺ setAsync：listener 抛异常 → 恢复按钮保抽屉 ----
            final boolean[] sawLoading = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
                @SuppressWarnings("deprecation")   // ⑺ setAsync 旧外观回归：spec §4.3 弃用不删，契约保留
                public void run() {
                new AstFormDrawer("异步异常用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .setAsync(true)
                        .show(f, new AstFormDialog.SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) {
                                AstButton ok = findPrimaryButton(findDrawerCard(f));
                                sawLoading[0] = ok != null && ok.isLoading();
                                throw new IllegalStateException("boom（异步异常恢复用例）");
                            }
                        });
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null && findDrawerCard(f).getWidth() > 0 && findDrawerCard(f).getHeight() > 0, 3000, "form drawer card mounted and laid out");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                assert card != null : "异步用例卡片";
                findPrimaryButton(card).doClick();
                assert sawLoading[0] : "提交期间确定按钮应 loading";
                JComponent still = findDrawerCard(f);
                assert still != null : "listener 抛异常后应保抽屉";
                AstButton ok = findPrimaryButton(still);
                assert !ok.isLoading() && ok.isEnabled() : "异常后按钮应退出 loading 并恢复可用";
                AstDrawer.close(f);                            // A3 编程式关闭收官本用例
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "form drawer card removed");

            // ---- ⑻ 分步缩样：两步推进 + 末步提交 ----
            final boolean[] stepCalled = {false};
            @SuppressWarnings("unchecked") final Map<String, String>[] stepValues = new Map[]{null};
            final AstFormDrawer sd = new AstFormDrawer("分步用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).step("一"),
                    new AstDynamicForm.FieldSpec("工号", AstDynamicForm.InputType.TEXT).required(true).step("二"));
            sd.setSteps(java.util.Arrays.asList("一", "二"));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                sd.show(f, new AstFormDialog.SubmitListener() {
                    public boolean onSubmit(Map<String, String> values) {
                        stepCalled[0] = true;
                        stepValues[0] = values;
                        return true;
                    }
                });
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null && findDrawerCard(f).getWidth() > 0 && findDrawerCard(f).getHeight() > 0, 3000, "form drawer card mounted and laid out");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                assert card != null : "分步用例卡片";
                AstSteps sbar = findAstSteps(card);
                assert sbar != null && sbar.getStepCount() == 2 && sbar.isSimple()
                        : "分步模式应装配迷你 AstSteps（2 步）";
                assert sbar.getCurrent() == 0 : "show 后应从首步开始";
                AstButton prev = findButtonByText(card, AstMessages.get("formdialog.step.prev"));
                assert prev != null && !prev.isEnabled() : "首步「上一步」应在位且禁用";
                AstButton ok = findPrimaryButton(card);
                assert AstMessages.get("formdialog.step.next").equals(ok.getText())
                        : "非末步确定按钮应为「下一步」, got " + ok.getText();
                ok.doClick();                                  // 名称空：停留
                assert !stepCalled[0] : "首步校验失败不应回调";
                assert findAstSteps(card).getCurrent() == 0 : "校验失败应停留首步";
                assert sd.form.getErrors().containsKey("名称") : "错误行应呈现";
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) sd.form.getField("名称")).setFormValue("轴承");
                JComponent card = findDrawerCard(f);
                findPrimaryButton(card).doClick();              // 推进末步
                assert findAstSteps(card).getCurrent() == 1 : "补值后应推进末步";
                assert AstMessages.get("formdialog.submit").equals(findPrimaryButton(card).getText())
                        : "末步确定按钮应为提交文案";
                assert sd.form.getField("工号").getParent().isVisible() : "末步字段应可见";
                assert !sd.form.getField("名称").getParent().isVisible() : "首步字段应隐藏";
                findPrimaryButton(card).doClick();              // 工号空：末步全量校验失败
                assert !stepCalled[0] : "末步校验失败不应回调";
                ((FormValueProvider) sd.form.getField("工号")).setFormValue("W123456");
                findPrimaryButton(card).doClick();              // 提交
                assert stepCalled[0] : "末步提交应回调 onSubmit";
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "form drawer card removed");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert stepValues[0] != null && "轴承".equals(stepValues[0].get("名称"))
                        && "W123456".equals(stepValues[0].get("工号"))
                        : "listener 应收全部字段值（跨步）, got " + stepValues[0];
                assert findDrawerCard(f) == null : "返回 true 后应关抽屉";
            }});

            // ---- A3：AsyncSubmitListener（抽屉版）——处理中锁 + 取消按钮禁用 + fail 恢复 + 开发者锁保持 ----
            final AstDialog.Completion[] drDone = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDrawer("异步抽屉",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) { drDone[0] = done; }
                        });
                findPrimaryButton(findDrawerCard(f)).doClick();   // 触发提交（onSubmit 只在确认时回调——brief 漏此步，T5 同修）
            }});
            AwaitUtil.edtAwait(() -> drDone[0] != null && findDrawerCard(f) != null, 3000, "异步抽屉已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                AstButton ok = findPrimaryButton(card);
                assert ok.isLoading() : "抽屉处理中按钮 loading";
                ok.doClick();                                   // 处理中重复点击（loading 禁用）不应再回调
                // 取消按钮（DEFAULT）应禁用
                AstButton cancel = findButtonByText(card, AstMessages.get("messagebox.button.cancel"));
                assert cancel != null && !cancel.isEnabled() : "处理中自带取消按钮禁用";
                org.swelement.core.ElementTheme.assertContrast(
                        org.swelement.core.theme.ThemeManager.getCurrent().getTextDisabled(),
                        org.swelement.core.theme.ThemeManager.getCurrent().getFillBase(),
                        "A3 AstFormDrawer 处理中取消按钮禁用文字", 3.0f);
            }});
            final Thread drFail1 = new Thread(new Runnable() { public void run() { drDone[0].fail(); }});
            drFail1.start(); drFail1.join(2000);
            AwaitUtil.edtAwait(() -> {
                JComponent card = findDrawerCard(f);
                return card != null && !findPrimaryButton(card).isLoading();
            }, 3000, "fail 恢复");
            // 开发者锁保持：先锁 → 提交失败 → 仍锁（取消按钮仍禁用、× 仍禁用）
            final AstDialog.Completion[] drDonePrev = {drDone[0]};   // 快照：第二次回调会用新句柄覆盖 drDone[0]
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDrawer.setUserCloseEnabled(f, false);
                AstButton ok = findPrimaryButton(findDrawerCard(f));
                ok.doClick();
            }});
            AwaitUtil.edtAwait(() -> drDone[0] != drDonePrev[0], 3000, "第二次提交回调");
            final Thread drFail2 = new Thread(new Runnable() { public void run() { drDone[0].fail(); }});
            drFail2.start(); drFail2.join(2000);
            AwaitUtil.edtAwait(() -> !AstDrawer.isUserCloseEnabled(f), 3000, "开发者锁保持");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                AstButton cancel = findButtonByText(card, AstMessages.get("messagebox.button.cancel"));
                assert !cancel.isEnabled() : "开发者锁下取消按钮仍禁用";
                cancel.doClick();
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null, 3000, "开发者锁下点取消不关抽屉");
            AstDrawer.setUserCloseEnabled(f, true);
            AstDrawer.close(f);
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "代码 close 收尾");

            // ---- A3 钉：外部 close 后迟到 success 不误关同宿主新抽屉（过期结算 spec §5.3） ----
            final AstDialog.Completion[] drStale = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDrawer("迟到结算用例",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) { drStale[0] = done; }
                        });
                findPrimaryButton(findDrawerCard(f)).doClick();   // 进入处理中（句柄不结算）
            }});
            AwaitUtil.edtAwait(() -> drStale[0] != null, 3000, "迟到结算用例已回调");
            AstDrawer.close(f);                           // 外部程序关闭（程序路径越处理中锁直关）
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "外部 close 关闭处理中抽屉");
            final AstFormDrawer fdNew = new AstFormDrawer("新抽屉",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdNew.show(f, noopListener());
            }});
            AwaitUtil.edtAwait(() -> fdNew.isShowing(), 3000, "新抽屉显示");
            final Thread drStaleBg = new Thread(new Runnable() { public void run() { drStale[0].success(); }});
            drStaleBg.start(); drStaleBg.join(2000);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });   // 队列屏障：迟到结算必已派发
            assert fdNew.isShowing() : "迟到 success 不得误关新抽屉（isShowing 判属）";
            assert AstDrawer.isShowing(f) : "迟到 success 不得启动新抽屉滑出（closing 短路口径）";
            AwaitUtil.edtAwait(() -> fdNew.isShowing(), 3000, "新抽屉仍在显示");
            AstDrawer.close(f);                           // 本用例收尾
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "迟到结算用例收尾");

            // ---- A3 钉：同实例复用——处理中 close() → 同实例再 show → 旧句柄迟到 success 不串扰新会话（spec §5.3） ----
            final AstDialog.Completion[] drReuse = {null};
            final int[] reuseCancels = {0};
            final boolean[] reuseSubmitted = {false};
            final AstFormDrawer fdReuse = new AstFormDrawer("复用实例用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"));
            fdReuse.setOnCancel(new Runnable() { public void run() { reuseCancels[0]++; }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdReuse.show(f, new AstFormDialog.AsyncSubmitListener() {
                    public void onSubmit(Map<String, String> values, AstDialog.Completion done) { drReuse[0] = done; }
                });
                AstDrawer.setUserCloseEnabled(f, false);         // 会话 1 开发者锁 → 快照 false（旧快照串入新会话即可观测）
                findPrimaryButton(findDrawerCard(f)).doClick();  // 会话 1 进入处理中（句柄不结算）
            }});
            AwaitUtil.edtAwait(() -> drReuse[0] != null, 3000, "复用用例会话 1 已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { fdReuse.close(); }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "复用用例会话 1 close 关闭");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });   // 屏障：会话 1 onClosed 已回调
            assert reuseCancels[0] == 1 : "会话 1 处理中 close() 应触发 onCancel（按取消结算）, got " + reuseCancels[0];
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdReuse.show(f, new AstFormDialog.SubmitListener() {   // 会话 2：同一实例再 show（同步 listener）
                    public boolean onSubmit(Map<String, String> values) { reuseSubmitted[0] = true; return true; }
                });
            }});
            AwaitUtil.edtAwait(() -> fdReuse.isShowing(), 3000, "复用用例会话 2 显示");
            final Thread drReuseBg = new Thread(new Runnable() { public void run() { drReuse[0].success(); }});
            drReuseBg.start(); drReuseBg.join(2000);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });   // 屏障：旧句柄迟到结算必已派发
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert AstDrawer.isShowing(f) : "旧会话迟到 success 不得关闭/滑出会话 2 抽屉";
                assert fdReuse.isShowing() : "会话 2 抽屉仍在（判属）";
                assert AstDrawer.isUserCloseEnabled(f) : "旧会话锁快照（false）不得覆盖会话 2";
                JComponent card = findDrawerCard(f);
                AstButton ok = findPrimaryButton(card);
                assert ok != null && ok.isEnabled() && !ok.isLoading() : "会话 2 确定按钮未被旧结算污染";
                AstButton cancel = findButtonByText(card, AstMessages.get("messagebox.button.cancel"));
                assert cancel != null && cancel.isEnabled() : "会话 2 取消按钮未被旧快照禁用";
                ok.doClick();                                    // 会话 2 自己的提交（旧结算若置 settled 将被吞）
                assert reuseSubmitted[0] : "会话 2 提交应回调 onSubmit（未被旧会话 settled 吞掉）";
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "复用用例会话 2 提交关抽屉");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert reuseCancels[0] == 1 : "会话 2 提交成功关抽屉不应再触发 onCancel, got " + reuseCancels[0];

            // ---- A3 钉：处理中 close() → 滑出窗口内迟到 success 亦属过期（spec §5.3「代码强制关闭」；T3 已开始关闭即忽略同口径） ----
            final AstDialog.Completion[] drClosing = {null};
            final int[] closingCancels = {0};
            final AstFormDrawer fdClosing = new AstFormDrawer("滑出窗口迟到结算用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"));
            fdClosing.setOnCancel(new Runnable() { public void run() { closingCancels[0]++; }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdClosing.show(f, new AstFormDialog.AsyncSubmitListener() {
                    public void onSubmit(Map<String, String> values, AstDialog.Completion done) { drClosing[0] = done; }
                });
                findPrimaryButton(findDrawerCard(f)).doClick();  // 进入处理中
            }});
            AwaitUtil.edtAwait(() -> drClosing[0] != null, 3000, "滑出窗口用例已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdClosing.close();                               // 处理中编程式关闭 → 滑出开始（卡片仍挂载）
                assert fdClosing.isShowing() : "滑出窗口内卡片仍挂载（本钉前提）";
                drClosing[0].success();                          // 同一 EDT 事件内迟到 success（EDT 直跑结算）
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "滑出窗口用例关闭");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });   // 屏障：onClosed 已回调
            assert closingCancels[0] == 1
                    : "处理中 close() 后滑出窗口内迟到 success 应被忽略、onCancel 照常触发, got " + closingCancels[0];

            // ---- A3：实例 close()/isShowing/onCancel ----
            final boolean[] drCancelled = {false};
            final AstFormDrawer fd2 = new AstFormDrawer("onCancel 用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fd2.setOnCancel(new Runnable() { public void run() { drCancelled[0] = true; }})
                   .show(f, new AstFormDialog.SubmitListener() {
                       public boolean onSubmit(Map<String, String> values) { return true; }
                   });
            }});
            AwaitUtil.edtAwait(() -> fd2.isShowing(), 3000, "fd2 显示");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { fd2.close(); }});
            AwaitUtil.edtAwait(() -> !fd2.isShowing(), 3000, "fd2.close 关闭");
            // 屏障：摘卡与 onClosed 同一 EDT 回调顺序执行，主线程轮询可能窥见摘卡后、回调前的中间态
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert drCancelled[0] : "close() 触发 onCancel";

            // ---- A3 钉：提交成功关抽屉后 onCancel 不触发（会话 sessionSubmitted 守卫直测） ----
            final boolean[] drSuccessCancelled = {false};
            final AstFormDrawer fd3 = new AstFormDrawer("成功不触发取消用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fd3.setOnCancel(new Runnable() { public void run() { drSuccessCancelled[0] = true; }})
                   .show(f, new AstFormDialog.SubmitListener() {
                       public boolean onSubmit(Map<String, String> values) { return true; }
                   });
                findPrimaryButton(findDrawerCard(f)).doClick();   // 同步成功提交
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "成功提交关抽屉");
            // 摘卡与 onClosed 同一 EDT 回调顺序执行——卡片已可判离场即屏障后断言不触发
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert !drSuccessCancelled[0] : "提交成功关抽屉不应触发 onCancel";

            // ---- A3 钉：onCancel 会话化——成功关 → 滑出窗口内同实例再 show → 旧会话 onClosed 不误报取消 ----
            final int[] winCancels = {0};
            final AstFormDrawer fdWin = new AstFormDrawer("滑出窗口复用用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"));
            fdWin.setOnCancel(new Runnable() { public void run() { winCancels[0]++; }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fdWin.show(f, noopListener());
                findPrimaryButton(findDrawerCard(f)).doClick();  // 会话 1 同步提交成功 → 滑出开始
                fdWin.show(f, noopListener());                   // 滑出窗口内同实例再 show（顶替旧卡：旧 onClosed 同步回调）
            }});
            AwaitUtil.edtAwait(() -> fdWin.isShowing(), 3000, "滑出窗口复用用例会话 2 显示");
            assert winCancels[0] == 0 : "成功会话被顶替收口不应误报 onCancel, got " + winCancels[0];
            Thread.sleep(600);   // 反条件（断言「不发生」）须等足滑出时长（animBase 220ms）——镜像 ⑸ 存量 sleep 范式（R8）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert winCancels[0] == 0 : "滑出时长过后仍不应误报 onCancel, got " + winCancels[0];
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { fdWin.close(); }});   // 会话 2 未提交而关
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "滑出窗口复用用例收尾");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            assert winCancels[0] == 1 : "会话 2 未提交 close() 应触发 onCancel（会话化不误伤取消路）, got " + winCancels[0];

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); }});
        } catch (Throwable t) {
            err[0] = t;
        } finally {
            // 失败兜底：断言红时宿主窗口也须退场（否则 EDT 残留挂住自检 JVM）
            final javax.swing.JFrame leak = fh[0];
            if (leak != null) {
                try {
                    javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        leak.dispose();
                    }});
                } catch (Throwable ignore) { }
            }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstFormDrawer self-check OK");
    }

    // ==================== 自检辅助 ====================

    /** BFS 卡片树内定位 AstSteps。 */
    private static AstSteps findAstSteps(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstSteps) return (AstSteps) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** BFS 卡片树内定位 PRIMARY 按钮（确定；取消/上一步为 DEFAULT）。 */
    private static AstButton findPrimaryButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.PRIMARY.ordinal()) {
                return (AstButton) c;
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** BFS 卡片树内按文案找 AstButton。 */
    private static AstButton findButtonByText(Container root, String text) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && text.equals(((AstButton) c).getText())) return (AstButton) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** BFS 子树内首个文本组件（⑶-b focusLabel 行为钉：断言打到输入族内层文本组件）。 */
    private static JTextComponent firstTextComponent(Container root) {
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

    /** 自检辅助：空监听。 */
    private static AstFormDialog.SubmitListener noopListener() {
        return new AstFormDialog.SubmitListener() {
            public boolean onSubmit(Map<String, String> values) { return true; }
        };
    }
}
