# Wave11 批次 E1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 批次 E1 收官——导出族 4+getters ≈20+键盘可达性 7+事件族 4，随后发布 1.14.0（审计主线批次 A-E 至此全交付）。

**Architecture:** 导出族复用既有 exportPng 绘制路径离屏渲染；getters 纯读回零逻辑；键盘族覆写基类钩子/提公开口/移植 ContextMenu 键盘导航；事件族 A5 弱引用多播（Wave6 纪律）。

**Tech Stack:** Java 8 Swing / selfCheck 钉（Robot 合成键+模型断言）。

**Spec:** `docs/superpowers/specs/2026-11-14-e-export-getters-kbd-design.md`

## Global Constraints

- 纯新增 API 零破坏；键盘激活「无响应→派发」与闭合态展开均为审计定缺陷修复口径
- A5 弱引用多播+javadoc 持有纪律句（新事件口全部）；越界 IOOBE/null IAE 随各件既有先例
- RED=编译红（钉先加→build.bat 记录首错→实现→转绿）；**变异日志落盘**（AssertionError 原文+md5 与 green 互异）；探针不入库
- Robot 键盘钉沿用停泊纪律（AstChart selfCheckParkCursor 先例）；offline 扫描用 **Python 字节精确口径**（W9 教训——勿用 MSYS grep -o）
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- 分支 `feat/e-export-getters-kbd`；提交信息中文随库内先例

---

### Task 1: 导出族 4 + getters ≈20（机械批量）

**Files:**
- Modify: `src/org/swelement/ui/AstBarcode.java`（exportPng :310 邻区/selfCheck）
- Modify: `src/org/swelement/ui/AstQrCode.java`（exportPng :819 邻区/selfCheck）
- Modify: 15 个 getter 目标件（spec §1 getters 清单逐件——Timeline/KpiBoard/ListPage/MasterDetailView/CrudPage/ToolLifeView/WorkOrderReportPage/ApprovalView/ScheduleBoard/Slider/Split/Section/Grid/WaferMap）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstBarcode.toImage()/toImage(int)/static isEncodable(String)`；`AstQrCode.toImage()/toImage(int)/static canEncode(String)`；spec §1 getters 清单全部签名——T3 文档引用面。

- [ ] **Step 1: RED——钉先加（编译红）**

导出族钉（两件同构）：

```java
// W11 导出族钉：toImage 离屏渲染免临时文件+isEncodable 边界
{
    AstBarcode bc = new AstBarcode("W11-001");
    java.awt.image.BufferedImage img = bc.toImage();
    assert img != null && img.getWidth() > 0 && img.getHeight() > 0 : "toImage 非空尺寸";
    java.awt.image.BufferedImage scaled = bc.toImage(2);
    assert scaled.getWidth() == img.getWidth() * 2 : "scale 倍数";
    assert AstBarcode.isEncodable("W11-001") : "合法内容可编码";
    assert !AstBarcode.isEncodable("") && !AstBarcode.isEncodable(null) : "空/null 不可编码（false 不抛）";
    // QrCode 同构 + 超容量内容 canEncode==false（如 3000 字汉字——以 QR 容量上限实证取 fixture）
}
```

getters 钉：每件「写入→读回一致」两行式（如 `kpi.setKpis(list); assert kpi.getKpis().equals(快照)`）；ListPage 四槽「set 后 get 同引用/等值」；ScheduleBoard findOrder 命中/未命中 null；Slider getMin/getMax==构造值；Grid getColumns==setColumns 后值。逐件进各 selfCheck。

Run: `cmd //c build.bat` → 编译红记录各件首错。

- [ ] **Step 2: 实现**

导出族（AstBarcode 典范，QrCode 同构）：

```java
/** 离屏渲染当前条码（免临时文件——直接交打印/报表嵌入）。 */
public java.awt.image.BufferedImage toImage() { return toImage(1); }

/** 指定倍数离屏渲染。scale <1 抛 IAE。 */
public java.awt.image.BufferedImage toImage(int scale) {
    if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);
    /* 复用 exportPng 的离屏绘制段（抽共用私有 render(BufferedImage g 目标尺寸按 scale)）
       ——exportPng 改调共用段零行为变化 */
}

/** 内容是否可编码（空/null/非法字符 false 不抛）。 */
public static boolean isEncodable(String content) {
    /* try { 包私有 encode 校验; return true; } catch (IllegalArgumentException e) { return false; } */
}
```

getters：逐件读既有字段返回（集合类返回防御性快照——`new ArrayList<>(fields)` 或不可变 List；组件引用返回原引用——四槽 getter 与 CrudPage getTable 先例一致）。

