# 审核报告 P1 缺陷修复实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复系统审核发现的 11 项 P1 缺陷中的 10 项（#8 暗色硬编码整体根治依赖 map token 层，留待下一计划；其快速项 AstInput 禁用边框在本计划 T7 处理）。

**Architecture:** 全部为局部改动，不动既有公共 API 语义（T8 新增 addRows 为纯增量 API）。每项缺陷遵循项目自检范式：先改/加 `-ea` 自检断言（RED），再实现（GREEN），最后全量门禁回归。

**Tech Stack:** Java 8（Swing）、项目自研 selfCheck 体系（每个类 main + `java -ea` 断言）、run-checks.bat 门禁。

**Spec:** 审核报告（本轮会话产出）+ `docs/superpowers/specs/component-design-guidelines.md`（对比度与自检规范）。

## Global Constraints

- JDK 1.8 定向：编译 `cmd //c build.bat`（自动用 `C:\Program Files\Java\jdk1.8.0_311`）；单类自检 `"C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" -ea -cp out <FQCN>`。
- Java 8 语法（lambda/方法引用可用）；源文件 UTF-8（javac 探针临时代码须加 `-encoding UTF-8`）。
- 用户可见文案必须走 `AstMessages` 键；selfCheck 断言消息可中文（沿既有口径）。
- 任何改动不得破坏对比度断言与既有 141 项门禁。
- 临时探针代码放 `tmp-scratch/`（已在 .gitignore 外，不提交）。
- 分支 `fix/audit-p1`，每任务一提交，提交信息 `fix(scope): 中文描述`（沿仓库 conventional 风格）。
- 每任务步骤：改断言 → 运行确认 RED（编译错误视同新 API 的 RED）→ 实现 → 运行确认 GREEN → `cmd //c build.bat` 全量编译 → 提交。

---

### Task 1: AstTableCore ⑴b 探针矩形修正（孤儿自检转绿）

**背景：** 提交 a2a9204 的右对齐避让渲染修复**正确**（探针实证：RIGHT 场景文字墨迹右缘 x=57 ≤ 58，间隙 [58,69] 无墨迹），但随附回归断言的探针矩形 [70,96) 圈进了永远存在的图标带（漏斗 [70,82) + chevron [86,94]，左对齐用例 ：3477 断言同一区域 hasInk=TRUE，自相矛盾）→ 断言恒假。该类自检不在门禁内，失败未被发现。

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java:3496-3497`

- [ ] **Step 1: 修正探针矩形为文字/图标带间隙 [59,69]（与左对齐用例 ：3475 同口径）**

```java
        // ⑴b 审查 R1：右对齐表头同场景避让——右边距加带宽后，省略串锚点左移，
        //    文字墨迹不得越过间隙 [59,69]（探针若用 [70,96) 会命中图标带自身的
        //    墨迹——漏斗/chevron 与对齐无关恒绘制，见 ⑴ 图标带断言）。
        //    右对齐锚点 = w−CELL_PAD_X−band = 58，回归若回退锚点回 w−CELL_PAD_X=84，
        //    省略串尾部进入 [59,69]，本断言即红。
        assert !hasInk(bimg12r, 59, 8, 69, 28, hbg12)
            : "P1 §1.1⑴b 右对齐表头文字墨迹不压图标带（探针为间隙 [59,69]）";
```

- [ ] **Step 2: 运行 AstTableCore 自检确认 GREEN**

Run: `"C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" -ea -cp out org.swelement.ui.AstTableCore`
Expected: `AstTableCore self-check OK`（当前为 AssertionError ⑴b，修正后通过；若仍红则用 `tmp-scratch/HeaderBandProbe.java` 重新定位）

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java
git commit -m "fix(table): ⑴b 回归探针改间隙 [59,69]——原矩形 [70,96) 命中图标带恒假（孤儿自检修复）"
```

---

### Task 2: 主题监听器对称注册（removeNotify 后重挂）

