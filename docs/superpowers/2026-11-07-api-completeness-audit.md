# 组件功能 API 完备性全局检查报告

- **日期**：2026-11-07
- **范围**：全库 139 个组件（ui 层 115 + composite 层 24），ui 层为重
- **判断基准**：Element（Vue 版）对应组件公开能力（props 读写化 / methods / events）+ Swing 桌面特有场景（模型增删改、监听器注册、窗口级弹层、EDT 安全）；JComponent 标准继承 API 视为已具备
- **方法**：按类别拆 14 个独立审计域，并行逐组件读源码枚举公开 API → 对照基准判定缺失（grep 确认不存在 / 功能等价不算缺）→ P0 项抽查验证
- **验证**：主会话对 20 项 P0 声明做静态抽查，20/20 属实；多个审计域另做了 jshell / javac 编译探针与运行实测（报告内标注「实测」处为子代理运行证据）
- **性质**：只读审计，未修改任何代码

## 一、总体结论

| 指标 | 数量 |
|---|---|
| 检查组件 | 139（全部） |
| 存在缺口的组件 | 139（无一例外，最少也有 P2 级） |
| P0 高频刚需缺失 | 40 项 |
| P1 常用缺失 | 300 项 |
| P2 增强缺失 | 432 项 |
| 合计 | 772 项 |

**一句话结论**：组件「渲染正确性」已由 selfCheck + 对比度断言 + 截图门禁保障，但「编程 API 完备性」存在系统性缺口——所有组件都能找到使用者必须自己写工具方法、继承重写或摸内部私有字段才能完成的常见操作。

## 二、P0 缺失清单（高频刚需，共 40 项）

> P0 定义：使用者几乎必踩，缺了只能继承重写或操作内部组件。按主题分组。

### A. 弹层编程式关闭（4 项）——异步提交场景整链断裂
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstDialog | `close(Window owner, int resultCode)` 或句柄 | 异步保存完成后关闭对话框；现须摸 GlassPane，确认/取消触发方法均包私有 |
| AstDrawer | `close(Window owner)` | 抽屉内「保存」按钮关抽屉；类注释宣称可调 close() 实为包私有 |
| AstFormDialog | `close()` | SubmitListener 文档要求「完成后自行关闭弹窗」，但无公开关闭方法 |
| AstFormDrawer | `close()` | 同上（抽屉版，私有 closeDrawerCard 未暴露） |

### B. 输入组件焦点转发（4 项）——对话框聚焦首字段/校验回跳做不到
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstInput | `requestFocusInWindow()` 转发内层文本框 | 打开对话框聚焦第一字段、校验失败跳回出错字段；现焦点停在外层容器无法输入（库内 AstFormDialog/AstFormDrawer 只能自己遍历子组件绕开） |
| AstFloatField | `requestFocusInWindow()` 转发 | 登录框聚焦用户名 |
| AstFloatField | `addChangeListener(Consumer<String>)` | 无任何文本变化通知入口，实时校验/提交按钮联动做不了 |
| AstScanField | `refocus()` / 重写 requestFocusInWindow | 弹窗操作后把焦点拉回扫码框；focusTarget() 私有 |

（AstTextArea / AstInputNumber / AstSearchInput / AstAutoComplete 同病，列 P1）

### C. setEnabled 禁用不生效（3 项 P0）——禁用后仍可弹开改值
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstCascader | 弹层开合检查 isEnabled | setEnabled(false) 后鼠标按下仍弹开、还能改值（实测）；AstForm 只读展示失效 |
| AstDatePicker | setEnabled 级联 + 弹层门 | 同上（实测） |
| AstTimePicker | setEnabled 生效 | 同上（实测） |

（AstColorPicker / AstUpload / AstMentions / AstSearchInput / 各复合视图同病，列 P1）

### D. 表格数据操作（2 项）
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstTable | `setValueAt(int row, int col, Object value)` | 程序化更新单元格（后台任务回写状态列）；模型本体无写 API，唯一通路包私有 |
| AstTable | `removeRow(s)` | 删选中行只能全量 setRows 重建——清空撤销栈/编辑覆盖层，排序筛选下视图行号易错（AstTableModel javadoc 自认 append-only） |

### E. 选择回填与取值（4 项）
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstCascader | `setSelectedPath(s)` / setFormValue 回填 | 编辑表单回显已存地址/分类；setFormValue 现忽略传入值只清空（源码 :570 核实），AstForm 回填与重置出错 |
| AstDatePicker | `setDisabledDate(Predicate<LocalDate>)` | 禁未来日期、起止联动、限定时段；完全没有日期禁用机制 |
| AstTree | `getCheckedNodes()` / `isNodeChecked(node)` | 复选树读回勾选结果；checkStateOf 包私有、getCheckedRows 只给行号且无行号→节点映射 |
| AstUpload | `Item.getFile(): File` | 业务拿不到文件路径→读不到内容，做不了真正上传（只能借 acceptFilter 回调记文件名） |

### F. 实时数据流（4 项）——桌面监控类应用核心
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstSparkline | `appendValue(double)` + `setMaxPoints(int)` | 实时滚动窗口；现须 getValues-复制移位-setValues，且 tween 插值使滚动时整条线抖动变形 |
| AstControlChart | `appendSample(double)` + 滚动窗口 | SPC 在线采样核心场景；现全量 setSamples 每点 O(N) 重算控制限，样本无上限；基类 appendData 会致缓存失真（陷阱而非等价物） |
| AstKpiBoard | `updateKpi(String title, double value)` | 单指标推送更新；现 setKpis 整墙重建（数值卡全部从 0 重滚动画） |
| AstToolLifeView | `updateUsage(ToolItem, int used)` | 寿命汇报只改数据不刷新视图，与 getCountByStatus 脱节 |

### G. 点击回调（5 项）——图表全族无点击交互
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstPieChart | `addSliceClickListener` | 点击扇区下钻/联动是饼图最高频桌面交互；grep 确认全图表族无点击回调 |
| AstWaferMap | `addDieClickListener` | 点 die 看测试明细/右键复判——质检刚需（V1 文档申明不做） |
| AstWaferMap | 选择模式 `get/setSelectedDies` + `addSelectionListener` | 多选 die 批量墨点标记/复判 |
| AstGantt | `addBarClickListener` + `barAt(Point)` 公开 | 点/双击/右键任务条；命中几何全私有外部算不出 |
| AstTraceabilityView | `setOnNodeSelected(Consumer<TraceNode>)` | 无事件，外部不知何时该经 getSelected 拉详情 |

### H. 集合清空/增量/状态注入（9 项）
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstChatList | `clearMessages()` | 「新对话」/切会话清空；removeAll 只删子组件不清内部 entries，旧气泡照样绘制 |
| AstAlarmPanel | `clearAlarms()` / `removeAcknowledged()` | 复位、交接班清空；继承的 removeAll 会把内部滚动面板一起删掉（实测） |
| AstWorkOrderReportPage | `setReports(List)` / `clearReports()` | 换工单/换班不清旧明细，汇总跨单串账；entries/table 私有只能逐笔 addReport |
| AstMasterDetailView | `refresh()` | 保存后重取当前页并恢复选中；现只能 setMasterLoader（回第 1 页、清选择） |
| AstScheduleBoard | `WorkOrder.status/doneQty` 写入口 | 服务端恢复在制看板时只能摘掉回调重放 start/updateProgress 流转 API |
| AstSpcAnalysisPage | `getViolations()/getCp()/getCpk()` | 全类零 getter；判异点与能力指数只能业务自行重算，违背类注释「单源纪律」 |
| AstSplitButton | `showMenu()/hideMenu()` 公开并修状态同步 | 两条菜单路径皆有 bug：AstMenu 路径选完命令弹层不关（实测）；JPopupMenu 路径关闭后 isMenuOpen 不复位（实测） |
| AstImage | `setImage(Image)` / `setIcon(Icon)` | 主从详情换图只能销毁重建再塞回布局约束（image 为 final） |
| AstProgress | `setStatus(SUCCESS/EXCEPTION)` | 导入完成/失败切状态色（el-progress status）；AstProgress 只有 setValue+setShowText |

### I. 布局与进度（4 项）
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstSplit | `setDividerLocation(int|double)` | 代码设分割位、保存恢复用户拖动位置；JSplitPane 私有，首次布局后不再可设 |
| AstCard | `setTitle(String)` | 标题随选中设备/计数/语言更新；title 为 final，只能重建卡片搬内容（波及 IqcCard/ScheduleBoard/ToolLife 等 8+ 复合视图的 setTitle） |
| AstProgress | `setIndeterminate(boolean)` | 未知时长长任务；JProgressBar 标准能力，同库 AstCircularProgress 已有 |
| AstRadio | `isToggleMode()` 覆写点 | 同组再点已选项会取消选中但 Group.getSelected() 仍返回该项（jshell 实测），选中态与取值对不上 |

### J. 勾选语义（1 项）
| 组件 | 缺失 | 场景 |
|---|---|---|
| AstTriStateCheckBox | `setIndeterminateOnClick(boolean)` | 「全选」是该组件主用途：一项没选时点全选框会弹回未选、永远全选不了（库内 AstTransfer 全选框实测踩中），修正只能继承重写 onActionPerformed |

## 三、横向共性问题（跨组件系统性模式）

1. **焦点不转发**（输入类全族）：AstInput/TextArea/InputNumber/FloatField/ScanField/SearchInput/AutoComplete 均为「外层容器 + 内层 JTextComponent」结构，`requestFocusInWindow()`、FocusListener、鼠标事件全部落在外层，内层收不到。库内 FormDialog/FormDrawer 已被迫写遍历绕行代码——库自己都在踩。
2. **setEnabled 不生效/不级联**：Cascader/DatePicker/TimePicker/ColorPicker 禁用后仍可弹开改值；Upload/Mentions/SearchInput 禁用后内层仍可编辑；复合视图（IqcCard/WorkOrderReport/ToolLife）继承的 setEnabled 不级联行内按钮。
3. **监听器单槽、不可多播、不可移除**：`setXxxListener` 命名却是单槽覆盖式（InputNumber/Rate/Collapse/ShellPage/AstTree.select 回调/Mentions"add"MentionListener 实为单槽），表单绑定与业务监听互相顶掉；部分传 null 抛 IAE。
4. **构造终态 final 不可变**：Card.title、Image.image、Tag.type、Avatar 内容、Carousel 高度与幻灯片、Gauge 量程、Descriptions 列数、Grid 列数、Segmented/Row/Column 间距、FloatButton tooltip、ModelStatus 文案……「随状态更新」类需求普遍只能销毁重建。
5. **整批重建代替增量更新**：KpiBoard.updateKpi、DeviceMonitorView.removeDevice、Tree.appendChild/removeNode（改模型不刷新）、Transfer.setData、FilterBar.setOptions、ScheduleBoard.addOrder、AndonBoard.addCall、HandoverLog.addEntry、Heatmap.setValue、WaferMap.setDieCode——实时推送场景全都要全量重灌。
6. **点击回调缺失**：图表全族（Bar/Line/Pie/Scatter/Funnel/Pareto/Waterfall/Radar/Sankey/Treemap/Heatmap/WaferMap/Gantt）、Timeline、AlarmPanel、Carousel 幻灯片、Treemap 叶子、Breadcrumb（有）、Steps（有 API 但未接线实测 0 次）——「点数据看明细」这一桌面最高频联动普遍缺事件出口。
7. **内部子组件私有未包装**：FormDialog.form（getValues/validate/字段显隐都够不到）、MasterDetailView.master 与 pager、CrudPage.filterBar、Popover.popup（宽度/点外关闭）、Popover/Popconfirm 无虚拟锚点（JTable 单元格弹不出确认卡）、Split 内部 JSplitPane、Anchor/Tooltip/Tour 的滚动几何、MessageBox 未透传按钮文字。
8. **表单集成缺口**：AstFloatField/AstAutoComplete/AstTimePicker/AstTriStateCheckBox 未实现 FormValueProvider——放进 AstForm 直接抛 IllegalArgumentException；AstForm 自身缺 validateField（单字段校验）/removeField/setValues/setFieldError。
9. **等价物陷阱**（文档或继承看似可用、实际行为错）：AstControlChart 继承 appendData 会致内部缓存失真；AstSparkline setValues 的 tween 插值；AstSankey 同实例 setSankeyData 布局缓存不失效直接抛异常；AstSkeleton 切真实内容后仍按骨架算首选高度；AstGrid 重复 add(c,span) 子项消失。

## 四、分组件明细（14 个审计域）

> 格式：已具备（关键交互方法）／缺失（P0/P1/P2 + 建议签名 + 场景）／不适用（Element 有但桌面无意义）。

### 域 1：输入与选择（14 组件）

## AstInput
- 已具备：setText/getText, getDocument, addChangeListener/removeChangeListener, setValidator/validateNow/getValidationError, setInputFilter, setMaxLength（带字数统计）, setSuggestions/setShowSuggestionsOnFocus, setPrefixIcon/setSuffixIcon, setPrefixComponent/setSuffixComponent, setPrepend/setAppend, setColumns, setSize, setEnabled（同时禁用内层输入框和清空按钮）, getFormValue/setFormValue/setInvalid, Mode.PASSWORD（自带显示/隐藏密码的眼睛按钮）
- 缺失：
  - [P0] 重写 requestFocusInWindow()/requestFocus()，把焦点转给内层文本域 — 打开对话框时聚焦第一个字段、校验失败时跳回出错字段，这两件事现在都做不到：焦点停在外层容器上，无法输入。库里的 AstFormDialog、AstFormDrawer、AstScanField 都只能自己遍历子组件找到内层 JTextComponent 来绕开。
  - [P1] addActionListener(ActionListener)/removeActionListener — 回车提交（登录、查询）。现在只能在外层容器的 InputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT) 上绑 Enter，或者像 AstFilterBar 那样直接拿内层 JTextField 加监听。
  - [P1] setEditable(boolean)/isEditable() — 只读但可选中复制（详情页、计算结果回显）。setEnabled(false) 会变灰，而且文字不能选中复制。
  - [P1] 让 addFocusListener/addMouseListener 对内层文本域生效（或提供 addBlurListener(Runnable)）— 失焦时查重或自动格式化、双击弹出参照选择器。现在挂在外层的监听收不到内层的焦点事件，也收不到文字区域的鼠标事件。
  - [P2] setPlaceholder(String) — 运行时或切换语言时更新占位文字（现在是 final 字段）。
  - [P2] setClearable(boolean) — 关掉一直存在的悬停清空按钮（必填或只读字段不该让人一键清空）。
  - [P2] selectAll()/setCaretPosition(int) — 聚焦后全选，方便直接覆盖输入（对应 Element 的 select()）。
  - [P2] setShowWordLimit(boolean)/getMaxLength() — 让长度限制和字数统计可以分开设置。
  - [P2] setPasswordVisible(boolean)/isPasswordVisible() — 用代码切换明文显示。
- 不适用：name/autocomplete/form/tabindex/validate-event 是 HTML 表单属性；v-model 已由 setText/addChangeListener 覆盖。

## AstTextArea
- 已具备：setText/getText, addChangeListener/removeChangeListener, setValidator/validateNow/getValidationError, getFormValue/setFormValue, setInvalid, setEnabled（同时禁用内层 JTextArea）, setSize/getSizeTier
- 缺失：
  - [P1] setMaxLength(int)（带字数统计）— 备注、意见类字段受数据库列长限制。现在只能用 setValidator 事后报错，做不到硬截断（Document 没有暴露，装不了 DocumentFilter）。
  - [P1] setEditable(boolean) — 详情页里只读、可复制的多行文本展示。
  - [P1] requestFocusInWindow() 转发，并让焦点事件对内层生效 — 和 AstInput 同样的问题：焦点和 FocusListener 都落在外层容器上。
  - [P2] setRows(int)/setAutosize(int minRows, int maxRows) — 对应 Element 的 autosize，高度随内容自适应。
  - [P2] append(String)/setCaretPosition(int)/scrollToEnd() — 日志或追加内容的场景（自检注释里也写了「append 无门面」）。
  - [P2] getDocument() — 用来挂 UndoManager（Ctrl+Z）或 DocumentFilter，和 AstInput 保持一致。
  - [P2] setPlaceholder(String) — 现在占位文字是 final，不能改。
- 不适用：resize（浏览器的拖拽调整手柄）由 Swing 布局和外层 JScrollPane 负责。

## AstInputNumber
- 已具备：setValue/getValue（自动按精度舍入并限制在范围内）, setValueListener, setDisabled/setEnabled（同时禁用内层输入框和加减按钮）, setWheelEnabled/isWheelEnabled, getFormValue/setFormValue, setInvalid, setSize, 构造时指定 min/max/step/precision, ↑↓ 键步进, 长按加速
- 缺失：
  - [P1] 支持空值：Double getValueOrNull()/clear()/setPlaceholder(String) — 可选的数值字段（折扣、备用量）无法表示「未填」。清空输入会被回滚成旧值，setFormValue("") 会变成 0。
  - [P1] setRange(double min, double max)/setStep(double)（以及 getMin/getMax/getStep）— 范围需要联动的场景（上限等于可用库存、结束值不小于开始值）。现在范围只能在构造时指定。
  - [P1] requestFocusInWindow() 转发给内层输入框 — 和 AstInput 一样，焦点现在落在外层容器上。
  - [P2] addValueListener/removeValueListener — 现在 setValueListener 只有一个槽位，后设的会覆盖前面的（表单绑定和业务监听会互相顶掉）。
  - [P2] setPrecision(int)/setStepStrictly(boolean)/setControlsVisible(boolean) — 对应 Element 的 precision、step-strictly、controls。
  - [P2] setValidator/validateNow — 和 AstInput、AstTextArea 的校验接口保持一致。
- 不适用：name/label 是 HTML/ARIA 属性（无障碍已由 AccessibleName 覆盖）。

## AstFloatField
- 已具备：setText/getText, setPlaceholder/getPlaceholder, setLeadingIcon/getLeadingIcon, setError/clearError/getError, setSize/getSizeTier, setEnabled（同时禁用内层输入框）, 点击组件任意位置即聚焦
- 缺失：
  - [P0] addChangeListener(Consumer&lt;String&gt;)/removeChangeListener（或 getDocument()）— 实时校验、根据内容启用提交按钮。现在没有任何文本变化通知的入口，只能直接拿内层 JTextField。
  - [P0] requestFocusInWindow() 转发给内层输入框 — 登录框打开时聚焦用户名、校验失败时跳回。现在焦点落在外层容器上。
  - [P1] 实现 FormValueProvider 和 FormInvalidMarker（setInvalid 对应到 setError 的红框）— 现在放进 AstForm 时 addField 会抛 IllegalArgumentException，必须自己注册取值器。
  - [P1] addActionListener(ActionListener) — 回车提交。现在只能在外层容器的 InputMap 上绑 Enter。
  - [P2] setValidator(Function&lt;String,String&gt;)/validateNow() — 失焦时自动校验并把错误写进 setError。
  - [P2] 密码模式，例如构造方法 AstFloatField(String, AstInput.Mode) — 浮动标签风格登录表单里的密码框。
  - [P2] setMaxLength(int)/setEditable(boolean)
- 不适用：Element 没有对应组件（这是 Material 风格的浮动标签），按单行输入的通用能力评估。

## AstScanField
- 已具备：setScanListener, setDuplicateWindowMs, setAutoRefocus, clear, isPulseActive；继承 AstInput 的全部方法（getText/setText, addChangeListener, setValidator/validateNow, setInputFilter, setMaxLength, setPrefixIcon, setSize, setEnabled 等）
- 缺失：
  - [P0] 重写 requestFocusInWindow()，或提供 public refocus() — 操作员点过别的按钮或弹窗后，程序需要把焦点拉回扫码框。现在 focusTarget() 是私有的，直接调外层的 requestFocusInWindow 不起作用。
  - [P1] public void signalError()（复用空码时的三次红框闪烁）— 业务校验失败时（查无此批次、工单不匹配）给操作员视觉反馈。现在 startPulse 是私有的，只有空码才会触发。
  - [P2] setCodeValidator(Predicate&lt;String&gt;)/setPattern(Pattern) — 预先校验前缀和长度，扫错类型的条码直接闪烁拒收。
  - [P2] setTerminatorKey(int keyCode) — 兼容以 Tab 结尾的扫码枪。
  - [P2] getDuplicateWindowMs()/isAutoRefocus() 读取方法
- 不适用：Element 没有对应组件（这是扫码枪工位的扩展组件），按车间扫码场景评估。

## AstSearchInput
- 已具备：setSearchListener（回车或点按钮触发）, setLiveSearchEnabled/isLiveSearchEnabled, getText/setText, setShowButton/isShowButton, setColumns
- 缺失：
  - [P1] 重写 setEnabled(boolean)，同时禁用内层 AstInput 和搜索按钮 — 现在没有重写，查询进行中想禁用搜索框不起作用。
  - [P1] requestFocusInWindow() 转发给内层输入框 — Ctrl+F 聚焦搜索框这类常见快捷键做不到。
  - [P2] 点清空按钮时也触发搜索回调（或 setClearListener）— 清空后恢复显示全部数据（AntD Input.Search 清空时也会触发 onSearch）。
  - [P2] getInput()，或透传 setSize(SizeTier)/setPlaceholder/addChangeListener — 工具栏里的小号搜索框、实时联想或搜索历史下拉（输入类其他组件都有尺寸档位）。
  - [P2] setButtonText(String)/setLoading(boolean) — 运行时改按钮文字、显示查询中状态。
- 不适用：对标 AntD Input.Search；自定义 enterButton 节点（slot）由 setShowButton 覆盖。

## AstAutoComplete
- 已具备：setSuggestions(List/可变参数), addCompletionListener/removeCompletionListener, getInput()（通过它可以用 AstInput 的全部方法）, setSize/getSizeTier, ↑↓/Enter/Esc 键盘选择
- 缺失：
  - [P1] setSuggestionProvider(Function&lt;String, List&lt;String&gt;&gt;)（后台线程执行、带防抖、结果不再做本地 contains 过滤）— 远程查询、拼音或模糊联想（对应 Element 的核心 API fetch-suggestions）。现在只支持静态列表，而且强制做 contains 过滤，拼音或模糊匹配返回的结果会被滤掉。
  - [P1] 对象候选：setSuggestions(List&lt;T&gt;, Function&lt;T,String&gt;)，完成回调返回 T — 选中客户名后要拿到客户 ID。现在只支持 String，而且会自动去重（同名客户被合并）。
  - [P1] 实现 FormValueProvider/FormInvalidMarker，并重写 setEnabled 同时禁用内层输入框 — 现在整个组件放进 AstForm 会抛 IllegalArgumentException，setFieldEnabled 也不生效；而内嵌的 AstInput 已经被本组件占用，不能单独放进表单。
  - [P1] requestFocusInWindow() 转发给内层输入框 — 继承了 AstInput 的焦点问题，外层和 getInput() 拿到的输入框都不会转发。
  - [P2] setMaxItems(int)/setTriggerOnFocus(boolean)/setMatcher(BiPredicate&lt;String,String&gt;) — 现在写死最多显示 8 条、文本为空时不弹出、只支持 contains 匹配。
  - [P2] 没有高亮项时按回车，回调当前文本（对应 select-when-unmatched）
- 不适用：popper-class/popper-append-to-body 是 DOM 挂载和样式类，弹层由 AnimatedPopup 统一管理。

## AstMentions
- 已具备：setItems, addMentionListener, getMentioned, getText/setText, ↑↓/Enter/Esc 键盘选择
- 缺失：
  - [P1] setItems(List&lt;T&gt;, Function&lt;T,String&gt;) 加 getMentionedItems(): List&lt;T&gt; — 发通知需要用户 ID。现在按文本里是否包含「@名字」来判断，「@张三丰」会被误判为提及了「张三」。
  - [P1] setSubmitListener(Consumer&lt;String&gt;)（Enter 或 Ctrl+Enter 发送）— 评论、聊天发送。现在弹层关闭时 Enter 会被内部的 mtn-enter 动作吞掉，既不换行也没有回调，只能直接改内部组件。
  - [P1] 重写 setEnabled(boolean)，同时禁用内层 JTextArea — 现在禁用后仍然可以编辑。
  - [P1] setSearchListener(BiConsumer&lt;String, Consumer&lt;List&lt;String&gt;&gt;&gt;) — 通讯录人数很多时需要远程检索（对应 search 事件）。
  - [P2] setPrefix(char...) — 自定义触发符号，比如用 # 表示话题。
  - [P2] insertMention(String)/setPlaceholder(String)/requestFocusInWindow 转发
  - [P2] 多监听器的 addMentionListener 加 removeMentionListener — 现在名叫 add，实际只有一个槽位，后设的会覆盖。
- 不适用：Element 2.x 没有 Mentions（对标 Element Plus 的 el-mention 和 AntD Mentions）；placement/popper-class 是 DOM 定位和样式属性。

## AstSelect
- 已具备：setSelectedValue/getSelectedValue, setSelectedIndex/getSelectedIndex, getSelected（读取多选结果）, clearSelection, addOption/setOptions, removeOption/removeAllOptions, setOptionDisabled, findOption, getOptions, addSelectionListener/removeSelectionListener, setRemoteOptionsProvider/setRemoteDebounceMs, setAllowCreate, setSelectAllEnabled/setMaxTagCount, getFormValue/setFormValue（多选用逗号拼接）, setInvalid/setEnabled/setSize
- 缺失：
  - [P1] setSelectedValues(Collection&lt;?&gt;)/getSelectedValues()（可另加 addSelectedValue/removeSelectedValue）— 多选编辑表单回显已有的角色或标签。现在只能用 setFormValue 传逗号串，值里含逗号、或者值不是字符串时，按 String.valueOf 比较会出错。
  - [P1] setPlaceholder(String) — 没有选中时选择框完全是空白，没有可见的「请选择」（Cascader、TreeSelect、DatePicker 都有占位文字）。
  - [P1] showPopup()/hidePopup()/isPopupVisible()，并支持下拉未打开时按 Space/Enter/↓ 展开 — 以键盘录入为主的桌面表单现在没法用键盘打开下拉，代码里也没法控制开合（同类的 Cascader、DatePicker 都有）。
  - [P2] setClearable(boolean) — 必填的单选不该允许悬停时点 × 清空（现在总是可以清空）。
  - [P2] setFilterMethod(BiPredicate&lt;Option,String&gt;) — 按拼音首字母或多个字段做本地筛选。
  - [P2] setMultipleLimit(int) — 限制最多选几项。
  - [P2] addPopupListener（对应 visible-change）— 第一次展开时再加载本地选项。
  - [P2] setOptionRenderer — 自定义选项的显示（双列、带图标）。
