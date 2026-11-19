# 第 10 章：🔧 扩展指南——如何造新组件

> ⏱ 30 分钟 · 面向贡献者 / 二次开发者

## 这章你将学到

- 从零造一个完整的 Ast 组件
- 四覆盖纪律（selfCheck / 文档 / README / Demo）

---

## 10.1 组件骨架

```java
// 文件位于 src/org/swelement/ui/ 下（包声明从略）

import org.swelement.framework.AstInteractiveComponent;
import org.swelement.core.ElementTheme;

public class AstMyComponent extends AstInteractiveComponent {

    public AstMyComponent() {
        setFocusable(true);
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        // 注册动画通道
        anim.register("hover", theme().getAnimBase(), org.swelement.core.Easing::easeOut);
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                anim.goTo("hover", 1f);
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                anim.goTo("hover", 0f);
            }
        });
    }

    @Override
    public java.awt.Dimension getPreferredSize() {
        return new java.awt.Dimension(120, theme().getControlHeight(SizeTier.DEFAULT));
    }

    @Override
    protected void paintComponent(java.awt.Graphics g) {
        java.awt.Graphics2D g2 = createGraphics(g);
        // 用 theme() token 绘制
        float hover = anim.getProgress("hover");
        g2.setColor(ElementTheme.lerp(
            theme().getFillBlank(), theme().getPrimary(), hover * 0.1f));
        g2.fillRoundRect(0, 0, getWidth()-1, getHeight()-1, 8, 8);
        g2.dispose();
    }

    @Override
    protected void selfCheck() {
        assert getPreferredSize().height == 32 : "默认档高 32";
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "MyComponent text");
        System.out.println("AstMyComponent self-check OK");
    }

    public static void main(String[] args) {
        new AstMyComponent().selfCheck();
    }
}
```

## 10.2 四覆盖纪律

每个新组件**必须**交付四件套：

| # | 交付物 | 位置 |
|---|---|---|
| 1 | `selfCheck()` + `main()` | 组件类内 |
| 2 | 文档页 `mycomponent.md` | `docs/components/` |
| 3 | README 行 | `README.md` 组件表 |
| 4 | Demo 页 | `ComponentShowcase` 注册 |

## 10.3 Token 纪律

```java
// ❌ 禁止
g2.setColor(new Color(0x409EFF));
int padding = 16;

// ✅ 必须
g2.setColor(theme().getPrimary());
int padding = theme().getSpaceMd();
```

## 10.4 注册到门禁

```batch
echo --- AstMyComponent self-check ---
"%JRUN%" -ea -cp out org.swelement.ui.AstMyComponent
```

加到 `build.bat` 和 `run-checks.bat`。

---

## 下一章

→ [第 11 章：🔧 维护指南](11-selfcheck.md)
