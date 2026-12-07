# Statistic 统计数值

label + 大数字 + 趋势角标（▲ success / ▼ danger）+ 可选迷你图的统计数值组件；
数值变更 400ms 滚动动画，数字格式默认 NumberFormat（Locale.CHINA）。

```java
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;

AstStatistic st = new AstStatistic("总销售额", 998123.45);
st.setDelta(12.3); // >0 ▲ success、<0 ▼ danger、0 无角标
st.attachSparkline(new AstSparkline(3, 5, 4, 8));
```

## Statistic 方法

| 方法 | 说明 |
|---|---|
| `AstStatistic(String label, double value)` | 构造 |
| `setValue(double)` / `getValue()` | 设置/获取数值（400ms 滚动动画） |
| `getDisplayed()` | 当前显示值（滚动插值后） |
| `setLabel(String)` / `getLabel()` | 标签文字 |
| `setDelta(double percent)` / `clearDelta()` | 趋势角标（>0 ▲、<0 ▼、0 无角标） |
| `setFormat(java.text.Format)` / `getFormat()` | 数字格式（默认 NumberFormat） |
| `attachSparkline(AstSparkline)` / `detachSparkline()` / `hasSparkline()` | 底部迷你图挂载 |

自检：`java -ea -cp out org.swelement.ui.AstStatistic`

## 倒计时（W15-T1）

`startCountdown(int seconds)` **整数秒起步**（startCountdown(5) → 数值 5）每秒递减一档
（javax.swing.Timer 驱动，经 setValue 通道滚动入格）；至 0 触发 `setOnFinish(Runnable)`
回调**恰一次**；`stopCountdown()` 中途停——冻结当前值、不触发回调；重复 start 停旧表按新
seconds 重起步；seconds=0 立即落 0 并触发，seconds<0 抛 IAE。finish 回调由组件强引用持有，
匿名 Runnable 可以直接传入。短命对象监听长命组件时，在销毁时调用 `setOnFinish(null)` 清除。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| startCountdown | 倒计时起步（秒起步递减；重复调用重起步） | int seconds | void |
| stopCountdown | 中途停止（冻结当前值不触发回调） | — | void |
| setOnFinish | 设单槽回调（至 0 恰一次；null 清除） | Runnable r | void |

```java
import org.swelement.ui.AstStatistic;

AstStatistic countdown = new AstStatistic("秒", 0);
final Runnable onFinish = new Runnable() {
    public void run() { System.out.println("倒计时结束"); }
};
countdown.setOnFinish(onFinish);
countdown.startCountdown(5);      // 数值 5 起步，每秒递减一档
double v = countdown.getValue();  // -> 5.0（秒起步）
countdown.stopCountdown();        // 中途停止：冻结当前值、不触发回调
