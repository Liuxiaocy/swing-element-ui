package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Mentions 提及输入（F8 · 2026-10-29）——`@` 触发弹人选列表、键盘/鼠标选择、插入高亮提及。
 *
 * <pre>
 * AstMentions mentions = new AstMentions();
 * mentions.setItems("张三", "李四", "王五");
 * mentions.addMentionListener(names -> notify(names));
 * panel.add(mentions);
 * </pre>
 *
 * <p>交互：键入 `@` 后紧跟文字实时过滤；↑/↓ 移动激活行；Enter 选中（替换 `@xx` 为
 * `@全名 `）；Esc/失焦收起；鼠标点击同径。提及人名走 {@link MentionListener} 回调。</p>
 */
public class AstMentions extends AstAbstractComponent {
    /** 候选项列表。 */
    private final List<String> items = new ArrayList<String>();
    /** 文本输入区。 */
    private final JTextArea textArea = new JTextArea(3, 24);
    /** 弹层。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 弹层是否已懒注册。 */
    private boolean popupRegistered;
    /** 弹层打开态。 */
    private boolean open;
    /** 当前过滤视图。 */
    private final List<String> view = new ArrayList<String>();
    /** 激活行。 */
    private int activeIndex = -1;
    /** 触发中（@ 后的起始 offset，-1 = 无触发）。 */
    private int triggerStart = -1;
    /** A5：提及变更多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。
     * 特例：无 legacy 双轨——旧名 addMentionListener 本身即新语义（spec §5.1 名实修复）。 */
    private final org.swelement.core.WeakListenerList<Consumer<List<String>>> mentionListeners =
            new org.swelement.core.WeakListenerList<Consumer<List<String>>>();
    /** A5：提交监听（W11-T3，弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。
     * 负载 = 提交时的全文（String）。 */
    private final org.swelement.core.WeakListenerList<Consumer<String>> submitListeners =
            new org.swelement.core.WeakListenerList<Consumer<String>>();
    /** setText 期间抑制 DocumentListener（S4：防双触发）。 */
    private boolean suppressDoc = false;
    /** 已识别的提及集合。 */
    private final Set<String> mentioned = new LinkedHashSet<String>();