**背景：** 基类构造器 `:40` 注册主题监听，`removeNotify():321` 摘除，无 addNotify 重注册。组件经 remove/re-add 一次（JTabbedPane 切页、动态表单重挂）后，主题变更监听永久丢失。改为 Swing 标准的 addNotify/removeNotify 严格对称。

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java:36-42`（构造器）、`:304-328` 附近（新增 addNotify）、`selfCheckRemoveNotify()`（扩展断言）

**Interfaces:**
- Consumes: `ThemeManager.setCurrent(String)`、`ThemeManager.getCurrent()`、`protected void onThemeUpdated(Theme, Theme)`（基类 ：59）
- Produces: addNotify 覆写（子类 AstAlarmPanel/AstScanField/AstTag 已覆写 addNotify，须确认调用 `super.addNotify()`——执行时 grep 核对）

- [ ] **Step 1: 扩展 `selfCheckRemoveNotify()`（RED）**

匿名组件加计数器并覆盖 `onThemeUpdated`；在既有 add → remove → re-add 序列的每个节点插入主题切换断言（EDT 内调用 `ThemeManager.setCurrent("element-dark")` / `"element-light"`，结束前恢复原主题，参照 AstButton.selfCheck:1044-1079 的 save/restore 写法）：

```java
        // 构造处改为：
        final int[] themeHits = {0};
        AstInteractiveComponent comp = new AstInteractiveComponent() {
            @Override protected void selfCheck() { }
            @Override protected void onThemeUpdated(org.swelement.core.theme.Theme o,
                                                    org.swelement.core.theme.Theme t) {
                themeHits[0]++;
            }
        };
        // ... 首次 frame.getContentPane().add(comp) 后：
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.SwingUtilities.getRootFrame(); // noop 占位，实际块内切主题
        }});
        // （合并进既有 invokeAndWait 块）切 dark → assert themeHits[0] == 1 : "入层后应收到主题变更";
        // removeNotify 块后：切 light → assert themeHits[0] == 1 : "出层后不得再收主题通知（泄漏防线）";
        // re-add 块后：切 dark → assert themeHits[0] == 2 : "re-add 后主题通知必须恢复（JTabbedPane 切页场景）";
        // 末尾 dispose 块内：setCurrent 回原主题名
