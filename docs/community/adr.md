# 架构决策记录（ADR）

从 [decision-log.md](../decision-log.md) 提取的 25 条决策分类摘要。

## 生命周期

| 决策 | 方向 |
|---|---|
| D1 CI 矩阵 | JDK 8 全量 + 11/17/21 冒烟 |
| D12 dispose vs removeNotify | 瞬态出树不取消，终局取消归 dispose |
| D13 弹层关窗崩溃 | insideAwtTeardown 栈判别器 + 静默收尾 |

## 主题

| 决策 | 方向 |
|---|---|
| D17 BrandTheme | 双基座子类 + 派生族公式重算 |
| D18 Density | getControlHeight 唯一来源内联三档 |

## 功能

| 决策 | 方向 |
|---|---|
| D20 CommandPalette | 先收起再执行（回调不与关闭链冲突） |
| D21 LLM 契约 | validate 返回错误列表（回喂模型自纠闭环） |
| D22 图表增强 | 瀑布 run 累计全量、K 线缩略微缩烛 |

## 审查修复

| 决策 | 方向 |
|---|---|
| S1 ColorPicker | SV BufferedImage 缓存 |
| S2 Bindings | WeakHashMap 防泄漏 |
| S3 反向依赖 | core 不依赖 ui/framework |

完整版见 [decision-log.md](../decision-log.md)
