# AstGantt 甘特图（只读版）设计（P2-B）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-B（阶段二；拖拽调度明确后置）
范围裁定：V1 = 只读查看（资源行 × 时间轴 × 状态色块 × 今日线 × hover 气泡）；拖拽调度/缩放平铺/依赖箭头 V2。

## 1. 目标

设备排程/工单工序的只读甘特视图：左侧资源行标签列 + 顶部时间轴 + 状态色块条 + "当前线"标记 + 条悬停气泡。

## 2. 数据模型 `chart/GanttBar` + `chart/GanttData`（WaferMapData/HeatmapData 范式：final、防御拷贝、零 UI 依赖）

```java
// GanttBar：一段工序/状态
GanttBar(long startMs, long endMs, String label, int category)   // endMs > startMs（IAE 附值）；label 可 null
// GanttData：
GanttData(List<String> rowLabels, List<List<GanttBar>> rows)     // 尺寸匹配校验（IAE 附行号）；防御深拷贝
int getRowCount(); String getRowLabel(int r)
int getBarCount(int r); GanttBar getBar(int r, int b)
long getTimeMin(); long getTimeMax()   // 全部条的极值（空数据 → 0/0）
```

- 校验：bar endMs ≤ startMs → IAE；rowLabels 数 ≠ rows 数 → IAE（附行号）；时间值允许任意 long（不校验"合理 epoch"，业务可建相对时间轴做单测）。
- **类别注册表在组件层**（P2-A 同裁定）：数据层纯码。默认色：1=primary 系、2=停机 danger 派生系、3=待机 borderBase 派生系；**默认标签为空**（hover 显示 code=N 兜底——通用组件不预置中文业务词，业务 setCategory 注册）。

## 3. 组件 `ui/AstGantt`（extends AstDisplayComponent，自绘）

- **布局**：左侧标签列（宽 = 最宽行标签，上限 160px 省略号）+ 顶部时间轴带（caption 高）+ 行带区（行高 32 = default 档）。
- **时间轴**：值域 = 全部条极值 ±5% 边距；LinearScale 均分 ~5 刻度；**标签格式时长自适应**（span ≤48h → `HH:mm`；≤90 天 → `MM-dd`；否则 `yyyy-MM-dd`；java.time 格式化，静态方法包私有暴露给 selfCheck）。
- **色块条**：行带内按 (start,end) 线性映射 x；条高 = 行高−8 上下留白；条上 label 文本（省略号）；条色 = 类别注册（派生墨 ≥3:1 同 P2-A 口径）。
- **当前线**：`setNowLine(Long ms)`（null 隐藏，默认隐藏——业务决定语义，重放/回看友好）；danger 派生墨 1px 纵贯行带区。
- **hover 气泡**：条上悬停（AstTimeline/AstWaferMap 先例）→ 气泡显示 `行标签 · 条标签` + 时间区间（自适应格式）；移出收起。
- **主题**：全 token；类别色派生墨 ≥3:1 双主题断言（P2-A 口径）。

## 4. 自检方案

- GanttData/GanttBar：校验全套（IAE 附值/行号）、防御拷贝双向、空数据极值。
- 组件像素：固定两行三条夹具——① 条 x 起点/终点与 (start,end) 映射一致（±2px）；② 标签列墨迹；③ 当前线纵贯墨迹（设置后出现/置 null 消失）；④ hover 气泡文本（有界轮询+周期重派发，收尾强制收起）；⑤ 类别色 vs fillBlank ≥3:1 双主题；⑥ 自适应格式：span 2h → HH:mm 刻度、span 30 天 → MM-dd（格式化函数单测，不依赖像素）。

## 5. 构建集成

三个新文件（GanttBar/GanttData 同任务）→ build.bat/run-checks.bat 挂项 /131→/132（T1 两文件一块）→/133（T2），python 重编号。
