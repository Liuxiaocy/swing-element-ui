# Wave6 批次 B 点击回调族 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 全库点击回调 18+ 组件：AstChart 基类一处统一事件（覆盖 9 系列子类）+独立件 10 件语义签名+散件 3 件+Steps 接线修复。

**Architecture:** 基类复用 `locateHover` 几何在既有 MouseAdapter mouseReleased 派发（手势仲裁：brush 拖拽/zoomBand/legend 优先）；独立件各自复用既有 hover 命中判定；全部新监听器走 A5 弱引用多播（WeakListenerList.add/remove/snapshot）。

**Tech Stack:** Java 8 Swing / Robot 合成点击自检 / DocSnippetCheck 文档编译门禁。

**Spec:** `docs/superpowers/specs/2026-11-12-b-click-callbacks-design.md`

## Global Constraints

- A5 弱引用多播：`org.swelement.core.WeakListenerList<T>`（add/remove/snapshot/liveCount）；每处 javadoc 含持有纪律句「匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用」（AstSteps :110 先例措辞）
- 既有强引用监听（AstChart BrushListener :200、AstTabs closeListeners :75 等）一律**不动**（guidelines 存量登记先例）
- 分派统一口径：**mouseReleased+左键（BUTTON1）+无拖拽**；各件既有手势/按钮区优先（spec §2 通用约束）
- 零视觉变化（不加光标/绘制改动）；Java 8 语法；无硬编码色值
- Robot 合成点击钉先例：`AstIcon`/`AstTableCore` selfCheck（读其 Robot 段仿写）；探针/临时脚本放系统临时目录不入库
- `docs/generated/components.json` 禁手工编辑（CatalogGen 门禁自动）；demo 冒烟杀进程用 `jps -l` 差集只杀本次 PID（常驻两个 org.swelement.mcp.McpServer 绝不可杀）
- 分支 `feat/b-click-callbacks`（自 main@e82a81b）；提交信息中文随库内先例

---

### Task 1: 基建层——AstChart 统一点击事件（覆盖 9 子类）

**Files:**
- Modify: `src/org/swelement/ui/AstChart.java`（MouseAdapter :338-350 / HoverInfo :282 / 公开 API 区）
- Test: 同文件 selfCheck（本库自检即测试）

**Interfaces:**
- Produces: `public static final class ChartClickEvent`（`getCategory()/getSeries()/getMouseEvent()`）；`public interface ChartClickListener { void chartClicked(ChartClickEvent e); }`；`public void addChartClickListener(ChartClickListener)/removeChartClickListener(ChartClickListener)`；`HoverInfo`/`TipRow` 提 public——T5 文档与后续波次的依赖面。

- [ ] **Step 1: RED——selfCheck 补点击派发探针**

在 AstChart.selfCheck 末尾（主题现场恢复段之前）加钉。命中点用**网格探针**定位（不写死坐标）：小数据集构造子类实例（用 AstBarChart，两系列三类目），入 JFrame+pack（displayable 不显示——Wave5 T1 教训：裸 JPanel 不触发 notify），逐像素步进调 `locateHover(x,y)` 直到非 null 记下该点：

```java
// W6 基建钉：点击命中→ChartClickEvent(category,series) 派发；手势区不派发
{
    final java.util.List<ChartClickEvent> hits = new java.util.ArrayList<ChartClickEvent>();
    AstBarChart probeChart = /* 两系列三类目小数据，实参与 selfCheck 既有图表数据先例一致 */;
    final ChartClickListener held = new ChartClickListener() {
        public void chartClicked(ChartClickEvent e) { hits.add(e); }
    };
    probeChart.addChartClickListener(held);   // 强持有（字段 held 保命——A5）
    // JFrame host + pack（Wave5 T1 先例形态）；网格探针找命中点：
    // for (int y=…; y<…; y+=4) for (int x=…; x<…; x+=4) if (locateHover(x,y)!=null) 记点 break;
    // Robot 合成左键 click 于该点（AstIcon/AstTableCore Robot 先例）→ edtAwait 轮询 hits.size()==1
    // 断言：hits.get(0).getCategory()/getSeries() 与 locateHover 在该点返回值一致；getMouseEvent()!=null 且 button==BUTTON1
    // 反钉 1：图例区/zoomBand 区合成 click → hits 不增
    // 反钉 2：右键（BUTTON3）click 命中点 → hits 不增
    // 反钉 3：press 后拖出 >8px 再 release（brush 拖拽）→ hits 不增
    // 反钉 4：held 置 null + System.gc() 后再 click → hits 不增（A5 弱引用钉）
}
```

