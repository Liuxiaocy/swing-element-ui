package org.swelement.composite;

import org.swelement.core.AstLog;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstContainerComponent;
import org.swelement.ui.AstCard;
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstSkeleton;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.text.FieldPosition;
import java.text.Format;
import java.text.ParsePosition;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 指标墙（组合层，场景后缀 <b>Board</b>）：{@link KpiCardSpec} 声明的 KPI 指标卡
 * N 列栅格墙——仪表盘「一行 N 张指标卡」场景的一行级收敛。内部 = 无头 {@link AstCard}
 * × N（{@link AstGrid} 定宽列栅格）+ 每卡一颗 {@link AstStatistic}；数值滚动动画、
 * sparkline 直接复用 Statistic 既有能力（读源裁定：{@code setValue} 400ms 滚动与
 * {@code attachSparkline} 均已存在，无缺口）。
 *
 * <p><b>用法</b>：
 * <pre>
 *   AstKpiBoard board = new AstKpiBoard(4);   // 4 列（1..6，越界 IAE 附值）
 *   board.addKpi(new KpiCardSpec("今日产量").value(12800).unit("件")
 *                   .trend(90, 100, 120, 118, 132).delta(12.5)
 *                   .onClick(() -&gt; openDetail("产量")))
 *          .addKpi(new KpiCardSpec("良率").value(99.2).unit("%").delta(-0.4))
 *          .addKpi(new KpiCardSpec("稼动率").valueText("87%").delta(3.1));
 *   // 看板刷新：整组替换（清旧卡重建，旧卡监听随卡对象一并丢弃，无泄漏）
 *   board.setKpis(java.util.Arrays.asList(specA, specB, specC));
 * </pre></p>
 *
 * <p><b>读源裁定（批二 spec §AstKpiBoard 兑现口径）</b>：</p>
 * <ul>
 *   <li><b>delta 徽标</b>：{@link AstStatistic#setDelta} 既有，但其色取
 *       {@code getSuccess()}/{@code getDanger()} 原值 token——element-light 下
 *       #67C23A/#F56C6C 对卡底 overlaySurface(#FFFFFF) 对比度仅约 2.0:1/3.1:1，
 *       不满足本库最高优先级规范 WCAG 2.1 AA（≥4.5:1）。故 KpiBoard 不走
 *       Statistic 角标，卡内自绘 delta 徽标行：色向仍走 token 系——
 *       {@code ElementTheme.ensureContrast(getSuccess()/getDanger(), overlaySurface, 4.5f)}
 *       派生（与 {@link Theme#getDangerText()} 同一策略；dark 主题原值达标时原样返回），
 *       ▲/▼ 手绘三角 + {@code %.1f%%} 百分数，对比度断言入绘制路径。</li>
 *   <li><b>onClick</b>：AstCard 无头部点击区 API（headerActions 仅摆按钮）——采用
 *       卡片级鼠标监听（整卡可点 + 手型光标可供性），无 onClick 的卡保持默认光标。</li>
 *   <li><b>等高</b>：AstGrid 行内布局取各子项 preferred 高（顶对齐不拉伸），本件装配后
 *       统一记录行内最大自然高（全墙取 max，跨行也等高——看板视觉惯例），布局时各卡
 *       高度取该统一值。</li>
 *   <li><b>空态</b>：0 卡占 {@link AstEmpty}，描述复用既有通用键 {@code empty.default}
 *       （「暂无数据」/「No data」），不新增 i18n 键；本件无自有文案。</li>
 *   <li><b>数值动画</b>：value() 走 Statistic 既有 400ms 数值滚动（0→目标值起步）；
 *       {@code Animator.setAnimationsEnabled(false)} 时立即落终值（Statistic 既有契约）。
 *       valueText 为静态直显，不参与滚动。</li>
 * </ul>
 *
 * <p><b>V2 实时通道（批五 V2-2）</b>：{@link #setLiveSource(KpiValueSupplier, int)} 接入
 * {@link KpiValueSupplier} 周期取值——javax.swing.Timer 按 intervalMs（≥100，IAE 附值）在
 * EDT 上对每张<b>有标题</b>的卡 {@code currentValue(title) → statistic.setValue}（既有 400ms
 * 滚动通道自动）；{@code setLiveSource(null, 0)} / 组件 removeNotify 停表，重挂 addNotify
 * 恢复（AstIcon 自旋生命周期先例）；valueText 卡经 Format 直显不受实时值影响（数值卡通道）。</p>
 *
 * <p><b>W7 单卡增量（批次 B 实时数据流）</b>：{@link #updateKpi(String, double)} 按 title
 * 单卡推送新值（拉模式实时通道的推模式补充）——走 Statistic 既有 count 滚动、从当前显示值
 * 起步，他卡不受牵连，未命中 title 静默 no-op。</p>
 *
 * <p><b>V1 边界（留档）</b>：无 loader 通道（内存整组 setKpis + 实时通道已覆盖刷新场景）；
 * setKpis 重建即新组件，不重放旧卡动画（spec 列为可选参数，批三评估）；同一 spec
 * 重复 addKpi 会装配等价副本（spec 无身份语义）。</p>
 *
 * <p><b>W17-T4 增补</b>：单卡增量移除 {@link #removeKpi(String)}（复用 {@link #updateKpi}
 * 的 title 定位通道——首个命中移除，未命中静默 no-op）与统一加载态
 * {@link #setLoading(boolean)}（AstRecordList/AstSectionCard 先例形态：骨架卡替代
 * 栅格/空态铺满，动画仅加载期间运行；本件无 loader 通道，为纯手动开关）。</p>
 */
public class AstKpiBoard extends AstContainerComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstKpiBoard.class);

    /** 列数上限（clamp 1..6：超出看板可读性的密度上限）。 */
    public static final int MAX_COLUMNS = 6;

    /** 指标卡栅格（定宽列）。 */
    private final AstGrid grid;
    /** 空态占位（0 卡时可见；描述走 empty.default）。 */
    private final AstEmpty empty;
    /** 按装配序的卡片（与 specs 一一对应）。 */
    private final List<KpiCard> cards = new ArrayList<KpiCard>();
    /** 按装配序的规格快照。 */
    private final List<KpiCardSpec> specs = new ArrayList<KpiCardSpec>();
    /** 加载态骨架（LIST 型 3 行；静态默认，动画仅加载期间运行——零空闲时钟）。 */
    private final AstSkeleton loadingSkeleton = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
    /** 加载态宿主（顶对齐骨架卡；加载态替代栅格/空态铺满——W17-T4 统一模式）。 */
    private final JPanel loadingWrap;
    /** 加载态。 */
    private boolean loading;

    /**
     * 创建指标墙。
     *
     * @param columns 列数（1..6，越界抛 IAE 附实际值）
     */
    public AstKpiBoard(int columns) {
        if (columns < 1 || columns > MAX_COLUMNS) {
            throw failConstruction("columns " + columns + " 超出区间 1.." + MAX_COLUMNS);
        }
        this.grid = new AstGrid(columns);
        this.empty = new AstEmpty();   // 默认描述 = empty.default
        JPanel lw = new JPanel(new BorderLayout());
        lw.setOpaque(false);
        lw.add(loadingSkeleton, BorderLayout.NORTH);   // 顶对齐：骨架高度不拉伸（SectionCard 同款）
        this.loadingWrap = lw;
        setLayout(null);               // 手动布局（grid / empty / loadingWrap 铺满切换）
        add(grid);
        add(empty);
        add(lw);
        lw.setVisible(false);
        rebuild();                     // 初态 = 0 卡空态（empty 占位、grid 隐藏）
    }

    /**
     * 追加一张指标卡（整墙重建后生效；KPI 墙 N 小，重建成本可忽略）。
     *
     * @param spec 卡片规格（非 null）
     * @return this（链式）
     * @throws IllegalArgumentException spec 为 null
     */
    public AstKpiBoard addKpi(KpiCardSpec spec) {
        if (spec == null) throw new IllegalArgumentException("spec must not be null");
        specs.add(spec);
        rebuild();
        return this;
    }

    /**
     * 整组替换（看板刷新场景）：清空旧卡与规格，按新列表重建。旧卡连同其
     * 监听器/动画状态随卡对象一并丢弃（AstCard 无状态可直接移除），空列表清空回空态。
     *
     * @param list 新规格列表（非 null；元素非 null；空列表 = 清空）
     * @throws IllegalArgumentException list 为 null 或含 null 元素
     */
    public void setKpis(List<KpiCardSpec> list) {
        if (list == null) throw new IllegalArgumentException("list must not be null");
        for (KpiCardSpec s : list) {
            if (s == null) throw new IllegalArgumentException("list 含 null 元素");
        }
        specs.clear();
        specs.addAll(list);
        rebuild();
    }

    /** 当前卡片数（装配序规格数）。 */
    public int getKpiCount() { return specs.size(); }

    /**
     * 当前卡片规格快照（W11 getters；装配序）。防御性副本——外部修改返回列表不影响内部装配。
     *
     * @return 规格列表快照（非 null；与 {@link #getKpiCount} 同源）
     */
    public List<KpiCardSpec> getKpis() { return new ArrayList<KpiCardSpec>(specs); }

    /**
     * 单卡增量更新（W7 批次 B·实时数据流）：按 title 定位卡（specs/cards 装配序平行，
     * 首个命中），调卡片既有 {@link AstStatistic#setValue}——count 滚动通道从<b>当前显示
     * 值</b>起步（AstStatistic 既有语义：tweenFromValue=displayed，非 0 起步），他卡不受
     * 牵连；未命中 title（含 null）静默 no-op。valueText 卡显示不受影响（FixedTextFormat
     * 直显，与 {@link #tickLive} 实时通道同口径——数值卡专用）。
     *
     * @param title 卡片标题（{@link KpiCardSpec} 构造标题；未命中 no-op）
     * @param v     新目标值（走既有 400ms 数值滚动；禁动画立即落终值）
     */
    public void updateKpi(String title, double v) {
        if (title == null) return;
        for (int i = 0; i < cards.size() && i < specs.size(); i++) {
            if (title.equals(specs.get(i).title)) {
                cards.get(i).statistic.setValue(v);
                return;
            }
        }
    }

    /**
     * 单卡增量移除（W17-T4，{@link #setKpis} 全量替换外）：复用 {@link #updateKpi} 的
     * title 定位通道——specs/cards 装配序平行、<b>首个命中</b>移除（重复 title 时移除
     * 装配序首个），整墙重建生效（addKpi 同款口径，KPI 墙 N 小重建成本可忽略；被移除卡
     * 连同其监听/动画状态随卡对象一并丢弃）。<b>未命中 title（含 null）静默 no-op</b>
     * （updateKpi 未命中同口径，写死语义）。实时通道不受影响（tick 按当前 cards 列表）。
     *
     * @param title 卡片标题（{@link KpiCardSpec} 构造标题；未命中 no-op）
     */
    public void removeKpi(String title) {
        if (title == null) return;
        for (int i = 0; i < specs.size(); i++) {
            if (title.equals(specs.get(i).title)) {
                specs.remove(i);
                rebuild();
                return;
            }
        }
    }

    // ==================== 加载态（W17-T4 统一模式） ====================

    /**
     * 加载态开关（统一模式，AstRecordList :546 / AstSectionCard :400 先例形态）：骨架卡
     * 替代栅格/空态铺满本件——LIST 型骨架顶对齐，动画仅加载期间运行（零空闲时钟）；
     * 幂等（同态重复设置不动作）。加载卡为无文字纯骨架——AA 文字对不适用（块色经
     * {@link AstSkeleton} 自身自检）。本件无 loader 通道（内存整组 setKpis + 实时通道），
     * 加载态为<b>纯手动开关</b>：即设即生效、需显式 {@code setLoading(false)} 退出；
     * 与实时通道正交（加载期间取值照常，退出加载态即见新值）。退出时按卡数回落栅格
     * 或空态（与 {@link #rebuild} 同一可见性收口）。
     *
     * @param b true 进入加载态
     */
    public void setLoading(boolean b) {
        if (this.loading == b) return;
        this.loading = b;
        loadingSkeleton.setAnimated(b);       // 循环随加载卡启停（离开即零帧零时钟）
        applyZoneVisibility();
        revalidate();
        repaint();
    }

    /** @return 当前加载态 */
    public boolean isLoading() { return loading; }

    /** 三区可见性收口（rebuild / setLoading 共用）：加载卡优先，未加载按卡数回栅格/空态。 */
    private void applyZoneVisibility() {
        boolean hasCards = !cards.isEmpty();
        grid.setVisible(!loading && hasCards);
        empty.setVisible(!loading && !hasCards);
        loadingWrap.setVisible(loading);
    }

    /** 清旧卡 → 逐规格装配 → 等高统一 → 栅格/空态/加载卡可见性切换。 */
    private void rebuild() {
        grid.removeAll();
        cards.clear();
        for (KpiCardSpec spec : specs) {
            KpiCard card = buildCard(spec);
            cards.add(card);
            grid.add(card);
        }
        unifyHeights();
        applyZoneVisibility();
        revalidate();
        repaint();
    }

    // ==================== 实时通道（V2-2） ====================

    /** 实时取值接口：单卡按标题取当前值（EDT 上周期调用，实现方应快速返回、勿阻塞）。 */
    public interface KpiValueSupplier {

        /**
         * 按卡片标题取当前值。
         *
         * @param cardTitle 卡片标题（{@link KpiCardSpec} 构造标题；未设标题的卡不会被问到）
         * @return 当前值（写入该卡 Statistic，走既有 400ms 数值滚动）
         */
        double currentValue(String cardTitle);
    }

    /** 实时周期下限（ms）：低于本值的间隔抛 IAE 附实际值（防高频空转打满 EDT）。 */
    public static final int MIN_LIVE_INTERVAL_MS = 100;

    /** 实时取值源（null = 未开启；语义意图标记——removeNotify 停表后 addNotify 据此恢复）。 */
    private KpiValueSupplier liveSource;

    /** 实时周期（ms）。 */
    private int liveIntervalMs;

    /** 实时周期计时器（直持 javax.swing.Timer，EDT 回调；null = 停）。 */
    private javax.swing.Timer liveTimer;

    /**
     * 实时通道（V2-2）：{@code javax.swing.Timer} 按 {@code intervalMs} 周期在 EDT 上对
     * 每张<b>有标题</b>的卡调 {@code s.currentValue(title)} → 定位卡（title→卡映射，装配序）
     * → {@code statistic.setValue}（既有 400ms 数值滚动通道自动；禁动画立即落终值）。
     * 未设标题（null）的卡不参与取值；supplier 只会被问到板上真实卡标题——未知标题的值
     * 无落点、安全忽略。{@code setKpis/addKpi} 重建后周期照常打新卡（tick 按当前 cards 列表）。
     *
     * <p><b>停表三路</b>（周期任务自熄规范，CONTRIBUTING 条款）：① {@code setLiveSource(null, 0)}
     * 显式停（interval 随 s==null 忽略）；② 组件 {@code removeNotify} 停（AstIcon 自旋生命
     * 周期先例——直持 Timer 不经 AnimationManager，基类 stopAll 管不到）；③ 重挂
     * {@code addNotify} 按语义意图恢复（liveSource 仍在则重启，等价周期）。
     * valueText 卡经 Format 直显，实时值不改变其显示（数值卡专用通道）。</p>
     *
     * @param s          取值源；null = 停表（此时 intervalMs 忽略）
     * @param intervalMs 周期（ms，≥ {@link #MIN_LIVE_INTERVAL_MS}）
     * @return this（链式）
     * @throws IllegalArgumentException s 非 null 且 intervalMs &lt; 100（附实际值）
     */
    public AstKpiBoard setLiveSource(KpiValueSupplier s, int intervalMs) {
        if (s == null) {                       // 停表路：s==null 时 interval 忽略（不校验）
            liveSource = null;
            stopLiveTimer();
            return this;
        }
        if (intervalMs < MIN_LIVE_INTERVAL_MS) {
            throw new IllegalArgumentException(
                    "intervalMs " + intervalMs + " < " + MIN_LIVE_INTERVAL_MS + "（实时周期下限）");
        }
        liveSource = s;
        liveIntervalMs = intervalMs;
        restartLiveTimer();
        return this;
    }

    /** （重）启实时计时器：先停旧表再建新表（换源/换周期同一路径）。 */
    private void restartLiveTimer() {
        stopLiveTimer();
        if (liveSource == null) return;
        liveTimer = new javax.swing.Timer(liveIntervalMs, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!isShowing()) return;   // 批 C 修复：隐藏页不空转（Animator.showingGate 同口径）
                tickLive();
            }
        });
        liveTimer.start();
    }

    /** 停表并清计时器引用（null = 停的哨兵）。 */
    private void stopLiveTimer() {
        if (liveTimer != null) {
            liveTimer.stop();
            liveTimer = null;
        }
    }

    /** 周期落点：对每张<b>有标题</b>的卡取值 → statistic.setValue（滚动通道自动）。
     *  未设标题（null）卡跳过；supplier 只被问到真实卡标题（未知标题返回值无落点、安全忽略）；
     *  setKpis/addKpi 重建后按当前 cards 列表打新卡。取值异常不灭表（下一周期重试），
     *  异常走 AstLog 留痕（AstFormDialog 回调保窗同策略）。 */
    private void tickLive() {
        KpiValueSupplier s = liveSource;
        if (s == null) return;
        for (int i = 0; i < cards.size() && i < specs.size(); i++) {
            String title = specs.get(i).title;
            if (title == null) continue;
            try {
                cards.get(i).statistic.setValue(s.currentValue(title));
            } catch (RuntimeException ex) {
                LOG.warn("live tick failed for '" + title + "': " + ex);
            }
        }
    }

    /** 移出显示层级停表（AstIcon 自旋生命周期先例：直持 Timer 不经 AnimationManager，
     *  基类 removeNotify 的 anim.stopAll 管不到；语义意图 liveSource 保留，重挂恢复）。 */
    @Override
    public void removeNotify() {
        super.removeNotify();   // 先 super（库内纪律，AstAbstractComponent.removeNotify 同序）
        stopLiveTimer();
    }

    /** 重挂显示层级恢复周期：liveSource 仍在且表未走（liveTimer==null）则重启（等价周期）。 */
    @Override
    public void addNotify() {
        super.addNotify();
        if (liveSource != null && liveTimer == null) restartLiveTimer();
    }

    /**
     * 按规格装配一张无头指标卡：AstStatistic（label=title、value/valueText/unit、
     * trend→attachSparkline）+ 可选 DeltaBadge 行 + 可选整卡点击。
     */
    private KpiCard buildCard(KpiCardSpec spec) {
        KpiCard card = new KpiCard();
        AstStatistic st = new AstStatistic(spec.title == null ? "" : spec.title, 0d);
        card.statistic = st;   // V2-2：实时通道直接落点（免树内 BFS）
        if (spec.valueText != null) {
            // 文本模式：固定串直显（unit 存在则拼后缀），displayed 恒 0 无碍
            StringBuilder text = new StringBuilder(spec.valueText);
            if (spec.unit != null) text.append(' ').append(spec.unit);
            st.setFormat(new FixedTextFormat(text.toString()));
        } else {
            // 数值模式：走 Statistic 既有 400ms 数值滚动（0→目标起步；禁动画立即终值）
            st.setValue(spec.value == null ? 0d : spec.value);
            if (spec.unit != null) st.setFormat(new UnitFormat(spec.unit));
        }
        st.setAlignmentX(LEFT_ALIGNMENT);
        if (spec.trend != null && spec.trend.length > 0) {
            st.attachSparkline(new AstSparkline(spec.trend.clone()));
        }
        if (spec.delta != null && spec.delta != 0d) {
            card.setContent(st, new DeltaBadge(spec.delta));
        } else {
            card.setContent(st);
        }
        if (spec.onClick != null) {
            card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            final Runnable r = spec.onClick;
            card.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { r.run(); }
            });
        }
        return card;
    }

    /** 全墙统一高：各行自然 preferred 高取 max 写入各卡（AstGrid 布局取 preferred 高，等高落位）。 */
    private void unifyHeights() {
        int max = 0;
        for (KpiCard c : cards) max = Math.max(max, c.naturalPrefHeight());
        for (KpiCard c : cards) c.setUniformHeight(max);
    }

    /** 主题切换：字体/间距变化改变自然高，等高需随主题重算。 */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        unifyHeights();
        revalidate(); repaint();   // 批二十一复审
    }

    /** 手动布局：可见子件（栅格或空态）铺满本件；栅格内卡片随 AstGrid 落位后再摆卡内内容。 */
    @Override
    public void doLayout() {
        super.doLayout();
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (grid.isVisible()) {
            grid.setBounds(0, 0, w, h);
            grid.doLayout();
            for (KpiCard c : cards) c.doLayout();   // null-layout 卡的手动内容落位
        }
        if (empty.isVisible()) {
            empty.setBounds(0, 0, w, h);
            empty.doLayout();
        }
        if (loadingWrap.isVisible()) {
            loadingWrap.setBounds(0, 0, w, h);
            loadingWrap.doLayout();
        }
    }

    /**
     * 首选尺寸 = 可见子件首选（加载态骨架卡 / 栅格路径已含等高卡 / 空态路径 = Empty 首选）。
     * <p><b>加载态尺寸一致</b>（2026-11-30 用户裁定 D6）：原 {@code loading} 分支返回骨架卡首选
     * （~280×228 vs 栅格 ~1008×330）——加载进出时布局塌缩再弹回。现加载态首选也走
     * {@code grid/empty}（骨架卡在 {@code doLayout} 中铺满，几何一致）。</p>
     */
    @Override
    public Dimension getPreferredSize() {
        return cards.isEmpty() ? empty.getPreferredSize() : grid.getPreferredSize();
    }

    /**
     * 最小尺寸 = 首选尺寸：KPI 墙内容（等高卡栅格或空态）不可压缩，小于自然尺寸时由外层布局兜底。
     *
     * @return 与 {@link #getPreferredSize()} 相同
     */
    @Override
    public Dimension getMinimumSize() { return getPreferredSize(); }

    // ==================== KPI 卡规格（链式） ====================

    /**
     * KPI 指标卡规格：title + 链式 value/valueText（二选一，后设覆盖）、unit、trend、
     * delta、onClick。规格在 {@link #addKpi}/{@link #setKpis} 装配时快照读取，
     * 装配后改规格不回灌既有卡。
     */
    public static final class KpiCardSpec {
        private final String title;
        private Double value;
        private String valueText;
        private String unit;
        private double[] trend;
        private Double delta;
        private Runnable onClick;

        /**
         * 创建指标卡规格。
         *
         * @param title 卡片标题（null 视为无标题：卡内不绘制标签行）
         */
        public KpiCardSpec(String title) { this.title = title; }

        /** 数值模式：滚动动画落值（既有 400ms；禁动画时立即终值）。后设覆盖 valueText。 */
        public KpiCardSpec value(double v) {
            this.value = v;
            this.valueText = null;
            return this;
        }

        /** 自定义串模式：静态直显（如 "99.2%"、"—"）。后设覆盖 value（不参与滚动）。null 抛 IAE。 */
        public KpiCardSpec valueText(String s) {
            if (s == null) throw new IllegalArgumentException("valueText must not be null");
            this.valueText = s;
            return this;
        }

        /** 单位后缀（数值模式数字后拼「 值」；文本模式串后拼「 值」）。null 清除。 */
        public KpiCardSpec unit(String u) { this.unit = u; return this; }

        /** 趋势迷你图（复用 {@link AstStatistic#attachSparkline}）。null/空数组清除。 */
        public KpiCardSpec trend(double... points) { this.trend = points; return this; }

        /** 环比角标（%）：正=▲ success 系、负=▼ danger 系（AA 派生色，见类 javadoc）；0 不显示。 */
        public KpiCardSpec delta(double pct) { this.delta = pct; return this; }

        /** 卡片点击回调（null 清除；存在时整卡手型光标）。 */
        public KpiCardSpec onClick(Runnable r) { this.onClick = r; return this; }
    }

    // ==================== 等高无头卡 ====================

    /**
     * 无头指标卡：preferred 高取「自然高与全墙统一高」较大者——AstGrid 布局按
     * preferred 高落位，由此达成行内（及跨行）等高；宽保持自然。
     */
    private static final class KpiCard extends AstCard {
        private int uniformH;
        /** 卡内指标（V2-2 实时通道 tick 落点；buildCard 装配时写入，替代树内 BFS 检索）。 */
        AstStatistic statistic;

        KpiCard() { super("", true, Shadow.NEVER); }

        /** 内容堆叠容器（多参 setContent 的 BoxLayout 面板）随卡手动布局：
         *  AstCard.doLayout 只摆到 content 一层，堆叠内部需递归（null-layout 手动
         *  布局路径下无 validate 链，板 doLayout 逐层驱动）。 */
        @Override
        public void doLayout() {
            super.doLayout();
            JComponent content = getContentContainer();
            if (content != null) content.doLayout();
        }

        /** 自然首选高（未放大，等高统一的基准）。 */
        int naturalPrefHeight() { return super.getPreferredSize().height; }

        /** 写入全墙统一高（仅放大不缩小）。 */
        void setUniformHeight(int h) { this.uniformH = h; }

        /**
         * 首选尺寸：自然首选与全墙统一高取大者（仅放大不缩小；AstGrid 按 preferred 高落位，
         * 行内/跨行等高由此达成，宽保持自然）。
         *
         * @return 可能已抬高至 uniformH 的首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (uniformH > 0 && d.height < uniformH) d.height = uniformH;
            return d;
        }
    }

    // ==================== delta 徽标（AA 派生色自绘） ====================

    /** 徽标三角边长（px）。 */
    private static final int TRI = 8;

    /**
     * 环比徽标行：▲/▼ 手绘三角 + {@code %.1f%%}。色向走 token 系——
     * {@code ensureContrast(getSuccess()/getDanger(), overlaySurface, 4.5f)} 派生
     * （正=getSuccess 系、负=getDanger 系；dark 主题原值达标时即原值），
     * 对比度断言入绘制路径（-ea 下每次绘制校验）。
     */
    private static final class DeltaBadge extends org.swelement.framework.AstDisplayComponent {
        private final double pct;

        DeltaBadge(double pct) {
            this.pct = pct;
            setAlignmentX(LEFT_ALIGNMENT);
        }

        /** 私有装配件：不独立自检（板级 selfCheck 覆盖像素/对比度断言）。 */
        @Override
        protected void selfCheck() {
        // ---- 加载态首选尺寸 = 内容态（2026-11-30 用户裁定 D6：防布局跳动）----
        {
            AstKpiBoard b = new AstKpiBoard(2);
            b.addKpi(new KpiCardSpec("A").value(100d));
            b.addKpi(new KpiCardSpec("B").value(200d));
            Dimension contentPref = b.getPreferredSize();
            b.setLoading(true);
            Dimension loadingPref = b.getPreferredSize();
            assert loadingPref.width == contentPref.width && loadingPref.height == contentPref.height
                    : "D6 加载态首选应 = 内容态首选: loading=" + loadingPref + " content=" + contentPref;
            b.setLoading(false);
        }
 }

        /** AA 派生墨色（对真实卡底 overlaySurface）。 */
        Color ink() {
            Theme t = ThemeManager.getCurrent();
            Color token = pct > 0 ? t.getSuccess() : t.getDanger();
            return ElementTheme.ensureContrast(token, t.getOverlaySurface(), 4.5f);
        }

        private String text() {
            return String.format(Locale.CHINA, "%.1f%%", Math.abs(pct));
        }

        /**
         * 首选尺寸：三角宽 + XS 间隙 + 文字宽（fontSmall 度量 {@code %.1f%%}），高 = 字体行高。
         *
         * @return 徽标行首选尺寸
         */
        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(ThemeManager.getCurrent().getFontSmall());
            return new Dimension(
                    TRI + ThemeManager.getCurrent().getSpaceXs() + fm.stringWidth(text()),
                    fm.getHeight());
        }

        /**
         * 最小 = 首选（自绘徽标行不可压缩）。
         *
         * @return getPreferredSize()
         */
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        /**
         * 自绘徽标：AA 派生墨色（对卡底 overlaySurface，正负色向 success/danger 系）画
         * ▲/▼ 手绘三角（垂直居中于文字行）+ {@code %.1f%%} 文字（CHINA locale）；
         * -ea 下断言对比度。
         *
         * @param g 目标画笔
         */
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = createGraphics(g);
            try {
                Theme t = ThemeManager.getCurrent();
                Color c = ink();
                assertContrast(c, t.getOverlaySurface(), "AstKpiBoard.delta", 4.5f);
                g2.setColor(c);
                Font f = t.getFontSmall();
                g2.setFont(f);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                FontMetrics fm = g2.getFontMetrics(f);
                boolean up = pct > 0;
                // 三角垂直居中于文字行
                int cy = getHeight() / 2;
                Path2D tri = new Path2D.Float();
                if (up) {
                    tri.moveTo(0, cy + TRI / 2d);
                    tri.lineTo(TRI, cy + TRI / 2d);
                    tri.lineTo(TRI / 2d, cy - TRI / 2d);
                } else {
                    tri.moveTo(0, cy - TRI / 2d);
                    tri.lineTo(TRI, cy - TRI / 2d);
                    tri.lineTo(TRI / 2d, cy + TRI / 2d);
                }
                tri.closePath();
                g2.fill(tri);
                g2.drawString(text(), TRI + t.getSpaceXs(),
                        cy - fm.getHeight() / 2 + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== Format 适配（valueText / unit） ====================

    /** 固定串 Format：valueText 直显（忽略传入数值，返回构造期固定串）。 */
    private static final class FixedTextFormat extends Format {
        private final String text;

        FixedTextFormat(String text) { this.text = text; }

        /**
         * 固定串格式化：忽略传入数值，追加构造期固定文本（valueText 直显模式专用）。
         *
         * @param obj 待格式化对象（忽略）
         * @param toAppendTo 追加目标缓冲
         * @param pos 字段位置（未使用）
         * @return toAppendTo（追加固定串后返回）
         */
        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            return toAppendTo.append(text);
        }

        /**
         * 解析恒成功：整体消费 source 并返回构造期固定串（展示型回读口径）。
         *
         * @param source 源字符串
         * @param status 解析位置游标（置为全部消费）
         * @return 构造期固定串
         */
        @Override
        public Object parseObject(String source, ParsePosition status) {
            status.setIndex(source.length());
            return text;
        }
    }

    /** 单位后缀 Format：数字（库默认 CHINA 千分位）+ 空格 + 单位。 */
    private static final class UnitFormat extends Format {
        private final String unit;
        private final NumberFormat number = NumberFormat.getNumberInstance(Locale.CHINA);

        UnitFormat(String unit) { this.unit = unit; }

        /**
         * 单位后缀格式化：数字按 CHINA 千分位格式化后追加空格 + 单位。
         *
         * @param obj 待格式化的数值对象
         * @param toAppendTo 追加目标缓冲
         * @param pos 字段位置（未使用）
         * @return toAppendTo（追加结果后返回）
         */
        @Override
        public StringBuffer format(Object obj, StringBuffer toAppendTo, FieldPosition pos) {
            toAppendTo.append(number.format(obj)).append(' ').append(unit);
            return toAppendTo;
        }

        /**
         * 解析委托数字部分（单位后缀不参与回读——展示型 Format 口径）。
         *
         * @param source 源字符串
         * @param status 解析位置游标
         * @return 数字值（Number）
         */
        @Override
        public Object parseObject(String source, ParsePosition status) {
            return number.parseObject(source, status);
        }
    }

    // ==================== 自检 ====================

    /** 自检入口：列 clamp IAE/装配计数/栅格列几何与等高、valueText 直显、value 滚动落值、
     *  delta 双向色向像素探针 + AA 对比度（light/dark）、sparkline attach、onClick 回调、
     *  setKpis 替换计数与旧卡出树、空态占位与 i18n。 */
    public static void main(String[] args) {
        new AstKpiBoard(2).selfCheck();
    }

    /**
     * 自检：EDT 上跑 {@code runSelfCheck}（几何/像素探针/AA/替换计数等），异常聚拢为
     * RuntimeException 抛出；随后在主线程跑 V2-2 实时通道子检
     * {@code runLiveSourceSelfCheck}（EDT 计时器事件需主线程让路休眠）。
     */
    @Override
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        runLiveSourceSelfCheck();   // V2-2 实时通道：主线程驱动（EDT 计时器事件需主线程让路休眠）
        System.out.println("AstKpiBoard self-check OK");
    }

    /** V2-2 实时通道自检（主线程）：间隔 clamp IAE / 周期调用与卡值更新（挂可见离屏窗口——
     *  批 C isShowing 门控下隐藏宿主不取值）/ 未设标题卡忽略 / 宿主隐藏门控停跳 /
     *  null 停表计数冻结 / removeNotify 停表 + addNotify 恢复。禁动画使落值确定（⑸ 同款）。 */
    private void runLiveSourceSelfCheck() {
        final KpiValueSupplier dummy = new KpiValueSupplier() {
            public double currentValue(String cardTitle) { return 0; }
        };
        // ---- 间隔 clamp：< 100 IAE 附值；边界值 100 合法（null 收尾停表不悬挂） ----
        boolean threw = false;
        try { new AstKpiBoard(1).setLiveSource(dummy, MIN_LIVE_INTERVAL_MS - 1); }
        catch (IllegalArgumentException e) { threw = String.valueOf(e.getMessage()).contains("99"); }
        assert threw : "setLiveSource(s, 99) 应 IAE 附值 99";
        new AstKpiBoard(1).setLiveSource(dummy, MIN_LIVE_INTERVAL_MS).setLiveSource(null, 0);

        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            // ---- 周期调用与卡值更新：等 ≥2 个周期断言计数与卡值；未设标题卡不被问/不更新 ----
            // （批 C isShowing 门控后本段须挂可见窗口驱动——与下方 removeNotify 段同款环境；
            //  窗口挪屏幕外，不闪窗抢焦点，AstSelect 自检同款）
            final java.util.concurrent.atomic.AtomicInteger calls =
                    new java.util.concurrent.atomic.AtomicInteger();
            final AstKpiBoard lb = new AstKpiBoard(2);
            lb.addKpi(new KpiCardSpec("产量").value(0));
            lb.addKpi(new KpiCardSpec(null).value(0));   // 未设标题卡：不参与取值（安全忽略）
            final javax.swing.JFrame[] host0 = new javax.swing.JFrame[1];
            runEdt(new Runnable() { public void run() {
                host0[0] = new javax.swing.JFrame("KpiBoard live SC tick");
                host0[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                host0[0].getContentPane().add(lb);
                host0[0].setSize(420, 220);
                host0[0].setLocation(-3000, -3000);
                host0[0].setVisible(true);
            }});
            lb.setLiveSource(new KpiValueSupplier() {
                public double currentValue(String cardTitle) {
                    calls.incrementAndGet();
                    return 42;
                }
            }, 120);
            sleepQuietly(600);
            assert calls.get() >= 2 : "等 2 个周期计数应 ≥2, got " + calls.get();
            assert statisticOf(lb.cards.get(0)).getDisplayed() == 42d
                    : "卡值应更新为 42, got " + statisticOf(lb.cards.get(0)).getDisplayed();
            assert statisticOf(lb.cards.get(1)).getDisplayed() == 0d
                    : "未设标题卡不应被更新（返回值安全忽略）";

            // ---- 宿主窗口隐藏 → 门控停跳（批 C：隐藏页不空转，Animator.showingGate 同口径；
            //      隐藏不触发 removeNotify，正是门控要堵的「隐藏但未摘除」形态）----
            runEdt(new Runnable() { public void run() { host0[0].setVisible(false); }});
            int hiddenFrozen = calls.get();
            sleepQuietly(450);
            assert calls.get() == hiddenFrozen
                    : "宿主隐藏后应停止取值（isShowing 门控）, +" + (calls.get() - hiddenFrozen);
            runEdt(new Runnable() { public void run() { host0[0].setVisible(true); }});

            // ---- null 停表：计数冻结 ----
            lb.setLiveSource(null, 0);
            int frozen = calls.get();
            sleepQuietly(450);
            assert calls.get() == frozen
                    : "setLiveSource(null,0) 后计数应冻结, +" + (calls.get() - frozen);
            runEdt(new Runnable() { public void run() { host0[0].dispose(); }});

            // ---- removeNotify 停表（AstIcon 自旋生命周期先例）+ addNotify 恢复 ----
            final java.util.concurrent.atomic.AtomicInteger calls2 =
                    new java.util.concurrent.atomic.AtomicInteger();
            final AstKpiBoard lb2 = new AstKpiBoard(1);
            lb2.addKpi(new KpiCardSpec("产量").value(0));
            lb2.setLiveSource(new KpiValueSupplier() {
                public double currentValue(String cardTitle) { calls2.incrementAndGet(); return 7; }
            }, 120);
            final javax.swing.JFrame[] host = new javax.swing.JFrame[1];
            runEdt(new Runnable() { public void run() {
                host[0] = new javax.swing.JFrame("KpiBoard live SC");
                host[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
                host[0].getContentPane().add(lb2);
                host[0].setSize(420, 220);
                host[0].setVisible(true);
            }});
            sleepQuietly(450);
            assert calls2.get() >= 2 : "挂窗后周期照常, got " + calls2.get();
            runEdt(new Runnable() { public void run() { host[0].getContentPane().remove(lb2); } });
            int frozen2 = calls2.get();
            sleepQuietly(450);
            assert calls2.get() == frozen2
                    : "removeNotify 后计数应冻结, +" + (calls2.get() - frozen2);
            runEdt(new Runnable() { public void run() {
                host[0].getContentPane().add(lb2);
                host[0].validate();
            }});
            int resumed = calls2.get();
            sleepQuietly(450);
            assert calls2.get() > resumed : "重挂（addNotify）应恢复周期";
            assert statisticOf(lb2.cards.get(0)).getDisplayed() == 7d : "恢复后卡值照常更新";
            runEdt(new Runnable() { public void run() {
                lb2.setLiveSource(null, 0);
                host[0].dispose();
            }});
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }
    }

    /** 主线程静默休眠（让 EDT 泵计时器事件）。 */
    private static void sleepQuietly(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** EDT 同步执行（窗口/层级变更与 EDT 绘制同线程），失败解包重抛。 */
    private static void runEdt(Runnable r) {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        }
    }

    private void runSelfCheck() {
        // ---- ⓪ W11 getters 钉：getKpis 写入→读回一致（防御性快照） ----
        List<KpiCardSpec> w11kpis = new ArrayList<KpiCardSpec>();
        w11kpis.add(new KpiCardSpec("W11-A"));
        w11kpis.add(new KpiCardSpec("W11-B"));
        AstKpiBoard w11board = new AstKpiBoard(2);
        w11board.setKpis(w11kpis);
        assert w11kpis.equals(w11board.getKpis()) : "getKpis 读回等值";
        w11board.getKpis().clear();
        assert w11board.getKpiCount() == 2 : "getKpis 防御性快照（清外部副本不伤内部）";

        // ---- ⑴ 列数 clamp：0/7 抛 IAE 附值，1/6 合法 ----
        boolean threw = false;
        try { new AstKpiBoard(0); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("0");
        }
        assert threw : "columns=0 应 IAE 附值";
        threw = false;
        try { new AstKpiBoard(7); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("7");
        }
        assert threw : "columns=7 应 IAE 附值";
        new AstKpiBoard(1);
        new AstKpiBoard(MAX_COLUMNS);
        // spec/list 守卫
        try { new AstKpiBoard(2).addKpi(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addKpi(null) 应 IAE"; threw = false;
        try { new AstKpiBoard(2).setKpis(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setKpis(null) 应 IAE"; threw = false;
        try { new AstKpiBoard(2).setKpis(java.util.Arrays.asList(new KpiCardSpec("a"), null)); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setKpis 含 null 元素应 IAE"; threw = false;
        try { new KpiCardSpec("a").valueText(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "valueText(null) 应 IAE";

        // ---- ⑵ 装配计数：2 列 3 spec → 3 卡 3 Statistic 1 Sparkline ----
        final AstKpiBoard board = new AstKpiBoard(2);
        board.addKpi(new KpiCardSpec("产量").value(12800).unit("件")
                .trend(90, 100, 120, 118, 132).delta(12.5))
               .addKpi(new KpiCardSpec("良率").value(99.2).unit("%").delta(-0.4))
               .addKpi(new KpiCardSpec("稼动率").valueText("87%").delta(3.1));
        assert board.getKpiCount() == 3 : "应装配 3 张卡, got " + board.getKpiCount();
        assert countInstances(board, AstCard.class) == 3
                : "树内应 3 张 AstCard, got " + countInstances(board, AstCard.class);
        assert countInstances(board, AstStatistic.class) == 3 : "树内应 3 颗 AstStatistic";
        // sparkline 经 attachSparkline 挂为 Statistic 字段引用（不入组件树，paint 期手绘），
        // 计数走 hasSparkline()
        assert statisticOf(board.cards.get(0)).hasSparkline() : "trend 卡应挂载 sparkline";
        assert countInstances(board, AstEmpty.class) == 1 : "空态组件常驻（隐藏）";
        assert board.grid.isVisible() && !board.empty.isVisible() : "有卡时栅格可见/空态隐藏";

        // ---- ⑶ 栅格列几何与等高：2 列 2 卡（一高卡 trend+delta / 一矮卡） ----
        AstKpiBoard geo = new AstKpiBoard(2);
        KpiCardSpec tall = new KpiCardSpec("高卡").value(1).trend(1, 2, 3).delta(5);
        KpiCardSpec shortS = new KpiCardSpec("矮卡").value(2);
        geo.addKpi(tall).addKpi(shortS);
        geo.setSize(500, 400);
        geo.doLayout();
        KpiCard c0 = geo.cards.get(0), c1 = geo.cards.get(1);
        int md = ThemeManager.getCurrent().getSpaceMd();
        int expectCol = (500 - md) / 2;
        assert Math.abs(c0.getWidth() - expectCol) <= 1
                : "首列宽应=" + expectCol + "±1, got " + c0.getWidth();
        assert Math.abs(c1.getWidth() - expectCol) <= 1 : "次列宽应与首列等宽±1";
        assert Math.abs(c1.getX() - (c0.getX() + c0.getWidth() + md)) <= 1
                : "列距应为 md=" + md;
        assert c0.getY() == c1.getY() : "同行卡应顶对齐";
        int naturalMax = Math.max(c0.naturalPrefHeight(), c1.naturalPrefHeight());
        assert c0.naturalPrefHeight() > c1.naturalPrefHeight() : "前置：trend+delta 卡自然高应更高";
        assert c0.getHeight() == naturalMax && c1.getHeight() == naturalMax
                : "卡片应等高=行内 max preferred(" + naturalMax + "), got "
                        + c0.getHeight() + "/" + c1.getHeight();
        // 3 卡 2 列：第三卡换行
        geo.addKpi(new KpiCardSpec("三卡").value(3));
        geo.setSize(500, 400);
        geo.doLayout();
        assert geo.cards.get(2).getY() > geo.cards.get(0).getY() : "第三卡应换行";

        // ---- ⑷ valueText 直显：Format 文本断言 + 像素 ----
        AstKpiBoard tb = new AstKpiBoard(1);
        tb.addKpi(new KpiCardSpec("稼动率").valueText("87%"));
        AstStatistic ts = statisticOf(tb.cards.get(0));
        assert "87%".equals(ts.getFormat().format(0d))
                : "valueText 应经 Format 直显 '87%', got " + ts.getFormat().format(0d);
        // unit 拼接（数值 + 文本两模式）
        tb.addKpi(new KpiCardSpec("U1").valueText("1,234").unit("件"));
        tb.addKpi(new KpiCardSpec("U2").value(5).unit("kg"));
        assert "1,234 件".equals(statisticOf(tb.cards.get(1)).getFormat().format(0d))
                : "valueText+unit 应拼后缀";
        assert "5 kg".equals(statisticOf(tb.cards.get(2)).getFormat().format(5d))
                : "value+unit 应为 '数字 单位', got "
                        + statisticOf(tb.cards.get(2)).getFormat().format(5d);
        // value/valueText 后设覆盖
        KpiCardSpec over = new KpiCardSpec("覆盖").value(9);
        over.valueText("X");
        assert "X".equals(over.valueText) : "valueText 后设应覆盖 value 标记";
        over.value(9);
        assert over.valueText == null : "value 后设应覆盖回数值模式";
        // 直显像素：渲染整卡，textPrimary 像素应出现
        KpiCard tcard = tb.cards.get(0);
        tcard.setSize(tcard.getPreferredSize());
        tcard.doLayout();
        BufferedImage timg = render(tcard);
        assert countNear(timg, ThemeManager.getCurrent().getTextPrimary()) > 0
                : "valueText 卡渲染应有主文字色像素";

        // ---- ⑸ value 数值动画路径：禁动画装配即落终值（走 setValue 通道） ----
        boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        AstKpiBoard vb = null;
        try {
            vb = new AstKpiBoard(1);
            vb.addKpi(new KpiCardSpec("数值").value(6688));
            assert statisticOf(vb.cards.get(0)).getDisplayed() == 6688d
                    : "禁动画装配应立即落终值（setValue 通道）";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑹ delta 双向色向：像素探针（AA 派生色）+ 对比度（light/dark） ----
        AstKpiBoard db = new AstKpiBoard(2);
        db.addKpi(new KpiCardSpec("正").value(1).delta(12.5))
          .addKpi(new KpiCardSpec("负").value(1).delta(-0.4));
        db.setSize(db.getPreferredSize().width, db.getPreferredSize().height);
        db.doLayout();
        Theme th = ThemeManager.getCurrent();
        Color posInk = ElementTheme.ensureContrast(th.getSuccess(), th.getOverlaySurface(), 4.5f);
        Color negInk = ElementTheme.ensureContrast(th.getDanger(), th.getOverlaySurface(), 4.5f);
        assertContrast(posInk, th.getOverlaySurface(), "AstKpiBoard.delta+ light", 4.5f);
        assertContrast(negInk, th.getOverlaySurface(), "AstKpiBoard.delta- light", 4.5f);
        BufferedImage dimg = render(db);
        assert countNear(dimg, posInk) > 0 : "正 delta 应有 success 系派生色像素";
        assert countNear(dimg, negInk) > 0 : "负 delta 应有 danger 系派生色像素";
        // 单卡定向：正卡无 danger 派生色、负卡无 success 派生色
        KpiCard pcard = db.cards.get(0), ncard = db.cards.get(1);
        BufferedImage pimg = renderSized(pcard), nimg = renderSized(ncard);
        assert countNear(pimg, posInk) > 0 && countNear(pimg, negInk) == 0
                : "正卡应仅 success 系徽标";
        assert countNear(nimg, negInk) > 0 && countNear(nimg, posInk) == 0
                : "负卡应仅 danger 系徽标";
        // 无 delta 卡无徽标色
        AstKpiBoard nd = new AstKpiBoard(1);
        nd.addKpi(new KpiCardSpec("无角标").value(1).delta(0));
        nd.setSize(nd.getPreferredSize());
        nd.doLayout();
        BufferedImage ndimg = render(nd);
        assert countNear(ndimg, posInk) == 0 && countNear(ndimg, negInk) == 0
                : "delta=0 不应显示徽标";
        // dark 主题：原值达标即原值，AA 同样成立
        String savedTheme = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-dark");
            AstKpiBoard ddb = new AstKpiBoard(1);
            ddb.addKpi(new KpiCardSpec("暗").value(1).delta(9.9));
            Theme dth = ThemeManager.getCurrent();
            Color dInk = ElementTheme.ensureContrast(dth.getSuccess(), dth.getOverlaySurface(), 4.5f);
            assertContrast(dInk, dth.getOverlaySurface(), "AstKpiBoard.delta+ dark", 4.5f);
            ddb.setSize(ddb.getPreferredSize());
            ddb.doLayout();
            assert countNear(render(ddb), dInk) > 0 : "dark 正 delta 徽标像素应出现";
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(ThemeManager.getCurrent().getName()) : "dark 分支后主题现场应恢复";

        // ---- ⑺ sparkline attach：挂载生效 + preferred 增高 SM+40 ----
        AstStatistic s7 = statisticOf(board.cards.get(0));
        assert s7.hasSparkline() : "trend 卡 sparkline 应挂载";
        assert !statisticOf(board.cards.get(1)).hasSparkline() : "无 trend 卡不应挂载";
        AstStatistic bare = new AstStatistic("裸", 1);
        int hNo = bare.getPreferredSize().height;
        bare.attachSparkline(new AstSparkline(1, 3, 2, 5));
        assert bare.getPreferredSize().height
                == hNo + ThemeManager.getCurrent().getSpaceSm() + 40
                : "Statistic 既有挂载增高契约应保持";

        // ---- ⑻ onClick：整卡点击回调 + 手型光标 + 无回调卡默认光标 ----
        final int[] clicks = {0};
        AstKpiBoard cb = new AstKpiBoard(2);
        cb.addKpi(new KpiCardSpec("可点").value(1).onClick(new Runnable() {
            public void run() { clicks[0]++; }
        })).addKpi(new KpiCardSpec("不可点").value(2));
        KpiCard clickCard = cb.cards.get(0), plainCard = cb.cards.get(1);
        assert clickCard.getCursor() == Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "onClick 卡应为手型光标";
        assert plainCard.getCursor() != Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : "无 onClick 卡应保持默认光标";
        clickCard.dispatchEvent(new MouseEvent(clickCard, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 5, 5, 1, false));
        clickCard.dispatchEvent(new MouseEvent(clickCard, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 5, 5, 1, false));
        assert clicks[0] == 2 : "两次点击应回调两次, got " + clicks[0];

        // ---- ⑼ setKpis 替换：计数清零重建 + 旧卡出树（监听随卡弃） ----
        AstKpiBoard rb = new AstKpiBoard(3);
        rb.addKpi(new KpiCardSpec("a").value(1))
          .addKpi(new KpiCardSpec("b").value(2))
          .addKpi(new KpiCardSpec("c").value(3));
        List<KpiCard> oldCards = new ArrayList<KpiCard>(rb.cards);
        rb.setKpis(java.util.Arrays.asList(new KpiCardSpec("x").value(9)));
        assert rb.getKpiCount() == 1 : "替换后应 1 卡, got " + rb.getKpiCount();
        assert countInstances(rb, AstCard.class) == 1 : "树内旧卡应清零重建";
        for (KpiCard old : oldCards) {
            assert SwingUtilities.getWindowAncestor(old) == null && old.getParent() == null
                    : "旧卡应脱离组件树";
        }
        // 清空回空态
        rb.setKpis(new ArrayList<KpiCardSpec>());
        assert rb.getKpiCount() == 0 && !rb.grid.isVisible() && rb.empty.isVisible()
                : "setKpis(空) 应回空态";

        // ---- ⑽ 空态：占位 + 既有键 empty.default + i18n en ----
        AstKpiBoard eb = new AstKpiBoard(2);
        assert eb.empty.isVisible() && !eb.grid.isVisible() : "0 卡时空态应占位";
        assert eb.empty.getDescription().equals(org.swelement.framework.util.AstMessages.get("empty.default"))
                : "空态描述应复用 empty.default, got " + eb.empty.getDescription();
        assert "暂无数据".equals(eb.empty.getDescription())
                : "zh 空态应为「暂无数据」";
        eb.addKpi(new KpiCardSpec("回填").value(1));
        assert !eb.empty.isVisible() && eb.grid.isVisible() : "addKpi 后应离开空态";
        // en：新构造现场解析（AstMessages V1 语义：已渲染组件不自动刷新）
        org.swelement.framework.util.AstMessages.setLocale(Locale.ENGLISH);
        try {
            AstKpiBoard en = new AstKpiBoard(2);
            assert "No data".equals(en.empty.getDescription())
                    : "en 空态应为 'No data', got " + en.empty.getDescription();
        } finally {
            org.swelement.framework.util.AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);
        }

        // ---- ⑾ 烟雾：整板离屏渲染（含 sparkline/delta/valueText 全要素）不抛 ----
        board.setSize(board.getPreferredSize());
        board.doLayout();
        render(board);

        // ---- ⑫ 增量口（W7 批次 B·实时数据流）：updateKpi 单卡从当前显示值起步 ----
        boolean prevU = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            AstKpiBoard ub = new AstKpiBoard(2);
            ub.addKpi(new KpiCardSpec("产量").value(100));
            ub.addKpi(new KpiCardSpec("良率").value(99.2));
            AstStatistic sa = statisticOf(ub.cards.get(0));
            AstStatistic sb = statisticOf(ub.cards.get(1));
            // 开动画后 updateKpi：目标卡从当前显示值 100 起步（progress=0 首帧，displayed==起点，
            // EDT 岛内无时钟帧插入——确定性）；他卡通道不得重启（progress 停 1、显示值不变）
            org.swelement.core.Animator.setAnimationsEnabled(true);
            ub.updateKpi("产量", 88.0);
            assert sa.getValue() == 88.0 : "目标卡目标值应为 88";
            assert sa.getDisplayed() == 100.0
                    : "目标卡应从当前显示值 100 起步, got " + sa.getDisplayed();
            assert sa.getAnimationProgress("count") == 0f : "目标卡 count 通道应从 0 起步";
            assert sb.getValue() == 99.2 && sb.getDisplayed() == 99.2 : "他卡值不得被牵连";
            assert sb.getAnimationProgress("count") == 1f : "他卡动画不得重启（progress 应停 1）";
            // 禁动画直落终值
            org.swelement.core.Animator.setAnimationsEnabled(false);
            ub.updateKpi("产量", 90.0);
            assert statisticOf(ub.cards.get(0)).getDisplayed() == 90.0
                    : "禁动画 updateKpi 应直落终值";
            // 未命中 title：no-op（卡数与各卡值不变）
            ub.updateKpi("不存在", 1);
            ub.updateKpi(null, 1);
            assert ub.getKpiCount() == 2 : "未命中不得增删卡";
            assert statisticOf(ub.cards.get(0)).getValue() == 90.0
                    && statisticOf(ub.cards.get(1)).getValue() == 99.2
                    : "未命中 title 应 no-op（各卡值不变）";
            ub.setSize(ub.getPreferredSize());
            ub.doLayout();
            render(ub); // 增量路径渲染不抛
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prevU);
        }

        // ---- ⑬ W17-T4：removeKpi（updateKpi title 定位通道移除 + 未命中 no-op）----
        AstKpiBoard kb4 = new AstKpiBoard(2);
        kb4.addKpi(new KpiCardSpec("甲").value(1))
           .addKpi(new KpiCardSpec("乙").value(2))
           .addKpi(new KpiCardSpec("丙").value(3));
        kb4.removeKpi("乙");
        assert kb4.getKpiCount() == 2 : "removeKpi 命中应移除, got " + kb4.getKpiCount();
        assert countInstances(kb4, AstCard.class) == 2 : "树内卡片应随移除重建";
        List<KpiCardSpec> kb4snap = kb4.getKpis();
        assert kb4snap.size() == 2 && "甲".equals(kb4snap.get(0).title) && "丙".equals(kb4snap.get(1).title)
                : "getKpis 快照应反映移除";
        // 未命中 no-op（含 null——updateKpi 同口径）
        kb4.removeKpi("不存在");
        kb4.removeKpi(null);
        assert kb4.getKpiCount() == 2 : "未命中 removeKpi 应 no-op（计数不动）";
        // 重复 title：首个命中移除（updateKpi 首个命中同源）
        AstKpiBoard dup = new AstKpiBoard(1);
        dup.addKpi(new KpiCardSpec("重").value(1)).addKpi(new KpiCardSpec("重").value(2));
        dup.removeKpi("重");
        assert dup.getKpiCount() == 1 && "重".equals(dup.getKpis().get(0).title)
                : "重复 title 应移除首个命中、保留次个";
        assert statisticOf(dup.cards.get(0)).getValue() == 2d : "保留的应是次卡（值 2）";
        // 移除后 updateKpi 定位通道照常
        dup.updateKpi("重", 9);
        assert statisticOf(dup.cards.get(0)).getValue() == 9d : "removeKpi 后 updateKpi 定位通道照常";

        // ---- ⑭ W17-T4：setLoading（统一模式：骨架占位、幂等、退出恢复；加载卡无文字
        //      纯骨架——AA 文字对不适用；本件无 loader 通道，纯手动开关）----
        AstKpiBoard lb4 = new AstKpiBoard(2);
        lb4.addKpi(new KpiCardSpec("L1").value(1));
        assert !lb4.isLoading() : "默认非加载态";
        boolean prevL = org.swelement.core.Animator.isAnimationsEnabled();
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            lb4.setLoading(true);
            assert lb4.isLoading() : "loading 标志";
            assert lb4.loadingWrap.isVisible() : "加载卡应可见";
            assert !lb4.grid.isVisible() && !lb4.empty.isVisible() : "加载态内容区（栅格/空态）应隐藏";
            lb4.setLoading(true);
            assert lb4.loadingWrap.isVisible() && lb4.isLoading() : "重复 setLoading(true) 应幂等";
            lb4.setLoading(false);
            assert !lb4.isLoading() && !lb4.loadingWrap.isVisible() : "退出加载态加载卡应隐藏";
            assert lb4.grid.isVisible() : "退出加载态栅格应恢复";
            // 空态 × 加载互斥：清空数据后 loading 覆盖空态，退出回空态
            lb4.setKpis(new ArrayList<KpiCardSpec>());
            lb4.setLoading(true);
            assert lb4.loadingWrap.isVisible() && !lb4.empty.isVisible() : "空态板上加载卡应覆盖空态";
            lb4.setLoading(false);
            assert lb4.empty.isVisible() && !lb4.grid.isVisible() : "清空后退出加载态应回空态";
            lb4.setSize(lb4.getPreferredSize());
            lb4.doLayout();
            render(lb4);   // 空态渲染不抛
            lb4.setLoading(true);
            lb4.setSize(lb4.getPreferredSize());
            lb4.doLayout();
            render(lb4);   // 加载态渲染不抛
        } finally {
            lb4.setLoading(false);
            org.swelement.core.Animator.setAnimationsEnabled(prevL);
        }
    }

    /** 自检辅助：卡内 Statistic（多参 setContent 时包堆叠容器，BFS 取）。 */
    private static AstStatistic statisticOf(KpiCard card) {
        java.util.ArrayDeque<java.awt.Component> q = new java.util.ArrayDeque<java.awt.Component>();
        q.add(card);
        while (!q.isEmpty()) {
            java.awt.Component c = q.poll();
            if (c instanceof AstStatistic) return (AstStatistic) c;
            if (c instanceof java.awt.Container) {
                for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) q.add(ch);
            }
        }
        throw new IllegalStateException("卡内无 AstStatistic");
    }

    /** 自检辅助：按首选尺寸落位并渲染（含子树）。 */
    private static BufferedImage renderSized(KpiCard card) {
        card.setSize(card.getPreferredSize());
        card.doLayout();
        return render(card);
    }

    /** 自检辅助：离屏渲染组件树。 */
    private static BufferedImage render(java.awt.Component c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** 自检辅助：近似色像素计数（±30 容差，AstStatistic 同款口径）。 */
    private static int countNear(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 30 && Math.abs(g - c.getGreen()) <= 30
                        && Math.abs(b - c.getBlue()) <= 30) n++;
            }
        return n;
    }

    /** 自检辅助：子树内某类型实例计数（AstFilterBar 同款）。 */
    private static int countInstances(java.awt.Container root, Class<?> type) {
        int n = 0;
        java.util.ArrayDeque<java.awt.Component> q = new java.util.ArrayDeque<java.awt.Component>();
        q.add(root);
        while (!q.isEmpty()) {
            java.awt.Component c = q.poll();
            if (type.isInstance(c)) n++;
            if (c instanceof java.awt.Container) {
                for (java.awt.Component ch : ((java.awt.Container) c).getComponents()) q.add(ch);
            }
        }
        return n;
    }
}
