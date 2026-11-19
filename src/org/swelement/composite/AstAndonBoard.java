package org.swelement.composite;

import org.swelement.framework.AstContainerComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 安灯呼叫看板（新场景，批十七）——工位异常呼叫的状态流转面板：统计头（四状态计数）+
 * 呼叫行列表（类型/状态双 tag + 工位产线 + 描述 + 时间响应人 + 按状态显隐的行内操作钮）
 * + 流转 API（非法迁移拒绝、合法迁移回调）。聚合：壳 = {@link AstCard}、标签 = {@link AstTag}、
 * 空态 = {@link AstEmpty}。
 *
 * <p><b>流转矩阵</b>：OPEN→RESPONDING/ESCALATED；RESPONDING→RESOLVED/ESCALATED；
 * RESOLVED/ESCALATED 为终态——respond/resolve/escalate 对非法源态返回 false、不回调、不变更。
 *
 * <p>用法：
 * <pre>
 *   AstAndonBoard board = new AstAndonBoard("一号产线 安灯");
 *   board.setCalls(
 *           new AstAndonBoard.AndonCall(AstAndonBoard.CallType.EQUIPMENT, "T3")
 *                   .line("L1").reporter("张三").time("14:02").description("主轴异响"),
 *           new AstAndonBoard.AndonCall(AstAndonBoard.CallType.MATERIAL, "T5").line("L1"));
 *   board.setOnCallChanged(new AstAndonBoard.CallListener() {
 *       public void onCallChanged(AndonCall call, CallStatus from, CallStatus to) { dao.save(call); }
 *   });
 *   board.respond(firstCall, "王工");   // OPEN→RESPONDING（合法迁移回调）
 * </pre>
 *
 * <p><b>色档</b>——类型：EQUIPMENT=WARNING / QUALITY=DANGER / MATERIAL=INFO / HELP=PRIMARY；
 * 状态：OPEN=WARNING / RESPONDING=PRIMARY / RESOLVED=SUCCESS / ESCALATED=DANGER。
 *
 * <p><b>边界申报（V1）</b>：无分页（实时少量场景，纵向滚动）；呼叫数据由业务写入（无内建
 * 发起表单）；升级为手动 API（无自动超时升级定时）；statusFilter 过滤视图（统计头恒全量）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstAndonBoard extends AstContainerComponent {

    /** 呼叫类型。 */
    public enum CallType { EQUIPMENT, QUALITY, MATERIAL, HELP }

    /** 呼叫状态（RESOLVED/ESCALATED 终态）。 */
    public enum CallStatus { OPEN, RESPONDING, RESOLVED, ESCALATED }

    /** 呼叫 schema（链式；status 由面板流转管理，默认 OPEN）。 */
    public static final class AndonCall {
        /** 类型（必填）。 */
        private final CallType type;
        /** 工位（必填）。 */
        private final String station;
        /** 产线（可空）。 */
        private String line;
        /** 描述（可空）。 */
        private String description;
        /** 呼叫人（可空）。 */
        private String reporter;
        /** 时间文本（可空）。 */
        private String time;
        /** 响应人（respond 落位）。 */
        private String responder;
        /** 当前状态（面板管理）。 */
        private CallStatus status = CallStatus.OPEN;

        /**
         * 构造呼叫。
         *
         * @param type 类型，null 抛 IllegalArgumentException
         * @param station 工位，null 或空串抛 IllegalArgumentException
         */
        public AndonCall(CallType type, String station) {
            if (type == null) throw new IllegalArgumentException("type must not be null");
            if (station == null || station.trim().isEmpty()) {
                throw new IllegalArgumentException("station must not be null or empty");
            }
            this.type = type;
            this.station = station;
        }

        /** @return 类型 */
        public CallType getType() { return type; }
        /** @return 工位 */
        public String getStation() { return station; }
        /** @return 产线（null = 未设） */
        public String getLine() { return line; }
        /** @return 描述（null = 未设） */
        public String getDescription() { return description; }
        /** @return 呼叫人（null = 未设） */
        public String getReporter() { return reporter; }
        /** @return 时间文本（null = 未设） */
        public String getTime() { return time; }
        /** @return 响应人（null = 未响应） */
        public String getResponder() { return responder; }
        /** @return 当前状态 */
        public CallStatus getStatus() { return status; }

        /** 设产线（链式）。 */
        public AndonCall line(String l) { this.line = l; return this; }
        /** 设描述（链式）。 */
        public AndonCall description(String d) { this.description = d; return this; }
        /** 设呼叫人（链式）。 */
        public AndonCall reporter(String r) { this.reporter = r; return this; }
        /** 设时间文本（链式）。 */
        public AndonCall time(String t) { this.time = t; return this; }
    }

    /** 状态迁移回调（合法迁移才触发）。 */
    public interface CallListener {
        /**
         * 呼叫状态变化。
         *
         * @param call 呼叫（status 已是新值）
         * @param from 迁移前状态
         * @param to 迁移后状态
         */
        void onCallChanged(AndonCall call, CallStatus from, CallStatus to);
    }

    /** 卡壳。 */
    private final AstCard card;
    /** 统计头标签。 */
    private final JLabel summaryLabel = new JLabel();
    /** 行列宿主（滚动）。 */
    private final JPanel rowsPanel = new JPanel();
    /** 呼叫列表（数据源）。 */
    private final List<AndonCall> calls = new ArrayList<AndonCall>();
    /** 状态过滤视图（null = 全部）。 */
    private CallStatus[] statusFilter;
    /** 迁移回调。 */
    private CallListener onCallChanged;
    /** 当前用户（行内响应钮的响应人；未设用 i18n 默认标识——审查 A4）。 */
    private String currentUser;

    /**
     * 构造安灯看板。
     *
     * @param title 卡标题，null 或空串抛 IllegalArgumentException
     */
    public AstAndonBoard(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("title must not be null or empty");
        }
        card = new AstCard(title, true, true);
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        summaryLabel.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        // （light 6.11 / dark 9.99 双达标，AstHandoverLog 先例同款）
        summaryLabel.setForeground(theme().getTextRegular());
        body.add(summaryLabel, BorderLayout.NORTH);
        rowsPanel.setLayout(new javax.swing.BoxLayout(rowsPanel, javax.swing.BoxLayout.Y_AXIS));
        rowsPanel.setOpaque(false);
        JScrollPane sp = new JScrollPane(rowsPanel);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        body.add(sp, BorderLayout.CENTER);
        card.setContent(body);
        setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);
        syncSummary();
        renderRows();
    }

    // ==================== 数据与过滤 ====================

    /**
     * 全量写入呼叫（重建行区 + 统计；按实例身份去重——重复实例一行镜像双计是身份语义
     * 冲突，静默丢弃后者，审查 A5）。
     *
     * @param newCalls 呼叫（可为空数组；含 null 抛 IllegalArgumentException）
     * @return this（链式）
     */
    public AstAndonBoard setCalls(AndonCall... newCalls) {
        if (newCalls == null) throw new IllegalArgumentException("calls must not be null");
        java.util.Set<AndonCall> unique = new java.util.LinkedHashSet<AndonCall>();
        for (AndonCall c : newCalls) {
            if (c == null) throw new IllegalArgumentException("call must not be null");
            unique.add(c);
        }
        calls.clear();
        calls.addAll(unique);
        syncSummary();
        renderRows();
        return this;
    }

    /** @return 呼叫总数（全量，不受过滤影响） */
    public int getCallCount() { return calls.size(); }

    /**
     * 追加一条呼叫（W7-T2 增量口）：null IAE 与 setCalls 同源；重复实例静默丢弃
     * （一行镜像双计是身份语义冲突——setCalls 同口径）。统计头同步、新行按当前过滤
     * 视图入列。程序灌入≠状态迁移——<b>不触发</b> onCallChanged（该回调为流转矩阵
     * 专属；与 Transfer.setData 同口径）。
     *
     * @param c 呼叫
     * @return this（链式）
     * @throws IllegalArgumentException c 为 null
     */
    public AstAndonBoard addCall(AndonCall c) {
        if (c == null) throw new IllegalArgumentException("call must not be null");
        if (calls.contains(c)) return this;   // 重复实例静默丢弃（setCalls 同口径）
        calls.add(c);
        syncSummary();
        renderRows();
        return this;
    }

    /**
     * 按状态计数（全量口径）。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return 该状态呼叫数
     */
    public int getCountByStatus(CallStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        int n = 0;
        for (AndonCall c : calls) {
            if (c.status == s) n++;
        }
        return n;
    }

    /**
     * 按状态取呼叫列表（全量口径快照）。
     *
     * @param s 状态，null 抛 IllegalArgumentException
     * @return 该状态呼叫副本列表
     */
    public List<AndonCall> getCallsByStatus(CallStatus s) {
        if (s == null) throw new IllegalArgumentException("status must not be null");
        List<AndonCall> out = new ArrayList<AndonCall>();
        for (AndonCall c : calls) {
            if (c.status == s) out.add(c);
        }
        return out;
    }

    /**
     * 指定呼叫当前状态（未知实例返回 null）。
     *
     * @param c 呼叫
     * @return 状态；不在面板内或 null 入参返回 null
     */
    public CallStatus getStatus(AndonCall c) {
        if (c == null || !calls.contains(c)) return null;
        return c.status;
    }

    /**
     * 状态过滤视图（行区仅显示可见状态；统计恒全量）。空数组与 null 同义 = 显示全部
     * （要全隐藏请传一个恒不匹配的状态组合——语义申报，审查 A7）；元素 null 抛
     * IllegalArgumentException（与 setCalls 口径一致）。
     *
     * @param visible 可见状态集，null 清除过滤
     * @return this（链式）
     */
    public AstAndonBoard statusFilter(CallStatus... visible) {
        if (visible != null) {
            for (CallStatus s : visible) {
                if (s == null) throw new IllegalArgumentException("status must not be null");
            }
        }
        this.statusFilter = visible == null || visible.length == 0 ? null : visible.clone();
        renderRows();
        return this;
    }

    /** 呼叫在过滤视图内是否可见。 */
    private boolean visibleInFilter(AndonCall c) {
        if (statusFilter == null) return true;
        for (CallStatus s : statusFilter) {
            if (c.status == s) return true;
        }
        return false;
    }

    /** 语言切换：统计头与行区按新语言重建（批二十四 V2）。 */
    @Override
    protected void onLocaleUpdated(java.util.Locale oldLocale, java.util.Locale newLocale) {
        super.onLocaleUpdated(oldLocale, newLocale);
        syncSummary();
        renderRows();
    }

    /** 统计头刷新（全量口径）。 */
    private void syncSummary() {
        summaryLabel.setText(AstMessages.getFmt("andon.summary",
                getCountByStatus(CallStatus.OPEN),
                getCountByStatus(CallStatus.RESPONDING),
                getCountByStatus(CallStatus.RESOLVED),
                getCountByStatus(CallStatus.ESCALATED)));
    }

    // ==================== 流转 API ====================

    /**
     * 响应呼叫（OPEN→RESPONDING；落响应人）。
     *
     * @param c 呼叫（须在面板内）
     * @param responder 响应人，null/空或呼叫非 OPEN 返回 false
     * @return true 迁移成功（回调已触发）
     */
    public boolean respond(AndonCall c, String responder) {
        if (c == null || responder == null || responder.trim().isEmpty()
                || !calls.contains(c) || c.status != CallStatus.OPEN) {
            return false;
        }
        c.responder = responder;
        return transition(c, CallStatus.RESPONDING);
    }

    /**
     * 解决呼叫（RESPONDING→RESOLVED）。
     *
     * @param c 呼叫
     * @return true 迁移成功
     */
    public boolean resolve(AndonCall c) {
        if (c == null || !calls.contains(c) || c.status != CallStatus.RESPONDING) {
            return false;
        }
        return transition(c, CallStatus.RESOLVED);
    }

    /**
     * 升级呼叫（OPEN/RESPONDING→ESCALATED）。
     *
     * @param c 呼叫
     * @return true 迁移成功
     */
    public boolean escalate(AndonCall c) {
        if (c == null || !calls.contains(c)
                || (c.status != CallStatus.OPEN && c.status != CallStatus.RESPONDING)) {
            return false;
        }
        return transition(c, CallStatus.ESCALATED);
    }

    /** 状态迁移落地（校验已过）：置状态 + 重建行区统计 + 回调。 */
    private boolean transition(AndonCall c, CallStatus to) {
        CallStatus from = c.status;
        c.status = to;
        syncSummary();
        renderRows();
        if (onCallChanged != null) onCallChanged.onCallChanged(c, from, to);
        return true;
    }

    /**
     * 设当前用户（行内「响应」钮以此落 responder；未设用 i18n 默认标识）。
     *
     * @param user 用户名；null/空清除（回落默认标识）
     */
    public void setCurrentUser(String user) {
        this.currentUser = user == null || user.trim().isEmpty() ? null : user.trim();
    }

    /** @return 当前用户（null = 未设） */
    public String getCurrentUser() { return currentUser; }

    /**
     * 设迁移回调（合法迁移才触发；null 清除）。
     *
     * @param l 回调
     */
    public void setOnCallChanged(CallListener l) {
        this.onCallChanged = l;
    }

    // ==================== 行渲染 ====================

    /** 行区重建（过滤视图 + 空态 + 按状态显隐的操作钮）。 */
    private void renderRows() {
        rowsPanel.removeAll();
        List<AndonCall> visible = new ArrayList<AndonCall>();
        for (AndonCall c : calls) {
            if (visibleInFilter(c)) visible.add(c);
        }
        if (visible.isEmpty()) {
            rowsPanel.add(new AstEmpty());
        } else {
            for (AndonCall c : visible) {
                rowsPanel.add(buildRow(c));
            }
        }
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    /** 单呼叫行：[类型 tag][状态 tag] 工位(产线) 描述 ··· 时间/响应人 [操作钮]。 */
    private JComponent buildRow(final AndonCall c) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        // 头部：双 tag + 工位产线
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        head.setOpaque(false);
        head.add(new AstTag(typeText(c.type), typeTagType(c.type), false));
        head.add(new AstTag(statusText(c.status), statusTagType(c.status), false));
        JLabel station = new JLabel(c.station + (c.line == null || c.line.isEmpty() ? "" : " · " + c.line));
        station.setFont(theme().getFontBase().deriveFont(java.awt.Font.BOLD));
        station.setForeground(theme().getTextPrimary());
        head.add(station);
        row.add(head, BorderLayout.CENTER);
        // 尾部：描述/时间/响应人 + 操作钮
        JPanel tail = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tail.setOpaque(false);
        if (c.description != null && !c.description.isEmpty()) {
            tail.add(infoLabel(c.description));
        }
        if (c.time != null && !c.time.isEmpty()) {
            tail.add(infoLabel(c.time));
        }
        if (c.responder != null && !c.responder.isEmpty()) {
            tail.add(infoLabel(AstMessages.getFmt("andon.responder-fmt", c.responder)));
        }
        appendActionButtons(tail, c);
        row.add(tail, BorderLayout.EAST);
        row.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, theme().getBorderBase()),
                javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        return row;
    }

    /** 行内操作钮按状态显隐：OPEN=[响应][升级]；RESPONDING=[解决][升级]；终态无。 */
    private void appendActionButtons(JPanel tail, final AndonCall c) {
        if (c.status == CallStatus.OPEN) {
            tail.add(actionButton(AstMessages.get("andon.btn-respond"), new Runnable() {
                public void run() {
                    // 响应人 = 注入的当前用户，未设用默认标识（落按钮文案是数据语义错误——审查 A4）
                    respond(c, currentUser != null ? currentUser
                            : AstMessages.get("andon.responder-default"));
                }
            }));
            tail.add(actionButton(AstMessages.get("andon.btn-escalate"), new Runnable() {
                public void run() { escalate(c); }
            }));
        } else if (c.status == CallStatus.RESPONDING) {
            tail.add(actionButton(AstMessages.get("andon.btn-resolve"), new Runnable() {
                public void run() { resolve(c); }
            }));
            tail.add(actionButton(AstMessages.get("andon.btn-escalate"), new Runnable() {
                public void run() { escalate(c); }
            }));
        }
    }

    /** 操作小钮（textStyle）。 */
    private AstButton actionButton(String text, final Runnable action) {
        AstButton b = new AstButton(text, AstButton.Type.DEFAULT, false);
        b.setTextStyle(true);
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
        return b;
    }

    /** 次要信息标签。 */
    private JLabel infoLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(theme().getFontBase());
        // W18-T1 清偿：textSecondary 在 light 卡面 3.08 不达 AA 禁用 → textRegular
        l.setForeground(theme().getTextRegular());
        return l;
    }

    /** 类型名（i18n）。 */
    private static String typeText(CallType t) {
        switch (t) {
            case QUALITY: return AstMessages.get("andon.type.quality");
            case MATERIAL: return AstMessages.get("andon.type.material");
            case HELP: return AstMessages.get("andon.type.help");
            case EQUIPMENT:
            default: return AstMessages.get("andon.type.equipment");
        }
    }

    /** 类型→tag 色档。 */
    private static AstTag.Type typeTagType(CallType t) {
        switch (t) {
            case QUALITY: return AstTag.Type.DANGER;
            case MATERIAL: return AstTag.Type.INFO;
            case HELP: return AstTag.Type.PRIMARY;
            case EQUIPMENT:
            default: return AstTag.Type.WARNING;
        }
    }

    /** 状态名（i18n）。 */
    private static String statusText(CallStatus s) {
        switch (s) {
            case RESPONDING: return AstMessages.get("andon.status.responding");
            case RESOLVED: return AstMessages.get("andon.status.resolved");
            case ESCALATED: return AstMessages.get("andon.status.escalated");
            case OPEN:
            default: return AstMessages.get("andon.status.open");
        }
    }

    /** 状态→tag 色档。 */
    private static AstTag.Type statusTagType(CallStatus s) {
        switch (s) {
            case RESPONDING: return AstTag.Type.PRIMARY;
            case RESOLVED: return AstTag.Type.SUCCESS;
            case ESCALATED: return AstTag.Type.DANGER;
            case OPEN:
            default: return AstTag.Type.WARNING;
        }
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
     * 自检（批十七 RED 先行——renderRows 留桩跑红后转绿）：构造/AndonCall IAE/setCalls 与
     * 统计计数/过滤视图/流转矩阵（合法三路 + 非法拒绝六路）/响应人落位/回调 from-to/
     * 行内按钮显隐/空态/双主题烟雾。EDT 岛。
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
        System.out.println("AstAndonBoard self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        boolean threw;

        // ---- ① 构造与 AndonCall IAE ----
        threw = false;
        try { new AstAndonBoard(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstAndonBoard(null) 应 IAE";
        threw = false;
        try { new AstAndonBoard(" "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstAndonBoard(空白) 应 IAE";
        threw = false;
        try { new AndonCall(null, "T3"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AndonCall(null,·) 应 IAE";
        threw = false;
        try { new AndonCall(CallType.HELP, " "); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AndonCall(·,空白) 应 IAE";
        AndonCall probe = new AndonCall(CallType.EQUIPMENT, "T3").line("L1")
                .description("主轴异响").reporter("张三").time("14:02");
        assert probe.getStatus() == CallStatus.OPEN && probe.getResponder() == null
                : "新呼叫默认 OPEN 无响应人";

        // ---- ② setCalls + 统计计数 ----
        AstAndonBoard board = new AstAndonBoard("一号产线 安灯");
        assert board.getCallCount() == 0 : "默认空";
        threw = false;
        try { board.setCalls(new AndonCall(CallType.HELP, "T1"), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCalls 含 null 应 IAE";
        AndonCall a = new AndonCall(CallType.EQUIPMENT, "T3").line("L1").time("14:02");
        AndonCall b = new AndonCall(CallType.QUALITY, "T4").line("L1");
        AndonCall c = new AndonCall(CallType.MATERIAL, "T5").line("L1");
        AndonCall d = new AndonCall(CallType.HELP, "T6").line("L1");
        board.setCalls(a, b, c, d);
        assert board.getCallCount() == 4 : "四呼叫";
        assert board.getCountByStatus(CallStatus.OPEN) == 4 : "全 OPEN";
        assert board.getStatus(a) == CallStatus.OPEN && board.getStatus(null) == null
                : "getStatus 口径";
        AndonCall ghost = new AndonCall(CallType.HELP, "T9");
        assert board.getStatus(ghost) == null : "面板外实例状态 null";

        // ---- ③ 行装配 + 按钮显隐 ----
        assert countDescendants(board.rowsPanel, AstTag.class) == 8 : "四行各双 tag, got "
                + countDescendants(board.rowsPanel, AstTag.class);
        assert countDescendants(board.rowsPanel, AstButton.class) == 8 : "四 OPEN 行各两钮, got "
                + countDescendants(board.rowsPanel, AstButton.class);

        // ---- ④ 流转矩阵：合法三路 ----
        final List<String> events = new ArrayList<String>();
        board.setOnCallChanged(new CallListener() {
            public void onCallChanged(AndonCall call, CallStatus from, CallStatus to) {
                events.add(from + "->" + to);
            }
        });
        assert board.respond(a, "王工") : "OPEN→RESPONDING 应成功";
        assert a.getStatus() == CallStatus.RESPONDING && "王工".equals(a.getResponder())
                : "响应人落位";
        assert board.resolve(a) : "RESPONDING→RESOLVED 应成功";
        assert board.escalate(b) : "OPEN→ESCALATED 应成功";
        assert events.equals(Arrays.asList("OPEN->RESPONDING", "RESPONDING->RESOLVED", "OPEN->ESCALATED"))
                : "回调序列, got " + events;
        // 非法六路：false 不回调不变更
        int eventsBefore = events.size();
        assert !board.resolve(b) : "ESCALATED 终态 resolve 应拒绝";
        assert !board.respond(b, "x") : "ESCALATED 终态 respond 应拒绝";
        assert !board.resolve(c) : "OPEN 直接 resolve 应拒绝";
        assert !board.respond(a, "x") : "RESOLVED respond 应拒绝";
        assert !board.escalate(a) : "RESOLVED escalate 应拒绝";
        assert !board.respond(ghost, "x") && !board.resolve(ghost) && !board.escalate(ghost)
                : "面板外实例全拒绝";
        assert !board.respond(d, null) && !board.respond(d, " ") : "响应人 null/空拒绝";
        assert events.size() == eventsBefore : "非法迁移不得回调";
        assert board.getCountByStatus(CallStatus.OPEN) == 2
                && board.getCountByStatus(CallStatus.RESPONDING) == 0
                && board.getCountByStatus(CallStatus.RESOLVED) == 1
                && board.getCountByStatus(CallStatus.ESCALATED) == 1 : "统计随流转刷新";
        assert board.getCallsByStatus(CallStatus.RESOLVED).equals(Arrays.asList(a)) : "按态取列表";

        // ---- ⑤ 状态显隐按钮 + 过滤视图 ----
        board.setCalls(a, b, c, d);
        // a=RESOLVED b=ESCALATED c,d=OPEN（重建后状态保留——同一实例）
        int btnsNow = countDescendants(board.rowsPanel, AstButton.class);
        assert btnsNow == 4 : "两 OPEN 行各两钮（终态行无钮）, got " + btnsNow;
        assert board.respond(c, "李工");
        // c=RESPONDING：[解决][升级] 两钮
        board.statusFilter(CallStatus.RESPONDING);
        assert countDescendants(board.rowsPanel, AstTag.class) == 2 : "过滤后单行双 tag";
        board.statusFilter((CallStatus[]) null);
        assert countDescendants(board.rowsPanel, AstTag.class) == 8 : "清过滤恢复全量";
        board.setCalls();
        assert board.getCallCount() == 0 && findDescendant(board.rowsPanel, AstEmpty.class) != null
                : "空数据空态";

        // ---- ⑤b 复审补测（批二十）：重复实例去重 / currentUser / statusFilter IAE ----
        board.setCalls(a, a, b);
        assert board.getCallCount() == 2 : "重复实例静默去重（审查 A5）, got " + board.getCallCount();
        AndonCall fresh = new AndonCall(CallType.HELP, "T7");
        board.setCalls(fresh);
        board.setCurrentUser("  ");
        assert board.getCurrentUser() == null : "空白 currentUser 清除";
        board.setCurrentUser("赵六");
        assert board.respond(fresh, board.getCurrentUser() == null ? "?" : board.getCurrentUser())
                && "赵六".equals(fresh.getResponder()) : "currentUser 落 responder（审查 A4）";
        threw = false;
        try { board.statusFilter(CallStatus.OPEN, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "statusFilter 含 null 应 IAE（审查 A7）";
        board.statusFilter((CallStatus[]) null);
        board.setCurrentUser(null);

        // ---- ⑤c W7-T2（2026-11-12）addCall：追加入列 + onCallChanged 不触发 ----
        AstAndonBoard inc = new AstAndonBoard("增量安灯");
        AndonCall i1 = new AndonCall(CallType.EQUIPMENT, "T1").line("L1");
        AndonCall i2 = new AndonCall(CallType.QUALITY, "T2").line("L1");
        inc.setCalls(i1);
        final int[] incChanged = {0};
        inc.setOnCallChanged(new CallListener() {
            public void onCallChanged(AndonCall call, CallStatus f, CallStatus t) { incChanged[0]++; }
        });
        inc.addCall(i2);
        assert inc.getCallCount() == 2 : "addCall 后计数+1, got " + inc.getCallCount();
        assert inc.getStatus(i2) == CallStatus.OPEN : "新呼叫 OPEN";
        assert countDescendants(inc.rowsPanel, AstTag.class) == 4
                : "两行各双 tag（新呼叫入列）, got "
                + countDescendants(inc.rowsPanel, AstTag.class);
        assert inc.getCountByStatus(CallStatus.OPEN) == 2 : "统计随 addCall 刷新";
        // 变异抽查靶：addCall 误触 onCallChanged → 本断言红（程序灌入≠状态迁移）
        assert incChanged[0] == 0 : "addCall 不得触发 onCallChanged, got " + incChanged[0];
        // 重复实例静默丢弃（setCalls 同口径）且仍不触发
        inc.addCall(i2);
        assert inc.getCallCount() == 2 && incChanged[0] == 0 : "重复实例静默丢弃且不触发";
        threw = false;
        try { inc.addCall(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addCall(null) 应 IAE";
        // 过滤视图联动：数据入列、可见性按过滤口径
        inc.statusFilter(CallStatus.RESPONDING);
        AndonCall i3 = new AndonCall(CallType.HELP, "T3");
        inc.addCall(i3);
        assert inc.getCallCount() == 3 : "过滤态 addCall 数据仍入列";
        assert countDescendants(inc.rowsPanel, AstTag.class) == 0
                : "OPEN 呼叫在 RESPONDING 过滤视图下不可见";
        inc.statusFilter((CallStatus[]) null);
        assert countDescendants(inc.rowsPanel, AstTag.class) == 6 : "清过滤后三行各双 tag";

        // ---- ⑥ 双主题烟雾 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                AstAndonBoard smoke = new AstAndonBoard("烟雾");
                smoke.setCalls(new AndonCall(CallType.EQUIPMENT, "T1").description("d"));
                // W18-T1 清偿钉：摘要行/行内次要信息墨色（textSecondary light 卡面 3.08
                // 不达 AA 禁用——textRegular 双主题达标）
                assertContrast(theme().getTextRegular(), theme().getOverlaySurface(),
                        "andon 次级文字墨色", 4.5f);
                smoke.setSize(360, 260);
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        360, 260, java.awt.image.BufferedImage.TYPE_INT_ARGB);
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
        AstAndonBoard host = new AstAndonBoard("自检");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 重量级自检（含按钮动画通道 + EDT）显式退出——库内既定口径
    }
}
