# A3 弹层编程式关闭 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 四个弹层（AstDialog / AstDrawer / AstFormDialog / AstFormDrawer）支持编程式关闭；FormDialog / FormDrawer 支持组件托管的异步提交（AsyncSubmitListener + Completion）；去除组合层两处反射并由门禁守护。

**Architecture:** 基础层先行——AstDialog 卡片（DialogCardPanel）内部增加开发者锁、处理中状态、确认通道（ConfirmHandler / Completion），静态 close/isShowing/setUserCloseEnabled 按 owner 经 RootPane clientProperty 定位卡片；AstDrawer 增加同款三件套（无确认通道）。组合层随后——AstFormDialog 弃用反射、改走带 ConfirmHandler 的 show 重载；AstFormDrawer 弃用反射、改走 AstDrawer.close / setUserCloseEnabled。最后落门禁、文档、演示与全量回归。

**Tech Stack:** Java 8（源码兼容 1.8，无 lambda 之外的现代语法——本库自检代码一律用匿名内部类）、Swing、javac/java 命令行（build.bat 动态收集 src 到 argfile 编译）、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`，回退 PATH）。

**Spec:** `docs/superpowers/specs/2026-11-07-a3-modal-close-design.md`（本计划据其展开，执行者两份都要读）

## Global Constraints

- Java 8 语法（无 var、无方法引用造接口实例、泛型匿名类可写 `new Runnable() { public void run() {...} }`）；字符串中文可用（源码 UTF-8）。
- 全部为新增公开 API；`setAsync` 仅加 `@Deprecated` 与 javadoc，行为不变。
- 源码自检断言**不得新增 `Thread.sleep`**——条件等待一律 `AwaitUtil.edtAwait(BooleanSupplier, timeoutMs, what)`（EDT 内安全）。
- 单测（selfCheck）预期异常打印：`System.err.println` 单行、带消息、**不打堆栈、不含异常类名**（UiVerifyTool 疑似失败行扫描会误收）。
- 弹层背景色 token：`theme().getOverlaySurface()`（勿写死白色）。
- 编译：`build.bat`（内部 javac argfile）；单类自检：`java -ea -cp out <FQCN>`；全量门禁：`run-checks.bat`（会先编译）。
- 提交信息用中文、conventional 前缀（feat/fix/docs/test/refactor）。
- 每个任务 RED 步骤在**旧实现**上跑失败用例是合理起点；若用例本身编译不过（新增 API 不存在），以「编译错误含新方法名」作为 RED 证据。

---

### Task 1: AstDialog 编程式关闭与状态查询（close / isShowing）

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`
- 测试即 selfCheck（本库无独立测试框架；`static void selfCheck()` + `java -ea`）

**Interfaces:**
- Consumes: 既有 `CARD_KEY` clientProperty、`DialogCardPanel.finish(int)` / `finalizeCancel()`（包私有，同包可用）
- Produces（后续任务依赖，签名精确）:
  - `public static void close(Window owner)`
  - `public static void close(Window owner, int resultCode)`
  - `public static boolean isShowing(Window owner)`
  - `static DialogCardPanel currentCard(Window owner)`（包私有：按 CARD_KEY 取当前卡，供 Task 3/4 与本类内部复用；owner 非 RPC / 无卡返回 null）

- [ ] **Step 1: 写失败断言（RED）**

在 `AstDialog.selfCheck()` 的「第三次 ok 按钮」用例之后（约 687 行 `assert res[0] == RESULT_OK : "OK still works..."` 之后、`} }); } catch` 之前的位置）追加下面两段。放在同一个 `invokeAndWait` 块的尾部（EDT 上执行）：

```java
            // ---- A3：编程式关闭与状态查询 ----
            AstDialog.show(jf, "A3-close", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 dialog visible via isShowing");
            assert AstDialog.isShowing(jf) : "isShowing 应为 true";
            res[0] = 0;
            AstDialog.close(jf);
            AwaitUtil.edtAwait(() -> !AstDialog.isShowing(jf), 3000, "A3 closed via close(owner)");
            assert res[0] == RESULT_CANCEL : "close(owner) 默认按取消结算, got " + res[0];

            AstDialog.show(jf, "A3-close-ok", simpleBody(), new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 dialog 2 visible");
            AstDialog.close(jf, RESULT_OK);
            AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "close(owner, RESULT_OK) settles OK");
            // 卡片关闭后 isShowing 恒 false；重复 close 幂等
            AstDialog.close(jf); AstDialog.close(jf);
            assert !AstDialog.isShowing(jf) : "关闭后 isShowing 应为 false";
```

注意：这里两个用例必须**在主 `invokeAndWait` 块内**追加（后续 Esc 键位用例依赖 `jf` 在 EDT 外可见，位置不变）。`AwaitUtil` 已在本文件 import（`org.swelement.framework.util.AwaitUtil`）。

再在 selfCheck 顶部守卫区（约 614-619 行，三连 try-IAE 之后）追加：

```java
        // A3 守卫：close/isShowing/setUserCloseEnabled 的 null owner → IAE；非法 resultCode → IAE；
        // 非 RPC owner：close 无操作、isShowing 返回 false
        threw = false;
        try { AstDialog.close(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 close(null) IAE"; threw = false;
        try { AstDialog.close(new JFrame(), 0); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 close(owner, 0) IAE"; threw = false;
        try { AstDialog.isShowing(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 isShowing(null) IAE"; threw = false;
        try { AstDialog.setUserCloseEnabled(null, false); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 setUserCloseEnabled(null) IAE"; threw = false;
        Window nonRpc3 = new Window((Frame) null) { };
        AstDialog.close(nonRpc3);                       // 无操作不抛
        assert !AstDialog.isShowing(nonRpc3) : "非 RPC owner isShowing=false";
```

（setUserCloseEnabled 的 IAE 断言在本任务就会编译失败——它与 close 一起在 Step 3 实现。）

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat && "%JAVA8%\bin\java.exe" -ea -cp out org.swelement.ui.AstDialog
```
（`%JAVA8%` = `C:\Program Files\Java\jdk1.8.0_311`；Git Bash 下写全路径 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog`）
Expected: **编译失败**，错误含 `找不到符号: 方法 close(...)` / `isShowing(...)` / `setUserCloseEnabled(...)`——这就是 RED 证据（新 API 尚不存在）。

- [ ] **Step 3: 实现**

在 `AstDialog` 类体（`makeCard` 之后、`DialogCardPanel` 之前）加入：

```java
    // ==================== A3：编程式关闭与状态查询 ====================

    /** A3：关闭 owner 上当前对话框（按取消结算：ResultCallback 收到 RESULT_CANCEL，淡出）。幂等。 */
    public static void close(Window owner) { close(owner, RESULT_CANCEL); }

    /**
     * A3：以指定结果码关闭 owner 上当前对话框（淡出路径与按钮关闭一致）。
     *
     * @param owner      宿主窗口（非 null；非 RootPaneContainer 时无操作）
     * @param resultCode 只能是 {@link #RESULT_OK} 或 {@link #RESULT_CANCEL}
     * @throws IllegalArgumentException owner 为 null 或 resultCode 非法
     */
    public static void close(final Window owner, final int resultCode) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (resultCode != RESULT_OK && resultCode != RESULT_CANCEL) {
            throw new IllegalArgumentException("resultCode must be RESULT_OK or RESULT_CANCEL, got " + resultCode);
        }
        if (SwingUtilities.isEventDispatchThread()) {
            closeOnEdt(owner, resultCode);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { closeOnEdt(owner, resultCode); }});
        }
    }

    private static void closeOnEdt(Window owner, int resultCode) {
        DialogCardPanel card = currentCard(owner);
        if (card == null) return;                     // 无卡片 / 非 RPC：无操作
        card.finishFromOutside(resultCode);
    }

    /**
     * A3：owner 上是否有对话框正在显示（已开始关闭即算不显示）。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isShowing(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        return currentCard(owner) != null;
    }

    /** 按 CARD_KEY 定位当前对话框卡片；owner 非 RootPaneContainer / 无卡片返回 null（EDT 调用）。 */
    static DialogCardPanel currentCard(Window owner) {
        if (!(owner instanceof RootPaneContainer)) return null;
        Object card = ((RootPaneContainer) owner).getRootPane().getClientProperty(CARD_KEY);
        return card instanceof DialogCardPanel ? (DialogCardPanel) card : null;
    }
```

在 `DialogCardPanel` 内（`finish(int)` 方法之后）加包私有直连结算口：

```java
        /** A3：程序化关闭入口（不走按钮/键盘通道；与用户路径共用 finish 的防重入与淡出收口）。 */
        void finishFromOutside(int resultCode) { finish(resultCode); }
```

`isShowing` 语义（已开始关闭即 false）：`finish()` 置 `finished=true` 后才启动淡出，而二次 show 清算 / onClosed 摘卡都会把 CARD_KEY 置 null——因此「已开始关闭」对应 CARD_KEY 已为 null 或卡片已 finished。`currentCard` 返回的对象在开始关闭后 CARD_KEY 即被清（onClosed），淡出期间短暂窗口内 isShowing 可能仍为 true，误差 < 动画时长（220ms），可接受；**不要**为此去读 card 内部状态。

- [ ] **Step 4: 编译 + 运行自检（不含 setUserCloseEnabled 断言会编译失败——本任务先注释掉该断言块）**

**注意**：Step 1 的守卫断言里 `setUserCloseEnabled` 三行在 Task 2 完成前不存在。本任务执行时先把这三行注释（`// try { AstDialog.setUserCloseEnabled(null, false); } ...`），Task 2 再启用。

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog
```
Expected: 输出 `AstDialog self-check OK`，退出码 0。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDialog.java
git commit -m "feat(ui): AstDialog 编程式关闭与状态查询——close(owner[,resultCode])/isShowing(currentCard 包私有定位)；selfCheck 断言结算/幂等/IAE/非RPC"
```

---

