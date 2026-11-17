# Container 布局容器

标准页面骨架容器：页头、侧边栏、主内容区、页脚四区自动布局，主内容区填充剩余空间。

## 基本用法

HORIZONTAL 方向（侧边栏在左），四个区域各设置一个组件即可完成页面骨架。

```java
import org.swelement.ui.AstContainer;
import javax.swing.JLabel;
import javax.swing.JPanel;

AstContainer container = new AstContainer(AstContainer.HORIZONTAL);
container.setHeader(new JLabel("页头"));   // 高度默认 64
container.setAside(new JPanel());          // 宽度默认 220（左侧）
container.setMain(new JPanel());           // 自动填充剩余空间
container.setFooter(new JLabel("页脚"));   // 高度默认 48
```

各区域 setter 自动设置边框、背景色与尺寸（null 入参抛 IllegalArgumentException）；主内容区四边统一 16px 内边距。

## 垂直布局

VERTICAL 方向下侧边栏横置于页头下方（高 40px），主内容区仍在剩余空间居中填充。

```java
import org.swelement.ui.AstContainer;
import javax.swing.JPanel;

AstContainer container = new AstContainer(AstContainer.VERTICAL);
container.setHeader(new JPanel());
container.setAside(new JPanel());   // 位于页头下方，高 40
container.setMain(new JPanel());
container.setFooter(new JPanel());
int direction = container.getDirection();   // 查询布局方向
```

## 区域尺寸

页头高度、侧边栏宽度、页脚高度均可调，且各有下限保护（低于下限抛 IllegalArgumentException）。

```java
import org.swelement.ui.AstContainer;
import javax.swing.JPanel;

AstContainer container = new AstContainer(AstContainer.HORIZONTAL);
container.setHeader(new JPanel());
container.setAside(new JPanel());
container.setFooter(new JPanel());

container.setHeaderHeight(80);   // 默认 64，下限 MIN_HEADER_H=40
container.setAsideWidth(300);    // 默认 220，下限 MIN_ASIDE_W=160（水平模式生效）
container.setFooterHeight(56);   // 默认 48，下限 MIN_FOOTER_H=32
```

已设置区域时尺寸立即生效并触发重布局；侧边栏宽度仅在 HORIZONTAL 模式下生效。

## Container 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| direction | 布局方向（构造入参） | int | HORIZONTAL、VERTICAL | 必填 |
| headerHeight | 页头高度（px） | int | ≥ 40（MIN_HEADER_H） | 64（HEADER_H） |
| asideWidth | 侧边栏宽度（px，水平模式） | int | ≥ 160（MIN_ASIDE_W） | 220（ASIDE_W） |
| footerHeight | 页脚高度（px） | int | ≥ 32（MIN_FOOTER_H） | 48（FOOTER_H） |

## Container 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstContainer | 构造布局容器 | int direction | — |
| setHeader | 设置页头（自动加底边框、背景与高度） | JComponent h | void |
| setAside | 设置侧边栏（水平=左侧定宽；垂直=页头下方高 40） | JComponent a | void |
| setMain | 设置主内容区（四边统一 16px 内边距） | JComponent m | void |
| setFooter | 设置页脚（自动加顶边框、背景与高度） | JComponent f | void |
| setHeaderHeight | 调整页头高度（低于下限抛 IAE） | int h | void |
| setAsideWidth | 调整侧边栏宽度（低于下限抛 IAE） | int w | void |
| setFooterHeight | 调整页脚高度（低于下限抛 IAE） | int h | void |
| getDirection | 查询布局方向 | — | int（HORIZONTAL 或 VERTICAL） |

## 侧栏折叠（W15-T3）

`setAsideCollapsed(boolean)` / `isAsideCollapsed()`：折叠时侧栏槽隐藏、主区吸收其宽
（ASIDE_W）；恢复复位侧栏宽。先折叠后挂 aside（状态先于组件落位）同样保持隐藏。

```java
import org.swelement.ui.AstContainer;
import javax.swing.JLabel;

AstContainer container = new AstContainer(AstContainer.Direction.HORIZONTAL);
JLabel headerLabel = new JLabel("页头");
JLabel asideLabel = new JLabel("侧栏");
JLabel mainLabel = new JLabel("主区");
JLabel footerLabel = new JLabel("页脚");
container.setHeader(headerLabel);
container.setAside(asideLabel);
container.setMain(mainLabel);
container.setFooter(footerLabel);

container.setAsideCollapsed(true);          // 折叠：侧栏槽隐藏、主区吸收其宽
boolean folded = container.isAsideCollapsed();   // -> true
container.setAsideCollapsed(false);         // 展开：侧栏宽复位
