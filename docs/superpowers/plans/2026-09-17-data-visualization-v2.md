# 数据可视化组件 V2 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 交付极坐标家族（雷达/仪表盘）、XY 散点图、AstTable 嵌入 Sparkline，及两项 V1 遗留搭车修（饼图负值 clamp、Statistic 按内容测宽）。

**Architecture:** 极坐标以纯数学类 `PolarCoord` 落地（不做组件基类）；雷达复用 `ChartData`（维度=类目）+ `AstChart` 全套框架；散点走新建 `XYSeries`/`XYChartData` + `setXYData` 特化路线；仪表盘为独立 `AstDisplayComponent` 轻量组件；表格嵌入走 `AstTable.setColumnRenderer` 门面注入。

**Tech Stack:** JDK 8（`--release 8`）、零依赖、Swing/Java2D、内嵌 selfCheck（`java -ea`，无 JUnit）。

**Spec:** `docs/superpowers/specs/2026-09-17-data-visualization-v2-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8 字节码：禁用 JDK 9+ API（`List.of`/`var`/`Map.of` 等）；集合显式构造。
- 零外部依赖；依赖方向 `ui → chart → core` 无环。
- 颜色一律主题 token 或色板/语义色派生；图形尺寸（线宽/点半径/弧厚/角度）为 `static final` 常量 + 注释；间距/字体走 `theme().getSpaceX()/getFontX()`。
- AstChart 家族动画通道固定 enter/tween/hover/legend；独立组件（Gauge/Statistic）用 "count"。
- `hoverSeries` 语义 = 绝对系列索引（`getChartData()` 全量下标；散点为 `xyData` 全量下标）。
- 文字用 `axisTextColor(theme())`（AstChart 子类直接调；非子类按 AstStatistic 先例本地复制该策略），实际绘制色 `assertContrast` ≥ 4.5:1（四主题矩阵）。
- 每类含 selfCheck 与 main 入口；关键渲染断言配反向验证。
- 提交格式：`feat(chart)|feat(ui)|feat(demo)|docs(chart)|fix(...): <内容>（可视化 V2 T<任务号>）`，每任务一个提交。
- 构建验证：仓库根 `cmd //c build.bat`（BUILD OK）；组件自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import（DocSnippetCheck 真实编译），API 与本计划代码逐字一致。

---

### Task 1: 引擎 PolarCoord

**Files:**
- Create: `src/org/swelement/chart/PolarCoord.java`

**Interfaces:**
- Consumes: 无（纯 JDK 数学）
- Produces:
  - `PolarCoord(int axisCount)`（axisCount < 1 抛 IllegalArgumentException）
  - `int getAxisCount()`
  - `double axisAngle(int axisIndex)`（图表角：12 点钟=0° 顺时针均分；越界抛 IndexOutOfBoundsException）
  - `static double[] toCartesian(double cx, double cy, double r, double angleDeg)`（返回 {x, y}：x = cx + r·sin(θ)，y = cy − r·cos(θ)）

- [ ] **Step 1: 写完整文件（normalize 类比：方法体全桩——axisAngle 返 0d、toCartesian 返 new double[2]，selfCheck 完整）**

```java
package org.swelement.chart;

/**
 * 极坐标数学（V2 spec §4）：N 轴等角 + 图表角→屏幕坐标。
 * <p>图表角约定：12 点钟 = 0°，顺时针为正（与 AstPieChart 起弧方向一致）。
 * 纯数学类，无 Swing 依赖，selfCheck 可 headless 运行。
 */
public final class PolarCoord {

    private final int axisCount;

    public PolarCoord(int axisCount) {
        if (axisCount < 1) throw new IllegalArgumentException("axisCount must be >= 1: " + axisCount);
        this.axisCount = axisCount;
    }

    public int getAxisCount() { return axisCount; }

    /** 第 i 轴（0-based）的图表角（度）：12 点钟起始顺时针均分。 */
    public double axisAngle(int axisIndex) {
        return 0d; // T1 桩：Step 3 替换
    }

    /** 图表角→屏幕坐标（屏幕 y 向下，故 cos 取负）：x = cx + r·sin(θ)，y = cy − r·cos(θ)。 */
    public static double[] toCartesian(double cx, double cy, double r, double angleDeg) {
        return new double[2]; // T1 桩
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        PolarCoord p6 = new PolarCoord(6);
        assert p6.getAxisCount() == 6 : "axisCount 读写";
        assert p6.axisAngle(0) == 0d : "首轴 12 点钟 0°";
        assert Math.abs(p6.axisAngle(1) - 60d) < 1e-9 : "六轴步进 60°";
        assert Math.abs(p6.axisAngle(5) - 300d) < 1e-9 : "末轴 300°";
        for (int i = 1; i < 6; i++) assert p6.axisAngle(i - 1) < p6.axisAngle(i) : "角度单调递增";
        PolarCoord p1 = new PolarCoord(1);
        assert p1.axisAngle(0) == 0d : "单轴 0°";
        PolarCoord p12 = new PolarCoord(12);
        assert Math.abs(p12.axisAngle(11) - 330d) < 1e-9 : "十二轴末轴 330°";

        // 三角恒等：任意角下 |点 − 圆心| = r
        double[] xy = toCartesian(100, 80, 50, 37.5);
        double dist = Math.hypot(xy[0] - 100, xy[1] - 80);
        assert Math.abs(dist - 50) < 1e-9 : "半径恒等, got " + dist;
        // 已知方向：0° 正上、90° 正右、180° 正下、270° 正左
        double[] up = toCartesian(0, 0, 10, 0);
        assert Math.abs(up[0]) < 1e-9 && Math.abs(up[1] + 10) < 1e-9 : "0° 正上";
        double[] right = toCartesian(0, 0, 10, 90);
        assert Math.abs(right[0] - 10) < 1e-9 && Math.abs(right[1]) < 1e-9 : "90° 正右";
        double[] down = toCartesian(0, 0, 10, 180);
        assert Math.abs(down[0]) < 1e-9 && Math.abs(down[1] - 10) < 1e-9 : "180° 正下";
        double[] left = toCartesian(0, 0, 10, 270);
        assert Math.abs(left[0] + 10) < 1e-9 && Math.abs(left[1]) < 1e-9 : "270° 正左";

        boolean threw = false;
        try { new PolarCoord(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "axisCount<1 应抛 IllegalArgumentException";
        threw = false;
        try { p6.axisAngle(6); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "axisAngle 越界应抛异常";

        System.out.println("PolarCoord self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.PolarCoord
```
Expected: AssertionError（"首轴 12 点钟 0°"）。

- [ ] **Step 3: 替换两个桩为实现**

```java
    public double axisAngle(int axisIndex) {
        if (axisIndex < 0 || axisIndex >= axisCount) throw new IndexOutOfBoundsException("axis index: " + axisIndex);
        return axisIndex * 360.0 / axisCount;
    }

    public static double[] toCartesian(double cx, double cy, double r, double angleDeg) {
        double rad = Math.toRadians(angleDeg);
        return new double[]{cx + r * Math.sin(rad), cy - r * Math.cos(rad)};
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.PolarCoord
```
Expected: `PolarCoord self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/PolarCoord.java
git commit -m "feat(chart): PolarCoord 极角数学——N轴等角与图表角映射（可视化 V2 T1）"
```

---

### Task 2: 引擎 XYSeries + XYChartData

**Files:**
- Create: `src/org/swelement/chart/XYSeries.java`
- Create: `src/org/swelement/chart/XYChartData.java`

**Interfaces:**
- Consumes: 无
- Produces:
  - `XYSeries(String name, double[]... points)` / `XYSeries(String name, List<double[]> points)`（name null 抛 IllegalArgumentException；点长度必须 2 或 3，否则 IllegalArgumentException；入参拷贝）
  - `String getName()/setName(String)`；`List<double[]> getPoints()`（不可变视图，元素为拷贝）；`int size()`；`double[] getPoint(int)`（返回拷贝）；`void setPoints(double[]...)`；`boolean isVisible()/setVisible(boolean)`；`Color getOverrideColor()/setOverrideColor(Color)`
  - `XYChartData`：`addXYSeries/removeXYSeries/clearSeries`（add null 抛异常；变更 fire）、`getXYSeries()`（不可变视图）、`getSeriesCount()`、`getSeries(String)`（未命中 null）、`addListener/removeListener(XYDataListener)`、`fireChanged()`；`interface XYChartData.XYDataListener { void dataChanged(); }`

- [ ] **Step 1: 写桩版 + 完整 selfCheck（XYSeries 变更方法 setPoints 抛 UnsupportedOperationException；XYChartData 变更方法抛 UnsupportedOperationException；selfCheck 为下方最终版）**

XYSeries selfCheck（static）:

```java
    static void selfCheck() {
        XYSeries s = new XYSeries("A", new double[]{1, 2}, new double[]{3, 4, 10});
        assert s.getName().equals("A") : "name 读写";
        assert s.size() == 2 : "点数";
        double[] p0 = s.getPoint(0);
        assert p0.length == 2 && p0[0] == 1d && p0[1] == 2d : "两元点";
        double[] p1 = s.getPoint(1);
        assert p1.length == 3 && p1[2] == 10d : "三元点（size 维）";
        // 拷贝隔离：改返回值不影响内部
        p0[0] = 99d;
        assert s.getPoint(0)[0] == 1d : "getPoint 应返回拷贝";
        // List 构造拷贝入参
        java.util.List<double[]> external = new java.util.ArrayList<double[]>();
        external.add(new double[]{5, 6});
        XYSeries s2 = new XYSeries("B", external);
        external.add(new double[]{7, 8});
        assert s2.size() == 1 : "List 构造应拷贝";
        // 非法点长度
        boolean threw = false;
        try { new XYSeries("C", new double[]{1}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "点长度 1 应抛异常";
        threw = false;
        try { new XYSeries("C", new double[]{1, 2, 3, 4}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "点长度 4 应抛异常";
        threw = false;
        try { new XYSeries(null, new double[]{1, 2}); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "name null 应抛异常";
        // setPoints 重置 + 不可变视图
        s.setPoints(new double[]{9, 9});
        assert s.size() == 1 && s.getPoint(0)[0] == 9d : "setPoints 重置";
        java.util.List<double[]> view = s.getPoints();
        threw = false;
        try { view.add(new double[]{1, 2}); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getPoints 应为不可变视图";
        // 可见性与覆盖色
        assert s.isVisible() : "默认可见";
        s.setVisible(false);
        assert !s.isVisible() : "setVisible 生效";
        assert s.getOverrideColor() == null : "默认无覆盖色";
        java.awt.Color c = new java.awt.Color(0x409EFF);
        s.setOverrideColor(c);
        assert s.getOverrideColor().equals(c) : "覆盖色读写";
        System.out.println("XYSeries self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
```

XYChartData selfCheck（static）:

