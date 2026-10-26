# DatePicker 日期选择器

当用户需要输入日期时使用，点击触发框弹出日历卡片，支持月份切换、今日高亮、选中日期；开启区间模式后可选择一段日期范围。

## 基本用法

默认创建一个**未选中**的空选择器（表单场景下不应默认预填为今天）。`setDate` 设置日期，`getDate` 取回，`setDateChangeListener` 监听选择变化。

```java
import org.swelement.ui.AstDatePicker;
import java.time.LocalDate;

// 创建日期选择器（默认空，不预填今天）
AstDatePicker dp = new AstDatePicker();
dp.setDate(LocalDate.of(2026, 8, 21));
LocalDate d = dp.getDate();                       // 2026-08-21

// 选择变化监听
dp.setDateChangeListener(date -> System.out.println("选中: " + date));

// 表单值存取（ISO 格式 YYYY-MM-DD）
String formStr = dp.getFormValue();               // "2026-08-21"
dp.setFormValue("2026-09-01");

// 清空
dp.clear();
```

非法取值会抛 `IllegalArgumentException`：`setDate(null)` 非法。

## 区间模式（日期范围选择）

开启区间模式后，触发框显示 `start  至  end`（**「至」两侧各留两个空格**，把两个日期明显拉开；未选侧显示 placeholder）。表单值仍用机器格式 `start~end`（ASCII 波浪号）——**汉字「至」只用于展示**。弹层左右并排两块日历面板（左=起始月，右=起始月+1），各自可独立翻月。

**选取为「点击-点击」式**：第一次点击设 start，第二次点击设 end（若 end 早于 start 会自动交换保证 start≤end），两者都选后再点开启新一轮。

```java
import org.swelement.ui.AstDatePicker;
import java.time.LocalDate;

AstDatePicker rp = new AstDatePicker();
rp.setRangeMode(true);                            // 开启区间模式
rp.setDateRange(LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 20));  // end<start 自动交换
LocalDate[] range = rp.getDateRange();            // {2026-08-05, 2026-08-20}
boolean isRange = rp.isRangeMode();

// 区间表单值恒为机器格式 "start~end"（仅选了 start 时为 "start~"）
String rv = rp.getFormValue();                    // "2026-08-05~2026-08-20"
rp.setFormValue("2026-08-01~2026-08-10");
// setFormValue 同时兼容显示态文案（含「至」与两侧空白）
rp.setFormValue("2026-08-01  至  2026-08-10");
```

区间模式下 `getDate()` 不可用（抛 `IllegalStateException`），请改用 `getDateRange()`；非区间模式下调用 `getDateRange()` 同样抛 `IllegalStateException`。`setDateRange` 传入 null 抛 `IllegalArgumentException`。

## 联动高亮说明

开启区间模式并选定 start 后，鼠标在日历上移动会**预览** `[start, hover]` 区间；选定两端后高亮固定。高亮分三档：

- **端点**（start / end）：实心 PRIMARY 底 + 白字（Element 标准配色，跳过 AA 对比度断言）。
- **区间内部**：浅 PRIMARY 底纹 `lerp(WHITE, PRIMARY, 0.10)` + 深色文字（`TEXT_PRIMARY`，做 WCAG 2.1 AA 断言）。
- **今日**：仅描一圈 PRIMARY 边框，不填充。
- **悬停格**：浅 PRIMARY 底纹 `lerp(WHITE, PRIMARY, 0.12)` 淡入 + `TEXT_PRIMARY` 文字（做 WCAG 2.1 AA 断言）。

其他月份日期与 disable 态使用静音灰（WCAG inactive 豁免，不做 AA 断言）。

## 悬停动画

- **触发框**：悬停时描边由 `BORDER_BASE` 淡入到 `PRIMARY`（`"boxHover"` 通道，180ms）；静止态**没有**描边，观感与历史版本一致。
  实现上覆写 `paint`（而不是 `paintComponent`）把它画在触发框**之上** —— 子组件先于 `paintChildren` 绘制，画在 `paintComponent` 里会被完全盖住。
