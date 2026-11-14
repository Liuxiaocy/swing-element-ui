# FloatButton 悬浮按钮

悬浮于内容之上的圆形快捷动作钮（批四十六，AntD FloatButton 对齐）：40px 圆形
primary 底 + 白色图标（[AstIcon](icon.md) 复用），hover 微放大 1.08 + 影深动画。
回到顶部 / 快捷报工 / 新建工单等全局动作。

```java
import org.swelement.ui.AstFloatButton;

AstFloatButton top = new AstFloatButton(AstIcon.Type.CARET_UP, "回到顶部");
top.addActionListener(new java.awt.event.ActionListener() {
    public void actionPerformed(java.awt.event.ActionEvent e) {
        scrollPane.getVerticalScrollBar().setValue(0);
    }
});
layeredPane.add(top, Integer.valueOf(100));   // 悬浮层（JLayeredPane 上层）
```

## 形态与定位

**非模态锚定件**：本件只负责画与交互（首选尺寸 52×52——40px 圆底 + 四周 6px hover
放大与投影余量，宿主给到首选尺寸即不会四边截断）；**角位
Absolute 定位由宿主承担**——demo 给出 JLayeredPane 实例（下层滚动内容、上层
角位吸附的钮，componentResized 联动重定位）。`setCorner` 是视觉语义申报。

## 视觉

圆底 primary → hover 向白拉 12% 加亮；图标白（对 primary 对比度走
ElementTheme 既有口径——图标为字形非文本）；影深 40→90 随 hover；动画 animBase
通道（全局禁用直落终值）。原生 tooltip = 构造入参。

## 键盘操作（W11）

聚焦后 **Space / Enter 激活**——经 `doClick` 派发，与鼠标点击走同一 ActionListener 通道
（此前键盘按下无响应系审计缺陷，W11-T2 修复）；禁用态不响应。

## FloatButton 方法

| 方法 | 说明 |
|---|---|
| `AstFloatButton(AstIcon.Type, String)` | 构造（null 图标 IAE；tooltip 可 null） |
| `setIcon(Type)` / `getIcon()` | 换图标（null IAE） |
| `setCorner(Corner)` / `getCorner()` | 角位语义（默认右下；null IAE） |
| `addActionListener(l)` / `removeActionListener(l)` | 点击监听（幂等去重；null IAE） |
| `getTooltip()` | 构造入参 tooltip |

## V1 边界

- **单钮**（无成组 FloatGroup / 气泡展开菜单——V2）；
- **无拖拽换位**；
- tooltip 走原生（无悬浮卡）。

自检：`java -ea -cp out org.swelement.ui.AstFloatButton`
