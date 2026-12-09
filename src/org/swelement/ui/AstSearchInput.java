package org.swelement.ui;

import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 搜索框（AntD Input.Search）——组合了搜索图标 + 输入框 + 可选搜索按钮的专用组件。
 * <p>
 * 内部组合：{@link AstInput}（带 {@link AstIcon#SEARCH} 前缀图标）+
 * {@link AstButton}("搜索", PRIMARY)；布局 {@link BorderLayout}：CENTER = 输入框、
 * EAST = 按钮（{@link #setShowButton(boolean)} 为 false 时隐藏，仅回车触发）。
 * <ul>
 *   <li><b>回车提交</b>：按键绑定挂本组件 {@code WHEN_ANCESTOR_OF_FOCUSED_COMPONENT}——
 *       焦点宿主是内层文本域，按键沿祖先链解析到本绑定（AstScanField / AstTableCore
 *       同式先例）；</li>
 *   <li><b>按钮提交</b>：右侧 PRIMARY 按钮点击与回车走同一回调；</li>
 *   <li><b>回调契约</b>：{@link #addSearchListener(Consumer)} 收当前输入文本（不 trim、
 *       不清空——搜索语义保留关键词以便修改），EDT 上触发。</li>
 * </ul>
 *
 * <p>用法示例：
 * <pre>
 *   AstSearchInput search = new AstSearchInput("搜索关键词");
 *   search.setColumns(24);
 *   search.addSearchListener(keyword -&gt; doSearch(keyword));   // 回车或点按钮触发
 *   search.setShowButton(false);                              // 无按钮模式（仅回车）
 * </pre>
 */
public class AstSearchInput extends AstAbstractComponent {

    /** 内嵌输入框（带 SEARCH 前缀图标）。 */
    private final AstInput input;
    /** 右侧搜索按钮（PRIMARY 实心；setShowButton(false) 隐藏）。 */
    private final AstButton button;
    /** 搜索回调（回车或点按钮触发，EDT；收当前输入文本）。null = 未设置。 */
    private Consumer<String> searchListener;
    /** A5：搜索多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<String>> searchListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<String>>();
    /** 是否显示右侧搜索按钮（默认 true）。 */
    private boolean showButton = true;
    /** 实时搜索开关（I4：开 = 键入停顿去抖后即触发回调，回车/按钮即时触发不受影响）。 */
    private boolean liveSearch = false;
    /** 实时搜索去抖器（懒建，getDelayDebounce() 档）。 */
    private org.swelement.framework.util.Debouncer liveDebouncer;

    /**
     * 构造搜索框（无占位提示）。
     */
    public AstSearchInput() {
        this("");
    }

    /**
     * 构造搜索框。
     *
     * @param placeholder 占位提示文字（null 按空串处理）
     */
    public AstSearchInput(String placeholder) {
        setLayout(new BorderLayout(8, 0));   // 输入框与按钮间 8px 间距（spaceSm 档）
        input = new AstInput(placeholder == null ? "" : placeholder);
        input.setPrefixIcon(AstIcon.SEARCH);
        button = new AstButton(AstMessages.get("demo.search.button"), AstButton.Type.PRIMARY, false);
        button.addActionListener(e -> fireSearch());
        add(input, BorderLayout.CENTER);
        add(button, BorderLayout.EAST);
        // A1（2026-11-08）：外层退出 Tab 停靠——焦点委托内嵌 AstInput（级联直达内层 field）。
        // 须在 input 赋值后调用（时序约束）：JDK8 Component.setFocusable 由 true 转 false 时会查询
        // isFocusOwner()，本类已覆写为委托内嵌 input，input 未赋值即 NPE。
        setFocusable(false);
        // 回车提交：绑定挂本组件 WHEN_ANCESTOR_OF_FOCUSED_COMPONENT——内层文本域聚焦时
        // 按键沿祖先链解析到本绑定（AstScanField 同式先例）。前提（A1 后口径）：内嵌 AstInput 的
        // notify-field-accept 仅在真有人听时启用（其外层回车提交监听或直挂字段监听）；本类两者皆不注册
        // （input 不对外暴露）→ 恒禁用 → 不截停本绑定（selfCheck 真实按键钉守护）
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "astsearch-submit");
        getActionMap().put("astsearch-submit", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { fireSearch(); }
        });
    }

    // ==================== 公开 API ====================

    /**
     * 设置搜索回调（回车或点按钮触发，EDT 上调用；收当前输入文本）。
     * 传 null 仅清除回调，组件仍可用（提交照常，只是无业务动作）。
     *
     * @param listener 回调（Consumer&lt;String&gt;），null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addSearchListener} /
     *     {@link #removeSearchListener}（本口 null=清除；新 API null 抛 IAE）。
     */
    @Deprecated
    public void setSearchListener(Consumer<String> listener) {
        this.searchListener = listener;
    }

    /** A5：注册搜索监听（多播，注册序触发；回车/按钮/实时搜索触发路径回调）。null 抛 IAE。 */
    public void addSearchListener(java.util.function.Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        searchListeners.add(l);
    }

    /** A5：注销搜索监听。null/未注册无操作。 */
    public void removeSearchListener(java.util.function.Consumer<String> l) { searchListeners.remove(l); }

    /**
     * 实时搜索开关（I4 去抖落地，行为性 → Enabled 命名族）。
     * <p>
     * 开启后键入停顿 {@code theme().getDelayDebounce()}（默认 200ms）即触发
     * {@code searchListener}（去抖收敛，只触发末次）；回车/按钮仍即时触发。
     * 默认关闭（仅回车/按钮提交，语义不变）。
     *
     * @param enabled true 开启实时去抖搜索
     */
    public void setLiveSearchEnabled(boolean enabled) {
        this.liveSearch = enabled;
        if (enabled && liveDebouncer == null) {
            liveDebouncer = new org.swelement.framework.util.Debouncer(theme().getDelayDebounce());
            input.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { liveChanged(); }
                @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { liveChanged(); }
                @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { liveChanged(); }
            });
        }
    }

    /** 实时搜索是否开启。 */
    public boolean isLiveSearchEnabled() { return liveSearch; }

    /** 键入变化 → 去抖后触发实时搜索回调（仅在 liveSearch 开启时）。 */
    private void liveChanged() {
        if (!liveSearch) return;
        liveDebouncer.call(new Runnable() { public void run() { fireSearch(); } });
    }

    /**
     * 获取当前输入文本。
     *
     * @return 内嵌输入框中的文本
     */
    public String getText() {
        return input.getText();
    }

    /**
     * 设置输入文本。
     *
     * @param text 要设置的文本
     */
    public void setText(String text) {
        input.setText(text);
    }

    /**
     * 是否显示右侧搜索按钮。
     *
     * @return {@code true} 显示（默认）
     */
    public boolean isShowButton() {
        return showButton;
    }

    /**
     * 设置是否显示右侧搜索按钮（默认 true）。隐藏后仅回车触发搜索，
     * 首选宽度相应收窄（BorderLayout 不为隐藏组件留位）。
     *
     * @param show {@code true} 显示按钮，{@code false} 隐藏
     */
    public void setShowButton(boolean show) {
        if (this.showButton == show) return;
        this.showButton = show;
        button.setVisible(show);
        revalidate();
        repaint();
    }

    /**
     * 设置内嵌输入框列数（透传，决定首选宽度；高度由尺寸档位决定）。
     *
     * @param columns 列数
     */
    public void setColumns(int columns) {
        input.setColumns(columns);
    }

    /**
     * 设置启用/禁用状态（W12-T1，2026-11-15）：级联内嵌 input + 搜索按钮——组合层
     * super.setEnabled 只灰化容器，不级联子件则内嵌输入区与按钮仍可交互
     * （{@link AstInput#setEnabled(boolean)} :1111 先例）。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        input.setEnabled(enabled);
        button.setEnabled(enabled);
    }

    /** 触发搜索（回车/按钮共用）：回调收当前输入文本（不 trim、不清空）。 */
    private void fireSearch() {
        if (searchListener != null) searchListener.accept(input.getText());   // legacy 槽先（原体）
        for (java.util.function.Consumer<String> l : searchListeners.snapshot()) l.accept(input.getText());   // A5 多播（每监听器独立取当前文本）
    }

    // ==================== A1（2026-11-08）：焦点委托（级联至内嵌 AstInput 的内层 field） ====================

    /** A1：焦点委托内嵌 AstInput（级联直达内层 field）。 */
    @Override public boolean requestFocusInWindow() { return input.requestFocusInWindow(); }
    @Override public void requestFocus() { input.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return input.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return input.isFocusOwner(); }
    @Override public boolean hasFocus() { return input.hasFocus(); }

    // ==================== 自检 ====================

    /**
     * 断言自检：组合结构（SEARCH 前缀图标 + PRIMARY 搜索按钮）、文字传递（getText /
     * setText 代理）、按钮触发回调、回车触发（绑定存在 + Action 直驱）、无按钮模式
     * （隐藏 + 首选宽收窄 + 回车仍可触发）、listener 清除与离屏绘制。
     * <p>键盘口径（AstScanField 先例）：合成 ENTER 离屏可能被焦点管理器吞——
     * 以 WHEN_ANCESTOR InputMap 绑定存在锚定真实按键路径，行为断言走 Action 直驱。</p>
     */
    @Override
    protected void selfCheck() {
        // 组合结构：内嵌 AstInput 带 SEARCH 前缀图标 + PRIMARY 搜索按钮（BorderLayout CENTER/EAST）
        AstSearchInput si = new AstSearchInput("搜索关键词");
        assert si.isShowButton() : "默认应显示搜索按钮";
        assert countAstIconsIn(si.input) == 1 : "内嵌输入框应带 SEARCH 前缀图标, got " + countAstIconsIn(si.input);
        assert AstMessages.get("demo.search.button").equals(si.button.getText())
                : "按钮文案应取 demo.search.button, got " + si.button.getText();
        assert si.getComponents().length == 2 : "组合层应恰有输入框 + 按钮两个子组件";

        // 文字传递：getText / setText 代理内嵌输入框
        si.setText("hello");
        assert "hello".equals(si.getText()) : "getText/setText 应代理内嵌输入框, got " + si.getText();

        // 搜索回调：按钮触发（文字传递）
        final List<String> got = new ArrayList<String>();
        si.setSearchListener(t -> got.add(t));
        si.button.doClick();
        assert got.size() == 1 && "hello".equals(got.get(0))
                : "按钮触发应回传当前文本, got " + got;

        // 回车触发：WHEN_ANCESTOR 层 ENTER 绑定存在 + Action 直驱（合成 ENTER 可能被焦点管理器吞）
        Object binding = si.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        assert binding != null : "WHEN_ANCESTOR 层 ENTER 绑定应存在";
        Action submit = si.getActionMap().get(binding);
        assert submit != null : "astsearch-submit Action 应存在";
        si.setText("world");
        submit.actionPerformed(new ActionEvent(si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
        assert got.size() == 2 && "world".equals(got.get(1))
                : "回车触发应回传当前文本, got " + got;

        // 无按钮模式：隐藏 + 首选宽收窄 + 回车仍可触发
        Dimension withBtn = si.getPreferredSize();
        si.setShowButton(false);
        assert !si.isShowButton() && !si.button.isVisible() : "无按钮模式应隐藏按钮";
        assert si.getPreferredSize().width < withBtn.width
                : "无按钮模式首选宽应变窄: " + si.getPreferredSize().width + " vs " + withBtn.width;
        submit.actionPerformed(new ActionEvent(si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
        assert got.size() == 3 : "无按钮模式下回车仍应触发, got " + got.size();

        // listener 清除：提交不再触发业务回调
        si.setSearchListener(null);
        submit.actionPerformed(new ActionEvent(si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
        assert got.size() == 3 : "listener 清除后不应触发, got " + got.size();

        // 离屏绘制不抛异常（组合层 + 内嵌输入框/按钮整树）
        si.setShowButton(true);
        Dimension ps = si.getPreferredSize();
        si.setSize(ps);
        si.doLayout();
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                ps.width, ps.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { si.paint(g); } finally { g.dispose(); }

        // ---- I4 实时去抖搜索：默认关；开后键入停顿仅触发末次；回车不受去抖影响 ----
        AstSearchInput lv = new AstSearchInput("live");
        assert !lv.isLiveSearchEnabled() : "实时搜索默认关";
        final List<String> lvGot = new ArrayList<String>();
        lv.setSearchListener(t -> lvGot.add(t));
        lv.setText("a");                    // liveSearch 未开：键入不触发
        try { Thread.sleep(260); } catch (InterruptedException ignore) {}
        assert lvGot.isEmpty() : "未开实时搜索时键入不得触发回调";
        lv.setLiveSearchEnabled(true);
        lv.setText("ab");                   // setText 经 document → 去抖窗口内连续两次
        lv.setText("abc");
        AwaitUtil.edtAwait(() -> lvGot.size() == 1 && "abc".equals(lvGot.get(0)), 3000, "debounce delivered last text");
        assert lvGot.size() == 1 && "abc".equals(lvGot.get(0))
                : "去抖应只触发末次文本, got " + lvGot;

        // ---- A1（2026-11-08）：焦点委托——外层 requestFocusInWindow 级联直达内嵌 AstInput 的内层 field ----
        final AstSearchInput siA1 = new AstSearchInput("A1");
        final Throwable[] siA1Err = {null};
        final javax.swing.JFrame[] siA1f = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("A1 si");
                f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
                f.add(siA1); f.setVisible(true); siA1f[0] = f;
                siA1.requestFocusInWindow();
            }}); } catch (Throwable t) { siA1Err[0] = t; }
            if (siA1Err[0] != null) throw new RuntimeException(siA1Err[0]);
            // 焦点授予是异步的（原生窗口获焦事件排队），非 EDT 条件等待至内层 field 获焦
            AwaitUtil.edtAwait(() -> {
                javax.swing.text.JTextComponent t = innerTextOf(siA1);
                return t != null && t.isFocusOwner();
            }, 3000, "A1 SearchInput 委托焦点直达内层 field");
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.text.JTextComponent t = innerTextOf(siA1);
                assert t.isFocusOwner() : "A1 委托后内层 field 应持焦";
                assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != siA1
                        : "外层不应成为焦点宿主";
                assert siA1.hasFocus() : "hasFocus() 应镜像内层";
            }}); } catch (Throwable t) { siA1Err[0] = t; }
            if (siA1Err[0] != null) throw new RuntimeException(siA1Err[0]);
            // ---- 真实按键回归钉（A1 修复轮）：可见窗 ENTER 投递内层 field → searchListener 恰一次 ----
            //   上方回车断言走 Action 直驱，锚不住「内层 field 吞 Enter」类缺陷（WHEN_ANCESTOR 绑定
            //   被截停时直驱照绿）——本钉走真实按键路径（焦点宿主 = 内嵌 AstInput 的内层 field）。
            final List<String> keyGot = new ArrayList<String>();
            siA1.setSearchListener(new Consumer<String>() { public void accept(String k) { keyGot.add(k); }});
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { siA1.setText("kw"); }}); }
            catch (Throwable t) { siA1Err[0] = t; }
            if (siA1Err[0] != null) throw new RuntimeException(siA1Err[0]);
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new KeyEvent(
                    innerTextOf(siA1), KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
            AwaitUtil.edtAwait(() -> keyGot.size() == 1, 3000,
                    "A1 真实 ENTER 应经 WHEN_ANCESTOR 绑定触发搜索（内层 field 不得吞 Enter）");
            try { Thread.sleep(250); SwingUtilities.invokeAndWait(new Runnable() { public void run() { }}); }   // 可见性屏障
            catch (Throwable t) { siA1Err[0] = t; }
            if (siA1Err[0] != null) throw new RuntimeException(siA1Err[0]);
            assert keyGot.size() == 1 && "kw".equals(keyGot.get(0))
                    : "真实 ENTER 应恰触发一次搜索且收当前文本, got " + keyGot;
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { siA1f[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- A5：监听器多播（searchListener；样板同 AstInputNumber/AstCascader）----
        // 触发走用户路径：回车提交（既有 Action 直驱范式——合成 ENTER 离屏可能被焦点管理器吞）
        {
            AstSearchInput a5si = new AstSearchInput("a5");
            final List<String> a5siOrder = new ArrayList<String>();
            Consumer<String> a5siL1 = t -> a5siOrder.add("一:" + t);
            Consumer<String> a5siL2 = t -> a5siOrder.add("二:" + t);
            a5si.addSearchListener(a5siL1);
            a5si.addSearchListener(a5siL2);
            Object a5Binding = a5si.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                    .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
            Action a5Submit = a5si.getActionMap().get(a5Binding);
            assert a5Submit != null : "A5 前提：astsearch-submit Action 应存在";
            // ① 双监听按注册序都触发
            a5si.setText("q1");
            a5Submit.actionPerformed(new ActionEvent(a5si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
            assert a5siOrder.equals(java.util.Arrays.asList("一:q1", "二:q1"))
                    : "① 双监听注册序触发: " + a5siOrder;
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            a5siOrder.clear();
            a5si.removeSearchListener(a5siL1);
            a5si.removeSearchListener(a5siL1);
            a5si.removeSearchListener(null);
            a5si.removeSearchListener(t -> {});
            a5si.setText("q2");
            a5Submit.actionPerformed(new ActionEvent(a5si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
            assert a5siOrder.equals(java.util.Arrays.asList("二:q2"))
                    : "③ remove 幂等后仅 l2: " + a5siOrder;
            // ④ add(null) IAE
            boolean a5siThrew = false;
            try { a5si.addSearchListener(null); } catch (IllegalArgumentException e) { a5siThrew = true; }
            assert a5siThrew : "④ addSearchListener(null) 应抛 IAE";
            // ⑤ 旧 setter 回归：legacy 槽先/多播后 + null 行为原样（null=清除不抛，本口独有语义）
            a5si.setSearchListener(new Consumer<String>() {
                /** 收听。 */
                public void accept(String t) { a5siOrder.add("旧:" + t); }
            });
            a5siOrder.clear();
            a5si.setText("q3");
            a5Submit.actionPerformed(new ActionEvent(a5si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
            assert a5siOrder.equals(java.util.Arrays.asList("旧:q3", "二:q3"))
                    : "⑤ legacy 先/多播后: " + a5siOrder;
            a5si.setSearchListener(null);   // 旧口 null=清除原样（组件仍可用）
            a5siOrder.clear();
            a5si.setText("q4");
            a5Submit.actionPerformed(new ActionEvent(a5si, ActionEvent.ACTION_PERFORMED, "astsearch-submit"));
            assert a5siOrder.equals(java.util.Arrays.asList("二:q4"))
                    : "⑤ 旧 setter null=清除原样（legacy 静默、多播照常）: " + a5siOrder;
        }

        // ---- W12-T1（2026-11-15）：setEnabled 级联（input+button 双口——AstInput :1111 先例）----
        AstSearchInput en = new AstSearchInput("T1");
        en.setEnabled(false);
        assert !en.isEnabled() : "W12-T1 外层应禁用";
        assert !en.input.isEnabled() && !en.button.isEnabled()
                : "W12-T1 禁用应级联内嵌 input+button";
        en.setEnabled(true);
        assert en.isEnabled() && en.input.isEnabled() && en.button.isEnabled()
                : "W12-T1 恢复启用应级联";

        System.out.println("AstSearchInput self-check OK");
    }

    /** A1 自检辅助：包装容器 → AstInput → 内层文本组件（两级）。 */
    private static javax.swing.text.JTextComponent innerTextOf(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents()) {
            if (ch instanceof AstInput) {
                for (java.awt.Component g : ((java.awt.Container) ch).getComponents())
                    if (g instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) g;
            }
        }
        return null;
    }

    /** 测试辅助：统计组件子树中的 AstIcon 数量。 */
    private static int countAstIconsIn(java.awt.Container c) {
        int n = 0;
        for (java.awt.Component cc : c.getComponents()) {
            if (cc instanceof AstIcon) n++;
            if (cc instanceof java.awt.Container) n += countAstIconsIn((java.awt.Container) cc);
        }
        return n;
    }

    /**
     * 自检入口：验证组合结构、文字传递、回车/按钮触发、无按钮模式与绘制契约。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSearchInput("test").selfCheck();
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