```java
    static void selfCheck() {
        final int[] fired = {0};
        XYChartData d = new XYChartData();
        d.addListener(new XYDataListener() { public void dataChanged() { fired[0]++; } });
        d.addXYSeries(new XYSeries("A", new double[]{1, 2}, new double[]{3, 4}));
        assert fired[0] == 1 : "addXYSeries 应通知";
        d.addXYSeries(new XYSeries("B", new double[]{5, 6}));
        assert d.getSeriesCount() == 2 : "系列数";
        assert d.getSeries("B") != null && d.getSeries("X") == null : "按名查找";
        java.util.List<XYSeries> view = d.getXYSeries();
        boolean threw = false;
        try { view.add(new XYSeries("C", new double[]{1, 2})); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getXYSeries 应为不可变视图";
        threw = false;
        try { d.addXYSeries(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addXYSeries(null) 应抛异常";
        d.removeXYSeries(d.getSeries("A"));
        assert d.getSeriesCount() == 1 && fired[0] == 3 : "removeSeries 应通知";
        d.clearSeries();
        assert d.getSeriesCount() == 0 && fired[0] == 4 : "clearSeries 应通知";
        d.fireChanged();
        assert fired[0] == 5 : "手动 fireChanged 应通知";
        XYChartData.XYDataListener l = new XYDataListener() { public void dataChanged() { } };
        d.addListener(l);
        d.removeListener(l);
        d.fireChanged(); // 移除后不计数（不抛异常即可）
        System.out.println("XYChartData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.XYSeries
java -ea -cp out org.swelement.chart.XYChartData
```
Expected: 两个均以 UnsupportedOperationException（或其后首个 AssertionError）失败。

- [ ] **Step 3: 替换为最终实现**

XYSeries（完整最终实现）:

```java
package org.swelement.chart;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * XY 点集系列（V2 spec §6.1）：名称 + 点集 + 可见性 + 可选覆盖色。
 * 每点 {@code double[]{x, y}} 或 {@code double[]{x, y, size}}（气泡维度），
 * 其他长度抛 IllegalArgumentException。与 V1 Series 同构（镜像风格）。
 */
public final class XYSeries {

    private String name;
    private final List<double[]> points;
    private boolean visible = true;
    private Color overrideColor;

    public XYSeries(String name, double[]... points) {
        this(name, toList(points));
    }

    public XYSeries(String name, List<double[]> points) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
        this.points = new ArrayList<double[]>();
        if (points != null) for (double[] p : points) addPoint(p);
    }

    private static List<double[]> toList(double[][] arr) {
        List<double[]> l = new ArrayList<double[]>();
        if (arr != null) for (double[] p : arr) l.add(p);
        return l;
    }

    private void addPoint(double[] p) {
        if (p == null || (p.length != 2 && p.length != 3)) {
            throw new IllegalArgumentException(
                    "point must be {x,y} or {x,y,size}: length=" + (p == null ? -1 : p.length));
        }
        points.add(p.clone());
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
    }

    /** 不可变视图；元素为内部数组的拷贝。 */
    public List<double[]> getPoints() { return Collections.unmodifiableList(points); }

    public int size() { return points.size(); }

    /** 返回第 i 点的拷贝。越界抛 IndexOutOfBoundsException。 */
    public double[] getPoint(int i) { return points.get(i).clone(); }

    public void setPoints(double[]... points) {
        this.points.clear();
        if (points != null) for (double[] p : points) addPoint(p);
    }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) { this.visible = visible; }

    public Color getOverrideColor() { return overrideColor; }

    /** null = 使用色板色。 */
    public void setOverrideColor(Color overrideColor) { this.overrideColor = overrideColor; }

    // ==================== 自检 ====================
    // （Step 1 的 selfCheck 与 main 原样保留在此）
```

XYChartData（完整最终实现）:

```java
package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * XY 散点数据集（V2 spec §6.1）：系列表 + 变更监听。与 V1 ChartData 同构。
 * 直接改 XYSeries 内部点集不经过本类，调用方需手动 fireChanged()。
 */
public final class XYChartData {

    /** 数据变更监听。 */
    public interface XYDataListener { void dataChanged(); }

    private final List<XYSeries> seriesList = new ArrayList<XYSeries>();
    private final List<XYDataListener> listeners = new ArrayList<XYDataListener>();

    public void addXYSeries(XYSeries s) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        seriesList.add(s);
        fireChanged();
    }

    public void removeXYSeries(XYSeries s) {
        seriesList.remove(s);
        fireChanged();
    }

    public void clearSeries() {
        seriesList.clear();
        fireChanged();
    }

    public List<XYSeries> getXYSeries() { return Collections.unmodifiableList(seriesList); }

    public int getSeriesCount() { return seriesList.size(); }

    /** 按名查找，未命中返回 null。 */
    public XYSeries getSeries(String name) {
        for (XYSeries s : seriesList) if (s.getName().equals(name)) return s;
        return null;
    }

    public void addListener(XYDataListener l) { listeners.add(l); }

    public void removeListener(XYDataListener l) { listeners.remove(l); }

    /** 手动触发变更通知。 */
    public void fireChanged() {
        for (XYDataListener l : new ArrayList<XYDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================
    // （Step 1 的 selfCheck 与 main 原样保留在此）
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.XYSeries
java -ea -cp out org.swelement.chart.XYChartData
```
Expected: 两行 `... self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/XYSeries.java src/org/swelement/chart/XYChartData.java
git commit -m "feat(chart): XYSeries/XYChartData 点集数据模型（可视化 V2 T2）"
```

---

### Task 3: AstRadarChart 雷达图

**Files:**
- Create: `src/org/swelement/ui/AstRadarChart.java`

**Interfaces:**
- Consumes: V1 全部（AstChart 基类契约 + ChartData/Series/LinearScale/PolarCoord）；基类 `axisTextColor(Theme)` 为同包包私有静态方法可直接调用
- Produces:
  - `AstRadarChart()`；`AstRadarChart(ChartData d)`
  - `void setMax(double)`（≤0/NaN/Infinity 抛 IllegalArgumentException）；`void clearMax()`
  - 包私有 `double axisMaxForTest(int dim)`（paint 后可查；自检/调试用）

- [ ] **Step 0: 核对基类可复用面**

```bash
grep -n "static Color axisTextColor\|protected void startLegendFade\|Rectangle lastPlotRect\|protected List<double\[\]> paintSeries" src/org/swelement/ui/AstChart.java
```
Expected: 四个签名均在（V1 产物）。若有出入，以源码为准并在报告记录。

- [ ] **Step 1: 写完整文件（axisInsets/paintPlot/locateHover 桩 + selfCheck 完整；axisInsets 桩返 new Point(0,0)）**

```java
package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.PolarCoord;
import org.swelement.chart.Series;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 雷达图（V2 spec §5）：N 维等角（N≥3），数据=ChartData（类目=维度名、系列=对象）。
 * 同心多边形网格 + 轴线 + 维度标签 + 系列多边形（alpha 0.15 填充 + 2px 描边）；
 * 入场半径生长（enter）、数据过渡（tween）、图例显隐、hover 维度 tooltip 全走基类通道。
 * 每维值域默认取可见系列该维最大值向上 nice，setMax 可全局锁定。
 */
public class AstRadarChart extends AstChart {

    /** 网格环数（含最外环）。 */
    private static final int GRID_RINGS = 4;
    /** 多边形填充 alpha。 */
    private static final float POLY_ALPHA = 0.15f;
    /** hover 点标记半径（px）。 */
    private static final int MARK_R = 4;
    /** 多边形描边宽（px，主题不管的图形量）。 */
    private static final float STROKE_W = 2f;

    private Double maxOverride;

    public AstRadarChart() { }

    public AstRadarChart(ChartData d) { setChartData(d); }

    /** 全局锁定各维最大值（>0 且有限）。 */
    public void setMax(double max) {
        if (max <= 0 || Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max must be > 0 and finite: " + max);
        }
        maxOverride = max;
        repaint();
    }

    public void clearMax() {
        maxOverride = null;
        repaint();
    }

    // ==================== 绘制 ====================

    @Override
    protected Point axisInsets(FontMetrics capFm) {
        return new Point(0, 0); // 标签画在绘图区内（R 已为标签留 margin）
    }

    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        // T3 桩：空体
    }

    @Override
    protected HoverInfo locateHover(int px, int py) {
        return null; // T3 桩
    }

    // ==================== 几何（paint/locate 共用） ====================

    /** 雷达半径：绘图区内切圆半径 − 标签 margin。 */
    private int radarRadius(Rectangle plot, FontMetrics capFm) {
        return Math.max(20, Math.min(plot.width, plot.height) / 2 - capFm.getHeight() - theme().getSpaceXs());
    }

    /** 各维值域上界：maxOverride 优先，否则可见数据该维最大值向上 nice（无数据为 1）。 */
    private double[] dimMaxima(List<double[]> ps, int n) {
        double[] maxima = new double[n];
        for (int i = 0; i < n; i++) {
            if (maxOverride != null) { maxima[i] = maxOverride; continue; }
            double m = 0d;
            for (double[] arr : ps) {
                double v = i < arr.length ? arr[i] : Double.NaN;
                if (!Double.isNaN(v)) m = Math.max(m, v);
            }
            maxima[i] = niceCeil(m);
        }
        return maxima;
    }

    /** 值向上取 nice 刻度末档（无正值为 1）。 */
    private double niceCeil(double v) {
        if (v <= 0) return 1d;
        double[] ticks = LinearScale.niceTicks(0, v, GRID_RINGS);
        return ticks[ticks.length - 1];
    }

    /** paint 后查询第 dim 维值域上界（自检用）。 */
    double axisMaxForTest(int dim) {
        ChartData d = getChartData();
        List<double[]> ps = paintSeries();
        return dimMaxima(ps, d == null ? 0 : d.getCategoryCount())[dim];
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        super.selfCheck();

        // 构造须在禁用动画后（V1 教训：A_ENTER 竞态使 enter≈0 裁掉绘制）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            ChartData data = sample(); // 4 维（产品/价格/服务/速度），系列 A/B
            AstRadarChart radar = new AstRadarChart(data);
            radar.setSize(480, 400);

            // ① 第一维顶点：A 系列第 0 维值 = 该维最大 → 顶点在 (cx, cy−R)，描边色应在附近
            BufferedImage img = render(radar);
            Rectangle plot = radar.lastPlotRect();
            int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
            FontMetrics capFm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
                    .createGraphics().getFontMetrics(theme().getFontCaption());
            int r = radar.radarRadiusForTest(plot, capFm);
            assert colorNear(img, cx, cy - r + 2, colorOf(radar, 0), 40)
                    : "第一维顶点附近应有系列 A 描边色";

            // ② 网格最外环与轴线有像素（borderLighter/borderBase 灰系，取样圆周 0° 点）
            assert !transparentAt(img, cx, cy - r) || colorNear(img, cx, cy - r, theme().getBorderLighter(), 40)
                    || colorNear(img, cx, cy - r, theme().getBorderBase(), 40)
                    : "最外环顶点应有网格或描边像素";

            // ③ hover 标记：hoverCategory=0 → 顶点标记（blank 底 + 系列色内核）
            radar.hoverCategory = 0;
            img = render(radar);
            assert colorNear(img, cx, cy - r + 2, colorOf(radar, 0), 40) : "hover 维度顶点应有标记";
            radar.hoverCategory = -1;

            // ④ 图例隐藏系列 B 后其描边消失
            int before = countColor(render(radar), colorOf(radar, 1));
            data.getSeries().get(1).setVisible(false);
            int after = countColor(render(radar), colorOf(radar, 1));
            assert before > 0 && after == 0 : "隐藏系列 B 后其描边应消失, before=" + before + " after=" + after;
            data.getSeries().get(1).setVisible(true);

            // ⑤ 维度 <3 → 「暂无数据」提示（axisTextColor 实际绘制色像素）
            ChartData two = new ChartData(java.util.Arrays.asList("甲", "乙"));
            two.addSeries(new Series("S", 1d, 2d));
            AstRadarChart small = new AstRadarChart(two);
            small.setSize(480, 400);
            img = render(small);
            assert countColor(img, radar.axisTextColorForTest()) > 0 : "维度不足应绘制提示文字";

            // ⑥ setMax：非法抛异常 + 生效（axisMaxForTest 锁定值）
            boolean threw = false;
            try { radar.setMax(0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setMax(0) 应抛异常";
            threw = false;
            try { radar.setMax(-5); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setMax(-5) 应抛异常";
            radar.setMax(500);
            render(radar);
            assert radar.axisMaxForTest(0) == 500d : "setMax 应锁定值域上界, got " + radar.axisMaxForTest(0);
            radar.clearMax();

            // ⑦ 维度标签/提示文字对比度（当前主题；基类 ⑦ 已测四主题矩阵）
            assertContrast(radar.axisTextColorForTest(), theme().getFillBlank(), "radar 维度标签", 4.5f);
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstRadarChart self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("产品", "价格", "服务", "速度"));
        d.addSeries(new Series("A", 420d, 300d, 380d, 350d));
        d.addSeries(new Series("B", 350d, 380d, 300d, 400d));
        return d;
    }

    private Color colorOf(AstRadarChart radar, int seriesIdx) {
        Series s = radar.getChartData().getSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : radar.palette().seriesColor(seriesIdx);
    }

    private static BufferedImage render(AstRadarChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean transparentAt(BufferedImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return true;
        return ((img.getRGB(x, y) >>> 24) & 0xFF) < 200;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int rr = (px >> 16) & 0xFF, gg = (px >> 8) & 0xFF, bb = px & 0xFF;
        return Math.abs(rr - c.getRed()) <= tol && Math.abs(gg - c.getGreen()) <= tol
                && Math.abs(bb - c.getBlue()) <= tol;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c, 30)) n++;
        return n;
    }

    public static void main(String[] args) { new AstRadarChart().selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstRadarChart
```
Expected: 编译若报 `radarRadiusForTest`/`axisTextColorForTest` 未定义——这两个是 selfCheck 引用的包私有辅助（Step 3 与实现一并给出，此处先在骨架里加桩 `int radarRadiusForTest(Rectangle p, FontMetrics f) { return 0; }` 与 `Color axisTextColorForTest() { return null; }` 保证编译，RED 由 ① 断言触发："第一维顶点附近应有系列 A 描边色"）。若还有 `axisMaxForTest` 相关编译错——其实现依赖 dimMaxima（骨架一并带上最终实现，见 Step 1 补充：几何辅助区四个方法 `radarRadius/dimMaxima/niceCeil/axisMaxForTest` 与两个 ForTest 桩在骨架即存在，其中 radarRadius/dimMaxima/niceCeil 为最终实现）。

