# A1 输入族焦点与提交事件 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 七个输入组件焦点直达内层文本组件（requestFocusInWindow/requestFocus/isFocusOwner/hasFocus 转发 + Tab 不停外层空壳 + 点击装饰区即输入）；AstFloatField 补 addChangeListener；AstInput/AstFloatField 补 addActionListener（回车提交）；AstScanField 公开 getFocusTarget/refocus 并拒绝 addActionListener；清除库内三处「摸内层文本框」生产 workaround。

**Architecture:** 模式由 T1（AstInput）定型：五件套覆写委托内层 + 构造期 `setFocusable(false)` + 外层 mousePressed 转发聚焦；action 通道=内层 JTextField 原生 Enter→ActionEvent 桥接外层 WeakListenerList 多播。后续组件按「直连内层」（TextArea/InputNumber/FloatField）或「委托内嵌 AstInput」（SearchInput/AutoComplete）复制；ScanField 继承 Input 后仅做公开化与 UOE 裁定；最后清理三处消费端并收口文档与全量门禁。

**Tech Stack:** Java 8（本库 lambda 可用，如 `e -> ...`）、Swing、javac/java 命令行、JDK 8 优先（`C:\Program Files\Java\jdk1.8.0_311`）。

**Spec:** `docs/superpowers/specs/2026-11-08-a1-input-focus-design.md`（执行者两份都要读）

## Global Constraints

- Java 8 语法（无 var；lambda/匿名内部类均可，随文件既有风格）。
- 全部为新增公开 API；不改动既有方法签名与行为（两处行为改进=Tab 直达、点击装饰区聚焦，是 spec §5.1 钦定的修复方向）。
- selfCheck 新增等待一律 `AwaitUtil.edtAwait`（`org.swelement.framework.util.AwaitUtil`，包内多数文件已 import；缺则补）。
- 键盘事件投递用「postEvent 到 SystemEventQueue」范式（AstDialog.pressKey 同款）；本计划各任务的测试代码自包含（只用公开 API + Swing/AWT），不依赖各文件私有探针。
- 焦点断言在可见 JFrame 内做（AstDialog/AstDrawer selfCheck 先例）；Tab 停靠点用 `FocusTraversalPolicy` 离屏推导（不投递真实 Tab 键）。
- 预期异常打印：System.err 单行、带消息、不打堆栈、不含异常类名（本计划几乎不涉预期异常打印）。
- RED 证据可为「编译错误含新方法名」。
- 中途可 `javac -encoding UTF-8 -cp out -d out <改动文件>` 快速迭代；提交前必须 `cmd //c build.bat` 全量编译成功一次。
- 提交信息中文、conventional 前缀。

---

### Task 1: AstInput 焦点转发 + 回车提交（模式定型）

**Files:**
- Modify: `src/org/swelement/ui/AstInput.java`

**Interfaces:**
- Consumes: 既有 `field`（:136，JTextField/JPasswordField）、外层鼠标适配器 `m`（:288-297 区域，已 addMouseListener 到外层/field/east）、`org.swelement.core.WeakListenerList`
- Produces（后续任务依赖的精确形态）:
  - `public void addActionListener(ActionListener l)` / `public void removeActionListener(ActionListener l)`（null→IAE；多播 ActionEvent 源=AstInput.this）
  - 焦点五件套覆写（§4.1 配方，目标 `field`）
  - 模式本身（T3/T4/T5 照抄）

- [ ] **Step 1: 写失败断言（RED）**

在 selfCheck 尾部（`System.out.println("AstInput self-check OK")` 之前）追加。测试代码自包含（本文件已 import 的 Swing/AWT 类直接用）：

