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

## Slider 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| min | 最小值 | int | — | — |
| max | 最大值 | int | — | — |
| value | 初始值 | int | — | — |

## Slider 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getValue | 获取当前值 | — | int |
| getMin / getMax | 取值域端点读回（W11：构造入参口径） | — | int |
| setValue | 设置当前值 | int v | void |
| addChangeListener | 添加值变化监听器 | ChangeListener l | void |


## 高级交互（2026-10-23）

- **方向键盘**：←/→ ±1、↑/↓ 与 PgUp/PgDn ±10（↑=增）、Home/End 到最小/最大值；越界钳制不环绕。
- **滚轮**：聚焦时上滚+1/下滚-1（`setWheelEnabled(false)` 关闭；未聚焦不响应）。
