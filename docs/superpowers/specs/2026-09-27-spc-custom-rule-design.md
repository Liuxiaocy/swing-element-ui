# SPC 自定义判异规则 设计+实施计划（合并文档，V2+ 增量并行批 B）

日期：2026-09-27
状态：生效中
来源：SPC 判异规则设计 §4 V1 边界「自定义谓词 / Westgard V2+」第一层。
**并行批约束：仅触及 `src/org/swelement/chart/SpcStatistics.java` + `src/org/swelement/ui/AstControlChart.java` + `docs/components/controlchart.md`；不碰 CHANGELOG/README/components.md。**

## 1. 目标

用户注册**自定义判异规则**（Westgard 组合、行业专用判据等），与 Nelson 四规则并行判定：
违规点合并标注，hover 归因显示自定义 id。统计层不动 Nelson 语义——自定义规则是**组件层
扩展点**（SpcStatistics 仅加一个透传归因辅助，或零改动，实现者按最小面裁定并报告）。

## 2. API（AstControlChart）

```java
/** 自定义判异规则：id 用于 hover 归因（不得为 null/空白）；violations 返回违规样本
 *  下标集合（升序由实现保证——组件按返回集标注，不做排序修正）。 */
public interface CustomRule {
    String id();
    java.util.List<Integer> violations(double[] v, double cl, double sigma);
}
public void addCustomRule(CustomRule r)      // null / id null 或空白 / 重复 id → IAE 附值
public void removeCustomRule(String id)      // 不存在静默
public java.util.List<String> getCustomRuleIds()   // 不可变快照，登记序
```

## 3. 语义

- 违规合并：Nelson（受既有 setViolationRules 子集控制）∪ 全部自定义规则违规集，
  并集标注（标红口径不变）。
- hover 归因：`violatedRuleLabel` = 启用 Nelson 规则号（R1..R4）+ 自定义 id（登记序）拼接，
  既有格式约定延续；点不属于任何启用规则 → 空标签（现状）。
- **σ̂=0 降级守卫覆盖自定义规则**：平线时 Nelson 与自定义规则一并跳过（既有降级口径
  延伸——平线判异无意义；violations 回调收到的 sigma 仍如实传递，组件侧不调用）。
- 规则集/数据变更 → repaint（沿用现有 rebuild 触发点）。

## 4. 自检门禁（TDD）

1. 自定义规则违规点标红 + hover 标签含 id；正常点不标。
2. 与 setViolationRules 子集叠加：仅 R1 + 自定义 → R2 点不标、自定义点标。
3. 多自定义规则登记序归因；removeCustomRule 后标注消失。
4. σ̂=0 平线：自定义规则点不标、hover 不崩（平线降级守卫延伸断言）。
5. IAE 全套（null/id 空白/重复 id 附值）；getCustomRuleIds 不可变快照。
6. 既有 140→141 项零回退（violations/规则子集断言全部原样通过）。

## 5. 任务分解

### Task 1: CustomRule API + 合并判定
- [ ] RED：§4-1/2/5。
- [ ] GREEN：接口 + 登记（重复 id 校验）+ recomputeViolations 并集 + 归因拼接。
- [ ] build.bat → 0。提交 `feat(spc): 自定义判异规则注册与归因合并（V2+ 并行批 B）`

### Task 2: 降级守卫延伸 + 文档
- [ ] RED：§4-3/4。
- [ ] GREEN：σ̂=0 守卫覆盖 + controlchart.md「自定义判异规则」节（Westgard R4+R5 组合
  示例片段，可编译）。
- [ ] build.bat → 0。提交 `feat(spc): 自定义规则平线降级与组件页（V2+ 并行批 B）`
