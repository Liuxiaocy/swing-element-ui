# Swing Element UI

<div align="center">

**Element UI 风格的 Java Swing 组件库**

 JDK 8 · 零依赖 · Maven Central

[![Maven Central](https://img.shields.io/maven-central/v/io.github.liuxiaocy/swing-element-ui.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.liuxiaocy/swing-element-ui)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![JDK](https://img.shields.io/badge/JDK-8%2B-orange.svg)](pom.xml)
[![CI](https://github.com/Liuxiaocy/swing-element-ui/actions/workflows/ci.yml/badge.svg)](https://github.com/Liuxiaocy/swing-element-ui/actions/workflows/ci.yml)

</div>

---

## 为什么选择 Swing Element UI？

**纯 JVM 桌面应用**不再需要在「原生 Swing 太丑」和「Electron 太重」之间妥协：

|  | Swing Element UI | 原生 Swing | Electron |
|---|---|---|---|
| 视觉 | ✅ Element 设计语言 + 暗色模式 | ❌ 90 年代 Metal L&F | ✅ Web 技术 |
| 依赖 | ✅ **零**（纯 JDK 8） | ✅ 零 | ❌ ~200MB Chromium |
| 内存 | ✅ ~100MB | ✅ ~80MB | ❌ ~500MB |
| 硬件对接 | ✅ Java 直连串口/PLC/JDBC | ✅ | ⚠️ 需 Node 桥接 |
| 离线运行 | ✅ 无网直接跑 | ✅ | ⚠️ 需本地 Server |
| API 稳定性 | ✅ Swing 冻结 20 年 + 本库语义化版本 | ✅ | ❌ 框架 3-5 年换代 |

## 特性亮点

- **组件齐全**——表单、数据展示、导航、反馈、图表（含 K 线/SPC/晶圆图）、聚合业务件（CrudPage/安灯看板/排产看板）、AI 组件（Typewriter/Markdown/ChatList/ModelStatus）；完整清单见 `docs/generated/components.json`
- **Element 全家桶 100% 覆盖**——对照 Element Plus + Ant Design 组件清单无遗漏
- **品牌主题热切**——`BrandTheme.overlay(base).primary(color).build()` 一行换全库品牌色
- **全局密度档**——`setDensity(COMPACT / DEFAULT / LARGE)` 车间密集屏 / 管理驾驶舱双场景
- **实时数据**——`setRefreshInterval(s)` 定时刷新 + `setRowFlashOnUpdate(true)` 变化行渐隐闪示
- **暗色模式**——内置 + 切换过渡动画，全部组件双主题适配
- **LLM 表单**——JSON schema 契约 + 校验器，一句话生成企业表单
- **AI 组件族**——Typewriter 流式打字机 / Markdown 零依赖渲染 / ChatList 聊天气泡（流式→终渲换装）/ ModelStatus 推理状态指示
- **Ctrl+K 命令面板**——第二导航入口，工业软件效率倍增器
- **键盘全覆盖**——焦点环 / 方向键 / 弹层键位 / 滚轮交互
- **中英双语 i18n**——已渲染组件自动刷新
- **质量门禁全绿**——编译 + 自检 + JUnit + 文档-代码一致性 + 像素级视觉基线（项数以 run-checks.bat 清单为准；JUnit 例数以 run-tests.bat 实际结果为准）

## 快速开始

### 1. Maven 引入

```xml
<dependency>
    <groupId>io.github.liuxiaocy</groupId>
    <artifactId>swing-element-ui</artifactId>
    <version>1.16.0</version>
</dependency>
```

### 2. 三行代码跑起来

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

### 3. 运行组件演示

```bash
git clone https://gitee.com/liux1224/swing-element-ui.git
cd swing-element-ui
setup-idea.bat     # 一键编译 + 资源 + 验证
run-demo.bat       # 打开组件演示
```

## 组件总览

### 表单（25 件）

Button · Input · TextArea · InputNumber · Select（远程搜索 + 创建条目） · AutoComplete · Checkbox · Radio · Switch · Slider · Rate · DatePicker（快捷选项 + 键盘） · TimePicker · Cascader（键盘） · TreeSelect · Transfer · Form · FormDialog · FormDrawer · FormList · DynamicForm · ScanField · SearchInput · Upload · ColorPicker · Mentions

### 数据展示（19 件）

Table（五路导出 + 行闪示 + 树形） · Tree（懒装载） · Collapse · Carousel · Timeline · Tag · Badge · Avatar · AvatarGroup · Card · Descriptions · Statistic · Progress · CircularProgress · Icon · Barcode · QrCode · Empty · Skeleton · Image · Ellipsis

### 图表（21 件）

Bar · Line · Pie · Scatter · Radar · BoxPlot · Candlestick · Waterfall · Funnel · Gauge · Heatmap · CalendarHeatmap · Bullet · Sparkline · Treemap · Sankey · Pareto · ControlChart(SPC) · WaferMap · …（含 crosshair 轴指针 / dataZoom / 框选刷选 / PNG 导出）

### 聚合业务件（24 件）

CrudPage · KpiBoard · MasterDetailView · DeviceMonitorView · ScheduleBoard · AndonBoard · HandoverLog · IqcCard · ChecklistCard · ShellPage · FormDialog · FormDrawer · RecordList · SectionCard · DescCard · ApprovalView · BomExplorerView · TraceabilityView · ToolLifeView · WorkOrderReportPage · SpcAnalysisPage · …

### AI 组件（4 件）

Typewriter（流式打字机） · Markdown（零依赖渲染） · ChatList（聊天气泡列表） · ModelStatus（模型推理状态）

### 反馈 & 导航 & 其他

Dialog · Drawer · Message · Notification · MessageBox · Popconfirm · Popover · Tooltip · Loading · ProgressOverlay · Result · Alert · Skeleton · Menu · Tabs · Breadcrumb · Pagination · Steps · Anchor · Affix · Dropdown · Segmented · CommandPalette · Backtop · Watermark · Tour · FloatButton · …

> 完整组件文档（含 API 表 + 可编译示例）→ [docs/components/](docs/components/)

## 文档

| 资源 | 链接 |
|---|---|
| **组件文档** | [docs/components/](docs/components/) |
| **入门指南** | [getting-started.md](docs/framework/getting-started.md) |
| **主题系统**（BrandTheme / 密度档） | [theme-system.md](docs/framework/theme-system.md) |
| **属性绑定**（单向/双向/聚合） | [binding.md](docs/framework/binding.md) |
| **LLM × DynamicForm** | [llm-form-schema.md](docs/framework/llm-form-schema.md) |
| **LLM × PageSchema**（整页生成） | [page-schema.md](docs/framework/page-schema.md) |
| **报表导出**（无头 PNG） | [report-export.md](docs/framework/report-export.md) |
| **迁移指南**（从 Element Web） | [migration-guide.md](docs/migration-guide.md) |
| **决策日志**（D1-D25） | [decision-log.md](docs/decision-log.md) |
| **在线文档站**（docsify） | `python -m http.server 8080 -d docs` → `http://localhost:8080` |

## 质量保障

```
build.bat           # 编译 + 全部组件自检
run-checks.bat      # 全量组件自检（项数以 run-checks.bat 清单为准，含文档-代码一致性校验）
all-gates.bat       # 三链一次调用（build + checks + tests）
run-visual.bat      # 视觉回归基线（同机跨版本像素漂移）
```

| 指标 | 数值 |
|---|---|
| 质量门禁 | 全绿（项数以 run-checks.bat 清单为准） |
| JUnit 数据层 | 通过（例数/套件数以 run-tests.bat 实际结果为准） |
| 组件文档 | 全部经 DocSnippetCheck 编译级校验（清单见 `docs/generated/components.json`） |
| 组件演示 | ComponentShowcase（清单见 `docs/generated/components.json`） |
| CI | Windows + macOS × JDK 8（+ 11/17/21 兼容冒烟） |
| 性能基线 | 每日定时跑（2× 阈值告警） |

## 环境要求

- **JDK 8+**（编译目标 release 8；JDK 11/17/21/26 兼容验证通过）
- **零第三方依赖**（纯 JDK 标准库；JUnit 仅测试期）
- Windows / macOS / Linux

## 已知限制

- 表格树模式不支持分页（AntD 同口径）
- 全局 Message/Notification 在无活动窗口时抛 IAE（需至少一个窗口已显示）
- HiDPI 125%/150% 已实测通过（2026-10-27）

## License

[Apache License 2.0](LICENSE)

## 致谢

设计语言来自 [Element UI](https://element-plus.org/) / [Ant Design](https://ant.design/)，感谢开源社区的视觉规范。组件交互对齐 Element Plus 行为语义，代码从零实现。

---

<div align="center">

**如果这个库帮到了你，请给一个 ⭐ Star**

</div>
