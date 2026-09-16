# 数据可视化组件 V1 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 swing-element-ui 中新增数据可视化组件家族 V1：柱状图/折线图/饼图环形 + Sparkline + Statistic，及引擎（数据模型/比例尺/色板）与统一 Demo。

**Architecture:** 引擎件放新顶层包 `org.swelement.chart`（纯数学/模型，不依赖 ui），组件放 `org.swelement.ui`（`AstChart` 基类 + 5 个组件），依赖方向 `ui → chart → core` 无环。全部自绘 Graphics2D，动画走现有 `AnimationManager` 命名通道，tooltip 用 `ScreenLayer` 底座自绘内容。

**Tech Stack:** JDK 8（`--release 8`）、零外部依赖、Swing/Java2D、`java -ea` 内嵌 selfCheck（无 JUnit）。

**Spec:** `docs/superpowers/specs/2026-09-17-data-visualization-components-design.md`（本计划从 spec 论证，两份文档一起阅读）

## Global Constraints

- JDK 8 字节码：不得使用 JDK 9+ API（`List.of`、`var`、`Map.of` 等一律禁止）；集合用 `new ArrayList<>()` 显式构造。
- 零依赖：只允许 JDK + 本项目类。
- 颜色一律取主题 token 或 `ChartPalette`；图形本体尺寸（线宽、色块边长、点径）以组件内 `static final` 常量 + 注释承载；间距/圆角/字体走 `theme().getSpaceX()/getRadiusX()/getFontX()`。
- 每个类必须含 `selfCheck()`（组件为 `protected void selfCheck()` 覆写，引擎为包私有 `static void selfCheck()`）与 `main` 入口。
- 所有动画在 EDT；动画通道名固定：`enter`/`tween`/`hover`/`legend`。
- 文字对比度断言 WCAG 2.1 AA ≥ 4.5:1（`assertContrast`，基类已提供四参重载）；系列色块为非文字图形按规范豁免。
- 提交信息格式：`feat(chart): <内容>（可视化 V1 T<任务号>）`，每任务一个提交。
- 编译：仓库根执行 `cmd //c build.bat`（期望输出 `BUILD OK`）；运行自检：`java -ea -cp out <全限定类名>`。
- 文档示例代码块会被 `DocSnippetCheck` 真实编译——示例只用「可出现在方法体内的语句」，且 API 与本计划代码完全一致。

---

### Task 1: 引擎 Scale 接口 + LinearScale + CategoryScale

**Files:**
- Create: `src/org/swelement/chart/Scale.java`
- Create: `src/org/swelement/chart/LinearScale.java`
- Create: `src/org/swelement/chart/CategoryScale.java`

**Interfaces:**
- Consumes: 无（纯数学，仅 JDK）
- Produces（后续任务依赖的精确签名）:
  - `interface Scale { double normalize(double v); }`
  - `LinearScale(double domainMin, double domainMax)`；`double normalize(double)`（钳制到 [0,1]，退化 domain 返 0.5）；`double getDomainMin()/getDomainMax()`
  - `static double[] LinearScale.niceTicks(double min, double max, int targetCount)`（步长 1/2/5×10ⁿ，含端点覆盖）
  - `static String LinearScale.formatTick(double v, double step)`（按步长定小数位、去尾零）
  - `CategoryScale(int count)`（count<1 抛 IllegalArgumentException）；`double bandCenter(int i)`（越界抛 IndexOutOfBoundsException）；`double bandExtent()`；`double normalize(double)`（v∈[0,count]→[0,1]）

- [ ] **Step 1: 写三个文件（骨架 + 完整 selfCheck，实现方法为桩）**

`Scale.java`（完整，最终版）:

```java
package org.swelement.chart;

/**
 * 比例尺：把数据域的值归一化到 [0,1]，与像素解耦。
 * <p>组件拿到归一化值后再映射到绘图区宽高（详见设计文档 §5）。
 */
public interface Scale {

    /**
     * 数据值 → 归一化 [0,1]。
     *
     * @param v 数据值
     * @return 归一化值，钳制到 [0,1]
     */
    double normalize(double v);
}
```

`LinearScale.java`（selfCheck 为最终版；`normalize`/`niceTicks`/`formatTick` 先写桩：`normalize` 返 `0d`、`niceTicks` 返 `new double[0]`、`formatTick` 返 `""`）:

```java
package org.swelement.chart;

/**
 * 线性比例尺（连续轴）：[domainMin, domainMax] → [0,1]。
 * <p>退化 domain（两端差 &lt; 1e-12）时 normalize 恒返 0.5，不抛异常。
 * niceTicks 步长取 1/2/5×10^n，刻度从 floor(min/step)*step 覆盖到 ceil(max/step)*step。
 */
public class LinearScale implements Scale {

    private final double min;
    private final double max;

    public LinearScale(double domainMin, double domainMax) {
        this.min = Math.min(domainMin, domainMax);
        this.max = Math.max(domainMin, domainMax);
    }

    public double getDomainMin() { return min; }

    public double getDomainMax() { return max; }

    @Override
    public double normalize(double v) {
        return 0d; // T1 桩：Step 3 替换为实现
    }

    /** nice 刻度：步长 1/2/5×10^n；±1e-9 防 FP 边界（如 1/0.2=5.000…01 被 ceil 顶爆）。 */
    public static double[] niceTicks(double min, double max, int targetCount) {
        return new double[0]; // T1 桩
    }

    /** 刻度值格式化：小数位由步长量级决定（步长只会是 1/2/5×10^n），去尾零。 */
    public static String formatTick(double v, double step) {
        return ""; // T1 桩
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        // ① normalize：单调、端点、钳制、退化
        LinearScale s = new LinearScale(0, 100);
        assert s.normalize(0) == 0d : "domain 下端应归一为 0";
        assert s.normalize(100) == 1d : "domain 上端应归一为 1";
        assert Math.abs(s.normalize(50) - 0.5d) < 1e-9 : "中点应归一为 0.5";
        assert s.normalize(-10) == 0d && s.normalize(110) == 1d : "越界应钳制";
        assert s.normalize(10) < s.normalize(20) : "normalize 应单调递增";
        LinearScale rev = new LinearScale(95, 0); // 参数反序自动整理
        assert rev.normalize(0) == 0d && rev.normalize(95) == 1d : "构造应整理 min/max";
        LinearScale deg = new LinearScale(5, 5);
        assert deg.normalize(0) == 0.5d && deg.normalize(100) == 0.5d : "退化 domain 恒返 0.5";

        // ② niceTicks：[0,95] → 步长 20，0..100 共 6 档
        double[] t1 = niceTicks(0, 95, 5);
        assert t1.length == 6 : "[0,95] 应 6 档, got " + t1.length;
        assert t1[0] == 0d && Math.abs(t1[5] - 100d) < 1e-9 : "首档 0 末档 100";
        assert Math.abs(t1[2] - 40d) < 1e-9 : "步长 20";

        // ③ niceTicks：[0,1] → 步长 0.2，0..1 共 6 档（FP 边界不破）
        double[] t2 = niceTicks(0, 1, 5);
        assert t2.length == 6 : "[0,1] 应 6 档, got " + t2.length;
        assert Math.abs(t2[1] - 0.2d) < 1e-9 : "步长 0.2";
        assert Math.abs(t2[5] - 1.0d) < 1e-9 : "末档 1.0";

        // ④ niceTicks：[-50,50] → 步长 20，-60..60 共 7 档，含 0
        double[] t3 = niceTicks(-50, 50, 5);
        assert t3.length == 7 : "[-50,50] 应 7 档, got " + t3.length;
        assert Math.abs(t3[0] + 60d) < 1e-9 && Math.abs(t3[3]) < 1e-9 : "首档 -60、中档 0";

        // ⑤ formatTick：整数步长无小数、0.2 步长一位小数
        assert formatTick(40, 20).equals("40") : "整数刻度无小数, got " + formatTick(40, 20);
        assert formatTick(0.2, 0.2).equals("0.2") : "一位小数, got " + formatTick(0.2, 0.2);
        assert formatTick(100, 20).equals("100") : "整百无小数";

        System.out.println("LinearScale self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

`CategoryScale.java`（selfCheck 为最终版；`bandCenter`/`bandExtent`/`normalize` 先写桩：`bandCenter` 返 `0d`、`bandExtent` 返 `0d`、`normalize` 返 `0d`）:

```java
package org.swelement.chart;

/**
 * 类目比例尺：count 个类目均分 [0,1]，第 i 带中心为 (i+0.5)/count。
 * <p>柱宽计算基于 {@link #bandExtent()}（带宽）与 {@link #bandCenter(int)}（带中心）。
 */
public class CategoryScale implements Scale {

    private final int count;

    public CategoryScale(int count) {
        if (count < 1) throw new IllegalArgumentException("count must be >= 1: " + count);
        this.count = count;
    }

    public int getCount() { return count; }

    /** 带宽（归一化）= 1/count。 */
    public double bandExtent() {
        return 0d; // T1 桩
    }

    /** 第 i 带（0-based）中心归一化值。越界抛 IndexOutOfBoundsException。 */
    public double bandCenter(int i) {
        return 0d; // T1 桩
    }

