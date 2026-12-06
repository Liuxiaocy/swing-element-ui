# Progress 进度条

用于展示操作进度，告知用户当前状态和预期。

## 基本用法

线性进度条。

![基本用法](../screenshots/progress-default.png)

```java
import org.swelement.ui.AstProgress;

// 创建进度条
AstProgress progress = new AstProgress(50);

// 动态更新进度
progress.setValue(75);
```

## 显示文字

进度条右侧显示百分比文字。

![显示文字](../screenshots/progress-text.png)

```java
import org.swelement.ui.AstProgress;

// 创建显示文字的进度条
AstProgress progressWithText = new AstProgress(60);
progressWithText.setShowText(true);
```

## Progress 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| initialValue | 初始进度值 | int | 0-100 | 0 |
| showText | 是否显示文字 | boolean | — | true |

## Progress 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getValue | 获取当前进度 | — | int |
| setValue | 设置当前进度 | int v | void |
| setShowText | 设置是否显示文字 | boolean b | void |
| addChangeListener | 添加进度变化监听器 | ChangeListener l | void |

## 显式覆盖：色彩 / 描边 / 文案（W15-T4）

四口显式覆盖（默认不调用时主题派生**零变化**）：`setColor(Color)` 单色覆盖、
`setColorStops(Map<Float,Color>)` 渐变色标（优先级 **stops > color > 主题派生**——渐变最
具体故最优先）、`setStrokeWidth(int)` 描边宽（默认 6 == 既有写死值）、`setFormat(IntFunction<String>)`
文案槽（全责，null 回落内建「66%」口径）。显式覆盖**跨主题切换持续优先**（不接管不回落），
逐级 null 清除回落；单色标/越界偏移/null 色抛 IAE；用户自选色可读性由调用方负责。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setColor / getColor | 单色覆盖（null 回落派生；跨主题持续优先） | Color | void / Color |
| setColorStops / getColorStops | 渐变色标（0.0-1.0 偏移；优先级最高） | Map&lt;Float,Color&gt; | void / 只读视图 |
| setStatus / getStatus | 语义状态色（SUCCESS/WARNING/EXCEPTION；stops &gt; color &gt; status &gt; 派生；null 清除） | Status | void / Status |
| setStrokeWidth / getStrokeWidth | 描边宽（默认 6；0 抛 IAE） | int | void / int |
| setFormat / getFormat | 文案槽（全责；null 回落内建） | IntFunction&lt;String&gt; | void / IntFunction |

```java
import org.swelement.ui.AstProgress;
import java.awt.Color;
import java.util.TreeMap;

AstProgress bar = new AstProgress(66);
bar.setShowText(true);
bar.setStrokeWidth(12);                       // 描边加粗（默认 6）
bar.setFormat(v -> "DEV-" + v);               // 文案全责（null 回落内建）
bar.setColor(new Color(0x9B59B6));            // 单色覆盖（跨主题持续优先）
TreeMap<Float, Color> stops = new TreeMap<Float, Color>();
stops.put(0.0f, new Color(0xF56C6C));
stops.put(1.0f, new Color(0x409EFF));
bar.setColorStops(stops);                     // 渐变优先级最高（stops > color > 派生）
bar.setColorStops(null);                      // 逐级 null 清除回落
bar.setColor(null);
bar.setFormat(null);
```

## 语义状态色（2026-12-06）

`setStatus(Status)` 设置语义状态：`SUCCESS` 成功绿 / `WARNING` 警告橙 / `EXCEPTION` 危险红
（语义 token 原色，跨主题自动跟随；与 `AstCircularProgress.Status` 同族——线性条补齐三态）。
优先级 **stops > color > status > 主题派生**——显式 setColor/setColorStops 优先于状态色；
`setStatus(null)` 清除回落主题派生。

```java
import org.swelement.ui.AstProgress;

AstProgress bar = new AstProgress(60);
bar.setStatus(AstProgress.Status.SUCCESS);   // 成功绿
bar.setColor(new Color(0x9254DE));           // 显式色优先于状态色
bar.setStatus(null);                         // 清除回落主题派生
```

## 颜色（2026-11-28 提亮裁定）

填充条 = **primary 原色**，轨道 = `getProgressTrack()`（light #EBEEF5 / dark #414243 浅灰底槽）；
fill-vs-track 契约 ≥2:1（「进度填充对轨道」豁免，guidelines §1.5）。极端自定义主题（原色对轨道
<2:1）自动派生兜底。`colorStops`/`barColor` 显式覆盖仍优先生效。
