# DatePicker 日期选择器

当用户需要输入日期时使用，点击触发框弹出日历卡片，支持月份切换、今日高亮、选中日期；开启区间模式后可选择一段日期范围。

## 基本用法

默认创建一个**未选中**的空选择器（表单场景下不应默认预填为今天）。`setDate` 设置日期，`getDate` 取回，`addDateChangeListener` 监听选择变化（监听器由组件强引用持有，匿名 lambda 可直接传入；旧单槽 `setDateChangeListener` 已弃用）。

```java
import org.swelement.ui.AstDatePicker;
import java.time.LocalDate;

// 创建日期选择器（默认空，不预填今天）
AstDatePicker dp = new AstDatePicker();
dp.setDate(LocalDate.of(2026, 8, 21));
LocalDate d = dp.getDate();                       // 2026-08-21

// 选择变化监听（仅用户交互路径回调；setDate 等程序写值不广播）
java.util.function.Consumer<LocalDate> onDate = date -> System.out.println("选中: " + date);   // 监听器由组件强引用持有
dp.addDateChangeListener(onDate);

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

其他月份日期使用静音灰（WCAG inactive 豁免，不做 AA 断言）。**禁用日**（A2 `setDisabledDate`）不走静音灰：文字 `textRegular` 对面板底、做 AA 断言，且优先于以上全部高亮——见下文「日期禁用」。

## 悬停动画

- **触发框**：悬停时描边由 `BORDER_BASE` 淡入到 `PRIMARY`（`"boxHover"` 通道，180ms）；静止态**没有**描边，观感与历史版本一致。
  实现上覆写 `paint`（而不是 `paintComponent`）把它画在触发框**之上** —— 子组件先于 `paintChildren` 绘制，画在 `paintComponent` 里会被完全盖住。
- **日历格**：见上「悬停格」（`"dayHover"` 通道，120ms）。
  日历面板会被弹层 reparent，**不在** `AstDatePicker` 的组件树内，因此它持有**自己的** `AnimationManager`（owner = 面板本身）；否则动画 tick 只会重绘外层组件，日历不会刷新。

## 粒度面板与直输（W12-T4）

`setPickerType(PickerType)` 切换选择粒度：`DAY`（默认日面板）/ `MONTH`（月面板，12 格）/
`YEAR`（年面板，12 年跨段）/ `WEEK`（周面板，ISO 周行）。面板、键盘形态与**值序列化**随粒度
变化——`getFormValue()` 单值通道按粒度返回 `YYYY-MM-DD` / `YYYY-MM` / `yyyy` / ISO `YYYY-Www`；
`setFormValue` 同序解析（MONTH 落该月 1 日、YEAR 落 1 月 1 日、WEEK 落该周代表日，解析失败
清空）。**既有选中不丢**：切换粒度保留当前选中 LocalDate，仅显示/表单值按新粒度重新格式化；
开着的弹层立即收起（下次打开按新粒度装配面板）。粒度仅作用于单值通道——区间模式设置后对
表单值/面板无影响。`setPickerType(null)` 抛 IAE。

`setEditable(true)` 触发框换**直输编辑框**（`isEditable()` 读回，默认 false）：ENTER 经
`setFormValue` 通道按当前粒度解析落值，点击编辑框开合弹层；`setEditable(false)` 换回按钮触发框。

```java
import org.swelement.ui.AstDatePicker;
import java.time.LocalDate;

AstDatePicker mp = new AstDatePicker();
mp.setDate(LocalDate.of(2026, 8, 21));
mp.setPickerType(AstDatePicker.PickerType.MONTH);   // 月面板，值 "YYYY-MM"
String mv = mp.getFormValue();                      // "2026-08"（既有选中 8-21 保留）

AstDatePicker yp = new AstDatePicker();
yp.setPickerType(AstDatePicker.PickerType.YEAR);    // 年面板（12 年跨段），值 "yyyy"
AstDatePicker wp = new AstDatePicker();
wp.setPickerType(AstDatePicker.PickerType.WEEK);    // 周面板（ISO 周行），值 "YYYY-Www"
wp.setFormValue("2026-W34");                        // 按周解析落值（落该周代表日）