```java
        // ---- A1：焦点直达 + 回车提交 ----
        final Throwable[] a1err = {null};
        final javax.swing.JFrame[] a1f = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("A1 focus");
            f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
            AstInput in = new AstInput("A1");
            f.add(in); f.setVisible(true);
            a1f[0] = f;
            // ① requestFocusInWindow → 内层 field 获焦、外层非焦点宿主
            in.requestFocusInWindow();
        }}); } catch (Throwable t) { a1err[0] = t; }
        if (a1err[0] != null) throw new RuntimeException(a1err[0]);
        // 焦点请求是异步的（EDT 排队），等待生效
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInput in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
            javax.swing.text.JTextComponent tc = a1Inner(in);
            assert tc.isFocusOwner() : "requestFocusInWindow 应直达内层 field";
            assert !in.isFocusOwner() : "外层不应成为焦点宿主";
            assert in.hasFocus() : "hasFocus() 应镜像内层";
        }}); } catch (Throwable t) { a1err[0] = t; }
        if (a1err[0] != null) throw new RuntimeException(a1err[0]);
        // ② Tab 停靠点：外层不在循环、内层在（FocusTraversalPolicy 离屏推导）
        {
            java.awt.Container cycleRoot = a1f[0].getContentPane();
            java.awt.FocusTraversalPolicy p = cycleRoot.getFocusTraversalPolicy();
            java.util.Set<java.awt.Component> fwd = new java.util.HashSet<java.awt.Component>();
            java.awt.Component c = p.getDefaultComponent(cycleRoot);
            for (int i = 0; i < 24 && c != null; i++) {
                fwd.add(c);
                c = p.getComponentAfter(cycleRoot, c);
            }
            AstInput in = (AstInput) ((java.awt.Container) cycleRoot).getComponent(0);
            assert !fwd.contains(in) : "外层容器不应是 Tab 停靠点";
            assert fwd.contains(a1Inner(in)) : "内层 field 应是 Tab 停靠点";
        }
        // ③ 回车提交
        {
            AstInput in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
            final int[] fired = {0};
            ActionListener l = new ActionListener() { public void actionPerformed(ActionEvent e) { fired[0]++; 
                assert e.getSource() == in : "ActionEvent 源应为 AstInput"; }};
            in.addActionListener(l);
            boolean threwNull = false;
            try { in.addActionListener(null); } catch (IllegalArgumentException e) { threwNull = true; }
            assert threwNull : "addActionListener(null) 应 IAE";
            a1PressEnter(a1f[0]);
            AwaitUtil.edtAwait(() -> fired[0] == 1, 3000, "A1 ENTER 触发一次 action");
            in.removeActionListener(l);
            final int before = fired[0];
            a1PressEnter(a1f[0]);
            try { Thread.sleep(250); } catch (InterruptedException ignore) {}
            assert fired[0] == before : "remove 后不应再回调";
        }
        // ④ 点击外层装饰区（非 field 区域）→ 聚焦 field：投点到外层左上角 padding
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInput in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
            if (!a1Inner(in).isFocusOwner()) in.requestFocusInWindow();
        }}); } catch (Throwable t) { a1err[0] = t; }
        {
            AstInput in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
            java.awt.Point loc = in.getLocationOnScreen();
            in.dispatchEvent(new MouseEvent(in, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 2, 2, 1, false, MouseEvent.BUTTON1));
            try { Thread.sleep(200); } catch (InterruptedException ignore) {}
            assert a1Inner(in).isFocusOwner() : "点击外层装饰区应聚焦内层 field";
        }
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { a1f[0].dispose(); }}); }
        catch (Throwable ignore) {}
```

配套两个私有静态辅助（放本文件 selfCheck 辅助区，与既有辅助同区）：

```java
    /** A1 自检辅助：取 AstInput 内层文本组件。 */
    private static javax.swing.text.JTextComponent a1Inner(AstInput in) {
        java.awt.Component[] chs = in.getComponents();
        for (java.awt.Component c : chs) if (c instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) c;
        throw new AssertionError("AstInput 内层 field 未找到");
    }

    /** A1 自检辅助：向事件队列投递 ENTER（AstDialog.pressKey 同范式）。 */
    private static void a1PressEnter(java.awt.Component target) {
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new KeyEvent(target, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
            Thread.sleep(150);
        } catch (InterruptedException ignore) { }
    }
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cd "D:/Program Files/code/swing-element-ui" && cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstInput
```
Expected: **编译失败**含 `addActionListener`（新 API 不存在）；若编译过则断言 `requestFocusInWindow 应直达内层 field` 失败——两者皆可作 RED 证据。

- [ ] **Step 3: 实现**

(a) 构造器 `setLayout(new BorderLayout())`（:202）之后加一行：

```java
        setFocusable(false);   // A1：外层退出 Tab 停靠——焦点直达内层 field（光晕本由内层焦点事件驱动）
```

(b) 五件套覆写 + action 通道（放公开方法区，建议 `getColumns/setColumns` 附近或 textSupport 声明区旁）：