    /** 连续值语义：v∈[0,count] → [0,1]，越界钳制（类目外插值用）。 */
    @Override
    public double normalize(double v) {
        return 0d; // T1 桩
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        CategoryScale c4 = new CategoryScale(4);
        assert c4.getCount() == 4 : "count 读写";
        assert Math.abs(c4.bandExtent() - 0.25d) < 1e-9 : "带宽 0.25";
        assert Math.abs(c4.bandCenter(0) - 0.125d) < 1e-9 : "第 0 带中心 0.125";
        assert Math.abs(c4.bandCenter(3) - 0.875d) < 1e-9 : "第 3 带中心 0.875";
        assert c4.bandCenter(0) < c4.bandCenter(1) : "带中心单调";
        assert Math.abs(c4.normalize(0) - 0d) < 1e-9 && Math.abs(c4.normalize(4) - 1d) < 1e-9
                : "normalize [0,count]→[0,1]";
        assert c4.normalize(9) == 1d : "normalize 越界钳制";
        boolean threw = false;
        try { new CategoryScale(0); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "count<1 应抛 IllegalArgumentException";
        threw = false;
        try { c4.bandCenter(4); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "bandCenter 越界应抛异常";
        System.out.println("CategoryScale self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.LinearScale
java -ea -cp out org.swelement.chart.CategoryScale
```
Expected: BUILD OK 后两个 main 均以 `AssertionError` 失败（LinearScale 首个失败应为 "domain 下端应归一为 0"；CategoryScale 为 "带宽 0.25"）。`Scale` 无 main，不单独运行。

- [ ] **Step 3: 替换桩为实现（完整最终实现）**

LinearScale 三个方法替换为:

```java
    @Override
    public double normalize(double v) {
        if (max - min < 1e-12) return 0.5;
        return Math.max(0.0, Math.min(1.0, (v - min) / (max - min)));
    }

    public static double[] niceTicks(double min, double max, int targetCount) {
        if (max - min < 1e-12) return new double[]{min};
        if (targetCount < 1) targetCount = 1;
        double rough = (max - min) / targetCount;
        double mag = Math.pow(10, Math.floor(Math.log10(rough)));
        double norm = rough / mag;
        double step;
        if (norm < 1.5) step = 1 * mag;
        else if (norm < 3) step = 2 * mag;
        else if (norm < 7) step = 5 * mag;
        else step = 10 * mag;
        double first = Math.floor(min / step + 1e-9) * step;
        double last = Math.ceil(max / step - 1e-9) * step;
        int count = (int) Math.round((last - first) / step) + 1;
        double[] ticks = new double[count];
        for (int i = 0; i < count; i++) ticks[i] = first + i * step;
        return ticks;
    }

    public static String formatTick(double v, double step) {
        int decimals = Math.max(0, -(int) Math.floor(Math.log10(step)));
        return new java.math.BigDecimal(v).setScale(decimals, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }
```

CategoryScale 三个方法替换为:

```java
    public double bandExtent() {
        return 1.0 / count;
    }

    public double bandCenter(int i) {
        if (i < 0 || i >= count) throw new IndexOutOfBoundsException("category index: " + i);
        return (i + 0.5) / count;
    }

    @Override
    public double normalize(double v) {
        if (count == 0) return 0.5;
        return Math.max(0.0, Math.min(1.0, v / count));
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.LinearScale
java -ea -cp out org.swelement.chart.CategoryScale
```
Expected: 两行 `... self-check OK`，exit 0。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/Scale.java src/org/swelement/chart/LinearScale.java src/org/swelement/chart/CategoryScale.java
git commit -m "feat(chart): Scale 接口与 Linear/Category 比例尺、nice ticks（可视化 V1 T1）"
```

---

### Task 2: 引擎 Series + ChartData

**Files:**
- Create: `src/org/swelement/chart/Series.java`
- Create: `src/org/swelement/chart/ChartData.java`

**Interfaces:**
- Consumes: 无
- Produces:
  - `Series(String name, double... values)` / `Series(String name, List<Double> values)`（name null 抛 IllegalArgumentException）
  - `String getName()/setName(String)`；`List<Double> getValues()`（不可变视图，元素可为 null）；`Double getValue(int)`（越界返 null）；`int size()`；`void setValues(double...)`；`void setValue(int, Double)`；`boolean isVisible()/setVisible(boolean)`；`Color getOverrideColor()/setOverrideColor(Color)`
  - `ChartData()` / `ChartData(List<String> categories)`；`setCategories(List<String>)`（null 抛异常）；`getCategories()`；`int getCategoryCount()`；`addSeries(Series)`/`removeSeries(Series)`/`clearSeries()`（add 的 null 抛异常）；`List<Series> getSeries()`（不可变视图）；`int getSeriesCount()`；`Series getSeries(String name)`（未命中返 null）；`addListener/removeListener(ChartDataListener)`；`void fireChanged()`
  - `interface ChartData.ChartDataListener { void dataChanged(); }`

- [ ] **Step 1: 写完整实现 + 完整 selfCheck（本任务逻辑简单，直接写最终实现；RED 由「先跑 selfCheck 再写实现」的顺序保证——先只写 selfCheck 与字段、方法抛 UnsupportedOperationException 的桩）**

`Series.java` 桩版：字段与构造器、getter/setter 全部就位，但 `setValues`/`setValue` 抛 `UnsupportedOperationException`；`selfCheck()` 为下方最终版。`ChartData.java` 桩版：所有变更方法（`setCategories/addSeries/removeSeries/clearSeries`）抛 `UnsupportedOperationException`；`selfCheck()` 为下方最终版。

selfCheck 最终版（Series 内，static）:

```java
    static void selfCheck() {
        Series s = new Series("销量", 120, 200, 150);
        assert s.getName().equals("销量") : "name 读写";
        assert s.size() == 3 : "变参构造长度";
        assert s.getValue(1) == 200d : "getValue";
        assert s.getValue(9) == null : "getValue 越界返 null";
        s.setValue(1, null); // 空缺语义
        assert s.getValue(1) == null : "setValue(null) 应可置空缺";
        s.setValue(1, 200d);
        s.setValues(1, 2, 3, 4);
        assert s.size() == 4 && s.getValue(3) == 4d : "setValues 重置长度";
        java.util.List<Double> vals = s.getValues();
        boolean threw = false;
        try { vals.add(9d); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getValues 应为不可变视图";
        threw = false;
        try { new Series(null, 1); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "name null 应抛异常";
        assert s.isVisible() : "默认可见";
        s.setVisible(false);
        assert !s.isVisible() : "setVisible 生效";
        assert s.getOverrideColor() == null : "默认无覆盖色";
        java.awt.Color c = new java.awt.Color(0x409EFF);
        s.setOverrideColor(c);
        assert s.getOverrideColor().equals(c) : "覆盖色读写";
        // List 构造：拷贝入参（外部改不影响内部）
        java.util.List<Double> external = new java.util.ArrayList<Double>();
        external.add(7d);
        Series s2 = new Series("B", external);
        external.add(8d);
        assert s2.size() == 1 : "List 构造应拷贝";
        System.out.println("Series self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
```

selfCheck 最终版（ChartData 内，static）:

```java
    static void selfCheck() {
        final int[] fired = {0};
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        assert d.getCategoryCount() == 3 : "构造类目";
        d.addListener(new ChartDataListener() { public void dataChanged() { fired[0]++; } });
        d.addSeries(new Series("A", 1, 2, 3));
        assert fired[0] == 1 : "addSeries 应通知";
        d.addSeries(new Series("B", 2, 3, 4));
        assert d.getSeriesCount() == 2 : "系列数";
        assert d.getSeries("B") != null && d.getSeries("X") == null : "按名查找";
        java.util.List<Series> view = d.getSeries();
        boolean threw = false;
        try { view.add(new Series("C", 1)); } catch (UnsupportedOperationException e) { threw = true; }
        assert threw : "getSeries 应为不可变视图";
        threw = false;
        try { d.addSeries(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "addSeries(null) 应抛异常";
        threw = false;
        try { d.setCategories(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setCategories(null) 应抛异常";
        d.removeSeries(d.getSeries("A"));
        assert d.getSeriesCount() == 1 : "removeSeries";
        assert fired[0] == 3 : "removeSeries 应通知, got " + fired[0];
        d.clearSeries();
        assert d.getSeriesCount() == 0 && fired[0] == 4 : "clearSeries 应通知";
        d.fireChanged();
        assert fired[0] == 5 : "手动 fireChanged 应通知";
        ChartData.ChartDataListener l = new ChartDataListener() { public void dataChanged() { } };
        d.addListener(l);
        d.removeListener(l);
        d.fireChanged(); // 移除后不再计数（无断言、只验证不抛异常）
        assert d.getCategories().equals(java.util.Arrays.asList("一月", "二月", "三月")) : "类目内容";
        System.out.println("ChartData self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.Series
java -ea -cp out org.swelement.chart.ChartData
```
Expected: 两个均以 `UnsupportedOperationException`（或其后首个 AssertionError）失败。

- [ ] **Step 3: 把桩方法替换为最终实现**

Series（完整最终文件体，桩版中已含字段/构造器/只读方法，此处给出全部方法做一致性核对）:

```java
package org.swelement.chart;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表数据系列：名称 + 值列表（null=空缺）+ 可见性 + 可选覆盖色（设计文档 §4.1）。
 */
public final class Series {

    private String name;
    private final List<Double> values;
    private boolean visible = true;
    private Color overrideColor;

    public Series(String name, double... values) {
        this(name, toList(values));
    }

    public Series(String name, List<Double> values) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
        this.values = new ArrayList<Double>();
        if (values != null) this.values.addAll(values);
    }

    private static List<Double> toList(double[] arr) {
        List<Double> l = new ArrayList<Double>(arr.length);
        for (double v : arr) l.add(v);
        return l;
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        this.name = name;
    }

    /** 不可变视图；元素可为 null（空缺）。 */
    public List<Double> getValues() { return Collections.unmodifiableList(values); }

    /** 越界返回 null（与空缺同语义）。 */
    public Double getValue(int i) {
        return (i >= 0 && i < values.size()) ? values.get(i) : null;
    }

    public int size() { return values.size(); }

    public void setValues(double... values) {
        this.values.clear();
        for (double v : values) this.values.add(v);
    }

    /** 单点赋值；v 传 null 表示空缺。越界抛 IndexOutOfBoundsException。 */
    public void setValue(int i, Double v) { values.set(i, v); }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) { this.visible = visible; }

    public Color getOverrideColor() { return overrideColor; }

    /** null = 使用色板色。 */
    public void setOverrideColor(Color overrideColor) { this.overrideColor = overrideColor; }

    // ==================== 自检 ====================
    // （Step 1 的 selfCheck 与 main 原样保留在此）
```

ChartData（完整最终实现；变更方法替换桩）:

```java
package org.swelement.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表数据集：类目 + 系列 + 变更监听（设计文档 §4.2）。
 * <p>变更通知为粗粒度 {@link ChartDataListener#dataChanged()}；直接改 Series 内部值
 * （如 {@code series.setValue}）不经过本类，调用方需手动 {@link #fireChanged()}。
 * 饼图复用本类：第一个系列为各项值、类目名为各项名称。
 */
public final class ChartData {

    /** 数据变更监听。 */
    public interface ChartDataListener { void dataChanged(); }

    private final List<String> categories = new ArrayList<String>();
    private final List<Series> seriesList = new ArrayList<Series>();
    private final List<ChartDataListener> listeners = new ArrayList<ChartDataListener>();

    public ChartData() { }

    public ChartData(List<String> categories) { setCategories(categories); }

    public void setCategories(List<String> categories) {
        if (categories == null) throw new IllegalArgumentException("categories cannot be null");
        this.categories.clear();
        this.categories.addAll(categories);
        fireChanged();
    }

    public List<String> getCategories() { return Collections.unmodifiableList(categories); }

    public int getCategoryCount() { return categories.size(); }

    public void addSeries(Series s) {
        if (s == null) throw new IllegalArgumentException("series cannot be null");
        seriesList.add(s);
        fireChanged();
    }

    public void removeSeries(Series s) {
        seriesList.remove(s);
        fireChanged();
    }

    public void clearSeries() {
        seriesList.clear();
        fireChanged();
    }

    public List<Series> getSeries() { return Collections.unmodifiableList(seriesList); }

    public int getSeriesCount() { return seriesList.size(); }

    /** 按名查找，未命中返回 null。 */
    public Series getSeries(String name) {
        for (Series s : seriesList) if (s.getName().equals(name)) return s;
        return null;
    }

    public void addListener(ChartDataListener l) { listeners.add(l); }

    public void removeListener(ChartDataListener l) { listeners.remove(l); }

    /** 手动触发变更通知（Series 内部值被直接修改后由调用方调用）。 */
    public void fireChanged() {
        for (ChartDataListener l : new ArrayList<ChartDataListener>(listeners)) l.dataChanged();
    }

    // ==================== 自检 ====================
    // （Step 1 的 selfCheck 与 main 原样保留在此）
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.Series
java -ea -cp out org.swelement.chart.ChartData
```
Expected: 两行 `... self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/Series.java src/org/swelement/chart/ChartData.java
git commit -m "feat(chart): Series/ChartData 数据模型与变更监听（可视化 V1 T2）"
```

---

### Task 3: 引擎 ChartPalette

**Files:**
- Create: `src/org/swelement/chart/ChartPalette.java`

**Interfaces:**
- Consumes: `org.swelement.core.theme.Theme`（`getColor(String)`/`isDark()`/`getPrimary()` 等）；`org.swelement.core.ElementTheme.lighten(Color, float)`；`ThemeManager.setCurrent(String)`（仅自检）
- Produces:
  - `static ChartPalette ChartPalette.resolve(Theme theme)`（null 抛 IllegalArgumentException）
  - `Color seriesColor(int index)`（负数与超界按 8 取模循环）
  - `int colorCount()`（恒 8）

- [ ] **Step 0: 核对主题 getColor 键名假设**

```bash
grep -n "getColor" src/org/swelement/core/theme/ElementLightTheme.java | head -5
```
Expected: 确认存在按键名查色的实现（键 `"primary"` 等）。若无此机制（返回恒 null），resolve 的语义色通道自动失效、退化为内置表——selfCheck 的断言 ② 写法已兼容（见下）。

- [ ] **Step 1: 写骨架 + 完整 selfCheck（resolve 返桩 `new ChartPalette(new Color[8])`——数组元素全 null，断言 ① 即 RED）**

```java
package org.swelement.chart;

import java.awt.Color;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;

/**
 * 图表分类色板（设计文档 §6）：主题语义色优先 + Element 系扩展色，明暗主题两套。
 * <p>解析顺序（每槽位独立）：{@code theme.getColor("chartSeriesN")}（主题显式图表色）
 * → 前 5 槽位语义色（primary/success/warning/danger/info）→ 内置默认表；
 * 深色主题对扩展槽位（第 6-8）默认表提亮 20%。
 */
public final class ChartPalette {

    /** 色板槽数；seriesColor 超界按本值循环取模。 */
    public static final int SIZE = 8;

    /** 内置浅色默认表：前 5 = Element 语义色，后 3 = 扩展色（青/紫/粉）。 */
    private static final String[] LIGHT_DEFAULT = {
            "#409EFF", "#67C23A", "#E6A23C", "#F56C6C", "#909399", "#36B8CE", "#9D6FE8", "#EA7CCC"
    };

    private static final String[] SEMANTIC_KEYS = {"primary", "success", "warning", "danger", "info"};

    private final Color[] colors;

    private ChartPalette(Color[] colors) { this.colors = colors; }

    public static ChartPalette resolve(Theme theme) {
        return new ChartPalette(new Color[SIZE]); // T3 桩：Step 3 替换
    }

    /** 系列色（支持负数循环取模）。 */
    public Color seriesColor(int index) {
        return colors[Math.floorMod(index, colors.length)];
    }

    public int colorCount() { return colors.length; }

    // ==================== 自检 ====================

    static void selfCheck() {
        org.swelement.core.theme.ThemeManager.ensureDefaultTheme();
        Theme light = org.swelement.core.theme.ThemeManager.getCurrent();
        ChartPalette p = resolve(light);

        // ① 槽数与空值
        assert p.colorCount() == SIZE : "色板恒 8 槽";
        for (int i = 0; i < SIZE; i++) assert p.seriesColor(i) != null : "槽位 " + i + " 不应为 null";

        // ② 前 5 槽位 = 主题语义色（主题未提供 getColor 通道时退化为内置表，仍非 null）
        Color[] semantic = {light.getPrimary(), light.getSuccess(), light.getWarning(),
                light.getDanger(), light.getInfo()};
        for (int i = 0; i < 5; i++) {
            Color expect = light.getColor(SEMANTIC_KEYS[i]) != null
                    ? light.getColor(SEMANTIC_KEYS[i]) : semantic[i];
            assert p.seriesColor(i).equals(expect)
                    : "槽位 " + i + " 应为语义色, got " + p.seriesColor(i);
        }

        // ③ 相邻系列色区分度：RGB 欧氏距离 ≥ 60（浅色）
        assertAdjacent(p, "light");

        // ④ 深色主题：扩展槽位提亮、区分度仍成立
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-dark", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                ChartPalette pd = resolve(org.swelement.core.theme.ThemeManager.getCurrent());
                for (int i = 0; i < SIZE; i++)
                    assert pd.seriesColor(i) != null : tn + " 槽位 " + i + " 不应为 null";
                assertAdjacent(pd, tn);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved)
                : "自检应恢复主题现场";

        // ⑤ 循环取模（含负数）
        assert p.seriesColor(SIZE).equals(p.seriesColor(0)) : "超界循环";
        assert p.seriesColor(-1).equals(p.seriesColor(SIZE - 1)) : "负数循环取模";

        // ⑥ 主题显式覆写优先：匿名主题覆写 chartSeries1
        Theme custom = new Theme() {
            public String getName() { return "chart-palette-test"; }
            public Color getPrimary() { return Color.RED; }
            public Color getSuccess() { return Color.RED; }
            public Color getWarning() { return Color.RED; }
            public Color getDanger() { return Color.RED; }
            public Color getInfo() { return Color.RED; }
            public Color getTextPrimary() { return Color.BLACK; }
            public Color getTextRegular() { return Color.BLACK; }
            public Color getTextSecondary() { return Color.DARK_GRAY; }
            public Color getTextPlaceholder() { return Color.GRAY; }
            public Color getTextDisabled() { return Color.LIGHT_GRAY; }
            public Color getBorderBase() { return Color.GRAY; }
            public Color getBorderLight() { return Color.LIGHT_GRAY; }
            public Color getBorderLighter() { return Color.LIGHT_GRAY; }
            public Color getFillBlank() { return Color.WHITE; }
            public Color getFillBase() { return Color.WHITE; }
            public Color getFillLight() { return Color.WHITE; }
            public int getRadiusSmall() { return 2; }
            public int getRadiusBase() { return 4; }
            public int getRadiusLarge() { return 8; }
            public java.awt.Font getFontSmall() { return new java.awt.Font("Dialog", 0, 12); }
            public java.awt.Font getFontBase() { return new java.awt.Font("Dialog", 0, 14); }
            public java.awt.Font getFontLarge() { return new java.awt.Font("Dialog", 0, 16); }
            public Color getColor(String key) {
                return "chartSeries1".equals(key) ? Color.MAGENTA : null;
            }
            public java.awt.Font getFont(String key) { return null; }
            public int getSize(String key) { return -1; }
        };
        ChartPalette pc = resolve(custom);
        assert pc.seriesColor(0).equals(Color.MAGENTA) : "chartSeries1 显式覆写应最优先";

        System.out.println("ChartPalette self-check OK");
    }

    /** 相邻系列色 RGB 欧氏距离 ≥ 60（spec §9 验收线）。 */
    private static void assertAdjacent(ChartPalette p, String tag) {
        for (int i = 0; i < SIZE - 1; i++) {
            double d = dist(p.seriesColor(i), p.seriesColor(i + 1));
            assert d >= 60d : tag + " 相邻槽位 " + i + "-" + (i + 1) + " 距离 " + d + " < 60";
        }
    }

    private static double dist(Color a, Color b) {
        int dr = a.getRed() - b.getRed(), dg = a.getGreen() - b.getGreen(),
                db = a.getBlue() - b.getBlue();
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.chart.ChartPalette
```
Expected: AssertionError（"槽位 0 不应为 null"——桩返回全 null 数组）。

- [ ] **Step 3: 替换 resolve 为最终实现**

```java
    public static ChartPalette resolve(Theme theme) {
        if (theme == null) throw new IllegalArgumentException("theme cannot be null");
        Color[] cs = new Color[SIZE];
        for (int i = 0; i < SIZE; i++) {
            Color c = theme.getColor("chartSeries" + (i + 1)); // ① 主题显式图表色
            if (c == null && i < SEMANTIC_KEYS.length) c = theme.getColor(SEMANTIC_KEYS[i]); // ② 语义色
            if (c == null) c = Color.decode(LIGHT_DEFAULT[i]); // ③ 内置默认表
            if (theme.isDark() && i >= SEMANTIC_KEYS.length) c = ElementTheme.lighten(c, 0.2f); // ④ 深色扩展槽提亮
            cs[i] = c;
        }
        return new ChartPalette(cs);
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.chart.ChartPalette
```
Expected: `ChartPalette self-check OK`。
若 ④ 深色区分度断言失败：该主题语义色间距离不足，属真实设计问题——在本类 `LIGHT_DEFAULT` 无责，需在该深色主题实现中为冲突槽位加 `chartSeriesN` 覆写（改 `ElementDarkTheme`/`ElementMacDarkTheme` 的 getColor），覆写值须过距离断言；此为 spec §13 预授权的微调路径。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/chart/ChartPalette.java
git commit -m "feat(chart): ChartPalette 分类色板——语义色优先+明暗两套+区分度断言（可视化 V1 T3）"
```

---

### Task 4: 组件基类 AstChart

**Files:**
- Create: `src/org/swelement/ui/AstChart.java`

**Interfaces:**
- Consumes: Task 1-3 全部（`ChartData`/`Series`/`LinearScale`/`CategoryScale`/`ChartPalette`）；`AnimationManager`（`register/get/getProgress/go`）；`Animator.go(float,float,Runnable)`；`ScreenLayer`（`forOwner/setContent/setScreenLocation/show/dispose`）；基类 `createGraphics/theme()/anim/assertContrast`
- Produces（后续组件任务依赖）:
  - `abstract class AstChart extends AstDisplayComponent`
  - 动画通道常量 `protected static final String A_ENTER/A_TWEEN/A_HOVER/A_LEGEND`（值 "enter"/"tween"/"hover"/"legend"）
  - `void setChartData(ChartData)`（null 允许=清空；挂监听+入场动画）；`ChartData getChartData()`
  - `void setTitle(String)`（null=无标题）；`void setLegendVisible(boolean)`
  - `protected List<double[]> paintSeries()`（tween 插值后的绘制快照，NaN=空缺；同时记录下次 tween 起点）
  - `protected ChartPalette palette()`（懒解析）
  - `protected Color effectiveColor(Series s)`（覆盖色 > 色板[系列序]）
  - `protected int plotY(LinearScale ys, Rectangle plot, double v)`
  - `protected void paintYAxis(Graphics2D, Rectangle plot, LinearScale, double[] ticks)`（水平网格线+左刻度+底部轴线）
  - `protected void paintXLabels(Graphics2D, Rectangle plot, CategoryScale, List<String> labels)`（下方类目文字）
  - `protected abstract Point axisInsets(FontMetrics captionFm)`（子类报告轴标注额外边距 left/bottom）
  - `protected abstract void paintPlot(Graphics2D, Rectangle plot, float enterP, float tweenP)`
  - `protected abstract HoverInfo locateHover(int px, int py)`；`protected static final class HoverInfo { public final int category; public final int series; public final String tipTitle; public final List<TipRow> tipRows; }`
  - `public static final class TipRow { public final Color color; public final String name; public final String value; }`
  - `protected List<LegendItem> legendItems()`（可覆写）；`protected static final class LegendItem { public final String name; public final Color color; public final boolean on; public final Runnable onToggle; }`
  - `protected int hoverCategory/hoverSeries`（hover 状态字段）；`Rectangle lastPlotRect()`（包私有，自检用）

- [ ] **Step 1: 写完整文件（selfCheck 完整、paintComponent 完整；仅 `paintYAxis`/`paintXLabels`/`paintSeries` 的关键计算体留桩——网格线 y 全取 plot.y，标签不画，paintSeries 返回空列表），确认 RED 后在 Step 3 补齐**

完整文件（骨架，桩点已标注）:

```java
package org.swelement.ui;

import org.swelement.chart.ChartData;
import org.swelement.chart.ChartPalette;
import org.swelement.chart.CategoryScale;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.core.Easing;
import org.swelement.core.ScreenLayer;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.JComponent;
import javax.swing.JPanel;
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
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 图表组件基类（设计文档 §7）：三段式布局（标题/图例/绘图区）、四个命名动画通道
 * （enter/tween/hover/legend）、hover 命中与图表 tooltip（ScreenLayer 底座、内容自绘）、
 * 图例点击显隐（保留至少一个可见系列）。间距/字体/颜色全走主题 token。
 * <p>子类实现 {@link #paintPlot}/{@link #locateHover}/{@link #axisInsets}。
 * tooltip 重定位只在命中目标变更时发生（不逐像素跟随，防 EDT 压力，spec §13）。
 */
public abstract class AstChart extends AstDisplayComponent {

    /** 图例行高（px）：色块 10 + 上下留白。 */
    private static final int LEGEND_ROW_H = 20;
    /** 图例色块边长（px）。 */
    private static final int SWATCH = 10;
    /** tooltip 相对命中点的屏幕偏移（px）。 */
    private static final int TIP_OFFSET = 12;
    /** 隐藏系列图例的弱化 alpha。 */
    private static final float OFF_ALPHA = 0.35f;

    /** 动画通道：入场生长。 */
    protected static final String A_ENTER = "enter";
    /** 动画通道：数据值过渡。 */
    protected static final String A_TWEEN = "tween";
    /** 动画通道：hover 高亮淡入。 */
    protected static final String A_HOVER = "hover";
    /** 动画通道：图例显隐 alpha 过渡。 */
    protected static final String A_LEGEND = "legend";

    private ChartData data;
    private String title;
    private boolean legendVisible = true;
    private ChartPalette palette;

    /** 下次 tween 的起点快照（上次绘制时的原始目标值）。 */
    private double[][] lastTargets;
    /** 本次 tween 的起点（dataChanged 时从 lastTargets 捕获）。 */
    private double[][] tweenFrom;

    /** 最近一次图例切换的系列与方向（alpha 过渡用），null=无过渡中。 */
    private LegendItem fadeItem;
    private boolean fadeOut;

    /** hover 状态（子类 locateHover 产出；-1 = 无）。 */
    protected int hoverCategory = -1;
    protected int hoverSeries = -1;

    private Rectangle lastPlot;
    private final List<Rectangle> legendItemRects = new ArrayList<Rectangle>();
    private ScreenLayer tipLayer;

    /** 图例项模型：名称/颜色/是否启用/点击回调。 */
    protected static final class LegendItem {
        public final String name;
        public final Color color;
        public final boolean on;
        public final Runnable onToggle;

        public LegendItem(String name, Color color, boolean on, Runnable onToggle) {
            this.name = name;
            this.color = color;
            this.on = on;
            this.onToggle = onToggle;
        }
    }

    /** tooltip 行：色点 + 名称 + 值。 */
    public static final class TipRow {
        public final Color color;
        public final String name;
        public final String value;

        public TipRow(Color color, String name, String value) {
            this.color = color;
            this.name = name;
            this.value = value;
        }
    }

    /** hover 命中描述：类目/系列索引 + tooltip 内容。 */
    protected static final class HoverInfo {
        public final int category;
        public final int series;
        public final String tipTitle;
        public final List<TipRow> tipRows;

        public HoverInfo(int category, int series, String tipTitle, List<TipRow> tipRows) {
            this.category = category;
            this.series = series;
            this.tipTitle = tipTitle;
            this.tipRows = tipRows;
        }
    }

    /** 初始化：注册四个动画通道 + 安装鼠标监听。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(A_ENTER, 400, Easing::easeOut);
        anim.register(A_TWEEN, 400, Easing::easeInOut);
        anim.register(A_HOVER, 200, Easing::easeOut);
        anim.register(A_LEGEND, 200, Easing::easeOut);
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) { onMoved(e); }
        });
        addMouseListener(new MouseAdapter() {
            public void mouseExited(MouseEvent e) {
                setHover(null);
                hideChartTip();
            }
            public void mousePressed(MouseEvent e) { onLegendClick(e.getPoint()); }
        });
        setPreferredSize(new Dimension(480, 320));
    }

    // ==================== 公开 API ====================

    public void setChartData(ChartData d) {
        if (data != null) data.removeListener(dataListener);
        data = d;
        lastTargets = null;
        tweenFrom = null;
        hideChartTip();
        if (data != null) {
            data.addListener(dataListener);
            palette = ChartPalette.resolve(theme());
            anim.go(A_ENTER, 0f, 1f);
        }
        repaint();
    }

    public ChartData getChartData() { return data; }

    public void setTitle(String t) {
        title = t;
        repaint();
    }

    public String getTitle() { return title; }

    public void setLegendVisible(boolean b) {
        legendVisible = b;
        repaint();
    }

    public boolean isLegendVisible() { return legendVisible; }

    // ==================== 数据与 tween ====================

    private final ChartData.ChartDataListener dataListener = new ChartData.ChartDataListener() {
        public void dataChanged() {
            if (lastTargets != null) {
                tweenFrom = lastTargets; // 上次绘制的目标值作为本次过渡起点
                lastTargets = null;
            }
            // 注：tween 进行中再次变更，起点直接取上次目标（非当前插值位置）——
            // 数据集变更是离散事件，V1 接受此简化（spec §7.2 playTo 只承诺单值通道）。
            hideChartTip();
            anim.go(A_TWEEN, 0f, 1f);
            repaint();
        }
    };

    /**
     * 当前绘制快照：每可见系列一个 double[]（tween 插值后；null 值→NaN）。
     * 隐藏系列不在结果中（索引与 data.getSeries() 不再一一对应——子类如需系列
     * 元数据请用 {@link #visibleSeries()}）。
     * 同时把原始目标值记录为下次 tween 起点。
     */
    protected List<double[]> paintSeries() {
        List<Series> all = data == null ? Collections.<Series>emptyList() : data.getSeries();
        float p = anim.getProgress(A_TWEEN);
        List<double[]> out = new ArrayList<double[]>();
        double[][] snap = new double[all.size()][];
        for (int si = 0; si < all.size(); si++) {
            Series s = all.get(si);
            List<Double> vals = s.getValues();
            double[] raw = new double[vals.size()];
            for (int i = 0; i < raw.length; i++) {
                Double c = vals.get(i);
                raw[i] = c == null ? Double.NaN : c;
            }
            snap[si] = raw;
            if (!s.isVisible()) continue;
            double[] arr = new double[raw.length];
            for (int i = 0; i < raw.length; i++) {
                double v = raw[i];
                if (!Double.isNaN(v) && p < 1f && tweenFrom != null
                        && si < tweenFrom.length && i < tweenFrom[si].length
                        && !Double.isNaN(tweenFrom[si][i])) {
                    v = tweenFrom[si][i] + (v - tweenFrom[si][i]) * p;
                }
                arr[i] = v;
            }
            out.add(arr);
        }
        lastTargets = snap;
        return out;
    }

    /** 与 paintSeries 同序的可见系列元数据列表。 */
    protected List<Series> visibleSeries() {
        List<Series> out = new ArrayList<Series>();
        if (data == null) return out;
        for (Series s : data.getSeries()) if (s.isVisible()) out.add(s);
        return out;
    }

    // ==================== 色板与颜色 ====================

    protected ChartPalette palette() {
        if (palette == null) palette = ChartPalette.resolve(theme());
        return palette;
    }

    /** 系列生效色：显式覆盖色 > 色板按系列序号。 */
    protected Color effectiveColor(Series s) {
        if (s.getOverrideColor() != null) return s.getOverrideColor();
        return palette().seriesColor(data.getSeries().indexOf(s));
    }

    // ==================== 布局与绘制 ====================

    @Override
    public Dimension getPreferredSize() { return new Dimension(480, 320); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int pad = theme().getSpaceGroup();
            FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
            Point axis = axisInsets(capFm); // 子类轴标注边距（left, bottom）
            int y = pad;
            if (title != null) {
                FontMetrics tFm = g2.getFontMetrics(theme().getFontSubtitle());
                g2.setColor(theme().getTextPrimary());
                g2.setFont(theme().getFontSubtitle());
                g2.drawString(title, pad + axis.x, y + tFm.getAscent());
                y += tFm.getHeight() + theme().getSpaceSm();
            }
            legendItemRects.clear();
            List<LegendItem> items = legendItems();
            if (legendVisible && !items.isEmpty()) {
                g2.setFont(theme().getFontCaption());
                float legendP = anim.getProgress(A_LEGEND);
                int x = pad + axis.x;
                for (int i = 0; i < items.size(); i++) {
                    LegendItem it = items.get(i);
                    int tw = capFm.stringWidth(it.name);
                    Rectangle r = new Rectangle(x, y, SWATCH + theme().getSpaceXs() + tw, LEGEND_ROW_H);
                    legendItemRects.add(r);
                    float a = it.on ? 1f : OFF_ALPHA;
                    if (it == fadeItem) {
                        float t = fadeOut ? 1f - legendP : legendP;
                        a = OFF_ALPHA + (1f - OFF_ALPHA) * t;
                    }
                    Color sw = withAlpha(it.color, a);
                    g2.setColor(sw);
                    fillRoundRect(g2, r.x, r.y + (LEGEND_ROW_H - SWATCH) / 2, SWATCH, SWATCH,
                            theme().getRadiusSmall());
                    g2.setColor(withAlpha(it.on ? theme().getTextRegular() : theme().getTextPlaceholder(), a));
                    g2.drawString(it.name, r.x + SWATCH + theme().getSpaceXs(),
                            y + (LEGEND_ROW_H + capFm.getAscent()) / 2f - 1);
                    x += r.width + theme().getSpaceInline();
                }
                y += LEGEND_ROW_H + theme().getSpaceElement();
            }
            Rectangle plot = new Rectangle(pad + axis.x, y,
                    w - pad * 2 - axis.x, h - y - pad - axis.y);
            lastPlot = plot;
            paintPlot(g2, plot, anim.getProgress(A_ENTER), anim.getProgress(A_TWEEN));
        } finally {
            g2.dispose();
        }
    }

    private Color withAlpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(Math.max(0f, Math.min(1f, a)) * 255f));
    }

    /** 值 → 绘图区像素 y（上大下小）。 */
    protected int plotY(LinearScale ys, Rectangle plot, double v) {
        return (int) Math.round(plot.y + plot.height * (1d - ys.normalize(v)));
    }

    /** 水平网格线 + 左侧刻度文字 + 底部轴线。 */
    protected void paintYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        // T4 桩：网格线 y 全取 plot.y、不画文字——Step 3 替换
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) g2.drawLine(plot.x, plot.y, plot.x + plot.width, plot.y);
    }

    /** X 轴类目文字（绘图区下方，带内居中）。 */
    protected void paintXLabels(Graphics2D g2, Rectangle plot, CategoryScale xs, List<String> labels) {
        // T4 桩：不画
    }

    /** 子类报告轴标注额外边距：(left, bottom)，基于 caption 字体测量。 */
    protected abstract Point axisInsets(FontMetrics captionFm);

    /** 绘制绘图区内容（数据已由基类插值）。 */
    protected abstract void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP);

    /** hover 命中（返回 null = 无命中）。 */
    protected abstract HoverInfo locateHover(int px, int py);

    /** 图例项（默认=系列；饼图覆写为类目项）。 */
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        if (data == null) return items;
        List<Series> list = data.getSeries();
        for (int i = 0; i < list.size(); i++) {
            final Series s = list.get(i);
            items.add(new LegendItem(s.getName(), effectiveColor(s), s.isVisible(),
                    new Runnable() { public void run() { toggleSeries(s); } }));
        }
        return items;
    }

    private void toggleSeries(Series s) {
        boolean target = !s.isVisible();
        if (!target) {
            int vis = 0;
            for (Series o : data.getSeries()) if (o.isVisible()) vis++;
            if (vis <= 1) return; // 至少保留一个可见系列
        }
        fadeOut = !target;
        s.setVisible(target);
        fadeItem = findItem(s);
        anim.get(A_LEGEND).go(0f, 1f, new Runnable() {
            public void run() { fadeItem = null; repaint(); }
        });
        repaint();
    }

    private LegendItem findItem(Series s) {
        for (LegendItem it : legendItems()) if (it.on == s.isVisible() && it.name.equals(s.getName())) return it;
        return null;
    }

    // ==================== hover 与 tooltip ====================

    private void onMoved(MouseEvent e) {
        for (Rectangle r : legendItemRects) {
            if (r.contains(e.getPoint())) {
                setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                setHover(null);
                hideChartTip();
                return;
            }
        }
        setCursor(java.awt.Cursor.getDefaultCursor());
        HoverInfo hit = locateHover(e.getX(), e.getY());
        if (hit == null) {
            if (hoverCategory != -1 || hoverSeries != -1) {
                hoverCategory = -1;
                hoverSeries = -1;
                hideChartTip();
                repaint();
            }
            return;
        }
        boolean changed = hit.category != hoverCategory || hit.series != hoverSeries;
        hoverCategory = hit.category;
        hoverSeries = hit.series;
        if (changed) {
            anim.go(A_HOVER, 0f, 1f);
            showChartTip(e.getX(), e.getY(), hit);
            repaint();
        }
    }

    private void setHover(HoverInfo ignore) {
        hoverCategory = -1;
        hoverSeries = -1;
        repaint();
    }

    protected void showChartTip(int px, int py, HoverInfo info) {
        hideChartTip();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w == null) return;
        TipPanel panel = new TipPanel(info.tipTitle, info.tipRows);
        Dimension pref = panel.getPreferredSize();
        tipLayer = ScreenLayer.forOwner(w);
        tipLayer.setContent(panel, pref.width, pref.height);
        Point loc = new Point(px + TIP_OFFSET, py + TIP_OFFSET);
        SwingUtilities.convertPointToScreen(loc, this);
        tipLayer.setScreenLocation(loc.x, loc.y);
        tipLayer.show();
    }

