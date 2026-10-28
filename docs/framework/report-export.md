## 页面级无头报表导出（N4 · 2026-10-29）

`ReportExporter.exportPNG(page, file, scale)` 把任意已构建组件（CrudPage / 看板 / 自定义
报表面板）离屏渲染为高分辨率 PNG——服务器定时任务「日报自动生成」场景。自动做深布局
（递归 doLayout）与滚动面板展开（按内容首选尺寸，报表不含滚动条截断）。

```java
import org.swelement.framework.util.ReportExporter;

CrudPage page = new CrudPage().setColumns(...);
page.setData(rows);
ReportExporter.exportPNG(page, new java.io.File("daily.png"), 2);
```