```java
    // ==================== A1：焦点转发与回车提交 ====================

    /** A1：焦点直达内层文本框（外层容器非停靠点）。 */
    @Override public void requestFocusInWindow() { field.requestFocusInWindow(); }
    @Override public void requestFocus() { field.requestFocus(); }
    @Override public void requestFocus(boolean temporary) { field.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return field.isFocusOwner(); }
    @Override public boolean hasFocus() { return field.hasFocus(); }

    /** A1：回车提交监听（字段激活语义；建议弹层高亮期 Enter 选建议不触发此路）。弱引用持有。 */
    private final WeakListenerList<ActionListener> actionListeners = new WeakListenerList<ActionListener>();

    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        actionListeners.add(l);
    }

    public void removeActionListener(ActionListener l) { actionListeners.remove(l); }

    /** 构造期桥接：内层 JTextField 原生 Enter→ActionEvent 通道，转发到外层多播。 */
    {
        field.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ActionEvent out = new ActionEvent(AstInput.this, ActionEvent.ACTION_PERFORMED, e.getActionCommand());
                for (ActionListener l : actionListeners.snapshot()) l.actionPerformed(out);
            }
        });
    }
```

**注意**：实例初始化块 `{...}` 引用 `field` 须在其赋值之后——直接放进构造器 `add(field, BorderLayout.CENTER)`（:238）之后更稳（以实际为准，二选一，注释保留）。需补 import：`org.swelement.core.WeakListenerList`（如未引）。

(c) 点击外层装饰区转发聚焦：找到 :288-297 区域创建并三处 addMouseListener 的适配器 `m`（含 `mouseEntered/mouseExited`），给它加一个方法：

```java
            public void mousePressed(MouseEvent e) { field.requestFocusInWindow(); }   // A1：点击装饰区即进入输入
```

（该适配器同时挂在 field/east 上——field 上转发无副作用、east 区（清空按钮侧）点击回焦输入框属预期。）

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstInput
```
Expected: `AstInput self-check OK`。回归关注：既有建议弹层用例（Enter 选建议路径）、密码模式用例不回归。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstInput.java
git commit -m "feat(ui): AstInput 焦点直达与回车提交——五件套转发内层 field+外层退出 Tab 停靠+点击装饰区聚焦；addActionListener 弱引用多播（源=AstInput）；建议弹层选建议期不触发"
```

---

### Task 2: AstScanField 公开化与 UOE 裁定

**Files:**
- Modify: `src/org/swelement/ui/AstScanField.java`

**Interfaces:**
- Consumes: Task 1 的 `AstInput.addActionListener`（本任务覆写为不支持）；既有 `focusTarget()`（:173）、autoRefocus 路径（:97/:150/:182）
- Produces: `public JComponent getFocusTarget()`、`public void refocus()`、`addActionListener/removeActionListener` 覆写抛 UnsupportedOperationException

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 尾部（`self-check OK` 之前）追加：

```java
        // ---- A1：getFocusTarget 公开 + refocus + addActionListener 拒绝 ----
        AstScanField sfA1 = new AstScanField("A1 扫码");
        assert sfA1.getFocusTarget() instanceof JTextComponent : "getFocusTarget 应返回内层文本域";
        sfA1.refocus();   // 离屏无窗口：无操作即可，不抛即过（Ruling-2 口径）
        boolean uoe1 = false, uoe2 = false;
        try { sfA1.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { } }); }
        catch (UnsupportedOperationException ex) { uoe1 = true; }
        try { sfA1.removeActionListener(null); }
        catch (UnsupportedOperationException ex) { uoe2 = true; }
        assert uoe1 : "ScanField.addActionListener 应抛 UOE（扫码场景用 setScanListener）";
        assert uoe2 : "ScanField.removeActionListener 应抛 UOE";
```

既有断言 `sf.focusTarget() instanceof JTextComponent`（:231）改用 `getFocusTarget()`（保留原断言语义）。

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstScanField
```
Expected: 编译失败含 `getFocusTarget`。

- [ ] **Step 3: 实现**

`focusTarget()`（:173）改公开并更名：

```java
    /** A1：焦点目标（内层文本域——AstInput 包装容器的实际输入宿主，扫码枪字符落进它）。 */
    public JComponent getFocusTarget() {
        for (Component c : getComponents()) if (c instanceof JTextComponent) return (JComponent) c;
        return this;
    }

    /** A1：把焦点拉回扫码框（弹窗/按钮操作后编程恢复；离屏无窗口时无操作）。 */
    public void refocus() { getFocusTarget().requestFocusInWindow(); }
