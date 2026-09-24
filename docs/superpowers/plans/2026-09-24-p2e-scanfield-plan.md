# P2-E AstScanField 扫码输入实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `ui/AstScanField extends AstInput`（扫码框：WHEN_ANCESTOR ENTER 提交/末码+时间窗连扫去重/提交后清空重聚焦/空码 danger 边框脉冲反馈）。

**Architecture:** extends AstInput（包装容器，内嵌 field）；ENTER 绑定挂包装层 WHEN_ANCESTOR_OF_FOCUSED_COMPONENT（内层聚焦即触发）；连扫去重 = 末码+时间窗**即时判定**（Ruling-1：Debouncer 延迟语义不适合即时提交，spec §2 落档）；反馈 = Animator 危险派生墨边框脉冲（禁私建 Timer）；自检 = 绑定存在 + Action 直驱 + 合成序列（P1-C③/P2-A 先例口径）。

**Tech Stack:** Java 8 Swing；复用 core.Animator / P1-A Debouncer 不用（Ruling-1）/ AstTooltip.SHOW_DELAY 无关；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-scanfield-design.md`（§2-5；连扫去重语义与反馈形态为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；一个新文件 `src/org/swelement/ui/AstScanField.java`；脚本挂项一次 /135→/136（python 字节安全重编号）。
- 动画走 core.Animator（禁私建 javax.swing.Timer 做动画）；对比度：脉冲边框 danger 派生墨（ensureContrast ≥3:1）双主题 assertContrast。
- 自检等待一律有界轮询（25ms 步进 + 上限）；合成键盘事件被吞时以"绑定存在 + Action 直驱"口径（P1-C③ 先例）；合成 mouse/key 派发后断言须在 EDT invokeAndWait 内或经同步点。
- IAE 消息附违规值；listener 回调保证 EDT。
- 每任务一提交；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/ui/AstScanField.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /135→/136）
- Create: `docs/components/scanfield.md`、Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstScanField 组件 + 脚本挂项（135→136）

**Files:**
- Create: `src/org/swelement/ui/AstScanField.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces:
  - `public AstScanField(String placeholder)`（super(placeholder)；构造即装 ENTER 绑定）
  - `public void setScanListener(java.util.function.Consumer<String> l)`（null 清除；EDT 回调，收 trim 后码）
  - `public void setDuplicateWindowMs(long ms)`（<0 → IAE 附值；默认 500；0 = 关闭去重）
  - `public void setAutoRefocus(boolean b)`（默认 true）
  - `public boolean isPulseActive()`（selfCheck 用）
  - `public void clear()`（清空文本——提交与测试共用）

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.ui.AstScanField` → `ClassNotFoundException`。

- [ ] **Step 2: 实现 + selfCheck（GREEN；行为契约=selfCheck 逐条）**

实现要点：
1. ENTER 绑定：包装层 `WHEN_ANCESTOR_OF_FOCUSED_COMPONENT` InputMap/ActionMap（构造期常驻）；Action = commit()。
2. `commit()`（EDT）：`code = getText().trim()`；空 → 空码脉冲反馈（danger 派生墨边框脉冲，Animator 三脉冲 ~450ms 后复位），不清空不触发；非空 → 去重判定：`ms - lastMs < window && code.equals(lastCode)` → 抑制回调但**仍清空+重聚焦**（Ruling-1：操作员视角已接受）；否则触发 listener → `lastCode/lastMs` 记账 → 清空 → autoRefocus 则 requestFocusInWindow。
3. 脉冲：`pulseAnim = new Animator(150×3, Easing::linear, v -> { 边框 alpha = |sin| 式三峰; repaint(); })` 完成后复位；paintComponent 覆写：super 后若 pulseActive 画 2px danger 派生墨边框（`ensureContrast(danger, …, 3.0)`，主题跟随现取）。
4. `addNotify`：autoRefocus → requestFocusInWindow。
5. selfCheck（挂进组件 selfCheck；合成键盘若被焦点管理器吞 → 绑定存在 + Action 直驱口径，报告说明）：
   - ⑴ 绑定存在（WHEN_ANCESTOR InputMap 含 ENTER）+ Action 直驱 commit
   - ⑵ 非空提交：listener 收 trim 值、框清空（计数断言）
   - ⑶ 同码 500ms 窗内二扫：listener 计数不变（有界轮询无必要——即时判定同步断言）
   - ⑷ 异码提交：计数变
   - ⑸ 窗口过后同码（窗口置 0 或构造短窗+sleep 有界 600ms）：计数变
   - ⑹ 空提交：无 listener 触发 + isPulseActive 短暂为 true（同步置位断言）且 ~600ms 有界轮询后复位
   - ⑺ IAE：setDuplicateWindowMs(-1) 附值；setScanListener(null) 合法（清除后提交无触发）
   - ⑻ 对比度：脉冲 danger 派生墨 vs fillBlank ≥3:1 双主题

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /135→/136 → `build.bat` → 0 → `run-checks.bat` → `ALL 136 CHECKS PASSED`**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstScanField.java build.bat run-checks.bat
git commit -m "feat(scan): AstScanField 扫码框——ENTER 提交/连扫去重/自动重聚焦/空码脉冲（P2-E）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/scanfield.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 scanfield 场景写；片段真实编译）：构建 + setScanListener + setDuplicateWindowMs 示例（MES 绑定批次语义）；机制说明（扫码枪=键盘仿真、ENTER 提交、去重窗口）；V1 边界（位移 shake/声光/前置条件联动/多码缓冲 = V2；连扫去重为即时判定非 Debouncer 延迟语义——Ruling-1）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- AstScanField 扫码框（P2-E）：extends AstInput——WHEN_ANCESTOR ENTER 提交（trim 非空回调+清空+自动重聚焦）、同码时间窗连扫去重（即时判定）、空码 danger 派生墨边框脉冲反馈（Animator）。自检 135→136 项。位移式 shake/声光 V2。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/scanfield.md CHANGELOG.md
git commit -m "docs(scan): 扫码框组件页与 CHANGELOG 条目（P2-E）"
```

## 验收标准（整计划）

1. 行为契约全断言（提交/去重窗口/空码脉冲/自动重聚焦/IAE）。
2. 动画走 Animator；对比度双主题 ≥3:1。
3. 脚本 135→136 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定。
