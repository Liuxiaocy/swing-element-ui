# 迁移指南

面向两类读者：**从 Element UI（Web）迁移到本库**的 Swing 团队，与**跨版本升级**本库的存量用户。

## 一、从 Element UI（Web）迁移：概念映射

| Element UI（Web） | swing-element-ui | 迁移要点 |
|---|---|---|
| `<el-button type="primary">` | `new AstButton(text, AstButton.PRIMARY, false)` | type/plain 走构造参数而非属性；`false` = 非 plain |
| `<el-input v-model>` | `new AstInput(placeholder)` + `addDocumentListener` 或自实现 `FormValueProvider` | 双向绑定改为取值器/监听器；配合 `AstForm` 走 `getFormValue()` |
| `<el-select multiple>` | `new AstSelect(true, filterable)` | 多选标签全量展示、宽度不足自动换行、高度自适应 |
| `<el-table :data>` | `new AstTable(AstTableColumn...)` + `addRow/addRows` | 列模型构造期声明；**2.0 语义**：单击替换选中、Ctrl/Cmd+单击 toggle、Shift 区间 |
| `<el-form :rules>` | `AstForm.addField(label, input, rules...)` | 规则为不可变对象（`RequiredRule`/`RangeRule`/`AsyncRule` 等），异步校验见 form 文档 |
| 事件 `@click` / `@change` | `addActionListener` / 各组件变化监听 | Java 8 匿名类风格；组件回调恒在 EDT |
| 主题 CSS 变量 | `ThemeManager.setCurrent("element-light"|"element-dark")` | 全组件即时重绘；间距/圆角/色板均为主题 token |
| i18n `vue-i18n` | `AstMessages.get("key")` / `getFmt("key", args...)` | 基础包（中文）+ 英文包两处同步，键集一致由自检断言；缺键返回键名并告警 |

**文本与尺寸**：控件高度走 `setSize(SizeTier.LARGE/DEFAULT/SMALL)`（40/32/28）；间距用 `Space` token（XS/SM/MD/LG/XL），不要手写像素。

**布局**：容器用 `AstContainer`（header/aside/main/footer 四区）或 `AstRow/AstColumn/AstSpace/AstGrid` 家族；不要对库组件 `setLayout(null)` 绝对定位。

## 一·五、1.0.0 → 1.1.0 升级要点

1.0.0 发布于 2026-09-04；1.1.0（2026-10-07）为组合层成型 + 复审加固版。**两处 BREAKING** 与若干收紧行为：

1. **〔BREAKING〕组合层 AstSkeleton 撤除（批八）**：`org.swelement.composite.AstSkeleton` 并入基础件
   `org.swelement.ui.AstSkeleton`（八型 Kind + SHIMMER/PULSE 双风格 + setActive 交叉淡化）。
   引用组合层类的代码改 import 即可（API 为两侧并集，`of(Kind, rows)`/`setKind`/`setRows` 全保留）。
2. **〔BREAKING〕AstRecordList.RecordLoader 签名扩参（批十一）**：`load(page, pageSize)` →
   `load(page, pageSize, Map<String,Object> filterParams)`——实现方加第三参（`setFilterParams` 快照直通）。
3. **AstTable.setRows 拒绝 null 单元格（批二十一）**：与 addRow 元素级校验对齐——原 null 格经编辑入撤销栈
   会 NPE 中断撤销；空值请传空串。`AstTransfer` 构造重复 key 现抛 IAE（原静默覆盖丢项）。
4. **AstAndonBoard/AstHandoverLog 重复实例去重/拒绝**：setCalls 按实例去重（原重复入列镜像双计）；
   HandoverLog setTodos/setEntries 重复实例抛 IAE。
5. **AstPagination 收缩回夹**：setTotal/setPageSize 后越界页号自动回夹末页（原停在越界空页）——
   依赖「停在越界页」的调用方需改为翻页事件驱动。
