# Wave7 批次 B 实时数据流/增量更新族 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 13 件增量更新 API——图表监控核心 6 件+组合层 7 件，两处深水（ControlChart 缓存陷阱封闭/Sparkline tween 绕开）。

**Architecture:** 每件在既有 bulk 灌入口旁补增量口（append/单点更新/单件增删），模型更新后触发该件既有 rebuild/repaint 路径；Sparkline append 绕开 tween 通道；ControlChart 封闭基类 appendData 误用。

**Tech Stack:** Java 8 Swing / selfCheck 钉（含 Robot 与纯模型断言两类先例）。

**Spec:** `docs/superpowers/specs/2026-11-12-b-live-data-design.md`

## Global Constraints

- 纯新增 API 零破坏；KpiBoard「count-up 从当前值起步」为缺陷修复口径
- Java 8 语法；每件 selfCheck 钉（先红后绿——新 API 未实现时编译红或断言红均可，报告写明取序）；探针不入库
- 边界口径：越界 IOOBE / maxPoints<1 与 maxSamples<1 IAE / 未命中 title·deviceId no-op / 未命中 label·remove 根节点 IAE（各件按 spec 表）
- Robot 钉沿用 Wave6 纪律：**selfCheckParkCursor 停泊**（AstChart ⑬ helper；非继承件按 AstHeatmap 同款自实现）；本波多为纯模型断言钉（无点击面），涉及 UI 交互验证才用 Robot
- 门禁 `cmd //c run-checks.bat`（RETRY 后 PASS 合格）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻两个 org.swelement.mcp.McpServer 绝不可杀）
- 分支 `feat/b-live-data`（自 main@d3dbeac）；提交信息中文随库内先例

---

### Task 1: 图表监控核心 6 件

**Files:**
- Modify: `src/org/swelement/ui/AstSparkline.java`（setValues :54 区域/字段区/selfCheck）
- Modify: `src/org/swelement/ui/AstControlChart.java`（setSamples :220 区域/selfCheck；基类 appendData AstChart.java:459 陷阱封闭）
- Modify: `src/org/swelement/composite/AstKpiBoard.java`（setKpis :138/rebuild :152/selfCheck）
- Modify: `src/org/swelement/composite/AstToolLifeView.java`（setTools :216/selfCheck）
- Modify: `src/org/swelement/ui/AstHeatmap.java`（selfCheck——setValue 落数据模型侧）
- Modify: `src/org/swelement/ui/AstWaferMap.java`（selfCheck——setDieCode 落模型+图例计数）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstSparkline.appendValue(double)/setMaxPoints(int)`（默认 200）；`AstControlChart.appendSample(double)/setMaxSamples(int)`（默认 500）；`AstKpiBoard.updateKpi(String,double)`；`AstToolLifeView.updateUsage(ToolItem,int)`；`AstHeatmap.setValue(int,int,double)`；`AstWaferMap.setDieCode(int,int,int)`——T3 文档引用面。

- [ ] **Step 1: RED——六件 selfCheck 各加增量口钉**

每件在 selfCheck 加钉块（形态：调用新 API → 断言模型/视图/计数），此时编译红（API 不存在）即 RED 证据。钉要点（spec §1 验收列逐条）：

```java
// Sparkline：append 后尾部正确+超窗滑出+无 tween 通道启动
sp.appendValue(9.0);
assert sp.getValues()[sp.getValues().length - 1] == 9.0 : "尾部应为新值";
// 预填 maxPoints 个值再 append → 首部滑出（length 恒 maxPoints）
assert !sp.<tween 通道运行态可观测口> : "append 不得启动 tween 通道";   // 读 anim API（anim.isRunning("tween") 或同款），实施时以实际可观测口落定
// setMaxPoints(0) → IAE

// ControlChart：append 后控制限==窗口重算值
cc.appendSample(v);
assert Arrays.equals(cc.<控制限读取口>, <窗口内手动重算期望>) : "控制限应按窗口重算";
// 追加超 maxSamples → 窗口滑出（getSamples().length == maxSamples）
// appendData("x", 1.0) → 陷阱封闭（UOE 指引 appendSample——见 Step 2）
// appendSample(NaN) → IAE

// KpiBoard：updateKpi 仅目标卡动画从他卡当前值起步
kb.updateKpi("OEE", 88.0);
// 断言：目标卡数值终值 88.0；他卡动画未重启（读卡动画态或起值）；updateKpi("不存在", 1) → no-op（卡数与各卡值不变）

// ToolLife：updateUsage 后 getCountByStatus 与视图一致
// Heatmap：setValue(1,1,5.0) → 模型取值口==5.0；越界 setValue(-1,0,1) → IOOBE
// WaferMap：setDieCode 后旧类计数-1 新类+1（图例计数口）；越界 IOOBE
```

Run: `cmd //c build.bat`
Expected: 编译失败（六 API 不存在）——RED 记录各件首个编译错误。

