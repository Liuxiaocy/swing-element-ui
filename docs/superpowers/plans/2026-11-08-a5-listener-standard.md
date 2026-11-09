# A5 监听器注册规范统一 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 20 组件 25 槽位统一为 add/remove 弱引用多播（WeakListenerList）；旧 setter 保留原行为标 @Deprecated（分离双轨：legacy 槽先、多播后）；修复 Mentions 伪 add 与 Steps 未接线；规范三处落地。

**Architecture:** T1 定型配方（完整代码模板+全套断言含 GC 哨兵钉）；T2-T4 同形批量复制（配方+清单行+四断言）；T5 规范落地（guidelines 节+检查单+论文小节）+20 页文档+CHANGELOG+全量门禁。

**Tech Stack:** Java 8、Swing、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-08-a5-listener-standard-design.md`（执行者两份都要读）

## Global Constraints

- Java 8 语法；**配方以 T1 落地为冻结基准**——T2-T4 偏离配方须报告并等 controller 裁定。
- 旧 setter 原体**逐字保留**（含各自 null 行为：抛 IAE 的继续抛、直赋的继续直赋、清除的继续清——实施时逐个 grep 旧 setter 全文确认）。
- fire 顺序恒为 **legacy 槽先、多播列表后**；多播遍历 `snapshot()` 简单循环不 try/catch。
- add(null) IAE；remove(null)/未注册=无操作。
- `WeakListenerList` 用 `org.swelement.core.WeakListenerList`（javadoc 注明弱引用纪律：匿名 lambda 需保持外部引用）。
- selfCheck 新等待 `AwaitUtil.edtAwait`；RED 可为编译错或行为断言失败。
- 中途聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: 配方定型（InputNumber / Rate / Collapse / Mentions / Transfer）

**Files:**
- Modify: `src/org/swelement/ui/AstInputNumber.java`、`AstRate.java`、`AstCollapse.java`、`AstMentions.java`、`AstTransfer.java`

**Interfaces:**
- Produces（T2-T4 照抄的冻结配方，以 AstInputNumber 为模板）:

```java
// —— 字段区（旧字段旁新增）——
/** A5：值变化多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
private final org.swelement.core.WeakListenerList<java.util.function.Consumer<Double>> valueListeners =
        new org.swelement.core.WeakListenerList<java.util.function.Consumer<Double>>();

/** A5：注册值变化监听（多播，注册序触发）。null 抛 IAE。 */
public void addValueListener(java.util.function.Consumer<Double> l) {
    if (l == null) throw new IllegalArgumentException("listener must not be null");
    valueListeners.add(l);
}

/** A5：注销值变化监听。null/未注册无操作。 */
public void removeValueListener(java.util.function.Consumer<Double> l) { valueListeners.remove(l); }

// —— fire 点（原单 fire 行后追加多播行；legacy 行保留在前）——
if (valueListener != null) valueListener.accept(value);                       // legacy 槽先（原体）
for (java.util.function.Consumer<Double> l : valueListeners.snapshot()) l.accept(value);   // A5 多播

// —— 旧 setter（原体逐字保留 + 弃用标注）——
/**
 * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addValueListener} /
 *     {@link #removeValueListener}。
 */
@Deprecated
public void setValueListener(java.util.function.Consumer<Double> l) { /* 原体逐字 */ }
```

**锚点**（已核实）：InputNumber 字段:62/fire:322/setter:373；Rate 字段:33/fire:182/setter:252；Collapse 字段:33/fire:217/setter:208；Mentions 字段:52/fire:275/setter:123（**特例**：字段直接改 WeakListenerList，旧名变真追加+补 removeMentionListener——原体直赋语义按 spec §5.1 修复，javadoc 注明行为变化）；Transfer 字段:67/fire:625/setter:155。

- [ ] **Step 1: 写失败断言（RED）**

五件 selfCheck 各追加样板全套（以 InputNumber 为例；Consumer 类型随组件）：

```java
        // ---- A5：多播样板全套 ----
        // ① 双监听按注册序都触发
        final java.util.List<String> a5order = new java.util.ArrayList<String>();
        java.util.function.Consumer<Double> l1 = v -> a5order.add("一:" + v);
        java.util.function.Consumer<Double> l2 = v -> a5order.add("二:" + v);
        in.addValueListener(l1);
        in.addValueListener(l2);
        in.setValue(7d);   // 经 fire 点
        assert a5order.equals(java.util.Arrays.asList("一:7.0", "二:7.0")) : "双监听注册序触发";
        // ② 后注册不覆盖（A5 核心语义）
        // ③ remove 幂等：remove(l1) 后仅 l2；remove(null)/remove(未注册) 无异常无效果
        // ④ add(null) IAE
        // ⑤ 旧 setter 行为回归：setValueListener(l3) 后 fire → l3 收到且 l1/l2 仍在（legacy 先、多播后——顺序断言）；
        //    旧 setter 的 null 行为原样（该件现行为是什么就断言什么——实施时 grep 旧 setter 全文定）
        // ⑥ GC 哨兵钉（样板一条，InputNumber 上做）：
        //    独立方法注册匿名监听（无栈槽驻留）+ WeakReference 哨兵 → 断言哨兵出表（确认 GC 发生）
        //    → 再 fire → 收集器计数不增（弱引用失效）
