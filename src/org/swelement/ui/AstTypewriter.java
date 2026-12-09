package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.ListenerList;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Typewriter 流式打字机文本（AI 组件族 1/4）——LLM 流式回复上屏的文本组件。
 *
 * <p>用法：
 * <pre>{@code
 *   AstTypewriter tw = new AstTypewriter();
 *   panel.add(tw);
 *   tw.append("你好，");            // 每收到一个流式分片追加一次（任意线程可调）
 *   tw.append("我是助手。");
 *   tw.complete();                  // 流结束：停光标、触发完成回调
 * }</pre></p>
 *
 * <p>设计：
 * <ul>
 *   <li>流式态：首次 {@link #append(String)} 进入，{@link #complete()} 退出（幂等，
 *       完成回调只在状态迁移时触发一次）；{@link #setText(String)} 整体替换并复位为非流式
 *       （不触发完成回调——完成语义只属于 complete）。</li>
 *   <li>折行：CJK 逐字折行（同 {@link AstTimeline} 描述折行配方），支持 {@code \n} 强制分行；
 *       布局缓存 key = 宽度@主题名@文本长度（append 只增长，v1 允许整体重算）。</li>
 *   <li>光标：流式态在末行文本尾部绘制 2px 宽 textPrimary 竖线（高 = 行高×0.8），
 *       由 {@link Animator} 循环通道以 0↔1 方波驱动（前半周期显、后半周期隐），
 *       每帧只 repaint 末行脏区；{@code Animator.isAnimationsEnabled()==false} 时光标常显；
 *       {@link #setTypingCaretEnabled(boolean)} 可整体关闭。</li>
 *   <li>颜色/间距全走主题 token：正文与光标 textPrimary、底 fillBlank、内边距 spaceSm、
 *       光标与文字间隙 spaceXs；对比度经 assertContrast 断言。</li>
 *   <li>线程模型：append/complete/setText 任意线程可调（内部 invokeLater 落 EDT，EDT 直行）；
 *       {@link #removeNotify()} 停光标通道（直持 Animator 出层停表，AstLoading 同款），
 *       重挂（addNotify）或下一分片（append）即恢复——流式态不随出层复位。</li>
 *   <li>完成回调：{@link ListenerList} 强引用注册（开发规范 §8.1，匿名 lambda 可以直接传入），
 *       逐监听器异常隔离。</li>
 *   <li>W15-T2：{@link #stop()} 停 typeAll 逐字打印通道并保留已打文字（文本/流式态
 *       原样，不触发完成回调）；{@link #finishNow()} 立即完成（全文一次上屏 +
 *       complete 收口，回调恰一次）；{@code complete()} 语义零变化——只切流式态，
 *       不停逐字表（坑①核验：stopTypingTimer 注释已随代码修正）。</li>
 * </ul></p>
 */
public class AstTypewriter extends AstDisplayComponent {

    /** 首选宽度（px，同 AstTimeline 惯例：无容器约束时的量尺宽）。 */
    private static final int PREF_W = 440;
    /**
     * 光标闪烁全周期（ms）。循环类动画为周期（blink/spin），不是过渡时长，不归
     * animFast/Base/Slow 档（Theme 动画 token 注释例外口径；AstLoading.SPIN_CYCLE_MS 同款常量）。
     */
    private static final int CARET_BLINK_CYCLE_MS = 1000;
    /** 光标竖线宽（px）。 */
    private static final int CARET_W = 2;

    /** 文本缓冲（所有变更只在 EDT；跨线程读经 bufLock 同步）。 */
    private final StringBuilder buf = new StringBuilder();
    /** buf 读写的锁（后台线程 append 投递与跨线程 getText 读的 JMM 可见性）。 */
    private final Object bufLock = new Object();
    /** 当前是否流式态（volatile：任意线程可读）。 */
    private volatile boolean streaming = false;
    /** 打字光标开关（EDT 写、paint 读）。 */
    private boolean caretEnabled = true;
    /** 完成回调注册表（强引用，开发规范 §8.1）。 */
    private final ListenerList<Runnable> completionListeners = new ListenerList<Runnable>();

    /** 光标闪烁循环通道（直持实例，AstLoading.spinLoop 模式；removeNotify 停表）。 */
    private final Animator caretLoop;
    /** 光标闪烁相位 [0,1)（EDT 写，循环回调更新；自检可手动冻结）。 */
    private float caretPhase;

    // ===== 布局缓存（宽度@主题名@文本长度 为 key） =====
    /** 布局缓存 key；null = 失效待重算。 */
    private String layoutKey;
    /** 折行结果（空文本为 {""}）。 */
    private String[] lines = new String[]{""};

    /**
     * 构造空文本的打字机组件。
     */
    public AstTypewriter() {
        caretLoop = new Animator(CARET_BLINK_CYCLE_MS, Easing::linear, new Animator.Listener() {
            /**
             * 闪烁循环回调：记录相位并只重绘末行脏区（光标是唯一随相位变化的像素）。
             *
             * @param v 循环相位 [0,1)
             */
            public void update(float v) {
                caretPhase = v;
                Rectangle r = caretDirtyRect();
                if (r != null) repaint(r.x, r.y, r.width, r.height);
            }
        });
    }

    // ==================== 流式 API ====================

    /**
     * 追加一个流式分片（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。
     * 空串/null 为完整 no-op（不改文、不启动流式态）。首次有效 append 进入流式态。
     *
     * @param chunk 分片文本
     */
    public void append(String chunk) {
        if (chunk == null || chunk.isEmpty()) return;
        if (SwingUtilities.isEventDispatchThread()) {
            appendOnEdt(chunk);
        } else {
            final String c = chunk;
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { appendOnEdt(c); }
            });
        }
    }

    /**
     * EDT 上的追加实现：缓冲追加 + 首次进入流式态（起光标通道）+ 布局失效 + 重排重绘。
     *
     * @param chunk 分片文本（非 null 非空）
     */
    private void appendOnEdt(String chunk) {
        synchronized (bufLock) {
            buf.append(chunk);
        }
        streaming = true;
        layoutKey = null;
        // 无条件起通道（B1 审查 Important）：removeNotify 停通道后组件重挂仍在流式，
        // 后续分片须恢复光标——startCaretLoop 内部 isRunning 幂等门防重复 goLoop。
        startCaretLoop();
        revalidate();
        repaint();
    }

    /**
     * 结束流式态（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。幂等：已非流式时
     * no-op、不重复触发完成回调。状态迁移时触发全部完成回调并停光标通道。
     */
    public void complete() {
        if (SwingUtilities.isEventDispatchThread()) {
            completeOnEdt();
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { completeOnEdt(); }
            });
        }
    }

    /**
     * EDT 上的完成实现：流式→非流式迁移（停光标、重绘、触发完成回调一次）。
     */
    private void completeOnEdt() {
        if (!streaming) return;
        streaming = false;
        stopCaretLoop();
        repaint();
        List<Runnable> ls = completionListeners.snapshot();
        for (Runnable l : ls) {
            try {
                l.run();
            } catch (RuntimeException ignored) {
                // 逐监听器异常隔离：单个回调异常不影响其余回调与组件状态
            }
        }
    }

    /**
     * 当前是否流式态。
     *
     * @return true 表示流式（光标闪烁中）
     */
    public boolean isStreaming() {
        return streaming;
    }

    /**
     * 整体替换文本并复位为非流式态（任意线程可调）。null 视为空串。
     * 不触发完成回调（完成语义只属于 {@link #complete()}）。
     *
     * @param text 新文本
     */
    public void setText(String text) {
        final String t = text == null ? "" : text;
        if (SwingUtilities.isEventDispatchThread()) {
            setTextOnEdt(t);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { setTextOnEdt(t); }
            });
        }
    }

    /**
     * EDT 上的整体替换实现：缓冲重置 + 复位非流式（停光标，不触发完成回调）+ 布局失效。
     *
     * @param t 新文本（非 null）
     */
    private void setTextOnEdt(String t) {
        synchronized (bufLock) {
            buf.setLength(0);
            buf.append(t);
        }
        streaming = false;
        stopCaretLoop();
        layoutKey = null;
        revalidate();
        repaint();
    }

    /**
     * 获取当前全量文本（线程安全读）。
     *
     * @return 当前文本
     */
    public String getText() {
        synchronized (bufLock) {
            return buf.toString();
        }
    }

    /** 逐字打印定时器（typeAll 通道；EDT Timer，dispose/出层停表纪律同光标通道）。 */
    private javax.swing.Timer typingTimer;
    /** typeAll 待打全文（null = 无进行中的逐字打印；W15-T2 stop/finishNow 的语义源，EDT 写）。 */
    private String pendingTypeAll;

    /**
     * 逐字打印整段文本（2026-11-07 反馈功能③）：清空后按 {@code intervalMs} 间隔
     * 逐字符上屏（等宽步进的「打字机」节奏，区别于 {@link #append(String)} 的分片流式）。
     * 打印期间处于流式态（光标闪烁）；打印完成自动 {@link #complete()}（触发完成回调）。
     * 重复调用先停上一次打印。任何线程可调（内部落 EDT）。
     *
     * @param text       要打印的文本（null/空串 = 等价 setText("") 后立即 complete）
     * @param intervalMs 字符间隔毫秒（&lt;1 抛 IllegalArgumentException）
     */
    public void typeAll(final String text, final int intervalMs) {
        if (intervalMs < 1) throw new IllegalArgumentException("intervalMs must be >= 1: " + intervalMs);
        final String t = text == null ? "" : text;
        if (SwingUtilities.isEventDispatchThread()) {
            typeAllOnEdt(t, intervalMs);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { typeAllOnEdt(t, intervalMs); }
            });
        }
    }

    /** typeAll 的 EDT 实现（复用 setText 的重置路径 + 逐字符 Timer；W15-T2：登记待打全文供 stop/finishNow 语义取用）。 */
    private void typeAllOnEdt(String t, int intervalMs) {
        stopTypingTimer();
        pendingTypeAll = null;
        setTextOnEdt("");         // 复位清空（非流式）——打印从空起步，t 是目标全文
        if (t.isEmpty()) return;  // 空文本：等价 setText("")，无流式无回调
        pendingTypeAll = t;
        final int[] idx = {0};
        typingTimer = new javax.swing.Timer(intervalMs, new java.awt.event.ActionListener() {
            /** 逐字符步进：每次追加 1 字符（appendOnEdt 进入流式态/起光标），完稿停表 + complete。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (isDisposed()) { stopTypingTimer(); pendingTypeAll = null; return; }   // dispose 终态门
                int at = idx[0];
                if (at < t.length()) {
                    appendOnEdt(String.valueOf(t.charAt(at)));
                    idx[0]++;
                }
                if (idx[0] >= t.length()) {
                    stopTypingTimer();
                    pendingTypeAll = null;   // 自然完稿：待打全文清空（stop/finishNow 转为 no-op）
                    complete();   // 流式→非流式（停光标 + 触发完成回调）
                }
            }
        });
        typingTimer.start();
    }

    /**
     * 停逐字打印定时器（幂等；typeAll 重入/完稿拍/stop/finishNow/出层/dispose 路径
     * 共用——<b>complete() 不经此</b>：complete 只切流式态，不停逐字表（W15-T2 坑①
     * 核验：原注释误列 complete 为共用路径，实际调用点无 complete，注释已随代码修正）。
     */
    private void stopTypingTimer() {
        if (typingTimer != null) {
            typingTimer.stop();
            typingTimer = null;
        }
    }

    // ==================== W15-T2：stop / finishNow ====================

    /**
     * 停止逐字打印（W15-T2，任意线程可调）：停 typeAll 通道，<b>保留已打文字</b>——
     * 文本缓冲与流式态原样（不触发完成回调；如需收口请显式 {@link #complete()}）。
     * 无进行中逐字打印时 no-op 不炸。对 {@link #append(String)} 分片流式无作用
     * （append 无自有通道，走 {@link #complete()} 收口）。
     */
    public void stop() {
        if (SwingUtilities.isEventDispatchThread()) {
            stopOnEdt();
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { stopOnEdt(); }
            });
        }
    }

    /** EDT 上的停止实现：待打全文清空 + 停逐字表（文本与流式态原样）。 */
    private void stopOnEdt() {
        pendingTypeAll = null;
        stopTypingTimer();
    }

    /**
     * 立即完成逐字打印（W15-T2，任意线程可调）：停表 + 待打全文一次性上屏 +
     * {@link #complete()} 收口（打字中途必在流式态 → 迁移非流式 + 完成回调恰一次——
     * 与「打印完成自动 complete」同语义，只是提前到位）。无进行中逐字打印时 no-op
     * 不炸不重复回调。
     */
    public void finishNow() {
        if (SwingUtilities.isEventDispatchThread()) {
            finishNowOnEdt();
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { finishNowOnEdt(); }
            });
        }
    }

    /** EDT 上的立即完成实现：全文直接入缓冲 + 布局失效 + complete 收口。 */
    private void finishNowOnEdt() {
        if (pendingTypeAll == null) return;   // 无逐字打印进行中：no-op
        String full = pendingTypeAll;
        pendingTypeAll = null;
        stopTypingTimer();
        synchronized (bufLock) {
            buf.setLength(0);
            buf.append(full);
        }
        layoutKey = null;
        revalidate();
        repaint();
        completeOnEdt();   // 流式→非流式迁移 + 完成回调（幂等：非流式时静默）
    }

    /**
     * 注册完成回调（complete 状态迁移时触发一次；null 忽略，identity 去重）。
     * 监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     *
     * @param listener 回调
     */
    public void addCompletionListener(Runnable listener) {
        completionListeners.add(listener);
    }

    /**
     * 摘除完成回调（幂等，null 忽略）。
     *
     * @param listener 回调
     */
    public void removeCompletionListener(Runnable listener) {
        completionListeners.remove(listener);
    }

    /**
     * 打字光标开关（默认开）。流式态下关闭即停闪烁通道，重开即恢复。
     *
     * @param b true 显示打字光标
     */
    public void setTypingCaretEnabled(boolean b) {
        caretEnabled = b;
        if (b) {
            startCaretLoop();
        } else {
            stopCaretLoop();
        }
        repaint();
    }

    /**
     * 查询打字光标开关。
     *
     * @return true 表示启用
     */
    public boolean isTypingCaretEnabled() {
        return caretEnabled;
    }

    // ==================== 光标通道 ====================

    /**
     * 起光标闪烁通道（流式 + 光标开 + 动画启用时；已在跑则不重起）。
     * <p>含 dispose 终态门（B1 复审 Important）：已销毁组件经重挂（addNotify）或
     * 后续分片（append）都不得复活通道——否则共享时钟永久空转 + repaint churn；
     * 文本缓冲/流式标记等 Swing 本地语义不受影响（V1 口径：dispose 是资源收口
     * 而非对象失效）。</p>
     */
    private void startCaretLoop() {
        if (!isDisposed() && streaming && caretEnabled
                && Animator.isAnimationsEnabled() && !caretLoop.isRunning()) {
            caretLoop.goLoop(CARET_BLINK_CYCLE_MS);
        }
    }

    /**
     * 停光标闪烁通道（幂等）。
     */
    private void stopCaretLoop() {
        if (caretLoop.isRunning()) caretLoop.stop();
    }

    /**
     * 光标本帧是否可见：非流式/关闭时不画；动画禁用时常显；否则方波前半周期可见。
     *
     * @return true 画光标
     */
    private boolean caretVisibleNow() {
        if (!streaming || !caretEnabled) return false;
        if (!Animator.isAnimationsEnabled()) return true;   // 无障碍/远程桌面：常显
        return caretPhase < 0.5f;
    }

    // ==================== 布局与绘制 ====================

    /**
     * 文本区内边距（组内语义，spaceSm）。
     *
     * @return 内边距（px）
     */
    private int pad() {
        return theme().getSpaceSm();
    }

    /**
     * 计算折行缓存（key = 宽度@主题名@文本长度；append 只增长，v1 整体重算）。
     *
     * @param w 参与计算的组件宽度
     */
    private void ensureLayout(int w) {
        String text;
        synchronized (bufLock) {
            text = buf.toString();
        }
        String key = w + "@" + theme().getName() + "@" + text.length();
        if (layoutKey != null && layoutKey.equals(key)) return;
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        int textW = Math.max(20, w - 2 * pad());
        List<String> raw = wrapAll(fm, text, textW);
        lines = raw.isEmpty() ? new String[]{""} : raw.toArray(new String[0]);
        layoutKey = key;
    }

    /**
     * 按宽度逐字折行（CJK 友好，同 {@link AstTimeline} 描述折行配方），支持 {@code \n}
     * 强制分行，无行数上限（流式回复不截断信息）。
     *
     * @param fm   字体度量
     * @param text 待折行文本
     * @param maxW 最大行宽（px）
     * @return 行列表（空文本为空表）
     */
    private static List<String> wrapAll(FontMetrics fm, String text, int maxW) {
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
     * 首选尺寸：宽 440（无容器约束时的量尺宽），高 = 2×spaceSm 内边距 + 折行数×行高。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        ensureLayout(PREF_W);
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        return new Dimension(PREF_W, 2 * pad() + lines.length * fm.getHeight());
    }

    /**
     * 自绘：fillBlank 底 + 逐行 drawString（textPrimary）；流式态且光标开时末行尾部
     * 画 2px textPrimary 竖线（高 = 行高×0.8；动画禁用时常显）。
     *
     * @param g 原始画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        ensureLayout(Math.max(getWidth(), 1));
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        // 底
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, w, h);
        // 正文
        Font f = theme().getFontBase();
        g2.setFont(f);
        g2.setColor(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstTypewriter 正文 on fillBlank");
        FontMetrics fm = g2.getFontMetrics(f);
        for (int i = 0; i < lines.length; i++) {
            g2.drawString(lines[i], pad(), pad() + fm.getAscent() + i * fm.getHeight());
        }
        // 打字光标（末行尾部）
        if (caretVisibleNow()) {
            String last = lines[lines.length - 1];
            int cx = Math.min(pad() + fm.stringWidth(last) + theme().getSpaceXs(),
                    Math.max(pad(), w - pad() - CARET_W));
            int ch = Math.round(fm.getHeight() * 0.8f);
            int cy = pad() + (lines.length - 1) * fm.getHeight() + (fm.getHeight() - ch) / 2;
            g2.fillRect(cx, cy, CARET_W, ch);
        }
        g2.dispose();
    }

    /**
     * 光标末行脏区（闪烁循环 repaint 范围；未布局返回 null）。
     *
     * @return 末行矩形；无有效几何返回 null
     */
    Rectangle caretDirtyRect() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return null;
        ensureLayout(Math.max(w, 1));
        FontMetrics fm = getFontMetrics(theme().getFontBase());
        int y = pad() + Math.max(0, lines.length - 1) * fm.getHeight();
        return new Rectangle(pad(), y, Math.max(1, w - 2 * pad()), fm.getHeight());
    }

    // ==================== 生命周期 ====================

    /**
     * 加入显示层级：流式态下即时重启光标闪烁通道——removeNotify 停表后重挂（基类语义可
     * 复活），不等下一分片即恢复闪烁（重挂→下一分片窗口期不得无光标，B1 审查 Important）。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        startCaretLoop();
    }

    /**
     * 出显示层级：停光标闪烁通道（直持 Animator 出层停表，AstLoading 批二十一复审同款）。
     * 流式态不随出层复位——重挂（addNotify）或下一分片（appendOnEdt）即恢复。
     */
    @Override
    public void removeNotify() {
        stopCaretLoop();
        stopTypingTimer();   // typeAll 逐字打印随出层停表（重挂后需重新发起）
        super.removeNotify();
    }

    /**
     * 显式销毁钩：停光标通道（防 dispose 时流式中共享时钟永久空转）。
     */
    @Override
    protected void onDispose() {
        stopCaretLoop();
        stopTypingTimer();   // dispose 终局停逐字打印定时器
        super.onDispose();
    }

    /**
     * 主题切换：字号/色板可能变化，折行缓存失效 + 重排重绘。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        layoutKey = null;
        revalidate();
        repaint();
        super.onThemeUpdated(oldTheme, newTheme);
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

    /** 离屏渲染（自检绘制级断言共用）。 */
    private static BufferedImage renderOffscreen(AstTypewriter tw, int w, int h) {
        tw.setSize(w, h);
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            tw.paint(gg);
        } finally {
            gg.dispose();
        }
        return img;
    }

    /**
     * 自检：brief 断言清单 ①-⑧ 全量（基础态/流式/完成回调/空分片/线程安全/
     * preferred 折行/离屏绘制+对比度/动画禁用），另附 ⑨ 光标方波绘制级断言、
     * ⑩ removeNotify 停通道、⑪ 停通道后恢复（B1 审查 Important）与
     * ⑫ dispose 终态门（B1 复审 Important）。
     */
    @Override
    protected void selfCheck() {
        final List<String> failures = new ArrayList<String>();
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ① 基础态：setText("你好") → getText 相等、isStreaming()==false
                        runGroup(failures, "① 基础态", new Runnable() {
                            public void run() {
                                AstTypewriter t1 = new AstTypewriter();
                                t1.setText("你好");
                                assert "你好".equals(t1.getText()) : "① getText 应等于 setText 内容, got " + t1.getText();
                                assert !t1.isStreaming() : "① setText 后应非流式";
                            }
                        });

                        // ② 流式：append → isStreaming()==true；complete() → false；幂等不炸
                        runGroup(failures, "② 流式态", new Runnable() {
                            public void run() {
                                AstTypewriter t2 = new AstTypewriter();
                                t2.setText("你好");
                                t2.append(" Hel");
                                assert t2.isStreaming() : "② append 后应流式";
                                t2.complete();
                                assert !t2.isStreaming() : "② complete 后应非流式";
                                t2.complete();   // 幂等：再 complete 不炸
                                assert !t2.isStreaming() : "② 重复 complete 保持非流式";
                                assert "你好 Hel".equals(t2.getText()) : "② 文本应为追加结果, got " + t2.getText();
                                assert !t2.caretLoop.isRunning() : "② complete 应停光标通道";
                            }
                        });

                        // ③ 完成回调：AtomicInteger fired；complete() 后 EDT 上 fired==1
                        runGroup(failures, "③ 完成回调", new Runnable() {
                            public void run() {
                                final AtomicInteger fired = new AtomicInteger();
                                AstTypewriter t3 = new AstTypewriter();
                                t3.addCompletionListener(new Runnable() {
                                    public void run() { fired.incrementAndGet(); }
                                });
                                t3.addCompletionListener(null);   // null 注册不炸
                                t3.append("分片");
                                t3.complete();
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return fired.get() == 1; }
                                }, 3000, "③ 完成回调 fired==1");
                                t3.complete();   // 幂等：不重复触发
                                assert fired.get() == 1 : "③ 重复 complete 不得重复回调, got " + fired.get();
                                // 未进入流式态的 complete 不触发回调
                                AstTypewriter t3b = new AstTypewriter();
                                t3b.addCompletionListener(new Runnable() {
                                    public void run() { fired.incrementAndGet(); }
                                });
                                t3b.complete();
                                assert fired.get() == 1 : "③ 非流式 complete 不触发回调";
                            }
                        });

                        // ④ append(null)/append("") 不炸不改文
                        runGroup(failures, "④ 空分片", new Runnable() {
                            public void run() {
                                AstTypewriter t4 = new AstTypewriter();
                                t4.setText("你好");
                                t4.append(null);
                                t4.append("");
                                assert "你好".equals(t4.getText()) : "④ null/空 append 不得改文, got " + t4.getText();
                                assert !t4.isStreaming() : "④ 空分片不得启动流式态";
                            }
                        });

                        // ⑤ 线程安全：非 EDT 线程 append 100 次后 EDT 等待文本长度正确
                        runGroup(failures, "⑤ 跨线程 append", new Runnable() {
                            public void run() {
                                final AstTypewriter t5 = new AstTypewriter();
                                Thread bg = new Thread(new Runnable() {
                                    public void run() {
                                        for (int i = 0; i < 100; i++) t5.append("字");
                                    }
                                });
                                bg.start();
                                try { bg.join(5000); } catch (InterruptedException e) {
                                    throw new RuntimeException("⑤ 后台线程 join 被中断", e);
                                }
                                assert !bg.isAlive() : "⑤ 后台 append 线程应已结束";
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return t5.getText().length() == 100; }
                                }, 3000, "⑤ 100 次跨线程 append 后文本长度==100");
                                assert t5.isStreaming() : "⑤ 跨线程 append 后应流式";
                                t5.complete();
                            }
                        });

                        // ⑥ preferred 高度：长文（含 \n）折行后 preferred.height > 单行高；宽度 = 构造给定
                        runGroup(failures, "⑥ preferred 折行", new Runnable() {
                            public void run() {
                                AstTypewriter single = new AstTypewriter();
                                single.setText("短文一行");
                                int singleH = single.getPreferredSize().height;
                                assert single.getPreferredSize().width == PREF_W
                                        : "⑥ 首选宽应为 " + PREF_W + ", got " + single.getPreferredSize().width;
                                StringBuilder sb = new StringBuilder();
                                for (int i = 0; i < 60; i++) sb.append("这是一段用于验证折行的长文本");
                                sb.append("\n第二段强制换行后的内容也足够长，应当继续逐字折行成多行。");
                                AstTypewriter multi = new AstTypewriter();
                                multi.setText(sb.toString());
                                FontMetrics fm = multi.getFontMetrics(theme().getFontBase());
                                int oneLineH = 2 * theme().getSpaceSm() + fm.getHeight();
                                int multiH = multi.getPreferredSize().height;
                                assert multi.getPreferredSize().width == PREF_W : "⑥ 多行首选宽应为 " + PREF_W;
                                assert multiH > oneLineH
                                        : "⑥ 折行后高度应 > 单行高 " + oneLineH + ", got " + multiH;
                                assert multiH > singleH : "⑥ 多行高度应 > 单行实例高度";
                                assert multi.lines.length > 1
                                        : "⑥ 长文应折成多行, got " + multi.lines.length;
                            }
                        });

                        // ⑦ 离屏绘制：440×preferred 高 paint 不炸；对比度断言
                        runGroup(failures, "⑦ 离屏绘制", new Runnable() {
                            public void run() {
                                AstTypewriter t7 = new AstTypewriter();
                                t7.setText("打字机文本离屏绘制校验：包含中文与 English 混排内容，验证逐行绘制与对比度断言。");
                                Dimension ps = t7.getPreferredSize();
                                BufferedImage img = renderOffscreen(t7, 440, ps.height);
                                assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                                        "AstTypewriter 正文 on fillBlank");
                                int ink = 0;
                                for (int y = 0; y < img.getHeight(); y++)
                                    for (int x = 0; x < img.getWidth(); x++)
                                        if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) ink++;
                                assert ink > 50 : "⑦ 正文墨迹应存在, ink=" + ink;
                            }
                        });

                        // ⑧ 动画禁用回归：禁用下 paint 不炸、isStreaming 语义不变（finally 恢复）
                        runGroup(failures, "⑧ 动画禁用", new Runnable() {
                            public void run() {
                                boolean prev = Animator.isAnimationsEnabled();
                                try {
                                    Animator.setAnimationsEnabled(false);
                                    AstTypewriter ctl = new AstTypewriter();
                                    ctl.append("对照");
                                    boolean ctlStreaming = ctl.isStreaming();
                                    AstTypewriter dis = new AstTypewriter();
                                    dis.append("动画禁用下流式");
                                    Dimension dps = dis.getPreferredSize();
                                    renderOffscreen(dis, 440, dps.height);   // paint 不炸
                                    assert dis.isStreaming() == ctlStreaming
                                            : "⑧ 禁用下 isStreaming 语义应不变";
                                    dis.complete();
                                    ctl.complete();
                                    assert dis.isStreaming() == ctl.isStreaming()
                                            : "⑧ 禁用下 complete 语义应不变";
                                } finally {
                                    Animator.setAnimationsEnabled(prev);
                                }
                            }
                        });

                        // ⑨ 光标方波（绘制级）：相位差分 + 限于末行 + 开关/常显等价
                        runGroup(failures, "⑨ 光标方波", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;   // 全局禁用环境下方波不可测
                                AstTypewriter t9 = new AstTypewriter();
                                t9.append("流式打字内容，光标应出现在末行尾部。");
                                assert t9.caretLoop.isRunning() : "⑨ 流式中光标通道应运行";
                                t9.caretLoop.stop();   // 冻结真实时钟，相位手动控制
                                Dimension ps9 = t9.getPreferredSize();
                                t9.caretPhase = 0.2f;   // 前半周期：光标可见
                                BufferedImage vis = renderOffscreen(t9, 440, ps9.height);
                                t9.caretPhase = 0.8f;   // 后半周期：光标隐藏
                                BufferedImage hid = renderOffscreen(t9, 440, ps9.height);
                                Rectangle band = t9.caretDirtyRect();
                                assert band != null : "⑨ 末行脏区应可得";
                                assert AstTabs.anyDiff(vis, hid, band.x, band.y,
                                        band.x + band.width - 1, band.y + band.height - 1)
                                        : "⑨ 相位切换应在末行产生光标差分";
                                assert AstTabs.diffConfined(vis, hid, band.x, band.y,
                                        band.x + band.width - 1, band.y + band.height - 1)
                                        : "⑨ 光标差分应限于末行带 " + band;
                                // 关闭光标：与隐藏相位渲染逐位一致
                                t9.setTypingCaretEnabled(false);
                                t9.caretPhase = 0.2f;
                                BufferedImage off = renderOffscreen(t9, 440, ps9.height);
                                assert AstTabs.samePixels(hid, off) : "⑨ 关闭光标后不得有光标像素";
                                assert !t9.caretLoop.isRunning() : "⑨ 关闭光标应停通道";
                                t9.setTypingCaretEnabled(true);
                                // 动画禁用：常显 == 可见相位渲染（相位强制隐藏也应画出光标）
                                boolean prev = Animator.isAnimationsEnabled();
                                try {
                                    Animator.setAnimationsEnabled(false);
                                    t9.caretPhase = 0.8f;
                                    BufferedImage always = renderOffscreen(t9, 440, ps9.height);
                                    assert AstTabs.samePixels(vis, always) : "⑨ 动画禁用光标应常显";
                                } finally {
                                    Animator.setAnimationsEnabled(prev);
                                }
                                t9.complete();
                                // complete 后不再画光标：与隐藏相位渲染逐位一致
                                BufferedImage done = renderOffscreen(t9, 440, ps9.height);
                                assert AstTabs.samePixels(hid, done) : "⑨ complete 后不得有光标像素";
                            }
                        });

                        // ⑩ removeNotify 停通道
                        runGroup(failures, "⑩ removeNotify", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;
                                final AstTypewriter t10 = new AstTypewriter();
                                t10.append("流式");
                                assert t10.caretLoop.isRunning() : "⑩ 流式中光标通道应运行";
                                JFrame f = new JFrame("AstTypewriter selfCheck");
                                f.getContentPane().setLayout(null);
                                f.setSize(480, 300);
                                f.getContentPane().add(t10);
                                f.setVisible(true);
                                f.getContentPane().remove(t10);   // 触发 removeNotify
                                assert !t10.caretLoop.isRunning() : "⑩ removeNotify 应停光标通道";
                                t10.complete();
                                f.dispose();
                            }
                        });

                        // ⑪ 停通道后恢复（B1 审查 Important）：
                        //    removeNotify 停通道 → 组件重挂仍在流式 → 后续分片/重挂须恢复光标通道
                        runGroup(failures, "⑪ 停通道后恢复", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;
                                // 路径一：通道被停（removeNotify 等任意停因）后继续 append → 通道恢复且相位在走
                                final AstTypewriter t11 = new AstTypewriter();
                                t11.append("分片一");
                                assert t11.caretLoop.isRunning() : "⑪ 前提：流式中通道运行";
                                t11.caretLoop.stop();   // 模拟 removeNotify 停通道（真实出层路径见 ⑩）
                                assert !t11.caretLoop.isRunning() : "⑪ 前提：通道已停";
                                t11.append("分片二");
                                assert t11.caretLoop.isRunning()
                                        : "⑪ 停通道后再 append 应恢复光标通道";
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return t11.caretPhase > 0.01f; }
                                }, 2000, "⑪ 恢复后光标相位应在走");
                                t11.complete();
                                // 路径二：removeNotify→addNotify（重挂）即时恢复，不等下一分片
                                AstTypewriter t11b = new AstTypewriter();
                                t11b.append("流式");
                                t11b.removeNotify();   // 出层：基类摘监听 + 停通道（流式态保留）
                                assert !t11b.caretLoop.isRunning() : "⑪ 前提：出层停通道";
                                t11b.addNotify();      // 重挂：基类幂等重挂监听 + 通道即时恢复
                                assert t11b.caretLoop.isRunning()
                                        : "⑪ 重挂（addNotify）应即时恢复光标通道";
                                t11b.complete();
                            }
                        });

                        // ⑫ dispose 终态门（B1 复审 Important）：
                        //    流式中 dispose → 重挂/后续分片都不得复活光标通道（共享时钟不得空转）
                        runGroup(failures, "⑫ dispose 终态门", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;
                                AstTypewriter t12 = new AstTypewriter();
                                t12.append("流式");
                                assert t12.caretLoop.isRunning() : "⑫ 前提：流式中通道运行";
                                t12.dispose();
                                assert t12.isDisposed() : "⑫ 前提：已 dispose";
                                assert !t12.caretLoop.isRunning() : "⑫ 前提：dispose（onDispose）应停通道";
                                t12.addNotify();   // 重挂：基类 disposed 拦截广播重挂；通道不得复活
                                assert !t12.caretLoop.isRunning()
                                        : "⑫ dispose 后重挂不得复活光标通道";
                                t12.append("分片");   // 同族路径：后续分片也不得复活
                                assert !t12.caretLoop.isRunning()
                                        : "⑫ dispose 后 append 不得复活光标通道";
                                // Swing 本地语义不受终态影响（V1 口径：dispose 是资源收口而非对象失效）
                                assert t12.isStreaming() && "流式分片".equals(t12.getText())
                                        : "⑫ dispose 后文本追加语义应照常（不抛不失效）";
                                t12.complete();   // 收尾（幂等；通道本就未运行）
                            }
                        });
                        // ⑬ W15-T2 stop/finishNow：停打字保留已打文字 / 立即完成 + 坑①行为核验
                        runGroup(failures, "⑬ stop·finishNow", new Runnable() {
                            public void run() {
                                final AtomicInteger done13 = new AtomicInteger();
                                final AstTypewriter t13 = new AstTypewriter();
                                t13.addCompletionListener(new Runnable() {
                                    public void run() { done13.incrementAndGet(); }
                                });
                                final StringBuilder target13 = new StringBuilder();
                                for (int i = 0; i < 8; i++) target13.append("0123456789");   // 80 字符
                                final String full13 = target13.toString();
                                t13.typeAll(full13, 15);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        int len = t13.getText().length();
                                        return len > 0 && len < full13.length();
                                    }
                                }, 3000, "⑬ 前提：应打字中途（部分上屏）");
                                t13.stop();
                                final int lenAtStop = t13.getText().length();
                                assert lenAtStop > 0 && lenAtStop < full13.length()
                                        : "⑬ stop 保留已打文字（部分长度）, got " + lenAtStop;
                                assert full13.startsWith(t13.getText()) : "⑬ 已打文字应为全文前缀";
                                final long calm13 = System.currentTimeMillis() + 300;
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return System.currentTimeMillis() >= calm13; }
                                }, 2000, "⑬ stop 后静默窗口");
                                assert t13.getText().length() == lenAtStop
                                        : "⑬ stop 后文字不得继续增长, " + lenAtStop + " -> " + t13.getText().length();
                                assert t13.typingTimer == null : "⑬ stop 应停逐字打印表";
                                assert done13.get() == 0 : "⑬ stop 不得触发完成回调, got " + done13.get();
                                // finishNow：新一轮 typeAll 立即完成（全文上屏 + 完成回调恰一次）
                                t13.typeAll(full13, 15);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        int len = t13.getText().length();
                                        return len > 0 && len < full13.length();
                                    }
                                }, 3000, "⑬ 前提二：应打字中途");
                                t13.finishNow();
                                assert full13.equals(t13.getText())
                                        : "⑬ finishNow 应全文立即上屏, got len=" + t13.getText().length();
                                assert !t13.isStreaming() : "⑬ finishNow 后应非流式";
                                assert done13.get() == 1 : "⑬ finishNow 触发完成回调恰一次, got " + done13.get();
                                // 无打印进行中 finishNow：no-op 不炸不重复回调
                                t13.finishNow();
                                assert done13.get() == 1 && full13.equals(t13.getText()) : "⑬ 无打印 finishNow 应 no-op";
                                // 坑①行为核验：complete() 不停逐字表（既有语义零变化——注释已随修）
                                final AstTypewriter t13b = new AstTypewriter();
                                t13b.typeAll(full13, 15);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        int len = t13b.getText().length();
                                        return len > 0 && len < full13.length();
                                    }
                                }, 3000, "⑬ 前提三：应打字中途");
                                t13b.complete();
                                assert t13b.typingTimer != null && t13b.typingTimer.isRunning()
                                        : "⑬ 坑①核验：complete 不应停逐字表（语义零变化）";
                                t13b.stop();   // 收口停表
                                assert t13b.typingTimer == null : "⑬ stop 收口停表";
                                // stop 后显式 complete 可收口（回调触发）
                                t13.typeAll(full13, 15);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        int len = t13.getText().length();
                                        return len > 0 && len < full13.length();
                                    }
                                }, 3000, "⑬ 前提四：应打字中途");
                                t13.stop();
                                t13.complete();
                                assert done13.get() == 2 && !t13.isStreaming()
                                        : "⑬ stop 后 complete 应收口（回调第二枪）, got " + done13.get();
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
        assert failures.isEmpty() : "AstTypewriter selfCheck 失败组:\n  " + join(failures);
                // 功能③（2026-11-07）：typeAll 逐字打印——interval 步进 + 完成回调 + IAE
        {
            AstTypewriter t3 = new AstTypewriter();
            final int[] done = {0};
            t3.addCompletionListener(new Runnable() { public void run() { done[0]++; }});
            t3.typeAll("abc", 30);
            AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                public boolean getAsBoolean() { return t3.isStreaming(); }
            }, 3000, "typeAll 首字符后进入流式");
            boolean t3Threw = false;
            try { t3.typeAll("x", 0); } catch (IllegalArgumentException e) { t3Threw = true; }
            assert t3Threw : "interval<1 应 IAE";
            AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                public boolean getAsBoolean() { return done[0] > 0 && !t3.isStreaming(); }
            }, 3000, "typeAll 完成");
            assert "abc".equals(t3.getText()) : "typeAll 完稿文本, got " + t3.getText();
            assert done[0] == 1 : "完成回调恰一次, got " + done[0];
            t3.typeAll("", 10);   // 空文本：等价 setText("")，无回调（非 EDT 投递需泵待落地）
            AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                public boolean getAsBoolean() { return "".equals(t3.getText()); }
            }, 3000, "空文本重置落地");
            assert "".equals(t3.getText()) && !t3.isStreaming() : "空文本无流式";
            assert done[0] == 1 : "空文本不触发完成回调";
        }

System.out.println("AstTypewriter self-check OK");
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
        new AstTypewriter().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：标签。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.LABEL;
    }
}
