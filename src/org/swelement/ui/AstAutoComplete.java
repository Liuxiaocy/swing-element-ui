package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.PopupPositioner;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AwaitUtil;
import org.swelement.framework.util.Debouncer;

import javax.swing.*;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 自动完成输入 — 包装既有 {@link AstInput}，按当前文本包含匹配候选并在输入框下方
 * 以 {@link AnimatedPopup} 弹出候选列表（mac 批 4）。
 * <p>
 * 功能特性：
 * <ul>
 *   <li>包含匹配：候选包含当前输入文本（忽略大小写，评审批 D 从前缀改为 contains）</li>
 *   <li>最多展示 8 条候选（超出截断）</li>
 *   <li>键盘 ↑↓ 选择、Enter 确认回写文本、Esc 关闭；鼠标点击候选同样回写</li>
 *   <li>候选高亮匹配前缀：加粗 + primary 加深色（对白色弹层底 ≥ 4.5:1，WCAG AA）</li>
 *   <li>{@link #addCompletionListener(Consumer)}：确认选择时回调选中值</li>
 *   <li>W9 表单集成：{@link #getFormValue()} = 选中项值（未选中时为当前输入文本——确认候选即
 *       回写进内嵌输入框文本，两态同一通道）；{@link #setInvalid(boolean)} 红框同步内层输入框；
 *       {@link #setEnabled(boolean)} 连动内嵌输入框</li>
 *   <li>W12-T2 对象候选：{@link #setSuggestions(List, Function)}——候选以对象本体存储、
 *       提炼函数提炼展示/匹配文案（字符串两口走恒等提炼零变化）；完成回调双轨——既有
 *       {@code Consumer<String>} 广播提炼值（零破坏），{@link #addObjectCompletionListener(Consumer)}
 *       回对象本体</li>
 *   <li>W12-T2 候选提供器：{@link #setSuggestionProvider(Function)}——输入经
 *       {@link Debouncer} 防抖（{@code theme().getDelayDebounce()} 档，窗口内连续输入只取末次）
 *       后在后台线程拉取候选，结果 EDT 回填按既有 contains 口径过滤展示</li>
 * </ul>
 *
 * <p>用法示例：
 * <pre>
 *   AstInput input = new AstInput("请输入框架名");
 *   AstAutoComplete ac = new AstAutoComplete(input);
 *   ac.setSuggestions(java.util.Arrays.asList("swing", "swt", "javafx"));
 *   ac.addCompletionListener(v -> System.out.println("选中: " + v));
 * </pre>
 *
 * <p>设计要点：
 * <ul>
 *   <li>组合而非继承：构造时把传入的 AstInput 放入自身 BorderLayout.CENTER，
 *       不修改 AstInput 任何源码；通过遍历子组件定位其内嵌 JTextComponent
 *       挂接 DocumentListener / KeyListener / 焦点监听</li>
 *   <li>浮层复用 {@link AnimatedPopup}（同 AstInput 输入建议）：白色圆角底、阴影、
 *       方向定位与窗口外点击关闭均由其承担</li>
 *   <li>回写文本用 updatingText 守卫，避免 setText 触发的 DocumentEvent 重新弹层</li>
 * </ul>
 */
public class AstAutoComplete extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstAutoComplete.class);

    /** 尺寸档位：大号（高 40，透传内嵌 {@link AstInput}）。 */
    public static final int SIZE_LARGE = 0,
        /** 尺寸档位：默认（高 32）。 */ SIZE_DEFAULT = 1,
        /** 尺寸档位：小号（高 28）。 */ SIZE_SMALL = 2;

    /** 单条候选行高（px）：S-12 选项行高统一 32（原 34，与 Select/Cascader/Input 建议同档）。 */
    private static final int ITEM_HEIGHT = 32;
    /** 最多展示的候选条数。 */
    private static final int MAX_ITEMS = 8;

    /** 被包装的输入框（同时是浮层的定位锚点）。 */
    private final AstInput input;
    /** 内嵌文本组件（AstInput 的输入行，挂接监听用）。 */
    private final JTextComponent editor;
    /** 全量候选（W12-T2 泛化：对象模式存对象本体，字符串模式存 String——提炼函数恒等时两态同构）。 */
    private final List<Object> suggestions = new ArrayList<Object>();
    /** 当前浮层内候选（前缀匹配 + 截断后，提炼文案）。 */
    private final List<String> filtered = new ArrayList<String>();
    /** 当前浮层内候选的对象本体（W12-T2：与 {@link #filtered} 逐位平行——choose 回对象用）。 */
    private final List<Object> filteredObjects = new ArrayList<Object>();
    /** 对象 → 文案提炼函数（W12-T2 泛化；字符串模式恒等 {@link #IDENTITY_LABEL}）。 */
    private Function<Object, String> labelFn = IDENTITY_LABEL;
    /** 完成监听器（提炼值广播——既有口零变化）。 */
    private final List<Consumer<String>> completionListeners = new ArrayList<Consumer<String>>();
    /** 对象完成监听器（W12-T2：确认候选后回对象本体——对象模式回载入对象，字符串模式回 String 文案）。 */
    private final List<Consumer<Object>> objectCompletionListeners = new ArrayList<Consumer<Object>>();
    /** 恒等提炼（W12-T2：字符串候选即文案）。 */
    private static final Function<Object, String> IDENTITY_LABEL = new Function<Object, String>() {
        @Override public String apply(Object o) { return (String) o; }
    };
    /** 当前档位镜像（布局 T12：AstInput 无档位读口，本地镜像供 getSizeTier 读回）。
     *  仅经本组件 {@code setSize(int)} / {@code setSize(SizeTier)} 写入时准确——
     *  直接调用内嵌 {@link AstInput#setSize(int)} 会绕过镜像产生漂移。 */
    private int size = SIZE_DEFAULT;

    /** 候选浮层。 */
    private AnimatedPopup popup;
    /** 候选行容器。 */
    private JPanel itemsPanel;
    /** 键盘当前高亮项索引（-1 = 未选）。 */
    private int selectedIndex = -1;
    /** 当前鼠标 hover 的候选行（null = 无）。行高亮经 rowHover 通道 150ms 过渡（评审批 D）。 */
    private CompletionItem hoveredRow;
    /** 本次匹配使用的前缀（用于候选高亮渲染）。 */
    private String matchedPrefix = "";
    /** 回写文本守卫：choose→setText 触发的 DocumentEvent 不再刷新弹层。 */
    private boolean updatingText = false;
    /** W12-T2：候选提供器（null = 未设；非空时文本变化走防抖 + 后台线程取数，静态匹配被接管）。 */
    private Function<String, List<String>> suggestionProvider;
    /** W12-T2：provider 防抖器（懒建，{@code theme().getDelayDebounce()} 档——AstSearchInput liveDebouncer 同款）。 */
    private Debouncer providerDebouncer;
    /** W12-T2：provider 取数代次（每次输入递增；慢查询返回时代次不匹配即陈旧结果，EDT 上丢弃）。 */
    private int providerGeneration;

    /**
     * 构造自动完成包装器。
     *
     * @param input 被包装的输入框，不能为 null；构造后该输入框成为本组件内容
     * @throws IllegalArgumentException 如果 input 为 null
     */
    public AstAutoComplete(AstInput input) {
        if (input == null) throw failConstruction("input must not be null");
        this.input = input;
        setLayout(new BorderLayout());
        add(input, BorderLayout.CENTER);
        // A1（2026-11-08）：外层退出 Tab 停靠——焦点委托内嵌 AstInput（级联直达内层 field）。
        // 须在 input 赋值后调用（时序约束）：JDK8 Component.setFocusable 由 true 转 false 时会查询
        // isFocusOwner()，本类已覆写为委托内嵌 input，input 未赋值即 NPE。
        setFocusable(false);
        this.editor = findEditor(input);
        // 行 hover 过渡（评审批 D）：fast 档 150ms（与 Select 行 hover 同节奏）
        anim.register("rowHover", theme().getAnimFast(), Easing::easeInOut);
        if (editor == null) {   // 批二十一复审：assert 在 -ea 关闭后变裸 NPE——生产路径用 IAE
            throw failConstruction("AstInput 内未找到文本组件（内部结构变更？）");
        }
        // 文本变化 → 刷新候选浮层（未挂载/回写守卫时跳过）
        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
            public void changedUpdate(DocumentEvent e) { }
        });
        // 键盘：↑↓ 选择、Enter 确认、Esc 关闭
        editor.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (popup == null || popup.getParent() == null || filtered.isEmpty()) return;
                int k = e.getKeyCode();
                if (k == KeyEvent.VK_DOWN) { moveSelection(1); e.consume(); }
                else if (k == KeyEvent.VK_UP) { moveSelection(-1); e.consume(); }
                else if (k == KeyEvent.VK_ENTER) {
                    if (selectedIndex >= 0 && selectedIndex < filtered.size()) {
                        choose(filtered.get(selectedIndex), filteredObjects.get(selectedIndex));
                        e.consume();
                    }
                }
                else if (k == KeyEvent.VK_ESCAPE) { hidePopup(); e.consume(); }
            }
        });
        // 失焦收起浮层（点击候选不受影响：候选行不抢焦点）
        editor.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) { hidePopup(); }
        });
    }

    // ==================== 公开 API ====================

    /**
     * 设置候选列表（自动去重，null 单项忽略；null/空列表清空并收起浮层）。
     *
     * @param items 候选项，可为 null
     */
    public void setSuggestions(List<String> items) {
        setSuggestions(items == null ? new String[0] : items.toArray(new String[0]));
    }

    /**
     * 设置候选列表（varargs 形式）。字符串模式——提炼函数复位为恒等（候选即文案）。
     *
     * @param items 候选项，可为 null
     */
    public void setSuggestions(String... items) {
        labelFn = IDENTITY_LABEL;
        suggestions.clear();
        if (items != null) {
            for (String s : items) if (s != null && !suggestions.contains(s)) suggestions.add(s);
        }
        refresh();
    }

    /**
     * 设置对象候选列表（W12-T2）：候选以对象本体存储，{@code labelFn} 提炼展示/匹配文案——
     * contains 匹配、弹层文案、回写文本均按提炼文案（同文案视为重复保留首个；null 对象项与
     * null 文案项忽略）。既有 {@link #setSuggestions(List)} / {@link #setSuggestions(String...)}
     * 两口零变化（字符串走恒等提炼——内部候选模型泛化的恒等同构）。
     * <p>完成回调双轨：既有 {@link #addCompletionListener(Consumer)} 广播提炼值（零破坏）；
     * {@link #addObjectCompletionListener(Consumer)} 回对象本体。</p>
     *
     * @param items   候选对象列表，null 视为清空
     * @param labelFn 对象 → 文案提炼函数，不能为 null
     * @param <T>     候选对象类型
     * @throws IllegalArgumentException labelFn 为 null 时抛出
     */
    public <T> void setSuggestions(List<T> items, Function<T, String> labelFn) {
        if (labelFn == null) throw new IllegalArgumentException("label function must not be null");
        this.labelFn = adapt(labelFn);
        suggestions.clear();
        if (items != null) {
            for (T t : items) {
                if (t == null) continue;
                String label = this.labelFn.apply(t);
                if (label == null || label.isEmpty()) continue;
                if (hasLabel(label)) continue;
                suggestions.add(t);
            }
        }
        refresh();
    }

    /** T 型提炼函数适配 Object 域（元素均经本类 API 写入，运行期类型安全）。 */
    @SuppressWarnings("unchecked")
    private static <T> Function<Object, String> adapt(final Function<T, String> f) {
        return new Function<Object, String>() {
            @Override public String apply(Object o) { return f.apply((T) o); }
        };
    }

    /** 候选是否已有同文案项（对象模式按提炼文案去重——与字符串模式 contains 去重同语义）。 */
    private boolean hasLabel(String label) {
        for (Object o : suggestions) {
            String s = labelOf(o);
            if (label.equals(s)) return true;
        }
        return false;
    }

    /** 提炼文案（对象 → 展示/匹配文案；字符串模式恒等）。 */
    private String labelOf(Object o) { return labelFn.apply(o); }

    /**
     * 添加完成监听器：用户通过 Enter 或点击确认某条候选后回调选中值（提炼值——W12-T2
     * 对象模式下为提炼文案，既有语义零变化；对象本体走 {@link #addObjectCompletionListener}）。
     *
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addCompletionListener(Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        completionListeners.add(l);
    }

    /**
     * 移除完成监听器。
     *
     * @param l 要移除的监听器
     */
    public void removeCompletionListener(Consumer<String> l) {
        completionListeners.remove(l);
    }

    /**
     * 添加对象完成监听（W12-T2）：用户通过 Enter 或点击确认某条候选后回调<b>对象本体</b>——
     * 对象模式（{@link #setSuggestions(List, Function)}）回载入的对象实例；字符串模式 /
     * 取数结果回 String 文案本身。既有 {@link #addCompletionListener(Consumer)}（提炼值
     * 广播）零破坏，两回调同一确认动作各自派发。
     *
     * @param l 监听器回调，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addObjectCompletionListener(Consumer<Object> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        objectCompletionListeners.add(l);
    }

    /** 移除对象完成监听（W12-T2）。null/未注册无操作。 */
    public void removeObjectCompletionListener(Consumer<Object> l) {
        objectCompletionListeners.remove(l);
    }

    // ==================== W12-T2（2026-11-15）：候选提供器（防抖 + 后台线程） ====================

    /**
     * 设置候选提供器（W12-T2，远程候选模式）：非 null 后文本变化不再走静态即时匹配，而是经
     * {@link Debouncer} 防抖（{@code theme().getDelayDebounce()} 档——窗口内连续输入只取末次，
     * 再次输入重置计时）后在<b>后台守护线程</b>调用 {@code provider.apply(当前输入文本)}，
     * 结果在 EDT 回填为候选并按既有 contains 口径过滤展示。
     * <ul>
     *   <li>线程：provider 在后台线程执行——须自行保证线程安全；回调抛出异常时本次取数作废
     *       （不弹层，UI 保持原状）；</li>
     *   <li>收敛：慢查询返回前若输入已变（取数代次不匹配）或 provider 已取消，陈旧结果直接
     *       丢弃；空文本（trim 后）不取数并收层（与静态口径一致）；</li>
     *   <li>共存：provider 非空期间 {@link #setSuggestions} 仍可预置候选，但每次取数结果会
     *       覆盖之（回填即字符串恒等模式）；</li>
     *   <li>{@code setSuggestionProvider(null)} 取消远程模式并放弃未决取数，回到纯静态候选。</li>
     * </ul>
     *
     * @param provider 候选提供器（当前输入文本 → 候选文案列表；null/空列表 = 无候选），null 取消
     */
    public void setSuggestionProvider(Function<String, List<String>> provider) {
        this.suggestionProvider = provider;
        if (provider == null && providerDebouncer != null) providerDebouncer.cancel();
    }

    /** provider 模式调度（EDT）：防抖提交取数（空文本取消未决取数并收层——静态空文本不弹同口径）。 */
    private void scheduleProviderFetch() {
        String q = input.getText();
        if (q.trim().isEmpty()) {
            if (providerDebouncer != null) providerDebouncer.cancel();
            hidePopup();
            return;
        }
        if (!isDisplayable()) return;
        if (providerDebouncer == null) providerDebouncer = new Debouncer(theme().getDelayDebounce());
        final int gen = ++providerGeneration;
        final String query = q;
        providerDebouncer.call(new Runnable() { public void run() { fetchSuggestionsAsync(query, gen); } });
    }

    /** 防抖到期（EDT）：后台守护线程执行 provider，结果经 EDT 回填（陈元代次丢弃）。 */
    private void fetchSuggestionsAsync(final String query, final int gen) {
        final Function<String, List<String>> provider = suggestionProvider;
        if (provider == null) return;
        Thread worker = new Thread(new Runnable() { public void run() {
            List<String> result;
            try { result = provider.apply(query); }
            catch (Throwable t) { return; }   // 提供器异常：本次取数作废（UI 保持原状）
            final List<String> res = result;
            SwingUtilities.invokeLater(new Runnable() { public void run() {
                if (gen != providerGeneration || suggestionProvider == null) return;   // 陈旧结果 / 已取消
                labelFn = IDENTITY_LABEL;   // 取数结果即文案——回填恒等模式
                suggestions.clear();
                if (res != null) {
                    for (String s : res) {
                        if (s != null && !suggestions.contains(s)) suggestions.add(s);
                    }
                }
                refreshStatic();
            }});
        }}, "ast-autocomplete-provider");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * 获取被包装的输入框。
     *
     * @return 构造时传入的 AstInput
     */
    public AstInput getInput() { return input; }

    /**
     * 设置尺寸档位（布局 T12 档位补齐）：透传给内嵌 {@link AstInput#setSize(int)}，
     * 档位状态为镜像（见字段注释），经本组件 API 写入时准确；高度实际由内嵌输入框决定。
     *
     * @param size 尺寸档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当 size 不在有效范围内时抛出
     */
    public void setSize(int size) {
        // 评审整改：先守卫后写镜像/转发（对齐全库其余 21 个档位组件），
        // 非法档不得在 AstInput 抛 IAE 前污染 getSizeTier() 查询态
        if (size < SIZE_LARGE || size > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + size);
        this.size = size;
        input.setSize(size);
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11/T12 统一入口）。
     * 序数与旧 int 档位一致，内部转发 {@link #setSize(int)}。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 查询当前尺寸档位。
     *
     * @return 尺寸档位常量：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return size; }

    // ==================== W9 表单集成（FormValueProvider / FormInvalidMarker / setEnabled 连动） ====================

    /**
     * 获取表单值（W9 表单值契约）：选中项值——未选中时为当前输入文本。两态同一通道：
     * Enter/点击确认的候选值即回写进内嵌 {@link AstInput} 的文本，故取值恒为该文本
     * （机器格式 = 文本本身，无显示格式转换）；空态返回 {@code ""}。
     *
     * @return 内嵌输入框当前文本
     */
    @Override public String getFormValue() { return input.getText(); }

    /**
     * 设置表单值（W9）：写回内嵌输入框文本。走 {@code updatingText} 守卫（与确认候选的
     * 回写同款）——程序回填不刷新候选浮层（表单 reset 不应弹出建议层）。文本通道无解析
     * 失败路径，reset 回填宽容口径天然成立（不抛）。
     *
     * @param v 表单值字符串，null 视为空串
     */
    @Override public void setFormValue(String v) {
        updatingText = true;
        try { input.setText(v == null ? "" : v); } finally { updatingText = false; }
    }

    /**
     * 设置校验无效状态（W9）：红框同步内层输入框——内嵌 {@link AstInput} 已实现
     * {@link FormInvalidMarker}（invalidInk 描边，danger 派生 ≥3:1），直接委托，
     * 本包装容器自身不绘制。
     *
     * @param inv true 亮红框，false 恢复正常
     */
    @Override public void setInvalid(boolean inv) { input.setInvalid(inv); }

    /**
     * 设置启用/禁用状态（W9）：覆写连动内嵌 {@link AstInput}。不覆写时
     * {@code AstForm.setFieldEnabled} 只置外层包装容器的 enabled 位，内层输入框仍可编辑
     * （审计缺陷：对本组件不生效）。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        input.setEnabled(enabled);
    }

    // ==================== 匹配与浮层 ====================

    /**
     * 计算当前应展示的候选：与 AstInput 建议同匹配口径——按提炼文案先 trim、再做
     * {@link java.util.Locale#ROOT} 忽略大小写的 contains 匹配，按候选原顺序最多取
     * {@value #MAX_ITEMS} 条（W12-T2 泛化：对象按提炼文案匹配，对象本体平行回填 outObjs）。
     * <p>与 AstInput 的差异仅在空文本（trim 后）：AstInput 返回全部建议，
     * 此处返回空列表不弹浮层（弹空建议无意义，需输入后再匹配）。</p>
     *
     * @param outLabels 匹配文案回填（原顺序、上限内），不为 null
     * @param outObjs   与 outLabels 逐位平行的对象本体回填，不为 null
     */
    private void computeFilteredInto(List<String> outLabels, List<Object> outObjs) {
        if (suggestions.isEmpty()) return;
        String p = input.getText().trim();
        if (p.isEmpty()) return; // 空文本不弹（AstInput 此处返回全量；弹空建议无意义）
        String lp = p.toLowerCase(java.util.Locale.ROOT);
        for (Object o : suggestions) {
            String s = labelOf(o);
            if (s == null) continue;
            if (s.toLowerCase(java.util.Locale.ROOT).contains(lp)) {
                outLabels.add(s);
                outObjs.add(o);
                if (outLabels.size() >= MAX_ITEMS) break;
            }
        }
    }

    /**
     * 计算当前应展示的候选（文案列表）：对象通道见 {@link #computeFilteredInto}。
     *
     * @return 匹配结果（提炼文案），不为 null
     */
    List<String> computeFiltered() {
        List<String> labels = new ArrayList<String>();
        computeFilteredInto(labels, new ArrayList<Object>());
        return labels;
    }

    /** 文本变化统一入口：provider 模式走防抖取数，否则静态即时刷新（回写守卫时跳过）。 */
    private void refresh() {
        if (updatingText) return;
        if (suggestionProvider != null) { scheduleProviderFetch(); return; }
        refreshStatic();
    }

    /** 静态候选路径（原 refresh 体）：按当前文本过滤 + 弹层（未挂载时跳过）。 */
    private void refreshStatic() {
        // 2026-11-30 用户实测：键入会改变输入框首选宽（FlowLayout 等流式容器下输入框随文字
        // 伸缩），resize 事件经弹层上下文监听整体关闭候选层——「每敲一键弹层闪断/挪位」。
        // 键入引发的 resize 是自体连锁而非外部上下文变化，弹层存活期统一抑制（外部点击/
        // Esc/失焦仍正常关闭）
        if (popup != null) popup.suppressNextInvokerResizeRelocate(1000);
        if (!isDisplayable()) return;
        List<String> labels = new ArrayList<String>();
        List<Object> objs = new ArrayList<Object>();
        computeFilteredInto(labels, objs);
        filtered.clear();
        filtered.addAll(labels);
        filteredObjects.clear();
        filteredObjects.addAll(objs);
        selectedIndex = -1;
        if (labels.isEmpty()) { hidePopup(); return; }
        try {
            rebuildItems(labels, objs, input.getText());
            if (popup.getParent() == null) {
                popup.show(input, AnimatedPopup.Direction.BELOW);
                // 2026-11-30 用户实测：挂载弹层引发宿主层级重排 → 输入框收到 resize 事件 →
                // dismissForContextChange 整体关闭（弹层刚出现即消失）——抑制一次 resize 事件
                //（AstSelect choose 同款 600ms 抑制口）
                popup.suppressNextInvokerResizeRelocate(600);
                repositionPopup();   // 首开即左对齐（BELOW 居中定位的左缘会随弹层宽漂移）
            } else {
                // 淡出未完成时刷新出非空候选：撤销进行中的关闭（否则收尾回调会把弹层整体
                // 摘除——「每敲一键弹层闪断」根因之一）
                popup.cancelClose();
                repositionPopup();
            }
        } catch (Throwable t) {
            // detach-safe：自检拆解期浮层竞态吞掉（同 AstInput 输入建议兜底）
        }
    }

    /** 懒创建浮层：候选行容器 + 滚动面板（幂等）。 */
    private AnimatedPopup getPopup() {
        if (popup == null) {
            popup = new AnimatedPopup();
            popup.setDismissOnOutsideClick(true);
            itemsPanel = new JPanel();
            itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
            itemsPanel.setOpaque(false);
            JScrollPane sp = new JScrollPane(itemsPanel);
            sp.setBorder(null);
            sp.setOpaque(false);
            sp.getViewport().setOpaque(false);
            sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            popup.getContent().add(sp, BorderLayout.CENTER);
        }
        return popup;
    }

    /** 重建候选行内容并按条数自适应浮层尺寸（objs 与 items 逐位平行——行携带对象本体）。 */
    private void rebuildItems(List<String> items, List<Object> objs, String prefix) {
        getPopup(); // 确保 popup + items 面板已创建（幂等）
        this.matchedPrefix = prefix == null ? "" : prefix;
        itemsPanel.removeAll();
        for (int i = 0; i < items.size(); i++) {
            String s = items.get(i);
            int idx = indexOfIgnoreCase(s, matchedPrefix);
            itemsPanel.add(new CompletionItem(s, objs.get(i), idx, idx >= 0 ? matchedPrefix.length() : 0));
        }
        int h = Math.min(items.size() * ITEM_HEIGHT, MAX_ITEMS * ITEM_HEIGHT);
        JScrollPane sp = (JScrollPane) popup.getContent().getComponent(0);
        int w = Math.max(input.getWidth(), 160);
        sp.setPreferredSize(new Dimension(w, Math.max(ITEM_HEIGHT, h)));
        // 2026-11-30 间距审计：显式钉弹层总尺寸（含 2×阴影外扩）——原仅设 sp 首选，
        // 弹层自身 pref 在内容隐藏期（入场快照）量出 16×16 空壳，首开是细条、逐键重算
        popup.setPreferredSize(new Dimension(w + 2 * AnimatedPopup.shadowPad(),
                Math.max(ITEM_HEIGHT, h) + 2 * AnimatedPopup.shadowPad()));
        sp.revalidate();
        popup.getContent().revalidate();
    }

    /** 忽略大小写的 contains 首次命中索引；未命中 -1（与 computeFiltered 同匹配口径）。 */
    private static int indexOfIgnoreCase(String s, String sub) {
        if (sub.isEmpty()) return -1;
        return s.toLowerCase(java.util.Locale.ROOT).indexOf(sub.toLowerCase(java.util.Locale.ROOT));
    }

    /** 浮层已展示时随输入框重新定位（同 AstInput 输入建议）。 */
    private void repositionPopup() {
        if (popup == null || popup.getParent() == null) return;
        Dimension ps = popup.measuredPreferredSize();   // 入场快照期内容隐藏——临时恢复可见测量（同 mentions 口径）
        Window w = SwingUtilities.getWindowAncestor(this);
        if (!(w instanceof RootPaneContainer)) return;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        Rectangle inv = new Rectangle(input.getLocationOnScreen(), input.getSize());
        // 2026-11-30 用户实测修复：原 Direction.BELOW 居中定位——弹层宽随候选文本变化，
        // 左缘随之漂移（宽于输入框时超出左缘，键入逐字左下移动）。改为左对齐输入框 +
        // 越右屏钳制 + 底部放不下翻上（左缘稳定不随键入漂移）
        Point p = new Point(inv.x, inv.y + inv.height + 2);
        if (p.x + ps.width > screen.x + screen.width - 8) {
            p.x = Math.max(screen.x + 8, screen.x + screen.width - 8 - ps.width);
        }
        if (p.y + ps.height > screen.y + screen.height - 8
                && inv.y - ps.height >= screen.y + 8) {
            p.y = inv.y - ps.height - 2;
        }
        SwingUtilities.convertPointFromScreen(p, lp);
        popup.setBounds(p.x, p.y, ps.width, ps.height);
        lp.repaint(p.x, p.y, ps.width, ps.height);
 
        // 调试输出由日志阈值控制（-Dswing.element.log.level=debug）；消息要现算尺寸，低于阈值就不拼
        if (LOG.isDebugEnabled()) {
            LOG.debug("[AC-repos] pref=" + ps + " setBounds=" + popup.getBounds() + " spPref="
                    + ((javax.swing.JScrollPane) popup.getContent().getComponent(0)).getViewport().getView().getPreferredSize());
        }
   }

    /** 键盘上下移动高亮项（夹取在候选范围内，不循环；同 AstInput 语义）。 */
    private void moveSelection(int dir) {
        if (filtered.isEmpty()) return;
        int idx = selectedIndex;
        if (idx < 0) idx = (dir > 0) ? -1 : 0;
        int n = Math.max(0, Math.min(filtered.size() - 1, idx + dir));
        selectedIndex = n;
        itemsPanel.repaint();
        Component c = itemsPanel.getComponent(n);
        if (c instanceof JComponent) ((JComponent) c).scrollRectToVisible(c.getBounds());
    }

    /**
     * 确认选择：回写文本（守卫刷新）、收起浮层、焦点与光标归还输入框、回调完成监听器
     * 双轨（提炼值 + 对象本体，W12-T2）。
     */
    private void choose(String value, Object payload) {
        updatingText = true;
        try { input.setText(value); } finally { updatingText = false; }
        hidePopup();
        for (Consumer<String> l : completionListeners) l.accept(value);
        for (Consumer<Object> l : objectCompletionListeners) l.accept(payload);
        editor.requestFocusInWindow();
        try { editor.setCaretPosition(editor.getDocument().getLength()); } catch (Exception ignored) {}
    }

    /** 收起浮层并清空选择状态。 */
    private void hidePopup() {
        selectedIndex = -1;
        filtered.clear();
        if (popup != null && popup.getParent() != null) {
            popup.hideWithAnimation(null);
        }
    }

    // ==================== A1（2026-11-08）：焦点委托（级联至内嵌 AstInput 的内层 field） ====================

    /** A1：焦点委托内嵌 AstInput（级联直达内层 field）。 */
    @Override public boolean requestFocusInWindow() { return input.requestFocusInWindow(); }
    @Override public void requestFocus() { input.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return input.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return input.isFocusOwner(); }
    @Override public boolean hasFocus() { return input.hasFocus(); }

    // ==================== 候选行 ====================

    /**
     * 计算高亮前缀色：从主题 primary 出发按"远离弹层底"方向派生（ensureContrast 同族公式，
     * AstBreadcrumb.hoverInk 同式）到对弹层底（fillBlank，light #FFFFFF 与旧白底一致，dark 随主题）
     * 对比度 ≥ 4.5:1（WCAG AA）。原 ×0.9 逐级加深循环只能加深、dark 下会把 primary 推成
     * 更深的蓝（对深底 1.04:1 不可读），故改用方向自适应的主题派生。
     */
    private Color prefixHighlight() {
        return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /**
     * 单条候选行：自绘 hover/键盘高亮背景 + 分段文本
     * （匹配前缀 = 加粗 + primary 加深色，其余 = textRegular），点击确认回写
     * （W12-T2：行携带对象本体 payload——确认时经 choose 回对象完成口）。
     */
    private class CompletionItem extends JPanel {
        final String value;
        final Object payload;   // W12-T2：与 value 对应的对象本体（字符串模式 = String 本身）
        final int matchStart;   // contains 匹配的起始索引（-1 = 无匹配段，不高亮）
        final int matchLen;

        CompletionItem(String v, Object payload, int matchStart, int matchLen) {
            this.value = v;
            this.payload = payload;
            this.matchStart = matchStart;
            this.matchLen = matchLen;
            setLayout(null);
            setOpaque(false);
            setFocusable(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    choose(CompletionItem.this.value, CompletionItem.this.payload);
                }
                public void mouseEntered(MouseEvent e) {
                    hoveredRow = CompletionItem.this;
                    anim.goTo("rowHover", 1f);
                    repaint();
                }
                public void mouseExited(MouseEvent e) {
                    if (hoveredRow == CompletionItem.this) hoveredRow = null;
                    anim.goTo("rowHover", 0f);
                    repaint();
                }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(120, ITEM_HEIGHT); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            boolean keyHl = selectedIndex >= 0 && filtered.get(selectedIndex).equals(value);
            // 行 hover 底色随 rowHover 通道 150ms 淡入淡出（评审批 D：原瞬时切换）
            float hoverA = (hoveredRow == this) ? anim.getProgress("rowHover") : 0f;
            if (keyHl) {
                g2.setColor(theme().getFillLight());
                g2.fillRect(0, 0, getWidth(), getHeight());
            } else if (hoverA > 0f) {
                Color hc = theme().getFillLight();
                g2.setColor(new Color(hc.getRed(), hc.getGreen(), hc.getBlue(),
                        Math.round(255 * hoverA)));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            Font plain = theme().getFontSmall();
            Font bold = plain.deriveFont(Font.BOLD);
            FontMetrics fm = g2.getFontMetrics(plain);
            int baseline = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            int x = theme().getSpaceMd(); // S1：候选项左缘 12→16（md token；下方 (x - startX) 同源换算）
            int startX = x;
            int maxW = getWidth() - theme().getSpaceMd() * 2;   // 2026-11-30 间距审计：省略量宽自 x=md 起——右端同样预留 md（原只扣一侧，省略行右墨 2px 贴缘） // S1：右侧预留 24→16（与左缘同档 md，对称）
            // 三段绘制（2026-10-05 修复：contains 匹配后高亮错位——输入 "va" 时 "JavaFX"
            // 高亮的是头部 "Ja" 而非索引 2 处的 "va"；旧实现 substring(0, prefixLen) 永远取头部）
            String before = matchStart > 0 ? value.substring(0, matchStart) : "";
            String match = matchStart >= 0 ? value.substring(matchStart, Math.min(matchStart + matchLen, value.length())) : "";
            String rest = matchStart >= 0 ? value.substring(matchStart + match.length()) : value;
            // 匹配前段：textRegular
            g2.setFont(plain);
            g2.setColor(theme().getTextRegular());
            if (!before.isEmpty()) {
                g2.drawString(before, x, baseline);
                x += fm.stringWidth(before);
            }
            // 匹配段：加粗 + 加深 primary（高亮落在实际 contains 命中的字符上）
            if (!match.isEmpty()) {
                g2.setFont(bold);
                FontMetrics fmb = g2.getFontMetrics(bold);
                g2.setColor(prefixHighlight());
                g2.drawString(match, x, baseline);
                x += fmb.stringWidth(match);
            }
            // 匹配后段：textRegular，超宽截断加省略号
            g2.setFont(plain);
            g2.setColor(theme().getTextRegular());
            if (fm.stringWidth(rest) + (x - startX) > maxW) {
                String ell = "\u2026";
                while (rest.length() > 0 && fm.stringWidth(rest) + fm.stringWidth(ell) + (x - startX) > maxW) {
                    rest = rest.substring(0, rest.length() - 1);
                }
                rest = rest + ell;
            }
            if (!rest.isEmpty()) g2.drawString(rest, x, baseline);
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 自检：① 参数校验与前缀过滤（大小写不敏感、空文本不匹配、8 条上限）；
     * ② 真实窗口内浮层展示 + 键盘 ↑↓/Enter 回写 + 监听器回调；
     * ③ 点击候选回写；④ 无匹配不弹/自动收起；⑤ Esc 关闭；
     * ⑥ 对比度（高亮前缀/正文 vs 白色弹层底 ≥ 4.5:1，含 element-dark 跨主题）。
     */
    @Override
    protected void selfCheck() {
        // S-12 行高统一：候选行 = 32（原 34）
        assert ITEM_HEIGHT == 32 : "候选行高应为 32, got " + ITEM_HEIGHT;
        // 评审批 D：行 hover 过渡 = fast 档（150ms），与 Select 行 hover 同节奏
        assert anim.get("rowHover") != null : "rowHover 动画通道应已注册";
        assert anim.get("rowHover").getBaseDurationMs() == theme().getAnimFast()
                : "行 hover 过渡应为 fast 档, got " + anim.get("rowHover").getBaseDurationMs();
        // 参数校验
        boolean threw = false;
        try { new AstAutoComplete(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null input";
        threw = false;
        try { new AstAutoComplete(new AstInput("x")).addCompletionListener(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null completion listener";

        // ---- 高亮落位（2026-10-05 修复回归：contains 匹配的高亮应落在实际命中字符上，
        //      而非候选头部——输入 "va" 时 "JavaFX" 应高亮索引 2 处的 "va" 而非 "Ja"）----
        assert indexOfIgnoreCase("JavaFX", "va") == 2 : "va 在 JavaFX 的命中索引应为 2";
        assert indexOfIgnoreCase("JavaFX", "jav") == 0 : "jav 前缀命中索引 0";
        assert indexOfIgnoreCase("JavaFX", "xyz") == -1 : "未命中 -1";
        assert indexOfIgnoreCase("JavaFX", "") == -1 : "空前缀不高亮（-1）";
        assert indexOfIgnoreCase("Spring Framework", "frame") == 7 : "中段命中";
        CompletionItem ci = new CompletionItem("JavaFX", "JavaFX", 2, 2);
        assert ci.matchStart == 2 && ci.matchLen == 2 && ci.matchStart + ci.matchLen <= 5
                : "CompletionItem 匹配段构造: start=" + ci.matchStart + " len=" + ci.matchLen;
        assert "JavaFX".equals(ci.payload) : "CompletionItem 应携带对象本体 payload（W12-T2）";
        CompletionItem noMatch = new CompletionItem("JavaFX", "JavaFX", -1, 0);
        assert noMatch.matchStart == -1 : "未命中项不高亮";
        // ---- 布局 T12：档位透传内嵌 AstInput（默认档行为零变化）----
        AstInput tin = new AstInput("档位");
        AstAutoComplete tac = new AstAutoComplete(tin);
        assert tac.getSizeTier() == AstInput.SIZE_DEFAULT : "默认档应为 SIZE_DEFAULT";
        assert tac.getPreferredSize().height == 32 : "默认档首选高 32（逐像素不变）, got " + tac.getPreferredSize().height;
        tac.setSize(AstInput.SIZE_LARGE);
        assert tac.getSizeTier() == AstInput.SIZE_LARGE && tac.getPreferredSize().height == 40
                : "setSize(int) 应透传 LARGE（高 40）";
        tac.setSize(SizeTier.SMALL);
        assert tac.getSizeTier() == AstInput.SIZE_SMALL && tac.getPreferredSize().height == 28
                : "setSize(SizeTier) 应透传 SMALL（高 28）";
        tac.setSize(SizeTier.DEFAULT);
        assert tac.getPreferredSize().height == 32 : "回默认档高 32";
        // 非法档：必抛 IAE 且镜像查询态不被污染（评审整改）
        int tacBefore = tac.getSizeTier();
        boolean tacThrew = false;
        try { tac.setSize(9); } catch (IllegalArgumentException e) { tacThrew = true; }
        assert tacThrew && tac.getSizeTier() == tacBefore
                : "非法档必须抛 IAE 且 getSizeTier() 保持原档, got " + tac.getSizeTier();

        // ---- contains 匹配（评审批 D：startsWith → contains；匹配口径同 AstInput：trim + ROOT 折叠，差异：空文本不弹）----
        AstAutoComplete ac = new AstAutoComplete(new AstInput("自动完成"));
        ac.setSuggestions("apple", "apricot", "banana", "Grape");
        ac.input.setText("AP"); // 忽略大小写 contains：apple/apricot/Grape 均含 "ap"
        List<String> f = ac.computeFiltered();
        assert f.size() == 3 : "'AP' contains 匹配 3 条, got " + f.size();
        assert f.contains("apple") && f.contains("apricot") && f.contains("Grape")
                : "'AP' 匹配内容错误: " + f;
        ac.input.setText("grap");
        f = ac.computeFiltered();
        assert f.size() == 1 && f.get(0).equals("Grape") : "'grap' → [Grape], got " + f;
        ac.input.setText("rap"); // 非前缀、仅子串 → contains 语义命中 Grape
        f = ac.computeFiltered();
        assert f.size() == 1 && f.get(0).equals("Grape") : "'rap' contains → [Grape], got " + f;
        ac.input.setText("");
        assert ac.computeFiltered().isEmpty() : "空文本不弹候选";
        ac.input.setText("   ");
        assert ac.computeFiltered().isEmpty() : "纯空白文本（trim 后空）不弹候选";
        ac.input.setText("  AP  "); // 批 C：与 AstInput 同口径，先 trim 再匹配
        f = ac.computeFiltered();
        assert f.size() == 3 : "'  AP  ' trim 后匹配 3 条, got " + f.size();
        ac.input.setText("zzz");
        assert ac.computeFiltered().isEmpty() : "无匹配为空";
        // 8 条上限
        String[] many = new String[12];
        for (int i = 0; i < 12; i++) many[i] = "s" + i;
        ac.setSuggestions(many);
        ac.input.setText("s");
        assert ac.computeFiltered().size() == 8 : "候选上限 8, got " + ac.computeFiltered().size();
        // setSuggestions(List) / null 清空
        java.util.List<String> lv = new ArrayList<String>();
        lv.add("only"); lv.add(null); lv.add("only");
        ac.setSuggestions(lv);
        ac.input.setText("on");
        f = ac.computeFiltered();
        assert f.size() == 1 && f.get(0).equals("only") : "List 去重后 1 条, got " + f;
        ac.setSuggestions((List<String>) null);
        assert ac.computeFiltered().isEmpty() : "null 候选清空";

        // ---- 真实窗口：浮层 + 键盘 + 点击 + 无匹配 + Esc ----
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JFrame frame = new JFrame("AstAutoComplete SC");
                frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                AstInput in = new AstInput("输入");
                AstAutoComplete acc = new AstAutoComplete(in);
                acc.setSuggestions("apple", "apricot", "banana", "cherry");
                final java.util.List<String> got = new ArrayList<String>();
                acc.addCompletionListener(v -> got.add(v));
                frame.getContentPane().setLayout(new BorderLayout());
                frame.getContentPane().add(acc, BorderLayout.NORTH);
                frame.setSize(320, 120);
                frame.setVisible(true);
                try {
                    // 文本变化 → 浮层自动弹出（评审批 D contains 语义：'a' 命中 3 条）
                    in.setText("a");
                    assert acc.popup != null && acc.popup.getParent() != null : "'a' 应弹出候选浮层";
                    assert acc.itemsPanel.getComponentCount() == 3
                            : "浮层 3 条候选, got " + acc.itemsPanel.getComponentCount();
                    // 键盘：↓ ↓ ↑ → 选中第 1 条 → Enter 回写
                    long ts = System.currentTimeMillis();
                    acc.editor.dispatchEvent(new KeyEvent(acc.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert acc.selectedIndex == 0 : "↓ 选中第 1 条, got " + acc.selectedIndex;
                    acc.editor.dispatchEvent(new KeyEvent(acc.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                    assert acc.selectedIndex == 1 : "↓ 选中第 2 条, got " + acc.selectedIndex;
                    acc.editor.dispatchEvent(new KeyEvent(acc.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
                    assert acc.selectedIndex == 0 : "↑ 回到第 1 条, got " + acc.selectedIndex;
                    acc.editor.dispatchEvent(new KeyEvent(acc.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_ENTER, '\n'));
                    assert in.getText().equals("apple") : "Enter 回写选中项, got=" + in.getText();
                    assert got.size() == 1 && got.get(0).equals("apple") : "完成监听器回调 apple";
                    assert acc.filtered.isEmpty() : "确认后清空选择状态";
                    // 点击候选回写（先离屏渲染浮层，覆盖高亮前缀绘制路径）
                    in.setText("b");
                    assert acc.popup.getParent() != null : "'b' 应弹出候选浮层";
                    assert acc.itemsPanel.getComponentCount() == 1 : "'b' 1 条候选";
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(320, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gg = img.createGraphics();
                    try { acc.popup.paint(gg); } finally { gg.dispose(); }
                    Component item = acc.itemsPanel.getComponent(0);
                    item.dispatchEvent(new MouseEvent(item, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                            item.getWidth() / 2, item.getHeight() / 2, 1, false));
                    assert in.getText().equals("banana") : "点击候选回写, got=" + in.getText();
                    assert got.size() == 2 && got.get(1).equals("banana") : "完成监听器回调 banana";
                    // 无匹配不弹/自动收起
                    in.setText("zzz");
                    assert acc.computeFiltered().isEmpty() : "无匹配候选为空";
                    assert acc.filtered.isEmpty() : "无匹配后选择状态清空";
                    // Esc 关闭
                    in.setText("ap");
                    assert acc.popup.getParent() != null : "'ap' 应弹出候选浮层";
                    acc.editor.dispatchEvent(new KeyEvent(acc.editor, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, '\u001b'));
                    assert acc.filtered.isEmpty() : "Esc 后清空选择状态";
                    // removeCompletionListener
                    Consumer<String> l = v -> {};
                    acc.addCompletionListener(l);
                    acc.removeCompletionListener(l);
                } finally {
                    // 同步隐藏浮层（避免 185ms 关闭动画 Timer 拖住 JVM），再拆窗口
                    acc.hidePopup();
                    if (acc.popup != null) acc.popup.setVisible(false);
                    frame.dispose();
                }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 对比度：高亮前缀/正文 vs 弹层底 fillBlank（≥ 4.5:1；light #FFFFFF 与旧白底一致） ----
        assertContrast(ac.prefixHighlight(), theme().getFillBlank(), "AstAutoComplete 高亮前缀 vs 弹层底");
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstAutoComplete 候选正文 vs 弹层底");

        // ---- dark 白底回归：弹层底已 token 化（AnimatedPopup fillBlank），深色主题下
        //      前缀高亮/正文派生必须对 fillBlank 达标（否则 dark 下弹层浅字不可读）----
        String savedAcDarkTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(ac.prefixHighlight(), theme().getFillBlank(), tn + " AstAutoComplete 高亮前缀 vs 弹层底");
                assertContrast(theme().getTextRegular(), theme().getFillBlank(), tn + " AstAutoComplete 候选正文 vs 弹层底");
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), tn + " AstAutoComplete 输入框文字 vs 字段底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedAcDarkTheme);
        }
        assert savedAcDarkTheme.equals(theme().getName()) : "AutoComplete dark 分支后主题现场应恢复";

        // ---- A1（2026-11-08）：焦点委托——外层 requestFocusInWindow 级联直达内嵌 AstInput 的内层 field ----
        final AstAutoComplete acA1 = new AstAutoComplete(new AstInput("A1"));
        final Throwable[] acA1Err = {null};
        final javax.swing.JFrame[] acA1f = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("A1 ac");
                f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
                f.add(acA1); f.setVisible(true); acA1f[0] = f;
                acA1.requestFocusInWindow();
            }}); } catch (Throwable t) { acA1Err[0] = t; }
            if (acA1Err[0] != null) throw new RuntimeException(acA1Err[0]);
            // 焦点授予是异步的（原生窗口获焦事件排队），非 EDT 条件等待至内层 field 获焦
            AwaitUtil.edtAwait(() -> {
                javax.swing.text.JTextComponent t = innerTextOf(acA1);
                return t != null && t.isFocusOwner();
            }, 3000, "A1 AutoComplete 委托焦点直达内层 field");
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.text.JTextComponent t = innerTextOf(acA1);
                assert t.isFocusOwner() : "A1 委托后内层 field 应持焦";
                assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != acA1
                        : "外层不应成为焦点宿主";
                assert acA1.hasFocus() : "hasFocus() 应镜像内层";
            }}); } catch (Throwable t) { acA1Err[0] = t; }
            if (acA1Err[0] != null) throw new RuntimeException(acA1Err[0]);
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { acA1f[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- W9 表单集成钉：放进 AstForm 不抛 IAE + 建议项值往返 + setInvalid 同步内层红框
        //      + setEnabled 连动内层（Wave9 批 C 审计——原 setFieldEnabled 对本组件不生效）----
        {
            AstAutoComplete ac9 = new AstAutoComplete(new AstInput("框架"));
            ac9.setSuggestions("swing", "swt", "javafx");
            AstForm f9 = new AstForm();
            f9.addField("框架", ac9, new AstForm.RequiredRule());   // 修复前此行抛 IllegalArgumentException
            ac9.setFormValue("swing");   // 建议项值
            assert "swing".equals(ac9.getFormValue()) : "W9 建议项值往返, got " + ac9.getFormValue();
            assert f9.validateForm() : "W9 值已填→validateForm 应通过";
            // setInvalid 同步内层输入框（像素级可观测口：内层 AstInput 描边变红）
            ac9.setSize(240, 32);
            ac9.doLayout();   // 未入显示树：手动跑 BorderLayout，内层 AstInput 才有 240×32 的绘制区
            java.awt.image.BufferedImage acImg = new java.awt.image.BufferedImage(240, 32,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D acG = acImg.createGraphics();
            try { ac9.paint(acG); } finally { acG.dispose(); }
            int[] acTop0 = { (acImg.getRGB(120, 0) >> 16) & 0xFF, (acImg.getRGB(120, 0) >> 8) & 0xFF, acImg.getRGB(120, 0) & 0xFF };
            ac9.setInvalid(true);
            Graphics2D acGi = acImg.createGraphics();
            try { ac9.paint(acGi); } finally { acGi.dispose(); }
            int acPx = acImg.getRGB(120, 0);
            int[] acTop1 = { (acPx >> 16) & 0xFF, (acPx >> 8) & 0xFF, acPx & 0xFF };
            assert acTop1[0] > acTop1[1] + 40 && acTop1[2] + 40 < acTop1[0]
                    : "W9 setInvalid(true) 内层描边应变红, got " + acTop1[0] + "," + acTop1[1] + "," + acTop1[2];
            assert !(acTop0[0] > acTop0[1] + 40 && acTop0[0] > acTop0[2] + 40) : "W9 前置：正常态描边不应为红";
            ac9.setInvalid(false);
            Graphics2D acG2 = acImg.createGraphics();   // 修复轮 1：恢复态断言（其余三件均有）
            try { ac9.paint(acG2); } finally { acG2.dispose(); }
            int acPx2 = acImg.getRGB(120, 0);
            int acR2 = (acPx2 >> 16) & 0xFF, acG2c = (acPx2 >> 8) & 0xFF, acB2 = acPx2 & 0xFF;
            assert !(acR2 > acG2c + 40 && acR2 > acB2 + 40)
                    : "W9 setInvalid(false) 内层描边应恢复非红, got " + acR2 + "," + acG2c + "," + acB2;
            // setEnabled 连动内层（审计缺陷：AstForm.setFieldEnabled 原对本组件不生效）
            f9.setFieldEnabled("框架", false);
            assert !ac9.isEnabled() && !ac9.getInput().isEnabled() : "W9 setFieldEnabled(false) 应连动内层 AstInput";
            f9.setFieldEnabled("框架", true);
            assert ac9.isEnabled() && ac9.getInput().isEnabled() : "W9 setFieldEnabled(true) 应恢复内层";
        }

        // ==================== W12-T2（2026-11-15）钉：对象候选 + setSuggestionProvider 防抖 ====================

        // ---- T2 对象口参数校验与宽容口径（离屏可测）----
        {
            AstAutoComplete ac2 = new AstAutoComplete(new AstInput("校验"));
            java.util.List<ScItem> base = new ArrayList<ScItem>();
            base.add(new ScItem("OnlyOne", 1));
            boolean fnThrew = false;
            try { ac2.setSuggestions(base, null); } catch (IllegalArgumentException e) { fnThrew = true; }
            assert fnThrew : "T2 对象候选 null 提炼函数应 IAE";
            java.util.List<ScItem> withNull = new ArrayList<ScItem>();
            withNull.add(new ScItem("OnlyOne", 1));
            withNull.add(null);   // null 对象项忽略（与字符串口 null 单项忽略同语义）
            ac2.setSuggestions(withNull, new java.util.function.Function<ScItem, String>() {
                public String apply(ScItem s) { return s.label; }
            });
            ac2.input.setText("only");
            List<String> f2 = ac2.computeFiltered();
            assert f2.size() == 1 && "OnlyOne".equals(f2.get(0)) : "T2 null 对象项应忽略, got " + f2;
            ac2.input.setText("bean");
            assert ac2.computeFiltered().isEmpty() : "T2 匹配必须按提炼文案而非 toString（ScItem.toString=bean#n）";
        }

        // ---- T2 对象候选钉：setSuggestions(List<T>,Function)——提炼文案驱动匹配/弹层/回写；
        //      完成回调双轨：既有 Consumer<String> 广播提炼值（零破坏），新增对象口回对象本体。
        //      真窗 + 内层 editor 获焦前置（KEY 直派 DKFM 路由口径——W12-T1 裁定）----
        {
            final Throwable[] t2Err = {null};
            final javax.swing.JFrame[] t2F = {null};
            final AstAutoComplete[] t2Ac = {null};
            final AstInput[] t2In = {null};
            final Object[] fxRef = {null};
            final java.util.List<Object> objGot = new ArrayList<Object>();
            final java.util.List<String> labelGot = new ArrayList<String>();
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (GraphicsEnvironment.isHeadless()) return;
                    try {
                        AstInput in = new AstInput("T2对象候选");
                        AstAutoComplete ac = new AstAutoComplete(in);
                        ScItem fx = new ScItem("JavaFX", 10);
                        fxRef[0] = fx;
                        java.util.List<ScItem> objs = new ArrayList<ScItem>();
                        objs.add(fx);
                        objs.add(new ScItem("Swing", 20));
                        objs.add(new ScItem("JavaSE", 30));
                        ac.setSuggestions(objs, new java.util.function.Function<ScItem, String>() {
                            public String apply(ScItem s) { return s.label; }
                        });
                        ac.addObjectCompletionListener(new java.util.function.Consumer<Object>() {
                            public void accept(Object o) { objGot.add(o); }
                        });
                        ac.addCompletionListener(new java.util.function.Consumer<String>() {
                            public void accept(String s) { labelGot.add(s); }
                        });
                        t2Ac[0] = ac; t2In[0] = in;
                        javax.swing.JFrame f = new javax.swing.JFrame("AC T2 obj");
                        t2F[0] = f;
                        f.getContentPane().setLayout(new BorderLayout());
                        f.getContentPane().add(ac, BorderLayout.NORTH);
                        f.setSize(320, 120);
                        f.setVisible(true);
                        ac.editor.requestFocusInWindow();
                    } catch (Throwable t) { t2Err[0] = t; }
                }});
                if (t2Err[0] != null) throw new RuntimeException(t2Err[0]);
                AwaitUtil.edtAwait(() -> t2Ac[0].editor.isFocusOwner(), 3000,
                        "T2 对象候选钉前置：内层 editor 获焦");
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        AstAutoComplete ac = t2Ac[0]; AstInput in = t2In[0];
                        in.setText("Java");   // contains 匹配提炼文案：JavaFX/JavaSE（"Swing" 不含）
                        assert ac.popup != null && ac.popup.getParent() != null
                                : "T2 对象候选：'Java' 应弹出候选浮层";
                        assert ac.itemsPanel.getComponentCount() == 2
                                : "T2 对象候选：'Java' 按提炼文案命中 2 条, got " + ac.itemsPanel.getComponentCount();
                        CompletionItem row = (CompletionItem) ac.itemsPanel.getComponent(0);
                        assert "JavaFX".equals(row.value)
                                : "T2 弹层应显示提炼文案 JavaFX（而非 toString）, got " + row.value;
                        assert ac.filteredObjects.get(0) == fxRef[0]
                                : "T2 对象通道应与文案平行存对象本体";
                        // 键盘 ↓ + Enter：回写提炼文案，完成回调双轨（对象本体 + 提炼值）
                        long ts = System.currentTimeMillis();
                        ac.editor.dispatchEvent(new KeyEvent(ac.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                        assert ac.selectedIndex == 0 : "T2 ↓ 应选中第 1 条, got " + ac.selectedIndex;
                        ac.editor.dispatchEvent(new KeyEvent(ac.editor, KeyEvent.KEY_PRESSED, ts, 0, KeyEvent.VK_ENTER, '\n'));
                        assert "JavaFX".equals(in.getText()) : "T2 Enter 应回写提炼文案, got " + in.getText();
                        assert objGot.size() == 1 && objGot.get(0) == fxRef[0]
                                : "T2 对象完成口应回对象本体, got " + objGot;
                        assert labelGot.size() == 1 && "JavaFX".equals(labelGot.get(0))
                                : "T2 既有 Consumer<String> 口应广播提炼值（零破坏）, got " + labelGot;
                    } catch (Throwable t) { t2Err[0] = t; }
                }});
                if (t2Err[0] != null) throw new RuntimeException(t2Err[0]);
            } catch (Throwable t) { t2Err[0] = t; }
            finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (t2Ac[0] != null) { t2Ac[0].hidePopup(); if (t2Ac[0].popup != null) t2Ac[0].popup.setVisible(false); }
                    if (t2F[0] != null) t2F[0].dispose();
                }}); } catch (Throwable ignore) { /* 不掩盖原始断言错误 */ }
            }
            if (t2Err[0] != null) throw new RuntimeException(t2Err[0]);
        }

        // ---- T2 provider 钉：setSuggestionProvider——防抖窗口内连续输入收敛至末次查询 +
        //      provider 于后台线程执行 + 结果防抖后上屏（删防抖/EDT 直调即红）----
        {
            final Throwable[] t2pErr = {null};
            final javax.swing.JFrame[] t2pF = {null};
            final AstAutoComplete[] t2pAc = {null};
            final AstInput[] t2pIn = {null};
            final java.util.List<String> queries = java.util.Collections.synchronizedList(new ArrayList<String>());
            final java.util.List<Boolean> queryOnEdt = java.util.Collections.synchronizedList(new ArrayList<Boolean>());
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (GraphicsEnvironment.isHeadless()) return;
                    AstInput in = new AstInput("T2provider");
                    AstAutoComplete ac = new AstAutoComplete(in);
                    ac.setSuggestionProvider(new java.util.function.Function<String, java.util.List<String>>() {
                        public java.util.List<String> apply(String q) {
                            queries.add(q);
                            queryOnEdt.add(Boolean.valueOf(SwingUtilities.isEventDispatchThread()));
                            try { Thread.sleep(40); } catch (InterruptedException ignore) { Thread.currentThread().interrupt(); }
                            return java.util.Arrays.asList("res-" + q + "-a", "res-" + q + "-b");
                        }
                    });
                    t2pAc[0] = ac; t2pIn[0] = in;
                    javax.swing.JFrame f = new javax.swing.JFrame("AC T2 provider");
                    t2pF[0] = f;
                    f.getContentPane().setLayout(new BorderLayout());
                    f.getContentPane().add(ac, BorderLayout.NORTH);
                    f.setSize(360, 140);
                    f.setVisible(true);
                }});
                // 防抖窗口内连续两次输入（setText = remove+insert 双文档事件——末次 insert 才生效）
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    t2pIn[0].setText("ab");
                    t2pIn[0].setText("abc");
                }});
                AwaitUtil.edtAwait(() -> queries.size() >= 1, 3000, "T2 provider：防抖窗口后应发起取数");
                AwaitUtil.edtAwait(() -> t2pAc[0].popup != null && t2pAc[0].popup.getParent() != null
                        && t2pAc[0].itemsPanel.getComponentCount() == 2,
                        3000, "T2 provider：候选应在防抖窗口后上屏");
                assert queries.size() == 1 && "abc".equals(queries.get(0))
                        : "T2 provider 防抖应收敛至末次查询, got " + queries;
                assert queryOnEdt.size() == 1 && !queryOnEdt.get(0).booleanValue()
                        : "T2 provider 应在后台线程执行（非 EDT）, got " + queryOnEdt;
                assert t2pAc[0].filtered.size() == 2 && "res-abc-a".equals(t2pAc[0].filtered.get(0))
                        : "T2 provider 结果应作为候选上屏, got " + t2pAc[0].filtered;
                // setSuggestionProvider(null)：回静态模式——立即过滤不再取数
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    t2pAc[0].setSuggestionProvider(null);
                    t2pIn[0].setText("res");
                }});
                assert queries.size() == 1 : "T2 取消 provider 后不得再取数, got " + queries;
                assert t2pAc[0].popup != null && t2pAc[0].popup.getParent() != null
                        : "T2 取消 provider 后应回静态即时过滤";
                assert t2pAc[0].itemsPanel.getComponentCount() == 2
                        : "T2 静态模式应对上次取数结果即时过滤";
            } catch (Throwable t) { t2pErr[0] = t; }
            finally {
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (t2pAc[0] != null) { t2pAc[0].hidePopup(); if (t2pAc[0].popup != null) t2pAc[0].popup.setVisible(false); }
                    if (t2pF[0] != null) t2pF[0].dispose();
                }}); } catch (Throwable ignore) { /* 不掩盖原始断言错误 */ }
            }
            if (t2pErr[0] != null) throw new RuntimeException(t2pErr[0]);
        }

        System.out.println("AstAutoComplete self-check OK");
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstAutoComplete(new AstInput("test")).selfCheck();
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

    /** 遍历定位容器内第一个 JTextComponent（AstInput 内嵌输入行）。 */
    private static JTextComponent findEditor(Container c) {
        for (Component cc : c.getComponents()) {
            if (cc instanceof JTextComponent) return (JTextComponent) cc;
            if (cc instanceof Container) {
                JTextComponent r = findEditor((Container) cc);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** W12-T2 自检用对象候选载体（toString 刻意 ≠ 提炼文案——防实现误用 toString 匹配）。 */
    private static final class ScItem {
        final String label;
        final int id;
        ScItem(String label, int id) { this.label = label; this.id = id; }
        @Override public String toString() { return "bean#" + id; }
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