6. **exportTsv 流式化**：大数据集导出内存峰值约 4 倍→1 倍；输出文件字节不变（UTF-8 无 BOM、CRLF）。
7. **弹层生命周期收口（批二十一）**：AnimatedPopup 改懒入栈（从未展开的 DatePicker/Cascader/TreeSelect/
   Dropdown/ContextMenu/Notification/Gantt 不再被静态引用钉住——原实现构成缓慢泄漏）；AstDrawer 关闭后
   Esc 不再二次触发 onClosed。行为不变，但依赖「关后仍可 Esc」的代码需改。

## 二、跨版本升级（1.x → 1.0.0）

按影响面列出已申报的行为变化，升级前逐条核对：

1. **AstTable 2.0 选择语义**：单击从「toggle 累加」改为「替换选中」；多选需按住修饰键（**Windows/Linux = Ctrl、macOS = Cmd**——平台菜单快捷键掩码口径）。1.x 依赖单击累加的交互需改为 Ctrl/Cmd 语义或 `setSelectedRows`。
2. **AstTable 展开详情随数据清空**：`setRows/clearRows` 会清空展开集（1.x 不清，raw 键残留会错挂新数据）。依赖旧行为的代码需自行记录展开态。
3. **AstSelect 多选标签不再折叠 "+N"**：宽度不足自动换行多行、高度随行数自适应。依赖「高度恒定」的布局（如把 AstSelect 放进高度敏感容器）需改为随 preferred 高布局；选中导致的高度变化经 `AnimatedPopup.suppressNextInvokerResizeRelocate` 豁免，弹层保持打开。
4. **AstTraceabilityView 节点文案去类型后缀**：谱系节点不再拼 `[类型名]` 后缀，改为类型点 + 语义墨（`setNodeStyler` 通道）。自行拼接 `trace.kind.suffix` 的代码继续可用（键保留为工具件）。
5. **AstFilterBar SELECT 触发 onParamsChanged**：V1「SELECT 不触发」的缺口已补齐，SELECT 选中变化（含程序写值）会触发逐字段回调。依赖「SELECT 不回调」的守卫代码可删除。
6. **AstInputNumber 提交归一**：`setValue` 按 precision 归一（1.x 显示与取值可不一致）。
7. **Demo 收敛**：47 个独立 `*Demo` 类退役，全部演示收敛到 `org.swelement.demo.ComponentShowcase`；引用旧 Demo 类的脚本改用 Showcase（`--selfcheck` 参数对应原各 Demo 自检）。

## 三、工具链迁移

| 旧方式 | 新方式 |
|---|---|
| `run-checks.bat`（仅 Windows） | `python3 tools/run-checks.py --all`（三平台；含 JUnit 与 selfCheck 动态发现） |
| 无单测 | `test/` 目录 JUnit（`python3 tools/run-checks.py --junit`） |
| 新增组件自检手工登记清单 | `python3 tools/run-checks.py --discover` 自动核对（漏项当场补跑） |

## 四、Deprecated int 通道下线策略

九组件的旧 int 常量（如 `AstButton.PRIMARY`）与构造器/setter 目前以 `@Deprecated` 保留，
与枚举通道（`AstButton.Type.PRIMARY`）行为逐位一致。**下线计划：2.x major 版本移除。**

迁移方式：将 `new AstButton(text, AstButton.PRIMARY, false)` 改为
`new AstButton(text, AstButton.Type.PRIMARY, false)`——枚举序数与旧 int 值严格一致，
像素级等价（有奇偶测试背书）。中期计划将内部 switch 也迁至枚举，使 int 常量改为
`ordinal()` 派生、获得编译期一致性保证（当前靠 selfCheck 断言守护）。

## 五、常见迁移坑

- **EDT 纪律**：所有组件构造与状态变更必须在 EDT；后台线程回 UI 用 `AsyncTasks.run`（回调自动回 EDT）。
- **键鼠事件合成**：自检/自动化合成 Ctrl+点击要用 `Toolkit.getMenuShortcutKeyMask()`（平台差异），合成 KeyEvent 在 macOS 对无焦点窗口不可达——参照各组件 selfCheck 的自适应回退写法。
- **像素断言**：跨平台字体度量/抗锯齿有差异，像素探针带容差、避开文字 AA 边缘带（各组件 selfCheck 有大量先例）。
- **i18n 新键**：`messages.properties` 与 `messages_en.properties` 两处同步，漏一处自检键集断言即红。