（`…` 处由实施者以 selfCheck 既有图表数据先例与组件实际边界落成具体值；反钉 3 的拖拽判据见 Step 4 仲裁逻辑。）

Run: `cmd //c build.bat && java -ea -cp "out;lib/*" org.swelement.ui.AstChart`
Expected: 编译失败（ChartClickListener 不存在）——RED 前置即接口未定义；先写 Step 3 骨架再回跑红灯（`hits.size()==1` 断言失败）亦可，两序取一，报告写明。

- [ ] **Step 2: HoverInfo/TipRow 提 public（审计批次 B 内项）**

`HoverInfo`（:282 `protected static final class`）改 `public static final class`（javadoc 补一句「W6 批次 B 提公开——tooltipFormatter 的 Function 入参类型已是公开 API 面」）；`TipRow` 同查：若同为 protected 且出现在 public 签名（TipRows 列表），一并提 public；若仅内部使用则不动并报告注明。

- [ ] **Step 3: 实现——事件类+监听器+多播字段+注册 API**

公开 API 区（BrushListener 注册对 :758 附近）加：

```java
/** 图表点击事件（W6 批次 B）：命中几何语义取自 locateHover，MouseEvent 原件随附。 */
public static final class ChartClickEvent {
    private final int category; private final int series;
    private final java.awt.event.MouseEvent event;
    ChartClickEvent(int category, int series, java.awt.event.MouseEvent event) {
        this.category = category; this.series = series; this.event = event;
    }
    /** 命中类目下标（与 hover/tooltip 同口径）。 */
    public int getCategory() { return category; }
    /** 命中系列下标。 */
    public int getSeries() { return series; }
    /** 原始鼠标事件（修饰键/坐标/点击位置可查）。 */
    public java.awt.event.MouseEvent getMouseEvent() { return event; }
}

/** 图表点击监听（A5 弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
public interface ChartClickListener { void chartClicked(ChartClickEvent e); }

private final org.swelement.core.WeakListenerList<ChartClickListener> chartClickListeners =
        new org.swelement.core.WeakListenerList<ChartClickListener>();

/** 注册图表点击监听（弱引用多播；命中类目/系列见 {@link ChartClickEvent}）。 */
public void addChartClickListener(ChartClickListener l) { chartClickListeners.add(l); }

/** 注销图表点击监听。 */
public void removeChartClickListener(ChartClickListener l) { chartClickListeners.remove(l); }

/** 点击派发（mouseReleased 左键无拖拽且 locateHover 命中时；内部）。 */
private void fireChartClick(int category, int series, java.awt.event.MouseEvent e) {
    ChartClickEvent ev = new ChartClickEvent(category, series, e);
    for (ChartClickListener l : chartClickListeners.snapshot()) l.chartClicked(ev);
}
```

- [ ] **Step 4: 实现——mouseReleased 分派+手势仲裁**

既有 MouseAdapter（:338-350）改造：mousePressed 起点记录 + mouseReleased 仲裁派发：

