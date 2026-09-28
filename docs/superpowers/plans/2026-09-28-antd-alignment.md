# AntD 对齐批实施计划（Form 校验时机 / 弹层 Esc / Message key 合并）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 补齐审核报告 F05/F10/F12 三项 AntD 对齐缺口：AstForm 失焦/变更校验时机、AnimatedPopup 家族统一 Esc（含 AstDialog Esc+Enter）、AstMessage key 合并语义与类型化静态门面。

**Architecture:** Esc 统一绑定装在 AnimatedPopup 的 content 面板（WHEN_IN_FOCUSED_WINDOW，弹层隐藏即失活）+ **globalStack 栈顶判定**（多弹层并存只关最上——复用 P1 批刚治理好的"栈=存活弹层"语义）；`dismissOnOutsideClick=false` 的 Toast 类弹层（AstMessage/AstNotification）不响应 Esc（用户主动关闭通道与其语义绑定）。AstDialog 走 GlassPane 先例（AstDrawer:167）。AstMessage key 合并=同 owner 同 key 复位时长并置顶。AstForm 校验时机=失焦（值有变化时）全规则校验 + 已标错字段变更时复检（未动过的字段不主动报错，AntD touched 语义）。

**Tech Stack:** Java 8、项目 -ea selfCheck 体系（145 项门禁）。

**Spec:** 系统审核报告 F05/F10/F12 + AntD Form/Modal/message 行为惯例。

## Global Constraints

- 既有 145 项门禁全绿是底线；每任务先写失败断言（RED）再实现。
- 分支 `feat/antd-alignment`；提交 `feat(scope): 中文描述`；构建 `cmd //c build.bat`；单类 `"C:\Program Files\Java\jdk1.8.0_311\bin\java.exe" -ea -cp out <FQCN>`。
- 新增用户可见文案一律走 AstMessages 键（本批无新增用户可见文案，断言消息可中文）。
- 侦察结论（2026-09-28 会话）：AstPopover:34/:40/:60、AstDropdown:28/:56/:107 均持 AnimatedPopup；content 为真实 JPanel（AnimatedPopup:164）；AstDialog 不用 AnimatedPopup；AstTableCore 筛选面板是 AstPopover 实例。

---

### Task 1: AnimatedPopup 统一 Esc 关闭

**Files:**
- Modify: `src/org/swelement/core/AnimatedPopup.java`（构造器 content 装配后、selfCheck 追加 Esc 相）

**Interfaces:**
- Consumes: `globalStack`（P1 批 T4 后语义=存活弹层栈）、`hideWithAnimation(Runnable)`（public）、`dismissOnOutsideClick` 字段
- Produces: 所有 AnimatedPopup 家族（AstPopover/AstDropdown/AstTableCore 筛选面板等）获得 Esc 关闭

- [ ] **Step 1: selfCheck 追加 Esc 相（RED）**

在 AnimatedPopup.selfCheck 的既有滚动关闭相之后插入（复用 frameHolder/popupHolder）：

```java
        // Phase 4: Esc 关闭（AntD 对齐）——content 上 WHEN_IN_FOCUSED_WINDOW 绑定，
        // 焦点在窗口任意位置均可命中；Toast 类（dismissOnOutsideClick=false）不响应
        onEDT(new Runnable() { public void run() {
            popupHolder[0].show(invokerHolder[0], 0, invokerHolder[0].getHeight());
            assert popupHolder[0].getParent() != null : "Esc 相 show 失败";
            KeyboardFocusManager kfm = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            Component focusTarget = kfm.getFocusOwner();
            if (focusTarget == null) focusTarget = frameHolder[0];
            focusTarget.dispatchEvent(new KeyEvent(frameHolder[0], KeyEvent.KEY_PRESSED,
                    System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, (char) KeyEvent.VK_ESCAPE));
            assert popupHolder[0].getParent() == null : "Esc 应回收弹层（统一键绑定）";
        }});
```