### Task 2: AstDialog 用户关闭锁（setUserCloseEnabled）

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`

**Interfaces:**
- Consumes: Task 1 的 `currentCard(Window)`；`DialogCardPanel` 的 `finish` / `triggerCancel` / `triggerConfirm` / `okButton` / `cancelAction`
- Produces:
  - `public static void setUserCloseEnabled(Window owner, boolean enabled)`
  - `public static boolean isUserCloseEnabled(Window owner)`（FormDrawer 失败恢复要用）
  - `DialogCardPanel` 包私有：`void updateCloseAffordances()`（刷新取消按钮/× 可用态）、`boolean isCancelUsable()`（锁语义判定，含两把锁）、`void setUserClosable(boolean)`、`boolean userClosable` 字段

- [ ] **Step 1: 写失败断言（RED）**

取消注释 Task 1 Step 4 注释的三行 setUserCloseEnabled 守卫断言。再在主 `invokeAndWait` 块 A3-close 用例之后追加（仍在 EDT 块内，`res[0]` 可复用）：

```java
            // ---- A3：用户关闭锁 —— 取消/×/Esc/遮罩四路全锁，代码 close 可关 ----
            AstDialog.show(jf, "A3-lock", "保存", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(jf), 3000, "A3 lock dialog visible");
            AstDialog.setUserCloseEnabled(jf, false);
            assert !AstDialog.isUserCloseEnabled(jf) : "开发者锁已置位";
            res[0] = 0;
            DialogCardPanel lockCard = currentCard(jf);
            Container lockRoot = lockCard;
            Component cancelBtn2 = findChildByText(lockRoot, "取消");
            Component closeX3 = null;
            Queue<Container> bfs3 = new LinkedList<Container>(); bfs3.add(lockRoot);
            while (!bfs3.isEmpty() && closeX3 == null) {
                Container cur = bfs3.poll();
                for (int i = 0; i < cur.getComponentCount(); i++) {
                    Component ch = cur.getComponent(i);
                    if (ch instanceof AstCloseButton) { closeX3 = ch; break; }
                    if (ch instanceof Container) bfs3.add((Container) ch);
                }
            }
            assert closeX3 != null && !closeX3.isEnabled() : "锁定期 × 应禁用";
            assert cancelBtn2 != null && !cancelBtn2.isEnabled() : "锁定期取消按钮应禁用";
            clickComponent(cancelBtn2);                              // 锁住：点了也不关
            clickComponent(closeX3);
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}   // 存量范式允许（等待关闭传播）
            assert res[0] == 0 : "锁定期取消/× 不应结算, got " + res[0];
            assert AstDialog.isShowing(jf) : "锁定期弹窗仍在";
            AstDialog.setDefaultDismissOnMaskClick(true);
            try {
                GlassPane gpLock = (GlassPane) jf.getGlassPane();
                gpLock.dispatchEvent(new java.awt.event.MouseEvent(gpLock,
                        java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                        0, 1, 1, 1, false, java.awt.event.MouseEvent.BUTTON1));
                try { Thread.sleep(200); } catch (InterruptedException ignore) {}
                assert res[0] == 0 : "锁定期点遮罩不应结算";
            } finally { AstDialog.setDefaultDismissOnMaskClick(false); }
            pressKeyEscSafe(jf);                                     // Esc 亦锁
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}
            assert res[0] == 0 && AstDialog.isShowing(jf) : "锁定期 Esc 不应关窗";
            AstDialog.setUserCloseEnabled(jf, true);                 // 解锁后恢复
            assert AstDialog.isUserCloseEnabled(jf);
            assert cancelBtn2.isEnabled() && closeX3.isEnabled() : "解锁后按钮恢复";
            AstDialog.close(jf);                                     // 代码关闭不受锁
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "代码 close 越锁关闭");
```

`pressKeyEscSafe` 辅助（Esc 直喂通道，加在 selfCheck 辅助方法区，复用既有降级路径的直喂写法）：

```java
    /** A3 自检辅助：Esc 直喂 GlassPane 键盘监听器（与 T4 降级路径同一动作链，避免平台差异）。 */
    private static void pressKeyEscSafe(JFrame jf) throws Exception {
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            if (jf.getGlassPane() instanceof GlassPane) {
                ((GlassPane) jf.getGlassPane()).escKeyListenerForTest().eventDispatched(
                        new KeyEvent(jf, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                                KeyEvent.VK_ESCAPE, '\u001b'));
            }
        }}); } catch (Throwable ignore) { }
    }
```

（selfCheck 里 `Thread.sleep` 是**存量范式**——该文件已有同款；新代码的条件等待仍用 edtAwait。）

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog
```
Expected: 编译失败含 `setUserCloseEnabled` / `isUserCloseEnabled`。

- [ ] **Step 3: 实现**

DialogCardPanel 增加状态与刷新（放在 `finished` 字段声明之后）：

```java
        /** A3 开发者锁：false = 用户不可关闭（取消/×/Esc/遮罩；代码 close 不受限）。随卡生命周期，新卡默认 true。 */
        private boolean userClosable = true;
```

方法（放在 `finish(int)` 之后）：

```java
        /** A3：设置开发者锁（EDT）。 */
        void setUserClosable(boolean v) {
            userClosable = v;
            updateCloseAffordances();
        }

        /** A3：当前用户关闭是否可用（开发者锁；处理中锁由确认通道叠加，见 isCancelUsable）。 */
        boolean isUserClosable() { return userClosable; }

        /** A3：用户关闭是否可用（开发者锁 && 非处理中；两把锁独立判定点）。 */
        boolean isCancelUsable() { return userClosable && !processing; }

        /** A3：按锁状态刷新取消按钮与 × 的可用性。 */
        void updateCloseAffordances() {
            boolean usable = isCancelUsable();
            if (cancelButton != null) cancelButton.setEnabled(usable);
            if (closeXRef != null) closeXRef.setEnabled(usable);
        }
```

配套字段引用：`buildLayout()` 中已有 `closeX`（局部）与取消按钮（局部 `cancelBtn`）——把它们存为字段：在 `okButton` 字段旁加

```java
        /** A3：取消按钮与 × 引用（锁状态刷新用；可能为 null——无取消按钮形态）。 */
        private AstButton cancelButton;
        private AstCloseButton closeXRef;
```

`buildLayout()` 里创建处各补一行赋值（`this.closeXRef = closeX;` 在 new AstCloseButton 之后；`this.cancelButton = cancelBtn;` 在 hasCancel 分支内）。

用户关闭的**四条通道**全部走锁闸：
1. × 按钮 listener（约 297 行）改为 `finish(RESULT_CANCEL)` 前判 `if (isCancelUsable())`；
2. 取消按钮 `cancelAction`（约 384 行）同样包一层；
3. `triggerCancel()`（Esc 通道，约 422 行）入口加 `if (!isCancelUsable()) return;`；
4. show 里 maskClick（约 172 行 `triggerCancel()`）已被 3 覆盖。

静态门面（类体 Task 1 区块后追加）：

```java
    /**
     * A3：允许/禁止用户关闭当前对话框（取消按钮、×、Esc、点遮罩）。程序 close 不受影响。
     * 只作用于当前卡片；卡片关闭后失效，下次 show 默认允许。
     *
     * @param owner 宿主窗口（非 null；非 RootPaneContainer / 无卡片时无操作）
     * @param enabled true 允许用户关闭
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setUserCloseEnabled(final Window owner, final boolean enabled) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setUserCloseEnabledOnEdt(owner, enabled);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setUserCloseEnabledOnEdt(owner, enabled); }});
        }
    }

    private static void setUserCloseEnabledOnEdt(Window owner, boolean enabled) {
        DialogCardPanel card = currentCard(owner);
        if (card != null) card.setUserClosable(enabled);
    }

    /**
     * A3：开发者锁当前值（不含处理中的临时锁）。无对话框时返回 true。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isUserCloseEnabled(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        DialogCardPanel card = currentCard(owner);
        return card == null || card.isUserClosable();
    }
```

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog
```
Expected: `AstDialog self-check OK`，退出码 0。若「锁定期点遮罩」用例失败：确认 maskClick 通道确实经过 `triggerCancel`（锁闸生效于入口）。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDialog.java
git commit -m "feat(ui): AstDialog 用户关闭锁——setUserCloseEnabled/isUserCloseEnabled；取消/×/Esc/遮罩四路走 isCancelUsable 闸；锁态按钮禁用自检"
```

---

### Task 3: AstDialog 确认通道（ConfirmHandler / Completion / 处理中）

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`

**Interfaces:**
- Consumes: Task 2 的 `processing` 语义位（本任务定义 `boolean processing` 字段）、`updateCloseAffordances` / `isCancelUsable`
- Produces:
  - `public interface ConfirmHandler { void onConfirm(Completion done); }`
  - `public interface Completion { void success(); void fail(); void fail(String message); }`
  - `public static void show(Window owner, String title, String okText, String cancelText, JComponent body, ResultCallback cb, ConfirmHandler onConfirm)`
  - `DialogCardPanel` 包私有：`void enterProcessing()` / `void exitProcessing()`（FormDialog Task 5 不会用到，但内部状态机公开点）

- [ ] **Step 1: 写失败断言（RED）**

主 invokeAndWait 块 A3-lock 用例后追加（EDT 内；后台结算用 AsyncTasks 已在库中——`org.swelement.framework.AsyncTasks`，本文件需补 import）：

```java
            // ---- A3：确认通道 —— 同步结算不进处理中 ----
            res[0] = 0;
            final boolean[] syncHandled = {false};
            AstDialog.show(jf, "A3-sync", "确定", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                    new AstDialog.ConfirmHandler() {
                        public void onConfirm(final AstDialog.Completion done) {
                            syncHandled[0] = true;
                            done.success();          // 同步结算
                        }
                    });
            AwaitUtil.edtAwait(() -> res[0] == RESULT_OK, 3000, "A3 sync success settles OK");
            assert syncHandled[0] : "ConfirmHandler 被调用";

            // 同步 fail：不关、不进处理中
            AstDialog.show(jf, "A3-syncfail", "确定", "取消", simpleBody(),
                    new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                    new AstDialog.ConfirmHandler() {
                        public void onConfirm(AstDialog.Completion done) { done.fail(); }
                    });
            AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 syncfail card mounted");
            Component okBtn4 = findChildByText(currentCard(jf), "确定");
            clickComponent(okBtn4);
            try { Thread.sleep(250); } catch (InterruptedException ignore) {}
            assert res[0] == 0 : "同步 fail 不结算回调";
            assert currentCard(jf) != null : "同步 fail 保窗";
            assert okBtn4.isEnabled() : "未进处理中：按钮仍可用";
            AstDialog.close(jf);
            AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "syncfail case cleanup");
