# P1-D① 图表参考线 API 实施计划（AstChart + 三个值轴子类）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为 AstLineChart / AstScatterChart / AstBarChart 提供横向参考线 API（数据坐标、域并入、标签、入场淡入），作为 SPC 控制图（P1-D③）的直用前置。

**Architecture:** 基类持有 `List<ReferenceLine>` 与两个受保护钩子——`foldReferenceDomain(dm)`（值域并入，子类在数据扫描后、padding 前调用）与 `paintReferenceLines(g2, plot, ys, enterP)`（网格后、系列前的家具层绘制）；三个子类各两行接线。缩放窗口不耦合（全量域，与"y 轴不随窗口跳动"一致）。

**Tech Stack:** Java 8 Swing / Graphics2D；复用基类 `plotY`、`withAlpha`、`theme()` token；自检走 `java -ea` selfCheck 体系（离屏渲染 + 像素判定）。

**Spec:** `docs/superpowers/specs/2026-09-23-chart-reference-lines-design.md`（本计划与其同分支交付；设计文档 §1-8 即本计划的裁权来源）

## Global Constraints

- 零第三方依赖，JDK 8 语法；`Double.isFinite` 为 java.lang（1.8）可用。
- 对齐 V5 数值契约：参考线 value 非 finite 抛 `IllegalArgumentException("value must be finite")`。
- 禁止硬编码颜色：默认线色走 `theme().getDanger()`，标签文字走 `theme().getTextSecondary()`；调用方自定线色不做断言（与系列色同口径）。
- 对比度：默认线色（非文本图形）在 light/dark 两主题下 ≥3:1，用项目现有非文本断言入口（先读
  `ElementTheme` / `core/SelfCheckBase` 确认 3.0 比例的签名；若只有 4.5 默认版则用其完整重载显式传 3.0）。
- 间距只用 token（`getSpaceXs()` 等），描边常量命名对齐文件既有风格（`REF_DASH_STROKE`/`REF_SOLID_STROKE`）。
- 全部改动限于 4 个 Java 文件 + 3 个文档 + CHANGELOG；**无需改 build.bat**（无新文件）。
- 行号锚为 2026-09-23 快照（main@ed099ce），执行以内容锚为准。
- 每任务一提交；门禁：任务内快速编译 + 提交前 `cmd //c build.bat`，收尾 `cmd //c run-checks.bat`。
- 快速循环命令（Git Bash，注意 `-encoding UTF-8` 与 JDK8 绝对路径）：
  `"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstLineChart.java && "/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.ui.AstChart`
  （改哪个子类就把哪个文件加进 javac 列表、跑哪个类的 main；子类自检会连带触发基类自检链）。

## File Structure

- Modify: `src/org/swelement/ui/AstChart.java` —— ReferenceLine 内部类、API、域并入、绘制钩子、基类 selfCheck 扩展
- Modify: `src/org/swelement/ui/AstLineChart.java` —— domain() 折入 + paintPlot 接线 + selfCheck
- Modify: `src/org/swelement/ui/AstScatterChart.java` —— domainForTest y 分支折入 + paintPlot 接线 + selfCheck
- Modify: `src/org/swelement/ui/AstBarChart.java` —— domain() 折入 + paintPlot 接线 + selfCheck
- Modify: `docs/components/linechart.md` / `scatterchart.md` / `barchart.md` —— "参考线"小节 + 可编译片段
- Modify: `CHANGELOG.md` —— [未发布] 条目

---

