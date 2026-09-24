# 表格 10 万行基准探针设计（阶段三开局）

日期：2026-09-25
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` 阶段三虚拟化条目原文：「表格 10 万行级基准（BenchRunner 探针先行）」
范围裁定：本任务只做**测量**（探针 + 基准报告），虚拟化方案由报告数据驱动、另立项。不预设结论。

## 1. 目标

用数据回答"AstTable 在 10 万行下的真实瓶颈在哪"——为虚拟化（或其它优化）立项提供口径。测量不是猜测。

## 2. 探针设计（BenchRunner 扩展 `--large` 套件）

- **入口**：`java -cp out org.swelement.framework.BenchRunner --large`（向后兼容：无参 = 既有帧渲染套件不变）；输出 `benchmark-large.json`（独立文件，不覆写既有 `benchmark-results.json`——RESULTS map 每次运行独立）。
- **夹具**：100,000 行 × 8 列（批次号/晶圆号/工位/工序/状态/数量/时间戳/备注——MES 批次表口径；状态码取 4 值循环、数值取递增，过滤探针用命中约 10% 的子串）。
- **场景（每个独立计时，Median of N）**：
  1. `ingest.setRows`：setRows(100k) 全量灌入（首灌）。
  2. `sort.leaf0`：setSort 升序（100k 全量排序一次）。
  3. `filter.substring10pct`：setFilter 命中约 10% 子串。
  4. `filter.clear`：clearFilter。
  5. `viewport.frame@50k`：视口滚至第 5 万行处的整帧渲染 Median（**关键问题：现内核是否 O(视口)**）。
  6. `viewport.frame@random×10`：随机跳行渲染（Median）。
  7. `export.csv`：P1-C① exportCsv 全表（验证线性口径声明）。
  8. `heap.delta`：GC 后堆增量（灌入前后各一次 Full GC——指示性，非精确；javadoc/报告声明口径）。
- **正确性守卫**：过滤后可见行数断言（~10%±1%）、排序后首行断言（探针自证数据口径，防止测了空表）。
- 真实渲染需显示环境（既有 BenchRunner 同口径）；headless 下场景 5/6/7 自动跳过并在 JSON 标记 `"skipped":"headless"`。

## 3. 基准报告（`docs/benchmarks/table-100k.md`，本轮真正交付物）

- 环境（机器/JDK/OS）、七场景数据表、与 20 行帧基准的对比、**瓶颈定位结论**（哪个场景超线性/不可接受）、对虚拟化立项的建议（是否需要/在哪一层/预期收益）。
- 若数据表明现状已可接受（例如视口帧已 O(视口)、灌入 <3s）——**如实报告并建议降级/放弃虚拟化**（数据驱动，不预设立场）。

## 4. 明确不做

虚拟化/优化实现本身（另立项）、Select/Tree 探针（各自立项时先行）、CI 集成（手动 runner 惯例）。

## 5. 构建集成

零新文件（扩展 BenchRunner）；BenchRunner 不在 build.bat/run-checks.bat 门禁清单（手动 runner 惯例）——零脚本改动。