```

键位用例区（`jf` 在 EDT 外作用域处，T4/T5 用例之后）追加**异步**用例（后台线程结算）：

```java
        // ---- A3：确认通道 —— 异步处理中：锁关闭、防重复提交、只结算一次、过期忽略 ----
        final java.util.concurrent.CountDownLatch busy = new java.util.concurrent.CountDownLatch(1);
        final int[] a3Calls = {0};
        final AstDialog.Completion[] doneRef = new AstDialog.Completion[1];
        final AstDialog.Completion[] staleDone = new AstDialog.Completion[1];
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-async", "确定", "取消", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) {
                        a3Calls[0]++;
                        doneRef[0] = done;
                        busy.countDown();             // 通知主线程：已进入处理中
                    }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> doneRef[0] != null, 3000, "A3 async confirm entered");
        busy.await();
        // 处理中：用户关闭全锁 + 二次确认不重复回调
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            DialogCardPanel pcard = currentCard(jf);
            assert pcard != null : "处理中卡片仍在";
            Component okP = findChildByText(pcard, "确定");
            clickComponent(okP);                      // 二次点击：应被忽略（不重复回调）
            assert a3Calls[0] == 1 : "处理中重复确认不应再回调, calls=" + a3Calls[0];
            assert !pcard.isUserClosable() || !pcard.isCancelUsable() : "处理中用户关闭不可用";
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        // 后台线程 fail：恢复按钮 + 解处理中锁
        final Thread bg = new Thread(new Runnable() { public void run() { doneRef[0].fail(); }});
        bg.start(); bg.join(2000);
        AwaitUtil.edtAwait(() -> {
            DialogCardPanel c = currentCard(jf);
            return c != null && c.isCancelUsable();
        }, 3000, "A3 async fail restored closable");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.Completion d = doneRef[0];
            d.success(); d.fail();                    // 二次结算：静默忽略
            staleDone[0] = d;
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        try { Thread.sleep(200); } catch (InterruptedException ignore) {}
        assert res[0] == 0 : "二次结算不应再触发回调";
        // 过期结算：关闭后再 success → 静默忽略
        AstDialog.close(jf);
        AwaitUtil.edtAwait(() -> res[0] == RESULT_CANCEL, 3000, "A3 async case closed");
        staleDone[0].success();                       // 已关：不抛、不再回调
        try { Thread.sleep(150); } catch (InterruptedException ignore) {}
        assert res[0] == RESULT_CANCEL : "过期 success 静默忽略";
```

无取消按钮 + ConfirmHandler 的 Esc 语义用例（键位区再追加）：

```java
        // ---- A3：无取消按钮 + 确认通道 → Esc 走取消而非触发确认 ----
        final boolean[] escConfirmCalled = {false};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstDialog.show(jf, "A3-noCancel", "确定", "", simpleBody(),
                new ResultCallback() { public void onResult(int resultCode) { res[0] = resultCode; }},
                new AstDialog.ConfirmHandler() {
                    public void onConfirm(AstDialog.Completion done) { escConfirmCalled[0] = true; done.success(); }
                });
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        AwaitUtil.edtAwait(() -> currentCard(jf) != null, 3000, "A3 noCancel card mounted");
        res[0] = 0;
        pressKeyEscSafe(jf);
        try { Thread.sleep(250); } catch (InterruptedException ignore) {}
        assert res[0] == RESULT_CANCEL : "无取消按钮+确认通道：Esc 应按取消结算, got " + res[0];
        assert !escConfirmCalled[0] : "Esc 不应触发确认通道";
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog
```
Expected: 编译失败含 `ConfirmHandler` / `Completion` / 七参 `show`。

- [ ] **Step 3: 实现**

类体新增两个接口（ResultCallback 之后）：

```java
    /** A3：确认通道——用户点确定/按 Enter 时由组件在 EDT 上回调；耗时操作自起线程，完成后调用 done 结算。 */
    public interface ConfirmHandler {
        /** @param done 结算句柄（success/fail 只第一次生效；任意线程可调） */
        void onConfirm(Completion done);
    }

    /** A3：一次确认的结算句柄。只有第一次调用生效；卡片已关闭后到达的结算静默忽略。 */
    public interface Completion {
        /** 关闭弹窗（ResultCallback 收到 RESULT_OK）。 */
        void success();
        /** 不关闭，确定按钮恢复可点（不弹提示）。 */
        void fail();
        /** 同 fail()，并以 AstMessage.error(owner, message) 提示；message 为 null/空串时等同 fail()。 */
        void fail(String message);
    }
```

七参 show（六参 show 之后）：

```java
    /**
     * A3：显示模态对话框并接管确认通道——用户点确定/按 Enter 时不直接关窗，先在 EDT 上回调
     * {@code onConfirm(done)}；onConfirm 返回时未结算则进入处理中（确定按钮 loading、用户关闭
     * 锁定、忽略重复确认），由后台调用 done.success()/fail() 结算。onConfirm 传 null 时与六参
     * 版完全一致。
     */
    public static void show(final Window owner, final String title, final String okText, final String cancelText,
                            final JComponent body, final ResultCallback cb, final ConfirmHandler onConfirm) {
        show(owner, title, okText, cancelText, body, cb, onConfirm, null);
    }
```

实现策略：**不改六参 show 签名**，原 show 主体改为委托八参私有版（在参数尾加 `ConfirmHandler onConfirm, Runnable preShowHook`——preShowHook 为 null 即现有行为；FormDialog Task 5 会用 preShowHook 在挂卡后装配分步 UI）：

```java
    public static void show(final Window owner, final String title, final String okText, final String cancelText,
                            final JComponent body, final ResultCallback cb) {
        show(owner, title, okText, cancelText, body, cb, null, null);
    }

    private static void show(final Window owner, final String title, final String okText, final String cancelText,
                            final JComponent body, final ResultCallback cb,
                            final ConfirmHandler onConfirm, final Runnable preShowHook) {
        // ……原六参主体整体搬入，makeCard 改为传 onConfirm：
        final JComponent card = makeCard(title, okText, cancelText, body, cb, onConfirm, new Runnable() { ... 原淡出收口 ... });
        // ……挂卡/居中/startFadeIn/焦点陷阱/Esc 原样；preShowHook 非空时在 startFadeIn 之前执行
    }
```

`makeCard` 保持六参签名不变（MessageBox 在用），新增八参重载 `makeCard(title, okText, cancelText, body, cb, onConfirm, preMount, onClosed)`——或更简单：六参 makeCard 委托新的八参版（onConfirm=null）。DialogCardPanel 构造器追加 `ConfirmHandler onConfirm` 参数（存字段 `confirmHandler`）。

DialogCardPanel 状态机（`finished` 字段之后）：

```java
        /** A3 确认通道；null = 直连关窗（现状行为）。 */
        final ConfirmHandler confirmHandler;
        /** A3 处理中：onConfirm 返回未结算 → true；锁用户关闭、忽略重复确认。 */
        boolean processing;
        /** A3 一次结算闸：Completion 只生效第一次。 */
        private boolean completionSettled;
```

确认入口改造——`okAction` 装配处（约 379 行）替换为：

```java
            this.okAction = new Runnable() { public void run() { confirmPressed(); }};
```

新增（`triggerConfirm` 改为入口，保留按钮/键盘两路汇聚）：

```java
        /** A3：确认入口（按钮/键盘共用）——无 ConfirmHandler 走现状直关；有则回调通道。 */
        void confirmPressed() {
            if (finished) return;
            if (processing) return;                    // 处理中：忽略重复确认
            if (confirmHandler != null) {
                final AstDialog.Completion done = createCompletion();
                confirmHandler.onConfirm(done);
                if (!completionSettled) enterProcessing();   // 返回时未结算 → 处理中（EDT 同步语义）
                return;
            }
            finish(RESULT_OK);
        }

        void enterProcessing() {
            processing = true;
            if (okButton != null) {
                okButton.setLoadingText(AstMessages.get("formdialog.saving"));
                okButton.setLoading(true);
            }
            updateCloseAffordances();
        }

        void exitProcessing() {
            processing = false;
            if (okButton != null) okButton.setLoading(false);
            updateCloseAffordances();
        }

        AstDialog.Completion createCompletion() {
            return new AstDialog.Completion() {
                public void success() { settleCompletion(true, null); }
                public void fail() { settleCompletion(false, null); }
                public void fail(String message) { settleCompletion(false, message); }
            };
        }

        /** 结算（EDT 化 + 只一次 + 过期忽略）。 */
        void settleCompletion(final boolean ok, final String message) {
            if (SwingUtilities.isEventDispatchThread()) {
                settleOnEdt(ok, message);
            } else {
                SwingUtilities.invokeLater(new Runnable() { public void run() { settleOnEdt(ok, message); }});
            }
        }

        private void settleOnEdt(boolean ok, String message) {
            if (completionSettled) return;             // 只一次
            completionSettled = true;
            if (finished) return;                      // 卡片已关：过期结算静默忽略
            if (processing) exitProcessing();
            if (ok) { finish(RESULT_OK); return; }
            if (message != null && !message.isEmpty()) AstMessage.error(getWindow(), message);
        }

        /** 本卡片所属窗口（结算提示定位用）。 */
        Window getWindow() {
            Component c = this;
            while (c != null && !(c instanceof Window)) c = c.getParent();
            return (Window) c;
        }
```

`triggerConfirm()` 保留（键盘 Enter 通道），内部改调 `confirmPressed()`。**无取消按钮 + ConfirmHandler 的 Esc**：`triggerCancel()` 改为：

```java
        void triggerCancel() {
            if (!isCancelUsable()) return;             // A3 锁闸（Task 2）
            if (cancelAction != null) cancelAction.run();
            else if (confirmHandler != null) finish(RESULT_CANCEL);   // A3：确认通道下 Esc ≠ 意外提交
            else triggerConfirm();                     // 现状语义保留（MessageBox.alert 等）
        }
```

异常路径：`confirmHandler.onConfirm(done)` 抛 RuntimeException 时按 fail 处理——`confirmPressed` 里包 try/catch：

```java
                try {
                    confirmHandler.onConfirm(done);
                } catch (RuntimeException ex) {
                    // A6 同口径：单行标记附消息、不打栈
                    System.err.println("AstDialog: ConfirmHandler threw (kept open): "
                            + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()));
                    if (!completionSettled) settleCompletion(false, null);
                    return;
                }
