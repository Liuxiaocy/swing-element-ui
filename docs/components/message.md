# Message 全局消息

顶部居中的轻量 Toast：`AstMessage` 为纯静态门面，不拦截后台操作，默认 3 秒自动
关闭。宿主是**屏幕级窗口**（`org.swelement.core.ScreenLayer`，挂在 owner 所在屏幕
上而非 owner 的 JLayeredPane），位置一律屏幕坐标——**面板再小消息也不会被窗口边界
裁掉**；多显示器时定位在 owner 所在屏。多条消息向下堆叠（每条错开 56px），可见
数有上限，超限进 FIFO 队列依次补位。

## 快速开始

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame("批次导入");
frame.setSize(320, 200);
frame.setVisible(true);

AstMessage.show(frame, AstMessage.MessageType.SUCCESS, "导入成功");          // 默认 3s 自动关闭
AstMessage.show(frame, AstMessage.MessageType.ERROR, "第 12 行批次号重复", 5000); // 自定义时长
```

## show 参数族与 key 合并

- `show(owner, type, text)`——三参默认时长（3000ms）；
- `show(owner, type, text, durationMs)`——自定义时长（≤0 用默认；<500 钳到 500）；
- `show(owner, type, text, durationMs, key)`——**key 合并语义**（AntD message 对齐）：
  key 非空且同 owner 同 key 已可见时，**更新文本、复位存活时长并置顶**——不新增
  条目、不参与超限排队；不同 key 正常新增。注意：已进入超限 FIFO 队列的同 key 项
  不合并（队列保持 FIFO 语义）。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
frame.setVisible(true);

AstMessage.show(frame, AstMessage.MessageType.INFO, "校验中…", 8000, "validate");
AstMessage.show(frame, AstMessage.MessageType.INFO, "校验完成", 8000, "validate");
// 同 key：不新增条目——文本更新为「校验完成」、时长复位、位置置顶
```

## 类型化门面（owner 版 + 全局版）

四个类型各有一对静态门面。**owner 版**显式指定宿主窗口；**全局无 owner 版**
（AntD `message.info(content)` 用法）自动解析当前活动窗口为宿主（活动窗口优先、
退焦点窗口；两者皆无——如启动早期无任何窗口——抛 IllegalArgumentException）。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
frame.setVisible(true);

AstMessage.success(frame, "保存成功");        // owner 版
AstMessage.warning(frame, "库存低于安全线");
AstMessage.info("已切换到后台计算");           // 全局版：自动落活动窗口
```

## 堆叠上限与排队

- `setMaxVisible(int)`——每 owner 可见上限（默认 4；须 >0 否则 IAE；仅对之后的
  show 生效，队列中已排队的项不受影响）；
- 超限的 show 进入该 owner 的 **FIFO 队列**不显示；任一可见项关闭（自动到期）后
  弹出队首一条按原参数正常显示；
- owner 窗口关闭即清算：注册表、队列、定时器与屏幕级窗口一并释放（不会跨窗口
  泄漏强引用）；
- `getVisibleCount(owner)`——当前该 owner 可见条数（排队中的不计入）。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessage;

JFrame frame = new JFrame();
frame.setVisible(true);

AstMessage.setMaxVisible(3);                       // 每 owner 可见上限（默认 4，须 >0）
int visible = AstMessage.getVisibleCount(frame);   // 当前可见条数（排队项不计）
```

## 类型

| 类型 | 说明 | 图标 |
|------|------|------|
| INFO | 信息 | info 灰色圆底 i |
| SUCCESS | 成功 | 绿色圆底对勾 |
| WARNING | 警告 | 黄色实心三角叹号 |
| ERROR | 错误 | 红色圆底叉号 |

## 方法总表

AstMessage 全部为静态成员（3 个 show 重载 + 8 个类型化门面 + 上限/查询口），
另有嵌套枚举 `MessageType { INFO, SUCCESS, WARNING, ERROR }`。

| 方法 | 说明 |
|---|---|
| `show(Window, MessageType, String)` | 顶部居中显示（默认 3s 自动关闭；owner/type/text 为 null 抛 IAE；owner 须为 RootPaneContainer） |
| `show(Window, MessageType, String, int)` | 自定义时长（≤0 用默认 3000；<500 钳到 500） |
| `show(Window, MessageType, String, int, String)` | key 合并：同 owner 同 key 已可见则更新文本、复位时长并置顶（不新增、不排队） |
| `info(Window, String)` / `success(Window, String)` / `warning(Window, String)` / `error(Window, String)` | 类型化门面（owner 版） |
| `info(String)` / `success(String)` / `warning(String)` / `error(String)` | 类型化门面（全局版：自动解析活动窗口为宿主；无活动窗口抛 IAE） |
| `setMaxVisible(int)` | 每 owner 可见上限（默认 4；≤0 抛 IAE；仅影响之后的 show） |
| `getVisibleCount(Window)` | 该 owner 当前可见条数（不含排队项） |

## 相关组件

- [Notification](notification.md)——四角位置、可手动关闭、带标题/描述/关闭回调的
  通知（同挂屏幕级窗口）；
- [MessageBox](messagebox.md) / [Dialog](dialog.md)——需要用户确认的模态弹层
  （Message 不需要用户响应）。

## V1 边界

- **无手动关闭 API**：移除路径只有自动到期定时器（及宿主死亡时的清理兜底）——
  需要手动关闭请用 [Notification](notification.md)；
- Toast 不响应 Esc 与外部点击（靠计时器自行消失，避免误关触发按钮刚弹出的消息）；
- 全局门面在无任何活动窗口时（应用启动早期/全部最小化依赖实现）抛
  IllegalArgumentException——建议过渡期显式传 owner；
- 消息文本单行省略号截断（超长不换行，卡宽上限 640px）；
- key 合并仅按 owner + key 精确匹配（跨 owner 不合并）。

自检：`java -ea -cp out org.swelement.ui.AstMessage`
