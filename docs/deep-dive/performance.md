# 性能优化

## 基准数据

| 场景 | 指标 |
|---|---|
| Table 10 万行 | ~1.3ms/帧 |
| Select 万级选项（窗口化） | 组件数 ≤ 12（恒定） |
| 仪表盘 8 图同屏 | 全库分层缓存 |
| 动画空闲 CPU | 0%（时钟自动停止） |

## 关键优化

### 1. 图表分层渲染

静态几何（轴线/网格）缓存到离屏面，帧间 blit。动态（数据/文字/hover）直绘。

### 2. Select 窗口化

只实例化视口内 ±1 行的 OptionRow——万级选项组件数恒定 ≤ 12。

### 3. 行颜色 memo

AstTableCore 渲染热路径的行底色按（行号，选中态，hover 态）缓存，同行多格命中复用。

### 4. 动画空闲归零

AnimationClock 无活跃 Animator 时自动 stop——桌面静止时零 CPU。

### 5. ColorPicker SV 缓存

SV 面板按 hue 缓存为 BufferedImage（仅 hue 变化时重建），拖动时 drawImage 而非逐像素。

## 性能基线 CI

`perf-baseline.yml` 每日定时跑基准，超 2× 阈值告警。