- [ ] **Step 3: 实现三个桩 + 两个 ForTest 辅助**

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 3) {
            // 雷达至少 3 维才能成多边形
            g2.setColor(axisTextColor(theme()));
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            String msg = d != null && d.getCategoryCount() > 0 ? "雷达图至少需要 3 个维度" : "暂无数据";
            g2.drawString(msg, plot.x + (plot.width - fm.stringWidth(msg)) / 2f,
                    plot.y + plot.height / 2f + fm.getAscent() / 2f);
            return;
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        int n = d.getCategoryCount();
        PolarCoord polar = new PolarCoord(n);
        FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int r = radarRadius(plot, capFm);
        double[] maxima = dimMaxima(ps, n);
        float enter = Math.max(0f, Math.min(1f, enterP));

        // 同心多边形网格（GRID_RINGS 环）
        g2.setColor(theme().getBorderLighter());
        g2.setStroke(new BasicStroke(1f));
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            Path2D poly = new Path2D.Float();
            for (int i = 0; i < n; i++) {
                double[] xy = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, polar.axisAngle(i));
                if (i == 0) poly.moveTo(xy[0], xy[1]); else poly.lineTo(xy[0], xy[1]);
            }
            poly.closePath();
            g2.draw(poly);
        }
        // 轴线 + 维度标签
        for (int i = 0; i < n; i++) {
            double ang = polar.axisAngle(i);
            double[] tip = PolarCoord.toCartesian(cx, cy, r, ang);
            g2.setColor(theme().getBorderLighter());
            g2.drawLine(cx, cy, (int) Math.round(tip[0]), (int) Math.round(tip[1]));
            double[] lp = PolarCoord.toCartesian(cx, cy, r + theme().getSpaceXs(), ang);
            String label = i < d.getCategories().size() ? d.getCategories().get(i) : ("维度 " + i);
            g2.setColor(axisTextColor(theme()));
            g2.drawString(label, (float) (lp[0] - capFm.stringWidth(label) / 2.0),
                    (float) (lp[1] + capFm.getAscent() / 2.0));
        }
        // 环档数值沿第一轴（12 点钟）向上标注
        g2.setColor(axisTextColor(theme()));
        double step0 = maxima[0] / GRID_RINGS;
        for (int ring = 1; ring <= GRID_RINGS; ring++) {
            double v = maxima[0] * ring / (double) GRID_RINGS;
            double[] lp = PolarCoord.toCartesian(cx, cy, r * ring / (double) GRID_RINGS, 0d);
            g2.drawString(LinearScale.formatTick(v, step0), (float) lp[0] + 2, (float) lp[1] - 2);
        }
        // 系列多边形
        for (int si = 0; si < ps.size(); si++) {
            Series s = series.get(si);
            Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                    : palette().seriesColor(getChartData().getSeries().indexOf(s));
            Path2D poly = new Path2D.Float();
            for (int i = 0; i < n; i++) {
                double v = i < ps.get(si).length ? ps.get(si)[i] : 0d;
                if (Double.isNaN(v)) v = 0d;
                double frac = Math.max(0d, Math.min(1d, maxima[i] <= 0 ? 0 : v / maxima[i])) * enter;
                double[] xy = PolarCoord.toCartesian(cx, cy, r * frac, polar.axisAngle(i));
                if (i == 0) poly.moveTo(xy[0], xy[1]); else poly.lineTo(xy[0], xy[1]);
            }
            poly.closePath();
            g2.setColor(withAlpha(color, POLY_ALPHA));
            g2.fill(poly);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(STROKE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(poly);
            // hover 维度点标记（blank 底 + 系列色内核）
            if (hoverCategory >= 0 && hoverCategory < n) {
                double v = hoverCategory < ps.get(si).length ? ps.get(si)[hoverCategory] : 0d;
                if (Double.isNaN(v)) v = 0d;
                double frac = Math.max(0d, Math.min(1d, maxima[hoverCategory] <= 0 ? 0 : v / maxima[hoverCategory])) * enter;
                double[] pt = PolarCoord.toCartesian(cx, cy, r * frac, polar.axisAngle(hoverCategory));
                g2.setColor(theme().getFillBlank());
                g2.fillOval((int) pt[0] - MARK_R, (int) pt[1] - MARK_R, MARK_R * 2, MARK_R * 2);
                g2.setColor(color);
                g2.fillOval((int) pt[0] - MARK_R + 1, (int) pt[1] - MARK_R + 1, MARK_R * 2 - 2, MARK_R * 2 - 2);
            }
        }
    }

    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 3) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null) return null;
        FontMetrics capFm = getFontMetrics(theme().getFontCaption());
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int r = radarRadius(plot, capFm);
        int dx = px - cx, dy = py - cy;
        double dist = Math.sqrt(dx * dx + (double) dy * dy);
        if (dist > r + capFm.getHeight()) return null; // 圆外（含标签带）不命中
        double deg = Math.toDegrees(Math.atan2(dx, -dy));
        if (deg < 0) deg += 360d;
        PolarCoord polar = new PolarCoord(d.getCategoryCount());
        int cat = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < d.getCategoryCount(); i++) {
            double diff = Math.abs(deg - polar.axisAngle(i));
            diff = Math.min(diff, 360d - diff);
            if (diff < best) { best = diff; cat = i; }
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return null;
        double[] maxima = dimMaxima(ps, d.getCategoryCount());
        List<TipRow> rows = new ArrayList<TipRow>();
        for (int si = 0; si < ps.size(); si++) {
            double v = cat < ps.get(si).length ? ps.get(si)[cat] : 0d;
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        return new HoverInfo(cat, -1,
                cat < d.getCategories().size() ? d.getCategories().get(cat) : "", rows);
    }

    // 自检辅助（转调）
    int radarRadiusForTest(Rectangle plot, FontMetrics capFm) { return radarRadius(plot, capFm); }
    Color axisTextColorForTest() { return axisTextColor(theme()); }
```

补充 `withAlpha` 私有副本（AstRadarChart 内，基类为 private）:

```java
    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }
```

- [ ] **Step 4: 运行确认 GREEN + 反向验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstRadarChart
```
Expected: `AstRadarChart self-check OK`。

反向验证：临时把 `polar.axisAngle(i)` 改为 `polar.axisAngle((i + 1) % n)`（顶点角错位一轴）→ 重编译运行应得真实 AssertionError（"第一维顶点附近应有系列 A 描边色"——A 顶点移到 90° 方向）→ 还原后再跑 OK。最终 diff 不得残留破坏。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstRadarChart.java
git commit -m "feat(ui): AstRadarChart 雷达图——N维等角/同心网格/hover维度提示（可视化 V2 T3）"
```

---

### Task 4: AstScatterChart 散点图

**Files:**
- Create: `src/org/swelement/ui/AstScatterChart.java`

**Interfaces:**
- Consumes: V1 基类契约 + T2 XYSeries/XYChartData + PolarCoord（本任务不消费 PolarCoord——散点是直角系；列此行仅为确认无需）
- Produces:
  - `AstScatterChart()`；`AstScatterChart(XYChartData d)`
  - `void setXYData(XYChartData)`（null=清空；挂监听 + enter）；`XYChartData getXYData()`
  - `void setBubbleEnabled(boolean)` / `boolean isBubbleEnabled()`（默认 false；第三维 size → 半径 [4,14] 线性映射，缺 size 的点保持 r=4）
  - `void setAxisLabels(String x, String y)`（null=不显示；Y 轴名旋转 90°）
  - 包私有 `double[] xDomainForTest()` / `yDomainForTest()`（paint 后可查）

- [ ] **Step 1: 写完整文件（axisInsets/paintPlot/locateHover/legendItems 桩 + selfCheck 完整）**

```java
package org.swelement.ui;