```

类内 :97/:150/:182 三处 `focusTarget()` 调用改 `getFocusTarget()`。UOE 覆写（放类内公开方法区）：

```java
    /** A1 裁定：不支持——扫码枪 Enter 会同时走 {@link #setScanListener}（含去重窗口）与本通道，
     * 双回调是坑；扫码场景一律用 setScanListener。 */
    @Override public void addActionListener(java.awt.event.ActionListener l) {
        throw new UnsupportedOperationException("AstScanField: 扫码提交走 setScanListener（Enter 双通道会重复回调）");
    }

    @Override public void removeActionListener(java.awt.event.ActionListener l) {
        throw new UnsupportedOperationException("AstScanField: 扫码提交走 setScanListener");
    }
```

类 javadoc 的「自动重聚焦」条目（:40 附近）补一句 refocus 说明。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstScanField
```
Expected: `AstScanField self-check OK`；回归 AstInput（父类改动）同跑。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstScanField.java
git commit -m "feat(ui): AstScanField 焦点目标公开化——getFocusTarget/refocus；addActionListener 覆写 UOE（扫码 Enter 双通道裁定，指向 setScanListener）"
```

---

### Task 3: AstTextArea + AstInputNumber 焦点转发（同配方直连）

**Files:**
- Modify: `src/org/swelement/ui/AstTextArea.java`、`src/org/swelement/ui/AstInputNumber.java`

**Interfaces:**
- Consumes: Task 1 定型的五件套配方；TextArea 的 `area`（:51/:118）、InputNumber 的 `field`（:64/:139）
- Produces: 两组件的焦点五件套 + setFocusable(false) + 点击转发

- [ ] **Step 1: 写失败断言（RED）**

AstTextArea selfCheck 尾部（:538 之前）追加（自包含，helper 仿 Task 1 就地内联简化版）：

```java
        // ---- A1：焦点直达 + Tab 停靠 ----
        final javax.swing.JFrame[] taf = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("A1 ta");
            f.setSize(400, 160); f.setLayout(new java.awt.FlowLayout());
            f.add(new AstTextArea("A1", 3, 12)); f.setVisible(true);
            taf[0] = f;
            ((java.awt.Container) f.getContentPane()).getComponent(0).requestFocusInWindow();
        }}); } catch (Throwable ignore) { }
        AwaitUtil.edtAwait(() -> {
            java.awt.Component outer = ((java.awt.Container) taf[0].getContentPane()).getComponent(0);
            return innerText(outer) != null && innerText(outer).isFocusOwner();
        }, 3000, "AstTextArea 焦点直达内层 area");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            java.awt.Component outer = ((java.awt.Container) taf[0].getContentPane()).getComponent(0);
            assert !outer.isFocusOwner() : "外层不应成为焦点宿主";
            assert outer.hasFocus() : "hasFocus 镜像内层";
            taf[0].dispose();
        }}); } catch (Throwable ignore) { }
```

辅助（两文件各自加，或共用形态见 Step 3 注）：

```java
    /** A1 自检辅助：容器内首个文本组件。 */
    private static javax.swing.text.JTextComponent innerText(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents()) if (ch instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) ch;
        return null;   // JScrollPane 包裹时走第二步
    }
```

**注意**：AstTextArea 的 area 在 JScrollPane 内（`add(sp)`）——`innerText` 对直接子组件找得到 scrollpane 找不到 area。实现时辅助需两级（子组件是 JScrollPane 则取其 viewport view）；断言目标改为该辅助返回值。AstInputNumber 的 area 结构是 `add(field, BorderLayout.CENTER)` 直接子级，一级即中。Tab 停靠点断言（同 Task 1 ②）两文件各一份。

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstTextArea && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstInputNumber
```
Expected: 断言失败「焦点直达内层」（外层自聚焦，inner 不获焦）——行为型 RED。

- [ ] **Step 3: 实现（两文件同配方）**

各构造器布局设置后加 `setFocusable(false);`；各加五件套（目标分别为 `area` / `field`）；各在外层既有鼠标适配器加 `mousePressed → <inner>.requestFocusInWindow()`——AstTextArea 的 `m` 在 :209-210 区域（外层与 scroll 双挂）；AstInputNumber :491 区域有 MouseAdapter（若为步进按钮私有类则给外层新挂一个小适配器，只含 mousePressed）。javadoc 一句注明 A1 焦点直达。

