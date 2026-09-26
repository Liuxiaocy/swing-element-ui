# AstWaferMap 比对模式实施计划（V2 备忘池·P2-A V2 首项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** AstWaferMap 比对高亮——setCompareAgainst 基线差分：同码降饱和 35% alpha、异码全彩 + danger 描边、tooltip 双侧值。

**Architecture:** 组件级比对叠加（baseline 引用 + 渲染分支），非破坏既有路径（关比对 = 逐像素基线）；tooltip 复用既有气泡加行；尺寸校验 IAE 附值；setWaferData 换数据尺寸不符自动退比对。

**Tech Stack:** Java 8 Swing；零新依赖、零新文件（AstWaferMap 单文件）。

**Spec:** `docs/superpowers/specs/2026-09-26-wafer-compare-design.md`（§2-5；降饱和/描边/自动退出口径为其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有 140 项不回退（非比对模式逐像素基线——P2-A 的 samePixels 式验证）。
- 色口径：danger 描边 = ensureContrast(danger, fillBlank, 3.0) 派生墨（P2-A ringInk 同式可复用/共存）；降饱和同码 die = 类别色 35% alpha（P2-A paint 已有 alpha 基建——现场对齐）。
- 对比度断言：danger 描边 vs fillBlank ≥3:1 双主题；降饱和 die 为背景性存在不做断言（spec §3 口径）。
- tooltip 复用既有 AnimatedPopup 气泡（比对行追加）。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/ui/AstWaferMap.java`（T1）
- Modify: `docs/components/wafermap.md`、`CHANGELOG.md`（T2）

---

### Task 1: 比对模式实现 + selfCheck 扩展

**Files:**
- Modify: `src/org/swelement/ui/AstWaferMap.java`

**Interfaces:**
- Produces:
  - `public void setCompareAgainst(WaferMapData baseline)`（尺寸不匹配 IAE 附值；null = 退出比对）
  - `public void clearCompareAgainst()`
  - `public boolean isCompareMode()`

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：setCompareAgainst 尺寸不匹配 IAE；比对开——异码 die 描边墨迹 + 同码 die 降饱和；比对关——基线逐像素一致。现实现无 → **RED**（编译失败"找不到符号 setCompareAgainst"）。

- [ ] **Step 2: 实现（GREEN）**

1. `baseline` 字段 + setCompareAgainst（rows/cols 校验 IAE 附值；null → clear）+ clearCompareAgainst + isCompareMode。
2. 渲染分支：die 循环内若 isCompareMode——同码（含双 NONE）→ 类别色 35% alpha；异码 → 全彩 + 2px danger 派生墨描边；基线 NONE/当前非 NONE 或反向 = 异码。
3. setWaferData：新数据尺寸与基线不符 → 自动 clearCompareAgainst（javadoc 声明）。
4. tooltip：比对模式下行追加「基线: X」段（X = 基线类别 label 或 code=N）。
5. selfCheck：
   - ⑴ 尺寸不匹配 IAE 附值
   - ⑵ 比对开像素：异码 die 描边墨（danger 系）+ 全彩；同码 die 降饱和（墨迹弱于全彩对照——同 die 关比对 vs 开比对的墨量对照）
   - ⑶ 双 NONE 不画（对照）
   - ⑷ 比对关：逐像素与基线一致（samePixels 式）
   - ⑸ tooltip 含「基线:」段
   - ⑹ danger 描边 vs fillBlank ≥3:1 双主题
   - ⑺ setWaferData 尺寸不符自动退比对（isCompareMode false）

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstWaferMap.java
git commit -m "feat(wafer): 比对模式——基线差分降饱和/异码描边/双侧 tooltip（V2）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/wafermap.md`、`CHANGELOG.md`

- [ ] **Step 1: wafermap.md** 追加「比对模式」节：setCompareAgainst 片段（可编译；两批次对比 MES 场景）、渲染语义（降饱和/描边/NONE 组合/自动退出）、V1 边界更新（比对模式入 V1；连续值 ColorScale/双 map 同屏/业务语义差分仍 V2+）。
- [ ] **Step 2: CHANGELOG**：

```markdown
- Wafer Map 比对模式（V2）：AstWaferMap 新增 setCompareAgainst——基线差分可视化（同码 die 降饱和、异码 die 全彩 + danger 描边、悬停显示基线值），尺寸不符自动退出比对。既有用法零变化（默认关闭）。连续值 ColorScale/双 map 同屏 V2+。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add docs/components/wafermap.md CHANGELOG.md
git commit -m "docs(wafer): 比对模式组件页节与 CHANGELOG 条目（V2）"
```

## 验收标准（整计划）

1. 比对开关/尺寸校验/自动退出断言全绿；像素断言（描边/降饱和/双 NONE/基线一致）。
2. tooltip 双侧值；danger 描边双主题 ≥3:1。
3. build.bat/run-checks.bat 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定。