（KeyEvent 派发到焦点属主/窗口，经 WHEN_IN_FOCUSED_WINDOW 命中 content 绑定；若框架级派发不达，改为直接对 `popupHolder[0].getContent()` 派发 KEY_PRESSED——执行时以实测为准，两种都能命中 WHEN_IN_FOCUSED_WINDOW。）

Run: java -ea AnimatedPopup → Expected: RED（`Esc 应回收弹层`）

- [ ] **Step 2: 实现（构造器 enableEvents 之后）**

```java
        // Esc 关闭（AntD 对齐）：WHEN_IN_FOCUSED_WINDOW —— 弹层挂上分层面板后，同窗口任意
        // 焦点位置命中；弹层移除后 content 不可显示，绑定自动失活。多弹层并存只让
        // globalStack 栈顶响应（栈=存活弹层，见 unregisterGlobal/beginOpen）；
        // Toast 类弹层 dismissOnOutsideClick=false（用户主动关闭通道关闭），不响应 Esc。
        javax.swing.InputMap escIm = content.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        escIm.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "ast-popup-escape");
        content.getActionMap().put("ast-popup-escape", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!dismissOnOutsideClick) return;
                AnimatedPopup top;
                synchronized (globalStack) {
                    top = globalStack.isEmpty() ? null : globalStack.get(globalStack.size() - 1);
                }
                if (top == AnimatedPopup.this) hideWithAnimation(null);
            }
        });
```

- [ ] **Step 3: GREEN + 全表家族回归**（AstPopover/AstDropdown/AstSelect/AstTableCore 自检）

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/core/AnimatedPopup.java
git commit -m "feat(core): 弹层家族统一 Esc 关闭——WHEN_IN_FOCUSED_WINDOW+栈顶判定，Toast 类豁免"
```

---

### Task 2: AstSelect filterable 模式 Esc 修复

**Files:**
- Modify: `src/org/swelement/ui/AstSelect.java:760-763`

**背景：** 侦察证实 Esc 绑定用 WHEN_FOCUSED，filterable 时焦点在内嵌 field（子组件）不命中——与同文件 :691-692 UP/DOWN/ENTER 用 WHEN_ANCESTOR 的既有修法不一致。

- [ ] **Step 1: 改绑定（含自检断言若现有 Esc 断言存在则同步）**

```java
        // Esc 收起：WHEN_ANCESTOR（与 :691 UP/DOWN/ENTER 同口径）——filterable 时焦点
        // 在内嵌 field（本组件子组件），WHEN_FOCUSED 不命中（缺陷修复）
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "astselect-close");
```

- [ ] **Step 2: GREEN（AstSelect 自检含 Esc/键盘断言）+ 提交**

```bash
git add src/org/swelement/ui/AstSelect.java
git commit -m "fix(select): filterable 模式 Esc 收起失效修复——绑定 WHEN_FOCUSED→WHEN_ANCESTOR"
```

---

### Task 3: AstDialog Esc=取消 + Enter=确认

**Files:**
- Modify: `src/org/swelement/ui/AstDialog.java`（makeCard :273-282 按钮、show :101-110、DialogCardPanel 增触发方法）

- [ ] **Step 1: DialogCardPanel 增加包私有触发方法 + 键绑定（执行时读 :140-300 精确落位）**

```java
    // DialogCardPanel 内（okBtn/cancelBtn 字段化或经方法访问）
    void triggerConfirm() { okBtn.doClick(); }
    void triggerCancel() { cancelBtn.doClick(); }
```

makeCard 内按钮创建之后：

```java
        // Enter=确认（card 层 WHEN_ANCESTOR：焦点在任一按钮时命中；不装窗口级——
        // 会劫持正文输入框的 Enter）
        card.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
            .put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "ast-dialog-ok");
        card.getActionMap().put("ast-dialog-ok", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) { triggerConfirm(); }
        });
