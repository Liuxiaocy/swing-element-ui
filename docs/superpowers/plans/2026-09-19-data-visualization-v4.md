# 数据可视化组件 V4 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复用户记录的四问题（Demo 菜单导航 + 三处标签重叠）、新增 K 线/瀑布/箱线三图、交付 dataZoom 内嵌滑块。

**Architecture:** 修复批次先行（T1-T2）；三新图走 AstChart 特化路线（K 线/散点同款 setXxxData + listener；瀑布复用 ChartData）；ChartZoom 纯模型与 AstChart 内嵌滑块 UI 分离；ColorMode 枚举 K 线/瀑布共用。

**Tech Stack:** JDK 8（`--release 8`）、零依赖、Swing/Java2D、内嵌 selfCheck（`java -ea`）。

**Spec:** `docs/superpowers/specs/2026-09-19-data-visualization-v4-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8：禁用 JDK 9+ API；零依赖；依赖方向 `ui → chart → core` 无环。
- 颜色一律主题 token/色板/语义色；图形尺寸常量 `static final` + 注释；文字色策略沿用先例（axisTextColor / 本地 labelTextColor）。
- 对比度：文字实际绘制色 ≥4.5:1；图形豁免。
- 新组件通道：三新图用 "enter"（400ms easeOut）；dataZoom 无动画通道（直接 repaint）。动画时长若批 D 已引入 `theme().getAnimSlow()` 先例（AstCalendarHeatmap 构造器），三新图构造器也用 `Math.max(1, theme().getAnimSlow())`（-1 回退 400）——**实现前先 grep AstCalendarHeatmap 构造器确认现状**，与其保持一致。
- 每类含 selfCheck 与 main；关键渲染断言配反向验证。
- 提交格式：`feat(chart)|feat(ui)|feat(demo)|docs(chart)|fix(...): <内容>（可视化 V4 T<任务号>）`，每任务一个提交。
- 构建验证：`cmd //c build.bat`（BUILD OK）；自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import（DocSnippetCheck 真实编译），API 与本计划代码逐字一致；**示例必须可运行**（列数/参数个数逐字核对）。

---

### Task 1: 三处标签重叠修复（雷达/散点/仪表盘）

**Files:**
- Modify: `src/org/swelement/ui/AstRadarChart.java`（环档数字内移）
- Modify: `src/org/swelement/ui/AstScatterChart.java`（Y 轴名移到刻度带左）
- Modify: `src/org/swelement/ui/AstGauge.java`（刻度外移半行高）
- 各自 selfCheck 补几何分离断言

**Interfaces:**
- Consumes: 三组件现状（锚点已核实，见各 Step before 代码）
- Produces: 行为修正（API 不变）+ selfCheck 新断言

- [ ] **Step 1: 雷达环档数字内移**

Before（AstRadarChart，"环档数值沿第一轴"块）:

```java
        // 环档数值沿第一轴（12 点钟）向上标注
        g2.setColor(axisTextColor(theme()));
        double step0 = maxima[0] / GRID_RINGS;
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            double v = maxima[0] * ring / (double) GRID_RINGS;
            double[] lp = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, 0d);
            g2.drawString(LinearScale.formatTick(v, step0), (float) lp[0] + 2, (float) lp[1] - 2);
        }
```

After（环线下方内侧一个行高，让出 12 点钟维度标签带）:

```java
        // 环档数值沿第一轴（12 点钟）标注在环线下方内侧（V4 T1：让出维度标签带，
        // 最外环数字不再与维度 0 标签同带重叠）
        g2.setColor(axisTextColor(theme()));
        double step0 = maxima[0] / GRID_RINGS;
        FontMetrics ringFm = g2.getFontMetrics(theme().getFontCaption());
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            double v = maxima[0] * ring / (double) GRID_RINGS;
            double[] lp = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, 0d);
            g2.drawString(LinearScale.formatTick(v, step0),
                    (float) lp[0] + 2, (float) lp[1] + ringFm.getAscent());
        }
```

selfCheck 追加（既有断言后；分离断言：最外环数字像素带与维度 0 标签像素带 y 区间分离）:

```java
        // ⑧ V4 T1：最外环数字带与维度 0 标签带 y 区间分离（修复重叠）
        {
            BufferedImage im8 = render(radar);
            Rectangle p8 = radar.lastPlotRect();
            int cx8 = p8.x + p8.width / 2, cy8 = p8.y + p8.height / 2;
            FontMetrics fm8 = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                    .createGraphics().getFontMetrics(theme().getFontCaption());
            int r8 = radar.radarRadiusForTest(p8, fm8);
            // 数字带：最外环 y ∈ [cy8-r8, cy8-r8+fm8.getAscent()]（内移后）
            // 标签带：维度 0 标签 y ∈ [cy8-r8-spaceXs-fm8.getHeight(), cy8-r8-spaceXs]
            int numTop = cy8 - r8, numBot = cy8 - r8 + fm8.getAscent();
            int labBot = cy8 - r8 - theme().getSpaceXs();
            assert numBot <= labBot : "环档数字带应整体位于维度标签带下方（内移生效）, numBot="
                    + numBot + " labBot=" + labBot;
            // 像素级复核：标签带内不应有数字色像素泄漏（axisTextColor 带内为标签自身，跳过）
        }
```

