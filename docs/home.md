# Swing Element UI

Element UI 风格的 Java Swing 组件库——126 个组件（含图表/聚合业务件），JDK 8 零依赖，门禁 202 项全绿。

## 快速开始

```xml
<dependency>
    <groupId>io.github.Liuxiaocy</groupId>
    <artifactId>swing-element-ui</artifactId>
    <version>1.9.0</version>
</dependency>
```

```java
import org.swelement.ui.AstButton;
import javax.swing.*;

SwingUtilities.invokeLater(() -> {
    JFrame f = new JFrame("Hello");
    f.add(new AstButton("你好，Element 风格"));
    f.setSize(360, 200);
    f.setLocationRelativeTo(null);
    f.setVisible(true);
});
```

## 特性亮点

| 方向 | 内容 |
|---|---|
| **组件覆盖** | 126 件：表单 20+ / 数据展示 15+ / 导航 12+ / 反馈 15+ / 图表 21 / 聚合业务件 24 |
| **品牌主题** | `BrandTheme.overlay(base).primary(c).build()` 一行换品牌色 |
| **全局密度** | `setDensity(COMPACT/DEFAULT/LARGE)` 车间/驾驶舱双场景 |
| **实时数据** | `setRefreshInterval(s)` + `setRowFlashOnUpdate(true)` 看板活数据 |
| **键盘全覆盖** | 焦点环 / 方向键 / 弹层键位 / Ctrl+K 命令面板 |
| **LLM 表单** | JSON schema 契约 + 校验器——一句话建企业表单 |
| **暗色模式** | 内置 + 切换过渡动画 |
| **i18n** | 中英双语、已渲染组件自动刷新 |

## 📚 新手从这里开始

> [→ 打开教程目录](tutorial/README.md)——12 章渐进式学习路径，从入门到扩展

## 文档导航

- [组件文档](components/README.md)——111 篇，每件含 API 表 + 可编译示例
- [入门指南](framework/getting-started.md) / [主题系统](framework/theme-system.md) / [动画系统](framework/animation-system.md) / [i18n](framework/i18n.md)
- [LLM×DynamicForm](framework/llm-form-schema.md) / [异步与节流](framework/async-and-throttle.md) / [打印](framework/printing.md)
- [迁移指南](migration-guide.md) / [设计原则](设计原则.md)
- [决策日志](decision-log.md)——方向性决策全程留档

## 运行 Demo

```
.\run-demo.bat
```

126 页组件演示（含实时刷新/主题热切/密度切换/命令面板/LLM 表单生成）。