```

show() 内 `gp.add(card)` 之后（AstDrawer.java:167 先例同款）：

```java
        // Esc=取消（GlassPane WHEN_IN_FOCUSED_WINDOW：模态期窗口内任意焦点位置命中）
        javax.swing.InputMap dIm = gp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        dIm.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "ast-dialog-cancel");
        gp.getActionMap().put("ast-dialog-cancel", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                JComponent cur = cardHolder[0];
                if (cur instanceof DialogCardPanel && cur.getParent() == gp) ((DialogCardPanel) cur).triggerCancel();
            }
        });
```

- [ ] **Step 2: selfCheck 断言**（AstDialog 自检内：show 后对 gp 派发 Esc KEY_PRESSED → RESULT_CANCEL 回调触发；对 okBtn 派发 Enter → RESULT_OK。按既有自检的 onEDT 结构落位）

- [ ] **Step 3: GREEN + 提交**

```bash
git add src/org/swelement/ui/AstDialog.java
git commit -m "feat(dialog): Esc=取消（GlassPane 窗口级）+ Enter=确认（card 层，不劫持正文输入）——AntD Modal 对齐"
```

---

### Task 4: AstMessage key 合并 + 类型化门面

**Files:**
- Modify: `src/org/swelement/ui/AstMessage.java`（:37-42 Toast 字段、:55-59 重载链、:75 后合并块、:187-197 Pending、selfCheck :591 后）

**Interfaces:**
- Produces: `show(Window, MessageType, String, String key)`（key 非空=同 owner 同 key 合并）、`AstMessage.info/success/warning/error(Window, String)` 四个静态门面

- [ ] **Step 1: selfCheck 断言（RED，插在 :591 队列测试后；非 headless 分支内）**

```java
        // key 合并（AntD message 语义）：同 owner 同 key 复位时长并置顶，不新增条目
        // w1 已在队列测试中使用；复用之
        AstMessage.show(w1, AstMessage.MessageType.INFO, "第一条", "dup-key");
        int beforeMerge = AstMessage.getVisibleCount(w1);
        AstMessage.show(w1, AstMessage.MessageType.INFO, "合并后的新文本", "dup-key");
        assert AstMessage.getVisibleCount(w1) == beforeMerge : "同 key 合并不新增条目";
        assert "合并后的新文本".equals(AstMessage.toastTextAt(w1, 0)) : "合并后文本更新且置顶";
        AstMessage.show(w1, AstMessage.MessageType.INFO, "另一条", "other-key");
        assert AstMessage.getVisibleCount(w1) == beforeMerge + 1 : "不同 key 正常新增";
```

（`toastTextAt(owner, idx)` 若不存在，新增包私有测试辅助读 openList 第 idx 条文本；变量名按 selfCheck 既有 w1/结构对齐。）

- [ ] **Step 2: 实现**

```java
    // :55-59 重载链改转发
    public static void show(Window owner, MessageType type, String text) {
        show(owner, type, text, DEFAULT_DURATION, null);
    }
    public static void show(final Window owner, final MessageType type, final String text, int durationMs) {
        show(owner, type, text, durationMs, null);
    }
    /** key 合并语义（AntD message）：key 非空且同 owner 同 key 已可见 → 复位时长并置顶，不新增。 */
    public static void show(Window owner, MessageType type, String text, int durationMs, String key) {
        // ……原 :59-75 主体（EDT repost / purge）……
        // 合并判定（purge 之后、超限入队判定之前）：
        List<Toast> existing = openPerOwner.get(owner);
        if (key != null && existing != null) {
            for (Toast t : existing) {
                if (key.equals(t.key)) {
                    t.text = text;                       // 文本更新（若 Toast 无 text 字段则新增）
                    t.timer.setDelay(durationMs);
                    t.timer.restart();                   // 复位存活时长
                    openList.remove(t); openList.add(0, t);
                    repositionUpward(owner, openList);
                    return;
                }
            }
        }
        // ……原 :76 起超限入队/建卡/定位/layer.show/定时器（Toast 构造传 key、text 字段同步）……
    }
    // 类型化门面（AntD message.info(...) 直觉迁移）
    public static void info(Window owner, String text)    { show(owner, MessageType.INFO, text); }
    public static void success(Window owner, String text) { show(owner, MessageType.SUCCESS, text); }
    public static void warning(Window owner, String text) { show(owner, MessageType.WARNING, text); }
    public static void error(Window owner, String text)   { show(owner, MessageType.ERROR, text); }
