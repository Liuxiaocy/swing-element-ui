# Carousel 走马灯

横向滑动展示多张幻灯片的轮播组件：支持前后切换、悬停导航箭头、底部指示点与自动播放。

## 基本用法

实现 `SlidePainter` 接口自绘每张幻灯片，装入列表后构造走马灯。

```java
import org.swelement.ui.AstCarousel;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(new Color(0x409EFF));
    g.fillRect(0, 0, w, h);
    g.setColor(Color.WHITE);
    g.setFont(AstCarousel.slideTitleFont());
    FontMetrics fm = g.getFontMetrics();
    String title = "第一张";
    g.drawString(title, (w - fm.stringWidth(title)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
} });
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(new Color(0x67C23A));
    g.fillRect(0, 0, w, h);
} });
AstCarousel carousel = new AstCarousel(slides);
```

组件固定高度 220px（首选 480×220、最小 280×220），幻灯片横向排列，切换经 300ms easeInOut 动画滑动到位。

## 切换控制

`next` / `prev` 循环切换，`goTo` 跳转指定索引（越界抛 IndexOutOfBoundsException）。

```java
import org.swelement.ui.AstCarousel;
import java.awt.Color;
import java.awt.Graphics2D;

java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(Color.WHITE);
    g.fillRect(0, 0, w, h);
} });
AstCarousel carousel = new AstCarousel(slides);

carousel.next();                      // 下一张（末尾循环回首张）
carousel.prev();                      // 上一张（开头循环回末张）
carousel.goTo(1);                     // 跳转到指定索引
int current = carousel.getCurrent();  // 当前幻灯片索引（0 起）
int count = carousel.getSlideCount(); // 幻灯片总数
```

鼠标悬停容器时显示左右圆形导航箭头，点击箭头或容器左右边缘 44px 区域也可切换；底部指示点标示当前页（当前页为主色长椭圆，其余为圆点）。

## 自动播放

`setAutoplay(true)` 每 3 秒切换下一张并循环；鼠标悬停容器时暂停，移出恢复。

```java
import org.swelement.ui.AstCarousel;
import java.awt.Graphics2D;

java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(java.awt.Color.WHITE);
    g.fillRect(0, 0, w, h);
} });
AstCarousel carousel = new AstCarousel(slides);
carousel.setAutoplay(true);          // 3 秒间隔自动切换
boolean on = carousel.isAutoplay();  // 查询自动播放开关
```

组件不可见时（如所在卡页被切走）自动停表以避免空转，重新显示后按开关状态恢复。

## 幻灯片标题字体

静态方法 `slideTitleFont()` 提供幻灯片大标题字体：主题 large 档 × 1.4 的显示级粗体，随主题档位缩放。

```java
import org.swelement.ui.AstCarousel;
import java.awt.Graphics2D;

java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(java.awt.Color.WHITE);
    g.fillRect(0, 0, w, h);
    g.setColor(java.awt.Color.BLACK);
    g.setFont(AstCarousel.slideTitleFont());
    g.drawString("轮播大标题", 24, 60);
} });
AstCarousel carousel = new AstCarousel(slides);
```

## Carousel 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| slides | 幻灯片列表（构造入参） | List&lt;SlidePainter&gt; | — | 必填（非空且不含 null） |
| autoplay | 自动播放开关 | boolean | — | false |

## Carousel 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCarousel | 构造走马灯（slides 为 null/空/含 null 抛 IAE） | List&lt;SlidePainter&gt; slides | — |
| next | 切换到下一张（循环） | — | void |
| prev | 切换到上一张（循环） | — | void |
| goTo | 跳转到指定索引（越界抛 IndexOutOfBoundsException） | int idx | void |
| getCurrent | 当前幻灯片索引 | — | int |
| getSlideCount | 幻灯片总数 | — | int |
| setAutoplay / isAutoplay | 自动播放开关（3 秒间隔，悬停暂停） | boolean on | void / boolean |
| slideTitleFont | 幻灯片大标题字体（静态方法） | — | Font |

`SlidePainter` 为公开接口，唯一方法 `void paint(Graphics2D g, int w, int h)`：在 (w, h) 大小的矩形内自绘幻灯片内容，对比度由调用方保证。


## 高级交互（2026-10-23）

- **方向键盘**：←/→ 循环切换幻灯片。
- **指示点可点**：点击底部指示点直达对应页（±8px 命中容差）。
- **滚轮**：聚焦时上滚上一张/下滚下一张（`setWheelEnabled(false)` 关闭）。

## 点击事件（W6 批次 B）

`addSlideClickListener(Consumer<Integer>)` / `removeSlideClickListener(...)`：mouseReleased
左键、无拖拽（<4px）且落点在幻灯片主体时回调当前张序；**箭头手势边带与指示点带除外**
（既有翻页手势语义优先照旧，不派发点击）。A5 持有纪律：弱引用多播——匿名 lambda 无
外部引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstCarousel;
import java.awt.Color;
import java.awt.Graphics2D;

java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
slides.add(new AstCarousel.SlidePainter() { public void paint(Graphics2D g, int w, int h) {
    g.setColor(new Color(0x409EFF));
    g.fillRect(0, 0, w, h);
} });
AstCarousel carousel = new AstCarousel(slides);
final java.util.function.Consumer<Integer> onSlide = new java.util.function.Consumer<Integer>() {
    public void accept(Integer slide) {
        System.out.println("点击幻灯片 " + slide);   // 箭头/指示点区点击不派发
    }
};
carousel.addSlideClickListener(onSlide);   // onSlide 须保持外部引用（A5 弱引用纪律）
```