- 不适用：popper-append-to-body/popper-class 是 DOM 挂载和样式类，automatic-dropdown 面向移动端，都是 Web 专属。

## AstCascader
- 已具备：setPlaceholder, setSelectionListener, setMultiple/isMultiple, getSelectedPaths/getSelectedPath, showCascader/hideCascader/toggle/isOpen, clear, getFormValue, setInvalid, setEnabled, setSize, Option.addChild/getChildren/hasChildren
- 缺失：
  - [P0] setSelectedPath(List&lt;String&gt;)/setSelectedPaths(List&lt;List&lt;String&gt;&gt;)，并让 setFormValue 能按 getFormValue 的格式回填 — 编辑表单回显已保存的地址或分类。现在 setFormValue 忽略传入的值、只做清空（文档里也写着「暂不支持回填」），导致 AstForm 的回填和重置都出错。
  - [P0] 禁用真正生效：触发框的鼠标按下处理和 showCascader/toggle 都要先检查 isEnabled() — setEnabled(false) 虽然传到了触发框，但按下鼠标仍然直接调用 toggle 弹出、还能改值（已实测），AstForm.setFieldEnabled 的只读展示因此失效。
  - [P1] Option(String label, Object value) 增加值字段，并提供 getSelectedValues()/getCheckedOptions() — 存库需要区划代码这类主键，只按标签路径存取容易受重名、改名影响（对应 Element 的 getCheckedNodes）。
  - [P1] setOptions(List&lt;Option&gt;)，并允许用空选项列表构造 — 先建表单、再异步加载数据。现在构造方法要求选项非空，根选项列表也不能替换。
  - [P1] Option.setDisabled(boolean) — 禁用单个选项（已停用的区域、无权限的分类）。
  - [P1] setCheckStrictly(boolean) — 允许选中任意一级（部门、分类的非叶子节点）。
  - [P2] setFilterable(boolean) — 按关键字搜索路径（几百条区划时很需要）。
  - [P2] setLazyLoader(BiConsumer&lt;Option, Consumer&lt;List&lt;Option&gt;&gt;&gt;) — 子级按需加载。
  - [P2] setShowAllLevels(boolean)/setSeparator(String) — 只显示最后一级，或自定义分隔符。
  - [P2] setClearable(boolean)（触发框悬停时显示 ×）— 现在只能用代码调用 clear()。
- 不适用：popper-class 是样式类。

## AstTreeSelect
- 已具备：setTree, setSelected(Node)/getSelected, setSelectedPath/getSelectedPath, clearSelection, setFilterable/isFilterable, setPlaceholder/getPlaceholder, setSelectionListener, getFormValue/setFormValue, setInvalid, setEnabled, setSize, Node.data（业务数据）
- 缺失：
  - [P1] setMultiple(boolean)（勾选模式）加 getSelectedNodes()/setSelectedNodes(Collection&lt;Node&gt;) — 一次选多个部门做授权、设置数据范围。
  - [P1] showPopup()/hidePopup()/isPopupVisible() — 现在键盘 Space/Enter 触发的是空操作（onActionPerformed 没有重写），代码里也没法控制开合（同类的 Cascader、DatePicker 都有）。
  - [P1] setNodeSelectable(Predicate&lt;Node&gt;)（或 Node.disabled）— 禁用无权限的节点，或只允许选叶子节点。
  - [P2] findNode(Predicate&lt;Node&gt;) 或 setSelectedByData(Object) — 按业务主键回显（现在要自己遍历树找节点）。
  - [P2] setLazyLoader(...) — 大型组织树按需加载。
  - [P2] expandAll()/expandToSelected() — 打开弹层时自动展开到已选中的节点。
  - [P2] 多监听器的 addSelectionListener(Consumer&lt;Node&gt;) — 现在只有一个槽位，而且只回调路径字符串。
- 不适用：Element 2.x 没有 TreeSelect（对标 Element Plus 的 el-tree-select）；render-after-expand 是 DOM 懒渲染优化，桌面上没有意义。

## AstDatePicker
- 已具备：setDate/getDate, clear, setRangeMode/isRangeMode, setDateRange/getDateRange, setShortcuts（DateShortcut.today/lastNDays/thisMonth 等工厂方法）, setPlaceholder, setDateChangeListener, showDatePicker/hideDatePicker/toggle/isOpen, getFormValue/setFormValue, setInvalid, setWheelEnabled, setSize
- 缺失：
  - [P0] setDisabledDate(Predicate&lt;LocalDate&gt;)（或 setMinDate/setMaxDate）— 禁止选未来日期、结束日期不早于开始日期、限定预约时段。现在完全没有日期禁用机制，只能选完再校验、再回退。
  - [P0] 重写 setEnabled(boolean)，同时禁用内部触发按钮，并在 showDatePicker/toggle 里检查 isEnabled — 现在没有重写，setEnabled(false) 或 AstForm.setFieldEnabled 之后点击仍然会弹出、还能改值（已实测）。
  - [P1] setPickerType(Type.MONTH/YEAR/WEEK) — 报表、账期按月或按年筛选。
  - [P1] 可以直接输入的触发框（setEditable(true)，并解析输入回填）— 以键盘录入为主的桌面表单，用户习惯直接敲 2026-11-07。
  - [P2] setFormat(DateTimeFormatter) — 显示格式本地化（MM/dd/yyyy、yyyy年M月d日）。
  - [P2] 单日期模式的快捷选项（setShortcuts 现在只在区间模式生效）— 今天、昨天、一周前。
  - [P2] setDateRangeChangeListener(BiConsumer&lt;LocalDate,LocalDate&gt;) — 区间模式现在只回调 startDate。
  - [P2] setFirstDayOfWeek(DayOfWeek) — 让一周从周一开始。
  - [P2] setClearable(boolean)，以及区间开始、结束分别设置占位文字
  - [P2] 日期加时间类型（对应 Element 的 type=datetime）
- 不适用：value-format（字符串形式的 v-model）已由 LocalDate API 加 getFormValue 的机器格式替代；popper-class/align 是 DOM 定位和样式属性。

## AstTimePicker
- 已具备：setTime/getTime, setTimeChangeListener, setRangeMode/isRangeMode, setTimeRange/getTimeRange, showPicker/hidePicker/toggle/isOpen, setSize, 构造参数 showSeconds
- 缺失：
  - [P0] 让 setEnabled(false) 真正生效（鼠标按下、showPicker、toggle 都先检查 isEnabled，禁用时显示灰色）— 现在鼠标按下直接调用 toggle，禁用后仍然会弹出、还能改值，外观也不变（已实测）。
  - [P1] 实现 FormValueProvider 和 FormInvalidMarker（getFormValue 返回 "HH:mm[:ss]"，提供 setInvalid）— 现在放进 AstForm 时 addField 会抛 IllegalArgumentException，必须自己注册取值器，也显示不了红框。
  - [P1] 支持空值：clear()/setPlaceholder(String)，没选时 getTime() 返回 null（或提供 isEmpty()）— 现在总是有值（默认 00:00:00），可选的时间字段表达不了「未填」，必填校验也失效。
  - [P1] setTimeRangeChangeListener(BiConsumer&lt;int[],int[]&gt;) — 区间模式下选择时间现在不会触发任何回调。
  - [P2] setTime(LocalTime)/getLocalTime() — java.time 的便捷重载。
  - [P2] setSelectableRange(LocalTime from, LocalTime to)/setDisabledHours(...) — 限定在营业时段内选择。
  - [P2] setMinuteStep(int) — 排班常用的 15 或 30 分钟粒度。
  - [P2] 键盘 Space/Enter 打开弹层（现在 onActionPerformed 是空的）
- 不适用：arrow-control（触屏箭头控制）、popper-class 在桌面上没有意义。

## AstColorPicker
- 已具备：setColor/getColor（null 表示未选）, setColorListener, setPresets, showColorPicker/hideColorPicker/isOpen, getFormValue/setFormValue（#RRGGBB）, setInvalid, setSize, 静态工具 hex()/parseHex()
- 缺失：
  - [P1] 重写 setEnabled(boolean)，同时禁用内部的触发框（并显示灰色）— 现在禁用后点击仍然会弹出、还能改颜色（已实测）。
  - [P2] setShowAlpha(boolean) — 支持透明度（输出 #RRGGBBAA 或 rgba），用于主题配色、图层叠加。
  - [P2] 区分拖动中的值和最终值：setActiveColorListener，加确认按钮后才触发 change — 现在拖动时每移动一个像素都回调同一个监听器，需要持久化的话只能自己做防抖。
  - [P2] 面板里加「清空」按钮 — 现在界面上回不到未选状态，只能用代码 setColor(null)。
  - [P2] 键盘可达（Tab 能聚焦，Space/Enter 打开面板）— 现在触发框根本无法获得焦点。
  - [P2] 多监听器的 addColorListener — 类注释示例写的是 addColorListener，实际只有单槽位的 setColorListener。
- 不适用：popper-class 是样式类；color-format 可以用 hex()/parseHex() 工具覆盖。

### 域 2：表单、勾选开关与日历（12 组件）

## AstForm
- 已具备：addField(label,input,rules...)，validateForm()（≈validate），validateFormAsync(Consumer&lt;Boolean&gt;)，getErrors()，clearAllErrors()（≈clearValidate），reset()（≈resetFields），setFieldVisible，setFieldEnabled，setLabelPosition，setLabelWidth/setLabelWidthAuto，setSize(int/SizeTier)，setColumns，setActions，registerValueExtractor（静态），内置 Required/Regex/Range/CrossField/AsyncRule 等规则
- 缺失：
  - [P1] removeField(String label) / clearFields() — 动态增减表单项（如多联系人行的增删），setFieldVisible 隐藏后字段仍参与校验，目前只能整张表重建
  - [P1] validateField(String... labels) — 单字段或部分字段校验（如发送验证码前只校验手机号）；校验入口是私有的，AstDynamicForm.validateFields 实际也跑全量校验，还会把范围外字段的错误一起亮出来
  - [P1] setFieldError(String label, String message) — 显示服务端返回的校验错误（如「工号已存在」，对应 el-form-item 的 error），目前错误提示只能由规则写入
  - [P1] setFieldRules(String label, ValidationRule... rules) — 联动增删规则并同步必填星号（如选「企业」后税号必填）；规则数组创建后不能改，setFieldVisible 文档提到的「联动时增删规则」并没有对应 API
  - [P1] focusField(String label) / scrollToField(String label) — 校验失败后滚动到并聚焦第一个错误字段；AstInput 不会把焦点转给内部文本框，库里的 AstFormDialog 只能逐层遍历去找内层文本框
  - [P2] getValues(): Map&lt;String,String&gt; / setValues(Map&lt;String,String&gt;) — 提交时一次性取全部值、编辑对话框按 label 回填（对应 v-model）
  - [P2] clearValidate(String... labels) — 按字段清除错误，目前只有 clearAllErrors 全部清除
  - [P2] addValidationListener(BiConsumer&lt;String,String&gt;) — 对应 el-form 的 validate 事件，用来实时控制「提交」按钮是否可用
  - [P2] setFormEnabled(boolean)（或覆写 setEnabled 让它作用到所有字段）— 提交过程中禁用整张表（el-form disabled），继承来的 setEnabled 不会作用到子字段
  - [P2] registerValueSetter(Class, BiConsumer&lt;JComponent,String&gt;) — reset() 只复位 FormValueProvider 和 JTextField，JTextArea、JComboBox 和已注册取值器的类型都不会被复位，也没有任何提示
  - [P2] 公开 ContextualRule（或 CrossFieldRule.of(otherLabel, BiFunction)）— 写自定义跨字段规则（如「最小值≤最大值」）目前必须把类放进 org.swelement.ui 包
  - [P2] setHideRequiredAsterisk(boolean) / setLabelSuffix(String) — 必填星号和标签后的「：」都是写死的

## AstDynamicForm
- 已具备：addFieldSpec，clearFieldSpecs，build()（失败可重试），getSpecCount/isBuilt，getField(label)，validateFields(Collection&lt;String&gt;)，setFieldVisible，FieldSpec.required/regex/defaultValue/options/step，DynamicFormSchema.fromJson/toJson/validate，继承的 validateForm/validateFormAsync/getErrors/reset/setFieldEnabled
- 缺失：
  - [P1] getValues(): Map&lt;String,String&gt; / setValues(Map&lt;String,String&gt;) — 提交时取值、编辑时回填；字段组件由表单内部创建，目前要逐个 getField 再强转成 FormValueProvider（库里的 AstFormDialog 就自己写了取值和回填循环）
  - [P1] removeFieldSpec(String label) / rebuild() — 运行中增删字段行，或按产品类型切换 schema；build 之后规格被锁定（addFieldSpec/clearFieldSpecs 会抛 IAE，之后用 addField 补的字段 getField 也查不到），目前只能换一个新实例
  - [P1] addFieldChangeListener(BiConsumer&lt;String,String&gt;) — 字段联动（如选了「类型」后显隐其他字段或更换选项），目前要按 AstInput/AstSelect/AstSwitch 等具体类型分别挂监听
  - [P2] getFieldSpecs(): List&lt;FieldSpec&gt; — 读回已添加的规格，目前要用 toJson 往返只能自己另存一份列表
  - [P2] FieldSpec.placeholder/disabled/min/max，以及多选、时间、真正的单选组类型 — 提升 schema 的表达能力（RADIO 目前被转成 SELECT 下拉框）

## AstUpload
- 已具备：setUploadHandler（设 null 暂停、重新设置即开始派发，≈auto-upload=false + submit），addFiles（返回超出上限被拒的数量），setLimit/getLimit，setAcceptFilter，cancel(Item)（≈abort），retry(Item)，remove(Item)，clearFinished，setFormValue("")（≈clearFiles），addListener/removeListener，getItems，getFileCount/getFailedCount，getFileNames，getFormValue
- 缺失：
  - [P0] Item.getFile(): File — UploadHandler 只拿得到文件名和大小；通过内置「选择文件」或拖入加入的文件，业务代码拿不到路径，也就读不到内容、做不了真正的上传（只能借 acceptFilter 回调顺手记下文件名到 File 的对应关系）
  - [P1] Listener.onRemoved(Item)（或 addRemoveListener）— 行内 ×、remove、clearFinished、setFormValue 都不发通知，无法同步删除服务端已上传的文件或刷新外部状态
  - [P1] addRejectListener(BiConsumer&lt;File, RejectReason&gt;) — 通过选择器或拖入加入时，超出上限或被过滤掉的文件直接丢弃（addFiles 的返回值在内部被忽略），无法提示「最多 N 个」或「格式不符」（对应 el-upload 的 on-exceed/before-upload）
  - [P1] addUploadedItem(String name, long size) — 编辑场景下显示服务器上已有的附件（成功状态、可删除）；setFormValue 写入的文件名不会显示成列表行
  - [P1] setEnabled(boolean) 覆写（同时禁用内部各操作）— 继承来的版本禁用后，「选择文件」按钮、拖入、行内 × 和重试都仍然可用（el-upload disabled）
  - [P2] openFileChooser() — 从外部菜单或工具栏的「添加附件」打开内置选择器
  - [P2] setMultiple(boolean) — 只允许单个文件时，选择器仍可多选
  - [P2] addItemClickListener(Consumer&lt;Item&gt;) / 图片缩略图列表 — 双击行打开或预览文件（el-upload on-preview、list-type=picture）
  - [P2] retryAll() / cancelAll() — 网络恢复后批量重试，或整体中止
- 不适用：action/headers/data/name/with-credentials 等 HTTP 参数——传输由业务实现的 UploadHandler 负责，组件本身不依赖网络

## AstRadio
- 已具备：AstRadio(text)，getText，isSelected/setSelected，addItemListener/removeItemListener，doClick，setEnabled，setButtonStyle/isButtonStyle，setSize(int/SizeTier)/getSizeTier，Group.add，Group.getSelected，Group.clearSelection
- 缺失：
  - [P0] 覆写 isToggleMode()（已选中时点击不取消，如 return !isSelected()）— 用 jshell 实测：同组内再次点击已选中的项会取消选中，但 Group.getSelected() 仍返回该项，选中状态和取值对不上；使用方只能继承后重写
  - [P1] Group.addChangeListener(Consumer&lt;AstRadio&gt;) — 整组选中变化的回调（el-radio-group change），目前要给每个 AstRadio 挂 ItemListener 再筛出 SELECTED
  - [P1] Group.setSelectedIndex(int)/getSelectedIndex()（或按文本 setSelectedText(String)）— 编辑回填时按值选中；Group 不提供成员列表
  - [P2] Group.remove(AstRadio)/getRadios() — 选项随上级字段联动重新加载时移除旧项
  - [P2] setValue(Object)/getValue() — 显示文本和业务值分开（如「男」对应"M"）
  - [P2] Group.setEnabled(boolean) — 禁用整组（el-radio-group disabled）
  - [P2] 组内方向键切换选中 — 桌面单选组的键盘操作惯例
  - [P2] setText(String) — 运行中修改文案或切换语言（text 是 final）
- 不适用：name（原生 input 的分组属性）——互斥由 AstRadio.Group 实现

## AstCheckbox
- 已具备：AstCheckbox(text)，getText，isSelected/setSelected，addChangeListener/removeChangeListener(Consumer&lt;Boolean&gt;)，addItemListener，doClick，setEnabled，getFormValue/setFormValue，setButtonStyle/isButtonStyle，setSize(int/SizeTier)/getSizeTier；半选状态由 AstTriStateCheckBox 提供
- 缺失：
  - [P1] AstCheckbox.Group（add/remove、getSelectedTexts()/setSelectedTexts(Collection&lt;String&gt;)、setMin/setMax、整组变化回调）— 对应 el-checkbox-group 的多选取值、回填和数量限制（如最多选 3 个标签），目前要自己写循环和限制逻辑
  - [P2] setTrueValue(String)/setFalseValue(String) — 表单值映射成 1/0、Y/N（true-label/false-label），目前固定为 "true"/"false"
  - [P2] setText(String) — 运行中修改文案或切换语言（text 是 final）

## AstTriStateCheckBox
- 已具备：getState/setState(State)，isSelected，isIndeterminate，setSelected(boolean)，addItemListener/removeItemListener，doClick，setEnabled
- 缺失：
  - [P0] setIndeterminateOnClick(boolean)（关闭后，用户点击只在未选和选中之间切换，半选点击变选中；半选只能由 setState 设置）— 「全选/父节点」是这个组件的主要用途；用 jshell 实测：库里 AstTransfer 的全选框在一项都没选时点击会弹回未选，永远全选不了；要修正只能继承后重写 onActionPerformed
  - [P1] AstTriStateCheckBox(String text) / setText(String) — 没有标签文字，「全选」只能在旁边另放一个 JLabel，而点击这个标签不会切换复选框
  - [P2] addChangeListener(Consumer&lt;State&gt;) — ItemEvent 把半选映射成 DESELECTED，监听方要再调用 getState 才知道实际状态
  - [P2] 实现 FormValueProvider — 直接用 addField 放进 AstForm 会因为没有取值器而抛 IAE

## AstSwitch
- 已具备：isSelected/setSelected，addChangeListener/removeChangeListener(Consumer&lt;Boolean&gt;)，addItemListener，doClick，setEnabled，setDraggable/isDraggable，getFormValue/setFormValue
- 缺失：
  - [P1] setBeforeChange(Predicate&lt;Boolean&gt;)（返回 false 则阻止切换）— 设备启停等敏感开关需要先确认或经服务端校验再切换（el-switch before-change），目前只能切换后再 setSelected 改回去，事件会多触发一次
  - [P2] setLoading(boolean) — 异步切换期间显示加载状态并禁止点击
  - [P2] setActiveText(String)/setInactiveText(String)（含显示在开关内部的模式）— 开关旁边或内部的文案（active-text、inline-prompt）
  - [P2] setActiveValue(String)/setInactiveValue(String) — 表单值映射成 1/0、Y/N，目前固定为 "true"/"false"
  - [P2] setSize(int/SizeTier) — 尺寸固定为 48×26，AstForm.setSize 设置的尺寸档位对它不起作用

## AstRate
- 已具备：getValue/setValue(float)，AstRate(max,allowHalf,initialValue)（星数和半星），setReadOnly，setEnabled，setValueListener(Consumer&lt;Float&gt;)，getFormValue/setFormValue（自动限制范围并对齐步进），setStarSize，setSize(int/SizeTier)，←/→ 键盘调整，再点同一分值清零
- 缺失：
  - [P1] setDisplayValue(float)（只读时显示任意小数，按比例填充星形）— 展示平均分或供应商评分（如 3.7，el-rate 只读的典型用法），目前不是 0.5 的倍数就抛 IAE，绘制也只支持空星、半星、满星
  - [P2] addValueListener/removeValueListener — setValueListener 只能存一个，新设会覆盖旧的，而且无法移除（传 null 抛 IAE）
  - [P2] setShowScore(boolean)/setTexts(String...) — 在星星旁显示分值或「极差…惊喜」等说明文字
  - [P2] setClearable(boolean) — 再点同一分值清零的行为无法关闭（Element Plus 默认关闭），必填评分容易被误清
  - [P2] getMax()/isAllowHalf()/isReadOnly() — 构造时设定的参数之后读不回来
- 不适用：icon-classes/void-icon-class 等 CSS 图标类名——星形由 Swing 自己绘制

## AstSlider
- 已具备：AstSlider(min,max,value)，getValue/setValue(int，超出范围自动限制)，addChangeListener/removeChangeListener，setWheelEnabled/isWheelEnabled，键盘 ←/→/↑/↓/PgUp/PgDn/Home/End，setEnabled
- 缺失：
  - [P1] setStep(int)/getStep() — 按固定步长吸附（如音量 5 档、百分比 10 档），目前拖动精度固定为 1，键盘步长写死为 1 和 10
  - [P1] setMinimum(int)/setMaximum(int)/getMinimum()/getMaximum() — 量程随设备或参数切换，目前构造后既不能修改也读不回来
  - [P1] getValueIsAdjusting()（或松手时的提交回调）— 拖动过程中 ChangeListener 会不断触发，耗时查询需要「松手才执行」（对应 el-slider 的 change 与 input 两种事件）
  - [P2] setShowTooltip(boolean)/setTooltipFormatter(IntFunction&lt;String&gt;) — 拖动时用气泡显示当前值
  - [P2] setRangeMode(boolean) + getLowerValue()/getUpperValue() — 双滑块选择区间（如温度、价格区间）
  - [P2] setMarks(Map&lt;Integer,String&gt;)/setShowStops(boolean)/setVertical(boolean) — 刻度标注、间断点和竖向布局

## AstSegmented
- 已具备：addItem(String/AstIcon/String+AstIcon)（链式），getItemCount，setSelectedIndex/getSelectedIndex（-1 表示取消选中），addSelectionListener/removeSelectionListener(IntConsumer)，doClick（重新触发当前选中），setEnabled，←/→ 键盘，setSize(int/SizeTier)/getSizeTier
- 缺失：
  - [P1] removeItem(int)/clearItems()/setItems(String...) — 选项随上下文重建（如切换统计维度），目前只能添加不能删除，只能整体换一个组件
  - [P2] getItemText(int)/setSelectedText(String) — 按文案或值读写选中项，不用自己维护下标映射
  - [P2] setItemEnabled(int, boolean) — 禁用单个选项（el-segmented option.disabled）
  - [P2] setBlock(boolean) — 各选项等宽，撑满父容器宽度
  - [P2] setItemTooltip(int, String) — 只有图标的选项在悬停时显示提示

## AstCalendar
- 已具备：setSelected(y,m0,d)，getSelected()（返回 int[] 或 null），prevMonth/nextMonth，prevYear/nextYear，setDateListener(Consumer&lt;int[]&gt;)（仅用户点击时触发），点击上/下月补位日期时自动跳月并选中
- 缺失：
  - [P1] setDayRenderer(DayRenderer)（或 setDateMarkers(Map&lt;LocalDate,...&gt;)）— 日期格自定义内容（对应 el-calendar 的 dateCell，用于排班、节假日、到期标记），格子的位置尺寸是私有常量，目前只能继承后重写 paintComponent
  - [P1] addMonthChangeListener(Consumer&lt;YearMonth&gt;) + getDisplayedYearMonth()/setDisplayedMonth(YearMonth) — 翻月时按月加载标记数据、只跳转不选中；目前翻月会清空选中，而且无法读取或监听当前显示的月份
  - [P1] setFirstDayOfWeek(DayOfWeek) — 每周从周一开始（el-calendar first-day-of-week 默认为 1，也符合国内和 ISO 习惯），目前写死从周日开始
  - [P2] getSelectedDate(): LocalDate / setSelectedDate(LocalDate) / clearSelection() — int[] 加从 0 开始的月份容易用错，而且无法用代码清空选中
  - [P2] addDateListener/removeDateListener — 目前只能存一个监听、无法移除，代码调用 setSelected 也不会触发
  - [P2] setDisabledDates(Predicate&lt;LocalDate&gt;) — 禁止选择过去的日期或节假日
  - [P2] setDisplayRange(LocalDate start, LocalDate end) — 对应 el-calendar 的 range，按周显示自定义区间（如本周加下周的排班）
  - [P2] 方向键/Enter 键盘选日期 — 目前不能用键盘选日期

## AstCalendarHeatmap
- 已具备：AstCalendarHeatmap(data,scale)，setData/getData，setColorScale/getColorScale，setLegendEnabled/isLegendEnabled，悬停时格子描边
- 缺失：
  - [P1] 悬停提示 + setTooltipFormatter(BiFunction&lt;LocalDate,Double,String&gt;) — 查看某一天具体数值的主要方式；同类的 AstHeatmap 已内置 showTip，本组件悬停只描边不显示数值，格子位置是私有的，外部无法自行补上
  - [P1] addDateClickListener(BiConsumer&lt;LocalDate,Double&gt;)（或公开 dateAt(int x, int y)）— 点击某天查看当天明细（如报警或产量记录）
  - [P2] setDateRange(LocalDate from, LocalDate to) — 固定显示整年或指定区间；目前范围由数据中最早和最晚日期决定，最晚日期之后的格子不画
  - [P2] setSelectedDate(LocalDate) — 与明细表联动时高亮选中的日期
  - [P2] setValueDomain(double min, double max) — 固定颜色对应的数值范围，便于不同时期对比；目前随数据的最小、最大值变化
  - [P2] setFirstDayOfWeek(DayOfWeek) — 切换为每周从周日开始（GitHub 风格），目前写死从周一开始

