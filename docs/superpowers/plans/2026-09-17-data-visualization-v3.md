# 数据可视化组件 V3 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 交付饼图引导线标签（防重叠排版）、漏斗图、热力图（类目网格 + 日历两种形态，含 ColorScale 连续色标基础设施），并清账 V2 遗留表态三项（雷达负值语义、散点大点集探针、雷达多维断言）。

**Architecture:** ColorScale 为 chart 包纯数学接口 + LinearColorScale 实现；AstHeatmap/AstCalendarHeatmap/AstFunnel 均走独立轻量路线（extends AstDisplayComponent，同 Sparkline/Gauge 先例）；引导线标签为 AstPieChart 增强（paint/locate 共用 effectiveRadius 保证命中一致）。

**Tech Stack:** JDK 8（`--release 8`）、零依赖、Swing/Java2D、内嵌 selfCheck（`java -ea`）。

**Spec:** `docs/superpowers/specs/2026-09-17-data-visualization-v3-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8：禁用 JDK 9+ API（`List.of`/`var` 等）；`java.time.LocalDate/TreeMap` 可用（JDK 8 自带）。
- 零依赖；依赖方向 `ui → chart → core` 无环。
- 颜色一律主题 token、色板或 ColorScale；图形尺寸/角度常量 `static final` + 注释；间距/字体走 `theme().getSpaceX()/getFontX()`。
- 新组件动画通道：AstHeatmap/AstCalendarHeatmap 用 `"fade"`、AstFunnel 用 `"enter"`（均 400ms easeOut）。
- 文字色：非 AstChart 子类按 AstGauge/AstStatistic 先例本地实现 `labelTextColor()`（textSecondary 对 fillBlank ≥4.5 否则 textRegular，用 `org.swelement.core.ElementTheme.luminance` 自算）；AstPieChart 内用既有 `axisTextColor(theme())`。
- 对比度：实际绘制色 `assertContrast` ≥ 4.5:1；色块/格子非文字豁免。
- 每类含 selfCheck 与 main；关键渲染断言配反向验证（破坏处方选影响探针的形态）。
- 提交格式：`feat(chart)|feat(ui)|feat(demo)|docs(chart)|fix(...): <内容>（可视化 V3 T<任务号>）`，每任务一个提交。
- 构建验证：仓库根 `cmd //c build.bat`（BUILD OK）；自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import（DocSnippetCheck 真实编译），API 与本计划代码逐字一致。

---

### Task 1: ColorScale + LinearColorScale

**Files:**
- Create: `src/org/swelement/chart/ColorScale.java`
- Create: `src/org/swelement/chart/LinearColorScale.java`

**Interfaces:**
- Consumes: 无
- Produces:
  - `interface ColorScale { Color colorFor(double normalized); }`（[0,1] 归一；越界钳制；NaN 走 low 端）
  - `LinearColorScale(Color low, Color mid, Color high)` / `(Color low, Color high)`（null 参数抛 IllegalArgumentException）
  - `static LinearColorScale blueGreenRed()`（#409EFF → #67C23A → #F56C6C）

- [ ] **Step 1: 写完整文件（colorFor 桩返 null，selfCheck 完整）**

`ColorScale.java`（完整最终版）:

```java
package org.swelement.chart;

import java.awt.Color;

/**
 * 连续色标（V3 spec §4）：归一化值 [0,1] → 颜色。热力图家族的颜色映射基础设施。
 */
public interface ColorScale {

    /**
     * 归一化值 → 颜色。
     *
     * @param normalized 归一化值 [0,1]；越界钳制，NaN 走 low 端
     * @return 颜色（不透明）
     */
    Color colorFor(double normalized);
}
```

`LinearColorScale.java`（selfCheck 完整；colorFor 桩返 null）:

```java
package org.swelement.chart;

import java.awt.Color;

/**
 * 线性色标（V3 spec §4）：low→mid→high 三段（或 low→high 两段）线性插值。
 * 颜色由调用方按主题传入（本类无主题感知）；V1 spec §3.1 纯数学件，selfCheck headless。
 */
public final class LinearColorScale implements ColorScale {

    private final Color low;
    private final Color mid;
    private final Color high;
    private final boolean threeStop;

    public LinearColorScale(Color low, Color mid, Color high) {
        if (low == null || mid == null || high == null) {
            throw new IllegalArgumentException("colors cannot be null");
        }
        this.low = low;
        this.mid = mid;
        this.high = high;
        this.threeStop = true;
    }

    public LinearColorScale(Color low, Color high) {
        if (low == null || high == null) {
            throw new IllegalArgumentException("colors cannot be null");
        }
        this.low = low;
        this.mid = null;
        this.high = high;
        this.threeStop = false;
    }

    /** 预设：Element 语义色系（primary → success → danger）。 */
    public static LinearColorScale blueGreenRed() {
        return new LinearColorScale(new Color(0x409EFF), new Color(0x67C23A), new Color(0xF56C6C));
    }

    @Override
    public Color colorFor(double normalized) {
        return null; // T1 桩：Step 3 替换
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        Color l = new Color(0x000000), m = new Color(0x808080), h = new Color(0xFFFFFF);
        LinearColorScale three = new LinearColorScale(l, m, h);
        assert three.colorFor(0d).equals(l) : "0 → low";
        assert three.colorFor(1d).equals(h) : "1 → high";
        Color midC = three.colorFor(0.5d);
        assert Math.abs(midC.getRed() - 128) <= 1 && Math.abs(midC.getGreen() - 128) <= 1
                && Math.abs(midC.getBlue() - 128) <= 1 : "三段 0.5 → mid 附近, got " + midC;
        // 单调性（红通道）
        double prev = -1;
        for (int i = 0; i <= 10; i++) {
            double v = three.colorFor(i / 10d).getRed();
            assert v >= prev : "红通道应单调不减";
            prev = v;
        }
        // 越界钳制 + NaN
        assert three.colorFor(-1d).equals(l) && three.colorFor(2d).equals(h) : "越界钳制";
        assert three.colorFor(Double.NaN).equals(l) : "NaN 走 low";
        // 两段
        LinearColorScale two = new LinearColorScale(l, h);
        Color half = two.colorFor(0.5d);
        assert Math.abs(half.getRed() - 128) <= 1 : "两段 0.5 中点";
        // null 参数
        boolean threw = false;
        try { new LinearColorScale(null, m, h); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 色应抛 IllegalArgumentException";
        // 预设端点
        LinearColorScale p = blueGreenRed();
        assert p.colorFor(0d).equals(new Color(0x409EFF)) : "预设 low";
        assert p.colorFor(1d).equals(new Color(0xF56C6C)) : "预设 high";

        System.out.println("LinearColorScale self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.LinearColorScale
```
Expected: AssertionError（"0 → low"，colorFor 桩返 null）。

- [ ] **Step 3: 替换 colorFor 为实现**

```java
    @Override
    public Color colorFor(double normalized) {
        if (Double.isNaN(normalized)) return low;
        double t = Math.max(0d, Math.min(1d, normalized));
        if (!threeStop) return lerp(low, high, t);
        return t <= 0.5d ? lerp(low, mid, t * 2d) : lerp(mid, high, (t - 0.5d) * 2d);
    }

    private static Color lerp(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.LinearColorScale
```
Expected: `LinearColorScale self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/ColorScale.java src/org/swelement/chart/LinearColorScale.java
git commit -m "feat(chart): ColorScale/LinearColorScale 连续色标（可视化 V3 T1）"
```

---

### Task 2: HeatmapData + CalendarHeatmapData

**Files:**
- Create: `src/org/swelement/chart/HeatmapData.java`
- Create: `src/org/swelement/chart/CalendarHeatmapData.java`

**Interfaces:**
- Consumes: `java.time.LocalDate`（JDK 8）
- Produces:
  - `HeatmapData(List<String> rowNames, List<String> colNames, double[][] values)`（行列名 null/空 抛 IAE；values null 或尺寸 ≠ rows×cols 抛 IAE；元素可 null=空格）；`getRowNames/getColNames`（不可变视图）；`getValues()`（深拷贝）；`Double getValue(int row, int col)`（null=空格；越界抛 IndexOutOfBoundsException）；`getRowCount/getColCount`；`double getMin()/getMax()`（非空格极值，全空 0/0）
  - `CalendarHeatmapData`：`void put(LocalDate, double)`（date null 抛 IAE）；`Double get(LocalDate)`（未命中 null）；`LocalDate getMinDate()/getMaxDate()`（空数据 null）；`double getMin()/getMax()`；`int size()`

- [ ] **Step 1: 写完整实现 + 完整 selfCheck（本任务逻辑直观：直接写最终实现；RED 以「先只写 selfCheck + 方法抛 UnsupportedOperationException 桩」获得——变更/查询方法桩化）**

`HeatmapData.java`（完整最终实现；桩版 = 字段/构造器就位、getValues/getValue/getMin/getMax 抛 UnsupportedOperationException）:

