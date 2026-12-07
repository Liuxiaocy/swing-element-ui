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
| [selfCheck 体系](selfcheck-system.md) | 三层结构 / 断言裁定纪律 / 进 jar 的质量证明 | B7 噪声、A5/A6 失败卫生、AstCrudPage 竞态 |
| [监听器生命周期](listener-lifecycle.md) | ListenerList（组件级强引用）/ WeakListenerList（进程级弱引用）/ 三段式生命周期 / 广播纪律 | B7 半构造僵尸、dispose 门模式 |
| [模态栈](modal-stack.md) | 帧内模态 / GlassPane 双重身份 / 焦点陷阱 / 分步校验耦合 | 批二 Form 显隐语义回归 |

全部八篇均为论文级（统一结构：机制走读 → 设计决策与权衡 → 失效模式与
真实修复案例 → 不变式清单）。

## 与教程的关系

[教程](../tutorial/) 回答「怎么用」（上手导向、示例驱动）；本目录回答
「为什么这样设计」（机制导向、源码与修复史驱动）。教程各章末尾的深入
阅读索引指向对应篇目。
