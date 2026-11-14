# Wafer Map 晶圆图

硅片厂身份组件：矩形 die 网格内接于圆形晶圆轮廓——die 有效性判据为 **die 中心落在圆内**
（行业惯例），圆外不画（墨迹裁剪到晶圆内）；圆轮廓为 borderBase 系派生墨 1.5px 圆环，压在
die 之上；notch（V 形缺口）/flat（弦切平底）支持 N/S/E/W 四方位（默认 S + NOTCH）；
离散类别着色（默认 1=PASS、2=FAIL、3=EDGE，业务可覆盖）；die 悬停气泡显示
`die (r,c) · 类别标签`（未注册码显示 `code=N`，比对模式追加「基线: X」行），时序纪律与
AstTimeline/AstTooltip 先例一致；比对模式（`setCompareAgainst`）基线差分高亮——同码 die
降饱和、异码 die 描边、悬停显示双侧值（见下文「比对模式」）。

```java
import org.swelement.chart.WaferMapData;
import org.swelement.ui.AstWaferMap;

// die 码矩阵：-1 = 无 die（NONE，不绘制）；0 及以上 = 类别码
int[][] codes = {
        {-1, 1, 1, 1, -1},
        { 1, 2, 1, 1,  1},
        { 1, 1, 1, 2,  1},
        { 1, 3, 1, 1,  1},
        {-1, 1, 1, 1, -1}};
WaferMapData wafer = new WaferMapData(5, 5, codes);

AstWaferMap waferMap = new AstWaferMap();
waferMap.setWaferData(wafer);
waferMap.setNotch(AstWaferMap.NotchType.NOTCH, AstWaferMap.Orientation.S);
```

## WaferMapData 方法

| 方法 | 说明 |
|---|---|
| `WaferMapData(int rows, int cols, int[][] codes)` | 构造（rows/cols ≥ 1、codes 矩形且尺寸匹配、码 ≥ -1，否则抛 IllegalArgumentException，消息附越界值/行号；构造深拷贝入参） |
| `getRows()` / `getCols()` | 行数/列数 |
| `getCode(int r, int c)` | 取 die 码（-1 = 无 die；越界抛 IndexOutOfBoundsException，消息附 r/c） |
| `codesCopy()` | 码矩阵深拷贝（独立副本，外部改动互不影响） |

## AstWaferMap 方法

| 方法 | 说明 |
|---|---|
| `AstWaferMap()` | 构造（默认注册 PASS/FAIL/EDGE，默认 notch = S + NOTCH） |
| `setWaferData(WaferMapData)` | 设置数据（null 抛 IllegalArgumentException；换数据收起悬停气泡；新数据尺寸与比对基线不符 → 自动退出比对） |
| `getWaferData()` | 当前数据 |
| `setCompareAgainst(WaferMapData)` | 进入比对模式：基线差分高亮（rows/cols 与当前数据不符抛 IllegalArgumentException，消息附值；null = 退出比对） |
| `clearCompareAgainst()` | 退出比对模式（未在比对中为幂等空操作） |
| `isCompareMode()` | 是否处于比对模式（已设非 null 基线） |
| `setNotch(NotchType, Orientation)` | 缺口：`NotchType {NONE, NOTCH, FLAT}` × `Orientation {N, S, E, W}`（任一为 null 抛 IllegalArgumentException） |
| `setCategory(int code, String label, Color color)` | 类别注册/覆盖（code ≥ 0，-1 为 NONE 保留码；label/color 非 null） |
| `resetCategories()` | 恢复默认类别 1=PASS、2=FAIL、3=EDGE |
| `categoryLabel(int code)` / `categoryColor(int code)` | 类别标签（未注册码 → `code=N`）/ 填充色（默认类别按主题 token 派生非文本 3:1 墨，随主题切换重解析） |
| `isDieHover()` | 是否有 die 悬停气泡在显示（自检/测试用） |

## 类别覆盖与恢复