```java
// 字段区加：private java.awt.Point clickPressPoint;   // 左键按下点（拖拽判据）
public void mousePressed(MouseEvent e) {
    if (e.getButton() == MouseEvent.BUTTON1) clickPressPoint = e.getPoint();
    if (onBrushPressed(e.getPoint())) return; // brush 拖拽优先于 zoom band 命中（spec §6.1）
    if (onZoomPressed(e.getPoint())) return;  // zoomBand 优先：抑制图例点击
    onLegendClick(e.getPoint());
}
public void mouseReleased(MouseEvent e) {
    boolean plainClick = e.getButton() == MouseEvent.BUTTON1
            && clickPressPoint != null
            && clickPressPoint.distance(e.getPoint()) < 4.0;   // 拖拽阈值内才算点击
    boolean wasBrushDrag = dragMode != DragMode.NONE;          // 仲裁先于复位
    clickPressPoint = null;
    onBrushReleased(e.getPoint());
    dragMode = DragMode.NONE;
    if (!plainClick || wasBrushDrag) return;
    if (zoomBand != null && zoomBand.contains(e.getPoint())) return;      // zoomBand 区不派发
    for (Rectangle r : legendItemRects) if (r.contains(e.getPoint())) return; // 图例区不派发
    HoverInfo hit = locateHover(e.getX(), e.getY());
    if (hit != null) fireChartClick(hit.category, hit.series, e);
}
```

（`wasBrushDrag` 判据须实测校准：若 onBrushPressed 对 plot 内零位移按压也置 dragMode，则以距离阈值为准——Step 4 反钉 3 验证 plain-click 命中路径确实派发。）

- [ ] **Step 5: 跑钉转绿+反钉全过**

Run: `java -ea -cp "out;lib/*" org.swelement.ui.AstChart`
Expected: `AstChart self-check OK`（正钉+四反钉全过）。若反钉 3 误吞正钉（plain click 不派发）——回 Step 4 校准判据再跑。

- [ ] **Step 6: 子类抽查（Pie/Bar/Radar 三件，零改动受益验证）**

Run: `java -ea -cp "out;lib/*" org.swelement.ui.AstPieChart` / `org.swelement.ui.AstBarChart` / `org.swelement.ui.AstRadarChart`
Expected: 各自 self-check OK（回归——基类改动零破坏；雷达 locateHover 既有实现即命中）。三件 selfCheck 各补一行最小点击钉（复用 Step 1 网格探针形态，断言各自 category/series 语义）——若三件自检结构差异大，Pie 一件全量钉+Bar/Radar 回归即可（报告写明取舍）。

- [ ] **Step 7: 全量门禁+Commit**

Run: `cmd //c run-checks.bat`（~7 分钟；失败项自动 RETRY 一次，RETRY 后 PASS 合格）
```bash
git add src/org/swelement/ui/AstChart.java src/org/swelement/ui/AstPieChart.java src/org/swelement/ui/AstBarChart.java src/org/swelement/ui/AstRadarChart.java
git commit -m "feat(ui): W6-T1——AstChart 统一点击回调基建（ChartClickEvent+A5 弱引用多播+mouseReleased 手势仲裁派发，brush 拖拽/zoomBand/图例区优先），9 系列子类零改动受益；HoverInfo/TipRow 提 public；Pie/Bar/Radar 受益钉"
```

---

### Task 2: 矩阵件 4——WaferMap/Heatmap/CalendarHeatmap/Treemap

**Files:**
- Modify: `src/org/swelement/ui/AstHeatmap.java`（:45 hoverRow/hoverCol / :116/:180 命中 / cellAt 定义处 / selfCheck）
- Modify: `src/org/swelement/ui/AstWaferMap.java`（:98 hoverRow/hoverCol / dieAt / selfCheck）
- Modify: `src/org/swelement/ui/AstCalendarHeatmap.java`（:102 cellAt / selfCheck）
- Modify: `src/org/swelement/ui/AstTreemap.java`（:62 hover 叶子索引 / selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Consumes: WeakListenerList（T1 同款）；Robot 网格探针钉形态（T1 Step 1）
- Produces: `AstHeatmap.addCellClickListener(CellClickListener)`+`cellAt` 提 public（实际签名以本件既有定义为准，返回行列命中）；`AstWaferMap.addDieClickListener(BiConsumer<Integer,Integer>)`；`AstCalendarHeatmap.addCellClickListener(BiConsumer<java.time.LocalDate,Integer>)`；`AstTreemap.addLeafClickListener(Consumer<String[]>)`

