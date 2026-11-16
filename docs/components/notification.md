# Notification 通知

出现在页面四角的轻量通知，用于异步操作结果的反馈。不阻断后台操作，默认 4.5 秒后自动关闭，也可手动关闭。

## 基本用法

默认出现在右上角，包含类型图标、标题与描述。

![基本用法](../screenshots/notification-default.png)

```java
import org.swelement.ui.AstNotification;
import javax.swing.JFrame;

JFrame frame = new JFrame();
AstNotification.show(frame, AstNotification.NotificationType.SUCCESS, "成功", "数据已保存");
```

## 不同位置

通过 `Position` 指定出现在四个角之一：TOP_RIGHT（默认）、TOP_LEFT、BOTTOM_RIGHT、BOTTOM_LEFT。同位置多条通知会自动向下/向上堆叠。

## 显示在系统屏幕上（不受窗口裁剪）

通知与 `AstMessage` 都挂在**屏幕级窗口**（`org.swelement.core.ScreenLayer`，一个无边框、不可聚焦的 `JWindow`）上，
位置一律使用**屏幕坐标**，因此：

- **即使把面板缩小到很小，通知依然出现在屏幕角上**，不会因为超出窗口边界而被裁掉；
- 多显示器时定位在 owner 所在的那块屏幕，而不是固定主屏；
- owner 窗口关闭时，屏幕级窗口随之释放。

```java
import org.swelement.ui.AstNotification;
import javax.swing.JFrame;
import java.awt.Point;

// 面板刻意很小：通知依然完整显示在屏幕右上角
JFrame small = new JFrame();
small.setSize(240, 160);
small.setLocation(80, 80);
small.setVisible(true);

AstNotification.show(small, AstNotification.NotificationType.INFO, "提示", "面板再小也能看到");
```

![不同位置](../screenshots/notification-position.png)

```java
import org.swelement.ui.AstNotification;
import javax.swing.JFrame;

JFrame frame = new JFrame();
AstNotification.show(frame, AstNotification.NotificationType.WARNING, "警告", "表单存在未填写项", 0, AstNotification.Position.BOTTOM_LEFT, null);
AstNotification.show(frame, AstNotification.NotificationType.INFO, "提示", "这是一条较长的通知内容", 6000, AstNotification.Position.BOTTOM_RIGHT, null);
```

## 类型

| 类型 | 说明 | 左侧图标 |
|------|------|----------|
| SUCCESS | 成功 | 绿色对勾圆点 |
| WARNING | 警告 | 黄色叹号圆点 |
| INFO | 信息 | 蓝色信息圆点 |
| ERROR | 错误 | 红色叉号圆点 |

## Notification 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| show(owner, type, title, message) | 右上角显示通知（默认 4.5s 自动关闭） | Window, NotificationType, String, String | void |
| show(owner, type, title, message, durationMs) | 指定自动关闭时长（毫秒，≤0 用默认） | + int | void |
| show(owner, type, title, message, durationMs, pos) | 指定位置 | + Position | void |
| show(owner, type, title, message, durationMs, pos, onClose) | 关闭（自动或手动）后回调 | + Runnable | void |

## 正文点击回调（onClick，W6 批次 B）

`show` 追加第 8 参 `onClick`（全参入口，既有 4/5/6/7 参重载零改动——7 参 onClose 版委托
至此）：mouseReleased 左键、无拖拽（<4px）且点击卡片**正文**（关闭按钮区除外）→ 回调
并关闭卡片；关闭按钮 × / 自动超时 / dismissAll / owner 清算路径**不触发** onClick
（onClose 照常）。A5 说明：onClick 随通知卡片强引用持有至卡片关闭，无弱引用失效问题。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstNotification;

JFrame frame = new JFrame();
AstNotification.show(frame, AstNotification.NotificationType.INFO, "批次交接完成", "点击本卡片正文打开交接详情",
        5000,                                  // 停留 5 秒（≤0 取默认）
        AstNotification.Position.TOP_RIGHT,    // 角位
        null,                                  // onClose（关闭开始回调，null = 无）
        new Runnable() { public void run() {   // onClick：点正文触发并关闭卡片（×/超时不触发）
            System.out.println("打开交接详情（onClick）");
        }});
```

## key 关联单条关闭（W14-T5）

`show(...)` 九参全参入口（**第 9 参 `key`**，其余重载逐级委托——4/5/6/7/8 参签名零改动）：非空 key 与 `dismiss(Window, String)` 关联；**无 Message 式 key 合并**（同 key 多次 show 各自成条，javadoc 写死）。`dismiss(owner, key)` 恰关该 key 的可见条目（同 key 可见多条全关；**排队未显示项不受影响**——FIFO 保持，显示后仍可按 key 关；`onClose` 照常；幂等再关 / 未知 key no-op 不误伤）。owner / key 为 null 抛 IAE。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstNotification;

JFrame frame = new JFrame();
AstNotification.show(frame, AstNotification.NotificationType.SUCCESS, "数据同步完成", "同 key show 各自成条",
        10000, AstNotification.Position.TOP_RIGHT, null, null, "demo-sync-done");   // 第 9 参 key
AstNotification.dismiss(frame, "demo-sync-done");   // 恰关同 key 可见条（onClose 照常）
```