```

需补 import：`org.swelement.framework.AsyncTasks`（自检用）。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDialog
```
Expected: `AstDialog self-check OK`。关键回归点：原有 T1-T5 键位用例全过（六参 show 行为不变）。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDialog.java
git commit -m "feat(ui): AstDialog 确认通道——ConfirmHandler/Completion（EDT 回调、只结算一次、过期忽略、异常=fail）+ 处理中锁与按钮 loading；无取消钮时 Esc 走取消"
```

---

### Task 4: AstDrawer 三件套（close / isShowing / setUserCloseEnabled）

**Files:**
- Modify: `src/org/swelement/ui/AstDrawer.java`

**Interfaces:**
- Consumes: 既有 `CARD_KEY` / `DrawerPanel.close()`（包私有）/ `maskCloser` 字段 / Esc action `ast-drawer-close` / `buildLayout` 里的 `closeBtn`
- Produces:
  - `public static void close(Window owner)`
  - `public static boolean isShowing(Window owner)`
  - `public static void setUserCloseEnabled(Window owner, boolean enabled)`
  - `public static boolean isUserCloseEnabled(Window owner)`
  - `DrawerPanel` 包私有：`void setUserClosable(boolean)` / `boolean isUserClosable()` / `boolean isCancelUsable()`（抽屉无处理中语义，恒 = isUserClosable——签名对齐 Dialog，FormDrawer Task 6 直接复用）/ `void updateCloseAffordances()`

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 在「1) EDT 创建窗体 + 显示抽屉」用例之后插入新用例（沿用 `jfHolder` / `err` / `closed` 数组范式；`AwaitUtil` 已 import）。为避免侵入既有用例编号注释，放在主 try 块内、首个「点击遮罩关闭」用例之前：

```java
            // ---- A3：编程式关闭 / isShowing / 用户关闭锁 ----
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    assert AstDrawer.isShowing(jfHolder[0]) : "抽屉打开后 isShowing=true";
                    AstDrawer.setUserCloseEnabled(jfHolder[0], false);
                    assert !AstDrawer.isUserCloseEnabled(jfHolder[0]) : "开发者锁已置位";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            // 锁定期：× 关不掉（找 × 并 doClick）；Esc 直喂同链路被锁
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    AstCloseButton x = findCloseButton(cardHolder[0]);
                    assert x != null : "找到抽屉 ×";
                    assert !x.isEnabled() : "锁定期抽屉 × 应禁用";
                    x.doClick();
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            AwaitUtil.edtAwait(() -> AstDrawer.isShowing(jfHolder[0]), 3000, "锁定期抽屉仍在（× 无效）");
            // Esc（gp WHEN_IN_FOCUSED_WINDOW action）锁定路径：直接调 action 验证（平台差异免疫）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    javax.swing.ActionMap am = ((javax.swing.JComponent) jfHolder[0].getGlassPane()).getActionMap();
                    javax.swing.Action a = am != null ? am.get("ast-drawer-close") : null;
                    if (a != null) a.actionPerformed(new ActionEvent(this, 0, "esc"));
                    assert AstDrawer.isShowing(jfHolder[0]) : "锁定期 Esc 不应关抽屉";
                } catch (Throwable t) { err[0] = t; }
            }});
            if (err[0] != null) throw new RuntimeException(err[0]);
            // 解锁 → 代码 close 关闭 → onClosed 回调（closed[0] 在首个用例已注册）
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDrawer.setUserCloseEnabled(jfHolder[0], true);
                AstDrawer.close(jfHolder[0]);
            }});
            AwaitUtil.edtAwait(() -> !AstDrawer.isShowing(jfHolder[0]), 3000, "代码 close 越锁关闭抽屉");
            AwaitUtil.edtAwait(() -> closed[0], 3000, "代码 close 触发 onClosed");