### 域 3：按钮、标签与导航小组件（15 组件）

## AstButton
- 已具备：setText/getText，setType(int)/getType，setSize(int|SizeTier)，setPlain/isPlain，setTextStyle/isTextStyle，setLinkStyle/isLinkStyle，setRound，setCircle，setIcon/getIcon，setIconPosition(IconSide)，setLoading/isLoading，setLoadingText，addActionListener/removeActionListener，doClick，继承的 Space/Enter 激活与 setEnabled
- 缺失：
  - [P2] `setType(AstButton.Type)` 重载（及对应的枚举 getter） — 运行时换类型只能传 int（`Type.X.ordinal()` 或已弃用的常量），和构造器的枚举入口不对称。
  - [P2] `ActionListener[] getActionListeners()` — 宿主或测试要读出已注册的监听，AstCloseButton 已有这个方法。
  - [P2] `isRound()` / `isCircle()` / `getIconPosition()` / `getLoadingText()` / `getSizeTier()` — 工具栏统一换档或恢复样式前，需要读回当前状态。
  - [P2] `setMnemonic(int)` / `installAsDefault(JRootPane)` — 自建 JDialog 里需要 Alt 助记键和 Enter 默认按钮，但 JRootPane.setDefaultButton 只接受 JButton，只有 AstDialog 内置了 Enter=确认。
  - [P2] `setColor(Color)` — 对应 Element Plus 的 color，用于自定义品牌色按钮。
- 不适用：native-type（HTML 表单 submit/reset 语义；桌面端由 AstForm/AstDialog 的确认动作承担）。

## AstCloseButton
- 已具备：addActionListener/removeActionListener，removeAllActionListeners，getActionListeners，setOnClose(Runnable)，setColor，setHoverColor，setAlpha，setInteractive/isInteractive，setButtonSize，setEnabled（禁用时不拦截父组件事件），鼠标按下即派发
- 缺失：
  - [P1] `doClick()` 派发关闭事件（覆写 onActionPerformed，调用 fireClicked） — 组件可聚焦且绑了 Space/Enter，但继承来的 doClick 只走空钩子（实测触发 0 次），键盘用户关不掉 AstTag、AstAlert 等宿主。
  - [P2] `getColor()` / `getHoverColor()` / `getAlpha()` / `getButtonSize()` — 宿主换肤或联动动画时，需要读回当前颜色与尺寸。

## AstSplitButton
- 已具备：setText/getText，setAction(Runnable)，addActionListener/removeActionListener，setMenuSupplier(Supplier)（可返回 JPopupMenu 或 AstMenu），isMenuOpen，doClick（只触发主区），setSize(int|SizeTier)/getSizeTier，setEnabled（禁用时收起菜单），↓ 键开合菜单
- 缺失：
  - [P0] `showMenu()` / `hideMenu()` 公开，并同步菜单关闭状态 — 两条菜单路径都有问题，而 hideMenu 是 private，只能靠 setEnabled 关了再开或直接操作内部 AnimatedPopup：
    - 文档推荐的 AstMenu 路径：点选命令后弹层不关闭（实测动作已执行，弹层仍在）。
    - JPopupMenu 路径：菜单原生关闭后 isMenuOpen() 不复位，实测下次点箭头不弹出，要再点一次。
  - [P2] `addMenuItem(String text, Runnable action)` — 直接注册下拉命令，省去自建 AstMenu 再 setMenuSupplier 的样板。
  - [P2] `setType(AstButton.Type)` — 对应 Element 分体按钮的 type="primary"；现在底色固定为中性色。
  - [P2] `addMenuVisibilityListener(Consumer&lt;Boolean&gt;)` — 对应 Element 的 visible-change，菜单开合时懒加载或刷新菜单项。
  - [P2] `getAction()` / `getMenuSupplier()` — 读回当前配置。

## AstFloatButton
- 已具备：setIcon/getIcon，getTooltip，setCorner/getCorner（只表达视觉语义），addActionListener/removeActionListener（只有鼠标点击会派发），继承的 setToolTipText
- 缺失：
  - [P1] `doClick()` 派发并加禁用判断（覆写 onActionPerformed，fireClicked 里检查 isEnabled） — 两个问题：
    - 组件可聚焦，但 SPACE/Enter/doClick 都不派发（实测 0 次）。
    - setEnabled(false) 后鼠标点击仍然派发（实测 1 次）。
  - [P1] `attachTo(JLayeredPane host)` + `setOffset(int dx, int dy)` — setCorner 不参与定位，要吸附在角上并跟随宿主 resize，使用方得自己写 componentResized 重定位。
  - [P2] `setTooltip(String)` — tooltip 在构造时定死（final），之后改提示，getTooltip() 和 AccessibleName 不会跟着变。
  - [P2] `setType(...)` / `setShape(...)` / `setDescription(String)` / `setBadgeCount(int)` — 对应 AntD FloatButton 的次级色、方形、带文字、角标形态。
  - [P2] `AstFloatButtonGroup`（可展开子动作） — 把多个快捷动作收成一组（类注释列为 V1 不做）。
- 不适用：href/target（Web 链接跳转；Swing 里在 ActionListener 中调用 Desktop.browse 即可）。

## AstTag
- 已具备：setText/getText，setEffect(Effect)，setSize(int|SizeTier)，setEnabled（同时禁用 ×），setOnClosed(Runnable)（即 close 事件），close(Runnable)（程序触发关闭动画），继承的 addMouseListener（即 click 事件）
- 缺失：
  - [P1] `setType(Type)` / `Type getType()` — type 是 final，状态标签（如「运行中」变「停机」）要换颜色只能销毁重建并重排布局。
  - [P2] `setClosable(boolean)` / `isClosable()` — 运行时切换能否关闭，比如进入编辑模式才出现 ×。
  - [P2] `setBeforeClose(BooleanSupplier)` — 点 × 后立即开始收缩动画，无法拦截，做不了删除前确认；回调里不移除的话会留下 1px 宽的残影。
  - [P2] `getEffect()` / `getSizeTier()` — 读回当前样式和尺寸档。
  - [P2] `setColor(Color)` / `setRound(boolean)` — 对应 Element 的 color 自定义色和 Element Plus 的 round 圆角。
- 不适用：disable-transitions（动画由全局 Animator.setAnimationsEnabled 统一开关）。

## AstBadge
- 已具备：setContent，setCount，setDot，setType/getType，setMax/getMax，setHidden/isHidden（显隐控制），setSize(int|SizeTier)/getSizeTier
- 缺失：
  - [P2] `getCount()` / `isDot()` / `getContent()` — 未读数 +1 这类增量更新时需要读回当前值。
  - [P2] `setValue(String)` — Element 的 value 支持字符串（如 "new"、"hot"），这里只支持 int。
  - [P2] `setShowZero(boolean)` — 对应 Element Plus 的 show-zero，count 为 0 时仍显示 0。
  - [P2] `setOffset(int dx, int dy)` / `setColor(Color)` — 对应 Element Plus 的 offset/color，用于在圆形头像或图标按钮上微调角标位置、自定义颜色。
  - [P2] 没有 content 时按徽标自身尺寸布局（独立计数胶囊） — 用于列表行或导航项里的内联计数；现在没有内容时会退化成 48px 占位再加 16px 外扩。

## AstAvatar
- 已具备：三种构造 AstAvatar(char 或 Color+String 或 ImageIcon，加 size 与 AvatarShape)，setBadgeCount(int)，setBadgeDot(boolean)，继承的 addMouseListener（点击）
- 缺失：
  - [P1] `setIcon(ImageIcon)` / `setText(String)` — 内容字段全是 final；异步加载头像（先显示首字母，图片到了再替换）只能销毁重建并替换布局。
  - [P1] `setFit(Fit)`（默认 COVER：缩放后按圆形或方形裁剪） — 实测把 200px 图片放进 40px 圆形头像时按原尺寸绘制，不缩放也不裁剪，约 1500 个像素溢出圆外；真实照片得由使用方自己写缩放裁圆工具。
  - [P2] `setFallbackText(String)` — 对应 Element 的 error/fallback，图片加载失败时退回显示文字。
  - [P2] `AstBadge getBadge()`（或 setBadgeType/setBadgeHidden/setBadgeMax） — 在线状态绿点、角标封顶值等都要改内部角标。
  - [P2] `setAvatarSize(int)` / `setShape(AvatarShape)` — 运行时切换尺寸和形状（现在都是 final）。
- 不适用：srcSet/alt（Web 的响应式图源和 HTML alt；语义名走 AccessibleContext）。

## AstAvatarGroup
- 已具备：addMembers(String...)，clear，setOverflow/getOverflow（+N 尾枚），getMemberCount，setSize/getDiameter
- 缺失：
  - [P1] `setNameTooltipEnabled(boolean)`（保留成员全名，悬停到哪个成员就显示哪个） — 现在每个成员只存首字符，同姓成员分不清；想提示全名只能继承重写 getToolTipText，并自己复算包私有的叠放间距。
  - [P2] `setMaxCount(int)` — 对应 AntD 的 maxCount，自动折叠并算出 +N；现在要自己 subList 再 setOverflow。
  - [P2] `setMemberClickListener(Consumer&lt;String&gt;)` — 点击成员查看详情（类注释列为 V2）。
  - [P2] `removeMember(String)` / `setMembers(List&lt;String&gt;)` — 班组成员增量变更（现在只能 clear 后重新添加）。
  - [P2] `addMember(String name, ImageIcon photo)` — 图片头像成员（V1 只支持字符头像）。

## AstSteps
- 已具备：setSteps，setCurrent/getCurrent（即 active），next/prev，hasNext/hasPrev，getStepCount，setDirection，setStepStatus/getStepStatus（逐步覆盖，等价于 process-status/finish-status），setStepIcon/getStepIcon，setSimple/isSimple，←/→ 键切换
- 缺失：
  - [P1] 把 `setStepClickListener` 真正接上（加鼠标命中检测并派发，允许传 null 清除） — 现在只存了字段，组件上没有任何 MouseListener（实测点击触发 0 次），文档示例无效；要点击跳转只能自己挂监听，按私有布局几何推算步骤索引。
  - [P1] `addChangeListener(ChangeListener)` — ←/→ 键会悄悄改掉 current，宿主的内容区或向导页没法同步。
  - [P1] `setStepDescription(int idx, String text)` — 对应 Element el-step 的 description，用于审批流里的时间、处理人。
  - [P2] `setAllFinished()`（或允许 setCurrent(getStepCount())） — 表示整个流程已完成；现在会抛 IndexOutOfBoundsException，只能对末步 setStepStatus(FINISH) 变通。
  - [P2] `setStepTitle(int, String)` / `getDirection()` — 单独改某一步的标题；现在 setSteps 会把 current 和所有状态、图标一起重置。

## AstWizard
- 已具备：addStep（含带 StepValidator 的重载），StepValidator.validateMessage（错误提示行），next（带校验），previous，finish，setFinishAction，getStepCount，getCurrentStep
- 缺失：
  - [P1] `addStepChangeListener(BiConsumer&lt;Integer, Integer&gt;)` — 进入确认步要刷新汇总、切步时要保存草稿；现在没有切换通知，只能借 validator 或卡片的 componentShown 变通。
  - [P1] `setCurrentStep(int)` / `reset()` — 汇总页「返回修改第 1 步」、完成后「再建一单」都需要跳步；showStep 是 private，finish() 的注释却建议调用它。
  - [P2] `setCancelAction(Runnable)` — 桌面向导标准的「取消」按钮。
  - [P2] `setFinishLoading(boolean)` / `setFinishText(String)` — 完成时异步提交需要 loading 态防重复点击，也要能改按钮文案（内部按钮是私有的）。
  - [P2] `removeStep(int)` / `setStepSkipped(int, boolean)` — 按条件分支跳过某些步骤。

## AstDropdown
- 已具备：Item(label + ActionListener)（等价 command 事件，actionCommand 即 label），showDropdown/hideDropdown/toggle/isOpen（等价 Element Plus 的 handleOpen/handleClose），setInvokerText/getInvokerText，setEnabled（同时禁用触发按钮），构造时指定方向 BELOW/ABOVE/LEFT/RIGHT，点选后自动收起，9 项及以上自动出滚动条
- 缺失：
  - [P1] `setItems(Item...)` / `addItem(Item)` / `removeItem(int)` — 菜单项在构造时固定成数组，最近文件、随权限变化的菜单只能重建整个组件。
  - [P1] Item 加禁用态，并提供 `setItemEnabled(int, boolean)` — 对应 Element dropdown-item 的 disabled，用于按选中状态启停「批量删除」等项；现在 action 为 null 的项照样 hover 高亮、点了也会收起。
  - [P1] 弹层键盘选择（↑↓ 移动，Enter 触发） — 行可以获得焦点但 Space/Enter 不起作用，弹出时也不取焦点，键盘用户打开菜单后选不了项（AstContextMenu 已有这个能力）。
  - [P2] `addVisibilityListener(Consumer&lt;Boolean&gt;)` — 对应 Element 的 visible-change。
  - [P2] Item 增加 icon/divided 属性 — 对应 Element 的 icon/divided；现在每两行之间都固定画分隔线。
  - [P2] `setTrigger(Trigger.HOVER)` / `setHideOnClick(boolean)` — 对应 Element 的 trigger/hide-on-click。
  - [P2] `getInvoker()` 或支持自定义触发组件的构造器 — 触发器固定为 PRIMARY 实心按钮；想用「更多…」文字或图标触发，只能改用 AstContextMenu 自己定位。
- 不适用：teleported/popper-class/popper-options（Web 弹层挂载与 CSS 定制）。

## AstContextMenu
- 已具备：addItem（含 enabled 重载），addItemDanger，addDivider（可链式调用），getItemCount，show（按宿主相对坐标弹出），close，isShowing，键盘 ↑↓/Enter/Esc，可通过 AstTable.setRowContextMenuProvider / AstTree.setNodeContextMenuProvider 挂到宿主
- 缺失：
  - [P1] `attachTo(JComponent target)` / `attachTo(JComponent, Supplier&lt;AstContextMenu&gt;)` — 挂到普通组件时，要自己写跨平台的 isPopupTrigger 判断（pressed 和 released 都要判）以及 Shift+F10/菜单键，再调 show；它不是 JPopupMenu，用不了 setComponentPopupMenu。
  - [P1] `removeItem(int)` / `clear()` / `setItemEnabled(int, boolean)` — 只能追加；复用同一个实例时没法删项，也没法按上下文切换禁用，只能每次 new 一个。
  - [P2] `addSubmenu(String, AstContextMenu)`、图标、快捷键提示、勾选项 — 类注释已列为 V2。
  - [P2] `setOnClose(Runnable)` — 菜单关闭时做收尾，比如清掉右键行的高亮。

## AstCommandPalette
- 已具备：register（同 id 覆盖，可链式调用），unregister(id)，getCommandCount，setHotKey(KeyStroke)，showPalette/hidePalette/toggle/isOpen，getActiveIndex，输入即过滤，↑↓/Enter/Esc
- 缺失：
  - [P2] `getHotKey()` / `clear()` — 界面上提示快捷键时要读回热键；切换工作区时要整体重建命令表。
  - [P2] `register(...)` 增加带 shortcutText/icon/group 的重载 — 命令行里显示快捷键提示并分组。
  - [P2] `setPlaceholder(String)` — 搜索框的占位提示；现在只是 tooltip。
  - [P2] `addExecuteListener(Consumer&lt;String&gt;)` — 用于「最近使用」排序和埋点。
  - [P2] `setQueryProvider(Function&lt;String, List&lt;...&gt;&gt;)` — 按输入动态生成结果，比如输入单号直接跳到工单。

## AstAffix
- 已具备：AstAffix(JComponent)，getContent，bind(JScrollPane)/unbind（滚动时显示阴影），配合 JScrollPane.setColumnHeaderView 实现原生吸顶
- 缺失：
  - [P2] `isAffixed()` + `addChangeListener(ChangeListener)` — 对应 Element 的 change 事件，吸附状态变化时联动（比如切换成紧凑标题）；现在 isScrolled 是包私有。
  - [P2] `getBoundScrollPane()` — 读回绑定的滚动容器（AstBacktop 已有同名方法）。
  - [P2] `setPosition(Position.BOTTOM)` / `setOffsetTop(int)` — 对应 Element 的 position/offset，即吸底和「滚过某个位置才吸附」；V1 只支持列头常驻吸顶。
- 不适用：z-index（列头机制本身就在内容之上）。

## AstBacktop
- 已具备：bind(JScrollPane)/unbind/getBoundScrollPane（即 target），setVisibilityHeight/getVisibilityHeight，setSmoothScrollEnabled/isSmoothScrollEnabled，isScrollAnimating，继承的 addActionListener/setIcon（即 click）
- 缺失：
  - [P1] 公开 `backToTop()`，并让 doClick 和 Space/Enter 能触发回顶 — 回顶方法是包私有；从 AstFloatButton 继承来的键盘激活不派发监听（类注释说「含键盘路径」，实际无效）；所以 Ctrl+Home 快捷键或菜单项没法复用平滑回顶。
  - [P1] `setOffset(int right, int bottom)` + 自动角位定位 — 对应 Element 的 right/bottom；现在宿主得自己写 componentResized 来定位（和 AstFloatButton 一样）。

### 域 4：表格族（4 组件）

## AstTable
- 已具备：addRow/addRows/setRows/clearRows， getValueAt, getSelectedRow/setSelectedRow, getSelectedRows/setSelectedRows（toggle/全选等价：getModel().toggleSelectedViewRow/toggleSelectAll 双向镜像驱动 UI）, clearRowSelection/setSelectionMode（选择变化监听等价：getModel().addSelectionListener）, setSort（SortDir.NONE 即 clearSort 等价）, setFilter/clearFilter/getColumnFilter, findRow(s)/scrollToRow, setSummary/clearSummary, setRowClickListener/setRowDoubleClickListener, setContextMenu/setRowContextMenuProvider, setColumnRenderer/setColumnVisible/setColumnWidth, undo/redo/commitDirtyRows, addCellEditListener/addColumnValueListener/setPasteListener, setPageSize/setPage（内建分页）, setRowExpandText/setRowExpandRenderer
- 缺失：
  - [P0] void setValueAt(int row, int col, Object value) — 程序化更新单元格并刷新（后台任务回写状态列后重绘）；模型本体无单元格写 API，唯一通路是包私有内核 JTable.setValueAt（写编辑覆盖层），需暴露包装方法
  - [P0] void removeRows(int... rawRows)（含单行 removeRow）— 删除选中行并刷新；AstTableModel javadoc 明示 raw 行 append-only 无 removeRow，现状只能全量 setRows 重建（连带清空撤销栈/编辑覆盖层、O(n) 且排序筛选下视图行号易错）
  - [P1] void setEditable(boolean)（转发内核 setEditingEnabled）— 只读表格（禁双击/F2 编辑，如监控/日志表）；内核有此开关但包私有未暴露
  - [P1] void setRowExpanded(int rawRow, boolean) / expandAll() / collapseAll()（带刷新）— 程序化展开/收起详情行或树节点（搜索定位后自动展开、默认展开首行）；模型有 setRowExpanded/expandAll 但无变更通知、直调不刷新视图（类 javadoc 自认门面无程序化展开 API），需暴露包装方法
  - [P1] void insertRow(int index, Object... values) — 在指定位置插入行（前端插新记录）；现状只能重建数据集
  - [P2] int getSortLeaf() / SortDir getSortDir() — 门面读侧读当前排序须经 getModel()（模型有公开读口，等价可用，仅缺便捷口）
  - [P2] void setColumnEditor(String title, TableCellEditor editor) — 运行时注入任意 Swing 编辑器；配置期 EditorType（TEXT/NUMBER/CHECKBOX/COMBO/DATE）已覆盖常用场景，自定义编辑器类型（如第三方控件）无通道
  - [P2] 勾选列支持（el-table type="selection" 复选框列）— 功能上 Ctrl/Shift 行选择已覆盖，缺 Element 签名式的整列复选框视觉与表头全选勾
- 不适用：doLayout（继承 revalidate/doLayout 即得）；slot 自定义列模板（由 setColumnRenderer 渲染器通道 + AstTableColumn.editor 编辑器通道承担，属已具备）

## AstColumn
- 已具备：add(Component), add(Component, FILL_WIDTH), remove, removeAll, getMinimumSize
- 缺失：
  - [P2] void setGap(Space gap) — 运行时调整纵向间距；gap 仅构造器注入，改间距须重建容器
- 不适用：AstColumn 实为纵向布局容器（el-col 块级语义），并非 el-table-column 的对应物；el-table-column 的桌面等价物是 AstTableColumn 列定义（title/width/align/sortable/fixed/filterable/children + editor(EditorType)），其能力已并入上面 AstTable 条目审计

## AstPagination
- 已具备：setCurrentPage/getCurrentPage, setPageSize/getPageSize, setTotal/getTotalCount, getTotalPages, setSize(SizeTier)/getSizeTier, addPageChangeListener/removePageChangeListener, addChangeListener/removeChangeListener
- 缺失：
  - [P1] addPageSizeChangeListener(IntConsumer l)（或 setPageSize/setTotal 后统一触发变更回调）— 页大小/总数变化后数据面板需重新装载当前页；现 setPageSize/setTotal 静默 rebuild 不发任何事件（el-pagination size-change 等价）
  - [P2] 版面定制（如 setShowTotal(boolean)/setJumperVisible(boolean)）— 只需页码+跳页或隐藏「共 N 条」等分区时无法裁剪（el-pagination layout 等价）
- 不适用：page-sizes 用户选择器（桌面场景页大小由程序 setPageSize 设定，无内置 UI 必要）、hide-on-single-page、background 按钮风格

## AstTransfer
- 已具备：setChangeListener, setSelectedKeys/getSelected/getSelectedKeys, setFilterable/isFilterable, setSelectAllEnabled/isSelectAllEnabled, setTitles/getTitles, setButtonTexts/getButtonTexts, setEmptyText/getEmptyText, setSize(SizeTier)
- 缺失：
  - [P1] void setData(List&lt;Item&gt; items) — 运行时刷新数据源（后台重载选项列表）；数据仅在构造器注入，刷新须销毁重建组件并重挂监听/重设已选
  - [P1] void moveToRight() / moveToLeft()（连同公开勾选口 setCheckedKeys(boolean left, Collection&lt;String&gt;)）— 程序化批量转移（如自置工具栏「全部添加」按钮）；moveRight/moveLeft/checkAllVisible 均为私有/包私有，无任何程序化转移通路，需暴露包装方法
  - [P2] void clearQuery(boolean left) — 程序化清空左/右过滤框（el-transfer clearQuery 等价）；搜索框为私有 JTextField，刷新数据后残留过滤无法清除
  - [P2] addCheckChangeListener(boolean left, Consumer&lt;Set&lt;String&gt;&gt; l) — 勾选未转移阶段的联动预览（left/right-check-change 等价）；现仅转移完成时回调
  - [P2] Item 增加 disabled 字段（new Item(key, label, true)）— 禁用不可转移项置灰；Item 仅有 key/label
  - [P2] setFilterMethod(BiPredicate&lt;Item, String&gt; p) — 自定义过滤匹配规则；现固定 label 小写 contains
  - [P2] addChangeListener 多播支持（现 setChangeListener 单槽覆盖式，无 remove）— 多个模块各自关心选区变化时须自行聚合

### 域 5：树、菜单、页签、面包屑、锚点（5 组件）

## AstTree
- 已具备：setRoot/getRoot, expandAll/collapseAll, expandNode/collapseNode/toggleNode, selectNode/getSelectedNode（≈setCurrentKey/getCurrentKey）, setNodeClickListener/setNodeToggleListener/setNodeDoubleClickListener, setNodeContextMenuProvider, setCheckable/setNodeChecked, setCheckedRows/getCheckedRows（≈setCheckedKeys/getCheckedKeys，行号制）, checkAll/uncheckAll, addCheckListener/removeCheckListener, findNode/findNodeByUserObject/getNodeByPath（≈getNode）, scrollToNode, setChildLoader（懒装载≈lazy）, TreeNode.addChild/setExpanded/setSelected/setLazyChildren（模型级）, setNodeStyler/setNodeLabelFormatter/setNodeColor
- 缺失：
  - [P0] List&lt;TreeNode&gt; getCheckedNodes() / boolean isNodeChecked(TreeNode n) — 复选树读回勾选结果：checkStateOf 为包私有、getCheckedRows 只给行号且无公开行号→节点映射，使用者只能靠监听器自记全量勾选集（需暴露包装方法）
  - [P1] void appendChild(TreeNode parent, TreeNode child) / void removeNode(TreeNode n)（或 refresh()）— 运行时增删节点后视图不刷新：TreeNode.addChild/getChildren().remove 不触发 rebuildFlatRows/repaint，只能 setRoot(同根) 绕路；TreeNode 亦无 removeChild/setLabel 等模型方法
  - [P1] void filter(String query)（或 setFilter(Predicate&lt;TreeNode&gt;)）— el-tree filter 等价：搜索框过滤/高亮可见节点，设置页/权限树搜索高频
  - [P2] List&lt;TreeNode&gt; getHalfCheckedNodes() — el-tree getHalfCheckedKeys 等价（父半选态同样无公开读口）
  - [P2] 节点拖拽移动（el-tree draggable）— 桌面树 DnD 排序/移动节点需自接 Swing DnD
- 不适用：v-model/slot 自定义节点内容（Swing 经 setNodeStyler/setNodeLabelFormatter/userObject 等价）；show-checkbox prop（setCheckable 等价）

