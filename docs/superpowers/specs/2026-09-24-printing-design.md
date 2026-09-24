# PrintUtil 打印封装设计（P2-F）

日期：2026-09-25
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-F（需求基线 spec §2.5：travel card/cassette 标签落地能力）
范围裁定：V1 = 组件转可打印（适宽缩放 + 纵向分页切片）+ PrinterJob 便捷入口；**不做**：打印预览 UI、页眉/页脚定制、横向便捷 API（接受 PageFormat 参数即够）、AstTable 原生列级打印（切片方案已覆盖）、PDF 导出（V2）。

## 1. 目标

travel card 面板、晶圆图、描述列表等任意组件一键打印；AstTable 全表跨页打印——零第三方依赖（java.awt.print）。

## 2. API（`org.swelement.framework.util.PrintUtil`，ChartExportUtil/TableExportUtil 同范式）

```java
// 便捷入口：临时置 preferred 尺寸 → 打印（可选系统对话框）→ finally 恢复原尺寸
public static void printComponent(java.awt.Component c, String jobName, boolean showDialog)
// 高级：可打印对象（分页数学可独立自检；尺寸管理归调用方——javadoc 声明）
public static java.awt.print.Printable componentPrintable(java.awt.Component c)
// 表格便捷：全表尺寸打印（当前排序/过滤视图，与导出口径一致）
public static void printTable(org.swelement.ui.AstTable table, String jobName, boolean showDialog)
```

- **分页数学（可无头自检的核心）**：scale = min(1, 可打印宽/组件全宽)（**不放大**，小组件居中）；页高（组件坐标）= 可打印高/scale；页数 = ⌈全高/页高⌉；第 i 页绘制 = `translate(可打印原点 − i×页高×scale)` + `scale` + **clip 本页切片** 后 `c.print(g2)`（正确性优先：每页整绘+裁剪，性能 V2 再优化——文档声明）。
- **尺寸管理**：`componentPrintable` 创建时将组件临时置为 preferred 尺寸并返回 Printable（javadoc 声明调用方拥有尺寸管理）；`printComponent/printTable` 在 finally 中恢复组件原尺寸。
- **校验**：c/jobName null → IAE；组件 preferred 宽高 ≤0 → IAE（附值）。
- **无头自检**：分页数学与绘制以 BufferedImage Graphics + 自构 Paper（已知可打印区）驱动 Printable——真实 PrinterJob（需 OS 打印机）**不在自检范围**（文档声明；便捷入口仅冒烟参数校验）。

## 3. 自检方案（BufferedImage 驱动，无头）

- 固定夹具：JPanel 400×2000，顶部/中部/底部特征色块；自构 Paper（可打印区 300×500pt，边距 36）。
- ① 页数 = 3（页高（组件坐标）= 可打印高/scale ≈ 500/0.75 ≈ 666.7；勘误 2026-09-25：原「⌈2000/500⌉=4」漏除 scale——见 PrintUtil.java 修正注释）——断言 printable 对 index 0..2 返回 PAGE_EXISTS、index 3 返回 NO_SUCH_PAGE。
- ② 第 1 页含顶部色块墨迹、不含底部；末页含底部色块、不含顶部（页切片正确性）。
- ③ 适宽缩放：色块横向位置按 0.75 缩放后落位（±2px）。
- ④ 水平居中：组件窄于可打印区时左右留白对称。
- ⑤ IAE 全套（null/零尺寸）。
- （真实颜色经打印 Graphics 可能映射为灰度/色域——墨迹断言用"非背景"判定而非精确色。）

## 4. 明确不做（V2+）

打印预览 UI、页眉/页脚、纸张/边距便捷配置、横向 API、AstTable 冻结带打印特殊处理（打印为全表普通渲染——冻结带按普通列，文档声明）、PDF 导出。

## 5. 构建集成

一个新文件 → build.bat/run-checks.bat 挂项 /136→/137（python 重编号）。