默认三类别色按主题 token（success/danger/borderBase 系）经 `ensureContrast` 派生
非文本 3:1 墨——浅色主题原 token 对 fillBlank 仅 2.25/2.90/约 1.2:1，与 P1-D① 参考线
派生墨同口径；业务覆盖色为数据语义，不做主题派生与对比度断言。

```java
import java.awt.Color;
import org.swelement.chart.WaferMapData;
import org.swelement.ui.AstWaferMap;

AstWaferMap waferMap = new AstWaferMap();
waferMap.setWaferData(new WaferMapData(5, 5, new int[][]{
        {-1, 1, 1, 1, -1}, {1, 2, 1, 1, 1}, {1, 1, 1, 2, 1},
        {1, 3, 1, 1, 1}, {-1, 1, 1, 1, -1}}));
// 未注册码 die 按兜底灰绘制，悬停显示 code=N；注册后按业务色绘制并显示 label
waferMap.setCategory(4, "HOLD", new Color(0xE6A23C));
waferMap.resetCategories(); // 恢复 PASS/FAIL/EDGE 默认（色回主题派生）
```

## 与表格联动（业务侧）

晶圆图按批次维度的联动（AstTable 选中批次 → 加载该批次 die 码矩阵 → `setWaferData`
刷新）属业务侧组装：组件只消费不可变的 `WaferMapData` 码矩阵，不监听表格事件；
配合 `AstTable` 行选中回调在业务代码里重建数据并调用 `setWaferData` 即可（换数据时
组件自动收起旧悬停气泡并重绘）。

## 比对模式

`setCompareAgainst` 以基线数据做逐 die 差分高亮（MES 两批次对比/返工前后场景）；基线与当前
数据相互独立（不要求同一实例），rows/cols 必须与当前数据一致（不符抛 IllegalArgumentException，
消息附 `baseline=Rx C` 与 `data=Rx C` 值）；传 null 或 `clearCompareAgainst()` 退出比对。

```java
import org.swelement.chart.WaferMapData;
import org.swelement.ui.AstWaferMap;

// MES 两批次对比：本批次 wafer 与基线批次 baseline 逐 die 差分
int[][] nowCodes = {
        {-1, 1, 1, 1, -1}, {1, 2, 1, 1, 1}, {1, 1, 1, 2, 1},
        {1, 3, 1, 1, 1}, {-1, 1, 1, 1, -1}};
int[][] baseCodes = {
        {-1, 1, 1, 1, -1}, {1, 1, 1, 1, 1}, {1, 1, 1, 1, 1},
        {1, 3, 1, 1, 1}, {-1, 1, 1, 1, -1}};
WaferMapData wafer = new WaferMapData(5, 5, nowCodes);
WaferMapData baseline = new WaferMapData(5, 5, baseCodes);

AstWaferMap waferMap = new AstWaferMap();
waferMap.setWaferData(wafer);
waferMap.setCompareAgainst(baseline); // 进入比对（isCompareMode() = true）
waferMap.clearCompareAgainst();       // 退出比对（渲染逐像素还原）
```

渲染语义（叠加式，不改几何——die 有效性判据/网格线/圆环/notch 照常；比对关渲染与未比对
逐像素一致）：

- **同码 die**（基线码 = 当前码，含双 NONE 不画）：按类别色 **35% alpha 降饱和**（低存在感）。
- **异码 die**（基线码 ≠ 当前码，含基线 NONE/当前非 NONE 或反向）：当前类别色**全彩 +
  2px danger 派生墨描边**（非文本 3:1，双主题达标）。
- **基线有 die/当前无 die**（移除差异）：仅描边高亮，无填充；移除差异 die（当前无 die/
  基线有）**不响应悬停**（当前无 die 可锚定，气泡不出现）。
- **tooltip**：比对模式气泡追加第二行「基线: X」（X = 基线类别 label，未注册码显示 `code=N`）；
  基线无 die 的 tooltip 基线行显示 `code=-1`（数据模型 NONE 哨兵）。
