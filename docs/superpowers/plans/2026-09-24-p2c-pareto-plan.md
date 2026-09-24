# P2-C AstParetoChart 帕累托图实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `ui/AstParetoChart`（降序柱 + 累积% 折线右轴 0-100% + 80% 线 + hover；自有文案经 P1-E AstMessages 三包新键）。

**Architecture:** extends AstChart 自治 paintPlot（AstControlChart 同款先例）：左轴频次 niceTicks、右轴固定 0-100%、降序柱（稳定排序）+ 柱顶中心累积连线 + 80% 虚线；i18n 键 `pareto.legend.count/cumulative`（三包 16→18 键，i18n 框架首个消费者）；hover 最近柱。

**Tech Stack:** Java 8 Swing；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-pareto-design.md`（§2-5；排序稳定性/右轴固定口径/V1 范围裁定为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；一个新文件 `src/org/swelement/ui/AstParetoChart.java`；i18n 三包各加 2 键（新键须先入 spec §5？spec §3 未列——**Ruling-1：键位追加归属 spec §5 构建集成节，本计划 Global Constraints 即权威载体**，键值如下）：
  - `pareto.legend.count`：zh `频次` / en `Frequency`
  - `pareto.legend.cumulative`：zh `累积%` / en `Cumulative %`
- 校验消息附违规值（house rule）：等长 IAE 附两长度、负值 IAE 附下标与值、null 附参数名。
- 组件色 token：柱 = primary 系派生墨（≥3:1）、累积线/80% 线 = danger 派生墨（P2-A dangerInk 同式）、标签 textPrimary 系（pickTextColorForBg 按 P2-B 先例）；双主题断言。
- 无 span 新增；画线/Graphics 纪律对齐 AstControlChart（同分支样板）。
- 脚本挂项一次 /133→/134（python 字节安全重编号）；每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/ui/AstParetoChart.java`（T1）
- Modify: `src/org/swelement/resources/messages.properties` / `messages_zh_CN.properties` / `messages_en.properties`（T1 尾部加 2 键）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /133→/134）
- Create: `docs/components/paretochart.md`、Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstParetoChart + i18n 键 + 脚本挂项（133→134）

**Files:**
- Create: `src/org/swelement/ui/AstParetoChart.java`
- Modify: `src/org/swelement/resources/messages*.properties`（×3）、`build.bat`、`run-checks.bat`

