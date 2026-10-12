# Watermark 水印

在任意内容之上平铺旋转文字水印（批三十二）：打印防泄密、追溯截图带工号、预览件
版权标注。**包装式容器**——原位替换任意内容组件即得水印版；水印画在子层之后
（`paint` 尾插），纯装饰不挡鼠标事件，内容照常交互。

```java
import org.swelement.ui.AstCard;
import org.swelement.ui.AstWatermark;

AstWatermark wm = new AstWatermark(new AstCard("检验报告"), "内审资料 · 张三");
wm.setGap(120);              // 平铺间距（px，>= 24；默认 100）
wm.setRotation(-30);         // 旋转角（度，±90；默认 -22——AntD 同款）
wm.setOpacity(0.12f);        // 透明度 0.02..0.30（默认 0.10）
wm.setText("工号 10086");    // 换水印文字（重绘）
```

纯容器组件，常规 `add` 进宿主面板即用（原位替换被包装内容的位置）。

## 视觉口径

- **文字色** = textPrimary 经透明度派生（双主题各取本主题——暗色主题下呈浅色水印）；
- **刻意低对比是水印的反溯源功能属性**——非内容文字，不适用 AA 对比度口径；内容层
  自身对比度由宿主组件既有 token 保证，水印叠加后内容仍可读由自检双图差分烟雾验证；
- **平铺网格**：两方向同距（`setGap`），旋转后足迹外扩负边距起铺（角落无空洞）；
- 首选尺寸透传内容层（水印是叠加层不占位）。

## Watermark 方法

| 方法 | 说明 |
|---|---|
| `AstWatermark(JComponent, String)` | 构造：内容 + 水印文字（null/空白 IAE） |
| `setText(String)` / `getText()` | 换水印文字（重绘）；null/空白 IAE |
| `setGap(int)` / `getGap()` | 平铺间距（>= 24，默认 100）；越界 IAE |
| `setRotation(double)` / `getRotation()` | 旋转角 ±90（默认 -22°）；越界 IAE |
| `setOpacity(float)` / `getOpacity()` | 透明度 0.02..0.30（默认 0.10）；越界 IAE |
| `setTile(Image)` / `setTile(Icon)` | 切图片水印（平铺 Logo / 工章；与文字互斥，`null` 切回文字；未加载（宽高 ≤ 0）或 > 512px IAE；步进 = 图尺寸 + gap，透明度 / 旋转沿用） |
| `getTileImage()` / `getTileIcon()` | 当前图片 / 图标水印（非该模式为 null） |
| `getContent()` | 被包装内容 |

## V1 边界

- 图片水印（Logo / 工章平铺）已于批六十三清偿（原「图片 / Logo 不做」的申报兑现）；
- 图片单图平铺不做多图混排 / 九宫格变体；
- **全窗口水印** = 包最外层内容即可（无独立 RootPane 覆盖模式）；
- **无防删除校验**（水印是 UI 层威慑，截图溯源归业务）；
- 拖影 / 动效水印不做。

自检：`java -ea -cp out org.swelement.ui.AstWatermark`
