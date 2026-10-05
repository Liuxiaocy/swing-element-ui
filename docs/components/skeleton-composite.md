# Skeleton 骨架屏（组合）

组合层（`org.swelement.composite` 包）：**骨架屏**——ProSkeleton 对应，数据未就绪时
的占位灰块组件。六型（`Kind`）覆盖常见内容形态，全部灰块走主题 token
（`fillBase` / `fillLight`）+ `radiusBase` 圆角，呼吸动画自动启停
（宿主入显示层级起播、摘层自停，隐藏时零帧驱动）。

> 同名避让：基础件骨架屏是 `org.swelement.ui.AstSkeleton`（四形态 + setActive
> 交叉淡化 + 扫光，见 [skeleton.md](skeleton.md)）；本页为组合层
> `org.swelement.composite.AstSkeleton`（六型 + 行数 API + 呼吸占位）。
> 双骨架并存系批七与远端 3c3c4aa 并行会话合并所致，统一收敛提案见 CHANGELOG 备案。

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