```

注意：原首用例的结尾本来就点遮罩关闭并断言 `closed`；**插入位置要放在「找到 cardHolder」与「点击遮罩关闭」之间**，并把原遮罩关闭断言保留在后面（解锁状态点遮罩仍可关）。执行时先读上下文再插。另在守卫区（547 行 non-RPC 断言后）追加：

```java
        threw = false;
        try { AstDrawer.close(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer close(null) IAE"; threw = false;
        try { AstDrawer.isShowing(null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer isShowing(null) IAE"; threw = false;
        try { AstDrawer.setUserCloseEnabled(null, false); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "A3 drawer setUserCloseEnabled(null) IAE";
        AstDrawer.close(new Window((Frame) null) {});                 // 非 RPC：无操作
        assert !AstDrawer.isShowing(new Window((Frame) null) {});     // 非 RPC：false
```

辅助方法（文件尾部 selfCheck 辅助区）：

```java
    /** A3 自检辅助：BFS 找抽屉卡片内的 ×。 */
    private static AstCloseButton findCloseButton(Container root) {
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(root);
        while (!q.isEmpty()) {
            Component c = q.poll();
            if (c instanceof AstCloseButton) return (AstCloseButton) c;
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        return null;
    }
```

（若该文件已有同款 BFS（如 findLabel），复用改写。）

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDrawer
```
Expected: 编译失败含 `close(Window)` / `isShowing` / `setUserCloseEnabled`。

- [ ] **Step 3: 实现**

类体（`setResizeEnabled` 区块后）：

```java
    // ==================== A3：编程式关闭与状态查询 ====================

    /** A3：关闭 owner 上当前抽屉（滑出动画 + onClosed 回调）。幂等；无抽屉时无操作。 */
    public static void close(final Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            closeOnEdt(owner);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { closeOnEdt(owner); }});
        }
    }

    private static void closeOnEdt(Window owner) {
        DrawerPanel card = currentDrawer(owner);
        if (card != null) card.close();
    }

    /**
     * A3：owner 上是否有抽屉正在显示（滑出动画开始即算不显示）。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isShowing(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        return currentDrawer(owner) != null;
    }

    /**
     * A3：允许/禁止用户关闭当前抽屉（×、Esc、点遮罩）。程序 close 不受影响；随卡片生命周期。
     *
     * @param owner 宿主窗口（非 null；非 RootPaneContainer / 无抽屉时无操作）
     * @throws IllegalArgumentException owner 为 null
     */
    public static void setUserCloseEnabled(final Window owner, final boolean enabled) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setUserCloseEnabledOnEdt(owner, enabled);
        } else {
            SwingUtilities.invokeAndWait0: ;
        }
    }
```

**（上面 setUserCloseEnabled 的非 EDT 分支是故意留白的占位——不要照抄！正确实现：）**

```java
    public static void setUserCloseEnabled(final Window owner, final boolean enabled) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        if (SwingUtilities.isEventDispatchThread()) {
            setUserCloseEnabledOnEdt(owner, enabled);
        } else {
            SwingUtilities.invokeLater(new Runnable() { public void run() { setUserCloseEnabledOnEdt(owner, enabled); }});
        }
    }

    private static void setUserCloseEnabledOnEdt(Window owner, boolean enabled) {
        DrawerPanel card = currentDrawer(owner);
        if (card != null) card.setUserClosable(enabled);
    }

    /**
     * A3：开发者锁当前值。无抽屉时返回 true。
     *
     * @param owner 宿主窗口（非 null）
     * @throws IllegalArgumentException owner 为 null
     */
    public static boolean isUserCloseEnabled(Window owner) {
        if (owner == null) throw new IllegalArgumentException("owner must not be null");
        DrawerPanel card = currentDrawer(owner);
        return card == null || card.isUserClosable();
    }

    /** 按 CARD_KEY 定位当前抽屉卡片（EDT 调用；非 RPC / 无卡返回 null）。 */
    static DrawerPanel currentDrawer(Window owner) {
        if (!(owner instanceof RootPaneContainer)) return null;
        Object card = ((RootPaneContainer) owner).getRootPane().getClientProperty(CARD_KEY);
        return card instanceof DrawerPanel ? (DrawerPanel) card : null;
    }
```

DrawerPanel 增加锁（`maskCloser` 字段后）：

```java
        /** A3 开发者锁：false = × / Esc / 遮罩不可关闭（close() 程序路径不受限）。新卡默认 true。 */
        private boolean userClosable = true;

        /** A3：设置开发者锁（EDT）。 */
        void setUserClosable(boolean v) { userClosable = v; updateCloseAffordances(); }

        /** A3：开发者锁当前值。 */
        boolean isUserClosable() { return userClosable; }

        /** A3：用户关闭是否可用（抽屉无处理中语义；签名与 DialogCardPanel 对齐，FormDrawer 复用）。 */
        boolean isCancelUsable() { return userClosable; }

        /** A3：按锁状态刷新 × 可用性。 */
        void updateCloseAffordances() {
            if (closeBtnRef != null) closeBtnRef.setEnabled(userClosable);
        }
```

`buildLayout` 里 `AstCloseButton closeBtn` 创建后存字段 `closeBtnRef`（新增 `private AstCloseButton closeBtnRef;`）。**close() 加锁闸但程序路径直连**：

```java
        /** 关闭抽屉（用户路径经锁闸；openNew 的 closeHandler/Esc/遮罩均属用户路径）。 */
        void close() {
            close(true);
        }

        /**
         * @param userInitiated true = 用户路径（× /Esc/遮罩/取消按钮），受开发者锁约束；
         *                      false = 程序路径（AstDrawer.close 静态门面），越锁直关
         */
        void close(boolean userInitiated) {
            if (userInitiated && !isCancelUsable()) return;
            if (onClose != null) onClose.run();
        }
```

遮罩 `maskCloser.mousePressed` 与 Esc action `ast-drawer-close` 都已调 `card.close()`——保持不动（走用户路径锁闸）。**程序路径**：`closeOnEdt` 调 `card.close(false)`。

`isShowing` 语义：closeHandler 收口把 CARD_KEY 置 null（滑出动画完成后）——但 spec 要求「滑出动画**开始**即算不显示」。因此 `close(boolean)` 里在调 onClose 前先把卡片标记为已开始关闭：给 DrawerPanel 加 `boolean closing;`，`close(boolean)` 入口置 `closing = true;`；`currentDrawer` 判 `card instanceof DrawerPanel && !((DrawerPanel) card).closing`——更简单：close 入口直接 `rpc.getRootPane().putClientProperty(CARD_KEY, null)` 不行（closeHandler 收口还要用 card 引用，已有 holder 持有，安全）。**采用 closing 标记方案**：

```java
        /** A3：已开始关闭（isShowing 即 false；二次 close 幂等闸）。 */
        boolean closing;

        void close(boolean userInitiated) {
            if (closing) return;                       // 幂等
            if (userInitiated && !isCancelUsable()) return;
            closing = true;
            if (onClose != null) onClose.run();
        }
```

（show 的「替换旧抽屉」路径调 `prev.stopSlide()` 等不走 close()——补 `prev.closing = true;` 保持 isShowing 口径一致。）

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstDrawer
```
Expected: `AstDrawer self-check OK`。回归点：原遮罩关闭/替换语义用例全过。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstDrawer.java
git commit -m "feat(ui): AstDrawer 编程式关闭三件套——close/isShowing/setUserCloseEnabled/isUserCloseEnabled；×/Esc/遮罩走开发者锁闸，closing 标记对齐 isShowing 语义"
```

---

### Task 5: AstFormDialog 弃反射 + AsyncSubmitListener + close/isShowing/setOnCancel

**Files:**
- Modify: `src/org/swelement/composite/AstFormDialog.java`

**Interfaces:**
- Consumes: Task 3 的七参 `AstDialog.show(..., ConfirmHandler)`（本任务还需要 preShowHook 装配分步——**采用八参私有版公开为包内可用的静态装配口**：`AstDialog.showWithHook(owner,title,okText,cancelText,body,cb,onConfirm,preShowHook)` 包私有静态；若 Task 3 未提供，本任务先在 AstDialog 加包私有重载）、`AstDialog.close/isShowing/setUserCloseEnabled`、`AstDialog.Completion`
- Produces:
  - `public interface AsyncSubmitListener { void onSubmit(Map<String, String> values, AstDialog.Completion done); }`
  - `public void show(Window owner, AsyncSubmitListener listener)`
  - `public void close()` / `public boolean isShowing()`
  - `public AstFormDialog setOnCancel(Runnable r)`

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 追加用例（放在既有 setAsync 用例之后、尾部辅助方法之前；沿用 `f`（宿主 JFrame 字段，若变量名不同以实际为准）与 `err` 范式）：

```java
            // ---- A3：AsyncSubmitListener —— 组件托管异步（loading/锁/防重复） ----
            final AstDialog.Completion[] fdDone = {null};
            final int[] fdCalls = {0};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步保存",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) {
                                fdCalls[0]++;
                                fdDone[0] = done;      // 不立即结算 → 处理中
                            }
                        });
            }});
            AwaitUtil.edtAwait(() -> fdDone[0] != null, 3000, "异步监听已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDialogCard(f);
                assert card != null : "处理中卡片仍在";
                AstButton ok = findOkButton(card);
                assert ok.isLoading() : "处理中确定按钮 loading";
                // 防重复：再点一次不重复回调
                ok.doClick();
                assert fdCalls[0] == 1 : "处理中重复提交不应再回调, calls=" + fdCalls[0];
            }});
            final Thread fdBg = new Thread(new Runnable() { public void run() { fdDone[0].success(); }});
            fdBg.start(); fdBg.join(2000);
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "后台 success 关窗");
            assert fdCalls[0] == 1 : "success 后不再回调";

            // ---- A3：fail(message) 恢复 + 开发者锁保持 + onCancel 时机 ----
            final boolean[] onCancelCalled = {false};
            final AstDialog.Completion[] fdDone2 = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDialog("异步失败",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .setOnCancel(new Runnable() { public void run() { onCancelCalled[0] = true; }})
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) { fdDone2[0] = done; }
                        });
            }});
            AwaitUtil.edtAwait(() -> fdDone2[0] != null, 3000, "第二次异步回调");
            fdBg.run();   // 复用线程对象不允许——改为下面一行（每次新线程）
```

**修正**（`fdBg.run()` 不要写）：

```java
            new Thread(new Runnable() { public void run() { fdDone2[0].fail("模拟网络错误"); }});
```

（应 `start()` 并 `join(2000)`——上面代码块补 `start/join`。）继续：

```java
            AwaitUtil.edtAwait(() -> {
                JComponent card = findDialogCard(f);
                return card != null && findOkButton(card) != null && !findOkButton(card).isLoading();
            }, 3000, "fail 恢复按钮");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert !onCancelCalled[0] : "失败保窗不触发 onCancel";
                AstFormDialog fdThis = null;   // close() 实例法：见下一用例（本用例用静态门面清理）
                AstDialog.close(f);
            }});
            AwaitUtil.edtAwait(() -> findDialogCard(f) == null, 3000, "fail 用例清理");
            assert onCancelCalled[0] : "close()（按取消）触发 onCancel";

            // ---- A3：实例 close()/isShowing() 不误关他人 ----
            final AstFormDialog keeper = new AstFormDialog("被顶替",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { keeper.show(f, noopListener()); }});
            AwaitUtil.edtAwait(() -> keeper.isShowing(), 3000, "keeper 显示");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstMessageBox.alert(f, "顶替");       // 二次 show 顶掉 keeper
            }});
            AwaitUtil.edtAwait(() -> AstDialog.isShowing(f), 3000, "MessageBox 卡在");
            keeper.close();                           // 不应误关 MessageBox 的卡
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                assert AstDialog.isShowing(f) : "keeper.close 不误关他人卡片";
                assert !keeper.isShowing() : "keeper 已被顶替";
            }});
            AstDialog.close(f);
```

守卫区（「null listener」断言后）：

```java
        threw = false;
        try { new AstFormDialog("t").show(new javax.swing.JFrame(), (AstFormDialog.AsyncSubmitListener) null); }
        catch (IllegalArgumentException e) { threw = true; }
        assert threw : "A3 async show null listener";
```

（显式转型消歧——同参位两个重载都收 null。）

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.composite.AstFormDialog
```
Expected: 编译失败含 `AsyncSubmitListener` / `close()` / `isShowing()` / `setOnCancel`。

- [ ] **Step 3: 实现**

新增接口（SubmitListener 之后）：

```java
    /** A3：异步提交监听——组件托管 loading/关闭锁/防重复；耗时操作自起线程，完成后 done.success()/fail()。 */
    public interface AsyncSubmitListener {
        /**
         * 提交回调（EDT 上执行）。
         * @param values 全部字段值（标签 → 表单值串）
         * @param done   结算句柄：success() 关窗；fail()/fail(msg) 保窗恢复按钮（msg 弹 AstMessage.error）
         */
        void onSubmit(Map<String, String> values, AstDialog.Completion done);
    }
```

字段（`async` 字段后）：`private Runnable onCancel;` 与会话态 `private JComponent activeCard;`（本次 show 的卡片引用，close()/isShowing() 判属）。

**openOnEdt 改造**（核心）：
1. `AstDialog.show(...)` 六参调用改为 `AstDialog.show(owner, title, okText, cancelText, body, null, confirmGate(listener 分派), preShowHook 装配分步 UI)`——若 Task 3 的八参版未开放包内入口，在 AstDialog 加包私有静态：

```java
    /** A3 包内装配口：show + 确认通道 + 挂卡后回调（FormDialog 分步 UI 装配用；ui 包内可见）。 */
    static void showWithHook(Window owner, String title, String okText, String cancelText,
                             JComponent body, ResultCallback cb, ConfirmHandler onConfirm, Runnable afterMount) {
        show(owner, title, okText, cancelText, body, cb, onConfirm, afterMount);
    }
```

（composite 不同包！包私有不可见——**改为 public 但 javadoc 标注「框架内部门面，业务侧请用 show/close 组合」**。这是唯一妥协点：AstFormDialog 在 org.swelement.composite，AstDialog 在 org.swelement.ui，跨包只能 public。命名低调：`showForFramework`。）

2. 删除 `hookCardConfirm` 整个方法与 `GuardedConfirm` 接口；`findDialogCard` 保留（close() 判属用）。
3. 确认闸主体搬进 ConfirmHandler（原 GuardedConfirm.run 的分步校验/全量校验逻辑原样），末步提交分派：

```java
    /** 确认闸（ConfirmHandler 形态）：分步推进/校验 → 同步 SubmitListener 或异步 AsyncSubmitListener。 */
    private AstDialog.ConfirmHandler confirmGateFor(final Object listener) {
        return new AstDialog.ConfirmHandler() {
            public void onConfirm(final AstDialog.Completion done) {
                // ……原 hookCardConfirm 的 GuardedConfirm.run 主体：分步/校验逻辑原样……
                // 末步通过后：
                if (listener instanceof AsyncSubmitListener) {
                    ((AsyncSubmitListener) listener).onSubmit(collectValues(), done);   // 处理中由卡片接管
                    return;
                }
                SubmitListener sync = (SubmitListener) listener;
                boolean close = false;
                AstButton okBtn = activeCard != null ? findOkButton(activeCard) : null;
                try {
                    if (async && okBtn != null) {
                        okBtn.setLoadingText(AstMessages.get("formdialog.saving"));
                        okBtn.setLoading(true);
                    }
                    close = sync.onSubmit(collectValues());
                } catch (Throwable t) {
                    System.err.println("AstFormDialog: SubmitListener threw (dialog kept open): "
                            + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
                } finally {
                    if (async && okBtn != null && !close) okBtn.setLoading(false);
                }
                if (close) done.success(); else done.fail();
            }
        };
    }
```

（`Object listener` 分派是为一个 ConfirmHandler 服务两种 show；也可拆两个私有方法——执行者可按可读性选择，**对外签名不变**。）

4. 新 show 重载：

```java
    /** A3：异步提交显示（组件托管 loading/关闭锁/防重复）。IAE 同步版。 */
    public void show(final Window owner, final AsyncSubmitListener listener) {
        if (listener == null) throw new IllegalArgumentException("listener must not be null");
        showImpl(owner, listener);
    }

    public void show(final Window owner, final SubmitListener listener) {
        if (listener == null) throw new IllegalArgumentException("listener must not be null");
        showImpl(owner, listener);
    }
```

原 show 校验逻辑（owner null/RPC）抽 `showImpl`。openOnEdt 里挂卡后 `activeCard = findDialogCard(owner)`。

5. close/isShowing/setOnCancel：

```java
    /** A3：编程式关闭本实例弹窗（按取消处理：触发 onCancel；处理中也可关——过期结算由卡片忽略）。 */
    public void close() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() { public void run() { close(); }});
            return;
        }
        if (activeCard == null || activeCard.getParent() == null) return;   // 已关/被顶替：无操作
        AstDialog.close(getOwnerWindow());        // 按窗口关 = 本实例的卡（activeCard 仍挂载时必是本实例）
        activeCard = null;
    }

    /** A3：本实例弹窗是否显示（EDT）。 */
    public boolean isShowing() {
        return activeCard != null && activeCard.getParent() != null;
    }

    /** A3：注册取消回调（未提交成功而关闭时触发：取消/Esc/×/遮罩/close()/被顶替；传 null 清除）。 */
    public AstFormDialog setOnCancel(Runnable r) { this.onCancel = r; return this; }
```

onCancel 的触发点：ResultCallback 传 `resultCode -> { if (resultCode == RESULT_CANCEL && onCancel != null) onCancel.run(); }`——**注意被顶替路径**（finalizeCancel 也回调 RESULT_CANCEL，天然覆盖）。getOwnerWindow 为新增私有辅助（沿 activeCard 向上找 Window；或 show 时存 owner 字段——**用 owner 字段更稳**：新增 `private Window activeOwner;`，show 时赋值）。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.composite.AstFormDialog
```
Expected: `AstFormDialog self-check OK`。回归点：⑻ setAsync 三用例（同步路行为不变）、分步用例全过。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/composite/AstFormDialog.java src/org/swelement/ui/AstDialog.java
git commit -m "feat(composite): AstFormDialog 弃反射走确认通道——AsyncSubmitListener/close/isShowing/setOnCancel；同步契约不变；hookCardConfirm 删除"
```

---

### Task 6: AstFormDrawer 弃反射 + 异步 + setOnCancel

**Files:**
- Modify: `src/org/swelement/composite/AstFormDrawer.java`

**Interfaces:**
- Consumes: Task 4 的 `AstDrawer.close/setUserCloseEnabled/isUserCloseEnabled`、`AstDialog.Completion`、Task 5 的 `AstFormDialog.AsyncSubmitListener`
- Produces:
  - `public void show(Window owner, AstFormDialog.AsyncSubmitListener listener)`
  - `public void close()` / `public boolean isShowing()`
  - `public AstFormDrawer setOnCancel(Runnable r)`

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 追加（沿用 `f` 宿主与既有 findDrawerCard/findPrimaryButton 辅助）：

```java
            // ---- A3：AsyncSubmitListener（抽屉版）——处理中锁 + 取消按钮禁用 + fail 恢复 + 开发者锁保持 ----
            final AstDialog.Completion[] drDone = {null};
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                new AstFormDrawer("异步抽屉",
                        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true).defaultValue("已填"))
                        .show(f, new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(Map<String, String> values, AstDialog.Completion done) { drDone[0] = done; }
                        });
            }});
            AwaitUtil.edtAwait(() -> drDone[0] != null && findDrawerCard(f) != null, 3000, "异步抽屉已回调");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                AstButton ok = findPrimaryButton(card);
                assert ok.isLoading() : "抽屉处理中按钮 loading";
                ok.doClick();
                // 取消按钮（DEFAULT）应禁用
                AstButton cancel = findButtonByText(card, AstMessages.get("messagebox.button.cancel"));
                assert cancel != null && !cancel.isEnabled() : "处理中自带取消按钮禁用";
            }});
            new Thread(new Runnable() { public void run() { drDone[0].fail(); }});
