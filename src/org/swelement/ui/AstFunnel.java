package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.ChartPalette;
import org.swelement.chart.LinearScale;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 漏斗图（V3 spec §7）：ChartData 第一系列驱动（类目=阶段、值=数值，与饼图同模式）。
 * 居中对称梯形序列（宽度 ∝ 归一值，末项底宽 0.6 顶宽），内部标签常显，hover 提亮。
 * 负值/NaN 项跳过（与饼图 clamp-0 同策略）。数据序即绘制序（建议降序传入）。
 * 动画："enter" 通道 theme().getAnimSlow() 慢档（主题 token）逐层错峰落下。
 * 色板：主题解析表为默认，{@link #setPalette(Color...)} 组件级覆写（W16-T4 自建口，
 * 换主题保留覆写、null 槽随新主题回落）。
 */
public class AstFunnel extends AstDisplayComponent {

    /** 层间距（px）。 */
    private static final int LAYER_GAP = 6;
    /** 末项底宽占其顶宽比例。 */
    private static final double LAST_BOTTOM_RATIO = 0.6d;
    /** 最小层高：低于此不画内部标签（px）。 */
    private static final int MIN_LABELED_H = 18;

    private ChartData data;
    private ChartPalette palette;
    /** 组件级色板覆写（W16-T4，非 AstChart 无基类口自建；null = 跟随主题解析表）。 */
    private Color[] paletteOverride;
    private int hoverIndex = -1;
    /** 点击起点（拖拽判据，W6 批次 B）：BUTTON1 按下点，release 距离 &lt; 4px 才算点击。 */
    private Point stageClickPress;

    /** 数据变更 → 重绘（存为字段，setData 时先解挂旧数据的监听，防重复挂载泄漏——评审中-2）。 */
    private final ChartData.ChartDataListener dataListener = new ChartData.ChartDataListener() {
        public void dataChanged() { repaint(); }
    };

    /**
     * 构造漏斗图：注册 enter 入场通道、解析主题色板、装载数据并安装 hover 监听
     * （mouseMoved/exited 同一 adapter 双注册 + 事件掩码启用；W6 批次 B 起 press/release
     * 段点击手势仲裁也挂该 adapter——见 {@link #addStageClickListener}）。
     *
     * @param data 图表数据（第一可见系列的正值为各层值；null 抛 IAE）
     * @throws IllegalArgumentException data 为 null
     */
    public AstFunnel(ChartData data) {
        if (data == null) throw failConstruction("data cannot be null");
        anim.register("enter", theme().getAnimSlow(), org.swelement.core.Easing::easeOut);
        palette = ChartPalette.resolve(theme());
        setData(data);
        MouseAdapter hover = new MouseAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
            public void mouseExited(MouseEvent e) {
                if (hoverIndex != -1) { hoverIndex = -1; repaint(); }
            }
            // W6 批次 B（T3）：段点击手势仲裁挂同一 adapter（本件 moved/exited 双注册件）——
            // BUTTON1 按下记起点，release 距离 <4px 才算点击（AstHeatmap 统一口径）
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) stageClickPress = e.getPoint();
            }
            public void mouseReleased(MouseEvent e) {
                boolean plainClick = e.getButton() == MouseEvent.BUTTON1
                        && stageClickPress != null
                        && stageClickPress.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
                stageClickPress = null;
                if (!plainClick) return;
                int hit = stageAt(e.getPoint());
                if (hit >= 0) fireStageClick(hit);
            }
        };
        // MOUSE_MOVED 只派发给 addMouseMotionListener 注册的监听器（enableEvents 只保证
        // 事件到达组件 process 层、不改派发目标），故同一 adapter 须注册两类监听
        addMouseListener(hover);
        addMouseMotionListener(hover);
        // MouseAdapter 默认不接收 motion 事件，必须启用掩码 mouseMoved 才触发
        enableEvents(java.awt.AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    /**
     * 设置数据集（AstCandlestickChart 同范式）。
     *
     * @param d 新数据集；null = 清空（解挂监听，绘制安全退化为空白）
     */
    public final void setData(ChartData d) {
        if (data != null) data.removeListener(dataListener);
        data = d;
        hoverIndex = -1; // 数据变更后旧 hover 索引可能指向错误层（V1 陈旧索引教训）
        if (data != null) {
            data.addListener(dataListener);
            anim.go("enter", 0f, 1f);
        }
        repaint();
    }

    /**
     * 当前数据集（{@code setData} 原样返回，可能为 null）。
     */
    public ChartData getChartData() { return data; }

    // ==================== 组件级色板覆写（W16-T4，非 AstChart 无基类口自建） ====================

    /**
     * 组件级色板覆写（可视化 V6 spec §5 同族，W16-T4 自建口——本组件不继承 AstChart、
     * 无基类 setPalette 可用）：null/空参清除；元素 null 表示该槽回落主题默认表。
     * <p><b>优先级叙事对齐 AstChart 基类口径：数据级 > 组件级（本方法）> 主题默认表</b>
     * （本组件当前无数据级色口，本方法即组件级唯一覆写入口）。槽位语义 = 绘制段序；
     * 超槽位循环取模同默认表；<b>主题切换后覆写仍生效</b>（{@link #onThemeUpdated} 只重解析
     * 主题默认表 {@code palette} 字段，覆写字段不动，null 槽随新主题回落新默认表）。
     *
     * @param colors 覆写槽位色（null/空 = 清除覆写）
     */
    public void setPalette(Color... colors) {
        paletteOverride = (colors == null || colors.length == 0) ? null
                : java.util.Arrays.copyOf(colors, colors.length);
        repaint();
    }

    /** 清除组件级色板覆写，恢复主题默认表。 */
    public void clearPalette() { setPalette(); }

    /** 是否存在组件级色板覆写。 */
    public boolean isPaletteOverridden() { return paletteOverride != null; }

    /**
     * 生效色板唯一入口（绘制段着色与本自检共用）：无覆写时为主题解析表 {@code palette}，
     * 覆写存在时为主题解析表叠加覆写的合成结果（{@link ChartPalette#overlay}，每调用
     * 返回新包装实例——调用方不得缓存其身份）。
     */
    private ChartPalette effectivePalette() {
        if (paletteOverride == null) return palette;
        return ChartPalette.overlay(palette, paletteOverride);
    }

    /** 自检辅助：生效色板（覆写合成后）。 */
    ChartPalette paletteForTest() { return effectivePalette(); }

    private void onMoved(MouseEvent e) {
        int hit = stageAt(e.getPoint());
        if (hit != hoverIndex) { hoverIndex = hit; repaint(); }
    }

    /**
     * 命中段反算（W6 批次 B 抽出，点击派发与 hover 同几何）：组件坐标 → 绘制段序。
     * lastLayers 首含矩形（梯形外接矩形口径，负值/NaN 段不入 lastLayers → 不命中）。
     */
    private int stageAt(Point p) {
        if (p == null) return -1;
        Rectangle[] layers = lastLayers.toArray(new Rectangle[0]);
        for (int i = 0; i < layers.length; i++) if (layers[i].contains(p)) return i;
        return -1;
    }

    private final List<Rectangle> lastLayers = new ArrayList<Rectangle>();
    private final List<String> lastNames = new ArrayList<String>();
    private final List<Double> lastValues = new ArrayList<Double>();

    /**
     * 固定首选尺寸 280×240。
     */
    @Override
    public Dimension getPreferredSize() { return new Dimension(280, 240); }

    /**
     * 自绘漏斗：可见正值项（负值/NaN 不画不命中）自上而下逐层居中收窄，层宽 ∝ 值，
     * 层内对比色标签（名 + 值 + 占比），hover 层提亮；同帧登记层矩形供命中。
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null) return;
        Graphics2D g2 = createGraphics(g);
        try {
            // 可见正值项收集（与饼图 clamp-0 同口径：负值/NaN 不画不命中）
            List<String> names = new ArrayList<String>();
            List<Double> vals = new ArrayList<Double>();
            double max = 0d;
            List<Double> seriesVals = firstSeriesValues();
            List<String> cats = data.getCategories();
            int n = Math.min(cats.size(), seriesVals.size());
            for (int i = 0; i < n; i++) {
                double v = seriesVals.get(i) == null ? Double.NaN : seriesVals.get(i);
                if (Double.isNaN(v) || v < 0) continue; // 负值按 0：不画不命中
                names.add(cats.get(i));
                vals.add(v);
                max = Math.max(max, v);
            }
            lastLayers.clear();
            lastNames.clear();
            lastValues.clear();
            if (vals.isEmpty()) return;
            float enter = Math.max(0f, Math.min(1f, anim.getProgress("enter")));
            int plotW = w - theme().getSpaceElement() * 2;
            int totalH = h - theme().getSpaceElement() * 2;
            int fullLayerH = Math.max(4, (totalH - LAYER_GAP * (vals.size() - 1)) / vals.size());
            int cx = w / 2;
            int y = theme().getSpaceElement();
            FontMetrics fm = g2.getFontMetrics(theme().getFontCaption());
            // 逐层错峰步进按层数归一（评审严重-2 = K 线 T4 同款缺陷漏改）：固定 0.1 步进下
            // i≥14 相位恒 0，第 15 层起永久不绘制；min(0.1, 0.4/n) 保持 4–8 层 0.1 步进原观感，
            // 层数多时压缩步进，保证 enter=1 时末层 phase = 1.4 − (n−1)×0.4/n ≥ 1.0
            float stagger = Math.min(0.1f, 0.4f / Math.max(1, vals.size()));
            for (int i = 0; i < vals.size(); i++) {
                double norm = max > 0 ? vals.get(i) / max : 0d;
                // 层 i 相位 clamp(enter×1.4 − i×stagger)
                float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * stagger));
                // 顶宽 = 本层归一值（第 i 层顶宽自然 = 第 i-1 层底宽 bottomNorm，梯形首尾相接）
                int topW = (int) Math.round(norm * plotW);
                // bottomNorm 与 norm 同口径除零保护（评审中-3）：全 0 数据集 max=0 时
                // 0/0=NaN → 底宽画成 0，每层退化为三角形
                double bottomNorm = max > 0 ? ((i + 1 < vals.size()) ? vals.get(i + 1) / max
                        : norm * LAST_BOTTOM_RATIO) : 0d;
                int botW = (int) Math.round(bottomNorm * plotW);
                int drawH = (int) Math.round(fullLayerH * phase);
                if (drawH <= 0) continue;
                int x0 = cx - topW / 2, x1 = cx + topW / 2;
                int x2 = cx - botW / 2, x3 = cx + botW / 2;
                int y1 = y + drawH;
                Color base = effectivePalette().seriesColor(i);
                Color fill = hoverIndex == i ? org.swelement.core.ElementTheme.lighten(base, 0.2f) : base;
                g2.setColor(fill);
                Path2D trapezoid = new Path2D.Float();
                trapezoid.moveTo(x0, y);
                trapezoid.lineTo(x1, y);
                trapezoid.lineTo(x3, y1);
                trapezoid.lineTo(x2, y1);
                trapezoid.closePath();
                g2.fill(trapezoid);
                lastLayers.add(new Rectangle(Math.min(x0, x2), y,
                        Math.max(x1, x3) - Math.min(x0, x2), drawH));
                lastNames.add(names.get(i));
                lastValues.add(vals.get(i));
                // 内部标签（层高足够且相位完成）
                if (drawH >= MIN_LABELED_H && phase >= 1f) {
                    String text = names.get(i) + " " + LinearScale.formatTick(vals.get(i), 0.001d);
                    g2.setColor(org.swelement.core.ElementTheme.pickTextColorForBg(fill));
                    g2.drawString(text, cx - fm.stringWidth(text) / 2f, y + drawH / 2f + fm.getAscent() / 2f);
                }
                y = y1 + LAYER_GAP;
            }
        } finally {
            g2.dispose();
        }
    }

    /** 第一系列的值（缺位为 null）。 */
    private List<Double> firstSeriesValues() {
        List<Double> out = new ArrayList<Double>();
        if (data.getSeriesCount() == 0) return out;
        List<Double> vals = data.getSeries().get(0).getValues();
        for (int i = 0; i < data.getCategoryCount(); i++) {
            out.add(i < vals.size() ? vals.get(i) : null);
        }
        return out;
    }

    // ==================== 段点击回调（W6 批次 B，T3） ====================

    /**
     * 段点击监听注册表（多播监听，强引用，开发规范 §8.1）。
     * 负载 = 绘制段序（正值可见段序列的下标，与 hoverIndex 同空间——负值/NaN 段不画不命中，
     * 故段序与类目序在含负值数据时不同，业务侧按 {@code lastNames} 语义对齐）。
     */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Integer>> stageClickListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Integer>>();

    /**
     * 注册段点击监听（mouseReleased 左键、无拖拽（&lt;4px）且命中梯形段时回调段序；
     * 段间空隙/组件区外不派发；命中几何与 hover 同源 {@code lastLayers}）。
     *
     * @param l 监听器（null 抛 IAE）
     * @throws IllegalArgumentException l 为 null
     */
    public void addStageClickListener(java.util.function.Consumer<Integer> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        stageClickListeners.add(l);
    }

    /** 注销段点击监听（未注册时无操作）。 */
    public void removeStageClickListener(java.util.function.Consumer<Integer> l) {
        stageClickListeners.remove(l);
    }

    /** 段点击派发（mouseReleased 左键无拖拽且 stageAt 命中时；内部）。 */
    private void fireStageClick(int stage) {
        for (java.util.function.Consumer<Integer> l : stageClickListeners.snapshot()) {
            l.accept(Integer.valueOf(stage));
        }
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：顶层色板色与左右对称、层宽 ∝ 值递减、层内标签文字与对比度（WCAG AA）、
     * 负值层跳过与 hover 提亮等契约（禁动画确定性断言）。
     */
    /** 二审修复注在 javadoc 内（去重复 @Override）。 */
    /** 二审修复：切主题重解析色板（final→可变，同 AstChart.onThemeUpdated 口径）。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                   org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        palette = ChartPalette.resolve(newTheme);
        repaint();
    }

    protected void selfCheck() {
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            ChartData d = sample(); // 3 阶段 100/60/30
            AstFunnel funnel = new AstFunnel(d);
            funnel.setSize(280, 240);
            BufferedImage img = render(funnel);

            // ① 顶层层色 = 色板[0]，且顶层居中（左右对称采样同为层色）
            Rectangle top = funnel.lastLayers.get(0);
            Color c0 = funnel.palette.seriesColor(0);
            assert colorNear(img, top.x + top.width / 4, top.y + top.height / 2, c0, 40) : "顶层应有色板 0 色";
            assert colorNear(img, top.x + top.width * 3 / 4, top.y + top.height / 2, c0, 40) : "顶层应左右对称";

            // ② 宽度 ∝ 值：第二层顶宽（=第一层底宽）窄于第一层顶宽
            Rectangle second = funnel.lastLayers.get(1);
            assert second.width < top.width : "第二层应窄于第一层";

            // ③ 标签像素：层高 ≥ MIN_LABELED_H 时应有标签文字（pickTextColorForBg 对比色）
            int textPixels = countColor(img, org.swelement.core.ElementTheme.pickTextColorForBg(c0));
            assert textPixels > 0 : "层内应有标签文字像素";
            // ③b 标签文字对层底色的对比度（WCAG AA；hover 提亮层同函数取色，随底色保证）
            assertContrast(org.swelement.core.ElementTheme.pickTextColorForBg(c0), c0, "漏斗内部标签", 4.5f);

            // ④ 负值跳过：混合符号数据不画负值层
            ChartData dm = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            dm.addSeries(new org.swelement.chart.Series("F", 100d, -20d, 60d));
            AstFunnel fm = new AstFunnel(dm);
            fm.setSize(280, 240);
            BufferedImage imgM = render(fm);
            assert fm.lastLayers.size() == 2 : "负值层应跳过, got " + fm.lastLayers.size();

            // ⑤ hover 提亮：hoverIndex=0 → 顶层中心必须为提亮色（探针在层中心、远离 2px
            //    圆角边缘，提亮是核心行为，不允许空析取退化——参考 V1 T5 修复裁定）
            funnel.hoverIndex = 0;
            BufferedImage imgH = render(funnel);
            Color hi = org.swelement.core.ElementTheme.lighten(c0, 0.2f);
            assert colorNear(imgH, top.x + top.width / 2, top.y + top.height / 2, hi, 40)
                    : "hover 层必须为提亮色";
            funnel.hoverIndex = -1;

            // ⑤b motion 接线：mouseMoved 必须挂在 addMouseMotionListener 注册的监听器上
            //    （MOUSE_MOVED 只派发给 motion listener，enableEvents 不改派发目标）——
            //    若误只 addMouseListener，此数组为空，能真实抓住接线缺陷
            assert funnel.getMouseMotionListeners().length >= 1 : "应有 motion 监听器接线";

            // ⑥ 空数据安全
            new AstFunnel(new ChartData()).setSize(280, 240);
            render(new AstFunnel(new ChartData()));

            // ⑦（评审严重-2）16 层末层必须绘制：stagger 按层数归一。旧固定 0.1 步进下
            //    i≥14 相位恒 0（enter=1 时 1.4−14×0.1=0），第 15 层起永久不绘制
            List<String> cats16 = new ArrayList<String>();
            List<Double> vals16 = new ArrayList<Double>();
            for (int i = 0; i < 16; i++) {
                cats16.add("L" + i);
                vals16.add((double) (160 - i));
            }
            ChartData d16 = new ChartData(cats16);
            d16.addSeries(new org.swelement.chart.Series("F", vals16));
            AstFunnel f16 = new AstFunnel(d16);
            f16.setSize(280, 480);
            render(f16);
            assert f16.lastLayers.size() == 16 : "16 层应全部绘制（stagger 归一）, got "
                    + f16.lastLayers.size();

            // ⑧（评审中-3）全 0 数据集：max=0，bottomNorm 旧实现 0/0=NaN → 底宽全 0；
            //    修复后与 norm 同口径保护，渲染不抛异常、逐层记录
            ChartData dZero = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            dZero.addSeries(new org.swelement.chart.Series("F", 0d, 0d, 0d));
            AstFunnel fz = new AstFunnel(dZero);
            fz.setSize(280, 240);
            render(fz);
            assert fz.lastLayers.size() == 3 : "全 0 数据仍应逐层记录, got " + fz.lastLayers.size();

            // ⑨（评审中-2）setData 同数据重复挂载不得叠加监听（旧实现一次变更 repaint 两次）；
            //    setData(null) 清空并解挂监听（AstCandlestickChart 同范式）
            final ChartData dDup = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dDup.addSeries(new org.swelement.chart.Series("F", 1d, 2d));
            final int[] repaintCount = {0};
            AstFunnel dup = new AstFunnel(dDup) {
                @Override public void repaint() { repaintCount[0]++; }
            };
            dup.setData(dDup);
            dup.setData(dDup); // 旧实现：同一数据叠两份监听
            repaintCount[0] = 0;
            dDup.fireChanged();
            assert repaintCount[0] == 1 : "同数据重复 setData 只应挂一份监听, got " + repaintCount[0];
            dup.setData(null);
            assert dup.getChartData() == null : "setData(null) 应清空数据";
            repaintCount[0] = 0;
            dDup.fireChanged();
            assert repaintCount[0] == 0 : "setData(null) 后应解挂监听";
            render(dup); // data=null 绘制安全（空白）

            // ⑪ W16-T4 组件级色板覆写（非 AstChart 自建口，优先级叙事对齐基类：数据级>
            //     组件级>主题）：覆写槽位生效 + null 槽回落 + 换主题保留 + AA 逐槽位 + clearPalette
            {
                AstFunnel fp = new AstFunnel(sample());
                fp.setSize(280, 240);
                Color custom11 = new Color(0x123456);
                Color def111 = fp.palette.seriesColor(1);   // 默认表槽 1（覆写前采样）
                fp.setPalette(custom11, null);
                assert fp.isPaletteOverridden() : "setPalette 后覆写应生效";
                BufferedImage im11 = render(fp);
                Rectangle top11 = fp.lastLayers.get(0);
                Rectangle sec11 = fp.lastLayers.get(1);
                assert colorNear(im11, top11.x + top11.width / 4, top11.y + top11.height / 2,
                        custom11, 40) : "覆写后顶层应为自定义槽色（1/4 探针避标签墨）";
                assert colorNear(im11, sec11.x + sec11.width / 4, sec11.y + sec11.height / 2,
                        def111, 40) : "null 槽应回落主题默认表槽色";
                // AA 逐槽位：paint 内部标签经 pickTextColorForBg 取色，覆写任意槽位色同函数保证
                for (int i = 0; i < org.swelement.chart.ChartPalette.SIZE; i++) {
                    Color slot11 = fp.paletteForTest().seriesColor(i);
                    assertContrast(org.swelement.core.ElementTheme.pickTextColorForBg(slot11),
                            slot11, "funnel 覆写槽 " + i, 4.5f);
                }
                // 换主题保留覆写（updateTheme 重解析默认表、覆写字段不动——AstBarChart ⑩ 同形态）
                String saved11 = org.swelement.core.theme.ThemeManager.getCurrent().getName();
                try {
                    org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                    Color dark111 = org.swelement.chart.ChartPalette.resolve(
                            org.swelement.core.theme.ThemeManager.getCurrent()).seriesColor(1);
                    im11 = render(fp);
                    top11 = fp.lastLayers.get(0);
                    sec11 = fp.lastLayers.get(1);
                    assert colorNear(im11, top11.x + top11.width / 4, top11.y + top11.height / 2,
                            custom11, 40) : "换主题后组件级覆写应保留";
                    assert colorNear(im11, sec11.x + sec11.width / 4, sec11.y + sec11.height / 2,
                            dark111, 40) : "null 槽应随新主题回落新默认表";
                } finally {
                    org.swelement.core.theme.ThemeManager.setCurrent(saved11);
                }
                im11 = render(fp);
                top11 = fp.lastLayers.get(0);
                assert colorNear(im11, top11.x + top11.width / 4, top11.y + top11.height / 2,
                        custom11, 40) : "还原主题后覆写仍生效";
                // clearPalette 回默认表
                fp.clearPalette();
                assert !fp.isPaletteOverridden() : "clearPalette 后覆写应清除";
                im11 = render(fp);
                top11 = fp.lastLayers.get(0);
                assert colorNear(im11, top11.x + top11.width / 4, top11.y + top11.height / 2,
                        org.swelement.chart.ChartPalette.resolve(theme()).seriesColor(0), 40)
                        : "clearPalette 后应回主题默认表";
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        // ⑩ W6 批次 B 段点击钉（T3）：正钉（Robot 左键单击探针命中段中心 → 恰派发一次，
        //     段序与 stageAt 探针一致）+ 反钉1 段间空隙（LAYER_GAP 带）不派发 + 反钉2 右键
        //     不派发 + 反钉3 拖拽（±40px release）不派发。真窗（JFrame+pack 宿主，Wave5 T1
        //     教训：裸 JPanel 不触发 notify）+ Robot 原生点击（AstChart ⑬ 先例形态，经
        //     AstHeatmap 矩阵件共用 helper——本件不继承 AstChart）；命中段由 4px 网格探针经
        //     stageAt 定位（不写死坐标）；finally 停泊光标（selfCheckParkCursor 纪律——
        //     防残留位注入后续真窗探针，门禁防 flake）。headless / Robot 不可用环境跳过。
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            java.awt.Robot robot10 = null;
            try {
                robot10 = new java.awt.Robot();
            } catch (java.awt.AWTException e) {
                System.out.println("AstFunnel click pin skipped: Robot unavailable (" + e + ")");
            }
            if (robot10 != null) {
                boolean animPrev10 = org.swelement.core.Animator.isAnimationsEnabled();
                javax.swing.JFrame pinFrame10 = null;
                try {
                    org.swelement.core.Animator.setAnimationsEnabled(false); // enter 直接落终值——几何确定
                    robot10.setAutoDelay(40);
                    AstFunnel pin10 = new AstFunnel(sample());
                    pin10.setSize(280, 240);
                    pinFrame10 = AstHeatmap.selfCheckMatrixHostFrame(pin10);
                    for (int i = 0; i < 20 && !pin10.isShowing(); i++) AstChart.pumpEdt();
                    assert pin10.isShowing() : "⑩ 宿主窗应完成显示";
                    robot10.waitForIdle();
                    for (int i = 0; i < 5; i++) { AstChart.pumpEdt(); AstChart.nap(20); } // 首轮屏上 paint 沉降（lastLayers 就绪）
                    // 网格探针：4px 步进扫 stageAt 找首个命中段 → 该段矩形中心为点击点
                    int probe10 = -1;
                    for (int y = 0; y < pin10.getHeight() && probe10 < 0; y += 4) {
                        for (int x = 0; x < pin10.getWidth(); x += 4) {
                            if (pin10.stageAt(new Point(x, y)) >= 0) { probe10 = pin10.stageAt(new Point(x, y)); break; }
                        }
                    }
                    assert probe10 >= 0 : "⑩ 网格探针应找到命中段";
                    Rectangle seg10 = pin10.lastLayers.get(probe10);
                    final int hitX10 = seg10.x + seg10.width / 2;
                    final int hitY10 = seg10.y + seg10.height / 2;
                    final java.util.List<Integer> hits10 = java.util.Collections.synchronizedList(
                            new java.util.ArrayList<Integer>());
                    final java.util.function.Consumer<Integer> held10 =
                            new java.util.function.Consumer<Integer>() {
                                public void accept(Integer stage) { hits10.add(stage); }
                            };
                    pin10.addStageClickListener(held10);
                    // 正钉：命中段中心左键单击 → 恰派发一次，段序与探针一致
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin10, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩ 正钉 Robot 点击应执行";
                    for (int i = 0; i < 25 && hits10.size() < 1; i++) { AstChart.pumpEdt(); AstChart.nap(20); }
                    assert hits10.size() == 1 : "⑩ 正钉：段点击应恰派发一次, got " + hits10.size();
                    assert hits10.get(0).intValue() == probe10
                            : "⑩ 正钉：派发段序应与探针一致, got " + hits10.get(0) + " exp " + probe10;
                    // 反钉1：段间空隙（首段底与次段顶之间的 LAYER_GAP 带中点）→ 不派发
                    Rectangle top10 = pin10.lastLayers.get(0);
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin10,
                            pin10.getWidth() / 2, top10.y + top10.height + LAYER_GAP / 2,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑩ 反钉1 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉1：段间空隙点击不应派发, got " + hits10.size();
                    // 反钉2：右键（BUTTON3）命中段 → 不派发
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin10, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 0, 0)
                            : "⑩ 反钉2 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉2：右键点击不应派发, got " + hits10.size();
                    // 反钉3（W6 T3，评审 Important#2 口径）：press 后拖出 40px 再 release → 不派发
                    int dragDx10 = hitX10 + 40 < pin10.getWidth() - 4 ? 40 : -40;
                    assert AstHeatmap.selfCheckMatrixRobotClick(robot10, pin10, hitX10, hitY10,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, dragDx10, 0)
                            : "⑩ 反钉3 Robot 拖拽应执行";
                    for (int i = 0; i < 5; i++) AstChart.pumpEdt();
                    assert hits10.size() == 1 : "⑩ 反钉3：拖拽释放不应派发, got " + hits10.size();
                } finally {
                    if (pinFrame10 != null) {
                        AstChart.selfCheckParkCursor(robot10, pinFrame10); // 光标停左下角（AstChart ⑬ 纪律）
                        pinFrame10.dispose();
                    }
                    org.swelement.core.Animator.setAnimationsEnabled(animPrev10);
                }
            }
        }
        System.out.println("AstFunnel self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("访问", "咨询", "下单"));
        d.addSeries(new org.swelement.chart.Series("F", 100d, 60d, 30d));
        return d;
    }

    private static BufferedImage render(AstFunnel c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c, 40)) n++;
        return n;
    }

    /**
     * 自检入口：确保默认主题后对两阶段样例执行 {@link #selfCheck}。
     */
    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        ChartData d = new ChartData(java.util.Arrays.asList("访问", "咨询"));
        d.addSeries(new org.swelement.chart.Series("F", 100d, 60d));
        new AstFunnel(d).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 图形近似件直挂 AstDisplayComponent（不挂 AstChart），基类声明不覆盖，须各自声明。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }
}
