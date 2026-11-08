# A2 选择器禁用生效与级联回填 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 四选择器（DatePicker/TimePicker/Cascader/ColorPicker）setEnabled 真正生效（级联触发件+弹层门+禁用视觉）；DatePicker 日期禁用（setDisabledDate/min/max，五生效点）；Cascader 编辑回填（setSelectedPath(s)+setFormValue 替换语义回填）。连带修复 AstForm.setFieldEnabled 只读展示。

**Architecture:** T1 横切四件统一配方（覆写 setEnabled 级联+禁用瞬间收起+showXxx/toggle 入口门）；T2/T3 各自单文件深化（DatePicker 谓词单源五生效点；Cascader 标签路径匹配+替换语义回填）；T4 文档+全量门禁。

**Tech Stack:** Java 8、Swing、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-08-a2-picker-enablement-design.md`（执行者两份都要读）

## Global Constraints

- Java 8 语法；新增公开 API；§5.1 四处行为变化是 spec 钦定的修复方向。
- selfCheck 新等待一律 `AwaitUtil.edtAwait`；反条件 sleep 镜像同文件存量范式。
- 预期异常打印：单行、带消息、不打堆栈、不含异常类名。
- RED 证据可为「编译错误含新方法名」或行为型断言失败。
- 中途可聚焦 javac；提交前 `cmd //c build.bat` 全量成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: 四选择器 setEnabled 真正生效（横切配方）

**Files:**
- Modify: `src/org/swelement/ui/AstDatePicker.java`、`AstTimePicker.java`、`AstCascader.java`、`AstColorPicker.java`

**Interfaces:**
- Consumes: 各件 `private boolean open`（DatePicker:68 / TimePicker:74 / Cascader:151 / ColorPicker:63）、hide 方法（hideDatePicker:685 / hidePicker:260 / hideCascader:516 / hideColorPicker:195）、showXxx/toggle、DatePicker invoker（AstButton :64）、Cascader 内层 TriggerField、ColorPicker 内层触发框（:355 门所在组件）
- Produces: 四件覆写 `setEnabled(boolean)`；showXxx/toggle 入口门（后续 T2/T3 依赖「禁用下弹层不可开」语义）

- [ ] **Step 1: 写失败断言（RED）**

四件 selfCheck 尾部（各 `self-check OK` 行前）各追加「禁用四路」块。形态统一（以 DatePicker 为例，其余三件换方法名）：

```java
        // ---- A2：禁用四路 ----
        // ①程序开合被拦
        AstDatePicker dpA2 = new AstDatePicker();
        dpA2.setEnabled(false);
        dpA2.showDatePicker();
        assert !dpA2.isOpen() : "禁用下 showDatePicker 不应打开";
        dpA2.toggle();
        assert !dpA2.isOpen() : "禁用下 toggle 不应打开";
        // ②值设置照常（表单只读回填场景）
        dpA2.setDate(java.time.LocalDate.of(2026, 11, 8));
        assert dpA2.getDate() != null : "禁用下 setDate 应照常";
        dpA2.setEnabled(true);
        // ③④：开着弹层时禁用→自动收起；触发框点击被拦（EDT 可见窗，复用本文件既有弹层用例范式）
```

③④需可见窗与既有合成点击范式（各文件 selfCheck 已有 showXxx/点击探针——DatePicker :1297、TimePicker :913、Cascader :1189、ColorPicker :485 附近），断言：`setEnabled(false)` 后 `isOpen()==false`（开着→禁用即收起）；触发框合成点击/`invoker.doClick()` 后 `isOpen()==false`。TimePicker 无 invoker——对外层投递 MOUSE_PRESSED（:107 路径）后断言不开。

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat
for c in AstDatePicker AstTimePicker AstCascader AstColorPicker; do "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.$c; done
```
Expected: 四件「禁用下 showXxx 不应打开」断言失败（门不存在，弹层真开了）——行为型 RED。

- [ ] **Step 3: 实现（四件同配方）**

各件（以 DatePicker 为例）：

```java
    // ==================== A2：禁用生效 ====================

    /** A2：禁用级联触发框；禁用瞬间开着的弹层立即收起。值设置不受禁用影响（表单只读回填场景）。 */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        invoker.setEnabled(enabled);
        if (!enabled && open) hideDatePicker();
    }
```

showDatePicker/toggle 入口加门（原体不动，仅头部一行）：

```java
    public void showDatePicker() {
        if (!isEnabled()) return;   // A2：禁用门
        ...原体...
    }
    public void toggle() { if (!isEnabled()) return; ...原体... }
