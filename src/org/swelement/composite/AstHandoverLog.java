package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstTag;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 交接班日志（新场景，批十八）——班次交接面板，两段式：① 待办移交（跨班次核心：未完成项
 * checkbox 行，完成即勾选锁定禁用（AstCheckbox 禁用态自绘灰字）；同一待办滚入第 N 班加「第 N 班」WARNING 警示）；② 交接记录
 * （交班→接班信息行 + 确认流转：待确认→已确认落确认人）。聚合：壳 = {@link AstCard}、
 * 勾选 = {@link AstCheckbox}、标签 = {@link AstTag}、空态 = {@link AstEmpty}。
 *
 * <p><b>合法流转仅两条</b>：todo 未完成→完成（{@link #completeTodo}，勾选框同路）；
 * entry 待确认→已确认（{@link #confirm}）。其余返回 false、不回调、不变更。
 *
 * <p>用法：
 * <pre>
 *   AstHandoverLog log = new AstHandoverLog("一号产线 交接班");
 *   log.setTodos(
 *           new AstHandoverLog.TodoItem("T3 设备点检未完成").carried(2),   // 第 2 班警示
 *           new AstHandoverLog.TodoItem("补录 WO-2210 报工"));
 *   log.setEntries(
 *           new AstHandoverLog.HandoverEntry("早班 A").toShift("中班 B")
 *                   .from("张三").to("李四").time("14:00").note("3# 机换刀后需首件检"));
 *   log.setOnConfirmed(new AstHandoverLog.ConfirmListener() {
 *       public void onConfirmed(HandoverEntry e, String by) { dao.save(e); }
 *   });
 *   log.confirm(entry, "李四");   // 待确认→已确认
 * </pre>
 *
 * <p><b>边界申报（V1）</b>：无内建新建交接表单（业务写入 setEntries/setTodos）；待办滚班
 * 由业务改 carried 后重灌（组件展示警示不改数据）；无分页（纵向滚动）。
 *
 * <p><b>W17-T6 增补</b>：班次级当前用户 {@link #setCurrentUser}——卡头标签反映 +
 * <b>新入列</b> entry 的交班人缺省源（entry 级 {@link HandoverEntry#from(String)}/
 * {@link HandoverEntry#to(String)} 链式字段既有保留；缺省只填 {@code from} 为 null 的新
 * entry，显式 {@code from(...)} 优先，既有 entry 不追溯改写）；待办增量口
 * {@link #addTodo}（{@link #setTodos} 全量替换外——尾部追加 + 行区重建，守卫同口径）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstHandoverLog extends AstContainerComponent {

    /** 待办项（跨班次移交单元）。 */
    public static final class TodoItem {
        /** 待办文本（必填）。 */
        private final String text;
        /** 连续班次数（默认 1）。 */
        private int carried = 1;
        /** 完成态。 */
        private boolean done;

        /**
         * 构造待办。
         *
         * @param text 文本，null 或空串抛 IllegalArgumentException
         */
        public TodoItem(String text) {
            if (text == null || text.trim().isEmpty()) {
                throw new IllegalArgumentException("todo text must not be null or empty");
            }
            this.text = text;
        }

        /** @return 文本 */
        public String getText() { return text; }
        /** @return 连续班次数 */
        public int getCarried() { return carried; }
        /** @return 是否已完成 */
        public boolean isDone() { return done; }

        /** 设连续班次数（链式；&lt;1 归一 1）。 */
        public TodoItem carried(int shifts) {
            this.carried = Math.max(1, shifts);
            return this;
        }
    }

    /** 交接记录。 */
    public static final class HandoverEntry {
        /** 交班班次（必填）。 */
        private final String fromShift;
        /** 接班班次（可空）。 */
        private String toShift;
        /** 交班人（可空）。 */
        private String from;
        /** 接班人（可空）。 */
        private String to;
        /** 交接时间文本（可空）。 */
        private String time;
        /** 交接说明（可空）。 */
        private String note;
        /** 确认人（confirm 落位；null = 待确认）。 */
        private String confirmedBy;

        /**
         * 构造交接记录。
         *
         * @param fromShift 交班班次，null 或空串抛 IllegalArgumentException
         */
        public HandoverEntry(String fromShift) {
            if (fromShift == null || fromShift.trim().isEmpty()) {
                throw new IllegalArgumentException("fromShift must not be null or empty");
            }
            this.fromShift = fromShift;
        }

        /** @return 交班班次 */
        public String getFromShift() { return fromShift; }
        /** @return 接班班次（null = 未设） */
        public String getToShift() { return toShift; }
        /** @return 交班人（null = 未设） */
        public String getFrom() { return from; }
        /** @return 接班人（null = 未设） */
        public String getTo() { return to; }
        /** @return 时间文本（null = 未设） */
        public String getTime() { return time; }
        /** @return 说明（null = 未设） */
        public String getNote() { return note; }
        /** @return 确认人（null = 待确认） */
        public String getConfirmedBy() { return confirmedBy; }

        /** 设接班班次（链式）。 */
        public HandoverEntry toShift(String s) { this.toShift = s; return this; }
        /** 设交班人（链式）。 */
        public HandoverEntry from(String p) { this.from = p; return this; }
        /** 设接班人（链式）。 */
        public HandoverEntry to(String p) { this.to = p; return this; }
        /** 设时间文本（链式）。 */
        public HandoverEntry time(String t) { this.time = t; return this; }
        /** 设说明（链式）。 */
        public HandoverEntry note(String n) { this.note = n; return this; }
    }

    /** 待办完成回调。 */
    public interface TodoListener {
        /**
         * 待办完成。
         *
         * @param t 待办（done 已置 true）
         */
        void onTodoCompleted(TodoItem t);
    }

    /** 交接确认回调。 */
    public interface ConfirmListener {
        /**
         * 交接确认。
         *
         * @param e 记录（confirmedBy 已落位）
         * @param by 确认人
         */
        void onConfirmed(HandoverEntry e, String by);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 待办池（数据源）。 */
    private final List<TodoItem> todos = new ArrayList<TodoItem>();
    /** 交接记录（数据源）。 */
    private final List<HandoverEntry> entries = new ArrayList<HandoverEntry>();
    /** 待办完成回调。 */
    private TodoListener onTodoCompleted;
    /** 确认回调。 */
    private ConfirmListener onConfirmed;
    /** 待办区宿主。 */
    private final JPanel todoPanel = new JPanel();
    /** 交接区宿主。 */
    private final JPanel entryPanel = new JPanel();
    /** 未完成计数标签。 */
    private final JLabel openCountLabel = new JLabel();
    /** 班次当前用户（null = 未设；W17-T6——新入列 entry 的 from 缺省源）。 */
    private String currentUser;
    /** 卡头当前用户标签（setCurrentUser 反映；未设时隐藏——W17-T6）。 */
    private final JLabel currentUserLabel = new JLabel();
    /** 滚动宿主（addEntry 滚动到底用；W7-T2）。 */
    private final JScrollPane scrollPane;

    /**
     * 构造交接班日志。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     */
    public AstHandoverLog(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        // W17-T6 班次头当前用户标签（未设时隐藏——文本撤 + visible false 双确定性；
        // 墨用 textRegular——textSecondary 在 light 卡面 3.08 不达 AA，禁用）
        currentUserLabel.setFont(theme().getFontBase());
        currentUserLabel.setForeground(theme().getTextRegular());
        currentUserLabel.setVisible(false);
        card.addHeaderAction(currentUserLabel);
        JPanel body = new JPanel();
        body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
        body.setOpaque(false);
        body.add(sectionHeader(AstMessages.get("handover.todo-section"), openCountLabel));
        todoPanel.setLayout(new javax.swing.BoxLayout(todoPanel, javax.swing.BoxLayout.Y_AXIS));
        todoPanel.setOpaque(false);
        body.add(todoPanel);
        body.add(sectionHeader(AstMessages.get("handover.entry-section"), null));
        entryPanel.setLayout(new javax.swing.BoxLayout(entryPanel, javax.swing.BoxLayout.Y_AXIS));
        entryPanel.setOpaque(false);
        body.add(entryPanel);
        JScrollPane sp = new JScrollPane(body);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        scrollPane = sp;
        card.setContent(sp);
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        renderBody();
    }

    /** 节标题行（标题加粗 + 右侧附注）。 */
    private JComponent sectionHeader(String title, JLabel extra) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        l.setForeground(theme().getTextPrimary());
        p.add(l, BorderLayout.WEST);
        if (extra != null) {
            extra.setFont(theme().getFontBase());
            // W17 终审清偿：textSecondary 在 light 卡面 3.08 不达 AA（禁用纪律见构造注释）
            extra.setForeground(theme().getTextRegular());
            p.add(extra, BorderLayout.EAST);
        }
        p.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 0, 4, 0));
        return p;
    }

    // ==================== 待办池 ====================

    /**
     * 待办池全量写入（重建行区）。
     *
     * @param items 待办（可为空数组；含 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstHandoverLog setTodos(TodoItem... items) {
        if (items == null) throw new IllegalArgumentException("items must not be null");
        java.util.Set<TodoItem> unique = new java.util.LinkedHashSet<TodoItem>();
        for (TodoItem i : items) {
            if (i == null) throw new IllegalArgumentException("todo item must not be null");
            if (!unique.add(i)) {
                throw new IllegalArgumentException("duplicate todo item (same instance): " + i.getText());
            }
        }
        todos.clear();
        todos.addAll(unique);
        renderBody();
        return this;
    }

    /**
     * 待办增量口（W17-T6，{@link #setTodos} 全量替换外）：尾部追加一条待办 + 行区重建。
     * 守卫与 setTodos 同口径（null / 与池内同实例重复抛 IllegalArgumentException——
     * 校验先行，任何 IAE 均不改变既有池）。程序灌入不触发 onTodoCompleted
     * （完成流转回调专属，addEntry 同思路）。
     *
     * @param t 待办（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException t 为 null 或与池内待办同实例
     */
    public AstHandoverLog addTodo(TodoItem t) {
        if (t == null) throw new IllegalArgumentException("todo item must not be null");
        if (todos.contains(t)) {
            throw new IllegalArgumentException("duplicate todo item (same instance): " + t.getText());
        }
        todos.add(t);
        renderBody();
        return this;
    }

    /** @return 待办总数 */
    public int getTodoCount() { return todos.size(); }

    /** @return 未完成数 */
    public int getOpenTodoCount() {
        int n = 0;
        for (TodoItem i : todos) {
            if (!i.done) n++;
        }
        return n;
    }

    /**
     * 完成待办（未完成→完成；行内勾选框同路）。
     *
     * @param t 待办（须在池内）
     * @return true 成功（回调已触发）；已完成/池外 false
     */
    public boolean completeTodo(TodoItem t) {
        if (t == null || !todos.contains(t) || t.done) return false;
        t.done = true;
        renderBody();
        if (onTodoCompleted != null) onTodoCompleted.onTodoCompleted(t);
        return true;
    }

    /**
     * 设待办完成回调（null 清除）。
     *
     * @param l 回调
     */
    public void setOnTodoCompleted(TodoListener l) {
        this.onTodoCompleted = l;
    }

    // ==================== 班次级当前用户（W17-T6） ====================

    /**
     * 设班次当前用户（W17-T6 班次级口）：① 卡头标签即时反映（未设/清除时撤除）；
     * ② 此后<b>新入列</b>交接记录的交班人缺省源——与 entry 级字段的调和方法写死：
     * {@link HandoverEntry#from(String)} 等链式字段为 entry 级既有保留，本口只对
     * <b>入列时 {@code from == null}</b> 的新 entry 缺省填当前用户（显式
     * {@code from(...)} 优先不覆盖），<b>既有 entry 不追溯改写</b>（setCurrentUser
     * 调用前已入列的记录保持原值），{@link #setEntries}/{@link #addEntry} 两入口
     * 统一缺省。null / 空白串 = 清除（归一 null，卡头标签同步撤除）。
     *
     * @param user 当前用户（null/空白 = 清除）
     * @return this（链式）
     */
    public AstHandoverLog setCurrentUser(String user) {
        boolean blank = user == null || user.trim().isEmpty();
        this.currentUser = blank ? null : user;
        currentUserLabel.setText(blank ? "" : user);
        currentUserLabel.setVisible(!blank);
        return this;
    }

    /** @return 班次当前用户（null = 未设/已清除） */
    public String getCurrentUser() { return currentUser; }

    // ==================== 交接记录 ====================

    /**
     * 交接记录全量写入（重建行区）。已设当前用户（{@link #setCurrentUser}）时，
     * 入列 {@code from == null} 的记录缺省填当前用户（W17-T6——显式 from 优先、
     * 既有记录不受影响，见该方法 javadoc「调和方法写死」）。
     *
     * @param es 记录（可为空数组；含 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstHandoverLog setEntries(HandoverEntry... es) {
        if (es == null) throw new IllegalArgumentException("entries must not be null");
        java.util.Set<HandoverEntry> unique = new java.util.LinkedHashSet<HandoverEntry>();
        for (HandoverEntry e : es) {
            if (e == null) throw new IllegalArgumentException("entry must not be null");
            if (!unique.add(e)) {
                throw new IllegalArgumentException("duplicate entry (same instance): " + e.getFromShift());
            }
        }
        entries.clear();
        entries.addAll(unique);
        applyDefaultFrom(unique);
        renderBody();
        return this;
    }

    /** @return 记录数 */
    public int getEntryCount() { return entries.size(); }

    /** @return 待确认数 */
    public int getPendingEntryCount() {
        int n = 0;
        for (HandoverEntry e : entries) {
            if (e.confirmedBy == null) n++;
        }
        return n;
    }

    /**
     * 追加一条交接记录（W7-T2 增量口）：null/重复实例 IAE（setEntries 同口径）；
     * 记录入列后交接区<b>滚动到底</b>——新记录即时可见（无显示视口时为 no-op）。
     * 程序灌入不触发 onConfirmed（确认流转回调专属）。
     *
     * @param e 记录
     * @return this（链式）
     * @throws IllegalArgumentException e 为 null 或与面板内记录同实例
     */
    public AstHandoverLog addEntry(HandoverEntry e) {
        if (e == null) throw new IllegalArgumentException("entry must not be null");
        if (entries.contains(e)) {
            throw new IllegalArgumentException("duplicate entry (same instance): " + e.getFromShift());
        }
        entries.add(e);
        applyDefaultFrom(java.util.Collections.singletonList(e));
        renderBody();
        scrollEntriesToBottom();
        return this;
    }

    /** 班次级缺省交班人（W17-T6）：已设当前用户且 entry.from 为 null 的新入列记录
     *  填当前用户（显式 from 优先；既有记录不在入列路径上不追溯改写）。 */
    private void applyDefaultFrom(java.util.Collection<HandoverEntry> fresh) {
        if (currentUser == null) return;
        for (HandoverEntry e : fresh) {
            if (e.from == null) e.from = currentUser;
        }
    }

    /**
     * 交接区滚动到底：renderBody 的 revalidate 尚待处理时视口/视区尺寸是旧值，
     * 直接滚会被旧尺寸钳错位置——先对滚动宿主做同步布局（未显示时 validate 为
     * no-op），再把视口位置钉到底缘。
     */
    private void scrollEntriesToBottom() {
        scrollPane.validate();   // 待布局先行（ScrollPane 是 validate root，renderBody 已使其失效）
        javax.swing.JViewport vp = scrollPane.getViewport();
        java.awt.Dimension vs = vp.getViewSize();
        java.awt.Rectangle vr = vp.getViewRect();
        vp.setViewPosition(new java.awt.Point(vr.x, Math.max(0, vs.height - vr.height)));
    }

    /**
     * 确认交接（待确认→已确认，落确认人）。
     *
     * @param e 记录（须在面板内且待确认）
     * @param by 确认人，null/空返回 false
     * @return true 成功（回调已触发）
     */
    public boolean confirm(HandoverEntry e, String by) {
        if (e == null || by == null || by.trim().isEmpty()
                || !entries.contains(e) || e.confirmedBy != null) {
            return false;
        }
        e.confirmedBy = by;
        renderBody();
        if (onConfirmed != null) onConfirmed.onConfirmed(e, by);
        return true;
    }

    /**
     * 设确认回调（null 清除）。
     *
     * @param l 回调
     */
    public void setOnConfirmed(ConfirmListener l) {
        this.onConfirmed = l;
    }

    // ==================== 渲染 ====================

    /** 语言切换：两段行区按新语言重建（批二十四 V2）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        renderBody();
    }

    /** 两段行区重建（待办 + 交接 + 计数）。 */
    private void renderBody() {
        todoPanel.removeAll();
        entryPanel.removeAll();
        // 待办行
        if (todos.isEmpty()) {
            todoPanel.add(new AstEmpty(AstMessages.get("handover.todo-empty")));
        } else {
            for (final TodoItem t : todos) {
                todoPanel.add(buildTodoRow(t));
            }
        }
        openCountLabel.setText(AstMessages.getFmt("handover.open-count-fmt", getOpenTodoCount()));
        // 交接行
        if (entries.isEmpty()) {
            entryPanel.add(new AstEmpty(AstMessages.get("handover.entry-empty")));
        } else {
            for (final HandoverEntry e : entries) {
                entryPanel.add(buildEntryRow(e));
            }
        }
        todoPanel.revalidate();
        todoPanel.repaint();
        entryPanel.revalidate();
        entryPanel.repaint();
    }

    /** 待办行：checkbox（完成即锁定禁用——防取消勾选致 UI 与模型漂移，审查 B2）+ carried≥2 警示 tag。 */
    private JComponent buildTodoRow(final TodoItem t) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        final AstCheckbox check = new AstCheckbox(t.getText());
        check.setSelected(t.done);
        check.setEnabled(!t.done);
        check.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(ItemEvent e) {
                if (check.isSelected()) completeTodo(t);   // 勾选即完成（completeTodo 内重建）
            }
        });
        row.add(check);
        if (t.carried >= 2) {
            row.add(new AstTag(AstMessages.getFmt("handover.carried-fmt", t.carried),
                    AstTag.Type.WARNING, false));
        }
        row.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 4, 2, 4));
        return row;
    }

    /** 交接行：班次流向加粗 + 交/接人 + 时间/说明 + 状态 tag + 待确认行内确认钮。 */
    private JComponent buildEntryRow(final HandoverEntry e) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        head.setOpaque(false);
        JLabel shift = new JLabel(e.fromShift + (e.toShift == null || e.toShift.isEmpty()
                ? "" : " → " + e.toShift));
        shift.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        shift.setForeground(theme().getTextPrimary());
        head.add(shift);
        head.add(new AstTag(e.confirmedBy == null
                ? AstMessages.get("handover.status-pending")
                : AstMessages.get("handover.status-confirmed"),
                e.confirmedBy == null ? AstTag.Type.WARNING : AstTag.Type.SUCCESS, false));
        row.add(head, BorderLayout.CENTER);
        JPanel tail = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tail.setOpaque(false);
        appendIfPresent(tail, e.from);
        appendIfPresent(tail, e.to);
        appendIfPresent(tail, e.time);
        appendIfPresent(tail, e.note);
        if (e.confirmedBy != null) {
            appendIfPresent(tail, AstMessages.getFmt("handover.confirmed-by-fmt", e.confirmedBy));
        } else {
            AstButton btn = new AstButton(AstMessages.get("handover.btn-confirm"),
                    AstButton.Type.DEFAULT, false);
            btn.setTextStyle(true);
            btn.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e2) {
                    confirm(e, e.to == null || e.to.isEmpty() ? "?" : e.to);   // 默认接班人确认
                }
            });
            tail.add(btn);
        }
        row.add(tail, BorderLayout.EAST);
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        return row;
    }

    /** 非空文本次要标签追加。 */
    private void appendIfPresent(JPanel tail, String text) {
        if (text == null || text.isEmpty()) return;
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase());
        // W17 终审清偿：textSecondary 在 light 卡面 3.08 不达 AA（禁用纪律见构造注释）
        l.setForeground(theme().getTextRegular());
        tail.add(l);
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

    /** 自检辅助：子树内查找文本含指定班次的标签（W7-T2 条目入列可见断言）。 */
    private static boolean findEntryShift(Component c, String shift) {
        if (c instanceof JLabel && ((JLabel) c).getText() != null
                && ((JLabel) c).getText().contains(shift)) return true;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                if (findEntryShift(child, shift)) return true;
            }
        }
        return false;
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

    /** 自检辅助：子树内是否存在文本含指定片段的标签（W17-T6 班次头反映断言）。 */
    private static boolean findLabelContains(Component c, String fragment) {
        if (c instanceof JLabel && ((JLabel) c).getText() != null
                && ((JLabel) c).getText().contains(fragment)) return true;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                if (findLabelContains(child, fragment)) return true;
            }
        }
        return false;
    }

    /** 自检辅助：按文字找 checkbox。 */
    private static AstCheckbox findCheckbox(Component c, String text) {
        if (c instanceof AstCheckbox && text.equals(((AstCheckbox) c).getText())) return (AstCheckbox) c;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                AstCheckbox found = findCheckbox(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * 自检（批十八 RED 先行——renderBody 留桩跑红后转绿）：构造/Item·Entry IAE/setTodos·
     * setEntries 装配/待办完成（API + 勾选同路 + 二次拒绝 + 回调）/未完成计数/carried 警示/
     * 交接确认（合法 + 已确认/池外/空人拒绝 + 回调 + 默认接班人）/双段空态/双主题烟雾。
     * W17-T6：setCurrentUser 班次头反映+新 entry 缺省 from+不追溯改写+清除、addTodo
     * 增量（④c）。EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstHandoverLog self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 IAE ----
        threw = false;
        try { new AstHandoverLog(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstHandoverLog(null) 应 IAE";
        threw = false;
        try { new TodoItem(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "TodoItem(空白) 应 IAE";
        threw = false;
        try { new HandoverEntry(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "HandoverEntry(null) 应 IAE";
        TodoItem probe = new TodoItem("x").carried(0);
        assert probe.getCarried() == 1 && !probe.isDone() : "carried<1 归一 1，默认未完成";

        // ---- ② 装配与待办完成流转 ----
        AstHandoverLog log = new AstHandoverLog("一号产线 交接班");
        threw = false;
        try { log.setTodos(new TodoItem("a"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setTodos 含 null 应 IAE";
        threw = false;
        try { log.setEntries(new HandoverEntry("a"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setEntries 含 null 应 IAE";
        TodoItem t1 = new TodoItem("T3 设备点检未完成").carried(2);
        TodoItem t2 = new TodoItem("补录 WO-2210 报工");
        log.setTodos(t1, t2);
        assert log.getTodoCount() == 2 && log.getOpenTodoCount() == 2 : "两待办全未完成";
        assert countDescendants(log.todoPanel, AstCheckbox.class) == 2 : "两勾选行";
        assert countDescendants(log.todoPanel, AstTag.class) == 1 : "仅 carried≥2 有警示 tag";
        final List<TodoItem> doneEvents = new ArrayList<TodoItem>();
        log.setOnTodoCompleted(new TodoListener() {
            public void onTodoCompleted(TodoItem t) { doneEvents.add(t); }
        });
        assert log.completeTodo(t2) : "API 完成";
        assert t2.isDone() && doneEvents.equals(Arrays.asList(t2)) : "完成回调";
        assert log.getOpenTodoCount() == 1 : "计数刷新";
        assert !log.completeTodo(t2) : "二次完成拒绝";
        assert doneEvents.size() == 1 : "拒绝不回调";
        assert !log.completeTodo(new TodoItem("池外")) : "池外拒绝";
        // 勾选框同路（t1 行勾选即完成）
        AstCheckbox t1Check = findCheckbox(log, t1.getText());
        assert t1Check != null && !t1Check.isSelected() : "t1 未勾";
        t1Check.setSelected(true);
        assert t1.isDone() && doneEvents.size() == 2 : "勾选同路完成 + 回调";
        assert log.getOpenTodoCount() == 0 : "全清";

        // ---- ③ 交接确认流转 ----
        HandoverEntry e1 = new HandoverEntry("早班 A").toShift("中班 B")
                .from("张三").to("李四").time("14:00").note("3# 机换刀后需首件检");
        HandoverEntry e2 = new HandoverEntry("中班 B").toShift("夜班 C").from("李四");
        log.setEntries(e1, e2);
        assert log.getEntryCount() == 2 && log.getPendingEntryCount() == 2 : "两记录全待确认";
        assert countDescendants(log.entryPanel, AstButton.class) == 2 : "两待确认行各确认钮";
        final List<String> confirmEvents = new ArrayList<String>();
        log.setOnConfirmed(new ConfirmListener() {
            public void onConfirmed(HandoverEntry e, String by) { confirmEvents.add(by); }
        });
        assert !log.confirm(e1, null) && !log.confirm(e1, " ") : "空确认人拒绝";
        assert log.confirm(e1, "李四") : "合法确认";
        assert "李四".equals(e1.getConfirmedBy()) && confirmEvents.equals(Arrays.asList("李四"))
                : "确认人落位 + 回调";
        assert log.getPendingEntryCount() == 1 : "待确认计数刷新";
        assert !log.confirm(e1, "再确认") : "已确认拒绝";
        assert confirmEvents.size() == 1 : "拒绝不回调";
        assert !log.confirm(new HandoverEntry("池外"), "x") : "池外拒绝";
        assert countDescendants(log.entryPanel, AstButton.class) == 1 : "已确认行确认钮消失";

        // ---- ③b 复审补测（批二十）：重复引用 IAE + 完成行勾选禁用 ----
        TodoItem dup = new TodoItem("重复探针");
        threw = false;
        try { log.setTodos(dup, dup); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复 TodoItem 实例应 IAE（审查 B8）";
        HandoverEntry dupE = new HandoverEntry("重复班");
        threw = false;
        try { log.setEntries(dupE, dupE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复 HandoverEntry 实例应 IAE";
        TodoItem doneItem = new TodoItem("已完成探针");
        log.setTodos(doneItem);
        log.completeTodo(doneItem);
        AstCheckbox doneCheck = findCheckbox(log, doneItem.getText());
        assert doneCheck != null && !doneCheck.isEnabled() : "完成行勾选应禁用（防取消漂移，审查 B2）";

        // ---- ④ 双段空态 ----
        log.setTodos();
        log.setEntries();
        assert findDescendant(log.todoPanel, AstEmpty.class) != null : "待办空态";
        assert findDescendant(log.entryPanel, AstEmpty.class) != null : "交接空态";

        // ---- ④b W7-T2（2026-11-12）addEntry：条目入列 + 滚动到底（真实视口断言）----
        AstHandoverLog hlog = new AstHandoverLog("增量交接");
        threw = false;
        try { hlog.addEntry(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addEntry(null) 应 IAE";
        HandoverEntry h1 = new HandoverEntry("早班 A").toShift("中班 B");
        hlog.addEntry(h1);
        assert hlog.getEntryCount() == 1 && hlog.getPendingEntryCount() == 1 : "条目入列";
        threw = false;
        try { hlog.addEntry(h1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "重复实例 addEntry 应 IAE（setEntries 同口径）";
        javax.swing.JFrame hframe = new javax.swing.JFrame("Handover W7 SC");
        hframe.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        try {
            hframe.getContentPane().setLayout(new java.awt.BorderLayout());
            hframe.getContentPane().add(hlog, java.awt.BorderLayout.CENTER);
            hframe.setSize(360, 220);
            hframe.setVisible(true);
            // 灌满溢出视口（前置：滚动断言才有意义）
            java.util.List<HandoverEntry> many = new ArrayList<HandoverEntry>();
            for (int i = 0; i < 12; i++) many.add(new HandoverEntry("班次 " + i));
            hlog.setEntries(many.toArray(new HandoverEntry[0]));
            hframe.validate();
            javax.swing.JScrollPane hsp = (javax.swing.JScrollPane)
                    javax.swing.SwingUtilities.getAncestorOfClass(
                            javax.swing.JScrollPane.class, hlog.entryPanel);
            javax.swing.JViewport hvp = hsp.getViewport();
            assert hvp.getViewSize().height > hvp.getViewRect().height
                    : "前置：记录须溢出视口";
            // addEntry 后视口应滚到底（新记录即时可见）
            hlog.addEntry(new HandoverEntry("夜班 Z"));
            java.awt.Rectangle hv = hvp.getViewRect();
            java.awt.Dimension hvs = hvp.getViewSize();
            assert hv.y + hv.height >= hvs.height - 2
                    : "addEntry 后视口应滚到底, y=" + hv.y + " viewH=" + hv.height
                      + " contentH=" + hvs.height;
            assert hlog.getEntryCount() == 13 : "追加后 13 条";
            // 条目入列可见：末行班次文本在场
            assert findEntryShift(hlog.entryPanel, "夜班 Z") : "新记录行应渲染入列";
        } finally {
            hframe.dispose();
        }

        // ---- ④c W17-T6：setCurrentUser（班次头反映+新 entry 缺省 from+不追溯改写）+ addTodo 增量 ----
        AstHandoverLog clog = new AstHandoverLog("T6 班次用户");
        assert clog.getCurrentUser() == null : "初态应无当前用户";
        assert !findLabelContains(clog, "张三") : "未设当前用户卡头不应有标签";
        HandoverEntry preEntry = new HandoverEntry("早班 A");   // from 未设（先于 setCurrentUser 入列）
        clog.setEntries(preEntry);
        clog.setCurrentUser("张三");
        assert "张三".equals(clog.getCurrentUser()) : "getCurrentUser 应读回";
        assert findLabelContains(clog, "张三") : "卡头应反映当前用户（班次头标签）";
        assert preEntry.getFrom() == null : "既有 entry 不追溯改写";
        HandoverEntry newEntry = new HandoverEntry("中班 B");
        clog.addEntry(newEntry);
        assert "张三".equals(newEntry.getFrom()) : "新入列 entry 缺省 from=当前用户";
        HandoverEntry explicit = new HandoverEntry("夜班 C").from("李四");
        clog.addEntry(explicit);
        assert "李四".equals(explicit.getFrom()) : "entry 显式 from 优先（缺省不覆盖）";
        HandoverEntry batch = new HandoverEntry("夜班 D");
        clog.setEntries(batch);
        assert "张三".equals(batch.getFrom()) : "setEntries 全量入口同样缺省 from";
        clog.setCurrentUser(null);
        assert clog.getCurrentUser() == null : "setCurrentUser(null) 应清除";
        assert clog.currentUserLabel.getText().isEmpty() : "清除后卡头标签文本应撤";
        clog.setCurrentUser("   ");
        assert clog.getCurrentUser() == null : "空白串归一清除";
        // addTodo 增量（setTodos 全量替换外）
        assert clog.getTodoCount() == 0 : "前置：待办池空";
        TodoItem at1 = new TodoItem("增量待办 1");
        clog.addTodo(at1).addTodo(new TodoItem("增量待办 2"));   // 链式
        assert clog.getTodoCount() == 2 && clog.getOpenTodoCount() == 2
                : "addTodo 应增量入列（两条全未完成）";
        assert findCheckbox(clog, "增量待办 1") != null : "增量待办应渲染行";
        threw = false;
        try { clog.addTodo(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addTodo(null) 应 IAE（setTodos 同口径）";
        threw = false;
        try { clog.addTodo(at1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addTodo 重复实例应 IAE（addEntry 同口径）";

        // ---- ⑤ 双主题烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstHandoverLog smoke = new AstHandoverLog("烟雾");
                smoke.setTodos(new TodoItem("a").carried(3), new TodoItem("b"));
                smoke.setEntries(new HandoverEntry("早班").toShift("中班"));
                smoke.setCurrentUser("王五");   // W17-T6：班次头标签在位（双主题 AA）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "handover 当前用户标签", 4.5f);
                // W17 终审钉：节头附注（未完成 N 项）与条目次要文本两处墨色组合清偿——
                // 存量 textSecondary light 卡面 3.079 不达 AA，双主题钉扩展（照上方 T6 钉形态）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "handover 节头附注标签", 4.5f);
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "handover 条目次要文本", 4.5f);
                smoke.setSize(380, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        380, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检应恢复主题现场";
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstHandoverLog host = new AstHandoverLog("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（checkbox/按钮动画通道 + EDT）显式退出——库内既定口径
    }
}