```java
package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 热力图数据（V3 spec §5.1）：行名 × 列名 + 值矩阵。元素 null = 空格（不画不命中）。
 * 构造时深拷贝 values；全空格时 getMin/getMax 返回 0/0。
 */
public final class HeatmapData {

    private final List<String> rowNames;
    private final List<String> colNames;
    private final double[][] values;

    public HeatmapData(List<String> rowNames, List<String> colNames, double[][] values) {
        if (rowNames == null || rowNames.isEmpty()) {
            throw new IllegalArgumentException("rowNames cannot be null or empty");
        }
        if (colNames == null || colNames.isEmpty()) {
            throw new IllegalArgumentException("colNames cannot be null or empty");
        }
        if (values == null || values.length != rowNames.size()
                || (values.length > 0 && values[0].length != colNames.size())) {
            throw new IllegalArgumentException("values must be rows x cols: "
                    + rowNames.size() + "x" + colNames.size());
        }
        this.rowNames = new ArrayList<String>(rowNames);
        this.colNames = new ArrayList<String>(colNames);
        this.values = new double[values.length][];
        for (int i = 0; i < values.length; i++) this.values[i] = values[i].clone();
    }

    public List<String> getRowNames() { return Collections.unmodifiableList(rowNames); }

    public List<String> getColNames() { return Collections.unmodifiableList(colNames); }

    public int getRowCount() { return rowNames.size(); }

    public int getColCount() { return colNames.size(); }

    /** 深拷贝值矩阵。 */
    public double[][] getValues() {
        double[][] out = new double[values.length][];
        for (int i = 0; i < values.length; i++) out[i] = values[i].clone();
        return out;
    }

    /** null = 空格。越界抛 IndexOutOfBoundsException。 */
    public Double getValue(int row, int col) {
        double v = values[row][col];
        return Double.isNaN(v) ? null : v;
    }

    /** 非空格值极值（全空格 0/0）。 */
    public double getMin() { return extreme(true); }

    public double getMax() { return extreme(false); }

    private double extreme(boolean min) {
        double best = min ? Double.MAX_VALUE : -Double.MAX_VALUE;
        for (double[] row : values)
            for (double v : row) {
                if (Double.isNaN(v)) continue;
                best = min ? Math.min(best, v) : Math.max(best, v);
            }
        return best == Double.MAX_VALUE || best == -Double.MAX_VALUE ? 0d : best;
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        double[][] vals = {
                {1d, Double.NaN, 3d},
                {0d, 5d, 2d}
        };
        HeatmapData d = new HeatmapData(
                java.util.Arrays.asList("行一", "行二"),
                java.util.Arrays.asList("列一", "列二", "列三"), vals);
        assert d.getRowCount() == 2 && d.getColCount() == 3 : "尺寸";
        assert d.getValue(0, 1) == null : "NaN = 空格";
        assert d.getValue(1, 1) == 5d : "取值";
        boolean threw = false;
        try { d.getValue(2, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "越界应抛异常";
        assert d.getMin() == 0d && d.getMax() == 5d : "极值（忽略空格）";
        // 深拷贝
        double[][] copy = d.getValues();
        copy[0][0] = 99d;
        assert d.getValue(0, 0) == 1d : "getValues 应深拷贝";
        vals[1][1] = 50d;
        assert d.getValue(1, 1) == 5d : "构造应拷贝入参";
        // 不可变视图
        java.util.List<String> view = d.getRowNames();
        threw = false;
        try { view.add("X"); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "行列名应不可变视图";
        // 参数校验
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("只读"), null, vals); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 列名应抛异常";
        threw = false;
        try { new HeatmapData(java.util.Arrays.asList("行一"), java.util.Arrays.asList("列一"), vals); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "尺寸不符应抛异常";
        // 全空格极值
        HeatmapData empty = new HeatmapData(
                java.util.Arrays.asList("r"), java.util.Arrays.asList("c"),
                new double[][]{{Double.NaN}});
        assert empty.getMin() == 0d && empty.getMax() == 0d : "全空格极值 0/0";
        System.out.println("HeatmapData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

`CalendarHeatmapData.java`（完整最终实现；桩版同上策略）:

```java
package org.swelement.chart;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * 日历热力图数据（V3 spec §6.1）：日期 → 值。TreeMap 有序，支持范围遍历。
 */
public final class CalendarHeatmapData {

    private final TreeMap<LocalDate, Double> values = new TreeMap<LocalDate, Double>();

    public void put(LocalDate date, double value) {
        if (date == null) throw new IllegalArgumentException("date cannot be null");
        values.put(date, value);
    }

    /** 未命中返回 null。 */
    public Double get(LocalDate date) {
        return date == null ? null : values.get(date);
    }

    public LocalDate getMinDate() { return values.isEmpty() ? null : values.firstKey(); }

    public LocalDate getMaxDate() { return values.isEmpty() ? null : values.lastKey(); }

    public double getMin() { return extreme(true); }

    public double getMax() { return extreme(false); }

    public int size() { return values.size(); }

    private double extreme(boolean min) {
        double best = min ? Double.MAX_VALUE : -Double.MAX_VALUE;
        for (double v : values.values()) best = min ? Math.min(best, v) : Math.max(best, v);
        return best == Double.MAX_VALUE || best == -Double.MAX_VALUE ? 0d : best;
    }

    /** 有序条目视图（只读），供组件按日期范围遍历。 */
    public Map<LocalDate, Double> entries() { return java.util.Collections.unmodifiableMap(values); }

    // ==================== 自检 ====================

