# P2-B 甘特图（只读版）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `chart/GanttBar` + `chart/GanttData`（资源行×时间块数据类）+ `ui/AstGantt`（只读甘特：标签列/时间轴/色块条/当前线/hover 气泡）。

**Architecture:** 数据类 WaferMapData/HeatmapData 范式（final/防御拷贝/零 UI 依赖，颜色在组件层类别注册表——默认标签为空，业务 setCategory 注册）；组件 extends AstDisplayComponent 自绘（P2-A 先例），hover 走 AstTimeline/AstWaferMap 静态气泡先例（有界轮询+周期重派发+收尾防挂）；时间轴 LinearScale 均分刻度 + 时长自适应格式化（静态方法可单测）。

**Tech Stack:** Java 8 Swing / java.time；零新依赖、三个新文件（GanttBar/GanttData/AstGantt）。

**Spec:** `docs/superpowers/specs/2026-09-24-gantt-design.md`（§2-5；格式自适应与类别口径为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8（java.time 可用）；三新文件；两脚本挂项 /131→/132（T1）→/133（T2），python 字节安全重编号。
- 组件色全 token；类别派生墨 ≥3:1 双主题 assertContrast（P2-A 口径；默认标签为空——通用组件不预置中文业务词）。
- hover 等待一律有界轮询（25ms 步进）+ 周期重派发（~800ms）+ 收尾强制收起弹层（Timeline 教训，P2-A 已验证的同款镜像）；禁固定 sleep。
- GanttBar 校验消息附值（endMs ≤ startMs）；GanttData 行数不匹配附行号。
- 行号锚为 2026-09-24 快照（main@97cb728），现场对齐处报告说明。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T3 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/chart/GanttBar.java`、`src/org/swelement/chart/GanttData.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /131→/132）
- Create: `src/org/swelement/ui/AstGantt.java`（T2）
- Modify: `build.bat`、`run-checks.bat`（T2 挂项 /132→/133）
- Create: `docs/components/gantt.md`、Modify: `CHANGELOG.md`（T3）

---

### Task 1: GanttBar/GanttData + 脚本挂项（131→132）

**Files:**
- Create: `src/org/swelement/chart/GanttBar.java`、`src/org/swelement/chart/GanttData.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T2 消费的精确契约）:
  - `public GanttBar(long startMs, long endMs, String label, int category)`；`getStartMs()/getEndMs()/getLabel()/getCategory()`
  - `public GanttData(java.util.List<String> rowLabels, java.util.List<java.util.List<GanttBar>> rows)`
  - `getRowCount()/getRowLabel(int)/getBarCount(int)/getBar(int,int)/getTimeMin()/getTimeMax()`

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.chart.GanttData` → `ClassNotFoundException`。

- [ ] **Step 2: 实现两类 + selfCheck（GREEN；契约逐条断言）**

要点（WaferMapData/HeatmapData 范式）：
1. GanttBar：`endMs <= startMs` → IAE（消息附 start/end 值）；字段 final；label 可 null；零 UI 依赖。
2. GanttData：rowLabels 与 rows 尺寸匹配（IAE 附行号）；行内防御深拷贝（bar 不可变可直接存引用——GanttBar final ✓ 但 List 外层须拷贝）；`getTimeMin/Max` 遍历全部条（空数据返回 0/0，javadoc 注明）。
3. selfCheck：双向防御拷贝、尺寸不匹配 IAE、bar 时序 IAE 附值、空数据极值、单行单条最小样例。

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /131→/132 → build.bat → 0 → run-checks → ALL 132 PASSED**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/chart/GanttBar.java src/org/swelement/chart/GanttData.java build.bat run-checks.bat
git commit -m "feat(chart): GanttBar/GanttData——资源行时间块数据类（P2-B）"
```

---

### Task 2: AstGantt 组件 + 脚本挂项（132→133）

**Files:**
- Create: `src/org/swelement/ui/AstGantt.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Consumes: T1 GanttData/GanttBar；AstWaferMap/AstTimeline 气泡先例（AnimatedPopup+balloon，现场读）；主题 token。
- Produces:
  - `public AstGantt()`；`public void setGanttData(GanttData d)`（null → IAE）
  - `public void setCategory(int code, String label, Color color)` / `public void resetCategories()`（默认 1/2/3 色 primary/danger/borderBase 派生、**标签空**）
  - `public void setNowLine(Long ms)`（null 隐藏）
  - `public boolean isBarHover()`（selfCheck 用）