```

Run: `"C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" -ea -cp out org.swelement.framework.AstAbstractComponent`
Expected: RED — `re-add 后主题通知必须恢复` AssertionError

- [ ] **Step 2: 实现（GREEN）**

构造器删除 `:40` 的 `ThemeManager.addThemeChangeListener(this);`（保留 `ensureDefaultTheme()`），类 javadoc `:19` 措辞改为"主题监听随显示层级进出（addNotify/removeNotify 严格对称）"；在 `removeNotify()` 前新增：

```java
    /**
     * 组件加入显示层级时调用：注册主题变更监听。
     * <p>
     * 与 {@link #removeNotify()} 严格对称。构造期一次性注册无法覆盖 remove/re-add
     * 循环——JTabbedPane 切页、动态表单重挂一次后监听器即永久丢失，切主题不再重绘。
     * 未入层组件不注册：不可见即无需主题变更重绘。
     * 子类重写此方法时必须调用 {@code super.addNotify()}。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        ThemeManager.addThemeChangeListener(this);
    }
```

- [ ] **Step 3: 核对三个子类 addNotify 覆写调用 super**

Run: `sed -n '694,700p' src/org/swelement/ui/AstAlarmPanel.java && sed -n '180,186p' src/org/swelement/ui/AstScanField.java && sed -n '297,303p' src/org/swelement/ui/AstTag.java`
Expected: 三处均含 `super.addNotify()`；若缺则补。

- [ ] **Step 4: 运行自检确认 GREEN + 全量编译**

Run: java -ea AstAbstractComponent（GREEN）→ `cmd //c build.bat`（exit 0）

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/framework/AstAbstractComponent.java
git commit -m "fix(framework): 主题监听 addNotify/removeNotify 严格对称——remove/re-add 一次后切主题不再重绘"
```

---

### Task 3: AnimatedPopup 全局 AWT 监听惰性注册

**背景：** 构造器 `:201` 即注册 `Toolkit.addAWTEventListener`，摘除仅在 hidePopup 完整路径 `:578`；`:573` `getParent()==null` 提前 return 跳过摘除。从未 show 成功的弹层被 Toolkit 强引用整子树，永久泄漏。

**Files:**
- Modify: `src/org/swelement/core/AnimatedPopup.java:201`（删构造器注册）、`:572-574`（早退分支补摘除）、`selfCheck()`（加回归断言）

- [ ] **Step 1: selfCheck 加断言（RED）**

在 `selfCheck()` Phase 1 的 onEDT 块内、构造首个 popup 之前插入：

```java
            // 回归钉：构造不注册全局 AWT 监听（惰性注册），未展示 hidePopup 也不残留。
            // 泄漏机制：Toolkit 强引用 awtDismissListener → 弹层整棵子树无法 GC。
            final int baseListeners = Toolkit.getDefaultToolkit()
                    .getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length;
            AnimatedPopup neverShown = new AnimatedPopup();
            assert Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length == baseListeners
                : "构造不得注册全局 AWT 监听（惰性注册）";
            neverShown.hidePopup();
            assert Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK).length == baseListeners
                : "未展示路径 hidePopup 不得残留全局监听";
```

Run: java -ea org.swelement.core.AnimatedPopup → Expected: RED（`构造不得注册全局 AWT 监听`）

- [ ] **Step 2: 实现**

删 `:201` 一行（`enableEvents` 与注释保留）；hidePopup 早退分支：

```java
        if (getParent() == null) {
            // 惰性注册配套：未展示过则监听本就不在（remove 无注册者是无害 no-op）；
            // 外部窗口已被他处拆除的路径在此兜底摘除，Toolkit 不残留强引用。
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
            teardownExternalWindow();
            return;
        }
```

- [ ] **Step 3: 核对所有 show 路径都有 `ensureDismissListenerRegistered()`**

Run: `grep -n "ensureDismissListenerRegistered()" src/org/swelement/core/AnimatedPopup.java`
Expected: show(x,y) `:453`、show(dir) `:711` 附近、showExternal 路径均有；showExternal（`:748`）若无则在该路径 `beginOpen` 前补一行（弹层可见即须可外部点击关闭）。

- [ ] **Step 4: GREEN + 编译 + 提交**

Run: java -ea AnimatedPopup GREEN → `cmd //c build.bat`

```bash
git add src/org/swelement/core/AnimatedPopup.java
git commit -m "fix(core): 弹层 AWT 监听惰性注册——构造/未展示路径不再向 Toolkit 泄漏整棵弹层子树"
```

---

### Task 4: globalStack 僵尸条目治理

**背景：** `globalStack` 仅三处引用：声明 `:44`、`hideWithAnimation:808` 移除、`registerGlobal:845` 添加（不去重）。外部点击/上下文变化/hidePopup 直关路径不移除 → 注册过的弹层关闭后成为静态列表僵尸条目。API 语义（javadoc「管理所有存活的弹层实例」）要求：栈 = 当前存活弹层。

**Files:**
- Modify: `src/org/swelement/core/AnimatedPopup.java`（`registerGlobal`、`hidePopup`、`hideWithAnimation:808`、`beginOpen:365`、字段区、selfCheck）

**Interfaces:**
- Produces: 私有字段 `globalRegistered`、私有方法 `unregisterGlobal()`（无公共 API 变化）

- [ ] **Step 1: selfCheck 加断言（RED）**

Phase 1 `registerGlobal(popup, PopupLayer.POPUL)`（`:881`）与 show 之后：

```java
            assert globalStack.contains(popup) : "已注册弹层 show 后应在全局栈";
```

在既有「viewport 滚动触发关闭」相位断言 dismissed 之后：

```java
            assert !globalStack.contains(popupHolder[0]) : "上下文关闭后不得残留全局栈僵尸条目";
```

Run: java -ea AnimatedPopup → Expected: RED（第二条：僵尸条目）

- [ ] **Step 2: 实现**

字段区加 `private boolean globalRegistered;`；

```java
    public static void registerGlobal(AnimatedPopup p, PopupLayer layer) {
        p.assignedLayer = layer;
        p.globalRegistered = true;
        globalStack.remove(p);   // 去重：重复注册只保留一条
        globalStack.add(p);
    }

    /** 退出全局栈（所有关闭路径统一收口；幂等）。 */
    private void unregisterGlobal() {
        if (globalRegistered) {
            globalRegistered = false;
            globalStack.remove(this);
        }
    }