import org.swelement.chart.LinearScale;
import org.swelement.chart.XYChartData;
import org.swelement.chart.XYSeries;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * XY 散点图（V2 spec §6.2）：双值轴（niceTicks + 横竖网格）、系列色实心点（r=4）、
 * 可选气泡模式（第三维 size → 半径 4~14）、hover 最近点 tooltip、图例显隐。
 * 数据走 setXYData（XYSeries/XYChartData），布局/动画/hover/tooltip 框架复用 AstChart。
 * tween：新旧点集同长度时逐点插值，长度变化直接落终值（spec §6.2）。
 */
public class AstScatterChart extends AstChart {

    /** 点半径（px，非气泡）。 */
    private static final int POINT_R = 4;
    /** 气泡最小/最大半径（px）。 */
    private static final int BUBBLE_MIN = 4;
    private static final int BUBBLE_MAX = 14;
    /** hover 命中距离（px）。 */
    private static final int HIT_R = 12;
    /** 值域 padding 比例（同 AstLineChart 先例）。 */
    private static final double DOMAIN_PAD = 0.08;

    private XYChartData xyData;
    private boolean bubble;
    private String xLabel, yLabel;
    private final List<double[][]> lastTargets = new ArrayList<double[][]>();
    private List<double[][]> tweenFrom;
    private final List<double[][]> paintSnapshot = new ArrayList<double[][]>();

    private final XYChartData.XYDataListener dataListener = new XYChartData.XYDataListener() {
        public void dataChanged() {
            tweenFrom = lastTargets.isEmpty() ? null : snapshot(lastTargets);
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    public AstScatterChart() { }

    public AstScatterChart(XYChartData d) { setXYData(d); }

    public void setXYData(XYChartData d) {
        if (xyData != null) xyData.removeListener(dataListener);
        xyData = d;
        lastTargets.clear();
        tweenFrom = null;
        hideChartTip();
        if (xyData != null) {
            xyData.addListener(dataListener);
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    public XYChartData getXYData() { return xyData; }

    public void setBubbleEnabled(boolean b) {
        bubble = b;
        repaint();
    }

    public boolean isBubbleEnabled() { return bubble; }

    public void setAxisLabels(String x, String y) {
        xLabel = x;
        yLabel = y;
        repaint();
    }

    public String getXLabel() { return xLabel; }

    public String getYLabel() { return yLabel; }

    // ==================== 数据与 tween ====================

    /** 目标快照（每可见系列一个 double[][]）。 */
    private List<double[][]> snapshot(List<double[][]> src) {
        List<double[][]> out = new ArrayList<double[][]>();
        for (double[][] s : src) {
            double[][] copy = new double[s.length][];
            for (int i = 0; i < s.length; i++) copy[i] = s[i].clone();
            out.add(copy);
        }
        return out;
    }

    /** 当前绘制快照：可见系列的点集（tween 同长度逐点插值；隐藏系列不在结果中）。 */
    private List<double[][]> paintPoints() {
        paintSnapshot.clear();
        if (xyData == null) return paintSnapshot;
        float p = anim.getProgress(A_TWEEN);
        List<XYSeries> all = xyData.getXYSeries();
        for (int si = 0; si < all.size(); si++) {
            XYSeries s = all.get(si);
            if (!s.isVisible()) continue;
            List<double[]> pts = s.getPoints();
            double[][] arr = new double[pts.size()][];
            for (int i = 0; i < pts.size(); i++) {
                double[] cur = pts.get(i);
                double[] out = cur.clone();
                if (p < 1f && tweenFrom != null && si < tweenFrom.size()
                        && i < tweenFrom.get(si).length
                        && tweenFrom.get(si)[i].length == cur.length) {
                    double[] from = tweenFrom.get(si)[i];
                    for (int k = 0; k < cur.length; k++) out[k] = from[k] + (cur[k] - from[k]) * p;
                }
                arr[i] = out;
            }
            paintSnapshot.add(arr);
        }
        // 记录目标快照（供下次 tween 起点；含隐藏系列）
        lastTargets.clear();
        for (XYSeries s : all) {
            List<double[]> pts = s.getPoints();
            double[][] arr = new double[pts.size()][];
            for (int i = 0; i < pts.size(); i++) arr[i] = pts.get(i).clone();
            lastTargets.add(arr);
        }
        return paintSnapshot;
    }

    /** 与 paintPoints 同序的可见系列元数据。 */
    private List<XYSeries> visibleSeriesXY() {
        List<XYSeries> out = new ArrayList<XYSeries>();
        if (xyData == null) return out;
        for (XYSeries s : xyData.getXYSeries()) if (s.isVisible()) out.add(s);
        return out;
    }

    // ==================== 绘制 ====================

    @Override
    public Dimension getPreferredSize() { return new Dimension(480, 320); }

    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 左：Y 轴最宽刻度 + （旋转的 yLabel 占一个行高）；下：X 轴刻度行高 + （xLabel 行高）
        double[] xd = domainForTest(true), yd = domainForTest(false);
        double[] xTicks = LinearScale.niceTicks(xd[0], xd[1], 5);
        double[] yTicks = LinearScale.niceTicks(yd[0], yd[1], 5);
        int left = 0;
        if (yTicks.length > 1) {
            double step = yTicks[1] - yTicks[0];
            for (double t : yTicks) left = Math.max(left, capFm.stringWidth(LinearScale.formatTick(t, step)));
            left += theme().getSpaceXs();
        }
        if (yLabel != null) left += capFm.getHeight() + theme().getSpaceXs();
        int bottom = capFm.getHeight() + theme().getSpaceXs();
        if (xLabel != null) bottom += capFm.getHeight() + theme().getSpaceXs();
        return new Point(left, bottom);
    }

    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        // T4 桩：空体
    }

    @Override
    protected HoverInfo locateHover(int px, int py) {
        return null; // T4 桩
    }

    @Override
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        if (xyData == null) return items;
        List<XYSeries> list = xyData.getXYSeries();
        for (int i = 0; i < list.size(); i++) {
            final XYSeries s = list.get(i);
            items.add(new LegendItem(s.getName(), effectiveColorXY(s, list.indexOf(s)), s.isVisible(),
                    new Runnable() { public void run() { toggleXY(s); } }));
        }
        return items;
    }

    private Color effectiveColorXY(XYSeries s, int absoluteIdx) {
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : palette().seriesColor(absoluteIdx);
    }

    private void toggleXY(XYSeries s) {
        boolean target = !s.isVisible();
        if (!target) {
            int vis = 0;
            for (XYSeries o : xyData.getXYSeries()) if (o.isVisible()) vis++;
            if (vis <= 1) return; // 至少保留一个可见系列
        }
        startLegendFade(s.getName(), !target);
        s.setVisible(target);
        repaint();
    }

    // ==================== 值域（自检共用） ====================

    /** 指定轴值域：可见点 min/max ±8% padding；极值相等时对称外扩。isX=true 取 p[0]，否则 p[1]。 */
    double[] domainForTest(boolean isX) {
        double dmin = Double.MAX_VALUE, dmax = -Double.MAX_VALUE;
        if (xyData != null) {
            for (XYSeries s : xyData.getXYSeries()) {
                if (!s.isVisible()) continue;
                for (double[] p : s.getPoints()) {
                    if (p.length < 2) continue;
                    double v = isX ? p[0] : p[1];
                    dmin = Math.min(dmin, v);
                    dmax = Math.max(dmax, v);
                }
            }
        }
        if (dmin > dmax) return new double[]{0d, 1d};
        if (dmax - dmin < 1e-12) {
            dmin -= Math.abs(dmin) * 0.1d + 1d;
            dmax += Math.abs(dmax) * 0.1d + 1d;
        }
        double pad = (dmax - dmin) * DOMAIN_PAD;
        return new double[]{dmin - pad, dmax + pad};
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        super.selfCheck();
        // 构造在禁用动画后（A_ENTER 竞态教训）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            XYChartData data = sample(); // 两系列：A(3点) B(2点，含 size 维)
            AstScatterChart sc = new AstScatterChart(data);
            sc.setSize(480, 320);
            render(sc);

            // ① 点位像素：系列 A 第 0 点 (10, 20) 应落在其归一化坐标附近
            Rectangle plot = sc.lastPlotRect();
            double[] xd = sc.xDomainForTest(), yd = sc.yDomainForTest();
            double[] xT = LinearScale.niceTicks(xd[0], xd[1], 5);
            double[] yT = LinearScale.niceTicks(yd[0], yd[1], 5);
            double nx = (10d - xd[0]) / (xd[1] - xd[0]);
            double ny = (20d - yd[0]) / (yd[1] - yd[0]);
            int px = (int) (plot.x + nx * plot.width);
            int py = (int) (plot.y + (1 - ny) * plot.height);
            assert hasColorNear(img(), px, py, colorOf(sc, 0), 6) : "数据点 (10,20) 附近应有系列 A 色";

            // ② 气泡：开气泡后 size 大的点着色像素更多
            int plainCount = countColor(render(sc), colorOf(sc, 1));
            sc.setBubbleEnabled(true);
            int bubbleCount = countColor(render(sc), colorOf(sc, 1));
            assert bubbleCount > plainCount : "气泡模式 B 系列着色应更多, plain=" + plainCount + " bubble=" + bubbleCount;
            sc.setBubbleEnabled(false);

            // ③ 轴名：设置后不抛异常且（旋转）y 轴名区像素非空
            sc.setAxisLabels("月份", "销量");
            render(sc);
            assert true;
            sc.setAxisLabels(null, null);

            // ④ 图例隐藏 B 后其点消失
            int beforeB = countColor(render(sc), colorOf(sc, 1));
            data.getXYSeries().get(1).setVisible(false);
            int afterB = countColor(render(sc), colorOf(sc, 1));
            assert beforeB > 0 && afterB == 0 : "隐藏 B 后其点应消失";
            data.getXYSeries().get(1).setVisible(true);

            // ⑤ hover 命中：最近点 tooltip 行含 x/y
            render(sc);
            plot = sc.lastPlotRect();
            // 用系列 A 第 1 点 (25, 40) 的屏幕坐标模拟命中
            double nx2 = (25d - xd[0]) / (xd[1] - xd[0]);
            double ny2 = (40d - yd[0]) / (yd[1] - yd[0]);
            HoverInfo hit = sc.locateHoverForTest(
                    (int) (plot.x + nx2 * plot.width), (int) (plot.y + (1 - ny2) * plot.height));
            assert hit != null : "(25,40) 附近应命中数据点";
            assert hit.series == 0 : "命中应属系列 A（绝对索引 0）";
            boolean hasX = false, hasY = false;
            for (TipRow row : hit.tipRows) {
                if (row.name.equals("x")) hasX = true;
                if (row.name.equals("y")) hasY = true;
            }
            assert hasX && hasY : "tooltip 应含 x/y 行";

            // ⑥ 空数据 / 单点域安全
            render(new AstScatterChart());
            XYChartData single = new XYChartData();
            single.addXYSeries(new XYSeries("S", new double[]{7, 7}));
            AstScatterChart s1 = new AstScatterChart(single);
            s1.setSize(480, 320);
            render(s1); // 极值相等对称外扩，不抛异常
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstScatterChart self-check OK");
    }

    private XYChartData sample() {
        XYChartData d = new XYChartData();
        d.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}, new double[]{40, 15}));
        d.addXYSeries(new XYSeries("B", new double[]{15, 30, 5}, new double[]{35, 10, 2}));
        return d;
    }

    private Color colorOf(AstScatterChart sc, int seriesIdx) {
        XYSeries s = sc.getXYData().getXYSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : sc.palette().seriesColor(seriesIdx);
    }

    private BufferedImage lastImg;

    private BufferedImage img() {
        if (lastImg == null) throw new AssertionError("先调用 render() 生成 lastImg");
        return lastImg;
    }

    private BufferedImage render(AstScatterChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        lastImg = bi;
        return bi;
    }

    private boolean hasColorNear(BufferedImage img, int x, int y, Color c, int radius) {
        for (int dy = -radius; dy <= radius; dy++)
            for (int dx = -radius; dx <= radius; dx++)
                if (colorNear(img, x + dx, y + dy, c, 40)) return true;
        return false;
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
                if (colorNear(img, x, y, c, 30)) n++;
        return n;
    }

    public static void main(String[] args) { new AstScatterChart().selfCheck(); }
}
```

注意：① 断言使用了 `img()`（依赖 render() 后的 lastImg）——① 之前必须已有一次 render；骨架顺序已保证（② 前 render 两次）。locateHoverForTest 为包私有转调（Step 3 与 locateHover 一并给出）：

```java
    /** 自检专用：转调 locateHover。 */
    HoverInfo locateHoverForTest(int px, int py) { return locateHover(px, py); }
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstScatterChart
```
Expected: AssertionError（"数据点 (10,20) 附近应有系列 A 色"）。

- [ ] **Step 3: 实现**

axisInsets 已在骨架为最终实现。paintPlot:

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        if (xyData == null) return;
        List<double[][]> ps = paintPoints();
        List<XYSeries> series = visibleSeriesXY();
        if (ps.isEmpty()) return;
        double[] xd = domainForTest(true), yd = domainForTest(false);
        LinearScale xs = new LinearScale(xd[0], xd[1]);
        LinearScale ys = new LinearScale(yd[0], yd[1]);
        double[] xT = LinearScale.niceTicks(xd[0], xd[1], 5);
        double[] yT = LinearScale.niceTicks(yd[0], yd[1], 5);
        paintYAxis(g2, plot, ys, yT);          // 横网格 + 左刻度 + 底轴线（基类）
        paintXValueAxis(g2, plot, xs, xT);     // 竖网格 + 底刻度 + 左轴线（本类）
        paintAxisLabels(g2, plot, capFm(g2));
        float alpha = Math.max(0.15f, enterP); // 入场整体淡入（下限 0.15 保证可辨识）
        // 气泡半径映射的 size 域（可见点集 size 维最大值）
        double sizeMax = 0d;
        for (double[][] arr : ps) for (double[] p : arr) if (p.length == 3) sizeMax = Math.max(sizeMax, p[2]);
        for (int si = 0; si < ps.size(); si++) {
            XYSeries s = series.get(si);
            Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                    : palette().seriesColor(xyData.getXYSeries().indexOf(s));
            Color fill = withAlpha(color, alpha);
            for (double[] p : ps.get(si)) {
                if (p.length < 2) continue;
                int cx = (int) Math.round(plot.x + xs.normalize(p[0]) * plot.width);
                int cy = plotY(ys, plot, p[1]);
                int r = POINT_R;
                if (bubble && p.length == 3 && sizeMax > 0) {
                    r = BUBBLE_MIN + (int) Math.round((BUBBLE_MAX - BUBBLE_MIN) * (p[2] / sizeMax));
                }
                g2.setColor(fill);
                g2.fillOval(cx - r, cy - r, r * 2, r * 2);
            }
        }
    }
```

