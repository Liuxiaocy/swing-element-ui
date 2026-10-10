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