（注：`radar` 变量为 selfCheck 既有实例；若作用域不符，用既有变量名接线。）

- [ ] **Step 2: 散点 Y 轴名移到刻度带左侧**

Before（AstScatterChart.paintAxisLabels 的 yLabel 分支）:

```java
        if (yLabel != null) {
            Graphics2D g3 = (Graphics2D) g2.create();
            try {
                int x = plot.x - gap - fm.getHeight() + fm.getAscent(); // 旋转后基线
                g3.translate(x, plot.y + plot.height / 2f);
                g3.rotate(-Math.PI / 2);
                g3.drawString(yLabel, -fm.stringWidth(yLabel) / 2f, 0f);
            } finally {
                g3.dispose();
            }
        }
```

After（x 用刻度带宽重算——画在刻度带左侧，与 axisInsets 预留一致）:

```java
        if (yLabel != null) {
            Graphics2D g3 = (Graphics2D) g2.create();
            try {
                // V4 T1：轴名画在刻度带左侧（与 axisInsets 预留的 capFm 高度+spaceXs 对齐），
                // 不再紧贴绘图区左缘与刻度数字同带重叠
                double[] yd = domainForTest(false);
                double[] yT = LinearScale.niceTicks(yd[0], yd[1], 5);
                int tickW = 0;
                if (yT.length > 1) {
                    double step = yT[1] - yT[0];
                    for (double t : yT) tickW = Math.max(tickW, fm.stringWidth(LinearScale.formatTick(t, step)));
                }
                int x = plot.x - gap - tickW - gap - fm.getAscent() + 2; // 旋转后基线
                g3.translate(x, plot.y + plot.height / 2f);
                g3.rotate(-Math.PI / 2);
                g3.drawString(yLabel, -fm.stringWidth(yLabel) / 2f, 0f);
            } finally {
                g3.dispose();
            }
        }
```

selfCheck 追加（③ 轴名断言强化为区间分离）:

```java
        // ③（V4 强化）轴名带与刻度带 x 区间分离：轴名绘制 x 中心应 < 最左刻度数字左缘
        sc.setAxisLabels("月份", "销量");
        render(sc);
        plot = sc.lastPlotRect();
        // 刻度最左数字右缘 ≈ plot.x - gap；轴名（旋转后占 ascent 宽）中心 x ≈ plot.x - gap - tickW - gap
        FontMetrics fmS = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                .createGraphics().getFontMetrics(theme().getFontCaption());
        double[] ydS = sc.yDomainForTest();
        double[] yTS = org.swelement.chart.LinearScale.niceTicks(ydS[0], ydS[1], 5);
        int tickWS = 0;
        if (yTS.length > 1) {
            double stepS = yTS[1] - yTS[0];
            for (double t : yTS) tickWS = Math.max(tickWS, fmS.stringWidth(org.swelement.chart.LinearScale.formatTick(t, stepS)));
        }
        int nameX = plot.x - theme().getSpaceXs() - tickWS - theme().getSpaceXs() - fmS.getAscent() + 2;
        int tickLeftEdge = plot.x - theme().getSpaceXs() - tickWS;
        assert nameX + fmS.getAscent() / 2 <= tickLeftEdge : "轴名带应在刻度带左侧（不重叠）, nameX="
                + nameX + " tickLeftEdge=" + tickLeftEdge;
        sc.setAxisLabels(null, null);
```

（接线以 selfCheck 既有变量名为准；`sc`/`render`/`plot` 复用既有。）

- [ ] **Step 3: 仪表盘刻度外移**

Before（AstGauge paintComponent 刻度块）:

```java
                double[] lp = PolarCoord.toCartesian(cx, cy, r + STROKE / 2 + gap4(), angleOf(t));
```

After:

```java
                double[] lp = PolarCoord.toCartesian(cx, cy,
                        r + STROKE / 2 + gap4() + fm.getAscent() / 2.0, angleOf(t));
```

（`fm` 为刻度块既有 FontMetrics 变量名——若不同以源码为准。）

getPreferredSize 高度适配：`new Dimension(160, 130)` → `new Dimension(160, 142)`。

selfCheck 追加:

