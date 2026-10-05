# Skeleton 骨架屏

组合层（`org.swelement.composite` 包）：**骨架屏**——ProSkeleton 对应，数据未就绪时
的占位灰块组件。六型（`Kind`）覆盖常见内容形态，全部灰块走主题 token
（`fillBase` / `fillLight`）+ `radiusBase` 圆角，呼吸动画自动启停
（宿主入显示层级起播、摘层自停，隐藏时零帧驱动）。

## 快速开始

```java
import javax.swing.JPanel;
import org.swelement.composite.AstSkeleton;

AstSkeleton table = AstSkeleton.of(AstSkeleton.Kind.TABLE, 4);   // 表头带 + 4 斑马行
AstSkeleton text = AstSkeleton.of(AstSkeleton.Kind.TEXT, 3);     // 3 根全宽文本灰条
JPanel host = new JPanel();                 // 加载占位：数据未就绪先挂骨架
host.add(table);
host.add(text);
text.setRows(8);                            // 链式改行数：刷新首选尺寸并重绘
host.remove(table);                         // 数据就绪后由业务方自行换装真实内容
```

## 六型（Kind）

| 型 | 形态 | rows 语义 | 默认行数 |
|----|------|-----------|----------|
| `TEXT` | N 根全宽文本灰条（行高 = controlHeight SMALL 档） | 行数 | 3 |
| `TITLE` | 标题灰条（行高 DEFAULT 档，宽 50%——标题语义短行） | 行数 | 1 |
| `AVATAR` | 单圆（直径 = controlHeight DEFAULT 档） | **不参与几何**（V1 申报） | 1 |
| `CARD` | 外框灰壳（fillBlank 壳底 + borderBase 1px 浅描边）+ 内 TITLE 条 + N 根 TEXT 条 | 内文本行数 | 3 |
| `TABLE` | 表头带（fillLight）+ N 根斑马行（偶 fillBase / 奇 fillLight） | 行数 | 4 |
| `LIST` | 每行 = 头像圆 + 双 TEXT 条（主全宽、次 60%） | 行数 | 3 |

首选尺寸按型 + rows 公式派生（边距 `spaceMd`、行距 `spaceSm`、LIST 双条距
`spaceXs` 全 token），见 `getPreferredSize()` javadoc。

## API

| 方法 | 说明 |
|------|------|
| `AstSkeleton(Kind kind)` | 按型构造，取默认行数；kind null IAE |
| `AstSkeleton.of(Kind kind, int rows)` | 快捷工厂：指定型与行数 |
| `setRows(int rows)` | 行数（链式）：刷新首选尺寸（revalidate）并重绘；< 1 IAE |
| `getKind()` / `getRows()` | 骨架型（构造期定死）/ 当前行数 |

## 呼吸动画

命名通道 `pulse`（`animBase` 档 + easeInOut）+ 循环（周期 = 2×animBase，单腿的
完整往返）：alpha = **0.55 ↔ 1.0** 经 `0.55 + 0.45×|sin(π·phase)|` 映射——周期
边界 |sin| 连续无跳变。生命周期内建：`addNotify` 起播、`removeNotify` 停（注册
保留，重挂恢复）；全局动画禁用（`Animator.isAnimationsEnabled()` 口径）时静态
alpha 0.85；宿主不在显示中时零帧驱动（AnimationManager showingGate）。

## V1 边界

- AVATAR 恒单圆（rows 不参与几何）；
- 无 shimmer 波纹（仅整体呼吸）；
- 无 loading → 内容切换封装（就绪后由业务方移除骨架换真实内容——Showcase
  「聚合组件 → 骨架屏」的「显示骨架 / 显示数据」按钮对即此语义实景）；
- 纯装饰件无文字——无对比度断言对象；无障碍经 AccessibleName 暴露
  （`skeleton.accessible.name`「加载中」）。

自检：`java -ea -cp out org.swelement.composite.AstSkeleton`
（六型尺寸公式 / 像素几何 / 呼吸 alpha 映射 / 生命周期 / 双主题烟雾）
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
