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
    /** 提及变更回调。 */
    private Consumer<List<String>> mentionListener;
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
     * 注册提及变更回调。
     *
     * @param l 回调（null 清除）
     */
    public void addMentionListener(Consumer<List<String>> l) { this.mentionListener = l; }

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
        if (mentionListener != null) mentionListener.accept(new ArrayList<String>(mentioned));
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

        System.out.println("AstMentions self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstMentions().selfCheck(); }
}