    /**
     * 创建提及输入。
     */
    public AstMentions() {
        setLayout(new BorderLayout());
        textArea.setFont(theme().getFontBase());
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        add(new JScrollPane(textArea), BorderLayout.CENTER);
        popup.setDismissListener(new Runnable() {
            /** 外部关闭。 */
            public void run() { closePopup(); }
        });
        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { if (!suppressDoc) onTextChanged(); }
            @Override public void removeUpdate(DocumentEvent e) { if (!suppressDoc) onTextChanged(); }
            @Override public void changedUpdate(DocumentEvent e) { if (!suppressDoc) onTextChanged(); }
        });
        installKeyBindings();
    }

    /**
     * 键位（↑↓/Enter/Esc/Ctrl+Enter/Shift+Enter）。
     * W11-T3：Enter 弹层关时提交（{@link #setSubmitListener}）、Ctrl+Enter 恒提交、
     * Shift+Enter 换行不提交；弹层开时 Enter 仍为选中候选（既有语义优先）。
     */
    private void installKeyBindings() {
        InputMap im = textArea.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap am = textArea.getActionMap();
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0), "mtn-up");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DOWN, 0), "mtn-down");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "mtn-enter");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, java.awt.event.InputEvent.CTRL_DOWN_MASK), "mtn-ctrl-enter");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "mtn-shift-enter");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "mtn-esc");
        am.put("mtn-up", new AbstractAction() {
            /** ↑。 */
            public void actionPerformed(ActionEvent e) { if (open) moveActive(-1); }
        });
        am.put("mtn-down", new AbstractAction() {
            /** ↓。 */
            public void actionPerformed(ActionEvent e) { if (open) moveActive(1); }
        });
        am.put("mtn-enter", new AbstractAction() {
            /** Enter：弹层开=选中候选（既有语义）；弹层关=提交（W11-T3，不换行）。 */
            public void actionPerformed(ActionEvent e) {
                if (open) { selectActive(); return; }
                fireSubmit();
            }
        });
        am.put("mtn-ctrl-enter", new AbstractAction() {
            /** Ctrl+Enter：恒提交（W11-T3，弹层开亦然）。 */
            public void actionPerformed(ActionEvent e) { fireSubmit(); }
        });
        am.put("mtn-shift-enter", new AbstractAction() {
            /** Shift+Enter：插入换行，不提交（Element 惯例，W11-T3）。 */
            public void actionPerformed(ActionEvent e) { textArea.replaceSelection("\n"); }
        });
        am.put("mtn-esc", new AbstractAction() {
            /** Esc 关闭。 */
            public void actionPerformed(ActionEvent e) { if (open) closePopup(); }
        });
    }

    /**
     * 设置候选列表。
     *
     * @param names 候选（null 元素 IAE）
     */
    public void setItems(String... names) {
        items.clear();
        for (String n : names) {
            if (n == null) throw new IllegalArgumentException("item must not be null");
            items.add(n);
        }
    }

    /**
     * 注册提及变更监听（多播，注册序触发）。null 抛 IAE。
     * <p>A5 行为修复（spec §5.1 名实修复）：旧实现名为 add 实为单槽直赋——二次调用
     * <b>覆盖</b>先前监听器；现修正为<b>真追加</b>。原「null 清除」语义一并随规范收口：
     * null 改抛 IAE，注销走 {@link #removeMentionListener}。</p>
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException l 为 null 时抛出
     */
    public void addMentionListener(Consumer<List<String>> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        mentionListeners.add(l);
    }

    /** A5：注销提及变更监听。null/未注册无操作。 */
    public void removeMentionListener(Consumer<List<String>> l) { mentionListeners.remove(l); }

    // ==================== Enter 提交（W11-T3） ====================

    /**
     * 设置提交监听器（W11-T3，独占槽语义）：内层文本区 <b>Enter</b>（候选弹层关闭时）或
     * <b>Ctrl+Enter</b>（恒提交，弹层开亦然）按下即回调当前全文。
     *
     * <p>键位语义（javadoc 写死，Element 惯例）：</p>
     * <ul>
     *   <li>Enter——候选弹层<b>开</b>时为既有「选中候选」语义（替换 {@code @xx} 为全名，
     *       不提交）；弹层<b>关</b>时提交当前全文（不插入换行）。</li>
     *   <li>Ctrl+Enter——恒提交当前全文（不受弹层开关影响）。</li>
     *   <li>Shift+Enter——插入换行，<b>不提交</b>。</li>
     * </ul>
     *
     * <p>独占槽：重复 set 替换先前提交监听器（含经 {@link #addSubmitListener} 追加的）；
     * {@code setSubmitListener(null)} 清除全部（AstScanField.setScanListener(null) 同款）。
     * 多播需求用 {@link #addSubmitListener}。</p>
     *
     * <p>A5 弱引用纪律：底层为弱引用多播——匿名 lambda/内部类监听器若无外部强引用，GC 后
     * 静默失效（不报错、不再回调）。请以业务字段、页面级 client property 等强持有监听器。</p>
     *
     * @param l 提交监听器（null = 清除全部）
     */
    public void setSubmitListener(Consumer<String> l) {
        submitListeners.clear();
        if (l != null) submitListeners.add(l);
    }

    /**
     * 追加提交监听（W11-T3，A5 多播）：与 {@link #setSubmitListener} 同一事件源，注册序触发；
     * 键位语义同 {@link #setSubmitListener} 的 javadoc。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException l 为 null 时抛出
     */
    public void addSubmitListener(Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        submitListeners.add(l);
    }

    /** 注销提交监听（W11-T3）。null/未注册无操作。 */
    public void removeSubmitListener(Consumer<String> l) { submitListeners.remove(l); }

    /** 提交派发（Enter/Ctrl+Enter；内部）：负载 = 派发时刻全文快照。 */
    private void fireSubmit() {
        String text = textArea.getText();
        for (Consumer<String> l : submitListeners.snapshot()) l.accept(text);
    }

    /**
     * 获取当前已提及的名单（按插入序）。
     *
     * @return 拷贝列表
     */
    public List<String> getMentioned() { return new ArrayList<String>(mentioned); }

    /**
     * 获取文本内容。
     *
     * @return 全文
     */
    public String getText() { return textArea.getText(); }

    /**
     * 设置文本（程序写入）。
     *
     * @param t 文本
     */
    public void setText(String t) {
        suppressDoc = true;
        try {
            textArea.setText(t);
            textArea.setCaretPosition(t == null ? 0 : t.length());
        } finally {
            suppressDoc = false;
        }
        onTextChanged();   // suppress 后手动触发一次
    }

    /** 文本变更 → 检测 @ 触发。 */
    private void onTextChanged() {
        String text = textArea.getText();
        int caret = Math.min(textArea.getCaretPosition(), text.length());
        triggerStart = detectTrigger(text, caret);
        if (triggerStart >= 0) {
            String query = text.substring(triggerStart + 1, caret).toLowerCase(Locale.ROOT);
            rebuildView(query);
            if (!view.isEmpty()) showPopup();
            else closePopup();
        } else {
            closePopup();
        }
        updateMentions();
    }

    /** 检测光标处是否处于 @xx 触发态（@ 后跟文字直到空格/行首）。 */
    private int detectTrigger(String text, int caret) {
        int at = -1;
        for (int i = Math.min(caret, text.length()) - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == '@') { at = i; break; }
            if (Character.isWhitespace(c)) break;
        }
        return at;
    }

    /** 重建过滤视图（contains 匹配，大小写不敏感）。 */
    private void rebuildView(String query) {
        view.clear();
        for (String item : items) {
            if (query.isEmpty() || item.toLowerCase(Locale.ROOT).contains(query)) {
                view.add(item);
            }
        }
        activeIndex = view.isEmpty() ? -1 : 0;
    }

    /** 显示弹层。 */
    private void showPopup() {
        if (!popupRegistered) {
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        Container cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout());
        cc.add(buildListPanel(), BorderLayout.CENTER);
        if (!open) {
            open = true;
            popup.show(this, 0, getHeight());
        } else {
            popup.relayout();
        }
    }

    /** 关闭弹层。 */
    private void closePopup() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /** 组装列表面板。 */
    private JComponent buildListPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        for (int i = 0; i < view.size(); i++) {
            final int idx = i;
            JPanel row = new JPanel(new BorderLayout());
            row.setPreferredSize(new Dimension(160, 28));
            row.setOpaque(true);
            row.setBackground(i == activeIndex ? theme().getPrimaryFillTint() : theme().getFillBlank());
            JLabel lbl = new JLabel("@" + view.get(i));
            lbl.setFont(theme().getFontSmall());
            lbl.setForeground(i == activeIndex ? theme().getPrimaryTextDeep() : theme().getTextPrimary());
            row.add(lbl, BorderLayout.CENTER);
            row.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 0));
            row.addMouseListener(new MouseAdapter() {
                /** 点击选中。 */
                @Override public void mousePressed(MouseEvent e) {
                    activeIndex = idx;
                    selectActive();
                }
            });
            panel.add(row);
        }
        return panel;
    }

    /** ↑/↓ 移动。 */
    private void moveActive(int delta) {
        if (view.isEmpty()) return;
        int next = Math.max(0, Math.min(view.size() - 1, activeIndex + delta));
        if (next != activeIndex) {
            activeIndex = next;
            showPopup();   // 重建行高亮
        }
    }

    /** 选中激活项（替换触发词）。 */
    private void selectActive() {
        if (activeIndex < 0 || activeIndex >= view.size() || triggerStart < 0) return;
        String selected = view.get(activeIndex);
        int caret = textArea.getCaretPosition();
        try {
            textArea.replaceRange("@" + selected + " ", triggerStart, caret);
        } catch (Exception ignore) { }
        closePopup();
        updateMentions();
    }

    /** 扫描全文更新已提及集合 + 回调。 */
    private void updateMentions() {
        mentioned.clear();
        String text = textArea.getText();
        for (String item : items) {
            if (text.contains("@" + item)) mentioned.add(item);
        }
        for (Consumer<List<String>> l : mentionListeners.snapshot()) l.accept(new ArrayList<String>(mentioned));   // A5 多播（每监听独立拷贝，防交叉篡改）
    }

    /** M3-14 语义名。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() {
                /** 语义名。 */
                @Override public String getAccessibleName() { return AstMessages.get("mentions.accessible"); }
            };
        }
        return accessibleContext;
    }

    /**
     * 自检：IAE / @ 触发检测 / 过滤视图 / Enter 选中替换 / 回调名单 / 关闭清态。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        AstMentions m0 = new AstMentions();
        try { m0.setItems("a", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null item IAE";

        AstMentions m = new AstMentions();
        m.setItems("张三", "李四", "王五", "王二");
        final List<List<String>> callbacks = new ArrayList<List<String>>();
        m.addMentionListener(new Consumer<List<String>>() {
            /** 收集。 */
            public void accept(List<String> t) { callbacks.add(new ArrayList<String>(t)); }
        });

        // 模拟键入 @王 → 触发 + 过滤
        m.setText("请通知 @王");
        // triggerStart 应指向 @（最后一个 @ 后无空格）
        assert m.triggerStart >= 0 : "@ 触发应激活";
        assert m.view.size() == 2 : "@王 过滤应含 王五/王二, got " + m.view.size();
        assert "王五".equals(m.view.get(0)) || "王二".equals(m.view.get(0)) : "过滤含王姓";

        // 模拟 Enter 选中
        m.activeIndex = 0;
        String selected = m.view.get(0);
        m.selectActive();
        assert m.getText().contains("@" + selected + " ") : "Enter 后应插入 @全名+空格, got: " + m.getText();
        assert !m.open : "选中后弹层应收起";
        assert m.getMentioned().contains(selected) : "已提及名单应含 " + selected;
        assert !callbacks.isEmpty() && callbacks.get(callbacks.size() - 1).contains(selected)
                : "回调名单应含 " + selected;

        // @ 后跟空格 → 无触发
        m.setText("@ 张三");
        assert m.triggerStart < 0 : "@ 后跟空格不应触发";

        // ---- A5：特例钉——伪 add 修复为真追加（无 legacy 双轨，旧名即新语义）----
        AstMentions ma5 = new AstMentions();
        ma5.setItems("张三", "李四");
        final List<List<String>> a5a = new ArrayList<List<String>>();
        final List<List<String>> a5b = new ArrayList<List<String>>();
        Consumer<List<String>> a = t -> a5a.add(new ArrayList<String>(t));
        Consumer<List<String>> b = t -> a5b.add(new ArrayList<String>(t));
        ma5.addMentionListener(a);
        ma5.addMentionListener(b);   // 原为覆盖：b 顶掉 a；A5 行为修复为追加
        ma5.setText("请 @张三 看下");
        assert !a5a.isEmpty() && !a5b.isEmpty()
                : "A5 特例①：二次 add 应追加（双监听都收）, a=" + a5a.size() + " b=" + a5b.size();
        ma5.removeMentionListener(a);
        a5a.clear(); a5b.clear();
        ma5.setText("再 @李四 看下");
        assert a5a.isEmpty() && !a5b.isEmpty() : "A5 特例②：remove(a) 后仅 b 收";
        boolean a5threw = false;
        try { ma5.addMentionListener(null); } catch (IllegalArgumentException e) { a5threw = true; }
        assert a5threw : "A5 特例③：add(null) 应抛 IAE（新语义）";
        ma5.removeMentionListener(null);   // remove(null) 幂等无操作
        a5b.clear();
        ma5.setText("三 @张三 @李四 OK");
        assert a5b.size() == 1 && a5b.get(0).contains("张三") : "A5 特例④：remove(null) 不影响其余监听";

        // ---- W11-T3 Enter 提交钉：setSubmitListener(Consumer<String>)——内层 JTextArea
        //      Enter（弹层关）/Ctrl+Enter（恒）→ 派发当前文本；Shift+Enter 换行不触发（Element 惯例）；
        //      弹层开时 Enter 仍为选中候选（既有语义优先，不提交）。真窗 + 焦点 + KEY_PRESSED
        //      直派（Ruling-4 直派形态，dispatchEvent 到内层文本区）；独立块 + finally 收窗。----
        final Throwable[] t3Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (GraphicsEnvironment.isHeadless()) return;
                final javax.swing.JFrame[] mf = {null};
                try {
                    final java.util.List<String> submitted = new ArrayList<String>();
                    final java.util.List<String> ctrlSubmitted = new ArrayList<String>();
                    final java.util.List<String> added = new ArrayList<String>();
                    AstMentions mm = new AstMentions();
                    mm.setItems("张三", "李四");
                    // 强持有（A5 弱引用多播——匿名监听器无外部引用会被 GC 静默失效）
                    final Consumer<String> submitL = new Consumer<String>() {
                        public void accept(String t) { submitted.add(t); ctrlSubmitted.add(t); }
                    };
                    mm.setSubmitListener(submitL);
                    javax.swing.JFrame f = new javax.swing.JFrame("AstMentions T3 SC");
                    mf[0] = f;
                    f.getContentPane().setLayout(new java.awt.FlowLayout());
                    f.getContentPane().add(mm);
                    f.setSize(520, 260);
                    f.setVisible(true);
                    AwaitUtil.edtAwait(() -> { mm.textArea.requestFocusInWindow(); return mm.textArea.isFocusOwner(); },
                            3000, "Mentions T3 前置：内层文本区应获焦");
                    java.awt.Component tgt = mm.textArea;
                    // Enter（弹层关）：提交当前全文，不换行
                    mm.setText("工单 WO-01 已下发");
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert submitted.size() == 1 && "工单 WO-01 已下发".equals(submitted.get(0))
                            : "T3 Enter 应提交当前文本, got " + submitted;
                    assert mm.getText().equals("工单 WO-01 已下发") : "T3 Enter 提交不应改文本, got " + mm.getText();
                    // Ctrl+Enter：恒提交
                    mm.setText("第二条消息");
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), java.awt.event.InputEvent.CTRL_DOWN_MASK,
                            java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert ctrlSubmitted.size() == 2 && "第二条消息".equals(ctrlSubmitted.get(1))
                            : "T3 Ctrl+Enter 应提交, got " + ctrlSubmitted;
                    // Shift+Enter：换行不触发（文本增 \n、submitted 不增）
                    mm.setText("行一");
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), java.awt.event.InputEvent.SHIFT_DOWN_MASK,
                            java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert mm.getText().equals("行一\n") : "T3 Shift+Enter 应换行, got " + mm.getText();
                    assert submitted.size() == 2 : "T3 Shift+Enter 不得提交, got " + submitted.size();
                    // 弹层开时 Enter：选中候选优先（既有语义），不提交
                    mm.setText("请 @张");   // 触发弹层（含 张三）
                    assert mm.open : "T3 前置：@ 触发弹层应展开";
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert mm.getText().contains("@张三 ") : "T3 弹层开 Enter 应选中候选, got " + mm.getText();
                    assert !mm.open : "T3 选中后弹层应收起";
                    assert submitted.size() == 2 : "T3 弹层开 Enter 不得提交（选中优先）, got " + submitted.size();
                    // 选中后再 Enter（弹层已关）→ 提交替换后的全文
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert submitted.size() == 3 && submitted.get(2).equals(mm.getText())
                            : "T3 弹层关后 Enter 应提交替换后全文, got " + submitted;
                    // 多播 addSubmitListener（A5 四件套）+ set 独占语义 + 移除
                    final Consumer<String> addedL = new Consumer<String>() {
                        public void accept(String t) { added.add(t); }
                    };
                    mm.addSubmitListener(addedL);
                    boolean sT = false;
                    try { mm.addSubmitListener(null); } catch (IllegalArgumentException e) { sT = true; }
                    assert sT : "T3 addSubmitListener(null) 必须抛 IAE";
                    mm.setText("多播景");
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert added.size() == 1 && "多播景".equals(added.get(0))
                            : "T3 addSubmitListener 多播应收到, got " + added;
                    mm.removeSubmitListener(addedL);
                    int subBeforeClear = submitted.size();   // 多播景提交后的基线（清除后不得再增）
                    mm.setSubmitListener(null);   // 独占槽 null 清除（setScanListener(null) 同款）
                    mm.setText("清除后");
                    tgt.dispatchEvent(new java.awt.event.KeyEvent(tgt, java.awt.event.KeyEvent.KEY_PRESSED,
                            System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
                    assert submitted.size() == subBeforeClear && added.size() == 1
                            : "T3 setSubmitListener(null) 清除后不得派发, got submitted=" + submitted.size()
                              + " (基线 " + subBeforeClear + ") added=" + added.size();
                    mm.removeSubmitListener(null);   // 幂等无操作
                } finally {
                    if (mf[0] != null) mf[0].dispose();
                }
            }});
        } catch (Throwable t) { t3Err[0] = t; }
        if (t3Err[0] != null) throw new RuntimeException(t3Err[0]);

        System.out.println("AstMentions self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstMentions().selfCheck(); }
}