```java
    // ==================== A1：焦点转发 ====================
    @Override public void requestFocusInWindow() { area.requestFocusInWindow(); }   // InputNumber 换 field
    @Override public void requestFocus() { area.requestFocus(); }
    @Override public void requestFocus(boolean temporary) { area.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return area.isFocusOwner(); }
    @Override public boolean hasFocus() { return area.hasFocus(); }
```

- [ ] **Step 4: 编译 + 运行（GREEN，两件全跑）**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstTextArea && java8 -ea -cp out org.swelement.ui.AstInputNumber
```
（java8=全路径。）

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstTextArea.java src/org/swelement/ui/AstInputNumber.java
git commit -m "feat(ui): AstTextArea/AstInputNumber 焦点直达内层——五件套转发+外层退出 Tab 停靠+点击装饰区聚焦（A1 配方）"
```

---

### Task 4: AstFloatField 焦点统一 + 变化监听 + 回车提交

**Files:**
- Modify: `src/org/swelement/ui/AstFloatField.java`

**Interfaces:**
- Consumes: Task 1 配方；`field`（:96/:116）、既有 DocumentListener（:124-128 驱动 updateFloat）、既有点击聚焦（:137-139）、`org.swelement.framework.util.TextFieldSupport`
- Produces: `addChangeListener(Consumer<String>)` / `removeChangeListener(Consumer<String>)`、`addActionListener` / `removeActionListener`、焦点五件套

- [ ] **Step 1: 写失败断言（RED）**

selfCheck 尾部（:770 之前）追加（自包含；ENTER 投递与焦点断言仿 Task 1，helper 内联）：

```java
        // ---- A1：变化监听 + 回车提交 + 焦点直达 ----
        AstFloatField ffA1 = new AstFloatField("A1 浮动");
        final java.util.List<String> got = new java.util.ArrayList<String>();
        java.util.function.Consumer<String> cl = new java.util.function.Consumer<String>() {
            public void accept(String t) { got.add(t); }
        };
        ffA1.addChangeListener(cl);
        boolean clNull = false;
        try { ffA1.addChangeListener(null); } catch (IllegalArgumentException e) { clNull = true; }
        assert clNull : "addChangeListener(null) 应 IAE";
        ffA1.setText("abc");
        AwaitUtil.edtAwait(() -> got.size() == 1 && "abc".equals(got.get(0)), 3000, "A1 FloatField 变化回调");
        ffA1.setText("abcd");
        AwaitUtil.edtAwait(() -> got.size() == 2, 3000, "A1 第二次变化回调");
        ffA1.removeChangeListener(cl);
        ffA1.setText("abcde");
        try { Thread.sleep(250); } catch (InterruptedException ignore) {}
        assert got.size() == 2 : "remove 后不再回调, got=" + got.size();
        // 回车提交 + null IAE（同 Task 1 形态）
        final int[] fired = {0};
        java.awt.event.ActionListener al = new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { fired[0]++; }};
        ffA1.addActionListener(al);
        boolean alNull = false;
        try { ffA1.addActionListener(null); } catch (IllegalArgumentException e) { alNull = true; }
        assert alNull : "addActionListener(null) 应 IAE";
        // 焦点直达（可见窗）+ ENTER（可见窗内投递；复用 Task 1 的 JFrame 流程，本文件就地展开）
        final javax.swing.JFrame[] fff = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("A1 ff");
            f.setSize(360, 120); f.setLayout(new java.awt.FlowLayout());
            f.add(ffA1); f.setVisible(true); fff[0] = f;
            ffA1.requestFocusInWindow();
        }}); } catch (Throwable ignore) { }
        AwaitUtil.edtAwait(() -> ffInner(ffA1) != null && ffInner(ffA1).isFocusOwner(), 3000, "A1 FloatField 焦点直达");
        // 投 ENTER
        java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new java.awt.event.KeyEvent(
                ffA1, java.awt.event.KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
        AwaitUtil.edtAwait(() -> fired[0] == 1, 3000, "A1 FloatField ENTER 回调");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { fff[0].dispose(); }}); } catch (Throwable ignore) {}
```

辅助：

```java
    /** A1 自检辅助：内层文本组件。 */
    private static javax.swing.text.JTextComponent ffInner(AstFloatField f) {
        for (java.awt.Component c : f.getComponents()) if (c instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) c;
        return null;
    }
```

