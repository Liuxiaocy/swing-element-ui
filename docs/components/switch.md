# Switch 开关

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

表示两种相互对立的状态间的切换。

## 基本用法

基础的开关用法。

![基本用法](../screenshots/switch-default.png)

```java
import org.swelement.ui.AstSwitch;

// 创建开关
AstSwitch switch1 = new AstSwitch();
```

## 禁用状态

禁用状态的开关。

![禁用状态](../screenshots/switch-disabled.png)

```java
import org.swelement.ui.AstSwitch;

// 禁用开关
AstSwitch disabledSwitch = new AstSwitch();
disabledSwitch.setEnabled(false);
```

## Switch 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| — | — | — | — | — |

## Switch 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| isSelected | 获取开关状态 | — | boolean |
| setSelected | 设置开关状态 | boolean b | void |
| addChangeListener | 注册变更监听（B6 反馈补）——任何值变化（交互/拖动或程序 set）回调新值；弱引用（匿名 lambda 请保持外部引用）；EDT 约定同 Swing | Consumer<Boolean> l | void |
| removeChangeListener | 注销变更监听 | Consumer<Boolean> l | void |

```java
import org.swelement.ui.AstSwitch;
import java.util.function.Consumer;

AstSwitch sw = new AstSwitch();
Consumer<Boolean> onChange = v -> System.out.println("开关: " + v);   // 持有引用（弱引用防泄漏）
sw.addChangeListener(onChange);
sw.setSelected(true);   // 回调 v=true（含滑块拖动路径）
```
