# Popconfirm 气泡确认框

点击触发件弹出带【取消】【确定】两钮的小卡片，确认后才执行危险操作（表格行删除、
废弃单据等）。比 [Dialog](dialog.md) 轻（非模态、不打断上下文），比「点了就删」安全；
与 [Popover](popover.md) 的区别：内容固定为「图标 + 消息 + 按钮行」、无标题栏，且
**只有点【确定】才触发回调**（取消 / Esc / 弹层外点击均只关闭）。

```java
import org.swelement.ui.AstButton;
import org.swelement.ui.AstPopconfirm;

AstButton deleteBtn = new AstButton("删除工单", AstButton.Type.DANGER, false);
AstPopconfirm pc = new AstPopconfirm(deleteBtn, "确认删除工单 WO-2609-021？此操作不可撤销。");
pc.setConfirmType(AstButton.Type.DANGER);   // 危险操作红色确认钮（默认 PRIMARY）
pc.setOnConfirm(new Runnable() {
    public void run() { System.out.println("已删除"); }
});
pc.setOnCancel(new Runnable() {
    public void run() { System.out.println("已取消"); }
});
new javax.swing.JPanel().add(pc);   // 组件尺寸 = 触发件尺寸，原位替换触发件挂载
```

## 交互语义

| 路径 | 行为 |
|---|---|
| 点触发件 | toggle（再点关闭，不触发任何回调） |
| 点【确定】 | **先关弹层再回调** `onConfirm`（回调里弹 Message/Dialog 不与关闭链冲突） |
| 点【取消】 | 回调 `onCancel` 后关闭 |
| Esc / 弹层外点击 | 只关闭，**不触发任何回调**（AnimatedPopup 内置通道） |

仅 CLICK 触发（hover 触发的确认气泡误触风险高，V1 不做）。

## 视觉

卡片 `overlaySurface` 底 + `borderBase` 边框 + 圆角（与 Popover 卡片同款，深色主题下
与窗口底分层）；消息行 = 问号图标（primary 色，装饰性——与文字语义冗余）+ 消息文字
（fontBody / textPrimary，WCAG AA 断言入 selfCheck）；按钮行右对齐【取消】DEFAULT +
【确定】SMALL 档。开合动画与阴影由 AnimatedPopup 内置，本件零自建定时器。

## Popconfirm 方法

| 方法 | 说明 |
|---|---|
| `AstPopconfirm(JComponent, String)` | wrap 既有触发件（推荐；null 入参 IAE） |
| `AstPopconfirm(String, String)` | 自建 DEFAULT 触发钮（触发文案 null 走 i18n「删除」） |
| `AstPopconfirm.wrap(JComponent, String)` | 静态包装入口（等价首构造器） |
| `setMessage(String)` / `getMessage()` | 消息（null IAE；打开态热更新） |
| `setConfirmType(AstButton.Type)` / `getConfirmType()` | 确认钮类型（默认 PRIMARY；null IAE） |
| `setIconType(AstIcon.Type)` | 消息行图标（默认 QUESTION；null 恢复默认） |
| `setDirection(AnimatedPopup.Direction)` / `getDirection()` | 弹出方位（默认 ABOVE；仅下次 show 生效；null IAE） |
| `setConfirmText(String)` / `setCancelText(String)` | 覆盖按钮文案（null 回落 i18n 确定/取消） |
| `setOnConfirm(Runnable)` / `setOnCancel(Runnable)` | 回调（null 清除；EDT） |
| `showPopconfirm()` / `hidePopconfirm()` / `toggle()` / `isOpen()` | 开合（EDT） |

## V1 边界

- **无 hover 触发**、**无标题栏形态**（需要富内容用 [Popover](popover.md)）；
- 确认钮无内置 loading（AstButton 自带 `loading`，业务可在 onConfirm 内自管）；
- a11y 口径：瞬时反馈类豁免覆写 `getAccessibleContext`（消息为 Swing 文本、按钮自带语义名）。

自检：`java -ea -cp out org.swelement.ui.AstPopconfirm`
（spec：`docs/superpowers/specs/2026-10-26-popconfirm-design.md`）

## 虚拟锚（W14-T6）

`showPopconfirm(JComponent anchor, Rectangle area)` 与 `AstPopover.showPopover(...)` **统一 SPI**（javadoc 互指）：程序化把确认卡片弹到指定锚定区——组件本体无需入行布局（表格行内「删除」按钮等场景）；默认 ABOVE（弹层整体在 area 上方 + 与 area 水平居中——坐标模式 show 对 positioner 落点整体 −shadowPad 的库内既有口径）；锚离层回落 `showPopconfirm()` 内部触发件锚定；已打开 no-op；null anchor/area 抛 IAE；虚拟锚弹层内确认/取消回调照常。

```java
import java.awt.Rectangle;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstPopconfirm;

JFrame frame = new JFrame();
JButton rowDelete = new JButton("删除");
JPanel canvas = new JPanel();
canvas.add(rowDelete);
frame.setContentPane(canvas);   // 锚须在窗口层级；AstPopconfirm 本体无需入行（虚拟锚场景）
AstPopconfirm pc = new AstPopconfirm("确认删除该工序？", "（内置触发件）");
pc.setOnConfirm(new Runnable() { public void run() { System.out.println("已删除"); } });
pc.showPopconfirm(rowDelete, new Rectangle(rowDelete.getSize()));   // 弹到锚定区（默认 ABOVE）
pc.hidePopconfirm();
```
