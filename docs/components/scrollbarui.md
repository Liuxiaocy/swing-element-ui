# ScrollBarUI 主题化滚动条

JScrollPane 的主题化滚动条 UI 委托（B4 反馈修复 · 2026-11-02，源自 swing-project-hub 实战反馈 UP4 配方框架化）。深色主题下系统滚动条刺眼（浅灰白条）的根治方案——消费方不再需要自写约 60 行 `BasicScrollBarUI` 子类。

- 颜色全部走主题 token（thumb = borderBase 对轨道派生墨 ≥ 3.0:1（WCAG 1.4.11 把手）、track = fillBase），明暗主题热切自适应
- 滚动条变细（8px）、圆角 thumb、隐藏上下箭头按钮（零尺寸）
- 单位滚动步进 16px（比系统默认更跟手）

## 基本用法

```java
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.swelement.ui.AstScrollBarUI;

JPanel content = new JPanel();            // 任意内容
JScrollPane scroll = new JScrollPane(content);
AstScrollBarUI.install(scroll);   // 一行安装：垂直 + 水平滑条都替换
```

`install` 幂等（重复调用无副作用），`install(null)` 抛 `IllegalArgumentException`。

## 何时需要

Ast 自绘组件内部的滚动（AstTable、AstSelect 下拉等）不经过 JScrollPane，无需本组件；当你把**原生 JScrollPane**（包着任意内容）放进深色界面时使用。透明容器 + 默认白底视口的「白条」问题另见 [实战 Cookbook §14.3](../tutorial/14-cookbook.md)。

## 主题联动

不需要手工刷新——绘制时实时读取 `ThemeManager.getCurrent()`，`ThemeManager.setCurrent()` 热切后下一次重绘即生效。

## 全局安装（W15-T5）

`installGlobally()` 置 UIManager `ScrollBarUI` 键全局替换——**只对之后新建的
JScrollBar/JScrollPane 生效（既有实例不追溯）**；`restore()` 现场回退（首装记录原值，
幂等重入不覆盖首次现场；未安装态 no-op；原值为缺省走 remove 而非 put null）；
`createUI(JComponent)` 公开工厂（UIManager 反射入口，每次调用新实例）；单实例
`install(JScrollPane)` 原样保留。

```java
import org.swelement.ui.AstScrollBarUI;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

AstScrollBarUI.installGlobally();            // 全局替换（仅新建实例生效）
JPanel content = new JPanel();
JScrollPane pane = new JScrollPane(content); // 本体的滚动条 UI = AstScrollBarUI（细条圆角）
javax.swing.plaf.ComponentUI ui = AstScrollBarUI.createUI(pane);   // 公开工厂：每次新实例
AstScrollBarUI.restore();                    // 现场回退（未安装态 no-op）