## AstMenu
- 已具备：addMenuItem(label[,icon],action), addSubMenu(label[,icon],subLabels,subActions), setActive(parent,sub)/getActiveIndex/getActiveSubIndex（≈default-active）, setExpanded(index|-1 全收)/toggleExpanded/isExpanded/getExpandedIndexes（≈open/close）, setUniqueOpen/isUniqueOpen（≈unique-opened）, setMode(Mode)/isVertical, setSidebarWidth, setItemIconForLastEntry, 每项 Runnable action 回调（≈select 事件）, 键盘方向键导航
- 缺失：
  - [P1] void removeMenuItem(int index) / void clearMenuItems() — 菜单项只增不减：权限裁剪/动态菜单只能整组件重建（entries 无删除与清空入口）
  - [P1] void setItemEnabled(int index, boolean enabled) — Element disabled 项级禁用：仅有组件级 setEnabled，无法灰化单个项/子项
  - [P2] int getItemCount() / String getItemLabel(int index) — 菜单内容读回（构建后无法按索引查询）
  - [P2] Consumer&lt;Integer&gt; 展开回调 addExpandListener（≈menu-open/menu-close 事件）— 编程式/用户展开收起无通知，懒加载子菜单场景需自行 hook
  - [P2] void setItemLabel(int index, String label) / addSubItem(int parent, String label, Runnable action) — 动态改项文字与追加子项
- 不适用：router 联动/default-active 路由绑定（桌面经 setActive 等价）；horizontal 模式 open/close（弹层由 hover/点击自动管理，同 Element 语义）

## AstTabs
- 已具备：addTab, removeTab（≈removePane，含选中迁移与关闭监听）, setSelectedIndex/getSelectedIndex/getSelectedTitle（≈currentName/v-model）, addChangeListener/removeChangeListener（≈tab-change）, setTabClosable/isTabClosable + addTabCloseListener（≈closable）, setTabEnabled/isTabEnabled（≈disabled）, setTabIcon/getTabIcon, setMode(MODE_*)/isVertical, setSidebarWidth, 键盘方向键导航
- 缺失：
  - [P1] void setTabTitle(int index, String title) — 标题动态更新（编辑器页签未保存加 \*、重命名）：titles 私有且无写口，只能移除重建
  - [P1] void setBeforeLeaveListener(Function&lt;Integer,Boolean&gt; guard)（≈before-leave）— 切换/关闭前拦截确认（脏表单保护）：ChangeListener 只能事后通知，无法否决
  - [P2] int getTabCount() / String getTabTitleAt(int) / JComponent getTabComponentAt(int) — 页签枚举与当前内容组件读回（调用方可自存引用，故 P2）
  - [P2] void insertTab(int index, String title, JComponent panel) — 指定位置插入页签（≈JTabbedPane.insertTab）
- 不适用：slot 自定义页签头（自绘标题，无渲染器挂点，如需可列后续增强）；tab-remove 事件已由 addTabCloseListener 等价覆盖

## AstBreadcrumb
- 已具备：setItems/getItems（动态设置/读回路径）, setSeparator, setItemClickListener（点击段索引回调≈to 跳转）, setItemIcon, 末段当前页加粗不可点（EP 语义）, hover 下划线动画
- 缺失：
  - [P2] void addItem(String item) / void removeItem(int index) — 逐级下钻/回退时增量增删段：现须 getItems 复制改后整体 setItems（可用但繁琐）
  - [P2] String getSeparator() / void setItemClickable(int, boolean) — 分隔符读回；个别段强制可点/不可点（如首页图标段替换）
- 不适用：router-link/to 属性（桌面经点击回调索引跳转等价）

## AstAnchor
- 已具备：bind(JScrollPane)/unbind（滚动 spy 联动高亮）, setActive(JComponent)/getActive, getAnchorCount, AnchorItem(label,target), 点击锚点内置 scrollRectToVisible 定位（≈scrollTo 的点击路径）, 阈值内越顶激活判定
- 缺失：
  - [P1] void scrollTo(int index)（或 scrollToAnchor(JComponent)）— 编程式滚动定位（el-anchor scrollTo）：需复现内部「目标 ±24px 阈值矩形 + scrollRectToVisible + setActive」几何才能对齐点击效果（需暴露包装方法）
  - [P2] AnchorItem getAnchorAt(int) / List&lt;AnchorItem&gt; getAnchors() — 锚点集读回（label/目标构造后不可枚举）
  - [P2] void addAnchor(AnchorItem) / void removeAnchor(int) — 页面分区动态加载/卸载时增删锚点（items 构造后固定）
  - [P2] Consumer&lt;Integer&gt; 激活变化/点击回调（≈change/click 事件）— 联动其他导航 UI 无通知口
- 不适用：横向方向 anchor（V1 仅纵向，源码已注明边界）；offset 滚动偏移量（THRESHOLD=24 固定，如需自定义属 P2 增强）

### 域 6：弹窗与全局反馈（6 组件）

## AstDialog
- 已具备：静态 show 两重载（自定义按钮文字+ResultCallback 回调）， RESULT_OK/RESULT_CANCEL 结果码, setDefaultDismissOnMaskClick/isDefaultDismissOnMaskClick（close-on-click-modal 全局等价物）, setDefaultDragEnabled/isDefaultDragEnabled（标题栏拖动）, makeCard, 内置 Esc=取消/Enter=确认/× 关闭/焦点陷阱/模态遮罩, 非 EDT 自动转 EDT
- 缺失：
  - [P0] public static void close(Window owner, int resultCode)（或 show 返回句柄提供 close/confirm）— 异步保存完成后编程式关闭对话框（Element v-model=false 高频等价场景），现须摸 GlassPane 且 DialogCardPanel.triggerConfirm/triggerCancel/finalizeCancel 均为包私有，需暴露包装方法
  - [P1] before-close 关闭前拦截钩子（如 show 增加 BeforeCloseCallback 或句柄 setBeforeClose）— 表单未保存/加载中阻止用户经 × /Esc/遮罩关闭，现所有关闭路径无拦截点
  - [P2] public static boolean isShowing(Window owner) — 查询宿主是否有对话框打开（防重复弹）
  - [P2] 卡片标题动态更新 card.setTitle(String) — title 为构造终态，弹窗打开后无法按状态改标题
  - [P2] 每次调用级的点遮罩关闭/拖动开关 — 现仅全局静态默认，无法按弹窗差异化
  - [P2] 非模态选项 — Element modal=false 对应（工具型/浮动窗口）
- 不适用：appendToBody/destroy-on-close（GlassPane 宿主内挂载，生命周期随卡片移除即终结）；width prop（由 body 首选尺寸推导，320~720 钳制）

## AstDrawer
- 已具备：静态 show 两重载（四方向+尺寸+onClosed 关闭回调）, 内置点遮罩关闭/Esc 关闭/× 关闭, setResizeEnabled/isResizeEnabled（边缘拖宽）, 焦点陷阱, 宿主 resize 自动重排, body 自动滚动, 非 EDT 自动转 EDT
- 缺失：
  - [P0] public static void close(Window owner) — 抽屉内业务按钮（保存/完成）编程式关抽屉（类注释宣称「或调用 close()」但 DrawerPanel 为包私有类且 close() 包私有，卡片存于 RootPane clientProperty），需暴露包装方法
  - [P1] before-close 关闭前拦截钩子 — 关抽屉前校验未保存表单（Element el-drawer before-close），× /Esc/遮罩路径均无拦截点
  - [P2] public static boolean isShowing(Window owner) — 查询抽屉是否打开
  - [P2] 单次 show 级关闭遮罩开关 — 现强制点遮罩即关（close-on-click-modal 恒 true，表单型抽屉易误触）
  - [P2] 标题动态更新 setTitle(String) — title 为构造终态
- 不适用：appendToBody、v-model（静态 show/onClosed 已覆盖开关语义）

## AstMessageBox
- 已具备：静态 alert 两重载（INFO 默认/五类型）, 静态 confirm 两重载, ConfirmCallback.onConfirm/onCancel 回调, MessageBoxType 五类型（i18n 标题/矢量图标/语义色）, makeIconPanel；i18n 按钮文字与标题
- 缺失：
  - [P1] static prompt(owner, title, message, inputValue, PromptCallback) — ElMessageBox.prompt 输入框（重命名/输入原因），现须自拼 body+AstDialog，需暴露包装方法
  - [P2] 自定义按钮文字入口 — AstDialog 已有 okText/cancelText 通道但便捷方法未透传（confirmButtonText/cancelButtonText）
  - [P2] distinguishCancelAndClose 等价 — onCancel 合并了取消按钮与 × /Esc 关闭，调用方无法区分两种放弃
  - [P2] 编程式关闭当前消息框 — 随 AstDialog 的 P0 项（owner 级 close）
- 不适用：无

## AstMessage
- 已具备：静态 show 三重载（时长/key 合并）, info/success/warning/error(owner,text) 与全局 info/success/warning/error(text)（自动解析活动窗口）, setMaxVisible（上限+FIFO 排队）, getVisibleCount(owner), key 合并语义（同 key 更新文本+复位时长+置顶，AntD message 等价）, owner 关闭自动清算, 非 EDT 自动转 EDT
- 缺失：
  - [P1] public static void close(Window owner, String key)（或 show 返回句柄 close()）— 长驻提示（如「同步中…」）任务完成后主动收掉；源码注释明言「无手动关闭 API」，disposeAllForTest 为包私有，需暴露包装方法
  - [P1] public static void closeAll(Window owner) / closeAll() — ElMessage.closeAll 等价物，切视图清空全部 toast，需遍历内部 openPerOwner 注册表
  - [P2] durationMs=0 不自动关闭（sticky）语义 — 现 ≤0 一律取默认 3000ms，配合手动关闭才能实现进度型提示
  - [P2] onClose 关闭回调注册 — ElMessage onClose，提示消失后联动刷新状态
  - [P2] showClose 手动 × 关闭单条 — 卡片上无可点击关闭件
- 不适用：position（Element Message 固定顶部居中，实现同为固定，一致）

## AstNotification
- 已具备：静态 show 四重载（时长/四角 Position/onClose 关闭回调）, info/success/warning/error(title,message) 全局便捷, 手动 × 关闭单条, dismissAll(owner)/dismissAll()（ElNotification.closeAll 等价）, setMaxVisible/getVisibleCount（上限+FIFO）, 四角独立堆叠与关闭补位, preview(type,title,message), owner 关闭自动清算
- 缺失：
  - [P1] 单条编程式关闭（show 返回句柄 close() 或按 key close(owner,key)）— 「下载完成」收掉进度通知、任务结束主动关指定条目；hideCard 为包私有且 show 无返回句柄，需暴露包装方法
  - [P1] onClick 通知体点击回调（show 增加 onClick 参数或句柄 setOnClick）— ElNotification.onClick，点通知卡打开详情页/定位记录；卡片仅命中关闭 × 区域，正文点击无响应
  - [P2] durationMs=0 sticky 语义 — 现 ≤0 取默认 4500ms，进度型通知无法常驻
  - [P2] showClose 开关 — 现 × 恒显示，无法按需隐藏
  - [P2] offset 自定义偏移 — Element offset prop，避让自绘角标等
  - [P2] 显示后更新 title/message — 两者为构造终态，进度刷新场景不可用
- 不适用：custom-class/appendToBody（主题 token 与 ScreenLayer 屏幕级挂载已覆盖）

## AstAlert
- 已具备：构造器 (Type,title,desc,closable)（含 deprecated int 常量兼容通道）, close(Runnable onClosed) 编程式关闭（淡出+高度回缩+完成回调）, closable 手动 × 关闭, setEnabled（禁用灰化 × ）, 内置入场/退场动画, 描述自动换行（2 行截断）, getAccessibleContext（语义名=标题）, JComponent 标准继承 API
- 缺失：
  - [P1] 用户手动关闭事件注册（addCloseListener(Runnable)，× 路径应触发已注册监听）— el-alert @close 等价；现 × 点击硬编码空回调，用户手关后调用方不知情，且关闭动画结束会恢复完整 preferred 高度但不再绘制，组件残留整高空白占位
  - [P2] setTitle/setDescription/setType/setClosable — 四属性均构造终态，无法按状态更新文案/类型/可关性
  - [P2] close-text 自定义关闭文字 — Element close-text prop，现固定 × 图标
- 不适用：center/effect（排版变体，主题体系另行治理）

### 域 7：悬浮层与加载（8 组件）

## AstTooltip
- 已具备：attach(target,text[,dir][,effect])，attachDynamic(target,provider[,dir,effect])（按鼠标悬停点算出文案），detach(target)，setShowDelay/getShowDelay/resetShowDelay（全局生效），Effect.DARK/LIGHT
- 缺失：
  - [P1] static void show(JComponent target) / static void hide() / static boolean isShowing(JComponent target) — 用代码控制显示和隐藏（对应 Element 的 manual + v-model:visible），用于点「复制」后弹出「已复制」、校验失败提示、键盘焦点到达时提示。现在 mousePressed 反而会把气泡收起。
  - [P1] 把 attachDynamic(JComponent, Function&lt;Point,String&gt;, AnimatedPopup.Direction, Effect, Function&lt;Point,Rectangle&gt; anchor) 改为 public（现在是包私有）— JTable/JList/JTree 和自绘网格要把提示对准鼠标所在的单元格，公开的四参版只能对准整个组件，大表格上气泡会离单元格很远。需暴露包装方法。
  - [P2] static void setText(JComponent target, String text) / static String getText(JComponent target) / static boolean isAttached(JComponent target) — 原地改文案（显示中立即刷新）和查询绑定状态。现在只能重新 attach，会收起当前气泡，还要重新传方向和主题。
  - [P2] static void setEnabled(JComponent target, boolean enabled) — 对应 Element 的 disabled，临时禁用但保留绑定配置。现在只能 detach 后再 attach。
  - [P2] attach(…, int showDelayMs) 和 hideAfter 自动消失 — Element 的 open-delay/hide-after 按实例设置；现在 setShowDelay 对所有目标生效，也没有自动消失。
  - [P2] 支持多行文案或 setMaxWidth(int) — 用 attach 设的文案只显示一行，超过 320px 被省略号截断（Element 的 content 可以多行）。
- 不适用：popper-class / transition / teleported / raw-content(HTML) 这类 DOM/CSS 专属项（样式由主题和 Effect 负责）。

## AstRichTooltip
- 已具备：AstRichTooltip(title,description)（描述按 \n 分段），getTitle()，getParagraphs()，static show(invoker,title,description)，static hide()，悬停注册走 AstRichTooltipManager
- 缺失：
  - [P2] static void show(Component invoker, AstRichTooltip tip) — 用已构造好的实例手动弹出。showNow 是包私有，公开的 show 只接受字符串。需暴露包装方法。
  - [P2] static void show(Component invoker, String title, String description, AnimatedPopup.Direction dir) — 现在方向固定为 BELOW。放不下时 AnimatedPopup 会自动翻转，所以定 P2。
  - [P2] static boolean isShowing() — 查询当前有没有富提示在显示，用于切换或去重判断。
  - [P2] AstRichTooltip(String title, String description, Icon icon) / setFooter(String) — 对应 Radiance RichTooltip 的主图标和脚注区（快捷键、帮助说明）。要放任意组件现在只能改用 AstPopover(HOVER)。
- 不适用：Element 没有独立的富提示组件（对应 el-tooltip 的 content 插槽）。

## AstRichTooltipManager
- 已具备：getInstance()，register(component,tooltip)（重复注册就是替换内容），unregister(component)
- 缺失：
  - [P2] setShowDelay(int) / getShowDelay() — 悬停延迟写死 500ms。AstTooltip 和 AstPopover 都能配置并走主题 token，对应 Swing 的 ToolTipManager.setInitialDelay。
  - [P2] AstRichTooltip getTooltip(Component) / boolean isRegistered(Component) — 动态界面做增量更新、避免重复注册时需要查询注册状态。
  - [P2] setEnabled(boolean) — 全局开关，用于「显示提示」偏好设置，对应 ToolTipManager.setEnabled。
- 不适用：无（本组件是管理器，能力边界即上）。

## AstPopover
- 已具备：AstPopover(title,body,dir[,triggerText])，wrap(invoker,title,body,dir)，showPopover()，hidePopover()，toggle()，isOpen()，setTrigger/getTrigger(CLICK/HOVER)，setTitle/getTitle，setBody/getBody（打开时直接刷新），setShowDelay/getShowDelay，setHideDelay/getHideDelay
- 缺失：
  - [P1] addOpenChangeListener(Consumer&lt;Boolean&gt;)（或 setOnShow/setOnHide(Runnable)）— 对应 Element 的 show/hide 事件。点外部或按 Esc 关闭时只在内部 dismissListener 里改了 open，调用方收不到通知，所以做不了懒加载 body、打开时刷新数据、同步触发按钮的选中状态。
  - [P1] showPopover(Component anchor, Rectangle area)（虚拟触发，对应 Element Plus 的 virtual-ref）— 弹层只能对准 AstPopover 自己，wrap 会把 invoker 挪进 AstPopover 内部。JTable 单元格、JTree 节点、已经放进布局的组件都没法弹详情卡。
  - [P2] setDirection(AnimatedPopup.Direction) / getDirection() — 方向在构造后就固定了（AstPopconfirm 已有同名 API）。
  - [P2] Trigger.MANUAL / Trigger.FOCUS — 对应 Element 的 manual/focus。CLICK 模式下点触发件一定会切换，没有纯代码控制的模式，键盘用户也没有焦点触发。
  - [P2] setTriggerText(String) — 类 javadoc 示例写了 pop.setTriggerText("点我")，但这个方法不存在。内置触发按钮是私有的，构造后改不了文案。
  - [P2] setWidth(int) 和无标题形态（setTitle(null) 时隐藏标题栏）— 卡片宽度由 body 推算，硬限制在 240–520，高度不超过 480；标题必填，空串也占 36px 标题栏（Element 的 title 可选，width 可设）。
  - [P2] setCloseOnClickOutside(boolean) — AnimatedPopup 已有 setDismissOnOutsideClick，但 popup 是私有的，常驻型面板做不了。需暴露包装方法。
- 不适用：popper-class / transition / offset / teleported / append-to-body 这类 DOM 定位样式项（由 AnimatedPopup 的方向、自动翻转和窗口内限位负责）。

## AstPopconfirm
- 已具备：AstPopconfirm(invoker,message)，AstPopconfirm(message,triggerText)，wrap(invoker,message)，showPopconfirm()，hidePopconfirm()，toggle()，isOpen()，setOnConfirm(Runnable)，setOnCancel(Runnable)，setMessage/getMessage，setConfirmText/getConfirmText，setCancelText/getCancelText，setConfirmType/getConfirmType，setIconType（传 null 实际是隐藏图标，相当于 hide-icon），setDirection/getDirection
- 缺失：
  - [P1] showPopconfirm(Component anchor, Rectangle area)（虚拟锚点）— 类文档主打「表格行删除」，但 JTable 单元格里的按钮只是渲染器画出来的图像，不能 wrap；弹层又只能对准 AstPopconfirm 自己。
  - [P2] getIconType() — 有 setter 没有 getter。另外 setIconType(null) 实际隐藏图标，和 javadoc 说的「null 恢复默认 QUESTION」不一致。
  - [P2] setCancelType(AstButton.Type) / setIconColor(Color) — 对应 Element 的 cancel-button-type / icon-color。现在取消按钮固定 DEFAULT，图标固定主色，警告类确认想用 warning 色做不到。
  - [P2] addOpenChangeListener(Consumer&lt;Boolean&gt;) — 按 Esc 或点外部关闭不触发任何回调（onCancel 只在点【取消】时触发），「关闭后取消行高亮」这类联动收不到通知。
- 不适用：teleported / persistent 这类 DOM 挂载项。

## AstTour
- 已具备：AstTour(TourStep...)，TourStep(target,title,desc)（target=null 时居中显示说明），start(JRootPane)，next()（最后一步即完成），previous()，end()，isActive()，getCurrentIndex()，getStepCount()，setOnFinished(Runnable)，键盘导航（→/Enter 下一步、← 上一步、Esc 结束），高亮区内鼠标可直接操作目标
- 缺失：
  - [P1] goTo(int index)（或 start(JRootPane, int startIndex)）— 对应 Element 的 v-model:current，用于接着上次的进度继续引导、从帮助菜单直接跳到某一步。现在 start 总是从 0 开始，只能连续调用 next()。
  - [P1] setOnStepChange(IntConsumer) — 对应 Element 的 change 事件。目标在没选中的 Tab、折叠面板里或滚出可视区时，要在切步前先让它可见（目标不 isShowing 时会退化成居中卡片）；也可用于埋点。
  - [P1] setShowClose(boolean)（卡片上的关闭/跳过按钮）— 卡片只有「上一步/下一步/完成」，只用鼠标的用户没法中途退出（只能按 Esc）。Element 的 show-close 默认开启。
  - [P1] setMaskBlocking(boolean) / setTargetAreaClickable(boolean)，并修复默认的拦截行为 — 用合成点击实测：遮罩层没挂鼠标监听，在高亮区外点击会直接穿透到下面的组件，和 javadoc 说的「鼠标全拦截」不符。引导期间防误操作因此失效，调用方只能自己去 getGlassPane 上加监听。高亮区内放行也关不掉（对应 Element 的 target-area-clickable）。
  - [P2] setOnClose(IntConsumer)（区分完成和中途关闭）— setOnFinished 在完成和 Esc/end() 中止时都会触发（Element 把 finish 和 close 分开），做不了「跳过后下次再提示」。
  - [P2] addStep(TourStep) / setSteps(List&lt;TourStep&gt;) / getStep(int) — 步骤在构造时固定，按权限或可见面板动态组装只能重建实例。
  - [P2] setMaskColor(Color)、TourStep 级 placement、自定义卡片内容 JComponent、按钮文案 — 对应 Element 的 mask / placement / 默认插槽 / next-button-props。现在遮罩色写死为 α115 的黑色。
- 不适用：z-index / teleported / append-to 这类 DOM 层级项（Swing 用 glassPane 承载）。

## AstLoading
- 已具备：AstLoading(Mode,target)（WRAP 包裹目标 / FULLSCREEN 作为 glassPane），showLoading(text)，hideLoading()，isLoadingVisible()，getText()，setDelay/getDelay（防闪烁），setBgColor/getBgColor，setSpinnerSize/getSpinnerSize，getMode()，getTarget()，getOverlayAlpha()
- 缺失：
  - [P1] static AstLoading service(Component anyInWindow, String text)（全屏便捷入口，对应 ElLoading.service({fullscreen:true})）— FULLSCREEN 现在要调用方自己 frame.setGlassPane(loader)，深层面板拿不到 frame 就得自己写代码找窗口；装上后会一直占着 glassPane，和 AstTour 这类同样替换 glassPane 的组件冲突。需暴露包装方法。
  - [P2] setText(String) — 加载中更新进度文案（如「导入 3/10…」）。可以用 showLoading(新文案) 代替，但 delay&gt;0 时 WRAP 模式下新文字要等延迟到期才重绘（showLoading 不触发重绘，转圈动画只刷新转圈那一块）。
  - [P2] setSpinner(Icon) — 自定义加载指示器，对应 Element 的 element-loading-spinner/svg。
  - [P2] setCancelAction(String text, Runnable onCancel) — 导出、批量提交这类长任务全屏冻结时没有取消入口（卡片上只有转圈和文字）。
- 不适用：lock（锁定 body 滚动）/ custom-class 这类 DOM/CSS 项；v-loading 指令由 WRAP 包裹构造代替。

## AstProgressOverlay
- 已具备：install(JComponent)（不改动原布局，直接盖在所在 JLayeredPane 上，跟随目标移动和缩放，同一目标重复调用返回已有句柄），Handle.remove()（淡出后移除，可重复调用），Handle.isInstalled()
- 缺失：
  - [P1] install(JComponent target, String text) + Handle.setText(String) — 遮罩只有转圈没有文字（缺 v-loading 的 element-loading-text）。「不改布局 + 有文字」才是 v-loading 的直接等价物；现在本组件缺文字，AstLoading 有文字却要把目标挪进自己内部。
  - [P1] static &lt;T&gt; SwingWorker&lt;T,Void&gt; run(JComponent target, AsyncTasks.BackgroundTask&lt;T&gt; task, AsyncTasks.SuccessCallback&lt;T&gt; onSuccess, AsyncTasks.FailureCallback onFailure) — 装遮罩、后台执行，成功、失败、取消都自动移除遮罩。按现行文档要在两个回调里各写一次 handle.remove()；而 worker.cancel(true) 之后所有回调都会跳过，遮罩永远不会移除。
  - [P2] Handle.setProgress(int percent)（确定进度）— 导入导出这类长任务需要显示百分比；组件名叫 ProgressOverlay，实际只有不确定进度的转圈。
  - [P2] static boolean isInstalled(JComponent target) / static void remove(JComponent target) — 没保存句柄时按目标查询或移除。install 虽然可以重复调用来取回句柄，但对还没装遮罩的目标会顺带装上一个。
  - [P2] install(JComponent target, int delayMs) — 延迟显示防闪烁（和 AstLoading.setDelay 一样），短请求不闪遮罩。

### 域 8：数据展示 A（9 组件）

## AstDescriptions
- 已具备：AstDescriptions(int columns)，getColumns()，setTitle()/getTitle()，setBorderVisible()/isBorderVisible()，setLabelAlign()/getLabelAlign()，addItem()（单列与 span 跨列两个重载），setValue()（按 label 更新单个字段的值），clearItems()（配合 addItem 实现整体刷新），getItemCount()，截断项悬停 tooltip（内建）
- 缺失：
  - [P1] setColumns(int columns) — 列数在构造时就定死（final）。窗口缩放或切换分栏时没法从 3 列改成 2 列，只能重建组件再把条目全部加回去（el-descriptions 的 column 属性是响应式的）
  - [P1] addItem(String label, JComponent value, int span) — 详情页的值格里要放状态 AstTag、关联单号链接或复制按钮（对应 el-descriptions-item 默认 slot），现在只支持纯文本
  - [P2] removeItem(String label) / insertItem(int index, String label, String value, int span) — 按单据状态显示或隐藏单个字段（如只有返工单才显示「返工原因」），现在要先 clearItems 再全部加回去
  - [P2] getValue(String label) — 和 setValue 对应的读取方法，用于联动校验或复制当前值
  - [P2] setItemStyle(String label, Color valueColor, boolean bold) — 超差或异常值标红、金额加粗（对应 label-class-name/content-class-name）
  - [P2] setExtra(JComponent extra) — 在标题栏右侧放「编辑」「导出」等操作（对应 el-descriptions 的 extra slot）
  - [P2] setDirection(Direction direction) / setSize(SizeTier size) — 窄侧栏里 label 在上、value 在下，以及高密度的紧凑行高（对应 el-descriptions 的 direction/size）
