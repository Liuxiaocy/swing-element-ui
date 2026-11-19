package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstTag;
import org.swelement.ui.AstTextArea;
import org.swelement.ui.AstTimeline;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * 审批视图（新场景，批十六）——审批状态 + 记录时间线 + 操作区三合一。工厂高频场景
 * （报工审批/变更审批/放行审批）的成品装配。聚合既有件：壳 = {@link AstCard}（头部状态
 * 徽标 {@link AstTag}）；记录 = {@link AstTimeline}（动作→节点色映射）；操作区 =
 * {@link AstTextArea} 意见 + 同意/驳回双钮（驳回必填意见可配，校验失败意见区红字提示、
 * 不触发回调）。
 *
 * <p>用法：
 * <pre>
 *   AstApprovalView view = new AstApprovalView("WO-2211 报工审批");
 *   view.setRecords(
 *           new AstApprovalView.ApprovalRecord("张三").action(Action.SUBMITTED).time("10-06 09:12"),
 *           new AstApprovalView.ApprovalRecord("李四").action(Action.APPROVED)
 *                   .time("10-06 10:01").comment("数量核对无误"));
 *   view.setOnAction(new AstApprovalView.ActionListener() {
 *       public void onAction(boolean approved, String comment) {
 *           dao.save(approved, comment);
 *           view.setStatus(approved ? Status.APPROVED : Status.REJECTED);   // 业务驱动状态
 *       }
 *   });
 * </pre>
 *
 * <p><b>回调语义</b>：操作区点击后<b>不自动</b>改状态/追加记录——由业务在回调内
 * setStatus/setRecords（持久化与记录追加归业务，组件只负责呈现与门禁校验）。
 *
 * <p><b>动作→时间线节点色</b>：SUBMITTED=PRIMARY / APPROVED=SUCCESS / REJECTED=DANGER /
 * RETURNED=WARNING / TRANSFERRED=INFO；节点标题 = 「审批人 动作名」，描述 = 意见，
 * 时间戳 = time。
 *
 * <p><b>边界申报（V1）</b>：时间为字符串口径（不做日期解析/排序）；无转交按钮
 * （TRANSFERRED 仅历史记录枚举）；无会签/多级编排；操作区仅在 PENDING 且
 * actionsEnabled 时显示。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstApprovalView extends AstContainerComponent {

    /** 审批动作（历史记录枚举；操作区仅提供同意/驳回）。 */
    public enum Action { SUBMITTED, APPROVED, REJECTED, RETURNED, TRANSFERRED }

    /** 整体审批状态（驱动头部徽标与操作区显隐）。 */
    public enum Status { PENDING, APPROVED, REJECTED }

    /** 审批记录 schema（链式，一实例一条）。 */
    public static final class ApprovalRecord {
        /** 审批人（必填）。 */
        private final String actor;
        /** 动作（默认 SUBMITTED）。 */
        private Action action = Action.SUBMITTED;
        /** 时间文本（null → 空串）。 */
        private String time = "";
        /** 意见（null → 无描述行）。 */
        private String comment;

        /**
         * 构造记录。
         *
         * @param actor 审批人，null 或空串抛 IllegalArgumentException
         */
        public ApprovalRecord(String actor) {
            if (actor == null || actor.trim().isEmpty()) {
                throw new IllegalArgumentException("actor must not be null or empty");
            }
            this.actor = actor;
        }

        /** @return 审批人 */
        public String getActor() { return actor; }
        /** @return 动作 */
        public Action getAction() { return action; }
        /** @return 时间文本（恒非 null） */
        public String getTime() { return time; }
        /** @return 意见（null = 无） */
        public String getComment() { return comment; }

        /** 设动作（链式；null 归一 SUBMITTED）。 */
        public ApprovalRecord action(Action a) {
            this.action = a == null ? Action.SUBMITTED : a;
            return this;
        }

        /** 设时间文本（链式；null 归一空串）。 */
        public ApprovalRecord time(String t) {
            this.time = t == null ? "" : t;
            return this;
        }

        /** 设意见（链式；null/空串 = 无描述行）。 */
        public ApprovalRecord comment(String c) {
            this.comment = c == null || c.trim().isEmpty() ? null : c;
            return this;
        }
    }

    /** 同意/驳回回调（校验通过才触发）。 */
    public interface ActionListener {
        /**
         * 操作发生。
         *
         * @param approved true 同意 / false 驳回
         * @param comment 意见（可为空串）
         */
        void onAction(boolean approved, String comment);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 三态常驻徽标（显隐切换——藏旧建新会无界累积，AstCard 头部无移除 API，审查 A3）。 */
    private final java.util.Map<Status, AstTag> statusTags =
            new java.util.LinkedHashMap<Status, AstTag>();
    /** 记录列表（时间线数据源）。 */
    private final List<ApprovalRecord> records = new ArrayList<ApprovalRecord>();
    /** 整体状态。 */
    private Status status = Status.PENDING;
    /** 操作区开关。 */
    private boolean actionsEnabled = true;
    /** 驳回必填意见。 */
    private boolean rejectCommentRequired = true;
    /** 意见输入。 */
    private AstTextArea commentArea;
    /** 校验错误提示标签。 */
    private JLabel errorLabel;
    /** 操作区宿主（SOUTH）。 */
    private final JPanel actionsHost = new JPanel(new BorderLayout());
    /** 回调。 */
    private ActionListener onAction;
    /** 已触发未收敛标志（重复触发防护——业务 setStatus 后恢复，审查 A9）。 */
    private boolean actionFired;

    /**
     * 构造审批视图。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     */
    public AstApprovalView(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        card.setContent(buildBody());
        syncStatusTag();
        buildActions();
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
    }

    // ==================== 记录与时间线 ====================

    /**
     * 声明审批记录（全量替换；时间线重建）。
     *
     * @param newRecords 记录（可为空数组 = 空时间线；含 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstApprovalView setRecords(ApprovalRecord... newRecords) {
        if (newRecords == null) throw new IllegalArgumentException("records must not be null");
        for (ApprovalRecord r : newRecords) {
            if (r == null) throw new IllegalArgumentException("record must not be null");
        }
        records.clear();
        for (ApprovalRecord r : newRecords) records.add(r);
        rebuildTimeline();
        return this;
    }

    /** @return 记录数 */
    public int getRecordCount() { return records.size(); }

    /**
     * 审批记录快照（W11 getters；装配序）。防御性副本——外部修改返回列表不影响内部装配。
     *
     * @return 记录列表快照
     */
    public List<ApprovalRecord> getRecords() { return new ArrayList<ApprovalRecord>(records); }

    /**
     * 追加一条审批记录（W17-T3 增量口——{@link #setRecords(ApprovalRecord...)} 全量替换外
     * 的末尾追加）：内部列表追加 + 时间线重建，时间线立即同步渲染。与全量口同口径：
     * {@code null} 抛 IllegalArgumentException。
     *
     * @param r 记录（非 null，null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstApprovalView addRecord(ApprovalRecord r) {
        if (r == null) throw new IllegalArgumentException("record must not be null");
        records.add(r);
        rebuildTimeline();
        return this;
    }

    /**
     * 程序写入意见输入框（W17-T3 写口——{@link #getComment()} 读口的对称面）：预填默认
     * 意见/回显草稿用；与用户键入同路（后续 {@link #setOnAction(ActionListener)} 操作路
     * 触发时按当前输入框值回调）。{@code null} 归一空串（getComment 恒非 null 口径）。
     *
     * @param comment 意见文本，null 归一空串
     * @return this（链式）
     */
    public AstApprovalView setComment(String comment) {
        commentArea.setText(comment == null ? "" : comment);
        return this;
    }

    /** 卡身 = 时间线宿主（CENTER）+ 操作区（SOUTH）——操作区不能 card.add(SOUTH)：AstCard 为
     *  null 布局仅摆 headerActions 与 content，SOUTH 约束恒 0×0 不可见不可点（审查 A1）。 */
    private JComponent buildBody() {
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(timelineHost, BorderLayout.CENTER);
        body.add(actionsHost, BorderLayout.SOUTH);
        return body;
    }

    /** 时间线宿主（滚动包装；空记录时 AstEmpty 占位）。 */
    private final JPanel timelineHost = new JPanel(new BorderLayout());

    /** 记录 → 时间线重建（动作→节点色映射；空记录挂 AstEmpty——AstTimeline 空 items 抛 IAE，审查 A2）。 */
    private void rebuildTimeline() {
        timelineHost.removeAll();
        if (records.isEmpty()) {
            timelineHost.add(new AstEmpty(), BorderLayout.CENTER);
        } else {
            List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>();
            for (ApprovalRecord r : records) {
                items.add(new AstTimeline.Item(r.getTime(),
                        r.getActor() + " " + actionText(r.getAction()),
                        r.getComment(), timelineType(r.getAction())));
            }
            JScrollPane sp = new JScrollPane(new AstTimeline(items));
            sp.setBorder(null);
            sp.setOpaque(false);
            sp.getViewport().setOpaque(false);
            timelineHost.add(sp, BorderLayout.CENTER);
        }
        timelineHost.revalidate();
        timelineHost.repaint();
    }

    /** 动作 → 时间线节点色。 */
    private static AstTimeline.Type timelineType(Action a) {
        switch (a) {
            case APPROVED: return AstTimeline.Type.SUCCESS;
            case REJECTED: return AstTimeline.Type.DANGER;
            case RETURNED: return AstTimeline.Type.WARNING;
            case TRANSFERRED: return AstTimeline.Type.INFO;
            case SUBMITTED:
            default: return AstTimeline.Type.PRIMARY;
        }
    }

    /** 动作名（i18n）。 */
    private static String actionText(Action a) {
        switch (a) {
            case APPROVED: return AstMessages.get("approval.action.approved");
            case REJECTED: return AstMessages.get("approval.action.rejected");
            case RETURNED: return AstMessages.get("approval.action.returned");
            case TRANSFERRED: return AstMessages.get("approval.action.transferred");
            case SUBMITTED:
            default: return AstMessages.get("approval.action.submitted");
        }
    }

    // ==================== 状态与操作区 ====================

    /**
     * 设整体状态（头部徽标切换 + 操作区显隐——仅 PENDING 且 actionsEnabled 显示）。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstApprovalView setStatus(Status s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        this.status = s;
        syncStatusTag();
        syncActionsVisibility();
        revalidate();
        repaint();
        return this;
    }

    /** @return 当前状态 */
    public Status getStatus() { return status; }

    /** 语言切换：徽标/时间线/操作区文案按新语言重建（批二十四 V2）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        for (java.util.Map.Entry<Status, AstTag> e : statusTags.entrySet()) {
            e.getValue().setText(statusText(e.getKey()));
        }
        rebuildTimeline();
    }

    /** 头部徽标刷新：三枚常驻（惰性首建）显隐切换，恒至多三枚不累积。 */
    private void syncStatusTag() {
        for (java.util.Map.Entry<Status, AstTag> e : statusTags.entrySet()) {
            e.getValue().setVisible(e.getKey() == status);
        }
        if (!statusTags.containsKey(status)) {
            AstTag tag = new AstTag(statusText(status), statusTagType(status), false);
            statusTags.put(status, tag);
            card.addHeaderAction(tag);
        }
    }

    /** 状态名（i18n）。 */
    private static String statusText(Status s) {
        switch (s) {
            case APPROVED: return AstMessages.get("approval.status.approved");
            case REJECTED: return AstMessages.get("approval.status.rejected");
            case PENDING:
            default: return AstMessages.get("approval.status.pending");
        }
    }

    /** 状态徽标色档。 */
    private static AstTag.Type statusTagType(Status s) {
        switch (s) {
            case APPROVED: return AstTag.Type.SUCCESS;
            case REJECTED: return AstTag.Type.DANGER;
            case PENDING:
            default: return AstTag.Type.WARNING;
        }
    }

    /**
     * 操作区开关（默认 true；false 恒不显示——纯查看场景）。
     *
     * @param b true 启用
     * @return this（链式）
     */
    public AstApprovalView setActionsEnabled(boolean b) {
        this.actionsEnabled = b;
        syncActionsVisibility();
        return this;
    }

    /** @return 操作区是否启用 */
    public boolean isActionsEnabled() { return actionsEnabled; }

    /**
     * 驳回必填意见开关（默认 true；校验失败意见区红字提示、不触发回调）。
     *
     * @param b true 必填
     * @return this（链式）
     */
    public AstApprovalView setRejectCommentRequired(boolean b) {
        this.rejectCommentRequired = b;
        return this;
    }

    /** @return 驳回是否必填意见 */
    public boolean isRejectCommentRequired() { return rejectCommentRequired; }

    /** 操作区装配：意见输入 + 错误提示 + 同意/驳回双钮（禁用态与 actionFired 联动）。 */
    private void buildActions() {
        actionsHost.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        commentArea = new AstTextArea(AstMessages.get("approval.comment-label"), 2, 24);
        commentArea.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, commentArea.getPreferredSize().height));
        top.add(commentLine(commentArea), BorderLayout.NORTH);
        actionsHost.add(top, BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        AstButton reject = new AstButton(AstMessages.get("approval.btn-reject"), AstButton.Type.DANGER, false);
        reject.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { fire(false); }
        });
        AstButton approve = new AstButton(AstMessages.get("approval.btn-approve"), AstButton.Type.PRIMARY, false);
        approve.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { fire(true); }
        });
        btns.add(reject);
        btns.add(approve);
        actionsHost.add(btns, BorderLayout.SOUTH);
        // 操作区挂点在 buildBody 的卡身 SOUTH（此处旧 card.add(SOUTH) 已移除——AstCard null
        // 布局下同组件二次 add 会把它从 body 挪到无约束位 0×0，审查 A1 元凶）
        syncActionsVisibility();
    }

    /** 意见行：标签 + 输入（纵排）。 */
    private JComponent commentLine(AstTextArea area) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel label = new JLabel(AstMessages.get("approval.comment-label"));
        label.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        label.setForeground(theme().getTextRegular());
        p.add(label, BorderLayout.NORTH);
        p.add(area, BorderLayout.CENTER);
        errorLabel = new JLabel(" ");
        errorLabel.setFont(theme().getFontBase());
        errorLabel.setForeground(theme().getDangerText() != null ? theme().getDangerText()
                : theme().getDanger());
        p.add(errorLabel, BorderLayout.SOUTH);
        return p;
    }

    /** 操作区显隐同步（PENDING × actionsEnabled）；重入 PENDING（如驳回后重开）时收敛
     *  actionFired 并复 enable 双钮（重复触发防护的恢复路径）。 */
    private void syncActionsVisibility() {
        boolean show = status == Status.PENDING && actionsEnabled;
        if (show && actionFired) {
            actionFired = false;
            for (Component c : actionsHost.getComponents()) {
                if (c instanceof JPanel) {
                    for (Component b : ((JPanel) c).getComponents()) {
                        if (b instanceof AstButton) ((AstButton) b).setEnabled(true);
                    }
                }
            }
        }
        actionsHost.setVisible(show);
    }

    /** 操作触发：驳回门禁校验（必填意见）→ 回调；回调后禁双钮防重复触发（业务 setStatus 收敛）。 */
    private void fire(boolean approved) {
        if (actionFired) return;                    // 业务未收敛前连点只发一次（审查 A9）
        String comment = commentArea.getText() == null ? "" : commentArea.getText().trim();
        if (!approved && rejectCommentRequired && comment.isEmpty()) {
            errorLabel.setText(AstMessages.get("approval.comment-required"));
            return;
        }
        errorLabel.setText(" ");
        if (onAction != null) {
            actionFired = true;
            for (Component c : actionsHost.getComponents()) {
                if (c instanceof JPanel) {
                    for (Component b : ((JPanel) c).getComponents()) {
                        if (b instanceof AstButton) ((AstButton) b).setEnabled(false);
                    }
                }
            }
            onAction.onAction(approved, comment);
        }
    }

    /**
     * 设操作回调（同意/驳回校验通过后触发；组件不自动改状态——见类注释回调语义）。
     *
     * @param l 回调，null 清除
     */
    public void setOnAction(ActionListener l) {
        this.onAction = l;
    }

    /**
     * 意见输入当前值。
     *
     * @return 意见文本（trim 后；无输入空串）
     */
    public String getComment() {
        String s = commentArea.getText();
        return s == null ? "" : s.trim();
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

    /** 自检辅助：找指定文字按钮。 */
    private static AstButton findButton(Component c, String text) {
        if (c instanceof AstButton && text.equals(((AstButton) c).getText())) return (AstButton) c;
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                AstButton found = findButton(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * 自检（批十六 RED 先行——rebuildTimeline 留桩跑红后转绿）：构造/ApprovalRecord IAE/
     * 记录时间线装配与动作色映射/状态徽标三态/操作区显隐矩阵/驳回门禁（必填意见红字 +
     * 不回调）/同意回调（带意见）/意见直取/双主题烟雾。EDT 岛 + 断言（无动画等待）。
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
        System.out.println("AstApprovalView self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ⓪ W11 getter 钉：getRecords 读回（防御性快照） ----
        ApprovalRecord w11r1 = new ApprovalRecord("张三");
        ApprovalRecord w11r2 = new ApprovalRecord("李四");
        AstApprovalView w11av = new AstApprovalView("W11 审批");
        w11av.setRecords(w11r1, w11r2);
        assert w11av.getRecords().size() == 2 && w11av.getRecords().get(0) == w11r1
                && w11av.getRecords().get(1) == w11r2 : "getRecords 读回（同引用）";
        w11av.getRecords().clear();
        assert w11av.getRecordCount() == 2 : "getRecords 防御性快照";

        // ---- ① 构造与 ApprovalRecord IAE ----
        threw = false;
        try { new AstApprovalView(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstApprovalView(null) 应 IAE";
        threw = false;
        try { new AstApprovalView(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstApprovalView(空白) 应 IAE";
        threw = false;
        try { new ApprovalRecord(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "ApprovalRecord(null) 应 IAE";
        ApprovalRecord rec = new ApprovalRecord("张三").action(Action.APPROVED)
                .time("10-06 10:01").comment("核对无误");
        assert "张三".equals(rec.getActor()) && rec.getAction() == Action.APPROVED
                && "10-06 10:01".equals(rec.getTime()) && "核对无误".equals(rec.getComment())
                : "ApprovalRecord 链式";
        assert new ApprovalRecord("x").action(null).getAction() == Action.SUBMITTED
                && new ApprovalRecord("x").time(null).getTime().isEmpty()
                && new ApprovalRecord("x").comment("  ").getComment() == null
                : "null 归一口径";

        // ---- ② 时间线装配与动作色映射 ----
        AstApprovalView view = new AstApprovalView("WO-2211 报工审批");
        threw = false;
        try { view.setRecords(new ApprovalRecord("a"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setRecords 含 null 应 IAE";
        view.setRecords(
                new ApprovalRecord("张三").action(Action.SUBMITTED).time("10-06 09:12"),
                new ApprovalRecord("李四").action(Action.APPROVED).time("10-06 10:01").comment("数量核对无误"),
                new ApprovalRecord("王五").action(Action.RETURNED).time("10-06 11:40").comment("补附件"),
                new ApprovalRecord("赵六").action(Action.TRANSFERRED).time("10-06 13:05"),
                new ApprovalRecord("钱七").action(Action.REJECTED).time("10-06 14:20").comment("工时不符"));
        assert view.getRecordCount() == 5 : "记录数";
        assert findDescendant(view, AstTimeline.class) != null : "时间线应在卡内";

        // ---- ③ 状态徽标三态 + 操作区显隐 ----
        assert view.getStatus() == Status.PENDING : "默认 PENDING";
        assert countDescendants(view, AstTag.class) == 1 : "状态徽标单枚（审查 A3 补测）";
        assert findDescendant(view, AstTextArea.class) != null : "操作区默认显示（PENDING）";
        view.setStatus(Status.APPROVED);
        assert findDescendant(view, AstTextArea.class) == null
                || findDescendant(view, AstTextArea.class).getParent() == null
                || !actionsHostVisible(view) : "APPROVED 后操作区隐藏";
        view.setStatus(Status.REJECTED);
        assert !actionsHostVisible(view) : "REJECTED 后操作区隐藏";
        view.setStatus(Status.PENDING);
        assert actionsHostVisible(view) : "回 PENDING 操作区复显";
        threw = false;
        try { view.setStatus(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setStatus(null) 应 IAE";
        view.setActionsEnabled(false);
        assert !view.isActionsEnabled() && !actionsHostVisible(view) : "关操作区恒隐藏";
        view.setActionsEnabled(true);

        // ---- ④ 驳回门禁：必填意见红字 + 不回调 ----
        final boolean[] fired = {false};
        final Boolean[] approvedBox = {null};
        final String[] commentBox = {null};
        view.setOnAction(new ActionListener() {
            public void onAction(boolean approved, String comment) {
                fired[0] = true;
                approvedBox[0] = approved;
                commentBox[0] = comment;
            }
        });
        AstButton rejectBtn = findButton(view, AstMessages.get("approval.btn-reject"));
        assert rejectBtn != null : "驳回钮应在操作区";
        rejectBtn.doClick();
        assert !fired[0] : "意见空 + 必填 → 不应回调";
        // 填意见 → 驳回回调
        AstTextArea area = findDescendant(view, AstTextArea.class);
        area.setText("工时与实际不符");
        rejectBtn.doClick();
        assert fired[0] && Boolean.FALSE.equals(approvedBox[0]) && "工时与实际不符".equals(commentBox[0])
                : "驳回应带意见回调";
        // 业务收敛（审查 A9 口径：回调后重入 PENDING 复 enable 双钮——重复触发防护的恢复路）
        view.setStatus(Status.PENDING);
        // 关必填 → 空意见驳回直接回调
        view.setRejectCommentRequired(false);
        area.setText("");
        final boolean[] fired2 = {false};
        view.setOnAction(new ActionListener() {
            public void onAction(boolean approved, String comment) { fired2[0] = true; }
        });
        rejectBtn.doClick();
        assert fired2[0] : "非必填时空意见驳回应回调";
        view.setStatus(Status.PENDING);   // 收敛后再测同意路

        // ---- ⑤ 同意回调（意见可选直传）----
        area.setText("同意放行");
        assert "同意放行".equals(view.getComment()) : "getComment 直取";
        AstButton approveBtn = findButton(view, AstMessages.get("approval.btn-approve"));
        assert approveBtn != null : "同意钮应在操作区";
        final String[] gotComment = {null};
        final boolean[] gotApproved = {false};
        view.setOnAction(new ActionListener() {
            public void onAction(boolean approved, String comment) {
                gotApproved[0] = approved;
                gotComment[0] = comment;
            }
        });
        approveBtn.doClick();
        assert gotApproved[0] && "同意放行".equals(gotComment[0]) : "同意应带意见回调";
        // 业务驱动状态后操作区隐藏
        view.setStatus(Status.APPROVED);
        assert !actionsHostVisible(view) : "业务置 APPROVED 后操作区隐藏";
        view.setOnAction(null);

        // ---- ⑤b 复审补测（批二十）：空记录占位 / 三态翻转徽标不累积 / 操作区真实布局 ----
        view.setRecords();
        assert view.getRecordCount() == 0 && findDescendant(view, AstEmpty.class) != null
                : "空记录挂 AstEmpty（不构造空时间线——审查 A2）";
        view.setStatus(Status.APPROVED);
        view.setStatus(Status.REJECTED);
        view.setStatus(Status.PENDING);
        view.setStatus(Status.APPROVED);
        assert countDescendants(view, AstTag.class) <= 3
                && countDescendants(view, AstTag.class) >= 2
                : "三态常驻徽标显隐切换，恒至多三枚不累积, got " + countDescendants(view, AstTag.class);
        // 操作区真实布局（审查 A1 补测）：挂真窗 pack 后宽度 > 0（null 布局 0×0 缺陷的回归闸）
        javax.swing.JFrame avFrame = new javax.swing.JFrame("approval-layout");
        avFrame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        AstApprovalView layoutProbe = new AstApprovalView("布局探针");
        layoutProbe.setStatus(Status.PENDING);
        avFrame.getContentPane().add(layoutProbe);
        avFrame.pack();
        assert layoutProbe.actionsHost.getWidth() > 0 && layoutProbe.actionsHost.getHeight() > 0
                : "操作区经卡身 BorderLayout SOUTH 应获真实布局";
        avFrame.dispose();

        // ---- ⑤c W17-T3：增量记录口 addRecord + 意见写口 setComment ----
        AstApprovalView inc = new AstApprovalView("增量口");
        inc.setRecords(new ApprovalRecord("甲").action(Action.SUBMITTED).time("t1"));
        assert inc.getRecordCount() == 1 : "增量口前置：1 条";
        assert inc.addRecord(new ApprovalRecord("乙").action(Action.APPROVED)
                .time("t2").comment("ok")) == inc : "addRecord 链式";
        assert inc.getRecordCount() == 2 : "addRecord 计数 +1";
        assert "乙".equals(inc.getRecords().get(1).getActor())
                && "ok".equals(inc.getRecords().get(1).getComment())
                : "addRecord 追加在尾（getRecords 读回）";
        assert findDescendant(inc, AstTimeline.class) != null : "addRecord 渲染同步（时间线重建在卡内）";
        // W18-T5 渲染内容钉：时间线自 setRecords 起常在（!= null 恒过偏弱）——末项实际
        // 渲染内容应在时间线可寻（AstTimeline 自绘 title=actor+动作、description=comment，
        // findLabelByText 口径适配为时间线条目读回）
        AstTimeline incTl = findDescendant(inc, AstTimeline.class);
        assert incTl.getItemCount() == 2
                : "addRecord 时间线条目应随记录同步, got " + incTl.getItemCount();
        AstTimeline.Item incLast = incTl.getItems().get(1);
        assert incLast.title.contains("乙") && "ok".equals(incLast.description)
                : "addRecord 末项实际渲染内容应在时间线可寻, got title=" + incLast.title
                  + " desc=" + incLast.description;
        threw = false;
        try { inc.addRecord(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addRecord(null) 应 IAE（与 setRecords 同口径）";
        assert inc.setComment("程序写入意见") == inc : "setComment 链式";
        assert "程序写入意见".equals(inc.getComment()) : "setComment → getComment 读回";
        assert "".equals(inc.setComment(null).getComment())
                : "setComment(null) 归一空串（getComment 恒非 null）";
        // 写入意见后操作路直取同值（与既有 getComment 直取钉同路）
        inc.setComment("同意放行");
        assert "同意放行".equals(inc.getComment()) : "setComment 后操作路意见直取同值";

        // ---- ⑥ 双主题烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstApprovalView smoke = new AstApprovalView("烟雾");
                smoke.setRecords(new ApprovalRecord("甲").action(Action.SUBMITTED).time("t1"),
                        new ApprovalRecord("乙").action(Action.APPROVED).time("t2").comment("ok"));
                // W18-T1 清偿钉：审批意见输入行标签墨色（textSecondary light 卡面 3.08
                // 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "approval 审批意见标签墨色", 4.5f);
                smoke.setSize(360, 300);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        360, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = bi.createGraphics();
                try { smoke.paint(g); } finally { g.dispose(); }
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
    }

    /** 自检辅助：操作区宿主可见性（经显示链）。 */
    private static boolean actionsHostVisible(AstApprovalView v) {
        Component c = v.actionsHost;
        while (c != null && c != v) {
            if (!c.isVisible()) return false;
            c = c.getParent();
        }
        return true;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstApprovalView host = new AstApprovalView("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（含按钮/输入动画通道 + EDT）显式退出——库内既定口径
    }
}
