# Barcode 条码

Code 128-B 一维码的生成与展示（批二十六）：设备铭牌、批次标签、追溯码——与
[ScanField](scanfield.md)（扫码输入）**一扫一显成对**，扫码侧收码入账、条码侧
出码贴标。纯 Java 手写编码器（ISO/IEC 15417:2007 附表 B.1，零第三方依赖承诺
不变），自绘条空 + 人类可读字符（HRI）。

```java
import org.swelement.ui.AstBarcode;

AstBarcode bc = new AstBarcode("LOT-2609-118");   // null/空文本抛 IllegalArgumentException
bc.setModuleWidth(2);                             // 模块宽 X 档 1..4 px（默认 2；越界 IAE）
bc.setBarHeight(48);                              // 条高 ≥16 px（默认 48；越界 IAE）
bc.setShowText(true);                             // HRI（人类可读字符）居中于条码下方
bc.setText("SN-20261007-001");                    // 换码重编码 + 重绘（超 ASCII 域 IAE）
```

纯 `JComponent`，常规 `add` 进铭牌 / 标签打印区容器即用。

## 编码（Code 128 code set B）

- **符号流** = StartB + 数据 + 校验 + Stop；`encode(String)` 为包私有纯函数，
  JUnit / selfCheck 同源锚（"ABC" 校验 = `(104+33+68+105) mod 103 = 1`；
  "1234" 校验 = `294 mod 103 = 88`）；
- **code set B 直印**：ASCII 32..126 → 符号值 0..94；控制字符（ASCII 0..31）
  经 **ShiftA** 通道借道 code set A（ShiftA + ASCII+64 两符号）；超出 U+007F
  抛 IllegalArgumentException；
- **校验** = (StartB + Σ 符号值×位序) mod 103，恒出（规格要求，无关闭项）；
- **符号表**：106 符号 × 11 模块（值 0..105，尾三 = StartA/B/C）+ Stop 13 模块
  （`1100011101011`，7 元素条起条终）。表完整性由 selfCheck 结构断言看守：
  每符号 6 元素（3 条 3 空交替起条终空）、元素宽 1..4 模块、条宽和偶 / 空宽和
  奇（ISO 结构性质），另钉两枚文本锚（'A' = `10100011000`、'0' = `10011101100`）
  防表腐蚀。

## 绘制与尺寸

- **条色** = textPrimary（随主题，双主题渲染烟雾入自检）；**空色** = 透明
  （宿主底即空）——不另铺底色，与宿主卡片无缝；
- **静区**（quiet zone）：左右各 10 模块（GS1 规格），计入首选宽度；
- **HRI**：条码下方居中，fontBase + textPrimary；`setShowText(false)` 收起；
- **首选尺寸** = 总模块数 × X 宽 × (条高 + HRI 行高 + 上下 spaceSm)，
  `setModuleWidth` / `setBarHeight` 联动 revalidate + repaint；
- 纯装饰件无交互；AccessibleName = 条码文本（读屏可读码值）。

## Barcode 方法

| 方法 | 说明 |
|---|---|
| `AstBarcode(String text)` | 构造：null/空白文本抛 IllegalArgumentException |
| `setText(String)` | 换码（重编码 + 重绘）；同值直返；null/空/超 ASCII 域 IAE |
| `getText()` | 条码文本 |
| `setModuleWidth(int)` | 模块宽 X 档（1..4 px，默认 2）；打印质量与尺寸折中；越界 IAE |
| `setBarHeight(int)` | 条高（≥16 px，默认 48）；越界 IAE |
| `setShowText(boolean)` | HRI 显隐（默认 true） |
| `toImage()` | 离屏渲染 BufferedImage（W11：与 exportPng 同一绘制段，scale=2） | |
| `toImage(int scale)` | 指定缩放导出（W11：scale < 1 抛 IAE） | |
| `isEncodable(String)` static | 是否可编码（W11：空/null/超 ASCII 域返回 false 不抛） | |

## PNG 导出（打印口径，批四十一）

`exportPng(File)`：白底深码固定色（#303133 / #FFFFFF）——兑现「打印/导出以浅色为准」
边界（屏幕态随主题，深色主题呈反色码）；含静区（条码另含 HRI）；模块像素 = 当前
moduleWidth；null 文件 IAE。

## 图片导出与可编码校验（W11）

`toImage()` / `toImage(int scale)` 离屏渲染（与 `exportPng` 共用同一绘制段——导出文件与
内存图零漂移，selfCheck 逐像素比对背书）；`isEncodable(String)` 静态校验（空/null/超
ASCII 域 false 不抛）。

```java
import org.swelement.ui.AstBarcode;
import java.awt.image.BufferedImage;

AstBarcode bc = new AstBarcode("SWING-ELEMENT");
BufferedImage img = bc.toImage();      // → 396×88（scale=2；与 exportPng 逐像素一致）
BufferedImage hi = bc.toImage(3);      // 3 倍缩放（scale < 1 抛 IAE）
boolean ok = AstBarcode.isEncodable("SWING-ELEMENT");   // → true
boolean bad = AstBarcode.isEncodable("中文");           // → false（Code 128 为 ASCII 域）
```

## V1 边界

- **Code 128-B 单码集**（A/C 码集自动切换的长度优化不做）——控制字符经
  ShiftA 支持，典型批次/序列号文本无差异；
- **GS1-128 应用标识解析**不做（FNC1 按普通 StartB 流处理）；
- **校验关闭项**不做（规格要求恒出）；
- **旋转横排**（非水平方向）不做；
- 二维码见后续 AstQrCode（另行批次）。

自检：`java -ea -cp out org.swelement.ui.AstBarcode`
