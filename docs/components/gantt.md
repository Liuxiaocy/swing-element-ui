# Gantt 甘特图

设备排程/工单工序的甘特视图：左侧资源行标签列 + 顶部时间轴 + 状态色块条 +
当前线 + 条悬停气泡 + **拖拽调度**（`setDragEnabled(true)` 开启——默认关闭保持只读；
条身整体平移、两端 8px 热区单端调整、ESC 取消、松开提交并回调 `ScheduleListener`）。
缩放平移、依赖箭头仍为 V2（spec §1/§3）。时间轴为**均分刻度**（值域 ±5% 边距均分 5 段），
非墙钟对齐刻度（如整点/整日对齐）——V1 简化声明；刻度标签格式时长自适应（≤48h → `HH:mm`；
≤90 天 → `MM-dd`；否则 `yyyy-MM-dd`）。

```java
import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.ui.AstGantt;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// 甘特条：一段工序/状态（endMs 必须 > startMs，否则抛 IllegalArgumentException 附值）
GanttBar op1 = new GanttBar(1_735_689_600_000L, 1_735_690_320_000L, "备料", 1);
GanttBar op2 = new GanttBar(1_735_690_320_000L, 1_735_691_760_000L, "加工", 2);

// 数据：资源行标签 × 每行条列表（尺寸匹配校验附行数；构造时防御拷贝；
// 时间值允许任意 long——业务可建相对时间轴）
List<List<GanttBar>> rows = Collections.singletonList(Arrays.asList(op1, op2));
GanttData data = new GanttData(Collections.singletonList("M1"), rows);

AstGantt gantt = new AstGantt();
gantt.setGanttData(data);
gantt.setNowLine(1_735_690_500_000L); // 当前线（danger 派生墨 1px）；null = 隐藏（默认）
```

## GanttBar / GanttData 方法

| 方法 | 说明 |
|---|---|
| `GanttBar(long startMs, long endMs, String label, int category)` | 构造（endMs ≤ startMs 抛 IllegalArgumentException 消息附 start/end；label 可 null；不可变值对象） |
| `getStartMs()` / `getEndMs()` / `getLabel()` / `getCategory()` | 取值 |
| `GanttData(List<String> rowLabels, List<List<GanttBar>> rows)` | 构造（尺寸不匹配抛 IllegalArgumentException 附两个行数；某行为 null 附行号；外层/行内 List 防御拷贝） |
| `getRowCount()` / `getRowLabel(int r)` | 行数 / 行标签（可 null；越界抛 IndexOutOfBoundsException 附 r） |
| `getBarCount(int r)` / `getBar(int r, int b)` | 行内条数 / 取条（越界抛 IndexOutOfBoundsException 附 r/b） |
| `getTimeMin()` / `getTimeMax()` | 全部条极值（min 取条起点、max 取条终点）；**无任何条时返回 0/0** |

## AstGantt 方法

| 方法 | 说明 |
|---|---|
| `AstGantt()` | 构造（默认注册 1/2/3 三类别） |
| `setGanttData(GanttData)` | 设置数据（null 抛 IllegalArgumentException；换数据收起悬停气泡） |
| `getGanttData()` | 当前数据 |
| `setCategory(int code, String label, Color color)` | 类别注册/覆盖（code ≥ 0、label/color 非 null，否则抛 IllegalArgumentException 附值） |
| `resetCategories()` | 恢复默认类别：1=primary 系、2=danger 系、3=borderBase 系派生墨；**默认标签为空**（见下） |
| `categoryLabel(int code)` / `categoryColor(int code)` | 类别标签 / 条填充色（默认类别按主题 token 派生非文本 ≥3:1 墨，随主题切换重解析） |
| `setNowLine(Long ms)` / `getNowLine()` | 当前线时刻（null = 隐藏，默认隐藏——业务决定"now"语义，重放/回看友好） |
| `isBarHover()` | 是否有条悬停气泡在显示（自检/测试用） |
| `setDragEnabled(boolean)` / `isDragEnabled()` | 拖拽调度开关（默认 false = 只读） |
| `addScheduleListener(ScheduleListener)` / `removeScheduleListener(ScheduleListener)` | 注册 / 注销调度提交监听（A5 弱引用多播，注册序触发；松开且起止**确有变化**时恰好一次，原地点击/ESC 取消/中途关闸换数据均不触发——与旧口同口径；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名实现请保持外部引用） |
| `setScheduleListener(ScheduleListener)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；null 清除语义原样保留）——改用 addScheduleListener / removeScheduleListener |
| `getScheduleListener()` | 读 legacy 单槽（未设置为 null；**不含**经 addScheduleListener 注册的多播监听） |

回调接口 `AstGantt.ScheduleListener`：`void onScheduled(GanttBar bar, long oldStart, long oldEnd, long newStart, long newEnd)`——`bar` 为提交后的新条实例（已写入 GanttData，label/类别保留）。

```java
import org.swelement.chart.GanttBar;
import org.swelement.ui.AstGantt;

AstGantt planner = new AstGantt();
planner.setDragEnabled(true);   // 开启拖拽调度（默认只读）
AstGantt.ScheduleListener onScheduled = new AstGantt.ScheduleListener() {   // 强引用持有（弱引用多播）
    public void onScheduled(GanttBar bar, long oldStart, long oldEnd, long newStart, long newEnd) {
        System.out.println(bar.getLabel() + " 改期: " + newStart + " ~ " + newEnd);
    }
};
planner.addScheduleListener(onScheduled);
```

## 类别注册（默认标签为空）

通用组件不预置中文业务词：默认类别 1/2/3 **标签为空**，悬停显示 `code=N` 兜底，
业务用 `setCategory` 注册语义标签与颜色后即显示业务标签。派生墨参照行斑马
fillBase ≥3:1（vs fillBlank 亦 ≥3:1），双主题自检断言；条上标签墨由
`pickTextColorForBg` 按条色自动选取（保证 ≥4.5，浅色条配深字、深色条配白字）。

```java
import java.awt.Color;
import org.swelement.ui.AstGantt;

