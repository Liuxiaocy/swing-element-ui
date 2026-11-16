# Message 全局消息

顶部居中的轻量 Toast：`AstMessage` 为纯静态门面，不拦截后台操作，默认 3 秒自动关闭。
宿主是屏幕级窗口（挂在 owner 所在屏幕而非 owner 的 JLayeredPane），位置一律屏幕坐标
——owner 窗口再小消息也不会被裁掉；多显示器时定位在 owner 所在屏。多条消息向下堆叠
（每条错开 56px），可见数有上限，超限进 FIFO 队列依次补位。

## 基本用法

三参 `show` 用默认时长，四参自定义时长。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame("批次导入");
frame.setSize(320, 200);
frame.setVisible(true);

AstMessage.show(frame, AstMessage.MessageType.SUCCESS, "导入成功");            // 默认 3s 自动关闭
AstMessage.show(frame, AstMessage.MessageType.ERROR, "第 12 行批次号重复", 5000); // 自定义时长
```

## 类型化门面

四个类型各有一对静态门面。owner 版显式指定宿主窗口；全局无 owner 版自动解析当前
活动窗口为宿主（活动窗口优先、退焦点窗口；两者皆无时抛 IllegalArgumentException）。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
frame.setVisible(true);

AstMessage.success(frame, "保存成功");        // owner 版
AstMessage.warning(frame, "库存低于安全线");
AstMessage.info("已切换到后台计算");           // 全局版：自动落活动窗口
```

## key 合并与排队

五参 `show` 支持 key 合并语义：key 非空且同 owner 同 key 已可见时，更新文本、复位
存活时长并置顶——不新增条目、不参与超限排队；不同 key 正常新增。可见数达到上限
（`setMaxVisible`，默认 4）时，超限的 show 进入该 owner 的 FIFO 队列，任一可见项关闭
后弹出队首一条按原参数显示。owner 窗口关闭即清算全部消息与队列。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
frame.setVisible(true);

AstMessage.show(frame, AstMessage.MessageType.INFO, "校验中…", 8000, "validate");
AstMessage.show(frame, AstMessage.MessageType.INFO, "校验完成", 8000, "validate");
// 同 key：不新增条目——文本更新为「校验完成」、时长复位、位置置顶

AstMessage.setMaxVisible(3);                      // 每 owner 可见上限（默认 4，须 > 0）
int visible = AstMessage.getVisibleCount(frame);  // 当前可见条数（排队项不计入）
```

## 类型

`MessageType` 决定左侧矢量图标的语义色（INFO 灰 / SUCCESS 绿 / WARNING 黄三角 /
ERROR 红）：

| 类型 | 说明 |
|------|------|
| INFO | 信息（灰色圆底 i） |
| SUCCESS | 成功（绿色圆底对勾） |
| WARNING | 警告（黄色实心三角叹号） |
| ERROR | 错误（红色圆底叉号） |

## Message 属性

show 参数族（AstMessage 无实例状态，全部经静态方法传入）：

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| type | 消息类型 | MessageType | INFO / SUCCESS / WARNING / ERROR | —（必填） |
| text | 消息文本 | String | 单行省略号截断（卡宽 280–640px） | —（必填） |
| durationMs | 自动关闭时长（ms） | int | ≤ 0 用默认；< 500 钳到 500 | 3000 |
| key | 合并键（同 owner 同 key 更新并置顶） | String | — | null |
| maxVisible | 每 owner 可见上限 | int | > 0 | 4 |

## Message 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| show | 显示消息（默认 3s 自动关闭） | Window owner, MessageType type, String text | void |
| show | 显示消息（自定义时长） | Window owner, MessageType type, String text, int durationMs | void |
| show | 显示消息（key 合并语义） | Window owner, MessageType type, String text, int durationMs, String key | void |
| info / success / warning / error | 类型化门面（owner 版） | Window owner, String text | void |
| info / success / warning / error | 类型化门面（全局版，自动解析活动窗口） | String text | void |
| setMaxVisible | 每 owner 可见上限（≤ 0 抛 IAE；仅影响之后的 show） | int max | void |
| getVisibleCount | 该 owner 当前可见条数（不含排队项） | Window owner | int |
| close | 按 key 关闭单条（W14-T5；hide 走自动到期同一收口链——计时器停+退场动画+移表/重排；已关 key 再关 / 未知 key 均 no-op 不误伤） | Window owner, String key | void |
| closeAll | 全清该 owner 可见条目（W14-T5；超限排队项不动 FIFO 保持）；无参版解析活动窗口（null IAE） | Window owner ／ 无参 | void |

手动关闭见下节（W14-T5 `close(owner,key)` / `closeAll(owner)`——按 key 恰关单条或全清可见条目）；需要四角定位请用
AstNotification，需要用户确认的模态反馈用 AstMessageBox。

自检：java -ea -cp out org.swelement.ui.AstMessage

## 按 key 关闭（W14-T5）

`show(...)` 五参重载末参 `key`（非空时与编程关闭关联；同 owner 同 key 合并语义不变）；`close(Window owner, String key)` 恰关该 owner 下带此 key 的可见条目（已关 key 再关 / 未知 key 均 no-op 不误伤）；`closeAll(Window owner)` 全清该 owner **可见**条目（超限排队项不动——FIFO 保持，槽位空出后仍按原参数弹出）；`closeAll()` 活动窗口便捷口径（解析为 null 时 IAE）。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
AstMessage.show(frame, AstMessage.MessageType.INFO, "导出任务完成", 10000, "demo-job-done");   // 第 5 参 key 关联
AstMessage.close(frame, "demo-job-done");   // 恰关带 key 单条（未知/已关 key no-op 不误伤）
AstMessage.closeAll(frame);                 // 全清可见条目（排队项 FIFO 不动）
```
