# Loading 加载

全局加载遮罩：12 段弧线旋转指示器（Element UI 经典环形进度，约 1s 一圈）+ 可选文字
提示。两种模式：WRAP 包裹任意 JComponent 并在其上铺遮罩；FULLSCREEN 作为 JFrame 的
GlassPane 全屏锁定。显隐带 220ms 淡入淡出；loading 期间冻结层拦截鼠标 / 键盘事件
（WRAP 只拦截遮罩范围内，FULLSCREEN 消费窗口内一切事件）。

## 基本用法

WRAP 模式：构造时传入目标组件，之后把 AstLoading 本身（而非目标组件）加入界面。

```java
import javax.swing.JFrame;
import javax.swing.JTable;
import org.swelement.ui.AstLoading;

JTable table = new JTable(20, 6);
AstLoading loader = new AstLoading(AstLoading.Mode.WRAP, table);

JFrame frame = new JFrame("产量报表");
frame.add(loader);                  // 注意加入的是 loader（内部包裹 table）
frame.setSize(640, 420);
frame.setVisible(true);

loader.showLoading("数据加载中…");    // 显示遮罩（淡入）
loader.hideLoading();                // 数据到达后隐藏（淡出）
```

## 全屏模式

FULLSCREEN 模式：设为窗口 GlassPane，遮罩铺满窗口并冻结全部交互，中央显示圆角加载卡。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstLoading;

JFrame frame = new JFrame("提交");
frame.setSize(640, 420);
frame.setVisible(true);

AstLoading full = new AstLoading(AstLoading.Mode.FULLSCREEN, null);
frame.setGlassPane(full);

full.showLoading("正在提交请求…");    // 冻结整个窗口（鼠标 / 键盘均拦截）
full.hideLoading();
```

## 延迟显示与自定义外观

`setDelay` 让短请求完全不显示遮罩（避免闪烁）；遮罩底色与指示器尺寸可调。长文案按
卡宽逐字换行（最多 5 行，超限省略号并转 tooltip）。

```java
import java.awt.Color;
import org.swelement.ui.AstLoading;

AstLoading loader = new AstLoading(AstLoading.Mode.FULLSCREEN, null);

loader.setDelay(300);                       // 300ms 内结束的请求不闪遮罩
loader.setSpinnerSize(64);                  // 指示器外径（默认 48，最小 16）
loader.setBgColor(new Color(0, 0, 0, 120)); // 自定义遮罩底色；null 恢复默认

String text = loader.getText();             // 当前提示文字
int delay = loader.getDelay();              // 当前延迟毫秒数
int spinner = loader.getSpinnerSize();      // 当前指示器外径
```

## Loading 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| mode | 加载模式 | Mode | WRAP / FULLSCREEN | —（必填） |
| target | WRAP 模式被包裹的目标组件 | JComponent | WRAP 必填；FULLSCREEN 传 null | null |
| text | 加载提示文字（showLoading 传入） | String | 卡内换行，最多 5 行 | "" |
| bgColor | 遮罩底色（含 alpha） | Color | null = 模式默认色（WRAP 用主题 fillBlank；FULLSCREEN 随主题亮纱 / 深纱） | null |
| spinnerSize | 指示器外径（px） | int | ≥ 16 | 48（DEFAULT_SPINNER_SIZE） |
| delay | 延迟显示毫秒数 | int | ≥ 0；0 = 立即显示 | 0 |

## Loading 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstLoading | 构造加载遮罩（WRAP 须传 target，FULLSCREEN 传 null） | Mode mode, JComponent target | — |
| showLoading | 显示遮罩（有延迟则到期后淡入；null 文案视为空串） | String loadingText | void |
| hideLoading | 隐藏遮罩（淡出；WRAP 先恢复目标组件可见） | 无 | void |
| setDelay / getDelay | 延迟显示毫秒数（< 0 抛 IAE） | int ms | void / int |
| setSpinnerSize / getSpinnerSize | 指示器外径（< 16 抛 IAE） | int px | void / int |
| setBgColor / getBgColor | 遮罩底色（null 恢复模式默认） | Color c | void / Color |
| getMode / getTarget / getText | 读取模式 / 目标组件 / 提示文字 | 无 | Mode / JComponent / String |
| isLoadingVisible | 是否处于显示状态 | 无 | boolean |
| getOverlayAlpha | 当前遮罩透明度（0.0–1.0，淡入淡出过程中间值） | 无 | float |

自检：java -ea -cp out org.swelement.ui.AstLoading

## service 一行式全屏加载（W14-T6）

`AstLoading.service(Component owner, String text)`：文档用法单行化——内部完成 FULLSCREEN 实例装配 + `setGlassPane` + `showLoading`，返回实例供调用方 `hideLoading()` 收口（`anim.stop` + `setProgress(0)` 后隐藏）。**宿主既有 glassPane 被替换且 hideLoading 不还原装配**（调用方如需还原自行暂存，javadoc 写死）；零全局登记（生命周期归调用方）；owner 为 null 或不在任何窗口层级中抛 IAE。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstLoading;

JFrame frame = new JFrame();
AstLoading loading = AstLoading.service(frame, "正在同步产线数据…");   // 装配 + 挂 glassPane + 显示
loading.hideLoading();   // 调用方收口
```
