# SplitButton 分体按钮

单一自绘组件分两个独立命中区：左主动作区（文字 + 回调）与右次级下拉区（▾ 弹出菜单），
两区 hover / pressed / disabled 状态与回调完全独立。

## 基本用法

```java
import org.swelement.ui.AstMenu;
import org.swelement.ui.AstSplitButton;

AstSplitButton sb = new AstSplitButton("保存");
sb.setAction(() -> System.out.println("保存"));   // 主动作区回调

AstMenu menu = new AstMenu();                      // 弹出菜单（竖向模式）
menu.setMode(AstMenu.Mode.VERTICAL);
menu.addMenuItem("另存为...", () -> System.out.println("另存为"));
sb.setMenuSupplier(() -> menu);                    // 次级区按下时弹出
```

## 交互

- 主动作区：点击（按下并释放）触发 `setAction` 与 `addActionListener` 注册的回调；
  键盘 Space / Enter 同径；
- 次级下拉区：按下弹出 `setMenuSupplier` 提供的菜单——返回 JPopupMenu 原生弹出，
  返回 AstMenu 等普通 JComponent 经 AnimatedPopup 弹出（阴影 + 缩放淡入）；
  菜单展开中再次按下收起；键盘 ↓ 打开/收起；
- 中间 1px 分隔线，整体圆角 4px（S-6 控件档），三档尺寸高 {40, 32, 28}（默认 32，
  与 AstButton 对齐）。

## 尺寸档位

```java
import org.swelement.ui.AstSplitButton;

AstSplitButton sb = new AstSplitButton("导出");
sb.setSize(AstSplitButton.SIZE_LARGE);    // 高 40
sb.setSize(AstSplitButton.SIZE_DEFAULT);  // 高 32（默认档）
sb.setSize(AstSplitButton.SIZE_SMALL);    // 高 28
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstSplitButton(text)` | 构造 |
| `setText(s)` / `getText()` | 主区文字 |
| `setAction(Runnable)` | 主动作回调 |
| `addActionListener(l)` / `removeActionListener(l)` | 主动作监听（java.awt.event.ActionListener） |
| `setMenuSupplier(Supplier<? extends JComponent>)` | 次级区菜单供给器（null = 无弹出内容） |
| `isMenuOpen()` | 次级菜单是否展开 |
| `doClick()` | 程序触发主区动作 |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位 |
| `getSizeTier()` | 查询当前尺寸档位 |

自检：`java -ea -cp out org.swelement.ui.AstSplitButton`
