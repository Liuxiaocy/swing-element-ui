# P2-F PrintUtil 打印封装实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `framework.util.PrintUtil`——组件转可打印（适宽缩放 + 纵向分页切片，无头可测）+ `printComponent/printTable` 便捷入口（PrinterJob + 可选系统对话框，尺寸 finally 恢复）。

**Architecture:** 分页数学与绘制切片收敛在一个 `componentPrintable` 返回的 Printable 内（print(g, fmt, index) 内计算 scale/页高/页数，每页整绘+裁剪——正确性优先）；便捷入口包一层 PrinterJob 生命周期与尺寸恢复。分页核心以 BufferedImage + 自构 Paper 无头驱动自检（真实打印不在自检范围——spec §2）。

**Tech Stack:** Java 8 java.awt.print（PrinterJob/Printable/PageFormat/Paper）；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-printing-design.md`（§2-5；分页数学与无头自检口径为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；一个新文件 `src/org/swelement/framework/util/PrintUtil.java`；脚本挂项一次 /136→/137（python 字节安全重编号）。
- selfCheck 禁触真实 PrinterJob（无 OS 打印机）——仅 BufferedImage + 自构 Paper 驱动 Printable；墨迹断言用"非背景"判定（打印 Graphics 可能灰度化）。
- IAE 消息附违规值（house rule）；ChartExportUtil/TableExportUtil 同范式（final + 私有构造 + 中文线程约定 javadoc）。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/framework/util/PrintUtil.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /136→/137）
- Create: `docs/framework/printing.md`、Modify: `docs/framework/README.md`、`CHANGELOG.md`（T2）

---

### Task 1: PrintUtil + 脚本挂项（136→137）

**Files:**
- Create: `src/org/swelement/framework/util/PrintUtil.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces:
  - `public static java.awt.print.Printable componentPrintable(java.awt.Component c)`
  - `public static void printComponent(java.awt.Component c, String jobName, boolean showDialog)`
  - `public static void printTable(org.swelement.ui.AstTable table, String jobName, boolean showDialog)`
    （printTable = 临时置 preferred 全表尺寸 → printComponent → finally 恢复原尺寸）

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.framework.util.PrintUtil` → `ClassNotFoundException`。

- [ ] **Step 2: 实现 + selfCheck（GREEN；分页数学与无头驱动=规格）**

实现要点：
1. `componentPrintable`：创建时记录组件并临时 `setSize(getPreferredSize())`；返回 Printable：
   - `print(g, fmt, index)`：可打印宽 `iw = fmt.getImageableWidth()`、高 `ih`；`scale = Math.min(1.0, iw / fullW)`；页高（组件坐标）`sliceH = ih / scale`；页数 `pages = ⌈fullH / sliceH⌉`；`index ≥ pages` → `NO_SUCH_PAGE`。
   - 绘制：`g2.translate(fmt.getImageableX(), fmt.getImageableY())` → `g2.scale(scale, scale)` → `g2.translate(0, -index × sliceH)` → clip 本页切片 → 水平居中偏移（组件窄于可打印区时）→ `c.print(g2)`。
2. `printComponent`：PrinterJob.getPrinterJob → jobName → showDialog && job.printDialog() → 打印前 `setSize(preferred)` → job.setPrintable(componentPrintable(c), job.defaultPage()) → job.print() → finally 恢复组件原尺寸。`printTable` 同式（AstTable preferred 即全表）。
3. selfCheck（无头，BufferedImage 驱动）：
   - 夹具：JPanel 400×2000，顶部/中部/底部特征色块（非背景判定）。
   - 自构 Paper：300×500pt 可打印区（`paper.setImageableArea(36, 36, 300, 500)`）。
   - ① 页数断言：index 0..3 PAGE_EXISTS、4 NO_SUCH_PAGE。
   - ② 切片正确：page0 有顶部色块无底部；末页反之。
   - ③ 适宽缩放 0.75：色块横向落位 ±2px。
   - ④ 窄组件水平居中：左右留白对称。
   - ⑤ IAE 全套（null c/jobName、零尺寸）。
   - 自检入口需 `GraphicsEnvironment.isHeadless()` 守卫？**不需要**——BufferedImage/_printable_ 无头可用；便捷入口 printComponent 才碰 PrinterJob，selfCheck 不调用它（报告声明）。

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /136→/137 → `build.bat` → 0 → `run-checks.bat` → `ALL 137 CHECKS PASSED`**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/framework/util/PrintUtil.java build.bat run-checks.bat
git commit -m "feat(print): PrintUtil——组件适宽缩放/纵向分页切片可打印与便捷入口（P2-F）"
```

---

### Task 2: 框架文档页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/framework/printing.md`
- Modify: `docs/framework/README.md`、`CHANGELOG.md`

- [ ] **Step 1: `docs/framework/printing.md`**（照 P1-A 的 async-and-throttle.md 页结构）：printComponent/printTable 用法（travel card/全表打印片段，真实编译）、分页模型说明（适宽缩放/纵向切片/每页整绘+裁剪——大表性能 V2）、V1 边界（无预览/页眉页脚/横向便捷 API/PDF；冻结带按普通列渲染声明）、无头自检口径。

- [ ] **Step 2: README.md 索引行**：

```markdown
- [打印](printing.md) - PrintUtil 组件打印、表格分页、travel card/全表输出
```

- [ ] **Step 3: CHANGELOG**（[未发布]）：

```markdown
- 打印封装（P2-F）：新增 framework.util.PrintUtil——组件适宽缩放 + 纵向分页切片可打印（无头可测），printComponent/printTable 便捷入口（PrinterJob + 可选系统对话框，尺寸 finally 恢复）。自检 136→137 项。打印预览/页眉页脚/PDF V2。
```

- [ ] **Step 4: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 5: 提交**

```bash
git add docs/framework/printing.md docs/framework/README.md CHANGELOG.md
git commit -m "docs(framework): 打印使用页与 CHANGELOG 条目（P2-F）"
```

## 验收标准（整计划）

1. 分页数学全断言（页数/切片/缩放/居中）；IAE 全套。
2. 便捷入口尺寸 finally 恢复（代码审阅级——真实打印不在自检范围，spec §2）。
3. 脚本 136→137 推进一致；`build.bat`/`run-checks.bat` 全绿（文档页片段真实编译）。
4. 每任务一提交，触及文件限定。
