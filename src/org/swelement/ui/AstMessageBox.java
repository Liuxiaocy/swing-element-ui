package org.swelement.ui;

import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.util.LinkedList;
import java.util.Queue;

/**
 * 消息盒子（简化版对话框）—— 5 种类型图标，alert/confirm 两种风格：
 *   AstMessageBox.alert(frame, MessageBoxType.ERROR, "出错了");       // 单个"确定"按钮
 *   AstMessageBox.confirm(frame, MessageBoxType.QUESTION, "确定删除？", new ConfirmCallback(){ ... });
 */
public class AstMessageBox {
    public enum MessageBoxType { INFO, SUCCESS, WARNING, ERROR, QUESTION }

    public interface ConfirmCallback {
        void onConfirm();
        default void onCancel() { }
    }

    /**
     * W14-T5 输入式消息框回调（ElMessageBox.prompt 对应物）：确认携带输入框当前文本。
     */
    public interface PromptCallback {
        /**
         * 用户确认（确定按钮 / Enter）时回调。
         *
         * @param inputValue 输入框当前文本（非 null，可为空串）
         */
        void onConfirm(String inputValue);
        /**
         * 用户放弃（取消按钮 / × / Esc 关闭）时回调。默认空实现。
         */
        default void onCancel() { }
    }

    /**
     * 信息式警告框（INFO 类型、仅「确定」按钮）。
     *
     * @param owner   宿主窗口
     * @param message 提示正文
     */
    public static void alert(Window owner, String message) { alert(owner, MessageBoxType.INFO, message); }

