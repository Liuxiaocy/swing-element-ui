# QrCode 二维码

QR Code Model 2 的生成与展示（批二十七）：批次标签 / 追溯铭牌 / 工单卡片——与
[Barcode](barcode.md)（一维码）、[ScanField](scanfield.md)（扫码输入）构成
「一维显 · 二维显 · 扫入」**码制三件套**。纯 Java 手写编码器（ISO/IEC 18004，
零第三方依赖承诺不变）：字节模式 UTF-8 + Reed-Solomon 纠错 + 8 掩码罚分择优。

```java
import org.swelement.ui.AstQrCode;

AstQrCode qr = new AstQrCode("LOT-2609-118");                            // 默认纠错 M，版本自选
AstQrCode tag = new AstQrCode("SN-20261007-001", AstQrCode.EcLevel.H);   // 高纠错（≈30% 可恢复）
tag.setModuleWidth(4);                                                   // 模块像素 1..8（默认 4；越界 IAE）
tag.setText("https://mes.example.com/trace/SN-20261007-001");            // 换码重编码（版本联动）
```

## 编码域

- **版本 1..40 全域**（批六十一扩容；模块 21..177），自选最小可容版本：v10-L 容
  271 字节 / v40-L 容 2953 字节（QR 字节容量天花板，四档 2953/2331/1663/1273）；
  超容量抛 IllegalArgumentException（消息附字节数）；
- **三模式自选**（批六十二）：纯数字 → 数字模式（3.33 位/字符，v1-L 容 41 /
  v40-L 容 7089），纯 45 字符集（数字 / 大写字母 / 空格 ` $%*+-./:`）→ 字母数字
  模式（5.5 位/字符，v1-L 容 25 / v40-L 容 4296），其余（含中文 / 小写）→ 字节
  模式（UTF-8 按字节计数）；同版本取更短位流，混合分段最优切分不做（模式自选
  已取大头）；
- **纠错四档** `EcLevel`：L≈7% / M≈15%（默认）/ Q≈25% / H≈30% 可恢复——标签
  磨损场景选 H；
- **Reed-Solomon**（GF(256)，本原多项式 0x11D）：数据分块逐块生成 EC 码字，
  数据 / EC 双交织；块参数（每块 EC 长 × 块数）取 nayuki 参考实现 v1..40 逐值转录，
  数据码字与短/长块整分由几何闭式（raw modules 公式）推导——v1..10 与批二十七三源
  核对手表全等（批六十一外锚另纠 v9-H 手表每块数据少记 2 的潜在错：旧值会令容量行
  v8→v9 倒挂）；
  selfCheck 另以 L/M 容量行 20 枚外锚 + Thonky 名向量（"01234567" v1-M 的 EC
  码字 `A5 24 D4 C1 ED 36 C7 87 2C 55`）+ 伴随式零性质钉死；
- **格式信息** BCH(15,5) ⊕ 0x5412（锚：M/掩码0 = 0x5412）；**版本信息**（v≥7）
  BCH(18,6)（锚：v7 = 0x07C94）——均双拷贝写入并自检回读一致。

## 绘制与尺寸

- **暗模块** = textPrimary（随主题）、**亮模块** = 透明（宿主底即亮）——深色
  主题呈反色码（多数扫码器可读；打印 / 导出建议浅色宿主卡）；
- **静区** = 4 模块（规格下限）四周各一，计入首选尺寸；
- **首选尺寸** = (模块数 + 2×4) × 模块像素，正方形；`setModuleWidth(1..8)`
  联动 revalidate + repaint（印刷推荐 ≥4px/模块）；
- 纯装饰件无交互；AccessibleName = 二维码文本（读屏可读码值）。

## 结构自检（selfCheck 内建闸门）

- **几何容量不变量**：非保留模块数 − 8×总码字 = 剩余位 {0,7,7,7,7,7,0,0,0,0}
  （v1..v40 逐版本实建保留矩阵清点——寻像 / 分隔 / 时序 / 对齐（v14+ 非均匀步长，
  v40 每向 7 中心）/ 格式 / 版本
  占位几何的整表看守）；
- **布码回读往返**：之字形反读 + 反掩码 == 原码字流（掩码可逆 + 布码覆盖恰满）；
- **掩码罚分最优**：所选掩码罚分 ≤ 全部 8 候选（罚分手算锚内建）；
- 寻像 / 分隔 / 时序 / 暗模块 / 对齐图案形状逐模块断言。

## QrCode 方法

