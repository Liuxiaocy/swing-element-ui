# 批次 A 收尾清理（Wave 1）设计

- **日期**：2026-11-09
- **状态**：待审阅
- **来源**：A1-A5 五批终审遗留立案（①正确性+②健壮性+③测试钉+⑤工具，共 13 项；④视觉类/⑥非文字对比度专项留后续波）
- **分支**：`feat/a-cleanup-wave1`（自 main@b2094de）
- **性质**：修复方向均出自各批终审报告（探针实证/评审裁定），本 spec 为汇总固化——非新设计

## 1. 范围与验收（13 项）

### ① 正确性（3 项——用户可达）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| 1.1 | setSort/setPage 编辑器收口（排序/翻页时进行中编辑串行） | AstTable setSort:979 / setPage:1048 | 入口加 `closeEditSession(true)`（stop 优先——raw 键在排序/翻页下稳定，提交后编辑经键平移自然保持） | 编辑中排序→提交落原行非邻行（A4 终审探针场景复现为钉） |
| 1.2 | Cascader kbdLevel 键盘游标越界（回填/清空后列变少按方向键 IOOBE） | kbdLevel:156；columns.get(kbdLevel):460；入口守卫:450 | 列重建路径（refreshAfterBackfill/rebuildColumns 收口）钳制 kbdLevel ∈ [0, columns-1] 或 -1；moveKbd/backKbd 入口再守卫 | 三列选中→回填单列→方向键不抛且游标合法 |
| 1.3 | AstTableModel.moveRow 越界 AIOOBE（rowStatus/spans 平移无界取 map） | :429-439 两处 `map[key]` | 与 core 语义对齐：`k >= 0 && k < n ? map[k] : k`（越界键原样保留）；remapRawSet 同核 | setRowStatus(越界) 后 moveRow 不抛、平表行序正常（A4 终审探针场景为钉） |

### ② 健壮性/性能（3 项）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| 2.1 | setValueAt raw→桥行 O(n) 反查（2 万行批量 661ms） | applyProgrammaticEdit:2041 经 bridgeRowOfRaw:1928 | core 侧建 raw→桥行缓存（随 viewGen 代数判失效，桥缓存同款口径），批量 O(n) 总变 O(n) 单遍 | 2 万行×100 格循环 <100ms（性能钉，阈值宽松防 CI 抖动） |
| 2.2 | syncBridgeMap 竞态自愈加固 | AstTableBridgeModel:281-293（末尾重读 src.viewGen） | 入口捕获 `int gen = src.viewGen`，构建后写 `bridgeMapGen = gen`——构建期间并发变更使代数错位→下次读重建（零成本自愈） | 现有桥自检全绿；构造一个「构建期间 gen 变化」的测试较难——以注释+论证记录，断言常规路径回归 |
| 2.3 | 拖拽排序路径改调泛化 remap（顺带修复色层不平移+去重复） | core moveRowForDrag→remapKernelRawState:1746（旧版仅 4 层） | 拖拽改调 remapKernelStateForRemoval（置换映射无 -1 哨兵→丢弃分支不可达，行为等价）；色层（cellBg/rowBg/cellFg/rowFg）自此随拖拽平移；旧 remapKernelRawState/remapUndoStack 删除（唯一调用方迁走） | 拖拽既有用例零回归 + 色层随拖拽平移新钉（着色→拖动→色随行走） |

### ③ 测试钉补齐（6 项——各 ~10 行，零生产代码）

| # | 项 | 形态 |
|---|---|---|
| 3.1 | FloatField Tab 遍历钉 | A1 终审 deferred——T1 模板（FTP 推导）复制 |
| 3.2 | TextArea/InputNumber 点击装饰区钉 | A1 模板（锚点按钮先夺焦再点击） |
| 3.3 | FormDialog/FormDrawer focusLabel 行为断言 | 校验失败→首错字段获焦（isFocusOwner 断言内层）——计划「既有用例」落空的补钉 |
| 3.4 | Table 混合多键撤销单元整组丢弃直钉 | 一次粘贴跨删行+存活行→整组丢（变异「逐键过滤」该钉应红） |
| 3.5 | Table 多层级联直钉 | 三层树删顶层→全删（变异「不递归」该钉应红） |
| 3.6 | AstForm.reset() 端到端 | addField 初值→改值→reset→初值恢复（Cascader/DatePicker 字段各一） |

### ⑤ 工具（1 项）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| 5.1 | DocSnippetCheck 扩扫描 docs/api、docs/deep-dive | tools/DocSnippetCheck.java:66-67 | collectMd 增两目录；**fallout 修复**（api 页示例 A1/A4/A5 已手工编译过——预期近零；deep-dive 多摘录型走 FQCN 校验） | DocSnippetCheck OK（篇数增加）+ run-checks 全量绿 |

## 2. 不做（留后续波）

④ 一致性/视觉类：光标基类统一（需视觉轮）、16 文件 javadoc 示例清扫、AstPagination 存量登记、Cascader setSelectedPath 父级路径文档化、A3 两条微项；⑥ 非文字对比度专项。

## 3. 兼容性

全部为内部修复/测试/工具——零公开 API 变化、零行为变化（1.1/1.2/1.3 修的都是缺陷态：串行/IOOBE/AIOOBE 不属兼容承诺面；2.3 拖拽色层平移属缺陷修复方向——着色随行而非随位置是「状态属于行业务记录」既有口径的正确延伸，CHANGELOG 一句声明）。

## 4. 任务分组（4 个）

T1＝①三项+钉；T2＝②三项；T3＝③六钉（零生产代码）；T4＝⑤工具+fallout+run-checks 全量收口（含 CHANGELOG 一句：拖拽色层平移修复）。