```

Toast 加 `final String key;` 与 `String text;`（构造链贯通）；Pending 不动（队列态合并非本批语义，超限后同 key 仍排队——与 AntD 一致性留待需要时跟进，javadoc 注明）。

- [ ] **Step 3: GREEN + 提交**

```bash
git add src/org/swelement/ui/AstMessage.java
git commit -m "feat(message): key 合并语义（同 key 复位时长置顶）+ info/success/warning/error 类型化门面——AntD 对齐"
```

---

### Task 5: AstForm blur/change 校验时机

**Files:**
- Modify: `src/org/swelement/ui/AstForm.java`（validateForm :416-435 重构委托、新增 validateField + installLiveValidation、FormField 构造接线、selfCheck）

**Interfaces:**
- Produces: `private boolean validateField(FormField f)`（单字段校验：更新 errors 与错误展示）；字段获得失焦/变更触发

- [ ] **Step 1: selfCheck 断言（RED，AstForm 自检内；若 AstForm 无独立 main 则放 AstDynamicForm 自检——执行时确认）**

```java
        // 校验时机（AntD 对齐）：未动过的字段失焦不报错；失焦且值有变化才校验；
        // 已标错字段变更即时复检（错误消除即撤错）
        AstForm lf = new AstForm();
        AstInput lfInput = new AstInput();
        lf.addField("名称", lfInput, new AstForm.RequiredRule());
        // 未触碰：无错误
        assert lf.getErrors().isEmpty() : "未触碰字段不得报错";
        // 模拟失焦但值未变（合成 FocusEvent 到输入子树）→ 仍无错误
        dispatchBlur(lfInput);
        assert lf.getErrors().isEmpty() : "值未变的失焦不得报错（AntD untouched 语义）";
        // 值变化后失焦 → 全规则校验（通过）
        lfInput.setText("abc");
        dispatchBlur(lfInput);
        assert lf.getErrors().isEmpty() : "值有变化且合法的失焦不得报错";
        // 清空后失焦 → RequiredRule 报错
        lfInput.setText("");
        dispatchBlur(lfInput);
        assert lf.getErrors().containsKey("名称") : "值有变化且非法的失焦应报错";
        // 已标错 + 文本变更 → 即时复检撤错（无需失焦）
        lfInput.setText("ok");
        assert !lf.getErrors().containsKey("名称") : "已标错字段变更应即时复检撤错";
```

（`dispatchBlur(JComponent)` = 递归对 input 子树每个组件 `dispatchEvent(new FocusEvent(c, FOCUS_GAINED))` 后再 `FOCUS_LOST`——合成事件直接送达 FocusListener，不依赖真实焦点系统；包私有静态辅助，供断言与将来复用。）

- [ ] **Step 2: 实现**

```java
    // validateForm 重构：逐字段委托（口径不变：先 errors.clear() 再逐字段）
    public boolean validateForm() {
        errors.clear();
        boolean allValid = true;
        for (FormField f : fields) {
            if (!validateField(f)) allValid = false;
        }
        return allValid;
    }

    /** 单字段校验（blur/变更触发与 validateForm 共用）：更新 errors 与错误展示。 */
    private boolean validateField(FormField f) {
        String value = extractValue(f.input);
        String firstError = null;
        for (ValidationRule rule : f.rules) {
            String err = rule.validate(value, f.label);
            if (err != null) { firstError = err; break; }
        }
        if (firstError != null) {
            errors.put(f.label, firstError);
            f.showError(firstError);
            return false;
        }
        errors.remove(f.label);
        f.clearError();
        return true;
    }
