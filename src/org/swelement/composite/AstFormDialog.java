package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstMessageBox;
import org.swelement.ui.AstSteps;
import org.swelement.ui.FormValueProvider;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Spec 驱动弹窗表单（组合层，场景后缀 <b>Dialog</b>）：{@link AstDynamicForm.FieldSpec}
 * 列表 + {@link AstDialog} 卡片承载——表单+弹窗场景（demo 手工拼装模式 3+6）的一行级收敛。
 * 表单构建/校验/取值全权委托 {@link AstDynamicForm}（继承 {@code AstForm} 校验族：
 * Required/Regex/Type/CrossField 规则与 touched 语义白得），本类只做「校验闸 + 提交回调 + 弹层生命周期」。
 *
 * <p><b>用法</b>：
 * <pre>
 *   // 快捷门面（新增场景）
 *   AstFormDialog.show(frame, "新增物料",
 *           new AstDynamicForm.FieldSpec[]{ new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true) },
 *           values -&gt; { save(values); return true; });      // true=关窗，false/异常=保窗
 *
 *   // 实例配置（编辑回填/组件托管异步提交场景）
 *   AstFormDialog d = new AstFormDialog("编辑", specs);
 *   d.setInitialValues(rowValues).setOkText("保存").setWidth(480).setOnCancel(() -&gt; releaseEditLock());
 *   d.show(frame, new AstFormDialog.AsyncSubmitListener() {
 *       public void onSubmit(Map&lt;String, String&gt; values, AstDialog.Completion done) {
 *           saveInBackground(values, done);   // 完成后 done.success() 关窗 / done.fail(msg) 保窗恢复
 *       }});
 * </pre></p>
 *
 * <p><b>行为契约</b>：</p>
 * <ul>
 *   <li>确定按钮/Enter：先 {@code validateForm()}——失败<b>不关窗</b>（卡片留在 GlassPane 上，
 *       首个错误字段请求焦点，错误文案/抖动由 AstForm 既有机制呈现）；通过后收集全部字段值回调
 *       {@link SubmitListener#onSubmit}——返回 {@code true} 走 {@link AstDialog#RESULT_OK} 路径关窗，
 *       返回 {@code false} 或抛异常保窗（异常同时记一条 warn 日志，AstLog）；</li>
 *   <li>取消按钮/Esc/× ：{@code RESULT_CANCEL} 直接关，<b>不回调</b> onSubmit；</li>
 *   <li>按钮文案：确定默认 {@code formdialog.submit}（提交）、取消默认复用
 *       {@code messagebox.button.cancel}；{@link #setCancelText("")} 传空串隐藏取消按钮
 *       （AstDialog 既有语义）；</li>
 *   <li>{@link #setAsync}(true)（<b>已弃用</b>，A3 spec §4.3：同步监听在 EDT 上执行，
 *       loading 转不起来；行为兼容保留——新代码用 {@link AsyncSubmitListener}，组件托管
 *       loading/关闭锁/防重复）：提交时确定按钮进入 loading（{@link AstButton} 既有公开
 *       {@code setLoading}/{@code setLoadingText}，文案 {@code formdialog.saving} 保存中…），
 *       listener 返回 true 后关窗、返回 false/抛异常恢复按钮保窗；</li>
 *   <li><b>分步模式（V2-4）</b>：{@link #setSteps}(List&lt;String&gt;) 启用——{@code FieldSpec.step(标题)}
 *       标记分组（无标记归首步），底部按钮行上方出现 {@link AstSteps} 迷你指示 + 「上一步」
 *       按钮加入按钮行（首步禁用）；确定按钮非末步 =「下一步」（每步独立校验
 *       {@code validateFields}，失败停留+错误行+聚焦首错）、末步 = 提交文案（既有 onSubmit
 *       契约不变，全量校验首错落非当前步时自动跳回聚焦）。未 setSteps = 单页原样（零变化）。
 *       与 {@link org.swelement.ui.AstWizard} 的差异：FormDialog 分步 = <b>单弹窗内分组录入</b>
 *       （无每步自定义内容）；Wizard = <b>任意自定义步骤页</b>。两者互补不合并；</li>
 *   <li>线程：{@link #show} 可在任意线程调用（非 EDT 自动 invokeLater，弹层组装/挂钩全部在 EDT）。</li>
 *   <li><b>A3</b>：{@link AsyncSubmitListener} 提交（组件托管 loading/用户关闭锁/防重复确认，
 *       后台 {@code done.success()}/{@code fail()}/{@code fail(msg)} 结算）；{@link #setOnCancel}
 *       注册取消回调（未提交成功而关闭时触发：取消/Esc/×/遮罩/{@link #close}/被顶替）；
 *       {@link #close()} 编程式关闭本实例弹窗（不误关被顶替后的他人卡片）、{@link #isShowing()}
 *       查询本实例弹窗是否在显示。</li>
 * </ul>
 *
 * <p><b>承载实现说明</b>：弹层复用 {@link AstDialog#show(Window, String, String, String, JComponent,
 * AstDialog.ResultCallback, AstDialog.ConfirmHandler)} 全套（GlassPane 模态/Esc/二次 show 防吞卡/
 * 淡入淡出）。确认闸经 A3 <b>确认通道</b>（{@code ConfirmHandler}）挂入卡片——按钮与 Enter 两路在
 * {@code DialogCardPanel.confirmPressed} 汇聚后回调本类闸（EDT），分步推进/校验/提交逻辑原样承载，
 * 不再反射替换 {@code okAction}。异步提交（{@link AsyncSubmitListener}）未结算时由卡片进入处理中
 * （确定按钮 loading + 用户关闭锁 + 忽略重复确认），结算后恢复；同步 {@link SubmitListener} 契约
 * 逐字不变（含 setAsync 旧外观与异常保窗）。</p>
 */
public class AstFormDialog {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstFormDialog.class);

    /** 提交监听：校验通过后收到全部字段值；返回 true 关窗，false/抛异常保窗。 */
    public interface SubmitListener {
        /**
         * 提交回调（EDT 上执行）。
         *
         * @param values 全部字段值（标签 → 表单值串，FieldSpec 构造序）
         * @return true 关窗；false 保窗（含 setAsync 异步场景：loading 仅为按钮态——listener 内耗时
         *         操作请自起线程（同步执行会冻 EDT），完成后在 EDT 自行关窗；A3 起该场景推荐改用
         *         {@link AsyncSubmitListener}：组件托管 loading/关闭锁/防重复与结算）
         * @throws RuntimeException 异常等价返回 false（保窗，记一条 warn 日志，AstLog）
         */
        boolean onSubmit(Map<String, String> values);
    }

    /** A3：异步提交监听——组件托管 loading/关闭锁/防重复；耗时操作自起线程，完成后 done.success()/fail()。 */
    public interface AsyncSubmitListener {
        /**
         * 提交回调（EDT 上执行）。
         * @param values 全部字段值（标签 → 表单值串）
         * @param done   结算句柄：success() 关窗；fail()/fail(msg) 保窗恢复按钮（msg 弹 AstMessage.error）
         */
        void onSubmit(Map<String, String> values, AstDialog.Completion done);
    }

    // ==================== 状态 ====================

    private final String title;
    private final AstDynamicForm.FieldSpec[] specs;
    /** 构造期即构建的表单（可先取值/回填再 show；重复 show 复用同一表单实例，用户输入保留）。 */
    private final AstDynamicForm form;
    private String okText;
    private String cancelText;
    private int width;
    private boolean async;

    // ---- A3 会话态（每次 show 刷新；close()/isShowing() 判属依据） ----
    /** 取消回调（未提交成功而关闭时触发：取消/Esc/×/遮罩/close()/被顶替；null = 无）。 */
    private Runnable onCancel;
    /** 本次 show 的卡片引用（卡片卸载/被顶替后 getParent()==null 即失效判据）。 */
    private JComponent activeCard;
    /** 本次 show 的宿主窗口（close() 经 AstDialog.close(activeOwner) 按窗口定位当前卡）。 */
    private Window activeOwner;

    // ---- 分步模式状态（V2-4，批五追加；stepTitles == null = 单页模式，默认） ----
    /** 分步模式步骤标题（show 前经 setSteps 配置；null = 单页模式）。 */
    private List<String> stepTitles;
    /** 各 spec 归属步骤索引（与 specs 等长；无标记 = 0 首步；setSteps 构造期算定）。 */
    private int[] specStepIdx;
    /** 当前步骤索引（每次 show 重置 0；分步模式专用）。 */
    private int currentStep;
    /** 步骤指示条（分步模式 show 时装配；AstSteps 迷你 simple 风格）。 */
    private AstSteps stepsBar;
    /** 「上一步」按钮（分步模式 show 时插进卡片按钮行，位于确定按钮左侧）。 */
    private AstButton prevButton;
    /** 卡片确定按钮引用（分步模式随步切换文案：非末步=下一步，末步=提交）。 */
    private AstButton cardOkButton;

    // ==================== 构造与配置 ====================

    /**
     * 创建弹窗表单（构造期即按 specs 构建 {@link AstDynamicForm}；弹层在 {@link #show} 时创建）。
     *
     * @param title 弹窗标题（非 null）
     * @param specs 字段规格（可变参数；可为空数组=无字段弹窗；元素 null 由 AstDynamicForm 拒绝）
     * @throws IllegalArgumentException title 或 specs 为 null
     */
    public AstFormDialog(String title, AstDynamicForm.FieldSpec... specs) {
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
     * 未知标签静默忽略；null 值条目跳过。
     *
     * @param values 标签 → 表单值串（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException values 为 null
     */
    public AstFormDialog setInitialValues(Map<String, String> values) {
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
     * 自定义确定按钮文字（默认 {@code formdialog.submit}=提交）。
     *
     * @param t 按钮文字（非 null、非空）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null 或空串
     */
    public AstFormDialog setOkText(String t) {
        if (t == null || t.isEmpty()) throw new IllegalArgumentException("okText must not be null or empty");
        this.okText = t;
        return this;
    }

    /**
     * 自定义取消按钮文字（默认复用 {@code messagebox.button.cancel}=取消）；
     * 传空串隐藏取消按钮（AstDialog 既有语义，Esc/× 仍可取消）。
     *
     * @param t 按钮文字（null 非法；"" = 隐藏）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null
     */
    public AstFormDialog setCancelText(String t) {
        if (t == null) throw new IllegalArgumentException("cancelText must not be null (empty string hides it)");
        this.cancelText = t;
        return this;
    }

    /**
     * 设置卡片首选宽度（DialogCardPanel 卡宽口径：实际宽度 = max(480, w)，上限 720）。
     *
     * @param w 宽度像素（&gt; 0）
     * @return this（链式）
     * @throws IllegalArgumentException w ≤ 0
     */
    public AstFormDialog setWidth(int w) {
        if (w <= 0) throw new IllegalArgumentException("width must be positive: " + w);
        this.width = w;
        return this;
    }

    /**
     * 异步提交模式（默认 false）：提交时确定按钮 loading（文案 {@code formdialog.saving}），
     * listener 返回 true 后关窗恢复，false/异常恢复按钮保窗。
     *
     * @param async true 开启
     * @return this（链式）
     * @deprecated A3（spec §4.3）：SubmitListener 在 EDT 上同步执行，listener 不返回 loading
     *         就转不起来（阻塞 EDT，spec §5.5）——新代码请用
     *         {@link #show(Window, AsyncSubmitListener)}（组件托管 loading/关闭锁/防重复，
     *         后台 {@code done.success()}/{@code fail()} 结算）。行为兼容保留：存量同步契约
     *         逐字不变，自检 ⑻ 三态用例仍全量回归。
     */
    @Deprecated
    public AstFormDialog setAsync(boolean async) {
        this.async = async;
        return this;
    }

    /**
     * A3：注册取消回调——未提交成功而关闭时触发（取消按钮/Esc/×/点遮罩/{@link #close()}/被顶替；
     * 提交成功关窗不触发）。异常不外泄（单行 warn 日志，A6 口径）。
     *
     * @param r 回调（传 null 清除）
     * @return this（链式）
     */
    public AstFormDialog setOnCancel(Runnable r) { this.onCancel = r; return this; }

    /**
     * 启用<b>分步表单模式</b>（V2-4，批五追加）：单页表单按 {@code FieldSpec.step(String)}
     * 标记分组为多步向导——底部（按钮行上方）出现 {@link AstSteps} 迷你步骤指示 +
     * 按钮行加入「上一步」（首步禁用）；确定/取消文案随步切换（<b>非末步 = 「下一步」
     * {@code formdialog.step.next}，末步 = 提交文案 {@code formdialog.submit} 或自定
     * {@link #setOkText}；取消文案不变）。字段归组：{@code FieldSpec.step(title)} 标记按
     * <b>标题等值</b>匹配 titles 归位，<b>无标记（默认）归首步</b>；标记不在 titles 内
     * 构造期 IAE（fail-fast）。允许存在无字段的步骤（推进时该校验空集恒过）。
     *
     * <p><b>步进语义</b>：下一步 = 当前步字段的分组校验
     * （{@link AstDynamicForm#validateFields}——判定只看当前步标签；子集外字段的连带
     * 错误行在推进前经 clearAllErrors 净场），校验失败<b>停留 + 错误行 + 聚焦首错</b>
     * （呈现同单页模式）；末步提交 = 既有 onSubmit 契约（全量 validateForm 闸——首错落
     * 在非当前步〔回退后改值等场景〕时自动跳回该步聚焦，返回 true 关窗/false/异常保窗
     * 不变）。上一步<b>不校验</b>、数据与已过步校验态保留；Enter 键走确认闸（非末步
     * = 下一步）。每次 {@link #show} 从首步开始（表单实例复用，已输入值保留）。
     * <b>须在 show 前调用</b>（show 时装配分步 UI；show 后调用对已开卡片不生效，下次
     * show 生效）。</p>
     *
     * <p><b>与 {@link org.swelement.ui.AstWizard} 的差异</b>：FormDialog 分步 =
     * <b>单弹窗内分组录入</b>（字段级分组 + 每步独立校验，无每步自定义内容）；
     * Wizard = <b>任意自定义步骤页</b>（每步任意 JComponent 内容 + 自定义导航文案）。
     * 两者互补不合并：字段分组向导用本件，内容异构向导用 Wizard。</p>
     *
     * @param titles 步骤标题（非 null、非空、不含 null 元素；FieldSpec.step 按其等值归组）
     * @return this（链式）
     * @throws IllegalArgumentException titles 为 null/空/含 null 元素，或存在 step 标记
     *                                  不在 titles 内（消息附字段标签与标记）
     */
    public AstFormDialog setSteps(List<String> titles) {
        if (titles == null) throw new IllegalArgumentException("titles must not be null");
        if (titles.isEmpty()) throw new IllegalArgumentException("titles must not be empty");
        for (String t : titles) {
            if (t == null) throw new IllegalArgumentException("step title must not be null");
        }
        int[] idx = new int[specs.length];
        for (int i = 0; i < specs.length; i++) {
            String marker = specs[i].getStep();
            if (marker == null) { idx[i] = 0; continue; }     // 无标记归首步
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
     * 显示弹窗（同步提交：任意线程可调，非 EDT 自动 marshal 到 EDT；弹层组装与确认闸挂钩在 EDT 完成）。
     *
     * @param owner   宿主窗口（JFrame/JDialog 等 RootPaneContainer，非 null）
     * @param listener 提交监听（非 null）
     * @throws IllegalArgumentException owner/listener 为 null，或 owner 不是 RootPaneContainer
     */
    public void show(final Window owner, final SubmitListener listener) {
        showImpl(owner, listener);
    }

    /** A3：异步提交显示（组件托管 loading/关闭锁/防重复）。守卫与线程语义同同步版。 */
    public void show(final Window owner, final AsyncSubmitListener listener) {
        showImpl(owner, listener);
    }

    /** 显示公共底座：守卫（owner null → 非 RPC → listener null，同步版历史顺序）+ EDT marshal。 */
    private void showImpl(final Window owner, final Object listener) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (!(owner instanceof javax.swing.RootPaneContainer)) {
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

    /** 快捷门面：新建弹窗表单并显示（等效 {@code new AstFormDialog(title, specs).show(owner, l)}）。 */
    public static void show(Window owner, String title, AstDynamicForm.FieldSpec[] specs, SubmitListener l) {
        new AstFormDialog(title, specs).show(owner, l);
    }

    /** EDT 上组装弹层：AstDialog.show（确认通道承载）→ 定位卡片 → 分步模式装配步骤 UI。 */
    private void openOnEdt(final Window owner, final Object listener) {
        currentStep = 0;                       // 每次 show 从首步开始（表单实例/已输入值复用）
        JComponent body = form;
        if (width > 0) {
            final int bodyWidth = width - CARD_CHROME_W;
            JPanel wrap = new JPanel(new BorderLayout()) {
                @Override public Dimension getPreferredSize() {
                    Dimension d = super.getPreferredSize();
                    return new Dimension(bodyWidth, d.height);
                }
            };
            wrap.setOpaque(false);
            wrap.add(form, BorderLayout.CENTER);
            body = wrap;
        }
        if (stepTitles != null) {
            // 分步模式：body = 表单（居中）+ 步骤指示条（底部、按钮行上方，迷你 simple 风格）
            stepsBar = new AstSteps(new ArrayList<String>(stepTitles));
            stepsBar.setSimple(true);
            JPanel stepsLine = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            stepsLine.setOpaque(false);
            stepsLine.setBorder(new EmptyBorder(
                    org.swelement.core.theme.ThemeManager.getCurrent().getSpaceSm(), 0, 0, 0));
            stepsLine.add(stepsBar);
            JPanel stepped = new JPanel(new BorderLayout());
            stepped.setOpaque(false);
            stepped.add(body, BorderLayout.CENTER);
            stepped.add(stepsLine, BorderLayout.SOUTH);
            body = stepped;
        }
        // ResultCallback 只承载取消侧：RESULT_CANCEL（取消/Esc/×/遮罩/close()/被顶替——被顶替走
        // finalizeCancel 也回调 CANCEL，天然覆盖）→ onCancel；RESULT_OK（提交成功）不触发。
        // 确定侧由确认闸（confirmGateFor）经 Completion 结算接管。
        // AstDialog.show 同步消费 handler 且卡片由其创建——闸体创建时卡片尚不存在，挂卡引用经
        // 单写者槽 cardRef 传递（show 返回即回填、先于任何确认——EDT 单线程），闸内同步分支
        // 与分步装配同源（同一 card 对象），不读实例字段、不依赖字段赋值顺序。
        final JComponent[] cardRef = new JComponent[1];
        AstDialog.show(owner, title,
                stepTitles != null ? stepOkText()
                        : (okText != null ? okText : AstMessages.get("formdialog.submit")),
                cancelText != null ? cancelText : AstMessages.get("messagebox.button.cancel"),
                body, new AstDialog.ResultCallback() {
                    public void onResult(int resultCode) {
                        if (resultCode != AstDialog.RESULT_CANCEL || onCancel == null) return;
                        try {
                            onCancel.run();
                        } catch (Throwable t) {
                            // A6 同口径：单行标记附消息、不打栈，异常不外泄到弹层内部
                            LOG.warn("onCancel threw: "
                                    + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
                        }
                    }
                }, confirmGateFor(listener, cardRef));
        final JComponent card = findDialogCard(owner);
        if (card == null) {
            throw new IllegalStateException("AstFormDialog: 未找到 AstDialog 卡片（弹层结构异常）");
        }
        cardRef[0] = card;                     // 闸体挂卡引用回填（与下方分步装配/会话态同源同对象）
        activeOwner = owner;                   // A3 会话态：close()/isShowing() 判属（每次 show 刷新）
        activeCard = card;
        if (stepTitles != null) {
            // 「上一步」按钮插进卡片按钮行：确定按钮左侧（取消 | 上一步 | 下一步/提交）
            cardOkButton = findOkButton(card);
            Container footer = cardOkButton != null ? cardOkButton.getParent() : null;
            if (cardOkButton != null && footer != null) {
                prevButton = new AstButton(AstMessages.get("formdialog.step.prev"), AstButton.Type.DEFAULT, false);
                prevButton.addActionListener(new java.awt.event.ActionListener() {
                    public void actionPerformed(java.awt.event.ActionEvent e) {
                        if (currentStep > 0) applyStep(currentStep - 1);   // 回退不校验，数据保留
                    }
                });
                footer.add(prevButton, footer.getComponentZOrder(cardOkButton));
            }
            applyStep(0);
        }
    }

    /**
     * 确认闸（A3 ConfirmHandler 形态）：分步推进/校验 → 同步 {@link SubmitListener} 或异步
     * {@link AsyncSubmitListener}。所有「不关窗」出口均以 {@code done.fail()} 结算——onConfirm
     * 未结算返回会被卡片当作处理中（loading/关闭锁/防重复），校验失败与步进不得进入该态；
     * 未进处理中时 fail() 对卡片零副作用（按钮态不变）。同步路径 setAsync 的旧 loading 外观
     * 仍由本闸自理（结算不代管退出手动 loading）。
     *
     * @param listener 提交监听（SubmitListener 同步 / AsyncSubmitListener 异步，经 instanceof 分派）
     * @param cardRef  本次 show 挂卡引用的单写者槽（openOnEdt 在 show 返回后回填；闸内同步分支
     *                 定位确定按钮用——与分步装配同源同对象，不依赖 activeCard 字段赋值顺序）
     */
    private AstDialog.ConfirmHandler confirmGateFor(final Object listener, final JComponent[] cardRef) {
        return new AstDialog.ConfirmHandler() {
            public void onConfirm(final AstDialog.Completion done) {
                if (stepTitles != null) {
                    if (currentStep < stepTitles.size() - 1) {
                        // 非末步：下一步 = 当前步字段的分组校验（判定只看当前步标签）
                        List<String> labels = labelsOfStep(currentStep);
                        if (!form.validateFields(labels)) {
                            focusFirstError(labels);        // 错误行呈现同单页（validateForm 机制）
                            done.fail();                    // 保窗结算（未进处理中 → 零副作用）
                            return;                         // 校验失败：停留，不回调不关窗
                        }
                        form.clearAllErrors();             // 推进前净场（子集外连带错误行清除）
                        applyStep(currentStep + 1);
                        done.fail();                        // 推进≠关窗：同样须结算，免误进处理中
                        return;
                    }
                    // 末步：提交闸 = 既有全量 validateForm（首错落非当前步时跳回该步聚焦）
                    if (!form.validateForm()) {
                        jumpToFirstErrorStep();
                        done.fail();
                        return;                             // 校验失败：不关窗（卡片留在 GlassPane）
                    }
                } else {
                    if (!form.validateForm()) {
                        focusFirstError();
                        done.fail();
                        return;                             // 校验失败：不关窗（卡片留在 GlassPane）
                    }
                }
                if (listener instanceof AsyncSubmitListener) {
                    // A3 异步：不结算即返 → 卡片进处理中（loading/关闭锁/防重复），后台 done 结算
                    ((AsyncSubmitListener) listener).onSubmit(collectValues(), done);
                    return;
                }
                SubmitListener sync = (SubmitListener) listener;
                boolean close = false;
                AstButton okBtn = cardRef[0] != null ? findOkButton(cardRef[0]) : null;
                try {
                    if (async && okBtn != null) {
                        okBtn.setLoadingText(AstMessages.get("formdialog.saving"));
                        okBtn.setLoading(true);
                    }
                    close = sync.onSubmit(collectValues());
                } catch (Throwable t) {
                    // A6（A5 同口径）：单行标记附消息、不打栈——异常首行会被 UiVerifyTool
                    // 的疑似失败行扫描误收进 failures[]（负向自检的预期异常污染判定列表）
                    LOG.warn("SubmitListener threw (dialog kept open): "
                            + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
                } finally {
                    if (async && okBtn != null && !close) okBtn.setLoading(false);
                }
                if (close) done.success(); else done.fail();
            }
        };
    }

    // ==================== A3：编程式关闭与状态查询 ====================

    /**
     * A3：编程式关闭本实例弹窗（按取消结算：触发 onCancel；处理中也可关——过期结算由卡片忽略）。
     * 已关/被顶替（activeCard 已卸载）时无操作，不误关他人卡片。非 EDT 自动 invokeLater。
     */
    public void close() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { close(); }});
            return;
        }
        if (activeCard == null || activeCard.getParent() == null) return;   // 已关/被顶替：无操作
        AstDialog.close(activeOwner);        // 按窗口关 = 本实例的卡（activeCard 仍挂载时必是本实例）
        activeCard = null;
    }

    /** A3：本实例弹窗是否显示（EDT 上查询；卡片卸载/被顶替即 false）。 */
    public boolean isShowing() {
        return activeCard != null && activeCard.getParent() != null;
    }

    // ==================== 分步模式内部装配（V2-4） ====================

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
        if (cardOkButton != null) {
            cardOkButton.setText(stepOkText());
            cardOkButton.revalidate();
        }
        if (prevButton != null) prevButton.setEnabled(idx > 0);
    }

    /** 末步全量校验失败落点：首错标签归哪步跳回哪步（回退后改值等场景），再聚焦首错。 */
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

    /** 校验失败时聚焦首个错误字段（scope 非空 = 规格序内首个属 scope 的错误；经 focusLabel 直调
     *  字段 requestFocusInWindow——A1 输入族已转发焦点到内层文本组件）。 */
    private void focusFirstError() { focusFirstError(null); }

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

    // ==================== 弹层定位（A3 close/isShowing 判属用） ====================

    /** DialogCardPanel 卡宽公式中的常量宽开销（getPreferredSize: bodyPref.width + 48 + 40）。 */
    private static final int CARD_CHROME_W = 48 + 40;

    /** 宿主 GlassPane 子树 BFS 定位 AstDialog 卡片（PrintUtil.findPreviewPane 同范式）。 */
    private static JComponent findDialogCard(Window owner) {
        Component gp = ((javax.swing.RootPaneContainer) owner).getGlassPane();
        if (!(gp instanceof Container)) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(gp);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstDialog.DialogCardPanel) return (JComponent) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** 卡片树内找确定按钮（PRIMARY；重置/取消为 DEFAULT，DatePicker 触发器亦为 DEFAULT 不可混）。 */
    private static AstButton findOkButton(Container card) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(card);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.PRIMARY.ordinal()) return (AstButton) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    // ==================== 自检（java -ea）====================

    /** 自检入口：守卫/回填/校验失败保窗/补值提交关窗与值正确/Esc 取消不回调/宽度/非 EDT marshal/
     *  setAsync 异常恢复保窗与 loading 语义/A3（AsyncSubmitListener 托管异步、fail 恢复、onCancel
     *  五路径、close/isShowing 不误关他人）。 */
    public static void main(String[] args) { selfCheck(); }

    /** 自检主体（AstDialog.selfCheck 同款 EDT 舞步：invokeAndWait 组装 + 队列投递按键 + 退场 sleep）。 */
    static void selfCheck() {
        // ---- ⑴ 守卫 ----
        boolean threw = false;
        try { new AstFormDialog(null, new AstDynamicForm.FieldSpec("a", AstDynamicForm.InputType.TEXT)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null title"; threw = false;
        try { new AstFormDialog("t", (AstDynamicForm.FieldSpec[]) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null specs"; threw = false;
        try { new AstFormDialog("t").setOkText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null okText"; threw = false;
        try { new AstFormDialog("t").setOkText(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "empty okText"; threw = false;
        try { new AstFormDialog("t").setCancelText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null cancelText"; threw = false;
        try { new AstFormDialog("t").setWidth(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "width 0"; threw = false;
        try { new AstFormDialog("t").setInitialValues(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null initialValues"; threw = false;
        try { new AstFormDialog("t").show(null, noopListener()); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null owner"; threw = false;
        try { new AstFormDialog("t").show(new Window((java.awt.Frame) null) { }, noopListener()); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "non-RPC owner"; threw = false;
        try { new AstFormDialog("t").show(new javax.swing.JFrame(), (SubmitListener) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener"; threw = false;
        // A3：异步 show 的 null listener（显式转型消歧——同参位两个重载都收 null）
        try { new AstFormDialog("t").show(new javax.swing.JFrame(), (AstFormDialog.AsyncSubmitListener) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "A3 async show null listener";

        // ---- ⑵ 构建与 initialValues 回填（getFormValue 断言；未知标签静默忽略） ----
        final AstFormDialog dialog = new AstFormDialog("编辑物料",
                new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
                new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
                        .options("生产部", "质检部"),
                new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER));
        java.util.Map<String, String> init = new java.util.LinkedHashMap<String, String>();
        init.put("名称", "轴承座");
        init.put("部门", "质检部");
        init.put("不存在字段", "忽略");
        dialog.setInitialValues(init);
        assert "轴承座".equals(((FormValueProvider) dialog.form.getField("名称")).getFormValue())
                : "TEXT 回填, got " + ((FormValueProvider) dialog.form.getField("名称")).getFormValue();
        assert "质检部".equals(((FormValueProvider) dialog.form.getField("部门")).getFormValue())
                : "SELECT 回填";

        final Throwable[] err = {null};
        final javax.swing.JFrame[] fh = {null};
        try {
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("FormDialog SC");
                f.setSize(800, 600);
                f.setVisible(true);
                fh[0] = f;
            }});

            final javax.swing.JFrame f = fh[0];

            // ---- ⑶ 校验失败不关窗：名称清空提交 → 卡仍在 + 未回调 + 错误呈现 ----
            final boolean[] called = {false};
            final Map<String, String>[] received = new Map[]{null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) dialog.form.getField("名称")).setFormValue("");
                dialog.show(f, new SubmitListener() {
                    public boolean onSubmit(Map<String, String> values) {
                        called[0] = true;
                        received[0] = values;
                        return true;
                    }
                });
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "弹窗卡片应已挂载";
                AstButton ok = findOkButton(card);
                assert ok != null : "应找到确定按钮";
                assert AstMessages.get("formdialog.submit").equals(ok.getText())
                        : "确定按钮默认文案 formdialog.submit, got " + ok.getText();
                ok.doClick();                                   // 校验失败路径（名称空）
                assert !called[0] : "校验失败不应回调 onSubmit";
                assert findDialogCard(f) != null : "校验失败不关窗（卡片仍在 GlassPane）";
                assert dialog.form.getErrors().containsKey("名称") : "错误应呈现（getErrors 含名称）";
            }});
            // ---- ⑶-b 批次A清理③ 3.3：focusLabel 行为钉——校验失败 → 首错字段获焦 ----
            // A1 后 focusLabel 直调组件级 requestFocusInWindow（输入族容器转发内层）——断言打到
            // 内层文本组件。判别力前提：先把焦点移出首错字段（部门下拉）并确认名称未聚焦，
            // 否则 isFocusOwner 断言恒真（名称仍空——⑷ 前不改值，二次提交仍失败路径）
            final javax.swing.text.JTextComponent[] nameInner = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                nameInner[0] = firstTextComponent(dialog.form.getField("名称"));
                assert nameInner[0] != null : "名称字段应含内层文本组件";
                dialog.form.getField("部门").requestFocusInWindow();   // 焦点移出首错字段
            }});
            AwaitUtil.edtAwait(() -> !nameInner[0].isFocusOwner(), 3000,
                    "⑶-b 前置：名称字段未聚焦（焦点在部门字段/别处）");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                findOkButton(findDialogCard(f)).doClick();   // 再次提交（名称仍空 → 校验失败）
            }});
            AwaitUtil.edtAwait(() -> nameInner[0].isFocusOwner(), 3000,
                    "⑶-b 校验失败首错字段应获焦（focusLabel→requestFocusInWindow→内层文本组件）");
            assert !called[0] : "⑶-b 二次失败提交仍不应回调 onSubmit";

            // ---- ⑷ 补值提交关窗 + listener 值正确 ----
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) dialog.form.getField("名称")).setFormValue("轴承座");
                ((FormValueProvider) dialog.form.getField("数量")).setFormValue("18");
                findOkButton(findDialogCard(f)).doClick();
                assert called[0] : "补值后提交应回调 onSubmit";
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert received[0] != null && "轴承座".equals(received[0].get("名称"))
                        : "listener 值正确（名称）, got " + received[0];
                assert "质检部".equals(received[0].get("部门")) : "listener 值正确（部门）";
                assert "18".equals(received[0].get("数量")) : "listener 值正确（数量）, got " + received[0].get("数量");
                assert findDialogCard(f) == null : "listener 返回 true 后应关窗（卡片已摘除）";
            }});

            // ---- ⑸ Esc 取消不回调 ----
            final boolean[] calledEsc = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("Esc 用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) { calledEsc[0] = true; return true; }
                        });
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            // EDT 外投递按键（AstDialog selfCheck 同款：invokeAndWait 占用 EDT 时队列事件无法分发）
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new java.awt.event.KeyEvent(f, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ESCAPE, '\u001b'));
            Thread.sleep(400);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            // 自适应回退：无焦点窗口的合成 KeyEvent 在 macOS 不经 Toolkit 监听器分发
            //（Windows 正常派发），投递未生效时直喂 GlassPane 的 ESC 监听器（AstDialog 同款）
            if (findDialogCard(f) != null) {
                System.err.println("[AstFormDialog] 自检降级：ESC 系统队列投递未达（平台不向无焦点窗口分发键事件），改为直喂 GlassPane escKeyListener");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (f.getGlassPane() instanceof org.swelement.core.GlassPane) {
                        ((org.swelement.core.GlassPane) f.getGlassPane()).escKeyListenerForTest().eventDispatched(
                                new java.awt.event.KeyEvent(f, java.awt.event.KeyEvent.KEY_PRESSED,
                                        System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ESCAPE, '\u001b'));
                    }
                }});
                AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
            }
            assert !calledEsc[0] : "Esc 取消不应回调 onSubmit";
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert findDialogCard(f) == null : "Esc 后卡片应已摘除";
            }});

            // ---- ⑹ 宽度：setWidth(560) → 卡片 preferred 宽 560 ----
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("宽度用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT)).setWidth(560)
                        .show(f, noopListener());
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "宽度用例卡片";
                assert card.getPreferredSize().width == 560
                        : "setWidth(560) 卡片首选宽应 560, got " + card.getPreferredSize().width;
                clickCancelButton(card);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");

            // ---- ⑺ 非 EDT marshal：主线程直调 show → invokeLater 后卡片就绪 ----
            new AstFormDialog("marshal 用例", new AstDynamicForm.FieldSpec("名称",
                    AstDynamicForm.InputType.TEXT).defaultValue("x")).show(f, noopListener());
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted (non-EDT marshal)");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "非 EDT 调用应经 invokeLater 完成弹层组装";
                clickCancelButton(card);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");

            // ---- ⑻ setAsync：listener 抛异常 → 恢复按钮保窗；返回 false 保窗；返回 true 关窗 ----
            final boolean[] sawLoading = {false};
            final boolean[] sawDisabled = {false};
            final javax.swing.JFrame ff = f;
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
                @SuppressWarnings("deprecation")   // ⑻ setAsync 旧外观回归：spec §4.3 弃用不删，契约保留
                public void run() {
                    new AstFormDialog("异步异常用例", new AstDynamicForm.FieldSpec("名称",
                            AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                            .setAsync(true)
                            .show(ff, new SubmitListener() {
                                public boolean onSubmit(Map<String, String> values) {
                                    AstButton ok = findOkButton(findDialogCard(ff));
                                    sawLoading[0] = ok != null && ok.isLoading();
                                    sawDisabled[0] = ok != null && !ok.isEnabled();
                                    throw new IllegalStateException("boom（异步异常恢复用例）");
                                }
                            });
                }
            });
            AwaitUtil.edtAwait(() -> findDialogCard(ff) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(ff);
                assert card != null : "异步用例卡片";
                findOkButton(card).doClick();
                assert sawLoading[0] : "提交期间确定按钮应 loading";
                assert sawDisabled[0] : "loading 态按钮应禁用";
                JComponent still = findDialogCard(ff);
                assert still != null : "listener 抛异常后应保窗";
                AstButton ok = findOkButton(still);
                assert !ok.isLoading() : "listener 抛异常后应退出 loading";
                assert ok.isEnabled() : "listener 抛异常后应恢复可用";
                assert AstMessages.get("formdialog.submit").equals(ok.getText())
                        : "恢复后文案应回默认（setLoading(false) 复原）, got " + ok.getText();
                clickCancelButton(still);                      // 收官本用例
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(ff) == null, 3000, "form dialog card removed");

            // ⑻-2 返回 false 保窗（真实产品路径：新弹窗 + listener 返回 false）
            final boolean[] calledFalse = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
                @SuppressWarnings("deprecation")   // ⑻-2 setAsync 旧外观回归（同 ⑻）
                public void run() {
                    new AstFormDialog("异步 false 用例", new AstDynamicForm.FieldSpec("名称",
                            AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                            .setAsync(true)
                            .show(ff, new SubmitListener() {
                                public boolean onSubmit(Map<String, String> values) { calledFalse[0] = true; return false; }
                            });
                }
            });
            AwaitUtil.edtAwait(() -> findDialogCard(ff) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(ff);
                assert card != null : "false 用例卡片";
                findOkButton(card).doClick();
                assert calledFalse[0] : "返回 false 用例应回调";
                JComponent still = findDialogCard(ff);
                assert still != null : "listener 返回 false 应保窗";
                AstButton ok = findOkButton(still);
                assert ok.isEnabled() && !ok.isLoading() : "返回 false 后按钮应恢复且非 loading";
                clickCancelButton(still);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(ff) == null, 3000, "form dialog card removed");

            // ⑻-3 返回 true 关窗（异步链路收官：loading 中直接淡出）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
                @SuppressWarnings("deprecation")   // ⑻-3 setAsync 旧外观回归（同 ⑻）
                public void run() {
                    new AstFormDialog("异步 true 用例", new AstDynamicForm.FieldSpec("名称",
                            AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                            .setAsync(true)
                            .show(ff, new SubmitListener() {
                                public boolean onSubmit(Map<String, String> values) { return true; }
                            });
                }
            });
            AwaitUtil.edtAwait(() -> findDialogCard(ff) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                findOkButton(findDialogCard(ff)).doClick();
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(ff) == null, 3000, "form dialog card removed");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert findDialogCard(ff) == null : "返回 true 后应关窗";
            }});

            // ---- A3：AsyncSubmitListener —— 组件托管异步（loading/锁/防重复） ----
            final AstDialog.Completion[] fdDone = {null};
            final int[] fdCalls = {0};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步保存",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) {
                                fdCalls[0]++;
                                fdDone[0] = done;      // 不立即结算 → 处理中
                            }
                        });
                findOkButton(findDialogCard(f)).doClick();   // 触发提交（onSubmit 只在确认时回调——brief 漏此步）
            }});
            AwaitUtil.edtAwait(() -> fdDone[0] != null, 3000, "异步监听已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "处理中卡片仍在";
                AstButton ok = findOkButton(card);
                assert ok.isLoading() : "处理中确定按钮 loading";
                // 防重复：再点一次不重复回调（loading 态按钮禁用，点击通道被禁用闸拦截）
                ok.doClick();
                assert fdCalls[0] == 1 : "处理中重复提交不应再回调, calls=" + fdCalls[0];
                // Enter 通道（triggerConfirm）不受按钮禁用影响——直执行 InputMap 动作真触达处理中闸
                Object k = card.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                        .get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0));
                javax.swing.Action enter = k == null ? null : card.getActionMap().get(k);
                assert enter != null : "卡片 Enter 确认键位应在";
                enter.actionPerformed(new java.awt.event.ActionEvent(card,
                        java.awt.event.ActionEvent.ACTION_PERFORMED, "Enter"));
                assert fdCalls[0] == 1 : "处理中 Enter 重复确认不应再回调, calls=" + fdCalls[0];
            }});
            final Thread fdBg = new Thread(new Runnable() { public void run() { fdDone[0].success(); }});
            fdBg.start(); fdBg.join(2000);
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "后台 success 关窗");
            assert fdCalls[0] == 1 : "success 后不再回调";

            // ---- A3：fail(message) 恢复 + 开发者锁保持 + onCancel 时机 ----
            final boolean[] onCancelCalled = {false};
            final AstDialog.Completion[] fdDone2 = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步失败",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .setOnCancel(new Runnable() { public void run() { onCancelCalled[0] = true; }})
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) { fdDone2[0] = done; }
                        });
                findOkButton(findDialogCard(f)).doClick();   // 触发提交（brief 漏此步）
            }});
            AwaitUtil.edtAwait(() -> fdDone2[0] != null, 3000, "第二次异步回调");
            final Thread fdFailBg = new Thread(new Runnable() { public void run() { fdDone2[0].fail("模拟网络错误"); }});
            fdFailBg.start(); fdFailBg.join(2000);
            AwaitUtil.edtAwait(() -> {
                JComponent card = findDialogCard(f);
                return card != null && findOkButton(card) != null && !findOkButton(card).isLoading();
            }, 3000, "fail 恢复按钮");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert !onCancelCalled[0] : "失败保窗不触发 onCancel";
                assert AstDialog.isUserCloseEnabled(f) : "fail 恢复后用户关闭可用（开发者锁保持）";
                AstDialog.close(f);                          // 本用例清理（静态门面）
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "fail 用例清理");
            assert onCancelCalled[0] : "close()（按取消）触发 onCancel";

            // ---- A3：onCancel 用户取消路径（取消按钮）触发 ----
            final boolean[] onCancelBtn = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("取消回调用例", new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT))
                        .setOnCancel(new Runnable() { public void run() { onCancelBtn[0] = true; }})
                        .show(f, noopListener());
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                clickCancelButton(findDialogCard(f));
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");
            assert onCancelBtn[0] : "取消按钮关闭应触发 onCancel";

            // ---- A3：实例 close()/isShowing() 不误关他人 ----
            final boolean[] keeperCancelled = {false};
            final AstFormDialog keeper = new AstFormDialog("被顶替",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT))
                    .setOnCancel(new Runnable() { public void run() { keeperCancelled[0] = true; }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { keeper.show(f, noopListener()); }});
            AwaitUtil.edtAwait(() -> keeper.isShowing(), 3000, "keeper 显示");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstMessageBox.alert(f, "顶替");       // 二次 show 顶掉 keeper（finalizeCancel 回调 CANCEL）
            }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(f), 3000, "MessageBox 卡在");
            keeper.close();                           // 不应误关 MessageBox 的卡（keeper 卡已卸载 → 无操作）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert AstDialog.isShowing(f) : "keeper.close 不误关他人卡片";
                assert !keeper.isShowing() : "keeper 已被顶替";
                assert keeperCancelled[0] : "被顶替（finalizeCancel）也触发 onCancel";
            }});
            AstDialog.close(f);
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "keeper 用例清理");

            // ---- ⑼ V2-4 分步表单：守卫 + 分组显隐 + 步进校验 + 回退保留 + 末步提交 + 跳回首错步 ----
            // ⑼-a 守卫：null/空列表/含 null 元素/step 标记不在 titles → IAE；链式返回
            try { new AstFormDialog("t").setSteps(null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setSteps(null) 应 IAE"; threw = false;
            try { new AstFormDialog("t").setSteps(new java.util.ArrayList<String>()); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setSteps(空列表) 应 IAE"; threw = false;
            try { new AstFormDialog("t").setSteps(java.util.Arrays.asList("甲", null)); }
            catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setSteps(含 null 元素) 应 IAE"; threw = false;
            try {
                new AstFormDialog("t", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).step("不存在步")).setSteps(java.util.Arrays.asList("甲"));
            } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "step 标记不在 titles 应 IAE"; threw = false;
            AstFormDialog chained = new AstFormDialog("t");
            assert chained.setSteps(java.util.Arrays.asList("甲")) == chained
                    : "setSteps 应链式返回 this";

            // ⑼-b 三步分步（基本/扩展/确认）：备注无标记归首步（混合标记）
            final boolean[] stepCalled = { false };
            @SuppressWarnings("unchecked") final Map<String, String>[] stepValues = new Map[]{ null };
            final AstFormDialog sd = new AstFormDialog("分步用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).step("基本"),
                    new AstDynamicForm.FieldSpec("备注", AstDynamicForm.InputType.TEXT),
                    new AstDynamicForm.FieldSpec("工号", AstDynamicForm.InputType.TEXT).required(true).step("扩展"),
                    new AstDynamicForm.FieldSpec("日期", AstDynamicForm.InputType.DATE).step("确认"));
            sd.setSteps(java.util.Arrays.asList("基本", "扩展", "确认"));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                sd.show(f, new SubmitListener() {
                    public boolean onSubmit(Map<String, String> values) {
                        stepCalled[0] = true;
                        stepValues[0] = values;
                        return true;
                    }
                });
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent scard = findDialogCard(f);
                assert scard != null : "分步用例卡片";
                AstSteps sbar = findAstSteps(scard);
                assert sbar != null && sbar.getStepCount() == 3
                        : "分步模式应装配 AstSteps 指示（3 步）, got " + sbar;
                assert sbar.isSimple() : "步骤指示应为迷你（simple）风格";
                assert sbar.getCurrent() == 0 : "show 后应从首步开始";
                AstButton sPrev = findButtonByText(scard, AstMessages.get("formdialog.step.prev"));
                assert sPrev != null : "分步模式按钮行应有「上一步」";
                assert !sPrev.isEnabled() : "首步「上一步」应禁用";
                AstButton sOk = findOkButton(scard);
                assert AstMessages.get("formdialog.step.next").equals(sOk.getText())
                        : "非末步确定按钮应为「下一步」文案, got " + sOk.getText();
                assert fieldRowVisible(sd, "名称") && fieldRowVisible(sd, "备注")
                        : "首步字段（含无标记归首步的备注）应可见";
                assert !fieldRowVisible(sd, "数量") && !fieldRowVisible(sd, "日期")
                        : "非首步字段首步不可见";
                // 下一步=首步校验：名称空 → 停留 + 错误行 + 不回调
                sOk.doClick();
                assert !stepCalled[0] : "首步校验失败不应触发 onSubmit";
                assert findAstSteps(scard).getCurrent() == 0 : "校验失败应停留首步";
                assert sd.form.getErrors().containsKey("名称")
                        : "错误行应呈现（getErrors 含名称）, got " + sd.form.getErrors();
            }});
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) sd.form.getField("名称")).setFormValue("轴承");
                JComponent scard = findDialogCard(f);
                findOkButton(scard).doClick();
                assert findAstSteps(scard).getCurrent() == 1 : "补值后应推进第 2 步";
                assert fieldRowVisible(sd, "工号") : "第 2 步字段应可见";
                assert !fieldRowVisible(sd, "名称") : "第 1 步字段应隐藏";
                assert AstMessages.get("formdialog.step.next").equals(findOkButton(scard).getText())
                        : "第 2 步（非末步）仍应为「下一步」文案";
                assert findButtonByText(scard, AstMessages.get("formdialog.step.prev")).isEnabled()
                        : "非首步「上一步」应可用";
            }});
            // 上一步回退：数据保留
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent scard = findDialogCard(f);
                findButtonByText(scard, AstMessages.get("formdialog.step.prev")).doClick();
                assert findAstSteps(scard).getCurrent() == 0 : "上一步应回退首步";
                assert "轴承".equals(((FormValueProvider) sd.form.getField("名称")).getFormValue())
                        : "上一步回退数据应保留";
                assert fieldRowVisible(sd, "名称") : "回退后首步字段恢复可见";
                findOkButton(scard).doClick();
                assert findAstSteps(scard).getCurrent() == 1 : "再次推进第 2 步";
            }});
            // 第 2 步校验失败（数量空）停留；补值推进末步 → 提交文案
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent scard = findDialogCard(f);
                findOkButton(scard).doClick();
                assert findAstSteps(scard).getCurrent() == 1 : "工号空应停留第 2 步";
                assert sd.form.getErrors().containsKey("工号") : "工号错误行应呈现";
                assert !stepCalled[0] : "中途校验失败不触发 onSubmit";
                ((FormValueProvider) sd.form.getField("工号")).setFormValue("W123456");
                findOkButton(scard).doClick();
                assert findAstSteps(scard).getCurrent() == 2 : "补值后应推进末步";
                assert AstMessages.get("formdialog.submit").equals(findOkButton(scard).getText())
                        : "末步确定按钮应为提交文案, got " + findOkButton(scard).getText();
                assert fieldRowVisible(sd, "日期") : "末步字段应可见";
                findOkButton(scard).doClick();          // 末步提交
                assert stepCalled[0] : "末步提交应触发 onSubmit";
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert stepValues[0] != null && "轴承".equals(stepValues[0].get("名称"))
                        && "W123456".equals(stepValues[0].get("工号"))
                        : "listener 应收全部字段值（跨步）, got " + stepValues[0];
                assert stepValues[0].containsKey("备注") && stepValues[0].containsKey("日期")
                        : "无值字段也应在值集中（空串）";
                assert findDialogCard(f) == null : "末步返回 true 后应关窗";
            }});

            // ⑼-c 末步全量校验首错在非当前步：跳回该步 + 保窗不回调
            final boolean[] jumpCalled = { false };
            final AstFormDialog jd = new AstFormDialog("跳回用例",
                    new AstDynamicForm.FieldSpec("甲名", AstDynamicForm.InputType.TEXT).required(true).step("一"),
                    new AstDynamicForm.FieldSpec("乙量", AstDynamicForm.InputType.NUMBER).required(true).step("二"));
            jd.setSteps(java.util.Arrays.asList("一", "二"));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                jd.show(f, new SubmitListener() {
                    public boolean onSubmit(Map<String, String> values) { jumpCalled[0] = true; return true; }
                });
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent jcard = findDialogCard(f);
                ((FormValueProvider) jd.form.getField("甲名")).setFormValue("甲");
                findOkButton(jcard).doClick();                       // → 第 2 步（末步）
                assert findAstSteps(jcard).getCurrent() == 1 : "跳回用例前置：末步在位";
                ((FormValueProvider) jd.form.getField("乙量")).setFormValue("5");
                // 程序破坏首步字段（模拟回退后业务/异步改值），末步全量校验首错落首步
                ((FormValueProvider) jd.form.getField("甲名")).setFormValue("");
                findOkButton(jcard).doClick();
                assert findAstSteps(jcard).getCurrent() == 0
                        : "末步全量校验首错在首步应跳回首步, got " + findAstSteps(jcard).getCurrent();
                assert !jumpCalled[0] : "校验失败不应触发 onSubmit";
                assert findDialogCard(f) != null : "校验失败保窗";
                clickCancelButton(jcard);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");

            // ⑼-d 单页模式零变化：无 setSteps → 无步骤指示无上一步按钮
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("单页回归", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT)).show(f, noopListener());
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) != null, 3000, "form dialog card mounted");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent pcard = findDialogCard(f);
                assert pcard != null : "单页回归卡片";
                assert findAstSteps(pcard) == null : "未 setSteps 不应出现步骤指示";
                assert findButtonByText(pcard, AstMessages.get("formdialog.step.prev")) == null
                        : "未 setSteps 不应出现「上一步」按钮";
                assert AstMessages.get("formdialog.submit").equals(findOkButton(pcard).getText())
                        : "单页确定按钮仍为提交文案";
                clickCancelButton(pcard);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "form dialog card removed");

            // ⑼-e i18n：formdialog.step.prev/next zh+en 锚点
            assert "上一步".equals(AstMessages.get("formdialog.step.prev"))
                    : "zh formdialog.step.prev=" + AstMessages.get("formdialog.step.prev");
            assert "下一步".equals(AstMessages.get("formdialog.step.next"))
                    : "zh formdialog.step.next=" + AstMessages.get("formdialog.step.next");
            // i18n 锚点：切换 + 断言在 EDT 上（线程契约 §6.2）——宿主窗口开着，主线程切换会被投递。
            try {
                javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    AstMessages.setLocale(java.util.Locale.ENGLISH);
                    try {
                        assert "Previous".equals(AstMessages.get("formdialog.step.prev"))
                                : "en formdialog.step.prev=" + AstMessages.get("formdialog.step.prev");
                        assert "Next".equals(AstMessages.get("formdialog.step.next"))
                                : "en formdialog.step.next=" + AstMessages.get("formdialog.step.next");
                    } finally {
                        AstMessages.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
                    }
                }});
            } catch (java.lang.reflect.InvocationTargetException | InterruptedException e) {
                throw new RuntimeException(e);
            }

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); }});
        } catch (Throwable t) {
            err[0] = t;
        } finally {
            // 失败兜底：断言红时宿主窗口也须退场（否则 EDT 残留挂住自检 JVM，掩盖失败输出）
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

        System.out.println("AstFormDialog self-check OK");
    }

    /** BFS 卡片树内定位 AstSteps（分步指示条）。 */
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

    /** 字段行可见性探针（getField 输入组件上行到 FormField 行；自检专用）。 */
    private static boolean fieldRowVisible(AstFormDialog d, String label) {
        JComponent field = d.form.getField(label);
        return field != null && field.getParent() != null && field.getParent().isVisible();
    }

    /** 自检辅助：空监听。 */
    private static SubmitListener noopListener() {
        return new SubmitListener() {
            public boolean onSubmit(Map<String, String> values) { return true; }
        };
    }

    /** 自检辅助：点击卡片取消按钮（DEFAULT 按钮，位于页脚）。 */
    private static void clickCancelButton(JComponent card) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(card);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.Type.DEFAULT.ordinal()) {
                ((AstButton) c).doClick();
                return;
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
    }
}
