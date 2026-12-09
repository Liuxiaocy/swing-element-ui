package org.swelement.composite;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstSection;
import org.swelement.ui.FormValueProvider;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 动态字段组（组合层，ProComponents {@code ProFormList} 对应）：同一份字段模板
 * 复制出 N 组可增删的子表单——联系方式多行、多道工序参数、多收货地址等
 * 「一组字段 × 未知组数」录入场景的一行级收敛。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstFormList list = new AstFormList("联系方式", new AstFormList.GroupSpec(
 *           new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT).required(true),
 *           new AstDynamicForm.FieldSpec("电话", AstDynamicForm.InputType.TEXT).regex("^1\\d{10}$")));
 *   list.addGroup();  list.addGroup();                  // 「联系方式 1」「联系方式 2」…
 *   List&lt;Map&lt;String,String&gt;&gt; values = list.getValues();   // 每组 label → 表单值串
 * </pre></p>
 *
 * <p><b>结构契约</b>（spec 批七追加 P3）：</p>
 * <ul>
 *   <li>每组 = {@link AstSection}（标题 = groupLabel + 空格 + 序号，i18n
 *       {@code formlist.group-title}「{0} {1}」）内嵌该组<b>独立</b> {@link AstDynamicForm}
 *       ——组内校验（{@link #validateGroup}/{@link AstDynamicForm#validateForm}）、
 *       错误行呈现、touched 语义全部白得；组间互不影响；</li>
 *   <li>组头部右侧「删除」按钮（i18n {@code formlist.remove}，{@link AstButton}
 *       textStyle 小号）——<b>读源裁定</b>：{@link AstSection} 无头部动作 API
 *       （全部 {@code add*} 重载委托内容列，头部列私有不可注入），故每组以
 *       {@link GroupPanel} 覆盖组合承载：AstSection 铺满 + 删除按钮按 Space token
 *       定位于头部行右端（不改基础件，见类内注释）；</li>
 *   <li>组间间距 {@link Space#LG}（区块级 token）；底部「添加」DEFAULT 按钮
 *       （i18n {@code formlist.add}「添加{0}」）与组列间距 Space.MD；</li>
 *   <li><b>FieldSpec 模板重用裁定</b>：{@link AstDynamicForm.FieldSpec} 可变
 *       （options/required/regex/defaultValue/step 均可后置改写）且被
 *       AstDynamicForm 按引用保留——直接共享同一实例会让全部组耦合于同一可变
 *       模板（模板后续被改写时已建组的行为漂移不可控）。本组件在<b>每组构建时</b>
 *       经公开 getter/setter 防御性拷贝模板（{@link #copyOf}），模板实例可安全
 *       复用、多列表共享，组间零耦合；</li>
 *   <li><b>删除确认不做（V1 直接删）</b>：业务需要确认时继承本类重写
 *       {@link #removeGroup(int)}（头部删除按钮经虚调用进入本方法，重写即可
 *       前置拦截，确认后 {@code super.removeGroup(idx)}）；</li>
 *   <li>至少零组允许（V1 min=0）：零组时组列显示轻提示行（i18n
 *       {@code formlist.empty}，textSecondary 派生 AA 对比度）——<b>裁定</b>：
 *       {@code AstEmpty} 为大插图整区空态件，表单内联占位场景过重，取轻提示行；</li>
 *   <li>组标题序号在增删后自动重排（始终 1..N 连续）。i18n V1 语义：组件构造时
 *       取值，{@code setLocale} 后需重建组件方刷新（库既定口径）。</li>
 * </ul>
 *
 * <p><b>取值/回填</b>：{@link #getValues} 按组收集模板全部字段
 * （FormValueProvider 优先，JTextComponent 兜底——与 AstFormDialog.collectValues
 * 同口径）；{@link #setValues} 先对齐组数（超出截删、不足补建，组标题随之重排）
 * 再逐组回填（未知标签静默忽略、null 值条目跳过——与
 * {@code AstFormDialog.setInitialValues} 同语义）。删除组即弃其值（无暂存）。</p>
 *
 * <p><b>V1 边界申报</b>：{@code FormValueProvider} 整体取值通道不做——值经
 * {@link #getValues} 由业务在 {@code AstFormDialog} onSubmit 内自行组装；
 * 嵌入 AstFormDialog 时本件作为普通字段组件（JComponent）添加即可。</p>
 */
public class AstFormList extends AstContainerComponent {

    // ==================== 公共类型 ====================

    /** 一组的字段模板（{@link AstDynamicForm.FieldSpec} 列表；每组构建时防御性拷贝）。 */
    public static final class GroupSpec {
        private final List<AstDynamicForm.FieldSpec> fields;

        /**
         * 创建组模板。
         *
         * @param fields 字段规格（可变参数，可为空数组 = 空白组；元素非 null）
         * @throws IllegalArgumentException fields 为 null 或含 null 元素
         */
        public GroupSpec(AstDynamicForm.FieldSpec... fields) {
            if (fields == null) throw new IllegalArgumentException("fields must not be null");
            for (AstDynamicForm.FieldSpec f : fields) {
                if (f == null) throw new IllegalArgumentException("field spec must not be null");
            }
            this.fields = new ArrayList<AstDynamicForm.FieldSpec>();
            for (AstDynamicForm.FieldSpec f : fields) this.fields.add(f);
        }

        /** 字段规格列表（防御性拷贝，构造序）。 */
        public List<AstDynamicForm.FieldSpec> fields() {
            return new ArrayList<AstDynamicForm.FieldSpec>(fields);
        }
    }

    // ==================== 状态 ====================

    /** 组标签（标题前缀，如「联系方式」）。 */
    private final String groupLabel;
    /** 字段模板（每组构建时拷贝）。 */
    private final GroupSpec template;
    /** 组面板列表（序即展示序，组标题序号 1..N 与之对应）。 */
    private final List<GroupPanel> groups = new ArrayList<GroupPanel>();
    /** 组列（组间 LG；零组时承载空态轻提示行）。 */
    private final AstColumn groupsColumn = new AstColumn(Space.LG);
    /** 空态轻提示行（零组时可见）。 */
    private final JLabel emptyHint = new JLabel();
    /** 底部「添加」按钮（DEFAULT；文案「添加{0}」）。 */
    private final AstButton addButton;

    // ==================== 构造 ====================

    /**
     * 创建动态字段组列表（初始零组，显示空态提示）。
     *
     * @param groupLabel 组标签（组标题前缀，如「联系方式」；非 null、非空）
     * @param template   字段模板（每组构建时防御性拷贝；非 null）
     * @throws IllegalArgumentException groupLabel 为 null/空串，或 template 为 null
     */
    public AstFormList(String groupLabel, GroupSpec template) {
        if (groupLabel == null || groupLabel.isEmpty()) {
            throw failConstruction("groupLabel must not be null or empty");
        }
        if (template == null) throw failConstruction("template must not be null");
        this.groupLabel = groupLabel;
        this.template = template;
        setLayout(new BorderLayout(0, theme().getSpaceMd()));   // 组列 ↔ 添加行 = md（element 档）
        emptyHint.setFont(theme().getFontSmall());
        emptyHint.setForeground(hintInk(theme()));
        groupsColumn.add(emptyHint, AstColumn.FILL_WIDTH);
        add(groupsColumn, BorderLayout.CENTER);
        addButton = new AstButton(AstMessages.getFmt("formlist.add", groupLabel),
                AstButton.Type.DEFAULT, false);
        addButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { addGroup(); }
        });
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));   // 结构性流（无间距值）
        addRow.setOpaque(false);
        addRow.add(addButton);
        add(addRow, BorderLayout.SOUTH);
        syncEmptyState();
    }

    // ==================== 组管理 ====================

    /**
     * 追加一组（组标题序号 = 当前组数 + 1；组内字段按模板拷贝构建、应用模板默认值）。
     */
    public void addGroup() {
        GroupPanel g = new GroupPanel(groups.size());
        groups.add(g);
        groupsColumn.add(g, AstColumn.FILL_WIDTH);   // 组块级：宽度吃满列
        syncEmptyState();
        revalidate();
        repaint();
    }

    /**
     * 删除指定组（后续组标题序号自动重排为 1..N 连续；被删组的输入值随之丢弃）。
     * <p><b>删除确认不做（V1 直接删）</b>：业务需要确认时继承本类重写本方法前置拦截
     * （头部「删除」按钮经虚调用进入本方法），确认后 {@code super.removeGroup(index)}。</p>
     *
     * @param index 组序（0 起）
     * @throws IllegalArgumentException index 越界
     */
    public void removeGroup(int index) {
        if (index < 0 || index >= groups.size()) {
            throw new IllegalArgumentException(
                    "group index out of range: " + index + " (count=" + groups.size() + ")");
        }
        GroupPanel g = groups.remove(index);
        groupsColumn.remove(g);
        retitleAll();          // 序号重排为 1..N 连续
        syncEmptyState();
        revalidate();
        repaint();
    }

    /** 当前组数。 */
    public int getGroupCount() { return groups.size(); }

    /**
     * 获取指定组的子表单（组内字段读写/校验入口；表单为该组独立实例）。
     *
     * @param index 组序（0 起）
     * @return 该组的 {@link AstDynamicForm}
     * @throws IllegalArgumentException index 越界
     */
    public AstDynamicForm getGroupForm(int index) {
        if (index < 0 || index >= groups.size()) {
            throw new IllegalArgumentException(
                    "group index out of range: " + index + " (count=" + groups.size() + ")");
        }
        return groups.get(index).form;
    }

    /**
     * 校验指定组（组内白得 {@link AstDynamicForm#validateForm}：必填/正则/类型规则、
     * 错误行呈现、首错语义；组间互不影响）。<b>组校验暴露口径</b>：本方法 +
     * {@link #getGroupForm(int)} 双通道——业务整组校验用本方法，字段级操作经
     * getGroupForm 下钻。
     *
     * @param index 组序（0 起）
     * @return true = 该组全部字段校验通过
     * @throws IllegalArgumentException index 越界
     */
    public boolean validateGroup(int index) {
        return getGroupForm(index).validateForm();
    }

    // ==================== 取值与回填 ====================

    /**
     * 收集全部组值（每组 label → 表单值串，模板字段构造序；FormValueProvider 优先、
     * JTextComponent 兜底——与 AstFormDialog.collectValues 同口径）。
     *
     * @return 组值列表（组序；零组为空列表；新列表可自由改写）
     */
    public List<Map<String, String>> getValues() {
        List<Map<String, String>> out = new ArrayList<Map<String, String>>(groups.size());
        for (GroupPanel g : groups) {
            Map<String, String> m = new LinkedHashMap<String, String>();
            for (AstDynamicForm.FieldSpec s : template.fields()) {
                JComponent field = g.form.getField(s.getLabel());
                if (field instanceof FormValueProvider) {
                    m.put(s.getLabel(), ((FormValueProvider) field).getFormValue());
                } else if (field instanceof JTextComponent) {
                    m.put(s.getLabel(), ((JTextComponent) field).getText());
                }
            }
            out.add(m);
        }
        return out;
    }

    /**
     * 回填组值（编辑场景）：先对齐组数（超出截删、不足补建，组标题随之重排），
     * 再逐组回填——未知标签静默忽略、null 值条目跳过（与
     * {@code AstFormDialog.setInitialValues} 同语义）。
     *
     * @param values 组值列表（非 null、不含 null 元素；元素 Map 可含未知标签）
     * @throws IllegalArgumentException values 为 null 或含 null 元素
     */
    public void setValues(List<Map<String, String>> values) {
        if (values == null) throw new IllegalArgumentException("values must not be null");
        for (Map<String, String> m : values) {
            if (m == null) throw new IllegalArgumentException("values element must not be null");
        }
        while (groups.size() > values.size()) removeGroup(groups.size() - 1);   // 超出截删（尾组先弃）
        while (groups.size() < values.size()) addGroup();                       // 不足补建（模板默认值）
        for (int i = 0; i < values.size(); i++) {
            for (Map.Entry<String, String> e : values.get(i).entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                JComponent field = groups.get(i).form.getField(e.getKey());
                if (field instanceof FormValueProvider) {
                    ((FormValueProvider) field).setFormValue(e.getValue());
                }
            }
        }
    }

    // ==================== 内部装配 ====================

    /** 空态提示常态墨：textSecondary 派生 AA 4.5（AstDynamicForm 上传摘要行同口径）。 */
    private Color hintInk(Theme t) {
        return ElementTheme.ensureContrast(t.getTextSecondary(), t.getFillBlank(), 4.5f);
    }

    /** 同步空态：零组显示轻提示行，有组隐藏。 */
    private void syncEmptyState() {
        emptyHint.setText(AstMessages.get("formlist.empty"));
        emptyHint.setVisible(groups.isEmpty());
    }

    /** 全量重排组标题（删除后序号重连续）。 */
    private void retitleAll() {
        for (int i = 0; i < groups.size(); i++) groups.get(i).applyTitle(i);
    }

    /** FieldSpec 防御性拷贝（模板重用裁定：FieldSpec 可变且被表单按引用保留，每组独立拷贝）。 */
    private static AstDynamicForm.FieldSpec copyOf(AstDynamicForm.FieldSpec s) {
        AstDynamicForm.FieldSpec c = new AstDynamicForm.FieldSpec(s.getLabel(), s.getInputType());
        if (s.isRequired()) c.required(true);
        if (s.getRegex() != null) c.regex(s.getRegex());
        if (s.getDefaultValue() != null) c.defaultValue(s.getDefaultValue());
        if (s.getStep() != null) c.step(s.getStep());
        List<String> opts = s.getOptions();
        if (!opts.isEmpty()) c.options(opts.toArray(new String[0]));
        return c;
    }

    /**
     * 组面板（装配内部件）：{@link AstSection}（标题 + 组表单）铺满 + 删除按钮
     * 定位于头部行右端。<b>覆盖组合理由</b>：AstSection 无头部动作 API（读源裁定，
     * 见类注释），按钮经 null 布局浮于 Section 头部行右侧——定位/内距全走
     * Space token，preferred 宽兜底防标题与按钮碰撞（窄容器下加宽而非遮挡）。
     */
    private final class GroupPanel extends AstContainerComponent {
        /** 该组独立子表单（模板拷贝构建；重建 Section 外壳时实例与值保留）。 */
        final AstDynamicForm form;
        /** 组外壳（标题 = 组标签 + 序号；重排时按新标题重建，表单随迁）。 */
        private AstSection section;
        /** 当前标题文案（重排比对用）。 */
        private String titleText;
        /** 头部右侧删除按钮（textStyle 小号）。 */
        private final AstButton removeButton;

        GroupPanel(int index) {
            setLayout(null);
            this.form = new AstDynamicForm();
            for (AstDynamicForm.FieldSpec s : template.fields()) this.form.addFieldSpec(copyOf(s));
            this.form.build();
            this.removeButton = new AstButton(AstMessages.get("formlist.remove"),
                    AstButton.Type.DEFAULT, false);
            this.removeButton.setTextStyle(true);
            this.removeButton.setSize(org.swelement.core.theme.SizeTier.SMALL);
            this.removeButton.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    // 点击时取实时序（此前若有增删，存储序已过期；-1 = 本组已删，静默忽略）
                    int at = groups.indexOf(GroupPanel.this);
                    if (at >= 0) removeGroup(at);
                }
            });
            applyTitle(index);
            add(removeButton);
        }

        /** 应用组标题（序号 = index + 1；文案未变时零操作，变更时重建 Section 外壳、表单单亲随迁）。 */
        void applyTitle(int index) {
            String t = AstMessages.getFmt("formlist.group-title",
                    groupLabel, String.valueOf(index + 1));   // 数值槽传字符串防千位分组（库口径）
            if (t.equals(titleText)) return;
            this.titleText = t;
            if (section != null) remove(section);
            section = new AstSection(t);
            section.add(form);
            add(section);
            remove(removeButton);
            add(removeButton);   // 保持按钮 z 序在 Section 之上（浮于头部行）
        }

        @Override public void doLayout() {
            int w = getWidth(), h = getHeight();
            section.setBounds(0, 0, w, h);
            Dimension b = removeButton.getPreferredSize();
            FontMetrics titleFm = getFontMetrics(theme().getFontSubtitle());
            int titleH = titleFm.getHeight();
            int x = w - b.width - theme().getSpaceSm();          // 右内距 sm
            int y = Math.max(0, (titleH - b.height) / 2);        // 与标题行中心线对齐
            removeButton.setBounds(x, y, b.width, b.height);
        }

        @Override public Dimension getPreferredSize() {
            Dimension s = section.getPreferredSize();
            FontMetrics fm = getFontMetrics(theme().getFontSubtitle());
            int headerMin = fm.stringWidth(titleText)
                    + theme().getSpaceMd()                       // 标题 ↔ 按钮最小间距 md
                    + removeButton.getPreferredSize().width
                    + theme().getSpaceSm();
            return new Dimension(Math.max(s.width, headerMin), s.height);
        }

        @Override public Dimension getMinimumSize() { return getPreferredSize(); }

        @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
            super.onThemeUpdated(oldTheme, newTheme);   // 基类 repaint
            revalidate();                              // 字体度量随主题变，preferred/按钮定位重算
        }

        /** 装配件：自检统一在 {@link AstFormList#selfCheck()}。 */
        @Override protected void selfCheck() { }
    }

    // ==================== 主题 ====================

    /** 主题变更：空态提示行字体/墨色随新主题刷新（构造器一次性设置的值需跟随）。 */
    @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        emptyHint.setFont(newTheme.getFontSmall());
        emptyHint.setForeground(hintInk(newTheme));
        revalidate();
    }

    // ==================== 自检（java -ea）====================

    /** 自检入口。 */
    public static void main(String[] args) {
        new AstFormList("组", new GroupSpec(
                new AstDynamicForm.FieldSpec("字段", AstDynamicForm.InputType.TEXT))).selfCheck();
    }

    /**
     * 自检主体：守卫/初始零组空态/addGroup 组标题序号与字段装配/组内独立校验/
     * removeGroup 序号重排/getValues 多组收集/setValues 回填增删组/间距 token 抽查/
     * 空态往返/i18n 锚点（zh+en）/空态提示对比度（light+dark）/渲染烟雾。
     */
    @Override protected void selfCheck() {
        // ---- ⑴ 守卫 ----
        boolean threw = false;
        try { new GroupSpec((AstDynamicForm.FieldSpec[]) null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "GroupSpec(null) 应 IAE"; threw = false;
        try { new GroupSpec(new AstDynamicForm.FieldSpec("甲", AstDynamicForm.InputType.TEXT), null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "GroupSpec(含 null 元素) 应 IAE"; threw = false;
        final GroupSpec tpl = new GroupSpec(
                new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT)
                        .required(true).defaultValue("张三"),
                new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
                        .options("生产部", "质检部").defaultValue("生产部"));
        try { new AstFormList(null, tpl); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null groupLabel 应 IAE"; threw = false;
        try { new AstFormList("", tpl); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空串 groupLabel 应 IAE"; threw = false;
        try { new AstFormList("组", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null template 应 IAE"; threw = false;
        try { new AstFormList("组", tpl).removeGroup(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空表 removeGroup(0) 应 IAE"; threw = false;
        try { new AstFormList("组", tpl).getGroupForm(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "getGroupForm(0) 空表应 IAE"; threw = false;
        try { new AstFormList("组", tpl).setValues(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setValues(null) 应 IAE"; threw = false;

        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // ---- ⑵ 初始零组空态 ----
                final AstFormList list = new AstFormList("联系方式", tpl);
                assert list.getGroupCount() == 0 : "初始零组";
                assert list.emptyHint.isVisible() : "零组应显示空态提示";
                assert AstMessages.get("formlist.empty").equals(list.emptyHint.getText())
                        : "空态文案 formlist.empty, got " + list.emptyHint.getText();

                // ---- ⑶ addGroup×3：组标题序号 1..3 + 组内字段装配 + 头部删除按钮 ----
                for (int i = 0; i < 3; i++) list.addGroup();
                assert list.getGroupCount() == 3 : "3 组, got " + list.getGroupCount();
                assert !list.emptyHint.isVisible() : "有组后空态提示应隐藏";
                String t1 = AstMessages.getFmt("formlist.group-title", "联系方式", "1");
                String t2 = AstMessages.getFmt("formlist.group-title", "联系方式", "2");
                String t3 = AstMessages.getFmt("formlist.group-title", "联系方式", "3");
                assert "联系方式 1".equals(t1) : "组标题模板 zh 锚点, got " + t1;
                for (int i = 0; i < 3; i++) {
                    JLabel title = findLabel(list.groups.get(i),AstMessages.getFmt(
                            "formlist.group-title", "联系方式", String.valueOf(i + 1)));
                    assert title != null : "组 " + i + " Section 标题应为「"
                            + AstMessages.getFmt("formlist.group-title", "联系方式", String.valueOf(i + 1)) + "」";
                    AstDynamicForm f = list.getGroupForm(i);
                    JComponent name = f.getField("姓名");
                    assert name instanceof FormValueProvider && "张三".equals(
                            ((FormValueProvider) name).getFormValue())
                            : "组 " + i + " 姓名字段应装配并应用模板默认值";
                    JComponent dept = f.getField("部门");
                    assert dept instanceof FormValueProvider && "生产部".equals(
                            ((FormValueProvider) dept).getFormValue())
                            : "组 " + i + " SELECT 字段应装配默认值";
                    AstButton del = findButton(list.groups.get(i), AstMessages.get("formlist.remove"));
                    assert del != null && del.isTextStyle() : "组 " + i + " 头部应有 textStyle 删除按钮";
                    assert del.getPreferredSize().height == theme().getControlHeight(
                            org.swelement.core.theme.SizeTier.SMALL)
                            : "删除按钮应为小号档高, got " + del.getPreferredSize().height;
                }
                // 独立实例：组间表单非同一对象
                assert list.getGroupForm(0) != list.getGroupForm(1) : "组表单应为独立实例";

                // ---- ⑷ 组内独立校验：组 2 必填清空 → 仅该组红 ----
                ((FormValueProvider) list.getGroupForm(1).getField("姓名")).setFormValue("");
                assert !list.validateGroup(1) : "组 2 姓名空应 validateGroup false";
                assert !list.getGroupForm(1).validateForm() : "组 2 全量校验应 false";
                assert list.getGroupForm(1).getErrors().containsKey("姓名") : "组 2 错误应含姓名";
                assert list.validateGroup(0) : "组 1（默认值在）应独立通过";
                assert list.validateGroup(2) : "组 3 应独立通过";

                // ---- ⑸ removeGroup(1)：序号重排 + 余组值保留 ----
                ((FormValueProvider) list.getGroupForm(2).getField("姓名")).setFormValue("李四");
                list.removeGroup(1);
                assert list.getGroupCount() == 2 : "删后 2 组, got " + list.getGroupCount();
                assert findLabel(list.groups.get(0), t1) != null : "首组标题应仍为「联系方式 1」";
                assert findLabel(list.groups.get(1), t2) != null
                        : "原组 3 应重排为「联系方式 2」（原组 2 已删）, got 标题缺失";
                assert findLabel(list.groups.get(1), t3) == null : "不应残留旧序号 3 标题";
                assert "李四".equals(((FormValueProvider) list.getGroupForm(1).getField("姓名")).getFormValue())
                        : "重排后余组值应保留";
                assert "张三".equals(((FormValueProvider) list.getGroupForm(0).getField("姓名")).getFormValue())
                        : "首组值应保留";

                // ---- ⑹ getValues 多组收集 ----
                List<Map<String, String>> got = list.getValues();
                assert got.size() == 2 : "收集 2 组, got " + got.size();
                assert "张三".equals(got.get(0).get("姓名")) && "生产部".equals(got.get(0).get("部门"))
                        : "组 1 收集值, got " + got.get(0);
                assert "李四".equals(got.get(1).get("姓名")) && "生产部".equals(got.get(1).get("部门"))
                        : "组 2 收集值, got " + got.get(1);

                // ---- ⑺ setValues 3 组：增组 + 回填（未知标签忽略/null 值跳过） ----
                List<Map<String, String>> v3 = new ArrayList<Map<String, String>>();
                Map<String, String> m0 = new LinkedHashMap<String, String>();
                m0.put("姓名", "王五"); m0.put("部门", "质检部");
                Map<String, String> m1 = new LinkedHashMap<String, String>();
                m1.put("姓名", "赵六"); m1.put("不存在字段", "忽略"); m1.put("部门", null);
                Map<String, String> m2 = new LinkedHashMap<String, String>();
                m2.put("姓名", "钱七");
                v3.add(m0); v3.add(m1); v3.add(m2);
                list.setValues(v3);
                assert list.getGroupCount() == 3 : "回填应增组至 3, got " + list.getGroupCount();
                assert "王五".equals(((FormValueProvider) list.getGroupForm(0).getField("姓名")).getFormValue())
                        && "质检部".equals(((FormValueProvider) list.getGroupForm(0).getField("部门")).getFormValue())
                        : "组 1 回填值";
                assert "赵六".equals(((FormValueProvider) list.getGroupForm(1).getField("姓名")).getFormValue())
                        && "生产部".equals(((FormValueProvider) list.getGroupForm(1).getField("部门")).getFormValue())
                        : "组 2 回填：未知标签忽略、null 值跳过（部门保持原值）";
                assert "钱七".equals(((FormValueProvider) list.getGroupForm(2).getField("姓名")).getFormValue())
                        : "组 3 回填值";

                // ---- ⑻ setValues 1 组：删组对齐 + 回填 ----
                List<Map<String, String>> v1 = new ArrayList<Map<String, String>>();
                Map<String, String> only = new LinkedHashMap<String, String>();
                only.put("姓名", "孙八");
                v1.add(only);
                list.setValues(v1);
                assert list.getGroupCount() == 1 : "回填应缩组至 1, got " + list.getGroupCount();
                assert "孙八".equals(((FormValueProvider) list.getGroupForm(0).getField("姓名")).getFormValue())
                        : "缩组后回填值";
                assert findLabel(list.groups.get(0), t1) != null : "缩组后标题重排为「联系方式 1」";

                // ---- ⑼ 间距 token 抽查：组间 LG + 组列↔添加行 md ----
                list.addGroup();
                Dimension pref = list.getPreferredSize();
                list.setSize(560, pref.height);
                list.doLayout();
                list.groupsColumn.doLayout();
                AstFormList.GroupPanel ga = list.groups.get(0);
                AstFormList.GroupPanel gb = list.groups.get(1);
                int gapLG = gb.getY() - (ga.getY() + ga.getHeight());
                assert gapLG == theme().getSpaceLg()
                        : "组间距应为 lg=" + theme().getSpaceLg() + ", got " + gapLG;
                // 根 BorderLayout vgap = md（列底↔添加行）：preferred 高度下列高=内容高
                java.awt.Rectangle colB = list.groupsColumn.getBounds();
                int gapMd = list.getComponent(1).getY() - (colB.y + colB.height);
                assert gapMd == theme().getSpaceMd()
                        : "组列↔添加行间距应为 md=" + theme().getSpaceMd() + ", got " + gapMd;
                // 删除按钮定位：右内距 sm + 纵向落在头部行区（标题行 + Section 头-内容 md 间隙内）
                ga.doLayout();   // 组面板自身 null 布局：列布局只定其 bounds，按钮定位在本层
                AstButton delBtn = findButton(ga, AstMessages.get("formlist.remove"));
                assert ga.getWidth() - (delBtn.getX() + delBtn.getWidth()) == theme().getSpaceSm()
                        : "删除按钮右内距应为 sm, got " + (ga.getWidth() - delBtn.getX() - delBtn.getWidth());
                int titleBottom = ga.getFontMetrics(theme().getFontSubtitle()).getHeight()
                        + theme().getSpaceMd();
                assert delBtn.getY() + delBtn.getHeight() <= titleBottom
                        : "删除按钮应落在头部行区, bottom=" + (delBtn.getY() + delBtn.getHeight())
                          + " > 标题行+md=" + titleBottom;

                // ---- ⑽ 空态往返 ----
                list.removeGroup(1);
                list.removeGroup(0);
                assert list.getGroupCount() == 0 && list.emptyHint.isVisible()
                        : "删光后应回到空态提示";
                list.addGroup();
                assert !list.emptyHint.isVisible() : "再添加后空态提示应隐藏";

                // ---- ⑾ i18n 锚点：zh + en 四键 ----
                assert "删除".equals(AstMessages.get("formlist.remove"))
                        : "zh formlist.remove=" + AstMessages.get("formlist.remove");
                assert "添加联系方式".equals(AstMessages.getFmt("formlist.add", "联系方式"))
                        : "zh formlist.add=" + AstMessages.getFmt("formlist.add", "联系方式");
                assert "点击添加添加第一组".equals(AstMessages.get("formlist.empty"))
                        : "zh formlist.empty=" + AstMessages.get("formlist.empty");
                assert list.addButton != null
                        && AstMessages.getFmt("formlist.add", "联系方式").equals(list.addButton.getText())
                        : "添加按钮文案";

                // ---- ⑿ 空态提示对比度（light+dark；AA 4.5）----
                String saved = ThemeManager.getCurrent().getName();
                try {
                    for (String tn : new String[]{"element-light", "element-dark"}) {
                        ThemeManager.setCurrent(tn);
                        AstFormList fl = new AstFormList("组", tpl);
                        ElementTheme.assertContrast(fl.emptyHint.getForeground(),
                                ThemeManager.getCurrent().getFillBlank(), tn + " AstFormList 空态提示墨");
                    }
                } finally {
                    ThemeManager.setCurrent(saved);
                }

                // ---- ⒀ 渲染烟雾（多组态整件离屏绘制不炸） ----
                AstFormList smoke = new AstFormList("工序", new GroupSpec(
                        new AstDynamicForm.FieldSpec("参数", AstDynamicForm.InputType.TEXT).required(true)));
                smoke.addGroup();
                smoke.setSize(480, smoke.getPreferredSize().height);
                BufferedImage img = new BufferedImage(
                        480, Math.max(1, smoke.getHeight()), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                try { smoke.paint(g2); } finally { g2.dispose(); }
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        System.out.println("AstFormList self-check OK");
    }

    // ==================== 自检辅助 ====================

    /** BFS 子树定位指定文案 JLabel（AstDrawer.selfCheck 同范式）。 */
    private static JLabel findLabel(Container root, String text) {
        if (text == null || text.isEmpty()) return null;
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof JLabel && text.equals(((JLabel) c).getText())) return (JLabel) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }

    /** BFS 子树定位指定文案 AstButton。 */
    private static AstButton findButton(Container root, String text) {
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

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：列表。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LIST;
    }
}
