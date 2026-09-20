# 数据可视化组件 V7 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ChartExportUtil 高分辨率 PNG 导出（静态工具类，全组件受益）+ Demo 导出菜单项 + V6 遗留文档级收口四件。

**Architecture:** 导出走 `c.paint(g)` + `g2.scale` + ImageIO（JDK 自带零依赖），落 framework/util（PaintingHelper 先例——组件渲染属 framework 层）；文档收口全部为注释/文档/说明级变更。

**Tech Stack:** JDK 8（`--release 8`）、零依赖（javax.imageio 为 JDK 自带）、内嵌 selfCheck（`java -ea`）。

**Spec:** `docs/superpowers/specs/2026-09-19-data-visualization-v7-design.md`（计划从 spec 论证，两份一起读）

## Global Constraints

- JDK 8：禁用 JDK 9+ API；零外部依赖（javax.imageio 为 JDK 自带）。
- 每类含 selfCheck 与 main；关键断言配反向验证。
- 提交格式：`feat(chart)|feat(ui)|feat(demo)|docs(chart)|fix(...): <内容>（可视化 V7 T<任务号>）`，每任务一个提交。
- 构建验证：`cmd //c build.bat`（BUILD OK）；自检 `java -ea -cp out <全限定类名>`；全量 `cmd //c run-checks.bat`（ALL … CHECKS PASSED）。
- 文档示例只写「可出现在方法体内的语句」+ 显式 import，API 与本计划代码逐字一致且可运行。
- 并发会话防护：开工前 `git branch --show-current` 核实；checkout 被切走即报 BLOCKED。

---

### Task 1: ChartExportUtil

**Files:**
- Create: `src/org/swelement/framework/util/ChartExportUtil.java`

**Interfaces:**
- Consumes: `ThemeManager.getCurrent().getFillBlank()`（默认背景）；`ImageIO`
- Produces:
  - `public static File writePNG(JComponent c, File out, int scale, Color background) throws IOException`
  - scale < 1 / c == null / out == null → IAE；background == null → 主题 fillBlank；返回 out
  - 图像尺寸 = 组件尺寸 × scale；EDT 约定（javadoc）
  - selfCheck（临时文件）：读回尺寸 = 原尺寸×scale、内容像素非空、背景色生效（角点=指定背景）、IAE 组；反向验证（scale 缩放丢失 → 尺寸断言真实 AssertionError → 还原）

- [ ] **Step 1: 写骨架（writePNG 桩 + 完整 selfCheck）→ RED → 实现 → GREEN**

selfCheck 关键断言:

```java
        // 以一个已知内容的小面板为被导对象（primary 色方块，探针可控）
        JPanel panel = new JPanel() {
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(0x409EFF));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        panel.setSize(40, 30);
        File tmp = File.createTempFile("chartexport", ".png");
        ChartExportUtil.writePNG(panel, tmp, 2, Color.WHITE);
        BufferedImage back = ImageIO.read(tmp);
        assert back.getWidth() == 80 && back.getHeight() == 60 : "尺寸 = 组件 × scale, got "
                + back.getWidth() + "x" + back.getHeight();
        assert back.getRGB(1, 1) == Color.WHITE.getRGB() : "背景色应生效（角点）";
        assert back.getRGB(20, 15) == new Color(0x409EFF).getRGB() : "内容像素应存在";
        tmp.delete();
        // null 背景 → fillBlank（非透明：alpha 255）
        File tmp2 = File.createTempFile("chartexport2", ".png");
        ChartExportUtil.writePNG(panel, tmp2, 1, null);
        BufferedImage b2 = ImageIO.read(tmp2);
        assert ((b2.getRGB(0, 0) >>> 24) & 0xFF) == 255 : "null 背景应为 fillBlank 不透明";
        tmp2.delete();
        // IAE 组
        boolean threw = false;
        try { ChartExportUtil.writePNG(panel, tmp, 0, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "scale < 1 应抛 IAE";
        threw = false;
        try { ChartExportUtil.writePNG(null, tmp, 1, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 组件应抛 IAE";
        threw = false;
        try { ChartExportUtil.writePNG(panel, null, 1, Color.WHITE); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 文件应抛 IAE";
```

实现核心:

```java
    public static File writePNG(JComponent c, File out, int scale, Color background) throws IOException {
        if (c == null || out == null) throw new IllegalArgumentException("component and file cannot be null");
        if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);
        Color bg = background != null ? background
                : org.swelement.core.theme.ThemeManager.getCurrent().getFillBlank();
        BufferedImage img = new BufferedImage(c.getWidth() * scale, c.getHeight() * scale,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            g2.scale(scale, scale);
            g2.setColor(bg);
            g2.fillRect(0, 0, c.getWidth(), c.getHeight());
            c.paint(g2);
        } finally {
            g2.dispose();
        }
        ImageIO.write(img, "png", out);
        return out;
    }
```

- [ ] **Step 2: 提交**

```bash
git add src/org/swelement/framework/util/ChartExportUtil.java
git commit -m "feat(chart): ChartExportUtil 高分辨率 PNG 导出（可视化 V7 T1）"
```

---

### Task 2: Demo 导出菜单项

**Files:**
- Modify: `src/org/swelement/demo/AstChartDemo.java`