**注意**：`setText` 若为程序写值须确认触发 Document 事件（JTextField.setText 触发 removeUpdate+insertUpdate——会 fire 两次？TextFieldSupport.fireChange 的去抖由 AstInput 侧怎么处理的——实现时对照 AstInput :565 区域的挂接方式**逐字同款**接入，勿自创）。

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && "/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out org.swelement.ui.AstFloatField
```
Expected: 编译失败含 `addChangeListener`/`addActionListener`。

- [ ] **Step 3: 实现**

(a) 字段与挂接（仿 AstInput :565 的 textSupport 形态**逐字同款**；fire 点接进既有 DocumentListener 三个回调，与 updateFloat 并列；invalidSetter 传 `b -> {}`（本组件无 setInvalid 通道，P2 不做））：

```java
    /** A1：文本变化多播（与 AstInput/AstTextArea 同款 TextFieldSupport；弱引用，null IAE）。 */
    private final org.swelement.framework.util.TextFieldSupport textSupport =
            new org.swelement.framework.util.TextFieldSupport();

    public void addChangeListener(java.util.function.Consumer<String> l) { textSupport.addChangeListener(l); }
    public void removeChangeListener(java.util.function.Consumer<String> l) { textSupport.removeChangeListener(l); }
```

DocumentListener 三方法改为 `{ updateFloat(); textSupport.fireChange(getText(), b -> {}); }` 形态。

(b) addActionListener（Task 1 同款 WeakListenerList 桥，源=AstFloatField.this；构造器 `add(field)` 后桥接 field.addActionListener）。

(c) 焦点五件套（目标 field）+ `setFocusable(false)`（构造器 `setLayout(null)` 后）；既有 :137-139 点击聚焦保留（与 mousePressed 转发同语义，不双挂额外适配器——现有 mousePressed 已在，无需再加）。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstFloatField
```
Expected: `AstFloatField self-check OK`；既有「点击任意位置聚焦」用例不回归。

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstFloatField.java
git commit -m "feat(ui): AstFloatField 变化监听与回车提交——TextFieldSupport 接入（与 Input 族同款）+addActionListener 弱引用多播+焦点五件套直达内层"
```

---

### Task 5: AstSearchInput + AstAutoComplete 委托转发

**Files:**
- Modify: `src/org/swelement/ui/AstSearchInput.java`、`src/org/swelement/ui/AstAutoComplete.java`

**Interfaces:**
- Consumes: Task 1 后 AstInput 的五件套（委托目标 `input.requestFocusInWindow()` 即级联）；SearchInput `input`（:43/:69）、AutoComplete `input`（:68）与 `editor`（:70，与内层同对象）
- Produces: 两组件焦点五件套（委托版）

- [ ] **Step 1: 写失败断言（RED）**

两文件 selfCheck 尾部各追加（同 Task 3 形态；断言链：外层 requestFocusInWindow → 内层 AstInput 的 field 获焦——经 `getInput()`（AutoComplete :189 有；SearchInput 无公开口子，用包内可见性：同包测试直接遍历子组件找 AstInput 再找其内层文本组件，两级辅助）：

```java
        // ---- A1：委托转发焦点 ----（SearchInput 版；AutoComplete 同款换类名）
        final javax.swing.JFrame[] sif = {null};
        final AstSearchInput siA1 = new AstSearchInput("A1");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("A1 si");
            f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
            f.add(siA1); f.setVisible(true); sif[0] = f;
            siA1.requestFocusInWindow();
        }}); } catch (Throwable ignore) { }
        AwaitUtil.edtAwait(() -> {
            javax.swing.text.JTextComponent t = innerTextOf(siA1);
            return t != null && t.isFocusOwner();
        }, 3000, "A1 SearchInput 委托焦点直达");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { sif[0].dispose(); }}); } catch (Throwable ignore) {}
```

辅助（两文件各一）：

```java
    /** A1 自检辅助：包装容器 → AstInput → 内层文本组件（两级）。 */
    private static javax.swing.text.JTextComponent innerTextOf(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents()) {
            if (ch instanceof AstInput) {
                for (java.awt.Component g : ((java.awt.Container) ch).getComponents())
                    if (g instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) g;
            }
        }
        return null;
    }
```

- [ ] **Step 2: 编译并运行，确认 RED**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstSearchInput && java8 -ea -cp out org.swelement.ui.AstAutoComplete
```
Expected: 断言失败（委托不存在，外层自聚焦）。

- [ ] **Step 3: 实现（两文件同款）**

各加（目标分别为 `input` / `input`；AutoComplete 亦可 `editor`——同对象，取 `input` 与文档口径一致）：

