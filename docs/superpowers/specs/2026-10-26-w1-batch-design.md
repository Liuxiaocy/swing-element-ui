# W1 批次二设计：DatePicker 快捷面板 + AstBacktop 回顶（W1-2 / W1-3）

日期：2026-10-26 · 批次：W1-2 + W1-3（1.6.0 后首批，Backtop 依 U2 裁定自 1.6.0 挪入）· 状态：已实现
规范依据：[component-design-guidelines.md](../component-design-guidelines.md)

## A. AstDatePicker 区间快捷选项（W1-2）

**目标**：range 弹层左侧加快捷列（今天/昨天/近N天/本周/本月/本年 + 自定义），点选即完成一次
区间选择并关闭弹层——报表查询页最高频路径省 6-8 次点击。

**API**：
```java
picker.setShortcuts(DateShortcut.today(), DateShortcut.lastNDays(30), DateShortcut.thisMonth());
picker.setShortcuts(DateShortcut.of("自定义标签", () -> new LocalDate[]{a, b}));  // 自定义工厂
```
- `DateShortcut`（public static final）：预设六工厂 + `of(label, Supplier<LocalDate[]>)`；
  **取值在点击时求值**（"近7天"相对点击日，非构造日）；supplier 结果 null/长度≠2/含 null → IAE。
- `setShortcuts(DateShortcut...)`：null 数组或 null 元素 IAE；空数组=清空（无快捷列）；`getShortcuts()` 拷贝。
- **仅区间模式生效**（单值模式静默忽略——V1 边界申报，Element 同款快捷主要用于 range）。

**视觉**：RangePanel 改 BorderLayout，WEST 快捷列（竖排、宽 96、行高 28）；快捷项 = 自绘文字项
（textRegular，hover → `todayInk()`——primary 对面板底 AA 派生色，与今日格同源，杜绝 2.78:1 裸主色），
手型光标；M3-14 口径覆写 AccessibleName=label。

**交互语义**：点击快捷项 = `setDateRange(点击时求值)` + **fire dateChangeListener(startDate)**（与手动
选完区间同口径，onDayClick L564 先例）+ 关闭弹层（Element Plus 同款）。

**自检**：IAE 家族（null 数组/元素、lastNDays(0)、of null、supplier 返回坏值）/ 弹层含 N 项 /
点击 today → getDateRange=[today,today] 且监听计数+1 且关闭 / 反向验证（不关闭不 fire 断言咬合）。

## B. AstBacktop 回顶按钮（W1-3）

**目标**：AntD BackTop 对齐——绑定滚动容器，滚过阈值浮现，点击平滑回顶。

**API**：
```java
AstBacktop top = new AstBacktop();          // 默认 CARET_UP + i18n tooltip「回到顶部」
top.setVisibilityHeight(400);               // Element visibility-height 同款默认 400（<0 IAE）
top.setSmoothScrollEnabled(true);           // 默认平滑（Animator easeOut ~animSlow 300ms；false 直跳）
top.bind(scrollPane);                       // 挂竖向滚动监听；幂等先解旧；unbind() 幂等
layeredPane.add(top, 100);                  // 角位定位由宿主承担（AstFloatButton 同款哲学）
```

**设计**：extends AstFloatButton（40px 圆底/hover/点击分发/语义名全继承）；新增滚动状态机——
`bind` 挂 `getVerticalScrollBar().addAdjustmentListener`（AstAnchor 同款），值 > 阈值 → setVisible(true)，
≤ 阈值 → false；点击 → 一次性 `core.Animator`（animSlow + easeOut，update 回调逐帧 setBar 值，
完成自释放——perf-idle 口径：一次性动画不构成空闲负担，selfCheck 附 isRunning()==false 停点断言）。
未 bind 点击 no-op（javadoc 明示）。V1 边界：角位定位宿主承担（FloatButton 先例）、无右下距离配置。

**自检**：EDT 实窗（长内容 JScrollPane + JLayeredPane）：初始隐藏 → 滚过 400 显现 → 回顶隐藏 →
点击 AwaitUtil 等值归零（狗粮 AwaitUtil）→ 平滑关闭直跳即刻归零 → unbind 幂等 → IAE 家族 /
停点断言 / 反向验证（点击不滚断言咬合）。

## i18n

组件 7 键（datepicker.shortcut.today/yesterday/last-n-days/this-week/this-month/this-year + backtop.tooltip）
+ demo 7 键（demo.component.backtop / demo.keywords.backtop / demo.backtop.section·hint·top /
demo.datepicker.shortcut-section·shortcut-hint）四源同步（脚本按排序锚点插入，CRLF 保真）。
