# Skeleton 骨架屏

内容加载前的灰色占位块动画（AntD Skeleton 对齐）。数据未到时先渲染与真实内容布局同构的灰色块并带扫光动画，加载完成后骨架淡出、真实内容淡入（200ms 交叉过渡），比转圈遮罩更贴近「内容在途」的感知。

## 基本用法

段落骨架（默认形态，3 行，末行收窄对齐 AntD 100%/60%/30% 收尾模式）。

```java
import org.swelement.ui.AstSkeleton;

// 段落骨架（默认 PARAGRAPH、3 行、active=true 扫光运行）
AstSkeleton skeleton = new AstSkeleton();
skeleton.setRows(5);   // 行数（钳制 ≥1）；5 行时呈 100/100/60/60/30 收尾
```

## 四种形态

头像骨架（圆形灰块 + 右侧两行）、图片骨架（单个大矩形）、按钮骨架（小矩形）。

```java
import org.swelement.ui.AstSkeleton;

AstSkeleton avatar = new AstSkeleton(AstSkeleton.Shape.AVATAR);
AstSkeleton image = new AstSkeleton(AstSkeleton.Shape.IMAGE);
AstSkeleton button = new AstSkeleton(AstSkeleton.Shape.BUTTON);

// 已建实例也可切换形态
avatar.setShape(AstSkeleton.Shape.PARAGRAPH);
```

## 加载完成切换

`setActive(false)` 骨架淡出、`setContent` 设置的真实内容 200ms 淡入并接管交互；`setActive(true)` 重新进入加载态。`setAnimated(false)` 关闭扫光（骨架为静态灰块）。

```java
import org.swelement.ui.AstSkeleton;
import javax.swing.JPanel;

AstSkeleton skeleton = new AstSkeleton(AstSkeleton.Shape.PARAGRAPH);
JPanel realContent = new JPanel();
skeleton.setContent(realContent);   // active=false 时显示的组件（铺满骨架全域）
skeleton.setActive(false);          // 数据到达：骨架淡出、realContent 淡入
skeleton.setActive(true);           // 重新加载：骨架淡入盖回、扫光恢复
skeleton.setAnimated(false);        // 关闭扫光动画
```

## 视觉与实现

- 骨架块底色 `theme().getFillBase()`（浅色主题 #F5F7FA），圆角半径 `radiusBase`（4px，arc 直径 radiusBase*2）。
- 动画：自左向右扫光渐变带，1500ms 周期循环（`anim.register("pulse", 1500, Easing::easeInOut)` + `Animator.goLoop`）；组件不在显示层级时共享时钟自动跳帧（isShowing 门控）。
- 骨架↔内容过渡：`reveal` 通道（200ms），骨架透明度 1→0 与内容 0→1 交叉。
- 纯展示组件（AstDisplayComponent 子类），无文字内容，不适用 WCAG 文字对比度（装饰性占位）。

## Skeleton 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| shape | 骨架形态 | AstSkeleton.Shape | PARAGRAPH / AVATAR / IMAGE / BUTTON | PARAGRAPH |
| rows | 段落行数（钳制 ≥1，仅 PARAGRAPH 生效） | int | — | 3 |
| active | 加载态（true=骨架+扫光，false=显示 content） | boolean | — | true |
| animated | 扫光动画开关 | boolean | — | true |
| content | active=false 时显示的真实组件 | JComponent | — | null |

## Skeleton 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setShape | 设置骨架形态（null 抛 IllegalArgumentException） | Shape shape | void |
| getShape | 获取当前形态 | — | Shape |
| setRows | 设置段落行数（值钳制到 ≥1） | int rows | void |
| getRows | 获取段落行数 | — | int |
| setActive | 切换加载态（200ms 交叉过渡） | boolean active | void |
| isActive | 当前是否加载中 | — | boolean |
| setContent | 设置真实内容组件（null 移除；铺满骨架全域） | JComponent c | void |
| getContent | 获取真实内容组件 | — | JComponent |
| setAnimated | 扫光动画开关 | boolean animated | void |
| isAnimated | 扫光动画开关状态 | — | boolean |
