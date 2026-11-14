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