```

**修正**：上面 new Thread 需 `.start()` + `join(2000)`；继续：

```java
            AwaitUtil.edtAwait(() -> {
                JComponent card = findDrawerCard(f);
                return card != null && !findPrimaryButton(card).isLoading();
            }, 3000, "fail 恢复");
            // 开发者锁保持：先锁 → 提交失败 → 仍锁（取消按钮仍禁用、× 仍禁用）
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                AstDrawer.setUserCloseEnabled(f, false);
                AstButton ok = findPrimaryButton(findDrawerCard(f));
                ok.doClick();
            }});
            AwaitUtil.edtAwait(() -> drDone2Ready(drDone), 3000, "第二次提交回调");
```

（`drDone2Ready` 为局部 lambda 不便复用——执行者写法：上一用例 fail 后重新 doClick 会再回调一次，把 `drDone[0]` 覆盖；等待条件用 `drDone[0] != 上面那个旧引用`，即再声明 `final AstDialog.Completion[] drDonePrev = {drDone[0]};` 后 `edtAwait(() -> drDone[0] != drDonePrev[0])`。）继续：

```java
            new Thread(new Runnable() { public void run() { drDone[0].fail(); }}).start();  // 补 join
            AwaitUtil.edtAwait(() -> !AstDrawer.isUserCloseEnabled(f), 3000, "开发者锁保持");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                JComponent card = findDrawerCard(f);
                AstButton cancel = findButtonByText(card, AstMessages.get("messagebox.button.cancel"));
                assert !cancel.isEnabled() : "开发者锁下取消按钮仍禁用";
                cancel.doClick();
            }});
            AwaitUtil.edtAwait(() -> findDrawerCard(f) != null, 3000, "开发者锁下点取消不关抽屉");
            AstDrawer.setUserCloseEnabled(f, true);
            AstDrawer.close(f);
            AwaitUtil.edtAwait(() -> findDrawerCard(f) == null, 3000, "代码 close 收尾");

            // ---- A3：实例 close()/isShowing/onCancel ----
            final boolean[] drCancelled = {false};
            final AstFormDrawer fd2 = new AstFormDrawer("onCancel 用例",
                    new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT));
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                fd2.setOnCancel(new Runnable() { public void run() { drCancelled[0] = true; }})
                   .show(f, new AstFormDialog.SubmitListener() {
                       public boolean onSubmit(Map<String, String> values) { return true; }
                   });
            }});
            AwaitUtil.edtAwait(() -> fd2.isShowing(), 3000, "fd2 显示");
            javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { fd2.close(); }});
            AwaitUtil.edtAwait(() -> !fd2.isShowing(), 3000, "fd2.close 关闭");
            assert drCancelled[0] : "close() 触发 onCancel";
```

对比度断言（spec §8.7）追加在处理中用例内：

```java
                org.swelement.core.ElementTheme.assertContrast(
                        org.swelement.core.theme.ThemeManager.getCurrent().getTextRegular(),
                        org.swelement.core.theme.ThemeManager.getCurrent().getFillBase(),
                        "A3 AstFormDrawer 处理中取消按钮禁用文字 AA");
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.composite.AstFormDrawer
```
Expected: 编译失败含 `AsyncSubmitListener`（show 重载）/ `close()` / `isShowing()` / `setOnCancel`。

- [ ] **Step 3: 实现**

删除 `closeDrawerCard` 方法与类注释 54-61 行反射描述；取消按钮 listener 改为 `if (isUserCloseBlocked()) return; AstDrawer.close(ownerRef)`；提交成功路径 `closeDrawerCard(card)` → `AstDrawer.close(activeOwner)`；自检里两处 `closeDrawerCard(...)` 调用 → `AstDrawer.close(f)`。

新增状态字段（`settled` 旁）：

```java
    /** A3：本次 show 宿主与取消回调。 */
    private Window activeOwner;
    private Runnable onCancel;
    /** A3：进入处理中前的开发者锁快照（fail 恢复用——保留开发者锁）。 */
    private boolean closableBeforeProcessing = true;
```

新 show 重载（同 Task 5 范式抽 showImpl）+ `runConfirmGate` 末步分派：

```java
        if (listener instanceof AstFormDialog.AsyncSubmitListener) {
            ((AstFormDialog.AsyncSubmitListener) listener).onSubmit(collectValues(), drawerCompletion());
            return;
        }
        // 同步路原样……（async loading 外观保留）
```

drawerCompletion（自实现 Completion，遵循只一次/EDT 化/过期忽略）：

```java
    /** A3：抽屉版 Completion——自实现（无 AstDialog 卡片托管）：处理中态自持。 */
    private AstDialog.Completion drawerCompletion() {
        return new AstDialog.Completion() {
            private boolean settledOnce;
            public void success() { settle(true, null); }
            public void fail() { settle(false, null); }
            public void fail(String message) { settle(false, message); }
            private void settle(final boolean ok, final String msg) {
                if (settledOnce) return;
                settledOnce = true;
                Runnable edt = new Runnable() { public void run() {
                    if (card == null || settled) return;     // 已关/已顶替：过期忽略
                    submitButton.setLoading(false);
                    AstDrawer.setUserCloseEnabled(activeOwner, closableBeforeProcessing);  // 恢复开发者锁快照
                    cancelButtonRef.setEnabled(closableBeforeProcessing);
                    if (ok) { settled = true; AstDrawer.close(activeOwner); }
                    else if (msg != null && !msg.isEmpty()) AstMessage.error(activeOwner, msg);
                }};
                if (SwingUtilities.isEventDispatchThread()) edt.run();
                else SwingUtilities.invokeLater(edt);
            }
        };
    }
```

（`cancelButtonRef`：openOnEdt 里取消按钮存字段；进入处理中时 `closableBeforeProcessing = AstDrawer.isUserCloseEnabled(owner); AstDrawer.setUserCloseEnabled(owner, false); cancelButtonRef.setEnabled(false); submitButton.setLoadingText(...); submitButton.setLoading(true);`——抽屉无 AstDialog 卡片，**不依赖** Task 3 的 enterProcessing。）

close/isShowing/setOnCancel（同 Task 5 范式；close 用 `AstDrawer.close(activeOwner)`，判属用 `card` 字段 `getParent() != null`）。**onCancel 挂接**：openOnEdt 的 `AstDrawer.show(owner, ..., null)` 最后参改传：

```java
        AstDrawer.show(owner, AstDrawer.Direction.RIGHT, title, body, width, new Runnable() { public void run() {
            if (submittedThisSession[0]) return;       // 提交成功路不触发
            if (onCancel != null) onCancel.run();
        }});
