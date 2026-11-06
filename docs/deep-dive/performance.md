# 性能工程：分配归零、memo 体系与可复核基准

> 本文汇总全库的性能工程实践。Swing 性能问题的表现形式几乎总是「paint 热
> 路径上的分配与重算」，因此这里的手段有高度一致性：**把每帧不变的东西
> 算一次存起来，把每帧必变的东西压到 O(1)**。所有结论有 bench（tools/
> benchmarks/ 五份 JSON 基线）或 selfCheck 计数断言背书。

## 1. 三级缓存体系

### 1.1 ensureContrastMemo：值键 LRU（全局）

paint 期最广热点是对比度派生迭代（最坏 40 步 × 每步 Math.pow）。缓存键
是**值编码**而非 Color 引用（ARGB 位模式 + 阈值位模式）——引用键在合成
参照面每帧新建实例的场合永不命中。LRU 128：双主题 × 语义色 × 参照面 ×
阈值的组合是有限小集，满载 < 6KB。（详见《主题公式》§2.3）

### 1.2 行级单行 memo（AstTableCore）

`rowBackground(viewRow)` 键 = (viewRow, selected, hover) 三元组，命中
一次返回 bg / ink / effBg 三个派生值；`invalidateRowColorMemo()` 在
refresh/filter/setStripe/自定义色写入等结构变化点显式失效。**批三墨色
族与自定义行色都选「写时失效」而非「扩键」**：每格三键比较已是最小，
新维度走写路径失效更便宜。

### 1.3 离屏缓存面（图表族）

背景网格 / 轴 / 类目带等静态图元进入离屏缓存面，键失效才重绘（AstChart
分层渲染注释）。配合 N2-2 行闪示的「闪示集 + 渐隐系数」——只闪过的行
参与重绘，静态内容不被连带。

## 2. 分配归零案例

| 案例 | 手段 | 效果 |
|---|---|---|
| 共享 cell renderer | 每格 new DefaultTableCellRenderer → 共享单例（30 行×12 列 ≈ 360 分配/帧归零） | AstTableCore:181 注释实证 |
| 树缩进 Border 按深度共享 | `TREE_CELL_BORDERS[depth]` 惰性扩长 | 逐帧零分配 |
| 动画通道惰性注册 | perf2-lazy：未交互组件零通道（AstCheckbox 构造 3 通道，首次 setSelected 补第 4） | selfCheck 逐字钉 |
| Timer 合并 | coalesce=true + nanoTime 相位（详见《动画引擎》§2） | 拥堵时 EDT 回调 6→1 |
| 增量 append | ChartData.append 经 Series 包私有尾部追加（免每系列 new double[N+1] 全量重建） | O(N)→O(1) |

方法论：**分配归零的顺序永远是「先测量确认热点，再消灭分配点」**——
ensureContrast 的 Math.pow 热点、360 个 renderer 垃圾，都是先有证据
（注释里的算式）才有修复。

## 3. 基准与告警

`tools/benchmarks/` 五份 JSON 基线（benchmark-ui-large / large /
memory-probe 等）。CI 侧 `perf-baseline.yml` 定时跑 UiLargeBench +
BenchRunner --large，与基线比对**超 2× 阈值告警**（非硬失败——runner
性能有波动，阈值收紧是后续选项）。基线入库 = 性能回归与代码回归同门禁。

## 4. 已知边界（诚实清单）

- `Animator.setAnimationsEnabled(false)` 对运行中的过渡不是即时打断
  （tick 门控仅覆盖循环模式）——框架级共性，收口点在 AnimationClock
- Timer 频率 10ms 是 EDT 友好与流畅度的折中；60fps 追帧不是目标
  （桌面工具场景 30-60ms 帧间隔已流畅）
- ensureContrastMemo 是进程级缓存，多主题高频热切的极端场景未做分主题
  隔离（LRU 淘汰自然覆盖）

## 5. 性能审查的固定清单

1. paint 路径有分配吗？（new Color / new 对象 / 装箱）
2. 有每帧重算的纯函数吗？（→ memo，键是「值」不是「引用」）
3. 循环动画有出层停表吗？（→ removeNotify 纪律）
4. 新增覆盖层有失效点吗？（→ 写时 invalidate）
5. 结论有 bench/计数断言吗？（→ 没有证据的优化是猜测）
