package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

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

    /** 键位（↑↓/Enter/Esc）。 */
    private void installKeyBindings() {
        InputMap im = textArea.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap am = textArea.getActionMap();
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0), "mtn-up");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DOWN, 0), "mtn-down");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "mtn-enter");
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
            /** Enter 选中。 */
            public void actionPerformed(ActionEvent e) { if (open) selectActive(); }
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

        System.out.println("AstMentions self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstMentions().selfCheck(); }
}
