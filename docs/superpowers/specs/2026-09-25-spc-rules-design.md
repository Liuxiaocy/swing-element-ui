# SPC 判异规则可配置设计（V2 备忘池首项）

日期：2026-09-26
状态：生效中
来源：P1-D③ 终审建议（V2 优先级：MR 联图（已完成）> 规则可配置，同时收编 violatedRuleLabel 显示层复刻）
范围裁定：V1 = 规则集可配置（R1-R4 任选子集）+ 归因逻辑收编单源；**不做**：自定义规则（用户注入谓词）、Westgard/其他规则族、每图多规则集、规则集持久化。

## 1. 目标

不同工厂/产品采用不同判异规则集（如仅 R1 或 R1+R4）：Nelson 四规则可任选子集，既有三参 API 语义不变（默认全开）；同时把显示层的规则归因复刻收编为单源。

## 2. 机制

### 2.1 SpcStatistics 增量

```java
public enum SpcRule { R1, R2, R3, R4 }            // 内聚 SpcStatistics 内
public static List<Integer> nelsonViolations(double[] v, double cl, double sigma,
        java.util.Collection<SpcRule> rules)       // 新重载：按 rules 子集判异
// 既有三参 nelsonViolations(v, cl, sigma) = 全四规则（委托新重载，零行为变化）
public static java.util.List<SpcRule> violatedRulesAt(double[] v, int idx,
        double cl, double sigma, java.util.Collection<SpcRule> rules)
// 单点归因单源：点命中某启用规则的违规 run → 返回命中规则列表（升序 R1<R2<R3<R4）；
// 非违规点返回空列表。取代组件层 violatedRuleLabel 的复刻谓词。
```

- 归因口径与既有组件层注释一致（"点属于某规则的违规 run 即标注该规则号"）：R1 单点判定；R2/R3/R4 沿链扩展的单点成员判定——实现从组件层三个 helper（sameSideRun/monotonicRun/alternateRun）**上收**到 SpcStatistics（包私有→私有化复用），组件层删除复刻。
- rules 空/含 null → IAE（附值）；rules 全集为四规则。

### 2.2 AstControlChart 增量

```java
public void setViolationRules(java.util.Collection<SpcRule> rules)  // null/空 → IAE；默认全四
public java.util.Set<SpcRule> getViolationRules()                   // 不可变快照
```

- violations 计算、hover 归因（violatedRuleLabel 改调 `violatedRulesAt`，按启用的规则过滤）均走规则集；规则变更 → repaint。
- 排序/零变异降级语义不变（σ̂=0 → violations 空，与规则集无关——javadoc 声明）。

## 3. 自检方案

- SpcStatistics：新重载子集断言（仅 R1 → 只标 R1 违规；仅 R4 → 只标交替违规；空集 IAE；含 null IAE）；三参重载与全四等价（同输入同输出）；violatedRulesAt 与 nelsonViolations 一致性（违规点必属至少一规则 run；归因列表 ⊆ 启用集）。
- 组件：setViolationRules(仅 R1) → 超限点仍标红但 R2 内部点不标红（对照全规则）；hover TipRow 归因只含启用规则；IAE（null/空）；默认全四回归。
- 既有 140 项不回退。

## 4. 明确不做（V2+）

用户注入自定义规则谓词、Westgard 规则族、每图多规则集、规则集序列化。

## 5. 构建集成

零新文件（两文件改造）；脚本无改动。
