# AstSelect/AstTree 大数据探针设计（阶段三·数据驱动续）

日期：2026-09-25
状态：生效中
来源：阶段三虚拟化条目（Select 大列表窗口化/远程搜索、Tree 懒加载——探针先行，P3 开局同款纪律）
范围裁定：本任务只做**测量**（探针 + 报告）；窗口化/懒加载/远程搜索由数据决定是否立项。不预设立场。

## 1. 目标

量化 AstSelect（万级选项下拉）与 AstTree（万级节点树）的真实成本——数据决定是否立项优化。

**已知结构性风险（探针验证对象）**：AstSelect 弹层 `optionList = new JPanel()`——选项为**真实子组件全量添加**（非虚拟列表），选项数线性增加子组件数；AstTree 为自绘静态树（可能仅绘展开可见节点——结构上或天然窗口化，探针验证）。

## 2. 探针设计（`framework/UiLargeBench.java`，手动 runner 惯例，独立于 BenchRunner 保持其稳定）

- 入口：`java -cp out org.swelement.framework.UiLargeBench`；输出 `benchmark-ui-large.json` + 控制台（未跟踪产物，不入库）。
- 需显示环境（弹层/真窗）；headless → 全场景标记 skipped。
- **AstSelect 场景**（filterable 单选，选项 `物料%06d` 等 MES 语义）：
  1. `select.build`：构造 + setOptions(500/2k/10k) 各测（含 rebuildList 全量添加）。
  2. `select.open`：真窗内打开弹层 → 首次整帧绘制 ms（10k 档）。
  3. `select.filter`：输入框键入 2 字符 → rebuildList + 重绘 ms（10k 档）。
  4. `select.mem`：10k 选项 heap 增量（gc×2 口径，指示性）。
- **AstTree 场景**：
  5. `tree.build`：10k 节点（100 根 × 100 子）构建 + 挂组件 ms。
  6. `tree.expandAll`：expandAll + 整帧绘制 ms。
  7. `tree.paint`：展开态整帧 Median of 30。
- 正确性守卫：选项数/节点数断言（防测空壳）；计时上限 60s/场景（超时记 aborted:timeout——即数据）。

## 3. 报告（`docs/benchmarks/ui-large.md`）

环境表、场景数据表（三档曲线）、结论（Select 需窗口化/远程搜索立项？Tree 天然窗口化可接受？）、heap 限定、建议（数据驱动，含"可接受"选项）。

## 4. 明确不做

窗口化/远程搜索/懒加载实现本身（另立项）、BenchRunner 改动、CI 集成。

## 5. 构建集成

一个新文件 `framework/UiLargeBench.java`（手动 runner，不在门禁清单——BenchRunner 同惯例）；零脚本改动。