```

`hidePopup()` 顶部加 `unregisterGlobal();`；`hideWithAnimation:808` 的 `globalStack.remove(this);` 改为 `unregisterGlobal();`；`beginOpen(Direction)`（`:365`，三条 show 路径的公共入口——执行时核对 showExternal `:748` 也经过它，若不经则在 showExternal 内补）顶部加：

```java
        if (globalRegistered) { globalStack.remove(this); globalStack.add(this); } // 重新入栈：存活期保持在栈
```

- [ ] **Step 3: GREEN + 编译 + 提交**

Run: java -ea AnimatedPopup GREEN → `cmd //c build.bat`

```bash
git add src/org/swelement/core/AnimatedPopup.java
git commit -m "fix(core): globalStack 关闭路径统一收口+注册去重——消除静态弹层栈僵尸条目"
```

---

### Task 5: 动画主循环异常隔离

**背景：** `AnimationClock.tickAll():74-78` 与 `Animator.tick():239-253` 对监听器回调无 try/catch：一个坏监听器中断快照遍历，其后所有动画永久冻结、onComplete 丢失、异常裸抛 EDT。

**Files:**
- Modify: `src/org/swelement/core/AnimationClock.java:74-78`（tickAll）、`selfCheck()`（加隔离断言）

- [ ] **Step 1: selfCheck 加断言（RED）**

在 `selfCheck()` 的手动脉冲源替换段**之前**插入：

```java
        // 异常隔离：坏监听器 fail-stop 单个（摘除+记日志），同帧其余动画不受影响。
        // LinkedHashSet 插入序 → badA 先 tick；badA 第二帧抛出后必须被摘出时钟。
        final int[] goodTicks = {0};
        final int[] badTicks = {0};
        Animator badA = new Animator(1000, Easing::linear, new Animator.Listener() {
            public void update(float v) { badTicks[0]++; if (badTicks[0] >= 2) throw new IllegalStateException("boom"); }
        });
        Animator goodA = new Animator(1000, Easing::linear, new Animator.Listener() {
            public void update(float v) { goodTicks[0]++; }
        });
        badA.go(0f, 1f);
        goodA.go(0f, 1f);
        c.tickAll();
        c.tickAll();   // 此帧 badA 抛异常：修复前本行向 selfCheck 调用方裸抛
        assert goodTicks[0] == 2 : "坏监听器不得冻结同帧后续动画, good=" + goodTicks[0];
        assert c.activeCount() == 1 : "抛异常的 animator 应被摘出时钟";
        c.tickAll();
        assert goodTicks[0] == 3 : "后续帧其余动画照常推进";
        goodA.stop();
        assert c.activeCount() == 0 : "收尾后时钟清空";
```

Run: java -ea org.swelement.core.AnimationClock → Expected: RED（IllegalStateException: boom 裸抛）

- [ ] **Step 2: 实现（GREEN）**

```java
    /** 推进一帧：快照后逐个 tick，避免回调中增删引发 ConcurrentModification。自检可直接调用做确定性测试。 */
    void tickAll() {
        Animator[] snapshot;
        synchronized (this) { snapshot = active.toArray(new Animator[0]); }
        for (Animator a : snapshot) {
            try {
                a.tick();
            } catch (RuntimeException ex) {
                // fail-stop 单个：从时钟摘除防每帧重复爆，其余动画与后续帧不受影响；
                // Error 不捕（OOM 等必须传播）。与 AsyncTasks.safely 同口径只接 RuntimeException。
                System.err.println("[AnimationClock] animator listener threw, detached: "
                        + a + " -> " + ex);
                try { a.stop(); } catch (RuntimeException ignored) { }
            }
        }
    }
```

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/core/AnimationClock.java
git commit -m "fix(core): 动画时钟单实例异常隔离——坏监听器只摘除自身，不再冻结进程内其余动画"
```

---

### Task 6: 门禁补口——孤儿 selfCheck 入 run-checks.bat

**背景：** AstTableCore/AstTableModel/AstTableBridgeModel/BoxPlotData 四个 main→selfCheck（约 2300 行断言）不在 141 项门禁。AstTableCore 已实证因此带病（Task 1 修复）。

**Files:**
- Modify: `run-checks.bat`（标签 `/141]` → `/145]`，尾部追加 4 条）

- [ ] **Step 1: 批量重编号**

```bash
sed -i 's|/141]|/145]|g' run-checks.bat
```

- [ ] **Step 2: 末尾（`echo.` 与总结栏之间）追加**

```bat
echo [142/145] Checking AstTableCore (table core)...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableCore || set /a FAILED+=1
set /a TOTAL+=1

