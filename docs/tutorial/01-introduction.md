# 第 1 章：框架介绍

> ⏱ 5 分钟 · 先修：无

## 这是什么？

Swing Element UI 是一个**纯 Java 的桌面 UI 组件库**——把 Element UI / Ant Design 的视觉与交互体验搬到 Java Swing，让工业桌面应用不再忍受原生 Swing 的「90 年代 Metal 外观」。

## 三个核心数字

| 数字 | 含义 |
|---|---|
| **126** | 组件总数（表单 25 + 数据 19 + 图表 21 + 业务 24 + 反馈/导航 37） |
| **0** | 运行时第三方依赖（纯 JDK 8 标准库） |
| **208** | 质量门禁项（编译 + 自检 + JUnit + 文档一致性 + 像素基线） |

## 为什么不用 Web 前端？

| 场景 | 推荐 | 原因 |
|---|---|---|
| 工业MES / 车间终端 | **Swing Element UI** | 零依赖、直连PLC/串口、离线可用 |
| 管理后台 / SaaS | Vue/React + Element | 迭代快、视觉丰富、人才多 |
| Electron 桌面应用 | ⚠️ 不推荐 | ~500MB 内存、安全攻击面大 |

**关键差异**：Swing 直连 Java 生态（JDBC / 串口 / PLC / USB），Electron 需要 Node 桥接层。工业场景（无网车间、设备上位机）Swing 是唯一可靠选项。

## 组件预览

```
表单     Button · Input · Select(远程搜索) · DatePicker(快捷) · Cascader(键盘) · ColorPicker · Mentions
数据     Table(五路导出+行闪示) · Tree(懒装载) · Transfer · Pagination · Collapse
图表     柱状 · 折线 · K线 · SPC控制图 · 桑基 · 热力图 · 晶圆图 · 瀑布 · …
业务     CrudPage · 设备监控墙 · 排产看板 · 安灯看板 · SPC分析页 · 工单报工
反馈     Dialog · Popconfirm · Message · Notification · Tooltip · Skeleton
导航     Menu · Tabs · Steps · Breadcrumb · CommandPalette(Ctrl+K)
```

## 技术特征

- **JDK 8 目标**——编译为 Java 8 字节码，兼容 JDK 8/11/17/21/26
- **零依赖**——不引入任何第三方 jar；JUnit 仅测试期
- **自绘**——所有组件继承 JComponent 并覆写 paintComponent，不使用 UIManager/L&F
- **Token 化**——颜色/间距/圆角/动画时长全部走 Theme 接口，换主题零改码
- **AA 无障碍**——每个 selfCheck 内建 WCAG 2.1 AA 对比度断言

## Maven Central

```xml
<dependency>
    <groupId>io.github.Liuxiaocy</groupId>
    <artifactId>swing-element-ui</artifactId>
    <version>1.9.2</version>
</dependency>
```

## 下一章

→ [第 2 章：快速开始](02-quick-start.md)——5 分钟跑通第一个组件