```

Mentions 特例断言：`addMentionListener(a)` + `addMentionListener(b)` → 触发时**两者都收**（原为覆盖，行为修复钉）+ `removeMentionListener(a)` 后仅 b。

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat && for c in AstInputNumber AstRate AstCollapse AstMentions AstTransfer; do "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.$c; done
```
Expected: 编译错含 `addValueListener` 等（或五件全套断言失败）。

- [ ] **Step 3: 实现**（五件套配方；每件 fire 点/字段/setter 按「锚点」行号落位；旧 setter null 行为先 grep 确认再逐字保留）

- [ ] **Step 4: 编译 + 运行（GREEN，五件全跑）+ 消费方回归**

```bash
cmd //c build.bat && for c in AstInputNumber AstRate AstCollapse AstMentions AstTransfer; do java8 -ea -cp out org.swelement.ui.$c; done && java8 -ea -cp out org.swelement.ui.AstForm
```
（AstForm 用 InputNumber/Checkbox 等字段——回归。）

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/Ast{InputNumber,Rate,Collapse,Mentions,Transfer}.java
git commit -m "feat(ui): A5 监听器规范 T1 定型——InputNumber/Rate/Collapse/Transfer add/remove 弱引用多播+旧 setter 弃用保行为（legacy 先/多播后）；Mentions 伪 add 修复为真追加+remove；GC 哨兵钉样板"
```

---

### Task 2: Tree×3 / TreeSelect / ColorPicker / Cascader / DatePicker

**Files:**
- Modify: `src/org/swelement/ui/AstTree.java`、`AstTreeSelect.java`、`AstColorPicker.java`、`AstCascader.java`、`AstDatePicker.java`

**Interfaces:**
- Consumes: T1 冻结配方（WeakListenerList 多播 + legacy 双轨 + @Deprecated）
- Produces: 6 槽位（Tree 的 nodeClick:368/nodeDoubleClick:358/nodeToggle:379 三槽；TreeSelect selectionListener:158/fire:510；ColorPicker colorListener:129；Cascader selectionListener/fire :838/:864（A2 后 fire 点行号以文件为准）；DatePicker dateChangeListener:538）

- [ ] **Step 1: 写失败断言（RED）**——六槽位各跑标准四断言（双触发注册序/不覆盖/remove 幂等/null IAE）+ 旧 setter 回归（含各自 null 行为原样断言）。fire 触发方式用各组件既有自检范式（如 Tree 的 selectNode/clickNode 合成路径、Cascader setSelectedPath 程序路径不 fire——须走用户路径或既有合成点击范式；实施时对齐各文件既有触发用例）。
- [ ] **Step 2: RED 确认**（编译错或断言失败）
- [ ] **Step 3: 实现**（配方复制；Tree 三槽=三对字段+三对 add/remove+三 fire 点改造）
- [ ] **Step 4: GREEN 五件全跑 + 回归**（AstForm 含 Cascader/DatePicker/TreeSelect 字段场景、AstBomExplorerView 等 composite 消费方）
- [ ] **Step 5: Commit** — `feat(ui): A5 T2——Tree 三槽/TreeSelect/ColorPicker/Cascader/DatePicker 六槽位多播统一`

---

### Task 3: TimePicker / Calendar / Breadcrumb / SearchInput / ScanField

**Files:** 同构五件（`src/org/swelement/ui/` 下）

**Interfaces:** Consumes T1 配方；Produces 5 槽位（TimePicker:169、Calendar:180、Breadcrumb:205、SearchInput:98、ScanField:111——fire 点与 null 行为实施时 grep）。

步骤同 T2（四断言+旧 setter 回归+RED→GREEN→Commit `feat(ui): A5 T3——TimePicker/Calendar/Breadcrumb/SearchInput/ScanField 五槽位多播统一`）。ScanField 注意：扫码去重窗口/自动重聚焦语义不动，仅监听器通道多播化。

---

### Task 4: Gantt / AlarmPanel / Steps（含接线）/ Table×3（聚合）/ ShellPage

**Files:**
- Modify: `src/org/swelement/ui/AstGantt.java`、`AstAlarmPanel.java`、`AstSteps.java`、`AstTable.java`、`AstTableCore.java`、`src/org/swelement/composite/AstShellPage.java`

**Interfaces:** Consumes T1 配方；Produces:
- Gantt：add/removeScheduleListener（ScheduleListener 接口型；:322）
- AlarmPanel：add/removeAlarmListener（AlarmListener 接口三回调；:283）
- Steps：add/removeStepClickListener（:307）+ **接线修复**——加鼠标命中检测（点击点→步骤索引，几何按私有布局字段推算）派发 legacy+多播；旧 setter 从不触发改真触发（spec §5.1，断言合成点击触发且索引正确）
- Table：门面 add/removeRowClickListener/RowDoubleClickListener/PasteListener 三对——**仿 addCellEditListener 批一先例**：门面持 WeakListenerList，向内核单槽 setter（:669 等）转发一个桥接 lambda 扇出；内核单槽字段/语义不动
- ShellPage：add/removePageChangeListener（Consumer&lt;String&gt;）；旧 setOnPageChanged 保行为弃用（legacy 双轨）

步骤同 T2（各槽四断言+特例钉：Steps 点击真触发/索引正确；Table 三槽门面双监听都收且内核聚合点行为不变；ShellPage 翻页双监听）+ 消费方回归（AstCrudPage 用 setRowClickListener？grep 确认消费点全绿）。Commit `feat(ui,composite): A5 T4——Gantt/AlarmPanel/Steps 接线修复/Table 三槽聚合/ShellPage 多播统一`。

---

### Task 5: 规范落地 + 文档 + 全量门禁收口

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`、`docs/deep-dive/listener-lifecycle.md`、20 个组件文档页、docs/api 相关页（核对）、`CHANGELOG.md`