echo [143/145] Checking AstTableModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableModel || set /a FAILED+=1
set /a TOTAL+=1

echo [144/145] Checking AstTableBridgeModel...
"%JRUN%" -ea -cp out org.swelement.ui.AstTableBridgeModel || set /a FAILED+=1
set /a TOTAL+=1

echo [145/145] Checking BoxPlotData...
"%JRUN%" -ea -cp out org.swelement.chart.BoxPlotData || set /a FAILED+=1
set /a TOTAL+=1
```

- [ ] **Step 3: 单独预跑 4 条确认可绿**（AstTableCore 已由 Task 1 修复）

Run: 逐条 `java -ea -cp out <FQCN>`；Expected: 全部 OK。若 AstTableModel/BridgeModel/BoxPlotData 任一红，先按 systematic-debugging 修复再继续。

- [ ] **Step 4: 提交**

```bash
git add run-checks.bat
git commit -m "feat(checks): 表格族+BoxPlotData 孤儿自检入门禁（141→145）——堵自检盲区"
```

---

### Task 7: AstInput 禁用边框走令牌（暗色硬编码快速项）

**背景：** `AstInput.java:713` `if (!isEnabled()) border = new Color(0xE4E7ED);` ——字面值即 ElementLightTheme.BORDER_LIGHT，dark 下应为 `getBorderLight()`（#414243）。light 渲染逐字节不变，dark 修复。

**Files:**
- Modify: `src/org/swelement/ui/AstInput.java:713`、selfCheck 加暗色断言

- [ ] **Step 1: selfCheck 加断言（RED）**

照 AstButton.selfCheck:1060 的 setCurrent("element-dark") save/restore 写法，在 AstInput.selfCheck 末尾加：禁用态下禁用边框色必须等于 `theme().getBorderLight()`——经由与 paint 相同的取值路径断言（执行时若 paint 内联取色则抽包私有静态 `static Color disabledBorder(Theme t) { return t.getBorderLight(); }`，paint 与断言同源防漂移，参照 AnimatedPopup.popupBorderColor() 范式）：

```java
        // 暗色禁用边框：0xE4E7ED 硬编码的回归钉（dark 下 borderLight=#414243）
        org.swelement.core.theme.Theme savedTheme = org.swelement.core.theme.ThemeManager.getCurrent();
        org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
        try {
            AstInput din = new AstInput();
            din.setEnabled(false);
            assert AstInput.disabledBorder(din.theme()).equals(din.theme().getBorderLight())
                : "暗色禁用边框必须走 getBorderLight token";
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme.getName() == null ? "element-light" : savedTheme.getName());
        }
```

（执行时按 AstInput 实际构造器/signature 微调；getName 若不存在用 getCurrent() 存 String 名。）

- [ ] **Step 2: 实现**

```java
        if (!isEnabled()) border = AstInput.disabledBorder(theme());
```

配静态助手（类级）：

```java
    /** 禁用态边框：走主题 borderLight token（旧 0xE4E7ED 硬编码在 dark 下为刺眼浅边框）。 */
    static Color disabledBorder(org.swelement.core.theme.Theme t) { return t.getBorderLight(); }
```

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstInput.java
git commit -m "fix(input): 禁用边框走 borderLight token——dark 下不再出现刺眼浅边框"
```

---

### Task 8: 表格批量 addRows（O(n²) 导入路径修复）

