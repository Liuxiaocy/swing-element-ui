# Steps 步骤条

引导用户按照流程完成任务的分步导航条。

## 基本用法（横向）

基础的横向步骤条。未显式设置状态时，节点状态由 `current` 推导：`i < current` 已完成、`i == current` 进行中、`i > current` 等待。

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

// 创建步骤条
AstSteps steps = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));

// 设置当前进行中的步骤
steps.setCurrent(2);

// 监听步骤点击（W6 批次 B 行为升级：release+无拖拽判据统一手势仲裁口径，接收步骤索引）
java.util.function.Consumer<Integer> onStep = idx -> System.out.println("点击第 " + (idx + 1) + " 步");   // 强引用持有（弱引用多播）
steps.addStepClickListener(onStep);
```

## 竖向步骤条

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("提交申请", "部门审批", "财务复核"));
steps.setDirection(AstSteps.Direction.VERTICAL);
steps.setCurrent(1);
```

## 含状态步骤条

每步可设置显式状态 `Status`：`WAIT` / `PROCESS` / `FINISH` / `ERROR` / `SUCCESS`。
**显式设置的 status 会覆盖由 `current` 推导出的状态**（例如某步虽在 `current` 之前，标 `ERROR` 就画红色叉）；传 `null` 可清空并回落到推导。

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("提交申请", "部门审批", "财务复核", "归档"));
steps.setCurrent(2);
steps.setStepStatus(0, AstSteps.Status.SUCCESS);
steps.setStepStatus(1, AstSteps.Status.ERROR);   // 覆盖"已完成"推导，显示红色叉
steps.setStepStatus(2, AstSteps.Status.PROCESS);
steps.setStepStatus(1, null);                    // 清空，回落到 current 推导
```

## 带图标步骤条

设置图标后，节点内绘制图标而不是序号 / 对勾；传 `null` 可还原。

```java
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("注册账号", "完善资料", "上传证件", "完成"));
steps.setCurrent(1);
steps.setStepIcon(0, AstIcon.Type.USER);
steps.setStepIcon(1, AstIcon.Type.EDIT);
steps.setStepIcon(2, AstIcon.Type.UPLOAD);
steps.setStepIcon(3, AstIcon.Type.CHECK);
```

## 简洁风格步骤条

`setSimple(true)` 后节点退化为彩色小圆点、连线为细线，不再绘制数字 / 对勾 / 图标，整体更紧凑。横向与竖向均生效。

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("待处理", "处理中", "已完结"));
steps.setCurrent(1);
steps.setSimple(true);
```

## 步骤切换（上一步 / 下一步）

`next()` / `prev()` 是 `setCurrent` 的便捷封装，到头时不做任何事并返回 `false`（不会抛异常、不会越界）。
` AstSteps.SWITCH_MS` 内把**节点底色**与**连接线**从旧状态插值到新状态，进行中节点的光环同步"弹出"，
所以步骤变化是可见的渐变而不是瞬间跳变。

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
steps.next();                 // -> 第 2 步（带切换动画）
steps.next(); steps.next();   // -> 第 4 步
boolean moved = steps.next(); // 已是最后一步：无动作，moved = false
steps.prev();                 // -> 第 3 步
```

配套查询：`hasNext()` / `hasPrev()` / `getStepCount()` 用于控制按钮可用性。

## 布局

- **横向**：标签居中绘制在节点**下方**，与圆底保持 8px 间距，不会压住圆形。
  组件首选高度已预留「节点 + 间距 + 一行标签」，**请让组件使用自己的首选高度**，
  不要写死 24px 之类的固定值（写死会把标签裁掉）。
- **竖向**：标签绘制在节点**右侧**并与之垂直居中。

```java
import org.swelement.ui.AstSteps;
import java.util.Arrays;

