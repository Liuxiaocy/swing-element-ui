# Avatar 头像

用户头像展示组件：首字母、文本、图片三种内容模式，圆形与圆角方形两种形状，右上角可挂角标。

## 基本用法

单字符构造按字符哈希从 8 色调色板自动分配背景色，文字颜色自动选深/浅并保证 WCAG AA 对比度。

```java
import org.swelement.ui.AstAvatar;

AstAvatar avatar = new AstAvatar('张', AstAvatar.SIZE_DEFAULT, AstAvatar.CIRCLE);
```

## 形状与尺寸

三档尺寸（SIZE_SMALL 32px / SIZE_DEFAULT 40px / SIZE_LARGE 64px）与两种形状（CIRCLE 圆形 / SQUARE 圆角方形）自由组合。

```java
import org.swelement.ui.AstAvatar;

AstAvatar small = new AstAvatar('李', AstAvatar.SIZE_SMALL, AstAvatar.SQUARE);
AstAvatar large = new AstAvatar('王', AstAvatar.SIZE_LARGE, AstAvatar.CIRCLE);
```

组件边界比头像本体大一圈（BADGE_PAD 16px），为右上角角标预留完整绘制空间，首选尺寸即 `size + 2 * BADGE_PAD`。

## 文本与图片头像

文本模式自定义背景色；图片模式整图覆盖绘制，图片缺失处露出主题占位底。

```java
import org.swelement.ui.AstAvatar;
import java.awt.Color;
import javax.swing.ImageIcon;

AstAvatar text = new AstAvatar(new Color(0x409EFF), "AB", AstAvatar.SIZE_DEFAULT, AstAvatar.SQUARE);
AstAvatar photo = new AstAvatar(new ImageIcon("photo.png"), AstAvatar.SIZE_LARGE, AstAvatar.CIRCLE);
```

文本最多显示前 2 个字符，居中绘制；悬停时背景提亮（无描边）。

## 角标

右上角内置 `AstBadge` 角标，可显示未读数或红点。

```java
import org.swelement.ui.AstAvatar;

AstAvatar avatar = new AstAvatar('张', AstAvatar.SIZE_DEFAULT, AstAvatar.CIRCLE);
avatar.setBadgeCount(5);    // 未读数角标（0 隐藏）
avatar.setBadgeDot(true);   // 红点模式（不显示数字）
```

## Avatar 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| shape | 头像形状 | int | CIRCLE、SQUARE | 必填 |
| size | 头像边长（px） | int | SIZE_SMALL(32)、SIZE_DEFAULT(40)、SIZE_LARGE(64) | 必填 |
| text | 显示文本（最多前 2 个字符） | String | — | — |
| bg | 背景填充色 | Color | — | 单字符模式自动分配 |
| badge | 右上角角标 | AstBadge | 数字 / 红点 | 无（count=0） |

## Avatar 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstAvatar | 单字符头像（按字符自动分配背景色） | char c, int size, int shape | — |
| AstAvatar | 自定义背景色与文本头像 | Color bg, String text, int size, int shape | — |
| AstAvatar | 图片头像（占位底随主题 fillBase） | ImageIcon icon, int size, int shape | — |
| setBadgeCount | 设置角标未读数（0 隐藏角标） | int n | void |
| setBadgeDot | 设置角标红点模式 | boolean b | void |