**背景：** 逐行 `AstTable.addRow` 每行触发 `rebuildView`（全量筛选+排序）+ `core.refresh` + `syncEmptyState`，N 行导入 O(n²)。新增纯增量批量 API，视图只重建一次。

**Files:**
- Modify: `src/org/swelement/ui/AstTableModel.java`（addRow 之后新增 addRows）、`src/org/swelement/ui/AstTable.java:477` 附近（门面转发）、`AstTableModel.selfCheck`（断言）

**Interfaces:**
- Produces: `public void AstTableModel.addRows(java.util.List<Object[]> rows)`、`public void AstTable.addRows(java.util.List<Object[]> rows)`——事务性（任一行非法整批拒绝，raw 零半更新）

- [ ] **Step 1: AstTableModel.selfCheck 加断言（RED，编译错误即 RED）**

```java
        // 批量 addRows：顺序保持、事务性拒绝、视图一次重建
        AstTableModel bm = new AstTableModel(Arrays.asList(new AstTableColumn("A"), new AstTableColumn("B")));
        java.util.List<Object[]> batch = new ArrayList<>();
        batch.add(new Object[]{"a", 1});
        batch.add(new Object[]{"b", 2});
        bm.addRows(batch);
        assert bm.getRowCount() == 2 : "addRows 后 2 行";
        assert "a".equals(bm.getViewRow(0)[0]) && "b".equals(bm.getViewRow(1)[0]) : "顺序保持";
        int before = bm.getRowCount();
        batch.add(null);
        try { bm.addRows(batch); assert false : "null 行应整批拒绝"; }
        catch (IllegalArgumentException expected) { }
        assert bm.getRowCount() == before : "拒绝后零半更新";
```

（`getViewRow` 若名不符，执行时以模型既有行访问 API 为准替换。）

- [ ] **Step 2: 实现 AstTableModel.addRows**

```java
    /**
     * 批量添加多行平表数据。
     * <p>
     * 与逐行 {@link #addRow(Object...)} 的区别：视图只重建一次——逐行添加触发
     * N 次 rebuildView（每次 O(n)），万行导入为 O(n²)；本接口整体 O(n)。
     * 校验口径与 addRow 一致且事务性：任一行非法整批拒绝，raw 不产生半更新。
     *
     * @param rows 行数据列表，不能为 null，不能包含 null 行，每行长度必须匹配叶子列数
     * @throws IllegalArgumentException 如果 rows 为 null、包含 null 行或任一行长度不匹配
     */
    public void addRows(java.util.List<Object[]> rows) {
        if (rows == null) throw new IllegalArgumentException("rows must not be null");
        if (rows.isEmpty()) return;
        int leaves = leafCount();
        for (Object[] row : rows) {
            if (row == null) throw new IllegalArgumentException("row must not be null");
            if (row.length != leaves)
                throw new IllegalArgumentException("row length (" + row.length + ") must match leaf columns (" + leaves + ")");
        }
        int base = raw.size();
        for (Object[] row : rows) raw.add(Arrays.copyOf(row, row.length));
        parentRaw = Arrays.copyOf(parentRaw, raw.size());
        java.util.Arrays.fill(parentRaw, base, parentRaw.length, -1);   // 新段全 -1 = 平表登记
        rebuildView();
    }
```

- [ ] **Step 3: 门面 AstTable 转发（addRow 之后）**

```java
    /**
     * 批量添加多行数据（平表）。
     * <p>
     * 视图只重建一次：逐行 {@link #addRow(Object...)} 循环导入大数据为 O(n²)，
     * 本接口 O(n)。校验失败整批拒绝。
     *
     * @param rows 行数据列表
     */
    public void addRows(java.util.List<Object[]> rows) {
        model.addRows(rows);
        core.refresh();
        syncEmptyState();
    }
```