```

各件差异：TimePicker 无级联行（外层即触发框）；Cascader 级联 `TriggerField`（字段名以文件为准）+ hideCascader；ColorPicker 级联触发框 + hideColorPicker + **:355 门从内层 `isEnabled()` 改为 `AstColorPicker.this.isEnabled()`**（与级联双保险）。

- [ ] **Step 4: 编译 + 运行（GREEN，四件全跑）+ 全库 grep**

```bash
cmd //c build.bat && for c in AstDatePicker AstTimePicker AstCascader AstColorPicker AstForm AstDynamicForm; do java8 -ea -cp out org.swelement.ui.$c || java8 -ea -cp out org.swelement.composite.$c; done
```
（AstForm/AstDynamicForm 为 composite 包按实际调整；回归 setFieldEnabled 路径。）
另：全库 grep 四件 `setEnabled(` 调用点，确认无代码依赖「禁用仍可弹」（spec §11）。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDatePicker.java src/org/swelement/ui/AstTimePicker.java src/org/swelement/ui/AstCascader.java src/org/swelement/ui/AstColorPicker.java
git commit -m "feat(ui): 四选择器 setEnabled 真正生效——级联触发件+弹层开合门+禁用即收起；值设置不受禁用约束（表单只读回填）；ColorPicker 触发门改查外层"
```

---

### Task 2: DatePicker 日期禁用（setDisabledDate + min/max）

**Files:**
- Modify: `src/org/swelement/ui/AstDatePicker.java`

**Interfaces:**
- Consumes: T1 的禁用门；onDayClick(:772)、applyShortcut(:1170)、键盘 Enter(:617)、CalendarPanel 日格绘制（:1034-1090 区域，todayInk :1065）
- Produces: `setDisabledDate(Predicate<LocalDate>)` / `setMinDate(LocalDate)` / `setMaxDate(LocalDate)`；包私有 `boolean isDateDisabled(LocalDate)`

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 尾部追加八断言（spec §8）：

```java
        // ---- A2：日期禁用八断言 ----
        AstDatePicker dd = new AstDatePicker();
        dd.setDate(java.time.LocalDate.of(2026, 11, 8));
        dd.setDisabledDate(d -> d.isAfter(java.time.LocalDate.of(2026, 11, 10)));
        // ②禁用日点击 no-op（直接调 onDayClick——日格合成的既有范式 :1466）
        dd.onDayClick(java.time.LocalDate.of(2026, 11, 12), null);
        assert java.time.LocalDate.of(2026, 11, 8).equals(dd.getDate()) : "禁用日点击不应改值";
        // 正常日可选
        dd.onDayClick(java.time.LocalDate.of(2026, 11, 9), null);
        assert java.time.LocalDate.of(2026, 11, 9).equals(dd.getDate()) : "正常日应可选";
        // min/max 边界
        AstDatePicker dm = new AstDatePicker();
        dm.setMinDate(java.time.LocalDate.of(2026, 11, 5));
        assert !dm.isDateDisabledPublic(java.time.LocalDate.of(2026, 11, 5)) : "min 当天应可选";
        // （isDateDisabled 为包私有——selfCheck 同类静态可直访，用 dm.isDateDisabled(...) 即可，勿造 Public 别名）
        // null 清除
        dm.setDisabledDate(null);
        assert !dm.isDateDisabled(java.time.LocalDate.of(2026, 11, 1)) : "清除后恢复";
        // 快捷拦截（applyShortcut 落禁用日 → 不应用）——构造 DateShortcut 落到禁用日的用例（以文件既有 DateShortcut API 为准）
        // 今天被禁时 footer no-op、键盘 Enter 落禁用日 no-op——各以 :617/:1131 既有范式合成
        // ①渲染采样：禁用日文字色 == textRegular（禁用口径）、正常日 != 该色——离屏 paint 采样（文件既有离屏采样范式）
        // AA：assertContrast(textRegular, 面板底, "AstDatePicker 禁用日")
```

（①③-⑦ 各断言以本文件既有探针范式展开——日格点击 :1466 直接调 onDayClick、footer/键盘合成按 :617/:1131 链路；渲染采样用文件内既有离屏 paint 手法。）

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstDatePicker
```
Expected: 编译错含 `setDisabledDate`。

- [ ] **Step 3: 实现**

```java
    // ==================== A2：日期禁用 ====================

    /** 日期禁用谓词（单一状态源；null = 无禁用）。绘制与点击时同步调用——勿做耗时操作。 */
    private Predicate<LocalDate> disabledDatePredicate;

    /**
     * 设置日期禁用谓词：返回 true 的日期不可选（渲染禁用文字 + 点击/今天/快捷/键盘 Enter 全拦截；
     * 键盘导航可路过不可选定）。传 null 清除。注：setMinDate/setMaxDate 便捷重载会覆盖本谓词（组合式）。
     */
    public void setDisabledDate(Predicate<LocalDate> p) { this.disabledDatePredicate = p; repaintPanels(); }

    /** 便捷重载：等价 setDisabledDate(d -> d.isBefore(min) || d.isAfter(max))；null 边界不限。覆盖既有谓词。 */
    public void setMinDate(LocalDate min) { applyRange(min, maxBound); }
    public void setMaxDate(LocalDate max) { applyRange(minBound, max); }
```

（实现形态自定：minBound/maxBound 两个字段 + applyRange 组合出谓词写入 disabledDatePredicate——**单一状态源**，spec §4.2。）生效点五处：
1. `isDateDisabled(LocalDate d)`（包私有）：`disabledDatePredicate != null && disabledDatePredicate.test(d)`；
2. onDayClick 头部：`if (isDateDisabled(clicked)) return;`（footer 今天与键盘 Enter 经此门自动覆盖）；
3. applyShortcut 头部：落点（单值=快捷目标日；区间=起止两端）含禁用日 → return；
4. CalendarPanel 日格绘制分支：禁用日文字用 `theme().getTextRegular()`（AstButton 禁用口径；不特殊底色）——绘制点在 :1034-1090 的选中/今日分支**之前**判定；
5. `repaintPanels()`：设置谓词后刷新已渲染面板（实现自定：重挂弹层或 repaint 现有 CalendarPanel）。

区间模式：起止各自过 isDateDisabled（经②门天然成立）。已 setDate 的禁用值不回退。

- [ ] **Step 4: 编译 + 运行（GREEN）+ 回归**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstDatePicker && java8 -ea -cp out org.swelement.composite.AstFormDialog
```
（FormDialog 含 DatePicker 字段的分步/回填用例若存在则一并回归。）

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDatePicker.java
git commit -m "feat(ui): AstDatePicker 日期禁用——setDisabledDate/setMinDate/setMaxDate（单一谓词源，便捷重载覆盖组合）；五生效点：日格禁用文字/点击门/今天/快捷/键盘 Enter；导航可路过不可选定；AA 断言"
```

---

### Task 3: Cascader 回填（setSelectedPath(s) + setFormValue 真回填）

**Files:**
- Modify: `src/org/swelement/ui/AstCascader.java`

**Interfaces:**
- Consumes: T1 禁用门；`rootOptions`(:109)、`Option`(:64，getChildren :98；标签访问器以文件为准)、`selectedPath`(:136)、`checkedLeaves`(LinkedHashSet :118)、clear() 刷新链(:540-548)、getFormValue(:553-564)
- Produces: `boolean setSelectedPath(List<String>)` / `boolean setSelectedPaths(List<List<String>>)`；setFormValue 替换语义真回填（程序写值不广播 selectionListener——与 setDate/clear 家族口径一致，javadoc 写明）

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 尾部追加九断言（spec §8；选项树复用本文件既有三级树「广东/广州/天河区…」）：

```java
        // ---- A2：回填九断言 ----
        AstCascader rc = new AstCascader(rootSample());   // 以文件既有样例树构造范式为准
        java.util.List<String> p1 = java.util.Arrays.asList("广东", "广州", "天河区");
        assert rc.setSelectedPath(p1) : "单选命中";
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "命中后 getFormValue";
        assert !rc.setSelectedPath(java.util.Arrays.asList("广东", "不存在")) : "未命中返回 false";
        assert "广东 / 广州 / 天河区".equals(rc.getFormValue()) : "未命中状态不变";
        // 模式 IAE ×2
        // setFormValue 替换语义：rc.setFormValue("广东 / 广州 / 越秀区") → getFormValue 相应变化；
        // rc.setFormValue("无效 / 路径") → 变空（清空+无命中）；rc.setFormValue("") → 空
        // 往返恒等 ×2（单选；多选构造 mc：setSelectedPaths 两条→getFormValue→setFormValue→相等）
        // 多选部分命中：两条中一条有效→true 且仅命中那条在选
        // AstForm 联动：AstForm.addField("地区", cascader) → setFieldEnabled(false) → setFormValue 回填成功 + showCascader 不开（T1 门）
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstCascader
```
Expected: 编译错含 `setSelectedPath`。

- [ ] **Step 3: 实现**

```java
    // ==================== A2：编辑回填 ====================

    /** 按标签路径从根逐级 equals 匹配定位 Option 链；未命中返回 null。 */
    private java.util.List<Option> matchPath(java.util.List<String> labels) {
        java.util.List<Option> chain = new java.util.ArrayList<Option>();
        java.util.List<Option> level = rootOptions;
        for (String label : labels) {
            Option hit = null;
            for (Option o : level) if (label.equals(o.getLabel())) { hit = o; break; }   // 标签访问器以文件为准
            if (hit == null) return null;
            chain.add(hit);
            level = hit.getChildren();
        }
        return chain;
    }

    /** 单选回填：整条命中→选中并 true；未命中→状态不变 false。仅单选模式（多选 IAE）。程序写值不广播 selectionListener。 */
    public boolean setSelectedPath(java.util.List<String> labels) {
        if (labels == null) throw new IllegalArgumentException("labels must not be null");
        if (multiple) throw new IllegalArgumentException("单选回填仅单选模式——多选用 setSelectedPaths");
        java.util.List<Option> chain = matchPath(labels);
        if (chain == null || chain.isEmpty()) return false;
        selectedPath.clear();
        selectedPath.addAll(chain);
        updateInvokerText();
        if (open) { rebuildColumns(); updatePopupSize(); popup.relayout(); }
        repaint();
        return true;
    }

    /** 多选回填：逐条路径匹配到叶，命中至少一条→true（未命中的路径忽略）。仅多选模式（单选 IAE）。 */
    public boolean setSelectedPaths(java.util.List<java.util.List<String>> paths) {
        if (paths == null) throw new IllegalArgumentException("paths must not be null");
        if (!multiple) throw new IllegalArgumentException("多选回填仅多选模式——单选用 setSelectedPath");
        checkedLeaves.clear();
        boolean any = false;
        for (java.util.List<String> labels : paths) {
            java.util.List<Option> chain = matchPath(labels);
            if (chain != null && !chain.isEmpty() && !chain.get(chain.size() - 1).getChildren().isEmpty()
                    ? false : chain != null && !chain.isEmpty()) { /* 见下：叶判定按库内多选口径 */ }
            if (chain != null && !chain.isEmpty()) { checkedLeaves.add(chain.get(chain.size() - 1)); any = true; }
        }
        updateInvokerText();
        if (open) { rebuildColumns(); updatePopupSize(); popup.relayout(); }
        repaint();
        return any;
    }
```

**实现注意**：①`Option.getLabel()` 访问器以文件实际为准（可能为公有字段或 getter）；②多选「叶」的判定按库内多选既有口径（checkedLeaves 收叶节点——对照 :337 collectCheckedPaths 的叶语义；若库允许多选勾任意级则不强求叶，直接置末级 Option 并以 getSelectedPaths 往返为准）；③`popup`/`rebuildColumns`/`updatePopupSize` 的可达性以文件为准（clear() :540-548 同款调用链照抄）。

setFormValue 改造（:570 替换）：

```java
    /** A2：真回填（getFormValue 逆函数，替换语义——与 AstSelect 同款：先清后置命中项；空串/null 清空；未命中忽略不抛）。 */
    @Override public void setFormValue(String v) {
        if (v == null || v.isEmpty()) { clear(); return; }
        if (multiple) {
            java.util.List<java.util.List<String>> paths = new java.util.ArrayList<java.util.List<String>>();
            for (String tok : v.split(",")) {
                java.util.List<String> labels = new java.util.ArrayList<String>();
                for (String seg : tok.split("/")) if (!seg.trim().isEmpty()) labels.add(seg.trim());
                if (!labels.isEmpty()) paths.add(labels);
            }
            setSelectedPaths(paths);   // 替换语义：内部先 clear
        } else {
            java.util.List<String> labels = new java.util.ArrayList<String>();
            for (String seg : v.split(" / ")) if (!seg.trim().isEmpty()) labels.add(seg.trim());
            if (!setSelectedPath(labels)) { selectedPath.clear(); updateInvokerText(); repaint(); }   // 全未命中→空（替换语义）
        }
    }
```

**边界**：单选拆分符为 `" / "`（getFormValue 同款三字符）；多选标签内含 `/` 或 `,` 的场景不支持（javadoc 注明——标签含分隔符时用 setSelectedPath(s) 显式 API）。

- [ ] **Step 4: 编译 + 运行（GREEN）+ 回归**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstCascader && java8 -ea -cp out org.swelement.ui.AstForm && java8 -ea -cp out org.swelement.composite.AstFormDialog
```
（既有 :1255/:1332-1334 的 setFormValue-cleans 断言将**反向**——那两条是旧行为断言，按新语义改写为回填断言（属本任务范围，spec §5.1-3）；AstForm 联动一条新增。）

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstCascader.java
git commit -m "feat(ui): AstCascader 编辑回填——setSelectedPath(s) 标签路径匹配（模式 IAE/未命中不变）；setFormValue 从只清空改为真回填（替换语义对齐 AstSelect，往返恒等）；程序写值不广播"
```

---

### Task 4: 文档 + 全量门禁收口

**Files:**
- Modify: `docs/components/datepicker.md`、`timepicker.md`、`colorpicker.md`、`cascader.md`、docs/api 相关页（执行时核对选择器归属）、`CHANGELOG.md`

**Interfaces:**
- Consumes: T1-T3 最终 API 面（以源码为准逐字核对）

- [ ] **Step 1: 文档改动**

1. 四页方法表 + 小节：禁用行为（四路语义：开合全拦/值照常/禁用即收起）、DatePicker setDisabledDate/min/max（含「便捷重载覆盖谓词」）、Cascader setSelectedPath(s)/setFormValue 回填（含替换语义与分隔符限制、setFormValue 行为变化声明）。
2. docs/api 若有选择器参考页则同步（`grep -l AstDatePicker docs/api/`）。
3. CHANGELOG `[未发布]` 顶部：

```markdown
- **feat(ui): A2 选择器禁用生效与级联回填**：DatePicker/TimePicker/Cascader/ColorPicker `setEnabled` 真正生效——级联触发件+弹层开合门+禁用即收起，值设置不受禁用约束（AstForm.setFieldEnabled 只读展示连带修复；ColorPicker 触发门修正为查外层）；AstDatePicker 新增 `setDisabledDate(Predicate)`/`setMinDate`/`setMaxDate`（单一谓词源，五生效点：日格禁用文字/点击/今天/快捷/键盘 Enter，导航可路过不可选定）；AstCascader 新增 `setSelectedPath(s)` 标签路径回填（模式 IAE），`setFormValue` 从只清空改为真回填（替换语义对齐 AstSelect，往返恒等——AstForm 编辑回填/重置连带修复）。行为变化四处均属缺陷修复（禁用可弹/门查错对象/只清空回填）。兼容：全部新增 API。
```

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat && java8 -cp out DocSnippetCheck . && cd "D:/Program Files/code/swing-element-ui" && cmd //c run-checks.bat
```
Expected: DocSnippetCheck exit=0；run-checks 末行 `ALL n CHECKS PASSED`。任何红：修复后重跑全量。

- [ ] **Step 3: Commit**

```bash
git add docs/ CHANGELOG.md
git commit -m "docs(a2): 四选择器文档+CHANGELOG 同步——禁用语义/日期禁用/级联回填；全量门禁绿收口"
```

---

## Self-Review 记录

1. **Spec 覆盖**：§4.1（T1）§4.2（T2）§4.3（T3）§5.1-5.2（T1-T3 断言内）§6 AA（T2 断言）§7 零新增 §8（各 Step 1 + T4 全量）§9（T4）§10 无 §11（T1 Step 4 grep）§12（T4 收口）——无缺口。
2. **占位符扫描**：T2 Step 1 的①③-⑦以「文件既有范式展开」指引（代码骨架+锚点完整，展开属实现细节）；T3 Step 3 的实现注意三条（访问器/叶判定/popup 可达性）均为「以文件为准」的防偏差护栏，非占位。无 TBD。
3. **类型一致性**：setDisabledDate(Predicate<LocalDate>)/setSelectedPath(List<String>)→boolean/setSelectedPaths(List<List<String>>)→boolean 与 spec §4.2/4.3 一致；isDateDisabled 包私有供 selfCheck 同类直访；setFormValue 签名不变（行为变化）。
4. **任务边界**：T1 横切四件（同配方一批）→T2/T3 各单文件（可独立验收）→T4 收口；T3 依赖 T1 的禁用门（AstForm 联动断言）；每任务独立 GREEN 与提交。