- [ ] **Step 3: 转绿+变异抽查**

变异两处（落盘）：Barcode toImage 抽共用段后 exportPng 行为漂移检测（exportPng 输出与重构前同输入逐字节一致——临时文件 md5 对照）；任一 getter 误返回可变内部引用的防御性断言红。Run: 全件 selfCheck OK。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstBarcode.java src/org/swelement/ui/AstQrCode.java src/org/swelement/ui/AstTimeline.java src/org/swelement/composite/AstKpiBoard.java src/org/swelement/composite/AstListPage.java src/org/swelement/composite/AstMasterDetailView.java src/org/swelement/composite/AstCrudPage.java src/org/swelement/composite/AstToolLifeView.java src/org/swelement/composite/AstWorkOrderReportPage.java src/org/swelement/composite/AstApprovalView.java src/org/swelement/composite/AstScheduleBoard.java src/org/swelement/ui/AstSlider.java src/org/swelement/ui/AstSplit.java src/org/swelement/ui/AstSection.java src/org/swelement/ui/AstGrid.java src/org/swelement/ui/AstWaferMap.java
git commit -m "feat(ui,composite): W11-T1——导出族（Barcode/QrCode toImage 离屏+isEncodable/canEncode 校验）+getters 批量（Timeline/KpiBoard/ListPage 四槽/MasterDetail/CrudPage/ToolLife/WorkOrder/Approval/ScheduleBoard findOrder/Slider min·max/Split/Section/Grid/WaferMap counts·yield——读回快照/引用口径随先例）"
```
（实际文件以 `git status` 为准逐项 add。）

---

### Task 2: 键盘可达性 7

**Files:**
- Modify: `src/org/swelement/ui/AstCloseButton.java`（fireClicked 私有 :193/基类钩子）
- Modify: `src/org/swelement/ui/AstFloatButton.java`（fireClicked 私有 :150）
- Modify: `src/org/swelement/ui/AstBacktop.java`（backToTop 包私有 :158）
- Modify: `src/org/swelement/ui/AstSelect.java`（showPopup/hidePopup 私有 :1053/:1067/syncKbdBindings :1112）
- Modify: `src/org/swelement/ui/AstTreeSelect.java`（开合口/键位）
- Modify: `src/org/swelement/ui/AstDropdown.java`（弹层键盘导航——参照 AstContextMenu 既有实现）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: 三件 doClick 派发（CloseButton/FloatButton/Backtop——Backtop 另 `public void backToTop()`）；Select/TreeSelect 公开 `showPopup()/hidePopup()/isPopupVisible()`+闭合态展开键；Dropdown 弹层 ↑↓/Enter/Esc。

- [ ] **Step 1: RED——Robot 合成键钉**

每件：JFrame+pack 真窗（Wave6 纪律）→组件 requestFocusInWindow→Robot keyPress/keyRelease（VK_SPACE/VK_ENTER/VK_DOWN/VK_UP/VK_ESCAPE）→edtAwait 断言效果（监听计数/弹层可见态/选中项变化）。停泊纪律 finally。Run: `cmd //c build.bat` → 编译红（doClick 覆写/公开口不存在即编译红；键位行为钉为运行红——两序取一报告写明）。

- [ ] **Step 2: 实现**

| 件 | 修法 |
|---|---|
| CloseButton/FloatButton | 覆写基类钩子（AstInteractiveComponent :431 onActionPerformed/doClick 通道——读基类钩子名对齐）：钩子体内调既有 fireClicked（FloatButton 加 isEnabled 守卫） |
| Backtop | `backToTop()` public（包私有提公开）+同款钩子派发 |
| Select | 私有 showPopup/hidePopup 改 public（isPopupVisible 读弹层态补公开）；syncKbdBindings 键位装载扩到闭合态（Space/ENTER/DOWN→showPopup；弹层开时既有键位不变） |
| TreeSelect | 同款三口+闭合态开合键（结构对齐 Select） |
| Dropdown | 移植 AstContextMenu 键盘导航（读其 InputMap/ActionMap 装载段照抄形态）：弹层开时 ↑↓ 移高亮、ENTER 触发 action+收起、ESC 收起；弹层关闭键位不变 |

- [ ] **Step 3: 转绿+变异抽查**