- [ ] **Step 1: 典范件全量实施——AstHeatmap（含 cellAt 提 public）**

①监听器（A5 同款四件套——T1 代码形态照抄，替换名与类型）：

```java
/** 格子点击监听（W6 批次 B；A5 弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
public interface CellClickListener { void cellClicked(int row, int col, java.lang.Object value, java.awt.event.MouseEvent e); }

private final org.swelement.core.WeakListenerList<CellClickListener> cellClickListeners =
        new org.swelement.core.WeakListenerList<CellClickListener>();

/** 注册格子点击监听（行列命中与 hover 同几何）。 */
public void addCellClickListener(CellClickListener l) { cellClickListeners.add(l); }

/** 注销格子点击监听。 */
public void removeCellClickListener(CellClickListener l) { cellClickListeners.remove(l); }
```

（`value` 参数类型以本件格值模型实际类型定——实施时读 getValueAt/取值方法对齐，非 Object 则用具体类型。）

②`cellAt(Point)` 提 public：找到 cellAt 私有定义，改 `public`，javadoc 补「W6 批次 B 提公开（审计：点击位置查询）」。

③分派：既有 mouse 适配器加 mouseReleased（左键+无拖拽<4px 阈值+命中非空→snapshot 派发）。若本件只有 mouseMoved——补挂 MouseAdapter 或在既有 adapter 加方法（读既有安装点对齐）。

④selfCheck 钉：网格探针（复用 hover 命中找格中心）→ Robot click → 断言 (row,col,value) 与模型一致；格缝/区外 click → 不派发；右键 → 不派发。

Run: `cmd //c build.bat && java -ea -cp "out;lib/*" org.swelement.ui.AstHeatmap` → OK
先红（分派未实现时 hits 断言失败）后绿，两序取一报告写明。

- [ ] **Step 2: WaferMap（dieAt 直用）**

同款四件套：`addDieClickListener(BiConsumer<Integer,Integer>)/removeDieClickListener`；分派 mouseReleased 左键无拖拽+`dieAt(x,y)` 非空→派发 (row,col)。钉：探针 die 中心 Robot click→(row,col) 断言；die 间隙（street）click→不派发；右键不派发。

- [ ] **Step 3: CalendarHeatmap（cellAt→日期值）**

同款四件套：`addCellClickListener(BiConsumer<LocalDate,Integer>)/remove…`；`cellAt(x,y)` 返回的 Point 映射到该格 (日期,值)——映射读本件数据模型（:33 格边长注释区起 paint 与 cellAt 共用几何）。钉：已知日期格 Robot click→断言 (日期,值)；空档格（无数据周）→ 不派发或派发值缺省——以模型实际语义定并在报告写明。

- [ ] **Step 4: Treemap（叶子路径链）**

同款四件套：`addLeafClickListener(Consumer<String[]>/remove…`；命中=既有 hover 叶子矩形下标（:62 字段同源 lastRects）；路径链与 hover tooltip 路径名链同源（读 tooltip 构造处复用）。钉：叶块中心 Robot click→断言路径链；块间隙/非叶区→不派发。

- [ ] **Step 5: 四件回归+门禁+Commit**

Run: 四件 selfCheck 各跑 OK → `cmd //c run-checks.bat` 全绿
```bash
git add src/org/swelement/ui/AstHeatmap.java src/org/swelement/ui/AstWaferMap.java src/org/swelement/ui/AstCalendarHeatmap.java src/org/swelement/ui/AstTreemap.java
git commit -m "feat(ui): W6-T2——矩阵件点击回调四件（Heatmap addCellClickListener+cellAt 提 public/WaferMap addDieClick/CalendarHeatmap addCellClick(日期,值)/Treemap addLeafClick(路径链)；mouseReleased 左键无拖拽统一口径+Robot 钉四组）"
```

---

### Task 3: 流程序件 4——Gantt/Timeline/Funnel/Sankey