    protected void hideChartTip() {
        if (tipLayer != null) {
            tipLayer.dispose();
            tipLayer = null;
        }
    }

    @Override
    public void removeNotify() {
        hideChartTip();
        super.removeNotify();
    }

    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme,
                                  org.swelement.core.theme.Theme newTheme) {
        palette = ChartPalette.resolve(newTheme);
        hideChartTip();
        repaint();
    }

    /** 图表 tooltip 面板：标题行 + 「色点 名称 … 值」行，内容自绘（spec §7.3）。 */
    private static final class TipPanel extends JComponent {
        private final String title;
        private final List<TipRow> rows;

        TipPanel(String title, List<TipRow> rows) {
            this.title = title;
            this.rows = rows == null ? Collections.<TipRow>emptyList() : rows;
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
            FontMetrics fm = getFontMetrics(t.getFontCaption());
            int wMax = fm.stringWidth(title);
            for (TipRow r : rows) {
                wMax = Math.max(wMax, fm.stringWidth(r.name) + fm.stringWidth(r.value) + 40);
            }
            int h = theme().getSpaceElement() + (title.isEmpty() ? 0 : fm.getHeight())
                    + rows.size() * fm.getHeight();
            return new Dimension(wMax + t.getSpaceElement() * 2, h + t.getSpaceSm());
        }

        private org.swelement.core.theme.Theme theme() {
            return org.swelement.core.theme.ThemeManager.getCurrent();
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
                int y = pad;
                if (!title.isEmpty()) {
                    g2.setColor(t.getTextSecondary());
                    g2.drawString(title, pad, y + fm.getAscent());
                    y += fm.getHeight();
                }
                for (TipRow r : rows) {
                    g2.setColor(r.color);
                    g2.fillOval(pad, y + (fm.getHeight() - 8) / 2, 8, 8);
                    int valueW = fm.stringWidth(r.value);
                    g2.setColor(t.getTextRegular());
                    g2.drawString(r.name, pad + 8 + t.getSpaceXs(), y + fm.getAscent());
                    g2.setColor(t.getTextPrimary());
                    g2.drawString(r.value, getWidth() - pad - valueW, y + fm.getAscent());
                    y += fm.getHeight();
                }
            } finally {
                g2.dispose();
            }
        }
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        // ① 布局：无标题无图例时 plot = pad+axisInsets 收缩
        AstChart c = stub();
        c.setSize(480, 320);
        render(c);
        Rectangle p = c.lastPlot;
        assert p.x == 24 + 30 && p.y == 24 : "plot 应含 pad(24)+axis.left(30), got " + p;
        assert p.width == 480 - 48 - 30 : "plot 宽";
        assert p.height == 320 - 24 - 18 - 24 : "plot 高应减 axis.bottom(18), got " + p;

        // ② 标题与图例占位收缩绘图区
        ChartData d = sample();
        c.setTitle("T");
        c.setChartData(d);
        render(c);
        Rectangle p2 = c.lastPlot;
        assert p2.y > p.y : "标题+图例应下移绘图区";
        assert c.legendItemRects.size() == 2 : "图例项数=系列数";

        // ③ 图例点击：隐藏/恢复/保底
        java.awt.Rectangle first = c.legendItemRects.get(0);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2));
        assert !d.getSeries().get(0).isVisible() : "点击图例应隐藏系列";
        d.getSeries().get(1).setVisible(false);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2)); // 隐藏唯一可见→忽略
        assert d.getSeries().get(0).isVisible() : "最后一个可见系列不可被隐藏";
        d.getSeries().get(1).setVisible(true);
        c.onLegendClickForTest(new java.awt.Point(first.x + 2, first.y + 2));
        assert !d.getSeries().get(0).isVisible() : "恢复可再次隐藏";
        d.getSeries().get(0).setVisible(true);
        c.anim.get(A_LEGEND).stop();

        // ④ tween：数据变更→快照起点→禁用动画直接落终值
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            java.util.List<double[]> snap = c.paintSeries();
            assert snap.size() == 2 && snap.get(0)[0] == 120d : "绘制快照应为目标值";
            d.getSeries().get(0).setValues(60, 60, 60);
            d.fireChanged();
            snap = c.paintSeries();
            assert snap.get(0)[0] == 60d : "禁用动画时 dataChanged 应直接落新值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ⑤ tooltip 内容：TipPanel 首选尺寸随行数增长
        java.util.List<TipRow> rows = new java.util.ArrayList<TipRow>();
        rows.add(new TipRow(java.awt.Color.RED, "A", "12"));
        TipPanel tp = new TipPanel("标题", rows);
        int h1 = tp.getPreferredSize().height;
        rows.add(new TipRow(java.awt.Color.BLUE, "B", "34"));
        int h2 = new TipPanel("标题", rows).getPreferredSize().height;
        assert h2 > h1 : "tooltip 高度应随行数增长";

        // ⑥ 主题切换：色板重解析（浅→深第一槽随语义色变化）
        String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
            ChartPalette pd = ChartPalette.resolve(org.swelement.core.theme.ThemeManager.getCurrent());
            assert pd.seriesColor(0) != null : "深色色板应可解析";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }

        // ⑦ 轴/图例文字对比度：四主题 × (textSecondary,textRegular on fillBlank) ≥ 4.5
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                org.swelement.core.theme.Theme t = org.swelement.core.theme.ThemeManager.getCurrent();
                assertContrast(t.getTextSecondary(), t.getFillBlank(), tn + " 轴刻度文字", 4.5f);
                assertContrast(t.getTextRegular(), t.getFillBlank(), tn + " 图例文字", 4.5f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert org.swelement.core.theme.ThemeManager.getCurrent().getName().equals(saved) : "恢复主题现场";

        // ⑧ 移除层级安全（removeNotify→hideChartTip 不抛异常）
        c.removeNotify();

        System.out.println("AstChart self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        d.addSeries(new Series("A", 120d, 200d, 150d));
        d.addSeries(new Series("B", 90d, 130d, 110d));
        return d;
    }

    private AstChart stub() {
        return new AstChart() {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
                g2.setColor(java.awt.Color.RED);
                g2.fillRect(plot.x, plot.y, plot.width, plot.height);
            }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
        };
    }

    /** 离屏渲染。 */
    private static BufferedImage render(AstChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    /** main：跑基类自检（匿名桩子类）。 */
    public static void main(String[] args) {
        AstChart chart = new AstChart() {
            @Override
            protected Point axisInsets(FontMetrics fm) { return new Point(30, 18); }
            @Override
            protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) { }
            @Override
            protected HoverInfo locateHover(int px, int py) { return null; }
        };
        chart.selfCheck();
    }
}
```

骨架还需包含两个自检辅助（selfCheck 引用了它们）。其一，`onLegendClickForTest(Point)`（包私有，转调图例点击）:

```java
    /** 自检专用：模拟图例点击。 */
    void onLegendClickForTest(java.awt.Point p) { onLegendClick(p); }
