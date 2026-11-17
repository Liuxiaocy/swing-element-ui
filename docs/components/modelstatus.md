# ModelStatus 模型推理状态指示器

LLM 调用生命周期的单行自绘小件（AI 组件族 4/4）：左 10px 状态区 + 右 i18n 文案，五状态全覆盖——IDLE（灰点）/ THINKING（三点弹跳）/ STREAMING（primary 实心点 + 实时统计行）/ DONE（success ✓ + 思考时长摘要）/ ERROR（danger ✗ + 重试提示）。高度随 Density 控件档联动（紧凑 24 / 默认 28 / 宽松 32）。

## 基本用法

`setState(State)` 驱动状态机（任意线程可调，内部自动落 EDT）；`getState()` 读回当前状态；`setState(null)` 抛 IllegalArgumentException。

```java
import org.swelement.ui.AstModelStatus;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstModelStatus status = new AstModelStatus();
content.add(status);

status.setState(AstModelStatus.State.THINKING);   // 思考中（三点弹跳）
status.setState(AstModelStatus.State.STREAMING);  // 生成中（实心点 + 实时统计行）
status.updateTokens(128);                         // token 累计数实时刷新
status.setState(AstModelStatus.State.DONE);       // 定格终值 + 「思考 X.Xs」摘要
```

## 统计行与终值定格

STREAMING 行右侧显示 `N tok · X.X tok/s · MM:SS`——计时自进入 STREAMING 起（System.nanoTime 差，500ms 周期重绘），速率为 token 数 / 流逝秒。进入 DONE 时定格统计终值并前缀 THINKING 阶段累计的思考时长摘要；DONE 后再 `updateTokens` 不改计数（终值已冻结）。进入 STREAMING 前 200ms 为预热段（只显状态标签，避免零点附近的失真速率）。

```java
import org.swelement.ui.AstModelStatus;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstModelStatus status = new AstModelStatus();
content.add(status);

status.setState(AstModelStatus.State.THINKING);
// ...模型首 token 延迟期间（约数百毫秒），状态区三点弹跳...
status.setState(AstModelStatus.State.STREAMING);
status.updateTokens(50);    // 分片到达即同步累计数（任意线程可调）
status.updateTokens(210);
status.setState(AstModelStatus.State.DONE);
status.updateTokens(999);   // no-op：终值已定格，getTokenCount() 仍为 210

status.setState(AstModelStatus.State.ERROR);  // 出错：danger ✗ + 重试提示文案
```

## ModelStatus 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setState | 切换推理状态（null 抛 IAE；同态重设幂等 no-op；任意线程可调）。THINKING 起算思考时长、STREAMING 起算计时并清零计数、DONE 定格统计终值、IDLE 全复位 | State | — |
| getState | 当前状态（线程安全读） | — | State |
| updateTokens | 同步 token 累计数（仅 STREAMING 态生效；DONE/其他态 no-op；负数按 0；任意线程可调） | int | — |
| getTokenCount | 当前 token 累计数（线程安全读；DONE 后为定格终值） | — | int |

## 设计说明

- 状态枚举：`State { IDLE, THINKING, STREAMING, DONE, ERROR }`——单轮生命周期 IDLE→THINKING→STREAMING→DONE/ERROR；DONE/ERROR 后重新 setState(STREAMING) 即开始新一轮（计数与计时清零）。
- 高度：`getControlHeight(SizeTier.SMALL)`——紧凑 24 / 默认 28 / 宽松 32（Density 档位唯一来源），与单行件同口径；宽度 = 状态区 10px + spaceSm + 当前行文案宽 + spaceSm 尾垫。
- 动画：THINKING 三点由 Animator 单通道 0..1 循环驱动（1200ms 周期，相位 0/1/3、2/3 错开，竖直正弦偏移）；`Animator.isAnimationsEnabled()==false` 时取中位静态代表帧，但 STREAMING 计时照走（计时不属动画）。
- 对比度：IDLE/THINKING/STREAMING 文案 textRegular@fillBlank；DONE 文案用 AA 深化 success（纯 success 对白底仅 2.16:1，经 ensureContrastMemo 推进到 ≥4.5:1，派生口径同 Theme.getDangerText()）；ERROR 文案用 dangerText。左区点/勾/叉为伴随文字的装饰性图形（状态语义由 AA 达标文字承载）。
- 生命周期：removeNotify 停弹跳通道与计时器；addNotify 按当前状态恢复（计时基于绝对时刻，恢复即续走）；dispose 终态门——dispose 后重挂/复调不得复活通道（B1 教训）。
- i18n：`model.status.idle/thinking/streaming/done/error/thought/stats` 七键（基础包 zh + en + zh_CN + AstMessages.DEFAULTS 四源同步），语言切换经基类默认钩自动重绘。

## CANCELLED 与自定义错误文案（W15-T4）

`State.CANCELLED` 枚举值（用户中止——textPlaceholder 中性短横 + i18n「已取消」文案，非
THINKING/STREAMING 即停弹跳/计时通道）；`setState(State, String)` 两参重载（语义 =
`setState(s)` + `setErrorMessage(msg)` 按序——同态窄口 no-op 时文案仍更新）；`setErrorMessage(String)`
自定义错误文案（仅 ERROR 态渲染；null 清除回落 i18n 默认；存续规则：非 IDLE 迁移只存储
不渲染——重试轮复用，IDLE 全复位为唯一清除点）。字段 volatile 任意线程可调。

```java
import org.swelement.ui.AstModelStatus;

AstModelStatus status = new AstModelStatus();
status.setState(AstModelStatus.State.ERROR, "网络超时：请检查代理后重试");   // 自定义文案
String msg = status.getErrorMessage();      // -> 自定义文案
status.setErrorMessage(null);               // 清除：ERROR 态回落 i18n 默认文案
status.setState(AstModelStatus.State.CANCELLED);   // 用户中止态（中性短横）
