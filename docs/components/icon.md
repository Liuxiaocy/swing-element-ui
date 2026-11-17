# Icon 图标

矢量图标组件：112 种自绘线稿图标（线宽随尺寸缩放），实现 `javax.swing.Icon` 可直接用于 JLabel / JButton 等组件，另提供零实例的静态绘制入口。

## 基本用法

用 `Type` 枚举（推荐）或旧 int 常量构造，默认主题色 16px。

```java
import org.swelement.ui.AstIcon;
import java.awt.Color;

AstIcon search = new AstIcon(AstIcon.Type.SEARCH);
AstIcon warn = new AstIcon(AstIcon.Type.WARNING, Color.ORANGE, 24);
AstIcon legacy = new AstIcon(AstIcon.CLOSE);          // 旧 int 常量，等价 Type.CLOSE
JLabel label = new JLabel("搜索", search, JLabel.LEFT);
```

## 颜色与尺寸

颜色与边长可随时修改：边长范围 [12, 64]，默认取主题 `textRegular` 色。组件同时实现 `javax.swing.Icon`（`getIconWidth` / `getIconHeight` / `paintIcon`），可作为图标对象传给任意 Swing 组件。

```java
AstIcon icon = new AstIcon(AstIcon.Type.SETTING);
icon.setColor(new Color(64, 158, 255));
icon.setSizeValue(32);
AstIcon.Type t = icon.getTypeEnum();   // 当前枚举类型
int type = icon.getType();             // 旧 int 常量值（枚举序号）
int w = icon.getIconWidth();           // 32
```

## 类型切换

同一实例可切换图标类型，避免重建组件；支持枚举与 int 两种重载。

```java
AstIcon status = new AstIcon(AstIcon.Type.SUCCESS);
status.setType(AstIcon.Type.ERROR);   // 枚举入口
status.setType(AstIcon.ERROR);        // int 常量入口（越界抛 IAE）
```

## 动画（spin 旋转 / pulse 呼吸）

旋转（640ms 一周，共享时钟）——**任意型可开**（非仅 LOADING：REFRESH / CARET_* 等语义合理即可）；
组件移出显示层级自动暂停，重新挂载按原意图恢复。

呼吸（批六十九一期，1600ms 一周期）——图标绕中心向内缩 12% 的正弦呼吸（**只缩不放**：图标盒即
绘制界，放大即四边裁切）；状态图标的「存在感」提示（告警 / 待处理红点语义），与 spin 同律：
生命周期意图记忆、禁用动画直落静息满尺寸（视觉基线 / 自检确定性口径）。spin 与 pulse 可叠加。

画入（批六十九二期，一次性画入档 `getAnimDrawIn()` 600ms + easeInOut——两段式形变需可读时长，
初版 animBase 220ms 一闪而过）——`playDrawIn()`：CIRCLE_CHECK / CIRCLE_CLOSE
的圆环从顶顺时针扫入（前 60% 进度）+ √/× 符号按段长比例画入（后 45%，与圆环微重叠保连续）；
状态切换类反馈（AstResult setType 已内置接入）。一次性 go ≤ 时长自释放（无空闲负担）；
移出层级中断即定格完成态（重挂不续播）；禁用动画直落完成态。`paintIcon` 六参重载可传
drawProgress [0,1]（1 = 与旧签名逐像素一致；其余类型忽略——画入字形范围 V1 申报 √/×）。

```java
AstIcon loading = new AstIcon(AstIcon.Type.LOADING, Color.BLUE, 20);
loading.setSpinEnabled(true);
boolean running = loading.isSpinRunning();
float phase = loading.getSpinPhase();   // 当前旋转相位（弧度）
loading.setSpinEnabled(false);          // 停止并复位相位
AstIcon alarm = new AstIcon(AstIcon.Type.ERROR, java.awt.Color.RED, 20);
alarm.setPulseEnabled(true);            // 呼吸（向内缩 12%，1.6s 一周期）
```

## 静态绘制（自绘组件内嵌图标）

任意自绘组件可在 `paintComponent` 中零实例调用静态 `paintIcon`（状态图标传 null 色回落当前主题语义色）。

```java
java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
        32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
AstIcon.paintIcon(img.createGraphics(), AstIcon.Type.CHECK, Color.GREEN, 16, 0f);
```

