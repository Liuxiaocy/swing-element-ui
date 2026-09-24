# P2-A AstWaferMap 晶圆图实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `chart/WaferMapData`（die 码矩阵数据类）+ `ui/AstWaferMap`（晶圆图组件：圆形轮廓裁剪/notch/类别着色/hover 气泡）。

**Architecture:** 数据类照 HeatmapData 范式（final/防御拷贝/纯码矩阵零 UI 依赖）；组件 extends AstDisplayComponent 自绘（die 中心在圆内判据 + 圆环覆盖 + notch 缺口），hover 走 AstTimeline 静态气泡先例（AnimatedPopup + balloon，有界轮询自检）。类别注册表在组件层（默认 PASS/FAIL/EDGE 三类按主题 token，业务可覆盖）。

**Tech Stack:** Java 8 Swing / Graphics2D（Area/椭圆裁剪可选）；零新依赖、两个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-wafermap-design.md`（§2-5；V1 范围裁定与像素断言为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；两新文件 + 两脚本挂项（/129→/130（T1）→/131（T2）），python 字节安全重编号。
- 组件色全 token（PASS=success/FAIL=danger/EDGE=borderBase/兜底灰；业务覆盖色除外——数据语义同图表色板口径）；对比度断言双主题（die 色 vs fillBlank ≥3:1 非文本）。
- hover 气泡沿用 AstTimeline 先例（AnimatedPopup + balloon，收尾强制收起防 JVM 挂住——Timeline 教训在源码 795 行有注）；自检等待一律有界轮询（固定 sleep 禁令）。
- 行号锚为 2026-09-24 快照（main@513d8d7），现场对齐处须报告说明。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T3 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/chart/WaferMapData.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /129→/130）
- Create: `src/org/swelement/ui/AstWaferMap.java`（T2）
- Modify: `build.bat`、`run-checks.bat`（T2 挂项 /130→/131）
- Create: `docs/components/wafermap.md`、Modify: `CHANGELOG.md`（T3）

---

### Task 1: WaferMapData + 脚本挂项（129→130）

**Files:**
- Create: `src/org/swelement/chart/WaferMapData.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces（T2 消费的精确契约）:
  - `public WaferMapData(int rows, int cols, int[][] codes)`
  - `public int getRows()` / `getCols()` / `getCode(int r, int c)`
  - `public int[][] codesCopy()`（防御性拷贝副本）

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.chart.WaferMapData` → `ClassNotFoundException`。

- [ ] **Step 2: 实现 + selfCheck（GREEN）**

实现契约（HeatmapData 范式，selfCheck 逐条断言）：
1. 构造：rows/cols ≥ 1（IAE 附值）；codes 非 null、行数=rows、每列长度=cols（IAE 附 r）；码 < -1 → IAE（消息附 r/c/值）。
2. 构造时深拷贝入内；`codesCopy()` 返回独立副本（外部改原数组/副本互不影响——selfCheck 验证）。
3. `getCode` 越界 → IndexOutOfBoundsException（附 r/c）。
4. 零 UI 依赖（不 import java.awt）。

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /129→/130（python 命令同前轮）→ build.bat → 0 → run-checks → ALL 130 PASSED**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/chart/WaferMapData.java build.bat run-checks.bat
git commit -m "feat(chart): WaferMapData——die 码矩阵数据类（P2-A）"
```

---

### Task 2: AstWaferMap 组件 + 脚本挂项（130→131）

