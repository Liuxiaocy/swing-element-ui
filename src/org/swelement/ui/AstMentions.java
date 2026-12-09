package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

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
 *
 * <p>W12-T2（2026-11-15）新增：</p>
 * <ul>
 *   <li>对象载荨：{@link #setItems(List, Function)}——名单 key（名字）不变，对象旁路存储
 *       （名字→对象），{@link #getMentionedItems()} 与 {@link #getMentioned()} 同序回对象本体；</li>
 *   <li>{@link #setEnabled(boolean)} 级联内层文本区（审计 P1：组合层禁用原先不达 textArea）；</li>
 *   <li>{@link #setSearchListener(BiConsumer)}——远程检索通道：输入变化即回调
 *       （当前全文 + 候选回填 sink），sink 可异步（任意线程）回填候选名单。</li>
 * </ul>
 */
public class AstMentions extends AstAbstractComponent {
    /** 候选项列表（名单 key——@ 触发/过滤/提及匹配均按名字，W12-T2 对象模式下为提炼名）。 */
    private final List<String> items = new ArrayList<String>();
    /** W12-T2：对象载荨旁路存储（名字 → 对象本体；字符串模式恒为空）。 */
    private final LinkedHashMap<String, Object> itemObjects = new LinkedHashMap<String, Object>();
    /** 可被识别为提及的名字全集（名单序，2026-11-27）：显式 setItems 时重建；sink 回填时只增不减——
     *  候选池可以是它的子集，已提及名单始终按本集合解析（updateMentions）。 */
    private final LinkedHashSet<String> mentionable = new LinkedHashSet<String>();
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
    /** A5：提及变更多播监听（强引用，开发规范 §8.1）。
     * 特例：无 legacy 双轨——旧名 addMentionListener 本身即新语义（spec §5.1 名实修复）。 */
    private final org.swelement.core.ListenerList<Consumer<List<String>>> mentionListeners =
            new org.swelement.core.ListenerList<Consumer<List<String>>>();
    /** A5：提交监听（W11-T3，多播，强引用，开发规范 §8.1）。
     * 负载 = 提交时的全文（String）。 */
    private final org.swelement.core.ListenerList<Consumer<String>> submitListeners =
            new org.swelement.core.ListenerList<Consumer<String>>();
    /** setText 期间抑制 DocumentListener（S4：防双触发）。 */
    private boolean suppressDoc = false;
    /** 已识别的提及集合。 */
    private final Set<String> mentioned = new LinkedHashSet<String>();
    /** W12-T2：搜索监听（独占槽语义，null = 未设）——输入变化即回调（当前全文 + 候选回填 sink）。 */
    private BiConsumer<String, Consumer<List<String>>> searchListener;
    /** search 派发期间透传的编辑后光标（文档监听回调内同步回填的重算沿用；非派发期 = -1，见 fireSearch(int)）。 */
    private int searchDispatchCaret = -1;
    /** 候选弹层锚点所用光标（触发态重算记录的编辑后光标；-1 = 未记录，锚点取当前 caret）。 */
    private int popupCaret = -1;
    /** W12-T2：search sink（候选名单回填口——可从任意线程调用，内部编排至 EDT；复用单实例防逐次新建）。 */
    private final Consumer<List<String>> searchSink = new Consumer<List<String>>() {
        public void accept(List<String> names) { applySearchResults(names); }
    };

    /**
     * 创建提及输入。
     */
    public AstMentions() {
        setLayout(new BorderLayout());
        textArea.setFont(theme().getFontBase());
        textArea.setDisabledTextColor(theme().getTextDisabled());
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        // 批次三 · 3a：内嵌原生输入件构造期设名（焦点目标是读屏的第一落点）
        textArea.getAccessibleContext().setAccessibleName(AstMessages.get("mentions.field.accessible"));
        add(new JScrollPane(textArea), BorderLayout.CENTER);
        popup.setDismissListener(new Runnable() {
            /** 外部关闭。 */
            public void run() { closePopup(); }
        });
        // 文档监听路径的光标位置由事件推导（见 onTextChanged(int) 说明）：AbstractDocument 后注册先通知，
        // 这里被调用时 caret 仍是编辑前的值，不可直接读 getCaretPosition()
        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) {
                if (!suppressDoc) onTextChanged(e.getOffset() + e.getLength());   // 插入后光标 = 插入点 + 长度
            }
            @Override public void removeUpdate(DocumentEvent e) {
                if (!suppressDoc) onTextChanged(e.getOffset());                   // 删除后光标 = 删除点
            }
            @Override public void changedUpdate(DocumentEvent e) {
                if (!suppressDoc) onTextChanged();                                // 属性变更：光标不动
            }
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
     * 设置候选列表。字符串模式——对象旁路映射清空；可提及名单随之重建。
     * 先校验后落库：含 null 元素抛 IAE 时既有候选零污染。
     *
     * @param names 候选（null 元素 IAE）
     */
    public void setItems(String... names) {
        // 先校验后落库（与对象重载同口径）：含 null 抛 IAE 时既有候选零污染
        for (String n : names) {
            if (n == null) throw new IllegalArgumentException("item must not be null");
        }
        items.clear();
        for (String n : names) items.add(n);
        itemObjects.clear();
        mentionable.clear();
        mentionable.addAll(items);
    }

    /**
     * 设置对象候选列表（W12-T2 对象载荨）：候选以对象本体存储，{@code nameFn} 提炼名单 key——
     * `@` 触发/过滤/提及匹配仍按提炼名字（名单 key 不变），对象旁路存储（名字 → 对象），
     * {@link #getMentionedItems()} 按名单序回对象。重复名字保留首个（同 key 后到覆盖无意义）。
     * 构建-落库两段式：校验失败时既有候选零污染。
     *
     * @param objs   候选对象列表，null 视为清空
     * @param nameFn 对象 → 名字提炼函数，不能为 null
     * @param <T>    候选对象类型
     * @throws IllegalArgumentException objs 含 null 元素、提炼名字为 null 或 nameFn 为 null 时抛出
     */
    public <T> void setItems(List<T> objs, Function<T, String> nameFn) {
        if (nameFn == null) throw new IllegalArgumentException("name function must not be null");
        List<String> names = new ArrayList<String>();
        LinkedHashMap<String, Object> map = new LinkedHashMap<String, Object>();
        if (objs != null) {
            for (T o : objs) {
                if (o == null) throw new IllegalArgumentException("item must not be null");
                String n = nameFn.apply(o);
                if (n == null) throw new IllegalArgumentException("item name must not be null");
                if (map.containsKey(n)) continue;
                map.put(n, o);
                names.add(n);
            }
        }
        items.clear();
        items.addAll(names);
        itemObjects.clear();
        itemObjects.putAll(map);
        mentionable.clear();
        mentionable.addAll(names);
    }

    /**
     * 获取当前已提及的对象列表（W12-T2 对象载荨）：与 {@link #getMentioned()} 同序
     * （名单序，逐位对应名字），仅含经对象通道（{@link #setItems(List, Function)}）载入的
     * 名字——字符串模式/程序文本直写的名字无对象映射，跳过。
     *
     * @return 拷贝列表（字符串模式为空列表），不为 null
     */
    public List<Object> getMentionedItems() {
        List<Object> out = new ArrayList<Object>();
        for (String n : mentioned) {
            Object o = itemObjects.get(n);
            if (o != null) out.add(o);
        }
        return out;
    }

    /**
     * 设置启用/禁用状态（W12-T2，2026-11-15）：级联内层文本区——组合层 super.setEnabled
     * 只灰化容器，不级联则内层 {@code JTextArea} 仍可编辑（审计 P1；
     * {@link AstInput#setEnabled(boolean)} :1111 先例）。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        textArea.setEnabled(enabled);
    }

    /** 主题热切：同步内层文本域禁用前景色令牌。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (textArea != null) textArea.setDisabledTextColor(newTheme.getTextDisabled());
    }

    // ==================== W12-T2（2026-11-15）：search 监听（远程检索通道） ====================

    /**
     * 设置搜索监听（W12-T2，独占槽语义）：文本变化（键入与程序 {@link #setText} 皆触发，
     * EDT 上回调）即以 <b>（当前全文, 候选回填 sink）</b> 调用——通讯录人数很多时的远程
     * 检索通道（API 完整性审计 P1 对应 search 事件）：业务侧拿全文自行提取/发起检索，
     * 完成后（任意线程、任意时机）调 {@code sink.accept(候选池)} 回填候选并重算触发态。
     * <ul>
     *   <li>监听只需回填<b>候选池</b>：回填后组件自行按光标处 {@code @} 之后的查询词做
     *       contains 过滤（与本地名单同一口径）——不必（也不应）拿含 {@code @} 的全文去筛名单；</li>
     *   <li>sink 回填只替换<b>候选池</b>（名单）；null 项宽容忽略（与 setItems 直设的 IAE 严格口区分）；
     *       <b>对象名册不变</b>——经对象通道 {@link #setItems(List, Function)} 注册的「名字→对象」
     *       映射在回填前后保持不变；<b>可提及名单只增不减</b>——候选池可以是它的任意子集
     *       （远端某一轮只回部分人），{@link #getMentioned()} / {@link #getMentionedItems()} 始终按
     *       可提及名单解析，此前已提及的名字不会因当前池变小而丢失；</li>
     *   <li>sink 回填<b>不回环</b>再派本监听（一次输入恰一次回调）；回填时若 `@` 触发态
     *       仍激活则按新名单重算过滤视图并开/收弹层；</li>
     *   <li>独占槽：重复 set 替换先前监听器；{@code setSearchListener(null)} 清除
     *       （{@link #setSubmitListener} 同款）。</li>
     * </ul>
     *
     * @param l 搜索监听器（当前全文, 候选回填 sink），null = 清除
     */
    public void setSearchListener(BiConsumer<String, Consumer<List<String>>> l) {
        searchListener = l;
    }

    /**
     * search sink 落地（W12-T2）：候选名单回填（null 项宽容忽略）并重算触发态；
     * 可从任意线程调用——非 EDT 经 {@link SwingUtilities#invokeLater} 编排。
     */
    private void applySearchResults(final List<String> names) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { applySearchResults(names); } });
            return;
        }
        List<String> clean = new ArrayList<String>();
        if (names != null) {
            for (String n : names) {
                if (n != null) clean.add(n);
            }
        }
        // 回填只替换候选池（items），不触碰对象名册（itemObjects，2026-11-27 缺陷修复）：原走
        // setItems(String...) 会清空名册——挂了搜索监听的对象候选回填一次后「对象提及」永久失效。
        // 候选池可以是名册的任意子集（远端某一轮只回部分人）：可提及名单（mentionable）只增不减，
        // getMentioned()/getMentionedItems() 始终按它解析——此前已提及的名字不会因当前池变小而丢失。
        items.clear();
        items.addAll(clean);
        mentionable.addAll(clean);
        // 同步回填（文档监听回调内，caret 仍未更新）沿用触发本次编辑的光标；异步回填取当时真实 caret
        refreshTriggerState(searchDispatchCaret >= 0 ? searchDispatchCaret : textArea.getCaretPosition());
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
     * <p>监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 {@code remove}。</p>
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
        onTextChanged();   // suppress 后手动触发一次（程序写入口：caret 已先行落位）
    }

    /** 文本变更 → 检测 @ 触发 + search 派发（光标取当前 caret：程序写入口 / 属性变更路径）。 */
    private void onTextChanged() {
        onTextChanged(textArea.getCaretPosition());
    }

    /**
     * 文本变更 → 检测 @ 触发 + search 派发，光标位置由调用方给定。
     * <p><b>文档监听路径必须用事件推导的光标</b>（2026-11-27 用户实测缺陷修复）：
     * {@code AbstractDocument} 按「后注册先通知」派发，本类监听器先于 Swing 的 caret
     * 处理器被调用——此时 {@code getCaretPosition()} 仍是编辑前的值。修复前直接读它，
     * 每次按键都用「新文本 + 上一次光标」判定触发：敲 {@code @} 不弹层、敲 {@code @张}
     * 弹出全量（不过滤）。编辑总发生在光标处（键入/粘贴/退格/删除/选区替换），故
     * 插入后光标 = offset + length、删除后光标 = offset。</p>
     *
     * @param caret 编辑后的光标位置（文档偏移）
     */
    private void onTextChanged(int caret) {
        refreshTriggerState(caret);
        fireSearch(caret);
    }

    /**
     * search 派发期间透传的「编辑后光标」（{@link #searchDispatchCaret}）：文档监听回调内监听器
     * 若同步调 sink，回填重算须沿用本次编辑推导出的光标（同一线程、同一次回调内 caret 仍未更新）。
     *
     * @param caret 触发本次派发的编辑后光标位置
     */
    private void fireSearch(int caret) {
        BiConsumer<String, Consumer<List<String>>> l = searchListener;
        if (l == null) return;
        searchDispatchCaret = caret;
        try {
            l.accept(textArea.getText(), searchSink);
        } finally {
            searchDispatchCaret = -1;   // 异步回填（invokeLater 落地）时已复位 → 重算取当时真实 caret
        }
    }

    /**
     * 触发态重算（@ 检测 / 过滤视图 / 弹层开关 / 提及集合——不含 search 派发）：
     * onTextChanged 与 sink 回填共用。
     *
     * @param caret 光标位置（越界按文本长度钳制）
     */
    private void refreshTriggerState(int caret) {
        String text = textArea.getText();
        caret = Math.min(caret, text.length());
        triggerStart = detectTrigger(text, caret);
        if (triggerStart >= 0) {
            popupCaret = caret;   // 弹层锚点用本次编辑后的光标（回调内 getCaretPosition 仍是旧值）
            String query = text.substring(triggerStart + 1, Math.max(caret, triggerStart + 1)).toLowerCase(Locale.ROOT);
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

    /**
     * 重建过滤视图（2026-11-28 用户裁定：支持拼音匹配）。
     * <p>口径：文字包含（原口径零变化）+ 拼音匹配（查询为纯 ASCII 字母时：全拼前缀/包含、
     * 首字母缩写——"zhangsan"/"zs" 均命中「张三」，{@link org.swelement.framework.util.PinyinTable}）。
     * Unihan 内置表缺位的环境（自定义裁剪打包）自动降级为纯文字匹配。</p>
     */
    private void rebuildView(String query) {
        view.clear();
        for (String item : items) {
            if (query.isEmpty() || org.swelement.framework.util.PinyinTable.matches(item, query)) {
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
        // 候选层贴近输入位置（2026-11-28 用户实测缺陷修复）：原锚在组件底部
        //（popup.show(this, 0, getHeight())），输入区很高且光标在上方行时弹层与输入位置相距数百像素。
        // 现锚在光标所在行下缘、随光标 x；已展开时随每次输入重锚（跟随光标，不重播入场动画）。
        Point anchor = popupAnchor();
        if (!open) {
            open = true;
            popup.show(this, anchor.x, anchor.y);
        } else {
            popup.setAnchor(anchor.x, anchor.y);
        }
    }

    /**
     * 弹层锚点（弹层可见内容区左上角，本组件坐标系）：光标所在行的下缘、光标 x
     *（Element el-mentions 同位）。水平夹在组件内；垂直夹在文本区可视范围内；屏幕下方放不下
     * 整层时翻到光标行上方（上缘 = 光标行上缘）。光标位置取触发时的编辑后光标
     *（{@link #popupCaret}——文档监听回调里 caret 尚未更新）；取不到行矩形时退回组件底部左缘。
     *
     * @return 锚点（本组件坐标系）
     */
    private Point popupAnchor() {
        int len = textArea.getDocument().getLength();
        int dot = popupCaret >= 0 && popupCaret <= len ? popupCaret : Math.min(textArea.getCaretPosition(), len);
        Dimension size = popup.measuredPreferredSize();   // 入场动画期内容被隐藏，须按 relayout 同口径测量
        int contentW = Math.max(1, size.width - 2 * AnimatedPopup.shadowPad());
        int contentH = Math.max(1, size.height - 2 * AnimatedPopup.shadowPad());
        int x = 0;
        int y = getHeight();
        int lineH = 0;
        Rectangle2D line = null;
        try { line = textArea.modelToView(dot); } catch (BadLocationException e) { /* 越界：退回组件底部 */ }
        if (line != null) {
            Point under = SwingUtilities.convertPoint(textArea, (int) Math.floor(line.getX()),
                    (int) Math.ceil(line.getY() + line.getHeight()), this);
            lineH = (int) Math.ceil(line.getHeight());
            x = Math.max(0, Math.min(under.x, Math.max(0, getWidth() - contentW)));
            y = Math.max(0, under.y);
            // 夹在文本区可视范围内（光标行滚出视口时不把弹层挂到看不见的地方）
            if (textArea.getParent() instanceof javax.swing.JViewport) {
                Rectangle vis = SwingUtilities.convertRectangle(textArea.getParent(),
                        new Rectangle(0, 0, textArea.getParent().getWidth(), textArea.getParent().getHeight()), this);
                if (vis.height > lineH) y = Math.max(vis.y, Math.min(y, vis.y + vis.height));
            }
        }
        // 屏幕下方放不下整层：翻到光标行上方（上方至少放得下才翻）
        if (line != null && isShowing()) {
            Rectangle screen = AnimatedPopup.screenBoundsFor(this);
            int topOnScreen = getLocationOnScreen().y + y;
            if (topOnScreen + contentH > screen.y + screen.height && topOnScreen - lineH - contentH >= screen.y) {
                y = y - lineH - contentH;
            }
        }
        return new Point(x, y);
    }

    /** 自检辅助：光标所在行在本组件坐标系的矩形（modelToView → 组件坐标）。 */
    Rectangle caretLineRect() {
        try {
            return SwingUtilities.convertRectangle(textArea,
                    textArea.modelToView(textArea.getCaretPosition()).getBounds(), this);
        } catch (javax.swing.text.BadLocationException e) { throw new RuntimeException(e); }
    }

    /** 自检辅助：弹层可见内容区左上角（弹层 bounds 去阴影外扩）在本组件坐标系的位置。 */
    Point popupContentOrigin() {
        return SwingUtilities.convertPoint(popup.getParent(), popup.getX() + AnimatedPopup.shadowPad(),
                popup.getY() + AnimatedPopup.shadowPad(), this);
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

    /** 扫描全文更新已提及集合 + 回调（按「可提及名单」解析——含此前回填过、当前不在候选池里的名字）。 */
    private void updateMentions() {
        mentioned.clear();
        String text = textArea.getText();
        for (String item : mentionable) {
            if (text.contains("@" + item)) mentioned.add(item);
        }
        for (Consumer<List<String>> l : mentionListeners.snapshot()) l.accept(new ArrayList<String>(mentioned));   // A5 多播（每监听独立拷贝，防交叉篡改）
    }

    /**
     * 语义名（M3-14 口径保留；角色具体化排批次三 · 3b）。
     */
    @Override
    protected String accessibleName() {
        return AstMessages.get("mentions.accessible");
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

        // ---- 真实键入时序（2026-11-27 用户实测缺陷修复）----
        // AbstractDocument 按「后注册先通知」派发：本类文档监听先于 Swing 的 caret 处理器被调用，
        // 此时文本已更新而 caret 仍停在编辑前。修复前直接读 getCaretPosition()，每次按键都用
        // 「新文本 + 上一次光标」判定触发：敲 @ 不弹、敲 @张 弹全量（不过滤）。上面的钉全走 setText
        //（先设光标再手动触发）测不到该路径；这里逐字符「只改文档 → 事后移 caret」复现真实时序。
        try {
            AstMentions mt = new AstMentions();
            mt.setItems("张三", "李四", "王五", "赵六");
            javax.swing.text.Document doc = mt.textArea.getDocument();
            doc.insertString(0, "@", null);
            mt.textArea.setCaretPosition(1);   // 键入 @
            assert mt.triggerStart == 0 && mt.view.size() == 4 && mt.open
                    : "键入 @ 应立即触发并弹出全部候选: triggerStart=" + mt.triggerStart
                      + " view=" + mt.view + " open=" + mt.open;
            doc.insertString(1, "张", null);
            mt.textArea.setCaretPosition(2);   // 键入 张
            assert mt.view.size() == 1 && "张三".equals(mt.view.get(0))
                    : "键入 @张 应实时过滤到 [张三], got " + mt.view;
            doc.insertString(2, "四", null);
            mt.textArea.setCaretPosition(3);   // 键入 四 → 无匹配
            assert mt.view.isEmpty() && !mt.open
                    : "键入 @张四 无匹配应收起弹层: view=" + mt.view + " open=" + mt.open;
            doc.remove(2, 1);
            mt.textArea.setCaretPosition(2);   // 退格（removeUpdate 路径）
            assert mt.view.size() == 1 && "张三".equals(mt.view.get(0)) && mt.open
                    : "退格后应恢复过滤并重新弹出: view=" + mt.view + " open=" + mt.open;
        } catch (javax.swing.text.BadLocationException e) {
            throw new RuntimeException(e);
        }

        // ---- 搜索回填保留对象映射 + 子集候选池不丢提及（2026-11-27 缺陷修复，评审发现补充）----
        // 修复前 sink 回填走 setItems(String...) 会清空「名字→对象」映射——挂了搜索监听的对象候选
        // 回填一次后对象提及即失效（getMentionedItems() 恒空）；且已提及名单原只扫当前候选池，
        // 远端回子集（如按 @ 查询词筛过的名单）时早前的提及会从 getMentioned()/getMentionedItems()
        // 与回调里凭空消失（演示页回显每敲一个查询字符就闪空）。
        // 契约：对象名册在回填前后不变；可提及名单在回填间只增不减——候选池可以是名册的任意子集，
        // 此前已提及的名字不丢，之后回全量时对象仍按名册解析。
        // 整个场景在 EDT 上跑：真实键入即如此，sink 同步落地、结果确定（自主线程改文本再等 EDT
        // 回填会与 EDT 并发写同一份状态——数据竞争下的绿是碰巧）。
        final Throwable[] rosterErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        AstMentions mo = new AstMentions();
                        final List<Object> staffObjs = new ArrayList<Object>();
                        staffObjs.add(new Object());
                        staffObjs.add(new Object());
                        mo.setItems(staffObjs, new java.util.function.Function<Object, String>() {
                            public String apply(Object o) { return "名字" + staffObjs.indexOf(o); }
                        });
                        final int[] calls = {0};
                        mo.setSearchListener(new java.util.function.BiConsumer<String, java.util.function.Consumer<List<String>>>() {
                            public void accept(String text, java.util.function.Consumer<List<String>> sink) {
                                // 第 1 轮：远端只回了一个人（名册子集）；此后回全量
                                java.util.List<String> pool = new ArrayList<String>();
                                pool.add("名字1");
                                if (calls[0]++ >= 1) pool.add(0, "名字0");
                                sink.accept(pool);
                            }
                        });
                        mo.setText("@名字0 @名字1");        // search → sink 同步回填（子集）→ 重算触发态
                        assert mo.items.size() == 1 && "名字1".equals(mo.items.get(0))
                                : "回填名单应生效, items=" + mo.items;
                        // 候选池为子集期间：此前已提及的「名字0」不在当前池里，也必须保留
                        List<String> mentionedDuringSubset = mo.getMentioned();
                        assert mentionedDuringSubset.size() == 2 && mentionedDuringSubset.contains("名字0")
                                && mentionedDuringSubset.contains("名字1")
                                : "候选池为子集期间此前的提及不应丢失, got " + mentionedDuringSubset;
                        List<Object> objsDuringSubset = mo.getMentionedItems();
                        assert objsDuringSubset.size() == 2 && objsDuringSubset.get(0) == staffObjs.get(0)
                                && objsDuringSubset.get(1) == staffObjs.get(1)
                                : "候选池为子集期间对象提及不应丢失, got " + objsDuringSubset;
                        assert mo.triggerStart == 5 && mo.view.size() == 1 && "名字1".equals(mo.view.get(0))
                                : "回填后 @ 触发态应保持: triggerStart=" + mo.triggerStart + " view=" + mo.view;
                        mo.selectActive();                 // 选中末尾的 @名字1 → 此后回填回到全量名单
                        assert mo.items.size() == 2 : "选中后回填应回到全量名单, items=" + mo.items;
                        assert mo.getMentioned().size() == 2 : "选中后两人均应在已提及名单, got " + mo.getMentioned();
                        List<Object> mentionedObjs = mo.getMentionedItems();
                        assert mentionedObjs.size() == 2 && mentionedObjs.get(0) == staffObjs.get(0)
                                && mentionedObjs.get(1) == staffObjs.get(1)
                                : "候选池经历子集回填后对象提及应仍按名册回对象本体, got " + mentionedObjs;
                    } catch (Throwable t) {
                        rosterErr[0] = t;
                    }
                }
            });
        } catch (Throwable t) {
            rosterErr[0] = t;
        }
        if (rosterErr[0] != null) throw new RuntimeException(rosterErr[0]);

        // ---- 搜索监听同步回填 × 真实键入时序（2026-11-27 缺陷修复）----
        // search 监听在文档监听回调内被调用：其间 sink 若同步回填（EDT 上直接落地）会再算一次
        // 触发态——若那一次仍读 getCaretPosition()，此刻 caret 还是编辑前的值，刚打开的弹层会被
        // 立即关掉（键入 @ 无反应）。契约：同步回填的重算沿用触发本次编辑的光标，弹层保持打开。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    AstMentions ms = new AstMentions();
                    ms.setItems("张三", "李四", "王五", "赵六");
                    ms.setSearchListener(new java.util.function.BiConsumer<String, java.util.function.Consumer<List<String>>>() {
                        public void accept(String text, java.util.function.Consumer<List<String>> sink) {
                            sink.accept(java.util.Arrays.asList("张三", "李四", "王五", "赵六"));   // 同步回填
                        }
                    });
                    try {
                        javax.swing.text.Document doc = ms.textArea.getDocument();
                        doc.insertString(0, "@", null);          // EDT：文档监听 → search 监听 → sink 同步回填
                        ms.textArea.setCaretPosition(1);
                        assert ms.triggerStart == 0 && ms.open && ms.view.size() == 4
                                : "同步回填后键入 @ 的弹层应保持打开: triggerStart=" + ms.triggerStart
                                  + " view=" + ms.view + " open=" + ms.open;
                        doc.insertString(1, "李", null);
                        ms.textArea.setCaretPosition(2);
                        assert ms.triggerStart == 0 && ms.open && ms.view.size() == 1 && "李四".equals(ms.view.get(0))
                                : "同步回填后键入 @李 应过滤到 [李四] 且弹层保持打开: triggerStart=" + ms.triggerStart
                                  + " view=" + ms.view + " open=" + ms.open;
                    } catch (javax.swing.text.BadLocationException e) {
                        throw new RuntimeException(e);
                    }
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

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

        // ---- 候选弹层贴近光标行（2026-11-28 用户实测缺陷修复）----
        // 修复前弹层锚在组件底部（popup.show(this, 0, getHeight())）：输入区很高且光标在上方行时，
        // 候选层与输入位置相距数百像素。契约：① 弹层上缘 = 光标所在行的下缘（±1px）、左缘随光标 x
        //（夹在组件内）；② 继续输入时弹层跟随光标重锚；③ 屏幕下方放不下时翻到光标行上方且不越屏。
        // 真窗（坐标换算依赖层级）+ 真实插入路径（DocumentListener → showPopup）；独立块 + finally 收窗。
        final Throwable[] anchorErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (GraphicsEnvironment.isHeadless()) return;
                javax.swing.JFrame f = null;
                try {
                    AstMentions am = new AstMentions();
                    am.setItems("张三", "李四", "王五", "赵六", "钱七", "孙八");   // 6 行 × 28px
                    f = new javax.swing.JFrame("AstMentions anchor SC");
                    f.setLocation(60, 60);
                    f.getContentPane().setLayout(new java.awt.FlowLayout());
                    f.getContentPane().add(am);
                    am.setPreferredSize(new Dimension(420, 400));   // 高输入区：组件底部距首行约 380px
                    f.setSize(600, 560);
                    f.setVisible(true);
                    am.textArea.setCaretPosition(0);
                    am.textArea.replaceSelection("@");   // 真实插入路径：DocumentListener → showPopup
                    assert am.open : "锚点钉前置：@ 应触发弹层";
                    Rectangle line1 = am.caretLineRect();
                    Point c1 = am.popupContentOrigin();
                    assert Math.abs(c1.y - (line1.y + line1.height)) <= 1
                            : "① 弹层上缘应贴光标行下缘: popupTop=" + c1.y + " lineBottom=" + (line1.y + line1.height);
                    assert c1.x >= 0 && c1.x <= am.getWidth() : "① 弹层左缘应在组件内: " + c1.x;
                    int x1 = c1.x;
                    // ② 继续输入：弹层跟随光标重锚（左缘随光标右移，仍贴光标行下缘）
                    am.textArea.replaceSelection("张");
                    assert am.open : "② 输入查询后弹层应保持展开";
                    Rectangle line2 = am.caretLineRect();
                    Point c2 = am.popupContentOrigin();
                    assert c2.x > x1 && Math.abs(c2.x - line2.x) <= 1 && Math.abs(c2.y - (line2.y + line2.height)) <= 1
                            : "② 弹层应跟随光标重锚: x " + x1 + " → " + c2.x + " caretX=" + line2.x
                              + " popupTop=" + c2.y + " lineBottom=" + (line2.y + line2.height);
                    // ③ 屏幕下方放不下：翻到光标行上方，整层不越屏
                    am.setText("");
                    Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                    f.setLocation(screen.x + 60, screen.y + screen.height - 150);   // 首行贴近屏幕下缘
                    am.textArea.setCaretPosition(0);
                    am.textArea.replaceSelection("@");
                    assert am.open : "③ 前置：屏幕下缘处 @ 应触发弹层";
                    Rectangle line3 = am.caretLineRect();
                    Point c3 = am.popupContentOrigin();
                    int contentH = am.popup.getHeight() - 2 * AnimatedPopup.shadowPad();
                    assert c3.y + contentH <= line3.y + 1
                            : "③ 下方放不下时弹层应翻到光标行上方: popupBottom=" + (c3.y + contentH)
                              + " lineTop=" + line3.y;
                    int popupTopOnScreen = am.getLocationOnScreen().y + c3.y;
                    assert popupTopOnScreen >= screen.y && am.getLocationOnScreen().y + c3.y + contentH <= screen.y + screen.height
                            : "③ 翻转后弹层应完整落在屏幕内: top=" + popupTopOnScreen + " screen=" + screen;
                } finally {
                    if (f != null) f.dispose();
                }
            }});
        } catch (Throwable t) { anchorErr[0] = t; }
        if (anchorErr[0] != null) throw new RuntimeException(anchorErr[0]);

        // ---- 拼音匹配（2026-11-28 用户裁定）：@ 后输入拼音/首字母缩写可过滤候选 ----
        // 契约：纯 ASCII 字母查询走 拼音全拼 + 首字母缩写 双口径（PinyinTable/Unihan 内置表）；
        // 汉字查询仍走文字包含（原口径零变化）。离屏即可驱动（rebuildView 是纯函数路径）。
        final Throwable[] pyErr = {null};
        try {
            AstMentions pm = new AstMentions();
            pm.setItems("张三", "李四", "王五");
            java.lang.reflect.Method rv = AstMentions.class.getDeclaredMethod("rebuildView", String.class);
            rv.setAccessible(true);
            java.lang.reflect.Field vf = AstMentions.class.getDeclaredField("view");
            vf.setAccessible(true);
            java.util.List<?> v1 = (java.util.List<?>) vf.get(pm);
            rv.invoke(pm, "zs");
            assert v1.size() == 1 && "张三".equals(v1.get(0))
                    : "拼音缩写 zs 应命中 张三, got " + v1;
            rv.invoke(pm, "zhangsan");
            assert v1.size() == 1 && "张三".equals(v1.get(0))
                    : "全拼 zhangsan 应命中 张三, got " + v1;
            rv.invoke(pm, "lisi");
            assert v1.size() == 1 && "李四".equals(v1.get(0))
                    : "全拼 lisi 应命中 李四, got " + v1;
            rv.invoke(pm, "wu");
            assert v1.size() == 1 && "王五".equals(v1.get(0))
                    : "单字拼音 wu 应命中 王五, got " + v1;
            rv.invoke(pm, "LS");
            assert v1.size() == 1 && "李四".equals(v1.get(0))
                    : "缩写大小写不敏感, got " + v1;
            rv.invoke(pm, "张");
            assert v1.size() == 1 && "张三".equals(v1.get(0))
                    : "汉字查询仍走文字包含（原口径）, got " + v1;
            rv.invoke(pm, "zzz");
            assert v1.isEmpty() : "无匹配拼音应空视图, got " + v1;
            // sink 回填路径 + 拼音查询（2026-11-29 用户实测：demo 远程检索景预过滤只按文字包含，
            // 拼音查询回空池——组件侧契约：查询为纯 ASCII 字母时回填池按拼音口径命中）
            AstMentions pm2 = new AstMentions();
            pm2.setItems("陈志强", "林晓芸", "赵国栋");
            pm2.setSearchListener(new BiConsumer<String, Consumer<List<String>>>() {
                public void accept(String text, Consumer<List<String>> sink) {
                    List<String> pool = new ArrayList<String>();
                    for (String n : new String[]{"陈志强", "林晓芸", "赵国栋"}) {
                        if (org.swelement.framework.util.PinyinTable.matches(n, "czq")) pool.add(n);
                    }
                    sink.accept(pool);
                }
            });
            java.lang.reflect.Field f2 = AstMentions.class.getDeclaredField("view");
            f2.setAccessible(true);
            java.util.List<?> v2 = (java.util.List<?>) f2.get(pm2);
            pm2.setText("@czq");
            assert v2.size() == 1 && "陈志强".equals(v2.get(0))
                    : "sink 回填池 + 拼音查询应命中 陈志强, got " + v2;
        } catch (Throwable t) { pyErr[0] = t; }
        if (pyErr[0] != null) throw new RuntimeException(pyErr[0]);

        // ---- W12-T2（2026-11-15）钉：对象载荨 + setEnabled 级联 + setSearchListener ----

        // 对象载荨：setItems(List<T>,Function)——名单 key（名字）不变，对象旁路存储；
        // getMentionedItems() 与 getMentioned() 同序逐位对应
        {
            AstMentions mo = new AstMentions();
            final ScPerson zhang = new ScPerson("张三");
            final ScPerson li = new ScPerson("李四");
            java.util.List<ScPerson> withNull = new ArrayList<ScPerson>();
            withNull.add(zhang);
            withNull.add(null);
            boolean oThrew = false;
            try {
                mo.setItems(withNull, new java.util.function.Function<ScPerson, String>() {
                    public String apply(ScPerson p) { return p.name; }
                });
            } catch (IllegalArgumentException e) { oThrew = true; }
            assert oThrew : "T2 对象 setItems null 元素应 IAE";
            oThrew = false;
            java.util.List<ScPerson> people = new ArrayList<ScPerson>();
            people.add(zhang);
            people.add(li);
            try { mo.setItems(people, null); } catch (IllegalArgumentException e) { oThrew = true; }
            assert oThrew : "T2 对象 setItems null 提炼函数应 IAE";
            mo.setItems(people, new java.util.function.Function<ScPerson, String>() {
                public String apply(ScPerson p) { return p.name; }
            });
            mo.setText("请 @张三 今天处理 @李四 的工单");
            assert mo.getMentioned().equals(java.util.Arrays.asList("张三", "李四"))
                    : "T2 名单口 getMentioned() 零变化, got " + mo.getMentioned();
            java.util.List<Object> got = mo.getMentionedItems();
            assert got.size() == 2 && got.get(0) == zhang && got.get(1) == li
                    : "T2 getMentionedItems 应与名单同序回对象本体, got " + got;
            // 字符串模式：对象映射清空（两口互切零残留）
            mo.setItems("王五");
            mo.setText("hello @王五");
            assert mo.getMentioned().contains("王五") : "T2 字符串口名单口回归, got " + mo.getMentioned();
            assert mo.getMentionedItems().isEmpty()
                    : "T2 字符串模式对象映射应为空, got " + mo.getMentionedItems();
        }

        // setEnabled 级联（审计 P1：组合层禁用原先不达 textArea）
        {
            AstMentions men = new AstMentions();
            men.setEnabled(false);
            assert !men.isEnabled() : "T2 外层应禁用";
            assert !men.textArea.isEnabled() : "T2 setEnabled(false) 应级联内层 textArea";
            men.setEnabled(true);
            assert men.isEnabled() && men.textArea.isEnabled() : "T2 恢复启用应级联";
        }

        // setSearchListener（远程检索通道）：输入即回调（当前全文 + 候选回填 sink）；
        // sink 回填候选并重算触发态（不回环再派 search）；null 项宽容忽略；独占槽 + null 清除
        {
            final AstMentions ms = new AstMentions();
            final java.util.List<String> searchGot = new ArrayList<String>();
            final java.util.List<java.util.function.Consumer<List<String>>> sinks =
                    new ArrayList<java.util.function.Consumer<List<String>>>();
            ms.setSearchListener(new java.util.function.BiConsumer<String, java.util.function.Consumer<List<String>>>() {
                public void accept(String text, java.util.function.Consumer<List<String>> sink) {
                    searchGot.add(text);
                    sinks.add(sink);
                }
            });
            ms.setText("呼叫 @张");   // 输入触发：items 空也回调（远程检索模式首屏）
            assert searchGot.size() == 1 && "呼叫 @张".equals(searchGot.get(0))
                    : "T2 输入应回调 search 监听（当前全文）, got " + searchGot;
            // sink 异步回填（远程检索完成）→ 候选替换 + @张 触发态重算
            //（sink 可从任意线程调用——本钉自主线程调，内部编排 EDT，故条件等待而非立即断言）
            sinks.get(0).accept(java.util.Arrays.asList("张三丰", "张无忌"));
            AwaitUtil.edtAwait(() -> ms.view.size() == 2, 3000, "T2 sink 回填后 @张 视图应为回填候选");
            assert "张三丰".equals(ms.view.get(0)) && "张无忌".equals(ms.view.get(1))
                    : "T2 sink 回填后 @张 视图应为回填候选, got " + ms.view;
            assert searchGot.size() == 1 : "T2 sink 回填不应回环再派 search, got " + searchGot;
            // null 项宽容忽略（远程回包不完全受信）——回填后按新名单过滤
            sinks.get(0).accept(java.util.Arrays.asList("赵六", null));
            // 先等 EDT 把本次回填整个跑完、再改文本：此前紧接着 setText，主线程改文档/重算视图与 EDT 上
            // 的回填写同一份文档和候选表并发——是本自检长期间歇性 ConcurrentModificationException / NPE
            // 噪音的来源（2026-11-27 定位消除）。用 invokeAndWait 空任务作 FIFO 屏障：EDT 队列先进先出，
            // 它必排在回填任务之后执行，返回时回填已整体落地（条件轮询则在候选表写完、触发态重算完成
            // 之前就可能返回，仍留竞争窗口）。
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { /* FIFO 屏障 */ } });
            } catch (Exception e) {
                throw new RuntimeException("T2 sink 回填屏障等待失败", e);
            }
            ms.setText("呼叫 @赵");
            AwaitUtil.edtAwait(() -> ms.view.size() == 1 && "赵六".equals(ms.view.get(0)),
                    3000, "T2 sink null 项应忽略且名单已替换");
            assert ms.view.size() == 1 && "赵六".equals(ms.view.get(0))
                    : "T2 sink null 项应忽略且名单已替换, got " + ms.view;
            assert searchGot.size() == 2 && "呼叫 @赵".equals(searchGot.get(1))
                    : "T2 二次输入应再次回调, got " + searchGot;
            // 独占槽：二次 set 替换；null 清除
            ms.setSearchListener(new java.util.function.BiConsumer<String, java.util.function.Consumer<List<String>>>() {
                public void accept(String text, java.util.function.Consumer<List<String>> sink) { }
            });
            searchGot.clear();
            ms.setText("再输入");
            assert searchGot.isEmpty() : "T2 setSearchListener 独占槽应替换先前监听";
            ms.setSearchListener(null);
            ms.setText("清除后");
            assert searchGot.isEmpty() : "T2 setSearchListener(null) 应清除";
        }

        System.out.println("AstMentions self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstMentions().selfCheck(); }

    /** W12-T2 自检用对象载体（toString 刻意 ≠ 名字——防实现误用 toString 当名单 key）。 */
    private static final class ScPerson {
        final String name;
        ScPerson(String name) { this.name = name; }
        @Override public String toString() { return "person@" + System.identityHashCode(this); }
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：文本。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TEXT;
    }
}
