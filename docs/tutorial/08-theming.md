# 第 8 章：主题定制

> ⏱ 15 分钟 · 先修：第 3 章

## 这章你将学到

- BrandTheme 一行换品牌色
- Density 三档高度梯
- 暗色模式

---

## 8.1 BrandTheme

```java
Theme brand = BrandTheme.overlay(ThemeManager.getCurrent())
        .primary(new Color(0x7C, 0x4D, 0xFF))   // 品牌紫
        .build();
ThemeManager.setCurrent(brand.getName());
// 全库组件实时变色 + 切换过渡动画
```

### 派生族自动重算

主色改后，以下全部自动跟随：
- hover / active / selected 色
- primaryTextDeep（AA 对比度派生）
- focusRing
- link / linkHover

**不需要手动调**——派生公式内置 AA 保证。

## 8.2 Density

```java
ThemeManager.setDensity(Density.COMPACT);   // 车间密集屏
ThemeManager.setDensity(Density.DEFAULT);   // 默认
ThemeManager.setDensity(Density.LARGE);     // 管理驾驶舱
```

三档高度梯：COMPACT 34/28/24 · DEFAULT 40/32/28 · LARGE 46/38/32。

## 8.3 暗色模式

```java
ThemeManager.setCurrent("element-dark");
// 或
ThemeManager.setCurrent("element-light");
```

切换带**过渡动画**（ThemeTransition），全部组件自动适配。

## 8.4 Figma token 导出

```java
ThemeTokenExporter.export(ThemeManager.getCurrent(), new File("tokens.json"));
// Figma → Plugins → Tokens → Import
```

32 个 token（色板 17 / 间距 10 / 字号 4 / 圆角 1）→ 设计侧与组件库共享同一套值。

### 深入阅读

WCAG 对比度数学、ensureContrast 迭代与值键 LRU、品牌主题、热切换广播 →
[主题公式](../deep-dive/theme.md)

---


---

## 下一章

→ [第 9 章：高级功能](09-advanced.md)