### Task 1: 基类——ReferenceLine / API / 域并入 / 绘制钩子 / selfCheck

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`

**Interfaces:**
- Consumes: 既有 `plotY(LinearScale, Rectangle, double)`、`private Color withAlpha(Color, float)`、`theme()`、字段区常量惯例。
- Produces（后续任务与 SPC P1-D③ 消费的精确契约）:
  - `public void addReferenceLine(double value)` / `(double, String label)` / `(double, String label, java.awt.Color color)` / `(double, String label, java.awt.Color color, boolean dashed)`
  - `public void clearReferenceLines()`
  - `public java.util.List<ReferenceLine> getReferenceLines()`（不可变）、`public int getReferenceLineCount()`
  - `public static final class ReferenceLine`，字段 `public final double value; public final String label; public final java.awt.Color color; public final boolean dashed`
  - `protected double[] foldReferenceDomain(double[] dm)`
  - `protected void paintReferenceLines(Graphics2D g2, Rectangle plot, LinearScale ys, float enterP)`

- [ ] **Step 1: 字段与常量（字段区，`brushListeners` 声明附近）**

```java
    /** 参考线列表（添加序即绘制序；P1-D① spec §2）。 */
    private final java.util.List<ReferenceLine> refLines = new java.util.ArrayList<ReferenceLine>();
    /** 参考线描边：1px 虚线（4/4）/实线；网格同级的家具层线宽。 */
    private static final Stroke REF_DASH_STROKE = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{4f, 4f}, 0f);
    private static final Stroke REF_SOLID_STROKE = new BasicStroke(1f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
```

（`Stroke`/`BasicStroke` 若未导入则补 `java.awt.*` 已覆盖；按文件现有 import 风格对齐。）

- [ ] **Step 2: ReferenceLine 内部类 + API（放在 `setAxisNames` 等 public API 区之后、`supportsZoom` 之前）**

```java
    // ==================== 参考线（P1-D①） ====================

    /** 参考线：横向数据坐标线（SPC 控制限、目标线、告警阈值）；value 必须有限。 */
    public static final class ReferenceLine {
        /** 线的 y 值（数据坐标，有限值）。 */
        public final double value;
        /** 右端标签（null = 不画标签）。 */
        public final String label;
        /** 线色（null = 跟随当前主题 danger 语义色）。 */
        public final Color color;
        /** 是否虚线（默认 true）。 */
        public final boolean dashed;

        /**
         * 构造参考线。
         *
         * @param value  y 值（数据坐标，必须有限）
         * @param label  右端标签（null = 不画）
         * @param color  线色（null = 主题 danger）
         * @param dashed 虚线（true）或实线（false）
         */
        public ReferenceLine(double value, String label, Color color, boolean dashed) {
            if (!Double.isFinite(value)) throw new IllegalArgumentException("value must be finite");
            this.value = value;
            this.label = label;
            this.color = color;
            this.dashed = dashed;
        }
    }

    /** 添加参考线：默认无标签、主题 danger 色、虚线。 */
    public void addReferenceLine(double value) {
        addRefLine(new ReferenceLine(value, null, null, true));
    }

    /** 添加带标签的参考线（默认主题 danger 色、虚线）。 */
    public void addReferenceLine(double value, String label) {
        addRefLine(new ReferenceLine(value, label, null, true));
    }

    /** 添加带标签与线色的参考线（默认虚线）。 */
    public void addReferenceLine(double value, String label, Color color) {
        addRefLine(new ReferenceLine(value, label, color, true));
    }

    /** 添加全参参考线。 */
    public void addReferenceLine(double value, String label, Color color, boolean dashed) {
        addRefLine(new ReferenceLine(value, label, color, dashed));
    }

    private void addRefLine(ReferenceLine r) {
        refLines.add(r);
        repaint();
    }

    /** 清空全部参考线。 */
    public void clearReferenceLines() {
        if (!refLines.isEmpty()) {
            refLines.clear();
            repaint();
        }
    }

    /** 参考线快照（不可变；顺序 = 添加序）。 */
    public java.util.List<ReferenceLine> getReferenceLines() {
        return java.util.Collections.unmodifiableList(refLines);
    }

    /** 参考线数量。 */
    public int getReferenceLineCount() {
        return refLines.size();
    }

    /**
     * 值域并入参考线值：子类 domain() 在数据扫描后、padding/退化处理前调用；
     * 把 [dm0,dm1] 扩到包含全部线值（spec §4——UCL 高于数据极值时图必须能看到线）。
     * 空列表原样返回。
     */
    protected double[] foldReferenceDomain(double[] dm) {
        if (refLines.isEmpty() || dm == null || dm.length < 2) return dm;
        double lo = dm[0], hi = dm[1];
        for (ReferenceLine r : refLines) lo = Math.min(lo, r.value);
        for (ReferenceLine r : refLines) hi = Math.max(hi, r.value);
        return new double[]{lo, hi};
    }

    /**
     * 绘制参考线（横向虚/实线 + 右端标签）：由值轴子类在网格之后、系列之前调用。
     * 线随入场进度淡入（0.15 下限，与散点整体淡入同口径）；标签用 textSecondary
     * （AA 由主题 token 保证），右对齐绘图区右缘、线上方 spaceXs 处（贴顶改画线下方）。
     *
     * @param g2     图形上下文
     * @param plot   绘图区
     * @param ys     值轴刻度（全量域——参考线不随缩放窗口跳动）
     * @param enterP 入场进度 [0,1]
     */
    protected void paintReferenceLines(Graphics2D g2, Rectangle plot, LinearScale ys, float enterP) {
        if (refLines.isEmpty()) return;
        float a = 0.15f + 0.85f * Math.max(0f, Math.min(1f, enterP));
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.clip(plot);
            FontMetrics fm = g.getFontMetrics(theme().getFontCaption());
            for (ReferenceLine r : refLines) {
                int y = plotY(ys, plot, r.value);
                if (y < plot.y || y > plot.y + plot.height) continue; // 域外防御（域应已折入）
                Color c = r.color != null ? r.color : theme().getDanger();
                g.setColor(withAlpha(c, a));
                g.setStroke(r.dashed ? REF_DASH_STROKE : REF_SOLID_STROKE);
                g.drawLine(plot.x, y, plot.x + plot.width, y);
                if (r.label != null) {
                    g.setColor(withAlpha(theme().getTextSecondary(), a));
                    int tw = fm.stringWidth(r.label);
                    boolean above = y - theme().getSpaceXs() - fm.getDescent() >= plot.y;
                    int ty = above ? y - theme().getSpaceXs() - fm.getDescent()
                            : y + fm.getAscent() + theme().getSpaceXs();
                    g.drawString(r.label, plot.x + plot.width - tw, ty);
                }
            }
        } finally {
            g.dispose();
        }
    }