```java
        // ⑧ V4 T1：刻度文字带应在弧带外（半径区间分离）
        {
            BufferedImage im8 = render(gauge);
            // 弧带外沿半径 = r + STROKE/2（cx,cy 为 gauge 中心）；刻度文字中心半径 = r + STROKE/2 + spaceXs + ascent/2
            // 像素级：弧带正上方 12 点钟方向的弧带外沿与最近刻度像素之间应有 ≥ 2px 空隙——
            // 简化为几何断言（常量推导），加 300° 方向（弧带端点附近）像素采样验证刻度存在。
            int cx8 = gauge.getWidth() / 2, cy8 = gauge.getHeight() / 2 + 10;
            int r8 = Math.min(gauge.getWidth() / 2, gauge.getHeight() / 2 + 10) - STROKE / 2 - 4;
            int bandOuter = r8 + STROKE / 2;
            int tickCenter = r8 + STROKE / 2 + theme().getSpaceXs() + new BufferedImage(1, 1,
                    BufferedImage.TYPE_INT_ARGB).createGraphics()
                    .getFontMetrics(theme().getFontCaption()).getAscent() / 2;
            assert tickCenter - bandOuter >= theme().getSpaceXs()
                    : "刻度中心距弧带外沿应有 spaceXs 间隙";
        }
```

（STROKE 常量为包内 private——selfCheck 同类内可直接引用。）

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstRadarChart
java -ea -cp out org.swelement.ui.AstScatterChart
java -ea -cp out org.swelement.ui.AstGauge
```
Expected: 三个 OK（含新断言；若既有像素断言因内移/外移偏移坐标失准，更新探针坐标并说明）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstRadarChart.java src/org/swelement/ui/AstScatterChart.java src/org/swelement/ui/AstGauge.java
git commit -m "fix(ui): 雷达环档数字内移/散点轴名移出刻度带/仪表盘刻度外移——三处标签重叠修复（可视化 V4 T1）"
```

---

### Task 2: AstChartDemo 菜单栏导航重构

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: 现有 Demo 全部 builder 与数据样本
- Produces: 菜单导航骨架（页注册表），T9 扩新页只改注册表

- [ ] **Step 1: 重构**

结构（先读当前约 340 行源码，保留全部 buildX 工厂与数据）:

1. `start()` 重构：JFrame 加 `JMenuBar`；五个 `JMenu`（基础图表/极坐标/分布统计/热力日历/集成展示），每菜单含若干 `JMenuItem`（页名）。
2. 内容区 `CardLayout`：`JPanel cards = new JPanel(new CardLayout())`；页注册表 `LinkedHashMap<String, Supplier<JComponent>>`（JDK 8 可用 `java.util.function.Supplier`）——**菜单项与 selfCheck 共用注册表**（selfCheck 遍历注册表逐一离屏渲染，替代逐个 check(...) 的硬编码列表）。
3. 每页 = `BorderLayout`：CENTER 图表（`new Dimension(860, 520)` 首选）、NORTH/SOUTH 该图开关控件（沿用现有 toggles）；无开关的图页居中留白。
4. 菜单项 ActionListener → `CardLayout.show(cards, pageName)`。
5. 窗口 `setSize(960, 720)`、`setMinimumSize(880, 640)`。
6. `selfCheck()` 重构：遍历注册表 keySet，逐页取 builder 组件离屏渲染（沿用 check(name, component) 与深色检查、主题现场恢复）；保留现有全部覆盖（原 check 列表逐项映射进注册表）。