AstGantt gantt = new AstGantt();
// 注册前：默认 1/2/3 色按主题派生、标签为空（悬停显示 code=N 兜底）
gantt.setCategory(1, "运行", new Color(0x67C23A));
gantt.setCategory(2, "停机", new Color(0xF56C6C));
gantt.setCategory(3, "待机", new Color(0x909399));
gantt.resetCategories(); // 恢复默认派生色（标签回到空 → code=N 兜底）
```

## 边界说明

**拖拽调度已兑现**（2026-09-29，`setDragEnabled` 默认关闭 = 只读零变化）。仍不在范围
（spec §1/§3 范围裁定）：**缩放平移**（时间轴 zoom/pan）、**依赖箭头**（工序间 FS/SS 连线）。
另按 V1 简化声明：时间轴刻度为值域均分（非墙钟对齐刻度），当前线时刻由业务显式给定。

自检：`java -ea -cp out org.swelement.ui.AstGantt`（数据模型另见 `java -ea -cp out org.swelement.chart.GanttData`）

## 点击事件（W6 批次 B）

`addTaskClickListener(BiConsumer<Integer, Integer>)` / `removeTaskClickListener(...)`：
mouseReleased 左键、无拖拽（press→release 距离 <4px——含 dragEnabled 开启下原地点击条身
的不提交路径）且 `barAt` 命中条体时回调 `accept(行号, 行内条序)`；命中几何与 hover 气泡
同源（msAt/xAt 同一比例尺——时间域缩放/组件变宽时坐标随域换算）。轨道空白处（行带内
无条）不派发；**拖拽平移/单端调整后的 release 不派发**（拖拽手势 ≥4px 为仲裁例外——
domain 平移不派发）。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默
失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.ui.AstGantt;

import java.util.Arrays;
import java.util.List;

List<List<GanttBar>> rows = Arrays.asList(
        Arrays.asList(new GanttBar(1_735_689_600_000L, 1_735_690_320_000L, "备料", 1)),
        Arrays.asList(new GanttBar(1_735_690_320_000L, 1_735_691_760_000L, "加工", 2)));
AstGantt gantt = new AstGantt();
gantt.setGanttData(new GanttData(Arrays.asList("OP10", "OP20"), rows));
final java.util.function.BiConsumer<Integer, Integer> onTask =
        new java.util.function.BiConsumer<Integer, Integer>() {
    public void accept(Integer row, Integer bar) {
        System.out.println("命中任务条 [行 " + row + ", 条 " + bar + "]");
    }
};
gantt.addTaskClickListener(onTask);   // onTask 须保持外部引用（A5 弱引用纪律）
```

## 选择 / 定位 / 时间窗（W15-T5）

选择三件：`setSelectedBar(int)` / `getSelectedBar()` / `clearSelection()`——索引为**行优先
展平**（行 0 的条按行内序在前，随后行 1……空行贡献 0）；-1 = 清除（默认 -1 零变化），
其余越界/负值抛 IndexOutOfBoundsException；选中态 = 条可视矩形外扩 3px 绘 2px focusRing
圆角环（对 fillBlank/fillBase ≥3:1 双主题断言）。定位两件：`getBarBounds(int)` 返回**组件
坐标**可视矩形（越界条=裁剪后部分，完全越界=空矩形）；`scrollToBar(int)` 经
`scrollRectToVisible` 父链寻最近视口（无视口 no-op）。`setTimeRange(long, long)` 显式时间窗
——覆盖派生域且**原样使用（不加 ±5% 边距）**，越界条渲染裁剪 + bounds 钳制；跨
setGanttData 持续；start ≥ end 抛 IAE；无清除口（重置 = 新实例或重设窗口）。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setSelectedBar / getSelectedBar | 选择（行优先展平索引；-1 清除） | int | void / int |
| clearSelection | 清除选择（读回 -1） | — | void |
| getBarBounds | 组件坐标可视矩形（越界 IOOBE） | int | Rectangle |
| scrollToBar | 滚至条可见（无视口 no-op；完全越界不滚） | int | void |
| setTimeRange | 显式时间窗（原样使用无边距；start ≥ end IAE） | long, long | void |

```java
import org.swelement.chart.GanttBar;
import org.swelement.chart.GanttData;
import org.swelement.ui.AstGantt;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.List;

long t0 = 0L, H = 3600_000L;
List<List<GanttBar>> rows = Arrays.asList(
        Arrays.asList(new GanttBar(t0 + 1 * H, t0 + 3 * H, "毛坯", 3)),
        Arrays.asList(new GanttBar(t0 + 3 * H, t0 + 5 * H, "车削", 1),
                      new GanttBar(t0 + 3 * H, t0 + 4 * H, "车削并行", 1)));
AstGantt gantt = new AstGantt();
gantt.setGanttData(new GanttData(Arrays.asList("OP10", "OP20"), rows));   // 行×行内条

gantt.setSelectedBar(2);              // 行优先展平索引（0=行0条0，1=行1条0，2=行1条1）
int sel = gantt.getSelectedBar();     // -> 2
Rectangle rb = gantt.getBarBounds(2); // 组件坐标可视矩形
gantt.scrollToBar(2);                 // 滚到该条可见（无视口 no-op）
gantt.clearSelection();               // 环消失、读回 -1
gantt.setTimeRange(t0, t0 + 4 * H);   // 显式窗口（start >= end 抛 IAE）：越界条裁剪 + 钳制