- [ ] **Step 2: 实现六件**

①Sparkline（绕开 tween——setValues 的 `tweenFrom=displayed(); anim.go("tween",...)` 路径不走）：

```java
/** 滚动窗口上限（appendValue 超窗滑出；默认 200）。 */
private int maxPoints = 200;

/** 追加单值（实时滚动窗口：超 maxPoints 滑出首部；不启 tween 通道——滚动本身即连续性，插值反致整线抖动）。 */
public void appendValue(double v) {
    if (!Double.isNaN(v) && !Double.isInfinite(v)) {   // 非有限值跳过（setValues 同口径）
        double[] next = new double[values.length >= maxPoints ? maxPoints : values.length + 1];
        int src = values.length >= maxPoints ? 1 : 0;   // 超窗丢首部
        System.arraycopy(values, src, next, 0, next.length - 1);
        next[next.length - 1] = v;
        this.tweenFrom = null;   // 关键：清插值起点——displayed() 直读 values，无 tween 通道
        this.values = next;
        repaint();
    }
}

/** 设置滚动窗口上限。<1 抛 IAE。 */
public void setMaxPoints(int n) {
    if (n < 1) throw new IllegalArgumentException("maxPoints must be >= 1: " + n);
    this.maxPoints = n;
    // 现有超窗部分即刻滑出
    if (values.length > maxPoints) {
        this.tweenFrom = null;
        this.values = Arrays.copyOfRange(values, values.length - maxPoints, values.length);
        repaint();
    }
}
```

（`displayed()`/tweenFrom 语义读既有实现校准——若 displayed() 在 tweenFrom==null 时直读 values 则上述成立；否则按实际语义等价落位并在报告注明。）

②ControlChart：

```java
/** 滚动窗口上限（appendSample 超窗滑出；默认 500）。 */
private int maxSamples = 500;

/** 追加单样本（SPC 在线采样）：追加+超窗滑出+控制限按窗口重算（rebuild 全路径——窗口有界 O(窗口) 可接受）。 */
public void appendSample(double v) {
    if (!Double.isFinite(v)) throw new IllegalArgumentException("sample must be finite: " + v);
    java.util.List<Double> next = new java.util.ArrayList<Double>(
        (samples == null ? 0 : samples.length) + 1);
    if (samples != null) {
        int src = samples.length >= maxSamples ? 1 : 0;
        for (int i = src; i < samples.length; i++) next.add(samples[i]);
    }
    next.add(v);
    samples = new double[next.size()];
    for (int i = 0; i < next.size(); i++) samples[i] = next.get(i);
    rebuild();
    repaint();
}

/** 设置滚动窗口上限。<1 抛 IAE。 */
public void setMaxSamples(int n) { /* 同 setMaxPoints 形态：IAE+即刻滑出+rebuild */ }

/** 陷阱封闭（审计缺陷#9）：本组件不走类目数据模型——基类 appendData 会致缓存失真，禁止误用。 */
@Override
public void appendData(String category, double... values) {
    throw new UnsupportedOperationException(
        "AstControlChart 不走类目数据模型（appendData 会致控制限缓存失真）——请用 appendSample(double)");
}
```

（注意：appendSample 对「子组模式且样本不足 subgroupSize」**不抛**——setSamples 构造期防御是整批语义，append 是运行时逐步累积语义，rebuild 对短样本已有「控制限为空」降级；若读码发现 rebuild 对 <subgroupSize 会异常，则改为静默积累不 rebuild、满组才 rebuild——以实际语义为准并报告注明。）

③KpiBoard.updateKpi：按 title 在 specs 找卡（cards 列表同序），调卡片既有的值更新路径（读卡片类的 setValue/动画 API）——**从当前显示值起步**（若卡片动画只支持从 0 起步，则补「起点=当前显示值」重载或直设后动画——以卡片实际 API 为准，报告注明取法）；未命中 no-op。spec 引用的 specs/cards/rebuild 在 :138-152。

④ToolLifeView.updateUsage(ToolItem t, int used)：更新工具的 used（读 ToolItem 模型字段）+视图刷新（读 setTools 的刷新路径抽用）+getCountByStatus 同步断言。

⑤Heatmap.setValue(row,col,v)：落 AstHeatmapData 模型单格（读模型取值/设值方法——T2 Wave6 曾核对 getValueAt 同源）+repaint；越界 IOOBE（行列界以模型行列数为准）。

⑥WaferMap.setDieCode(row,col,code)：落 WaferMapData 单 die+**图例计数 rebucket**（读 setWaferData 的计数构建路径）+repaint；越界 IOOBE。

