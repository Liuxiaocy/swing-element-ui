# PageHeader 页头

页头组件：返回区（带杆左箭头 + 标题文字，整区可点）+ 竖向分隔线 + 内容标题 + 右侧附加区（extra 槽）。典型用法：二级页顶部「返回上级 + 当前页标题 + 右侧操作」。

## 基本用法

返回区 hover 时文字与箭头渐变为主色系压暗墨（AA 派生）；点击触发 `addBackListener` 注册的回调（A5 弱引用多播——匿名 lambda 请保持外部引用）。默认标题随语言切换动态取值（未显式 `setTitle` 时每次绘制即刷新，无需监听器）。

```java
import org.swelement.ui.AstPageHeader;

// 创建页头（内容标题可为空串）
AstPageHeader ph = new AstPageHeader("详情页面");

// 监听返回（弱引用多播——保持外部引用）
Runnable onBack = () -> System.out.println("返回上级");   // 强引用持有
ph.addBackListener(onBack);
```

## 自定义标题与内容

```java
import org.swelement.ui.AstPageHeader;

AstPageHeader ph = new AstPageHeader("订单详情");
ph.setTitle("返回列表");   // 显式设置后不再随语言切换；不设置则跟随 locale（默认「返回」）
ph.setContent("订单详情");
```

## 右侧附加区（extra 槽）

extra 组件由页头布局（右对齐、垂直居中），传 `null` 清除。

```java
import org.swelement.ui.AstPageHeader;
import javax.swing.JButton;

AstPageHeader ph = new AstPageHeader("详情页面");
JButton save = new JButton("保存");
ph.setExtra(save);      // 右侧操作区
// ph.setExtra(null);   // 清除
```

## PageHeader 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| content | 内容标题（粗体主文本） | String | — | "" |
| title | 返回区文字（显式设置后不随 locale） | String | — | locale「返回」 |
| extra | 右侧附加区（右对齐垂直居中） | JComponent | — | — |

## PageHeader 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setContent | 设置内容标题（null 抛 IllegalArgumentException） | String s | void |
| getContent | 获取内容标题 | — | String |
| setTitle | 显式设置返回标题（null 抛 IllegalArgumentException；设置后不随 locale） | String s | void |
| getTitle | 获取当前生效的返回标题（显式值或 locale 当前值） | — | String |
| setExtra | 设置右侧附加区（null 清除；组件交由页头布局） | JComponent c | void |
| getExtra | 获取右侧附加区 | — | JComponent |
| addBackListener / removeBackListener | 注册 / 注销返回回调（A5 弱引用多播，注册序触发；add(null) 抛 IllegalArgumentException、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Runnable r | void |
