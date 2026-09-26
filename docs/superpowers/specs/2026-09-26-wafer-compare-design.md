# AstWaferMap 比对模式设计（V2 备忘池·P2-A V2 首项）

日期：2026-09-26
状态：生效中
来源：P2-A spec §3 V2 备注「比对模式」+ 终审建议「业务侧可用两次 codesCopy() 自行差分——本立项将其一等公民化」
范围裁定：V1 = 组件级比对高亮（基线差分：同码降饱和 / 异码全彩 + danger 描边 + 基线 tooltip）；**不做**：连续值 ColorScale、双 map 同屏、差分统计角标、业务语义级差分（新增失效/修复——需类别语义知识，V2+ 随业务）。

## 1. 目标

晶圆比对：当前 map 与基线 map 的逐 die 差异可视化——同码 die 降饱和、异码 die 高亮描边、悬停显示两侧值。MES 场景：两批次/返工前后对比。

## 2. 机制

### 2.1 组件 API（AstWaferMap 增量）

```java
public void setCompareAgainst(WaferMapData baseline)  // 基线（尺寸/形状须一致——rows/cols 不匹配 IAE 附值；null = 退出比对）
public void clearCompareAgainst()
public boolean isCompareMode()
```

### 2.2 渲染（比对模式叠加，非破坏既有）

- **同码 die**（baseline 码 == 当前码，含双 NONE）：按当前类别色 **35% alpha 降饱和**绘制（低存在感）。
- **异码 die**：当前类别色全彩 + **2px danger 派生墨描边**（高亮差异）。
- **NONE 组合**：双 NONE 不画；基线 NONE/当前非 NONE（或反向）= 异码（描边高亮）。
- **tooltip**：比对模式下行追加「基线: <基线类别 label 或 code=N>」。
- **notch/圆环/网格**：照常（比对不改几何）。
- **非比对模式**：渲染与基线逐像素一致（既有断言全绿保障）。

### 2.3 数据口径

- 基线与当前 data 相互独立（不要求同一实例）；尺寸 rows/cols 必须一致（IAE 附值）；setWaferData 换数据时若新数据尺寸与基线不一致 → 基线自动退出比对（javadoc 声明）。

## 3. 自检方案

- 尺寸不匹配 IAE；null 退出；setWaferData 尺寸不符自动退比对。
- 像素：比对开——同码 die 降饱和（35% alpha 墨迹）、异码 die 全彩 + danger 描边、双 NONE 不画；比对关——基线逐像素一致。
- tooltip：比对行含「基线:」段；非比对无。
- 对比度：danger 描边 vs fillBlank ≥3:1 双主题（降饱和同码 die 为背景性存在，非文本/关键图形——报告说明口径）。

## 4. 明确不做（V2+）

连续值 ColorScale、双 map 同屏、差分统计（新增/修复计数角标）、业务语义差分（新增失效 vs 修复需类别语义）、比对模式下的 die 点击选择。

## 5. 构建集成

零新文件（AstWaferMap 单文件）；脚本无改动。