- [ ] **Step 3: 跑钉转绿+变异验证**

Run: `cmd //c build.bat && java -ea -cp "out;lib/*" org.swelement.ui.AstSparkline && java -ea -cp "out;lib/*" org.swelement.ui.AstControlChart && java -ea -cp "out;lib/*" org.swelement.composite.AstKpiBoard && java -ea -cp "out;lib/*" org.swelement.composite.AstToolLifeView && java -ea -cp "out;lib/*" org.swelement.ui.AstHeatmap && java -ea -cp "out;lib/*" org.swelement.ui.AstWaferMap`
Expected: 六件全 OK。变异抽查两处：Sparkline appendValue 删 `tweenFrom=null` 行→无 tween 断言应红；ControlChart appendSample 删窗口滑出→滑出钉应红；恢复后复绿。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstSparkline.java src/org/swelement/ui/AstControlChart.java src/org/swelement/ui/AstHeatmap.java src/org/swelement/ui/AstWaferMap.java src/org/swelement/composite/AstKpiBoard.java src/org/swelement/composite/AstToolLifeView.java
git commit -m "feat(ui,composite): W7-T1——图表监控核心六件增量更新口（Sparkline appendValue 绕开 tween+setMaxPoints/ControlChart appendSample 滚动窗口+appendData 陷阱封闭 UOE/KpiBoard updateKpi 单卡从当前值起步（缺陷修复）/ToolLife updateUsage/Heatmap setValue 单格/WaferMap setDieCode 单 die+图例计数迁移）"
```

---

### Task 2: 组合层 7 件

**Files:**
- Modify: `src/org/swelement/ui/AstTree.java`（setRoot :352/rebuildFlatRows :261 区域/selfCheck）
- Modify: `src/org/swelement/composite/AstDeviceMonitorView.java`（setDevices :172/setStatus :228/selfCheck）
- Modify: `src/org/swelement/ui/AstTransfer.java`（构造 :131/selfCheck）
- Modify: `src/org/swelement/composite/AstFilterBar.java`（构造 :182/FilterFieldSpec :84/selfCheck）
- Modify: `src/org/swelement/composite/AstScheduleBoard.java`（setOrders :229/selfCheck）
- Modify: `src/org/swelement/composite/AstAndonBoard.java`（setCalls :186/selfCheck）
- Modify: `src/org/swelement/composite/AstHandoverLog.java`（setEntries :298/selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstTree.appendChild(TreeNode,TreeNode)/removeNode(TreeNode)`；`AstDeviceMonitorView.removeDevice(String)`；`AstTransfer.setData(List<Item>)`；`AstFilterBar.setOptions(String,List<String>)`；`AstScheduleBoard.addOrder(WorkOrder)`；`AstAndonBoard.addCall(AndonCall)`；`AstHandoverLog.addEntry(HandoverEntry)`

- [ ] **Step 1: RED——七件 selfCheck 各加钉**

编译红即 RED（API 不存在）。钉要点：Tree appendChild 后 getRowCount 增+子层可见（展开态下）+展开状态按节点身份保留（先展开某节点→remove 其兄弟→仍展开）；removeNode 后行减；remove 根 IAE。DeviceMonitor removeDevice 后设备数减+未命中 no-op。Transfer setData 后两端列表内容==新集+选中清空（getSelectedKeys 空）。FilterBar setOptions 后 SELECT 选项==新集；当前值不在新集→回落首项+onParamsChanged 触发一次；label 未命中 IAE。ScheduleBoard addOrder 后工单可见+冲突布局仍正确（读 setOrders 的冲突语义对齐）。AndonBoard addCall 后呼叫入列+**onCallChanged 不触发**（计数回调次数断言）。HandoverLog addEntry 后条目入列+滚动到底（视口断言或条目可见断言——以可观测口为准）。

- [ ] **Step 2: 实现七件**

①Tree（模型变更→rebuildFlatRows+repaint；展开集按节点身份（TreeNode 引用或既有展开键口径——读 :261/:352 区域展开状态存储形态对齐）；removeNode 从父节点 children 移除（父不存在=根）→根 IAE）：

```java
/** 追加子节点（模型变更触发重建与重绘——运行时增删不必再 setRoot 同根绕路）。 */
public void appendChild(TreeNode parent, TreeNode child) {
    if (parent == null || child == null) throw new IllegalArgumentException("parent/child cannot be null");
    parent.addChild(child);   // 读 TreeNode 模型 addChild 签名对齐（:614 审计项）
    rebuildFlatRows();
    repaint();
}

/** 移除节点（含其子树）；根节点不可移除（IAE）。 */
public void removeNode(TreeNode n) {
    if (n == null) throw new IllegalArgumentException("node cannot be null");
    if (n == getRoot()) throw new IllegalArgumentException("cannot remove root");
    /* 从父节点 children 移除（遍历查找父；以既有模型结构为准）；清理该子树展开状态 */
    rebuildFlatRows();
    repaint();
}
```

