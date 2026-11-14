# Backtop 回顶按钮

绑定滚动容器，纵向滚动超过阈值时浮现的圆形回顶钮（W1-3，AntD BackTop 对齐）。视觉与
交互基座复用 [AstFloatButton](floatbutton.md)（40px 圆底 + hover 放大 + 语义名）；本件
新增滚动状态机与平滑回顶动画。

```java
import org.swelement.ui.AstBacktop;
import javax.swing.JScrollPane;

JScrollPane sp = new JScrollPane(new javax.swing.JPanel());   // 任意长内容容器
AstBacktop top = new AstBacktop();          // 默认 CARET_UP + i18n「回到顶部」tooltip
top.setVisibilityHeight(400);               // 浮现阈值（默认 400，Element 同款）
top.bind(sp);                               // 挂竖向滚动监听（滚过阈值浮现、回顶隐藏）
new javax.swing.JLayeredPane().add(top, Integer.valueOf(100)); // 角位定位由宿主承担（FloatButton 同款哲学）
```

## 行为语义

- **可见性**：绑定容器纵向滚动值 **> 阈值** → 显示；≤ 阈值（含回顶动画途中路过阈值）→ 隐藏；
  bind 前恒隐藏。
- **点击回顶**：默认平滑——一次性 `Animator`（`animSlow` ~300ms + easeOut）逐帧插值滚动条值，
  完成自释放（`isScrollAnimating()` 停点查询；一次性动画不构成空闲负担，perf-idle 口径）；
  `setSmoothScrollEnabled(false)` 直跳。未 bind 点击 no-op。
- **生命周期**：`bind` 幂等（先解旧，AstAnchor 同款）；`unbind` 幂等，解绑后不再随滚动变化。
- 所有方法 EDT。

## 键盘操作（W11）

浮现后聚焦，**Space / Enter 激活回顶**——经 `doClick` 派发，与鼠标点击同一通道（此前键盘
按下无响应系审计缺陷，W11-T2 修复）；平滑/直跳随 `setSmoothScrollEnabled` 开关。

## Backtop 方法

| 方法 | 说明 |
|---|---|
| `AstBacktop()` / `AstBacktop(AstIcon.Type, String)` | 构造（默认 CARET_UP + i18n tooltip / 自定） |
| `bind(JScrollPane)` / `unbind()` / `getBoundScrollPane()` | 绑定生命周期（bind null IAE，双幂等） |
| `setVisibilityHeight(int)` / `getVisibilityHeight()` | 浮现阈值（默认 400；<0 IAE） |
| `setSmoothScrollEnabled(boolean)` / `isSmoothScrollEnabled()` | 平滑回顶开关（默认开） |
| `isScrollAnimating()` | 回顶动画进行中（停点查询） |
| `addActionListener(l)` / `removeActionListener(l)` | 继承自 AstFloatButton（点击分发；内部回顶动作同样走此通道，幂等去重） |
| `backToTop()` | 程序化回顶公开口（W11-T2 转 public）：等效点击回顶；未 bind no-op；平滑/直跳随开关 |

## V1 边界

- 角位与边距不配置（宿主 JLayeredPane 定位承担——demo 有 componentResized 联动实例）；
- 监听器生命周期沿用显式 `unbind` 口径（与 AstAnchor 一致；dispose 统一收口见决策日志 A1）。

自检：`java -ea -cp out org.swelement.ui.AstBacktop`
（spec：`docs/superpowers/specs/2026-10-26-w1-batch-design.md` §B）