**Interfaces:**
- Consumes: T1 ChartExportUtil；现有 JMenuBar/CardLayout 结构（当前页 key 需基类记录——Demo 内 `String currentPage` 随菜单切换更新）
- Produces: 菜单栏「导出当前页为 PNG…」JMenuItem（JFileChooser 默认文件名 = 当前页 key + ".png"；成功 JOptionPane 提示；取消静默）

- [ ] **Step 1: 实现（Demo 层演示，不进 selfCheck——文件对话框无法 headless）**

要点：`currentPage` 字段在菜单项 ActionListener 中更新（CardLayout.show 同处）；导出项置于菜单栏最右独立「导出」菜单；导出对象 = cards 面板（整页含开关行——ChartExportUtil 接受任一 JComponent）；IOException → JOptionPane 错误提示。

- [ ] **Step 2: 验证 + 提交**

```bash
cmd //c build.bat
```
Expected: BUILD OK（Demo 无 selfcheck 变更——32 checks 不变）。

```bash
git add src/org/swelement/demo/AstChartDemo.java
git commit -m "feat(demo): Demo 导出当前页 PNG 菜单项（可视化 V7 T2）"
```

---

### Task 3: 文档级收口 + 登记

**Files:**
- Modify: `docs/superpowers/specs/2026-09-19-data-visualization-v6-design.md`（头部修订记录 1 行 + 状态行「已实现」）
- Modify: `src/org/swelement/chart/QuantileColorScale.java`（javadoc 断点域说明）
- Modify: `docs/components/heatmap.md`（第二块补 3 行 import）
- Modify: `docs/framework/theme-system.md`（增补「图表色板覆写」节）
- Modify: `README.md`（导出说明 1 行）
- Modify: `build.bat` / `run-checks.bat`（ChartExportUtil 自检接入）
- Modify: `progress.md`（V7 段）

**Interfaces:**
- Consumes: T1/T2 交付

- [ ] **Step 1: 四件收口 + theme-system 新节**

V6 spec 头部（状态行上方）加:

```markdown
> 实现修订（V6 T3）：ChartPalette 实为 final class（非本稿 §5 所述接口），匿名包装不可行，
> 改为 ChartPalette.overlay 静态工厂逐槽合成——语义与本稿等价，已获裁定（见 progress.md）。
```

状态行「待实现计划」→「已实现」。

QuantileColorScale colorFor javadoc 补:

```java
     * <p>断点域建议 (0, 1]：b₀ ≤ 0 时 t=0 落入首段退化分支直接返回 colors[1]，
     * colors[0] 仅在 b₀ > 0 时于 t=0 精确呈现。</p>
```

theme-system.md 新节（文档化既有通道，无代码变更）:

```markdown
## 图表色板覆写（三级优先级）

图表系列色有三级覆写通道，优先级从高到低：

1. **数据级**：`Series.setOverrideColor(Color)`——单系列覆盖（饼图为单类目）。
2. **组件级**：`AstChart.setPalette(Color...)`——单组件色板整体替换（null 槽回落默认表）。
3. **全局级**：主题 `getColor("chartSeriesN")`（N=1..8）——主题显式定义图表色时覆盖内置默认表
   （未定义回落内置：前 5 = Element 语义色，后 3 = 青/紫/粉）。

在主题实现的 `getColor` 中返回 chartSeriesN 键即可全局生效（四主题各自独立定义，深色主题可自定义提亮变体）。
```

- [ ] **Step 2: bat 接入 + progress**

build.bat（Docs consistency 前）追加 1 项 ChartExportUtil；run-checks.bat：当前最大步号 138 → 追加步号 139、分母 138→139 全文件替换。progress.md V7 段（导出+收口四件+通道文档化；V8 留 3D 独立立项/日历色标联动/SVG 导出）。

- [ ] **Step 3: 全量验证**

```bash
cmd //c build.bat
cmd //c run-checks.bat
```
Expected: BUILD OK + `ALL 139 CHECKS PASSED`。

- [ ] **Step 4: 提交**

```bash
git add docs/superpowers/specs/2026-09-19-data-visualization-v6-design.md src/org/swelement/chart/QuantileColorScale.java docs/components/heatmap.md docs/framework/theme-system.md README.md build.bat run-checks.bat progress.md
git commit -m "docs(chart): 可视化 V7 文档级收口与 README/bat/progress 全量接入（可视化 V7 T3）"
```

---

## 计划自审记录（writing-plans Self-Review）

1. **Spec 覆盖**：spec §3→T1/T2；§4 四件→T3；§5 清单→T3；§7 风险（内存峰值 javadoc/JFileChooser 不进 selfCheck/headless）均落对应任务说明。
2. **占位符扫描**：T2 为 Demo 层实现语义描述（无硬编码数值需求，交互接线以源码实况为准——V4/V5 先例授权）；无 TBD/TODO。
3. **类型一致性**：ChartExportUtil 签名 T1/T2 一致；bat 步号 139 与现 136+Demo 现状衔接（T2 无 bat 变更，T3 +1=139 已核实现 138）。
4. **历轮教训内建**：并发防护；反向验证处方选影响断言的破坏；Demo 层演示不进 selfCheck（headless 先例）；bat 步号先 grep 实况。
