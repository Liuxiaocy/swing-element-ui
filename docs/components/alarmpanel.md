# AlarmPanel 报警面板

车间报警墙（阶段三）：常驻面板实时展示报警条目（等级/内容/时间），未确认
CRITICAL 条目左缘等级竖条**呼吸**提示，操作员逐条/全部**确认**——
[Alert](alert.md)（页内提示条）与 [Notification](notification.md)（弹出卡片）
覆盖不了的常驻语义。继承容器基类（fillBlank 底 + borderBase 圆角描边），
标题行"报警" + 未确认徽标，条目超过 8 行自动滚动。

```java
import org.swelement.ui.AstAlarmPanel;

AstAlarmPanel panel = new AstAlarmPanel();                  // 空态显示"无报警"
AstAlarmPanel.AlarmListener onAlarm = new AstAlarmPanel.AlarmListener() {   // 强引用持有（弱引用多播）
    public void onAdd(long alarmId, AstAlarmPanel.AlarmLevel level) { }         // 设备异常上报
    public void onAcknowledge(long alarmId, AstAlarmPanel.AlarmLevel level) { } // 操作员处置
    public void onRemove(long alarmId, AstAlarmPanel.AlarmLevel level) { }      // 报警解除
};
panel.addAlarmListener(onAlarm);
long vacuum = panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "真空度异常", System.currentTimeMillis());
long temp   = panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "3号机温度超限", System.currentTimeMillis());
panel.acknowledge(vacuum);      // 呼吸停止，条目保留（已确认态：无竖条 + 次级文字色）
panel.acknowledgeAll();
panel.removeAlarm(temp);        // 报警解除移除
int unacknowledged = panel.getUnacknowledgedCount();
int total = panel.getAlarmCount();
```

MES 报警墙语义：设备异常 → `addAlarm`，操作员处置 → `acknowledge`，
恢复 → `removeAlarm`。回调为可选：`addAlarmListener` / `removeAlarmListener`（A5 弱引用多播——
监听器请保持外部引用，匿名实现直接传入且无外部引用会被 GC 后静默失效）；旧单槽
`setAlarmListener` 已弃用（行为不变，`setAlarmListener(null)` 仍为清除）。

## 排序规则

add/acknowledge/remove 后自动重排：**未确认在前、已确认靠后**；组内**同级按
时间倒序**（新在前）；跨级取等级严格序 CRITICAL > WARNING > INFO（最严重优先）。
已确认条目不移除，移动到确认组尾部：

```java
import org.swelement.ui.AstAlarmPanel;

AstAlarmPanel panel = new AstAlarmPanel();
panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "3号机温度超限", 1_000L);
panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "真空度异常", 3_000L);
panel.addAlarm(AstAlarmPanel.AlarmLevel.CRITICAL, "2号机真空度异常", 2_000L);
// 视图顺序：CRITICAL(3000) → CRITICAL(2000) → WARNING(1000)
panel.acknowledgeAll();   // 条目保留，整组移动到已确认组（视觉降级，不消失）
```

## 呼吸（未确认 CRITICAL）

未确认 CRITICAL 条目左缘 8px 等级竖条呼吸：alpha 0.35↔1.0，单共享
`Animator.goLoop(1000ms)`（一个面板一个循环实例驱动全部呼吸条）；WARNING/INFO
静态；已确认全部静态。无未确认 CRITICAL 时循环在周期边界平滑停止。
`swelement.animation=false`（或 `Animator.setAnimationsEnabled(false)`）→
循环不启动，竖条静态全 alpha（无障碍/远程桌面降级口径）。呼吸节奏可配置 = V2。

等级色 = 主题 info/warning/danger **派生墨**（`ensureContrast(token, fillBase,
3.0)`，Wafer Map 类别墨同口径），双主题对行底 ≥3:1；消息文字 textPrimary
≥4.5:1。时间戳按**系统时区**显示 `HH:mm:ss`。

## 确认交互（V1：自绘文字按钮区）

条目行右缘"确认"文字按钮区（等级派生墨实底 pill + 自动黑白文字，双主题
≥4.5:1），自绘 + `mousePressed` 命中判定；**仅未确认条目可命中**，行内其余
区域点击无动作。确认 = 呼吸停止 + 条目保留（已确认态）。组件式按钮区 V2。

超宽消息省略号截断，悬停 tooltip 显示完整内容（内容显示硬规则）。

## 徽标与空态

- 标题行右侧"未确认 N"徽标（danger 派生墨 pill，N=0 隐藏）——计数与
  `getUnacknowledgedCount()` 同源；
