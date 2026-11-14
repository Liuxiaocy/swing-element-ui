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

组件固定高度 220px（未显式设置时首选 480×220、最小 280×220；W10 起可用 `setHeight` 运行时改首选/最小高度——显式 `setPreferredSize` / `setMinimumSize` 仍优先），幻灯片横向排列，切换经 300ms easeInOut 动画滑动到位。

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

`setAutoplay(true)` 每 3 秒切换下一张并循环；鼠标悬停容器时暂停，移出恢复。间隔可经
`setInterval` 运行时调整（W10，默认 3000ms；计时器正在跑时按新间隔重臂）。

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

## 运行时参数与幻灯片变更（W10）

四组运行时口：`setInterval`（自动播放间隔——计时器正在跑时按新间隔**重臂**：停表再起、
节奏自此刻重计，悬停暂停语义不变；未在跑时只记录，下次起表生效）/ `setHeight`（首选与最小
尺寸的高取本值，宽仍 480/280；显式 `setPreferredSize` / `setMinimumSize` 优先于本值）/
`setSlides`（整体替换，当前张复位 0，直接落位不播滑动动画）/ `addSlide`·`removeSlide`
（当前张序随之校正：移当前张之前的张 → 张序减一；移当前张 → 指向顺位补上的后一张，
原为末张则钳到新末张）。**删空的空态**：`getSlideCount()`==0、`getCurrent()`==-1，
next/prev 无操作、goTo 抛 IndexOutOfBoundsException、只绘空底，`addSlide` 后恢复（当前张归 0）。

```java
import org.swelement.ui.AstCarousel;
import java.util.ArrayList;
import java.util.List;

AstCarousel.SlidePainter blank = (g, w, h) -> { };   // 空绘制（示意）
List<AstCarousel.SlidePainter> slides = new ArrayList<AstCarousel.SlidePainter>();
slides.add(blank);
slides.add(blank);
AstCarousel carousel = new AstCarousel(slides);
carousel.setInterval(1000);              // 间隔 1s（计时器在跑则重臂；autoplay 关闭时只记录）
int interval = carousel.getInterval();   // → 1000
carousel.setHeight(320);                 // 首选 480×320、最小 280×320（宽不动）
carousel.addSlide(blank);                // 末尾追加：当前张不变（张数 → 3）
carousel.removeSlide(2);                 // 移除末张：当前张序随之校正
carousel.removeSlide(0);
carousel.removeSlide(0);                 // 删空 → 空态
int cur = carousel.getCurrent();         // → -1（next/prev 无操作；addSlide 后归 0 恢复）
```

## Carousel 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| slides | 幻灯片列表（构造入参） | List&lt;SlidePainter&gt; | — | 必填（非空且不含 null） |
| autoplay | 自动播放开关 | boolean | — | false |
| interval | 自动播放间隔（setInterval 可改，W10） | int | > 0 | 3000 |

## Carousel 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCarousel | 构造走马灯（slides 为 null/空/含 null 抛 IAE） | List&lt;SlidePainter&gt; slides | — |
| next | 切换到下一张（循环；空列表无操作） | — | void |
| prev | 切换到上一张（循环；空列表无操作） | — | void |
| goTo | 跳转到指定索引（越界抛 IndexOutOfBoundsException） | int idx | void |
| getCurrent | 当前幻灯片索引（空态 -1） | — | int |
| getSlideCount | 幻灯片总数 | — | int |
| setAutoplay / isAutoplay | 自动播放开关（3 秒间隔，悬停暂停） | boolean on | void / boolean |
| setInterval / getInterval | 自动播放间隔（W10：计时器在跑时重臂；≤0 抛 IAE）/ 当前间隔（默认 3000） | int millis / — | void / int |
| setHeight | 首选/最小高度（W10：>0，否则抛 IAE；显式 setPreferredSize/setMinimumSize 优先） | int height | void |
| setSlides | 整体替换幻灯片（W10：非 null、非空、不含 null——同构造器口径，内容被拷贝；当前张复位 0） | List&lt;SlidePainter&gt; newSlides | void |
| addSlide | 末尾追加一张（W10：当前张不变；空态下追加则当前张归 0；null 抛 IAE） | SlidePainter slide | void |
| removeSlide | 移除指定张（W10：当前张序随之校正；删空进入空态；越界抛 IndexOutOfBoundsException） | int index | void |
| addChangeListener / removeChangeListener | 注册/注销切换监听（W11：goTo 成功切换后回调 (旧张, 新张)；五路入口全覆盖；goTo(当前张) 与结构变更不派发；null 抛 IAE / null·未注册无操作） | BiConsumer&lt;Integer, Integer&gt; l | void |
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

## 切换事件（W11）

`addChangeListener(BiConsumer<Integer,Integer>)` / `removeChangeListener(...)`：**goTo 成功
切换（旧张 ≠ 新张）后回调 `(旧张, 新张)`**。五路交互全经 goTo 单通道——←/→ 方向键、聚焦
滚轮、自动播放走 `next()`/`prev()`（内部调 goTo），指示点点击与程序直达调 goTo——一处
派发全覆盖。**不派发**：`goTo(当前张)`（无切换）；结构变更（`setSlides` 整体替换复位、
`removeSlide` 张序左移/钳制、空态）属程序性复位，索引对无「切换」语义（调用方按需在结构口
自行处理）。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面
字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstCarousel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

List<AstCarousel.SlidePainter> slides = new ArrayList<AstCarousel.SlidePainter>();
slides.add((g, w, h) -> { });
slides.add((g, w, h) -> { });
slides.add((g, w, h) -> { });
AstCarousel c = new AstCarousel(slides);
// 强持有（A5 弱引用纪律——匿名 lambda 无外部引用会被 GC 静默失效）
final BiConsumer<Integer, Integer> onChange = (o, n) ->
        System.out.println("切换：" + o + " → " + n);
c.addChangeListener(onChange);
c.next();    // → 切换：0 → 1（←/→ 键、指示点、聚焦滚轮、自动播放五路同经此回调）
c.goTo(2);   // → 切换：1 → 2
c.goTo(2);   // 无切换——不派发
c.removeSlide(0);   // 结构变更（张序左移）——不派发
c.removeChangeListener(onChange);
c.next();    // 已注销——不派发
```