```

（`submittedThisSession`：runConfirmGate 成功路置位的 boolean[] 会话旗标——成功关抽屉时 onClosed 不该误报取消；实现为字段 `private boolean submittedOk;`，每次 show 重置 false，success 结算前置 true。）

isUserCloseBlocked 辅助：`private boolean isUserCloseBlocked() { return activeOwner != null && !AstDrawer.isUserCloseEnabled(activeOwner); }`——取消按钮 listener 直接用它（开发者锁/处理中锁统一）。**注意 AstMessage import 补上**（`org.swelement.ui.AstMessage`）。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.composite.AstFormDrawer
```
Expected: `AstFormDrawer self-check OK`。回归点：⑺ setAsync 用例（同步路不变）、⑻ 分步用例全过。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/composite/AstFormDrawer.java
git commit -m "feat(composite): AstFormDrawer 弃反射走 AstDrawer.close/setUserCloseEnabled——AsyncSubmitListener/close/isShowing/setOnCancel；处理中态自持+开发者锁快照恢复；AA 断言"
```

---

### Task 7: 门禁——组合层禁止 setAccessible

**Files:**
- Modify: `tools/CompositeBoundaryCheck.java`

**Interfaces:**
- Consumes: 既有 `collectJavaFiles(Path)` / `violations` 计数器 / 退出码约定（0/1/2）
- Produces: 规则 ③「composite 包源码禁止 `.setAccessible(`」；对 Task 5/6 已删反射的代码库跑必须绿

- [ ] **Step 1: 写失败验证（RED——先证明门禁会红）**

临时造违规源验证门禁行为（**不提交这个违规文件**）：

```bash
cd "D:/Program Files/code/swing-element-ui"
"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -cp out -d out tools/CompositeBoundaryCheck.java
printf 'class FakeBad {\n    void x() throws Exception { this.getClass().getDeclaredField("a").setAccessible(true); }\n}\n' > src/org/swelement/composite/_FakeBad.java
"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -cp out CompositeBoundaryCheck . ; echo "exit=$?"
rm src/org/swelement/composite/_FakeBad.java
```
Expected: 现版门禁输出 `CompositeBoundaryCheck OK`、exit=0——**违规未被抓**（这就是 RED：规则不存在）。

- [ ] **Step 2: 实现规则**

类常量区加：

```java
    /** 规则③：组合层禁止穿透基础件的反射（A3 弃反射守护；正则匹配调用形态）。 */
    private static final Pattern SET_ACCESSIBLE =
            Pattern.compile("\\.setAccessible\\s*\\(");
```

main 的规则②之后加：

```java
        // ③ A3：组合层源码零 setAccessible（穿透基础件内部结构的反射——经公开 API 承载，
        //    2026-11-07 A3 批弃用；新增即违规）
        checkNoSetAccessible(src.resolve("composite"));
```

方法区加：

```java
    /** 断言 composite 包源码无 .setAccessible( 调用（A3 守护）。 */
    private static void checkNoSetAccessible(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            List<String> lines;
            try {
                lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.err.println("FAIL " + f + " 无法读取: " + e.getMessage());
                violations++;
                continue;
            }
            for (int i = 0; i < lines.size(); i++) {
                if (SET_ACCESSIBLE.matcher(lines.get(i)).find()) {
                    violations++;
                    System.err.println("FAIL " + f + ":" + (i + 1)
                            + " 组合层禁止 setAccessible（穿透基础件内部——用基础层公开 API 承载；A3 弃反射裁定）: "
                            + lines.get(i).trim());
                }
            }
        }
    }
```

类 javadoc 的断言清单补一行 `3. 组合层零 setAccessible 反射（A3）`。

- [ ] **Step 3: 正反用例验证（GREEN）**

正向（违规被抓）：

```bash
"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -cp out -d out tools/CompositeBoundaryCheck.java
printf 'class FakeBad {\n    void x() throws Exception { this.getClass().getDeclaredField("a").setAccessible(true); }\n}\n' > src/org/swelement/composite/_FakeBad.java
"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -cp out CompositeBoundaryCheck . ; echo "exit=$?"
rm src/org/swelement/composite/_FakeBad.java
```
Expected: 输出 `FAIL ..._FakeBad.java:2 组合层禁止 setAccessible...`，`CompositeBoundaryCheck: FAILED, 1 处违规`，exit=1。

反向（真实代码库通过）：

```bash
"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -cp out CompositeBoundaryCheck . ; echo "exit=$?"
```
Expected: `CompositeBoundaryCheck OK`，exit=0（Task 5/6 已删反射；若红，说明有残留 setAccessible——回去修，不许放宽规则）。

- [ ] **Step 4: Commit**

```bash
git add tools/CompositeBoundaryCheck.java
git commit -m "feat(tools): 边界门禁规则③——组合层零 setAccessible（A3 弃反射守护；正反用例验证）"
```

---

### Task 8: 文档同步

**Files:**
- Modify: `docs/components/dialog.md` / `docs/components/drawer.md` / `docs/components/formdialog.md` / `docs/components/formdrawer.md` / `docs/components/messagebox.md` / `docs/framework/api-checklist.md` / `docs/deep-dive/modal-stack.md` / `CHANGELOG.md` / 源码 javadoc（SubmitListener 与两个类注释已在 Task 5/6 改，此处补漏）

**Interfaces:**
- Consumes: Task 1-6 的最终 API 签名（写文档时以源码为准逐字核对）
- Produces: DocSnippetCheck 可编译的示例（文档 java 块会被真编译）

- [ ] **Step 1: dialog.md**

「Dialog 方法」表（约 98-111 行）追加四行：

```markdown
| close | 关闭当前对话框（默认按取消结算） | Window owner | void |
| close | 以指定结果码关闭 | Window owner, int resultCode（RESULT_OK / RESULT_CANCEL） | void |
| isShowing | 是否有对话框正在显示 | Window owner | boolean |
| setUserCloseEnabled / isUserCloseEnabled | 禁止/允许用户关闭（取消/×/Esc/遮罩；程序 close 不受限；随卡片生命周期） | Window owner, boolean / Window owner | void / boolean |
```

表格后追加「编程式关闭与确认通道（A3）」小节（含可编译示例——DocSnippetCheck 会编译，import 与类名必须真实）：

````markdown
## 编程式关闭与确认通道（A3）

- `AstDialog.close(owner)` / `close(owner, resultCode)`：异步保存完成后编程式关窗；
  无对话框时无操作，重复调用幂等。
- `AstDialog.setUserCloseEnabled(owner, false)`：锁住用户关闭（取消按钮与 × 显示为禁用），
  代码 close 不受影响；卡片关闭后失效。
- **确认通道**：`show(..., ConfirmHandler)` 重载——点确定/Enter 先回调 `onConfirm(done)`；
  返回时未结算则进入处理中（确定按钮 loading + 用户关闭锁定 + 忽略重复确认），
  后台 `done.success()` 关窗 / `done.fail(msg)` 保窗恢复并弹错误提示。结算只生效一次，
  弹窗已关闭后到达的结算静默忽略。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("确认导入批次 LOT-2601？"));

AstDialog.show(frame, "导入确认", "开始导入", "取消", body, null, new AstDialog.ConfirmHandler() {
    public void onConfirm(final AstDialog.Completion done) {
        AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
            public Boolean run() throws Exception { return daoImport(); /* 假想耗时导入 */ }
        }, new AsyncTasks.SuccessCallback<Boolean>() {
            public void onSuccess(Boolean r) { done.success(); }
        }, new AsyncTasks.FailureCallback() {
            public void onFailure(Exception e) { done.fail(e.getMessage()); }
        });
    }   // 返回时未结算 → 处理中：按钮 loading、四路用户关闭锁定、重复确认忽略
});
```
````

（示例中 `daoImport()` 会被 DocSnippetCheck 编译——**换成完整可编译写法**：`public Boolean run() throws Exception { Thread.sleep(100); return Boolean.TRUE; }`。执行者落地时以编译通过为准。）

- [ ] **Step 2: drawer.md**

「Drawer 方法」表追加 close / isShowing / setUserCloseEnabled / isUserCloseEnabled 四行（同 dialog 格式）；表格后加一段：

```markdown
## 编程式关闭与用户关闭锁（A3）

- `AstDrawer.close(owner)`：滑出关闭并触发 onClosed；无抽屉时无操作。
- `AstDrawer.setUserCloseEnabled(owner, false)`：锁住 × / Esc / 点遮罩；程序 close 不受影响。
- 抽屉没有确定按钮，无确认通道；表单型抽屉的异步提交用 `AstFormDrawer`。
```

- [ ] **Step 3: formdialog.md**

1. 实例配置表（34-43 行）改：`setAsync` 行标注「**已弃用**（兼容保留；新代码用 AsyncSubmitListener，见下）」；表尾追加三行：`show(Window, AsyncSubmitListener)` / `close()` / `isShowing()` / `setOnCancel(Runnable)`。
2. 「setAsync（异步提交）」节（84-110 行）整节替换为「异步提交（AsyncSubmitListener，A3）」：

````markdown
## 异步提交（AsyncSubmitListener，A3）

组件托管异步提交：提交校验通过后回调 `onSubmit(values, done)` 并进入处理中——确定按钮
loading（「保存中…」）、取消/×/Esc/遮罩四路用户关闭锁定、重复提交忽略；后台保存完成后
`done.success()` 关窗，`done.fail(msg)` 保窗恢复按钮并弹 `AstMessage.error`。开发者只需
关心保存本身。

```java
import javax.swing.JFrame;
import org.swelement.composite.AstFormDialog;
import org.swelement.framework.AsyncTasks;
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstDynamicForm;

JFrame frame = new JFrame();
new AstFormDialog("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true))
        .setOnCancel(new Runnable() { public void run() { /* 释放编辑锁 */ }})
        .show(frame, new AstFormDialog.AsyncSubmitListener() {
            public void onSubmit(java.util.Map<String, String> values, AstDialog.Completion done) {
                AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
                    public Boolean run() throws Exception { Thread.sleep(1500); return Boolean.TRUE; }
                }, new AsyncTasks.SuccessCallback<Boolean>() {
                    public void onSuccess(Boolean r) { done.success(); }
                }, new AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) { done.fail(e.getMessage()); }
                });
            }
        });
```

`setAsync` 已弃用（同步监听在 EDT 上执行，loading 转不起来；行为兼容保留）。
`onCancel`：未提交成功而关闭（取消/Esc/×/遮罩/`close()`/被新弹窗顶替）时触发；
`close()` 只关本实例的卡片，被顶替后调用不会误关他人；`isShowing()` 查询本实例状态。
````

3. SubmitListener 契约表（74-80 行）的「先返回 false 完成后自行重新提交/关闭」表述删除，改为「异步场景请用 AsyncSubmitListener」。

- [ ] **Step 4: formdrawer.md**

1. API 表 setAsync 行标注弃用；追加 show(Async)/close/isShowing/setOnCancel 行。
2. 「与 AstFormDialog 的差异」节最后一条反射描述整条替换为：「提交成功后的程序化关闭走 `AstDrawer.close` 公开门面（A3 起弃用单点反射）；抽屉版 Completion 处理中态自持（按钮 loading + 关闭锁 + 取消按钮禁用），fail 恢复时保留开发者锁快照。」
3. 文末补一小节「异步提交」三行说明 + 与 formdialog.md 相同示例（把 AstFormDialog 换 AstFormDrawer、去掉 JFrame 部分）。