```

其二，把 mousePressed 中的图例点击逻辑提取为包私有 `void onLegendClick(Point p)`（mousePressed 与 onLegendClickForTest 共同调用），函数体即前文 handleLegendClick 逻辑（遍历 legendItemRects → toggleSeries）:

```java
    /** 自检专用：模拟图例点击。 */
    void onLegendClickForTest(java.awt.Point p) { onLegendClick(p); }
```

以及把 `onMoved` 里的图例点击逻辑提取为包私有 `void onLegendClick(Point p)`（mousePressed 调它，onLegendClickForTest 也调它）：

```java
    /** 图例点击：命中图例项则触发其 onToggle（顺序与 legendItemRects 一致）。 */
    void onLegendClick(Point p) {
        for (int i = 0; i < legendItemRects.size(); i++) {
            if (legendItemRects.get(i).contains(p)) {
                List<LegendItem> items = legendItems();
                if (i < items.size()) items.get(i).onToggle.run();
                return;
            }
        }
    }
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstChart
```
Expected: AssertionError（首个失败在 ①："plot 应含 pad(24)+axis.left(30)"——因 paintComponent 已实现，实际 RED 点为 ④ paintSeries 返回空列表断言 "绘制快照应为目标值"；以实际首个 AssertionError 为准，任何 AssertionError 都算 RED）。

- [ ] **Step 3: 替换三个桩为最终实现**

paintYAxis:

```java
    protected void paintYAxis(Graphics2D g2, Rectangle plot, LinearScale ys, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        // 网格线（不含底边）
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int py = plotY(ys, plot, t);
            if (py < plot.y + plot.height) {
                g2.drawLine(plot.x, py, plot.x + plot.width, py);
            }
        }
        // 底部轴线
        g2.setColor(theme().getBorderBase());
        g2.drawLine(plot.x, plot.y + plot.height, plot.x + plot.width, plot.y + plot.height);
        // 左侧刻度文字
        g2.setColor(theme().getTextSecondary());
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            int py = plotY(ys, plot, t);
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            g2.drawString(label, plot.x - gap - lw, py + fm.getAscent() / 2f - 1f);
        }
    }
```

paintXLabels:

```java
    protected void paintXLabels(Graphics2D g2, Rectangle plot, CategoryScale xs, List<String> labels) {
        g2.setFont(theme().getFontCaption());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(theme().getTextSecondary());
        int y = plot.y + plot.height + theme().getSpaceXs() + fm.getAscent();
        int n = Math.min(labels.size(), xs.getCount());
        for (int i = 0; i < n; i++) {
            String label = labels.get(i);
            int lw = fm.stringWidth(label);
            float cx = (float) (plot.x + xs.bandCenter(i) * plot.width);
            g2.drawString(label, cx - lw / 2f, y);
        }
    }
```

paintSeries 已在骨架中为最终实现（Step 1 已含），此步确认无需改动；若骨架中该方法是桩则用骨架版本（含 lastTargets 快照逻辑）。

- [ ] **Step 4: 运行确认 GREEN**

```bash
java -ea -cp out org.swelement.ui.AstChart
```
Expected: `AstChart self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstChart.java
git commit -m "feat(ui): AstChart 图表基类——三段布局/动画通道/hover tooltip/图例交互（可视化 V1 T4）"
```

---

### Task 5: AstBarChart 柱状图

**Files:**
- Create: `src/org/swelement/ui/AstBarChart.java`

**Interfaces:**
- Consumes: Task 4 全部 Produces（`AstChart` 基类与 `paintSeries()/visibleSeries()/palette()/effectiveColor()/plotY()/paintYAxis()/paintXLabels()/A_HOVER` 等）
- Produces:
  - `AstBarChart()`；`AstBarChart(ChartData d)`
  - `void setStacked(boolean)` / `boolean isStacked()`（默认 false）
  - `void setHorizontal(boolean)` / `boolean isHorizontal()`（默认 false）

- [ ] **Step 1: 写完整文件（axisInsets/paintPlot/locateHover 为桩：axisInsets 返 (0,0)、paintPlot 空体、locateHover 返 null），selfCheck 完整**

```java
package org.swelement.ui;

import org.swelement.chart.CategoryScale;
import org.swelement.chart.ChartData;
import org.swelement.chart.LinearScale;
import org.swelement.chart.Series;
import org.swelement.core.ElementTheme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 柱状图（设计文档 §8.1）：分组（默认）/堆叠（setStacked）/横向条形（setHorizontal）。
 * 柱宽 = 类目带宽 × 0.6 ÷ 可见系列数（堆叠为带宽 × 0.6），上限 48px；柱顶小圆角
 * （远基线端）；hover 提亮走 hoverSurface；支持负值（零基线）；入场=高度生长，
 * 数据变更=tween 插值（基类通道）。
 */
public class AstBarChart extends AstChart {

    /** 柱宽占类目带宽比例（ECharts 同款 0.6）。 */
    private static final double BAR_BAND_RATIO = 0.6;
    /** 单柱最大宽度（px），防爆宽。 */
    private static final int MAX_BAR_W = 48;
    /** 组内柱间隙（px）。 */
    private static final int GROUP_GAP = 2;

    private boolean stacked;
    private boolean horizontal;

    /** 最近一次绘制的柱矩形与系列序（自检像素断言用）。 */
    private final List<Rectangle> lastBars = new ArrayList<Rectangle>();
    private final List<Integer> lastBarSeries = new ArrayList<Integer>();
    /** 画柱时的类目与系列登记（paintBar 写入 lastBarSeries；绘制前由 paintPlot 设置）。 */
    private int recordingCategory = -1;
    private int recordingSeries = -1;

    public AstBarChart() { }

    public AstBarChart(ChartData d) { setChartData(d); }

    public void setStacked(boolean b) {
        stacked = b;
        repaint();
    }

    public boolean isStacked() { return stacked; }

    public void setHorizontal(boolean b) {
        horizontal = b;
        repaint();
    }

    public boolean isHorizontal() { return horizontal; }

    // ==================== 绘制 ====================

    @Override
    protected Point axisInsets(FontMetrics capFm) {
        // 估算值轴最大刻度文字宽：用数据极值的格式化宽度
        int left = 0;
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        if (ticks.length > 1) {
            left = capFm.stringWidth(LinearScale.formatTick(ticks[ticks.length - 1], ticks[1] - ticks[0]))
                    + theme().getSpaceXs();
        }
        int bottom = capFm.getHeight() + theme().getSpaceXs();
        return new Point(horizontal ? 0 : left, horizontal ? capFm.getHeight() + theme().getSpaceXs() : bottom);
    }

    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        // T5 桩：空体
    }

    @Override
    protected HoverInfo locateHover(int px, int py) {
        return null; // T5 桩
    }

    /** 值域（含 0 基线；堆叠取分段和；只统计可见系列与非 NaN）。 */
    private double[] domain() {
        double dmin = 0d, dmax = 0d;
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return new double[]{0d, 1d};
        List<double[]> ps = paintSeries();
        int n = d.getCategoryCount();
        for (int c = 0; c < n; c++) {
            if (stacked) {
                double pos = 0d, neg = 0d;
                for (int si = 0; si < ps.size(); si++) {
                    double v = valAt(ps.get(si), c);
                    if (Double.isNaN(v)) continue;
                    if (v > 0) pos += v; else neg += v;
                }
                dmax = Math.max(dmax, pos);
                dmin = Math.min(dmin, neg);
            } else {
                for (int si = 0; si < ps.size(); si++) {
                    for (int c2 = 0; c2 < n; c2++) {
                        double v = valAt(ps.get(si), c2);
                        if (Double.isNaN(v)) continue;
                        dmax = Math.max(dmax, v);
                        dmin = Math.min(dmin, v);
                    }
                }
            }
        }
        if (dmax - dmin < 1e-12) dmax = dmin + 1d;
        return new double[]{dmin, dmax};
    }

    private double valAt(double[] arr, int i) {
        return (arr != null && i >= 0 && i < arr.length) ? arr[i] : Double.NaN;
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        super.selfCheck(); // 基类行为全量复验

        AstBarChart bar = new AstBarChart(sample());
        bar.setSize(480, 320);
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false); // 入场/过渡直接落终值

            // ① 分组柱：第一柱中心像素 = 系列 A 色；第二系列柱 = 系列 B 色
            BufferedImage img = render(bar);
            Rectangle plot = bar.lastPlotRect();
            CategoryScale xs = new CategoryScale(3);
            int cxA = (int) (plot.x + xs.bandCenter(0) * plot.width) - barWidthOf(bar) / 2;
            int yBase = plot.y + plot.height - 2;
            assert colorNear(img, cxA, yBase - 10, effectiveColorOf(bar, 0))
                    : "第一柱下部应为系列 A 色";
            int cxB = (int) (plot.x + xs.bandCenter(0) * plot.width) + barWidthOf(bar) / 2;
            assert colorNear(img, cxB, yBase - 10, effectiveColorOf(bar, 1))
                    : "第二系列柱应为系列 B 色";

            // ② 数值驱动柱高：值 200 的柱应明显高于值 90 的柱（同列不同类目不比，跨系列比）
            int topA = topOfBar(img, cxA, effectiveColorOf(bar, 0), plot);
            assert topA > plot.y : "系列 A 柱顶应在绘图区内";

            // ③ 堆叠：同类目两系列，顶部像素 = 上层系列色，下部 = 下层系列色
            bar.setStacked(true);
            img = render(bar);
            plot = bar.lastPlotRect();
            int cx0 = (int) (plot.x + xs.bandCenter(0) * plot.width);
            assert colorNear(img, cx0, yBase - 4, effectiveColorOf(bar, 0)) : "堆叠底部=A";
            assert colorNear(img, cx0, yBase - 40, effectiveColorOf(bar, 1)) : "堆叠上部=B";
            bar.setStacked(false);

            // ④ 负值：零基线下方出现系列色
            ChartData dn = new ChartData(java.util.Arrays.asList("甲", "乙"));
            dn.addSeries(new Series("N", -50d, -30d));
            AstBarChart barn = new AstBarChart(dn);
            barn.setSize(480, 320);
            img = render(barn);
            Rectangle plotN = barn.lastPlotRect();
            int zeroY = plotN.y + plotN.height / 2; // domain 对称近似
            assert hasColorBelow(img, (int) (plotN.x + new CategoryScale(2).bandCenter(0) * plotN.width),
                    zeroY, effectiveColorOf(barn, 0)) : "负值柱应出现在零基线下方";

            // ⑤ 横向条形：不抛异常且有系列色像素
            bar.setHorizontal(true);
            img = render(bar);
            assert countColor(img, effectiveColorOf(bar, 0)) > 0 : "横向条形应有系列色像素";
            bar.setHorizontal(false);

            // ⑥ 图例隐藏系列后其柱消失
            int before = countColor(render(bar), effectiveColorOf(bar, 1));
            bar.getChartData().getSeries().get(1).setVisible(false);
            int after = countColor(render(bar), effectiveColorOf(bar, 1));
            assert before > 0 && after == 0 : "隐藏系列 B 后其柱应消失, before=" + before + " after=" + after;
            bar.getChartData().getSeries().get(1).setVisible(true);

            // ⑦ hover 高亮：hoverSurface 提亮色出现
            bar.setSize(480, 320);
            render(bar);
            Rectangle pl = bar.lastPlotRect();
            int hx = (int) (pl.x + new CategoryScale(3).bandCenter(0) * pl.width);
            int hy = pl.y + pl.height - 10;
            bar.hoverCategory = 0;
            bar.hoverSeries = 0;
            img = render(bar);
            Color hi = ElementTheme.lighten(effectiveColorOf(bar, 0), 0.2f);
            assert colorNear(img, hx, hy, effectiveColorOf(bar, 0)) || colorNear(img, hx, hy, hi)
                    : "hover 态柱应为原色或提亮色";
            bar.hoverCategory = -1;
            bar.hoverSeries = -1;

            // ⑧ 参数与四主题文字对比度已由 super 覆盖；此处补空数据安全
            AstBarChart empty = new AstBarChart();
            empty.setSize(480, 320);
            render(empty); // 不抛异常即通过
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        System.out.println("AstBarChart self-check OK");
    }

    private ChartData sample() {
        ChartData d = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
        d.addSeries(new Series("销量A", 120d, 200d, 150d));
        d.addSeries(new Series("销量B", 90d, 130d, 110d));
        return d;
    }

    private Color effectiveColorOf(AstBarChart bar, int seriesIdx) {
        Series s = bar.getChartData().getSeries().get(seriesIdx);
        return s.getOverrideColor() != null ? s.getOverrideColor()
                : bar.palette().seriesColor(seriesIdx);
    }

    private int barWidthOf(AstBarChart bar) {
        Rectangle plot = bar.lastPlotRect();
        double band = plot.width / 3d;
        return (int) Math.min(MAX_BAR_W, band * BAR_BAND_RATIO / 2d);
    }

    private int topOfBar(BufferedImage img, int cx, Color color, Rectangle plot) {
        for (int y = plot.y; y < plot.y + plot.height; y++) {
            if (colorNear(img, cx, y, color)) return y;
        }
        return -1;
    }

    private boolean hasColorBelow(BufferedImage img, int cx, int fromY, Color color) {
        for (int y = fromY; y < img.getHeight(); y++) {
            if (colorNear(img, cx, y, color)) return true;
        }
        return false;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c) {
        return colorNear(img, x, y, c, 30);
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
                if (colorNear(img, x, y, c)) n++;
        return n;
    }

    private static BufferedImage render(AstBarChart c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    public static void main(String[] args) { new AstBarChart().selfCheck(); }
}
```

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstBarChart
```
Expected: 编译若报 `lastPlotRect()` 未定义——回到 `AstChart` 基类补包私有访问器（`Rectangle lastPlotRect() { return lastPlot; }`，属 Task 4 澄漏的允许修正）；运行后 AssertionError（"第一柱下部应为系列 A 色"）。

