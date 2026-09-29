# 打印（P2-F）

MES 车间的纸质落地需求——过站旅行卡、晶圆图、描述列表、批次全表——`framework.util.PrintUtil`
一个工具类统一解决：任意组件一键打印，表格全表跨页。零第三方依赖（`java.awt.print` 为 JDK 自带）。

核心能力：

- **适宽缩放**：组件按 `min(1.0, 可打印宽 / 组件全宽)` 缩放——只缩小不放大，窄组件水平居中；
- **纵向分页切片**：装不下的高度按页切片，页数 `⌈组件全高 / 页高⌉`；
- **PrinterJob 便捷入口**：可选系统打印对话框，组件尺寸 `finally` 恢复；
- **打印预览**：模态预览卡片（翻页 / 页码 / 打印），逐页离屏渲染，页眉/页脚定制仍 V2+。

线程约定：**在 EDT 上调用**（内部走 `c.print`，与 Swing 组件渲染同一线程约束；
预览支持非 EDT 调用，内部 marshal 到 EDT）。

## 组件一键打印：printComponent

### API

| 方法 | 说明 |
|------|------|
| `static void printComponent(Component c, String jobName, boolean showDialog)` | 打印任意组件：可选弹系统打印对话框（用户取消则不打印）；作业名显示在打印队列 |
| `static Printable componentPrintable(Component c)` | 高级：只取 Printable（分页数学可独立自检；尺寸管理归调用方） |
| `static void printTable(PrintableTable table, String jobName, boolean showDialog)` | 表格全表打印（当前排序 + 过滤视图；`PrintableTable` 接口，AstTable 即实现） |
| `static void previewComponent(Component c, String jobName)` | 组件打印预览：模态卡片翻页浏览 + 打印按钮 |
| `static void previewTable(PrintableTable table, String jobName)` | 表格全表打印预览（同上，打印走 printTable 路径） |

校验：`c`/`jobName` 为 null，或组件 preferred 宽/高 ≤ 0 → `IllegalArgumentException`（附值）。

### 示例（travel card）

```java
import org.swelement.framework.util.PrintUtil;
import javax.swing.JPanel;

JPanel travelCard = new JPanel();   // 过站旅行卡面板（示意）
try {
    PrintUtil.printComponent(travelCard, "过站旅行卡", true);   // 弹系统打印对话框
} catch (java.awt.print.PrinterException e) {
    e.printStackTrace();   // 占位：实际为 AstMessage 错误提示
}
```

打印前组件被临时置为 preferred 尺寸（保证按完整内容布局取页），打印结束（含取消/异常）
在 `finally` 中恢复原尺寸——调用方无需自己管尺寸。

## 表格全表打印：printTable

表格参数为 framework 侧接口 `org.swelement.framework.util.PrintableTable`（分层依赖反转：
framework util 包不再 import ui 包；AstTable 即实现，**既有 `printTable(astTable, ...)` 调用
向上兼容零改动**）。契约：实现须为 `java.awt.Component` 且 preferred 尺寸 = 全表
（当前排序 + 过滤视图）——AstTable 天然满足，`printTable` 直接跨页打印全表
（与 `exportCsv`/剪贴板导出口径一致）：

```java
import org.swelement.framework.util.PrintUtil;
import org.swelement.ui.AstTable;

AstTable table = new AstTable(new AstTable.Column[] {
        new AstTable.Column("批次", 120),
        new AstTable.Column("数量", 80) });
table.addRow("L2026-001", 320);   // 数据同导出源
try {
    PrintUtil.printTable(table, "批次全表", false);   // 直接送默认打印机，超宽缩放、超高跨页
} catch (java.awt.print.PrinterException e) {
    e.printStackTrace();
}
```

口径声明：打印为全表**普通渲染**——冻结带按普通列绘制（不做打印特殊处理）；表头不逐页重复
（首行随组件渲染出现一次）；分页为几何切片——行可能被页边界切半，按行对齐分页 V2。
表格显式 `setPreferredSize` 时按显式尺寸打印（嵌视口的表格只打视口内容）。

## 打印预览：previewComponent / previewTable

在**组件所在窗口**上弹出模态预览卡片（自绘圆角卡 + GlassPane 遮罩——core 风格外壳，
token 全走 ThemeManager；Esc / 标题栏 × / 关闭按钮三路均可关闭），送印前先看清分页效果：

```java
import org.swelement.framework.util.PrintUtil;
import javax.swing.JPanel;

JPanel travelCard = new JPanel();   // 过站旅行卡面板（已加入窗口）
PrintUtil.previewComponent(travelCard, "过站旅行卡");   // 模态预览：翻页 / 打印 / Esc 关闭
```