变异两处（落盘）：Select 删闭合态键装载→闭合态展开钉红；Dropdown 删 ENTER 绑定→触发钉红。恢复复绿。Run: 六件 selfCheck OK。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstCloseButton.java src/org/swelement/ui/AstFloatButton.java src/org/swelement/ui/AstBacktop.java src/org/swelement/ui/AstSelect.java src/org/swelement/ui/AstTreeSelect.java src/org/swelement/ui/AstDropdown.java
git commit -m "feat(ui): W11-T2——键盘可达性七件（CloseButton/FloatButton/Backtop doClick 派发+backToTop 提公开/Select·TreeSelect 三口公开+闭合态展开键/Dropdown 弹层 ↑↓EnterEsc 移植 ContextMenu——键盘激活无响应系审计缺陷修复）"
```

---

### Task 3: 事件族 4 + 交付面

**Files:**
- Modify: `src/org/swelement/ui/AstCarousel.java`（goTo 通道汇入点）
- Modify: `src/org/swelement/ui/AstDropdown.java`（项列表区——T2 已触本文件，键位与动态项分层落）
- Modify: `src/org/swelement/ui/AstMentions.java`（Enter 提交）
- Modify: demo 键盘演示页+各件并入；`docs/components/` ≈15 篇；`docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1/T2 全部 Produces（文档引用面）
- Produces: `AstCarousel.addChangeListener(BiConsumer<Integer,Integer>)`；`AstDropdown.setItems(Item...)/addItem(Item)/removeItem(int)/setItemEnabled(int,boolean)`（Item 加 enabled 态）；`AstMentions.setSubmitListener(Consumer<String>)`。

- [ ] **Step 1: RED——三件事件口钉（编译红）+实现**

Carousel：A5 四件套（WeakListenerList）+goTo 成功切换后派发 (oldCur,newCur)——五路（箭头/指示点/键盘/滚轮/自动播放）均经 goTo（核实：next/prev/goTo 同通道则一处派发全覆盖；若有旁路逐处汇入）。钉：Robot/直接调 next() 断言回调对+强持有；A5 GC 反钉。
Dropdown 动态项：W10 ContextMenu 同款结构（项列表 remove+弹层重建；越界 IOOBE；Item 加 enabled 字段+渲染/触发守卫——禁用项不高亮不触发）。
Mentions：内层 JTextArea Enter/Ctrl+Enter→setSubmitListener 派发当前文本（A5 四件套；Shift+Enter 换行不触发——Element 惯例；javadoc 写死）。

- [ ] **Step 2: 交付面**

demo：键盘可达性集中页（可聚焦遍历+Space/Enter 激活演示）+三事件口各一景；docs ≈15 篇方法节（导出/getters/键盘/事件——实际篇名 `ls docs/components/`）+示例真编译+注释值实跑核对（W9 教训）；offline 同步+Python 扫描（幽灵=0+新名全入）；CHANGELOG [未发布] 条目（含键盘行为修复声明）。

- [ ] **Step 3: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git status --short   # 核对清单
git add <按清单逐项>
git commit -m "feat(ui,demo): W11-T3——事件族三件（Carousel 切换回调/Dropdown 动态项+Item 禁用/Mentions Enter 提交）+交付面（键盘演示页/docs≈15 篇/offline 扫描/CHANGELOG）"
```

---

### Task 4: 1.14.0 发布

**Files:**
- Modify: `pom.xml`（version/scm tag/api.diff.baseline）；`mcp-server/src/org/swelement/mcp/McpServer.java`（SERVER_VERSION）；`README.md`（坐标）；`CHANGELOG.md`（[未发布]→[1.14.0] 转正）
- Test: 全量门禁

**Interfaces:** 交付本体；tag `v1.14.0`。

- [ ] **Step 1: 五版本面齐**（1.13.0 先例 575fcaf 同款）：pom 三处→1.14.0/v1.14.0；SERVER_VERSION "1.14.0"；README 坐标 1.14.0。
- [ ] **Step 2: CHANGELOG 转正**：`[未发布]`→`[1.14.0] —— 2026-11-14`（段头「——」随全文先例）；W11 feat 条目已由 T3 落——确认置段内；既有条目零改动。
- [ ] **Step 3: 全量门禁 1 轮**（报告实际项数）。
- [ ] **Step 4: 提交+本地 annotated tag**（`git cat-file -t v1.13.0`=tag 已核先例）：

```bash
git add pom.xml CHANGELOG.md README.md mcp-server/src/org/swelement/mcp/McpServer.java
git commit -m "chore(release): 1.14.0——批次 E1 收官（导出族/getters/键盘可达性/事件族）——审计主线批次 A-E 全量转正"
git tag -a v1.14.0 -m "1.14.0：批次 E1——导出族+getters+键盘可达性+事件族；审计 A-E 主线收官"
```

版本面 grep 收口（五处全 1.14.0、版本面零 1.13.0 残留——历史段豁免）。**止于本地不 push**（集成阶段推送）。
