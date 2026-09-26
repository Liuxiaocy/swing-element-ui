# 实时数据 API——ChartData 滑动窗口追加 设计+实施计划（合并文档）

日期：2026-09-27
状态：生效中
来源：收官盘点六大类之「实时数据基础设施」具体化——MES 监控屏（温度/压力/流量趋势）流式采样刚需。
**并行批约束：仅触及 `src/org/swelement/chart/ChartData.java` + `src/org/swelement/ui/AstLineChart.java` + `docs/components/linechart.md` + `CHANGELOG.md`；不碰其他文件（并行批 B 为纯设计文档，零交叠）。**

## 1. 目标与非目标

业务以固定节拍追加采样点（类目名=时间戳），图表窗口滑动、旧点裁剪、曲线经既有 tween
平滑过渡——组件零新概念，纯数据层 API。

**非目标（V1 边界）**：库内不做采样定时器/节流（业务侧控制节拍，文档建议 30-50ms 批量）；
不做 XYSeries（散点）流式 API（按需追加）；不做内存预分配环形缓冲（规模 V1 以窗口上限兜底）。

## 2. API（ChartData 增量，既有签名零改动）

```java
/** 追加一个采样点：类目名入 categories 尾部，values[i] 追加到第 i 系列
 *  （values.length 必须等于 seriesList.size()，否则 IAE 附值；无系列 → IAE 附值）。
 *  追加后超窗裁剪（§3）并 fireChanged()（既有监听链驱动图表 tween+repaint）。 */
public void append(String category, double... values)
/** 滑动窗口上限（>0）；0 = 无限制（默认，现状）。setWindowSize 触发即时裁剪 +
 *  fireChanged（仅确有裁剪时）。负值 IAE 附值。 */
public void setWindowSize(int max)
public int getWindowSize()
```

## 3. 滑动窗口语义

- 裁剪口径：`categories.size() > windowSize` 时移除**最早** `size - windowSize` 个——
  categories 同步移除，每系列值经既有 `Series.setValues(Arrays.copyOfRange(...))` 重建
  （overrideColor/visible 天然保留，Series 零改动）。
- 每次append 至多裁一批（先追加后裁剪）；窗口对齐 = 保留最新 windowSize 个。
- clearRows/setRows 语义不变（窗口上限持续生效于后续 append）。

## 4. 图表侧（AstLineChart）

- 预期**零逻辑改动**：append 走 fireChanged → 既有 dataChanged → tweenFrom 捕获 →
  repaint。索引平移时 tween 按下标插值 → 曲线整体平滑左移（实时跟随效果天然获得）。
- 自检补实时场景断言（§5-3）：连续 append 中渲染不崩、窗口类目数恒 ≤ 上限、
  zoomStart/EndIndex 窗口随 count 平移、hover 陈旧索引防御路径不崩。
- dataZoom 组合：窗口滑动时缩略窗口跟随 count（既有按 count 计算的口径不变，文档注明
  「锁定窗口请先关闭缩放」——V1 口径）。

## 5. 自检门禁（TDD）

1. **模型级**：append 基本流（类目/各系列值/触发监听计数）；values 长度不匹配 IAE 附值；
   无系列 IAE；窗口裁剪正确性（超窗 N 个→保留最新）；setWindowSize 即时裁剪 + 仅裁剪时
   fire；负值 IAE；clearRows 后窗口语义保持。
2. **往返一致性**：append 100 次 @窗口 30 → categories==30 且每系列 values==30 且内容
   = 第 70..99 个采样。
3. **图表级**：连续 append 中 30 次渲染不崩（含 hover 悬停态）；窗口上限下
   lastPlotRect 几何稳定；dataZoom 开启 + append 组合不崩。
4. 既有 141 项零回退。

## 6. 任务分解

### Task 1: ChartData append/setWindowSize + 模型自检
- [ ] RED：§5-1/2。GREEN：三方法 + 裁剪 + fire 链。build.bat → 0。
- [ ] 提交 `feat(chart): ChartData 滑动窗口追加（实时数据 API）`

### Task 2: 图表实时场景自检 + 文档
- [ ] RED：§5-3。GREEN：AstLineChart selfCheck 实时节 + linechart.md「实时数据」节
  （可编译片段：定时器节拍 + append + 窗口示例）+ CHANGELOG 条目。
- [ ] build.bat → 0。提交 `feat(chart): 折线实时跟随场景自检与组件页（实时数据 API）`
