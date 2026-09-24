# AstTimeline 闪断稳定实施计划（门禁基建小任务）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 彻底稳定 `AstTimeline.selfCheck` 的 hover 气泡挂载断言——本会话已 5 次闪断（T0 有界轮询覆盖了慢挂载，重编译负载下的长停滞形态仍两次阻塞合并门禁）。

**Architecture:** 现状 = 固定派发一次 MOUSE_MOVED → 5s 轮询 `descPopup.getParent()`。长停滞根因假设（负载下 EDT/首窗 realization 停滞 + 静态共享弹层可能被其他实例 hover 重置 `descTimer`）：单次派发丢失后无人再触发。修复 = 轮询期**周期性重发同一 hover 事件**（~800ms 间隔，EDT 上经 invokeAndWait）+ 上限 5s→15s。真实 hover 路径不变（不绕过计时器，保留 300ms 延迟的实测覆盖）。

**Tech Stack:** Java 8 Swing；无新文件。

**Spec:** 无独立设计文档——本任务为自检基建稳定（非组件行为变更）；断言本体（气泡全文/墨迹/短描述不触发）一字不动，只改等待策略。

## Global Constraints

- 只改 `src/org/swelement/ui/AstTimeline.java` 的等待循环（挂载轮询段）；后续断言与收尾逻辑一字不动。
- 重发事件用 `SwingUtilities.invokeAndWait`（dispatchEvent 在调用线程同步分发，必须上 EDT）；中断恢复标记。
- 验收口径：**连续 3 轮 `java -ea org.swelement.ui.AstTimeline` 全绿 + 2 轮 `run-checks.bat` 全绿**（此前闪断率约 2/5 门禁）。

## File Structure

- Modify: `src/org/swelement/ui/AstTimeline.java`（仅挂载轮询段）

---

### Task 1: 周期重发 hover + 15s 上限 + 置信验证

**Files:**
- Modify: `src/org/swelement/ui/AstTimeline.java`

**Interfaces:**
- Consumes: 现有轮询段（"有界轮询挂载（Debouncer.awaitSettled 同款口径）" 注释起，至 `SwingUtilities.invokeAndWait` 断言块前）；`btlRef[0]`/`theme().getSpaceSm() + 6` 的原派发坐标。
- Produces: 稳定的挂载轮询（行为不变，等待策略加强）。

- [ ] **Step 1: RED 不可自然构造（闪断是概率性的）——本任务以"改造后 3 轮 + 2 门禁全绿"为 GREEN 证据；改造前不要求复现 RED**。直接进入实现。

- [ ] **Step 2: 替换轮询段**

现锚（`// 覆盖 300ms 延迟 + 弹层开启：有界轮询挂载…` 注释起至 while 循环止）替换为：

```java
            // 覆盖 300ms 延迟 + 弹层开启：有界轮询挂载 + 周期重发 hover——
            // descPopup 为静态共享弹层，负载下首派发可能丢失/被重置（本会话五次闪断，
            // 长停滞形态 5s 轮询不覆盖）；每 ~800ms 重发同一 hover 事件重臂 descTimer，
            // 上限 15s（正常轮次首个 300ms 即挂载，轮询立即退出，与旧固定 sleep 等快）
            long mountDeadline = System.currentTimeMillis() + 15000;
            long lastDispatch = System.currentTimeMillis();
            boolean interrupted = false;
            while (descPopup.getParent() == null && System.currentTimeMillis() < mountDeadline) {
                try { Thread.sleep(25); } catch (InterruptedException e) { interrupted = true; break; }
                if (System.currentTimeMillis() - lastDispatch >= 800) {
                    lastDispatch = System.currentTimeMillis();
                    final AstTimeline src = btlRef[0];
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        src.dispatchEvent(new java.awt.event.MouseEvent(src,
                                java.awt.event.MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                                100, theme().getSpaceSm() + 6, 0, false));
                    }});
                }
            }
            assert !interrupted : "mount poll interrupted";
```

⚠️ 实现时核对该段原坐标（`100, theme().getSpaceSm() + 6`）与 `btlRef` 变量名照抄原文；`invokeAndWait` 抛 `InvocationTargetException` 时按原文件既有 try/catch 惯例处理（若该段在 try 外，则方法签名或局部 try 现场适配，报告说明）。

- [ ] **Step 3: 置信验证（本任务的 GREEN）**

连续 3 轮：`"/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.ui.AstTimeline`（每轮均 `self-check OK`）
2 轮：`cmd //c run-checks.bat`（均 FAILED=0）
（编译先行：javac 该文件 + `-cp out`。）

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstTimeline.java
git commit -m "fix(timeline): 挂载轮询周期重发 hover+15s 上限——彻底稳定偶发闪断（门禁基建）"
```

## 验收标准

1. 等待循环外的一切（断言本体/收尾强制收起逻辑）逐字未动。
2. 3 轮自检 + 2 轮 run-checks 全绿。
