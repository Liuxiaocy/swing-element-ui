# AstSelect 弹层窗口化 + 实时筛选设计（阶段三·P3-③）

日期：2026-09-25
状态：生效中
来源：`docs/benchmarks/ui-large.md`（P3-② 探针：open.10k ~196-205ms/筛选 ~149ms → 窗口化立项依据成立）+ 附加缺陷（筛选输入无 document listener，键入不实时过滤——与 Element filterable 语义偏差，本轮一并修复）
范围裁定：V1 = 弹层虚拟行渲染（仅可见窗口实例化组件）+ 实时筛选；不做：远程搜索、选项数上限、键盘导航（现状本无，V2 正交增量）、多选标签区改造。

## 1. 目标

AstSelect 10k 选项可用：打开/筛选/滚动全链数百 ms 内（探针基线 196-205/149ms），并修复筛选实时性缺陷。

## 2. 机制（数据通路重构）

1. **entries 数据通路**：`rebuildList(filter)` 改为两段——
   - 数据段：O(n) 过滤扫描产出 `entries` 列表（GROUP/OPTION 标记 + 引用），**零组件创建**；
   - 布局段：总高 = Σ 条目高（OPTION=ROW_H=32；GROUP=titleBand 现场口径）；`optionList` 转 null 布局手动定位，preferred = 总高（滚动条由既有 optionScroll AS_NEEDED 机制接管）。
2. **窗口化布局**：`optionScroll.getViewport()` 加 ChangeListener + 弹层打开/筛选变更时 → `layoutWindow()`：仅实例化/定位与视口相交的条目（±ROW_H 缓冲），越窗组件移除。**结构性不变量：弹层打开后 optionList 子组件数 ≤ 可见条目数 + 缓冲**（selfCheck 断言——万级选项下组件数恒小）。
3. **实时筛选（缺陷修复）**：`field.getDocument()` 加 DocumentListener → `rebuildList(field.getText())`（窗口化后 rebuild 便宜，无需去抖——V1 同步；javadoc 声明）。
4. **交互保持**：OptionRow 点击选择/多选勾选/分组标题视觉/"无匹配数据"空态——行为不变；空态为单 label 直接放置（非窗口化）。
5. **已知现状澄清**：选项无键盘导航（现状，仅 ESC 关闭）——窗口化不改变该现状（V2 正交）。

## 3. 自检方案（结构性 + 行为）

- **窗口化不变量（新增核心）**：10,000 选项弹层打开后 `optionList.getComponentCount() ≤ MAX_VISIBLE_ROWS + 缓冲`（结构性断言——百万选项下组件数恒小）。
- 实时筛选：弹层开 → `setText("物")`（不重开弹层）→ 可见首行 label 变为匹配项（document listener 生效实证）。
- 滚动换窗：viewport 滚至中段 → 子组件对应中段条目（label 抽检）。
- 交互回归：点击选择/多选勾选/空态/组标题——既有 selfCheck 断言不回退（适配窗口化后的可见子组件口径，报告说明）。
- UiLargeBench 前后对照（T2 复跑）：open.10k/filter.10k 数字进报告与 CHANGELOG。

## 4. 明确不做（V2+）

键盘导航（↑↓/Enter 选择——与窗口化正交，V2 增量）、远程搜索、选项数上限、子组件池复用优化（每窗重建组件——10k 下 V1 可接受，探针复跑验证）、多选标签区性能。

## 5. 构建集成

零新文件（改 AstSelect.java）；build.bat/run-checks.bat 无脚本改动；i18n 零新增（"无匹配数据"为既有文案——**勘案：该文案本轮一并迁 AstMessages 键 `select.nomatch`？裁定：不迁**——迁移属 P1-E 后续批次，保持本窗口化轮单一关注点，javadoc/spec 标注）。