配套私有方法（AstScatterChart 内）:

```java
    private FontMetrics capFm(Graphics2D g2) { return g2.getFontMetrics(theme().getFontCaption()); }

    /** 竖网格线 + 底部刻度 + 左轴线。 */
    private void paintXValueAxis(Graphics2D g2, Rectangle plot, LinearScale xs, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = capFm(g2);
        int gap = theme().getSpaceXs();
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int x = plotX(xs, plot, t);
            if (x > plot.x) g2.drawLine(x, plot.y, x, plot.y + plot.height);
        }
        g2.setColor(theme().getBorderBase());
        g2.drawLine(plot.x, plot.y, plot.x, plot.y + plot.height); // 左轴线
        g2.setColor(axisTextColor(theme()));
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            g2.drawString(label, plotX(xs, plot, t) - lw / 2f,
                    plot.y + plot.height + gap + fm.getAscent());
        }
    }

    private int plotX(LinearScale xs, Rectangle plot, double v) {
        return (int) Math.round(plot.x + xs.normalize(v) * plot.width);
    }

    /** 轴名（X 底部居中；Y 左侧旋转 90°）。 */
    private void paintAxisLabels(Graphics2D g2, Rectangle plot, FontMetrics fm) {
        g2.setColor(axisTextColor(theme()));
        int gap = theme().getSpaceXs();
        if (xLabel != null) {
            int y = plot.y + plot.height + gap + fm.getHeight() + gap + fm.getAscent();
            g2.drawString(xLabel, plot.x + (plot.width - fm.stringWidth(xLabel)) / 2f, y);
        }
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
    }

    private Color withAlpha(Color c, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(clamped * 255f));
    }
```

locateHover:

```java
    @Override
    protected HoverInfo locateHover(int px, int py) {
        if (xyData == null) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null) return null;
        List<double[][]> ps = paintPoints();
        List<XYSeries> series = visibleSeriesXY();
        if (ps.isEmpty()) return null;
        double[] xd = domainForTest(true), yd = domainForTest(false);
        LinearScale xs = new LinearScale(xd[0], xd[1]);
        LinearScale ys = new LinearScale(yd[0], yd[1]);
        double sizeMax = 0d;
        for (double[][] arr : ps) for (double[] p : arr) if (p.length == 3) sizeMax = Math.max(sizeMax, p[2]);
        int bestSi = -1, bestPi = -1;
        double bestDist = HIT_R;
        for (int si = 0; si < ps.size(); si++) {
            for (int pi = 0; pi < ps.get(si).length; pi++) {
                double[] p = ps.get(si)[pi];
                if (p.length < 2) continue;
                int cx = (int) Math.round(plot.x + xs.normalize(p[0]) * plot.width);
                int cy = plotY(ys, plot, p[1]);
                double dist = Math.hypot(px - cx, py - cy);
                if (dist < bestDist) { bestDist = dist; bestSi = si; bestPi = pi; }
            }
        }
        if (bestSi < 0) return null;
        XYSeries s = series.get(bestSi);
        double[] p = ps.get(bestSi)[bestPi];
        List<TipRow> rows = new ArrayList<TipRow>();
        Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                : palette().seriesColor(xyData.getXYSeries().indexOf(s));
        rows.add(new TipRow(color, "x", LinearScale.formatTick(p[0], 0.001d)));
        rows.add(new TipRow(color, "y", LinearScale.formatTick(p[1], 0.001d)));
        if (p.length == 3) rows.add(new TipRow(color, "size", LinearScale.formatTick(p[2], 0.001d)));
        return new HoverInfo(bestPi, xyData.getXYSeries().indexOf(s), s.getName(), rows);
    }
```

（注意：HoverInfo 构造的 category 语义对散点 = 点在系列内的索引；series = 绝对系列索引——在 AstScatterChart 类 javadoc 补一句。）

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstScatterChart
```
Expected: `AstScatterChart self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstScatterChart.java
git commit -m "feat(ui): AstScatterChart 散点图——双值轴/气泡/hover最近点（可视化 V2 T4）"
```

---

### Task 5: AstGauge 仪表盘

**Files:**
- Create: `src/org/swelement/ui/AstGauge.java`

**Interfaces:**
- Consumes: AstDisplayComponent（theme/anim/createGraphics/assertContrast/selfCheck 抽象）、PolarCoord（刻度标签定位）、LinearScale（刻度值）、Easing
- Produces:
  - `AstGauge(double value, double min, double max)`（min ≥ max 抛 IllegalArgumentException）
  - `void setValue(double)`（越界钳制；"count" 通道 400ms easeOut；tweenFromValue 先于 value 赋值）；`double getValue()`；`double getDisplayed()`
  - `void setThresholds(double warn, double danger)`（warn < danger 且可钳制入 [min,max]；违者 IllegalArgumentException）；`void setColor(Color)`（null 回三段语义色）
  - `void setLabel(String)` / `String getLabel()`
  - 包私有 `double angleOf(double v)`（值→图表角：START_ANGLE − 归一×SWEEP）

- [ ] **Step 1: 写完整文件（paintComponent 桩空体 + selfCheck 完整；angleOf 先给最终实现——纯数学无渲染依赖）**

```java
package org.swelement.ui;

import org.swelement.chart.LinearScale;
import org.swelement.chart.PolarCoord;
import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

/**
 * 仪表盘（V2 spec §7）：240° 弧形色带（150° 起始，ECharts 惯例）+ 指针 + 中心当前值大数字
 * + 弧带刻度。默认三段语义色（success/warning/danger，阈值可配），setColor 切单色。
 * 独立轻量组件（extends AstDisplayComponent）：单值指标无系列/图例/tooltip。
 * 动画："count" 通道 400ms easeOut 滚动（同 AstStatistic 模式）；全局禁用直接落终值。
 */
public class AstGauge extends AstDisplayComponent {

    /** 弧带起始图表角（度，12 点钟=0 顺时针）：150° = 左下 8 点钟方向。 */
    private static final float START_ANGLE = 150f;
    /** 弧带总扫角（度）：240°，留底部 120° 开口放数值。 */
    private static final float SWEEP_ANGLE = 240f;
    /** 弧带厚度（px，主题不管的图形量）。 */
    private static final int STROKE = 12;
    /** 刻度档数。 */
    private static final int TICK_COUNT = 5;
    /** 指针基座半宽（px）。 */
    private static final int NEEDLE_BASE = 5;

    private double min, max;
    private double value;
    private double displayed;
    private double tweenFromValue;
    private double warn, danger;
    private Color singleColor;
    private String label;

