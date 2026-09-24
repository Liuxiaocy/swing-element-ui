# 阶段三开局：表格 10 万行基准探针实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** BenchRunner 扩展 `--large` 套件（100k 行 × 8 列七场景探针）+ 实测运行 + `docs/benchmarks/table-100k.md` 基准报告（瓶颈定位与虚拟化立项建议——数据驱动，不预设立场）。

**Architecture:** BenchRunner 既有基建复用（WARMUP/MEASURE/record/JSON 写入），加套件开关；渲染场景需显示环境（既有同口径），headless 自动跳过并标记。

**Tech Stack:** Java 8 Swing；零新文件（扩展 BenchRunner）、零新依赖。

**Spec:** `docs/superpowers/specs/2026-09-24-bench-large-table-design.md`（§2 场景清单与正确性守卫为裁决；§3 报告结构）

## Global Constraints

- 零新文件、零新依赖；只改 `src/org/swelement/framework/BenchRunner.java`（+ 新增报告 md）；BenchRunner 不在两脚本门禁清单——零脚本改动。
- 向后兼容：无 `--large` 参数时既有帧套件与 `benchmark-results.json` 输出**逐字节行为不变**。
- 计时口径：Median of N（N 现场定：一次性场景 N=3，帧场景 N=30）；一次性场景（ingest/sort/export）每次前重置状态（重建表或还原），防"首次含 JIT、后续吃缓存"失真——具体口径报告说明。
- 场景间正确性守卫（过滤行数/排序首行）断言失败 → 响亮失败，不出具报告。
- 内存口径声明：`System.gc()` ×2 + used heap 差值，指示性非精确——报告必须带此限定。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`。

## File Structure

- Modify: `src/org/swelement/framework/BenchRunner.java`（T1）
- Create: `docs/benchmarks/table-100k.md`（T2 报告，含实测数据）

---

### Task 1: BenchRunner `--large` 套件

**Files:**
- Modify: `src/org/swelement/framework/BenchRunner.java`

**Interfaces:**
- Produces:
  - `BenchRunner --large`：七场景（ingest.setRows / sort.leaf0 / filter.substring10pct / filter.clear / viewport.frame@50k / viewport.frame@random / export.csv）+ heap.delta → `benchmark-large.json`
  - 无参路径行为不变（既有三场景 + 原 JSON 文件）

- [ ] **Step 1: 实现套件开关与夹具**

要点：
1. args 解析加 `--large`；runScenes 分派 `--large ? runLargeScenes() : runFrameScenes()`（既有 runScenes 主体改名 runFrameScenes，逐字搬移不改行为）；JSON 输出文件 `--large ? benchmark-large.json : benchmark-results.json`。
2. 夹具：100k × 8 列（列名/口径照 spec §2；MES 批次表语义——批次号 `L%07d`、状态 4 值循环、过滤子串选命中 ~10% 的模式）。
3. 七场景计时（一次性场景 N=3 且每轮重建/还原状态；帧场景 N=30）；正确性守卫断言（过滤可见行数、排序首行）。
4. heap.delta：`System.gc()` ×2 → used → 灌入 → `System.gc()` ×2 → used → 差值 MB。
5. headless：渲染/export 场景检测 `GraphicsEnvironment.isHeadless()` → JSON 场景值写 `"skipped:headless"` 字符串（record 泛化为 Object 值）。

- [ ] **Step 2: 快速循环**——小规模冒烟（临时把夹具行数调 1k 跑通七场景）后还原 100k。

- [ ] **Step 3: 提交**

```bash
git add src/org/swelement/framework/BenchRunner.java
git commit -m "feat(bench): BenchRunner --large 套件——100k 行七场景探针（阶段三开局）"
```

---

### Task 2: 实测运行 + 基准报告

**Files:**
- Create: `docs/benchmarks/table-100k.md`

- [ ] **Step 1: 实测**——`java -cp out org.swelement.framework.BenchRunner --large`（显示环境）；连跑 2 轮对比稳定性。

- [ ] **Step 2: 撰写 `docs/benchmarks/table-100k.md`**（spec §3 结构）：
1. 环境（机/JDK/OS/内存）；2. 七场景数据表（两轮）；3. 与 20 行帧基准对比；4. 瓶颈定位结论（超线性场景点名）；5. 虚拟化立项建议（需要/哪一层/预期收益，或降级建议——数据驱动）；6. heap 口径限定。

- [ ] **Step 3: 提交**

```bash
git add docs/benchmarks/table-100k.md
git commit -m "docs(bench): 表格 10 万行基准报告——瓶颈定位与虚拟化立项建议（阶段三开局）"
```

（benchmark-large.json 不入库——运行产物，照 benchmark-results.json 惯例；确认 .gitignore 惯例后处置。）

## 验收标准

1. 无参路径行为不变；`--large` 七场景齐 + 正确性守卫 + headless 跳过标记。
2. 报告含两轮实测数据与结论；建议数据驱动（含"放弃虚拟化"选项）。
3. 零脚本改动；触及文件限定（BenchRunner + 报告 md）。