```

类 javadoc（文件顶部 `AstChart` 说明段）追加一行：`* 参考线：addReferenceLine 系列（横向数据坐标线，值域自动并入；P1-D①）。`

- [ ] **Step 3: 基类 selfCheck 扩展（`System.out.println("AstChart self-check OK");` 之前插入）**

```java
        // 参考线 API（P1-D①）：校验 / 快照不可变 / 域并入数学
        AstChart rc = stub();
        assert rc.getReferenceLineCount() == 0 : "no ref lines initially";
        rc.addReferenceLine(1.2d, "UCL");
        rc.addReferenceLine(0.3d);
        assert rc.getReferenceLineCount() == 2 : "two ref lines";
        assert rc.getReferenceLines().get(0).value == 1.2d : "ref order = add order";
        assert rc.getReferenceLines().get(0).dashed : "default dashed";
        assert rc.getReferenceLines().get(1).label == null : "labelless overload";
        threw = false;
        try {
            rc.addReferenceLine(Double.NaN);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "NaN reference value must be rejected";
        threw = false;
        try {
            rc.addReferenceLine(Double.POSITIVE_INFINITY);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "infinite reference value must be rejected";
        threw = false;
        try {
            rc.getReferenceLines().add(new AstChart.ReferenceLine(0d, null, null, true));
        } catch (UnsupportedOperationException e) {
            threw = true;
        }
        assert threw : "reference lines view must be unmodifiable";
        double[] folded = rc.foldReferenceDomain(new double[]{0d, 1d});
        assert folded[0] <= 0.3d && folded[1] >= 1.2d
                : "domain must fold reference values, got [" + folded[0] + "," + folded[1] + "]";
        rc.clearReferenceLines();
        assert rc.getReferenceLineCount() == 0 : "clear ref lines";
        double[] id = rc.foldReferenceDomain(new double[]{2d, 3d});
        assert id[0] == 2d && id[1] == 3d : "empty fold is identity";
        // 默认线色（主题 danger 语义色，非文本图形）对图表表面 ≥3:1，明暗双主题
        // （断言入口用项目现有非文本对比度工具；先读 ElementTheme/SelfCheckBase 定签名）
        org.swelement.core.theme.Theme t = ThemeManager.getCurrent();
        ElementTheme.assertContrastNonText?(t.getDanger(), t.getFillBlank(), "refLine default on light");
        ElementTheme.assertContrastNonText?(t.getDanger(), t.getOverlaySurface(), "refLine default on dark");
```

⚠️ 末两行的断言方法名以现场为准：读 `ElementTheme` 与 `core/SelfCheckBase` 找 3.0 非文本比例的现有入口
（形如 `assertContrast(fg, bg, where, 3.0f)` 或专用方法），用真实签名替换；两主题背景 token 若与
`getFillBlank()/getOverlaySurface()` 惯例不符（看既有对比度断言用什么背景），跟随现场惯例。
若 dark 主题 danger 对暗表面 <3:1 断言失败：**不要改主题色**——停下报 BLOCKED，附两边色值与对比度数值。

- [ ] **Step 4: 快速循环验证基类**

Run: 上方"快速循环命令"（只编译 AstChart.java）
Expected: 编译通过 + `AstChart self-check OK`

- [ ] **Step 5: 全量门禁 + 提交**

Run: `cmd //c build.bat` → exit 0

```bash
git add src/org/swelement/ui/AstChart.java
git commit -m "feat(chart): AstChart 参考线 API——ReferenceLine/域并入/绘制钩子（P1-D①）"
```

---

### Task 2: AstLineChart 接入

**Files:**
- Modify: `src/org/swelement/ui/AstLineChart.java`

**Interfaces:**
- Consumes: Task 1 的 `foldReferenceDomain` / `paintReferenceLines` 签名。
- Produces: 折线图参考线行为（域含线值；线画在网格后、crosshair/系列前）。

- [ ] **Step 1: domain() 折入（精确锚）**

old_string：

```java
        if (dmin > dmax) return new double[]{0d, 1d}; // 无有效值
        if (dmax - dmin < 1e-12) {
```

new_string：

```java
        if (dmin > dmax) return new double[]{0d, 1d}; // 无有效值
        double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入值域（P1-D①）
        dmin = folded[0];
        dmax = folded[1];
        if (dmax - dmin < 1e-12) {
```

- [ ] **Step 2: paintPlot 接线（精确锚）**

old_string：

```java
        paintXGridLines(g2, plot, cs, from, to); // 纵向网格线（轴/网格不参与入场揭示）
```

new_string：

```java
        paintXGridLines(g2, plot, cs, from, to); // 纵向网格线（轴/网格不参与入场揭示）
        paintReferenceLines(g2, plot, vs, enterP); // 参考线（横向，网格后、系列前；随入场淡入）
```

（`enterP` 即 paintPlot 入参名，现场核对。）

- [ ] **Step 3: selfCheck 扩展（在 AstLineChart 现有 selfCheck 末尾、成功打印之前）**

用该文件自检里现成的样例 ChartData 变量（读现场确定变量名；无则按其现有构造样例的方式新建）：

```java
        // 参考线（P1-D①）：值域并入 + 绘制墨迹
        AstLineChart rchart = new AstLineChart();
        rchart.setChartData(<现场样例数据>);
        double dmaxBefore = rchart.domain()[1];
        rchart.addReferenceLine(dmaxBefore + 500d, "UCL");
        assert rchart.domain()[1] >= dmaxBefore + 500d
                : "line domain must fold reference value, got " + rchart.domain()[1];
        java.awt.image.BufferedImage rimg = render300(rchart);
        assert countColor(rimg, ThemeManager.getCurrent().getDanger(), 24) > 8
                : "reference line ink (danger) must be visible on line chart";
        rchart.clearReferenceLines();
        assert rchart.getReferenceLineCount() == 0 && rchart.domain()[1] == dmaxBefore
                : "clear restores domain";
```

辅助方法（若该文件 selfCheck 区无现成离屏渲染/取色助手则新增 private static；有则复用改名）：

```java
    /** 自检辅助：300×200 离屏渲染。 */
    private static java.awt.image.BufferedImage render300(AstLineChart c) {
        c.setSize(300, 200);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                300, 200, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = bi.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** 自检辅助：统计与 target 色各通道差 ≤ tol 的像素数。 */
    private static int countColor(java.awt.image.BufferedImage img, java.awt.Color target, int tol) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                if (Math.abs(((p >> 16) & 0xFF) - target.getRed()) <= tol
                        && Math.abs(((p >> 8) & 0xFF) - target.getGreen()) <= tol
                        && Math.abs((p & 0xFF) - target.getBlue()) <= tol) {
                    n++;
                }
            }
        }
        return n;
    }
```

（入场动画淡入：paint 时 enterP 可能 <1 使线 alpha=0.15——danger 色叠在白底后仍偏离白色 ≥ 阈值，
tol=24 通道差按 alpha 混合后约 ≥50，判定安全；若现场 selfCheck 有动画停驻惯例（如设 `swelement.animation=false` 或直接调 paint 前推满进度），跟随现场。）

- [ ] **Step 4: 快速循环 + 门禁 + 提交**

Run: 快速循环（javac 列表含 AstLineChart.java，跑 `org.swelement.ui.AstLineChart`）→ 全部断言过、打印该类 self-check OK
Run: `cmd //c build.bat` → exit 0

```bash
git add src/org/swelement/ui/AstLineChart.java
git commit -m "feat(chart): 折线图参考线接入——值域并入与绘制（P1-D①）"
```

---

### Task 3: AstScatterChart 接入

**Files:**
- Modify: `src/org/swelement/ui/AstScatterChart.java`

**Interfaces:**
- Consumes: 同 Task 2。

- [ ] **Step 1: domainForTest 折入（仅 y 域；精确锚）**

old_string：

```java
        if (dmin > dmax) return new double[]{0d, 1d};
        if (dmax - dmin < 1e-12) {
```

new_string：

```java
        if (dmin > dmax) return new double[]{0d, 1d};
        if (!isX) {
            double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入 y 域（P1-D①）
            dmin = folded[0];
            dmax = folded[1];
        }
        if (dmax - dmin < 1e-12) {
```

（x 域不折入；其后的 x-zoom 窗口段不受影响——y 域本就全量。）

- [ ] **Step 2: paintPlot 接线（精确锚）**

old_string：

```java
        paintXValueAxis(g2, plot, xs, xTicks); // 竖网格 + 底刻度 + 左轴线（本类）
```

new_string：

```java
        paintXValueAxis(g2, plot, xs, xTicks); // 竖网格 + 底刻度 + 左轴线（本类）
        paintReferenceLines(g2, plot, ys, enterP); // 参考线（横向，网格后、系列前；随入场淡入）
```

- [ ] **Step 3: selfCheck 扩展**

同 Task 2 Step 3 模式，域断言用 `rchart.domainForTest(false)[1]`（package-private，同类可调）；
渲染墨迹断言复用/新增同样的 render300/countColor 辅助（本文件自备）；数据用散点自检现有 XYSeries 样例。

- [ ] **Step 4: 快速循环 + 门禁 + 提交**

```bash
git add src/org/swelement/ui/AstScatterChart.java
git commit -m "feat(chart): 散点图参考线接入——y 域并入与绘制（P1-D①）"
```

---

### Task 4: AstBarChart 接入

**Files:**
- Modify: `src/org/swelement/ui/AstBarChart.java`

**Interfaces:**
- Consumes: 同 Task 2。

- [ ] **Step 1: domain() 折入（精确锚；零基线语义保留——dmin 初始 0d，负参考线可拉负域）**

old_string：

```java
        if (dmax - dmin < 1e-12) dmax = dmin + 1d;
        return new double[]{dmin, dmax};
```

new_string：

```java
        double[] folded = foldReferenceDomain(new double[]{dmin, dmax}); // 参考线并入值域（P1-D①）
        dmin = folded[0];
        dmax = folded[1];
        if (dmax - dmin < 1e-12) dmax = dmin + 1d;
        return new double[]{dmin, dmax};
```

- [ ] **Step 2: paintPlot 接线（定位指令）**

在本类 `paintPlot` 中网格绘制调用（`paintYAxis(...)` 或本类网格方法）之后、系列绘制循环之前插入：

```java
        paintReferenceLines(g2, plot, vs, enterP); // 参考线（横向，网格后、系列前）
```

（刻度/绘图区变量名以现场为准：bar 的值轴 LinearScale 与入场进度实参名读现场对齐。）

- [ ] **Step 3: selfCheck 扩展**

同 Task 2 模式（bar 的 domain() 为 private、同类可调）；渲染墨迹断言同构。

- [ ] **Step 4: 快速循环 + 门禁 + 提交**

```bash
git add src/org/swelement/ui/AstBarChart.java
git commit -m "feat(chart): 柱状图参考线接入——值域并入与绘制（P1-D①）"
```

---

### Task 5: 文档 / CHANGELOG / 全量门禁

**Files:**
- Modify: `docs/components/linechart.md` / `scatterchart.md` / `barchart.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 三个图表文档各加"参考线"小节**

先读各文档现有代码片段的上下文约定（DocSnippetCheck 会真实编译片段），跟随同构写法。内容要点：
linechart.md 给完整示例（`addReferenceLine(1.2, "UCL")` + `addReferenceLine(0.4, "LCL")`）；
scatterchart.md / barchart.md 各一段说明 + 一行式示例；三处注明：值自动并入 y 域、不随缩放窗口跳动、
标签文字用次级文字色、默认 danger 虚线。

- [ ] **Step 2: CHANGELOG**

先读 CHANGELOG.md 确认 [未发布] 小节与既有风格，在合适列表追加（跟随图标条目的分节惯例）：

```markdown
- 图表参考线 API（P1-D①）：AstLineChart/AstScatterChart/AstBarChart 新增 addReferenceLine/clearReferenceLines——横向数据坐标线（默认主题 danger 虚线 + 右端标签），值自动并入 y 域，不随缩放窗口跳动；SPC 控制图（P1-D③）前置。
```

- [ ] **Step 3: 全量门禁**

Run: `cmd //c run-checks.bat` → `FAILED=0`（含 DocSnippetCheck 对新片段的真实编译）

- [ ] **Step 4: 提交**

```bash
git add docs/components/linechart.md docs/components/scatterchart.md docs/components/barchart.md CHANGELOG.md
git commit -m "docs(chart): 参考线 API 文档三页与 CHANGELOG 条目（P1-D①）"
```

## 验收标准（整计划）

1. `addReferenceLine` 四重载 + clear/getter/计数按 spec §2 精确可用；NaN/±∞ 拒绝。
2. 三个值轴图表：参考线值并入 y 域（线值在数据极值外时仍可见）；线画在网格后、系列前；入场淡入；不随缩放窗口跳动。
3. 默认线色双主题 ≥3:1 非文本断言通过；标签文字 textSecondary。
4. `build.bat` 与 `run-checks.bat` 全绿（含三页文档片段真实编译）。
5. 每任务一提交，改动只触及计划列出的文件。