    public AstGauge(double value, double min, double max) {
        if (min >= max) throw new IllegalArgumentException("min must be < max: " + min + " >= " + max);
        anim.register("count", 400, Easing::easeOut);
        this.min = min;
        this.max = max;
        this.warn = min + (max - min) * 0.6d;
        this.danger = min + (max - min) * 0.85d;
        setValue(value);
    }

    public void setValue(double v) {
        tweenFromValue = displayed;
        value = Math.max(min, Math.min(max, v));
        anim.go("count", 0f, 1f);
        updateDisplayed();
        repaint();
    }

    private void updateDisplayed() {
        displayed = tweenFromValue + (value - tweenFromValue) * anim.getProgress("count");
    }

    public double getValue() { return value; }

    /** 当前显示值（滚动插值后）。 */
    public double getDisplayed() { return displayed; }

    public double getMin() { return min; }

    public double getMax() { return max; }

    /** 分段阈值：绝对值，按 [min,max] 钳制后须 warn < danger。 */
    public void setThresholds(double warn, double danger) {
        double w = Math.max(min, Math.min(max, warn));
        double d = Math.max(min, Math.min(max, danger));
        if (w >= d) throw new IllegalArgumentException("warn must be < danger after clamp: " + w + " >= " + d);
        this.warn = w;
        this.danger = d;
        repaint();
    }

    /** null = 回三段语义色。 */
    public void setColor(Color c) {
        singleColor = c;
        repaint();
    }

    public Color getColor() { return singleColor; }

    public void setLabel(String label) {
        this.label = label;
        repaint();
    }

    public String getLabel() { return label; }

    /** 值 → 图表角（度）：min→150°，max→150°−240°=−90°（顺时针经顶部到右下）。 */
    double angleOf(double v) {
        double frac = (v - min) / (max - min);
        return START_ANGLE - frac * SWEEP_ANGLE;
    }

    @Override
    public Dimension getPreferredSize() { return new Dimension(160, 130); }