- 不适用：无

## AstStatistic
- 已具备：构造器（label + 初值），setValue(double)（数值滚动动画/关闭动画时直接显示终值），getValue()，getDisplayed()，setLabel()/getLabel()（≈title），setFormat()/getFormat()（用 DecimalFormat 可覆盖 precision/千分位/小数分隔符/文本前后缀），setDelta()/clearDelta()/getDelta()，attachSparkline()/detachSparkline()/hasSparkline()
- 缺失：
  - [P1] startCountdown(long targetEpochMillis, String pattern) / stopCountdown() / setOnFinish(Runnable onFinish) — 换班、批次完成、锁定超时等倒计时，以及到点回调（对应 el-statistic 的 time-indices、finish 事件和 suspend）。整个库都没有倒计时实现，现在只能自己写 Timer 每秒调 setValue，再配一个自定义 Format
  - [P2] setPrefix(String prefix) / setSuffix(String suffix) — 「¥」「件/h」这类单位要用小字号单独排版，setFormat 只能用同一字号拼进数字串
  - [P2] setValueColor(Color color) — 超过阈值告警时把数值标红（对应 el-statistic 的 value-style）
  - [P2] setValue(double v, boolean animate) — 1Hz 实时采集这类高频刷新，或首屏回填数据时，需要按实例跳过滚动动画；现在没有实例级的动画开关
  - [P2] setDeltaInverted(boolean inverted) — 不良率、成本这类「上升就是变差」的指标，▲ 应该显示 danger 色；现在固定为 ▲ success、▼ danger
- 不适用：无

## AstTimeline
- 已具备：AstTimeline(List&lt;Item&gt;)，setItems(List&lt;Item&gt;)（整组替换），addItem(Item)（追加到末尾），Item 构造（timestamp/title/description/type/icon/content 自定义内容组件），setCardEnabled()/isCardEnabled()，描述被截断时悬停显示「查看全部」气泡（内建）
- 缺失：
  - [P1] getItems() / getItemCount() — 组件没有任何读取方法。做增量操作（改最后一个节点、按条数判断）时，调用方只能自己另存一份列表
  - [P1] setItem(int index, Item item) — 审批或工序节点的状态要单独更新（进行中→已完成）。Item 的字段全是 final，现在只能整组 setItems
  - [P1] clearItems()（同时允许 setItems 传空列表） — 切到还没有事件的记录时，setItems(emptyList) 会抛 IAE（构造器也不接受空列表），只能把整个组件换成 AstEmpty
  - [P1] addItemClickListener(IntConsumer listener) / itemIndexAt(Point p) — 点击节点打开事件详情。判断点中了哪个节点要用私有字段 itemTop/itemH，需暴露包装方法
  - [P2] removeItem(int index) / insertItem(int index, Item item) — 撤回某条记录，或在中间补录节点
  - [P2] setReverse(boolean reverse) — 日志流中最新事件排在最上面（对应 el-timeline 的 reverse），现在 addItem 只能加到末尾
  - [P2] scrollToItem(int index) / getItemBounds(int index) — 放在 JScrollPane 里时，追加后自动滚到最新节点。节点区域方法 itemDirtyBounds 是包私有的，需暴露包装方法
  - [P2] Item 增加 color / placement / hideTimestamp / size 字段 — 自定义节点颜色，时间戳放到上方或隐藏（对应 el-timeline-item 的 color/placement/hide-timestamp/size）
- 不适用：无

## AstCollapse
- 已具备：AstCollapse(boolean accordion)，setAccordion()/isAccordion()，addItem()（标题 + 内容组件），expand(int)，collapse(int)，toggle(int)，expandAll()，collapseAll()，isOpen(int)，getOpenIndices()（≈读 v-model），getItemCount()，setChangeListener(Consumer&lt;int[]&gt;)（≈change 事件）
- 缺失：
  - [P1] refreshItem(int idx)（或自动跟随 content 首选高度的变化） — 内容高度只在 addItem 时测量一次。展开后懒加载数据、或表单动态增行，内容就会被裁掉，而且没有「删掉再加回去」这条替代路径
  - [P1] removeItem(int idx) / clearItems() — 设备或分组面板要随数据整体刷新。items 是私有的且没有删除入口，直接调 removeAll() 会和内部列表对不上
  - [P2] insertItem(int idx, String title, JComponent content) — 在指定位置插入一个分组
  - [P2] setOpenIndices(int... indices) — 一次性恢复保存下来的展开状态（≈写 v-model）。现在要先 collapseAll 再循环 expand，还会触发多次 change
  - [P2] setItemTitle(int idx, String title) — 标题里显示实时计数（如「未处理告警 (5)」），标题 JLabel 是内部私有的
  - [P2] setItemEnabled(int idx, boolean enabled) — 没有权限的分组禁止展开（对应 el-collapse-item 的 disabled）
  - [P2] addChangeListener(Consumer&lt;int[]&gt; l) / removeChangeListener(Consumer&lt;int[]&gt; l) — 现在只有一个 setChangeListener 槽位，也无法注销（传 null 抛 IAE），多方订阅只能自己分发
- 不适用：el-collapse-item 的 name 字符串标识（Swing 这边用索引寻址就够了）

## AstCarousel
- 已具备：AstCarousel(List&lt;SlidePainter&gt;)，next()，prev()，goTo(int)（≈setActiveItem），getCurrent()，getSlideCount()，setAutoplay()/isAutoplay()（悬停暂停/页面隐藏时停止计时），setWheelEnabled()/isWheelEnabled()，←/→ 键切换，点击指示点跳页，slideTitleFont()
- 缺失：
  - [P1] addChangeListener(BiConsumer&lt;Integer, Integer&gt; listener) — 同步外部的页码、标题或缩略图条（对应 el-carousel 的 change 事件）。箭头、指示点、键盘、滚轮、自动播放触发的切换都没有回调，现在只能继承重写 goTo
  - [P1] setInterval(int ms) — 车间看板轮播需要 10–30 秒的间隔（对应 el-carousel 的 interval），现在 AUTO_INTERVAL 写死为 3000ms
  - [P1] setSlides(List&lt;SlidePainter&gt; slides) / addSlide(SlidePainter s) / removeSlide(int idx) — 切换产品或批次后要换一组图。现在幻灯片列表在构造时就定死，只能重建组件
  - [P1] setHeight(int height)（或让 getPreferredSize 尊重 setPreferredSize） — 首选尺寸写死为 480×220，而且忽略 setPreferredSize。在 FlowLayout、GridBagLayout 这类按首选尺寸布局的容器里，想改高度只能继承重写（对应 el-carousel 的 height）
  - [P2] setLoop(boolean loop) — 引导页翻到最后一页就停，不再回到第一页（对应 el-carousel 的 loop）
  - [P2] setArrowMode(ArrowMode mode) / setIndicatorVisible(boolean visible) — 无人值守的大屏没有鼠标，需要让箭头和指示点常显或隐藏（对应 el-carousel 的 arrow/indicator-position）
  - [P2] addSlideClickListener(IntConsumer listener) — 点击幻灯片主体打开详情，要避开两侧 44px 的箭头区和指示点区（dotIndexAt 是包私有的），需暴露包装方法
  - [P2] AstCarousel(List&lt;? extends JComponent&gt; slides) — 轮播真实的看板面板（KPI 卡、表格）。现在 SlidePainter 只能自己画，调用方得自己写把组件画到离屏图上的工具
- 不适用：type="card" 卡片化模式、trigger="hover" 悬停指示器即切换（Web 营销场景，桌面上意义不大）

## AstImage
- 已具备：AstImage(Image|Icon + 缩略图宽高)，getImage()，点击后全屏预览（滚轮缩放/拖拽平移/←→ 旋转/Esc 关闭），setEnabled(false)（JComponent 标准方法/顺带禁用预览）
- 缺失：
  - [P0] setImage(Image image) / setIcon(Icon icon) — 主从详情页要随选中行切换产品或缺陷照片。image 字段是 final，现在只能销毁重建，再按原来的布局约束塞回容器
  - [P1] setSource(URL url) / setErrorPlaceholder(Icon icon, String text) / setLoadListener(BiConsumer&lt;Image, Throwable&gt; l) — 网络或文件图片异步加载时的加载中占位、失败占位，以及 load/error 回调（对应 el-image 的 placeholder/error slot 和 load/error 事件）。现在只接受已经解码好的 Image，而且绘制时传的 ImageObserver 是 null，用 Toolkit 异步加载的图片加载完也不会重绘
  - [P1] setPreviewEnabled(boolean enabled) — 表格或列表里的缩略图，点击应该是选中行而不是弹出预览（el-image 只有配置了 preview-src-list 才开启预览）。现在只能借用 setEnabled(false)
  - [P1] setPreviewImages(List&lt;Image&gt; images, int initialIndex) — 在预览里前后翻看多张检验或缺陷照片（对应 el-image 的 preview-src-list/initial-index）
  - [P2] openPreview() / closePreview() / setPreviewListener(Consumer&lt;Boolean&gt; onOpenChanged) — 用「查看原图」按钮或右键菜单从代码里打开预览，并能知道它打开还是关闭了。showPreview() 现在是包私有的，需暴露包装方法
  - [P2] setFit(Fit fit) — 头像或封面需要 cover 裁切或 fill 拉伸（对应 el-image 的 fit），现在固定为等比 contain
  - [P2] setThumbnailSize(int width, int height) — 缩略图尺寸是 final，getPreferredSize 和绘制都固定用 thumbW×thumbH，布局把组件拉大时图片不会跟着变
  - [P2] setAlt(String alt) — 读屏软件读到的名称现在固定是通用的「图片」（对应 el-image 的 alt）
- 不适用：lazy/scroll-container 视口懒加载、referrer-policy（Web 专属，桌面上由调用方自己异步加载代替）

## AstEmpty
- 已具备：AstEmpty()/AstEmpty(String description)，setDescription()/getDescription()，setImage(Icon)，setIconType(AstIcon.Type)/setIconType(int)，setIconSize(int)，setAction(JComponent)/getAction()（传入 AstButton 后用 addActionListener 接回调/多个按钮可以放进一个透明面板传入）
- 缺失：
  - [P2] setAction(String text, ActionListener listener) — 一行就能加上「刷新」「新建」这类按钮的便捷重载，现在要先自己建 AstButton 再挂监听
  - [P2] setIconSize(int size) 对自定义 image 也生效（等比缩放） — 设计稿给的大尺寸插图能直接用（el-empty 的 image-size 对自定义图同样生效）。现在 setIconSize 对自定义 image 不起作用，要手工先缩放好 Icon
  - [P2] getImage() / getIconType() / getIconSize() — 这几个 setter 没有对应的 getter，在「无数据」「无权限」等状态间切换时，调用方只能自己记住当前状态
- 不适用：无

## AstResult
- 已具备：AstResult(Type + title)，setType()/getType()（换类型时播放图标绘入动画），setTitle()/getTitle()，setSubtitle()/getSubtitle()，setIcon(AstIcon.Type + Color)，getIconSize()，addAction(AstButton)（支持链式调用/回调用 AstButton.addActionListener 注册），clearActions()，getActionCount()
- 缺失：
  - [P2] removeAction(AstButton button) — 重试次数用完后单独去掉「重试」按钮，现在要 clearActions 再把其余按钮加回去
  - [P2] setExtra(JComponent extra) / addAction(JComponent action) — 在副标题下方放失败明细列表或文字链接（el-result 的 extra slot 可以放任意内容），现在 addAction 只接受 AstButton
  - [P2] setIcon(Icon icon) — 403、404 等自定义插图（对应 el-result 的 icon slot），现在只能用 AstIcon 枚举里的图标
- 不适用：无

## AstSkeleton
- 已具备：AstSkeleton()/AstSkeleton(Kind)，of(Kind + rows)，setKind()/getKind()（八种类型），setRows()/getRows()，setActive()/isActive()（≈el-skeleton 的 loading/骨架与内容间 200ms 淡入淡出切换），setContent()/getContent()，setAnimated()/isAnimated()，setAnimationStyle()/getAnimationStyle()（SHIMMER/PULSE）
- 缺失：
  - [P1] getPreferredSize() / getMaximumSize() 在 active=false 时改用 content 的尺寸（或尊重 setPreferredSize） — 首选高度和最大高度始终按骨架的形状计算。切换到真实内容后，在 BoxLayout、FlowLayout、JScrollPane 里内容会被压到骨架的高度而被裁掉，现在只能继承重写
  - [P2] setThrottle(int ms) — 查询很快（&lt;300ms）时不闪一下骨架，超过时间才显示（对应 el-skeleton 的 throttle）
  - [P2] setCount(int count) — 一次铺出 N 个 CARD 占位（对应 el-skeleton 的 count），现在要手工建多个实例并逐个 setActive
  - [P2] setTemplate(JComponent template) — 详情页「头像 + 标题 + 段落」这种组合骨架共用一个 active 开关（对应 el-skeleton 的 template slot 和 el-skeleton-item 的 variant）
- 不适用：无

### 域 9：富内容展示（7 组件）

## AstMarkdown
- 已具备：setMarkdown（任意线程，null 或空串即清空）, getMarkdown, getBlockCount, 换主题自动重新渲染, 文本可选中并可 Ctrl+C 复制选区（内嵌 JTextPane 自带）
- 缺失：
  - [P1] `void appendMarkdown(String chunk)` — 用于 AI 回复按片流式渲染。现在只能写 `setMarkdown(getMarkdown() + chunk)`。如果在非 EDT 线程里连续调用，getMarkdown 读到的是还没写入的旧值，分片会丢，调用方只能自己维护缓冲。
  - [P1] `void addLinkListener(Consumer&lt;String&gt; onLinkClick)`（需把 URL 存进模型，并在悬停时显示手型光标）— 用于点击回复里的链接，交给系统浏览器打开。现在 v1 的链接只改颜色加下划线，URL 在解析阶段就被丢掉了。
  - [P2] `void scrollToBottom()`，同时实现 `Scrollable`（宽度跟随视口）— 用于把长文或流式内容放进 JScrollPane 时按视口宽度换行，并能滚到底部。现在首选宽度上限 560px，又没实现 Scrollable，视口比首选宽度窄时会出现横向滚动条，而不是自动换行。
  - [P2] `String getSelectedText()` / `String getPlainText()` / `void copyToClipboard()` — 用于「复制回答」按钮、复制代码块、右键复制菜单。现在只能直接操作内嵌的 JTextPane，需要提供封装方法。
- 不适用：v-html 和原生 HTML 内嵌（v1 已决定不支持 HTML，样式定制由主题变量负责）。

## AstChatList
- 已具备：addMessage（按 Role.USER 或 Role.ASSISTANT 追加，任意线程）, beginStreaming, appendStreaming, endStreaming（流式结束后最后一个气泡换成 Markdown 渲染）, isStreaming, getMessageCount, 自动贴底滚动（仅当视口离底部不足 40px）, Scrollable 宽度跟随视口
- 缺失：
  - [P0] `void clearMessages()` — 用于「新对话」或切换会话时清空列表。现在没有任何删除入口。`removeAll()` 只移除子组件，不清内部的 entries：旧气泡背景照样绘制，消息数也不归零。需要提供封装方法。
  - [P1] `void scrollToBottom()`（可配 `setAutoScroll(boolean)`）— 用于用户发消息或点「回到底部」时强制滚到最后一条。现在只有视口本来就在底部附近时才会跟随，滚到最后一个气泡的方法是 private。
  - [P1] `void removeLastMessage()` / `void removeMessage(int index)` — 用于「重新生成」时撤掉最后一条回复，或流式失败后删掉不完整的气泡。
  - [P1] `void setThinking(boolean)`（或让 beginStreaming 生成的空气泡立刻显示光标或三点动画）— 用于发送后到第一个分片到达之间的加载提示。现在空的流式气泡在第一片到达前没有任何提示，因为内部 Typewriter 的光标要等第一次非空 append 才出现。
  - [P1] `void addLinkListener(Consumer&lt;String&gt; onLinkClick)` — 把链接点击转给 ASSISTANT 气泡里的 AstMarkdown。这些气泡由组件内部创建，调用方无法挂监听。前提是 AstMarkdown 先实现同名方法。
  - [P2] `String getMessageText(int index)` / `Role getMessageRole(int index)` — 用于消息的「复制」按钮和会话导出、保存。USER 气泡是自绘的，无法选中文字。
  - [P2] `void addMessageActionListener(BiConsumer&lt;Integer, String&gt; onAction)`，并加上 `Role.SYSTEM`、头像、时间戳 — 用于气泡悬停操作栏（复制、重新生成）和系统提示等，都是完整 AI 对话界面的常见配套。
- 不适用：无

## AstTypewriter
- 已具备：append（流式分片，任意线程）, complete, typeAll（开始逐字打印，重复调用会先停掉上一次）, setText（setText("") 可重置，但只适用于分片流式模式）, getText, isStreaming, addCompletionListener, removeCompletionListener, setTypingCaretEnabled, isTypingCaretEnabled
- 缺失：
  - [P1] `void stop()`（中止 typeAll，保留已打出的文字）— 用于「停止」按钮。内部停计时器的方法是 private，complete() 和 setText() 都不会停掉 typeAll 的 Timer，打印会继续；调用 complete() 时完成回调还会被触发两次。需要提供封装方法。
  - [P1] `void finishNow()` — 用于「一次性输出完」：立即显示 typeAll 的完整文本并触发完成回调（比如点击跳过动画）。完整文本保存在 Timer 的闭包里，调用方拿不到。
  - [P2] `void pause()` / `void resume()` / `boolean isTyping()` — 用于暂停后继续打字，并区分「typeAll 打印中」和「分片流式中」两种状态。
  - [P2] `void beginStreaming()`（没有文本也进入流式状态并显示光标）— 用于第一个分片到达前的等待提示。现在必须先 append 一段非空文本才会出现光标。
  - [P2] 实现 `Scrollable`，或按实际宽度计算首选高度 — 用于单独放进 JScrollPane 或窄容器时按视口换行，并在流式增长时跟到底部。现在首选宽度固定 440，高度也按 440 宽估算；容器更窄又按首选高度布局时，最后几行会被截掉。
- 不适用：无

## AstEllipsis
- 已具备：AstEllipsis(String), setText（同时更新 tooltip）, getText（获取全文）, 超宽时自动截断并加「…」, 悬停 tooltip 显示全文, 无障碍名称为全文, setToolTipText 与 setPreferredSize（继承自 JComponent）
- 缺失：
  - [P1] 让继承来的 `setFont(Font)` / `setForeground(Color)` 生效（或提供对标 el-text 的 `setType(TextType)` / `setSize(Size)`）— 用于卡片标题加粗、次要说明用灰色等场景。现在绘制时写死 fontBase 和 textPrimary，这两个继承的 setter 没有效果，只能继承后重写 paintComponent。
  - [P2] `boolean isTruncated()` + `void setTooltipOnlyWhenTruncated(boolean)` — 用于只在文字溢出时才显示 tooltip 或「展开」按钮。现在 tooltip 总是显示，是否被截断只能由调用方自己量宽度（ellipsize 是包私有）。
  - [P2] `void setMaxLines(int)` — 用于卡片、列表描述的多行截断（对标 el-text 的 line-clamp）。
  - [P2] `void setEllipsisPosition(EllipsisPosition START|MIDDLE|END)` — 用于文件路径、长设备编号的中间省略，桌面应用中很常见。
- 不适用：无

## AstStyledLabel
- 已具备：AstStyledLabel(String), setText, getText, addStyleRange（可链式调用）, clearStyleRanges, getStyleRangeCount, StyleRange.builder().fg/bg/bold/underline/build
- 缺失：
  - [P1] `int getCharIndexAt(Point p)` + `void addRangeClickListener(BiConsumer&lt;Integer, StyleRange&gt; l)` — 用于链接或可点击的关键字（类文档的示例本身就用 getLink 加下划线做链接文字）。现在没有点击位置定位，也没有点击回调；分段的位置计算（computeRuns/fontFor）是包私有的。需要提供封装方法。
  - [P1] 让继承来的 `setFont(Font)` / `setForeground(Color)` 生效，作为基准字体和默认颜色 — 用于标题级的字号和字体。现在基准字体写死为主题的 fontBase：setFont 只改了基线计算，会导致文字错位，切换主题时还会被覆盖；默认颜色也写死为 textRegular。
  - [P2] `StyleRange.Builder italic()` / `strikethrough()` / `fontSize(float)` — 用于划掉原价、斜体注释、局部放大数字。
  - [P2] `AstStyledLabel highlight(String keyword, StyleRange style)` / `void removeStyleRange(int index)` — 用于批量高亮搜索关键字、撤掉某一段样式。现在调用方要自己循环 indexOf，或者 clear 后全部重新添加。
  - [P2] `void setHorizontalAlignment(int)` / `void setIcon(Icon)`，以及超宽时显示省略号 — 用于表格单元格、表单行里的对齐和前置图标。这个类继承的是 JComponent 而不是 JLabel，所以没有这些继承方法。
- 不适用：无

## AstIcon
- 已具备：setType（Type 或 int，按名称可用 Type.valueOf）, getTypeEnum, setColor, getColor, setSizeValue, getSizeValue, setSpinEnabled, isSpinRunning, setPulseEnabled, playDrawIn, 实现 Icon 接口（可直接传给 JLabel/JButton.setIcon）, 静态 paintIcon（任意组件无需实例即可绘制，可传 spin 角度）
- 缺失：
  - [P1] 让 `setColor(null)` 表示跟随主题（或提供 `void setThemeColor(Function&lt;Theme, Color&gt; token)`）— 用于亮/暗主题实时切换。现在默认颜色在构造时就固定为当时的 textRegular，也没有覆写 onThemeUpdated。切到暗色主题后图标还是浅色主题的灰色，在暗底上偏暗，和周围的文字颜色也对不上。调用方只能自己监听主题，再逐个重设颜色。
  - [P2] `void setRotation(float degrees)`（可选过渡动画）— 用于展开/收起箭头旋转到固定的 90° 或 180°。实例的旋转角度只由 spin 循环动画控制，任意角度只能通过静态 paintIcon 传入。
  - [P2] 禁用态变灰：在 `paintIcon(Component c, …)` 和 `paintComponent` 里根据 `isEnabled()` 改用禁用色（或提供 `void setDisabledColor(Color)`）— 用作工具栏 JButton 的图标时，按钮禁用后图标仍是原色，因为 Swing 外观（LAF）只会为 ImageIcon 生成置灰图标。
  - [P2] 放宽 `setSizeValue` 的 [12,64] 限制 — 用于空状态页、结果页的 80–128px 大图标，以及紧凑标签里的 10px 小图标。
- 不适用：Element 的 CSS 类名、iconfont 字体、按需引入 SVG 组件（已由 Type 枚举加矢量自绘覆盖）。

## AstWatermark
- 已具备：setText/getText, setGap/getGap, setRotation/getRotation, setOpacity/getOpacity, setTile(Image), setTile(Icon)（传 null 切回文字水印）, getTileImage, getTileIcon, getContent, 水印不拦截内容的鼠标事件
- 缺失：
  - [P1] `void setWatermarkVisible(boolean)` / `boolean isWatermarkVisible()` — 用于按权限或预览/导出模式开关水印，同时保留内容。现在 setText 不接受空串，opacity 最低 0.02，只能把内容从包装组件里拿出来再重新挂载。
  - [P1] `void setText(String... lines)`（或支持 `\n`）— 用于「姓名 工号 / 日期」这类多行水印（Element Plus 的 content 支持 string[]）。现在用 drawString 单行绘制，换行符不起作用。
  - [P1] 覆写 `protected boolean isPaintingOrigin()` 并返回 true — 内容里的子组件局部重绘时（表格刷新、输入框光标闪烁、悬停动画）不会经过包装组件的 paint，这些区域的水印会被擦掉，直到整体重绘才恢复。这是 JLayer 采用的做法。
  - [P2] `void setWatermarkFont(Font)` / `void setWatermarkColor(Color)` — 用于加大字号、红色「机密」等定制。现在固定为 fontBase 和 textPrimary。
  - [P2] `void setContent(JComponent)` — 用于切换页面时复用同一个水印层。现在 content 是 final，只能多套一层面板绕过。
  - [P2] `static AstWatermark installOn(JRootPane root)` — 用于整窗（包括菜单栏和弹层）统一覆盖水印。V1 已声明不做独立的 RootPane 模式。
- 不适用：Web 端用 MutationObserver 防止水印被删除或篡改（V1 已声明水印只是界面层的威慑，桌面端没有对应需求）。

### 域 10：布局、进度与杂项（16 组件）

## AstContainer
- 已具备：AstContainer(Direction)，setHeader(JComponent)，setAside(JComponent)，setMain(JComponent)，setFooter(JComponent)，setHeaderHeight(int)，setAsideWidth(int)，setFooterHeight(int)，getDirection()
- 缺失：
  - [P1] setAsideCollapsed(boolean)/isAsideCollapsed()（或允许 setAsideWidth 设到 64 这类折叠宽度） — 后台骨架常把侧栏折成图标栏，但 MIN_ASIDE_W=160 的下限会直接抛 IAE，现在只能绕开 API 去改自己组件的 preferredSize
  - [P2] getHeader()/getAside()/getMain()/getFooter() 和 getHeaderHeight()/getAsideWidth()/getFooterHeight() — 读回区域组件和尺寸（现在只有 setter，getDirection 也只返回 int，不返回枚举）
  - [P2] removeHeader()/removeAside()/removeFooter()（或约定 setXxx(null) 表示清除） — 全屏或精简模式要去掉某个区域，现在传 null 会抛 IAE
  - [P2] setAsidePosition(Side LEFT/RIGHT) — 右侧属性栏（el-container 里 aside 写在 main 后面就是右侧），现在固定在 WEST
  - [P2] setMainPadding(Space) — 主区放满幅表格或画布时需要零内边距，现在 setMain 会把它强制覆盖成 16px 的 EmptyBorder
- 不适用：el-container 按子元素自动推断方向是 Vue 模板层的推断，Swing 用构造参数显式指定即可。