- [ ] **Step 4: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstTableModel.java src/org/swelement/ui/AstTable.java
git commit -m "feat(table): addRows 批量接口——万行导入 O(n²)→O(n)，事务性校验"
```

---

### Task 9: spanKey long 键（行数 ≥65536 碰撞）

**背景：** `AstTableModel.java:729` `(rawRow << 16) | leafCol` 在 rawRow ≥ 65536 时高位移出，与低行号碰撞互相覆盖（同族 editOverlay 已用 long 键）。

**Files:**
- Modify: `src/org/swelement/ui/AstTableModel.java:169`（Map 键型）、`:729`（键函数）、selfCheck 加碰撞断言

- [ ] **Step 1: selfCheck 加断言（RED）**

```java
        // span 键碰撞回归：row 65536 与 row 0 不得共用键（旧 int 拼键高位溢出）
        // （构造 ≥65537 行后再 setSpan/getSpan 断言两行 span 互不影响；
        //   行构造用 addRows 批量，避免逐行 O(n²) 拖慢自检）
```

实现提示：用 Task 8 的 addRows 一次灌 65537 行（列 1 列、值循环 "r"+i），`setSpan(0,0,2,1)` → `setSpan(65536,0,1,2)` → 断言 `getSpan(0,0)` 仍为 `{2,1}`、`getSpan(65536,0)` 为 `{1,2}`。修复前 getSpan(0,0) 返回 {1,2}（被覆盖）→ RED。

- [ ] **Step 2: 实现**

```java
    /** 合并 span 映射：key = spanKey(rawRow, leafCol) → {rowspan, colspan}（long 键：rawRow 上 48 位、leafCol 下 16 位，行数 ≥65536 不碰撞） */
    private final Map<Long, int[]> spans = new HashMap<Long, int[]>();
```

```java
    /**
     * 将 rawRow 和 leafCol 编码为 Map 键（long：高 48 位 rawRow、低 16 位 leafCol；
     * 旧 int 位拼键在 rawRow ≥ 65536 时高位溢出碰撞）。
     */
    private static long spanKey(int rawRow, int leafCol) {
        return ((long) rawRow << 16) | (leafCol & 0xFFFFL);
    }
```

（`:680` put / `:691` get 调用点语法不变，自动装 long→Long。）

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstTableModel.java
git commit -m "fix(table): spanKey 改 long 键——rawRow≥65536 高位溢出互相覆盖"
```

---

### Task 10: expanded 详情展开集随整体替换清空

**背景：** `expanded`（C7 详情行展开集）按 raw 行键控，setRows/clearRows 后残留会把展开详情错挂到新数据行。项目对同族 `treeExpanded` 已按"安全优先"选择清空（`resetTreeState:309-311` 注释），`expanded` 的 1.x「不清」是唯一例外；桥模型自检 `:383` 还为其打了变通补丁。本次统一为清空（**行为变更**，CHANGELOG 记录）。

**Files:**
- Modify: `src/org/swelement/ui/AstTableModel.java`（`resetTreeState:312-316`）、`src/org/swelement/ui/AstTableBridgeModel.java:383`（删变通+加回归断言）

- [ ] **Step 1: 桥模型 selfCheck 改断言（RED）**

`:383` 的 `src.toggleExpanded(1); // 先收起残余展开...` 一行删除，clearRows 后加：

```java
        src.clearRows();
        assert br.getRowCount() == 0 : "清空后 0 行";
        assert src.expandedCount() == 0 : "clearRows 必须清空详情展开集（旧 1.x 不清行为废止）";
```

Run: java -ea org.swelement.ui.AstTableBridgeModel → Expected: RED

- [ ] **Step 2: 实现**

```java
    /** 复位树形状态（setRows/clearRows 整体替换共用）：登记/模式/子表/展开集全部归零。
     *  C7 {@link #expanded} 详情展开集一并清空——展开按 raw 行键控，整体替换后残留旧
     *  索引会把详情行错挂到新数据行；与 treeExpanded 同口径（安全优先）。
     *  1.x「clearRows 不清 expanded」行为自 2.0.1 废止（CHANGELOG 有记录）。 */
    private void resetTreeState() {
        treeMode = false;
        treeChildren.clear();
        treeExpanded.clear();
        expanded.clear();
    }
```

- [ ] **Step 3: 表格族全量自检回归**

Run: java -ea 三个表格类；Expected: 全绿（AstTableCore 若有依赖旧行为的断言，同步更新断言而非回退实现）。

- [ ] **Step 4: 编译 + 提交**

