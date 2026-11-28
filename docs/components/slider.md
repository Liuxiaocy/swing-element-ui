# Slider 滑块

通过拖动选择一个数值范围。

## 基本用法

基础的滑块用法。

![基本用法](../screenshots/slider-default.png)

```java
import org.swelement.ui.AstSlider;

// 创建滑块（最小值0，最大值100，初始值50）
AstSlider slider = new AstSlider(0, 100, 50);
```

## 禁用状态

禁用状态的滑块。

![禁用状态](../screenshots/slider-disabled.png)

```java
import org.swelement.ui.AstSlider;

// 禁用滑块
AstSlider disabledSlider = new AstSlider(0, 100, 50);
disabledSlider.setEnabled(false);
```

## 拖动与动画

圆点位置的动画只在「值被程序改动」时播放，用户直接操作时严格跟手：

| 操作 | 圆点行为 |
|------|----------|
| 鼠标按下 / 拖动（用户主动改值） | **立即落位、不播放动画** —— 值已由用户确定，再补一段动画会表现为"先跳回旧位置再滑过去" |
| 程序调用 `setValue(int)` / 自动演示 | 从当前位置**平滑过渡**到新位置（200ms easeOut） |

## 运行时值域与步进单元（W13-T2，推翻 W11「构造定格」）

值域端点不再构造定格：`setMin(double)` / `setMax(double)` 运行时改界——经既有 `setValue(int)` 通道重钳当前值（界内同值短路不误触监听器）、圆点经 paint 既有目标分支重定位到新区间（末尾无条件 repaint 驱动重绘）。新下限 > 当前上限（或新上限 < 当前下限）抛 `IllegalArgumentException`（消息 `min > max`，W12-T1 InputNumber 先例口径；状态在抛出前不被改动）；min == max 合法。非整数入参按 `Math.round` 就近取整落入既有 int 值域（`getMin()`/`getMax()` 仍为 int 读口）。

`setStep(double)` 设置键盘/滚轮步进单元（默认 1——step==1 时键盘与滚轮行为与旧版逐位一致）：键盘 ←/→ 每键 ±1·step、↑/↓ 与 PgUp/PgDn 每键 ±10·step（×10 粗调档保留）、滚轮每档 ±step（聚焦时响应）；Home/End 仍直达 min/max。step <= 0 抛 IAE（W12-T1 InputNumber `setStep` 先例口径）；非整数步进经每键 `Math.round` 落整生效。

`getValueIsAdjusting()` 是否处于用户拖拽调整中（Swing `JSlider#getValueIsAdjusting` 同名惯例）：**仅鼠标拖拽路径置位**——按下置位、拖动保持、释放复位；程序改值 `setValue(int)`、键盘步进与滚轮调值均不置位（口径 javadoc 写死）。

```java
import org.swelement.ui.AstSlider;

AstSlider slider = new AstSlider(0, 100, 90);
slider.setStep(5);        // 步进单元（默认 1；<=0 抛 IAE）：键盘 ←/→ ±5、↑ ±50、滚轮每档 ±5
double step = slider.getStep();   // 5.0
slider.setMin(20);        // 运行时改下界（推翻 W11「构造定格」；> 当前上限抛 IAE）——90 仍界内不动
slider.setMax(80);        // 上界收紧：旧值 90 经 setValue 通道重钳为 80，圆点重定位
int min = slider.getMin();        // 20（int 读口；getMax() = 80）
boolean adjusting = slider.getValueIsAdjusting();   // 仅鼠标拖拽中为 true
```

## Slider 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| min | 最小值（W13-T2 起可经 setMin 运行时调整——推翻构造定格） | int | — | — |
| max | 最大值（W13-T2 起可经 setMax 运行时调整——推翻构造定格） | int | — | — |
| value | 初始值 | int | — | — |
| step | 键盘/滚轮步进单元（W13-T2） | double | &gt; 0 | 1 |

## Slider 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getValue | 获取当前值 | — | int |
| getMin / getMax | 取值域端点读回（W11 int 读口；W13-T2 起可经 setMin/setMax 运行时调整——推翻「构造定格」口径） | — | int |
| setValue | 设置当前值 | int v | void |
| addChangeListener | 添加值变化监听器 | ChangeListener l | void |
| setMin | 设置下限（W13-T2 推翻「构造定格」：经 setValue 通道重钳+圆点重定位；&gt; 当前上限抛 IAE；非整数 round 落整） | double m | void |
| setMax | 设置上限（语义同 setMin；&lt; 当前下限抛 IAE） | double x | void |
| setStep / getStep | 键盘/滚轮步进单元（W13-T2：←/→ ±step、↑ ±10·step、滚轮每档 ±step；默认 1；&lt;= 0 抛 IAE） | double s / — | void / double |
| getValueIsAdjusting | 用户拖拽调整中（W13-T2：仅鼠标拖拽路径置位，程序/键盘/滚轮不置位） | — | boolean |


## 高级交互（2026-10-23）

- **方向键盘**：←/→ ±1·step、↑/↓ 与 PgUp/PgDn ±10·step（↑=增；W13-T2 起 step 为 `setStep` 步进单元，默认 1）、Home/End 到最小/最大值；越界钳制不环绕。
- **滚轮**：聚焦时每档 ±step（W13-T2 起随 `setStep` 联动——step 默认 1 时与旧版 ±1 逐位一致；`setWheelEnabled(false)` 关闭；未聚焦不响应）。

## 颜色（2026-11-28 提亮裁定）

已选轨道 = **primary 原色**，未选轨道 = `getProgressTrack()`（light #EBEEF5 / dark #414243）；
fill-vs-track 契约 ≥2:1（「进度填充对轨道」豁免，guidelines §1.5）。滑块白点/描边派生不变。
