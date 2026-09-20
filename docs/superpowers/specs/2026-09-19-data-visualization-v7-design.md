# 数据可视化组件 V7 设计文档

日期：2026-09-19
状态：范围已确认（设计待评审）
前置：V1-V6 已合入 main（97685ba）；V6 spec §9 路线图（导出部分）+ V6 终审遗留收口

## 1. 背景与目标

V1-V6 已交付 16 类图表组件与色标/色板/交互体系。V7 为轻量实用轮：图表导出（高分辨率 PNG）+ V6 遗留文档级收口 + 主题色板通道文档化。沿用全部既有约束：JDK 8、零依赖（导出用 `javax.imageio.ImageIO`，JDK 自带）、全自绘、`ui → chart → core` 单向依赖、WCAG AA 最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V7 主范围 | 导出 + 文档级收口；3D 图表留独立立项（待真实需求，量级 ≥ 整个 V2 且零依赖软件渲染性能风险高） |
| 导出形态 | 静态工具类 `ChartExportUtil.writePNG(...)`——任一 JComponent 可导出（含整页面板），全组件零改动受益 |
| 主题色板全局覆写 | 文档化现有 `theme.getColor("chartSeriesN")` 通道（V1 已有能力），无代码变更 |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则 |

## 3. ChartExportUtil（framework/util）

```java
public final class ChartExportUtil {
    /** 组件渲染为 PNG 写入 out；scale ≥ 1（IAE）；background null = 主题 fillBlank（避免透明 PNG）。
     *  图像尺寸 = 组件尺寸 × scale；须在 EDT 调用（内部走 c.paint）。返回 out 便于链式。 */
    public static File writePNG(JComponent c, File out, int scale, Color background) throws IOException
}
```

- 落位：`org.swelement.framework.util`（与 PaintingHelper 同包——导出走 `c.paint(g)`，本质是组件渲染；Chart 前缀因主场景是图表，通用组件亦可导）。
- 实现：`BufferedImage(w×scale, h×scale, TYPE_INT_ARGB)` → `g2.scale(scale, scale)` → 背景填充（background != null ? background : theme fillBlank）→ `c.paint(g2)` → `ImageIO.write(img, "png", out)`。
- selfCheck：导出到临时文件 → `ImageIO.read` 读回尺寸 = 原尺寸×scale、内容像素非空（复用组件色探针模式）、背景色生效（角点像素 = 指定背景）、IAE（scale < 1 / null 组件 / null 文件）；反向验证（scale 缩放丢失 → 尺寸断言真实 AssertionError → 还原）。
- Demo：菜单栏加「导出当前页为 PNG…」JMenuItem（JFileChooser，默认文件名 = 当前页 key + ".png"；成功后 JOptionPane 提示）——文件对话框无法 headless，不进 selfCheck。

## 4. 文档级收口（V6 遗留 + 通道文档化）

1. **V6 spec 修订记录**：`2026-09-19-data-visualization-v6-design.md` 头部加实现修订 1 行（ChartPalette 实为 final class，匿名包装不可行，改为 `ChartPalette.overlay` 静态工厂——T3 裁定）；状态行「待实现计划」→「已实现」。
2. **QuantileColorScale javadoc**：补断点域说明（b₀ ≤ 0 时 t=0 走退化分支返回 colors[1]，colors[0] 仅当 b₀ > 0 时在 t=0 精确呈现——建议断点域 (0, 1]）。
3. **heatmap.md**：第二块补 3 行 import（`java.util.Arrays`/`HeatmapData`/`AstHeatmap`——自包含可复制）。
4. **theme-system.md 增补「图表色板覆写」节**：三级优先级说明（数据级 `Series.setOverrideColor` > 组件级 `AstChart.setPalette` > 全局级 `theme.getColor("chartSeriesN")` 通道——全局通道为 V1 既有能力，主题未定义时回落内置默认表）。

## 5. 接入清单

framework/util 新增（1）：`ChartExportUtil.java`
修改：`docs/superpowers/specs/2026-09-19-data-visualization-v6-design.md`（修订记录）、`QuantileColorScale.java`（javadoc）、`docs/components/heatmap.md`（import）、`docs/framework/theme-system.md`（新节）、`AstChartDemo.java`（导出菜单项）、`README.md`（导出说明 1 行）、`build.bat`/`run-checks.bat`（ChartExportUtil 自检，步号 139、分母 139）、`progress.md`（V7 段）
分支：`feature/data-visualization-v7`

## 6. V8 路线图（方向性）

3D 图表（独立立项，待真实需求）、热力图日历模式色标联动、SVG 导出、图表主题预设市场（chartSeries 方案集）。

## 7. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| 高 scale 导出的内存峰值（4000×3000 ≈ 48MB ARGB） | javadoc 注明 scale 建议范围 1-4；不做流式分块（YAGNI） |
| JFileChooser 阻塞 selfCheck | 导出菜单项不进 selfCheck（Demo 层演示）；selfCheck 用临时文件 |
| ImageIO PNG 写入的 headless 可用性 | JDK 自带，headless 下正常；selfCheck 即证据 |