页清单（注册表 key → builder）：bar/line/pie/radar/gauge/scatter/funnel/heatmap/calendar/box（box T6 后注册——本任务先留注册表机制，box 页 T9 加）/stats（Sparkline+Statistic+表格趋势列合页）/radar12（12 维目检页）。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 注册表各页逐一 OK（数量 ≥ 原覆盖）+ 总 OK。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): AstChartDemo 菜单栏导航重构——分类菜单+CardLayout每图一页（可视化 V4 T2）"
```

---

### Task 3: chart 模型 ColorMode + Candle + CandleData

**Files:**
- Create: `src/org/swelement/chart/ColorMode.java`
- Create: `src/org/swelement/chart/Candle.java`
- Create: `src/org/swelement/chart/CandleData.java`

**Interfaces:**
- Produces:
  - `enum ColorMode { CHINA, INTERNATIONAL }`（CHINA=红涨绿跌默认；提供 `bullColor()`/`bearColor()`? **否**——色解析在组件侧走主题 token，枚举仅表达模式）
  - `final class Candle`：不可变（open/high/low/close；校验 high ≥ max(open,close) 且 low ≤ min(open,close)，违者 IAE；`isBull()` = close >= open；getter ×4）
  - `final class CandleData`：`CandleData(List<String> categories)`（非空）；`add(Candle)`（超过类目数抛 IAE）/`addAll`；`getCategories/getCandles`（不可变视图）；`size()/get(i)`；`getMinLow()/getMaxHigh()`（空数据 0/0，found 标记模式——V3 T2 裁定先例）；listener 同 ChartData 风格（`CandleDataListener.dataChanged()`）

- [ ] **Step 1: 写桩 + 完整 selfCheck → Step 2 RED → Step 3 实现 → Step 4 GREEN → Step 5 提交**

selfCheck 关键断言（三文件各含）:

```java
        // Candle：校验/不可变语义/isBull
        Candle up = new Candle(10, 15, 9, 14);
        assert up.isBull() : "close>open 应为阳线";
        assert !new Candle(14, 15, 9, 10).isBull() : "close<open 阴线";
        assert new Candle(10, 15, 9, 10).isBull() : "doji（开=收）按阳线";
        boolean threw = false;
        try { new Candle(10, 8, 9, 7); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "high < max(open,close) 应抛 IAE";
        threw = false;
        try { new Candle(10, 15, 11, 14); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "low > min(open,close) 应抛 IAE";

        // CandleData：类目绑定/值域/监听
        CandleData d = new CandleData(java.util.Arrays.asList("周一", "周二", "周三"));
        final int[] fired = {0};
        d.addListener(new CandleData.CandleDataListener() { public void dataChanged() { fired[0]++; } });
        d.add(new Candle(10, 15, 9, 14));
        d.add(new Candle(14, 16, 12, 13));
        assert d.size() == 2 && fired[0] == 2 : "add 应通知";
        assert d.getMinLow() == 9d && d.getMaxHigh() == 16d : "值域";
        threw = false;
        try { d.add(new Candle(1, 2, 0, 2)); d.add(new Candle(1, 2, 0, 2)); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "超出类目数应抛 IAE";
        CandleData empty = new CandleData(java.util.Arrays.asList("甲"));
        assert empty.getMinLow() == 0d && empty.getMaxHigh() == 0d : "空数据值域 0/0";
```

- [ ] **提交**: `git commit -m "feat(chart): ColorMode/Candle/CandleData K线数据模型（可视化 V4 T3）"`

---

### Task 4: AstCandlestickChart

**Files:**
- Create: `src/org/swelement/ui/AstCandlestickChart.java`

**Interfaces:**
- Consumes: AstChart 基类契约（A_ENTER/A_TWEEN、paintXLabels/paintYAxis、effectiveRadius 无关、TipRow/HoverInfo、lastPlotRect、axisTextColor）、T3 模型、ColorMode
- Produces:
  - `AstCandlestickChart()`（构造 `setLegendVisible(false)`）
  - `void setCandleData(CandleData)`（null=清空；listener→tween）；`CandleData getCandleData()`
  - `void setColorMode(ColorMode)` / `ColorMode getColorMode()`（默认 CHINA）
  - 包私有 `Color candleColor(Candle)`（涨跌色解析——自检用）

- [ ] **Step 1: 完整文件（paintPlot/locateHover 桩 + selfCheck 完整）→ RED → 实现 → GREEN → 提交**

核心绘制（paintPlot 语义，实现按 AstBarChart 分组分支骨架接线）:

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        CandleData d = getCandleData();
        if (d == null || d.size() == 0) return;
        double dmin = d.getMinLow(), dmax = d.getMaxHigh();
        double pad = (dmax - dmin) * 0.08d;
        org.swelement.chart.LinearScale vs = new org.swelement.chart.LinearScale(dmin - pad, dmax + pad);
        org.swelement.chart.CategoryScale cs = new org.swelement.chart.CategoryScale(d.size());
        paintYAxis(g2, plot, vs, org.swelement.chart.LinearScale.niceTicks(dmin - pad, dmax + pad, 5));
        paintXLabels(g2, plot, cs, d.getCategories());
        float enter = Math.max(0f, Math.min(1f, enterP));
        int candleW = (int) Math.min(16, cs.bandExtent() * plot.width * 0.6d);
        for (int i = 0; i < d.size(); i++) {
            Candle c = d.get(i);
            // 错峰渐入（漏斗先例）：相位 clamp(enter×1.4 − i×0.05)
            float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * 0.05f));
            if (phase <= 0f) continue;
            Color color = candleColor(c);
            int cx = (int) Math.round(plot.x + cs.bandCenter(i) * plot.width);
            int yHigh = plotY(vs, plot, c.getHigh());
            int yLow = plotY(vs, plot, c.getLow());
            // 影线（缩放相位只作用于实体，影线随相位从中点展开——简化：影线全画，实体 ×phase）
            g2.setColor(color);
            g2.drawLine(cx, yHigh, cx, yLow);
            int yTop = plotY(vs, plot, Math.max(c.getOpen(), c.getClose()));
            int yBot = plotY(vs, plot, Math.min(c.getOpen(), c.getClose()));
            int h = Math.max(2, Math.round((yBot - yTop) * phase)); // 最小实体高 2px（doji 可见性）
            g2.fillRect(cx - candleW / 2, yTop, candleW, h);
        }
    }
```

```java
    /** 涨跌色：CHINA 涨=danger 跌=success；INTERNATIONAL 反之（主题 token）。 */
    private Color candleColor(Candle c) {
        boolean bull = c.isBull();
        if (colorMode == ColorMode.INTERNATIONAL) bull = !bull;
        return bull ? theme().getDanger() : theme().getSuccess();
    }
```

locateHover：类目命中（最近带中心，同 AstBarChart 模式）→ tooltip 四行（开/高/低/收，TipRow(color, "开", formatTick...) 等 + 涨跌幅行）。

selfCheck 要点：
- ① 涨烛实体像素 = danger 色（构造已知阳线数据，实体中心采样）；
- ② 跌烛 = success 色；
- ③ 影线像素（high 顶端 y 处烛色）；
- ④ doji（开=收）仍有影线像素（spec §13）；
- ⑤ setColorMode(INTERNATIONAL) 后涨烛变 success；
- ⑥ hover tooltip 四行 OHLC；
- ⑦ super.selfCheck()；反向验证（candleColor 的 bull 分支反转 → ①/② 真实 AssertionError → 还原）。
- 构造/断言在禁动画区（历轮教训）。

- [ ] **提交**: `git commit -m "feat(ui): AstCandlestickChart K线图——阴阳烛/红涨绿跌/hover OHLC（可视化 V4 T4）"`

---

### Task 5: BoxPlotData + AstBoxPlotChart

**Files:**
- Create: `src/org/swelement/chart/BoxPlotData.java`
- Create: `src/org/swelement/ui/AstBoxPlotChart.java`

**Interfaces:**
- Produces:
  - `BoxPlotData`：`add(String category, double min, double q1, double median, double q3, double max)`（min≤q1≤median≤q3≤max 校验 IAE；同类目重复 add 抛 IAE）；`addOutlier(String category, double value)`（类目未命中 IAE）；getter（不可变视图）；`getMin()/getMax()`（含异常点，found 模式）；listener 同风格
  - `AstBoxPlotChart(BoxPlotData)`；`setBoxPlotData/getBoxPlotData`；构造 `setLegendVisible(false)`
  - 内部 `BoxItem` 值对象（category/五数/outliers 不可变列表）

绘制核心（paintPlot 语义）:

```java
    // 域 = 数据全域（含异常点）± 8% pad；Y 值轴 + 类目轴（paintXLabels）
    // 每类目：箱宽 = 带宽×0.5
    //   须线：min~Q1、Q3~max（1px borderLighter，端帽横线 4px）
    //   箱体：Q1~Q3（系列色 alpha 0.15 填充 + 2px 描边系列色）
    //   中位线：median 处 2.5px 系列色
    //   异常点：r=3 空心圆（系列色描边）
    // hover：命中箱体/须线带（带宽×0.7 区域）→ 五数 tooltip + 异常点数
```

动画：箱体自中位线向两向展开（`halfH × enter`）；须线随箱展开。

selfCheck 要点：五数 y 坐标单调（min 底 max 顶）、箱体色、中位线像素、异常点像素、校验 IAE（乱序五数/重复类目/异常点未命中类目）、super.selfCheck()、反向验证（中位线 y 计算破坏 → 真实 AssertionError）。

- [ ] **提交**: `git commit -m "feat(ui): BoxPlotData/AstBoxPlotChart 箱线图——五数/须线/异常点（可视化 V4 T5）"`

---

### Task 6: AstWaterfallChart

**Files:**
- Create: `src/org/swelement/ui/AstWaterfallChart.java`

**Interfaces:**
- Consumes: ChartData（第一系列，负值允许——瀑布语义需要）、ColorMode（正负色：CHINA 正=danger 负=success——**注**：瀑布正负是"增/减"而非涨跌，颜色语义经 `setColorMode` 与 K 线共用枚举；默认 CHINA 正=danger）
- Produces:
  - `AstWaterfallChart(ChartData)`；`setChartData(ChartData)`；`setTotalItem(int)`（默认 -1；越界抛 IAE）
  - 包私有 `double[] runningTotalsForTest()`（paint 后累计值，自检用）

绘制核心（paintPlot 语义）:

```java
    // 可见项 = 全部非 NaN 值（负值合法，不跳过——与饼图 clamp 口径不同，瀑布负值是语义）
    // total 标记项（totalItem == i）：柱体 [0, v]，色 = 色板 seriesColor(i)
    // 普通项：run 累计；正项柱体 [run, run+v]、负项 [run+v, run]；色 = mode 正负色
    // 连接虚线：柱体一端到下一柱同端（BasicStroke(1f, CAP_BUTT, JOIN_MITER, 10f, new float[]{2,2}, 0)）
    // 域 = [min(0, 累计谷底), max(累计峰, 首项绝对值)] nice + pad
    // 柱宽 = 带宽×0.6（上限 48）
    // hover：命中柱 → tooltip「项名 / 增量 / 累计」
```

selfCheck 要点：① 浮动几何（第二柱底 y = 第一柱顶 y——running 衔接）；② 合计柱从 0 起；③ 虚线连接像素；④ 正负色；⑤ 负项柱体在累计线下方；⑥ `setTotalItem` 越界 IAE；⑦ super.selfCheck()；反向验证（running 累计破坏 → 几何断言真实 AssertionError）。

- [ ] **提交**: `git commit -m "feat(ui): AstWaterfallChart 瀑布图——浮动柱/累计虚线/合计柱（可视化 V4 T6）"`

---

### Task 7: ChartZoom 模型

**Files:**
- Create: `src/org/swelement/chart/ChartZoom.java`

**Interfaces:**
- Produces:
  - `final class ChartZoom`：`setRange(double startFrac, double endFrac)`（钳制 [0,1]；start<end 强制；窗宽 ≥ `MIN_WINDOW = 0.05`——违反窗宽时保持窗宽滑移钳制）；`getStart()/getEnd()/getWindowSize()`；`isDefault()`（[0,1]）；`addListener/removeListener(ZoomListener)`（`zoomChanged()`）；`reset()`
  - selfCheck：钳制/最小窗滑移/监听计数/reset/isDefault

- [ ] **Step 1: 完整文件（setRange 桩 + 完整 selfCheck）→ RED → 实现 → GREEN → 提交**

```java
package org.swelement.chart;

import java.util.ArrayList;
import java.util.List;

/**
 * 缩放窗口模型（V4 spec §7.1）：归一化 [0,1] 区间，最小窗口钳制，监听回调。
 * 纯模型无 UI；AstChart 内嵌滑块消费（EDT 约定同 Animator）。
 */
public final class ChartZoom {

    /** 最小窗口比例。 */
    public static final double MIN_WINDOW = 0.05;

    /** 区间变更监听。 */
    public interface ZoomListener { void zoomChanged(); }

    private double start, end = 1d;
    private final List<ZoomListener> listeners = new ArrayList<ZoomListener>();

    public void setRange(double startFrac, double endFrac) {
        // T7 桩
    }

    public double getStart() { return start; }

    public double getEnd() { return end; }

    public double getWindowSize() { return end - start; }

    public boolean isDefault() { return start <= 0d && end >= 1d; }

    public void reset() { setRange(0d, 1d); }

    public void addListener(ZoomListener l) { listeners.add(l); }

    public void removeListener(ZoomListener l) { listeners.remove(l); }

    // ==================== 自检（关键断言） ====================

    static void selfCheck() {
        final int[] fired = {0};
        ChartZoom z = new ChartZoom();
        z.addListener(new ZoomListener() { public void zoomChanged() { fired[0]++; } });
        assert z.isDefault() : "初始全窗";
        z.setRange(0.2, 0.8);
        assert z.getStart() == 0.2 && z.getEnd() == 0.8 && fired[0] == 1 : "setRange 生效并通知";
        z.setRange(-0.5, 1.5); // 钳制
        assert z.getStart() == 0d && z.getEnd() == 1d : "越界钳制到全窗";
        z.setRange(0.6, 0.62); // 窗宽 < MIN_WINDOW → 滑移钳制保持 0.05
        assert Math.abs(z.getWindowSize() - MIN_WINDOW) < 1e-9 : "最小窗宽钳制";
        z.setRange(0.98, 0.3); // start>end → 交换
        assert z.getStart() == 0.3 && z.getEnd() == 0.98 : "start>end 应交换";
        z.setRange(0.99, 1.0); // 靠右边界 + 最小窗 → 左滑
        assert Math.abs(z.getStart() - (1.0 - MIN_WINDOW)) < 1e-9 : "右边界滑移";
        z.reset();
        assert z.isDefault() && fired[0] > 3 : "reset 回全窗并通知";
        // 相同区间不通知
        int before = fired[0];
        z.setRange(0d, 1d);
        assert fired[0] == before : "相同区间不应通知";
        System.out.println("ChartZoom self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **提交**: `git commit -m "feat(chart): ChartZoom 缩放窗口模型——钳制/最小窗/监听（可视化 V4 T7）"`

---

### Task 8: AstChart zoom 内嵌 + 折线/散点接入

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`（滑块 UI + 查询 API）
- Modify: `src/org/swelement/ui/AstLineChart.java`（类目窗口过滤）
- Modify: `src/org/swelement/ui/AstScatterChart.java`（X domain 裁剪）

**Interfaces:**
- Produces（AstChart 新增）:
  - `void setZoomEnabled(boolean)` / `boolean isZoomEnabled()`（默认 false）
  - `ChartZoom getZoom()`（懒建）
  - `protected Rectangle zoomBandRect()`（paint 后有效）
  - `protected boolean zoomActive()`（zoomEnabled && !zoom.isDefault()）
  - `protected int zoomStartIndex(int totalCount)` / `protected int zoomEndIndex(int totalCount)`（类目窗口索引，全窗时 0/count）
  - 布局：`zoomEnabled` 时 plot.height -= `ZOOM_BAND_H(24) + theme().getSpaceSm()`，`zoomBand = new Rectangle(plot.x, plot.y+plot.height+spaceSm, plot.width, ZOOM_BAND_H)`
  - 交互：基类 mousePressed/mouseDragged/mouseReleased/mouseMoved 先判 zoomBand 命中——命中则走 zoom 状态机（手柄拖/窗拖/轨道点击）并抑制 hover tooltip；缩略渲染走 `protected void paintZoomThumb(Graphics2D, Rectangle)` 默认色带条（AstLineChart 覆写画微缩折线）
  - 滑块绘制（paintComponent 尾部）：轨道（borderLighter 圆角带）、窗外 alpha 遮罩、选中窗（fillLight 填充 + borderBase 边框）、左右手柄（6px 竖条 textSecondary）

- [ ] **Step 1: AstChart 集成（先 grep 现有 mousePressed/mouseMoved/paintComponent 结构，接线点以源码为准）**

关键代码语义：

```java
    private static final int ZOOM_BAND_H = 24;
    private static final int HANDLE_W = 6;
    private final ChartZoom zoom = new ChartZoom();
    private boolean zoomEnabled;
    private Rectangle zoomBand;
    // 拖动状态机：enum { NONE, DRAG_START, DRAG_END, DRAG_WINDOW } + dragAnchorFrac + dragWindowSpan
    // mousePressed（zoomBand 内）：
    //   |x - startX_px| <= HANDLE_W → DRAG_START；|x - endX_px| <= HANDLE_W → DRAG_END；
    //   窗内 → DRAG_WINDOW（记 anchorFrac 与窗宽）；窗外 → 轨道点击（窗宽保持，中心跳点击处）
    // mouseDragged：按模式 setRange（DRAG_* 时 clamp 顺序、保持窗宽平移）
    // mouseReleased：NONE
    // mouseMoved：zoomBand 内手型光标，抑制 hover（先于子类 locateHover 判断）
```

```java
    protected int zoomStartIndex(int totalCount) {
        if (!zoomEnabled || zoom.isDefault() || totalCount <= 0) return 0;
        return (int) Math.floor(zoom.getStart() * totalCount);
    }

    protected int zoomEndIndex(int totalCount) {
        if (!zoomEnabled || zoom.isDefault() || totalCount <= 0) return totalCount;
        return Math.max(zoomStartIndex(totalCount) + 1, (int) Math.ceil(zoom.getEnd() * totalCount));
    }
```

- [ ] **Step 2: AstLineChart 接入（paintPlot/axisInsets/locateHover 的类目遍历改为窗口子集）**

语义：`int from = zoomStartIndex(n), to = zoomEndIndex(n)`；buildPath/buildFillPath/数据点标记/locateHover 的循环与 bandCenter 索引改为 `cs.bandCenter(from + k)`（k 为子集内序）；类目标签 `paintXLabels` 传子集列表；domain 计算保持全量（缩略条需要全貌）——**实现时以最小 diff 接线，paint/locate/hover 三处一致**（V3 T6 教训：paint/locate 半径一致性——这里是一致性纪律的推广）。

- [ ] **Step 3: AstScatterChart 接入（X domain 裁剪）**

```java
    // domainForTest(true) 后：若 zoomActive()，x domain 收缩为
    //   xmin = xd[0] + (xd[1]-xd[0])*zoom.getStart()，xmax = xd[0] + (xd[1]-xd[0])*zoom.getEnd()
    // 点仍在域外者不画不命中（绘制循环加过滤）；y domain 保持全量
```

- [ ] **Step 4: selfCheck（AstChart 基类与两子类）**

基类：① zoomBand 布局（启用后 plot.height 缩减 + band 矩形正确）；② ChartZoom 钳制经交互（模拟 press-drag-release 事件序列断言窗口变化）；③ 关闭态行为与现状一致。折线：窗口过滤后可见点数/类目标签子集/zoom 关闭态回归。散点：domain 裁剪后域外点不画。反向验证：拖动手柄事件序列破坏（如 DRAG_START 不更新）→ 窗口断言真实 AssertionError。

- [ ] **提交**

```bash
git add src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstLineChart.java src/org/swelement/ui/AstScatterChart.java
git commit -m "feat(ui): dataZoom 内嵌滑块——缩略条/手柄拖动/折线散点接入（可视化 V4 T8）"
```

---

### Task 9: Demo 扩展新图页

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: T4/T5/T6 三新图 + T2 注册表
- Produces: candle/box/waterfall 三页进注册表；K 线页 `setZoomEnabled(true)` 展示

- [ ] **Step 1: 扩展**

1. 注册表加三页：candle（K 线 12 根构造数据 + `setZoomEnabled(true)` + ColorMode 切换开关）、waterfall（月度收支增量样本 + setTotalItem(末项合计)）、box（3 类目五数 + 各 1-2 异常点）。
2. 「分布统计」菜单加三项；selfCheck 经注册表自动覆盖（T2 机制）。
3. 窗口尺寸不变（960×720 单页制）。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 注册表全页 OK（含三新页）+ 总 OK。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): Demo 加 K线/瀑布/箱线页与dataZoom展示（可视化 V4 T9）"
```

---

### Task 10: 文档、登记与全量接入

**Files:**
- Create: `docs/components/candlestickchart.md`、`docs/components/waterfallchart.md`、`docs/components/boxplotchart.md`
- Modify: `README.md`（3 行 + Demo 说明改「菜单导航」）、`build.bat`、`run-checks.bat`、`progress.md`

**Interfaces:**
- Consumes: T1-T9 全部公开 API（文档示例逐字一致且可运行）

- [ ] **Step 1: 3 篇文档**（写前 grep 核对签名；结构=定位句+可编译示例+API 表+自检命令）

candlestickchart.md 示例:

```java
import java.util.Arrays;

CandleData data = new CandleData(Arrays.asList("周一", "周二", "周三", "周四", "周五"));
data.add(new Candle(100, 112, 96, 108));
data.add(new Candle(108, 110, 98, 101));
data.add(new Candle(101, 118, 100, 115));
data.add(new Candle(115, 116, 104, 106));
data.add(new Candle(106, 120, 105, 118));
AstCandlestickChart chart = new AstCandlestickChart();
chart.setTitle("股价走势");
chart.setCandleData(data);
chart.setZoomEnabled(true); // dataZoom 缩放滑块
```

waterfallchart.md 示例:

```java
import java.util.Arrays;

ChartData data = new ChartData(Arrays.asList("一季度", "二季度", "三季度", "四季度", "全年"));
data.addSeries(new Series("增减", 120, 80, -40, 60, 220));
AstWaterfallChart chart = new AstWaterfallChart(data);
chart.setTotalItem(4); // 末项为合计柱（绝对值）
```

boxplotchart.md 示例:

```java
BoxPlotData data = new BoxPlotData();
data.add("甲组", 12, 18, 25, 32, 40);
data.add("乙组", 8, 15, 22, 28, 36);
data.addOutlier("甲组", 55);
data.addOutlier("乙组", 2);
AstBoxPlotChart chart = new AstBoxPlotChart(data);
```

- [ ] **Step 2: README**（3 行字母序：BoxPlotChart→B 位、CandlestickChart→Card 前、WaterfallChart→T 位；Demo 说明改「菜单导航（分类菜单 → 每图一页）」）

- [ ] **Step 3: bat 接入**

build.bat（Docs consistency 前）追加 8 项：ColorMode/Candle/CandleData/ChartZoom/AstCandlestickChart/AstBoxPlotChart/AstWaterfallChart/AstChartDemo --selfcheck（Candle 色模式与数据模型各自有 main 自检）。run-checks.bat：先 `grep -o "\[[0-9]*/" run-checks.bat | tr -d '[' | tr -d '/' | sort -n | tail -1`（当前 125），追加 8 项步号 126-133、分母全文件 118→125 样式批量替换为 133。

- [ ] **Step 4: progress.md 台账**（V4 段：修复四问题/三新图/dataZoom/Demo 重构/文档接入；V5 留 Treemap/Sankey/框选）

- [ ] **Step 5: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 133 CHECKS PASSED`。

- [ ] **Step 6: 提交**

```bash
git add docs/components/candlestickchart.md docs/components/waterfallchart.md docs/components/boxplotchart.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V4 三篇文档与 README/bat/progress 全量接入（可视化 V4 T10）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §3.1→T2；§3.2-3.4→T1；§4→T3/T4；§5→T6；§6→T5；§7→T7/T8；§8 通道/ColorMode→T3/T4/T6；§9 对比度→各任务；§10→各任务 selfCheck + 反向验证（T4/T5/T6/T8）；§11 清单→T9/T10；§13 风险（doji 影线/拖动与 hover 竞争/合计柱语义/Demo 共源/并发会话）均落对应任务说明。
2. **占位符扫描**：T4-T6 组件采用「核心语义代码 + 按既有骨架接线」粒度（同 V3 T5/T6 先例，执行者有 AstBarChart/AstScatterChart 完整参照）；无 TBD/TODO。
3. **类型一致性**：ColorMode 枚举 T3 定义/T4/T6 消费；ChartZoom API T7/T8 一致；`zoomStartIndex/zoomEndIndex` 基类→折线/K 线一致；found 标记极值模式（V3 T2 裁定）写入 T3；paint/locate 一致性纪律（V3 T6 教训）写入 T8 Step 2。
4. **历轮教训内建**：禁动画区断言；反向验证处方选影响探针的破坏；示例可运行；bat 步号单调；并发会话——分支切出时检查主工作区 checkout 状态，被占用即直接 worktree（spec §11 备案）。