**Files:**
- Modify: `src/org/swelement/ui/AstGantt.java`（:153 hoverRow/hoverBar / :612 命中段 / selfCheck）
- Modify: `src/org/swelement/ui/AstTimeline.java`（:229 mouseMoved 行命中 / selfCheck）
- Modify: `src/org/swelement/ui/AstFunnel.java`（:34 hoverIndex / selfCheck）
- Modify: `src/org/swelement/ui/AstSankey.java`（:70 布局缓存 / :83 hoverNode / selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstGantt.addTaskClickListener(BiConsumer<Integer,Integer>)`；`AstTimeline.addItemClickListener(Consumer<Integer>)`；`AstFunnel.addStageClickListener(Consumer<Integer>)`；`AstSankey.addNodeClickListener(Consumer<String>)`+`addLinkClickListener(Consumer<SankeyData.Link>)`

- [ ] **Step 1: 典范件——AstFunnel（最简，hoverIndex 直用）**

四件套+分派（mouseReleased 左键无拖拽+hoverIndex>=0→派发段序）。注意本件既有 mouseMoved/exited 同 adapter 双注册（:43 注释）——分派挂同一 adapter。钉：梯形段中心 Robot click→段序断言；段间空白→不派发。
Run: `java -ea -cp "out;lib/*" org.swelement.ui.AstFunnel` → OK

- [ ] **Step 2: AstGantt（行+行内条）**

`addTaskClickListener(BiConsumer<Integer,Integer>)`：命中判定复用 :612 段 hoverRow/hoverBar 逻辑（抽出或直调——读该段几何来源对齐）；分派 (hoverRow,hoverBar)。**仲裁例外**：Gantt 有拖拽平移（domain 拖拽——:66 越界钳制段），拖拽距离≥4px 不派发。钉：条体中心 click→(行,条) 断言；轨道空白处→不派发；水平拖拽后 release→不派发。

- [ ] **Step 3: AstTimeline（条目序）**

`addItemClickListener(Consumer<Integer>)`：命中= :229 mouseMoved 行命中同几何（截断 hover 气泡逻辑不动——气泡触发是 hover 语义，点击另走 mouseReleased）。钉：条目 click→序号断言；行间空隙→不派发。

- [ ] **Step 4: AstSankey（node+link 双监听器）**

`addNodeClickListener(Consumer<String>)/addLinkClickListener(Consumer<SankeyData.Link>)`：命中测试复用 :43 命中测试+布局缓存（hoverNode :83 为节点侧；连线命中读 hover 连线判定段）。节点命中优先于连线（重叠时）。钉：节点 Robot click→节点名断言；连线中点 click→Link 断言（src/dst/值）；空白→不派发。

- [ ] **Step 5: 四件回归+门禁+Commit**

Run: 四件 selfCheck OK → `cmd //c run-checks.bat` 全绿
```bash
git add src/org/swelement/ui/AstGantt.java src/org/swelement/ui/AstTimeline.java src/org/swelement/ui/AstFunnel.java src/org/swelement/ui/AstSankey.java
git commit -m "feat(ui): W6-T3——流程序件点击回调四件（Gantt 任务条(行,条序)+Timeline 条目+Funnel 段+Sankey 节点/流向双监听器；拖拽仲裁=Gantt domain 平移不派发；Robot 钉四组）"
```

---

### Task 4: 面板与散件 6——AlarmPanel/Carousel/StyledLabel/Notification/Tabs/Steps 接线