**Interfaces:**
- Consumes: `AstMessages.getFmt/get`（P1-E）；AstControlChart 先例（同分支样板：paintPlot 自治/dangerInk/离屏渲染助手式样）；`AstChart` 五抽象方法契约；`ChartData/Series` 构造；`LinearScale.niceTicks`。
- Produces:
  - `public AstParetoChart()`；`public void setParetoData(String[] names, double[] values)`（校验见下）
  - `public String[] getNames()` / `public double[] getValues()`（排序后副本）；`public double[] getCumulativePercents()`（升序累积 0-100，长度 n）
  - `public boolean isParetoHover()`（selfCheck 用）

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.ui.AstParetoChart` → `ClassNotFoundException`。

- [ ] **Step 2: 实现 + selfCheck（GREEN；语义规格）**

数据语义（spec §2）：
1. `setParetoData`：names/values null → IAE 附参数名；等长（IAE "names size X != values size Y"）；值 finite 且 ≥ 0（IAE "values[i] must be >= 0: values[2]=-3" 样式）；至少 1 项。
2. 稳定降序：同值保持调用序（按值降序的稳定排序——装箱索引排序或插入排序实现，selfCheck 同值序列断言显示顺序 = 调用序）。
3. 累积：`cum[i] = Σ_{j≤i} v_j / total × 100`（total=0 → 全 0）。

渲染要点（paintPlot 主链，AstControlChart 式样）：
1. 布局：左轴标注带（频次刻度宽）+ 右轴标注带（"100%" 最宽）+ 底部类目标签带；类目标签水平、超宽省略号。
2. 左轴：0 → max(values) ±5% 上边距，niceTicks；右轴：0-100 固定，刻度 {0,25,50,75,100}；两轴各自轴线 + 刻度文本（caption）。
3. 柱：排序后序位等宽（band = plotW/n，柱宽 = band×0.6 居中），高度按左轴；柱色 primary 派生墨（`ensureContrast(primary, fillBlank, 3.0)` 单点 helper）。
4. 累积线：柱顶中心（右轴映射）连线 danger 派生墨 2px + 数据点小圆；80% 线 = 右轴 80% 高度虚线（danger 派生墨 1px）+ 右端 "80%" 文本。
5. 图例/轴标注：左轴上方或图例位 `AstMessages.get("pareto.legend.count")`、右轴顶 `get("pareto.legend.cumulative")`（AstChart 标题/图例机制现场对齐——setAxisNames 若可用则用，否则 caption 直绘，报告说明）。
6. hover：最近柱（12px 阈值，AstControlChart 同款）→ HoverInfo（tipTitle=类目名；TipRow：频次值 / 占比% / 累积%）；isParetoHover。
7. 空数据/合计 0：绘图区空 + 累积全 0（80% 线仍画——线语义独立）。

selfCheck 断言（挂进组件 selfCheck；离屏渲染助手现场复用 AstControlChart 式样）：

```java
        // P2-C：帕累托图像素断言
        // ⑴ 排序降序：柱高单调不增（首柱墨迹高度 > 次柱 > 末柱，或像素基线对照）
        // ⑵ 同值稳定性：{5,5,3} + names{A,B,C} → hover/类目 x 序显示 A、B 在前（C 最后）
        // ⑶ 累积线：终点触右轴顶（100%）±2px；80% 线 y = 绘图区顶 + 20% 高度 ±2px
        // ⑷ 右轴刻度文本 "0"/"25"/"50"/"75"/"100" 在位（右缘区）
        // ⑸ hover tip 三要素（类目名/频次/累积%）+ isParetoHover；移出收
        // ⑹ 对比度：柱墨/累积线墨/80% 线 vs fillBlank ≥3:1、x 类目标签 ≥4.5（双主题）
        // ⑦ IAE 全套（null/不等长/负值附下标/空数组——数值语义单测也在数值断言内）
        // ⑻ i18n：get("pareto.legend.count") 非空且 ≠ key 本身（三包键已配）
```

- [ ] **Step 3: i18n 三包加键（每包 16→18 键，键集一致性保持）**

三文件尾部按既有格式追加（zh_CN 与基础包同值）：
`pareto.legend.count=频次` / `pareto.legend.count=Frequency`
`pareto.legend.cumulative=累积%` / `pareto.legend.cumulative=Cumulative %`

- [ ] **Step 4: 快速循环（GREEN）→ 脚本挂项 /133→/134 → `build.bat` → 0 → `run-checks.bat` → `ALL 134 CHECKS PASSED`**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstParetoChart.java src/org/swelement/resources/ build.bat run-checks.bat
git commit -m "feat(chart): AstParetoChart 帕累托图——降序柱/累积%右轴/80%线/i18n 键（P2-C）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/paretochart.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 controlchart.md 结构；片段真实编译）：setParetoData 示例（含同值稳定性说明）、V1 边界（通用双轴机制 V2、关键少数高亮 V2、多系列不支持）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- AstParetoChart 帕累托图（P2-C）：降序柱 + 累积%折线（右轴固定 0-100%）+ 80% 参考线 + hover 三要素；文案经 AstMessages 新键 pareto.legend.*（i18n 框架首个消费者，三包 16→18 键）。自检 133→134 项。通用双轴机制 V2 评估。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/paretochart.md CHANGELOG.md
git commit -m "docs(chart): 帕累托图组件页与 CHANGELOG 条目（P2-C）"
```

## 验收标准（整计划）

1. 数据语义全断言（稳定降序/累积/IAE 附值）；像素 ⑴-⑻ 全在位。
2. i18n 三包 18 键一致；组件文案经 AstMessages（EN 探针可断言英文值）。
3. 脚本 133→134 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定（T1：组件+三包+两脚本；T2：组件页+CHANGELOG）。
