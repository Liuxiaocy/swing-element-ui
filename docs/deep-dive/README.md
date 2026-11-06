# 🔬 技术内幕

深入 Swing Element UI 的实现细节——面向想要理解「为什么这样设计」的开发者。
每篇按统一结构组织：**机制走读 → 设计决策与权衡 → 失效模式与真实修复案例 →
不变式清单**（全部案例可在仓库 commit 与 selfCheck 中复核）。

## 核心机制（2026-11 深化批次，论文级）

| 主题 | 内容 | 关键案例 |
|---|---|---|
| [弹层生命周期](popup.md) | mountHost 挂载面决策 / 四路关闭语义 / 快照动画 / 预烘焙阴影 | D13 removeNotify 级联崩溃、模态弹层遮挡根因 |
| [主题公式](theme.md) | WCAG 对比度数学 / ensureContrast 迭代与值键 LRU / 品牌主题继承 | B2 getColor 脱钩、primary 2.78:1 派生 |
| [表格内核](table-internals.md) | 四层架构 / 编辑覆盖层 / 行底决策链 / fullView 全量序 | CrudPage 12 处断言竞态根除、分页切片基准 |
| [动画引擎](animation.md) | 单时钟 / 通道惰性注册 / coalesce 语义 / 空闲纪律 | B1~B4 dispose 门模式、B7 监听器类名 |
| [性能工程](performance.md) | 三级缓存体系 / 分配归零案例 / 基准告警 | ensureContrastMemo 值键、360 renderer 归零 |

## 其余主题（提纲级，待深化）

| 主题 | 内容 |
|---|---|
| [图表引擎](chart-engine.md) | Scale / 布局 / 分层渲染 |
| [i18n 四级回落](i18n.md) | bundle → base → DEFAULTS → key |
| [Agent-Ready 架构](agent-architecture.md) | 三层架构 / PageSchema / 工具契约 |

## 与教程的关系

[教程](../tutorial/) 回答「怎么用」（上手导向、示例驱动）；本目录回答
「为什么这样设计」（机制导向、源码与修复史驱动）。教程各章末尾的深入
阅读索引指向对应篇目。