AstSteps steps = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
steps.setCurrent(2);
// 交给布局管理器使用首选尺寸即可（标签已含在内）
```

## Steps 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| steps | 步骤标题列表（不可为空，元素不可为 null） | List\<String\> | — | — |
| current | 当前进行中的步骤索引 | int | 0 ~ steps.size()-1 | 0 |
| direction | 排列方向 | Direction | HORIZONTAL / VERTICAL | HORIZONTAL |
| simple | 简洁风格（小圆点） | boolean | true / false | false |
| status（逐步骤） | 单步显式状态，覆盖 current 推导 | Status | WAIT / PROCESS / FINISH / ERROR / SUCCESS | 未设置（回落推导） |

## Steps 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setSteps | 替换步骤列表（重置 current，并清空已设的状态/图标） | List\<String\> steps | void |
| setCurrent | 设置当前步骤（变化会播放切换动画；越界抛 IndexOutOfBoundsException） | int idx | void |
| next | 前进到下一步；已是最后一步则返回 false | — | boolean |
| prev | 回退到上一步；已是第一步则返回 false | — | boolean |
| hasNext | 是否还有下一步 | — | boolean |
| hasPrev | 是否还有上一步 | — | boolean |
| getStepCount | 步骤总数 | — | int |
| getCurrent | 获取当前步骤索引 | — | int |
| setDirection | 设置排列方向（null 抛 IllegalArgumentException） | Direction d | void |
| addStepClickListener / removeStepClickListener | 注册 / 注销步骤点击监听（A5 弱引用多播，注册序触发；命中检测为节点圆/标签带；add(null) 抛 IllegalArgumentException、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer\<Integer\> l | void |
| setStepClickListener | **已弃用**（A5 单槽遗留口）——改用 addStepClickListener / removeStepClickListener。**A5 行为修复**：本回调此前只存不触发（未接线），修复后点击步骤真实触发（命中索引正确） | Consumer\<Integer\> l | void |
| setStepStatus | 设置某步显式状态（传 null 清空；越界抛 IndexOutOfBoundsException） | int idx, Status s | void |
| getStepStatus | 获取某步显式状态（未设置返回 null） | int idx | Status |
| setStepIcon | 设置某步图标（传 null 还原；越界抛 IndexOutOfBoundsException） | int idx, AstIcon.Type t | void |
| getStepIcon | 获取某步图标（未设置返回 null） | int idx | AstIcon.Type |
| setSimple | 设置简洁风格 | boolean b | void |
| isSimple | 是否为简洁风格 | — | boolean |


## 高级交互（2026-10-23）

- **方向键盘**：←/→ 移动 current（钳首尾不环绕）；组件可聚焦。

## 点击事件（W6 批次 B 行为升级）

`addStepClickListener(Consumer<Integer>)` / `removeStepClickListener(...)`（A5 弱引用多播）：
本波将点击派发升级为 mouseReleased 左键 + 无拖拽（press→release 位移 <4px）判据——
与全族点击回调统一手势仲裁口径；命中检测同 legacy 口径（节点圆/标签带），回调步序。
旧单槽 `setStepClickListener` 已弃用（二次注册覆盖、无法多播；null 抛 IAE 语义原样保留）。
A5 持有纪律：匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
`putClientProperty` 挂事件源保持引用。

```java
import java.util.Arrays;
import org.swelement.ui.AstSteps;

AstSteps steps = new AstSteps(Arrays.asList("填写信息", "确认订单", "支付", "完成"));
steps.setCurrent(1);
final java.util.function.Consumer<Integer> onStep = new java.util.function.Consumer<Integer>() {
    public void accept(Integer step) {
        System.out.println("点击第 " + (step + 1) + " 步");
    }
};
steps.addStepClickListener(onStep);   // onStep 须保持外部引用（A5 弱引用纪律）
```

## 切步事件与步骤描述（W14-T2）

`addChangeListener(Consumer<Integer>)` / `removeChangeListener(...)`（A5 弱引用多播，注册序触发；add(null) 抛 IAE、remove(null) 无操作）：切步事件**载荷 = 新 current 索引**（旧值业务侧自行持有）——`setCurrent` / ←/→ 键盘 / `next()` / `prev()` 多路汇入单点派发；匿名 lambda 请保持外部引用。`setStepDescription(int, String)` / `getStepDescription(int)`：标签下方 fontSmall 一行描述槽位（null 清除；越界抛 IndexOutOfBoundsException；`setSteps` 整表替换清空；任一步有描述时横向首选高自动追加描述行高；纵向/简洁风格同画）。

```java
import java.util.Arrays;
import org.swelement.ui.AstSteps;

AstSteps steps = new AstSteps(Arrays.asList("创建工单", "派工确认", "完工回报"));
steps.setStepDescription(0, "填写工单基础信息");   // 标签下方一行小字（null 清除）
steps.setStepDescription(1, "班组长确认派工");
final java.util.function.Consumer<Integer> onStepChange = new java.util.function.Consumer<Integer>() {
    public void accept(Integer current) {
        System.out.println("切步 → 当前索引 " + current);   // setCurrent(2) 打印 "切步 → 当前索引 2"
    }
};
steps.addChangeListener(onStepChange);   // onStepChange 须保持外部引用（A5 弱引用纪律）
steps.setCurrent(2);                     // 程序路切步 → 事件回新索引 2
```