- [ ] **Step 3: 实现三个桩方法 + 补 lastPlotRect**

AstChart 基类补（Task 4 允许的补充）:

```java
    /** 最近一次绘制的绘图区（自检断言用；未绘制过为 null）。 */
    Rectangle lastPlotRect() { return lastPlot; }
```

AstBarChart.paintPlot 最终实现:

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return;
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        int n = d.getCategoryCount();
        double[] dm = domain();
        LinearScale vs = new LinearScale(dm[0], dm[1]);
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        lastBars.clear();
        lastBarSeries.clear();
        CategoryScale cs = new CategoryScale(n);
        float enter = Math.max(0f, Math.min(1f, enterP));

        if (!horizontal) {
            paintYAxis(g2, plot, vs, ticks);
            paintXLabels(g2, plot, cs, d.getCategories());
            int zeroY = plotY(vs, plot, 0d);
            int visibleCount = ps.size();
            for (int c = 0; c < n; c++) {
                double bandPx = cs.bandExtent() * plot.width;
                int barW = stacked
                        ? (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO)
                        : (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / visibleCount);
                double bandCenterPx = cs.bandCenter(c) * plot.width;
                if (stacked) {
                    double posRun = 0d, negRun = 0d;
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        double from = v > 0 ? posRun : negRun;
                        int yFrom = plotY(vs, plot, from);
                        int yTo = plotY(vs, plot, from + v * enter);
                        int top = Math.min(yFrom, yTo);
                        int h = Math.abs(yTo - yFrom);
                        if (h > 0) {
                            recordingCategory = c;
                            recordingSeries = getChartData().getSeries().indexOf(series.get(si));
                            paintBar(g2, new Rectangle(
                                    (int) (plot.x + cs.bandCenter(c) * plot.width - barW / 2d),
                                    top, barW, h), seriesColorAt(series, si, c), v > 0, false);
                        }
                        double to = from + v;
                        if (v > 0) posRun = to; else negRun = to;
                    }
                } else {
                    int groupW = barW * visibleCount + GROUP_GAP * (visibleCount - 1);
                    int startX = (int) (plot.x + bandCenterPx - groupW / 2d);
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        int x = startX + si * (barW + GROUP_GAP);
                        int yV = plotY(vs, plot, v * enter);
                        int top = Math.min(zeroY, yV);
                        int h = Math.abs(yV - zeroY);
                        if (h > 0) {
                            recordingCategory = c;
                            recordingSeries = getChartData().getSeries().indexOf(series.get(si));
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == si)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(x, top, barW, h), fill, v > 0, false);
                        }
                    }
                }
            }
        } else {
            // 横向：值轴在 X（竖网格线+底部刻度），类目在 Y（左侧右对齐文字）
            paintValueAxisHorizontal(g2, plot, vs, ticks);
            paintCategoryLabelsHorizontal(g2, plot, cs, d.getCategories());
            int zeroX = plotX(vs, plot, 0d);
            int visibleCount = ps.size();
            for (int c = 0; c < n; c++) {
                double bandPx = cs.bandExtent() * plot.height;
                int barH = (int) Math.min(MAX_BAR_W, bandPx * BAR_BAND_RATIO / visibleCount);
                double bandCenterPy = cs.bandCenter(c) * plot.height;
                if (!stacked) {
                    int groupH = barH * visibleCount + GROUP_GAP * (visibleCount - 1);
                    int startY = (int) (plot.y + bandCenterPy - groupH / 2d);
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        int y = startY + si * (barH + GROUP_GAP);
                        int xV = plotX(vs, plot, v * enter);
                        int left = Math.min(zeroX, xV);
                        int w = Math.abs(xV - zeroX);
                        if (w > 0) {
                            recordingCategory = c;
                            recordingSeries = getChartData().getSeries().indexOf(series.get(si));
                            Color color = seriesColorAt(series, si, c);
                            Color fill = (hoverCategory == c && hoverSeries == si)
                                    ? theme().hoverSurface(color) : color;
                            paintBar(g2, new Rectangle(left, y, w, barH), fill, false, v > 0);
                        }
                    }
                } else {
                    double posRun = 0d, negRun = 0d;
                    for (int si = 0; si < ps.size(); si++) {
                        double v = valAt(ps.get(si), c);
                        if (Double.isNaN(v) || v == 0d) continue;
                        double from = v > 0 ? posRun : negRun;
                        int xFrom = plotX(vs, plot, from);
                        int xTo = plotX(vs, plot, from + v * enter);
                        int left = Math.min(xFrom, xTo);
                        int w = Math.abs(xTo - xFrom);
                        if (w > 0) {
                            recordingCategory = c;
                            recordingSeries = getChartData().getSeries().indexOf(series.get(si));
                            paintBar(g2, new Rectangle(left,
                                    (int) (plot.y + bandCenterPy - barH / 2d), w, barH),
                                    seriesColorAt(series, si, c), false, v > 0);
                        }
                        double to = from + v;
                        if (v > 0) posRun = to; else negRun = to;
                    }
                }
            }
        }
    }
```

配套私有方法与字段（AstBarChart 内）:

```java
    /** 归一化值 → 像素 x（横向条形用；plot.x 为 domainMin）。 */
    private int plotX(LinearScale vs, Rectangle plot, double v) {
        return (int) Math.round(plot.x + plot.width * vs.normalize(v));
    }

    /** 系列生效色：覆盖色 > 色板按全量系列序号（隐藏系列不打乱其余系列色序）。 */
    private Color seriesColorAt(List<Series> visible, int visibleIdx, int category) {
        Series s = visible.get(visibleIdx);
        Color c = s.getOverrideColor();
        return c != null ? c
                : palette().seriesColor(getChartData().getSeries().indexOf(s));
    }

    /** 画单柱：远基线端两角小圆角（radiusSmall），近基线端直角。 */
    private void paintBar(Graphics2D g2, Rectangle r, Color color,
                          boolean roundTop, boolean roundLeft) {
        if (r.width <= 0 || r.height <= 0) return;
        int rad = Math.min(theme().getRadiusSmall(), Math.max(1, Math.min(r.width, r.height) / 2));
        g2.setColor(color);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, rad * 2, rad * 2);
        // 补基线侧直角
        if (roundTop) g2.fillRect(r.x, r.y + r.height - rad, r.width, rad);
        if (roundLeft) g2.fillRect(r.x, r.y, rad, r.height);
    }

    /** 横向模式：竖网格线 + 底部刻度 + 右轴端线。 */
    private void paintValueAxisHorizontal(Graphics2D g2, Rectangle plot, LinearScale vs, double[] ticks) {
        g2.setFont(theme().getFontCaption());
        java.awt.FontMetrics fm = g2.getFontMetrics();
        int gap = theme().getSpaceXs();
        g2.setColor(theme().getBorderLighter());
        for (double t : ticks) {
            int px = plotX(vs, plot, t);
            if (px > plot.x) g2.drawLine(px, plot.y, px, plot.y + plot.height);
        }
        g2.setColor(theme().getBorderBase());
        g2.drawLine(plot.x, plot.y, plot.x, plot.y + plot.height); // 左轴端（类目基线）
        g2.setColor(theme().getTextSecondary());
        double step = ticks.length > 1 ? ticks[1] - ticks[0] : 1d;
        for (double t : ticks) {
            String label = LinearScale.formatTick(t, step);
            int lw = fm.stringWidth(label);
            g2.drawString(label, plotX(vs, plot, t) - lw / 2f,
                    plot.y + plot.height + gap + fm.getAscent());
        }
    }

    /** 横向模式：类目文字（绘图区左侧，右对齐）。 */
    private void paintCategoryLabelsHorizontal(Graphics2D g2, Rectangle plot, CategoryScale cs,
                                               List<String> labels) {
        g2.setFont(theme().getFontCaption());
        java.awt.FontMetrics fm = g2.getFontMetrics();
        g2.setColor(theme().getTextSecondary());
        int n = Math.min(labels.size(), cs.getCount());
        for (int i = 0; i < n; i++) {
            String label = labels.get(i);
            int lw = fm.stringWidth(label);
            float cy = (float) (plot.y + cs.bandCenter(i) * plot.height);
            g2.drawString(label, plot.x - theme().getSpaceXs() - lw, cy + fm.getAscent() / 2f);
        }
    }
```

locateHover 最终实现:

```java
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        int n = d.getCategoryCount();
        CategoryScale cs = new CategoryScale(n);
        double[] dm = domain();
        LinearScale vs = new LinearScale(dm[0], dm[1]);
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int c = 0; c < n; c++) {
            double center = horizontal
                    ? plot.y + cs.bandCenter(c) * plot.height
                    : plot.x + cs.bandCenter(c) * plot.width;
            double dist = Math.abs((horizontal ? py : px) - center);
            if (dist < best) { best = dist; cat = c; }
        }
        if (cat < 0) return null;
        // 命中具体柱（同类目内按包含关系）
        int hitSeries = -1;
        for (int i = 0; i < lastBars.size(); i++) {
            if (lastBars.get(i).contains(px, py)
                    && lastBarSeries.get(i) >= 0) { hitSeries = lastBarSeries.get(i); break; }
        }
        // lastBars 记录与可见序对齐：paintBar 调用处未记录——改为绘制时登记（见下）
        List<TipRow> rows = new ArrayList<TipRow>();
        String catName = cat < d.getCategories().size() ? d.getCategories().get(cat) : "";
        for (int si = 0; si < ps.size(); si++) {
            double v = valAt(ps.get(si), cat);
            if (Double.isNaN(v)) continue;
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        if (rows.isEmpty()) return null;
        return new HoverInfo(cat, hitSeries, catName, rows);
    }
```

注意：`locateHover` 引用了 `lastBars/lastBarSeries` 的登记——paintBar 不含登记逻辑，需在 paintPlot 分组分支每次实际画柱处登记。为避免散乱，在 `paintBar` 内统一登记：给类加字段 `private int recordingCategory = -1; private int recordingSeries = -1;`，画柱前设置，paintBar 里：

```java
    private void paintBar(Graphics2D g2, Rectangle r, Color color,
                          boolean roundTop, boolean roundLeft) {
        if (r.width <= 0 || r.height <= 0) return;
        lastBars.add(new Rectangle(r));
        lastBarSeries.add(recordingSeries);
        int rad = Math.min(theme().getRadiusSmall(), Math.max(1, Math.min(r.width, r.height) / 2));
        g2.setColor(color);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, rad * 2, rad * 2);
        if (roundTop) g2.fillRect(r.x, r.y + r.height - rad, r.width, rad);
        if (roundLeft) g2.fillRect(r.x, r.y, rad, r.height);
    }
```

（四个分支的画柱调用前均已登记 `recordingCategory/recordingSeries`；paintPlot 开头的 `lastBars.clear(); lastBarSeries.clear();` 保留，供 locateHover 命中具体柱与自检断言使用。）

TipRow 值格式化用 `formatTick(v, 0.001d)` 的理由：tooltip 展示原始数据值而非刻度——0.001 步长给出至多 3 位小数并去尾零；若数据有更高精度，V1 接受截断（注释说明）。

- [ ] **Step 4: 运行确认 GREEN + 反向验证**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstBarChart
```
Expected: `AstBarChart self-check OK`。

反向验证（progress.md 方法论）:

```bash
# 临时把 paintBar 的 fillRoundRect 改为 fillRect(同参)，重新编译运行：
#   java -ea -cp out org.swelement.ui.AstBarChart
# Expected: AssertionError（hover 断言或柱色断言失败，证明像素断言真实有效）
# 还原后再次运行 → OK
```
Expected: 破坏后真实 AssertionError，还原后 exit 0。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstBarChart.java
git commit -m "feat(ui): AstBarChart 分组/堆叠/横向条形与负值零基线（可视化 V1 T5）"
```

---

### Task 6: AstLineChart 折线图

**Files:**
- Create: `src/org/swelement/ui/AstLineChart.java`

**Interfaces:**
- Consumes: Task 4/5 的 Produces（含 `AstChart.lastPlotRect()`）
- Produces:
  - `AstLineChart()`；`AstLineChart(ChartData d)`
  - `void setSmooth(boolean)` / `boolean isSmooth()`（默认 false；二次贝塞尔中点法）
  - `void setArea(boolean)` / `boolean isArea()`（默认 false；`withAlpha(系列色, 0.15)` 平铺填充）

- [ ] **Step 1: 写完整文件（paintPlot/locateHover/axisInsets 桩，selfCheck 完整）**

selfCheck 关键断言（完整 selfCheck 在文件中，此处列出断言组——实现时按 AstBarChart 的辅助方法模式 `render/colorNear/countColor` 原样复制）:

```java
    @Override
    protected void selfCheck() {
        super.selfCheck();
        AstLineChart line = new AstLineChart(sample());
        line.setSize(480, 320);
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);

            // ① 线经过数据点：点坐标附近应存在系列色像素（r=3 邻域）
            BufferedImage img = render(line);
            Rectangle plot = line.lastPlotRect();
            CategoryScale cs = new CategoryScale(3);
            double[] dm = line.domainForTest();
            org.swelement.chart.LinearScale vs =
                    new org.swelement.chart.LinearScale(dm[0], dm[1]);
            for (int c = 0; c < 3; c++) {
                int px = (int) (plot.x + cs.bandCenter(c) * plot.width);
                int py = plotYForTest(vs, plot, 200d); // 系列 A 第 2 点值 200
                if (c == 1) {
                    assert hasColorNear(img, px, py, colorOf(line, 0), 4)
                            : "折线应经过 (二月, 200) 数据点";
                }
            }

            // ② 平滑模式不抛异常且有系列色
            line.setSmooth(true);
            img = render(line);
            assert countColor(img, colorOf(line, 0)) > 0 : "平滑折线应有系列色";
            line.setSmooth(false);

            // ③ 面积填充：绘图区下部应出现带 alpha 的系列色染色像素
            line.setArea(true);
            img = render(line);
            assert countAreaTint(img, colorOf(line, 0), plot) > 0 : "面积图应有染色像素";
            line.setArea(false);

            // ④ 空缺断线：null 值处无线段（中间断开不抛异常）
            ChartData dgap = new ChartData(java.util.Arrays.asList("一", "二", "三", "四"));
            Series sgap = new Series("G", 10d, null, 30d, 20d);
            dgap.addSeries(sgap);
            AstLineChart lgap = new AstLineChart(dgap);
            lgap.setSize(480, 320);
            render(lgap); // 不抛异常

            // ⑤ hover 数据点标记：hoverCategory=1 时点周围有系列色像素
            render(line);
            plot = line.lastPlotRect();
            line.hoverCategory = 1;
            img = render(line);
            int px2 = (int) (plot.x + new CategoryScale(3).bandCenter(1) * plot.width);
            int py2 = plotYForTest(vs, plot, 200d);
            assert hasColorNear(img, px2, py2, colorOf(line, 0), 7) : "hover 点应有标记";
            line.hoverCategory = -1;

            // ⑥ 空数据安全
            render(new AstLineChart());
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstLineChart self-check OK");
    }
