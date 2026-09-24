# Wafer Map 晶圆图

硅片厂身份组件：矩形 die 网格内接于圆形晶圆轮廓——die 有效性判据为 **die 中心落在圆内**
（行业惯例），圆外不画（墨迹裁剪到晶圆内）；圆轮廓为 borderBase 系派生墨 1.5px 圆环，压在
die 之上；notch（V 形缺口）/flat（弦切平底）支持 N/S/E/W 四方位（默认 S + NOTCH）；
离散类别着色（默认 1=PASS、2=FAIL、3=EDGE，业务可覆盖）；die 悬停气泡显示
`die (r,c) · 类别标签`（未注册码显示 `code=N`），时序纪律与 AstTimeline/AstTooltip 先例一致。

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
| `setWaferData(WaferMapData)` | 设置数据（null 抛 IllegalArgumentException；换数据收起悬停气泡） |
| `getWaferData()` | 当前数据 |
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

## V1 边界

以下能力不在 V1 范围（spec §3）：双 map 叠加比对模式、连续值 ColorScale 模式、
die 点击选中/多选、defect 点叠加、Edge exclusion 环参数、SVG 导出。

自检：`java -ea -cp out org.swelement.ui.AstWaferMap`（数据模型另见 `java -ea -cp out org.swelement.chart.WaferMapData`）