- [ ] **Step 1: RED**——不存在组件的 selfCheck 调用先行（编译失败）。

- [ ] **Step 2: 组件实现（核心算法规格；样式常量现场对齐 AstWaferMap/AstLineChart）**

1. 布局：标签列宽 = max(行标签宽) 上限 160（省略号）+ CELL_PAD；时间轴带 = caption 高 + spaceXs；行高 32。
2. 时间域：getTimeMin/Max ±5% 边距；x(ms) 线性映射到绘图区（[tmin,tmax] → [labelW, w]）。
3. 刻度：均分 5 段取整点 ms → 格式化（静态包私有 `formatTick(long ms, long spanMs)`：span ≤ 48h → `HH:mm`；≤ 90 天 → `MM-dd`；否则 `yyyy-MM-dd`——java.time，selfCheck 单测三档）。
4. 绘制序：底 → 行斑马（隔行 fillBase 淡化，现场 token）→ 色块条（类别派生墨，条上 label 省略号 textPrimary）→ 当前线（danger 派生墨 1px 纵贯行带区）→ 列分隔（标签列右缘 1px borderBase）。
5. hover：mouseMoved → 命中条（行 y + x 反算 ms ∈ [start,end]）→ 300ms 延时 → 气泡（`行标签 · 条标签` + 时间区间自适应格式）；移出/换条收旧；**自检等待有界轮询 + 周期重派发 + 收尾强制收起**（Timeline/P2-A 同款镜像）。
6. 对比度：默认/覆盖类别墨 vs fillBlank ≥3:1 双主题 assertContrast；条上 label textPrimary ≥4.5。

- [ ] **Step 3: selfCheck 像素断言（条目不可弱化）**

```java
        // P2-B：甘特图像素断言（两行三条夹具，epoch ms 用常量：BASE、BASE+2h、BASE+6h…）
        // ⑴ 条 x 映射：条起点/终点像素 ±2px 与 (start−tmin)/(tmax−tmin) 线性映射一致
        // ⑵ 标签列墨迹（行标签文本）与列右缘分隔线
        // ⑶ 当前线：setNowLine(中点) → 纵贯墨迹；置 null → 消失
        // ⑷ hover：合成 mouseMoved 于条 1 中心 → 有界轮询气泡挂载 → 文本含行标签与条标签与时间区间；
        //    移出 → 收起；**收尾强制收起弹层**
        // ⑸ 类别色 vs fillBlank ≥3:1 双主题；条上 label ≥4.5
        // ⑹ formatTick 三档：2h span → 含 ':'；30 天 span → 含 '-' 且 5 字符段；400 天 → 含年份 4 位
```

- [ ] **Step 4: 快速循环（GREEN）→ 脚本挂项 /132→/133 → `build.bat` → 0 → `run-checks.bat` → `ALL 133 CHECKS PASSED`**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstGantt.java build.bat run-checks.bat
git commit -m "feat(gantt): AstGantt 只读甘特——时间轴/状态色块/当前线/hover 气泡（P2-B）"
```

---

### Task 3: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/gantt.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 wafermap.md 结构；片段真实编译）：GanttBar/GanttData 构建、setCategory 注册（默认标签空说明）、setNowLine、V1 边界（拖拽/缩放平铺/依赖箭头 = V2；时间轴均分刻度非墙钟对齐刻度——V1 简化声明）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- AstGantt 只读甘特（P2-B）：新增 chart.GanttBar/GanttData 与 ui.AstGantt——资源行×时间轴、状态色块（类别注册表，派生墨 ≥3:1 双主题）、当前线、条悬停气泡（时长自适应时间刻度）。自检 131→133 项。拖拽调度/缩放平铺/依赖箭头 V2。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/gantt.md CHANGELOG.md
git commit -m "docs(gantt): 甘特图组件页与 CHANGELOG 条目（P2-B）"
```

## 验收标准（整计划）

1. 数据契约全断言（时序 IAE 附值/尺寸匹配/防御拷贝/空数据极值）。
2. 组件六条像素/行为断言在位；时间轴三档格式单测；hover 收尾不挂 JVM。
3. 脚本 131→132→133 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定。
