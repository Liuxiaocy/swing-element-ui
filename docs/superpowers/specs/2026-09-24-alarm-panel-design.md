# AstAlarmPanel 报警面板设计（阶段三·告警看板）

日期：2026-09-25
状态：生效中
来源：roadmap P2 池「告警面板组件（等级色 + 呼吸/闪烁 + 确认 acknowledge 交互，AstNotification 偏低频通知撑不起车间报警墙）」
范围裁定：V1 = 报警墙面板（条目化等级列表 + 未确认呼吸 + acknowledge 确认语义 + 计数徽标）；**不做**：声光联动、与 MES 事件总线集成、弹层式（AstNotification 既有位）、条目持久化、多面板联动——均 V2。

## 1. 目标

车间报警墙：常驻面板实时展示报警条目（等级/内容/时间），未确认条目呼吸提示，操作员逐条/全部确认——AstAlert（页内提示条）与 AstNotification（弹出卡片）覆盖不了的常驻语义。

## 2. 组件 API（`ui/AstAlarmPanel extends AstContainerComponent`，自绘+轻量子组件）

```java
AstAlarmPanel panel = new AstAlarmPanel();
panel.addAlarm(AlarmLevel.WARNING, "3号机温度超限", timestampMs);   // 返回 alarmId（long 递增）
panel.addAlarm(AlarmLevel.CRITICAL, "真空度异常", timestampMs);
panel.acknowledge(alarmId);                       // 确认单条（呼吸停止，条目保留，视觉降为已确认态）
panel.acknowledgeAll();
panel.removeAlarm(alarmId);                       // 移除（报警解除）
panel.setAlarmListener(new AlarmListener() {      // 可选回调
    public void onAcknowledge(long alarmId, AlarmLevel level) {}
    public void onAdd(long alarmId, AlarmLevel level) {}
    public void onRemove(long alarmId, AlarmLevel level) {}
});
int unacknowledged = panel.getUnacknowledgedCount();
int total = panel.getAlarmCount();
```

- `AlarmLevel` 枚举：INFO/WARNING/CRITICAL（等级色 = 主题 info/warning/danger 派生墨，P2-A 口径）。
- 条目字段：id/level/message/timestamp/acknowledged（不可变条目，面板状态可变）；时间戳显示格式 `HH:mm:ss`（java.time，固定系统时区口径 javadoc 声明）。
- **呼吸**：未确认 CRITICAL 条目左缘等级竖条呼吸（Animator goLoop ~1000ms 周期，alpha 0.35↔1.0——AstLoading goLoop 先例）；WARNING 静态；已确认全部静态。`swelement.animation=false` 降级为静态（ Animator 全局开关既有口径）。
- **排序**：未确认在前（同级按时间倒序），确认的靠后（同级按时间倒序）跨级按等级严格序 CRITICAL > WARNING > INFO（勘误 2026-09-25 实施裁定：自检 ⑴ 锚定 [C3000, C1000, W2000]——报警墙自然读法为最严重最新在上）——自动重排（add/acknowledge 后）。
- **计数徽标**：面板标题行"未确认 N"徽标（N=0 隐藏）。
- 空态：复用"无报警"文案语义（新文案直写中文——Ruling-1 同 P3-④）。
- 列表滚动：条目多时内部 JScrollPane（MAX 可见 ~8 条先例口径现场对齐）。

## 3. 自检方案

- 数据：add/acknowledge/remove/acknowledgeAll 生命周期；排序断言（未确认在前、同级时间倒序）；计数断言；listener 三回调计数。
- 呼吸：未确认 CRITICAL → goLoop 运行中断言；acknowledge 后停止；动画禁用环境（Animator 全局关）→ 静态且不崩（条件守卫口径）。
- 视觉：等级竖条色墨迹（三等级）；呼吸 alpha 两端（相位取样）；已确认降级视觉（无竖条）；徽标 N 墨迹与 N=0 隐藏；空态墨迹。
- 对比度：三等级派生墨 vs 行底 ≥3:1、消息文本 ≥4.5 双主题。

## 4. 明确不做（V2+）

声光联动、事件总线、弹层报警（AstNotification 语义）、条目持久化/历史查询、操作员姓名/确认备注字段、多面板聚合、呼吸节奏可配置。

## 5. 构建集成

一个新文件 `src/org/swelement/ui/AstAlarmPanel.java` → build.bat/run-checks.bat 挂项 /137→/138（python 重编号）。i18n：组件文案（"未确认"/"无报警"）本轮中文直写，键位迁移随后续批次（Ruling-1）。