- **自动退出**：`setWaferData` 新数据尺寸（rows/cols）与基线不符 → 自动退出比对
  （`isCompareMode()` 变 false，基线丢弃）。

## V1 边界

比对模式已入 V1（2026-09-26-wafer-compare spec §1 范围裁定，见上文「比对模式」节）；以下
仍不在 V1 范围（spec §4）：连续值 ColorScale 模式、双 map 同屏、差分统计（新增/修复计数
角标）、业务语义差分（新增失效 vs 修复需类别语义）、比对模式下 die 点击选择、die 点击
选中/多选、defect 点叠加、Edge exclusion 环参数、SVG 导出。

自检：`java -ea -cp out org.swelement.ui.AstWaferMap`（数据模型另见 `java -ea -cp out org.swelement.chart.WaferMapData`）

## 点击事件（W6 批次 B）

`addDieClickListener(BiConsumer<Integer, Integer>)` / `removeDieClickListener(...)`：
mouseReleased 左键、无拖拽（<4px）单击命中已绘制 die 时回调 `accept(row, col)`；命中几何
与 hover 气泡同 `dieAt`——圆外 / NONE / 未装数据不派发。A5 持有纪律：弱引用多播——匿名
lambda 无外部引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.WaferMapData;
import org.swelement.ui.AstWaferMap;

WaferMapData wafer = new WaferMapData(3, 3, new int[][]{
        {-1, 1, -1}, {1, 2, 1}, {-1, 1, -1}});
AstWaferMap map = new AstWaferMap();
map.setWaferData(wafer);
final java.util.function.BiConsumer<Integer, Integer> onDie =
        new java.util.function.BiConsumer<Integer, Integer>() {
    public void accept(Integer row, Integer col) {
        System.out.println("命中 die [行 " + row + ", 列 " + col + "]");
    }
};
map.addDieClickListener(onDie);   // onDie 须保持外部引用（A5 弱引用纪律）
```

## 类别计数与良率读回（W11）

`getCategoryCounts()`：code → die 数快照（读时派生，LinkedHashMap 出现序；NONE 无 die 槽
不计入；防御性副本）；`getYield()`：良率 ∈ [0,1]（code 1 = PASS 默认类别口径；无数据 0.0）。

```java
import org.swelement.ui.AstWaferMap;
import org.swelement.chart.WaferMapData;

AstWaferMap wm = new AstWaferMap();
wm.setWaferData(new WaferMapData(2, 2, new int[][]{ { 1, 1 }, { 1, 2 } }));
java.util.Map<Integer, Integer> counts = wm.getCategoryCounts();   // → {1=3, 2=1}
double yield = wm.getYield();                                       // → 0.75（3 PASS / 4 有效 die）
counts.clear();    // 防御性快照——不伤内部（再次 get 仍 {1=3, 2=1}）
```

## 增量更新（W7 批次 B）

`setDieCode(int row, int col, int code)` 单 die 增量改码（WaferMapData 不可变——
codesCopy 改格后整阵替换，走 `setWaferData` 同一路径：比对尺寸守卫 / 取消悬停 / 重绘
复用）：

- 类别计数为**读时派生**（组件无图例计数缓存），数据替换即完成等效重分桶；
- code ≥ `WaferMapData.NONE`（-1）：NONE = 摘除该 die；`code < -1` 抛 IAE；未装数据
  （未 setWaferData）抛 IAE；行列越界 IOOBE（消息附 r/c）。

```java
import org.swelement.chart.WaferMapData;
import org.swelement.ui.AstWaferMap;

AstWaferMap w = new AstWaferMap();
w.setWaferData(new WaferMapData(4, 4, new int[][]{
        {1, 1, 1, 1}, {1, 2, 1, 1}, {1, 1, 1, 1}, {1, 1, 1, 1}}));
w.setDieCode(1, 1, 1);                    // 缺陷 die 改良品：图例计数随数据重派生
w.setDieCode(0, 0, WaferMapData.NONE);    // NONE = 摘除该 die
```
