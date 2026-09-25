# P3·UI 大数据探针实施计划（AstSelect/AstTree）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `framework/UiLargeBench`（AstSelect 500/2k/10k 选项与 AstTree 1k/10k 节点的构建/打开/筛选/绘制/内存探针）+ 实测运行 + `docs/benchmarks/ui-large.md` 报告（数据决定窗口化/懒加载是否立项）。

**Architecture:** 独立手动 runner（BenchRunner 保持稳定）；显示场景真窗驱动（弹层打开照 AstPopover/AstContextMenu selfCheck 先例）；计时 Median of N 或单发（一次性场景）；超时 60s/场景记 aborted:timeout（超时即数据）；heap 口径 gc×2 指示性。

**Tech Stack:** Java 8 Swing；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-ui-large-probe-design.md`（§2 场景与守卫为裁决；§3 报告结构）

## Global Constraints

- 零新依赖、JDK 8；一个新文件 `src/org/swelement/framework/UiLargeBench.java`；零脚本改动（手动 runner 惯例）。
- 弹层打开照 AstContextMenu/AstPopover selfCheck 先例（EDT + 真窗 + finally 收起 + dispose）；**收尾强制收起弹层防 JVM 挂住**。
- 正确性守卫（选项数/节点数）响亮断言；场景超时 60s 记 aborted:timeout（超时即数据）。
- heap 口径 gc×2 指示性——报告带限定。
- 无参 main 直接跑全套；JSON + 控制台双输出。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`。

## File Structure

- Create: `src/org/swelement/framework/UiLargeBench.java`（T1）
- Create: `docs/benchmarks/ui-large.md`（T2 报告，含实测数据）

---

### Task 1: UiLargeBench 探针

**Files:**
- Create: `src/org/swelement/framework/UiLargeBench.java`

**Interfaces:**
- Produces:
  - `main`：全场景跑批 + JSON/控制台输出
  - 场景键（spec §2）：select.build.{500,2k,10k} / select.open.10k / select.filter.10k / select.mem.mb / tree.build.10k / tree.expandAll.10k / tree.paint

- [ ] **Step 1: 实现探针（场景与守卫=规格）**

要点：
1. AstSelect 场景：`new AstSelect(false, true)` + 选项注入方式照组件页/源码现场 API（`rebuildList` 为私有——公开注入口现场核对， AstSelect(String[] labels) 构造 L383 存在则用之）；弹层打开 = 真窗 + EDT 触发（点击 field 或 show API 现场对齐）→ 有界轮询等弹层可见 → 整帧 BufferedImage 绘制计时。
2. filter 场景：对 filter 输入框 `setText("物")` + 触发（现场：document listener/caret update 现场对齐）→ 计时 rebuildList+重绘。
3. AstTree 场景：`new AstTree.TreeNode("root")` + 100×100 addChild → `new AstTree(root)` → expandAll（现场 API）→ 整帧绘制计时。
4. heap：gc×2 前后差值（指示性）。
5. 守卫：选项数/节点数响亮断言。
6. headless 守卫：全部场景标记 skipped:headless。
7. 每场景 60s 超时盒（超时记 aborted:timeout——超时即数据，正是探针要量化的症状）。

- [ ] **Step 2: 运行验证（GREEN）**

`java -cp out org.swelement.framework.UiLargeBench`（真机显示环境）→ JSON 产出 + 全场景数据（或 aborted:timeout——若 10k 档超时即为发现，如实记录）。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/framework/UiLargeBench.java
git commit -m "feat(bench): UiLargeBench——AstSelect/AstTree 大数据探针（阶段三）"
```

---

### Task 2: 实测运行 + 报告

**Files:**
- Create: `docs/benchmarks/ui-large.md`

- [ ] **Step 1: 实测**——连跑 2 轮（稳定性对照）。

- [ ] **Step 2: 报告 `docs/benchmarks/ui-large.md`**（spec §3 结构）：环境表、场景数据表（两轮）、结论（Select 需窗口化/远程搜索立项？Tree 可接受？）、heap 限定、单轮/两轮说明、建议（数据驱动，含"可接受"选项；若 Select 10k 超时/秒级——即窗口化立项依据，报告须给出方向：弹层虚拟行渲染 vs 选项上限+远程搜索）。

- [ ] **Step 3: 提交**

```bash
git add docs/benchmarks/ui-large.md
git commit -m "docs(bench): UI 大数据探针报告——Select/Tree 瓶颈定位与立项建议（阶段三）"
```

（benchmark-ui-large.json 不入库——运行产物。）

## 验收标准

1. 探针七场景齐 + 正确性守卫响亮 + headless/超时口径。
2. 报告两轮数据 + 数据驱动结论（含"可接受"选项）。
3. 零脚本改动；触及文件限定（T1：探针；T2：报告 md）。