- [ ] **Step 5: messagebox.md / api-checklist.md / modal-stack.md / CHANGELOG**

1. messagebox.md「MessageBox 方法」表后加一行文字：`AstDialog.close(owner) 可编程式关闭当前消息框（A3）——消息框即 AstDialog 卡片。`
2. api-checklist.md 54 行 `SubmitListener 契约 + setAsync + 九类型清单` → `SubmitListener/AsyncSubmitListener 契约 + close/setOnCancel + 九类型清单（A3）`。
3. modal-stack.md §7 重写：

```markdown
## 7. 异步提交与恢复（A3 重写）

确认通道（ConfirmHandler/Completion）接管提交：onConfirm 返回时未结算 → 处理中
（按钮 loading + 用户关闭锁定 + 重复确认忽略）；done.success()/fail(msg) 结算只生效
一次，卡片已关闭后到达的结算静默忽略。两把锁独立记录（开发者锁 / 处理中锁），处理结束
只解自己的锁。组合层（FormDialog/FormDrawer）经公开确认通道与 close 门面承载，反射已删
（CompositeBoundaryCheck 规则③守护）。无取消按钮 + 确认通道时 Esc 按取消（不再意外提交）。
```

§8 不变式表追加四行：

```markdown
| Completion 结算只生效一次 | A3 selfCheck 钉 |
| 卡片已关闭后的过期结算静默忽略 | A3 selfCheck 钉 |
| 开发者锁与处理中锁独立（fail 只解处理中锁） | A3 selfCheck 钉 |
| 组合层零 setAccessible | CompositeBoundaryCheck 规则③ |
```

4. CHANGELOG.md `## [未发布]` 顶部追加：

```markdown
- **feat(ui,composite): A3 弹层编程式关闭与组件托管异步提交**：AstDialog/AstDrawer 新增 `close(owner[,resultCode])`/`isShowing`/`setUserCloseEnabled`/`isUserCloseEnabled`；AstDialog 新增确认通道 `ConfirmHandler`/`Completion`（处理中锁、只结算一次、过期忽略、无取消钮 Esc=取消）与带通道的 `show` 重载；AstFormDialog/AstFormDrawer 新增 `AsyncSubmitListener`（组件托管 loading/关闭锁/防重复）、`close()`/`isShowing()`/`setOnCancel`，`setAsync` 弃用（行为不变）；组合层两处穿透基础件的反射删除（okAction 挂闸、DrawerPanel.close），`CompositeBoundaryCheck` 新增规则③「组合层零 setAccessible」守护。兼容：全部新增 API，现有代码零改动。
```

- [ ] **Step 6: 验证（DocSnippetCheck + 文档链接）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -cp out DocSnippetCheck . ; echo "exit=$?"
```
Expected: exit=0（示例真编译过）。若报某代码块编译错误：修示例（不要删 ```java 标记）。

- [ ] **Step 7: Commit**

```bash
git add docs/ CHANGELOG.md
git commit -m "docs(a3): 五篇组件文档+modal-stack+CHANGELOG 同步——close/isShowing/setUserCloseEnabled/ConfirmHandler/AsyncSubmitListener；示例过 DocSnippetCheck 真编译"
```

---

### Task 9: 演示页改造 + 全量门禁收口

**Files:**
- Modify: `src/org/swelement/demo/showcase/CompositePages.java`（486-520 行 asyncBtn 用例）
- Modify: `src/org/swelement/framework/util/AstMessages.java` + `src/org/swelement/resources/messages.properties` / `messages_zh_CN.properties` / `messages_en.properties`（只改既有键文案）

**Interfaces:**
- Consumes: Task 5 的 `AsyncSubmitListener`
- Produces: 演示「异步提交」按钮改用新 API；i18n 四源文案更新（无新键）

- [ ] **Step 1: 改演示代码**

CompositePages.java 486-520 行整段替换（保留 `asyncBtn` 与 echo 语义；`finishing`/`submits` 状态简化——不再需要「后台重放提交」的绕路）：

```java
        // ---- 异步提交（A3 AsyncSubmitListener）：组件托管 loading/关闭锁/防重复；
        //      首提 fail("...") 演示恢复+错误提示，次提 success 关窗 ----
        final AstButton asyncBtn = new AstButton(AstMessages.get("demo.formdialog.async-btn"));
        final int[] submits = {0};
        asyncBtn.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                new AstFormDialog(AstMessages.get("demo.formdialog.async-title"),
                        crudFieldSpecs(colName, colType, colQty, types, AstMessages.get("demo.crudpage.mat-1")))
                        .show(ownerOf(asyncBtn), new AstFormDialog.AsyncSubmitListener() {
                            public void onSubmit(final Map<String, String> values, final org.swelement.ui.AstDialog.Completion done) {
                                submits[0]++;
                                AsyncTasks.run(new AsyncTasks.BackgroundTask<Boolean>() {
                                    public Boolean run() throws Exception {
                                        try { Thread.sleep(2000); }               // 2 秒模拟保存往返
                                        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                                        if (submits[0] % 2 == 1) throw new IllegalStateException(
                                                AstMessages.get("demo.formdialog.boom-title"));
                                        return Boolean.TRUE;
                                    }
                                }, new AsyncTasks.SuccessCallback<Boolean>() {
                                    public void onSuccess(Boolean r) {
                                        echo.setText(AstMessages.getFmt("demo.formdialog.async-done",
                                                submits[0], values.get(colName), values.get(colQty)));
                                        done.success();                            // 关窗
                                    }
                                }, new AsyncTasks.FailureCallback() {
                                    public void onFailure(Exception ex) {
                                        echo.setText(AstMessages.getFmt("demo.formdialog.async-boom", submits[0]));
                                        done.fail(ex.getMessage());               // 保窗 + 错误提示
                                    }
                                });
                            }
                        });
            }
        });
```

（`Map` 已在该文件 import——以实际为准，缺则补 `java.util.Map`。）

- [ ] **Step 2: 改 i18n 文案（四源同改，只改既有键）**

| 键 | 新值（zh 默认/messages/messages_zh_CN 同串；en 见下） |
|---|---|
| `demo.formdialog.section` | `弹窗表单（Spec 驱动 · 校验闸 · 同步/异步提交契约）` |
| `demo.formdialog.async-btn` | `异步提交（2 秒延迟 · 首提失败保窗 · 处理中锁定关闭）` |
| `demo.formdialog.async-hint` | `提交期按钮 loading「保存中…」且取消/×/Esc/遮罩锁定；首提模拟失败恢复并可再提交，次提成功关窗` |
| `demo.formdialog.async-boom` | `异步第 {0} 次提交：保存失败（模拟）→ 保窗 + 按钮恢复 + 错误提示，可再次提交` |
| `demo.formdrawer.hint` | 「抽屉编辑」……原串仅把 `SubmitListener / setAsync / setSteps 复用` 改为 `同步/异步提交契约复用` |

en 源（messages_en.properties 同键）：
- `demo.formdialog.section=Form dialog (spec-driven · validation gate · sync/async submit contract)`
- `demo.formdialog.async-btn=Async submit (2s latency · first fails on purpose · close locked while busy)`
- `demo.formdialog.async-hint=During submit the button shows loading and user-close is locked; first submit fails on purpose then recovers, second succeeds and closes`
- `demo.formdialog.async-boom=Async submit #{0}: save failed (simulated) → dialog kept + button restored + error toast, submit again`

四个文件同步改：`AstMessages.java` DEFAULTS、`messages.properties`、`messages_zh_CN.properties`、`messages_en.properties`（键已存在于 BATCH 数组，无需动数组）。

- [ ] **Step 3: 编译 + 演示程序冒烟（能启动即过；不做像素校验）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.demo.ComponentShowcase &
sleep 6 && kill %1
```
Expected: 进程无异常退出（EDT 抛错会打 stderr）。Git Bash 下 `&` + `kill` 可用；或 `timeout 6 java ... || true`。

- [ ] **Step 4: 全量门禁**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c run-checks.bat
```
Expected: 末行 `ALL 223 CHECKS PASSED`（数字随门禁项数；以 `ALL n CHECKS PASSED` 与退出码 0 为准）。任何一项红：按输出定位修复后**重跑全量**——不许跳过。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/demo/showcase/CompositePages.java src/org/swelement/framework/util/AstMessages.java src/org/swelement/resources/
git commit -m "feat(demo): 异步提交演示改用 AsyncSubmitListener——首提失败恢复/次提成功；i18n 四源文案更新（无新键）；全量门禁 223 项绿"
```

---

## Self-Review 记录

1. **Spec 覆盖**：§4.1（Task 1/2/3）§4.2（Task 4）§4.3（Task 5/6）§5.1-5.6（Task 2/3/4/5/6 断言内）§6 对比度（Task 2 断言 + Task 6 AA 断言）§7 动画零新增（无任务需要——复用既有）§8 自检（各 Task Step 1）规则③（Task 7）§9 文档（Task 8）§10 演示（Task 9）§11 兼容（各任务只新增）§12 验收（Task 9 Step 4 全量门禁）——无缺口。spec §4.1 的 `isUserCloseEnabled` 补充已同步进 Task 2/4/6。
2. **占位符扫描**：Task 4 Step 3 曾有一处故意标注的占位写法（setUserCloseEnabled 非 EDT 分支）——已用「正确实现」块紧跟补全并显式警告不要照抄占位；Task 5/6 的 RED 用例里两处行内「修正」注释（new Thread 需 start/join、fdBg 不可复用）已写明正确写法。执行者遇此类标注一律以「正确实现」块为准。
3. **类型一致性**：`currentCard(Window)`（Task 1）→ Task 2/3 复用；`isCancelUsable()`/`updateCloseAffordances()` 两层同名不同实现（Dialog 含 processing、Drawer 恒=isUserClosable）——签名一致是刻意（FormDrawer 统一消费）；`AstDialog.showForFramework`（Task 5 从 showWithHook 改名，跨包必须 public）在 Task 5 Step 3 内说明；`AsyncSubmitListener` 定义在 AstFormDialog（Task 5）、AstFormDrawer 消费（Task 6）签名一致。
4. **任务边界可独立验收**：T1/T2（Dialog 基础）、T3（确认通道）、T4（Drawer）、T5/T6（组合层）、T7（门禁）、T8（文档）、T9（演示+全量）——每任务有独立 GREEN 证据与提交。