**Files:**
- Modify: `src/org/swelement/ui/AstAlarmPanel.java`（:120 ROW_H / :63-65 mousePressed 确认区 / selfCheck）
- Modify: `src/org/swelement/ui/AstCarousel.java`（:94 hoverPaused / 箭头与指示点既有手势 / selfCheck）
- Modify: `src/org/swelement/ui/AstStyledLabel.java`（:81 StyleRange / computeRuns 包私有 / selfCheck）
- Modify: `src/org/swelement/ui/AstNotification.java`（:126-168 show 三 overload / :538 mousePressed / selfCheck）
- Modify: `src/org/swelement/ui/AstTabs.java`（:29 addChangeListener / :75 closeListeners / :167 mousePressed / selfCheck）
- Modify: `src/org/swelement/ui/AstSteps.java`（:109-112 已有多播字段 / :163 mousePressed 派发式 / selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstAlarmPanel.addRowClickListener(Consumer<Integer>)`；`AstCarousel.addSlideClickListener(Consumer<Integer>)`；`AstStyledLabel.getCharIndexAt(Point)`+`addRangeClickListener(BiConsumer<Integer,StyleRange>)`；`AstNotification.show(owner,type,title,message,durationMs,pos,Runnable)`；`AstTabs.addTabClickListener(Consumer<Integer>)`

- [ ] **Step 1: AstAlarmPanel——行点击（确认区除外）**

四件套 `addRowClickListener(Consumer<Integer>)`；分派挂既有 mousePressed 同 adapter 的 mouseReleased（行序=点击 y 除以 ROW_H 换算——读滚动视口偏移换算）；**行右缘确认按钮区不派发**（:63-65 既有 mousePressed 命中判定优先——确认按钮行为不动）。钉：行体 click→行序断言；确认按钮区 click→不派发行点击（确认语义照旧）；滚动后换算仍准。

- [ ] **Step 2: AstCarousel——幻灯片点击（箭头/指示点除外）**

四件套 `addSlideClickListener(Consumer<Integer>)`；分派 mouseReleased 左键+无拖拽+非箭头 rect+非指示点 rect（既有手势区几何读 paint 段缓存）；派发当前张序。钉：slide 主体 click→张序断言；左/右箭头区 click→不派发（切页语义照旧）；指示点区→不派发。

- [ ] **Step 3: AstStyledLabel——字符定位+范围点击（审计 P1）**

①`public int getCharIndexAt(java.awt.Point p)`：包装包私有 computeRuns/fontFor 的分段几何（返回字符下标；未命中返回 -1）。②`addRangeClickListener(BiConsumer<Integer, StyleRange>)` 四件套：分派=click→getCharIndexAt→落 StyleRange 起止区间内→派发 (字符序, 该范围对象)（StyleRange 已 public :81——读其起止字段名对齐）。钉：已知范围文字中点 Robot click→断言范围与字符序；范围外普通文字→不派发。

- [ ] **Step 4: AstNotification——onClick overload（审计 P1）**

追加第 7 参 overload：`public static void show(Window owner, NotificationType type, String title, String message, int durationMs, Position pos, Runnable onClick)`——委托既有 6 参实现（:168）构造卡片后挂正文点击：卡片 mousePressed（:538 既有命中区排除关闭按钮）→`onClick.run()`+关卡。关闭按钮/超时→不回调。既有 3 签名零改动。钉：show 带 onClick→Robot click 卡片正文→断言 run 且卡片关；click 关闭按钮→不 run；超时自然关→不 run。

- [ ] **Step 5: AstTabs——changeListener 核实+tab-click**

①核实 `addChangeListener`（:29 javadoc 宣称）真接线：注册 ChangeListener→程序化 setSelectedIndex→断言收到；若未接线（同 Steps 型缺陷）补接线+钉。②四件套 `addTabClickListener(Consumer<Integer>)`：表头 mousePressed（:167）命中 tab 序→（release 派发，左键）→派发页序（含重复点当前页）。closeListeners 强引用存量不动。钉：点表头→页序断言；重复点当前页→仍派发；关闭 ×区→不派发页点击（关闭语义照旧）。

- [ ] **Step 6: AstSteps——接线修复（诊断死链）**

审计「有 API 未接线实测 0 次」：多播字段+注册在（:109-112）、mousePressed 派发式在（:160-163 注释称 Breadcrumb 同式）——**先诊断哪一环死**（注册→命中→fire 三段探针：注册后 Robot click 节点区，观察 hits；读 fire 调用是否遗漏/命中几何是否失效），修死链（可能=fire 未接多播/命中矩形缓存陈旧/事件掩码问题）。钉：节点 Robot click→序号断言；连接线/标签间隙→不派发。**不加新 API**。

- [ ] **Step 7: 六件回归+门禁+Commit**

Run: 六件 selfCheck OK → `cmd //c run-checks.bat` 全绿
```bash
git add src/org/swelement/ui/AstAlarmPanel.java src/org/swelement/ui/AstCarousel.java src/org/swelement/ui/AstStyledLabel.java src/org/swelement/ui/AstNotification.java src/org/swelement/ui/AstTabs.java src/org/swelement/ui/AstSteps.java
git commit -m "feat(ui): W6-T4——面板与散件点击回调六件（AlarmPanel 行(确认区除外)/Carousel 幻灯片(箭头指示点除外)/StyledLabel getCharIndexAt+范围点击/Notification onClick overload/Tabs tab-click+change 核实/Steps 接线修复；Robot 钉六组）"
```