## AstRow
- 已具备：AstRow(Space, VAlign)，add(Component)，add(Component, boolean fill)，remove(Component)，removeAll()，justify 的等价写法 add(AstSpace.hglue(), AstRow.FILL)
- 缺失：
  - [P2] setGap(Space)/getGap()、setVAlign(VAlign)/getVAlign() — 运行时调间距和纵向对齐；gap/align 是 final，只能重建容器
  - [P2] setFill(Component, boolean)/isFill(Component) — 给已经在行里的子项切换 FILL；现在只能再 add(c, fill) 一次，子项会被挪到行尾
- 不适用：el-row 的 tag 和 CSS flex-wrap 在桌面上没有意义（需要换行时用 AstPanel 的 FlowLayout）。

## AstGrid
- 已具备：AstGrid(int columns, Space hGap, Space vGap)，add(Component)，add(Component, int span)，remove(Component)，removeAll()，setFillWidth(boolean)/isFillWidth()
- 缺失：
  - [P1] setColumns(int)/getColumns() — 窗口缩放时切换列数（相当于 el-col 的 xs/sm/md/lg 响应式）；columns 是 final，只能重建后把所有字段重新 add
  - [P2] setSpan(Component, int)/getSpan(Component) — 动态改字段跨列数；现在想靠重新 add(c, span) 来改，子项会从布局里消失（内部 remove 回调把新条目也删了，jshell 实测）
  - [P2] add(Component, int span, int index) — 在指定位置插入字段；add(c,int) 已经被改成 span 的含义，而继承来的 add(c, constraints) 会绕过内部条目表，子项永远不被布局（实测 bounds 为 0）
  - [P2] setGaps(Space hGap, Space vGap) — 运行时调整列距和行距
- 不适用：el-col 的 push/pull（视觉重排）在桌面上没有意义；offset 可以用空占位组件代替。

## AstSpace
- 已具备：h(Space)，v(Space)，hglue()，vglue()
- 缺失：
  - [P1] AstRow/AstColumn 自动识别 glue（或提供 AstSpace#isGlue() 让容器判断） — space.md 的示例 row.add(AstSpace.hglue()) 在 AstRow 里宽度始终是 0，「推到右缘」不生效（实测，必须写成 add(glue, AstRow.FILL)）；vglue 在 AstColumn 里完全没作用
- 不适用：任意像素尺寸的占位（确定性律 1 有意只接受 Space token）。

## AstSplit
- 已具备：AstSplit(Component, Component)，setResizeWeight(double)/getResizeWeight()，setOrientation(int)/getOrientation()
- 缺失：
  - [P0] setDividerLocation(int)/setDividerLocation(double proportion)/getDividerLocation() — 用代码设分割位、保存并恢复用户拖过的位置；内部 JSplitPane 是私有的，本类也不继承 JSplitPane，现在只在第一次布局时按 resizeWeight 定位一次 → 需暴露包装方法
  - [P1] setFirstCollapsed(boolean)/setSecondCollapsed(boolean)/isCollapsed() — 一键折叠/展开侧栏或详情区，并记住折叠前的位置（oneTouch 已关闭，没有其他办法） → 需暴露包装方法
  - [P1] setFirstMinimumSize(int)/setSecondMinimumSize(int)（可加 max） — 限制拖动范围；首组件的 160 是写死的，换方向时会覆盖用户自己设的最小尺寸，second 没有下限
  - [P1] setInitialRatio(double) — 让初始比例和 resizeWeight 分开；现在首次分割位 = 宽度 × resizeWeight，想要「窗口缩放时侧栏宽度不变」就得设 resizeWeight=0，结果首次分割位直接落在 0（实测）
  - [P1] setFirstComponent(Component)/setSecondComponent(Component) 及对应 getter — 主从视图里按选中项替换详情面板 → 需暴露包装方法
  - [P2] addDividerLocationListener(...)（转发 JSplitPane 的 dividerLocation 属性事件） — 拖动后立即保存布局或联动
  - [P2] setDividerDraggable(boolean) — 锁定分割位
- 不适用：oneTouchExpandable 的箭头按钮和 1px 极简分隔线的设计冲突，用折叠 API 代替即可。

## AstCard
- 已具备：AstCard(String, boolean bordered, Shadow)，setContent(JComponent)，setContent(JComponent...)，setContentGap(int)/getContentGap()，addHeaderAction(JComponent)，setShadow(Shadow)/getShadow()，getTitle()，isHeadless()，isBordered()，getContent()/getContentContainer()
- 缺失：
  - [P0] setTitle(String) — 标题要随选中设备、计数变化或运行时切换语言而更新；title 是 final，只能重建卡片再把内容搬过去（还要处理有标题和无标题之间的切换）
  - [P1] setHeader(JComponent)（自定义整个头部） — el-card 的 header 插槽常放「图标+标题+Tag+操作」，现在标题只是画出来的文字
  - [P1] setBodyPadding(Space)/setBodyPadding(Insets) — el-card 常用 body-style 把 padding 设为 0 来放表格/图片/图表，现在内容区固定用 getSpaceGroup()（24px）
  - [P2] removeHeaderAction(JComponent)/clearHeaderActions() — 头部操作要随上下文增删，现在只能加不能删，删除得去动私有的 headerActions 面板 → 需暴露包装方法
  - [P2] setFooter(JComponent) — 对应 Element Plus el-card 的 footer 插槽（底部操作栏）
  - [P2] setBordered(boolean) — bordered 是 final，运行时无法切换边框
- 不适用：无

## AstPanel
- 已具备：AstPanel()，AstPanel(LayoutManager)，AstPanel(boolean bordered)，setPadding(Space)，setRadius(int)/getRadius()，继承来的 add/remove/setLayout 等 JPanel 能力
- 缺失：
  - [P2] setPadding(Space vertical, Space horizontal)/setPadding(Space top, Space right, Space bottom, Space left) — 现在要四边不同的内边距只能手写 EmptyBorder，违背 token 化的本意
  - [P2] setBordered(boolean)/isBordered() — 运行时在透明分组和面板外观之间切换（bordered 是 final）
- 不适用：无

## AstSection
- 已具备：AstSection(String, String)，add(Component)（带索引/约束的重载都转给内容列），remove(Component)，removeAll()，getContentColumn()
- 缺失：
  - [P1] setTitle(String)/getTitle()、setDescription(String)/getDescription() — 区块标题和说明要随计数、选中项或运行时切换语言而更新；两者都是私有 JLabel，而且构造时没给说明的话之后补不上 → 需暴露包装方法
  - [P2] addHeaderAction(JComponent) — 区块标题行右侧放「更多/刷新」等操作
  - [P2] 让 add(Component, int index) 真正按 index 插入 — 现在 index 被静默忽略，组件直接追加到末尾（只能改用 getContentColumn().add(c, index)）
- 不适用：无

## AstDivider
- 已具备：AstDivider(Direction, String, Alignment)，setText(String)，setAlign(Alignment)，setDashed(boolean)，setLineColor(Color)，setTextColor(Color)
- 缺失：
  - [P2] getText()/getAlign()/isDashed()/getDirection() — 读回状态（现在一个 getter 都没有）
  - [P2] 在 setText(String) 里补上 revalidate() — 从无文字切到有文字时首选高度从 1px 变 24px，但这里只 repaint，界面已布局好时补的文字会被裁在 1px 高度里
- 不适用：垂直分割线带文字（Element 也不支持）。

## AstProgress
- 已具备：AstProgress(int)，setValue(int)/getValue()，setShowText(boolean)/isShowText()，addChangeListener/removeChangeListener
- 缺失：
  - [P0] setStatus(Status)/getStatus()（NONE/SUCCESS/WARNING/EXCEPTION） — 下载或导入完成/失败时切换状态色和图标（对应 el-progress 的 status）
  - [P0] setIndeterminate(boolean)/isIndeterminate() — 总量未知的长任务（JProgressBar 的标准能力，同库的 AstCircularProgress 已经有）
  - [P1] setFormat(IntFunction&lt;String&gt;) — 自定义文字，如「3/10 个文件」「12.5/40 MB」（对应 el-progress 的 format）
  - [P1] setStrokeWidth(int) — 现在轨道粗细固定 6px（对应 el-progress 的 stroke-width）
  - [P1] setColor(Color)/setColorStops(...) — 自定义进度色，或按百分比分段变色（对应 el-progress color 的函数/数组用法）
  - [P2] setTextInside(boolean) — 百分比显示在进度条里面（对应 el-progress 的 text-inside）
  - [P2] setRange(int min, int max)/increment(int delta) — 直接按字节数/条数设值和累加，现在固定 0~100
  - [P2] setAnimated(boolean) — 高频刷新时关掉 300ms 的缓动
- 不适用：el-progress 的 type=circle/dashboard 和 width 由 AstCircularProgress/AstGauge 承担。

## AstCircularProgress
- 已具备：setValue(int)/getValue()，setIndeterminate(boolean)/isIndeterminate()，setDiameter(int)/getDiameter()，setStroke(int)/getStroke()
- 缺失：
  - [P1] setShowText(boolean) + setFormat(IntFunction&lt;String&gt;) — 在环中心显示百分比或自定义文字（el-progress type=circle 默认就显示），现在完全没有文字
  - [P1] setStatus(Status) — success/exception 的状态色，以及环中心的 ✓/✗
  - [P2] setColor(Color) — 自定义弧段颜色（现在固定从 primary 派生）
  - [P2] addChangeListener(ChangeListener) — 和 AstProgress 一致的值变化通知
- 不适用：无

## AstGauge
- 已具备：AstGauge(double value, double min, double max)，setValue(double)/getValue()，getDisplayed()，getMin()/getMax()，setThresholds(double, double)，setColor(Color)/getColor()，setLabel(String)/getLabel()
- 缺失：
  - [P1] setRange(double min, double max) — 切换测点/单位或做自动量程；min/max 构造后就改不了（刻度缓存也建立在这个前提上）
  - [P1] setValueFormatter(DoubleFunction&lt;String&gt;)（或 setUnit(String)+setDecimals(int)） — 中心数值带单位或指定小数位（如「85.32 kPa」），现在只有固定的 %.0f/%.1f
  - [P1] 尊重 setPreferredSize（或提供 setGaugeSize(int)） — getPreferredSize 写死返回 200×180，忽略 setPreferredSize（实测），在 AstRow/FlowLayout 这类按首选尺寸布局的容器里没法调大调小
  - [P2] getWarnThreshold()/getDangerThreshold()/getLevel() — 读回阈值，以及当前处于 NORMAL/WARN/DANGER 哪一段，方便联动报警
  - [P2] setInverted(boolean)（或用 setBands(...) 自定义色带） — 「值越低越危险」的指标（电量、真空度、液位下限）需要把 success→danger 的颜色顺序反过来
- 不适用：无

## AstModelStatus
- 已具备：setState(State)（任意线程可调），getState()，updateTokens(int)（任意线程可调），getTokenCount()，State{IDLE, THINKING, STREAMING, DONE, ERROR}
- 缺失：
  - [P1] setErrorMessage(String)（或 setState(State, String detail)） — 显示超时、限流、鉴权失败等具体原因，现在 ERROR 固定显示「出错，请重试」
  - [P1] State.CANCELLED（「已停止」终态，保留统计数据） — 用户点「停止生成」后没有合适的状态可用：DONE 会显示 ✓ 完成，ERROR 会显示出错，IDLE 会清空统计
  - [P2] 状态变更事件（setState 时 firePropertyChange("state")） — 外部的停止/发送按钮要联动，现在得自己另存一份状态
  - [P2] getThinkingMillis()/getStreamingMillis()/getTokensPerSecond() — 读回统计值，用于日志或计费
  - [P2] addRetryListener(ActionListener) — 文案写着「请重试」，但组件本身点不了
- 不适用：Element 没有对应组件（属于自研的 AI 组件），按 LLM 桌面客户端场景评估。

## AstAlarmPanel
- 已具备：addAlarm(AlarmLevel, String, long)→id，acknowledge(long)，acknowledgeAll()，removeAlarm(long)，getUnacknowledgedCount()，getAlarmCount()，setAlarmListener(AlarmListener)（onAdd/onAcknowledge/onRemove），isBreathing()
- 缺失：
  - [P0] clearAlarms()/removeAcknowledged() — 复位、交接班时清空，或只清掉已确认的；现在没法列出所有 id，只能在外面自己记 id 再逐条 removeAlarm，而继承来的 removeAll() 会把内部滚动面板一起删掉（实测子组件 1→0）
  - [P1] getAlarms()/getAlarm(long id)（只读快照：level/message/timestamp/acknowledged）+ isAcknowledged(long) — 用于导出、记录，以及判断某条报警是否仍然有效
  - [P1] addAlarmClickListener(...)（带 id 和 MouseEvent，支持双击/右键） — 点击条目跳转到设备或查看详情，现在只有「确认」按钮那一块能点
  - [P2] updateAlarm(long id, String message, long ts)/按业务键 findAlarmId(String key) — 同一测点重复触发时更新原条目，而不是一条条堆起来
  - [P2] setTitle(String)/setMaxVisibleRows(int)/setTimeFormatter(DateTimeFormatter) — 自定义标题、可见行数（现在固定 8 行），跨天的报警要显示日期（现在固定 HH:mm:ss）
  - [P2] 线程安全的 addAlarm（内部 invokeLater，同库 AstModelStatus 已有先例） — PLC/MES 回调线程直接推报警
  - [P2] setMaxAlarms(int) — 7×24 运行时限制条目数量，或自动淘汰最旧的已确认条目
- 不适用：无

## AstScrollBarUI
- 已具备：static install(JScrollPane)（垂直和水平一起替换，可重复调用，绘制时实时取主题色）
- 缺失：
  - [P1] installGlobally()（或公开 static ComponentUI createUI(JComponent)，以便 UIManager.put("ScrollBarUI", …)） — 一次覆盖整个应用：JComboBox 弹出列表、JFileChooser、库内 AstAlarmPanel 这类私有 JScrollPane 都没法逐个 install，而且外观刷新（updateComponentTreeUI）后样式会丢
  - [P2] install(JScrollBar) — 给单独的 JScrollBar 套样式（构造器是私有的，不能自己 new 出来再 setUI）
  - [P2] install(JScrollPane, int barWidth) — 现在宽度固定 8px，触屏/工控场景需要更宽
  - [P2] uninstall(JScrollPane) — 恢复系统滚动条
- 不适用：el-scrollbar 的 scrollTo/setScrollTop/height/max-height 等能力由 JScrollPane/JViewport 的标准 API 提供。

## AstGantt
- 已具备：setGanttData(GanttData)/getGanttData()，setCategory(int, String, Color)/resetCategories()，categoryLabel(int)/categoryColor(int)，setNowLine(Long)/getNowLine()，setDragEnabled(boolean)/isDragEnabled()，isDragActive()，setScheduleListener(ScheduleListener)/getScheduleListener()，isBarHover()，GanttData.setBar(int, int, GanttBar)
- 缺失：
  - [P0] addBarClickListener(BarClickListener)（传 row/barIndex/GanttBar/MouseEvent）+ public int[] barAt(Point) — 单击/双击/右键任务来看详情或弹菜单；命中判断用到的几何（barAt/xAt/domain/行高）全是私有的，外部没法自己算 → 需暴露包装方法
  - [P1] setSelectedBar(int row, int bar)/getSelectedBar()/clearSelection()（带选中高亮和选中事件） — 和工单表、详情面板双向联动选中任务
  - [P1] scrollToBar(int row, int bar)（或 Rectangle getBarBounds(int row, int bar)） — 放进 JScrollPane 后定位到某个任务；时间轴高度和行几何是私有的，外部算不出来
  - [P1] setTimeRange(long startMs, long endMs)（含缩放） — 显示固定的班次/日/周窗口，或放大局部；现在时间范围总是按数据最早/最晚时间各留 5% 自动计算
  - [P2] setTooltipFormatter(Function&lt;GanttBar, String&gt;) — 悬浮气泡里显示工单号、数量等业务字段
  - [P2] setDragSnapMs(long) + 提交前校验器（可以否决冲突或越界的拖动） — 现在拖动结果是任意毫秒，回调触发时数据已经写进去了
  - [P2] setRowHeight(int)/setLabelColumnWidth(int) — 现在行高固定 32，标签列最宽固定 160
  - [P2] GanttData.addBar/removeBar + 数据变化时自动重绘 — 现在只有 setBar，而且不发通知，增删任务得整个重建 GanttData
- 不适用：Element 没有对应组件，按 MES 排产看板场景评估。

### 域 11：图表 A（10 组件）

## AstBarChart
- 已具备：setChartData/getChartData（清空=setChartData(null)）， appendData（实时追加）, getChartData().setWindowSize（滚动窗口）, ChartData.addSeries/removeSeries（单系列增删）, setSeriesVisible/isSeriesVisible, setTitle, setLegendVisible/setLegendVertical（图例点击显隐，至少留一）, setAxisNames/setSeriesAxis/setSecondaryAxisName（双Y轴）, addReferenceLine×4/clearReferenceLines, setPalette/clearPalette, setTooltipFormatter（见缺失）, setCrosshairEnabled, hover tooltip（类目+系列值）, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P1] addBarClickListener(BiConsumer&lt;Integer,Integer&gt; l)（系列序，类目序） — 点击柱取回被点类别与值（下钻/联动表格），现仅 hover 提示，grep 确认全图表族无点击回调
  - [P1] setYRange(double min, double max) / setAutoRange(boolean) — 值域恒自动（0 基线+极值），多图横向对比/目标量程定尺场景无法固定轴范围
  - [P1] setTooltipFormatter 的参数类型 AstChart.HoverInfo 为 protected——库外调用编译报错（已用 javac 探针验证），tooltip 定制（数值格式化/单位附加）需将 HoverInfo 提 public 或另设公开入口
  - [P2] setBarWidthRatio(double ratio) / setMaxBarWidth(int px) — 柱宽 0.6/48px 为私有常量，密类目调宽调窄须改源码
- 不适用：dataZoom 缩放（家族契约柱状图不支持，setZoomEnabled(true) 明确抛 IAE）

## AstLineChart
- 已具备：setChartData/appendData/getChartData().setWindowSize（实时滑窗追加，含 zoom+hover 复合自检）, setSeriesVisible, setTitle/setLegendVisible/setLegendVertical, setAxisNames/setSeriesAxis/setSecondaryAxisName, addReferenceLine×4/clearReferenceLines, setPalette, setZoomEnabled/getZoom（ChartZoom.setRange/reset/addListenerListener 编程式缩放）, setBrushEnabled/addBrushListener（框选取回类目索引）, setCrosshairEnabled, setSmooth/setArea, hover tooltip, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P1] addPointClickListener(BiConsumer&lt;Integer,Integer&gt; l)（类目序，系列序） — 单击数据点取回类别/系列/值；brush 单击语义是清除选区，不能当点击用
  - [P1] setYRange(double min, double max) / setXRange — 值域恒自动 ±8% padding，工程量程监控（如 4-20mA）需定轴
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（同全族，需暴露）
  - [P2] setSymbolEnabled/setSymbolShape — 无数据点标记开关（ECharts symbol 等价物），点密集时无从切换
- 不适用：无

## AstPieChart
- 已具备：setChartData/appendData（追加扇区）/清空, setTitle, setLegendVisible/setLegendVertical（图例=逐扇区开关）, setDonut/setDonutRatio, setLabelEnabled/setLabelLineLength（标签点击显隐联动）, setPalette, hover 扇区外扩+tooltip（项名+值+百分比）, setTooltipFormatter（见缺失）, renderToImage/exportPng/copyToClipboard, getAccessibleName
- 缺失：
  - [P0] addSliceClickListener(Consumer&lt;int[]&gt; l) 或 (index, 类别名, 值, 占比) — 点击扇区回调取回被点数据是饼图最高频桌面交互（下钻/联动），现只有 hover，grep 确认无任何点击监听 API
  - [P1] setSliceVisible(int idx, boolean) / isSliceVisible(int) — 程序控制扇区显隐；toggleItem/itemVisible BitSet 均私有，只能靠模拟图例点击
  - [P1] setHighlightedSlice(int idx) — 编程高亮/选中某扇区（hover 态无法从外部驱动）
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
  - [P2] setStartAngle(double deg) — 12 点钟起弧固定，无起始角配置
- 不适用：轴范围/缩放（无轴系）

## AstScatterChart
- 已具备：setXYData/getXYData, XYChartData.addXYSeries/removeXYSeries/clearSeries（单系列增删）, XYSeries.setVisible/setOverrideColor, setSeriesAxis(XYSeries)/getSeriesAxis/setSecondaryAxisName（双Y轴）, setBubbleEnabled, setTipLabels（tooltip 行名）, setTitle/setLegendVisible/setAxisNames, addReferenceLine×4, setPalette, setZoomEnabled/getZoom, setBrushEnabled/addBrushListener（框选取回全量点索引+xy 数据值）, hover 最近点 tooltip（X/Y/size）, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P1] appendPoint(int seriesIdx, double x, double y[, double size]) — XYSeries.addPoint 为 private、setPoints 只能全量重建，实时散点流每点 O(N) 重建+手动 fireChanged，需暴露追加包装（含可选点数上限）
  - [P1] setXRange(double min, double max) / setYRange — 散点双值轴恒自动 ±8%，科学绘图定轴（如对齐理论坐标）高频
  - [P1] addPointClickListener(TriConsumer&lt;系列序, 点序, double[] xy&gt;) — 点击数据点取回坐标
  - [P1] setXYSeriesVisible(int idx, boolean) — 基类 setSeriesVisible 对散点抛「no chart data」，程序显隐只能改模型+手动 fireChanged
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
  - [P2] setSizeLegend(boolean) — 气泡 size 维无图例/刻度说明
- 不适用：无

## AstBoxPlotChart
- 已具备：setBoxPlotData/getBoxPlotData（null=清空）, BoxPlotData.add（增量加箱自动通知）/addOutlier（挂异常点）/getItem/getCategories, setTitle, setAxisNames, setLegendVisible, setPalette, setZoomEnabled/getZoom, setCrosshairEnabled, hover 箱体五数+异常点数 tooltip, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P1] BoxPlotData.fromSamples(String category, double... rawValues)（或 AstBoxPlotChart.addSampleGroup）— 用户原始数据是样本数组，现必须自己算 min/Q1/median/Q3/max 五数再 add（Q1=25%/Q3=75% 分位口径各实现不一），需暴露统计包装
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
  - [P2] addBoxClickListener(Consumer&lt;Integer&gt; 类目序) — 点击箱体取回该组五数
  - [P2] BoxPlotData.clear()/remove(String category) — 清空/删箱只能整表换新实例
- 不适用：图例交互（构造默认隐藏，单序列语义）；brush 刷选（恒空实现）

## AstBulletChart
- 已具备：setRows（全量写入）/getRowCount/getRow, BulletRow 值对象（label/actual/target/min/max/rangeBreaks 及校验）, setUnit/getUnit, getPreferredSize 公式, JComponent 标准继承 API（EDT 口径 javadoc 明示）
- 缺失：
  - [P1] setActual(int row, double value) / setRow(int, BulletRow) — BulletRow 不可变且无单行更新口，KPI 看板定时刷新（每秒级）只能整表 new BulletRow[] 重建 setRows，实时场景需暴露包装
  - [P2] renderToImage(int,int)/exportPng(File,int,int) — 未继承 AstChart 导出族，报表贴图须自行截屏组件
  - [P2] setRowClickListener(Consumer&lt;Integer&gt;) — 行级点击联动（点指标行跳明细）无任何回调
  - [P2] 数值格式定制 setValueFormat(DecimalFormat) — fmt 固定整数/一位小数
- 不适用：图例/轴范围/缩放平移/tooltip（轻量组件 V1 明示无系列/图例/tooltip）

## AstCandlestickChart
- 已具备：setCandleData/getCandleData（null=清空）, CandleData.add/addAll（容量内逐根追加自动通知）/get/getCandles, setColorMode/getColorMode（红涨绿跌切换）, setTitle/setAxisNames, setZoomEnabled/getZoom（内嵌滑块+缩略烛缩放）, setCrosshairEnabled, setPalette, hover 烛 tooltip（开/高/低/收+涨跌幅）, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P1] CandleData.append(String category, Candle c) 滚动追加（超窗移除最旧）或 removeOldest() — K 线根数以构造期类目数封顶（超限 add 抛 IAE）且无移除/窗口，长会话实时行情内存与渲染无界，需暴露滚动包装
  - [P1] setCandleClickListener(Consumer&lt;Integer&gt; 类目序) — 点击烛回调取回该根 OHLC
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
  - [P2] setBodyWidthRatio/setMaxCandleWidth — 烛宽 0.6/16px 私有常量
- 不适用：brush 刷选（恒空实现）；图例（构造默认隐藏，单序列涨跌色）

## AstControlChart
- 已具备：setSamples/getSamples, setSpecLimits/clearSpecLimits/getCapabilitySummary（Cp/Cpk）, getControlLimits, getViolations（判异并集）, setViolationRules/getViolationRules（Nelson 1-4 子集）, addCustomRule/removeCustomRule/getCustomRuleIds（自定义判异扩展点）, setShowMr/setSubgroupSize（I-MR / X̄-R 联图）, setTitle/setLegendVisible/setAxisNames, addReferenceLine（用户规格线）, setPalette, setCrosshairEnabled, hover 判异归因 tooltip, renderToImage/exportPng/copyToClipboard
- 缺失：
  - [P0] appendSample(double v)（配套 setSampleWindow(int) 滚动上限） — SPC 在线采样是控制图的核心桌面场景；现仅 setSamples 全量替换：每采样 O(N) 拷贝+全量重算控制限，且样本数无上限（基类 appendData 会追加内部 ChartData 但 samples 缓存不同步， painting/判异立即失真，属陷阱而非等价物）
  - [P1] addViolationListener(Consumer&lt;List&lt;Integer&gt;&gt; l) — 判异发生实时回调（超限声光报警）；现只能轮询 getViolations()
  - [P1] setControlLimitsFixed(double cl, double ucl, double lcl) — 冻结基线期控制限做 Phase II 监控（SPC 标准两阶段用法）；现限值恒随全部样本重算
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
- 不适用：dataZoom/brush（V1 明示空实现）

