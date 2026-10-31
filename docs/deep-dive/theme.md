# 主题公式

## 派生色体系

所有颜色从少数种子 token 派生：

```
getPrimary()
  ├── getPrimaryFillTint()     = primary α26 对 fillBlank 合成
  ├── getPrimaryBorderTint()   = primary α76 对 fillBlank 合成
  ├── getPrimaryTextDeep()     = ensureContrast(primary, fillBlank, 4.5)
  ├── getFocusRing()           = primaryTextDeep（委托）
  ├── getLink()                = primary
  └── getLinkHover()           = primaryTextDeep
```

## AA 对比度保证

```java
// ElementTheme.assertContrast 在 selfCheck 中断言
assertContrast(textPrimary, fillBlank, "normal text");     // ≥ 4.5:1
assertContrast(white, ensureContrast(primary, white, 4.5), "selected"); // ≥ 4.5:1
```

`ensureContrast` 沿"远离参照色"方向加深直到达标。

## BrandTheme 派生族重算

覆写 `getPrimary()` 后，三个历史字面量位改公式：

| Token | light 基座 | dark 基座 |
|---|---|---|
| `getPrimaryFillTint()` | α26 合成 | α18 半透明 |
| `getPrimaryBorderTint()` | α76 合成 | α60 对 fillBase 合成 |
| `getPrimaryTextDeep()` | `ensureContrast` | `ensureContrast` |