表格全表预览（分页/渲染与组件预览完全一致，打印按钮走 `printTable` 同名作业）：

```java
import org.swelement.framework.util.PrintUtil;
import org.swelement.ui.AstTable;

AstTable table = new AstTable(new AstTable.Column[] {
        new AstTable.Column("批次", 120),
        new AstTable.Column("数量", 80) });
PrintUtil.previewTable(table, "批次全表");   // 全表跨页预览；打印复用 printTable 路径
```

卡片结构（标题 = jobName）：

- **居中页面预览区**：适区缩放（缩放到预览区、保持纵横比）+ 1px 页边框线（阴影禁自绘规范）；
- **底部工具条**：上一页 /「第 x / n 页」/ 下一页 / 打印（弹系统打印对话框，预览不关闭可反复打印）；
  翻页到边界时上一页/下一页按钮禁用；打印失败经卡内自绘错误条提示（预览保持打开）。

渲染与性能：各页由既有 `componentPrintable` 的 Printable 在离屏 `BufferedImage` 上渲染
（页几何与打印入口同源 `PrinterJob.defaultPage()`）；**只渲染当前页 ±1 邻接页**（访问序 LRU
缓存上限 3 页，不预渲染全部）——数百页大表翻页成本恒定，页数上限 500 防呆。
尺寸管理与打印同口径：预览期组件临时置 preferred，关闭（任意路径）恢复原尺寸。

校验与防御：`c`/`jobName` 为 null、preferred 宽/高 ≤ 0、组件未加入任何窗口 →
`IllegalArgumentException`（附值）；**无头（headless）环境调用 → `IllegalStateException`**
（预览需要屏幕与 GlassPane 宿主窗口，与 `AstChart.copyToClipboard` 同款防御）。
非 EDT 调用安全：参数校验同步抛出，UI 装配 marshal 到 EDT。

## 高级：componentPrintable 与分页模型

需要自选纸张/横向/自定义 PageFormat 时，取 `componentPrintable` 配 `PrinterJob` 使用：

```java
import org.swelement.framework.util.PrintUtil;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;

Printable printable = PrintUtil.componentPrintable(panel);   // 尺寸管理归调用方
PrinterJob job = PrinterJob.getPrinterJob();
job.setJobName("过站旅行卡-横向");
job.setPrintable(printable, job.pageDialog(job.defaultPage()));   // 对话框自选纸张/横向
job.print();
```

分页数学（可无头自检的核心）：

1. **适宽缩放**：`scale = min(1.0, 可打印宽 / 组件全宽)`——超宽表格缩到一页宽，窄组件不放大；
2. **页高**（组件坐标）：`sliceH = 可打印高 / scale`；**页数** `= ⌈组件全高 / sliceH⌉`，
   `print(fmt, index ≥ 页数)` 返回 `NO_SUCH_PAGE`；
3. **每页整绘 + 裁剪**（正确性优先）：第 i 页把组件完整绘制一遍再裁出本页切片
   `translate(可打印原点) → scale → translate(0, −i×sliceH) → clip`。
   数百页超大表格的性能优化（跳过页外绘制）V2 再做。

注意：`componentPrintable` 创建时即把组件临时置为 preferred 尺寸**且不恢复**——
尺寸管理归调用方（只有 `printComponent`/`printTable` 才自动恢复）。

## V1 边界（V2+ 明确不做）

- 打印预览 UI 已兑现（`previewComponent`/`previewTable`，见上节）；**页眉/页脚定制仍 V2+**；
- 横向便捷 API（需要横向时自取 `componentPrintable` + PageFormat，如上）；
- AstTable 原生列级打印（切片方案已覆盖）；
- PDF 导出。

## 无头自检口径

自检以 BufferedImage + 自构 Paper（已知可打印区）驱动 Printable：页数（⌈2000/666.7⌉=3）、
页切片正确性（顶/中/底特征色块各落其页）、适宽缩放 0.75 落位（±2px）、窄组件水平居中
（左右留白对称）、IAE 全套。**真实 PrinterJob（需 OS 打印机）不在自检范围**——
便捷入口仅走参数校验冒烟（校验先于 `PrinterJob.getPrinterJob()`，无头环境安全）。
预览相：页数数学纯函数断言、离屏渲染尺寸+墨迹、headless 分支断言 ISE；
有显示器环境另跑 UI 交互相（卡片出现/初始页态/翻页与 LRU-3 缓存/边界禁用/
二次打开防误恢复/关闭恢复尺寸/EDT marshal，窗口 dispose 收尾）。

```bash
java -ea -cp out org.swelement.framework.util.PrintUtil
```

更多组件开发背景见[自定义组件开发](custom-component.md)与[入门指南](getting-started.md)。
