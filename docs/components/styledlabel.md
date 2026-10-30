# StyledLabel 富文本标签

对单行文本的任意区间应用前景色 / 背景色 / 粗体 / 下划线样式（WebLaF WebStyledLabel 风格），
按区间分段渲染；无样式区间使用主题默认色。

## 基本用法

```java
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstStyledLabel;

AstStyledLabel label = new AstStyledLabel("大小写敏感匹配");
label.addStyleRange(0, 3, AstStyledLabel.StyleRange.builder()
        .bold(true).build());                                  // 区间 [0,3) 加粗
label.addStyleRange(4, 5, AstStyledLabel.StyleRange.builder()
        .fg(ThemeManager.getCurrent().getLink())               // 链接文字走 getLink token
        .underline(true).build());                             // 区间 [4,9) 下划线
label.clearStyleRanges();                                      // 清除全部区间样式
```

## 区间规则

- start/length 越界时钳制到文本边界；start 为负、length 非正或 style 为 null 抛 IAE；
- 重叠区间按字符粒度后写胜出（后添加的样式覆盖先添加的）；
- `setText` 后已添加的样式区间保留，绘制时按新文本长度钳制；
- **单行组件，不做折行**：超出首选宽度的文本按 Swing 惯例向右溢出；
- 对比度约定：默认区间文字色取主题 token（对 fillBlank ≥ 4.5:1，自检断言）；
  调用方经 StyleRange 自选的 fg/bg 组合其可读性由调用方负责（组件不拦截任意颜色组合）。

## 方法

| 方法 | 说明 |
|---|---|
| `AstStyledLabel()` / `AstStyledLabel(text)` | 构造 |
| `setText(t)` / `getText()` | 文本读写（样式区间保留） |
| `addStyleRange(start, length, StyleRange)` | 区间样式（返回 this 链式） |
| `clearStyleRanges()` | 清除全部区间样式 |
| `getStyleRangeCount()` | 已添加的样式区间数 |
| `StyleRange.builder().fg(c).bg(c).bold().underline().build()` | 不可变样式对象（fg/bg 可空） |

自检：`java -ea -cp out org.swelement.ui.AstStyledLabel`