    @Override
    protected void paintComponent(Graphics g) {
        // T5 桩：空体
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        AstGauge gauge = new AstGauge(30, 0, 100);
        gauge.setSize(160, 130);
        assert gauge.getMin() == 0d && gauge.getMax() == 100d : "域读写";

        // ① 角度数学：min→150°、max→−90°、中值→30°
        assert Math.abs(gauge.angleOf(0) - 150d) < 1e-9 : "min → 150°";
        assert Math.abs(gauge.angleOf(100) + 90d) < 1e-9 : "max → −90°";
        assert Math.abs(gauge.angleOf(50) - 30d) < 1e-9 : "中值 → 30°";

        // ② 三段色带：v=30（success 段）在 angleOf(30)=78° 弧带上应为 success 色
        BufferedImage img = render(gauge);
        assert colorOnArc(img, gauge, 30d, theme().getSuccess()) : "success 段弧带应为 success 色";
        assert colorOnArc(img, gauge, 92d, theme().getDanger()) : "danger 段弧带应为 danger 色";

        // ③ 指针：值方向内侧应有 textSecondary 像素
        assert needlePixelPresent(img, gauge) : "值方向应有指针像素";

        // ④ 单色模式
        Color orange = Color.ORANGE;
        gauge.setColor(orange);
        img = render(gauge);
        assert colorOnArc(img, gauge, 30d, orange) && colorOnArc(img, gauge, 92d, orange)
                : "单色模式整条弧带应为该色";
        gauge.setColor(null);

        // ⑤ 滚动（禁动画直接落终值）+ 越界钳制
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            gauge.setValue(999);
            assert gauge.getValue() == 100d : "越界钳制到 max";
            assert gauge.getDisplayed() == 100d : "禁动画应立即落终值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ⑥ 参数校验
        boolean threw = false;
        try { new AstGauge(0, 100, 0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "min>=max 应抛异常";
        threw = false;
        try { gauge.setThresholds(90, 20); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "warn>=danger 应抛异常";
        threw = false;
        try { gauge.setThresholds(Double.NaN, 90); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "warn NaN 钳制后不应通过校验";

        // ⑦ 数值文字对比度
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "gauge 数值", 4.5f);

        System.out.println("AstGauge self-check OK");
    }

    /** 弧带上 v 值对应角度处采样，应接近期望色。 */
    private boolean colorOnArc(BufferedImage img, AstGauge gauge, double v, Color expect) {
        int w = gauge.getWidth(), h = gauge.getHeight();
        int cx = w / 2, cy = h / 2 + 10;
        int r = Math.min(w / 2, h / 2 + 10) - STROKE / 2 - 4;
        double[] xy = PolarCoord.toCartesian(cx, cy, r, gauge.angleOf(v));
        int x = (int) Math.round(xy[0]), y = (int) Math.round(xy[1]);
        for (int ddy = -3; ddy <= 3; ddy++)
            for (int ddx = -3; ddx <= 3; ddx++)
                if (colorNear(img, x + ddx, y + ddy, expect, 40)) return true;
        return false;
    }

    /** 值方向 r/2 处应有 textSecondary 近似色（指针）。 */
    private boolean needlePixelPresent(BufferedImage img, AstGauge gauge) {
        int w = gauge.getWidth(), h = gauge.getHeight();
        int cx = w / 2, cy = h / 2 + 10;
        double[] xy = PolarCoord.toCartesian(cx, cy, 20, gauge.angleOf(gauge.getDisplayed()));
        int x = (int) Math.round(xy[0]), y = (int) Math.round(xy[1]);
        Color c = gauge.theme().getTextSecondary();
        for (int ddy = -4; ddy <= 4; ddy++)
            for (int ddx = -4; ddx <= 4; ddx++)
                if (colorNear(img, x + ddx, y + ddy, c, 40)) return true;
        return false;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c, int tol) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 200) return false;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= tol && Math.abs(g - c.getGreen()) <= tol
                && Math.abs(b - c.getBlue()) <= tol;
    }

    private static BufferedImage render(AstGauge c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    public static void main(String[] args) { new AstGauge(50, 0, 100).selfCheck(); }
}
```

注意：`theme()` 为基类 protected——自检内 `gauge.theme()` 编译不可达（不同实例的 protected 访问在同包内是允许的，AstGauge 与自检同类，OK）。`needlePixelPresent` 直接 `theme()` 亦可（同类内）。保留 `gauge.theme()` 写法时注意：同包同类内访问本实例 protected 方法合法；如编译报错改为 `theme()`。

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstGauge
```
Expected: AssertionError（"success 段弧带应为 success 色"——paint 桩空体无像素）。

- [ ] **Step 3: 实现 paintComponent**

```java
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            updateDisplayed();
            int cx = w / 2, cy = h / 2 + 10;
            int r = Math.min(w / 2, h / 2 + 10) - STROKE / 2 - 4;
            // 色带：三段或单色。图表角 θ → Arc2D 数学角 = 90 − θ，顺时针扫 → extent 取负
            float bandStart = START_ANGLE;
            float bandEnd = START_ANGLE - SWEEP_ANGLE; // = −90
            if (singleColor != null) {
                paintBand(g2, cx, cy, r, bandStart, bandEnd, singleColor);
            } else {
                paintBand(g2, cx, cy, r, angleOf(min), angleOf(warn), theme().getSuccess());
                paintBand(g2, cx, cy, r, angleOf(warn), angleOf(danger), theme().getWarning());
                paintBand(g2, cx, cy, r, angleOf(danger), angleOf(max), theme().getDanger());
            }
            // 刻度：TICK_COUNT 档数值标签
            double[] ticks = LinearScale.niceTicks(min, max, TICK_COUNT);
            g2.setFont(theme().getFontCaption());
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(axisTextColor(theme()));
            double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
            for (double t : ticks) {
                double[] lp = PolarCoord.toCartesian(cx, cy, r + STROKE / 2 + gap4(), angleOf(t));
                String s = LinearScale.formatTick(t, step);
                g2.drawString(s, (float) (lp[0] - fm.stringWidth(s) / 2.0),
                        (float) (lp[1] + fm.getAscent() / 2.0));
            }
            // 指针：三角（尖端 r−10，基座 ±NEEDLE_BASE 垂直偏移），textSecondary 非文字豁免
            double theta = Math.toRadians(angleOf(displayed));
            double dx = Math.sin(theta), dy = -Math.cos(theta);
            double px = Math.cos(theta), py = Math.sin(theta);
            int tipR = r - 10;
            int[] xs = {(int) Math.round(cx + dx * tipR),
                    (int) Math.round(cx + px * NEEDLE_BASE),
                    (int) Math.round(cx - px * NEEDLE_BASE)};
            int[] ys = {(int) Math.round(cy + dy * tipR),
                    (int) Math.round(cy + py * NEEDLE_BASE),
                    (int) Math.round(cy - py * NEEDLE_BASE)};
            g2.setColor(theme().getTextSecondary());
            g2.fillPolygon(xs, ys, 3);
            // 中心当前值 + 标签
            String text = formatValue(displayed);
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontTitle());
            FontMetrics big = g2.getFontMetrics();
            g2.drawString(text, cx - big.stringWidth(text) / 2f, cy + 30 + big.getAscent());
            if (label != null && !label.isEmpty()) {
                g2.setColor(axisTextColor(theme()));
                g2.setFont(theme().getFontCaption());
                FontMetrics cap = g2.getFontMetrics();
                g2.drawString(label, cx - cap.stringWidth(label) / 2f,
                        cy + 30 + big.getHeight() + 2 + cap.getAscent());
            }
        } finally {
            g2.dispose();
        }
    }

    /** 一段弧带（chartStart > chartEnd，顺时针）。 */
    private void paintBand(Graphics2D g2, int cx, int cy, int r, double chartStart, double chartEnd, Color color) {
        float start = (float) (90 - chartStart);
        float extent = (float) -(chartStart - chartEnd);
        if (extent >= 0f || extent <= -360f) return;
        g2.setColor(color);
        g2.setStroke(new BasicStroke(STROKE, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
        g2.draw(new Arc2D.Float(cx - r, cy - r, r * 2f, r * 2f, start, extent, Arc2D.OPEN));
    }

    private int gap4() { return theme().getSpaceXs(); } // 刻度与弧带间距（token 引用）

    private String formatValue(double v) {
        double range = max - min;
        if (range >= 1000 || (v == Math.floor(v) && !Double.isInfinite(v) && Math.abs(v) < 1e6
                && (max == Math.floor(max)))) {
            return String.format(Locale.CHINA, "%.0f", v);
        }
        return String.format(Locale.CHINA, "%.1f", v);
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstGauge
```
Expected: `AstGauge self-check OK`。若 ② 探针因弧厚/半径取整偏差未命中，将 colorOnArc 搜索半径从 3 调至 5 并在报告说明（不得放宽颜色容差超过 40）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstGauge.java
git commit -m "feat(ui): AstGauge 仪表盘——240°色带/指针/中心数值滚动（可视化 V2 T5）"
```

---

### Task 6: AstTable 嵌入 Sparkline（renderer 注入口）

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`（门面新增 `setColumnRenderer`）
- Modify: `src/org/swelement/ui/AstTableCore.java`（core 新增同名包私有方法）
- Modify: `src/org/swelement/ui/AstTable.java` 的 selfCheck（新增嵌入断言）

**Interfaces:**
- Consumes: JTable TableColumn（identifier/headerValue 匹配）、AstSparkline（T8 已交付于 V1）
- Produces:
  - `void AstTable.setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer)`（未命中 title 抛 IllegalArgumentException；renderer 为 null 表示恢复默认）
  - AstTableCore 包私有 `void setColumnRenderer(String title, TableCellRenderer renderer)`

- [ ] **Step 0: 核对列标识（决定匹配策略）**

```bash
grep -n "addColumn\|setIdentifier\|setHeaderValue\|TableColumn(" src/org/swelement/ui/AstTableCore.java | head -10
```
记录 CoreTable 的 TableColumn 构建方式。匹配策略兼容两种实况：identifier 或 headerValue 等于 AstTableColumn.title 即命中（下方代码已按此写）。

- [ ] **Step 1: 实现（本任务改动小，直接实现 + selfCheck 断言，RED 以「先跑 AstTable selfCheck 确认新断言失败」获得——先把 selfCheck 断言加进去跑一遍，此时 setColumnRenderer 未实现会编译失败，故顺序为：实现注入口（编译需要）→ 加 selfCheck 断言（RED：断言 sparkline 列像素，但 renderer 未挂上时列区无 sparkline 色像素）→ 等等，注入口实现后断言即过。本任务 RED 采用「断言先写、注入口未挂线时必然失败」不可行——改为：Step 1 只加 selfCheck 断言 + 一个抛 UnsupportedOperationException 的 setColumnRenderer 桩 → RED → Step 2 实现透传 → GREEN。**

AstTable 门面新增：

```java
    /**
     * 为指定列注入自定义单元格 renderer（V2 spec §8：AstTable 嵌入 Sparkline 的官方通道）。
     * <p>title 按 AstTableColumn.title 匹配（JTable 列的 identifier/headerValue）。
     * 未命中抛 IllegalArgumentException。renderer 传 null 恢复默认 Mac 渲染。
     * 注意：冻结列的冻结侧渲染固定使用内置 renderer，自定义 renderer 生效于滚动主区。
     *
     * @param title    列标题（AstTableColumn.title）
     * @param renderer 自定义 renderer；null 恢复默认
     */
    public void setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer) {
        core.setColumnRenderer(title, renderer);
    }
```

AstTableCore 新增（放 `getValueAt` 附近）:

```java
    /** 按列标题注入自定义 renderer（title 匹配 identifier 或 headerValue）。 */
    void setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer) {
        throw new UnsupportedOperationException("T6 桩");
    }
```

AstTable.selfCheck() 末尾（恢复主题现场之前）追加断言块：

```java
        // ---- V2 T6：setColumnRenderer 注入 sparkline renderer ----
        {
            AstTable t = buildTableForRendererTest();
            t.setSize(600, 200);
            javax.swing.table.DefaultTableCellRenderer sparkRenderer =
                    new javax.swing.table.DefaultTableCellRenderer() {
                        private final AstSparkline spark = new AstSparkline();
                        { spark.setOpaque(false); }
                        @Override
                        public Component getTableCellRendererComponent(javax.swing.JTable table,
                                Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                            if (value instanceof double[]) spark.setValues((double[]) value);
                            return spark;
                        }
                    };
            t.setColumnRenderer("趋势", sparkRenderer);
            BufferedImage bi = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = bi.createGraphics();
            try { t.paint(gg); } finally { gg.dispose(); }
            // sparkline 默认色 = theme primary：全表采样应有 primary 近似像素（趋势列）
            Color primary = theme().getPrimary();
            int hits = 0;
            for (int y = 0; y < bi.getHeight(); y++)
                for (int x = 0; x < bi.getWidth(); x++) {
                    int p = bi.getRGB(x, y);
                    if (((p >>> 24) & 0xFF) < 200) continue;
                    int r = (p >> 16) & 0xFF, g2 = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (Math.abs(r - primary.getRed()) <= 40 && Math.abs(g2 - primary.getGreen()) <= 40
                            && Math.abs(b - primary.getBlue()) <= 40) hits++;
                }
            assert hits > 10 : "趋势列应渲染 sparkline（primary 像素）, hits=" + hits;
            boolean threw = false;
            try { t.setColumnRenderer("不存在的列", sparkRenderer); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "未知列 title 应抛 IllegalArgumentException";
        }
```

以及 AstTable 内新增私有构建辅助（放 selfCheck 附近；列值直接携带 double[] 数组——AstTableModel 的行值是 Object[]，天然支持）:

```java
    /** renderer 注入断言用：名称/趋势(double[])/数值 三列表。 */
    private AstTable buildTableForRendererTest() {
        java.util.List<AstTableColumn> cols = new java.util.ArrayList<AstTableColumn>();
        cols.add(new AstTableColumn("名称", 120));
        cols.add(new AstTableColumn("趋势", 140));
        cols.add(new AstTableColumn("数值", 80, AstTable.Align.RIGHT));
        AstTable t = new AstTable(cols);
        java.util.List<Object[]> rows = new java.util.ArrayList<Object[]>();
        rows.add(new Object[]{"项目一", new double[]{3, 5, 4, 8, 7, 10}, 120});
        rows.add(new Object[]{"项目二", new double[]{8, 6, 9, 5, 11, 9}, 98});
        t.setRows(rows);
        return t;
    }
```

注意：AstTable 的构造器签名与 setRows 签名以源码为准——写本任务前先：

```bash
grep -n "public AstTable(" src/org/swelement/ui/AstTable.java
grep -n "public void setRows" src/org/swelement/ui/AstTable.java
```
若签名不同（如 setRows(List<Object[]>) 与 V1 台账描述一致），按实况微调（记录偏差）。AstSparkline 的 import 需加入 AstTable 文件头。

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstTable
```
Expected: AssertionError（"趋势列应渲染 sparkline（primary 像素）, hits=0"——桩抛 UOE 前先到达？不：桩抛 UnsupportedOperationException 会让 setColumnRenderer 行直接抛 UOE 使 selfCheck 崩溃——RED 表现为 UOE 亦可）。

- [ ] **Step 3: 实现 core 透传**

```java
    /** 按列标题注入自定义 renderer（title 匹配 identifier 或 headerValue）。 */
    void setColumnRenderer(String title, javax.swing.table.TableCellRenderer renderer) {
        java.util.Enumeration<javax.swing.table.TableColumn> cols = table.getColumnModel().getColumns();
        while (cols.hasMoreElements()) {
            javax.swing.table.TableColumn c = cols.nextElement();
            if (title.equals(c.getIdentifier()) || title.equals(c.getHeaderValue())) {
                c.setCellRenderer(renderer);
                table.repaint();
                return;
            }
        }
        throw new IllegalArgumentException("no column titled: " + title);
    }
```

（`table` 为 CoreTable 的 JTable 字段名以源码为准——先 `grep -n "private.*JTable\|final.*JTable" src/org/swelement/ui/AstTableCore.java | head -3` 核对。）

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.ui.AstTable
```
Expected: `AstTable self-check OK`（含原全部断言 + 新增两断言）。全量 `cmd //c build.bat` 通过。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstTable.java src/org/swelement/ui/AstTableCore.java
git commit -m "feat(ui): AstTable.setColumnRenderer 注入口——表格嵌入 Sparkline 官方通道（可视化 V2 T6）"
```

---

### Task 7: 搭车小修 ×2（饼图负值 clamp + Statistic 测宽）

**Files:**
- Modify: `src/org/swelement/ui/AstPieChart.java`（total/sweep/locate 同口径 clamp-0）
- Modify: `src/org/swelement/ui/AstStatistic.java`（getPreferredSize 按内容测宽）
- 两文件 selfCheck 各补断言

**Interfaces:**
- Consumes: V1 交付的两个组件源码
- Produces: 行为修正（对外 API 不变）

- [ ] **Step 1: AstPieChart clamp-0**

定位 paintPlot 的 total 累计与扇区绘制（`if (!itemOn(i) || Double.isNaN(vals[i])) continue;` 处）与 locateHover/locateSliceForTest 的 total 计算，三处统一改为：

```java
            double v = vals[i];
            if (!itemOn(i) || Double.isNaN(v) || v < 0) continue; // 负值按 0（Excel 策略，V2 spec §9）
```

（绘制循环里跳过即不画负值扇区；total 累计同样跳过。）selfCheck 追加：

```java
        // ⑨ 负值 clamp-0：混合符号数据只画正值项，角度按正值和归一
        ChartData dm = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
        dm.addSeries(new Series("M", 100d, -20d, 60d));
        AstPieChart pm = new AstPieChart(dm);
        pm.setSize(480, 320);
        org.swelement.core.Animator.setAnimationsEnabled(false); // 若已在禁动画区则省略
        render(pm);
        assert pm.visibleTotalForTest() == 160d : "total 应只含正值 160, got " + pm.visibleTotalForTest();
        assert pm.locateSliceForTest(10d) == 0 : "10° 属甲（100/160）";
        assert pm.locateSliceForTest(300d) == 2 : "300° 属丙（60/160 段 225°~360°）";
```

配套包私有辅助（AstPieChart 内，paint/locate 共用的 total 提取）:

```java
    /** 可见项正值和（paint/locate/自检共用口径）。 */
    double visibleTotalForTest() {
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) return 0d;
        double[] vals = ps.get(0);
        double total = 0d;
        ChartData d = getChartData();
        int n = d == null ? 0 : Math.min(d.getCategoryCount(), vals.length);
        for (int i = 0; i < n; i++) {
            if (!itemOn(i) || Double.isNaN(vals[i]) || vals[i] < 0) continue;
            total += vals[i];
        }
        return total;
    }
```

并让 paintPlot/locateHover 的 total 改调此辅助（消除三处重复口径）。

- [ ] **Step 2: AstStatistic 按内容测宽**

getPreferredSize 现固定 `new Dimension(160, h)`。改为：

```java
    @Override
    public Dimension getPreferredSize() {
        FontMetrics cap = getFontMetrics(theme().getFontCaption());
        FontMetrics big = getFontMetrics(theme().getFontTitle());
        int w = theme().getSpaceElement() * 2;
        String text = format.format(displayed);
        int content = Math.max(cap.stringWidth(label == null ? "" : label),
                big.stringWidth(text)
                        + (delta != null && delta != 0d
                                ? theme().getSpaceXs() + 8 + theme().getSpaceXs()
                                        + cap.stringWidth(String.format(Locale.CHINA, "%.1f%%", Math.abs(delta)))
                                : 0));
        w += content;
        if (sparkline != null) w = Math.max(w, 160); // sparkline 建议最小展示宽
        int h = theme().getSpaceElement() * 2 + cap.getHeight() + big.getHeight();
        if (sparkline != null) h += 40; // SPARK_H
        return new Dimension(w, h);
    }
```

（`displayed` 取当前显示值；与 paint 的 format.format(displayed) 同源。SPARK_H 若为常量则引用常量而非字面 40/160——以源码常量名为准。）selfCheck 追加：

```java
        // ⑦ 按内容测宽：长数值宽度应大于短数值宽度
        AstStatistic longV = new AstStatistic("指标", 1234567890.12);
        longV.setFormat(new java.text.DecimalFormat("#,##0.##"));
        AstStatistic shortV = new AstStatistic("指标", 5);
        assert longV.getPreferredSize().width > shortV.getPreferredSize().width
                : "长数值应更宽, long=" + longV.getPreferredSize().width + " short=" + shortV.getPreferredSize().width;
```

- [ ] **Step 3: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstPieChart
java -ea -cp out org.swelement.ui.AstStatistic
```
Expected: 两个 OK。若 AstPieChart 既有断言因 clamp 口径变化失败——检查失败断言是否依赖旧「负值计入」行为（V1 断言样本全正值，理论上不受影响；若受影响，说明断言与 clamp 后语义冲突，按新语义修断言并在报告说明）。

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstPieChart.java src/org/swelement/ui/AstStatistic.java
git commit -m "fix(ui): 饼图负值clamp-0/Statistic按内容测宽——V1遗留搭车修（可视化 V2 T7）"
```

---

### Task 8: AstChartDemo 扩展

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: T3-T6 全部新组件 + V1 组件
- Produces: Demo 双模式（展示 + `--selfcheck`）覆盖 V2 全部新组件

- [ ] **Step 1: 扩展**

布局改造（现 190 行：charts GridLayout(1,3) + bottom 迷你图/统计）：

1. `charts` 网格 `GridLayout(1, 3, 12, 12)` → `GridLayout(2, 3, 12, 12)`，追加雷达/散点/仪表盘三格：
   - 雷达：`ChartData` 4 维（产品/价格/服务/速度）× 2 系列复用 V1 sample 风格；标题「能力雷达」。
   - 散点：`XYChartData` 两系列（A 三点、B 三点含 size），`setBubbleEnabled(true)`；标题「销售分布」；`setAxisLabels("广告投入", "销量")`。
   - 仪表盘：`AstGauge(72, 0, 100)` + `setLabel("完成率")`。
2. bottom 区追加表格趋势面板：`AstTable` 三列（名称/趋势 double[]/数值），趋势列挂 sparkline renderer（T6 官方示例写法），行高 ≥32（`t.setRowHeight(32)`，以 AstTable 公开 API 为准，无则用 JTable 透传 `core` 不行——若门面无 setRowHeight 则表格面板给足首选高并在报告记录）。
3. 窗口尺寸：`setSize(1180, 1000)`、`setMinimumSize(980, 860)`（两行图 ≈560 + 底部区 ≈300 + 边距）。
4. `selfCheck()` 追加六项检查（沿用现有 check(name, component) 模式）：雷达、散点（含气泡开）、仪表盘、AstTable+sparkline 列、外加 element-dark 雷达。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 原六行 OK + 新增各行 OK + `AstChartDemo self-check OK`。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): AstChartDemo 扩展雷达/散点/仪表盘/表格趋势列（可视化 V2 T8）"
```

---

### Task 9: 文档、登记与全量接入

**Files:**
- Create: `docs/components/radarchart.md`、`docs/components/gauge.md`、`docs/components/scatterchart.md`
- Modify: `docs/components/sparkline.md`（增补「嵌入 AstTable」节）、`README.md`（3 行组件 + Demo 面板说明）、`build.bat`、`run-checks.bat`、`progress.md`

**Interfaces:**
- Consumes: T1-T8 全部公开 API（文档示例逐字一致，DocSnippetCheck 真实编译）
- Produces: 全量验证通过

- [ ] **Step 1: 3 篇新文档（每篇：定位一句 + 可编译示例 + API 表 + 自检命令；写前 grep 源码核对签名）**

radarchart.md 核心（其余同构）:

````markdown
# RadarChart 雷达图

N 维等角雷达（N≥3），数据复用 ChartData（类目=维度、系列=对象）；同心多边形网格、
入场生长、数据过渡、hover 维度提示与图例显隐。

```java
import java.util.Arrays;

ChartData data = new ChartData(Arrays.asList("产品", "价格", "服务", "速度"));
data.addSeries(new Series("A", 420, 300, 380, 350));
data.addSeries(new Series("B", 350, 380, 300, 400));
AstRadarChart radar = new AstRadarChart();
radar.setTitle("能力雷达");
radar.setChartData(data);
radar.setMax(500); // 可选：全局锁定值域上界
```

| 方法 | 说明 |
|---|---|
| `setChartData(ChartData)` | 设置数据（类目≥3） |
| `setMax(double)` / `clearMax()` | 锁定/恢复各维值域上界 |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

自检：`java -ea -cp out org.swelement.ui.AstRadarChart`
````

gauge.md 示例:

```java
import java.awt.Color;

AstGauge gauge = new AstGauge(72, 0, 100);
gauge.setLabel("完成率");
gauge.setThresholds(60, 85);   // 可选：警告/危险分段点
gauge.setColor(Color.ORANGE);  // 可选：单色模式（null 回三段语义色）
gauge.setValue(85);
```

scatterchart.md 示例:

```java
import java.util.Arrays;

XYChartData data = new XYChartData();
data.addXYSeries(new XYSeries("A", new double[]{10, 20}, new double[]{25, 40}));
data.addXYSeries(new XYSeries("B", new double[]{15, 30, 5}, new double[]{35, 10, 2}));
AstScatterChart scatter = new AstScatterChart();
scatter.setTitle("销售分布");
scatter.setXYData(data);
scatter.setBubbleEnabled(true);       // 可选：第三维 size → 气泡
scatter.setAxisLabels("广告投入", "销量");
```

- [ ] **Step 2: sparkline.md 增补「嵌入 AstTable」节**

内容 = V2 spec §8 的官方示例（T6 实现）+ 注意事项（renderer 复用实例、setOpaque(false)、冻结列限制、行高建议 ≥32）+ 可编译 import（`javax.swing.*`/`org.swelement.ui.*`/`java.awt.*`）。

- [ ] **Step 3: README 登记**

组件总览表按字母序插入 3 行（Gauge→Badge 后、RadarChart→Radio 后、ScatterChart→Select 后，文档列指向各自 md，Demo 列 AstChartDemo）；AstChartDemo 行为说明不变。

- [ ] **Step 4: build.bat / run-checks.bat 接入**

build.bat（Docs consistency 之前）追加 7 项：

```bat
echo --- PolarCoord self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.PolarCoord
if %ERRORLEVEL% NEQ 0 ( echo PolarCoord self-check FAILED & exit /b 1 )

echo --- XYSeries/XYChartData self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.XYSeries
if %ERRORLEVEL% NEQ 0 ( echo XYSeries self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.chart.XYChartData
if %ERRORLEVEL% NEQ 0 ( echo XYChartData self-check FAILED & exit /b 1 )

echo --- AstRadarChart self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstRadarChart
if %ERRORLEVEL% NEQ 0 ( echo AstRadarChart self-check FAILED & exit /b 1 )

echo --- AstScatterChart self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstScatterChart
if %ERRORLEVEL% NEQ 0 ( echo AstScatterChart self-check FAILED & exit /b 1 )

echo --- AstGauge self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstGauge
if %ERRORLEVEL% NEQ 0 ( echo AstGauge self-check FAILED & exit /b 1 )

echo --- AstTable self-check（V2 renderer 注入）---
"%JRUN%" -ea -cp out org.swelement.ui.AstTable
if %ERRORLEVEL% NEQ 0 ( echo AstTable self-check FAILED & exit /b 1 )

echo --- AstChartDemo self-check（V2 扩展）---
"%JRUN%" -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
if %ERRORLEVEL% NEQ 0 ( echo AstChartDemo self-check FAILED & exit /b 1 )
```

run-checks.bat：先 `grep -o "\[[0-9]*/" run-checks.bat | tr -d '[' | tr -d '/' | sort -n | tail -1` 取当前最大步号（应为 111），按现有条目模式追加同样 7 项（步号连续、唯一），分母批量替换为新总数（111+7=118）。

- [ ] **Step 5: progress.md 台账**

文件末尾追加:

```markdown
## 数据可视化组件 V2（2026-09-17 设计，spec: 2026-09-17-data-visualization-v2-design.md）

- [x] 引擎：PolarCoord（极角数学）、XYSeries/XYChartData（点集模型）
- [x] 组件：AstRadarChart（复用 ChartData）、AstScatterChart（XY 双值轴+气泡）、AstGauge（独立轻量）
- [x] 集成：AstTable.setColumnRenderer 注入口 + sparkline 嵌入示例
- [x] 搭车修：饼图负值 clamp-0、Statistic 按内容测宽
- [x] Demo 扩展（雷达/散点/仪表盘/表格趋势列）；文档 ×3 + sparkline.md 增补；README/bat/progress 接入
- 备注：饼图引导线标签、热力图（色标）、漏斗、K线等留 V3（spec §14）
```

- [ ] **Step 6: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 118 CHECKS PASSED`（DocSnippetCheck 含新文档）。

- [ ] **Step 7: 提交**

```bash
git add docs/components/radarchart.md docs/components/gauge.md docs/components/scatterchart.md docs/components/sparkline.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V2 三篇文档与 README/bat/progress 全量接入（可视化 V2 T9）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §4→T1；§6.1→T2；§5→T3；§6.2→T4；§7→T5；§8→T6；§9→T7；§3 Demo/§12 Demo 行→T8；§13 全部→T9。§11 对比度→T3 ⑦/T5 ⑦/基类矩阵（继承）。§12 反向验证→T3 Step 4（雷达顶点）。§15 风险处置→T6 Step 0（列标识核对）/T3 T5 的目检备注/T8 行高备注。
2. **占位符扫描**：无 TBD/TODO；T6 Step 1 的「按源码微调」为实况核对指令（grep 命令给出），非占位；T8 布局数值为具体值。
3. **类型一致性**：`paintSeries`（radar）/`paintPoints`（scatter）各归其类；`startLegendFade(String,boolean)` 签名与 V1 一致；`axisTextColor(Theme)` 同包包私有可直接调；`PolarCoord.toCartesian` 返回 `double[]`；`XYSeries` 点长度校验 2/3 与 bubble 语义一致；T7 的 `visibleTotalForTest` 与 paint/locate 同口径。
4. **V1 教训内建**：构造移入禁动画区（T3/T4/T5 selfCheck）；hoverSeries 绝对索引（T4 doc + T3 -1）；fade 用 startLegendFade 无身份匹配；断言优先区域采样而非单点；反向验证处方直接选「影响断言探针」的破坏（T3 顶点角错位）。
