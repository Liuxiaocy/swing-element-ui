# Image 图片预览

缩略图常态 + 点击弹全屏预览（滚轮缩放 / 拖拽平移 / ←→ 旋转 / Esc 关闭）。

```java
import org.swelement.ui.AstImage;
import java.awt.image.BufferedImage;

BufferedImage img = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
AstImage picture = new AstImage(img, 120, 80);
new javax.swing.JPanel().add(picture);   // 点击即开全屏预览
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstImage(Image, int, int)` / `AstImage(Icon, int, int)` | 构造（原始图 + 缩略尺寸） |
| `getImage()` | 原始图 |

自检：`java -ea -cp out org.swelement.ui.AstImage`