## AstFunnel
- 已具备：setData/getChartData（null=清空）, ChartData 全套数据模型（append/setWindowSize/addSeries/removeSeries/setCategories 即漏斗层增删）, onThemeUpdated 自动重解析色板（主题切换）, hover 层命中提亮（mouseMoved 接线）, JComponent 标准继承 API
- 缺失：
  - [P1] addLayerClickListener(BiConsumer&lt;Integer 层序, Double 值&gt; l) — 点击漏斗层（阶段）回调；转化漏斗阶段下钻是高频桌面交互，现 hover 仅提亮、无回调无提示内容
  - [P1] setPalette(Color...) — 未继承 AstChart，无组件级配色覆写（各层色只能换主题）
  - [P2] renderToImage/exportPng — 未继承 AstChart 导出族，报表导出须自绘
  - [P2] setTitle(String) — 无标题 API（AstChart.setTitle 未继承）
  - [P2] setSortEnabled(boolean) / setDataOrder — 只能靠调用方预降序传入
- 不适用：轴/图例/缩放（无轴系图型）；tooltip 内容定制（层内标签常显名+值+占比，信息已可见）

## AstParetoChart
- 已具备：setParetoData（稳定降序+累积%唯一数据入口）/getNames/getValues/getCumulativePercents, isParetoHover, setTitle, setLegendVisible, setAxisNames, addReferenceLine（用户线并入左轴域）, setPalette, setCrosshairEnabled, hover 柱 tooltip（频次/占比/累积%，标题=类目名）, renderToImage/exportPng/copyToClipboard, getAccessibleName 数据摘要
- 缺失：
  - [P1] addCategoryClickListener(Consumer&lt;Integer&gt; 类目序) — 点击不良类目柱/累积点回调（质量柏拉图点击下钻到不良明细表）
  - [P1] setTooltipFormatter 的 HoverInfo 为 protected，库外不可调用（需暴露）
  - [P2] setParetoLine(double pct) — 80% 参考线位置为私有常量（六西格玛场景偶需 90%/95%）
  - [P2] setVitalFewHighlight(boolean) — 「关键少数」（累积 ≤80% 前 N 类自动着色）无 API（javadoc 自认 V2 不做）
  - [P2] appendCategory(String name, double value) — 增量补一类须整表重传 setParetoData（基类 appendData 会造成内部 ChartData 与 names/values/cumulative 缓存失真，不可用作等价物）
- 不适用：dataZoom/brush（V1 明示空实现）

### 域 12：图表 B 与编码/晶圆（9 组件）

## AstRadarChart
- 已具备：setChartData（null 即清空）, getChartData, getChartData().addSeries/removeSeries（经监听自动刷新）, setSeriesVisible/isSeriesVisible, setMax/clearMax（所有维共用一个上界）, setTitle, setLegendVisible, setLegendVertical, setPalette/clearPalette, renderToImage, exportPng, copyToClipboard
- 缺失：
  - [P1] addItemClickListener(ChartItemListener l)（回调维度索引、系列索引、值） — 用户要点击维度或系列多边形查看明细，但 AstChart 系列图表只有 BrushListener，而雷达的 hitTestBrush 总是返回空，所以点击不会触发任何回调
  - [P1] 公开 AstChart.HoverInfo，或提供包外能用的 setTooltipFormatter 包装重载 — 继承来的 setTooltipFormatter(Function&lt;HoverInfo,…&gt;) 用到 protected 的 HoverInfo，探针实测在包外写 lambda 编译失败，因此无法给数值加单位或改格式
  - [P1] setMax(int dim, double max) / setDimensionMax(double... max) — 各维单位不同时（如产量、良率、OEE）需要按维固定上界；现在只有全局 setMax，自适应模式下只有一个系列时，每维都按自身取整后的上界归一，点都落在外半圈，形状没有比较意义
  - [P2] setHighlightSeries(int idx) — 选中某个对象时加强它的多边形，并淡化其余系列
- 不适用：雷达是极坐标，没有 X/Y 轴，也不缩放或刷选，所以继承来的 setAxisNames/addReferenceLine/setZoomEnabled/setBrushEnabled 不起作用是合理的

## AstSankey
- 已具备：setSankeyData（整批替换为新实例；传 new SankeyData() 即清空）, 内置节点/连线悬停提示（不可配置）
- 缺失：
  - [P1] 自动订阅 SankeyData 变更，或新增 refresh() — 探针实测：原地调用 addNode/addLink 后重绘会抛 IllegalArgumentException: unknown node；即使用同一实例调用 setSankeyData 也一样抛，因为布局缓存只在实例引用变化时失效。现在增量更新只能每次重建新实例，需要暴露一个刷新包装方法
  - [P1] addNodeClickListener(Consumer&lt;String&gt; l) / addLinkClickListener(Consumer&lt;SankeyData.Link&gt; l) — 点击节点或流向来过滤明细表；现在只有 hover，没有点击回调
  - [P2] getSankeyData() — 取回当前数据，现在没有这个 getter
  - [P2] setHighlightNode(String name) — 选中节点时高亮它的上下游流向，并淡化其余部分
  - [P2] setValueFormatter(Function&lt;Double,String&gt; f) — 提示里的值要加单位或千分位，现在固定用 formatTick
  - [P2] renderToImage(int w, int h) / exportPng(File f, int w, int h) — 报表贴图；AstChart 系列已有这些方法，但本组件不是 AstChart 子类，没有继承到
- 不适用：坐标轴、缩放、刷选（流向图没有轴的概念）

## AstSparkline
- 已具备：AstSparkline(double...), setValues/getValues（setValues() 传空或 null 即清空）, setType/getType（LINE/BAR）, setColor/getColor
- 缺失：
  - [P0] appendValue(double v) + setMaxPoints(int n) — 实时监控需要逐点滚动的窗口；现在得自己写工具方法：getValues、复制并移位、再 setValues。而且 setValues 按索引做 tween 插值，滚动时整条线会变形抖动，而不是平移
  - [P1] setValueRange(double min, double max) / clearValueRange() — 需要固定纵向范围（如 CPU 0~100%）；现在每帧按数据的 min/max 自动归一，平稳数据的小波动会被放大成满幅锯齿
  - [P2] setShowMarkers(boolean)（标记末点和峰谷点）+ 悬停显示数值 — 在表格趋势列里查看当前值和极值
- 不适用：坐标轴、图例、点击回调、导出（这是没有轴和标签、嵌在表格或统计卡里的迷你图，交互和导出由宿主组件负责）

## AstWaterfallChart
- 已具备：setChartData（null 即清空）, getChartData, appendData, setTotalItem/getTotalItem, setColorMode/getColorMode, setTitle, setAxisNames, setZoomEnabled/getZoom, setCrosshairEnabled, setLegendVisible, renderToImage, exportPng, copyToClipboard
- 缺失：
  - [P1] addItemClickListener(ChartItemListener l)（回调类目索引、增量、累计值） — 点击某根柱子查看科目明细；AstChart 系列图表都没有点击回调，而瀑布图的 hitTestBrush 总是返回空
  - [P1] 公开 AstChart.HoverInfo，或提供包外能用的 setTooltipFormatter 包装 — 原因同雷达图：继承的方法签名用到 protected 的 HoverInfo，包外实测编译失败，金额无法加币种或单位
  - [P1] setTotalItems(int... idx) — 财务桥图常有期初、小计、期末多根合计柱；现在 setTotalItem 只支持一根
  - [P2] 让继承的 addReferenceLine(double, String) 在瀑布图上生效 — 用来画预算或目标线；现在 paintPlot 没有调用 paintReferenceLines，调用后没有任何效果也不报错
  - [P2] setValueLabelsVisible(boolean) — 柱子上显示增量值是报表截图的常见需求；现在只能继承重写，而柱子的几何计算是私有的
- 不适用：系列显隐、双 Y 轴、刷选（单序列图，构造时就隐藏了图例）

## AstTreemap
- 已具备：AstTreemap(TreemapNode), setRoot（整树替换并清空下钻栈）, drillDown(int...), drillUp(), 内置点击非叶子节点自动下钻, 内置悬停路径提示
- 缺失：
  - [P1] addNodeClickListener(Consumer&lt;TreemapNode&gt; l) — 点击叶子查看明细或联动表格；现在点击只会触发内部下钻，点击叶子没有任何回调
  - [P1] addDrillListener(Consumer&lt;TreemapNode&gt; l) + getCurrentNode() / getDrillPath() / canDrillUp() — 用户点击下钻后，需要同步面包屑和「返回上级」按钮的状态；现在下钻状态全是私有的，也没有事件
  - [P2] setDrillOnClick(boolean) — 想把点击留给查看明细时，可以关掉自动下钻
  - [P2] setValueFormatter(Function&lt;Double,String&gt; f) — 标签和提示里的值要加单位，现在固定用 formatTick
  - [P2] renderToImage(int w, int h) / exportPng(File f, int w, int h) — 报表贴图；本组件不是 AstChart 子类，没有继承到
- 不适用：坐标轴、图例、增量追加（这是层级占比图，TreemapNode 不可变，只能整树替换）

## AstHeatmap
- 已具备：setData/getData（整批替换）, getData().getValue（按坐标取格子值）, setColorScale/getColorScale, setShowHeaders/isShowHeaders, 内置悬停格子提示与描边
- 缺失：
  - [P1] setValue(int row, int col, double v)（NaN 表示空格） — 实时刷新单个格子（如设备×时段稼动率）；HeatmapData 不可变，现在要 getValues 深拷贝、修改、新建再 setData，而且每次 setData 都重放淡入动画，整张图会闪烁
  - [P1] addCellClickListener(CellClickListener l)（row/col/value/MouseEvent）+ int[] cellAt(Point p) — 点击格子查看明细或弹出右键菜单；现在只有 hover，没有点击回调，也没有坐标查询
  - [P1] setValueRange(double min, double max) / clearValueRange() — 多张图或多个时段对比时需要固定色阶范围；现在总是按当前数据的 min/max 归一，同一颜色在不同图里代表不同数值
  - [P1] setValueFormatter(Function&lt;Double,String&gt; f) — 提示里的值现在用 String.valueOf(double) 原样输出，可能出现 0.30000000000000004 这样的数，而且没有单位
  - [P2] setSelectedCell(int row, int col) / getSelectedCell()，以及框选 — 高亮选中的格子并联动其他视图
  - [P2] setShowColorBar(boolean) — 控制色条图例显隐；现在总是显示并占用右侧宽度
  - [P2] renderToImage(int w, int h) / exportPng(File f, int w, int h) — 报表贴图
- 不适用：无

## AstBarcode
- 已具备：setText/getText（换文本后重新编码）, setModuleWidth/getModuleWidth（1~4px）, setBarHeight/getBarHeight, setShowText/isShowText（条码下方文字的显隐）, exportPng(File)（打印用白底深色码）
- 缺失：
  - [P1] static boolean isEncodable(String text)（或 validate 返回第一个非法字符的下标） — 扫码或手输的内容（如含中文）显示前要先校验；现在 encode 是包私有的，只能 try/catch setText 抛出的 IllegalArgumentException
  - [P1] BufferedImage toImage()（可选 toImage(int scale)） — 直接交给 java.awt.print、标签打印机或嵌入报表，不用写临时文件；现在只有 exportPng(File)
  - [P2] setQuietZone(int modules) — 标签排版需要调整左右空白区；现在固定 10 个模块宽
  - [P2] setUsePrintColors(boolean)（或 setBarColor/setSpaceColor） — 深色主题下屏幕上显示的是反色条码，部分一维扫描枪读不了屏幕上的反色码
  - [P2] setSymbology(Symbology s)（EAN-13/Code 39/Code 128-C 数字压缩） — 用于零售商品码，以及缩短长数字串的条码宽度（目前属于 V1 不做的范围）
- 不适用：纠错级别（Code 128 没有纠错档，校验位总是会生成）

## AstQrCode
- 已具备：setText/getText（自动选版本并重新编码）, setEcLevel/getEcLevel, setModuleWidth/getModuleWidth（1~8px）, getVersion, getModuleCount, getMask, exportPng(File)（打印用白底深色码）
- 缺失：
  - [P1] static boolean canEncode(String text, EcLevel lv)（或 static int requiredVersion，超出容量返回 -1） — 动态拼出来的 URL 或 JSON 铭牌数据，显示前要判断是否超容量，必要时自动降低纠错档；现在 encode 是包私有的，只能 try/catch IllegalArgumentException
  - [P1] BufferedImage toImage()（可选 scale） — 直接打印或嵌入报表，不用写临时文件；现在只有 exportPng(File)
  - [P2] setQuietZone(int modules) — 空白区固定 4 个模块宽，紧凑标签排版时无法调整
  - [P2] setMinVersion(int v) — 标签模板要求内容不同的码图尺寸一致
  - [P2] boolean[][] getModules() — 输出成标签打印机指令（ZPL/TSPL），或自定义渲染
  - [P2] setFitToBounds(boolean) — 组件比首选尺寸大时缩放并居中；现在按整数像素固定画在左上角
- 不适用：无

## AstWaferMap
- 已具备：setWaferData/getWaferData, getWaferData().getCode（按坐标取 die）, setCompareAgainst/clearCompareAgainst/isCompareMode, setCategory/resetCategories, categoryLabel/categoryColor, setNotch/getNotchType/getNotchOrientation, 内置 die 悬停气泡
- 缺失：
  - [P0] addDieClickListener(DieClickListener l)（row/col/code/MouseEvent） — 点击 die 查看测试明细，或右键复测、改判，是质检刚需；现在只有 hover，文档的 V1 范围也明确写了不做「die 点击选中」
  - [P0] setSelectionMode(SelectionMode m) + getSelectedDies() / setSelectedDies(Collection&lt;Point&gt; dies) / clearSelection() / addSelectionListener(...) — 多选 die 并高亮，用于批量做墨点标记或复判
  - [P1] setBoxSelectEnabled(boolean) — 拖一个矩形框选区域内的有效 die，批量选中边缘环或成簇的缺陷区
  - [P1] setDieCode(int r, int c, int code) — 探针测试进行中逐个 die 刷新；WaferMapData 不可变，现在要 codesCopy、修改、新建再 setWaferData，而且每次都会收起悬停气泡
  - [P1] setTooltipFormatter(DieTipFormatter f)（由 r/c/code 生成多行文本） — 气泡需要显示 bin 名、测试值和晶圆坐标（含原点偏移）；现在固定显示「die (r,c) · label」
  - [P1] Map&lt;Integer,Integer&gt; getCategoryCounts() / double getYield() — 按组件自己的判据（die 中心在圆内）统计各 bin 数量和良率，给图例和角标用；这个判据是私有的，用户自己遍历 codes 会把圆外不画的 die 也算进去
  - [P2] setLegendVisible(boolean) — 内置 bin 图例（色块、标签、计数）
  - [P2] setValueData(double[][] v) + setColorScale(ColorScale s) + setValueRange(double min, double max) — 参数图（如膜厚、电阻）需要连续色阶和范围设置（目前属于 V1 不做的范围）
  - [P2] renderToImage(int w, int h) / exportPng(File f, int w, int h) — 质检报告贴图
- 不适用：无

### 域 13：composite 视图 A（12 组件）

## AstAndonBoard
- 已具备：setCalls(传空参即清空), getCallCount, getCountByStatus, getCallsByStatus, getStatus, statusFilter, respond, resolve, escalate, setCurrentUser, getCurrentUser, setOnCallChanged
- 缺失：
  - [P1] addCall(AndonCall c) — 实时新呼叫到达时追加一行。现在业务只能自己保存全部呼叫，再整批 setCalls 重新写入
  - [P2] removeCall(AndonCall c) / getCalls() — 把已结束的呼叫移出看板，并取回全部呼叫。现在只能用 getCallsByStatus 按状态分别取
  - [P2] refreshCall(AndonCall c) — 业务改了描述或时间后只重绘这一行。AndonCall 的链式 setter 能改数据，但视图不会刷新，只能 setCalls 重新写入
  - [P2] setOnCallClick(Consumer&lt;AndonCall&gt; l) — 点击呼叫行查看详情或定位工位
- 不适用：分页、内建发起呼叫表单、超时自动升级都是类注释申报的 V1 边界，未计入

## AstApprovalView
- 已具备：setRecords(传空参即清空时间线), getRecordCount, setStatus(再设 PENDING 可在回调失败后恢复按钮), getStatus, setActionsEnabled(等价于只读查看), isActionsEnabled, setRejectCommentRequired, setOnAction, getComment
- 缺失：
  - [P1] addRecord(ApprovalRecord r) / getRecords() — 同意/驳回回调里追加本次审批记录。类注释约定「记录追加归业务」，但没有追加或取回的方法，只能自己保存全部记录再 setRecords
  - [P1] setComment(String text)（传 null 即清空）— 同一视图切到下一张单据或驳回重开时清空或预填意见。setStatus 和 setRecords 都不清意见框，上一张单据的意见会留着
- 不适用：转交/退回按钮、会签与多级审批是 V1 边界申报，未计入

## AstBomExplorerView
- 已具备：setBom(传 null 即清空), expandAll, collapseAll, getSelected, setDetailRenderer, createDefaultDetail/fillDefaultDetail(protected 覆写点)
- 缺失：
  - [P1] setOnSelect(Consumer&lt;BomNode&gt; l) — 选中节点时联动外部，比如库存/替代料面板或工具栏按钮是否可用。现在选择变化只驱动右侧详情渲染，取消选中也没有通知
  - [P1] select(BomNode n) / selectByMaterial(String material)（自动展开上级并滚动定位）— 搜索并定位物料。内部 AstTable 是私有字段，它的 setSelectedRow、scrollToRow 和展开方法都调不到，需暴露包装方法
  - [P2] expand(BomNode n) / collapse(BomNode n) — 逐个节点展开或收起，现在只有全部展开/全部收起
  - [P2] exportExcel(File out) / setFilter(String keyword) — 导出 BOM 清单、按物料号筛选。AstTable 已有这些能力，但被私有字段挡住，需暴露包装方法
  - [P2] setLoading(boolean b) — 从 ERP 异步加载大 BOM 时显示加载状态
- 不适用：无

## AstChecklistCard
- 已具备：setInfo, setItems(重新写入即开新单并复位), getItemCount, getUncheckedCount, okItem, abnormalItem, getItemResult, setAbnormalNote, getAbnormalNote, suggestResult, submit, isSubmitted, setOnSubmit
- 缺失：
  - [P1] setOnItemChanged(BiConsumer&lt;Integer, ItemResult&gt; l) — 操作员点[异常]时马上弹窗收集异常备注或联动报修。现在改判没有事件；setAbnormalNote 在提交后会被拒，到 onSubmit 时已无法补备注
  - [P1] setReadOnly(boolean b) / loadResults(List&lt;ItemResult&gt; results, List&lt;String&gt; notes) — 查看历史点检单：填入判定结果后只读，且不触发提交回调。现在锁定只能靠 submit()，它会触发 onSubmit，只能先临时去掉监听器再绕过去
  - [P2] okAll() — 一键全部正常（班前点检常用）
  - [P2] getResults(): List&lt;ItemResult&gt; — 一次取回全部判定结果，现在要按下标逐个调 getItemResult
- 不适用：点检项增删（类注释申报用 setItems 重新写入复位）、提交二次确认是 V1 边界申报，未计入

## AstCrudPage
- 已具备：setColumns, getTable(委托 AstTable：取选中行用 getTable().getSelectedRows()，还可做列显隐/行单击/空态/导出), getPagination, setDataLoader(等价于刷新回调：reload/翻页/查询/定时刷新都会调 load), setData, reload, setRefreshInterval, setFilterFields, currentFilterParams, setColumnPanelEnabled, onCreate, setRowEditor, setDeleteConfirm, removeMemoryRows, setRowSelection
- 缺失：
  - [P1] setFilterValues(Map&lt;String,Object&gt; params) / resetFilter()（或 getFilterBar()）— 从看板或链接跳转时预置筛选并查询，或在代码里重置筛选。setFilterFields 在内部 new 出的 AstFilterBar 是私有字段，只有包私有的 getFilterBarForTest，需暴露包装方法
  - [P1] getSelectedRowData(): List&lt;Object[]&gt; — 取选中行的整行数据，用于批量操作或编辑时回填。现在只能拿 getTable().getSelectedRows() 的行号再逐格 getValueAt，AstTable 和 AstTableModel 都没有整行读取
  - [P1] setOnLoaded(Consumer&lt;DataLoader.PageResult&gt; l) / setOnLoadError(Consumer&lt;Exception&gt; l) — 数据装载完成后在 EDT 上更新汇总栏或默认选中，并能自定义失败提示。现在没有完成回调，失败时固定弹 Notification
  - [P1] setLoading(boolean b)（loader 模式装载期间自动开启）— 异步翻页/查询时显示加载状态。现在装载期间没有任何 loading 提示，库里 AstRecordList/AstSectionCard 已有 setLoading 先例
  - [P1] setRowActions(String[] labels, BiConsumer&lt;String,Integer&gt; handler) — 行内操作列（编辑/删除/详情）。现在编辑只能双击，删除只能勾选后点工具栏按钮
  - [P2] openCreate() / openEditor(int rawRow) — 在代码里打开新建或编辑（快捷键、跳转后直接编辑）。现在只能由按钮或双击触发回调
  - [P2] addMemoryRow(Object[] row) / updateMemoryRow(int rawRow, Object[] row) — 内存模式下的新增/修改，与 removeMemoryRows 对称。现在修改要按主键找到自己保存的那一行、原地改完再 reload；新增要 setData 全量写入，且页码回到 1
  - [P2] getToolbarRow() / addToolbarButton(JComponent c) — 加导出或批量操作按钮。自动创建的工具行没有 getter；如果先调 onCreate 再 setToolbar 换工具行，「新增」按钮会丢失
- 不适用：无

## AstDescCard
- 已具备：setItems, getItemCount, setColumns, setEditing(true 进入编辑/false 校验并保存), isEditing, cancelEditing, getValues, getValue, addExtra, setOnSaved, getTitle
- 缺失：
  - [P1] setEditable(boolean b) — 没有编辑权限或纯展示时隐藏「编辑」按钮。这个按钮是私有的，构造时就一定会创建，没有开关
  - [P1] setOnBeforeSave(Predicate&lt;Map&lt;String,String&gt;&gt; p) — 保存到后端失败时拒绝本次保存并停留在编辑态。现在 SaveListener 在值已写入后才触发，无法回退
  - [P2] setValues(Map&lt;String,String&gt; values) / setValue(String label, String value) — 主从联动时按 label 回填或单项刷新，不必每次重建 ItemSpec
  - [P2] clear()（显示空态占位）— 主从联动中没有选中记录时回到空态。setItems 不接受空数组
- 不适用：无

## AstDeviceMonitorView
- 已具备：addDevice, setDevices(传空列表即清空), getDeviceCount, updateMetric(任意线程可调), setStatus(任意线程可调), setOnDeviceClick, getFaultCount
- 缺失：
  - [P1] removeDevice(String id) — 设备下线或拆除时移出监控墙。现在只能用 setDevices 整组重建；而重建是按初始 spec 建卡，其他卡通过 setStatus/updateMetric 写入的实时状态、单指标值和趋势追加点都会被还原（addDevice 也会触发同样的重建）
  - [P2] getStatus(String id) / getCountByStatus(DeviceStatus s) — 汇总条显示四种状态的数量，以及查询单台设备当前状态。现在只有 getFaultCount
  - [P2] updateMetrics(String id, Map&lt;String,Double&gt; values) — 一次推送多个指标。现在要逐个调 updateMetric，每次单独切到 EDT 重绘
  - [P2] setStatusFilter(DeviceStatus... visible) — 只显示故障或离线设备
- 不适用：故障闪烁动画、故障卡自动置顶是 V1 边界申报，未计入

## AstFilterBar
- 已具备：collectParams(取过滤条件), reset(复位并触发查询), setOnQuery, setOnParamsChanged, FilterFieldSpec.defaultValue(构造时预置)
- 缺失：
  - [P1] setValue(String label, Object value) / setParams(Map&lt;String,Object&gt; params) — 在代码里回填筛选条件（看板跳转时预置、恢复上次查询）。现在只能在构造时用 defaultValue
  - [P1] setOptions(String label, List&lt;String&gt; options) — 下拉选项异步加载或字典刷新。字段规格在构造时就固定了，之后改规格不生效，只能重建整个筛选条
  - [P2] query() — 在代码里触发查询，现在只有 reset() 会顺带触发
  - [P2] getControl(String label) — 定制单个控件（占位符、禁用状态）
- 不适用：loading、空态、只读切换对纯输入条不适用

## AstFormDialog
- 已具备：show(打开弹窗并注册确认回调，校验内建), 静态 show 快捷方法, setInitialValues(等价于设字段值), setOkText, setCancelText, setWidth, setAsync, setSteps
- 缺失：
  - [P0] close()（配合 setSubmitting(boolean) 保持 loading）— 异步提交：listener 先返回 false，后台保存完成后在代码里关闭弹窗。SubmitListener 文档要求「完成后自行关闭弹窗」，但本类和 AstDialog 都没有公开的关闭方法；而且 listener 返回 false 时 setAsync 会立即取消 loading
  - [P1] getValues(): Map&lt;String,String&gt; / validate(): boolean — 在弹窗外取表单值（暂存草稿、外部联动）和单独校验。collectValues 和 validateForm 都是私有的
  - [P1] setFieldEnabled(String label, boolean enabled) / setFieldVisible(String label, boolean visible) — 编辑时让主键只读、按条件显隐字段。内部 AstDynamicForm 已有这些能力，但 form 是私有字段，需暴露包装方法
  - [P1] setOnCancel(Runnable r) — 点取消、按 Esc 或点 × 关闭时收到通知（释放编辑锁、恢复选中）。现在传给 AstDialog 的结果回调是 null
  - [P1] addField(String label, JComponent comp) — 嵌入自定义控件。AstFormList 文档说可以放进 FormDialog，但 FieldSpec 没有自定义类型、form 又是私有，实际没有入口
  - [P2] reset() — 同一实例连续录入时清空输入和错误提示。现在再次 show 会保留上次输入
  - [P2] addRule(String label, AstForm.ValidationRule... rules) — 跨字段或异步校验。FieldSpec 只支持 required 和 regex，AstForm 的 CrossFieldRule/AsyncRule 用不到
- 不适用：无