**Files:**
- Create: `src/org/swelement/ui/AstWaferMap.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Consumes: T1 WaferMapData；AstTimeline 气泡先例（AnimatedPopup+balloon，现场读 434-540 区）；主题 token。
- Produces:
  - `public AstWaferMap()`；`public void setWaferData(WaferMapData data)`（null → IAE）
  - `public void setCategory(int code, String label, Color color)` / `public void resetCategories()`（恢复 PASS/FAIL/EDGE 默认）
  - `public void setNotch(NotchType type, Orientation o)`（枚举内聚组件内；null → IAE）
  - `public boolean isDieHover()`（selfCheck 用）

- [ ] **Step 1: RED**——不存在组件的 selfCheck 调用先行（编译失败）。

- [ ] **Step 2: 实现（核心算法规格如下；样式常量现场对齐）**

1. 几何：`min(w,h) − 2×margin` 为直径，圆心居中；die 宽高 = 直径/cols、直径/rows（含共享间隙 GAP=1px）；die (r,c) 中心 = 圆心偏移计算；**中心在圆内 → 绘制**。
2. 绘制序：底（fillBlank）→ die 填充（类别色/兜底灰；NONE 不画）→ die 网格线（borderBase 1px，仅 die 区内）→ 晶圆圆环（borderBase 1.5px）→ notch 缺口（NOTCH：轮廓上 V 形底色楔形；FLAT：弦切平底）。
3. hover：mouseMoved → 命中 die（几何反算）→ 300ms 延时（AstTooltip.SHOW_DELAY_MS 同源）→ 气泡（die (r,c) + 类别 label）→ 移出/换 die 收旧；**自检等待用有界轮询 + 周期重派发（Timeline 稳定后口径），禁固定 sleep**。
4. 对比度：默认三类别色 vs fillBlank ≥3:1 双主题 assertContrast（业务覆盖色不做断言——数据语义口径）。

- [ ] **Step 3: selfCheck 像素断言（条目不可弱化）**

```java
        // P2-A：晶圆图像素断言（4×4 或 5×5 样例，中心 die PASS、边缘 FAIL/EDGE、角落 NONE）
        // ⑴ 圆心 die 状态色墨迹在位（精确色匹配，容差 ±10/通道）
        // ⑵ 对角角落（圆外 NONE 区）无 die 墨迹（底色判定）
        // ⑶ notch：S 方位轮廓顶部…（即圆最低点）有底色断口（对照 NONE 型无断口）
        // ⑷ 未注册码 die 兜底灰在位
        // ⑸ hover：合成 mouseMoved 于圆心 die → 有界轮询气泡挂载 → 气泡文本含 die 坐标与类别 label；
        //    移出 → 气泡收起；**收尾强制收起弹层（Timeline 教训：防 JVM 挂住）**
        // ⑹ 对比度三类别 vs fillBlank ≥3:1 双主题
```

- [ ] **Step 4: 快速循环（GREEN）→ 脚本挂项 /130→/131 → `build.bat` → 0 → `run-checks.bat` → `ALL 131 CHECKS PASSED`**

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/ui/AstWaferMap.java build.bat run-checks.bat
git commit -m "feat(wafer): AstWaferMap 晶圆图——圆形裁剪/notch/类别着色/hover 气泡（P2-A）"
```

---

### Task 3: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/wafermap.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照现有页结构；片段真实编译）：WaferMapData 构建（PASS/FAIL/EDGE 码样例）、setNotch、类别覆盖色、表格集成提示（与 AstTable 逐批次联动为业务侧）、V1 边界（比对模式/连续值 ColorScale/die 选中 = V2）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- Wafer Map 晶圆图（P2-A）：新增 chart.WaferMapData（die 码矩阵）与 ui.AstWaferMap——圆形轮廓裁剪（die 中心判据）、notch/flat 缺口（四方位）、PASS/FAIL/EDGE 默认类别 + 业务覆盖色、die 悬停气泡（键盘/时序纪律同库内先例）。自检 129→131 项。比对模式 V2。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/wafermap.md CHANGELOG.md
git commit -m "docs(wafer): 晶圆图组件页与 CHANGELOG 条目（P2-A）"
```

## 验收标准（整计划）

1. WaferMapData 数据契约全断言（矩形/码界/防御拷贝/越界）；零 UI 依赖。
2. 组件九条像素/行为断言在位；无 die 时渲染与基线一致（NONE 不画）；hover 收尾不挂 JVM。
3. 脚本 129→130→131 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定。
