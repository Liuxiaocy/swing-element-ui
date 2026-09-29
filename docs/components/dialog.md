# Dialog 对话框

模态对话框：`AstDialog` 为纯静态门面——在 owner 窗口的 **GlassPane** 上铺全屏遮罩
+ 居中圆角卡片（标题栏 + 内容区 + 按钮栏），激活期拦截 owner 的全部交互（不是
`JDialog`，无独立窗口句柄、不进任务栏，随 owner 窗口存在）。结果经
`ResultCallback` 异步回调（RESULT_OK / RESULT_CANCEL），[AstMessageBox](messagebox.md)
即构建于此之上。非 EDT 调用自动转发到事件线程。

## 快速开始

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame("工单");
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("确认暂停批次 LOT-2601？"));

AstDialog.show(frame, "暂停确认", body, code -> {
    if (code == AstDialog.RESULT_OK) {
        // 确认分支
    }
    // 其余值 = RESULT_CANCEL（取消按钮 / × / Esc）
});
```

四参 `show` 使用默认按钮文字（i18n：确定 / 取消）。用户做出选择后回调先行，
随后整卡淡出、GlassPane 复位（遮罩解除、焦点归还）。

## 自定义按钮文字

六参 `show` 可定制按钮文字；**cancelText 传 null 或空串则不显示取消按钮**
（单确认按钮形态）。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("配方已修改，是否保存？"));

AstDialog.show(frame, "保存配方", "保存并关闭", "仅保存", body, code -> {
    // RESULT_OK = 「保存并关闭」，RESULT_CANCEL = 「仅保存」
});
```

参数守卫：owner / title / okText 为 null 抛 IAE；owner 须为
`RootPaneContainer`（JFrame/JDialog 等）。

## 键盘（Esc = 取消 / Enter = 确认）

AntD Modal 对齐（2026-09-28 新增），两条通道装配位置刻意不同：

- **Esc = 取消**：GlassPane 内置 Esc 通道（Toolkit 级键监听，模态激活期窗口级
  生效，遮罩解除时自动清除）——模态期 GlassPane 抢焦点，是真正的焦点属主；
- **Enter = 确认**：装在卡片层（WHEN_ANCESTOR）——焦点在卡片内任一组件
  （如确认按钮）时命中。刻意不装窗口级，避免劫持正文输入框的 Enter 换行；
- **防重入**：Esc / Enter / 按钮 / × 多通道并发触发只结算一次（首个到达的结果
  生效，后续通道 no-op）；
- **无取消按钮时 Esc 退化为确认**（单按钮形态的合理语义）。

## 关闭路径与二次 show 清算

- **关闭路径**：确定按钮 / Enter → RESULT_OK；取消按钮 / 标题栏 × / Esc →
  RESULT_CANCEL。回调在淡出动画之前同步执行（先拿结果、后看动画）；
- **二次 show 清算**（防吞卡）：同一 owner 上已有卡片时再次 `show`，前卡被**同步
  清算**——立即回调 RESULT_CANCEL 并执行其关闭收尾（不走异步淡出，避免前卡
  收尾误关新卡的遮罩），GlassPane 上同一时间只有一张卡；
- **自定义卡片**：`makeCard(title, okText, cancelText, body, cb, onClosed)` 返回
  卡片组件（`AstDialog.DialogCardPanel`），供需要自管挂载的场合复用；onClosed 在
  关闭动画完成后执行。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstDialog;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

JPanel body = new JPanel();
body.add(new JLabel("第一步：选择产线"));

AstDialog.show(frame, "第一步", body, code -> { });   // 卡 A 在屏
// 未等 A 关闭再次 show：A 立即清算为 RESULT_CANCEL，B 顶替居中
JPanel body2 = new JPanel();
body2.add(new JLabel("第二步：确认参数"));
AstDialog.show(frame, "第二步", body2, code -> { });
```

## GlassPane 模态说明

- 首次 `show` 时经 `GlassPane.install(rootPane)` 安装并复用（clientProperty 登记，
  同一 owner 重复 show 不重复安装）；
- 激活期 GlassPane 全屏可见并**抢夺焦点**，owner 内其他组件收不到鼠标/键盘事件
  ——模态即遮罩；卡片关闭（淡出动画收尾）时 `setActive(false)` 解除拦截并归还
  焦点属主；
- Esc 通道与卡片生命周期同绑定：遮罩解除时动作自动清除，无残留键监听；
- 卡片宽度随内容自适应（首选宽 480–720px，高度上限 640px；最小尺寸 320×260）；
  卡片底色走主题 overlaySurface token（暗色主题提亮一级与窗口底分层）。

## 方法总表

AstDialog 全部为静态成员（2 个 show 重载 + makeCard），另有结果码常量与回调接口。

| 方法 | 说明 |
|---|---|
| `show(Window, String, JComponent, ResultCallback)` | 模态对话框（默认「确定/取消」按钮文字） |
| `show(Window, String, String, String, JComponent, ResultCallback)` | 自定义按钮文字；cancelText 为 null/空串时单确认按钮 |
| `makeCard(String, String, String, JComponent, ResultCallback, Runnable)` | 构建卡片组件（自管挂载复用；onClosed = 关闭动画完成回调） |

常量与嵌套类型：`RESULT_OK = 1`（确定 / Enter）、`RESULT_CANCEL = 2`（取消 / × /
Esc / 二次 show 清算）；`ResultCallback` 接口（`onResult(int resultCode)`）；
`DialogCardPanel`（卡片面板，构造为包内——经 `makeCard` 获取）。

## 相关组件

- [MessageBox](messagebox.md)——alert/confirm 快捷形态（图标 + 固定按钮）；
- [Message](message.md) / [Notification](notification.md)——不需要用户响应的
  非模态反馈。

## V1 边界

- 同一 owner 同一时间只有一张卡片（二次 show 清算前卡）；
- 卡片不可拖拽、不可调整大小；宽度无显式 setter（内容自适应，上限 720px）；
- 回调异常被吞（不向对话框内部泄漏）；关闭动画期间重复触发不再回调（防重入闸）；
- Enter 确认要求焦点已在卡片内（WHEN_ANCESTOR 语义）：弹层展开后焦点被遮罩持有，
  用户点击卡片内任一组件（如确认按钮）后 Enter 才命中——正文中输入框的 Enter
  不受影响；
- Esc/Enter 均为「等价点击对应按钮」，无「阻止关闭」的拦截 API。

自检：`java -ea -cp out org.swelement.ui.AstDialog`