②DeviceMonitor.removeDevice(id)：devices 列表移除+单卡片移除（读 setDevices 装配路径抽用）；未命中 no-op。
③Transfer.setData(items)：重建两端列表模型（读构造 :131 的装配逻辑抽成共用私有方法，构造与 setData 同源）；选中键清空+changeListener 不触发（程序灌入≠用户操作——与 Andon 同口径）。
④FilterBar.setOptions(label, options)：按 label 找字段（specs 遍历）；options 空/null IAE（FilterFieldSpec.options 同口径）；单字段控件重建（非整 bar）；当前值不在新集→回落首项+onParamsChanged.run() 一次；未命中 IAE。
⑤ScheduleBoard.addOrder(o)：orders 追加+单卡片入板（读 setOrders 装配路径）；冲突重叠布局语义与 setOrders 一致。
⑥AndonBoard.addCall(c)：calls 追加+单条入列；onCallChanged 不触发。
⑦HandoverLog.addEntry(e)：entries 追加+滚动到底。

- [ ] **Step 3: 转绿+变异抽查+门禁+Commit**

变异抽查：Tree appendChild 删 rebuildFlatRows 调用→行数钉红；Andon addCall 误触 onCallChanged→计数钉红；恢复复绿。Run: 七件 selfCheck 全 OK → `cmd //c run-checks.bat` 全绿。
```bash
git add src/org/swelement/ui/AstTree.java src/org/swelement/ui/AstTransfer.java src/org/swelement/composite/AstDeviceMonitorView.java src/org/swelement/composite/AstFilterBar.java src/org/swelement/composite/AstScheduleBoard.java src/org/swelement/composite/AstAndonBoard.java src/org/swelement/composite/AstHandoverLog.java
git commit -m "feat(ui,composite): W7-T2——组合层七件增量口（Tree appendChild/removeNode 触发重建+展开态保留/DeviceMonitor removeDevice/Transfer setData 重灌+选中清空/FilterBar setOptions 单字段重建+回落触发/ScheduleBoard addOrder/AndonBoard addCall 不触发回调/HandoverLog addEntry 滚动到底）"
```

---

### Task 3: 交付面收口

**Files:**
- Modify: demo 监控实景页（ChartPages 或 DataPages——按组件注册位置定）+各组合件所在页
- Modify: `docs/components/` 13 篇（sparkline/control-chart/kpi-board/tool-life-view/heatmap/wafer-map/tree/device-monitor-view/transfer/filter-bar/schedule-board/andon-board/handover-log——以目录实际篇名为准）
- Modify: `docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1/T2 全部新 API 签名（各任务 Produces）

- [ ] **Step 1: demo 实景**

监控实景：一页集中——`javax.swing.Timer`（500ms）推 `sparkline.appendValue(随机游走)`+`controlChart.appendSample(...)`（**Timer 的 ActionListener 持有组件字段——demo 页级强持有**）；组合件：Tree 增删按钮、KpiBoard 推送按钮、Transfer 异步 setData 等并入各页。i18n 新键走四源同步（AstMessages.java+三份 properties——AstMessages selfCheck 键集断言硬要求）。

- [ ] **Step 2: docs 13 篇+offline+CHANGELOG**

每篇补方法节（签名+最小示例+滚动窗口/陷阱封闭等语义注）；示例真编译（DocSnippetCheck）。offline.html 各组件段 API 表+示例同步；收口全量模式扫描（`grep -o 'set[A-Za-z]*\|add[A-Za-z]*\|append[A-Za-z]*\|update[A-Za-z]*' 两清单比对`——幽灵=0+13 新名全入；Wave4/W6 口径）。CHANGELOG [未发布] 段 feat 条目（六件+七件要点；KpiBoard 缺陷修复声明）。

- [ ] **Step 3: 全量门禁+Commit**

Run: `cmd //c run-checks.bat` 全绿（报告实际项数）。
```bash
git status --short   # 核对本任务实际触碰清单（demo/docs/offline/CHANGELOG/AstMessages.java+三份 properties）
git add <按 status 清单逐项>
git commit -m "docs(ui,demo): W7-T3——实时数据流族交付面（demo 监控实景 Timer 推送+组合件并入各页/docs 13 篇方法节编译校验/offline 全量扫描同步/CHANGELOG feat 条目）"
```
（i18n 资源三份 properties 的真实路径实施时以 `git status` 为准——禁 `git add -A` 兜底。）