AstDatePicker di = new AstDatePicker();
di.setPickerType(AstDatePicker.PickerType.MONTH);
di.setEditable(true);                               // 直输：ENTER 按粒度解析落值
boolean editable = di.isEditable();
di.setEditable(false);                              // 换回按钮触发框
```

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
| addDateChangeListener / removeDateChangeListener | 注册 / 注销选择变化监听（监听器由组件强引用持有，匿名 lambda 可直接传入，注册序触发；单值模式选中日期时、区间模式两端都选中时触发；仅用户交互路径回调，程序写值不广播——A2 口径不变；add(null) 抛 IAE、remove(null) 无操作） | Consumer\<LocalDate\> l | void |
| setDateChangeListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addDateChangeListener / removeDateChangeListener | Consumer\<LocalDate\> | void |
| clear | 清空选择（单值清 selectedDate；区间清 start/end） | — | void |
| setRangeMode | 开启 / 关闭区间模式 | boolean on | void |
| isRangeMode | 是否处于区间模式 | — | boolean |
| setDateRange | 设置区间起止（end<start 自动交换；null 抛 `IllegalArgumentException`；非区间抛 `IllegalStateException`） | LocalDate start, LocalDate end | void |
| getDateRange | 获取区间起止（非区间模式抛 `IllegalStateException`） | — | LocalDate[2] |
| setShortcuts | 设置区间快捷列（null 数组/元素 IAE；空数组清空；仅区间模式渲染） | DateShortcut... | void |
| getShortcuts | 读取快捷项（拷贝，未设置为空数组） | — | DateShortcut[] |
| setPlaceholder | 设置空态文字 | String s | void |
| setSize | 设置尺寸档位（0/1/2 = LARGE/DEFAULT/SMALL） | int t | void |
| showDatePicker / hideDatePicker / toggle | 弹出 / 收起 / 切换面板（A2：禁用时 showDatePicker / toggle 无操作） | — | void |
| isOpen | 面板是否展开 | — | boolean |
| getFormValue / setFormValue | 表单值存取：单值按粒度序列化/解析（DAY `YYYY-MM-DD` / MONTH `YYYY-MM` 落月 1 日 / YEAR `yyyy` 落 1 月 1 日 / WEEK ISO `YYYY-Www` 落周代表日，解析失败清空）；区间形如 `start~end`（不受粒度影响） | String v | String / void |
| setPickerType / getPickerType | 选择粒度（W12-T4）：DAY / MONTH / YEAR / WEEK——面板、键盘形态与值序列化随粒度变化；既有选中保留重新格式化；开着的弹层立即收起；仅单值通道生效；null 抛 IAE | PickerType type / — | void / PickerType |
| setEditable / isEditable | 直输开关（W12-T4）：true 触发框换直输编辑框——ENTER 经 setFormValue 按粒度解析落值；false 换回按钮触发框 | boolean b / — | void / boolean |
| setEnabled | 启用 / 禁用（A2：级联触发框；禁用时点击与 showDatePicker / toggle 不弹出，开着的弹层立即收起；值设置不受影响） | boolean enabled | void |
| setDisabledDate | 日期禁用谓词（A2：返回 true 的日期不可选；null 清除；见「日期禁用」节） | Predicate\<LocalDate\> p | void |
| setMinDate | 可选下界便捷重载（A2：当天可选，null = 不限；**覆盖** setDisabledDate 谓词，与 setMaxDate 边界组合） | LocalDate min | void |
| setMaxDate | 可选上界便捷重载（A2：当天可选，null = 不限；**覆盖** setDisabledDate 谓词，与 setMinDate 边界组合） | LocalDate max | void |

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

## 高级交互（2026-10-23）

- **滚轮翻月**：弹层日历面上滚=上月、下滚=下月（`setWheelEnabled(false)` 关闭）。
- **弹层键盘（W3-3 · 2026-10-26，单值模式）**：←/→/↑/↓ 移动激活日（跨月自动翻视图月，
  激活日画 focusRing 2px 环——focus-visible 同视觉语言）；PgUp/PgDn 翻月（激活日随月同移、
  日钳月长）；Enter 选定激活日（走既有单值路径：选中 + 回显 + fire 监听 + 收起）；Esc 关闭
  （AnimatedPopup 全局栈既有）。键位随弹层装卸（关闭即摘、游标清空）。
- **（仍延后）range 模式键位与数字手输解析**：见 spec 范围申报。

## 禁用态（setEnabled · A2 · 2026-11-08）

`setEnabled(false)` 真正生效（A2 前禁用后弹层照开、照样能改值——缺陷修复），四路语义：

- **触发框点击被拦**：禁用级联到内层触发框（呈 AstButton 既有禁用外观），点击不弹出；
- **程序开合被拦**：`showDatePicker()` / `toggle()` 禁用时直接返回（`hideDatePicker()` 不拦，收起总是允许）；
- **禁用即收起**：禁用瞬间弹层开着 → 立即收起；
- **值设置照常**：`setDate` / `setDateRange` / `setFormValue` / `clear` 不受禁用约束——表单只读回填场景
  （`AstForm.setFieldEnabled(label, false)` 后照常回填，弹层打不开）。

```java
import org.swelement.ui.AstDatePicker;
import java.time.LocalDate;