```bash
git add src/org/swelement/ui/AstTableModel.java src/org/swelement/ui/AstTableBridgeModel.java
git commit -m "fix(table): expanded 详情展开集随 setRows/clearRows 清空——raw 键残留错挂新数据行（1.x 行为废止）"
```

---

### Task 11: AstInputNumber 精度归一（显示=取值）

**背景：** `commitText:359` 直接 `setValue(parse(text))`，`setValue:266` 只 clamp 不按 precision 舍入（对比 doStep:380 有舍入）。precision=0 输入 "50.123"：显示 "50" 但 getValue()/getFormValue() 返回 50.123。

**Files:**
- Modify: `src/org/swelement/ui/AstInputNumber.java:266-272`（setValue）、selfCheck `:498-503` 附近（断言）

- [ ] **Step 1: selfCheck 加断言（RED）**

在既有 `// doStep via reflection not easy; test setValue precision` 段后：

```java
        // 精度归一回归：存储值恒按 precision 舍入，显示=取值
        AstInputNumber ni = new AstInputNumber(0, 100, 1, 0, 0);
        ni.setValue(50.123);
        assert ni.getValue() == 50.0 : "precision=0 时存储值必须归一到整数, got " + ni.getValue();
        assert "50".equals(ni.getFormValue()) : "表单值与显示一致";
        AstInputNumber ni2 = new AstInputNumber(0, 10, 0.5, 0, 1);
        ni2.setValue(2.555);
        assert Math.abs(ni2.getValue() - 2.6) < 1e-9 : "precision=1 时按位舍入, got " + ni2.getValue();
```

Run: java -ea AstInputNumber → Expected: RED（got 50.123）

- [ ] **Step 2: 实现（GREEN）——舍入收敛到 setValue 单一真源**

```java
    public void setValue(double v) {
        // 精度归一：存储值恒按 precision 舍入（舍入后仍 clamp，边界不越界）。
        // 旧缺陷：commitText 直存 parse 值，precision=0 时输入 50.123 显示 "50"
        // 但 getValue()/getFormValue() 返回 50.123——显示与取值分裂。
        double factor = Math.pow(10, precision);
        double clamped = clamp(Math.round(v * factor) / factor);
        if (clamped == value) { field.setText(format(value)); return; }
        this.value = clamped;
        field.setText(format(value));
        if (valueListener != null) valueListener.accept(value);
    }
```

（doStep `:380` 自身的舍入变为幂等冗余，保留不动。）

- [ ] **Step 3: GREEN + 编译 + 提交**

```bash
git add src/org/swelement/ui/AstInputNumber.java
git commit -m "fix(input-number): setValue 按 precision 归一——修复键入提交后显示≠取值"
```

---

### Task 12: 全量门禁 + CHANGELOG + 收尾

- [ ] **Step 1: 全量构建+门禁**

Run: `cmd //c build.bat && cmd //c run-checks.bat`
Expected: `ALL 145 CHECKS PASSED`

- [ ] **Step 2: CHANGELOG.md 追加条目**（未发布段；expanded 行为变更单独显著标注）

- [ ] **Step 3: 清理 tmp-scratch 探针产物**（HeaderBandProbe.class 等，.java 保留备查）

- [ ] **Step 4: 汇总报告**（逐缺陷 → 修复 → 证据对照，交用户决定合并/PR）

## Self-Review 记录

- 覆盖核对：审核报告 P1 #1(Task2) #2+#3(Task3/4) #4(Task5) #5(Task8) #6(Task9) #7(Task10) #9(Task6,前置Task1) #10(Task11) #11 部分（AstInput 禁用边框 Task7）；#8 整体（map token 层）与 #11 Form 校验时机、P2 清单**不在本计划**，留待后续计划（map-token 与 antd-alignment）。
- 类型一致性：addRows 两处签名一致 `void addRows(List<Object[]>)`；spanKey 返回 long、Map<Long,int[]>；unregisterGlobal/globalRegistered 均为 AnimatedPopup 私有。
- RED 依据：Task 2/3/4/5/9/10/11 均为先断言后实现；Task 1/6/7 修正/补探针，RED 依据已由现状失败与探针实证。
