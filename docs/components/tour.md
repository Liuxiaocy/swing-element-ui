# Tour 新手引导

步骤化遮罩高亮引导（批三十九）：半透明暗幕 + 目标组件周界圆角镂空 + 洞旁浮动
说明卡（标题/描述/步号 + 上一步/下一步/完成导航）。复杂演示页与业务页的首次
使用引导。

```java
import javax.swing.JComponent;
import org.swelement.ui.AstTour;

JComponent stepOne = new javax.swing.JLabel("页面上的任意组件均可作引导目标");
AstTour tour = new AstTour(
        new AstTour.TourStep(stepOne, "筛选", "按产线/日期过滤工单"),
        new AstTour.TourStep(null, "完成", "开始使用吧"));   // null 目标 = 居中说明步
tour.setOnFinished(new Runnable() { public void run() { /* 标记引导已读（持久化归业务） */ } });
// 真实页面：tour.start(宿主窗口.getRootPane());——目标组件已在窗口内时可
tour.start(javax.swing.SwingUtilities.getRootPane(stepOne));   // 由目标向上解析 RootPane
```

## 机制

- **`start(JRootPane)`**：换装 RootPane 的 glassPane 为自绘遮罩；**`end()`** 还原
  并触发完成回调（完成或手动中止同路）；
- **洞内鼠标透传（V2，批四十二）**：洞内点击落到目标组件（交互式引导——引导期
  可直接操作目标）；洞外暗幕仍全拦截；说明卡区域恒可点；
- **镂空几何**：目标 bounds（换算遮罩坐标）外扩 8px、圆角 10px；目标 null = 居中
  说明步骤（无洞）；**每帧重算**——窗口缩放自适应；
- **说明卡定位**：洞下方优先，越界依次上方/钳制水平；卡宽 300px；
- **导航**：首步无「上一步」；末步「下一步」变「完成」（`next()` 到末步即收口
  `end()`）。

## Tour 方法

| 方法 | 说明 |
|---|---|
| `AstTour(TourStep...)` | 构造（≥1 步；null/空/含 null 元素 IAE） |
| `start(JRootPane)` | 开始（换装 glassPane；进行中重入即重建；null IAE） |
| `next()` / `previous()` | 步导航（末步 next = 完成；首步 previous 无效） |
| `end()` | 结束（还原 glassPane + 完成回调；幂等） |
| `isActive()` / `getCurrentIndex()` / `getStepCount()` | 状态 |
| `setOnFinished(Runnable)` | 完成回调（null 清除） |

## TourStep schema

`new TourStep(target, title, desc)`——标题 null/空白 IAE；target null = 居中
说明步骤；desc 可空。

## V1 边界

- **键盘导航已入（V2，批四十二）**：→/Enter 下一步、← 上一步、Esc 结束（窗口级绑定不依赖焦点）；
- **单实例**（同 RootPane 重入 start 即重建）；
- 无自动定位探测（目标由业务显式给）。

自检：`java -ea -cp out org.swelement.ui.AstTour`

## 引导编程面（W14-T6）

`goTo(int idx)`：跳步（`refreshStep` 单点——步卡/onStepChange/遮罩洞同步；越界 no-op，与 next/previous 边界静默同口径）。`start(JRootPane rootPane, int startIdx)`：指定起始步（越界/负值 IAE 附值；单参 `start(root)` 委托 startIdx=0 零变化）。`setOnStepChange(Consumer<Integer>)`：步下标回调（start〔含起始步〕/goTo/previous/next 全走 refreshStep 单点；null 清除）。`setShowClose(boolean)`：步卡 × 钮（AstCloseButton 直派监听 = 用户点击语义 → `end()` + onFinished；**默认不挂**——零变化）。`setMaskBlocking(boolean)` / `setTargetAreaClickable(boolean)` 洞内点击组合语义矩阵：**false（默认）× 任意 = 洞内外均透传可点**（批四十二 V2 零变化现状）；**true × false（默认）= 遮罩全拦截、洞仅高亮**（引导期防误操作）；**true × true = 洞内恢复透传可点**（暗幕仍拦——两开关互补）。判定式：`洞内 && (!maskBlocking || targetAreaClickable)` → 透传。

```java
import javax.swing.JRootPane;
import org.swelement.ui.AstTag;
import org.swelement.ui.AstTour;

AstTag target = new AstTag("筛选区", AstTag.Type.INFO, false);
AstTour tour = new AstTour(new AstTour.TourStep(target, "筛选", "按产线过滤工单列表"));
tour.setOnStepChange(new java.util.function.Consumer<Integer>() {
    public void accept(Integer idx) { System.out.println("当前步 " + idx); }   // start/goTo/next/previous 单点
});
tour.setShowClose(true);        // 步卡 × 钮（点击 = end + onFinished；默认不挂）
tour.setMaskBlocking(true);     // 遮罩全拦截（默认 false 洞内外均透传）
tour.setTargetAreaClickable(false);
// tour.start(rootPane, 1);     // 指定起始步（越界/负值 IAE）；goTo(i) 跳步越界 no-op
```