- 无条目时条目区显示"无报警"空态。

## 内部滚动

条目超过 8 行（`MAX_VISIBLE_ROWS = 8`，行高 32 对齐 Select 先例）时滚动条按需
出现（限高在滚动面板首选高上，视图保持自然总高）。

## AlarmPanel 方法

| 方法 | 说明 |
|---|---|
| `addAlarm(AlarmLevel, String, long)` | 新增条目并重排，返回递增报警 id；level/message 为 null 抛 IllegalArgumentException（消息附参数名） |
| `acknowledge(long)` | 确认单条（呼吸停止、条目保留）；不存在 id 或已确认 → 无操作（不触发回调） |
| `acknowledgeAll()` | 全部确认；每条未确认→已确认转移各触发一次 onAcknowledge |
| `removeAlarm(long)` | 移除条目（报警解除）；不存在 id → 无操作 |
| `getUnacknowledgedCount()` / `getAlarmCount()` | 未确认数（徽标同源）/ 全部条目数 |
| `addAlarmListener(AlarmListener)` / `removeAlarmListener(AlarmListener)` | 注册 / 注销生命周期监听（A5 弱引用多播，注册序触发；onAdd/onAcknowledge/onRemove 三回调与旧口同口径；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名实现请保持外部引用） |
| `setAlarmListener(AlarmListener)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；null 清除语义原样保留）——改用 addAlarmListener / removeAlarmListener |
| `isBreathing()` | 呼吸循环是否运行中（动画禁用时恒 false） |

线程口径：所有公开方法须在 EDT 上调用；回调在调用线程上触发。

## V1 边界

- **声光联动**、**MES 事件总线集成** 不做——V2；
- **弹层式报警**（AstNotification 语义位）不做——V2；
- **条目持久化/历史查询**、操作员姓名/确认备注字段 不做——V2；
- **多面板联动聚合**、**呼吸节奏可配置** 不做——V2；
- 组件文案（"报警"/"未确认"/"无报警"/"确认"）本轮中文直写，i18n 迁移随后续批次（Ruling-1）。

自检：`java -ea -cp out org.swelement.ui.AstAlarmPanel`

## 点击事件（W6 批次 B）

`addRowClickListener(Consumer<Integer>)` / `removeRowClickListener(...)`：mouseReleased
左键、无拖拽（<4px）、命中条目行且**不在行右缘「确认」按钮区**时回调行序（与排序视图
同空间——行序 = 点击 y ÷ 行高，事件坐标即视图坐标，滚动偏移由视口换算天然包含）。
确认按钮区保留既有 mousePressed 确认语义，不派发行点击。A5 持有纪律：弱引用多播——
匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源
保持引用。

```java
import org.swelement.ui.AstAlarmPanel;

AstAlarmPanel panel = new AstAlarmPanel();
panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "3号机温度超限", System.currentTimeMillis());
final java.util.function.Consumer<Integer> onRow = new java.util.function.Consumer<Integer>() {
    public void accept(Integer row) {
        System.out.println("点击报警行 " + row);   // 行右缘「确认」区点击不派发
    }
};
panel.addRowClickListener(onRow);   // onRow 须保持外部引用（A5 弱引用纪律）
```

## 报警读回（W15-T1）

纯读回三件：`getAlarms()` 返回**排序视图行序**的只读快照（未确认在前/等级降序/同级时间
倒序——与界面行序一致即「读回所见」；防御性副本，清外部不伤内部）；`getAlarm(long)`
按 id 全字段读回（返回公共只读快照类型 `AlarmInfo`，不存在返回 null）；`isAcknowledged(long)`
确认态读回（不存在返回 false，与 acknowledge/removeAlarm「不存在 id 无操作」同口径）。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getAlarms | 排序视图快照（防御性副本） | — | List&lt;AlarmInfo&gt; |
| getAlarm | 按 id 读回（不存在返回 null） | long alarmId | AlarmInfo |
| isAcknowledged | 确认态读回（不存在返回 false） | long alarmId | boolean |

```java
import org.swelement.ui.AstAlarmPanel;
import java.util.List;

AstAlarmPanel panel = new AstAlarmPanel();
long id = panel.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "气压低", System.currentTimeMillis());

AstAlarmPanel.AlarmInfo info = panel.getAlarm(id);      // 全字段只读快照
boolean acked = panel.isAcknowledged(id);               // 确认前 false
int total = panel.getAlarms().size();                   // -> 1（排序视图快照）
AstAlarmPanel.AlarmInfo missing = panel.getAlarm(999);  // -> null（不存在 id）
