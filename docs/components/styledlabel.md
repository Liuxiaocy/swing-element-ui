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

## 范围点击事件（W6 批次 B）

双 API 面：

- `getCharIndexAt(Point)`（本波提 public）：组件坐标 → 命中字符下标（0-based；左内边距外/
  文本末端外/空文本返回 -1）——包装分段几何（`computeRuns`/`fontFor`），与 paint 分段绘制
  同源，单行组件 y 不参与判定。
- `addRangeClickListener(BiConsumer<Integer, StyleRange>)` / `removeRangeClickListener(...)`：
  mouseReleased 左键、无拖拽（<4px）且命中字符落在 `addStyleRange` 登记的样式区间内
  （重叠后添加者胜出）时回调 `(字符序, 该范围对象)`；范围外普通文字（默认区间）不派发。

A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
`putClientProperty` 挂事件源保持引用。

```java
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstStyledLabel;

AstStyledLabel label = new AstStyledLabel("查看《操作规程》全文");
label.addStyleRange(2, 6, AstStyledLabel.StyleRange.builder()
        .fg(ThemeManager.getCurrent().getLink()).underline().build());   // 区间 [2,8) 链接样式
int idx = label.getCharIndexAt(new java.awt.Point(60, 8));   // 命中字符下标（外/空文本 -1）
final java.util.function.BiConsumer<Integer, AstStyledLabel.StyleRange> onRange =
        new java.util.function.BiConsumer<Integer, AstStyledLabel.StyleRange>() {
    public void accept(Integer charIdx, AstStyledLabel.StyleRange style) {
        System.out.println("点击链接区字符 " + charIdx);   // 默认区间字符不派发
    }
};
label.addRangeClickListener(onRange);   // onRange 须保持外部引用（A5 弱引用纪律）
```

## 字体与前景基准（W15-T3）

`setFont(Font)` / `setForeground(Color)` 作基准——原「主题切换强制重置」解除：用户基准
跨主题切换保留（onThemeUpdated 仅在未设基准时对齐 swing 字体）；`null` 清除回落主题
token。样式区间（addStyleRange）不受影响，仍按区间覆盖绘制。用户自选色可读性由调用方负责。

```java
import org.swelement.ui.AstStyledLabel;
import java.awt.Color;
import java.awt.Font;

AstStyledLabel label = new AstStyledLabel("富文本标签：字体与前景可作基准");
label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));      // 基准（首选高随之增长）
label.setForeground(new Color(0x409EFF));
label.setForeground(null);                                     // null 清除回落主题