`Type` 枚举共 112 个图标，按用途分组（2026-11-03 新增 AI/Agent 组 10 个与通用补充组 15 个：ROBOT / BRAIN / SPARKLES / CHAT_AI / TERMINAL / CPU / GRAPH / MICROPHONE / SEND / LIGHTNING；FILE / FOLDER / SAVE / UNDO / REDO / PLAY / PAUSE / ZOOM_IN / ZOOM_OUT / VOLUME / VOLUME_OFF / USER_GROUP / HEART / SHIELD / CODE——新型同样可开 `setSpinEnabled` 旋转 / `setPulseEnabled` 呼吸动画）：基础操作（CHECK / CLOSE / PLUS / SEARCH / EDIT / DELETE 等）、方向箭头（ARROW_* 实心、CARET_* 细三角、CHEVRON_* / DOUBLE_CHEVRON_* V 形）、状态提示（INFO / SUCCESS / WARNING / ERROR / QUESTION / LOADING 等）、用户交互（USER / EYE / LOCK / BELL 等）、内容媒体（CALENDAR / CLOCK / UPLOAD / DOWNLOAD 等）与 MES 行业组（EQUIPMENT / WAFER / RECIPE / SCAN 等设备、物料、工艺、扫码图标）。旧 int 常量（`AstIcon.CHECK` 至 `AstIcon.EYE_OFF` 共 20 个）值等于对应枚举序号，保留向后兼容。

## Icon 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| type | 图标类型 | Type 枚举（112 种）/ int 常量 | — | 构造参数 |
| color | 前景色 | Color | — | 主题 textRegular |
| size | 边长（px） | int | 12 - 64 | 16 |
| spin | 是否旋转（任意型可开） | boolean | — | false |
| pulse | 是否呼吸（状态图标存在感，批六十九） | boolean | — | false |

## Icon 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstIcon | 用 int 常量构造（默认色 16px） | int type | 构造器 |
| AstIcon | 用 int 常量构造，指定颜色与尺寸 | int type, Color color, int size | 构造器 |
| AstIcon | 用 Type 枚举构造（默认色 16px） | Type type | 构造器 |
| AstIcon | 用 Type 枚举构造，指定颜色与尺寸 | Type type, Color color, int size | 构造器 |
| setType / getType | 设置 / 获取图标类型（int 常量口径） | int t 或 Type t / — | void / int |
| setType / getTypeEnum | 设置 / 获取图标类型（枚举口径，null 抛 IAE） | Type t / — | void / Type |
| setColor / getColor | 设置 / 获取前景色（null 抛 IAE） | Color c / — | void / Color |
| setSizeValue / getSizeValue | 设置 / 获取边长（越界抛 IAE） | int s / — | void / int |
| setSpinEnabled | 开关旋转（false 停止并复位相位） | boolean on | void |
| isSpinRunning / getSpinPhase | 旋转是否运行 / 当前相位（弧度） | — | boolean / float |
| setPulseEnabled | 开关呼吸（false 停止并复位满尺寸） | boolean on | void |
| isPulseRunning / getPulseEnvelope | 呼吸是否运行 / 当前包络（0=满尺寸 … 1=最深） | — | boolean / float |
| playDrawIn | 播放画入（√/× 圆环扫入 + 符号段长画入，一次性） | — | void |
| isDrawInRunning / getDrawProgress | 画入是否运行 / 当前进度（1=完成） | — | boolean / float |
| getIconWidth / getIconHeight | Icon 接口尺寸（= 边长） | — | int |
| paintIcon | 实例绘制（Icon 接口） | Component c, Graphics g, int x, int y | void |
| paintIcon | 静态零实例绘制（状态图标传 null 色回落主题语义色） | Graphics2D g, Type t, Color c, int size, float spin | void |

## 跟随主题色（W15-T3）

`setColor(null)` **推翻原 IAE 陷阱**（行为变化，随 W15 CHANGELOG 声明）：null 表示**跟随
主题**——每次绘制现取主题色（状态图标取语义 token：INFO→getInfo、SUCCESS→getSuccess、
WARNING→getWarning、ERROR→getDanger；其余取 textRegular），主题切换后下次绘制自动换色；
`getColor()` 以 null 为「跟随」哨兵。`setThemeColor()` 具名口与 `setColor(null)` **等效**。
注意两点：①**构造器契约不变**——`new AstIcon(type, null, size)` 仍抛 IAE；②**一参便捷
构造器是构造时刻主题色快照、不跟随主题**（等价 `new AstIcon(type, 当前主题色, 16)`）——要
跟随须构造后显式 `setThemeColor()` / `setColor(null)`。

```java
import org.swelement.ui.AstIcon;
import java.awt.Color;

AstIcon pinned = new AstIcon(AstIcon.Type.SETTING, Color.RED, 20);
pinned.setColor(null);        // null 跟随主题（原 IAE 推翻）；getColor() -> null 哨兵
pinned.setThemeColor();       // 具名口：与 setColor(null) 等效

AstIcon snap = new AstIcon(AstIcon.Type.SETTING);   // 一参便捷构造器：快照主题色、不跟随
boolean explicitColor = snap.getColor() != null;    // -> true（快照非 null，主题切换不换色）
