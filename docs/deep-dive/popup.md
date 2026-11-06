# 弹层生命周期：AnimatedPopup 的完整技术剖析

> 本文剖析 `org.swelement.core.AnimatedPopup`（约 1700 行）——全库 27 个弹层组件
> （Select 下拉、DatePicker 日历、ColorPicker 面板、Tooltip、Popconfirm、Context
> Menu 等）共享的浮层基础设施。目标读者：想理解「为什么弹层这样设计、它踩过哪些坑」
> 的开发者。所有代码路径与修复史均可在仓库中复核。

## 1. 设计问题域

Swing 原生给弹层提供了三条路，各有致命缺陷：

| 方案 | 缺陷 |
|---|---|
| `JPopupMenu` | 重量级窗口时阴影/圆角/动画均不可控；关闭语义与组件脱节 |
| 手工 `JWindow` | 每个弹层组件重复实现定位/关闭/焦点/内存泄漏防护 |
| `PopupFactory`（中重量级） | 混合模式下 popup 面板不透明，圆角外露白底 |

AnimatedPopup 选择第四条：**组件本体挂宿主窗口的分层窗格（JLayeredPane），
以 Swing 轻量组件绘制**——阴影、圆角、动画全部是库内可控的绘制问题；仅当宿主
窗口小到放不下弹层时，才降级为独立无框 `JWindow` 承载（`showExternal`，§5）。

这一选择的代价是：弹层必须自己管理完整生命周期（挂载、定位、关闭、拆除），
本文其余部分就是这条生命周期的工程化。

## 2. 挂载面决策：mountHost

```
show(invoker, dir)
  └─ mountHost(rpc)
       ├─ glassPane ∈ GlassPane && isHostForModal()  →  glass pane
       └─ 否则                                        →  layered pane
```

**为什么 glass pane 会赢**：AstDialog / AstDrawer / AstMessageBox 是帧内模态——
模态卡片挂在 glass pane 上，而 Swing 的 glass pane 结构上整体盖在 layered pane
之上。2026-11-04 的用户实证：dialog 内展开 ColorPicker 面板被模态卡完全遮挡。
修复前全库 27 个弹层组件在模态内全部结构性失效；修复后挂载面按
`GlassPane.isHostForModal()`（可见 **且有模态卡**）切换。

**为什么判据是「有卡」而非「可见」**：AstLoading 也用 GlassPane 画遮罩，但纯
遮罩没有子组件——遮罩的语义就是压住一切内容，此时弹层继续被遮是正确行为。
`getComponentCount() > 0` 这一判据把两种用途精确分开。

**几何等价性**：glass pane 与 layered pane 同为整窗覆盖，`show(x,y)` 坐标换算、
`positionWithin` 宿主约束矩形、relayout 重排基准在两者间无差异——挂载面切换
对定位逻辑透明（这是把 `hostBounds(JLayeredPane)` 泛化为
`hostBounds(Container)` 的原因）。

## 3. 定位：约束求解而非坐标直算

弹层定位不是一个 `setLocation`，而是一个带约束的求解：

1. **期望方向**（BELOW/ABOVE/自动）
2. `PopupPositioner.calc` 在宿主矩形内求解：优先期望方向 → 放不下翻转到对侧
   → 仍放不下钳到边缘（宁贴边不越界）
3. 最终安全钳制：弹层整体（含阴影外扩 SHADOW_PAD）⊆ 宿主矩形

「日历主体必然完整可见」的保证方式由此而来：弹层含阴影整体 ⊆ 窗口，
弹层内容是日历主体，故主体必然可见——不需要任何特判。

**relayout 一致性**：内容尺寸变化（如日历翻月）后重排走同一条约束链，且
坐标基准必须与**挂载时的面**一致（`hostPane != getParent()` 时宁可不重排——
坐标参照系已失效，错误重排比不排更糟）。

## 4. 关闭语义：四路关闭与它们的差异

弹层有四个关闭触发源，各自的清理路径不同：

| 触发 | 路径 | 组件树操作 | 全局监听 |
|---|---|---|---|
| 外部点击 / 滚动 / 移动 / 缩放（运行期 dismiss） | `hidePopup()` | 从挂载面移除 | 摘除 |
| Esc（AWT 全局键监听） | `hidePopup()` + dismissListener | 同上 | 摘除 |
| **宿主窗口 dispose / 容器拆除**（D13） | `hidePopupOnTeardown()` | **不动**（窗口整体消亡） | 仅摘除 |
| dispose() 显式终局 | 完整清理 | 移除 | 摘除 |

### 4.1 D13 案例：removeNotify 级联崩溃

**现象**（2026-10-26 实测）：弹层开着直接关宿主窗口，
`Container.removeNotify` 抛 `IndexOutOfBoundsException: Index 1, Size 1`。

**根因**：窗口 dispose 触发 removeNotify 级联，此刻父容器正在迭代 children；
弹层的 dismiss 处理器同步执行 `parent.remove(this)` 打断了该迭代。

