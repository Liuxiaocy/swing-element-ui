# RichTooltip 富文本提示

标题 + 分隔线 + 多段描述的自绘提示面板：手动 `show` 立即显示，或配合
[RichTooltipManager](richtooltipmanager.md) 做悬停跟踪（hover 500ms 弹出、离开消失）。

## 基本用法

```java
import org.swelement.ui.AstButton;
import org.swelement.ui.AstRichTooltip;

AstButton btn = new AstButton("保存");

// 手动弹出（立即显示；描述可含 \n 表示多段，空行自动去除）
AstRichTooltip.show(btn, "保存文档", "将所有未保存的更改写入磁盘。\n快捷键：Ctrl+S");

// 关闭当前弹层（全局单例，同一时刻至多一个）
AstRichTooltip.hide();
```

## 内容模型

- 标题加粗（主要文字色）、分隔线内缩 4px、描述段落间 8px 间距——间距全走主题 token；
- 弹层挂在 AnimatedPopup 体系上（show / hide 淡入淡出），与 AstTooltip 共用全局单例弹层
  模式，避免每次 hover 创建重量级窗口；
- 悬停跟踪用法见 [richtooltipmanager.md](richtooltipmanager.md)。

## 方法

| 方法 | 说明 |
|---|---|
| `AstRichTooltip(title, description)` | 构造内容（title/description 为 null 抛 IAE） |
| `getTitle()` | 标题文本 |
| `getParagraphs()` | 描述段落数组（返回克隆） |
| `show(invoker, title, description)` | 静态立即显示在 invoker 附近 |
| `hide()` | 静态关闭当前弹层 |

自检：`java -ea -cp out org.swelement.ui.AstRichTooltip`
