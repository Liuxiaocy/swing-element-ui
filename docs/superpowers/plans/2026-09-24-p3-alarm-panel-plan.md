# P3·AstAlarmPanel 报警面板实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `ui/AstAlarmPanel`（报警墙面板：等级条目列表 + 未确认 CRITICAL 呼吸（goLoop）+ acknowledge 语义 + 计数徽标 + 三回调）。

**Architecture:** extends AstContainerComponent；条目不可变记录 + 面板可变状态（排序规则：未确认在前、同级时间倒序）；呼吸 = Animator goLoop 单实例驱动所有未确认 CRITICAL 竖条 alpha（AstLoading 先例）；自检走像素+行为双轨（有界轮询，无固定 sleep）。

**Tech Stack:** Java 8 Swing / core.Animator（goLoop）；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-alarm-panel-design.md`（§2-5；排序/呼吸/确认语义为其裁决）

## Global Constraints

- 零新依赖、JDK 8；一个新文件；脚本挂项一次 /137→/138（python 字节安全重编号）。
- 动画走 core.Animator goLoop（禁私建 Timer）；`swelement.animation=false` 降级静态。
- 等级色 = 主题派生墨（ensureContrast ≥3:1 双主题——P2-A 口径）；消息文本 ≥4.5。
- 组件文案中文直写（Ruling-1：i18n 迁移随后续批次）；IAE 消息附违规值。
- 自检等待一律有界轮询；收尾强制收起/复位（若有弹层/动画——goLoop 必须 loopStopAtCycleBreak 或 stop 收尾，防 JVM 挂住——Timeline 教训）。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/ui/AstAlarmPanel.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /137→/138）
- Create: `docs/components/alarmpanel.md`、Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstAlarmPanel 组件 + 脚本挂项（137→138）

**Files:**
- Create: `src/org/swelement/ui/AstAlarmPanel.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces:
  - `public enum AlarmLevel { INFO, WARNING, CRITICAL }`（内聚组件内）
  - `public interface AlarmListener { void onAcknowledge(long id, AlarmLevel level); void onAdd(long id, AlarmLevel level); void void onRemove(long id, AlarmLevel level); }`（现场裁定签名细节）
  - `public AstAlarmPanel()`；`public long addAlarm(AlarmLevel level, String message, long timestampMs)`（null level/message → IAE；返回递增 id）
  - `public void acknowledge(long alarmId)`（不存在 id → 无操作，javadoc 声明）/ `public void acknowledgeAll()`
  - `public void removeAlarm(long alarmId)`；`public int getUnacknowledgedCount()` / `public int getAlarmCount()`
  - `public void setAlarmListener(AlarmListener l)`（null 清除）

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：add → 计数/排序断言；acknowledge → 未确认数减 + listener 计数；CRITICAL 未确认 → 呼吸运行中；acknowledge → 呼吸停。现实现不存在 → **RED**（ClassNotFoundException）。

- [ ] **Step 2: 实现（GREEN；排序/呼吸/确认=规格）**

实现要点：
1. 条目记录类（内聚）：id/level/message/timestamp/acknowledged；面板侧 ArrayList 保持插入序 + 排序视图（未确认在前、同级时间倒序——add/acknowledge 后重排）。
2. 呼吸：单 Animator goLoop(~1000ms)（挂面板）；paint 时未确认 CRITICAL 竖条 alpha = 0.35+0.65×|sin(π·phase)|式相位；无未确认 CRITICAL 时 loopStopAtCycleBreak。`swelement.animation=false` → 静态全 alpha（Animator 既有降级口径，报告说明实测）。
3. 渲染：标题行（"报警" + 未确认徽标 N）+ 条目行（左缘 8px 等级竖条 + 消息 + 时间 HH:mm:ss + 确认按钮化区域——V1 简化为整行点击即确认？**裁定：条目行右侧"确认"文字按钮区**，hit 区自绘 + mousePressed 判定；报告说明）+ 内部 JScrollPane（MAX_VISIBLE ~8 条现场对齐 AstSelect 先例）。
4. 空态："无报警" textSecondary 居中。
5. selfCheck 断言（spec §3 全条目）：
   - ⑴ 生命周期：add×3（两 CRITICAL 一 WARNING）→ 计数/排序（未确认 CRITICAL 前两位、同级时间倒序）/listener onAdd 计数
   - ⑵ acknowledge(id) → 未确认数减 + onAcknowledge 计数 + 呼吸停（无未确认 CRITICAL）；acknowledgeAll → 清零
   - ⑶ remove → onRemove 计数 + 条目消失
   - ⑷ 呼吸：未确认 CRITICAL 时 Animator running；全部确认后停；动画禁用环境条件守卫（static 全 alpha 不崩——`swelement.animation=false` 子进程或 Animator 开关现场口径，报告说明）
   - ⑸ 视觉像素：三等级竖条色墨迹、已确认无竖条、徽标"N"墨迹与 0 隐藏、空态墨迹
   - ⑹ 对比度：三等级派生墨 vs 行底 ≥3:1 双主题、消息 ≥4.5
   - ⑺ 收尾：goLoop 强制停止（finally）防 JVM 挂住（Timeline 教训）

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /137→/138 → `build.bat` → 0 → `run-checks.bat` → `ALL 138 CHECKS PASSED`**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstAlarmPanel.java build.bat run-checks.bat
git commit -m "feat(alarm): AstAlarmPanel 报警面板——等级条目/呼吸/确认/徽标（阶段三）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/alarmpanel.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 wafermap/gantt 结构；片段真实编译）：构建 + addAlarm/acknowledge 流示例（MES 报警墙语义：设备异常→addAlarm，操作员处置→acknowledge，恢复→removeAlarm）；排序规则；V1 边界（声光/事件总线/弹层/持久化/呼吸节奏配置 = V2；i18n 迁移随批次）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- AstAlarmPanel 报警面板（阶段三）：常驻报警墙——等级条目（INFO/WARNING/CRITICAL 派生墨）、未确认 CRITICAL 呼吸（Animator goLoop，动画开关降级静态）、acknowledge/acknowledgeAll 确认语义、未确认徽标与自动排序（未确认在前、同级时间倒序）、三回调。自检 137→138 项。声光/事件总线 V2。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/alarmpanel.md CHANGELOG.md
git commit -m "docs(alarm): 报警面板组件页与 CHANGELOG 条目（阶段三）"
```

## 验收标准（整计划）

1. 生命周期/排序/计数/回调断言全绿；呼吸启停断言；视觉像素断言（三等级/已确认/徽标/空态）。
2. 对比度双主题；动画禁用降级口径验证；收尾防挂。
3. 脚本 137→138 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定（T1：组件+两脚本；T2：组件页+CHANGELOG）。
