# 图表图片导出 设计+实施计划（合并文档，V2+ 增量并行批 C）

日期：2026-09-27
状态：生效中
来源：收官盘点「报表导出强化」具体化——图表家族级离屏渲染/PNG/剪贴板（MES 日报周报贴图刚需）。
**并行批约束：仅触及 `src/org/swelement/ui/AstChart.java`（只增不改既有行）；不碰 CHANGELOG/README/components.md（家族级条目由控制器合并时统一收口）；文档以 javadoc 承载。**

## 1. API（AstChart 基类，家族全部图表继承）

```java
/** 离屏整图渲染（标题/图例/绘图区全量；与屏上同一绘制路径，含当前动画进度——
 *  建议数据稳定后调用）。width/height ≤0 → IAE 附值。 */
public java.awt.image.BufferedImage renderToImage(int width, int height)
/** 导出 PNG（ImageIO，JDK 内置零新依赖）。file null → IAE；写出失败返回 false。 */
public boolean exportPng(java.io.File file, int width, int height)
/** 复制到系统剪贴板（imageFlavor）。headless 环境 IllegalStateException 附值
 *  （GraphicsEnvironment.isHeadless 显式判定，消息中文）。 */
public void copyToClipboard(int width, int height)
```

- 离屏渲染口径：`setSize(w,h) + doLayout + paint(g2)` 于 BufferedImage（TYPE_INT_ARGB），
  不闪现组件、不改持久状态（渲染后恢复原 size？——组件此刻可能未 add 到容器：
  **记录并恢复调用前 size**，无副作用红线）。
- 剪贴板 Transferable：嵌套私有静态 `ImageSelection`（imageFlavor 单一 flavor，
  JDK 惯例 20 行实现）。

## 2. 自检门禁（TDD）

1. renderToImage：尺寸/非 null；**与屏上 shot 同尺寸逐字节 samePixels**（同一绘制路径
   ——最强 oracle）；调用前后组件 size 不变（无副作用）。
2. exportPng：临时文件写出 → ImageIO.read 回读 → 与 renderToImage 逐字节一致；失败
   路径（不可写目录）返回 false 不抛；null file IAE。
3. copyToClipboard：headless → ISE 附值断言（CI 即 headless）；非 headless 跳过不崩。
4. 家族抽查：折线/饼图各一实例可导出（基类路径通用性）。
5. 既有 141 项零回退（AstChart 既有断言不动）。

## 3. 任务分解

### Task 1: 渲染/导出/剪贴板 + 自检
- [ ] RED：§2-1/2/3（新 API 编译失败即 RED；像素 oracle 断言先行）。
- [ ] GREEN：三 API + ImageSelection + 尺寸恢复；headless 分支断言。
- [ ] build.bat → 0。提交 `feat(chart): 图表离屏渲染与 PNG/剪贴板导出（V2+ 并行批 C）`
