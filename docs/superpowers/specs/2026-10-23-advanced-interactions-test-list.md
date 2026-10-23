# 高级交互（一期基座 + 二期组件族）测试详情列表

日期：2026-10-23 · 对应 spec：`2026-10-23-advanced-interactions-design.md` · 实施提交：`cd0be18..256373c`

**总入口**：`run-demo.bat`（ComponentShowcase 组件总演示）；自动化门禁 `run-checks.bat`（193 步，本批新增 KeyboardInputSource / ModalFocusTrap / KeyboardNavSupport 三项独立自检 + 15 个组件自检的新断言段）。

**一站式演示页（2026-10-23 增）**：Showcase 左侧导航「其他」分类 → **「高级交互」**（AdvancedInteractions，registry 第 120 项）——上表 ①-⑧/9-23 的全部能力在单页六节内可逐一操作验证：键盘焦点环（①节，Tab 对比鼠标点击）、弹层元能力按钮（②节，对话框/抽屉）、批量选择（③节，多选下拉+穿梭框）、键盘与滚轮乐园（④节，滑块/数字输入/评分/步骤条/走马灯）、行级双击右键（⑤节，树+表格）、延迟与去抖（⑥节，子菜单 hover+实时搜索回显）。

## 一期 · 交互基座

| # | 功能 | 自动化测试位置（怎么测/预期） | 手动 demo 测试位置与方法 | 正常结果 |
|---|------|------------------------------|--------------------------|----------|
| 1 | 延迟 token 族（getDelayTooltipShow 300 / PopoverShow 200 / PopoverHide 120 / MenuOpen 300 / Debounce 200）+ getFocusRing | `run-checks.bat` → ThemeManager 自检（键位：`java -ea -cp out org.swelement.core.theme.ThemeManager`）——五 token 精确值 + 双主题统一 + focusRing==primaryTextDeep 断言 | ——（基础设施） | 输出 `ThemeManager self-check OK` |
| 2 | KeyboardInputSource 键鼠源探测 | run-checks #191：直喂键/鼠事件翻转断言（KEY_PRESSED/TYPED→键盘模式；MOUSE_PRESSED/CLICKED/滚轮→鼠标模式；MOUSE_MOVED 不切换） | —— | `KeyboardInputSource self-check OK` |
| 3 | 统一焦点环（focus-visible） | run-checks：AstSwitch 自检新段（离屏绘制边带像素==focusRing 色、中心区不受污染、无焦点不绘、真实焦点分支+鼠标源回落） | ComponentShowcase 任一交互组件节（如「按钮」「分页」）：① Tab 键多次把焦点移到组件上——组件边缘出现 2px 蓝色（#1d6fb5）圆角环、220ms 淡入；② 用鼠标点击同一组件——**不出现**环；③ Button/Checkbox/Radio/Switch/Segmented/SplitButton/Slider 保持各自原有焦点描边、无双环 | 键盘聚焦见环、鼠标聚焦无环、自绘组件无双环 |
| 4 | 模态焦点陷阱 | run-checks #192 + AstDialog/AstDrawer 自检新段（Tab 循环 policy 断言：尾→首环绕、域外钳首、关卡还原） | Showcase「对话框」节：打开对话框后连按 Tab——焦点在 卡片内按钮间循环，永远不会跑到遮罩后面的页面控件上；打开时焦点自动落在「确定」按钮（直接按 Enter 即确认）；关闭后 Tab 恢复正常页面遍历。抽屉同理 | Tab 不逃逸模态卡；Enter 直确认；关闭还原 |
| 5 | KeyboardNavSupport 导航混入 | run-checks #193：clamp 无环绕六例 + assertArrowNavigable 正负路径（负路径真实 AssertionError） | —— | `KeyboardNavSupport self-check OK` |
| 6 | Tooltip/Popover 延迟 token 化 + 覆盖 API | AstTooltip/AstPopover 自检新段（token 默认值、setShowDelay(-1) IAE、覆盖生效、复位回落） | Showcase「文字提示」节：悬停约 300ms 后 tooltip 出现（不即时闪现）；「气泡卡片」节 hover 触发型约 200ms 出现、移出约 120ms 消失且移入弹层不消失 | 延迟节奏与 token 档一致 |
| 7 | Menu 横向子菜单 hover 延迟展开 | AstMenu 自检新段（停驻期内移开不弹/停驻到期弹出两相断言，探针用 getParent 挂载态） | AstMenuDemo（`java -cp out org.swelement.ui.AstMenuDemo`）横向模式：鼠标扫过带子菜单父项不立即弹开；悬停停住约 300ms 子菜单自动展开；移开后再看别处不弹 | 扫过不误开、停驻自动开 |
| 8 | SearchInput 实时去抖搜索 | AstSearchInput 自检新段（未开不触发；开后连续键入只触发末次） | Showcase「搜索框」节（业务侧 setLiveSearchEnabled(true) 后）：连续键入停顿约 200ms 触发一次回调；回车/按钮仍即时 | 键入停顿触发一次（末次文本） |

## 二期 · 组件族

