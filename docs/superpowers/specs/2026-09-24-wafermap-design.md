# AstWaferMap 晶圆图设计（P2-A）

日期：2026-09-24
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-A（阶段二首项；需求基线 spec §2.1）
范围裁定：V1 = 单 wafer 完整能力（die 网格/圆形轮廓裁剪/notch/类别着色/hover 气泡）；**双 map 叠加比对模式 V2 立项**（roadmap 所列，工作量独立）。

## 1. 目标

硅片厂身份性组件：die 级晶圆图——矩形 die 网格内接于圆形晶圆轮廓、notch/flat 缺口标记、离散类别着色（pass/fail/edge…）、die 悬停气泡（坐标+类别）。

## 2. 数据模型 `chart/WaferMapData`（HeatmapData 同范式：final、防御性拷贝、unmodifiable）

```java
WaferMapData(int rows, int cols, int[][] codes)   // codes[r][c] = 类别码；-1 = 无 die（不绘制）
int getRows()/getCols(); int getCode(int r, int c)
void setCategory(int code, String label, java.awt.Color color)   // 类别注册（label/color 可后调）
String categoryLabel(int code); Color categoryColor(int code)    // 未注册码 → 灰（theme 无关的兜底色由组件层定）
```

- 校验：rows/cols ≥ 1；codes 矩形且尺寸匹配；码 < -1 → IAE（消息附 r/c/值）。
- **内建默认类别**（码固定，业务可 override 颜色/标签）：1=PASS（success 系）、2=FAIL（danger 系）、3=EDGE（中性灰系）——默认色在组件层按主题 token 取（数据层不持色，色由组件按码映射，保持 chart/ 零 UI 依赖）。
  - 修正：数据层存 label/color 会引入 java.awt.Color 到 chart/（HeatmapData 无色）——**裁定：类别注册表放组件层**（AstWaferMap.setCategory(code,label,color)），数据层纯码矩阵。默认注册：1=PASS/success、2=FAIL/danger、3=EDGE/borderBase，业务可覆盖。
- 未注册码的 die：按"未注册"兜底灰绘制 + hover 显示 "code=N"。

## 3. 组件 `ui/AstWaferMap`（extends AstDisplayComponent，自绘）

- **几何**：组件取 min(w,h) 内接圆为晶圆轮廓（留 margin）；die 网格以圆心对称铺放；**die 有效性判据 = die 中心落在圆内**（行业惯例），圆外不画；圆轮廓 = borderBase 1.5px 圆环压在 die 之上。
- **notch/flat**：`setNotch(NotchType {NONE, NOTCH, FLAT}, Orientation {N,S,E,W})`，默认 S+NOTCH。NOTCH = 轮廓上 V 形缺口（实底填充遮断圆环）；FLAT = 平边弦切。
- **着色**：die 矩形按类别色填充 + 1px die 间隙（格线感）；未注册码兜底灰；NONE(-1) 不画。
- **hover 气泡**（AstTimeline 静态 AnimatedPopup+balloon 先例）：die 上悬停 → 气泡显示 `die (r,c)` + 类别 label；移出消散。300ms 延时（AstTooltip.SHOW_DELAY_MS 同源）+ 有界轮询自检 + 周期重派发（Timeline 稳定后口径）。
- **主题**：全部色走 token（category 覆盖色除外——业务数据语义，同图表色板口径）；双主题 selfCheck。
- **不做（V2+）**：双 map 叠加比对、连续值 ColorScale 模式、die 点击选中/多选、defect 点叠加、Edge exclusion 环参数、SVG 导出。
- die 坐标系约定：当前为左上起 0 基 (row, col)；与探针台/notch 相对的 die 地址换算由业务侧负责（V2 文档化）。
- 自定义 hover 文本（当前固定为 die 坐标 + 类别 label）。

## 4. 自检方案

- WaferMapData：矩形校验、码界校验（IAE 附 r/c/值）、防御性拷贝（外部改数组不影响）、unmodifiable 读。
- 组件像素：圆心 die 状态色墨迹；对角角落（圆外）无 die 墨迹；notch 缺口在 S 方位轮廓处有墨迹断口；FLAT 平边直线墨迹；未注册码兜底灰在位；hover 气泡文本（有界轮询，Timeline 教训）；对比度（各状态色 vs fillBlank ≥3:1 非文本，双主题）。

## 5. 构建集成

两个新文件 → build.bat/run-checks.bat 各插两项，标签 /129→/130（WaferMapData）→/131（AstWaferMap），字节安全 python 重编号。