## AstFormDrawer
- 已具备：show(打开抽屉并注册确认回调，校验内建), setInitialValues(等价于设字段值), setOkText, setCancelText, setWidth, setAsync, setSteps
- 缺失：
  - [P0] close()（配合 setSubmitting(boolean)）— 异步提交完成后在代码里关闭抽屉，约定与 FormDialog 相同。类里已有私有的 closeDrawerCard，需暴露包装方法
  - [P1] getValues(): Map&lt;String,String&gt; / validate(): boolean — 同 FormDialog，collectValues 和 validateForm 是私有的
  - [P1] setFieldEnabled(String label, boolean enabled) / setFieldVisible(String label, boolean visible) — 同 FormDialog，form 是私有字段，需暴露包装方法
  - [P1] setOnClosed(Runnable r) — 点取消、按 Esc、点 × 或点遮罩关闭时收到通知。AstDrawer.show 支持 onClosed，本类传的是 null
  - [P1] addField(String label, JComponent comp) — 同 FormDialog，用于嵌入 AstFormList 等自定义控件
  - [P2] static show(Window owner, String title, FieldSpec[] specs, SubmitListener l) — 与 FormDialog 的快捷方法对称
  - [P2] reset() — 同 FormDialog
- 不适用：无

## AstFormList
- 已具备：addGroup, removeGroup, getGroupCount, getGroupForm(可拿到每组子表单调 setFieldEnabled/reset 等), validateGroup, getValues, setValues(按数据对齐组数并回填；传空列表即清空)
- 缺失：
  - [P2] validateAll(): boolean — 提交前一次校验所有组，现在要循环调 validateGroup
  - [P2] setOnGroupsChanged(Runnable r) — 增删组后联动（更新合计、提交按钮是否可用）
  - [P2] setMaxGroups(int max) — 限制组数，达到上限时禁用「添加」
  - [P2] setEditable(boolean b) — 只读查看时隐藏「添加」和每组标题上的「删除」
- 不适用：删除确认按类注释通过继承重写 removeGroup 实现；整体走 FormValueProvider 取值是 V1 申报，未计入

## AstHandoverLog
- 已具备：setTodos, getTodoCount, getOpenTodoCount, completeTodo, setOnTodoCompleted, setEntries, getEntryCount, getPendingEntryCount, confirm, setOnConfirmed
- 缺失：
  - [P1] setCurrentUser(String user) — 行内「确认」按钮用当前登录人作为确认人。现在用的是 entry.to，没填接班人时会写入字面量 "?"；AstAndonBoard 已用 setCurrentUser 修过同类问题
  - [P1] addEntry(HandoverEntry e) / addTodo(TodoItem t) — 交班时追加一条记录或新增待办。现在只能自己保存全部数据，再 setEntries/setTodos 重新写入
  - [P2] getTodos() / getEntries() — 取回当前数据（滚到下一班时，筛出未完成待办、carried 加 1 后重新写入）
  - [P2] setReadOnly(boolean b) — 查看历史交接日志时禁用勾选和确认按钮
- 不适用：内建的新建交接表单和分页是 V1 边界申报，未计入

### 域 14：composite 视图 B（12 组件）

## AstIqcCard
- 已具备：setInfo, setItems, getItemCount, getUntestedCount, passItem, failItem, getItemResult, suggestVerdict, setConcession, isConcession, submit, isSubmitted, setOnSubmit
- 缺失：
  - [P1] `void setResults(ItemResult[] results, boolean concession, boolean submitted)` — 回显草稿或已提交单，现只能逐项 passItem/failItem 重放，要锁定还得调 submit() 并连带触发 onSubmit
  - [P1] `boolean reopen()` — submit 先锁卡后回调，入库失败时没有解锁入口，只能 setItems 清空全部判定
  - [P1] `void setOnItemJudged(BiConsumer&lt;Integer, ItemResult&gt; l)` — 行内合格/不合格钮无事件出口，暂存草稿、不合格即时提示都没有触发点
  - [P1] `void setReadOnly(boolean b)` — 无权限或复核查看时锁定判定，继承的 setEnabled 未覆写、不级联行内按钮
  - [P1] `void setTitle(String title)` — setItems 是「新检验单」语义，但检验单号构造即定，复用卡片时单号残留；需先给 AstCard 补 setTitle（title 现为 final）
  - [P2] `IqcItem getItem(int i)` / `List&lt;IqcItem&gt; getItems()` — 由 failIndexes 反查项目、取回当前检验项
  - [P2] `String getMaterial()` / `String getBatch()` / `String getSupplier()` — 取回头部信息，现仅可写
  - [P2] `void resetJudgement()` — 同一批项目重判，现须重传 items
  - [P2] `boolean updateItem(int i, IqcItem item)` / `void addItem(IqcItem item)` / `boolean removeItem(int i)` — 检验中增删项目，类注释已申报 V1 不做
  - [P2] `void setLoading(boolean b)` — 取检验单期间占位，现 0 项时只显示表头行、无空态
- 不适用：无

## AstKpiBoard
- 已具备：addKpi, setKpis（整组替换，空列表=清空）, getKpiCount, setLiveSource（定时拉取数值）, KpiCardSpec.onClick（卡片点击）
- 缺失：
  - [P0] `boolean updateKpi(String title, double value)` / `boolean updateKpi(String title, KpiCardSpec spec)` — 单指标推送更新，现只有 setKpis 整墙重建（数值卡全部从 0 重滚）或 setLiveSource 定时拉取（只改数值，delta/trend/valueText 不动）；命名可对齐 AstDeviceMonitorView.updateMetric
  - [P1] `boolean removeKpi(String title)` — 下线单张指标卡，现需调用方自持全量重灌 setKpis
  - [P1] `List&lt;KpiCardSpec&gt; getKpis()`（配 KpiCardSpec getter） — 取回当前指标，specs 私有且 KpiCardSpec 无任何 getter
  - [P1] `void setLoading(boolean b)` — 首屏取数时卡片骨架占位，现取数中会显示成「暂无数据」空态
  - [P2] `double getKpiValue(String title)` — 读回单卡当前值，AstStatistic.getValue 已有但 statistic 在私有 KpiCard 内
  - [P2] `void setColumns(int columns)` — 运行时改列数，grid 与 AstGrid.columns 均为 final，需重建栅格
  - [P2] `void setEmptyDescription(String text)` — 定制空态文案，需暴露包装方法（empty 私有，AstEmpty.setDescription 已有）
- 不适用：只读切换（纯展示板，无编辑动作）

## AstListPage
- 已具备：setFilter, setToolbar, setTable, setPagination, static bind(table, pager, allRows, pageSize)（全量翻页接线）
- 缺失：
  - [P1] `JComponent getFilter()` / `JComponent getToolbar()` / `JComponent getTable()` / `JComponent getPagination()` — 四槽只写不可读，页面对象传给他处后拿不到子件；返回 JComponent 可与子类 AstCrudPage 的 `AstTable getTable()` 协变兼容
  - [P1] `int[] getSelectedRows()` — 页面级取选中行（槽内为 AstTable 时转发，否则空数组），现只能靠调用方自持表格引用
  - [P2] `void setOnRefresh(Runnable r)` / `void refresh()` — 页面级刷新约定，模板自身无刷新触发点，且类注释裁定查询行为属业务层，CRUD 场景用 AstCrudPage.reload
  - [P2] `int getCurrentPage()` / `void setCurrentPage(int p)` / `void setPageSize(int n)` — 页面级分页委托（槽内为 AstPagination 时转发），现直接操作自持的 pager 即可
  - [P2] `static void bind(AstTable table, AstPagination pager, List&lt;Object[]&gt; allRows, int pageSize, boolean keepPage)` — 现 bind 首步强制回第 1 页，刷新数据无法停留当前页
  - [P2] `static void unbind(AstPagination pager)` — 切片闭包记在私有 BOUND_SLICES 且不返回，切到服务端分页时无法卸载
  - [P2] `void clearFilter()` / `void clearToolbar()` / `void clearPagination()` — 可选槽传 null 抛 IAE，设置后无法移除
- 不适用：子组件由调用方注入并自持引用，不属「必须摸私有字段」；CRUD 通道按设计在子类 AstCrudPage（getTable/getPagination/reload/setRowSelection），故不判 P0

## AstMasterDetailView
- 已具备：setMasterColumns, setMasterData（设主数据，空列表=清空）, setMasterLoader, setDetailRenderer（选中主行联动+设从数据的等价物）, setDetailPlaceholder, getSelectedRawRow, setSelectedRawRow（-1=清选）
- 缺失：
  - [P0] `void refresh()` — loader 模式详情保存后重取当前页并恢复选中，现只能再调 setMasterLoader（回第 1 页、清选择），且无完成回调可接 setSelectedRawRow
  - [P1] `AstPagination getPagination()` / `void setPageSize(int n)` — 需暴露包装方法：pager 私有，setMasterLoader 的 javadoc 写「可经 AstPagination#setPageSize 调整」实际够不到，页大小锁死默认 10；AstRecordList、AstCrudPage 均已暴露
  - [P1] `Object[] getSelectedRowValues()` — 外部工具栏「编辑选中行」取行值，loader 模式行数据只在私有 data，现只能在 renderer 里顺手截存
  - [P1] `void setOnSelectionChanged(BiConsumer&lt;Integer, Object[]&gt; l)` — 选择变化事件，renderer 有同值短路且清选时不调用，工具栏启停没有可靠触发点
  - [P1] `void updateMasterRow(int rawRow, Object[] values)` / `void addMasterRow(Object[] values)` / `void removeMasterRow(int rawRow)` — 内存模式单行变更，现只能 setMasterData 全量重灌并清选回占位，再手动恢复选中
  - [P1] `void setLoading(boolean b)` — loader 装载期无任何加载态（AstRecordList 有自动骨架），AstTable 也无 loading，需在本层补
  - [P1] `void refreshDetail()` — 详情依赖的外部数据变化后强制重渲染，同行同 renderer 同数据版本被短路，现只能换新 renderer 实例绕过
  - [P2] `List&lt;Object[]&gt; getMasterData()` — 取回当前行数据快照
  - [P2] `void setMasterRowDoubleClickListener(Consumer&lt;Integer&gt; l)` — 双击打开编辑，需暴露包装方法（master 私有，AstTable.setRowDoubleClickListener 已有）
  - [P2] `void setMasterFilterParams(Map&lt;String, Object&gt; params)` — DataLoader 第三参恒为空 Map，现靠闭包加重设 loader 绕过
  - [P2] `void setMasterWeight(double weight)` — 分栏比例固定 0.4，split 是构造局部变量
  - [P2] `void setMasterEmptyComponent(JComponent c)` — 定制主表空态，AstTable.setEmptyComponent 已有未包装
- 不适用：只读切换（详情内容由业务 renderer 决定）

## AstRecordList
- 已具备：setData（空列表=清空）, setDataLoader, refresh, setFilterParams, setRecordFilter, getPagination（翻页监听经此）, setPageSize, setLoading, getRecord, getCheckedRecords, setRecordChecked, setAllChecked, setSelectable, setCrossPageSelection, setRowRenderer
- 缺失：
  - [P1] `void setOnRecordClick(BiConsumer&lt;RecordSpec, Integer&gt; l)` — 行点击打开详情，行内鼠标监听只管 hover，setRowRenderer 绕过会丢默认五要素和勾选框；可先用 RecordSpec.actions 详情钮替代（demo 即如此），故不判 P0
  - [P1] `void setOnCheckedChanged(Consumer&lt;List&lt;RecordSpec&gt;&gt; l)` — 批量工具栏启停、已选计数没有触发点，需暴露包装方法（rowChecks/selectAllCheck 私有）
  - [P1] `void addRecord(RecordSpec r)` / `boolean removeRecord(RecordSpec r)` — 内存模式增删，现只能 setData 全量（回第 1 页并清勾选）；单项改内容可改 RecordSpec 后 refresh()，标题 final 除外
  - [P2] `List&lt;RecordSpec&gt; getRecords()` — 取回内存全量，现只有当前页 getRecord/getRowCount
  - [P2] `void setEmptyDescription(String text)` — 定制空态文案，需暴露包装方法（emptyView 私有，AstEmpty.setDescription 已有）
  - [P2] `void setOnLoadError(Consumer&lt;Exception&gt; l)` — 业务接管装载失败（重试或降级），现固定弹通知
  - [P2] `Map&lt;String, Object&gt; getFilterParams()` — 读回当前过滤参数快照
- 不适用：只读切换（本件定位只读列表，无内建增删改）

## AstScheduleBoard
- 已具备：setOrders（空数组=清空）, getOrderCount, getCountByStatus, getOrdersByStatus, getLineCount, getStatus, start, complete, delay, resume, updateProgress, setOnOrderChanged, setOnOrderClicked, setSelected, getSelected
- 缺失：
  - [P0] `WorkOrder status(OrderStatus s)` / `WorkOrder doneQty(int done)`（WorkOrder 链式） — 从服务端恢复在制看板时注入真实状态和完成量，两字段无写入口，只能 setOrders 后摘掉 onOrderChanged 重放 start/updateProgress/delay 流转
  - [P1] `boolean addOrder(WorkOrder o)` / `boolean removeOrder(WorkOrder o)` — 插单、撤单，现需调用方自持全量重灌 setOrders
  - [P1] `WorkOrder findOrder(String orderNo)` — 推送消息只带单号时定位工单，流转 API 全要实例身份，现需自建索引
  - [P1] `void setLoading(boolean b)` — 取数期占位，现无数据即显示空态
  - [P2] `List&lt;WorkOrder&gt; getOrders()` — 取回全量，现可 getOrdersByStatus 四态拼接但丢失插入序
  - [P2] `boolean moveOrder(WorkOrder o, String line, String slot)` — 改线、改时段，line/slot 为 final，类注释已申报 V1 排产编辑归业务
  - [P2] `void setSlots(String... slots)` / `List&lt;String&gt; getSlots()` — 切换周次或班次列，槽位构造即定
  - [P2] `void setTitle(String title)` — 切换排产周期标题，需先给 AstCard 补 setTitle
- 不适用：只读切换（行内无流转钮，流转全走 API）

## AstSectionCard
- 已具备：setContent, setTabs, setTabContent, setSplit, setSplitOrientation, getTabCount, getSelectedTab, setSelectedTab, addExtra, setCollapsible, setCollapsed, isCollapsed, setLoading, isLoading, getTitle
- 缺失：
  - [P1] `void setOnTabChanged(IntConsumer l)` — 切页懒加载、刷新没有触发点，需暴露包装方法（tabs 私有，AstTabs.addChangeListener 够不到）
  - [P1] `void setOnCollapsedChanged(Consumer&lt;Boolean&gt; l)` — 用户点折叠钮无事件，展开时懒取数、折叠态持久化做不到
  - [P1] `void setTitle(String title)` — 有 getTitle 无 setter，标题带动态计数时改不了；需先给 AstCard 补 setTitle
  - [P2] `void setTabEnabled(int index, boolean enabled)` — 按权限禁用页签，AstTabs 已有未包装
  - [P2] `void setTabTitle(int index, String title)` — 页签带角标计数，AstTabs 也需补
  - [P2] `JComponent getContent()` / `JComponent getTabContent(int index)` — 读回已装配内容
  - [P2] `void setSplitWeight(double weight)` — 调分栏比例，splitBody 私有，AstSplit.setResizeWeight 已有
  - [P2] `void removeExtra(JComponent c)` — 移除头部附加项，AstCard 无移除 API 需先补
- 不适用：数据注入与行级事件（纯容器，内容由调用方自持）

## AstShellPage
- 已具备：setTitle, setUserArea, setNav（整树注册页面）, setContent, showPage（切换页面）, getCurrentPageId（取当前页）, setOnPageChanged, setCollapsed, isCollapsed
- 缺失：
  - [P1] `AstShellPage addPage(String parentId, NavItem item)` / `boolean removePage(String id)` — 按权限或业务动态增删单页，现只有 setNav 整树重建（回落首页、展开侧栏）
  - [P1] `void setPageExtra(String id, JComponent c)` — 页头右侧操作区，titleRow 已留位但类注释写「不设 API」，按钮只能塞进页面内容
  - [P2] `boolean hasPage(String id)` / `List&lt;String&gt; getPageIds()` — 深链或权限跳转前预判，showPage 未知 id 抛 IAE
  - [P2] `void setPageTitle(String id, String title)` — 动态改页标题和面包屑（如带单号），NavItem.title 为 final
  - [P2] `void setOnBreadcrumbClick(Consumer&lt;String&gt; l)` — 面包屑回跳，AstBreadcrumb.setItemClickListener 已有但未接线
  - [P2] `void setOnCollapsedChanged(Consumer&lt;Boolean&gt; l)` — 持久化侧栏折叠偏好
  - [P2] `void addPageChangeListener(Consumer&lt;String&gt; l)` / `void removePageChangeListener(Consumer&lt;String&gt; l)` — setOnPageChanged 单槽且传 null 抛 IAE，无法注销
  - [P2] `void setPageChangeGuard(Predicate&lt;String&gt; g)` — 离开未保存页时拦截切换
  - [P2] `String getTitle()` — 读回产品名
- 不适用：loading、只读、空态（壳容器，页内状态归各页内容）

## AstSpcAnalysisPage
- 已具备：setSamples, setSubgroupSize, setShowMr, setViolationRules, setLslUsl, setSampleLabels
- 缺失：
  - [P0] `List&lt;Integer&gt; getViolations()` / `double getCp()` / `double getCpk()` — 读取判异点与能力指数用于报警、锁批、写报告；全类零 getter，chart 和能力值均私有，需暴露包装方法，否则业务只能自行重算，违背类注释的单源纪律
  - [P1] `void clearSpecLimits()` — 切到无规格限特性时回「未设置」，AstControlChart.clearSpecLimits 已有；类注释称重复 setLslUsl 覆盖即可，但覆盖回不到未设置
  - [P1] `void appendSamples(double... values)` — 在线采样逐点追加，现需调用方自持全量 setSamples（类注释申报 V1 无实时通道）
  - [P1] `void setOnViolationClicked(IntConsumer l)` — 点判异行定位样本或批次，需暴露包装方法（table 私有，AstTable.setRowClickListener 已有）
  - [P1] `boolean isShowMr()` / `int getSubgroupSize()` / `void setOnModeChanged(IntConsumer l)` — 读当前模式、感知用户切换分段，segmented 私有且底层 getter 未透出
  - [P1] `void setLoading(boolean b)` — 取样本期间占位，现只有空图
  - [P2] `boolean exportChartPng(File file, int width, int height)` / `File exportViolationsCsv(File out)` — 质量报告导出，AstChart.exportPng、AstTable.exportCsv 已有未包装
  - [P2] `double[] getSamples()` / `double[] getControlLimits()` — 取回样本快照和控制限，底层已有
  - [P2] `void clear()` — 清空回初态，setSamples(new double[0]) 在 X̄-R 模式被 IAE 拒绝
  - [P2] `void addCustomRule(AstControlChart.CustomRule r)` — 自定义判异规则，类注释申报留后续批次
- 不适用：只读切换（分析页无编辑动作）

## AstToolLifeView
- 已具备：setTools（空数组=清空）, getToolCount, getCountByStatus, getStatus, replace, setOnReplaced, ToolItem.usage（仅改数据）
- 缺失：
  - [P0] `boolean updateUsage(ToolItem t, int used)` / `boolean updateUsage(String code, int used)` — 寿命汇报是核心数据流，ToolItem.usage() 只改数据不刷新，显示与 getCountByStatus 脱节，现只能全量 setTools；类注释承诺的「newUsed ≥ 旧值否则 IAE」usage() 也未实现，宜在此落地
  - [P1] `void addTool(ToolItem t)` — 类注释写换刀后新刀「以新实例入列」，但无入列 API，现需全量 setTools
  - [P1] `List&lt;ToolItem&gt; getTools()` / `List&lt;ToolItem&gt; getToolsByStatus(ToolStatus s)` — 取回全量、列出临期和到期刀，现只有计数（AstScheduleBoard 有 getOrdersByStatus 先例）
  - [P1] `ToolItem findTool(String code)` — 机床数据按刀号上报时定位实例，replace 要求实例身份
  - [P1] `void setOnToolClicked(Consumer&lt;ToolItem&gt; l)` — 行点击看换刀记录，行区无点击事件（AstScheduleBoard 有 setOnOrderClicked 先例）
  - [P1] `void setReplaceGuard(Predicate&lt;ToolItem&gt; g)` — 行内换刀钮点击即落 REPLACED 终态且不可撤销，无法插二次确认或权限校验
  - [P1] `void setReadOnly(boolean b)` — 查看角色隐藏行内换刀钮，继承的 setEnabled 未覆写、不级联
  - [P1] `void setLoading(boolean b)` — 取数期占位，现无数据即显示空态
  - [P2] `boolean removeTool(ToolItem t)` — 清理历史刀，现需全量 setTools
  - [P2] `void setTitle(String title)` — 切换车间，需先给 AstCard 补 setTitle
- 不适用：无

## AstTraceabilityView
- 已具备：setTrace, setTimeline（空列表=回占位）, getSelected
- 缺失：
  - [P0] `void setOnNodeSelected(Consumer&lt;TraceNode&gt; l)` — 需暴露包装方法：类注释让外部经 getSelected 拉取详情，但无事件外部不知何时拉，tree 私有；注意 AstTree.setNodeClickListener 只在鼠标点击路径派发
  - [P1] `void setSelected(TraceNode n)` / `boolean selectLot(String lot)` — 打开页面即定位可疑批次，AstTree.findNodeByUserObject/selectNode/scrollToNode 已有未包装
  - [P1] `void clearTrace()` — 查询无结果时回占位，setTrace(null) 抛 IAE，设过谱系后回不去
  - [P1] `void setTimelineItems(List&lt;AstTimeline.Item&gt; items)` — 时间线展示真实时间、结果类型和描述，setTimeline 只收文案且时间戳槽被序号占用
  - [P1] `void setLoading(boolean b)` — 多层上溯查询期占位，现只有未设谱系占位或旧树
  - [P2] `TraceNode getTrace()` — 取回当前中枢批次
  - [P2] `void expandAll()` / `void collapseAll()` — 深层谱系收放，AstTree 已有未包装
  - [P2] `void setOnNodeDoubleClicked(Consumer&lt;TraceNode&gt; l)` — 双击跳转批次详情，AstTree.setNodeDoubleClickListener 已有未包装
  - [P2] `void setNodeColor(TraceNode n, Color c)` — 标红可疑批次，AstTree.setNodeColor 已有未包装
- 不适用：只读切换（纯查询视图）；单项增删（谱系按 setTrace 整树换装）

## AstWorkOrderReportPage
- 已具备：setWorkOrder（null=清除）, getWorkOrder, setStations, setTeams, setReportListener, addReport, getSummary, getEntryCount
- 缺失：
  - [P0] `void setReports(List&lt;ReportEntry&gt; list)` / `void clearReports()` — 换工单、换班、重进页面时重载今日明细；entries 和 table 私有，只能逐笔 addReport 追加且无法清空，setWorkOrder 也不清，汇总会跨单串账
  - [P1] `List&lt;ReportEntry&gt; getReports()` — 收班核对或导出明细，现只有笔数和汇总
  - [P1] `boolean removeReport(int index)` / `boolean updateReport(int index, ReportEntry e)` — 撤销或更正误报，现入列后不可改
  - [P1] `void setSubmitting(boolean b)` — ReportListener 在 EDT 同步执行，MES 提交会卡界面；需配异步提交通道和按钮 loading，AstButton.setLoading 已有但 submitBtn 私有
  - [P1] `void setReadOnly(boolean b)` — 工单关闭或无权限时锁表单，setWorkOrder(null) 只禁按钮，继承的 setEnabled 不级联
  - [P1] `void setFormValues(String station, String team, int good, int defect, int scrap)` — 扫码上岗预填工位班组，需暴露包装方法（form 私有）
  - [P2] `boolean submit()` — 扫码枪或回车触发报工，onSubmitReport 私有
  - [P2] `List&lt;String&gt; getStations()` / `List&lt;String&gt; getTeams()` — 读回下拉数据源
  - [P2] `void setOnReportClicked(Consumer&lt;ReportEntry&gt; l)` — 点今日明细行查看或更正，table 私有，AstTable.setRowClickListener 已有
  - [P2] `File exportReports(File out)` — 收班导出，AstTable.exportCsv 已有未包装
- 不适用：无

## 五、建议补齐批次（供决策，未动代码）

- **批次 A（横切面，收益最大）**：
  1. 输入族焦点转发 + FloatField 变化监听（AstInput/TextArea/InputNumber/FloatField/ScanField/SearchInput/AutoComplete）
  2. 四选择器 setEnabled 生效（Cascader/DatePicker/TimePicker/ColorPicker）+ DatePicker.setDisabledDate + Cascader 回填
  3. 弹层编程式 close 全链路（AstDialog/AstDrawer/AstFormDialog/AstFormDrawer）
  4. AstTable.setValueAt/removeRow/setEditable
  5. 监听器注册规范统一：add/remove 成对、多播、可传 null 清除（波及 InputNumber/Rate/Collapse/ShellPage/Mentions/Transfer 等）
- **批次 B（实时数据流与点击交互）**：Sparkline.appendValue、ControlChart.appendSample、KpiBoard.updateKpi、ToolLife.updateUsage、Heatmap.setValue、WaferMap.setDieCode；图表族点击回调（Pie/Wafer/Gantt/Timeline/AlarmPanel 优先）；AstChart.HoverInfo 提 public
- **批次 C（表单集成）**：FloatField/AutoComplete/TimePicker/TriStateCheckBox 实现 FormValueProvider；AstForm.validateField/removeField/getValues/setValues/setFieldError/focusField
- **批次 D（增量更新与 final 解封）**：Tree 增删刷新、Transfer.setData、Menu/Collapse/Segmented 移除项、Image.setImage、Tag.setType、Card.setTitle（连带 8+ 复合视图）、Carousel/Gauge/Descriptions/Grid 运行时参数
- **批次 E（P2 择优）**：导出族（Barcode/QrCode toImage、非 AstChart 系 renderToImage）、getters 补齐、键盘可达性等

---

*本报告由 14 个并行审计域汇总生成；P0 项经主会话 20/20 静态抽查复核。原始审计声明中的「实测/jshell/探针」为子代理运行证据。*