---

### Task 5: 交付面收口——demo/docs/offline/CHANGELOG/门禁

**Files:**
- Modify: `src/org/swelement/demo/showcase/ChartPages.java`（图表族集中演示页）
- Modify: 独立件各自所在 demo 页（DataPages/OtherPages/NavPages/FeedbackPages 等——按组件注册位置）
- Modify: `docs/components/` 18+ 篇（bar-chart/line-chart/pie-chart/scatter-chart/radar-chart/waterfall-chart/funnel/sankey/treemap/heatmap/wafer-map/gantt/timeline/alarm-panel/carousel/styled-label/notification/tabs/steps 等实际篇名以目录为准）
- Modify: `docs/offline.html`（手工维护同步）
- Modify: `CHANGELOG.md`（[未发布] 空段置顶+feat 条目）
- Test: 全量门禁（DocSnippetCheck/CatalogGen/SampleCodeCheck 自动校验）

**Interfaces:**
- Consumes: T1-T4 全部新 API（签名见各任务 Produces）

- [ ] **Step 1: demo 实景**

图表族：ChartPages 新增一节「点击回调」——两系列图表注册 `addChartClickListener`（**强持有**——页面级字段或 putClientProperty 挂事件源，Wave4 A1 纪律形态），点击命中→demo 页状态标签显示「类目 i 系列 j」。独立件+散件：各自注册页并入一处实景（同样强持有纪律）。SampleCodeCheck 会校验 demo 可编译运行。

- [ ] **Step 2: docs/components 18+ 篇事件节**

每篇补「事件」节：新 API 签名+最小示例（示例须真编译——DocSnippetCheck 逐段编译）+A5 持有纪律句。篇名以 `docs/components/` 实际目录为准（`ls docs/components/`）。

- [ ] **Step 3: offline.html 全量模式扫描同步**

手工更新 offline.html 各组件段的 API 表与示例（新增 add*ClickListener 行与示例）；收口验证用**全量模式扫描**（Wave4 幽灵 API 教训）：

```bash
grep -o 'set[A-Za-z]*Listener\|add[A-Za-z]*Listener' docs/offline.html | sort -u > /tmp/offline-names.txt
grep -rho 'set[A-Za-z]*Listener\|add[A-Za-z]*Listener' src/org/swelement --include="*.java" | sort -u > /tmp/src-names.txt
# offline 中每个监听 API 名必须存在于 src（幽灵即红）；反向抽查新 API 名确已入 offline
```

- [ ] **Step 4: CHANGELOG**

顶部新建空段 `## [未发布]`（补 Wave5 遗留 minor——转正后未留空段）+ 其下本波 feat 条目（18 件 API 清单+Steps/Tabs 接线修复+基类手势仲裁说明；措辞随段内先例）。

- [ ] **Step 5: 全量门禁+Commit**

Run: `cmd //c run-checks.bat` 全绿（223+ 项——报告实际数）
```bash
git add src/org/swelement/demo/ docs/components/ docs/offline.html CHANGELOG.md
git commit -m "docs(ui,demo): W6-T5——批次 B 点击回调族交付面（demo 18 处实景强持有/docs 18+ 篇事件节编译校验/offline 全量模式扫描同步/CHANGELOG [未发布] 段重建+feat 条目）"
```
