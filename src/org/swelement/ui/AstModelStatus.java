package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Density;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ModelStatus 模型推理状态指示器（AI 组件族 4/4）——LLM 调用生命周期的单行自绘小件。
 *
 * <p>用法：
 * <pre>{@code
 *   AstModelStatus status = new AstModelStatus();
 *   panel.add(status);
 *   status.setState(AstModelStatus.State.THINKING);   // 思考中（三点弹跳）
 *   status.setState(AstModelStatus.State.STREAMING);  // 生成中（实心点 + 实时统计）
 *   status.updateTokens(128);                          // 每收到分片同步 token 数（任意线程可调）
 *   status.setState(AstModelStatus.State.DONE);        // 定格终值 + 「思考 X.Xs」摘要
 * }</pre></p>
 *
 * <p>六状态视觉契约（左状态区 + 右 i18n 文案）：
 * <ul>
 *   <li>IDLE——textPlaceholder 灰点（装饰性非文本元素）+「空闲」。</li>
 *   <li>THINKING——三点竖直弹跳（相位 0/1/3、2/3 周期错开，正弦偏移），primary 色，
 *       {@link Animator} 单通道 0..1 循环驱动；动画禁用时取中位静态代表帧。</li>
 *   <li>STREAMING——primary 实心点 + 统计行 {@code N tok · X.X tok/s · MM:SS}
 *       （计时自进入 STREAMING 起，System.nanoTime 差，500ms 周期重绘）。</li>
 *   <li>DONE——success ✓ + 定格统计终值并前缀「思考 X.Xs」摘要（THINKING 时长记录）。</li>
 *   <li>ERROR——danger ✗ + 重试提示文案；可经 {@link #setState(State, String)} /
 *       {@link #setErrorMessage(String)} 设自定义错误文案（W15-T4，仅 ERROR 态渲染）。</li>
 *   <li>CANCELLED——textPlaceholder 中性短横 +「已取消」（W15-T4：用户中止，
 *       通道随迁移收口，计数/统计保持冻结现场）。</li>
 * </ul></p>
 *
 * <p>设计：
 * <ul>
 *   <li>高度走 Density 控件小档（{@link Theme#getControlHeight(SizeTier)} SMALL 档：
 *       紧凑 24 / 默认 28 / 宽松 32——与 AstTag 等单行件同口径）。</li>
 *   <li>对比度：IDLE/THINKING/STREAMING 文案 textRegular@fillBlank；DONE 文案用
 *       AA 深化的 success（纯 {@code #67C23A} 对白底仅 2.16:1，经
 *       {@link ElementTheme#ensureContrastMemo} 推进到 ≥4.5:1——与 Theme.getDangerText()
 *       对 danger 的派生同款）；ERROR 文案用 {@link Theme#getDangerText()}（库内
 *       文字专用深化 danger，dark 下与 danger 同值）。左区点/勾/叉为伴随文字的
 *       装饰性图形（状态语义由 AA 达标文字承载），不做 4.5:1 文字断言。</li>
 *   <li>线程模型：setState/updateTokens 任意线程可调（内部 invokeLater 落 EDT，
 *       EDT 直行）；动画通道与计时器一律 {@code !isDisposed()} 终态门
 *       （B1 教训：dispose 后重挂/复调不得复活共享时钟）。</li>
 *   <li>生命周期：removeNotify 停 THINKING 弹跳通道与 STREAMING 计时器（停表）；
 *       addNotify 按当前状态恢复（计时基于绝对时刻，恢复即续走）。</li>
 *   <li>i18n：文案 paint 期经 {@link AstMessages} 取值（基础包与英文包两处同步），
 *       语言切换经基类默认钩自动重绘。</li>
 * </ul></p>
 */
public class AstModelStatus extends AstDisplayComponent {

    /** 推理状态（W15-T4：新增 {@code CANCELLED}——用户中止，中性灰语义）。 */
    public enum State { IDLE, THINKING, STREAMING, DONE, ERROR, CANCELLED }

    // ==================== 布局常量（brief 视觉契约口径，非主题 token） ====================

    /** 左侧状态区宽（px，brief 视觉契约）。 */
    private static final int STATUS_ZONE_W = 10;
    /** IDLE 灰点直径（px）。 */
    private static final int IDLE_DOT_D = 6;
    /** STREAMING 实心点直径（px）。 */
    private static final int STREAM_DOT_D = 8;
    /** THINKING 单点直径（px；3×D+2×GAP == STATUS_ZONE_W 恰好，selfCheck M1 断言）。 */
    private static final int THINK_DOT_D = 2;
    /** THINKING 三点横向间距（px）。 */
    private static final int THINK_DOT_GAP = 2;
    /** THINKING 弹跳竖直偏移幅度（px）。 */
    private static final int BOUNCE_AMP = 2;
    /** DONE ✓ / ERROR ✗ 字形外框边长（px）。 */
    private static final int GLYPH_SIZE = 10;
    /** ✓/✗ 笔画宽（px）。 */
    private static final float GLYPH_STROKE = 2f;

    // ==================== 动画/计时常量（循环周期，不归 animFast/Base/Slow 档） ====================

    /** 三点弹跳全周期（ms，循环类动画周期口径，同 AstTypewriter.CARET_BLINK_CYCLE_MS）。 */
    private static final int BOUNCE_CYCLE_MS = 1200;
    /** STREAMING 计时重绘间隔（ms，brief：Swing Timer 500ms repaint）。 */
    private static final int CLOCK_TICK_MS = 500;
    /** 统计行预热门槛（ms）：进入 STREAMING 前段只显标签，避免 0 秒除零式巨幅速率。 */
    private static final long STATS_WARMUP_MS = 200;
    /** 文案与统计段分隔符（显示标点，非间距 token）。 */
    private static final String SEG_SEP = " · ";

    /** 当前状态（EDT 写；volatile 供任意线程 getState 读）。 */
    private volatile State state = State.IDLE;
    /** token 计数（EDT 写；volatile 供任意线程 getTokenCount 读）。 */
    private volatile int tokens;
    /**
     * 自定义错误文案（W15-T4；volatile 供任意线程读）。仅 {@link State#ERROR} 态渲染
     * （替代 i18n 默认「出错，请重试」）；null = 未设置走 i18n 默认。存续规则（javadoc
     * 落定）：非 IDLE 迁移不清除（跨轮重试复用），IDLE 全复位清除；显式清除走
     * {@link #setErrorMessage(String)} 传 null 或 {@link #setState(State, String)}。
     */
    private volatile String errorMessage;
    /** THINKING 进入时刻（nanoTime；0 = 本轮未思考）。 */
    private long thinkStartNanos;
    /** THINKING 累计毫秒（离开 THINKING 时定格）。 */
    private long thinkElapsedMs;
    /** STREAMING 进入时刻（nanoTime；0 = 本轮未流式）。 */
    private long streamStartNanos;
    /** DONE 定格的统计终值（空串 = 无统计）。 */
    private String frozenStats = "";

    /** 三点弹跳循环通道（直持实例，AstTypewriter.caretLoop 模式；removeNotify/dispose 停表）。 */
    private final Animator bounceLoop;
    /** 弹跳相位 [0,1)（EDT 写，循环回调更新）。 */
    private float bouncePhase;
    /** STREAMING 计时器（500ms repaint；动画禁用时照走——计时不属动画）。 */
    private final Timer clockTimer;

    /**
     * 构造推理状态指示器（初态 IDLE）。
     */
    public AstModelStatus() {
        bounceLoop = new Animator(BOUNCE_CYCLE_MS, Easing::linear, new Animator.Listener() {
            /**
             * 弹跳循环回调：记录相位并只重绘左区脏区（弹跳点是唯一随相位变化的像素）。
             *
             * @param v 循环相位 [0,1)
             */
            public void update(float v) {
                bouncePhase = v;
                if (getWidth() > 0 && getHeight() > 0) {
                    repaint(0, 0, STATUS_ZONE_W + theme().getSpaceSm(), getHeight());
                }
            }
        });
        clockTimer = new Timer(CLOCK_TICK_MS, new ActionListener() {
            /**
             * 计时回调：整行重绘（MM:SS 与 tok/s 随墙钟变化）。
             *
             * @param e 事件
             */
            public void actionPerformed(ActionEvent e) {
                repaint();
            }
        });
        clockTimer.setRepeats(true);
    }

    // ==================== 状态与数据 API ====================

    /**
     * 切换推理状态（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。null 抛 IAE。
     * 同态重设为幂等 no-op（不重置计时/计数）。
     *
     * @param s 新状态
     */
    public void setState(final State s) {
        // null 前置校验（fail-fast）：任意线程调用在投递前即抛，不等 EDT（审查 m2）
        if (s == null) throw new IllegalArgumentException("state must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setStateOnEdt(s);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { setStateOnEdt(s); }
            });
        }
    }

    /**
     * 切换推理状态并设置自定义错误文案（W15-T4 两参重载，任意线程可调）。语义 =
     * {@code setState(s)} + {@code setErrorMessage(errorMessage)} 两步按序落 EDT
     * （同态 no-op 时文案仍更新——窄口幂等只对状态本身）。{@code errorMessage} 仅
     * {@link State#ERROR} 态渲染（替代 i18n 默认）；传 null = 清除回 i18n 默认；
     * 非 ERROR 态传入的文案只存储不渲染（存续规则见 {@link #setErrorMessage(String)}）。
     *
     * @param s            新状态
     * @param errorMessage 自定义错误文案（null = 清除）
     */
    public void setState(final State s, final String errorMessage) {
        setState(s);
        setErrorMessage(errorMessage);
    }

    /**
     * 设置自定义错误文案（W15-T4，任意线程可调；非 EDT 内部 invokeLater 落 EDT）。
     * 仅 {@link State#ERROR} 态渲染；null = 清除回 i18n 默认文案。
     * <p>存续规则（javadoc 落定）：进入 {@link State#IDLE} 全复位时清除；迁移到其他
     * 非错误态只存储不渲染（如 STREAMING → ERROR 的重试轮复用同一文案）。</p>
     *
     * @param msg 自定义错误文案（null = 清除）
     */
    public void setErrorMessage(final String msg) {
        if (SwingUtilities.isEventDispatchThread()) {
            applyErrorMessage(msg);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { applyErrorMessage(msg); }
            });
        }
    }

    /**
     * EDT 上的错误文案落值：写 volatile 字段；ERROR 态下重绘（其他态只存储）。
     *
     * @param msg 自定义错误文案（可为 null）
     */
    private void applyErrorMessage(String msg) {
        errorMessage = msg;
        if (state == State.ERROR) repaint();
    }

    /**
     * 自定义错误文案读回（线程安全；null = 未设置走 i18n 默认）。
     *
     * @return 自定义错误文案或 null
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * EDT 上的状态迁移实现：THINKING 时长定格、STREAMING 计时起算、DONE 统计定格、
     * IDLE 全复位，随后按新状态收口/起用动画与计时通道。
     *
     * @param s 新状态（非 null）
     */
    private void setStateOnEdt(State s) {
        if (s == null) throw new IllegalArgumentException("state must not be null");
        if (s == state) return;
        long now = System.nanoTime();
        // 离开 THINKING：定格思考时长（并入 DONE 摘要）
        if (state == State.THINKING && thinkStartNanos != 0L) {
            thinkElapsedMs = Math.max(0L, (now - thinkStartNanos) / 1_000_000L);
        }
        switch (s) {
            case IDLE:
                tokens = 0;
                thinkStartNanos = 0L;
                thinkElapsedMs = 0L;
                streamStartNanos = 0L;
                frozenStats = "";
                errorMessage = null; // W15-T4：全复位含自定义错误文案（存续规则唯一清除点）
                break;
            case THINKING:
                thinkStartNanos = now;
                thinkElapsedMs = 0L;
                tokens = 0;
                frozenStats = "";
                break;
            case STREAMING:
                streamStartNanos = now;
                // 非 THINKING 来源 = 新一轮无思考：思考时长与起算点一并清零
                // （thinkStartNanos 残留会让 DONE 误放行「思考 0.0s」陈旧前缀，审查 m1）
                if (state != State.THINKING) {
                    thinkStartNanos = 0L;
                    thinkElapsedMs = 0L;
                }
                tokens = 0;
                frozenStats = "";
                break;
            case DONE:
                frozenStats = streamStartNanos != 0L
                        ? formatStats(elapsedMs(now), tokens) : "";
                break;
            case ERROR:
                // 数据不 mutate（自定义错误文案经 setErrorMessage/setState(State,String) 落值）
                break;
            case CANCELLED:
                // W15-T4：用户中止——通道由 syncChannels 统一收口（非 THINKING/STREAMING
                // 即停表），计数/统计保持冻结现场（重挂/回 IDLE 才复位）
                break;
            default:
                break;
        }
        state = s;
        syncChannels();
        revalidate();
        repaint();
    }

    /**
     * 当前状态（线程安全读）。
     *
     * @return 状态
     */
    public State getState() {
        return state;
    }

    /**
     * 同步 token 计数（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。
     * 仅 STREAMING 态生效（DONE 后调用不改计数——终值已定格）；其余态 no-op。
     *
     * @param count 已产出的 token 总数（负数按 0）
     */
    public void updateTokens(final int count) {
        if (SwingUtilities.isEventDispatchThread()) {
            updateTokensOnEdt(count);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { updateTokensOnEdt(count); }
            });
        }
    }

    /**
     * EDT 上的计数实现：STREAMING 态记录并重绘（统计行 N/tok/s 即时刷新）。
     *
     * @param count token 总数
     */
    private void updateTokensOnEdt(int count) {
        if (state != State.STREAMING) return;
        tokens = Math.max(0, count);
        repaint();
    }

    /**
     * 当前 token 计数（线程安全读）。
     *
     * @return token 数
     */
    public int getTokenCount() {
        return tokens;
    }

    // ==================== 通道生命周期 ====================

    /**
     * 按当前状态收口/起用动画与计时通道（EDT）。含 dispose 终态门（B1 教训）：
     * 已销毁组件经重挂（addNotify）或复调（setState）都不得复活共享时钟。
     */
    private void syncChannels() {
        // THINKING 弹跳通道：仅动画启用时跑；动画禁用走 paint 静态代表帧分支
        if (!isDisposed() && state == State.THINKING
                && Animator.isAnimationsEnabled() && !bounceLoop.isRunning()) {
            bounceLoop.goLoop(BOUNCE_CYCLE_MS);
        } else if (state != State.THINKING && bounceLoop.isRunning()) {
            bounceLoop.stop();
        }
        // STREAMING 计时器：动画禁用也照走（计时非动画，brief 口径）
        if (!isDisposed() && state == State.STREAMING && !clockTimer.isRunning()) {
            clockTimer.restart();
        } else if (state != State.STREAMING && clockTimer.isRunning()) {
            clockTimer.stop();
        }
    }

    /**
     * 加入显示层级：按当前状态恢复通道（removeNotify 停表后重挂即续走——
     * 计时基于绝对时刻，无跳变；dispose 后被终态门拦截不复活）。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        syncChannels();
    }

    /**
     * 出显示层级：停弹跳通道与计时器（brief：removeNotify 停表）。
     * 状态不随出层复位——重挂按状态恢复。
     */
    @Override
    public void removeNotify() {
        if (bounceLoop.isRunning()) bounceLoop.stop();
        if (clockTimer.isRunning()) clockTimer.stop();
        super.removeNotify();
    }

    /**
     * 显式销毁钩：停全部通道（防 dispose 后共享时钟空转）。
     */
    @Override
    protected void onDispose() {
        if (bounceLoop.isRunning()) bounceLoop.stop();
        if (clockTimer.isRunning()) clockTimer.stop();
        super.onDispose();
    }

    // ==================== 文案与统计 ====================

    /**
     * 自进入 STREAMING 起的流逝毫秒（EDT）。
     *
     * @return 流逝毫秒；未进入 STREAMING 返回 0
     */
    private long elapsedMsNow() {
        return streamStartNanos == 0L ? 0L : elapsedMs(System.nanoTime());
    }

    /**
     * 相对 STREAMING 起点的流逝毫秒。
     *
     * @param now 当前 nanoTime
     * @return 流逝毫秒
     */
    private long elapsedMs(long now) {
        return Math.max(0L, (now - streamStartNanos) / 1_000_000L);
    }

    /**
     * 统计段格式串 {@code N tok · X.X tok/s · MM:SS}（i18n 键 model.status.stats，
     * 三段经 MessageFormat 注入——N 与速率均传串防千分位分组）。
     * 预热门槛内（≤{@value #STATS_WARMUP_MS}ms）返回空串（只显状态标签）。
     *
     * @param elapsedMs  流逝毫秒
     * @param tokenCount token 数
     * @return 统计段；未过预热返回 ""
     */
    static String formatStats(long elapsedMs, int tokenCount) {
        if (elapsedMs <= STATS_WARMUP_MS) return "";
        double secs = elapsedMs / 1000.0;
        return AstMessages.getFmt("model.status.stats",
                String.valueOf(tokenCount), oneDecimal(tokenCount / secs), mmss(elapsedMs));
    }

    /**
     * MM:SS 计时段（分秒两位零填充）。
     *
     * @param ms 流逝毫秒
     * @return {@code MM:SS}
     */
    private static String mmss(long ms) {
        long s = ms / 1000L;
        return String.format(Locale.ROOT, "%02d:%02d", s / 60L, s % 60L);
    }

    /**
     * 一位小数格式化（Locale.ROOT——小数点与库内统计串口径一致）。
     *
     * @param v 数值
     * @return {@code X.X}
     */
    private static String oneDecimal(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /**
     * 当前整行文案（paint 与自检共用；EDT 取值）。
     * IDLE/THINKING/CANCELLED = 状态标签；STREAMING = 标签 + 统计段（过预热后）；
     * DONE = 「思考 X.Xs」摘要前缀 + 定格统计终值（无统计时回落完成标签）；
     * ERROR = 自定义错误文案（{@link #setErrorMessage} 设置时，W15-T4）否则 i18n 默认。
     *
     * @return 当前行文案
     */
    String lineText() {
        switch (state) {
            case IDLE: return AstMessages.get("model.status.idle");
            case THINKING: return AstMessages.get("model.status.thinking");
            case STREAMING: {
                String stats = formatStats(elapsedMsNow(), tokens);
                return stats.isEmpty() ? AstMessages.get("model.status.streaming")
                        : AstMessages.get("model.status.streaming") + SEG_SEP + stats;
            }
            case DONE: {
                String thought = (thinkStartNanos != 0L || thinkElapsedMs > 0L)
                        ? thoughtPrefix() : "";
                if (!frozenStats.isEmpty()) {
                    return thought.isEmpty() ? frozenStats : thought + SEG_SEP + frozenStats;
                }
                return thought.isEmpty() ? AstMessages.get("model.status.done")
                        : thought + SEG_SEP + AstMessages.get("model.status.done");
            }
            case ERROR:
                // W15-T4：自定义错误文案优先（仅 ERROR 态渲染），null 回落 i18n 默认
                return errorMessage != null ? errorMessage : AstMessages.get("model.status.error");
            case CANCELLED: return AstMessages.get("model.status.cancelled");
            default: return "";
        }
    }

    /**
     * 「思考 X.Xs」摘要前缀（THINKING 累计毫秒 → 一位小数秒）。
     *
     * @return 摘要前缀
     */
    private String thoughtPrefix() {
        return AstMessages.getFmt("model.status.thought", oneDecimal(thinkElapsedMs / 1000.0));
    }

    // ==================== 绘制 ====================

    /**
     * DONE 文字色：AA 深化 success（纯 success 对 light fillBlank 不达 4.5:1，
     * 派生口径同 Theme.getDangerText()；dark 下原值已达标即原样返回）。
     *
     * @return 深化 success
     */
    private Color successText() {
        return ElementTheme.ensureContrastMemo(theme().getSuccess(), theme().getFillBlank(), 4.5f);
    }

    /**
     * THINKING/STREAMING 状态点 ink（Wave3 ⑥ N14，1.4.11 ≥3:1）：无文字时该点是状态的
     * 唯一载体——primary 派生到对 fillBlank ≥3:1（AstRadio.checkInk 同款公式；light 生
     * primary 2.78 不达标，dark 原色达标原样返回）。
     *
     * @return 派生活动点 ink
     */
    private Color activeDotInk() {
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 3.0f);
    }

    /**
     * 各状态文案色（DONE=深化 success / ERROR=dangerText / 其余含 CANCELLED=textRegular）。
     *
     * @param s 状态
     * @return 文案色
     */
    private Color textColorFor(State s) {
        switch (s) {
            case DONE: return successText();
            case ERROR: return theme().getDangerText();
            default: return theme().getTextRegular();
        }
    }

    /**
     * 首选尺寸：高 = Density 控件小档（紧凑 24/默认 28/宽松 32）；
     * 宽 = 左状态区 + spaceSm 间隙 + 当前行文案宽 + spaceSm 尾垫。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        Font f = theme().getFontSmall();
        FontMetrics fm = getFontMetrics(f);
        return new Dimension(
                STATUS_ZONE_W + theme().getSpaceSm() + fm.stringWidth(lineText()) + theme().getSpaceSm(),
                theme().getControlHeight(SizeTier.SMALL));
    }

    /**
     * 自绘：fillBlank 底 + 左状态区图形（灰点/弹跳三点/实心点/✓/✗）+ 右文案。
     * 文案色对按实际绘制色对断言（-ea 下逐状态 AA 校验）。
     *
     * @param g 原始画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        int w = getWidth(), h = getHeight();
        // 底
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, w, h);
        // 左状态区（中心 = 状态区水平中线 × 行垂直中线）
        int midY = h / 2;
        int cx = STATUS_ZONE_W / 2;
        switch (state) {
            case IDLE:
                // 灰点：装饰性非文本元素（状态语义由右侧 AA 文字承载）
                fillDot(g2, cx, midY, IDLE_DOT_D, theme().getTextPlaceholder());
                break;
            case THINKING: {
                // 三点弹跳：相位 i/3 错开，竖直偏移 sin；动画禁用取中位静态代表帧
                boolean anim = Animator.isAnimationsEnabled();
                int[] centers = thinkingDotCenters();
                for (int i = 0; i < 3; i++) {
                    float phase = anim ? (bouncePhase + i / 3f) % 1f : 0f;
                    int yOff = Math.round(-BOUNCE_AMP * (float) Math.sin(2f * (float) Math.PI * phase));
                    fillDot(g2, centers[i], midY + yOff, THINK_DOT_D, activeDotInk());
                }
                break;
            }
            case STREAMING:
                fillDot(g2, cx, midY, STREAM_DOT_D, activeDotInk());
                break;
            case DONE:
                drawGlyph(g2, cx, midY, true, successText());
                break;
            case ERROR:
                drawGlyph(g2, cx, midY, false, theme().getDangerText());
                break;
            case CANCELLED:
                // W15-T4：取消短横（中性「中止」语义，同 IDLE 灰点的 textPlaceholder）
                // ——装饰性非文本元素，状态语义由右侧 AA 文字承载
                g2.setColor(theme().getTextPlaceholder());
                g2.setStroke(new BasicStroke(GLYPH_STROKE, BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g2.drawLine(cx - 3, midY, cx + 3, midY);
                break;
            default:
                break;
        }
        // 右文案区
        Font f = theme().getFontSmall();
        g2.setFont(f);
        Color fg = textColorFor(state);
        g2.setColor(fg);
        assertContrast(fg, theme().getFillBlank(), "AstModelStatus 文案 on fillBlank (" + state + ")");
        FontMetrics fm = g2.getFontMetrics(f);
        g2.drawString(lineText(), STATUS_ZONE_W + theme().getSpaceSm(),
                midY - fm.getHeight() / 2 + fm.getAscent());
        g2.dispose();
    }

    /**
     * THINKING 三点圆心 x 坐标（span 居中于状态区中线）。
     * paint 与 selfCheck 几何断言共用单一来源（审查 M1：三点外接框须完整落在
     * [0, STATUS_ZONE_W] 内，曾因 4px 点 span=16 超宽导致左点被组件左缘裁切）。
     *
     * @return 三个圆心 x
     */
    private int[] thinkingDotCenters() {
        int span = 3 * THINK_DOT_D + 2 * THINK_DOT_GAP;
        int x0 = STATUS_ZONE_W / 2 - span / 2 + THINK_DOT_D / 2;
        return new int[]{x0, x0 + THINK_DOT_D + THINK_DOT_GAP, x0 + 2 * (THINK_DOT_D + THINK_DOT_GAP)};
    }

    /**
     * 画 ✓/✗ 字形（两段笔画，GLYPH_SIZE 外框内接；圆头笔触）。
     *
     * @param g2    画布
     * @param cx    中心 x
     * @param cy    中心 y
     * @param check true=✓ / false=✗
     * @param color 颜色
     */
    private static void drawGlyph(Graphics2D g2, int cx, int cy, boolean check, Color color) {
        g2.setColor(color);
        g2.setStroke(new BasicStroke(GLYPH_STROKE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int r = GLYPH_SIZE / 2;
        if (check) {
            g2.drawLine(cx - r + 1, cy - 1, cx - 1, cy + r - 1);
            g2.drawLine(cx - 1, cy + r - 1, cx + r - 1, cy - r + 2);
        } else {
            g2.drawLine(cx - r + 1, cy - r + 1, cx + r - 1, cy + r - 1);
            g2.drawLine(cx - r + 1, cy + r - 1, cx + r - 1, cy - r + 1);
        }
    }

    /**
     * 画实心圆点。
     *
     * @param g2       画布
     * @param cx       圆心 x
     * @param cy       圆心 y
     * @param d        直径
     * @param color    颜色
     */
    private static void fillDot(Graphics2D g2, int cx, int cy, int d, Color color) {
        g2.setColor(color);
        g2.fillOval(cx - d / 2, cy - d / 2, d, d);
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
    private static BufferedImage renderOffscreen(AstModelStatus m, int w, int h) {
        m.setSize(w, h);
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            m.paint(gg);
        } finally {
            gg.dispose();
        }
        return img;
    }

    /**
     * 整幅不透明墨迹像素计数（W15-T4 ⑭ 组共用，⑬ 组内联口径提升）。
     *
     * @param img 快照
     * @return alpha &gt; 120 的像素数
     */
    private static int inkCount(BufferedImage img) {
        int ink = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) ink++;
        return ink;
    }

    /**
     * 自检：brief 断言清单 ①-⑨ 全量（初态/高度 Density 档/计数定格/统计串/思考摘要/
     * 五状态离屏/对比度矩阵/动画禁用/i18n 两处），另附 ⑩ removeNotify 停表、
     * ⑪ dispose 终态门、⑫ 跨线程 EDT 分路与 ⑬ dark 主题回归（finally 恢复）。
     */
    @Override
    protected void selfCheck() {
        final List<String> failures = new ArrayList<String>();
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ① 初态 IDLE；setState(STREAMING) 可读回；null state 抛 IAE
                        runGroup(failures, "① 初态与状态机", new Runnable() {
                            public void run() {
                                AstModelStatus m1 = new AstModelStatus();
                                assert m1.getState() == State.IDLE : "① 初态应 IDLE, got " + m1.getState();
                                m1.setState(State.STREAMING);
                                assert m1.getState() == State.STREAMING : "① setState(STREAMING) 应可读回";
                                boolean threw = false;
                                try { m1.setState(null); } catch (IllegalArgumentException e) { threw = true; }
                                assert threw : "① setState(null) 必须 IAE";
                                // 非 EDT 线程 null：投递前即参数校验（fail-fast，不等 EDT）
                                threw = false;
                                try { m1.setState(null); } catch (IllegalArgumentException e) { threw = true; }
                                assert threw : "① EDT 上 setState(null) 应 IAE";
                                m1.setState(State.IDLE);   // 收口：停 STREAMING 计时器（防 AWT 常驻）
                            }
                        });

                        // ② 高度走 Density：preferred.height == 当前 Density 控件小档（写死期望值）
                        runGroup(failures, "② Density 高度档", new Runnable() {
                            public void run() {
                                Density saved = org.swelement.core.theme.ThemeManager.getDensity();
                                try {
                                    org.swelement.core.theme.ThemeManager.setDensity(Density.COMPACT);
                                    AstModelStatus c = new AstModelStatus();
                                    assert c.getPreferredSize().height == 24
                                            : "② COMPACT 首选高应 24, got " + c.getPreferredSize().height;
                                    org.swelement.core.theme.ThemeManager.setDensity(Density.DEFAULT);
                                    AstModelStatus d = new AstModelStatus();
                                    assert d.getPreferredSize().height == 28
                                            : "② DEFAULT 首选高应 28, got " + d.getPreferredSize().height;
                                    org.swelement.core.theme.ThemeManager.setDensity(Density.LARGE);
                                    AstModelStatus l = new AstModelStatus();
                                    assert l.getPreferredSize().height == 32
                                            : "② LARGE 首选高应 32, got " + l.getPreferredSize().height;
                                    // 与真实 API 口径逐档复核（梯表见 Density 类注释：
                                    // SMALL 档 COMPACT=24 / DEFAULT=28 / LARGE=32）
                                    assert 24 == Density.COMPACT.height(SizeTier.SMALL)
                                            && 28 == Density.DEFAULT.height(SizeTier.SMALL)
                                            && 32 == Density.LARGE.height(SizeTier.SMALL)
                                            : "② Density SMALL 档梯表应为 24/28/32";
                                } finally {
                                    org.swelement.core.theme.ThemeManager.setDensity(saved);
                                }
                                assert new AstModelStatus().getPreferredSize().height
                                        == org.swelement.core.theme.ThemeManager.getDensity().height(SizeTier.SMALL)
                                        : "② 首选高应随当前 Density SMALL 档联动";
                            }
                        });

                        // ③ 计数：STREAMING 中 updateTokens 可读回；DONE 后不改计数
                        runGroup(failures, "③ token 计数", new Runnable() {
                            public void run() {
                                AstModelStatus m3 = new AstModelStatus();
                                m3.setState(State.STREAMING);
                                assert m3.getTokenCount() == 0 : "③ 进入 STREAMING 计数应清零";
                                m3.updateTokens(50);
                                assert m3.getTokenCount() == 50
                                        : "③ updateTokens(50) 应读回 50, got " + m3.getTokenCount();
                                m3.setState(State.DONE);
                                m3.updateTokens(99);
                                assert m3.getTokenCount() == 50
                                        : "③ DONE 后 updateTokens 不得改计数, got " + m3.getTokenCount();
                            }
                        });

                        // ④ 统计串：formatStats 包内直测（i18n 串渲染进 paint 前的格式化单元）
                        runGroup(failures, "④ 统计格式串", new Runnable() {
                            public void run() {
                                String warm = formatStats(100L, 50);
                                assert warm.isEmpty()
                                        : "④ 预热期（<=200ms）统计段应为空, got " + warm;
                                String s = formatStats(250L, 50);
                                assert s.contains("tok") : "④ elapsed>200ms 统计应含 tok, got " + s;
                                assert s.contains("tok/s") : "④ 统计应含速率单位 tok/s, got " + s;
                                String full = formatStats(1000L, 10);
                                assert full.contains("10 tok") : "④ 统计应含计数, got " + full;
                                assert full.contains("10.0 tok/s") : "④ 速率应一位小数, got " + full;
                                assert full.contains("00:01") : "④ 计时应 MM:SS, got " + full;
                                assert formatStats(65_000L, 0).contains("01:05")
                                        : "④ 分进位应 01:05, got " + formatStats(65_000L, 0);
                            }
                        });

                        // ⑤ THINKING 时长并入 DONE 摘要：THINKING→等 250ms→STREAMING→DONE 含思考秒数
                        runGroup(failures, "⑤ 思考摘要", new Runnable() {
                            public void run() {
                                final AstModelStatus m5 = new AstModelStatus();
                                final long t0 = System.nanoTime();
                                m5.setState(State.THINKING);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return (System.nanoTime() - t0) / 1_000_000L >= 250L;
                                    }
                                }, 3000, "⑤ THINKING 等 250ms");
                                m5.setState(State.STREAMING);
                                m5.updateTokens(50);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return m5.elapsedMsNow() > STATS_WARMUP_MS; }
                                }, 3000, "⑤ STREAMING 过预热");
                                String streaming = m5.lineText();
                                assert streaming.contains("tok") : "⑤ STREAMING 行应含统计, got " + streaming;
                                m5.setState(State.DONE);
                                String done = m5.lineText();
                                assert done.contains(AstMessages.get("model.status.thought").split("\\{0\\}")[0])
                                        : "⑤ DONE 摘要应含思考前缀, got " + done;
                                // 摘要秒数断言按当前语言包格式串派生（前缀+一位小数+后缀），
                                // 不硬编码中文文案（审查顺带：绑定 zh 默认 locale 的正则移除）
                                String[] tp = AstMessages.get("model.status.thought").split("\\{0\\}", -1);
                                assert done.matches("(?s).*" + java.util.regex.Pattern.quote(tp[0])
                                        + "\\d+\\.\\d" + java.util.regex.Pattern.quote(tp[1]) + ".*")
                                        : "⑤ DONE 摘要应含思考秒数（X.Xs）, got " + done;
                                assert done.contains("tok") : "⑤ DONE 应定格统计终值, got " + done;
                                assert !m5.clockTimer.isRunning() : "⑤ DONE 应停计时器";
                                // m1 回归：第二轮无思考的 DONE 不得残留陈旧「思考 0.0s」前缀
                                // （路径 DONE→STREAMING→DONE，未经 THINKING/IDLE 复位）
                                m5.setState(State.STREAMING);
                                m5.updateTokens(10);
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return m5.elapsedMsNow() > STATS_WARMUP_MS; }
                                }, 3000, "m1 第二轮 STREAMING 过预热");
                                m5.setState(State.DONE);
                                String done2 = m5.lineText();
                                assert !done2.contains(AstMessages.get("model.status.thought").split("\\{0\\}")[0])
                                        : "m1 跨轮 DONE 不得残留思考前缀, got " + done2;
                                assert done2.contains("tok") : "m1 跨轮 DONE 应保留统计终值, got " + done2;
                            }
                        });

                        // ⑥ 离屏：五状态各 paint 不炸（400×preferred）
                        runGroup(failures, "⑥ 五状态离屏", new Runnable() {
                            public void run() {
                                AstModelStatus m6 = new AstModelStatus();
                                for (State s : State.values()) {
                                    m6.setState(s);
                                    if (s == State.STREAMING) m6.updateTokens(120);
                                    Dimension ps = m6.getPreferredSize();
                                    renderOffscreen(m6, 400, ps.height);   // 不炸即过
                                }
                                // M1 回归：THINKING 三点外接框完整落在状态区 [0, STATUS_ZONE_W]
                                // （几何与 paint 共用 thinkingDotCenters 单一来源；曾因 4px 点
                                // span=16 超宽，左点 fillOval 起点为负被组件左缘裁切 3/4 宽度）
                                int span = 3 * THINK_DOT_D + 2 * THINK_DOT_GAP;
                                assert span <= STATUS_ZONE_W
                                        : "M1 三点 span 应不超状态区, span=" + span
                                          + " zone=" + STATUS_ZONE_W;
                                int[] centers = m6.thinkingDotCenters();
                                assert centers.length == 3 : "M1 三点圆心应可得";
                                for (int c : centers) {
                                    int left = c - THINK_DOT_D / 2;
                                    assert left >= 0 && left + THINK_DOT_D <= STATUS_ZONE_W
                                            : "M1 三点应完整可见（左点不得被左缘裁切）, center=" + c
                                              + " left=" + left + " d=" + THINK_DOT_D
                                              + " zone=" + STATUS_ZONE_W;
                                }
                            }
                        });

                        // ⑦ 对比度：五状态 文字色@fillBlank 逐对 assertContrast（双主题矩阵）
                        runGroup(failures, "⑦ 对比度矩阵", new Runnable() {
                            public void run() {
                                String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                                try {
                                    for (String tn : new String[]{"element-light", "element-dark"}) {
                                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                                        AstModelStatus m7 = new AstModelStatus();
                                        Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                                        // IDLE/THINKING/STREAMING：文字 textRegular@fillBlank
                                        assertContrast(t.getTextRegular(), t.getFillBlank(),
                                                "AstModelStatus 文案 (" + tn + ", IDLE/THINKING/STREAMING)");
                                        // DONE：深化 success（实际绘制色对）
                                        assertContrast(m7.successText(), t.getFillBlank(),
                                                "AstModelStatus DONE 文案 (" + tn + ")");
                                        // ERROR：dangerText（实际绘制色对）
                                        assertContrast(t.getDangerText(), t.getFillBlank(),
                                                "AstModelStatus ERROR 文案 (" + tn + ")");
                                        // Wave3 ⑥ N14：THINKING/STREAMING 状态点 ≥3:1（1.4.11）
                                        assertContrast(m7.activeDotInk(), t.getFillBlank(),
                                                "AstModelStatus 活动状态点 (" + tn + ", 1.4.11)", 3.0f);
                                    }
                                } finally {
                                    if (!saved.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                                        org.swelement.core.theme.ThemeManager.setCurrent(saved);
                                    }
                                }
                                assert saved.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                                        : "⑦ 对比度矩阵后主题现场应恢复";
                            }
                        });

                        // ⑧ 动画禁用：THINKING 静态代表帧 paint 不炸；计时照走（finally 恢复）
                        runGroup(failures, "⑧ 动画禁用", new Runnable() {
                            public void run() {
                                boolean prev = Animator.isAnimationsEnabled();
                                try {
                                    Animator.setAnimationsEnabled(false);
                                    AstModelStatus dis = new AstModelStatus();
                                    dis.setState(State.THINKING);
                                    assert !dis.bounceLoop.isRunning()
                                            : "⑧ 禁用下弹跳通道不得起跑";
                                    Dimension ps = dis.getPreferredSize();
                                    renderOffscreen(dis, 400, ps.height);   // 静态代表帧不炸
                                    dis.setState(State.STREAMING);
                                    assert dis.clockTimer.isRunning()
                                            : "⑧ 动画禁用下 STREAMING 计时应照走";
                                    dis.updateTokens(30);
                                    renderOffscreen(dis, 400, ps.height);
                                    dis.setState(State.DONE);   // 收口：停计时器（防 AWT 常驻）
                                } finally {
                                    Animator.setAnimationsEnabled(prev);
                                }
                            }
                        });

                        // ⑨ i18n：AstMessages.get("model.status.thinking") 非 key 原样回显（三包键齐）
                        runGroup(failures, "⑨ i18n 两处", new Runnable() {
                            public void run() {
                                String[] keys = {
                                        "model.status.idle", "model.status.thinking", "model.status.streaming",
                                        "model.status.done", "model.status.error",
                                        "model.status.thought", "model.status.stats",
                                        "model.status.cancelled",
                                };
                                for (String k : keys) {
                                    String v = AstMessages.get(k);
                                    assert !k.equals(v) : "⑨ " + k + " 不得 key 原样回显";
                                    assert !v.isEmpty() : "⑨ " + k + " 不得为空串";
                                }
                                // en 包抽查（finally 恢复现场语言）
                                AstMessages.setLocale(Locale.ENGLISH);
                                assert "Streaming".equals(AstMessages.get("model.status.streaming"))
                                        : "⑨ en 包 streaming 应 Streaming, got " + AstMessages.get("model.status.streaming");
                            }
                        });
                        // ⑨ 的语言现场恢复（组外 finally——组内失败也要恢复）
                        try {
                            AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
                        } catch (Throwable ignore) {
                            // 恢复失败不吞断言组结果
                        }

                        // ⑩ removeNotify 停表：弹跳通道与计时器都停
                        runGroup(failures, "⑩ removeNotify 停表", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;
                                final AstModelStatus m10 = new AstModelStatus();
                                m10.setState(State.THINKING);
                                assert m10.bounceLoop.isRunning() : "⑩ 前提：THINKING 弹跳通道运行";
                                JFrame f = new JFrame("AstModelStatus selfCheck");
                                f.getContentPane().setLayout(null);
                                f.setSize(480, 120);
                                f.getContentPane().add(m10);
                                f.setVisible(true);
                                f.getContentPane().remove(m10);   // 触发 removeNotify
                                assert !m10.bounceLoop.isRunning() : "⑩ removeNotify 应停弹跳通道";
                                m10.setState(State.STREAMING);
                                assert m10.clockTimer.isRunning() : "⑩ 重挂窗口外 STREAMING 计时照走（未出层）";
                                f.getContentPane().add(m10);
                                f.getContentPane().remove(m10);   // 再出层：计时器停
                                assert !m10.clockTimer.isRunning() : "⑩ removeNotify 应停计时器";
                                m10.setState(State.DONE);
                                f.dispose();
                            }
                        });

                        // ⑪ dispose 终态门（B1/B3 教训）：dispose 后重挂/复调不得复活通道
                        runGroup(failures, "⑪ dispose 终态门", new Runnable() {
                            public void run() {
                                if (!Animator.isAnimationsEnabled()) return;
                                AstModelStatus m11 = new AstModelStatus();
                                m11.setState(State.THINKING);
                                assert m11.bounceLoop.isRunning() : "⑪ 前提：弹跳通道运行";
                                m11.dispose();
                                assert m11.isDisposed() : "⑪ 前提：已 dispose";
                                assert !m11.bounceLoop.isRunning() : "⑪ dispose 应停弹跳通道";
                                m11.addNotify();   // 重挂：终态门拦截，不得复活
                                assert !m11.bounceLoop.isRunning() : "⑪ dispose 后重挂不得复活弹跳通道";
                                m11.setState(State.STREAMING);   // 复调：同样不得复活
                                assert !m11.clockTimer.isRunning() : "⑪ dispose 后 setState 不得复活计时器";
                                assert m11.getState() == State.STREAMING
                                        : "⑪ dispose 后状态语义照常（资源收口而非对象失效）";
                            }
                        });

                        // ⑫ 跨线程分路：非 EDT setState/updateTokens 落 EDT 生效
                        runGroup(failures, "⑫ 跨线程分路", new Runnable() {
                            public void run() {
                                final AstModelStatus m12 = new AstModelStatus();
                                final boolean[] threwOffEdt = {false};
                                Thread bg = new Thread(new Runnable() {
                                    public void run() {
                                        // m2 回归：非 EDT 线程 null 在投递前即抛（fail-fast，不等 EDT）
                                        threwOffEdt[0] = false;
                                        try { m12.setState(null); }
                                        catch (IllegalArgumentException e) { threwOffEdt[0] = true; }
                                        m12.setState(State.STREAMING);
                                        m12.updateTokens(77);
                                    }
                                });
                                bg.start();
                                try { bg.join(5000); } catch (InterruptedException e) {
                                    throw new RuntimeException("⑫ 后台线程 join 被中断", e);
                                }
                                assert !bg.isAlive() : "⑫ 后台线程应已结束";
                                assert threwOffEdt[0]
                                        : "m2 非 EDT setState(null) 应投递前即 IAE（fail-fast）";
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return m12.getState() == State.STREAMING && m12.getTokenCount() == 77;
                                    }
                                }, 3000, "⑫ 跨线程 setState/updateTokens 落 EDT 生效");
                                m12.setState(State.DONE);   // 收口：停计时器（防 AWT 常驻）
                            }
                        });

                        // ⑬ dark 主题回归：五状态离屏 paint 不炸 + 文案对 AA（finally 恢复）
                        runGroup(failures, "⑬ dark 回归", new Runnable() {
                            public void run() {
                                String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                                try {
                                    org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                                    AstModelStatus m13 = new AstModelStatus();
                                    for (State s : State.values()) {
                                        m13.setState(s);
                                        if (s == State.STREAMING) m13.updateTokens(9);
                                        Dimension ps = m13.getPreferredSize();
                                        BufferedImage img = renderOffscreen(m13, 400, ps.height);
                                        int ink = 0;
                                        for (int y = 0; y < img.getHeight(); y++)
                                            for (int x = 0; x < img.getWidth(); x++)
                                                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) ink++;
                                        assert ink > 20 : "⑬ dark " + s + " 行应有墨迹, ink=" + ink;
                                    }
                                } finally {
                                    if (!saved.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())) {
                                        org.swelement.core.theme.ThemeManager.setCurrent(saved);
                                    }
                                }
                                assert saved.equals(org.swelement.core.theme.ThemeManager.getCurrent().getName())
                                        : "⑬ dark 回归后主题现场应恢复";
                            }
                        });
                        // ⑭ W15-T4：CANCELLED 态 + setState(State,String) 错误文案重载 +
                        // setErrorMessage(String)（仅 ERROR 态渲染；IDLE 全复位清除——写死规则）
                        runGroup(failures, "⑭ W15-T4 CANCELLED+错误文案", new Runnable() {
                            public void run() {
                                AstModelStatus m14 = new AstModelStatus();
                                m14.setState(State.ERROR, "网络超时");
                                assert m14.getState() == State.ERROR : "⑭ 两参重载应落 ERROR 态";
                                assert "网络超时".equals(m14.getErrorMessage())
                                        : "⑭ 错误文案应读回, got " + m14.getErrorMessage();
                                assert "网络超时".equals(m14.lineText())
                                        : "⑭ 自定义错误文案应渲染, got " + m14.lineText();
                                m14.setErrorMessage(null);
                                assert m14.getErrorMessage() == null : "⑭ setErrorMessage(null) 应清除";
                                assert AstMessages.get("model.status.error").equals(m14.lineText())
                                        : "⑭ 清除后应回落 i18n 默认错误文案, got " + m14.lineText();
                                // 同态重设（setState 窄口幂等 no-op）下两参重载仍应更新文案
                                m14.setState(State.ERROR, "再错");
                                assert "再错".equals(m14.lineText())
                                        : "⑭ 同态两参重载应更新文案, got " + m14.lineText();
                                m14.setState(State.ERROR, null);
                                assert m14.getErrorMessage() == null
                                        && AstMessages.get("model.status.error").equals(m14.lineText())
                                        : "⑭ setState(State,null) 应清除文案";
                                // CANCELLED：读回 + 停通道 + i18n 文案
                                m14.setState(State.CANCELLED);
                                assert m14.getState() == State.CANCELLED : "⑭ CANCELLED 应可读回";
                                assert !m14.clockTimer.isRunning() : "⑭ CANCELLED 应停 STREAMING 计时器";
                                assert !m14.bounceLoop.isRunning() : "⑭ CANCELLED 应停弹跳通道";
                                assert AstMessages.get("model.status.cancelled").equals(m14.lineText())
                                        : "⑭ CANCELLED 文案应取 i18n, got " + m14.lineText();
                                // 文案存续规则（javadoc 写死）：非 IDLE 迁移不清除；IDLE 全复位清除
                                m14.setState(State.ERROR, "custom");
                                m14.setState(State.DONE);
                                assert "custom".equals(m14.getErrorMessage())
                                        : "⑭ 非 IDLE 迁移不应清除错误文案（写死规则）";
                                m14.setState(State.IDLE);
                                assert m14.getErrorMessage() == null : "⑭ IDLE 全复位应清除错误文案";
                                // 离屏渲染：自定义错误文案与 CANCELLED 不炸且有墨
                                m14.setState(State.ERROR, "自定义错误消息");
                                BufferedImage em = renderOffscreen(m14, 400, m14.getPreferredSize().height);
                                assert inkCount(em) > 20 : "⑭ 自定义错误文案应有墨迹, ink=" + inkCount(em);
                                m14.setState(State.CANCELLED);
                                BufferedImage cm = renderOffscreen(m14, 400, m14.getPreferredSize().height);
                                assert inkCount(cm) > 20 : "⑭ CANCELLED 渲染应有墨迹, ink=" + inkCount(cm);
                                m14.setState(State.IDLE);   // 收口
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
        assert failures.isEmpty() : "AstModelStatus selfCheck 失败组:\n  " + join(failures);
        System.out.println("AstModelStatus self-check OK");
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
        new AstModelStatus().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：状态栏。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.STATUS_BAR;
    }
}
