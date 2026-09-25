# I-MR 联图实施计划（SPC V2 首项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** SpcStatistics 增 D3/D4 + mrLimits；AstControlChart 增 setShowMr（主图下方 MR 副图：极差柱 + UCL 线，共享 x）。

**Architecture:** 统计层两常量一方法（既有签名零改动）；组件层 showMr 开关切换双段布局（主图 ~70% 高 + MR 副图 ~22%），副图共享主图 x 映射（类目带中心一致），仅追加绘制不碰主图通路。

**Tech Stack:** Java 8 Swing；零新依赖、零新文件（两文件改造）。

**Spec:** `docs/superpowers/specs/2026-09-26-mr-chart-design.md`（§2-5；副图布局与 σ̂=0 口径为其裁决）

## Global Constraints

- 零新文件、零脚本改动（两组件已在清单）；既有 137+3=140 项断言不回退（showMr=false 布局逐像素一致）。
- 统计公式：D3=0.0、D4=3.267（n=2 具名常量+注释）；mrLimits 返回 {LCL, UCL}；校验复用既有私有 finite 校验；σ̂=0/MR̄=0 → {0,0}（javadoc 声明，对齐 P3-④ 裁定）。
- 组件色 token：MR 柱 primary 派生墨、UCL 线 danger 派生墨（AstControlChart 既有 helper 复用）；对比度双主题。
- 交互回归：showMr=false 既有断言全绿；showMr=true 主图能力（hover/判异/角标/参考线）照常。
- IAE 消息附违规值；每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/chart/SpcStatistics.java`、`src/org/swelement/ui/AstControlChart.java`（T1）
- Modify: `docs/components/controlchart.md`、`CHANGELOG.md`（T2）

---

### Task 1: SpcStatistics 增量 + AstControlChart MR 副图

**Files:**
- Modify: `src/org/swelement/chart/SpcStatistics.java`、`src/org/swelement/ui/AstControlChart.java`

**Interfaces:**
- Produces:
  - `public static final double D3`、`D4`；`public static double[] mrLimits(double[] v)` → {LCL, UCL}
  - `public void setShowMr(boolean b)` / `public boolean isShowMr()`

- [ ] **Step 1: RED（断言先行）**

selfCheck 追加：mrLimits 手算精确断言（样例 MR̄=1.25 → UCL=1.25×3.267）；组件 showMr 断言（默认 false；true 后副图柱墨迹在位/UCL 线在位/false 时与基线一致）。现实现无 → **RED**（T1 编译失败"找不到符号 mrLimits"；T2 组件断言编译失败）。

- [ ] **Step 2: 实现（GREEN）**

1. SpcStatistics：D3/D4 具名常量（javadoc 注明 n=2 移动极差系数；对齐既有 D2 注释风格）+ mrLimits（内部 movingRanges → mean → {D3×MR̄, D4×MR̄}；复用既有校验）。
2. AstControlChart：`showMr` 字段 + setShowMr/isShowMr（repaint）；paintPlot 布局分支——showMr 时主 plot 高 = 原×0.70，MR 副 plot = 间隙后余下区域；MR 数据 = movingRanges(samples)（长度 n−1，第 i 柱对应类目 i 与 i+1 之间——**裁定：第 i 个 MR 值绘制在类目 i+1 中心**（行业惯例 MR_i=x_i−x_{i−1} 归属后点），首柱（类目 0）无，javadoc 声明）；MR 值域 0..max(UCL_MR, MR 极值)±5%，柱宽与主柱一致；UCL 虚线 + 右端 "MR UCL" caption；副图右下 "MR" 标注；全部画在既有 clip/纪律内（create/dispose）。
3. selfCheck：mrLimits 手算（1e-9）；σ̂=0 → {0,0}；IAE；组件 showMr 像素断言（MR 柱/UCL 线/标注）+ false 基线一致 + showMr=true 下主图判异点/角标照常。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/chart/SpcStatistics.java src/org/swelement/ui/AstControlChart.java
git commit -m "feat(spc): I-MR 联图——SpcStatistics D3/D4+mrLimits 与 MR 副图（SPC V2）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/controlchart.md`、`CHANGELOG.md`

- [ ] **Step 1: controlchart.md** 追加「I-MR 联图」节：setShowMr(true) 片段（可编译）、布局说明（共享 x、MR_i 归属类目 i+1）、V1 边界（MR 判异/hover/X̄-R V2+）。
- [ ] **Step 2: CHANGELOG**：

```markdown
- I-MR 联图（SPC V2）：AstControlChart 新增 setShowMr——主图下方 MR 副图（移动极差柱 + D4 控制上限线，共享类目轴，MR_i 归属类目 i+1）；SpcStatistics 补 D3/D4 系数与 mrLimits（σ̂=0 容忍口径对齐）。既有用法零变化（默认关闭）。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add docs/components/controlchart.md CHANGELOG.md
git commit -m "docs(spc): I-MR 联图组件页节与 CHANGELOG 条目（SPC V2）"
```

## 验收标准（整计划）

1. mrLimits 手算精确（1e-9）+ σ̂=0 容忍 + IAE；D3/D4 具名常量。
2. 组件 showMr 像素断言 + false 基线逐像素一致 + 主图能力照常。
3. build.bat/run-checks.bat 全绿（组件页片段真实编译）；零脚本改动。
4. 每任务一提交，触及文件限定（T1：两 Java；T2：两 docs）。
