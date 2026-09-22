# 断言审计表——A-L 批（T1/2）

判定 rubric：`.superpowers/sdd/2026-09-22-demo-consolidation/audit-rubric.md`。
A-L 批共 17 个 demo，审计断言 **138 条**：DUP 113 / UNIQUE 14（已全部迁移）/ STALE 11 / 存疑"？" 0。
S-5 豁免：AstFloatField TIER_HEIGHT={48,44,40} 默认 44 为独立规格，按现值判定。

| Demo | 断言数 | DUP | UNIQUE(迁至) | STALE | 备注 |
|---|---|---|---|---|---|
| AlertDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstAdvancedDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstAvatarDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstBreadcrumbDemo | 8 | 8 | — | — | items/setItems 等价于 AstBreadcrumb.selfCheck"3 items/2 after setItems"；setSeparator(null)/setItemClickListener(null) IAE 等价"null separator/null listener"；高 28 等价"行高应为 28（评审批 D）"；width>0 隐含于组件 paint 桩（0 宽 BufferedImage 抛错）；首段可点/末段不可点两条点击断言与组件同名点击测试逐字等价；paint 不抛错等价组件 paint 块 |
| AstCardDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstChartDemo | 4 | 0 | — | 4 | ①"五分类菜单常量互异"②"menuGroup∈五常量"：demo 菜单/注册表结构断言，对象随 demo 退役；③"colored>20"逐页渲染非空（light/dark 两轮）：组合页布局随 demo 退役，逐图渲染非空契约已由各图表组件 selfCheck 的 paint+像素断言覆盖（AstBarChart/AstLineChart/AstPieChart/AstRadarChart/AstGauge/AstScatterChart/AstFunnel/AstCandlestickChart/AstWaterfallChart/AstBoxPlotChart/AstHeatmap/AstCalendarHeatmap/AstTreemap/AstSankey/AstSparkline/AstStatistic 均有）；④"主题现场恢复"：demo 自身主题守卫，各组件 selfCheck 各有主题恢复断言 |
| AstCheckBoxTreeDemo | 23 | 23 | — | — | 三态传播矩阵全矩阵等价于 AstTree.selfCheck 复选节（组件以 checkStateOf/getCheckedRows 断同一转换：勾父→子全勾根半选、子取消→父半选、唯一子勾→父自动勾、全树勾→根勾、替换语义、监听一次/移除不回调、越界/null IAE、关闭恒空、重开勾父、复选三态离屏绘制、dark 分支、主题恢复）——demo 走公开 API、组件走包内 API，同一契约 |
| AstCheckboxDemo | 8 | 5 | 3 → AstCheckbox.selfCheck | — | DUP：buttonStyle 默认/setButtonStyle true/false、高 32、宽=文字+40（组件 P4.2 节同名断言）。UNIQUE 迁移：①未选中按钮态背景不透明 alpha==255 ②未选中不得主色填充（组件只有选中态==primary 像素断言，未选中态无像素断言）③多选独立（两实例同勾）——均迁入 AstCheckbox.selfCheck |
| AstCircularProgressDemo | 20 | 20 | — | — | 组①值语义/钳制/44×44、组②主色弧段像素梯度、组③不确定态（含幂等/关闭回确定/目标值保留）、组④setDiameter/setStroke 校验、组⑤dark 绘制+主题恢复——与 AstCircularProgress.selfCheck 组①~⑤逐组等价（组件另有弧角 0/180/360 与对比度矩阵，为组件超集） |
| AstCollapseDemo | 15 | 15 | — | — | null title/content IAE、expand OOB、null listener、ItemCount、默认全收、toggle 开/关、非手风琴多开、手风琴互斥——与 AstCollapse.selfCheck 逐条等价；paint 不抛错等价组件绘制节 |
| AstContainerDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstDatePickerDemo | 27 | 21 | 6 → AstDatePicker.selfCheck | — | DUP：日期往返/setDate(null)/setPlaceholder(null)/listener(null)/setSize(9) IAE、空选择器 null+formValue 空、档位单调、单值/区间 FormValue 往返与清空、end<start 交换、setDateRange(null) IAE、非区间 getDateRange ISE、弹层 open、日历面板存在、点击选中 08-12、区间 popup 挂载、区间两日历、hideDatePicker 关闭（组件"弹层外按下必须关闭弹层"同一关闭契约）。UNIQUE 迁移：①默认非区间模式 ②setRangeMode(true) 后 isRangeMode=true ③区间模式 getDate 抛 ISE ④非区间模式 setDateRange 抛 ISE ⑤监听回调收到所选日期（组件注册 picked 但从未断言）⑥单值选中后自动收起——均迁入 AstDatePicker.selfCheck |
| AstEmptyDemo | 4 | 0 | — | 4 | ①面板构建并绘制②tables>=2③withEmpty>=2④empties>=1——均为 demo 页面内容结构断言，随 demo 退役；行为契约已覆盖：AstTable.selfCheck 空状态节（setEmptyComponent/视口切换/筛选 0 行/swap 回归，且组件测试本身即用 AstEmpty 作空态组件，跨组件组合已覆盖）、AstEmpty.selfCheck（绘制像素/居中/按钮位） |
| AstFloatFieldDemo | 25 | 20 | 2 → AstFloatField.selfCheck | 3 | DUP：①API 往返 6 条（placeholder/text/setText(null)/leadingIcon，等价组①）②错误态 6 条（高 44/错误回读/高 60/红描边/底部红字/clearError 复原，等价组⑤；44 为 S-5 默认档独立规格，按现值判 DUP）③setError 往返 4 条（红字恢复/描边恢复/setError(null) 清除，等价组⑤往返节）④label 浮动 3 条（等价组②/组④ floatProgress+基线断言）⑤主题恢复（等价组件双处现场恢复）。UNIQUE 迁移：setError(null) 清除路径像素级回归 2 条（底部红字消失、描边复原不红——组件只对 clearError 路径断言描边不红，setError(null) 路径无像素断言）。STALE：②c 三条 demo 切换按钮往返（toggleErrorState 为 demo 专有私有帮手+DEMO_* 常量，随 demo 退役） |
| AstFormDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |
| AstIconDemo | 4 | 1 | 3 → AstIcon.selfCheck | — | DUP：全 Type 遍历非白像素>3（组件同名遍历逐字等价）。UNIQUE 迁移：①prefSize 16 ②setSizeValue(48) 后 prefSize 48（组件只断 setSizeValue 下界抛错，无 prefSize 生效断言）③paintIcon(null type) 抛 IAE（组件只断 null graphics）——迁入 AstIcon.selfCheck |
| AstLoadingDemo | 0 | 0 | — | — | 无 selfCheck，DUP 0 条 |

## 校验式

- 断言总数：8+4+23+8+20+15+27+4+25+4 = **138**（另 7 个 demo 无 selfCheck 计 0 条）
- DUP：8+23+5+20+15+21+20+1 = **113**
- UNIQUE：3+6+2+3 = **14**（全部已迁移，见 task-1a-report.md 落点清单）
- STALE：4+4+3 = **11**（删除依据均已在上表备注列明）
- 净损失 = 0：UNIQUE 14 条全部迁入组件 selfCheck 并随组件单类自检验证绿；STALE 11 条的行为契约均由对应组件 selfCheck 既有断言覆盖或随 demo 对象退役。