```java
    // ==================== A1：焦点委托（级联至内嵌 AstInput 的内层 field） ====================
    @Override public void requestFocusInWindow() { input.requestFocusInWindow(); }
    @Override public void requestFocus() { input.requestFocus(); }
    @Override public void requestFocus(boolean temporary) { input.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return input.isFocusOwner(); }
    @Override public boolean hasFocus() { return input.hasFocus(); }
```

`setFocusable(false)` 各构造器布局后加一行。点击转发**不需要**（点击落在内嵌 AstInput 自身区域，Task 1 的外层转发已覆盖）。javadoc 一句。

- [ ] **Step 4: 编译 + 运行（GREEN）**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.ui.AstSearchInput && java8 -ea -cp out org.swelement.ui.AstAutoComplete
```

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/ui/AstSearchInput.java src/org/swelement/ui/AstAutoComplete.java
git commit -m "feat(ui): AstSearchInput/AstAutoComplete 焦点委托内嵌 AstInput（级联直达内层 field）+外层退出 Tab 停靠"
```

---

### Task 6: 消费端清理（FormDialog / FormDrawer / FilterBar）

**Files:**
- Modify: `src/org/swelement/composite/AstFormDialog.java`、`src/org/swelement/composite/AstFormDrawer.java`、`src/org/swelement/composite/AstFilterBar.java`

**Interfaces:**
- Consumes: Task 1 的 `AstInput.addActionListener`、Task 4 不涉及；Task 1/3/4/5 的 requestFocusInWindow 直达
- Produces: 三处生产 workaround 消除

- [ ] **Step 1: 确认现状（先读后改）**

- FormDialog `focusLabel`（:567-573）与 FormDrawer `focusLabel`（:597-603）：`(text != null ? text : field).requestFocusInWindow()` 的 BFS 形态；
- 两文件的 `findTextComponent` 私有方法定义处（各自 :547-559 / :581-593 区域）——**删除前 grep 本文件其余使用点**（预期仅 focusLabel 一处；若有他用则保留方法仅改 focusLabel）；
- FilterBar `wireTextField`（:291-305）：BFS inner + DocumentListener(onTextTouched) + JTextField.addActionListener(fireQuery)。

- [ ] **Step 2: 实现**

(a) FormDialog / FormDrawer 的 focusLabel 改为：

```java
    /** 按标签聚焦字段（A1：输入族容器已转发焦点到内层文本组件，直调即可）。 */
    private void focusLabel(String label) {
        JComponent field = form.getField(label);
        if (field == null) return;
        field.requestFocusInWindow();
    }
```

（若 findTextComponent 无他用则删除整个方法；`JTextComponent` import 若因此闲置可一并清理——以编译器无未用警告为准，不强求。）

(b) FilterBar 的 wireTextField 改为：

```java
    /** TEXT 控件接线（A1：经 AstInput 公开通道——BFS 摸内层已废弃）。 */
    private void wireTextField(AstInput in) {
        in.addChangeListener(t -> onTextTouched());
        in.addActionListener(e -> fireQuery());
    }
```

（`mutating` 守卫语义不变——onTextTouched 内已守卫；程序写值仍经 Document 事件，与旧接线同源。`findTextComponent` 保留（自检 :650/:656 在用）。**注意**：旧接线只对 `inner instanceof JTextField` 挂回车；A1 的 addActionListener 对密码态同样生效——FilterBar 场景无密码态，无行为差异。）

- [ ] **Step 3: 回归验证（三件全跑 + 全量编译）**

```bash
cmd //c build.bat && java8 -ea -cp out org.swelement.composite.AstFormDialog && java8 -ea -cp out org.swelement.composite.AstFormDrawer && java8 -ea -cp out org.swelement.composite.AstFilterBar
```
Expected: 三件 `self-check OK`。关注：FormDialog「校验失败首错聚焦」既有用例、FilterBar 的 onParamsChanged/onQuery 触发用例全绿。

- [ ] **Step 4: Commit**

```bash
git add src/org/swelement/composite/AstFormDialog.java src/org/swelement/composite/AstFormDrawer.java src/org/swelement/composite/AstFilterBar.java
git commit -m "refactor(composite): 三处摸内层文本框 workaround 清理——focusLabel 直调 requestFocusInWindow（A1 焦点直达）；FilterBar 改 addChangeListener/addActionListener 公开通道"
```

---

### Task 7: 文档 + 全量门禁收口