AstDatePicker locked = new AstDatePicker();
locked.setEnabled(false);                     // 点击 / showDatePicker / toggle 均不弹出
locked.setDate(LocalDate.of(2026, 11, 8));    // 值设置不受禁用约束（只读回填）
boolean open = locked.isOpen();               // false
```

## 日期禁用（setDisabledDate · A2 · 2026-11-08）

`setDisabledDate(Predicate<LocalDate>)`：谓词返回 true 的日期不可选，`null` 清除。`setMinDate` / `setMaxDate`
是便捷重载（min / max **当天可选**，null = 该侧不限）。

```java
import org.swelement.ui.AstDatePicker;
import java.time.DayOfWeek;
import java.time.LocalDate;

AstDatePicker workday = new AstDatePicker();
// 周末不可选（谓词在绘制与点击时于 EDT 同步求值——勿做耗时操作）
workday.setDisabledDate(d -> d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY);
workday.setDisabledDate(null);                // 清除全部禁用

// 便捷重载：只能选 [今天, 今天+30]（两端当天可选）
AstDatePicker due = new AstDatePicker();
due.setMinDate(LocalDate.now());
due.setMaxDate(LocalDate.now().plusDays(30)); // 与已设下界组合为区间约束
```

五个生效点（同一谓词、同一判定口径）：

1. **日格渲染**：禁用日文字 `textRegular` 对面板底（AstButton 禁用态同款口径，WCAG AA ≥ 4.5:1，selfCheck
   双主题断言），无特殊底色；禁用渲染优先于选中 / 区间 / 悬停 / 今日高亮；
2. **日格点击**：no-op（不改值、不触发 `dateChangeListener`、弹层保持打开）；
3. **底栏「今天」**：今天被禁用时点击无效；
4. **快捷选项**：求值区间的起止两端任一落在禁用日 → 整条快捷不应用（值不变、不触发监听、弹层不收）；
5. **键盘 Enter**：方向键 / PgUp·PgDn 导航**可路过**禁用日，Enter 落在禁用日无效（可路过、不可选定）。

边界：

- **便捷重载覆盖谓词**：min / max 在内部组合成谓词，写入与 `setDisabledDate` 相同的单一状态源——调用
  `setMinDate` / `setMaxDate` 会**覆盖** `setDisabledDate` 设的自定义谓词；两侧便捷边界互相记忆、组合生效。
  min / max 与自定义规则需同时生效时，合进一个谓词交给 `setDisabledDate`（如 `d -> d.isBefore(min) || isHoliday(d)`）。
- **边界记忆**：`setDisabledDate(...)`（含 null）只替换谓词、不清 min / max 记忆——之后再调任一便捷重载，
  会与另一侧的旧边界组合；整体复位用 `setMinDate(null)` + `setMaxDate(null)`（两侧均 null = 清除禁用）。
- **程序设值不受约束**：`setDate` / `setDateRange` / `setFormValue` 可写入禁用日（不回退、不抛）；已选值事后
  被谓词命中同样不回退。
- **区间模式**：左右两块面板共用同一谓词，起止两端各自不可点选禁用日；区间内部跨越禁用日不拦（只判端点）。
- **即时生效**：弹层开着时改谓词 / 边界，已渲染的日历面板立即重绘反映禁用态。