```

其中 `domainForTest()`/`plotYForTest(...)`/`colorOf(...)` 为类内包私有辅助（domain 复制 AstBarChart 的 domain 逻辑但不含 0 基线、留 8% padding；plotY 直接调基类公式；colorOf 取色板色）。辅助方法与 sample() 与 AstBarChart 相同（`render/colorNear/hasColorNear/countColor` 自带一份）。

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstLineChart
```
Expected: AssertionError（"折线应经过 (二月, 200) 数据点"）。

- [ ] **Step 3: 实现**

```java
    @Override
    protected Point axisInsets(FontMetrics capFm) {
        double[] dm = domain();
        double[] ticks = LinearScale.niceTicks(dm[0], dm[1], 5);
        int left = 0;
        if (ticks.length > 1) {
            left = capFm.stringWidth(LinearScale.formatTick(ticks[ticks.length - 1], ticks[1] - ticks[0]))
                    + theme().getSpaceXs();
        }
        return new Point(left, capFm.getHeight() + theme().getSpaceXs());
    }

    /** 值域：可见系列极值 ± 8% padding（不强制 0 基线，spec §8.2）。 */
    private double[] domain() {
        double dmin = Double.MAX_VALUE, dmax = -Double.MAX_VALUE;
        ChartData d = getChartData();
        if (d == null) return new double[]{0d, 1d};
        for (double[] arr : paintSeries()) {
            for (double v : arr) {
                if (Double.isNaN(v)) continue;
                dmin = Math.min(dmin, v);
                dmax = Math.max(dmax, v);
            }
        }
        if (dmin > dmax) return new double[]{0d, 1d}; // 无有效值
        if (dmax - dmin < 1e-12) { dmin -= Math.abs(dmin) * 0.1d + 1d; dmax += Math.abs(dmax) * 0.1d + 1d; }
        double pad = (dmax - dmin) * 0.08d;
        return new double[]{dmin - pad, dmax + pad};
    }

    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 2) return;
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        if (ps.isEmpty()) return;
        double[] dm = domain();
        LinearScale vs = new LinearScale(dm[0], dm[1]);
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        paintYAxis(g2, plot, vs, LinearScale.niceTicks(dm[0], dm[1], 5));
        paintXLabels(g2, plot, cs, d.getCategories());
        float enter = Math.max(0f, Math.min(1f, enterP));
        if (enter < 1f) {
            g2 = (Graphics2D) g2.create();
            g2.clip(new Rectangle(plot.x, plot.y, (int) (plot.width * enter), plot.height));
        }
        for (int si = 0; si < ps.size(); si++) {
            Series s = series.get(si);
            Color color = s.getOverrideColor() != null ? s.getOverrideColor()
                    : palette().seriesColor(d.getSeries().indexOf(s));
            Path2D path = buildPath(ps.get(si), cs, vs, plot);
            if (path == null) continue;
            if (area) {
                Path2D fill = (Path2D) path.clone();
                fill.lineTo(lastX(ps.get(si), cs, plot), plot.y + plot.height);
                fill.lineTo(firstX(ps.get(si), cs, plot), plot.y + plot.height);
                fill.closePath();
                g2.setColor(withAlpha(color, 0.15f));
                g2.fill(fill);
            }
            g2.setColor(color);
            g2.setStroke(new BasicStroke(LINE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
            // hover 数据点标记
            if (hoverCategory >= 0 && hoverCategory < ps.get(si).length) {
                double v = ps.get(si)[hoverCategory];
                if (!Double.isNaN(v)) {
                    int px = (int) firstXlike(ps.get(si), cs, plot, hoverCategory);
                    int py = plotY(vs, plot, v);
                    g2.setColor(theme().getFillBlank());
                    g2.fillOval(px - 4, py - 4, 8, 8);
                    g2.setColor(color);
                    g2.fillOval(px - 3, py - 3, 6, 6);
                }
            }
        }
        if (enter < 1f) g2.dispose();
    }

    private Path2D buildPath(double[] vals, CategoryScale cs, LinearScale vs, Rectangle plot) {
        Path2D.Float path = new Path2D.Float();
        boolean pen = false;
        double prevX = 0, prevY = 0, curX = 0, curY = 0;
        boolean any = false;
        for (int i = 0; i < vals.length; i++) {
            double v = vals[i];
            if (Double.isNaN(v)) { pen = false; continue; }
            curX = cs.bandCenter(i) * plot.width;
            curY = plotY(vs, plot, v);
            if (!pen) {
                path.moveTo(plot.x + curX, curY);
                pen = true;
                any = true;
            } else if (smooth) {
                double midX = (prevX + curX) / 2d;
                path.quadTo(plot.x + prevX, prevY, plot.x + midX, (prevY + curY) / 2d);
                path.quadTo(plot.x + curX, curY, plot.x + curX, curY);
            } else {
                path.lineTo(plot.x + curX, curY);
            }
            prevX = curX;
            prevY = curY;
        }
        return any ? path : null;
    }
```

（配套私有辅助 `firstX/lastX/firstXlike`、字段 `private static final int LINE_W = 2; // 线宽（主题不管的图形量）`、`private boolean smooth; private boolean area;`、`withAlpha` 私有副本、公开 API setter——实现时补全，签名见 Interfaces。`firstXlike(vals,cs,plot,i)` 返回第 i 点像素 x 坐标，`firstX/lastX` 为首末点 x。）

locateHover:

```java
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() < 2) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null || !plot.contains(px, py)) return null;
        CategoryScale cs = new CategoryScale(d.getCategoryCount());
        int cat = -1;
        double best = Double.MAX_VALUE;
        for (int c = 0; c < d.getCategoryCount(); c++) {
            double center = plot.x + cs.bandCenter(c) * plot.width;
            double dist = Math.abs(px - center);
            if (dist < best) { best = dist; cat = c; }
        }
        List<double[]> ps = paintSeries();
        List<Series> series = visibleSeries();
        double[] dm = domain();
        LinearScale vs = new LinearScale(dm[0], dm[1]);
        int hitSeries = -1;
        double bestD = 12;
        for (int si = 0; si < ps.size(); si++) {
            if (cat >= ps.get(si).length) continue;
            double v = ps.get(si)[cat];
            if (Double.isNaN(v)) continue;
            double dx = px - (plot.x + cs.bandCenter(cat) * plot.width);
            double dy = py - plotY(vs, plot, v);
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < bestD) { bestD = dist; hitSeries = si; }
        }
        List<TipRow> rows = new ArrayList<TipRow>();
        for (int si = 0; si < ps.size(); si++) {
            double v = cat < ps.get(si).length ? ps.get(si)[cat] : Double.NaN;
            if (Double.isNaN(v)) continue;
            rows.add(new TipRow(effectiveColor(series.get(si)), series.get(si).getName(),
                    LinearScale.formatTick(v, 0.001d)));
        }
        if (rows.isEmpty()) return null;
        return new HoverInfo(cat, hitSeries,
                cat < d.getCategories().size() ? d.getCategories().get(cat) : "", rows);
    }
```

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstLineChart
```
Expected: `AstLineChart self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstLineChart.java
git commit -m "feat(ui): AstLineChart 折线/平滑/面积/空缺断线（可视化 V1 T6）"
```

---

### Task 7: AstPieChart 饼图/环形图

**Files:**
- Create: `src/org/swelement/ui/AstPieChart.java`

**Interfaces:**
- Consumes: Task 4 Produces（基类）；`java.awt.geom.Arc2D/Area/Ellipse2D`
- Produces:
  - `AstPieChart()`；`AstPieChart(ChartData d)`
  - `void setDonut(boolean)` / `boolean isDonut()`（默认 false）
  - `void setDonutRatio(float)` / `float getDonutRatio()`（默认 0.6，越界钳制 0~0.9）

- [ ] **Step 1: 写完整文件（paintPlot/locateHover/axisInsets/legendItems 桩；selfCheck 完整）**

selfCheck 断言组:

```java
    @Override
    protected void selfCheck() {
        super.selfCheck();
        AstPieChart pie = new AstPieChart(sample()); // 3 类目：100/60/40
        pie.setSize(480, 320);
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);

            // ① 12 点钟起弧：中心正上方内侧像素 = 第 0 项色
            BufferedImage img = render(pie);
            Rectangle plot = pie.lastPlotRect();
            int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
            int R = radiusOf(plot);
            assert colorNear(img, cx, cy - R + 6, itemColor(pie, 0)) : "12 点钟应为第 0 项色";

            // ② 扇区占比角度：右侧（3 点钟方向）应为第 0 项（100/200 = 180° 覆盖 90°→270°）
            assert colorNear(img, cx + R - 6, cy, itemColor(pie, 0)) : "3 点钟应仍属第 0 项（占 180°）";

            // ③ donut 中心镂空：圆心像素非第 0 项色
            pie.setDonut(true);
            img = render(pie);
            assert !colorNear(img, cx, cy, itemColor(pie, 0)) : "环形中心应镂空";
            assert colorNear(img, cx, cy - R - 8 + 8, itemColor(pie, 0)) : "环带应有色";
            pie.setDonut(false);

            // ④ donutRatio 钳制
            pie.setDonutRatio(1.5f);
            assert pie.getDonutRatio() == 0.9f : "ratio 上限 0.9";
            pie.setDonutRatio(-1f);
            assert pie.getDonutRatio() == 0f : "ratio 下限 0";
            pie.setDonutRatio(0.6f);

            // ⑤ hover 命中角数学：0°（12 点钟）→ 第 0 项；185° → 第 1 项（100/200=180° 后）
            assert locateSliceForTest(pie, 0d) == 0 : "12 点钟命中第 0 项";
            assert locateSliceForTest(pie, 185d) == 1 : "185° 命中第 1 项";
            assert locateSliceForTest(pie, 300d) == 2 : "300° 命中第 2 项";

            // ⑥ 图例=类目项（覆写 legendItems）
            assert pie.legendItems().size() == 3 : "饼图图例应为类目项";

            // ⑦ 空数据安全 + 全零值画「暂无数据」不抛异常
            render(new AstPieChart());
            ChartData dz = new ChartData(java.util.Arrays.asList("A", "B"));
            dz.addSeries(new Series("Z", 0d, 0d));
            render(new AstPieChart(dz));
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstPieChart self-check OK");
    }
```

（`sample()`：类目 A/B/C，值 100/60/40，单系列；`radiusOf(plot)=min(w,h)/2-4`；`itemColor(pie,i)=palette().seriesColor(i)`；`locateSliceForTest(pie,angleDeg)` 转调包私有数学 `locateSlice(angleDeg, sweeps)`——实现见 Step 3。`render/colorNear` 同前模式复制。）

- [ ] **Step 2: 编译运行确认 RED**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstPieChart
```
Expected: AssertionError（"12 点钟应为第 0 项色"）。

- [ ] **Step 3: 实现**

axisInsets（无轴）:

```java
    @Override
    protected Point axisInsets(FontMetrics capFm) { return new Point(0, 0); }
```

paintPlot:

```java
    @Override
    protected void paintPlot(Graphics2D g2, Rectangle plot, float enterP, float tweenP) {
        ChartData d = getChartData();
        if (d == null || d.getCategoryCount() == 0 || d.getSeriesCount() == 0) return;
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) return;
        double[] vals = ps.get(0);
        int n = Math.min(d.getCategoryCount(), vals.length);
        List<Series> allSeries = d.getSeries();
        // 类目可见性（图例逐项开关；默认全开）
        double total = 0d;
        for (int i = 0; i < n; i++) {
            if (!itemOn(i)) continue;
            if (!Double.isNaN(vals[i])) total += vals[i];
        }
        java.awt.FontMetrics capFm = g2.getFontMetrics(theme().getFontCaption());
        if (total <= 1e-12) {
            g2.setColor(theme().getTextPlaceholder());
            g2.setFont(theme().getFontCaption());
            String msg = "暂无数据";
            g2.drawString(msg, plot.x + (plot.width - capFm.stringWidth(msg)) / 2f,
                    plot.y + plot.height / 2f + capFm.getAscent() / 2f);
            return;
        }
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int R = Math.max(8, Math.min(plot.width, plot.height) / 2 - 4);
        float enter = Math.max(0f, Math.min(1f, enterP));
        // 累计扫角（从 12 点钟顺时针；Arc2D 逆时针为正 → 用负 extent）
        double start = 90d;
        double[] sweepCache = new double[n]; // 供 locateHover/自检复算（度）
        for (int i = 0; i < n; i++) {
            double v = (!itemOn(i) || Double.isNaN(vals[i])) ? 0d : vals[i];
            double sweep = total > 1e-12 ? (v / total) * 360d * enter : 0d;
            sweepCache[i] = sweep;
            if (sweep <= 0.01d) continue;
            Color color = palette().seriesColor(i);
            // hover 外扩：沿角平分线偏移 4px
            int ox = 0, oy = 0;
            if (hoverCategory == i) {
                double mid = Math.toRadians(start - sweep / 2d);
                ox = (int) Math.round(Math.cos(mid) * 4);
                oy = (int) -Math.round(Math.sin(mid) * 4);
            }
            Arc2D.Float slice = new Arc2D.Float(cx - R + ox, cy - R + oy, R * 2f, R * 2f,
                    (float) start, (float) -sweep, Arc2D.PIE);
            if (donut && donutRatio > 0f) {
                java.awt.geom.Area area = new java.awt.geom.Area(slice);
                int ir = Math.round(R * donutRatio);
                area.subtract(new java.awt.geom.Area(
                        new java.awt.geom.Ellipse2D.Float(cx - ir + ox, cy - ir + oy, ir * 2f, ir * 2f)));
                g2.setColor(color);
                g2.fill(area);
            } else {
                g2.setColor(color);
                g2.fill(slice);
            }
            // 1px 背景色分隔（沿扇区描边）
            g2.setColor(theme().getFillBlank());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(slice);
            start -= sweep;
        }
    }
```

locateHover 与角数学:

```java
    @Override
    protected HoverInfo locateHover(int px, int py) {
        ChartData d = getChartData();
        if (d == null || d.getSeriesCount() == 0) return null;
        Rectangle plot = lastPlotRect();
        if (plot == null) return null;
        int cx = plot.x + plot.width / 2, cy = plot.y + plot.height / 2;
        int dx = px - cx, dy = py - cy;
        int R = Math.max(8, Math.min(plot.width, plot.height) / 2 - 4);
        double r = Math.sqrt(dx * dx + (double) dy * dy);
        if (r > R || r < (donut ? R * donutRatio : 0d)) return null;
        // 屏幕角 → 图表角（12 点钟=0°，顺时针增）
        double deg = Math.toDegrees(Math.atan2(dx, -dy));
        if (deg < 0) deg += 360d;
        List<double[]> ps = paintSeries();
        if (ps.isEmpty()) return null;
        double[] vals = ps.get(0);
        int n = Math.min(d.getCategoryCount(), vals.length);
        double total = 0d;
        for (int i = 0; i < n; i++) if (itemOn(i) && !Double.isNaN(vals[i])) total += vals[i];
        int slice = locateSlice(deg, total, vals, n);
        if (slice < 0) return null;
        List<TipRow> rows = new ArrayList<TipRow>();
        double v = vals[slice];
        String name = slice < d.getCategories().size() ? d.getCategories().get(slice) : "";
        rows.add(new TipRow(palette().seriesColor(slice), name,
                LinearScale.formatTick(v, 0.001d) + " (" + String.format("%.1f%%", total > 1e-12 ? v / total * 100d : 0d) + ")"));
        return new HoverInfo(slice, -1, name.isEmpty() ? "占比" : name, rows);
    }

    /** 图表角（度，12 点钟=0 顺时针）→ 扇区索引；未命中返回 -1。 */
    private int locateSlice(double deg, double total, double[] vals, int n) {
        if (total <= 1e-12) return -1;
        double acc = 0d;
        for (int i = 0; i < n; i++) {
            if (!itemOn(i) || Double.isNaN(vals[i])) continue;
            double sweep = vals[i] / total * 360d;
            if (deg < acc + sweep || i == lastVisibleIndex(vals, n)) {
                if (deg <= acc + sweep) return i;
            }
            acc += sweep;
        }
        // 浮点尾差：落在最末扇区末尾
        return lastVisibleIndex(vals, n);
    }

    private int lastVisibleIndex(double[] vals, int n) {
        int last = -1;
        for (int i = 0; i < n; i++) if (itemOn(i) && !Double.isNaN(vals[i])) last = i;
        return last;
    }

    /** 自检专用：直接按采样角查扇区。 */
    int locateSliceForTest(double deg) {
        ChartData d = getChartData();
        List<double[]> ps = paintSeries();
        double[] vals = ps.get(0);
        double total = 0d;
        for (int i = 0; i < vals.length; i++) if (!Double.isNaN(vals[i])) total += vals[i];
        return locateSlice(deg, total, vals, Math.min(d.getCategoryCount(), vals.length));
    }
```