    /**
     * 警告框：按类型出标题/图标与正文，单「确定」按钮，结果回调忽略。
     *
     * @param owner   宿主窗口（null 抛 IAE）
     * @param type    框类型（标题/图标来源；null 抛 IAE）
     * @param message 提示正文（null 抛 IAE）
     * @throws IllegalArgumentException owner/type/message 为 null
     */
    public static void alert(final Window owner, final MessageBoxType type, final String message) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (message == null) throw new IllegalArgumentException("message must not be null");
        final JComponent body = buildBody(type, message);
        AstDialog.show(owner, titleFor(type), AstMessages.get("messagebox.button.ok"), "", body, new AstDialog.ResultCallback() {
            /**
             * alert 不消费结果（空实现）。
             *
             * @param resultCode 结果码（未使用）
             */
            public void onResult(int resultCode) { /* alert ignores result */ }
        });
    }

    /**
     * 确认框（QUESTION 类型、「确定/取消」双按钮）。
     *
     * @param owner   宿主窗口
     * @param message 提示正文
     * @param cb      结果回调（确认/取消各一路）
     */
    public static void confirm(Window owner, String message, ConfirmCallback cb) {
        confirm(owner, MessageBoxType.QUESTION, message, cb);
    }

    /**
     * 确认框全参入口：确定 → {@code cb.onConfirm()}，其余（取消/关闭）→ 
     * {@code cb.onCancel()}。
     *
     * @param owner   宿主窗口（null 抛 IAE）
     * @param type    框类型（null 抛 IAE）
     * @param message 提示正文（null 抛 IAE）
     * @param cb      结果回调（null 抛 IAE）
     * @throws IllegalArgumentException 任一参数为 null
     */
    public static void confirm(final Window owner, final MessageBoxType type, final String message, final ConfirmCallback cb) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (message == null) throw new IllegalArgumentException("message must not be null");
        if (cb == null) throw new IllegalArgumentException("callback must not be null");
        final JComponent body = buildBody(type, message);
        AstDialog.show(owner, titleFor(type), AstMessages.get("messagebox.button.ok"), AstMessages.get("messagebox.button.cancel"), body, new AstDialog.ResultCallback() {
            /**
             * 结果分发：OK 走 onConfirm，其余走 onCancel。
             *
             * @param resultCode 弹层结果码
             */
            public void onResult(int resultCode) {
                if (resultCode == AstDialog.RESULT_OK) cb.onConfirm();
                else cb.onCancel();
            }
        });
    }

    /**
     * W14-T5 输入式消息框（QUESTION 类型、空初始值）：重命名/输入原因等场景
     * （ElMessageBox.prompt 对应物）。
     *
     * @param owner   宿主窗口（null 抛 IAE）
     * @param message 提示正文（null 抛 IAE）
     * @param cb      结果回调（null 抛 IAE；确认携带输入框文本，见 {@link PromptCallback}）
     * @throws IllegalArgumentException owner/message/cb 为 null
     */
    public static void prompt(Window owner, String message, PromptCallback cb) {
        prompt(owner, MessageBoxType.QUESTION, message, "", cb);
    }

    /**
     * W14-T5 输入式消息框（QUESTION 类型 + 初始值）。
     *
     * @param owner      宿主窗口（null 抛 IAE）
     * @param message    提示正文（null 抛 IAE）
     * @param inputValue 输入框初始文本（null 按空串处理）
     * @param cb         结果回调（null 抛 IAE）
     * @throws IllegalArgumentException owner/message/cb 为 null
     */
    public static void prompt(Window owner, String message, String inputValue, PromptCallback cb) {
        prompt(owner, MessageBoxType.QUESTION, message, inputValue, cb);
    }

    /**
     * W14-T5 输入式消息框全参入口：复用 confirm 卡片形态（AstDialog.show → makeCard）
     * + 输入框（{@link AstInput}）。确定 → {@code cb.onConfirm(输入框当前文本)}（空串也允许确认，
     * V1 不做校验）；取消/× /Esc 关闭 → {@code cb.onCancel()}。标题/图标随 type（confirm 同源）。
     *
     * @param owner      宿主窗口（null 抛 IAE）
     * @param type       框类型（null 抛 IAE）
     * @param message    提示正文（null 抛 IAE）
     * @param inputValue 输入框初始文本（null 按空串处理）
     * @param cb         结果回调（null 抛 IAE）
     * @throws IllegalArgumentException owner/type/message/cb 为 null
     */
    public static void prompt(final Window owner, final MessageBoxType type, final String message,
                              final String inputValue, final PromptCallback cb) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (message == null) throw new IllegalArgumentException("message must not be null");
        if (cb == null) throw new IllegalArgumentException("callback must not be null");
        final String initial = inputValue == null ? "" : inputValue;
        // 卡片形态与 confirm 同源（icon WEST + 正文 CENTER），正文下挂输入框（token 间距）
        final AstInput input = new AstInput("", AstInput.Mode.TEXT);
        input.setText(initial);
        JPanel wrap = new JPanel(new BorderLayout(
                ThemeManager.getCurrent().getSpaceLg(), ThemeManager.getCurrent().getSpaceSm()));
        wrap.setOpaque(false);
        JComponent icon = makeIconPanel(type);
        icon.setPreferredSize(new Dimension(64, 80));
        icon.setMinimumSize(new Dimension(64, 80));
        wrap.add(icon, BorderLayout.WEST);
        JPanel center = new JPanel(new BorderLayout(0, ThemeManager.getCurrent().getSpaceSm()));
        center.setOpaque(false);
        JLabel msg = new JLabel("<html><div style='width:360px;'>" + escapeHtml(message) + "</div></html>", JLabel.LEFT);
        msg.setFont(ThemeManager.getCurrent().getFontBase());
        msg.setForeground(ThemeManager.getCurrent().getTextRegular());
        center.add(msg, BorderLayout.CENTER);
        center.add(input, BorderLayout.SOUTH);
        wrap.add(center, BorderLayout.CENTER);
        AstDialog.show(owner, titleFor(type), AstMessages.get("messagebox.button.ok"),
                AstMessages.get("messagebox.button.cancel"), wrap, new AstDialog.ResultCallback() {
                    /**
                     * 结果分发：OK 走 onConfirm（携带输入框当前文本），其余（取消/× /Esc）走 onCancel。
                     *
                     * @param resultCode 弹层结果码
                     */
                    public void onResult(int resultCode) {
                        if (resultCode == AstDialog.RESULT_OK) cb.onConfirm(input.getText());
                        else cb.onCancel();
                    }
                });
    }

    private static String titleFor(MessageBoxType t) {
        switch (t) {
            case INFO: return AstMessages.get("common.title.info");
            case SUCCESS: return AstMessages.get("common.title.success");
            case WARNING: return AstMessages.get("common.title.warning");
            case ERROR: return AstMessages.get("common.title.error");
            case QUESTION: return AstMessages.get("messagebox.question.title");
        }
        return AstMessages.get("messagebox.title.default");
    }

    /**
     * 供自检使用：生成并返回某种类型的图标面板（打包可见的辅助方法）。
     *
     * @param t 消息框类型
     * @return 对应类型的图标面板组件
     */
    public static JComponent makeIconPanel(MessageBoxType t) { return new IconPanel(t); }

    private static JComponent buildBody(MessageBoxType type, String message) {
        // S2 token 化：BorderLayout 字面 (24,8) → getSpaceLg()/getSpaceSm()（值不变，纯 token 化，R4 裁定）
        JPanel wrap = new JPanel(new BorderLayout(
                ThemeManager.getCurrent().getSpaceLg(), ThemeManager.getCurrent().getSpaceSm()));
        wrap.setOpaque(false);
        JComponent icon = makeIconPanel(type);
        icon.setPreferredSize(new Dimension(64, 80));
        icon.setMinimumSize(new Dimension(64, 80));
        wrap.add(icon, BorderLayout.WEST);
        JLabel msg = new JLabel("<html><div style='width:360px;'>" + escapeHtml(message) + "</div></html>", JLabel.LEFT);
        msg.setFont(ThemeManager.getCurrent().getFontBase());
        msg.setForeground(ThemeManager.getCurrent().getTextRegular());
        wrap.add(msg, BorderLayout.CENTER);
        return wrap;
    }

    private static String escapeHtml(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    // --- Icon panel: 28px 类型图标居中（评审批 D 48→28）---
    static final class IconPanel extends AstDisplayComponent {
        final MessageBoxType type;
        // 评审轻微-13：容器字体走主题 token（原 UIManager LAF 字体残留；图标面板不画
        // 文字，字体仅兜底，统一后杜绝绕开主题的路径）
        IconPanel(MessageBoxType t) { type = t; setFont(theme().getFontBase()); }

        // 评审批 D：图标 48→28（原 48px 占 64×80 面板，比正文抢眼一倍；EP 24-28）
        @Override public Dimension getPreferredSize() { return new Dimension(64, 48); }
        @Override public Dimension getMinimumSize() { return new Dimension(64, 48); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            int cx = getWidth() / 2;
            int topY = (getHeight() - 28) / 2;
            // WCAG 1.4.11 豁免：类型图标为实心语义色徽章家族（AstBadge/AstTag 同族例外），
            // 类型信息由对话框正文文字承载；圆内白色符号为矢量图形非文字。
            // INFO/SUCCESS/WARNING/ERROR：AstIcon 矢量整绘（实心类型色圆底/三角 + 白色符号），
            // 替代原「实心圆 + i/√/!/× drawString 字形」；评审批 D 图标 48→28，
            // WARNING 为实心三角（Element WarningFilled 同构）。
            if (type == MessageBoxType.QUESTION) {
                // QUESTION：保留实心类型色圆底（Element QuestionFilled 视觉），
                // 白色问号用 AstIcon.Type.QUESTION（细圆环 + ?）叠绘于圆心。
                Color bg = colorFor(type);
                Color fg = pickTextColorForBg(bg);
                assertContrast(fg, bg, "AstMessageBox icon "+type);
                Ellipse2D circ = new Ellipse2D.Float(cx - 14, topY, 28, 28);
                g2.setColor(bg); g2.fill(circ);
                g2.setColor(new Color(255, 255, 255, 60));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(circ);
                Graphics2D qg = (Graphics2D) g2.create();
                qg.translate(cx - 8, topY + 6);
                AstIcon.paintIcon(qg, AstIcon.Type.QUESTION, fg, 16, 0f);
                qg.dispose();
            } else {
                Graphics2D ig = (Graphics2D) g2.create();
                ig.translate(cx - 14, topY);
                AstIcon.paintIcon(ig, typeIcon(type), colorFor(type), 28, 0f);
                ig.dispose();
            }
            g2.dispose();
        }

        Color colorFor(MessageBoxType t) {
            switch (t) {
                case INFO: return theme().getInfo();   // S-7：INFO 语义色统一 info 灰（与 AstAlert/AstMessage 同语）
                case QUESTION: return theme().getPrimary();   // QUESTION 保留 primary（Element Question 惯例）
                case SUCCESS: return theme().getSuccess();
                case WARNING: return theme().getWarning();
                case ERROR: return theme().getDanger();
            }
            return theme().getInfo();
        }
        /**
         * 对话框类型 → AstIcon 矢量图标（替代原 i/√/!/×/? 字符串字形）。
         *
         * @param t 对话框类型
         * @return 对应的 {@link AstIcon.Type}
         */
        static AstIcon.Type typeIcon(MessageBoxType t) {
            switch (t) {
                case INFO: return AstIcon.Type.INFO;
                case SUCCESS: return AstIcon.Type.SUCCESS;
                case WARNING: return AstIcon.Type.WARNING;
                case ERROR: return AstIcon.Type.ERROR;
                case QUESTION: return AstIcon.Type.QUESTION;
            }
            return AstIcon.Type.INFO;
        }

        @Override protected void selfCheck() { }
    }

    // --- Helpers for self-check (same as AstDialog helpers; duplicated here for independent self-check main) ---
    private static Component findChildByText(Container c, String text) {
        if (c == null || text == null) return null;
        Queue<Container> q = new LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof JLabel) { if (text.equals(((JLabel) ch).getText())) return ch; }
                else if (ch instanceof AstButton) { if (text.equals(((AstButton) ch).getText())) return ch; }
                else if (ch instanceof AbstractButton) { if (text.equals(((AbstractButton) ch).getText())) return ch; }
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return null;
    }
    private static Component firstPanelChild(Container c) {
        if (c == null) return null;
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container && ((Container) ch).getComponentCount() > 0) return ch;
        }
        return null;
    }
    /** 自检辅助：BFS 找卡片内的 {@link AstInput}（prompt 输入框回读用）。 */
    private static AstInput findInput(Container c) {
        if (c == null) return null;
        Queue<Container> q = new LinkedList<Container>(); q.add(c);
        while (!q.isEmpty()) {
            Container cur = q.poll();
            for (int i = 0; i < cur.getComponentCount(); i++) {
                Component ch = cur.getComponent(i);
                if (ch instanceof AstInput) return (AstInput) ch;
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return null;
    }
    private static void clickComponent(Component c) {
        if (c == null) return;
        if (c instanceof AbstractButton) { ((AbstractButton) c).doClick(); return; }
        int x = Math.min(10, c.getWidth()/2);
        int y = Math.min(10, c.getHeight()/2);
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
        try { Thread.sleep(15); } catch (Throwable ignore) {}
    }

    static void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        boolean threw = false;
        try { AstMessageBox.alert(null, AstMessageBox.MessageBoxType.INFO, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null owner alert"; threw = false;
        try { AstMessageBox.alert(new JFrame(), null, "x"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null type alert"; threw = false;
        try { AstMessageBox.alert(new JFrame(), AstMessageBox.MessageBoxType.INFO, null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null msg alert"; threw = false;
        try { AstMessageBox.confirm(new JFrame(), "y", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null cb confirm";
        // Now test actual dialogs
        final Throwable[] err = {null};
        final int[] cb = {0, 0};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            final JFrame jf = new JFrame("MsgBox self-check"); jf.setSize(800, 600); jf.setVisible(true);
            try {
            // AstAlert ERROR → click 确定
            AstMessageBox.alert(jf, AstMessageBox.MessageBoxType.ERROR, "发生错误");
            AwaitUtil.edtAwait(() -> { Component g0 = jf.getGlassPane(); if (g0 == null) return false; Component card0 = firstPanelChild((Container) g0); return card0 != null && findChildByText((Container) card0, AstMessages.get("messagebox.button.ok")) != null; }, 3000, "messagebox card with ok button shown");
            Component gp = jf.getGlassPane(); assert gp != null && gp.isVisible();
            Component card = firstPanelChild((Container) gp);
            Component ok = findChildByText((Container) card, AstMessages.get("messagebox.button.ok"));
            clickComponent(ok);
            try { Thread.sleep(300); } catch (InterruptedException ignore) {}
            // Confirm QUESTION → click 取消
            AstMessageBox.confirm(jf, AstMessageBox.MessageBoxType.QUESTION, "确认删除？", new ConfirmCallback() {
                /**
                 * 自检探针：确认计数。
                 */
                public void onConfirm() { cb[0]++; }
                /**
                 * 自检探针：取消计数。
                 */
                public void onCancel() { cb[1]++; }
            });
            AwaitUtil.edtAwait(() -> { Component g0 = jf.getGlassPane(); if (g0 == null) return false; Component card0 = firstPanelChild((Container) g0); return card0 != null && findChildByText((Container) card0, AstMessages.get("messagebox.button.cancel")) != null; }, 3000, "messagebox card with cancel button shown");
            card = firstPanelChild((Container) jf.getGlassPane());
            Component cancel = findChildByText((Container) card, AstMessages.get("messagebox.button.cancel"));
            clickComponent(cancel);
            AwaitUtil.edtAwait(() -> cb[1] == 1, 3000, "onCancel fired once");
            assert cb[1] == 1 : "onCancel should fire once";
            // Confirm INFO default type → click 确定 → onConfirm fires
            AstMessageBox.confirm(jf, "ok?", new ConfirmCallback() { public void onConfirm() { cb[0]++; }});
            AwaitUtil.edtAwait(() -> { Component g0 = jf.getGlassPane(); if (g0 == null) return false; Component card0 = firstPanelChild((Container) g0); return card0 != null && findChildByText((Container) card0, AstMessages.get("messagebox.button.ok")) != null; }, 3000, "messagebox card with ok button shown");
            card = firstPanelChild((Container) jf.getGlassPane());
            Component ok2 = findChildByText((Container) card, AstMessages.get("messagebox.button.ok"));
            clickComponent(ok2);
            AwaitUtil.edtAwait(() -> cb[0] == 1, 3000, "onConfirm fired once");
            assert cb[0] == 1 : "onConfirm should fire once; actual="+cb[0];

            // Off-screen paint icon panels for all 5 types
            for (MessageBoxType t : MessageBoxType.values()) {
                JComponent icon = AstMessageBox.makeIconPanel(t);
                icon.setSize(64, 80); icon.doLayout();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(64, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                try { icon.paint(gg); } finally { gg.dispose(); }
                int center = img.getRGB(32, 40);
                int ca = (center >>> 24) & 0xFF;
                assert ca >= 120 : "icon bg opaque enough for type="+t+"; alpha="+ca;
                // ---- S-7：INFO 图标主色采样 == info token（渲染级），且不再出现 primary 墨 ----
                if (t == MessageBoxType.INFO) {
                    IconPanel ip = (IconPanel) icon;
                    Color infoTok = ThemeManager.getCurrent().getInfo();
                    assert ip.colorFor(t).getRGB() == infoTok.getRGB()
                            : "S-7 INFO colorFor 应为 info token, got " + ip.colorFor(t);
                    int infoHits = 0, primaryHits = 0;
                    Color pr = ThemeManager.getCurrent().getPrimary();
                    for (int y = 0; y < 80; y++) for (int x = 0; x < 64; x++) {
                        Color p = new Color(img.getRGB(x, y), true);
                        if (((p.getRGB() >>> 24) & 0xFF) < 120) continue;
                        int di = Math.abs(p.getRed()-infoTok.getRed()) + Math.abs(p.getGreen()-infoTok.getGreen())
                                + Math.abs(p.getBlue()-infoTok.getBlue());
                        if (di <= 60) infoHits++;
                        int dp = Math.abs(p.getRed()-pr.getRed()) + Math.abs(p.getGreen()-pr.getGreen())
                                + Math.abs(p.getBlue()-pr.getBlue());
                        if (dp <= 60) primaryHits++;
                    }
                    assert infoHits > 300 : "S-7 INFO 图标应以 info token 主色渲染, hits=" + infoHits
                            + "（评审批 D 图标 48→28 后阈值 500→300）";
                    assert primaryHits == 0
                            : "S-7 INFO 图标不得残留 primary 墨（回归守卫）, hits=" + primaryHits;
                }
            }
            } finally {
                // 断言失败也必须 dispose：可见窗口（非 daemon AWT 线程）会挂住 JVM（批量自检 rc=124）
                jf.dispose();
            }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- P1-E i18n 探针：标题迁移资源包；EN 下 titleFor 取英文（V1 语义：新取值生效）----
        java.util.Locale savedLoc = AstMessages.getLocale();
        AstMessages.setLocale(java.util.Locale.ENGLISH);
        try {
            assert "Error".equals(titleFor(MessageBoxType.ERROR))
                    : "EN titleFor(ERROR)=" + titleFor(MessageBoxType.ERROR);
            assert "Info".equals(titleFor(MessageBoxType.INFO))
                    : "EN titleFor(INFO)=" + titleFor(MessageBoxType.INFO);
        } finally {
            AstMessages.setLocale(savedLoc);
        }
        assert "错误".equals(titleFor(MessageBoxType.ERROR))
                : "恢复 zh 后 titleFor(ERROR)=" + titleFor(MessageBoxType.ERROR);

        // ---- W14-T5 prompt：输入式消息框（复用 confirm 卡片形态 + 输入框）——
        //      显示→回填初始值→改输入→确认回调带值；取消走 onCancel；IAE 守卫。----
        final Throwable[] perr = {null};
        final int[] pok = {0};
        final String[] pval = {null};
        final int[] pcancel = {0};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            final JFrame pf = new JFrame("MsgBox prompt");
            try {
                pf.setSize(800, 600); pf.setVisible(true);
                // 确认路径：回调携带输入框当前文本
                AstMessageBox.prompt(pf, "请输入名称", "初始值", new PromptCallback() {
                    public void onConfirm(String inputValue) { pok[0]++; pval[0] = inputValue; }
                    public void onCancel() { pcancel[0] += 100; }
                });
                AwaitUtil.edtAwait(() -> {
                    Component g0 = pf.getGlassPane();
                    if (!(g0 instanceof Container)) return false;
                    Component c0 = firstPanelChild((Container) g0);
                    return c0 != null && findChildByText((Container) c0, AstMessages.get("messagebox.button.ok")) != null;
                }, 3000, "prompt card with ok button shown");
                Component pcard = firstPanelChild((Container) pf.getGlassPane());
                AstInput pinput = findInput((Container) pcard);
                assert pinput != null : "prompt 应含输入框";
                assert "初始值".equals(pinput.getText()) : "初始值应回填, got " + pinput.getText();
                pinput.setText("新输入");
                clickComponent(findChildByText((Container) pcard, AstMessages.get("messagebox.button.ok")));
                AwaitUtil.edtAwait(() -> pok[0] == 1, 3000, "prompt onConfirm fired");
                assert "新输入".equals(pval[0]) : "onConfirm 应携带输入框文本, got " + pval[0];
                try { Thread.sleep(300); } catch (InterruptedException ignore) {}   // 前卡淡出收口余量
                // 取消路径：onCancel；null 初始值按空串回填
                AstMessageBox.prompt(pf, MessageBoxType.QUESTION, "再输入一次", null, new PromptCallback() {
                    public void onConfirm(String inputValue) { pok[0] += 10; }
                    public void onCancel() { pcancel[0]++; }
                });
                AwaitUtil.edtAwait(() -> {
                    Component g0 = pf.getGlassPane();
                    if (!(g0 instanceof Container)) return false;
                    Component c0 = firstPanelChild((Container) g0);
                    return c0 != null && findChildByText((Container) c0, AstMessages.get("messagebox.button.cancel")) != null;
                }, 3000, "prompt cancel card shown");
                pcard = firstPanelChild((Container) pf.getGlassPane());
                pinput = findInput((Container) pcard);
                assert pinput != null && "".equals(pinput.getText()) : "null 初始值应按空串处理, got "
                        + (pinput == null ? "null" : pinput.getText());
                clickComponent(findChildByText((Container) pcard, AstMessages.get("messagebox.button.cancel")));
                AwaitUtil.edtAwait(() -> pcancel[0] == 1, 3000, "prompt onCancel fired");
                assert pok[0] == 1 : "取消不应触发 onConfirm, got " + pok[0];
                try { Thread.sleep(300); } catch (InterruptedException ignore) {}
                // IAE 守卫（confirm 同口径）
                boolean pthrew = false;
                try { AstMessageBox.prompt(null, "x", new PromptCallback() { public void onConfirm(String v) { } }); } catch (IllegalArgumentException iae) { pthrew = true; }
                assert pthrew : "prompt null owner IAE"; pthrew = false;
                try { AstMessageBox.prompt(pf, null, "x", "", new PromptCallback() { public void onConfirm(String v) { } }); } catch (IllegalArgumentException iae) { pthrew = true; }
                assert pthrew : "prompt null type IAE"; pthrew = false;
                try { AstMessageBox.prompt(pf, MessageBoxType.QUESTION, null, "", new PromptCallback() { public void onConfirm(String v) { } }); } catch (IllegalArgumentException iae) { pthrew = true; }
                assert pthrew : "prompt null message IAE"; pthrew = false;
                try { AstMessageBox.prompt(pf, MessageBoxType.QUESTION, "x", "", null); } catch (IllegalArgumentException iae) { pthrew = true; }
                assert pthrew : "prompt null cb IAE";
            } finally {
                if (pf != null) { try { pf.dispose(); } catch (Throwable ignore) { } }
            }
        }}); } catch (Throwable t) { perr[0] = t; }
        if (perr[0] != null) throw new RuntimeException(perr[0]);

        System.out.println("AstMessageBox self-check OK");
    }
    /**
     * 自检入口：执行类级 {@code selfCheck}。
     */
    public static void main(String[] args) { selfCheck(); }
}