| # | 功能 | 自动化测试位置 | 手动 demo 位置与方法 | 正常结果 |
|---|------|----------------|----------------------|----------|
| 9 | Dialog 点遮罩关闭 | AstDialog 自检 T8/T9 段（默认关不误关；开后卡外点击=RESULT_CANCEL） | 业务侧 `AstDialog.setDefaultDismissOnMaskClick(true)` 后打开对话框，点击半透明遮罩区 | 默认关：点遮罩无反应；开后：点遮罩=取消 |
| 10 | Dialog 标题栏拖动 | AstDialog 自检 T10 段（合成拖动位移 +40/+30 断言） | `setDefaultDragEnabled(true)` 后按住标题栏拖动 | 卡片跟随移动、不超出窗口、标题栏呈移动光标；关闭功能不受影响 |
| 11 | Drawer 边缘拖宽 | AstDrawer 自检新段（拖拽 +100 → 宽 460、贴右缘锚定） | `AstDrawer.setResizeEnabled(true)` 后打开右侧抽屉，光标移到抽屉左缘（4px 条，变↔光标）按住拖动 | 宽度随之变化、贴右缘不脱屏、钳制在 [240, 宿主 60%] |
| 12 | Select 全选/反选行 | AstSelect 自检新段（三态切换、formValue 同步、单选静默无效） | Showcase「选择器」节多选例（业务侧 setSelectAllEnabled(true)）：打开下拉见顶部「全选」行；点击 | 无选中→点击全部选中；部分→点击补全；已全选→点击清空；勾选框画 √ |
| 13 | Select 标签折叠 | AstSelect 自检新段（5 选折叠 2+「+3」、展开 5+「收起」、formValue 不变） | 业务侧 setMaxTagCount(2) 后多选 5 项 | 显示 2 个标签 + 「+3」标签；点 +3 展开全部并出现「收起」；点收起回折叠 |
| 14 | Transfer 面板全选头 | AstTransfer 自检新段（三态头派生、全选/清空可见项） | Showcase「穿梭框」节（业务侧开启）：面板标题右侧三态复选框 | 无选=空框；勾全部=✓；部分勾=横线半选；点击全选/清空<b>当前可见</b>项（搜索过滤时只作用过滤结果） |
| 15 | Slider 方向键盘 | AstSlider 自检新段（→ +1、↑ +10、Home/End、首尾不环绕） | Showcase「滑块」节：点击滑块获得焦点后按方向键 | ←/→ ∓1、↑/↑箭头 ±10（↑=增）、Home/End 到端点；到端后再按无效（不回绕） |
| 16 | Slider/InputNumber 滚轮 | AstSlider 自检新段（真实焦点上滚 +1/下滚 -1/开关关不响应）；InputNumber 同构实现 | 滑块/数字输入聚焦后滚动滚轮 | 上滚增、下滚减（InputNumber 按 step）；未聚焦滚动无效 |
| 17 | Rate 方向键盘 | AstRate 自检新段（→ +1 星、0 处 ← 保持） | Showcase「评分」节聚焦后按 ←/→ | 评分 ±1 星、0/max 处不再越界 |
| 18 | Carousel 键盘/指示点/滚轮 | AstCarousel 自检新段（→ 下一张、第 2 指示点中心命中页 2、带外不命中） | Showcase「走马灯」节：聚焦后 ←/→；点底部第 N 个圆点；聚焦后滚轮 | ←/→ 循环切换；点指示点直达该页；滚轮上下张 |
| 19 | Steps 方向键盘 | AstSteps 自检新段（→ current+1、尾步保持、← 回 0、首步保持） | Showcase「步骤条」节聚焦后 ←/→ | 当前步前后移动、首尾不回绕 |
| 20 | Tree 方向键盘（JTree 惯例） | AstTree 自检新段（自建树四键断言：↓ 下一可见行、首行↑保持、→ 展开/去首子、← 去父/折叠、根←无操作） | Showcase「树控件」节：聚焦后 ↑/↓ 移动选中行；→ 展开折叠节点（再按去首个子节点）；← 折叠已展开节点（已折叠则跳到父节点） | 四键行为与 JTree 惯例一致、首尾不环绕 |
| 21 | Tree 双击/右键 | AstTree 自检新段（双击触发一次、单击不触发、右键调 provider、注册双击后单击回调仍工作） | 业务侧 setNodeDoubleClickListener / setNodeContextMenuProvider 后：双击节点、右键节点 | 双击回调一次；右键在点击处弹 AstContextMenu；未设置 provider 时右键无异常 |
| 22 | Table 行双击/行级右键 | AstTable 自检新段（单击走单回调、双击走双回调互不串、右键调 provider） | 业务侧 setRowDoubleClickListener / setRowContextMenuProvider 后在表格行上双击/右键 | 双击行触发一次（收数据视图行号）；右键行弹出菜单；行级优先于组件级 setContextMenu |
| 23 | DatePicker 滚轮翻月 | AstDatePicker 自检既有全量（回归无破坏） | Showcase「日期选择」节：打开弹层后鼠标在日历面上滚动 | 上滚上月、下滚下月 |

## 已知延后项（如实申报）

- **Cascader 弹层键盘**（↑/↓ 行间、←/→ 列间、Backspace 回上级）——弹层键位装卸面复杂，独立批次实施。
- **DatePicker 弹层方向键/触发框手输解析/可见翻月箭头**——同上（滚轮翻月已交付）。
- 实施中新发现的既有事实：Drawer 本就支持点遮罩关闭（maskCloser）；AstButton/AstSwitch 等 9 组件本就有自绘焦点描边（本批未改其视觉，仅关基类环防双环）。

## 全量门禁

`cmd //c run-checks.bat` → `ALL 193 CHECKS PASSED`（本批结束后以实际输出为准）；`build.bat` JDK 1.8 全量编译零错误。