| 方法 | 说明 |
|---|---|
| `AstQrCode(String)` | 构造（纠错 M）；null/空白文本抛 IllegalArgumentException |
| `AstQrCode(String, EcLevel)` | 构造（指定纠错档）；超容量 IAE |
| `setText(String)` | 换码（重编码 + 版本联动 + 重绘）；null/空/超容量 IAE |
| `setEcLevel(EcLevel)` | 换纠错档（重编码）；null IAE |
| `setModuleWidth(int)` | 模块像素（1..8，默认 4）；越界 IAE |
| `getVersion()` / `getModuleCount()` / `getMask()` | 版本（1..40）/ 模块边长 / 所选掩码号 |
| `getEcLevel()` / `getText()` / `getModuleWidth()` | 纠错档 / 文本 / 模块像素 |
| `toImage()` | 离屏渲染 BufferedImage（W11：与 exportPng 同一绘制段，scale=2） | |
| `toImage(int scale)` | 指定缩放导出（W11：scale < 1 抛 IAE） | |
| `canEncode(String)` static | 是否存在可编码档位（W11：以容量最宽 L 档判定；超容量 false 不抛） | |

## PNG 导出（打印口径，批四十一）

`exportPng(File)`：白底深码固定色（#303133 / #FFFFFF）——兑现「打印/导出以浅色为准」
边界（屏幕态随主题，深色主题呈反色码）；含静区（条码另含 HRI）；模块像素 = 当前
moduleWidth；null 文件 IAE。

## 图片导出与可编码校验（W11）

`toImage()` / `toImage(int scale)` 离屏渲染（与 `exportPng` 共用同一绘制段——导出文件与
内存图零漂移，selfCheck 逐像素比对背书）；`canEncode(String)` 静态校验（以容量最宽的
L 纠错档判定「是否存在可编码档位」，超容量返回 false 不抛）。

```java
import org.swelement.ui.AstQrCode;
import java.awt.image.BufferedImage;

AstQrCode qr = new AstQrCode("https://swelement.org");
BufferedImage img = qr.toImage();      // → 132×132（scale=2；与 exportPng 逐像素一致）
boolean ok = AstQrCode.canEncode("https://swelement.org");   // → true
StringBuilder hugeText = new StringBuilder();
for (int i = 0; i < 3000; i++) hugeText.append('汉');
boolean huge = AstQrCode.canEncode(hugeText.toString());     // → false（超 v40-L 容量）
```

## V1 边界

- 版本 11..40 已于批六十一清偿（原「表格扩容即得」的申报兑现）；
- 数字 / 字母数字模式已于批六十二清偿（原「正确性同价，容量损失可由升一版
  吸收」的申报兑现——数字容量 2.75× 直接兑现为更低版本更疏模块密度）；
- **数字 / 字母数字模式**不做（字节模式恒定）；
- **结构化追加 / ECI / FNC1（GS1-QR）**不做；
- **反色码**（深色主题）见绘制节——打印以浅色宿主为准；
- 旋转不做。

自检：`java -ea -cp out org.swelement.ui.AstQrCode`

## 版本容量查询（W16）

`static requiredVersion(String content, int ecLevel)`——按 `encode` 同款「版本容量搜索
循环」（v1..40 逐档容量拟合）返回容纳内容的**最小版本**（1..40），版本容量依赖**入参
纠错档 + 模式**（纯数字/字母数字/字节三模式择优判据与 encode 一致）。
**与 `canEncode` 的口径差**：canEncode 恒以容量最宽的 L 档判定「是否存在可编码档位」，
本方法以**入参 EC 档**精确判定——同内容两口径可不同（2953 字节 v40-L 满载：
`requiredVersion(·, 0)`=40 而 `requiredVersion(·, 1)`=−1、canEncode=true）。
超容量返回 **−1 不抛**（查询语义）；content null/空 或 ecLevel 非 0..3（`EcLevel`
ordinal）抛 IAE。

```java
import org.swelement.ui.AstQrCode;

AstQrCode.requiredVersion("https://mes.example.com/lot/LOT-2609-118", 1);   // -> 3（39B·M 档 → v3）
AstQrCode.requiredVersion("SN-20261007-001", 3);                            // -> 2（15B·H 档 → v2）
AstQrCode.requiredVersion("0123456789", 3);                                 // -> 1（纯数字走数字模式，容量更宽）
StringBuilder b280 = new StringBuilder();
for (int i = 0; i < 280; i++) b280.append('x');
AstQrCode.requiredVersion(b280.toString(), 0);   // -> 11（280B·L 档）
AstQrCode.requiredVersion(b280.toString(), 1);   // -> 12（同内容 M 档容量更紧 → 版本升档）
```
