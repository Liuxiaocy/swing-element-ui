# ColorPicker 颜色选择器

点击触发框弹出「SV 色域 + hue 色相条 + hex 输入 + 预设色板」面板；拖动实时联动，表单契约
返回 `#RRGGBB`。

```java
import org.swelement.ui.AstColorPicker;
import java.awt.Color;

AstColorPicker cp = new AstColorPicker(new Color(0x40, 0x9E, 0xFF));
cp.setColorListener(new java.util.function.Consumer<Color>() {
    public void accept(Color c) { System.out.println("picked: " + AstColorPicker.hex(c)); }
});
cp.setPresets(new Color(0xFF0000), new Color(0x00FF00));   // 覆写预设
new javax.swing.JPanel().add(cp);
```

## 交互

- **SV 色域**：横向 hue→white、纵向 transparent→black 两段渐变；拖动更新饱和度/亮度。
- **hue 色相条**：彩虹渐变；拖动更新色相。
- **hex 输入**：`#RRGGBB` 或 `RRGGBB`；回车提交（非法输入静默恢复）。
- **预设色板**：默认 Element 十色；`setPresets(Color...)` 覆写（null 恢复默认）。
- **表单**：`getFormValue` → `#RRGGBB`（未选返回空串）；`setFormValue` 兼容 `#`/无 `#`/空。

## 方法

| 方法 | 说明 |
|---|---|
| `AstColorPicker()` / `AstColorPicker(Color)` | 构造 |
| `setColor(Color)` / `getColor()` | 当前色（null = 未选） |
| `setColorListener(Consumer<Color>)` | 变更回调（null 清除） |
| `setPresets(Color...)` | 覆写预设（null 恢复默认） |
| `setSize(int)` / `setSize(SizeTier)` | 触发框档位（IAE 越界） |
| `showColorPicker()` / `hideColorPicker()` / `isOpen()` | 开合（EDT） |
| `getFormValue()` / `setFormValue(String)` | 表单契约 |

自检：`java -ea -cp out org.swelement.ui.AstColorPicker`
