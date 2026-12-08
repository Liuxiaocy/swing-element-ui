package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstInput;
import org.swelement.ui.FormValueProvider;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 描述卡（ProDescriptions 对应，批十三）——键值对 schema + 浏览↔编辑切换。聚合既有件：
 * 壳 = {@link AstCard}（头右侧 = 业务附加区 + 编辑钮）；浏览态 = {@link AstDescriptions}
 * （列数可配，默认 2）；编辑态 = {@link AstDynamicForm}（FieldSpec TEXT——必填校验、错误行
 * 呈现全量机制白得；每次进编辑以当前值新建表单，编辑中状态不污染展示值）。
 *
 * <p>用法：
 * <pre>
 *   AstDescCard card = new AstDescCard("设备档案");
 *   card.setItems(
 *           new AstDescCard.ItemSpec("设备编号").value("CNC-01").required(true),
 *           new AstDescCard.ItemSpec("负责人").value("王工"),
 *           new AstDescCard.ItemSpec("安装位置").value("T3 工位"));
 *   card.addExtra(myStatusTag);
 *   if (card.setEditing(false)) { ... }        // 保存路径：校验通过落值并切回浏览
 *   Map&lt;String, String&gt; saved = card.getValues();
 * </pre>
 *
 * <p><b>保存语义</b>：{@link #setEditing(boolean)} false = 提交——validateForm 通过 → 收值
 * 落 items、重建浏览态、触发 {@link SaveListener}、返回 true；失败 → 保持编辑态返回 false
 * （错误行机制自带呈现）。编辑钮（浏览态「编辑」/ 编辑态「保存」）与 setEditing 同路。
 *
 * <p><b>边界现状</b>（批十四 V2 清偿后）：编辑控件类型可选（editor(InputType)，默认 TEXT，
 * SELECT 配 options）；取消编辑（cancelEditing + 卡头取消钮，编辑态可见）；重复标签后写覆盖
 * （getValues 即 map 语义）；值取已提交口径（编辑中未保存的输入不落入 getValues）。
 *
 * <p><b>W17-T3 增补</b>：编辑钮开关 {@link #setEditable(boolean)}——false 隐藏卡头入口钮
 * （<b>挡的是入口钮</b>，程序 {@link #setEditing(boolean)} 态切换不受挡——两方法语义分工
 * 写死）；保存前置拦截 {@link #setOnBeforeSave(Predicate)}——表单校验通过后、落值前收
 * 待落候选值快照，返回 false 阻止保存并保持编辑态。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstDescCard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstDescCard.class);

    /** 键值条目 schema（链式）。 */
    public static final class ItemSpec {
        /** 标签（必填非空）。 */
        private final String label;
        /** 当前已提交值。 */
        private String value = "";
        /** 编辑态必填。 */
        private boolean required;
        /** 编辑控件类型（V2；默认 TEXT）。 */
        private AstDynamicForm.InputType editorType = AstDynamicForm.InputType.TEXT;
        /** SELECT 编辑选项（空 = 未设）。 */
        private java.util.List<String> editorOptions = new java.util.ArrayList<String>();

        /**
         * 构造条目。
         *
         * @param label 标签，null 或空串抛 IllegalArgumentException
         */
        public ItemSpec(String label) {
            if (label == null || label.trim().isEmpty()) {
                throw new IllegalArgumentException("label must not be null or empty");
            }
            this.label = label;
        }

        /** @return 标签 */
        public String getLabel() { return label; }
        /** @return 当前已提交值（恒非 null） */
        public String getValue() { return value; }
        /** @return 编辑态是否必填 */
        public boolean isRequired() { return required; }

        /** 设初始/已提交值（null 归一为空串，链式）。 */
        public ItemSpec value(String v) {
            this.value = v == null ? "" : v;
            return this;
        }

        /** 设编辑态必填（链式）。 */
        public ItemSpec required(boolean b) {
            this.required = b;
            return this;
        }

        /** 设编辑控件类型（V2 批十四；默认 TEXT；SELECT 需配 options，链式）。 */
        public ItemSpec editor(AstDynamicForm.InputType type) {
            this.editorType = type == null ? AstDynamicForm.InputType.TEXT : type;
            return this;
        }

        /** 设 SELECT 编辑选项（链式；仅 editor(SELECT) 生效）。 */
        public ItemSpec options(String... opts) {
            this.editorOptions.clear();
            if (opts != null) {
                for (String o : opts) {
                    if (o != null) this.editorOptions.add(o);
                }
            }
            return this;
        }

        /** @return 编辑控件类型 */
        public AstDynamicForm.InputType getEditorType() { return editorType; }

        /** @return SELECT 编辑选项（快照） */
        public java.util.List<String> getEditorOptions() {
            return new java.util.ArrayList<String>(editorOptions);
        }
    }

    /** 保存成功回调（值落定后触发，业务持久化钩子）。 */
    public interface SaveListener {
        /**
         * 保存成功。
         *
         * @param newValues label→新值（提交后全量）
         */
        void onSaved(Map<String, String> newValues);
    }

    /** 卡壳（标题/头部区由 AstCard 承担）。 */
    private final AstCard card;
    /** 浏览/编辑双态卡。 */
    private final JPanel cards = new JPanel(new CardLayout());
    /** 浏览态宿主。 */
    private final JPanel viewHost = new JPanel(new BorderLayout());
    /** 编辑态宿主（每次进编辑重建）。 */
    private final JPanel editHost = new JPanel(new BorderLayout());
    /** 条目（有序，getValues 语义源）。 */
    private final List<ItemSpec> items = new ArrayList<ItemSpec>();
    /** 浏览态列数（默认 2）。 */
    private int columns = 2;
    /** 编辑态开关。 */
    private boolean editing;
    /** 编辑钮（头右侧最末；文案双态）。 */
    private AstButton editBtn;
    /** 编辑钮开关（W17-T3；false 隐藏入口钮——挡编辑入口，不挡程序态切换）。 */
    private boolean editable = true;
    /** 保存前置拦截（W17-T3；null = 未配；false 阻止保存并保持编辑态）。 */
    private java.util.function.Predicate<Map<String, String>> onBeforeSave;
    /** 保存回调。 */
    private SaveListener onSaved;

    /** 双态卡键。 */
    private static final String CARD_VIEW = "view";
    /** 双态卡键。 */
    private static final String CARD_EDIT = "edit";

    /**
     * 构造描述卡。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     */
    public AstDescCard(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw failConstruction("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        viewHost.setOpaque(false);
        editHost.setOpaque(false);
        cards.setOpaque(false);
        cards.add(viewHost, CARD_VIEW);
        cards.add(editHost, CARD_EDIT);
        card.setContent(cards);
        ensureEditButton();
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        ((CardLayout) cards.getLayout()).show(cards, CARD_VIEW);
    }

    // ==================== schema 与浏览态 ====================

    /**
     * 声明条目（全量替换；重建浏览态；编辑态中调用先退出到浏览）。
     *
     * @param newItems 条目（≥1，元素 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstDescCard setItems(ItemSpec... newItems) {
        if (newItems == null || newItems.length == 0) {
            throw new IllegalArgumentException("items must not be empty");
        }
        for (ItemSpec it : newItems) {
            if (it == null) throw new IllegalArgumentException("item must not be null");
        }
        if (editing) {
            editing = false;
            syncEditButton();
            ((CardLayout) cards.getLayout()).show(cards, CARD_VIEW);   // 只翻 flag 不切卡=画面残留旧表单（审查 D2）
            revalidate();
            repaint();
        }
        items.clear();
        for (ItemSpec it : newItems) items.add(it);
        rebuildView();
        return this;
    }

    /** @return 条目数 */
    public int getItemCount() { return items.size(); }

    /**
     * 设浏览态列数（重建浏览态；≥1）。
     *
     * @param n 列数，&lt; 1 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstDescCard setColumns(int n) {
        if (n < 1) throw new IllegalArgumentException("columns must be >= 1, got " + n);
        if (this.columns == n) return this;
        this.columns = n;
        rebuildView();
        return this;
    }

    /** @return 浏览态列数 */
    public int getColumns() { return columns; }

    /** 重建浏览态（AstDescriptions columns 列 + 当前已提交值）。 */
    private void rebuildView() {
        viewHost.removeAll();
        AstDescriptions desc = new AstDescriptions(columns);
        for (ItemSpec it : items) {
            desc.addItem(it.getLabel(), it.getValue());
        }
        viewHost.add(desc, BorderLayout.CENTER);
        viewHost.revalidate();
        viewHost.repaint();
    }

    // ==================== 编辑态 ====================

    /**
     * 浏览↔编辑切换。
     *
     * @param b true 进编辑（以当前已提交值新建表单；恒成功返回 true）；false = 提交保存
     * @return true 成功（进入编辑 / 保存通过落值）；false 保存校验失败（保持编辑态）
     */
    public boolean setEditing(boolean b) {
        if (b) {
            if (editing) return true;
            if (items.isEmpty()) throw new IllegalArgumentException("setEditing(true) 前先 setItems");
            buildEditForm();
            editing = true;
            syncEditButton();
            ((CardLayout) cards.getLayout()).show(cards, CARD_EDIT);
            revalidate();
            repaint();
            return true;
        }
        if (!editing) return true;
        if (!commitEdit()) return false;              // 校验失败：留编辑态
        editing = false;
        syncEditButton();
        ((CardLayout) cards.getLayout()).show(cards, CARD_VIEW);
        revalidate();
        repaint();
        return true;
    }

    /** @return 是否编辑态 */
    public boolean isEditing() { return editing; }

    /** 以当前已提交值新建编辑表单（AstDynamicForm TEXT 全量机制）。 */
    private void buildEditForm() {
        editHost.removeAll();
        AstDynamicForm form = new AstDynamicForm();
        for (ItemSpec it : items) {
            AstDynamicForm.FieldSpec fs = new AstDynamicForm.FieldSpec(it.getLabel(),
                            it.getEditorType())
                    .defaultValue(it.getValue())
                    .required(it.isRequired());
            if (!it.getEditorOptions().isEmpty()) {
                fs.options(it.getEditorOptions().toArray(new String[0]));
            }
            form.addFieldSpec(fs);
        }
        form.build();
        editHost.add(form, BorderLayout.NORTH);   // 顶对齐：表单高度不拉伸
        editHost.revalidate();
        editHost.repaint();
        editHost.putClientProperty("desc-card.form", form);
    }

    /** 当前编辑表单（无编辑态 null）。 */
    private AstDynamicForm currentForm() {
        Object f = editHost.getClientProperty("desc-card.form");
        return f instanceof AstDynamicForm ? (AstDynamicForm) f : null;
    }

    /** 提交：校验 → 前置拦截 → 收值落 items → 重建浏览态 → 回调。失败返回 false（错误行
     *  自带呈现）。W17-T3：表单校验通过后、落值前过 {@link #onBeforeSave} 业务口——收待落
     *  候选值快照，false 拒（值不落、保持编辑态、onSaved 不发）；拦截器抛异常按拒处理并
     *  AstLog 留痕（fail-closed——不可疑存脏值）。W18-T6 注记：候选快照与落值两循环
     *  的编辑器类型白名单一致（FormValueProvider / AstInput），但白名单外类型（第三种
     *  编辑器）两路行为<b>分歧</b>——候选快照记 {@code ""}、落值静默跳过（该条旧值保留）。
     *  当前编辑器集合内无此类型（推测性分歧，无实害）；未来增编辑器类型须同步扩两处
     *  instanceof 判定。 */
    private boolean commitEdit() {
        AstDynamicForm form = currentForm();
        if (form == null) return true;
        if (!form.validateForm()) return false;
        java.util.function.Predicate<Map<String, String>> guard = onBeforeSave;
        if (guard != null) {
            Map<String, String> candidate = new LinkedHashMap<String, String>();
            for (ItemSpec it : items) {
                JComponent editor = form.getField(it.getLabel());
                String v = null;
                if (editor instanceof FormValueProvider) {
                    v = ((FormValueProvider) editor).getFormValue();
                } else if (editor instanceof AstInput) {
                    v = ((AstInput) editor).getText();
                }
                candidate.put(it.getLabel(), v == null ? "" : v);
            }
            boolean allow;
            try {
                allow = guard.test(candidate);
            } catch (RuntimeException e) {
                LOG.warn("onBeforeSave guard threw: " + e);
                allow = false;
            }
            if (!allow) return false;
        }
        for (ItemSpec it : items) {
            JComponent editor = form.getField(it.getLabel());
            if (editor instanceof FormValueProvider) {
                it.value(((FormValueProvider) editor).getFormValue());
            } else if (editor instanceof AstInput) {
                it.value(((AstInput) editor).getText());
            }
        }
        rebuildView();
        if (onSaved != null) {
            Map<String, String> snapshot = new LinkedHashMap<String, String>();
            for (ItemSpec it : items) snapshot.put(it.getLabel(), it.getValue());
            onSaved.onSaved(snapshot);
        }
        return true;
    }

    // ==================== 取值与头部 ====================

    /**
     * 已提交值全量（label→value，条目序；编辑中未保存输入不落）。
     *
     * @return 值 map（快照）
     */
    public Map<String, String> getValues() {
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (ItemSpec it : items) out.put(it.getLabel(), it.getValue());
        return out;
    }

    /**
     * 单条取值。
     *
     * @param label 标签
     * @return 值，未知标签返回 null
     */
    public String getValue(String label) {
        for (ItemSpec it : items) {
            if (it.getLabel().equals(label)) return it.getValue();
        }
        return null;
    }

    /**
     * 头部附加区（追加于卡头操作区末尾——构造期已置编辑/取消钮，故落在两钮右侧）。
     *
     * @param c 附加组件，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstDescCard addExtra(JComponent c) {
        if (c == null) throw new IllegalArgumentException("extra must not be null");
        card.addHeaderAction(c);
        return this;
    }

    /**
     * 设保存回调（校验通过落值后触发）。
     *
     * @param l 回调，null 清除
     */
    public void setOnSaved(SaveListener l) {
        this.onSaved = l;
    }

    /**
     * 编辑钮开关（W17-T3）：false 隐藏卡头编辑钮（浏览态「编辑」/ 编辑态「保存」双态钮
     * 整体隐藏——纯查看卡不留编辑入口），true 复显。幂等（同态重复设置不动作）。
     *
     * <p><b>与 {@link #setEditing(boolean)} 的语义分工（写死）</b>：{@code setEditable}
     * 挡的是<b>入口钮</b>（UI 通道），{@code setEditing} 管的是<b>状态</b>（浏览↔编辑切换
     * 本体）——setEditable(false) 后程序 {@code setEditing(true)} 仍可进入编辑（如业务
     * 受控的受保护卡临时放行），且编辑态中取消钮照常可见（退出通道仍在）。仅隐藏钮，
     * 不改变任何编辑/保存行为。</p>
     *
     * @param b true 显示编辑钮（默认）；false 隐藏
     */
    public void setEditable(boolean b) {
        if (this.editable == b) return;
        this.editable = b;
        syncEditButton();   // 编辑钮可见性随开关收敛（取消钮可见性仍归 editing 管）
        revalidate();
        repaint();
    }

    /**
     * 设保存前置拦截（W17-T3——保存路径的业务守门）：挂在 {@link #setEditing(boolean)}
     * false 提交路径上，<b>表单结构校验通过后、值落 items 前</b>触发，收待落候选值快照
     * （label→编辑器当前值，独立快照非后续快照复用）；返回 false 阻止本次保存——值不落、
     * 保持编辑态、{@link SaveListener} 不发（返回 false 同款语义；拒绝提示归业务自呈现，
     * 表单错误行机制不介入——业务拒非结构校验）。表单校验失败先于本拦截（业务口只收
     * 合法候选值，校验不过不进业务口）。拦截器抛异常按<b>拒绝</b>处理并 AstLog 留痕
     * （fail-closed——不可疑存脏值）。取消编辑（{@link #cancelEditing()}）不经过本拦截
     * （丢弃≠保存）。传 {@code null} 清除拦截（保存直通）。
     *
     * @param guard 拦截谓词（null = 清除）
     */
    public void setOnBeforeSave(java.util.function.Predicate<Map<String, String>> guard) {
        this.onBeforeSave = guard;
    }

    /** @return 卡标题 */
    public String getTitle() { return card.getTitle(); }

    /** 取消钮（编辑态可见；丢弃编辑回浏览）。 */
    private AstButton cancelBtn;

    /** 懒建编辑钮（textStyle；文案双态；点击 = setEditing(!editing) 同路）+ 取消钮。 */
    private void ensureEditButton() {
        editBtn = new AstButton(editButtonText(), AstButton.Type.DEFAULT, false);
        editBtn.setTextStyle(true);
        editBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setEditing(!editing);
            }
        });
        card.addHeaderAction(editBtn);
        cancelBtn = new AstButton(AstMessages.get("desc-card.cancel"), AstButton.Type.DEFAULT, false);
        cancelBtn.setTextStyle(true);
        cancelBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                cancelEditing();
            }
        });
        cancelBtn.setVisible(false);   // 浏览态隐藏
        card.addHeaderAction(cancelBtn);
    }

    /** 取消编辑（V2 批十四）：丢弃未保存输入回浏览态；非编辑态无操作。 */
    public void cancelEditing() {
        if (!editing) return;
        editing = false;
        syncEditButton();
        ((CardLayout) cards.getLayout()).show(cards, CARD_VIEW);
        revalidate();
        repaint();
    }

    /** 编辑钮文案（浏览态=编辑、编辑态=保存）。 */
    private String editButtonText() {
        return AstMessages.get(editing ? "desc-card.save" : "desc-card.edit");
    }

    /** 编辑钮文案 + 可见性（editable 管）+ 取消钮可见性（editing 管）同步。 */
    private void syncEditButton() {
        if (editBtn != null) {
            editBtn.setText(editButtonText());
            editBtn.setVisible(editable);   // W17-T3：入口钮可见性归 editable（状态归 setEditing）
        }
        if (cancelBtn != null) cancelBtn.setVisible(editing);
        if (cancelBtn != null && editing) cancelBtn.setText(AstMessages.get("desc-card.cancel"));
    }

    /** 语言切换：编辑/取消钮文案按新语言重建 + 浏览态行区重灌（批二十四 V2）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        syncEditButton();
        if (!editing) rebuildView();   // 浏览态 AstDescriptions 行按新语言重建
    }

    // ==================== 自检 ====================

    /** 自检辅助：向下找指定类的子孙。 */
    private static <T extends Component> T findDescendant(Component c, Class<T> type) {
        if (type.isInstance(c)) return type.cast(c);
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                T found = findDescendant(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 自检辅助：统计子孙中指定类实例数。 */
    private static int countDescendants(Component c, Class<? extends Component> type) {
        int n = 0;
        if (type.isInstance(c)) n++;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                n += countDescendants(child, type);
            }
        }
        return n;
    }

    /**
     * 自检（批十三 RED 先行——buildEditForm 留桩跑红后转绿）：构造/ItemSpec IAE/浏览态装配/
     * 列数重建/编辑态表单与默认值落位/保存成功路径（收值落 items+回调+切回浏览）/校验失败
     * 留编辑态/值取已提交口径/编辑钮文案双态/附加区/双主题烟雾。
     */
    protected void selfCheck() {
        runSelfCheck();
        System.out.println("AstDescCard self-check OK");
    }

    /** 自检主体。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 ItemSpec IAE ----
        threw = false;
        try { new AstDescCard(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstDescCard(null) 应 IAE";
        threw = false;
        try { new AstDescCard("  "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstDescCard(空白) 应 IAE";
        threw = false;
        try { new ItemSpec(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "ItemSpec(null) 应 IAE";
        threw = false;
        try { new ItemSpec(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "ItemSpec(空白) 应 IAE";
        ItemSpec it = new ItemSpec("设备编号").value("CNC-01").required(true);
        assert "设备编号".equals(it.getLabel()) && "CNC-01".equals(it.getValue()) && it.isRequired()
                : "ItemSpec 链式";
        assert "".equals(new ItemSpec("x").value(null).getValue()) : "value(null) 归一空串";

        // ---- ② 浏览态装配 + 取值 ----
        AstDescCard dc = new AstDescCard("设备档案");
        assert "设备档案".equals(dc.getTitle()) : "getTitle";
        assert !dc.isEditing() && dc.getColumns() == 2 && dc.getItemCount() == 0 : "默认态";
        threw = false;
        try { dc.setItems(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems() 空 IAE";
        threw = false;
        try { dc.setItems(new ItemSpec("a"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setItems 含 null IAE";
        dc.setItems(
                new ItemSpec("设备编号").value("CNC-01").required(true),
                new ItemSpec("负责人").value("王工"),
                new ItemSpec("安装位置").value("T3 工位"));
        assert dc.getItemCount() == 3 : "条目数";
        assert findDescendant(dc, AstDescriptions.class) != null : "浏览态 AstDescriptions 应在卡内";
        assert "CNC-01".equals(dc.getValue("设备编号")) && dc.getValue("不存在") == null : "getValue";
        assert dc.getValues().size() == 3 && "王工".equals(dc.getValues().get("负责人")) : "getValues";

        // ---- ③ 列数重建 + IAE ----
        threw = false;
        try { dc.setColumns(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setColumns(0) IAE";
        dc.setColumns(3);
        assert dc.getColumns() == 3 && findDescendant(dc, AstDescriptions.class) != null
                : "列数重建";

        // ---- ④ 编辑态：表单装配 + 默认值落位 + 钮文案 ----
        dc.setColumns(2);
        assert dc.setEditing(true) && dc.isEditing() : "进编辑态";
        assert findDescendant(dc, AstDynamicForm.class) != null : "编辑表单应在卡内";
        AstDynamicForm form = findDescendant(dc, AstDynamicForm.class);
        assert form != null : "表单可达";
        AstInput noInput = (AstInput) form.getField("设备编号");
        assert noInput != null && "CNC-01".equals(noInput.getText()) : "编辑默认值落位";

        // ---- ⑤ 编辑改值 → 保存成功路径（收值 + 回调 + 切回浏览）----
        noInput.setText("CNC-09");
        final Map<String, String>[] savedBox = new Map[1];
        final int[] savedCalls = {0};
        dc.setOnSaved(new SaveListener() {
            public void onSaved(Map<String, String> newValues) {
                savedCalls[0]++;
                savedBox[0] = newValues;
            }
        });
        assert dc.setEditing(false) : "保存应通过";
        assert !dc.isEditing() : "保存后回浏览态";
        assert "CNC-09".equals(dc.getValue("设备编号")) : "保存后值落 items";
        assert findDescendant(dc, AstDescriptions.class) != null : "浏览态重建";
        assert savedCalls[0] == 1 && savedBox[0] != null && "CNC-09".equals(savedBox[0].get("设备编号"))
                : "保存回调";
        dc.setOnSaved(null);

        // ---- ⑥ 校验失败留编辑态 ----
        dc.setEditing(true);
        AstInput reqInput = (AstInput) form2(dc).getField("设备编号");
        reqInput.setText("");                        // 必填清空
        assert !dc.setEditing(false) : "必填失败应返回 false";
        assert dc.isEditing() : "失败留编辑态";
        assert "CNC-09".equals(dc.getValue("设备编号")) : "失败值不落（已提交口径）";

        // ---- ⑦ 恢复并保存（错误修正后）----
        reqInput.setText("CNC-10");
        assert dc.setEditing(false) && "CNC-10".equals(dc.getValue("设备编号")) : "修正后保存";

        // ---- ⑧ 附加区 IAE + 空态编辑守卫 ----
        threw = false;
        try { dc.addExtra(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addExtra(null) IAE";
        AstDescCard empty = new AstDescCard("空");
        threw = false;
        try { empty.setEditing(true); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "无条目进编辑应 IAE";

        // ---- ⑩ V2（批十四）：编辑控件类型（SELECT/DATE 往返）+ 取消编辑 ----
        AstDescCard v2 = new AstDescCard("V2");
        v2.setItems(
                new AstDescCard.ItemSpec("类型").value("生产").editor(AstDynamicForm.InputType.SELECT)
                        .options("生产", "质检", "维修"),
                new AstDescCard.ItemSpec("日期").value("2026-03-12").editor(AstDynamicForm.InputType.DATE),
                new AstDescCard.ItemSpec("备注").value("ok"));
        assert v2.setEditing(true) : "V2 进编辑";
        AstDynamicForm v2f = v2.currentForm();
        assert v2f != null && v2f.getField("类型") instanceof org.swelement.ui.AstSelect
                : "SELECT 编辑控件应装配（options 生效）";
        assert v2f.getField("日期") instanceof org.swelement.ui.AstDatePicker
                : "DATE 编辑控件应装配";
        assert v2f.getField("备注") instanceof org.swelement.ui.AstInput
                : "默认仍是 TEXT";
        ((FormValueProvider) v2f.getField("类型")).setFormValue("质检");
        assert v2.setEditing(false) && "质检".equals(v2.getValue("类型"))
                : "SELECT 值往返落位, got " + v2.getValue("类型");
        // 取消编辑：改值不落 + 回浏览态 + 取消钮可见性随编辑态
        v2.setEditing(true);
        AstDynamicForm v2f2 = v2.currentForm();
        ((FormValueProvider) v2f2.getField("备注")).setFormValue("CHANGED");
        v2.cancelEditing();
        assert !v2.isEditing() && "ok".equals(v2.getValue("备注"))
                : "取消后值不落（丢弃编辑）";

        // ---- ⑪ W17-T3：编辑钮开关 setEditable + 保存前置拦截 setOnBeforeSave ----
        AstDescCard ed = new AstDescCard("编辑开关");
        ed.setItems(new ItemSpec("编号").value("E-01").required(true), new ItemSpec("备注").value(""));
        assert ed.editBtn.isVisible() : "默认可编辑：编辑钮可见";
        ed.setEditable(false);
        assert !ed.editBtn.isVisible() : "setEditable(false) 隐藏编辑钮（挡入口）";
        assert !ed.cancelBtn.isVisible() : "浏览态取消钮仍隐藏";
        // 语义区分钉：setEditable 挡入口钮、setEditing 管状态——程序进编辑不受挡
        assert ed.setEditing(true) && ed.isEditing()
                : "setEditable(false) 不挡程序 setEditing(true)（语义区分）";
        assert findDescendant(ed, AstDynamicForm.class) != null : "编辑表单照常装配";
        assert !ed.editBtn.isVisible() && ed.cancelBtn.isVisible()
                : "编辑态钮可见性：editable 管编辑钮、editing 管取消钮";
        assert ed.setEditing(false) : "程序保存路照常（beforeSave 未配直通）";
        assert !ed.isEditing() : "保存后回浏览态";
        ed.setEditable(true);
        assert ed.editBtn.isVisible() : "setEditable(true) 复显编辑钮";

        // setOnBeforeSave：false 阻止保存并保持编辑态（值不落、onSaved 不发）
        AstDescCard guard = new AstDescCard("保存拦截");
        guard.setItems(new ItemSpec("编号").value("G-01").required(true),
                new ItemSpec("备注").value("old"));
        guard.setOnBeforeSave(new java.util.function.Predicate<Map<String, String>>() {
            public boolean test(Map<String, String> newValues) {
                return !"DENY".equals(newValues.get("备注"));   // 备注为 DENY 时拒
            }
        });
        final int[] guardSaved = {0};
        guard.setOnSaved(new SaveListener() {
            public void onSaved(Map<String, String> newValues) { guardSaved[0]++; }
        });
        assert guard.setEditing(true) : "拦截卡进编辑";
        ((FormValueProvider) guard.currentForm().getField("备注")).setFormValue("DENY");
        assert !guard.setEditing(false) : "beforeSave false 应阻止保存（setEditing(false) 返回 false）";
        assert guard.isEditing() : "拦截后保持编辑态";
        assert "G-01".equals(guard.getValue("编号")) && "old".equals(guard.getValue("备注"))
                : "拦截后值不落（已提交口径）";
        assert guardSaved[0] == 0 : "拦截后 onSaved 不触发";
        ((FormValueProvider) guard.currentForm().getField("备注")).setFormValue("ALLOW");
        assert guard.setEditing(false) : "beforeSave true 放行保存";
        assert "ALLOW".equals(guard.getValue("备注")) && guardSaved[0] == 1
                : "放行后值落 + onSaved 触发";
        // 表单校验失败先行于 beforeSave（业务口只收合法候选值）
        assert guard.setEditing(true) : "二轮进编辑";
        ((AstInput) guard.currentForm().getField("编号")).setText("");   // 必填清空
        final int[] guardCalls = {0};
        guard.setOnBeforeSave(new java.util.function.Predicate<Map<String, String>>() {
            public boolean test(Map<String, String> newValues) { guardCalls[0]++; return true; }
        });
        assert !guard.setEditing(false) : "必填失败仍 false";
        assert guardCalls[0] == 0 : "表单校验失败不走 beforeSave（结构校验先行）";
        // 清除拦截后保存直通
        guard.setOnBeforeSave(null);
        ((AstInput) guard.currentForm().getField("编号")).setText("G-02");
        assert guard.setEditing(false) && "G-02".equals(guard.getValue("编号"))
                : "清除拦截后保存直通";

        // ---- ⑨ 双主题烟雾 ----
        String savedTheme = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstDescCard smoke = new AstDescCard("烟雾");
                smoke.setItems(new ItemSpec("a").value("1"), new ItemSpec("b").value("2"));
                smoke.setSize(320, 200);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        320, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
    }

    /** 自检辅助：取当前编辑表单（重建后的新实例）。 */
    private static AstDynamicForm form2(AstDescCard dc) {
        return dc.currentForm();
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstDescCard host = new AstDescCard("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（表单动画通道 + EDT）显式退出——库内既定口径
    }
}
