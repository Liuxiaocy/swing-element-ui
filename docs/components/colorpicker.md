# ColorPicker 颜色选择器

点击触发框弹出「SV 色域 + hue 色相条 + hex 输入 + 预设色板」面板；拖动实时联动，表单契约
返回 `#RRGGBB`。

```java
import org.swelement.ui.AstColorPicker;
import java.awt.Color;
import java.util.function.Consumer;

AstColorPicker cp = new AstColorPicker(new Color(0x40, 0x9E, 0xFF));
Consumer<Color> onColor = c -> System.out.println("picked: " + AstColorPicker.hex(c));   // 强引用持有（弱引用多播）
cp.addColorListener(onColor);
cp.setPresets(new Color(0xFF0000), new Color(0x00FF00));   // 覆写预设
new javax.swing.JPanel().add(cp);
```

## 交互

- **SV 色域**：横向 hue→white、纵向 transparent→black 两段渐变；拖动更新饱和度/亮度。
- **hue 色相条**：彩虹渐变；拖动更新色相。
- **hex 输入**：`#RRGGBB` 或 `RRGGBB`；回车提交（非法输入静默恢复）。
- **预设色板**：默认 Element 十色；`setPresets(Color...)` 覆写（null 恢复默认）。
- **表单**：`getFormValue` → `#RRGGBB`（未选返回空串）；`setFormValue` 兼容 `#`/无 `#`/空。

## 禁用态（setEnabled · A2 · 2026-11-08）

`setEnabled(false)` 真正生效，四路语义：

- **触发框点击被拦**：禁用级联到内层触发框；触发框的点击门改查外层 `isEnabled()`——A2 前查的是触发框
  自身的 enabled，外层禁用不级联时这道门恒开，禁用后照样弹出（缺陷修复）；
- **程序开合被拦**：`showColorPicker()` 禁用时直接返回（本组件无 toggle；`hideColorPicker()` 不拦）；
- **禁用即收起**：禁用瞬间面板开着 → 立即收起；
- **值设置照常**：`setColor` / `setFormValue` 不受禁用约束——表单只读回填场景。

禁用态外观：触发框底改 `fillBase`、边框改 `borderLight`、hex 文字改 `textRegular`，光标不再显示手型；色块保留所选颜色（色块是内容而非控件外框，不随禁用变色）。零新增配色，禁用文字对 `fillBase` 满足 AA。

```java
import org.swelement.ui.AstColorPicker;

AstColorPicker locked = new AstColorPicker();
locked.setEnabled(false);               // 点击触发框 / showColorPicker 均不弹出
locked.setFormValue("#67C23A");         // 值设置不受禁用约束（只读回填）
boolean open = locked.isOpen();         // false
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstColorPicker()` / `AstColorPicker(Color)` | 构造 |
| `setColor(Color)` / `getColor()` | 当前色（null = 未选） |
| `addColorListener(Consumer<Color>)` / `removeColorListener(Consumer<Color>)` | 注册 / 注销颜色变更监听（A5 弱引用多播，注册序触发；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） |
| `setColorListener(Consumer<Color>)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；null 清除语义由 removeColorListener 承接）——改用 addColorListener / removeColorListener |
| `setPresets(Color...)` | 覆写预设（null 恢复默认） |
| `setSize(int)` / `setSize(SizeTier)` | 触发框档位（IAE 越界） |
| `showColorPicker()` / `hideColorPicker()` / `isOpen()` | 开合（EDT；A2：禁用时 showColorPicker 无操作） |
| `getFormValue()` / `setFormValue(String)` | 表单契约 |
| `setEnabled(boolean)` | 启用 / 禁用（A2）：级联触发框；禁用时点击与 showColorPicker 不弹出，开着的面板立即收起；setColor / setFormValue 不受影响 |

自检：`java -ea -cp out org.swelement.ui.AstColorPicker`