- **日历格**：见上「悬停格」（`"dayHover"` 通道，120ms）。
  日历面板会被弹层 reparent，**不在** `AstDatePicker` 的组件树内，因此它持有**自己的** `AnimationManager`（owner = 面板本身）；否则动画 tick 只会重绘外层组件，日历不会刷新。

## AstDatePicker 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| rangeMode | 是否区间模式 | boolean | — | false |
| placeholder | 触发框空态文字 | String | — | "选择日期" |
| size tier | 尺寸档位 | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## AstDatePicker 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setDate | 设置日期（非区间模式；null 抛 `IllegalArgumentException`） | LocalDate date | void |
| getDate | 获取日期（非区间模式；区间模式抛 `IllegalStateException`） | — | LocalDate |
| setDateChangeListener | 设置选择变化监听 | Consumer\<LocalDate\> | void |
| clear | 清空选择（单值清 selectedDate；区间清 start/end） | — | void |
| setRangeMode | 开启 / 关闭区间模式 | boolean on | void |
| isRangeMode | 是否处于区间模式 | — | boolean |
| setDateRange | 设置区间起止（end<start 自动交换；null 抛 `IllegalArgumentException`；非区间抛 `IllegalStateException`） | LocalDate start, LocalDate end | void |
| getDateRange | 获取区间起止（非区间模式抛 `IllegalStateException`） | — | LocalDate[2] |
| setShortcuts | 设置区间快捷列（null 数组/元素 IAE；空数组清空；仅区间模式渲染） | DateShortcut... | void |
| getShortcuts | 读取快捷项（拷贝，未设置为空数组） | — | DateShortcut[] |

## 快捷选项（W1-2 · 2026-10-26）

区间弹层左侧可加快捷列——点选即**按点击时刻求值**完成一次区间选择并收起弹层
（报表查询最高频路径省 6-8 次点击；「近 7 天」相对点击日而非构造日）。

```java
import org.swelement.ui.AstDatePicker;
import org.swelement.ui.AstDatePicker.DateShortcut;

AstDatePicker rp = new AstDatePicker();
rp.setRangeMode(true);
rp.setShortcuts(DateShortcut.today(), DateShortcut.lastNDays(30), DateShortcut.thisMonth());
```

- 预设六工厂：`today()` / `yesterday()` / `lastNDays(n)`（含今日共 n 天，n≥1，n<1 IAE）/
  `thisWeek()`（周一至周日）/ `thisMonth()` / `thisYear()`——文案走 i18n；
  自定义：`DateShortcut.of(label, () -> new LocalDate[]{start, end})`（供给器返回
  null / 长度≠2 / 含 null 抛 IAE）。
- 点击快捷项 = `setDateRange` + fire `dateChangeListener`（与手动选完区间同口径）+ 关闭弹层。
- 快捷项 hover 色与「今日格」同源（primary 对面板底 AA 派生），语义名 = 文案（M3-14）。
- V1 边界：单值模式静默忽略（Element 同款快捷主要用于 range）。
| setPlaceholder | 设置空态文字 | String s | void |
| setSize | 设置尺寸档位（0/1/2 = LARGE/DEFAULT/SMALL） | int t | void |
| showDatePicker / hideDatePicker / toggle | 弹出 / 收起 / 切换面板 | — | void |
| isOpen | 面板是否展开 | — | boolean |
| getFormValue / setFormValue | 表单值存取（区间形如 `start~end`） | String v | String / void |


## 高级交互（2026-10-23）

- **滚轮翻月**：弹层日历面上滚=上月、下滚=下月（`setWheelEnabled(false)` 关闭）。
- **弹层键盘（W3-3 · 2026-10-26，单值模式）**：←/→/↑/↓ 移动激活日（跨月自动翻视图月，
  激活日画 focusRing 2px 环——focus-visible 同视觉语言）；PgUp/PgDn 翻月（激活日随月同移、
  日钳月长）；Enter 选定激活日（走既有单值路径：选中 + 回显 + fire 监听 + 收起）；Esc 关闭
  （AnimatedPopup 全局栈既有）。键位随弹层装卸（关闭即摘、游标清空）。
- **（仍延后）range 模式键位与数字手输解析**：见 spec 范围申报。
