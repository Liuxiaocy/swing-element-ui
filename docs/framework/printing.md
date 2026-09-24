# 打印（P2-F）

MES 车间的纸质落地需求——过站旅行卡、晶圆图、描述列表、批次全表——`framework.util.PrintUtil`
一个工具类统一解决：任意组件一键打印，表格全表跨页。零第三方依赖（`java.awt.print` 为 JDK 自带）。

核心能力：

- **适宽缩放**：组件按 `min(1.0, 可打印宽 / 组件全宽)` 缩放——只缩小不放大，窄组件水平居中；
- **纵向分页切片**：装不下的高度按页切片，页数 `⌈组件全高 / 页高⌉`；
- **PrinterJob 便捷入口**：可选系统打印对话框，组件尺寸 `finally` 恢复。

线程约定：**在 EDT 上调用**（内部走 `c.print`，与 Swing 组件渲染同一线程约束）。

## 组件一键打印：printComponent

### API

| 方法 | 说明 |
|------|------|
| `static void printComponent(Component c, String jobName, boolean showDialog)` | 打印任意组件：可选弹系统打印对话框（用户取消则不打印）；作业名显示在打印队列 |
| `static Printable componentPrintable(Component c)` | 高级：只取 Printable（分页数学可独立自检；尺寸管理归调用方） |
| `static void printTable(AstTable table, String jobName, boolean showDialog)` | 表格全表打印（当前排序 + 过滤视图） |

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

AstTable 的 preferred 尺寸即全表，`printTable` 直接跨页打印**当前排序 + 过滤视图**的
全表（与 `exportCsv`/剪贴板导出口径一致）：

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

- 打印预览 UI、页眉/页脚定制；
- 横向便捷 API（需要横向时自取 `componentPrintable` + PageFormat，如上）；
- AstTable 原生列级打印（切片方案已覆盖）；
- PDF 导出。

## 无头自检口径

自检以 BufferedImage + 自构 Paper（已知可打印区）驱动 Printable：页数（⌈2000/666.7⌉=3）、
页切片正确性（顶/中/底特征色块各落其页）、适宽缩放 0.75 落位（±2px）、窄组件水平居中
（左右留白对称）、IAE 全套。**真实 PrinterJob（需 OS 打印机）不在自检范围**——
便捷入口仅走参数校验冒烟（校验先于 `PrinterJob.getPrinterJob()`，无头环境安全）。

```bash
java -ea -cp out org.swelement.framework.util.PrintUtil
```

更多组件开发背景见[自定义组件开发](custom-component.md)与[入门指南](getting-started.md)。
