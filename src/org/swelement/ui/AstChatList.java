package org.swelement.ui;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ChatList 聊天气泡列表（AI 组件族 3/4）——LLM 对话的双角色气泡列表，
 * 组合 B1 {@link AstTypewriter}（流式打字机）与 B2 {@link AstMarkdown}（终渲）。
 *
 * <p>用法：
 * <pre>{@code
 *   AstChatList chat = new AstChatList();
 *   scrollPane.setViewportView(chat);   // Scrollable：随视口定宽
 *   chat.addMessage(AstChatList.Role.USER, "介绍一下流式渲染方案");
 *   chat.beginStreaming();              // 追加空 ASSISTANT 流式气泡
 *   chat.appendStreaming("分片一");      // 任意线程可调（透传 Typewriter.append）
 *   chat.appendStreaming("分片二");
 *   chat.endStreaming();                // 末气泡换装 AstMarkdown 终渲 + 重排
 * }</pre></p>
 *
 * <p>设计：
 * <ul>
 *   <li><b>布局</b>：内部 {@code List<Entry>}（role + 内容件 + 高度缓存），
 *       {@code setLayout(null)} 自管 doLayout（同 {@link AstTimeline} 样板）——
 *       y 累进 + {@code Space.MD} 行距；USER 右对齐 / ASSISTANT 左对齐；
 *       气泡宽 = min(容器宽×0.75, 560)（0.75 比例与 560 上限为布局常量，
 *       560 为 brief B3 Step 2 布局常量，与 AstMarkdown PREF_MAX_W 同值）；
 *       高度按「先 setBounds 定宽 → 内容件 doLayout 透传 → 取 preferred 高」
 *       取得（B2 已知口径：未定宽时 preferred 高按不折行，定宽后才精确），
 *       气泡高 = 内容高 + 上下内边距（spaceSm）。</li>
 *   <li><b>USER 气泡底色裁定</b>（brief ⑧ 留给对比度裁定）：取
 *       {@code getPrimaryFillTint()}（primary 淡底）——light {@code #ECF5FF} 对
 *       textPrimary {@code #303133} 实测 11.83:1；dark 半透明 α18 经
 *       {@link ElementTheme#composite} 叠 fillBlank（不透明化）对 textPrimary
 *       {@code #E5EAF3} 实测 13.93:1；双主题均远超 AA 4.5:1（备选 fillLight
 *       light 12.47:1 亦达标，但 primary 淡底保「user=主色系」的 Element 语义，
 *       择优取淡底）。ASSISTANT 气泡 fillBase + borderBase 1px 描边。</li>
 *   <li><b>流式换装</b>：{@link #beginStreaming()} 追加空 ASSISTANT 气泡（内容件 =
 *       AstTypewriter）；{@link #appendStreaming(String)} 透传 typewriter.append
 *       （任意线程）；{@link #endStreaming()} 把末气泡内容件<b>换装</b>为
 *       AstMarkdown（setMarkdown(typewriter.getText())），重排。连续两次 begin
 *       = 两个流式气泡（第二个为活跃投递目标，end 只换装末气泡）。</li>
 *   <li><b>贴底滚</b>：变更前向上找 JScrollPane 的 JViewport（getParent 链），
 *       仅当原视口底距 &lt;40px（布局常量，brief Step 2）时 scrollRectToVisible
 *       (末气泡 bounds)——用户上翻阅读时不打扰。</li>
 *   <li><b>线程模型</b>：addMessage/beginStreaming/appendStreaming/endStreaming
 *       任意线程可调（内部 invokeLater 落 EDT，EDT 直行）。</li>
 *   <li><b>dispose 纪律</b>（B1 两轮审查教训）：本组件不持自有 Animator 通道；
 *       {@link #removeNotify()} 失效布局缓存（停出层重计算）；
 *       {@link #onDispose()} 对仍在流式的内嵌 Typewriter 逐个 complete（停其
 *       光标通道，防共享时钟空转）——B1 侧 dispose 终态门保证不复活。</li>
 * </ul></p>
 */
public class AstChatList extends AstDisplayComponent implements Scrollable {

    // ===== 布局常量（brief B3 Step 2 口径；间距/圆角/颜色本体全走主题 token） =====
    /** 气泡最大宽度占容器可用宽比例（brief：气泡宽 = min(容器宽×0.75, 560)）。 */
    private static final float BUBBLE_WIDTH_RATIO = 0.75f;
    /** 气泡宽绝对上限（px）：brief B3 Step 2 布局常量（与 AstMarkdown PREF_MAX_W 同值）。 */
    private static final int BUBBLE_MAX_W = 560;
    /** 贴底滚动判定阈值（px，brief Step 2）：原视口底距小于该值才跟随滚动。 */
    private static final int STICKY_SCROLL_PX = 40;
    /** 首选量尺宽（px，无容器约束时的量尺宽，同 AstTimeline/AstTypewriter 的 440 惯例）。 */
    private static final int PREF_RULER_W = 440;
    /** 内容宽下限（px，防御性正值；空流式气泡保底宽 = 2×spaceMd token 派生）。 */
    private static final int CONTENT_MIN_W = 20;

    /** 消息角色：USER（右侧主色淡底）/ ASSISTANT（左侧 fillBase+描边）。 */
    public enum Role { USER, ASSISTANT }

    /**
     * 内部消息条目：角色 + 内容件（流式结束前为 {@link AstTypewriter}，
     * endStreaming 换装为 {@link AstMarkdown}——content 字段随之替换）。
     */
    private static final class Entry {
        /** 角色。 */
        final Role role;
        /** 内容件（换装可变）。 */
        JComponent content;
        /**
         * 内容自然宽（markdown 未定宽口径一次性快照，防定宽后 allocated 宽回粘；
         * 流式 Typewriter 随分片增长重估、endStreaming 换装时按新件重抓）。
         */
        int naturalW;

        Entry(Role role, JComponent content, int naturalW) {
            this.role = role;
            this.content = content;
            this.naturalW = naturalW;
        }
    }

    /** 消息条目列表（EDT 写）。 */
    private final List<Entry> entries = new ArrayList<Entry>();
    /** 流式活跃标记：begin→true；end 换装成功→false（连续 begin 只认末气泡活跃）。 */
    private boolean streamingActive;

    // ===== 布局缓存（键 = 宽度@主题名@epoch；epoch 随每次内容变更自增） =====
    /** 布局缓存键；null = 失效待重算。 */
    private String layoutKey;
    /** 内容纪元（每次结构/文本变更 +1，令缓存键失效）。 */
    private int epoch;
    /** 各气泡 x/y/宽/高缓存（ensureLayout 重算，doLayout/paint/滚动读取）。 */
    private int[] bubbleX, bubbleY, bubbleW, bubbleH;
    /** 内容总高（含 insets，不含行距尾项）。 */
    private int totalHeight;

    /**
     * 构造空聊天列表。
     */
    public AstChatList() {
        setLayout(null);   // 内容件由自管 doLayout 定位（AstTimeline 同款）
    }

    // ==================== 公共 API ====================

    /**
     * 追加一条完成态消息（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。
     * USER → 纯文本气泡；ASSISTANT → markdown 终渲气泡。
     *
     * @param role 角色（不可为 null）
     * @param text 消息文本（null 视为空串）
     * @throws IllegalArgumentException role 为 null 时
     */
    public void addMessage(Role role, String text) {
        if (role == null) throw new IllegalArgumentException("role must not be null");
        final Role r = role;
        final String t = text;
        onEdt(new Runnable() {
            public void run() { addMessageOnEdt(r, t); }
        });
    }

    /**
     * 开始一轮流式回复（任意线程可调）：追加一个空 ASSISTANT 流式气泡
     * （内容件 = {@link AstTypewriter}）。连续调用追加多个流式气泡，
     * 后续 {@link #appendStreaming} 投递末位者。
     */
    public void beginStreaming() {
        onEdt(new Runnable() {
            public void run() { beginStreamingOnEdt(); }
        });
    }

    /**
     * 追加流式分片（任意线程可调；透传末位流式气泡内 Typewriter.append）。
     * 无活跃流式气泡 / null / 空串为 no-op。
     *
     * @param chunk 分片文本
     */
    public void appendStreaming(String chunk) {
        final String c = chunk;
        onEdt(new Runnable() {
            public void run() { appendStreamingOnEdt(c); }
        });
    }

    /**
     * 结束流式（任意线程可调）：把末气泡内容件换装为 {@link AstMarkdown}
     * （setMarkdown(typewriter.getText())）并重排。无流式气泡时 no-op 不炸。
     */
    public void endStreaming() {
        onEdt(new Runnable() {
            public void run() { endStreamingOnEdt(); }
        });
    }

    /**
     * 当前是否有活跃流式气泡（begin→true；end 换装成功→false）。
     *
     * @return true 表示流式中
     */
    public boolean isStreaming() {
        return streamingActive;
    }

    /**
     * 消息条数（含进行中的流式气泡）。
     *
     * @return 条数
     */
    public int getMessageCount() {
        return entries.size();
    }

    /** EDT 分路：EDT 直行，否则 invokeLater（族内统一线程纪律）。 */
    private static void onEdt(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    // ==================== EDT 实现 ====================

    /**
     * EDT 上的追加消息实现：创建内容件（USER=纯文本自绘件 / ASSISTANT=AstMarkdown）
     * + 失效重排 + 贴底滚。
     *
     * @param role 角色（非 null）
     * @param text 消息文本（null 归一为空串）
     */
    private void addMessageOnEdt(Role role, String text) {
        String t = text == null ? "" : text;
        JComponent content;
        int naturalW;
        if (role == Role.USER) {
            content = new UserTextPane(t);
            naturalW = naturalTextW(getFontMetrics(theme().getFontBase()), t);
        } else {
            AstMarkdown md = new AstMarkdown();
            md.setMarkdown(t);
            content = md;
            naturalW = md.getPreferredSize().width;   // 未定宽口径一次性快照（防定宽后回粘）
        }
        addEntry(role, content, naturalW);
    }

    /**
     * EDT 上的开始流式实现：追加空 ASSISTANT 流式气泡（AstTypewriter）。
     */
    private void beginStreamingOnEdt() {
        AstTypewriter tw = new AstTypewriter();
        int naturalW = naturalTextW(getFontMetrics(theme().getFontBase()), tw.getText());
        addEntry(Role.ASSISTANT, tw, naturalW);
        streamingActive = true;
    }

    /**
     * EDT 上的流式分片实现：透传末位 Typewriter.append + 失效重排 + 贴底滚。
     *
     * @param chunk 分片（null/空为 no-op）
     */
    private void appendStreamingOnEdt(String chunk) {
        if (chunk == null || chunk.isEmpty()) return;
        if (entries.isEmpty()) return;
        Entry e = entries.get(entries.size() - 1);
        if (!(e.content instanceof AstTypewriter)) return;   // 无活跃流式气泡（末位口径）
        AstTypewriter tw = (AstTypewriter) e.content;
        boolean sticky = isViewportNearBottom();
        tw.append(chunk);   // EDT 直行透传 B1
        e.naturalW = naturalTextW(getFontMetrics(theme().getFontBase()), tw.getText());
        epoch++;            // 文本增长 → 布局缓存失效（气泡可能增行增宽）
        relayoutAndMaybeScroll(sticky);
    }

    /**
     * EDT 上的结束流式实现：末气泡 Typewriter → AstMarkdown 换装 + 重排。
     */
    private void endStreamingOnEdt() {
        if (entries.isEmpty()) return;
        Entry last = entries.get(entries.size() - 1);
        if (!(last.content instanceof AstTypewriter)) return;   // 无流式时 no-op 不炸
        boolean sticky = isViewportNearBottom();
        AstTypewriter tw = (AstTypewriter) last.content;
        String text = tw.getText();
        tw.complete();   // 停光标通道 + 触发其完成回调（B1 语义；随后摘除亦触发 removeNotify）
        AstMarkdown md = new AstMarkdown();
        md.setMarkdown(text);
        remove(tw);
        add(md);
        last.content = md;
        last.naturalW = md.getPreferredSize().width;   // 新件未定宽快照
        epoch++;
        streamingActive = false;
        relayoutAndMaybeScroll(sticky);
    }

    /**
     * 条目追加公共路径：变更前抓贴底判定 → 入表挂树 → 失效重排 + 贴底滚。
     *
     * @param role     角色
     * @param content  内容件
     * @param naturalW 内容自然宽快照
     */
    private void addEntry(Role role, JComponent content, int naturalW) {
        boolean sticky = isViewportNearBottom();
        entries.add(new Entry(role, content, naturalW));
        add(content);
        epoch++;
        relayoutAndMaybeScroll(sticky);
    }

    // ==================== 布局 ====================

    /** 气泡四向内边距（spaceSm，组内语义——内容件自带 spaceSm 内边距，双层合计视觉留白）。 */
    private int pad() {
        return theme().getSpaceSm();
    }

    /** 行距（Space.MD，brief Step 2：y 累进 + spaceMd 行距）。 */
    private int rowGap() {
        return theme().getSpaceMd();
    }

    /** 布局失效（结构/文本/主题/尺寸变更时调用；下次 ensureLayout 全量重算）。 */
    private void invalidateLayout() {
        layoutKey = null;
    }

    /**
     * 计算布局（每气泡 x/y/宽/高 + 总高）。键 = 宽度@主题名@epoch。
     * <p>内容高度口径：markdown 走「setBounds 定宽 → doLayout 透传 → preferred 高」
     * （B2 精确口径）；纯文本件（USER 面板 / 流式 Typewriter）按 B1 同公式直算
     * （2×spaceSm + 行数×行高，CJK 逐字折行）。</p>
     *
     * @param w 参与计算的组件宽度（getPreferredSize 传量尺宽 440）
     */
    private void ensureLayout(int w) {
        String key = w + "@" + theme().getName() + "@" + epoch;
        if (layoutKey != null && layoutKey.equals(key)) return;
        int n = entries.size();
        bubbleX = new int[n];
        bubbleY = new int[n];
        bubbleW = new int[n];
        bubbleH = new int[n];
        Insets in = getInsets();
        int avail = Math.max(CONTENT_MIN_W, w - in.left - in.right);
        int cap = Math.min((int) (avail * BUBBLE_WIDTH_RATIO), BUBBLE_MAX_W);
        int pad = pad();
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        int y = in.top;
        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            int contentW = Math.max(CONTENT_MIN_W, Math.min(cap - 2 * pad, e.naturalW));
            int contentH;
            if (e.content instanceof AstMarkdown) {
                AstMarkdown md = (AstMarkdown) e.content;
                md.setBounds(0, 0, contentW, 1);   // 先 setBounds 定宽（B2 折行精确口径）
                md.doLayout();                     // 透传内嵌面板布局
                // 2026-11-07 修复（demo 实证末行底边截断）：JTextPane 的 preferred 高
                // 在首次布局后才收敛（视图换行异步同步——探针实证 @260w 首轮 64 / 二轮 152）。
                // 双轮 doLayout：第一轮驱动视图按宽度换行，第二轮后 preferred 即稳定值。
                md.doLayout();
                contentH = Math.max(1, md.getPreferredSize().height);   // 定宽后精确高写缓存
            } else if (e.content instanceof AstTypewriter) {
                contentH = textContentH(fm, ((AstTypewriter) e.content).getText(), contentW);
            } else {
                contentH = textContentH(fm, ((UserTextPane) e.content).text, contentW);
            }
            bubbleW[i] = contentW + 2 * pad;
            bubbleH[i] = contentH + 2 * pad;
            bubbleX[i] = e.role == Role.USER ? in.left + avail - bubbleW[i] : in.left;
            bubbleY[i] = y;
            y += bubbleH[i] + rowGap();
        }
        totalHeight = n == 0 ? 0 : y - rowGap() + in.bottom;
        layoutKey = key;
    }

    /** 文本内容件自然宽（不折行口径：最长行 + 2×spaceSm，B1 同配方；空文本 = 2×spaceSm）。 */
    private int naturalTextW(FontMetrics fm, String text) {
        List<String> ls = wrapText(fm, text, Integer.MAX_VALUE);
        int mw = 0;
        for (String l : ls) mw = Math.max(mw, fm.stringWidth(l));
        return Math.max(CONTENT_MIN_W, mw + 2 * theme().getSpaceSm());
    }

    /** 定宽下纯文本内容高（2×spaceSm + 行数×行高；空文本按 1 行保底，B1 空文本 {""} 同口径）。 */
    private int textContentH(FontMetrics fm, String text, int innerW) {
        List<String> ls = wrapText(fm, text, Math.max(CONTENT_MIN_W, innerW - 2 * theme().getSpaceSm()));
        int lines = Math.max(1, ls.size());
        return 2 * theme().getSpaceSm() + lines * fm.getHeight();
    }

    /**
     * 按宽度逐字折行（CJK 友好，{@code \n} 强制分行，无行数上限——同
     * {@link AstTypewriter} 折行配方；空文本返回空表，由调用方按 1 行保底）。
     *
     * @param fm   字体度量
     * @param text 待折行文本
     * @param maxW 最大行宽（px）
     * @return 行列表
     */
    private static List<String> wrapText(FontMetrics fm, String text, int maxW) {
        List<String> raw = new ArrayList<String>();
        if (text == null || text.isEmpty()) return raw;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\n') {
                raw.add(cur.toString());
                cur.setLength(0);
                continue;
            }
            if (fm.stringWidth(cur.toString() + ch) > maxW && cur.length() > 0) {
                raw.add(cur.toString());
                cur = new StringBuilder(String.valueOf(ch));
            } else {
                cur.append(ch);
            }
        }
        if (cur.length() > 0) raw.add(cur.toString());
        return raw;
    }

    /**
     * 首选尺寸：高 = 逐气泡高累进。宽度基准：已在视口内（有实际宽）按<b>当前宽</b>取高
     * （Scrollable 随宽布局配套——更窄容器折行更多、内容更高，按量尺宽取高会低估）；
     * 未定宽（离屏量尺场景）回量尺宽 440（族内惯例）。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        int w = getWidth() > 0 ? getWidth() : PREF_RULER_W;
        ensureLayout(w);
        return new Dimension(w, Math.max(1, totalHeight));
    }

    /**
     * 宽度变化分路：失效缓存并再排一轮布局（Scrollable 二段式——首段视口按旧宽高
     * 定 view 高，本组件随后拿到真实宽，需让视口按新宽重取高；同宽调用收敛不循环）。
     */
    @Override
    public void setBounds(int x, int y, int w, int h) {
        boolean widthChanged = w != getWidth();
        super.setBounds(x, y, w, h);
        if (widthChanged) {
            invalidateLayout();
            revalidate();
        }
    }

    /**
     * 定位内容件（ensureLayout 已算得气泡几何；内容件 = 气泡四向内缩 pad）。
     */
    @Override
    public void doLayout() {
        super.doLayout();
        ensureLayout(Math.max(getWidth(), 1));
        if (bubbleX == null) return;
        int pad = pad();
        for (int i = 0; i < entries.size(); i++) {
            entries.get(i).content.setBounds(bubbleX[i] + pad, bubbleY[i] + pad,
                    bubbleW[i] - 2 * pad, bubbleH[i] - 2 * pad);
        }
    }

    // ==================== 绘制 ====================

    /**
     * USER 气泡底色（不透明化后的 primaryFillTint；dark 半透明 α18 经
     * composite 叠 fillBlank，保证可作像素级采样与对比度参照面）。
     *
     * @return 不透明 USER 气泡底色
     */
    private Color userBubbleBg() {
        return ElementTheme.composite(theme().getPrimaryFillTint(), theme().getFillBlank());
    }

    /**
     * 自绘：fillBlank 页底 + 逐气泡圆角底（USER=primary 淡底 / ASSISTANT=fillBase
     * + borderBase 1px 描边）。内容件为子组件，随后由 Swing 绘制在上层。
     *
     * @param g 原始画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        ensureLayout(Math.max(getWidth(), 1));
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        // 页底（fillBlank）：气泡 tint/描边落在本底上，像素采样与对比度参照面确定
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, w, h);
        int r = theme().getRadiusBase();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.role == Role.USER) {
                assertContrast(theme().getTextPrimary(), userBubbleBg(),
                        "AstChatList USER 正文 on primaryFillTint 气泡底");
                g2.setColor(userBubbleBg());
                fillRoundRect(g2, bubbleX[i], bubbleY[i], bubbleW[i], bubbleH[i], r);
            } else {
                assertContrast(theme().getTextPrimary(), theme().getFillBase(),
                        "AstChatList ASSISTANT textPrimary on fillBase 气泡底");
                g2.setColor(theme().getFillBase());
                fillRoundRect(g2, bubbleX[i], bubbleY[i], bubbleW[i], bubbleH[i], r);
                g2.setColor(theme().getBorderBase());
                g2.setStroke(new BasicStroke(1f));
                drawRoundRect(g2, bubbleX[i], bubbleY[i], bubbleW[i] - 1, bubbleH[i] - 1, r);
            }
        }
        g2.dispose();
    }

    // ==================== 贴底滚动 ====================

    /**
     * 变更前视口是否贴底（getParent 链向上找 JScrollPane 的 JViewport）：
     * 内容底 - 视口可见底 &lt; 40px（含负值：内容短于视口）视为贴底。
     * 不在视口内返回 false（无滚动语义）。
     *
     * @return true 表示用户停在底部附近（变更后应跟随滚动）
     */
    private boolean isViewportNearBottom() {
        Container p = getParent();
        while (p != null && !(p instanceof JViewport)) p = p.getParent();
        if (p == null) return false;
        JViewport vp = (JViewport) p;
        Rectangle vis = vp.getViewRect();
        ensureLayout(Math.max(getWidth(), 1));   // 变更前的内容底（本组件即视口 view）
        return totalHeight - (vis.y + vis.height) < STICKY_SCROLL_PX;
    }

    /** 末气泡滚动到可见（scrollRectToVisible 自动向上冒泡到视口；无视口静默 no-op）。 */
    private void scrollLastBubbleVisible() {
        if (entries.isEmpty()) return;
        ensureLayout(Math.max(getWidth(), 1));
        int i = entries.size() - 1;
        if (bubbleY == null || i >= bubbleY.length) return;
        scrollRectToVisible(new Rectangle(bubbleX[i], bubbleY[i], bubbleW[i], bubbleH[i]));
    }

    /**
     * 变更后的公共收尾：失效缓存 + 重排重绘 + 视口贴底时跟随滚到末气泡
     * （滚动经 invokeLater 排在 revalidate 排定的布局之后，读到的才是新几何）。
     *
     * @param sticky 变更前抓取的贴底判定
     */
    private void relayoutAndMaybeScroll(boolean sticky) {
        invalidateLayout();
        revalidate();
        repaint();
        if (sticky) {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    if (!isDisposed()) scrollLastBubbleVisible();   // 终态门：dispose 后不滚
                }
            });
        }
    }

    // ==================== 生命周期 ====================

    /**
     * 出显示层级：失效布局缓存（停出层重计算）。流式语义不随出层复位——
     * 分片到达即恢复（B1 同款口径）。
     */
    @Override
    public void removeNotify() {
        invalidateLayout();
        super.removeNotify();
    }

    /**
     * 显式销毁钩：对仍在流式的内嵌 Typewriter 逐个 complete——停其光标闪烁通道
     * （共享时钟不得空转；B1 侧 dispose 终态门保证后续分片不复活）。
     */
    @Override
    protected void onDispose() {
        for (Entry e : entries) {
            if (e.content instanceof AstTypewriter) ((AstTypewriter) e.content).complete();
        }
        super.onDispose();
    }

    /**
     * 主题切换：色板/间距/字体可能变化，布局缓存失效 + 重排重绘。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        invalidateLayout();
        revalidate();
        repaint();
        super.onThemeUpdated(oldTheme, newTheme);
    }

    // ==================== Scrollable（视口内随宽布局） ====================

    /** 视口首选尺寸（同首选尺寸）。 */
    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    /** 单位滚动增量：一行行高（fontBase 度量派生）。 */
    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(1, getFontMetrics(theme().getFontBase()).getHeight());
    }

    /** 块滚动增量：一屏减一行。 */
    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(1, visibleRect.height - getFontMetrics(theme().getFontBase()).getHeight());
    }

    /** 横向随视口（气泡宽按真实容器宽计算，不出现横向滚动条）。 */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    /** 纵向不随视口（内容超出时垂直滚动）。 */
    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    // ==================== USER 纯文本内容件 ====================

    /**
     * USER 气泡内容件：透明底纯文本自绘小面板（brief Step 2「纯文本自绘小面板」
     * 裁定——库内无 AstStyledLabel 现件；气泡底色由父级气泡绘制透出）。
     * 折行/字体/内边距与 AstTypewriter 同配方（CJK 逐字 + \n + spaceSm + fontBase）。
     */
    private final class UserTextPane extends JComponent {
        /** 消息文本（不可变）。 */
        private final String text;

        /**
         * 构造文本面板。
         *
         * @param text 文本（null 归一为空串）
         */
        UserTextPane(String text) {
            this.text = text == null ? "" : text;
        }

        /**
         * 自绘：透明底（气泡 tint 透出）+ 逐行 textPrimary 正文；
         * 对比度按 USER 气泡底色断言（paint 期 -ea 校验，AstTimeline 同款）。
         *
         * @param g 原始画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g2 = createGraphics(g);
            Font f = theme().getFontBase();
            g2.setFont(f);
            FontMetrics fm = g2.getFontMetrics(f);
            int pad = theme().getSpaceSm();
            List<String> ls = wrapText(fm, text, Math.max(CONTENT_MIN_W, w - 2 * pad));
            if (ls.isEmpty()) ls = java.util.Collections.singletonList("");
            assertContrast(theme().getTextPrimary(), userBubbleBg(),
                    "AstChatList USER 正文 on primaryFillTint 气泡底");
            g2.setColor(theme().getTextPrimary());
            for (int i = 0; i < ls.size(); i++) {
                g2.drawString(ls.get(i), pad, pad + fm.getAscent() + i * fm.getHeight());
            }
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    /**
     * 分组执行一个断言组，异常收集到 failures（组间隔离——一次运行枚举全部失败组）。
     */
    private static void runGroup(final List<String> failures, final String name, final Runnable group) {
        try {
            group.run();
        } catch (Throwable t) {
            failures.add(name + " -> " + t);
        }
    }

    /** 离屏渲染（自检绘制级断言共用：setSize + doLayout + paint）。 */
    private static BufferedImage renderOffscreen(AstChatList list, int w, int h) {
        list.setSize(w, h);
        list.doLayout();
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            list.paint(gg);
        } finally {
            gg.dispose();
        }
        return img;
    }

    /** 采样点 RGB 与期望色的通道差绝对值和（<=6 视为一致，AstTimeline dark 回归同口径）。 */
    private static int colorDist(int rgb, Color expect) {
        return Math.abs(((rgb >> 16) & 0xFF) - expect.getRed())
                + Math.abs(((rgb >> 8) & 0xFF) - expect.getGreen())
                + Math.abs((rgb & 0xFF) - expect.getBlue());
    }

    /**
     * 自检：brief 断言清单 ①-⑧ 全量（消息计数与高度/角色布局/宽度上限/流式换装/
     * 边界 no-op/跨线程/离屏像素采样/对比度矩阵），另附 ⑨ dispose 纪律
     * （B1 教训：流式中 dispose 收口内嵌 Typewriter）与 ⑩ 贴底滚动（真实视口）。
     */
    @Override
    protected void selfCheck() {
        final List<String> failures = new ArrayList<String>();
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ① addMessage×2（USER/ASSISTANT）→ getMessageCount()==2；
                        //    preferred.height > 0 且随消息增长
                        runGroup(failures, "① 消息计数", new Runnable() {
                            public void run() {
                                AstChatList c1 = new AstChatList();
                                c1.addMessage(Role.USER, "你好");
                                c1.addMessage(Role.ASSISTANT, "你好，我是助手。");
                                assert c1.getMessageCount() == 2
                                        : "① 两条消息后 getMessageCount 应为 2, got " + c1.getMessageCount();
                                int h1 = c1.getPreferredSize().height;
                                assert h1 > 0 : "① preferred.height 应 > 0, got " + h1;
                                c1.addMessage(Role.USER, "再加一条足够长的消息让高度增长："
                                        + "这一段文字用来撑起第三个气泡的高度，应当使列表首选高度变大。");
                                int h2 = c1.getPreferredSize().height;
                                assert h2 > h1 : "① 追加消息后高度应增长, " + h1 + " -> " + h2;
                            }
                        });

                        // ② 角色布局：setSize(500,·) doLayout 后——USER 气泡右缘==容器右-insets、
                        //    ASSISTANT 左缘==insets.left；行距 == spaceMd（token 断言）
                        runGroup(failures, "② 角色布局", new Runnable() {
                            public void run() {
                                AstChatList c2 = new AstChatList();
                                c2.addMessage(Role.USER, "用户消息");
                                c2.addMessage(Role.ASSISTANT, "助手消息");
                                c2.setSize(500, c2.getPreferredSize().height);
                                c2.doLayout();
                                Insets in = c2.getInsets();
                                assert c2.bubbleX != null : "② 布局缓存应已计算";
                                assert c2.bubbleX[0] + c2.bubbleW[0] == 500 - in.right
                                        : "② USER 气泡右缘应==容器右-insets.right, got "
                                          + (c2.bubbleX[0] + c2.bubbleW[0]);
                                assert c2.bubbleX[1] == in.left
                                        : "② ASSISTANT 左缘应==insets.left, got " + c2.bubbleX[1];
                                assert c2.bubbleY[1] == c2.bubbleY[0] + c2.bubbleH[0] + c2.rowGap()
                                        : "② 行距应为 spaceMd=" + c2.rowGap() + ", got "
                                          + (c2.bubbleY[1] - c2.bubbleY[0] - c2.bubbleH[0]);
                                assert c2.bubbleX[0] + c2.bubbleW[0] <= 500 : "② USER 气泡应在容器内";
                            }
                        });

                        // ③ 气泡宽上限：长文 USER 气泡宽 <= 500*0.75+1
                        runGroup(failures, "③ 宽度上限", new Runnable() {
                            public void run() {
                                AstChatList c3 = new AstChatList();
                                StringBuilder sb = new StringBuilder();
                                for (int i = 0; i < 120; i++) sb.append("这是一段超长的用户消息文本");
                                c3.addMessage(Role.USER, sb.toString());
                                c3.setSize(500, c3.getPreferredSize().height);
                                c3.doLayout();
                                int cap = (int) (500 * 0.75f) + 1;
                                assert c3.bubbleW[0] <= cap
                                        : "③ 长文气泡宽应 <= " + cap + ", got " + c3.bubbleW[0];
                                assert c3.bubbleW[0] >= CONTENT_MIN_W : "③ 气泡宽应有正的下限";
                            }
                        });

                        // ④ 流式：begin → isStreaming/count；append×3 → 末气泡 Typewriter 文本；
                        //    end → 换装 AstMarkdown（instanceof + 组件树遍历）
                        runGroup(failures, "④ 流式换装", new Runnable() {
                            public void run() {
                                final AstChatList c4 = new AstChatList();
                                c4.addMessage(Role.USER, "流式问题");
                                int before = c4.getMessageCount();
                                c4.beginStreaming();
                                assert c4.isStreaming() : "④ begin 后应流式";
                                assert c4.getMessageCount() == before + 1
                                        : "④ begin 应增 1 条, got " + (c4.getMessageCount() - before);
                                final Entry e4 = c4.entries.get(c4.entries.size() - 1);
                                assert e4.role == Role.ASSISTANT : "④ 流式气泡应为 ASSISTANT";
                                assert e4.content instanceof AstTypewriter
                                        : "④ 流式内容件应为 AstTypewriter, got " + e4.content;
                                c4.appendStreaming("abc");
                                c4.appendStreaming("abc");
                                c4.appendStreaming("abc");
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return e4.content instanceof AstTypewriter
                                                && "abcabcabc".equals(((AstTypewriter) e4.content).getText());
                                    }
                                }, 3000, "④ 末气泡 Typewriter 文本应为 abcabcabc");
                                c4.endStreaming();
                                assert !c4.isStreaming() : "④ end 后应非流式";
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return c4.entries.get(c4.entries.size() - 1).content instanceof AstMarkdown;
                                    }
                                }, 3000, "④ end 后末气泡应换装 AstMarkdown");
                                Entry last4 = c4.entries.get(c4.entries.size() - 1);
                                assert "abcabcabc".equals(((AstMarkdown) last4.content).getMarkdown())
                                        : "④ 换装后 markdown 原文应为流式累计文本, got "
                                          + ((AstMarkdown) last4.content).getMarkdown();
                                // 组件树遍历：Typewriter 已摘、Markdown 在树
                                boolean hasMd = false;
                                boolean hasTw = false;
                                for (Component comp : c4.getComponents()) {
                                    if (comp instanceof AstMarkdown) hasMd = true;
                                    if (comp instanceof AstTypewriter) hasTw = true;
                                }
                                assert hasMd : "④ 组件树应含 AstMarkdown";
                                assert !hasTw : "④ 组件树不应残留 AstTypewriter";
                            }
                        });

                        // ⑤ endStreaming 无流式时 no-op 不炸；begin 连续两次 = 两个流式气泡
                        //   （第二个为活跃投递目标；end 只换装末气泡）
                        runGroup(failures, "⑤ 边界 no-op", new Runnable() {
                            public void run() {
                                AstChatList c5 = new AstChatList();
                                c5.endStreaming();   // 空表 no-op
                                assert c5.getMessageCount() == 0 : "⑤ 空表 end 应 no-op";
                                assert !c5.isStreaming() : "⑤ 空表 end 后应非流式";
                                c5.beginStreaming();
                                c5.beginStreaming();
                                assert c5.getMessageCount() == 2
                                        : "⑤ 连续 begin 应追加两个流式气泡, got " + c5.getMessageCount();
                                assert c5.entries.get(0).content instanceof AstTypewriter
                                        && c5.entries.get(1).content instanceof AstTypewriter
                                        : "⑤ 两个流式气泡内容件均应为 AstTypewriter";
                                final AstChatList c5f = c5;
                                c5.appendStreaming("活跃");
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return "活跃".equals(((AstTypewriter) c5f.entries.get(1).content).getText());
                                    }
                                }, 3000, "⑤ 分片应投递末位（活跃）流式气泡");
                                assert "".equals(((AstTypewriter) c5.entries.get(0).content).getText())
                                        : "⑤ 首个流式气泡不应收到分片";
                                c5.endStreaming();
                                assert c5.entries.get(1).content instanceof AstMarkdown
                                        : "⑤ end 应换装末气泡";
                                assert c5.entries.get(0).content instanceof AstTypewriter
                                        : "⑤ 非末位流式气泡保持 Typewriter（活跃口径只认末位）";
                                assert !c5.isStreaming() : "⑤ end 后流式标记应复位";
                            }
                        });

                        // ⑥ 任意线程：非 EDT appendStreaming 后 edtAwait 文本正确
                        runGroup(failures, "⑥ 跨线程", new Runnable() {
                            public void run() {
                                final AstChatList c6 = new AstChatList();
                                c6.beginStreaming();
                                Thread bg = new Thread(new Runnable() {
                                    public void run() {
                                        for (int i = 0; i < 50; i++) c6.appendStreaming("字");
                                    }
                                });
                                bg.start();
                                try {
                                    bg.join(5000);
                                } catch (InterruptedException e) {
                                    throw new RuntimeException("⑥ 后台线程 join 被中断", e);
                                }
                                assert !bg.isAlive() : "⑥ 后台 appendStreaming 线程应已结束";
                                final Entry e6 = c6.entries.get(0);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return e6.content instanceof AstTypewriter
                                                && ((AstTypewriter) e6.content).getText().length() == 50;
                                    }
                                }, 3000, "⑥ 50 次跨线程 appendStreaming 后文本长度==50");
                                c6.endStreaming();
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        Entry l6 = c6.entries.get(0);
                                        return l6.content instanceof AstMarkdown
                                                && ((AstMarkdown) l6.content).getMarkdown().length() == 50;
                                    }
                                }, 3000, "⑥ end 换装后 markdown 长度==50");
                            }
                        });

                        // ⑦ 离屏：500×preferred paint 不炸；USER/ASSISTANT 气泡底色像素采样
                        //    断言非纯白且贴合期望 token 色（深浅主题各一次，finally 恢复）
                        runGroup(failures, "⑦ 离屏像素", new Runnable() {
                            public void run() {
                                String saved = theme().getName();
                                try {
                                    for (String tn : new String[]{"element-light", "element-dark"}) {
                                        ThemeManager.setCurrent(tn);
                                        AstChatList c7 = new AstChatList();
                                        c7.addMessage(Role.USER, "用户消息采样");
                                        c7.addMessage(Role.ASSISTANT, "# 助手回复\n\n正文内容");
                                        Dimension ps7 = c7.getPreferredSize();
                                        BufferedImage img = renderOffscreen(c7, 500, ps7.height);
                                        int ux = c7.bubbleX[0] + c7.bubbleW[0] / 2;
                                        int uy = c7.bubbleY[0] + c7.pad() / 2;
                                        int ax = c7.bubbleX[1] + c7.bubbleW[1] / 2;
                                        int ay = c7.bubbleY[1] + c7.pad() / 2;
                                        int uPx = img.getRGB(ux, uy);
                                        int aPx = img.getRGB(ax, ay);
                                        assert ((uPx >>> 24) & 0xFF) > 120
                                                : tn + " USER 采样应不透明, alpha=" + ((uPx >>> 24) & 0xFF);
                                        assert ((aPx >>> 24) & 0xFF) > 120
                                                : tn + " ASSISTANT 采样应不透明, alpha=" + ((aPx >>> 24) & 0xFF);
                                        assert (uPx & 0xFFFFFF) != 0xFFFFFF
                                                : tn + " USER 气泡底不应为纯白";
                                        assert (aPx & 0xFFFFFF) != 0xFFFFFF
                                                : tn + " ASSISTANT 气泡底不应为纯白";
                                        assert colorDist(uPx, c7.userBubbleBg()) <= 6
                                                : tn + " USER 气泡底应贴合 userBubbleBg, got "
                                                  + Integer.toHexString(uPx & 0xFFFFFF);
                                        assert colorDist(aPx, theme().getFillBase()) <= 6
                                                : tn + " ASSISTANT 气泡底应贴合 fillBase, got "
                                                  + Integer.toHexString(aPx & 0xFFFFFF);
                                    }
                                } finally {
                                    ThemeManager.setCurrent(saved);
                                }
                                assert saved.equals(theme().getName()) : "⑦ 矩阵后主题现场应恢复";
                            }
                        });

                        // ⑧ 对比度：USER 文字@USER 气泡底、ASSISTANT textPrimary@fillBase
                        //    逐对断言（双主题矩阵，finally 恢复）
                        runGroup(failures, "⑧ 对比度", new Runnable() {
                            public void run() {
                                String saved = theme().getName();
                                try {
                                    for (String tn : new String[]{"element-light", "element-dark"}) {
                                        ThemeManager.setCurrent(tn);
                                        assertContrast(theme().getTextPrimary(), userBubbleBg(),
                                                tn + " USER 文字 on primaryFillTint 气泡底");
                                        assertContrast(theme().getTextPrimary(), theme().getFillBase(),
                                                tn + " ASSISTANT textPrimary on fillBase 气泡底");
                                    }
                                } finally {
                                    ThemeManager.setCurrent(saved);
                                }
                                assert saved.equals(theme().getName()) : "⑧ 矩阵后主题现场应恢复";
                            }
                        });

                        // ⑨ dispose 纪律（B1 教训）：流式中 dispose → 内嵌 Typewriter 被
                        //    complete（光标通道收口，完成回调恰一次）
                        runGroup(failures, "⑨ dispose 收口", new Runnable() {
                            public void run() {
                                final AstChatList c9 = new AstChatList();
                                c9.beginStreaming();
                                c9.appendStreaming("流式");
                                final Entry e9 = c9.entries.get(0);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return e9.content instanceof AstTypewriter
                                                && ((AstTypewriter) e9.content).isStreaming();
                                    }
                                }, 3000, "⑨ 前提：内嵌 Typewriter 应在流式");
                                final AtomicInteger fired = new AtomicInteger();
                                ((AstTypewriter) e9.content).addCompletionListener(new Runnable() {
                                    public void run() { fired.incrementAndGet(); }
                                });
                                c9.dispose();
                                assert c9.isDisposed() : "⑨ dispose 后应终态";
                                assert fired.get() == 1
                                        : "⑨ dispose 应 complete 内嵌 Typewriter（回调恰一次）, got " + fired.get();
                                assert !((AstTypewriter) e9.content).isStreaming()
                                        : "⑨ dispose 后内嵌 Typewriter 应非流式";
                                // removeNotify 不对称资源检查：入树/出树不炸
                                JFrame f9 = new JFrame("AstChatList selfCheck 9");
                                f9.getContentPane().setLayout(null);
                                f9.setSize(300, 200);
                                f9.getContentPane().add(c9);
                                f9.getContentPane().remove(c9);   // removeNotify 路径
                                f9.dispose();
                            }
                        });

                        // ⑩ 贴底滚动（真实视口）：顶位新增不自动滚动；贴底新增跟随滚到末气泡
                        runGroup(failures, "⑩ 贴底滚动", new Runnable() {
                            public void run() {
                                final AstChatList c10 = new AstChatList();
                                StringBuilder long1 = new StringBuilder();
                                for (int i = 0; i < 60; i++) long1.append("长消息内容撑高列表");
                                for (int i = 0; i < 6; i++) c10.addMessage(Role.USER, long1.toString());
                                JFrame f10 = new JFrame("AstChatList selfCheck 10");
                                JScrollPane sp10 = new JScrollPane(c10);
                                f10.getContentPane().setLayout(new BorderLayout());
                                f10.getContentPane().add(sp10, BorderLayout.CENTER);
                                f10.setSize(320, 280);
                                try {
                                    f10.setVisible(true);
                                    final JViewport vp10 = sp10.getViewport();
                                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                        public boolean getAsBoolean() { return c10.getWidth() > 0 && vp10.getHeight() > 0; }
                                    }, 3000, "⑩ 前提：视口应完成布局");
                                    // 顶位（远离底部 >40px）新增：不自动滚动
                                    final int topY = vp10.getViewPosition().y;
                                    assert topY == 0 : "⑩ 前提：初始视口应在顶部, got " + topY;
                                    c10.addMessage(Role.USER, "顶部时新增——不应自动滚动");
                                    final long calmUntil = System.currentTimeMillis() + 400;
                                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                        public boolean getAsBoolean() {
                                            return System.currentTimeMillis() >= calmUntil;
                                        }
                                    }, 1500, "⑩ 顶位新增静默窗口");
                                    assert vp10.getViewPosition().y == topY
                                            : "⑩ 顶位新增不得自动滚动, got " + vp10.getViewPosition().y;
                                    // 贴底（底距 0 <40px）新增：跟随滚到末气泡
                                    vp10.setViewPosition(new Point(0, Integer.MAX_VALUE));   // 钳到最大（贴底）
                                    c10.addMessage(Role.USER, "贴底时新增——应跟随滚动");
                                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                        public boolean getAsBoolean() {
                                            c10.ensureLayout(Math.max(c10.getWidth(), 1));
                                            int last = c10.entries.size() - 1;
                                            if (c10.bubbleY == null || last >= c10.bubbleY.length) return false;
                                            return vp10.getViewPosition().y + vp10.getExtentSize().height
                                                    >= c10.bubbleY[last];
                                        }
                                    }, 3000, "⑩ 贴底新增后末气泡应滚入可见区");
                                } finally {
                                    f10.dispose();   // 可见窗必须撤（AWT 挂起 JVM 退出教训）
                                }
                            }
                        });
                    } catch (Throwable t) {
                        err[0] = t;
                    }
                }
            });
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert failures.isEmpty() : "AstChatList selfCheck 失败组:\n  " + join(failures);
        System.out.println("AstChatList self-check OK");
    }

    /** 逐行拼接失败组描述。 */
    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) sb.append(s).append("\n  ");
        return sb.toString().trim();
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstChatList().selfCheck();
    }
}