```

FormField 构造器末尾 `installLiveValidation(this);`，AstForm 新增：

```java
    /**
     * 校验时机接线（AntD Form 对齐，touched 语义）：
     * 失焦且值较获焦时变化（或已标错）→ 全规则校验；已标错字段文本变更 → 即时复检撤错。
     * 未触碰的字段不主动报错。监听递归装到 input 子树（AstInput 等容器的内嵌原生
     * 文本框才接收焦点/文档事件）。
     */
    private void installLiveValidation(final FormField f) {
        final java.awt.event.FocusListener blur = new java.awt.event.FocusAdapter() {
            private String valueAtFocusGained;
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                valueAtFocusGained = extractValue(f.input);
            }
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                String now = extractValue(f.input);
                if (errors.containsKey(f.label) || !now.equals(valueAtFocusGained)) validateField(f);
            }
        };
        final javax.swing.event.DocumentListener doc = new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { revalidateIfErrored(f); }
        };
        java.util.ArrayDeque<Component> q = new java.util.ArrayDeque<Component>();
        q.add(f.input);
        while (!q.isEmpty()) {
            Component c = q.poll();
            c.addFocusListener(blur);
            if (c instanceof javax.swing.text.JTextComponent) {
                ((javax.swing.text.JTextComponent) c).getDocument().addDocumentListener(doc);
            }
            if (c instanceof Container) {
                for (Component ch : ((Container) c).getComponents()) q.add(ch);
            }
        }
        if (f.input instanceof AbstractButton) {
            ((AbstractButton) f.input).addItemListener(new java.awt.event.ItemListener() {
                public void itemStateChanged(java.awt.event.ItemEvent e) { revalidateIfErrored(f); }
            });
        }
    }

    private void revalidateIfErrored(FormField f) {
        if (errors.containsKey(f.label)) validateField(f);
    }
```

（注意：合成 FOCUS_GAINED 会刷新 valueAtFocusGained 基线——dispatchBlur 辅助须先 GAINED 后 LOST，与真实焦点序一致。）

- [ ] **Step 3: GREEN（AstForm/AstDynamicForm 自检 + 全量编译）+ 提交**

```bash
git add src/org/swelement/ui/AstForm.java src/org/swelement/ui/AstDynamicForm.java
git commit -m "feat(form): 失焦/变更校验时机——AntD touched 语义（未动不报错、值变失焦校验、标错即时复检）"
```

---

### Task 6: 全量门禁 + CHANGELOG

- [ ] **Step 1:** `cmd //c build.bat && cmd //c run-checks.bat` → `ALL 145 CHECKS PASSED`
- [ ] **Step 2:** CHANGELOG `[未发布]` 记录（Esc 家族/Dialog 键位/Message key 合并与门面/Form 校验时机）
- [ ] **Step 3:** 收尾报告 + 分支处置菜单

## Self-Review 记录

- 覆盖核对：审核 F05→Task5；F10（key 合并+门面）→Task4（强制 owner 的全局挂载与 Pending 队列合并留待需要时跟进，javadoc 注明）；F12→Task1/2/3（表格筛选面板经 AstPopover→AnimatedPopup 自动获得 Esc；AstContextMenu/AstDrawer/AstAutoComplete/AstInput 本就有 Esc 不动）。
- 类型一致性：validateField(FormField) 两处签名一致；show 5 参重载链 key=null 兼容旧调用。
- 风险已识别：Esc 的 WHEN_IN_FOCUSED_WINDOW 派发路径执行时实测（窗口 vs content 两种派发目标）；Dialog Enter 不装窗口级（防劫持正文输入框）。