**错误修法**（已试验并放弃）：整体推迟一拍处理——挂掉 AnimatedPopup 自检
的同步时序断言。

**正确修法**：栈判别器区分两类关闭——

```java
private static boolean insideAwtTeardown() {
    StackTraceElement[] st = Thread.currentThread().getStackTrace();
    for (int i = 2; i < st.length; i++) {
        if ("removeNotify".equals(st[i].getMethodName())
                && st[i].getClassName().startsWith(("java.awt."))) return true;
        // javax.swing. 同判（节选）
    }
    return false;
}
```

级联中走 `hidePopupOnTeardown()`：停动画、全局监听出栈、摘上下文监听——
**不做任何组件树变更**（窗口整体消亡，弹层随葬即可）。运行期 dismiss 的栈上
没有 removeNotify 帧，行为逐字不变。这是「用栈形状区分调用语境」的教科书
案例：同一方法（removeNotify 触发的 dismiss）在不同调用语境下需要不同副作用。

M7 追加了级联中的快速标志（`inTeardownCascade`）跳过重复栈遍历——dismiss
是用户交互级频度，首次判定后不再遍历。

### 4.2 Esc 全局栈：跳过非交互弹层

Esc 处理走 AWT `KEY_EVENT_MASK` 全局监听（组件 InputMap 在 glass pane 抢
焦点的结构下不可靠）。栈顶查找有两个过滤：

1. **跳过 `dismissOnOutsideClick=false` 的弹层**：Toast 类常驻栈顶数秒，
   期间 Esc 永远关不掉任何弹层——向下找最近的**交互**弹层作为目标
2. **窗口归属过滤**：按键窗口 ≠ 弹层窗口时忽略（A 窗按 Esc 误关 B 窗弹层）

## 5. 外部承载：最后的完整可见保障

宿主窗口比弹层还小（如 200px 迷你窗里开日历）时，`showExternal` 降级为
独立无框 `JWindow`：

- 屏幕坐标定位（`PopupPositioner` 屏幕约束），不受宿主裁剪
- `setFocusableWindowState(false)` 不抢宿主焦点
- 逐像素透明支持（阴影圆角不留白底；不支持时退白底——纹理一致性让位于
  完整可见性）
- **宿主移动/缩放即关**：独立窗口不随宿主联动，停留即脱钩——与「宿主变化
  即关」的全局语义一致（owner 上挂 ComponentListener，关闭时精确摘除）

## 6. 快照动画：内容与动画解耦

开合动画（缩放+fade）期间 content 被临时置为不可见，动画画的是
`captureSnapshot()` 的离屏 BufferedImage——为什么？

若动画直接驱动真实 content 的 bounds/paint：① 每帧触发布局（BorderLayout
对不可见子组件跳过测量，曾把动画中的弹层缩成 16×16 空壳）；② hover 等
交互动画会与开合动画叠加污染 alpha 合成。快照把「内容长相」与「容器动画」
解耦：动画期一切输入透传关闭（`isInSnapshotMode` 是点击命中透传的开关），
动画结束 `endSnapshotMode` 恢复 content 可见并 `flush()` 快照（显式释放
 BufferedImage 原生内存）。

尺寸变化重排（relayout）时快照同样介入：旧尺寸快照 → 新尺寸测量布局（content
临时恢复可见）→ 新快照 → 无缝替换。整个重排区间在 EDT 同步执行，无中间重绘。

## 7. 阴影：预烘焙而非实时高斯

`PopupShadow` 是 Core Animation 层阴影的软件渲染近似：阴影纹理**预烘焙**成
BufferedImage，paint 期仅做贴图 + 多边形渐变 alpha 通道，不做实时高斯模糊
（实时高斯在纯 Java 2D 下每帧成本不可接受）。阴影随弹层 bounds 九宫格拉伸，
圆角半径与弹层一致。

## 8. 不变式清单（selfCheck 钉）

| 不变式 | 断言方式 |
|---|---|
| 默认 POPUP 层落 POPUP_LAYER(300)；registerGlobal(TOOL) 落 350 | `JLayeredPane.getLayer` 真实层值比对（审核 F8 回归钉） |
| Esc 回收弹层（getParent() == null） | 全局 KeyEvent 投递后轮询 |
| 模态卡激活 → 挂 glass pane；纯遮罩不升；失活回落 | mountHost 四态断言（2026-11-04） |
| removeNotify 级联中不动组件树 | teardown 路径后 getParent 保持 |
| 关闭后无残留：全局监听出栈、快照 flush | 各关闭路径后逐一断言 |
| 并发叠层：Toast 常驻栈顶不阻塞 Esc | 栈顶跳过非交互弹层（二审归档修复） |

## 9. 小结

AnimatedPopup 的复杂度全部来自三个 Swing 结构性约束：glass pane 盖住
layered pane（→ 挂载面决策）、removeNotify 级联不可打断（→ 栈判别器分路）、
重量级窗口混合模式不可控（→ 轻量绘制 + 受控降级）。每一条不变式背后都有
一个可复核的实测案例。理解这层，就理解了全库 27 个弹层组件的公共行为。
