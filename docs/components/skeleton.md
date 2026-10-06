# Skeleton 骨架屏

内容加载前的灰色占位块动画（AntD Skeleton 对齐）。数据未到时先渲染与真实内容布局同构的灰色块并带动画（扫光/呼吸双风格），加载完成后骨架淡出、真实内容淡入（200ms 交叉过渡），比转圈遮罩更贴近「内容在途」的感知。

> 批八统一（2026-10-06）：原基础件四形态（Shape，3c3c4aa）与组合层六型（Kind，批七）并行会话各自落地，本批合并为**单组件八型**——`Kind` 并集、双动画风格、几何 token 化（组合层口径），`org.swelement.composite.AstSkeleton` 已撤除。

## 基本用法

文本骨架（默认形态，3 行，行宽走 AntD 段落收尾模式 100/100/60/60/30%）。

```java
import org.swelement.ui.AstSkeleton;

// 文本骨架（默认 TEXT、3 行、active=true 扫光运行）
AstSkeleton skeleton = new AstSkeleton();
skeleton.setRows(5);   // 行数（≥1，<1 抛 IAE）；5 行时呈 100/100/60/60/30 收尾
```

## 八型（Kind）

| 型 | 形态 | rows 语义 |
|---|---|---|
| `TEXT` | N 根文本灰条（AntD 收尾比） | 行数 |
| `TITLE` | 标题灰条（50% 宽） | 行数 |
| `AVATAR` | 单圆 | 不参与几何 |
| `CARD` | 壳（fillBlank 底 + 描边）+ 标题条 + N 行 | 内部行数 |
| `IMAGE` | 单个大圆角矩形 | 不参与几何 |
| `BUTTON` | 小圆角矩形 | 不参与几何 |
| `TABLE` | 表头带（fillLight）+ N 斑马行 | 行数 |
| `LIST` | N 行（头像圆 + 双条） | 行数 |

```java
import org.swelement.ui.AstSkeleton;

AstSkeleton table = AstSkeleton.of(AstSkeleton.Kind.TABLE, 4);   // 快捷工厂
AstSkeleton list = AstSkeleton.of(AstSkeleton.Kind.LIST, 3);
list.setKind(AstSkeleton.Kind.CARD);   // 运行时可切型（重置默认行数）
```

## 动画双风格

`SHIMMER` 扫光（默认）：透明→高亮→透明渐变带自左向右扫过全部骨架块，周期 1500ms（AntD 1.4s 量级）。`PULSE` 呼吸：全部灰块 alpha 0.55↔1.0 经 |sin| 映射往返（周期 = 2×animBase 档），全局禁动画时静态 0.85。`setAnimated(false)` 总开关（静态灰块，active 语义不变）。

```java
import org.swelement.ui.AstSkeleton;

AstSkeleton skeleton = new AstSkeleton();
skeleton.setAnimationStyle(AstSkeleton.AnimationStyle.PULSE);   // 呼吸风格
skeleton.setAnimationStyle(AstSkeleton.AnimationStyle.SHIMMER); // 切回扫光
skeleton.setAnimated(false);                                    // 动画总开关
```

## 加载完成切换

`setActive(false)` 骨架淡出、`setContent` 设置的真实内容 200ms 淡入并接管交互；`setActive(true)` 重新进入加载态（中途反向不清回调）。

```java
import org.swelement.ui.AstSkeleton;
import javax.swing.JPanel;

AstSkeleton skeleton = AstSkeleton.of(AstSkeleton.Kind.TABLE, 5);
JPanel realContent = new JPanel();
skeleton.setContent(realContent);   // active=false 时显示的组件（铺满骨架全域）
skeleton.setActive(false);          // 数据到达：骨架淡出、realContent 淡入
skeleton.setActive(true);           // 重新加载：骨架淡入盖回、循环恢复
```

## 视觉与实现

- 灰块色 `theme().getFillBase()`；表头带与斑马奇行 `fillLight`（token 阶梯）；CARD 壳底 `fillBlank` + `borderBase` 1px 描边；圆角 `radiusBase`。
- 间距全 token：四边距 `spaceMd`、行距 `spaceSm`、LIST 双条距 `spaceXs`；行高取 `controlHeight(SMALL/DEFAULT)` 档；首选尺寸按 Kind+rows 公式派生（见 `getPreferredSize()` javadoc）。
- 两风格共用 pulse 循环通道（AnimationManager 注册，自动装配 showingGate：宿主不在显示中时零帧驱动）；reveal 通道驱动骨架↔内容交叉过渡（AstLoading fade 先例）。
- 骨架块绘制与自检共用 `blocks()` 单一几何源；无文字墨，WCAG 文字对比度不适用（装饰性占位）。
- 无障碍：AccessibleName = `skeleton.accessible.name`（M3-14 口径）。

## V1 边界

- AVATAR 恒单圆、IMAGE/BUTTON 恒单块（rows 储而不参与几何）；
- CARD 内部文本条恒全宽（AntD 收尾比仅裸 TEXT 型）；
- IMAGE/BUTTON 首选尺寸为文档化常量（240×160 / 80×controlHeight）。

## 自检

`java -ea -cp out org.swelement.ui.AstSkeleton`——八型装配/默认行数/尺寸公式/收尾比/setRows 链式与 IAE/风格切换与周期/呼吸 alpha 映射（0/0.25/0.5 相位像素）/八型静态几何逐像素/扫光相位差/启停矩阵/reveal 过渡与 content 可见性/全局禁动画同步路径/真窗口生命周期/无障碍名/双主题×双风格渲染烟雾。
