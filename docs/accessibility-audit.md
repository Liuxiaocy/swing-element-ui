# 无障碍审计（M3-14 口径，批三十七 · 2026-10-10）

审计方法：全 ui 包 grep `getAccessibleContext` 覆盖面 + 按 M3-14 分类口径判定。

## 覆盖总览

- **已覆盖（含语义名）**：37 件（原 29 + 批三十七回填 Tag/Alert/Statistic + 批四十回填 Tabs/Breadcrumb/Table/Chart 基类〔19 图表一次性继承标题语义名〕）——
  全部交互输入件（Input/Select/Checkbox/Radio/Switch/Slider/Rate/DatePicker/
  TimePicker/Cascader/TreeSelect/Transfer/Upload/Switch/ScanField/AutoComplete 系）、
  按钮 / 分页 / 菜单 / 面包屑外导航件、码制双件（Barcode/QrCode）、面板容器
  （AlarmPanel/Descriptions/Wizard/Skeleton）。
- **回填说明（批三十七）**：AstTag（语义名 = 标签文字）、AstAlert（= 标题）、
  AstStatistic（= 标签 + 当前值）——展示语义件的三处高价值缺口。
- **无需覆盖（按 M3-14 口径豁免）**：布局原语（Row/Column/Space/Panel/Grid/
  Section/Split/Container/Divider）、纯装饰（Icon/Watermark/StyledLabel）、
  模型支撑类（TableColumn/TableModel/TableCore/TableBridgeModel/FormValueProvider）、
  窗口类（Dialog/Drawer 继承 JDialog/JComponent 窗口语义）、瞬时反馈
  （Message/Notification/MessageBox/Tooltip/Loading 由其内容文本承担）。
- **待评估（展示语义可补，优先级中）**：
  Timeline/Steps（节点摘要）、Collapse（面板标题）、图表族值摘要（标题已由 Chart 基类承担）
  （数据摘要——AstChart 子类建议 AccessibleName = 标题 + 系列/值摘要）、
  Carousel/Transfer/Tree（结构摘要）。约 15 件，建议随各自后续触碰批次就地补。

## 维护口径

新组件落库时：交互件必覆写 `getAccessibleContext()`（惰性 AccessibleJComponent
+ setAccessibleName(语义文本)，参照 AstButton/AstTag 模式）；展示件评估语义价值
后决定；豁免类目见上。selfCheck 断言语义名（数据联动者需覆盖 setText/setValue
联动路径——参照 AstButton.updateAccessibleName 先例）。
