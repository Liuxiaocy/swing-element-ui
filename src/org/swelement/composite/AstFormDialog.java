package org.swelement.composite;

import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.FormValueProvider;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Window;
import java.util.LinkedHashMap;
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
 *   // 实例配置（编辑回填/异步提交场景）
 *   AstFormDialog d = new AstFormDialog("编辑", specs);
 *   d.setInitialValues(rowValues).setOkText("保存").setWidth(480).setAsync(true);
 *   d.show(frame, values -&gt; { dao.update(values); return true; });   // 提交期按钮 loading「保存中…」
 * </pre></p>
 *
 * <p><b>行为契约</b>：</p>
 * <ul>
 *   <li>确定按钮/Enter：先 {@code validateForm()}——失败<b>不关窗</b>（卡片留在 GlassPane 上，
 *       首个错误字段请求焦点，错误文案/抖动由 AstForm 既有机制呈现）；通过后收集全部字段值回调
 *       {@link SubmitListener#onSubmit}——返回 {@code true} 走 {@link AstDialog#RESULT_OK} 路径关窗，
 *       返回 {@code false} 或抛异常保窗（异常同时打印 System.err）；</li>
 *   <li>取消按钮/Esc/× ：{@code RESULT_CANCEL} 直接关，<b>不回调</b> onSubmit；</li>
 *   <li>按钮文案：确定默认 {@code formdialog.submit}（提交）、取消默认复用
 *       {@code messagebox.button.cancel}；{@link #setCancelText("")} 传空串隐藏取消按钮
 *       （AstDialog 既有语义）；</li>
 *   <li>{@link #setAsync}(true)：提交时确定按钮进入 loading（{@link AstButton} 既有公开
 *       {@code setLoading}/{@code setLoadingText}，文案 {@code formdialog.saving} 保存中…），
 *       listener 返回 true 后关窗、返回 false/抛异常恢复按钮保窗；</li>
 *   <li>线程：{@link #show} 可在任意线程调用（非 EDT 自动 invokeLater，弹层组装/挂钩全部在 EDT）。</li>
 * </ul>
 *
 * <p><b>承载实现说明</b>：弹层复用 {@link AstDialog#show(Window, String, String, String, JComponent,
 * AstDialog.ResultCallback)} 全套（GlassPane 模态/Esc/二次 show 防吞卡/淡入淡出）。AstDialog 卡片的
 * 确认通道（{@code DialogCardPanel.okAction}，按钮与 Enter 两路汇聚点）为包私有且闭死——组合层经
 * <b>单点反射</b>替换该 Runnable 挂校验闸（库内反射先例：ComponentShowcase 对 setCardAlpha 的离屏
 * 展示反射、AstForm 的 setSize(int) 档位下发反射）；AstDialog 内部结构变更或 JPMS 下
 * {@code setAccessible} 被拒（{@code InaccessibleObjectException}）会在首用即抛
 * {@code IllegalStateException}（fail-fast，自检/门禁即刻暴露），后续若开放公开确认闸可零成本换直连。</p>
 */
public class AstFormDialog {

    /** 提交监听：校验通过后收到全部字段值；返回 true 关窗，false/抛异常保窗。 */
    public interface SubmitListener {
        /**
         * 提交回调（EDT 上执行）。
         *
         * @param values 全部字段值（标签 → 表单值串，FieldSpec 构造序）
         * @return true 关窗；false 保窗（含异步场景：先返回 false，完成后自行重新提交/关闭）
         * @throws RuntimeException 异常等价返回 false（保窗，堆栈打印 System.err）
         */
        boolean onSubmit(Map<String, String> values);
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
     */
    public AstFormDialog setAsync(boolean async) {
        this.async = async;
        return this;
    }

    // ==================== 显示与提交闸 ====================

    /**
     * 显示弹窗（任意线程可调：非 EDT 自动 marshal 到 EDT；弹层组装与确认闸挂钩在 EDT 完成）。
     *
     * @param owner   宿主窗口（JFrame/JDialog 等 RootPaneContainer，非 null）
     * @param listener 提交监听（非 null）
     * @throws IllegalArgumentException owner/listener 为 null，或 owner 不是 RootPaneContainer
     */
    public void show(final Window owner, final SubmitListener listener) {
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

    /** EDT 上组装弹层：AstDialog.show 承载 → 定位卡片 → 反射挂确认闸。 */
    private void openOnEdt(final Window owner, final SubmitListener listener) {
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
        // ResultCallback 传 null：确定路径由确认闸接管（onSubmit 语义），取消路径无需转发
        AstDialog.show(owner, title,
                okText != null ? okText : AstMessages.get("formdialog.submit"),
                cancelText != null ? cancelText : AstMessages.get("messagebox.button.cancel"),
                body, null);
        final JComponent card = findDialogCard(owner);
        if (card == null) {
            throw new IllegalStateException("AstFormDialog: 未找到 AstDialog 卡片（弹层结构异常）");
        }
        hookCardConfirm(card, new GuardedConfirm() {
            final boolean[] closed = {false};   // 一次结算闸：淡出期二次点击不重复回调
            public void run(final Runnable finishOk) {
                if (closed[0]) return;
                if (!form.validateForm()) {
                    focusFirstError();
                    return;                     // 校验失败：不关窗（卡片留在 GlassPane）
                }
                boolean close = false;
                AstButton okBtn = findOkButton(card);
                try {
                    if (async && okBtn != null) {
                        okBtn.setLoadingText(AstMessages.get("formdialog.saving"));
                        okBtn.setLoading(true);
                    }
                    close = listener.onSubmit(collectValues());
                } catch (Throwable t) {
                    System.err.println("AstFormDialog: SubmitListener threw (dialog kept open)");
                    t.printStackTrace();
                } finally {
                    if (async && okBtn != null && !close) okBtn.setLoading(false);
                }
                if (close) {
                    closed[0] = true;
                    finishOk.run();             // AstDialog RESULT_OK 路径：淡出 + onClosed 摘卡
                }
            }
        });
    }

    /** 校验失败时聚焦首个错误字段（BFS 找内嵌文本组件；AstInput 等容器组件的焦点目标在内层）。 */
    private void focusFirstError() {
        Map<String, String> errors = form.getErrors();
        if (errors.isEmpty()) return;
        String firstLabel = errors.keySet().iterator().next();
        JComponent field = form.getField(firstLabel);
        if (field == null) return;
        JTextComponent text = findTextComponent(field);
        (text != null ? text : field).requestFocusInWindow();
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

    // ==================== 弹层定位与确认闸（反射单点） ====================

    /** DialogCardPanel 卡宽公式中的常量宽开销（getPreferredSize: bodyPref.width + 48 + 40）。 */
    private static final int CARD_CHROME_W = 48 + 40;

    /** 确认闸函数式形态：入参为原 okAction（校验通过且 listener 放行时调用以关窗）。 */
    private interface GuardedConfirm {
        void run(Runnable finishOk);
    }

    /**
     * 反射替换卡片的 okAction（按钮点击与 Enter 两路汇聚点）为校验闸。
     * 单点反射理由与失败语义见类注释「承载实现说明」。
     */
    private static void hookCardConfirm(JComponent card, final GuardedConfirm guard) {
        try {
            java.lang.reflect.Field f = card.getClass().getDeclaredField("okAction");
            f.setAccessible(true);
            final Runnable original = (Runnable) f.get(card);
            f.set(card, new Runnable() {
                public void run() { guard.run(original); }
            });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "AstFormDialog: AstDialog.DialogCardPanel.okAction 反射挂载失败（AstDialog 内部结构变更？）", e);
        } catch (RuntimeException e) {
            // JPMS：setAccessible 对未开放包抛 InaccessibleObjectException（RuntimeException
            // 子类，不在 ReflectiveOperationException 继承域内）——同归 ISE fail-fast 语义
            throw new IllegalStateException(
                    "AstFormDialog: AstDialog.DialogCardPanel.okAction 反射挂载失败（setAccessible 被拒——JPMS 模块封锁？）", e);
        }
    }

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
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.PRIMARY) return (AstButton) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** BFS 定位容器子树中首个文本组件（AstInput 内嵌 JTextField 才是可聚焦/文档事件源）。 */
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

    // ==================== 自检（java -ea）====================

    /** 自检入口：守卫/回填/校验失败保窗/补值提交关窗与值正确/Esc 取消不回调/宽度/非 EDT marshal/
     *  setAsync 异常恢复保窗与 loading 语义。 */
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
        try { new AstFormDialog("t").show(new javax.swing.JFrame(), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null listener";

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
            Thread.sleep(260);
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

            // ---- ⑷ 补值提交关窗 + listener 值正确 ----
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                ((FormValueProvider) dialog.form.getField("名称")).setFormValue("轴承座");
                ((FormValueProvider) dialog.form.getField("数量")).setFormValue("18");
                findOkButton(findDialogCard(f)).doClick();
                assert called[0] : "补值后提交应回调 onSubmit";
            }});
            Thread.sleep(400);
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
            Thread.sleep(260);
            // EDT 外投递按键（AstDialog selfCheck 同款：invokeAndWait 占用 EDT 时队列事件无法分发）
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new java.awt.event.KeyEvent(f, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ESCAPE, '\u001b'));
            Thread.sleep(400);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { } });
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
            Thread.sleep(260);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "宽度用例卡片";
                assert card.getPreferredSize().width == 560
                        : "setWidth(560) 卡片首选宽应 560, got " + card.getPreferredSize().width;
                clickCancelButton(card);
            }});
            Thread.sleep(400);

            // ---- ⑺ 非 EDT marshal：主线程直调 show → invokeLater 后卡片就绪 ----
            new AstFormDialog("marshal 用例", new AstDynamicForm.FieldSpec("名称",
                    AstDynamicForm.InputType.TEXT).defaultValue("x")).show(f, noopListener());
            Thread.sleep(400);     // 等待 invokeLater 落地 + 淡入
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "非 EDT 调用应经 invokeLater 完成弹层组装";
                clickCancelButton(card);
            }});
            Thread.sleep(400);

            // ---- ⑻ setAsync：listener 抛异常 → 恢复按钮保窗；返回 false 保窗；返回 true 关窗 ----
            final boolean[] sawLoading = {false};
            final boolean[] sawDisabled = {false};
            final javax.swing.JFrame ff = f;
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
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
            }});
            Thread.sleep(260);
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
            Thread.sleep(400);

            // ⑻-2 返回 false 保窗（真实产品路径：新弹窗 + listener 返回 false）
            final boolean[] calledFalse = {false};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步 false 用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .setAsync(true)
                        .show(ff, new SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) { calledFalse[0] = true; return false; }
                        });
            }});
            Thread.sleep(260);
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
            Thread.sleep(400);

            // ⑻-3 返回 true 关窗（异步链路收官：loading 中直接淡出）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步 true 用例", new AstDynamicForm.FieldSpec("名称",
                        AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .setAsync(true)
                        .show(ff, new SubmitListener() {
                            public boolean onSubmit(Map<String, String> values) { return true; }
                        });
            }});
            Thread.sleep(260);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                findOkButton(findDialogCard(ff)).doClick();
            }});
            Thread.sleep(400);
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert findDialogCard(ff) == null : "返回 true 后应关窗";
            }});

            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { f.dispose(); }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstFormDialog self-check OK");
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
            if (c instanceof AstButton && ((AstButton) c).getType() == AstButton.DEFAULT) {
                ((AstButton) c).doClick();
                return;
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
    }
}
