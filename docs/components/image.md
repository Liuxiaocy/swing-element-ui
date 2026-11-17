# Image 图片预览

缩略图常态 + 点击弹全屏预览（滚轮缩放 / 拖拽平移 / ←→ 旋转 / Esc 关闭）。

```java
import org.swelement.ui.AstImage;
import java.awt.image.BufferedImage;

BufferedImage img = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
AstImage picture = new AstImage(img, 120, 80);
new javax.swing.JPanel().add(picture);   // 点击即开全屏预览
```

## 运行时换图（W10）

`setImage(Image)` / `setIcon(Icon)` 运行时换图：内容按新图宽高重算等比缩放绘制，并
revalidate + repaint 使布局与画面即时刷新（正开着的全屏预览同样在下一帧取到新图）。
**缩略框（构造期 thumbWidth × thumbHeight）是布局契约，不随图漂移**——首选尺寸恒为构造值。
入参 null 抛 IllegalArgumentException（对齐构造器 IAE 惯例）。

```java
import org.swelement.ui.AstImage;
import java.awt.image.BufferedImage;

BufferedImage a = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
BufferedImage b = new BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB);
AstImage picture = new AstImage(a, 120, 80);       // 缩略框 120×80（构造契约）
picture.setImage(b);                                // 换图：按新图宽高重算等比缩放（Icon 经 setIcon 同口径）
java.awt.Dimension d = picture.getPreferredSize();  // → 120×80（首选尺寸不随图变）
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstImage(Image, int, int)` / `AstImage(Icon, int, int)` | 构造（原始图 + 缩略尺寸） |
| `setImage(Image)` / `setIcon(Icon)` | 运行时换图（W10：缩略框不随图变——首选尺寸恒为构造值；revalidate + repaint 即时刷新；null 抛 IAE） |
| `getImage()` | 原始图 |

自检：`java -ea -cp out org.swelement.ui.AstImage`

## 异步加载状态机（W15-T2）

`setSource(URL)` 后台 worker 只跑图片解码、回填全经 `invokeLater` 路由——三态回调
（`LoadState.LOADING/LOADED/FAILED`）恒在 EDT；慢源返回时代次不匹配即 EDT 丢弃（旧例
陈旧图不闪现）；失败落 `setErrorPlaceholder(Icon)` 占位并回调 FAILED（未设占位保留当前图）。
`setPreviewEnabled(boolean)` 点击预览开关（**默认 true 零变化**，false 只守卫点击、程序化
预览不受影响）；`setPreviewImages(List<Image>, int)` 多图预览（←→ 键切图，越界起始钳位，
null/空表/含 null 抛 IAE）。A5 持有纪律：load 监听器弱引用——匿名 lambda 需保持外部引用。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setSource | 异步加载（EDT 回填；代次守卫防陈旧） | URL url | void |
| setErrorPlaceholder | 加载失败占位 | Icon icon | void |
| addLoadListener / removeLoadListener | 三态回调（恒 EDT；null 抛 IAE） | Consumer&lt;LoadState&gt; | void |
| setPreviewEnabled / isPreviewEnabled | 点击预览开关（默认 true） | boolean | void / boolean |
| setPreviewImages | 多图预览（←→ 切图；越界起始钳位） | List&lt;Image&gt;, int | void |
| getSource / getLoadState | 读回 | — | URL / LoadState |

```java
import org.swelement.ui.AstImage;
import java.net.URL;
import javax.swing.ImageIcon;

java.awt.image.BufferedImage blank = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_ARGB);
AstImage image = new AstImage(blank, 160, 100);
image.setErrorPlaceholder(new ImageIcon(blank));   // 加载失败占位
final java.util.function.Consumer<AstImage.LoadState> onState =
        new java.util.function.Consumer<AstImage.LoadState>() {
    public void accept(AstImage.LoadState s) { /* LOADING/LOADED/FAILED——回调恒在 EDT */ }
};
image.addLoadListener(onState);    // onState 须保持外部引用（A5 弱引用纪律）
image.setSource(new URL("https://example.com/photo.png"));   // 后台加载 -> EDT 回填
AstImage.LoadState st = image.getLoadState();   // 构造即 LOADED；setSource 后 LOADING -> LOADED/FAILED
image.setPreviewEnabled(true);                  // 默认 true；false 时点击不开预览窗