**Files:**
- Modify: `docs/components/input.md`、`textarea.md`、`inputnumber.md`、`floatfield.md`、`scanfield.md`、`searchinput.md`、`autocomplete.md`、`docs/api/input-select-tree.md`、`docs/deep-dive/listener-lifecycle.md`、`CHANGELOG.md`

**Interfaces:**
- Consumes: T1-T6 最终 API 面（以源码为准逐字核对）

- [ ] **Step 1: 文档改动**

1. 七个组件页方法表各补焦点五件套说明（一行聚合：「requestFocusInWindow/requestFocus/isFocusOwner/hasFocus 转发内层文本组件（A1）；外层非 Tab 停靠点；点击装饰区即进入输入」）+ Input/FloatField 补 `addActionListener` 行 + FloatField 补 `addChangeListener` 行 + ScanField 补 `getFocusTarget`/`refocus` 行与「addActionListener 不支持（UOE）——扫码走 setScanListener」小节。
2. `docs/api/input-select-tree.md`：FloatField 补进变化监听清单；焦点/回车条目补一段。
3. `docs/deep-dive/listener-lifecycle.md`：§4.1 消费方示例处补一句（FloatField/AstInput ActionListener 走 WeakListenerList 同款）。
4. `CHANGELOG.md` `[未发布]` 顶部：

```markdown
- **feat(ui,composite): A1 输入族焦点直达与回车提交**：七组件（Input/TextArea/InputNumber/FloatField/ScanField/SearchInput/AutoComplete）requestFocusInWindow 等五件套转发内层文本组件，外层退出 Tab 停靠点、点击装饰区即进入输入（行为改进×2）；AstInput/AstFloatField 新增 `addActionListener`（回车提交，弱引用多播，建议弹层选建议期不触发）；AstFloatField 新增 `addChangeListener`（与 Input 族同款 TextFieldSupport）；AstScanField 新增 `getFocusTarget`/`refocus`，`addActionListener` 覆写抛 UOE（扫码 Enter 双通道裁定，指向 setScanListener）；组合层三处「BFS 摸内层文本框」workaround 清理（FormDialog/FormDrawer focusLabel、FilterBar 接线改公开通道）。兼容：全部新增 API。
```

示例块须过 DocSnippetCheck 真编译（新增 java 块若含匿名类方法签名行，行尾加注释强制编译态——A3 批 T8 已知盲区）。

- [ ] **Step 2: 验证**

```bash
cmd //c build.bat && java8 -cp out DocSnippetCheck . ; echo exit=$?
cd "D:/Program Files/code/swing-element-ui" && cmd //c run-checks.bat
```
Expected: DocSnippetCheck exit=0；run-checks 末行 `ALL n CHECKS PASSED`、退出码 0。任何红：定位修复后重跑全量。

- [ ] **Step 3: Commit**

```bash
git add docs/ CHANGELOG.md
git commit -m "docs(a1): 七组件文档+api 参考+listener-lifecycle+CHANGELOG 同步——焦点直达/回车提交/变化监听/ScanField 裁定；全量门禁绿收口"
```

---

## Self-Review 记录

1. **Spec 覆盖**：§4.1（T1/T3/T4/T5）§4.2（T4）§4.3（T1/T4）§4.4（T2）§4.5（T6）§5.1-5.4（T1 断言内+各任务）§6/§7 零新增（无需任务）§8（各任务 Step 1 + T6 回归 + T7 全量）§9（T7）§10 无 §11（T7 CHANGELOG 声明）§12（T7 收口）——无缺口。
2. **占位符扫描**：T1 Step 3(b) 的实例初始化块注明「以实际为准二选一」（field 赋值时序约束，非占位）；T3 Step 1 辅助注明 JScrollPane 两级寻径；T4 Step 1 注明 fireChange 挂接「对照 AstInput 同款勿自创」——均为实现指引，代码完整。
3. **类型一致性**：五件套签名七处一致；`addActionListener(ActionListener)`/`addChangeListener(Consumer<String>)` 与 spec §4.2/4.3 一致；ScanField UOE 覆写签名与 Task 1 新增签名一致（T2 依赖 T1 先行——任务顺序已保证）；FilterBar `fireQuery()`（非 onQuery.run）已按源码事实。
4. **任务边界**：T1 定型（单文件大改）→T2 依赖 T1（覆写其 API）→T3/T4/T5 同形可并行但按序（单实施者串行）→T6 依赖 T1/T4 完成 →T7 收口。每任务独立 GREEN 证据与提交。