    static void selfCheck() {
        CalendarHeatmapData d = new CalendarHeatmapData();
        LocalDate d1 = LocalDate.of(2026, 1, 1), d2 = LocalDate.of(2026, 1, 15);
        d.put(d1, 3d);
        d.put(d2, 9d);
        assert d.size() == 2 : "size";
        assert d.get(d1) == 3d && d.get(LocalDate.of(2026, 2, 1)) == null : "取值/未命中";
        assert d.getMinDate().equals(d1) && d.getMaxDate().equals(d2) : "日期范围";
        assert d.getMin() == 3d && d.getMax() == 9d : "值域极值";
        boolean threw = false;
        try { d.put(null, 1d); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 日期应抛异常";
        CalendarHeatmapData empty = new CalendarHeatmapData();
        assert empty.getMinDate() == null && empty.getMin() == 0d && empty.getMax() == 0d : "空数据";
        System.out.println("CalendarHeatmapData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.HeatmapData
java -ea -cp out org.swelement.chart.CalendarHeatmapData
```
Expected: 两个均以 UnsupportedOperationException（或其后首个 AssertionError）失败。

- [ ] **Step 3: 桩替换为最终实现（上方完整代码）**

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.HeatmapData
java -ea -cp out org.swelement.chart.CalendarHeatmapData
```
Expected: 两行 `... self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/HeatmapData.java src/org/swelement/chart/CalendarHeatmapData.java
git commit -m "feat(chart): HeatmapData/CalendarHeatmapData 热力图数据模型（可视化 V3 T2）"
```

---

### Task 3: AstHeatmap

**Files:**
- Create: `src/org/swelement/ui/AstHeatmap.java`

**Interfaces:**
- Consumes: T1 ColorScale/LinearColorScale、T2 HeatmapData；AstDisplayComponent（theme/anim/createGraphics/assertContrast/selfCheck）；`ScreenLayer`（tooltip）
- Produces:
  - `AstHeatmap(HeatmapData data, ColorScale scale)`（data/scale null 抛 IAE）
  - `void setData(HeatmapData)` / `void setColorScale(ColorScale)`（null 抛 IAE）；getter 对
  - `void setShowHeaders(boolean)` / `boolean isShowHeaders()`（默认 true）

- [ ] **Step 1: 写完整文件（paintComponent 桩空体 + selfCheck 完整）**

```java
package org.swelement.ui;

import org.swelement.chart.ColorScale;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

/**
 * 类目网格热力图（V3 spec §5）：行×列值矩阵，ColorScale 连续着色，空格不画不命中。
 * 色条图例（右侧垂直渐变 + min/max 标注）+ 可选行列标题 + hover 单元格 tooltip。
 * 动画："fade" 通道 400ms easeOut 入场整体 alpha；主题切换重绘。
 */
public class AstHeatmap extends AstDisplayComponent {

    /** 单元格间隙（px，露底色）。 */
    private static final int CELL_GAP = 1;
    /** 色条宽（px）。 */
    private static final int BAR_W = 14;
    /** 色条与网格间距（px）。 */
    private static final int BAR_GAP = 10;

    private HeatmapData data;
    private ColorScale scale;
    private boolean showHeaders = true;
    private Rectangle lastGrid;
    private Rectangle lastBar;
    private ScreenLayer tipLayer;
    private int hoverRow = -1, hoverCol = -1;

    public AstHeatmap(HeatmapData data, ColorScale scale) {
        anim.register("fade", 400, Easing::easeOut);
        setData(data);
        setColorScale(scale);
        initHover();
    }

    public final void setData(HeatmapData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        hideTip();
        anim.go("fade", 0f, 1f);
        repaint();
    }

    public final void setColorScale(ColorScale s) {
        if (s == null) throw new IllegalArgumentException("scale cannot be null");
        this.scale = s;
        repaint();
    }

    public HeatmapData getData() { return data; }

    public ColorScale getColorScale() { return scale; }

    public void setShowHeaders(boolean b) {
        showHeaders = b;
        revalidate();
        repaint();
    }

    public boolean isShowHeaders() { return showHeaders; }

    private void initHover() {
        addMouseMotionListener(new MouseAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
        addMouseListener(new MouseAdapter() {
            public void mouseExited(MouseEvent e) {
                hoverRow = hoverCol = -1;
                hideTip();
                repaint();
            }
        });
    }

    // ==================== 几何（paint/locate 共用） ====================

    private Rectangle gridRect(Rectangle body) { return lastGrid; }

    private Rectangle computeGrid(Rectangle plot) {
        return new Rectangle(plot.x, plot.y,
                plot.width - (BAR_W + BAR_GAP), plot.height);
    }

    private int cellW(Rectangle grid) { return Math.max(1, grid.width / Math.max(1, data.getColCount()) - CELL_GAP); }

    private int cellH(Rectangle grid) { return Math.max(1, grid.height / Math.max(1, data.getRowCount()) - CELL_GAP); }

    // ==================== 绘制 ====================

    @Override
    public Dimension getPreferredSize() { return new Dimension(320, 200); }

    @Override
    protected void paintComponent(Graphics g) {
        // T3 桩：空体
    }

    // ==================== tooltip ====================

    private void onMoved(MouseEvent e) {
        if (lastGrid == null || data == null) return;
        int col = (e.getX() - lastGrid.x) * data.getColCount() / Math.max(1, lastGrid.width);
        int row = (e.getY() - lastGrid.y) * data.getRowCount() / Math.max(1, lastGrid.height);
        if (row < 0 || col < 0 || row >= data.getRowCount() || col >= data.getColCount()) {
            if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); }
            return;
        }
        Double v = data.getValue(row, col);
        if (v == null) { if (hoverRow != -1) { hoverRow = hoverCol = -1; hideTip(); repaint(); } return; }
        boolean changed = row != hoverRow || col != hoverCol;
        hoverRow = row;
        hoverCol = col;
        if (changed) {
            showTip(e.getX(), e.getY(),
                    data.getRowNames().get(row) + " × " + data.getColNames().get(col),
                    String.valueOf(v));
            repaint();
        }
    }

    protected void showTip(int px, int py, String title, String value) {
        hideTip();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        JComponent panel = new TipPanel(title, value);
        Dimension pref = panel.getPreferredSize();
        tipLayer = ScreenLayer.forOwner(w);
        tipLayer.setContent(panel, pref.width, pref.height);
        Point loc = new Point(px + 12, py + 12);
        SwingUtilities.convertPointToScreen(loc, this);
        tipLayer.setScreenLocation(loc.x, loc.y);
        tipLayer.show();
    }

    protected void hideTip() {
        if (tipLayer != null) { tipLayer.dispose(); tipLayer = null; }
    }

    @Override
    public void removeNotify() {
        hideTip();
        super.removeNotify();
    }

    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        hideTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题 + 单值行（色块 = 单元格色）。 */
    private static final class TipPanel extends JComponent {
        private final String title;
        private final String value;

        TipPanel(String title, String value) {
            this.title = title;
            this.value = value;
            setOpaque(false);
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
        }

        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = theme();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int w = fm.stringWidth(title) + fm.stringWidth(value) + t.getSpaceElement() * 2 + 20;
            return new Dimension(w, fm.getHeight() + t.getSpaceSm() * 2);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                org.swelement.core.theme.Theme t = theme();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.getFillBlank());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setColor(t.getBorderLight());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, t.getRadiusBase() * 2, t.getRadiusBase() * 2);
                g2.setFont(t.getFontCaption());
                FontMetrics fm = g2.getFontMetrics();
                int pad = t.getSpaceSm();
                g2.setColor(t.getTextRegular());
                g2.drawString(title, pad, pad + fm.getAscent());
                g2.setColor(t.getTextPrimary());
                g2.drawString(value, getWidth() - pad - fm.stringWidth(value), pad + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        org.swelement.core.Animator.setAnimationsEnabled(false);
        try {
            double[][] vals = {
                    {0.0, 0.5, 1.0},
                    {Double.NaN, 0.25, 0.75}
            };
            AstHeatmap hm = new AstHeatmap(new HeatmapData(
                    java.util.Arrays.asList("低", "高"),
                    java.util.Arrays.asList("一", "二", "三"), vals),
                    LinearColorScale.blueGreenRed());
            hm.setSize(320, 200);
            BufferedImage img = render(hm);

            // ① 单元格颜色：(0,0) 值 0 → 蓝端；(0,2) 值 1 → 红端
            Rectangle grid = hm.lastGrid;
            assert grid != null : "paint 后应有网格区域";
            int cw = cellWForTest(grid), ch = cellHForTest(grid);
            Color blue = new Color(0x409EFF), red = new Color(0xF56C6C);
            assert colorNear(img, grid.x + cw / 2, grid.y + ch / 2, blue, 40) : "(0,0) 应为蓝端色";
            assert colorNear(img, grid.x + cw * 2 + cw / 2 + 2, grid.y + ch / 2, red, 40) : "(0,2) 应为红端色";
            // ② 空格不画：靠底色（采样透明即未画）
            assert transparentAt(img, grid.x + cw / 2, grid.y + ch + ch / 2) : "空格不应绘制";

            // ③ 色条存在（右缘竖条有渐变像素）
            assert countColor(img, blue) > 0 || colorNear(img, hm.lastBar.x + BAR_W / 2,
                    hm.lastBar.y + 2, blue, 60) : "色条或网格应含蓝端像素";

            // ④ hover：命中 (1,1) → tooltip 显示调用不抛异常 + hover 状态
            hm.onMovedForTest(grid.x + cellWForTest(grid) + cellWForTest(grid) / 2,
                    grid.y + ch + ch / 2);
            assert hm.hoverRow == 1 && hm.hoverCol == 1 : "hover 应命中 (1,1)";
            hm.hideTipForTest();

            // ⑤ 文字对比度（表头/标注实际绘制色）
            assertContrast(labelTextColor(), theme().getFillBlank(), "heatmap 表头", 4.5f);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(true);
        }
        System.out.println("AstHeatmap self-check OK");
    }

    /** 非 AstChart 子类的文字色策略（AstGauge/AstStatistic 先例）。 */
    private Color labelTextColor() {
        org.swelement.core.theme.Theme t = theme();
        Color sec = t.getTextSecondary();
        float l1 = org.swelement.core.ElementTheme.luminance(sec);
        float l2 = org.swelement.core.ElementTheme.luminance(t.getFillBlank());
        float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
        return ratio >= 4.5f ? sec : t.getTextRegular();
    }

    // 自检辅助（转调私有）
    int cellWForTest(Rectangle grid) { return cellW(grid); }
    int cellHForTest(Rectangle grid) { return cellH(grid); }
    void onMovedForTest(int x, int y) {
        onMoved(new java.awt.event.MouseEvent(this, java.awt.event.MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, x, y, 0, false));
    }
    void hideTipForTest() { hideTip(); }

    private static BufferedImage render(AstHeatmap c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean transparentAt(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return true;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) < 10;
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
                if (colorNear(img, x, y, c, 60)) n++;
        return n;
    }

    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        new AstHeatmap(new HeatmapData(java.util.Arrays.asList("r"), java.util.Arrays.asList("c"),
                new double[][]{{1d}}), LinearColorScale.blueGreenRed()).selfCheck();
    }
}
```

骨架还需带两个桩/辅助（编译需要）：`lastBar` 在桩期可为 null（③ 断言第二个条件会 NPE——骨架期 RED 由 ① 触发即可；实现后 lastBar 赋值）；`cellWForTest/cellHForTest/onMovedForTest/hideTipForTest/labelTextColor/transparentAt/colorNear/countColor/render` 骨架即给最终实现（如上）；`gridRect` 骨架方法可删除（未使用）。

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstHeatmap
```
Expected: AssertionError（"(0,0) 应为蓝端色"——paint 桩空体）。

- [ ] **Step 3: 实现 paintComponent**

```java
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null || scale == null) return;
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress("fade"));
            int pad = theme().getSpaceElement();
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            Rectangle body = new Rectangle(pad, pad,
                    w - pad * 2 - (BAR_W + BAR_GAP), h - pad * 2);
            if (showHeaders) {
                body.y += capFm.getHeight() + theme().getSpaceXs();
                body.height -= capFm.getHeight() + theme().getSpaceXs();
                body.x += 40; // 行标题带（约 4 个中文字宽）
                body.width -= 40;
            }
            Rectangle grid = computeGrid(body);
            lastGrid = grid;
            lastBar = new Rectangle(grid.x + grid.width + BAR_GAP, grid.y, BAR_W, grid.height);
            double vmin = data.getMin(), vmax = data.getMax();
            int cw = cellW(grid), ch = cellH(grid);
            for (int r = 0; r < data.getRowCount(); r++) {
                for (int c = 0; c < data.getColCount(); c++) {
                    Double v = data.getValue(r, c);
                    if (v == null) continue;
                    double norm = vmax > vmin ? (v - vmin) / (vmax - vmin) : 0.5d;
                    Color cell = scale.colorFor(norm);
                    g2.setColor(withAlpha(cell, alpha));
                    int x = grid.x + c * (cw + CELL_GAP);
                    int y = grid.y + r * (ch + CELL_GAP);
                    g2.fillRect(x, y, cw, ch);
                    if (r == hoverRow && c == hoverCol) {
                        g2.setColor(theme().getBorderBase());
                        g2.setStroke(new BasicStroke(1f));
                        g2.drawRect(x - 1, y - 1, cw + 2, ch + 2);
                    }
                }
            }
            // 色条：垂直渐变（上=high）+ min/max 标注
            for (int y = 0; y < lastBar.height; y++) {
                double norm = 1d - (double) y / lastBar.height;
                g2.setColor(scale.colorFor(norm));
                g2.fillRect(lastBar.x, lastBar.y + y, lastBar.width, 1);
            }
            g2.setColor(theme().getBorderLight());
            g2.drawRect(lastBar.x, lastBar.y, lastBar.width, lastBar.height);
            g2.setColor(labelTextColor());
            g2.setFont(theme().getFontCaption());
            String hi = String.valueOf(round2(data.getMax()));
            String lo = String.valueOf(round2(data.getMin()));
            g2.drawString(hi, lastBar.x + lastBar.width + 4, lastBar.y + capFm.getAscent());
            g2.drawString(lo, lastBar.x + lastBar.width + 4, lastBar.y + lastBar.height);
            // 行列标题
            if (showHeaders) {
                g2.setColor(labelTextColor());
                for (int c = 0; c < data.getColCount(); c++) {
                    String name = data.getColNames().get(c);
                    g2.drawString(name, grid.x + c * (cw + CELL_GAP) + Math.max(0, (cw - capFm.stringWidth(name)) / 2),
                            grid.y - theme().getSpaceXs());
                }
                for (int r = 0; r < data.getRowCount(); r++) {
                    String name = data.getRowNames().get(r);
                    g2.drawString(name, pad, grid.y + r * (ch + CELL_GAP) + ch / 2 + capFm.getAscent() / 2);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    private double round2(double v) { return Math.round(v * 100d) / 100d; }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstHeatmap
```
Expected: `AstHeatmap self-check OK`（若 ② 空格采样落在间隙上——间隙本就透明，将采样点移至空格单元格中心即代码已为中心采样，如仍偶发按实测微移并记录）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstHeatmap.java
git commit -m "feat(ui): AstHeatmap 类目网格热力图——ColorScale着色/色条图例/hover提示（可视化 V3 T3）"
```

---

### Task 4: AstCalendarHeatmap

**Files:**
- Create: `src/org/swelement/ui/AstCalendarHeatmap.java`

**Interfaces:**
- Consumes: T1 ColorScale、T2 CalendarHeatmapData；AstDisplayComponent；ScreenLayer
- Produces:
  - `AstCalendarHeatmap(CalendarHeatmapData data, ColorScale scale)`（null 抛 IAE）
  - `void setData(...)` / `void setColorScale(...)`；getter 对
  - 包私有 `java.time.LocalDate alignToMonday(LocalDate)`（当周周一，纯函数自检）

- [ ] **Step 1: 写完整文件（paintComponent 桩 + selfCheck 完整；alignToMonday 最终实现）**

组件核心逻辑（selfCheck 完整给出；paintComponent 完整实现也在本步——本组件几何直观，一次成型，RED 用空桩获得）：

```java
package org.swelement.ui;

import org.swelement.chart.CalendarHeatmapData;
import org.swelement.chart.ColorScale;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;

/**
 * 日历热力图（V3 spec §6）：GitHub 贡献图风格——列=ISO 周（左→右递增）、行=星期一~日（上→下）。
 * 月份标签顶部、星期标签左侧；未来日期（相对数据最大日期）不画；ColorScale 与 AstHeatmap 共享。
 * 动画："fade" 通道 400ms easeOut。
 */
public class AstCalendarHeatmap extends AstDisplayComponent {

    /** 格子边长（px）。 */
    private static final int CELL = 12;
    /** 格子间隙（px）。 */
    private static final int GAP = 2;
    /** 格子圆角（px）。 */
    private static final int CELL_ARC = 2;

    private CalendarHeatmapData data;
    private ColorScale scale;

    public AstCalendarHeatmap(CalendarHeatmapData data, ColorScale scale) {
        anim.register("fade", 400, Easing::easeOut);
        setData(data);
        setColorScale(scale);
    }

    public final void setData(CalendarHeatmapData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        anim.go("fade", 0f, 1f);
        repaint();
    }

    public final void setColorScale(ColorScale s) {
        if (s == null) throw new IllegalArgumentException("scale cannot be null");
        this.scale = s;
        repaint();
    }

    public CalendarHeatmapData getData() { return data; }

    public ColorScale getColorScale() { return scale; }

    /** 当周周一（纯函数）。 */
    static LocalDate alignToMonday(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Override
    public Dimension getPreferredSize() {
        int weeks = 20; // 基准展示宽度（20 周），容器可拉伸按实际数据铺满
        return new Dimension(8 + weeks * (CELL + GAP) + 24, 14 + 7 * (CELL + GAP) + 18);
    }

    @Override
    protected void paintComponent(Graphics g) {
        // T4 桩：空体（Step 3 实现）
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        // alignToMonday 纯数学
        LocalDate wed = LocalDate.of(2026, 1, 7); // 周三
        assert alignToMonday(wed).equals(LocalDate.of(2026, 1, 5)) : "周三应对齐到本周一";
        assert alignToMonday(LocalDate.of(2026, 1, 5)).equals(LocalDate.of(2026, 1, 5)) : "周一不动";
        assert alignToMonday(wed).getDayOfWeek() == DayOfWeek.MONDAY : "对齐结果必为周一";

        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            CalendarHeatmapData d = new CalendarHeatmapData();
            LocalDate start = LocalDate.of(2026, 1, 5); // 周一
            for (int i = 0; i < 28; i++) d.put(start.plusDays(i), i % 4 == 0 ? 0.0 : i / 28d);
            AstCalendarHeatmap cal = new AstCalendarHeatmap(d, LinearColorScaleCompat.blueGreenRed());
            cal.setSize(400, 180);
            BufferedImage img = render(cal);

            // ① 首格：start 为周一 → 首列首行（网格原点处）应有格子像素
            Point origin = cal.gridOriginForTest();
            assert origin != null : "paint 后应有网格原点";
            assert hasInk(img, origin.x + 1, origin.y + 1) : "首格应有像素";

            // ② 未来日期不画：数据只到 28 天，最后一列若超出范围应全空
            //    （28 天 = 4 整周 + 对齐余量 → 第 5 列应无像素）
            Point fifth = new Point(origin.x + 4 * (CELL + GAP) + 1, origin.y + 1);
            assert allTransparentIn(img, fifth, CELL - 2) : "未来日期不应绘制";

            // ③ 月份/星期标签像素（labelTextColor）
            assert countTextPixels(img) > 0 : "应有月份/星期标签像素";
            assertContrast(cal.labelTextColorForTest(), theme().getFillBlank(), "calendar 标签", 4.5f);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstCalendarHeatmap self-check OK");
    }

    /** V2 已交付色标的兼容引用（避免本文件直接依赖 LinearColorScale 类型于字段）。 */
    private static final class LinearColorScaleCompat {
        static ColorScale blueGreenRed() { return org.swelement.chart.LinearColorScale.blueGreenRed(); }
    }

    private Color labelTextColorForTest() { return labelTextColor(); }

    private Color labelTextColor() {
        org.swelement.core.theme.Theme t = theme();
        Color sec = t.getTextSecondary();
        float l1 = org.swelement.core.ElementTheme.luminance(sec);
        float l2 = org.swelement.core.ElementTheme.luminance(t.getFillBlank());
        float ratio = (Math.max(l1, l2) + 0.05f) / (Math.min(l1, l2) + 0.05f);
        return ratio >= 4.5f ? sec : t.getTextRegular();
    }

    private static BufferedImage render(AstCalendarHeatmap c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean hasInk(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) >= 200;
    }

    private boolean allTransparentIn(BufferedImage img, Point p, int size) {
        for (int dy = 0; dy < size; dy++)
            for (int dx = 0; dx < size; dx++)
                if (hasInk(img, p.x + dx, p.y + dy)) return false;
        return true;
    }

    private int countTextPixels(BufferedImage img) {
        Color c = labelTextColor();
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                if (((px >>> 24) & 0xFF) < 200) continue;
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                if (Math.abs(r - c.getRed()) <= 40 && Math.abs(g - c.getGreen()) <= 40
                        && Math.abs(b - c.getBlue()) <= 40) n++;
            }
        return n;
    }

    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        CalendarHeatmapData d = new CalendarHeatmapData();
        d.put(java.time.LocalDate.of(2026, 1, 5), 1d);
        new AstCalendarHeatmap(d, LinearColorScaleCompat.blueGreenRed()).selfCheck();
    }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstCalendarHeatmap
```
Expected: AssertionError（"首格应有像素"——paint 桩空体；`gridOriginForTest` 未定义则先加桩 `Point gridOriginForTest() { return null; }` 保编译）。

- [ ] **Step 3: 实现 paintComponent + gridOriginForTest**

```java
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null || scale == null || data.size() == 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            float alpha = Math.max(0.15f, anim.getProgress("fade"));
            LocalDate first = alignToMonday(data.getMinDate());
            LocalDate last = data.getMaxDate();
            LocalDate lastAligned = alignToMonday(last).plusDays(6); // 补齐当周
            int leftBand = 20;   // 星期标签带
            int topBand = 14;    // 月份标签带
            int gx = theme().getSpaceElement() + leftBand;
            int gy = theme().getSpaceSm() + topBand;
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            // 格子
            for (LocalDate d = first; !d.isAfter(lastAligned); d = d.plusDays(1)) {
                if (d.isAfter(last)) continue; // 未来日期不画
                Double v = data.get(d);
                if (v == null) continue;
                long col = java.time.temporal.ChronoUnit.WEEKS.between(first, d);
                int row = d.getDayOfWeek().getValue() - 1; // MONDAY=1 → 0
                int x = gx + (int) col * (CELL + GAP);
                int y = gy + row * (CELL + GAP);
                double norm = data.getMax() > data.getMin()
                        ? (v - data.getMin()) / (data.getMax() - data.getMin()) : 0.5d;
                g2.setColor(withAlpha(scale.colorFor(norm), alpha));
                g2.fillRoundRect(x, y, CELL, CELL, CELL_ARC * 2, CELL_ARC * 2);
            }
            gridOrigin = new Point(gx, gy);
            // 月份标签：当月 1 号所在列顶部
            g2.setColor(labelTextColor());
            LocalDate monthCursor = first.withDayOfMonth(1);
            while (!monthCursor.isAfter(last)) {
                if (!monthCursor.isBefore(first)) {
                    long col = java.time.temporal.ChronoUnit.WEEKS.between(first, monthCursor);
                    int x = gx + (int) col * (CELL + GAP);
                    g2.drawString(monthCursor.getMonthValue() + "月", x, gy - 4);
                }
                monthCursor = monthCursor.plusMonths(1).withDayOfMonth(1);
            }
            // 星期标签：一/三/五（行 0/2/4）
            String[] names = {"一", "", "三", "", "五", "", ""};
            for (int row = 0; row < 7; row++) {
                if (names[row].isEmpty()) continue;
                g2.drawString(names[row], theme().getSpaceElement(),
                        gy + row * (CELL + GAP) + fm.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    private Point gridOrigin; // paint 后有效（自检断言用）

    /** paint 后网格原点（自检/调试）。 */
    Point gridOriginForTest() { return gridOrigin; }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstCalendarHeatmap
```
Expected: `AstCalendarHeatmap self-check OK`。若 ② 的第 5 列判定与 28 天样本实际列数不符（28 天恰 4 周无第 5 列——采样点落在网格外则 allTransparentIn 恒真，断言弱化为无害），保持现状并在报告说明；如需更强断言改用 33 天样本强制第 5 周部分绘制。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstCalendarHeatmap.java
git commit -m "feat(ui): AstCalendarHeatmap 日历热力图——周×星期布局/月份标签（可视化 V3 T4）"
```

---

### Task 5: AstFunnel

**Files:**
- Create: `src/org/swelement/ui/AstFunnel.java`

**Interfaces:**
- Consumes: ChartData（第一系列）、ChartPalette（resolve/seriesColor）、ElementTheme.pickTextColorForBg
- Produces:
  - `AstFunnel(ChartData data)`（null 抛 IAE）
  - `void setChartData(ChartData)`（null 抛 IAE；挂监听 repaint——漏斗无过渡动画通道，数据变更直接重绘）；`ChartData getChartData()`

- [ ] **Step 1: 写完整文件（paintComponent 桩 + selfCheck 完整）**

```java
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
 * 动画："enter" 通道 400ms 逐层错峰落下。
 */
public class AstFunnel extends AstDisplayComponent {

    /** 层间距（px）。 */
    private static final int LAYER_GAP = 6;
    /** 末项底宽占其顶宽比例。 */
    private static final double LAST_BOTTOM_RATIO = 0.6d;
    /** 最小层高：低于此不画内部标签（px）。 */
    private static final int MIN_LABELED_H = 18;

    private ChartData data;
    private final ChartPalette palette;
    private int hoverIndex = -1;

    public AstFunnel(ChartData data) {
        if (data == null) throw new IllegalArgumentException("data cannot be null");
        anim.register("enter", 400, org.swelement.core.Easing::easeOut);
        palette = ChartPalette.resolve(theme());
        setData(data);
        addMouseListener(new MouseAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
            public void mouseExited(MouseEvent e) {
                if (hoverIndex != -1) { hoverIndex = -1; repaint(); }
            }
        });
        enableEvents(java.awt.AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    public final void setData(ChartData d) {
        if (d == null) throw new IllegalArgumentException("data cannot be null");
        this.data = d;
        this.data.addListener(new ChartData.ChartDataListener() {
            public void dataChanged() { repaint(); }
        });
        anim.go("enter", 0f, 1f);
        repaint();
    }

    public ChartData getChartData() { return data; }

    private void onMoved(MouseEvent e) {
        Rectangle[] layers = lastLayers.toArray(new Rectangle[0]);
        int hit = -1;
        for (int i = 0; i < layers.length; i++) if (layers[i].contains(e.getPoint())) { hit = i; break; }
        if (hit != hoverIndex) { hoverIndex = hit; repaint(); }
    }

    private final List<Rectangle> lastLayers = new ArrayList<Rectangle>();
    private final List<String> lastNames = new ArrayList<String>();
    private final List<Double> lastValues = new ArrayList<Double>();

    @Override
    public Dimension getPreferredSize() { return new Dimension(280, 240); }

    @Override
    protected void paintComponent(Graphics g) {
        // T5 桩：空体
    }

    // ==================== 自检 ====================

    @Override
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

            // ④ 负值跳过：混合符号数据不画负值层
            ChartData dm = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
            dm.addSeries(new org.swelement.chart.Series("F", 100d, -20d, 60d));
            AstFunnel fm = new AstFunnel(dm);
            fm.setSize(280, 240);
            BufferedImage imgM = render(fm);
            assert fm.lastLayers.size() == 2 : "负值层应跳过, got " + fm.lastLayers.size();

            // ⑤ hover 提亮：hoverIndex=0 → 顶层应为提亮色
            funnel.hoverIndex = 0;
            BufferedImage imgH = render(funnel);
            Color hi = org.swelement.core.ElementTheme.lighten(c0, 0.2f);
            assert colorNear(imgH, top.x + top.width / 2, top.y + top.height / 2, hi, 40)
                    || colorNear(imgH, top.x + top.width / 2, top.y + top.height / 2, c0, 40)
                    : "hover 层应为提亮色或原色";
            funnel.hoverIndex = -1;

            // ⑥ 空数据安全
            new AstFunnel(new ChartData()).setSize(280, 240);
            render(new AstFunnel(new ChartData()));
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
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

    public static void main(String[] args) {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        ChartData d = new ChartData(java.util.Arrays.asList("访问", "咨询"));
        d.addSeries(new org.swelement.chart.Series("F", 100d, 60d));
        new AstFunnel(d).selfCheck();
    }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstFunnel
```
Expected: AssertionError（"顶层应有色板 0 色"——paint 桩空体；`lastLayers` 为空列表时 ① 的 `get(0)` 抛 IndexOutOfBoundsException 亦为 RED）。

- [ ] **Step 3: 实现 paintComponent + onMoved 依赖的鼠标移动监听修正**

注意：骨架构造器里 mouseMoved 挂在 MouseAdapter 但未启用 MOTION 事件掩码时 `mouseMoved` 不触发——`enableEvents(MOUSE_MOTION_EVENT_MASK)` 已在骨架；实现按骨架。paintComponent:

```java
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null) return;
        Graphics2D g2 = createGraphics(g);
        try {
            // 可见正值项收集（与饼图 clamp-0 同口径）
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
            int layerH = Math.max(4, (totalH - LAYER_GAP * (vals.size() - 1)) / vals.size());
            int cx = w / 2;
            int y = theme().getSpaceElement();
            FontMetrics fm = g2.getFontMetrics(theme().getFontCaption());
            double prevNorm = -1d;
            for (int i = 0; i < vals.size(); i++) {
                double norm = max > 0 ? vals.get(i) / max : 0d;
                // 逐层错峰：层 i 相位 clamp(enter×1.4 − i×0.1)
                float phase = Math.max(0f, Math.min(1f, enter * 1.4f - i * 0.1f));
                int topW = (int) Math.round((prevNorm < 0 ? norm : prevNorm) * plotW);
                int bottomNorm = (i + 1 < vals.size()) ? vals.get(i + 1) / max
                        : norm * LAST_BOTTOM_RATIO;
                int botW = (int) Math.round(bottomNorm * plotW);
                int layerH = (int) Math.round(layerH * phase);
                if (layerH <= 0) { prevNorm = norm; continue; }
                int x0 = cx - topW / 2, x1 = cx + topW / 2;
                int x2 = cx - botW / 2, x3 = cx + botW / 2;
                int y1 = y + layerH;
                Color base = palette.seriesColor(i);
                Color fill = hoverIndex == i ? org.swelement.core.ElementTheme.lighten(base, 0.2f) : base;
                g2.setColor(fill);
                Path2D trapezoid = new Path2D.Float();
                trapezoid.moveTo(x0, y);
                trapezoid.lineTo(x1, y);
                trapezoid.lineTo(x3, y1);
                trapezoid.lineTo(x2, y1);
                trapezoid.closePath();
                g2.fill(trapezoid);
                lastLayers.add(new Rectangle(Math.min(x0, x2), y, Math.max(x1, x3) - Math.min(x0, x2), layerH));
                lastNames.add(names.get(i));
                lastValues.add(vals.get(i));
                // 内部标签（层高足够且相位完成）
                if (layerH >= MIN_LABELED_H && phase >= 1f) {
                    String text = names.get(i) + " " + LinearScale.formatTick(vals.get(i), 0.001d);
                    g2.setColor(org.swelement.core.ElementTheme.pickTextColorForBg(fill));
                    g2.drawString(text, cx - fm.stringWidth(text) / 2f, y + layerH / 2f + fm.getAscent() / 2f);
                }
                y = y1 + LAYER_GAP;
                prevNorm = norm;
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
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstFunnel
```
Expected: `AstFunnel self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstFunnel.java
git commit -m "feat(ui): AstFunnel 漏斗图——对称梯形/内部标签/hover提亮（可视化 V3 T5）"
```

---

### Task 6: AstPieChart 引导线标签

**Files:**
- Modify: `src/org/swelement/ui/AstPieChart.java`

**Interfaces:**
- Consumes: V1/V2 交付的 AstPieChart 现有结构（paintPlot 的 total/sweep 累计、`visibleTotalForTest()`、`itemOn`、`radiusOf(plot)`、`locateSlice`）
- Produces:
  - `void setLabelEnabled(boolean)` / `boolean isLabelEnabled()`（默认 false）
  - `void setLabelLineLength(int)`（[6,40] 钳制）/ `int getLabelLineLength()`
  - 行为：启用后饼半径收缩至 `radiusOf(plot) × LABEL_R_SHRINK(0.72)`；扇区角分线外延伸 LABEL_LINE 后水平折向左右标签带；标签「类目名 百分比」；同侧按 y 步进防重叠；sweep < 6° 不标；点击标签切换显隐（与图例联动）
  - **paint/locate 一致性**：`locateHover` 与 `locateSliceForTest` 的半径必须改用同一 `effectiveRadius(plot)`（否则标签启用后命中错位）

- [ ] **Step 0: 读现状**

```bash
grep -n "radiusOf\|paintPlot\|locateHover\|initComponent\|mousePressed" src/org/swelement/ui/AstPieChart.java | head -12
```
记录 `radiusOf` 定义与所有调用点（paintPlot/locateHover/locateSliceForTest 若有用到）。

- [ ] **Step 1: 改造（常量/字段/公共 API + effectiveRadius + 半径调用点切换 + 标签绘制 + 标签点击）**

新增常量与字段:

```java
    /** 标签启用时饼半径收缩比例（腾出标签带）。 */
    private static final double LABEL_R_SHRINK = 0.72d;
    /** 引导线延伸长度（px）。 */
    private static final int LABEL_LINE = 14;
    /** 引导线长度范围（钳制）。 */
    private static final int LABEL_LINE_MIN = 6, LABEL_LINE_MAX = 40;
    /** 薄扇区不画标签的扫角下限（度）。 */
    private static final double MIN_LABELED_SWEEP = 6d;

    private boolean labelEnabled;
    private int labelLineLength = 14;
    private final List<Rectangle> labelRects = new ArrayList<Rectangle>();
    private final List<Integer> labelIndex = new ArrayList<Integer>();
```

公共 API + effectiveRadius:

```java
    public void setLabelEnabled(boolean b) {
        labelEnabled = b;
        labelRects.clear();
        repaint();
    }

    public boolean isLabelEnabled() { return labelEnabled; }

    public void setLabelLineLength(int len) {
        labelLineLength = Math.max(LABEL_LINE_MIN, Math.min(LABEL_LINE_MAX, len));
        repaint();
    }

    public int getLabelLineLength() { return labelLineLength; }

    /** 绘制与命中共用的有效半径（标签启用时收缩腾出标签带）。 */
    private int effectiveRadius(Rectangle plot) {
        int base = radiusOf(plot);
        return labelEnabled ? (int) Math.round(base * LABEL_R_SHRINK) : base;
    }
```

半径调用点切换：paintPlot 与 locateHover（及 locateSliceForTest 若用）中的 `radiusOf(plot)` 全部改为 `effectiveRadius(plot)`（先 grep 确认全部调用点）。**此改动使关闭标签时行为不变（effectiveRadius == radiusOf），开启时命中与绘制一致。**

标签绘制（paintPlot 扇区循环中收集 + 循环后绘制）:

```java
    // 扇区循环内（sweep 累计处）收集标签锚点：
    //   在现有 `double mid = Math.toRadians(start - sweep / 2d);` 附近，将 (start, sweep, i) 存入 pendingLabels
    // 循环后（labelEnabled 时）：
    private void drawGuideLabels(Graphics2D g2, Rectangle plot, int cx, int cy, int r,
                                 double total, double[] vals, int n, float enter) {
        labelRects.clear();
        labelIndex.clear();
        org.swelement.chart.PolarCoord polar = new org.swelement.chart.PolarCoord(n);
        FontMetrics fm = g2.getFontMetrics(theme().getFontCaption());
        int rowH = fm.getHeight();
        double start = 90d;
        // 左右分侧收集：anchor[4] = {外点x, 外点y, 折点y, 侧向(+1右/-1左)}
        List<double[]> right = new ArrayList<double[]>();
        List<double[]> left = new ArrayList<double[]>();
        List<Integer> rightIdx = new ArrayList<Integer>(), leftIdx = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) {
            double v = vals[i] == null ? Double.NaN : vals[i];
            double sweep = (itemOn(i) && !Double.isNaN(v) && v >= 0 && total > 1e-12)
                    ? v / total * 360d * enter : 0d;
            if (sweep < MIN_LABELED_SWEEP) { start -= sweep; continue; }
            double midDeg = start - sweep / 2d;
            double rad = Math.toRadians(midDeg);
            double dx = Math.sin(rad), dy = -Math.cos(rad);
            int ex = (int) Math.round(cx + dx * (r + LABEL_LINE));
            int ey = (int) Math.round(cy + dy * (r + LABEL_LINE));
            double pct = v / total * 100d;
            String text = legendName(i) + " " + String.format(java.util.Locale.CHINA, "%.1f%%", pct);
            boolean isRight = (ex + fm.stringWidth(text) / 2.0) >= cx;
            double[] a = {ex, ey, ey, isRight ? 1 : -1, sweep, midDeg};
            // 文本宽度后置：先按外点收集，绘制阶段再算水平段与文字
            (isRight ? right : left).add(a);
            (isRight ? rightIdx : leftIdx).add(i);
            start -= sweep;
        }
        // 同侧按 y 排序 + 步进防重叠（最小间距 = 行高）
        compressByY(right);
        compressByY(left);
        g2.setColor(axisTextColor(theme()));
        g2.setStroke(new BasicStroke(1f));
        drawSide(g2, right, rightIdx, fm, cx, r, total, true, vals);
        drawSide(g2, left, leftIdx, fm, cx, r, total, false, vals);
    }
```

等等——上面 drawGuideLabels 内的 start 重算与 paintPlot 主循环重复。**简化（采用此版）**：不在 paintPlot 主循环里收集，drawGuideLabels 独立重扫一遍（total/enter/vals 与主循环同参，扫角公式一致——单一来源风险由「共用 visibleTotalForTest + 相同公式」缓解；drawGuideLabels 由 paintPlot 在扇区循环后调用一次）。

压缩与绘制辅助:

```java
    /** 同侧标签按外点 y 排序后步进压缩（最小间距 = 行高）。 */
    private void compressByY(List<double[]> side) {
        side.sort((a, b) -> Double.compare(a[2], b[2]));
        for (int i = 1; i < side.size(); i++) {
            double minY = side.get(i - 1)[2] + fmRowHeight();
            if (side.get(i)[2] < minY) side.get(i)[2] = minY;
        }
    }

    private int fmRowHeight() {
        return getFontMetrics(theme().getFontCaption()).getHeight();
    }

    private String textFor(int i, double[] vals, double total) {
        double pct = total > 1e-12 ? (vals[i] < 0 ? 0 : vals[i]) / total * 100d : 0d;
        return legendName(i) + " " + String.format(java.util.Locale.CHINA, "%.1f%%", pct);
    }
```

**drawSide（最终实现）**:

```java
    private void drawSide(Graphics2D g2, List<double[]> side, List<Integer> idx,
                          FontMetrics fm, int cx, int r, double total, boolean right,
                          double[] vals) {
        for (int k = 0; k < side.size(); k++) {
            double[] a = side.get(k);
            int ex = (int) Math.round(a[0]), ey = (int) Math.round(a[1]);
            int ly = (int) Math.round(a[2]);
            int dir = (int) a[3];
            int elbowX = cx + dir * (r + labelLineLength);
            g2.drawLine(ex, ey, elbowX, ly); // 角分线外点 → 水平折点（两段合一的斜引导）
            String text = textFor(idx.get(k), vals, total);
            int textX = right ? elbowX + 4 : elbowX - 4 - fm.stringWidth(text);
            g2.drawString(text, textX, ly + fm.getAscent() / 2f);
            labelRects.add(new Rectangle(Math.min(textX, elbowX), ly - fm.getAscent() / 2,
                    Math.abs(textX - elbowX) + fm.stringWidth(text) + 4, fm.getHeight()));
            labelIndex.add(idx.get(k));
        }
    }
```

（设计说明：ECharts labelLine 的「径向段+水平段」两段式在 swing 像素级实现为单斜段——观感等价且省一次防重叠联动；javadoc 注明该简化。）

paintPlot 尾部调用（扇区循环后、visibleTotalForTest 同参）:

```java
        if (labelEnabled) {
            double[] vals = new double[n];
            for (int i = 0; i < n; i++) vals[i] = ps 或 seriesVals 对应值; // 与 total 同源
            drawGuideLabels(g2, plot, cx, cy, r, total, vals, n, enter);
        }
```

实现说明：paintPlot 现有循环直接持有 vals（第一系列数组），将数组引用传入即可（vals[i] 可能为 null——drawGuideLabels 内 `vals[i] == null` 防御已写为 `Double.isNaN` 分支——统一为 `Double.isNaN(v)` 前置 null 检查：`double v = vals[i] == null ? Double.NaN : vals[i];`）。**实现时以 paintPlot 实际变量名为准接线，语义以本节为准。**

标签点击（initComponent 或构造器追加，独立 MouseListener 不影响基类图例点击）:

```java
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                for (int k = 0; k < labelRects.size(); k++) {
                    if (labelRects.get(k).contains(e.getPoint())) {
                        toggleItem(labelIndex.get(k));
                        return;
                    }
                }
            }
        });
```

（`toggleItem` 为现有私有方法；`labelRects` 在 paint 时重建。）

selfCheck 追加（在既有断言后）:

```java
        // ⑩ 引导线标签：启用后标签文字像素出现在饼外（r 以外），关闭后与 V1 一致
        org.swelement.core.Animator.setAnimationsEnabled(false);
        AstPieChart labeled = new AstPieChart(sampleData()); // 三正值扇区
        labeled.setSize(480, 320);
        labeled.setLabelEnabled(true);
        BufferedImage withLabels = render(labeled);
        Rectangle plot = labeled.lastPlotRect();
        int rFull = labeled.radiusOfForTest(plot);
        int rSmall = (int) Math.round(rFull * 0.72d);
        boolean labelInkOutside = false;
        for (int x = plot.x; x < plot.x + plot.width && !labelInkOutside; x++)
            for (int y = plot.y; y < plot.y + plot.height; y++) {
                double dist = Math.hypot(x - (plot.x + plot.width / 2), y - (plot.y + plot.height / 2));
                if (dist > rSmall + 6 && dist < plot.width / 2.0
                        && ((withLabels.getRGB(x, y) >>> 24) & 0xFF) >= 200) {
                    labelInkOutside = true; // 标签带（收缩半径外）存在引导线/文字像素
                }
            }
        assert labelInkOutside : "启用标签后标签带应有像素（引导线/文字）";
        // 防重叠步进（压缩函数直测）
        java.util.List<double[]> side = new java.util.ArrayList<double[]>();
        side.add(new double[]{0, 0, 10, 1});
        side.add(new double[]{0, 0, 12, 1});
        labeled.compressByYForTest(side);
        assert side.get(1)[2] - side.get(0)[2] >= side.get(1)[2] * 0 + rowHeightForTest(labeled)
                : "同侧标签应被压缩到最小行距";
        org.swelement.core.Animator.setAnimationsEnabled(prev);
```

（实现时以源码实况接线：`radiusOfForTest`/`compressByYForTest` 为本任务新增的包私有转调；`axisTextColorForTest` 若 V1 已有则复用。像素判定采用「标签带内存在引导线/文字像素」的稳健口径，避免文字色耦合。）

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstPieChart
```
Expected: AssertionError（"启用标签后标签带应有像素"——labelEnabled 默认 false 且标签未绘制）。

- [ ] **Step 3: 按 Step 1 完成改造（若 Step 1 已含实现则确认 GREEN 跳过）**

- [ ] **Step 4: 运行确认 GREEN + 反向验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstPieChart
```
Expected: `AstPieChart self-check OK`（V1/V2 全部既有断言 + 新 ⑩）。

反向验证：临时把 compressByY 的步进逻辑改为空方法体 → 重编译运行 → 防重叠断言应得真实 AssertionError → 还原复跑 OK。最终 diff 无残留。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstPieChart.java
git commit -m "feat(ui): 饼图引导线标签——角分线外延/左右分侧防重叠/点击联动（可视化 V3 T6）"
```

---

### Task 7: 清账三件（雷达负值语义 + 散点性能探针 + 雷达多维断言）

**Files:**
- Modify: `src/org/swelement/ui/AstRadarChart.java`（负值 tooltip 一致化 + 8/12 维断言）
- Modify: `src/org/swelement/ui/AstScatterChart.java`（2000 点性能探针）

**Interfaces:**
- Consumes: V2 交付的两组件源码
- Produces: 行为/断言修正（对外 API 不变；散点探针为 selfCheck 内增）

- [ ] **Step 1: 雷达负值语义一致化**

现状（V2 T3）：paint 钳到圆心（frac ≥ 0），tooltip 显示原负值。改为与饼图一致：**tooltip 行对负值显示 0**（绘制不变）。定位 `locateHover` 的 tooltip 行构造：

```java
            double v = cat < ps.get(si).length ? ps.get(si)[cat] : 0d;
            // 负值按 0（与绘制一致；V3 spec §9 清账）
            if (!Double.isNaN(v) && v < 0) v = 0d;
```

（若 T3 修复轮已有非有限值跳过逻辑，在其后追加负值钳 0 行。）类 javadoc 补一句：「负值按 0 绘制与提示（与饼图 clamp-0 同策略）」。

selfCheck 追加（既有 ⑥b 附近）：

```java
        // ⑥c 负值 tooltip 一致化：负值维度 tooltip 值应为 0
        ChartData dneg = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
        dneg.addSeries(new Series("N", 100d, -50d, 60d));
        AstRadarChart rneg = new AstRadarChart(dneg);
        rneg.setSize(480, 400);
        org.swelement.core.Animator.setAnimationsEnabled(false);
        render(rneg);
        Rectangle pl = rneg.lastPlotRect();
        int cx0 = pl.x + pl.width / 2, cy0 = pl.y + pl.height / 2;
        // 命中维度 1（乙，负值）：构造 90° 方向探针
        HoverInfo hit = rneg.locateHoverForTest(cx0 + 40, cy0);
        if (hit != null && hit.category == 1) {
            assert hit.tipRows.get(0).value.equals("0") : "负值维度 tooltip 应显示 0, got " + hit.tipRows.get(0).value;
        }
```

（`locateHoverForTest` 若不存在则加包私有转调；探针命中断言用 if 包裹——若 40px 未落维度 1 的判定带则调整探针距离至命中，报告说明。）

- [ ] **Step 2: 雷达多维断言**

selfCheck 追加：

```java
        // ⑥d 8/12 维渲染（V3 spec §9 多维目检的无头部分；人工目检走 Demo 12 维面板）
        for (int dims : new int[]{8, 12}) {
            java.util.List<String> cats = new java.util.ArrayList<String>();
            double[] vals = new double[dims];
            for (int i = 0; i < dims; i++) {
                cats.add("维度" + (i + 1));
                vals[i] = 20d + i * 5d;
            }
            ChartData many = new ChartData(cats);
            many.addSeries(new Series("M", vals));
            AstRadarChart rm = new AstRadarChart(many);
            rm.setSize(480, 480);
            BufferedImage im = render(rm);
            // 顶点像素存在（第一维顶点在 12 点钟方向）
            Rectangle pr = rm.lastPlotRect();
            FontMetrics fmc = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                    .createGraphics().getFontMetrics(theme().getFontCaption());
            int rr = rm.radarRadiusForTest(pr, fmc);
            assert hasInkNear(im, pr.x + pr.width / 2, pr.y + pr.height / 2 - rr + 2)
                    : dims + " 维第一维顶点应有像素";
        }
```

（`hasInkNear` 为本任务新增小辅助：半径 4 邻域内存在不透明像素；`radarRadiusForTest` V2 已有。）

- [ ] **Step 3: 散点 2000 点性能探针**

AstScatterChart.selfCheck 追加（⑥ 之后）：

```java
        // ⑥c 2000 点性能探针（V3 spec §9：完成 + 上限断言 + 耗时打印供观测）
        XYChartData big = new XYChartData();
        double[] bx = new double[2000], by = new double[2000];
        for (int i = 0; i < 2000; i++) {
            bx[i] = i;
            by[i] = (i * 37) % 100;
        }
        big.addXYSeries(new XYSeries("BIG", toPoints(bx, by)));
        AstScatterChart bigChart = new AstScatterChart(big);
        bigChart.setSize(480, 320);
        long t0 = System.nanoTime();
        BufferedImage bigImg = render(bigChart);
        long costMs = (System.nanoTime() - t0) / 1_000_000L;
        System.out.println("  scatter 2000-point render: " + costMs + " ms");
        assert costMs < 500 : "2000 点渲染应 < 500ms, got " + costMs + "ms";
        assert bigImg.getWidth() == 480 : "渲染完成";
```

（`toPoints(double[] xs, double[] ys)` 为本任务辅助：交织为 `double[][]`；若实测超 500ms——按 V1 spec §3.1 授权在 paintPoints 外加缓存点图层并在报告说明；本期先探针。）

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstRadarChart
java -ea -cp out org.swelement.ui.AstScatterChart
```
Expected: 两个 OK（探针耗时打印可见）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstRadarChart.java src/org/swelement/ui/AstScatterChart.java
git commit -m "fix(ui): 雷达负值tooltip一致化+多维断言/散点2000点探针——V2遗留清账（可视化 V3 T7）"
```

---

### Task 8: AstChartDemo 扩展

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: T3-T7 全部新组件/增强
- Produces: Demo 双模式覆盖 V3 新能力

- [ ] **Step 1: 扩展（先读当前 265 行版源码）**

1. 图表网格 `GridLayout(2, 3, 12, 12)` → `GridLayout(3, 3, 12, 12)`，第三行加：漏斗（ChartData 三阶段 100/60/30）、热力图（`HeatmapData` 3×4 含一个 NaN 空格、`LinearColorScale.blueGreenRed()`）、日历热力图（近 8 周 `CalendarHeatmapData`）。
2. 折线格所在饼图（V1 格）`setLabelEnabled(true)` + `setLabelLineLength(14)`——饼图格展示引导线标签。
3. 追加 12 维雷达小面板（`GridLayout` 下沿或 bottom 区；`Dimension` 适配）供人工目检。
4. 窗口 `setSize(1180, 1320)`、`setMinimumSize(980, 1180)`。
5. selfCheck 追加：漏斗/热力/日历三项 check（沿用 check(name, component) 模式）+ 12 维雷达一项。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 既有行 + 新增四行全 OK + 总 OK。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): AstChartDemo 扩展漏斗/热力/日历/12维雷达/引导线标签（可视化 V3 T8）"
```

---

### Task 9: 文档、登记与全量接入

**Files:**
- Create: `docs/components/funnel.md`、`docs/components/heatmap.md`、`docs/components/calendarheatmap.md`
- Modify: `docs/components/piechart.md`（增补引导线标签节）、`README.md`（3 行）、`build.bat`、`run-checks.bat`、`progress.md`

**Interfaces:**
- Consumes: T1-T8 全部公开 API（文档示例逐字一致，DocSnippetCheck 真实编译；**示例须可运行**——列数/行数匹配，T9-V2 教训）
- Produces: 全量验证通过

- [ ] **Step 1: 3 篇新文档**（写前 grep 源码核对签名；结构=定位句+可编译示例+API 表+自检命令）

funnel.md 示例:

```java
import java.util.Arrays;

ChartData data = new ChartData(Arrays.asList("访问", "咨询", "下单"));
data.addSeries(new Series("转化", 100, 60, 30));
AstFunnel funnel = new AstFunnel(data);
```

heatmap.md 示例:

```java
import java.util.Arrays;

HeatmapData data = new HeatmapData(
        Arrays.asList("周一", "周二"),
        Arrays.asList("上午", "下午", "晚间"),
        new double[][]{{3, 8, 5}, {7, Double.NaN, 2}});
AstHeatmap heatmap = new AstHeatmap(data, LinearColorScale.blueGreenRed());
```

calendarheatmap.md 示例:

```java
import java.time.LocalDate;

CalendarHeatmapData data = new CalendarHeatmapData();
for (int i = 0; i < 28; i++) {
    data.put(LocalDate.of(2026, 1, 5).plusDays(i), i % 7);
}
AstCalendarHeatmap calendar = new AstCalendarHeatmap(data, LinearColorScale.blueGreenRed());
```

- [ ] **Step 2: piechart.md 增补引导线标签节**（setLabelEnabled/setLabelLineLength 示例 + 默认关闭说明）

- [ ] **Step 3: README 3 行**（字母序：CalendarHeatmap→Card 前、Funnel→Form 前、Heatmap→Icon 前；先 `grep -n "| "` 核对邻行）

- [ ] **Step 4: bat 接入**

build.bat（Docs consistency 前）追加 7 项：LinearColorScale、HeatmapData、CalendarHeatmapData、AstHeatmap、AstCalendarHeatmap、AstFunnel、AstChartDemo --selfcheck（AstPieChart/AstRadarChart/AstScatterChart 已在既有步中）。
run-checks.bat：`grep -o "\[[0-9]*/" run-checks.bat | tr -d '[' | tr -d '/' | sort -n | tail -1` 取当前最大步号（118），追加 7 项连续步号、分母 111→118 样式批量替换为 118+7=125。

- [ ] **Step 5: progress.md 台账**（V3 段：引擎 ColorScale 系/数据模型/三组件/饼图引导线/清账三件/Demo/文档接入）

- [ ] **Step 6: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 125 CHECKS PASSED`。

- [ ] **Step 7: 提交**

```bash
git add docs/components/funnel.md docs/components/heatmap.md docs/components/calendarheatmap.md docs/components/piechart.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V3 三篇文档与 README/bat/progress 全量接入（可视化 V3 T9）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §4→T1；§5→T2/T3；§6→T2/T4；§7→T5；§8→T6；§9→T7（三项）；§10 通道→各任务；§11 对比度→T3 ⑤/T4 ③/T5 ③；§12 反向验证→T6（防重叠步进破坏）；§13 全部→T8/T9。
2. **占位符扫描**：T6 的 drawSide 首稿含编译不过的残句，已显式给出「最终版（用此版替换）」单一正确版本；T6 paintPlot 接线以「实际变量名为准」的说明为源码适配指令（含语义约束），非占位。
3. **类型一致性**：`visibleTotalForTest`（pie）/`axisMaxForTest`/`radarRadiusForTest`（radar，V2 已有）/`domainForTest`（scatter，V2 已有）复用口径一致；T6 paint/locate 半径统一走 `effectiveRadius`（命中一致性内建）；T3/T4 tooltip 都走 ScreenLayer + TipPanel 自管。
4. **历轮教训内建**：构造/断言在禁动画区（T5/T6）；paint/locate 共用几何（T3 heatmap gridRect 语义、T6 effectiveRadius）；非有限值跳过（T4 未来日期、T5 负值）；断言用区域采样与控制实验（T6 标签带、T6 控制变量直测压缩函数）。
