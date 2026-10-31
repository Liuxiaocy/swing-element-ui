# 第 9 章：高级功能

> ⏱ 20 分钟 · 先修：第 3 章

## 这章你将学到

- CommandPalette（Ctrl+K）
- AstBindings 属性绑定
- i18n 国际化
- ReportExporter 无头报表

---

## 9.1 CommandPalette

```java
AstCommandPalette palette = new AstCommandPalette();
palette.register("nav.monitor", "设备监控", "Device monitor", () -> gotoPage("monitor"));
palette.register("act.export", "导出当前页", "Export", this::exportCurrent);
palette.setHotKey(KeyStroke.getKeyStroke("control K"));
frame.getLayeredPane().add(palette, JLayeredPane.DEFAULT_LAYER);
palette.setBounds(0, 0, 1, 1);
```

按 `Ctrl+K` → 键入过滤 → ↑↓ 选择 → Enter 执行。

## 9.2 AstBindings

```java
// 单向（组件 → Map）
Map<String, String> model = new HashMap<>();
AstBindings.bind(input, model, "deviceCode");

// 双向（两组件互相同步）
AstBindings.bindBidirectional(input1, input2);

// 表单级聚合
Map<String, String> snapshot = AstBindings.aggregate(fields);
AstBindings.disaggregate(fields, snapshot);
```

## 9.3 i18n

```java
AstMessages.setLocale(Locale.ENGLISH);
// 全库文案自动切换（已渲染组件自动刷新）
```

## 9.4 无头报表

```java
ReportExporter.exportPNG(crudPage, new File("daily.png"), 2);
// 深布局 + 滚动面板展开 + 高分辨率 PNG
```

---

## 下一章

→ [第 10 章：🔧 扩展指南](10-custom-component.md)——如何造新组件