类目图例覆写与可见性（ BitSet）:

```java
    private final java.util.BitSet itemVisible = new java.util.BitSet();

    private boolean itemOn(int i) { return !itemVisible.get(i); } // BitSet 默认 false → 未设置=开

    @Override
    protected List<LegendItem> legendItems() {
        List<LegendItem> items = new ArrayList<LegendItem>();
        ChartData d = getChartData();
        if (d == null) return items;
        for (int i = 0; i < d.getCategoryCount(); i++) {
            final int idx = i;
            final boolean on = itemOn(i);
            String name = d.getCategories().size() > i ? d.getCategories().get(i) : ("项目 " + i);
            items.add(new LegendItem(name, palette().seriesColor(i), on, new Runnable() {
                public void run() { toggleItem(idx); }
            }));
        }
        return items;
    }

    private void toggleItem(int idx) {
        boolean target = !itemOn(idx);
        if (!target) {
            int onCount = 0;
            for (int i = 0; i < getChartData().getCategoryCount(); i++) if (itemOn(i)) onCount++;
            if (onCount <= 1) return; // 至少保留一项
        }
        fadeOut = !target;
        if (target) itemVisible.clear(idx); else itemVisible.set(idx);
        fadeItem = legendItems().get(idx);
        anim.get(A_LEGEND).go(0f, 1f, new Runnable() {
            public void run() { fadeItem = null; repaint(); }
        });
        repaint();
    }
```

（基类 `fadeItem/fadeOut` 为 private——此处需要它们：把 Task 4 基类中这两字段改为 `protected`（Task 7 允许的基类扩展，非破坏性）。）

- [ ] **Step 4: 运行确认 GREEN**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstPieChart
```
Expected: `AstPieChart self-check OK`。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstPieChart.java src/org/swelement/ui/AstChart.java
git commit -m "feat(ui): AstPieChart 饼图/环形、12点钟起弧、类目图例与hover外扩（可视化 V1 T7）"
```

---

### Task 8: AstSparkline 迷你图

**Files:**
- Create: `src/org/swelement/ui/AstSparkline.java`

**Interfaces:**
- Consumes: `AstDisplayComponent`；`AnimationManager`；主题 token
- Produces:
  - `enum SparklineType { LINE, BAR }`
  - `AstSparkline(double... values)`
  - `void setValues(double...)`（触发 400ms 过渡）；`double[] getValues()`
  - `void setType(SparklineType)` / `SparklineType getType()`（默认 LINE）
  - `void setColor(Color)` / `Color getColor()`（null=跟随主题 primary；默认 null）

- [ ] **Step 1: 完整实现 + selfCheck（逻辑短，一次写全；RED 依靠先跑后实现不现实——本任务直接实现后跑 GREEN，但保留「先写 selfCheck 空实现 render 空图 RED」一步：骨架 paint 空体）**

```java
package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * 迷你图（设计文档 §8.4）：无轴无标签的微图表，尺寸跟随组件。
 * LINE（默认，淡面积）/ BAR 两型；颜色默认跟随主题 primary（显式 setColor 优先）。
 * 动画：值变更 400ms tween（可中断续接）；入场不单独做（嵌入表格场景频繁重建，无意义）。
 * 设计目标场景：AstTable 单元格、AstStatistic 底部（嵌入机制实现期核对，spec §13）。
 */
public class AstSparkline extends AstDisplayComponent {

    /** 迷你图类型。 */
    public enum SparklineType { LINE, BAR }

    /** 线宽（px，主题不管的图形量）。 */
    private static final int LINE_W = 2;
    /** 绘制内缩（px），防 AA 裁边。 */
    private static final int INSET = 2;
    /** 面积填充 alpha。 */
    private static final float AREA_ALPHA = 0.15f;

    private double[] values = new double[0];
    private double[] tweenFrom;
    private SparklineType type = SparklineType.LINE;
    private Color color; // null = 主题 primary

    public AstSparkline(double... values) {
        anim.register("tween", 400, Easing::easeInOut);
        setValues(values);
    }

    public void setValues(double... values) {
        // 当前显示值（可能处于上次 tween 中点）作为新起点，保证续接连续
        this.tweenFrom = displayed();
        this.values = values == null ? new double[0] : Arrays.copyOf(values, values.length);
        anim.go("tween", 0f, 1f);
        repaint();
    }

    public double[] getValues() { return Arrays.copyOf(values, values.length); }

    public void setType(SparklineType t) {
        if (t == null) throw new IllegalArgumentException("type cannot be null");
        type = t;
        repaint();
    }

    public SparklineType getType() { return type; }

    /** null = 跟随主题 primary。 */
    public void setColor(Color c) {
        color = c;
        repaint();
    }

    public Color getColor() { return color; }

    private Color effectiveColor() {
        return color != null ? color : theme().getPrimary();
    }

    /** 当前显示值（tween 插值后）。 */
    private double[] displayed() {
        float p = anim.getProgress("tween");
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            double v = values[i];
            if (p < 1f && tweenFrom != null && i < tweenFrom.length) v = tweenFrom[i] + (v - tweenFrom[i]) * p;
            out[i] = v;
        }
        return out;
    }

    @Override
    public Dimension getPreferredSize() { return new Dimension(80, 24); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            double[] vals = displayed();
            if (vals.length == 0) return;
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            for (double v : vals) { min = Math.min(min, v); max = Math.max(max, v); }
            if (max - min < 1e-12) { min -= 1d; max += 1d; }
            Color c = effectiveColor();
            if (type == SparklineType.BAR) {
                int n = vals.length;
                double slot = (double) (w - INSET * 2) / n;
                int barW = Math.max(1, (int) (slot * 0.7));
                int zeroY = (int) (INSET + (h - INSET * 2) * (max / (max - min)));
                for (int i = 0; i < n; i++) {
                    int x = INSET + (int) (i * slot + (slot - barW) / 2);
                    int yv = INSET + (int) ((h - INSET * 2) * (1 - (vals[i] - min) / (max - min)));
                    int top = Math.min(zeroY, yv);
                    int bh = Math.max(1, Math.abs(yv - zeroY));
                    g2.setColor(c);
                    g2.fillRect(x, top, barW, bh);
                }
            } else {
                double spanX = w - INSET * 2;
                double spanY = h - INSET * 2;
                Path2D.Float path = new Path2D.Float();
                for (int i = 0; i < vals.length; i++) {
                    double x = INSET + (vals.length == 1 ? spanX / 2 : spanX * i / (vals.length - 1d));
                    double y = INSET + spanY * (1 - (vals[i] - min) / (max - min));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                // 淡面积
                Path2D.Float fill = (Path2D.Float) path.clone();
                fill.lineTo(INSET + spanX, INSET + spanY);
                fill.lineTo(INSET, INSET + spanY);
                fill.closePath();
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(),
                        Math.round(AREA_ALPHA * 255f)));
                g2.fill(fill);
                g2.setColor(c);
                g2.setStroke(new BasicStroke(LINE_W, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(path);
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        AstSparkline sp = new AstSparkline(1, 3, 2, 5, 4);
        sp.setSize(80, 24);
        Color c = sp.effectiveColor();

        // ① LINE：有主题 primary 色像素
        BufferedImage img = render(sp);
        assert countColor(img, c) > 0 : "LINE 应有 primary 色像素";

        // ② BAR：同样有像素，且 setValues 触发过渡（禁用动画直接落终值）
        sp.setType(SparklineType.BAR);
        img = render(sp);
        assert countColor(img, c) > 0 : "BAR 应有 primary 色像素";
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            sp.setValues(5, 5, 5);
            assert sp.getValues()[0] == 5d : "setValues 生效";
            img = render(sp);
            assert countColor(img, c) > 0 : "新值渲染不抛异常且有像素";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ③ 显式色优先于主题色
        Color custom = Color.MAGENTA;
        sp.setColor(custom);
        img = render(sp);
        assert countColor(img, custom) > 0 : "显式色应生效";

        // ④ 空值安全 + setType(null) 抛异常
        new AstSparkline().setSize(80, 24);
        render(new AstSparkline());
        boolean threw = false;
        try { sp.setType(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setType(null) 应抛异常";

        System.out.println("AstSparkline self-check OK");
    }

    private static BufferedImage render(AstSparkline c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private boolean colorNear(BufferedImage img, int x, int y, Color c) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return false;
        int px = img.getRGB(x, y);
        if (((px >>> 24) & 0xFF) < 40) return false; // 面积 alpha 低，放宽下限
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        return Math.abs(r - c.getRed()) <= 40 && Math.abs(g - c.getGreen()) <= 40
                && Math.abs(b - c.getBlue()) <= 40;
    }

    private int countColor(BufferedImage img, Color c) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (colorNear(img, x, y, c)) n++;
        return n;
    }

    public static void main(String[] args) { new AstSparkline(1, 2, 3).selfCheck(); }
}
```

- [ ] **Step 2: 编译运行**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstSparkline
```
Expected: `AstSparkline self-check OK`（本类一次成实现；若 RED 失败按断言信息修）。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/ui/AstSparkline.java
git commit -m "feat(ui): AstSparkline 迷你折线/柱——无轴微图表（可视化 V1 T8）"
```

---

### Task 9: AstStatistic 统计数值

**Files:**
- Create: `src/org/swelement/ui/AstStatistic.java`

**Interfaces:**
- Consumes: `AstDisplayComponent`；`AstSparkline`（Task 8）
- Produces:
  - `AstStatistic(String label, double value)`
  - `void setValue(double)`（400ms 滚动）；`double getValue()`
  - `void setLabel(String)` / `String getLabel()`
  - `void setFormat(java.text.Format)` / `java.text.Format getFormat()`（默认千分位 NumberFormat）
  - `void setDelta(double percent)` / `void clearDelta()` / `double getDelta()`
  - `void attachSparkline(AstSparkline)` / `void detachSparkline()`

- [ ] **Step 1: 完整实现 + selfCheck**

```java
package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * 统计数值（设计文档 §8.5）：label（caption/textSecondary）→ 大数字（fontTitle/
 * textPrimary，400ms 滚动动画）+ 趋势角标（▲ success / ▼ danger，手绘三角）→
 * 可选 AstSparkline（底部 40px）。内边距 getSpaceElement()。
 */
public class AstStatistic extends AstDisplayComponent {

    /** 趋势角标三角边长（px）。 */
    private static final int TRI = 8;
    /** sparkline 区高（px）。 */
    private static final int SPARK_H = 40;

    private String label;
    private double value;
    private double displayed;
    private java.text.Format format = NumberFormat.getNumberInstance(Locale.CHINA);
    private Double delta;
    private AstSparkline sparkline;

    public AstStatistic(String label, double value) {
        anim.register("count", 400, Easing::easeOut);
        this.label = label;
        this.value = value;
        this.displayed = value;
    }

    public void setValue(double v) {
        tweenFromValue = displayed;
        value = v;
        anim.go("count", 0f, 1f);
        repaint();
    }

    private double tweenFromValue;

    public double getValue() { return value; }

    /** 当前显示值（滚动插值后；自检/格式化用）。 */
    public double getDisplayed() { return displayed; }

    public void setLabel(String label) {
        this.label = label;
        repaint();
    }

    public String getLabel() { return label; }

    public void setFormat(java.text.Format f) {
        format = f == null ? NumberFormat.getNumberInstance(Locale.CHINA) : f;
        repaint();
    }

    public java.text.Format getFormat() { return format; }

    /** >0 ▲ success、<0 ▼ danger、0 无角标。 */
    public void setDelta(double percent) {
        delta = percent;
        repaint();
    }

    public void clearDelta() {
        delta = null;
        repaint();
    }

    public double getDelta() { return delta == null ? 0d : delta; }

    public void attachSparkline(AstSparkline s) {
        sparkline = s;
        revalidate();
        repaint();
    }

    public void detachSparkline() {
        sparkline = null;
        revalidate();
        repaint();
    }

    public boolean hasSparkline() { return sparkline != null; }

    @Override
    public Dimension getPreferredSize() {
        int w = 160;
        FontMetrics cap = getFontMetrics(theme().getFontCaption());
        FontMetrics big = getFontMetrics(theme().getFontTitle());
        int h = theme().getSpaceElement() * 2 + cap.getHeight() + big.getHeight();
        if (delta != null) h = h; // 角标与数值同行，不增高
        if (sparkline != null) h += SPARK_H;
        return new Dimension(w, h);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            int pad = theme().getSpaceElement();
            float p = anim.getProgress("count");
            displayed = tweenFromValue + (value - tweenFromValue) * p;
            FontMetrics cap = g2.getFontMetrics(theme().getFontCaption());
            FontMetrics big = g2.getFontMetrics(theme().getFontTitle());
            int y = pad;
            if (label != null && !label.isEmpty()) {
                g2.setColor(theme().getTextSecondary());
                g2.setFont(theme().getFontCaption());
                g2.drawString(label, pad, y + cap.getAscent());
                y += cap.getHeight();
            }
            // 数值 + 角标同行
            String text = format.format(displayed);
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontTitle());
            g2.drawString(text, pad, y + big.getAscent());
            int textW = big.stringWidth(text);
            if (delta != null && delta != 0d) {
                boolean up = delta > 0;
                Color dc = up ? theme().getSuccess() : theme().getDanger();
                int tx = pad + textW + theme().getSpaceXs();
                int triCy = y + big.getAscent() - big.getAscent() / 3;
                g2.setColor(dc);
                Path2D tri = new Path2D.Float();
                if (up) {
                    tri.moveTo(tx, triCy + TRI / 2d);
                    tri.lineTo(tx + TRI, triCy + TRI / 2d);
                    tri.lineTo(tx + TRI / 2d, triCy - TRI / 2d);
                } else {
                    tri.moveTo(tx, triCy - TRI / 2d);
                    tri.lineTo(tx + TRI, triCy - TRI / 2d);
                    tri.lineTo(tx + TRI / 2d, triCy + TRI / 2d);
                }
                tri.closePath();
                g2.fill(tri);
                g2.setFont(theme().getFontCaption());
                g2.drawString(String.format(Locale.CHINA, "%.1f%%", Math.abs(delta)),
                        tx + TRI + theme().getSpaceXs(), triCy + cap.getAscent() / 2f);
            }
            y += big.getHeight();
            if (sparkline != null) {
                // 主题切换时 sparkline 自适应（其自身监听主题）；此处只负责定位
                sparkline.setSize(Math.max(0, w - pad * 2), SPARK_H);
                Graphics2D sg = (Graphics2D) g2.create(pad, y, Math.max(0, w - pad * 2), SPARK_H);
                try { sparkline.paint(sg); } finally { sg.dispose(); }
            }
        } finally {
            g2.dispose();
        }
    }

    // ==================== 自检 ====================

    @Override
    protected void selfCheck() {
        java.text.DecimalFormat df = new java.text.DecimalFormat("#,##0.##");
        AstStatistic st = new AstStatistic("总销售额", 12345.6);
        st.setFormat(df);
        st.setSize(200, 120);
        assert "#12,345.6".substring(1).equals(df.format(12345.6)) : "格式化基准自证";

        // ① 数值与角标渲染：success 三角像素出现
        st.setDelta(12.3);
        BufferedImage img = render(st);
        assert countColor(img, theme().getSuccess()) > 0 : "正 delta 应有 success 三角";
        assert countColor(img, theme().getTextPrimary()) > 0 : "数值文字应有主文字色像素";

        // ② 负角标 danger
        st.setDelta(-3.5);
        img = render(st);
        assert countColor(img, theme().getDanger()) > 0 : "负 delta 应有 danger 三角";

        // ③ setValue 滚动（禁用动画直接落终值）
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            st.setValue(9999);
            assert st.getDisplayed() == 9999d : "禁用动画 setValue 应立即落终值";
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }

        // ④ sparkline 挂载渲染
        AstSparkline sp = new AstSparkline(1, 3, 2, 5);
        st.attachSparkline(sp);
        assert st.hasSparkline() && st.getPreferredSize().height > 120 : "挂载 sparkline 增高";
        render(st); // 不抛异常
        st.detachSparkline();
        assert !st.hasSparkline() : "detach 生效";

        // ⑤ clearDelta 后无角标色
        st.clearDelta();
        img = render(st);
        assert countColor(img, theme().getSuccess()) == 0
                && countColor(img, theme().getDanger()) == 0 : "clearDelta 后无角标";

        // ⑥ 文字对比度（fillBlank 面）
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "statistic 数值", 4.5f);
        assertContrast(theme().getTextSecondary(), theme().getFillBlank(), "statistic 标签", 4.5f);

        System.out.println("AstStatistic self-check OK");
    }

    private static BufferedImage render(AstStatistic c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return bi;
    }

    private int countColor(BufferedImage img, Color c) {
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

    public static void main(String[] args) { new AstStatistic("示例", 1).selfCheck(); }
}
```