**Steps:**
1. guidelines 新增「监听器注册规范（A5）」节（事件类 add/remove 成对+WeakListenerList+add(null) IAE/remove 幂等；动作型单回调=setOnXxx；fire=legacy 先多播后）+ **新组件检查单加一行**（「监听器：事件类 add/remove 弱引用多播（A5 规范）」）。
2. listener-lifecycle 补「组件级注册规范（A5 统一）」小节（弱引用纪律/简单循环与全局隔离的分工收口/legacy 双轨兼容策略）。
3. 20 页方法表补 add/remove 对+旧 setter 弃用标注（签名以源码为准逐字核对）；docs/api 涉及页核对同步。
4. CHANGELOG `[未发布]` A5 条目（含 Mentions 追加语义修复与 Steps 接线修复两处行为变化）。
5. 验证：`cmd //c build.bat` + `java8 -cp out DocSnippetCheck .` + `cmd //c run-checks.bat` 全量（末行抄报告）。
6. Commit `docs(a5): 监听器注册规范三处落地+20 页文档+CHANGELOG；全量门禁绿收口`。

---

## Self-Review 记录

1. **Spec 覆盖**：§4.1 配方（T1）§4.2 清单 20 组件（T1-T4 全覆盖）§4.3 分组（一致）§4.4 规范三处（T5）§5.1 两处修复（T1 Mentions/T4 Steps）§8 断言分层（T1 全套/T2-T4 四断言/特例钉）§9（T5）§11 兼容——无缺口。
2. **占位符扫描**：T2-T4 为「配方+锚点+断言口径」的同形批量（配方代码在 T1 完整冻结）——各件 fire 点/null 行为标注「实施时 grep 定」，属防偏差护栏非占位。
3. **类型一致性**：add/remove 命名与 spec §4.2 表逐字一致；Consumer 类型随件；Table 聚合先例签名对齐 addCellEditListener。
4. **任务边界**：T1 定型（含 GC 钉）→T2/T3/T4 同形批（可独立验收）→T5 收口；每任务独立 GREEN 与提交。
