# Drawer 抽屉

从屏幕一侧（左 / 右 / 上 / 下）滑出的模态面板，常用于详情、设置、筛选表单。`AstDrawer`
为纯静态门面：在 owner 窗口的 GlassPane 上铺半透明遮罩 + 一张抽屉卡片（48px 标题栏 +
可滚动内容区），贴屏幕边的两角为直角、朝内容一侧两角为圆角。滑入 / 滑出为主题基础
时长（220ms）的 easeInOut 动画。关闭路径：标题栏 ×、点击遮罩空白区、Esc、或被同一
owner 的新抽屉替换。

## 基本用法

五参 `show` 指定尺寸与关闭回调；内容超高时自动包纵向滚动。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import org.swelement.ui.AstDrawer;

JFrame frame = new JFrame("批次");
frame.setSize(800, 600);
frame.setVisible(true);

JLabel body = new JLabel("批次 LOT-2601 详情");

AstDrawer.show(frame, AstDrawer.Direction.RIGHT, "批次详情", body, 360, new Runnable() { public void run() { /* 关闭后回调 */ } });
```

## 滑出方向

`Direction` 四向：LEFT / RIGHT 为水平抽屉（占满宿主高度），TOP / BOTTOM 为垂直抽屉
（占满宿主宽度）。四参 `show` 使用默认尺寸、无关闭回调。

```java
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstDrawer;

JFrame frame = new JFrame();
frame.setSize(800, 600);
frame.setVisible(true);

JPanel filterPanel = new JPanel();
JPanel settingsPanel = new JPanel();

AstDrawer.show(frame, AstDrawer.Direction.LEFT, "筛选条件", filterPanel);                // 默认尺寸
AstDrawer.show(frame, AstDrawer.Direction.BOTTOM, "高级设置", settingsPanel, 200, null); // 垂直抽屉传高度
```

## 尺寸与替换语义

- size（水平 = 宽、垂直 = 高）传 -1 使用默认：水平 360、垂直 280；实际值被钳制在
  水平 [240, 宿主宽 × 0.6]、垂直 [160, 宿主高 × 0.6] 范围内；
- 同一 owner 已有抽屉时再次 `show`：旧抽屉立即移除（不走滑出动画）并同步触发其
  onClosed，再打开新抽屉；
- 非 EDT 调用自动转发到事件线程；owner / dir / title / body 为 null，或 owner 不是
  RootPaneContainer 时抛 IllegalArgumentException。

## Drawer 属性

show 参数族（AstDrawer 无实例状态，全部经静态方法传入）：

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| dir | 滑出方向 | Direction | LEFT / RIGHT / TOP / BOTTOM | —（必填） |
| title | 标题栏文字（超长省略号截断） | String | 非空 | — |
| body | 内容面板（超高自动纵向滚动） | JComponent | 非空 | — |
| size | 抽屉尺寸：水平 = 宽、垂直 = 高（px） | int | -1 = 默认；水平钳 [240, 宿主宽 × 0.6]，垂直钳 [160, 宿主高 × 0.6] | 水平 360 / 垂直 280 |
| onClosed | 关闭动画完成后回调 | Runnable | — | null |

## Drawer 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| show | 显示抽屉（默认尺寸、无关闭回调） | Window owner, Direction dir, String title, JComponent body | void |
| show | 显示抽屉（指定尺寸与关闭回调） | Window owner, Direction dir, String title, JComponent body, int size, Runnable onClosed | void |
| close | 关闭当前抽屉（滑出关闭并触发 onClosed） | Window owner | void |
| isShowing | 是否有抽屉正在显示（须在 EDT 调用） | Window owner | boolean |
| setUserCloseEnabled / isUserCloseEnabled | 禁止/允许用户关闭（×/Esc/遮罩；程序 close 不受限；随卡片生命周期；isUserCloseEnabled 须在 EDT 调用） | Window owner, boolean / Window owner | void / boolean |

与 Dialog 的分工：居中的确认 / 表单弹层用 AstDialog，侧边滑出的长内容面板用 Drawer；
两者共用 GlassPane 模态机制。

自检：java -ea -cp out org.swelement.ui.AstDrawer


## 编程式关闭与用户关闭锁（A3）

- `AstDrawer.close(owner)`：滑出关闭并触发 onClosed；无抽屉时无操作。
- `AstDrawer.setUserCloseEnabled(owner, false)`：锁住 × / Esc / 点遮罩；程序 close 不受影响。
- 抽屉没有确定按钮，无确认通道；表单型抽屉的异步提交用 `AstFormDrawer`。

## 高级交互（2026-10-23）

- **焦点陷阱**：抽屉打开后 Tab 循环限定抽屉卡内；关闭后还原宿主 policy。
- **边缘拖宽**：`AstDrawer.setResizeEnabled(true)`（默认 false）——朝内容一侧边缘 4px 命中区（方向光标）拖拽调整宽/高，钳制 [240/160, 宿主 60%]。

## 关闭前拦截 veto（W14-T5）

`setBeforeCloseHandler(Window owner, BooleanSupplier handler)` 与 `AstDialog.setBeforeCloseHandler` **同名 API 同契约**（javadoc 互指）：仅用户路径征询——× / Esc / 点遮罩（三者均汇入 `close(true)`；抽屉无取消按钮，单闸恰一次征询）；false 阻止本次关闭；**程序 `close(owner)`**（→ `close(false)`）**不征询不受拦**且 `onClosed` 照常；null 清除（默认）；随卡片生命周期；异常按阻止 + 单行留痕；非 EDT 自动转 EDT。

```java
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstDrawer;

JFrame frame = new JFrame();
JPanel body = new JPanel();
AstDrawer.show(frame, AstDrawer.Direction.RIGHT, "工序参数", body);   // 先 show 再设拦截
AstDrawer.setBeforeCloseHandler(frame, new java.util.function.BooleanSupplier() {
    public boolean getAsBoolean() { return false; }   // ×/Esc/遮罩均被拦；程序 close 直达
});
```