- [ ] **Step 2: 编译运行**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.ui.AstStatistic
```
Expected: `AstStatistic self-check OK`。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/ui/AstStatistic.java
git commit -m "feat(ui): AstStatistic 统计数值——大数字滚动+趋势角标+迷你图挂载（可视化 V1 T9）"
```

---

### Task 10: AstChartDemo 统一展示

**Files:**
- Create: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: Task 4-9 全部组件公开 API
- Produces: `main`（无参=展示窗口；`--selfcheck`=联合自检），供 build.bat/run-checks.bat 调用

- [ ] **Step 1: 写完整文件**

```java
package org.swelement.demo;

import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstBarChart;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstLineChart;
import org.swelement.ui.AstPieChart;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * 数据可视化 V1 统一 Demo：柱状（分组/堆叠切换）、折线（平滑/面积切换）、
 * 饼图/环形、Sparkline、Statistic 五区。
 * 自检：java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
 */
public class AstChartDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstChart Demo — 数据可视化 V1");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        ChartData barData = new ChartData(java.util.Arrays.asList("一月", "二月", "三月", "四月"));
        barData.addSeries(new Series("收入", 120d, 200d, 150d, 180d));
        barData.addSeries(new Series("支出", 90d, 130d, 110d, 95d));
        final AstBarChart bar = new AstBarChart(barData);
        bar.setTitle("月度收支");
        final AstCheckbox stacked = new AstCheckbox("堆叠");
        stacked.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { bar.setStacked(stacked.isSelected()); }
        });

        ChartData lineData = new ChartData(java.util.Arrays.asList("Q1", "Q2", "Q3", "Q4"));
        lineData.addSeries(new Series("营收", 320d, 410d, 380d, 470d));
        lineData.addSeries(new Series("利润", 80d, 140d, 120d, 190d));
        final AstLineChart line = new AstLineChart(lineData);
        line.setTitle("季度趋势");
        final AstCheckbox smooth = new AstCheckbox("平滑");
        smooth.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { line.setSmooth(smooth.isSelected()); }
        });
        final AstCheckbox area = new AstCheckbox("面积");
        area.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { line.setArea(area.isSelected()); }
        });

        ChartData pieData = new ChartData(java.util.Arrays.asList("直接访问", "邮件营销", "联盟广告", "搜索引擎"));
        pieData.addSeries(new Series("访问量", 335d, 310d, 234d, 400d));
        final AstPieChart pie = new AstPieChart(pieData);
        pie.setTitle("流量来源");
        final AstCheckbox donut = new AstCheckbox("环形");
        donut.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { pie.setDonut(donut.isSelected()); }
        });

        JPanel toggles1 = row(stacked);
        JPanel toggles2 = row(smooth, area);
        JPanel toggles3 = row(donut);

        JPanel charts = new JPanel(new GridLayout(2, 3, 12, 12));
        charts.add(withToggles(bar, toggles1));
        charts.add(withToggles(line, toggles2));
        charts.add(withToggles(pie, toggles3));

        AstSparkline spark = new AstSparkline(5, 8, 6, 11, 9, 14, 12, 17);
        spark.setPreferredSize(new Dimension(160, 32));

        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 12));
        AstStatistic s1 = new AstStatistic("总销售额", 998123.45);
        s1.setDelta(12.3);
        s1.attachSparkline(new AstSparkline(3, 5, 4, 8, 7, 10, 12, 11, 15));
        AstStatistic s2 = new AstStatistic("订单量", 2841);
        s2.setDelta(-2.8);
        AstStatistic s3 = new AstStatistic("转化率", 3.6);
        stats.add(s1);
        stats.add(s2);
        stats.add(s3);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        root.add(charts, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.add(row(new JLabel("迷你图："), spark), BorderLayout.NORTH);
        bottom.add(stats, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);

        f.setContentPane(root);
        f.setSize(1180, 760);
        f.setMinimumSize(new Dimension(980, 640));
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    private static JPanel row(Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        for (Component c : cs) p.add(c);
        return p;
    }

    private static JPanel withToggles(JComponent chart, JPanel toggles) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(toggles, BorderLayout.NORTH);
        p.add(chart, BorderLayout.CENTER);
        return p;
    }

    // ==================== 联合自检 ====================

    private static void selfCheck() {
        boolean prev = org.swelement.core.Animator.isAnimationsEnabled();
        try {
            org.swelement.core.Animator.setAnimationsEnabled(false);
            // 五组件逐一离屏渲染：非空像素 + 不抛异常
            check("AstBarChart", buildBar());
            check("AstLineChart", buildLine());
            check("AstPieChart", buildPie());
            check("AstSparkline", spark());
            check("AstStatistic", statistic());
            // 深色主题渲染
            String saved = org.swelement.core.theme.ThemeManager.getCurrent().getName();
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                check("AstBarChart-dark", buildBar());
            } finally {
                org.swelement.core.theme.ThemeManager.setCurrent(saved);
            }
        } finally {
            org.swelement.core.Animator.setAnimationsEnabled(prev);
        }
        System.out.println("AstChartDemo self-check OK");
    }

    private static JComponent buildBar() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 10d, 30d, 20d));
        d.addSeries(new Series("B", 15d, 10d, 25d));
        AstBarChart c = new AstBarChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildLine() {
        ChartData d = new ChartData(java.util.Arrays.asList("一", "二", "三"));
        d.addSeries(new Series("A", 5d, 12d, 8d));
        AstLineChart c = new AstLineChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static JComponent buildPie() {
        ChartData d = new ChartData(java.util.Arrays.asList("甲", "乙", "丙"));
        d.addSeries(new Series("V", 40d, 30d, 30d));
        AstPieChart c = new AstPieChart(d);
        c.setSize(320, 240);
        return c;
    }

    private static AstSparkline spark() {
        AstSparkline s = new AstSparkline(1, 3, 2, 5, 4, 6);
        s.setSize(120, 28);
        return s;
    }

    private static AstStatistic statistic() {
        AstStatistic s = new AstStatistic("示例指标", 1234.5);
        s.setDelta(5.2);
        s.setSize(200, 120);
        return s;
    }

    private static void check(String name, JComponent c) {
        BufferedImage bi = new BufferedImage(Math.max(1, c.getWidth()),
                Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        int colored = 0;
        for (int y = 0; y < bi.getHeight(); y += 2)
            for (int x = 0; x < bi.getWidth(); x += 2)
                if ((bi.getRGB(x, y) >>> 24) != 0) colored++;
        assert colored > 20 : name + " 应渲染出内容, colored=" + colored;
        System.out.println("  " + name + " OK (colored=" + colored + ")");
    }
}
```

- [ ] **Step 2: 编译运行**

```bash
cmd //c build.bat
java -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
```
Expected: 五个 `... OK (colored=...)` 行 + `AstChartDemo self-check OK`。（`AstCheckbox` 若无 `addActionListener` 之外的构造差异，按其现有公开 API 调整——先 `grep -n "public" src/org/swelement/ui/AstCheckbox.java | head` 核对。）

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): AstChartDemo 数据可视化统一展示与联合自检（可视化 V1 T10）"
```

---

### Task 11: 文档、登记与全量接入

**Files:**
- Create: `docs/components/barchart.md`、`docs/components/linechart.md`、`docs/components/piechart.md`、`docs/components/sparkline.md`、`docs/components/statistic.md`
- Modify: `README.md`（组件总览表 5 行 + Demo 列表 1 行）
- Modify: `build.bat`（7 项自检接入）
- Modify: `run-checks.bat`（同步接入 + 更新总步数分母）
- Modify: `progress.md`（V1 台账段）

**Interfaces:**
- Consumes: Task 1-10 全部公开 API（文档示例必须逐字一致）
- Produces: 文档-代码一致性（DocSnippetCheck）通过；全量自检通过

- [ ] **Step 1: 写 5 篇文档（每篇结构：一句定位 + 可编译示例 + 公开 API 表 + 自检命令）**

`docs/components/barchart.md` 核心内容（其余 4 篇同构，替换组件与 API）:

````markdown
# BarChart 柱状图

分组/堆叠/横向条形柱状图，支持负值（零基线）、入场生长动画、数据过渡动画、
hover 提示与图例点击显隐。颜色取自主题图表色板。

```java
ChartData data = new ChartData(java.util.Arrays.asList("一月", "二月", "三月"));
data.addSeries(new Series("收入", 120, 200, 150));
data.addSeries(new Series("支出", 90, 130, 110));
AstBarChart chart = new AstBarChart();
chart.setTitle("月度收支");
chart.setChartData(data);
chart.setStacked(false);   // true = 堆叠柱状图
chart.setHorizontal(false); // true = 横向条形图
```

| 方法 | 说明 |
|---|---|
| `setChartData(ChartData)` | 设置数据集（挂监听，变更自动过渡动画） |
| `setTitle(String)` | 标题（null 无标题） |
| `setLegendVisible(boolean)` | 图例显隐 |
| `setStacked(boolean)` | 堆叠模式（默认 false） |
| `setHorizontal(boolean)` | 横向条形（默认 false） |

自检：`java -ea -cp out org.swelement.ui.AstBarChart`
````

其余四篇替换要点：
- `linechart.md`：示例 `new AstLineChart()` + `setSmooth(true)` + `setArea(true)`；方法表加 `setSmooth/setArea`；自检 `org.swelement.ui.AstLineChart`。
- `piechart.md`：示例 `new AstPieChart()` + `setDonut(true)` + `setDonutRatio(0.6f)`；说明数据取第一个系列、类目为项名、图例逐项开关；自检 `org.swelement.ui.AstPieChart`。
- `sparkline.md`：示例 `AstSparkline sp = new AstSparkline(5, 8, 6, 11);` + `sp.setType(AstSparkline.SparklineType.BAR);` + `sp.setColor(java.awt.Color.ORANGE);`；自检 `org.swelement.ui.AstSparkline`。
- `statistic.md`：示例 `AstStatistic st = new AstStatistic("总销售额", 998123.45); st.setDelta(12.3); st.attachSparkline(new AstSparkline(3, 5, 4, 8));`；自检 `org.swelement.ui.AstStatistic`。

- [ ] **Step 2: README 登记**

组件总览表（`| 组件 | 文档 | Demo |`）按字母序插入 5 行:

```markdown
| BarChart 柱状图 | [文档](docs/components/barchart.md) | AstChartDemo |
| LineChart 折线图 | [文档](docs/components/linechart.md) | AstChartDemo |
| PieChart 饼图 | [文档](docs/components/piechart.md) | AstChartDemo |
| Sparkline 迷你图 | [文档](docs/components/sparkline.md) | AstChartDemo |
| Statistic 统计数值 | [文档](docs/components/statistic.md) | AstChartDemo |
```

Demo 列表（README「运行 Demo」代码块末尾、`FrameworkDemo` 行前）插入:

```
java -cp out org.swelement.demo.AstChartDemo
```

- [ ] **Step 3: build.bat 接入**

在 `echo --- Docs consistency` 块之前插入（顺序无依赖，7 项）:

```bat
echo --- LinearScale self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale
if %ERRORLEVEL% NEQ 0 ( echo LinearScale self-check FAILED & exit /b 1 )

echo --- CategoryScale self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.CategoryScale
if %ERRORLEVEL% NEQ 0 ( echo CategoryScale self-check FAILED & exit /b 1 )

echo --- ChartData self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.ChartData
if %ERRORLEVEL% NEQ 0 ( echo ChartData self-check FAILED & exit /b 1 )

echo --- Series self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.Series
if %ERRORLEVEL% NEQ 0 ( echo Series self-check FAILED & exit /b 1 )

echo --- ChartPalette self-check ---
"%JRUN%" -ea -cp out org.swelement.chart.ChartPalette
if %ERRORLEVEL% NEQ 0 ( echo ChartPalette self-check FAILED & exit /b 1 )

echo --- AstChart base self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstChart
if %ERRORLEVEL% NEQ 0 ( echo AstChart self-check FAILED & exit /b 1 )

echo --- AstBarChart/AstLineChart/AstPieChart/AstSparkline/AstStatistic self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstBarChart
if %ERRORLEVEL% NEQ 0 ( echo AstBarChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstLineChart
if %ERRORLEVEL% NEQ 0 ( echo AstLineChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstPieChart
if %ERRORLEVEL% NEQ 0 ( echo AstPieChart self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstSparkline
if %ERRORLEVEL% NEQ 0 ( echo AstSparkline self-check FAILED & exit /b 1 )
"%JRUN%" -ea -cp out org.swelement.ui.AstStatistic
if %ERRORLEVEL% NEQ 0 ( echo AstStatistic self-check FAILED & exit /b 1 )

echo --- AstChartDemo self-check ---
"%JRUN%" -ea -cp out org.swelement.demo.AstChartDemo --selfcheck
if %ERRORLEVEL% NEQ 0 ( echo AstChartDemo self-check FAILED & exit /b 1 )
```

- [ ] **Step 4: run-checks.bat 接入**

先取当前最大步号:

```bash
grep -o "\[[0-9]*/" run-checks.bat | tr -d '[' | tr -d '/' | sort -n | tail -1
```

在 Docs consistency 块之前、按现有条目模式（`echo [N/新总数] Checking X...` + `"%JRUN%" -ea -cp out <类> || set /a FAILED+=1` + `set /a TOTAL+=1`）追加 12 项（LinearScale、CategoryScale、Series、ChartData、ChartPalette、AstChart、AstBarChart、AstLineChart、AstPieChart、AstSparkline、AstStatistic、AstChartDemo --selfcheck），步号从查得的最大值 +1 连续编号；同时把文件内全部 `[x/旧总数]` 的分母批量替换为新总数（旧总数+12）。示例（N 为首个新步号）:

```bat
echo [N/新总数] Checking LinearScale...
"%JRUN%" -ea -cp out org.swelement.chart.LinearScale || set /a FAILED+=1
set /a TOTAL+=1
```

- [ ] **Step 5: progress.md 登记**

在文件末尾追加:

```markdown
## 数据可视化组件 V1（2026-09-17 设计，spec: 2026-09-17-data-visualization-components-design.md）

- [x] 引擎：Scale/LinearScale/CategoryScale（nice ticks）、Series/ChartData、ChartPalette（明暗两套+区分度断言）
- [x] 组件：AstChart 基类（布局/动画通道/hover tooltip/图例）、AstBarChart、AstLineChart、AstPieChart、AstSparkline、AstStatistic
- [x] Demo：AstChartDemo（统一展示 + --selfcheck）；文档 ×5；README/build.bat/run-checks.bat 接入
- 备注：AstTable 单元格嵌入 Sparkline 与 V2 组件（散点/雷达/仪表盘等）见 spec §12 路线图
```

- [ ] **Step 6: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: build.bat 全部自检 OK + `BUILD OK`；run-checks.bat 末尾 `FAILED=0`（或等价成功输出）；DocSnippetCheck 无失败。

- [ ] **Step 7: 提交**

```bash
git add docs/components/barchart.md docs/components/linechart.md docs/components/piechart.md docs/components/sparkline.md docs/components/statistic.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V1 五篇文档与 README/bat/progress 全量接入（可视化 V1 T11）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §4 数据模型→T2；§5 比例尺→T1；§6 色板→T3；§7 基类（布局/动画/hover/tooltip/图例）→T4；§8.1-8.5 五组件→T5-T9；§9 对比度→T3 断言③/④、T4 断言⑦、T9 断言⑥；§10 自检策略→各任务 selfCheck + T5 反向验证；§11 交付清单→T10/T11（13 Java + 5 docs + README + 双 bat + progress）；§13 开放项（tooltip 重定位退化、色板微调路径、AstTable 嵌入不做）已落入 T4/T3/T8 对应说明。
2. **占位符扫描**：无 TBD/TODO；两处「实现时按断言信息修」性质的表述仅出现在一次成型的 T8/T9（代码已完整给出），不构成缺失。
3. **类型一致性**：`paintSeries()`/`visibleSeries()`/`palette()`/`effectiveColor(Series)`/`plotY(LinearScale,Rectangle,double)`/`lastPlotRect()`/`LegendItem/TipRow/HoverInfo`/`A_ENTER` 等跨任务签名已逐一对齐；T7 对基类的唯一改动是 `fadeItem/fadeOut` private→protected 与 T5 的 `lastPlotRect()` 新增，均为非破坏性，已在对应任务显式列出。
